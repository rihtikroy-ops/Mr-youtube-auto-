package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import coil.compose.AsyncImage
import com.example.data.engine.CopilotFixAction
import com.example.data.engine.PhotoCropAspect
import com.example.data.local.ChatMessageEntity
import com.example.ui.MainTransientState
import com.example.ui.components.LiquidChip
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidNeonButton
import com.example.ui.theme.LocalAppPalette
import java.io.File

@Composable
fun AiStudioCopilotScreen(
    transient: MainTransientState,
    chatMessages: List<ChatMessageEntity>,
    onSendChat: (String) -> Unit,
    onClearChat: () -> Unit,
    onExecuteFix: (CopilotFixAction) -> Unit,
    onPickPhoto: () -> Unit,
    onEditPhoto: (prompt: String, crop: PhotoCropAspect, rotateDeg: Int) -> Unit,
    onResetPhotoEdit: () -> Unit,
    onSaveEditedPhoto: () -> Unit,
    onGeneratePdf: (title: String, body: String) -> Unit,
    onPickExistingPdf: () -> Unit,
    onEditExistingPdf: (note: String, watermark: String) -> Unit,
    onSaveGeneratedPdf: () -> Unit,
    onOpenAiAgentTab: () -> Unit,
    onCopyToast: (String) -> Unit,
) {
    val palette = LocalAppPalette.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var mode by remember { mutableIntStateOf(0) } // 0: AI Chat & Fix, 1: Photo Editor, 2: PDF Studio
    var chatInput by remember { mutableStateOf("") }
    var photoPrompt by remember { mutableStateOf("neon cyberpunk glow contrast text 'VIRAL NOW'") }
    var photoCrop by remember { mutableStateOf(PhotoCropAspect.ORIGINAL) }
    var photoRotateDeg by remember { mutableIntStateOf(0) }
    var pdfTitle by remember { mutableStateOf("YouTube Growth & Automation Brief") }
    var pdfBody by remember { mutableStateOf("1. Hook viewers in first 2 seconds.\n2. Publish daily viral clips in 9:16 1080p.\n3. Optimize SEO title, description & hashtags.") }
    var pdfEditWatermark by remember { mutableStateOf("MR YOUTUBE STUDIO") }
    var pdfIsEditMode by remember { mutableStateOf(false) }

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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("OFFLINE QWEN STUDIO", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                Text("AI Copilot & Tools", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidChip(
                        label = "AI Chat & Fix",
                        selected = mode == 0,
                        onClick = { mode = 0 },
                        accent = palette.primary,
                        testTag = "copilot_mode_chat",
                    )
                    LiquidChip(
                        label = "Photo Editor",
                        selected = mode == 1,
                        onClick = { mode = 1 },
                        accent = palette.tertiary,
                        testTag = "copilot_mode_photo",
                    )
                    LiquidChip(
                        label = "PDF Studio",
                        selected = mode == 2,
                        onClick = { mode = 2 },
                        accent = palette.mint,
                        testTag = "copilot_mode_pdf",
                    )
                    LiquidChip(
                        label = if (transient.bridgeHealth.qwenReady) "Qwen 3B: READY" else "Install AI Agent",
                        selected = false,
                        onClick = onOpenAiAgentTab,
                        accent = palette.amber,
                        testTag = "copilot_install_agent_chip",
                    )
                }
            }
        }

        if (mode == 0) {
            item {
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    accentPrimary = palette.primary,
                    accentSecondary = palette.mint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Chat, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (transient.bridgeHealth.online && transient.bridgeHealth.qwenReady)
                                        "Qwen 2.5 3B Offline Chat + App Fixer"
                                    else
                                        "Offline AI Copilot + Prompt Self-Fixer",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                )
                            }
                            IconButton(onClick = onClearChat, modifier = Modifier.testTag("copilot_clear_chat")) {
                                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear chat history", tint = palette.textSecondary)
                            }
                        }
                        Text(
                            text = "Kuch bhi pucho, viral scripts/SEO banwao, ya bas likho 'fix error' / 'kisme kya dikkat hai' — AI diagnose karke 1-tap me fix kar dega.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "Check errors & fix app",
                                "Enable hybrid mode without Termux",
                                "Write viral tech script",
                                "How do Auto Clips work?",
                            ).forEach { chip ->
                                LiquidChip(
                                    label = chip,
                                    selected = false,
                                    onClick = { onSendChat(chip) },
                                    accent = palette.mint,
                                )
                            }
                        }
                    }
                }
            }

            if (chatMessages.isEmpty()) {
                item {
                    LiquidGlassCard(
                        cornerRadius = 18.dp,
                        accentPrimary = palette.tertiary,
                        accentSecondary = palette.primary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Namaste! Mai aapka offline AI Copilot hu. Neeche prompt type karo — app ka koi issue fix karwana ho, SEO chahiye ho, ya kisi feature ke baare me puchna ho!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(chatMessages, key = { it.id }) { msg ->
                    val isUser = msg.role == "USER"
                    val isFix = msg.role == "SYSTEM_FIX"
                    val accent = when {
                        isUser -> palette.primary
                        isFix -> palette.amber
                        else -> palette.mint
                    }
                    LiquidGlassCard(
                        cornerRadius = 18.dp,
                        accentPrimary = accent,
                        accentSecondary = palette.tertiary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = when {
                                        isUser -> "YOU"
                                        isFix -> "AI DIAGNOSTIC & AUTO-FIX"
                                        else -> "QWEN COPILOT"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                )
                                if (!isUser) {
                                    Row {
                                        IconButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(msg.text))
                                                onCopyToast("AI reply copied!")
                                            },
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy reply", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = {
                                                onGeneratePdf("AI Copilot Notes", msg.text)
                                                mode = 2
                                            },
                                        ) {
                                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export reply as PDF", tint = palette.mint, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            Text(msg.text, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                            if (isFix && msg.attachmentType != "NONE") {
                                val action = CopilotFixAction.entries.firstOrNull { it.name == msg.attachmentType }
                                if (action != null && action != CopilotFixAction.NONE) {
                                    LiquidNeonButton(
                                        text = "Apply: ${action.label}",
                                        icon = Icons.Rounded.Build,
                                        accentStart = palette.amber,
                                        accentEnd = palette.mint,
                                        onClick = { onExecuteFix(action) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                LiquidGlassCard(
                    cornerRadius = 20.dp,
                    accentPrimary = palette.primary,
                    accentSecondary = palette.tertiary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = chatInput,
                            onValueChange = { chatInput = it },
                            placeholder = { Text("Ask Qwen or type 'fix error'...") },
                            colors = fieldColors,
                            maxLines = 3,
                            modifier = Modifier.weight(1f).testTag("copilot_chat_input"),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        if (transient.isChatBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = palette.primary, strokeWidth = 2.5.dp)
                        } else {
                            IconButton(
                                onClick = {
                                    val txt = chatInput
                                    chatInput = ""
                                    onSendChat(txt)
                                },
                                modifier = Modifier.testTag("copilot_send_button"),
                            ) {
                                Icon(Icons.Rounded.Send, contentDescription = "Send prompt", tint = palette.primary)
                            }
                        }
                    }
                }
            }
        } else if (mode == 1) {
            // Photo Prompt Editor (Crop Ratio + Rotate 90° + Color Grading + Text Overlay)
            item {
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    accentPrimary = palette.tertiary,
                    accentSecondary = palette.primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("OFFLINE PROMPT PHOTO EDITOR", style = MaterialTheme.typography.labelMedium, color = palette.tertiary)
                        Text(
                            "Gallery se photo choose karo, aspect crop (9:16/1:1/16:9) ya Rotate 90° set karo, filter prompt likho (neon glow, dark moody, vintage, B&W, text 'WATCH NOW') aur JPG save karo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidNeonButton(
                                text = if (transient.selectedPhotoUri != null) "Change Photo" else "Pick Photo",
                                icon = Icons.Rounded.Image,
                                accentStart = palette.primary,
                                accentEnd = palette.tertiary,
                                testTag = "photo_pick_button",
                                onClick = onPickPhoto,
                                modifier = Modifier.weight(1.2f),
                            )
                            if (transient.editedPhotoPath != null) {
                                LiquidNeonButton(
                                    text = "Undo Edit",
                                    icon = Icons.Rounded.Refresh,
                                    accentStart = palette.amber,
                                    accentEnd = palette.secondary,
                                    onClick = {
                                        photoCrop = PhotoCropAspect.ORIGINAL
                                        photoRotateDeg = 0
                                        onResetPhotoEdit()
                                    },
                                    modifier = Modifier.weight(0.8f),
                                )
                            }
                        }

                        Text("Crop Ratio & Rotation (${photoRotateDeg}°)", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PhotoCropAspect.entries.forEach { aspect ->
                                LiquidChip(
                                    label = aspect.label,
                                    selected = photoCrop == aspect,
                                    onClick = { photoCrop = aspect },
                                    accent = palette.primary,
                                    testTag = "photo_crop_${aspect.name}",
                                )
                            }
                            LiquidChip(
                                label = "Rotate +90° (${photoRotateDeg}°)",
                                selected = photoRotateDeg != 0,
                                onClick = { photoRotateDeg = (photoRotateDeg + 90) % 360 },
                                accent = palette.amber,
                                testTag = "photo_rotate_button",
                            )
                        }

                        OutlinedTextField(
                            value = photoPrompt,
                            onValueChange = { photoPrompt = it },
                            label = { Text("Edit Prompt") },
                            colors = fieldColors,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("photo_edit_prompt_input"),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "neon glow sharp contrast text 'VIRAL'",
                                "dark moody cinematic vignette",
                                "vintage retro warm film look",
                                "black and white dramatic contrast",
                            ).forEach { preset ->
                                LiquidChip(
                                    label = preset.take(22),
                                    selected = false,
                                    onClick = { photoPrompt = preset },
                                    accent = palette.tertiary,
                                )
                            }
                        }
                        LiquidNeonButton(
                            text = if (transient.isPhotoBusy) "Editing Photo..." else "Apply AI Prompt Edit",
                            icon = Icons.Rounded.AutoFixHigh,
                            accentStart = palette.tertiary,
                            accentEnd = palette.mint,
                            enabled = !transient.isPhotoBusy && transient.selectedPhotoUri != null,
                            testTag = "photo_apply_edit_button",
                            onClick = { onEditPhoto(photoPrompt, photoCrop, photoRotateDeg) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        val previewModel: Any? = transient.editedPhotoPath?.let(::File)?.takeIf { it.exists() } ?: transient.selectedPhotoUri
                        if (previewModel != null) {
                            AsyncImage(
                                model = previewModel,
                                contentDescription = "Photo editor preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.Black.copy(alpha = 0.5f))
                                    .border(1.dp, palette.primary.copy(alpha = 0.4f), RoundedCornerShape(16.dp)),
                            )
                        }
                        transient.photoEditSummary?.let { sum ->
                            Text("Applied: $sum", style = MaterialTheme.typography.labelSmall, color = palette.mint)
                        }
                        if (transient.editedPhotoPath != null) {
                            LiquidNeonButton(
                                text = "Save Edited JPG to Device",
                                icon = Icons.Rounded.SaveAlt,
                                accentStart = palette.mint,
                                accentEnd = palette.primary,
                                testTag = "photo_save_button",
                                onClick = onSaveEditedPhoto,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        } else {
            // PDF Create / Edit Studio
            item {
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    accentPrimary = palette.mint,
                    accentSecondary = palette.primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("OFFLINE PDF CREATE & EDIT STUDIO", style = MaterialTheme.typography.labelMedium, color = palette.mint)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidChip(
                                label = "Create New PDF",
                                selected = !pdfIsEditMode,
                                onClick = { pdfIsEditMode = false },
                                accent = palette.mint,
                                testTag = "pdf_mode_create",
                            )
                            LiquidChip(
                                label = "Edit Existing PDF",
                                selected = pdfIsEditMode,
                                onClick = { pdfIsEditMode = true },
                                accent = palette.primary,
                                testTag = "pdf_mode_edit",
                            )
                        }
                        if (!pdfIsEditMode) {
                            OutlinedTextField(
                                value = pdfTitle,
                                onValueChange = { pdfTitle = it },
                                label = { Text("PDF Document Title") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("pdf_title_input"),
                            )
                        } else {
                            LiquidNeonButton(
                                text = if (transient.selectedPdfUri != null) "Change Picked PDF" else "Pick Existing PDF File",
                                icon = Icons.Rounded.PictureAsPdf,
                                accentStart = palette.primary,
                                accentEnd = palette.tertiary,
                                testTag = "pdf_pick_button",
                                onClick = onPickExistingPdf,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = pdfEditWatermark,
                                onValueChange = { pdfEditWatermark = it },
                                label = { Text("Optional Watermark Stamp on Pages") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        OutlinedTextField(
                            value = pdfBody,
                            onValueChange = { pdfBody = it },
                            label = { Text(if (pdfIsEditMode) "Add Edited / Summary Page Content" else "Prompt / Document Text") },
                            colors = fieldColors,
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth().testTag("pdf_body_input"),
                        )
                        LiquidNeonButton(
                            text = when {
                                transient.isPdfBusy -> "Building PDF..."
                                pdfIsEditMode -> "Edit & Rebuild PDF"
                                else -> "Generate Offline PDF"
                            },
                            icon = Icons.Rounded.Description,
                            accentStart = palette.mint,
                            accentEnd = palette.primary,
                            enabled = !transient.isPdfBusy && (!pdfIsEditMode || transient.selectedPdfUri != null),
                            testTag = "pdf_generate_button",
                            onClick = {
                                if (pdfIsEditMode) onEditExistingPdf(pdfBody, pdfEditWatermark)
                                else onGeneratePdf(pdfTitle, pdfBody)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        transient.pdfSummary?.let { sum ->
                            Text(sum, style = MaterialTheme.typography.labelMedium, color = palette.mint)
                        }
                        val pdfThumb = transient.generatedPdfPreviewPath?.let(::File)?.takeIf { it.exists() }
                        if (pdfThumb != null) {
                            AsyncImage(
                                model = pdfThumb,
                                contentDescription = "PDF Page 1 preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.75f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White)
                                    .border(1.dp, palette.mint.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                            )
                        }
                        if (transient.generatedPdfPath != null) {
                            LiquidNeonButton(
                                text = "Save PDF to Device",
                                icon = Icons.Rounded.SaveAlt,
                                accentStart = palette.primary,
                                accentEnd = palette.mint,
                                testTag = "pdf_save_button",
                                onClick = onSaveGeneratedPdf,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
