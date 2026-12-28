package com.example.data.engine

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.local.ModelAssetEntity
import com.example.data.local.ModelStatus
import com.example.data.local.PipelineLogEntity
import com.example.data.local.PipelineStage
import com.example.data.local.VideoRecordEntity
import com.example.data.network.BridgeHealthStatus
import com.example.data.preferences.AutomationSettings

enum class HealthState {
    OK,
    WARNING,
    ERROR,
    OPTIONAL_MISSING,
}

enum class FixActionTarget {
    NONE,
    OPEN_NICHE,
    OPEN_MODELS,
    OPEN_SETUP_OAUTH,
    OPEN_SETUP_BRIDGE,
    OPEN_TERMUX_GUIDE,
    OPEN_HOME_SCHEDULER,
    OPEN_PIPELINE,
    OPEN_HISTORY,
}

data class HealthCheckItem(
    val id: String,
    val title: String,
    val category: String,
    val state: HealthState,
    val detail: String,
    val whyIssue: String = "",
    val howToFix: String = "",
    val fixLabel: String = "",
    val fixTarget: FixActionTarget = FixActionTarget.NONE,
    val required: Boolean = true,
)

data class ErrorDiagnosticItem(
    val id: Long,
    val stage: String,
    val level: String,
    val timestampMillis: Long,
    val rawMessage: String,
    val rootCause: String,
    val howToFix: String,
    val fixLabel: String,
    val fixTarget: FixActionTarget,
)

data class PipelineArtifactStatus(
    val stepOrder: Int,
    val name: String,
    val resourceUsed: String,
    val stateLabel: String,
    val completed: Boolean,
    val inProgress: Boolean,
    val remaining: Boolean,
    val detail: String,
)

data class LiveTelemetrySnapshot(
    val networkOnline: Boolean = false,
    val networkType: String = "Offline",
    val deviceRamTotalMb: Int = 0,
    val deviceRamUsedMb: Int = 0,
    val deviceRamAvailMb: Int = 0,
    val deviceRamPercent: Float = 0f,
    val bridgeLatencyMs: Long = -1L,
    val lastUpdatedMillis: Long = 0L,
)

object LiveDiagnosticsEngine {

    fun sampleDeviceTelemetry(context: Context): LiveTelemetrySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        var totalMb = 0
        var availMb = 0
        if (am != null) {
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            totalMb = (info.totalMem / (1024L * 1024L)).toInt()
            availMb = (info.availMem / (1024L * 1024L)).toInt()
        }
        val usedMb = (totalMb - availMb).coerceAtLeast(0)
        val ramPct = if (totalMb > 0) usedMb.toFloat() / totalMb.toFloat() else 0f

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val net = cm?.activeNetwork
        val caps = net?.let { cm.getNetworkCapabilities(it) }
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val netType = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        return LiveTelemetrySnapshot(
            networkOnline = online,
            networkType = netType,
            deviceRamTotalMb = totalMb,
            deviceRamUsedMb = usedMb,
            deviceRamAvailMb = availMb,
            deviceRamPercent = ramPct.coerceIn(0f, 1f),
            lastUpdatedMillis = System.currentTimeMillis(),
        )
    }

    fun evaluateChecks(
        settings: AutomationSettings,
        models: List<ModelAssetEntity>,
        bridge: BridgeHealthStatus,
        telemetry: LiveTelemetrySnapshot,
        freeStorageBytes: Long,
    ): List<HealthCheckItem> {
        val checks = mutableListOf<HealthCheckItem>()
        val freeGb = freeStorageBytes / (1024.0 * 1024.0 * 1024.0)
        val hasModel: (String) -> Boolean = { id ->
            models.firstOrNull { it.id == id }?.status == ModelStatus.VERIFIED.name
        }

        // 1. Internet connectivity
        checks += HealthCheckItem(
            id = "network",
            title = "Internet Connection",
            category = "System",
            state = if (telemetry.networkOnline) HealthState.OK else HealthState.ERROR,
            detail = if (telemetry.networkOnline) "Connected (${telemetry.networkType})" else "No active internet",
            whyIssue = "Device has no active network interface.",
            howToFix = "Enable Wi-Fi or mobile data so models, research, and YouTube OAuth uploads can run.",
            fixLabel = "",
            fixTarget = FixActionTarget.NONE,
        )

        // 2. Channel Niche Blueprint
        checks += HealthCheckItem(
            id = "niche",
            title = "Channel Niche Blueprint",
            category = "Content",
            state = if (settings.nicheConfigured && settings.contentNiche.isNotBlank()) HealthState.OK else HealthState.ERROR,
            detail = if (settings.nicheConfigured) "${settings.contentNiche} • ${settings.visualStyle}" else "Not selected yet",
            whyIssue = "Automation is blocked until you choose what type of Shorts to generate.",
            howToFix = "Open Home → Choose Channel Niche and pick a preset or define your custom topic & style.",
            fixLabel = "Set Niche",
            fixTarget = FixActionTarget.OPEN_NICHE,
        )

        // 3. Free Storage
        checks += HealthCheckItem(
            id = "storage",
            title = "Device Free Storage",
            category = "Hardware",
            state = when {
                freeGb >= 7.0 -> HealthState.OK
                freeGb >= 3.0 -> HealthState.WARNING
                else -> HealthState.ERROR
            },
            detail = String.format("%.2f GB available (need >= 7.0 GB)", freeGb),
            whyIssue = "Quantized local AI models + rendered MP4 clips require ~7–8 GB free disk space.",
            howToFix = "Clear unused apps, videos, or old downloads to free at least 7 GB before downloading models.",
            fixLabel = "Check Storage",
            fixTarget = FixActionTarget.OPEN_MODELS,
        )

        // 4. Device RAM
        checks += HealthCheckItem(
            id = "ram",
            title = "Device RAM Headroom",
            category = "Hardware",
            state = when {
                telemetry.deviceRamAvailMb >= 2200 -> HealthState.OK
                telemetry.deviceRamAvailMb >= 1200 -> HealthState.WARNING
                else -> HealthState.ERROR
            },
            detail = "${telemetry.deviceRamAvailMb} MB free of ${telemetry.deviceRamTotalMb} MB",
            whyIssue = "Qwen 2.5 3B (~2.35 GB) and SD 1.5 (~2.6 GB) need sufficient free RAM even sequentially.",
            howToFix = "Close heavy background apps/games before running the pipeline. Only 1 model loads at a time.",
            fixLabel = "Open Pipeline",
            fixTarget = FixActionTarget.OPEN_PIPELINE,
        )

        // 5. Execution Engine (Inbuilt Native vs Optional Termux Bridge)
        val engineMode = settings.resolvedEngineMode()
        val termuxRequired = engineMode == com.example.data.preferences.EngineMode.TERMUX
        checks += HealthCheckItem(
            id = "bridge",
            title = if (termuxRequired) "Termux AI Bridge (127.0.0.1)" else "Video Engine (${engineMode.shortLabel})",
            category = "Runtime",
            state = when {
                bridge.online -> HealthState.OK
                !termuxRequired -> HealthState.OK
                else -> HealthState.ERROR
            },
            detail = when {
                bridge.online -> "TERMUX ONLINE • Ping ${if (telemetry.bridgeLatencyMs >= 0) "${telemetry.bridgeLatencyMs}ms" else "ok"} • Active: ${bridge.activeModel}"
                !termuxRequired -> "INBUILT READY • Zero Termux needed (TTS + MediaCodec MP4)"
                else -> "OFFLINE (${bridge.error ?: "Unreachable"})"
            },
            whyIssue = if (termuxRequired) "Termux bridge is required only in Termux Only mode." else "Inbuilt Android Engine runs all 7 stages without Termux.",
            howToFix = "Switch to Hybrid Auto or Inbuilt Only in Setup, or optionally start the Termux bridge.",
            fixLabel = if (termuxRequired) "Open Setup" else "",
            fixTarget = if (termuxRequired) FixActionTarget.OPEN_SETUP_BRIDGE else FixActionTarget.NONE,
            required = termuxRequired,
        )

        // 6. Qwen 2.5 3B LLM
        val qwenInTermux = bridge.qwenReady
        val qwenInApp = hasModel("qwen_2_5_3b_q4")
        checks += HealthCheckItem(
            id = "qwen",
            title = "Qwen 2.5 3B Script Model",
            category = if (termuxRequired) "AI Model" else "Optional (Termux)",
            state = when {
                qwenInTermux -> HealthState.OK
                qwenInApp -> HealthState.WARNING
                !termuxRequired -> HealthState.OPTIONAL_MISSING
                else -> HealthState.ERROR
            },
            detail = when {
                qwenInTermux -> "Ready in Termux (~1.93 GB Q4_K_M)"
                qwenInApp -> "In app storage only — sync to Termux"
                !termuxRequired -> "Optional — Inbuilt Script Engine active"
                else -> "Not detected in Termux or app"
            },
            whyIssue = if (qwenInApp && !qwenInTermux) "Termux cannot read Android app-private storage directly." else "Used only when Termux bridge is online.",
            howToFix = "Start Termux bridge and download from Models tab (syncs straight into ~/mr_youtube_auto/models/) or stay on Inbuilt Engine.",
            fixLabel = "Open Models",
            fixTarget = FixActionTarget.OPEN_MODELS,
            required = termuxRequired,
        )

        // 7. Piper TTS (English)
        val piperInTermux = bridge.piperReady
        val piperInApp = hasModel("piper_voice_onnx") && hasModel("piper_voice_config")
        checks += HealthCheckItem(
            id = "piper",
            title = "Piper TTS English Voice",
            category = if (termuxRequired) "AI Model" else "Optional (Termux)",
            state = when {
                piperInTermux -> HealthState.OK
                piperInApp -> HealthState.WARNING
                !termuxRequired -> HealthState.OPTIONAL_MISSING
                else -> HealthState.ERROR
            },
            detail = when {
                piperInTermux -> "Ready in Termux (ONNX + JSON)"
                piperInApp -> "In app storage only — sync to Termux"
                !termuxRequired -> "Optional — Android built-in TTS active"
                else -> "Missing voice model or config"
            },
            whyIssue = if (termuxRequired) "Required by Stage 3 in Termux Only mode." else "Android TextToSpeech handles narration without Termux.",
            howToFix = "Download both Piper ONNX and Config JSON in Models tab (with Termux online), or stay on Inbuilt Engine.",
            fixLabel = "Open Models",
            fixTarget = FixActionTarget.OPEN_MODELS,
            required = termuxRequired,
        )

        // 7b. Piper TTS (Hindi Optional — required only if HINDI/BILINGUAL selected in Termux mode)
        val needsHindi = termuxRequired && (settings.languageMode == "HINDI" || settings.languageMode == "BILINGUAL")
        val hiInTermux = bridge.piperHiReady
        checks += HealthCheckItem(
            id = "piper_hi",
            title = "Piper TTS Hindi Voice",
            category = if (needsHindi) "AI Model" else "Optional",
            state = when {
                hiInTermux -> HealthState.OK
                needsHindi -> HealthState.WARNING
                else -> HealthState.OPTIONAL_MISSING
            },
            detail = when {
                hiInTermux -> "Ready in Termux (hi_IN-rohan-medium)"
                needsHindi -> "Recommended for ${settings.languageMode} mode"
                !termuxRequired -> "Optional — Android Hindi TTS used"
                else -> "Optional (English mode active)"
            },
            whyIssue = "Without the Hindi ONNX voice, Hindi/Bilingual scripts fall back to the English voice in Termux mode.",
            howToFix = "Download 'Piper TTS Hindi Rohan Medium' + config from Models tab (or run setup.sh).",
            fixLabel = "Open Models",
            fixTarget = FixActionTarget.OPEN_MODELS,
            required = needsHindi,
        )

        // 8. Whisper.cpp
        val whisperInTermux = bridge.whisperReady
        val whisperInApp = hasModel("whisper_tiny")
        checks += HealthCheckItem(
            id = "whisper",
            title = "Whisper.cpp Tiny (Captions)",
            category = if (termuxRequired) "AI Model" else "Optional (Termux)",
            state = when {
                whisperInTermux -> HealthState.OK
                whisperInApp -> HealthState.WARNING
                !termuxRequired -> HealthState.OPTIONAL_MISSING
                else -> HealthState.ERROR
            },
            detail = when {
                whisperInTermux -> "Ready in Termux (ggml-tiny.bin)"
                whisperInApp -> "In app storage only — sync to Termux"
                !termuxRequired -> "Optional — Synced SRT generator active"
                else -> "Not downloaded"
            },
            whyIssue = if (termuxRequired) "Required by Stage 4 in Termux Only mode." else "Inbuilt Engine aligns SRT captions directly to TTS duration.",
            howToFix = "Download Whisper Tiny in the Models tab (with Termux online) or stay on Inbuilt Engine.",
            fixLabel = "Open Models",
            fixTarget = FixActionTarget.OPEN_MODELS,
            required = termuxRequired,
        )

        // 9. Stable Diffusion 1.5
        val sdInTermux = bridge.sdReady
        val sdInApp = hasModel("sd_1_5_q4")
        checks += HealthCheckItem(
            id = "sd15",
            title = "SD 1.5 Quantized (Visuals)",
            category = if (termuxRequired) "AI Model" else "Optional (Termux)",
            state = when {
                sdInTermux -> HealthState.OK
                sdInApp -> HealthState.WARNING
                !termuxRequired -> HealthState.OPTIONAL_MISSING
                else -> HealthState.ERROR
            },
            detail = when {
                sdInTermux -> "Ready in Termux (Q4_0 GGUF)"
                sdInApp -> "In app storage only — sync to Termux"
                !termuxRequired -> "Optional — Procedural 9:16 visuals active"
                else -> "Not downloaded"
            },
            whyIssue = if (termuxRequired) "Required by Stage 5 in Termux Only mode." else "Inbuilt Engine draws 6 vertical Ken Burns scenes + thumbnail.",
            howToFix = "Download SD 1.5 Quantized in Models tab (with Termux online) or stay on Inbuilt Engine.",
            fixLabel = "Open Models",
            fixTarget = FixActionTarget.OPEN_MODELS,
            required = termuxRequired,
        )

        // 10. FFmpeg & yt-dlp
        val cliReady = bridge.ffmpegReady && bridge.ytdlpReady
        checks += HealthCheckItem(
            id = "cli_tools",
            title = if (termuxRequired) "FFmpeg & yt-dlp Binaries" else "MediaCodec & YouTube API",
            category = "Runtime",
            state = when {
                cliReady -> HealthState.OK
                !termuxRequired -> HealthState.OK
                else -> HealthState.ERROR
            },
            detail = if (!termuxRequired) {
                "Android MediaCodec MP4 + YouTube Data API READY"
            } else {
                "FFmpeg: ${if (bridge.ffmpegReady) "OK" else "Missing"} • yt-dlp: ${if (bridge.ytdlpReady) "OK" else "Missing"}"
            },
            whyIssue = if (!bridge.online) "Termux bridge is offline so binaries cannot be verified." else "One or both CLI binaries are missing inside Termux.",
            howToFix = "Use Hybrid Auto / Inbuilt Only (no Termux needed), or run setup.sh in Termux.",
            fixLabel = if (termuxRequired) "Setup Bridge" else "",
            fixTarget = if (termuxRequired) FixActionTarget.OPEN_SETUP_BRIDGE else FixActionTarget.NONE,
            required = termuxRequired,
        )

        // 11. Optional BGM Track
        checks += HealthCheckItem(
            id = "bgm",
            title = "Royalty-Free BGM Track",
            category = "Optional",
            state = if (bridge.bgmReady) HealthState.OK else HealthState.OPTIONAL_MISSING,
            detail = if (bridge.bgmReady) "Found ambient_bgm.mp3" else "Optional — clean voiceover only",
            whyIssue = "No looping background MP3 detected at ~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3.",
            howToFix = "Optional: download a free track from YouTube Audio Library and save it to the BGM path.",
            fixLabel = "Set BGM",
            fixTarget = FixActionTarget.OPEN_SETUP_BRIDGE,
            required = false,
        )

        // 12. YouTube OAuth 2.0
        val tokenValid = settings.youtubeConnected && settings.oauthAccessToken.isNotBlank()
        val hasSecret = settings.oauthClientId.isNotBlank()
        checks += HealthCheckItem(
            id = "oauth",
            title = "YouTube OAuth 2.0 Account",
            category = "Upload",
            state = when {
                tokenValid -> HealthState.OK
                hasSecret -> HealthState.WARNING
                else -> HealthState.ERROR
            },
            detail = when {
                tokenValid -> "Connected: ${settings.youtubeChannelTitle}"
                hasSecret -> "JSON imported — sign-in needed"
                else -> "client_secret.json not imported"
            },
            whyIssue = "Required only for automatic YouTube uploading, thumbnail setting, and syncing video analytics.",
            howToFix = "Open Setup tab → tap (i) next to YouTube Data API v3 for step-by-step Google Cloud instructions → Import JSON → Connect YT.",
            fixLabel = "Connect YT",
            fixTarget = FixActionTarget.OPEN_SETUP_OAUTH,
        )

        // 13. Daily WorkManager Scheduler
        checks += HealthCheckItem(
            id = "scheduler",
            title = "Daily Auto Scheduler",
            category = "Automation",
            state = if (settings.automationEnabled) HealthState.OK else HealthState.WARNING,
            detail = if (settings.automationEnabled) {
                "Active • Daily at %02d:%02d".format(settings.preferredUploadHour, settings.preferredUploadMinute)
            } else {
                "Paused — tap Orb on Home to enable"
            },
            whyIssue = "Daily automatic WorkManager schedule is currently turned off.",
            howToFix = "Go to Home tab, pick your preferred time, and tap the glowing Liquid Orb.",
            fixLabel = "Open Home",
            fixTarget = FixActionTarget.OPEN_HOME_SCHEDULER,
        )

        return checks
    }

    fun diagnoseErrors(logs: List<PipelineLogEntity>): List<ErrorDiagnosticItem> {
        return logs
            .filter { it.level == "ERROR" || it.level == "WARN" }
            .take(25)
            .map { log ->
                val lower = log.message.lowercase()
                val (cause, fix, label, target) = when {
                    "offline" in lower || "unreachable" in lower || "failed to connect" in lower || "econnrefused" in lower ->
                        Quad(
                            "Termux local AI server (orchestrator.py) is not running or blocked.",
                            "Open Termux, run `python ~/mr_youtube_auto/orchestrator.py`, and verify port 8787 matches Setup.",
                            "Termux Guide",
                            FixActionTarget.OPEN_TERMUX_GUIDE,
                        )
                    "oauth" in lower || "token" in lower || "401" in lower || "redirect_uri" in lower || "client_secret" in lower ->
                        Quad(
                            "YouTube OAuth 2.0 credentials are missing, expired, or misconfigured.",
                            "Re-import client_secret.json in Setup, ensure your Gmail is listed as a Test User, and reconnect YouTube.",
                            "Fix OAuth",
                            FixActionTarget.OPEN_SETUP_OAUTH,
                        )
                    "storage" in lower || "space" in lower || "enospc" in lower ->
                        Quad(
                            "Insufficient free disk space to store models or render MP4.",
                            "Free at least 7 GB of storage on your phone and retry.",
                            "Check Models",
                            FixActionTarget.OPEN_MODELS,
                        )
                    "json" in lower || "schema" in lower || "title must be" in lower || "scene_prompts" in lower ->
                        Quad(
                            "Qwen 2.5 3B output did not match the strict JSON schema.",
                            "Retry the run or test your prompt inside Pipeline → JSON Schema Validator.",
                            "Open Pipeline",
                            FixActionTarget.OPEN_PIPELINE,
                        )
                    "niche" in lower ->
                        Quad(
                            "Channel niche and visual style were not configured yet.",
                            "Select a preset or define your custom niche on the Home tab.",
                            "Set Niche",
                            FixActionTarget.OPEN_NICHE,
                        )
                    "llama" in lower || "whisper" in lower || "piper" in lower || "sd-cli" in lower || "stable-diffusion" in lower || "missing" in lower ->
                        Quad(
                            "Required local model file or compiled Termux binary is missing.",
                            "Download the missing model in Models tab and re-run setup.sh inside Termux.",
                            "Open Models",
                            FixActionTarget.OPEN_MODELS,
                        )
                    "ffmpeg" in lower || "yt-dlp" in lower ->
                        Quad(
                            "CLI media/research tool is missing or failed to process the file.",
                            "Run `pkg install -y ffmpeg && pip install -U yt-dlp` inside Termux.",
                            "Termux Guide",
                            FixActionTarget.OPEN_TERMUX_GUIDE,
                        )
                    "http 403" in lower || "quota" in lower ->
                        Quad(
                            "YouTube Data API v3 rejected the call (quota exceeded or API disabled).",
                            "Check Google Cloud Console → APIs & Services → YouTube Data API v3 is enabled and quota isn't exhausted.",
                            "OAuth Info",
                            FixActionTarget.OPEN_SETUP_OAUTH,
                        )
                    else ->
                        Quad(
                            "Stage encountered an unexpected runtime error during execution.",
                            "Inspect the exact message below, confirm Termux bridge is online, and retry from Pipeline.",
                            "Open Pipeline",
                            FixActionTarget.OPEN_PIPELINE,
                        )
                }
                ErrorDiagnosticItem(
                    id = log.id,
                    stage = log.stage,
                    level = log.level,
                    timestampMillis = log.timestampMillis,
                    rawMessage = log.message,
                    rootCause = cause,
                    howToFix = fix,
                    fixLabel = label,
                    fixTarget = target,
                )
            }
    }

    fun buildArtifacts(
        activeStage: PipelineStage,
        isRunning: Boolean,
        latestVideo: VideoRecordEntity?,
        bridgeActiveModel: String,
        checkpointStageName: String = "",
        bridgeSubDetail: String = "",
    ): List<PipelineArtifactStatus> {
        val currentOrder = if (isRunning) activeStage.order else 0
        val ckptOrder = runCatching { PipelineStage.valueOf(checkpointStageName).order }.getOrDefault(0)
        val hasCompletedVideo = latestVideo != null && ckptOrder == 0
        val specs = listOf(
            Triple(1, "Trending Research Data", "yt-dlp + Room SQLite"),
            Triple(2, "Script & SEO JSON", "Qwen 2.5 3B GGUF (~2.35 GB RAM)"),
            Triple(3, "Narration Audio (.wav)", "Piper TTS ONNX (~320 MB RAM)"),
            Triple(4, "Auto-Captions (.srt)", "whisper.cpp tiny (~390 MB RAM)"),
            Triple(5, "6–8 Scene Images & Thumbnail", "SD 1.5 Q4 + Canvas (~2.6 GB RAM)"),
            Triple(6, "Final 1080×1920 MP4 Video", "FFmpeg xfade + grain + loudnorm"),
            Triple(7, "YouTube Upload & Schedule", "Data API v3 OAuth 2.0"),
        )
        return specs.map { (order, name, res) ->
            val completed = when {
                isRunning -> currentOrder > order
                ckptOrder > 0 -> order <= ckptOrder
                hasCompletedVideo -> if (order == 7) !latestVideo!!.videoId.startsWith("local_") else true
                else -> false
            }
            val inProg = isRunning && currentOrder == order
            val remaining = !completed && !inProg
            val detail = when {
                inProg && bridgeSubDetail.isNotBlank() && bridgeSubDetail != "Ready" -> bridgeSubDetail
                inProg -> "Active now (Model: $bridgeActiveModel)"
                ckptOrder > 0 && completed -> "Saved in checkpoint (ready to resume)"
                completed && order == 7 && latestVideo != null -> "Uploaded: ${latestVideo.videoId}"
                completed && order == 6 && latestVideo != null -> "Saved: ${latestVideo.localVideoPath.substringAfterLast('/').ifBlank { "short_final.mp4" }}"
                completed && order == 2 && latestVideo != null -> latestVideo.title.take(42)
                completed -> "Completed in latest run"
                order == 7 && hasCompletedVideo && latestVideo!!.videoId.startsWith("local_") -> "Pending YouTube OAuth connection"
                else -> "Waiting in queue"
            }
            PipelineArtifactStatus(
                stepOrder = order,
                name = name,
                resourceUsed = res,
                stateLabel = when {
                    inProg -> "RUNNING"
                    completed -> "DONE"
                    else -> "REMAINING"
                },
                completed = completed,
                inProgress = inProg,
                remaining = remaining,
                detail = detail,
            )
        }
    }

    private data class Quad(val a: String, val b: String, val c: String, val d: FixActionTarget)
}
