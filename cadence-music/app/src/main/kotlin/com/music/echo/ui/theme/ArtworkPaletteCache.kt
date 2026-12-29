package echo.music.iad1tya.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import echo.music.iad1tya.utils.DevicePerformanceGovernor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shared LRU cache for artwork dominant colors & top luminance.
 * Ensures each song/album artwork is decoded ONCE (at 96x96) instead of 3x across
 * MainActivity, MiniPlayer, Player, AlbumScreen, and Lyrics.
 */
object ArtworkPaletteCache {
  data class Entry(
    val dominantColor: Color,
    val vibrantColor: Color,
    val darkMutedColor: Color,
    val topLuminance: Float,
    val palette: Palette,
  )

  private val cache = LruCache<String, Entry>(40)

  init {
    DevicePerformanceGovernor.registerTrimListener { cache.evictAll() }
  }

  fun clear() {
    cache.evictAll()
  }

  /**
   * Clamps any extracted cover color to a muted dark tint safe behind white text (WCAG >= 4.5:1)
   * so bright white, neon yellow, or washed-out album covers never blind the UI or kill contrast.
   */
  fun clampDarkTint(raw: Color, maxSaturation: Float = 0.36f, minValue: Float = 0.16f, maxValue: Float = 0.28f): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
      android.graphics.Color.argb(
        255,
        (raw.red * 255f).toInt().coerceIn(0, 255),
        (raw.green * 255f).toInt().coerceIn(0, 255),
        (raw.blue * 255f).toInt().coerceIn(0, 255),
      ),
      hsv,
    )
    hsv[1] = minOf(hsv[1], maxSaturation)
    hsv[2] = hsv[2].coerceIn(minValue, maxValue)
    return Color(android.graphics.Color.HSVToColor(hsv))
  }

  fun getCached(url: String?): Entry? =
    echo.music.iad1tya.utils.ArtworkCacheKey.canonical(url)?.let { cache.get(it) }

  suspend fun getOrExtract(
    context: Context,
    url: String?,
    fallbackColor: Color = Color(0xFF181818),
  ): Entry? {
    val normKey = echo.music.iad1tya.utils.ArtworkCacheKey.canonical(url) ?: return null
    cache.get(normKey)?.let { return it }

    return withContext(Dispatchers.IO) {
      try {
        val request =
          echo.music.iad1tya.utils.ArtworkCacheKey.request(
            context = context,
            rawUrl = url,
            sizePx = 96,
            tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.BLUR,
            allowHardware = false,
          ) ?: return@withContext null
        val bitmap = context.imageLoader.execute(request).image?.toBitmap() ?: return@withContext null
        val entry = extractFromBitmap(bitmap, fallbackColor)
        cache.put(normKey, entry)
        entry
      } catch (_: Exception) {
        null
      }
    }
  }

  private fun extractFromBitmap(bitmap: Bitmap, fallbackColor: Color): Entry {
    val palette =
      Palette.from(bitmap)
        .maximumColorCount(8)
        .resizeBitmapArea(96 * 96)
        .generate()
    val fallbackInt =
      android.graphics.Color.argb(
        (fallbackColor.alpha * 255).toInt(),
        (fallbackColor.red * 255).toInt(),
        (fallbackColor.green * 255).toInt(),
        (fallbackColor.blue * 255).toInt(),
      )
    val dominant = Color(palette.getDominantColor(fallbackInt))
    val vibrant = Color(palette.getVibrantColor(palette.getDominantColor(fallbackInt)))
    val darkMuted = Color(palette.getDarkMutedColor(fallbackInt))

    // Sample top 20% rows for status-bar luminance contrast (zero extra bitmap decode!)
    val w = bitmap.width
    val h = (bitmap.height / 5).coerceAtLeast(1)
    var totalLum = 0.0
    var count = 0
    val stepX = (w / 12).coerceAtLeast(1)
    val stepY = (h / 4).coerceAtLeast(1)
    var y = 0
    while (y < h) {
      var x = 0
      while (x < w) {
        val p = bitmap.getPixel(x, y)
        val r = srgbToLinear(android.graphics.Color.red(p) / 255.0)
        val g = srgbToLinear(android.graphics.Color.green(p) / 255.0)
        val b = srgbToLinear(android.graphics.Color.blue(p) / 255.0)
        totalLum += 0.2126 * r + 0.7152 * g + 0.0722 * b
        count++
        x += stepX
      }
      y += stepY
    }
    val topLum = if (count > 0) (totalLum / count).toFloat() else 0f
    return Entry(
      dominantColor = dominant,
      vibrantColor = vibrant,
      darkMutedColor = darkMuted,
      topLuminance = topLum,
      palette = palette,
    )
  }

  private fun srgbToLinear(channel: Double): Double =
    if (channel <= 0.04045) channel / 12.92
    else Math.pow((channel + 0.055) / 1.055, 2.4)
}
