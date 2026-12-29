package echo.music.iad1tya.ui.screens.ambient

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AmbientGlowBackground(mediaMetadata: MediaMetadata?, modifier: Modifier = Modifier) {
  val isNothing = MaterialTheme.isNothingTheme
  var gradientColors by remember { mutableStateOf<List<Color>>(emptyList()) }
  val context = LocalContext.current

  LaunchedEffect(mediaMetadata?.id, isNothing) {
    if (isNothing) return@LaunchedEffect
    val currentMetadata = mediaMetadata ?: return@LaunchedEffect
    val url = currentMetadata.thumbnailUrl ?: return@LaunchedEffect

    withContext(Dispatchers.IO) {
      val request =
        ImageRequest.Builder(context).data(url).size(100, 100).allowHardware(false).build()

      val result = runCatching { context.imageLoader.execute(request) }.getOrNull()
      if (result != null) {
        val bitmap = result.image?.toBitmap()
        if (bitmap != null) {
          val fallbackColor = Color(0xFF181818).toArgb()
          val palette =
            Palette.from(bitmap).maximumColorCount(8).resizeBitmapArea(100 * 100).generate()

          val extractedColors =
            listOfNotNull(
                palette.getVibrantColor(fallbackColor).let { Color(it) },
                palette.getLightVibrantColor(fallbackColor).let { Color(it) },
                palette.getDarkVibrantColor(fallbackColor).let { Color(it) },
                palette.getMutedColor(fallbackColor).let { Color(it) },
                palette.getLightMutedColor(fallbackColor).let { Color(it) },
                palette.getDarkMutedColor(fallbackColor).let { Color(it) },
              )
              .distinct()
              .map {
                echo.music.iad1tya.ui.theme.PlayerColorExtractor.clampForWhiteTextContrast(
                  it,
                  maxLuminance = 0.20f,
                )
              }

          withContext(Dispatchers.Main) { gradientColors = extractedColors }
        }
      }
    }
  }

  if (isNothing) {
    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.nothing.canvas))
    return
  }

  AnimatedContent(
    targetState = gradientColors,
    transitionSpec = { fadeIn(tween(1200)) togetherWith fadeOut(tween(1200)) },
    label = "GlowAnimatedContent",
    modifier = modifier,
  ) { colors ->
    if (colors.isNotEmpty()) {
      val budget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
      val progressState =
        if (budget.allowAnimatedGlow && !budget.isPlayerSheetOpen && budget.isLifecycleStarted && !budget.isReducedMotion) {
          val infiniteTransition = rememberInfiniteTransition(label = "GlowAnimation")
          infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
              infiniteRepeatable(
                animation = tween(20000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
              ),
            label = "glowProgress",
          )
        } else {
          androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        }

      val fallbackGlow = Color(0xFF181818)
      val alphas = androidx.compose.runtime.remember { floatArrayOf(0.85f, 0.80f, 0.75f, 0.70f, 0.65f, 0.60f) }
      val unitBrushes =
        androidx.compose.runtime.remember(colors, fallbackGlow) {
          Array(6) { idx ->
            val c = colors.getOrElse(idx % colors.size) { fallbackGlow }
            val a = alphas[idx]
            Brush.radialGradient(
              colors = listOf(c.copy(alpha = a), c.copy(alpha = a * 0.52f), Color.Transparent),
              center = Offset.Zero,
              radius = 1f,
            )
          }
        }
      val baseCanvasColor = MaterialTheme.colorScheme.background
      Box(
        modifier =
          Modifier.fillMaxSize().drawWithCache {
            val width = size.width
            val height = size.height
            val tau = (2.0 * kotlin.math.PI).toFloat()
            fun osc(p: Float, min: Float, max: Float, phase: Float): Float {
              val v = kotlin.math.sin(tau * (p + phase))
              return min + (max - min) * ((v + 1f) * 0.5f)
            }

            onDrawBehind {
              val p = progressState.value
              drawRect(color = baseCanvasColor)
              val params =
                arrayOf(
                  floatArrayOf(osc(p, 0.0f, 1.0f, 0.00f), osc(p, 0.0f, 0.5f, 0.07f), osc(p, 0.8f, 1.6f, 0.12f)),
                  floatArrayOf(osc(p, 1.0f, 0.0f, 0.20f), osc(p, 0.5f, 1.0f, 0.25f), osc(p, 0.7f, 1.5f, 0.18f)),
                  floatArrayOf(osc(p, 0.2f, 0.8f, 0.33f), osc(p, 0.8f, 0.2f, 0.36f), osc(p, 0.6f, 1.4f, 0.29f)),
                  floatArrayOf(osc(p, 0.3f, 0.7f, 0.44f), osc(p, 0.2f, 0.8f, 0.41f), osc(p, 0.9f, 1.7f, 0.47f)),
                  floatArrayOf(osc(p, 0.4f, 0.6f, 0.55f), osc(p, 0.0f, 1.0f, 0.51f), osc(p, 0.7f, 1.5f, 0.58f)),
                  floatArrayOf(osc(p, 0.0f, 1.0f, 0.66f), osc(p, 0.5f, 0.7f, 0.62f), osc(p, 0.8f, 1.8f, 0.69f)),
                )
              for (i in 0 until 6) {
                val cx = width * params[i][0]
                val cy = height * params[i][1]
                val rad = width * params[i][2]
                drawContext.canvas.save()
                drawContext.transform.translate(left = cx, top = cy)
                drawContext.transform.scale(scaleX = rad, scaleY = rad, pivot = Offset.Zero)
                drawCircle(brush = unitBrushes[i], radius = 1f, center = Offset.Zero)
                drawContext.canvas.restore()
              }
            }
          },
      )
    } else {
      // Fallback background matching active canvas (prevents transparent hole while artwork loads)
      Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    }
  }
}
