package com.v2ray.ang.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.core.CoreNativeManager
import com.v2ray.ang.dto.RealPingEvent
import com.v2ray.ang.dto.RealPingResult
import com.v2ray.ang.dto.TestServiceMessage
import com.v2ray.ang.enums.NotificationChannelType
import com.v2ray.ang.extension.serializable
import com.v2ray.ang.handler.AngConfigManager
import com.v2ray.ang.handler.AppLocaleManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SettingsManager
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.helper.NotificationHelper
import com.v2ray.ang.util.LogUtil
import java.util.concurrent.ConcurrentHashMap

class CoreTestService : Service() {

    override fun attachBaseContext(newBase: Context?) {
        super.attachBaseContext(newBase?.let(AppLocaleManager::localizedContext))
    }

    // manage active batch workers so each batch is independent and cancellable
    private val activeWorkers = ConcurrentHashMap<RealPingWorkerService, String>()

    // Latest finished count per batch, so the reported progress covers the whole run instead of
    // jumping between the counters of the parallel batches.
    private val progressByWorker = ConcurrentHashMap<RealPingWorkerService, Int>()
    private var runTotal = 0
    private var lastProgressAtMs = 0L
    private val cancelAction by lazy {
        val intent = Intent(this, CoreTestService::class.java).putExtra(
            "content",
            TestServiceMessage(AppConfig.MSG_MEASURE_CONFIG_CANCEL)
        )
        val pendingIntent = PendingIntent.getService(
            this,
            NotificationChannelType.CORE_TEST.notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        NotificationCompat.Action.Builder(
            R.drawable.ic_stop_24dp,
            getString(R.string.action_cancel),
            pendingIntent
        ).build()
    }

    /**
     * Initializes the V2Ray environment.
     */
    override fun onCreate() {
        super.onCreate()
        CoreNativeManager.initCoreEnv(this)
    }

    /**
     * Binds the service.
     * @param intent The intent.
     * @return The binder.
     */
    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    /**
     * Cleans up resources when the service is destroyed.
     */
    override fun onDestroy() {
        LogUtil.i(AppConfig.TAG, "CoreTestService is being destroyed, cancelling ${activeWorkers.size} active workers")
        cancelWorkers()
        NotificationHelper.stopForeground(this)
        super.onDestroy()
    }

    /**
     * Handles the start command for the service.
     * @param intent The intent.
     * @param flags The flags.
     * @param startId The start ID.
     * @return The start mode.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NotificationHelper.startForeground(
            this,
            NotificationChannelType.CORE_TEST,
            getString(R.string.app_name),
            getString(R.string.title_real_ping_all_server),
            cancelAction
        )
        val message = intent?.serializable<TestServiceMessage>("content")
        if (message == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        when (message.key) {
            AppConfig.MSG_MEASURE_CONFIG_START -> handleMeasureStart(
                message, startId, intent.getStringExtra(MessageHelper.EXTRA_REQUEST_ID).orEmpty()
            )

            AppConfig.MSG_MEASURE_CONFIG_CANCEL -> handleMeasureCancel()
            else -> {
                NotificationHelper.stopForeground(this); stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    private fun handleMeasureStart(message: TestServiceMessage, startId: Int, requestId: String) {
        LogUtil.i(AppConfig.TAG, "CoreTestService starting worker   subscription ${message.subscriptionId}")

        val guidsList = when {
            message.serverGuids.isNotEmpty() -> message.serverGuids
            message.subscriptionId.isNotEmpty() -> MmkvManager.decodeServerList(message.subscriptionId)
            else -> MmkvManager.decodeAllServerList()
        }

        if (guidsList.isNotEmpty()) {
            runTotal = guidsList.size
            lastProgressAtMs = 0L
            progressByWorker.clear()
            // A cloud-wide run holds thousands of servers; several batches probe in parallel so the
            // aggregated group finishes in a fraction of one serial pass. The largest runs are split
            // further and get twice the configured probe budget, because a fixed four-way split of
            // every imported cloud would still take many minutes.
            val batchCount = when {
                guidsList.size >= HUGE_RUN_MIN_SIZE -> HUGE_RUN_BATCHES
                guidsList.size >= PARALLEL_BATCH_MIN_SIZE -> PARALLEL_BATCHES
                else -> 1
            }
            val batchSize = (guidsList.size + batchCount - 1) / batchCount
            val batches = if (batchCount > 1) {
                guidsList.chunked(batchSize.coerceAtLeast(1))
            } else {
                listOf(guidsList)
            }
            val configuredConcurrency = SettingsManager.getRealPingConcurrency()
            // Split the budget across the batches instead of multiplying it per batch, so several
            // batches do not start as many native probes each on one device.
            val probeBudget = if (guidsList.size >= HUGE_RUN_MIN_SIZE) {
                (configuredConcurrency * 2).coerceAtMost(MAX_RUN_CONCURRENCY)
            } else {
                configuredConcurrency
            }
            val perBatchConcurrency = (probeBudget / batches.size).coerceAtLeast(4)
            batches.forEach { batch ->
                lateinit var worker: RealPingWorkerService
                worker = RealPingWorkerService(
                    context = this,
                    guids = batch,
                    onlyTcp = message.onlyTcp,
                    concurrencyOverride = perBatchConcurrency,
                    onEvent = { event ->
                        if (activeWorkers.containsKey(worker)) {
                            handleWorkerEvent(worker, event, message, requestId) {
                                // The finished batch keeps its count so the aggregate never steps back.
                                activeWorkers.remove(worker)
                            }
                        }
                    }
                )
                activeWorkers[worker] = requestId
                worker.start()
            }
        } else {
            MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_CANCEL, "", requestId)
            NotificationHelper.stopForeground(this)
            stopSelf(startId)
        }
    }

    private fun handleWorkerEvent(
        worker: RealPingWorkerService,
        event: RealPingEvent,
        message: TestServiceMessage,
        requestId: String,
        onWorkerDone: () -> Unit
    ) {
        when (event) {
            is RealPingEvent.Progress -> {
                progressByWorker[worker] = event.done
                // One event per finished node would redraw and broadcast hundreds of times a second
                // on a cloud run; the displayed counter only needs a steady monotonic update. The
                // last node of a batch always updates, so the counter can reach the run total.
                val now = SystemClock.elapsedRealtime()
                val batchFinished = event.done >= event.total
                if (!batchFinished && now - lastProgressAtMs < PROGRESS_THROTTLE_MS) {
                    return
                }
                lastProgressAtMs = now
                val text = "${progressByWorker.values.sum()} / $runTotal"
                NotificationHelper.updateNotification(
                    channelType = NotificationChannelType.CORE_TEST,
                    context = this,
                    title = getString(R.string.app_name),
                    content = getString(R.string.connection_running_task_left, text)
                )
                MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_NOTIFY, text, requestId)
            }

            is RealPingEvent.Result -> {
                MmkvManager.encodeServerTestDelayMillis(event.guid, event.delayMillis)
                MessageHelper.sendMsg2UI(
                    this,
                    AppConfig.MSG_MEASURE_CONFIG_SUCCESS,
                    RealPingResult(event.guid, event.delayMillis),
                    requestId,
                )
            }

            is RealPingEvent.Finish -> {
                if (message.subscriptionId.isNotEmpty()) {
                    if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_REMOVE_INVALID_AFTER_TEST, false)) {
                        AngConfigManager.removeInvalidServer(message.subscriptionId)
                    }

                    if (MmkvManager.decodeSettingsBool(AppConfig.PREF_AUTO_SORT_AFTER_TEST, false)) {
                        AngConfigManager.sortByTestResultsForSub(message.subscriptionId)
                    }
                }

                onWorkerDone()
                // Only the last parallel batch reports completion, so the UI keeps testing state
                // until every node of the group has a result.
                if (activeWorkers.isEmpty()) {
                    MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_FINISH, event.status, requestId)
                    NotificationHelper.stopForeground(this)
                    stopSelf()
                }
            }
        }
    }

    private fun handleMeasureCancel() {
        LogUtil.i(AppConfig.TAG, "CoreTestService received cancel message, cancelling ${activeWorkers.size} active workers")
        cancelWorkers()
        NotificationHelper.stopForeground(this)
        stopSelf()
    }

    private fun cancelWorkers() {
        // Reply for each cancelled request, never for a newer UI request that has not started here.
        activeWorkers.entries.toList().forEach { (worker, requestId) ->
            if (activeWorkers.remove(worker, requestId)) {
                worker.cancel()
                MessageHelper.sendMsg2UI(this, AppConfig.MSG_MEASURE_CONFIG_CANCEL, "", requestId)
            }
        }
    }

    private companion object {
        /** Batches to probe in parallel once a run spans more than [PARALLEL_BATCH_MIN_SIZE] nodes. */
        const val PARALLEL_BATCHES = 4
        const val PARALLEL_BATCH_MIN_SIZE = 400

        /** The aggregated group can hold every imported node, so large runs are split further. */
        const val HUGE_RUN_BATCHES = 8
        const val HUGE_RUN_MIN_SIZE = 2000
        const val MAX_RUN_CONCURRENCY = 64

        /** Minimum gap between two progress updates shown in the UI and the notification. */
        const val PROGRESS_THROTTLE_MS = 200L
    }
}
