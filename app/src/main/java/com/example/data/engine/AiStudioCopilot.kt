package com.example.data.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.local.PipelineLogEntity
import com.example.data.network.BridgeHealthStatus
import com.example.data.network.LocalAiBridgeClient
import com.example.data.preferences.AutomationSettings
import com.example.data.preferences.EngineMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CopilotFixAction(val label: String) {
    NONE("No action needed"),
    SWITCH_HYBRID_AUTO("Switch Engine -> Hybrid Auto"),
    ENABLE_SELF_HEAL("Enable Auto-Self-Heal"),
    CLEAR_CHECKPOINT("Clear Stuck Checkpoint"),
    START_TERMUX_BRIDGE("Start Termux Bridge"),
    RUN_FULL_TERMUX_SETUP("Run Full Termux Setup"),
    DOWNLOAD_BEST_AGENT("Download Free AI Models"),
    OPEN_YOUTUBE_OAUTH("Connect YouTube OAuth"),
    OPEN_PREMIUM_VAULT("Open Premium Admin Vault"),
}

data class CopilotChatReply(
    val text: String,
    val suggestedAction: CopilotFixAction = CopilotFixAction.NONE,
    val usedQwenLocal: Boolean = false,
)

enum class PhotoCropAspect(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    PORTRAIT_9_16("9:16", 9f / 16f),
    SQUARE_1_1("1:1", 1f),
    WIDE_16_9("16:9", 16f / 9f),
}

data class PhotoEditResult(
    val outputFile: File,
    val appliedSummary: String,
)

data class PdfStudioResult(
    val outputFile: File,
    val previewBitmapFile: File,
    val pageCount: Int,
    val summary: String,
)

class AiStudioCopilot(
    private val context: Context,
    private val bridgeClient: LocalAiBridgeClient,
) {

    fun detectRequestedFix(prompt: String): CopilotFixAction {
        val lower = prompt.lowercase(Locale.US)
        return when {
            "clear" in lower && "checkpoint" in lower -> CopilotFixAction.CLEAR_CHECKPOINT
            "hybrid" in lower || "without termux" in lower || "no termux" in lower || "inbuilt" in lower ->
                CopilotFixAction.SWITCH_HYBRID_AUTO
            "self heal" in lower || "auto fix" in lower || "self-heal" in lower ->
                CopilotFixAction.ENABLE_SELF_HEAL
            ("start" in lower || "restart" in lower || "offline" in lower) && "bridge" in lower ->
                CopilotFixAction.START_TERMUX_BRIDGE
            ("setup" in lower || "install" in lower || "wire" in lower) && "termux" in lower ->
                CopilotFixAction.RUN_FULL_TERMUX_SETUP
            "download" in lower && ("model" in lower || "qwen" in lower || "agent" in lower) ->
                CopilotFixAction.DOWNLOAD_BEST_AGENT
            "youtube" in lower && ("connect" in lower || "oauth" in lower || "login" in lower || "upload fail" in lower) ->
                CopilotFixAction.OPEN_YOUTUBE_OAUTH
            "premium" in lower || "vault" in lower || "admin" in lower ->
                CopilotFixAction.OPEN_PREMIUM_VAULT
            "fix" in lower || "error" in lower || "dikkat" in lower || "atak" in lower || "issue" in lower ->
                CopilotFixAction.ENABLE_SELF_HEAL
            else -> CopilotFixAction.NONE
        }
    }

    suspend fun chat(
        prompt: String,
        settings: AutomationSettings,
        bridgeHealth: BridgeHealthStatus,
        logs: List<PipelineLogEntity>,
        termuxConsole: TermuxConsoleState,
    ): CopilotChatReply {
        val clean = prompt.trim()
        val lower = clean.lowercase(Locale.US)
        val diagContext = buildDiagnosticsSummary(settings, bridgeHealth, logs, termuxConsole)
        val detectedFix = detectRequestedFix(clean)

        val isAppTroubleshoot = listOf(
            "fix", "error", "bug", "dikkat", "atak", "issue", "why", "kaise", "work", "termux",
            "bridge", "checkpoint", "oauth", "upload", "feature", "status", "health", "audit",
        ).any { it in lower }

        // Try live Termux Qwen 2.5 3B first when bridge + Qwen are online
        if (bridgeHealth.online && bridgeHealth.qwenReady && !isAppTroubleshoot) {
            val res = bridgeClient.sendChat(
                baseUrl = settings.termuxBridgeUrl,
                prompt = clean,
                diagnosticsContext = diagContext,
            )
            if (res.isSuccess) {
                val reply = res.getOrNull().orEmpty().trim()
                if (reply.isNotBlank()) {
                    return CopilotChatReply(
                        text = reply,
                        suggestedAction = detectedFix,
                        usedQwenLocal = true,
                    )
                }
            }
        }

        // Fast, deterministic offline AI Studio + Diagnostics responder (zero cloud dependency)
        val replyText = if (isAppTroubleshoot) {
            buildDiagnosticAdvice(clean, settings, bridgeHealth, logs, termuxConsole, detectedFix)
        } else {
            buildOfflineCreativeReply(clean, settings, bridgeHealth)
        }

        return CopilotChatReply(
            text = replyText,
            suggestedAction = detectedFix,
            usedQwenLocal = false,
        )
    }

    private fun buildDiagnosticsSummary(
        settings: AutomationSettings,
        bridge: BridgeHealthStatus,
        logs: List<PipelineLogEntity>,
        console: TermuxConsoleState,
    ): String {
        val latestErrors = logs.filter { it.level == "ERROR" }.take(3).joinToString(" | ") { "${it.stage}: ${it.message}" }
        return buildString {
            appendLine("EngineMode=${settings.engineMode}, AutoSelfHeal=${settings.autoSelfHealEnabled}")
            appendLine("YouTubeConnected=${settings.youtubeConnected}, Niche=${settings.contentNiche.ifBlank { "None" }}")
            appendLine("TermuxBridgeOnline=${bridge.online}, Qwen=${bridge.qwenReady}, Whisper=${bridge.whisperReady}, FFmpeg=${bridge.ffmpegReady}, yt-dlp=${bridge.ytdlpReady}")
            appendLine("TermuxRun=${console.runStatus}, RootCause=${console.detectedIssueTitle ?: "None"}")
            if (latestErrors.isNotBlank()) appendLine("RecentErrors=$latestErrors")
        }
    }

    private fun buildDiagnosticAdvice(
        prompt: String,
        settings: AutomationSettings,
        bridge: BridgeHealthStatus,
        logs: List<PipelineLogEntity>,
        console: TermuxConsoleState,
        fixAction: CopilotFixAction,
    ): String {
        val lower = prompt.lowercase(Locale.US)
        val recentError = logs.firstOrNull { it.level == "ERROR" }
        val consoleIssue = console.detectedIssueTitle
        val rootCause = when {
            !consoleIssue.isNullOrBlank() -> "Termux issue detected: $consoleIssue\nSuggested fix: ${console.detectedIssueFix.orEmpty()}"
            !bridge.online && settings.resolvedEngineMode() == EngineMode.TERMUX ->
                "Termux bridge (${settings.termuxBridgeUrl}) abhi offline hai aur Engine Mode 'TERMUX Only' pe set hai, isliye runs ruk rahe hain."
            recentError != null ->
                "Latest error in ${recentError.stage}: ${recentError.message}"
            !settings.youtubeConnected ->
                "YouTube OAuth 2.0 abhi connected nahi hai. Video render/clip local save hoga, upload tabhi hoga jab Premium -> Setup me OAuth connect hoga."
            else ->
                "Sab core systems healthy hain! Hybrid Auto=${settings.resolvedEngineMode() == EngineMode.AUTO}, Auto-Heal=${settings.autoSelfHealEnabled}, Bridge=${if (bridge.online) "ONLINE" else "Offline (Inbuilt ready)"}."
        }

        val howItWorksNote = if ("kaise" in lower || "feature" in lower || "work" in lower) {
            "\n\nApp Feature Map:\n• Copilot: Offline Qwen chat + Prompt Photo Editor + Offline PDF Studio + Prompt Error Fix.\n• Auto Clips: Video/Channel link ya local MP4 se <=60s viral clip + ratio/filter/captions + SEO + approval upload.\n• Queue & Auto: Saved/Scheduled clip queue + Random Viral Niche daily auto-pilot.\n• AI Agent: 1-tap Qwen/Whisper/Piper/SD installer + wiring.\n• Premium Vault: Admin/Biometric login ke baad aapka pura 6-tab setup/home/live/stats suite."
        } else ""

        val actionHint = if (fixAction != CopilotFixAction.NONE) {
            "\n\nAuto-Fix Ready: Neeche '${fixAction.label}' button par tap karke abhi apply karo!"
        } else ""

        return "$rootCause$howItWorksNote$actionHint"
    }

    private fun buildOfflineCreativeReply(
        prompt: String,
        settings: AutomationSettings,
        bridge: BridgeHealthStatus,
    ): String {
        val lower = prompt.lowercase(Locale.US)
        val niche = settings.contentNiche.ifBlank { "Viral Shorts" }
        return when {
            "title" in lower || "seo" in lower || "tag" in lower || "hashtag" in lower -> {
                val topic = prompt.take(42).replace("\n", " ")
                """
                SEO Pack (Offline Qwen Copilot • $niche):
                • Hook Title: The Untold Truth About $topic 😱
                • Alt Title: Why Everyone Missed This $niche Secret (#Shorts)
                • Tags: $niche,viral shorts,facts,explained,trending,youtube shorts
                • Hashtags: #Shorts #Viral #${niche.replace(Regex("[^A-Za-z0-9]"), "")} #MustWatch
                Tip: Auto Clips tab me URL paste karke seedha thumbnail + MP4 render kar sakte ho!
                """.trimIndent()
            }
            "script" in lower || "story" in lower -> {
                val script = NativeScriptAndCaptions.buildNativeScript(
                    niche = niche,
                    visualStyle = settings.visualStyle,
                    customInstructions = prompt,
                    languageMode = if ("hindi" in lower) "HINDI" else settings.languageMode,
                    trendingTitles = listOf(prompt),
                    lastVideoTitle = "",
                    lastVideoViews = 0L,
                    partTwoThreshold = settings.partTwoViewThreshold,
                )
                "Generated Short Script:\nTitle: ${script.title}\n\n${script.narrationScript}\n\nTags: ${script.tags}"
            }
            "pdf" in lower -> {
                "Offline PDF Studio Ready! Neeche 'PDF Studio' card me topic ya text likho — mai turant styled PDF generate ya existing PDF edit karke Save kar dunga."
            }
            "photo" in lower || "image" in lower || "edit" in lower -> {
                "Offline Photo Editor Ready! Neeche 'Photo Editor' card me koi photo pick karo aur prompt do (jaise 'cyberpunk neon high contrast text VIRAL') — instant edited JPG save ho jayega."
            }
            else -> {
                val modelStatus = if (bridge.online && bridge.qwenReady) "Termux Qwen 2.5 3B Online" else "Inbuilt Offline Copilot (download Qwen in AI Agent tab for full 3B LLM)"
                "[$modelStatus]\n\nAapne pucha: \"$prompt\"\n\n• Mai offline aapke liye viral scripts, SEO titles/tags/hashtags, Photo prompt edits, aur PDF creation/editing kar sakta hu.\n• Agar app me koi error aaye to bas likho 'fix termux' ya 'error check karo' — mai turant diagnose karke fix apply kar dunga."
            }
        }
    }

    suspend fun editPhotoWithPrompt(
        sourceUri: Uri,
        editPrompt: String,
        cropAspect: PhotoCropAspect = PhotoCropAspect.ORIGINAL,
        rotateDegrees: Int = 0,
    ): Result<PhotoEditResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: error("Selected image could not be opened.")

            var sampleSize = 1
            val rawMax = maxOf(bounds.outWidth, bounds.outHeight)
            while (rawMax / sampleSize > 2400) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: error("Selected image could not be decoded.")

            val maxSide = maxOf(rawBitmap.width, rawBitmap.height)
            val scale = if (maxSide > 1600) 1600f / maxSide.toFloat() else 1f
            val baseW = (rawBitmap.width * scale).toInt().coerceAtLeast(64)
            val baseH = (rawBitmap.height * scale).toInt().coerceAtLeast(64)
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(rawBitmap, baseW, baseH, true) else rawBitmap

            val normalizedRot = ((rotateDegrees % 360) + 360) % 360
            val rotated = if (normalizedRot != 0) {
                val m = Matrix().apply { postRotate(normalizedRot.toFloat()) }
                Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, m, true)
            } else {
                scaled
            }

            val cropRect = computeCenterCropRect(rotated.width, rotated.height, cropAspect.ratio)
            val targetW = cropRect.width().coerceAtLeast(64)
            val targetH = cropRect.height().coerceAtLeast(64)
            val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            try {
            val canvas = Canvas(out)
            val lower = editPrompt.lowercase(Locale.US)
            val appliedEffects = mutableListOf<String>()
            if (normalizedRot != 0) appliedEffects += "Rotated ${normalizedRot}°"
            if (cropAspect != PhotoCropAspect.ORIGINAL) appliedEffects += "Crop ${cropAspect.label}"

            val cm = ColorMatrix()
            when {
                "b&w" in lower || "black and white" in lower || "mono" in lower -> {
                    cm.setSaturation(0f)
                    appliedEffects += "B&W Monochrome"
                }
                "vintage" in lower || "retro" in lower || "warm" in lower -> {
                    val sepia = ColorMatrix(
                        floatArrayOf(
                            0.393f, 0.769f, 0.189f, 0f, 12f,
                            0.349f, 0.686f, 0.168f, 0f, 6f,
                            0.272f, 0.534f, 0.131f, 0f, -8f,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    )
                    cm.postConcat(sepia)
                    appliedEffects += "Vintage Warm Grade"
                }
                "neon" in lower || "cyber" in lower || "vibrant" in lower -> {
                    cm.setSaturation(1.48f)
                    appliedEffects += "Neon Vibrance +48%"
                }
                "dark" in lower || "moody" in lower || "horror" in lower -> {
                    cm.setSaturation(0.78f)
                    val dark = ColorMatrix(
                        floatArrayOf(
                            1.18f, 0f, 0f, 0f, -24f,
                            0f, 1.12f, 0f, 0f, -22f,
                            0f, 0f, 1.24f, 0f, -12f,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    )
                    cm.postConcat(dark)
                    appliedEffects += "Dark Moody Contrast"
                }
                else -> {
                    cm.setSaturation(1.16f)
                    appliedEffects += "HD Color Pop"
                }
            }

            if ("contrast" in lower || "hd" in lower || "sharp" in lower || "pop" in lower) {
                val c = 1.22f
                val t = 128f * (1f - c)
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            c, 0f, 0f, 0f, t,
                            0f, c, 0f, 0f, t,
                            0f, 0f, c, 0f, t,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
                appliedEffects += "Crisp Contrast"
            }
            if ("bright" in lower || "light" in lower) {
                cm.postConcat(
                    ColorMatrix(
                        floatArrayOf(
                            1.08f, 0f, 0f, 0f, 18f,
                            0f, 1.08f, 0f, 0f, 18f,
                            0f, 0f, 1.08f, 0f, 18f,
                            0f, 0f, 0f, 1f, 0f,
                        ),
                    ),
                )
                appliedEffects += "Brightness Boost"
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(cm)
            }
            canvas.drawBitmap(rotated, cropRect, Rect(0, 0, targetW, targetH), paint)

            if ("neon" in lower || "cyber" in lower || "vignette" in lower || "dark" in lower || "glow" in lower) {
                val glowColor = if ("pink" in lower || "cyber" in lower) Color.parseColor("#FF2E93")
                else Color.parseColor("#00F5FF")
                val vig = Paint().apply {
                    shader = RadialGradient(
                        targetW / 2f,
                        targetH / 2f,
                        maxOf(targetW, targetH) * 0.65f,
                        intArrayOf(Color.TRANSPARENT, Color.argb(175, 4, 6, 16)),
                        floatArrayOf(0.45f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                canvas.drawRect(0f, 0f, targetW.toFloat(), targetH.toFloat(), vig)
                if ("neon" in lower || "glow" in lower || "border" in lower) {
                    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = (minOf(targetW, targetH) * 0.015f).coerceAtLeast(8f)
                        shader = LinearGradient(
                            0f, 0f, targetW.toFloat(), targetH.toFloat(),
                            glowColor, Color.parseColor("#9B5CFF"), Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawRect(10f, 10f, targetW - 10f, targetH - 10f, stroke)
                    appliedEffects += "Neon Glow Frame"
                }
            }

            val overlayText = extractQuotedOrKeywordText(editPrompt)
            if (!overlayText.isNullOrBlank()) {
                val textSize = (targetW * 0.082f).coerceIn(36f, 110f)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    this.textSize = textSize
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    setShadowLayer(18f, 0f, 4f, Color.parseColor("#00F5FF"))
                }
                val strokePaint = Paint(fillPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = textSize * 0.16f
                    color = Color.BLACK
                    setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
                }
                val y = targetH - textSize * 0.9f
                canvas.drawText(overlayText, targetW / 2f, y, strokePaint)
                canvas.drawText(overlayText, targetW / 2f, y, fillPaint)
                appliedEffects += "Text Overlay \"$overlayText\""
            }

            val outDir = File(context.cacheDir, "edited_photos").apply { mkdirs() }
            val outFile = File(outDir, "edited_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                out.compress(Bitmap.CompressFormat.JPEG, 93, fos)
            }

            PhotoEditResult(
                outputFile = outFile,
                appliedSummary = appliedEffects.joinToString(" • "),
            )
            } finally {
                if (rotated !== scaled) rotated.recycle()
                if (scaled !== rawBitmap) scaled.recycle()
                rawBitmap.recycle()
                out.recycle()
            }
        }
    }

    internal fun computeCenterCropRect(width: Int, height: Int, targetRatio: Float?): Rect {
        if (targetRatio == null || targetRatio <= 0f || width <= 0 || height <= 0) {
            return Rect(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        }
        val currentRatio = width.toFloat() / height.toFloat()
        return if (currentRatio > targetRatio) {
            val newW = (height * targetRatio).toInt().coerceIn(1, width)
            val left = (width - newW) / 2
            Rect(left, 0, left + newW, height)
        } else {
            val newH = (width / targetRatio).toInt().coerceIn(1, height)
            val top = (height - newH) / 2
            Rect(0, top, width, top + newH)
        }
    }

    internal fun extractQuotedOrKeywordText(prompt: String): String? {
        val quoted = Regex("""['"]([^'"]{2,36})['"]""").find(prompt)?.groupValues?.getOrNull(1)
        if (!quoted.isNullOrBlank()) return quoted.uppercase(Locale.US)
        val afterText = Regex("""(?:text|caption|likho|title)\s+([A-Za-z0-9 !?]{2,28})""", RegexOption.IGNORE_CASE)
            .find(prompt)?.groupValues?.getOrNull(1)
        return afterText?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotBlank() }
    }

    suspend fun createPdfFromPrompt(
        title: String,
        bodyPrompt: String,
    ): Result<PdfStudioResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.trim().ifBlank { "Mr YouTube Auto Document" }
            val rawBody = bodyPrompt.trim().ifBlank {
                "Generated offline PDF brief.\nAdd bullet points, script notes, or channel growth plan here."
            }
            val pageW = 595
            val pageH = 842
            val margin = 44
            val contentW = pageW - margin * 2

            val doc = PdfDocument()
            val expandedLines = buildStructuredPdfParagraphs(cleanTitle, rawBody)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B1020")
                textSize = 21f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0E7490")
                textSize = 11f
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 12.5f
            }

            val outDir = File(context.cacheDir, "pdf_studio").apply { mkdirs() }
            val outPdf = File(outDir, "studio_doc_${System.currentTimeMillis()}.pdf")
            try {
                var pageNum = 1
                var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                var canvas = currentPage.canvas
                var y = drawPdfHeader(canvas, pageW, margin, cleanTitle, titlePaint, subPaint)

                val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
                expandedLines.forEach { para ->
                    val layout = StaticLayout.Builder.obtain(para, 0, para.length, bodyPaint, contentW)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(3f, 1.15f)
                        .build()
                    if (y + layout.height + 54 > pageH) {
                        drawPdfFooter(canvas, pageW, pageH, margin, pageNum, dateStr, subPaint)
                        doc.finishPage(currentPage)
                        pageNum++
                        currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                        canvas = currentPage.canvas
                        y = 52f
                    }
                    canvas.save()
                    canvas.translate(margin.toFloat(), y)
                    layout.draw(canvas)
                    canvas.restore()
                    y += layout.height + 12f
                }
                drawPdfFooter(canvas, pageW, pageH, margin, pageNum, dateStr, subPaint)
                doc.finishPage(currentPage)

                FileOutputStream(outPdf).use { doc.writeTo(it) }
                val previewFile = renderPdfFirstPagePreview(outPdf, outDir)
                PdfStudioResult(
                    outputFile = outPdf,
                    previewBitmapFile = previewFile,
                    pageCount = pageNum,
                    summary = "Created $pageNum-page PDF (${outPdf.length() / 1024} KB)",
                )
            } finally {
                runCatching { doc.close() }
            }
        }
    }

    suspend fun editExistingPdfWithPrompt(
        sourcePdfUri: Uri,
        editNote: String,
        watermark: String,
    ): Result<PdfStudioResult> = withContext(Dispatchers.IO) {
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(sourcePdfUri, "r")
                ?: error("Cannot open selected PDF file.")
            val renderer = PdfRenderer(pfd)
            val doc = PdfDocument()
            val outDir = File(context.cacheDir, "pdf_studio").apply { mkdirs() }
            var totalPages = 0

            try {
                val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(65, 14, 116, 144)
                    textSize = 28f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val count = renderer.pageCount.coerceAtMost(20)
                for (i in 0 until count) {
                    val page = renderer.openPage(i)
                    val w = page.width.coerceAtLeast(595)
                    val h = page.height.coerceAtLeast(842)
                    val scale = (1600f / maxOf(w, h).toFloat()).coerceIn(0.4f, 2f)
                    val bmpW = (w * scale).toInt().coerceAtLeast(300)
                    val bmpH = (h * scale).toInt().coerceAtLeast(300)
                    val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()

                    val outPage = doc.startPage(PdfDocument.PageInfo.Builder(w, h, i + 1).create())
                    outPage.canvas.drawBitmap(bmp, null, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
                    if (watermark.isNotBlank()) {
                        outPage.canvas.save()
                        outPage.canvas.rotate(-24f, w / 2f, h / 2f)
                        outPage.canvas.drawText(watermark.trim().take(28), w * 0.18f, h * 0.55f, stampPaint)
                        outPage.canvas.restore()
                    }
                    doc.finishPage(outPage)
                    bmp.recycle()
                    totalPages++
                }

                // Append edited addendum / prompt notes page when provided
                if (editNote.isNotBlank()) {
                    totalPages++
                    val pageW = 595
                    val pageH = 842
                    val margin = 44
                    val extraPage = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, totalPages).create())
                    val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#0B1020")
                        textSize = 19f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#0E7490")
                        textSize = 11f
                    }
                    val bPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#1E293B")
                        textSize = 12.5f
                    }
                    val yStart = drawPdfHeader(extraPage.canvas, pageW, margin, "Edited Notes & Additions", tPaint, sPaint)
                    val layout = StaticLayout.Builder.obtain(editNote.trim(), 0, editNote.trim().length, bPaint, pageW - margin * 2)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(3f, 1.15f)
                        .build()
                    extraPage.canvas.save()
                    extraPage.canvas.translate(margin.toFloat(), yStart)
                    layout.draw(extraPage.canvas)
                    extraPage.canvas.restore()
                    doc.finishPage(extraPage)
                }
            } finally {
                renderer.close()
                pfd.close()
            }

            val outPdf = File(outDir, "edited_doc_${System.currentTimeMillis()}.pdf")
            FileOutputStream(outPdf).use { doc.writeTo(it) }
            doc.close()

            val previewFile = renderPdfFirstPagePreview(outPdf, outDir)
            PdfStudioResult(
                outputFile = outPdf,
                previewBitmapFile = previewFile,
                pageCount = totalPages,
                summary = "Edited PDF saved ($totalPages pages, ${outPdf.length() / 1024} KB)",
            )
        }
    }

    private fun renderPdfFirstPagePreview(pdfFile: File, outDir: File): File {
        val previewFile = File(outDir, "pdf_preview_${System.currentTimeMillis()}.png")
        val pfd = android.os.ParcelFileDescriptor.open(pdfFile, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        try {
            if (renderer.pageCount > 0) {
                val page = renderer.openPage(0)
                val scale = (1200f / maxOf(page.width, page.height).coerceAtLeast(1).toFloat()).coerceIn(0.4f, 2f)
                val bmpW = (page.width * scale).toInt().coerceAtLeast(240)
                val bmpH = (page.height * scale).toInt().coerceAtLeast(240)
                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                FileOutputStream(previewFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
                bmp.recycle()
            }
        } finally {
            renderer.close()
            pfd.close()
        }
        return previewFile
    }

    private fun drawPdfHeader(
        canvas: Canvas,
        pageW: Int,
        margin: Int,
        title: String,
        titlePaint: Paint,
        subPaint: Paint,
    ): Float {
        canvas.drawColor(Color.WHITE)
        val barPaint = Paint().apply { color = Color.parseColor("#00F5FF") }
        canvas.drawRect(0f, 0f, pageW.toFloat(), 10f, barPaint)
        canvas.drawText(title.take(46), margin.toFloat(), 58f, titlePaint)
        canvas.drawText("Generated offline by Mr YouTube Auto Studio", margin.toFloat(), 76f, subPaint)
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1.5f }
        canvas.drawLine(margin.toFloat(), 88f, (pageW - margin).toFloat(), 88f, linePaint)
        return 110f
    }

    private fun drawPdfFooter(
        canvas: Canvas,
        pageW: Int,
        pageH: Int,
        margin: Int,
        pageNum: Int,
        dateStr: String,
        paint: Paint,
    ) {
        canvas.drawText("$dateStr   •   Page $pageNum", margin.toFloat(), (pageH - 24).toFloat(), paint)
    }

    private fun buildStructuredPdfParagraphs(title: String, body: String): List<String> {
        val rawParas = body.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotBlank() }
        if (rawParas.size > 1 || body.length > 220) return rawParas.ifEmpty { listOf(body) }
        // Expand short prompt nicely into structured sections
        return listOf(
            "Topic Overview: $title",
            body,
            "Action Checklist:\n1. Review key points above.\n2. Export and share PDF cleanly.\n3. Edit or append anytime in Offline PDF Studio.",
        )
    }
}
