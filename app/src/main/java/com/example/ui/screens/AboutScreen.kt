package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = NeonCyan,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text("DEEP ARCHITECTURE & CREDITS", style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                    Text("About Mr YouTube Auto", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                }
            }
        }

        // Identity Card
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentPrimary = NeonCyan,
                accentSecondary = NeonViolet,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(NeonCyan.copy(alpha = 0.16f))
                                .border(1.4.dp, NeonCyan, CircleShape),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Mr YouTube Auto", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text(
                                "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • ${BuildConfig.APPLICATION_ID}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                    }
                    Text(
                        "Mr YouTube Auto is a zero-paid-API, local-first Android automation studio built to plan, script, voice, caption, illustrate, render, and schedule daily YouTube Shorts for any custom channel niche you choose — running entirely on your own phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }

        // Core Features
        item {
            AboutSectionCard(
                title = "Core Features (What • How • Why)",
                icon = Icons.Rounded.Layers,
                accent = NeonMint,
                items = listOf(
                    "Step-by-Step Setup Roadmap (1–6)" to "What: Ordered checklist at the top of Setup showing exactly what to configure, download, and run first. How: Tracks live state from DataStore, Room, Termux readiness, and /health checks, highlighting the single NEXT pending step with a one-tap button. Why: Removes guesswork about setup order.",
                    "Built-In Termux Runner & Live Console" to "What: Automated installer and bridge launcher powered by Termux's RUN_COMMAND service + TermuxResultReceiver. How: Transfers setup.sh and orchestrator.py via Base64 positional args, stops prior runs safely using bridge.pid (never self-killing pkill -f), launches orchestrator.py detached via nohup, and streams real stdout/stderr/exitCode back inside the app console. Why: Gives a single-RUN experience without manual copying/exporting while complying with Android security limits.",
                    "Termux-Native Model Downloader & Sync" to "What: Unified installer for Qwen 2.5 3B, SD 1.5 Q4_0, Whisper Tiny, Piper EN, and Piper HI. How: When the Termux bridge is online, the app dispatches threaded /models/download requests directly into ~/mr_youtube_auto/models/ with Range resume, cancel, and SHA-256 verification. Why: Prevents duplicate copies trapped in Android app-private storage that Termux cannot execute.",
                    "Optional Hindi Piper Voice (hi_IN-rohan-medium)" to "What: Offline Hindi neural voiceover model alongside English Lessac. How: Orchestrator inspects script language mode (HINDI/BILINGUAL) and picks the Hindi ONNX voice automatically, safely falling back to English with a warning log if missing. Why: Enables natural Hindi/Bilingual Shorts narration with zero paid TTS APIs.",
                    "Stage Checkpoints & Resume" to "What: Fault-tolerant snapshot saved after every completed pipeline stage. How: Serialized state persists in local DataStore (lastCheckpointJson / lastCheckpointStage) so Flow and Live offer a one-tap Resume or Clear action. Why: Avoids regenerating script, voice, and 6–8 AI images if FFmpeg or YouTube upload fails later.",
                    "Live Subprocess Progress & Real Cancel" to "What: Real-time progress streaming and instant cancellation across active runs. How: orchestrator.py runs on ThreadingHTTPServer, reports /pipeline/progress during work, and terminates ACTIVE_PROC cleanly on /pipeline/cancel. Why: Gives responsive control and prevents stuck background models from burning battery or RAM.",
                    "Real-Time Live Monitor (Live Tab)" to "What: Diagnostic command center for hardware, bridge, models, and artifacts. How: Uses LiveDiagnosticsEngine to distinguish Termux-ready vs app-private models, filter checks consistently (All/Issues/OK/Opt), plot a 24-sample RAM sparkline, and map SQLite ERROR/WARN entries to root-cause fixes. Why: Makes debugging an offline AI stack transparent and instant.",
                    "Custom Niche Blueprint Engine" to "What: Niche-agnostic configuration for topic, style, tone, query, language, and accent color. How: DataStore blueprint feeds prompts, yt-dlp queries, thumbnail theme, and maps directly to YouTube upload categoryId. Why: Lets you automate any Shorts genre rather than being locked into horror.",
                    "On-Device Thumbnail Studio + Photo Picker" to "What: Native 1280×720 JPEG thumbnail composer with optional custom photo background. How: Launches Android's zero-permission PickVisualMedia Photo Picker and draws vignette, accent rim, and bold outlined text via Canvas/Bitmap. Why: Delivers branded thumbnails offline without requesting broad gallery storage permissions.",
                    "Video Detail Dialog, Upload Retry & Delete" to "What: Full local record viewer inside Stats tab. How: Tapping a video card opens a modal showing full narration script, tags, hashtags, scene prompts, local paths, Delete action, and Upload to YouTube button for RENDERED_LOCAL videos. Why: Recovers cleanly from offline renders without wasting generated assets.",
                    "Quick Device Shortcuts & (i) Info Guides" to "What: One-tap Termux launcher, Battery Optimization Settings shortcut, clickable open-source repo links, and contextual (i) modals. How: Explicit intents launch Termux/Settings safely, and InfoGuideTopic dialogs explain every setting step by step. Why: Eliminates guesswork during one-time Android + Google Cloud setup.",
                    "Strict JSON Validator (Non-Destructive)" to "What: Moshi schema validator for LLM outputs in Flow tab. How: Parses pasted JSON without overwriting your edits unless you tap reload template; verifies title (<70 chars), hashtag-free tags, narration script, and 6–8 scene prompts. Why: Catches malformed scripts before wasting minutes on voice, image, and video rendering.",
                    "Real Android Notifications (PipelineNotifier)" to "What: System status alerts for active automation runs. How: Registers mr_youtube_auto_pipeline notification channel and posts ongoing stage progress, completion, and error alerts (respecting Android 13+ POST_NOTIFICATIONS). Why: Keeps you informed while the pipeline runs in the background.",
                    "WorkManager Scheduler & Real publishAt" to "What: Automated daily execution aligned to your preferred clock time. How: Schedules 24h PeriodicWorkRequest with network/storage constraints and computes the next future ISO-8601 publishAt timestamp for YouTube Data API v3. Why: Ensures consistent daily Shorts drops at your target audience hour.",
                ),
            )
        }

        // How It Works Under The Hood
        item {
            AboutSectionCard(
                title = "How It Works Under The Hood",
                icon = Icons.Rounded.Memory,
                accent = NeonCyan,
                items = listOf(
                    "Lifecycle-Aware Telemetry Loop" to "MainViewModel polls ActivityManager.MemoryInfo, StatFs storage, ConnectivityManager transports, and localhost HTTP /health ping latency every 2s when foregrounded — and automatically pauses when backgrounded (unless a run is active) to preserve battery.",
                    "Step 1 — Research (yt-dlp + Fresh Token Stats)" to "Queries trending Shorts for your chosen niche and refreshes previous uploaded video metrics from YouTube using ensureFreshToken() + HTTP status checks. Hits your view threshold? Flags Part 2 sequel.",
                    "Step 2 — Script & SEO (Qwen 2.5 3B Q4_K_M)" to "Formats prompts with <|im_start|> chat template tags, dynamic CPU thread count (-t), and a 2-attempt JSON extraction & repair loop (plus title truncation & tag cleanup). Exits immediately to free ~2.35 GB RAM.",
                    "Step 3 — Voiceover (Piper TTS EN / HI ONNX)" to "Selects hi_IN-rohan-medium.onnx for Hindi/Bilingual or en_US-lessac-medium.onnx for English (with graceful warning fallback), synthesizing voiceover.wav offline and unloading.",
                    "Step 4 — Auto-Captions (whisper.cpp tiny)" to "Transcribes voiceover.wav into accurate .srt caption segments and unloads immediately.",
                    "Step 5 — Visuals & Thumbnail (SD 1.5 Q4_0)" to "Generates 6–8 vertical 9:16 scene images matching your visual style plus 1 composited thumbnail, then exits to release ~2.60 GB RAM.",
                    "Step 6 — Video Editing (FFmpeg Hardened)" to "Uses single-frame -i inputs (eliminating zoompan duration multiplication bugs), alternating zoom directions, 0.45s xfade crossfades, subtle film grain (noise=alls=4:allf=t+u), EBU R128 loudnorm (-16 LUFS), optional royalty-free BGM, and safe SRT path escaping into 1080×1920 30fps MP4.",
                    "Step 7 — Auto-Upload & Schedule" to "Calls ensureFreshToken(), checks initResumableUpload() HTTP success, uploads MP4 with niche-aware categoryId, madeForKids=false, and scheduled publishAt, logs thumbnail WARN on failure instead of silent drop, and saves video_id in Room SQLite.",
                ),
            )
        }

        // Resources & Storage Footprint
        item {
            AboutSectionCard(
                title = "Device Resources & Footprint",
                icon = Icons.Rounded.Storage,
                accent = NeonViolet,
                items = listOf(
                    "Qwen 2.5 3B Instruct (Q4_K_M)" to "~1.93 GB storage  •  ~2.35 GB peak RAM (released right after scripting).",
                    "Stable Diffusion 1.5 Quantized (Q4_0)" to "~1.65 GB storage  •  ~2.60 GB peak RAM (released right after rendering scenes).",
                    "Whisper.cpp Tiny (ggml-tiny.bin)" to "~75 MB storage  •  ~390 MB peak RAM.",
                    "Piper TTS English Lessac Medium (ONNX + JSON)" to "~63 MB storage  •  ~320 MB peak RAM.",
                    "Piper TTS Hindi Rohan Medium (Optional)" to "~63 MB storage  •  ~320 MB peak RAM (needed only for Hindi/Bilingual narration).",
                    "Android App, Fonts & Room SQLite DB" to "< 20 MB combined (bundled Space Grotesk, Plus Jakarta Sans & JetBrains Mono).",
                    "Recommended Device Specs" to ">= 7–8 GB free storage, >= 4 GB RAM (6–8 GB ideal), Termux from F-Droid, Unrestricted battery mode.",
                ),
            )
        }

        // Android Tech Stack & Libraries
        item {
            AboutSectionCard(
                title = "Android Tech Stack & Libraries",
                icon = Icons.Rounded.Code,
                accent = NeonAmber,
                items = listOf(
                    "Language & UI" to "Kotlin, Jetpack Compose, Material Design 3, animated state navigation + BackHandler, Edge-to-Edge WindowInsets.",
                    "Persistence" to "Room SQLite (with KSP) for videos, logs, runs & models; Jetpack DataStore Preferences for niche blueprint, OAuth tokens, PKCE state & stage checkpoints.",
                    "Networking & JSON" to "Retrofit 2, OkHttp 4 (Range resume downloads + BuildConfig.DEBUG-only logging interceptor), Moshi JSON + KotlinJsonAdapterFactory.",
                    "Background & Media" to "AndroidX WorkManager (24h PeriodicWorkRequest), NotificationCompat (PipelineNotifier), Coil 2, Android Canvas/Bitmap, Photo Picker (PickVisualMedia), Storage Access Framework (SAF).",
                    "Concurrency & Testing" to "Kotlin Coroutines & StateFlow collected with collectAsStateWithLifecycle(), verified with JUnit & Robolectric JVM tests.",
                ),
            )
        }

        // Liquid Glass UI & Visual Design
        item {
            AboutSectionCard(
                title = "Liquid Glass UI & Typography",
                icon = Icons.Rounded.Palette,
                accent = NeonCrimson,
                items = listOf(
                    "Fluid Plasma Canvas" to "Custom Compose Canvas driven by withFrameNanos animating orbiting neon metaball blobs, caustic wave ribbons, and interactive touch repulsion ripples.",
                    "Glass & Spring Physics" to "Translucent obsidian layers with rotating sweep neon rims, specular top glass reflections, sloshing dual-wave Automation Orb, and spring-damped bottom dock capsule.",
                    "Local Bundled Typography" to "Space Grotesk (display headlines), Plus Jakarta Sans (clean body copy), and JetBrains Mono (JSON, commands & live console logs).",
                ),
            )
        }

        // Open-Source Repositories & Model Sources (Copyable)
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = NeonCyan,
                accentSecondary = NeonMint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = NeonMint, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open-Source & Model Sources", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    }
                    listOf(
                        "llama.cpp" to "https://github.com/ggerganov/llama.cpp",
                        "whisper.cpp" to "https://github.com/ggerganov/whisper.cpp",
                        "piper TTS" to "https://github.com/rhasspy/piper",
                        "stable-diffusion.cpp" to "https://github.com/leejet/stable-diffusion.cpp",
                        "yt-dlp" to "https://github.com/yt-dlp/yt-dlp",
                        "FFmpeg" to "https://github.com/FFmpeg/FFmpeg",
                        "Termux" to "https://github.com/termux/termux-app",
                        "Qwen 2.5 3B GGUF" to "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF",
                        "SD 1.5 GGUF" to "https://huggingface.co/second-state/stable-diffusion-v1-5-GGUF",
                        "Piper Voices (EN & HI)" to "https://huggingface.co/rhasspy/piper-voices",
                    ).forEach { (label, url) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                                Text(url, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            IconButton(onClick = { clipboard.setText(AnnotatedString(url)) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label URL", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Permissions & Privacy
        item {
            AboutSectionCard(
                title = "Permissions, Security & Privacy",
                icon = Icons.Rounded.Security,
                accent = NeonMint,
                items = listOf(
                    "Persisted PKCE + CSRF State Validation" to "What: OAuth verifier & random state saved in DataStore across process death. Why: Protects login callbacks against forged redirects and prevents broken logins if Android reclaims memory during browser sign-in.",
                    "Android Cloud Backup Exclusions" to "What: backup_rules.xml and data_extraction_rules.xml exclude mr_youtube_auto_prefs.preferences_pb (OAuth tokens) and mr_youtube_auto.db. Why: Keeps sensitive credentials and local records off third-party cloud backups and device transfers.",
                    "Debug-Only HTTP Logging" to "What: OkHttp HttpLoggingInterceptor attaches only when BuildConfig.DEBUG is true. Why: Prevents OAuth tokens or secrets from ever leaking to release logcat.",
                    "Localhost-Only Cleartext Rule" to "network_security_config.xml blocks plain HTTP to the internet and allows HTTP strictly for 127.0.0.1 / localhost (your Termux server).",
                    "Zero Broad Storage Permissions" to "Uses Android Photo Picker (PickVisualMedia) for thumbnail backgrounds and Storage Access Framework (OpenDocument / CreateDocument) for client_secret.json and script export.",
                    "INTERNET, ACCESS_NETWORK_STATE & POST_NOTIFICATIONS" to "Used for downloading open-source models, YouTube OAuth 2.0 upload/stats, local Termux communication, and live Android 13+ pipeline notifications.",
                    "WAKE_LOCK, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE" to "Allows WorkManager to resume scheduled daily runs cleanly across reboots.",
                    "Zero Paid Cloud APIs & Zero Tracking" to "No hidden analytics SDKs, no ads, and no paid AI subscription keys.",
                ),
            )
        }
    }
}

@Composable
private fun AboutSectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    items: List<Pair<String, String>>,
) {
    LiquidGlassCard(
        cornerRadius = 24.dp,
        accentPrimary = accent,
        accentSecondary = NeonCyan,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
            items.forEach { (heading, detail) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.045f))
                        .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .padding(11.dp),
                ) {
                    Text(heading, style = MaterialTheme.typography.titleSmall, color = accent)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}
