package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.lyrics.LyricsEntry
import echo.music.iad1tya.lyrics.WordTimestamp
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LyricsLineV2(
  entry: LyricsEntry,
  isActive: Boolean,
  isPast: Boolean,
  effectivePlaybackPosition: Long = 0L,
  expressiveAccent: Color,
  inactiveAlpha: Float,
  baseFontSize: Float,
  lineHeight: Float,
  showTranslated: Boolean,
  agentAlignment: Alignment.Horizontal,
  agentTextAlign: TextAlign,
  positionProvider: (() -> Long)? = null,
) {
  val arrangement =
    when (agentTextAlign) {
      TextAlign.Center -> Arrangement.Center
      TextAlign.Right -> Arrangement.End
      else -> Arrangement.Start
    }

  val words = entry.words ?: emptyList()

  if (words.isNotEmpty()) {
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = arrangement,
      verticalArrangement =
        Arrangement.spacedBy(
          with(LocalDensity.current) {
            (baseFontSize * ((lineHeight / baseFontSize).coerceAtMost(1.3f) - 1f)).sp.toDp()
          },
        ),
    ) {
      words.forEachIndexed { wordIndex, word ->
        AnimatedWordV2(
          word = word,
          isLineActive = isActive,
          isLinePast = isPast,
          effectivePlaybackPosition = effectivePlaybackPosition,
          positionProvider = positionProvider,
          expressiveAccent = expressiveAccent,
          inactiveAlpha = inactiveAlpha,
          fontSize = if (entry.isBackground) baseFontSize * 0.85f else baseFontSize,
          lineHeight = lineHeight.coerceAtMost(baseFontSize * 1.3f),
          isBackground = entry.isBackground,
        )
        if (wordIndex < words.size - 1) {
          Text(
            text = " ",
            fontSize = baseFontSize.sp,
            lineHeight = lineHeight.coerceAtMost(baseFontSize * 1.3f).sp,
          )
        }
      }
    }
  } else {

    Text(
      text = entry.text,
      style =
        MaterialTheme.typography.headlineMedium.copy(
          fontSize = if (entry.isBackground) (baseFontSize * 0.85f).sp else baseFontSize.sp,
          fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
          fontStyle = if (entry.isBackground) FontStyle.Italic else FontStyle.Normal,
          lineHeight = lineHeight.coerceAtMost(baseFontSize * 1.3f).sp,
        ),
      color = expressiveAccent.copy(alpha = if (isActive) 1f else inactiveAlpha),
      textAlign = agentTextAlign,
      modifier = Modifier.fillMaxWidth(),
    )
  }

  if (showTranslated) {
    val translatedText by entry.translatedTextFlow.collectAsStateWithLifecycle()
    translatedText?.let { translated ->
      Text(
        text = translated,
        fontSize = (baseFontSize * 0.7f).sp,
        color = expressiveAccent.copy(alpha = if (isActive) 0.8f else inactiveAlpha * 0.8f),
        textAlign = agentTextAlign,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
        lineHeight = (baseFontSize * 0.7f * (lineHeight / baseFontSize).coerceAtMost(1.3f)).sp,
      )
    }
  }
}

@Composable
fun AnimatedWordV2(
  word: WordTimestamp,
  isLineActive: Boolean,
  isLinePast: Boolean,
  effectivePlaybackPosition: Long = 0L,
  expressiveAccent: Color,
  inactiveAlpha: Float,
  fontSize: Float,
  lineHeight: Float,
  isBackground: Boolean,
  positionProvider: (() -> Long)? = null,
) {
  val wordStartMs = (word.startTime * 1000).toLong()
  val wordEndMs = (word.endTime * 1000).toLong()
  val wordDuration = (wordEndMs - wordStartMs).coerceAtLeast(1L)

  val readProgress: () -> Float = {
    val pos = positionProvider?.invoke() ?: effectivePlaybackPosition
    when {
      isLinePast || pos >= wordEndMs -> 1f
      !isLineActive || pos <= wordStartMs -> 0f
      else -> ((pos - wordStartMs).toFloat() / wordDuration).coerceIn(0f, 1f)
    }
  }

  val staticPos = if (positionProvider == null) effectivePlaybackPosition else 0L
  val isWordComplete =
    if (positionProvider == null) isLinePast || staticPos >= wordEndMs else isLinePast
  val isWordActive =
    if (positionProvider == null) isLineActive && staticPos in wordStartMs until wordEndMs
    else isLineActive

  val targetFloat =
    if (positionProvider == null && isWordActive) {
      val progress = ((staticPos - wordStartMs).toFloat() / wordDuration).coerceIn(0f, 1f)
      -4f * sin(progress * PI).toFloat()
    } else 0f
  val floatOffset by
    animateFloatAsState(
      targetValue = targetFloat,
      animationSpec =
        tween(durationMillis = if (isWordActive) 50 else 350, easing = FastOutSlowInEasing),
      label = "WordFloatOffset",
    )

  val isHighTier = echo.music.iad1tya.ui.theme.LocalMotionBudget.current.allowLiveBlur
  val activeShadow =
    if (positionProvider == null && isWordActive && isHighTier) {
      val progress = ((staticPos - wordStartMs).toFloat() / wordDuration).coerceIn(0f, 1f)
      val glowProgress = (progress * 2f).coerceAtMost(1f)
      val glowAlpha = glowProgress * 0.45f
      if (glowAlpha > 0f) {
        Shadow(
          color = expressiveAccent.copy(alpha = glowAlpha),
          offset = Offset.Zero,
          blurRadius = (glowProgress * 12f).coerceAtLeast(1f),
        )
      } else null
    } else {
      null
    }

  val density = LocalDensity.current
  val fontWeight = if (isLineActive) FontWeight.Bold else FontWeight.SemiBold

  Box(
    modifier =
      Modifier.graphicsLayer {
        if (positionProvider != null && isLineActive) {
          val p = readProgress()
          if (p > 0f && p < 1f) {
            val sinP = sin(p * PI).toFloat()
            translationY = -4f * sinP * density.density
            val s = 1f + 0.015f * sinP
            scaleX = s
            scaleY = s
          } else {
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
          }
        } else {
          val p = if (isWordActive) readProgress() else if (isWordComplete) 1f else 0f
          val s = 1f + (0.015f * sin(p * PI).toFloat())
          translationY = floatOffset * density.density
          scaleX = s
          scaleY = s
        }
      },
  ) {
    Text(
      text = word.text,
      style =
        MaterialTheme.typography.headlineMedium.copy(
          fontSize = fontSize.sp,
          fontWeight = fontWeight,
          fontStyle = if (isBackground) FontStyle.Italic else FontStyle.Normal,
          lineHeight = lineHeight.sp,
        ),
      color =
        expressiveAccent.copy(alpha = if (isBackground) inactiveAlpha * 0.7f else inactiveAlpha),
    )

    if (positionProvider != null && (isLineActive || isLinePast) || isWordComplete || isWordActive) {
      Text(
        text = word.text,
        style =
          MaterialTheme.typography.headlineMedium.copy(
            fontSize = fontSize.sp,
            fontWeight = fontWeight,
            fontStyle = if (isBackground) FontStyle.Italic else FontStyle.Normal,
            lineHeight = lineHeight.sp,
            shadow = activeShadow,
          ),
        color = expressiveAccent.copy(alpha = if (isBackground) 0.75f else 1f),
        modifier =
          if (isWordActive) {
            Modifier.drawWithContent {
              val p = readProgress()
              if (p <= 0f) return@drawWithContent
              if (p >= 1f) {
                drawContent()
              } else {
                clipRect(right = size.width * p) {
                  this@drawWithContent.drawContent()
                }
              }
            }
          } else Modifier,
      )
    }
  }
}
