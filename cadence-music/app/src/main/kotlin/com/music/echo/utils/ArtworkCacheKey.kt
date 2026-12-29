package echo.music.iad1tya.utils

import android.content.Context
import coil3.imageLoader
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import echo.music.iad1tya.playback.OfflineArtworkStore

/**
 * Canonical Coil artwork key & progressive-handoff request builder.
 *
 * Uses [OfflineArtworkStore.normalizeUrl] so every size-suffixed variant of the same track
 * (`=w120-h120`, `=w544-h544`, `=s1200`, etc.) maps to one normalized identity.
 * Memory cache entries are tiered (`THUMB`, `CARD`, `HERO`, `FULL`) so small cards never pin
 * a blurry bitmap under a full-screen key, while `placeholderMemoryCacheKey` automatically
 * displays any already-cached smaller (or larger) tier on frame 0 with ZERO black flash.
 * `diskCacheKey` intentionally remains URL-specific so [YouTubeThumbnailFallbackInterceptor]
 * never pins a soft fallback over a high-resolution cover.
 */
object ArtworkCacheKey {
  enum class Tier(val suffix: String, val defaultSizePx: Int) {
    BLUR("blur", 96),
    THUMB("thumb", 168),
    CARD("card", 384),
    HERO("hero", 640),
    FULL("full", 1200),
  }

  private val fallbackOrder = listOf(Tier.FULL, Tier.HERO, Tier.CARD, Tier.THUMB)

  fun canonical(rawUrl: String?): String? {
    if (rawUrl.isNullOrBlank()) return null
    val norm = OfflineArtworkStore.normalizeUrl(rawUrl)
    return norm.ifBlank { rawUrl.trim() }
  }

  fun tierForSize(sizePx: Int): Tier =
    when {
      sizePx <= 96 -> Tier.BLUR
      sizePx <= 256 -> Tier.THUMB
      sizePx <= 480 -> Tier.CARD
      sizePx <= 720 -> Tier.HERO
      else -> Tier.FULL
    }

  fun memoryKey(rawUrl: String?, tier: Tier): String? {
    val norm = canonical(rawUrl) ?: return null
    return "$norm#${tier.suffix}"
  }

  fun memoryKeyForSize(rawUrl: String?, sizePx: Int): String? =
    memoryKey(rawUrl, tierForSize(sizePx))

  /**
   * Finds the highest-resolution already-cached memory key for [rawUrl] so upgrading from
   * Home/Search/Library -> MiniPlayer -> Player shows frame 0 instantaneously.
   */
  fun bestCachedPlaceholderKey(
    context: Context,
    rawUrl: String?,
    targetTier: Tier,
  ): MemoryCache.Key? {
    val norm = canonical(rawUrl) ?: return null
    val memCache = context.imageLoader.memoryCache ?: return null
    val preferred =
      fallbackOrder.filter { it != targetTier }.sortedByDescending { candidate ->
        // Prefer larger cached bitmaps first, then the largest smaller bitmap.
        if (candidate.defaultSizePx >= targetTier.defaultSizePx) 10_000 - candidate.defaultSizePx
        else candidate.defaultSizePx
      }
    for (tier in preferred) {
      val key = MemoryCache.Key("$norm#${tier.suffix}")
      if (memCache[key] != null) return key
    }
    return null
  }

  fun request(
    context: Context,
    rawUrl: String?,
    sizePx: Int,
    widthPx: Int = sizePx,
    heightPx: Int = sizePx,
    tier: Tier = tierForSize(maxOf(widthPx, heightPx)),
    allowHardware: Boolean? = null,
    crossfade: Boolean = false,
  ): ImageRequest? {
    if (rawUrl.isNullOrBlank()) return null
    val memKey = memoryKey(rawUrl, tier)
    val placeholderKey = bestCachedPlaceholderKey(context, rawUrl, tier)
    return ImageRequest.Builder(context)
      .data(rawUrl)
      .size(widthPx, heightPx)
      .apply {
        if (memKey != null) memoryCacheKey(memKey)
        if (placeholderKey != null) placeholderMemoryCacheKey(placeholderKey)
        if (allowHardware != null) allowHardware(allowHardware)
      }
      .memoryCachePolicy(CachePolicy.ENABLED)
      .diskCachePolicy(CachePolicy.ENABLED)
      .networkCachePolicy(CachePolicy.ENABLED)
      .crossfade(crossfade)
      .build()
  }
}
