package com.example

import com.example.data.engine.DailyAutomationWorker
import com.example.data.engine.FixActionTarget
import com.example.data.engine.HealthState
import com.example.data.engine.LiveDiagnosticsEngine
import com.example.data.engine.LiveTelemetrySnapshot
import com.example.data.engine.TermuxAutomationManager
import com.example.data.local.ModelAssetEntity
import com.example.data.local.ModelStatus
import com.example.data.local.PipelineLogEntity
import com.example.data.local.PipelineStage
import com.example.data.local.VideoRecordEntity
import com.example.data.model.VideoScriptValidator
import com.example.data.network.BridgeHealthStatus
import com.example.data.network.YouTubeOAuthManager
import com.example.data.preferences.AutomationSettings
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLogicTest {

    private val oauthManager = YouTubeOAuthManager(OkHttpClient())

    @Test
    fun videoScriptValidator_acceptsValidJsonAndStripsMarkdownFences() {
        val sample = VideoScriptValidator.sampleSchemaTemplate("Tech & AI News", "Futuristic Neon")
        val fenced = "```json\n${VideoScriptValidator.toPrettyJson(sample)}\n```"

        val result = VideoScriptValidator.parseAndValidate(fenced)
        assertTrue(result.isSuccess)
        assertEquals(sample.title, result.getOrThrow().title)
        assertEquals(6, result.getOrThrow().scenePrompts.size)
    }

    @Test
    fun videoScriptValidator_rejectsLongTitleHashtagsInTagsAndTooFewScenes() {
        val base = VideoScriptValidator.sampleSchemaTemplate()

        val longTitle = base.copy(title = "A".repeat(71))
        assertTrue(VideoScriptValidator.parseAndValidate(VideoScriptValidator.toPrettyJson(longTitle)).isFailure)

        val badTags = base.copy(tags = "science, #shorts, facts")
        assertTrue(VideoScriptValidator.parseAndValidate(VideoScriptValidator.toPrettyJson(badTags)).isFailure)

        val tooFewScenes = base.copy(scenePrompts = base.scenePrompts.take(4))
        assertTrue(VideoScriptValidator.parseAndValidate(VideoScriptValidator.toPrettyJson(tooFewScenes)).isFailure)
    }

    @Test
    fun oauthManager_parsesInstalledAndWebClientSecretJson() {
        val installedJson = """
            {"installed":{"client_id":"123.apps.googleusercontent.com","client_secret":"sec","redirect_uris":["http://localhost"]}}
        """.trimIndent()
        val installed = oauthManager.parseClientSecretJson(installedJson).getOrThrow()
        assertEquals("installed", installed.clientType)
        assertEquals("http://localhost:8787/oauth2callback", installed.redirectUri)

        val webJson = """
            {"web":{"client_id":"456.apps.googleusercontent.com","client_secret":"wsec","redirect_uris":["https://example.com/cb"]}}
        """.trimIndent()
        val web = oauthManager.parseClientSecretJson(webJson).getOrThrow()
        assertEquals("web", web.clientType)
        assertEquals("https://example.com/cb", web.redirectUri)
    }

    @Test
    fun oauthManager_validatesCodeStateAndError() {
        val validUrl = "http://localhost:8787/oauth2callback?code=abc123&state=xyz789"
        val extracted = oauthManager.validateAndExtractCode(validUrl, "xyz789")
        assertTrue(extracted.isSuccess)
        assertEquals("abc123", extracted.getOrThrow())

        val mismatch = oauthManager.validateAndExtractCode(validUrl, "wrong_state")
        assertTrue(mismatch.isFailure)
        assertTrue(mismatch.exceptionOrNull()?.message.orEmpty().contains("state mismatch", ignoreCase = true))

        val declinedUrl = "http://localhost:8787/oauth2callback?error=access_denied&state=xyz789"
        val declined = oauthManager.validateAndExtractCode(declinedUrl, "xyz789")
        assertTrue(declined.isFailure)
        assertTrue(declined.exceptionOrNull()?.message.orEmpty().contains("access_denied"))
    }

    @Test
    fun liveDiagnostics_distinguishesTermuxVsAppStorageAndHindiRequirement() {
        val settings = AutomationSettings(
            nicheConfigured = true,
            contentNiche = "Science & Space",
            visualStyle = "3D Render",
            languageMode = "HINDI",
            engineMode = com.example.data.preferences.EngineMode.TERMUX.name,
            youtubeConnected = true,
            oauthAccessToken = "token",
            youtubeChannelTitle = "Test Channel",
            automationEnabled = true,
        )
        val models = listOf(
            ModelAssetEntity(
                id = "qwen_2_5_3b_q4",
                name = "Qwen",
                category = "LLM",
                repoUrl = "https://example.com/repo",
                downloadUrl = "https://example.com/qwen",
                fileName = "qwen.gguf",
                sizeBytes = 1000L,
                downloadedBytes = 1000L,
                status = ModelStatus.VERIFIED.name,
                ramFootprintMb = 2350,
                description = "Qwen test model",
            ),
        )
        val bridge = BridgeHealthStatus(
            online = true,
            qwenReady = false,
            piperReady = true,
            piperHiReady = false,
            whisperReady = true,
            sdReady = true,
            ffmpegReady = true,
            ytdlpReady = true,
        )
        val telemetry = LiveTelemetrySnapshot(
            networkOnline = true,
            networkType = "Wi-Fi",
            deviceRamTotalMb = 8000,
            deviceRamAvailMb = 4000,
            deviceRamUsedMb = 4000,
            deviceRamPercent = 0.5f,
            bridgeLatencyMs = 12L,
        )

        val checks = LiveDiagnosticsEngine.evaluateChecks(
            settings = settings,
            models = models,
            bridge = bridge,
            telemetry = telemetry,
            freeStorageBytes = 12L * 1024L * 1024L * 1024L,
        )

        val qwenCheck = checks.first { it.id == "qwen" }
        assertEquals(HealthState.WARNING, qwenCheck.state)
        assertTrue(qwenCheck.detail.contains("sync to Termux", ignoreCase = true))

        val piperHiCheck = checks.first { it.id == "piper_hi" }
        assertEquals(HealthState.WARNING, piperHiCheck.state)
        assertTrue(piperHiCheck.required)
    }

    @Test
    fun liveDiagnostics_diagnosesErrorsAndCheckpointArtifacts() {
        val logs = listOf(
            PipelineLogEntity(id = 1L, runId = "run_1", stage = "UPLOAD", level = "ERROR", message = "HTTP 401 oauth token expired"),
            PipelineLogEntity(id = 2L, runId = "run_1", stage = "SCRIPT", level = "INFO", message = "Ignored info entry"),
        )
        val diagnostics = LiveDiagnosticsEngine.diagnoseErrors(logs)
        assertEquals(1, diagnostics.size)
        assertEquals(FixActionTarget.OPEN_SETUP_OAUTH, diagnostics.first().fixTarget)

        val artifacts = LiveDiagnosticsEngine.buildArtifacts(
            activeStage = PipelineStage.IDLE,
            isRunning = false,
            latestVideo = null,
            bridgeActiveModel = "None",
            checkpointStageName = PipelineStage.CAPTIONS.name,
            bridgeSubDetail = "",
        )
        assertEquals(7, artifacts.size)
        assertTrue(artifacts.take(4).all { it.completed })
        assertTrue(artifacts.drop(4).all { it.remaining })
        assertFalse(artifacts.any { it.inProgress })
        assertTrue(artifacts.first().detail.contains("checkpoint", ignoreCase = true))

        val localVideo = VideoRecordEntity(
            videoId = "local_123",
            title = "Local Render",
            scriptSummary = "Summary",
            narrationScript = "Full narration",
            description = "Desc",
            tags = "a,b",
            hashtags = "#a",
            thumbnailPrompt = "thumb prompt",
            scenePromptsJson = "[]",
            uploadStatus = "RENDERED_LOCAL",
            localVideoPath = "/tmp/short.mp4",
            localThumbnailPath = "/tmp/thumb.jpg",
        )
        val localArtifacts = LiveDiagnosticsEngine.buildArtifacts(
            activeStage = PipelineStage.IDLE,
            isRunning = false,
            latestVideo = localVideo,
            bridgeActiveModel = "None",
        )
        assertTrue(localArtifacts.last().remaining)
        assertTrue(localArtifacts.last().detail.contains("Pending YouTube OAuth", ignoreCase = true))
    }

    @Test
    fun computeNextRunMillis_alwaysReturnsFutureTimestamp() {
        val now = System.currentTimeMillis()
        val next = DailyAutomationWorker.computeNextRunMillis(hour = 18, minute = 30)
        assertTrue("Expected future timestamp, got $next <= $now", next > now)
    }

    @Test
    fun termuxAutomation_buildsSafeBase64BootstrapCommands() {
        val full = TermuxAutomationManager.buildFullSetupBootstrapCommand()
        assertTrue(full.contains("base64 -d > \"\$BASE/setup.sh\""))
        assertTrue(full.contains("base64 -d > \"\$BASE/orchestrator.py\""))
        assertTrue(full.contains("--start-bridge"))
        assertFalse(full.contains("pkill -f"))

        val start = TermuxAutomationManager.buildStartBridgeBootstrapCommand()
        assertTrue(start.contains("base64 -d > \"\$BASE/orchestrator.py\""))
        assertTrue(start.contains("bridge.pid"))
        assertTrue(start.contains("nohup python3"))
        assertFalse(start.contains("pkill -f"))
        assertFalse("Bash syntax error '& &&' must never appear", start.contains("& &&"))

        assertTrue(TermuxAutomationManager.ONE_TIME_UNLOCK_COMMAND.contains("allow-external-apps = true"))
        assertTrue(TermuxAutomationManager.ONE_TIME_UNLOCK_COMMAND.contains("termux-reload-settings"))
    }

    @Test
    fun nativeEngine_generatesValidatedScriptsAndSyncedSrt() {
        val scriptEn = com.example.data.engine.NativeScriptAndCaptions.buildNativeScript(
            niche = "Science & Space",
            visualStyle = "Cinematic Realistic",
            customInstructions = "Keep tone curious",
            languageMode = "ENGLISH",
            trendingTitles = listOf("James Webb Just Found Something Impossible #shorts"),
            lastVideoTitle = "Black Hole Mystery",
            lastVideoViews = 6500L,
            partTwoThreshold = 5000L,
        )
        assertTrue(scriptEn.isPartTwo)
        assertTrue(VideoScriptValidator.parseAndValidate(VideoScriptValidator.toPrettyJson(scriptEn)).isSuccess)

        val scriptHi = com.example.data.engine.NativeScriptAndCaptions.buildNativeScript(
            niche = "Horror Stories",
            visualStyle = "Dark Moody",
            customInstructions = "",
            languageMode = "HINDI",
            trendingTitles = emptyList(),
            lastVideoTitle = "",
            lastVideoViews = 0L,
            partTwoThreshold = 5000L,
        )
        assertFalse(scriptHi.isPartTwo)
        assertTrue(VideoScriptValidator.parseAndValidate(VideoScriptValidator.toPrettyJson(scriptHi)).isSuccess)

        val cues = com.example.data.engine.NativeScriptAndCaptions.buildSubtitleCues(scriptEn.narrationScript, 15_000L)
        assertTrue(cues.isNotEmpty())
        val srt = com.example.data.engine.NativeScriptAndCaptions.formatSrt(cues)
        assertTrue(srt.contains("00:00:00,000 -->"))
    }

    @Test
    fun liveDiagnostics_marksEngineOkInHybridAutoWhenTermuxOffline() {
        val settings = AutomationSettings(
            nicheConfigured = true,
            contentNiche = "Science & Space",
            engineMode = com.example.data.preferences.EngineMode.AUTO.name,
            youtubeConnected = true,
            oauthAccessToken = "token",
        )
        val checks = LiveDiagnosticsEngine.evaluateChecks(
            settings = settings,
            models = emptyList(),
            bridge = BridgeHealthStatus(online = false, error = "Unreachable"),
            telemetry = LiveTelemetrySnapshot(networkOnline = true, networkType = "Wi-Fi", deviceRamTotalMb = 8000, deviceRamAvailMb = 4000),
            freeStorageBytes = 20L * 1024L * 1024L * 1024L,
        )
        assertEquals(HealthState.OK, checks.first { it.id == "bridge" }.state)
        assertEquals(HealthState.OK, checks.first { it.id == "cli_tools" }.state)
        assertEquals(HealthState.OPTIONAL_MISSING, checks.first { it.id == "qwen" }.state)
        assertEquals(HealthState.OPTIONAL_MISSING, checks.first { it.id == "sd15" }.state)
    }

    @Test
    fun liveDiagnostics_distinguishesTermuxModeExplicitly() {
        val settings = AutomationSettings(
            nicheConfigured = true,
            contentNiche = "Science & Space",
            engineMode = com.example.data.preferences.EngineMode.TERMUX.name,
            languageMode = "HINDI",
        )
        val checks = LiveDiagnosticsEngine.evaluateChecks(
            settings = settings,
            models = emptyList(),
            bridge = BridgeHealthStatus(online = false, error = "Offline"),
            telemetry = LiveTelemetrySnapshot(networkOnline = true, networkType = "Wi-Fi", deviceRamTotalMb = 8000, deviceRamAvailMb = 4000),
            freeStorageBytes = 20L * 1024L * 1024L * 1024L,
        )
        assertEquals(HealthState.ERROR, checks.first { it.id == "bridge" }.state)
        assertEquals(HealthState.WARNING, checks.first { it.id == "piper_hi" }.state)
    }

    @Test
    fun termuxConsoleBus_diagnosesRootCausesAccurately() {
        val extApps = com.example.data.engine.TermuxConsoleBus.diagnoseFailure(
            exitCode = 1,
            stdout = "",
            stderr = "Please set allow-external-apps = true in termux.properties",
            errCode = 1,
            errMsg = "Permission denied: allow-external-apps",
        )
        assertTrue(extApps.title.contains("external app", ignoreCase = true))
        assertTrue(extApps.fix.contains("Unlock", ignoreCase = true))

        val lock = com.example.data.engine.TermuxConsoleBus.diagnoseFailure(
            exitCode = 100,
            stdout = "Waiting for cache lock: Could not get lock /var/lib/dpkg/lock-frontend",
            stderr = "",
            errCode = 0,
            errMsg = "",
        )
        assertTrue(lock.title.contains("lock", ignoreCase = true))

        val syntax = com.example.data.engine.TermuxConsoleBus.diagnoseFailure(
            exitCode = 2,
            stdout = "",
            stderr = "bash: syntax error near unexpected token `&&'",
            errCode = -1,
            errMsg = "",
        )
        assertTrue(syntax.title.contains("syntax error", ignoreCase = true))

        val storage = com.example.data.engine.TermuxConsoleBus.diagnoseFailure(
            exitCode = 1,
            stdout = "",
            stderr = "No space left on device",
            errCode = 0,
            errMsg = "",
        )
        assertTrue(storage.title.contains("storage", ignoreCase = true))

        val oom = com.example.data.engine.TermuxConsoleBus.diagnoseFailure(
            exitCode = 137,
            stdout = "",
            stderr = "g++: fatal error: Killed signal terminated program cc1plus",
            errCode = 0,
            errMsg = "",
        )
        assertTrue(oom.title.contains("RAM", ignoreCase = true))

        val webp = com.example.data.engine.TermuxConsoleBus.diagnoseFailure(
            exitCode = 1,
            stdout = "",
            stderr = "CMake Error at third_party/libwebp/CMakeLists.txt: No SOURCES given to target: cpufeatures-webp",
            errCode = 0,
            errMsg = "",
        )
        assertTrue(webp.title.contains("libwebp", ignoreCase = true))
        assertTrue(webp.fix.contains("SD_USE_SYSTEM_WEBP=ON"))
    }

    @Test
    fun termuxConsoleBus_buildsCompleteBugReport() {
        val console = com.example.data.engine.TermuxConsoleState(
            lines = listOf("[19:00:00] START: Running setup.sh", "[19:00:04] [2/7] Installing dependencies"),
            lastExitCode = 2,
            lastErrCode = -1,
            lastErrMsg = "bash failed",
            lastRawStderr = "syntax error near unexpected token `&&'",
            currentStepIndex = 2,
            lastStepLabel = "Installing dependencies",
            runStatus = "FAILED",
            detectedIssueTitle = "Shell command syntax error (EXIT 2)",
            detectedIssueFix = "Update app build",
        )
        val report = com.example.data.engine.TermuxConsoleBus.buildBugReport(
            settings = AutomationSettings(engineMode = com.example.data.preferences.EngineMode.AUTO.name),
            readiness = com.example.data.engine.TermuxReadiness(installed = true, runCommandPermissionGranted = true),
            bridgeOnline = false,
            bridgeError = "Connection refused",
            freeStorageLabel = "44 GB",
            ramUsedMb = 3200,
            ramTotalMb = 8000,
            recentLogs = listOf(
                PipelineLogEntity(id = 1L, runId = "r1", stage = "SETUP", level = "ERROR", message = "Bridge offline"),
            ),
            console = console,
        )
        assertTrue(report.contains("Mr YouTube Auto — Diagnostics & Bug Report"))
        assertTrue(report.contains("Engine Mode: AUTO"))
        assertTrue(report.contains("Run Status: FAILED | Step: 2/7"))
        assertTrue(report.contains("Detected Root Cause: Shell command syntax error (EXIT 2)"))
        assertTrue(report.contains("syntax error near unexpected token"))
        assertTrue(report.contains("Bridge offline"))
    }
}
