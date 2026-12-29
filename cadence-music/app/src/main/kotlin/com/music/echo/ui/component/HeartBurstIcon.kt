package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.LocalReducedMotion
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.utils.DevicePerformanceGovernor
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HeartBurstIcon(
  isLiked: Boolean,
  modifier: Modifier = Modifier,
  iconSize: Dp = 24.dp,
  likedColor: Color = Color(0xFFFF4081), // Pink color
  unlikedColor: Color = LocalContentColor.current,
) {
  val effectiveLikedColor =
    if (
      androidx.compose.material3.MaterialTheme.isNothingTheme && likedColor == Color(0xFFFF4081)
    ) {
      NothingRed
    } else {
      likedColor
    }
  val reducedMotion = LocalReducedMotion.current
  val perfState by DevicePerformanceGovernor.state.collectAsStateWithLifecycle()
  val burstAnim = remember { Animatable(0f) }
  var wasLiked by remember { mutableStateOf(isLiked) }

  LaunchedEffect(isLiked, reducedMotion) {
    if (isLiked && !wasLiked && !reducedMotion) {
      burstAnim.snapTo(0f)
      burstAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = echo.music.iad1tya.ui.theme.CadenceMotion.ContentCrossfadeMs, easing = LinearOutSlowInEasing),
      )
    }
    wasLiked = isLiked
  }

  val heartPainter = painterResource(id = R.drawable.favorite)
  val borderHeartPainter = painterResource(id = R.drawable.favorite_border)
  val particleColorFilter =
    remember(effectiveLikedColor) { ColorFilter.tint(effectiveLikedColor) }

  Box(contentAlignment = Alignment.Center, modifier = modifier) {
    // Draw the bursting particles (skipped on LOW tier / reduced motion)
    if (perfState.allowParticles && !reducedMotion && burstAnim.value > 0f && burstAnim.value < 1f) {
      Canvas(modifier = Modifier.size(iconSize * 2.5f)) {
        val progress = burstAnim.value
        val alpha = (1f - progress).coerceIn(0f, 1f)
        val particleCount = 6
        val center = Offset(size.width / 2, size.height / 2)
        val maxRadius = size.width / 2.2f

        for (i in 0 until particleCount) {
          val angle = (i * (360f / particleCount)) * (Math.PI / 180f)
          val currentRadius = maxRadius * progress
          val x = center.x + cos(angle).toFloat() * currentRadius
          val y = center.y + sin(angle).toFloat() * currentRadius
          val particleSize = (size.width * 0.25f) * (1f - progress * 0.3f)

          translate(left = x - particleSize / 2, top = y - particleSize / 2) {
            with(heartPainter) {
              draw(
                size = Size(particleSize, particleSize),
                alpha = alpha,
                colorFilter = particleColorFilter,
              )
            }
          }
        }
      }
    }

    // Main Icon: GPU graphicsLayer scale (zero measure/layout thrashing per frame)
    Icon(
      painter = if (isLiked) heartPainter else borderHeartPainter,
      contentDescription = null,
      tint = if (isLiked) effectiveLikedColor else unlikedColor,
      modifier =
        Modifier.size(iconSize).graphicsLayer {
          val v = burstAnim.value
          val scale =
            if (burstAnim.isRunning) {
              if (v < 0.3f) 1f + v else 1.3f - (v - 0.3f) * 0.4f
            } else {
              1f
            }
          scaleX = scale
          scaleY = scale
        },
    )
  }
}
