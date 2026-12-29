package echo.music.iad1tya.ui.menu

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.Download.STATE_COMPLETED
import androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING
import androidx.media3.exoplayer.offline.Download.STATE_QUEUED
import androidx.media3.exoplayer.offline.Download.STATE_STOPPED
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.constants.ListThumbnailSize
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.RecommendationExclusionEntity
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.db.entities.SpeedDialItem
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.generate.trackKeyOf
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.AlbumListItem
import echo.music.iad1tya.ui.component.ListDialog
import echo.music.iad1tya.ui.component.ListItem
import echo.music.iad1tya.ui.component.Material3MenuGroup
import echo.music.iad1tya.ui.component.Material3MenuItemData
import echo.music.iad1tya.ui.component.NewAction
import echo.music.iad1tya.ui.component.NewActionGrid
import echo.music.iad1tya.ui.component.SongListItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@SuppressLint("MutableCollectionMutableState")
@Composable
fun AlbumMenu(
  originalAlbum: Album,
  navController: NavController,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val listenTogetherManager = LocalListenTogetherManager.current
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val scope = rememberCoroutineScope()
  val libraryAlbum by database.album(originalAlbum.id).collectAsStateWithLifecycle(initialValue = originalAlbum)
  val album = libraryAlbum ?: originalAlbum
  var songs by remember { mutableStateOf(emptyList<Song>()) }

  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(Unit) { database.albumSongs(album.id).collect { songs = it } }

  val exclusions by
    database.recommendationExclusionDao.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
  val albumTrackKeys =
    remember(songs) {
      songs.map { song -> trackKeyOf(song.song.title, song.artists.joinToString(", ") { it.name }) }
    }
  val isAlbumExcluded =
    remember(albumTrackKeys, exclusions) {
      albumTrackKeys.isNotEmpty() &&
        exclusions.map { it.trackKey }.toSet().containsAll(albumTrackKeys)
    }

  var downloadState by remember { mutableIntStateOf(STATE_STOPPED) }

  LaunchedEffect(songs) {
    if (songs.isEmpty()) return@LaunchedEffect
    downloadUtil.downloads.collect { downloads ->
      downloadState =
        if (songs.all { downloads[it.id]?.state == STATE_COMPLETED }) {
          STATE_COMPLETED
        } else if (
          songs.all {
            downloads[it.id]?.state == STATE_QUEUED ||
              downloads[it.id]?.state == STATE_DOWNLOADING ||
              downloads[it.id]?.state == STATE_COMPLETED
          }
        ) {
          STATE_DOWNLOADING
        } else {
          STATE_STOPPED
        }
    }
  }

  var refetchIconDegree by remember { mutableFloatStateOf(0f) }

  val rotationAnimation by
    animateFloatAsState(
      targetValue = refetchIconDegree,
      animationSpec = tween(durationMillis = 800),
      label = "",
    )

  val isPinned by database.speedDialDao.isPinned(album.id).collectAsStateWithLifecycle(initialValue = false)

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }

  var showErrorPlaylistAddDialog by rememberSaveable { mutableStateOf(false) }

  var notAddedList by remember { mutableStateOf<List<Song>>(emptyList()) }

  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    targetSongIds = songs.map { it.id }.takeIf { it.isNotEmpty() },
    onGetSong = { songs.map { it.id } },
    onDismiss = { showChoosePlaylistDialog = false },
  )

  if (showErrorPlaylistAddDialog) {
    ListDialog(
      onDismiss = {
        showErrorPlaylistAddDialog = false
        onDismiss()
      },
    ) {
      item {
        ListItem(
          title = stringResource(R.string.already_in_playlist),
          thumbnailContent = {
            Image(
              painter = painterResource(R.drawable.close),
              contentDescription = null,
              colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground),
              modifier = Modifier.size(ListThumbnailSize),
            )
          },
          modifier = Modifier.clickable { showErrorPlaylistAddDialog = false },
        )
      }

      items(notAddedList) { song -> SongListItem(song = song) }
    }
  }

  if (showSelectArtistDialog) {
    ListDialog(
      onDismiss = { showSelectArtistDialog = false },
    ) {
      items(
        items = album.artists.distinctBy { it.id },
        key = { it.id },
      ) { artist ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.height(ListItemHeight)
              .clickable {
                navController.navigate("artist/${artist.id}")
                showSelectArtistDialog = false
                onDismiss()
              }
              .padding(horizontal = 12.dp),
        ) {
          Box(
            modifier = Modifier.padding(8.dp),
            contentAlignment = Alignment.Center,
          ) {
            AsyncImage(
              model = artist.thumbnailUrl,
              contentDescription = null,
              modifier = Modifier.size(ListThumbnailSize).clip(CircleShape),
            )
          }
          Text(
            text = artist.name,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
          )
        }
      }
    }
  }

  val artistSubtitle = remember(album.artists) { album.artists.joinToString(" • ") { it.name } }
  val isSavedInLibrary = album.album.bookmarkedAt != null

  val openQueue = echo.music.iad1tya.ui.component.LocalOpenQueue.current
  val snackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current

  SpotifyTwoStageSheet(
    artworkUrl = album.album.thumbnailUrl,
    title = album.album.title,
    subtitle = artistSubtitle,
    headerTrailing = {
      echo.music.iad1tya.ui.component.SaveToggleButton(
        saved = isSavedInLibrary,
        iconSize = 24.dp,
        touchSize = 40.dp,
        unsavedTint = LocalContentColor.current,
        onClick = {
          val willSave = !isSavedInLibrary
          database.query { update(album.album.localToggleLike()) }
          val isSpAlbum = echo.music.iad1tya.ui.screens.library.LibraryClassifier.isSpotifyAlbum(album.id)
          if (isSpAlbum) {
            val spId = album.id.removePrefix(echo.music.iad1tya.ui.screens.library.LibraryClassifier.SPOTIFY_ALBUM_PREFIX)
            echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
              com.music.echo.spotify.SpotifyTwoWaySyncManager.setAlbumSaved(context, spId, willSave)
            }
          } else {
            album.album.playlistId?.takeIf { it.isNotBlank() }?.let { plId ->
              echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                context = context,
                kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST,
                targetId = plId,
                desiredSaved = willSave,
              )
            }
          }
          if (willSave) {
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
              context = context,
              key = "album:${album.id}",
            )
          } else {
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
              context = context,
              key = "album:${album.id}",
            )
          }
          echo.music.iad1tya.ui.component.showLibraryFeedback(
            message = if (willSave) "Added to Your Library" else "Removed from Your Library",
            snackbarHostState = snackbarHostState,
            scope = coroutineScope,
            context = context,
          )
        },
      )
    },
  ) {
    // 1. Share
    item(key = "am_share") {
      val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
      SpotifySheetRow(
        iconRes = R.drawable.share,
        label = stringResource(R.string.share),
        onClick = {
          onDismiss()
          if (openShare != null) {
            openShare(
              echo.music.iad1tya.ui.component.CadenceShareTarget.Album(
                id = album.album.id,
                title = album.album.title,
                subtitle = artistSubtitle,
                thumbnailUrl = album.album.thumbnailUrl,
                spotifyId = album.album.id.takeIf { it.startsWith("SP_ALB_") }?.removePrefix("SP_ALB_"),
              ),
            )
          } else {
            val intent =
              Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(
                  Intent.EXTRA_TEXT,
                  "https://cadenceplay.vercel.app/playlist?list=${album.album.playlistId}",
                )
              }
            context.startActivity(Intent.createChooser(intent, null))
          }
        },
      )
    }

    // 2. Add to Your Library / Remove from Library
    item(key = "am_library") {
      SpotifySheetRow(
        iconRes = if (isSavedInLibrary) R.drawable.library_add_check else R.drawable.library_add,
        label =
          if (isSavedInLibrary) stringResource(R.string.remove_from_library)
          else "Add to Your Library",
        iconTint = if (isSavedInLibrary) SpotifyGreenAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = {
          val willSave = !isSavedInLibrary
          database.query { update(album.album.localToggleLike()) }
          val isSpAlbum = echo.music.iad1tya.ui.screens.library.LibraryClassifier.isSpotifyAlbum(album.id)
          if (isSpAlbum) {
            val spId = album.id.removePrefix(echo.music.iad1tya.ui.screens.library.LibraryClassifier.SPOTIFY_ALBUM_PREFIX)
            echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
              com.music.echo.spotify.SpotifyTwoWaySyncManager.setAlbumSaved(context, spId, willSave)
            }
          } else {
            album.album.playlistId?.takeIf { it.isNotBlank() }?.let { plId ->
              echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                context = context,
                kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST,
                targetId = plId,
                desiredSaved = willSave,
              )
            }
          }
          if (willSave) {
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
              context = context,
              key = "album:${album.id}",
            )
          } else {
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
              context = context,
              key = "album:${album.id}",
            )
          }
          echo.music.iad1tya.ui.component.showLibraryFeedback(
            message = if (willSave) "Added to Your Library" else "Removed from Your Library",
            snackbarHostState = snackbarHostState,
            scope = coroutineScope,
            context = context,
          )
          onDismiss()
        },
      )
    }

    // 3. Download
    item(key = "am_download") {
      when (downloadState) {
        STATE_COMPLETED -> {
          SpotifySheetRow(
            iconRes = R.drawable.offline,
            label = stringResource(R.string.remove_download),
            iconTint = SpotifyGreenAccent,
            onClick = {
              downloadCoordinator.removeCollectionDownloads(album.id, songs.map { it.id })
            },
          )
        }
        STATE_QUEUED,
        STATE_DOWNLOADING -> {
          SpotifySheetRowCustomIcon(
            label = stringResource(R.string.downloading),
            leading = {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            },
            onClick = {
              downloadCoordinator.removeCollectionDownloads(album.id, songs.map { it.id })
            },
          )
        }
        else -> {
          SpotifySheetRow(
            iconRes = R.drawable.download,
            label = stringResource(R.string.action_download),
            onClick = {
              downloadCoordinator.enqueueSongs(
                collectionId = album.id,
                title = album.album.title,
                songs = songs,
                artworkUrl = album.album.thumbnailUrl,
              )
            },
          )
        }
      }
    }

    // 4. Go to artist
    if (album.artists.isNotEmpty()) {
      item(key = "am_artist") {
        SpotifySheetRow(
          iconRes = R.drawable.artist,
          label = "Go to artist",
          onClick = {
            if (album.artists.size == 1) {
              navController.navigate("artist/${album.artists[0].id}")
              onDismiss()
            } else {
              showSelectArtistDialog = true
            }
          },
        )
      }
    }

    // 5. Add to Queue
    if (!isGuest) {
      item(key = "am_add_queue") {
        SpotifySheetRow(
          iconRes = R.drawable.queue_music,
          label = "Add to Queue",
          onClick = {
            val receipt = playerConnection.addToQueueWithReceipt(songs.map { it.toMediaItem() })
            val hasUndo = receipt != null && receipt.uids.isNotEmpty()
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Added \"${album.album.title}\" to queue",
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
              isLong = true,
              actionLabel =
                when {
                  openQueue != null -> "Open"
                  hasUndo -> context.getString(R.string.undo)
                  else -> null
                },
              priority = true,
              onAction = {
                when {
                  openQueue != null -> openQueue()
                  hasUndo && receipt != null -> playerConnection.undoQueueInsert(receipt)
                }
              },
            )
            onDismiss()
          },
        )
      }
    }

    // 7. Go to album radio
    if (!isGuest) {
      item(key = "am_radio") {
        SpotifySheetRow(
          iconRes = R.drawable.radio,
          label = "Go to album radio",
          onClick = {
            onDismiss()
            album.album.playlistId?.let { playerConnection.service.getAutomix(it) }
            if (songs.isNotEmpty()) {
              playerConnection.playQueue(
                ListQueue(
                  title = album.album.title,
                  items = songs.map(Song::toMediaItem),
                  sourceKey = "album:${album.album.id}",
                ),
              )
            }
          },
        )
      }
    }

    // 8. Add to playlist
    item(key = "am_add_playlist") {
      SpotifySheetRow(
        iconRes = R.drawable.playlist_add,
        label = stringResource(R.string.add_to_playlist),
        onClick = { showChoosePlaylistDialog = true },
      )
    }

    // ── Cadence Extras ──
    item(key = "am_divider") { SpotifySheetDivider() }

    if (!isGuest) {
      item(key = "am_play_next") {
        SpotifySheetRow(
          iconRes = R.drawable.playlist_play,
          label = stringResource(R.string.play_next),
          onClick = {
            onDismiss()
            playerConnection.playNext(songs.map { it.toMediaItem() })
          },
        )
      }
      item(key = "am_shuffle") {
        SpotifySheetRow(
          iconRes = R.drawable.shuffle,
          label = stringResource(R.string.shuffle),
          onClick = {
            onDismiss()
            if (songs.isNotEmpty()) {
              album.album.playlistId?.let { playerConnection.service.getAutomix(it) }
              playerConnection.playQueue(
                ListQueue(
                  title = album.album.title,
                  items = songs.shuffled().map(Song::toMediaItem),
                  sourceKey = "album:${album.album.id}",
                ),
              )
            }
          },
        )
      }
    }

    item(key = "am_pin") {
      SpotifySheetRow(
        iconRes = if (isPinned) R.drawable.remove else R.drawable.add,
        label = if (isPinned) "Unpin from Home" else "Pin to Home",
        onClick = {
          coroutineScope.launch(Dispatchers.IO) {
            if (isPinned) {
              database.speedDialDao.delete(album.id)
            } else {
              database.speedDialDao.insert(
                SpeedDialItem(
                  id = album.id,
                  secondaryId = album.album.playlistId,
                  title = album.album.title,
                  subtitle = album.artists.joinToString(", ") { it.name },
                  thumbnailUrl = album.album.thumbnailUrl,
                  type = "ALBUM",
                  explicit = album.album.explicit,
                ),
              )
            }
          }
          onDismiss()
        },
      )
    }

    item(key = "am_refetch") {
      SpotifySheetRow(
        iconRes = R.drawable.sync,
        label = stringResource(R.string.refetch),
        onClick = {
          refetchIconDegree -= 360
          scope.launch(Dispatchers.IO) {
            YouTube.album(album.id).onSuccess {
              database.transaction { update(album.album, it, album.artists) }
            }
          }
          onDismiss()
        },
      )
    }

    item(key = "am_exclude") {
      SpotifySheetRow(
        iconRes = if (isAlbumExcluded) R.drawable.remove else R.drawable.close,
        label = if (isAlbumExcluded) "Allow in recommendations" else "Exclude from taste profile",
        onClick = {
          val wasExcluded = isAlbumExcluded
          val albumSongs = songs
          scope.launch(Dispatchers.IO) {
            if (wasExcluded) {
              albumSongs.forEach { song ->
                database.recommendationExclusionDao.delete(
                  trackKeyOf(song.song.title, song.artists.joinToString(", ") { it.name }),
                )
              }
            } else {
              val now = System.currentTimeMillis()
              database.recommendationExclusionDao.upsertAll(
                albumSongs.map { song ->
                  val artistName = song.artists.joinToString(", ") { it.name }
                  RecommendationExclusionEntity(
                    trackKey = trackKeyOf(song.song.title, artistName),
                    excludedAtMillis = now,
                    trackName = song.song.title,
                    artistName = artistName,
                  )
                },
              )
            }
          }
          Toast.makeText(
              context,
              if (wasExcluded) "Album re-allowed in recommendations"
              else "Album excluded from recommendations",
              Toast.LENGTH_SHORT,
            )
            .show()
          onDismiss()
        },
      )
    }
  }
}
