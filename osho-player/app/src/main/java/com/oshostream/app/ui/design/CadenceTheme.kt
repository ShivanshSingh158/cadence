package com.oshostream.app.ui.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Single theme entry point exposing Cadence Quiet Premium design tokens.
 */
object CadenceTheme {
    val colors: CadenceColorScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalCadenceColors.current

    val typography: CadenceTypeScale
        @Composable
        @ReadOnlyComposable
        get() = LocalCadenceTypography.current

    val spacing: CadenceSpacingScale
        @Composable
        @ReadOnlyComposable
        get() = LocalCadenceSpacing.current

    val shapes: CadenceShapeScale
        @Composable
        @ReadOnlyComposable
        get() = LocalCadenceShapes.current

    val motion: MotionPreferences
        @Composable
        @ReadOnlyComposable
        get() = LocalMotionPreferences.current

    val icons: CadenceIcons = CadenceIcons
}

private val CadenceMaterialDarkColors = darkColorScheme(
    primary = DarkCadenceColors.primaryCta,
    onPrimary = DarkCadenceColors.onPrimaryCta,
    primaryContainer = DarkCadenceColors.accentMuted,
    onPrimaryContainer = DarkCadenceColors.textPrimary,
    secondary = DarkCadenceColors.accent,
    onSecondary = DarkCadenceColors.onPrimaryCta,
    background = DarkCadenceColors.canvas,
    onBackground = DarkCadenceColors.textPrimary,
    surface = DarkCadenceColors.surface1,
    onSurface = DarkCadenceColors.textPrimary,
    surfaceVariant = DarkCadenceColors.surface2,
    onSurfaceVariant = DarkCadenceColors.textSecondary,
    outline = DarkCadenceColors.divider,
    error = DarkCadenceColors.error,
    onError = DarkCadenceColors.onPrimaryCta
)

private val CadenceMaterialTypography = Typography(
    displaySmall = DefaultCadenceTypography.display,
    headlineMedium = DefaultCadenceTypography.pageTitle,
    headlineSmall = DefaultCadenceTypography.sectionTitle,
    titleMedium = DefaultCadenceTypography.mediaTitle,
    titleSmall = DefaultCadenceTypography.mediaTitle,
    bodyLarge = DefaultCadenceTypography.body,
    bodyMedium = DefaultCadenceTypography.body,
    bodySmall = DefaultCadenceTypography.metadata,
    labelLarge = DefaultCadenceTypography.buttonLabel,
    labelMedium = DefaultCadenceTypography.chipLabel,
    labelSmall = DefaultCadenceTypography.microLabel
)

@Composable
fun CadenceThemeProvider(
    colors: CadenceColorScheme = DarkCadenceColors,
    typography: CadenceTypeScale = DefaultCadenceTypography,
    spacing: CadenceSpacingScale = DefaultCadenceSpacing,
    shapes: CadenceShapeScale = DefaultCadenceShapes,
    localReducedMotionOverride: Boolean? = null,
    content: @Composable () -> Unit
) {
    val motionPrefs = rememberSystemMotionPreferences(localReducedMotionOverride)
    CompositionLocalProvider(
        LocalCadenceColors provides colors,
        LocalCadenceTypography provides typography,
        LocalCadenceSpacing provides spacing,
        LocalCadenceShapes provides shapes,
        LocalMotionPreferences provides motionPrefs,
        LocalReducedMotion provides motionPrefs.reducedMotion
    ) {
        MaterialTheme(
            colorScheme = CadenceMaterialDarkColors,
            typography = CadenceMaterialTypography,
            content = content
        )
    }
}
