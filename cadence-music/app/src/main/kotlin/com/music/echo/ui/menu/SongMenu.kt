package echo.music.iad1tya.ui.menu

import android.content.Intent
import android.content.res.Configuration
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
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
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.db.entities.Event
import echo.music.iad1tya.db.entities.PlaylistSong
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.db.entities.SpeedDialItem
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.generate.trackKeyOf
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.HeartBurstIcon
import echo.music.iad1tya.ui.component.ListDialog
import echo.music.iad1tya.ui.component.LocalBottomSheetPageState
import echo.music.iad1tya.ui.component.Material3MenuGroup
import echo.music.iad1tya.ui.component.Material3MenuItemData
import echo.music.iad1tya.ui.component.NewAction
import echo.music.iad1tya.ui.component.NewActionGrid
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.component.TextFieldDialog
import echo.music.iad1tya.ui.utils.ShowMediaInfo
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.utils.shareLocalAudio
import echo.music.iad1tya.viewmodels.CachePlaylistViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SongMenu(
  originalSong: Song,
  event: Event? = null,
  navController: NavController,
  playlistSong: PlaylistSong? = null,
  playlistBrowseId: String? = null,
  onDismiss: () -> Unit,
  isFromCache: Boolean = false,
) {
  val context = LocalContext.current
  val snackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val openQueue = echo.music.iad1tya.ui.component.LocalOpenQueue.current
  val database = LocalDatabase.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val songState = database.song(originalSong.id).collectAsStateWithLifecycle(initialValue = originalSong)
  val song = songState.value ?: originalSong
  val download by
    LocalDownloadUtil.current.getDownload(originalSong.id).collectAsStateWithLifecycle(initialValue = null)
  val coroutineScope = rememberCoroutineScope()
  val syncUtils = LocalSyncUtils.current
  val listenTogetherManager = LocalListenTogetherManager.current
  val scope = rememberCoroutineScope()

  val (enableExportAsMp3) = rememberPreference(key = EnableExportAsMp3Key, defaultValue = false)
  val (exportDirectoryUri) = rememberPreference(key = ExportDirectoryUriKey, defaultValue = "")
  val (exportingSongIds) = rememberPreference(key = ExportingSongIdsKey, defaultValue = "")
  val (exportedSongIds) = rememberPreference(key = ExportedSongIdsKey, defaultValue = "")
  val (exportProgressRaw) =
    rememberPreference(key = echo.music.iad1tya.constants.ExportProgressKey, defaultValue = "")

  val isExporting =
    remember(exportingSongIds, song.id) { exportingSongIds.split(",").contains(song.id) }
  val isExported =
    remember(exportedSongIds, song.id) { exportedSongIds.split(",").contains(song.id) }

  val isExcludedFromRecommendations by
    produceState(initialValue = false, song.id) {
      val trackKey = trackKeyOf(song.song.title, song.artists.joinToString(", ") { it.name })
      value =
        withContext(Dispatchers.IO) {
          database.recommendationExclusionDao.isExcluded(trackKey)
        }
    }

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
                songTitle = song.song.title,
                songArtist = song.artists.joinToString(", ") { it.name },
                songAlbum = song.song.albumName ?: "",
                artworkUrl = song.thumbnailUrl ?: "",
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
  val exportProgress =
    remember(exportProgressRaw, song.id) {
      exportProgressRaw
        .split(",")
        .find { it.startsWith("${song.id}:") }
        ?.substringAfter(":")
        ?.toIntOrNull()
    }

  var refetchIconDegree by remember { mutableFloatStateOf(0f) }

  val cacheViewModel = hiltViewModel<CachePlaylistViewModel>()

  val rotationAnimation by
    animateFloatAsState(
      targetValue = refetchIconDegree,
      animationSpec = tween(durationMillis = 800),
      label = "",
    )

  val isPinned by database.speedDialDao.isPinned(song.id).collectAsStateWithLifecycle(initialValue = false)

  val orderedArtists by
    produceState(initialValue = emptyList<ArtistEntity>(), song) {
      withContext(Dispatchers.IO) {
        val artistMaps = database.songArtistMap(song.id).sortedBy { it.position }
        val sorted = artistMaps.mapNotNull { map ->
          song.artists.firstOrNull { it.id == map.artistId }
        }
        value = sorted
      }
    }

  var showEditDialog by rememberSaveable { mutableStateOf(false) }

  val TextFieldValueSaver: Saver<TextFieldValue, *> =
    Saver(save = { it.text }, restore = { text -> TextFieldValue(text, TextRange(text.length)) })

  var titleField by
    rememberSaveable(stateSaver = TextFieldValueSaver) {
      mutableStateOf(TextFieldValue(song.song.title))
    }

  var artistField by
    rememberSaveable(stateSaver = TextFieldValueSaver) {
      mutableStateOf(TextFieldValue(song.artists.firstOrNull()?.name.orEmpty()))
    }

  if (showEditDialog) {
    com.music.echo.songedit.SongEditorDialog(
      song = song,
      database = database,
      onDismiss = { showEditDialog = false },
      onSaved = {
        showEditDialog = false
        onDismiss()
      },
    )
  }

  var showChoosePlaylistDialog by rememberSaveable { mutableStateOf(false) }

  var showErrorPlaylistAddDialog by rememberSaveable { mutableStateOf(false) }

  val songMetadata = remember(song.id) { song.toMediaMetadata() }
  SavedInCurrentMediaSheet(
    isVisible = showChoosePlaylistDialog,
    mediaMetadata = songMetadata,
    durationMs = songMetadata.duration.takeIf { it > 0 }?.times(1000L) ?: 0L,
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

      items(listOf(song)) { song -> SongListItem(song = song) }
    }
  }

  var showSelectArtistDialog by rememberSaveable { mutableStateOf(false) }

  val ringtoneViewModel = echo.music.iad1tya.LocalRingtoneViewModel.current

  if (showSelectArtistDialog) {
    ListDialog(
      onDismiss = { showSelectArtistDialog = false },
    ) {
      items(
        items = song.artists.distinctBy { it.id },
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

  val bottomSheetPageState = LocalBottomSheetPageState.current
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val artistAlbumSubtitle =
    remember(song.artists, song.song.albumName) {
      buildList {
        val artistNames = song.artists.joinToString(", ") { it.name }
        if (artistNames.isNotBlank()) add(artistNames)
        song.song.albumName?.takeIf { it.isNotBlank() }?.let { add(it) }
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
    artworkUrl = song.song.thumbnailUrl,
    title = song.song.title,
    subtitle = artistAlbumSubtitle,
  ) {
    // 1. Share
    item(key = "sm_share") {
      val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
      SpotifySheetRow(
        iconRes = R.drawable.share,
        label = stringResource(R.string.share),
        onClick = {
          onDismiss()
          if (song.song.isLocal) {
            shareLocalAudio(context, song.id, song.format?.mimeType)
          } else if (openShare != null) {
            openShare(
              echo.music.iad1tya.ui.component.CadenceShareTarget.Song(
                id = song.id,
                title = song.song.title,
                subtitle = song.artists.joinToString { it.name },
                thumbnailUrl = song.song.thumbnailUrl,
                durationMs = song.song.duration * 1000L,
              ),
            )
          } else {
            val intent =
              Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "https://cadenceplay.vercel.app/watch?v=${song.id}")
              }
            context.startActivity(Intent.createChooser(intent, null))
          }
        },
      )
    }

    // 2. Add to Liked Songs (gradient heart tile)
    item(key = "sm_liked") {
      SpotifySheetRowCustomIcon(
        label = if (song.song.liked) "Remove from Liked Songs" else "Add to Liked Songs",
        leading = { SpotifyLikedSongsTile(isLiked = song.song.liked) },
        onClick = {
          val s = song.song.toggleLike()
          database.query { update(s) }
          syncUtils.likeSong(s)
        },
      )
    }

    // 3. Add to playlist
    item(key = "sm_add_playlist") {
      SpotifySheetRow(
        iconRes = R.drawable.playlist_add,
        label = stringResource(R.string.add_to_playlist),
        onClick = { showChoosePlaylistDialog = true },
      )
    }

    // 4. Add to Queue
    if (!isGuest) {
      item(key = "sm_add_queue") {
        SpotifySheetRow(
          iconRes = R.drawable.queue_music,
          label = "Add to Queue",
          onClick = {
            onDismiss()
            val receipt = playerConnection.addToQueueWithReceipt(listOf(song.toMediaItem()))
            val hasUndo = receipt != null && receipt.uids.isNotEmpty()
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Added \"${song.song.title}\" to queue",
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
          },
        )
      }
    }

    // 5. Go to Queue
    item(key = "sm_go_queue") {
      SpotifySheetRow(
        iconRes = R.drawable.queue_music,
        label = "Go to Queue",
        onClick = {
          onDismiss()
          openQueue?.invoke()
        },
      )
    }

    // 6. Go to artists
    if (song.artists.isNotEmpty()) {
      item(key = "sm_artist") {
        SpotifySheetRow(
          iconRes = R.drawable.artist,
          label = if (song.artists.size > 1) "Go to artists" else "Go to artist",
          onClick = {
            if (song.artists.size == 1) {
              navController.navigate("artist/${song.artists[0].id}")
              onDismiss()
            } else {
              showSelectArtistDialog = true
            }
          },
        )
      }
    }

    // 7. Go to song radio
    if (!isGuest && !song.song.isLocal) {
      item(key = "sm_radio") {
        SpotifySheetRow(
          iconRes = R.drawable.radio,
          label = "Go to song radio",
          onClick = {
            onDismiss()
            playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
          },
        )
      }
    }

    // 8. Explore SongDNA (Beta)
    if (!song.song.isLocal) {
      item(key = "sm_song_dna") {
        SpotifySheetRow(
          iconRes = R.drawable.music_note,
          label = "Explore SongDNA",
          badge = "Beta",
          onClick = { showSongDnaSheet = true },
        )
      }
    }

    // ── Cadence Extras ──
    item(key = "sm_divider") { SpotifySheetDivider() }

    if (listenTogetherManager != null && listenTogetherManager.isGuestPlaybackRestricted) {
      item(key = "sm_suggest_host") {
        SpotifySheetRow(
          iconRes = R.drawable.queue_music,
          label = stringResource(R.string.suggest_to_host),
          onClick = {
            val durationMs =
              if (song.song.duration > 0) song.song.duration.toLong() * 1000 else 180000L
            listenTogetherManager.suggestTrack(
              echo.music.iad1tya.listentogether.TrackInfo(
                id = song.id,
                title = song.song.title,
                artist = orderedArtists.joinToString(", ") { it.name },
                album = song.song.albumName,
                duration = durationMs,
                thumbnail = song.thumbnailUrl,
              ),
            )
            onDismiss()
          },
        )
      }
    }

    if (!isGuest) {
      item(key = "sm_play_next") {
        SpotifySheetRow(
          iconRes = R.drawable.playlist_play,
          label = stringResource(R.string.play_next),
          onClick = {
            onDismiss()
            playerConnection.playNext(song.toMediaItem())
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Playing \"${song.song.title}\" next",
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
              isLong = true,
              actionLabel = if (openQueue != null) "Open" else null,
              priority = openQueue != null,
              onAction = { openQueue?.invoke() },
            )
          },
        )
      }
    }

    if (song.song.albumId != null) {
      item(key = "sm_album") {
        SpotifySheetRow(
          iconRes = R.drawable.album,
          label = stringResource(R.string.view_album),
          onClick = {
            onDismiss()
            navController.navigate("album/${song.song.albumId}")
          },
        )
      }
    }

    item(key = "sm_library") {
      SpotifySheetRow(
        iconRes = if (song.song.inLibrary == null) R.drawable.library_add else R.drawable.library_add_check,
        label =
          stringResource(
            if (song.song.inLibrary == null) R.string.add_to_library
            else R.string.remove_from_library,
          ),
        iconTint =
          if (song.song.inLibrary != null) SpotifyGreenAccent
          else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = {
          val currentSong = song.song
          val isInLibrary = currentSong.inLibrary != null
          val token = if (isInLibrary) currentSong.libraryRemoveToken else currentSong.libraryAddToken
          token?.let { coroutineScope.launch { YouTube.feedback(listOf(it)) } }
          database.query { update(song.song.toggleLibrary()) }
        },
      )
    }

    if (!song.song.isLocal) {
      item(key = "sm_download") {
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
                downloadCoordinator.enqueueTracks(listOf(song))
              },
            )
          }
        }
      }
    }

    if (event != null) {
      item(key = "sm_remove_history") {
        SpotifySheetRow(
          iconRes = R.drawable.delete,
          label = stringResource(R.string.remove_from_history),
          onClick = {
            onDismiss()
            database.query { delete(event) }
          },
        )
      }
    }

    if (playlistSong != null) {
      item(key = "sm_remove_playlist") {
        SpotifySheetRow(
          iconRes = R.drawable.delete,
          label = stringResource(R.string.remove_from_playlist),
          onClick = {
            val mapSnapshot = playlistSong.map
            val browseIdSnapshot = playlistBrowseId
            database.transaction {
              move(mapSnapshot.playlistId, mapSnapshot.position, Int.MAX_VALUE)
              delete(mapSnapshot.copy(position = Int.MAX_VALUE))
            }
            if (browseIdSnapshot != null && mapSnapshot.setVideoId != null) {
              coroutineScope.launch(Dispatchers.IO) {
                runCatching {
                  YouTube.removeFromPlaylist(
                    browseIdSnapshot,
                    mapSnapshot.songId,
                    mapSnapshot.setVideoId!!,
                  )
                }.onFailure {
                  timber.log.Timber.w(it, "Remote remove failed for $browseIdSnapshot")
                }
              }
            }
            onDismiss()
          },
        )
      }
    }

    if (isFromCache) {
      item(key = "sm_remove_cache") {
        SpotifySheetRow(
          iconRes = R.drawable.delete,
          label = stringResource(R.string.remove_from_cache),
          onClick = {
            onDismiss()
            cacheViewModel.removeSongFromCache(song.id)
          },
        )
      }
    }
  }
}
