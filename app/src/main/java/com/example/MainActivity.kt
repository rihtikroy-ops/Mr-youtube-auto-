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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.QueuePlayNext
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.engine.ClipFilter
import com.example.data.engine.ClipQuality
import com.example.data.engine.ClipRatio
import com.example.data.engine.ClipStartOffset
import com.example.data.engine.ClipTransition
import com.example.data.engine.TermuxAutomationManager
import com.example.data.engine.TermuxConsoleBus
import com.example.data.security.AdminAuthManager
import com.example.ui.MainViewModel
import com.example.ui.components.AdminAuthDialog
import com.example.ui.components.InfoGuideDialog
import com.example.ui.components.LiquidBottomBar
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidNavItem
import com.example.ui.components.LiquidNeonButton
import com.example.ui.components.LiquidPlasmaBackground
import com.example.ui.components.NicheConfigDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AiAgentHubScreen
import com.example.ui.screens.AiStudioCopilotScreen
import com.example.ui.screens.AutoClipsScreen
import com.example.ui.screens.ClipQueueAndRandomScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LiveMonitorScreen
import com.example.ui.screens.ModelsScreen
import com.example.ui.screens.PipelineScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupGuideScreen
import com.example.ui.screens.TutorialOverlay
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.MrYouTubeAutoTheme
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import java.io.File

class MainActivity : FragmentActivity() {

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
            val activeSettings by viewModel.settings.collectAsStateWithLifecycle()
            MrYouTubeAutoTheme(themeMode = activeSettings.resolvedThemeMode()) {
                MrYouTubeAutoRoot(
                    activity = this,
                    viewModel = viewModel,
                )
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
            intent.data = null
            setIntent(intent)
            if (uriStr == lastHandledOAuthUri) return
            lastHandledOAuthUri = uriStr
            viewModel.handleOAuthRedirect(uriStr)
        }
    }
}

private val studioNavItems = listOf(
    LiquidNavItem("copilot", "Copilot", Icons.Outlined.AutoAwesome, Icons.Rounded.AutoAwesome, "nav_studio_copilot"),
    LiquidNavItem("autoclips", "Clips", Icons.Outlined.ContentCut, Icons.Rounded.ContentCut, "nav_studio_clips"),
    LiquidNavItem("queue", "Queue", Icons.Outlined.QueuePlayNext, Icons.Rounded.QueuePlayNext, "nav_studio_queue"),
    LiquidNavItem("agent", "Agent", Icons.Outlined.SmartToy, Icons.Rounded.SmartToy, "nav_studio_agent"),
    LiquidNavItem("settings", "Settings", Icons.Outlined.Settings, Icons.Rounded.Settings, "nav_studio_settings"),
)

private val vaultNavItems = listOf(
    LiquidNavItem("home", "Home", Icons.Outlined.Dashboard, Icons.Rounded.Dashboard, "nav_home"),
    LiquidNavItem("live", "Live", Icons.Outlined.MonitorHeart, Icons.Rounded.MonitorHeart, "nav_live"),
    LiquidNavItem("pipeline", "Flow", Icons.Outlined.AutoAwesomeMotion, Icons.Rounded.AutoAwesomeMotion, "nav_pipeline"),
    LiquidNavItem("models", "Models", Icons.Outlined.Memory, Icons.Rounded.Memory, "nav_models"),
    LiquidNavItem("history", "Stats", Icons.Outlined.History, Icons.Rounded.History, "nav_history"),
    LiquidNavItem("setup", "Setup", Icons.Outlined.Settings, Icons.Rounded.Settings, "nav_setup"),
)

private data class PendingClipParams(
    val durationSec: Int,
    val ratio: ClipRatio,
    val quality: ClipQuality,
    val filter: ClipFilter,
    val transition: ClipTransition,
    val nicheHint: String,
    val startOffset: ClipStartOffset,
)

@Composable
private fun MrYouTubeAutoRoot(
    activity: FragmentActivity,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val runs by viewModel.runs.collectAsStateWithLifecycle()
    val clipQueue by viewModel.clipQueue.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val transient by viewModel.transient.collectAsStateWithLifecycle()
    val termuxConsole by TermuxConsoleBus.state.collectAsStateWithLifecycle()

    var pendingClipParams by remember {
        mutableStateOf(
            PendingClipParams(
                60,
                ClipRatio.R_9_16,
                ClipQuality.Q_1080,
                ClipFilter.CINEMATIC,
                ClipTransition.FADE,
                "Viral Moments",
                ClipStartOffset.AUTO,
            ),
        )
    }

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

    // Zero-permission Photo Picker for Studio Photo Editor & Vault Thumbnail Studio
    val pickStudioPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.setSelectedPhotoUri(uri)
    }

    val saveEditedPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg"),
    ) { uri ->
        val srcPath = transient.editedPhotoPath
        if (uri != null && !srcPath.isNullOrBlank()) {
            runCatching {
                File(srcPath).inputStream().use { input ->
                    context.contentResolver.openOutputStream(uri)?.use { out -> input.copyTo(out) }
                        ?: error("Could not open target image file.")
                }
            }.onSuccess {
                viewModel.setTermuxStatus("Edited photo saved to your device!")
            }.onFailure { err ->
                viewModel.setTermuxStatus("Photo export failed: ${err.message}")
            }
        }
    }

    val pickPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.setSelectedPdfUri(uri)
    }

    val saveGeneratedPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        val srcPath = transient.generatedPdfPath
        if (uri != null && !srcPath.isNullOrBlank()) {
            runCatching {
                File(srcPath).inputStream().use { input ->
                    context.contentResolver.openOutputStream(uri)?.use { out -> input.copyTo(out) }
                        ?: error("Could not open target PDF destination.")
                }
            }.onSuccess {
                viewModel.setTermuxStatus("PDF saved to your device!")
            }.onFailure { err ->
                viewModel.setTermuxStatus("PDF save failed: ${err.message}")
            }
        }
    }

    val pickLocalVideoClipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.processLocalVideoClip(
                uri = uri,
                durationSec = pendingClipParams.durationSec,
                ratio = pendingClipParams.ratio,
                quality = pendingClipParams.quality,
                filter = pendingClipParams.filter,
                transition = pendingClipParams.transition,
                nicheHint = pendingClipParams.nicheHint,
                startOffset = pendingClipParams.startOffset,
            )
        }
    }

    // Zero-permission Android Photo Picker for Thumbnail Studio background (Vault)
    val pickThumbnailBgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.setThumbnailBackgroundUri(uri)
    }

    val importSecretLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importClientSecret(uri)
    }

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

    val exportClipMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportClipMp4ToUri(uri)
        } else {
            viewModel.clearPendingClipExport()
        }
    }

    LaunchedEffect(transient.pendingExportClipFileName) {
        transient.pendingExportClipFileName?.let { fileName ->
            exportClipMp4Launcher.launch(fileName)
        }
    }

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

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* Graceful no-op */ }

    val termuxPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshTermuxReadiness()
        if (granted) {
            val result = TermuxAutomationManager.runFullAutoSetup(context)
            viewModel.handleTermuxLaunchResult(result)
        } else {
            viewModel.setTermuxStatus(
                "Permission denied. Open App Info -> Permissions -> allow 'Run commands in Termux', or use the 1-time Unlock command.",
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

    BackHandler(enabled = transient.showTutorialOverlay) {
        viewModel.dismissTutorial()
    }

    BackHandler(enabled = !transient.showTutorialOverlay && transient.showAboutScreen) {
        viewModel.closeAbout()
    }

    BackHandler(
        enabled = transient.showPremiumVault && !transient.showTutorialOverlay && !transient.showAboutScreen,
    ) {
        if (transient.selectedTab != 0) {
            viewModel.selectTab(0)
        } else {
            viewModel.exitPremiumVault(lockSession = false)
        }
    }

    BackHandler(
        enabled = !transient.showPremiumVault && !transient.showTutorialOverlay && !transient.showAboutScreen && transient.studioTab != 0,
    ) {
        viewModel.selectStudioTab(0)
    }

    val biometricSupport = remember { AdminAuthManager.checkBiometricSupport(context) }
    val palette = LocalAppPalette.current

    LiquidPlasmaBackground(
        intensity = if (settings.automationEnabled || transient.isPipelineRunning || transient.isClipBusy) 1.25f else 0.95f,
        reducedMotion = settings.reducedMotion,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars),
            ) {
                if (!transient.showPremiumVault) {
                    if (!transient.showAboutScreen) {
                        StudioTopHeader(
                            themeLabel = settings.resolvedThemeMode().title,
                            isUnlocked = transient.isPremiumUnlocked,
                            onOpenPremium = viewModel::openPremiumPressed,
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = if (transient.showAboutScreen) -1 else transient.studioTab,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                (fadeIn() + slideInHorizontally { it / 8 * dir }) togetherWith
                                    (fadeOut() + slideOutHorizontally { -it / 8 * dir })
                            },
                            label = "studio_tab_transition",
                        ) { tab ->
                            when (tab) {
                                -1 -> AboutScreen(onBack = viewModel::closeAbout)
                                0 -> AiStudioCopilotScreen(
                                    transient = transient,
                                    chatMessages = chatMessages,
                                    onSendChat = viewModel::sendCopilotChat,
                                    onClearChat = viewModel::clearCopilotChat,
                                    onExecuteFix = viewModel::executeCopilotFix,
                                    onPickPhoto = {
                                        pickStudioPhotoLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    onEditPhoto = viewModel::applyPhotoEditPrompt,
                                    onResetPhotoEdit = viewModel::resetPhotoEdit,
                                    onSaveEditedPhoto = {
                                        saveEditedPhotoLauncher.launch("mr_yt_edited_${System.currentTimeMillis()}.jpg")
                                    },
                                    onGeneratePdf = viewModel::generatePdfFromPrompt,
                                    onPickExistingPdf = {
                                        pickPdfLauncher.launch(arrayOf("application/pdf"))
                                    },
                                    onEditExistingPdf = viewModel::editPickedPdfWithPrompt,
                                    onSaveGeneratedPdf = {
                                        saveGeneratedPdfLauncher.launch("mr_yt_studio_${System.currentTimeMillis()}.pdf")
                                    },
                                    onOpenAiAgentTab = { viewModel.selectStudioTab(3) },
                                    onCopyToast = viewModel::showToastBanner,
                                )
                                1 -> AutoClipsScreen(
                                    transient = transient,
                                    defaultNiche = settings.contentNiche,
                                    onScanChannel = viewModel::scanChannelForClips,
                                    onProcessVideoLink = viewModel::processVideoClipUrl,
                                    onPickLocalVideo = { dur, ratio, quality, filter, trans, niche, startOffset ->
                                        pendingClipParams = PendingClipParams(dur, ratio, quality, filter, trans, niche, startOffset)
                                        pickLocalVideoClipLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                                        )
                                    },
                                    onSaveAndScheduleClip = { clip -> viewModel.updateActiveOrQueuedClip(clip, true) },
                                    onApproveUploadClip = viewModel::approveAndUploadClip,
                                    onExportClipMp4 = viewModel::requestExportClipMp4,
                                    onOpenQueueTab = { viewModel.selectStudioTab(2) },
                                    onCopyToast = viewModel::showToastBanner,
                                )
                                2 -> ClipQueueAndRandomScreen(
                                    settings = settings,
                                    transient = transient,
                                    clipQueue = clipQueue,
                                    onConfigureRandomAutoPilot = viewModel::configureRandomAutoPilot,
                                    onRunRandomCycleNow = viewModel::runRandomViralCycleNow,
                                    onUpdateClip = { clip -> viewModel.updateActiveOrQueuedClip(clip, true) },
                                    onUploadClip = viewModel::approveAndUploadClip,
                                    onExportClipMp4 = viewModel::requestExportClipMp4,
                                    onDeleteClip = viewModel::deleteQueuedClip,
                                )
                                3 -> AiAgentHubScreen(
                                    models = models,
                                    transient = transient,
                                    formatBytes = viewModel::formatBytes,
                                    onOneTapSetupAndDownloadAll = viewModel::setupBestFreeAiAgent,
                                    onDownloadModel = viewModel::downloadModel,
                                    onCancelDownload = viewModel::cancelModelDownload,
                                    onDeleteModel = viewModel::deleteModel,
                                    onOpenUrl = { url ->
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                    },
                                )
                                else -> SettingsScreen(
                                    settings = settings,
                                    transient = transient,
                                    videoCount = videos.size,
                                    clipCount = clipQueue.size,
                                    chatCount = chatMessages.size,
                                    logCount = logs.size,
                                    formatBytes = viewModel::formatBytes,
                                    onSelectTheme = viewModel::selectAppTheme,
                                    onToggleReducedMotion = viewModel::toggleReducedMotion,
                                    onToggleHaptics = viewModel::toggleHaptics,
                                    onToggleAdminBiometric = viewModel::toggleAdminBiometric,
                                    onRefreshFootprint = viewModel::refreshStorageFootprint,
                                    onCleanTempCache = viewModel::cleanTempCache,
                                    onRunSelfAudit = viewModel::runAppSelfAudit,
                                    onExportBugReport = {
                                        saveBugReportLauncher.launch("mr_youtube_auto_diagnostics.txt")
                                    },
                                    onOpenAbout = viewModel::openAbout,
                                    onOpenTutorial = viewModel::openTutorial,
                                    onOpenPremium = viewModel::openPremiumPressed,
                                )
                            }
                        }
                    }
                } else {
                    if (!transient.showAboutScreen) {
                        PremiumVaultHeader(
                            onBackToStudio = { viewModel.exitPremiumVault(lockSession = false) },
                            onLockVault = { viewModel.exitPremiumVault(lockSession = true) },
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = if (transient.showAboutScreen) -1 else transient.selectedTab,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                (fadeIn() + slideInHorizontally { it / 8 * dir }) togetherWith
                                    (fadeOut() + slideOutHorizontally { -it / 8 * dir })
                            },
                            label = "vault_tab_transition",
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
                                    onUpdateCampaignSchedule = viewModel::updateCampaignSchedule,
                                    onApplyMasterPrompt = viewModel::applyMasterPrompt,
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
                                    onUpdateStudioAiConfig = viewModel::updateStudioAiConfig,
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
                }
            }

            if (!transient.showAboutScreen) {
                if (!transient.showPremiumVault) {
                    LiquidBottomBar(
                        items = studioNavItems,
                        selectedIndex = transient.studioTab,
                        onSelect = viewModel::selectStudioTab,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                } else {
                    LiquidBottomBar(
                        items = vaultNavItems,
                        selectedIndex = transient.selectedTab,
                        onSelect = viewModel::selectTab,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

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
                        .background(palette.voidBg.copy(alpha = 0.92f))
                        .border(1.2.dp, palette.primary, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = transient.statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                }
            }

            if (transient.showAdminAuthDialog) {
                AdminAuthDialog(
                    biometricSupport = biometricSupport,
                    errorMessage = transient.adminAuthError,
                    onDismiss = viewModel::dismissAdminAuthDialog,
                    onLoginSubmit = viewModel::attemptAdminLogin,
                    onBiometricPressed = {
                        AdminAuthManager.authenticateWithBiometric(
                            activity = activity,
                            onSuccess = viewModel::onBiometricUnlockSucceeded,
                            onError = viewModel::onAdminAuthError,
                        )
                    },
                )
            }

            if (transient.showPremiumVault) {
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
            }

            TutorialOverlay(
                visible = transient.showTutorialOverlay,
                onDismiss = viewModel::dismissTutorial,
            )
        }
    }
}

@Composable
private fun StudioTopHeader(
    themeLabel: String,
    isUnlocked: Boolean,
    onOpenPremium: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = if (palette.isTerminalGrid) ">_ MR YOUTUBE STUDIO" else "MR YOUTUBE STUDIO",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (palette.isTerminalGrid) palette.primary else TextPrimary,
            )
            Text(
                text = "Free Offline AI • $themeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = palette.primary,
            )
        }
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            palette.amber.copy(alpha = 0.24f),
                            palette.secondary.copy(alpha = 0.24f),
                        ),
                    ),
                )
                .border(1.2.dp, palette.amber.copy(alpha = 0.8f), RoundedCornerShape(50))
                .clickable(onClick = onOpenPremium)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("open_premium_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (isUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.WorkspacePremium,
                contentDescription = "Open Premium Admin Vault",
                tint = palette.amber,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "PREMIUM",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = palette.amber,
            )
        }
    }
}

@Composable
private fun PremiumVaultHeader(
    onBackToStudio: () -> Unit,
    onLockVault: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(50))
                .clickable(onClick = onBackToStudio)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("vault_back_to_studio"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back to Studio",
                tint = palette.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Studio", style = MaterialTheme.typography.labelMedium, color = palette.primary)
        }

        Text(
            text = "PREMIUM ADMIN VAULT",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = palette.amber,
        )

        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .background(NeonCrimson.copy(alpha = 0.16f))
                .border(1.dp, NeonCrimson.copy(alpha = 0.6f), RoundedCornerShape(50))
                .clickable(onClick = onLockVault)
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("lock_premium_vault_button"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = "Lock Premium Vault", tint = NeonCrimson, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Lock", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NeonCrimson)
        }
    }
}

@Composable
private fun ScriptPreviewDialog(
    fileName: String,
    content: String,
    onDismiss: () -> Unit,
) {
    val palette = LocalAppPalette.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LiquidGlassCard(
            cornerRadius = 26.dp,
            accentPrimary = palette.primary,
            accentSecondary = palette.mint,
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
                    Text(fileName, style = MaterialTheme.typography.titleLarge, color = palette.primary)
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
                        .background(palette.voidBg.copy(alpha = 0.88f))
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
                    accentStart = palette.mint,
                    accentEnd = palette.primary,
                    onClick = { clipboard.setText(AnnotatedString(content)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
