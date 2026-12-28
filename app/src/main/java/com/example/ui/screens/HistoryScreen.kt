package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.local.VideoRecordEntity
import com.example.ui.components.InfoGuideTopic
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
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class HistorySourceFilter(val label: String) {
    ALL("All"),
    INBUILT("Without Termux"),
    TERMUX("With Termux"),
}

@Composable
fun HistoryScreen(
    videos: List<VideoRecordEntity>,
    partTwoThreshold: Long,
    onSyncStats: () -> Unit,
    onRunPipeline: () -> Unit,
    onUploadLocalVideo: (VideoRecordEntity) -> Unit,
    onDeleteVideo: (VideoRecordEntity) -> Unit,
    onOpenUrl: (String) -> Unit,
    onShowInfo: (InfoGuideTopic) -> Unit,
) {
    var activeFilter by remember { mutableStateOf(HistorySourceFilter.ALL) }
    val inbuiltCount = remember(videos) { videos.count { it.engineSource.equals("INBUILT", ignoreCase = true) } }
    val termuxCount = remember(videos) { videos.count { !it.engineSource.equals("INBUILT", ignoreCase = true) } }
    val filteredVideos = remember(videos, activeFilter) {
        when (activeFilter) {
            HistorySourceFilter.ALL -> videos
            HistorySourceFilter.INBUILT -> videos.filter { it.engineSource.equals("INBUILT", ignoreCase = true) }
            HistorySourceFilter.TERMUX -> videos.filter { !it.engineSource.equals("INBUILT", ignoreCase = true) }
        }
    }
    val totalViews = remember(filteredVideos) { filteredVideos.sumOf { it.views } }
    val partTwos = remember(videos) { videos.count { it.isPartTwo } }
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    var selectedVideo by remember { mutableStateOf<VideoRecordEntity?>(null) }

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
                    Text("UPLOAD & PREVIEW LIBRARY", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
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

        // Source filter tabs: All vs Without Termux (INBUILT) vs With Termux (TERMUX)
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidChip(
                    label = "${HistorySourceFilter.ALL.label} (${videos.size})",
                    selected = activeFilter == HistorySourceFilter.ALL,
                    onClick = { activeFilter = HistorySourceFilter.ALL },
                    accent = NeonCyan,
                    testTag = "history_filter_all",
                )
                LiquidChip(
                    label = "${HistorySourceFilter.INBUILT.label} ($inbuiltCount)",
                    selected = activeFilter == HistorySourceFilter.INBUILT,
                    onClick = { activeFilter = HistorySourceFilter.INBUILT },
                    accent = NeonMint,
                    testTag = "history_filter_inbuilt",
                )
                LiquidChip(
                    label = "${HistorySourceFilter.TERMUX.label} ($termuxCount)",
                    selected = activeFilter == HistorySourceFilter.TERMUX,
                    onClick = { activeFilter = HistorySourceFilter.TERMUX },
                    accent = NeonViolet,
                    testTag = "history_filter_termux",
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HistoryStatCard("Inbuilt", "$inbuiltCount", NeonMint, Modifier.weight(1f))
                HistoryStatCard("Termux AI", "$termuxCount", NeonViolet, Modifier.weight(1f))
                HistoryStatCard("Views", "$totalViews", NeonCyan, Modifier.weight(1f))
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
                    text = "Tap any video card to play/preview it right inside the app, check whether it was made Without Termux (INBUILT) or With Termux (TERMUX AI), see upload status, or open on YouTube. Part 2 triggers at >= $partTwoThreshold views ($partTwos sequels logged).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        if (filteredVideos.isEmpty()) {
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
                        Text(
                            text = if (videos.isEmpty()) "No Shorts Logged Yet" else "No ${activeFilter.label} Shorts Yet",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when (activeFilter) {
                                HistorySourceFilter.INBUILT -> "Run the pipeline in Hybrid Auto or Inbuilt Only mode to render & preview Shorts without Termux."
                                HistorySourceFilter.TERMUX -> "Start the optional Termux bridge and run a Termux AI Short to see it listed here."
                                HistorySourceFilter.ALL -> "Tap Run First Pipeline below to generate a real playable Short, save it here, and auto-upload when YouTube is connected."
                            },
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
            items(filteredVideos, key = { it.id }) { video ->
                val isInbuilt = video.engineSource.equals("INBUILT", ignoreCase = true)
                val isUploaded = !video.videoId.startsWith("local_") && video.uploadStatus == "UPLOADED"
                val hasPlayableFile = remember(video.localVideoPath) {
                    video.localVideoPath.isNotBlank() && File(video.localVideoPath).exists()
                }
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    accentPrimary = if (isInbuilt) NeonMint else NeonViolet,
                    accentSecondary = if (isUploaded) NeonCyan else NeonAmber,
                    onClick = { selectedVideo = video },
                    modifier = Modifier.fillMaxWidth().testTag("video_record_${video.id}"),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = if (isInbuilt) "INBUILT (NO TERMUX)" else "TERMUX AI",
                                    accent = if (isInbuilt) NeonMint else NeonViolet,
                                )
                                StatusPill(
                                    text = if (video.isPartTwo) "PART 2" else if (isUploaded) "UPLOADED" else "LOCAL",
                                    accent = if (video.isPartTwo) NeonCrimson else if (isUploaded) NeonCyan else NeonAmber,
                                )
                            }
                            if (hasPlayableFile) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = "Preview video",
                                    tint = NeonCyan,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(video.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isUploaded) "YouTube ID: ${video.videoId}" else "Rendered locally (ready to preview & upload)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUploaded) NeonCyan else NeonAmber,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(video.scriptSummary, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2)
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

    selectedVideo?.let { video ->
        VideoDetailDialog(
            video = video,
            dateText = dateFmt.format(Date(video.uploadedAtMillis)),
            onDismiss = { selectedVideo = null },
            onUpload = {
                onUploadLocalVideo(video)
                selectedVideo = null
            },
            onOpenYouTube = {
                onOpenUrl("https://www.youtube.com/shorts/${video.videoId}")
            },
            onDelete = {
                onDeleteVideo(video)
                selectedVideo = null
            },
        )
    }
}

@Composable
private fun VideoDetailDialog(
    video: VideoRecordEntity,
    dateText: String,
    onDismiss: () -> Unit,
    onUpload: () -> Unit,
    onOpenYouTube: () -> Unit,
    onDelete: () -> Unit,
) {
    val scenes = remember(video.scenePromptsJson) {
        runCatching {
            val arr = JSONArray(video.scenePromptsJson)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }
    val isInbuilt = video.engineSource.equals("INBUILT", ignoreCase = true)
    val isLocalOnly = video.videoId.startsWith("local_") || video.uploadStatus == "RENDERED_LOCAL"
    val localVideoFile = remember(video.localVideoPath) {
        video.localVideoPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.length() > 1024L }
    }
    val localThumbFile = remember(video.localThumbnailPath) {
        video.localThumbnailPath.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LiquidGlassCard(
            cornerRadius = 26.dp,
            accentPrimary = if (isInbuilt) NeonMint else NeonViolet,
            accentSecondary = NeonCyan,
            fillAlpha = 0.96f,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 700.dp)
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                text = if (isInbuilt) "INBUILT" else "TERMUX AI",
                                accent = if (isInbuilt) NeonMint else NeonViolet,
                            )
                            StatusPill(
                                text = "${video.uploadStatus} • $dateText",
                                accent = if (isLocalOnly) NeonAmber else NeonCyan,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(video.title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("history_close_preview_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = TextSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Embedded Video Preview Player (MP4) or Thumbnail fallback
                    if (localVideoFile != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(9f / 11f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black)
                                .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .testTag("history_video_player"),
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        val controller = MediaController(ctx)
                                        controller.setAnchorView(this)
                                        setMediaController(controller)
                                        setVideoURI(Uri.fromFile(localVideoFile))
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            start()
                                        }
                                        videoViewRef = this
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else if (localThumbFile != null) {
                        AsyncImage(
                            model = localThumbFile,
                            contentDescription = "Video thumbnail preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                        )
                    } else {
                        DetailBlock(
                            "Video Preview",
                            if (isLocalOnly) "Local MP4 file was removed from device storage." else "Local MP4 not stored on disk. Tap 'Watch on YouTube' below to play.",
                            NeonAmber,
                        )
                    }

                    DetailBlock("Narration Script", video.narrationScript.ifBlank { video.scriptSummary }, NeonMint)
                    DetailBlock("Tags & Hashtags", "Tags: ${video.tags}\n${video.hashtags}", NeonViolet)
                    if (scenes.isNotEmpty()) {
                        DetailBlock(
                            "Scene Prompts (${scenes.size})",
                            scenes.mapIndexed { i, p -> "${i + 1}. $p" }.joinToString("\n\n"),
                            NeonCyan,
                        )
                    }
                    if (video.localVideoPath.isNotBlank()) {
                        DetailBlock(
                            "Output Source & Files",
                            "Engine: ${if (isInbuilt) "Inbuilt Android (Without Termux)" else "Termux Local AI"}\nMP4: ${video.localVideoPath}\nThumb: ${video.localThumbnailPath}",
                            NeonAmber,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isLocalOnly) {
                        LiquidNeonButton(
                            text = "Upload YT",
                            icon = Icons.Rounded.CloudUpload,
                            accentStart = NeonMint,
                            accentEnd = NeonCyan,
                            testTag = "history_retry_upload_button",
                            onClick = onUpload,
                            modifier = Modifier.weight(1.2f),
                        )
                    } else {
                        LiquidNeonButton(
                            text = "Watch on YT",
                            icon = Icons.Rounded.OpenInNew,
                            accentStart = NeonCyan,
                            accentEnd = NeonMint,
                            testTag = "history_watch_youtube_button",
                            onClick = onOpenYouTube,
                            modifier = Modifier.weight(1.2f),
                        )
                    }
                    LiquidNeonButton(
                        text = "Delete",
                        icon = Icons.Rounded.DeleteOutline,
                        accentStart = NeonCrimson,
                        accentEnd = NeonAmber,
                        testTag = "history_delete_video_button",
                        onClick = onDelete,
                        modifier = Modifier.weight(0.9f),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun DetailBlock(title: String, body: String, accent: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = accent)
        Spacer(modifier = Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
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
