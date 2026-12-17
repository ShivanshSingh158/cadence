package com.oshostream.app.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap

/**
 * Pure parser + sprite-sheet frame resolver for YouTube's `playerStoryboardSpecRenderer.spec`.
 * Parses level geometry (`tileWidth#tileHeight#totalFrames#cols#rows#intervalMs#name#sigh`)
 * and resolves exact `(sheetUrl, col, row)` coordinates for seekbar thumbnail scrub previews.
 */
object StoryboardResolver {

    data class StoryboardLevel(
        val levelIndex: Int,
        val baseUrl: String,
        val tileWidth: Int,
        val tileHeight: Int,
        val totalFrames: Int,
        val cols: Int,
        val rows: Int,
        val intervalMs: Long,
        val nameTemplate: String,
        val sigh: String
    ) {
        val framesPerSheet: Int get() = (cols * rows).coerceAtLeast(1)

        fun buildSheetUrl(sheetIndex: Int): String {
            val resolvedName = nameTemplate.replace("\$M", sheetIndex.toString())
            var url = baseUrl
                .replace("\$L", levelIndex.toString())
                .replace("\$N", resolvedName)
            if (sigh.isNotBlank()) {
                val sep = if ('?' in url) '&' else '?'
                url += "${sep}sigh=$sigh"
            }
            return url
        }
    }

    data class StoryboardFrame(
        val sheetUrl: String,
        val frameIndex: Int,
        val col: Int,
        val row: Int,
        val tileWidth: Int,
        val tileHeight: Int
    ) {
        val srcX: Int get() = col * tileWidth
        val srcY: Int get() = row * tileHeight
    }

    private val sheetBitmapCache = object : LruCache<String, Bitmap>(8) {}
    private val failedSheets = ConcurrentHashMap<String, Long>()

    fun parseBestLevel(spec: String): StoryboardLevel? {
        val levels = parseAllLevels(spec)
        if (levels.isEmpty()) return null
        // Prefer crisp medium storyboard (~160x90 L2) over oversized L3 or tiny L0.
        return levels.lastOrNull { it.tileHeight in 60..140 && it.tileWidth >= 100 }
            ?: levels.lastOrNull { it.tileHeight in 45..200 }
            ?: levels.last()
    }

    fun parseAllLevels(spec: String): List<StoryboardLevel> {
        val trimmed = spec.trim()
        if (trimmed.isBlank()) return emptyList()
        val parts = trimmed.split('|')
        if (parts.size < 2) return emptyList()
        val baseUrl = parts[0].trim()
        if (!baseUrl.startsWith("http", ignoreCase = true)) return emptyList()

        val out = mutableListOf<StoryboardLevel>()
        for (idx in 1 until parts.size) {
            val tokens = parts[idx].split('#')
            if (tokens.size < 7) continue
            val tileW = tokens[0].toIntOrNull()?.takeIf { it > 0 } ?: continue
            val tileH = tokens[1].toIntOrNull()?.takeIf { it > 0 } ?: continue
            val totalFrames = tokens[2].toIntOrNull()?.takeIf { it > 0 } ?: continue
            val cols = tokens[3].toIntOrNull()?.takeIf { it > 0 } ?: continue
            val rows = tokens[4].toIntOrNull()?.takeIf { it > 0 } ?: continue
            val intervalMs = tokens[5].toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val nameTemplate = tokens[6].trim().ifBlank { "M\$M" }
            val rawSigh = tokens.getOrNull(7)?.trim().orEmpty()
            val sigh = rawSigh.removePrefix("rs\$").takeIf { rawSigh.isNotBlank() }?.let {
                if (rawSigh.startsWith("rs\$")) rawSigh else rawSigh
            }.orEmpty()

            out.add(
                StoryboardLevel(
                    levelIndex = idx - 1,
                    baseUrl = baseUrl,
                    tileWidth = tileW,
                    tileHeight = tileH,
                    totalFrames = totalFrames,
                    cols = cols,
                    rows = rows,
                    intervalMs = intervalMs,
                    nameTemplate = nameTemplate,
                    sigh = sigh
                )
            )
        }
        return out
    }

    fun resolveFrame(
        level: StoryboardLevel,
        positionMs: Long,
        durationMs: Long
    ): StoryboardFrame? {
        if (level.totalFrames <= 0) return null
        val safePos = positionMs.coerceAtLeast(0L)
        val rawIdx = when {
            level.intervalMs > 0L -> (safePos / level.intervalMs).toInt()
            durationMs > 0L -> ((safePos.toDouble() / durationMs.toDouble()) * level.totalFrames).toInt()
            else -> 0
        }
        val frameIdx = rawIdx.coerceIn(0, level.totalFrames - 1)
        val sheetIdx = frameIdx / level.framesPerSheet
        val idxInSheet = frameIdx % level.framesPerSheet
        val col = idxInSheet % level.cols
        val row = idxInSheet / level.cols
        return StoryboardFrame(
            sheetUrl = level.buildSheetUrl(sheetIdx),
            frameIndex = frameIdx,
            col = col,
            row = row,
            tileWidth = level.tileWidth,
            tileHeight = level.tileHeight
        )
    }

    fun resolveFrameForSpec(
        spec: String,
        positionMs: Long,
        durationMs: Long
    ): StoryboardFrame? {
        val level = parseBestLevel(spec) ?: return null
        return resolveFrame(level, positionMs, durationMs)
    }

    suspend fun loadSheetBitmap(httpClient: OkHttpClient, sheetUrl: String): Bitmap? {
        if (sheetUrl.isBlank()) return null
        sheetBitmapCache.get(sheetUrl)?.let { if (!it.isRecycled) return it }
        val lastFail = failedSheets[sheetUrl]
        if (lastFail != null && System.currentTimeMillis() - lastFail < 60_000L) return null

        return withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(sheetUrl)
                    .header("User-Agent", InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        failedSheets[sheetUrl] = System.currentTimeMillis()
                        return@withContext null
                    }
                    val bytes = resp.body?.bytes() ?: return@withContext null
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        sheetBitmapCache.put(sheetUrl, bmp)
                    }
                    bmp
                }
            }.getOrElse {
                failedSheets[sheetUrl] = System.currentTimeMillis()
                null
            }
        }
    }
}
