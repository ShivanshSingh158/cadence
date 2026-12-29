/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package echo.music.iad1tya.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.SwipeSensitivityKey
import echo.music.iad1tya.constants.SwipeThumbnailKey
import echo.music.iad1tya.extensions.togglePlayPause
import echo.music.iad1tya.ui.component.NothingCircularProgressArtwork
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.rememberPreference
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Compact now playing controls docked inside the floating tab bar, mirroring the iOS 26 Apple Music
 * accessory: a wide pill above the tabs when the bar is expanded, and a slim strip between the tab
 * pill and the search tab when inline.
 *
 * Swiping the artwork/title area horizontally changes the song, honoring the same swipe preferences
 * and thresholds as [MiniPlayer]. Tapping the row invokes [onClick] (which opens the full player).
 */
@Composable
fun FloatingMiniPlayer(
  isInline: Boolean,
  contentColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  progress: Float? = null,
  progressProvider: (() -> Float)? = null,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val localMediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val isLanRemote by playerConnection.lanSync.isRemoteControlling.collectAsStateWithLifecycle()
  val lanRemoteMediaMetadata by
    playerConnection.lanSync.remoteMediaMetadata.collectAsStateWithLifecycle()
  val lanRemotePlaying by playerConnection.lanSync.remotePlaying.collectAsStateWithLifecycle()
  val mediaMetadata =
    if (isLanRemote) (lanRemoteMediaMetadata ?: localMediaMetadata) else localMediaMetadata
  val localIsPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
  val isPlaying = if (isLanRemote) lanRemotePlaying else localIsPlaying

  val swipeSensitivity by rememberPreference(SwipeSensitivityKey, 0.73f)
  val swipeThumbnailPref by rememberPreference(SwipeThumbnailKey, true)
  val listenTogetherManager = LocalListenTogetherManager.current
  val isListenTogetherGuest = listenTogetherManager?.let { it.isInRoom && !it.isHost } ?: false
  val swipeEnabled = swipeThumbnailPref && !isListenTogetherGuest

  val layoutDirection = LocalLayoutDirection.current
  val coroutineScope = rememberCoroutineScope()

  val density = LocalDensity.current
  val offsetXAnimatable = remember { Animatable(0f) }
  // Conflated drag channel: avoids allocating a coroutine on every pointer move sample.
  val dragChannel = remember { kotlinx.coroutines.channels.Channel<Float>(kotlinx.coroutines.channels.Channel.CONFLATED) }
  LaunchedEffect(dragChannel) {
    for (next in dragChannel) {
      offsetXAnimatable.snapTo(next)
    }
  }
  var dragStartTime by remember { mutableLongStateOf(0L) }
  var totalDragDistance by remember { mutableFloatStateOf(0f) }
  val lastResumeMsState = rememberLastResumeTimeMs()
  val animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.miniSwipeResetSpring

  val artSize = if (isInline) 32.dp else 44.dp
  val artCornerRadius =
    if (isInline) {
      echo.music.iad1tya.ui.theme.CadenceTokens.concentricRadius(outer = 24.dp, padding = 8.dp, preferredInner = 8.dp)
    } else {
      echo.music.iad1tya.ui.theme.CadenceTokens.concentricRadius(outer = 24.dp, padding = 12.dp, preferredInner = 10.dp)
    }
  val controlSize = 48.dp

  val currentItem = playerConnection.player.currentMediaItem
  val resolvedTitle =
    mediaMetadata?.title?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.displayTitle?.toString()?.takeIf { it.isNotBlank() }
      ?: ""

  val resolvedArtist =
    mediaMetadata?.artists?.joinToString { it.name }?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.artist?.toString()?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.albumArtist?.toString()?.takeIf { it.isNotBlank() }
      ?: ""

  val resolvedArtwork =
    mediaMetadata?.thumbnailUrl?.takeIf { it.isNotBlank() }
      ?: currentItem?.mediaMetadata?.artworkUri?.toString()
      ?: currentItem?.mediaMetadata?.extras?.getString("artwork_uri")

  val effectiveContentColor =
    if (contentColor.isSpecified && contentColor != Color.Transparent) {
      contentColor
    } else {
      if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White
    }

  // Subtle unified press scale matching CadenceMotion (0.97f shrink, zero bounce, reduced-motion aware).
  val pressInteractionSource = remember { MutableInteractionSource() }
  val isPressed by pressInteractionSource.collectIsPressedAsState()
  val reducedMotion = echo.music.iad1tya.ui.theme.LocalReducedMotion.current
  val pressScale by
    animateFloatAsState(
      targetValue = if (isPressed && !reducedMotion) 0.97f else 1f,
      animationSpec = echo.music.iad1tya.ui.theme.CadenceMotion.pressScaleSpring,
      label = "accessoryPressScale",
    )

  // Same structure as MiniPlayer: the drag detector sits on the outermost
  // container so the whole accessory is swipeable, and the entire content row
  // slides with the drag.
  Box(
    contentAlignment = Alignment.CenterStart,
    modifier =
      Modifier.graphicsLayer {
          scaleX = pressScale
          scaleY = pressScale
        }
        .then(modifier)
        .clipToBounds()
        .horizontalTrackSwipe(
          surface = SwipeGesturePolicy.Surface.DOCK,
          enabled = swipeEnabled,
          sensitivity = swipeSensitivity,
          canNextProvider = { isLanRemote || playerConnection.player.nextMediaItemIndex != -1 },
          canPreviousProvider = { isLanRemote || playerConnection.player.previousMediaItemIndex != -1 },
          isDock = true,
          lastResumeMs = lastResumeMsState.longValue,
          onVisualOffsetChange = { physicalPx -> dragChannel.trySend(physicalPx) },
          onSkipDecision = { decision, _ ->
            if (decision == SwipeGesturePolicy.Decision.PREVIOUS) {
              playerConnection.skipToPreviousItem()
            } else if (decision == SwipeGesturePolicy.Decision.NEXT) {
              playerConnection.seekToNext()
            }
            coroutineScope.launch { offsetXAnimatable.animateTo(0f, animationSpec) }
          },
          onCancelOrReset = {
            coroutineScope.launch { offsetXAnimatable.animateTo(0f, animationSpec) }
          },
        ),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .graphicsLayer { translationX = offsetXAnimatable.value }
          .clickable(
            interactionSource = pressInteractionSource,
            indication = null,
            onClick = onClick,
          )
          .padding(
            horizontal = if (isInline) 8.dp else if (MaterialTheme.isNothingTheme) 8.dp else 12.dp,
            vertical = if (isInline) 4.dp else if (MaterialTheme.isNothingTheme) 6.dp else 8.dp,
          ),
    ) {
      val isNothing = MaterialTheme.isNothingTheme
      val tokens = MaterialTheme.nothing
      if (isNothing && !isInline) {
        var polledProgress by remember(mediaMetadata?.id) { mutableFloatStateOf(0f) }
        LaunchedEffect(progress, progressProvider, isPlaying, mediaMetadata?.id) {
          if (progress != null) return@LaunchedEffect
          while (isActive) {
            polledProgress =
              if (progressProvider != null) {
                progressProvider()
              } else {
                val dur = playerConnection.player.duration
                val pos = playerConnection.player.currentPosition
                if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
              }
            if (!isPlaying) break
            delay(300L)
          }
        }
        val ringProgress = (progress ?: polledProgress).coerceIn(0f, 1f)
        NothingCircularProgressArtwork(
          progress = ringProgress,
          thumbnailUrl = resolvedArtwork,
          outerSize = 48.dp,
          artworkSize = 36.dp,
        )
      } else {
        val artContext = androidx.compose.ui.platform.LocalContext.current
        val artPx = with(androidx.compose.ui.platform.LocalDensity.current) { artSize.roundToPx().coerceAtLeast(64) }
        val artModel =
          remember(resolvedArtwork, artPx) {
            echo.music.iad1tya.utils.ArtworkCacheKey.request(
              context = artContext,
              rawUrl = resolvedArtwork,
              sizePx = artPx,
            )
          }
        AsyncImage(
          model = artModel,
          placeholder = painterResource(R.drawable.music_note),
          error = painterResource(R.drawable.music_note),
          fallback = painterResource(R.drawable.music_note),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(artSize)
              .clip(if (isNothing) CircleShape else RoundedCornerShape(artCornerRadius))
              .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        )
      }

      Spacer(Modifier.width(if (isInline) 8.dp else if (isNothing) 14.dp else 12.dp))

      if (isInline) {
        Text(
          text = resolvedTitle,
          style =
            if (isNothing) NothingTextStyles.trackTitle.copy(fontSize = 13.sp)
            else MaterialTheme.typography.bodySmall,
          color = effectiveContentColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      } else {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.Center,
        ) {
          Text(
            text = resolvedTitle,
            style =
              if (isNothing) {
                NothingTextStyles.trackTitle.copy(
                  fontSize = 15.5.sp,
                  lineHeight = 19.sp,
                  fontWeight = FontWeight.Medium,
                )
              } else {
                MaterialTheme.typography.bodyMedium
              },
            color = effectiveContentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (resolvedArtist.isNotBlank()) {
            if (isNothing) {
              Spacer(Modifier.height(3.dp))
            }
            Text(
              text = resolvedArtist,
              style =
                if (isNothing) NothingTextStyles.meta.copy(fontSize = 12.5.sp, lineHeight = 16.sp)
                else MaterialTheme.typography.bodySmall,
              color =
                if (isNothing) tokens.textSecondary else effectiveContentColor.copy(alpha = 0.7f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      if (isNothing) {
        if (!isInline) {
          IconButton(
            onClick = { playerConnection.seekToPrevious() },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.skip_previous),
              contentDescription = "Previous",
              tint = effectiveContentColor,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(Modifier.width(4.dp))
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(controlSize)
              .clip(CircleShape)
              .clickable { playerConnection.togglePlayPause() },
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(if (isInline) controlSize else 44.dp)
                .clip(CircleShape)
                .background(tokens.textPrimary),
          ) {
            Icon(
              painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = tokens.canvas,
              modifier = Modifier.size(if (isInline) 18.dp else 22.dp),
            )
          }
        }
        if (!isInline) {
          Spacer(Modifier.width(4.dp))
          IconButton(
            onClick = { playerConnection.seekToNext() },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.skip_next),
              contentDescription = "Next",
              tint = effectiveContentColor,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      } else {
        IconButton(
          onClick = { playerConnection.togglePlayPause() },
          modifier = Modifier.size(controlSize),
        ) {
          Icon(
            painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
            contentDescription = if (isPlaying) "Pause" else "Play",
            tint = effectiveContentColor,
          )
        }

        if (!isInline) {
          IconButton(
            onClick = { playerConnection.seekToNext() },
            modifier = Modifier.size(controlSize),
          ) {
            Icon(
              painter = painterResource(R.drawable.skip_next),
              contentDescription = "Next",
              tint = effectiveContentColor,
            )
          }
        }
      }
    }
  }
}
