package echo.music.iad1tya.ui.island

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.DisplayCutout
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class IslandUserAdjustments(
  val anchorMode: String = "auto", // "auto" | "center"
  val topOffsetDp: Float = 0f,
  val horizontalOffsetDp: Float = 0f,
  val widthScale: Float = 1.0f,
)

data class IslandGeometry(
  val screenWidthPx: Int,
  val screenHeightPx: Int,
  val statusBarHeightPx: Int,
  val compactWidthPx: Int,
  val compactHeightPx: Int,
  val compactLeftPx: Int,
  val compactTopPx: Int,
  val expandedWidthPx: Int,
  val expandedHeightPx: Int,
  val expandedLeftPx: Int,
  val expandedTopPx: Int,
  val cutoutGapWidthPx: Int,
  val isLandscape: Boolean,
  val hasCutout: Boolean,
)

/**
 * Resolves exact pixel coordinates for the Dynamic Island compact pill and expanded card across
 * centered, left-offset, right-offset, wide-pill, teardrop, and zero-cutout displays (API 26–37).
 */
object CutoutGeometryResolver {

  fun resolve(
    context: Context,
    windowManager: WindowManager,
    adjustments: IslandUserAdjustments,
  ): IslandGeometry {
    val metrics = context.resources.displayMetrics
    val density = metrics.density.coerceAtLeast(1f)
    fun dp(v: Float): Int = (v * density).roundToInt()

    val (screenW, screenH, cutout) = readWindowMetricsAndCutout(windowManager, metrics.widthPixels, metrics.heightPixels)
    val isLandscape = screenW > screenH
    val statusBarHeight = readStatusBarHeightPx(context, dp(32f))

    val topCutoutRect = findTopCutoutRect(cutout, statusBarHeight)
    val hasCutout = topCutoutRect != null

    val cutoutW = topCutoutRect?.width() ?: 0
    val cutoutH = topCutoutRect?.height() ?: 0
    val cutoutCenterX = topCutoutRect?.centerX() ?: (screenW / 2)

    val safeMarginPx = dp(8f)
    val widthScale = adjustments.widthScale.coerceIn(0.80f, 1.25f)

    // Compact height wraps the cutout vertically with slight breathing room (never too fat).
    val compactH =
      if (hasCutout && cutoutH > 0) {
        (cutoutH + dp(6f)).coerceIn(dp(30f), dp(46f))
      } else {
        dp(34f)
      }

    // Center gap lets a centered punch-hole sit cleanly between artwork and waveform.
    val isCenteredCutout = !hasCutout || abs(cutoutCenterX - (screenW / 2)) <= screenW * 0.09f
    val cutoutGap =
      if (hasCutout && isCenteredCutout) {
        max(cutoutW + dp(12f), dp(30f))
      } else {
        dp(14f)
      }

    // Compact width keeps left clock and right battery/signal visible.
    val rawCompactW =
      if (hasCutout && isCenteredCutout) {
        max(cutoutGap + 2 * dp(46f), dp(148f))
      } else {
        dp(144f)
      }
    val maxCompactW = (screenW * 0.56f).roundToInt()
    val compactW = (rawCompactW * widthScale).roundToInt().coerceIn(dp(116f), maxCompactW)

    // Horizontal anchor: follow cutout unless user forced center mode.
    val baseAnchorX =
      when {
        adjustments.anchorMode == "center" -> screenW / 2
        hasCutout -> cutoutCenterX
        else -> screenW / 2
      }
    val hOffsetPx = dp(adjustments.horizontalOffsetDp.coerceIn(-40f, 40f))
    val desiredLeft = baseAnchorX - (compactW / 2) + hOffsetPx
    val compactLeft = desiredLeft.coerceIn(safeMarginPx, max(safeMarginPx, screenW - compactW - safeMarginPx))

    // Vertical anchor: centered on cutout or status bar.
    val baseTop =
      if (hasCutout && topCutoutRect != null) {
        (topCutoutRect.centerY() - (compactH / 2)).coerceAtLeast(dp(2f))
      } else {
        ((statusBarHeight - compactH) / 2).coerceAtLeast(dp(4f))
      }
    val vOffsetPx = dp(adjustments.topOffsetDp.coerceIn(-16f, 24f))
    val compactTop = (baseTop + vOffsetPx).coerceAtLeast(0)

    // Expanded card: clean Spotify / Fluid Cloud proportions, always horizontally centered.
    val expandedW = min(screenW - dp(24f), dp(384f))
    val fontScale = context.resources.configuration.fontScale.coerceIn(0.85f, 1.35f)
    val expandedH = (dp(156f) * (0.85f + 0.15f * fontScale)).roundToInt()
    val expandedLeft = ((screenW - expandedW) / 2).coerceAtLeast(dp(12f))
    val expandedTop = max(dp(8f), compactTop)

    return IslandGeometry(
      screenWidthPx = screenW,
      screenHeightPx = screenH,
      statusBarHeightPx = statusBarHeight,
      compactWidthPx = compactW,
      compactHeightPx = compactH,
      compactLeftPx = compactLeft,
      compactTopPx = compactTop,
      expandedWidthPx = expandedW,
      expandedHeightPx = expandedH,
      expandedLeftPx = expandedLeft,
      expandedTopPx = expandedTop,
      cutoutGapWidthPx = cutoutGap,
      isLandscape = isLandscape,
      hasCutout = hasCutout,
    )
  }

  private fun readWindowMetricsAndCutout(
    windowManager: WindowManager,
    fallbackW: Int,
    fallbackH: Int,
  ): Triple<Int, Int, DisplayCutout?> {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val wmMetrics = windowManager.currentWindowMetrics
      val bounds = wmMetrics.bounds
      val cutout = wmMetrics.windowInsets.displayCutout
      Triple(bounds.width().coerceAtLeast(fallbackW), bounds.height().coerceAtLeast(fallbackH), cutout)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      @Suppress("DEPRECATION")
      val display = windowManager.defaultDisplay
      @Suppress("DEPRECATION")
      val cutout = display?.cutout
      Triple(fallbackW, fallbackH, cutout)
    } else {
      Triple(fallbackW, fallbackH, null)
    }
  }

  private fun findTopCutoutRect(cutout: DisplayCutout?, statusBarHeightPx: Int): Rect? {
    if (cutout == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
    val topRect = cutout.boundingRectTop
    if (!topRect.isEmpty) return topRect
    return cutout.boundingRects.firstOrNull { !it.isEmpty && it.top <= statusBarHeightPx }
  }

  private fun readStatusBarHeightPx(context: Context, fallbackPx: Int): Int {
    val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
    return if (resId > 0) context.resources.getDimensionPixelSize(resId).coerceAtLeast(fallbackPx / 2) else fallbackPx
  }
}
