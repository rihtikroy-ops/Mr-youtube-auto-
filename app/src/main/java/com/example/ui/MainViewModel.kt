package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.docs.AppSelfAuditItem
import com.example.data.engine.AutoClipsEngine
import com.example.data.engine.ChannelSeoKit
import com.example.data.engine.ClipFilter
import com.example.data.engine.ClipQuality
import com.example.data.engine.ClipRatio
import com.example.data.engine.ClipStartOffset
import com.example.data.engine.ClipTransition
import com.example.data.engine.CopilotFixAction
import com.example.data.engine.FixActionTarget
import com.example.data.engine.LiveDiagnosticsEngine
import com.example.data.engine.LiveTelemetrySnapshot
import com.example.data.engine.OrchestratorResult
import com.example.data.engine.PhotoCropAspect
import com.example.data.engine.ScannedChannelVideo
import com.example.data.engine.TermuxAutomationManager
import com.example.data.engine.TermuxConsoleBus
import com.example.data.engine.TermuxLaunchResult
import com.example.data.engine.TermuxReadiness
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ClipQueueEntity
import com.example.data.local.ModelAssetEntity
import com.example.data.local.PipelineLogEntity
import com.example.data.local.PipelineRunEntity
import com.example.data.local.PipelineStage
import com.example.data.local.VideoRecordEntity
import com.example.data.model.VideoScriptJson
import com.example.data.model.VideoScriptValidator
import com.example.data.network.BridgeHealthStatus
import com.example.data.network.OAuthClientConfig
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.AutomationSettings
import com.example.data.preferences.EngineMode
import com.example.data.repository.AutomationRepository
import com.example.data.security.AdminAuthManager
import com.example.ui.components.InfoGuideTopic
import com.example.ui.screens.StorageFootprint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class MainTransientState(
    val studioTab: Int = 0, // 0: Copilot, 1: Auto Clips, 2: Queue & Auto, 3: AI Agent, 4: Settings
    val selectedTab: Int = 0, // Premium Vault 6-tab index (0..5)
    val isPremiumUnlocked: Boolean = false,
    val showPremiumVault: Boolean = false,
    val showAdminAuthDialog: Boolean = false,
    val adminAuthError: String? = null,
    val showTutorialOverlay: Boolean = false,
    val showAboutScreen: Boolean = false,
    val showNicheDialog: Boolean = false,
    val activeInfoGuide: InfoGuideTopic? = null,
    val activeStage: PipelineStage = PipelineStage.IDLE,
    val isPipelineRunning: Boolean = false,
    val isForegroundActive: Boolean = true,
    val bridgeHealth: BridgeHealthStatus = BridgeHealthStatus(online = false),
    val freeStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val statusBanner: String? = null,
    val previewThumbnailPath: String? = null,
    val previewBackgroundUri: Uri? = null,
    val previewHeadline: String = "WATCH TILL END",
    val previewScript: VideoScriptJson = VideoScriptValidator.sampleSchemaTemplate(),
    val jsonValidationMessage: String? = null,
    val pendingOAuthUri: Uri? = null,
    val exportedScriptPreview: String? = null,
    val exportedScriptName: String? = null,
    val pendingExportAssetName: String? = null,
    val telemetry: LiveTelemetrySnapshot = LiveTelemetrySnapshot(),
    val ramHistory: List<Float> = emptyList(),
    val runStartedMillis: Long = 0L,
    val runElapsedSec: Long = 0L,
    val termuxReadiness: TermuxReadiness = TermuxReadiness(installed = false, runCommandPermissionGranted = false),
    val termuxStatusMessage: String? = null,
    val showTermuxUnlockHelper: Boolean = false,
    // Copilot Studio state
    val isChatBusy: Boolean = false,
    val selectedPhotoUri: Uri? = null,
    val editedPhotoPath: String? = null,
    val photoEditSummary: String? = null,
    val isPhotoBusy: Boolean = false,
    val selectedPdfUri: Uri? = null,
    val generatedPdfPath: String? = null,
    val generatedPdfPreviewPath: String? = null,
    val pdfSummary: String? = null,
    val isPdfBusy: Boolean = false,
    // Auto Clips Studio state
    val isClipBusy: Boolean = false,
    val clipStatusMessage: String? = null,
    val scannedChannelVideos: List<ScannedChannelVideo> = emptyList(),
    val activeGeneratedClip: ClipQueueEntity? = null,
    val latestChannelSeoKit: ChannelSeoKit? = null,
    val pendingExportClipPath: String? = null,
    val pendingExportClipFileName: String? = null,
    // Settings, Storage & Diagnostics state
    val storageFootprint: StorageFootprint = StorageFootprint(),
    val selfAuditResults: List<AppSelfAuditItem> = emptyList(),
    val pendingBugReportExport: Boolean = false,
)

class MainViewModel(
    private val repository: AutomationRepository,
) : ViewModel() {

    val settings: StateFlow<AutomationSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutomationSettings())

    val models: StateFlow<List<ModelAssetEntity>> = repository.models
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videos: StateFlow<List<VideoRecordEntity>> = repository.videos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val logs: StateFlow<List<PipelineLogEntity>> = repository.logs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val runs: StateFlow<List<PipelineRunEntity>> = repository.runs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val clipQueue: StateFlow<List<ClipQueueEntity>> = repository.clipQueue
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val chatMessages: StateFlow<List<ChatMessageEntity>> = repository.chatMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _transient = MutableStateFlow(MainTransientState())
    val transient: StateFlow<MainTransientState> = _transient.asStateFlow()

    private var initialTutorialChecked = false
    private var contextRef: Context? = null

    init {
        refreshStorageAndBridge()
        // Note: Tutorial overlay is gated inside Premium Vault rather than popping on frontline studio screen!
        viewModelScope.launch {
            repository.settings.collect { /* keep reactive settings warm */ }
        }
        // Lifecycle-aware polling: saves battery by pausing when app goes to background
        viewModelScope.launch {
            var tick = 0
            while (true) {
                if (_transient.value.isForegroundActive || _transient.value.isPipelineRunning) {
                    sampleTelemetryNow(checkBridge = tick % 2 == 0)
                    if (_transient.value.isPipelineRunning && _transient.value.runStartedMillis > 0L) {
                        val elapsed = (System.currentTimeMillis() - _transient.value.runStartedMillis) / 1000L
                        _transient.value = _transient.value.copy(runElapsedSec = elapsed.coerceAtLeast(0L))
                    }
                    tick++
                }
                delay(2000L)
            }
        }
    }

    fun attachContext(context: Context) {
        contextRef = context.applicationContext
        refreshTermuxReadiness()
        sampleTelemetryNow(checkBridge = true)
    }

    fun refreshTermuxReadiness() {
        val ctx = contextRef ?: return
        val readiness = TermuxAutomationManager.getReadiness(ctx)
        _transient.value = _transient.value.copy(termuxReadiness = readiness)
    }

    fun setTermuxStatus(message: String, showUnlockHelper: Boolean = false) {
        _transient.value = _transient.value.copy(
            termuxStatusMessage = message,
            showTermuxUnlockHelper = showUnlockHelper,
            statusBanner = message,
        )
    }

    fun handleTermuxLaunchResult(result: TermuxLaunchResult, pollBridge: Boolean = true) {
        refreshTermuxReadiness()
        when (result) {
            is TermuxLaunchResult.Launched -> {
                _transient.value = _transient.value.copy(
                    termuxStatusMessage = result.message,
                    showTermuxUnlockHelper = false,
                    statusBanner = result.message,
                )
                if (pollBridge) pollBridgeAfterLaunch()
            }
            is TermuxLaunchResult.NotInstalled -> {
                setTermuxStatus("Termux is not installed yet. Install Termux from F-Droid first.")
            }
            is TermuxLaunchResult.PermissionMissing -> {
                setTermuxStatus("Allow 'Run commands in Termux' permission once, then tap Run Auto-Setup.")
            }
            is TermuxLaunchResult.BlockedOrFailed -> {
                setTermuxStatus(
                    message = "Termux blocked the command. Paste the 1-time Unlock command below in Termux, then tap Run Auto-Setup again.",
                    showUnlockHelper = true,
                )
            }
        }
    }

    private fun pollBridgeAfterLaunch() {
        viewModelScope.launch {
            repeat(15) {
                delay(2000L)
                val health = repository.checkBridgeHealth()
                if (health.online) {
                    repository.syncTermuxModelStatuses()
                    _transient.value = _transient.value.copy(
                        bridgeHealth = health,
                        termuxStatusMessage = "Termux bridge is ONLINE at 127.0.0.1:8787!",
                        statusBanner = "Termux bridge connected!",
                    )
                    return@launch
                }
            }
        }
    }

    fun setForegroundActive(active: Boolean) {
        _transient.value = _transient.value.copy(isForegroundActive = active)
        if (active) refreshTermuxReadiness()
        if (active) sampleTelemetryNow(checkBridge = true)
    }

    private fun sampleTelemetryNow(checkBridge: Boolean) {
        val ctx = contextRef ?: return
        viewModelScope.launch {
            val baseSnap = LiveDiagnosticsEngine.sampleDeviceTelemetry(ctx)
            val free = repository.downloader.availableStorageBytes()
            val total = repository.downloader.totalStorageBytes()
            var bridgeHealth = _transient.value.bridgeHealth
            var latency = _transient.value.telemetry.bridgeLatencyMs
            if (checkBridge) {
                val startNs = System.nanoTime()
                bridgeHealth = repository.checkBridgeHealth()
                latency = if (bridgeHealth.online) ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L) else -1L
                if (bridgeHealth.online) {
                    repository.syncTermuxModelStatuses()
                }
            }
            val updatedSnap = baseSnap.copy(bridgeLatencyMs = latency)
            val nextHistory = (_transient.value.ramHistory + updatedSnap.deviceRamPercent).takeLast(24)
            _transient.value = _transient.value.copy(
                telemetry = updatedSnap,
                ramHistory = nextHistory,
                freeStorageBytes = free,
                totalStorageBytes = total,
                bridgeHealth = bridgeHealth,
            )
        }
    }

    fun handleFixTarget(target: FixActionTarget) {
        when (target) {
            FixActionTarget.OPEN_NICHE -> {
                selectTab(0)
                openNicheDialog()
            }
            FixActionTarget.OPEN_MODELS -> selectTab(3)
            FixActionTarget.OPEN_SETUP_OAUTH -> {
                selectTab(5)
                showInfoGuide(InfoGuideTopic.YOUTUBE_OAUTH)
            }
            FixActionTarget.OPEN_SETUP_BRIDGE -> selectTab(5)
            FixActionTarget.OPEN_TERMUX_GUIDE -> {
                selectTab(5)
                showInfoGuide(InfoGuideTopic.TERMUX_BRIDGE)
            }
            FixActionTarget.OPEN_HOME_SCHEDULER -> selectTab(0)
            FixActionTarget.OPEN_PIPELINE -> selectTab(2)
            FixActionTarget.OPEN_HISTORY -> selectTab(4)
            FixActionTarget.NONE -> Unit
        }
    }

    fun selectStudioTab(index: Int) {
        val next = index.coerceIn(0, 4)
        _transient.value = _transient.value.copy(
            studioTab = next,
            showAboutScreen = false,
        )
        if (next == 4) refreshStorageFootprint()
    }

    fun selectTab(index: Int) {
        _transient.value = _transient.value.copy(
            selectedTab = index.coerceIn(0, 5),
            showAboutScreen = false,
        )
    }

    // --- Premium Vault & Admin/Biometric Gate ---

    fun openPremiumPressed() {
        if (_transient.value.isPremiumUnlocked) {
            _transient.value = _transient.value.copy(showPremiumVault = true)
        } else {
            _transient.value = _transient.value.copy(
                showAdminAuthDialog = true,
                adminAuthError = null,
            )
        }
    }

    fun dismissAdminAuthDialog() {
        _transient.value = _transient.value.copy(
            showAdminAuthDialog = false,
            adminAuthError = null,
        )
    }

    fun attemptAdminLogin(email: String, password: String) {
        if (AdminAuthManager.verifyCredentials(email, password)) {
            _transient.value = _transient.value.copy(
                isPremiumUnlocked = true,
                showAdminAuthDialog = false,
                showPremiumVault = true,
                adminAuthError = null,
                statusBanner = "Premium Admin Vault unlocked!",
            )
        } else {
            _transient.value = _transient.value.copy(
                adminAuthError = "Invalid admin email or password.",
            )
        }
    }

    fun onBiometricUnlockSucceeded() {
        _transient.value = _transient.value.copy(
            isPremiumUnlocked = true,
            showAdminAuthDialog = false,
            showPremiumVault = true,
            adminAuthError = null,
            statusBanner = "Unlocked via Biometric authentication!",
        )
    }

    fun onAdminAuthError(message: String) {
        _transient.value = _transient.value.copy(adminAuthError = message)
    }

    fun exitPremiumVault(lockSession: Boolean = false) {
        _transient.value = _transient.value.copy(
            showPremiumVault = false,
            showAboutScreen = false,
            isPremiumUnlocked = if (lockSession) false else _transient.value.isPremiumUnlocked,
            statusBanner = if (lockSession) "Premium Vault locked." else null,
        )
    }

    fun openTutorial() {
        _transient.value = _transient.value.copy(showTutorialOverlay = true)
    }

    fun dismissTutorial(markCompleted: Boolean = true) {
        _transient.value = _transient.value.copy(showTutorialOverlay = false)
        if (markCompleted) {
            viewModelScope.launch { repository.preferences.setTutorialCompleted(true) }
        }
    }

    fun openAbout() {
        _transient.value = _transient.value.copy(showAboutScreen = true)
    }

    fun closeAbout() {
        _transient.value = _transient.value.copy(showAboutScreen = false)
    }

    fun openNicheDialog() {
        _transient.value = _transient.value.copy(showNicheDialog = true)
    }

    fun closeNicheDialog() {
        _transient.value = _transient.value.copy(showNicheDialog = false)
    }

    fun showInfoGuide(topic: InfoGuideTopic) {
        _transient.value = _transient.value.copy(activeInfoGuide = topic)
    }

    fun dismissInfoGuide() {
        _transient.value = _transient.value.copy(activeInfoGuide = null)
    }

    fun clearBanner() {
        _transient.value = _transient.value.copy(statusBanner = null)
    }

    fun showToastBanner(message: String) {
        _transient.value = _transient.value.copy(statusBanner = message)
    }

    fun formatBytes(bytes: Long): String = repository.downloader.formatBytes(bytes)

    fun refreshStorageAndBridge() {
        sampleTelemetryNow(checkBridge = true)
        viewModelScope.launch {
            val free = repository.downloader.availableStorageBytes()
            val total = repository.downloader.totalStorageBytes()
            val health = repository.checkBridgeHealth()
            if (health.online) repository.syncTermuxModelStatuses()
            _transient.value = _transient.value.copy(
                freeStorageBytes = free,
                totalStorageBytes = total,
                bridgeHealth = health,
            )
        }
    }

    fun saveNicheConfig(
        niche: String,
        customPrompt: String,
        visualStyle: String,
        researchQuery: String,
        accentHex: String,
    ) {
        viewModelScope.launch {
            repository.updateNicheConfig(niche, customPrompt, visualStyle, researchQuery, accentHex)
            _transient.value = _transient.value.copy(
                showNicheDialog = false,
                previewScript = VideoScriptValidator.sampleSchemaTemplate(niche, visualStyle),
                statusBanner = "Channel blueprint saved: $niche ($visualStyle)",
            )
        }
    }

    fun toggleDailyAutomation(enabled: Boolean) {
        val currentSettings = settings.value
        if (enabled && (!currentSettings.nicheConfigured || currentSettings.contentNiche.isBlank())) {
            _transient.value = _transient.value.copy(
                showNicheDialog = true,
                statusBanner = "First choose what type of videos to automate.",
            )
            return
        }
        viewModelScope.launch {
            val next = repository.toggleAutomation(enabled)
            if (next == -1L) {
                _transient.value = _transient.value.copy(
                    showNicheDialog = true,
                    statusBanner = "Select a content niche before starting daily automation.",
                )
            } else {
                _transient.value = _transient.value.copy(
                    statusBanner = if (enabled) "Daily automation scheduled via WorkManager" else "Daily automation paused",
                )
            }
        }
    }

    fun updateUploadTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateUploadTime(hour, minute)
            _transient.value = _transient.value.copy(
                statusBanner = "Preferred upload time updated to %02d:%02d".format(hour, minute),
            )
        }
    }

    fun applyMasterPrompt(prompt: String, runFirstVideoNow: Boolean = false) {
        if (prompt.isBlank()) {
            _transient.value = _transient.value.copy(statusBanner = "Enter a prompt describing your month automation plan first.")
            return
        }
        viewModelScope.launch {
            val plan = repository.applyMasterPrompt(prompt)
            _transient.value = _transient.value.copy(
                previewScript = VideoScriptValidator.sampleSchemaTemplate(plan.niche, plan.visualStyle),
                statusBanner = "AI Agent Configured & Scheduled: ${plan.summary}",
            )
            if (runFirstVideoNow && !_transient.value.isPipelineRunning) {
                runPipelineNow(resumeCheckpoint = false)
            }
        }
    }

    fun updateCampaignSchedule(campaignDays: Int, startDateMillis: Long, resetProgress: Boolean = false) {
        viewModelScope.launch {
            repository.updateCampaignSchedule(campaignDays, startDateMillis, resetProgress)
            val label = if (campaignDays == 0) "Continuous" else "$campaignDays days"
            _transient.value = _transient.value.copy(statusBanner = "Campaign duration updated: $label")
        }
    }

    fun updateStudioAiConfig(
        elevenLabsApiKey: String,
        elevenLabsVoiceId: String,
        higgsfieldApiKey: String,
        higgsfieldApiSecret: String,
        autoSelfHealEnabled: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateStudioAiConfig(
                elevenLabsApiKey = elevenLabsApiKey,
                elevenLabsVoiceId = elevenLabsVoiceId,
                higgsfieldApiKey = higgsfieldApiKey,
                higgsfieldApiSecret = higgsfieldApiSecret,
                autoSelfHealEnabled = autoSelfHealEnabled,
            )
            _transient.value = _transient.value.copy(statusBanner = "Studio AI & Auto-Self-Heal settings saved!")
        }
    }

    fun runPipelineNow(resumeCheckpoint: Boolean = false) {
        if (_transient.value.isPipelineRunning) return
        val currentSettings = settings.value
        if (!currentSettings.nicheConfigured || currentSettings.contentNiche.isBlank()) {
            _transient.value = _transient.value.copy(
                showNicheDialog = true,
                statusBanner = "Choose your channel niche & style first before running the pipeline.",
            )
            return
        }
        viewModelScope.launch {
            _transient.value = _transient.value.copy(
                isPipelineRunning = true,
                activeStage = PipelineStage.RESEARCH,
                selectedTab = 1,
                runStartedMillis = System.currentTimeMillis(),
                runElapsedSec = 0L,
            )
            val result = repository.runPipelineNow(resumeCheckpoint = resumeCheckpoint) { stage ->
                _transient.value = _transient.value.copy(activeStage = stage)
            }
            val banner = when (result) {
                is OrchestratorResult.Success -> "Pipeline completed: ${result.title}"
                is OrchestratorResult.Cancelled -> result.message
                is OrchestratorResult.NicheNotConfigured -> result.message
                is OrchestratorResult.BridgeOffline -> "Termux bridge offline — open Setup tab to start orchestrator.py"
                is OrchestratorResult.Failure -> "Failed at ${result.stage.label}: ${result.message} (Checkpoint saved!)"
            }
            _transient.value = _transient.value.copy(
                isPipelineRunning = false,
                activeStage = PipelineStage.IDLE,
                runStartedMillis = 0L,
                statusBanner = banner,
                showNicheDialog = result is OrchestratorResult.NicheNotConfigured,
            )
            refreshStorageAndBridge()
        }
    }

    fun cancelPipeline() {
        viewModelScope.launch {
            repository.cancelPipeline()
            _transient.value = _transient.value.copy(statusBanner = "Cancelling active stage (checkpoint preserved)...")
        }
    }

    fun clearCheckpoint() {
        viewModelScope.launch {
            repository.clearCheckpoint()
            _transient.value = _transient.value.copy(statusBanner = "Cleared saved checkpoint")
        }
    }

    fun downloadModel(model: ModelAssetEntity) {
        viewModelScope.launch {
            val res = repository.downloadModel(model)
            _transient.value = _transient.value.copy(
                statusBanner = res.fold(
                    onSuccess = {
                        if (_transient.value.bridgeHealth.online) "Started Termux download for ${model.fileName}"
                        else "Verified ${model.fileName} (app storage)"
                    },
                    onFailure = { "Download error: ${it.message}" },
                ),
            )
            refreshStorageAndBridge()
        }
    }

    fun cancelModelDownload(model: ModelAssetEntity) {
        viewModelScope.launch {
            repository.cancelModelDownload(model)
            _transient.value = _transient.value.copy(statusBanner = "Cancelled ${model.fileName}")
        }
    }

    fun deleteModel(model: ModelAssetEntity) {
        viewModelScope.launch {
            repository.removeModel(model)
            _transient.value = _transient.value.copy(statusBanner = "Removed ${model.fileName}")
            refreshStorageAndBridge()
        }
    }

    fun importClientSecret(uri: Uri) {
        viewModelScope.launch {
            val res = repository.importClientSecretFromUri(uri)
            _transient.value = _transient.value.copy(
                statusBanner = res.fold(
                    onSuccess = { "Imported ${it.clientType} OAuth JSON! Tap Connect YouTube." },
                    onFailure = { "Invalid JSON: ${it.message}" },
                ),
            )
        }
    }

    fun prepareYouTubeOAuth() {
        val s = settings.value
        if (s.oauthClientId.isBlank()) {
            _transient.value = _transient.value.copy(
                selectedTab = 5,
                showAboutScreen = false,
                activeInfoGuide = InfoGuideTopic.YOUTUBE_OAUTH,
                statusBanner = "Import your free Google Cloud client_secret.json first.",
            )
            return
        }
        val req = repository.oAuthManager.buildAuthorizationRequest(
            OAuthClientConfig(s.oauthClientId, s.oauthClientSecret, s.oauthRedirectUri, s.oauthClientType),
        )
        viewModelScope.launch {
            repository.preferences.savePendingOAuthPkce(req.codeVerifier, req.state)
            _transient.value = _transient.value.copy(pendingOAuthUri = req.uri)
        }
    }

    fun consumePendingOAuthUri() {
        _transient.value = _transient.value.copy(pendingOAuthUri = null)
    }

    fun handleOAuthRedirect(codeOrUrl: String) {
        viewModelScope.launch {
            val res = repository.completeOAuthCallback(codeOrUrl)
            _transient.value = _transient.value.copy(
                statusBanner = res.fold(
                    onSuccess = { "Connected YouTube channel: $it" },
                    onFailure = { "OAuth failed: ${it.message}" },
                ),
            )
        }
    }

    fun disconnectYouTube() {
        viewModelScope.launch {
            repository.preferences.disconnectYouTube()
            _transient.value = _transient.value.copy(statusBanner = "YouTube account disconnected")
        }
    }

    fun updateBridgeUrl(url: String) {
        viewModelScope.launch {
            repository.preferences.setBridgeUrl(url)
            refreshStorageAndBridge()
            _transient.value = _transient.value.copy(statusBanner = "Bridge settings saved")
        }
    }

    fun updateEngineMode(mode: com.example.data.preferences.EngineMode) {
        viewModelScope.launch {
            repository.setEngineMode(mode)
            _transient.value = _transient.value.copy(
                statusBanner = "Engine Mode: ${mode.shortLabel}",
            )
        }
    }

    fun updateLanguageMode(mode: String) {
        viewModelScope.launch { repository.preferences.setLanguageMode(mode) }
    }

    fun updatePartTwoThreshold(views: Long) {
        viewModelScope.launch { repository.preferences.setPartTwoThreshold(views) }
    }

    fun updateBgmPath(path: String) {
        viewModelScope.launch { repository.preferences.setBgmPath(path) }
    }

    fun setThumbnailBackgroundUri(uri: Uri?) {
        _transient.value = _transient.value.copy(previewBackgroundUri = uri)
        if (uri != null) {
            _transient.value = _transient.value.copy(statusBanner = "Custom background selected! Tap Render Thumbnail.")
        }
    }

    fun renderPreviewThumbnail(headline: String) {
        _transient.value = _transient.value.copy(previewHeadline = headline)
        val accentHex = settings.value.thumbnailAccentHex
        val bgUri = _transient.value.previewBackgroundUri
        viewModelScope.launch {
            val res = repository.thumbnailRenderer.renderThumbnail(
                overlayText = headline,
                sourceImageUri = bgUri,
                accentHex = accentHex,
            )
            res.fold(
                onSuccess = { file ->
                    repository.addLocalPreviewLog("Rendered high-contrast Canvas thumbnail: ${file.name}")
                    _transient.value = _transient.value.copy(
                        previewThumbnailPath = file.absolutePath,
                        statusBanner = "Thumbnail rendered on-device via Android Canvas!",
                    )
                },
                onFailure = { err ->
                    _transient.value = _transient.value.copy(statusBanner = "Thumbnail error: ${err.message}")
                },
            )
        }
    }

    fun validateJsonSample(rawJson: String) {
        val result = VideoScriptValidator.parseAndValidate(rawJson)
        _transient.value = _transient.value.copy(
            jsonValidationMessage = result.fold(
                onSuccess = { "Valid strict JSON (${it.scenePrompts.size} scenes, ${it.title.length}/70 chars)" },
                onFailure = { "Invalid JSON: ${it.message}" },
            ),
        )
    }

    fun refreshYouTubeStats() {
        viewModelScope.launch {
            val res = repository.refreshUploadedVideoStats()
            _transient.value = _transient.value.copy(
                statusBanner = res.fold(
                    onSuccess = { "Synced stats for $it uploaded video(s)" },
                    onFailure = { it.message ?: "Unable to sync stats" },
                ),
            )
        }
    }

    fun uploadLocalVideo(video: VideoRecordEntity) {
        viewModelScope.launch {
            _transient.value = _transient.value.copy(statusBanner = "Uploading \"${video.title}\" to YouTube...")
            val res = repository.uploadLocalVideo(video)
            _transient.value = _transient.value.copy(
                statusBanner = res.fold(
                    onSuccess = { "Uploaded to YouTube: $it" },
                    onFailure = { "Upload failed: ${it.message}" },
                ),
            )
        }
    }

    fun deleteVideo(video: VideoRecordEntity) {
        viewModelScope.launch {
            repository.deleteVideo(video)
            _transient.value = _transient.value.copy(statusBanner = "Removed \"${video.title}\" from history")
        }
    }

    fun clearLogs() {
        viewModelScope.launch { repository.clearLogs() }
    }

    fun previewBundledScript(assetName: String) {
        viewModelScope.launch {
            val content = repository.readAssetScript(assetName)
            _transient.value = _transient.value.copy(
                exportedScriptName = assetName,
                exportedScriptPreview = content,
            )
        }
    }

    fun requestExportScript(assetName: String) {
        _transient.value = _transient.value.copy(pendingExportAssetName = assetName)
    }

    fun clearPendingExport() {
        _transient.value = _transient.value.copy(pendingExportAssetName = null)
    }

    fun exportAssetToUri(assetName: String, uri: Uri) {
        viewModelScope.launch {
            val res = repository.exportAssetToUri(assetName, uri)
            _transient.value = _transient.value.copy(
                pendingExportAssetName = null,
                statusBanner = res.fold(
                    onSuccess = { "Saved $assetName to your device!" },
                    onFailure = { "Export failed: ${it.message}" },
                ),
            )
        }
    }

    fun buildCurrentBugReport(): String {
        val t = _transient.value
        return com.example.data.engine.TermuxConsoleBus.buildBugReport(
            settings = settings.value,
            readiness = t.termuxReadiness,
            bridgeOnline = t.bridgeHealth.online,
            bridgeError = t.bridgeHealth.error,
            freeStorageLabel = formatBytes(t.freeStorageBytes),
            ramUsedMb = t.telemetry.deviceRamUsedMb,
            ramTotalMb = t.telemetry.deviceRamTotalMb,
            recentLogs = logs.value,
        )
    }

    fun closeScriptPreview() {
        _transient.value = _transient.value.copy(exportedScriptName = null, exportedScriptPreview = null)
    }

    // --- Copilot Studio: AI Chat, Prompt-Fix, Photo Editor, PDF Studio ---

    fun sendCopilotChat(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank() || _transient.value.isChatBusy) return
        viewModelScope.launch {
            _transient.value = _transient.value.copy(isChatBusy = true)
            val reply = repository.sendCopilotMessage(
                prompt = clean,
                bridgeHealth = _transient.value.bridgeHealth,
                consoleState = TermuxConsoleBus.state.value,
            )
            _transient.value = _transient.value.copy(isChatBusy = false)
            // If user explicitly asked to fix/repair something, apply safe auto-fixes right away
            if (clean.lowercase().contains("fix") && reply.suggestedAction != CopilotFixAction.NONE) {
                executeCopilotFix(reply.suggestedAction)
            }
        }
    }

    fun clearCopilotChat() {
        viewModelScope.launch { repository.clearChatHistory() }
    }

    fun executeCopilotFix(action: CopilotFixAction) {
        val ctx = contextRef
        viewModelScope.launch {
            when (action) {
                CopilotFixAction.SWITCH_HYBRID_AUTO -> {
                    repository.setEngineMode(EngineMode.AUTO)
                    _transient.value = _transient.value.copy(statusBanner = "Fixed: Switched Engine Mode -> Hybrid Auto!")
                }
                CopilotFixAction.ENABLE_SELF_HEAL -> {
                    repository.setSelfHealEnabled(true)
                    repository.setEngineMode(EngineMode.AUTO)
                    _transient.value = _transient.value.copy(statusBanner = "Fixed: Auto-Self-Heal + Hybrid Auto enabled!")
                }
                CopilotFixAction.CLEAR_CHECKPOINT -> {
                    repository.clearCheckpoint()
                    _transient.value = _transient.value.copy(statusBanner = "Fixed: Cleared stuck checkpoint!")
                }
                CopilotFixAction.START_TERMUX_BRIDGE -> {
                    if (ctx != null) {
                        val res = TermuxAutomationManager.autoStartBridge(ctx)
                        handleTermuxLaunchResult(res)
                    }
                }
                CopilotFixAction.RUN_FULL_TERMUX_SETUP -> {
                    if (ctx != null) {
                        val res = TermuxAutomationManager.runFullAutoSetup(ctx)
                        handleTermuxLaunchResult(res)
                    }
                }
                CopilotFixAction.DOWNLOAD_BEST_AGENT -> setupBestFreeAiAgent()
                CopilotFixAction.OPEN_YOUTUBE_OAUTH -> {
                    selectTab(5)
                    if (_transient.value.isPremiumUnlocked) {
                        _transient.value = _transient.value.copy(showPremiumVault = true)
                        showInfoGuide(InfoGuideTopic.YOUTUBE_OAUTH)
                    } else {
                        openPremiumPressed()
                        _transient.value = _transient.value.copy(
                            statusBanner = "Unlock Premium Vault to connect YouTube OAuth in Setup tab.",
                        )
                    }
                }
                CopilotFixAction.OPEN_PREMIUM_VAULT -> openPremiumPressed()
                CopilotFixAction.NONE -> Unit
            }
        }
    }

    fun setSelectedPhotoUri(uri: Uri?) {
        _transient.value = _transient.value.copy(selectedPhotoUri = uri, editedPhotoPath = null, photoEditSummary = null)
    }

    fun resetPhotoEdit() {
        _transient.value = _transient.value.copy(
            editedPhotoPath = null,
            photoEditSummary = null,
            statusBanner = "Reset to original photo.",
        )
    }

    fun applyPhotoEditPrompt(
        prompt: String,
        cropAspect: PhotoCropAspect = PhotoCropAspect.ORIGINAL,
        rotateDegrees: Int = 0,
    ) {
        val uri = _transient.value.selectedPhotoUri ?: run {
            _transient.value = _transient.value.copy(statusBanner = "Pick a photo first to edit.")
            return
        }
        viewModelScope.launch {
            _transient.value = _transient.value.copy(isPhotoBusy = true)
            val res = repository.editPhotoWithPrompt(uri, prompt, cropAspect, rotateDegrees)
            _transient.value = _transient.value.copy(
                isPhotoBusy = false,
                editedPhotoPath = res.getOrNull()?.outputFile?.absolutePath,
                photoEditSummary = res.getOrNull()?.appliedSummary,
                statusBanner = res.fold(
                    onSuccess = { "Photo edited: ${it.appliedSummary}" },
                    onFailure = { "Photo edit failed: ${it.message}" },
                ),
            )
            refreshStorageFootprint()
        }
    }

    fun setSelectedPdfUri(uri: Uri?) {
        _transient.value = _transient.value.copy(selectedPdfUri = uri)
    }

    fun generatePdfFromPrompt(title: String, body: String) {
        viewModelScope.launch {
            _transient.value = _transient.value.copy(isPdfBusy = true)
            val res = repository.createPdfWithPrompt(title, body)
            _transient.value = _transient.value.copy(
                isPdfBusy = false,
                generatedPdfPath = res.getOrNull()?.outputFile?.absolutePath,
                generatedPdfPreviewPath = res.getOrNull()?.previewBitmapFile?.absolutePath,
                pdfSummary = res.getOrNull()?.summary,
                statusBanner = res.fold(
                    onSuccess = { it.summary },
                    onFailure = { "PDF creation failed: ${it.message}" },
                ),
            )
        }
    }

    fun editPickedPdfWithPrompt(note: String, watermark: String) {
        val uri = _transient.value.selectedPdfUri ?: run {
            _transient.value = _transient.value.copy(statusBanner = "Pick an existing PDF first.")
            return
        }
        viewModelScope.launch {
            _transient.value = _transient.value.copy(isPdfBusy = true)
            val res = repository.editPdfWithPrompt(uri, note, watermark)
            _transient.value = _transient.value.copy(
                isPdfBusy = false,
                generatedPdfPath = res.getOrNull()?.outputFile?.absolutePath,
                generatedPdfPreviewPath = res.getOrNull()?.previewBitmapFile?.absolutePath,
                pdfSummary = res.getOrNull()?.summary,
                statusBanner = res.fold(
                    onSuccess = { it.summary },
                    onFailure = { "PDF edit failed: ${it.message}" },
                ),
            )
        }
    }

    // --- Auto Clips Studio, Clip Queue & Random Niche Auto-Pilot ---

    fun scanChannelForClips(channelUrl: String) {
        val clean = channelUrl.trim()
        if (clean.isBlank() || _transient.value.isClipBusy) return
        viewModelScope.launch {
            _transient.value = _transient.value.copy(
                isClipBusy = true,
                clipStatusMessage = "Scanning viral videos on channel...",
            )
            val res = repository.scanChannelForClips(clean)
            _transient.value = _transient.value.copy(
                isClipBusy = false,
                scannedChannelVideos = res.getOrDefault(emptyList()),
                clipStatusMessage = res.fold(
                    onSuccess = { "Found ${it.size} viral videos. Tap any to auto-clip <=60s!" },
                    onFailure = { it.message ?: "Channel scan failed" },
                ),
                statusBanner = res.fold(
                    onSuccess = { "Loaded ${it.size} viral channel videos" },
                    onFailure = { it.message ?: "Channel scan failed" },
                ),
            )
        }
    }

    fun processVideoClipUrl(
        videoUrl: String,
        durationSec: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        filter: ClipFilter,
        transition: ClipTransition,
        burnCaptions: Boolean,
        nicheHint: String,
        startOffset: ClipStartOffset = ClipStartOffset.AUTO,
    ) {
        val clean = videoUrl.trim()
        if (clean.isBlank() || _transient.value.isClipBusy) return
        viewModelScope.launch {
            _transient.value = _transient.value.copy(
                isClipBusy = true,
                clipStatusMessage = "Extracting viral ${durationSec}s clip (${ratio.value} ${quality.value} • ${filter.value}) + SEO...",
            )
            val res = repository.generateClipFromLink(
                url = clean,
                durationSec = durationSec,
                ratio = ratio,
                quality = quality,
                filter = filter,
                transition = transition,
                burnCaptions = burnCaptions,
                nicheHint = nicheHint,
                startOffset = startOffset,
            )
            _transient.value = _transient.value.copy(
                isClipBusy = false,
                activeGeneratedClip = res.getOrNull(),
                clipStatusMessage = res.fold(
                    onSuccess = { "Clip ready! Preview video & SEO below, then Approve Upload or Schedule." },
                    onFailure = { "Clip failed: ${it.message}" },
                ),
                statusBanner = res.fold(
                    onSuccess = { "Viral clip created & saved to Queue!" },
                    onFailure = { "Clip failed: ${it.message}" },
                ),
            )
        }
    }

    fun processLocalVideoClip(
        uri: Uri,
        durationSec: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        filter: ClipFilter,
        transition: ClipTransition,
        nicheHint: String,
        startOffset: ClipStartOffset = ClipStartOffset.AUTO,
    ) {
        if (_transient.value.isClipBusy) return
        viewModelScope.launch {
            _transient.value = _transient.value.copy(
                isClipBusy = true,
                clipStatusMessage = "Trimming up to ${durationSec}s (${startOffset.label}) & generating viral thumbnail + SEO...",
            )
            val res = repository.generateClipFromLocalVideo(
                uri = uri,
                durationSec = durationSec,
                ratio = ratio,
                quality = quality,
                filter = filter,
                transition = transition,
                nicheHint = nicheHint,
                startOffset = startOffset,
            )
            _transient.value = _transient.value.copy(
                isClipBusy = false,
                activeGeneratedClip = res.getOrNull(),
                clipStatusMessage = res.fold(
                    onSuccess = { "Local MP4 clipped (${it.durationSec}s) & saved!" },
                    onFailure = { "Local clip failed: ${it.message}" },
                ),
                statusBanner = res.fold(
                    onSuccess = { "Clip trimmed & saved!" },
                    onFailure = { "Local clip failed: ${it.message}" },
                ),
            )
        }
    }

    fun updateActiveOrQueuedClip(clip: ClipQueueEntity, showBanner: Boolean = true) {
        viewModelScope.launch {
            repository.saveOrScheduleClip(clip)
            if (_transient.value.activeGeneratedClip?.id == clip.id) {
                _transient.value = _transient.value.copy(activeGeneratedClip = clip)
            }
            if (showBanner) {
                _transient.value = _transient.value.copy(
                    statusBanner = if (clip.status == "SCHEDULED") "Clip scheduled in Auto Queue!" else "Clip SEO saved!",
                )
            }
        }
    }

    fun approveAndUploadClip(clip: ClipQueueEntity) {
        viewModelScope.launch {
            _transient.value = _transient.value.copy(
                isClipBusy = true,
                statusBanner = "Uploading \"${clip.title}\" to YouTube...",
            )
            repository.saveOrScheduleClip(clip)
            val res = repository.uploadQueuedClip(clip)
            _transient.value = _transient.value.copy(
                isClipBusy = false,
                statusBanner = res.fold(
                    onSuccess = { "Approved & Uploaded to YouTube: $it" },
                    onFailure = { "Upload blocked: ${it.message}" },
                ),
            )
        }
    }

    fun deleteQueuedClip(clip: ClipQueueEntity) {
        viewModelScope.launch {
            repository.deleteQueuedClip(clip)
            if (_transient.value.activeGeneratedClip?.id == clip.id) {
                _transient.value = _transient.value.copy(activeGeneratedClip = null)
            }
            _transient.value = _transient.value.copy(statusBanner = "Removed clip from Queue")
        }
    }

    fun configureRandomAutoPilot(
        enabled: Boolean,
        hour: Int,
        minute: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        customNiche: String = "",
    ) {
        viewModelScope.launch {
            val kit = repository.configureRandomAutoPilot(enabled, hour, minute, ratio, quality, customNiche)
            _transient.value = _transient.value.copy(
                latestChannelSeoKit = kit,
                statusBanner = if (enabled) "Random Viral Auto-Pilot armed for %02d:%02d daily!".format(hour, minute)
                else "Channel SEO Kit (${kit.niche}) updated!",
            )
        }
    }

    fun runRandomViralCycleNow() {
        if (_transient.value.isClipBusy) return
        viewModelScope.launch {
            _transient.value = _transient.value.copy(
                isClipBusy = true,
                clipStatusMessage = "Random Auto-Pilot: Setting up niche SEO, hunting viral video & clipping...",
            )
            val res = repository.runRandomViralCycleNow()
            _transient.value = _transient.value.copy(
                isClipBusy = false,
                activeGeneratedClip = res.getOrNull(),
                clipStatusMessage = res.fold(
                    onSuccess = { "Random Viral Clip Ready: ${it.title}" },
                    onFailure = { "Random Cycle failed: ${it.message}" },
                ),
                statusBanner = res.fold(
                    onSuccess = { "Random Auto-Pilot completed: ${it.title}" },
                    onFailure = { "Random Cycle failed: ${it.message}" },
                ),
            )
        }
    }

    // --- One-Tap Best Free AI Agent Installer & Self-Wiring ---

    fun setupBestFreeAiAgent() {
        val ctx = contextRef
        viewModelScope.launch {
            repository.setSelfHealEnabled(true)
            repository.setEngineMode(EngineMode.AUTO)

            if (ctx != null && _transient.value.termuxReadiness.installed && _transient.value.termuxReadiness.runCommandPermissionGranted) {
                val res = TermuxAutomationManager.runFullAutoSetup(ctx)
                handleTermuxLaunchResult(res)
            }

            // Queue Qwen 2.5 3B + Whisper Tiny + Piper EN automatically
            val priorityIds = listOf("qwen_2_5_3b_q4", "whisper_tiny", "piper_voice_onnx", "piper_voice_config")
            val currentModels = models.value
            priorityIds.forEach { id ->
                val m = currentModels.firstOrNull { it.id == id }
                if (m != null && m.status != com.example.data.local.ModelStatus.VERIFIED.name) {
                    repository.downloadModel(m)
                }
            }
            _transient.value = _transient.value.copy(
                statusBanner = "Auto-wiring Best Free AI Agent (Qwen + Whisper + Piper + Hybrid Self-Heal)!",
            )
        }
    }

    // --- Settings, Themes, Storage Footprint, Self-Audit & MP4 Export ---

    fun selectAppTheme(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.preferences.setAppThemeMode(mode)
            _transient.value = _transient.value.copy(
                statusBanner = "Theme activated: ${mode.title}",
            )
        }
    }

    fun toggleReducedMotion(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setReducedMotion(enabled)
            _transient.value = _transient.value.copy(
                statusBanner = if (enabled) "Reduced Motion ON — Smooth FPS boost active" else "Full Liquid Plasma animations restored",
            )
        }
    }

    fun toggleHaptics(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setHapticsEnabled(enabled)
        }
    }

    fun toggleAdminBiometric(enabled: Boolean) {
        if (!_transient.value.isPremiumUnlocked) return
        viewModelScope.launch {
            repository.preferences.setAdminBiometricEnabled(enabled)
            _transient.value = _transient.value.copy(
                statusBanner = if (enabled) "Vault Biometric unlock enabled" else "Vault restricted to Email/Password",
            )
        }
    }

    fun refreshStorageFootprint() {
        viewModelScope.launch {
            val fp = repository.computeStorageFootprint()
            _transient.value = _transient.value.copy(storageFootprint = fp)
        }
    }

    fun cleanTempCache() {
        viewModelScope.launch {
            val freed = repository.cleanTempCache()
            val fp = repository.computeStorageFootprint()
            _transient.value = _transient.value.copy(
                storageFootprint = fp,
                editedPhotoPath = null,
                photoEditSummary = null,
                generatedPdfPreviewPath = null,
                statusBanner = "Cleaned scratch cache — freed ${formatBytes(freed)}!",
            )
        }
    }

    fun runAppSelfAudit() {
        val ctx = contextRef
        viewModelScope.launch {
            val bioOk = ctx?.let {
                AdminAuthManager.checkBiometricSupport(it) == AdminAuthManager.BiometricSupport.READY
            } ?: false
            val audit = repository.runAppSelfAudit(
                bridgeOnline = _transient.value.bridgeHealth.online,
                freeStorageBytes = _transient.value.freeStorageBytes,
                biometricAvailable = bioOk,
            )
            _transient.value = _transient.value.copy(
                selfAuditResults = audit,
                statusBanner = "Self-Audit Complete: ${audit.count { it.passed }}/${audit.size} healthy",
            )
        }
    }

    fun requestExportClipMp4(clip: ClipQueueEntity) {
        val src = File(clip.localVideoPath)
        if (!src.exists()) {
            _transient.value = _transient.value.copy(statusBanner = "Clip MP4 file is missing.")
            return
        }
        val safeTitle = clip.title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28).ifBlank { "viral_clip" }
        _transient.value = _transient.value.copy(
            pendingExportClipPath = src.absolutePath,
            pendingExportClipFileName = "${safeTitle}_${System.currentTimeMillis()}.mp4",
        )
    }

    fun clearPendingClipExport() {
        _transient.value = _transient.value.copy(
            pendingExportClipPath = null,
            pendingExportClipFileName = null,
        )
    }

    fun exportClipMp4ToUri(targetUri: Uri) {
        val ctx = contextRef ?: return
        val srcPath = _transient.value.pendingExportClipPath ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    File(srcPath).inputStream().use { input ->
                        ctx.contentResolver.openOutputStream(targetUri)?.use { out -> input.copyTo(out) }
                            ?: error("Could not open target MP4 file.")
                    }
                }
            }
            _transient.value = _transient.value.copy(
                pendingExportClipPath = null,
                pendingExportClipFileName = null,
                statusBanner = res.fold(
                    onSuccess = { "Clip MP4 saved to your device!" },
                    onFailure = { "MP4 export failed: ${it.message}" },
                ),
            )
        }
    }

    class Factory(private val repository: AutomationRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
