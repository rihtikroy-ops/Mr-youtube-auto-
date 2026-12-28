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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.PipelineLogEntity
import com.example.data.local.PipelineStage
import com.example.data.model.VideoScriptValidator
import com.example.ui.MainTransientState
import com.example.ui.components.InfoGuideTopic
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidInfoButton
import com.example.ui.components.LiquidNeonButton
import com.example.ui.components.LiquidProgressBar
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val orderedStages = listOf(
    PipelineStage.RESEARCH to "yt-dlp trending Shorts for your niche + SQLite stats",
    PipelineStage.SCRIPT to "Qwen 2.5 3B GGUF strict JSON script & SEO",
    PipelineStage.VOICE to "Piper TTS ONNX offline narration (.wav)",
    PipelineStage.CAPTIONS to "whisper.cpp tiny word-level subtitles (.srt)",
    PipelineStage.IMAGES to "Quantized SD 1.5 (6–8 vertical scenes + thumb)",
    PipelineStage.RENDER to "FFmpeg 1080×1920 Ken Burns, optional BGM & SRT",
    PipelineStage.UPLOAD to "YouTube Data API v3 OAuth 2.0 schedule",
)

@Composable
fun PipelineScreen(
    transient: MainTransientState,
    logs: List<PipelineLogEntity>,
    onRunNow: () -> Unit,
    onRefreshBridge: () -> Unit,
    onClearLogs: () -> Unit,
    onRenderThumbnail: (String) -> Unit,
    onValidateJson: (String) -> Unit,
    onShowInfo: (InfoGuideTopic) -> Unit,
) {
    var headlineInput by remember(transient.previewHeadline) { mutableStateOf(transient.previewHeadline) }
    var jsonInput by remember(transient.previewScript) { mutableStateOf(VideoScriptValidator.toPrettyJson(transient.previewScript)) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("RAM-SAFE ORCHESTRATOR", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                    Text("Sequential Pipeline", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                }
                Row {
                    LiquidInfoButton(topic = InfoGuideTopic.TERMUX_BRIDGE, onClick = onShowInfo)
                    IconButton(onClick = onRefreshBridge, modifier = Modifier.testTag("refresh_bridge_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh bridge status", tint = NeonCyan)
                    }
                }
            }
        }

        // Control Header Card
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = if (transient.bridgeHealth.online) NeonMint else NeonAmber,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (transient.bridgeHealth.online) "Termux Local Bridge Online" else "Termux Bridge Offline",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (transient.bridgeHealth.online) NeonMint else NeonAmber,
                    )
                    Text(
                        text = if (transient.bridgeHealth.online) {
                            "RAM Free: ${transient.bridgeHealth.availableRamMb} MB • Active: ${transient.bridgeHealth.activeModel}"
                        } else {
                            "Start python ~/mr_youtube_auto/orchestrator.py in Termux"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidProgressBar(
                        progress = if (transient.isPipelineRunning) transient.activeStage.order / 7f else 0f,
                        startColor = NeonCyan,
                        endColor = NeonCrimson,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LiquidNeonButton(
                        text = if (transient.isPipelineRunning) "Running ${transient.activeStage.label}..." else stringResource(R.string.action_run_now),
                        icon = Icons.Rounded.PlayArrow,
                        enabled = !transient.isPipelineRunning,
                        testTag = "pipeline_run_button",
                        onClick = onRunNow,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // 7-Stage Sequential Flow
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonCyan,
                accentSecondary = NeonViolet,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Strict 1-Model-At-A-Time Flow", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    orderedStages.forEachIndexed { index, (stage, desc) ->
                        val isActive = transient.activeStage == stage
                        val isDone = transient.isPipelineRunning && transient.activeStage.order > stage.order
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        isActive -> NeonCyan.copy(alpha = 0.16f)
                                        isDone -> NeonMint.copy(alpha = 0.10f)
                                        else -> Color.White.copy(alpha = 0.04f)
                                    },
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        isActive -> NeonCyan
                                        isDone -> NeonMint.copy(alpha = 0.6f)
                                        else -> Color.White.copy(alpha = 0.1f)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) NeonCyan.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.08f)),
                            ) {
                                if (isDone) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NeonMint, modifier = Modifier.size(18.dp))
                                } else {
                                    Text("${stage.order}", style = MaterialTheme.typography.labelLarge, color = if (isActive) NeonCyan else TextSecondary)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stage.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(desc, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Memory, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("${stage.ramHintMb}MB", style = MaterialTheme.typography.labelSmall, color = NeonViolet)
                            }
                        }
                        if (index in 1..4) {
                            Text(
                                text = "↓  UNLOAD MODEL & RECLAIM RAM (GC)",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCrimson.copy(alpha = 0.85f),
                                modifier = Modifier.padding(start = 18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Universal On-Device Canvas Thumbnail Studio
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonCyan,
                accentSecondary = NeonViolet,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("On-Device Thumbnail Studio", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        LiquidInfoButton(topic = InfoGuideTopic.THUMBNAIL_STUDIO, onClick = onShowInfo)
                    }
                    Text(
                        "Preview bold headline typography, contrast vignette & your chosen niche accent color on Android Canvas — zero cloud APIs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val thumbFile = transient.previewThumbnailPath?.let { File(it) }?.takeIf { it.exists() }
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_hero_liquid_horror)
                    } else null
                    AsyncImage(
                        model = thumbFile ?: R.drawable.img_hero_liquid_horror,
                        contentDescription = stringResource(R.string.cd_thumbnail_preview),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = headlineInput,
                        onValueChange = { headlineInput = it },
                        label = { Text("Thumbnail Hook Headline (2–4 words)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("thumbnail_headline_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LiquidNeonButton(
                        text = "Render 1280×720 Thumbnail",
                        icon = Icons.Rounded.AutoFixHigh,
                        accentStart = NeonCyan,
                        accentEnd = NeonViolet,
                        testTag = "render_thumbnail_button",
                        onClick = { onRenderThumbnail(headlineInput) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Strict JSON Schema Validator
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonViolet,
                accentSecondary = NeonMint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Qwen 2.5 Strict JSON Schema Validator", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        modifier = Modifier.fillMaxWidth().height(170.dp).testTag("json_schema_input"),
                        textStyle = MaterialTheme.typography.labelSmall.copy(color = NeonCyan),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonViolet,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        ),
                    )
                    transient.jsonValidationMessage?.let { msg ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (msg.startsWith("Valid")) NeonMint else NeonCrimson,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LiquidNeonButton(
                        text = "Validate Script JSON",
                        accentStart = NeonViolet,
                        accentEnd = NeonCyan,
                        testTag = "validate_json_button",
                        onClick = { onValidateJson(jsonInput) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Live Pipeline Log Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = NeonMint, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Live Pipeline Console (${logs.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                IconButton(onClick = onClearLogs, modifier = Modifier.testTag("clear_logs_button")) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear logs", tint = TextMuted)
                }
            }
        }

        if (logs.isEmpty()) {
            item {
                LiquidGlassCard(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No pipeline logs yet. Tap \"Run Pipeline Now\" or \"Render 1280×720 Thumbnail\" to inspect live events.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(logs.take(40), key = { it.id }) { entry ->
                val color = when (entry.level) {
                    "ERROR" -> NeonCrimson
                    "WARN" -> NeonAmber
                    else -> NeonCyan
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xB0070B16))
                        .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                ) {
                    Column {
                        Text(
                            text = "${timeFmt.format(Date(entry.timestampMillis))}  [${entry.stage}]  RAM ${entry.ramUsedMb}MB",
                            style = MaterialTheme.typography.labelSmall,
                            color = color,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = TextPrimary,
                        )
                    }
                }
            }
        }
    }
}
