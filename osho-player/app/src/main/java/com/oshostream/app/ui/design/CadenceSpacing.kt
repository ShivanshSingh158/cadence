package com.oshostream.app.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 4 dp base spacing and optical alignment grid for Cadence Quiet Premium.
 */
@Immutable
data class CadenceSpacingScale(
    val space4: Dp = 4.dp,
    val space8: Dp = 8.dp,
    val space12: Dp = 12.dp,
    val space16: Dp = 16.dp,
    val space20: Dp = 20.dp,
    val space24: Dp = 24.dp,
    val space28: Dp = 28.dp,
    val space32: Dp = 32.dp,
    val space40: Dp = 40.dp,
    val space48: Dp = 48.dp,
    val space64: Dp = 64.dp,
    val iconToLabel: Dp = 8.dp,
    val metadataToTitle: Dp = 4.dp,
    val rowHorizontal: Dp = 16.dp,
    val rowVertical: Dp = 12.dp,
    val rowGap: Dp = 8.dp,
    val cardPadding: Dp = 12.dp,
    val headerToContent: Dp = 12.dp,
    val sectionGap: Dp = 28.dp,
    val gutterPhone: Dp = 16.dp,
    val gutterWide: Dp = 24.dp,
    val artworkToText: Dp = 12.dp,
    val textToAction: Dp = 8.dp,
    val touchTarget: Dp = 48.dp,
    val chipVisualHeight: Dp = 40.dp,
    val rowMinHeight: Dp = 64.dp,
    val rowPreferredHeight: Dp = 76.dp,
    val compactRowHeight: Dp = 56.dp,
    val bottomBreathingRoom: Dp = 24.dp
)

val DefaultCadenceSpacing = CadenceSpacingScale()

val LocalCadenceSpacing = staticCompositionLocalOf { DefaultCadenceSpacing }

/**
 * Scaffold-owned bottom dock inset measured by MainActivity so screens never hardcode 148.dp.
 */
val LocalBottomDockInset = compositionLocalOf { 76.dp }

/**
 * Returns the canonical screen gutter for the active viewport width.
 */
@Composable
fun rememberCadenceScreenGutter(): Dp {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return if (widthDp >= 600) CadenceTheme.spacing.gutterWide else CadenceTheme.spacing.gutterPhone
}
