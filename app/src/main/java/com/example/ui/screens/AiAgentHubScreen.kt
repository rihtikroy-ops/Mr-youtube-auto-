package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ModelAssetEntity
import com.example.data.local.ModelStatus
import com.example.ui.MainTransientState
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidNeonButton
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class GitHubRepoRef(val name: String, val role: String, val url: String)

private val openSourceStack = listOf(
    GitHubRepoRef("ggerganov/llama.cpp", "Runs Qwen 2.5 3B offline for chat, SEO & scripts", "https://github.com/ggerganov/llama.cpp"),
    GitHubRepoRef("ggerganov/whisper.cpp", "Scene-synced automatic captions (.srt)", "https://github.com/ggerganov/whisper.cpp"),
    GitHubRepoRef("rhasspy/piper", "Natural offline EN/HI voice narration", "https://github.com/rhasspy/piper"),
    GitHubRepoRef("leejet/stable-diffusion.cpp", "On-device scene & cover generation", "https://github.com/leejet/stable-diffusion.cpp"),
    GitHubRepoRef("yt-dlp/yt-dlp", "YouTube video & channel viral metadata extractor", "https://github.com/yt-dlp/yt-dlp"),
    GitHubRepoRef("FFmpeg/FFmpeg", "9:16/1:1/16:9 clip render, filters & transitions", "https://github.com/FFmpeg/FFmpeg"),
)

@Composable
fun AiAgentHubScreen(
    models: List<ModelAssetEntity>,
    transient: MainTransientState,
    formatBytes: (Long) -> String,
    onOneTapSetupAndDownloadAll: () -> Unit,
    onDownloadModel: (ModelAssetEntity) -> Unit,
    onCancelDownload: (ModelAssetEntity) -> Unit,
    onDeleteModel: (ModelAssetEntity) -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("100% FREE OPEN-SOURCE AI STACK", style = MaterialTheme.typography.labelMedium, color = NeonMint)
                Text("Best Free AI Agent", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
            }
        }

        // One-Tap Auto-Install & Auto-Wire Hero Card
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonMint,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ZERO-SETUP ONE-TAP AGENT INSTALLER", style = MaterialTheme.typography.labelMedium, color = NeonMint)
                    Text(
                        "Sirf ek tap karo — ye Qwen 2.5 3B, Whisper Tiny & Piper Voice models download karega, Hybrid Auto-Heal chalu karega aur agar Termux permission ready hai to Termux CLI + Bridge bhi khud wire kar dega.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    LiquidNeonButton(
                        text = "Download & Auto-Wire Best Free AI Agent",
                        icon = Icons.Rounded.AutoAwesome,
                        accentStart = NeonMint,
                        accentEnd = NeonCyan,
                        testTag = "ai_agent_one_tap_setup",
                        onClick = onOneTapSetupAndDownloadAll,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = buildString {
                            append("Bridge: ${if (transient.bridgeHealth.online) "ONLINE" else "Offline (Inbuilt Ready)"} • ")
                            append("Qwen: ${if (transient.bridgeHealth.qwenReady) "Ready" else "Pending"} • ")
                            append("Whisper: ${if (transient.bridgeHealth.whisperReady) "Ready" else "Pending"} • ")
                            append("yt-dlp/FFmpeg: ${if (transient.bridgeHealth.ytdlpReady && transient.bridgeHealth.ffmpegReady) "Ready" else "Optional"}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                    )
                }
            }
        }

        item {
            Text("DOWNLOADABLE FREE AI MODELS (${models.count { it.status == ModelStatus.VERIFIED.name }}/${models.size} READY)", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
        }

        items(models, key = { it.id }) { model ->
            val isVerified = model.status == ModelStatus.VERIFIED.name
            val isDownloading = model.status == ModelStatus.DOWNLOADING.name || model.status == ModelStatus.VERIFYING.name
            val progress = if (model.sizeBytes > 0L) (model.downloadedBytes.toFloat() / model.sizeBytes.toFloat()).coerceIn(0f, 1f) else 0f

            LiquidGlassCard(
                cornerRadius = 20.dp,
                accentPrimary = if (isVerified) NeonMint else NeonViolet,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(model.category, style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                            Text(model.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text("${formatBytes(model.sizeBytes)} • RAM ~${model.ramFootprintMb} MB", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        if (isVerified) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Model ready", tint = NeonMint, modifier = Modifier.size(24.dp))
                        }
                    }
                    Text(model.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    if (isDownloading) {
                        LinearProgressIndicator(progress = { progress }, color = NeonCyan, modifier = Modifier.fillMaxWidth())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        when {
                            isDownloading -> {
                                LiquidNeonButton(
                                    text = "Cancel",
                                    icon = Icons.Rounded.StopCircle,
                                    accentStart = NeonAmber,
                                    accentEnd = NeonCrimson,
                                    onClick = { onCancelDownload(model) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            isVerified -> {
                                Text("Installed & Wired", style = MaterialTheme.typography.labelMedium, color = NeonMint, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteModel(model) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete model", tint = NeonCrimson)
                                }
                            }
                            else -> {
                                LiquidNeonButton(
                                    text = "Download",
                                    icon = Icons.Rounded.Download,
                                    accentStart = NeonCyan,
                                    accentEnd = NeonMint,
                                    onClick = { onDownloadModel(model) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("VERIFIED GITHUB AI REPOSITORIES", style = MaterialTheme.typography.labelMedium, color = NeonAmber)
        }

        items(openSourceStack, key = { it.url }) { repo ->
            LiquidGlassCard(
                cornerRadius = 18.dp,
                accentPrimary = NeonAmber,
                accentSecondary = NeonViolet,
                onClick = { onOpenUrl(repo.url) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(repo.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(repo.role, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Open ${repo.name} repository", tint = NeonAmber)
                }
            }
        }
    }
}
