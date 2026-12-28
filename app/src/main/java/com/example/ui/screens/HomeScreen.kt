package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ModelAssetEntity
import com.example.data.local.ModelStatus
import com.example.data.local.PipelineStage
import com.example.data.preferences.AutomationSettings
import com.example.ui.MainTransientState
import com.example.ui.components.InfoGuideTopic
import com.example.ui.components.LiquidAutomationOrb
import com.example.ui.components.LiquidChip
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidInfoButton
import com.example.ui.components.LiquidNeonButton
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    settings: AutomationSettings,
    models: List<ModelAssetEntity>,
    transient: MainTransientState,
    freeStorageLabel: String,
    videoCount: Int,
    onOpenTutorial: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenNicheDialog: () -> Unit,
    onShowInfo: (InfoGuideTopic) -> Unit,
    onToggleAutomation: (Boolean) -> Unit,
    onRunNow: () -> Unit,
    onConnectYouTube: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenHistory: () -> Unit,
    onUpdateUploadTime: (Int, Int) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onRefreshBridge: () -> Unit,
) {
    val verifiedModels = models.count { it.status == ModelStatus.VERIFIED.name }
    val nextRunText = if (settings.automationEnabled && settings.nextScheduledRunMillis > 0L) {
        SimpleDateFormat("EEE, HH:mm", Locale.getDefault()).format(Date(settings.nextScheduledRunMillis))
    } else {
        "Paused"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with About + Tutorial buttons (48dp accessible touch targets)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ZERO-PAID-API STUDIO",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan,
                    )
                    Text(
                        text = "Mr YouTube Auto",
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenAbout,
                        modifier = Modifier.testTag("open_about_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = stringResource(R.string.cd_open_about),
                            tint = NeonViolet,
                        )
                    }
                    IconButton(
                        onClick = onOpenTutorial,
                        modifier = Modifier.testTag("open_tutorial_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = stringResource(R.string.cd_open_tutorial),
                            tint = NeonCyan,
                        )
                    }
                }
            }
        }

        // Hero Liquid Glass Banner
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentPrimary = NeonCyan,
                accentSecondary = NeonViolet,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 8.0f)) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_hero_liquid_horror)
                    } else null
                    AsyncImage(
                        model = R.drawable.img_hero_liquid_horror,
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xEB04060D), Color(0x9904060D), Color.Transparent),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(18.dp)
                            .fillMaxWidth(0.76f),
                    ) {
                        Text(
                            text = "ANY NICHE  •  ON-DEVICE AI",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Daily YouTube Shorts Automation",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (settings.resolvedEngineMode() == com.example.data.preferences.EngineMode.TERMUX) {
                                "Termux Mode • Qwen 3B • Piper • Whisper • SD 1.5"
                            } else {
                                "Termux-Free Inbuilt • TTS • MediaCodec MP4 • Hybrid AI"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        // MANDATORY USER-CONTROLLED CHANNEL NICHE CARD
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = if (settings.nicheConfigured) NeonMint else NeonAmber,
                accentSecondary = NeonViolet,
                onClick = onOpenNicheDialog,
                modifier = Modifier.fillMaxWidth().testTag("configure_niche_card"),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (settings.nicheConfigured) NeonMint else NeonAmber,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Channel Content Niche",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                        }
                        LiquidInfoButton(topic = InfoGuideTopic.CHANNEL_NICHE, onClick = onShowInfo)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (settings.nicheConfigured && settings.contentNiche.isNotBlank()) {
                        Text(
                            text = "${settings.contentNiche}  •  ${settings.visualStyle}",
                            style = MaterialTheme.typography.titleLarge,
                            color = NeonMint,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Research query: \"${settings.effectiveResearchQuery()}\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    } else {
                        Text(
                            text = "Not configured yet — choose your video type first",
                            style = MaterialTheme.typography.titleSmall,
                            color = NeonAmber,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Automation will not start until you select your niche (Science, Tech, Motivation, History, Finance, Gaming, Horror, or Custom).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LiquidNeonButton(
                        text = if (settings.nicheConfigured) "Edit Channel Niche" else "Choose Channel Niche",
                        icon = Icons.Rounded.Edit,
                        accentStart = if (settings.nicheConfigured) NeonMint else NeonAmber,
                        accentEnd = NeonCyan,
                        testTag = "configure_niche_button",
                        onClick = onOpenNicheDialog,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Centerpiece Liquid Physics Automation Orb
        item {
            LiquidGlassCard(
                cornerRadius = 30.dp,
                accentPrimary = if (settings.automationEnabled) NeonMint else NeonCyan,
                accentSecondary = NeonCrimson,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Daily Automation Engine",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary,
                        )
                        LiquidInfoButton(topic = InfoGuideTopic.SCHEDULER, onClick = onShowInfo)
                    }

                    val stageFrac = if (transient.isPipelineRunning && transient.activeStage != PipelineStage.IDLE) {
                        transient.activeStage.order / 7f
                    } else 0f

                    LiquidAutomationOrb(
                        isActive = settings.automationEnabled || transient.isPipelineRunning,
                        progressFraction = stageFrac,
                        title = when {
                            transient.isPipelineRunning -> transient.activeStage.label
                            settings.automationEnabled -> "AUTO ACTIVE"
                            !settings.nicheConfigured -> "SET NICHE"
                            else -> "START AUTO"
                        },
                        subtitle = when {
                            transient.isPipelineRunning -> "STEP ${transient.activeStage.order} / 7"
                            settings.automationEnabled -> "NEXT: $nextRunText"
                            !settings.nicheConfigured -> "TAP TO CHOOSE"
                            else -> "TAP TO ENABLE"
                        },
                        testTag = "automation_orb_toggle",
                        onClick = { onToggleAutomation(!settings.automationEnabled) },
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LiquidNeonButton(
                            text = if (settings.youtubeConnected) "YT Connected" else stringResource(R.string.action_connect_youtube),
                            icon = Icons.Rounded.AccountCircle,
                            accentStart = if (settings.youtubeConnected) NeonMint else NeonCrimson,
                            accentEnd = NeonViolet,
                            testTag = "connect_youtube_button",
                            onClick = onConnectYouTube,
                            modifier = Modifier.weight(1f),
                        )
                        LiquidNeonButton(
                            text = stringResource(R.string.action_run_now),
                            icon = Icons.Rounded.PlayArrow,
                            accentStart = NeonCyan,
                            accentEnd = NeonMint,
                            enabled = !transient.isPipelineRunning,
                            testTag = "run_pipeline_now_button",
                            onClick = onRunNow,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // System Telemetry Grid (Fixed: Videos Logged now navigates to History!)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val engineMode = settings.resolvedEngineMode()
                val engineOk = transient.bridgeHealth.online || engineMode != com.example.data.preferences.EngineMode.TERMUX
                MetricGlassTile(
                    title = if (transient.bridgeHealth.online) "Termux AI" else "Shorts Engine",
                    value = when {
                        transient.bridgeHealth.online -> "ONLINE"
                        engineMode == com.example.data.preferences.EngineMode.TERMUX -> "OFFLINE"
                        else -> "INBUILT OK"
                    },
                    icon = if (engineOk) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    accent = if (engineOk) NeonMint else NeonAmber,
                    onClick = onRefreshBridge,
                    modifier = Modifier.weight(1f),
                )
                MetricGlassTile(
                    title = "Local Models",
                    value = "$verifiedModels / ${models.size}",
                    icon = Icons.Rounded.Memory,
                    accent = NeonViolet,
                    onClick = onOpenModels,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricGlassTile(
                    title = "Free Storage",
                    value = freeStorageLabel,
                    icon = Icons.Rounded.Storage,
                    accent = NeonCyan,
                    onClick = onOpenModels,
                    modifier = Modifier.weight(1f),
                )
                MetricGlassTile(
                    title = "Videos Logged",
                    value = "$videoCount",
                    icon = Icons.Rounded.VideoLibrary,
                    accent = NeonCrimson,
                    onClick = onOpenHistory,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Preferred Upload Time & Script Language Picker
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonViolet,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Daily Upload Slot & Script Language", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Scheduled Time", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            Text(
                                text = "%02d:%02d".format(settings.preferredUploadHour, settings.preferredUploadMinute),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = NeonCyan,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val prevH = if (settings.preferredUploadHour == 0) 23 else settings.preferredUploadHour - 1
                                    onUpdateUploadTime(prevH, settings.preferredUploadMinute)
                                },
                                modifier = Modifier.testTag("time_hour_minus"),
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease hour", tint = TextPrimary)
                            }
                            Text("HR", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            IconButton(
                                onClick = {
                                    val nextH = (settings.preferredUploadHour + 1) % 24
                                    onUpdateUploadTime(nextH, settings.preferredUploadMinute)
                                },
                                modifier = Modifier.testTag("time_hour_plus"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase hour", tint = NeonCyan)
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    val nextM = (settings.preferredUploadMinute + 15) % 60
                                    onUpdateUploadTime(settings.preferredUploadHour, nextM)
                                },
                                modifier = Modifier.testTag("time_minute_plus"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Add 15 minutes", tint = NeonCrimson)
                            }
                            Text("MIN", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Script Language", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ENGLISH", "HINDI", "BILINGUAL").forEach { mode ->
                            LiquidChip(
                                label = mode,
                                selected = settings.languageMode == mode,
                                onClick = { onSelectLanguage(mode) },
                                accent = if (mode == "ENGLISH") NeonCyan else NeonViolet,
                                testTag = "lang_chip_${mode.lowercase()}",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricGlassTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        accentPrimary = accent,
        accentSecondary = NeonViolet,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.65f), CircleShape),
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.bodySmall, color = TextMuted, maxLines = 1)
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}
