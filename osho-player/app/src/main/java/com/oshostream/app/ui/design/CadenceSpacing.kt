package com.oshostream.app.ui.design

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 4 dp base spacing and optical alignment grid for Cadence Quiet Premium. */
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
  val bottomBreathingRoom: Dp = 24.dp,
)

val DefaultCadenceSpacing = CadenceSpacingScale()

val LocalCadenceSpacing = staticCompositionLocalOf { DefaultCadenceSpacing }

/** Scaffold-owned bottom dock inset measured by MainActivity so screens never hardcode 148.dp. */
val LocalBottomDockInset = compositionLocalOf { 76.dp }

/** Returns the canonical screen gutter for the active viewport width. */
@Composable
fun rememberCadenceScreenGutter(): Dp {
  val widthDp = LocalConfiguration.current.screenWidthDp
  return if (widthDp >= 600) CadenceTheme.spacing.gutterWide else CadenceTheme.spacing.gutterPhone
}

enum class CadenceWindowWidthClass {
  COMPACT,
  MEDIUM,
  EXPANDED,
}

@Immutable
data class CadenceWindowMetrics(
  val widthClass: CadenceWindowWidthClass,
  val widthDp: Int,
  val heightDp: Int,
  val isTablet: Boolean,
  val isLandscape: Boolean,
  val isCompactHeight: Boolean,
  val useNavigationRail: Boolean,
  val useTwoPane: Boolean,
  val useTabletSplitPlayer: Boolean,
  val gridColumns: Int,
  val bookGridColumns: Int,
  val sheetGridColumns: Int,
  val showGridColumns: Int,
  val libraryGridColumns: Int,
  val contentMaxWidth: Dp,
  val sheetMaxWidth: Dp,
  val menuSheetMaxWidth: Dp,
  val authFormMaxWidth: Dp,
  val onboardingMaxWidth: Dp,
  val playerPortraitMaxWidth: Dp,
)

@Composable
fun rememberCadenceWindowMetrics(): CadenceWindowMetrics {
  val cfg = LocalConfiguration.current
  val widthDp = cfg.screenWidthDp
  val heightDp = cfg.screenHeightDp
  val smallestWidthDp = cfg.smallestScreenWidthDp
  return remember(widthDp, heightDp, smallestWidthDp) {
    val widthClass =
      when {
        widthDp >= 840 -> CadenceWindowWidthClass.EXPANDED
        widthDp >= 600 -> CadenceWindowWidthClass.MEDIUM
        else -> CadenceWindowWidthClass.COMPACT
      }
    val isLandscape = widthDp > heightDp
    val isCompactHeight = heightDp < 740
    val isTablet = if (smallestWidthDp > 0) smallestWidthDp >= 600 else widthDp >= 600
    val useRail = widthDp >= 720 || (widthDp >= 600 && isLandscape)
    val useTwoPane = widthDp >= 840 || (widthDp >= 720 && widthDp > heightDp + 80)
    val useTabletSplitPlayer = isTablet && (widthDp >= 720 || isLandscape)
    CadenceWindowMetrics(
      widthClass = widthClass,
      widthDp = widthDp,
      heightDp = heightDp,
      isTablet = isTablet,
      isLandscape = isLandscape,
      isCompactHeight = isCompactHeight,
      useNavigationRail = useRail,
      useTwoPane = useTwoPane,
      useTabletSplitPlayer = useTabletSplitPlayer,
      gridColumns =
        when (widthClass) {
          CadenceWindowWidthClass.EXPANDED -> 4
          CadenceWindowWidthClass.MEDIUM -> 3
          CadenceWindowWidthClass.COMPACT -> 2
        },
      bookGridColumns =
        when (widthClass) {
          CadenceWindowWidthClass.EXPANDED -> 5
          CadenceWindowWidthClass.MEDIUM -> 4
          CadenceWindowWidthClass.COMPACT -> 3
        },
      sheetGridColumns =
        when (widthClass) {
          CadenceWindowWidthClass.EXPANDED -> 3
          CadenceWindowWidthClass.MEDIUM -> 2
          CadenceWindowWidthClass.COMPACT -> 2
        },
      showGridColumns =
        when (widthClass) {
          CadenceWindowWidthClass.EXPANDED -> 3
          CadenceWindowWidthClass.MEDIUM -> 2
          CadenceWindowWidthClass.COMPACT -> 2
        },
      libraryGridColumns =
        when (widthClass) {
          CadenceWindowWidthClass.EXPANDED -> 3
          CadenceWindowWidthClass.MEDIUM -> 2
          CadenceWindowWidthClass.COMPACT -> if (widthDp < 360) 1 else 2
        },
      contentMaxWidth =
        when (widthClass) {
          CadenceWindowWidthClass.EXPANDED -> 1160.dp
          CadenceWindowWidthClass.MEDIUM -> 840.dp
          CadenceWindowWidthClass.COMPACT -> Dp.Unspecified
        },
      sheetMaxWidth = if (isTablet) 640.dp else Dp.Unspecified,
      menuSheetMaxWidth = if (isTablet) 540.dp else Dp.Unspecified,
      authFormMaxWidth = if (widthClass == CadenceWindowWidthClass.COMPACT) Dp.Unspecified else 460.dp,
      onboardingMaxWidth = if (widthClass == CadenceWindowWidthClass.COMPACT) Dp.Unspecified else 680.dp,
      playerPortraitMaxWidth = if (isTablet) 560.dp else Dp.Unspecified,
    )
  }
}

fun Modifier.cadenceBoundedWidth(maxWidth: Dp): Modifier =
  if (maxWidth == Dp.Unspecified) fillMaxWidth() else widthIn(max = maxWidth).fillMaxWidth()
