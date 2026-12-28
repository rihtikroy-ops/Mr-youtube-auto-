package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.engine.OrchestratorResult
import com.example.data.local.ModelAssetEntity
import com.example.data.local.PipelineLogEntity
import com.example.data.local.PipelineRunEntity
import com.example.data.local.PipelineStage
import com.example.data.local.VideoRecordEntity
import com.example.data.model.VideoScriptJson
import com.example.data.model.VideoScriptValidator
import com.example.data.network.BridgeHealthStatus
import com.example.data.network.OAuthClientConfig
import com.example.data.preferences.AutomationSettings
import com.example.data.repository.AutomationRepository
import com.example.ui.components.InfoGuideTopic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainTransientState(
    val selectedTab: Int = 0,
    val showTutorialOverlay: Boolean = false,
    val showAboutScreen: Boolean = false,
    val showNicheDialog: Boolean = false,
    val activeInfoGuide: InfoGuideTopic? = null,
    val activeStage: PipelineStage = PipelineStage.IDLE,
    val isPipelineRunning: Boolean = false,
    val bridgeHealth: BridgeHealthStatus = BridgeHealthStatus(online = false),
    val freeStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val statusBanner: String? = null,
    val previewThumbnailPath: String? = null,
    val previewHeadline: String = "WATCH TILL END",
    val previewScript: VideoScriptJson = VideoScriptValidator.sampleSchemaTemplate(),
    val jsonValidationMessage: String? = null,
    val pendingOAuthUri: Uri? = null,
    val exportedScriptPreview: String? = null,
    val exportedScriptName: String? = null,
    val pendingExportAssetName: String? = null,
    val telemetry: com.example.data.engine.LiveTelemetrySnapshot = com.example.data.engine.LiveTelemetrySnapshot(),
    val ramHistory: List<Float> = emptyList(),
    val runStartedMillis: Long = 0L,
    val runElapsedSec: Long = 0L,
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

    private val _transient = MutableStateFlow(MainTransientState())
    val transient: StateFlow<MainTransientState> = _transient.asStateFlow()

    private var initialTutorialChecked = false
    private var contextRef: android.content.Context? = null

    init {
        refreshStorageAndBridge()
        viewModelScope.launch {
            repository.settings.collect { s ->
                // Check once at app startup so tutorial never unexpectedly re-opens mid-session
                if (!initialTutorialChecked) {
                    initialTutorialChecked = true
                    if (!s.tutorialCompleted) {
                        _transient.value = _transient.value.copy(showTutorialOverlay = true)
                    }
                }
            }
        }
        viewModelScope.launch {
            var tick = 0
            while (true) {
                sampleTelemetryNow(checkBridge = tick % 2 == 0)
                if (_transient.value.isPipelineRunning && _transient.value.runStartedMillis > 0L) {
                    val elapsed = (System.currentTimeMillis() - _transient.value.runStartedMillis) / 1000L
                    _transient.value = _transient.value.copy(runElapsedSec = elapsed.coerceAtLeast(0L))
                }
                tick++
                kotlinx.coroutines.delay(2000L)
            }
        }
    }

    fun attachContext(context: android.content.Context) {
        contextRef = context.applicationContext
        sampleTelemetryNow(checkBridge = true)
    }

    private fun sampleTelemetryNow(checkBridge: Boolean) {
        val ctx = contextRef ?: return
        viewModelScope.launch {
            val baseSnap = com.example.data.engine.LiveDiagnosticsEngine.sampleDeviceTelemetry(ctx)
            val free = repository.downloader.availableStorageBytes()
            val total = repository.downloader.totalStorageBytes()
            var bridgeHealth = _transient.value.bridgeHealth
            var latency = _transient.value.telemetry.bridgeLatencyMs
            if (checkBridge) {
                val startNs = System.nanoTime()
                bridgeHealth = repository.checkBridgeHealth()
                latency = if (bridgeHealth.online) ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L) else -1L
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

    fun handleFixTarget(target: com.example.data.engine.FixActionTarget) {
        when (target) {
            com.example.data.engine.FixActionTarget.OPEN_NICHE -> {
                selectTab(0)
                openNicheDialog()
            }
            com.example.data.engine.FixActionTarget.OPEN_MODELS -> selectTab(3)
            com.example.data.engine.FixActionTarget.OPEN_SETUP_OAUTH -> {
                selectTab(5)
                showInfoGuide(InfoGuideTopic.YOUTUBE_OAUTH)
            }
            com.example.data.engine.FixActionTarget.OPEN_SETUP_BRIDGE -> selectTab(5)
            com.example.data.engine.FixActionTarget.OPEN_TERMUX_GUIDE -> {
                selectTab(5)
                showInfoGuide(InfoGuideTopic.TERMUX_BRIDGE)
            }
            com.example.data.engine.FixActionTarget.OPEN_HOME_SCHEDULER -> selectTab(0)
            com.example.data.engine.FixActionTarget.OPEN_PIPELINE -> selectTab(2)
            com.example.data.engine.FixActionTarget.OPEN_HISTORY -> selectTab(4)
            com.example.data.engine.FixActionTarget.NONE -> Unit
        }
    }

    fun selectTab(index: Int) {
        _transient.value = _transient.value.copy(
            selectedTab = index.coerceIn(0, 5),
            showAboutScreen = false,
        )
    }

    fun openTutorial() {
        _transient.value = _transient.value.copy(showTutorialOverlay = true)
    }

    fun dismissTutorial(markCompleted: Boolean = true) {
        _transient.value = _transient.value.copy(showTutorialOverlay = false)
        if (markCompleted) {
            viewModelScope.launch {
                repository.preferences.setTutorialCompleted(true)
            }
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

    fun refreshStorageAndBridge() {
        val ctx = contextRef
        if (ctx != null) {
            sampleTelemetryNow(checkBridge = true)
            return
        }
        viewModelScope.launch {
            val free = repository.downloader.availableStorageBytes()
            val total = repository.downloader.totalStorageBytes()
            val health = repository.checkBridgeHealth()
            _transient.value = _transient.value.copy(
                freeStorageBytes = free,
                totalStorageBytes = total,
                bridgeHealth = health,
            )
        }
    }

    fun formatBytes(bytes: Long): String = repository.downloader.formatBytes(bytes)

    fun saveNicheConfig(
        niche: String,
        customPrompt: String,
        visualStyle: String,
        researchQuery: String,
        accentHex: String,
    ) {
        if (niche.isBlank()) {
            _transient.value = _transient.value.copy(statusBanner = "Please enter or select a content niche.")
            return
        }
        viewModelScope.launch {
            repository.updateNicheConfig(niche, customPrompt, visualStyle, researchQuery, accentHex)
            _transient.value = _transient.value.copy(
                showNicheDialog = false,
                previewScript = VideoScriptValidator.sampleSchemaTemplate(niche, visualStyle),
                statusBanner = "Content niche saved: $niche ($visualStyle)",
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

    fun runPipelineNow() {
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
            val result = repository.runPipelineNow { stage ->
                _transient.value = _transient.value.copy(activeStage = stage)
            }
            val banner = when (result) {
                is OrchestratorResult.Success -> "Pipeline completed: ${result.title}"
                is OrchestratorResult.NicheNotConfigured -> result.message
                is OrchestratorResult.BridgeOffline -> "Termux bridge offline — open Setup tab to start orchestrator.py"
                is OrchestratorResult.Failure -> "Failed at ${result.stage.label}: ${result.message}"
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

    fun downloadModel(model: ModelAssetEntity) {
        viewModelScope.launch {
            val res = repository.downloadModel(model)
            _transient.value = _transient.value.copy(
                statusBanner = res.fold(
                    onSuccess = { "Verified ${model.fileName}" },
                    onFailure = { "Download error: ${it.message}" },
                ),
            )
            refreshStorageAndBridge()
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
                    onSuccess = { "OAuth client_secret.json imported! Tap Connect YouTube." },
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
        val uri = repository.oAuthManager.buildAuthorizationUri(
            OAuthClientConfig(s.oauthClientId, s.oauthClientSecret, s.oauthRedirectUri),
        )
        _transient.value = _transient.value.copy(pendingOAuthUri = uri)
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

    fun updateLanguageMode(mode: String) {
        viewModelScope.launch { repository.preferences.setLanguageMode(mode) }
    }

    fun updatePartTwoThreshold(views: Long) {
        viewModelScope.launch { repository.preferences.setPartTwoThreshold(views) }
    }

    fun updateBgmPath(path: String) {
        viewModelScope.launch { repository.preferences.setBgmPath(path) }
    }

    fun renderPreviewThumbnail(headline: String) {
        _transient.value = _transient.value.copy(previewHeadline = headline)
        val accentHex = settings.value.thumbnailAccentHex
        viewModelScope.launch {
            val res = repository.thumbnailRenderer.renderThumbnail(headline, accentHex = accentHex)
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
            previewScript = result.getOrDefault(_transient.value.previewScript),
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
                    onSuccess = { "Synced stats for $it uploaded videos" },
                    onFailure = { it.message ?: "Unable to sync stats" },
                ),
            )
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

    fun closeScriptPreview() {
        _transient.value = _transient.value.copy(exportedScriptName = null, exportedScriptPreview = null)
    }

    class Factory(private val repository: AutomationRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
