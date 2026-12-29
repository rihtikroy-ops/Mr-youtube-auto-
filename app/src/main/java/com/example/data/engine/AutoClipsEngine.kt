package com.example.data.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import com.example.data.local.ClipQueueDao
import com.example.data.local.ClipQueueEntity
import com.example.data.local.PipelineLogDao
import com.example.data.local.PipelineLogEntity
import com.example.data.local.PipelineStage
import com.example.data.network.LocalAiBridgeClient
import com.example.data.network.YouTubeDataApi
import com.example.data.preferences.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.Locale
import java.util.UUID

enum class ClipRatio(val value: String, val label: String) {
    R_9_16("9:16", "9:16 Shorts"),
    R_1_1("1:1", "1:1 Square"),
    R_16_9("16:9", "16:9 Wide"),
    R_4_5("4:5", "4:5 Feed"),
}

enum class ClipQuality(val value: String) {
    Q_720("720p"),
    Q_1080("1080p"),
    Q_4K("4K"),
}

enum class ClipFilter(val value: String) {
    CLEAN("Clean"),
    CINEMATIC("Cinematic"),
    NEON("Neon Vibrant"),
    DARK_MOODY("Dark Moody"),
    VINTAGE("Vintage Film"),
    BW("B&W Contrast"),
}

enum class ClipTransition(val value: String) {
    FADE("Fade"),
    ZOOM_CUT("Zoom Cut"),
    GLITCH("Glitch"),
    NONE("None"),
}

enum class ClipStartOffset(val seconds: Int, val label: String) {
    AUTO(-1, "Auto Peak"),
    HOOK_0S(0, "0s Hook"),
    MID_15S(15, "15s Start"),
    CLIMAX_30S(30, "30s Start"),
}

data class ScannedChannelVideo(
    val videoId: String,
    val title: String,
    val viewCount: Long,
    val durationSec: Int,
    val uploader: String,
    val url: String,
)

data class ChannelSeoKit(
    val niche: String,
    val channelBio: String,
    val channelKeywords: String,
    val defaultUploadTags: String,
    val defaultHashtags: String,
)

class AutoClipsEngine(
    private val context: Context,
    private val bridgeClient: LocalAiBridgeClient,
    private val youTubeApi: YouTubeDataApi,
    private val preferences: AppPreferences,
    private val clipQueueDao: ClipQueueDao,
    private val logDao: PipelineLogDao,
    private val orchestrator: SequentialPipelineOrchestrator,
) {
    private val nativeEngine = NativeShortsEngine(context)
    private val thumbnailRenderer = ThumbnailRenderer(context)

    companion object {
        val randomViralNiches = listOf(
            "Space & Cosmic Mysteries",
            "AI & Future Tech",
            "Dark Psychology & Human Behavior",
            "Unbelievable History Secrets",
            "Luxury & Wealth Mindset",
            "Scary True Stories",
        )

        fun isChannelUrl(input: String): Boolean {
            val s = input.trim().lowercase(Locale.US)
            return s.startsWith("@") ||
                "/channel/" in s ||
                "/c/" in s ||
                "/user/" in s ||
                Regex("""youtube\.com/@[a-z0-9_.-]+""", RegexOption.IGNORE_CASE).containsMatchIn(s)
        }

        fun extractYouTubeVideoId(url: String): String? {
            val trimmed = url.trim()
            val patterns = listOf(
                Regex("""(?:v=|/shorts/|youtu\.be/|/embed/)([A-Za-z0-9_-]{11})"""),
            )
            for (p in patterns) {
                val id = p.find(trimmed)?.groupValues?.getOrNull(1)
                if (!id.isNullOrBlank()) return id
            }
            return null
        }

        fun extractHandle(input: String): String? {
            val m = Regex("""@([A-Za-z0-9_.-]+)""").find(input.trim())
            return m?.groupValues?.getOrNull(1)
        }

        fun buildChannelSeoKit(niche: String): ChannelSeoKit {
            val cleanNiche = niche.trim().ifBlank { "Viral Shorts & Facts" }
            val slug = cleanNiche.replace(Regex("[^A-Za-z0-9 ]"), "").trim()
            val tagSlug = slug.lowercase(Locale.US).replace(Regex("\\s+"), " ")
            val hashTag = "#" + slug.split(Regex("\\s+")).take(2).joinToString("") { w ->
                w.replaceFirstChar { it.uppercase() }
            }.ifBlank { "ViralShorts" }

            return ChannelSeoKit(
                niche = cleanNiche,
                channelBio = "Daily 60-second high-impact $cleanNiche stories, hidden breakdowns, and viral clips curated automatically. Subscribe for your daily dose at our fixed drop time!",
                channelKeywords = "$tagSlug, $tagSlug shorts, viral $tagSlug, amazing facts, trending shorts, youtube shorts, storytelling",
                defaultUploadTags = "$tagSlug,viral shorts,trending,did you know,storytime,shorts feed",
                defaultHashtags = "#Shorts $hashTag #Viral #Trending #YouTubeShorts",
            )
        }

        fun resolveStartOffsetUs(totalDurationUs: Long, clipDurationSec: Int, offset: ClipStartOffset): Long {
            if (totalDurationUs <= 0L) return 0L
            val minTailUs = 5_000_000L
            val safeMaxStart = (totalDurationUs - minTailUs).coerceAtLeast(0L)
            val requested = when (offset) {
                ClipStartOffset.AUTO -> {
                    val clipUs = clipDurationSec.coerceIn(10, 60) * 1_000_000L
                    if (totalDurationUs > clipUs + 10_000_000L) (totalDurationUs / 4L) else 0L
                }
                else -> offset.seconds.coerceAtLeast(0) * 1_000_000L
            }
            return requested.coerceIn(0L, safeMaxStart)
        }
    }

    suspend fun scanChannelVideos(channelUrl: String): Result<List<ScannedChannelVideo>> {
        val settings = preferences.settingsFlow.first()
        val bridgeOnline = bridgeClient.checkHealth(settings.termuxBridgeUrl).online

        if (bridgeOnline) {
            val arrRes = bridgeClient.scanChannelClips(settings.termuxBridgeUrl, channelUrl, 12)
            if (arrRes.isSuccess) {
                val arr = arrRes.getOrThrow()
                val items = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            ScannedChannelVideo(
                                videoId = obj.optString("id"),
                                title = obj.optString("title"),
                                viewCount = obj.optLong("view_count", 0L),
                                durationSec = obj.optInt("duration", 60),
                                uploader = obj.optString("uploader"),
                                url = obj.optString("url"),
                            ),
                        )
                    }
                }
                if (items.isNotEmpty()) return Result.success(items)
            }
        }

        // Fallback via YouTube Data API v3 when Termux is offline & user connected YouTube
        val token = orchestrator.ensureFreshToken().getOrNull()
        if (token != null) {
            return runCatching {
                val handle = extractHandle(channelUrl)
                val channelId = if (!handle.isNullOrBlank()) {
                    val ch = youTubeApi.getChannelByHandle("Bearer $token", forHandle = handle)
                    ch.body()?.items?.firstOrNull()?.id
                } else {
                    Regex("""/channel/(UC[A-Za-z0-9_-]+)""").find(channelUrl)?.groupValues?.getOrNull(1)
                }
                val resp = if (!channelId.isNullOrBlank()) {
                    youTubeApi.searchChannelVideos("Bearer $token", channelId = channelId, maxResults = 10)
                } else {
                    youTubeApi.searchTrendingShorts("Bearer $token", query = channelUrl.removePrefix("https://"), maxResults = 8)
                }
                if (!resp.isSuccessful) error("YouTube channel scan failed (HTTP ${resp.code()})")
                resp.body()?.items.orEmpty().mapNotNull { item ->
                    val vid = item.id.videoId ?: return@mapNotNull null
                    ScannedChannelVideo(
                        videoId = vid,
                        title = item.snippet.title,
                        viewCount = 0L,
                        durationSec = 60,
                        uploader = handle ?: "YouTube Channel",
                        url = "https://www.youtube.com/watch?v=$vid",
                    )
                }
            }
        }

        return Result.failure(
            IllegalStateException(
                "Connect YouTube OAuth (in Premium -> Setup) or start Termux bridge (yt-dlp) to scan live channel videos.",
            ),
        )
    }

    suspend fun createClipFromVideoLink(
        videoUrl: String,
        durationSec: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        filter: ClipFilter,
        transition: ClipTransition,
        burnCaptions: Boolean,
        nicheHint: String = "",
        isRandomAuto: Boolean = false,
        startOffset: ClipStartOffset = ClipStartOffset.AUTO,
    ): Result<ClipQueueEntity> = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val effectiveNiche = nicheHint.ifBlank { settings.contentNiche.ifBlank { "Viral Moments" } }
        val health = bridgeClient.checkHealth(settings.termuxBridgeUrl)

        // Path A: Real Termux yt-dlp + FFmpeg + Whisper + Qwen full video clipping
        if (health.online && health.ytdlpReady && health.ffmpegReady) {
            val res = bridgeClient.processAutoClip(
                baseUrl = settings.termuxBridgeUrl,
                videoUrl = videoUrl,
                durationSec = durationSec.coerceIn(10, 60),
                ratio = ratio.value,
                quality = quality.value,
                filterName = filter.value,
                transitionName = transition.value,
                burnCaptions = burnCaptions,
                niche = effectiveNiche,
            )
            if (res.isSuccess) {
                val obj = res.getOrThrow()
                val clipId = "clip_${UUID.randomUUID().toString().take(8)}"
                val destDir = File(context.filesDir, "clips/$clipId").apply { mkdirs() }
                val remoteVideo = obj.optString("video_path")
                val remoteThumb = obj.optString("thumbnail_path")
                val localVideo = bridgeClient.downloadOutputFile(
                    settings.termuxBridgeUrl,
                    remoteVideo,
                    File(destDir, "viral_clip.mp4"),
                ).getOrNull()?.absolutePath.orEmpty()
                val localThumb = if (remoteThumb.isNotBlank()) {
                    bridgeClient.downloadOutputFile(
                        settings.termuxBridgeUrl,
                        remoteThumb,
                        File(destDir, "thumbnail_final.jpg"),
                    ).getOrNull()?.absolutePath.orEmpty()
                } else ""

                val seo = obj.optJSONObject("seo")
                val entity = ClipQueueEntity(
                    sourceUrl = videoUrl,
                    sourceChannel = obj.optString("source_channel"),
                    title = seo?.optString("title").orEmpty().ifBlank { obj.optString("source_title", "Viral Clip").take(68) },
                    description = seo?.optString("description").orEmpty(),
                    tags = seo?.optString("tags").orEmpty().ifBlank { "shorts,viral,clip" },
                    hashtags = seo?.optString("hashtags").orEmpty().ifBlank { "#Shorts #Viral" },
                    thumbnailPrompt = "${filter.value} YouTube viral clip cover",
                    localVideoPath = localVideo,
                    localThumbnailPath = localThumb,
                    ratio = ratio.value,
                    quality = quality.value,
                    filterName = filter.value,
                    transitionName = transition.value,
                    durationSec = obj.optInt("duration_sec", durationSec),
                    status = "SAVED",
                    isRandomAuto = isRandomAuto,
                )
                val insertedId = clipQueueDao.upsertClip(entity)
                return@withContext Result.success(entity.copy(id = insertedId))
            }
        }

        // Path B: Termux Offline Inbuilt Viral Highlight Synthesizer (reads live YouTube metadata if available + builds real MP4 & SEO)
        runCatching {
            val videoId = extractYouTubeVideoId(videoUrl)
            var sourceTitle = "Viral $effectiveNiche Highlight"
            var sourceDesc = ""
            if (videoId != null) {
                val tok = orchestrator.ensureFreshToken().getOrNull()
                if (tok != null) {
                    val infoResp = runCatching { youTubeApi.getVideoStatistics("Bearer $tok", videoIds = videoId) }.getOrNull()
                    val snippet = infoResp?.body()?.items?.firstOrNull()?.snippet
                    if (snippet != null && snippet.title.isNotBlank()) {
                        sourceTitle = snippet.title
                        sourceDesc = snippet.description
                    }
                }
            }
            val clipId = "inbuilt_clip_${UUID.randomUUID().toString().take(8)}"
            val clipDir = File(context.filesDir, "clips/$clipId").apply { mkdirs() }
            val script = NativeScriptAndCaptions.buildNativeScript(
                niche = effectiveNiche,
                visualStyle = filter.value,
                customInstructions = "Viral 60s highlight clip inspired by: $sourceTitle. Ratio=${ratio.value}, Quality=${quality.value}. $sourceDesc".take(300),
                languageMode = settings.languageMode,
                trendingTitles = listOf(sourceTitle),
                lastVideoTitle = "",
                lastVideoViews = 0L,
                partTwoThreshold = settings.partTwoViewThreshold,
            )
            val voice = nativeEngine.synthesizeVoiceover(clipDir, script.narrationScript, settings.languageMode)
            val cues = if (burnCaptions) NativeScriptAndCaptions.buildSubtitleCues(script.narrationScript, voice.durationMs) else emptyList()
            val scenes = nativeEngine.renderSceneFrames(clipDir, effectiveNiche, script.title, script.scenePrompts, settings.thumbnailAccentHex)
            val thumb = thumbnailRenderer.renderThumbnail(
                overlayText = script.thumbnailOverlayText,
                sourceImagePath = scenes.firstOrNull()?.absolutePath,
                accentHex = settings.thumbnailAccentHex,
            ).getOrNull()
            val mp4 = nativeEngine.renderShortsMp4(
                runDir = clipDir,
                sceneFiles = scenes,
                wavFile = voice.wavFile,
                cues = cues,
                title = script.title,
                accentHex = settings.thumbnailAccentHex,
                isCancelled = { false },
            ).getOrThrow()

            val entity = ClipQueueEntity(
                sourceUrl = videoUrl,
                sourceChannel = if (videoId != null) "YouTube ($videoId)" else "Inbuilt Studio",
                title = script.title,
                description = "${script.description}\n\n${script.hashtags}",
                tags = script.tags,
                hashtags = script.hashtags,
                thumbnailPrompt = script.thumbnailPrompt,
                localVideoPath = mp4.absolutePath,
                localThumbnailPath = thumb?.absolutePath.orEmpty(),
                ratio = ratio.value,
                quality = quality.value,
                filterName = filter.value,
                transitionName = transition.value,
                durationSec = (voice.durationMs / 1000L).toInt().coerceIn(15, 60),
                status = "SAVED",
                isRandomAuto = isRandomAuto,
            )
            val insertedId = clipQueueDao.upsertClip(entity)
            entity.copy(id = insertedId)
        }
    }

    suspend fun createClipFromLocalVideo(
        sourceUri: Uri,
        durationSec: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        filter: ClipFilter,
        transition: ClipTransition,
        nicheHint: String,
        startOffset: ClipStartOffset = ClipStartOffset.AUTO,
    ): Result<ClipQueueEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val clipId = "localclip_${UUID.randomUUID().toString().take(8)}"
            val clipDir = File(context.filesDir, "clips/$clipId").apply { mkdirs() }
            val tempInput = File(clipDir, "picked_source.mp4")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempInput).use { out -> input.copyTo(out) }
            } ?: error("Could not read selected video.")

            val outMp4 = File(clipDir, "trimmed_clip.mp4")
            val trimmedSec = trimLocalMp4(tempInput, outMp4, maxDurationSec = durationSec.coerceIn(10, 60), startOffset = startOffset)
            tempInput.delete()

            val frameBmp = extractVideoCoverFrame(outMp4)
            val rawFrameFile = File(clipDir, "frame_cover.jpg")
            if (frameBmp != null) {
                FileOutputStream(rawFrameFile).use { frameBmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                frameBmp.recycle()
            }

            val cleanNiche = nicheHint.ifBlank { "Viral Clip" }
            val kit = buildChannelSeoKit(cleanNiche)
            val thumb = thumbnailRenderer.renderThumbnail(
                overlayText = "WATCH NOW",
                sourceImagePath = rawFrameFile.takeIf { it.exists() }?.absolutePath,
                accentHex = "#00F5FF",
            ).getOrNull()

            val entity = ClipQueueEntity(
                sourceUrl = "local://device-gallery",
                sourceChannel = "Local Video",
                title = "Best $trimmedSec Sec $cleanNiche Moment #Shorts".take(68),
                description = "Edited & clipped (${filter.value} • ${ratio.value} • ${quality.value}).\n\n${kit.defaultHashtags}",
                tags = kit.defaultUploadTags,
                hashtags = kit.defaultHashtags,
                thumbnailPrompt = "${filter.value} viral cover thumbnail",
                localVideoPath = outMp4.absolutePath,
                localThumbnailPath = thumb?.absolutePath.orEmpty(),
                ratio = ratio.value,
                quality = quality.value,
                filterName = filter.value,
                transitionName = transition.value,
                durationSec = trimmedSec,
                status = "SAVED",
            )
            val insertedId = clipQueueDao.upsertClip(entity)
            entity.copy(id = insertedId)
        }
    }

    private fun trimLocalMp4(
        src: File,
        dst: File,
        maxDurationSec: Int,
        startOffset: ClipStartOffset = ClipStartOffset.AUTO,
    ): Int {
        val extractor = MediaExtractor()
        extractor.setDataSource(src.absolutePath)
        val muxer = MediaMuxer(dst.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val trackIndexMap = mutableMapOf<Int, Int>()
        val clipMaxUs = maxDurationSec * 1_000_000L
        var totalTrackUs = 0L
        var writtenDurationUs = 0L

        var muxerStarted = false
        try {
            var maxInputBuf = 2 * 1024 * 1024
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        val trackDur = format.getLong(MediaFormat.KEY_DURATION)
                        if (trackDur > totalTrackUs) totalTrackUs = trackDur
                    }
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxInputBuf = maxOf(maxInputBuf, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                    extractor.selectTrack(i)
                    trackIndexMap[i] = muxer.addTrack(format)
                }
            }
            require(trackIndexMap.isNotEmpty()) { "Selected video contains no audio/video tracks." }
            muxer.start()
            muxerStarted = true

            val startUs = resolveStartOffsetUs(totalTrackUs, maxDurationSec, startOffset)
            val buffer = ByteBuffer.allocate(maxInputBuf)
            val info = MediaCodec.BufferInfo()
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            var basePtsUs = -1L
            while (true) {
                val trackIdx = extractor.sampleTrackIndex
                if (trackIdx < 0) break
                val rawPtsUs = extractor.sampleTime
                if (rawPtsUs < 0L) break
                if (basePtsUs < 0L) basePtsUs = rawPtsUs
                val relPtsUs = (rawPtsUs - basePtsUs).coerceAtLeast(0L)
                if (relPtsUs > clipMaxUs) break
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val outTrack = trackIndexMap[trackIdx]
                if (outTrack != null) {
                    info.set(0, size, relPtsUs, extractor.sampleFlags)
                    muxer.writeSampleData(outTrack, buffer, info)
                    if (relPtsUs > writtenDurationUs) writtenDurationUs = relPtsUs
                }
                extractor.advance()
            }
        } finally {
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
            runCatching { extractor.release() }
        }
        return (writtenDurationUs / 1_000_000L).toInt().coerceIn(1, maxDurationSec)
    }

    private fun extractVideoCoverFrame(mp4: File): Bitmap? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(mp4.absolutePath)
            retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
        } finally {
            retriever.release()
        }
    }.getOrNull()

    suspend fun uploadClip(clip: ClipQueueEntity): Result<String> {
        val file = File(clip.localVideoPath)
        if (!file.exists()) return Result.failure(IllegalStateException("Clip MP4 file is missing on device."))
        val asVideoRecord = com.example.data.local.VideoRecordEntity(
            videoId = "local_clip_${clip.id}",
            title = clip.title.take(70),
            scriptSummary = clip.description.take(140),
            narrationScript = clip.description,
            description = clip.description,
            tags = clip.tags,
            hashtags = clip.hashtags,
            thumbnailPrompt = clip.thumbnailPrompt,
            scenePromptsJson = "[]",
            uploadStatus = "RENDERED_LOCAL",
            localVideoPath = clip.localVideoPath,
            localThumbnailPath = clip.localThumbnailPath,
            engineSource = if (clip.localVideoPath.contains("inbuilt_clip_")) "INBUILT" else "TERMUX",
        )
        val res = orchestrator.uploadExistingLocalVideo(asVideoRecord)
        res.onSuccess { ytId ->
            clipQueueDao.upsertClip(clip.copy(status = "UPLOADED", youtubeVideoId = ytId))
        }.onFailure { err ->
            clipQueueDao.upsertClip(clip.copy(status = "FAILED"))
            logDao.insertLog(
                PipelineLogEntity(
                    runId = "clip_${clip.id}",
                    stage = PipelineStage.UPLOAD.name,
                    level = "ERROR",
                    message = "Clip upload failed: ${err.message}",
                ),
            )
        }
        return res
    }

    suspend fun processDueScheduledClips(): Int {
        val due = clipQueueDao.getDueScheduledClips(System.currentTimeMillis())
        var uploaded = 0
        due.forEach { clip ->
            if (uploadClip(clip).isSuccess) uploaded++
        }
        return uploaded
    }

    suspend fun runRandomViralClipCycle(): Result<ClipQueueEntity> {
        val settings = preferences.settingsFlow.first()
        val chosenNiche = settings.contentNiche.ifBlank { randomViralNiches.random() }
        val ratio = ClipRatio.entries.firstOrNull { it.value == settings.randomPreferredRatio } ?: ClipRatio.R_9_16
        val quality = ClipQuality.entries.firstOrNull { it.value == settings.randomPreferredQuality } ?: ClipQuality.Q_1080
        val kit = buildChannelSeoKit(chosenNiche)
        preferences.setRandomChannelKitSummary(
            "Niche: ${kit.niche}\nBio: ${kit.channelBio}\nKeywords: ${kit.channelKeywords}",
        )

        val bridgeHealth = bridgeClient.checkHealth(settings.termuxBridgeUrl)
        var targetUrl = "https://youtube.com/shorts/random_${chosenNiche.lowercase(Locale.US).replace(" ", "_")}"
        if (bridgeHealth.online && bridgeHealth.ytdlpReady) {
            val trending = bridgeClient.runResearch(settings.termuxBridgeUrl, "$chosenNiche viral shorts").getOrNull()
            val firstUrl = trending?.optJSONObject(0)?.optString("url")
            if (!firstUrl.isNullOrBlank()) targetUrl = firstUrl
        }

        val clipRes = createClipFromVideoLink(
            videoUrl = targetUrl,
            durationSec = 55,
            ratio = ratio,
            quality = quality,
            filter = ClipFilter.CINEMATIC,
            transition = ClipTransition.FADE,
            burnCaptions = true,
            nicheHint = chosenNiche,
            isRandomAuto = true,
        )
        val clip = clipRes.getOrElse { return Result.failure(it) }
        if (settings.youtubeConnected) {
            uploadClip(clip)
        }
        return Result.success(clip)
    }
}
