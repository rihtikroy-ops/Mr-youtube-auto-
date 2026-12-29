package com.example.data.network

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.example.data.engine.NativeScriptAndCaptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Optional Cloud Studio AI integrations:
 * - **ElevenLabs**: REST API `https://api.elevenlabs.io/v1/text-to-speech/{voice_id}`
 *   using official `eleven_multilingual_v2`, decoding MP3 -> WAV cleanly via Android MediaCodec.
 * - **Higgsfield AI**: REST API `https://api.higgsfield.ai` with `Key KEY_ID:KEY_SECRET`.
 *
 * All calls return [Result] cleanly so missing keys or quota failures never halt automation —
 * the orchestrator self-heals straight back to local Piper/Android Neural TTS & SD 1.5/Inbuilt scenes.
 */
class StudioCloudMediaClient(private val client: OkHttpClient) {

    data class VoiceOption(val id: String, val name: String)

    companion object {
        val ELEVENLABS_VOICES = listOf(
            VoiceOption("21m00Tcm4TlvDq8ikWAM", "Rachel (Storyteller)"),
            VoiceOption("pNInz6obpgDQGcFmaJgB", "Adam (Deep Viral)"),
            VoiceOption("ErXwobaYiN019PkySvjV", "Antoni (Crisp Explainer)"),
            VoiceOption("EXAVITQu4vr4xnSDxMaL", "Bella (Expressive)"),
        )
    }

    suspend fun synthesizeElevenLabsWav(
        apiKey: String,
        voiceId: String,
        text: String,
        outWavFile: File,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) { "ElevenLabs API key missing." }
            val cleanVoice = voiceId.trim().ifBlank { "21m00Tcm4TlvDq8ikWAM" }

            val payload = JSONObject()
                .put("text", text.take(2500))
                .put("model_id", "eleven_multilingual_v2")
                .put(
                    "voice_settings",
                    JSONObject()
                        .put("stability", 0.50)
                        .put("similarity_boost", 0.72),
                )
            val req = Request.Builder()
                .url("https://api.elevenlabs.io/v1/text-to-speech/$cleanVoice")
                .addHeader("xi-api-key", cleanKey)
                .addHeader("Accept", "audio/mpeg")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val mp3Bytes = client.newCall(req).execute().use { resp ->
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                if (!resp.isSuccessful) {
                    val errText = bytes.toString(Charsets.UTF_8).take(220)
                    error("ElevenLabs HTTP ${resp.code}: $errText")
                }
                bytes
            }
            require(mp3Bytes.size > 512) { "ElevenLabs returned empty audio." }

            val mp3Temp = File(outWavFile.parentFile, "elevenlabs_temp.mp3")
            mp3Temp.writeBytes(mp3Bytes)
            try {
                decodeAudioFileToWav(mp3Temp, outWavFile)
            } finally {
                mp3Temp.delete()
            }
            require(outWavFile.exists() && outWavFile.length() > 1000L) { "MP3->WAV decode produced empty file." }
            outWavFile
        }
    }

    suspend fun generateHiggsfieldScenes(
        keyId: String,
        keySecret: String,
        prompts: List<String>,
        visualStyle: String,
        outDir: File,
    ): Result<List<File>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanId = keyId.trim()
            val cleanSec = keySecret.trim()
            require(cleanId.isNotBlank() && cleanSec.isNotBlank()) { "Higgsfield Key ID / Secret not configured." }
            outDir.mkdirs()

            val authHeader = "Key $cleanId:$cleanSec"
            val resultFiles = mutableListOf<File>()

            prompts.take(6).forEachIndexed { idx, scenePrompt ->
                val bodyJson = JSONObject()
                    .put("prompt", "$scenePrompt, $visualStyle, vertical 9:16 ultra sharp cinematic frame")
                    .put("aspect_ratio", "9:16")
                val submitReq = Request.Builder()
                    .url("https://api.higgsfield.ai/v1/text-to-image")
                    .addHeader("Authorization", authHeader)
                    .addHeader("Accept", "application/json")
                    .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .build()

                val submitResp = client.newCall(submitReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Higgsfield HTTP ${resp.code}: ${raw.take(200)}")
                    JSONObject(raw)
                }

                val statusUrl = submitResp.optString("status_url")
                    .ifBlank {
                        val reqId = submitResp.optString("request_id").ifBlank { submitResp.optString("id") }
                        if (reqId.isNotBlank()) "https://api.higgsfield.ai/requests/$reqId/status" else ""
                    }

                var imageUrl = extractHiggsfieldImageUrl(submitResp)
                if (imageUrl.isBlank() && statusUrl.isNotBlank()) {
                    repeat(25) {
                        delay(2500L)
                        val pollReq = Request.Builder()
                            .url(statusUrl)
                            .addHeader("Authorization", authHeader)
                            .get()
                            .build()
                        val pollObj = client.newCall(pollReq).execute().use { r ->
                            val txt = r.body?.string().orEmpty()
                            if (!r.isSuccessful) error("Higgsfield poll HTTP ${r.code}: ${txt.take(180)}")
                            JSONObject(txt)
                        }
                        val st = pollObj.optString("status").lowercase()
                        if (st in listOf("failed", "error", "nsfw", "cancelled")) {
                            error("Higgsfield generation $st")
                        }
                        imageUrl = extractHiggsfieldImageUrl(pollObj)
                        if (imageUrl.isNotBlank()) return@repeat
                    }
                }
                require(imageUrl.isNotBlank()) { "Higgsfield timed out or returned no image URL for scene ${idx + 1}" }

                val outFile = File(outDir, "hf_scene_${idx + 1}.jpg")
                client.newCall(Request.Builder().url(imageUrl).get().build()).execute().use { dl ->
                    if (!dl.isSuccessful) error("Higgsfield image download failed HTTP ${dl.code}")
                    outFile.writeBytes(dl.body?.bytes() ?: ByteArray(0))
                }
                require(outFile.length() > 1024L) { "Downloaded Higgsfield scene ${idx + 1} is empty" }
                resultFiles += outFile
            }
            resultFiles
        }
    }

    private fun extractHiggsfieldImageUrl(obj: JSONObject): String {
        obj.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }?.let { return it }
        obj.optJSONObject("output")?.optString("url")?.takeIf { it.isNotBlank() }?.let { return it }
        obj.optString("image_url").takeIf { it.isNotBlank() }?.let { return it }
        return ""
    }

    private fun decodeAudioFileToWav(inputFile: File, outWavFile: File) {
        val extractor = MediaExtractor()
        extractor.setDataSource(inputFile.absolutePath)
        var audioTrackIdx = -1
        var trackFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val fmt = extractor.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                audioTrackIdx = i
                trackFormat = fmt
                break
            }
        }
        val format = trackFormat ?: error("No audio track found in MP3 response.")
        val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
        extractor.selectTrack(audioTrackIdx)

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val pcmBuffer = ByteArrayOutputStream()
        var sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
        var channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1

        val info = MediaCodec.BufferInfo()
        var sawInputEos = false
        var sawOutputEos = false

        try {
            while (!sawOutputEos) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf: ByteBuffer = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val chunk = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            outBuf.get(chunk)
                            pcmBuffer.write(chunk)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) sawOutputEos = true
                    }
                }
            }
        } finally {
            runCatching { codec.stop(); codec.release() }
            runCatching { extractor.release() }
        }

        val pcmBytes = pcmBuffer.toByteArray()
        if (pcmBytes.isEmpty()) {
            NativeScriptAndCaptions.writeSilentWav(outWavFile, 12.0)
            return
        }
        writePcm16Wav(outWavFile, pcmBytes, sampleRate, channels)
    }

    private fun writePcm16Wav(outFile: File, pcmData: ByteArray, sampleRate: Int, channels: Int) {
        val byteRate = sampleRate * channels * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcmData.size)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort((channels * 2).toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()
        FileOutputStream(outFile).use { fos ->
            fos.write(header)
            fos.write(pcmData)
        }
    }
}
