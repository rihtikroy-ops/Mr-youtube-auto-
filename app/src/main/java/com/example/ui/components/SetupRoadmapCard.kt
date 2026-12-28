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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.engine.TermuxReadiness
import com.example.data.network.BridgeHealthStatus
import com.example.data.preferences.AutomationSettings
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class RoadmapStep(
    val number: Int,
    val title: String,
    val subtitle: String,
    val done: Boolean,
    val actionLabel: String,
    val onAction: () -> Unit,
)

/**
 * Clear 1 -> 6 ordered setup checklist telling the user EXACTLY what to install,
 * configure, download, and run first — highlighting the single NEXT step automatically.
 */
@Composable
fun SetupRoadmapCard(
    settings: AutomationSettings,
    termuxReadiness: TermuxReadiness,
    bridgeHealth: BridgeHealthStatus,
    onOpenHomeNiche: () -> Unit,
    onScrollToOAuth: () -> Unit,
    onInstallOrGrantTermux: () -> Unit,
    onRunAutoSetup: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val engineMode = settings.resolvedEngineMode()
    val termuxRequired = engineMode == com.example.data.preferences.EngineMode.TERMUX
    val modelsReady = bridgeHealth.qwenReady &&
        bridgeHealth.piperReady &&
        bridgeHealth.whisperReady &&
        bridgeHealth.sdReady

    val steps = if (!termuxRequired) {
        listOf(
            RoadmapStep(
                number = 1,
                title = "Select Channel Niche & Style",
                subtitle = if (settings.nicheConfigured) "Done: ${settings.contentNiche} (${settings.visualStyle})" else "Choose what type of Shorts to make.",
                done = settings.nicheConfigured && settings.contentNiche.isNotBlank(),
                actionLabel = if (settings.nicheConfigured) "Change" else "Choose",
                onAction = onOpenHomeNiche,
            ),
            RoadmapStep(
                number = 2,
                title = "Connect YouTube Account (OAuth)",
                subtitle = if (settings.youtubeConnected) "Connected: ${settings.youtubeChannelTitle}" else "Import client_secret.json below & sign in once.",
                done = settings.youtubeConnected,
                actionLabel = if (settings.youtubeConnected) "View" else "Connect",
                onAction = onScrollToOAuth,
            ),
            RoadmapStep(
                number = 3,
                title = "Inbuilt Engine Ready (No Termux Needed!)",
                subtitle = if (bridgeHealth.online) {
                    "Hybrid Auto: Termux AI is ONLINE (using Qwen/SD)."
                } else {
                    "${engineMode.shortLabel}: Android TTS + MediaCodec MP4 ready now!"
                },
                done = true,
                actionLabel = "Mode",
                onAction = onScrollToOAuth,
            ),
            RoadmapStep(
                number = 4,
                title = "Enable Daily Orb or Tap Run Now",
                subtitle = if (settings.automationEnabled) {
                    "Daily schedule active (%02d:%02d)".format(settings.preferredUploadHour, settings.preferredUploadMinute)
                } else {
                    "Optional: set Battery Unrestricted & tap Home → Run Now."
                },
                done = settings.automationEnabled,
                actionLabel = "Battery",
                onAction = onOpenBatterySettings,
            ),
        )
    } else {
        listOf(
            RoadmapStep(
                number = 1,
                title = "Select Channel Niche & Style",
                subtitle = if (settings.nicheConfigured) "Done: ${settings.contentNiche} (${settings.visualStyle})" else "First choose what type of Shorts to make.",
                done = settings.nicheConfigured && settings.contentNiche.isNotBlank(),
                actionLabel = if (settings.nicheConfigured) "Change" else "Choose",
                onAction = onOpenHomeNiche,
            ),
            RoadmapStep(
                number = 2,
                title = "Connect YouTube Account (OAuth)",
                subtitle = if (settings.youtubeConnected) "Connected: ${settings.youtubeChannelTitle}" else "Import client_secret.json below & sign in once.",
                done = settings.youtubeConnected,
                actionLabel = if (settings.youtubeConnected) "View" else "Connect",
                onAction = onScrollToOAuth,
            ),
            RoadmapStep(
                number = 3,
                title = "Install Termux & Allow Permission",
                subtitle = when {
                    !termuxReadiness.installed -> "Download free Termux app from F-Droid first."
                    !termuxReadiness.runCommandPermissionGranted -> "Allow 'Run commands in Termux' permission once."
                    else -> "Termux installed & command permission granted."
                },
                done = termuxReadiness.installed && termuxReadiness.runCommandPermissionGranted,
                actionLabel = if (!termuxReadiness.installed) "Install" else "Allow",
                onAction = onInstallOrGrantTermux,
            ),
            RoadmapStep(
                number = 4,
                title = "Press RUN to Auto-Setup & Start Bridge",
                subtitle = if (bridgeHealth.online) {
                    "Bridge ONLINE at 127.0.0.1:8787"
                } else {
                    "One tap installs tools, copies scripts & starts 127.0.0.1:8787."
                },
                done = bridgeHealth.online,
                actionLabel = if (bridgeHealth.online) "Re-Run" else "RUN",
                onAction = onRunAutoSetup,
            ),
            RoadmapStep(
                number = 5,
                title = "Download AI Models (Inside App)",
                subtitle = if (modelsReady) {
                    "All 4 core models ready inside Termux!"
                } else if (!bridgeHealth.online) {
                    "Finish Step 4 first so downloads go straight into Termux."
                } else {
                    "Qwen 3B, Piper TTS, Whisper & SD 1.5 (keep ~7 GB free)."
                },
                done = modelsReady,
                actionLabel = "Models",
                onAction = onOpenModels,
            ),
            RoadmapStep(
                number = 6,
                title = "Set Battery Unrestricted & Start Daily Orb",
                subtitle = if (settings.automationEnabled) {
                    "Daily schedule active (%02d:%02d)".format(settings.preferredUploadHour, settings.preferredUploadMinute)
                } else {
                    "Prevent Android from pausing Termux & enable the Home Orb."
                },
                done = settings.automationEnabled,
                actionLabel = "Battery",
                onAction = onOpenBatterySettings,
            ),
        )
    }

    val completedCount = steps.count { it.done }
    val nextPendingIdx = steps.indexOfFirst { !it.done }

    LiquidGlassCard(
        cornerRadius = 26.dp,
        accentPrimary = if (completedCount == steps.size) NeonMint else NeonCyan,
        accentSecondary = NeonViolet,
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
                        imageVector = Icons.Rounded.PlaylistAddCheck,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text("START HERE  •  EXACT ORDER", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                        Text("Setup Roadmap ($completedCount/${steps.size} Done)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                }
            }

            LiquidProgressBar(
                progress = completedCount.toFloat() / steps.size.toFloat(),
                startColor = NeonCyan,
                endColor = NeonMint,
            )

            steps.forEachIndexed { idx, step ->
                val isNext = idx == nextPendingIdx
                val accent = when {
                    step.done -> NeonMint
                    isNext -> NeonCyan
                    else -> Color.White.copy(alpha = 0.22f)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            when {
                                step.done -> NeonMint.copy(alpha = 0.08f)
                                isNext -> NeonCyan.copy(alpha = 0.10f)
                                else -> Color.White.copy(alpha = 0.03f)
                            },
                        )
                        .border(
                            width = if (isNext) 1.3.dp else 1.dp,
                            color = accent.copy(alpha = if (step.done || isNext) 0.65f else 0.25f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    step.done -> NeonMint.copy(alpha = 0.22f)
                                    isNext -> NeonCyan.copy(alpha = 0.22f)
                                    else -> Color.White.copy(alpha = 0.07f)
                                },
                            ),
                    ) {
                        if (step.done) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Done", tint = NeonMint, modifier = Modifier.size(18.dp))
                        } else {
                            Text(
                                text = "${step.number}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isNext) NeonCyan else TextMuted,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = if (step.done) TextPrimary else if (isNext) NeonCyan else TextSecondary,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (isNext) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "NEXT",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = NeonAmber,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = step.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                        )
                    }

                    if (!step.done || step.number in listOf(4, 5)) {
                        Spacer(modifier = Modifier.width(6.dp))
                        LiquidNeonButton(
                            text = step.actionLabel,
                            accentStart = if (isNext) NeonCyan else NeonViolet,
                            accentEnd = if (step.done) NeonMint else NeonCyan,
                            testTag = "roadmap_step_${step.number}_btn",
                            onClick = step.onAction,
                        )
                    }
                }
            }
        }
    }
}
