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
        badge = "STEP 1 / 6  •  HOW IT WORKS",
        title = "Your Niche, Automated Daily",
        subtitle = "Zero paid AI APIs! Pick ANY YouTube Shorts niche — Science, Tech, Motivation, History, Finance, Gaming, Horror, or Custom — and the app orchestrates all 7 stages locally.",
        icon = Icons.Rounded.AutoAwesome,
        accentA = NeonCyan,
        accentB = NeonViolet,
        showHeroImage = true,
        bullets = listOf(
            TutorialBullet("1. Research (yt-dlp + Room SQLite)", "Searches trending Shorts for YOUR chosen niche and checks your previous video views. Hits your threshold? Writes Part 2 automatically.", NeonCyan),
            TutorialBullet("2. Script & SEO (Qwen 2.5 3B GGUF)", "Generates strict JSON: click-worthy title (<70 chars), SEO description, tags, narration script, 6–8 scene prompts & thumbnail text.", NeonViolet),
            TutorialBullet("3. Voice → Captions → Visuals", "Piper TTS (.wav) → whisper.cpp (.srt) → quantized SD 1.5 (vertical 9:16 images + thumbnail overlay).", NeonCrimson),
            TutorialBullet("4. FFmpeg Render → Auto-Upload", "Applies Ken Burns motion, optional royalty-free BGM & bold captions, then uploads & schedules via YouTube OAuth 2.0.", NeonMint),
        ),
    ),
    TutorialPageData(
        badge = "STEP 2 / 6  •  RAM SAFETY",
        title = "What Gets Installed",
        subtitle = "To keep your phone fast and crash-free, only ONE AI model loads into memory at a time — it unloads immediately after its task finishes.",
        icon = Icons.Rounded.Memory,
        accentA = NeonViolet,
        accentB = NeonCyan,
        bullets = listOf(
            TutorialBullet("Qwen 2.5 3B Instruct (Q4_K_M)", "~1.93 GB disk • ~2.35 GB peak RAM during scripting, then fully unloaded.", NeonCyan),
            TutorialBullet("Stable Diffusion 1.5 Quantized", "~1.65 GB disk • ~2.60 GB peak RAM while generating 6–8 vertical scenes.", NeonCrimson),
            TutorialBullet("Piper TTS + Whisper.cpp Tiny", "~138 MB combined • Offline narration WAV & word-level SRT captions.", NeonMint),
            TutorialBullet("Storage & Battery Recommendation", "Keep at least 7–8 GB free storage and set Battery Optimization to Unrestricted for Termux and this app.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 3 / 6  •  YOUR CHECKLIST",
        title = "What You Need To Do Once",
        subtitle = "Complete these 5 simple one-time steps. Tap any (i) info icon inside the app whenever you need detailed instructions:",
        icon = Icons.Rounded.CheckCircle,
        accentA = NeonMint,
        accentB = NeonCyan,
        bullets = listOf(
            TutorialBullet("Step 1: Choose Your Channel Niche", "Open Home → Configure Channel Niche. Select a preset or write your own custom topic, visual style, and tone.", NeonCyan),
            TutorialBullet("Step 2: Install Termux (F-Droid)", "Install Termux from F-Droid, export setup.sh & orchestrator.py from Setup, then run setup.sh.", NeonMint),
            TutorialBullet("Step 3: Start Local Bridge", "Inside Termux run: python ~/mr_youtube_auto/orchestrator.py (listens on 127.0.0.1:8787).", NeonViolet),
            TutorialBullet("Step 4: Import Free client_secret.json", "Create a free Google Cloud project → enable YouTube Data API v3 → download OAuth JSON → import in Setup. Tap the (i) icon there for every click!", NeonAmber),
            TutorialBullet("Step 5: Enable Daily Automation", "Pick your preferred upload time on Home and tap the glowing Liquid Orb to schedule daily runs.", NeonCrimson),
        ),
    ),
    TutorialPageData(
        badge = "STEP 4 / 6  •  IMPORTANT RULES",
        title = "What To Avoid",
        subtitle = "Follow these 5 guidelines to prevent crashes, blocked uploads, or unexpected costs:",
        icon = Icons.Rounded.Block,
        accentA = NeonCrimson,
        accentB = NeonAmber,
        bullets = listOf(
            TutorialBullet("Do Not Buy Paid AI Keys", "No OpenAI, ElevenLabs, or Gemini paid API keys are needed — everything runs on free open-source models.", NeonCrimson),
            TutorialBullet("Do Not Run Two Heavy Models Together", "Running Qwen 3B and SD 1.5 simultaneously will crash mobile RAM. Always use the sequential bridge.", NeonAmber),
            TutorialBullet("Do Not Share client_secret.json", "Keep your Google Cloud OAuth credentials private — never commit them to public repositories.", NeonCrimson),
            TutorialBullet("Do Not Use Copyrighted Music", "Place only royalty-free tracks at ~/mr_youtube_auto/assets/bgm/ambient_bgm.mp3.", NeonViolet),
            TutorialBullet("Do Not Leave Battery Saver Restricting Termux", "Set both Mr YouTube Auto and Termux to Unrestricted battery usage so daily schedules run on time.", NeonCyan),
        ),
    ),
    TutorialPageData(
        badge = "STEP 5 / 6  •  NAVIGATION MAP",
        title = "Where Everything Lives",
        subtitle = "Navigate using the 6-tab floating Liquid Dock at the bottom, plus Tutorial & About icons at the top:",
        icon = Icons.Rounded.Explore,
        accentA = NeonCyan,
        accentB = NeonCrimson,
        bullets = listOf(
            TutorialBullet("Home — Control Center", "Channel Niche blueprint, glowing Liquid Automation Orb, Upload Time picker, Script Language & live device status.", NeonCyan),
            TutorialBullet("Live — Real-Time Monitor", "Total % readiness gauge, RAM sparkline, bridge ping, 13-point health matrix with root-cause fixes, generated vs remaining checklist & error diagnostics.", NeonMint),
            TutorialBullet("Flow — Sequential Studio", "7-stage RAM-safe visualizer, On-Device Canvas Thumbnail Studio, strict JSON validator & live SQLite console logs.", NeonCrimson),
            TutorialBullet("Models — Auto-Installer", "StatFs storage meter, resumable model downloads, SHA-256 status & bundled installer script export.", NeonViolet),
            TutorialBullet("Stats & Setup — History + OAuth", "Real uploaded videos from Room SQLite, YouTube OAuth 2.0 (with (i) guides!), manual code paste & Termux settings.", NeonAmber),
        ),
    ),
    TutorialPageData(
        badge = "STEP 6 / 6  •  OPEN-SOURCE STACK",
        title = "Powered By Open Source",
        subtitle = "Built transparently on trusted open-source projects — inspect every source & resource anytime inside the About section:",
        icon = Icons.Rounded.Code,
        accentA = NeonCyan,
        accentB = NeonMint,
        bullets = listOf(
            TutorialBullet("ggerganov/llama.cpp", "ARM64-optimized Qwen 2.5 3B Instruct GGUF scriptwriting engine.", NeonCyan),
            TutorialBullet("rhasspy/piper  •  ggerganov/whisper.cpp", "Offline neural TTS narration & fast SRT subtitle generation.", NeonMint),
            TutorialBullet("leejet/stable-diffusion.cpp", "Local quantized SD 1.5 vertical scene & thumbnail generator.", NeonCrimson),
            TutorialBullet("yt-dlp/yt-dlp  •  FFmpeg/FFmpeg  •  Termux", "Niche research, 9:16 video rendering & on-device Linux environment.", NeonViolet),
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
