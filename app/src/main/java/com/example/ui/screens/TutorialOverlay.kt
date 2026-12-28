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
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Memory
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
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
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
        badge = "STEP 1 / 7  •  HOW IT WORKS",
        title = "Your Niche, Automated Daily",
        subtitle = "Zero paid AI APIs! Pick ANY YouTube Shorts niche and language (English, Hindi, or Bilingual) — the app orchestrates all 7 stages locally on your phone.",
        icon = Icons.Rounded.AutoAwesome,
        accentA = NeonCyan,
        accentB = NeonViolet,
        showHeroImage = true,
        bullets = listOf(
            TutorialBullet("1. Research (yt-dlp + Room SQLite)", "Searches trending Shorts for YOUR niche and checks real previous video views. Hits your threshold? Writes Part 2 automatically.", NeonCyan),
            TutorialBullet("2. Script & SEO (Qwen 2.5 3B GGUF)", "Uses chat template + 2-attempt JSON repair to produce strict JSON: title (<70 chars), description, tags, narration, 6–8 scene prompts & thumbnail hook.", NeonViolet),
            TutorialBullet("3. Voice → Captions → Visuals", "Piper TTS (English or Hindi ONNX) → whisper.cpp (.srt) → quantized SD 1.5 (vertical 9:16 scenes + thumbnail overlay).", NeonCrimson),
            TutorialBullet("4. FFmpeg Render → Auto-Upload", "Applies alternating Ken Burns zoom, 0.45s crossfade transitions, film grain, loudnorm audio, safe SRT burn-in, then schedules real YouTube publishAt.", NeonMint),
        ),
    ),
    TutorialPageData(
        badge = "STEP 2 / 7  •  TERMUX-NATIVE MODELS",
        title = "Unified Model Downloads & RAM Safety",
        subtitle = "Start the Termux bridge first so models download straight into ~/mr_youtube_auto/models/ — avoiding duplicate copies and freeing 100% RAM after each stage.",
        icon = Icons.Rounded.Memory,
        accentA = NeonViolet,
        accentB = NeonCyan,
        bullets = listOf(
            TutorialBullet("Qwen 2.5 3B Instruct (Q4_K_M)", "~1.93 GB disk • ~2.35 GB peak RAM during scripting, then fully unloaded.", NeonCyan),
            TutorialBullet("Stable Diffusion 1.5 Quantized (Q4_0)", "~1.65 GB disk • ~2.60 GB peak RAM while generating 6–8 vertical scenes.", NeonCrimson),
            TutorialBullet("Piper EN / Optional Hindi + Whisper Tiny", "~138 MB combined (+ ~63 MB optional hi_IN-rohan-medium.onnx for Hindi/Bilingual voice).", NeonMint),
            TutorialBullet("Resume, Cancel & SHA-256 Check", "All downloads support HTTP Range resume, Cancel anytime, and VERIFYING integrity status. Keep 7–8 GB free.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 3 / 7  •  ONE-TIME SETUP",
        title = "Quick Checklist & Shortcuts",
        subtitle = "Finish these 5 one-time steps. Use Setup → Quick Device Shortcuts and tap any (i) icon for exact click-by-click guides:",
        icon = Icons.Rounded.CheckCircle,
        accentA = NeonMint,
        accentB = NeonCyan,
        bullets = listOf(
            TutorialBullet("Step 1: Choose Your Channel Niche", "Home → Configure Channel Niche. Sets prompts, visual style, language, research query & YouTube categoryId.", NeonCyan),
            TutorialBullet("Step 2: Unlock Termux Once (F-Droid)", "In Setup → Termux Auto-Setup, install Termux from F-Droid, tap 'Copy Unlock & Open Termux', paste once & press Enter.", NeonMint),
            TutorialBullet("Step 3: Tap 'Run Full Auto-Setup'", "Grant Termux permission and press ONE button — setup.sh & orchestrator.py deploy automatically, install AI tools/models, and start the bridge!", NeonViolet),
            TutorialBullet("Step 4: Import Free client_secret.json", "Enable YouTube Data API v3 → create Web app client with redirect URI http://localhost:8787/oauth2callback → Import JSON in Setup.", NeonAmber),
            TutorialBullet("Step 5: Unrestricted Battery & Notifications", "Tap 'Battery Settings' in Setup → set both apps to Unrestricted. Allow Notifications for live stage alerts.", NeonCrimson),
        ),
    ),
    TutorialPageData(
        badge = "STEP 4 / 7  •  CHECKPOINTS & CONTROL",
        title = "Resume, Cancel & Live Alerts",
        subtitle = "On-device AI runs take time — now every stage is fault-tolerant and controllable in real time:",
        icon = Icons.Rounded.RocketLaunch,
        accentA = NeonAmber,
        accentB = NeonCyan,
        bullets = listOf(
            TutorialBullet("Automatic Stage Checkpoints", "Every completed stage snapshots to local DataStore. If FFmpeg or upload fails later, tap 'Resume from Checkpoint' to skip finished work.", NeonAmber),
            TutorialBullet("Real Subprocess Cancel", "Tap 'Cancel Run' on Live or Flow to terminate active local Termux subprocesses immediately via /pipeline/cancel.", NeonCrimson),
            TutorialBullet("Real Android Notifications", "Live stage progress bar, completion alerts, and actionable error notifications appear in your Android shade.", NeonMint),
            TutorialBullet("Lifecycle-Aware Polling", "Telemetry polls every 2s while foregrounded and automatically pauses in background when idle to save battery.", NeonCyan),
        ),
    ),
    TutorialPageData(
        badge = "STEP 5 / 7  •  STUDIO & STATS",
        title = "Thumbnail Studio & Video Details",
        subtitle = "Every tab stays synced with real device state and SQLite records — zero mock data:",
        icon = Icons.Rounded.Explore,
        accentA = NeonCyan,
        accentB = NeonCrimson,
        bullets = listOf(
            TutorialBullet("Live Tab — Real-Time Diagnostics", "Readiness %, RAM sparkline, Termux-vs-app model check, filterable matrix (All/Issues/OK/Opt), Resume button & live subprocess progress.", NeonMint),
            TutorialBullet("Flow Tab — Photo Picker Thumbnail Studio", "Tap 'Pick Photo' (zero-permission Android Photo Picker) to composite custom 1280×720 thumbnails, plus non-destructive JSON validator.", NeonCrimson),
            TutorialBullet("Stats Tab — Detail, Retry Upload & Delete", "Tap any video card to inspect full script, tags, scene prompts & paths. Retry uploading RENDERED_LOCAL Shorts or delete records.", NeonViolet),
            TutorialBullet("Auto Token Refresh", "Refreshing YouTube stats or uploading Shorts automatically renews expired OAuth 2.0 tokens first.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 6 / 7  •  SECURITY & RULES",
        title = "Protect Credentials & Avoid Crashes",
        subtitle = "Built with strict on-device security and Play Policy compliance:",
        icon = Icons.Rounded.Block,
        accentA = NeonCrimson,
        accentB = NeonAmber,
        bullets = listOf(
            TutorialBullet("Persisted PKCE + CSRF State", "OAuth verifier & random state persist safely across process death and verify callbacks to prevent forged login redirects.", NeonMint),
            TutorialBullet("Excluded From Cloud Backups", "backup_rules.xml & data_extraction_rules.xml exclude OAuth DataStore tokens and SQLite history from cloud backups.", NeonCyan),
            TutorialBullet("Debug-Only HTTP Logging", "Network request/response logs are automatically disabled in release builds so tokens never leak to logcat.", NeonViolet),
            TutorialBullet("Zero Paid APIs & No Simultaneous Heavy Models", "Never enter paid keys, never run Qwen + SD 1.5 at once, and place only royalty-free music at ~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 7 / 7  •  OPEN-SOURCE STACK",
        title = "Powered By Open Source",
        subtitle = "Inspect every clickable repository link and deep feature explanation anytime inside Setup or the About screen:",
        icon = Icons.Rounded.Code,
        accentA = NeonCyan,
        accentB = NeonMint,
        bullets = listOf(
            TutorialBullet("ggerganov/llama.cpp", "ARM64-optimized Qwen 2.5 3B Instruct GGUF scriptwriting engine with chat template support.", NeonCyan),
            TutorialBullet("rhasspy/piper  •  ggerganov/whisper.cpp", "Offline neural English/Hindi TTS narration & fast SRT subtitle generation.", NeonMint),
            TutorialBullet("leejet/stable-diffusion.cpp", "Local quantized SD 1.5 vertical scene & thumbnail generator.", NeonCrimson),
            TutorialBullet("yt-dlp/yt-dlp  •  FFmpeg/FFmpeg  •  Termux", "Niche research, crossfade/loudnorm 9:16 video rendering & on-device Linux runtime.", NeonViolet),
        ),
    ),
)

@Composable
fun TutorialOverlay(
    visible: Boolean,
    onDismiss: (markCompleted: Boolean) -> Unit,
) {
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
                .background(VoidBlack.copy(alpha = 0.92f))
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
                            text = "INTERACTIVE GETTING STARTED GUIDE",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                        )
                        Text(
                            text = "Mr YouTube Auto",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                        )
                    }
                    IconButton(
                        onClick = { onDismiss(true) },
                        modifier = Modifier.testTag("tutorial_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_tutorial),
                            tint = TextSecondary,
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

                // Accessible jump step pills with >= 48.dp touch target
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
                                        if (active) Brush.horizontalGradient(listOf(NeonCyan, NeonCrimson))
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
                        fillAlpha = 0.68f,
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
                            Text(text = data.title, style = MaterialTheme.typography.displayMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(text = data.subtitle, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)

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
                                        .border(1.dp, NeonCyan.copy(alpha = 0.4f), RoundedCornerShape(18.dp)),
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
                                            color = TextPrimary.copy(alpha = 0.9f),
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
                            accentStart = TextMuted,
                            accentEnd = NeonViolet,
                            testTag = "tutorial_prev_button",
                            onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        LiquidNeonButton(
                            text = "Skip",
                            accentStart = TextMuted,
                            accentEnd = NeonViolet,
                            testTag = "tutorial_skip_button",
                            onClick = { onDismiss(true) },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    val isLast = pagerState.currentPage == tutorialPages.lastIndex
                    LiquidNeonButton(
                        text = if (isLast) "Get Started" else "Next Step",
                        icon = if (isLast) Icons.Rounded.RocketLaunch else Icons.AutoMirrored.Rounded.ArrowForward,
                        accentStart = NeonCyan,
                        accentEnd = if (isLast) NeonMint else NeonCrimson,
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
