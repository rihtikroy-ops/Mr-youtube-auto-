package com.example.data.engine

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import androidx.core.content.ContextCompat

data class TermuxReadiness(
    val installed: Boolean,
    val runCommandPermissionGranted: Boolean,
)

sealed interface TermuxLaunchResult {
    data class Launched(val message: String) : TermuxLaunchResult
    data object NotInstalled : TermuxLaunchResult
    data object PermissionMissing : TermuxLaunchResult
    data class BlockedOrFailed(val reason: String) : TermuxLaunchResult
}

/**
 * Automates Termux deployment and bridge startup via Termux's official
 * `com.termux.app.RunCommandService` (`RUN_COMMAND` intent).
 *
 * Key reliability guarantees:
 * - Transfers `setup.sh` and `orchestrator.py` safely as Base64 positional args (`$1`, `$2`).
 * - Stops any prior bridge via `bridge.pid` instead of `pkill -f` (avoiding self-killing `bash -c`).
 * - Attaches `RUN_COMMAND_PENDING_INTENT` so Termux reports real `stdout`, `stderr`, `exitCode`,
 *   and `errmsg` (such as `allow-external-apps` errors) straight into [TermuxConsoleBus].
 */
object TermuxAutomationManager {
    const val TERMUX_PACKAGE = "com.termux"
    const val PERMISSION_RUN_COMMAND = "com.termux.permission.RUN_COMMAND"
    private const val TERMUX_SERVICE_CLASS = "com.termux.app.RunCommandService"
    private const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"
    private const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
    private const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
    private const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
    private const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
    private const val EXTRA_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"
    private const val EXTRA_PENDING_INTENT = "com.termux.RUN_COMMAND_PENDING_INTENT"
    private const val TERMUX_BASH_PATH = "/data/data/com.termux/files/usr/bin/bash"
    private const val TERMUX_HOME = "/data/data/com.termux/files/home"
    const val FDROID_TERMUX_URL = "https://f-droid.org/packages/com.termux/"

    /**
     * One-time tiny command required only once inside F-Droid Termux because Termux disables
     * `allow-external-apps` by default for Android security.
     */
    const val ONE_TIME_UNLOCK_COMMAND =
        "mkdir -p ~/.termux && (grep -q '^allow-external-apps *= *true' ~/.termux/termux.properties 2>/dev/null || echo 'allow-external-apps = true' >> ~/.termux/termux.properties) && termux-reload-settings && echo UNLOCKED_OK"

    fun getReadiness(context: Context): TermuxReadiness {
        val installed = isTermuxInstalled(context)
        val granted = ContextCompat.checkSelfPermission(
            context,
            PERMISSION_RUN_COMMAND,
        ) == PackageManager.PERMISSION_GRANTED
        return TermuxReadiness(
            installed = installed,
            runCommandPermissionGranted = granted,
        )
    }

    fun isTermuxInstalled(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                TERMUX_PACKAGE,
                PackageManager.PackageInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        }
        true
    }.getOrDefault(false)

    private const val SETUP_LAUNCH_DEBOUNCE_MS = 4_000L
    @Volatile
    private var lastSetupDispatchMs: Long = 0L

    /**
     * Single-tap full setup: deploys latest `setup.sh` + `orchestrator.py`, runs full
     * non-interactive installer with live logs in `~/mr_youtube_auto/setup.log`, and starts
     * the bridge on `127.0.0.1:8787` automatically.
     */
    fun runFullAutoSetup(context: Context): TermuxLaunchResult {
        val readiness = getReadiness(context)
        if (!readiness.installed) {
            TermuxConsoleBus.append("Termux is not installed yet.")
            return TermuxLaunchResult.NotInstalled
        }
        if (!readiness.runCommandPermissionGranted) {
            TermuxConsoleBus.append("Missing RUN_COMMAND permission.")
            return TermuxLaunchResult.PermissionMissing
        }

        val now = System.currentTimeMillis()
        if (now - lastSetupDispatchMs < SETUP_LAUNCH_DEBOUNCE_MS) {
            val msg = "Setup was just launched — wait in Termux instead of tapping RUN twice."
            TermuxConsoleBus.append(msg)
            return TermuxLaunchResult.Launched(msg)
        }

        return runCatching {
            lastSetupDispatchMs = now
            TermuxConsoleBus.markRunStarted("Starting automated Termux setup (7 steps)...")
            TermuxConsoleBus.append("Step 1/3: Packaging setup.sh & orchestrator.py...")
            val setupB64 = readAssetBase64(context, "setup.sh")
            val orchB64 = readAssetBase64(context, "orchestrator.py")
            val script = buildFullSetupBootstrapCommand()
            val intent = buildRunCommandIntent(
                context = context,
                script = script,
                args = arrayOf(setupB64, orchB64),
                background = false,
                requestCode = 1001,
            )
            TermuxConsoleBus.append("Step 2/3: Launching automated installer inside Termux...")
            dispatchService(context, intent)
            TermuxConsoleBus.append("Step 3/3: Waiting for 127.0.0.1:8787 /health...")
            TermuxLaunchResult.Launched(
                "Auto-setup launched! Tap RUN only once and let Termux finish.",
            )
        }.getOrElse { err ->
            lastSetupDispatchMs = 0L
            val msg = err.message ?: "Termux blocked the command."
            TermuxConsoleBus.append("ERROR: $msg")
            TermuxLaunchResult.BlockedOrFailed(msg)
        }
    }

    /**
     * Deploys latest `orchestrator.py` and starts/restarts the bridge on `127.0.0.1:8787`
     * cleanly in background without killing itself.
     */
    fun autoStartBridge(context: Context): TermuxLaunchResult {
        val readiness = getReadiness(context)
        if (!readiness.installed) {
            TermuxConsoleBus.append("Termux is not installed yet.")
            return TermuxLaunchResult.NotInstalled
        }
        if (!readiness.runCommandPermissionGranted) {
            TermuxConsoleBus.append("Missing RUN_COMMAND permission.")
            return TermuxLaunchResult.PermissionMissing
        }

        return runCatching {
            TermuxConsoleBus.markRunStarted("Starting Termux bridge on 127.0.0.1:8787...")
            TermuxConsoleBus.append("Deploying latest orchestrator.py & starting bridge...")
            val orchB64 = readAssetBase64(context, "orchestrator.py")
            val script = buildStartBridgeBootstrapCommand()
            val intent = buildRunCommandIntent(
                context = context,
                script = script,
                args = arrayOf(orchB64),
                background = true,
                requestCode = 1002,
            )
            dispatchService(context, intent)
            TermuxConsoleBus.append("Bridge start dispatched! Checking http://127.0.0.1:8787 ...")
            TermuxLaunchResult.Launched(
                "Bridge start sent! Watching 127.0.0.1:8787 for ONLINE signal...",
            )
        }.getOrElse { err ->
            val msg = err.message ?: "Could not start bridge in Termux."
            TermuxConsoleBus.append("ERROR: $msg")
            TermuxLaunchResult.BlockedOrFailed(msg)
        }
    }

    /**
     * Pure helper for testing: safe shell bootstrap that decodes `setup.sh` (`$1`) and
     * `orchestrator.py` (`$2`) and runs `setup.sh --start-bridge` without self-killing.
     */
    internal fun buildFullSetupBootstrapCommand(): String = listOf(
        "set -eo pipefail",
        "BASE=\"\$HOME/mr_youtube_auto\"",
        "mkdir -p \"\$BASE/models\" \"\$BASE/output\" \"\$BASE/assets/bgm\" \"\$BASE/bin\"",
        "printf '%s' \"\$1\" | base64 -d > \"\$BASE/setup.sh\"",
        "printf '%s' \"\$2\" | base64 -d > \"\$BASE/orchestrator.py\"",
        "chmod +x \"\$BASE/setup.sh\"",
        "bash \"\$BASE/setup.sh\" --start-bridge 2>&1 | tee \"\$BASE/setup.log\"",
    ).joinToString(" && ")

    /**
     * Pure helper for testing: updates `orchestrator.py` (`$1`), stops any prior PID cleanly
     * via `bridge.pid` (never `pkill -f`), and starts the bridge detached in background.
     */
    internal fun buildStartBridgeBootstrapCommand(): String = listOf(
        "set -e",
        "BASE=\"\$HOME/mr_youtube_auto\"",
        "mkdir -p \"\$BASE/models\" \"\$BASE/output\" \"\$BASE/assets/bgm\" \"\$BASE/bin\"",
        "printf '%s' \"\$1\" | base64 -d > \"\$BASE/orchestrator.py\"",
        "if ! command -v python3 >/dev/null 2>&1; then echo 'Installing python...'; pkg install -y python; fi",
        "if [ -f \"\$BASE/bridge.pid\" ]; then OLD_PID=\"\$(cat \"\$BASE/bridge.pid\" 2>/dev/null || true)\"; if [ -n \"\$OLD_PID\" ] && [ \"\$\$\" != \"\$OLD_PID\" ]; then kill \"\$OLD_PID\" 2>/dev/null || true; sleep 0.4; fi; fi",
        "nohup python3 \"\$BASE/orchestrator.py\" > \"\$BASE/bridge.log\" 2>&1 < /dev/null & sleep 1.2 && cat \"\$BASE/bridge.log\" 2>/dev/null | tail -n 10 || true",
    ).joinToString(" && ")

    private fun buildRunCommandIntent(
        context: Context,
        script: String,
        args: Array<String>,
        background: Boolean,
        requestCode: Int,
    ): Intent {
        val argv = ArrayList<String>(args.size + 3).apply {
            add("-c")
            add(script)
            add("mryoutubeauto") // $0 placeholder
            addAll(args)
        }
        val resultIntent = Intent(context, TermuxResultReceiver::class.java)
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pendingIntent = PendingIntent.getBroadcast(context, requestCode, resultIntent, pendingFlags)

        return Intent(ACTION_RUN_COMMAND).apply {
            component = ComponentName(TERMUX_PACKAGE, TERMUX_SERVICE_CLASS)
            putExtra(EXTRA_COMMAND_PATH, TERMUX_BASH_PATH)
            putExtra(EXTRA_ARGUMENTS, argv.toTypedArray())
            putExtra(EXTRA_WORKDIR, TERMUX_HOME)
            putExtra(EXTRA_BACKGROUND, background)
            putExtra(EXTRA_SESSION_ACTION, "0")
            putExtra(EXTRA_PENDING_INTENT, pendingIntent)
        }
    }

    private fun dispatchService(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.startForegroundService(intent) }
                .getOrElse { context.startService(intent) }
        } else {
            context.startService(intent)
        }
    }

    private fun readAssetBase64(context: Context, assetName: String): String {
        val bytes = context.assets.open(assetName).use { it.readBytes() }
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun openTermux(context: Context) {
        val launch = context.packageManager.getLaunchIntentForPackage(TERMUX_PACKAGE)
        if (launch != null) {
            runCatching { context.startActivity(launch) }
        } else {
            openFDroid(context)
        }
    }

    fun openFDroid(context: Context) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FDROID_TERMUX_URL)))
        }
    }

    fun openAppSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                },
            )
        }
    }
}
