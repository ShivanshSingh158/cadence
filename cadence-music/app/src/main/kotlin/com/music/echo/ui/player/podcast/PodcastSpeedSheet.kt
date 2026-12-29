@file:OptIn(ExperimentalMaterial3Api::class)

package echo.music.iad1tya.ui.player.podcast

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val SPEED_PRESETS = listOf(1f, 1.25f, 1.5f, 1.75f, 2f, 3f)
private const val TICK_SPACING_DP = 18f

/**
 * Spotify-exact Podcast Speed bottom sheet:
 * - Smooth horizontal tick ruler from 0.5× to 3.0× in exact 0.05× increments (50 steps).
 * - Drag, tap-to-jump, or tap quick presets [1, 1.25, 1.5, 1.75, 2, 3] to smoothly glide the ruler.
 * - Subtle haptic tick on every 0.05× notch crossed.
 */
@Composable
fun PodcastSpeedSheet(
  currentSpeed: Float,
  onSpeedChange: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val haptic = com.music.echo.utils.LocalHapticHelper.current
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()
  val accentColor = androidx.compose.material3.MaterialTheme.colorScheme.primary
  val onSurface = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary
  val presetBg = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated
  val dividerColor = echo.music.iad1tya.ui.theme.CadenceTokens.hairline

  val tickSpacingPx = with(density) { TICK_SPACING_DP.dp.toPx() }
  val totalSteps = ((MAX_PLAYBACK_SPEED - MIN_PLAYBACK_SPEED) / PLAYBACK_SPEED_STEP).roundToInt()
  val speedAnim = remember { Animatable(snapSpeedToStep(currentSpeed)) }
  var lastHapticStep by remember {
    mutableIntStateOf(((snapSpeedToStep(currentSpeed) - MIN_PLAYBACK_SPEED) / PLAYBACK_SPEED_STEP).roundToInt())
  }
  var displayedSpeed by remember { mutableFloatStateOf(snapSpeedToStep(currentSpeed)) }

  // Keep synced if external speed updates
  LaunchedEffect(currentSpeed) {
    val target = snapSpeedToStep(currentSpeed)
    if (abs(target - speedAnim.value) > 0.001f && !speedAnim.isRunning) {
      speedAnim.snapTo(target)
      displayedSpeed = target
      lastHapticStep = ((target - MIN_PLAYBACK_SPEED) / PLAYBACK_SPEED_STEP).roundToInt()
    }
  }

  fun notifyIfStepChanged(rawValue: Float) {
    val clamped = rawValue.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
    val stepIndex = ((clamped - MIN_PLAYBACK_SPEED) / PLAYBACK_SPEED_STEP).roundToInt().coerceIn(0, totalSteps)
    val snapped = (MIN_PLAYBACK_SPEED + stepIndex * PLAYBACK_SPEED_STEP).coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
    displayedSpeed = snapped
    if (stepIndex != lastHapticStep) {
      lastHapticStep = stepIndex
      haptic.performHaptic(com.music.echo.utils.HapticType.SLIDER_TICK)
      onSpeedChange(snapped)
    }
  }

  fun animateToSpeed(target: Float) {
    val snapped = snapSpeedToStep(target)
    onSpeedChange(snapped)
    displayedSpeed = snapped
    lastHapticStep = ((snapped - MIN_PLAYBACK_SPEED) / PLAYBACK_SPEED_STEP).roundToInt()
    haptic.performHaptic(com.music.echo.utils.HapticType.SLIDER_TICK)
    scope.launch {
      speedAnim.animateTo(
        targetValue = snapped,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
      )
    }
  }

  val draggableState = rememberDraggableState { deltaPx ->
    val deltaSpeed = -(deltaPx / tickSpacingPx) * PLAYBACK_SPEED_STEP
    val next = (speedAnim.value + deltaSpeed).coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
    scope.launch { speedAnim.snapTo(next) }
    notifyIfStepChanged(next)
  }

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
    ) {
      Text(
        text = "Speed",
        color = onSurface,
        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 14.dp),
      )

      HorizontalDivider(color = dividerColor, thickness = 0.75.dp)

      Spacer(Modifier.height(22.dp))

      // Big green numeric readout (e.g. 1.0×, 0.5×, 3.0×)
      Text(
        text = formatPlaybackSpeed(displayedSpeed),
        color = accentColor,
        fontSize = 40.sp,
        fontWeight = FontWeight.Bold,
        style = androidx.compose.material3.MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
        textAlign = TextAlign.Center,
      )

      Spacer(Modifier.height(8.dp))

      // Downward green pointer triangle
      Canvas(modifier = Modifier.size(width = 16.dp, height = 9.dp)) {
        val path =
          Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width / 2f, size.height)
            close()
          }
        drawPath(path, color = accentColor)
      }

      Spacer(Modifier.height(10.dp))

      // Smooth horizontal tick ruler (0.5× – 3.0×, step 0.05×)
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(74.dp)
            .draggable(
              state = draggableState,
              orientation = Orientation.Horizontal,
              onDragStopped = { velocityPx ->
                val inertiaSteps = (-velocityPx / tickSpacingPx) * 0.08f
                val targetRaw = (speedAnim.value + inertiaSteps * PLAYBACK_SPEED_STEP)
                  .coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
                val snapped = snapSpeedToStep(targetRaw)
                onSpeedChange(snapped)
                displayedSpeed = snapped
                lastHapticStep = ((snapped - MIN_PLAYBACK_SPEED) / PLAYBACK_SPEED_STEP).roundToInt()
                scope.launch {
                  speedAnim.animateTo(
                    targetValue = snapped,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                  )
                }
              },
            )
            .pointerInput(tickSpacingPx) {
              detectTapGestures { offset ->
                val centerX = size.width / 2f
                val deltaSteps = (offset.x - centerX) / tickSpacingPx
                animateToSpeed(speedAnim.value + deltaSteps * PLAYBACK_SPEED_STEP)
              }
            },
      ) {
        val rulerValue = speedAnim.value
        val activeLabelStyle =
          TextStyle(
            color = onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = "tnum",
          )
        val dimLabelStyle =
          TextStyle(
            color = onSurface.copy(alpha = 0.40f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            fontFeatureSettings = "tnum",
          )

        Canvas(modifier = Modifier.fillMaxWidth().height(74.dp)) {
          val centerX = size.width / 2f
          val currentStepFloat = (rulerValue - MIN_PLAYBACK_SPEED) / PLAYBACK_SPEED_STEP
          val nearestStep = currentStepFloat.roundToInt().coerceIn(0, totalSteps)
          val topY = 4.dp.toPx()

          for (step in 0..totalSteps) {
            val x = centerX + (step - currentStepFloat) * tickSpacingPx
            if (x < -40f || x > size.width + 40f) continue

            val distFromCenter = abs(x - centerX) / (size.width / 2f)
            val edgeAlpha = (1f - (distFromCenter - 0.55f).coerceAtLeast(0f) / 0.45f).coerceIn(0.18f, 1f)
            val isActive = step == nearestStep
            val isMajor = step % 10 == 0 // Every 0.5× (0.5, 1.0, 1.5, 2.0, 2.5, 3.0)
            val isMedium = step % 2 == 0 // Every 0.1×

            val tickHeight =
              when {
                isMajor -> 38.dp.toPx()
                isMedium -> 26.dp.toPx()
                else -> 16.dp.toPx()
              }
            val tickTop =
              when {
                isMajor -> topY
                isMedium -> topY + 6.dp.toPx()
                else -> topY + 11.dp.toPx()
              }
            val strokeWidth = if (isActive || isMajor) 2.2.dp.toPx() else 1.5.dp.toPx()
            val color =
              when {
                isActive -> accentColor
                isMajor -> onSurface.copy(alpha = 0.68f * edgeAlpha)
                isMedium -> onSurface.copy(alpha = 0.85f * edgeAlpha)
                else -> onSurface.copy(alpha = 0.35f * edgeAlpha)
              }

            drawLine(
              color = color,
              start = Offset(x, tickTop),
              end = Offset(x, tickTop + tickHeight),
              strokeWidth = strokeWidth,
              cap = StrokeCap.Round,
            )

            if (isMajor) {
              val value = MIN_PLAYBACK_SPEED + step * PLAYBACK_SPEED_STEP
              val label = String.format(java.util.Locale.US, "%.1f", value)
              val measured =
                textMeasurer.measure(
                  text = label,
                  style = if (isActive) activeLabelStyle else dimLabelStyle,
                )
              drawText(
                textLayoutResult = measured,
                topLeft = Offset(x - measured.size.width / 2f, topY + 46.dp.toPx()),
              )
            }
          }
        }
      }

      Spacer(Modifier.height(22.dp))

      // 6 circular quick-preset buttons: [1, 1.25, 1.5, 1.75, 2, 3] — horizontally scrollable on narrow split panes (<394dp)
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
      ) {
        SPEED_PRESETS.forEach { preset ->
          val selected = abs(displayedSpeed - preset) < 0.025f
          val label =
            if (preset % 1f == 0f) preset.toInt().toString()
            else String.format(java.util.Locale.US, "%s", if (preset == 1.25f) "1.25" else if (preset == 1.75f) "1.75" else "1.5")
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(52.dp)
                .clip(CircleShape)
                .background(if (selected) accentColor.copy(alpha = 0.18f) else presetBg)
                .border(
                  width = if (selected) 1.5.dp else 0.dp,
                  color = if (selected) accentColor else Color.Transparent,
                  shape = CircleShape,
                )
                .clickable { animateToSpeed(preset) },
          ) {
            Text(
              text = label,
              color = if (selected) accentColor else onSurface,
              style =
                androidx.compose.material3.MaterialTheme.typography.labelLarge.copy(
                  fontSize = if (label.length >= 4) 13.5.sp else 15.sp,
                  fontWeight = FontWeight.Bold,
                  fontFeatureSettings = "tnum",
                ),
            )
          }
        }
      }
    }
  }
}
