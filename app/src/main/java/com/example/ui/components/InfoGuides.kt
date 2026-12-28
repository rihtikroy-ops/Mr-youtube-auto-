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
        whatIsIt = "YouTube Data API v3 is Google's official free doorway that lets this app read your video stats and upload Shorts directly to your own channel. OAuth 2.0 with PKCE + CSRF state is the secure Google sign-in token so you NEVER give this app your password.",
        whyNeeded = "Without OAuth 2.0, the app can still generate scripts, voices, captions, images, and MP4 videos locally — and let you retry uploading later from Stats — but it cannot automatically upload them, sync real stats, or set custom thumbnails on YouTube.",
        steps = listOf(
            "1. Open Google Cloud Console in your browser: https://console.cloud.google.com/ (sign in with your YouTube Google account).",
            "2. Click the project dropdown at the top → 'New Project' → name it 'Mr YouTube Auto' → click 'Create'.",
            "3. Open left menu → 'APIs & Services' → 'Library' → search 'YouTube Data API v3' → click 'Enable'.",
            "4. Go to 'APIs & Services' → 'OAuth consent screen' → choose 'External' → click 'Create'. Fill App Name + your email → Save and Continue.",
            "5. On the 'Test users' step, click '+ Add Users' and add your own Gmail address (required while in Testing mode!).",
            "6. Go to 'Google Auth Platform' → 'Clients' (or 'APIs & Services' → 'Credentials') → '+ Create OAuth client ID'.",
            "7. Choose Application Type: 'Web application' (recommended) and under 'Authorised redirect URIs' add: http://localhost:8787/oauth2callback (leave 'Authorised JavaScript origins' blank). OR choose 'Desktop app' (no redirect URI field needed — the app uses http://localhost:8787/oauth2callback automatically).",
            "8. Do NOT choose 'Android' (it does not provide a client_secret.json with a client secret for this OAuth flow).",
            "9. Click 'Create' → click 'Download JSON' to save your client_secret.json file.",
            "10. In Mr YouTube Auto → Setup tab → tap 'Import JSON' → select client_secret.json → tap 'Connect YT'.",
            "11. After signing in, your browser redirects to http://localhost:8787/oauth2callback?code=...&state=... — copy that full URL from the address bar and paste it into Setup → Manual OAuth (or tap 'Return to Mr YouTube Auto' if the Termux bridge is running).",
        ),
        whereToFindLabel = "https://console.cloud.google.com/apis/library/youtube.googleapis.com",
        copyableValue = "https://console.cloud.google.com/apis/library/youtube.googleapis.com",
        tips = listOf(
            "Do NOT paste mryoutubeauto://oauth2callback into Google Cloud Console — Google Web clients only accept http:// or https:// URIs.",
            "No billing card is required for standard free YouTube Data API v3 quota (10,000 units/day).",
            "Your OAuth tokens and local database are excluded from Android cloud backups via backup_rules.xml and data_extraction_rules.xml.",
            "Never publish or upload client_secret.json to public GitHub repos or chat groups.",
        ),
        accent = NeonCrimson,
    ),
    REDIRECT_URI(
        badge = "OAUTH CALLBACK",
        title = "Redirect URI (Authorised)",
        whatIsIt = "The local loopback return address Google redirects your browser to after you approve YouTube login access.",
        whyNeeded = "Google Web application clients reject custom schemes like mryoutubeauto:// and only accept http:// or https://. Using http://localhost:8787/oauth2callback works cleanly for BOTH Web application and Desktop app clients.",
        steps = listOf(
            "1. Copy the exact URI below: http://localhost:8787/oauth2callback",
            "2. If creating a 'Web application' client in Google Cloud Console, paste it under 'Authorised redirect URIs' (leave JavaScript origins empty).",
            "3. If creating a 'Desktop app' client, no field is needed — Google accepts loopback localhost redirects automatically.",
            "4. After signing in, if Termux bridge is running on port 8787, it shows a one-tap 'Return to Mr YouTube Auto' button. Otherwise, copy the full URL from Chrome's address bar and paste it in Setup → Manual OAuth.",
        ),
        whereToFindLabel = "http://localhost:8787/oauth2callback",
        copyableValue = "http://localhost:8787/oauth2callback",
        tips = listOf("Always paste the full redirect URL (including ?code=...&state=...) so CSRF state verification passes."),
        accent = NeonCyan,
    ),
    CHANNEL_NICHE(
        badge = "CONTENT ENGINE",
        title = "Channel Niche & Visual Style",
        whatIsIt = "Your custom blueprint telling the automation engine what kind of YouTube Shorts to research, write, draw, categorize, and upload.",
        whyNeeded = "This app is NOT locked to horror or any single topic. Your chosen niche drives Qwen 2.5 3B prompts, yt-dlp research queries, SD 1.5 art style, thumbnail accent colors, and even the YouTube upload categoryId automatically.",
        steps = listOf(
            "1. Tap 'Configure Channel Niche' on the Home tab.",
            "2. Pick a preset card or select 'Custom' and type any niche you want.",
            "3. Choose your preferred Visual Style (3D Render, Cinematic Realistic, Anime, Minimal Motion, etc.).",
            "4. Optionally add custom tone instructions (e.g., 'calm documentary pacing with a cliffhanger ending') and your yt-dlp search query.",
            "5. Choose Script Language (English, Hindi, or Bilingual) and thumbnail accent color, then tap 'Save Channel Blueprint'.",
        ),
        tips = listOf("Automation stays safely blocked until you explicitly confirm your niche."),
        accent = NeonViolet,
    ),
    TERMUX_BRIDGE(
        badge = "ONE-TAP TERMUX AUTOMATION",
        title = "Termux Local AI Bridge (Auto-Setup)",
        whatIsIt = "A threaded offline Python HTTP server (orchestrator.py) running inside Termux at http://127.0.0.1:8787 — now deployed and started automatically via Termux's official RUN_COMMAND service.",
        whyNeeded = "No more manual script exporting or copying files! One tap on 'Run Full Auto-Setup' deploys setup.sh & orchestrator.py directly into ~/mr_youtube_auto/, compiles llama.cpp/whisper.cpp/sd.cpp, downloads models, and starts the bridge automatically.",
        steps = listOf(
            "1. Install Termux from F-Droid (Play Store build is outdated and breaks package updates).",
            "2. Open Setup → Termux Auto-Setup card → tap 'Allow Termux & Run Auto-Setup' and grant 'Run commands in Termux'.",
            "3. First time only: tap 'Copy Unlock & Open Termux', paste the single line once & press Enter (this turns on allow-external-apps = true permanently).",
            "4. Return to Mr YouTube Auto and tap 'Run Full Auto-Setup' — everything installs and the bridge launches automatically at 127.0.0.1:8787.",
            "5. Next time you reboot your phone, just tap 'Auto-Start Bridge Only' — zero commands needed!",
            "6. Tap 'Battery Settings' and set both Termux and Mr YouTube Auto to Unrestricted.",
        ),
        whereToFindLabel = "https://f-droid.org/packages/com.termux/",
        copyableValue = "mkdir -p ~/.termux && (grep -q '^allow-external-apps *= *true' ~/.termux/termux.properties 2>/dev/null || echo 'allow-external-apps = true' >> ~/.termux/termux.properties) && termux-reload-settings && echo UNLOCKED_OK",
        tips = listOf(
            "Scripts are transferred securely via Base64 positional arguments — zero broad storage permissions required.",
            "While the bridge is ONLINE, models downloaded from the Models tab save straight into ~/mr_youtube_auto/models/.",
            "Manual script export is still available below under 'Advanced: Manual Scripts & Docs'.",
        ),
        accent = NeonMint,
    ),
    LOCAL_MODELS(
        badge = "OPEN-SOURCE AI",
        title = "On-Device Quantized Models",
        whatIsIt = "Free, open-source AI model files stored locally so you pay $0/month in API bills — including Qwen 2.5 3B, SD 1.5 Q4_0, Whisper Tiny, Piper English, and optional Piper Hindi (hi_IN-rohan-medium.onnx).",
        whyNeeded = "Each model executes one job in sequence and exits immediately to free RAM. Downloading straight into Termux (when bridge is ONLINE) prevents duplicate copies or unusable app-private files.",
        steps = listOf(
            "1. Ensure at least 7–8 GB of free storage on your device (check the live StatFs meter in Models).",
            "2. Start the Termux bridge first so the Models tab switches to TERMUX READY mode and downloads directly to ~/mr_youtube_auto/models/.",
            "3. If you choose Hindi or Bilingual script mode, download both Piper Hindi voice files (ONNX + JSON) — otherwise the backend safely falls back to English with a warning.",
            "4. Downloads support HTTP Range resume, Cancel anytime, and SHA-256 verification (VERIFYING badge).",
        ),
        tips = listOf(
            "Qwen 2.5 3B Q4_K_M: ~1.93 GB disk / ~2.35 GB peak RAM.",
            "SD 1.5 Quantized Q4_0: ~1.65 GB disk / ~2.60 GB peak RAM.",
            "Whisper Tiny + Piper EN ONNX: ~138 MB combined. Optional Piper HI ONNX: ~63 MB.",
        ),
        accent = NeonCyan,
    ),
    CHECKPOINT_RESUME(
        badge = "FAULT TOLERANCE",
        title = "Stage Checkpoint & Resume",
        whatIsIt = "An automatic snapshot saved in local DataStore after every completed pipeline stage (Research, Script, Voice, Captions, Visuals, FFmpeg Render).",
        whyNeeded = "Generating scripts, voices, and 6–8 AI images on a phone takes several minutes. If FFmpeg or YouTube upload fails later, resuming skips already-finished stages instead of regenerating everything from scratch.",
        steps = listOf(
            "1. Run the pipeline normally from Flow or Live.",
            "2. If a late stage fails or you tap 'Cancel Run', a saved checkpoint banner appears in Flow and a 'Resume' shortcut appears in Live.",
            "3. Fix the issue (e.g., reconnect OAuth or free storage), then tap 'Resume from Checkpoint' to finish only the remaining stages.",
            "4. Tap the Clear icon on the banner anytime if you want a completely fresh run.",
        ),
        tips = listOf(
            "If the final MP4 already rendered cleanly, you can also open the Stats tab → tap the video → 'Upload to YouTube' to retry upload directly.",
        ),
        accent = NeonAmber,
    ),
    BATTERY_OPTIMIZATION(
        badge = "ANDROID POWER MANAGEMENT",
        title = "Battery Optimization (Unrestricted)",
        whatIsIt = "Android's Doze and background battery limits pause sleeping apps and kill background Linux servers like Termux.",
        whyNeeded = "Without Unrestricted battery access, scheduled WorkManager runs may fire hours late and the local Termux Python bridge (127.0.0.1:8787) can be killed mid-render.",
        steps = listOf(
            "1. In Setup → Quick Device Shortcuts, tap 'Battery Settings'.",
            "2. Find 'Mr YouTube Auto' → tap Battery → select 'Unrestricted'.",
            "3. Repeat the same steps for 'Termux' in Android Settings → Apps → Termux → Battery → 'Unrestricted'.",
            "4. On Xiaomi/Oppo/Vivo/OnePlus/Samsung phones, also enable 'Auto-start' / disable 'Put unused apps to sleep' for both apps.",
        ),
        tips = listOf("You only need to configure this once after installing both apps."),
        accent = NeonMint,
    ),
    PART_TWO_THRESHOLD(
        badge = "ANALYTICS LOOP",
        title = "Part 2 Auto-Sequel View Threshold",
        whatIsIt = "The view count milestone saved in your local Room SQLite database that triggers automatic sequel generation.",
        whyNeeded = "Before creating a new Short, the app checks how your previous video performed. If views >= this threshold, Qwen 2.5 3B writes a direct 'Part 2' follow-up to ride viral momentum; otherwise it writes a fresh topic.",
        steps = listOf(
            "1. Start with a realistic threshold for your channel size (e.g., 500–2,000 for new channels, 5,000+ for growing channels).",
            "2. Sync your latest real YouTube metrics anytime from the Stats tab refresh button (automatically refreshes expired OAuth tokens).",
            "3. Adjust this number in Setup whenever your average Short views grow.",
        ),
        accent = NeonViolet,
    ),
    BGM_PATH(
        badge = "AUDIO MIXING",
        title = "Royalty-Free Background Music Path",
        whatIsIt = "The local file path inside Termux where FFmpeg looks for a looping background track to mix softly under your narration, balanced with EBU R128 loudnorm (-16 LUFS).",
        whyNeeded = "Adding subtle background music drastically improves viewer retention on YouTube Shorts without distracting from voice clarity.",
        steps = listOf(
            "1. Download a free copyright-safe MP3 track (e.g., from YouTube Audio Library in YouTube Studio).",
            "2. Rename it to ambient_bgm.mp3 and place it at ~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3 inside Termux.",
            "3. If the file does not exist yet, FFmpeg safely skips mixing BGM and exports clean loudness-normalized voiceover only.",
        ),
        whereToFindLabel = "https://studio.youtube.com/ (Audio Library)",
        copyableValue = "~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3",
        tips = listOf("Never use copyrighted chart songs — your Short can be blocked or demonetized."),
        accent = NeonAmber,
    ),
    SCHEDULER(
        badge = "WORKMANAGER",
        title = "Daily Automation Scheduler",
        whatIsIt = "Uses Android's built-in WorkManager to trigger your 7-stage pipeline every 24 hours, sets YouTube's real publishAt schedule time, and sends live system notifications.",
        whyNeeded = "Consistent daily posting helps the YouTube Shorts algorithm discover and distribute your channel automatically while keeping you informed via Android notifications.",
        steps = listOf(
            "1. Configure your Channel Niche & Style on the Home tab.",
            "2. Pick your preferred upload hour and minute using the +/- buttons (used for both WorkManager delay and YouTube publishAt).",
            "3. Tap the glowing Liquid Orb to activate daily scheduling.",
            "4. Allow Notifications on Android 13+ so you see live stage progress, completion, or error alerts.",
            "5. Open Battery Settings from Setup and choose 'Unrestricted' for Mr YouTube Auto and Termux.",
        ),
        tips = listOf("WorkManager automatically waits for network connectivity and checks storage before running."),
        accent = NeonMint,
    ),
    THUMBNAIL_STUDIO(
        badge = "ANDROID CANVAS  •  PHOTO PICKER",
        title = "On-Device Thumbnail Studio",
        whatIsIt = "A native Android Canvas/Bitmap compositor that renders bold, high-contrast 1280×720 JPEG thumbnails right on your phone — now with zero-permission Photo Picker support.",
        whyNeeded = "Lets you pick any custom background photo from your gallery (without broad storage permissions!) or use the procedural gradient background, with crisp niche-matched hook text and zero cloud API cost.",
        steps = listOf(
            "1. Tap 'Pick Photo' to choose any background image via Android's built-in Photo Picker (optional).",
            "2. Type a short, punchy 2–4 word hook headline.",
            "3. Change your accent color anytime from the Channel Niche settings.",
            "4. Tap 'Render 1280×720 Thumbnail' to save a real JPEG locally in app storage.",
        ),
        tips = listOf("Android Photo Picker grants one-time access strictly to the photo you tap — zero READ_MEDIA_IMAGES permission needed."),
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
