package echo.music.iad1tya.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.ui.player.cadenceSystemGestureExclusion
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSliderTrack(
  sliderState: SliderState,
  modifier: Modifier = Modifier,
  colors: SliderColors = SliderDefaults.colors(),
  trackHeight: Dp = 10.dp,
  thumbRadius: Dp = 0.dp,
  thumbColor: Color = Color.White,
  segmentBreakFractions: List<Float> = emptyList(),
  segmentGap: Dp = 2.dp,
  minSegmentSpacing: Dp = 18.dp,
) {
  if (androidx.compose.material3.MaterialTheme.isNothingTheme) {
    val tokens = androidx.compose.material3.MaterialTheme.nothing
    val valueRange = sliderState.valueRange
    val fraction =
      calcFraction(
        valueRange.start,
        valueRange.endInclusive,
        sliderState.value.coerceIn(valueRange.start, valueRange.endInclusive),
      )
    Canvas(modifier.fillMaxWidth().height(trackHeight.coerceAtLeast(14.dp))) {
      val cy = size.height / 2f
      val pad = 4.dp.toPx()
      val span = (size.width - pad * 2f).coerceAtLeast(1f)
      val tipX = pad + span * fraction
      val dots = 34
      for (i in 0 until dots) {
        val f = i.toFloat() / (dots - 1).toFloat()
        val x = pad + span * f
        val elapsed = f <= fraction
        drawCircle(
          color = if (elapsed) tokens.textPrimary else tokens.textMuted.copy(alpha = 0.5f),
          radius = if (elapsed) 1.8.dp.toPx() else 1.4.dp.toPx(),
          center = Offset(x, cy),
        )
      }
      drawCircle(
        color = NothingRed,
        radius = 5.dp.toPx(),
        center = Offset(tipX, cy),
      )
    }
    return
  }

  val inactiveTrackColor = colors.inactiveTrackColor
  val activeTrackColor = colors.activeTrackColor
  val inactiveTickColor = colors.inactiveTickColor
  val activeTickColor = colors.activeTickColor
  val valueRange = sliderState.valueRange
  val canvasHeight = maxOf(trackHeight, thumbRadius * 2f).coerceAtLeast(trackHeight)
  Canvas(modifier.fillMaxWidth().height(canvasHeight).cadenceSystemGestureExclusion()) {
    drawTrack(
      stepsToTickFractions(sliderState.steps),
      0f,
      calcFraction(
        valueRange.start,
        valueRange.endInclusive,
        sliderState.value.coerceIn(valueRange.start, valueRange.endInclusive),
      ),
      inactiveTrackColor,
      activeTrackColor,
      inactiveTickColor,
      activeTickColor,
      trackHeight,
      thumbRadius,
      thumbColor,
      segmentBreakFractions,
      segmentGap,
      minSegmentSpacing,
    )
  }
}

/**
 * Filters chapter break fractions so gaps stay cleanly spaced across any episode length
 * (prevents dense "black barcode" overlap on 4h+ episodes with dozens of chapters).
 */
internal fun filterSpacedChapterBreaks(
  rawFractions: List<Float>,
  trackWidthPx: Float,
  minSpacingPx: Float,
  edgeMarginPx: Float,
): List<Float> {
  if (rawFractions.isEmpty() || trackWidthPx <= 0f) return emptyList()
  val minFrac = (edgeMarginPx / trackWidthPx).coerceIn(0f, 0.45f)
  val maxFrac = 1f - minFrac
  val result = ArrayList<Float>(rawFractions.size)
  var lastX = -minSpacingPx
  for (frac in rawFractions.sorted()) {
    if (frac <= minFrac || frac >= maxFrac) continue
    val x = frac * trackWidthPx
    if (x - lastX >= minSpacingPx) {
      result.add(frac)
      lastX = x
    }
  }
  return result
}

private fun DrawScope.drawTrack(
  tickFractions: FloatArray,
  activeRangeStart: Float,
  activeRangeEnd: Float,
  inactiveTrackColor: Color,
  activeTrackColor: Color,
  inactiveTickColor: Color,
  activeTickColor: Color,
  trackHeight: Dp = 2.dp,
  thumbRadius: Dp = 0.dp,
  thumbColor: Color = Color.White,
  segmentBreakFractions: List<Float> = emptyList(),
  segmentGap: Dp = 2.dp,
  minSegmentSpacing: Dp = 18.dp,
) {
  val isRtl = layoutDirection == LayoutDirection.Rtl
  val sliderLeft = Offset(0f, center.y)
  val sliderRight = Offset(size.width, center.y)
  val sliderStart = if (isRtl) sliderRight else sliderLeft
  val sliderEnd = if (isRtl) sliderLeft else sliderRight
  val tickSize = 2.0.dp.toPx()
  val trackStrokeWidth = trackHeight.toPx()
  val sliderValueEnd =
    Offset(sliderStart.x + (sliderEnd.x - sliderStart.x) * activeRangeEnd, center.y)
  val sliderValueStart =
    Offset(sliderStart.x + (sliderEnd.x - sliderStart.x) * activeRangeStart, center.y)

  val visibleBreaks =
    if (segmentBreakFractions.isNotEmpty() && !isRtl) {
      filterSpacedChapterBreaks(
        rawFractions = segmentBreakFractions,
        trackWidthPx = size.width,
        minSpacingPx = minSegmentSpacing.toPx(),
        edgeMarginPx = 6.dp.toPx(),
      )
    } else {
      emptyList()
    }

  if (visibleBreaks.isEmpty()) {
    drawLine(inactiveTrackColor, sliderStart, sliderEnd, trackStrokeWidth, StrokeCap.Round)
    drawLine(activeTrackColor, sliderValueStart, sliderValueEnd, trackStrokeWidth, StrokeCap.Round)
  } else {
    // Spotify-style rounded segments with crisp transparent gaps strictly inside track height
    val gapPx = segmentGap.toPx()
    val halfGap = gapPx / 2f
    val cornerPx = trackStrokeWidth / 2f
    val topY = center.y - cornerPx
    val activeStartX = minOf(sliderValueStart.x, sliderValueEnd.x)
    val activeEndX = maxOf(sliderValueStart.x, sliderValueEnd.x)
    var segStart = 0f
    val boundaries = visibleBreaks.map { it * size.width } + size.width
    for ((idx, boundaryX) in boundaries.withIndex()) {
      val segEnd = if (idx == boundaries.lastIndex) size.width else (boundaryX - halfGap)
      val segW = (segEnd - segStart).coerceAtLeast(0f)
      if (segW > 0.5f) {
        val radius = CornerRadius(minOf(cornerPx, segW / 2f), cornerPx)
        drawRoundRect(
          color = inactiveTrackColor,
          topLeft = Offset(segStart, topY),
          size = Size(segW, trackStrokeWidth),
          cornerRadius = radius,
        )
        val clippedLeft = maxOf(segStart, activeStartX)
        val clippedRight = minOf(segEnd, activeEndX)
        if (clippedRight > clippedLeft) {
          clipRect(left = clippedLeft, top = topY - 1f, right = clippedRight, bottom = topY + trackStrokeWidth + 1f) {
            drawRoundRect(
              color = activeTrackColor,
              topLeft = Offset(segStart, topY),
              size = Size(segW, trackStrokeWidth),
              cornerRadius = radius,
            )
          }
        }
      }
      segStart = boundaryX + halfGap
    }
  }

  for (tick in tickFractions) {
    val outsideFraction = tick > activeRangeEnd || tick < activeRangeStart
    drawCircle(
      color = if (outsideFraction) inactiveTickColor else activeTickColor,
      center = Offset(lerp(sliderStart, sliderEnd, tick).x, center.y),
      radius = tickSize / 2f,
    )
  }
  if (thumbRadius > 0.dp) {
    drawCircle(
      color = thumbColor,
      radius = thumbRadius.toPx(),
      center = sliderValueEnd,
    )
  }
}

private fun stepsToTickFractions(steps: Int): FloatArray {
  return if (steps == 0) floatArrayOf() else FloatArray(steps + 2) { it.toFloat() / (steps + 1) }
}

private fun calcFraction(a: Float, b: Float, pos: Float) =
  (if (b - a == 0f) 0f else (pos - a) / (b - a)).coerceIn(0f, 1f)
