package com.personal.downloader

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberOnContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PersonalDownloaderTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val _sharedUrlFlow = MutableStateFlow<String?>(null)
    private val sharedUrlState = _sharedUrlFlow.asStateFlow()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)

        setContent {
            PersonalDownloaderTheme {
                val incomingUrl by sharedUrlState.collectAsStateWithLifecycle()
                PersonalDownloaderScreen(
                    incomingSharedUrl = incomingUrl,
                    onConsumeSharedUrl = { _sharedUrlFlow.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val extractedUrl = DownloaderEngine.extractUrlFromSharedText(sharedText)
            if (!extractedUrl.isNullOrBlank()) {
                _sharedUrlFlow.value = extractedUrl
            }
        }
    }
}

@Composable
private fun PersonalDownloaderScreen(
    incomingSharedUrl: String?,
    onConsumeSharedUrl: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val queueItems by DownloadQueueState.items.collectAsStateWithLifecycle()
    val activeProcessId by DownloadQueueState.activeProcessId.collectAsStateWithLifecycle()
    val isUpdatingYtDlp by DownloadQueueState.isUpdatingYtDlp.collectAsStateWithLifecycle()
    val ytDlpVersion by DownloadQueueState.ytDlpVersion.collectAsStateWithLifecycle()

    var urlInput by rememberSaveable { mutableStateOf("") }
    var selectedQuality by rememberSaveable { mutableStateOf(QualityOption.P720) }
    var useCookie by rememberSaveable { mutableStateOf(false) }
    var cookieInfo by remember { mutableStateOf(DownloaderEngine.getCookieInfo(context)) }
    var pendingStartAfterPermission by remember { mutableStateOf(false) }

    val activeItem = remember(queueItems) {
        queueItems.firstOrNull { it.status == QueueStatus.DOWNLOADING }
    }
    val queuedCount = remember(queueItems) {
        queueItems.count { it.status == QueueStatus.QUEUED }
    }
    val finishedCount = remember(queueItems) {
        queueItems.count {
            it.status == QueueStatus.COMPLETED ||
                it.status == QueueStatus.FAILED ||
                it.status == QueueStatus.CANCELLED
        }
    }

    val showMessage: (String) -> Unit = remember(scope, snackbarHostState) {
        { message ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (pendingStartAfterPermission) {
            pendingStartAfterPermission = false
            DownloadService.startQueue(context)
            if (!granted) {
                showMessage("Download queued (notifications denied)")
            }
        }
    }

    val startServiceWithPermissionCheck: () -> Unit = {
        val needsNotificationPermission =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED

        if (needsNotificationPermission) {
            pendingStartAfterPermission = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            DownloadService.startQueue(context)
        }
    }

    val cookiePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                DownloaderEngine.importCookieFile(context, uri)
                    .onSuccess { info ->
                        cookieInfo = info
                        useCookie = true
                        showMessage("Cookies imported (${DownloaderEngine.formatBytes(info.sizeBytes)})")
                    }
                    .onFailure { err ->
                        showMessage(err.message ?: "Failed to import cookies.txt")
                    }
            }
        }
    }

    // Consume ACTION_SEND shared links cleanly
    LaunchedEffect(incomingSharedUrl) {
        if (!incomingSharedUrl.isNullOrBlank()) {
            urlInput = incomingSharedUrl
            showMessage("Link loaded from share")
            onConsumeSharedUrl()
        }
    }

    val enqueueCurrentUrl: () -> Unit = {
        val cleaned = DownloaderEngine.extractUrlFromSharedText(urlInput) ?: urlInput.trim()
        if (!DownloaderEngine.isValidHttpUrl(cleaned)) {
            showMessage("Enter a valid http:// or https:// media URL")
        } else if (useCookie && !cookieInfo.exists) {
            showMessage("Import cookies.txt or turn off Use Cookie")
        } else {
            val item = DownloadQueueState.enqueue(
                url = cleaned,
                quality = selectedQuality,
                useCookie = useCookie && cookieInfo.exists
            )
            urlInput = ""
            focusManager.clearFocus()
            startServiceWithPermissionCheck()
            val message = if (activeItem != null) {
                "Added to queue (#${queuedCount + 1}) • ${item.qualityLabel}"
            } else {
                "Download started • ${item.qualityLabel}"
            }
            showMessage(message)
        }
    }

    val pasteFromClipboard: () -> Unit = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val raw = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (raw.isBlank()) {
            showMessage("Clipboard is empty")
        } else {
            val extracted = DownloaderEngine.extractUrlFromSharedText(raw) ?: raw.trim()
            urlInput = extracted
            showMessage("Link pasted")
        }
    }

    val triggerYtDlpUpdate: () -> Unit = {
        if (!isUpdatingYtDlp) {
            scope.launch {
                DownloaderEngine.updateYtDlp(context)
                    .onSuccess { msg -> showMessage(msg) }
                    .onFailure { err -> showMessage("Update failed: ${err.message ?: "Unknown error"}") }
            }
        }
    }

    val glowColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    val glowAccent = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.08f)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.06f),
                        radius = size.width * 0.85f
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.06f),
                    radius = size.width * 0.85f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowAccent, Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.22f),
                        radius = size.width * 0.55f
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.22f),
                    radius = size.width * 0.55f
                )
            },
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isExpanded = maxWidth >= 720.dp

            if (isExpanded) {
                // Canonical two-pane layout for tablets / foldables
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AppHeaderBar(
                            ytDlpVersion = ytDlpVersion,
                            isUpdating = isUpdatingYtDlp,
                            onUpdateClick = triggerYtDlpUpdate
                        )
                        UrlComposerCard(
                            urlInput = urlInput,
                            onUrlChange = { urlInput = it },
                            selectedQuality = selectedQuality,
                            onQualitySelected = { selectedQuality = it },
                            isBusy = activeItem != null,
                            onPasteClick = pasteFromClipboard,
                            onClearClick = { urlInput = "" },
                            onAddToQueueClick = enqueueCurrentUrl
                        )
                        CookieSessionCard(
                            cookieInfo = cookieInfo,
                            useCookie = useCookie,
                            onToggleUseCookie = { enabled ->
                                if (enabled && !cookieInfo.exists) {
                                    showMessage("Import a cookies.txt file first")
                                } else {
                                    useCookie = enabled
                                }
                            },
                            onImportClick = {
                                cookiePickerLauncher.launch(
                                    arrayOf("text/plain", "application/octet-stream", "*/*")
                                )
                            },
                            onClearClick = {
                                DownloaderEngine.clearCookie(context)
                                cookieInfo = DownloaderEngine.getCookieInfo(context)
                                useCookie = false
                                showMessage("Saved cookies removed")
                            }
                        )
                        OutputPathBanner()
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                    ) {
                        QueueSectionHeader(
                            activeCount = if (activeItem != null) 1 else 0,
                            queuedCount = queuedCount,
                            finishedCount = finishedCount,
                            onClearFinished = {
                                DownloadQueueState.clearFinished()
                                showMessage("Cleared finished items")
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        QueueListContent(
                            items = queueItems,
                            activeProcessId = activeProcessId,
                            onCancelActive = {
                                DownloadService.cancelActive(context)
                                showMessage("Cancelling active download…")
                            },
                            onCancelQueued = { id ->
                                if (DownloadQueueState.cancelQueuedItem(id)) {
                                    showMessage("Queued item cancelled")
                                }
                            },
                            onRemoveItem = { id ->
                                DownloadQueueState.removeItem(id)
                            },
                            onRetryItem = { id ->
                                val requeued = DownloadQueueState.requeue(id)
                                if (requeued != null) {
                                    startServiceWithPermissionCheck()
                                    showMessage("Re-queued ${requeued.qualityLabel}")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                // Single-column phone layout
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "header") {
                        AppHeaderBar(
                            ytDlpVersion = ytDlpVersion,
                            isUpdating = isUpdatingYtDlp,
                            onUpdateClick = triggerYtDlpUpdate
                        )
                    }

                    item(key = "composer") {
                        UrlComposerCard(
                            urlInput = urlInput,
                            onUrlChange = { urlInput = it },
                            selectedQuality = selectedQuality,
                            onQualitySelected = { selectedQuality = it },
                            isBusy = activeItem != null,
                            onPasteClick = pasteFromClipboard,
                            onClearClick = { urlInput = "" },
                            onAddToQueueClick = enqueueCurrentUrl
                        )
                    }

                    item(key = "cookies") {
                        CookieSessionCard(
                            cookieInfo = cookieInfo,
                            useCookie = useCookie,
                            onToggleUseCookie = { enabled ->
                                if (enabled && !cookieInfo.exists) {
                                    showMessage("Import a cookies.txt file first")
                                } else {
                                    useCookie = enabled
                                }
                            },
                            onImportClick = {
                                cookiePickerLauncher.launch(
                                    arrayOf("text/plain", "application/octet-stream", "*/*")
                                )
                            },
                            onClearClick = {
                                DownloaderEngine.clearCookie(context)
                                cookieInfo = DownloaderEngine.getCookieInfo(context)
                                useCookie = false
                                showMessage("Saved cookies removed")
                            }
                        )
                    }

                    item(key = "queue_header") {
                        Spacer(modifier = Modifier.height(2.dp))
                        QueueSectionHeader(
                            activeCount = if (activeItem != null) 1 else 0,
                            queuedCount = queuedCount,
                            finishedCount = finishedCount,
                            onClearFinished = {
                                DownloadQueueState.clearFinished()
                                showMessage("Cleared finished items")
                            }
                        )
                    }

                    if (queueItems.isEmpty()) {
                        item(key = "empty_state") {
                            EmptyQueueState()
                        }
                    } else {
                        // Compute FIFO order indices for queued items
                        val fifoPositions = queueItems
                            .filter { it.status == QueueStatus.QUEUED }
                            .mapIndexed { idx, q -> q.id to (idx + 1) }
                            .toMap()

                        itemsIndexed(
                            items = queueItems,
                            key = { _, item -> item.id }
                        ) { _, item ->
                            if (item.status == QueueStatus.DOWNLOADING) {
                                ActiveDownloadCard(
                                    item = item,
                                    processId = activeProcessId,
                                    onCancelClick = {
                                        DownloadService.cancelActive(context)
                                        showMessage("Cancelling active download…")
                                    }
                                )
                            } else {
                                QueueItemCard(
                                    item = item,
                                    fifoPosition = fifoPositions[item.id],
                                    onCancelQueued = {
                                        if (DownloadQueueState.cancelQueuedItem(item.id)) {
                                            showMessage("Queued item cancelled")
                                        }
                                    },
                                    onRemoveItem = {
                                        DownloadQueueState.removeItem(item.id)
                                    },
                                    onRetryItem = {
                                        val requeued = DownloadQueueState.requeue(item.id)
                                        if (requeued != null) {
                                            startServiceWithPermissionCheck()
                                            showMessage("Re-queued ${requeued.qualityLabel}")
                                        }
                                    }
                                )
                            }
                        }
                    }

                    item(key = "output_banner") {
                        Spacer(modifier = Modifier.height(2.dp))
                        OutputPathBanner()
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AppHeaderBar(
    ytDlpVersion: String?,
    isUpdating: Boolean,
    onUpdateClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                tonalElevation = 4.dp,
                modifier = Modifier.size(46.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_downloader_fg_1798378087343),
                    contentDescription = stringResource(R.string.cd_app_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (!ytDlpVersion.isNullOrBlank()) {
                            "yt-dlp $ytDlpVersion • FFmpeg"
                        } else {
                            stringResource(R.string.subtitle_engine)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        FilledTonalButton(
            onClick = onUpdateClick,
            enabled = !isUpdating,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("update_ytdlp_button")
        ) {
            if (isUpdating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_updating),
                    style = MaterialTheme.typography.labelMedium
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_update_ytdlp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun UrlComposerCard(
    urlInput: String,
    onUrlChange: (String) -> Unit,
    selectedQuality: QualityOption,
    onQualitySelected: (QualityOption) -> Unit,
    isBusy: Boolean,
    onPasteClick: () -> Unit,
    onClearClick: () -> Unit,
    onAddToQueueClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring())
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = onUrlChange,
                label = { Text(stringResource(R.string.label_video_url)) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.placeholder_video_url),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (urlInput.isNotEmpty()) {
                            IconButton(
                                onClick = onClearClick,
                                modifier = Modifier.testTag("clear_url_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_url),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onPasteClick,
                            modifier = Modifier.testTag("paste_url_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = stringResource(R.string.cd_paste_url),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onAddToQueueClick() }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("url_input")
            )

            // Quality selector row
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_quality),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = selectedQuality.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QualityOption.entries.forEach { option ->
                        val isSelected = option == selectedQuality
                        Surface(
                            onClick = { onQualitySelected(option) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                }
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quality_chip_${option.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = option.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Action row: Paste + Add to Queue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPasteClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .heightIn(min = 50.dp)
                        .testTag("paste_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_paste),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onAddToQueueClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("add_to_queue_button")
                ) {
                    Icon(
                        imageVector = if (isBusy) Icons.Rounded.Add else Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBusy) "Add to Queue" else "Start Download",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun CookieSessionCard(
    cookieInfo: CookieInfo,
    useCookie: Boolean,
    onToggleUseCookie: (Boolean) -> Unit,
    onImportClick: () -> Unit,
    onClearClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (useCookie && cookieInfo.exists) {
                AmberWarning.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (cookieInfo.exists && useCookie) AmberContainer
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    ) {
                        Icon(
                            imageVector = if (cookieInfo.exists) {
                                Icons.Rounded.Cookie
                            } else {
                                Icons.Outlined.Cookie
                            },
                            contentDescription = stringResource(R.string.cd_cookie_status),
                            tint = if (cookieInfo.exists && useCookie) {
                                AmberWarning
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.label_cookie_session),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (cookieInfo.exists) {
                                "session_cookies.txt (${DownloaderEngine.formatBytes(cookieInfo.sizeBytes)})"
                            } else {
                                stringResource(R.string.status_cookie_none)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (cookieInfo.exists) {
                                AmberWarning
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.label_use_cookie),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Switch(
                        checked = useCookie,
                        onCheckedChange = onToggleUseCookie,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF2B1C00),
                            checkedTrackColor = AmberWarning
                        ),
                        modifier = Modifier.testTag("use_cookie_switch")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onImportClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("import_cookie_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (cookieInfo.exists) "Replace cookies.txt" else stringResource(R.string.action_import_cookie),
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                AnimatedVisibility(visible = cookieInfo.exists) {
                    TextButton(
                        onClick = onClearClick,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("clear_cookie_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_clear_cookie),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueSectionHeader(
    activeCount: Int,
    queuedCount: Int,
    finishedCount: Int,
    onClearFinished: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Queue,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.label_queue),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (activeCount > 0 || queuedCount > 0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${activeCount + queuedCount} active",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = finishedCount > 0,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            TextButton(
                onClick = onClearFinished,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("clear_finished_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CleaningServices,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${stringResource(R.string.action_clear_finished)} ($finishedCount)",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun QueueListContent(
    items: List<QueueItem>,
    activeProcessId: String?,
    onCancelActive: () -> Unit,
    onCancelQueued: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onRetryItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            EmptyQueueState()
        }
        return
    }

    val fifoPositions = items
        .filter { it.status == QueueStatus.QUEUED }
        .mapIndexed { idx, q -> q.id to (idx + 1) }
        .toMap()

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        itemsIndexed(
            items = items,
            key = { _, item -> item.id }
        ) { _, item ->
            if (item.status == QueueStatus.DOWNLOADING) {
                ActiveDownloadCard(
                    item = item,
                    processId = activeProcessId,
                    onCancelClick = onCancelActive
                )
            } else {
                QueueItemCard(
                    item = item,
                    fifoPosition = fifoPositions[item.id],
                    onCancelQueued = { onCancelQueued(item.id) },
                    onRemoveItem = { onRemoveItem(item.id) },
                    onRetryItem = { onRetryItem(item.id) }
                )
            }
        }
    }
}

@Composable
private fun ActiveDownloadCard(
    item: QueueItem,
    processId: String?,
    onCancelClick: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = item.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 260),
        label = "active_progress"
    )
    val pulseTransition = rememberInfiniteTransition(label = "pulse_dot")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val percentInt = (animatedProgress * 100f).toInt().coerceIn(0, 100)
    val etaLabel = DownloaderEngine.formatEta(item.etaSeconds)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
        tonalElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_download_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = pulseAlpha))
                    )
                    Text(
                        text = "DOWNLOADING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    QualityBadge(label = item.qualityLabel)
                    if (item.useCookie) {
                        CookieBadge()
                    }
                }

                Text(
                    text = "$percentInt%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = DownloaderEngine.formatDomain(item.url),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.progress <= 0f) {
                LinearProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            } else {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.statusText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!processId.isNullOrBlank() || etaLabel.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = listOfNotNull(
                                etaLabel.takeIf { it.isNotEmpty() }?.let { "ETA $it" },
                                processId?.let { "PID: $it" }
                            ).joinToString("  •  "),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Button(
                    onClick = onCancelClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("cancel_active_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cancel,
                        contentDescription = stringResource(R.string.cd_cancel_active),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueItemCard(
    item: QueueItem,
    fifoPosition: Int?,
    onCancelQueued: () -> Unit,
    onRemoveItem: () -> Unit,
    onRetryItem: () -> Unit
) {
    val (statusLabel, statusTint, statusBg, statusIcon) = when (item.status) {
        QueueStatus.QUEUED -> StatusStyle(
            label = if (fifoPosition != null) "QUEUED #$fifoPosition" else "QUEUED",
            tint = AmberWarning,
            bg = AmberContainer.copy(alpha = 0.8f),
            icon = Icons.Rounded.Schedule
        )
        QueueStatus.COMPLETED -> StatusStyle(
            label = "COMPLETED",
            tint = MaterialTheme.colorScheme.tertiary,
            bg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
            icon = Icons.Rounded.CheckCircle
        )
        QueueStatus.CANCELLED -> StatusStyle(
            label = "CANCELLED",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            bg = MaterialTheme.colorScheme.surfaceVariant,
            icon = Icons.Rounded.Cancel
        )
        QueueStatus.FAILED -> StatusStyle(
            label = "FAILED",
            tint = MaterialTheme.colorScheme.error,
            bg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
            icon = Icons.Rounded.ErrorOutline
        )
        QueueStatus.DOWNLOADING -> StatusStyle(
            label = "DOWNLOADING",
            tint = MaterialTheme.colorScheme.primary,
            bg = MaterialTheme.colorScheme.primaryContainer,
            icon = Icons.Rounded.Sync
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(
            alpha = if (item.status == QueueStatus.CANCELLED) 0.75f else 1f
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queue_item_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusBg
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = null,
                                tint = statusTint,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = statusTint
                            )
                        }
                    }
                    QualityBadge(label = item.qualityLabel)
                    if (item.useCookie) {
                        CookieBadge()
                    }
                }

                // Contextual action buttons with strict >= 48.dp touch targets
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.status == QueueStatus.QUEUED) {
                        TextButton(
                            onClick = onCancelQueued,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cancel_queued_button_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cancel,
                                contentDescription = stringResource(R.string.cd_cancel_queued),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    } else {
                        if (item.status == QueueStatus.FAILED || item.status == QueueStatus.CANCELLED) {
                            IconButton(
                                onClick = onRetryItem,
                                modifier = Modifier.testTag("retry_item_button_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = stringResource(R.string.cd_retry_item),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onRemoveItem,
                            modifier = Modifier.testTag("remove_item_button_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_remove_item),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == QueueStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class StatusStyle(
    val label: String,
    val tint: Color,
    val bg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
private fun QualityBadge(label: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = label.replace(" (MP4)", ""),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun CookieBadge() {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = AmberContainer
    ) {
        Icon(
            imageVector = Icons.Rounded.Cookie,
            contentDescription = null,
            tint = AmberWarning,
            modifier = Modifier
                .padding(horizontal = 5.dp, vertical = 3.dp)
                .size(12.dp)
        )
    }
}

@Composable
private fun EmptyQueueState() {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_queue_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = stringResource(R.string.empty_queue_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.empty_queue_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 340.dp)
            )
        }
    }
}

@Composable
private fun OutputPathBanner() {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.FolderOpen,
                contentDescription = stringResource(R.string.cd_output_folder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = stringResource(R.string.output_path_hint),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
