package echo.music.iad1tya.ui.component

import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class AmbientParticle(
  val xFrac: Float,
  val yFrac: Float,
  val radiusDp: Float,
  val alpha: Float,
  val speed: Float,
  val phase: Float,
  val color: Color,
)

private data class AmbientRibbon(
  val yFrac: Float,
  val ampFrac: Float,
  val freq: Float,
  val speed: Float,
  val phase: Float,
  val strokeDp: Float,
  val colorA: Color,
  val colorB: Color,
  val opacity: Float,
)

private val BaseObsidian = Color(0xFF121212)
private val AuroraIndigo = Color(0xFF3B1B7A)
private val AuroraViolet = Color(0xFF7C3AED)
private val AuroraEmerald = Color(0xFF1ED760)

/**
 * Shared frame clock driving ambient hero animations at display refresh rate (60/120fps).
 * Respects system animator duration scale (returns static t=0 when animations are disabled).
 */
@Composable
fun rememberAmbientTimeSeconds(): Float {
  val budget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
  val animationsEnabled =
    budget.allowAnimatedGlow &&
      !budget.isPlayerSheetOpen &&
      budget.isLifecycleStarted &&
      !budget.isReducedMotion

  var timeSec by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(animationsEnabled) {
    if (!animationsEnabled) {
      timeSec = 0f
      return@LaunchedEffect
    }
    var startNanos = 0L
    while (true) {
      withFrameNanos { frameNanos ->
        if (startNanos == 0L) startNanos = frameNanos
        timeSec = ((frameNanos - startNanos) / 1_000_000_000.0).toFloat()
      }
    }
  }
  return timeSec
}

/**
 * Native Jetpack Compose recreation of the cadenceplay.vercel.app hero background:
 * - Soft drifting indigo / violet / emerald aurora pools
 * - 5 luminous flowing wave ribbons with additive glow
 * - ~72 twinkling floating star/bokeh dust particles
 * - Seamless fade to deep obsidian behind the bottom CTA buttons
 */
@Composable
fun CadenceAmbientBackdrop(
  timeSec: Float,
  spotifySpotlight: Boolean,
  modifier: Modifier = Modifier,
) {
  val particles = remember(spotifySpotlight) {
    val rng = Random(42_1337)
    val palette =
      if (spotifySpotlight) {
        listOf(
          Color(0xFF1ED760),
          Color(0xFF6EE7B7),
          Color(0xFFC084FC),
          Color(0xFFE9D5FF),
        )
      } else {
        listOf(
          Color(0xFFC084FC),
          Color(0xFFA855F7),
          Color(0xFF1ED760),
          Color(0xFFE9D5FF),
        )
      }
    List(72) {
      AmbientParticle(
        xFrac = rng.nextFloat(),
        yFrac = rng.nextFloat() * 0.86f,
        radiusDp = 1.0f + rng.nextFloat() * 2.2f,
        alpha = 0.20f + rng.nextFloat() * 0.55f,
        speed = 0.22f + rng.nextFloat() * 0.45f,
        phase = rng.nextFloat() * (2f * PI.toFloat()),
        color = palette[rng.nextInt(palette.size)],
      )
    }
  }

  val ribbons = remember(spotifySpotlight) {
    if (spotifySpotlight) {
      listOf(
        AmbientRibbon(0.46f, 0.042f, 1.35f, 0.60f, 0.0f, 2.2f, Color(0xFF1ED760), Color(0xFF6EE7B7), 0.55f),
        AmbientRibbon(0.39f, 0.052f, 1.05f, 0.46f, 1.7f, 2.8f, Color(0xFF0E6B3D), Color(0xFF1ED760), 0.42f),
        AmbientRibbon(0.54f, 0.036f, 1.65f, 0.78f, 3.1f, 1.8f, Color(0xFF6EE7B7), Color(0xFFA855F7), 0.36f),
        AmbientRibbon(0.31f, 0.046f, 0.95f, 0.38f, 4.4f, 3.0f, Color(0xFFA855F7), Color(0xFF1ED760), 0.24f),
        AmbientRibbon(0.61f, 0.034f, 1.25f, 0.52f, 2.2f, 2.0f, Color(0xFF10B981), Color(0xFF3B1B7A), 0.28f),
      )
    } else {
      listOf(
        AmbientRibbon(0.43f, 0.042f, 1.35f, 0.65f, 0.0f, 2.2f, Color(0xFFA855F7), Color(0xFF1ED760), 0.55f),
        AmbientRibbon(0.36f, 0.052f, 1.05f, 0.48f, 1.8f, 2.8f, Color(0xFF7C3AED), Color(0xFFC084FC), 0.44f),
        AmbientRibbon(0.51f, 0.036f, 1.65f, 0.82f, 3.1f, 1.7f, Color(0xFF1ED760), Color(0xFF6EE7B7), 0.48f),
        AmbientRibbon(0.28f, 0.046f, 0.92f, 0.36f, 4.4f, 3.2f, Color(0xFFC084FC), Color(0xFF1ED760), 0.30f),
        AmbientRibbon(0.58f, 0.038f, 1.28f, 0.58f, 2.3f, 1.9f, Color(0xFF5B2BE0), Color(0xFF1ED760), 0.36f),
      )
    }
  }

  val ribbonPaths = remember(ribbons.size) { List(ribbons.size) { Path() } }

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val density = this.density

    drawRect(color = BaseObsidian)

    // Drifting aurora radial washes
    val p1 = Offset(
      x = w * (0.26f + sin(timeSec * 0.22f) * 0.08f),
      y = h * (0.22f + cos(timeSec * 0.18f) * 0.05f),
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          (if (spotifySpotlight) Color(0xFF0B5D35) else AuroraIndigo).copy(alpha = 0.58f),
          Color.Transparent,
        ),
        center = p1,
        radius = w * 0.95f,
      ),
      radius = w * 0.95f,
      center = p1,
    )

    val p2 = Offset(
      x = w * (0.78f + cos(timeSec * 0.19f) * 0.07f),
      y = h * (0.40f + sin(timeSec * 0.24f) * 0.05f),
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          AuroraEmerald.copy(alpha = if (spotifySpotlight) 0.26f else 0.18f),
          Color.Transparent,
        ),
        center = p2,
        radius = w * 0.85f,
      ),
      radius = w * 0.85f,
      center = p2,
    )

    val p3 = Offset(
      x = w * (0.62f + sin(timeSec * 0.14f + 1.4f) * 0.07f),
      y = h * (0.26f + cos(timeSec * 0.16f) * 0.05f),
    )
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          AuroraViolet.copy(alpha = if (spotifySpotlight) 0.16f else 0.26f),
          Color.Transparent,
        ),
        center = p3,
        radius = w * 0.72f,
      ),
      radius = w * 0.72f,
      center = p3,
    )

    // 5 luminous flowing wave ribbons (preallocated Path objects, zero per-frame allocs)
    val steps = 40
    ribbons.forEachIndexed { idx, ribbon ->
      val path = ribbonPaths[idx]
      path.reset()
      val baseY = h * ribbon.yFrac
      val amp = h * ribbon.ampFrac
      val freqRad = ribbon.freq * (2f * PI.toFloat())
      val phaseShift = timeSec * ribbon.speed + ribbon.phase

      for (i in 0..steps) {
        val u = i.toFloat() / steps
        val x = u * w
        val wave =
          sin(u * freqRad - phaseShift) * amp +
            sin(u * freqRad * 1.9f + phaseShift * 0.65f) * (amp * 0.28f)
        val y = baseY + wave
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
      }

      val brush = Brush.horizontalGradient(
        colorStops = arrayOf(
          0.0f to Color.Transparent,
          0.14f to ribbon.colorA.copy(alpha = ribbon.opacity),
          0.52f to ribbon.colorB.copy(alpha = ribbon.opacity),
          0.86f to ribbon.colorA.copy(alpha = ribbon.opacity * 0.9f),
          1.0f to Color.Transparent,
        ),
        startX = 0f,
        endX = w,
      )

      // Outer soft bloom glow stroke
      drawPath(
        path = path,
        brush = brush,
        alpha = 0.36f,
        style = Stroke(
          width = ribbon.strokeDp * 4.8f * density,
          cap = StrokeCap.Round,
          join = StrokeJoin.Round,
        ),
        blendMode = BlendMode.Plus,
      )
      // Crisp bright inner core stroke
      drawPath(
        path = path,
        brush = brush,
        alpha = 0.92f,
        style = Stroke(
          width = ribbon.strokeDp * density,
          cap = StrokeCap.Round,
          join = StrokeJoin.Round,
        ),
        blendMode = BlendMode.Plus,
      )
    }

    // Floating dust / bokeh particles
    for (pt in particles) {
      val driftY = sin(timeSec * pt.speed + pt.phase) * h * 0.022f
      val driftX = cos(timeSec * pt.speed * 0.72f + pt.phase * 1.3f) * w * 0.020f
      val cx = pt.xFrac * w + driftX
      val cy = pt.yFrac * h + driftY
      val twinkle = 0.62f + 0.38f * sin(timeSec * pt.speed * 1.55f + pt.phase)
      val r = pt.radiusDp * density
      val a = (pt.alpha * twinkle).coerceIn(0f, 1f)

      // Soft halo
      drawCircle(
        color = pt.color.copy(alpha = a * 0.28f),
        radius = r * 2.8f,
        center = Offset(cx, cy),
        blendMode = BlendMode.Plus,
      )
      // Bright dot core
      drawCircle(
        color = pt.color.copy(alpha = a),
        radius = r,
        center = Offset(cx, cy),
        blendMode = BlendMode.Plus,
      )
    }

    // Clean bottom vignette fade so action pills stay super crisp & legible
    drawRect(
      brush = Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to Color.Transparent,
          0.56f to Color.Transparent,
          0.80f to BaseObsidian.copy(alpha = 0.78f),
          1.0f to BaseObsidian,
        ),
      ),
    )
  }
}

/**
 * Sculpted floating 3D glass Play-Wave mark using the exact Bezier curves from HeroScene3D.tsx:
 * - Violet frosted-glass top lobe with lavender bevel rim & white edge glints
 * - Emerald frosted-glass bottom lobe with cyan-mint bevel rim & white edge glints
 * - Subtle extrusion thickness, ambient float bob, and smooth 3D perspective tilt
 */
@Composable
fun FloatingPlayWaveMark(
  timeSec: Float,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current.density
  val (topPath, bottomPath) = remember {
    val top = Path().apply {
      moveTo(10f, 16.5f)
      cubicTo(10f, 7.2f, 20.1f, 1.6f, 28.1f, 6.3f)
      lineTo(85.5f, 39.7f)
      cubicTo(87.8f, 41.0f, 89.4f, 42.8f, 90.2f, 44.8f)
      cubicTo(75.2f, 52.8f, 64.5f, 60.5f, 52.8f, 56.5f)
      cubicTo(40.5f, 52.2f, 31.5f, 36.8f, 10f, 44.5f)
      close()
    }
    val bottom = Path().apply {
      moveTo(10f, 54.8f)
      cubicTo(30.8f, 46.8f, 40.2f, 61.6f, 53.0f, 66.2f)
      cubicTo(66.2f, 70.9f, 77.2f, 62.4f, 90.8f, 53.8f)
      cubicTo(90.4f, 56.8f, 88.6f, 59.6f, 85.5f, 61.4f)
      lineTo(28.1f, 94.7f)
      cubicTo(20.1f, 99.4f, 10f, 93.8f, 10f, 84.5f)
      close()
    }
    top to bottom
  }

  val bobY = sin(timeSec * 1.15f) * 8f * density
  val rotY = -12f + sin(timeSec * 0.72f) * 9f
  val rotX = 6f + cos(timeSec * 0.58f) * 4.5f
  val shimmer = 0.5f + 0.5f * sin(timeSec * 1.4f)

  Box(
    modifier = modifier.graphicsLayer {
      translationY = bobY
      rotationY = rotY
      rotationX = rotX
      cameraDistance = 14f * density
    },
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val s = minOf(size.width, size.height) / 100f
      val ox = (size.width - 100f * s) / 2f
      val oy = (size.height - 100f * s) / 2f

      // Ambient glow behind mark
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            Color(0xFFA855F7).copy(alpha = 0.28f + shimmer * 0.08f),
            Color(0xFF1ED760).copy(alpha = 0.14f),
            Color.Transparent,
          ),
          center = Offset(size.width * 0.48f, size.height * 0.48f),
          radius = size.minDimension * 0.62f,
        ),
        radius = size.minDimension * 0.62f,
        center = Offset(size.width * 0.48f, size.height * 0.48f),
      )

      translate(left = ox, top = oy) {
        scale(scale = s, pivot = Offset.Zero) {
          // 1. Subtle 3D extrusion depth layers behind top & bottom lobes
          for (layer in 4 downTo 1) {
            val dx = layer * 1.35f
            val dy = layer * 0.55f
            translate(left = dx, top = dy) {
              drawPath(
                path = topPath,
                color = Color(0xFF1B0E36).copy(alpha = 0.55f),
              )
              drawPath(
                path = bottomPath,
                color = Color(0xFF0A1F1B).copy(alpha = 0.55f),
              )
            }
          }

          // 2. Frosted dark-glass top lobe (Violet)
          drawPath(
            path = topPath,
            brush = Brush.linearGradient(
              colors = listOf(
                Color(0xEE2B1650),
                Color(0xEA3B1B7A),
                Color(0xE01F1238),
              ),
              start = Offset(10f, 6f),
              end = Offset(90f, 56f),
            ),
          )
          // Subtle inner violet sheen sweep
          drawPath(
            path = topPath,
            brush = Brush.radialGradient(
              colors = listOf(
                Color(0xFFC084FC).copy(alpha = 0.24f + shimmer * 0.10f),
                Color.Transparent,
              ),
              center = Offset(28f + shimmer * 16f, 20f),
              radius = 52f,
            ),
          )

          // 3. Frosted dark-glass bottom lobe (Emerald)
          drawPath(
            path = bottomPath,
            brush = Brush.linearGradient(
              colors = listOf(
                Color(0xEE0F2925),
                Color(0xEA0E3D2E),
                Color(0xE00A1916),
              ),
              start = Offset(10f, 50f),
              end = Offset(88f, 94f),
            ),
          )
          drawPath(
            path = bottomPath,
            brush = Brush.radialGradient(
              colors = listOf(
                Color(0xFF1ED760).copy(alpha = 0.22f + (1f - shimmer) * 0.08f),
                Color.Transparent,
              ),
              center = Offset(55f - shimmer * 14f, 70f),
              radius = 48f,
            ),
          )

          // 4. Outer Fresnel bloom rims
          val topRimBrush = Brush.linearGradient(
            colors = listOf(
              Color(0xFFE9D5FF),
              Color(0xFFA855F7),
              Color(0xFF6EE7B7),
            ),
            start = Offset(8f, 6f),
            end = Offset(92f, 52f),
          )
          val bottomRimBrush = Brush.linearGradient(
            colors = listOf(
              Color(0xFF6EE7B7),
              Color(0xFF1ED760),
              Color(0xFFC4B5FD),
            ),
            start = Offset(10f, 90f),
            end = Offset(92f, 54f),
          )

          drawPath(
            path = topPath,
            brush = topRimBrush,
            alpha = 0.42f,
            style = Stroke(width = 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = BlendMode.Plus,
          )
          drawPath(
            path = bottomPath,
            brush = bottomRimBrush,
            alpha = 0.36f,
            style = Stroke(width = 4.6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            blendMode = BlendMode.Plus,
          )

          // 5. Crisp precision glass bevel edge
          drawPath(
            path = topPath,
            brush = topRimBrush,
            alpha = 0.92f,
            style = Stroke(width = 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
          drawPath(
            path = bottomPath,
            brush = bottomRimBrush,
            alpha = 0.88f,
            style = Stroke(width = 1.65f, cap = StrokeCap.Round, join = StrokeJoin.Round),
          )

          // 6. Specular white edge highlights matching website hero gleam
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                Color.White.copy(alpha = 0.72f + shimmer * 0.2f),
                Color.Transparent,
              ),
              center = Offset(31f, 52f),
              radius = 9f,
            ),
            radius = 9f,
            center = Offset(31f, 52f),
            blendMode = BlendMode.Plus,
          )
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                Color.White.copy(alpha = 0.55f + (1f - shimmer) * 0.2f),
                Color.Transparent,
              ),
              center = Offset(82f, 41f),
              radius = 8f,
            ),
            radius = 8f,
            center = Offset(82f, 41f),
            blendMode = BlendMode.Plus,
          )
        }
      }
    }
  }
}
