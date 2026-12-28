package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.data.local.ModelAssetEntity
import com.example.data.local.ModelStatus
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

@Composable
fun ModelsScreen(
    models: List<ModelAssetEntity>,
    transient: MainTransientState,
    formatBytes: (Long) -> String,
    onDownloadModel: (ModelAssetEntity) -> Unit,
    onDeleteModel: (ModelAssetEntity) -> Unit,
    onPreviewScript: (String) -> Unit,
    onExportScript: (String) -> Unit,
    onShowInfo: (InfoGuideTopic) -> Unit,
) {
    val usedBytes = (transient.totalStorageBytes - transient.freeStorageBytes).coerceAtLeast(0L)
    val usedFrac = if (transient.totalStorageBytes > 0L) {
        usedBytes.toFloat() / transient.totalStorageBytes.toFloat()
    } else 0f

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
                    Text("FIRST-RUN AUTO-INSTALLER", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                    Text("On-Device Models", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                }
                LiquidInfoButton(topic = InfoGuideTopic.LOCAL_MODELS, onClick = onShowInfo)
            }
        }

        // Storage Health Meter
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = if (transient.freeStorageBytes > 7_500_000_000L) NeonMint else NeonAmber,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Device Storage Check", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        Text(
                            text = "${formatBytes(transient.freeStorageBytes)} free",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (transient.freeStorageBytes > 7_500_000_000L) NeonMint else NeonAmber,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LiquidProgressBar(
                        progress = usedFrac,
                        startColor = NeonCyan,
                        endColor = if (usedFrac > 0.85f) NeonCrimson else NeonViolet,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Recommended >= 7.0 GB free for Qwen 2.5 3B + SD 1.5 + Whisper + Piper + FFmpeg outputs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        // Bundled Termux Auto-Setup Scripts (Preview + Real SAF Export!)
        item {
            LiquidGlassCard(
                cornerRadius = 22.dp,
                accentPrimary = NeonViolet,
                accentSecondary = NeonMint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Code, contentDescription = null, tint = NeonViolet, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Termux Installer Scripts", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        LiquidInfoButton(topic = InfoGuideTopic.TERMUX_BRIDGE, onClick = onShowInfo)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidNeonButton(
                            text = "View setup.sh",
                            accentStart = NeonMint,
                            accentEnd = NeonCyan,
                            testTag = "preview_setup_sh",
                            onClick = { onPreviewScript("setup.sh") },
                            modifier = Modifier.weight(1f),
                        )
                        LiquidNeonButton(
                            text = "Save setup.sh",
                            icon = Icons.Rounded.SaveAlt,
                            accentStart = NeonCyan,
                            accentEnd = NeonMint,
                            testTag = "export_setup_sh",
                            onClick = { onExportScript("setup.sh") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidNeonButton(
                            text = "View Bridge",
                            accentStart = NeonViolet,
                            accentEnd = NeonCrimson,
                            testTag = "preview_orchestrator_py",
                            onClick = { onPreviewScript("orchestrator.py") },
                            modifier = Modifier.weight(1f),
                        )
                        LiquidNeonButton(
                            text = "Save Bridge",
                            icon = Icons.Rounded.SaveAlt,
                            accentStart = NeonCrimson,
                            accentEnd = NeonViolet,
                            testTag = "export_orchestrator_py",
                            onClick = { onExportScript("orchestrator.py") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Model Cards
        items(models, key = { it.id }) { model ->
            val status = runCatching { ModelStatus.valueOf(model.status) }.getOrDefault(ModelStatus.NOT_DOWNLOADED)
            val progress = if (model.sizeBytes > 0L) {
                (model.downloadedBytes.toFloat() / model.sizeBytes.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val accent = when (status) {
                ModelStatus.VERIFIED -> NeonMint
                ModelStatus.DOWNLOADING -> NeonCyan
                ModelStatus.FAILED -> NeonCrimson
                else -> NeonViolet
            }

            LiquidGlassCard(
                cornerRadius = 22.dp,
                accentPrimary = accent,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(model.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent)
                            Text(model.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                        }
                        if (status == ModelStatus.VERIFIED) {
                            IconButton(
                                onClick = { onDeleteModel(model) },
                                modifier = Modifier.testTag("delete_model_${model.id}"),
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete model", tint = NeonCrimson)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(model.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BadgePill(label = formatBytes(model.sizeBytes), color = NeonCyan)
                        BadgePill(label = "Peak ~${model.ramFootprintMb} MB RAM", color = NeonViolet, icon = true)
                        BadgePill(label = status.name.replace("_", " "), color = accent)
                    }

                    if (status == ModelStatus.DOWNLOADING || status == ModelStatus.VERIFIED) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidProgressBar(
                            progress = if (status == ModelStatus.VERIFIED) 1f else progress,
                            startColor = NeonCyan,
                            endColor = accent,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    when (status) {
                        ModelStatus.VERIFIED -> Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NeonMint, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Verified on device (${model.fileName})", style = MaterialTheme.typography.labelMedium, color = NeonMint)
                        }
                        ModelStatus.DOWNLOADING -> Text(
                            text = "Downloading ${formatBytes(model.downloadedBytes)} / ${formatBytes(model.sizeBytes)}...",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                        )
                        else -> LiquidNeonButton(
                            text = if (status == ModelStatus.FAILED) "Retry Download" else "Download Model",
                            icon = Icons.Rounded.CloudDownload,
                            accentStart = NeonCyan,
                            accentEnd = NeonViolet,
                            testTag = "download_model_${model.id}",
                            onClick = { onDownloadModel(model) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(model.repoUrl, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun BadgePill(label: String, color: Color, icon: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        if (icon) {
            Icon(Icons.Rounded.Memory, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
            Spacer(modifier = Modifier.width(3.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}
