package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.engine.ErrorDiagnosticItem
import com.example.data.engine.FixActionTarget
import com.example.data.engine.HealthCheckItem
import com.example.data.engine.HealthState
import com.example.data.engine.LiveDiagnosticsEngine
import com.example.data.engine.PipelineArtifactStatus
import com.example.data.local.ModelAssetEntity
import com.example.data.local.PipelineLogEntity
import com.example.data.local.PipelineRunEntity
import com.example.data.local.VideoRecordEntity
import com.example.data.preferences.AutomationSettings
import com.example.ui.MainTransientState
import com.example.ui.components.LiquidChip
import com.example.ui.components.LiquidGlassCard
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveMonitorScreen(
    settings: AutomationSettings,
    models: List<ModelAssetEntity>,
    videos: List<VideoRecordEntity>,
    logs: List<PipelineLogEntity>,
    runs: List<PipelineRunEntity>,
    transient: MainTransientState,
    formatBytes: (Long) -> String,
    onRefreshNow: () -> Unit,
    onRunPipeline: () -> Unit,
    onResumeCheckpoint: () -> Unit,
    onCancelPipeline: () -> Unit,
    onFixTarget: (FixActionTarget) -> Unit,
    onClearLogs: () -> Unit,
) {
    var filterMode by remember { mutableStateOf("ALL") } // ALL, ISSUES, OK, OPT
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val checks = remember(settings, models, transient.bridgeHealth, transient.telemetry, transient.freeStorageBytes) {
        LiveDiagnosticsEngine.evaluateChecks(
            settings = settings,
            models = models,
            bridge = transient.bridgeHealth,
            telemetry = transient.telemetry,
            freeStorageBytes = transient.freeStorageBytes,
        )
    }
    val requiredChecks = remember(checks) { checks.filter { it.required } }
    val workingCount = remember(requiredChecks) { requiredChecks.count { it.state == HealthState.OK } }
    val issueCount = remember(requiredChecks) { requiredChecks.count { it.state != HealthState.OK } }
    val optionalCount = remember(checks) { checks.count { !it.required } }
    val readinessFraction = if (requiredChecks.isNotEmpty()) workingCount.toFloat() / requiredChecks.size.toFloat() else 0f
    val readinessPercent = (readinessFraction * 100f).toInt()

    val errors = remember(logs) { LiveDiagnosticsEngine.diagnoseErrors(logs) }
    val artifacts = remember(
        transient.activeStage,
        transient.isPipelineRunning,
        videos,
        transient.bridgeHealth.activeModel,
        transient.bridgeHealth.progressDetail,
        settings.lastCheckpointStage,
    ) {
        LiveDiagnosticsEngine.buildArtifacts(
            activeStage = transient.activeStage,
            isRunning = transient.isPipelineRunning,
            latestVideo = videos.firstOrNull(),
            bridgeActiveModel = transient.bridgeHealth.activeModel,
            checkpointStageName = settings.lastCheckpointStage,
            bridgeSubDetail = transient.bridgeHealth.progressDetail,
        )
    }
    val doneArtifacts = artifacts.count { it.completed }
    val remainingArtifacts = artifacts.count { !it.completed }
    val runProgressFrac = if (transient.isPipelineRunning) {
        val base = (transient.activeStage.order - 1).coerceAtLeast(0).toFloat()
        val sub = (transient.bridgeHealth.progressPercent.coerceIn(0, 100) / 100f)
        ((base + sub.coerceAtLeast(0.15f)) / 7f).coerceIn(0f, 1f)
    } else {
        doneArtifacts.toFloat() / 7f
    }
    val runPercent = (runProgressFrac * 100f).toInt()

    val filteredChecks = remember(checks, filterMode) {
        when (filterMode) {
            "ISSUES" -> checks.filter { it.required && it.state != HealthState.OK }
            "OK" -> checks.filter { it.required && it.state == HealthState.OK }
            "OPT" -> checks.filter { !it.required }
            else -> checks
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "live_dot")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse_alpha",
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 106.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header with Live Pulse Badge
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(NeonMint.copy(alpha = pulseAlpha)),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (transient.telemetry.lastUpdatedMillis > 0L) {
                                "REALTIME  •  ${timeFmt.format(Date(transient.telemetry.lastUpdatedMillis))}"
                            } else {
                                "REALTIME MONITOR"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonMint,
                        )
                    }
                    Text("Live System Status", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                }
                IconButton(onClick = onRefreshNow, modifier = Modifier.testTag("live_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh live diagnostics", tint = NeonCyan)
                }
            }
        }

        // Hero Overall Completion & Live Activity Gauge
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentPrimary = if (issueCount == 0) NeonMint else NeonCyan,
                accentSecondary = if (transient.isPipelineRunning) NeonMint else NeonCrimson,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        LiquidPercentRing(
                            percent = if (transient.isPipelineRunning) runPercent else readinessPercent,
                            fraction = if (transient.isPipelineRunning) runProgressFrac else readinessFraction,
                            label = if (transient.isPipelineRunning) "RUN" else "READY",
                            accent = when {
                                transient.isPipelineRunning -> NeonCyan
                                readinessPercent >= 90 -> NeonMint
                                readinessPercent >= 50 -> NeonCyan
                                else -> NeonAmber
                            },
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (transient.isPipelineRunning) {
                                    "RUNNING: ${transient.activeStage.label.uppercase()}"
                                } else if (issueCount == 0) {
                                    "ALL REQUIRED SYSTEMS READY"
                                } else {
                                    "$issueCount REQUIRED ITEM(S) TO FIX"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (transient.isPipelineRunning) NeonMint else if (issueCount == 0) NeonMint else NeonAmber,
                            )
                            Text(
                                text = "Required OK: $workingCount/${requiredChecks.size}  •  Issues: $issueCount",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                            )
                            Text(
                                text = if (transient.isPipelineRunning) {
                                    "${transient.bridgeHealth.progressDetail}  •  ${transient.runElapsedSec}s"
                                } else {
                                    "Pipeline Output: $doneArtifacts/7 done ($runPercent%) • $remainingArtifacts left"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            LiquidProgressBar(
                                progress = if (transient.isPipelineRunning) runProgressFrac else readinessFraction,
                                startColor = NeonCyan,
                                endColor = if (issueCount == 0) NeonMint else NeonCrimson,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (transient.isPipelineRunning) {
                            LiquidNeonButton(
                                text = "Cancel Run",
                                icon = Icons.Rounded.Stop,
                                accentStart = NeonCrimson,
                                accentEnd = NeonAmber,
                                testTag = "live_cancel_pipeline_button",
                                onClick = onCancelPipeline,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            LiquidNeonButton(
                                text = "Run Pipeline",
                                icon = Icons.Rounded.PlayArrow,
                                accentStart = NeonCyan,
                                accentEnd = NeonMint,
                                testTag = "live_run_pipeline_button",
                                onClick = onRunPipeline,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (!transient.isPipelineRunning && settings.hasResumeCheckpoint()) {
                            LiquidNeonButton(
                                text = "Resume",
                                icon = Icons.Rounded.Restore,
                                accentStart = NeonMint,
                                accentEnd = NeonViolet,
                                testTag = "live_resume_checkpoint_button",
                                onClick = onResumeCheckpoint,
                                modifier = Modifier.weight(0.9f),
                            )
                        } else {
                            LiquidNeonButton(
                                text = "Issues ($issueCount)",
                                icon = Icons.Rounded.ErrorOutline,
                                accentStart = if (issueCount == 0) NeonMint else NeonCrimson,
                                accentEnd = NeonViolet,
                                testTag = "live_filter_issues_button",
                                onClick = { filterMode = if (filterMode == "ISSUES") "ALL" else "ISSUES" },
                                modifier = Modifier.weight(0.9f),
                            )
                        }
                    }
                }
            }
        }

        // Live Device Resource Telemetry & Animated RAM Sparkline
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonViolet,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Real-Time Hardware & Resources", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text(
                            text = "${(transient.telemetry.deviceRamPercent * 100).toInt()}% RAM",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (transient.telemetry.deviceRamPercent > 0.85f) NeonCrimson else NeonMint,
                        )
                    }

                    RamSparklineCanvas(history = transient.ramHistory, modifier = Modifier.fillMaxWidth().height(64.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TelemetryChip(
                            icon = Icons.Rounded.Memory,
                            label = "RAM Free",
                            value = "${transient.telemetry.deviceRamAvailMb} MB",
                            accent = NeonViolet,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryChip(
                            icon = Icons.Rounded.Storage,
                            label = "Disk Free",
                            value = formatBytes(transient.freeStorageBytes),
                            accent = NeonCyan,
                            modifier = Modifier.weight(1f),
                        )
                        TelemetryChip(
                            icon = Icons.Rounded.NetworkCheck,
                            label = "Bridge Ping",
                            value = if (transient.telemetry.bridgeLatencyMs >= 0L) "${transient.telemetry.bridgeLatencyMs}ms" else "OFF",
                            accent = if (transient.telemetry.bridgeLatencyMs >= 0L) NeonMint else NeonAmber,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = "Network: ${transient.telemetry.networkType}  •  Runs: ${runs.size}  •  Done: ${runs.count { it.status == "COMPLETED" }}  •  Failed: ${runs.count { it.status == "FAILED" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }
            }
        }

        // Generated vs Remaining Artifacts Checklist
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonCyan,
                accentSecondary = NeonMint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Generated vs Remaining ($doneArtifacts/7)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("$runPercent%", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    }
                    artifacts.forEach { art ->
                        ArtifactRow(art)
                    }
                }
            }
        }

        // System Diagnostics Header & Consistent Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Health Matrix ($workingCount OK • $issueCount Issues • $optionalCount Optional)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidChip("All (${checks.size})", filterMode == "ALL", { filterMode = "ALL" }, NeonCyan, "live_filter_all")
                    LiquidChip("Issues ($issueCount)", filterMode == "ISSUES", { filterMode = "ISSUES" }, NeonCrimson, "live_filter_issues")
                    LiquidChip("OK ($workingCount)", filterMode == "OK", { filterMode = "OK" }, NeonMint, "live_filter_ok")
                    LiquidChip("Opt ($optionalCount)", filterMode == "OPT", { filterMode = "OPT" }, NeonViolet, "live_filter_opt")
                }
            }
        }

        items(filteredChecks, key = { it.id }) { item ->
            HealthCheckCard(item = item, onFix = { onFixTarget(item.fixTarget) })
        }

        // Real-Time Error Root-Cause Analyzer
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Log Error & Warning Diagnostics (${errors.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (errors.isEmpty()) NeonMint else NeonCrimson,
                )
                if (errors.isNotEmpty()) {
                    IconButton(onClick = onClearLogs, modifier = Modifier.testTag("live_clear_errors_button")) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear logs", tint = TextMuted)
                    }
                }
            }
        }

        if (errors.isEmpty()) {
            item {
                LiquidGlassCard(
                    cornerRadius = 20.dp,
                    accentPrimary = NeonMint,
                    accentSecondary = NeonCyan,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NeonMint, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "No runtime errors or warnings logged. Everything reported so far is healthy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        } else {
            items(errors, key = { it.id }) { err ->
                ErrorDiagnosticCard(
                    item = err,
                    timeText = timeFmt.format(Date(err.timestampMillis)),
                    onFix = { onFixTarget(err.fixTarget) },
                )
            }
        }
    }
}

@Composable
private fun LiquidPercentRing(
    percent: Int,
    fraction: Float,
    label: String,
    accent: Color,
) {
    val animFrac by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(550),
        label = "ring_pct",
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke),
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(accent, NeonCyan, NeonViolet, accent)),
                startAngle = -90f,
                sweepAngle = 360f * animFrac,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}

@Composable
private fun RamSparklineCanvas(history: List<Float>, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xA6060A15))
            .border(1.dp, NeonCyan.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (history.size < 2) {
                drawLine(
                    color = NeonCyan.copy(alpha = 0.35f),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 3f,
                )
                return@Canvas
            }
            val stepX = size.width / (history.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()
            history.forEachIndexed { idx, value ->
                val x = idx * stepX
                val y = size.height - (value.coerceIn(0.05f, 0.98f) * size.height)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, size.height)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(NeonCyan.copy(alpha = 0.28f), Color.Transparent)),
            )
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(listOf(NeonViolet, NeonCyan, NeonMint)),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round),
            )
        }
    }
}

@Composable
private fun TelemetryChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.11f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
    }
}

@Composable
private fun ArtifactRow(art: PipelineArtifactStatus) {
    val accent = when {
        art.inProgress -> NeonCyan
        art.completed -> NeonMint
        else -> TextMuted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = if (art.inProgress) 0.09f else 0.04f))
            .border(1.dp, accent.copy(alpha = if (art.inProgress) 0.75f else 0.22f), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = when {
                art.completed -> Icons.Rounded.CheckCircle
                art.inProgress -> Icons.Rounded.Speed
                else -> Icons.Rounded.HourglassEmpty
            },
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("${art.stepOrder}. ${art.name}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text("${art.detail}  •  ${art.resourceUsed}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Text(art.stateLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent)
    }
}

@Composable
private fun HealthCheckCard(item: HealthCheckItem, onFix: () -> Unit) {
    val accent = when (item.state) {
        HealthState.OK -> NeonMint
        HealthState.WARNING -> NeonAmber
        HealthState.OPTIONAL_MISSING -> NeonViolet
        HealthState.ERROR -> NeonCrimson
    }
    val icon = when (item.state) {
        HealthState.OK -> Icons.Rounded.CheckCircle
        HealthState.WARNING -> Icons.Rounded.WarningAmber
        HealthState.OPTIONAL_MISSING -> Icons.Rounded.Build
        HealthState.ERROR -> Icons.Rounded.ErrorOutline
    }

    LiquidGlassCard(
        cornerRadius = 20.dp,
        accentPrimary = accent,
        accentSecondary = NeonCyan,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(item.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                Text(
                    text = when (item.state) {
                        HealthState.OK -> "OK"
                        HealthState.WARNING -> "WARN"
                        HealthState.OPTIONAL_MISSING -> "OPT"
                        HealthState.ERROR -> "FIX"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }

            if (item.state != HealthState.OK) {
                if (item.whyIssue.isNotBlank()) {
                    Text("Why: ${item.whyIssue}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
                if (item.howToFix.isNotBlank()) {
                    Text("Fix: ${item.howToFix}", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                }
                if (item.fixLabel.isNotBlank() && item.fixTarget != FixActionTarget.NONE) {
                    Spacer(modifier = Modifier.height(2.dp))
                    LiquidNeonButton(
                        text = item.fixLabel,
                        icon = Icons.Rounded.Build,
                        accentStart = accent,
                        accentEnd = NeonCyan,
                        onClick = onFix,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorDiagnosticCard(
    item: ErrorDiagnosticItem,
    timeText: String,
    onFix: () -> Unit,
) {
    val color = if (item.level == "ERROR") NeonCrimson else NeonAmber
    LiquidGlassCard(
        cornerRadius = 20.dp,
        accentPrimary = color,
        accentSecondary = NeonViolet,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("[${item.level}] ${item.stage}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
                Text(timeText, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            Text(item.rawMessage, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text("Cause: ${item.rootCause}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text("How to fix: ${item.howToFix}", style = MaterialTheme.typography.labelSmall, color = NeonMint)
            if (item.fixLabel.isNotBlank() && item.fixTarget != FixActionTarget.NONE) {
                Spacer(modifier = Modifier.height(2.dp))
                LiquidNeonButton(
                    text = item.fixLabel,
                    icon = Icons.Rounded.Build,
                    accentStart = color,
                    accentEnd = NeonCyan,
                    onClick = onFix,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
