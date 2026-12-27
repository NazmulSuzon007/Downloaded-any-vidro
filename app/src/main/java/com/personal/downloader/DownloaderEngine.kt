package com.personal.downloader

import android.content.Context
import android.net.Uri
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDL.UpdateChannel
import com.yausername.youtubedl_android.YoutubeDL.UpdateStatus
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

enum class QueueStatus {
    QUEUED,
    DOWNLOADING,
    CANCELLED,
    COMPLETED,
    FAILED
}

data class QueueItem(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val qualityLabel: String,
    val formatSelector: String,
    val useCookie: Boolean,
    val status: QueueStatus = QueueStatus.QUEUED,
    val progress: Float = 0f,
    val statusText: String = "Queued",
    val etaSeconds: Long = -1L,
    val filePath: String? = null
)

enum class QualityOption(
    val label: String,
    val shortLabel: String,
    val formatSelector: String
) {
    P360(
        label = "360p (MP4)",
        shortLabel = "360p",
        formatSelector = "bestvideo[height<=360][ext=mp4]+bestaudio[ext=m4a]/best[height<=360][ext=mp4]/best[height<=360]/best"
    ),
    P720(
        label = "720p (MP4)",
        shortLabel = "720p",
        formatSelector = "bestvideo[height<=720][ext=mp4]+bestaudio[ext=m4a]/best[height<=720][ext=mp4]/best[height<=720]/best"
    ),
    P1080(
        label = "1080p (MP4)",
        shortLabel = "1080p",
        formatSelector = "bestvideo[height<=1080][ext=mp4]+bestaudio[ext=m4a]/best[height<=1080][ext=mp4]/best[height<=1080]/best"
    ),
    BEST(
        label = "Best Available",
        shortLabel = "Best",
        formatSelector = "bestvideo+bestaudio/best"
    )
}

data class CookieInfo(
    val exists: Boolean = false,
    val sizeBytes: Long = 0L,
    val lastModifiedMillis: Long = 0L
)

object DownloadQueueState {
    private val _items = MutableStateFlow<List<QueueItem>>(emptyList())
    val items: StateFlow<List<QueueItem>> = _items.asStateFlow()

    private val _activeProcessId = MutableStateFlow<String?>(null)
    val activeProcessId: StateFlow<String?> = _activeProcessId.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _ytDlpVersion = MutableStateFlow<String?>(null)
    val ytDlpVersion: StateFlow<String?> = _ytDlpVersion.asStateFlow()

    private val _isUpdatingYtDlp = MutableStateFlow(false)
    val isUpdatingYtDlp: StateFlow<Boolean> = _isUpdatingYtDlp.asStateFlow()

    fun enqueue(url: String, quality: QualityOption, useCookie: Boolean): QueueItem {
        val newItem = QueueItem(
            url = url.trim(),
            qualityLabel = quality.label,
            formatSelector = quality.formatSelector,
            useCookie = useCookie,
            status = QueueStatus.QUEUED,
            progress = 0f,
            statusText = "Waiting in queue…"
        )
        _items.update { current -> current + newItem }
        return newItem
    }

    fun requeue(itemId: String): QueueItem? {
        var updatedItem: QueueItem? = null
        _items.update { current ->
            val target = current.find { it.id == itemId } ?: return@update current
            if (target.status == QueueStatus.DOWNLOADING || target.status == QueueStatus.QUEUED) {
                return@update current
            }
            val clone = QueueItem(
                url = target.url,
                qualityLabel = target.qualityLabel,
                formatSelector = target.formatSelector,
                useCookie = target.useCookie,
                status = QueueStatus.QUEUED,
                progress = 0f,
                statusText = "Re-queued"
            )
            updatedItem = clone
            current.filterNot { it.id == itemId } + clone
        }
        return updatedItem
    }

    fun nextQueuedItem(): QueueItem? {
        return _items.value.firstOrNull { it.status == QueueStatus.QUEUED }
    }

    fun getItem(itemId: String): QueueItem? {
        return _items.value.firstOrNull { it.id == itemId }
    }

    fun getActiveItem(): QueueItem? {
        return _items.value.firstOrNull { it.status == QueueStatus.DOWNLOADING }
    }

    fun queuedCount(): Int {
        return _items.value.count { it.status == QueueStatus.QUEUED }
    }

    fun hasQueuedItems(): Boolean {
        return _items.value.any { it.status == QueueStatus.QUEUED }
    }

    fun updateItem(itemId: String, transform: (QueueItem) -> QueueItem) {
        _items.update { current ->
            current.map { item ->
                if (item.id == itemId) transform(item) else item
            }
        }
    }

    fun cancelQueuedItem(itemId: String): Boolean {
        var changed = false
        _items.update { current ->
            current.map { item ->
                if (item.id == itemId && item.status == QueueStatus.QUEUED) {
                    changed = true
                    item.copy(
                        status = QueueStatus.CANCELLED,
                        statusText = "Cancelled before start",
                        etaSeconds = -1L
                    )
                } else {
                    item
                }
            }
        }
        return changed
    }

    fun removeItem(itemId: String): Boolean {
        var removed = false
        _items.update { current ->
            val target = current.find { it.id == itemId }
            if (target != null && target.status != QueueStatus.DOWNLOADING) {
                removed = true
                current.filterNot { it.id == itemId }
            } else {
                current
            }
        }
        return removed
    }

    fun clearFinished() {
        _items.update { current ->
            current.filter { item ->
                item.status == QueueStatus.QUEUED || item.status == QueueStatus.DOWNLOADING
            }
        }
    }

    fun setActiveProcessId(processId: String?) {
        _activeProcessId.value = processId
    }

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
    }

    fun setYtDlpVersion(version: String?) {
        _ytDlpVersion.value = version
    }

    fun setUpdatingYtDlp(updating: Boolean) {
        _isUpdatingYtDlp.value = updating
    }
}

object DownloaderEngine {
    private const val TAG = "DownloaderEngine"
    const val OUTPUT_DIR_PATH = "/storage/emulated/0/Download/PersonalDL"
    private const val COOKIE_DIR_NAME = "cookies"
    private const val COOKIE_FILE_NAME = "session_cookies.txt"
    private const val MAX_COOKIE_BYTES = 5L * 1024L * 1024L // 5 MB safety limit

    private val initMutex = Mutex()
    @Volatile
    private var initialized = false

    private val urlRegex = Regex("""https?://[^\s<>"'\]\)]+""", RegexOption.IGNORE_CASE)

    fun getCookieFile(context: Context): File {
        val dir = File(context.applicationContext.filesDir, COOKIE_DIR_NAME)
        return File(dir, COOKIE_FILE_NAME)
    }

    fun getCookieInfo(context: Context): CookieInfo {
        val file = getCookieFile(context)
        return if (file.exists() && file.isFile && file.length() > 0L) {
            CookieInfo(
                exists = true,
                sizeBytes = file.length(),
                lastModifiedMillis = file.lastModified()
            )
        } else {
            CookieInfo()
        }
    }

    suspend fun importCookieFile(context: Context, uri: Uri): Result<CookieInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                val targetFile = getCookieFile(appContext)
                targetFile.parentFile?.mkdirs()

                val inputStream = appContext.contentResolver.openInputStream(uri)
                    ?: error("Unable to open selected cookie file.")

                val tempFile = File(targetFile.parentFile, "$COOKIE_FILE_NAME.tmp")
                var totalCopied = 0L

                inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalCopied += read
                            if (totalCopied > MAX_COOKIE_BYTES) {
                                tempFile.delete()
                                error("Cookie file exceeds 5 MB limit.")
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }

                if (totalCopied == 0L) {
                    tempFile.delete()
                    error("Selected cookie file is empty.")
                }

                if (targetFile.exists()) {
                    targetFile.delete()
                }
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                getCookieInfo(appContext)
            }
        }

    fun clearCookie(context: Context): Boolean {
        val file = getCookieFile(context)
        return if (file.exists()) file.delete() else false
    }

    suspend fun ensureInitialized(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        if (initialized) return@withContext Result.success(Unit)
        initMutex.withLock {
            if (initialized) return@withLock Result.success(Unit)
            runCatching {
                val appContext = context.applicationContext
                YoutubeDL.getInstance().init(appContext)
                FFmpeg.getInstance().init(appContext)
                initialized = true
                val version = runCatching { YoutubeDL.getInstance().version(appContext) }.getOrNull()
                DownloadQueueState.setYtDlpVersion(version)
                Log.i(TAG, "Initialized yt-dlp (${version ?: "bundled"}) and FFmpeg")
                Unit
            }.onFailure { err ->
                Log.e(TAG, "Failed to initialize youtubedl-android / FFmpeg", err)
            }
        }
    }

    suspend fun updateYtDlp(context: Context): Result<String> = withContext(Dispatchers.IO) {
        DownloadQueueState.setUpdatingYtDlp(true)
        try {
            val initResult = ensureInitialized(context)
            if (initResult.isFailure) {
                return@withContext Result.failure(
                    initResult.exceptionOrNull() ?: YoutubeDLException("Initialization failed")
                )
            }
            val appContext = context.applicationContext
            val status = YoutubeDL.getInstance().updateYoutubeDL(appContext, UpdateChannel.STABLE)
            val version = runCatching { YoutubeDL.getInstance().version(appContext) }.getOrNull()
            DownloadQueueState.setYtDlpVersion(version)
            val message = when (status) {
                UpdateStatus.DONE -> "yt-dlp updated${version?.let { " to $it" }.orEmpty()}"
                UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp is already up to date${version?.let { " ($it)" }.orEmpty()}"
                null -> "yt-dlp update check finished"
            }
            Result.success(message)
        } catch (e: Exception) {
            Log.e(TAG, "yt-dlp update failed", e)
            Result.failure(e)
        } finally {
            DownloadQueueState.setUpdatingYtDlp(false)
        }
    }

    fun ensureOutputDir(): File {
        val dir = File(OUTPUT_DIR_PATH)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun executeDownload(
        context: Context,
        item: QueueItem,
        processId: String,
        onProgress: (progressPercent: Float, etaSeconds: Long, statusLine: String) -> Unit
    ): YoutubeDLResponse {
        val outputDir = ensureOutputDir()
        val request = YoutubeDLRequest(item.url).apply {
            addOption("-f", item.formatSelector)
            addOption("--merge-output-format", "mp4")
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--newline")
            addOption("-o", "${outputDir.absolutePath}/%(title).100s [%(id)s].%(ext)s")

            if (item.useCookie) {
                val cookieFile = getCookieFile(context)
                if (cookieFile.exists() && cookieFile.length() > 0L) {
                    addOption("--cookies", cookieFile.absolutePath)
                } else {
                    Log.w(TAG, "Cookie toggle enabled for ${item.id}, but no cookie file found.")
                }
            }
        }

        return YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
            val clamped = if (progress.isNaN() || progress < 0f) -1f else progress.coerceIn(0f, 100f)
            val cleanLine = line?.trim().orEmpty()
            onProgress(clamped, etaInSeconds, cleanLine)
        }
    }

    fun destroyProcess(processId: String?) {
        if (processId.isNullOrBlank()) return
        try {
            YoutubeDL.getInstance().destroyProcessById(processId)
            Log.i(TAG, "Destroyed yt-dlp process: $processId")
        } catch (e: Exception) {
            Log.w(TAG, "Unable to destroy process $processId: ${e.message}")
        }
    }

    fun extractUrlFromSharedText(sharedText: String?): String? {
        if (sharedText.isNullOrBlank()) return null
        val match = urlRegex.find(sharedText) ?: return null
        return match.value.trimEnd('.', ',', ';', ':', '!', '?', ')')
    }

    fun isValidHttpUrl(input: String): Boolean {
        val trimmed = input.trim()
        return (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)) &&
            trimmed.length > 10 &&
            !trimmed.contains(" ")
    }

    fun formatDomain(url: String): String {
        return runCatching {
            val host = Uri.parse(url).host.orEmpty()
            host.removePrefix("www.").ifBlank { url }
        }.getOrDefault(url)
    }

    fun formatEta(etaSeconds: Long): String {
        if (etaSeconds <= 0L) return ""
        val hours = etaSeconds / 3600
        val minutes = (etaSeconds % 3600) / 60
        val seconds = etaSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.2f MB", mb)
    }
}
