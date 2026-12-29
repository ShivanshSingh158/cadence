package echo.music.iad1tya.ui.component

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.ui.theme.CadenceMotion
import echo.music.iad1tya.ui.theme.LocalIsPlayerSheetActive
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Dynamic top-rounded clip shape read in graphicsLayer (no recomposition during drag).
 */
private class DynamicTopRoundedShape(
  private val radiusProvider: () -> Dp,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val rPx = with(density) { radiusProvider().toPx() }.coerceAtLeast(0f)
    return Outline.Rounded(
      RoundRect(
        left = 0f,
        top = 0f,
        right = size.width,
        bottom = size.height,
        topLeftCornerRadius = CornerRadius(rPx, rPx),
        topRightCornerRadius = CornerRadius(rPx, rPx),
        bottomLeftCornerRadius = CornerRadius.Zero,
        bottomRightCornerRadius = CornerRadius.Zero,
      ),
    )
  }
}

@Composable
fun BottomSheet(
  state: BottomSheetState,
  modifier: Modifier = Modifier,
  background: @Composable (BoxScope.() -> Unit) = {},
  onDismiss: (() -> Unit)? = null,
  collapsedContent: @Composable BoxScope.() -> Unit,
  isExpandable: Boolean = true,
  content: @Composable BoxScope.() -> Unit,
) {
  val density = LocalDensity.current
  val velocityThresholdPx = remember(density) { with(density) { 420.dp.toPx() } }

  // Live predictive back preview progress (0f = normal, 1f = full edge swipe).
  val predictiveBackAnim = remember { Animatable(0f) }
  val backScope = rememberCoroutineScope()

  // Dynamic corner peel quantized to 1dp steps: 10dp (mini) -> 24dp (mid-drag) -> 0dp (fullscreen).
  val dynamicShape =
    remember {
      DynamicTopRoundedShape {
        val base = kotlin.math.round(CadenceMotion.sheetCornerRadiusDp(state.progress).value).dp
        val backCorner = kotlin.math.round(predictiveBackAnim.value * 20f).dp
        if (backCorner > base) backCorner else base
      }
    }

  // Defer inflating the heavy expanded player past the cold-start Home hydration window
  // (T+2.5s idle, or immediately on first drag/expand touch so interaction stays instant).
  var isContentWarm by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    if (!isContentWarm) {
      kotlinx.coroutines.delay(2_500L)
      isContentWarm = true
    }
  }
  LaunchedEffect(state.isCollapsed, state.isDragging) {
    if (!state.isCollapsed || state.isDragging) {
      isContentWarm = true
    }
  }

  val isSheetActive by remember(state) {
    derivedStateOf {
      state.progress > 0.005f || state.isDragging || state.isExpanded || predictiveBackAnim.value > 0.001f
    }
  }
  val isSheetSettled by remember(state) {
    derivedStateOf {
      state.isSettled && predictiveBackAnim.value <= 0.001f
    }
  }

  CompositionLocalProvider(
    LocalIsPlayerSheetActive provides isSheetActive,
    echo.music.iad1tya.ui.theme.LocalIsPlayerSheetSettled provides isSheetSettled,
  ) {
    // Scrim / backdrop layer (kept warm once pre-warmed; zero-cost alpha 0f when collapsed)
    if (isContentWarm || isSheetActive) {
      Box(
        modifier =
          modifier
            .graphicsLayer {
              val p = state.progress
              val bp = predictiveBackAnim.value
              alpha = (p * 1.15f).coerceIn(0f, 1f) * (1f - bp * 0.25f)
            }
            .drawWithContent {
              if (state.progress > 0.005f || state.isDragging || predictiveBackAnim.value > 0.001f) {
                drawContent()
              }
            }
            .fillMaxSize(),
        content = background,
      )
    }

    // Sheet body (single combined graphicsLayer; only clip while actively dragging/animating)
    Box(
      modifier =
        modifier
          .fillMaxSize()
          .graphicsLayer {
            val heightPx = if (size.height > 0f) size.height else state.expandedBound.toPx()
            val rawY = (heightPx - state.value.toPx()).coerceAtLeast(0f)
            val rubberOffset = state.rubberOffsetPx
            val bp = predictiveBackAnim.value
            val backTranslateY = bp * heightPx * 0.14f
            translationY = (rawY + rubberOffset + backTranslateY).coerceAtLeast(-heightPx * 0.06f)

            val backScale = 1f - bp * 0.045f
            scaleX = backScale
            scaleY = backScale

            val shouldClip =
              state.isDragging ||
                bp > 0.001f ||
                (state.progress > 0.005f && state.progress < 0.999f)
            if (shouldClip) {
              shape = dynamicShape
              clip = true
            } else {
              clip = false
            }
          }
          .pointerInput(state, isExpandable, velocityThresholdPx, density) {
            if (!isExpandable) return@pointerInput
            val velocityTracker = VelocityTracker()
            val bottomExcludePx = with(density) { echo.music.iad1tya.ui.player.SwipeGesturePolicy.DOCK_BOTTOM_EXCLUSION_DP.dp.toPx() }
            val lockMinPx = with(density) { echo.music.iad1tya.ui.player.SwipeGesturePolicy.AXIS_LOCK_MIN_DP.dp.toPx() }
            var ignoreDrag = false
            var axisLockedVertical = false
            var accumAbsX = 0f
            var accumAbsY = 0f

            detectVerticalDragGestures(
              onDragStart = { startOffset ->
                val h = size.height.toFloat()
                ignoreDrag = h > bottomExcludePx * 2f && startOffset.y > h - bottomExcludePx
                axisLockedVertical = false
                accumAbsX = 0f
                accumAbsY = 0f
                if (!ignoreDrag) {
                  velocityTracker.resetTracking()
                }
              },
              onVerticalDrag = { change, dragAmount ->
                if (ignoreDrag) return@detectVerticalDragGestures
                if (!axisLockedVertical) {
                  accumAbsX += abs(change.position.x - change.previousPosition.x)
                  accumAbsY += abs(dragAmount)
                  if (accumAbsX < lockMinPx && accumAbsY < lockMinPx) return@detectVerticalDragGestures
                  if (accumAbsY >= accumAbsX * echo.music.iad1tya.ui.player.SwipeGesturePolicy.AXIS_LOCK_RATIO) {
                    axisLockedVertical = true
                    state.cancelActiveAnimation()
                    state.isDragging = true
                  } else {
                    ignoreDrag = true
                    return@detectVerticalDragGestures
                  }
                }
                velocityTracker.addPointerInputChange(change)
                state.dispatchRawDelta(dragAmount)
              },
              onDragCancel = {
                val wasDragging = axisLockedVertical && !ignoreDrag
                ignoreDrag = false
                axisLockedVertical = false
                velocityTracker.resetTracking()
                if (wasDragging) {
                  state.isDragging = false
                  state.settleAfterCancel()
                }
              },
              onDragEnd = {
                val wasDragging = axisLockedVertical && !ignoreDrag
                ignoreDrag = false
                axisLockedVertical = false
                if (!wasDragging) {
                  velocityTracker.resetTracking()
                  return@detectVerticalDragGestures
                }
                state.isDragging = false
                val velocity = -velocityTracker.calculateVelocity().y
                velocityTracker.resetTracking()
                state.performFling(
                  velocityPxPerSec = velocity,
                  velocityThresholdPx = velocityThresholdPx,
                  onDismiss = onDismiss,
                )
              },
            )
          },
    ) {
      if (!state.isCollapsed && !state.isDismissed) {
        PredictiveBackHandler(enabled = true) { progressFlow ->
          try {
            progressFlow.collect { backEvent ->
              predictiveBackAnim.snapTo(backEvent.progress.coerceIn(0f, 1f))
            }
            // Hand off seamlessly from the current predictive-back visual drop (zero jump back to 0!).
            val bp = predictiveBackAnim.value
            val dropDp = (state.expandedBound * (bp * 0.14f))
            val startValue = (state.expandedBound - dropDp).coerceIn(state.collapsedBound, state.expandedBound)
            predictiveBackAnim.snapTo(0f)
            state.collapseFrom(startValue, initialVelocityPxPerSec = -with(density) { 360.dp.toPx() })
          } catch (_: CancellationException) {
            backScope.launch {
              predictiveBackAnim.animateTo(0f, CadenceMotion.sheetFloatSpring)
            }
          }
        }
      }

      if (isContentWarm || !state.isCollapsed) {
        BoxWithConstraints(
          modifier =
            Modifier.fillMaxSize()
              .graphicsLayer {
                val p = state.progress
                // Complementary handoff: pure alpha crossfade (no full-screen scale resampling)
                alpha = ((p - 0.10f) / 0.22f).coerceIn(0f, 1f)
              }
              .drawWithContent {
                if (state.progress > 0.005f || state.isDragging) drawContent()
              },
          content = content,
        )
      }

      if (!state.isExpanded && (onDismiss == null || !state.isDismissed)) {
        Box(
          modifier =
            Modifier.graphicsLayer {
                val p = state.progress
                // Keep dock readable at 0.00 -> 0.12, then crossfade cleanly out over 0.12 -> 0.34
                alpha = (1f - ((p - 0.12f) / 0.22f)).coerceIn(0f, 1f)
                translationY = -(p.coerceIn(0f, 0.30f) / 0.30f) * 10.dp.toPx()
                val s = 1f - (p.coerceIn(0f, 0.30f) / 0.30f) * 0.04f
                scaleX = s
                scaleY = s
              }
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { if (isExpandable) state.expandSoft() },
              )
              .fillMaxWidth()
              .height(state.collapsedBound),
          content = collapsedContent,
        )
      }
    }
  }
}

@Stable
class BottomSheetState(
  draggableState: DraggableState,
  private val coroutineScope: CoroutineScope,
  private val animatable: Animatable<Dp, AnimationVector1D>,
  private val density: Density,
  private val anchor: () -> Int,
  private val onAnchorChanged: (Int) -> Unit,
  initialDismissedBound: Dp,
  initialExpandedBound: Dp,
  initialCollapsedBound: Dp,
) : DraggableState by draggableState {
  var dismissedBound: Dp by mutableStateOf(initialDismissedBound)
    internal set

  var expandedBound: Dp by mutableStateOf(initialExpandedBound)
    internal set

  var collapsedBound: Dp by mutableStateOf(initialCollapsedBound)
    internal set

  var isDragging: Boolean by mutableStateOf(false)
    internal set

  /** Soft rubber-band offset in pixels when dragging beyond upper/lower bounds. */
  var rubberOffsetPx: Float by mutableFloatStateOf(0f)
    internal set

  val value by animatable.asState()

  val isDismissed by derivedStateOf { abs((value - dismissedBound).value) < 0.5f }

  /** Dismissed, or on its way there: [isDismissed] is only true once the animation is over. */
  val isDismissedOrDismissing: Boolean
    get() = isDismissed || anchor() == dismissedAnchor

  val isCollapsed by derivedStateOf { abs((value - collapsedBound).value) < 0.5f }

  val isExpanded by derivedStateOf { abs((value - expandedBound).value) < 0.5f }

  /** Clamped 0f (collapsed) .. 1f (expanded) sheet progress safe for alpha/scale interpolation. */
  val progress by derivedStateOf {
    val range = expandedBound - collapsedBound
    if (range <= 0.dp) 0f else (1f - (expandedBound - animatable.value) / range).coerceIn(0f, 1f)
  }

  /** True only when expanded and not actively dragging (safe boundary to mount heavy subtrees). */
  val isSettled by derivedStateOf { isExpanded && !isDragging && progress >= 0.99f }

  /** Optional scroll-top check supplied by the outer scrollable player container. */
  var isAtScrollTopProvider: () -> Boolean = { true }

  private var animationJob: kotlinx.coroutines.Job? = null
  private var lastFlingSettledAtMs: Long = 0L

  internal fun cancelActiveAnimation() {
    animationJob?.cancel()
    animationJob = null
  }

  private fun clearRubberBand() {
    rubberOffsetPx = 0f
  }

  private fun pxPerSecToDpPerSec(velocityPxPerSec: Float): Dp =
    with(density) { velocityPxPerSec.toDp() }

  fun collapse(
    animationSpec: AnimationSpec<Dp> = CadenceMotion.playerCloseSpring,
    initialVelocityPxPerSec: Float = 0f,
  ) {
    cancelActiveAnimation()
    onAnchorChanged(collapsedAnchor)
    clearRubberBand()
    val vDp = pxPerSecToDpPerSec(initialVelocityPxPerSec)
    animationJob = coroutineScope.launch { animatable.animateTo(collapsedBound, animationSpec, vDp) }
  }

  fun expand(
    animationSpec: AnimationSpec<Dp> = CadenceMotion.playerOpenSpring,
    initialVelocityPxPerSec: Float = 0f,
  ) {
    cancelActiveAnimation()
    onAnchorChanged(expandedAnchor)
    clearRubberBand()
    val target = animatable.upperBound ?: expandedBound
    val vDp = pxPerSecToDpPerSec(initialVelocityPxPerSec)
    animationJob = coroutineScope.launch { animatable.animateTo(target, animationSpec, vDp) }
  }

  fun collapseSoft() {
    collapse(CadenceMotion.playerCloseSpring)
  }

  /**
   * Smoothly hands off from a committed predictive-back gesture's visual offset straight into
   * the collapsed dock with zero jump back to the top.
   */
  fun collapseFrom(
    startValue: Dp,
    animationSpec: AnimationSpec<Dp> = CadenceMotion.playerCloseSpring,
    initialVelocityPxPerSec: Float = 0f,
  ) {
    cancelActiveAnimation()
    onAnchorChanged(collapsedAnchor)
    clearRubberBand()
    val vDp = pxPerSecToDpPerSec(initialVelocityPxPerSec)
    animationJob = coroutineScope.launch {
      animatable.snapTo(startValue.coerceIn(collapsedBound, expandedBound))
      animatable.animateTo(collapsedBound, animationSpec, vDp)
    }
  }

  fun expandSoft() {
    expand(CadenceMotion.playerOpenSpring)
  }

  fun dismiss(initialVelocityPxPerSec: Float = 0f) {
    cancelActiveAnimation()
    onAnchorChanged(dismissedAnchor)
    clearRubberBand()
    val target = animatable.lowerBound ?: dismissedBound
    val vDp = pxPerSecToDpPerSec(initialVelocityPxPerSec)
    animationJob = coroutineScope.launch { animatable.animateTo(target, CadenceMotion.playerCloseSpring, vDp) }
  }

  suspend fun dismissAndWait() {
    cancelActiveAnimation()
    onAnchorChanged(dismissedAnchor)
    clearRubberBand()
    val target = animatable.lowerBound ?: dismissedBound
    animatable.animateTo(target, CadenceMotion.playerCloseSpring)
  }

  fun snapTo(value: Dp) {
    cancelActiveAnimation()
    clearRubberBand()
    animationJob = coroutineScope.launch { animatable.snapTo(value) }
  }

  /** Settles cleanly on cancel: pulling down past 120dp from expanded always collapses. */
  fun settleAfterCancel() {
    clearRubberBand()
    val pulledDownDp = (expandedBound - value).coerceAtLeast(0.dp)
    val shouldCollapse =
      if (anchor() == expandedAnchor) {
        pulledDownDp >= 120.dp
      } else {
        progress < 0.5f
      }
    if (shouldCollapse) {
      collapse(CadenceMotion.playerCloseSpring)
    } else {
      expand(CadenceMotion.playerGestureSpring)
    }
  }

  fun performFling(
    velocity: Float,
    onDismiss: (() -> Unit)?,
  ) = performFling(
    velocityPxPerSec = velocity,
    velocityThresholdPx = with(density) { 420.dp.toPx() },
    onDismiss = onDismiss,
  )

  fun performFling(
    velocityPxPerSec: Float,
    velocityThresholdPx: Float,
    onDismiss: (() -> Unit)?,
  ) {
    val startAnchor = anchor()
    val pulledDownDp = (expandedBound - value).coerceAtLeast(0.dp)
    val pulledUpDp = (value - collapsedBound).coerceAtLeast(0.dp)
    lastFlingSettledAtMs = System.currentTimeMillis()
    when {
      velocityPxPerSec > velocityThresholdPx -> {
        expand(CadenceMotion.playerGestureSpring, initialVelocityPxPerSec = velocityPxPerSec)
      }
      velocityPxPerSec < -velocityThresholdPx -> {
        // Match osho-player: quick flick (>= 78dp down, or very fast flick anywhere) collapses smoothly.
        val veryFastFlick = velocityPxPerSec < -(velocityThresholdPx * 1.65f)
        if (startAnchor != expandedAnchor || pulledDownDp >= 78.dp || veryFastFlick) {
          collapse(CadenceMotion.playerCloseSpring, initialVelocityPxPerSec = velocityPxPerSec)
        } else {
          expand(CadenceMotion.playerGestureSpring, initialVelocityPxPerSec = velocityPxPerSec)
        }
      }
      else -> {
        // Match osho-player: 120dp slow pull collapses from expanded; 18% pull up expands from dock.
        val range = expandedBound - collapsedBound
        val shouldCollapse =
          if (startAnchor == expandedAnchor) {
            pulledDownDp >= 120.dp
          } else {
            pulledUpDp < (range * 0.18f)
          }
        if (shouldCollapse) {
          collapse(CadenceMotion.playerCloseSpring, initialVelocityPxPerSec = velocityPxPerSec)
        } else {
          expand(CadenceMotion.playerGestureSpring, initialVelocityPxPerSec = velocityPxPerSec)
        }
      }
    }
  }

  /**
   * Single memoized NestedScrollConnection (never re-allocated on recomposition!) with:
   * - Scroll-top guard (`isAtScrollTopProvider`) so downward drag never triggers while mid-scroll.
   * - Duplicate-fling guard so a second `available.y == 0f` callback can never override a collapse
   *   fling with `expand()`.
   */
  val preUpPostDownNestedScrollConnection: NestedScrollConnection =
    object : NestedScrollConnection {
      private var isTopReached = false
      private var handledDrag = false
      private var settledThisGesture = false

      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        settledThisGesture = false
        if (handledDrag && available.y < 0f && !isExpanded) {
          cancelActiveAnimation()
          isDragging = true
          dispatchRawDelta(available.y)
          return available
        }
        if (isExpanded && available.y < 0f) {
          isTopReached = false
        }
        return if (isTopReached && available.y < 0f) {
          cancelActiveAnimation()
          isDragging = true
          handledDrag = true
          dispatchRawDelta(available.y)
          available
        } else {
          Offset.Zero
        }
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
      ): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (!isAtScrollTopProvider()) {
          isTopReached = false
          return Offset.Zero
        }
        if (!isTopReached) {
          isTopReached = consumed.y == 0f && available.y > 0f
        }
        return if (isTopReached) {
          settledThisGesture = false
          cancelActiveAnimation()
          isDragging = true
          handledDrag = true
          dispatchRawDelta(available.y)
          available
        } else {
          Offset.Zero
        }
      }

      override suspend fun onPreFling(available: Velocity): Velocity {
        val recentlySettled = (System.currentTimeMillis() - lastFlingSettledAtMs) < 120L && abs(available.y) < 1f
        if (settledThisGesture || recentlySettled) {
          return Velocity.Zero
        }
        val shouldSettle = handledDrag || isTopReached
        return if (shouldSettle) {
          val velocity = -available.y
          handledDrag = false
          isDragging = false
          isTopReached = false
          settledThisGesture = true
          performFling(
            velocityPxPerSec = velocity,
            velocityThresholdPx = with(density) { 420.dp.toPx() },
            onDismiss = null,
          )
          if (anchor() != expandedAnchor) available else Velocity.Zero
        } else {
          Velocity.Zero
        }
      }

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val recentlySettled = (System.currentTimeMillis() - lastFlingSettledAtMs) < 120L && abs(available.y) < 1f
        val shouldSettle = !settledThisGesture && !recentlySettled && (handledDrag || isDragging)
        handledDrag = false
        isDragging = false
        isTopReached = false
        settledThisGesture = false
        if (shouldSettle) {
          performFling(
            velocityPxPerSec = -available.y,
            velocityThresholdPx = with(density) { 420.dp.toPx() },
            onDismiss = null,
          )
        }
        return Velocity.Zero
      }
    }
}

const val expandedAnchor = 2
const val collapsedAnchor = 1
const val dismissedAnchor = 0

@Composable
fun rememberBottomSheetState(
  dismissedBound: Dp,
  expandedBound: Dp,
  collapsedBound: Dp = dismissedBound,
  initialAnchor: Int = dismissedAnchor,
  collapsedBoundAnimationSpec: AnimationSpec<Dp> = CadenceMotion.boundsAdjustSpec,
): BottomSheetState {
  val density = LocalDensity.current
  val coroutineScope = rememberCoroutineScope()

  var previousAnchor by rememberSaveable { mutableIntStateOf(initialAnchor) }
  val animatable = remember { Animatable(0.dp, Dp.VectorConverter) }
  // Unbounded cumulative pixel queue: never drops fast-drag deltas during heavy Canvas/scrim frames!
  val dragChannel = remember { Channel<Float>(Channel.UNLIMITED) }

  val state =
    remember(coroutineScope, density) {
      animatable.updateBounds(dismissedBound.coerceAtMost(expandedBound), expandedBound)
      BottomSheetState(
        draggableState = DraggableState { delta -> dragChannel.trySend(delta) },
        anchor = { previousAnchor },
        onAnchorChanged = { previousAnchor = it },
        coroutineScope = coroutineScope,
        animatable = animatable,
        density = density,
        initialDismissedBound = dismissedBound,
        initialExpandedBound = expandedBound,
        initialCollapsedBound = collapsedBound,
      )
    }

  LaunchedEffect(dragChannel, density) {
    for (firstDelta in dragChannel) {
      var batchDeltaPx = firstDelta
      // Drain every queued delta atomically so zero pixels are ever lost and snapTo runs once per batch.
      while (true) {
        val nextQueued = dragChannel.tryReceive().getOrNull() ?: break
        batchDeltaPx += nextQueued
      }
      val deltaDp = with(density) { batchDeltaPx.toDp() }
      val next = animatable.value - deltaDp
      val upper = state.expandedBound
      val lower = state.dismissedBound
      when {
        next > upper -> {
          animatable.snapTo(upper)
          val extraPx = with(density) { (next - upper).toPx() }
          state.rubberOffsetPx = (-extraPx * 0.18f).coerceAtLeast(-with(density) { 28.dp.toPx() })
        }
        next < lower -> {
          animatable.snapTo(lower)
          val extraPx = with(density) { (lower - next).toPx() }
          state.rubberOffsetPx = (extraPx * 0.28f).coerceAtMost(with(density) { 36.dp.toPx() })
        }
        else -> {
          state.rubberOffsetPx = 0f
          animatable.snapTo(next)
        }
      }
    }
  }

  var hasInitializedBounds by remember { mutableStateOf(false) }

  LaunchedEffect(dismissedBound, expandedBound, collapsedBound) {
    val lowerBound = dismissedBound.coerceAtMost(expandedBound)

    state.dismissedBound = lowerBound
    state.expandedBound = expandedBound
    state.collapsedBound = collapsedBound

    val targetValue =
      when (previousAnchor) {
        expandedAnchor -> expandedBound
        collapsedAnchor -> collapsedBound
        dismissedAnchor -> dismissedBound
        else -> error("Unknown BottomSheet anchor")
      }.coerceIn(lowerBound, expandedBound)

    val deltaDp = abs((animatable.value - targetValue).value)
    animatable.updateBounds(lowerBound, expandedBound)
    if (!hasInitializedBounds || (previousAnchor == expandedAnchor && deltaDp < 120f)) {
      hasInitializedBounds = true
      animatable.snapTo(targetValue)
    } else {
      animatable.animateTo(targetValue, collapsedBoundAnimationSpec)
    }
  }

  return state
}
