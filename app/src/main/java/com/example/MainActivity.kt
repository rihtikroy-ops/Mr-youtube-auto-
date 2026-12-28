package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.engine.TermuxAutomationManager
import com.example.data.engine.TermuxConsoleBus
import com.example.ui.MainViewModel
import com.example.ui.components.InfoGuideDialog
import com.example.ui.components.LiquidBottomBar
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidNavItem
import com.example.ui.components.LiquidNeonButton
import com.example.ui.components.LiquidPlasmaBackground
import com.example.ui.components.NicheConfigDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveMonitorScreen
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.PipelineScreen
import com.example.ui.screens.SetupGuideScreen
import com.example.ui.screens.TutorialOverlay
import com.example.ui.theme.MrYouTubeAutoTheme
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory((application as MrYouTubeAutoApp).container.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.attachContext(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        handleOAuthIntent(intent)
        setContent {
            MrYouTubeAutoTheme {
                MrYouTubeAutoRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOAuthIntent(intent)
    }

    private var lastHandledOAuthUri: String? = null

    private fun handleOAuthIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "mryoutubeauto" && data.host == "oauth2callback") {
            val uriStr = data.toString()
            // Consume once: clear Intent data so Android activity/process recreation never replays a spent code
            intent.data = null
            setIntent(intent)
            if (uriStr == lastHandledOAuthUri) return
            lastHandledOAuthUri = uriStr
            // Pass the full URI so YouTubeOAuthManager can verify CSRF state as well as extract code
            viewModel.handleOAuthRedirect(uriStr)
        }
    }
}

private val navItems = listOf(
    LiquidNavItem("home", "Home", Icons.Outlined.Dashboard, Icons.Rounded.Dashboard, "nav_home"),
    LiquidNavItem("live", "Live", Icons.Outlined.MonitorHeart, Icons.Rounded.MonitorHeart, "nav_live"),
    LiquidNavItem("pipeline", "Flow", Icons.Outlined.AutoAwesomeMotion, Icons.Rounded.AutoAwesomeMotion, "nav_pipeline"),
    LiquidNavItem("models", "Models", Icons.Outlined.Memory, Icons.Rounded.Memory, "nav_models"),
    LiquidNavItem("history", "Stats", Icons.Outlined.History, Icons.Rounded.History, "nav_history"),
    LiquidNavItem("setup", "Setup", Icons.Outlined.Settings, Icons.Rounded.Settings, "nav_setup"),
)

@Composable
private fun MrYouTubeAutoRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val runs by viewModel.runs.collectAsStateWithLifecycle()
    val transient by viewModel.transient.collectAsStateWithLifecycle()
    val termuxConsole by TermuxConsoleBus.state.collectAsStateWithLifecycle()

    // Lifecycle-aware polling gate (pauses 2s telemetry loop in background)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setForegroundActive(true)
                Lifecycle.Event.ON_STOP -> viewModel.setForegroundActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Zero-permission Android Photo Picker for Thumbnail Studio background
    val pickThumbnailBgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.setThumbnailBackgroundUri(uri)
    }

    // Zero-permission SAF picker for Google Cloud client_secret.json
    val importSecretLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importClientSecret(uri)
    }

    // Zero-permission SAF saver for setup.sh / orchestrator.py / README.md
    val exportScriptLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val assetName = transient.pendingExportAssetName
        if (uri != null && assetName != null) {
            viewModel.exportAssetToUri(assetName, uri)
        } else {
            viewModel.clearPendingExport()
        }
    }

    LaunchedEffect(transient.pendingExportAssetName) {
        transient.pendingExportAssetName?.let { fileName ->
            exportScriptLauncher.launch(fileName)
        }
    }

    // Zero-permission SAF saver for Termux & pipeline diagnostics bug report
    val saveBugReportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val report = viewModel.buildCurrentBugReport()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(report.toByteArray(Charsets.UTF_8))
                } ?: error("Could not open selected destination")
            }.onSuccess {
                viewModel.setTermuxStatus("Bug report saved! Share it anytime for troubleshooting.")
            }.onFailure { err ->
                viewModel.setTermuxStatus("Failed to save bug report: ${err.message}")
            }
        }
    }

    // Request POST_NOTIFICATIONS gracefully on Android 13+
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* Graceful no-op if denied */ }

    // Request Termux RUN_COMMAND permission on tap and immediately launch auto-setup if granted
    val termuxPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshTermuxReadiness()
        if (granted) {
            val result = TermuxAutomationManager.runFullAutoSetup(context)
            viewModel.handleTermuxLaunchResult(result)
        } else {
            viewModel.setTermuxStatus(
                "Permission denied. Open App Info → Permissions → allow 'Run commands in Termux', or use the 1-time Unlock command.",
                showUnlockHelper = true,
            )
            TermuxAutomationManager.openAppSettings(context)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(transient.pendingOAuthUri) {
        transient.pendingOAuthUri?.let { uri ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            viewModel.consumePendingOAuthUri()
        }
    }

    LaunchedEffect(transient.statusBanner) {
        if (transient.statusBanner != null) {
            delay(3600L)
            viewModel.clearBanner()
        }
    }

    BackHandler(enabled = !transient.showTutorialOverlay && !transient.showAboutScreen && transient.selectedTab != 0) {
        viewModel.selectTab(0)
    }

    LiquidPlasmaBackground(intensity = if (settings.automationEnabled || transient.isPipelineRunning) 1.25f else 0.95f) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                AnimatedContent(
                    targetState = if (transient.showAboutScreen) -1 else transient.selectedTab,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (fadeIn() + slideInHorizontally { it / 8 * dir }) togetherWith
                            (fadeOut() + slideOutHorizontally { -it / 8 * dir })
                    },
                    label = "liquid_tab_transition",
                ) { viewId ->
                    when (viewId) {
                        -1 -> AboutScreen(onBack = viewModel::closeAbout)
                        0 -> HomeScreen(
                            settings = settings,
                            models = models,
                            transient = transient,
                            freeStorageLabel = viewModel.formatBytes(transient.freeStorageBytes),
                            videoCount = videos.size,
                            onOpenTutorial = viewModel::openTutorial,
                            onOpenAbout = viewModel::openAbout,
                            onOpenNicheDialog = viewModel::openNicheDialog,
                            onShowInfo = viewModel::showInfoGuide,
                            onToggleAutomation = viewModel::toggleDailyAutomation,
                            onRunNow = { viewModel.runPipelineNow(resumeCheckpoint = false) },
                            onConnectYouTube = viewModel::prepareYouTubeOAuth,
                            onOpenModels = { viewModel.selectTab(3) },
                            onOpenHistory = { viewModel.selectTab(4) },
                            onUpdateUploadTime = viewModel::updateUploadTime,
                            onSelectLanguage = viewModel::updateLanguageMode,
                            onRefreshBridge = viewModel::refreshStorageAndBridge,
                        )
                        1 -> LiveMonitorScreen(
                            settings = settings,
                            models = models,
                            videos = videos,
                            logs = logs,
                            runs = runs,
                            transient = transient,
                            formatBytes = viewModel::formatBytes,
                            onRefreshNow = viewModel::refreshStorageAndBridge,
                            onRunPipeline = { viewModel.runPipelineNow(resumeCheckpoint = false) },
                            onResumeCheckpoint = { viewModel.runPipelineNow(resumeCheckpoint = true) },
                            onCancelPipeline = viewModel::cancelPipeline,
                            onFixTarget = viewModel::handleFixTarget,
                            onClearLogs = viewModel::clearLogs,
                        )
                        2 -> PipelineScreen(
                            settings = settings,
                            transient = transient,
                            logs = logs,
                            onRunNow = { viewModel.runPipelineNow(resumeCheckpoint = false) },
                            onResumeCheckpoint = { viewModel.runPipelineNow(resumeCheckpoint = true) },
                            onCancelPipeline = viewModel::cancelPipeline,
                            onClearCheckpoint = viewModel::clearCheckpoint,
                            onRefreshBridge = viewModel::refreshStorageAndBridge,
                            onClearLogs = viewModel::clearLogs,
                            onPickThumbnailBg = {
                                pickThumbnailBgLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            onRenderThumbnail = viewModel::renderPreviewThumbnail,
                            onValidateJson = viewModel::validateJsonSample,
                            onShowInfo = viewModel::showInfoGuide,
                        )
                        3 -> ModelsScreen(
                            models = models,
                            transient = transient,
                            formatBytes = viewModel::formatBytes,
                            onDownloadModel = viewModel::downloadModel,
                            onCancelDownload = viewModel::cancelModelDownload,
                            onDeleteModel = viewModel::deleteModel,
                            onPreviewScript = viewModel::previewBundledScript,
                            onExportScript = viewModel::requestExportScript,
                            onShowInfo = viewModel::showInfoGuide,
                        )
                        4 -> HistoryScreen(
                            videos = videos,
                            partTwoThreshold = settings.partTwoViewThreshold,
                            onSyncStats = viewModel::refreshYouTubeStats,
                            onRunPipeline = { viewModel.runPipelineNow(resumeCheckpoint = false) },
                            onUploadLocalVideo = viewModel::uploadLocalVideo,
                            onDeleteVideo = viewModel::deleteVideo,
                            onOpenUrl = { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            },
                            onShowInfo = viewModel::showInfoGuide,
                        )
                        else -> SetupGuideScreen(
                            settings = settings,
                            termuxReadiness = transient.termuxReadiness,
                            bridgeHealth = transient.bridgeHealth,
                            consoleState = termuxConsole,
                            termuxStatusMessage = transient.termuxStatusMessage,
                            showTermuxUnlockHelper = transient.showTermuxUnlockHelper,
                            onSelectEngineMode = viewModel::updateEngineMode,
                            onOpenHomeNiche = {
                                viewModel.selectTab(0)
                                viewModel.openNicheDialog()
                            },
                            onOpenModels = { viewModel.selectTab(3) },
                            onRunFullAutoSetup = {
                                val res = TermuxAutomationManager.runFullAutoSetup(context)
                                viewModel.handleTermuxLaunchResult(res)
                            },
                            onAutoStartBridge = {
                                val res = TermuxAutomationManager.autoStartBridge(context)
                                viewModel.handleTermuxLaunchResult(res)
                            },
                            onRequestTermuxPermission = {
                                termuxPermLauncher.launch(TermuxAutomationManager.PERMISSION_RUN_COMMAND)
                            },
                            onClearConsole = TermuxConsoleBus::clear,
                            onCopyBugReport = {
                                val report = viewModel.buildCurrentBugReport()
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Mr YouTube Auto Bug Report", report))
                                viewModel.setTermuxStatus("Bug report copied! Paste it anywhere to share.")
                            },
                            onSaveBugReport = {
                                saveBugReportLauncher.launch("mr_youtube_auto_bug_report.txt")
                            },
                            onCopyUnlockAndOpenTermux = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "Termux Unlock Command",
                                        TermuxAutomationManager.ONE_TIME_UNLOCK_COMMAND,
                                    ),
                                )
                                viewModel.setTermuxStatus(
                                    "Unlock command copied! Paste it in Termux & press Enter once, then return and tap Run Full Auto-Setup.",
                                    showUnlockHelper = true,
                                )
                                TermuxAutomationManager.openTermux(context)
                            },
                            onOpenFDroid = { TermuxAutomationManager.openFDroid(context) },
                            onImportClientSecret = {
                                importSecretLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                            onConnectYouTube = viewModel::prepareYouTubeOAuth,
                            onSubmitManualOAuthCode = viewModel::handleOAuthRedirect,
                            onDisconnectYouTube = viewModel::disconnectYouTube,
                            onUpdateBridgeUrl = viewModel::updateBridgeUrl,
                            onUpdatePartTwoThreshold = viewModel::updatePartTwoThreshold,
                            onUpdateBgmPath = viewModel::updateBgmPath,
                            onPreviewScript = viewModel::previewBundledScript,
                            onExportScript = viewModel::requestExportScript,
                            onOpenBatterySettings = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                                    )
                                }.onFailure {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                    }
                                }
                            },
                            onLaunchTermux = { TermuxAutomationManager.openTermux(context) },
                            onOpenUrl = { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            },
                            onOpenTutorial = viewModel::openTutorial,
                            onOpenAbout = viewModel::openAbout,
                            onShowInfo = viewModel::showInfoGuide,
                        )
                    }
                }
            }

            LiquidBottomBar(
                items = navItems,
                selectedIndex = transient.selectedTab,
                onSelect = viewModel::selectTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            AnimatedVisibility(
                visible = transient.statusBanner != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 66.dp, start = 18.dp, end = 18.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(VoidBlack.copy(alpha = 0.88f))
                        .border(1.2.dp, NeonCyan, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = transient.statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                }
            }

            if (transient.exportedScriptPreview != null && transient.exportedScriptName != null) {
                ScriptPreviewDialog(
                    fileName = transient.exportedScriptName.orEmpty(),
                    content = transient.exportedScriptPreview.orEmpty(),
                    onDismiss = viewModel::closeScriptPreview,
                )
            }

            if (transient.showNicheDialog) {
                NicheConfigDialog(
                    current = settings,
                    onDismiss = viewModel::closeNicheDialog,
                    onSave = viewModel::saveNicheConfig,
                )
            }

            transient.activeInfoGuide?.let { topic ->
                InfoGuideDialog(
                    topic = topic,
                    onDismiss = viewModel::dismissInfoGuide,
                    onOpenUrl = { url ->
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    },
                )
            }

            TutorialOverlay(
                visible = transient.showTutorialOverlay,
                onDismiss = viewModel::dismissTutorial,
            )
        }
    }
}

@Composable
private fun ScriptPreviewDialog(
    fileName: String,
    content: String,
    onDismiss: () -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LiquidGlassCard(
            cornerRadius = 26.dp,
            accentPrimary = NeonCyan,
            accentSecondary = NeonMint,
            fillAlpha = 0.92f,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(fileName, style = MaterialTheme.typography.titleLarge, color = NeonCyan)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = TextPrimary)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xD8050811))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(text = content, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
                Spacer(modifier = Modifier.height(10.dp))
                LiquidNeonButton(
                    text = "Copy Full $fileName",
                    icon = Icons.Rounded.ContentCopy,
                    accentStart = NeonMint,
                    accentEnd = NeonCyan,
                    onClick = { clipboard.setText(AnnotatedString(content)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
