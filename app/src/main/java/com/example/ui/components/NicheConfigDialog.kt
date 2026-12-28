package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.NichePresets
import com.example.data.preferences.AutomationSettings
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val accentPalette = listOf(
    "#00F5FF" to "Cyan",
    "#A855F7" to "Violet",
    "#FF2A6D" to "Crimson",
    "#00FFA3" to "Mint",
    "#FFC857" to "Gold",
    "#FF8A3D" to "Amber",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NicheConfigDialog(
    current: AutomationSettings,
    onDismiss: () -> Unit,
    onSave: (niche: String, customPrompt: String, visualStyle: String, researchQuery: String, accentHex: String) -> Unit,
) {
    var selectedPreset by remember {
        mutableStateOf(
            if (current.contentNiche.isBlank()) "Science & Space"
            else NichePresets.all.firstOrNull { it.name.equals(current.contentNiche, ignoreCase = true) }?.name ?: "Custom",
        )
    }
    var customNicheName by remember {
        mutableStateOf(if (selectedPreset == "Custom") current.contentNiche else "")
    }
    var visualStyle by remember { mutableStateOf(current.visualStyle.ifBlank { "3D Render" }) }
    var researchQuery by remember { mutableStateOf(current.researchQuery.ifBlank { "space facts universe shorts" }) }
    var customInstructions by remember { mutableStateOf(current.customNichePrompt) }
    var accentHex by remember { mutableStateOf(current.thumbnailAccentHex.ifBlank { "#00F5FF" }) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LiquidGlassCard(
            cornerRadius = 28.dp,
            accentPrimary = NeonCyan,
            accentSecondary = NeonViolet,
            fillAlpha = 0.94f,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 20.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CHANNEL BLUEPRINT", style = MaterialTheme.typography.labelSmall, color = NeonCyan)
                        Text("Choose Your Video Niche", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("niche_dialog_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close niche dialog", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Tell Mr YouTube Auto exactly what kind of Shorts to create. Research, scripts, visuals, and thumbnails will all follow your selection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("1. Select Content Type", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NichePresets.all.forEach { preset ->
                            LiquidChip(
                                label = preset.name,
                                selected = selectedPreset == preset.name,
                                accent = runCatching { Color(android.graphics.Color.parseColor(preset.accentHex)) }.getOrDefault(NeonCyan),
                                testTag = "niche_preset_${preset.name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                                onClick = {
                                    selectedPreset = preset.name
                                    visualStyle = preset.defaultStyle
                                    accentHex = preset.accentHex
                                    if (preset.sampleQuery.isNotBlank()) {
                                        researchQuery = preset.sampleQuery
                                    }
                                },
                            )
                        }
                    }

                    if (selectedPreset == "Custom") {
                        OutlinedTextField(
                            value = customNicheName,
                            onValueChange = { customNicheName = it },
                            label = { Text("Custom Niche Name (e.g., Origami Tutorials)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("custom_niche_name_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyan,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                            ),
                        )
                    }

                    Text("2. Select Visual Style", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NichePresets.visualStyles.forEach { style ->
                            LiquidChip(
                                label = style,
                                selected = visualStyle == style,
                                accent = NeonViolet,
                                onClick = { visualStyle = style },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = researchQuery,
                        onValueChange = { researchQuery = it },
                        label = { Text("Trending Research Query (for yt-dlp)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("niche_research_query_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonMint,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )

                    OutlinedTextField(
                        value = customInstructions,
                        onValueChange = { customInstructions = it },
                        label = { Text("Tone & Script Instructions (Optional)") },
                        placeholder = { Text("e.g., Fast hook in 2s, calm voice, end with a question") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("niche_instructions_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )

                    Text("3. Thumbnail Accent Color", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        accentPalette.forEach { (hex, label) ->
                            val c = Color(android.graphics.Color.parseColor(hex))
                            val selected = accentHex.equals(hex, ignoreCase = true)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { accentHex = hex },
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.2f),
                                            shape = CircleShape,
                                        ),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) TextPrimary else TextMuted,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                val effectiveNiche = if (selectedPreset == "Custom") customNicheName.trim() else selectedPreset
                LiquidNeonButton(
                    text = "Save Channel Blueprint",
                    icon = Icons.Rounded.AutoAwesome,
                    accentStart = NeonCyan,
                    accentEnd = NeonMint,
                    enabled = effectiveNiche.isNotBlank(),
                    testTag = "save_niche_blueprint_button",
                    onClick = {
                        onSave(effectiveNiche, customInstructions, visualStyle, researchQuery, accentHex)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
