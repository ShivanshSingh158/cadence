package com.oshostream.app.ui.design

import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Motion preferences derived from system animator scale, accessibility state, and optional local
 * override.
 */
@Immutable
data class MotionPreferences(
  val reducedMotion: Boolean = false,
  val talkBackActive: Boolean = false,
) {
  val pressMs: Int
    get() = if (reducedMotion) 0 else CadenceMotion.PressMs

  val stateMs: Int
    get() = if (reducedMotion) 0 else CadenceMotion.StateMs

  val menuMs: Int
    get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.MenuMs

  val sheetOpenMs: Int
    get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.SheetOpenMs

  val sheetCloseMs: Int
    get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.SheetCloseMs

  val playerOpenMs: Int
    get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.PlayerOpenMs

  val playerCloseMs: Int
    get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.PlayerCloseMs

  val tabSwitchMs: Int
    get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.TabSwitchMs

  val pressedScale: Float
    get() = if (reducedMotion) 1f else 0.98f

  fun animateDuration(ms: Int): Int = if (reducedMotion) 0 else ms
}

object CadenceMotion {
  const val PressMs = 85
  const val StateMs = 135
  const val MenuMs = 135
  const val SheetOpenMs = 240
  const val SheetCloseMs = 190
  const val PlayerOpenMs = 260
  const val PlayerCloseMs = 200
  const val TabSwitchMs = 180
  const val ReducedFadeMs = 110

  val CrispEase: Easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
  val ExitEase: Easing = CubicBezierEasing(0.32f, 0.0f, 0.67f, 0.0f)

  val SheetSpringSpec =
    spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.94f, stiffness = 460f)
  val PushSpringSpec =
    spring<androidx.compose.ui.unit.IntOffset>(dampingRatio = 0.95f, stiffness = 480f)
  val TabSpringSpec = spring<Float>(dampingRatio = 0.94f, stiffness = 540f)
  val IndicatorSpringSpec =
    spring<androidx.compose.ui.unit.Dp>(dampingRatio = 0.88f, stiffness = 520f)
  val GestureSettleSpring = spring<Float>(dampingRatio = 0.90f, stiffness = 480f)
  val PressScaleSpec = spring<Float>(dampingRatio = 0.88f, stiffness = 580f)
  val FadeSwapSpec: FiniteAnimationSpec<Float> = tween(durationMillis = StateMs, easing = CrispEase)

  fun <T> stateSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
    tween(durationMillis = if (reducedMotion) 0 else StateMs, easing = CrispEase)

  fun <T> fadeSpec(durationMs: Int = StateMs): FiniteAnimationSpec<T> =
    tween(durationMillis = durationMs, easing = CrispEase)

  fun indicatorDpSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<androidx.compose.ui.unit.Dp> =
    if (reducedMotion) tween(durationMillis = 0) else IndicatorSpringSpec

  fun gestureFloatSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<Float> =
    if (reducedMotion) tween(durationMillis = 0) else GestureSettleSpring
}

val LocalMotionPreferences = staticCompositionLocalOf { MotionPreferences() }

val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberSystemMotionPreferences(localReducedOverride: Boolean? = null): MotionPreferences {
  val context = LocalContext.current
  return remember(context, localReducedOverride) {
    val animatorScale =
      runCatching {
          Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
          )
        }
        .getOrDefault(1f)
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    val touchExploration = am?.isTouchExplorationEnabled == true
    val reduced = localReducedOverride ?: (animatorScale <= 0f)
    MotionPreferences(reducedMotion = reduced, talkBackActive = touchExploration)
  }
}
