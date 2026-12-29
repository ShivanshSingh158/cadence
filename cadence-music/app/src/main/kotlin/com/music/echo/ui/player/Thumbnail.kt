package echo.music.iad1tya.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.music.innertube.models.PODCAST_BROWSE_PREFIX
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.applecanvas.AppleMusicCanvasProvider
import echo.music.iad1tya.canvas.CanvasArtwork
import echo.music.iad1tya.canvas.TidalCanvasProvider
import echo.music.iad1tya.constants.CanvasThumbnailAnimationKey
import echo.music.iad1tya.constants.CropAlbumArtKey
import echo.music.iad1tya.constants.DataSaverEnabledKey
import echo.music.iad1tya.constants.HidePlayerThumbnailKey
import echo.music.iad1tya.constants.PlayerBackgroundStyle
import echo.music.iad1tya.constants.PlayerBackgroundStyleKey
import echo.music.iad1tya.constants.PlayerHorizontalPadding
import echo.music.iad1tya.constants.SwipeSensitivityKey
import echo.music.iad1tya.constants.RotatingThumbnailKey
import echo.music.iad1tya.constants.SwipeThumbnailKey
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.constants.ThumbnailCornerRadiusKey
import echo.music.iad1tya.extensions.metadata
import echo.music.iad1tya.listentogether.RoomRole
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.ui.component.NothingArtworkFrame
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.resize
import echo.music.iad1tya.ui.utils.ytimgFallbackUrl
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.isLocalMediaId
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Immutable
data class ThumbnailDimensions(
  val itemWidth: Dp,
  val containerSize: Dp,
  val thumbnailSize: Dp,
  val cornerRadius: Dp,
)

@Immutable data class MediaItemsData(val items: List<MediaItem>, val currentIndex: Int)

@Stable
private fun calculateThumbnailDimensions(
  containerWidth: Dp,
  containerHeight: Dp = containerWidth,
  horizontalPadding: Dp = PlayerHorizontalPadding,
  cornerRadius: Dp = ThumbnailCornerRadius,
  isLandscape: Boolean = false,
): ThumbnailDimensions {

  val effectiveSize =
    if (isLandscape) {
      minOf(containerWidth, containerHeight) - (horizontalPadding * 2)
    } else {
      val maxByWidth = containerWidth - (horizontalPadding * 2)
      val maxByHeight = (containerHeight - 12.dp).coerceAtLeast(160.dp)
      minOf(maxByWidth, maxByHeight)
    }
  return ThumbnailDimensions(
    itemWidth = containerWidth,
    containerSize = containerWidth,
    thumbnailSize = effectiveSize,
    cornerRadius = cornerRadius * 2,
  )
}

@Stable
private fun getMediaItems(player: Player, swipeThumbnail: Boolean): MediaItemsData {
  val timeline = player.currentTimeline
  val currentIndex = player.currentMediaItemIndex
  val shuffleModeEnabled = player.shuffleModeEnabled

  val currentMediaItem =
    try {
      player.currentMediaItem
    } catch (e: Exception) {
      null
    }

  val previousMediaItem =
    if (swipeThumbnail && !timeline.isEmpty) {
      val previousIndex =
        timeline.getPreviousWindowIndex(currentIndex, Player.REPEAT_MODE_OFF, shuffleModeEnabled)
      if (previousIndex != C.INDEX_UNSET) {
        try {
          player.getMediaItemAt(previousIndex)
        } catch (e: Exception) {
          null
        }
      } else null
    } else null

  val nextMediaItem =
    if (swipeThumbnail && !timeline.isEmpty) {
      val nextIndex =
        timeline.getNextWindowIndex(currentIndex, Player.REPEAT_MODE_OFF, shuffleModeEnabled)
      if (nextIndex != C.INDEX_UNSET) {
        try {
          player.getMediaItemAt(nextIndex)
        } catch (e: Exception) {
          null
        }
      } else null
    } else null

  val items = listOfNotNull(previousMediaItem, currentMediaItem, nextMediaItem)
  val currentMediaIndex = items.indexOf(currentMediaItem)

  return MediaItemsData(items, currentMediaIndex)
}

@Stable
@Composable
private fun getTextColor(playerBackground: PlayerBackgroundStyle): Color {
  return when (playerBackground) {
    PlayerBackgroundStyle.DEFAULT -> MaterialTheme.colorScheme.onBackground
    PlayerBackgroundStyle.BLUR,
    PlayerBackgroundStyle.GRADIENT,
    PlayerBackgroundStyle.GLOW_ANIMATED,
    PlayerBackgroundStyle.APPLE_MUSIC,
    PlayerBackgroundStyle.LIVE_MESH,
    PlayerBackgroundStyle.LIQUID_GLASS -> Color.White
  }
}

object CanvasArtworkPlaybackCache {
  private const val defaultMaxSize = 256
  private val map = LinkedHashMap<String, CanvasArtwork>(defaultMaxSize, 0.75f, true)
  @Volatile private var maxSize = defaultMaxSize

  @Synchronized
  fun get(mediaId: String): CanvasArtwork? {
    if (maxSize <= 0) return null
    return map[mediaId]
  }

  @Synchronized
  fun put(mediaId: String, artwork: CanvasArtwork) {
    val limit = maxSize
    if (limit <= 0) return
    if (mediaId.isBlank()) return
    map[mediaId] = artwork
    while (map.size > limit) {
      val it = map.entries.iterator()
      if (it.hasNext()) {
        it.next()
        it.remove()
      }
    }
  }

  @Synchronized
  fun clear() {
    map.clear()
  }

  init {
    echo.music.iad1tya.utils.DevicePerformanceGovernor.registerTrimListener { clear() }
  }

  @Synchronized
  fun setMaxSize(value: Int) {
    maxSize = value.coerceAtLeast(0)
    if (maxSize == 0) {
      map.clear()
      return
    }
    while (map.size > maxSize) {
      val it = map.entries.iterator()
      if (it.hasNext()) {
        it.next()
        it.remove()
      } else {
        break
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Thumbnail(
  sliderPositionProvider: () -> Long?,
  modifier: Modifier = Modifier,
  isPlayerExpanded: () -> Boolean = { true },
  isLandscape: Boolean = false,
  isListenTogetherGuest: Boolean = false,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val context = LocalContext.current
  val layoutDirection = LocalLayoutDirection.current

  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val error by playerConnection.error.collectAsStateWithLifecycle()
  val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
  val canSkipPrevious by playerConnection.canSkipPrevious.collectAsStateWithLifecycle()
  val canSkipNext by playerConnection.canSkipNext.collectAsStateWithLifecycle()

  val swipeThumbnailPref by rememberPreference(SwipeThumbnailKey, true)
  val swipeThumbnail = swipeThumbnailPref && !isListenTogetherGuest
  val hidePlayerThumbnail by rememberPreference(HidePlayerThumbnailKey, false)
  val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)
  val playerBackgroundPref by
    rememberEnumPreference(
      key = PlayerBackgroundStyleKey,
      defaultValue = PlayerBackgroundStyle.GRADIENT,
    )
  val isLocalMedia = mediaMetadata?.id?.isLocalMediaId() == true
  val isNothing = MaterialTheme.isNothingTheme
  val playerBackground = if (isNothing) PlayerBackgroundStyle.DEFAULT else playerBackgroundPref
  val thumbnailCornerRadius by rememberPreference(ThumbnailCornerRadiusKey, defaultValue = 3f)

  val textBackgroundColor =
    if (isNothing) MaterialTheme.nothing.textPrimary else getTextColor(playerBackground)

  val thumbnailLazyGridState = rememberLazyGridState()

  // The queue is a key too: songs added after the current one (autoplay, "Play next"), moved or
  // removed must update the swipeable neighbours, or there is no next song to swipe to until the
  // current song changes.
  val queueWindows by playerConnection.queueWindows.collectAsStateWithLifecycle()
  val mediaItemsData by
    remember(
      playerConnection.player.currentMediaItemIndex,
      playerConnection.player.shuffleModeEnabled,
      swipeThumbnail,
      mediaMetadata,
      queueWindows,
    ) {
      derivedStateOf { getMediaItems(playerConnection.player, swipeThumbnail) }
    }

  val mediaItems = mediaItemsData.items
  val currentMediaIndex = mediaItemsData.currentIndex

  val carouselDensity = LocalDensity.current
  val carouselSwipeSensitivity by
    rememberPreference(SwipeSensitivityKey, defaultValue = 0.73f)
  val carouselVelocityDp =
    SwipeGesturePolicy.Surface.MUSIC_COVER.fastSpeedDpPerSec *
      SwipeGesturePolicy.sensitivityMultiplier(carouselSwipeSensitivity)
  val thumbnailSnapLayoutInfoProvider =
    remember(thumbnailLazyGridState, carouselDensity, carouselVelocityDp) {
      ThumbnailSnapLayoutInfoProvider(
        lazyGridState = thumbnailLazyGridState,
        positionInLayout = { layoutSize, itemSize -> (layoutSize / 2f - itemSize / 2f) },
        velocityThreshold = with(carouselDensity) { carouselVelocityDp.dp.toPx() },
      )
    }

  val currentItem by remember { derivedStateOf { thumbnailLazyGridState.firstVisibleItemIndex } }
  val isScrollInProgress by remember { derivedStateOf { thumbnailLazyGridState.isScrollInProgress } }
  val isUserDragging by thumbnailLazyGridState.interactionSource.collectIsDraggedAsState()
  var pendingUserScroll by remember { mutableStateOf(false) }

  LaunchedEffect(isUserDragging) {
    if (isUserDragging) pendingUserScroll = true
  }

  // Only skip when a USER-initiated carousel drag finishes settling.
  // Never fire on programmatic animateScrollToItem, Next/Previous button taps, or initial mount.
  LaunchedEffect(isScrollInProgress) {
    if (isScrollInProgress) return@LaunchedEffect
    if (!pendingUserScroll) return@LaunchedEffect
    pendingUserScroll = false
    if (!swipeThumbnail || currentMediaIndex < 0) return@LaunchedEffect

    if (currentItem > currentMediaIndex && canSkipNext) {
      playerConnection.seekToNext()
    } else if (currentItem < currentMediaIndex && canSkipPrevious) {
      playerConnection.skipToPreviousItem()
    }
  }

  LaunchedEffect(mediaMetadata, canSkipPrevious, canSkipNext) {
    val index = maxOf(0, currentMediaIndex)
    if (index >= 0 && index < mediaItems.size) {
      try {
        thumbnailLazyGridState.animateScrollToItem(index)
      } catch (e: Exception) {
        thumbnailLazyGridState.scrollToItem(index)
      }
    }
  }

  LaunchedEffect(playerConnection.player.currentMediaItemIndex) {
    val index = mediaItemsData.currentIndex
    if (index >= 0 && index != currentItem) {
      thumbnailLazyGridState.scrollToItem(index)
    }
  }

  LaunchedEffect(mediaItems, mediaItemsData.currentIndex) {
    if (mediaItems.isEmpty()) return@LaunchedEffect
    val tier = echo.music.iad1tya.utils.DevicePerformanceGovernor.state.value.tier
    val isHighTier =
      tier == echo.music.iad1tya.utils.DevicePerformanceGovernor.PerformanceTier.HIGH
    val preloadSizePx = if (isHighTier) 1200 else 640
    val preloadTier =
      if (isHighTier) echo.music.iad1tya.utils.ArtworkCacheKey.Tier.FULL
      else echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO
    val idx = mediaItemsData.currentIndex.coerceIn(0, mediaItems.lastIndex)
    val windowStart = if (isHighTier) (idx - 1).coerceAtLeast(0) else idx
    val windowEnd = (idx + if (isHighTier) 2 else 1).coerceAtMost(mediaItems.lastIndex)
    for (i in windowStart..windowEnd) {
      val artworkUri =
        mediaItems[i].mediaMetadata.artworkUri?.toString()?.resize(preloadSizePx, preloadSizePx)
          ?: continue
      val request =
        echo.music.iad1tya.utils.ArtworkCacheKey.request(
          context = context,
          rawUrl = artworkUri,
          sizePx = preloadSizePx,
          tier = preloadTier,
        ) ?: continue
      SingletonImageLoader.get(context).enqueue(request)
    }
  }

  var showSeekEffect by remember { mutableStateOf(false) }
  var seekDirection by remember { mutableStateOf("") }

  Box(modifier = modifier) {
    AnimatedVisibility(
      visible = error != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier.fillMaxSize()
          .then(if (!isLandscape) Modifier.statusBarsPadding() else Modifier)
          .padding(top = 56.dp, start = 32.dp, end = 32.dp, bottom = 16.dp)
          .align(Alignment.Center),
    ) {
      error?.let { playbackError ->
        PlaybackError(
          error = playbackError,
          retry = {
            playerConnection.player.prepare()
            playerConnection.player.play()
          },
          modifier = Modifier.fillMaxSize(),
        )
      }
    }

    AnimatedVisibility(
      visible =
        error == null && !(playerBackground == PlayerBackgroundStyle.APPLE_MUSIC && !isLandscape),
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier.fillMaxSize().then(if (!isLandscape) Modifier.statusBarsPadding() else Modifier),
    ) {
      Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (isLandscape) Arrangement.Center else Arrangement.Top,
      ) {
        if (!isLandscape) {
          ThumbnailHeader(
            queueTitle = queueTitle,
            albumTitle = mediaMetadata?.album?.title,
            textColor = textBackgroundColor,
          )
        }

        BoxWithConstraints(
          contentAlignment = Alignment.Center,
          modifier =
            if (isLandscape) {
              Modifier.weight(1f, false)
            } else {
              Modifier.fillMaxSize()
            },
        ) {
          val dimensions =
            remember(maxWidth, maxHeight, isLandscape, thumbnailCornerRadius) {
              calculateThumbnailDimensions(
                containerWidth = maxWidth,
                containerHeight = maxHeight,
                cornerRadius = thumbnailCornerRadius.dp,
                isLandscape = isLandscape,
              )
            }

          val onSeekCallback = remember {
            { direction: String, showEffect: Boolean ->
              seekDirection = direction
              showSeekEffect = showEffect
            }
          }

          val isScrollEnabled by
            remember(swipeThumbnail) { derivedStateOf { swipeThumbnail && isPlayerExpanded() } }

          val boundedGridHeight =
            if (constraints.hasBoundedHeight) {
              maxHeight
            } else {
              dimensions.thumbnailSize + (PlayerHorizontalPadding * 2)
            }

          LazyHorizontalGrid(
            state = thumbnailLazyGridState,
            rows = GridCells.Fixed(1),
            flingBehavior = rememberSnapFlingBehavior(thumbnailSnapLayoutInfoProvider),
            userScrollEnabled = isScrollEnabled,
            modifier =
              if (isLandscape) {
                Modifier.size(dimensions.thumbnailSize + (PlayerHorizontalPadding * 2))
              } else {
                Modifier.fillMaxWidth().height(boundedGridHeight)
              },
          ) {
            items(
              items = mediaItems,
              key = { item -> item.mediaId.ifEmpty { "unknown_${item.hashCode()}" } },
            ) { item ->
              ThumbnailItem(
                item = item,
                dimensions = dimensions,
                hidePlayerThumbnail = hidePlayerThumbnail,
                cropAlbumArt = cropAlbumArt,
                textBackgroundColor = textBackgroundColor,
                layoutDirection = layoutDirection,
                onSeek = onSeekCallback,
                playerConnection = playerConnection,
                context = context,
                lazyGridState = thumbnailLazyGridState,
                isLandscape = isLandscape,
                isListenTogetherGuest = isListenTogetherGuest,
                currentMediaId = mediaMetadata?.id,
                currentMediaThumbnail = mediaMetadata?.thumbnailUrl,
                playerBackground = playerBackground,
              )
            }
          }
        }
      }
    }

    LaunchedEffect(showSeekEffect) {
      if (showSeekEffect) {
        delay(1000)
        showSeekEffect = false
      }
    }

    AnimatedVisibility(
      visible = showSeekEffect,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.Center),
    ) {
      SeekEffectOverlay(seekDirection = seekDirection)
    }
  }
}

@Composable
private fun ThumbnailHeader(
  queueTitle: String?,
  albumTitle: String?,
  textColor: Color,
  modifier: Modifier = Modifier,
) {
  val listenTogetherManager = LocalListenTogetherManager.current
  val listenTogetherRoleState = listenTogetherManager?.role?.collectAsStateWithLifecycle(initialValue = RoomRole.NONE)
  val isListenTogetherGuest by
    listenTogetherManager?.guestPlaybackRestricted?.collectAsStateWithLifecycle(initialValue = false)
      ?: remember { mutableStateOf(false) }

  if (listenTogetherRoleState?.value != RoomRole.NONE) {
    Box(
      modifier =
        modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 48.dp, bottom = 4.dp),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.align(Alignment.Center).padding(horizontal = 48.dp),
      ) {
        Text(
          text =
            if (listenTogetherRoleState?.value == RoomRole.HOST) "Hosting Listen Together"
            else "Listening Together",
          style = MaterialTheme.typography.titleMedium,
          color = textColor,
        )
      }
    }
  } else {
    Spacer(modifier = Modifier.height(48.dp))
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThumbnailItem(
  item: MediaItem,
  dimensions: ThumbnailDimensions,
  hidePlayerThumbnail: Boolean,
  cropAlbumArt: Boolean,
  textBackgroundColor: Color,
  layoutDirection: LayoutDirection,
  onSeek: (String, Boolean) -> Unit,
  playerConnection: echo.music.iad1tya.playback.PlayerConnection,
  context: android.content.Context,
  lazyGridState: androidx.compose.foundation.lazy.grid.LazyGridState,
  isLandscape: Boolean = false,
  isListenTogetherGuest: Boolean = false,
  currentMediaId: String? = null,
  currentMediaThumbnail: String? = null,
  playerBackground: PlayerBackgroundStyle = PlayerBackgroundStyle.DEFAULT,
  modifier: Modifier = Modifier,
) {
  val rotatingThumbnail by rememberPreference(RotatingThumbnailKey, defaultValue = false)
  val isPlaying by playerConnection.isPlaying.collectAsStateWithLifecycle()
  val isCurrentItem = item.mediaId == currentMediaId

  val motionBudget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
  val rotationState =
    if (isPlaying && rotatingThumbnail && isCurrentItem && motionBudget.animateInPlayer) {
      val infiniteTransition = rememberInfiniteTransition(label = "ThumbnailRotation")
      infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart,
          ),
        label = "Rotation",
      )
    } else {
      remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

  val dataSaverEnabled by rememberPreference(key = DataSaverEnabledKey, defaultValue = false)
  val canvasThumbnailAnimationPref by
    rememberPreference(CanvasThumbnailAnimationKey, defaultValue = false)
  val canvasThumbnailAnimation = if (dataSaverEnabled) false else canvasThumbnailAnimationPref

  Box(
    modifier =
      modifier
        .then(
          if (isLandscape) {
            Modifier.size(dimensions.thumbnailSize + (PlayerHorizontalPadding * 2))
          } else {
            Modifier.width(dimensions.itemWidth).fillMaxSize()
          },
        )
        .padding(horizontal = PlayerHorizontalPadding)
        .graphicsLayer {
          val layoutInfo = lazyGridState.layoutInfo
          val itemKey = item.mediaId.ifEmpty { "unknown_${item.hashCode()}" }
          val visibleItem = layoutInfo.visibleItemsInfo.find { it.key == itemKey }
          if (visibleItem != null) {
            val center = layoutInfo.viewportEndOffset / 2f
            val itemCenter = visibleItem.offset.x + (visibleItem.size.width / 2f)
            val distance = kotlin.math.abs(itemCenter - center)
            val fraction = (distance / visibleItem.size.width.toFloat()).coerceIn(0f, 1f)

            val targetScale = androidx.compose.ui.util.lerp(1f, 0.85f, fraction)
            scaleX = targetScale
            scaleY = targetScale
            alpha = androidx.compose.ui.util.lerp(1f, 0.3f, fraction)
          }
        }
        .pointerInput(Unit) {
          detectTapGestures(
            onDoubleTap = { offset ->
              if (isListenTogetherGuest) return@detectTapGestures

              val currentPosition = playerConnection.player.currentPosition
              val duration = playerConnection.player.duration
              val skipAmount = 10000

              val leftBound = size.width * 0.33f
              val rightBound = size.width * 0.66f

              val isLeftSide =
                (layoutDirection == LayoutDirection.Ltr && offset.x < leftBound) ||
                  (layoutDirection == LayoutDirection.Rtl && offset.x > rightBound)
              val isRightSide =
                (layoutDirection == LayoutDirection.Ltr && offset.x > rightBound) ||
                  (layoutDirection == LayoutDirection.Rtl && offset.x < leftBound)

              if (isLeftSide) {
                playerConnection.player.seekTo((currentPosition - skipAmount).coerceAtLeast(0))
                onSeek(context.getString(R.string.seek_backward_dynamic, skipAmount / 1000), true)
              } else if (isRightSide) {
                val targetPos =
                  if (duration > 0L) (currentPosition + skipAmount).coerceAtMost(duration)
                  else (currentPosition + skipAmount).coerceAtLeast(0L)
                playerConnection.player.seekTo(targetPos)
                onSeek(context.getString(R.string.seek_forward_dynamic, skipAmount / 1000), true)
              } else {
                if (playerConnection.player.playWhenReady) {
                  playerConnection.player.pause()
                } else {
                  playerConnection.player.play()
                }
              }
            },
          )
        },
    contentAlignment = Alignment.Center,
  ) {
    val isNothing = MaterialTheme.isNothingTheme
    val artworkContent: @Composable () -> Unit = {
      if (hidePlayerThumbnail) {
        HiddenThumbnailPlaceholder(textBackgroundColor = textBackgroundColor)
      } else if (item.mediaId.startsWith(echo.music.iad1tya.data.sources.radio.RADIO_MEDIA_PREFIX)) {
        val radioEntry =
          remember(item.mediaId) {
            echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.getEntry(item.mediaId)
          }
        val artworkUriToUse =
          radioEntry?.artworkUrl
            ?: item.mediaMetadata.artworkUri?.toString()
        echo.music.iad1tya.ui.player.RadioArtworkCard(
          stationName = item.mediaMetadata.title?.toString() ?: radioEntry?.title ?: "Live Radio",
          mediaId = item.mediaId,
          primaryUrl = artworkUriToUse,
          fallbackUrl = radioEntry?.fallbackArtworkUrl,
          isPlaying = isPlaying && item.mediaId == currentMediaId,
          compact = false,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        val artworkUriToUse =
          if (item.mediaId == currentMediaId && !currentMediaThumbnail.isNullOrBlank()) {
            currentMediaThumbnail
          } else {
            item.mediaMetadata.artworkUri?.toString()
          }

        ThumbnailImage(
          artworkUri = artworkUriToUse?.resize(1200, 1200),
          fallbackUri = artworkUriToUse,
          cropArtwork = cropAlbumArt,
        )
      }

      val isEpisode =
        item.metadata?.let { meta ->
          val durationMs = meta.duration * 1000L
          PodcastProgress.isPodcastPlayback(meta, durationMs) ||
            meta.musicVideoType == MUSIC_VIDEO_TYPE_PODCAST_EPISODE ||
            meta.artists.any { it.id?.startsWith(PODCAST_BROWSE_PREFIX) == true }
        } == true

      if (
        !isNothing &&
          !isEpisode &&
          canvasThumbnailAnimation &&
          motionBudget.allowCanvas &&
          motionBudget.isPlayerSheetSettled &&
          item.mediaId == currentMediaId &&
          !rotatingThumbnail &&
          (playerBackground != PlayerBackgroundStyle.APPLE_MUSIC || isLandscape)
      ) {
        var canvasArtwork by remember(item.mediaId) { mutableStateOf<CanvasArtwork?>(null) }
        var canvasFetchInFlight by remember(item.mediaId) { mutableStateOf(false) }
        val storefront = remember {
          val country = Locale.getDefault().country
          if (country.length == 2) country.lowercase(Locale.ROOT) else "us"
        }

        LaunchedEffect(item.mediaId) {
          CanvasArtworkPlaybackCache.get(item.mediaId)?.let { cached ->
            canvasArtwork = cached
            return@LaunchedEffect
          }

          try {
            val cached =
              kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val file = File(context.filesDir, "canvas_${item.mediaId}.json")
                if (file.exists()) Json.decodeFromString<CanvasArtwork>(file.readText()) else null
              }
            if (cached != null) {
              CanvasArtworkPlaybackCache.put(item.mediaId, cached)
              canvasArtwork = cached
              return@LaunchedEffect
            }
          } catch (e: Exception) {
            e.printStackTrace()
          }

          if (canvasFetchInFlight) return@LaunchedEffect
          canvasFetchInFlight = true
          try {
            val playerDurationSec =
              try {
                playerConnection.player.duration.takeIf { it > 0 }?.div(1000L)
              } catch (e: Exception) {
                null
              }

            val fetched =
              withContext(Dispatchers.IO) {
                val metadata = item.metadata
                val albumName =
                  (metadata?.album?.title ?: item.mediaMetadata.albumTitle)?.toString()
                val duration = metadata?.duration

                val songTitleRaw = item.mediaMetadata.title?.toString() ?: ""
                val artistNameRaw = item.mediaMetadata.artist?.toString() ?: ""

                val songTitle = normalizeCanvasSongTitle(songTitleRaw)
                val artistName = normalizeCanvasArtistName(artistNameRaw)

                val genuineCanvas =
                  linkedSetOf(
                      songTitle to artistName,
                      songTitleRaw to artistName,
                      songTitle to artistNameRaw,
                      songTitleRaw to artistNameRaw,
                    )
                    .filter { (s, a) -> s.isNotBlank() && a.isNotBlank() }
                    .firstNotNullOfOrNull { (s, a) ->
                      if (!albumName.isNullOrBlank()) {
                        AppleMusicCanvasProvider.getByAlbumArtist(
                            album = albumName,
                            artist = a,
                            storefront = storefront,
                          )
                          ?.takeIf { !it.preferredAnimationUrl.isNullOrBlank() }
                          ?.let {
                            return@firstNotNullOfOrNull it
                          }
                      }

                      Spotify.getCanvasForSong(title = s, artist = a)?.let { spotifyUrl ->
                        return@firstNotNullOfOrNull CanvasArtwork(
                          name = s,
                          artist = a,
                          animated = spotifyUrl,
                        )
                      }

                      AppleMusicCanvasProvider.getBySongArtist(
                          song = s,
                          artist = a,
                          album = albumName,
                          storefront = storefront,
                        )
                        ?.takeIf { !it.preferredAnimationUrl.isNullOrBlank() }
                        ?: TidalCanvasProvider.getBySongArtist(
                            song = s,
                            artist = a,
                            album = albumName,
                          )
                          ?.takeIf { !it.preferredAnimationUrl.isNullOrBlank() }
                    }

                // Only a real canvas: without one the cover stays. A video of the song from YouTube
                // was most often its still cover or an audio upload, zoomed in and softer.
                genuineCanvas
              }

            val requestedArtist = item.mediaMetadata.artist?.toString() ?: ""
            val requestedTitle = item.mediaMetadata.title?.toString() ?: ""

            val validated = fetched?.let { artwork ->
              if (artwork.isYouTubeSnippet) return@let artwork
              val resultArtist = artwork.artist
              val resultName = artwork.name

              val artistMatches =
                if (resultArtist != null && requestedArtist.isNotBlank()) {
                  val normalizedResult = normalizeCanvasArtistName(resultArtist)
                  val normalizedRequested = normalizeCanvasArtistName(requestedArtist)
                  resultArtist.contains(requestedArtist, ignoreCase = true) ||
                    requestedArtist.contains(resultArtist, ignoreCase = true) ||
                    normalizedResult.contains(normalizedRequested, ignoreCase = true) ||
                    normalizedRequested.contains(normalizedResult, ignoreCase = true)
                } else true

              val requestedAlbum = item.mediaMetadata.albumTitle?.toString() ?: ""
              val canvasAlbumName = artwork.albumName
              val canvasSongName = artwork.name

              val titleMatches =
                when {
                  canvasAlbumName != null && requestedAlbum.isNotBlank() -> {
                    val normalizedCanvasAlbum = normalizeCanvasSongTitle(canvasAlbumName)
                    val normalizedRequestedAlbum = normalizeCanvasSongTitle(requestedAlbum)
                    canvasAlbumName.contains(requestedAlbum, ignoreCase = true) ||
                      requestedAlbum.contains(canvasAlbumName, ignoreCase = true) ||
                      normalizedCanvasAlbum.contains(normalizedRequestedAlbum, ignoreCase = true) ||
                      normalizedRequestedAlbum.contains(normalizedCanvasAlbum, ignoreCase = true)
                  }
                  canvasSongName != null && requestedTitle.isNotBlank() -> {
                    val normalizedCanvasSong = normalizeCanvasSongTitle(canvasSongName)
                    val normalizedRequestedTitle = normalizeCanvasSongTitle(requestedTitle)
                    val normalizedRequestedAlbum =
                      if (requestedAlbum.isNotBlank()) normalizeCanvasSongTitle(requestedAlbum)
                      else ""
                    canvasSongName.contains(requestedTitle, ignoreCase = true) ||
                      requestedTitle.contains(canvasSongName, ignoreCase = true) ||
                      normalizedCanvasSong.contains(normalizedRequestedTitle, ignoreCase = true) ||
                      normalizedRequestedTitle.contains(normalizedCanvasSong, ignoreCase = true) ||
                      (requestedAlbum.isNotBlank() &&
                        (canvasSongName.contains(requestedAlbum, ignoreCase = true) ||
                          requestedAlbum.contains(canvasSongName, ignoreCase = true) ||
                          normalizedCanvasSong.contains(
                            normalizedRequestedAlbum,
                            ignoreCase = true,
                          ) ||
                          normalizedRequestedAlbum.contains(
                            normalizedCanvasSong,
                            ignoreCase = true,
                          )))
                  }
                  else -> true
                }

              if (artistMatches && titleMatches) {
                artwork
              } else {
                null
              }
            }

            canvasArtwork = validated
            if (validated != null) {
              CanvasArtworkPlaybackCache.put(item.mediaId, validated)
            }
          } finally {
            canvasFetchInFlight = false
          }
        }

        // Player.kt owns the single Canvas ExoPlayer / pool to avoid competing dual decoders mid-drag.
      }
    }

    if (isNothing) {
      NothingArtworkFrame(
        cornerRadius = 20.dp,
        showCropMarks = true,
        modifier = Modifier.size(dimensions.thumbnailSize),
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          artworkContent()
        }
      }
    } else {
      val thumbShape =
        if (rotatingThumbnail) {
          MaterialShapes.Clover8Leaf.toShape()
        } else {
          remember(dimensions.cornerRadius) { RoundedCornerShape(dimensions.cornerRadius) }
        }
      Box(
        modifier =
          Modifier.size(dimensions.thumbnailSize)
            .graphicsLayer { rotationZ = rotationState.value }
            .clip(thumbShape)
            .graphicsLayer { rotationZ = -rotationState.value },
      ) {
        artworkContent()
      }
    }
  }
}

@Composable
private fun HiddenThumbnailPlaceholder(textBackgroundColor: Color, modifier: Modifier = Modifier) {
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(if (isNothing) tokens.surface1 else MaterialTheme.colorScheme.surfaceVariant),
    contentAlignment = Alignment.Center,
  ) {
    val context = LocalContext.current
    Icon(
      painter = painterResource(echo.music.iad1tya.utils.IconUtils.getActiveLogoMarkRes(context)),
      contentDescription = stringResource(R.string.hide_player_thumbnail),
      tint = if (isNothing) tokens.textMuted else textBackgroundColor.copy(alpha = 0.7f),
      modifier = Modifier.size(120.dp),
    )
  }
}

@Composable
private fun ThumbnailImage(
  artworkUri: String?,
  cropArtwork: Boolean,
  modifier: Modifier = Modifier,
  fallbackUri: String? = null,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(if (isNothing) tokens.surface1 else MaterialTheme.colorScheme.surfaceVariant),
  ) {
    val context = LocalContext.current
    val paletteBg =
      remember(artworkUri, fallbackUri) {
        echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getCached(fallbackUri ?: artworkUri)
          ?.darkMutedColor
          ?.let { echo.music.iad1tya.ui.theme.ArtworkPaletteCache.clampDarkTint(it) }
      }
    var currentUrl by remember(artworkUri) { mutableStateOf(artworkUri) }
    var fallbackFailed by remember(fallbackUri) { mutableStateOf(false) }
    var heroFailed by remember(artworkUri, fallbackUri) { mutableStateOf(false) }
    val showFallbackLayer = !fallbackUri.isNullOrBlank() && fallbackUri != artworkUri
    val allImagesMissingOrFailed =
      (currentUrl.isNullOrBlank() || heroFailed) &&
        (!showFallbackLayer || fallbackFailed)
    val heroReq =
      remember(currentUrl, fallbackUri) {
        val target = currentUrl ?: fallbackUri
        echo.music.iad1tya.utils.ArtworkCacheKey.request(
          context = context,
          rawUrl = target,
          sizePx = 1200,
          tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.FULL,
        )
      }
    if (paletteBg != null) {
      Box(modifier = Modifier.fillMaxSize().background(paletteBg))
    }
    // Render already-cached unresized artwork immediately underneath so there is zero black box
    // while the 1200x1200 high-res cover finishes downloading (and keep it visible if 1200x1200 fails).
    if (showFallbackLayer) {
      val fallbackReq =
        remember(fallbackUri) {
          echo.music.iad1tya.utils.ArtworkCacheKey.request(
            context = context,
            rawUrl = fallbackUri,
            sizePx = 512,
            tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.HERO,
          )
        }
      AsyncImage(
        model = fallbackReq,
        contentDescription = null,
        contentScale = if (cropArtwork) ContentScale.Crop else ContentScale.Fit,
        onSuccess = { fallbackFailed = false },
        onError = { fallbackFailed = true },
        modifier = Modifier.fillMaxSize(),
      )
    }
    if (allImagesMissingOrFailed) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
          painter = painterResource(echo.music.iad1tya.utils.IconUtils.getActiveLogoMarkRes(context)),
          contentDescription = null,
          tint =
            if (isNothing) tokens.textMuted
            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
          modifier = Modifier.size(96.dp),
        )
      }
    }
    AsyncImage(
      model = heroReq,
      contentDescription = null,
      contentScale = if (cropArtwork) ContentScale.Crop else ContentScale.Fit,
      onSuccess = { heroFailed = false },
      onError = {
        val url = currentUrl
        val next =
          if (url != null) {
            ytimgFallbackUrl(url) ?: fallbackUri?.takeIf { it != url }
          } else null
        if (next != null) {
          currentUrl = next
        } else {
          heroFailed = true
        }
      },
      modifier = Modifier.fillMaxSize(),
    )
  }
}

@Composable
private fun SeekEffectOverlay(seekDirection: String, modifier: Modifier = Modifier) {
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  if (isNothing) {
    Text(
      text = seekDirection.uppercase(),
      color = tokens.textPrimary,
      style = NothingTextStyles.monoBadge,
      textAlign = TextAlign.Center,
      modifier =
        modifier
          .background(tokens.surface1, CircleShape)
          .border(1.dp, tokens.border, CircleShape)
          .padding(horizontal = 14.dp, vertical = 6.dp),
    )
  } else {
    Text(
      text = seekDirection,
      color = Color.White,
      fontSize = 16.sp,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
      modifier =
        modifier.background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(8.dp)).padding(8.dp),
    )
  }
}

private val CANVAS_BRACKETS_REGEX = Regex("\\s*\\[[^]]*]")
private val CANVAS_FEAT_PARENS_REGEX =
  Regex(
    "\\s*\\((?:feat\\.?|ft\\.?|featuring|with)\\b[^)]*\\)",
    RegexOption.IGNORE_CASE,
  )
private val CANVAS_TAG_PARENS_REGEX =
  Regex(
    "\\s*\\((?:official\\s*)?(?:music\\s*)?(?:video|mv|lyrics?|audio|visualizer|live|remaster(?:ed)?|version|edit|mix|remix)[^)]*\\)",
    RegexOption.IGNORE_CASE,
  )
private val CANVAS_TAG_SUFFIX_REGEX =
  Regex(
    "\\s*-\\s*(?:official\\s*)?(?:music\\s*)?(?:video|mv|lyrics?|audio|visualizer|live|remaster(?:ed)?|version|edit|mix|remix)\\b.*$",
    RegexOption.IGNORE_CASE,
  )
private val CANVAS_MULTI_SPACE_REGEX = Regex("\\s+")
private val CANVAS_ARTIST_SPLIT_REGEX =
  Regex(
    "(?:\\s*,\\s*|\\s*&\\s*|\\s+×\\s+|\\s+x\\s+|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b)",
    RegexOption.IGNORE_CASE,
  )

internal fun normalizeCanvasSongTitle(raw: String): String {
  val stripped =
    raw
      .replace(CANVAS_BRACKETS_REGEX, "")
      .replace(CANVAS_FEAT_PARENS_REGEX, "")
      .replace(CANVAS_TAG_PARENS_REGEX, "")
      .replace(CANVAS_TAG_SUFFIX_REGEX, "")
      .replace(CANVAS_MULTI_SPACE_REGEX, " ")
      .trim()

  return stripped.trim('-').replace(CANVAS_MULTI_SPACE_REGEX, " ").trim()
}

internal fun normalizeCanvasArtistName(raw: String): String {
  val first =
    raw
      .split(CANVAS_ARTIST_SPLIT_REGEX, limit = 2)
      .firstOrNull()
      .orEmpty()

  return first.replace(CANVAS_MULTI_SPACE_REGEX, " ").trim()
}

internal fun splitAndNormalizeArtists(raw: String): List<String> {
  return raw
    .split(CANVAS_ARTIST_SPLIT_REGEX)
    .map { it.replace(CANVAS_MULTI_SPACE_REGEX, " ").trim() }
    .filter { it.isNotEmpty() }
}
