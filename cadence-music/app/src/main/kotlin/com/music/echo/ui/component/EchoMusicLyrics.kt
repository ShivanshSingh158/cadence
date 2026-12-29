package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.constants.LyricsRomanizeAsMainKey
import echo.music.iad1tya.lyrics.LyricsEntry
import echo.music.iad1tya.ui.screens.settings.LyricsPosition
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun echomusicLyricsLine(
  entry: LyricsEntry,
  nextEntryTime: Long?,
  effectivePlaybackPosition: Long = 0L,
  isSynced: Boolean,
  isActive: Boolean,
  distanceFromCurrent: Int,
  lyricsTextPosition: LyricsPosition,
  textColor: Color,
  showRomanized: Boolean,
  showTranslated: Boolean,
  textSize: Float,
  lineSpacing: Float,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  isSelected: Boolean,
  isSelectionModeActive: Boolean,
  isAutoScrollActive: Boolean,
  expressiveAccent: Color,
  modifier: Modifier = Modifier,
  positionProvider: (() -> Long)? = null,
) {
  val (romanizeAsMain) = rememberPreference(LyricsRomanizeAsMainKey, false)
  val romanizedTextState by entry.romanizedTextFlow.collectAsStateWithLifecycle()

  val duration =
    remember(entry.time, nextEntryTime) {
      if (nextEntryTime != null) nextEntryTime - entry.time else 4000L
    }

  val activeDuration = remember(duration) { (duration * 0.95).toLong().coerceAtLeast(300L) }

  val wordData =
    remember(entry.text, entry.words, activeDuration) {
      val isHindiText = echo.music.iad1tya.lyrics.LyricsUtils.isHindi(entry.text)
      if (!isHindiText && entry.words?.isNotEmpty() == true) {

        entry.words!!.mapIndexed { index, word ->
          val wordStart = ((word.startTime * 1000).toLong() - entry.time).coerceAtLeast(0L)
          val wordEnd = ((word.endTime * 1000).toLong() - entry.time).coerceAtLeast(wordStart + 50L)
          Triple(word.text, wordStart, wordEnd)
        }
      } else {

        val words = entry.text.split(" ").filter { it.isNotEmpty() }
        if (words.isEmpty()) {
          listOf(Triple(entry.text, 0L, activeDuration))
        } else {
          val totalChars = entry.text.length
          var accumulatedTime = 0L
          words.mapIndexed { index, word ->
            val wordLength = word.length
            val includeSpace = index < words.size - 1
            val charCount = if (includeSpace) wordLength + 1 else wordLength
            val wordStart = accumulatedTime
            val wordDur =
              if (totalChars > 0) (activeDuration * charCount.toFloat() / totalChars).toLong()
              else activeDuration
            val wordEnd = wordStart + wordDur
            accumulatedTime += wordDur
            Triple(word, wordStart, wordEnd)
          }
        }
      }
    }

  val targetAlpha =
    when {
      !isSynced || (isSelectionModeActive && isSelected) -> 1f
      isActive -> 1f
      distanceFromCurrent == 1 -> 0.65f
      distanceFromCurrent == 2 -> 0.45f
      else -> 0.35f
    }

  val animatedAlpha by
    animateFloatAsState(
      targetValue = targetAlpha,
      animationSpec = tween(durationMillis = 300),
      label = "lineAlpha",
    )

  val scale by
    animateFloatAsState(
      targetValue = if (isActive) 1f else 0.85f,
      animationSpec = tween(durationMillis = 400),
      label = "lineScale",
    )

  val itemModifier =
    modifier
      .fillMaxWidth()
      .graphicsLayer {
        this.alpha = animatedAlpha
        this.scaleX = scale
        this.scaleY = scale
      }
      .clip(RoundedCornerShape(16.dp))
      .combinedClickable(enabled = true, onClick = onClick, onLongClick = onLongClick)
      .background(
        if (isSelected && isSelectionModeActive)
          MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
        else Color.Transparent,
      )
      .padding(horizontal = 24.dp, vertical = (8 * lineSpacing).dp)

  val agentAlignment =
    when {
      entry.isBackground -> Alignment.CenterHorizontally
      entry.agent == "v1" -> Alignment.Start
      entry.agent == "v2" -> Alignment.End
      entry.agent == "v1000" -> Alignment.CenterHorizontally
      else ->
        when (lyricsTextPosition) {
          LyricsPosition.LEFT -> Alignment.Start
          LyricsPosition.CENTER -> Alignment.CenterHorizontally
          LyricsPosition.RIGHT -> Alignment.End
        }
    }

  val agentTextAlign =
    when {
      entry.isBackground -> TextAlign.Center
      entry.agent == "v1" -> TextAlign.Left
      entry.agent == "v2" -> TextAlign.Right
      entry.agent == "v1000" -> TextAlign.Center
      else ->
        when (lyricsTextPosition) {
          LyricsPosition.LEFT -> TextAlign.Left
          LyricsPosition.CENTER -> TextAlign.Center
          LyricsPosition.RIGHT -> TextAlign.Right
        }
    }

  Column(modifier = itemModifier, horizontalAlignment = agentAlignment) {
    val romanizedText = romanizedTextState
    if (showRomanized && romanizeAsMain && romanizedText != null) {
      Text(
        text = romanizedText,
        fontSize = textSize.sp,
        color = textColor,
        textAlign = agentTextAlign,
        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
        modifier = Modifier.fillMaxWidth(),
        lineHeight = (textSize * lineSpacing.coerceAtMost(1.3f)).sp,
      )
      Text(
        text = entry.text,
        fontSize = (textSize * 0.65f).sp,
        color = textColor.copy(alpha = 0.6f),
        textAlign = agentTextAlign,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 2.dp).fillMaxWidth(),
        lineHeight = (textSize * 0.65f * lineSpacing.coerceAtMost(1.3f)).sp,
      )
    } else {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement =
          when (agentTextAlign) {
            TextAlign.Center -> Arrangement.Center
            TextAlign.Right -> Arrangement.End
            else -> Arrangement.Start
          },
        verticalArrangement =
          Arrangement.spacedBy(
            with(LocalDensity.current) {
              (textSize * (lineSpacing.coerceAtMost(1.3f) - 1f)).sp.toDp()
            },
          ),
      ) {
        val lineRelTimeProvider =
          if (positionProvider != null) {
            { (positionProvider() - entry.time).coerceAtLeast(0L) }
          } else {
            null
          }
        val staticLineRelTime =
          if (positionProvider == null) (effectivePlaybackPosition - entry.time).coerceAtLeast(0L)
          else 0L
        wordData.forEachIndexed { index, (wordText, startRelative, endRelative) ->
          EchoMusicWord(
            wordText = wordText,
            startRelative = startRelative,
            endRelative = endRelative,
            lineRelTime = staticLineRelTime,
            lineRelTimeProvider = lineRelTimeProvider,
            isActive = isActive,
            textColor = textColor,
            textSize = textSize,
            lineSpacing = lineSpacing,
            agentTextAlign = agentTextAlign,
          )
          if (index != wordData.lastIndex) {
            val spaceColor =
              if (lineRelTimeProvider != null) textColor
              else textColor.copy(alpha = if (!isActive || staticLineRelTime >= endRelative) 1f else 0.40f)
            Text(
              text = " ",
              fontSize = textSize.sp,
              color = spaceColor,
              lineHeight = (textSize * lineSpacing.coerceAtMost(1.3f)).sp,
              modifier =
                if (lineRelTimeProvider != null) {
                  Modifier.graphicsLayer {
                    val passed = !isActive || lineRelTimeProvider() >= endRelative
                    alpha = if (passed) 1f else 0.40f
                  }
                } else {
                  Modifier
                },
            )
          }
        }
      }
    }

    if (showRomanized && !(romanizeAsMain && romanizedText != null)) {
      romanizedText?.let { romanized ->
        Text(
          text = romanized,
          fontSize = (textSize * 0.65f).sp,
          color = textColor.copy(alpha = 0.6f),
          textAlign = agentTextAlign,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(top = 2.dp).fillMaxWidth(),
          lineHeight = (textSize * 0.65f * lineSpacing.coerceAtMost(1.3f)).sp,
        )
      }
    }

    if (showTranslated) {
      val translatedText by entry.translatedTextFlow.collectAsStateWithLifecycle()
      translatedText?.let { translated ->
        Text(
          text = translated,
          fontSize = (textSize * 0.7f).sp,
          color = textColor.copy(alpha = 0.8f),
          textAlign = agentTextAlign,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
          lineHeight = (textSize * 0.7f * lineSpacing.coerceAtMost(1.3f)).sp,
        )
      }
    }
  }
}

@Composable
private fun EchoMusicWord(
  wordText: String,
  startRelative: Long,
  endRelative: Long,
  lineRelTime: Long,
  isActive: Boolean,
  textColor: Color,
  textSize: Float,
  lineSpacing: Float,
  agentTextAlign: TextAlign,
  lineRelTimeProvider: (() -> Long)? = null,
) {
  val wordDuration = (endRelative - startRelative).coerceAtLeast(1L)
  val readProgress: () -> Float = {
    val rel = lineRelTimeProvider?.invoke() ?: lineRelTime
    when {
      !isActive -> 0f
      rel >= endRelative -> 1f
      rel <= startRelative -> 0f
      else -> ((rel - startRelative).toFloat() / wordDuration).coerceIn(0f, 1f)
    }
  }
  val staticRel = if (lineRelTimeProvider == null) lineRelTime else 0L
  val isWordComplete =
    if (lineRelTimeProvider == null) !isActive || staticRel >= endRelative else false
  val isWordActive =
    if (lineRelTimeProvider == null) isActive && staticRel in startRelative until endRelative
    else isActive

  val baseAlpha = if (isActive) 0.40f else 1f
  val density = LocalDensity.current
  val isHighTier = echo.music.iad1tya.ui.theme.LocalMotionBudget.current.allowLiveBlur
  val activeShadow =
    if (isWordActive && isHighTier && lineRelTimeProvider == null) {
      val progress = ((staticRel - startRelative).toFloat() / wordDuration).coerceIn(0f, 1f)
      val sinProgress = sin(progress * PI).toFloat()
      Shadow(
        color = textColor.copy(alpha = 0.45f + 0.25f * sinProgress),
        offset = Offset.Zero,
        blurRadius = 10f + 8f * sinProgress,
      )
    } else {
      null
    }

  Box(
    modifier =
      Modifier.graphicsLayer {
        if (isWordActive) {
          val p = readProgress()
          if (p > 0f && p < 1f) {
            val sinProgress = sin(p * PI).toFloat()
            translationY = -1.8f * sinProgress * density.density
            val s = 1f + 0.018f * sinProgress
            scaleX = s
            scaleY = s
          } else {
            translationY = 0f
            scaleX = 1f
            scaleY = 1f
          }
        }
      },
  ) {
    Text(
      text = wordText,
      fontSize = textSize.sp,
      fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
      color = textColor.copy(alpha = baseAlpha),
      lineHeight = (textSize * lineSpacing.coerceAtMost(1.3f)).sp,
      textAlign = agentTextAlign,
    )

    if (isActive && (lineRelTimeProvider != null || isWordComplete || isWordActive)) {
      Text(
        text = wordText,
        fontSize = textSize.sp,
        fontWeight = FontWeight.ExtraBold,
        color = textColor,
        lineHeight = (textSize * lineSpacing.coerceAtMost(1.3f)).sp,
        textAlign = agentTextAlign,
        style = TextStyle(shadow = activeShadow),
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
