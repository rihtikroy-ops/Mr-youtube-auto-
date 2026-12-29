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
import com.example.data.network.StudioCloudMediaClient
import com.example.data.network.YouTubeDataApi
import com.example.data.network.YouTubeOAuthManager
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AutomationSettings
import com.example.data.preferences.EngineMode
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
import java.util.concurrent.atomic.AtomicBoolean

sealed class OrchestratorResult {
    data class Success(val videoId: String, val title: String, val script: VideoScriptJson) : OrchestratorResult()
    data class NicheNotConfigured(val message: String) : OrchestratorResult()
    data class BridgeOffline(val message: String, val bridgeUrl: String) : OrchestratorResult()
    data class Cancelled(val message: String) : OrchestratorResult()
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
    private val studioClient: StudioCloudMediaClient? = null,
) {
    private val cancelRequested = AtomicBoolean(false)
    private val nativeEngine = NativeShortsEngine(context)
    private val thumbnailRenderer = ThumbnailRenderer(context)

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

    private suspend fun unloadAndLog(runId: String, bridgeUrl: String, previousStage: PipelineStage) {
        bridgeClient.unloadActiveModel(bridgeUrl)
        log(runId, previousStage, "INFO", "Unloaded model from Termux subprocess & reclaimed RAM.")
    }

    suspend fun requestCancel() {
        cancelRequested.set(true)
        val bridgeUrl = preferences.settingsFlow.first().termuxBridgeUrl
        runCatching { bridgeClient.cancelPipeline(bridgeUrl) }
    }

    suspend fun ensureFreshToken(): Result<String> {
        val s = preferences.settingsFlow.first()
        if (!s.youtubeConnected) {
            return Result.failure(IllegalStateException("Connect YouTube OAuth 2.0 in Setup first."))
        }
        if (System.currentTimeMillis() < s.oauthTokenExpiryMillis - 60_000L && s.oauthAccessToken.isNotBlank()) {
            return Result.success(s.oauthAccessToken)
        }
        val config = OAuthClientConfig(s.oauthClientId, s.oauthClientSecret, s.oauthRedirectUri, s.oauthClientType)
        return oAuthManager.refreshAccessToken(s.oauthRefreshToken, config).map { res ->
            preferences.saveYouTubeSession(
                channelTitle = s.youtubeChannelTitle,
                accessToken = res.accessToken,
                refreshToken = res.refreshToken,
                expiryMillis = System.currentTimeMillis() + res.expiresInSec * 1000L,
            )
            res.accessToken
        }
    }

    suspend fun runFullPipeline(
        resumeFromCheckpoint: Boolean = false,
        onStageChanged: (PipelineStage) -> Unit = {},
    ): OrchestratorResult {
        cancelRequested.set(false)
        val settings = preferences.settingsFlow.first()

        if (!settings.nicheConfigured || settings.contentNiche.isBlank()) {
            val msg = "Please choose your channel content niche and visual style before starting automation."
            log("niche_gate", PipelineStage.IDLE, "WARN", msg)
            onStageChanged(PipelineStage.IDLE)
            return OrchestratorResult.NicheNotConfigured(msg)
        }

        val engineMode = settings.resolvedEngineMode()
        if (engineMode == EngineMode.INBUILT) {
            return runInbuiltNativePipeline(settings, onStageChanged)
        }

        val bridgeUrl = settings.termuxBridgeUrl
        val health = bridgeClient.checkHealth(bridgeUrl)
        if (!health.online) {
            if (engineMode == EngineMode.AUTO || settings.autoSelfHealEnabled) {
                log(
                    "hybrid_${UUID.randomUUID().toString().take(6)}",
                    PipelineStage.RESEARCH,
                    "INFO",
                    "Termux bridge offline — ${if (settings.autoSelfHealEnabled) "Auto-Self-Heal" else "Hybrid Auto"} running 100% Inbuilt + Studio AI pipeline.",
                )
                return runInbuiltNativePipeline(settings, onStageChanged)
            }
            val runId = "run_${UUID.randomUUID().toString().take(8)}"
            val msg = "Local Termux AI bridge is offline ($bridgeUrl). Switch Engine Mode to Hybrid Auto or enable Auto-Self-Heal."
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
            PipelineNotifier.showResult(context, "Termux Bridge Offline", msg, isError = true)
            onStageChanged(PipelineStage.IDLE)
            return OrchestratorResult.BridgeOffline(msg, bridgeUrl)
        }

        val checkpoint = if (resumeFromCheckpoint && settings.lastCheckpointJson.isNotBlank()) {
            runCatching { JSONObject(settings.lastCheckpointJson) }.getOrNull()
        } else null

        val runId = checkpoint?.optString("run_id")?.takeIf { it.isNotBlank() }
            ?: "run_${UUID.randomUUID().toString().take(8)}"
        val researchQuery = settings.effectiveResearchQuery()

        val ckpt = checkpoint ?: JSONObject().put("run_id", runId)

        runDao.upsertRun(
            PipelineRunEntity(id = runId, currentStage = PipelineStage.RESEARCH.name, status = RunStatus.RUNNING.name),
        )
        log(
            runId,
            PipelineStage.RESEARCH,
            "INFO",
            if (checkpoint != null) "Resuming Termux pipeline $runId from checkpoint (${settings.lastCheckpointStage})..."
            else "Starting Termux AI pipeline for niche=\"${settings.contentNiche}\" style=\"${settings.visualStyle}\"",
        )

        // Stage 1: Research & Analytics
        val trending: JSONArray
        if (ckpt.has("trending")) {
            trending = ckpt.optJSONArray("trending") ?: JSONArray()
            log(runId, PipelineStage.RESEARCH, "INFO", "Skipped Stage 1 (loaded ${trending.length()} items from checkpoint).")
        } else {
            if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
            notifyStage(onStageChanged, PipelineStage.RESEARCH, "Fetching trending Shorts...")
            val latestVideo = videoDao.getLatestVideo()
            trending = bridgeClient.runResearch(bridgeUrl, researchQuery).getOrElse {
                return failRun(runId, PipelineStage.RESEARCH, it.message ?: "Research failed", onStageChanged)
            }
            ckpt.put("trending", trending)
            preferences.saveCheckpoint(PipelineStage.RESEARCH.name, ckpt.toString())
            log(runId, PipelineStage.RESEARCH, "INFO", "Fetched ${trending.length()} trending Shorts. Latest views=${latestVideo?.views ?: 0}")
        }

        // Stage 2: Qwen 2.5 3B Local Script & SEO
        val script: VideoScriptJson
        if (ckpt.has("script_json")) {
            val parsed = VideoScriptValidator.parseAndValidate(ckpt.optString("script_json"))
            script = parsed.getOrElse {
                return failRun(runId, PipelineStage.SCRIPT, "Checkpoint script invalid: ${it.message}", onStageChanged)
            }
            log(runId, PipelineStage.SCRIPT, "INFO", "Skipped Stage 2 (loaded script \"${script.title}\" from checkpoint).")
        } else {
            if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
            val latestVideo = videoDao.getLatestVideo()
            notifyStage(onStageChanged, PipelineStage.SCRIPT, "Writing script with Qwen 2.5 3B...")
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
                return handleStageError(runId, PipelineStage.SCRIPT, it.message ?: "Script failed", onStageChanged)
            }
            val rawScriptObj = scriptRes.optJSONObject("script")?.toString() ?: "{}"
            script = VideoScriptValidator.parseAndValidate(rawScriptObj).getOrElse {
                return failRun(runId, PipelineStage.SCRIPT, "JSON validation failed: ${it.message}", onStageChanged)
            }
            ckpt.put("script_json", rawScriptObj)
            preferences.saveCheckpoint(PipelineStage.SCRIPT.name, ckpt.toString())
            log(runId, PipelineStage.SCRIPT, "INFO", "Validated strict JSON script: \"${script.title}\" (${script.scenePrompts.size} scenes, Part2=${script.isPartTwo})")
            unloadAndLog(runId, bridgeUrl, PipelineStage.SCRIPT)
        }

        // Stage 3: ElevenLabs (if configured) -> Termux Piper -> Android Neural TTS sync
        val wavPath: String
        if (ckpt.has("wav_path") && ckpt.optString("wav_path").isNotBlank()) {
            wavPath = ckpt.optString("wav_path")
            log(runId, PipelineStage.VOICE, "INFO", "Skipped Stage 3 (loaded voiceover from checkpoint).")
        } else {
            if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
            notifyStage(onStageChanged, PipelineStage.VOICE, "Synthesizing voiceover (${settings.languageMode})...")
            val nativeDir = File(context.filesDir, "termux_runs/$runId").apply { mkdirs() }
            var resolvedWavPath: String? = null

            // Optional Studio Voice: ElevenLabs Cloud API
            if (studioClient != null && settings.elevenLabsApiKey.isNotBlank()) {
                val elFile = File(nativeDir, "elevenlabs_voice.wav")
                val elRes = studioClient.synthesizeElevenLabsWav(
                    apiKey = settings.elevenLabsApiKey,
                    voiceId = settings.elevenLabsVoiceId,
                    text = script.narrationScript,
                    outWavFile = elFile,
                )
                if (elRes.isSuccess) {
                    val up = bridgeClient.uploadVoiceWav(bridgeUrl, runId, elFile.readBytes())
                    if (up.isSuccess) {
                        resolvedWavPath = up.getOrThrow().optString("wav_path")
                        log(runId, PipelineStage.VOICE, "INFO", "ElevenLabs voiceover synced to Termux: $resolvedWavPath")
                    }
                } else {
                    log(runId, PipelineStage.VOICE, "WARN", "ElevenLabs skipped (${elRes.exceptionOrNull()?.message}) — auto-falling back to local TTS.")
                }
            }

            if (resolvedWavPath.isNullOrBlank()) {
                val voicePayload = JSONObject()
                    .put("run_id", runId)
                    .put("narration_script", script.narrationScript)
                    .put("language", settings.languageMode)
                val bridgeVoiceRes = bridgeClient.postStage(bridgeUrl, "/voice", voicePayload)
                if (bridgeVoiceRes.isSuccess) {
                    val voiceJson = bridgeVoiceRes.getOrThrow()
                    resolvedWavPath = voiceJson.optString("wav_path")
                    val warn = voiceJson.optString("warning")
                    if (warn.isNotBlank()) log(runId, PipelineStage.VOICE, "WARN", warn)
                    log(runId, PipelineStage.VOICE, "INFO", "Piper voiceover saved (${voiceJson.optString("voice")}): $resolvedWavPath")
                } else {
                    val errMsg = bridgeVoiceRes.exceptionOrNull()?.message.orEmpty()
                    if (errMsg.contains("piper", ignoreCase = true) || errMsg.contains("model missing", ignoreCase = true) || settings.autoSelfHealEnabled) {
                        log(runId, PipelineStage.VOICE, "INFO", "Piper unavailable ($errMsg) — auto-healing via Android Neural TTS sync...")
                        val ttsResult = nativeEngine.synthesizeVoiceover(nativeDir, script.narrationScript, settings.languageMode)
                        if (!ttsResult.warning.isNullOrBlank()) {
                            log(runId, PipelineStage.VOICE, "WARN", ttsResult.warning)
                        }
                        val uploadRes = bridgeClient.uploadVoiceWav(bridgeUrl, runId, ttsResult.wavFile.readBytes()).getOrElse { upErr ->
                            return handleStageError(runId, PipelineStage.VOICE, upErr.message ?: "Failed syncing voiceover to Termux", onStageChanged, settings)
                        }
                        resolvedWavPath = uploadRes.optString("wav_path")
                        log(runId, PipelineStage.VOICE, "INFO", "Android Neural TTS voiceover synced to Termux: $resolvedWavPath")
                    } else {
                        return handleStageError(runId, PipelineStage.VOICE, errMsg.ifBlank { "Voiceover failed" }, onStageChanged, settings)
                    }
                }
            }
            wavPath = resolvedWavPath
            ckpt.put("wav_path", wavPath)
            preferences.saveCheckpoint(PipelineStage.VOICE.name, ckpt.toString())
            unloadAndLog(runId, bridgeUrl, PipelineStage.VOICE)
        }

        // Stage 4: whisper.cpp Auto-Captions
        val srtPath: String
        if (ckpt.has("srt_path") && ckpt.optString("srt_path").isNotBlank()) {
            srtPath = ckpt.optString("srt_path")
            log(runId, PipelineStage.CAPTIONS, "INFO", "Skipped Stage 4 (loaded SRT captions from checkpoint).")
        } else {
            if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
            notifyStage(onStageChanged, PipelineStage.CAPTIONS, "Generating SRT captions with whisper.cpp...")
            val captionPayload = JSONObject()
                .put("wav_path", wavPath)
                .put("narration_script", script.narrationScript)
            val captionRes = bridgeClient.postStage(bridgeUrl, "/captions", captionPayload).getOrElse {
                return handleStageError(runId, PipelineStage.CAPTIONS, it.message ?: "Caption generation failed", onStageChanged, settings)
            }
            srtPath = captionRes.optString("srt_path")
            ckpt.put("srt_path", srtPath)
            preferences.saveCheckpoint(PipelineStage.CAPTIONS.name, ckpt.toString())
            log(runId, PipelineStage.CAPTIONS, "INFO", "SRT subtitles generated: $srtPath")
            unloadAndLog(runId, bridgeUrl, PipelineStage.CAPTIONS)
        }

        val appRunDir = File(context.filesDir, "termux_runs/$runId").apply { mkdirs() }

        // Stage 5: SD 1.5 Scene Images + Thumbnail
        val scenePaths: JSONArray
        var thumbnailPath: String
        if (ckpt.has("scene_paths") && ckpt.has("thumbnail_path")) {
            scenePaths = ckpt.optJSONArray("scene_paths") ?: JSONArray()
            val ckptThumb = ckpt.optString("thumbnail_path")
            thumbnailPath = if (!File(ckptThumb).exists() && ckptThumb.startsWith("/data/data/com.termux")) {
                bridgeClient.downloadOutputFile(bridgeUrl, ckptThumb, File(appRunDir, "thumbnail_final.jpg"))
                    .getOrNull()?.absolutePath ?: ckptThumb
            } else {
                ckptThumb
            }
            log(runId, PipelineStage.IMAGES, "INFO", "Skipped Stage 5 (loaded ${scenePaths.length()} scene images from checkpoint).")
        } else {
            if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
            notifyStage(onStageChanged, PipelineStage.IMAGES, "Rendering ${script.scenePrompts.size} scenes + thumbnail (SD 1.5)...")
            val imgPayload = JSONObject()
                .put("run_id", runId)
                .put("scene_prompts", JSONArray(script.scenePrompts))
                .put("visual_style", settings.visualStyle)
                .put("content_niche", settings.contentNiche)
                .put("thumbnail_prompt", script.thumbnailPrompt)
                .put("thumbnail_overlay_text", script.thumbnailOverlayText)
                .put("accent_hex", settings.thumbnailAccentHex)
            val imgRes = bridgeClient.postStage(bridgeUrl, "/images", imgPayload).getOrElse {
                return handleStageError(runId, PipelineStage.IMAGES, it.message ?: "Image generation failed", onStageChanged, settings)
            }
            scenePaths = imgRes.optJSONArray("scene_paths") ?: JSONArray()
            val remoteThumb = imgRes.optString("thumbnail_path")
            val syncedThumb = bridgeClient.downloadOutputFile(
                bridgeUrl,
                remoteThumb,
                File(appRunDir, "thumbnail_final.jpg"),
            ).getOrNull()
            thumbnailPath = syncedThumb?.absolutePath ?: remoteThumb
            ckpt.put("scene_paths", scenePaths)
            ckpt.put("thumbnail_path", thumbnailPath)
            preferences.saveCheckpoint(PipelineStage.IMAGES.name, ckpt.toString())
            log(runId, PipelineStage.IMAGES, "INFO", "Generated ${scenePaths.length()} vertical 9:16 images + thumbnail.")
            unloadAndLog(runId, bridgeUrl, PipelineStage.IMAGES)
        }

        // Stage 6: FFmpeg Ken Burns + Crossfade + Grain + Loudnorm Render
        var videoPath: String
        if (ckpt.has("video_path") && ckpt.optString("video_path").isNotBlank()) {
            val ckptVideo = ckpt.optString("video_path")
            videoPath = if (!File(ckptVideo).exists() && ckptVideo.startsWith("/data/data/com.termux")) {
                bridgeClient.downloadOutputFile(bridgeUrl, ckptVideo, File(appRunDir, "short_final.mp4"))
                    .getOrElse { ckptVideo.let { _ -> return failRun(runId, PipelineStage.RENDER, "Unable to sync checkpoint MP4: ${it.message}", onStageChanged) } }.absolutePath
            } else {
                ckptVideo
            }
            log(runId, PipelineStage.RENDER, "INFO", "Skipped Stage 6 (loaded rendered MP4 from checkpoint).")
        } else {
            if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
            notifyStage(onStageChanged, PipelineStage.RENDER, "Encoding 1080×1920 MP4 via FFmpeg...")
            val renderPayload = JSONObject()
                .put("scene_paths", scenePaths)
                .put("wav_path", wavPath)
                .put("srt_path", srtPath)
                .put("bgm_path", settings.customBgmPath)
            val renderRes = bridgeClient.postStage(bridgeUrl, "/render", renderPayload).getOrElse {
                return handleStageError(runId, PipelineStage.RENDER, it.message ?: "FFmpeg render failed", onStageChanged, settings)
            }
            val remoteVideo = renderRes.optString("video_path")
            val syncedMp4 = bridgeClient.downloadOutputFile(
                bridgeUrl,
                remoteVideo,
                File(appRunDir, "short_final.mp4"),
            ).getOrElse { syncErr ->
                return failRun(runId, PipelineStage.RENDER, "Rendered in Termux, but file copy to app failed: ${syncErr.message}", onStageChanged)
            }
            videoPath = syncedMp4.absolutePath
            ckpt.put("video_path", videoPath)
            preferences.saveCheckpoint(PipelineStage.RENDER.name, ckpt.toString())
            log(runId, PipelineStage.RENDER, "INFO", "Rendered & synced 1080×1920 MP4: $videoPath (${renderRes.optDouble("duration_sec")}s)")
        }

        // Stage 7: YouTube OAuth 2.0 Upload & Scheduling
        if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
        notifyStage(onStageChanged, PipelineStage.UPLOAD, "Uploading & scheduling on YouTube...")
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
                    engineSource = "TERMUX",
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
            preferences.clearCheckpoint()
            PipelineNotifier.showResult(context, "Short Rendered Locally", "Connect YouTube in Setup to upload: ${script.title}")
            onStageChanged(PipelineStage.IDLE)
            return OrchestratorResult.Success("local_$runId", script.title, script)
        }

        val token = ensureFreshToken().getOrElse {
            return failRun(runId, PipelineStage.UPLOAD, it.message ?: "OAuth refresh failed", onStageChanged)
        }

        val publishMillis = computeNextPublishMillis(settings.preferredUploadHour, settings.preferredUploadMinute)
        val categoryId = resolveCategoryId(settings.contentNiche)
        val uploadResult = uploadToYouTube(
            runId = runId,
            accessToken = token,
            videoFile = File(videoPath),
            thumbnailFile = File(thumbnailPath),
            script = script,
            publishAtMillis = publishMillis,
            categoryId = categoryId,
        ).getOrElse {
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
                scheduledAtMillis = publishMillis,
                uploadStatus = "UPLOADED",
                localVideoPath = videoPath,
                localThumbnailPath = thumbnailPath,
                engineSource = "TERMUX",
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
        preferences.clearCheckpoint()
        log(runId, PipelineStage.UPLOAD, "INFO", "Uploaded & scheduled videoId=$uploadResult (category=$categoryId)")
        PipelineNotifier.showResult(context, "Short Uploaded!", "Scheduled \"${script.title}\" on YouTube.")
        onStageChanged(PipelineStage.IDLE)
        return OrchestratorResult.Success(uploadResult, script.title, script)
    }

    suspend fun uploadExistingLocalVideo(video: VideoRecordEntity): Result<String> {
        val settings = preferences.settingsFlow.first()
        val token = ensureFreshToken().getOrElse { return Result.failure(it) }
        val script = VideoScriptJson(
            niche = settings.contentNiche.ifBlank { "General" },
            title = video.title.take(70),
            description = video.description,
            tags = video.tags,
            hashtags = video.hashtags,
            narrationScript = video.narrationScript,
            scenePrompts = emptyList(),
            thumbnailPrompt = video.thumbnailPrompt,
            isPartTwo = video.isPartTwo,
        )
        val publishMillis = computeNextPublishMillis(settings.preferredUploadHour, settings.preferredUploadMinute)
        val categoryId = resolveCategoryId(settings.contentNiche)
        val uploadedId = uploadToYouTube(
            runId = "retry_${video.id}",
            accessToken = token,
            videoFile = File(video.localVideoPath),
            thumbnailFile = File(video.localThumbnailPath),
            script = script,
            publishAtMillis = publishMillis,
            categoryId = categoryId,
        ).getOrElse { return Result.failure(it) }

        videoDao.upsertVideo(
            video.copy(
                videoId = uploadedId,
                uploadStatus = "UPLOADED",
                scheduledAtMillis = publishMillis,
            ),
        )
        log("retry_${video.id}", PipelineStage.UPLOAD, "INFO", "Uploaded local render as videoId=$uploadedId")
        return Result.success(uploadedId)
    }

    private fun resolveCategoryId(niche: String): String {
        val lower = niche.lowercase()
        return when {
            "science" in lower || "space" in lower || "tech" in lower || "ai" in lower -> "28" // Science & Tech
            "gaming" in lower -> "20" // Gaming
            "fitness" in lower || "sport" in lower || "workout" in lower -> "17" // Sports
            "finance" in lower || "history" in lower || "education" in lower -> "27" // Education
            "horror" in lower || "story" in lower || "movie" in lower -> "24" // Entertainment
            else -> "22" // People & Blogs
        }
    }

    private fun computeNextPublishMillis(hour: Int, minute: Int): Long {
        val candidate = DailyAutomationWorker.computeNextRunMillis(hour, minute)
        // YouTube requires publishAt to be in the future; guarantee at least 15 minutes ahead
        return candidate.coerceAtLeast(System.currentTimeMillis() + 15 * 60_000L)
    }

    private suspend fun notifyStage(onStageChanged: (PipelineStage) -> Unit, stage: PipelineStage, detail: String) {
        onStageChanged(stage)
        PipelineNotifier.showProgress(context, stage.label, stage.order, detail)
    }

    private suspend fun uploadToYouTube(
        runId: String,
        accessToken: String,
        videoFile: File,
        thumbnailFile: File,
        script: VideoScriptJson,
        publishAtMillis: Long,
        categoryId: String,
    ): Result<String> = runCatching {
        require(videoFile.exists()) { "Video file missing: ${videoFile.absolutePath}" }
        val publishIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(publishAtMillis))

        val cleanTags = buildList {
            var charBudget = 0
            for (raw in script.tags.split(",")) {
                val clean = raw.trim().removePrefix("#").replace("<", "").replace(">", "")
                if (clean.isNotBlank() && charBudget + clean.length + 2 <= 420) {
                    add(clean)
                    charBudget += clean.length + 2
                }
            }
        }

        val descBase = if (script.description.contains(script.hashtags)) script.description.trim()
        else "${script.description.trim()}\n\n${script.hashtags.trim()}"
        val descText = descBase.replace("<", "").replace(">", "").take(4500)
        val safeTitle = script.title.replace("<", "").replace(">", "").trim().take(70)

        val metadata = JSONObject()
            .put(
                "snippet",
                JSONObject()
                    .put("title", safeTitle)
                    .put("description", descText)
                    .put("tags", JSONArray(cleanTags))
                    .put("categoryId", categoryId),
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
        if (!initResp.isSuccessful) {
            error("YouTube upload init failed (HTTP ${initResp.code()}): ${initResp.errorBody()?.string().orEmpty().take(200)}")
        }
        val uploadUrl = initResp.headers()["Location"]
            ?: error("YouTube resumable upload Location header missing (HTTP ${initResp.code()}).")

        val putResp = youTubeApi.uploadVideoBytes(
            uploadUrl = uploadUrl,
            videoBody = videoFile.asRequestBody("video/mp4".toMediaType()),
        )
        if (!putResp.isSuccessful) {
            error("Video upload failed (HTTP ${putResp.code()}): ${putResp.errorBody()?.string().orEmpty().take(200)}")
        }
        val videoId = JSONObject(putResp.body()?.string().orEmpty()).optString("id")
        require(videoId.isNotBlank()) { "YouTube did not return a video_id." }

        if (thumbnailFile.exists()) {
            val thumbResp = youTubeApi.setThumbnail(
                bearer = "Bearer $accessToken",
                videoId = videoId,
                imageBody = thumbnailFile.asRequestBody("image/jpeg".toMediaType()),
            )
            if (!thumbResp.isSuccessful) {
                log(
                    runId,
                    PipelineStage.UPLOAD,
                    "WARN",
                    "Video uploaded ($videoId), but custom thumbnail failed (HTTP ${thumbResp.code()}). Ensure your YouTube channel is phone-verified.",
                )
            }
        }
        videoId
    }

    private suspend fun handleStageError(
        runId: String,
        stage: PipelineStage,
        message: String,
        onStageChanged: (PipelineStage) -> Unit,
        settings: AutomationSettings? = null,
    ): OrchestratorResult {
        if (cancelRequested.get() || message.contains("Cancelled by user", ignoreCase = true)) {
            return cancelRun(runId, onStageChanged)
        }
        // Self-healing: if Termux fails in Research..Render (not Upload) and Auto-Self-Heal is ON, recover seamlessly into Native Inbuilt pipeline!
        if (settings != null && settings.autoSelfHealEnabled && stage != PipelineStage.UPLOAD) {
            log(
                runId,
                stage,
                "WARN",
                "Auto-Self-Heal recovered from ${stage.label} failure ($message) -> completing video via Inbuilt + Studio AI engine!",
            )
            return runInbuiltNativePipeline(settings, onStageChanged)
        }
        return failRun(runId, stage, message, onStageChanged)
    }

    private suspend fun cancelRun(runId: String, onStageChanged: (PipelineStage) -> Unit): OrchestratorResult.Cancelled {
        val msg = "Pipeline cancelled by user. Completed stages remain saved as a checkpoint."
        log(runId, PipelineStage.IDLE, "WARN", msg)
        runDao.upsertRun(
            PipelineRunEntity(
                id = runId,
                finishedAtMillis = System.currentTimeMillis(),
                currentStage = PipelineStage.IDLE.name,
                status = RunStatus.FAILED.name,
                errorMessage = "Cancelled by user (checkpoint saved)",
            ),
        )
        PipelineNotifier.cancelProgress(context)
        onStageChanged(PipelineStage.IDLE)
        return OrchestratorResult.Cancelled(msg)
    }

    private suspend fun runInbuiltNativePipeline(
        settings: AutomationSettings,
        onStageChanged: (PipelineStage) -> Unit,
    ): OrchestratorResult {
        val runId = "native_${UUID.randomUUID().toString().take(8)}"
        val runDir = nativeEngine.createRunDir(runId)
        val researchQuery = settings.effectiveResearchQuery()

        runDao.upsertRun(
            PipelineRunEntity(id = runId, currentStage = PipelineStage.RESEARCH.name, status = RunStatus.RUNNING.name),
        )
        log(
            runId,
            PipelineStage.RESEARCH,
            "INFO",
            "Starting 100% Inbuilt Native Android Pipeline (Zero Termux) for niche=\"${settings.contentNiche}\"",
        )

        // Stage 1: Trending Research via YouTube Data API v3 (uses connected OAuth token)
        if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
        notifyStage(onStageChanged, PipelineStage.RESEARCH, "Searching trending Shorts via YouTube API...")
        val trendingTitles = mutableListOf<String>()
        if (settings.youtubeConnected) {
            val tok = ensureFreshToken().getOrNull()
            if (tok != null) {
                runCatching {
                    val resp = youTubeApi.searchTrendingShorts(
                        bearer = "Bearer $tok",
                        query = researchQuery,
                        maxResults = 8,
                    )
                    if (resp.isSuccessful) {
                        resp.body()?.items.orEmpty().forEach { item ->
                            val t = item.snippet.title.trim()
                            if (t.isNotBlank()) trendingTitles += t
                        }
                    }
                }
            }
        }
        log(
            runId,
            PipelineStage.RESEARCH,
            "INFO",
            if (trendingTitles.isNotEmpty()) "Found ${trendingTitles.size} trending YouTube Shorts via Data API v3."
            else "Using niche topic seed \"$researchQuery\" (connect YouTube or enable search quota for live trends).",
        )

        // Stage 2: Inbuilt Niche-Aware Script & SEO
        if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
        notifyStage(onStageChanged, PipelineStage.SCRIPT, "Crafting SEO script & scenes (Inbuilt Engine)...")
        val latestVideo = videoDao.getLatestVideo()
        val script = NativeScriptAndCaptions.buildNativeScript(
            niche = settings.contentNiche,
            visualStyle = settings.visualStyle,
            customInstructions = settings.customNichePrompt,
            languageMode = settings.languageMode,
            trendingTitles = trendingTitles,
            lastVideoTitle = latestVideo?.title.orEmpty(),
            lastVideoViews = latestVideo?.views ?: 0L,
            partTwoThreshold = settings.partTwoViewThreshold,
        )
        val validation = VideoScriptValidator.parseAndValidate(VideoScriptValidator.toPrettyJson(script))
        if (validation.isFailure) {
            return failRun(runId, PipelineStage.SCRIPT, "Inbuilt script validation error: ${validation.exceptionOrNull()?.message}", onStageChanged)
        }
        log(runId, PipelineStage.SCRIPT, "INFO", "Ready script: \"${script.title}\" (${script.scenePrompts.size} scenes, Part2=${script.isPartTwo})")

        // Stage 3: ElevenLabs (if key configured) -> Android Built-In Neural TextToSpeech WAV Voiceover
        if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
        notifyStage(onStageChanged, PipelineStage.VOICE, "Synthesizing voiceover (${settings.languageMode})...")
        val voice = run {
            if (studioClient != null && settings.elevenLabsApiKey.isNotBlank()) {
                val elFile = File(runDir, "elevenlabs_voice.wav")
                val elRes = studioClient.synthesizeElevenLabsWav(
                    apiKey = settings.elevenLabsApiKey,
                    voiceId = settings.elevenLabsVoiceId,
                    text = script.narrationScript,
                    outWavFile = elFile,
                )
                if (elRes.isSuccess) {
                    val info = NativeScriptAndCaptions.readWavInfo(elFile)
                    val durMs = ((info?.durationSec ?: 15.0) * 1000.0).toLong().coerceAtLeast(3_000L)
                    log(runId, PipelineStage.VOICE, "INFO", "ElevenLabs studio voiceover ready (${durMs / 1000.0}s)")
                    return@run NativeShortsEngine.VoiceResult(wavFile = elFile, durationMs = durMs)
                } else {
                    log(runId, PipelineStage.VOICE, "WARN", "ElevenLabs fallback (${elRes.exceptionOrNull()?.message}) — using Android Neural TTS.")
                }
            }
            val ttsVoice = nativeEngine.synthesizeVoiceover(runDir, script.narrationScript, settings.languageMode)
            if (!ttsVoice.warning.isNullOrBlank()) {
                log(runId, PipelineStage.VOICE, "WARN", ttsVoice.warning)
            } else {
                log(runId, PipelineStage.VOICE, "INFO", "Android TTS voiceover saved (${ttsVoice.durationMs / 1000.0}s): ${ttsVoice.wavFile.name}")
            }
            ttsVoice
        }

        // Stage 4: Duration-Synced SRT Captions
        if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
        notifyStage(onStageChanged, PipelineStage.CAPTIONS, "Building synced Shorts subtitles (.srt)...")
        val cues = NativeScriptAndCaptions.buildSubtitleCues(script.narrationScript, voice.durationMs)
        val srtFile = File(runDir, "captions.srt")
        srtFile.writeText(NativeScriptAndCaptions.formatSrt(cues))
        log(runId, PipelineStage.CAPTIONS, "INFO", "Generated ${cues.size} synced caption cues -> ${srtFile.name}")

        // Stage 5: Higgsfield AI (if API keys configured) -> Procedural Vertical 9:16 Scenes + 1280x720 Thumbnail
        if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
        notifyStage(onStageChanged, PipelineStage.IMAGES, "Creating vertical scenes & viral thumbnail...")
        val hfScenes = if (studioClient != null && settings.higgsfieldApiKey.isNotBlank() && settings.higgsfieldApiSecret.isNotBlank()) {
            studioClient.generateHiggsfieldScenes(
                keyId = settings.higgsfieldApiKey,
                keySecret = settings.higgsfieldApiSecret,
                prompts = script.scenePrompts,
                visualStyle = settings.visualStyle,
                outDir = runDir,
            ).onFailure { err ->
                log(runId, PipelineStage.IMAGES, "WARN", "Higgsfield skipped (${err.message}) — auto-healing with Inbuilt HD scenes.")
            }.getOrNull()
        } else null

        val sceneFiles = if (!hfScenes.isNullOrEmpty()) {
            log(runId, PipelineStage.IMAGES, "INFO", "Generated ${hfScenes.size} Higgsfield studio scenes.")
            hfScenes
        } else {
            nativeEngine.renderSceneFrames(
                runDir = runDir,
                niche = settings.contentNiche,
                title = script.title,
                scenePrompts = script.scenePrompts,
                accentHex = settings.thumbnailAccentHex,
            )
        }
        val thumbFile = thumbnailRenderer.renderThumbnail(
            overlayText = script.thumbnailOverlayText.ifBlank { script.title.take(20) },
            sourceImagePath = sceneFiles.firstOrNull()?.absolutePath,
            accentHex = settings.thumbnailAccentHex,
        ).getOrElse {
            return failRun(runId, PipelineStage.IMAGES, it.message ?: "Thumbnail render failed", onStageChanged)
        }
        log(runId, PipelineStage.IMAGES, "INFO", "Rendered ${sceneFiles.size} vertical scenes + ${thumbFile.name}")

        // Stage 6: Hardware-Accelerated MediaCodec H.264/AAC MP4 Render
        if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
        notifyStage(onStageChanged, PipelineStage.RENDER, "Encoding 720×1280 MP4 via Android MediaCodec...")
        val mp4File = nativeEngine.renderShortsMp4(
            runDir = runDir,
            sceneFiles = sceneFiles,
            wavFile = voice.wavFile,
            cues = cues,
            title = script.title,
            accentHex = settings.thumbnailAccentHex,
            isCancelled = { cancelRequested.get() },
        ).getOrElse {
            return handleStageError(runId, PipelineStage.RENDER, it.message ?: "Native MP4 encoding failed", onStageChanged)
        }
        log(
            runId,
            PipelineStage.RENDER,
            "INFO",
            "Rendered playable MP4 (${mp4File.length() / 1024} KB): ${mp4File.name}",
        )

        // Stage 7: YouTube OAuth 2.0 Upload & Scheduling
        if (cancelRequested.get()) return cancelRun(runId, onStageChanged)
        notifyStage(onStageChanged, PipelineStage.UPLOAD, "Uploading & scheduling on YouTube...")
        if (!settings.youtubeConnected || settings.oauthAccessToken.isBlank()) {
            log(runId, PipelineStage.UPLOAD, "WARN", "Short rendered locally (Termux-free)! Connect YouTube OAuth to auto-upload.")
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
                    localVideoPath = mp4File.absolutePath,
                    localThumbnailPath = thumbFile.absolutePath,
                    engineSource = "INBUILT",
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
            PipelineNotifier.showResult(context, "Short Ready (Termux-Free!)", "Rendered \"${script.title}\" inside the app.")
            onStageChanged(PipelineStage.IDLE)
            return OrchestratorResult.Success("local_$runId", script.title, script)
        }

        val token = ensureFreshToken().getOrElse {
            return failRun(runId, PipelineStage.UPLOAD, it.message ?: "OAuth refresh failed", onStageChanged)
        }
        val publishMillis = computeNextPublishMillis(settings.preferredUploadHour, settings.preferredUploadMinute)
        val categoryId = resolveCategoryId(settings.contentNiche)
        val uploadResult = uploadToYouTube(
            runId = runId,
            accessToken = token,
            videoFile = mp4File,
            thumbnailFile = thumbFile,
            script = script,
            publishAtMillis = publishMillis,
            categoryId = categoryId,
        ).getOrElse {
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
                scheduledAtMillis = publishMillis,
                uploadStatus = "UPLOADED",
                localVideoPath = mp4File.absolutePath,
                localThumbnailPath = thumbFile.absolutePath,
                engineSource = "INBUILT",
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
        log(runId, PipelineStage.UPLOAD, "INFO", "Uploaded Termux-free Short! videoId=$uploadResult (category=$categoryId)")
        PipelineNotifier.showResult(context, "Short Uploaded!", "Scheduled \"${script.title}\" on YouTube.")
        onStageChanged(PipelineStage.IDLE)
        return OrchestratorResult.Success(uploadResult, script.title, script)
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
        PipelineNotifier.showResult(context, "Pipeline Failed (${stage.label})", message, isError = true)
        onStageChanged(PipelineStage.IDLE)
        return OrchestratorResult.Failure(stage, message)
    }
}
