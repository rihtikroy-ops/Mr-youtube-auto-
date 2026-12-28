package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class InfoGuideTopic(
    val badge: String,
    val title: String,
    val whatIsIt: String,
    val whyNeeded: String,
    val steps: List<String>,
    val whereToFindLabel: String? = null,
    val copyableValue: String? = null,
    val tips: List<String> = emptyList(),
    val accent: Color = NeonCyan,
) {
    YOUTUBE_OAUTH(
        badge = "GOOGLE CLOUD  •  FREE",
        title = "YouTube Data API v3 & OAuth 2.0",
        whatIsIt = "YouTube Data API v3 is Google's official free doorway that lets this app read your video stats and upload Shorts directly to your own channel. OAuth 2.0 is the secure Google sign-in token so you NEVER give this app your password.",
        whyNeeded = "Without OAuth 2.0, the app can still generate scripts, voices, captions, images, and MP4 videos locally — but it cannot automatically upload them or set custom thumbnails on your YouTube channel.",
        steps = listOf(
            "1. Open Google Cloud Console in your browser: https://console.cloud.google.com/ (sign in with your YouTube Google account).",
            "2. Click the project dropdown at the top → 'New Project' → name it 'Mr YouTube Auto' → click 'Create'.",
            "3. Open left menu → 'APIs & Services' → 'Library' → search 'YouTube Data API v3' → click 'Enable'.",
            "4. Go to 'APIs & Services' → 'OAuth consent screen' → choose 'External' → click 'Create'. Fill App Name + your email → Save and Continue.",
            "5. On the 'Test users' step, click '+ Add Users' and add your own Gmail address (important while in Testing mode!).",
            "6. Go to 'APIs & Services' → 'Credentials' → '+ Create Credentials' → 'OAuth client ID'.",
            "7. Choose Application Type: 'Desktop app' (or 'Web application' and add redirect URI: mryoutubeauto://oauth2callback).",
            "8. Click 'Create' → click 'Download JSON' to save your client_secret.json file.",
            "9. Back in Mr YouTube Auto → Setup tab → tap 'Import JSON' → select your downloaded client_secret.json → tap 'Connect YT'.",
            "10. If Google redirects you to a browser address containing '?code=...', copy the full URL or code and paste it in the Manual OAuth box in Setup.",
        ),
        whereToFindLabel = "https://console.cloud.google.com/apis/library/youtube.googleapis.com",
        copyableValue = "https://console.cloud.google.com/apis/library/youtube.googleapis.com",
        tips = listOf(
            "No billing card is required for standard free YouTube Data API v3 quota (10,000 units/day).",
            "Never publish or upload client_secret.json to public GitHub repos or chat groups.",
        ),
        accent = NeonCrimson,
    ),
    REDIRECT_URI(
        badge = "OAUTH CALLBACK",
        title = "Redirect URI",
        whatIsIt = "The return address Google sends you back to after you approve YouTube login access in your browser.",
        whyNeeded = "Android listens for the exact URI 'mryoutubeauto://oauth2callback' so it can capture the temporary login code and swap it for a refreshable YouTube access token.",
        steps = listOf(
            "1. Copy the exact URI shown below.",
            "2. If creating a Web OAuth client in Google Cloud Console, paste it under 'Authorized redirect URIs'.",
            "3. If using a Desktop OAuth client, Google accepts loopback redirects automatically — you can also paste the '?code=...' URL manually inside Setup.",
        ),
        whereToFindLabel = "mryoutubeauto://oauth2callback",
        copyableValue = "mryoutubeauto://oauth2callback",
        tips = listOf("Keep exact spelling and lowercase letters — even one extra slash will cause redirect_uri_mismatch."),
        accent = NeonCyan,
    ),
    CHANNEL_NICHE(
        badge = "CONTENT ENGINE",
        title = "Channel Niche & Visual Style",
        whatIsIt = "Your custom blueprint telling the automation engine what kind of YouTube Shorts to research, write, draw, and upload.",
        whyNeeded = "This app is NOT locked to horror or any single topic. You decide whether your channel makes Science Facts, Tech News, Motivation, History Mysteries, Finance Tips, Fitness, Gaming Lore, Horror Stories, or anything custom.",
        steps = listOf(
            "1. Tap 'Configure Channel Niche' on the Home tab.",
            "2. Pick a preset card or select 'Custom' and type any niche you want.",
            "3. Choose your preferred Visual Style (3D Render, Cinematic Realistic, Anime, Minimal Motion, etc.).",
            "4. Optionally add custom tone instructions (e.g., 'calm documentary pacing with a cliffhanger ending') and your yt-dlp search query.",
            "5. Choose a thumbnail accent color matching your brand and tap 'Save Channel Blueprint'.",
        ),
        tips = listOf("Automation stays safely blocked until you explicitly confirm your niche."),
        accent = NeonViolet,
    ),
    TERMUX_BRIDGE(
        badge = "LOCAL AI RUNTIME",
        title = "Termux Local AI Bridge",
        whatIsIt = "A tiny offline Python HTTP server (orchestrator.py) running on your own phone inside Termux at http://127.0.0.1:8787.",
        whyNeeded = "It runs llama.cpp, Piper TTS, whisper.cpp, stable-diffusion.cpp, yt-dlp, and FFmpeg locally inside isolated subprocesses so 100% of RAM is freed after each step.",
        steps = listOf(
            "1. Download Termux from F-Droid (recommended: the Play Store version is outdated and breaks package updates).",
            "2. In Mr YouTube Auto → Setup tab, tap 'Export' or 'Copy' for both setup.sh and orchestrator.py.",
            "3. Inside Termux run: chmod +x setup.sh && ./setup.sh",
            "4. Start the local bridge: python ~/mr_youtube_auto/orchestrator.py",
            "5. Leave Termux open in background (set Battery Optimization to Unrestricted for both Termux and Mr YouTube Auto).",
        ),
        whereToFindLabel = "https://f-droid.org/packages/com.termux/",
        copyableValue = "chmod +x setup.sh && ./setup.sh && python ~/mr_youtube_auto/orchestrator.py",
        tips = listOf(
            "Traffic only travels locally inside your phone (127.0.0.1) — never sent to any paid cloud server.",
            "Tap the refresh icon in the Pipeline tab to verify when the bridge turns ONLINE.",
        ),
        accent = NeonMint,
    ),
    LOCAL_MODELS(
        badge = "OPEN-SOURCE AI",
        title = "On-Device Quantized Models",
        whatIsIt = "Free, open-source AI model files stored locally on your device so you pay $0/month in API bills.",
        whyNeeded = "Each model handles one specific job in sequence: Qwen 2.5 3B writes JSON scripts, Piper creates voiceovers, Whisper generates SRT captions, and SD 1.5 renders vertical 9:16 images.",
        steps = listOf(
            "1. Ensure at least 7–8 GB of free storage on your device (check the live storage meter at the top of the Models tab).",
            "2. Connect to Wi-Fi and download each model from the Models tab (or automatically via setup.sh in Termux).",
            "3. Models download with HTTP Range resume support — if Wi-Fi drops, tapping Retry picks up where it stopped.",
            "4. Only ONE heavy model is ever loaded into RAM at a time to prevent phone out-of-memory crashes.",
        ),
        tips = listOf(
            "Qwen 2.5 3B Q4_K_M: ~1.93 GB disk / ~2.35 GB peak RAM.",
            "SD 1.5 Quantized Q4_0: ~1.65 GB disk / ~2.60 GB peak RAM.",
            "Whisper Tiny + Piper ONNX: ~138 MB combined.",
        ),
        accent = NeonCyan,
    ),
    PART_TWO_THRESHOLD(
        badge = "ANALYTICS LOOP",
        title = "Part 2 Auto-Sequel View Threshold",
        whatIsIt = "The view count milestone saved in your local Room SQLite database that triggers automatic sequel generation.",
        whyNeeded = "Before creating a new Short, the app checks how your previous video performed. If views >= this threshold, Qwen 2.5 3B writes a direct 'Part 2' follow-up to ride viral momentum; otherwise it writes a fresh topic.",
        steps = listOf(
            "1. Start with a realistic threshold for your channel size (e.g., 500–2,000 for new channels, 5,000+ for growing channels).",
            "2. Sync your latest metrics anytime from the History tab refresh button (requires YouTube OAuth connected).",
            "3. Adjust this number in Setup whenever your average Short views grow.",
        ),
        accent = NeonViolet,
    ),
    BGM_PATH(
        badge = "AUDIO MIXING",
        title = "Royalty-Free Background Music Path",
        whatIsIt = "The local file path inside Termux where FFmpeg looks for a looping background track to mix softly (14% volume) under your narration.",
        whyNeeded = "Adding subtle background music drastically improves viewer retention on YouTube Shorts without distracting from voice clarity.",
        steps = listOf(
            "1. Download a free copyright-safe MP3 track (e.g., from YouTube Audio Library in YouTube Studio).",
            "2. Rename it to ambient_bgm.mp3 and place it at ~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3 inside Termux.",
            "3. If the file does not exist yet, FFmpeg safely skips mixing BGM and exports clean voiceover only.",
        ),
        whereToFindLabel = "https://studio.youtube.com/ (Audio Library)",
        copyableValue = "~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3",
        tips = listOf("Never use copyrighted chart songs — your Short can be blocked or demonetized."),
        accent = NeonAmber,
    ),
    SCHEDULER(
        badge = "WORKMANAGER",
        title = "Daily Automation Scheduler",
        whatIsIt = "Uses Android's built-in WorkManager to trigger your 7-stage pipeline automatically every 24 hours at your preferred upload time.",
        whyNeeded = "Consistent daily posting helps the YouTube Shorts algorithm discover and distribute your channel automatically.",
        steps = listOf(
            "1. Configure your Channel Niche & Style on the Home tab.",
            "2. Pick your preferred upload hour and minute using the +/- buttons.",
            "3. Tap the glowing Liquid Orb to activate daily scheduling.",
            "4. Set Battery Usage to 'Unrestricted' for Mr YouTube Auto and Termux in Android App Settings.",
        ),
        tips = listOf("WorkManager automatically waits for network connectivity and sufficient storage before running."),
        accent = NeonMint,
    ),
    THUMBNAIL_STUDIO(
        badge = "ANDROID CANVAS",
        title = "On-Device Thumbnail Studio",
        whatIsIt = "A native Android Canvas/Bitmap compositor that renders bold, high-contrast 1280×720 JPEG thumbnails right on your phone.",
        whyNeeded = "Lets you preview and generate crisp custom thumbnails instantly with zero cloud APIs, adapting to your chosen niche accent color.",
        steps = listOf(
            "1. Type a short, punchy 2–4 word hook headline.",
            "2. Change your accent color anytime from the Channel Niche settings.",
            "3. Tap 'Render 1280×720 Thumbnail' to save a real JPEG locally in app cache.",
        ),
        accent = NeonCrimson,
    ),
}

/**
 * Accessible 48dp touch-target info `(i)` icon button with subtle neon glass styling.
 */
@Composable
fun LiquidInfoButton(
    topic: InfoGuideTopic,
    onClick: (InfoGuideTopic) -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = topic.accent,
) {
    IconButton(
        onClick = { onClick(topic) },
        modifier = modifier.testTag("info_btn_${topic.name.lowercase()}"),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f))
                .border(1.dp, tint.copy(alpha = 0.65f), CircleShape),
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = stringResource(R.string.cd_info_button),
                tint = tint,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/**
 * Full scrollable Liquid Glass modal explaining any setting, API, or setup step in clear English.
 */
@Composable
fun InfoGuideDialog(
    topic: InfoGuideTopic,
    onDismiss: () -> Unit,
    onOpenUrl: (String) -> Unit = {},
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LiquidGlassCard(
            cornerRadius = 28.dp,
            accentPrimary = topic.accent,
            accentSecondary = NeonCyan,
            fillAlpha = 0.94f,
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(topic.badge, style = MaterialTheme.typography.labelSmall, color = topic.accent)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(topic.title, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("info_dialog_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close guide", tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    InfoSectionCard("What is it?", topic.whatIsIt, NeonCyan)
                    InfoSectionCard("Why do you need it?", topic.whyNeeded, NeonViolet)

                    // Step-by-step instructions
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, topic.accent.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Step-by-Step Setup",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = topic.accent,
                        )
                        topic.steps.forEach { step ->
                            Text(text = step, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }

                    if (!topic.copyableValue.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xC8050914))
                                .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Quick Link / Value", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Text(
                                    text = topic.whereToFindLabel ?: topic.copyableValue,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonCyan,
                                )
                            }
                            if (topic.copyableValue.startsWith("https://")) {
                                IconButton(onClick = { onOpenUrl(topic.copyableValue) }) {
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Open link", tint = NeonMint)
                                }
                            }
                            IconButton(onClick = { clipboard.setText(AnnotatedString(topic.copyableValue)) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy value", tint = NeonCyan)
                            }
                        }
                    }

                    if (topic.tips.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(NeonAmber.copy(alpha = 0.08f))
                                .border(1.dp, NeonAmber.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("Important Tips", style = MaterialTheme.typography.titleSmall, color = NeonAmber)
                            topic.tips.forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                LiquidNeonButton(
                    text = "Got It",
                    accentStart = topic.accent,
                    accentEnd = NeonCyan,
                    testTag = "info_dialog_got_it",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun InfoSectionCard(title: String, body: String, accent: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = accent)
        Spacer(modifier = Modifier.height(3.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
