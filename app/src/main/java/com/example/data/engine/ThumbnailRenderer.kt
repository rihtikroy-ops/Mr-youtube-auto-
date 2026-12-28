package com.example.data.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class ThumbnailRenderer(private val context: Context) {

    suspend fun renderThumbnail(
        overlayText: String,
        sourceImagePath: String? = null,
        sourceImageUri: android.net.Uri? = null,
        accentHex: String = "#00F5FF",
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val accentColor = runCatching { Color.parseColor(accentHex) }.getOrDefault(Color.parseColor("#00F5FF"))
            val width = 1280
            val height = 720
            val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)

            val sourceBitmap = when {
                sourceImageUri != null -> context.contentResolver.openInputStream(sourceImageUri)?.use {
                    BitmapFactory.decodeStream(it)
                }
                !sourceImagePath.isNullOrBlank() && File(sourceImagePath).exists() ->
                    BitmapFactory.decodeFile(sourceImagePath)
                else -> BitmapFactory.decodeResource(context.resources, R.drawable.img_hero_liquid_horror)
            }

            if (sourceBitmap != null) {
                val scale = maxOf(
                    width.toFloat() / sourceBitmap.width.toFloat(),
                    height.toFloat() / sourceBitmap.height.toFloat(),
                )
                val sw = sourceBitmap.width * scale
                val sh = sourceBitmap.height * scale
                val left = (width - sw) / 2f
                val top = (height - sh) / 2f
                canvas.drawBitmap(sourceBitmap, null, RectF(left, top, left + sw, top + sh), Paint(Paint.FILTER_BITMAP_FLAG))
            } else {
                canvas.drawColor(Color.parseColor("#05070F"))
            }

            // Dramatic contrast vignette
            val vignette = Paint().apply {
                shader = RadialGradient(
                    width / 2f,
                    height / 2f,
                    width * 0.68f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(120, 4, 6, 13), Color.argb(225, 2, 3, 8)),
                    floatArrayOf(0.28f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignette)

            // Bottom readability gradient
            val bottomGlow = Paint().apply {
                shader = LinearGradient(
                    0f, height * 0.45f, 0f, height.toFloat(),
                    Color.TRANSPARENT, Color.argb(215, 6, 8, 16), Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, height * 0.45f, width.toFloat(), height.toFloat(), bottomGlow)

            // Neon outer edge frame
            val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 10f
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    accentColor, Color.parseColor("#A855F7"), Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(12f, 12f, width - 12f, height - 12f, edgePaint)

            // Bold high-contrast overlay headline
            val cleanText = overlayText.trim().uppercase().take(24).ifBlank { "WATCH TILL END" }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 100f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                setShadowLayer(26f, 0f, 4f, accentColor)
            }
            val strokePaint = Paint(textPaint).apply {
                style = Paint.Style.STROKE
                strokeWidth = 18f
                color = Color.BLACK
                setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            }
            val bounds = Rect()
            textPaint.getTextBounds(cleanText, 0, cleanText.length, bounds)
            val tx = width / 2f
            val ty = height - 92f

            canvas.drawText(cleanText, tx, ty, strokePaint)
            canvas.drawText(cleanText, tx, ty, textPaint)

            // Accent underline bar
            val lineHalf = (bounds.width() / 2f).coerceAtLeast(180f)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                setShadowLayer(18f, 0f, 0f, accentColor)
            }
            canvas.drawRoundRect(
                RectF(tx - lineHalf, ty + 20f, tx + lineHalf, ty + 32f),
                8f, 8f, barPaint,
            )

            val dir = File(context.cacheDir, "thumbnails").apply { mkdirs() }
            val outFile = File(dir, "yt_thumb_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                output.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
            output.recycle()
            outFile
        }
    }
}
