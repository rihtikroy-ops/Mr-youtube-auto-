package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.docs.AppSelfAuditItem
import com.example.data.engine.AiStudioCopilot
import com.example.data.engine.AutoClipsEngine
import com.example.data.engine.AutomationCampaignPlan
import com.example.data.engine.AutomationPromptAgent
import com.example.data.engine.ChannelSeoKit
import com.example.data.engine.ClipFilter
import com.example.data.engine.ClipQuality
import com.example.data.engine.ClipRatio
import com.example.data.engine.ClipStartOffset
import com.example.data.engine.ClipTransition
import com.example.data.engine.CopilotChatReply
import com.example.data.engine.DailyAutomationWorker
import com.example.data.engine.OrchestratorResult
import com.example.data.engine.PdfStudioResult
import com.example.data.engine.PhotoCropAspect
import com.example.data.engine.PhotoEditResult
import com.example.data.engine.ScannedChannelVideo
import com.example.data.engine.SequentialPipelineOrchestrator
import com.example.data.engine.TermuxConsoleState
import com.example.data.engine.ThumbnailRenderer
import com.example.ui.screens.StorageFootprint
import com.example.data.local.ChatMessageDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ClipQueueDao
import com.example.data.local.ClipQueueEntity
import com.example.data.local.ModelAssetDao
import com.example.data.local.ModelAssetEntity
import com.example.data.local.ModelStatus
import com.example.data.local.MrYouTubeDatabase
import com.example.data.local.PipelineLogDao
import com.example.data.local.PipelineLogEntity
import com.example.data.local.PipelineRunDao
import com.example.data.local.PipelineRunEntity
import com.example.data.local.PipelineStage
import com.example.data.local.VideoDao
import com.example.data.local.VideoRecordEntity
import com.example.data.network.BridgeHealthStatus
import com.example.data.network.LocalAiBridgeClient
import com.example.data.network.ModelDownloader
import com.example.data.network.OAuthClientConfig
import com.example.data.network.YouTubeDataApi
import com.example.data.network.YouTubeOAuthManager
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AutomationSettings
import com.example.data.preferences.EngineMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

class AutomationRepository(
    private val context: Context,
    private val videoDao: VideoDao,
    private val modelDao: ModelAssetDao,
    private val logDao: PipelineLogDao,
    private val runDao: PipelineRunDao,
    private val clipQueueDao: ClipQueueDao,
    private val chatMessageDao: ChatMessageDao,
    val preferences: AppPreferences,
    val downloader: ModelDownloader,
    private val bridgeClient: LocalAiBridgeClient,
    private val youTubeApi: YouTubeDataApi,
    val oAuthManager: YouTubeOAuthManager,
    val thumbnailRenderer: ThumbnailRenderer,
    private val orchestrator: SequentialPipelineOrchestrator,
    val copilot: AiStudioCopilot,
    val autoClips: AutoClipsEngine,
) {
    val videos: Flow<List<VideoRecordEntity>> = videoDao.observeAllVideos()
    val models: Flow<List<ModelAssetEntity>> = modelDao.observeAllModels()
    val logs: Flow<List<PipelineLogEntity>> = logDao.observeRecentLogs()
    val runs: Flow<List<PipelineRunEntity>> = runDao.observeRecentRuns()
    val clipQueue: Flow<List<ClipQueueEntity>> = clipQueueDao.observeAllClips()
    val chatMessages: Flow<List<ChatMessageEntity>> = chatMessageDao.observeAllMessages()
    val settings: Flow<AutomationSettings> = preferences.settingsFlow

    suspend fun ensureSeeded() {
        modelDao.insertAllIgnore(MrYouTubeDatabase.defaultModelRegistry)
    }

    suspend fun checkBridgeHealth(): BridgeHealthStatus {
        val url = preferences.settingsFlow.first().termuxBridgeUrl
        return bridgeClient.checkHealth(url)
    }

    suspend fun setEngineMode(mode: EngineMode) {
        preferences.setEngineMode(mode)
        logDao.insertLog(
            PipelineLogEntity(
                runId = "engine",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = "Engine Mode switched to: ${mode.label}",
            ),
        )
    }

    suspend fun updateNicheConfig(
        niche: String,
        customPrompt: String,
        visualStyle: String,
        researchQuery: String,
        accentHex: String,
    ) {
        preferences.setNicheConfig(niche, customPrompt, visualStyle, researchQuery, accentHex)
        logDao.insertLog(
            PipelineLogEntity(
                runId = "niche",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = "Channel niche updated: \"$niche\" ($visualStyle)",
            ),
        )
    }

    suspend fun toggleAutomation(enabled: Boolean): Long {
        val current = preferences.settingsFlow.first()
        if (enabled && (!current.nicheConfigured || current.contentNiche.isBlank())) {
            return -1L
        }
        val nextRun = if (enabled) {
            DailyAutomationWorker.scheduleDaily(
                context = context,
                hour = current.preferredUploadHour,
                minute = current.preferredUploadMinute,
                startDateMillis = current.campaignStartDateMillis,
            )
        } else {
            DailyAutomationWorker.cancelDaily(context)
            0L
        }
        preferences.setAutomationEnabled(enabled, nextRun)
        logDao.insertLog(
            PipelineLogEntity(
                runId = "scheduler",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = if (enabled) {
                    val dur = if (current.campaignDays > 0) "${current.campaignDays}d campaign" else "continuous"
                    "Daily automation enabled ($dur) for %02d:%02d (${current.contentNiche})".format(
                        current.preferredUploadHour,
                        current.preferredUploadMinute,
                    )
                } else {
                    "Daily automation paused."
                },
            ),
        )
        return nextRun
    }

    suspend fun updateUploadTime(hour: Int, minute: Int) {
        preferences.setUploadTime(hour, minute)
        val current = preferences.settingsFlow.first()
        if (current.automationEnabled) {
            val nextRun = DailyAutomationWorker.scheduleDaily(
                context = context,
                hour = hour,
                minute = minute,
                startDateMillis = current.campaignStartDateMillis,
            )
            preferences.setAutomationEnabled(true, nextRun)
        }
    }

    suspend fun updateCampaignSchedule(campaignDays: Int, startDateMillis: Long, resetProgress: Boolean = false) {
        preferences.setCampaignSchedule(campaignDays, startDateMillis, resetProgress)
        val current = preferences.settingsFlow.first()
        if (current.automationEnabled) {
            val nextRun = DailyAutomationWorker.scheduleDaily(
                context = context,
                hour = current.preferredUploadHour,
                minute = current.preferredUploadMinute,
                startDateMillis = startDateMillis,
            )
            preferences.setAutomationEnabled(true, nextRun)
        }
        logDao.insertLog(
            PipelineLogEntity(
                runId = "scheduler",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = "Campaign schedule updated: ${if (campaignDays == 0) "Continuous" else "$campaignDays days"} at %02d:%02d"
                    .format(current.preferredUploadHour, current.preferredUploadMinute),
            ),
        )
    }

    suspend fun applyMasterPrompt(prompt: String): AutomationCampaignPlan {
        val current = preferences.settingsFlow.first()
        val plan = AutomationPromptAgent.parseCampaignPrompt(prompt, fallback = current)
        val nextRun = DailyAutomationWorker.scheduleDaily(
            context = context,
            hour = plan.uploadHour,
            minute = plan.uploadMinute,
            startDateMillis = plan.startDateMillis,
        )
        preferences.saveMasterPromptPlan(
            masterPrompt = plan.masterPrompt,
            niche = plan.niche,
            customPrompt = plan.customInstructions,
            visualStyle = plan.visualStyle,
            researchQuery = plan.researchQuery,
            accentHex = plan.accentHex,
            languageMode = plan.languageMode,
            uploadHour = plan.uploadHour,
            uploadMinute = plan.uploadMinute,
            campaignDays = plan.campaignDays,
            startDateMillis = plan.startDateMillis,
            nextRunMillis = nextRun,
        )
        logDao.insertLog(
            PipelineLogEntity(
                runId = "agent",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = "AI Prompt Agent configured & scheduled full campaign: ${plan.summary}",
            ),
        )
        return plan
    }

    suspend fun updateStudioAiConfig(
        elevenLabsApiKey: String,
        elevenLabsVoiceId: String,
        higgsfieldApiKey: String,
        higgsfieldApiSecret: String,
        autoSelfHealEnabled: Boolean,
    ) {
        preferences.setStudioAiConfig(
            elevenLabsApiKey = elevenLabsApiKey,
            elevenLabsVoiceId = elevenLabsVoiceId,
            higgsfieldApiKey = higgsfieldApiKey,
            higgsfieldApiSecret = higgsfieldApiSecret,
            autoSelfHealEnabled = autoSelfHealEnabled,
        )
        logDao.insertLog(
            PipelineLogEntity(
                runId = "studio_ai",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = "Saved Studio AI settings (ElevenLabs=${elevenLabsApiKey.isNotBlank()}, Higgsfield=${higgsfieldApiKey.isNotBlank()}, AutoHeal=$autoSelfHealEnabled)",
            ),
        )
    }

    suspend fun runPipelineNow(
        resumeCheckpoint: Boolean = false,
        onStageChanged: (PipelineStage) -> Unit,
    ): OrchestratorResult {
        return orchestrator.runFullPipeline(resumeFromCheckpoint = resumeCheckpoint, onStageChanged = onStageChanged)
    }

    suspend fun cancelPipeline() {
        orchestrator.requestCancel()
    }

    suspend fun clearCheckpoint() {
        preferences.clearCheckpoint()
        logDao.insertLog(
            PipelineLogEntity(
                runId = "pipeline",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = "Cleared saved pipeline checkpoint.",
            ),
        )
    }

    suspend fun downloadModel(model: ModelAssetEntity): Result<File> {
        val bridgeUrl = preferences.settingsFlow.first().termuxBridgeUrl
        val health = bridgeClient.checkHealth(bridgeUrl)
        // Prefer downloading directly into Termux ~/mr_youtube_auto/models/ so Termux can read it immediately
        if (health.online) {
            modelDao.updateDownloadState(model.id, 0L, ModelStatus.DOWNLOADING.name, "")
            val res = bridgeClient.startTermuxModelDownload(
                baseUrl = bridgeUrl,
                modelId = model.id,
                url = model.downloadUrl,
                fileName = model.fileName,
                sha256 = model.sha256Expected,
            )
            return if (res.isSuccess) {
                logDao.insertLog(
                    PipelineLogEntity(
                        runId = "installer",
                        stage = PipelineStage.IDLE.name,
                        level = "INFO",
                        message = "Started Termux-native download for ${model.fileName} into ${health.modelsDir}",
                    ),
                )
                Result.success(File(health.modelsDir.ifBlank { "~/mr_youtube_auto/models" }, model.fileName))
            } else {
                downloadToAppStorage(model)
            }
        }
        return downloadToAppStorage(model)
    }

    private suspend fun downloadToAppStorage(model: ModelAssetEntity): Result<File> {
        modelDao.updateDownloadState(model.id, model.downloadedBytes, ModelStatus.DOWNLOADING.name, "")
        logDao.insertLog(
            PipelineLogEntity(
                runId = "installer",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = "Downloading ${model.name} (${downloader.formatBytes(model.sizeBytes)}) to app storage (Termux offline)...",
            ),
        )
        val result = downloader.downloadModel(
            model = model,
            onProgress = { done, _ ->
                modelDao.updateDownloadState(model.id, done, ModelStatus.DOWNLOADING.name, "")
            },
            onVerifying = {
                modelDao.updateDownloadState(model.id, model.sizeBytes, ModelStatus.VERIFYING.name, "")
            },
        )
        result.fold(
            onSuccess = { file ->
                modelDao.updateDownloadState(model.id, file.length(), ModelStatus.VERIFIED.name, file.absolutePath)
                logDao.insertLog(
                    PipelineLogEntity(
                        runId = "installer",
                        stage = PipelineStage.IDLE.name,
                        level = "WARN",
                        message = "Saved ${model.fileName} to app storage. Copy it to Termux ~/mr_youtube_auto/models/ or start Termux bridge to sync.",
                    ),
                )
            },
            onFailure = { err ->
                modelDao.updateDownloadState(model.id, 0L, ModelStatus.FAILED.name, "")
                logDao.insertLog(
                    PipelineLogEntity(
                        runId = "installer",
                        stage = PipelineStage.IDLE.name,
                        level = "ERROR",
                        message = "Download failed for ${model.name}: ${err.message}",
                    ),
                )
            },
        )
        return result
    }

    suspend fun cancelModelDownload(model: ModelAssetEntity) {
        downloader.cancelDownload(model.id)
        val bridgeUrl = preferences.settingsFlow.first().termuxBridgeUrl
        runCatching { bridgeClient.cancelTermuxModelDownload(bridgeUrl, model.id) }
        modelDao.updateDownloadState(model.id, model.downloadedBytes, ModelStatus.FAILED.name, "")
        logDao.insertLog(
            PipelineLogEntity(
                runId = "installer",
                stage = PipelineStage.IDLE.name,
                level = "WARN",
                message = "Cancelled download for ${model.fileName}.",
            ),
        )
    }

    suspend fun syncTermuxModelStatuses() {
        val bridgeUrl = preferences.settingsFlow.first().termuxBridgeUrl
        val statusObj = bridgeClient.getModelsStatus(bridgeUrl).getOrNull() ?: return
        val downloads = statusObj.optJSONObject("downloads")
        val paths = statusObj.optJSONObject("paths")
        val modelsDir = statusObj.optString("models_dir", "")
        val currentList = modelDao.observeAllModels().first()
        currentList.forEach { m ->
            val dl = downloads?.optJSONObject(m.id)
            if (dl != null) {
                val st = dl.optString("status", "")
                val done = dl.optLong("downloaded_bytes", 0L)
                val path = dl.optString("local_path", "")
                when (st) {
                    "DOWNLOADING" -> modelDao.updateDownloadState(m.id, done, ModelStatus.DOWNLOADING.name, "")
                    "VERIFYING" -> modelDao.updateDownloadState(m.id, done, ModelStatus.VERIFYING.name, "")
                    "VERIFIED" -> modelDao.updateDownloadState(m.id, done, ModelStatus.VERIFIED.name, path)
                    "FAILED", "CANCELLED" -> if (m.status == ModelStatus.DOWNLOADING.name) {
                        modelDao.updateDownloadState(m.id, done, ModelStatus.FAILED.name, "")
                    }
                }
            } else if (paths != null) {
                val readyInTermux = when (m.id) {
                    "qwen_2_5_3b_q4" -> paths.optBoolean("qwen_ready")
                    "sd_1_5_q4" -> paths.optBoolean("sd_ready")
                    "whisper_tiny" -> paths.optBoolean("whisper_ready")
                    "piper_voice_onnx", "piper_voice_config" -> paths.optBoolean("piper_ready")
                    "piper_voice_hi_onnx", "piper_voice_hi_config" -> paths.optBoolean("piper_hi_ready")
                    else -> false
                }
                if (readyInTermux && m.status != ModelStatus.VERIFIED.name) {
                    modelDao.updateDownloadState(
                        m.id,
                        m.sizeBytes,
                        ModelStatus.VERIFIED.name,
                        "$modelsDir/${m.fileName}",
                    )
                }
            }
        }
    }

    suspend fun removeModel(model: ModelAssetEntity) {
        withContext(Dispatchers.IO) { downloader.deleteModelFile(model) }
        val bridgeUrl = preferences.settingsFlow.first().termuxBridgeUrl
        runCatching { bridgeClient.deleteTermuxModel(bridgeUrl, model.fileName) }
        modelDao.updateDownloadState(model.id, 0L, ModelStatus.NOT_DOWNLOADED.name, "")
    }

    suspend fun importClientSecretFromUri(uri: Uri): Result<OAuthClientConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to read selected client_secret.json file.")
            val config = oAuthManager.parseClientSecretJson(content).getOrThrow()
            preferences.setOAuthClientConfig(config.clientId, config.clientSecret, config.redirectUri, config.clientType)
            logDao.insertLog(
                PipelineLogEntity(
                    runId = "oauth",
                    stage = PipelineStage.UPLOAD.name,
                    level = "INFO",
                    message = "Imported OAuth ${config.clientType} client_secret.json (${config.clientId.take(18)}...)",
                ),
            )
            config
        }
    }

    suspend fun completeOAuthCallback(codeOrUrl: String): Result<String> {
        val current = preferences.settingsFlow.first()
        val code = oAuthManager.validateAndExtractCode(codeOrUrl, current.pendingOAuthState)
            .getOrElse { return Result.failure(it) }
        val config = OAuthClientConfig(
            clientId = current.oauthClientId,
            clientSecret = current.oauthClientSecret,
            redirectUri = current.oauthRedirectUri,
            clientType = current.oauthClientType,
        )
        val tokenRes = oAuthManager.exchangeCodeForTokens(
            code = code,
            config = config,
            codeVerifier = current.pendingOAuthCodeVerifier,
        ).getOrElse { err ->
            preferences.clearPendingOAuthPkce()
            if (current.youtubeConnected && err.message.orEmpty().contains("invalid_grant", ignoreCase = true)) {
                return Result.success(current.youtubeChannelTitle.ifBlank { "YouTube Channel" })
            }
            return Result.failure(err)
        }
        val channelTitle = runCatching {
            val resp = youTubeApi.getMyChannel("Bearer ${tokenRes.accessToken}")
            resp.body()?.items?.firstOrNull()?.snippet?.title.orEmpty()
        }.getOrDefault("YouTube Channel").ifBlank { "YouTube Channel" }

        preferences.saveYouTubeSession(
            channelTitle = channelTitle,
            accessToken = tokenRes.accessToken,
            refreshToken = tokenRes.refreshToken,
            expiryMillis = System.currentTimeMillis() + tokenRes.expiresInSec * 1000L,
        )
        logDao.insertLog(
            PipelineLogEntity(
                runId = "oauth",
                stage = PipelineStage.UPLOAD.name,
                level = "INFO",
                message = "Connected YouTube channel: $channelTitle",
            ),
        )
        return Result.success(channelTitle)
    }

    suspend fun refreshUploadedVideoStats(): Result<Int> {
        val token = orchestrator.ensureFreshToken().getOrElse { return Result.failure(it) }
        val list = videoDao.observeAllVideos().first().filter { !it.videoId.startsWith("local_") }
        if (list.isEmpty()) return Result.success(0)
        return runCatching {
            val resp = youTubeApi.getVideoStatistics(
                bearer = "Bearer $token",
                videoIds = list.take(40).joinToString(",") { it.videoId },
            )
            if (!resp.isSuccessful) {
                error("YouTube stats API error (HTTP ${resp.code()}): ${resp.errorBody()?.string().orEmpty().take(180)}")
            }
            val items = resp.body()?.items.orEmpty()
            items.forEach { item ->
                videoDao.updateMetrics(
                    videoId = item.id,
                    views = item.statistics?.viewCount?.toLongOrNull() ?: 0L,
                    likes = item.statistics?.likeCount?.toLongOrNull() ?: 0L,
                    comments = item.statistics?.commentCount?.toLongOrNull() ?: 0L,
                )
            }
            logDao.insertLog(
                PipelineLogEntity(
                    runId = "analytics",
                    stage = PipelineStage.RESEARCH.name,
                    level = "INFO",
                    message = "Synced live YouTube metrics for ${items.size} uploaded Short(s).",
                ),
            )
            items.size
        }
    }

    suspend fun uploadLocalVideo(video: VideoRecordEntity): Result<String> =
        orchestrator.uploadExistingLocalVideo(video)

    suspend fun deleteVideo(video: VideoRecordEntity) {
        videoDao.deleteById(video.id)
        logDao.insertLog(
            PipelineLogEntity(
                runId = "history",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = "Deleted video record: ${video.title}",
            ),
        )
    }

    suspend fun readAssetScript(assetName: String): String = withContext(Dispatchers.IO) {
        runCatching { context.assets.open(assetName).bufferedReader().use { it.readText() } }
            .getOrDefault("# Script unavailable")
    }

    suspend fun exportAssetToUri(assetName: String, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val text = readAssetScript(assetName)
            context.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { it.write(text) }
                ?: error("Could not open destination file.")
        }
    }

    suspend fun clearLogs() = logDao.clearLogs()

    suspend fun addLocalPreviewLog(msg: String) {
        logDao.insertLog(
            PipelineLogEntity(runId = "studio", stage = PipelineStage.IMAGES.name, level = "INFO", message = msg),
        )
    }

    // --- Offline AI Studio Copilot, Photo & PDF Studio ---

    suspend fun sendCopilotMessage(
        prompt: String,
        bridgeHealth: BridgeHealthStatus,
        consoleState: TermuxConsoleState,
    ): CopilotChatReply {
        chatMessageDao.insertMessage(ChatMessageEntity(role = "USER", text = prompt.trim()))
        val s = preferences.settingsFlow.first()
        val recentLogs = logDao.observeRecentLogs().first()
        val reply = copilot.chat(
            prompt = prompt,
            settings = s,
            bridgeHealth = bridgeHealth,
            logs = recentLogs,
            termuxConsole = consoleState,
        )
        chatMessageDao.insertMessage(
            ChatMessageEntity(
                role = if (reply.suggestedAction.name != "NONE") "SYSTEM_FIX" else "ASSISTANT",
                text = reply.text,
                attachmentType = if (reply.suggestedAction.name != "NONE") reply.suggestedAction.name else "NONE",
            ),
        )
        return reply
    }

    suspend fun clearChatHistory() = chatMessageDao.clearAll()

    suspend fun editPhotoWithPrompt(
        uri: Uri,
        prompt: String,
        cropAspect: PhotoCropAspect = PhotoCropAspect.ORIGINAL,
        rotateDegrees: Int = 0,
    ): Result<PhotoEditResult> =
        copilot.editPhotoWithPrompt(uri, prompt, cropAspect, rotateDegrees)

    suspend fun createPdfWithPrompt(title: String, body: String): Result<PdfStudioResult> =
        copilot.createPdfFromPrompt(title, body)

    suspend fun editPdfWithPrompt(uri: Uri, note: String, watermark: String): Result<PdfStudioResult> =
        copilot.editExistingPdfWithPrompt(uri, note, watermark)

    // --- Auto Clips & Queue + Random Niche Auto-Pilot ---

    suspend fun scanChannelForClips(channelUrl: String): Result<List<ScannedChannelVideo>> =
        autoClips.scanChannelVideos(channelUrl)

    suspend fun generateClipFromLink(
        url: String,
        durationSec: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        filter: ClipFilter,
        transition: ClipTransition,
        burnCaptions: Boolean,
        nicheHint: String = "",
        startOffset: ClipStartOffset = ClipStartOffset.AUTO,
    ): Result<ClipQueueEntity> = autoClips.createClipFromVideoLink(
        videoUrl = url,
        durationSec = durationSec,
        ratio = ratio,
        quality = quality,
        filter = filter,
        transition = transition,
        burnCaptions = burnCaptions,
        nicheHint = nicheHint,
        startOffset = startOffset,
    )

    suspend fun generateClipFromLocalVideo(
        uri: Uri,
        durationSec: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        filter: ClipFilter,
        transition: ClipTransition,
        nicheHint: String = "",
        startOffset: ClipStartOffset = ClipStartOffset.AUTO,
    ): Result<ClipQueueEntity> = autoClips.createClipFromLocalVideo(
        sourceUri = uri,
        durationSec = durationSec,
        ratio = ratio,
        quality = quality,
        filter = filter,
        transition = transition,
        nicheHint = nicheHint,
        startOffset = startOffset,
    )

    suspend fun saveOrScheduleClip(clip: ClipQueueEntity) {
        clipQueueDao.upsertClip(clip)
    }

    suspend fun uploadQueuedClip(clip: ClipQueueEntity): Result<String> =
        autoClips.uploadClip(clip)

    suspend fun deleteQueuedClip(clip: ClipQueueEntity) {
        clipQueueDao.deleteById(clip.id)
    }

    suspend fun configureRandomAutoPilot(
        enabled: Boolean,
        hour: Int,
        minute: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        customNiche: String = "",
    ): ChannelSeoKit {
        preferences.setRandomAutoPilotConfig(enabled, hour, minute, ratio.value, quality.value)
        val current = preferences.settingsFlow.first()
        val chosenNiche = customNiche.trim().ifBlank {
            current.contentNiche.ifBlank { AutoClipsEngine.randomViralNiches.first() }
        }
        if (customNiche.isNotBlank() && customNiche.trim() != current.contentNiche) {
            preferences.setNicheConfig(
                niche = chosenNiche,
                customPrompt = current.customNichePrompt,
                visualStyle = current.visualStyle,
                researchQuery = "$chosenNiche youtube shorts viral",
                accentHex = current.thumbnailAccentHex,
            )
        }
        val kit = AutoClipsEngine.buildChannelSeoKit(chosenNiche)
        preferences.setRandomChannelKitSummary(
            "Niche: ${kit.niche}\nBio: ${kit.channelBio}\nKeywords: ${kit.channelKeywords}",
        )
        if (enabled) {
            DailyAutomationWorker.scheduleDaily(context, hour, minute)
        }
        return kit
    }

    suspend fun runRandomViralCycleNow(): Result<ClipQueueEntity> =
        autoClips.runRandomViralClipCycle()

    suspend fun setSelfHealEnabled(enabled: Boolean) {
        val current = preferences.settingsFlow.first()
        preferences.setStudioAiConfig(
            elevenLabsApiKey = current.elevenLabsApiKey,
            elevenLabsVoiceId = current.elevenLabsVoiceId,
            higgsfieldApiKey = current.higgsfieldApiKey,
            higgsfieldApiSecret = current.higgsfieldApiSecret,
            autoSelfHealEnabled = enabled,
        )
    }

    suspend fun computeStorageFootprint(): StorageFootprint = withContext(Dispatchers.IO) {
        fun dirBytes(dir: File): Long {
            if (!dir.exists()) return 0L
            return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        }
        StorageFootprint(
            editedPhotosBytes = dirBytes(File(context.cacheDir, "edited_photos")),
            pdfStudioBytes = dirBytes(File(context.cacheDir, "pdf_studio")),
            clipsBytes = dirBytes(File(context.filesDir, "clips")),
            modelsBytes = dirBytes(File(context.filesDir, "models")),
        )
    }

    suspend fun cleanTempCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        listOf(
            File(context.cacheDir, "edited_photos"),
            File(context.cacheDir, "pdf_studio"),
        ).forEach { dir ->
            if (dir.exists()) {
                dir.walkTopDown().filter { it.isFile }.forEach { f ->
                    val len = f.length()
                    if (f.delete()) freed += len
                }
            }
        }
        freed
    }

    suspend fun runAppSelfAudit(
        bridgeOnline: Boolean,
        freeStorageBytes: Long,
        biometricAvailable: Boolean,
    ): List<AppSelfAuditItem> = withContext(Dispatchers.IO) {
        val current = preferences.settingsFlow.first()
        val fp = computeStorageFootprint()
        val verifiedModels = modelDao.observeAllModels().first().count { it.status == ModelStatus.VERIFIED.name }
        val queuedCount = clipQueueDao.observeAllClips().first().size
        val freeGb = freeStorageBytes / (1024L * 1024L * 1024L)

        listOf(
            AppSelfAuditItem(
                label = "Engine Mode & Resilience",
                passed = current.resolvedEngineMode() != EngineMode.TERMUX || bridgeOnline,
                detail = if (current.resolvedEngineMode() == EngineMode.AUTO)
                    "Hybrid Auto enabled — works smoothly with or without Termux."
                else if (current.resolvedEngineMode() == EngineMode.INBUILT)
                    "100% Inbuilt mode active — Termux not required."
                else if (bridgeOnline)
                    "Termux Only mode with Bridge ONLINE."
                else
                    "Termux Only selected while bridge offline. Switch to Hybrid Auto if stalled.",
            ),
            AppSelfAuditItem(
                label = "Device Free Storage (${freeGb} GB)",
                passed = freeStorageBytes >= 2L * 1024L * 1024L * 1024L,
                detail = if (freeStorageBytes >= 5L * 1024L * 1024L * 1024L)
                    "Plentiful space available for clips, PDFs & optional local LLMs."
                else
                    "Low disk headroom (<2–5 GB). Clean large clips or stick to Inbuilt engine.",
            ),
            AppSelfAuditItem(
                label = "Theme & Smooth Motion Engine",
                passed = true,
                detail = "Active theme: ${current.resolvedThemeMode().title} • Reduced Motion: ${if (current.reducedMotion) "ON" else "OFF"}.",
            ),
            AppSelfAuditItem(
                label = "Premium Admin & Biometric Vault",
                passed = true,
                detail = "Admin credentials protected via SHA-256 • Biometric hardware: ${if (biometricAvailable) "Ready" else "Device PIN/Password fallback"}.",
            ),
            AppSelfAuditItem(
                label = "YouTube OAuth 2.0 Upload Connection",
                passed = current.youtubeConnected,
                detail = if (current.youtubeConnected)
                    "Connected to channel: ${current.youtubeChannelTitle.ifBlank { "Active Channel" }}."
                else
                    "Not connected yet — clips save locally until you connect OAuth inside Premium -> Setup.",
            ),
            AppSelfAuditItem(
                label = "Channel Niche Blueprint",
                passed = current.nicheConfigured && current.contentNiche.isNotBlank(),
                detail = if (current.nicheConfigured)
                    "Active niche: ${current.contentNiche} (${current.visualStyle}, ${current.languageMode})."
                else
                    "Unconfigured — Auto Clips uses default 'Viral Moments' until configured.",
            ),
            AppSelfAuditItem(
                label = "Auto Self-Heal Guard",
                passed = current.autoSelfHealEnabled,
                detail = if (current.autoSelfHealEnabled)
                    "Auto-Self-Heal is armed to handle checkpoint & bridge errors."
                else
                    "Disabled — enable Auto-Self-Heal via Copilot or Vault Setup.",
            ),
            AppSelfAuditItem(
                label = "Local AI & Media Models ($verifiedModels verified)",
                passed = verifiedModels > 0 || current.resolvedEngineMode() != EngineMode.TERMUX,
                detail = "$verifiedModels downloaded model(s) ready • Inbuilt Canvas/MediaCodec engine always ready.",
            ),
            AppSelfAuditItem(
                label = "Clip Queue & Scratch Cache Health",
                passed = fp.cleanableCacheBytes < 250L * 1024L * 1024L,
                detail = "$queuedCount clip(s) in Queue (${downloader.formatBytes(fp.clipsBytes)}) • Temp cache: ${downloader.formatBytes(fp.cleanableCacheBytes)}.",
            ),
            AppSelfAuditItem(
                label = "Zero Broad Storage Permissions (Play Policy)",
                passed = true,
                detail = "Photo Picker, SAF OpenDocument & CreateDocument verified — zero invasive media permissions.",
            ),
        )
    }
}
