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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AutomationSettings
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

private val githubRepos = listOf(
    "ggerganov/llama.cpp" to "Qwen 2.5 3B GGUF CPU/ARM64 runtime",
    "rhasspy/piper" to "Offline neural TTS voiceover (.wav)",
    "ggerganov/whisper.cpp" to "Fast offline speech-to-SRT subtitles",
    "leejet/stable-diffusion.cpp" to "Quantized SD 1.5 vertical scene visuals",
    "yt-dlp/yt-dlp" to "Trending niche Shorts research (zero API fee)",
    "FFmpeg/FFmpeg" to "Ken Burns, vignette, optional BGM & SRT burn-in",
    "Termux/termux-app" to "On-device Linux engine powering the bridge",
)

@Composable
fun SetupGuideScreen(
    settings: AutomationSettings,
    onImportClientSecret: () -> Unit,
    onConnectYouTube: () -> Unit,
    onSubmitManualOAuthCode: (String) -> Unit,
    onDisconnectYouTube: () -> Unit,
    onUpdateBridgeUrl: (String) -> Unit,
    onUpdatePartTwoThreshold: (Long) -> Unit,
    onUpdateBgmPath: (String) -> Unit,
    onPreviewScript: (String) -> Unit,
    onExportScript: (String) -> Unit,
    onOpenTutorial: () -> Unit,
    onOpenAbout: () -> Unit,
    onShowInfo: (InfoGuideTopic) -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var bridgeUrl by remember(settings.termuxBridgeUrl) { mutableStateOf(settings.termuxBridgeUrl) }
    var thresholdText by remember(settings.partTwoViewThreshold) { mutableStateOf(settings.partTwoViewThreshold.toString()) }
    var bgmPath by remember(settings.customBgmPath) { mutableStateOf(settings.customBgmPath) }
    var manualOAuthInput by remember { mutableStateOf("") }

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
                    Text("ZERO-COST CONFIGURATION", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                    Text("OAuth & Setup Hub", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                }
                IconButton(onClick = onOpenTutorial, modifier = Modifier.testTag("setup_open_tutorial_button")) {
                    Icon(Icons.Rounded.HelpOutline, contentDescription = "Open full tutorial", tint = NeonCyan)
                }
            }
        }

        // YouTube OAuth 2.0 Card WITH FULL STEP-BY-STEP (i) INFO ICONS
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = if (settings.youtubeConnected) NeonMint else NeonCrimson,
                accentSecondary = NeonViolet,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = if (settings.youtubeConnected) NeonMint else NeonCrimson,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("YouTube Data API v3 (OAuth 2.0)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        LiquidInfoButton(topic = InfoGuideTopic.YOUTUBE_OAUTH, onClick = onShowInfo)
                    }

                    Text(
                        text = if (settings.youtubeConnected) {
                            "Connected: ${settings.youtubeChannelTitle} (token auto-refresh enabled)"
                        } else {
                            "Not sure what this is? Tap the (i) icon above for a beginner step-by-step Google Cloud setup guide (100% free, no billing card needed)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Copyable Redirect URI with its own (i) info button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Redirect URI", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            Text(settings.oauthRedirectUri, style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                        }
                        LiquidInfoButton(topic = InfoGuideTopic.REDIRECT_URI, onClick = onShowInfo)
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(settings.oauthRedirectUri)) },
                            modifier = Modifier.testTag("copy_redirect_uri_button"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy redirect URI", tint = NeonCyan)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    if (settings.oauthClientId.isNotBlank()) {
                        Text(
                            text = "Imported Client ID: ${settings.oauthClientId.take(26)}...",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonMint,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidNeonButton(
                            text = "Import JSON",
                            icon = Icons.Rounded.UploadFile,
                            accentStart = NeonViolet,
                            accentEnd = NeonCyan,
                            testTag = "import_client_secret_button",
                            onClick = onImportClientSecret,
                            modifier = Modifier.weight(1f),
                        )
                        if (settings.youtubeConnected) {
                            LiquidNeonButton(
                                text = "Disconnect",
                                icon = Icons.Rounded.Logout,
                                accentStart = NeonCrimson,
                                accentEnd = NeonAmber,
                                testTag = "disconnect_youtube_button",
                                onClick = onDisconnectYouTube,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            LiquidNeonButton(
                                text = "Connect YT",
                                icon = Icons.Rounded.AccountCircle,
                                accentStart = NeonMint,
                                accentEnd = NeonCyan,
                                testTag = "setup_connect_youtube_button",
                                onClick = onConnectYouTube,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Manual OAuth code/URL paste fallback so users never get stuck
                    if (!settings.youtubeConnected && settings.oauthClientId.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = manualOAuthInput,
                            onValueChange = { manualOAuthInput = it },
                            label = { Text("Manual OAuth Code / Redirect URL (Fallback)") },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = NeonAmber) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("manual_oauth_code_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonAmber,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                            ),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LiquidNeonButton(
                            text = "Complete Sign-In With Code",
                            accentStart = NeonAmber,
                            accentEnd = NeonMint,
                            enabled = manualOAuthInput.isNotBlank(),
                            testTag = "submit_manual_oauth_button",
                            onClick = {
                                onSubmitManualOAuthCode(manualOAuthInput)
                                manualOAuthInput = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Termux Local AI Bridge Settings with (i) Info Buttons
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonCyan,
                accentSecondary = NeonMint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Local Termux Bridge & Rules", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        LiquidInfoButton(topic = InfoGuideTopic.TERMUX_BRIDGE, onClick = onShowInfo)
                    }
                    OutlinedTextField(
                        value = bridgeUrl,
                        onValueChange = { bridgeUrl = it },
                        label = { Text("Bridge URL (Localhost)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("bridge_url_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = thresholdText,
                            onValueChange = { thresholdText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Part 2 Auto-Sequel View Threshold") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("part_two_threshold_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonViolet,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                            ),
                        )
                        LiquidInfoButton(topic = InfoGuideTopic.PART_TWO_THRESHOLD, onClick = onShowInfo)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = bgmPath,
                            onValueChange = { bgmPath = it },
                            label = { Text("Royalty-Free BGM Loop Path") },
                            leadingIcon = { Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = NeonCrimson) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("bgm_path_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCrimson,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                            ),
                        )
                        LiquidInfoButton(topic = InfoGuideTopic.BGM_PATH, onClick = onShowInfo)
                    }
                    LiquidNeonButton(
                        text = "Save Bridge Settings",
                        icon = Icons.Rounded.Save,
                        accentStart = NeonCyan,
                        accentEnd = NeonMint,
                        testTag = "save_bridge_settings_button",
                        onClick = {
                            onUpdateBridgeUrl(bridgeUrl)
                            onUpdatePartTwoThreshold(thresholdText.toLongOrNull() ?: 5000L)
                            onUpdateBgmPath(bgmPath)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Bundled Installer Scripts (View + Real Export)
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonAmber,
                accentSecondary = NeonCrimson,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Termux Installer Scripts & Docs", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    CopyCommandRow(
                        label = "Run Installer in Termux",
                        command = "chmod +x setup.sh && ./setup.sh",
                        onCopy = { clipboard.setText(AnnotatedString(it)) },
                    )
                    CopyCommandRow(
                        label = "Start RAM-Safe Bridge Server",
                        command = "python ~/mr_youtube_auto/orchestrator.py",
                        onCopy = { clipboard.setText(AnnotatedString(it)) },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidNeonButton(
                            text = "setup.sh",
                            icon = Icons.Rounded.SaveAlt,
                            accentStart = NeonMint,
                            accentEnd = NeonCyan,
                            onClick = { onExportScript("setup.sh") },
                            modifier = Modifier.weight(1f),
                        )
                        LiquidNeonButton(
                            text = "orchestrator",
                            icon = Icons.Rounded.SaveAlt,
                            accentStart = NeonViolet,
                            accentEnd = NeonCrimson,
                            onClick = { onExportScript("orchestrator.py") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidNeonButton(
                            text = "Preview README",
                            accentStart = NeonAmber,
                            accentEnd = NeonCyan,
                            onClick = { onPreviewScript("README.md") },
                            modifier = Modifier.weight(1f),
                        )
                        LiquidNeonButton(
                            text = "Preview Bridge",
                            accentStart = NeonCyan,
                            accentEnd = NeonViolet,
                            onClick = { onPreviewScript("orchestrator.py") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Open-Source GitHub Repositories Reference
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonViolet,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open-Source GitHub Stack", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    githubRepos.forEach { (repo, role) ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .padding(10.dp),
                        ) {
                            Text(repo, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = NeonCyan)
                            Text(role, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }

        // Prominent About Mr YouTube Auto Card
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonCyan,
                accentSecondary = NeonMint,
                onClick = onOpenAbout,
                modifier = Modifier.fillMaxWidth().testTag("setup_open_about_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("About Mr YouTube Auto", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                "Full features, internal architecture, resources, sources & permissions",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyCommandRow(label: String, command: String, onCopy: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xB0070B16))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Text(command, style = MaterialTheme.typography.labelMedium, color = NeonMint)
        }
        IconButton(onClick = { onCopy(command) }) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy command", tint = NeonCyan)
        }
    }
}
