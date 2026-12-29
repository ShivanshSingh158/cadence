package echo.music.iad1tya.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp

/**
 * Semantic design tokens for Cadence Music (Quiet Premium).
 * Backed directly by [MaterialTheme.colorScheme] so Dark, Light, Pure Black, Dynamic,
 * and Monochrome themes stay unified without hardcoded hex literals.
 */
object CadenceTokens {
  // ---- Surfaces ----
  val canvas: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background

  val surfaceCard: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainer

  val surfaceSheet: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerHigh

  val surfaceElevated: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerHighest

  // ---- Brand & Accent ----
  val accent: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary

  val onAccent: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onPrimary

  val accentContainer: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer

  val onAccentContainer: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onPrimaryContainer

  // ---- Text ----
  val textPrimary: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface

  val textSecondary: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant

  val textTertiary: Color
    @Composable @ReadOnlyComposable get() =
      MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alphaMuted)

  // ---- Borders & Overlays ----
  val hairline: Color
    @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outlineVariant

  val borderSubtle: Color
    @Composable @ReadOnlyComposable get() =
      MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)

  val borderStrong: Color
    @Composable @ReadOnlyComposable get() =
      MaterialTheme.colorScheme.outline.copy(alpha = 0.50f)

  val scrim: Color = Color.Black.copy(alpha = 0.40f)
  val scrimStrong: Color = Color.Black.copy(alpha = 0.62f)
  val mediaOverlayText: Color = Color.White
  val mediaOverlaySecondary: Color = Color.White.copy(alpha = 0.72f)
  val mediaOverlayTrack: Color = Color.White.copy(alpha = 0.40f)

  // ---- Semantic Status & Partner Brand (logo-only) ----
  val positive: Color
    @Composable @ReadOnlyComposable get() =
      when {
        MaterialTheme.colorScheme.primary == CadenceStudioThemeColor -> CadenceStudioThemeColor
        MaterialTheme.colorScheme.background.luminance() < 0.5f -> MaterialTheme.colorScheme.primary
        else -> Color(0xFF1B7F4F)
      }

  val negative: Color
    @Composable @ReadOnlyComposable get() =
      if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFFF7B86)
      else Color(0xFFC62839)

  val warning: Color
    @Composable @ReadOnlyComposable get() =
      if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFFFB74D)
      else Color(0xFF9A5B00)

  val info: Color
    @Composable @ReadOnlyComposable get() =
      if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF8DB7FF)
      else Color(0xFF2F63B8)

  val spotifyBrand: Color = Color(0xFF1DB954)

  // ---- State Alphas ----
  const val alphaPressed: Float = 0.12f
  const val alphaHover: Float = 0.08f
  const val alphaDisabled: Float = 0.38f
  const val alphaMuted: Float = 0.76f
  const val alphaHairline: Float = 0.18f

  // ---- Radii (aligned with MaterialTheme.shapes — crisp Spotify scale) ----
  val radiusXs = 4.dp
  val radiusSm = 6.dp
  val radiusMd = 8.dp
  val radiusLg = 12.dp
  val radiusXl = 20.dp
  val radiusPill = 999.dp

  // ---- Spacing (4dp base grid) ----
  val spaceXs = 4.dp
  val spaceSm = 8.dp
  val spaceMd = 12.dp
  val spaceLg = 16.dp
  val spaceXl = 24.dp
  val spaceXxl = 32.dp
  val screenPadH = 16.dp
  val sectionGap = 18.dp
  val cardPad = 12.dp

  // ---- Icon Sizes ----
  val iconXs = 16.dp
  val iconSm = 18.dp
  val iconMd = 22.dp
  val iconLg = 24.dp
  val iconXl = 28.dp

  // ---- Component Dimensions (Spotify-compact scale) ----
  val touchTarget = 48.dp
  val chipHeight = 32.dp
  val buttonHeightPrimary = 48.dp
  val listItemHeight = 56.dp
  val miniPlayerHeight = 58.dp
  val miniPlayerHeightRoomy = 62.dp
  val appBarHeight = 58.dp
  val homeQuickTileHeight = 56.dp
  val homeCardWidth = 152.dp
  val searchCategoryHeight = 64.dp
  val libraryRowThumbSize = 56.dp

  // ---- Adaptive Layout Tokens (Tablets / Foldables / Split-Screen) ----
  val railWidthCompact = 72.dp
  val railWidthExpanded = 80.dp
  val sidebarWidth = 264.dp
  val rightPanelWidth = 340.dp
  val tabletNavPillHeight = 64.dp
  val tabletPanelMinWidth = 320.dp
  val tabletPanelMaxWidth = 400.dp
  val tabletHeroStageHeight = 296.dp
  val bottomPlayerBarHeight = 76.dp
  val shortLandscapeBarHeight = 56.dp
  val miniPlayerMaxWidthMedium = 640.dp
  val miniPlayerMaxWidthExpanded = 720.dp
  val sheetMaxWidthMedium = 540.dp
  val sheetMaxWidthExpanded = 560.dp
  val dialogMaxWidthTablet = 520.dp
  val readingMaxWidth = 720.dp
  val contentMaxWidth = 1280.dp

  // ---- Elevation ----
  val elevationNone = 0.dp
  val elevationCard = 1.dp
  val elevationSheet = 6.dp
  val elevationDrawer = 16.dp

  /**
   * 3-step concentric border radius formula so nested rounded corners share one center:
   * 1) inner = outer - padding
   * 2) subtract borderWidth between the two edges
   * 3) large-padding clamp: never drop below outer / 2, easing back toward [preferredInner]
   *    reaching it fully once gap >= 2 * outer.
   */
  fun concentricRadius(
    outer: Dp,
    padding: Dp,
    borderWidth: Dp = 0.dp,
    preferredInner: Dp = outer,
  ): Dp {
    val safeOuter = outer.coerceAtLeast(0.dp)
    val gap = (padding + borderWidth).coerceAtLeast(0.dp)
    val floor = safeOuter * 0.5f
    val threshold = safeOuter - floor
    if (gap <= threshold) {
      return (safeOuter - gap).coerceAtLeast(floor)
    }
    val endEase = (safeOuter * 2f).coerceAtLeast(threshold + 1.dp)
    val t = ((gap - threshold) / (endEase - threshold)).coerceIn(0f, 1f)
    return lerpDp(floor, preferredInner.coerceAtLeast(0.dp), t)
  }
}
