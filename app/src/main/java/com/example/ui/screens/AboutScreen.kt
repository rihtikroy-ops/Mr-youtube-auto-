package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidNeonButton
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet

object DeveloperCredits {
    const val NAME = "Sajan Rana"
    const val PHONE = "+91 7449689173"
    const val PHONE_URI = "tel:+917449689173"
    const val EMAIL = "sajanrana602@gmail.com"
}

@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val palette = LocalAppPalette.current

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
                        tint = palette.primary,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text("DEVELOPER & ARCHITECTURE CREDITS", style = MaterialTheme.typography.labelMedium, color = palette.primary)
                    Text("About Mr YouTube Auto", style = MaterialTheme.typography.headlineLarge, color = palette.textPrimary)
                }
            }
        }

        // TOP DEVELOPER CARD (Prominent Lead Developer Credits: Sajan Rana)
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentPrimary = palette.mint,
                accentSecondary = palette.primary,
                modifier = Modifier.fillMaxWidth().testTag("about_developer_card"),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(palette.mint.copy(alpha = 0.18f))
                                .border(1.6.dp, palette.mint, CircleShape),
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.mint, modifier = Modifier.size(28.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("DEVELOPER & CREATOR", style = MaterialTheme.typography.labelSmall, color = palette.mint, fontWeight = FontWeight.Bold)
                            Text(DeveloperCredits.NAME, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)
                            Text("Android Architect • Offline AI & Automation Systems", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        }
                    }

                    // Phone row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, palette.primary.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, tint = palette.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Phone", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            Text(DeveloperCredits.PHONE, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        }
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(DeveloperCredits.PHONE)) },
                            modifier = Modifier.testTag("copy_dev_phone"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Phone", tint = palette.primary)
                        }
                    }

                    // Email row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, palette.mint.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Email, contentDescription = null, tint = palette.mint, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Email", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            Text(DeveloperCredits.EMAIL, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        }
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(DeveloperCredits.EMAIL)) },
                            modifier = Modifier.testTag("copy_dev_email"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Email", tint = palette.mint)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidNeonButton(
                            text = "Call Developer",
                            icon = Icons.Rounded.Call,
                            accentStart = palette.primary,
                            accentEnd = palette.mint,
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(DeveloperCredits.PHONE_URI)))
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        LiquidNeonButton(
                            text = "Email Developer",
                            icon = Icons.Rounded.Email,
                            accentStart = palette.mint,
                            accentEnd = palette.tertiary,
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${DeveloperCredits.EMAIL}")).apply {
                                            putExtra(Intent.EXTRA_SUBJECT, "Mr YouTube Auto — Support / Inquiry")
                                        },
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // App Identity Card
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentPrimary = palette.primary,
                accentSecondary = palette.tertiary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(palette.primary.copy(alpha = 0.16f))
                                .border(1.4.dp, palette.primary, CircleShape),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.primary, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Mr YouTube Auto", style = MaterialTheme.typography.titleLarge, color = palette.textPrimary)
                            Text(
                                "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • ${BuildConfig.APPLICATION_ID}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted,
                            )
                        }
                    }
                    Text(
                        "Mr YouTube Auto is a complete zero-paid-API, local-first Android AI studio & YouTube Shorts automation suite: Copilot Qwen Chat + Photo Prompt Editor + Offline PDF Studio, Auto Clips Engine, Clip Queue & Random Viral Auto-Pilot, One-Tap Free AI Agent Hub, Multi-Theme System (including Hacker Matrix Terminal), and a Biometric/Password-Protected Premium Admin Vault.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                }
            }
        }

        // Core Features (Frontline Studio + Premium Vault)
        item {
            AboutSectionCard(
                title = "Core Studio & Vault Features (What • How • Why)",
                icon = Icons.Rounded.Layers,
                accent = palette.mint,
                items = listOf(
                    "Frontline Copilot (Qwen Chat + Error Self-Fixer)" to "What: Offline AI Qwen chatbox + automatic diagnostic repair engine. How: Routes creative queries to local Qwen 2.5 3B when Termux bridge is online, falls back to instant offline Copilot templates, and parses bug/error/fix prompts into 1-tap repair actions. Why: Solve issues and generate viral SEO scripts anywhere.",
                    "Offline Prompt Photo Editor (Crop, Rotate, Grades & Text)" to "What: On-device photo studio inside Copilot. How: Uses zero-permission PickVisualMedia Photo Picker + Android ColorMatrix, Matrix rotation, aspect ratio cropping (9:16, 1:1, 16:9), radial vignette glow, neon border & text overlay, OOM-protected via inSampleSize. Why: Design Shorts covers & thumbnails privately.",
                    "Offline PDF Create & Edit Studio" to "What: Full local PDF creator, annotator, watermark stamper & page previewer. How: Renders multi-page A4 documents via Android PdfDocument + StaticLayout or imports PDFs via OpenDocument + PdfRenderer to stamp watermarks and append edit pages. Why: Draft scripts, briefs & client PDFs offline.",
                    "Auto Clips Studio (YouTube URL / Channel + Local MP4)" to "What: <=60s viral clipper with ratio (9:16, 1:1, 16:9, 4:5), quality (720p/1080p/4K), filters, transitions, start offset, burned captions & SEO pack. How: Dispatches yt-dlp/FFmpeg on Termux when online, or trims local MP4 via MediaExtractor+MediaMuxer (sync-frame aligned) and renders native Canvas/Codec MP4 highlights offline.",
                    "Clip Queue & Random Viral Auto-Pilot" to "What: Saved/Scheduled/Uploaded clip manager with looping VideoView playback, search filter, Channel SEO Kit generator, and daily auto-pilot scheduler.",
                    "Settings, Hacker Matrix Theme & Deep Encyclopedia" to "What: Theme studio (Hacker Terminal, Liquid Obsidian, Cyber Synthwave, Stealth Titanium), Reduced Motion FPS boost, live cache inspector/cleaner, 12-point self-audit, and searchable technical docs for every button & metric.",
                    "Biometric & Password-Gated Premium Admin Vault" to "What: Protects all 6 advanced automation controls (Home, Live, Flow, Models, Stats, Setup) behind SHA-256 credential verification + AndroidX BiometricPrompt.",
                    "Built-In Termux Runner & Live Console" to "What: Automated installer and bridge launcher powered by Termux RUN_COMMAND + TermuxResultReceiver with bridge.pid safety, nohup background daemon, live stdout/stderr console & bug report export.",
                ),
            )
        }

        // How It Works Under The Hood
        item {
            AboutSectionCard(
                title = "7-Stage Pipeline Under The Hood",
                icon = Icons.Rounded.Memory,
                accent = palette.primary,
                items = listOf(
                    "Lifecycle-Aware Telemetry Loop" to "MainViewModel polls ActivityManager.MemoryInfo, StatFs storage, ConnectivityManager transports, and localhost HTTP /health ping latency every 2s when foregrounded — and automatically pauses when backgrounded (unless a run is active).",
                    "Step 1 — Research (yt-dlp + Fresh Token Stats)" to "Queries trending Shorts for your chosen niche and refreshes previous uploaded video metrics from YouTube using ensureFreshToken() + HTTP status checks. Hits your view threshold? Flags Part 2 sequel.",
                    "Step 2 — Script & SEO (Qwen 2.5 3B Q4_K_M)" to "Formats prompts with <|im_start|> chat template tags, dynamic CPU thread count (-t), and a 2-attempt JSON extraction & repair loop. Exits immediately to free ~2.35 GB RAM.",
                    "Step 3 — Voiceover (Piper TTS EN / HI ONNX)" to "Selects hi_IN-rohan-medium.onnx for Hindi/Bilingual or en_US-lessac-medium.onnx for English, synthesizing voiceover.wav offline and unloading.",
                    "Step 4 — Auto-Captions (whisper.cpp tiny)" to "Transcribes voiceover.wav into accurate .srt caption segments and unloads immediately.",
                    "Step 5 — Visuals & Thumbnail (SD 1.5 Q4_0)" to "Generates 6–8 vertical 9:16 scene images matching your visual style plus 1 composited thumbnail, then exits to release ~2.60 GB RAM.",
                    "Step 6 — Video Editing (FFmpeg / MediaCodec)" to "Uses alternating Ken Burns zoom, 0.45s crossfades, subtle film grain, EBU R128 loudnorm (-16 LUFS), optional BGM, and safe SRT burn-in into 1080×1920 30fps MP4.",
                    "Step 7 — Auto-Upload & Schedule" to "Calls ensureFreshToken(), initResumableUpload(), uploads MP4 with niche categoryId & future publishAt timestamp, and saves records in Room SQLite.",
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
                    "Android App, Fonts & Room SQLite DB" to "< 22 MB combined (bundled Space Grotesk, Plus Jakarta Sans & JetBrains Mono).",
                    "Recommended Device Specs" to ">= 7–8 GB free storage for full local LLM, >= 4 GB RAM (6–8 GB ideal), F-Droid Termux (optional for Inbuilt mode).",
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
                    "Languages & Runtime" to "100% Kotlin (Android UI & Engines) + Python 3 (Termux Fast HTTP Orchestrator) + Bash (Automated Termux Installer).",
                    "UI & Multi-Theme Engine" to "Jetpack Compose, Material Design 3, Dynamic LocalAppPalette (4 Themes incl. Hacker Matrix), BackHandler routing, Edge-to-Edge WindowInsets.",
                    "Persistence & Schema v3" to "Room SQLite (with KSP) across 6 entities (videos, models, logs, runs, clip_queue, chat_messages) + Jetpack DataStore Preferences.",
                    "Networking & JSON" to "Retrofit 2, OkHttp 4 (Range resume downloads + BuildConfig.DEBUG-only logging interceptor), Moshi JSON + KotlinJsonAdapterFactory.",
                    "Background, Biometrics & Media" to "AndroidX WorkManager, BiometricPrompt, NotificationCompat, Coil 2, Canvas/Bitmap/PdfDocument/PdfRenderer, MediaExtractor/MediaMuxer/MediaCodec, PickVisualMedia, SAF.",
                    "Concurrency & Verification" to "Kotlin Coroutines & StateFlow collected with collectAsStateWithLifecycle(), verified with JUnit & Robolectric JVM tests.",
                ),
            )
        }

        // Liquid Glass UI & Themes
        item {
            AboutSectionCard(
                title = "Multi-Theme Liquid Glass UI & Typography",
                icon = Icons.Rounded.Palette,
                accent = palette.secondary,
                items = listOf(
                    "4 Switchable Studio Themes" to "Switch live in Settings between Hacker Terminal (Matrix phosphor green + cyber coordinate grid), Liquid Obsidian, Cyber Synthwave, and Stealth Titanium Gold.",
                    "Reduced Motion Turbo Mode" to "Reusable Path rendering + optional Reduced Motion switch eliminates background 60fps canvas redraws for faster scrolling and cooler battery.",
                    "Local Bundled Typography" to "Space Grotesk (display headlines), Plus Jakarta Sans (clean body copy), and JetBrains Mono (terminal stats, JSON, commands & live console logs).",
                ),
            )
        }

        // Open-Source Repositories & Model Sources (Copyable)
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentPrimary = palette.primary,
                accentSecondary = palette.mint,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = palette.mint, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open-Source & Model Sources", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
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
                                Text(label, style = MaterialTheme.typography.labelLarge, color = palette.primary)
                                Text(url, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                            IconButton(onClick = { clipboard.setText(AnnotatedString(url)) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy $label URL", tint = palette.textSecondary)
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
                    "SHA-256 Admin Vault + BiometricPrompt" to "Protects Admin Vault credentials via SHA-256 digest verification and Android BiometricPrompt rather than storing plaintext credentials in UI code.",
                    "Persisted PKCE + CSRF State Validation" to "OAuth verifier & random state persist safely across process death to block forged redirect attacks.",
                    "Android Cloud Backup Exclusions" to "backup_rules.xml and data_extraction_rules.xml exclude mr_youtube_auto_prefs.preferences_pb and mr_youtube_auto.db.",
                    "Debug-Only HTTP Logging & Localhost Rule" to "HttpLoggingInterceptor attaches only in DEBUG builds; network_security_config permits HTTP strictly for 127.0.0.1 / localhost.",
                    "Zero Broad Storage Permissions" to "Uses Android Photo Picker (PickVisualMedia) and Storage Access Framework (OpenDocument / CreateDocument) exclusively.",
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
    val palette = LocalAppPalette.current
    LiquidGlassCard(
        cornerRadius = 24.dp,
        accentPrimary = accent,
        accentSecondary = palette.primary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.textPrimary)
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
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                }
            }
        }
    }
}
