package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.engine.TermuxAutomationManager
import com.example.data.engine.TermuxConsoleState
import com.example.data.engine.TermuxReadiness
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * One-Tap Automated Termux Setup Card with Built-In Live Console:
 * Displays real-time Termux status, streams PendingIntent stdout/stderr/exitCode
 * right inside the app, and executes full step-by-step setup & bridge launch from one RUN button.
 */
@Composable
fun TermuxAutoSetupCard(
    readiness: TermuxReadiness,
    bridgeOnline: Boolean,
    consoleState: TermuxConsoleState,
    lastStatusMessage: String?,
    showUnlockHelper: Boolean,
    onRunFullAutoSetup: () -> Unit,
    onAutoStartBridge: () -> Unit,
    onRequestPermission: () -> Unit,
    onClearConsole: () -> Unit,
    onCopyBugReport: () -> Unit,
    onSaveBugReport: () -> Unit,
    onCopyUnlockAndOpenTermux: () -> Unit,
    onOpenFDroid: () -> Unit,
    onLaunchTermux: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onShowInfo: (InfoGuideTopic) -> Unit,
    modifier: Modifier = Modifier,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val consoleScroll = rememberScrollState()

    LaunchedEffect(consoleState.lines.size) {
        consoleScroll.animateScrollTo(consoleScroll.maxValue)
    }

    LiquidGlassCard(
        cornerRadius = 26.dp,
        accentPrimary = if (bridgeOnline) NeonMint else NeonCyan,
        accentSecondary = if (readiness.installed && readiness.runCommandPermissionGranted) NeonViolet else NeonAmber,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = if (bridgeOnline) NeonMint else NeonCyan,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            "BUILT-IN TERMUX RUNNER",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (bridgeOnline) NeonMint else NeonCyan,
                        )
                        Text(
                            "One-Tap Auto-Setup & Console",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                }
                LiquidInfoButton(topic = InfoGuideTopic.TERMUX_BRIDGE, onClick = onShowInfo)
            }

            // Live 3-step readiness chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ReadinessChip(label = "Termux", ok = readiness.installed, modifier = Modifier.weight(1f))
                ReadinessChip(label = "Permission", ok = readiness.runCommandPermissionGranted, modifier = Modifier.weight(1f))
                ReadinessChip(label = "Bridge", ok = bridgeOnline, modifier = Modifier.weight(1f))
            }

            Text(
                text = when {
                    bridgeOnline -> "Bridge is ONLINE at 127.0.0.1:8787! Now open the Models tab (Step 5) to download AI models straight into Termux."
                    !readiness.installed -> "Step 3: Install Termux from F-Droid first (Android blocks bundling a full Linux compiler OS inside an APK)."
                    !readiness.runCommandPermissionGranted -> "Tap below to allow 'Run commands in Termux', then everything runs automatically."
                    else -> "Press RUN once — Mr YouTube Auto sends setup.sh + orchestrator.py automatically, runs every step inside Termux, streams output below, and starts 127.0.0.1:8787."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            // Primary action button
            when {
                !readiness.installed -> {
                    LiquidNeonButton(
                        text = "Install Termux (F-Droid)",
                        icon = Icons.Rounded.Launch,
                        accentStart = NeonAmber,
                        accentEnd = NeonCyan,
                        testTag = "install_termux_fdroid_button",
                        onClick = onOpenFDroid,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                !readiness.runCommandPermissionGranted -> {
                    LiquidNeonButton(
                        text = "Allow & RUN Auto-Setup",
                        icon = Icons.Rounded.AutoFixHigh,
                        accentStart = NeonCyan,
                        accentEnd = NeonMint,
                        testTag = "grant_termux_perm_and_run_button",
                        onClick = onRequestPermission,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                else -> {
                    LiquidNeonButton(
                        text = if (bridgeOnline) "RUN Update / Verify Setup" else "RUN Automatic Setup",
                        icon = Icons.Rounded.AutoFixHigh,
                        accentStart = NeonCyan,
                        accentEnd = NeonMint,
                        testTag = "run_termux_auto_setup_button",
                        onClick = onRunFullAutoSetup,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LiquidNeonButton(
                        text = if (bridgeOnline) "Restart Bridge (127.0.0.1:8787)" else "Start Bridge Now",
                        icon = Icons.Rounded.PlayArrow,
                        accentStart = NeonViolet,
                        accentEnd = NeonCyan,
                        testTag = "auto_start_bridge_button",
                        onClick = onAutoStartBridge,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (!lastStatusMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NeonCyan.copy(alpha = 0.08f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                ) {
                    Text(lastStatusMessage, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                }
            }

            // Live 7-Step Setup Tracker & Status
            if (consoleState.runStatus != "IDLE" || consoleState.currentStepIndex > 0) {
                val trackAccent = when (consoleState.runStatus) {
                    "SUCCESS" -> NeonMint
                    "FAILED" -> NeonCrimson
                    else -> NeonCyan
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(trackAccent.copy(alpha = 0.08f))
                        .border(1.dp, trackAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "LIVE TRACKER • ${consoleState.runStatus}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = trackAccent,
                        )
                        Text(
                            text = "Step ${consoleState.currentStepIndex}/7",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                        )
                    }
                    LiquidProgressBar(
                        progress = (consoleState.currentStepIndex.toFloat() / 7f).coerceIn(0f, 1f),
                        startColor = trackAccent,
                        endColor = NeonMint,
                    )
                    if (consoleState.lastStepLabel.isNotBlank()) {
                        Text(
                            text = consoleState.lastStepLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    if (consoleState.detectedIssueTitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Cause: ${consoleState.detectedIssueTitle}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NeonAmber,
                        )
                        if (consoleState.detectedIssueFix.isNotBlank()) {
                            Text(
                                text = "Fix: ${consoleState.detectedIssueFix}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }

            // Built-In Live Console Output (fed by Termux PendingIntent callbacks)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xD8050812))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                    .padding(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (consoleState.lastExitCode != null) {
                            "IN-APP TERMUX CONSOLE  •  EXIT ${consoleState.lastExitCode}"
                        } else {
                            "IN-APP TERMUX CONSOLE  •  LIVE"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (consoleState.lastExitCode == 0) NeonMint else NeonCyan,
                    )
                    IconButton(
                        onClick = onClearConsole,
                        modifier = Modifier.testTag("clear_termux_console_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Clear console",
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp, max = 148.dp)
                        .verticalScroll(consoleScroll),
                ) {
                    Text(
                        text = if (consoleState.lines.isEmpty()) {
                            "Ready. Tap RUN Automatic Setup or Start Bridge Now to stream live Termux logs here."
                        } else {
                            consoleState.lines.joinToString("\n")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (consoleState.lines.isEmpty()) TextMuted else NeonMint.copy(alpha = 0.92f),
                    )
                }
            }

            // Bug Report Copy / Export controls
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidNeonButton(
                    text = "Copy Report",
                    icon = Icons.Rounded.ContentCopy,
                    accentStart = NeonViolet,
                    accentEnd = NeonCyan,
                    testTag = "copy_bug_report_button",
                    onClick = onCopyBugReport,
                    modifier = Modifier.weight(1f),
                )
                LiquidNeonButton(
                    text = "Save Report",
                    icon = Icons.Rounded.ErrorOutline,
                    accentStart = NeonAmber,
                    accentEnd = NeonCrimson,
                    testTag = "save_bug_report_button",
                    onClick = onSaveBugReport,
                    modifier = Modifier.weight(1f),
                )
            }

            // Only show the 1-time unlock helper when Termux actively blocks external apps OR bridge is still offline
            if (readiness.installed && (showUnlockHelper || consoleState.blockedByExternalApps)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xB8080D1B))
                        .border(1.dp, NeonAmber.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "One-Time Security Unlock Needed",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = NeonAmber,
                    )
                    Text(
                        text = "Termux blocks outside apps until you enable allow-external-apps = true once. Tap below, paste once & press Enter — then RUN works automatically forever.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .padding(start = 10.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = TermuxAutomationManager.ONE_TIME_UNLOCK_COMMAND,
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonMint,
                            maxLines = 2,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(TermuxAutomationManager.ONE_TIME_UNLOCK_COMMAND)) },
                            modifier = Modifier.testTag("copy_termux_unlock_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy unlock command", tint = NeonCyan)
                        }
                    }
                    LiquidNeonButton(
                        text = "Copy Unlock & Open Termux",
                        icon = Icons.Rounded.Launch,
                        accentStart = NeonAmber,
                        accentEnd = NeonMint,
                        testTag = "copy_unlock_open_termux_button",
                        onClick = onCopyUnlockAndOpenTermux,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Compact Termux & Battery shortcuts
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LiquidNeonButton(
                    text = "Open Termux",
                    icon = Icons.Rounded.Launch,
                    accentStart = NeonMint,
                    accentEnd = NeonCyan,
                    testTag = "launch_termux_button",
                    onClick = onLaunchTermux,
                    modifier = Modifier.weight(1f),
                )
                LiquidNeonButton(
                    text = "Battery",
                    icon = Icons.Rounded.BatteryChargingFull,
                    accentStart = NeonAmber,
                    accentEnd = NeonCyan,
                    testTag = "open_battery_settings_button",
                    onClick = onOpenBatterySettings,
                    modifier = Modifier.weight(1f),
                )
                LiquidInfoButton(topic = InfoGuideTopic.BATTERY_OPTIMIZATION, onClick = onShowInfo)
            }
        }
    }
}

@Composable
private fun ReadinessChip(
    label: String,
    ok: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (ok) NeonMint else NeonCrimson
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (ok) TextPrimary else TextMuted,
            maxLines = 1,
        )
    }
}
