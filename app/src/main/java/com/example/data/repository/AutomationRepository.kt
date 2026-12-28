package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.engine.DailyAutomationWorker
import com.example.data.engine.OrchestratorResult
import com.example.data.engine.SequentialPipelineOrchestrator
import com.example.data.engine.ThumbnailRenderer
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
    val preferences: AppPreferences,
    val downloader: ModelDownloader,
    private val bridgeClient: LocalAiBridgeClient,
    private val youTubeApi: YouTubeDataApi,
    val oAuthManager: YouTubeOAuthManager,
    val thumbnailRenderer: ThumbnailRenderer,
    private val orchestrator: SequentialPipelineOrchestrator,
) {
    val videos: Flow<List<VideoRecordEntity>> = videoDao.observeAllVideos()
    val models: Flow<List<ModelAssetEntity>> = modelDao.observeAllModels()
    val logs: Flow<List<PipelineLogEntity>> = logDao.observeRecentLogs()
    val runs: Flow<List<PipelineRunEntity>> = runDao.observeRecentRuns()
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
            DailyAutomationWorker.scheduleDaily(context, current.preferredUploadHour, current.preferredUploadMinute)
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
                    "Daily automation enabled for %02d:%02d (${current.contentNiche})".format(current.preferredUploadHour, current.preferredUploadMinute)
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
            val nextRun = DailyAutomationWorker.scheduleDaily(context, hour, minute)
            preferences.setAutomationEnabled(true, nextRun)
        }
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
}
