package echo.music.iad1tya.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Single source of truth for Cadence Music's grounded, iOS/Spotify-grade motion system.
 *
 * Philosophy: unhurried, interruptible, momentum-preserving springs for gesture-driven sheets
 * and matched cubic-bezier glides for screen-to-screen navigation — all running on GPU
 * graphicsLayer transforms with zero live blur overhead.
 */
object CadenceMotion {
  // ---- Easing curves (authentic iOS fluid deceleration) ----
  val IosPushEasing: Easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
  val IosPopEasing: Easing = CubicBezierEasing(0.25f, 1.0f, 0.35f, 1.0f)
  val StandardEase: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
  val EmphasizedDecel: Easing = LinearOutSlowInEasing
  val BalancedEase: Easing = FastOutSlowInEasing

  // ---- Durations (ms) ----
  const val TabFadeInMs = 160
  const val TabFadeOutMs = 160
  const val TabScaleMs = 160
  const val NavPushMs = 240
  const val NavPopMs = 200
  const val ContentCrossfadeMs = 220
  const val ColorCrossfadeMs = 420
  const val NavTintMs = 160

  // ---- Gesture-driven sheet & drawer springs (weighted, silky Apple Music glide, zero bounce) ----
  /** Silky, responsive rise for opening the main player (iOS Apple Music feel). */
  val playerOpenSpring: SpringSpec<Dp> =
    spring(dampingRatio = 0.88f, stiffness = 360f)

  /** Calm, crisp landing back to the mini player preserving swipe velocity. */
  val playerCloseSpring: SpringSpec<Dp> =
    spring(dampingRatio = 0.88f, stiffness = 360f)

  /** Snappy osho-player-matched collapse curve (zero bounce-back on swipe down). */
  val playerCloseTween =
    tween<Dp>(durationMillis = 250, easing = FastOutSlowInEasing)

  /** Momentum-preserving spring used when releasing a drag mid-flight with velocity. */
  val playerGestureSpring: SpringSpec<Dp> =
    spring(dampingRatio = 0.88f, stiffness = 360f)

  val queueOpenSpring: SpringSpec<Dp> =
    spring(dampingRatio = 0.90f, stiffness = 240f)

  val queueCloseSpring: SpringSpec<Dp> =
    spring(dampingRatio = 0.94f, stiffness = 260f)

  val boundsAdjustSpec: SpringSpec<Dp> =
    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 300f)

  val drawerOpenSpring: SpringSpec<Float> =
    spring(dampingRatio = 0.90f, stiffness = 250f)

  val drawerCloseSpring: SpringSpec<Float> =
    spring(dampingRatio = 0.94f, stiffness = 280f)

  val sheetFloatSpring: SpringSpec<Float> =
    spring(dampingRatio = 0.94f, stiffness = 260f)

  val miniSwipeResetSpring: SpringSpec<Float> =
    spring(dampingRatio = 0.88f, stiffness = 460f)

  val pressScaleSpring: SpringSpec<Float> =
    spring(dampingRatio = 0.90f, stiffness = 520f)

  // ---- Reusable NavHost transitions (crisp GPU slide + fade, no full-screen scale) ----
  fun tabEnter(): EnterTransition =
    fadeIn(tween(TabFadeInMs, easing = IosPushEasing))

  fun tabExit(): ExitTransition =
    fadeOut(tween(TabFadeOutMs, easing = StandardEase))

  private val navSlideSpring =
    spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.90f, stiffness = 360f)

  fun pushEnter(): EnterTransition =
    slideInHorizontally(animationSpec = navSlideSpring) { it } +
      fadeIn(animationSpec = tween(160, easing = StandardEase))

  fun pushExit(): ExitTransition =
    slideOutHorizontally(animationSpec = navSlideSpring) {
      (-it * 0.22f).toInt()
    } +
      fadeOut(animationSpec = tween(200, easing = StandardEase))

  fun popEnter(): EnterTransition =
    slideInHorizontally(animationSpec = navSlideSpring) {
      (-it * 0.22f).toInt()
    } +
      fadeIn(animationSpec = tween(160, easing = StandardEase))

  fun popExit(): ExitTransition =
    slideOutHorizontally(animationSpec = navSlideSpring) { it } +
      fadeOut(animationSpec = tween(180, easing = StandardEase))

  fun modalSlideEnter(): EnterTransition =
    slideInVertically(animationSpec = tween(260, easing = IosPushEasing)) { it / 10 } +
      fadeIn(animationSpec = tween(200, easing = StandardEase))

  fun modalSlideExit(): ExitTransition =
    slideOutVertically(animationSpec = tween(160, easing = IosPopEasing)) { it / 10 } +
      fadeOut(animationSpec = tween(140, easing = StandardEase))

  fun modalPopEnter(): EnterTransition =
    fadeIn(animationSpec = tween(160, easing = StandardEase))

  /** Shared crossfade spec for skeleton -> loaded content swaps. */
  fun <T> contentCrossfadeSpec() = tween<T>(ContentCrossfadeMs, easing = StandardEase)

  /** Shared smooth tint/color spec for album/player dominant color transitions. */
  fun colorCrossfadeSpec() = tween<androidx.compose.ui.graphics.Color>(
    durationMillis = ColorCrossfadeMs,
    easing = EmphasizedDecel,
  )

  /** Unified silky song-change text transition (subtle slide + fade, matched curve). */
  fun songTextTransform(): androidx.compose.animation.ContentTransform =
    androidx.compose.animation.ContentTransform(
      targetContentEnter =
        slideInVertically(animationSpec = tween(240, easing = IosPushEasing)) { it / 4 } +
          fadeIn(animationSpec = tween(220, easing = StandardEase)),
      initialContentExit =
        slideOutVertically(animationSpec = tween(180, easing = IosPopEasing)) { -it / 5 } +
          fadeOut(animationSpec = tween(150, easing = StandardEase)),
    )

  /** Unified silky song-change artwork transition (smooth crossfade + gentle settle scale). */
  fun songArtworkTransform(): androidx.compose.animation.ContentTransform =
    androidx.compose.animation.ContentTransform(
      targetContentEnter =
        fadeIn(animationSpec = tween(260, easing = StandardEase)) +
          scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = IosPushEasing)),
      initialContentExit =
        fadeOut(animationSpec = tween(200, easing = StandardEase)) +
          scaleOut(targetScale = 0.98f, animationSpec = tween(200, easing = IosPopEasing)),
    )

  /** Smooth corner peel for BottomSheet: 10dp docked -> 28dp mid-drag -> 0dp fullscreen. */
  fun sheetCornerRadiusDp(progress: Float): Dp {
    val p = progress.coerceIn(0f, 1f)
    return if (p <= 0.4f) {
      (10f + (28f - 10f) * (p / 0.4f)).dp
    } else {
      (28f * (1f - (p - 0.4f) / 0.6f)).dp
    }
  }
}

/**
 * True when the system animator duration scale is 0 (user enabled "Remove animations").
 */
val LocalReducedMotion = compositionLocalOf { false }

/**
 * True when the main player BottomSheet is visibly open, dragging, or settling.
 * Provided above BOTH NavHost and BottomSheet so background tabs and player receivers
 * can reliably pause expensive 60/120Hz frame loops, tickers, and infinite animations.
 */
val LocalIsPlayerSheetActive = compositionLocalOf { false }

/**
 * True only when the main player BottomSheet has fully expanded and settled
 * (`isExpanded && !isDragging && progress >= 0.99f`).
 * Used to defer heavy subtrees (Canvas ExoPlayer, Discovery cards, Queue receivers)
 * past the drag gesture so every drag frame stays under 8.3 ms.
 */
val LocalIsPlayerSheetSettled = compositionLocalOf { false }

/**
 * Unified, single-allocation motion & visual-effects budget computed once at root
 * from [echo.music.iad1tya.utils.DevicePerformanceGovernor], [LocalReducedMotion],
 * app [Lifecycle.State.STARTED], and sheet visibility.
 */
@Immutable
data class MotionBudget(
  val allowAnimatedGlow: Boolean = true,
  val allowShimmer: Boolean = true,
  val allowLiveBlur: Boolean = false,
  val allowCanvas: Boolean = true,
  val allowParticles: Boolean = true,
  val allowSharedElements: Boolean = true,
  val isReducedMotion: Boolean = false,
  val isLifecycleStarted: Boolean = true,
  val isPlayerSheetOpen: Boolean = false,
  val isPlayerSheetSettled: Boolean = false,
) {
  /** True when continuous player-interior animations may run. */
  val animateInPlayer: Boolean
    get() = allowAnimatedGlow && isPlayerSheetOpen && isLifecycleStarted && !isReducedMotion

  /** True when continuous background-tab / home / feed animations may run. */
  val animateInFeed: Boolean
    get() = allowShimmer && !isPlayerSheetOpen && isLifecycleStarted && !isReducedMotion

  /** True when pulsing skeleton placeholders may animate. */
  val animateSkeleton: Boolean
    get() = allowShimmer && isLifecycleStarted && !isReducedMotion
}

val LocalMotionBudget = compositionLocalOf { MotionBudget() }

/** Lightweight CompositionLocal helpers (zero per-site StateFlow collectors). */
@Composable
fun rememberAllowLiveBlur(): Boolean = LocalMotionBudget.current.allowLiveBlur

@Composable
fun rememberShouldAnimateGlow(): Boolean {
  val b = LocalMotionBudget.current
  return b.allowAnimatedGlow && b.isLifecycleStarted && !b.isReducedMotion
}

@Composable
fun rememberShouldAnimateShimmer(): Boolean = LocalMotionBudget.current.animateSkeleton

/**
 * Tracks whether the enclosing [LifecycleOwner] is currently at least [Lifecycle.State.STARTED].
 */
@Composable
fun rememberLifecycleStarted(): Boolean {
  val lifecycleOwner = LocalLifecycleOwner.current
  var isStarted by remember(lifecycleOwner) {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
  }
  DisposableEffect(lifecycleOwner) {
    val obs = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> isStarted = true
        Lifecycle.Event.ON_STOP -> isStarted = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }
  return isStarted
}

/**
 * Tactile iOS/Spotify-style press shrink modifier (pure GPU graphicsLayer via Modifier.Node).
 */
fun Modifier.cadencePressScale(
  interactionSource: InteractionSource,
  pressedScale: Float = 0.96f,
): Modifier = this then CadencePressScaleElement(interactionSource, pressedScale)

private data class CadencePressScaleElement(
  val interactionSource: InteractionSource,
  val pressedScale: Float,
) : ModifierNodeElement<CadencePressScaleNode>() {
  override fun create(): CadencePressScaleNode =
    CadencePressScaleNode(interactionSource, pressedScale)

  override fun update(node: CadencePressScaleNode) {
    node.update(interactionSource, pressedScale)
  }

  override fun InspectorInfo.inspectableProperties() {
    name = "cadencePressScale"
    properties["pressedScale"] = pressedScale
  }
}

private class CadencePressScaleNode(
  private var interactionSource: InteractionSource,
  private var pressedScale: Float,
) : Modifier.Node(), LayoutModifierNode, CompositionLocalConsumerModifierNode {
  private val scaleAnim = Animatable(1f)
  private var observeJob: Job? = null
  private val activePresses = mutableSetOf<PressInteraction.Press>()
  private val layerBlock: GraphicsLayerScope.() -> Unit = {
    val s = scaleAnim.value
    scaleX = s
    scaleY = s
  }

  override fun onAttach() {
    observeInteractions()
  }

  override fun onDetach() {
    observeJob?.cancel()
    observeJob = null
    activePresses.clear()
  }

  fun update(newSource: InteractionSource, newPressedScale: Float) {
    val sourceChanged = newSource != interactionSource
    interactionSource = newSource
    pressedScale = newPressedScale
    if (sourceChanged && isAttached) {
      activePresses.clear()
      observeInteractions()
    }
  }

  private fun observeInteractions() {
    observeJob?.cancel()
    observeJob =
      coroutineScope.launch {
        interactionSource.interactions.collect { interaction ->
          val changed =
            when (interaction) {
              is PressInteraction.Press -> activePresses.add(interaction)
              is PressInteraction.Release -> activePresses.remove(interaction.press)
              is PressInteraction.Cancel -> activePresses.remove(interaction.press)
              else -> false
            }
          if (!changed) return@collect
          val reducedMotion = isAttached && currentValueOf(LocalReducedMotion)
          val target = if (activePresses.isNotEmpty() && !reducedMotion) pressedScale else 1f
          launch { scaleAnim.animateTo(target, CadenceMotion.pressScaleSpring) }
        }
      }
  }

  override fun MeasureScope.measure(
    measurable: Measurable,
    constraints: Constraints,
  ): MeasureResult {
    val placeable = measurable.measure(constraints)
    return layout(placeable.width, placeable.height) {
      placeable.placeWithLayer(0, 0, layerBlock = layerBlock)
    }
  }
}
