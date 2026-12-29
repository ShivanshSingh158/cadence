/*
 * Vendored from Kyant0/backdrop v2.0.0 (io.github.kyant0:backdrop)
 * https://github.com/Kyant0/backdrop — Copyright 2025 Kyant0, Apache License 2.0
 *
 * Vendored so the library ships as source with this app (binary AARs compiled
 * against older Compose broke at runtime) and to add a backdrop resolution
 * scale for cheaper effect rendering. KMP expect/actual declarations were
 * merged into this single Android source set. Package renamed accordingly.
 */
package echo.music.iad1tya.ui.component.backdrop.internal

import android.graphics.BlurMaskFilter
import android.util.LruCache
import androidx.compose.ui.graphics.Paint
import echo.music.iad1tya.ui.component.backdrop.RuntimeShader
import echo.music.iad1tya.ui.component.backdrop.asAndroidRuntimeShader
import kotlin.math.roundToInt

private val blurMaskFilterCache = LruCache<Int, BlurMaskFilter>(64)

internal fun Paint.blur(radius: Float) {
  val fw = this.asFrameworkPaint()
  if (radius <= 0f) {
    if (fw.maskFilter != null) fw.maskFilter = null
    return
  }
  val quantizedKey = (radius * 2f).roundToInt().coerceAtLeast(1)
  val cached =
    blurMaskFilterCache.get(quantizedKey)
      ?: BlurMaskFilter(quantizedKey / 2f, BlurMaskFilter.Blur.NORMAL).also {
        blurMaskFilterCache.put(quantizedKey, it)
      }
  if (fw.maskFilter !== cached) {
    fw.maskFilter = cached
  }
}

internal fun Paint.setRuntimeShader(runtimeShader: RuntimeShader?) {
  this.asFrameworkPaint().shader = runtimeShader?.asAndroidRuntimeShader()
}
