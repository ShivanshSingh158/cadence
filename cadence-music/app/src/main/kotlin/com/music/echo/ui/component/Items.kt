package echo.music.iad1tya.ui.component

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import echo.music.iad1tya.extensions.metadata
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.zIndex
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.Download.STATE_COMPLETED
import androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING
import androidx.media3.exoplayer.offline.Download.STATE_QUEUED
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.CropAlbumArtKey
import echo.music.iad1tya.constants.GridItemSize
import echo.music.iad1tya.constants.GridItemsSizeKey
import echo.music.iad1tya.constants.GridThumbnailHeight
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.constants.ListThumbnailSize
import echo.music.iad1tya.constants.SmallGridThumbnailHeight
import echo.music.iad1tya.constants.SwipeToSongKey
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.playback.queues.LocalAlbumRadio
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.resize
import echo.music.iad1tya.utils.joinByBullet
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.utils.reportException
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val ActiveBoxAlpha = 0.6f

@Composable
fun currentGridThumbnailHeight(): Dp {
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  return if (gridItemSize == GridItemSize.BIG) GridThumbnailHeight else SmallGridThumbnailHeight
}

// Rows sit on the background by default, as on YouTube Music: the filled cards with dividers
// made every list heavier than the covers around it. A caller can still pass a color.
@Composable
inline fun ListItem(
  modifier: Modifier = Modifier,
  title: String,
  noinline subtitle: (@Composable RowScope.() -> Unit)? = null,
  thumbnailContent: @Composable () -> Unit,
  trailingContent: @Composable RowScope.() -> Unit = {},
  isSelected: Boolean? = false,
  isActive: Boolean = false,
  isAvailable: Boolean = true,
  shape: Shape = RectangleShape,
  drawHighlight: Boolean = true,
  horizontalPadding: Dp = 4.dp,
  color: Color = Color.Transparent,
  verticalPadding: Dp = 2.dp,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val effectiveShape =
    if (isNothing && shape == RectangleShape) RoundedCornerShape(14.dp) else shape
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.padding(vertical = verticalPadding)
        .padding(horizontal = horizontalPadding)
        .clip(effectiveShape)
        .background(
          color =
            if (isNothing) {
              when {
                isActive || (isSelected == true && drawHighlight) -> nothingTokens.surface2
                else -> color
              }
            } else {
              when {
                isSelected == true && drawHighlight ->
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else -> color
              }
            },
        )
        .then(
          if (isNothing && (isActive || (isSelected == true && drawHighlight))) {
            Modifier.border(
              1.dp,
              if (isSelected == true) NothingRed else nothingTokens.border,
              effectiveShape,
            )
          } else {
            Modifier
          },
        )
        .then(modifier)
        .heightIn(min = ListItemHeight),
  ) {
    Box(
      modifier = Modifier.padding(start = 12.dp, top = 4.dp, end = 6.dp, bottom = 4.dp),
      contentAlignment = Alignment.Center,
    ) {
      thumbnailContent()
      if (!isAvailable) {
        Box(
          modifier =
            Modifier.size(ListThumbnailSize)
              .align(Alignment.Center)
              .background(
                Color.Black.copy(alpha = 0.25f),
                RoundedCornerShape(ThumbnailCornerRadius),
              ),
        ) {
          Icon(
            painter = painterResource(R.drawable.offline),
            contentDescription = null,
            tint = Color.White,
            modifier =
              Modifier.size(ListThumbnailSize / 2).align(Alignment.Center).graphicsLayer {
                alpha = 1f
              },
          )
        }
      }
    }
    Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
      Text(
        text = title,
        style =
          if (isNothing) NothingTextStyles.trackTitle.copy(fontSize = 15.sp)
          else MaterialTheme.typography.titleMedium,
        color =
          when {
            isActive -> echo.music.iad1tya.ui.theme.CadenceTokens.accent
            isNothing -> nothingTokens.textPrimary
            else -> LocalContentColor.current
          },
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )

      if (subtitle != null) {
        Row(verticalAlignment = Alignment.CenterVertically) { subtitle() }
      }
    }

    trailingContent()
  }
}

@Composable
fun ListItem(
  modifier: Modifier = Modifier,
  title: String,
  subtitle: AnnotatedString?,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailContent: @Composable () -> Unit,
  trailingContent: @Composable RowScope.() -> Unit = {},
  isSelected: Boolean? = false,
  isActive: Boolean = false,
  shape: Shape = RectangleShape,
  drawHighlight: Boolean = true,
  horizontalPadding: Dp = 4.dp,
  color: Color = Color.Transparent,
  verticalPadding: Dp = 2.dp,
) =
  ListItem(
    title = title,
    subtitle = {
      badges()
      if (subtitle != null) {
        val isNothing = MaterialTheme.isNothingTheme
        Text(
          text = subtitle,
          style =
            if (isNothing) NothingTextStyles.meta
            else MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          color =
            if (isNothing) MaterialTheme.nothing.textSecondary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    thumbnailContent = thumbnailContent,
    trailingContent = trailingContent,
    modifier = modifier,
    isSelected = isSelected,
    isActive = isActive,
    shape = shape,
    drawHighlight = drawHighlight,
    horizontalPadding = horizontalPadding,
    color = color,
    verticalPadding = verticalPadding,
  )

@Composable
fun ListItem(
  modifier: Modifier = Modifier,
  title: String,
  subtitle: String?,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailContent: @Composable () -> Unit,
  trailingContent: @Composable RowScope.() -> Unit = {},
  isSelected: Boolean? = false,
  isActive: Boolean = false,
  shape: Shape = RectangleShape,
  drawHighlight: Boolean = true,
  horizontalPadding: Dp = 4.dp,
  color: Color = Color.Transparent,
  verticalPadding: Dp = 2.dp,
) =
  ListItem(
    title = title,
    subtitle = {
      badges()

      if (!subtitle.isNullOrEmpty()) {
        val isNothing = MaterialTheme.isNothingTheme
        Text(
          text = subtitle,
          color =
            if (isNothing) MaterialTheme.nothing.textSecondary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          style =
            if (isNothing) NothingTextStyles.meta
            else MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    thumbnailContent = thumbnailContent,
    trailingContent = trailingContent,
    modifier = modifier,
    isSelected = isSelected,
    isActive = isActive,
    shape = shape,
    drawHighlight = drawHighlight,
    horizontalPadding = horizontalPadding,
    color = color,
    verticalPadding = verticalPadding,
  )

@Composable
fun GridItem(
  modifier: Modifier = Modifier,
  title: @Composable () -> Unit,
  subtitle: @Composable () -> Unit,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailContent: @Composable BoxScope.() -> Unit,
  thumbnailRatio: Float = 1f,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) {
  val gridHeight = currentGridThumbnailHeight()
  Column(
    modifier =
      if (fillMaxWidth) {
        modifier.padding(12.dp).fillMaxWidth()
      } else {
        modifier.padding(12.dp).width(gridHeight * thumbnailRatio)
      },
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        if (fillMaxWidth) {
            Modifier.fillMaxWidth()
          } else {
            Modifier.height(gridHeight)
          }
          .aspectRatio(thumbnailRatio),
    ) {
      thumbnailContent()
    }

    Spacer(modifier = Modifier.height(6.dp))

    title()

    Row(verticalAlignment = Alignment.CenterVertically) {
      badges()

      subtitle()
    }
  }
}

@Composable
fun GridItem(
  modifier: Modifier = Modifier,
  title: String,
  subtitle: String,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailContent: @Composable BoxScope.() -> Unit,
  thumbnailRatio: Float = 1f,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    modifier = modifier,
    title = {
      val isNothing = MaterialTheme.isNothingTheme
      Text(
        text = title,
        style = if (isNothing) NothingTextStyles.trackTitle else MaterialTheme.typography.bodyLarge,
        color = if (isNothing) MaterialTheme.nothing.textPrimary else LocalContentColor.current,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    subtitle = {
      val isNothing = MaterialTheme.isNothingTheme
      Text(
        text = subtitle,
        style = if (isNothing) NothingTextStyles.meta else MaterialTheme.typography.bodyMedium,
        color =
          if (isNothing) MaterialTheme.nothing.textSecondary
          else MaterialTheme.colorScheme.secondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    },
    thumbnailContent = thumbnailContent,
    thumbnailRatio = thumbnailRatio,
    fillMaxWidth = fillMaxWidth,
  )

@Composable
fun SongListItem(
  song: Song,
  modifier: Modifier = Modifier,
  albumIndex: Int? = null,
  showLikedIcon: Boolean = true,
  showInLibraryIcon: Boolean = false,
  showDownloadIcon: Boolean = true,
  showSize: Boolean = false,
  badges: @Composable RowScope.() -> Unit = {
    val showSaved =
      (showLikedIcon && song.song.liked) || (showInLibraryIcon && song.song.inLibrary != null)
    if (showSaved) {
      Icon.Favorite()
    }
    if (song.song.explicit) {
      Icon.Explicit()
    }
    if (showDownloadIcon) {
      val downloadUtil = LocalDownloadUtil.current
      val download by downloadUtil.getDownload(song.id).collectAsStateWithLifecycle(initialValue = null)
      val pinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
      Icon.Download(
        state = download?.state,
        percentDownloaded = download?.percentDownloaded ?: -1f,
        isPinned = song.id in pinnedIds,
      )
    }
  },
  isSelected: Boolean = false,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  isSwipeable: Boolean = true,
  onSelectionChange: (Boolean) -> Unit = {},
  trailingContent: @Composable RowScope.() -> Unit = {},
  drawHighlight: Boolean = true,
  shape: Shape = RectangleShape,
  color: Color = Color.Transparent,
  horizontalPadding: Dp = 4.dp,
  onArtistClick: ((echo.music.iad1tya.ui.screens.playlist.PlaylistArtistLink) -> Unit)? = null,
) {
  val swipeEnabled by rememberPreference(SwipeToSongKey, defaultValue = true)
  val durationText = makeTimeString(song.song.duration * 1000L)
  val sizeText =
    if (showSize && song.format?.contentLength != null) {
      android.text.format.Formatter.formatFileSize(
        LocalContext.current,
        song.format!!.contentLength,
      )
    } else null

  val content: @Composable () -> Unit = {
    val songSubtitleString =
      joinByBullet(
        song.artists.joinToString { it.name },
        durationText,
        sizeText,
      )
    // Keep compact song rows free of nested inline artist links so tapping anywhere plays the song.
    ListItem(
      title = song.song.title,
      subtitle = songSubtitleString,
      badges = badges,
      thumbnailContent = {
        ItemThumbnail(
          thumbnailUrl = song.thumbnailUrl,
          albumIndex = albumIndex,
          isSelected = isSelected,
          isActive = isActive,
          isPlaying = isPlaying,
          shape = RoundedCornerShape(ThumbnailCornerRadius),
          modifier = Modifier.size(ListThumbnailSize),
        )
      },
      trailingContent = trailingContent,
      modifier = modifier,
      isSelected = isSelected,
      isActive = isActive,
      shape = shape,
      color = color,
      drawHighlight = drawHighlight,
      horizontalPadding = horizontalPadding,
    )
  }

  if (isSwipeable && swipeEnabled) {
    SwipeToSongBox(mediaItem = song.toMediaItem(), modifier = Modifier.fillMaxWidth()) { content() }
  } else {
    content()
  }
}

@Composable
fun SongGridItem(
  song: Song,
  modifier: Modifier = Modifier,
  showLikedIcon: Boolean = true,
  showInLibraryIcon: Boolean = false,
  showDownloadIcon: Boolean = true,
  badges: @Composable RowScope.() -> Unit = {
    val showSaved =
      (showLikedIcon && song.song.liked) || (showInLibraryIcon && song.song.inLibrary != null)
    if (showSaved) {
      Icon.Favorite()
    }
    if (showDownloadIcon) {
      val downloadUtil = LocalDownloadUtil.current
      val download by downloadUtil.getDownload(song.id).collectAsStateWithLifecycle(initialValue = null)
      val pinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
      Icon.Download(
        state = download?.state,
        percentDownloaded = download?.percentDownloaded ?: -1f,
        isPinned = song.id in pinnedIds,
      )
    }
  },
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    title = {
      Text(
        text = song.song.title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    subtitle = {
      Text(
        text =
          joinByBullet(
            song.artists.joinToString { it.name },
            makeTimeString(song.song.duration * 1000L),
          ),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    },
    badges = badges,
    thumbnailContent = {
      val gridHeight = currentGridThumbnailHeight()
      ItemThumbnail(
        thumbnailUrl = song.thumbnailUrl,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = Modifier.size(gridHeight),
      )
      if (!isActive) {
        OverlayPlayButton(visible = true)
      }
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun ArtistListItem(
  artist: Artist,
  modifier: Modifier = Modifier,
  color: Color = Color.Transparent,
  shape: Shape = RectangleShape,
  badges: @Composable RowScope.() -> Unit = {
    if (artist.artist.bookmarkedAt != null) {
      Icon.Favorite()
    }
  },
  subtitleOverride: String? = null,
  trailingContent: @Composable RowScope.() -> Unit = {},
) =
  ListItem(
    title = artist.artist.name,
    subtitle =
      subtitleOverride
        ?: if (artist.songCount > 0) {
          pluralStringResource(R.plurals.n_song, artist.songCount, artist.songCount)
        } else {
          "Artist"
        },
    badges = badges,
    thumbnailContent = {
      val artistContext = LocalContext.current
      val artistDensity = androidx.compose.ui.platform.LocalDensity.current
      val artistSizePx = remember(artistDensity) { with(artistDensity) { ListThumbnailSize.roundToPx() }.coerceAtLeast(1) }
      val artistThumbUrl = artist.artist.thumbnailUrl
      val artistRequest =
        remember(artistThumbUrl, artistSizePx, artistContext) {
          echo.music.iad1tya.utils.ArtworkCacheKey.request(
            context = artistContext,
            rawUrl = artistThumbUrl?.resize(544, 544),
            sizePx = artistSizePx,
          )
        }
      AsyncImage(
        model = artistRequest,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(ListThumbnailSize).clip(CircleShape),
      )
    },
    trailingContent = trailingContent,
    shape = shape,
    color = color,
    modifier = modifier,
  )

@Composable
fun ArtistGridItem(
  artist: Artist,
  modifier: Modifier = Modifier,
  badges: @Composable RowScope.() -> Unit = {
    if (artist.artist.bookmarkedAt != null) {
      Icon.Favorite()
    }
  },
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    title = artist.artist.name,
    subtitle = pluralStringResource(R.plurals.n_song, artist.songCount, artist.songCount),
    badges = badges,
    thumbnailContent = {
      val artistContext = LocalContext.current
      val artistDensity = androidx.compose.ui.platform.LocalDensity.current
      val artistGridHeight = currentGridThumbnailHeight()
      val artistSizePx =
        remember(artistGridHeight, artistDensity) {
          with(artistDensity) { artistGridHeight.roundToPx() }.coerceAtLeast(1)
        }
      val artistThumbUrl = artist.artist.thumbnailUrl
      val artistRequest =
        remember(artistThumbUrl, artistSizePx, artistContext) {
          echo.music.iad1tya.utils.ArtworkCacheKey.request(
            context = artistContext,
            rawUrl = artistThumbUrl?.resize(544, 544),
            sizePx = artistSizePx,
          )
        }
      AsyncImage(
        model = artistRequest,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().clip(CircleShape),
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun AlbumListItem(
  album: Album,
  modifier: Modifier = Modifier,
  color: Color = Color.Transparent,
  shape: Shape = RectangleShape,
  showLikedIcon: Boolean = true,
  badges: @Composable RowScope.() -> Unit = {
    val downloadUtil = LocalDownloadUtil.current
    val database = LocalDatabase.current

    val songs by
      produceState<List<Song>>(initialValue = emptyList(), album.id) {
        withContext(Dispatchers.IO) { value = database.albumSongs(album.id).first() }
      }

    val allDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()

    val downloadState by
      remember(songs, allDownloads) {
        androidx.compose.runtime.mutableIntStateOf(
          if (songs.isEmpty()) {
            Download.STATE_STOPPED
          } else {
            when {
              songs.all { allDownloads[it.id]?.state == STATE_COMPLETED } -> STATE_COMPLETED
              songs.any { allDownloads[it.id]?.state in listOf(STATE_QUEUED, STATE_DOWNLOADING) } ->
                STATE_DOWNLOADING
              else -> Download.STATE_STOPPED
            }
          },
        )
      }

    if (showLikedIcon && album.album.bookmarkedAt != null) {
      Icon.Favorite()
    }
    if (album.album.explicit) {
      Icon.Explicit()
    }
    Icon.Download(downloadState)
  },
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  subtitleOverride: String? = null,
  trailingContent: @Composable RowScope.() -> Unit = {},
) =
  ListItem(
    title = album.album.title,
    subtitle =
      subtitleOverride
        ?: joinByBullet(
          album.artists.joinToString { it.name }.takeIf { it.isNotBlank() },
          album.album.songCount.takeIf { it > 0 }?.let {
            pluralStringResource(R.plurals.n_song, it, it)
          },
          album.album.year?.takeIf { it > 0 }?.toString(),
        ).ifBlank { "Album" },
    badges = badges,
    thumbnailContent = {
      ItemThumbnail(
        thumbnailUrl = album.album.thumbnailUrl,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = Modifier.size(ListThumbnailSize),
      )
    },
    trailingContent = trailingContent,
    shape = shape,
    color = color,
    modifier = modifier,
  )

@Composable
fun AlbumGridItem(
  album: Album,
  modifier: Modifier = Modifier,
  coroutineScope: CoroutineScope,
  badges: @Composable RowScope.() -> Unit = {
    val downloadUtil = LocalDownloadUtil.current
    val database = LocalDatabase.current

    val songs by
      produceState<List<Song>>(initialValue = emptyList(), album.id) {
        withContext(Dispatchers.IO) { value = database.albumSongs(album.id).first() }
      }

    val allDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()

    val downloadState by
      remember(songs, allDownloads) {
        androidx.compose.runtime.mutableIntStateOf(
          if (songs.isEmpty()) {
            Download.STATE_STOPPED
          } else {
            when {
              songs.all { allDownloads[it.id]?.state == STATE_COMPLETED } -> STATE_COMPLETED
              songs.any { allDownloads[it.id]?.state in listOf(STATE_QUEUED, STATE_DOWNLOADING) } ->
                STATE_DOWNLOADING
              else -> Download.STATE_STOPPED
            }
          },
        )
      }

    if (album.album.bookmarkedAt != null) {
      Icon.Favorite()
    }
    if (album.album.explicit) {
      Icon.Explicit()
    }
    Icon.Download(downloadState)
  },
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    title = {
      Text(
        text = album.album.title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    subtitle = {
      Text(
        text = album.artists.joinToString { it.name },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    },
    badges = badges,
    thumbnailContent = {
      val database = LocalDatabase.current
      val playerConnection = LocalPlayerConnection.current ?: return@GridItem
      val scope = rememberCoroutineScope()

      ItemThumbnail(
        thumbnailUrl = album.album.thumbnailUrl,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
      )

      AlbumPlayButton(
        visible = !isActive,
        onClick = {
          scope.launch {
            val albumWithSongs =
              withContext(Dispatchers.IO) { database.albumWithSongs(album.id).firstOrNull() }
            albumWithSongs?.let { playerConnection.playQueue(LocalAlbumRadio(it)) }
          }
        },
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun PlaylistListItem(
  playlist: Playlist,
  modifier: Modifier = Modifier,
  color: Color = Color.Transparent,
  autoPlaylist: Boolean = false,
  badges: @Composable RowScope.() -> Unit = {
    val downloadUtil = LocalDownloadUtil.current
    val database = LocalDatabase.current

    val songs by
      produceState<List<Song>>(initialValue = emptyList(), playlist.id) {
        withContext(Dispatchers.IO) {
          value = database.playlistSongs(playlist.id).first().map { it.song }
        }
      }

    val allDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()

    val downloadState by
      remember(songs, allDownloads) {
        androidx.compose.runtime.mutableIntStateOf(
          if (songs.isEmpty()) {
            Download.STATE_STOPPED
          } else {
            when {
              songs.all { allDownloads[it.id]?.state == STATE_COMPLETED } -> STATE_COMPLETED
              songs.any { allDownloads[it.id]?.state in listOf(STATE_QUEUED, STATE_DOWNLOADING) } ->
                STATE_DOWNLOADING
              else -> Download.STATE_STOPPED
            }
          },
        )
      }

    // Legacy PlaylistEntity.isPinned removed; Library UI pins live exclusively in LibraryActivityStore (MAX_PINS = 8).
    Icon.Download(downloadState)
  },
  trailingContent: @Composable RowScope.() -> Unit = {},
  shape: Shape = androidx.compose.ui.graphics.RectangleShape,
  subtitleOverride: String? = null,
) =
  ListItem(
    title = playlist.playlist.name,
    subtitle =
      subtitleOverride
        ?: if (autoPlaylist) {
          ""
        } else {
          val remoteCount = playlist.playlist.remoteSongCount
          if (playlist.songCount == 0 && remoteCount != null) {
            pluralStringResource(R.plurals.n_song, remoteCount, remoteCount)
          } else {
            pluralStringResource(R.plurals.n_song, playlist.songCount, playlist.songCount)
          }
        },
    badges = badges,
    thumbnailContent = {
      PlaylistThumbnail(
        thumbnails = playlist.thumbnails,
        size = ListThumbnailSize,
        placeHolder = {
          val brandContext = LocalContext.current
          val painter =
            when (playlist.playlist.name) {
              stringResource(R.string.liked) -> R.drawable.favorite_border
              stringResource(R.string.offline) -> R.drawable.offline
              stringResource(R.string.cached_playlist) -> R.drawable.cached
              stringResource(R.string.uploaded_playlist) -> R.drawable.backup
              else -> if (autoPlaylist) R.drawable.trending_up else echo.music.iad1tya.utils.IconUtils.getActiveLogoMarkRes(brandContext)
            }
          Icon(
            painter = painterResource(painter),
            contentDescription = null,
            tint = LocalContentColor.current.copy(alpha = 0.8f),
            modifier = Modifier.size(ListThumbnailSize / 2),
          )
        },
        shape = RoundedCornerShape(ThumbnailCornerRadius),
      )
    },
    trailingContent = trailingContent,
    modifier = modifier,
    shape = shape,
    color = color,
  )

@Composable
fun PlaylistGridItem(
  playlist: Playlist,
  modifier: Modifier = Modifier,
  autoPlaylist: Boolean = false,
  badges: @Composable RowScope.() -> Unit = {
    val downloadUtil = LocalDownloadUtil.current
    val database = LocalDatabase.current

    val songs by
      produceState<List<Song>>(initialValue = emptyList(), playlist.id) {
        withContext(Dispatchers.IO) {
          value = database.playlistSongs(playlist.id).first().map { it.song }
        }
      }

    val allDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()

    val downloadState by
      remember(songs, allDownloads) {
        mutableIntStateOf(
          if (songs.isEmpty()) {
            Download.STATE_STOPPED
          } else {
            when {
              songs.all { allDownloads[it.id]?.state == STATE_COMPLETED } -> STATE_COMPLETED
              songs.any { allDownloads[it.id]?.state in listOf(STATE_QUEUED, STATE_DOWNLOADING) } ->
                STATE_DOWNLOADING
              else -> Download.STATE_STOPPED
            }
          },
        )
      }

    // Legacy PlaylistEntity.isPinned removed; Library UI pins live exclusively in LibraryActivityStore (MAX_PINS = 8).
    Icon.Download(downloadState)
  },
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
  subtitleOverride: String? = null,
) =
  GridItem(
    title = {
      Text(
        text = playlist.playlist.name,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    subtitle = {
      val subtitle =
        subtitleOverride
          ?: if (autoPlaylist) {
            ""
          } else {
            val remoteCount = playlist.playlist.remoteSongCount
            if (playlist.songCount == 0 && remoteCount != null) {
              pluralStringResource(R.plurals.n_song, remoteCount, remoteCount)
            } else {
              pluralStringResource(R.plurals.n_song, playlist.songCount, playlist.songCount)
            }
          }
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.secondary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    },
    badges = badges,
    thumbnailContent = {
      val gridThumbSize = currentGridThumbnailHeight()
      PlaylistThumbnail(
        thumbnails = playlist.thumbnails,
        size = gridThumbSize,
        fillParent = true,
        placeHolder = {
          val brandContext = LocalContext.current
          val painter =
            when (playlist.playlist.name) {
              stringResource(R.string.liked) -> R.drawable.favorite_border
              stringResource(R.string.offline) -> R.drawable.offline
              stringResource(R.string.cached_playlist) -> R.drawable.cached
              stringResource(R.string.uploaded_playlist) -> R.drawable.backup
              else -> if (autoPlaylist) R.drawable.trending_up else echo.music.iad1tya.utils.IconUtils.getActiveLogoMarkRes(brandContext)
            }
          Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
              painter = painterResource(painter),
              contentDescription = null,
              tint = LocalContentColor.current.copy(alpha = 0.8f),
              modifier = Modifier.fillMaxSize(0.5f),
            )
          }
        },
        shape = RoundedCornerShape(ThumbnailCornerRadius),
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun MediaMetadataListItem(
  mediaMetadata: MediaMetadata,
  modifier: Modifier = Modifier,
  isSelected: Boolean = false,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  shape: Shape = RectangleShape,
  color: Color = Color.Transparent,
  verticalPadding: Dp = 2.dp,
  trailingContent: @Composable RowScope.() -> Unit = {},
) {
  ListItem(
    title = mediaMetadata.title,
    subtitle =
      if (mediaMetadata.suggestedBy != null) {
        buildAnnotatedString {
          append(mediaMetadata.artists.joinToString { it.name })
          append(" • ")
          append(makeTimeString(mediaMetadata.duration * 1000L))
          append(" • ")
          withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(mediaMetadata.suggestedBy) }
        }
      } else {
        AnnotatedString(
          joinByBullet(
            mediaMetadata.artists.joinToString { it.name },
            makeTimeString(mediaMetadata.duration * 1000L),
          ),
        )
      },
    badges = { if (mediaMetadata.explicit) Icon.Explicit() },
    thumbnailContent = {
      ItemThumbnail(
        thumbnailUrl = mediaMetadata.thumbnailUrl,
        albumIndex = null,
        isSelected = isSelected,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = Modifier.size(ListThumbnailSize),
      )
    },
    trailingContent = trailingContent,
    modifier = modifier,
    isActive = isActive,
    shape = shape,
    color = color,
    verticalPadding = verticalPadding,
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YouTubeListItem(
  item: YTItem,
  modifier: Modifier = Modifier,
  color: Color = Color.Transparent,
  albumIndex: Int? = null,
  isSelected: Boolean = false,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  isSwipeable: Boolean = true,
  trailingContent: @Composable RowScope.() -> Unit = {},
  badges: @Composable RowScope.() -> Unit = {
    val database = LocalDatabase.current
    val song by
      produceState<Song?>(initialValue = null, item.id) {
        if (item is SongItem) value = database.song(item.id).firstOrNull()
      }
    val album by
      produceState<Album?>(initialValue = null, item.id) {
        if (item is AlbumItem) value = database.album(item.id).firstOrNull()
      }

    if (
      (item is SongItem && song?.song?.liked == true) ||
        (item is AlbumItem && album?.album?.bookmarkedAt != null)
    ) {
      Icon.Favorite()
    }
    if (item.explicit) Icon.Explicit()

    if (item is SongItem) {
      val downloadUtil = LocalDownloadUtil.current
      val download by downloadUtil.getDownload(item.id).collectAsStateWithLifecycle(null)
      val pinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
      Icon.Download(
        state = download?.state,
        percentDownloaded = download?.percentDownloaded ?: -1f,
        isPinned = item.id in pinnedIds,
      )
    }
  },
  shape: Shape = RectangleShape,
  drawHighlight: Boolean = true,
  onArtistClick: ((echo.music.iad1tya.ui.screens.playlist.PlaylistArtistLink) -> Unit)? = null,
) {
  val swipeEnabled by rememberPreference(SwipeToSongKey, defaultValue = true)
  val episodeState = if (item is SongItem) rememberEpisodeState(item) else null

  val subtitle =
    when (item) {
      is SongItem ->
        if (item.isPodcastEpisode || episodeState != null) {
          CadenceSubtitleFormatter.format(episodeSubtitle(item, episodeState), rowTitle = item.title)
        } else {
          CadenceSubtitleFormatter.format(
            item.artists.joinToString(", ") { it.name },
            makeTimeString(item.duration?.times(1000L)),
            rowTitle = item.title,
            sanitizeCreatorAt = 0,
          )
        }
      is AlbumItem ->
        CadenceSubtitleFormatter.format(
          item.artists?.joinToString(", ") { it.name },
          item.year?.toString(),
          rowTitle = item.title,
          sanitizeCreatorAt = 0,
        )
      is ArtistItem -> null
      is PlaylistItem ->
        CadenceSubtitleFormatter.format(
          item.author?.name,
          item.songCountText,
          rowTitle = item.title,
          sanitizeCreatorAt = 0,
        )
    }
  val thumbnailContent: @Composable () -> Unit = {
    Box(Modifier.size(ListThumbnailSize).clip(RoundedCornerShape(ThumbnailCornerRadius))) {
      ItemThumbnail(
        thumbnailUrl = item.thumbnail,
        albumIndex = albumIndex,
        isSelected = isSelected,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = Modifier.size(ListThumbnailSize),
      )
      episodeState?.let { EpisodePlayedOverlay(it) }
    }
  }

  val content: @Composable () -> Unit = {
    if (episodeState != null) {
      // Started and played episodes get a progress bar under the subtitle.
      ListItem(
        title = item.title,
        subtitle = {
          badges()
          Column(Modifier.weight(1f)) {
            if (!subtitle.isNullOrEmpty()) {
              Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            EpisodeProgressBar(episodeState, Modifier.padding(top = 4.dp, end = 8.dp))
          }
        },
        thumbnailContent = thumbnailContent,
        trailingContent = trailingContent,
        modifier = modifier,
        isSelected = isSelected,
        isActive = isActive,
        shape = shape,
        color = color,
        drawHighlight = drawHighlight,
      )
    } else {
      // Keep compact YouTube song rows free of nested inline artist links so tapping anywhere plays the song.
      ListItem(
        title = item.title,
        subtitle = subtitle,
        badges = badges,
        thumbnailContent = thumbnailContent,
        trailingContent = trailingContent,
        modifier = modifier,
        isSelected = isSelected,
        isActive = isActive,
        shape = shape,
        color = color,
        drawHighlight = drawHighlight,
      )
    }
  }

  if (item is SongItem && isSwipeable && swipeEnabled) {
    SwipeToSongBox(
      mediaItem = item.copy(thumbnail = item.thumbnail.resize(544, 544)).toMediaItem(),
      modifier = Modifier.fillMaxWidth(),
    ) {
      content()
    }
  } else {
    content()
  }
}

@Composable
fun YouTubeGridItem(
  item: YTItem,
  modifier: Modifier = Modifier,
  coroutineScope: CoroutineScope? = null,
  badges: @Composable RowScope.() -> Unit = {
    val database = LocalDatabase.current
    val song by
      produceState<Song?>(initialValue = null, item.id) {
        if (item is SongItem) value = database.song(item.id).firstOrNull()
      }
    val album by
      produceState<Album?>(initialValue = null, item.id) {
        if (item is AlbumItem) value = database.album(item.id).firstOrNull()
      }

    if (
      item is SongItem && song?.song?.liked == true ||
        item is AlbumItem && album?.album?.bookmarkedAt != null
    ) {
      Icon.Favorite()
    }
    if (item.explicit) Icon.Explicit()

    if (item is SongItem) {
      val downloadUtil = LocalDownloadUtil.current
      val download by downloadUtil.getDownload(item.id).collectAsStateWithLifecycle(null)
      val pinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
      Icon.Download(
        state = download?.state,
        percentDownloaded = download?.percentDownloaded ?: -1f,
        isPinned = item.id in pinnedIds,
      )
    }
  },
  thumbnailRatio: Float = if (item is SongItem) 16f / 9 else 1f,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
) =
  GridItem(
    title = {
      Text(
        text = item.title,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = if (item is ArtistItem) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    subtitle = {
      val subtitle =
        when (item) {
          is SongItem ->
            joinByBullet(
              item.artists.joinToString { it.name },
              makeTimeString(item.duration?.times(1000L)),
            )
          is AlbumItem ->
            joinByBullet(item.artists?.joinToString { it.name }, item.year?.toString())
          is ArtistItem -> null
          is PlaylistItem -> joinByBullet(item.author?.name, item.songCountText)
        }
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.secondary,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    badges = badges,
    thumbnailContent = {
      val database = LocalDatabase.current
      val playerConnection = LocalPlayerConnection.current ?: return@GridItem
      val scope = rememberCoroutineScope()

      ItemThumbnail(
        thumbnailUrl = item.thumbnail,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        forceCrop = forceCrop,
      )

      if (item is SongItem && !isActive) {
        OverlayPlayButton(visible = true)
      }

      AlbumPlayButton(
        visible = item is AlbumItem && !isActive,
        onClick = {
          scope.launch(Dispatchers.IO) {
            var albumWithSongs = database.albumWithSongs(item.id).first()
            if (albumWithSongs?.songs.isNullOrEmpty()) {
              YouTube.album(item.id)
                .onSuccess { albumPage ->
                  database.transaction { insert(albumPage) }
                  albumWithSongs = database.albumWithSongs(item.id).first()
                }
                .onFailure { reportException(it) }
            }
            albumWithSongs?.let {
              withContext(Dispatchers.Main) { playerConnection.playQueue(LocalAlbumRadio(it)) }
            }
          }
        },
      )
    },
    thumbnailRatio = thumbnailRatio,
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun LocalSongsGrid(
  title: String,
  subtitle: String,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailUrl: String?,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
  modifier: Modifier = Modifier,
) =
  GridItem(
    title = title,
    subtitle = subtitle,
    badges = badges,
    thumbnailContent = {
      LocalThumbnail(
        thumbnailUrl = thumbnailUrl,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier,
        showCenterPlay = true,
        playButtonVisible = false,
        forceCrop = forceCrop,
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun LocalArtistsGrid(
  title: String,
  subtitle: String,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailUrl: String?,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
  modifier: Modifier = Modifier,
) =
  GridItem(
    title = title,
    subtitle = subtitle,
    badges = badges,
    thumbnailContent = {
      LocalThumbnail(
        thumbnailUrl = thumbnailUrl,
        isActive = false,
        isPlaying = false,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier,
        showCenterPlay = false,
        playButtonVisible = false,
        forceCrop = forceCrop,
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun LocalAlbumsGrid(
  title: String,
  subtitle: String,
  badges: @Composable RowScope.() -> Unit = {},
  thumbnailUrl: String?,
  isActive: Boolean = false,
  isPlaying: Boolean = false,
  fillMaxWidth: Boolean = false,
  forceCrop: Boolean = false,
  modifier: Modifier = Modifier,
) =
  GridItem(
    title = title,
    subtitle = subtitle,
    badges = badges,
    thumbnailContent = {
      LocalThumbnail(
        thumbnailUrl = thumbnailUrl,
        isActive = isActive,
        isPlaying = isPlaying,
        shape = RoundedCornerShape(ThumbnailCornerRadius),
        modifier = if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier,
        showCenterPlay = false,
        playButtonVisible = true,
        forceCrop = forceCrop,
      )
    },
    fillMaxWidth = fillMaxWidth,
    modifier = modifier,
  )

@Composable
fun ItemThumbnail(
  thumbnailUrl: String?,
  isActive: Boolean,
  isPlaying: Boolean,
  shape: Shape,
  modifier: Modifier = Modifier,
  albumIndex: Int? = null,
  isSelected: Boolean = false,
  thumbnailRatio: Float = 1f,
  forceCrop: Boolean = false,
) {
  val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.fillMaxSize().aspectRatio(thumbnailRatio).clip(shape),
  ) {
    if (albumIndex == null) {
      val itemContext = LocalContext.current
      val itemImageModel =
        remember(thumbnailUrl) {
          echo.music.iad1tya.utils.ArtworkCacheKey.request(
            context = itemContext,
            rawUrl = thumbnailUrl?.resize(544, 544),
            sizePx = 384,
            tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.CARD,
          )
        }
      AsyncImage(
        model = itemImageModel,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().clip(shape),
      )
    }

    if (albumIndex != null) {
      val isNothing = MaterialTheme.isNothingTheme
      AnimatedVisibility(
        visible = !isActive,
        enter = fadeIn() + expandIn(expandFrom = Alignment.Center),
        exit = shrinkOut(shrinkTowards = Alignment.Center) + fadeOut(),
      ) {
        Text(
          text = if (isNothing) albumIndex.toString().padStart(2, '0') else albumIndex.toString(),
          style =
            if (isNothing) NothingTextStyles.monoIndex else MaterialTheme.typography.labelLarge,
          color =
            if (isNothing) MaterialTheme.nothing.textSecondary
            else androidx.compose.material3.LocalContentColor.current,
        )
      }
    }

    if (isSelected) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.fillMaxSize().zIndex(1f).clip(shape).background(Color.Black.copy(alpha = 0.5f)),
      ) {
        Icon(
          painter = painterResource(R.drawable.done),
          contentDescription = null,
          tint = Color.White,
        )
      }
    }

    PlayingIndicatorBox(
      isActive = isActive,
      playWhenReady = isPlaying,
      color = if (albumIndex != null) MaterialTheme.colorScheme.onBackground else Color.White,
      modifier =
        Modifier.fillMaxSize()
          .background(
            color =
              if (albumIndex != null) Color.Transparent
              else Color.Black.copy(alpha = ActiveBoxAlpha),
            shape = shape,
          ),
    )
  }
}

@Composable
fun LocalThumbnail(
  thumbnailUrl: String?,
  isActive: Boolean,
  isPlaying: Boolean,
  shape: Shape,
  modifier: Modifier = Modifier,
  showCenterPlay: Boolean = false,
  playButtonVisible: Boolean = false,
  thumbnailRatio: Float = 1f,
  forceCrop: Boolean = false,
) {
  val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.aspectRatio(thumbnailRatio).clip(shape),
  ) {
    val localContext = LocalContext.current
    val localImageModel =
      remember(thumbnailUrl) {
        echo.music.iad1tya.utils.ArtworkCacheKey.request(
          context = localContext,
          rawUrl = thumbnailUrl,
          sizePx = 384,
          tier = echo.music.iad1tya.utils.ArtworkCacheKey.Tier.CARD,
        )
      }
    AsyncImage(
      model = localImageModel,
      contentDescription = null,
      contentScale = if (cropAlbumArt || forceCrop) ContentScale.Crop else ContentScale.Fit,
      modifier = Modifier.fillMaxSize(),
    )

    AnimatedVisibility(visible = isActive, enter = fadeIn(tween(500)), exit = fadeOut(tween(500))) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f), shape),
      ) {
        if (isPlaying) {
          PlayingIndicator(color = Color.White, modifier = Modifier.height(24.dp))
        } else {
          Icon(
            painter = painterResource(R.drawable.play),
            contentDescription = null,
            tint = Color.White,
          )
        }
      }
    }

    if (showCenterPlay) {
      AnimatedVisibility(
        visible = !(isActive && isPlaying),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.Center).padding(8.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f)),
        ) {
          Icon(
            painter = painterResource(R.drawable.play),
            contentDescription = null,
            tint = Color.White,
          )
        }
      }
    }

    if (playButtonVisible) {
      AnimatedVisibility(
        visible = true,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = ActiveBoxAlpha)),
        ) {
          Icon(
            painter = painterResource(R.drawable.play),
            contentDescription = null,
            tint = Color.White,
          )
        }
      }
    }
  }
}

@Composable
fun PlaylistThumbnail(
  thumbnails: List<String>,
  size: Dp,
  placeHolder: @Composable () -> Unit,
  shape: Shape,
  cacheKey: String? = null,
  fillParent: Boolean = false,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val cropAlbumArt by rememberPreference(CropAlbumArtKey, false)
  val borderModifier =
    if (isNothing) Modifier.border(1.dp, nothingTokens.border, shape) else Modifier
  val context = LocalContext.current
  val density = androidx.compose.ui.platform.LocalDensity.current
  val thumbPx = remember(size, density) { with(density) { size.roundToPx() }.coerceAtLeast(1) }
  val halfThumbPx = remember(thumbPx) { (thumbPx / 2).coerceAtLeast(1) }
  val containerModifier =
    (if (fillParent) Modifier.fillMaxSize() else Modifier.size(size))
      .clip(shape)
      .background(
        if (isNothing) nothingTokens.surface1
        else MaterialTheme.colorScheme.surfaceContainerHighest,
      )
      .then(borderModifier)

  val validThumbs = remember(thumbnails) { thumbnails.filter { it.isNotBlank() }.distinct() }
  val fallbackTile: @Composable () -> Unit = {
    Box(
      contentAlignment = Alignment.Center,
      modifier = containerModifier,
    ) {
      Icon(
        painter = painterResource(R.drawable.music_note),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
        modifier = if (fillParent) Modifier.fillMaxSize(0.42f) else Modifier.size(size * 0.42f),
      )
    }
  }

  when (validThumbs.size) {
    0 ->
      Box(
        contentAlignment = Alignment.Center,
        modifier = containerModifier,
      ) {
        placeHolder()
      }
    1 -> {
      val loadFailed = remember(validThumbs[0]) { androidx.compose.runtime.mutableStateOf(false) }
      if (loadFailed.value) {
        fallbackTile()
      } else {
        val singleReq =
          remember(validThumbs[0], thumbPx, context) {
            echo.music.iad1tya.utils.ArtworkCacheKey.request(
              context = context,
              rawUrl = validThumbs[0].resize(544, 544),
              sizePx = thumbPx,
            )
          }
        AsyncImage(
          model = singleReq,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          onError = { loadFailed.value = true },
          modifier = containerModifier,
        )
      }
    }
    2 ->
      Row(modifier = containerModifier) {
        validThumbs.take(2).fastForEachIndexed { _, url ->
          val req =
            remember(url, thumbPx, halfThumbPx, context) {
              echo.music.iad1tya.utils.ArtworkCacheKey.request(
                context = context,
                rawUrl = url.resize(544, 544),
                sizePx = thumbPx,
                widthPx = halfThumbPx,
                heightPx = thumbPx,
              )
            }
          AsyncImage(
            model = req,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.weight(1f).fillMaxSize(),
          )
        }
      }
    3 ->
      Row(modifier = containerModifier) {
        val leftReq =
          remember(validThumbs[0], thumbPx, halfThumbPx, context) {
            echo.music.iad1tya.utils.ArtworkCacheKey.request(
              context = context,
              rawUrl = validThumbs[0].resize(544, 544),
              sizePx = thumbPx,
              widthPx = halfThumbPx,
              heightPx = thumbPx,
            )
          }
        AsyncImage(
          model = leftReq,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.weight(1f).fillMaxSize(),
        )
        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
          validThumbs.drop(1).take(2).fastForEachIndexed { _, url ->
            val req =
              remember(url, halfThumbPx, context) {
                echo.music.iad1tya.utils.ArtworkCacheKey.request(
                  context = context,
                  rawUrl = url.resize(544, 544),
                  sizePx = halfThumbPx,
                )
              }
            AsyncImage(
              model = req,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.weight(1f).fillMaxWidth(),
            )
          }
        }
      }
    else ->
      Column(modifier = containerModifier) {
        for (row in 0..1) {
          Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            for (col in 0..1) {
              val url = validThumbs.getOrNull(row * 2 + col)
              if (url != null) {
                val req =
                  remember(url, halfThumbPx, context) {
                    echo.music.iad1tya.utils.ArtworkCacheKey.request(
                      context = context,
                      rawUrl = url.resize(544, 544),
                      sizePx = halfThumbPx,
                    )
                  }
                AsyncImage(
                  model = req,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.weight(1f).fillMaxSize(),
                )
              } else {
                Spacer(modifier = Modifier.weight(1f).fillMaxSize())
              }
            }
          }
        }
      }
  }
}

@Composable
fun BoxScope.OverlayPlayButton(visible: Boolean) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = Modifier.align(Alignment.Center),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = ActiveBoxAlpha)),
    ) {
      Icon(
        painter = painterResource(R.drawable.play),
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
fun BoxScope.OverlayEditButton(
  visible: Boolean,
  onClick: () -> Unit,
  alignment: Alignment = Alignment.Center,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier =
      Modifier.align(alignment)
        .then(if (alignment == Alignment.BottomEnd) Modifier.padding(8.dp) else Modifier),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(36.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = ActiveBoxAlpha))
          .padding(0.dp)
          .clickable(onClick = onClick),
    ) {
      Icon(
        painter = painterResource(R.drawable.edit),
        contentDescription = stringResource(R.string.edit),
        tint = Color.White,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
fun BoxScope.AlbumPlayButton(
  visible: Boolean,
  onClick: () -> Unit,
) {
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(36.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = ActiveBoxAlpha))
          .clickable(onClick = onClick),
    ) {
      Icon(
        painter = painterResource(R.drawable.play),
        contentDescription = stringResource(R.string.play),
        tint = Color.White,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
fun SwipeToSongBox(
  modifier: Modifier = Modifier,
  mediaItem: MediaItem,
  onSwipeRightOverride: (() -> Unit)? = null,
  onSwipeLeftOverride: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val swipePrefEnabled by rememberPreference(SwipeToSongKey, defaultValue = true)
  if (!swipePrefEnabled) {
    Box(modifier = modifier.fillMaxWidth(), content = content)
    return
  }

  val ctx = LocalContext.current
  val player = LocalPlayerConnection.current
  val snackbarHostState = LocalSnackbarHostState.current
  val openQueue = LocalOpenQueue.current
  val haptic = com.music.echo.utils.LocalHapticHelper.current
  val density = androidx.compose.ui.platform.LocalDensity.current
  val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
  val scope = rememberCoroutineScope()
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val database = LocalDatabase.current
  val spotifyGreen = echo.music.iad1tya.ui.theme.CadenceTokens.accent
  val queueBgBase = if (isNothing) nothingTokens.surface2 else spotifyGreen
  val saveBgBase = if (isNothing) nothingTokens.surface1 else spotifyGreen
  val queueTint = if (isNothing) NothingRed else Color.Black
  val saveTint = if (isNothing) nothingTokens.textPrimary else Color.Black
  val offsetAnim = remember { androidx.compose.animation.core.Animatable(0f) }
  val resetJobRef = remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
  val edgeExcludePx = with(density) { echo.music.iad1tya.ui.player.SwipeGesturePolicy.DOCK_EDGE_EXCLUSION_DP.dp.toPx() }
  val axisLockPx = with(density) { echo.music.iad1tya.ui.player.SwipeGesturePolicy.AXIS_LOCK_MIN_DP.dp.toPx() }
  val thresholdPx = with(density) { 64.dp.toPx() }
  val maxTravelPx = with(density) { 140.dp.toPx() }
  val armed = remember { mutableStateOf(false) }
  val showSavedInSheet = remember { mutableStateOf(false) }
  val currentOverrideRight = androidx.compose.runtime.rememberUpdatedState(onSwipeRightOverride)
  val currentOverrideLeft = androidx.compose.runtime.rememberUpdatedState(onSwipeLeftOverride)

  if (showSavedInSheet.value) {
    val itemMeta = mediaItem.metadata
    echo.music.iad1tya.ui.menu.SavedInCurrentMediaSheet(
      isVisible = true,
      mediaMetadata = itemMeta,
      durationMs = itemMeta?.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L,
      onDismiss = { showSavedInSheet.value = false },
    )
  }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .pointerInput(mediaItem.mediaId, player, layoutDirection) {
          val velocityTracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
          awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // Ignore Android left/right system Back gesture edge zones (24dp)
            if (down.position.x < edgeExcludePx || down.position.x > size.width - edgeExcludePx) {
              return@awaitEachGesture
            }
            resetJobRef.value?.cancel()
            velocityTracker.resetTracking()
            velocityTracker.addPosition(down.uptimeMillis, down.position)
            var totalLogicalDx = 0f
            var totalDy = 0f
            var lockedHorizontal = false
            var aborted = false
            var lastPhysicalOffset = offsetAnim.value
            val pointerId = down.id

            while (true) {
              val event = awaitPointerEvent()
              val change = event.changes.firstOrNull { it.id == pointerId } ?: break
              if (!change.pressed) {
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                break
              }
              val step = change.position - change.previousPosition
              val logicalStepX = echo.music.iad1tya.ui.player.SwipeGesturePolicy.applyRtl(step.x, layoutDirection)
              totalLogicalDx += logicalStepX
              totalDy += step.y
              velocityTracker.addPosition(change.uptimeMillis, change.position)

              if (!lockedHorizontal) {
                val absX = kotlin.math.abs(totalLogicalDx)
                val absY = kotlin.math.abs(totalDy)
                if (absY >= axisLockPx && absY >= absX) {
                  // Vertical scroll owns this gesture — never hinder scrolling!
                  aborted = true
                  break
                }
                if (absX >= axisLockPx && absX >= absY * echo.music.iad1tya.ui.player.SwipeGesturePolicy.AXIS_LOCK_RATIO) {
                  lockedHorizontal = true
                }
              }

              if (lockedHorizontal) {
                change.consume()
                val nextLogical = totalLogicalDx.coerceIn(-maxTravelPx, maxTravelPx)
                val nextPhysical = echo.music.iad1tya.ui.player.SwipeGesturePolicy.applyRtl(nextLogical, layoutDirection)
                lastPhysicalOffset = nextPhysical
                val nowArmed = kotlin.math.abs(nextLogical) >= thresholdPx
                if (nowArmed && !armed.value) {
                  haptic.performHaptic(com.music.echo.utils.HapticType.CLICK)
                }
                armed.value = nowArmed
                scope.launch { offsetAnim.snapTo(nextPhysical) }
              }
            }

            if (!aborted && lockedHorizontal) {
              val logicalOffset = echo.music.iad1tya.ui.player.SwipeGesturePolicy.applyRtl(lastPhysicalOffset, layoutDirection)
              val rawVxDp = with(density) { velocityTracker.calculateVelocity().x.toDp().value }
              val logicalVxDp = echo.music.iad1tya.ui.player.SwipeGesturePolicy.applyRtl(rawVxDp, layoutDirection)
              val reversingStartToEnd = logicalOffset > 0f && logicalVxDp <= -400f
              val reversingEndToStart = logicalOffset < 0f && logicalVxDp >= 400f
              when {
                !reversingStartToEnd && logicalOffset >= thresholdPx -> {
                  // Swipe Start->End (LTR Right) = Add to Queue
                  val override = currentOverrideRight.value
                  if (override != null) {
                    override()
                  } else {
                    val receipt = player?.addToQueueWithReceipt(listOf(mediaItem))
                    val hasUndo = receipt != null && receipt.uids.isNotEmpty()
                    showCadenceFeedback(
                      message = "Added to Queue",
                      snackbarHostState = snackbarHostState,
                      scope = scope,
                      context = ctx,
                      durationMs = 2000L,
                      actionLabel =
                        when {
                          openQueue != null -> "Open"
                          hasUndo -> ctx.getString(R.string.undo)
                          else -> null
                        },
                      priority = true,
                      onAction = {
                        when {
                          openQueue != null -> openQueue()
                          hasUndo && receipt != null -> player?.undoQueueInsert(receipt)
                        }
                      },
                    )
                  }
                }
                !reversingEndToStart && logicalOffset <= -thresholdPx -> {
                  // Swipe End->Start (LTR Left) = Save to... sheet + instant safe save (episode -> Your Episodes, song -> Liked Songs!)
                  val override = currentOverrideLeft.value
                  if (override != null) {
                    override()
                  } else {
                    showSavedInSheet.value = true
                    scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                      val meta = mediaItem.metadata
                      val isEp =
                        meta != null &&
                          echo.music.iad1tya.utils.PodcastProgress.isPodcastPlayback(
                            metadata = meta,
                            durationMs = (meta.duration.takeIf { it > 0 } ?: 0) * 1000L,
                          )
                      if (isEp && meta != null) {
                        echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
                          context = echo.music.iad1tya.utils.AppContextHolder.appContext,
                          database = database,
                          metadata = meta,
                          saved = true,
                          autoDownload = true,
                          syncWatchLater = true,
                        )
                      } else {
                        val existing = database.song(mediaItem.mediaId).firstOrNull()
                        if (existing == null && meta != null) {
                          database.query {
                            insert(meta) { song -> song.localToggleLike() }
                          }
                        } else if (existing != null && !existing.song.liked) {
                          database.query { update(existing.song.localToggleLike()) }
                        }
                        if (!com.music.innertube.YouTube.cookie.isNullOrBlank()) {
                          echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                            echo.music.iad1tya.utils.AppContextHolder.appContext,
                            echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
                            mediaItem.mediaId,
                            true,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
            armed.value = false
            resetJobRef.value?.cancel()
            resetJobRef.value =
              scope.launch {
                offsetAnim.animateTo(
                  targetValue = 0f,
                  animationSpec =
                    androidx.compose.animation.core.spring(
                      dampingRatio = 0.72f,
                      stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
                    ),
                )
              }
          }
        },
  ) {
    val curPhysicalOffset = offsetAnim.value
    if (curPhysicalOffset != 0f) {
      val logicalOffset = echo.music.iad1tya.ui.player.SwipeGesturePolicy.applyRtl(curPhysicalOffset, layoutDirection)
      val progress = (kotlin.math.abs(logicalOffset) / thresholdPx).coerceIn(0f, 1f)
      val isStartToEnd = logicalOffset > 0f
      val iconRes = if (isStartToEnd) R.drawable.queue_music else R.drawable.check
      val labelText = if (isStartToEnd) "Queue" else "Save"
      val bg =
        if (isStartToEnd) queueBgBase.copy(alpha = 0.42f + 0.58f * progress)
        else saveBgBase.copy(alpha = 0.42f + 0.58f * progress)
      val tint = if (isStartToEnd) queueTint else saveTint
      val align = if (isStartToEnd) Alignment.CenterStart else Alignment.CenterEnd

      Box(
        modifier = Modifier.matchParentSize().background(bg),
        contentAlignment = align,
      ) {
        Icon(
          painter = painterResource(id = iconRes),
          contentDescription = labelText,
          tint = tint,
          modifier =
            Modifier.padding(horizontal = 24.dp)
              .size(24.dp)
              .graphicsLayer {
                val s = (0.82f + 0.18f * progress) * (if (armed.value) 1.14f else 1f)
                scaleX = s
                scaleY = s
                alpha = (0.50f + 0.50f * progress)
              },
        )
      }
    }

    Box(
      modifier =
        Modifier.graphicsLayer { translationX = offsetAnim.value }
          .fillMaxWidth()
          .background(
            if (curPhysicalOffset != 0f) {
              if (isNothing) nothingTokens.canvas else MaterialTheme.colorScheme.surface
            } else {
              Color.Transparent
            },
          ),
      content = content,
    )
  }
}

data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

object Icon {
  @Composable
  fun Favorite() {
    val green = echo.music.iad1tya.ui.theme.CadenceTokens.positive
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(15.dp)
          .clip(CircleShape)
          .background(green),
    ) {
      Icon(
        painter = painterResource(R.drawable.check),
        contentDescription = "Saved",
        tint = Color.Black,
        modifier = Modifier.size(10.dp),
      )
    }
    Spacer(Modifier.width(5.dp))
  }

  @Composable
  fun Library() {
    val green = echo.music.iad1tya.ui.theme.CadenceTokens.positive
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(15.dp)
          .clip(CircleShape)
          .background(green),
    ) {
      Icon(
        painter = painterResource(R.drawable.check),
        contentDescription = "Saved in library",
        tint = Color.Black,
        modifier = Modifier.size(10.dp),
      )
    }
    Spacer(Modifier.width(5.dp))
  }

  @Composable
  fun Download(
    state: Int?,
    percentDownloaded: Float = -1f,
    isPinned: Boolean = false,
  ) {
    val green = echo.music.iad1tya.ui.theme.CadenceTokens.positive
    when {
      isPinned || state == STATE_COMPLETED -> {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(15.dp)
              .clip(CircleShape)
              .background(green),
        ) {
          Icon(
            painter = painterResource(R.drawable.download),
            contentDescription = "Downloaded",
            tint = Color.Black,
            modifier = Modifier.size(10.dp),
          )
        }
        Spacer(Modifier.width(5.dp))
      }
      state == STATE_DOWNLOADING -> {
        val target =
          if (percentDownloaded > 0f && !percentDownloaded.isNaN()) {
            (percentDownloaded / 100f).coerceIn(0.08f, 1f)
          } else {
            0.25f
          }
        val animatedProgress by
          androidx.compose.animation.core.animateFloatAsState(
            targetValue = target,
            animationSpec =
              androidx.compose.animation.core.tween(
                durationMillis = 220,
                easing = androidx.compose.animation.core.FastOutSlowInEasing,
              ),
            label = "row_download_arc",
          )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(15.dp)) {
          androidx.compose.foundation.Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 1.6.dp.toPx()
            drawArc(
              color = Color.White.copy(alpha = 0.22f),
              startAngle = 0f,
              sweepAngle = 360f,
              useCenter = false,
              style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
            )
            drawArc(
              color = green,
              startAngle = -90f,
              sweepAngle = (animatedProgress * 360f).coerceIn(22f, 360f),
              useCenter = false,
              style =
                androidx.compose.ui.graphics.drawscope.Stroke(
                  stroke,
                  cap = androidx.compose.ui.graphics.StrokeCap.Round,
                ),
            )
          }
          Icon(
            painter = painterResource(R.drawable.download),
            contentDescription = "Downloading",
            tint = green,
            modifier = Modifier.size(8.dp),
          )
        }
        Spacer(Modifier.width(5.dp))
      }
      state == STATE_QUEUED -> {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(15.dp)
              .clip(CircleShape)
              .background(Color.Transparent)
              .border(1.2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
        ) {
          Icon(
            painter = painterResource(R.drawable.download),
            contentDescription = "Queued for download",
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.size(9.dp),
          )
        }
        Spacer(Modifier.width(5.dp))
      }
      else -> {}
    }
  }

  @Composable
  fun Explicit(
    tint: androidx.compose.ui.graphics.Color = androidx.compose.material3.LocalContentColor.current,
    trailingSpacing: androidx.compose.ui.unit.Dp = 5.dp,
  ) {
    // Crisp, optically centered 14dp badge with zero font padding so "E" sits dead-center
    // against 12sp-14sp artist/subtitle text across Artist, Album, Playlist, Search, and Library.
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(14.dp)
          .clip(RoundedCornerShape(3.dp))
          .background(tint.copy(alpha = 0.78f)),
    ) {
      Text(
        text = "E",
        color = MaterialTheme.colorScheme.surface,
        style =
          androidx.compose.ui.text.TextStyle(
            fontSize = 9.sp,
            lineHeight = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            platformStyle =
              androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle =
              androidx.compose.ui.text.style.LineHeightStyle(
                alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
                trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
              ),
          ),
      )
    }
    if (trailingSpacing > 0.dp) {
      Spacer(Modifier.width(trailingSpacing))
    }
  }
}
