package com.example.data.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% Termux-free native Android Shorts renderer:
 * - Voiceover via Android built-in [TextToSpeech] saved to WAV
 * - 6 procedural vertical 9:16 scene frames (niche- & style-themed Canvas art)
 * - Real hardware-accelerated H.264/AAC MP4 encoding via [MediaCodec] + [MediaMuxer]
 *   with smooth Ken Burns zoom, scene crossfades, progress bar, and burned-in captions.
 */
class NativeShortsEngine(private val context: Context) {

    data class VoiceResult(val wavFile: File, val durationMs: Long, val warning: String? = null)

    fun createRunDir(runId: String): File =
        File(context.filesDir, "native_runs/$runId").apply { mkdirs() }

    suspend fun synthesizeVoiceover(
        runDir: File,
        narrationText: String,
        languageMode: String,
    ): VoiceResult = withContext(Dispatchers.Main) {
        val wavFile = File(runDir, "voiceover.wav")
        val targetLocale = if (languageMode.equals("HINDI", ignoreCase = true)) {
            Locale("hi", "IN")
        } else {
            Locale.US
        }

        val synthOk = withTimeoutOrNull(45_000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                var tts: TextToSpeech? = null
                fun finish(ok: Boolean) {
                    runCatching { tts?.stop(); tts?.shutdown() }
                    if (cont.isActive) cont.resume(ok)
                }

                tts = TextToSpeech(context) { status ->
                    if (status != TextToSpeech.SUCCESS) {
                        finish(false)
                        return@TextToSpeech
                    }
                    val engine = tts ?: return@TextToSpeech finish(false)
                    val langRes = engine.setLanguage(targetLocale)
                    if (langRes == TextToSpeech.LANG_MISSING_DATA || langRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale.US)
                    }
                    engine.setSpeechRate(1.04f)
                    engine.setPitch(0.98f)
                    val utteranceId = "mryt_${System.currentTimeMillis()}"
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) = Unit
                        override fun onDone(id: String?) {
                            if (id == utteranceId) finish(wavFile.exists() && wavFile.length() > 1000L)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) {
                            if (id == utteranceId) finish(false)
                        }

                        override fun onError(id: String?, errorCode: Int) {
                            if (id == utteranceId) finish(false)
                        }
                    })
                    val params = Bundle()
                    val code = engine.synthesizeToFile(narrationText, params, wavFile, utteranceId)
                    if (code != TextToSpeech.SUCCESS) finish(false)
                }

                cont.invokeOnCancellation {
                    runCatching { tts?.stop(); tts?.shutdown() }
                }
            }
        } ?: false

        if (synthOk) {
            val info = NativeScriptAndCaptions.readWavInfo(wavFile)
            val durMs = ((info?.durationSec ?: 14.0) * 1000.0).toLong().coerceAtLeast(3_000L)
            VoiceResult(wavFile = wavFile, durationMs = durMs)
        } else {
            // Safe fallback so rendering still completes even on emulators/phones without TTS voice packs
            val estSec = (narrationText.split(Regex("\\s+")).size / 2.6).coerceIn(10.0, 45.0)
            NativeScriptAndCaptions.writeSilentWav(wavFile, durationSec = estSec)
            VoiceResult(
                wavFile = wavFile,
                durationMs = (estSec * 1000.0).toLong(),
                warning = "Android TTS voice pack unavailable; rendered with silent timing track. Install Google Speech Services voice in Android Settings for narration.",
            )
        }
    }

    suspend fun renderSceneFrames(
        runDir: File,
        niche: String,
        title: String,
        scenePrompts: List<String>,
        accentHex: String,
    ): List<File> = withContext(Dispatchers.IO) {
        val accent = runCatching { Color.parseColor(accentHex) }.getOrDefault(Color.parseColor("#00F5FF"))
        val palette = pickPalette(niche, accent)
        val width = 720
        val height = 1280
        val files = mutableListOf<File>()

        val prompts = scenePrompts.ifEmpty {
            listOf("Opening hook", "Context", "Hidden clue", "Turning point", "Climax", "Outro")
        }.take(6)

        prompts.forEachIndexed { idx, prompt ->
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawSceneArt(canvas, width, height, idx, palette, niche, title, prompt)
            val file = File(runDir, "scene_${idx + 1}.jpg")
            FileOutputStream(file).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            bmp.recycle()
            files += file
        }
        files
    }

    suspend fun renderShortsMp4(
        runDir: File,
        sceneFiles: List<File>,
        wavFile: File,
        cues: List<SubtitleCue>,
        title: String,
        accentHex: String,
        isCancelled: () -> Boolean,
    ): Result<File> = withContext(Dispatchers.Default) {
        runCatching {
            val outFile = File(runDir, "short_final.mp4")
            if (outFile.exists()) outFile.delete()

            val accent = runCatching { Color.parseColor(accentHex) }.getOrDefault(Color.parseColor("#00F5FF"))
            val width = 720
            val height = 1280
            val fps = 20
            val wavInfo = NativeScriptAndCaptions.readWavInfo(wavFile)
            val durationMs = ((wavInfo?.durationSec ?: 14.0) * 1000.0).toLong().coerceIn(4_000L, 58_000L)
            val totalFrames = ((durationMs / 1000.0) * fps).toInt().coerceAtLeast(fps * 4)

            val bitmaps = sceneFiles.mapNotNull { file ->
                if (file.exists()) android.graphics.BitmapFactory.decodeFile(file.absolutePath) else null
            }
            require(bitmaps.isNotEmpty()) { "No scene images available to encode." }

            // Phase 1: Pre-encode WAV PCM to AAC in memory (~180 KB per 15s) before starting MediaMuxer.
            // This avoids the classic deadlock where MediaMuxer waits on audio INFO_OUTPUT_FORMAT_CHANGED
            // while video frames are already draining (causing empty video track & MPEG4Writer Stop() crash).
            val audioTrack = if (wavInfo != null && wavInfo.bitsPerSample == 16 && wavInfo.dataSize > 0) {
                encodeAacTrack(wavFile, wavInfo, isCancelled)
            } else {
                null
            }

            // Phase 2: Configure H.264 video encoder using Surface input
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 2_800_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }
            val videoEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            videoEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var muxerStarted = false
            var videoSamplesWritten = 0
            var audioSamplesWritten = 0
            var lastVideoPtsUs = -1L

            val videoBufferInfo = MediaCodec.BufferInfo()
            val frameDurationUs = 1_000_000L / fps

            fun drainVideo(eos: Boolean) {
                var idleRetries = 0
                val maxIdleRetries = 60
                while (true) {
                    val status = videoEncoder.dequeueOutputBuffer(videoBufferInfo, if (eos) 10_000L else 0L)
                    when {
                        status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!eos) break
                            idleRetries++
                            if (idleRetries >= maxIdleRetries) break
                        }
                        status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                videoTrackIndex = muxer.addTrack(videoEncoder.outputFormat)
                                if (audioTrack != null && audioTrack.samples.isNotEmpty()) {
                                    audioTrackIndex = muxer.addTrack(audioTrack.format)
                                }
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        status >= 0 -> {
                            idleRetries = 0
                            val encoded = videoEncoder.getOutputBuffer(status)
                            val isConfig = (videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            if (encoded != null && videoBufferInfo.size > 0 && muxerStarted && !isConfig && videoTrackIndex >= 0) {
                                val rawPts = videoBufferInfo.presentationTimeUs.coerceAtLeast(0L)
                                val safePts = if (rawPts <= lastVideoPtsUs) lastVideoPtsUs + frameDurationUs else rawPts
                                lastVideoPtsUs = safePts
                                val sampleInfo = MediaCodec.BufferInfo().apply {
                                    set(videoBufferInfo.offset, videoBufferInfo.size, safePts, videoBufferInfo.flags)
                                }
                                encoded.position(videoBufferInfo.offset)
                                encoded.limit(videoBufferInfo.offset + videoBufferInfo.size)
                                muxer.writeSampleData(videoTrackIndex, encoded, sampleInfo)
                                videoSamplesWritten++
                            }
                            videoEncoder.releaseOutputBuffer(status, false)
                            if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            try {
                // Pre-prepare caption & HUD paints
                val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 44f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                    setShadowLayer(12f, 0f, 3f, Color.BLACK)
                }
                val captionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(185, 5, 8, 18)
                }
                val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
                val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 255, 255, 255) }
                val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(220, 255, 255, 255)
                    textSize = 24f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val imgPaint = Paint(Paint.FILTER_BITMAP_FLAG)
                val fadePaint = Paint(Paint.FILTER_BITMAP_FLAG)

                val framesPerScene = (totalFrames.toFloat() / bitmaps.size.toFloat()).coerceAtLeast(1f)
                val crossfadeFrames = (fps * 0.45f).toInt().coerceAtLeast(4)

                // Draw & encode video frames via InputSurface Canvas
                for (frameIdx in 0 until totalFrames) {
                    if (isCancelled()) error("Cancelled by user during native MP4 render.")

                    val tMs = (frameIdx * 1000L) / fps
                    val sceneFloat = frameIdx / framesPerScene
                    val sceneIdx = sceneFloat.toInt().coerceIn(0, bitmaps.lastIndex)
                    val localProgress = (sceneFloat - sceneIdx).coerceIn(0f, 1f)
                    val nextIdx = (sceneIdx + 1).coerceAtMost(bitmaps.lastIndex)
                    val localFrame = frameIdx - (sceneIdx * framesPerScene).toInt()
                    val framesLeftInScene = (framesPerScene - localFrame).toInt()

                    val canvas = inputSurface.lockCanvas(null)
                    try {
                        drawKenBurns(canvas, bitmaps[sceneIdx], width, height, localProgress, sceneIdx % 2 == 0, imgPaint)
                        if (nextIdx != sceneIdx && framesLeftInScene in 1..crossfadeFrames) {
                            val alpha = ((crossfadeFrames - framesLeftInScene).toFloat() / crossfadeFrames.toFloat() * 255f)
                                .toInt().coerceIn(0, 255)
                            fadePaint.alpha = alpha
                            drawKenBurns(canvas, bitmaps[nextIdx], width, height, 0f, nextIdx % 2 == 0, fadePaint)
                        }

                        // Subtle top title pill + bottom animated progress bar
                        val progress = frameIdx.toFloat() / totalFrames.toFloat()
                        canvas.drawRoundRect(RectF(40f, 52f, width - 40f, 60f), 4f, 4f, barTrackPaint)
                        canvas.drawRoundRect(
                            RectF(40f, 52f, 40f + (width - 80f) * progress, 60f),
                            4f,
                            4f,
                            accentPaint,
                        )
                        canvas.drawText(title.take(30).uppercase(Locale.US), width / 2f, 102f, headerPaint)

                        // Active burned-in Shorts subtitle cue
                        val activeCue = cues.firstOrNull { tMs in it.startMs..it.endMs }
                        if (activeCue != null) {
                            val layout = StaticLayout.Builder.obtain(
                                activeCue.text.uppercase(Locale.US),
                                0,
                                activeCue.text.length,
                                captionPaint,
                                width - 104,
                            )
                                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                                .setLineSpacing(4f, 1.05f)
                                .build()
                            val boxTop = height * 0.72f - layout.height / 2f
                            val boxRect = RectF(
                                36f,
                                boxTop - 20f,
                                width - 36f,
                                boxTop + layout.height + 20f,
                            )
                            canvas.drawRoundRect(boxRect, 22f, 22f, captionBgPaint)
                            canvas.save()
                            canvas.translate(52f, boxTop)
                            layout.draw(canvas)
                            canvas.restore()
                        }
                    } finally {
                        inputSurface.unlockCanvasAndPost(canvas)
                    }
                    drainVideo(eos = false)
                }

                videoEncoder.signalEndOfInputStream()
                drainVideo(eos = true)

                // Phase 3: Write pre-encoded AAC audio track cleanly after video finishes
                if (muxerStarted && audioTrack != null && audioTrackIndex >= 0) {
                    var lastAudioPtsUs = -1L
                    audioTrack.samples.forEach { sample ->
                        val safePts = if (sample.ptsUs <= lastAudioPtsUs) lastAudioPtsUs + 1L else sample.ptsUs
                        lastAudioPtsUs = safePts
                        val buf = java.nio.ByteBuffer.wrap(sample.data)
                        val info = MediaCodec.BufferInfo().apply {
                            set(0, sample.data.size, safePts, sample.flags)
                        }
                        muxer.writeSampleData(audioTrackIndex, buf, info)
                        audioSamplesWritten++
                    }
                }
            } finally {
                bitmaps.forEach { runCatching { it.recycle() } }
                runCatching { videoEncoder.stop(); videoEncoder.release() }
                runCatching { inputSurface.release() }
                val canSafelyStopMuxer = muxerStarted &&
                    videoSamplesWritten > 0 &&
                    (audioTrackIndex < 0 || audioSamplesWritten > 0)
                if (canSafelyStopMuxer) {
                    runCatching { muxer.stop() }
                }
                runCatching { muxer.release() }
            }

            require(videoSamplesWritten > 0) { "Video encoder produced 0 frames." }
            require(outFile.exists() && outFile.length() > 1024L) { "Encoded MP4 file is empty." }
            outFile
        }
    }

    private data class EncodedSample(val data: ByteArray, val ptsUs: Long, val flags: Int)
    private data class EncodedAudioTrack(val format: MediaFormat, val samples: List<EncodedSample>)

    private fun encodeAacTrack(
        wavFile: File,
        wavInfo: WavInfo,
        isCancelled: () -> Boolean,
    ): EncodedAudioTrack? = runCatching {
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            wavInfo.sampleRate,
            wavInfo.channels,
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()

        val samples = mutableListOf<EncodedSample>()
        var outputFormat: MediaFormat? = null
        val info = MediaCodec.BufferInfo()
        val bytesPerSample = (wavInfo.channels * 2).coerceAtLeast(2)

        fun drainAudio(eos: Boolean) {
            var idleRetries = 0
            while (true) {
                val status = encoder.dequeueOutputBuffer(info, if (eos) 10_000L else 0L)
                when {
                    status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!eos) break
                        idleRetries++
                        if (idleRetries >= 40) break
                    }
                    status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        outputFormat = encoder.outputFormat
                    }
                    status >= 0 -> {
                        idleRetries = 0
                        val encoded = encoder.getOutputBuffer(status)
                        val isConfig = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                        if (encoded != null && info.size > 0 && !isConfig) {
                            val bytes = ByteArray(info.size)
                            encoded.position(info.offset)
                            encoded.limit(info.offset + info.size)
                            encoded.get(bytes)
                            samples += EncodedSample(
                                data = bytes,
                                ptsUs = info.presentationTimeUs.coerceAtLeast(0L),
                                flags = info.flags,
                            )
                        }
                        encoder.releaseOutputBuffer(status, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        try {
            FileInputStream(wavFile).use { fis ->
                fis.skip(wavInfo.dataOffset)
                val readBuf = ByteArray(4096)
                var bytesReadTotal = 0L
                var eosSent = false
                while (!eosSent) {
                    if (isCancelled()) error("Cancelled by user during audio encoding.")
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx) ?: continue
                        inBuf.clear()
                        val remaining = (wavInfo.dataSize - bytesReadTotal).toInt().coerceAtLeast(0)
                        val maxRead = minOf(inBuf.remaining(), readBuf.size, remaining)
                        val read = if (maxRead > 0) fis.read(readBuf, 0, maxRead) else -1
                        val ptsUs = (bytesReadTotal / bytesPerSample) * 1_000_000L / wavInfo.sampleRate
                        if (read <= 0) {
                            encoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            eosSent = true
                        } else {
                            inBuf.put(readBuf, 0, read)
                            encoder.queueInputBuffer(inIdx, 0, read, ptsUs, 0)
                            bytesReadTotal += read
                        }
                    }
                    drainAudio(eos = false)
                }
                drainAudio(eos = true)
            }
        } finally {
            runCatching { encoder.stop(); encoder.release() }
        }

        val finalFormat = outputFormat ?: return@runCatching null
        if (samples.isEmpty()) null else EncodedAudioTrack(finalFormat, samples)
    }.getOrNull()

    private fun drawKenBurns(
        canvas: Canvas,
        bmp: Bitmap,
        width: Int,
        height: Int,
        progress: Float,
        zoomIn: Boolean,
        paint: Paint,
    ) {
        val baseScale = maxOf(width.toFloat() / bmp.width.toFloat(), height.toFloat() / bmp.height.toFloat())
        val factor = if (zoomIn) 1.0f + 0.09f * progress else 1.09f - 0.09f * progress
        val sw = bmp.width * baseScale * factor
        val sh = bmp.height * baseScale * factor
        val driftX = (width - sw) * (0.35f + 0.3f * progress)
        val driftY = (height - sh) * 0.5f
        canvas.drawBitmap(bmp, null, RectF(driftX, driftY, driftX + sw, driftY + sh), paint)
    }

    private data class ScenePalette(val bgTop: Int, val bgBottom: Int, val primary: Int, val secondary: Int)

    private fun pickPalette(niche: String, accent: Int): ScenePalette {
        val lower = niche.lowercase(Locale.US)
        return when {
            "horror" in lower || "mystery" in lower -> ScenePalette(
                Color.parseColor("#0B0410"), Color.parseColor("#1D0A1B"), Color.parseColor("#FF2E63"), accent,
            )
            "space" in lower || "science" in lower -> ScenePalette(
                Color.parseColor("#04091A"), Color.parseColor("#0B1F3A"), accent, Color.parseColor("#7C3AED"),
            )
            "finance" in lower || "money" in lower -> ScenePalette(
                Color.parseColor("#041410"), Color.parseColor("#0B2A22"), Color.parseColor("#10B981"), Color.parseColor("#F59E0B"),
            )
            "gaming" in lower || "tech" in lower || "ai" in lower -> ScenePalette(
                Color.parseColor("#07081C"), Color.parseColor("#1A103D"), accent, Color.parseColor("#A855F7"),
            )
            else -> ScenePalette(
                Color.parseColor("#060B1A"), Color.parseColor("#16213E"), accent, Color.parseColor("#8B5CF6"),
            )
        }
    }

    private fun drawSceneArt(
        canvas: Canvas,
        width: Int,
        height: Int,
        index: Int,
        palette: ScenePalette,
        niche: String,
        title: String,
        prompt: String,
    ) {
        val rng = Random(index * 7919 + title.hashCode())
        // Deep gradient backdrop
        canvas.drawRect(
            0f, 0f, width.toFloat(), height.toFloat(),
            Paint().apply {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    palette.bgTop, palette.bgBottom, Shader.TileMode.CLAMP,
                )
            },
        )

        // Glowing atmospheric radial orbs shifting per scene
        val orbX = width * (0.25f + (index % 3) * 0.25f)
        val orbY = height * (0.22f + (index % 2) * 0.22f)
        canvas.drawCircle(
            orbX, orbY, width * 0.56f,
            Paint().apply {
                shader = RadialGradient(
                    orbX, orbY, width * 0.56f,
                    intArrayOf(adjustAlpha(palette.primary, 130), adjustAlpha(palette.secondary, 45), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
        canvas.drawCircle(
            width - orbX * 0.7f, height * 0.72f, width * 0.48f,
            Paint().apply {
                shader = RadialGradient(
                    width - orbX * 0.7f, height * 0.72f, width * 0.48f,
                    intArrayOf(adjustAlpha(palette.secondary, 105), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        // Perspective geometric light rays + glowing rings
        val rayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = adjustAlpha(palette.primary, 28)
            style = Paint.Style.FILL
        }
        repeat(4) { i ->
            val ang = (index * 0.45 + i * 0.75) * PI / 4.0
            val p = Path().apply {
                moveTo(orbX, orbY)
                lineTo((orbX + cos(ang - 0.14) * height).toFloat(), (orbY + sin(ang - 0.14) * height).toFloat())
                lineTo((orbX + cos(ang + 0.14) * height).toFloat(), (orbY + sin(ang + 0.14) * height).toFloat())
                close()
            }
            canvas.drawPath(p, rayPaint)
        }

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = adjustAlpha(palette.primary, 95)
        }
        canvas.drawCircle(width / 2f, height * 0.42f, 145f + index * 18f, ringPaint)
        ringPaint.color = adjustAlpha(palette.secondary, 65)
        ringPaint.strokeWidth = 2f
        canvas.drawCircle(width / 2f, height * 0.42f, 210f + (index % 3) * 16f, ringPaint)

        // Floating bokeh particles
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(48) {
            val px = rng.nextFloat() * width
            val py = rng.nextFloat() * height
            val r = 1.5f + rng.nextFloat() * 4.5f
            starPaint.color = if (it % 3 == 0) adjustAlpha(palette.primary, 130) else Color.argb(110, 255, 255, 255)
            canvas.drawCircle(px, py, r, starPaint)
        }

        // Center sleek emblem card
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 8, 12, 24)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = adjustAlpha(palette.primary, 165)
        }
        val cardRect = RectF(width * 0.14f, height * 0.34f, width * 0.86f, height * 0.50f)
        canvas.drawRoundRect(cardRect, 34f, 34f, badgePaint)
        canvas.drawRoundRect(cardRect, 34f, 34f, borderPaint)

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.primary
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("${niche.uppercase(Locale.US).take(22)}  •  0${index + 1}/06", width / 2f, height * 0.39f, numPaint)

        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val cardLabel = prompt.split(",").firstOrNull()?.take(48) ?: title.take(40)
        val layoutWidth = (width * 0.62f).toInt()
        val layout = StaticLayout.Builder.obtain(cardLabel, 0, cardLabel.length, headlinePaint, layoutWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(4f, 1.08f)
            .build()
        canvas.save()
        canvas.translate((width - layoutWidth) / 2f, height * 0.415f)
        layout.draw(canvas)
        canvas.restore()

        // Cinema vignette
        canvas.drawRect(
            0f, 0f, width.toFloat(), height.toFloat(),
            Paint().apply {
                shader = RadialGradient(
                    width / 2f, height / 2f, height * 0.68f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(180, 2, 3, 8)),
                    floatArrayOf(0.45f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )
    }

    private fun adjustAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
