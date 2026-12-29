package echo.music.iad1tya.ui.island

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.graphics.ColorUtils
import echo.music.iad1tya.constants.EnableHapticsKey
import echo.music.iad1tya.utils.dataStore
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class IslandState(
  val title: String = "",
  val artist: String = "",
  val artwork: Bitmap? = null,
  val accentColor: Int = Color.parseColor("#1A202C"),
  val isPlaying: Boolean = false,
  val isLiked: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
)

/**
 * Pure Kotlin hardware-accelerated Dynamic Island View rendered directly on [Canvas]
 * with zero Compose/Recomposer overhead in a background overlay window.
 */
@SuppressLint("ViewConstructor")
class DynamicIslandView(
  context: Context,
  private val onToggleExpand: () -> Unit,
  private val onCollapse: () -> Unit,
  private val onOpenApp: () -> Unit,
  private val onTogglePlayPause: () -> Unit,
  private val onPrev: () -> Unit,
  private val onNext: () -> Unit,
  private val onToggleLike: () -> Unit,
  private val onSeekTo: (Long) -> Unit,
) : View(context) {

  private val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
  private fun dp(v: Float): Float = v * density

  private var state = IslandState()
  private var geometry: IslandGeometry? = null

  // 0f = compact pill, 1f = expanded Fluid Cloud card
  var expandFraction: Float = 0f
    private set

  private var morphAnimator: ValueAnimator? = null
  private var wavePhase = 0f
  private var screenActive = true
  private var waveformRunning = false

  // Paints
  private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
  private val rimPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = dp(0.75f)
      color = Color.argb(46, 255, 255, 255)
    }
  private val artClipPath = Path()
  private val cardPath = Path()
  private val rectF = RectF()
  private val artRect = RectF()
  private val iconPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      style = Paint.Style.FILL
    }
  private val circlePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      style = Paint.Style.FILL
    }
  private val trackPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(64, 255, 255, 255)
      strokeCap = Paint.Cap.ROUND
      strokeWidth = dp(3.5f)
    }
  private val activeTrackPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      strokeCap = Paint.Cap.ROUND
      strokeWidth = dp(3.5f)
    }
  private val wavePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      style = Paint.Style.FILL
    }
  private val titlePaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = dp(15f)
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
  private val artistPaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(204, 255, 255, 255)
      textSize = dp(12.5f)
    }
  private val timePaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(175, 255, 255, 255)
      textSize = dp(11f)
    }

  // Hitboxes in expanded state
  private val seekHitRect = RectF()
  private val likeHitRect = RectF()
  private val prevHitRect = RectF()
  private val playHitRect = RectF()
  private val nextHitRect = RectF()
  private val openHitRect = RectF()

  // Gesture state
  private var downX = 0f
  private var downY = 0f
  private var downTime = 0L
  private var seeking = false
  private var longPressTriggered = false
  @Volatile private var hapticsEnabled: Boolean = false
  private var prefsScope: CoroutineScope? = null
  private var hapticsCollectJob: Job? = null

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    prefsScope = scope
    hapticsCollectJob =
      scope.launch {
        context.dataStore.data
          .map { it[EnableHapticsKey] ?: false }
          .distinctUntilChanged()
          .collect { enabled -> hapticsEnabled = enabled }
      }
  }

  private fun performGatedHaptic(feedbackConstant: Int) {
    if (hapticsEnabled) {
      performHapticFeedback(feedbackConstant)
    }
  }

  private val longPressRunnable = Runnable {
    longPressTriggered = true
    performGatedHaptic(HapticFeedbackConstants.LONG_PRESS)
    onOpenApp()
  }

  private val waveTicker =
    object : Runnable {
      override fun run() {
        val allowGlow =
          echo.music.iad1tya.utils.DevicePerformanceGovernor.state.value.allowAnimatedGlow
        if (!screenActive || !state.isPlaying || expandFraction > 0.85f || !allowGlow) {
          waveformRunning = false
          return
        }
        wavePhase += 0.24f
        invalidate()
        postOnAnimation(this)
      }
    }

  init {
    setLayerType(LAYER_TYPE_HARDWARE, null)
  }

  fun setScreenActive(active: Boolean) {
    screenActive = active
    if (active) startWaveformIfNeeded() else removeCallbacks(waveTicker).also { waveformRunning = false }
  }

  fun updateGeometry(newGeometry: IslandGeometry) {
    geometry = newGeometry
    invalidate()
  }

  fun updateState(newState: IslandState) {
    state = newState
    startWaveformIfNeeded()
    invalidate()
  }

  fun animateTo(expanded: Boolean, onEnd: (() -> Unit)? = null) {
    morphAnimator?.cancel()
    val target = if (expanded) 1f else 0f
    morphAnimator =
      ValueAnimator.ofFloat(expandFraction, target).apply {
        duration = if (expanded) 340L else 240L
        interpolator = if (expanded) OvershootInterpolator(0.55f) else DecelerateInterpolator(1.6f)
        addUpdateListener { anim ->
          expandFraction = (anim.animatedValue as Float).coerceIn(0f, 1.04f)
          invalidate()
        }
        addListener(
          object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) {
              expandFraction = target
              startWaveformIfNeeded()
              invalidate()
              onEnd?.invoke()
            }
          },
        )
        start()
      }
  }

  private fun startWaveformIfNeeded() {
    if (screenActive && state.isPlaying && expandFraction < 0.85f && !waveformRunning) {
      waveformRunning = true
      postOnAnimation(waveTicker)
    }
  }

  override fun onDetachedFromWindow() {
    hapticsCollectJob?.cancel()
    hapticsCollectJob = null
    prefsScope?.cancel()
    prefsScope = null
    morphAnimator?.cancel()
    removeCallbacks(waveTicker)
    removeCallbacks(longPressRunnable)
    waveformRunning = false
    super.onDetachedFromWindow()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    val w = width.toFloat()
    val h = height.toFloat()
    if (w <= 0f || h <= 0f) return

    val t = expandFraction.coerceIn(0f, 1f)
    val cornerRadius = lerp(h / 2f, dp(28f), t)

    rectF.set(0f, 0f, w, h)
    cardPath.reset()
    cardPath.addRoundRect(rectF, cornerRadius, cornerRadius, Path.Direction.CW)

    // Smooth dark matte pill transitioning into subtle adaptive-tint Fluid Cloud card
    val baseDark = Color.BLACK
    val tintedTop = ColorUtils.blendARGB(Color.BLACK, state.accentColor, 0.55f)
    val tintedBottom = ColorUtils.blendARGB(Color.BLACK, state.accentColor, 0.30f)
    val cTop = ColorUtils.blendARGB(baseDark, tintedTop, t)
    val cBot = ColorUtils.blendARGB(baseDark, tintedBottom, t)
    bgPaint.shader = LinearGradient(0f, 0f, 0f, h, cTop, cBot, Shader.TileMode.CLAMP)
    canvas.drawPath(cardPath, bgPaint)
    canvas.drawPath(cardPath, rimPaint)

    if (t < 0.45f) {
      val compactAlpha = (1f - (t / 0.45f)).coerceIn(0f, 1f)
      drawCompactContent(canvas, w, h, compactAlpha)
    }
    if (t > 0.2f) {
      val expandedAlpha = ((t - 0.2f) / 0.8f).coerceIn(0f, 1f)
      drawExpandedContent(canvas, w, h, expandedAlpha)
    }
  }

  private fun drawCompactContent(canvas: Canvas, w: Float, h: Float, alphaFraction: Float) {
    val a = (alphaFraction * 255).toInt().coerceIn(0, 255)
    val pad = dp(6f)
    val artSize = (h - pad * 2f).coerceIn(dp(18f), dp(26f))
    val artTop = (h - artSize) / 2f
    artRect.set(pad + dp(2f), artTop, pad + dp(2f) + artSize, artTop + artSize)

    canvas.save()
    artClipPath.reset()
    artClipPath.addRoundRect(artRect, dp(6f), dp(6f), Path.Direction.CW)
    canvas.clipPath(artClipPath)
    val art = state.artwork
    if (art != null && !art.isRecycled) {
      val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = a }
      canvas.drawBitmap(art, null, artRect, p)
    } else {
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(a, 50, 50, 56)
      }
      canvas.drawRect(artRect, p)
    }
    canvas.restore()

    // Right 4-bar waveform
    val barCount = 4
    val barW = dp(2.4f)
    val barGap = dp(2.2f)
    val groupW = barCount * barW + (barCount - 1) * barGap
    val startX = w - pad - dp(4f) - groupW
    val maxBarH = (h * 0.44f).coerceAtLeast(dp(10f))
    val centerY = h / 2f
    wavePaint.color = Color.argb(a, 255, 255, 255)

    for (i in 0 until barCount) {
      val barH =
        if (state.isPlaying) {
          val norm = (sin(wavePhase + i * 1.15f) + 1f) * 0.5f
          dp(4f) + norm * (maxBarH - dp(4f))
        } else {
          dp(4f)
        }
      val bx = startX + i * (barW + barGap)
      rectF.set(bx, centerY - barH / 2f, bx + barW, centerY + barH / 2f)
      canvas.drawRoundRect(rectF, barW / 2f, barW / 2f, wavePaint)
    }
  }

  private fun drawExpandedContent(canvas: Canvas, w: Float, h: Float, alphaFraction: Float) {
    val a = (alphaFraction * 255).toInt().coerceIn(0, 255)
    val padX = dp(16f)
    val padTop = dp(14f)

    // Row 1: Album art + Title/Artist
    val artSize = dp(48f)
    artRect.set(padX, padTop, padX + artSize, padTop + artSize)
    canvas.save()
    artClipPath.reset()
    artClipPath.addRoundRect(artRect, dp(10f), dp(10f), Path.Direction.CW)
    canvas.clipPath(artClipPath)
    val art = state.artwork
    if (art != null && !art.isRecycled) {
      val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = a }
      canvas.drawBitmap(art, null, artRect, p)
    } else {
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(a, 46, 46, 52) }
      canvas.drawRect(artRect, p)
    }
    canvas.restore()

    val textLeft = padX + artSize + dp(12f)
    val maxTextW = (w - textLeft - dp(44f)).coerceAtLeast(dp(60f))
    titlePaint.color = Color.argb(a, 255, 255, 255)
    artistPaint.color = Color.argb((alphaFraction * 204).toInt(), 255, 255, 255)

    val titleStr =
      TextUtils.ellipsize(state.title.ifBlank { echo.music.iad1tya.utils.IconUtils.getActiveAppName(context) }, titlePaint, maxTextW, TextUtils.TruncateAt.END)
        .toString()
    val artistStr =
      TextUtils.ellipsize(state.artist.ifBlank { "Tap to open" }, artistPaint, maxTextW, TextUtils.TruncateAt.END)
        .toString()

    canvas.drawText(titleStr, textLeft, padTop + dp(20f), titlePaint)
    canvas.drawText(artistStr, textLeft, padTop + dp(38f), artistPaint)

    // Top-right open-app dot/chevron badge
    val openCx = w - padX - dp(12f)
    val openCy = padTop + dp(22f)
    openHitRect.set(openCx - dp(20f), openCy - dp(20f), openCx + dp(20f), openCy + dp(20f))
    iconPaint.color = Color.argb((alphaFraction * 220).toInt(), 255, 255, 255)
    val badgePath =
      Path().apply {
        moveTo(openCx - dp(5f), openCy - dp(5f))
        lineTo(openCx + dp(6f), openCy)
        lineTo(openCx - dp(5f), openCy + dp(5f))
        close()
      }
    canvas.drawPath(badgePath, iconPaint)

    // Row 2: Seek bar + timestamps
    val seekY = padTop + artSize + dp(22f)
    val timeW = dp(38f)
    val trackLeft = padX + timeW + dp(6f)
    val trackRight = w - padX - timeW - dp(6f)
    seekHitRect.set(trackLeft - dp(8f), seekY - dp(16f), trackRight + dp(8f), seekY + dp(16f))

    timePaint.color = Color.argb((alphaFraction * 185).toInt(), 255, 255, 255)
    timePaint.textAlign = Paint.Align.LEFT
    canvas.drawText(formatMs(state.positionMs), padX, seekY + dp(4f), timePaint)
    timePaint.textAlign = Paint.Align.RIGHT
    canvas.drawText(formatMs(state.durationMs), w - padX, seekY + dp(4f), timePaint)

    trackPaint.color = Color.argb((alphaFraction * 68).toInt(), 255, 255, 255)
    activeTrackPaint.color = Color.argb(a, 255, 255, 255)
    canvas.drawLine(trackLeft, seekY, trackRight, seekY, trackPaint)

    val frac =
      if (state.durationMs > 0L) (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
      else 0f
    val thumbX = trackLeft + (trackRight - trackLeft) * frac
    canvas.drawLine(trackLeft, seekY, thumbX, seekY, activeTrackPaint)
    circlePaint.color = Color.argb(a, 255, 255, 255)
    canvas.drawCircle(thumbX, seekY, dp(5f), circlePaint)

    // Row 3: Heart | Prev | Play-Pause Circle | Next
    val ctrlY = seekY + dp(38f)
    val centerX = w / 2f
    val playRadius = dp(22f)
    playHitRect.set(centerX - dp(28f), ctrlY - dp(26f), centerX + dp(28f), ctrlY + dp(26f))
    prevHitRect.set(centerX - dp(88f), ctrlY - dp(24f), centerX - dp(40f), ctrlY + dp(24f))
    nextHitRect.set(centerX + dp(40f), ctrlY - dp(24f), centerX + dp(88f), ctrlY + dp(24f))
    likeHitRect.set(padX - dp(4f), ctrlY - dp(22f), padX + dp(42f), ctrlY + dp(22f))

    // Like heart
    drawHeart(
      canvas = canvas,
      cx = padX + dp(16f),
      cy = ctrlY,
      size = dp(9f),
      filled = state.isLiked,
      alphaInt = a,
    )

    // Play/Pause white circle
    circlePaint.color = Color.argb(a, 255, 255, 255)
    canvas.drawCircle(centerX, ctrlY, playRadius, circlePaint)
    iconPaint.color = Color.argb(a, 14, 14, 18)
    if (state.isPlaying) {
      val bw = dp(4f)
      val bh = dp(15f)
      canvas.drawRoundRect(centerX - dp(6.5f), ctrlY - bh / 2f, centerX - dp(6.5f) + bw, ctrlY + bh / 2f, dp(1.5f), dp(1.5f), iconPaint)
      canvas.drawRoundRect(centerX + dp(2.5f), ctrlY - bh / 2f, centerX + dp(2.5f) + bw, ctrlY + bh / 2f, dp(1.5f), dp(1.5f), iconPaint)
    } else {
      val p =
        Path().apply {
          moveTo(centerX - dp(5f), ctrlY - dp(8f))
          lineTo(centerX + dp(8f), ctrlY)
          lineTo(centerX - dp(5f), ctrlY + dp(8f))
          close()
        }
      canvas.drawPath(p, iconPaint)
    }

    // Prev / Next icons
    iconPaint.color = Color.argb(a, 255, 255, 255)
    drawSkipIcon(canvas, centerX - dp(64f), ctrlY, isNext = false)
    drawSkipIcon(canvas, centerX + dp(64f), ctrlY, isNext = true)
  }

  private fun drawSkipIcon(canvas: Canvas, cx: Float, cy: Float, isNext: Boolean) {
    val dir = if (isNext) 1f else -1f
    val tri =
      Path().apply {
        moveTo(cx - dir * dp(7f), cy - dp(7.5f))
        lineTo(cx + dir * dp(5f), cy)
        lineTo(cx - dir * dp(7f), cy + dp(7.5f))
        close()
      }
    canvas.drawPath(tri, iconPaint)
    val barX = cx + dir * dp(6f)
    canvas.drawRoundRect(barX - dp(1.4f), cy - dp(7.5f), barX + dp(1.4f), cy + dp(7.5f), dp(1f), dp(1f), iconPaint)
  }

  private fun drawHeart(canvas: Canvas, cx: Float, cy: Float, size: Float, filled: Boolean, alphaInt: Int) {
    val p =
      Path().apply {
        moveTo(cx, cy + size * 0.85f)
        cubicTo(cx - size * 1.4f, cy, cx - size * 1.15f, cy - size * 1.0f, cx, cy - size * 0.35f)
        cubicTo(cx + size * 1.15f, cy - size * 1.0f, cx + size * 1.4f, cy, cx, cy + size * 0.85f)
        close()
      }
    val paint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        if (filled) {
          style = Paint.Style.FILL
          // Canonical Cadence positive accent tone (#1ED760)
          color = Color.argb(alphaInt, 0x1E, 0xD7, 0x60)
        } else {
          style = Paint.Style.STROKE
          strokeWidth = dp(1.9f)
          color = Color.argb(alphaInt, 255, 255, 255)
        }
      }
    canvas.drawPath(p, paint)
  }

  @SuppressLint("ClickableViewAccessibility")
  override fun onTouchEvent(event: MotionEvent): Boolean {
    when (event.actionMasked) {
      MotionEvent.ACTION_OUTSIDE -> {
        if (expandFraction > 0.5f) {
          onCollapse()
        }
        return false
      }
      MotionEvent.ACTION_DOWN -> {
        downX = event.x
        downY = event.y
        downTime = event.eventTime
        longPressTriggered = false
        if (expandFraction < 0.3f) {
          postDelayed(longPressRunnable, 480L)
        } else if (seekHitRect.contains(event.x, event.y) && state.durationMs > 0L) {
          seeking = true
          parent?.requestDisallowInterceptTouchEvent(true)
          dispatchSeek(event.x)
        }
        return true
      }
      MotionEvent.ACTION_MOVE -> {
        val dx = event.x - downX
        val dy = event.y - downY
        if (abs(dx) > dp(10f) || abs(dy) > dp(10f)) {
          removeCallbacks(longPressRunnable)
        }
        if (seeking) {
          dispatchSeek(event.x)
          return true
        }
        return true
      }
      MotionEvent.ACTION_UP -> {
        removeCallbacks(longPressRunnable)
        if (seeking) {
          seeking = false
          dispatchSeek(event.x)
          return true
        }
        if (longPressTriggered) return true

        val dx = event.x - downX
        val dy = event.y - downY
        if (expandFraction < 0.3f) {
          if (abs(dx) < dp(16f) && abs(dy) < dp(16f)) {
            performGatedHaptic(HapticFeedbackConstants.CLOCK_TICK)
            onToggleExpand()
          }
          return true
        }

        // Expanded gestures: swipe up to collapse, swipe left/right to skip
        if (dy < -dp(36f) && abs(dy) > abs(dx)) {
          performGatedHaptic(HapticFeedbackConstants.CLOCK_TICK)
          onCollapse()
          return true
        }
        if (abs(dx) > dp(56f) && abs(dx) > abs(dy) * 1.4f) {
          performGatedHaptic(HapticFeedbackConstants.CLOCK_TICK)
          if (dx < 0) onNext() else onPrev()
          return true
        }

        // Expanded buttons
        when {
          playHitRect.contains(event.x, event.y) -> {
            performGatedHaptic(HapticFeedbackConstants.CLOCK_TICK)
            onTogglePlayPause()
          }
          prevHitRect.contains(event.x, event.y) -> {
            performGatedHaptic(HapticFeedbackConstants.CLOCK_TICK)
            onPrev()
          }
          nextHitRect.contains(event.x, event.y) -> {
            performGatedHaptic(HapticFeedbackConstants.CLOCK_TICK)
            onNext()
          }
          likeHitRect.contains(event.x, event.y) -> {
            performGatedHaptic(HapticFeedbackConstants.CLOCK_TICK)
            onToggleLike()
          }
          openHitRect.contains(event.x, event.y) || event.y < dp(68f) -> {
            onOpenApp()
            onCollapse()
          }
        }
        return true
      }
      MotionEvent.ACTION_CANCEL -> {
        removeCallbacks(longPressRunnable)
        seeking = false
        return true
      }
    }
    return super.onTouchEvent(event)
  }

  private fun dispatchSeek(x: Float) {
    val left = seekHitRect.left + dp(8f)
    val right = seekHitRect.right - dp(8f)
    if (right <= left || state.durationMs <= 0L) return
    val frac = ((x - left) / (right - left)).coerceIn(0f, 1f)
    val targetMs = (frac * state.durationMs).toLong()
    state = state.copy(positionMs = targetMs)
    invalidate()
    onSeekTo(targetMs)
  }

  private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

  private fun formatMs(ms: Long): String {
    val totalSec = max(0L, ms / 1000L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
  }
}
