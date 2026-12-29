package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.engine.AutoClipsEngine
import com.example.data.engine.ClipQuality
import com.example.data.engine.ClipRatio
import com.example.data.local.ClipQueueEntity
import com.example.data.preferences.AutomationSettings
import com.example.ui.MainTransientState
import com.example.ui.components.LiquidChip
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidNeonButton
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.NeonCrimson
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ClipQueueAndRandomScreen(
    settings: AutomationSettings,
    transient: MainTransientState,
    clipQueue: List<ClipQueueEntity>,
    onConfigureRandomAutoPilot: (enabled: Boolean, hour: Int, minute: Int, ratio: ClipRatio, quality: ClipQuality, customNiche: String) -> Unit,
    onRunRandomCycleNow: () -> Unit,
    onUpdateClip: (ClipQueueEntity) -> Unit,
    onUploadClip: (ClipQueueEntity) -> Unit,
    onExportClipMp4: (ClipQueueEntity) -> Unit,
    onDeleteClip: (ClipQueueEntity) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    var queueFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }
    var selectedClip by remember { mutableStateOf<ClipQueueEntity?>(null) }

    var randomEnabled by remember(settings.randomAutoPilotEnabled) { mutableStateOf(settings.randomAutoPilotEnabled) }
    var randomHour by remember(settings.randomAutoPilotHour) { mutableIntStateOf(settings.randomAutoPilotHour) }
    var randomMinute by remember(settings.randomAutoPilotMinute) { mutableIntStateOf(settings.randomAutoPilotMinute) }
    var customNicheInput by remember(settings.contentNiche) {
        mutableStateOf(settings.contentNiche.ifBlank { AutoClipsEngine.randomViralNiches.first() })
    }
    var randomRatio by remember(settings.randomPreferredRatio) {
        mutableStateOf(ClipRatio.entries.firstOrNull { it.value == settings.randomPreferredRatio } ?: ClipRatio.R_9_16)
    }
    var randomQuality by remember(settings.randomPreferredQuality) {
        mutableStateOf(ClipQuality.entries.firstOrNull { it.value == settings.randomPreferredQuality } ?: ClipQuality.Q_1080)
    }

    val savedCount = remember(clipQueue) { clipQueue.count { it.status.equals("SAVED", ignoreCase = true) } }
    val scheduledCount = remember(clipQueue) { clipQueue.count { it.status.equals("SCHEDULED", ignoreCase = true) } }
    val uploadedCount = remember(clipQueue) { clipQueue.count { it.status.equals("UPLOADED", ignoreCase = true) } }
    val totalDurationSec = remember(clipQueue) { clipQueue.sumOf { it.durationSec } }

    val filteredClips = remember(clipQueue, queueFilter, searchQuery) {
        val cleanQ = searchQuery.trim().lowercase()
        clipQueue.filter { clip ->
            val stOk = queueFilter == "ALL" || clip.status.equals(queueFilter, ignoreCase = true)
            val qOk = cleanQ.isBlank() ||
                clip.title.lowercase().contains(cleanQ) ||
                clip.tags.lowercase().contains(cleanQ) ||
                clip.hashtags.lowercase().contains(cleanQ)
            stOk && qOk
        }
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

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
                Text("RANDOM NICHE AUTO-PILOT & QUEUE", style = MaterialTheme.typography.labelMedium, color = palette.tertiary)
                Text("Clip Queue & Auto", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
            }
        }

        // Queue Analytics Summary Strip
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QueueMetricPill("Saved", savedCount.toString(), palette.primary, Modifier.weight(1f))
                QueueMetricPill("Scheduled", scheduledCount.toString(), palette.amber, Modifier.weight(1f))
                QueueMetricPill("Uploaded", uploadedCount.toString(), palette.mint, Modifier.weight(1f))
                QueueMetricPill("Runtime", "${totalDurationSec}s", palette.tertiary, Modifier.weight(1f))
            }
        }

        // Random Viral Auto-Pilot Card
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = palette.tertiary,
                accentSecondary = palette.primary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Random Niche Auto-Pilot", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text(
                                "Auto-writes Channel Bio, Keywords & Tags + finds viral niche videos, clips <=60s with filter/captions & drops daily at %02d:%02d.".format(randomHour, randomMinute),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                        }
                        Switch(
                            checked = randomEnabled,
                            onCheckedChange = { enabled ->
                                randomEnabled = enabled
                                onConfigureRandomAutoPilot(enabled, randomHour, randomMinute, randomRatio, randomQuality, customNicheInput)
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = palette.mint, checkedTrackColor = palette.mint.copy(alpha = 0.35f)),
                            modifier = Modifier.testTag("random_autopilot_switch"),
                        )
                    }

                    OutlinedTextField(
                        value = customNicheInput,
                        onValueChange = { customNicheInput = it },
                        label = { Text("Channel Niche Focus for Auto-Pilot") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("random_niche_input"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AutoClipsEngine.randomViralNiches.forEach { nichePreset ->
                            LiquidChip(
                                label = nichePreset,
                                selected = customNicheInput.equals(nichePreset, ignoreCase = true),
                                onClick = { customNicheInput = nichePreset },
                                accent = palette.tertiary,
                            )
                        }
                    }

                    Text("Daily Drop Time & Format", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(Pair(9, 0) to "9:00 AM", Pair(18, 30) to "6:30 PM", Pair(20, 0) to "8:00 PM", Pair(21, 30) to "9:30 PM").forEach { (hm, label) ->
                            LiquidChip(
                                label = label,
                                selected = randomHour == hm.first && randomMinute == hm.second,
                                onClick = {
                                    randomHour = hm.first
                                    randomMinute = hm.second
                                    onConfigureRandomAutoPilot(randomEnabled, randomHour, randomMinute, randomRatio, randomQuality, customNicheInput)
                                },
                                accent = palette.primary,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ClipRatio.entries.forEach { r ->
                            LiquidChip(
                                label = r.value,
                                selected = randomRatio == r,
                                onClick = {
                                    randomRatio = r
                                    onConfigureRandomAutoPilot(randomEnabled, randomHour, randomMinute, randomRatio, randomQuality, customNicheInput)
                                },
                                accent = palette.tertiary,
                            )
                        }
                        ClipQuality.entries.forEach { q ->
                            LiquidChip(
                                label = q.value,
                                selected = randomQuality == q,
                                onClick = {
                                    randomQuality = q
                                    onConfigureRandomAutoPilot(randomEnabled, randomHour, randomMinute, randomRatio, randomQuality, customNicheInput)
                                },
                                accent = palette.amber,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidNeonButton(
                            text = "Setup Channel SEO Kit",
                            icon = Icons.Rounded.AutoAwesome,
                            accentStart = palette.tertiary,
                            accentEnd = palette.primary,
                            testTag = "setup_channel_seo_button",
                            onClick = { onConfigureRandomAutoPilot(randomEnabled, randomHour, randomMinute, randomRatio, randomQuality, customNicheInput) },
                            modifier = Modifier.weight(1f),
                        )
                        LiquidNeonButton(
                            text = if (transient.isClipBusy) "Running..." else "Run Random Cycle Now",
                            icon = Icons.Rounded.Schedule,
                            accentStart = palette.mint,
                            accentEnd = palette.primary,
                            enabled = !transient.isClipBusy,
                            testTag = "run_random_cycle_button",
                            onClick = onRunRandomCycleNow,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    val kitText = transient.latestChannelSeoKit?.let {
                        "Niche: ${it.niche}\nChannel Bio: ${it.channelBio}\nChannel Keywords: ${it.channelKeywords}\nDefault Tags: ${it.defaultUploadTags}\nHashtags: ${it.defaultHashtags}"
                    } ?: settings.randomChannelKitSummary
                    if (kitText.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .border(1.dp, palette.tertiary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("CHANNEL SEO KIT (COPY TO YOUTUBE STUDIO)", style = MaterialTheme.typography.labelSmall, color = palette.tertiary)
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("YouTube Channel SEO Kit", kitText))
                                    },
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Channel SEO Kit", tint = palette.primary)
                                }
                            }
                            Text(kitText, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        }
                    }
                }
            }
        }

        // Queue Search & Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search Queue by title, tag or #hashtag") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.primary) },
                    trailingIcon = if (searchQuery.isNotBlank()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear queue search", tint = palette.textMuted)
                            }
                        }
                    } else null,
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("queue_search_input"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("ALL", "SAVED", "SCHEDULED", "UPLOADED", "FAILED").forEach { st ->
                        val count = if (st == "ALL") clipQueue.size else clipQueue.count { it.status.equals(st, ignoreCase = true) }
                        if (st != "FAILED" || count > 0) {
                            LiquidChip(
                                label = "$st ($count)",
                                selected = queueFilter == st,
                                onClick = { queueFilter = st },
                                accent = when (st) {
                                    "SCHEDULED" -> palette.amber
                                    "UPLOADED" -> palette.mint
                                    "FAILED" -> NeonCrimson
                                    else -> palette.primary
                                },
                            )
                        }
                    }
                }
            }
        }

        if (filteredClips.isEmpty()) {
            item {
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    accentPrimary = palette.primary,
                    accentSecondary = palette.tertiary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = palette.primary, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            if (searchQuery.isNotBlank()) "No Matching Clips Found" else "Clip Queue is Empty",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary,
                        )
                        Text(
                            "Auto Clips tab se koi video/channel clip banao ya Random Auto-Pilot run karo — sab edited clips & SEO metadata yaha save aur schedule honge.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        } else {
            items(filteredClips, key = { it.id }) { clip ->
                val statusAccent = when (clip.status.uppercase()) {
                    "UPLOADED" -> palette.mint
                    "SCHEDULED" -> palette.amber
                    "FAILED" -> NeonCrimson
                    else -> palette.primary
                }
                LiquidGlassCard(
                    cornerRadius = 20.dp,
                    accentPrimary = statusAccent,
                    accentSecondary = palette.tertiary,
                    onClick = { selectedClip = clip },
                    modifier = Modifier.fillMaxWidth().testTag("clip_queue_item_${clip.id}"),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${clip.status} • ${clip.ratio} • ${clip.quality} • ${clip.durationSec}s",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusAccent,
                            )
                            Icon(Icons.Rounded.PlayCircle, contentDescription = "Open clip", tint = palette.primary, modifier = Modifier.size(20.dp))
                        }
                        Text(clip.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        Text("${clip.filterName} • ${clip.hashtags}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary, maxLines = 1)
                        if (clip.scheduledAtMillis > 0L) {
                            Text("Scheduled: ${dateFmt.format(Date(clip.scheduledAtMillis))}", style = MaterialTheme.typography.labelSmall, color = palette.amber)
                        }
                    }
                }
            }
        }
    }

    selectedClip?.let { clip ->
        ClipInspectorDialog(
            clip = clip,
            onDismiss = { selectedClip = null },
            onSave = { updated ->
                onUpdateClip(updated)
                selectedClip = null
            },
            onUploadNow = { updated ->
                onUploadClip(updated)
                selectedClip = null
            },
            onExportMp4 = { updated -> onExportClipMp4(updated) },
            onDelete = {
                onDeleteClip(clip)
                selectedClip = null
            },
        )
    }
}

@Composable
private fun QueueMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, maxLines = 1)
    }
}

@Composable
private fun ClipInspectorDialog(
    clip: ClipQueueEntity,
    onDismiss: () -> Unit,
    onSave: (ClipQueueEntity) -> Unit,
    onUploadNow: (ClipQueueEntity) -> Unit,
    onExportMp4: (ClipQueueEntity) -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalAppPalette.current
    var title by remember(clip.id) { mutableStateOf(clip.title) }
    var desc by remember(clip.id) { mutableStateOf(clip.description) }
    var tags by remember(clip.id) { mutableStateOf(clip.tags) }
    var hashtags by remember(clip.id) { mutableStateOf(clip.hashtags) }
    var scheduleHoursAhead by remember { mutableIntStateOf(2) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    DisposableEffect(Unit) {
        onDispose { runCatching { videoViewRef?.stopPlayback() } }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.primary,
        unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        focusedLabelColor = palette.primary,
        unfocusedLabelColor = palette.textMuted,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LiquidGlassCard(
            cornerRadius = 26.dp,
            accentPrimary = palette.primary,
            accentSecondary = palette.tertiary,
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
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Edit, Schedule or Upload Clip", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close clip editor", tint = palette.textSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val file = File(clip.localVideoPath)
                    if (file.exists() && file.length() > 1024L) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(9f / 10f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black),
                        ) {
                            androidx.compose.runtime.key(clip.id, clip.localVideoPath) {
                                AndroidView(
                                    factory = { ctx ->
                                        VideoView(ctx).apply {
                                            val mc = MediaController(ctx)
                                            mc.setAnchorView(this)
                                            setMediaController(mc)
                                            setVideoURI(Uri.fromFile(file))
                                            setOnPreparedListener { mp -> mp.isLooping = true; start() }
                                            videoViewRef = this
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it.take(70) }, label = { Text("SEO Title") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, colors = fieldColors, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = hashtags, onValueChange = { hashtags = it }, label = { Text("Hashtags") }, colors = fieldColors, modifier = Modifier.fillMaxWidth())

                    Text("Auto-Upload Schedule Delay", style = MaterialTheme.typography.labelMedium, color = palette.amber)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "+1h", 3 to "+3h", 12 to "+12h", 24 to "+24h").forEach { (h, lbl) ->
                            LiquidChip(label = lbl, selected = scheduleHoursAhead == h, onClick = { scheduleHoursAhead = h }, accent = palette.amber)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val updated = clip.copy(
                    title = title.ifBlank { clip.title },
                    description = desc,
                    tags = tags,
                    hashtags = hashtags,
                    status = "SCHEDULED",
                    scheduledAtMillis = System.currentTimeMillis() + scheduleHoursAhead * 3600_000L,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidNeonButton(
                        text = "Schedule",
                        icon = Icons.Rounded.Schedule,
                        accentStart = palette.amber,
                        accentEnd = palette.tertiary,
                        onClick = { onSave(updated) },
                        modifier = Modifier.weight(1f),
                    )
                    LiquidNeonButton(
                        text = "Upload",
                        icon = Icons.Rounded.CloudUpload,
                        accentStart = palette.mint,
                        accentEnd = palette.primary,
                        onClick = { onUploadNow(updated) },
                        modifier = Modifier.weight(1f),
                    )
                    if (File(clip.localVideoPath).exists()) {
                        IconButton(onClick = { onExportMp4(updated) }) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = "Save MP4 to device", tint = palette.primary)
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete clip", tint = NeonCrimson)
                    }
                }
            }
        }
    }
}
