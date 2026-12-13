package com.oshostream.app.ui.design

import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * Motion preferences derived from system animator scale, accessibility state, and optional local override.
 */
@Immutable
data class MotionPreferences(
    val reducedMotion: Boolean = false,
    val talkBackActive: Boolean = false
) {
    val pressMs: Int get() = if (reducedMotion) 0 else CadenceMotion.PressMs
    val stateMs: Int get() = if (reducedMotion) 0 else CadenceMotion.StateMs
    val menuMs: Int get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.MenuMs
    val sheetOpenMs: Int get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.SheetOpenMs
    val sheetCloseMs: Int get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.SheetCloseMs
    val playerOpenMs: Int get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.PlayerOpenMs
    val playerCloseMs: Int get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.PlayerCloseMs
    val tabSwitchMs: Int get() = if (reducedMotion) CadenceMotion.ReducedFadeMs else CadenceMotion.TabSwitchMs
    val pressedScale: Float get() = if (reducedMotion) 1f else 0.98f
}

object CadenceMotion {
    const val PressMs = 100
    const val StateMs = 140
    const val MenuMs = 140
    const val SheetOpenMs = 250
    const val SheetCloseMs = 200
    const val PlayerOpenMs = 280
    const val PlayerCloseMs = 220
    const val TabSwitchMs = 180
    const val ReducedFadeMs = 120

    val CrispEase: Easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)
    val ExitEase: Easing = CubicBezierEasing(0.32f, 0.0f, 0.67f, 0.0f)

    fun <T> stateSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        tween(durationMillis = if (reducedMotion) 0 else StateMs, easing = CrispEase)

    fun <T> fadeSpec(durationMs: Int = StateMs): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMs, easing = CrispEase)
}

val LocalMotionPreferences = staticCompositionLocalOf { MotionPreferences() }

val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberSystemMotionPreferences(localReducedOverride: Boolean? = null): MotionPreferences {
    val context = LocalContext.current
    return remember(context, localReducedOverride) {
        val animatorScale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val touchExploration = am?.isTouchExplorationEnabled == true
        val reduced = localReducedOverride ?: (animatorScale <= 0f)
        MotionPreferences(
            reducedMotion = reduced,
            talkBackActive = touchExploration
        )
    }
}
