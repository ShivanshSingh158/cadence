package com.oshostream.app.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object QuoteCardSharer {

    fun shareQuoteImage(
        context: Context,
        quote: String,
        episodeTitle: String,
        seriesTitle: String,
        accentTopHex: Int = 0xFF161818.toInt(),
        accentGlowHex: Int = 0xFF5EEAD4.toInt(),
        creatorName: String = "Cadence",
        shareUrl: String? = null
    ) {
        val width = 1080
        val height = 1080
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Dynamic Artwork-Tinted Matte Gradient
        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(accentTopHex, 0xFF111515.toInt(), 0xFF0B0C0C.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Inner subtle matte hairline frame
        val cardRect = RectF(72f, 72f, width - 72f, height - 72f)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = 0xFF232A38.toInt()
        }
        canvas.drawRoundRect(cardRect, 42f, 42f, borderPaint)

        // Quote text
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEAF6FF.toInt()
            textSize = if (quote.length > 180) 40f else 48f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val clippedQuote = "“${quote.trim().take(280)}”"
        val layout = StaticLayout.Builder
            .obtain(clippedQuote, 0, clippedQuote.length, textPaint, width - 240)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(12f, 1.15f)
            .build()

        canvas.save()
        val textTop = ((height - layout.height) / 2f - 40f).coerceAtLeast(150f)
        canvas.translate(120f, textTop)
        layout.draw(canvas)
        canvas.restore()

        val resolvedAuthor = creatorName.trim().ifBlank { "Cadence" }
        val authorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentGlowHex
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("— ${resolvedAuthor.uppercase()}", 120f, height - 190f, authorPaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB9DEFF.toInt()
            textSize = 28f
        }
        val cleanMeta = listOf(episodeTitle.trim(), seriesTitle.trim())
            .filter { it.isNotBlank() && !it.equals(resolvedAuthor, ignoreCase = true) }
            .distinct()
            .joinToString(" • ")
        canvas.drawText(cleanMeta.take(54), 120f, height - 140f, metaPaint)

        val dir = File(context.cacheDir, "shared_quotes").apply { mkdirs() }
        val file = File(dir, "cadence_quote_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val captionText = buildString {
            append("$clippedQuote — $resolvedAuthor ($episodeTitle)")
            if (!shareUrl.isNullOrBlank()) {
                append("\n\nListen on Cadence:\n$shareUrl")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, captionText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share Quote"))
    }
}
