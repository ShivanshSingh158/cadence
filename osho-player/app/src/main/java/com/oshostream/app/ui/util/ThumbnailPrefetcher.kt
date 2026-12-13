package com.oshostream.app.ui.util

import android.content.Context
import android.util.LruCache
import coil.Coil
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision

/**
 * Proactive non-blocking scroll-ahead & startup thumbnail warmer for Coil.
 * Dedupes recent URLs per size bucket so recompositions are O(1) no-ops while upcoming
 * viewport cards decode into L1 Memory / L2 Disk cache before entering the screen.
 */
object ThumbnailPrefetcher {

    private val recentlyEnqueued = object : LruCache<String, Long>(600) {}
    private const val REFETCH_TTL_MS = 20L * 60_000L

    fun normalizeThumbUrl(raw: String?): String? {
        val clean = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return if (clean.startsWith("//")) "https:$clean" else clean
    }

    fun prefetch(
        context: Context,
        rawUrls: List<String?>,
        targetSizePx: Int = 240,
        maxCount: Int = 18
    ) {
        if (rawUrls.isEmpty() || maxCount <= 0) return
        val appCtx = context.applicationContext
        val loader = Coil.imageLoader(appCtx)
        val now = System.currentTimeMillis()
        var queued = 0
        for (raw in rawUrls) {
            if (queued >= maxCount) break
            val url = normalizeThumbUrl(raw) ?: continue
            val dedupeKey = "${url}_$targetSizePx"
            val prevTs = synchronized(recentlyEnqueued) { recentlyEnqueued.get(dedupeKey) }
            if (prevTs != null && (now - prevTs) < REFETCH_TTL_MS) continue
            synchronized(recentlyEnqueued) { recentlyEnqueued.put(dedupeKey, now) }

            val req = ImageRequest.Builder(appCtx)
                .data(url)
                .size(targetSizePx)
                .precision(Precision.INEXACT)
                .memoryCacheKey(dedupeKey)
                .diskCacheKey(url)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
            loader.enqueue(req)
            queued++
        }
    }
}
