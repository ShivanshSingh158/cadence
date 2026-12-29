package echo.music.iad1tya.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ListThumbnailSize
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.models.SpotifyAlbum
import echo.music.iad1tya.spotify.models.SpotifyTrack
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.ListItem
import echo.music.iad1tya.ui.component.PlayingIndicator
import echo.music.iad1tya.ui.component.SwipeToSongBox
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.screens.playlist.PlaylistHeroHeader
import echo.music.iad1tya.ui.screens.playlist.playlistTopBarIconPill
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.joinByBullet
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Native Spotify Album screen powered by `Spotify.album(albumId)` using the unified
 * [PlaylistHeroHeader] layout and Spotify-style [SwipeToSongBox] gestures.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyAlbumScreen(
  navController: NavController,
  albumId: String,
  initialTitle: String = "Album",
  initialCover: String = "",
) {
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current
  val database = LocalDatabase.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val rootSnackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val lazyListState = rememberLazyListState()
  val dbAlbumId = remember(albumId) { "SP_ALB_$albumId" }
  val dbAlbumEntity by database.album(dbAlbumId).collectAsStateWithLifecycle(initialValue = null)
  val isSavedAlbum = dbAlbumEntity?.album?.bookmarkedAt != null

  var album by remember(albumId) { mutableStateOf<SpotifyAlbum?>(null) }
  var isLoading by remember(albumId) { mutableStateOf(true) }
  var errorText by remember(albumId) { mutableStateOf<String?>(null) }
  var resolvingTrackId by remember { mutableStateOf<String?>(null) }
  var reloadKey by remember(albumId) { androidx.compose.runtime.mutableIntStateOf(0) }
  var playJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

  val isPlaying = playerConnection?.isEffectivelyPlaying?.collectAsStateWithLifecycle()?.value ?: false
  val mediaMetadata = playerConnection?.mediaMetadata?.collectAsStateWithLifecycle()?.value

  LaunchedEffect(albumId, reloadKey) {
    isLoading = true
    errorText = null
    val result = withContext(Dispatchers.IO) { Spotify.album(albumId) }
    result
      .onSuccess { fetched ->
        album = fetched
        isLoading = false
      }
      .onFailure { err ->
        if (err is kotlinx.coroutines.CancellationException) throw err
        errorText = echo.music.iad1tya.utils.AppError.from(err).userMessage
        isLoading = false
      }
  }

  val tracks = remember(album) { album?.tracks?.items.orEmpty() }
  val effectiveTitle = album?.name?.takeIf { it.isNotBlank() } ?: initialTitle
  val effectiveCover = album?.images?.firstOrNull()?.url ?: initialCover.takeIf { it.isNotBlank() }
  val artistsLabel = remember(album) { album?.artists?.joinToString(", ") { it.name }.orEmpty() }
  val totalDurationMs = remember(tracks) { tracks.sumOf { it.durationMs.toLong() } }
  val metaLine =
    remember(artistsLabel, tracks.size, totalDurationMs, album?.releaseDate) {
      buildString {
        if (artistsLabel.isNotBlank()) {
          append(artistsLabel)
          append(" • ")
        }
        val year = album?.releaseDate?.take(4)?.takeIf { it.length == 4 }
        if (year != null) {
          append(year)
          append(" • ")
        }
        append(
          echo.music.iad1tya.ui.screens.playlist.formatPlaylistMeta(
            songCount = tracks.size,
            totalDurationMs = totalDurationMs,
          ),
        )
      }
    }

  suspend fun resolveSpotifyTrack(track: SpotifyTrack): SongItem? =
    withContext(Dispatchers.IO) {
      val artistStr = track.artists.joinToString(" ") { it.name }
      val query = "${track.name} $artistStr".trim()
      runCatching {
        YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
          .getOrNull()
          ?.items
          ?.filterIsInstance<SongItem>()
          ?.firstOrNull()
      }.getOrNull()
    }

  fun playFrom(list: List<SpotifyTrack>, index: Int, shuffled: Boolean = false) {
    val target = list.getOrNull(index) ?: return
    playJob?.cancel()
    playJob =
      scope.launch {
        resolvingTrackId = target.id
        val resolved =
          try {
            resolveSpotifyTrack(target)
          } finally {
            if (resolvingTrackId == target.id) {
              resolvingTrackId = null
            }
          }
        if (resolved != null) {
          val queue =
            echo.music.iad1tya.playback.queues.YouTubeQueue(
              com.music.innertube.models.WatchEndpoint(videoId = resolved.id),
              resolved.toMediaMetadata(),
              playbackContext =
                echo.music.iad1tya.playback.queues.PlaybackContext(
                  type =
                    if (tracks.size in 1..3)
                      echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_SPOTIFY_SINGLE
                    else
                      echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_SPOTIFY_ALBUM,
                  id = albumId,
                  title = effectiveTitle,
                  subtitle =
                    listOfNotNull(
                      if (tracks.size in 1..3) "Single" else "Album",
                      artistsLabel.takeIf { it.isNotBlank() },
                    ).joinToString(" • "),
                  thumbnailUrl = effectiveCover,
                ),
            )
          if (shuffled) {
            playerConnection?.playShuffledQueue(queue)
          } else {
            playerConnection?.playQueue(queue)
          }
        } else {
          showCadenceFeedback(
            message = if (echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) "You're offline. Reconnect or download to play." else "Couldn't find a playable stream right now. Tap to retry.",
            snackbarHostState = snackbarHostState,
            scope = scope,
            context = context,
          )
        }
      }
  }

  val transparentAppBar by remember {
    derivedStateOf {
      lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 150
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    if (isLoading && tracks.isEmpty()) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        CircularProgressIndicator()
      }
    } else if (errorText != null && tracks.isEmpty()) {
      androidx.compose.foundation.layout.Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        modifier = Modifier.fillMaxSize().padding(32.dp),
      ) {
        EmptyPlaceholder(
          icon = R.drawable.album,
          text = errorText.orEmpty(),
        )
        androidx.compose.material3.Button(
          onClick = { reloadKey++ },
          shape = androidx.compose.foundation.shape.CircleShape,
        ) {
          Text(text = "Retry", fontWeight = FontWeight.SemiBold)
        }
      }
    } else {
      LazyColumn(
        state = lazyListState,
        contentPadding =
          LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
        modifier = Modifier.fillMaxSize(),
      ) {
        item(key = "album_header") {
          val artistNav =
            echo.music.iad1tya.ui.screens.playlist.rememberArtistNavigator(
              navController = navController,
              snackbarHostState = snackbarHostState,
            )
          val albumArtistLinks =
            remember(album?.artists) {
              album?.artists.orEmpty().map {
                echo.music.iad1tya.ui.screens.playlist.PlaylistArtistLink(name = it.name.trim())
              }
            }
          val albumCountAndYear =
            remember(tracks.size, totalDurationMs, album?.releaseDate) {
              val year = album?.releaseDate?.take(4)?.takeIf { it.length == 4 }
              val meta =
                echo.music.iad1tya.ui.screens.playlist.formatPlaylistMeta(
                  songCount = tracks.size,
                  totalDurationMs = totalDurationMs,
                )
              if (year != null) "Album • $year • $meta" else "Album • $meta"
            }
          PlaylistHeroHeader(
            title = effectiveTitle,
            metaText = metaLine,
            coverUrl = effectiveCover,
            playEnabled = tracks.isNotEmpty(),
            isPlaying =
              isPlaying &&
                tracks.any { it.name.equals(mediaMetadata?.title, ignoreCase = true) },
            onPlayClick = { playFrom(tracks, 0) },
            onShuffleClick = { playFrom(tracks.shuffled(), 0, shuffled = true) },
            metaContent = {
              if (albumArtistLinks.isNotEmpty()) {
                echo.music.iad1tya.ui.screens.playlist.ClickablePlaylistArtistsText(
                  artists = albumArtistLinks,
                  onArtistClick = artistNav,
                  color = CadenceTokens.textPrimary,
                  underline = true,
                  naturalList = true,
                  style = MaterialTheme.typography.bodyMedium,
                  maxLines = 2,
                )
              }
              Text(
                text = albumCountAndYear,
                style = MaterialTheme.typography.bodyMedium,
                color = CadenceTokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            leftActions = {
              echo.music.iad1tya.ui.component.SaveToggleButton(
                saved = isSavedAlbum,
                iconSize = 24.dp,
                touchSize = 40.dp,
                unsavedTint = CadenceTokens.textSecondary,
                onClick = {
                  val willSave = !isSavedAlbum
                  val activityKey = "album:$dbAlbumId"
                  if (willSave) {
                    echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(context, activityKey)
                  } else {
                    echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(context, activityKey)
                  }
                  val now = java.time.LocalDateTime.now()
                  val year = album?.releaseDate?.take(4)?.toIntOrNull()
                  val existing = dbAlbumEntity?.album
                  scope.launch(Dispatchers.IO) {
                    database.query {
                      if (willSave) {
                        if (existing != null) {
                          update(existing.copy(bookmarkedAt = now, lastUpdateTime = now))
                        } else {
                          insert(
                            echo.music.iad1tya.db.entities.AlbumEntity(
                              id = dbAlbumId,
                              title = effectiveTitle,
                              year = year,
                              thumbnailUrl = effectiveCover,
                              songCount = tracks.size,
                              duration = (totalDurationMs / 1000L).toInt(),
                              bookmarkedAt = now,
                              lastUpdateTime = now,
                            ),
                          )
                        }
                      } else if (existing != null) {
                        update(existing.copy(bookmarkedAt = null, lastUpdateTime = now))
                      }
                    }
                  }
                  echo.music.iad1tya.ui.component.showLibraryFeedback(
                    message = if (willSave) "Saved on this device" else "Removed from this device",
                    snackbarHostState = rootSnackbarHostState ?: snackbarHostState,
                    scope = scope,
                    context = context,
                  )
                },
              )
              IconButton(
                onClick = {
                  showCadenceFeedback(
                    message = "Open album songs to download",
                    snackbarHostState = snackbarHostState,
                    scope = scope,
                    context = context,
                  )
                },
              ) {
                Icon(
                  painter = painterResource(R.drawable.download),
                  contentDescription = stringResource(R.string.action_download),
                  tint = CadenceTokens.textSecondary,
                  modifier = Modifier.size(22.dp),
                )
              }
              val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
              IconButton(
                onClick = {
                  if (openShare != null) {
                    openShare(
                      echo.music.iad1tya.ui.component.CadenceShareTarget.Album(
                        id = albumId,
                        title = effectiveTitle,
                        subtitle = artistsLabel.ifBlank { "Album" },
                        thumbnailUrl = effectiveCover,
                        spotifyId = albumId,
                        previewTracks =
                          tracks.take(4).map { tr ->
                            echo.music.iad1tya.ui.component.SharePreviewTrack(
                              title = tr.name,
                              artist = tr.artists.joinToString { it.name },
                              thumbnailUrl = tr.album?.images?.firstOrNull()?.url ?: effectiveCover,
                            )
                          },
                      ),
                    )
                  } else {
                    val shareUrl = "https://cadenceplay.vercel.app/album/$albumId"
                    val intent =
                      Intent().apply {
                        action = Intent.ACTION_SEND
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "$effectiveTitle: $shareUrl")
                      }
                    context.startActivity(Intent.createChooser(intent, null))
                  }
                },
              ) {
                Icon(
                  painter = painterResource(R.drawable.share),
                  contentDescription = stringResource(R.string.share),
                  tint = CadenceTokens.textSecondary,
                  modifier = Modifier.size(21.dp),
                )
              }
            },
          )
        }

        val seenAlbumTrackIds = mutableMapOf<String, Int>()
        val albumTrackKeys =
          tracks.map { t ->
            val occ = seenAlbumTrackIds.getOrDefault(t.id, 0)
            seenAlbumTrackIds[t.id] = occ + 1
            if (occ == 0) t.id else "${t.id}#$occ"
          }
        itemsIndexed(
          items = tracks,
          key = { idx, _ -> albumTrackKeys[idx] },
        ) { index, track ->
          val artistText = track.artists.joinToString(", ") { it.name }
          val durationText =
            if (track.durationMs > 0) makeTimeString(track.durationMs.toLong()) else ""
          val isCurrent = track.name.equals(mediaMetadata?.title, ignoreCase = true)
          val isResolving = resolvingTrackId == track.id
          val dummyMedia =
            androidx.media3.common.MediaItem.Builder().setMediaId(track.id).build()

          SwipeToSongBox(
            mediaItem = dummyMedia,
            onSwipeRightOverride = {
              scope.launch {
                val resolved = resolveSpotifyTrack(track)
                if (resolved != null) {
                  val receipt =
                    playerConnection?.addToQueueWithReceipt(listOf(resolved.toMediaItem()))
                  showCadenceFeedback(
                    message = context.getString(R.string.add_to_queue),
                    snackbarHostState = snackbarHostState,
                    scope = scope,
                    context = context,
                    isLong = receipt != null && receipt.uids.isNotEmpty(),
                    actionLabel =
                      if (receipt != null && receipt.uids.isNotEmpty())
                        context.getString(R.string.undo)
                      else null,
                    priority = receipt != null && receipt.uids.isNotEmpty(),
                    onAction =
                      receipt?.takeIf { it.uids.isNotEmpty() }?.let { r ->
                        { playerConnection?.undoQueueInsert(r) }
                      },
                  )
                } else {
                  showCadenceFeedback(
                    message = if (echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) "You're offline. Reconnect or download to play." else "Couldn't find a playable stream right now. Tap to retry.",
                    snackbarHostState = snackbarHostState,
                    scope = scope,
                    context = context,
                  )
                }
              }
            },
            onSwipeLeftOverride = {
              scope.launch {
                val resolved = resolveSpotifyTrack(track)
                if (resolved != null) {
                  val nowLiked =
                    withContext(Dispatchers.IO) {
                      val meta = resolved.toMediaMetadata()
                      val existing = database.song(resolved.id).firstOrNull()
                      if (existing != null) {
                        database.query { update(existing.song.toggleLike()) }
                        !existing.song.liked
                      } else {
                        database.query { insert(meta) { s -> s.toggleLike() } }
                        true
                      }
                    }
                  showCadenceFeedback(
                    message =
                      if (nowLiked) "Saved to Liked Songs" else "Removed from Liked Songs",
                    snackbarHostState = snackbarHostState,
                    scope = scope,
                    context = context,
                  )
                }
              }
            },
          ) {
            ListItem(
              title = track.name,
              subtitle = {
                val sub = joinByBullet(artistText, durationText)
                if (sub.isNotBlank()) {
                  Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              },
              thumbnailContent = {
                Box(
                  modifier = Modifier.size(ListThumbnailSize),
                  contentAlignment = Alignment.Center,
                ) {
                  AsyncImage(
                    model = effectiveCover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier =
                      Modifier.fillMaxSize()
                        .clip(RoundedCornerShape(ThumbnailCornerRadius))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                  )
                  if (isResolving) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.fillMaxSize()
                          .clip(RoundedCornerShape(ThumbnailCornerRadius))
                          .background(Color.Black.copy(alpha = 0.5f)),
                    ) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                      )
                    }
                  } else if (isCurrent) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.fillMaxSize()
                          .clip(RoundedCornerShape(ThumbnailCornerRadius))
                          .background(Color.Black.copy(alpha = 0.5f)),
                    ) {
                      if (isPlaying) {
                        PlayingIndicator(
                          color = Color.White,
                          isPlaying = true,
                          modifier = Modifier.height(20.dp),
                        )
                      } else {
                        Icon(
                          painter = painterResource(R.drawable.play),
                          contentDescription = null,
                          tint = Color.White,
                          modifier = Modifier.size(20.dp),
                        )
                      }
                    }
                  }
                }
              },
              shape = listItemShape(index, tracks.size),
              isActive = isCurrent,
              modifier = Modifier.fillMaxWidth().clickable { playFrom(tracks, index) },
            )
          }
        }
      }
    }

    TopAppBar(
      title = {
        if (!transparentAppBar) {
          Text(text = effectiveTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      },
      navigationIcon = {
        IconButton(
          onClick = { navController.navigateUp() },
          modifier = Modifier.playlistTopBarIconPill(if (transparentAppBar) 0f else 1f),
        ) {
          Icon(painter = painterResource(R.drawable.arrow_back), contentDescription = "Back")
        }
      },
      actions = {
        val isThisAlbumPlaying =
          isPlaying &&
            mediaMetadata?.let { meta ->
              val albumTitle = album?.name
              (!albumTitle.isNullOrBlank() && meta.album?.title.equals(albumTitle, ignoreCase = true)) ||
                tracks.any { it.name.equals(meta.title, ignoreCase = true) }
            } == true
        val showStickyPlay = lazyListState.firstVisibleItemIndex > 0 && tracks.isNotEmpty()
        echo.music.iad1tya.ui.screens.playlist.StickyPlaylistPlayButton(
          visible = showStickyPlay,
          isPlaying = isThisAlbumPlaying,
          onClick = {
            if (isThisAlbumPlaying) playerConnection?.togglePlayPause()
            else {
              val first = tracks.firstOrNull() ?: return@StickyPlaylistPlayButton
              scope.launch {
                val resolved =
                  withContext(Dispatchers.IO) {
                    runCatching {
                      YouTube.search(
                          "${first.name} ${first.artists.joinToString(" ") { it.name }}".trim(),
                          YouTube.SearchFilter.FILTER_SONG,
                        )
                        .getOrNull()
                        ?.items
                        ?.filterIsInstance<com.music.innertube.models.SongItem>()
                        ?.firstOrNull()
                    }.getOrNull()
                  }
                if (resolved != null) {
                  playerConnection?.playQueue(
                    echo.music.iad1tya.playback.queues.ListQueue(
                      title = effectiveTitle,
                      items = listOf(resolved.toMediaMetadata().toMediaItem()),
                      sourceKey = "spotify-album:$albumId",
                      playbackContext =
                        echo.music.iad1tya.playback.queues.PlaybackContext(
                          type =
                            if (tracks.size in 1..3)
                              echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_SPOTIFY_SINGLE
                            else
                              echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_SPOTIFY_ALBUM,
                          id = albumId,
                          title = effectiveTitle,
                          subtitle =
                            listOfNotNull(
                              if (tracks.size in 1..3) "Single" else "Album",
                              artistsLabel.takeIf { it.isNotBlank() },
                            ).joinToString(" • "),
                          thumbnailUrl = effectiveCover,
                        ),
                    ),
                  )
                }
              }
            }
          },
        )
      },
      colors =
        TopAppBarDefaults.topAppBarColors(
          containerColor =
            if (transparentAppBar) Color.Transparent
            else {
              val tint =
                echo.music.iad1tya.ui.screens.playlist.rememberPlaylistTopBarTint(effectiveCover)
              tint?.copy(alpha = 0.90f) ?: MaterialTheme.colorScheme.surface
            },
        ),
    )

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier.align(Alignment.BottomCenter),
    )
  }
}
