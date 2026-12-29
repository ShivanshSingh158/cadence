package echo.music.iad1tya.ui.adaptive

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowHeightSizeClass
import androidx.window.core.layout.WindowWidthSizeClass
import echo.music.iad1tya.ui.theme.CadenceTokens

/**
 * Single centralized adaptive layout contract for Cadence Music (Spotify Tablet Visual Parity).
 *
 * Uses [currentWindowAdaptiveInfo] for foldable hinge/posture telemetry and Compose's rendered
 * [windowWidthDp]/[windowHeightDp] (post-DensityScaler) for breakpoint classification.
 *
 * - Compact phones (< 600.dp, height >= 480.dp) remain 100% unchanged.
 * - Tablets (>= 600.dp) and short landscape windows use the side-by-side Floating Bottom Dock
 *   (Nav Pill ~66% + MiniPlayer Pill ~34%) — NO left NavigationRail or desktop 76.dp bar.
 * - Expanded Landscape (>= 840.dp, W > H) enables the toggleable Right Docked Now-Playing Panel
 *   (~34% width, rounded 16.dp) toggled via [|>] / [|<] in the player header.
 */
@Immutable
data class CadenceWindowLayout(
  val widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.COMPACT,
  val heightSizeClass: WindowHeightSizeClass = WindowHeightSizeClass.MEDIUM,
  val windowWidthDp: Dp = 390.dp,
  val windowHeightDp: Dp = 844.dp,
  val aspectRatio: Float = 390f / 844f,
  val isLandscape: Boolean = false,
  val isShortHeight: Boolean = false,
  val isCompactPhone: Boolean = true,
  val isMedium: Boolean = false,
  val isExpanded: Boolean = false,
  val isExpandedPortrait: Boolean = false,
  val isExpandedLandscape: Boolean = false,
  val isUltraWide: Boolean = false,
  val isSplitScreen: Boolean = false,
  val hingeBoundsDp: Rect? = null,
  val hingeOrientation: Orientation? = null,
  val isTabletopPosture: Boolean = false,
  val isBookPosture: Boolean = false,
  val allowOrientationLock: Boolean = true,
) {
  /** Spotify Tablet parity uses the side-by-side floating bottom dock instead of a left rail. */
  val showRail: Boolean
    get() = false

  /** True when the Spotify side-by-side Floating Pill Nav + MiniPlayer Pill dock is active. */
  val useTabletFloatingDock: Boolean
    get() = !isCompactPhone

  /** True when the Right Docked Now-Playing Side Panel (~34%) can be toggled open. */
  val supportsRightPanel: Boolean
    get() = isExpandedLandscape

  /** Height of the tablet floating bottom dock pill (compact on short landscape). */
  val tabletDockHeight: Dp
    get() = if (isShortHeight) 52.dp else CadenceTokens.tabletNavPillHeight

  /** Width of the Right Docked Now-Playing Panel (Image 4: ~34% clamped 320..400.dp). */
  val rightPanelWidth: Dp
    get() = (windowWidthDp * 0.34f).coerceIn(CadenceTokens.tabletPanelMinWidth, CadenceTokens.tabletPanelMaxWidth)

  /** Modal bottom sheet width cap (unchanged M3 default on Compact phone!). */
  val sheetMaxWidth: Dp
    get() =
      when {
        isExpanded -> CadenceTokens.sheetMaxWidthExpanded
        isMedium || isShortHeight -> CadenceTokens.sheetMaxWidthMedium
        else -> 640.dp
      }

  /** Dialog width cap on wide windows. */
  val dialogMaxWidth: Dp
    get() =
      when {
        isCompactPhone -> 400.dp
        else -> CadenceTokens.dialogMaxWidthTablet
      }
}

val LocalCadenceWindowLayout = compositionLocalOf { CadenceWindowLayout() }

/** Container-scoped pane width in dp (subtracts Right Docked Panel when open!). */
val LocalCadencePaneWidthDp = compositionLocalOf { 390.dp }

/** Compute clean adaptive grid columns from pane width (never raw display width). */
fun adaptiveGridColumns(
  paneWidthDp: Dp,
  minTileWidth: Dp = 152.dp,
  minColumns: Int = 2,
  maxColumns: Int = 6,
  horizontalPadding: Dp = 32.dp,
  spacing: Dp = 12.dp,
): Int {
  val usable = (paneWidthDp - horizontalPadding).coerceAtLeast(minTileWidth)
  val raw = ((usable + spacing) / (minTileWidth + spacing)).toInt()
  return raw.coerceIn(minColumns, maxColumns)
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

@Composable
fun rememberCadenceWindowLayout(
  windowWidthDp: Dp,
  windowHeightDp: Dp,
): CadenceWindowLayout {
  val adaptiveInfo = currentWindowAdaptiveInfo()
  val configuration = LocalConfiguration.current
  val context = LocalContext.current
  val density = LocalDensity.current

  val isSplitScreen = remember(context, configuration) {
    context.findActivity()?.isInMultiWindowMode == true
  }
  val smallestWidthDp = configuration.smallestScreenWidthDp

  val posture = adaptiveInfo.windowPosture
  val primaryHinge = posture.hingeList.firstOrNull { !it.isFlat || it.isSeparating }
  val hingeBoundsDp =
    remember(primaryHinge, density) {
      primaryHinge?.bounds?.let { b ->
        with(density) {
          Rect(
            left = b.left.toDp().value,
            top = b.top.toDp().value,
            right = b.right.toDp().value,
            bottom = b.bottom.toDp().value,
          )
        }
      }
    }
  val hingeOrientation =
    when {
      primaryHinge == null -> null
      primaryHinge.isVertical -> Orientation.Vertical
      else -> Orientation.Horizontal
    }
  val isTabletop = posture.isTabletop
  val isBook = primaryHinge != null && primaryHinge.isVertical && !primaryHinge.isFlat

  return remember(
    windowWidthDp,
    windowHeightDp,
    smallestWidthDp,
    isSplitScreen,
    hingeBoundsDp,
    hingeOrientation,
    isTabletop,
    isBook,
  ) {
    val safeW = windowWidthDp.coerceAtLeast(1.dp)
    val safeH = windowHeightDp.coerceAtLeast(1.dp)
    val aspectRatio = safeW / safeH
    val isLandscape = safeW > safeH
    val isShortHeight = safeH < 480.dp && safeW < 840.dp
    val isExpanded = safeW >= 840.dp && safeH >= 480.dp
    val isMedium = safeW >= 600.dp && safeW < 840.dp && !isShortHeight
    val isCompactPhone = safeW < 600.dp && !isShortHeight
    val isExpandedPortrait = isExpanded && safeH >= safeW
    val isExpandedLandscape = isExpanded && safeW > safeH
    val isUltraWide = safeW >= 1100.dp || (isExpanded && aspectRatio >= 2.0f)

    val widthClass =
      when {
        safeW >= 840.dp -> WindowWidthSizeClass.EXPANDED
        safeW >= 600.dp -> WindowWidthSizeClass.MEDIUM
        else -> WindowWidthSizeClass.COMPACT
      }
    val heightClass =
      when {
        safeH >= 900.dp -> WindowHeightSizeClass.EXPANDED
        safeH >= 480.dp -> WindowHeightSizeClass.MEDIUM
        else -> WindowHeightSizeClass.COMPACT
      }

    CadenceWindowLayout(
      widthSizeClass = widthClass,
      heightSizeClass = heightClass,
      windowWidthDp = windowWidthDp,
      windowHeightDp = windowHeightDp,
      aspectRatio = aspectRatio,
      isLandscape = isLandscape,
      isShortHeight = isShortHeight,
      isCompactPhone = isCompactPhone,
      isMedium = isMedium,
      isExpanded = isExpanded,
      isExpandedPortrait = isExpandedPortrait,
      isExpandedLandscape = isExpandedLandscape,
      isUltraWide = isUltraWide,
      isSplitScreen = isSplitScreen,
      hingeBoundsDp = hingeBoundsDp,
      hingeOrientation = hingeOrientation,
      isTabletopPosture = isTabletop,
      isBookPosture = isBook,
      allowOrientationLock = smallestWidthDp < 600 && !isSplitScreen,
    )
  }
}
