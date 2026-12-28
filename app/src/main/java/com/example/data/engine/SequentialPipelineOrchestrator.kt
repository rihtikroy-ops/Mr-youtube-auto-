package com.example.data.engine

import android.app.ActivityManager
import android.content.Context
import com.example.data.local.PipelineLogDao
import com.example.data.local.PipelineLogEntity
import com.example.data.local.PipelineRunDao
import com.example.data.local.PipelineRunEntity
import com.example.data.local.PipelineStage
import com.example.data.local.RunStatus
import com.example.data.local.VideoDao
import com.example.data.local.VideoRecordEntity
import com.example.data.model.VideoScriptJson
import com.example.data.model.VideoScriptValidator
import com.example.data.network.LocalAiBridgeClient
import com.example.data.network.OAuthClientConfig
import com.example.data.network.YouTubeDataApi
import com.example.data.network.YouTubeOAuthManager
import com.example.data.preferences.AppPreferences
import kotlinx.coroutines.flow.first
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

sealed class OrchestratorResult {
    data class Success(val videoId: String, val title: String, val script: VideoScriptJson) : OrchestratorResult()
    data class NicheNotConfigured(val message: String) : OrchestratorResult()
    data class BridgeOffline(val message: String, val bridgeUrl: String) : OrchestratorResult()
    data class Failure(val stage: PipelineStage, val message: String) : OrchestratorResult()
}

class SequentialPipelineOrchestrator(
    private val context: Context,
    private val bridgeClient: LocalAiBridgeClient,
    private val youTubeApi: YouTubeDataApi,
    private val oAuthManager: YouTubeOAuthManager,
    private val preferences: AppPreferences,
    private val videoDao: VideoDao,
    private val logDao: PipelineLogDao,
    private val runDao: PipelineRunDao,
) {
    private fun currentRamUsedMb(): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return ((info.totalMem - info.availMem) / (1024L * 1024L)).toInt()
    }

    private suspend fun log(runId: String, stage: PipelineStage, level: String, msg: String) {
        logDao.insertLog(
            PipelineLogEntity(
                runId = runId,
                stage = stage.name,
                level = level,
                message = msg,
                ramUsedMb = currentRamUsedMb(),
            ),
        )
    }

    private suspend fun unloadAndGc(runId: String, bridgeUrl: String, previousStage: PipelineStage) {
        bridgeClient.unloadActiveModel(bridgeUrl)
        System.gc()
        log(runId, previousStage, "INFO", "Unloaded model & reclaimed RAM before next stage.")
    }

    suspend fun runFullPipeline(
        onStageChanged: (PipelineStage) -> Unit = {},
    ): OrchestratorResult {
        val runId = "run_${UUID.randomUUID().toString().take(8)}"
        val settings = preferences.settingsFlow.first()

        // Enforce explicit user niche selection before automation executes
        if (!settings.nicheConfigured || settings.contentNiche.isBlank()) {
            val msg = "Please choose your channel content niche and visual style before starting automation."
            log(runId, PipelineStage.IDLE, "WARN", msg)
            onStageChanged(PipelineStage.IDLE)
            return OrchestratorResult.NicheNotConfigured(msg)
        }

        val bridgeUrl = settings.termuxBridgeUrl
        val researchQuery = settings.effectiveResearchQuery()

        runDao.upsertRun(
            PipelineRunEntity(id = runId, currentStage = PipelineStage.RESEARCH.name, status = RunStatus.RUNNING.name),
        )
        log(
            runId,
            PipelineStage.RESEARCH,
            "INFO",
            "Starting sequential RAM-safe pipeline for niche=\"${settings.contentNiche}\" style=\"${settings.visualStyle}\"",
        )

        val health = bridgeClient.checkHealth(bridgeUrl)
        if (!health.online) {
            val msg = "Local Termux AI bridge is offline ($bridgeUrl). Run setup.sh and start orchestrator.py in Termux first."
            log(runId, PipelineStage.RESEARCH, "WARN", msg)
            runDao.upsertRun(
                PipelineRunEntity(
                    id = runId,
                    finishedAtMillis = System.currentTimeMillis(),
                    currentStage = PipelineStage.IDLE.name,
                    status = RunStatus.WAITING_FOR_BRIDGE.name,
                    errorMessage = msg,
                ),
            )
            onStageChanged(PipelineStage.IDLE)
            return OrchestratorResult.BridgeOffline(msg, bridgeUrl)
        }

        // Stage 1: Research & Analytics (dynamic user niche query)
        onStageChanged(PipelineStage.RESEARCH)
        val latestVideo = videoDao.getLatestVideo()
        log(runId, PipelineStage.RESEARCH, "INFO", "Fetching trending Shorts for \"$researchQuery\" via yt-dlp...")
        val trending = bridgeClient.runResearch(bridgeUrl, researchQuery).getOrElse {
            return failRun(runId, PipelineStage.RESEARCH, it.message ?: "Research failed", onStageChanged)
        }
        log(runId, PipelineStage.RESEARCH, "INFO", "Fetched ${trending.length()} trending Shorts. Latest views=${latestVideo?.views ?: 0}")

        // Stage 2: Qwen 2.5 3B Local Script & SEO
        onStageChanged(PipelineStage.SCRIPT)
        log(runId, PipelineStage.SCRIPT, "INFO", "Loading Qwen 2.5 3B GGUF (Q4_K_M) in isolated process...")
        val scriptPayload = JSONObject()
            .put("trending", trending)
            .put("content_niche", settings.contentNiche)
            .put("visual_style", settings.visualStyle)
            .put("custom_instructions", settings.customNichePrompt)
            .put("last_video_views", latestVideo?.views ?: 0L)
            .put("last_video_title", latestVideo?.title ?: "")
            .put("part_two_threshold", settings.partTwoViewThreshold)
            .put("language", settings.languageMode)
        val scriptRes = bridgeClient.postStage(bridgeUrl, "/script", scriptPayload).getOrElse {
            return failRun(runId, PipelineStage.SCRIPT, it.message ?: "Script generation failed", onStageChanged)
        }
        val rawScriptObj = scriptRes.optJSONObject("script")?.toString() ?: "{}"
        val script = VideoScriptValidator.parseAndValidate(rawScriptObj).getOrElse {
            return failRun(runId, PipelineStage.SCRIPT, "JSON validation failed: ${it.message}", onStageChanged)
        }
        log(runId, PipelineStage.SCRIPT, "INFO", "Validated strict JSON script: \"${script.title}\" (${script.scenePrompts.size} scenes, Part2=${script.isPartTwo})")
        unloadAndGc(runId, bridgeUrl, PipelineStage.SCRIPT)

        // Stage 3: Piper TTS Voiceover
        onStageChanged(PipelineStage.VOICE)
        log(runId, PipelineStage.VOICE, "INFO", "Loading Piper TTS ONNX model...")
        val voicePayload = JSONObject()
            .put("run_id", runId)
            .put("narration_script", script.narrationScript)
        val voiceRes = bridgeClient.postStage(bridgeUrl, "/voice", voicePayload).getOrElse {
            return failRun(runId, PipelineStage.VOICE, it.message ?: "Voiceover failed", onStageChanged)
        }
        val wavPath = voiceRes.optString("wav_path")
        log(runId, PipelineStage.VOICE, "INFO", "Voiceover saved: $wavPath")
        unloadAndGc(runId, bridgeUrl, PipelineStage.VOICE)

        // Stage 4: whisper.cpp Auto-Captions
        onStageChanged(PipelineStage.CAPTIONS)
        log(runId, PipelineStage.CAPTIONS, "INFO", "Loading whisper.cpp ggml-tiny...")
        val captionPayload = JSONObject().put("wav_path", wavPath)
        val captionRes = bridgeClient.postStage(bridgeUrl, "/captions", captionPayload).getOrElse {
            return failRun(runId, PipelineStage.CAPTIONS, it.message ?: "Caption generation failed", onStageChanged)
        }
        val srtPath = captionRes.optString("srt_path")
        log(runId, PipelineStage.CAPTIONS, "INFO", "SRT subtitles generated: $srtPath")
        unloadAndGc(runId, bridgeUrl, PipelineStage.CAPTIONS)

        // Stage 5: SD 1.5 Scene Images + Thumbnail
        onStageChanged(PipelineStage.IMAGES)
        log(runId, PipelineStage.IMAGES, "INFO", "Loading quantized SD 1.5 for ${script.scenePrompts.size} scenes + thumbnail...")
        val imgPayload = JSONObject()
            .put("run_id", runId)
            .put("scene_prompts", JSONArray(script.scenePrompts))
            .put("visual_style", settings.visualStyle)
            .put("content_niche", settings.contentNiche)
            .put("thumbnail_prompt", script.thumbnailPrompt)
            .put("thumbnail_overlay_text", script.thumbnailOverlayText)
            .put("accent_hex", settings.thumbnailAccentHex)
        val imgRes = bridgeClient.postStage(bridgeUrl, "/images", imgPayload).getOrElse {
            return failRun(runId, PipelineStage.IMAGES, it.message ?: "Image generation failed", onStageChanged)
        }
        val scenePaths = imgRes.optJSONArray("scene_paths") ?: JSONArray()
        val thumbnailPath = imgRes.optString("thumbnail_path")
        log(runId, PipelineStage.IMAGES, "INFO", "Generated ${scenePaths.length()} vertical 9:16 images + thumbnail.")
        unloadAndGc(runId, bridgeUrl, PipelineStage.IMAGES)

        // Stage 6: FFmpeg Ken Burns Render
        onStageChanged(PipelineStage.RENDER)
        log(runId, PipelineStage.RENDER, "INFO", "Rendering 1080x1920 30fps MP4 with Ken Burns, BGM & SRT captions...")
        val renderPayload = JSONObject()
            .put("scene_paths", scenePaths)
            .put("wav_path", wavPath)
            .put("srt_path", srtPath)
            .put("bgm_path", settings.customBgmPath)
        val renderRes = bridgeClient.postStage(bridgeUrl, "/render", renderPayload).getOrElse {
            return failRun(runId, PipelineStage.RENDER, it.message ?: "FFmpeg render failed", onStageChanged)
        }
        val videoPath = renderRes.optString("video_path")
        log(runId, PipelineStage.RENDER, "INFO", "Rendered final MP4: $videoPath (${renderRes.optDouble("duration_sec")}s)")

        // Stage 7: YouTube OAuth 2.0 Upload & Scheduling
        onStageChanged(PipelineStage.UPLOAD)
        if (!settings.youtubeConnected || settings.oauthAccessToken.isBlank()) {
            log(runId, PipelineStage.UPLOAD, "WARN", "Render complete! Connect YouTube OAuth 2.0 in Setup to auto-upload.")
            videoDao.upsertVideo(
                VideoRecordEntity(
                    videoId = "local_$runId",
                    title = script.title,
                    scriptSummary = script.narrationScript.take(140),
                    narrationScript = script.narrationScript,
                    description = "${script.description}\n\n${script.hashtags}",
                    tags = script.tags,
                    hashtags = script.hashtags,
                    thumbnailPrompt = script.thumbnailPrompt,
                    scenePromptsJson = JSONArray(script.scenePrompts).toString(),
                    isPartTwo = script.isPartTwo,
                    uploadStatus = "RENDERED_LOCAL",
                    localVideoPath = videoPath,
                    localThumbnailPath = thumbnailPath,
                ),
            )
            // Audit fix: also mark PipelineRunEntity completed for local renders
            runDao.upsertRun(
                PipelineRunEntity(
                    id = runId,
                    finishedAtMillis = System.currentTimeMillis(),
                    currentStage = PipelineStage.IDLE.name,
                    status = RunStatus.COMPLETED.name,
                    selectedTitle = script.title,
                    isPartTwo = script.isPartTwo,
                ),
            )
            onStageChanged(PipelineStage.IDLE)
            return OrchestratorResult.Success("local_$runId", script.title, script)
        }

        val token = ensureFreshToken(
            settings.oauthAccessToken,
            settings.oauthRefreshToken,
            settings.oauthTokenExpiryMillis,
            OAuthClientConfig(settings.oauthClientId, settings.oauthClientSecret, settings.oauthRedirectUri),
            settings.youtubeChannelTitle,
        ).getOrElse {
            return failRun(runId, PipelineStage.UPLOAD, it.message ?: "OAuth refresh failed", onStageChanged)
        }

        val uploadResult = uploadToYouTube(token, File(videoPath), File(thumbnailPath), script).getOrElse {
            return failRun(runId, PipelineStage.UPLOAD, it.message ?: "YouTube upload failed", onStageChanged)
        }

        videoDao.upsertVideo(
            VideoRecordEntity(
                videoId = uploadResult,
                title = script.title,
                scriptSummary = script.narrationScript.take(140),
                narrationScript = script.narrationScript,
                description = "${script.description}\n\n${script.hashtags}",
                tags = script.tags,
                hashtags = script.hashtags,
                thumbnailPrompt = script.thumbnailPrompt,
                scenePromptsJson = JSONArray(script.scenePrompts).toString(),
                isPartTwo = script.isPartTwo,
                scheduledAtMillis = settings.nextScheduledRunMillis,
                uploadStatus = "UPLOADED",
                localVideoPath = videoPath,
                localThumbnailPath = thumbnailPath,
            ),
        )
        runDao.upsertRun(
            PipelineRunEntity(
                id = runId,
                finishedAtMillis = System.currentTimeMillis(),
                currentStage = PipelineStage.IDLE.name,
                status = RunStatus.COMPLETED.name,
                selectedTitle = script.title,
                isPartTwo = script.isPartTwo,
            ),
        )
        log(runId, PipelineStage.UPLOAD, "INFO", "Successfully uploaded & scheduled videoId=$uploadResult")
        onStageChanged(PipelineStage.IDLE)
        return OrchestratorResult.Success(uploadResult, script.title, script)
    }

    private suspend fun ensureFreshToken(
        accessToken: String,
        refreshToken: String,
        expiryMillis: Long,
        config: OAuthClientConfig,
        channelTitle: String,
    ): Result<String> {
        if (System.currentTimeMillis() < expiryMillis - 60_000L && accessToken.isNotBlank()) {
            return Result.success(accessToken)
        }
        return oAuthManager.refreshAccessToken(refreshToken, config).map { res ->
            preferences.saveYouTubeSession(
                channelTitle = channelTitle,
                accessToken = res.accessToken,
                refreshToken = res.refreshToken,
                expiryMillis = System.currentTimeMillis() + res.expiresInSec * 1000L,
            )
            res.accessToken
        }
    }

    private suspend fun uploadToYouTube(
        accessToken: String,
        videoFile: File,
        thumbnailFile: File,
        script: VideoScriptJson,
    ): Result<String> = runCatching {
        require(videoFile.exists()) { "Video file missing: ${videoFile.absolutePath}" }
        val publishIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(System.currentTimeMillis() + 3_600_000L))

        val cleanTags = script.tags.split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .take(20)

        val metadata = JSONObject()
            .put(
                "snippet",
                JSONObject()
                    .put("title", script.title.trim().take(70))
                    .put("description", "${script.description.trim()}\n\n${script.hashtags.trim()}")
                    .put("tags", JSONArray(cleanTags))
                    .put("categoryId", "22"),
            )
            .put(
                "status",
                JSONObject()
                    .put("privacyStatus", "private")
                    .put("publishAt", publishIso)
                    .put("selfDeclaredMadeForKids", false),
            )

        val initResp = youTubeApi.initResumableUpload(
            bearer = "Bearer $accessToken",
            contentLength = videoFile.length(),
            metadataJson = metadata.toString().toRequestBody("application/json; charset=utf-8".toMediaType()),
        )
        val uploadUrl = initResp.headers()["Location"]
            ?: error("YouTube resumable upload Location header missing (HTTP ${initResp.code()}).")

        val putResp = youTubeApi.uploadVideoBytes(
            uploadUrl = uploadUrl,
            videoBody = videoFile.asRequestBody("video/mp4".toMediaType()),
        )
        if (!putResp.isSuccessful) error("Video upload failed (${putResp.code()})")
        val videoId = JSONObject(putResp.body()?.string().orEmpty()).optString("id")
        require(videoId.isNotBlank()) { "YouTube did not return a video_id." }

        if (thumbnailFile.exists()) {
            youTubeApi.setThumbnail(
                bearer = "Bearer $accessToken",
                videoId = videoId,
                imageBody = thumbnailFile.asRequestBody("image/jpeg".toMediaType()),
            )
        }
        videoId
    }

    private suspend fun failRun(
        runId: String,
        stage: PipelineStage,
        message: String,
        onStageChanged: (PipelineStage) -> Unit,
    ): OrchestratorResult.Failure {
        log(runId, stage, "ERROR", message)
        runDao.upsertRun(
            PipelineRunEntity(
                id = runId,
                finishedAtMillis = System.currentTimeMillis(),
                currentStage = stage.name,
                status = RunStatus.FAILED.name,
                errorMessage = message,
            ),
        )
        onStageChanged(PipelineStage.IDLE)
        return OrchestratorResult.Failure(stage, message)
    }
}
