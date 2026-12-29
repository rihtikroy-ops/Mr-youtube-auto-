package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.engine.TermuxConsoleState
import com.example.data.engine.TermuxReadiness
import com.example.data.network.BridgeHealthStatus
import com.example.data.network.StudioCloudMediaClient
import com.example.data.preferences.AutomationSettings
import com.example.data.preferences.EngineMode
import com.example.ui.components.InfoGuideTopic
import com.example.ui.components.LiquidChip
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidInfoButton
import com.example.ui.components.LiquidNeonButton
import com.example.ui.components.SetupRoadmapCard
import com.example.ui.components.TermuxAutoSetupCard
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val githubRepos = listOf(
    Triple("ggerganov/llama.cpp", "Qwen 2.5 3B GGUF CPU/ARM64 runtime (script, tags, captions)", "https://github.com/ggerganov/llama.cpp"),
    Triple("higgsfield-ai/higgsfield-client", "Official Higgsfield AI API client (cloud video & image studio)", "https://github.com/higgsfield-ai/higgsfield-client"),
    Triple("rhasspy/piper", "Offline neural TTS voiceover (EN & HI .wav)", "https://github.com/rhasspy/piper"),
    Triple("ggerganov/whisper.cpp", "Fast offline speech-to-SRT subtitles", "https://github.com/ggerganov/whisper.cpp"),
    Triple("leejet/stable-diffusion.cpp", "Quantized SD 1.5 vertical scene visuals", "https://github.com/leejet/stable-diffusion.cpp"),
    Triple("yt-dlp/yt-dlp", "Trending niche Shorts research (zero API fee)", "https://github.com/yt-dlp/yt-dlp"),
    Triple("FFmpeg/FFmpeg", "Ken Burns, xfade, grain, loudnorm & SRT burn-in", "https://github.com/FFmpeg/FFmpeg"),
    Triple("Termux/termux-app", "On-device Linux engine powering mryt-cli & bridge", "https://github.com/termux/termux-app"),
)

@Composable
fun SetupGuideScreen(
    settings: AutomationSettings,
    termuxReadiness: TermuxReadiness,
    bridgeHealth: BridgeHealthStatus,
    consoleState: TermuxConsoleState,
    termuxStatusMessage: String?,
    showTermuxUnlockHelper: Boolean,
    onSelectEngineMode: (EngineMode) -> Unit,
    onOpenHomeNiche: () -> Unit,
    onOpenModels: () -> Unit,
    onRunFullAutoSetup: () -> Unit,
    onAutoStartBridge: () -> Unit,
    onRequestTermuxPermission: () -> Unit,
    onClearConsole: () -> Unit,
    onCopyBugReport: () -> Unit,
    onSaveBugReport: () -> Unit,
    onCopyUnlockAndOpenTermux: () -> Unit,
    onOpenFDroid: () -> Unit,
    onImportClientSecret: () -> Unit,
    onConnectYouTube: () -> Unit,
    onSubmitManualOAuthCode: (String) -> Unit,
    onDisconnectYouTube: () -> Unit,
    onUpdateBridgeUrl: (String) -> Unit,
    onUpdatePartTwoThreshold: (Long) -> Unit,
    onUpdateBgmPath: (String) -> Unit,
    onUpdateStudioAiConfig: (String, String, String, String, Boolean) -> Unit,
    onPreviewScript: (String) -> Unit,
    onExportScript: (String) -> Unit,
    onOpenBatterySettings: () -> Unit,
    onLaunchTermux: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenTutorial: () -> Unit,
    onOpenAbout: () -> Unit,
    onShowInfo: (InfoGuideTopic) -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var bridgeUrl by remember(settings.termuxBridgeUrl) { mutableStateOf(settings.termuxBridgeUrl) }
    var thresholdText by remember(settings.partTwoViewThreshold) { mutableStateOf(settings.partTwoViewThreshold.toString()) }
    var bgmPath by remember(settings.customBgmPath) { mutableStateOf(settings.customBgmPath) }
    var elevenKey by remember(settings.elevenLabsApiKey) { mutableStateOf(settings.elevenLabsApiKey) }
    var elevenVoiceId by remember(settings.elevenLabsVoiceId) { mutableStateOf(settings.elevenLabsVoiceId) }
    var hfKeyId by remember(settings.higgsfieldApiKey) { mutableStateOf(settings.higgsfieldApiKey) }
    var hfSecret by remember(settings.higgsfieldApiSecret) { mutableStateOf(settings.higgsfieldApiSecret) }
    var autoHeal by remember(settings.autoSelfHealEnabled) { mutableStateOf(settings.autoSelfHealEnabled) }
    var manualOAuthInput by remember { mutableStateOf("") }
    var showAdvancedManual by remember { mutableStateOf(false) }
    val activeEngineMode = settings.resolvedEngineMode()
    var showOptionalTermux by remember(activeEngineMode) { mutableStateOf(activeEngineMode == EngineMode.TERMUX) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 128.dp),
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

        // Ordered 1 -> 6 Setup Roadmap telling user exact sequence
        item {
            SetupRoadmapCard(
                settings = settings,
                termuxReadiness = termuxReadiness,
                bridgeHealth = bridgeHealth,
                onOpenHomeNiche = onOpenHomeNiche,
                onScrollToOAuth = { scope.launch { listState.animateScrollToItem(4) } },
                onInstallOrGrantTermux = {
                    if (!termuxReadiness.installed) onOpenFDroid() else onRequestTermuxPermission()
                },
                onRunAutoSetup = {
                    when {
                        !termuxReadiness.installed -> onOpenFDroid()
                        !termuxReadiness.runCommandPermissionGranted -> onRequestTermuxPermission()
                        else -> onRunFullAutoSetup()
                    }
                },
                onOpenModels = onOpenModels,
                onOpenBatterySettings = onOpenBatterySettings,
            )
        }

        // Hybrid Engine Mode Selector (Option 1 + Option 2!)
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = if (activeEngineMode == EngineMode.TERMUX) NeonAmber else NeonMint,
                accentSecondary = NeonCyan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "ENGINE MODE  •  TERMUX-FREE READY",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeEngineMode == EngineMode.TERMUX) NeonAmber else NeonMint,
                    )
                    Text(
                        text = when (activeEngineMode) {
                            EngineMode.AUTO -> "Hybrid Auto: Uses Termux AI (Qwen/SD) if online, otherwise runs 100% Inbuilt Android TTS + MediaCodec MP4 with zero setup!"
                            EngineMode.INBUILT -> "100% Inbuilt Only: Never uses Termux. Runs YouTube API search, Android TTS, synced SRT, 9:16 scenes & MediaCodec MP4 inside the app."
                            EngineMode.TERMUX -> "Termux Only: Requires local Termux bridge (127.0.0.1:8787) and downloaded GGUF/ONNX models."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        EngineMode.entries.forEach { mode ->
                            LiquidChip(
                                label = mode.shortLabel,
                                selected = activeEngineMode == mode,
                                onClick = { onSelectEngineMode(mode) },
                                accent = if (mode == EngineMode.TERMUX) NeonAmber else NeonMint,
                                testTag = "engine_mode_${mode.name.lowercase()}",
                            )
                        }
                    }
                }
            }
        }

        // Optional Termux Runner (expanded in TERMUX mode, neatly collapsible otherwise)
        item {
            if (showOptionalTermux || bridgeHealth.online) {
                TermuxAutoSetupCard(
                    readiness = termuxReadiness,
                    bridgeOnline = bridgeHealth.online,
                    consoleState = consoleState,
                    lastStatusMessage = termuxStatusMessage,
                    showUnlockHelper = showTermuxUnlockHelper,
                    onRunFullAutoSetup = onRunFullAutoSetup,
                    onAutoStartBridge = onAutoStartBridge,
                    onRequestPermission = onRequestTermuxPermission,
                    onClearConsole = onClearConsole,
                    onCopyBugReport = onCopyBugReport,
                    onSaveBugReport = onSaveBugReport,
                    onCopyUnlockAndOpenTermux = onCopyUnlockAndOpenTermux,
                    onOpenFDroid = onOpenFDroid,
                    onLaunchTermux = onLaunchTermux,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onShowInfo = onShowInfo,
                )
            } else {
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    accentPrimary = NeonViolet,
                    accentSecondary = NeonCyan,
                    onClick = { showOptionalTermux = true },
                    modifier = Modifier.fillMaxWidth().testTag("expand_optional_termux_card"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Optional: Termux Local AI (Qwen / SD 1.5)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Not needed in ${activeEngineMode.shortLabel} mode. Tap only if you want offline AI images later.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted,
                            )
                        }
                        Text(
                            text = "SHOW",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan,
                        )
                    }
                }
            }
        }

        // Studio AI Stack (Qwen • ElevenLabs • Higgsfield) + Auto-Self-Heal + Default CLI
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonCyan,
                accentSecondary = NeonViolet,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Studio AI Stack (Qwen • ElevenLabs • Higgsfield)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    Text(
                        text = "Qwen 2.5 3B runs offline on-device (Models tab). ElevenLabs & Higgsfield are cloud APIs: add optional keys below for studio voices/visuals, or leave blank to auto-use free Neural TTS + SD 1.5 / Inbuilt HD scenes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Self-Heal On Errors", style = MaterialTheme.typography.labelLarge, color = NeonMint)
                            Text(
                                "If Termux/cloud hits any error, auto-recovers via Inbuilt Engine without stopping daily uploads.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Switch(
                            checked = autoHeal,
                            onCheckedChange = { autoHeal = it },
                            modifier = Modifier.testTag("auto_self_heal_switch"),
                        )
                    }

                    OutlinedTextField(
                        value = elevenKey,
                        onValueChange = { elevenKey = it },
                        label = { Text("ElevenLabs API Key (xi-api-key, Optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("elevenlabs_key_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StudioCloudMediaClient.ELEVENLABS_VOICES.forEach { voice ->
                            LiquidChip(
                                label = voice.name,
                                selected = elevenVoiceId == voice.id,
                                onClick = { elevenVoiceId = voice.id },
                                accent = NeonCyan,
                                testTag = "voice_chip_${voice.id.take(6)}",
                            )
                        }
                    }

                    OutlinedTextField(
                        value = hfKeyId,
                        onValueChange = { hfKeyId = it },
                        label = { Text("Higgsfield API Key ID (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("higgsfield_key_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonViolet,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    OutlinedTextField(
                        value = hfSecret,
                        onValueChange = { hfSecret = it },
                        label = { Text("Higgsfield API Secret (Optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("higgsfield_secret_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonViolet,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )

                    LiquidNeonButton(
                        text = "Save Studio AI & Self-Heal",
                        icon = Icons.Rounded.Save,
                        accentStart = NeonMint,
                        accentEnd = NeonCyan,
                        testTag = "save_studio_ai_button",
                        onClick = {
                            onUpdateStudioAiConfig(elevenKey, elevenVoiceId, hfKeyId, hfSecret, autoHeal)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Built-in default CLI reference (installed by setup.sh)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = NeonMint, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Default Built-in CLI: mryt-cli", style = MaterialTheme.typography.labelLarge, color = NeonMint)
                    }
                    CopyCommandRow(
                        label = "Diagnose & Auto-Repair Termux Locks/Cache",
                        command = "mryt-cli doctor && mryt-cli bridge restart && mryt-cli status",
                        onCopy = { clipboard.setText(AnnotatedString(it)) },
                    )
                }
            }
        }

        // YouTube OAuth 2.0 Card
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
                            "Connected: ${settings.youtubeChannelTitle} (persisted PKCE + auto-refresh enabled)"
                        } else {
                            "Tap the (i) icon above for beginner step-by-step Google Cloud setup. Tokens stay excluded from cloud backup."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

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
                            Text("Redirect URI (${settings.oauthClientType})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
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
                            text = "Imported ${settings.oauthClientType} Client ID: ${settings.oauthClientId.take(26)}...",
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

        // Termux Local AI Bridge Settings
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

        // Collapsible Advanced Manual Scripts (hidden by default so user only sees 1-tap RUN)
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonAmber,
                accentSecondary = NeonCrimson,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAdvancedManual = !showAdvancedManual },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = NeonAmber, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Advanced Manual Files (Optional)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    if (showAdvancedManual) "Tap to hide manual commands & exports" else "Not needed when using RUN — tap to expand",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted,
                                )
                            }
                        }
                        Text(
                            text = if (showAdvancedManual) "HIDE" else "SHOW",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = NeonAmber,
                        )
                    }
                    if (showAdvancedManual) {
                        CopyCommandRow(
                            label = "Run Installer in Termux",
                            command = "chmod +x setup.sh && ./setup.sh --start-bridge",
                            onCopy = { clipboard.setText(AnnotatedString(it)) },
                        )
                        CopyCommandRow(
                            label = "Start RAM-Safe Bridge Server",
                            command = "python3 ~/mr_youtube_auto/orchestrator.py",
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
        }

        // Open-Source GitHub Repositories Reference (Now Clickable!)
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
                    githubRepos.forEach { (repo, role, url) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .clickable { onOpenUrl(url) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(repo, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = NeonCyan)
                                Text(role, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Open $repo", tint = TextMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // About Card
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
