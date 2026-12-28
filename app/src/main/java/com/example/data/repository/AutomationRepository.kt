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

    suspend fun runPipelineNow(onStageChanged: (PipelineStage) -> Unit): OrchestratorResult {
        return orchestrator.runFullPipeline(onStageChanged)
    }

    suspend fun downloadModel(model: ModelAssetEntity): Result<File> {
        modelDao.updateDownloadState(model.id, model.downloadedBytes, ModelStatus.DOWNLOADING.name, "")
        logDao.insertLog(
            PipelineLogEntity(
                runId = "installer",
                stage = PipelineStage.IDLE.name,
                level = "INFO",
                message = "Downloading ${model.name} (${downloader.formatBytes(model.sizeBytes)})...",
            ),
        )
        val result = downloader.downloadModel(model) { done, _ ->
            modelDao.updateDownloadState(model.id, done, ModelStatus.DOWNLOADING.name, "")
        }
        result.fold(
            onSuccess = { file ->
                modelDao.updateDownloadState(model.id, file.length(), ModelStatus.VERIFIED.name, file.absolutePath)
                logDao.insertLog(
                    PipelineLogEntity(
                        runId = "installer",
                        stage = PipelineStage.IDLE.name,
                        level = "INFO",
                        message = "Verified ${model.fileName} (${downloader.formatBytes(file.length())}).",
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

    suspend fun removeModel(model: ModelAssetEntity) {
        withContext(Dispatchers.IO) { downloader.deleteModelFile(model) }
        modelDao.updateDownloadState(model.id, 0L, ModelStatus.NOT_DOWNLOADED.name, "")
    }

    suspend fun importClientSecretFromUri(uri: Uri): Result<OAuthClientConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to read selected client_secret.json file.")
            val config = oAuthManager.parseClientSecretJson(content).getOrThrow()
            preferences.setOAuthClientConfig(config.clientId, config.clientSecret, config.redirectUri)
            logDao.insertLog(
                PipelineLogEntity(
                    runId = "oauth",
                    stage = PipelineStage.UPLOAD.name,
                    level = "INFO",
                    message = "Imported OAuth client_secret.json (${config.clientId.take(18)}...)",
                ),
            )
            config
        }
    }

    suspend fun completeOAuthCallback(codeOrUrl: String): Result<String> {
        val trimmed = codeOrUrl.trim()
        val code = if (trimmed.contains("code=")) {
            Uri.parse(trimmed).getQueryParameter("code") ?: trimmed
        } else {
            trimmed
        }
        if (code.isBlank()) {
            return Result.failure(IllegalArgumentException("Authorization code is empty."))
        }
        val current = preferences.settingsFlow.first()
        val config = OAuthClientConfig(current.oauthClientId, current.oauthClientSecret, current.oauthRedirectUri)
        val tokenRes = oAuthManager.exchangeCodeForTokens(code, config).getOrElse { return Result.failure(it) }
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
        val current = preferences.settingsFlow.first()
        if (!current.youtubeConnected || current.oauthAccessToken.isBlank()) {
            return Result.failure(IllegalStateException("Connect YouTube OAuth first."))
        }
        val list = videoDao.observeAllVideos().first().filter { !it.videoId.startsWith("local_") }
        if (list.isEmpty()) return Result.success(0)
        return runCatching {
            val resp = youTubeApi.getVideoStatistics(
                bearer = "Bearer ${current.oauthAccessToken}",
                videoIds = list.take(40).joinToString(",") { it.videoId },
            )
            val items = resp.body()?.items.orEmpty()
            items.forEach { item ->
                videoDao.updateMetrics(
                    videoId = item.id,
                    views = item.statistics?.viewCount?.toLongOrNull() ?: 0L,
                    likes = item.statistics?.likeCount?.toLongOrNull() ?: 0L,
                    comments = item.statistics?.commentCount?.toLongOrNull() ?: 0L,
                )
            }
            items.size
        }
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
