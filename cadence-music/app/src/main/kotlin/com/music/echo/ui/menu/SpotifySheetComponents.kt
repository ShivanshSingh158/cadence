package echo.music.iad1tya.ui.menu

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.luminance
import kotlin.math.roundToInt
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.LocalCadenceSheetController
import echo.music.iad1tya.ui.theme.CadenceMotion
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

internal enum class SheetSnapAction {
  EXPAND,
  COLLAPSE_TO_HALF,
  DISMISS,
}

internal fun computeSheetSnapAction(
  currentPx: Float,
  halfPx: Float,
  maxPx: Float,
  velocityY: Float,
  allowDirectDismissAtHalf: Boolean,
): SheetSnapAction {
  val midPx = (halfPx + maxPx) * 0.5f
  return when {
    velocityY < -850f -> SheetSnapAction.EXPAND
    velocityY > 1150f -> {
      if (currentPx > halfPx + (maxPx - halfPx) * 0.25f) SheetSnapAction.COLLAPSE_TO_HALF
      else if (allowDirectDismissAtHalf) SheetSnapAction.DISMISS
      else SheetSnapAction.COLLAPSE_TO_HALF
    }
    currentPx < halfPx * 0.78f && allowDirectDismissAtHalf -> SheetSnapAction.DISMISS
    currentPx >= midPx -> SheetSnapAction.EXPAND
    else -> SheetSnapAction.COLLAPSE_TO_HALF
  }
}

internal val SpotifyGreenAccent: Color
  @androidx.compose.runtime.Composable
  get() = MaterialTheme.colorScheme.primary

/**
 * Shared two-stage Spotify-style bottom sheet body matching PlayerMenu:
 * opens at ~55% height, tracks finger 1:1 from handle, header, or list between
 * ~55% and ~92%, steps down 92% -> 55% -> dismiss with subtle haptic snap feedback.
 * Theme-aware across Dark/AMOLED (#1A1A1A from BottomSheetMenu), Light, and Nothing OS.
 */
@Composable
internal fun SpotifyTwoStageSheet(
  artworkUrl: String?,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  artworkShape: Shape = RoundedCornerShape(6.dp),
  showArtwork: Boolean = true,
  headerTrailing: @Composable (() -> Unit)? = null,
  headerBanner: (@Composable ColumnScope.() -> Unit)? = null,
  content: LazyListScope.() -> Unit,
) {
  val configuration = LocalConfiguration.current
  val density = LocalDensity.current
  val haptic = com.music.echo.utils.LocalHapticHelper.current
  val scope = rememberCoroutineScope()
  val sheetController = LocalCadenceSheetController.current

  val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
  val handleReserveDp = 26.dp
  val usableScreenHeightDp =
    (configuration.screenHeightDp.dp - statusBarTopDp - navBarBottomDp - handleReserveDp - 4.dp)
      .coerceAtLeast(320.dp)
  val isCompactShortSheet = usableScreenHeightDp < 440.dp
  val maxSheetHeightDp =
    if (isCompactShortSheet) usableScreenHeightDp
    else usableScreenHeightDp
      .coerceAtMost((configuration.screenHeightDp.dp * 0.92f - navBarBottomDp).coerceAtLeast(360.dp))
  val halfSheetHeightDp =
    if (isCompactShortSheet) maxSheetHeightDp
    else (configuration.screenHeightDp.dp * 0.55f)
      .coerceAtLeast(360.dp)
      .coerceAtMost(maxSheetHeightDp)
  val halfPx = remember(density, halfSheetHeightDp) { with(density) { halfSheetHeightDp.toPx() } }
  val maxPx = remember(density, maxSheetHeightDp) { with(density) { maxSheetHeightDp.toPx() } }
  val dismissPx = remember(halfPx) { halfPx * 0.62f }
  val listState = rememberLazyListState()
  val canScrollDown by remember { derivedStateOf { listState.canScrollForward } }

  var isExpanded by rememberSaveable { mutableStateOf(false) }
  val heightPx = remember { Animatable(if (isExpanded) maxPx else halfPx) }
  // Synchronous shadow value prevents dropped deltas when multiple scroll/drag events arrive in one frame.
  val liveHeightPx = remember { androidx.compose.runtime.mutableFloatStateOf(if (isExpanded) maxPx else halfPx) }
  // Conflated drag channel: avoids allocating a coroutine on every pointer/scroll delta.
  val heightDragChannel = remember { Channel<Float>(Channel.CONFLATED) }
  LaunchedEffect(heightDragChannel) {
    for (next in heightDragChannel) {
      heightPx.snapTo(next)
    }
  }
  val snapSpec = CadenceMotion.sheetFloatSpring

  LaunchedEffect(halfPx, maxPx) {
    val target = if (isExpanded) maxPx else halfPx
    if (kotlin.math.abs(liveHeightPx.floatValue - target) > 1f) {
      liveHeightPx.floatValue = target
      heightPx.snapTo(target)
    }
  }

  fun animateToStage(expand: Boolean) {
    val changed = expand != isExpanded
    val target = if (expand) maxPx else halfPx
    isExpanded = expand
    liveHeightPx.floatValue = target
    if (changed) {
      haptic.performHaptic(com.music.echo.utils.HapticType.CLICK)
    }
    scope.launch {
      heightPx.animateTo(target, snapSpec)
    }
  }

  fun applyDragDelta(deltaY: Float): Boolean {
    if (kotlin.math.abs(deltaY) < 0.1f) return false
    val current = liveHeightPx.floatValue
    // Dragging UP: expand towards maxPx (1:1 finger tracking)
    if (deltaY < 0f) {
      if (current >= maxPx - 0.5f) return false
      val next = (current - deltaY).coerceIn(dismissPx, maxPx)
      liveHeightPx.floatValue = next
      heightDragChannel.trySend(next)
      return true
    }
    // Dragging DOWN: collapse towards halfPx first, then down toward dismissPx
    val next = (current - deltaY).coerceAtLeast(dismissPx)
    if (next == current && current <= dismissPx + 0.5f) return false
    liveHeightPx.floatValue = next
    heightDragChannel.trySend(next)
    return true
  }

  fun finishDrag(velocityY: Float, allowDirectDismissAtHalf: Boolean = true) {
    val action =
      computeSheetSnapAction(
        currentPx = liveHeightPx.floatValue,
        halfPx = halfPx,
        maxPx = maxPx,
        velocityY = velocityY,
        allowDirectDismissAtHalf = allowDirectDismissAtHalf && sheetController?.dismiss != null,
      )
    when (action) {
      SheetSnapAction.EXPAND -> animateToStage(true)
      SheetSnapAction.COLLAPSE_TO_HALF -> animateToStage(false)
      SheetSnapAction.DISMISS -> {
        haptic.performHaptic(com.music.echo.utils.HapticType.CLICK)
        sheetController?.dismiss?.invoke()
      }
    }
  }

  // Register drag handle callbacks with CadenceModalSheet
  DisposableEffect(sheetController, halfPx, maxPx, dismissPx) {
    sheetController?.onDragDelta = { dy -> applyDragDelta(dy) }
    sheetController?.onDragStopped = { vy -> finishDrag(vy, allowDirectDismissAtHalf = true) }
    sheetController?.onToggleExpand = { animateToStage(!isExpanded) }
    onDispose {
      sheetController?.onDragDelta = null
      sheetController?.onDragStopped = null
      sheetController?.onToggleExpand = null
    }
  }

  val headerDragState = rememberDraggableState { dy -> applyDragDelta(dy) }

  val nestedExpandScroll =
    remember(halfPx, maxPx, dismissPx) {
      object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          if (source != NestedScrollSource.UserInput) return Offset.Zero
          // Pulling UP while not yet fully expanded -> drag sheet height up 1:1 BEFORE scrolling list
          if (available.y < 0f && liveHeightPx.floatValue < maxPx - 0.5f) {
            val prev = liveHeightPx.floatValue
            val next = (prev - available.y).coerceAtMost(maxPx)
            val consumedY = -(next - prev)
            liveHeightPx.floatValue = next
            heightDragChannel.trySend(next)
            return Offset(0f, consumedY)
          }
          return Offset.Zero
        }

        override fun onPostScroll(
          consumed: Offset,
          available: Offset,
          source: NestedScrollSource,
        ): Offset {
          if (source != NestedScrollSource.UserInput) return Offset.Zero
          // Pulling DOWN when list is at top -> collapse smoothly from 92% -> 55% first;
          // once at 55%, return Zero so ModalBottomSheet takes over seamlessly for dismiss.
          if (available.y > 0f && liveHeightPx.floatValue > halfPx + 0.5f) {
            val prev = liveHeightPx.floatValue
            val next = (prev - available.y).coerceAtLeast(halfPx)
            val consumedY = prev - next
            liveHeightPx.floatValue = next
            heightDragChannel.trySend(next)
            return Offset(0f, consumedY)
          }
          return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
          val current = liveHeightPx.floatValue
          if (current > halfPx + 1f && current < maxPx - 1f) {
            finishDrag(available.y, allowDirectDismissAtHalf = false)
            return available
          }
          if (current >= maxPx - 1f) isExpanded = true
          else if (current <= halfPx + 1f) isExpanded = false
          return Velocity.Zero
        }
      }
    }

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val dividerColor =
    if (isNothing) nothingTokens.border.copy(alpha = 0.65f)
    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
  val isDarkSheet = MaterialTheme.colorScheme.background.luminance() < 0.5f
  val sheetBgColor =
    when {
      isNothing -> nothingTokens.surface1
      isDarkSheet -> echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet
      else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
  val bottomFadeBrush =
    remember(sheetBgColor) {
      Brush.verticalGradient(
        0.0f to Color.Transparent,
        1.0f to sheetBgColor.copy(alpha = 0.96f),
      )
    }

  // Only translate the ModalBottomSheet Surface downward during an active pull-to-dismiss BELOW
  // halfPx. At rest (55% collapsed & 92% expanded), extraTranslationYPx stays strictly 0f so
  // Material 3's WindowInsets.navigationBars padding is NEVER pushed off-screen behind the
  // 3-button / gesture navigation bar.
  val pullDismissOffsetPx = (halfPx - heightPx.value).coerceAtLeast(0f)
  androidx.compose.runtime.SideEffect {
    sheetController?.extraTranslationYPx?.floatValue = pullDismissOffsetPx
  }
  DisposableEffect(sheetController) {
    onDispose {
      sheetController?.extraTranslationYPx?.floatValue = 0f
    }
  }

  val currentHeightDp =
    with(density) {
      heightPx.value.coerceIn(halfPx, maxPx).toDp()
    }

  Column(
    modifier =
      modifier.fillMaxWidth()
        .height(currentHeightDp)
        .nestedScroll(nestedExpandScroll),
  ) {
    // Pinned 48dp artwork + title + subtitle header (draggable 1:1 + tap to toggle)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .draggable(
            orientation = Orientation.Vertical,
            state = headerDragState,
            onDragStopped = { vy -> finishDrag(vy, allowDirectDismissAtHalf = true) },
          )
          .clickable { animateToStage(!isExpanded) }
          .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      if (showArtwork) {
        AsyncImage(
          model = artworkUrl,
          contentDescription = title,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(48.dp)
              .clip(artworkShape)
              .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Spacer(Modifier.width(12.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
          fontSize = 16.sp,
          lineHeight = 21.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
          Text(
            text = subtitle,
            color =
              if (isNothing) nothingTokens.textSecondary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      if (headerTrailing != null) {
        Spacer(Modifier.width(4.dp))
        headerTrailing()
      }
    }

    if (headerBanner != null) {
      headerBanner()
    }

    HorizontalDivider(color = dividerColor, thickness = 0.6.dp)

    val fadeHeightPx = with(density) { 28.dp.toPx() }
    val fadeEndColor = sheetBgColor.copy(alpha = 0.96f)
    LazyColumn(
      state = listState,
      modifier =
        Modifier.weight(1f, fill = true)
          .fillMaxWidth()
          .drawWithContent {
            drawContent()
            if (canScrollDown && size.height > 0f) {
              val h = minOf(fadeHeightPx, size.height)
              drawRect(
                brush =
                  Brush.verticalGradient(
                    colors = listOf(Color.Transparent, fadeEndColor),
                    startY = size.height - h,
                    endY = size.height,
                  ),
                topLeft = Offset(0f, size.height - h),
                size = androidx.compose.ui.geometry.Size(size.width, h),
              )
            }
          },
      contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
      content = content,
    )
  }
}

@Composable
internal fun SpotifySheetRow(
  @DrawableRes iconRes: Int,
  label: String,
  iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
  badge: String? = null,
  enabled: Boolean = true,
  onClick: () -> Unit,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val textColor =
    (if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface).let {
      if (enabled) it else it.copy(alpha = 0.45f)
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 52.dp)
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 12.dp),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      tint = if (enabled) iconTint else iconTint.copy(alpha = 0.45f),
      modifier = Modifier.size(24.dp),
    )
    Spacer(Modifier.width(18.dp))
    Text(
      text = label,
      color = textColor,
      fontSize = 16.sp,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (!badge.isNullOrBlank()) {
      Spacer(Modifier.width(8.dp))
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(6.dp),
      ) {
        Text(
          text = badge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
internal fun SpotifySheetRowCustomIcon(
  label: String,
  leading: @Composable () -> Unit,
  badge: String? = null,
  onClick: () -> Unit,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 52.dp)
        .clickable(onClick = onClick)
        .padding(horizontal = 20.dp, vertical = 12.dp),
  ) {
    Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) { leading() }
    Spacer(Modifier.width(18.dp))
    Text(
      text = label,
      color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface,
      fontSize = 16.sp,
      fontWeight = FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    if (!badge.isNullOrBlank()) {
      Spacer(Modifier.width(8.dp))
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(6.dp),
      ) {
        Text(
          text = badge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}

@Composable
internal fun SpotifyLikedSongsTile(isLiked: Boolean) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(24.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(
          Brush.linearGradient(
            colors =
              if (isLiked) listOf(Color(0xFF450AF5), Color(0xFFC4EFD9))
              else listOf(Color(0xFF3E3E42), Color(0xFF28282B)),
          ),
        ),
  ) {
    Icon(
      painter = painterResource(if (isLiked) R.drawable.favorite else R.drawable.favorite_border),
      contentDescription = null,
      tint = Color.White,
      modifier = Modifier.size(14.dp),
    )
  }
}

@Composable
internal fun SpotifySheetDivider() {
  // Unified Spotify-style sheet: keep only the single hairline under the header card;
  // action rows flow continuously without inner section divider lines.
  Spacer(modifier = Modifier.height(2.dp))
}
