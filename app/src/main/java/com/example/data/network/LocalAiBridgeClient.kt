package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class BridgeHealthStatus(
    val online: Boolean,
    val activeModel: String = "NONE",
    val totalRamMb: Int = 0,
    val availableRamMb: Int = 0,
    val usedRamMb: Int = 0,
    val qwenReady: Boolean = false,
    val whisperReady: Boolean = false,
    val piperReady: Boolean = false,
    val piperHiReady: Boolean = false,
    val sdReady: Boolean = false,
    val ffmpegReady: Boolean = false,
    val ytdlpReady: Boolean = false,
    val bgmReady: Boolean = false,
    val modelsDir: String = "",
    val progressStage: String = "IDLE",
    val progressDetail: String = "Ready",
    val progressPercent: Int = 0,
    val error: String? = null,
)

class LocalAiBridgeClient(baseClient: OkHttpClient) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val quickClient = baseClient.newBuilder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()
    private val pipelineClient = baseClient.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.MINUTES)
        .writeTimeout(2, TimeUnit.MINUTES)
        .build()

    suspend fun checkHealth(baseUrl: String): BridgeHealthStatus = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trimEnd('/')
        try {
            val req = Request.Builder().url("$cleanUrl/health").get().build()
            quickClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext BridgeHealthStatus(online = false, error = "HTTP ${resp.code}")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val ram = json.optJSONObject("ram") ?: JSONObject()
                val paths = json.optJSONObject("paths") ?: JSONObject()
                val progress = json.optJSONObject("progress") ?: JSONObject()
                BridgeHealthStatus(
                    online = json.optBoolean("ok", true),
                    activeModel = json.optString("active_model", "NONE"),
                    totalRamMb = ram.optInt("total_mb"),
                    availableRamMb = ram.optInt("available_mb"),
                    usedRamMb = ram.optInt("used_mb"),
                    qwenReady = paths.optBoolean("qwen_ready"),
                    whisperReady = paths.optBoolean("whisper_ready"),
                    piperReady = paths.optBoolean("piper_ready"),
                    piperHiReady = paths.optBoolean("piper_hi_ready"),
                    sdReady = paths.optBoolean("sd_ready"),
                    ffmpegReady = paths.optBoolean("ffmpeg_ready"),
                    ytdlpReady = paths.optBoolean("ytdlp_ready"),
                    bgmReady = paths.optBoolean("bgm_ready"),
                    modelsDir = json.optString("models_dir", ""),
                    progressStage = progress.optString("stage", "IDLE"),
                    progressDetail = progress.optString("detail", "Ready"),
                    progressPercent = progress.optInt("percent", 0),
                )
            }
        } catch (e: Exception) {
            BridgeHealthStatus(online = false, error = e.message ?: "Bridge unreachable")
        }
    }

    suspend fun postStage(baseUrl: String, endpoint: String, payload: JSONObject): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}$endpoint")
                    .post(payload.toString().toRequestBody(jsonType))
                    .build()
                pipelineClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val errMsg = runCatching { JSONObject(raw).optString("error", raw) }.getOrDefault(raw)
                        error("Bridge $endpoint failed (${resp.code}): $errMsg")
                    }
                    JSONObject(raw)
                }
            }
        }

    suspend fun getModelsStatus(baseUrl: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("${baseUrl.trimEnd('/')}/models/status").get().build()
            quickClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                JSONObject(raw)
            }
        }
    }

    suspend fun startTermuxModelDownload(
        baseUrl: String,
        modelId: String,
        url: String,
        fileName: String,
        sha256: String,
    ): Result<JSONObject> = postStage(
        baseUrl,
        "/models/download",
        JSONObject()
            .put("id", modelId)
            .put("url", url)
            .put("file_name", fileName)
            .put("sha256", sha256),
    )

    suspend fun cancelTermuxModelDownload(baseUrl: String, modelId: String): Result<JSONObject> =
        postStage(baseUrl, "/models/cancel", JSONObject().put("id", modelId))

    suspend fun deleteTermuxModel(baseUrl: String, fileName: String): Result<JSONObject> =
        postStage(baseUrl, "/models/delete", JSONObject().put("file_name", fileName))

    suspend fun cancelPipeline(baseUrl: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/pipeline/cancel")
                .post("{}".toRequestBody(jsonType))
                .build()
            quickClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                JSONObject(raw.ifBlank { "{}" })
            }
        }
    }

    suspend fun unloadActiveModel(baseUrl: String): Result<JSONObject> =
        postStage(baseUrl, "/unload", JSONObject())

    suspend fun uploadVoiceWav(baseUrl: String, runId: String, wavBytes: ByteArray): Result<JSONObject> =
        postStage(
            baseUrl,
            "/voice/upload_wav",
            JSONObject()
                .put("run_id", runId)
                .put("wav_b64", android.util.Base64.encodeToString(wavBytes, android.util.Base64.NO_WRAP)),
        )

    suspend fun downloadOutputFile(baseUrl: String, remotePath: String, destFile: java.io.File): Result<java.io.File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = java.net.URLEncoder.encode(remotePath, "UTF-8")
                val req = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/files/download?path=$encoded")
                    .get()
                    .build()
                pipelineClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("File sync failed (${resp.code})")
                    val body = resp.body ?: error("Empty file response")
                    destFile.parentFile?.mkdirs()
                    body.byteStream().use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    }
                    require(destFile.exists() && destFile.length() > 0L) { "Synced file is empty" }
                    destFile
                }
            }
        }

    suspend fun runResearch(baseUrl: String, query: String = "viral youtube shorts"): Result<JSONArray> =
        postStage(baseUrl, "/research", JSONObject().put("query", query).put("max_results", 8))
            .map { it.optJSONArray("trending") ?: JSONArray() }

    suspend fun sendChat(baseUrl: String, prompt: String, diagnosticsContext: String): Result<String> =
        postStage(
            baseUrl,
            "/chat",
            JSONObject()
                .put("prompt", prompt)
                .put("diagnostics_context", diagnosticsContext),
        ).map { it.optString("reply") }

    suspend fun scanChannelClips(baseUrl: String, channelUrl: String, maxResults: Int = 10): Result<JSONArray> =
        postStage(
            baseUrl,
            "/clips/channel",
            JSONObject()
                .put("channel_url", channelUrl)
                .put("max_results", maxResults),
        ).map { it.optJSONArray("videos") ?: JSONArray() }

    suspend fun processAutoClip(
        baseUrl: String,
        videoUrl: String,
        durationSec: Int,
        ratio: String,
        quality: String,
        filterName: String,
        transitionName: String,
        burnCaptions: Boolean,
        niche: String,
    ): Result<JSONObject> =
        postStage(
            baseUrl,
            "/clips/process",
            JSONObject()
                .put("video_url", videoUrl)
                .put("duration_sec", durationSec)
                .put("ratio", ratio)
                .put("quality", quality)
                .put("filter_name", filterName)
                .put("transition_name", transitionName)
                .put("burn_captions", burnCaptions)
                .put("niche", niche),
        )
}
