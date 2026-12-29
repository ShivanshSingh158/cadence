package echo.music.iad1tya.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.materialkolor.score.Score
import echo.music.iad1tya.constants.AppFont
import echo.music.iad1tya.constants.SelectedFontKey
import echo.music.iad1tya.utils.rememberPreference

val DefaultThemeColor = Color(0xFF1ED760)
val CadenceStudioThemeColor = Color(0xFF1DB954)

@Composable
fun echomusicTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  pureBlack: Boolean = false,
  isMonochrome: Boolean = false,
  isNothingTheme: Boolean = false,
  themeColor: Color = DefaultThemeColor,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val selectedFontValue by rememberPreference(SelectedFontKey, AppFont.PLUS_JAKARTA_SANS.value)
  val customFontPathValue by rememberPreference(echo.music.iad1tya.constants.CustomFontPathKey, "")

  val brandFont =
    remember(selectedFontValue, customFontPathValue) {
      when (AppFont.fromValue(selectedFontValue)) {
        AppFont.SYSTEM -> FontFamily.Default
        AppFont.GOOGLE_SANS -> GoogleSansFontFamily
        AppFont.SANS_FLEX -> SansFlexFontFamily
        AppFont.OUTFIT -> OutfitFontFamily
        AppFont.PLUS_JAKARTA_SANS -> PlusJakartaSansFontFamily
        AppFont.CUSTOM -> {
          try {
            if (customFontPathValue.isNotEmpty() && java.io.File(customFontPathValue).exists()) {
              val typeface = android.graphics.Typeface.createFromFile(customFontPathValue)
              FontFamily(androidx.compose.ui.text.font.Typeface(typeface))
            } else {
              FontFamily.Default
            }
          } catch (e: Exception) {
            FontFamily.Default
          }
        }
      }
    }

  val useCadenceStudioPreset =
    !isNothingTheme && !isMonochrome && themeColor == CadenceStudioThemeColor
  val useCadenceQuietPremium =
    !isNothingTheme && !isMonochrome && themeColor == DefaultThemeColor

  val useSystemDynamicColor = false

  val baseColorScheme =
    if (isNothingTheme) {
      remember(darkTheme) { nothingColorScheme(darkTheme) }
    } else if (isMonochrome) {
      val dynamicMono =
        rememberDynamicColorScheme(
          seedColor = Color(0xFF808080),
          isDark = darkTheme,
          specVersion = ColorSpec.SpecVersion.SPEC_2025,
          style = PaletteStyle.Monochrome,
        )
      remember(dynamicMono) { dynamicMono.toGrayscaleColorScheme() }
    } else if (useCadenceStudioPreset && darkTheme) {
      val studioBase =
        rememberDynamicColorScheme(
          seedColor = Color(0xFF1ED760),
          isDark = true,
          specVersion = ColorSpec.SpecVersion.SPEC_2025,
          style = PaletteStyle.TonalSpot,
        )
      remember(studioBase) {
        studioBase.copy(
          primary = Color(0xFF1ED760),
          onPrimary = Color(0xFF000000),
          primaryContainer = Color(0xFF123B22),
          onPrimaryContainer = Color(0xFFE7FFE9),
          secondary = Color(0xFF1DB954),
          onSecondary = Color(0xFF000000),
          tertiary = Color(0xFF1DB954),
          background = Color(0xFF121212),
          onBackground = Color(0xFFFFFFFF),
          surface = Color(0xFF121212),
          onSurface = Color(0xFFFFFFFF),
          surfaceVariant = Color(0xFF282828),
          onSurfaceVariant = Color(0xFFB3B3B3),
          surfaceContainerLowest = Color(0xFF000000),
          surfaceContainerLow = Color(0xFF161616),
          surfaceContainer = Color(0xFF1E1E1E),
          surfaceContainerHigh = Color(0xFF282828),
          surfaceContainerHighest = Color(0xFF333333),
          outline = Color(0xFF727272),
          outlineVariant = Color(0x1FFFFFFF),
        )
      }
    } else if (useCadenceQuietPremium && darkTheme) {
      val dynamicGreen =
        rememberDynamicColorScheme(
          seedColor = DefaultThemeColor,
          isDark = true,
          specVersion = ColorSpec.SpecVersion.SPEC_2025,
          style = PaletteStyle.TonalSpot,
        )
      remember(dynamicGreen) {
        dynamicGreen.copy(
          primary = Color(0xFF1ED760),
          onPrimary = Color(0xFF000000),
          primaryContainer = Color(0xFF123B22),
          onPrimaryContainer = Color(0xFFE7FFE9),
          secondary = Color(0xFFFFFFFF),
          onSecondary = Color(0xFF000000),
          background = Color(0xFF121212),
          onBackground = Color(0xFFFFFFFF),
          surface = Color(0xFF121212),
          onSurface = Color(0xFFFFFFFF),
          surfaceVariant = Color(0xFF282828),
          onSurfaceVariant = Color(0xFFB3B3B3),
          surfaceContainerLowest = Color(0xFF000000),
          surfaceContainerLow = Color(0xFF161616),
          surfaceContainer = Color(0xFF1E1E1E),
          surfaceContainerHigh = Color(0xFF282828),
          surfaceContainerHighest = Color(0xFF333333),
          outline = Color(0xFF727272),
          outlineVariant = Color(0x1FFFFFFF),
        )
      }
    } else if (useCadenceQuietPremium && !darkTheme) {
      val dynamicLightBlue =
        rememberDynamicColorScheme(
          seedColor = Color(0xFF2F63B8),
          isDark = false,
          specVersion = ColorSpec.SpecVersion.SPEC_2025,
          style = PaletteStyle.TonalSpot,
        )
      remember(dynamicLightBlue) {
        dynamicLightBlue.copy(
          primary = Color(0xFF2F63B8),
          onPrimary = Color(0xFFFFFFFF),
          primaryContainer = Color(0xFFDCE7FA),
          onPrimaryContainer = Color(0xFF102242),
          secondary = Color(0xFF2B2B33),
          background = Color(0xFFF7F7FA),
          onBackground = Color(0xFF111115),
          surface = Color(0xFFF7F7FA),
          onSurface = Color(0xFF111115),
          surfaceVariant = Color(0xFFECECF1),
          onSurfaceVariant = Color(0xFF5A5A66),
          surfaceContainerLowest = Color(0xFFFFFFFF),
          surfaceContainerLow = Color(0xFFF2F2F7),
          surfaceContainer = Color(0xFFECECF1),
          surfaceContainerHigh = Color(0xFFE5E5EC),
          surfaceContainerHighest = Color(0xFFDCDCE4),
          outline = Color(0xFF7D7D8A),
          outlineVariant = Color(0x26000000),
        )
      }
    } else if (useSystemDynamicColor) {
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
      rememberDynamicColorScheme(
        seedColor = themeColor,
        isDark = darkTheme,
        specVersion = ColorSpec.SpecVersion.SPEC_2025,
        style = PaletteStyle.TonalSpot,
      )
    }

  val colorScheme =
    remember(baseColorScheme, pureBlack, darkTheme, isMonochrome, isNothingTheme) {
      if (!isNothingTheme && darkTheme && pureBlack) {
        baseColorScheme.pureBlack(true)
      } else {
        baseColorScheme
      }
    }

  val nothingTokens =
    remember(darkTheme) {
      if (darkTheme) NothingDarkTokens else NothingLightTokens
    }

  val activeTypography =
    remember(isNothingTheme, brandFont) {
      if (isNothingTheme) nothingTypography() else getTypography(brandFont, plainFont = brandFont)
    }

  val isReducedMotion by
    androidx.compose.runtime.produceState(
      initialValue =
        try {
          android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
          ) == 0f
        } catch (_: Exception) {
          false
        },
      key1 = context,
    ) {
      val resolver = context.contentResolver
      val uri = android.provider.Settings.Global.getUriFor(android.provider.Settings.Global.ANIMATOR_DURATION_SCALE)
      val readScale = {
        try {
          android.provider.Settings.Global.getFloat(
            resolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
          ) == 0f
        } catch (_: Exception) {
          false
        }
      }
      val observer =
        object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
          override fun onChange(selfChange: Boolean) {
            value = readScale()
          }
        }
      runCatching { resolver.registerContentObserver(uri, false, observer) }
      awaitDispose { runCatching { resolver.unregisterContentObserver(observer) } }
    }

  val activeShapes =
    if (isNothingTheme) {
      remember { nothingShapes() }
    } else {
      val baseShapes = MaterialTheme.shapes
      remember(baseShapes) {
        baseShapes.copy(
          extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(CadenceTokens.radiusXs),
          small = androidx.compose.foundation.shape.RoundedCornerShape(CadenceTokens.radiusSm),
          medium = androidx.compose.foundation.shape.RoundedCornerShape(CadenceTokens.radiusMd),
          large = androidx.compose.foundation.shape.RoundedCornerShape(CadenceTokens.radiusLg),
          extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(CadenceTokens.radiusXl),
        )
      }
    }

  val activeHapticHelper = com.music.echo.utils.rememberHapticHelper()

  CompositionLocalProvider(
    LocalIsNothingTheme provides isNothingTheme,
    LocalNothingTokens provides nothingTokens,
    LocalReducedMotion provides isReducedMotion,
    com.music.echo.utils.LocalHapticHelper provides activeHapticHelper,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = activeTypography,
      shapes = activeShapes,
      content = content,
    )
  }
}

fun Bitmap.extractThemeColor(): Color {
  val colorsToPopulation =
    Palette.from(this).maximumColorCount(8).generate().swatches.associate {
      it.rgb to it.population
    }
  val rankedColors = Score.score(colorsToPopulation)
  return Color(rankedColors.first())
}

fun ColorScheme.pureBlack(apply: Boolean) =
  if (apply)
    copy(
      surface = Color.Black,
      background = Color.Black,
      surfaceContainerLowest = Color.Black,
    )
  else this

fun ColorScheme.toGrayscaleColorScheme(): ColorScheme {
  fun convert(color: Color): Color {
    val hsl = FloatArray(3)
    androidx.core.graphics.ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[1] = 0f
    return Color(androidx.core.graphics.ColorUtils.HSLToColor(hsl)).copy(alpha = color.alpha)
  }

  return copy(
    primary = convert(primary),
    onPrimary = convert(onPrimary),
    primaryContainer = convert(primaryContainer),
    onPrimaryContainer = convert(onPrimaryContainer),
    inversePrimary = convert(inversePrimary),
    secondary = convert(secondary),
    onSecondary = convert(onSecondary),
    secondaryContainer = convert(secondaryContainer),
    onSecondaryContainer = convert(onSecondaryContainer),
    tertiary = convert(tertiary),
    onTertiary = convert(onTertiary),
    tertiaryContainer = convert(tertiaryContainer),
    onTertiaryContainer = convert(onTertiaryContainer),
    background = convert(background),
    onBackground = convert(onBackground),
    surface = convert(surface),
    onSurface = convert(onSurface),
    surfaceVariant = convert(surfaceVariant),
    onSurfaceVariant = convert(onSurfaceVariant),
    surfaceTint = convert(surfaceTint),
    inverseSurface = convert(inverseSurface),
    inverseOnSurface = convert(inverseOnSurface),
    error = convert(error),
    onError = convert(onError),
    errorContainer = convert(errorContainer),
    onErrorContainer = convert(onErrorContainer),
    outline = convert(outline),
    outlineVariant = convert(outlineVariant),
    scrim = convert(scrim),
    surfaceBright = convert(surfaceBright),
    surfaceDim = convert(surfaceDim),
    surfaceContainer = convert(surfaceContainer),
    surfaceContainerHigh = convert(surfaceContainerHigh),
    surfaceContainerHighest = convert(surfaceContainerHighest),
    surfaceContainerLow = convert(surfaceContainerLow),
    surfaceContainerLowest = convert(surfaceContainerLowest),
  )
}

val ColorSaver =
  object : Saver<Color, Int> {
    override fun restore(value: Int): Color = Color(value)

    override fun SaverScope.save(value: Color): Int = value.toArgb()
  }
