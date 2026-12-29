package com.example.data.docs

enum class EncyclopediaCategory(val label: String) {
    ALL("All"),
    LIFECYCLE("Lifecycle & Flow"),
    TABS_SCREENS("Tabs & Screens"),
    FEATURES_BUTTONS("Buttons & Features"),
    ANALYTICS("Analytics & Metrics"),
    AI_AND_TECH("AI, Code & Resources"),
    NOTE_CARDS("Note Cards & Tips"),
}

data class EncyclopediaEntry(
    val id: String,
    val title: String,
    val category: EncyclopediaCategory,
    val badge: String,
    val basicSummary: String,
    val deepDetails: String,
    val howToEnable: List<String>,
    val locationPath: String,
    val noteCardTip: String,
)

data class AppSelfAuditItem(
    val label: String,
    val passed: Boolean,
    val detail: String,
)

object AppEncyclopedia {

    val entries: List<EncyclopediaEntry> = listOf(
        // 1. LIFECYCLE
        EncyclopediaEntry(
            id = "lifecycle_open_to_upload",
            title = "App Lifecycle: Launch -> Studio -> Daily YouTube Productivity",
            category = EncyclopediaCategory.LIFECYCLE,
            badge = "END-TO-END FLOW",
            basicSummary = "App khulte hi aapko instant Frontline Studio milta hai (Copilot, Auto Clips, Queue, AI Agent, Settings). Bina kisi setup ke aap offline chat, photo edit, PDF create, ya viral <=60s clip bana sakte ho. Daily auto-upload ke liye Premium Vault me niche + OAuth connect karte hi WorkManager roz scheduled time par khud videos banakar upload karta hai.",
            deepDetails = "1) MainActivity.onCreate attaches FragmentActivity context & observes DataStore + Room v3 flows.\n2) MainViewModel runs a foreground-only 2-second telemetry coroutine (RAM, StatFs free GB, ConnectivityManager, HTTP /health latency).\n3) Frontline tabs call AiStudioCopilot & AutoClipsEngine (Room clip_queue + chat_messages).\n4) Premium Vault unlocks Home/Live/Flow/Models/Stats/Setup.\n5) DailyAutomationWorker wakes every 24h via WorkManager, checks YouTube OAuth freshness, executes SequentialPipelineOrchestrator + due scheduled clips, and records analytics in Room.",
            howToEnable = listOf(
                "Open app -> use Copilot, Clips, Queue, or Settings immediately (no login required).",
                "Tap AI Agent tab -> press 'One-Tap Install & Auto-Wire' to pull Qwen 2.5 3B + Whisper + Piper.",
                "Tap PREMIUM (top-right) -> unlock via fingerprint or Admin login -> configure Niche & YouTube OAuth.",
                "Switch ON Daily Automation or Random Viral Auto-Pilot for hands-free daily Shorts uploads.",
            ),
            locationPath = "MainActivity.kt • MainViewModel.kt • DailyAutomationWorker.kt",
            noteCardTip = "Hybrid Auto engine mode automatically keeps productivity running via Inbuilt Canvas/MediaCodec engine even if Termux bridge is offline.",
        ),

        // 2. FRONTLINE TABS
        EncyclopediaEntry(
            id = "tab_copilot_chat",
            title = "Tab 1: AI Copilot Chat & Prompt Self-Fixer",
            category = EncyclopediaCategory.TABS_SCREENS,
            badge = "FRONTLINE TAB 1",
            basicSummary = "Yaha aap offline AI se YouTube scripts, SEO tags/hashtags puch sakte ho, ya sirf prompt likhkar app ke bugs & errors (jaise bridge offline, checkpoint stuck, engine mode) seedha fix kar sakte ho.",
            deepDetails = "Uses AiStudioCopilot.chat(). Checks bridgeHealth.online && bridgeHealth.qwenReady: creative non-diagnostic prompts forward to local Termux Qwen 2.5 3B (/chat endpoint); diagnostic/Hindi-English troubleshooting prompts parse live PipelineLogs + TermuxConsoleState and emit structured CopilotFixAction buttons (SWITCH_HYBRID_AUTO, ENABLE_SELF_HEAL, CLEAR_CHECKPOINT, START_TERMUX_BRIDGE, DOWNLOAD_BEST_AGENT, OPEN_YOUTUBE_OAUTH). Messages persist in Room table 'chat_messages'. Every assistant card also offers 1-tap Copy Reply & Export Reply as PDF.",
            howToEnable = listOf(
                "Open Copilot tab -> keep 'AI Chat & Fix' chip active.",
                "Tap quick chips or type any error/script prompt -> Send.",
                "Tap the orange 'Apply: ...' action button to auto-apply repairs, or tap PDF icon to export the reply.",
            ),
            locationPath = "AiStudioCopilotScreen.kt • AiStudioCopilot.kt • Daos.kt (chat_messages)",
            noteCardTip = "Typing any message containing 'fix' plus a keyword automatically executes the safe diagnostic repair immediately!",
        ),
        EncyclopediaEntry(
            id = "feature_photo_editor",
            title = "Tool: Offline Prompt Photo Editor (Grades, Crop, Rotate, Text)",
            category = EncyclopediaCategory.FEATURES_BUTTONS,
            badge = "COPILOT PHOTO",
            basicSummary = "Gallery se photo chuno, aspect ratio (9:16 Shorts / 1:1 / 16:9 / Original) ya Rotate 90° chuno, filter prompt likho (neon glow, dark moody, vintage, B&W, contrast, text 'VIRAL') aur HD JPG device par save karo.",
            deepDetails = "Uses zero-permission ActivityResultContracts.PickVisualMedia (Play Policy compliant). Decodes safely with 2-pass BitmapFactory.Options (inJustDecodeBounds + power-of-two inSampleSize clamping longest side <= 1600px to prevent OOM crashes). Applies Matrix rotation (0°/90°/180°/270°), center-crop Rect math for target aspect ratios, ColorMatrix 5x4 transformations, RadialGradient vignette, neon border Stroke, and double-pass Shadow/Stroke Canvas text. Outputs 93% JPEG in cacheDir/edited_photos/ and recycles bitmaps in finally{}.",
            howToEnable = listOf(
                "Open Copilot tab -> tap 'Photo Editor' chip.",
                "Tap 'Pick Photo from Gallery' -> choose Crop Ratio / Rotate 90° if desired.",
                "Enter or tap a prompt preset -> tap 'Apply AI Prompt Edit' -> 'Save Edited JPG to Device'.",
            ),
            locationPath = "AiStudioCopilot.kt :: editPhotoWithPrompt() • AiStudioCopilotScreen.kt",
            noteCardTip = "Use quoted text inside your prompt (e.g. text 'DON\\'T BLINK') to stamp bold outlined YouTube clickbait text automatically.",
        ),
        EncyclopediaEntry(
            id = "feature_pdf_studio",
            title = "Tool: Offline PDF Create & Edit Studio",
            category = EncyclopediaCategory.FEATURES_BUTTONS,
            badge = "COPILOT PDF",
            basicSummary = "Prompt ya text se crisp multi-page A4 PDF banayo, ya kisi existing PDF ko pick karke us par custom Watermark stamp aur Naya Addendum page append karke export karo.",
            deepDetails = "Creation uses android.graphics.pdf.PdfDocument (595x842pt A4) with StaticLayout word wrapping, automatic page-break overflow, header accent bar, and timestamped footer pagination. Editing uses OpenDocument + PdfRenderer (up to 20 pages scaled cleanly <= 1600px to stay OOM-safe), stamps rotated diagonal watermarks, optionally appends a formatted notes page, generates a PNG Page-1 thumbnail via renderPdfFirstPagePreview(), and exports via SAF CreateDocument('application/pdf').",
            howToEnable = listOf(
                "Open Copilot tab -> tap 'PDF Studio' chip.",
                "Select 'Create New PDF' (enter Title + Body) OR 'Edit Existing PDF' (Pick PDF + Watermark + Notes).",
                "Tap 'Generate / Rebuild PDF' -> inspect Page 1 preview -> 'Save PDF to Device'.",
            ),
            locationPath = "AiStudioCopilot.kt :: createPdfFromPrompt() / editExistingPdfWithPrompt()",
            noteCardTip = "You can also convert any Copilot AI Chat reply directly into a formatted PDF with 1 tap using the PDF icon on the chat bubble!",
        ),
        EncyclopediaEntry(
            id = "tab_auto_clips",
            title = "Tab 2: Auto Clips Studio (Link / Channel / Local MP4 Clipper)",
            category = EncyclopediaCategory.TABS_SCREENS,
            badge = "FRONTLINE TAB 2",
            basicSummary = "Kisi bhi YouTube video link, Channel @handle, ya phone ki local video se <=60 second ka viral clip banao — Ratio (9:16, 1:1, 16:9, 4:5), Quality (720p/1080p/4K), Filter, Transition, Start Offset, Captions aur full SEO pack ke saath.",
            deepDetails = "3 execution engines in AutoClipsEngine:\n1) Channel Scanner: calls Termux /clips/scan (yt-dlp flat playlist sorted by views) or falls back to YouTube Data API v3 searchChannelVideos.\n2) URL Clipper: dispatches /clips/process to Termux (yt-dlp download + Whisper captions + FFmpeg aspect-ratio crop/scale + filter LUT + Qwen SEO), or falls back offline to NativeShortsEngine + YouTube video metadata.\n3) Local MP4 Trimmer: copies PickVisualMedia MP4 to private sandbox, runs MediaExtractor + MediaMuxer with SEEK_TO_PREVIOUS_SYNC from chosen Start Offset (0s/15s/30s/Auto), rebases timestamps cleanly to 0us, guards muxer.stop() with muxerStarted flag, extracts cover frame for Canvas thumbnail, and saves into Room 'clip_queue'. Includes 1-tap Copy SEO Pack & SAF MP4 Download.",
            howToEnable = listOf(
                "Open Clips tab -> paste YouTube Video URL or @ChannelHandle (or tap 'Local MP4').",
                "Choose Length (15–60s), Start Offset (Auto/0s/15s/30s), Ratio, Quality, Filter, Transition & Captions.",
                "Tap Primary Clip button -> preview looping VideoView + Thumbnail -> 'Approve & Upload' or 'Save / Schedule' or 'Save MP4'.",
            ),
            locationPath = "AutoClipsScreen.kt • AutoClipsEngine.kt :: trimLocalMp4()",
            noteCardTip = "Local MP4 clips preserve original codec quality instantly without re-encoding wait times and can be exported back to Gallery/Downloads anytime.",
        ),
        EncyclopediaEntry(
            id = "tab_queue_random",
            title = "Tab 3: Clip Queue & Random Niche Auto-Pilot",
            category = EncyclopediaCategory.TABS_SCREENS,
            badge = "FRONTLINE TAB 3",
            basicSummary = "Sare clipped videos, unka Title/Description/Tags/Hashtags, scheduled upload time aur inline VideoView player yaha milte hain. Random Auto-Pilot khud niche ke hisab se Channel Bio + Keywords setup karke daily viral clips create & upload karta hai.",
            deepDetails = "Observes Room Flow clip_queue ordered newest-first. Supports status pills (ALL/SAVED/SCHEDULED/UPLOADED/FAILED), instant keyword search across titles/tags/hashtags, live queue duration summary metrics, and full ClipInspectorDialog for playback, SEO edits, +1h/+3h/+12h/+24h scheduling, device MP4 export, delete, or immediate upload. Random Auto-Pilot generates ChannelSeoKit (Bio, Keywords, Tags, Hashtags) and arms WorkManager daily trigger alongside processDueScheduledClips().",
            howToEnable = listOf(
                "Open Queue tab -> optionally enter a Custom Niche focus or keep your active niche.",
                "Tap 'Setup Channel SEO Kit' to copy Bio + Keywords into your YouTube Studio.",
                "Switch ON 'Random Niche Auto-Pilot' or tap 'Run Random Cycle Now' for instant testing.",
            ),
            locationPath = "ClipQueueAndRandomScreen.kt • AutoClipsEngine.kt :: runRandomViralClipCycle()",
            noteCardTip = "Tap any clip card in the queue to watch its full video loop, edit its SEO title (<70 chars), or download a local MP4 copy.",
        ),
        EncyclopediaEntry(
            id = "tab_ai_agent",
            title = "Tab 4: Best Free AI Agent Hub (1-Tap Offline Stack)",
            category = EncyclopediaCategory.TABS_SCREENS,
            badge = "FRONTLINE TAB 4",
            basicSummary = "Ek hi tap me free open-source AI stack (Qwen 2.5 3B LLM + Whisper Tiny captions + Piper EN/HI neural voice + Hybrid Self-Heal) download aur wire karein.",
            deepDetails = "Calls MainViewModel.setupBestFreeAiAgent(): activates autoSelfHealEnabled = true, sets EngineMode.AUTO, invokes TermuxAutomationManager.runFullAutoSetup if Termux is permitted, and sequentially queues downloads for qwen_2_5_3b_q4 (~1.93 GB), whisper_tiny (~75 MB), piper_voice_onnx (~63 MB), and piper_voice_config via Range-resumable OkHttp or Termux /models/download endpoint.",
            howToEnable = listOf(
                "Open Agent tab -> ensure Wi-Fi & >= 7 GB free space if pulling full Qwen + SD 1.5.",
                "Tap 'One-Tap Install & Auto-Wire Free AI Agent' or download individual models below.",
            ),
            locationPath = "AiAgentHubScreen.kt • MainViewModel.kt :: setupBestFreeAiAgent()",
            noteCardTip = "You don't need the 1.9 GB Qwen download just to use Auto Clips, Photo Editor, PDF Studio, or Inbuilt Shorts — those work out of the box immediately!",
        ),
        EncyclopediaEntry(
            id = "tab_settings_hub",
            title = "Tab 5: Settings, Hacker Theme, Cache Cleaner & Encyclopedia",
            category = EncyclopediaCategory.TABS_SCREENS,
            badge = "FRONTLINE TAB 5",
            basicSummary = "Yaha se Hacker Matrix theme samet 4 themes switch kar sakte ho, Reduced Motion FPS mode on kar sakte ho, app cache size dekhkar clean kar sakte ho, self-audit chala sakte ho, aur app ki har ek feature/button ki deep details padh sakte ho.",
            deepDetails = "Persists AppThemeMode (HACKER_MATRIX, LIQUID_OBSIDIAN, CYBER_SYNTHWAVE, STEALTH_GOLD), reducedMotion, and hapticsEnabled in DataStore. Runs StorageFootprintInspector off the main thread on Dispatchers.IO across cacheDir/edited_photos, cacheDir/pdf_studio, filesDir/clips, and filesDir/models. Includes 12-point synchronous RunSelfAudit diagnostics and instant access to Developer About screen & Interactive Tutorial.",
            howToEnable = listOf(
                "Tap Settings in the bottom dock.",
                "Pick 'Hacker Terminal' theme to activate Matrix Green phosphor canvas & coordinate grid.",
                "Toggle 'Reduced Motion' if on a budget phone for extra smooth 60fps list scrolling.",
            ),
            locationPath = "SettingsScreen.kt • AppEncyclopedia.kt • Color.kt • Theme.kt",
            noteCardTip = "'Clean Temp Cache' deletes ONLY temporary edited photo previews & scratch PDFs — your Clip Queue MP4s and downloaded AI models are NEVER touched.",
        ),

        // 3. PREMIUM VAULT SCREENS & BUTTONS
        EncyclopediaEntry(
            id = "vault_gate",
            title = "Premium Admin Vault & Biometric Security Lock",
            category = EncyclopediaCategory.TABS_SCREENS,
            badge = "ADMIN PROTECTED",
            basicSummary = "Top-right 'PREMIUM' pill button app ke advanced 6 automation tabs (Home, Live, Flow, Models, Stats, Setup) ko lock rakhta hai. Fingerprint/Device Lock ya Admin Email/Password se unlock hota hai.",
            deepDetails = "AdminAuthManager normalizes email lowercase/trimmed and verifies salted/SHA-256 hex digest matches (zero plaintext password comparison in UI). FragmentActivity + AndroidX BiometricPrompt supports BIOMETRIC_STRONG | BIOMETRIC_WEAK | DEVICE_CREDENTIAL fallback. 'Lock' button in Vault header resets isPremiumUnlocked = false and exits to Frontline Studio.",
            howToEnable = listOf(
                "Tap golden 'PREMIUM' button at top-right of Studio header.",
                "Use Fingerprint/Face/PIN button OR enter Admin credentials to unlock all 6 Vault tabs.",
                "Tap 'Lock' at top-right inside Vault anytime to re-lock the session.",
            ),
            locationPath = "AdminAuthManager.kt • AdminAuthOverlay.kt • MainActivity.kt",
            noteCardTip = "Vault remains locked by default on every cold launch so casual users only see your clean Frontline Studio.",
        ),
        EncyclopediaEntry(
            id = "vault_home_prompt",
            title = "Vault -> Home: Master AI Prompt Agent & Campaign Scheduler",
            category = EncyclopediaCategory.FEATURES_BUTTONS,
            badge = "VAULT TAB 1",
            basicSummary = "Ek sentence likho (jaise '30 din roz raat 9 baje AI Facts Hindi shorts') — Prompt Agent khud niche, style, language, time aur 30-day campaign configure karke schedule kar deta hai.",
            deepDetails = "AutomationPromptAgent.parseCampaignPrompt() parses Hinglish & English NLP patterns for days ('30 din'/'unlimited'), exact clock or AM/PM ('raat 9 baje' -> 21:00), language hints ('Hindi'/'Hinglish'/'English'), visual style keywords ('cyberpunk', 'dark moody', 'anime'), and niche buckets, writing the whole plan atomically via AppPreferences.saveMasterPromptPlan() and arming DailyAutomationWorker.",
            howToEnable = listOf(
                "Unlock Premium Vault -> Home tab -> type your schedule prompt in 'Master AI Prompt Box'.",
                "Tap 'Configure & Schedule' (or 'Configure & Run 1 Video Now').",
            ),
            locationPath = "HomeScreen.kt • AutomationPromptAgent.kt",
            noteCardTip = "Set campaignDays = 0 ('unlimited') for non-stop daily automation without a fixed end count.",
        ),
        EncyclopediaEntry(
            id = "vault_setup_termux",
            title = "Vault -> Setup: Termux Runner, Live Console & YouTube OAuth",
            category = EncyclopediaCategory.FEATURES_BUTTONS,
            badge = "VAULT TAB 6",
            basicSummary = "Termux installation, 1-tap Base64 script deployment (setup.sh + orchestrator.py), live stdout/stderr console, Bug Report export, Google OAuth 2.0 PKCE login, aur Engine Mode switcher sab yahi milta hai.",
            deepDetails = "TermuxAutomationManager passes bundled assets/setup.sh and assets/orchestrator.py as Base64 args to com.termux.RUN_COMMAND with PendingIntent PendingBroadcast -> TermuxResultReceiver. Tracks process safely via ~/mr_youtube_auto/bridge.pid (never using self-killing pkill -f). Live output feeds TermuxConsoleBus and classifies failures (EXIT 100 apt lock/espeak, libwebp, OOM 137, allow-external-apps). YouTubeOAuthManager persists PKCE verifier + random CSRF state in DataStore and supports manual redirect paste if browser callback fails.",
            howToEnable = listOf(
                "Engine Mode: choose 'Hybrid Auto' (recommended) so runs succeed with OR without Termux.",
                "For full Termux AI: install Termux from F-Droid -> paste Unlock command once -> tap 'RUN Auto-Setup'.",
                "For YouTube Auto-Upload: import client_secret.json (Web/Installed client) -> tap 'Connect YouTube'.",
            ),
            locationPath = "SetupGuideScreen.kt • TermuxAutomationManager.kt • YouTubeOAuthManager.kt",
            noteCardTip = "On Android 13+, set Battery Optimization for BOTH Mr YouTube Auto and Termux to 'Unrestricted' so background renders aren't paused.",
        ),

        // 4. ANALYTICS & METRICS DEEP BREAKDOWN
        EncyclopediaEntry(
            id = "analytics_readiness_ram",
            title = "Analytics Deep Guide: Readiness %, RAM Sparkline & Bridge Ping",
            category = EncyclopediaCategory.ANALYTICS,
            badge = "TELEMETRY MATH",
            basicSummary = "Live tab aur Home me dikhne wale numbers fake nahi hain — har percentage, RAM bar, aur millisecond ping real Android system APIs se har 2 second me calculate hota hai.",
            deepDetails = "• Device RAM % & Free MB: LiveDiagnosticsEngine.sampleDeviceTelemetry() calls ActivityManager.getMemoryInfo() -> usedMb = totalMem - availMem, percent = used / total. Last 24 samples form the scrolling Canvas sparkline.\n" +
                "• Free Storage GB: StatFs(filesDir.absolutePath).availableBytes.\n" +
                "• Bridge Ping ms: System.nanoTime() elapsed around HTTP GET /health (returns -1ms when offline).\n" +
                "• Readiness %: Count of required HealthChecks in HealthState.OK divided by total required checks (checks EngineMode, Niche, Storage >= 5GB, RAM, Bridge, Required Models, YouTube OAuth).",
            howToEnable = listOf(
                "Open Premium Vault -> tap 'Live' tab to inspect real-time hardware graph & diagnostic matrix.",
                "Filter matrix via chips: All / Issues / OK / Optional.",
            ),
            locationPath = "LiveDiagnosticsEngine.kt • LiveMonitorScreen.kt • MainViewModel.kt",
            noteCardTip = "When app goes into the background and no pipeline is active, telemetry polling pauses automatically to eliminate standby battery drain.",
        ),
        EncyclopediaEntry(
            id = "analytics_youtube_part2",
            title = "Analytics Deep Guide: YouTube Views/Likes Sync & Part 2 Viral Trigger",
            category = EncyclopediaCategory.ANALYTICS,
            badge = "VIRAL GROWTH LOOP",
            basicSummary = "Stats tab aapke uploaded Shorts ke live Views, Likes aur Comments YouTube API se fetch karta hai. Agar kisi video par views aapke threshold (e.g. 5,000) cross karte hain, toh next daily script khud uska 'Part 2' sequel banati hai!",
            deepDetails = "AutomationRepository.refreshUploadedVideoStats() calls orchestrator.ensureFreshToken() (auto-refreshing expired OAuth access tokens via refresh_token), batches up to 40 real uploaded videoIds to YouTubeDataApi.getVideoStatistics(part='statistics,snippet'), and updates Room VideoDao metrics. During Stage 1 Research, SequentialPipelineOrchestrator checks the top recent uploaded video's viewCount against settings.partTwoViewThreshold — if viewCount >= threshold, isPartTwo = true feeds Qwen & NativeScriptAndCaptions to craft a direct sequel.",
            howToEnable = listOf(
                "Connect YouTube OAuth in Setup tab and publish/upload at least 1 Short.",
                "Open Stats tab -> tap 'Sync Stats' to pull live YouTube numbers.",
                "Adjust 'Part 2 View Threshold' slider/field in Setup (default 5,000 views).",
            ),
            locationPath = "HistoryScreen.kt • AutomationRepository.kt :: refreshUploadedVideoStats()",
            noteCardTip = "Videos created offline have IDs starting with 'local_' (status RENDERED_LOCAL) and show an inline 'Upload to YouTube' retry button.",
        ),
        EncyclopediaEntry(
            id = "analytics_queue_campaign",
            title = "Analytics Deep Guide: Queue Counters, Campaign Progress & Footprints",
            category = EncyclopediaCategory.ANALYTICS,
            badge = "QUEUE & STORAGE",
            basicSummary = "Clip Queue screen par aap Saved, Scheduled, Uploaded, Failed counts aur total ready seconds dekh sakte ho. Settings card aapke phone par edited photos, PDFs, clips aur AI models ka exact MB footprint calculate karta hai.",
            deepDetails = "• Queue Summary Strip computes status breakdowns directly via derived/remembered counts on StateFlow<List<ClipQueueEntity>>.\n" +
                "• Campaign Progress tracks settings.campaignRunsCompleted / settings.campaignDays; automatically pauses automation when completed unless campaignDays == 0 (Continuous).\n" +
                "• StorageFootprintInspector walks files recursively in cacheDir/edited_photos, cacheDir/pdf_studio, filesDir/clips, and filesDir/models on Dispatchers.IO so UI stays 60fps.",
            howToEnable = listOf(
                "Open Queue tab -> view top analytics strip & search bar.",
                "Open Settings tab -> inspect Storage & App Footprint card anytime.",
            ),
            locationPath = "ClipQueueAndRandomScreen.kt • SettingsScreen.kt",
            noteCardTip = "All counters reflect real Room SQLite rows updated reactively via Flow — zero hardcoded counts.",
        ),

        // 5. AI, CODE LANGUAGES & RESOURCES
        EncyclopediaEntry(
            id = "tech_ai_models",
            title = "AI Models & Exact Spec (Qwen, SD 1.5, Whisper, Piper, Inbuilt)",
            category = EncyclopediaCategory.AI_AND_TECH,
            badge = "MODELS & RAM",
            basicSummary = "App sequential model loading use karta hai — kabhi 2 heavy AI models ek saath RAM me nahi aate. Plus Inbuilt Canvas + MediaCodec engine har waqt 0 MB model download ke bina bhi kaam karta hai.",
            deepDetails = "1) Qwen 2.5 3B Instruct Q4_K_M (~1.93 GB disk, ~2.35 GB peak RAM) via llama.cpp.\n" +
                "2) Stable Diffusion 1.5 Q4_0 (~1.65 GB disk, ~2.60 GB peak RAM) via stable-diffusion.cpp.\n" +
                "3) Whisper.cpp Tiny ggml-tiny.bin (~75 MB disk, ~390 MB peak RAM) for accurate SRT subtitles.\n" +
                "4) Piper TTS English Lessac Medium + optional Hindi Rohan Medium (~63 MB each, ~320 MB RAM) via ONNX Runtime.\n" +
                "5) Inbuilt Native Engine: Zero-download Kotlin Canvas frame synthesizer + AudioTrack/PCM narrator + MediaCodec/MediaMuxer MP4 encoder.",
            howToEnable = listOf(
                "Open Agent tab (Frontline) or Models tab (Vault) to download models.",
                "Keep Engine Mode on 'Hybrid Auto' so Inbuilt Engine steps in cleanly whenever Termux is offline.",
            ),
            locationPath = "MrYouTubeDatabase.kt :: defaultModelRegistry • orchestrator.py",
            noteCardTip = "On 4 GB RAM devices, stick to Inbuilt mode or Qwen+Piper+Whisper only, as SD 1.5 Q4_0 peaks near ~2.6 GB RAM.",
        ),
        EncyclopediaEntry(
            id = "tech_code_languages_resources",
            title = "Code Languages, Folder Map, Bundled Fonts & Resources Used",
            category = EncyclopediaCategory.AI_AND_TECH,
            badge = "SOURCE ARCHITECTURE",
            basicSummary = "Poora Android app modern Kotlin + Jetpack Compose M3 me bana hai, Termux bridge Python 3 me, aur auto-installer Bash script me. Sare fonts & vector assets offline app APK ke andar bundled hain.",
            deepDetails = "• Android Code (app/src/main/java/com/example/):\n" +
                "  - ui/screens/: 13 Jetpack Compose screens\n" +
                "  - ui/components/: LiquidGlass, AdminAuthOverlay, InfoGuides, NicheConfigDialog\n" +
                "  - ui/theme/: Color.kt (4 palettes), Theme.kt (LocalAppPalette), Type.kt\n" +
                "  - data/engine/: AutoClipsEngine, AiStudioCopilot, SequentialPipelineOrchestrator, NativeShortsEngine, LiveDiagnosticsEngine, TermuxAutomationManager, DailyAutomationWorker, PipelineNotifier\n" +
                "  - data/local/: Room v3 DB (6 entities + 6 DAOs + migrations 1->2 & 2->3)\n" +
                "  - data/network/: YouTubeDataApi, YouTubeOAuthManager, LocalAiBridgeClient, ModelDownloader\n" +
                "  - data/security/: AdminAuthManager (SHA-256 + BiometricPrompt)\n" +
                "• Termux Scripts (app/src/main/assets/): setup.sh (Bash), orchestrator.py (Python 3 ThreadingHTTPServer)\n" +
                "• Bundled Fonts (res/font/): Space Grotesk, Plus Jakarta Sans, JetBrains Mono.",
            howToEnable = listOf(
                "View or export setup.sh and orchestrator.py directly from Vault -> Models or Vault -> Setup.",
            ),
            locationPath = "app/src/main/ • assets/setup.sh • assets/orchestrator.py • res/font/",
            noteCardTip = "Everything including Google Fonts is compiled inside the APK — the UI never waits on external font servers.",
        ),

        // 6. NOTE CARDS
        EncyclopediaEntry(
            id = "note_perf_hacker_theme",
            title = "Note Card: Speed Boost, Hacker Matrix Theme & Battery Tips",
            category = EncyclopediaCategory.NOTE_CARDS,
            badge = "PRO TIP",
            basicSummary = "Hacker Terminal theme real phosphor green terminal grid + scan wave deta hai. Agar phone thoda slow ya purana hai, to Settings me 'Reduced Motion' ON karke instant ultra-smooth scrolling paao.",
            deepDetails = "Reduced Motion halts the 60fps withFrameNanos loop in LiquidPlasmaBackground while preserving crisp glass card gradients, hacker grid lines, and spring button feedback. Combined with lazy-column item keys and off-main-thread Dispatchers.IO storage scans, UI thread stays light even while rendering MP4 clips or large PDFs.",
            howToEnable = listOf(
                "Go to Settings tab -> select 'Hacker Terminal' card.",
                "Toggle 'Reduced Motion (Ultra-Smooth Mode)' ON whenever needed.",
            ),
            locationPath = "SettingsScreen.kt • LiquidGlass.kt • Theme.kt",
            noteCardTip = "Developer Contact (Sajan Rana): +91 7449689173 | sajanrana602@gmail.com — visible at the top of About screen.",
        ),
        EncyclopediaEntry(
            id = "note_common_errors",
            title = "Note Card: Quick Troubleshooting & Self-Fix Commands",
            category = EncyclopediaCategory.NOTE_CARDS,
            badge = "ERROR GUIDE",
            basicSummary = "Koi bhi problem aaye to Copilot Chat me likho ('bridge offline', 'muxer error', 'stuck checkpoint', 'youtube login fail') ya Settings me 'Run Full Self-Audit' tap karo.",
            deepDetails = "• 'MPEG4Writer Stop() error' -> Fixed via muxerStarted guard + sync-frame seeking in AutoClipsEngine.trimLocalMp4().\n" +
                "• 'EXIT 100 / allow-external-apps' -> Paste ONE_TIME_UNLOCK_COMMAND once in Termux or keep Engine Mode on Hybrid Auto.\n" +
                "• 'OAuth HTTP 401' -> Ensure client_secret.json redirect URI matches http://localhost:8787/oauth2callback and tap Connect YouTube.\n" +
                "• 'Out Of Memory on large photo/PDF' -> Handled via 2-pass BitmapFactory inSampleSize + 1600px clamping + try/finally recycle.",
            howToEnable = listOf(
                "Open Copilot -> tap 'Check errors & fix app' quick chip.",
                "Or Settings -> tap 'Run Full App Self-Audit'.",
            ),
            locationPath = "TermuxConsoleBus.kt • AiStudioCopilot.kt • LiveDiagnosticsEngine.kt",
            noteCardTip = "Always use Settings -> Clean Temp Cache first if preview storage fills up; it never removes saved clips or AI models.",
        ),
    )

    fun filterEntries(
        category: EncyclopediaCategory,
        query: String,
    ): List<EncyclopediaEntry> {
        val cleanQuery = query.trim().lowercase()
        return entries.filter { entry ->
            val catMatch = category == EncyclopediaCategory.ALL || entry.category == category
            val queryMatch = cleanQuery.isBlank() ||
                entry.title.lowercase().contains(cleanQuery) ||
                entry.badge.lowercase().contains(cleanQuery) ||
                entry.basicSummary.lowercase().contains(cleanQuery) ||
                entry.deepDetails.lowercase().contains(cleanQuery) ||
                entry.locationPath.lowercase().contains(cleanQuery) ||
                entry.noteCardTip.lowercase().contains(cleanQuery)
            catMatch && queryMatch
        }
    }
}
