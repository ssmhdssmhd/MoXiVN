package com.v2ray.ang.vm

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.dto.GroupMapItem
import com.v2ray.ang.dto.LocateTarget
import com.v2ray.ang.dto.RealPingResult
import com.v2ray.ang.dto.SubscriptionUpdateMessage
import com.v2ray.ang.dto.TestServiceMessage
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.dto.entities.ServerAffiliationInfo
import com.v2ray.ang.dto.entities.ServersCache
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.core.CoreServiceManager
import com.v2ray.ang.extension.delay
import com.v2ray.ang.extension.isComplexType
import com.v2ray.ang.extension.matchesPattern
import com.v2ray.ang.extension.serializable
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.CloudCountry
import com.v2ray.ang.handler.CloudCountryClassifier
import com.v2ray.ang.handler.CoreSecurityPolicy
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.ServerProtocolFilter
import com.v2ray.ang.handler.ServerSpeedTester
import com.v2ray.ang.handler.ServerTestOrder
import com.v2ray.ang.handler.SettingsChangeManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.SubscriptionUpdater
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainServiceEvent
import com.v2ray.ang.ui.mobile.main.MainStatus
import com.v2ray.ang.ui.mobile.main.MainTestRequests
import com.v2ray.ang.ui.mobile.main.MainUiState
import com.v2ray.ang.ui.mobile.main.component.SEARCH_RESULTS_GROUP_ID
import com.v2ray.ang.ui.mobile.main.component.ServerGroupUiState
import com.v2ray.ang.ui.mobile.main.component.ServerRowUiModel
import com.v2ray.ang.ui.mobile.main.component.buildServerRowUiModel
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.regex.PatternSyntaxException

internal fun locateProfileGroupId(subscriptionId: String, groups: List<GroupMapItem>): String? {
    // A blank ID in an imported profile means Default; a blank UI group ID means All.
    val groupId = subscriptionId.ifEmpty { AppConfig.DEFAULT_SUBSCRIPTION_ID }
    return groupId.takeIf { id -> groups.any { it.id == id } }
}

private fun applyTestDelayResults(
    servers: List<ServersCache>,
    updates: Map<String, Long>,
): List<ServersCache> = servers.map { server ->
    val delayMillis = updates[server.guid]
    if (delayMillis == null || delayMillis == server.testDelayMillis) {
        server
    } else {
        server.copy(testDelayMillis = delayMillis)
    }
}

private fun applyTestDelayResultsToRows(
    rows: List<ServerRowUiModel>,
    updates: Map<String, Long>,
): List<ServerRowUiModel> = rows.map { row ->
    val delayMillis = updates[row.guid]
    if (delayMillis == null || delayMillis == row.testDelayMillis) {
        row
    } else {
        row.copy(testDelayMillis = delayMillis)
    }
}

class MainViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : BaseViewModel(application) {

    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    private val preloadDispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    // Probe results are finite and must remain lossless until the ViewModel coalesces them.
    private val mainServiceEventChannel = Channel<MainServiceEvent>(Channel.UNLIMITED)

    private val serviceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val safeIntent = intent ?: return
            val requestId = safeIntent.getStringExtra(MessageHelper.EXTRA_REQUEST_ID).orEmpty()
            val event = when (safeIntent.getIntExtra("key", 0)) {
                AppConfig.MSG_STATE_RUNNING -> MainServiceEvent.StateRunning
                AppConfig.MSG_STATE_NOT_RUNNING -> MainServiceEvent.StateNotRunning
                AppConfig.MSG_STATE_START_SUCCESS -> MainServiceEvent.StateStartSuccess
                AppConfig.MSG_STATE_START_FAILURE -> MainServiceEvent.StateStartFailure(
                    safeIntent.getStringExtra("content")
                )

                AppConfig.MSG_STATE_STOP_SUCCESS -> MainServiceEvent.StateStopSuccess
                AppConfig.MSG_MEASURE_DELAY_RESULT -> safeIntent
                    .serializable<ConnectionTestResult>("content")
                    ?.let { MainServiceEvent.MeasureDelayResult(it, requestId) }

                AppConfig.MSG_MEASURE_DELAY_CANCEL -> MainServiceEvent.MeasureDelayCancelled(requestId)

                AppConfig.MSG_MEASURE_CONFIG_SUCCESS -> safeIntent
                    .serializable<RealPingResult>("content")
                    ?.let { MainServiceEvent.MeasureConfigSuccess(it, requestId) }

                AppConfig.MSG_MEASURE_CONFIG_NOTIFY -> MainServiceEvent.MeasureConfigNotify(
                    safeIntent.getStringExtra("content").orEmpty(), requestId
                )

                AppConfig.MSG_MEASURE_CONFIG_FINISH -> MainServiceEvent.MeasureConfigFinish(
                    requestId
                )

                AppConfig.MSG_MEASURE_CONFIG_CANCEL -> MainServiceEvent.MeasureConfigCancelled(requestId)

                AppConfig.MSG_SUB_UPDATE_FINISH -> MainServiceEvent.SubUpdateFinish

                else -> null
            }
            event?.let { mainServiceEventChannel.trySend(it) }
        }
    }

    private fun registerServiceReceiver() {
        runCatching {
            ContextCompat.registerReceiver(
                app,
                serviceReceiver,
                IntentFilter(AppConfig.BROADCAST_ACTION_ACTIVITY),
                Utils.receiverFlags()
            )
            MessageHelper.sendMsg2Service(app, AppConfig.MSG_REGISTER_CLIENT, "")
        }.onFailure {
            LogUtil.e(AppConfig.TAG, "Failed to register main service receiver", it)
        }
    }

    private fun unregisterServiceReceiver() {
        runCatching {
            MessageHelper.sendMsg2Service(app, AppConfig.MSG_UNREGISTER_CLIENT, "")
        }.onFailure {
            LogUtil.e(AppConfig.TAG, "Failed to unregister service client", it)
        }
        runCatching {
            app.unregisterReceiver(serviceReceiver)
        }.onFailure {
            LogUtil.e(AppConfig.TAG, "Failed to unregister main service receiver", it)
        }
        mainServiceEventChannel.close()
    }

    // ---------- UI state ----------
    private val _uiState = MutableStateFlow(
        MainUiState(
            selectedGroupId = getSelectedSubscriptionId(),
            selectedGuid = getSelectServer(),
            selectedCloudCountryCode = MmkvManager.decodeSettingsString(AppConfig.PREF_CLOUD_COUNTRY).orEmpty(),
            selectedProtocolFilter = MmkvManager.decodeSettingsString(AppConfig.PREF_PROTOCOL_FILTER).orEmpty(),
            homeTargetGroupId = MmkvManager.decodeSettingsString(AppConfig.PREF_HOME_TARGET_GROUP).orEmpty(),
            confirmRemove = getConfirmRemove(),
            doubleColumnDisplay = getDoubleColumnDisplay(),
            searchQuery = savedStateHandle[SEARCH_QUERY_KEY] ?: ""
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    // ---------- Keyword filtering ----------
    private var filterJob: Job? = null

    // ---------- Groups & cache ----------
    private val cacheMutex = Mutex()
    private val groupDataCache = mutableMapOf<String, List<ServersCache>>()
    private val groupUiFlows = ConcurrentHashMap<String, MutableStateFlow<ServerGroupUiState>>()
    private val groupServerFlows = ConcurrentHashMap<String, StateFlow<List<ServersCache>>>()
    private val groupLoadMutexes = ConcurrentHashMap<String, Mutex>()
    private val serverOrderPersistenceJobs = mutableMapOf<String, Job>()

    private var setupGroupJob: Job? = null
    private var preloadJob: Job? = null
    private var selectedGroupLoadJob: Job? = null
    private var reloadJob: Job? = null
    private var testResultFlushJob: Job? = null
    private var speedTestJob: Job? = null
    private val pendingTestResults = mutableMapOf<String, LinkedHashMap<String, Long>>()
    private val testFlushMutex = Mutex()

    private val testRequests = MainTestRequests()
    private val bulkTestJobs = ConcurrentHashMap<String, Job>()

    // Startup latency pass: groups are measured in parallel and each is sorted as it finishes.
    private val startupTestQueue = ArrayDeque<String>()
    private val startupGroupsInFlight = mutableSetOf<String>()
    private val autoTestGroupIds = mutableSetOf<String>()
    private var startupTestScheduled = false
    private var startupWorkScheduled = false

    private val initialPageReady = CompletableDeferred<Unit>()

    internal suspend fun awaitInitialProfilePage() = initialPageReady.await()

    // ---------- Service events ----------
    init {
        registerServiceReceiver()
        collectServiceEvents()
        setupGroupTab()
        scheduleFirstRunCloudSync()
    }

    /**
     * Downloads the clouds of a fresh install, so the first launch opens with nodes instead of an
     * empty list. Runs through the subscription service, which also applies the post-update test and
     * sort settings the user configured. Retried on the next launch while every cloud is still empty,
     * because the very first attempt can happen before the network is ready.
     */
    private fun scheduleFirstRunCloudSync() {
        viewModelScope.launch {
            delay(FIRST_RUN_CLOUD_SYNC_DELAY_MS)
            if (isBackgroundWorkPaused()) return@launch
            val subIds = withContext(ioDispatcher) {
                if (!MmkvManager.decodeSettingsBool(AppConfig.PREF_CLOUD_FIRST_RUN_SEEDED, false)) {
                    return@withContext emptyList<String>()
                }
                val cloudIds = MmkvManager.decodeSubscriptions()
                    .filter { AppConfig.isBuiltinCloudSubscriptionUrl(it.subscription.url) }
                if (cloudIds.isEmpty() ||
                    cloudIds.any { MmkvManager.decodeServerList(it.guid).isNotEmpty() }
                ) {
                    return@withContext emptyList<String>()
                }
                cloudIds.map { it.guid }
            }
            if (subIds.isEmpty()) return@launch
            SettingsChangeManager.makeSetupGroupTab()
            MessageHelper.sendMsg2SubscriptionService(
                app,
                SubscriptionUpdateMessage(AppConfig.MSG_SUB_UPDATE_START, true, subIds)
            )
        }
    }

    private fun collectServiceEvents() {
        viewModelScope.launch {
            mainServiceEventChannel.receiveAsFlow().collect { event ->
                handleServiceEvent(event)
            }
        }
    }

    private fun handleServiceEvent(event: MainServiceEvent) {
        when (event) {
            MainServiceEvent.StateRunning -> updateRunningState(true, clearTestingText = false)
            MainServiceEvent.StateNotRunning -> {
                speedTestJob?.cancel()
                updateRunningState(false, clearTestingText = false)
            }
            MainServiceEvent.StateStartSuccess -> {
                toastSuccess(R.string.toast_services_success)
                updateRunningState(true)
            }

            is MainServiceEvent.StateStartFailure -> {
                if (!event.message.isNullOrBlank()) {
                    toastError(event.message)
                } else {
                    toastError(R.string.toast_services_failure)
                }
                updateRunningState(false)
            }

            MainServiceEvent.StateStopSuccess -> updateRunningState(false)
            is MainServiceEvent.MeasureDelayResult -> {
                if (!uiState.value.isRunning) return
                _uiState.update { it.copy(isTesting = false, status = MainStatus.ConnectionTest(event.result)) }
            }

            is MainServiceEvent.MeasureConfigSuccess -> {
                val request = testRequests.activeBulk(event.requestId) ?: return
                queueTestResult(event.result, request)
            }

            is MainServiceEvent.MeasureConfigNotify -> {
                if (testRequests.activeBulk(event.requestId) != null) {
                    _uiState.update { it.copy(status = MainStatus.TestProgress(event.progress)) }
                }
            }

            is MainServiceEvent.MeasureConfigFinish -> {
                if (testRequests.activeBulk(event.requestId) == null) return
                viewModelScope.launch { finishTestRequest(event.requestId) }
            }

            is MainServiceEvent.MeasureDelayCancelled -> {
                //if (testRequests.completeCurrent(event.requestId)) resetTestStatus()
            }

            is MainServiceEvent.MeasureConfigCancelled -> {
                if (testRequests.completeBulk(event.requestId) != null) {
                    pendingTestResults.remove(event.requestId)
                    resetTestStatus()
                    if (!testRequests.isTesting) abortStartupLatencyTest()
                }
            }

            MainServiceEvent.SubUpdateFinish -> {
                setupGroupTab(forceRefresh = true)
            }
        }
    }

    private fun queueTestResult(result: RealPingResult, request: MainTestRequests.Bulk) {
        pendingTestResults.getOrPut(request.id) { LinkedHashMap() }[result.guid] = result.delayMillis
        if (testResultFlushJob?.isActive == true) return

        testResultFlushJob = viewModelScope.launch {
            while (pendingTestResults.isNotEmpty()) {
                delay(TEST_RESULT_FLUSH_INTERVAL_MS)
                flushPendingTestResults()
            }
        }
    }

    private suspend fun flushPendingTestResults() {
        testFlushMutex.withLock { flushPendingResultsLocked() }
    }

    /** Applies buffered results of active batches and drops results of cancelled ones. */
    private suspend fun flushPendingResultsLocked() {
        val updates = mutableMapOf<String, MutableMap<String, Long>>()
        pendingTestResults.entries.toList().forEach { (requestId, values) ->
            val request = testRequests.activeBulk(requestId)
            if (request == null) {
                pendingTestResults.remove(requestId)
                return@forEach
            }
            if (values.isEmpty()) return@forEach
            updates.getOrPut(request.groupId) { mutableMapOf() }.putAll(values)
            values.clear()
        }
        applyTestUpdates(updates)
    }

    private suspend fun flushPendingResultsLocked(request: MainTestRequests.Bulk) {
        val values = pendingTestResults.remove(request.id) ?: return
        if (values.isEmpty()) return
        applyTestUpdates(mapOf(request.groupId to values))
    }

    private suspend fun applyTestUpdates(updates: Map<String, Map<String, Long>>) {
        if (updates.isEmpty()) return
        cacheMutex.withLock {
            updates.forEach { (groupId, values) ->
                groupDataCache[groupId]?.let { cached ->
                    groupDataCache[groupId] = applyTestDelayResults(cached, values)
                }
            }
        }
        updates.forEach { (groupId, values) ->
            mutableServerGroupState(groupId).update { current ->
                val servers = applyTestDelayResults(current.servers, values)
                val rows = applyTestDelayResultsToRows(current.rows, values)
                // Results stream in every TEST_RESULT_FLUSH_INTERVAL_MS; reorder immediately so the
                // fastest servers surface while the rest are still being probed.
                val orderedGuids = ServerTestOrder.byDelay(
                    rows.map { ServerTestOrder.Stat(it.guid, it.testDelayMillis, 0L) }
                )
                val rank = orderedGuids.withIndex().associate { (index, guid) -> guid to index }
                current.copy(
                    servers = servers.sortedBy { rank[it.guid] ?: Int.MAX_VALUE },
                    rows = rows.sortedBy { rank[it.guid] ?: Int.MAX_VALUE },
                )
            }
        }
    }

    private suspend fun finishTestRequest(requestId: String) {
        testFlushMutex.withLock {
            val request = testRequests.activeBulk(requestId) ?: return
            flushPendingResultsLocked(request)
        }
        onTestsFinished(requestId)
    }

    internal fun formatStatus(status: MainStatus): String = when (status) {
        MainStatus.Disconnected -> getString(R.string.connection_not_connected)
        MainStatus.Connected -> getString(R.string.connection_connected)
        MainStatus.Testing -> getString(R.string.connection_test_testing)
        is MainStatus.TestProgress -> getString(
            R.string.connection_running_task_left,
            status.progress
        )

        is MainStatus.ConnectionTest -> formatConnectionTestResult(status.result)
    }

    private fun formatConnectionTestResult(result: ConnectionTestResult): String {
        val status = if (result.delayMillis >= 0) {
            val delay = getString(R.string.server_test_delay_value, result.delayMillis)
            getString(R.string.connection_test_available, delay)
        } else {
            val detail = result.errorMessage.ifBlank {
                getString(R.string.connection_test_empty_message)
            }
            getString(R.string.connection_test_error, detail)
        }

        if (result.delayMillis < 0 || (result.country == null && result.ipAddress == null)) {
            return status
        }

        val unknown = getString(R.string.value_unknown)
        return "$status\n(${result.country ?: unknown}) ${result.ipAddress ?: unknown}"
    }

    // ---------- Public state accessors ----------
    fun serversForGroup(groupId: String): StateFlow<List<ServersCache>> =
        groupServerFlows.computeIfAbsent(groupId) {
            val groupState = mutableServerGroupState(groupId)
            groupState
                .map { it.servers }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000),
                    initialValue = groupState.value.servers,
                )
        }

    internal fun serverGroupState(groupId: String): StateFlow<ServerGroupUiState> =
        mutableServerGroupState(groupId).asStateFlow()

    private fun mutableServerGroupState(groupId: String): MutableStateFlow<ServerGroupUiState> =
        groupUiFlows.computeIfAbsent(groupId) { MutableStateFlow(ServerGroupUiState()) }

    private fun currentServers(): List<ServersCache> {
        val state = uiState.value
        // Skip nodes the running core rejects, otherwise every probe burns a timeout.
        val servers = mutableServerGroupState(state.selectedGroupId).value.servers
            .filterNot { CoreSecurityPolicy.isRejectedByCore(it.profile) }
        return if (state.selectedGroupId !in state.cloudGroupIds || state.selectedCloudCountryCode.isEmpty()) {
            servers
        } else {
            servers.filter {
                CloudCountryClassifier.matchesCountry(it.profile.remarks, state.selectedCloudCountryCode)
            }
        }
    }

    fun selectCloudCountry(code: String) {
        val state = uiState.value
        if (code.isNotEmpty() && state.cloudCountries.none { it.code == code }) return
        viewModelScope.launch(ioDispatcher) {
            if (!MmkvManager.encodeSettings(AppConfig.PREF_CLOUD_COUNTRY, code)) {
                LogUtil.e(AppConfig.TAG, "Failed to save cloud country selection")
                withContext(Dispatchers.Main.immediate) {
                    toastError(R.string.toast_failure)
                }
                return@launch
            }
            _uiState.update { it.copy(selectedCloudCountryCode = code) }
            state.cloudGroupIds.forEach { groupId ->
                updateGroupUi(groupId, mutableServerGroupState(groupId).value.servers)
            }
        }
    }

    // ---------- Action handler ----------
    fun onAction(action: MainAction) {
        when (action) {
            MainAction.Initialize -> initialize()
            MainAction.RefreshGroups -> setupGroupTab(forceRefresh = true)
            MainAction.TestRealAllServers -> testAllRealPing()
            MainAction.RemoveAllServers -> removeAllServerAsync()
            MainAction.RemoveDuplicateServers -> removeDuplicateServerAsync()
            MainAction.RemoveInvalidServers -> removeInvalidServerAsync()
            MainAction.TestSpeed -> testCurrentSpeed()
            MainAction.RefreshAndTest -> refreshAndTestGroup()
            is MainAction.SelectProtocol -> selectProtocolFilter(action.protocol)
            MainAction.UpdateSubscriptions -> updateSubscriptionsOnly(uiState.value.selectedGroupId.ifEmpty { null })
            MainAction.ExportAll -> exportAllAsync()
            is MainAction.SelectGroup -> subscriptionIdChanged(action.groupId)
            is MainAction.SelectServer -> updateSelectedGuid(action.guid)
            is MainAction.RemoveServer -> removeServerAndRefresh(action.guid)
            is MainAction.Search -> filterConfig(action.query)
            is MainAction.ImportBatchConfig -> importBatchConfig(action.configText)
            MainAction.ImportClipboard -> importClipboardAsync()
            is MainAction.ShareClipboard -> {
                AngConfigManager.share2Clipboard(app, action.guid)
            }

            is MainAction.ShareFullContent -> shareFullContentAsync(action.guid)
            is MainAction.LocateHandled -> consumeLocateTarget(action.target)
            is MainAction.MoveServer -> moveServer(action)
            is MainAction.ShareQRCode -> {
                val bitmap = share2QRCode(action.guid)
                _uiState.update { it.copy(shareQRCodeBitmap = bitmap) }
            }

            MainAction.DismissQRCodeDialog -> {
                _uiState.update { it.copy(shareQRCodeBitmap = null) }
            }

            MainAction.Exit,
            MainAction.ToggleService,
            MainAction.TestCurrentServer,
            MainAction.ImportQRcode,
            MainAction.ImportConfigLocal,
            is MainAction.ImportManually,
            MainAction.RestartService,
            MainAction.LocateSelectedServer,
            is MainAction.EditServer -> {
                // Handled by Activity via its onAction lambda
            }
        }
    }

    // ---------- Initialization ----------
    fun initialize() {
        if (startupWorkScheduled || processStartupWorkStarted) return
        startupWorkScheduled = true
        processStartupWorkStarted = true
        viewModelScope.launch(preloadDispatcher) {
            try {
                initialPageReady.await()
                delay(32)
                initAssets()
                val refreshed = if (isBackgroundWorkPaused()) {
                    LogUtil.i(AppConfig.TAG, "Startup subscription refresh skipped: battery saver")
                    false
                } else {
                    refreshSubscriptionsAtStartup()
                }
                withContext(ioDispatcher) { SubscriptionUpdater.cancelAll(app) }
                // A launch that refreshed nothing keeps the caches the first page was built from.
                setupGroupTab(forceRefresh = refreshed).join()
                scheduleStartupLatencyTest()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Main background initialization failed", error)
            }
        }
    }

    /**
     * Refreshes user subscriptions once per launch before the latency pass. Disabled and hidden
     * built-in sources are skipped, so shell mode starts without any network request.
     */
    private suspend fun refreshSubscriptionsAtStartup(): Boolean {
        if (isBackgroundWorkPaused()) return false
        val cloudEnabled =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_ENABLE_BUILTIN_CLOUD, false)
        val subscriptions = MmkvManager.decodeSubscriptions().filter { cache ->
            cache.subscription.enabled &&
                cache.subscription.url.isNotBlank() &&
                AppConfig.shouldShowCloudSubscription(cache.subscription.url, cloudEnabled)
        }
        if (subscriptions.isEmpty()) return false

        return withContext(ioDispatcher) {
            // Two parallel fetches roughly halve the startup wait without flooding the network.
            val permits = Semaphore(STARTUP_REFRESH_PARALLELISM)
            val updated = AtomicInteger()
            coroutineScope {
                subscriptions.forEach { cache ->
                    launch {
                        permits.withPermit {
                            // Stop mid-way if the node gets enabled while the refresh is running.
                            if (isBackgroundWorkPaused()) return@withPermit
                            try {
                                if (AngConfigManager.updateConfigViaSub(cache).successCount > 0) {
                                    updated.incrementAndGet()
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                LogUtil.e(
                                    AppConfig.TAG,
                                    "Failed to refresh subscription at startup: ${cache.guid}",
                                    error
                                )
                            }
                        }
                    }
                }
            }
            updated.get() > 0
        }
    }

    fun refreshUiSettings() {
        _uiState.update {
            it.copy(
                confirmRemove = getConfirmRemove(),
                doubleColumnDisplay = getDoubleColumnDisplay()
            )
        }
    }

    // ---------- Group & server loading ----------
    /**
     * Country chips for the cloud groups: one profile decode per imported node. Called synchronously
     * only when a country filter is active; otherwise it runs behind the first page.
     */
    private fun buildCloudCountries(cloudGroupIds: Set<String>): List<CloudCountry> {
        if (cloudGroupIds.isEmpty()) return emptyList()
        val nodeNames = cloudGroupIds
            .flatMap(MmkvManager::decodeServerList)
            .mapNotNull { MmkvManager.decodeServerConfig(it)?.remarks }
        return CloudCountryClassifier.countriesFromNodeNames(
            nodeNames,
            app.resources.configuration.locales[0] ?: Locale.getDefault()
        )
    }

    private suspend fun buildServersCache(guids: List<String>): List<ServersCache> =
        guids.mapNotNull { guid ->
            currentCoroutineContext().ensureActive()
            val profile = decodeServerConfig(guid) ?: return@mapNotNull null
            val affiliation = decodeAffiliationInfo(guid)
            ServersCache(
                guid = guid,
                profile = profile.copy(),
                testDelayMillis = affiliation?.testDelayMillis ?: 0L,
                testSpeedBytesPerSecond = affiliation?.testSpeedBytesPerSecond ?: 0L
            )
        }

    private suspend fun loadGroup(
        groupId: String,
        forceRefresh: Boolean = false
    ): List<ServersCache> {
        if (groupId == AppConfig.HOME_GROUP_ID) return emptyList()
        val loadMutex = groupLoadMutexes.computeIfAbsent(groupId) { Mutex() }
        return loadMutex.withLock {
            if (!forceRefresh) {
                cacheMutex.withLock { groupDataCache[groupId]?.let { return@withLock it } }
            }
            val servers = buildServersCache(getServerGuidList(groupId))
            currentCoroutineContext().ensureActive()
            cacheMutex.withLock { groupDataCache[groupId] = servers }
            servers
        }
    }

    private fun applyKeywordFilter(servers: List<ServersCache>, keyword: String): List<ServersCache> {
        if (keyword.isEmpty()) return servers
        val regex = try {
            Regex(keyword, RegexOption.IGNORE_CASE)
        } catch (_: PatternSyntaxException) {
            return servers
        }
        return servers.filter { cache ->
            val profile = cache.profile
            profile.remarks.matchesPattern(regex, keyword) ||
                    profile.description.orEmpty().matchesPattern(regex, keyword) ||
                    profile.server.orEmpty().matchesPattern(regex, keyword) ||
                    profile.configType.name.matchesPattern(regex, keyword)
        }
    }

    private fun updateGroupUi(groupId: String, servers: List<ServersCache>) {
        if (groupId == AppConfig.HOME_GROUP_ID) return
        val keyword = uiState.value.searchQuery.trim()
        val state = uiState.value
        val filteredServers = applyKeywordFilter(servers, keyword)
        val protocolFilteredServers = ServerProtocolFilter.apply(
            filteredServers,
            state.selectedProtocolFilter
        )
        val countryFilteredServers = if (
            groupId in state.cloudGroupIds && state.selectedCloudCountryCode.isNotEmpty()
        ) {
            protocolFilteredServers.filter {
                CloudCountryClassifier.matchesCountry(it.profile.remarks, state.selectedCloudCountryCode)
            }
        } else {
            protocolFilteredServers
        }
        // Failed probes (delay -1) and plaintext nodes the core refuses are hidden from a single
        // subscription so sorting only reorders usable servers. The aggregated group is the inventory
        // of every node, so it keeps them and shows the failure instead of dropping the row.
        val visibleServers = if (groupId.isEmpty()) {
            countryFilteredServers
        } else {
            countryFilteredServers.filter {
                it.testDelayMillis >= 0L && !CoreSecurityPolicy.isRejectedByCore(it.profile)
            }
        }
        val hidServers = visibleServers.size != countryFilteredServers.size
        // The aggregated group holds every cloud, so it is ordered by the measured latency the same
        // way a single subscription is: measured first, untested next, failed last.
        val orderedServers = if (groupId.isEmpty()) {
            val byGuid = visibleServers.associateBy { it.guid }
            ServerTestOrder.byDelay(
                visibleServers.map {
                    ServerTestOrder.Stat(it.guid, it.testDelayMillis, it.testSpeedBytesPerSecond)
                }
            ).mapNotNull { byGuid[it] }
        } else {
            visibleServers
        }
        mutableServerGroupState(groupId).value = ServerGroupUiState(
            servers = filteredServers,
            rows = buildServerRows(groupId, orderedServers),
            isFiltered = hidServers ||
                keyword.isNotEmpty() ||
                state.selectedProtocolFilter.isNotEmpty() ||
                (groupId in state.cloudGroupIds && state.selectedCloudCountryCode.isNotEmpty())
        )
    }

    private fun buildServerRows(groupId: String, servers: List<ServersCache>): List<ServerRowUiModel> {
        // Only the aggregated group mixes clouds, so only there does each row name its own cloud.
        val subscriptions = if (groupId.isEmpty()) {
            servers.asSequence()
                .map { it.profile.subscriptionId }
                .filter { it.isNotEmpty() }
                .distinct()
                .associateWith { subscriptionId -> MmkvManager.decodeSubscription(subscriptionId) }
        } else {
            emptyMap()
        }
        return servers.map { server ->
            val item = subscriptions[server.profile.subscriptionId]
            buildServerRowUiModel(
                server = server,
                subscriptionRemarks = item?.remarks.orEmpty(),
                relayRequired = item?.relayRequired == true
            )
        }
    }

    private fun resolveSelectedGroup(groups: List<GroupMapItem>): String {
        val current = uiState.value.selectedGroupId
        val resolved = when {
            groups.isEmpty() -> ""
            groups.any { it.id == current } -> current
            else -> groups.first().id
        }
        if (resolved != current) {
            setSelectedSubscriptionId(resolved)
        }
        return resolved
    }

    private fun radialPreloadOrder(
        groups: List<GroupMapItem>,
        selectedIndex: Int,
        maxDistance: Int
    ): List<String> {
        if (groups.isEmpty()) return emptyList()
        val result = ArrayList<String>((groups.size - 1).coerceAtLeast(0))
        for (distance in 1 until groups.size) {
            if (distance > maxDistance) break
            val right = selectedIndex + distance
            val left = selectedIndex - distance
            if (right in groups.indices) result += groups[right].id
            if (left in groups.indices) result += groups[left].id
        }
        return result
    }

    fun setupGroupTab(forceRefresh: Boolean = false): Job {
        setupGroupJob?.cancel()
        preloadJob?.cancel()
        selectedGroupLoadJob?.cancel()

        return viewModelScope.launch(ioDispatcher) {
            try {
                if (forceRefresh) {
                    cacheMutex.withLock { groupDataCache.clear() }
                }
                val subscriptions = getSubscriptions()
                val cloudGroupIds = subscriptions
                    .filter { AppConfig.isBuiltinCloudSubscriptionUrl(it.subscription.url) }
                    .mapTo(HashSet()) { it.guid }
                val activeCountry = uiState.value.selectedCloudCountryCode
                // The chip list needs one profile decode per cloud node, so it is kept off the
                // first-page path unless a country filter is active: then the page has to be built
                // from the validated code before it is shown.
                val cloudCountries = if (activeCountry.isNotEmpty()) {
                    buildCloudCountries(cloudGroupIds)
                } else {
                    uiState.value.cloudCountries
                }
                val selectedCountry = activeCountry
                    .takeIf { code -> code.isNotEmpty() && cloudCountries.any { it.code == code } }
                    .orEmpty()
                if (selectedCountry != activeCountry) {
                    if (!MmkvManager.encodeSettings(AppConfig.PREF_CLOUD_COUNTRY, selectedCountry)) {
                        LogUtil.e(AppConfig.TAG, "Failed to clear unavailable cloud country selection")
                    }
                }
                val groups = buildList {
                    // The home page sits in front of every subscription as its own pager tab.
                    if (MmkvManager.decodeSettingsBool(AppConfig.PREF_HOME_PAGE, true)) {
                        add(GroupMapItem(AppConfig.HOME_GROUP_ID, getString(R.string.title_home)))
                    }
                    subscriptions.forEach {
                        add(
                            GroupMapItem(
                                id = it.guid,
                                remarks = it.subscription.remarks,
                            )
                        )
                    }
                }
                val selectedGroup = resolveSelectedGroup(groups)
                val validIds = groups.mapTo(HashSet()) { it.id }
                groupUiFlows.keys.removeAll { it !in validIds }
                groupServerFlows.keys.removeAll { it !in validIds }
                groupLoadMutexes.keys.removeAll { it !in validIds }

                // Land on the home page the first time the app opens; later refreshes keep the tab
                // the user is currently on.
                val landingGroup = if (!initialPageReady.isCompleted &&
                    groups.any { it.id == AppConfig.HOME_GROUP_ID }
                ) {
                    AppConfig.HOME_GROUP_ID
                } else {
                    selectedGroup
                }

                _uiState.update {
                    it.copy(
                        groups = groups,
                        cloudGroupIds = cloudGroupIds,
                        cloudCountries = cloudCountries,
                        selectedCloudCountryCode = selectedCountry,
                        selectedGroupId = landingGroup,
                        // Fall back to the cloud that owns the current node so the home page and
                        // the connect button always describe the same group.
                        homeTargetGroupId = it.homeTargetGroupId
                            .takeIf { id -> groups.any { group -> group.id == id } }
                            ?: getSelectServer()
                                ?.let(MmkvManager::decodeServerConfig)
                                ?.subscriptionId
                                ?.ifEmpty { AppConfig.DEFAULT_SUBSCRIPTION_ID }
                                ?.takeIf { id -> groups.any { group -> group.id == id } }
                            ?: "",
                        selectedGuid = getSelectServer(),
                    )
                }
                groups.forEach { mutableServerGroupState(it.id) }
                // The virtual search group is dropped with the stale group states above.
                if (uiState.value.searchQuery.isNotBlank()) {
                    rebuildSearchResults()
                }

                if (groups.isEmpty()) {
                    cacheMutex.withLock { groupDataCache.clear() }
                    return@launch
                }

                val selectedServers = loadGroup(selectedGroup, forceRefresh)
                updateGroupUi(selectedGroup, selectedServers)

                if (!initialPageReady.isCompleted) {
                    initialPageReady.complete(Unit)
                }
                if (activeCountry.isEmpty()) {
                    launch {
                        try {
                            val countries = buildCloudCountries(cloudGroupIds)
                            _uiState.update { it.copy(cloudCountries = countries) }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            LogUtil.e(AppConfig.TAG, "Failed to load cloud country filters", error)
                        }
                    }
                }

                val selectedIndex =
                    groups.indexOfFirst { it.id == selectedGroup }.coerceAtLeast(0)
                val preloadOrder = radialPreloadOrder(groups, selectedIndex, PRELOAD_MAX_DISTANCE)
                preloadJob = viewModelScope.launch(preloadDispatcher) {
                    preloadOrder.forEach { groupId ->
                        ensureActive()
                        delay(32)
                        val servers = loadGroup(groupId, forceRefresh)
                        updateGroupUi(groupId, servers)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to set up group tabs", error)
            } finally {
                if (!initialPageReady.isCompleted) {
                    initialPageReady.complete(Unit)
                }
            }
        }.also { setupGroupJob = it }
    }

    // ---------- Business actions (coroutine-based) ----------
    private fun importClipboardAsync() {
        try {
            val text = Utils.getClipboard(app)
            importBatchConfig(text)
        } catch (e: Exception) {
            LogUtil.e(AppConfig.TAG, "Failed to import config from clipboard", e)
            toastError(R.string.toast_failure)
        }
    }

    private fun shareFullContentAsync(guid: String) {
        launchLoading {
            val result = withContext(ioDispatcher) {
                AngConfigManager.shareFullContent2Clipboard(app, guid)
            }
            if (result == 0) toastSuccess(R.string.toast_success)
            else toastError(R.string.toast_failure)
        }
    }

    private fun importBatchConfig(configText: String) {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val (count, countSub) = importBatchConfigFromText(
                        configText, uiState.value.selectedGroupId, true
                    )
                    when {
                        count > 0 -> {
                            toast(getString(R.string.title_import_config_count, count))
                            setupGroupTab(forceRefresh = true)
                        }

                        countSub > 0 -> setupGroupTab(forceRefresh = true)
                        else -> toastError(R.string.toast_failure)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Failed to import batch config", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    /**
     * Home-page long press: refresh the visible cloud, then measure every node so the list ends up
     * ordered by delay. On the aggregated group every cloud is refreshed before the run starts.
     */
    fun refreshAndTestGroup() {
        val groupId = uiState.value.selectedGroupId
        SubscriptionUpdateViewModel(app).updateSubscriptionsOnly(
            subId = groupId.ifEmpty { null },
            onLoadingStateChanged = { loading -> setLoading(loading) },
            onUpdated = {
                refreshSelectedGuid()
                viewModelScope.launch {
                    // Probe only after the refreshed index is applied, otherwise nodes the update
                    // just replaced would be measured instead of the new ones.
                    setupGroupTab(forceRefresh = true).join()
                    testAllRealPing()
                }
            }
        )
    }

    fun updateSubscriptionsOnly(subId: String? = null) {
        SubscriptionUpdateViewModel(app).updateSubscriptionsOnly(
            subId = subId,
            onLoadingStateChanged = { loading -> setLoading(loading) },
            onUpdated = {
                onAction(MainAction.RefreshGroups)
                refreshSelectedGuid()
            }
        )
    }

    private fun exportAllAsync() {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val groupId = uiState.value.selectedGroupId
                    val list = if (groupId.isEmpty() && uiState.value.searchQuery.isEmpty()) {
                        getServerGuidList("")
                    } else {
                        currentServers().map { it.guid }
                    }
                    val ret = shareNonCustomConfigsToClipboard(list)
                    if (ret > 0) {
                        toast(getString(R.string.title_export_config_count, ret))
                    } else {
                        toastError(R.string.toast_failure)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Export failed", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    private fun removeAllServerAsync() {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val count =
                        if (uiState.value.selectedGroupId.isEmpty() && uiState.value.searchQuery.isEmpty()) {
                            removeAllServer()
                        } else {
                            val guids = currentServers().map { it.guid }
                            guids.forEach { removeServer(it) }
                            guids.size
                        }
                    viewModelScope.launch(ioDispatcher) {
                        cacheMutex.withLock { groupDataCache.clear() }
                    }
                    setupGroupTab(forceRefresh = true)
                    toast(getString(R.string.title_del_config_count, count))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Delete all failed", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    private fun removeDuplicateServerAsync() {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val seen = HashSet<ProfileItem>()
                    val duplicates = ArrayList<String>()
                    currentServers().forEach { server ->
                        val profile = server.profile
                        if (!profile.configType.isComplexType()) {
                            val identity = profile.duplicateIdentity()
                            if (!seen.add(identity)) duplicates += server.guid
                        }
                    }
                    duplicates.forEach { removeServer(it) }
                    setupGroupTab(forceRefresh = true)
                    toast(getString(R.string.title_del_duplicate_config_count, duplicates.size))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Delete duplicate failed", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    private fun removeInvalidServerAsync() {
        launchLoading {
            withContext(ioDispatcher) {
                try {
                    val count = removeInvalidServerInternal()
                    viewModelScope.launch(ioDispatcher) {
                        cacheMutex.withLock { groupDataCache.clear() }
                        setupGroupTab(forceRefresh = true)
                    }
                    toast(getString(R.string.title_del_config_count, count))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    LogUtil.e(AppConfig.TAG, "Delete invalid failed", e)
                    toastError(R.string.toast_failure)
                }
            }
        }
    }

    private fun removeInvalidServerInternal(): Int {
        val visibleServersOnly =
            uiState.value.selectedGroupId.isNotEmpty() || uiState.value.searchQuery.isNotBlank()
        return if (visibleServersOnly) {
            currentServers().sumOf { server ->
                removeInvalidServer(server.guid)
            }
        } else {
            removeInvalidServersInGroup("")
        }
    }

    private fun sortBySpeedInternal() {
        val subs = if (uiState.value.selectedGroupId.isEmpty()) {
            getSubsList()
        } else {
            listOf(uiState.value.selectedGroupId)
        }
        subs.forEach { AngConfigManager.sortBySpeedForSub(it) }
    }

    /** Measures the selected server through the running tunnel; never runs in the background. */
    private fun testCurrentSpeed() {
        val state = _uiState.value
        if (!state.isRunning) {
            toast(R.string.toast_speed_connect_first)
            return
        }
        val guid = state.selectedGuid
        if (guid.isNullOrBlank()) {
            toast(R.string.toast_speed_connect_first)
            return
        }
        if (speedTestJob?.isActive == true) return

        speedTestJob = viewModelScope.launch {
            try {
                val bytesPerSecond = withContext(ioDispatcher) { ServerSpeedTester.measure() }
                if (bytesPerSecond <= 0L) {
                    toastError(R.string.toast_speed_failed)
                    return@launch
                }
                withContext(ioDispatcher) {
                    MmkvManager.encodeServerTestSpeedBytesPerSecond(guid, bytesPerSecond)
                    // Sorting by speed here keeps the manual action to a single tap.
                    sortBySpeedInternal()
                    cacheMutex.withLock { groupDataCache.clear() }
                }
                setupGroupTab(forceRefresh = true).join()
                toastSuccess(
                    app.getString(
                        R.string.toast_speed_result,
                        bytesPerSecond / 1024f / 1024f
                    )
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Current server speed test failed", error)
                toastError(R.string.toast_speed_failed)
            }
        }
    }

    fun subscriptionIdChanged(id: String) {
        if (_uiState.value.groups.none { it.id == id }) return
        if (id == AppConfig.HOME_GROUP_ID) {
            // Home is a virtual tab: show it without touching persisted selection or group caches.
            _uiState.update { it.copy(selectedGroupId = id) }
            return
        }
        mutableServerGroupState(id)
        if (uiState.value.selectedGroupId != id) {
            setSelectedSubscriptionId(id)
            _uiState.update { it.copy(selectedGroupId = id) }
        }
        selectedGroupLoadJob?.cancel()
        selectedGroupLoadJob = viewModelScope.launch(ioDispatcher) {
            try {
                updateGroupUi(id, loadGroup(id))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                LogUtil.e(AppConfig.TAG, "Failed to load selected group: $id", error)
            }
        }
    }

    fun reloadAllGroups(groupIds: List<String>) {
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch(preloadDispatcher) {
            val selected = uiState.value.selectedGroupId
            val order = buildList {
                if (selected in groupIds) add(selected)
                addAll(groupIds.filter { it != selected })
            }
            order.forEachIndexed { index, groupId ->
                ensureActive()
                if (index > 0) delay(32)
                updateGroupUi(groupId, loadGroup(groupId, forceRefresh = true))
            }
        }
    }

    fun filterConfig(keyword: String) {
        if (keyword == uiState.value.searchQuery) return
        savedStateHandle[SEARCH_QUERY_KEY] = keyword
        _uiState.update { it.copy(searchQuery = keyword) }
        filterJob?.cancel()
        filterJob = viewModelScope.launch(ioDispatcher) {
            delay(300)
            val snapshot = cacheMutex.withLock { groupDataCache.toMap() }
            ensureActive()
            snapshot.forEach { (groupId, servers) ->
                ensureActive()
                updateGroupUi(groupId, servers)
            }
            rebuildSearchResults()
        }
    }

    /**
     * Collects matches from every subscription so a search is not limited to the visible group.
     * Results live in a virtual group and are rebuilt whenever the query or filters change.
     */
    private suspend fun rebuildSearchResults() {
        val state = uiState.value
        val keyword = state.searchQuery.trim()
        if (keyword.isEmpty()) {
            mutableServerGroupState(SEARCH_RESULTS_GROUP_ID).value = ServerGroupUiState()
            return
        }
        state.groups.forEach { group ->
            currentCoroutineContext().ensureActive()
            loadGroup(group.id)
        }
        val servers = cacheMutex.withLock {
            val seen = HashSet<String>()
            groupDataCache.values.asSequence()
                .flatten()
                .filter { seen.add(it.guid) }
                .toList()
        }
        val matches = ServerProtocolFilter.apply(
            applyKeywordFilter(servers, keyword),
            state.selectedProtocolFilter
        ).filterNot { CoreSecurityPolicy.isRejectedByCore(it.profile) }
        mutableServerGroupState(SEARCH_RESULTS_GROUP_ID).value = ServerGroupUiState(
            servers = matches,
            rows = buildServerRows("", matches),
            isFiltered = true,
        )
    }

    fun selectProtocolFilter(protocol: String) {
        val normalized = protocol.trim()
        if (normalized == uiState.value.selectedProtocolFilter) return
        if (!MmkvManager.encodeSettings(AppConfig.PREF_PROTOCOL_FILTER, normalized)) {
            LogUtil.e(AppConfig.TAG, "Failed to persist protocol filter")
        }
        _uiState.update { it.copy(selectedProtocolFilter = normalized) }
        filterJob?.cancel()
        filterJob = viewModelScope.launch(ioDispatcher) {
            val snapshot = cacheMutex.withLock { groupDataCache.toMap() }
            ensureActive()
            snapshot.forEach { (groupId, servers) ->
                ensureActive()
                updateGroupUi(groupId, servers)
            }
            rebuildSearchResults()
        }
    }

    fun updateSelectedGuid(guid: String) {
        setSelectServer(guid)
        // A manual pick also moves the home page's cloud to the owning group; the node itself is
        // never replaced here, so the user's choice stands.
        val groupId = MmkvManager.decodeServerConfig(guid)
            ?.subscriptionId
            ?.ifEmpty { AppConfig.DEFAULT_SUBSCRIPTION_ID }
            ?.takeIf { id -> id != AppConfig.HOME_GROUP_ID && uiState.value.groups.any { it.id == id } }
        if (groupId != null && groupId != uiState.value.homeTargetGroupId) {
            MmkvManager.encodeSettings(AppConfig.PREF_HOME_TARGET_GROUP, groupId)
            _uiState.update { it.copy(selectedGuid = guid, homeTargetGroupId = groupId) }
        } else {
            _uiState.update { it.copy(selectedGuid = guid) }
        }
    }

    fun refreshSelectedGuid() {
        _uiState.update { it.copy(selectedGuid = getSelectServer()) }
    }

    fun removeServerAndRefresh(guid: String) {
        if (guid == uiState.value.selectedGuid) {
            toast(R.string.toast_action_not_allowed)
            return
        }
        viewModelScope.launch(ioDispatcher) {
            removeServer(guid)
            cacheMutex.withLock { groupDataCache.clear() }
            setupGroupTab(forceRefresh = true).join()
        }
    }

    private fun moveServer(action: MainAction.MoveServer) {
        val groupId = action.groupId
        val groupFlow = groupUiFlows[groupId] ?: return
        val current = groupFlow.value
        if (!current.canReorder(groupId, uiState.value.searchQuery)) return
        groupFlow.value = current.moveServer(action.fromGuid, action.toGuid) ?: return
        // Keep immediate D-pad feedback, but apply queued moves by GUID to the stored index.
        val previousPersistenceJob = serverOrderPersistenceJobs[groupId]
        serverOrderPersistenceJobs[groupId] = viewModelScope.launch {
            previousPersistenceJob?.join()
            val saved = withContext(ioDispatcher) {
                try {
                    val order = moveServerInGroup(groupId, action.fromGuid, action.toGuid)
                    cacheMutex.withLock {
                        val cached = groupDataCache.remove(groupId)?.associateBy { it.guid }
                        if (order != null && cached != null && order.size == cached.size && order.all(cached::containsKey)) {
                            groupDataCache[groupId] = order.map(cached::getValue)
                        }
                    }
                    order != null
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    LogUtil.e(AppConfig.TAG, "Failed to save profile order for group: $groupId", error)
                    false
                }
            }
            if (serverOrderPersistenceJobs[groupId] == coroutineContext[Job]) {
                serverOrderPersistenceJobs.remove(groupId)
                if (!saved) setupGroupTab(forceRefresh = true)
            }
        }
    }

    // ---------- Testing ----------
    fun cancelAllPing() {
        speedTestJob?.cancel()
        bulkTestJobs.values.forEach { it.cancel() }
        bulkTestJobs.clear()
        testRequests.cancelBulks()
        testRequests.invalidateCurrent()
        abortStartupLatencyTest()
        cancelPendingTestResults()
        resetTestStatus()
        cancelAllPingService()
    }

    private fun resetTestStatus() {
        _uiState.update {
            it.copy(
                isTesting = testRequests.isTesting,
                status = if (testRequests.isTesting) MainStatus.Testing
                else if (it.isRunning) MainStatus.Connected else MainStatus.Disconnected
            )
        }
    }

    fun testAllRealPing(onlyTcp: Boolean = false) {
        abortStartupLatencyTest()
        startBulkTest(
            groupId = uiState.value.selectedGroupId,
            servers = currentServers(),
            onlyTcp = onlyTcp,
            visibleOnly = uiState.value.searchQuery.isNotEmpty()
        )
    }

    private fun startBulkTest(
        groupId: String,
        servers: List<ServersCache>,
        onlyTcp: Boolean,
        visibleOnly: Boolean,
        cancelExisting: Boolean = true
    ) {
        if (cancelExisting) cancelAllPing()
        if (servers.isEmpty()) {
            return
        }
        val serverGuids = servers.map { it.guid }
        mutableServerGroupState(groupId).update { current ->
            current.copy(
                servers = current.servers.map { server ->
                    if (server.testDelayMillis == 0L) server
                    else server.copy(testDelayMillis = 0L)
                },
                rows = current.rows.map { row ->
                    if (row.testDelayMillis == 0L) row
                    else row.copy(testDelayMillis = 0L)
                }
            )
        }
        val request = testRequests.beginBulk(groupId)
        val message = TestServiceMessage(
            key = AppConfig.MSG_MEASURE_CONFIG_START,
            subscriptionId = groupId,
            serverGuids = if (visibleOnly) serverGuids else emptyList(),
            onlyTcp = onlyTcp
        )
        _uiState.update {
            it.copy(
                isTesting = true,
                status = MainStatus.Testing
            )
        }
        val job = viewModelScope.launch {
            withContext(ioDispatcher) {
                clearAllTestDelayResults(serverGuids)
                val resetGuids = serverGuids.toHashSet()
                cacheMutex.withLock {
                    groupDataCache[groupId]?.let { cached ->
                        groupDataCache[groupId] = cached.map { server ->
                            if (server.guid !in resetGuids || server.testDelayMillis == 0L) server
                            else server.copy(testDelayMillis = 0L)
                        }
                    }
                }
            }
            sendMsg2TestService(message, request.id)
        }
        bulkTestJobs[request.id] = job
        job.invokeOnCompletion { bulkTestJobs.remove(request.id) }
    }

    /**
     * Runs once per process start: several groups are measured in parallel and each one is sorted
     * as soon as its results are in, so the fastest node sits on top without a full serial pass.
     */
    private fun scheduleStartupLatencyTest() {
        if (startupTestScheduled) return
        startupTestScheduled = true
        if (!MmkvManager.decodeSettingsBool(AppConfig.PREF_STARTUP_AUTO_TEST, true)) return
        viewModelScope.launch {
            delay(STARTUP_LATENCY_TEST_DELAY_MS)
            if (uiState.value.isTesting) return@launch
            if (isBackgroundWorkPaused()) return@launch
            startupTestQueue.clear()
            startupTestQueue.addAll(
                uiState.value.groups.map { it.id }
                    .filter { it.isNotEmpty() && it != AppConfig.HOME_GROUP_ID }
            )
            startNextStartupLatencyTest()
        }
    }

    private fun startNextStartupLatencyTest() {
        while (startupGroupsInFlight.size < STARTUP_TEST_PARALLEL_GROUPS) {
            if (isBackgroundWorkPaused()) return
            val groupId = startupTestQueue.removeFirstOrNull() ?: return
            if (groupId in startupGroupsInFlight) continue
            startupGroupsInFlight += groupId
            autoTestGroupIds += groupId
            viewModelScope.launch(ioDispatcher) {
                val servers = loadGroup(groupId)
                withContext(Dispatchers.Main.immediate) {
                    if (groupId !in startupGroupsInFlight) return@withContext
                    if (servers.isEmpty()) {
                        startupGroupsInFlight.remove(groupId)
                        autoTestGroupIds.remove(groupId)
                        startNextStartupLatencyTest()
                    } else {
                        startBulkTest(
                            groupId = groupId,
                            servers = servers,
                            onlyTcp = false,
                            visibleOnly = false,
                            cancelExisting = false
                        )
                    }
                }
            }
        }
    }

    private fun abortStartupLatencyTest() {
        startupTestQueue.clear()
        startupGroupsInFlight.clear()
        autoTestGroupIds.clear()
    }

    private fun cancelPendingTestResults() {
        testResultFlushJob?.cancel()
        testResultFlushJob = null
        pendingTestResults.clear()
    }

    fun testCurrentServerRealPing() {
        if (!uiState.value.isRunning) return
        _uiState.update { it.copy(isTesting = true, status = MainStatus.Testing) }
        testCurrentServerRealPingService("")
    }

    private suspend fun onTestsFinished(requestId: String) {
        val request = testRequests.completeBulk(requestId) ?: return
        resetTestStatus()
        val isStartupGroup = autoTestGroupIds.remove(request.groupId)
        withContext(ioDispatcher) {
            cacheMutex.withLock { groupDataCache.remove(request.groupId) }
            sortByTestResultsForSub(request.groupId)
            // The aggregated group holds every imported node and its rows were already re-ordered
            // from the streamed results, so re-decoding thousands of profiles here would only freeze
            // the list again after the run.
            if (request.groupId.isNotEmpty()) {
                updateGroupUi(request.groupId, loadGroup(request.groupId, forceRefresh = true))
            }
            autoSwitchToFastestIfNeeded(request.groupId)
        }
        if (isStartupGroup) {
            startupGroupsInFlight.remove(request.groupId)
            withContext(Dispatchers.Main.immediate) {
                startNextStartupLatencyTest()
            }
        }
    }

    /**
     * Opt-in failover: after a latency run, move to the fastest usable server of the group when the
     * selected one is missing from it or measured as unreachable. Disabled by default.
     */
    private suspend fun autoSwitchToFastestIfNeeded(groupId: String) {
        if (!MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_SWITCH_NODE, false)) return
        val usable = loadGroup(groupId)
            .filterNot { CoreSecurityPolicy.isRejectedByCore(it.profile) }
            .filter { it.testDelayMillis > 0L }
        val fastest = usable.minByOrNull { it.testDelayMillis } ?: return
        val current = getSelectServer()
        if (current == fastest.guid) return
        // Keep the user's choice while it is still present and reachable in this group.
        if (current != null && usable.any { it.guid == current }) return
        setSelectServer(fastest.guid)
        _uiState.update { it.copy(selectedGuid = fastest.guid) }
        if (CoreServiceManager.isRunning()) {
            MessageHelper.sendMsg2Service(app, AppConfig.MSG_STATE_RESTART, "")
        }
        LogUtil.i(AppConfig.TAG, "Auto switched to fastest server in group $groupId")
    }

    /**
     * Picks the cloud/subscription the home page connects to, then pre-selects that group's fastest
     * measured server so the single connect button is enough.
     */
    fun selectHomeTargetGroup(groupId: String) {
        if (uiState.value.groups.none { it.id == groupId }) return
        MmkvManager.encodeSettings(AppConfig.PREF_HOME_TARGET_GROUP, groupId)
        _uiState.update { it.copy(homeTargetGroupId = groupId) }
        viewModelScope.launch(ioDispatcher) {
            val servers = loadGroup(groupId)
                .filterNot { CoreSecurityPolicy.isRejectedByCore(it.profile) }
            // Prefer the fastest measured node; an untested group still needs a usable target.
            val best = servers
                .filter { it.testDelayMillis > 0L }
                .minByOrNull { it.testDelayMillis }
                ?: servers.firstOrNull() ?: return@launch
            if (getSelectServer() == best.guid) return@launch
            setSelectServer(best.guid)
            _uiState.update { it.copy(selectedGuid = best.guid) }
            if (CoreServiceManager.isRunning()) {
                MessageHelper.sendMsg2Service(app, AppConfig.MSG_STATE_RESTART, "")
            }
        }
    }

    fun triggerLocateSelectedServer() {
        viewModelScope.launch(ioDispatcher) {
            val selected = getSelectServer() ?: return@launch
            val profile = decodeServerConfig(selected) ?: return@launch
            val groupId = locateProfileGroupId(profile.subscriptionId, uiState.value.groups) ?: return@launch
            updateGroupUi(groupId, loadGroup(groupId))
            if (_uiState.value.selectedGroupId != groupId) {
                setSelectedSubscriptionId(groupId)
            }
            val target = LocateTarget(groupId, selected)
            _uiState.update {
                it.copy(selectedGroupId = groupId, locateTarget = target)
            }
        }
    }

    private fun consumeLocateTarget(target: LocateTarget) {
        _uiState.update { state ->
            if (state.locateTarget == target) state.copy(locateTarget = null) else state
        }
    }

    // ---------- Running state ----------
    /**
     * Battery saver: a connected node must not keep pulling subscriptions or measuring latency in
     * the background. Manual test/update actions stay available.
     */
    private fun isBackgroundWorkPaused(): Boolean =
        (uiState.value.isRunning || CoreServiceManager.isRunning()) &&
            MmkvManager.decodeSettingsBool(AppConfig.PREF_PAUSE_ON_CONNECT, true)

    /** Stops an automatic latency pass that is already queued or in flight after a connect. */
    private fun pauseBackgroundWorkWhileConnected() {
        if (!isBackgroundWorkPaused()) return
        val startupTestActive = startupTestQueue.isNotEmpty() ||
            startupGroupsInFlight.isNotEmpty() ||
            autoTestGroupIds.isNotEmpty()
        if (!startupTestActive) return
        cancelAllPing()
        LogUtil.i(AppConfig.TAG, "Background latency testing stopped: node enabled")
    }

    private fun updateRunningState(running: Boolean, clearTestingText: Boolean = true) {
        if (!running || clearTestingText) testRequests.invalidateCurrent()
        _uiState.update { state ->
            state.copy(
                isRunning = running,
                isTesting = testRequests.isTesting,
                status = if (!clearTestingText && state.isRunning == running) state.status
                else if (running) MainStatus.Connected else MainStatus.Disconnected
            )
        }
        if (running) pauseBackgroundWorkWhileConnected()
    }

    override fun onCleared() {
        setupGroupJob?.cancel()
        preloadJob?.cancel()
        selectedGroupLoadJob?.cancel()
        reloadJob?.cancel()
        filterJob?.cancel()
        cancelAllPing()
        unregisterServiceReceiver()
        super.onCleared()
    }

    // ---------- Encapsulated Storage Helpers ----------
    private fun getSelectedSubscriptionId(): String =
        MmkvManager.decodeSettingsString(AppConfig.CACHE_SUBSCRIPTION_ID, "").orEmpty()

    private fun setSelectedSubscriptionId(id: String) {
        MmkvManager.encodeSettings(AppConfig.CACHE_SUBSCRIPTION_ID, id)
    }

    private fun getSelectServer(): String? =
        MmkvManager.getSelectServer()

    private fun setSelectServer(guid: String) {
        MmkvManager.setSelectServer(guid)
    }

    private fun getConfirmRemove(): Boolean =
        MmkvManager.decodeSettingsBool(AppConfig.PREF_CONFIRM_REMOVE, false)

    private fun getDoubleColumnDisplay(): Boolean =
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DOUBLE_COLUMN_DISPLAY, false)

    private fun decodeServerConfig(guid: String): ProfileItem? =
        MmkvManager.decodeServerConfig(guid)

    private fun decodeAffiliationInfo(guid: String): ServerAffiliationInfo? =
        MmkvManager.decodeServerAffiliationInfo(guid)

    private fun decodeSubscription(id: String) =
        MmkvManager.decodeSubscription(id)

    private fun removeServer(guid: String) =
        MmkvManager.removeServer(guid)

    private fun removeAllServer(): Int =
        MmkvManager.removeAllServer()

    private fun removeInvalidServer(guid: String): Int =
        MmkvManager.removeInvalidServer(guid)

    private fun moveServerInGroup(groupId: String, fromGuid: String, toGuid: String) =
        MmkvManager.moveServerInGroup(groupId, fromGuid, toGuid)

    private fun clearAllTestDelayResults(guids: List<String>) =
        MmkvManager.clearAllTestDelayResults(guids)

    private fun getSubsList(): List<String> =
        MmkvManager.decodeSubsList()

    private fun initAssets() {
        SettingsManager.initAssets(app, app.assets)
    }

    private fun getSubscriptions(): List<SubscriptionCache> {
        val result = mutableListOf<SubscriptionCache>()
        val builtinCloudEnabled =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_ENABLE_BUILTIN_CLOUD, false)
        if (MmkvManager.decodeSettingsBool(AppConfig.PREF_GROUP_ALL_DISPLAY)) {
            result += SubscriptionCache(
                guid = "",
                subscription = SubscriptionItem().apply {
                    remarks = getString(R.string.filter_config_all)
                }
            )
        }
        result += MmkvManager.decodeSubscriptions().filter { subscription ->
            AppConfig.shouldShowCloudSubscription(subscription.subscription.url, builtinCloudEnabled)
        }
        return result
    }

    private fun getServerGuidList(groupId: String): List<String> =
        if (groupId.isEmpty()) {
            // The aggregated group is the inventory of everything imported, including nodes of a
            // cloud whose switch is currently off.
            MmkvManager.decodeAllServerList()
        } else {
            MmkvManager.decodeServerList(groupId)
        }

    private fun removeInvalidServersInGroup(groupId: String): Int =
        if (groupId.isEmpty()) {
            MmkvManager.removeInvalidServer("")
        } else {
            getServerGuidList(groupId).sumOf { MmkvManager.removeInvalidServer(it) }
        }

    private fun sortByTestResultsForSub(subId: String) {
        AngConfigManager.sortByTestResultsForSub(subId)
    }

    private fun importBatchConfigFromText(
        server: String?,
        subscriptionId: String,
        updateUI: Boolean
    ): Pair<Int, Int> = AngConfigManager.importBatchConfig(server, subscriptionId, updateUI)


    private fun shareNonCustomConfigsToClipboard(guids: List<String>): Int =
        AngConfigManager.shareNonCustomConfigsToClipboard(app, guids)

    private fun share2QRCode(guid: String): Bitmap? =
        AngConfigManager.share2QRCode(guid)

    private fun sendMsg2TestService(msg: TestServiceMessage, requestId: String? = null) {
        MessageHelper.sendMsg2TestService(app, msg, requestId)
    }

    private fun cancelAllPingService() {
        sendMsg2TestService(
            TestServiceMessage(key = AppConfig.MSG_MEASURE_CONFIG_CANCEL)
        )
    }

    private fun testCurrentServerRealPingService(requestId: String) {
        MessageHelper.sendMsg2ServiceForResult(app, AppConfig.MSG_MEASURE_DELAY, requestId) { handled ->
            if (!handled) {
                viewModelScope.launch {
                    _uiState.update { it.copy(isTesting = false) }
                }
            }
        }
    }

    // ---------- Factory ----------
    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
                return MainViewModel(application, extras.createSavedStateHandle()) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }

    private companion object {
        const val SEARCH_QUERY_KEY = "main_search_query"
        const val TEST_RESULT_FLUSH_INTERVAL_MS = 500L
        const val STARTUP_LATENCY_TEST_DELAY_MS = 1200L
        const val FIRST_RUN_CLOUD_SYNC_DELAY_MS = 2000L
        const val STARTUP_TEST_PARALLEL_GROUPS = 4
        const val STARTUP_REFRESH_PARALLELISM = 2

        /**
         * Pages the pager keeps composed on either side of the current one. Preloading further would
         * decode the nodes of every cloud at launch for a page the user cannot reach without first
         * selecting it, which then loads the group on demand anyway.
         */
        const val PRELOAD_MAX_DISTANCE = 1

        /** One refresh + latency pass per process; recreating the activity must not repeat it. */
        @Volatile
        var processStartupWorkStarted = false
    }
}
