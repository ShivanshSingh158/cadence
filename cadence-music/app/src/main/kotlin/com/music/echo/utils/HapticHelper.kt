package com.music.echo.utils

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import echo.music.iad1tya.constants.EnableClickHapticsKey
import echo.music.iad1tya.constants.EnableHapticsKey
import echo.music.iad1tya.constants.EnableLongPressHapticsKey
import echo.music.iad1tya.constants.EnableScrollEdgeHapticsKey
import echo.music.iad1tya.constants.EnableSliderHapticsKey
import echo.music.iad1tya.constants.HapticIntensity
import echo.music.iad1tya.constants.HapticIntensityKey
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

enum class HapticType {
  CLICK,
  LONG_PRESS,
  SCROLL_EDGE,
  SLIDER_TICK,
}

class HapticHelper(
  private val context: Context?,
  private val view: View?,
  val masterEnabled: Boolean,
  val intensity: HapticIntensity,
  val clickEnabled: Boolean,
  val longPressEnabled: Boolean,
  val scrollEdgeEnabled: Boolean,
  val sliderEnabled: Boolean,
) {
  companion object {
    @Volatile private var cachedHasVibrator: Boolean? = null
  }

  private val vibrator: Vibrator? by lazy {
    val ctx = context ?: return@lazy null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val vibratorManager =
        ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      vibratorManager?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
  }

  private fun hasHardwareVibrator(): Boolean {
    cachedHasVibrator?.let { return it }
    if (context == null) return false
    val resolved = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)
    cachedHasVibrator = resolved
    return resolved
  }

  fun performHaptic(type: HapticType) {
    if (!masterEnabled) return

    val categoryEnabled =
      when (type) {
        HapticType.CLICK -> clickEnabled
        HapticType.LONG_PRESS -> longPressEnabled
        HapticType.SCROLL_EDGE -> scrollEdgeEnabled
        HapticType.SLIDER_TICK -> sliderEnabled
      }

    if (!categoryEnabled) return

    val (durationMs, baseAmplitude, feedbackConstant) =
      when (type) {
        HapticType.CLICK -> Triple(12L, 110, HapticFeedbackConstants.KEYBOARD_TAP)
        HapticType.LONG_PRESS -> Triple(35L, 200, HapticFeedbackConstants.LONG_PRESS)
        HapticType.SCROLL_EDGE -> Triple(18L, 140, HapticFeedbackConstants.CONFIRM)
        HapticType.SLIDER_TICK -> Triple(8L, 80, HapticFeedbackConstants.CLOCK_TICK)
      }

    val scaledAmplitude = (baseAmplitude * intensity.scaleFactor).toInt().coerceIn(1, 255)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasHardwareVibrator()) {
      try {
        vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, scaledAmplitude))
        return
      } catch (_: Exception) {
        // Fallback to View haptics if Vibrator fails
      }
    }

    view?.performHapticFeedback(feedbackConstant)
  }
}

val LocalHapticHelper =
  compositionLocalOf {
    HapticHelper(
      context = null,
      view = null,
      masterEnabled = false,
      intensity = HapticIntensity.MEDIUM,
      clickEnabled = false,
      longPressEnabled = false,
      scrollEdgeEnabled = false,
      sliderEnabled = false,
    )
  }

@Composable
fun rememberHapticHelper(): HapticHelper {
  val context = LocalContext.current
  val view = LocalView.current
  val (masterEnabled) = rememberPreference(EnableHapticsKey, defaultValue = true)
  val (intensityName) =
    rememberPreference(HapticIntensityKey, defaultValue = HapticIntensity.MEDIUM.name)
  val (clickEnabled) = rememberPreference(EnableClickHapticsKey, defaultValue = true)
  val (longPressEnabled) = rememberPreference(EnableLongPressHapticsKey, defaultValue = true)
  val (scrollEdgeEnabled) = rememberPreference(EnableScrollEdgeHapticsKey, defaultValue = true)
  val (sliderEnabled) = rememberPreference(EnableSliderHapticsKey, defaultValue = true)

  val intensity = remember(intensityName) { HapticIntensity.fromName(intensityName) }

  return remember(
    context,
    view,
    masterEnabled,
    intensity,
    clickEnabled,
    longPressEnabled,
    scrollEdgeEnabled,
    sliderEnabled,
  ) {
    HapticHelper(
      context = context,
      view = view,
      masterEnabled = masterEnabled,
      intensity = intensity,
      clickEnabled = clickEnabled,
      longPressEnabled = longPressEnabled,
      scrollEdgeEnabled = scrollEdgeEnabled,
      sliderEnabled = sliderEnabled,
    )
  }
}

private class HapticScrollEdgeElement(
  private val key: Any,
  private val isScrollInProgress: () -> Boolean,
  private val canScrollBackward: () -> Boolean,
  private val canScrollForward: () -> Boolean,
) : ModifierNodeElement<HapticScrollEdgeNode>() {
  override fun create(): HapticScrollEdgeNode =
    HapticScrollEdgeNode(
      key = key,
      isScrollInProgress = isScrollInProgress,
      canScrollBackward = canScrollBackward,
      canScrollForward = canScrollForward,
    )

  override fun update(node: HapticScrollEdgeNode) {
    node.update(
      newKey = key,
      newIsScrollInProgress = isScrollInProgress,
      newCanScrollBackward = canScrollBackward,
      newCanScrollForward = canScrollForward,
    )
  }

  override fun equals(other: Any?): Boolean =
    other is HapticScrollEdgeElement && other.key == key

  override fun hashCode(): Int = key.hashCode()

  override fun InspectorInfo.inspectableProperties() {
    name = "hapticScrollEdge"
    properties["key"] = key
  }
}

private class HapticScrollEdgeNode(
  private var key: Any,
  private var isScrollInProgress: () -> Boolean,
  private var canScrollBackward: () -> Boolean,
  private var canScrollForward: () -> Boolean,
) : Modifier.Node(), CompositionLocalConsumerModifierNode {
  private var observerJob: Job? = null

  override fun onAttach() {
    startObserving()
  }

  override fun onDetach() {
    observerJob?.cancel()
    observerJob = null
  }

  fun update(
    newKey: Any,
    newIsScrollInProgress: () -> Boolean,
    newCanScrollBackward: () -> Boolean,
    newCanScrollForward: () -> Boolean,
  ) {
    val keyChanged = newKey != key
    key = newKey
    isScrollInProgress = newIsScrollInProgress
    canScrollBackward = newCanScrollBackward
    canScrollForward = newCanScrollForward
    if (keyChanged && isAttached) {
      startObserving()
    }
  }

  private fun startObserving() {
    observerJob?.cancel()
    observerJob =
      coroutineScope.launch {
        var atTopEdge = false
        var atBottomEdge = false

        snapshotFlow {
          val isScrolling = isScrollInProgress()
          val top = isScrolling && !canScrollBackward()
          val bottom = isScrolling && !canScrollForward()
          Pair(top, bottom)
        }
          .distinctUntilChanged()
          .collect { (top, bottom) ->
            if (!isAttached) return@collect
            val helper = currentValueOf(LocalHapticHelper)
            val enabled = helper.masterEnabled && helper.scrollEdgeEnabled
            if (top && !atTopEdge) {
              if (enabled) helper.performHaptic(HapticType.SCROLL_EDGE)
              atTopEdge = true
            } else if (!top) {
              atTopEdge = false
            }

            if (bottom && !atBottomEdge) {
              if (enabled) helper.performHaptic(HapticType.SCROLL_EDGE)
              atBottomEdge = true
            } else if (!bottom) {
              atBottomEdge = false
            }
          }
      }
  }
}

private fun Modifier.hapticScrollEdgeInternal(
  key: Any,
  isScrollInProgress: () -> Boolean,
  canScrollBackward: () -> Boolean,
  canScrollForward: () -> Boolean,
): Modifier =
  this then
    HapticScrollEdgeElement(
      key = key,
      isScrollInProgress = isScrollInProgress,
      canScrollBackward = canScrollBackward,
      canScrollForward = canScrollForward,
    )

fun Modifier.hapticScrollEdge(lazyListState: LazyListState): Modifier =
  hapticScrollEdgeInternal(
    key = lazyListState,
    isScrollInProgress = { lazyListState.isScrollInProgress },
    canScrollBackward = { lazyListState.canScrollBackward },
    canScrollForward = { lazyListState.canScrollForward },
  )

fun Modifier.hapticScrollEdge(scrollState: ScrollState): Modifier =
  hapticScrollEdgeInternal(
    key = scrollState,
    isScrollInProgress = { scrollState.isScrollInProgress },
    canScrollBackward = { scrollState.canScrollBackward },
    canScrollForward = { scrollState.canScrollForward },
  )

fun Modifier.hapticScrollEdge(lazyGridState: LazyGridState): Modifier =
  hapticScrollEdgeInternal(
    key = lazyGridState,
    isScrollInProgress = { lazyGridState.isScrollInProgress },
    canScrollBackward = { lazyGridState.canScrollBackward },
    canScrollForward = { lazyGridState.canScrollForward },
  )
