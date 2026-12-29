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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.engine.AutoClipsEngine
import com.example.data.engine.ClipFilter
import com.example.data.engine.ClipQuality
import com.example.data.engine.ClipRatio
import com.example.data.engine.ClipStartOffset
import com.example.data.engine.ClipTransition
import com.example.data.local.ClipQueueEntity
import com.example.ui.MainTransientState
import com.example.ui.components.LiquidChip
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidNeonButton
import com.example.ui.theme.LocalAppPalette
import java.io.File

@Composable
fun AutoClipsScreen(
    transient: MainTransientState,
    defaultNiche: String,
    onScanChannel: (String) -> Unit,
    onProcessVideoLink: (
        url: String,
        durationSec: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        filter: ClipFilter,
        transition: ClipTransition,
        burnCaptions: Boolean,
        nicheHint: String,
        startOffset: ClipStartOffset,
    ) -> Unit,
    onPickLocalVideo: (
        durationSec: Int,
        ratio: ClipRatio,
        quality: ClipQuality,
        filter: ClipFilter,
        transition: ClipTransition,
        nicheHint: String,
        startOffset: ClipStartOffset,
    ) -> Unit,
    onSaveAndScheduleClip: (ClipQueueEntity) -> Unit,
    onApproveUploadClip: (ClipQueueEntity) -> Unit,
    onExportClipMp4: (ClipQueueEntity) -> Unit,
    onOpenQueueTab: () -> Unit,
    onCopyToast: (String) -> Unit,
) {
    val palette = LocalAppPalette.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var linkInput by remember { mutableStateOf("") }
    var nicheHint by remember(defaultNiche) { mutableStateOf(defaultNiche.ifBlank { "Viral Moments" }) }
    var durationSec by remember { mutableIntStateOf(60) }
    var startOffset by remember { mutableStateOf(ClipStartOffset.AUTO) }
    var ratio by remember { mutableStateOf(ClipRatio.R_9_16) }
    var quality by remember { mutableStateOf(ClipQuality.Q_1080) }
    var filter by remember { mutableStateOf(ClipFilter.CINEMATIC) }
    var transition by remember { mutableStateOf(ClipTransition.FADE) }
    var burnCaptions by remember { mutableStateOf(true) }

    val activeClip = transient.activeGeneratedClip
    var editableTitle by remember(activeClip?.id, activeClip?.localVideoPath, activeClip?.createdAtMillis) {
        mutableStateOf(activeClip?.title.orEmpty())
    }
    var editableDesc by remember(activeClip?.id, activeClip?.localVideoPath, activeClip?.createdAtMillis) {
        mutableStateOf(activeClip?.description.orEmpty())
    }
    var editableTags by remember(activeClip?.id, activeClip?.localVideoPath, activeClip?.createdAtMillis) {
        mutableStateOf(activeClip?.tags.orEmpty())
    }
    var editableHashtags by remember(activeClip?.id, activeClip?.localVideoPath, activeClip?.createdAtMillis) {
        mutableStateOf(activeClip?.hashtags.orEmpty())
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.primary,
        unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedLabelColor = palette.primary,
        unfocusedLabelColor = palette.textMuted,
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("VIRAL CLIPPER & SEO ENGINE", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                Text("Auto Clips Studio", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Kisi YouTube Video ya Channel (@handle) ka link paste karo — AI viral <=60s highlight extract karke filter, transition, captions, ratio, quality & viral SEO generate karega.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        item {
            LiquidGlassCard(
                cornerRadius = 22.dp,
                accentPrimary = palette.primary,
                accentSecondary = palette.tertiary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = linkInput,
                        onValueChange = { linkInput = it },
                        label = { Text("YouTube Video URL or Channel Link / @handle") },
                        placeholder = { Text("https://youtube.com/watch?v=... or @ChannelName") },
                        colors = fieldColors,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("autoclips_url_input"),
                    )
                    OutlinedTextField(
                        value = nicheHint,
                        onValueChange = { nicheHint = it },
                        label = { Text("Target Niche / SEO Focus") },
                        colors = fieldColors,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Max Clip Length", style = MaterialTheme.typography.labelMedium, color = palette.mint)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 45, 60).forEach { sec ->
                            LiquidChip(
                                label = "${sec}s",
                                selected = durationSec == sec,
                                onClick = { durationSec = sec },
                                accent = palette.mint,
                            )
                        }
                    }

                    Text("Highlight Start Window", style = MaterialTheme.typography.labelMedium, color = palette.secondary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ClipStartOffset.entries.forEach { offset ->
                            LiquidChip(
                                label = offset.label,
                                selected = startOffset == offset,
                                onClick = { startOffset = offset },
                                accent = palette.secondary,
                                testTag = "clip_offset_${offset.name}",
                            )
                        }
                    }

                    Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ClipRatio.entries.forEach { r ->
                            LiquidChip(
                                label = r.label,
                                selected = ratio == r,
                                onClick = { ratio = r },
                                accent = palette.primary,
                                testTag = "clip_ratio_${r.name}",
                            )
                        }
                    }

                    Text("Export Quality", style = MaterialTheme.typography.labelMedium, color = palette.amber)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ClipQuality.entries.forEach { q ->
                            LiquidChip(
                                label = q.value,
                                selected = quality == q,
                                onClick = { quality = q },
                                accent = palette.amber,
                            )
                        }
                    }

                    Text("Visual Filter & Transition", style = MaterialTheme.typography.labelMedium, color = palette.tertiary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ClipFilter.entries.forEach { f ->
                            LiquidChip(
                                label = f.value,
                                selected = filter == f,
                                onClick = { filter = f },
                                accent = palette.tertiary,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ClipTransition.entries.forEach { t ->
                            LiquidChip(
                                label = "Trans: ${t.value}",
                                selected = transition == t,
                                onClick = { transition = t },
                                accent = palette.mint,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Burn Scene-Synced Captions", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                        Switch(
                            checked = burnCaptions,
                            onCheckedChange = { burnCaptions = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = palette.mint, checkedTrackColor = palette.mint.copy(alpha = 0.3f)),
                        )
                    }

                    val looksLikeChannel = remember(linkInput) { AutoClipsEngine.isChannelUrl(linkInput) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidNeonButton(
                            text = if (looksLikeChannel) "Scan Channel Viral Videos" else "Clip Viral ${durationSec}s",
                            icon = if (looksLikeChannel) Icons.Rounded.Search else Icons.Rounded.ContentCut,
                            accentStart = palette.primary,
                            accentEnd = palette.mint,
                            enabled = !transient.isClipBusy && linkInput.isNotBlank(),
                            testTag = "autoclips_primary_button",
                            onClick = {
                                if (looksLikeChannel) {
                                    onScanChannel(linkInput)
                                } else {
                                    onProcessVideoLink(
                                        linkInput,
                                        durationSec,
                                        ratio,
                                        quality,
                                        filter,
                                        transition,
                                        burnCaptions,
                                        nicheHint,
                                        startOffset,
                                    )
                                }
                            },
                            modifier = Modifier.weight(1.2f),
                        )
                        LiquidNeonButton(
                            text = "Local MP4",
                            icon = Icons.Rounded.VideoLibrary,
                            accentStart = palette.tertiary,
                            accentEnd = palette.primary,
                            enabled = !transient.isClipBusy,
                            testTag = "autoclips_local_mp4_button",
                            onClick = {
                                onPickLocalVideo(durationSec, ratio, quality, filter, transition, nicheHint, startOffset)
                            },
                            modifier = Modifier.weight(0.8f),
                        )
                    }

                    if (!looksLikeChannel && linkInput.isNotBlank()) {
                        LiquidNeonButton(
                            text = "Scan as Channel URL Instead",
                            icon = Icons.Rounded.Search,
                            accentStart = palette.amber,
                            accentEnd = palette.tertiary,
                            enabled = !transient.isClipBusy,
                            onClick = { onScanChannel(linkInput) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (transient.isClipBusy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = palette.primary, strokeWidth = 2.5.dp)
                            Text(
                                text = transient.clipStatusMessage ?: "Processing Auto Clip...",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primary,
                            )
                        }
                    } else if (!transient.clipStatusMessage.isNullOrBlank()) {
                        Text(transient.clipStatusMessage, style = MaterialTheme.typography.bodySmall, color = palette.mint)
                    }
                }
            }
        }

        // Scanned Channel Viral Candidates
        if (transient.scannedChannelVideos.isNotEmpty()) {
            item {
                Text(
                    "CHANNEL VIRAL CANDIDATES (${transient.scannedChannelVideos.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.amber,
                )
            }
            items(transient.scannedChannelVideos, key = { it.videoId + it.url }) { vid ->
                LiquidGlassCard(
                    cornerRadius = 18.dp,
                    accentPrimary = palette.amber,
                    accentSecondary = palette.primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(vid.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.textPrimary, maxLines = 2)
                            Text(
                                "Views: ${vid.viewCount} • Duration: ${vid.durationSec}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.amber,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LiquidNeonButton(
                            text = "Clip ${durationSec}s",
                            icon = Icons.Rounded.ContentCut,
                            accentStart = palette.mint,
                            accentEnd = palette.primary,
                            enabled = !transient.isClipBusy,
                            onClick = {
                                onProcessVideoLink(
                                    vid.url,
                                    durationSec,
                                    ratio,
                                    quality,
                                    filter,
                                    transition,
                                    burnCaptions,
                                    nicheHint,
                                    startOffset,
                                )
                            },
                        )
                    }
                }
            }
        }

        // Active Generated Clip Preview + Editable Viral SEO + Export + Approval Controls
        if (activeClip != null) {
            item {
                var videoViewRef by remember(activeClip.localVideoPath) { mutableStateOf<VideoView?>(null) }
                DisposableEffect(activeClip.localVideoPath) {
                    onDispose { runCatching { videoViewRef?.stopPlayback() } }
                }

                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    accentPrimary = palette.mint,
                    accentSecondary = palette.primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("CLIP PREVIEW & APPROVAL", style = MaterialTheme.typography.labelMedium, color = palette.mint)
                        Text(
                            "${activeClip.ratio} • ${activeClip.quality} • ${activeClip.filterName} • ${activeClip.transitionName} • ${activeClip.durationSec}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary,
                        )
                        val mp4File = File(activeClip.localVideoPath)
                        if (mp4File.exists() && mp4File.length() > 1024L) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(9f / 11f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black)
                                    .border(1.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                            ) {
                                androidx.compose.runtime.key(activeClip.localVideoPath) {
                                    AndroidView(
                                        factory = { ctx ->
                                            VideoView(ctx).apply {
                                                val controller = MediaController(ctx)
                                                controller.setAnchorView(this)
                                                setMediaController(controller)
                                                setVideoURI(Uri.fromFile(mp4File))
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
                            }
                        }

                        val thumbFile = File(activeClip.localThumbnailPath)
                        if (thumbFile.exists()) {
                            AsyncImage(
                                model = thumbFile,
                                contentDescription = "Generated viral clip thumbnail",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                        }

                        OutlinedTextField(
                            value = editableTitle,
                            onValueChange = { editableTitle = it.take(70) },
                            label = { Text("SEO Title (${editableTitle.length}/70)") },
                            colors = fieldColors,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = editableDesc,
                            onValueChange = { editableDesc = it },
                            label = { Text("SEO Description") },
                            colors = fieldColors,
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = editableTags,
                            onValueChange = { editableTags = it },
                            label = { Text("SEO Tags (comma separated)") },
                            colors = fieldColors,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = editableHashtags,
                            onValueChange = { editableHashtags = it },
                            label = { Text("Viral Hashtags") },
                            colors = fieldColors,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        val updatedClip = activeClip.copy(
                            title = editableTitle.ifBlank { activeClip.title },
                            description = editableDesc,
                            tags = editableTags,
                            hashtags = editableHashtags,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidNeonButton(
                                text = "Copy SEO Pack",
                                icon = Icons.Rounded.ContentCopy,
                                accentStart = palette.amber,
                                accentEnd = palette.primary,
                                testTag = "autoclips_copy_seo_button",
                                onClick = {
                                    val seoPack = "Title: ${updatedClip.title}\n\n${updatedClip.description}\n\nTags: ${updatedClip.tags}\nHashtags: ${updatedClip.hashtags}"
                                    clipboard.setText(AnnotatedString(seoPack))
                                    onCopyToast("Full Viral SEO Pack copied!")
                                },
                                modifier = Modifier.weight(1f),
                            )
                            LiquidNeonButton(
                                text = "Save MP4",
                                icon = Icons.Rounded.SaveAlt,
                                accentStart = palette.primary,
                                accentEnd = palette.mint,
                                enabled = mp4File.exists(),
                                testTag = "autoclips_export_mp4_button",
                                onClick = { onExportClipMp4(updatedClip) },
                                modifier = Modifier.weight(0.9f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidNeonButton(
                                text = "Approve & Upload",
                                icon = Icons.Rounded.CloudUpload,
                                accentStart = palette.mint,
                                accentEnd = palette.primary,
                                enabled = !transient.isClipBusy,
                                testTag = "autoclips_approve_upload_button",
                                onClick = { onApproveUploadClip(updatedClip) },
                                modifier = Modifier.weight(1.15f),
                            )
                            LiquidNeonButton(
                                text = "Save / Schedule",
                                icon = Icons.Rounded.BookmarkAdd,
                                accentStart = palette.tertiary,
                                accentEnd = palette.primary,
                                onClick = {
                                    val twoHoursAhead = System.currentTimeMillis() + 2L * 3600_000L
                                    onSaveAndScheduleClip(updatedClip.copy(status = "SCHEDULED", scheduledAtMillis = twoHoursAhead))
                                    onOpenQueueTab()
                                },
                                modifier = Modifier.weight(0.95f),
                            )
                        }
                    }
                }
            }
        }
    }
}
