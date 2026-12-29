package echo.music.iad1tya.ui.screens.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.ui.player.cadenceSystemGestureExclusion
import kotlin.math.roundToInt
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged

/** Pure index mapping helper so header rows never skew fast-scroll bubble labels. */
internal fun fastScrollTargetIndex(
  fraction: Float,
  itemCount: Int,
  headerItemCount: Int,
): Pair<Int, Int> {
  if (itemCount <= 0) return 0 to 0
  val dataIdx = (fraction.coerceIn(0f, 1f) * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
  return dataIdx to (headerItemCount.coerceAtLeast(0) + dataIdx)
}

/**
 * Spotify-style right-edge draggable fast side scroller with a smart floating section bubble
 * (e.g. "DEC 2026" on Date added sort, or "S" on Alphabetical sort). Auto-hides after idle
 * or when the filtered list fits on screen.
 */
@Composable
fun SpotifyFastScroller(
  lazyListState: LazyListState,
  itemCount: Int,
  labelForIndex: (Int) -> String?,
  headerItemCount: Int = 0,
  resetKey: Any? = null,
  modifier: Modifier = Modifier,
) {
  if (itemCount < 4) return

  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val density = LocalDensity.current

  var isDragging by remember { mutableStateOf(false) }
  var isVisible by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }
  var activeBubbleLabel by remember { mutableStateOf<String?>(null) }
  var lastHapticLabel by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(resetKey, itemCount) {
    if (!isDragging) {
      dragFraction = 0f
      activeBubbleLabel = null
      lastHapticLabel = null
    }
  }

  val scrollTargetChannel = remember { Channel<Int>(Channel.CONFLATED) }
  LaunchedEffect(lazyListState, scrollTargetChannel) {
    for (idx in scrollTargetChannel) {
      lazyListState.scrollToItem(idx)
    }
  }

  // Show thumb only while list is actually scrollable and scrolling, auto-hide after idle
  LaunchedEffect(lazyListState, isDragging) {
    snapshotFlow {
      val scrollable = lazyListState.canScrollForward || lazyListState.canScrollBackward
      scrollable to lazyListState.isScrollInProgress
    }
      .distinctUntilChanged()
      .collect { (scrollable, scrolling) ->
        if (!scrollable && !isDragging) {
          isVisible = false
        } else if (scrolling || isDragging) {
          isVisible = true
        } else {
          delay(1_400L)
          if (!isDragging && !lazyListState.isScrollInProgress) {
            isVisible = false
          }
        }
      }
  }

  // Keep thumb synced to current data index when not dragging
  LaunchedEffect(lazyListState, itemCount, headerItemCount) {
    snapshotFlow {
      val total = itemCount.coerceAtLeast(1)
      val dataFirst = (lazyListState.firstVisibleItemIndex - headerItemCount).coerceIn(0, total - 1)
      dataFirst.toFloat() / (total - 1).coerceAtLeast(1).toFloat()
    }
      .distinctUntilChanged()
      .collect { fraction ->
        if (!isDragging) {
          dragFraction = fraction.coerceIn(0f, 1f)
        }
      }
  }

  val thumbColor = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated
  val onThumbColor = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary
  val thumbSizeDp = 38.dp
  val thumbSizePx = with(density) { thumbSizeDp.toPx() }
  var containerHeightPx by remember { mutableFloatStateOf(0f) }
  val maxOffsetPx = (containerHeightPx - thumbSizePx).coerceAtLeast(1f)

  Box(
    modifier =
      modifier.fillMaxWidth()
        .fillMaxHeight()
        .padding(top = 8.dp, bottom = 12.dp, end = 6.dp)
        .onSizeChanged { containerHeightPx = it.height.toFloat() },
  ) {
    AnimatedVisibility(
      visible = isVisible || isDragging,
      enter = fadeIn(tween(140)),
      exit = fadeOut(tween(160)),
      modifier =
        Modifier.align(Alignment.TopEnd).graphicsLayer {
          translationY = dragFraction.coerceIn(0f, 1f) * maxOffsetPx
        },
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (isDragging && !activeBubbleLabel.isNullOrBlank()) {
          Surface(
            color = thumbColor,
            shape = RoundedCornerShape(999.dp),
            shadowElevation = 6.dp,
          ) {
            Text(
              text = activeBubbleLabel.orEmpty().uppercase(),
              color = onThumbColor,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .cadenceSystemGestureExclusion()
              .pointerInput(itemCount, headerItemCount, maxOffsetPx) {
                detectVerticalDragGestures(
                  onDragStart = {
                    isDragging = true
                    isVisible = true
                    val (dataIdx, _) = fastScrollTargetIndex(dragFraction, itemCount, headerItemCount)
                    activeBubbleLabel = labelForIndex(dataIdx)
                    lastHapticLabel = activeBubbleLabel
                  },
                  onDragEnd = {
                    isDragging = false
                    activeBubbleLabel = null
                  },
                  onDragCancel = {
                    isDragging = false
                    activeBubbleLabel = null
                  },
                  onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    dragFraction = (dragFraction + (dragAmount / maxOffsetPx)).coerceIn(0f, 1f)
                    val (dataIdx, adapterIdx) = fastScrollTargetIndex(dragFraction, itemCount, headerItemCount)
                    val nextLabel = labelForIndex(dataIdx)
                    if (nextLabel != lastHapticLabel && !nextLabel.isNullOrBlank()) {
                      lastHapticLabel = nextLabel
                      haptics.performHaptic(com.music.echo.utils.HapticType.SLIDER_TICK)
                    }
                    activeBubbleLabel = nextLabel
                    scrollTargetChannel.trySend(adapterIdx)
                  },
                )
              },
        ) {
          Surface(
            color = thumbColor,
            shape = CircleShape,
            modifier = Modifier.size(thumbSizeDp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.UnfoldMore,
                contentDescription = "Fast scroll",
                tint = onThumbColor,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }
}

/** Right-edge draggable fast side scroller overload for LazyVerticalGrid views. */
@Composable
fun SpotifyFastGridScroller(
  lazyGridState: LazyGridState,
  itemCount: Int,
  labelForIndex: (Int) -> String?,
  headerItemCount: Int = 0,
  resetKey: Any? = null,
  modifier: Modifier = Modifier,
) {
  if (itemCount < 6) return

  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val density = LocalDensity.current

  var isDragging by remember { mutableStateOf(false) }
  var isVisible by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }
  var activeBubbleLabel by remember { mutableStateOf<String?>(null) }
  var lastHapticLabel by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(resetKey, itemCount) {
    if (!isDragging) {
      dragFraction = 0f
      activeBubbleLabel = null
      lastHapticLabel = null
    }
  }

  val gridScrollTargetChannel = remember { Channel<Int>(Channel.CONFLATED) }
  LaunchedEffect(lazyGridState, gridScrollTargetChannel) {
    for (idx in gridScrollTargetChannel) {
      lazyGridState.scrollToItem(idx)
    }
  }

  LaunchedEffect(lazyGridState, isDragging) {
    snapshotFlow {
      val scrollable = lazyGridState.canScrollForward || lazyGridState.canScrollBackward
      scrollable to lazyGridState.isScrollInProgress
    }
      .distinctUntilChanged()
      .collect { (scrollable, scrolling) ->
        if (!scrollable && !isDragging) {
          isVisible = false
        } else if (scrolling || isDragging) {
          isVisible = true
        } else {
          delay(1_400L)
          if (!isDragging && !lazyGridState.isScrollInProgress) {
            isVisible = false
          }
        }
      }
  }

  LaunchedEffect(lazyGridState, itemCount, headerItemCount) {
    snapshotFlow {
      val total = itemCount.coerceAtLeast(1)
      val dataFirst = (lazyGridState.firstVisibleItemIndex - headerItemCount).coerceIn(0, total - 1)
      dataFirst.toFloat() / (total - 1).coerceAtLeast(1).toFloat()
    }
      .distinctUntilChanged()
      .collect { fraction ->
        if (!isDragging) {
          dragFraction = fraction.coerceIn(0f, 1f)
        }
      }
  }

  val thumbColor = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated
  val onThumbColor = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary
  val thumbSizeDp = 38.dp
  val thumbSizePx = with(density) { thumbSizeDp.toPx() }
  var containerHeightPx by remember { mutableFloatStateOf(0f) }
  val maxOffsetPx = (containerHeightPx - thumbSizePx).coerceAtLeast(1f)

  Box(
    modifier =
      modifier.fillMaxWidth()
        .fillMaxHeight()
        .padding(top = 8.dp, bottom = 12.dp, end = 6.dp)
        .onSizeChanged { containerHeightPx = it.height.toFloat() },
  ) {
    AnimatedVisibility(
      visible = isVisible || isDragging,
      enter = fadeIn(tween(140)),
      exit = fadeOut(tween(160)),
      modifier =
        Modifier.align(Alignment.TopEnd).graphicsLayer {
          translationY = dragFraction.coerceIn(0f, 1f) * maxOffsetPx
        },
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (isDragging && !activeBubbleLabel.isNullOrBlank()) {
          Surface(
            color = thumbColor,
            shape = RoundedCornerShape(999.dp),
            shadowElevation = 6.dp,
          ) {
            Text(
              text = activeBubbleLabel.orEmpty().uppercase(),
              color = onThumbColor,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }

        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .cadenceSystemGestureExclusion()
              .pointerInput(itemCount, headerItemCount, maxOffsetPx) {
                detectVerticalDragGestures(
                  onDragStart = {
                    isDragging = true
                    isVisible = true
                    val (dataIdx, _) = fastScrollTargetIndex(dragFraction, itemCount, headerItemCount)
                    activeBubbleLabel = labelForIndex(dataIdx)
                    lastHapticLabel = activeBubbleLabel
                  },
                  onDragEnd = {
                    isDragging = false
                    activeBubbleLabel = null
                  },
                  onDragCancel = {
                    isDragging = false
                    activeBubbleLabel = null
                  },
                  onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    dragFraction = (dragFraction + (dragAmount / maxOffsetPx)).coerceIn(0f, 1f)
                    val (dataIdx, adapterIdx) = fastScrollTargetIndex(dragFraction, itemCount, headerItemCount)
                    val nextLabel = labelForIndex(dataIdx)
                    if (nextLabel != lastHapticLabel && !nextLabel.isNullOrBlank()) {
                      lastHapticLabel = nextLabel
                      haptics.performHaptic(com.music.echo.utils.HapticType.SLIDER_TICK)
                    }
                    activeBubbleLabel = nextLabel
                    gridScrollTargetChannel.trySend(adapterIdx)
                  },
                )
              },
        ) {
          Surface(
            color = thumbColor,
            shape = CircleShape,
            modifier = Modifier.size(thumbSizeDp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.UnfoldMore,
                contentDescription = "Fast scroll",
                tint = onThumbColor,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }
  }
}
