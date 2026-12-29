package com.example.data.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.local.PipelineLogEntity
import com.example.data.preferences.AutomationSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TermuxFailureDiagnosis(
    val title: String,
    val fix: String,
)

data class TermuxConsoleState(
    val lines: List<String> = emptyList(),
    val lastExitCode: Int? = null,
    val lastErrCode: Int = 0,
    val lastErrMsg: String = "",
    val lastRawStdout: String = "",
    val lastRawStderr: String = "",
    val currentStepIndex: Int = 0,
    val lastStepLabel: String = "",
    val runStatus: String = "IDLE", // IDLE, RUNNING, SUCCESS, FAILED
    val blockedByExternalApps: Boolean = false,
    val detectedIssueTitle: String = "",
    val detectedIssueFix: String = "",
    val lastUpdatedMillis: Long = 0L,
)

/**
 * In-memory reactive console stream & diagnostics tracker fed by Termux's RUN_COMMAND
 * PendingIntent callbacks and Mr YouTube Auto's built-in orchestration steps.
 */
object TermuxConsoleBus {
    private const val MAX_LINES = 120
    private val STEP_REGEX = Regex("\\[([1-7])/7]\\s*([^\\n]{1,64})")

    private val _state = MutableStateFlow(TermuxConsoleState())
    val state: StateFlow<TermuxConsoleState> = _state.asStateFlow()

    fun markRunStarted(stepLabel: String = "Launching Termux runner...") {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val current = _state.value
        _state.value = current.copy(
            lines = (current.lines + "[$ts] START: $stepLabel").takeLast(MAX_LINES),
            runStatus = "RUNNING",
            currentStepIndex = 0,
            lastStepLabel = stepLabel,
            detectedIssueTitle = "",
            detectedIssueFix = "",
            blockedByExternalApps = false,
            lastExitCode = null,
            lastErrCode = 0,
            lastErrMsg = "",
            lastUpdatedMillis = System.currentTimeMillis(),
        )
    }

    fun append(line: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = "[$ts] $line"
        val current = _state.value
        val stepMatch = STEP_REGEX.find(line)
        _state.value = current.copy(
            lines = (current.lines + entry).takeLast(MAX_LINES),
            currentStepIndex = stepMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: current.currentStepIndex,
            lastStepLabel = stepMatch?.groupValues?.getOrNull(2)?.trim() ?: current.lastStepLabel,
            lastUpdatedMillis = System.currentTimeMillis(),
        )
    }

    fun clear() {
        _state.value = TermuxConsoleState()
    }

    fun reportResult(exitCode: Int, stdout: String, stderr: String, errCode: Int, errMsg: String) {
        val combined = "$errMsg\n$stdout\n$stderr"
        val blocked = errMsg.contains("allow-external-apps", ignoreCase = true) ||
            stderr.contains("allow-external-apps", ignoreCase = true)
        val ok = exitCode == 0 && errCode <= 0

        val stepMatches = STEP_REGEX.findAll(stdout).toList()
        val lastStep = stepMatches.lastOrNull()
        val parsedStepIdx = lastStep?.groupValues?.getOrNull(1)?.toIntOrNull() ?: _state.value.currentStepIndex
        val parsedStepLabel = lastStep?.groupValues?.getOrNull(2)?.trim().orEmpty().ifBlank { _state.value.lastStepLabel }

        val diagnosis = if (ok) null else diagnoseFailure(exitCode, stdout, stderr, errCode, errMsg)

        val newLines = mutableListOf<String>()
        if (errMsg.isNotBlank()) newLines += "TERMUX ERR ($errCode): $errMsg"
        stdout.lineSequence().map { it.trimEnd() }.filter { it.isNotBlank() }.toList().takeLast(24).forEach {
            newLines += "OUT: $it"
        }
        stderr.lineSequence().map { it.trimEnd() }.filter { it.isNotBlank() }.toList().takeLast(18).forEach {
            newLines += "ERR: $it"
        }
        newLines += if (ok) {
            "EXIT 0 — Step finished cleanly"
        } else {
            "EXIT $exitCode (err=$errCode) — ${diagnosis?.title ?: "Failed"}"
        }

        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val stamped = newLines.map { "[$ts] $it" }
        val current = _state.value
        _state.value = current.copy(
            lines = (current.lines + stamped).takeLast(MAX_LINES),
            lastExitCode = exitCode,
            lastErrCode = errCode,
            lastErrMsg = errMsg,
            lastRawStdout = stdout.takeLast(6_000),
            lastRawStderr = stderr.takeLast(6_000),
            currentStepIndex = if (ok && parsedStepIdx == 0) 7 else parsedStepIdx,
            lastStepLabel = if (ok) "Completed cleanly" else parsedStepLabel,
            runStatus = if (ok) "SUCCESS" else "FAILED",
            blockedByExternalApps = blocked || current.blockedByExternalApps,
            detectedIssueTitle = diagnosis?.title.orEmpty(),
            detectedIssueFix = diagnosis?.fix.orEmpty(),
            lastUpdatedMillis = System.currentTimeMillis(),
        )
    }

    fun clearBlockedFlag() {
        _state.value = _state.value.copy(blockedByExternalApps = false)
    }

    /**
     * Pure root-cause classifier turning raw Termux failure logs into plain-language guidance.
     */
    fun diagnoseFailure(
        exitCode: Int,
        stdout: String,
        stderr: String,
        errCode: Int,
        errMsg: String,
    ): TermuxFailureDiagnosis {
        // Ignore banner line "[2/7] Installing Termux dependencies (...)" when checking compiler failures
        val filteredStdout = stdout.lineSequence()
            .filterNot { it.contains("[2/7] Installing Termux") }
            .joinToString("\n")
        val hay = "$errMsg\n$filteredStdout\n$stderr".lowercase(Locale.US)
        val missingPkgMatch = Regex("unable to locate package\\s+([a-z0-9._+-]+)").find(hay)
        return when {
            "allow-external-apps" in hay -> TermuxFailureDiagnosis(
                title = "Termux blocked external app commands",
                fix = "Open Termux once, paste the 1-time Unlock command (allow-external-apps = true), press Enter, then tap RUN again.",
            )
            "lock-frontend" in hay || "could not get lock" in hay || "dpkg/apt is locked" in hay -> TermuxFailureDiagnosis(
                title = "Termux apt/dpkg lock collision",
                fix = "Close extra Termux sessions (or press Ctrl+C), run: pkill -x apt; pkill -x dpkg; dpkg --configure -a — then tap RUN once.",
            )
            missingPkgMatch != null || "has no installation candidate" in hay -> {
                val pkgName = missingPkgMatch?.groupValues?.getOrNull(1).orEmpty().ifBlank { "optional package" }
                TermuxFailureDiagnosis(
                    title = "Termux mirror missing '$pkgName' (EXIT 100)",
                    fix = "Tap RUN Automatic Setup again — updated setup.sh skips unavailable optional packages like $pkgName automatically, or enable Auto-Self-Heal / Hybrid Auto.",
                )
            }
            exitCode == 2 && ("syntax error" in hay || "unexpected token" in hay || "&&" in hay) -> TermuxFailureDiagnosis(
                title = "Shell command syntax error (EXIT 2)",
                fix = "Update/reinstall the latest Mr YouTube Auto build where '& &&' is fixed, or switch to Hybrid Auto / Inbuilt Only mode.",
            )
            "not enough free space" in hay || "no space left on device" in hay -> TermuxFailureDiagnosis(
                title = "Not enough device storage",
                fix = "Free at least 7 GB on your phone, or use Hybrid Auto / Inbuilt Only mode (needs zero large model files).",
            )
            "temporary failure resolving" in hay || "failed to fetch" in hay || "could not resolve host" in hay || "network is unreachable" in hay -> TermuxFailureDiagnosis(
                title = "Network or Termux mirror unreachable",
                fix = "Check internet, then run 'termux-change-repo' once in Termux to pick a faster mirror.",
            )
            "fatal error: killed" in hay || "cannot allocate memory" in hay || "out of memory" in hay -> TermuxFailureDiagnosis(
                title = "Out of RAM during C++ build",
                fix = "Close background apps and try again, or use Inbuilt Only mode (zero C++ compilation required).",
            )
            "setup is already running" in hay -> TermuxFailureDiagnosis(
                title = "Setup already running in Termux",
                fix = "Switch to the open Termux session and let it finish instead of tapping RUN twice.",
            )
            "cpufeatures-webp" in hay || "cpu-features.c" in hay -> TermuxFailureDiagnosis(
                title = "stable-diffusion.cpp missing Termux libwebp flag",
                fix = "Tap RUN Automatic Setup again (updated setup.sh uses SD_USE_SYSTEM_WEBP=ON or disables WebP safely).",
            )
            "no rule to make target" in hay && "sd" in hay -> TermuxFailureDiagnosis(
                title = "stable-diffusion.cpp renamed target to 'sd-cli'",
                fix = "Tap RUN Update / Verify Setup once — updated setup.sh builds target 'sd-cli' automatically.",
            )
            "cmake" in hay || "clang" in hay || "make[" in hay -> TermuxFailureDiagnosis(
                title = "Native build error (cmake/clang)",
                fix = "Export the Bug Report below to see the exact failing compiler line, or switch to Inbuilt Only mode.",
            )
            "pip" in hay && "error" in hay -> TermuxFailureDiagnosis(
                title = "Python package install error",
                fix = "Check internet & run 'pip install yt-dlp pillow requests' in Termux, or stay on Hybrid Auto mode.",
            )
            exitCode == 2 -> TermuxFailureDiagnosis(
                title = "Termux command exited with code 2",
                fix = "Export the Bug Report below to inspect stderr, or use Hybrid Auto / Inbuilt Only mode (zero Termux needed).",
            )
            else -> TermuxFailureDiagnosis(
                title = "Termux setup failed (exit=$exitCode, err=$errCode)",
                fix = "Tap 'Save Report' or 'Copy Report' below to inspect the exact failing step and error output.",
            )
        }
    }

    /**
     * Generates a complete plain-text diagnostic report suitable for sharing/debugging.
     */
    fun buildBugReport(
        settings: AutomationSettings,
        readiness: TermuxReadiness,
        bridgeOnline: Boolean,
        bridgeError: String?,
        freeStorageLabel: String,
        ramUsedMb: Int,
        ramTotalMb: Int,
        recentLogs: List<PipelineLogEntity>,
        console: TermuxConsoleState = _state.value,
    ): String = buildString {
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
        appendLine("==================================================")
        appendLine("  Mr YouTube Auto — Diagnostics & Bug Report")
        appendLine("==================================================")
        appendLine("Generated: $now")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
        appendLine("RAM: ${ramUsedMb} MB used / ${ramTotalMb} MB total")
        appendLine("Free Storage: $freeStorageLabel")
        appendLine()
        appendLine("--- App & Engine State ---")
        appendLine("Engine Mode: ${settings.engineMode}")
        appendLine("Niche Configured: ${settings.nicheConfigured} (${settings.contentNiche} / ${settings.visualStyle})")
        appendLine("Language Mode: ${settings.languageMode}")
        appendLine("YouTube OAuth Connected: ${settings.youtubeConnected} (${settings.youtubeChannelTitle})")
        appendLine("Bridge URL: ${settings.termuxBridgeUrl} | Online: $bridgeOnline | Error: ${bridgeError.orEmpty()}")
        appendLine()
        appendLine("--- Termux Runner Tracker ---")
        appendLine("Termux Installed: ${readiness.installed}")
        appendLine("RUN_COMMAND Permission: ${readiness.runCommandPermissionGranted}")
        appendLine("Run Status: ${console.runStatus} | Step: ${console.currentStepIndex}/7 (${console.lastStepLabel})")
        appendLine("Last Exit Code: ${console.lastExitCode ?: "none"} | ErrCode: ${console.lastErrCode} | ErrMsg: ${console.lastErrMsg}")
        if (console.detectedIssueTitle.isNotBlank()) {
            appendLine("Detected Root Cause: ${console.detectedIssueTitle}")
            appendLine("Suggested Fix: ${console.detectedIssueFix}")
        }
        appendLine()
        appendLine("--- Termux Console Output ---")
        if (console.lines.isEmpty()) appendLine("(empty)")
        else console.lines.forEach { appendLine(it) }
        if (console.lastRawStderr.isNotBlank()) {
            appendLine()
            appendLine("--- Raw Termux Stderr ---")
            appendLine(console.lastRawStderr)
        }
        appendLine()
        appendLine("--- Recent App Pipeline Logs (last 25) ---")
        if (recentLogs.isEmpty()) appendLine("(none)")
        else recentLogs.take(25).forEach { log ->
            val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(log.timestampMillis))
            appendLine("[$t] [${log.level}] [${log.stage}] ${log.message}")
        }
        appendLine("==================================================")
    }
}

/**
 * Receives real execution results (`stdout`, `stderr`, `exitCode`, `errmsg`) returned by
 * Termux's `com.termux.app.RunCommandService` via `RUN_COMMAND_PENDING_INTENT`.
 */
class TermuxResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val bundle = intent.getBundleExtra("result") ?: return
        val stdout = bundle.getString("stdout").orEmpty()
        val stderr = bundle.getString("stderr").orEmpty()
        val exitCode = bundle.getInt("exitCode", -1)
        val errCode = bundle.getInt("err", 0)
        val errMsg = bundle.getString("errmsg").orEmpty()
        TermuxConsoleBus.reportResult(
            exitCode = exitCode,
            stdout = stdout,
            stderr = stderr,
            errCode = errCode,
            errMsg = errMsg,
        )
    }
}
