package com.oshostream.app.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Primitive neutral and semantic palette for the Cadence Quiet Premium system. */
object CadencePalette {
  val Neutral950 = Color(0xFF0B0B0D)
  val Neutral900 = Color(0xFF141418)
  val Neutral850 = Color(0xFF1E1E24)
  val Neutral800 = Color(0xFF24242C)
  val Neutral700 = Color(0x12FFFFFF)
  val Neutral400 = Color(0xFF787886)
  val Neutral200 = Color(0xFF8E8E9A)
  val Neutral100 = Color(0xFFE5E5EA)
  val Neutral50 = Color(0xFFF5F5F7)
  val White = Color(0xFFFFFFFF)

  val BlueAccent = Color(0xFF8DB7FF)
  val BlueMuted = Color(0xFF243249)
  val GreenSuccess = Color(0xFF74D6A6)
  val AmberWarning = Color(0xFFE5B96B)
  val CoralError = Color(0xFFFF7B86)

  val SkeletonBase = Color(0xFF141418)
  val SkeletonPrimary = Color(0xFF1E1E24)
  val SkeletonSecondary = Color(0xFF19191F)
}

/** Semantic color roles for Cadence Quiet Premium surfaces, text, accents, and states. */
@Immutable
data class CadenceColorScheme(
  val canvas: Color = CadencePalette.Neutral950,
  val surface1: Color = CadencePalette.Neutral900,
  val surface2: Color = CadencePalette.Neutral850,
  val surface3: Color = CadencePalette.Neutral800,
  val surfaceInverse: Color = CadencePalette.Neutral100,
  val primaryCta: Color = CadencePalette.White,
  val onPrimaryCta: Color = CadencePalette.Neutral950,
  val divider: Color = CadencePalette.Neutral700,
  val textPrimary: Color = CadencePalette.Neutral50,
  val textSecondary: Color = CadencePalette.Neutral200,
  val textMuted: Color = CadencePalette.Neutral400,
  val accent: Color = CadencePalette.BlueAccent,
  val accentMuted: Color = CadencePalette.BlueMuted,
  val success: Color = CadencePalette.GreenSuccess,
  val warning: Color = CadencePalette.AmberWarning,
  val error: Color = CadencePalette.CoralError,
  val scrim: Color = CadencePalette.Neutral950.copy(alpha = 0.80f),
  val borderSubtle: Color = Color.White.copy(alpha = 0.08f),
  val surfaceGlassTop: Color = CadencePalette.Neutral850.copy(alpha = 0.97f),
  val surfaceGlassBottom: Color = CadencePalette.Neutral900.copy(alpha = 0.96f),
  val pillFill: Color = CadencePalette.Neutral850.copy(alpha = 0.72f),
  val mediaOverlayScrim: Color = CadencePalette.Neutral950.copy(alpha = 0.72f),
  val skeletonSurface: Color = CadencePalette.SkeletonBase,
  val skeletonTextPrimary: Color = CadencePalette.SkeletonPrimary,
  val skeletonTextSecondary: Color = CadencePalette.SkeletonSecondary,
)

val DarkCadenceColors = CadenceColorScheme()

val LocalCadenceColors = staticCompositionLocalOf { DarkCadenceColors }
