package echo.music.iad1tya.ui.player

import android.os.Build
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs

/**
 * Single source of truth for horizontal track-switch gesture decisions across MiniPlayer,
 * FloatingMiniPlayer, full-screen Player artwork/Canvas, Lyrics, Podcast covers, and Ambient mode.
 *
 * Uses measured container width in **dp**, **signed net displacement** `dxDp` (never accumulated
 * path length), **recent release velocity** `vxDpPerSec`, and **RTL-normalized deltas** so behavior
 * is identical across densities (1x–4x) and layout directions.
 */
object SwipeGesturePolicy {
  enum class Surface(
    val widthRatio: Float,
    val minDistDp: Float,
    val maxDistDp: Float,
    val minFastTravelDp: Float,
    val fastSpeedDpPerSec: Float,
  ) {
    DOCK(0.28f, 84f, 120f, 56f, 950f),
    MUSIC_COVER(0.30f, 88f, 136f, 64f, 1050f),
    LYRICS(0.34f, 96f, 152f, 72f, 1100f),
    PODCAST_COVER(0.36f, 104f, 160f, 80f, 1200f),
  }

  private const val CANCEL_REVERSE_SPEED_DP_PER_SEC = 400f
  const val AXIS_LOCK_MIN_DP = 12f
  const val AXIS_LOCK_RATIO = 1.5f
  const val MAX_RESISTANCE_DP = 12f
  const val RESISTANCE_DAMPING = 0.22f

  // Guard constants to prevent accidental skips when switching apps via Android bottom gestures
  const val DOCK_EDGE_EXCLUSION_DP = 24f
  const val DOCK_BOTTOM_EXCLUSION_DP = 10f
  const val DOCK_RESUME_COOLDOWN_MS = 350L
  const val MIN_DOCK_DRAG_DURATION_MS = 45L

  // Vertical dismiss / sheet handle constants (dp & dp/s — never raw px)
  const val DISMISS_THRESHOLD_DP = 28f
  const val DISMISS_FLING_DP_PER_SEC = 400f

  /** Converts physical screen delta into logical LTR delta (negative = NEXT, positive = PREVIOUS). */
  fun applyRtl(delta: Float, layoutDirection: LayoutDirection): Float =
    if (layoutDirection == LayoutDirection.Rtl) -delta else delta

  /** Returns false when a horizontal drag starts inside Android's edge back / bottom pill zones. */
  fun isEdgeExclusionHit(
    startX: Float,
    widthPx: Float,
    density: Float,
    edgeDp: Float = DOCK_EDGE_EXCLUSION_DP,
  ): Boolean {
    val edgePx = edgeDp * density
    return widthPx > edgePx * 2f && (startX < edgePx || startX > widthPx - edgePx)
  }

  /**
   * Returns false when a horizontal drag on a bottom dock/mini-player starts too close to Android's
   * back/app-switch gesture zones or immediately after the app returns from the background.
   */
  fun isDockGestureStartAllowed(
    startX: Float,
    startY: Float,
    widthPx: Float,
    heightPx: Float,
    density: Float,
    nowMs: Long,
    lastResumeMs: Long,
  ): Boolean {
    if (nowMs - lastResumeMs < DOCK_RESUME_COOLDOWN_MS) return false
    if (isEdgeExclusionHit(startX, widthPx, density)) return false
    val bottomPx = DOCK_BOTTOM_EXCLUSION_DP * density
    if (heightPx > bottomPx * 2f && startY > heightPx - bottomPx) return false
    return true
  }

  /** Piecewise-linear interpolation: 0 -> 1.25x, 0.73 -> 1.0x, 1.0 -> 0.85x */
  fun sensitivityMultiplier(sensitivity: Float): Float {
    val s = sensitivity.coerceIn(0f, 1f)
    return if (s <= 0.73f) {
      1.25f + (1.0f - 1.25f) * (s / 0.73f)
    } else {
      1.0f + (0.85f - 1.0f) * ((s - 0.73f) / (1.0f - 0.73f))
    }
  }

  /** Exact distance threshold (in px) matching [evaluate] so threshold haptics fire at the right spot. */
  fun distanceThresholdPx(
    surface: Surface,
    containerWidthPx: Float,
    density: Float,
    sensitivity: Float = 0.73f,
  ): Float {
    val widthDp = (containerWidthPx / density).coerceAtLeast(1f)
    val mult = sensitivityMultiplier(sensitivity)
    val distDp = (widthDp * surface.widthRatio).coerceIn(surface.minDistDp, surface.maxDistDp) * mult
    return distDp * density
  }

  /** Computes rubber-banded offset in logical LTR pixels (clamped to MAX_RESISTANCE_DP when blocked). */
  fun computeVisualOffsetPx(
    logicalTotalDx: Float,
    canPrevious: Boolean,
    canNext: Boolean,
    maxDragPx: Float,
    resistPx: Float,
  ): Pair<Float, Boolean> =
    when {
      logicalTotalDx < 0f && !canNext ->
        (logicalTotalDx * RESISTANCE_DAMPING).coerceAtLeast(-resistPx) to true
      logicalTotalDx > 0f && !canPrevious ->
        (logicalTotalDx * RESISTANCE_DAMPING).coerceAtMost(resistPx) to true
      else ->
        logicalTotalDx.coerceIn(-maxDragPx, maxDragPx) to false
    }

  enum class Decision {
    NONE,
    NEXT,
    PREVIOUS,
  }

  fun evaluate(
    surface: Surface,
    containerWidthDp: Dp,
    dxDp: Float,
    vxDpPerSec: Float,
    sensitivity: Float = 0.73f,
  ): Decision {
    val w = containerWidthDp.value.coerceAtLeast(1f)
    val mult = sensitivityMultiplier(sensitivity)

    val distThreshold = (w * surface.widthRatio).coerceIn(surface.minDistDp, surface.maxDistDp) * mult
    val fastTravelThreshold = (surface.minFastTravelDp * mult).coerceAtLeast(48f)
    val speedThreshold = surface.fastSpeedDpPerSec * mult

    val absDx = abs(dxDp)
    // Strong reverse release toward zero cancels the gesture
    val reversingHard =
      (dxDp > 0f && vxDpPerSec <= -CANCEL_REVERSE_SPEED_DP_PER_SEC) ||
        (dxDp < 0f && vxDpPerSec >= CANCEL_REVERSE_SPEED_DP_PER_SEC)
    if (reversingHard) return Decision.NONE

    val sameDirectionFast =
      (dxDp < 0f && vxDpPerSec <= -speedThreshold) ||
        (dxDp > 0f && vxDpPerSec >= speedThreshold)

    val accepted = absDx >= distThreshold || (absDx >= fastTravelThreshold && sameDirectionFast)
    if (!accepted) return Decision.NONE

    // Unified physical direction: left drag (negative dx) = NEXT, right drag (positive dx) = PREVIOUS
    return if (dxDp < 0f) Decision.NEXT else Decision.PREVIOUS
  }
}

/** Safe API 29+ system gesture exclusion strictly for narrow scrubbers / edge fast scrollers. */
fun Modifier.cadenceSystemGestureExclusion(): Modifier =
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) this.systemGestureExclusion() else this

/**
 * Unified horizontal track-switch gesture modifier shared by MiniPlayers, full-screen covers,
 * podcast covers, and lyrics title strips.
 *
 * Guarantees:
 * - 24 dp L/R edge exclusion (+ optional 10 dp bottom pill & 350 ms resume cooldown for docks)
 * - 12 dp / 1.5x axis lock so diagonal scrolling never triggers track skips
 * - RTL normalization (`left = NEXT`, `right = PREVIOUS` in logical LTR space)
 * - Rubber-band resistance (`MAX_RESISTANCE_DP`) when `canNext` / `canPrevious` is false
 * - Synchronous signed net displacement (never stale async `Animatable.value` reads)
 * - Exactly **one** subtle haptic tick at threshold crossing (zero double-buzz on release)
 */
@Composable
fun Modifier.horizontalTrackSwipe(
  surface: SwipeGesturePolicy.Surface,
  enabled: Boolean,
  sensitivity: Float,
  canNextProvider: () -> Boolean,
  canPreviousProvider: () -> Boolean,
  isDock: Boolean = false,
  lastResumeMs: Long = 0L,
  maxDragFraction: Float = 0.42f,
  onVisualOffsetChange: (physicalOffsetPx: Float) -> Unit = {},
  onSkipDecision: (SwipeGesturePolicy.Decision, containerWidthPx: Float) -> Unit,
  onCancelOrReset: () -> Unit = {},
  onThresholdCrossed: (Boolean) -> Unit = {},
): Modifier {
  val density = LocalDensity.current.density
  val layoutDirection = LocalLayoutDirection.current
  val haptics = com.music.echo.utils.LocalHapticHelper.current

  val latestCanNext = rememberUpdatedState(canNextProvider)
  val latestCanPrev = rememberUpdatedState(canPreviousProvider)
  val latestLastResumeMs = rememberUpdatedState(lastResumeMs)
  val latestOnOffset = rememberUpdatedState(onVisualOffsetChange)
  val latestOnDecision = rememberUpdatedState(onSkipDecision)
  val latestOnCancel = rememberUpdatedState(onCancelOrReset)
  val latestOnThreshold = rememberUpdatedState(onThresholdCrossed)

  if (!enabled) return this

  return this.pointerInput(surface, enabled, sensitivity, isDock, layoutDirection, density) {
    val velocityTracker = VelocityTracker()
    val axisLockMinPx = SwipeGesturePolicy.AXIS_LOCK_MIN_DP * density
    val resistPx = SwipeGesturePolicy.MAX_RESISTANCE_DP * density

    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      val nowMs = System.currentTimeMillis()
      val widthPx = size.width.toFloat().coerceAtLeast(1f)
      val heightPx = size.height.toFloat().coerceAtLeast(1f)
      val allowed =
        if (isDock) {
          SwipeGesturePolicy.isDockGestureStartAllowed(
            startX = down.position.x,
            startY = down.position.y,
            widthPx = widthPx,
            heightPx = heightPx,
            density = density,
            nowMs = nowMs,
            lastResumeMs = latestLastResumeMs.value,
          )
        } else {
          !SwipeGesturePolicy.isEdgeExclusionHit(down.position.x, widthPx, density)
        }
      if (!allowed) return@awaitEachGesture

      val dragStartMs = nowMs
      val pointerId = down.id
      velocityTracker.resetTracking()
      velocityTracker.addPosition(down.uptimeMillis, down.position)

      var totalLogicalDx = 0f
      var accumAbsX = 0f
      var accumAbsY = 0f
      var axisLockedHorizontal = false
      var aborted = false
      var crossedThreshold = false
      val maxDragPx = widthPx * maxDragFraction
      val thresholdPx =
        SwipeGesturePolicy.distanceThresholdPx(
          surface = surface,
          containerWidthPx = widthPx,
          density = density,
          sensitivity = sensitivity,
        )

      while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
        if (!change.pressed) {
          velocityTracker.addPosition(change.uptimeMillis, change.position)
          break
        }
        val delta = change.positionChange()
        if (delta.x == 0f && delta.y == 0f) continue
        velocityTracker.addPosition(change.uptimeMillis, change.position)

        if (!axisLockedHorizontal) {
          accumAbsX += abs(delta.x)
          accumAbsY += abs(delta.y)
          if (accumAbsX < axisLockMinPx && accumAbsY < axisLockMinPx) {
            continue
          }
          if (accumAbsX >= accumAbsY * SwipeGesturePolicy.AXIS_LOCK_RATIO) {
            axisLockedHorizontal = true
          } else {
            aborted = true
            break
          }
        }

        change.consume()
        val logicalStep = SwipeGesturePolicy.applyRtl(delta.x, layoutDirection)
        totalLogicalDx += logicalStep

        val canNext = latestCanNext.value()
        val canPrev = latestCanPrev.value()
        val (visualLogicalPx, resisting) =
          SwipeGesturePolicy.computeVisualOffsetPx(
            logicalTotalDx = totalLogicalDx,
            canPrevious = canPrev,
            canNext = canNext,
            maxDragPx = maxDragPx,
            resistPx = resistPx,
          )
        val visualPhysicalPx = SwipeGesturePolicy.applyRtl(visualLogicalPx, layoutDirection)
        latestOnOffset.value(visualPhysicalPx)

        val nowCrossed = !resisting && abs(totalLogicalDx) >= thresholdPx
        if (nowCrossed && !crossedThreshold) {
          haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
          latestOnThreshold.value(true)
        } else if (!nowCrossed && crossedThreshold) {
          latestOnThreshold.value(false)
        }
        crossedThreshold = nowCrossed
      }

      if (crossedThreshold) latestOnThreshold.value(false)
      if (aborted || !axisLockedHorizontal) {
        velocityTracker.resetTracking()
        latestOnCancel.value()
        return@awaitEachGesture
      }

      val dragDurationMs = System.currentTimeMillis() - dragStartMs
      val rawVxDpPerSec = velocityTracker.calculateVelocity().x / density
      val logicalVxDpPerSec = SwipeGesturePolicy.applyRtl(rawVxDpPerSec, layoutDirection)
      val dxDp = totalLogicalDx / density
      velocityTracker.resetTracking()

      val widthDp = (widthPx / density).dp
      val decision =
        if (isDock && dragDurationMs < SwipeGesturePolicy.MIN_DOCK_DRAG_DURATION_MS) {
          SwipeGesturePolicy.Decision.NONE
        } else {
          SwipeGesturePolicy.evaluate(
            surface = surface,
            containerWidthDp = widthDp,
            dxDp = dxDp,
            vxDpPerSec = logicalVxDpPerSec,
            sensitivity = sensitivity,
          )
        }

      val canExecute =
        when (decision) {
          SwipeGesturePolicy.Decision.NEXT -> latestCanNext.value()
          SwipeGesturePolicy.Decision.PREVIOUS -> latestCanPrev.value()
          SwipeGesturePolicy.Decision.NONE -> false
        }

      if (canExecute) {
        latestOnDecision.value(decision, widthPx)
      } else {
        latestOnCancel.value()
      }
    }
  }
}

/**
 * Tracks the last time the hosting lifecycle resumed, so bottom dock gestures can ignore
 * accidental drags that begin immediately while switching back from another app.
 */
@Composable
fun rememberLastResumeTimeMs(): MutableLongState {
  val lifecycleOwner = LocalLifecycleOwner.current
  val lastResumeMs = remember { mutableLongStateOf(0L) }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        lastResumeMs.longValue = System.currentTimeMillis()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }
  return lastResumeMs
}
