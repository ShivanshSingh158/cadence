package com.oshostream.app.ui.theme

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import coil.Coil
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.oshostream.app.ui.design.CadenceDisplayFamily
import com.oshostream.app.ui.design.CadenceInterfaceFamily
import com.oshostream.app.ui.design.CadenceMotion
import com.oshostream.app.ui.design.CadenceThemeProvider
import com.oshostream.app.ui.design.DarkCadenceColors
import com.oshostream.app.ui.design.DefaultCadenceShapes
import com.oshostream.app.ui.design.DefaultCadenceSpacing
import com.oshostream.app.ui.design.DefaultCadenceTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val inFlightPalettePrewarms = ConcurrentHashMap.newKeySet<String>()
private val paletteProbeSizes = listOf(160, 240, 280, 320, 360, 720)

// Cadence Quiet Premium Palette (#09090B canvas, #121214/#19191D/#202025 surfaces, #8DB7FF accent)
val AppBlackBase = DarkCadenceColors.canvas
val GlacierAbyss = DarkCadenceColors.surface1
val GlacierOcean = DarkCadenceColors.surface2
val MintGlowAccent = DarkCadenceColors.accent
val TealContainerTint = DarkCadenceColors.surface3
val OnTealPrimary = DarkCadenceColors.onPrimaryCta
val SurfacePrimaryCta = DarkCadenceColors.primaryCta
val OnPrimaryCta = DarkCadenceColors.onPrimaryCta
val IceCyan = DarkCadenceColors.accent
val IceMintSecondary = IceCyan
val MintFrostWhite = DarkCadenceColors.textPrimary
val SuccessMint = DarkCadenceColors.success
val GlacierSky = MintGlowAccent
val GlacierIce = DarkCadenceColors.textSecondary
val GlacierWhite = DarkCadenceColors.textPrimary

// Semantic aliases preserved across screens
val BgBlack = AppBlackBase
val SurfaceDark = GlacierAbyss
val SurfaceElevated = GlacierOcean
val AccentAmber = DarkCadenceColors.warning
val TextPrimary = GlacierWhite
val TextSecondary = GlacierIce
val DividerSubtle = DarkCadenceColors.divider

val PlusJakartaDisplayFamily = CadenceDisplayFamily
val InterBodyFamily = CadenceInterfaceFamily

object OshoColors {
  val CanvasObsidian = DarkCadenceColors.canvas
  val SurfaceCardL1 = DarkCadenceColors.surface1
  val SurfaceElevatedL2 = DarkCadenceColors.surface2
  val SurfaceSheetL3 = DarkCadenceColors.surface3
  val SurfaceGroupRow = DarkCadenceColors.surface1
  val SurfaceControlTint = DarkCadenceColors.surface3
  val DividerHairline = DarkCadenceColors.divider
  val TopSpecularRim = DarkCadenceColors.divider
  val AccentPrimary = DarkCadenceColors.primaryCta
  val AccentGlow = DarkCadenceColors.accent
  val AccentGlowSoft = DarkCadenceColors.accentMuted
  val AccentContainerTeal = DarkCadenceColors.surface3
  val OnPrimaryTeal = DarkCadenceColors.onPrimaryCta
  val OnAccentPrimary = DarkCadenceColors.onPrimaryCta
  val IceCyanTint = DarkCadenceColors.accent
  val MintFrost = DarkCadenceColors.textPrimary
  val TextPrimary = DarkCadenceColors.textPrimary
  val TextSecondary = DarkCadenceColors.textSecondary
  val TextTertiary = DarkCadenceColors.textMuted
  val DestructiveCoral = DarkCadenceColors.error
  val SuccessEmerald = DarkCadenceColors.success
  val OfflineAmber = DarkCadenceColors.warning
  val BannerOfflineBg = DarkCadenceColors.surface2
  val BannerInfoBg = DarkCadenceColors.surface1
  val SnackbarBg = DarkCadenceColors.surface2
  val ArtworkHairline = DarkCadenceColors.divider
}

object OshoSpacing {
  val Space4 = DefaultCadenceSpacing.space4
  val Space8 = DefaultCadenceSpacing.space8
  val Space12 = DefaultCadenceSpacing.space12
  val Space16 = DefaultCadenceSpacing.space16
  val Space20 = DefaultCadenceSpacing.space20
  val Space24 = DefaultCadenceSpacing.space24
  val Space32 = DefaultCadenceSpacing.space32
  val Micro = Space4
  val RowGap = Space8
  val ItemGap = Space12
  val HeaderToContent = Space12
  val CardPad = Space12
  val ScreenGutter = DefaultCadenceSpacing.gutterPhone
  val HeroPad = Space16
  val BottomDockClearance = DefaultCadenceSpacing.bottomBreathingRoom
  val SectionGap = DefaultCadenceSpacing.sectionGap
  val LargeGap = Space32
}

object OshoRadius {
  val Thumb = DefaultCadenceShapes.artworkRadius
  val MiniThumb = DefaultCadenceShapes.artworkRadius
  val RowAction = DefaultCadenceShapes.controlRadius
  val Control = DefaultCadenceShapes.controlRadius
  val TransportKey = DefaultCadenceShapes.controlRadius
  val HeroSquircle = DefaultCadenceShapes.collectionRadius
  val HeroSquirclePlaying = DefaultCadenceShapes.cardRadius
  val Card = DefaultCadenceShapes.cardRadius
  val Hero = DefaultCadenceShapes.collectionRadius
  val SheetTop = DefaultCadenceShapes.sheetTopRadius
  val Chip = 999.dp
  val PlayButton = 36.dp
}

object OshoTypography {
  val pageTitle = DefaultCadenceTypography.pageTitle
  val sectionHeader = DefaultCadenceTypography.sectionTitle
  val heroTitle = DefaultCadenceTypography.display
  val rowTitle = DefaultCadenceTypography.mediaTitle
  val cardTitle = DefaultCadenceTypography.mediaTitle
  val buttonLabel = DefaultCadenceTypography.buttonLabel
  val chipLabel = DefaultCadenceTypography.chipLabel
  val body = DefaultCadenceTypography.body
  val meta = DefaultCadenceTypography.metadata
  val microBadge = DefaultCadenceTypography.microLabel
  val tabular = DefaultCadenceTypography.numeric
}

@Composable
fun CadenceTheme(content: @Composable () -> Unit) {
  CadenceThemeProvider(content = content)
}

object OshoMotion {
  val CrispEase: Easing = CadenceMotion.CrispEase
  val ExitEase: Easing = CadenceMotion.ExitEase
  val PressSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 580f)
  val DetentSpring = spring<Float>(dampingRatio = 0.92f, stiffness = 460f)
  val SheetSpring = spring<Float>(dampingRatio = 0.95f, stiffness = 450f)
  val SheetEnterSpring = spring<IntOffset>(dampingRatio = 0.94f, stiffness = 460f)
  val DetailPushSpring = spring<IntOffset>(dampingRatio = 0.96f, stiffness = 480f)
  val ListSpring = spring<IntOffset>(dampingRatio = 0.94f, stiffness = 460f)
  val LayoutSizeSpring = spring<IntSize>(dampingRatio = 1.0f, stiffness = 400f)
  const val FastFadeMs = CadenceMotion.StateMs
  const val TabEnterMs = CadenceMotion.TabSwitchMs
  const val TabExitMs = CadenceMotion.StateMs
  const val NowPlayingEnterMs = CadenceMotion.PlayerOpenMs
  const val NowPlayingExitMs = CadenceMotion.PlayerCloseMs
  const val ColorMorphMs = CadenceMotion.StateMs
}

internal val DefaultArtworkGradient = listOf(GlacierOcean, GlacierAbyss, AppBlackBase)

private val artworkPaletteCache = object : LruCache<String, List<Color>>(120) {}

private fun extractDarkSwatchColors(bitmap: Bitmap): List<Color> {
  val scaled =
    if (bitmap.width > 32 || bitmap.height > 32) {
      Bitmap.createScaledBitmap(bitmap, 24, 24, true)
    } else bitmap

  val hsl = FloatArray(3)
  var bestScore = -1f
  var bestColor = GlacierOcean.toArgb()

  // Hue buckets (12 x 30 deg) to pick dominant vibrant cover color rather than black/white borders
  val bucketWeight = FloatArray(12)
  val bucketHueSum = FloatArray(12)
  val bucketSatSum = FloatArray(12)
  val bucketLumSum = FloatArray(12)
  val bucketCount = IntArray(12)

  val w = scaled.width
  val h = scaled.height
  for (y in 2 until (h - 2).coerceAtLeast(3)) {
    for (x in 2 until (w - 2).coerceAtLeast(3)) {
      val px = scaled.getPixel(x, y)
      if ((px ushr 24) < 128) continue
      ColorUtils.colorToHSL(px, hsl)
      val sat = hsl[1]
      val lum = hsl[2]
      if (lum < 0.08f || lum > 0.92f) continue
      val bucket = ((hsl[0] / 30f).toInt()).coerceIn(0, 11)
      val chromaBoost = 0.35f + sat * 1.4f
      val midLumWeight = 1f - kotlin.math.abs(lum - 0.45f)
      val weight = chromaBoost * midLumWeight
      bucketWeight[bucket] += weight
      bucketHueSum[bucket] += hsl[0] * weight
      bucketSatSum[bucket] += sat * weight
      bucketLumSum[bucket] += lum * weight
      bucketCount[bucket]++
    }
  }

  if (scaled !== bitmap) scaled.recycle()

  var bestBucket = -1
  for (i in 0 until 12) {
    if (bucketCount[i] > 0 && bucketWeight[i] > bestScore) {
      bestScore = bucketWeight[i]
      bestBucket = i
    }
  }
  if (bestBucket < 0 || bestScore <= 0f) return DefaultArtworkGradient

  val totalW = bucketWeight[bestBucket]
  val domHue = (bucketHueSum[bestBucket] / totalW).coerceIn(0f, 360f)
  val domSat = (bucketSatSum[bestBucket] / totalW).coerceIn(0.04f, 0.20f)
  val domLum = (bucketLumSum[bestBucket] / totalW).coerceIn(0.10f, 0.17f)

  bestColor = ColorUtils.HSLToColor(floatArrayOf(domHue, domSat, domLum))
  val seed = Color(bestColor)
  val tonalScheme =
    runCatching {
        dynamicColorScheme(
          seedColor = seed,
          isDark = true,
          isAmoled = false,
          style = PaletteStyle.TonalSpot,
        )
      }
      .getOrNull()
  val top = tonalScheme?.let { lerp(seed, it.primaryContainer, 0.35f) } ?: seed
  val mid =
    tonalScheme?.let { lerp(it.surface, AppBlackBase, 0.56f) } ?: lerp(top, AppBlackBase, 0.56f)
  return listOf(top, mid, AppBlackBase)
}

@Composable
fun rememberDynamicArtworkColors(imageUrl: String?): List<Color> {
  if (imageUrl.isNullOrBlank()) return DefaultArtworkGradient
  val cached = artworkPaletteCache.get(imageUrl)
  var palette by remember(imageUrl) { mutableStateOf(cached ?: DefaultArtworkGradient) }
  val context = LocalContext.current

  LaunchedEffect(imageUrl) {
    artworkPaletteCache.get(imageUrl)?.let {
      palette = it
      return@LaunchedEffect
    }
    val bmpPair =
      withContext(Dispatchers.IO) {
        runCatching {
            val loader = Coil.imageLoader(context)
            // Fast-path: extract swatch from already-cached bitmap if possible (0 disk/network
            // work)
            val cachedMem =
              paletteProbeSizes.firstNotNullOfOrNull { sz ->
                loader.memoryCache?.get(MemoryCache.Key("${imageUrl}_$sz"))?.bitmap
              }
            if (cachedMem != null) {
              if (cachedMem.config != Bitmap.Config.HARDWARE) {
                return@runCatching cachedMem to false
              }
              val softCopy = runCatching { cachedMem.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
              if (softCopy != null) return@runCatching softCopy to true
            }
            val req =
              ImageRequest.Builder(context)
                .data(imageUrl)
                .size(48)
                .precision(Precision.INEXACT)
                .memoryCacheKey("swatch_${imageUrl}_48")
                .diskCacheKey(imageUrl)
                .allowHardware(false)
                .build()
            val res = loader.execute(req) as? SuccessResult ?: return@runCatching null
            (res.drawable as? BitmapDrawable)?.bitmap?.let { it to false }
          }
          .getOrNull()
      }
    val extracted =
      bmpPair?.let { (bmp, isTempCopy) ->
        withContext(kotlinx.coroutines.Dispatchers.Default) {
          try {
            runCatching { extractDarkSwatchColors(bmp) }.getOrNull()
          } finally {
            if (isTempCopy) bmp.recycle()
          }
        }
      }
    if (extracted != null) {
      artworkPaletteCache.put(imageUrl, extracted)
      palette = extracted
    }
  }
  return palette
}

suspend fun prewarmDynamicArtworkColors(context: android.content.Context, imageUrl: String?) {
  if (imageUrl.isNullOrBlank() || artworkPaletteCache.get(imageUrl) != null) return
  if (!inFlightPalettePrewarms.add(imageUrl)) return
  try {
    withContext(Dispatchers.IO) {
      runCatching {
        val loader = Coil.imageLoader(context)
        val cachedMem =
          paletteProbeSizes.firstNotNullOfOrNull { sz ->
            loader.memoryCache?.get(MemoryCache.Key("${imageUrl}_$sz"))?.bitmap
          }
        if (cachedMem != null) {
          val softBmp =
            if (cachedMem.config != Bitmap.Config.HARDWARE) cachedMem
            else runCatching { cachedMem.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
          if (softBmp != null) {
            try {
              artworkPaletteCache.put(imageUrl, extractDarkSwatchColors(softBmp))
              return@runCatching
            } finally {
              if (softBmp !== cachedMem) softBmp.recycle()
            }
          }
        }
        val req =
          ImageRequest.Builder(context)
            .data(imageUrl)
            .size(48)
            .precision(Precision.INEXACT)
            .memoryCacheKey("swatch_${imageUrl}_48")
            .diskCacheKey(imageUrl)
            .allowHardware(false)
            .build()
        val res = loader.execute(req) as? SuccessResult ?: return@runCatching
        val bmp = (res.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching
        artworkPaletteCache.put(imageUrl, extractDarkSwatchColors(bmp))
      }
    }
  } finally {
    inFlightPalettePrewarms.remove(imageUrl)
  }
}
