package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.docs.AppEncyclopedia
import com.example.data.docs.AppSelfAuditItem
import com.example.data.docs.EncyclopediaCategory
import com.example.data.docs.EncyclopediaEntry
import com.example.data.preferences.AppThemeMode
import com.example.data.preferences.AutomationSettings
import com.example.ui.MainTransientState
import com.example.ui.components.LiquidChip
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidNeonButton
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.paletteForTheme

data class StorageFootprint(
    val editedPhotosBytes: Long = 0L,
    val pdfStudioBytes: Long = 0L,
    val clipsBytes: Long = 0L,
    val modelsBytes: Long = 0L,
) {
    val cleanableCacheBytes: Long get() = editedPhotosBytes + pdfStudioBytes
    val totalStudioBytes: Long get() = editedPhotosBytes + pdfStudioBytes + clipsBytes + modelsBytes
}

@Composable
fun SettingsScreen(
    settings: AutomationSettings,
    transient: MainTransientState,
    videoCount: Int,
    clipCount: Int,
    chatCount: Int,
    logCount: Int,
    formatBytes: (Long) -> String,
    onSelectTheme: (AppThemeMode) -> Unit,
    onToggleReducedMotion: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleAdminBiometric: (Boolean) -> Unit,
    onRefreshFootprint: () -> Unit,
    onCleanTempCache: () -> Unit,
    onRunSelfAudit: () -> Unit,
    onExportBugReport: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenTutorial: () -> Unit,
    onOpenPremium: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val haptic = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(EncyclopediaCategory.ALL) }
    var expandedEntryIds by remember { mutableStateOf(setOf("lifecycle_open_to_upload")) }

    val filteredEntries = remember(selectedCategory, searchQuery) {
        AppEncyclopedia.filterEntries(selectedCategory, searchQuery)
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        item {
            Column {
                Text(
                    text = if (palette.isTerminalGrid) "SYS://SETTINGS_&_DEEP_DOCS" else "THEMES • PERFORMANCE • DEEP DOCS",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary,
                )
                Text("Settings & App Guide", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
                Text(
                    "Themes (Hacker Matrix included), speed controls, cache cleaner, self-audit, aur app ki har ek screen, button & analytics ki deep technical details.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        // 1. Developer Banner & Quick Shortcuts (About Sajan Rana + Tutorial + Vault)
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = palette.mint,
                accentSecondary = palette.primary,
                modifier = Modifier.fillMaxWidth().testTag("settings_developer_card"),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(palette.mint.copy(alpha = 0.16f))
                                .border(1.3.dp, palette.mint, CircleShape),
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.mint, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Built by ${DeveloperCredits.NAME}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text("${DeveloperCredits.PHONE}  •  ${DeveloperCredits.EMAIL}", style = MaterialTheme.typography.labelSmall, color = palette.mint)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidNeonButton(
                            text = "About & Credits",
                            icon = Icons.Rounded.Info,
                            accentStart = palette.mint,
                            accentEnd = palette.primary,
                            testTag = "settings_open_about_button",
                            onClick = onOpenAbout,
                            modifier = Modifier.weight(1f),
                        )
                        LiquidNeonButton(
                            text = "Tutorial",
                            icon = Icons.Rounded.PlayCircle,
                            accentStart = palette.primary,
                            accentEnd = palette.tertiary,
                            testTag = "settings_open_tutorial_button",
                            onClick = onOpenTutorial,
                            modifier = Modifier.weight(0.9f),
                        )
                    }
                }
            }
        }

        // 2. Theme Studio (Hacker Matrix, Liquid Obsidian, Synthwave, Stealth Gold)
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = palette.primary,
                accentSecondary = palette.secondary,
                modifier = Modifier.fillMaxWidth().testTag("settings_theme_studio_card"),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (settings.resolvedThemeMode() == AppThemeMode.HACKER_MATRIX) Icons.Rounded.Terminal else Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Theme Studio & Visual Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val preview = paletteForTheme(mode)
                            val selected = settings.resolvedThemeMode() == mode
                            Column(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .width(156.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(preview.cardTop, preview.voidBg),
                                        ),
                                    )
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) preview.primary else Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(18.dp),
                                    )
                                    .clickable {
                                        if (settings.hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        onSelectTheme(mode)
                                    }
                                    .padding(12.dp)
                                    .testTag("theme_option_${mode.name}"),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(preview.primary))
                                        Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(preview.secondary))
                                        Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(preview.tertiary))
                                    }
                                    if (selected) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Active theme", tint = preview.primary, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    text = mode.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = preview.textPrimary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = mode.tagline,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = preview.textSecondary,
                                    maxLines = 2,
                                )
                            }
                        }
                    }

                    // Performance & Haptics Toggles
                    SettingToggleRow(
                        icon = Icons.Rounded.Speed,
                        title = "Reduced Motion (Ultra-Smooth FPS)",
                        subtitle = "Disables heavy 60fps background metaball waves for faster scrolling & cooler battery.",
                        checked = settings.reducedMotion,
                        accent = palette.mint,
                        testTag = "settings_reduced_motion_switch",
                        onCheckedChange = onToggleReducedMotion,
                    )
                    SettingToggleRow(
                        icon = Icons.Rounded.Palette,
                        title = "Tactile Haptic Feedback",
                        subtitle = "Subtle vibration pulse when switching themes or applying quick repairs.",
                        checked = settings.hapticsEnabled,
                        accent = palette.primary,
                        testTag = "settings_haptics_switch",
                        onCheckedChange = onToggleHaptics,
                    )

                    // Vault Security Status
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, palette.amber.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = if (transient.isPremiumUnlocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = palette.amber,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text("Premium Vault Biometric Unlock", style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                            }
                            Text(
                                text = if (transient.isPremiumUnlocked)
                                    "Vault unlocked — toggle fingerprint / device PIN unlock for Admin Vault."
                                else
                                    "Locked — unlock Premium Vault first before changing security rules.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                            )
                        }
                        if (transient.isPremiumUnlocked) {
                            Switch(
                                checked = settings.adminBiometricEnabled,
                                onCheckedChange = onToggleAdminBiometric,
                                colors = SwitchDefaults.colors(checkedThumbColor = palette.amber, checkedTrackColor = palette.amber.copy(alpha = 0.3f)),
                                modifier = Modifier.testTag("settings_biometric_switch"),
                            )
                        } else {
                            LiquidChip(
                                label = "Unlock",
                                selected = false,
                                onClick = onOpenPremium,
                                accent = palette.amber,
                            )
                        }
                    }
                }
            }
        }

        // 3. Storage Footprint, Cache Cleaner & 12-Point Self-Audit
        item {
            val fp = transient.storageFootprint
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = palette.secondary,
                accentSecondary = palette.primary,
                modifier = Modifier.fillMaxWidth().testTag("settings_diagnostics_card"),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Storage, Cache & App Self-Audit", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        }
                        LiquidChip(
                            label = "Refresh",
                            selected = false,
                            onClick = onRefreshFootprint,
                            accent = palette.primary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FootprintStatTile("Photos Cache", formatBytes(fp.editedPhotosBytes), palette.tertiary, Modifier.weight(1f))
                        FootprintStatTile("PDF Cache", formatBytes(fp.pdfStudioBytes), palette.mint, Modifier.weight(1f))
                        FootprintStatTile("Clip Queue", formatBytes(fp.clipsBytes), palette.primary, Modifier.weight(1f))
                        FootprintStatTile("AI Models", formatBytes(fp.modelsBytes), palette.amber, Modifier.weight(1f))
                    }

                    Text(
                        text = "Room SQLite Records: $videoCount Shorts  •  $clipCount Queued Clips  •  $chatCount Chats  •  $logCount Logs",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidNeonButton(
                            text = "Clean Temp (${formatBytes(fp.cleanableCacheBytes)})",
                            icon = Icons.Rounded.CleaningServices,
                            accentStart = palette.secondary,
                            accentEnd = palette.amber,
                            testTag = "settings_clean_cache_button",
                            onClick = onCleanTempCache,
                            modifier = Modifier.weight(1f),
                        )
                        LiquidNeonButton(
                            text = "Run Self-Audit",
                            icon = Icons.Rounded.HealthAndSafety,
                            accentStart = palette.mint,
                            accentEnd = palette.primary,
                            testTag = "settings_run_audit_button",
                            onClick = onRunSelfAudit,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    LiquidNeonButton(
                        text = "Export Complete Diagnostics & Bug Report (.txt)",
                        icon = Icons.Rounded.BugReport,
                        accentStart = palette.primary,
                        accentEnd = palette.tertiary,
                        testTag = "settings_export_report_button",
                        onClick = onExportBugReport,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (transient.selfAuditResults.isNotEmpty()) {
                        val passedCount = transient.selfAuditResults.count { it.passed }
                        Text(
                            text = "SELF-AUDIT SCORE: $passedCount / ${transient.selfAuditResults.size} CHECKS HEALTHY",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (passedCount == transient.selfAuditResults.size) palette.mint else palette.amber,
                        )
                        transient.selfAuditResults.forEach { check ->
                            SelfAuditRow(check)
                        }
                    }
                }
            }
        }

        // 4. Deep App Encyclopedia & Tutorial Note Cards Header + Search + Category Filter
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = palette.primary,
                accentSecondary = palette.mint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoStories, contentDescription = null, tint = palette.primary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Complete App Encyclopedia & Note Cards", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text(
                                "Search any screen, button, analytics counter, AI model, code file, or setup guide (${filteredEntries.size} topics).",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search feature, button, code, analytics...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.primary) },
                        trailingIcon = if (searchQuery.isNotBlank()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = palette.textMuted)
                                }
                            }
                        } else null,
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("settings_encyclopedia_search"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EncyclopediaCategory.entries.forEach { cat ->
                            LiquidChip(
                                label = cat.label,
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                accent = palette.primary,
                                testTag = "encyclopedia_cat_${cat.name}",
                            )
                        }
                    }
                }
            }
        }

        // Encyclopedia & Note Cards List
        items(filteredEntries, key = { it.id }) { entry ->
            val isExpanded = entry.id in expandedEntryIds
            EncyclopediaEntryCard(
                entry = entry,
                expanded = isExpanded,
                onToggle = {
                    expandedEntryIds = if (isExpanded) expandedEntryIds - entry.id else expandedEntryIds + entry.id
                },
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = accent, checkedTrackColor = accent.copy(alpha = 0.35f)),
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun FootprintStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted, maxLines = 1)
    }
}

@Composable
private fun SelfAuditRow(item: AppSelfAuditItem) {
    val palette = LocalAppPalette.current
    val accent = if (item.passed) palette.mint else palette.amber
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (item.passed) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(item.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            Text(item.detail, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
    }
}

@Composable
private fun EncyclopediaEntryCard(
    entry: EncyclopediaEntry,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val accent = when (entry.category) {
        EncyclopediaCategory.LIFECYCLE -> palette.mint
        EncyclopediaCategory.TABS_SCREENS -> palette.primary
        EncyclopediaCategory.FEATURES_BUTTONS -> palette.tertiary
        EncyclopediaCategory.ANALYTICS -> palette.amber
        EncyclopediaCategory.AI_AND_TECH -> palette.secondary
        else -> palette.mint
    }
    LiquidGlassCard(
        cornerRadius = 20.dp,
        accentPrimary = accent,
        accentSecondary = palette.primary,
        onClick = onToggle,
        modifier = Modifier.fillMaxWidth().testTag("encyclopedia_card_${entry.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.badge, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = accent)
                    Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse details" else "Expand details",
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(entry.basicSummary, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.045f))
                            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("HOW TO ENABLE & USE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = palette.mint)
                        entry.howToEnable.forEachIndexed { idx, step ->
                            Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.045f))
                            .border(1.dp, palette.primary.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("DEEP TECHNICAL ARCHITECTURE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = palette.primary)
                        Text(entry.deepDetails, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Text("Location: ${entry.locationPath}", style = MaterialTheme.typography.labelSmall, color = palette.amber)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.mint.copy(alpha = 0.08f))
                            .border(1.dp, palette.mint.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                    ) {
                        Text("NOTE CARD • PRO TIP", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = palette.mint)
                        Text(entry.noteCardTip, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    }
                }
            }
        }
    }
}
