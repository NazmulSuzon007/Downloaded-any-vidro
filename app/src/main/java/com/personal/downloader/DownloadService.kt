package com.personal.downloader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class DownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isLoopRunning = AtomicBoolean(false)
    private val cancelLock = Any()

    @Volatile
    private var activeJob: Job? = null
    @Volatile
    private var activeItemId: String? = null
    @Volatile
    private var activeProcessId: String? = null
    @Volatile
    private var lastNotificationUpdateMs: Long = 0L

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_QUEUE -> {
                promoteToForeground(
                    buildNotification(
                        title = getString(R.string.app_name),
                        contentText = "Preparing download queue…",
                        progress = 0,
                        indeterminate = true,
                        showCancelAction = true
                    )
                )
                startQueueProcessorIfNeeded()
            }

            ACTION_ENQUEUE -> {
                val url = intent.getStringExtra(EXTRA_URL)?.trim()
                val qualityName = intent.getStringExtra(EXTRA_QUALITY)
                val useCookie = intent.getBooleanExtra(EXTRA_USE_COOKIE, false)
                if (!url.isNullOrBlank()) {
                    val quality = QualityOption.entries.firstOrNull { it.name == qualityName }
                        ?: QualityOption.P720
                    DownloadQueueState.enqueue(url, quality, useCookie)
                }
                promoteToForeground(
                    buildNotification(
                        title = getString(R.string.app_name),
                        contentText = "Queued item added…",
                        progress = 0,
                        indeterminate = true,
                        showCancelAction = true
                    )
                )
                startQueueProcessorIfNeeded()
            }

            ACTION_CANCEL_ACTIVE -> {
                cancelActiveDownload()
            }

            ACTION_CANCEL_ITEM -> {
                val itemId = intent.getStringExtra(EXTRA_ITEM_ID)
                if (!itemId.isNullOrBlank()) {
                    val isActive = synchronized(cancelLock) { activeItemId == itemId }
                    if (isActive) {
                        cancelActiveDownload()
                    } else {
                        DownloadQueueState.cancelQueuedItem(itemId)
                    }
                }
            }

            ACTION_CLEAR_FINISHED -> {
                DownloadQueueState.clearFinished()
            }
        }
        return START_NOT_STICKY
    }

    private fun startQueueProcessorIfNeeded() {
        if (!isLoopRunning.compareAndSet(false, true)) {
            return
        }
        DownloadQueueState.setServiceRunning(true)
        acquireWakeLock()

        serviceScope.launch {
            try {
                while (true) {
                    val nextItem = DownloadQueueState.nextQueuedItem() ?: break
                    processSingleItem(nextItem)
                }
            } finally {
                synchronized(cancelLock) {
                    activeJob = null
                    activeItemId = null
                    activeProcessId = null
                }
                DownloadQueueState.setActiveProcessId(null)
                DownloadQueueState.setServiceRunning(false)
                isLoopRunning.set(false)
                releaseWakeLock()
                stopForegroundCleanly()
            }
        }
    }

    private suspend fun processSingleItem(item: QueueItem) {
        val processId = "dl_${item.id.take(8)}_${UUID.randomUUID().toString().take(6)}"
        val remainingCount = (DownloadQueueState.queuedCount() - 1).coerceAtLeast(0)

        DownloadQueueState.updateItem(item.id) { current ->
            if (current.status == QueueStatus.QUEUED) {
                current.copy(
                    status = QueueStatus.DOWNLOADING,
                    progress = 0f,
                    statusText = "Initializing yt-dlp & FFmpeg…",
                    etaSeconds = -1L
                )
            } else {
                current
            }
        }

        // Guard in case item was cancelled in the microsecond before pickup
        if (DownloadQueueState.getItem(item.id)?.status != QueueStatus.DOWNLOADING) {
            return
        }

        updateNotification(
            title = formatActiveTitle(remainingCount),
            contentText = "Preparing ${item.qualityLabel} • ${DownloaderEngine.formatDomain(item.url)}",
            progress = 0,
            indeterminate = true,
            showCancelAction = true,
            force = true
        )

        val initResult = DownloaderEngine.ensureInitialized(applicationContext)
        if (initResult.isFailure) {
            val errorMsg = initResult.exceptionOrNull()?.message ?: "Engine initialization failed"
            DownloadQueueState.updateItem(item.id) { current ->
                if (current.status == QueueStatus.CANCELLED) current
                else current.copy(
                    status = QueueStatus.FAILED,
                    statusText = "Init error: $errorMsg",
                    etaSeconds = -1L
                )
            }
            updateNotification(
                title = "Engine error",
                contentText = errorMsg,
                progress = 0,
                indeterminate = false,
                showCancelAction = false,
                force = true
            )
            return
        }

        val job = serviceScope.launch(Dispatchers.IO) {
            try {
                val response = DownloaderEngine.executeDownload(
                    context = applicationContext,
                    item = item,
                    processId = processId
                ) { progressPercent, etaSeconds, statusLine ->
                    val currentStatus = DownloadQueueState.getItem(item.id)?.status
                    if (currentStatus == QueueStatus.CANCELLED) return@executeDownload

                    val displayText = buildStatusLine(progressPercent, etaSeconds, statusLine)
                    val normalizedProgress = if (progressPercent >= 0f) {
                        (progressPercent / 100f).coerceIn(0f, 1f)
                    } else {
                        DownloadQueueState.getItem(item.id)?.progress ?: 0f
                    }

                    DownloadQueueState.updateItem(item.id) { current ->
                        if (current.status == QueueStatus.CANCELLED) current
                        else current.copy(
                            progress = normalizedProgress,
                            etaSeconds = etaSeconds,
                            statusText = displayText
                        )
                    }

                    val progressInt = (normalizedProgress * 100f).toInt().coerceIn(0, 100)
                    val isIndeterminate = progressPercent < 0f && normalizedProgress <= 0f
                    updateNotification(
                        title = formatActiveTitle(DownloadQueueState.queuedCount()),
                        contentText = "$progressInt% • ${item.qualityLabel} • $displayText",
                        progress = progressInt,
                        indeterminate = isIndeterminate,
                        showCancelAction = true,
                        force = progressInt >= 100
                    )
                }

                DownloadQueueState.updateItem(item.id) { current ->
                    if (current.status == QueueStatus.CANCELLED) {
                        current
                    } else {
                        val exitOk = response.exitCode == 0
                        if (exitOk) {
                            current.copy(
                                status = QueueStatus.COMPLETED,
                                progress = 1f,
                                etaSeconds = 0L,
                                statusText = "Saved MP4 to Download/PersonalDL",
                                filePath = DownloaderEngine.OUTPUT_DIR_PATH
                            )
                        } else {
                            val errDetail = response.err?.lineSequence()?.lastOrNull { it.isNotBlank() }
                                ?: "yt-dlp exited with code ${response.exitCode}"
                            current.copy(
                                status = QueueStatus.FAILED,
                                etaSeconds = -1L,
                                statusText = errDetail.take(140)
                            )
                        }
                    }
                }
            } catch (_: YoutubeDL.CanceledException) {
                DownloadQueueState.updateItem(item.id) { current ->
                    current.copy(
                        status = QueueStatus.CANCELLED,
                        statusText = "Cancelled by user",
                        etaSeconds = -1L
                    )
                }
            } catch (_: CancellationException) {
                DownloadQueueState.updateItem(item.id) { current ->
                    current.copy(
                        status = QueueStatus.CANCELLED,
                        statusText = "Cancelled by user",
                        etaSeconds = -1L
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Download failed for ${item.url}", e)
                DownloadQueueState.updateItem(item.id) { current ->
                    if (current.status == QueueStatus.CANCELLED) {
                        current
                    } else {
                        val concise = e.message?.lineSequence()?.firstOrNull { it.isNotBlank() }
                            ?: "Download failed"
                        current.copy(
                            status = QueueStatus.FAILED,
                            statusText = concise.take(140),
                            etaSeconds = -1L
                        )
                    }
                }
            }
        }

        synchronized(cancelLock) {
            activeItemId = item.id
            activeProcessId = processId
            activeJob = job
        }
        DownloadQueueState.setActiveProcessId(processId)

        job.join()

        synchronized(cancelLock) {
            if (activeItemId == item.id) {
                activeItemId = null
                activeProcessId = null
                activeJob = null
            }
        }
        DownloadQueueState.setActiveProcessId(null)

        val finalStatus = DownloadQueueState.getItem(item.id)?.status
        val nextQueued = DownloadQueueState.queuedCount()
        if (nextQueued > 0) {
            val statusWord = when (finalStatus) {
                QueueStatus.COMPLETED -> "Completed"
                QueueStatus.CANCELLED -> "Cancelled"
                QueueStatus.FAILED -> "Failed"
                else -> "Finished"
            }
            updateNotification(
                title = "$statusWord • Advancing queue",
                contentText = "$nextQueued item(s) remaining…",
                progress = 0,
                indeterminate = true,
                showCancelAction = true,
                force = true
            )
        }
    }

    private fun cancelActiveDownload() {
        val jobToCancel: Job?
        val processToKill: String?
        val itemToCancel: String?

        synchronized(cancelLock) {
            jobToCancel = activeJob
            processToKill = activeProcessId
            itemToCancel = activeItemId
        }

        if (itemToCancel != null) {
            DownloadQueueState.updateItem(itemToCancel) { current ->
                current.copy(
                    status = QueueStatus.CANCELLED,
                    statusText = "Cancelling download…",
                    etaSeconds = -1L
                )
            }
        }

        updateNotification(
            title = "Download cancelled",
            contentText = if (DownloadQueueState.hasQueuedItems()) {
                "Stopping process and advancing to next queued item…"
            } else {
                "Stopping active download…"
            },
            progress = 0,
            indeterminate = true,
            showCancelAction = false,
            force = true
        )

        // Terminate yt-dlp/FFmpeg child process on IO thread immediately
        serviceScope.launch(Dispatchers.IO) {
            DownloaderEngine.destroyProcess(processToKill)
            if (itemToCancel != null) {
                DownloadQueueState.updateItem(itemToCancel) { current ->
                    current.copy(
                        status = QueueStatus.CANCELLED,
                        statusText = "Cancelled by user",
                        etaSeconds = -1L
                    )
                }
            }
        }

        jobToCancel?.cancel()

        // If nothing is running at all, ensure service cleans up
        if (!isLoopRunning.get()) {
            stopForegroundCleanly()
        }
    }

    private fun formatActiveTitle(queuedRemaining: Int): String {
        return if (queuedRemaining > 0) {
            "Downloading • $queuedRemaining queued"
        } else {
            "Downloading video"
        }
    }

    private fun buildStatusLine(progressPercent: Float, etaSeconds: Long, rawLine: String): String {
        if (rawLine.contains("[Merger]", ignoreCase = true) || rawLine.contains("Merging formats", ignoreCase = true)) {
            return "Merging MP4 with FFmpeg…"
        }
        val etaFormatted = DownloaderEngine.formatEta(etaSeconds)
        return when {
            progressPercent >= 100f -> "Finalizing MP4…"
            progressPercent >= 0f && etaFormatted.isNotEmpty() ->
                "${progressPercent.toInt()}% • ETA $etaFormatted"
            progressPercent >= 0f -> "${progressPercent.toInt()}% downloading…"
            rawLine.isNotBlank() -> rawLine.take(72)
            else -> "Downloading…"
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(
        title: String,
        contentText: String,
        progress: Int,
        indeterminate: Boolean,
        showCancelAction: Boolean,
        force: Boolean
    ) {
        val now = System.currentTimeMillis()
        if (!force && (now - lastNotificationUpdateMs) < NOTIFICATION_THROTTLE_MS) {
            return
        }
        lastNotificationUpdateMs = now
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(
            NOTIFICATION_ID,
            buildNotification(title, contentText, progress, indeterminate, showCancelAction)
        )
    }

    private fun buildNotification(
        title: String,
        contentText: String,
        progress: Int,
        indeterminate: Boolean,
        showCancelAction: Boolean
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(100, progress, indeterminate)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)

        if (showCancelAction) {
            val cancelIntent = Intent(this, DownloadService::class.java).apply {
                action = ACTION_CANCEL_ACTIVE
            }
            val cancelPendingIntent = PendingIntent.getService(
                this,
                REQ_CANCEL_ACTIVE,
                cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.notif_action_cancel),
                cancelPendingIntent
            )
        }

        return builder.build()
    }

    private fun stopForegroundCleanly() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "PersonalDownloader::QueueWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "WakeLock release warning: ${e.message}")
        } finally {
            wakeLock = null
        }
    }

    override fun onDestroy() {
        val processToKill = synchronized(cancelLock) { activeProcessId }
        DownloaderEngine.destroyProcess(processToKill)
        DownloadQueueState.setActiveProcessId(null)
        DownloadQueueState.setServiceRunning(false)
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "DownloadService"
        private const val CHANNEL_ID = "personal_downloader_channel"
        private const val NOTIFICATION_ID = 4102
        private const val REQ_OPEN_APP = 1001
        private const val REQ_CANCEL_ACTIVE = 1002
        private const val NOTIFICATION_THROTTLE_MS = 350L
        private const val WAKE_LOCK_TIMEOUT_MS = 4L * 60L * 60L * 1000L

        const val ACTION_START_QUEUE = "com.personal.downloader.action.START_QUEUE"
        const val ACTION_ENQUEUE = "com.personal.downloader.action.ENQUEUE"
        const val ACTION_CANCEL_ACTIVE = "com.personal.downloader.action.CANCEL_ACTIVE"
        const val ACTION_CANCEL_ITEM = "com.personal.downloader.action.CANCEL_ITEM"
        const val ACTION_CLEAR_FINISHED = "com.personal.downloader.action.CLEAR_FINISHED"

        const val EXTRA_URL = "extra_url"
        const val EXTRA_QUALITY = "extra_quality"
        const val EXTRA_USE_COOKIE = "extra_use_cookie"
        const val EXTRA_ITEM_ID = "extra_item_id"

        fun startQueue(context: Context) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_START_QUEUE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancelActive(context: Context) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_CANCEL_ACTIVE
            }
            context.startService(intent)
        }

        fun cancelItem(context: Context, itemId: String) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_CANCEL_ITEM
                putExtra(EXTRA_ITEM_ID, itemId)
            }
            context.startService(intent)
        }
    }
}
