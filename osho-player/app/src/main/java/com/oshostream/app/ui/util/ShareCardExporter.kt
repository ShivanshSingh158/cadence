package com.oshostream.app.ui.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ShareCardTheme(
    val id: String,
    val label: String,
    val topHex: Int,
    val midHex: Int,
    val bottomHex: Int,
    val fgHex: Int,
    val secondaryHex: Int,
    val accentHex: Int,
    val isLight: Boolean = false
) {
    ARTWORK(
        id = "artwork",
        label = "Artwork",
        topHex = 0xFF214540.toInt(),
        midHex = 0xFF13191B.toInt(),
        bottomHex = 0xFF0D1012.toInt(),
        fgHex = 0xFFF4F8F9.toInt(),
        secondaryHex = 0xFFB8C4CA.toInt(),
        accentHex = 0xFF5EEAD4.toInt()
    ),
    OBSIDIAN(
        id = "obsidian",
        label = "Obsidian",
        topHex = 0xFF1F2329.toInt(),
        midHex = 0xFF121518.toInt(),
        bottomHex = 0xFF0B0D0E.toInt(),
        fgHex = 0xFFF4F8F9.toInt(),
        secondaryHex = 0xFF9BA5AC.toInt(),
        accentHex = 0xFF5EEAD4.toInt()
    ),
    WARM_SAND(
        id = "sand",
        label = "Warm Sand",
        topHex = 0xFF4B3928.toInt(),
        midHex = 0xFF1D1712.toInt(),
        bottomHex = 0xFF0E0C0A.toInt(),
        fgHex = 0xFFFFF5EA.toInt(),
        secondaryHex = 0xFFD2C0AE.toInt(),
        accentHex = 0xFFF5D0A9.toInt()
    ),
    PAPER_LIGHT(
        id = "paper",
        label = "Paper",
        topHex = 0xFFEDE8DE.toInt(),
        midHex = 0xFFE3DDD0.toInt(),
        bottomHex = 0xFFDBD4C6.toInt(),
        fgHex = 0xFF16181A.toInt(),
        secondaryHex = 0xFF545B61.toInt(),
        accentHex = 0xFF134E4A.toInt(),
        isLight = true
    )
}

enum class ShareCardAspect {
    SQUARE,
    STORY
}

object ShareCardExporter {

    private const val WHATSAPP_PACKAGE = "com.whatsapp"
    private const val INSTAGRAM_STORY_ACTION = "com.instagram.share.ADD_TO_STORY"

    fun buildCleanShareMessage(
        target: ShareTarget,
        shortUrl: String,
        includeTimestamp: Boolean
    ): String {
        val cleanUrl = shortUrl.trim()
        if (cleanUrl.isNotBlank()) return cleanUrl
        val cleanTitle = cleanEditorialTitle(target.title)
        val epTarget = target as? ShareTarget.EpisodeTarget
        val tsPart = if (epTarget != null && includeTimestamp && epTarget.currentPositionMs >= 5_000L) {
            " (${formatDuration(epTarget.currentPositionMs)})"
        } else ""
        return "$cleanTitle$tsPart"
    }

    fun shareLinkToWhatsApp(
        context: Context,
        messageText: String
    ) {
        val directIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage(WHATSAPP_PACKAGE)
            putExtra(Intent.EXTRA_TEXT, messageText)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            if (directIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(directIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (!launched) {
            shareTextViaChooser(context, title = "Share on Cadence", body = messageText)
        }
    }

    fun shareTextViaChooser(
        context: Context,
        title: String,
        body: String
    ) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share via Cadence"))
    }

    suspend fun shareVisualCard(
        context: Context,
        target: ShareTarget,
        mode: ShareCardMode,
        theme: ShareCardTheme,
        aspect: ShareCardAspect,
        shortUrl: String,
        includeTimestamp: Boolean,
        customTopHex: Int? = null,
        customBottomHex: Int? = null,
        preferInstagramStory: Boolean = false
    ) {
        val file = withContext(Dispatchers.IO) {
            val bmp = renderCardBitmap(
                context = context,
                target = target,
                mode = mode,
                theme = theme,
                aspect = aspect,
                shortUrl = shortUrl,
                includeTimestamp = includeTimestamp,
                customTopHex = customTopHex,
                customBottomHex = customBottomHex
            )
            try {
                val dir = File(context.cacheDir, "shared_quotes").apply { mkdirs() }
                cleanupOldShareCards(dir)
                val outFile = File(dir, "cadence_card_${System.currentTimeMillis()}.png")
                FileOutputStream(outFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                outFile
            } finally {
                bmp.recycle()
            }
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val caption = buildCleanShareMessage(target, shortUrl, includeTimestamp)

        if (preferInstagramStory) {
            val igIntent = Intent(INSTAGRAM_STORY_ACTION).apply {
                setDataAndType(uri, "image/png")
                putExtra("interactive_asset_uri", uri)
                putExtra("content_url", shortUrl)
                putExtra("top_background_color", String.format("#%06X", (customTopHex ?: theme.topHex) and 0xFFFFFF))
                putExtra("bottom_background_color", String.format("#%06X", (customBottomHex ?: theme.bottomHex) and 0xFFFFFF))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val handledByIg = runCatching {
                if (igIntent.resolveActivity(context.packageManager) != null) {
                    context.grantUriPermission("com.instagram.android", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(igIntent)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (handledByIg) return
        }

        val imgIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(imgIntent, "Share Card"))
    }

    suspend fun saveCardToPhotos(
        context: Context,
        target: ShareTarget,
        mode: ShareCardMode,
        theme: ShareCardTheme,
        shortUrl: String,
        includeTimestamp: Boolean,
        customTopHex: Int? = null,
        customBottomHex: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val bmp = renderCardBitmap(
            context = context,
            target = target,
            mode = mode,
            theme = theme,
            aspect = ShareCardAspect.SQUARE,
            shortUrl = shortUrl,
            includeTimestamp = includeTimestamp,
            customTopHex = customTopHex,
            customBottomHex = customBottomHex
        )
        try {
            val fileName = "Cadence_${System.currentTimeMillis()}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Cadence")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri: Uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext false
                resolver.openOutputStream(itemUri)?.use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: return@withContext false
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                true
            } else {
                @Suppress("DEPRECATION")
                val pics = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "Cadence"
                ).apply { mkdirs() }
                val dest = File(pics, fileName)
                FileOutputStream(dest).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                true
            }
        } catch (_: Throwable) {
            false
        } finally {
            bmp.recycle()
        }
    }

    private suspend fun renderCardBitmap(
        context: Context,
        target: ShareTarget,
        mode: ShareCardMode,
        theme: ShareCardTheme,
        aspect: ShareCardAspect,
        shortUrl: String,
        includeTimestamp: Boolean,
        customTopHex: Int? = null,
        customBottomHex: Int? = null
    ): Bitmap {
        val width = 1080
        val height = if (aspect == ShareCardAspect.STORY) 1920 else 1080
        val artworkUrls = target.imageUrls.filterNotNull().map { it.trim() }.filter { it.isNotBlank() }.distinct().take(4)
        val bitmaps = loadArtworkBitmaps(context, artworkUrls)

        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val useArtworkCustom = theme == ShareCardTheme.ARTWORK && customTopHex != null && customBottomHex != null
        val top = if (useArtworkCustom) customTopHex!! else theme.topHex
        val mid = if (useArtworkCustom) blendColors(customTopHex!!, 0xFF0E1113.toInt(), 0.52f) else theme.midHex
        val bot = if (useArtworkCustom) customBottomHex!! else theme.bottomHex

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(top, mid, bot),
                floatArrayOf(0f, 0.56f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        val fg = theme.fgHex
        val sec = theme.secondaryHex
        val acc = theme.accentHex
        val hairlineColor = if (theme.isLight) 0x22000000 else 0x22FFFFFF
        val chipBgColor = if (theme.isLight) 0x16000000 else 0x26FFFFFF

        val padX = 96f
        val topY = if (aspect == ShareCardAspect.STORY) 170f else 92f

        // Header: 3 vertical soundbars + CADENCE left, kind badge right
        drawBrandHeader(
            canvas = canvas,
            padX = padX,
            topY = topY,
            width = width.toFloat(),
            fgColor = fg,
            accentColor = acc,
            kindLabel = if (mode == ShareCardMode.QUOTE) "QUOTE CARD" else target.kindLabel
        )

        val epTarget = target as? ShareTarget.EpisodeTarget
        val showTs = epTarget != null && includeTimestamp && epTarget.currentPositionMs >= 5_000L
        val cleanTitle = cleanEditorialTitle(target.title)
        val cleanCreator = buildSubtitleLine(target)

        if (mode == ShareCardMode.QUOTE && epTarget != null) {
            val rawQuote = epTarget.initialQuoteSnippet.ifBlank { cleanTitle }.trim().take(280)
            val quoteText = "“$rawQuote”"
            val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg
                textSize = when {
                    quoteText.length > 200 -> 46f
                    quoteText.length > 120 -> 52f
                    else -> 60f
                }
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }
            val quoteLayout = StaticLayout.Builder
                .obtain(quoteText, 0, quoteText.length, quotePaint, width - (padX * 2).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(14f, 1.18f)
                .build()

            val quoteTop = if (aspect == ShareCardAspect.STORY) 420f else 220f
            canvas.save()
            canvas.translate(padX, quoteTop)
            quoteLayout.draw(canvas)
            canvas.restore()

            // Mini episode footer strip above hairline
            val miniArtSize = 112f
            val miniY = height - (if (aspect == ShareCardAspect.STORY) 380f else 285f)
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hairlineColor
                strokeWidth = 2f
            }
            canvas.drawLine(padX, miniY - 34f, width - padX, miniY - 34f, dividerPaint)

            drawArtworkSlot(
                canvas = canvas,
                bitmaps = bitmaps,
                fallbackLetter = cleanTitle.take(1).uppercase().ifBlank { "C" },
                rect = RectF(padX, miniY, padX + miniArtSize, miniY + miniArtSize),
                cornerRadius = 20f,
                accentColor = acc
            )

            val metaLeft = padX + miniArtSize + 30f
            val metaWidth = (width - padX - metaLeft).toInt().coerceAtLeast(200)
            val miniTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg
                textSize = 36f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val miniTitleLayout = StaticLayout.Builder
                .obtain(cleanTitle, 0, cleanTitle.length, miniTitlePaint, metaWidth)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(metaLeft, miniY + 8f)
            miniTitleLayout.draw(canvas)
            canvas.restore()

            val miniSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sec
                textSize = 28f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText(cleanCreator.take(42), metaLeft, miniY + 94f, miniSubPaint)
        } else {
            // Cover Card Mode (Centered crisp artwork + bold typography)
            val artSize = if (aspect == ShareCardAspect.STORY) 540f else 430f
            val artLeft = (width - artSize) / 2f
            val artTop = if (aspect == ShareCardAspect.STORY) 380f else 185f

            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x55000000
                setShadowLayer(44f, 0f, 20f, 0x77000000)
            }
            canvas.drawRoundRect(RectF(artLeft, artTop, artLeft + artSize, artTop + artSize), 34f, 34f, shadowPaint)

            drawArtworkSlot(
                canvas = canvas,
                bitmaps = bitmaps,
                fallbackLetter = cleanTitle.take(1).uppercase().ifBlank { "C" },
                rect = RectF(artLeft, artTop, artLeft + artSize, artTop + artSize),
                cornerRadius = 34f,
                accentColor = acc
            )

            val titleTop = artTop + artSize + if (aspect == ShareCardAspect.STORY) 74f else 46f
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = fg
                textSize = if (cleanTitle.length > 42) 44f else 50f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val titleLayout = StaticLayout.Builder
                .obtain(cleanTitle, 0, cleanTitle.length, titlePaint, width - (padX * 2).toInt())
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .setLineSpacing(6f, 1.08f)
                .build()
            canvas.save()
            canvas.translate(padX, titleTop)
            titleLayout.draw(canvas)
            canvas.restore()

            val subTop = titleTop + titleLayout.height + 16f
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sec
                textSize = 33f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText(cleanCreator.take(46), width / 2f, subTop + 28f, subPaint)
        }

        // Bottom Brand & Short Link Strip
        val footerY = height - if (aspect == ShareCardAspect.STORY) 140f else 90f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = hairlineColor
            strokeWidth = 2f
        }
        canvas.drawLine(padX, footerY - 56f, width - padX, footerY - 56f, linePaint)

        val leftFootPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sec
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val leftLabel = if (showTs && epTarget != null) {
            "Starts at ${formatDuration(epTarget.currentPositionMs)}"
        } else {
            "Open directly in Cadence"
        }
        if (showTs) {
            val pillW = leftFootPaint.measureText(leftLabel) + 46f
            val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chipBgColor }
            canvas.drawRoundRect(RectF(padX, footerY - 34f, padX + pillW, footerY + 14f), 24f, 24f, chipPaint)
            leftFootPaint.color = fg
            leftFootPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            canvas.drawText(leftLabel, padX + 23f, footerY + 1f, leftFootPaint)
        } else {
            canvas.drawText(leftLabel, padX, footerY, leftFootPaint)
        }

        val cleanDisplayUrl = shortUrl.removePrefix("https://").removePrefix("http://").take(42)
        val rightFootPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = acc
            textSize = 26f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(cleanDisplayUrl, width - padX, footerY, rightFootPaint)

        bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        return bmp
    }

    private fun drawBrandHeader(
        canvas: Canvas,
        padX: Float,
        topY: Float,
        width: Float,
        fgColor: Int,
        accentColor: Int,
        kindLabel: String
    ) {
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        val barBaseY = topY + 26f
        canvas.drawRoundRect(RectF(padX, barBaseY - 14f, padX + 6f, barBaseY), 3f, 3f, barPaint)
        canvas.drawRoundRect(RectF(padX + 11f, barBaseY - 26f, padX + 17f, barBaseY), 3f, 3f, barPaint)
        canvas.drawRoundRect(RectF(padX + 22f, barBaseY - 18f, padX + 28f, barBaseY), 3f, 3f, barPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textSize = 28f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("CADENCE", padX + 44f, topY + 24f, brandPaint)

        val kindPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fgColor
            alpha = 185
            textSize = 24f
            letterSpacing = 0.10f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(kindLabel.uppercase(), width - padX, topY + 22f, kindPaint)
    }

    private fun drawArtworkSlot(
        canvas: Canvas,
        bitmaps: List<Bitmap>,
        fallbackLetter: String,
        rect: RectF,
        cornerRadius: Float,
        accentColor: Int
    ) {
        val path = Path().apply { addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF1A2226.toInt() }
        canvas.drawRect(rect, bg)

        when {
            bitmaps.size >= 4 -> {
                val halfW = rect.width() / 2f
                val halfH = rect.height() / 2f
                val slots = listOf(
                    RectF(rect.left, rect.top, rect.left + halfW - 2f, rect.top + halfH - 2f),
                    RectF(rect.left + halfW + 2f, rect.top, rect.right, rect.top + halfH - 2f),
                    RectF(rect.left, rect.top + halfH + 2f, rect.left + halfW - 2f, rect.bottom),
                    RectF(rect.left + halfW + 2f, rect.top + halfH + 2f, rect.right, rect.bottom)
                )
                slots.forEachIndexed { idx, slot ->
                    drawBitmapCenterCrop(canvas, bitmaps[idx], slot)
                }
            }
            bitmaps.isNotEmpty() -> {
                drawBitmapCenterCrop(canvas, bitmaps.first(), rect)
            }
            else -> {
                val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentColor
                    textSize = rect.width() * 0.36f
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                }
                val fm = letterPaint.fontMetrics
                val centerY = rect.centerY() - (fm.ascent + fm.descent) / 2f
                canvas.drawText(fallbackLetter, rect.centerX(), centerY, letterPaint)
            }
        }
        canvas.restore()
    }

    private fun drawBitmapCenterCrop(canvas: Canvas, src: Bitmap, dest: RectF) {
        if (src.width <= 0 || src.height <= 0) return
        val scale = maxOf(dest.width() / src.width, dest.height() / src.height)
        val cropW = dest.width() / scale
        val cropH = dest.height() / scale
        val left = ((src.width - cropW) / 2f).toInt().coerceAtLeast(0)
        val top = ((src.height - cropH) / 2f).toInt().coerceAtLeast(0)
        val srcRect = Rect(left, top, (left + cropW).toInt().coerceAtMost(src.width), (top + cropH).toInt().coerceAtMost(src.height))
        canvas.drawBitmap(src, srcRect, dest, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }

    private suspend fun loadArtworkBitmaps(context: Context, urls: List<String>): List<Bitmap> {
        if (urls.isEmpty()) return emptyList()
        val loader = Coil.imageLoader(context)
        return urls.mapNotNull { url ->
            runCatching {
                val req = ImageRequest.Builder(context)
                    .data(url)
                    .size(512)
                    .precision(Precision.INEXACT)
                    .allowHardware(false)
                    .build()
                val res = loader.execute(req) as? SuccessResult ?: return@runCatching null
                val rawBmp = (res.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                rawBmp.copy(Bitmap.Config.ARGB_8888, false)
            }.getOrNull()
        }
    }

    private fun buildSubtitleLine(target: ShareTarget): String = when (target) {
        is ShareTarget.PlaylistTarget -> listOfNotNull(
            "${target.tracks.size} talk${if (target.tracks.size == 1) "" else "s"}",
            target.creator.takeIf { it.isNotBlank() && it != "Cadence Listener" }
        ).joinToString(" • ").ifBlank { "Curated Playlist" }
        is ShareTarget.MixTarget -> "${target.seedSlugs.size} curated series"
        else -> target.creator.ifBlank { "Cadence" }
    }

    private fun blendColors(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (((c1 shr 16) and 0xFF) * inv + ((c2 shr 16) and 0xFF) * ratio).toInt()
        val g = (((c1 shr 8) and 0xFF) * inv + ((c2 shr 8) and 0xFF) * ratio).toInt()
        val b = ((c1 and 0xFF) * inv + (c2 and 0xFF) * ratio).toInt()
        return (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)
    }

    private fun cleanupOldShareCards(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
        if (files.size > 12) {
            files.drop(12).forEach { runCatching { it.delete() } }
        }
    }
}
