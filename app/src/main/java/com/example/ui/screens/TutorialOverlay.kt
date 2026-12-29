package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidNeonButton
import com.example.ui.components.LiquidProgressBar
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import kotlinx.coroutines.launch

private data class TutorialBullet(val title: String, val detail: String, val accent: Color)

private data class TutorialPageData(
    val badge: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentA: Color,
    val accentB: Color,
    val showHeroImage: Boolean = false,
    val bullets: List<TutorialBullet>,
)

private val tutorialPages = listOf(
    TutorialPageData(
        badge = "STEP 1 / 8  •  FRONTLINE STUDIO",
        title = "Copilot Chat, Photo & PDF Studio",
        subtitle = "Zero setup needed on open! Chat offline with Qwen / Inbuilt Copilot, fix app errors via prompts, edit photos, and create/edit PDFs locally.",
        icon = Icons.Rounded.AutoAwesome,
        accentA = NeonCyan,
        accentB = NeonViolet,
        showHeroImage = true,
        bullets = listOf(
            TutorialBullet("AI Chat & Auto Error Fixer", "Type 'fix bridge error', 'hybrid without Termux', or ask for YouTube scripts/SEO — includes Copy Reply & Export Reply as PDF!", NeonCyan),
            TutorialBullet("Offline Prompt Photo Editor", "Pick any gallery image, pick 9:16/1:1/16:9 crop + Rotate 90°, type filters ('neon glow contrast text VIRAL') & save HD JPG.", NeonViolet),
            TutorialBullet("Offline PDF Create & Edit Studio", "Generate crisp A4 PDFs from prompts, or pick an existing PDF to stamp diagonal watermarks & append edited pages.", NeonMint),
            TutorialBullet("Developer Credits (Sajan Rana)", "Open Settings -> About anytime for Lead Developer contact (+91 7449689173 • sajanrana602@gmail.com) & architecture credits.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 2 / 8  •  AUTO CLIPS & QUEUE",
        title = "Viral Clipper, SEO & Auto-Pilot",
        subtitle = "Turn YouTube links, Channels (@handle), or local MP4 videos into <=60s viral Shorts with ratio, filters, captions, SEO & scheduled upload.",
        icon = Icons.Rounded.ContentCut,
        accentA = NeonMint,
        accentB = NeonCyan,
        bullets = listOf(
            TutorialBullet("Link, Channel Scanner & Local MP4", "Scan top viral channel videos or trim local MP4s from Auto Peak / 0s / 15s / 30s with clean sync-frame seeking.", NeonCyan),
            TutorialBullet("Ratios, Quality, Filters & Captions", "Choose 9:16, 1:1, 16:9, or 4:5 • 720p/1080p/4K • Cinematic/Neon/Vintage/B&W • Transitions & SRT captions.", NeonViolet),
            TutorialBullet("Copy SEO Pack & Save MP4 Copy", "Edit AI-generated Title, Description, Tags & Hashtags, copy everything in 1 tap, save MP4 locally, or Approve Upload.", NeonMint),
            TutorialBullet("Queue & Random Niche Auto-Pilot", "Preview looping videos in Queue, search by keyword, generate a Channel SEO Kit & drop daily viral clips automatically.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 3 / 8  •  THEMES & SETTINGS",
        title = "Hacker Matrix Theme & Encyclopedia",
        subtitle = "Customize visuals, boost FPS speed, clean scratch cache, run a 12-point Self-Audit & read deep technical docs inside Settings.",
        icon = Icons.Rounded.Palette,
        accentA = NeonMint,
        accentB = NeonAmber,
        bullets = listOf(
            TutorialBullet("4 Studio Themes (Hacker Terminal!)", "Switch live to Hacker Terminal (Matrix phosphor green grid + scan wave), Liquid Obsidian, Cyber Synthwave, or Stealth Gold.", NeonMint),
            TutorialBullet("Reduced Motion (Smooth FPS Mode)", "Pause background 60fps metaball physics anytime to unlock ultra-smooth scrolling and longer battery life.", NeonCyan),
            TutorialBullet("Safe Temp Cache Cleaner & Self-Audit", "Inspect exact MB used by Photos/PDFs/Clips/Models and clean scratch cache without touching your saved videos or models.", NeonAmber),
            TutorialBullet("Searchable Deep App Encyclopedia", "Tap any topic in Settings to inspect Basic Summary, Step-by-Step Enable guide, Code Architecture & Note Cards.", NeonViolet),
        ),
    ),
    TutorialPageData(
        badge = "STEP 4 / 8  •  PREMIUM ADMIN VAULT",
        title = "How Your Daily Automation Works",
        subtitle = "Tap PREMIUM (top-right) & unlock via Biometric or Admin login to access all 6 automated 7-stage YouTube Shorts production tabs.",
        icon = Icons.Rounded.RocketLaunch,
        accentA = NeonAmber,
        accentB = NeonCyan,
        bullets = listOf(
            TutorialBullet("1. Research (yt-dlp + Room SQLite)", "Searches trending Shorts for YOUR niche and checks previous video views. Hits your threshold? Writes Part 2 automatically.", NeonCyan),
            TutorialBullet("2. Script & SEO (Qwen 2.5 3B GGUF)", "Produces validated JSON: title (<70 chars), description, tags, narration, 6–8 scene prompts & thumbnail hook.", NeonViolet),
            TutorialBullet("3. Voice → Captions → Visuals", "Piper TTS (English or Hindi ONNX) → whisper.cpp (.srt) → SD 1.5 (vertical 9:16 scenes + Canvas thumbnail).", NeonCrimson),
            TutorialBullet("4. FFmpeg Render → Auto-Upload", "Alternating Ken Burns zoom, 0.45s crossfades, loudnorm audio, safe SRT burn-in & future YouTube Data API v3 publishAt.", NeonMint),
        ),
    ),
    TutorialPageData(
        badge = "STEP 5 / 8  •  TERMUX-NATIVE MODELS",
        title = "Unified Model Downloads & RAM Safety",
        subtitle = "Start the Termux bridge or use 1-Tap AI Agent Hub so models install straight into ~/mr_youtube_auto/models/ — freeing 100% RAM after each stage.",
        icon = Icons.Rounded.Memory,
        accentA = NeonViolet,
        accentB = NeonCyan,
        bullets = listOf(
            TutorialBullet("Qwen 2.5 3B Instruct (Q4_K_M)", "~1.93 GB disk • ~2.35 GB peak RAM during scripting, then fully unloaded.", NeonCyan),
            TutorialBullet("Stable Diffusion 1.5 Quantized (Q4_0)", "~1.65 GB disk • ~2.60 GB peak RAM while generating 6–8 vertical scenes.", NeonCrimson),
            TutorialBullet("Piper EN / Optional Hindi + Whisper Tiny", "~138 MB combined (+ ~63 MB optional hi_IN-rohan-medium.onnx for Hindi/Bilingual voice).", NeonMint),
            TutorialBullet("Resume, Cancel & SHA-256 Check", "All downloads support HTTP Range resume, Cancel anytime, and VERIFYING integrity status.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 6 / 8  •  ONE-TIME VAULT SETUP",
        title = "Quick Checklist & Termux Runner",
        subtitle = "Keep Engine Mode on 'Hybrid Auto' so runs ALWAYS succeed even without Termux, or unlock full local AI in 5 steps:",
        icon = Icons.Rounded.CheckCircle,
        accentA = NeonMint,
        accentB = NeonCyan,
        bullets = listOf(
            TutorialBullet("Step 1: Choose Niche or Master Prompt", "Home -> Master AI Prompt Box or Niche Config sets prompts, visual style, language & YouTube categoryId.", NeonCyan),
            TutorialBullet("Step 2: Unlock Termux Once (F-Droid)", "In Vault -> Setup, install Termux from F-Droid, tap 'Copy Unlock & Open Termux', paste once & press Enter.", NeonMint),
            TutorialBullet("Step 3: Tap 'RUN Auto-Setup'", "Grant permission & press ONE button — setup.sh & orchestrator.py deploy automatically and stream live logs!", NeonViolet),
            TutorialBullet("Step 4: Import free client_secret.json", "Enable YouTube Data API v3 with redirect http://localhost:8787/oauth2callback -> Import JSON & Connect YouTube.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 7 / 8  •  ANALYTICS & DIAGNOSTICS",
        title = "Live Telemetry, Checkpoints & Stats",
        subtitle = "Every metric comes directly from Android system APIs, Termux /health, and Room SQLite — zero mock data:",
        icon = Icons.Rounded.Explore,
        accentA = NeonCyan,
        accentB = NeonCrimson,
        bullets = listOf(
            TutorialBullet("Live Tab — Hardware & Readiness %", "24-sample RAM sparkline, Disk GB, Bridge latency ms, Stage Checkpoints (Resume/Cancel) & Root-cause Error Fixes.", NeonMint),
            TutorialBullet("Flow Tab — Photo Picker Thumbnails", "Composite custom 1280×720 thumbnails via zero-permission PickVisualMedia + non-destructive Moshi JSON validator.", NeonCrimson),
            TutorialBullet("Stats Tab — Views Sync & Upload Retry", "Pulls live YouTube Views/Likes/Comments via auto-refreshed OAuth tokens and lets you retry RENDERED_LOCAL uploads.", NeonViolet),
            TutorialBullet("WorkManager & Foreground Polling", "24h daily schedule survives reboots; telemetry automatically pauses in background when idle.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 8 / 8  •  SECURITY & STACK",
        title = "Privacy Rules & Open-Source Engine",
        subtitle = "Zero broad storage permissions, SHA-256 Vault authentication, and local open-source craftsmanship:",
        icon = Icons.Rounded.Block,
        accentA = NeonCrimson,
        accentB = NeonAmber,
        bullets = listOf(
            TutorialBullet("Vault + Persisted PKCE + CSRF State", "SHA-256 Admin lock + BiometricPrompt; OAuth verifier & CSRF state survive process death across redirects.", NeonMint),
            TutorialBullet("Excluded Cloud Backups & Release Logs", "backup_rules.xml excludes OAuth tokens and SQLite DB; HTTP logging strips itself in release builds.", NeonCyan),
            TutorialBullet("Zero Broad Storage Permissions", "Strictly uses PickVisualMedia, OpenDocument, and CreateDocument (Google Play Policy compliant).", NeonViolet),
            TutorialBullet("Open-Source Core Stack", "llama.cpp, whisper.cpp, piper TTS, stable-diffusion.cpp, yt-dlp, FFmpeg & Jetpack Compose M3.", NeonAmber),
        ),
    ),
)

@Composable
fun TutorialOverlay(
    visible: Boolean,
    onDismiss: (markCompleted: Boolean) -> Unit,
) {
    val palette = LocalAppPalette.current
    BackHandler(enabled = visible) {
        onDismiss(true)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.94f),
        exit = fadeOut() + scaleOut(targetScale = 0.96f),
    ) {
        val pagerState = rememberPagerState(pageCount = { tutorialPages.size })
        val scope = rememberCoroutineScope()
        val progress = (pagerState.currentPage + 1).toFloat() / tutorialPages.size.toFloat()
        val currentPage = tutorialPages[pagerState.currentPage]

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.voidBg.copy(alpha = 0.94f))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "INTERACTIVE STUDIO & VAULT GUIDE",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primary,
                        )
                        Text(
                            text = "Mr YouTube Auto",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary,
                        )
                    }
                    IconButton(
                        onClick = { onDismiss(true) },
                        modifier = Modifier.testTag("tutorial_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_tutorial),
                            tint = palette.textSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LiquidProgressBar(
                    progress = progress,
                    startColor = currentPage.accentA,
                    endColor = currentPage.accentB,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tutorialPages.indices.forEach { idx ->
                        val active = idx == pagerState.currentPage
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (active) Brush.horizontalGradient(listOf(palette.primary, palette.secondary))
                                        else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.14f))),
                                    ),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    pageSpacing = 12.dp,
                ) { pageIdx ->
                    val data = tutorialPages[pageIdx]
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 28.dp,
                        accentPrimary = data.accentA,
                        accentSecondary = data.accentB,
                        fillAlpha = 0.72f,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(18.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(data.accentA.copy(alpha = 0.18f))
                                        .border(1.2.dp, data.accentA.copy(alpha = 0.8f), CircleShape),
                                ) {
                                    Icon(
                                        imageVector = data.icon,
                                        contentDescription = null,
                                        tint = data.accentA,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = data.badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = data.accentA,
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Text(text = data.title, style = MaterialTheme.typography.displayMedium, color = palette.textPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = data.subtitle, style = MaterialTheme.typography.bodyLarge, color = palette.textSecondary)

                            if (data.showHeroImage) {
                                Spacer(modifier = Modifier.height(14.dp))
                                val previewPainter = if (LocalInspectionMode.current) {
                                    painterResource(R.drawable.img_tutorial_pipeline)
                                } else null
                                AsyncImage(
                                    model = R.drawable.img_tutorial_pipeline,
                                    contentDescription = stringResource(R.string.cd_tutorial_pipeline),
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(1.dp, palette.primary.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            data.bullets.forEach { bullet ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 5.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .border(1.dp, bullet.accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                ) {
                                    Column {
                                        Text(
                                            text = bullet.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = bullet.accent,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = bullet.detail,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary.copy(alpha = 0.9f),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (pagerState.currentPage > 0) {
                        LiquidNeonButton(
                            text = "Back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            accentStart = palette.textMuted,
                            accentEnd = palette.tertiary,
                            testTag = "tutorial_prev_button",
                            onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        LiquidNeonButton(
                            text = "Skip",
                            accentStart = palette.textMuted,
                            accentEnd = palette.tertiary,
                            testTag = "tutorial_skip_button",
                            onClick = { onDismiss(true) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    val isLast = pagerState.currentPage == tutorialPages.lastIndex
                    LiquidNeonButton(
                        text = if (isLast) "Get Started" else "Next Step",
                        icon = if (isLast) Icons.Rounded.RocketLaunch else Icons.AutoMirrored.Rounded.ArrowForward,
                        accentStart = palette.primary,
                        accentEnd = if (isLast) palette.mint else palette.secondary,
                        testTag = if (isLast) "tutorial_finish_button" else "tutorial_next_button",
                        onClick = {
                            if (isLast) onDismiss(true)
                            else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        },
                        modifier = Modifier.weight(1.4f),
                    )
                }
            }
        }
    }
}
