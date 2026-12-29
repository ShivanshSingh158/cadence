package echo.music.iad1tya.ui.menu

import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import com.music.innertube.YouTube
import com.music.innertube.utils.parseCookieString
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.EnableExportAsMp3Key
import echo.music.iad1tya.constants.ExportDirectoryUriKey
import echo.music.iad1tya.constants.ExportedSongIdsKey
import echo.music.iad1tya.constants.ExportingSongIdsKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.PlaylistSong
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.db.entities.SpeedDialItem
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.AudioExportService
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.Material3MenuGroup
import echo.music.iad1tya.ui.component.Material3MenuItemData
import echo.music.iad1tya.ui.component.NewAction
import echo.music.iad1tya.ui.component.NewActionGrid
import echo.music.iad1tya.ui.component.PlaylistListItem
import echo.music.iad1tya.ui.component.TextFieldDialog
import echo.music.iad1tya.utils.rememberPreference
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PlaylistMenu(
  playlist: Playlist,
  coroutineScope: CoroutineScope,
  onDismiss: () -> Unit,
  autoPlaylist: Boolean? = false,
  downloadPlaylist: Boolean? = false,
  songList: List<Song>? = emptyList(),
) {
  val context = LocalContext.current
  val snackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val listenTogetherManager = LocalListenTogetherManager.current
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val dbPlaylist by database.playlist(playlist.id).collectAsStateWithLifecycle(initialValue = playlist)
  var songs by remember { mutableStateOf(emptyList<Song>()) }

  val (innerTubeCookie) = rememberPreference(InnerTubeCookieKey, "")
  val isSignedIn = remember(innerTubeCookie) { "SAPISID" in parseCookieString(innerTubeCookie) }
  var isSyncing by remember { mutableStateOf(false) }
  var syncedCount by remember { mutableIntStateOf(0) }
  var isSyncComplete by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    if (autoPlaylist == false) {
      database.playlistSongs(playlist.id).collect { songs = it.map(PlaylistSong::song) }
    } else {
      if (songList != null) {
        songs = songList
      }
    }
  }

  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  val editable: Boolean = playlist.playlist.isEditable == true

  val (enableExportAsMp3) = rememberPreference(key = EnableExportAsMp3Key, defaultValue = false)
  val (exportDirectoryUri) = rememberPreference(key = ExportDirectoryUriKey, defaultValue = "")
  val (exportingSongIds) = rememberPreference(key = ExportingSongIdsKey, defaultValue = "")
  val (exportedSongIds) = rememberPreference(key = ExportedSongIdsKey, defaultValue = "")

  val isExporting =
    remember(exportingSongIds, songs) { songs.any { exportingSongIds.split(",").contains(it.id) } }
  val isExported =
    remember(exportedSongIds, songs) {
      songs.isNotEmpty() && songs.all { exportedSongIds.split(",").contains(it.id) }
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
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = context.getString(R.string.export_directory_not_set),
                snackbarHostState = snackbarHostState,
                scope = coroutineScope,
                context = context,
              )
            } else {
              songs.forEach { song ->
                AudioExportService.start(
                  context = context,
                  songId = song.id,
                  songTitle = song.song.title,
                  songArtist = song.artists.joinToString { it.name },
                  songAlbum = song.album?.title ?: "",
                  artworkUrl = song.song.thumbnailUrl ?: "",
                  targetDirectoryUri = exportDirectoryUri,
                )
              }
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

  val isPinned by database.speedDialDao.isPinned(playlist.id).collectAsStateWithLifecycle(initialValue = false)

  LaunchedEffect(songs) {
    if (songs.isEmpty()) return@LaunchedEffect
    downloadUtil.downloads.collect { downloads ->
      downloadState =
        if (songs.all { downloads[it.id]?.state == Download.STATE_COMPLETED }) {
          Download.STATE_COMPLETED
        } else if (
          songs.all {
            downloads[it.id]?.state == Download.STATE_QUEUED ||
              downloads[it.id]?.state == Download.STATE_DOWNLOADING ||
              downloads[it.id]?.state == Download.STATE_COMPLETED
          }
        ) {
          Download.STATE_DOWNLOADING
        } else {
          Download.STATE_STOPPED
        }
    }
  }

  var showEditDialog by remember { mutableStateOf(false) }

  if (showEditDialog) {
    TextFieldDialog(
      icon = { Icon(painter = painterResource(R.drawable.edit), contentDescription = null) },
      title = { Text(text = stringResource(R.string.edit_playlist)) },
      onDismiss = { showEditDialog = false },
      initialTextFieldValue =
        TextFieldValue(
          playlist.playlist.name,
          TextRange(playlist.playlist.name.length),
        ),
      onDone = { name ->
        onDismiss()
        database.query {
          update(playlist.playlist.copy(name = name, lastUpdateTime = LocalDateTime.now()))
        }
        coroutineScope.launch(Dispatchers.IO) {
          playlist.playlist.browseId?.let { YouTube.renamePlaylist(it, name) }
        }
      },
    )
  }

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }

  if (showRemoveDownloadDialog) {
    DefaultDialog(
      onDismiss = { showRemoveDownloadDialog = false },
      content = {
        Text(
          text = stringResource(R.string.remove_download_playlist_confirm, playlist.playlist.name),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(
          onClick = { showRemoveDownloadDialog = false },
        ) {
          Text(text = stringResource(android.R.string.cancel))
        }

        TextButton(
          onClick = {
            showRemoveDownloadDialog = false
            downloadCoordinator.removeCollectionDownloads(playlist.id, songs.map { it.id })
          },
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  var showDeletePlaylistDialog by remember { mutableStateOf(false) }

  if (showDeletePlaylistDialog) {
    DefaultDialog(
      onDismiss = { showDeletePlaylistDialog = false },
      content = {
        Text(
          text = stringResource(R.string.delete_playlist_confirm, playlist.playlist.name),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(onClick = { showDeletePlaylistDialog = false }) {
          Text(text = stringResource(android.R.string.cancel))
        }

        TextButton(
          onClick = {
            showDeletePlaylistDialog = false
            onDismiss()
            database.transaction {
              val useLocalOnly =
                echo.music.iad1tya.ui.screens.library.LibraryClassifier.shouldUseLocalBookmarkToggle(
                  playlist.playlist,
                )
              if (playlist.playlist.bookmarkedAt != null) {
                update(
                  if (useLocalOnly) playlist.playlist.localToggleLike()
                  else playlist.playlist.toggleLike(),
                )
              }
              delete(playlist.playlist)
            }
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
              context = context,
              key = "playlist:${playlist.id}",
            )
            coroutineScope.launch(Dispatchers.IO) {
              runCatching { database.speedDialDao.delete(playlist.id) }
              if (
                !echo.music.iad1tya.ui.screens.library.LibraryClassifier.shouldUseLocalBookmarkToggle(
                  playlist.playlist,
                )
              ) {
                playlist.playlist.browseId?.let { YouTube.deletePlaylist(it) }
              }
            }
          },
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  val effectiveCount =
    remember(playlist, dbPlaylist, songs) {
      when {
        songs.isNotEmpty() -> songs.size
        (dbPlaylist?.playlist?.remoteSongCount ?: 0) > 0 -> dbPlaylist!!.playlist.remoteSongCount!!
        (playlist.playlist.remoteSongCount ?: 0) > 0 -> playlist.playlist.remoteSongCount!!
        playlist.songCount > 0 -> playlist.songCount
        else -> 0
      }
    }
  val songCountText =
    remember(effectiveCount) {
      when (effectiveCount) {
        0 -> ""
        1 -> "1 song"
        else -> "$effectiveCount songs"
      }
    }
  val playlistSubtitle =
    remember(editable, songCountText) {
      val base = if (editable) "by You" else "Playlist"
      if (songCountText.isEmpty()) base else "$base • $songCountText"
    }
  val shareText =
    dbPlaylist?.playlist?.browseId?.let { "https://cadenceplay.vercel.app/playlist?list=$it" }
      ?: playlist.playlist.shareLink
      ?: songs.joinToString("\n") { it.title }.takeIf { it.isNotBlank() }

  val openQueue = echo.music.iad1tya.ui.component.LocalOpenQueue.current

  SpotifyTwoStageSheet(
    artworkUrl = playlist.thumbnails.firstOrNull(),
    title = playlist.playlist.name,
    subtitle = playlistSubtitle,
    headerTrailing = {
      if (playlist.playlist.isEditable != true) {
        val isPlSaved = dbPlaylist?.playlist?.bookmarkedAt != null
        echo.music.iad1tya.ui.component.SaveToggleButton(
          saved = isPlSaved,
          iconSize = 24.dp,
          touchSize = 40.dp,
          unsavedTint = LocalContentColor.current,
          onClick = {
            val target = dbPlaylist?.playlist ?: return@SaveToggleButton
            val willSave = !isPlSaved
            val useLocal =
              echo.music.iad1tya.ui.screens.library.LibraryClassifier.shouldUseLocalBookmarkToggle(target)
            database.query { update(target.localToggleLike()) }
            if (!useLocal && !target.browseId.isNullOrBlank()) {
              echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                context = context,
                kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST,
                targetId = target.browseId!!,
                desiredSaved = willSave,
              )
            }
            if (willSave) {
              echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                context = context,
                key = "playlist:${target.id}",
              )
            } else {
              echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
                context = context,
                key = "playlist:${target.id}",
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
      }
    },
  ) {
    // ── 1. Play & Queue ─────────────────────────────────────────────────
    if (!isGuest) {
      item(key = "plm_play") {
        SpotifySheetRow(
          iconRes = R.drawable.play,
          label = stringResource(R.string.play),
          onClick = {
            onDismiss()
            if (songs.isNotEmpty()) {
              playerConnection.playQueue(
                ListQueue(
                  title = playlist.playlist.name,
                  sourceKey = "local-playlist:${playlist.playlist.id}",
                  items = songs.map(Song::toMediaItem),
                ),
              )
            }
          },
        )
      }
      item(key = "plm_shuffle") {
        SpotifySheetRow(
          iconRes = R.drawable.shuffle,
          label = stringResource(R.string.shuffle),
          onClick = {
            onDismiss()
            if (songs.isNotEmpty()) {
              playerConnection.playQueue(
                ListQueue(
                  title = playlist.playlist.name,
                  sourceKey = "local-playlist:${playlist.playlist.id}",
                  items = songs.shuffled().map(Song::toMediaItem),
                ),
              )
            }
          },
        )
      }
      item(key = "plm_play_next") {
        SpotifySheetRow(
          iconRes = R.drawable.playlist_play,
          label = stringResource(R.string.play_next),
          onClick = {
            coroutineScope.launch {
              playerConnection.playNext(songs.map { it.toMediaItem() })
            }
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Playing \"${playlist.playlist.name}\" next",
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
              isLong = true,
              actionLabel = if (openQueue != null) "Open" else null,
              priority = openQueue != null,
              onAction = { openQueue?.invoke() },
            )
            onDismiss()
          },
        )
      }
      item(key = "plm_add_queue") {
        SpotifySheetRow(
          iconRes = R.drawable.queue_music,
          label = "Add to Queue",
          onClick = {
            val receipt = playerConnection.addToQueueWithReceipt(songs.map { it.toMediaItem() })
            val hasUndo = receipt != null && receipt.uids.isNotEmpty()
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Added \"${playlist.playlist.name}\" to queue",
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

    // ── 2. Download, Sync & Radio ───────────────────────────────────────
    item(key = "plm_divider_save") { SpotifySheetDivider() }

    if (downloadPlaylist != true) {
      item(key = "plm_download") {
        when (downloadState) {
          Download.STATE_COMPLETED -> {
            SpotifySheetRow(
              iconRes = R.drawable.offline,
              label = stringResource(R.string.remove_download),
              iconTint = SpotifyGreenAccent,
              onClick = { showRemoveDownloadDialog = true },
            )
          }
          Download.STATE_QUEUED,
          Download.STATE_DOWNLOADING -> {
            SpotifySheetRowCustomIcon(
              label = stringResource(R.string.downloading),
              leading = {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
              },
              onClick = { showRemoveDownloadDialog = true },
            )
          }
          else -> {
            SpotifySheetRow(
              iconRes = R.drawable.download,
              label = "Download",
              onClick = {
                downloadCoordinator.enqueueSongs(
                  collectionId = playlist.id,
                  title = playlist.playlist.name,
                  songs = songs,
                  artworkUrl = playlist.thumbnails.firstOrNull(),
                )
              },
            )
          }
        }
      }
    }

    if (!isGuest) {
      playlist.playlist.browseId?.let { browseId ->
        item(key = "plm_radio") {
          SpotifySheetRow(
            iconRes = R.drawable.radio,
            label = "Start radio",
            onClick = {
              coroutineScope.launch(Dispatchers.IO) {
                YouTube.playlist(browseId).getOrNull()?.playlist?.let { playlistItem ->
                  playlistItem.radioEndpoint?.let { radioEndpoint ->
                    withContext(Dispatchers.Main) {
                      playerConnection.playQueue(YouTubeQueue(radioEndpoint))
                    }
                  }
                }
              }
              onDismiss()
            },
          )
        }
      }
    }

    // ── 3. Organize & Share ─────────────────────────────────────────────
    item(key = "plm_divider_org") { SpotifySheetDivider() }

    item(key = "plm_pin_home") {
      SpotifySheetRow(
        iconRes = R.drawable.ic_push_pin,
        label = if (isPinned) "Unpin from Home" else "Pin to Home",
        iconTint =
          if (isPinned) SpotifyGreenAccent
          else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = {
          coroutineScope.launch(Dispatchers.IO) {
            if (isPinned) {
              database.speedDialDao.delete(playlist.id)
            } else {
              database.speedDialDao.insert(
                SpeedDialItem(
                  id = playlist.id,
                  title = playlist.playlist.name,
                  subtitle = null,
                  thumbnailUrl = playlist.thumbnails.firstOrNull(),
                  type = "PLAYLIST",
                ),
              )
            }
          }
          onDismiss()
        },
      )
    }

    if (editable && autoPlaylist != true && !isGuest) {
      item(key = "plm_edit") {
        SpotifySheetRow(
          iconRes = R.drawable.edit,
          label = "Rename & edit",
          onClick = { showEditDialog = true },
        )
      }
    }

    if (!shareText.isNullOrBlank()) {
      item(key = "plm_share") {
        val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
        SpotifySheetRow(
          iconRes = R.drawable.share,
          label = stringResource(R.string.share),
          onClick = {
            onDismiss()
            val targetId = dbPlaylist?.playlist?.browseId ?: playlist.playlist.browseId ?: playlist.id
            if (openShare != null) {
              openShare(
                echo.music.iad1tya.ui.component.CadenceShareTarget.Playlist(
                  id = targetId,
                  title = playlist.playlist.name,
                  subtitle = playlistSubtitle,
                  thumbnailUrl = playlist.thumbnails.firstOrNull(),
                ),
              )
            } else {
              val intent =
                Intent().apply {
                  action = Intent.ACTION_SEND
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, shareText)
                }
              context.startActivity(Intent.createChooser(intent, null))
            }
          },
        )
      }
    }

    val currentBrowseId = dbPlaylist?.playlist?.browseId ?: playlist.playlist.browseId
    if (currentBrowseId == null && isSignedIn && !isGuest) {
      item(key = "plm_sync") {
        SpotifySheetRow(
          iconRes = R.drawable.sync,
          label = stringResource(R.string.sync_playlist),
          onClick = {
            isSyncing = true
            syncedCount = 0
            isSyncComplete = false
            coroutineScope.launch(Dispatchers.IO) {
              try {
                var browseId: String? = null
                var attempt = 0
                val maxAttempts = 3
                while (attempt < maxAttempts) {
                  try {
                    browseId = YouTube.createPlaylistSuspend(playlist.playlist.name)
                    if (browseId != null) break
                  } catch (e: Exception) {
                    attempt++
                    if (attempt >= maxAttempts) throw e
                    kotlinx.coroutines.delay(1000)
                  }
                }
                if (browseId != null) {
                  database.query { update(playlist.playlist.copy(browseId = browseId)) }
                  var successCount = 0
                  songs.forEachIndexed { index, song ->
                    val result = YouTube.addToPlaylist(browseId, song.id)
                    if (result.isSuccess) successCount++
                    withContext(Dispatchers.Main) { syncedCount = index + 1 }
                    kotlinx.coroutines.delay(200)
                  }
                  withContext(Dispatchers.Main) {
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message =
                        if (successCount == songs.size)
                          context.getString(R.string.sync_completed_success, songs.size)
                        else
                          context.getString(R.string.sync_completed_partial, successCount, songs.size),
                      snackbarHostState = snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                    )
                    isSyncComplete = true
                  }
                }
              } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                  echo.music.iad1tya.ui.component.showCadenceFeedback(
                    message = e.message ?: "Failed to sync",
                    snackbarHostState = snackbarHostState,
                    scope = coroutineScope,
                    context = context,
                  )
                  isSyncing = false
                }
              }
            }
          },
        )
      }
    }

    if (enableExportAsMp3) {
      item(key = "plm_export") {
        SpotifySheetRow(
          iconRes = if (isExported) R.drawable.folder_managed else R.drawable.file_export,
          label =
            when {
              isExporting -> stringResource(R.string.exporting)
              isExported -> stringResource(R.string.action_exported)
              else -> stringResource(R.string.action_export)
            },
          enabled = !isExporting,
          onClick = {
            if (isExported) {
              showReExportDialog = true
            } else if (exportDirectoryUri.isBlank()) {
              echo.music.iad1tya.ui.component.showCadenceFeedback(
                message = context.getString(R.string.export_directory_not_set),
                snackbarHostState = snackbarHostState,
                scope = coroutineScope,
                context = context,
              )
            } else {
              songs.forEach { song ->
                AudioExportService.start(
                  context = context,
                  songId = song.id,
                  songTitle = song.song.title,
                  songArtist = song.artists.joinToString { it.name },
                  songAlbum = song.album?.title ?: "",
                  artworkUrl = song.song.thumbnailUrl ?: "",
                  targetDirectoryUri = exportDirectoryUri,
                )
              }
            }
          },
        )
      }
    }

    // ── 4. Danger (always at the very bottom — ONLY for editable playlists!) ──
    val isEditableTarget =
      echo.music.iad1tya.ui.screens.library.LibraryClassifier.isEditablePlaylist(
        dbPlaylist?.playlist ?: playlist.playlist,
      )
    if (autoPlaylist != true && !isGuest && isEditableTarget) {
      item(key = "plm_divider_danger") { SpotifySheetDivider() }
      item(key = "plm_delete") {
        SpotifySheetRow(
          iconRes = R.drawable.delete,
          label = "Delete playlist",
          iconTint = MaterialTheme.colorScheme.error,
          onClick = { showDeletePlaylistDialog = true },
        )
      }
    }
  }

  if (isSyncing) {
    DefaultDialog(
      onDismiss = {
        if (isSyncComplete) {
          isSyncing = false
          isSyncComplete = false
          onDismiss()
        }
      },
      buttons = {
        if (isSyncComplete) {
          TextButton(
            onClick = {
              isSyncing = false
              isSyncComplete = false
              onDismiss()
            },
          ) {
            Text(text = stringResource(android.R.string.ok))
          }
        }
      },
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(24.dp),
      ) {
        if (isSyncComplete) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.size(100.dp)) {
            CircularProgressIndicator(progress = { 1f }, modifier = Modifier.size(80.dp))
            Icon(
              painter = painterResource(R.drawable.check),
              contentDescription = null,
              modifier = Modifier.size(36.dp),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          Text(
            text = stringResource(R.string.playlist_uploaded),
            style = MaterialTheme.typography.bodyLarge,
          )
        } else {
          val progressValue = if (songs.isEmpty()) 0f else syncedCount.toFloat() / songs.size
          Box(contentAlignment = Alignment.Center, modifier = Modifier.size(100.dp)) {
            CircularProgressIndicator(progress = { progressValue }, modifier = Modifier.size(80.dp))
            Text(
              text = "${(progressValue * 100).toInt()}%",
              style = MaterialTheme.typography.titleMedium,
            )
          }
          Text(
            text =
              if (songs.isEmpty()) {
                stringResource(R.string.please_wait)
              } else {
                stringResource(R.string.syncing_progress, syncedCount, songs.size)
              },
            style = MaterialTheme.typography.bodyLarge,
          )
        }
      }
    }
  }
}
