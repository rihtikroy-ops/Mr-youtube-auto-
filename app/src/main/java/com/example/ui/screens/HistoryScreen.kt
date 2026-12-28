package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.VideoRecordEntity
import com.example.ui.components.InfoGuideTopic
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
fun HistoryScreen(
    videos: List<VideoRecordEntity>,
    partTwoThreshold: Long,
    onSyncStats: () -> Unit,
    onRunPipeline: () -> Unit,
    onShowInfo: (InfoGuideTopic) -> Unit,
) {
    val totalViews = videos.sumOf { it.views }
    val partTwos = videos.count { it.isPartTwo }
    val dateFmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())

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
                    Text("SQLITE PERFORMANCE LOOP", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                    Text("Upload History", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                }
                Row {
                    LiquidInfoButton(topic = InfoGuideTopic.PART_TWO_THRESHOLD, onClick = onShowInfo)
                    IconButton(onClick = onSyncStats, modifier = Modifier.testTag("sync_stats_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Sync YouTube stats", tint = NeonMint)
                    }
                }
            }
        }

        // KPI Strip
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HistoryStatCard("Videos", "${videos.size}", NeonCyan, Modifier.weight(1f))
                HistoryStatCard("Total Views", "$totalViews", NeonMint, Modifier.weight(1f))
                HistoryStatCard("Part 2 Trigger", "$partTwoThreshold", NeonCrimson, Modifier.weight(1f))
            }
        }

        item {
            LiquidGlassCard(
                cornerRadius = 18.dp,
                accentPrimary = NeonViolet,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Feedback Loop Rule: When your latest video hits >= $partTwoThreshold views, Qwen 2.5 3B automatically writes a follow-up Part 2 ($partTwos sequels generated so far).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        if (videos.isEmpty()) {
            item {
                LiquidGlassCard(
                    cornerRadius = 26.dp,
                    accentPrimary = NeonCyan,
                    accentSecondary = NeonViolet,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(52.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No Shorts Logged Yet", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Once your Termux AI bridge renders or uploads a Short for your chosen niche, its real video_id, script summary, views, likes, and comments appear here automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        LiquidNeonButton(
                            text = "Run First Pipeline",
                            icon = Icons.Rounded.AutoAwesome,
                            testTag = "history_run_first_button",
                            onClick = onRunPipeline,
                        )
                    }
                }
            }
        } else {
            items(videos, key = { it.id }) { video ->
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    accentPrimary = if (video.isPartTwo) NeonCrimson else NeonCyan,
                    accentSecondary = NeonViolet,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(video.videoId, style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background((if (video.isPartTwo) NeonCrimson else NeonAmber).copy(alpha = 0.16f))
                                    .border(1.dp, (if (video.isPartTwo) NeonCrimson else NeonAmber).copy(alpha = 0.5f), RoundedCornerShape(50))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = if (video.isPartTwo) "PART 2" else video.uploadStatus,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (video.isPartTwo) NeonCrimson else NeonAmber,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(video.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(video.scriptSummary, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 3)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                MiniMetric(Icons.Rounded.Visibility, "${video.views}", NeonMint)
                                MiniMetric(Icons.Rounded.ThumbUp, "${video.likes}", NeonCyan)
                                MiniMetric(Icons.Rounded.ChatBubbleOutline, "${video.comments}", NeonViolet)
                            }
                            Text(dateFmt.format(Date(video.uploadedAtMillis)), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryStatCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        accentPrimary = accent,
        accentSecondary = NeonViolet,
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
        }
    }
}

@Composable
private fun MiniMetric(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
    }
}
