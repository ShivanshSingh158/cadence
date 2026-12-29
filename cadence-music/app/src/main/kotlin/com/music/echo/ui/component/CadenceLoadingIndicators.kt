package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.ui.theme.LocalReducedMotion
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.isNothingTheme
import kotlin.math.PI
import kotlin.math.sin

/**
 * Signature Cadence Soundwave loader matching the Bold Play-Wave identity.
 * Drawn directly in Canvas with zero recomposition per frame.
 *
 * - Theme-aware: follows MaterialTheme.colorScheme.primary (or NothingRed in Nothing OS).
 * - Reduced-motion aware: renders a calm static wave when LocalReducedMotion is enabled.
 * - Supports deterministic [progress] (0f..1f) for pull-to-refresh drag gestures.
 */
@Composable
fun CadenceSoundwaveLoader(
  modifier: Modifier = Modifier,
  barCount: Int = 5,
  barWidth: Dp = 3.5.dp,
  maxBarHeight: Dp = 24.dp,
  minBarHeight: Dp = 6.dp,
  spacing: Dp = 3.5.dp,
  color: Color =
    if (MaterialTheme.isNothingTheme) NothingRed else MaterialTheme.colorScheme.primary,
  isAnimating: Boolean = true,
  progress: Float? = null,
) {
  val budget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
  val shouldAnimate = isAnimating && progress == null && budget.animateSkeleton

  val phaseState =
    if (shouldAnimate) {
      val infiniteTransition = rememberInfiniteTransition(label = "cadence_soundwave")
      infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 920, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
        label = "cadence_soundwave_phase",
      )
    } else {
      null
    }

  val totalWidth = barWidth * barCount + spacing * (barCount - 1).coerceAtLeast(0)

  Canvas(modifier = modifier.width(totalWidth).height(maxBarHeight)) {
    val phase = phaseState?.value ?: 0f
    val barWidthPx = barWidth.toPx()
    val spacingPx = spacing.toPx()
    val maxPx = maxBarHeight.toPx()
    val minPx = minBarHeight.toPx().coerceAtMost(maxPx)
    val cornerPx = barWidthPx / 2f
    val centerY = size.height / 2f

    // Normalized static wave profile used for reduced-motion or initial rest frame.
    val centerIndex = (barCount - 1) / 2f
    val clampedProgress = progress?.coerceIn(0f, 1f)

    for (i in 0 until barCount) {
      val envelope =
        if (centerIndex > 0f) {
          val dist = kotlin.math.abs(i - centerIndex) / centerIndex
          (1f - dist * 0.42f).coerceIn(0.45f, 1f)
        } else {
          1f
        }

      val fraction =
        when {
          clampedProgress != null -> {
            // Smoothly grow bars outwards from center as the user pulls down.
            val stagger = if (centerIndex > 0f) (kotlin.math.abs(i - centerIndex) / centerIndex) * 0.22f else 0f
            val local = ((clampedProgress - stagger) / (1f - stagger)).coerceIn(0f, 1f)
            local * envelope
          }
          shouldAnimate -> {
            val offset = i * (2f * PI.toFloat() / barCount.coerceAtLeast(1))
            val wave = (sin(phase + offset) + 1f) / 2f
            (0.22f + wave * 0.78f) * envelope
          }
          else -> 0.55f * envelope
        }

      val barH = minPx + (maxPx - minPx) * fraction
      val x = i * (barWidthPx + spacingPx)
      val y = centerY - barH / 2f

      drawRoundRect(
        color = color,
        topLeft = Offset(x, y),
        size = Size(barWidthPx, barH),
        cornerRadius = CornerRadius(cornerPx, cornerPx),
      )
    }
  }
}

/**
 * Unified floating pill pull-to-refresh indicator featuring [CadenceSoundwaveLoader].
 * Drop-in replacement for PullToRefreshDefaults.Indicator and PullToRefreshDefaults.LoadingIndicator.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadencePullToRefreshIndicator(
  state: PullToRefreshState,
  isRefreshing: Boolean,
  modifier: Modifier = Modifier,
  maxDragOffset: Dp = 76.dp,
) {
  val density = LocalDensity.current
  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val distanceFraction = state.distanceFraction
  val isNothing = MaterialTheme.isNothingTheme
  val accentColor = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary

  // Fire a subtle single haptic tick when crossing the refresh threshold while dragging.
  var firedThresholdHaptic by remember { mutableStateOf(false) }
  LaunchedEffect(distanceFraction, isRefreshing) {
    if (!isRefreshing && distanceFraction >= 1f && !firedThresholdHaptic) {
      haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
      firedThresholdHaptic = true
    } else if (distanceFraction < 0.2f && !isRefreshing) {
      firedThresholdHaptic = false
    }
  }

  val visible = isRefreshing || distanceFraction > 0.02f
  if (!visible) return

  val maxOffsetPx = with(density) { maxDragOffset.toPx() }
  val hiddenOffsetPx = with(density) { (-48).dp.toPx() }

  Surface(
    shape = CircleShape,
    color =
      if (isNothing) MaterialTheme.colorScheme.surfaceContainerHigh
      else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
    shadowElevation = 6.dp,
    modifier =
      modifier
        .graphicsLayer {
          val clamped =
            if (isRefreshing) 0.92f
            else distanceFraction.coerceIn(0f, 1.35f)
          translationY =
            if (isRefreshing) maxOffsetPx * 0.85f
            else hiddenOffsetPx + (maxOffsetPx - hiddenOffsetPx) * clamped.coerceAtMost(1.25f)
          val alphaVal = if (isRefreshing) 1f else (distanceFraction * 2.2f).coerceIn(0f, 1f)
          alpha = alphaVal
          val scaleVal = if (isRefreshing) 1f else (0.78f + 0.22f * distanceFraction.coerceIn(0f, 1f))
          scaleX = scaleVal
          scaleY = scaleVal
        }
        .width(52.dp)
        .height(38.dp)
        .border(
          width = 0.75.dp,
          color =
            if (isNothing) accentColor.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
          shape = CircleShape,
        ),
  ) {
    Box(contentAlignment = Alignment.Center) {
      CadenceSoundwaveLoader(
        barCount = 4,
        barWidth = 3.dp,
        maxBarHeight = 18.dp,
        minBarHeight = 4.dp,
        spacing = 3.dp,
        color = accentColor,
        isAnimating = isRefreshing,
        progress = if (isRefreshing) null else distanceFraction.coerceIn(0f, 1f),
      )
    }
  }
}
