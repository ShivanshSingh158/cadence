package echo.music.iad1tya.ui.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Crisp Spotify-parity side-panel toggle glyph ([|>] / [|<]) matching Screenshots 1, 4 & 5.
 * Zero extra drawable assets required.
 */
@Composable
fun SpotifySplitToggleIcon(
  isPanelOpen: Boolean,
  tint: Color = Color.White,
  size: Dp = 20.dp,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier.size(size)) {
    val strokePx = (size.toPx() * 0.085f).coerceAtLeast(1.4f)
    val pad = strokePx
    val w = this.size.width - pad * 2f
    val h = this.size.height - pad * 2f
    val corner = h * 0.16f

    // Outer rounded frame
    drawRoundRect(
      color = tint,
      topLeft = Offset(pad, pad),
      size = Size(w, h),
      cornerRadius = CornerRadius(corner, corner),
      style = Stroke(width = strokePx),
    )

    // Vertical divider (~42% from right)
    val divX = pad + w * 0.56f
    drawLine(
      color = tint,
      start = Offset(divX, pad),
      end = Offset(divX, pad + h),
      strokeWidth = strokePx,
    )

    // Small directional triangle on the left side pointing toward/away from panel
    val cy = pad + h * 0.5f
    val triH = h * 0.24f
    val triW = w * 0.19f
    val cx = pad + w * 0.28f
    val path =
      Path().apply {
        if (isPanelOpen) {
          // Point left (<) to expand back to fullscreen
          moveTo(cx + triW * 0.45f, cy - triH)
          lineTo(cx - triW * 0.55f, cy)
          lineTo(cx + triW * 0.45f, cy + triH)
          close()
        } else {
          // Point right (>) to dock into right split panel
          moveTo(cx - triW * 0.45f, cy - triH)
          lineTo(cx + triW * 0.55f, cy)
          lineTo(cx - triW * 0.45f, cy + triH)
          close()
        }
      }
    drawPath(path = path, color = tint)
  }
}
