package echo.music.iad1tya.ui.menu

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.constants.ListThumbnailSize
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.db.entities.SpeedDialItem
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.YouTubeAlbumRadio
import echo.music.iad1tya.ui.component.ListDialog
import echo.music.iad1tya.ui.component.Material3MenuGroup
import echo.music.iad1tya.ui.component.Material3MenuItemData
import echo.music.iad1tya.ui.component.NewAction
import echo.music.iad1tya.ui.component.NewActionGrid
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.component.YouTubeListItem
import echo.music.iad1tya.utils.reportException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("MutableCollectionMutableState")
@Composable
fun YouTubeAlbumMenu(
  albumItem: AlbumItem,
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
  val album by database.albumWithSongs(albumItem.id).collectAsStateWithLifecycle(initialValue = null)
  val isPinned by database.speedDialDao.isPinned(albumItem.id).collectAsStateWithLifecycle(initialValue = false)
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    database.album(albumItem.id).collect { album ->
      if (album == null) {
        YouTube.album(albumItem.id)
          .onSuccess { albumPage -> database.transaction { insert(albumPage) } }
          .onFailure { reportException(it) }
      }
    }
  }

  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  LaunchedEffect(album) {
    val songs = album?.songs?.map { it.id } ?: return@LaunchedEffect
    downloadUtil.downloads.collect { downloads ->
      downloadState =
        if (songs.all { downloads[it]?.state == Download.STATE_COMPLETED }) {
          Download.STATE_COMPLETED
        } else if (
          songs.all {
            downloads[it]?.state == Download.STATE_QUEUED ||
              downloads[it]?.state == Download.STATE_DOWNLOADING ||
              downloads[it]?.state == Download.STATE_COMPLETED
          }
        ) {
          Download.STATE_DOWNLOADING
        } else {
          Download.STATE_STOPPED
        }
    }
  }

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }

  var showErrorPlaylistAddDialog by rememberSaveable { mutableStateOf(false) }

  var notAddedList by remember { mutableStateOf<List<Song>>(emptyList()) }

  AddToPlaylistDialog(
    isVisible = showChoosePlaylistDialog,
    targetSongIds = album?.songs?.map { it.id }?.takeIf { it.isNotEmpty() },
    onGetSong = { album?.songs?.map { it.id }.orEmpty() },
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
          headlineContent = { Text(text = stringResource(R.string.already_in_playlist)) },
          leadingContent = {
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

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }

  if (showSelectArtistDialog) {
    ListDialog(
      onDismiss = { showSelectArtistDialog = false },
    ) {
      items(
        items = album?.artists.orEmpty().distinctBy { it.id },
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
            contentAlignment = Alignment.CenterStart,
            modifier =
              Modifier.fillParentMaxWidth()
                .height(ListItemHeight)
                .clickable {
                  showSelectArtistDialog = false
                  onDismiss()
                  navController.navigate("artist/${artist.id}")
                }
                .padding(horizontal = 24.dp),
          ) {
            Text(
              text = artist.name,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }

  val artistSubtitle = remember(albumItem.artists) { albumItem.artists?.joinToString(" • ") { it.name }.orEmpty() }
  val isSavedInLibrary = album?.album?.bookmarkedAt != null

  SpotifyTwoStageSheet(
    artworkUrl = albumItem.thumbnail,
    title = albumItem.title,
    subtitle = artistSubtitle,
    headerTrailing = {
      echo.music.iad1tya.ui.component.SaveToggleButton(
        saved = isSavedInLibrary,
        iconSize = 24.dp,
        touchSize = 40.dp,
        unsavedTint = LocalContentColor.current,
        onClick = {
          val ent = album?.album ?: return@SaveToggleButton
          val willSave = ent.bookmarkedAt == null
          database.query { update(ent.localToggleLike()) }
          ent.playlistId?.takeIf { it.isNotBlank() }?.let { plId ->
            echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
              context = context,
              kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST,
              targetId = plId,
              desiredSaved = willSave,
            )
          }
          if (willSave) {
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
              context = context,
              key = "album:${ent.id}",
            )
          } else {
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
              context = context,
              key = "album:${ent.id}",
            )
          }
          echo.music.iad1tya.ui.component.showLibraryFeedback(
            message = if (willSave) "Added to Your Library" else "Removed from Your Library",
            snackbarHostState = null,
            scope = coroutineScope,
            context = context,
          )
        },
      )
    },
  ) {
    // 1. Share
    item(key = "ytam_share") {
      val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
      SpotifySheetRow(
        iconRes = R.drawable.share,
        label = stringResource(R.string.share),
        onClick = {
          onDismiss()
          if (openShare != null) {
            openShare(
              echo.music.iad1tya.ui.component.CadenceShareTarget.Album(
                id = albumItem.browseId,
                title = albumItem.title,
                subtitle = artistSubtitle,
                thumbnailUrl = albumItem.thumbnail,
                fallbackUrl = albumItem.shareLink,
              ),
            )
          } else {
            val intent =
              Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, albumItem.shareLink)
              }
            context.startActivity(Intent.createChooser(intent, null))
          }
        },
      )
    }

    // 2. Add to Your Library
    item(key = "ytam_library") {
      SpotifySheetRow(
        iconRes = if (isSavedInLibrary) R.drawable.library_add_check else R.drawable.library_add,
        label =
          if (isSavedInLibrary) stringResource(R.string.remove_from_library)
          else "Add to Your Library",
        iconTint = if (isSavedInLibrary) SpotifyGreenAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = {
          album?.album?.let { ent ->
            val willSave = ent.bookmarkedAt == null
            database.query { update(ent.localToggleLike()) }
            ent.playlistId?.takeIf { it.isNotBlank() }?.let { plId ->
              echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                context = context,
                kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST,
                targetId = plId,
                desiredSaved = willSave,
              )
            }
            if (willSave) {
              echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                context = context,
                key = "album:${ent.id}",
              )
            } else {
              echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
                context = context,
                key = "album:${ent.id}",
              )
            }
            echo.music.iad1tya.ui.component.showLibraryFeedback(
              message = if (willSave) "Added to Your Library" else "Removed from Your Library",
              snackbarHostState = null,
              scope = coroutineScope,
              context = context,
            )
          }
          onDismiss()
        },
      )
    }

    // 3. Download
    item(key = "ytam_download") {
      when (downloadState) {
        Download.STATE_COMPLETED -> {
          SpotifySheetRow(
            iconRes = R.drawable.offline,
            label = stringResource(R.string.remove_download),
            iconTint = SpotifyGreenAccent,
            onClick = {
              val albumSongs = album?.songs.orEmpty()
              val colId = album?.album?.id ?: albumItem.id
              downloadCoordinator.removeCollectionDownloads(colId, albumSongs.map { it.id })
            },
          )
        }
        Download.STATE_QUEUED,
        Download.STATE_DOWNLOADING -> {
          SpotifySheetRowCustomIcon(
            label = stringResource(R.string.downloading),
            leading = {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            },
            onClick = {
              val albumSongs = album?.songs.orEmpty()
              val colId = album?.album?.id ?: albumItem.id
              downloadCoordinator.removeCollectionDownloads(colId, albumSongs.map { it.id })
            },
          )
        }
        else -> {
          SpotifySheetRow(
            iconRes = R.drawable.download,
            label = stringResource(R.string.action_download),
            onClick = {
              val albumSongs = album?.songs.orEmpty()
              if (albumSongs.isNotEmpty()) {
                downloadCoordinator.enqueueSongs(
                  collectionId = album?.album?.id ?: albumItem.id,
                  title = album?.album?.title ?: albumItem.title,
                  songs = albumSongs,
                  artworkUrl = album?.album?.thumbnailUrl ?: albumItem.thumbnail,
                )
              }
            },
          )
        }
      }
    }

    // 4. Go to artist
    albumItem.artists?.takeIf { it.isNotEmpty() }?.let { artists ->
      item(key = "ytam_artist") {
        SpotifySheetRow(
          iconRes = R.drawable.artist,
          label = "Go to artist",
          onClick = {
            if (artists.size == 1) {
              navController.navigate("artist/${artists[0].id}")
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
      item(key = "ytam_add_queue") {
        SpotifySheetRow(
          iconRes = R.drawable.queue_music,
          label = "Add to Queue",
          onClick = {
            album?.songs?.map { it.toMediaItem() }?.let(playerConnection::addToQueue)
            onDismiss()
          },
        )
      }
    }

    // 6. Start a Jam
    item(key = "ytam_jam") {
      SpotifySheetRow(
        iconRes = R.drawable.group,
        label = "Start a Jam",
        onClick = {
          onDismiss()
          navController.navigate("listen_together")
        },
      )
    }

    // 7. Go to album radio
    if (!isGuest) {
      item(key = "ytam_radio") {
        SpotifySheetRow(
          iconRes = R.drawable.radio,
          label = "Go to album radio",
          onClick = {
            onDismiss()
            playerConnection.playQueue(YouTubeAlbumRadio(albumItem.playlistId))
          },
        )
      }
    }

    // 8. Add to playlist
    item(key = "ytam_add_playlist") {
      SpotifySheetRow(
        iconRes = R.drawable.playlist_add,
        label = stringResource(R.string.add_to_playlist),
        onClick = { showChoosePlaylistDialog = true },
      )
    }

    // ── Cadence Extras ──
    item(key = "ytam_divider") { SpotifySheetDivider() }

    if (!isGuest) {
      item(key = "ytam_play_next") {
        SpotifySheetRow(
          iconRes = R.drawable.playlist_play,
          label = stringResource(R.string.play_next),
          onClick = {
            album?.songs?.map { it.toMediaItem() }?.let(playerConnection::playNext)
            onDismiss()
          },
        )
      }
    }

    item(key = "ytam_pin") {
      SpotifySheetRow(
        iconRes = if (isPinned) R.drawable.remove else R.drawable.add,
        label = if (isPinned) "Unpin from Home" else "Pin to Home",
        onClick = {
          coroutineScope.launch(Dispatchers.IO) {
            if (isPinned) {
              database.speedDialDao.delete(albumItem.id)
            } else {
              database.speedDialDao.insert(SpeedDialItem.fromYTItem(albumItem))
            }
          }
          onDismiss()
        },
      )
    }
  }
}
