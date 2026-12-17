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
    val materialColors = androidx.compose.runtime.remember(colors) {
        darkColorScheme(
            primary = colors.primaryCta,
            onPrimary = colors.onPrimaryCta,
            primaryContainer = colors.accentMuted,
            onPrimaryContainer = colors.textPrimary,
            secondary = colors.accent,
            onSecondary = colors.onPrimaryCta,
            background = colors.canvas,
            onBackground = colors.textPrimary,
            surface = colors.surface1,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surface2,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.divider,
            error = colors.error,
            onError = colors.onPrimaryCta
        )
    }
    val materialTypography = androidx.compose.runtime.remember(typography) {
        Typography(
            displaySmall = typography.display,
            headlineMedium = typography.pageTitle,
            headlineSmall = typography.sectionTitle,
            titleMedium = typography.mediaTitle,
            titleSmall = typography.mediaTitle,
            bodyLarge = typography.body,
            bodyMedium = typography.body,
            bodySmall = typography.metadata,
            labelLarge = typography.buttonLabel,
            labelMedium = typography.chipLabel,
            labelSmall = typography.microLabel
        )
    }
    CompositionLocalProvider(
        LocalCadenceColors provides colors,
        LocalCadenceTypography provides typography,
        LocalCadenceSpacing provides spacing,
        LocalCadenceShapes provides shapes,
        LocalMotionPreferences provides motionPrefs,
        LocalReducedMotion provides motionPrefs.reducedMotion
    ) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = materialTypography,
            content = content
        )
    }
}
