package com.v2ray.ang.vm

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.dto.SubscriptionUpdateMessage
import com.v2ray.ang.dto.entities.SubscriptionCache
import com.v2ray.ang.dto.entities.SubscriptionItem
import com.v2ray.ang.extension.moveItem
import com.v2ray.ang.handler.CloudSourceRegistry
import com.v2ray.ang.handler.CloudSubscriptionFetcher
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsChangeManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.handler.SubscriptionUpdater
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.LogUtil
import com.v2ray.ang.util.QRCodeDecoder
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SubscriptionsViewModel private constructor(application: Application, loadImmediately: Boolean) : BaseViewModel(application) {
    constructor(application: Application) : this(application, true)

    companion object {
        internal val deferredLoadFactory = viewModelFactory {
            initializer { SubscriptionsViewModel(checkNotNull(this[APPLICATION_KEY]), loadImmediately = false) }
        }
    }

    private var qrCodeJob: Job? = null
    private val _qrCode = MutableStateFlow<Bitmap?>(null)
    internal val qrCode = _qrCode.asStateFlow()
    private val subscriptions: MutableList<SubscriptionCache> =
        if (loadImmediately) MmkvManager.decodeSubscriptions().toMutableList() else mutableListOf()

    private val _subsFlow = MutableStateFlow(subscriptions.toList())
    val subsFlow: StateFlow<List<SubscriptionCache>> = _subsFlow.asStateFlow()
    private val storage = Mutex()

    internal fun reloadInBackground() = editStoredList("reload") { reload() }

    internal fun setEnabled(subId: String, enabled: Boolean) = editStoredList("set enabled", subId) {
        val current = MmkvManager.decodeSubscription(subId) ?: return@editStoredList
        update(subId, current.copy(enabled = enabled))
    }

    internal fun moveById(fromId: String, toId: String) = editStoredList("move", fromId) {
        move(subscriptions.indexOfFirst { it.guid == fromId }, subscriptions.indexOfFirst { it.guid == toId })
    }

    internal fun removeInBackground(subId: String) = editStoredList("remove", subId) {
        // Deleting the last group can create a replacement Default group.
        if (remove(subId)) reload()
    }

    private fun editStoredList(operation: String, id: String? = null, edit: () -> Unit) =
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                // An edit queued before an onResume reload must be visible to that reload.
                storage.withLock { withContext(Dispatchers.IO) { edit() } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LogUtil.e(AppConfig.TAG, "Subscription list: $operation failed (group=$id)", e)
                toastError(R.string.toast_failure)
            }
        }

    fun getAll(): List<SubscriptionCache> = subscriptions.toList()

    fun reload() {
        subscriptions.clear()
        subscriptions.addAll(MmkvManager.decodeSubscriptions())
        _subsFlow.value = subscriptions.toList()
    }

    fun remove(subId: String): Boolean {
        val changed = subscriptions.removeAll { it.guid == subId }
        if (changed) {
            SettingsManager.removeSubscriptionWithDefault(subId)
            SettingsChangeManager.makeSetupGroupTab()
        }
        _subsFlow.value = subscriptions.toList()
        return changed
    }

    fun update(subId: String, item: SubscriptionItem) {
        val idx = subscriptions.indexOfFirst { it.guid == subId }
        if (idx >= 0) {
            subscriptions[idx] = SubscriptionCache(subId, item)
            MmkvManager.encodeSubscription(subId, item)
        }
        _subsFlow.value = subscriptions.toList()
    }

    internal fun shareQRCode(url: String) {
        dismissQRCode()
        qrCodeJob = viewModelScope.launch {
            val bitmap = withContext(Dispatchers.Default) { QRCodeDecoder.createQRCode(url) }
            if (bitmap == null) toastError(R.string.toast_failure)
            _qrCode.value = bitmap
        }
    }

    fun shareClipboard(url: String) {
        Utils.setClipboard(app, url)
        toastSuccess(R.string.toast_success)
    }

    internal fun dismissQRCode() {
        qrCodeJob?.cancel()
        qrCodeJob = null
        _qrCode.value = null
    }

    fun move(fromPosition: Int, toPosition: Int) {
        if (subscriptions.moveItem(fromPosition, toPosition)) {
            MmkvManager.encodeSubsList(subscriptions.mapTo(mutableListOf()) { it.guid })
            SettingsChangeManager.makeSetupGroupTab()
            _subsFlow.value = subscriptions.toList()
        }
    }

    fun updateSubscriptionsOnly(subId: String? = null) {
        SubscriptionUpdateViewModel(app).updateSubscriptionsOnly(
            subId = subId,
            onLoadingStateChanged = { loading -> setLoading(loading) },
            onUpdated = { reload() }
        )
    }

    /**
     * Creates the built-in "云端 1" subscription when missing, then syncs it from the cloud source.
     */
    fun syncCloudSubscription() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL, AppConfig.CLOUD_SUB_REMARKS)
    }

    /**
     * Creates the built-in "云端 2" subscription when missing, then syncs the GitHub free-node list.
     */
    fun syncCloudSubscription2() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_2, AppConfig.CLOUD_SUB_REMARKS_2)
    }

    /**
     * Creates the built-in "云端 3" subscription when missing, then syncs the GitHub free-node list.
     */
    fun syncCloudSubscription3() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_3, AppConfig.CLOUD_SUB_REMARKS_3)
    }

    /**
     * Creates the built-in "云端 4" subscription when missing, then syncs the GitHub free-node list.
     */
    fun syncCloudSubscription4() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_4, AppConfig.CLOUD_SUB_REMARKS_4)
    }

    /**
     * Creates the built-in "云端 5" subscription when missing, then syncs the GitHub free-node list.
     */
    fun syncCloudSubscription5() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_5, AppConfig.CLOUD_SUB_REMARKS_5)
    }

    /**
     * Creates the built-in "云端 6" subscription when missing, then syncs the GitHub free-node list.
     */
    fun syncCloudSubscription6() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_6, AppConfig.CLOUD_SUB_REMARKS_6)
    }

    /**
     * Creates the built-in "云端 7" subscription when missing, then syncs the Cloudflare free-node
     * list. The host rejects mainland requests, so this update relies on the local proxy relay.
     */
    fun syncCloudSubscription7() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_7, AppConfig.CLOUD_SUB_REMARKS_7)
    }

    /** Creates and syncs "云端 8", the verified GitHub free-node list. */
    fun syncCloudSubscription8() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_8, AppConfig.CLOUD_SUB_REMARKS_8)
    }

    /** Creates and syncs "云端 9", the aggregated GitHub free-node list. */
    fun syncCloudSubscription9() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_9, AppConfig.CLOUD_SUB_REMARKS_9)
    }

    /** Creates and syncs "云端 10", the merged proxypool node-pool subscriptions. */
    fun syncCloudSubscription10() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_10, AppConfig.CLOUD_SUB_REMARKS_10)
    }

    /** Creates and syncs "云端 11", the large mixed-protocol aggregator. */
    fun syncCloudSubscription11() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_11, AppConfig.CLOUD_SUB_REMARKS_11)
    }

    /** Creates and syncs "云端 12", the nodes.zhuhai.uk node list. */
    fun syncCloudSubscription12() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_12, AppConfig.CLOUD_SUB_REMARKS_12)
    }

    /** Creates and syncs "云端 13", the nodesfree.github.io subscription. */
    fun syncCloudSubscription13() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_13, AppConfig.CLOUD_SUB_REMARKS_13)
    }

    /** Creates and syncs "云端 14", the mixed-protocol V2rayCollector list. */
    fun syncCloudSubscription14() {
        syncCloudSubscription(AppConfig.CLOUD_SUB_URL_14, AppConfig.CLOUD_SUB_REMARKS_14)
    }

    /**
     * One tap for a fresh install: creates every built-in cloud that is missing and downloads all of
     * them through the subscription service, which shows the progress in a notification and applies
     * the post-update test and sort settings.
     */
    fun syncAllCloudSubscriptions() {
        MmkvManager.encodeSettings(AppConfig.PREF_ENABLE_BUILTIN_CLOUD, true)
        SettingsManager.repointCloudSubscriptionUrls()
        val existingUrls = MmkvManager.decodeSubscriptions().map { it.subscription.url }.toSet()
        CloudSubscriptionFetcher.sources()
            .filter { it.url !in existingUrls }
            .forEach { source ->
                MmkvManager.encodeSubscription(
                    "",
                    SubscriptionItem(
                        remarks = source.remarks,
                        url = source.url,
                        autoUpdate = true,
                        updateInterval = 360,
                    )
                )
            }
        reload()

        val subIds = MmkvManager.decodeSubscriptions()
            .filter { AppConfig.isBuiltinCloudSubscriptionUrl(it.subscription.url) }
            .map { it.guid }
        if (subIds.isEmpty()) {
            toastError(R.string.toast_failure)
            return
        }
        SettingsChangeManager.makeSetupGroupTab()
        MessageHelper.sendMsg2SubscriptionService(
            app,
            SubscriptionUpdateMessage(AppConfig.MSG_SUB_UPDATE_START, true, subIds)
        )
    }

    private fun syncCloudSubscription(url: String, remarks: String) {
        // A source replaced in the published manifest must win over the packaged URL.
        val targetUrl = CloudSourceRegistry.currentUrl(url) ?: url
        if (!AppConfig.shouldShowCloudSubscription(
                targetUrl,
                MmkvManager.decodeSettingsBool(AppConfig.PREF_ENABLE_BUILTIN_CLOUD, false)
            )
        ) {
            return
        }
        val existing = MmkvManager.decodeSubscriptions()
            .firstOrNull { it.subscription.url == targetUrl }
        val subId = existing?.guid ?: run {
            MmkvManager.encodeSubscription(
                "",
                SubscriptionItem(
                    remarks = remarks,
                    url = targetUrl,
                    autoUpdate = true,
                    updateInterval = 360,
                )
            )
            MmkvManager.decodeSubscriptions()
                .firstOrNull { it.subscription.url == targetUrl }?.guid
        }
        if (subId == null) {
            toastError(R.string.toast_failure)
            return
        }
        SubscriptionUpdater.cancelOne(app, subId)
        reload()
        updateSubscriptionsOnly(subId)
    }
}
