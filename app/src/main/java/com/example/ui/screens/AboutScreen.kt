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
                title = "Core Features",
                icon = Icons.Rounded.Layers,
                accent = NeonMint,
                items = listOf(
                    "Real-Time Live Monitor (Live Tab)" to "Continuously tracks device RAM, free disk space, network type, Termux bridge ping latency (ms), active AI model, live run elapsed timer, total readiness %, generated vs remaining artifacts (7/7), and a 24-sample animated RAM sparkline chart.",
                    "13-Point System Health Matrix" to "Audits Internet, Channel Niche, Storage (>=7 GB), RAM headroom, Termux Bridge, Qwen 2.5 3B, Piper TTS, Whisper.cpp, SD 1.5, FFmpeg/yt-dlp, Optional BGM, YouTube OAuth 2.0, and WorkManager Scheduler — explaining WHY any item is failing, HOW to fix it, and giving a one-tap Fix button.",
                    "Intelligent Error Root-Cause Analyzer" to "Reads ERROR/WARN entries from Room SQLite in real time and classifies bridge disconnects, OAuth expiry/mismatch, low storage, missing binaries/models, JSON schema failures, and API quota errors into actionable fix instructions.",
                    "Custom Niche Blueprint Engine" to "Choose any topic (Science, Tech, Motivation, History, Finance, Fitness, Gaming, Horror, or Custom), visual style, tone instructions, research query, and brand accent color before automation starts.",
                    "Sequential RAM-Safe 7-Stage Pipeline" to "Loads exactly one AI model per stage inside an isolated Termux subprocess, then unloads and reclaims 100% of RAM before the next stage launches.",
                    "Interactive Setup & (i) Info Guides" to "Every connection, OAuth credential, model download, path, and scheduler rule includes a tap-to-open step-by-step guide in plain English.",
                    "On-Device Thumbnail Studio (Canvas)" to "Generates 1280×720 JPEG thumbnails natively with Android Canvas/Bitmap, vignette, accent rim frame, and bold outlined typography — zero cloud rendering cost.",
                    "Strict JSON Schema Validator" to "Moshi-powered validator guarantees LLM output includes title (<70 chars), SEO description, hashtag-free tags, narration pacing, 6–8 scene prompts, and thumbnail text.",
                    "Resumable Model Auto-Installer" to "HTTP Range resume downloads with real StatFs free storage checks and optional SHA-256 verification.",
                    "YouTube Data API v3 + PKCE OAuth 2.0" to "Zero-password login via your own free Google Cloud client_secret.json with automatic refresh-token renewal, resumable MP4 upload, custom thumbnail upload, and manual code paste fallback.",
                    "Local Analytics & Part 2 Feedback Loop" to "Room SQLite tracks uploaded video_id, views, likes, and comments. When your latest Short meets your custom view threshold, the next run automatically writes a sequel.",
                    "WorkManager Daily Scheduler" to "Schedules hands-free daily execution at your preferred hour/minute with network and low-storage safety constraints.",
                    "Bundled Script Exporter" to "Preview, copy, or save setup.sh, orchestrator.py, and README.md directly to your phone via Storage Access Framework.",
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
                    "Real-Time Telemetry Sampling Loop" to "MainViewModel polls real Android ActivityManager.MemoryInfo, StatFs disk blocks, ConnectivityManager transports, and localhost HTTP /health ping latency every 2 seconds on background coroutines, pushing immutable StateFlow snapshots to Jetpack Compose.",
                    "Step 1 — Research (yt-dlp)" to "Queries YouTube Shorts using your custom niche search query and reads your latest uploaded video metrics from Room SQLite.",
                    "Step 2 — Script & SEO (Qwen 2.5 3B Q4_K_M)" to "Generates strict JSON tailored to your niche, visual style, language mode, and Part 2 rule via llama.cpp. Process exits immediately after to free ~2.35 GB RAM.",
                    "Step 3 — Voiceover (Piper TTS ONNX)" to "Synthesizes narration_script offline into voiceover.wav and unloads.",
                    "Step 4 — Auto-Captions (whisper.cpp tiny)" to "Transcribes voiceover.wav into accurate .srt caption segments and unloads.",
                    "Step 5 — Visuals & Thumbnail (SD 1.5 Q4)" to "Generates 6–8 vertical 9:16 scene images in your visual style plus 1 composited thumbnail with Pillow/Canvas and unloads.",
                    "Step 6 — Video Editing (FFmpeg)" to "Applies Ken Burns zoom/pan, subtle grain, vignette, mixes optional royalty-free BGM at 14% volume, burns in bold styled subtitles, and outputs 1080×1920 30fps MP4.",
                    "Step 7 — Auto-Upload & Schedule" to "Refreshes your OAuth 2.0 token, executes resumable videos.insert + thumbnails.set (madeForKids=false), and saves the video_id into SQLite.",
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
                    "Piper TTS Lessac Medium (ONNX + JSON)" to "~63 MB storage  •  ~320 MB peak RAM.",
                    "Android App, Fonts & Room SQLite DB" to "< 20 MB combined (bundled Space Grotesk, Plus Jakarta Sans & JetBrains Mono).",
                    "Recommended Device Specs" to ">= 7–8 GB free storage, >= 4 GB RAM (6–8 GB ideal), Termux from F-Droid, Battery Optimization set to Unrestricted.",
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
                    "Language & UI" to "Kotlin, Jetpack Compose, Material Design 3, Navigation via animated state transitions + BackHandler, Edge-to-Edge WindowInsets.",
                    "Persistence" to "Room SQLite (with KSP annotation processor) for structured history, logs, runs & models; Jetpack DataStore Preferences for settings & niche blueprint.",
                    "Networking & JSON" to "Retrofit 2, OkHttp 4 (streaming downloads + HTTP Range resume), Logging Interceptor, Moshi JSON + KotlinJsonAdapterFactory.",
                    "Background & Media" to "AndroidX WorkManager (24h PeriodicWorkRequest), Coil 2 (async image decoding), Android Canvas/Bitmap, Storage Access Framework (SAF).",
                    "Concurrency" to "Kotlin Coroutines & StateFlow collected safely via collectAsStateWithLifecycle().",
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
                        "Piper Voices" to "https://huggingface.co/rhasspy/piper-voices",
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
                    "INTERNET & ACCESS_NETWORK_STATE" to "Used for downloading open-source models, YouTube OAuth 2.0 login/upload, and talking to your local Termux bridge.",
                    "Localhost-Only Cleartext Rule" to "network_security_config.xml blocks plain HTTP to the internet and allows HTTP strictly for 127.0.0.1 / localhost (your Termux server).",
                    "POST_NOTIFICATIONS" to "Optional runtime permission on Android 13+ for pipeline status alerts.",
                    "WAKE_LOCK, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE" to "Allows WorkManager to resume scheduled daily runs cleanly across reboots.",
                    "Zero Broad Storage Permissions" to "Uses Android Storage Access Framework (OpenDocument / CreateDocument) for importing client_secret.json and exporting scripts.",
                    "Zero Paid Cloud APIs & Zero Tracking" to "No hidden analytics SDKs, no third-party ad networks, and no paid AI subscription keys. Your OAuth tokens stay strictly on your device in DataStore.",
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
