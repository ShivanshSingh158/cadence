package echo.music.iad1tya.ui.menu

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.LocalSyncUtils
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.EnableExportAsMp3Key
import echo.music.iad1tya.constants.ExportDirectoryUriKey
import echo.music.iad1tya.constants.ExportedSongIdsKey
import echo.music.iad1tya.constants.ExportingSongIdsKey
import echo.music.iad1tya.constants.ListItemHeight
import echo.music.iad1tya.constants.ListThumbnailSize
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.db.entities.SongEntity
import echo.music.iad1tya.db.entities.SpeedDialItem
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.models.toSongEntity
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.ListDialog
import echo.music.iad1tya.ui.component.LocalBottomSheetPageState
import echo.music.iad1tya.ui.component.Material3MenuGroup
import echo.music.iad1tya.ui.component.Material3MenuItemData
import echo.music.iad1tya.ui.component.NewAction
import echo.music.iad1tya.ui.component.NewActionGrid
import echo.music.iad1tya.ui.utils.ShowMediaInfo
import echo.music.iad1tya.ui.utils.resize
import echo.music.iad1tya.utils.joinByBullet
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberPreference
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("MutableCollectionMutableState")
@Composable
fun YouTubeSongMenu(
  song: SongItem,
  navController: NavController,
  onDismiss: () -> Unit,
  onHistoryRemoved: () -> Unit = {},
  showSongHeader: Boolean = true,
) {
  val context = LocalContext.current
  val snackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val openQueue = echo.music.iad1tya.ui.component.LocalOpenQueue.current
  val database = LocalDatabase.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val librarySong by database.song(song.id).collectAsStateWithLifecycle(initialValue = null)
  val download by LocalDownloadUtil.current.getDownload(song.id).collectAsStateWithLifecycle(initialValue = null)
  val coroutineScope = rememberCoroutineScope()
  val syncUtils = LocalSyncUtils.current
  val listenTogetherManager = LocalListenTogetherManager.current
  val ringtoneViewModel = echo.music.iad1tya.LocalRingtoneViewModel.current
  val isPinned by database.speedDialDao.isPinned(song.id).collectAsStateWithLifecycle(initialValue = false)
  val artists = remember {
    song.artists.mapNotNull {
      it.id?.let { artistId -> MediaMetadata.Artist(id = artistId, name = it.name) }
    }
  }

  val (enableExportAsMp3) = rememberPreference(key = EnableExportAsMp3Key, defaultValue = false)
  val (exportDirectoryUri) = rememberPreference(key = ExportDirectoryUriKey, defaultValue = "")
  val (exportingSongIds) = rememberPreference(key = ExportingSongIdsKey, defaultValue = "")
  val (exportedSongIds) = rememberPreference(key = ExportedSongIdsKey, defaultValue = "")

  val isExporting =
    remember(exportingSongIds, song.id) { exportingSongIds.split(",").contains(song.id) }
  val isExported =
    remember(exportedSongIds, song.id) { exportedSongIds.split(",").contains(song.id) }

  var showReExportDialog by
    androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
  if (showReExportDialog) {
    echo.music.iad1tya.ui.component.DefaultDialog(
      onDismiss = { showReExportDialog = false },
      title = { androidx.compose.material3.Text("Re-export") },
      buttons = {
        androidx.compose.material3.TextButton(onClick = { showReExportDialog = false }) {
          androidx.compose.material3.Text("No")
        }
        androidx.compose.material3.Button(
          onClick = {
            showReExportDialog = false
            if (exportDirectoryUri.isBlank()) {
              android.widget.Toast.makeText(
                  context,
                  context.getString(R.string.export_directory_not_set),
                  android.widget.Toast.LENGTH_SHORT,
                )
                .show()
              onDismiss()
            } else {
              onDismiss()
              echo.music.iad1tya.playback.AudioExportService.start(
                context = context,
                songId = song.id,
                songTitle = song.title,
                songArtist = artists.joinToString(", ") { it.name },
                songAlbum = song.album?.name ?: "",
                artworkUrl = song.thumbnail,
                targetDirectoryUri = exportDirectoryUri,
              )
            }
          },
        ) {
          androidx.compose.material3.Text("Yes")
        }
      },
    ) {
      androidx.compose.material3.Text("Wanna re-export it again?")
    }
  }

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }

  val songMetadata = remember(song.id) { song.toMediaMetadata() }
  SavedInCurrentMediaSheet(
    isVisible = showChoosePlaylistDialog,
    mediaMetadata = songMetadata,
    durationMs = songMetadata.duration.takeIf { it > 0 }?.times(1000L) ?: 0L,
    onDismiss = { showChoosePlaylistDialog = false },
  )

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }

  if (showSelectArtistDialog) {
    ListDialog(
      onDismiss = { showSelectArtistDialog = false },
    ) {
      items(artists) { artist ->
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
                  navController.navigate("artist/${artist.id}")
                  showSelectArtistDialog = false
                  onDismiss()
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

  val bottomSheetPageState = LocalBottomSheetPageState.current
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val isLiked = librarySong?.song?.liked == true
  val isInLibrary = librarySong?.song?.inLibrary != null
  val artistAlbumSubtitle =
    remember(song.artists, song.album) {
      buildList {
        val artistNames = song.artists.joinToString(", ") { it.name }
        if (artistNames.isNotBlank()) add(artistNames)
        song.album?.name?.takeIf { it.isNotBlank() }?.let { add(it) }
      }.joinToString(" · ")
    }
  var showSongDnaSheet by rememberSaveable { mutableStateOf(false) }
  if (showSongDnaSheet) {
    com.music.echo.ui.component.SongDnaBottomSheet(
      mediaMetadata = song.toMediaMetadata(),
      navController = navController,
      onDismiss = { showSongDnaSheet = false },
    )
  }

  SpotifyTwoStageSheet(
    artworkUrl = song.thumbnail,
    title = song.title,
    subtitle = artistAlbumSubtitle,
  ) {
    // 1. Share
    item(key = "ytsm_share") {
      val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
      SpotifySheetRow(
        iconRes = R.drawable.share,
        label = stringResource(R.string.share),
        onClick = {
          onDismiss()
          if (openShare != null) {
            openShare(
              echo.music.iad1tya.ui.component.CadenceShareTarget.Song(
                id = song.id,
                title = song.title,
                subtitle = song.artists.joinToString { it.name },
                thumbnailUrl = song.thumbnail,
                durationMs = (song.duration ?: 0) * 1000L,
              ),
            )
          } else {
            val intent =
              Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, song.shareLink)
              }
            context.startActivity(Intent.createChooser(intent, null))
          }
        },
      )
    }

    // 2. Add to Liked Songs
    item(key = "ytsm_liked") {
      SpotifySheetRowCustomIcon(
        label = if (isLiked) "Remove from Liked Songs" else "Add to Liked Songs",
        leading = { SpotifyLikedSongsTile(isLiked = isLiked) },
        onClick = {
          val existing = librarySong
          val targetEntity: SongEntity =
            if (existing == null) {
              song.toMediaMetadata().toSongEntity().let(SongEntity::toggleLike)
            } else {
              existing.song.toggleLike()
            }
          database.transaction {
            if (existing == null) {
              insert(song.toMediaMetadata(), SongEntity::toggleLike)
            } else {
              update(targetEntity)
            }
          }
          syncUtils.likeSong(targetEntity)
        },
      )
    }

    // 3. Add to playlist
    item(key = "ytsm_add_playlist") {
      SpotifySheetRow(
        iconRes = R.drawable.playlist_add,
        label = stringResource(R.string.add_to_playlist),
        onClick = { showChoosePlaylistDialog = true },
      )
    }

    // 4. Add to Queue
    if (!isGuest) {
      item(key = "ytsm_add_queue") {
        SpotifySheetRow(
          iconRes = R.drawable.queue_music,
          label = "Add to Queue",
          onClick = {
            val receipt = playerConnection.addToQueueWithReceipt(listOf(song.toMediaItem()))
            val hasUndo = receipt != null && receipt.uids.isNotEmpty()
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Added \"${song.title}\" to queue",
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
              isLong = true,
              actionLabel = if (openQueue != null) "Open" else if (hasUndo) context.getString(R.string.undo) else null,
              priority = true,
              onAction = {
                if (openQueue != null) openQueue()
                else if (hasUndo && receipt != null) playerConnection.undoQueueInsert(receipt)
              },
            )
            onDismiss()
          },
        )
      }
    }

    // 5. Go to artists
    if (artists.isNotEmpty()) {
      item(key = "ytsm_artist") {
        SpotifySheetRow(
          iconRes = R.drawable.artist,
          label = if (artists.size > 1) "Go to artists" else "Go to artist",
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

    // 6. Go to song radio
    if (!isGuest) {
      item(key = "ytsm_radio") {
        SpotifySheetRow(
          iconRes = R.drawable.radio,
          label = "Go to song radio",
          onClick = {
            playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
            onDismiss()
          },
        )
      }
    }

    // 7. Explore SongDNA (Beta)
    item(key = "ytsm_song_dna") {
      SpotifySheetRow(
        iconRes = R.drawable.music_note,
        label = "Explore SongDNA",
        badge = "Beta",
        onClick = { showSongDnaSheet = true },
      )
    }

    // ── Cadence Extras ──
    item(key = "ytsm_divider") { SpotifySheetDivider() }

    if (listenTogetherManager != null && listenTogetherManager.isGuestPlaybackRestricted) {
      item(key = "ytsm_suggest_host") {
        SpotifySheetRow(
          iconRes = R.drawable.queue_music,
          label = stringResource(R.string.suggest_to_host),
          onClick = {
            val durationMs =
              if (song.duration != null && song.duration!! > 0) song.duration!! * 1000L else 180000L
            listenTogetherManager.suggestTrack(
              echo.music.iad1tya.listentogether.TrackInfo(
                id = song.id,
                title = song.title,
                artist = artists.joinToString(", ") { it.name },
                album = song.album?.name,
                duration = durationMs,
                thumbnail = song.thumbnail,
              ),
            )
            onDismiss()
          },
        )
      }
    }

    if (!isGuest) {
      item(key = "ytsm_play_next") {
        SpotifySheetRow(
          iconRes = R.drawable.playlist_play,
          label = stringResource(R.string.play_next),
          onClick = {
            playerConnection.playNext(
              song.copy(thumbnail = song.thumbnail.resize(1200, 1200)).toMediaItem(),
            )
            onDismiss()
          },
        )
      }
    }

    song.album?.let { album ->
      item(key = "ytsm_album") {
        SpotifySheetRow(
          iconRes = R.drawable.album,
          label = stringResource(R.string.view_album),
          onClick = {
            navController.navigate("album/${album.id}")
            onDismiss()
          },
        )
      }
    }

    item(key = "ytsm_library") {
      SpotifySheetRow(
        iconRes = if (isInLibrary) R.drawable.library_add_check else R.drawable.library_add,
        label =
          if (isInLibrary) stringResource(R.string.remove_from_library)
          else stringResource(R.string.add_to_library),
        iconTint = if (isInLibrary) SpotifyGreenAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = {
          coroutineScope.launch { YouTube.toggleSongLibrary(song.id, !isInLibrary) }
          if (isInLibrary) {
            database.query { inLibrary(song.id, null) }
          } else {
            database.transaction {
              insert(song.toMediaMetadata())
              inLibrary(song.id, LocalDateTime.now())
              addLibraryTokens(song.id, song.libraryAddToken, song.libraryRemoveToken)
            }
          }
        },
      )
    }

    item(key = "ytsm_download") {
      when (download?.state) {
        Download.STATE_COMPLETED -> {
          SpotifySheetRow(
            iconRes = R.drawable.offline,
            label = stringResource(R.string.remove_download),
            iconTint = SpotifyGreenAccent,
            onClick = {
              downloadCoordinator.removeTrackDownloads(listOf(song.id))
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
              downloadCoordinator.removeTrackDownloads(listOf(song.id))
            },
          )
        }
        else -> {
          SpotifySheetRow(
            iconRes = R.drawable.download,
            label = stringResource(R.string.action_download),
            onClick = {
              downloadCoordinator.enqueueTrackItems(listOf(song))
            },
          )
        }
      }
    }

    if (song.historyRemoveToken != null) {
      item(key = "ytsm_remove_history") {
        SpotifySheetRow(
          iconRes = R.drawable.delete,
          label = stringResource(R.string.remove_from_history),
          onClick = {
            coroutineScope.launch {
              YouTube.feedback(listOf(song.historyRemoveToken!!))
              delay(500)
              onHistoryRemoved()
              onDismiss()
            }
          },
        )
      }
    }
  }
}
