package echo.music.iad1tya.ui.screens.playlist

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEachIndexed
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.fastSumBy
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.utils.completed
import com.yalantis.ucrop.UCrop
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.LocalSyncUtils
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.DarkModeKey
import echo.music.iad1tya.constants.PlaylistEditLockKey
import echo.music.iad1tya.constants.PlaylistSongSortDescendingKey
import echo.music.iad1tya.constants.PlaylistSongSortType
import echo.music.iad1tya.constants.PlaylistSongSortTypeKey
import echo.music.iad1tya.constants.SwipeToRemoveSongKey
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.PlaylistSong
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.extensions.move
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.ActionPromptDialog
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.DraggableScrollbar
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.ExpandableText
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.OverlayEditButton
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.component.SortHeader
import echo.music.iad1tya.ui.component.TextFieldDialog
import echo.music.iad1tya.ui.menu.CustomThumbnailMenu
import echo.music.iad1tya.ui.menu.LocalPlaylistMenu
import echo.music.iad1tya.ui.menu.SelectionSongMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.screens.settings.DarkMode
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.launchSafely
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.utils.reportException
import echo.music.iad1tya.viewmodels.LocalPlaylistViewModel
import io.ktor.client.plugins.ClientRequestException
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@SuppressLint("RememberReturnType")
@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun LocalPlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: LocalPlaylistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val database = LocalDatabase.current
  val syncUtils = LocalSyncUtils.current
  val haptic = LocalHapticFeedback.current
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val playlist by viewModel.playlist.collectAsStateWithLifecycle()
  val songs by viewModel.playlistSongs.collectAsStateWithLifecycle()

  // Safety redirect for legacy "local_playlist/LP_YOUR_EPISODES" routes to the dedicated screen
  if (viewModel.playlistId == echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID) {
    LaunchedEffect(Unit) {
      navController.navigate("your_episodes") {
        popUpTo("local_playlist/${echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID}") {
          inclusive = true
        }
        launchSingleTop = true
      }
    }
    return
  }

  // Redirect saved/followed podcast playlists to the dedicated Spotify-style PodcastShowScreen
  // (replaces this back-stack entry so Back returns cleanly to Library/Home).
  val liveKnownShowTypes by
    remember {
      echo.music.iad1tya.utils.PodcastShowStore.currentInstance()?.knownShowTypeIds
        ?: kotlinx.coroutines.flow.flowOf(emptySet())
    }.collectAsStateWithLifecycle(initialValue = emptySet())
  val liveFollowedKeys by
    echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
  val redirectBrowseId = playlist?.playlist?.browseId
  val isPodcastPlaylist =
    remember(redirectBrowseId, songs, liveKnownShowTypes, liveFollowedKeys) {
      if (redirectBrowseId.isNullOrBlank()) {
        false
      } else {
        val canonical = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(redirectBrowseId)
        val inFollowedShows =
          redirectBrowseId in liveKnownShowTypes ||
            canonical in liveKnownShowTypes ||
            canonical in liveFollowedKeys
        val hasPodcastPrefix =
          com.music.innertube.pages.PodcastPage.isShowBrowseId(redirectBrowseId) ||
            echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(redirectBrowseId)
        val majorityLongOrEpisode =
          songs.isNotEmpty() &&
            songs.count { entry ->
              echo.music.iad1tya.utils.PodcastProgress.get(entry.song.song.id) != null
            } * 2 > songs.size
        inFollowedShows || hasPodcastPrefix || majorityLongOrEpisode
      }
    }
  if (isPodcastPlaylist && !redirectBrowseId.isNullOrBlank()) {
    val cleanShowId = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(redirectBrowseId)
    val linkedUc = echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(cleanShowId)
    val targetRoute =
      echo.music.iad1tya.podcast.PodcastIdNormalizer.resolveSafeRoute(
        rawId = cleanShowId,
        linkedChannelId = linkedUc,
        encode = { android.net.Uri.encode(it) },
      )
    if (targetRoute != null) {
      LaunchedEffect(targetRoute) {
        val currentRouteId = playlist?.id
        navController.navigate(targetRoute) {
          if (!currentRouteId.isNullOrBlank()) {
            popUpTo("local_playlist/$currentRouteId") { inclusive = true }
          }
          launchSingleTop = true
        }
      }
    }
    return
  }

  val mutableSongs = remember { mutableStateListOf<PlaylistSong>() }
  val playlistLength = remember(songs) { songs.fastSumBy { it.song.song.duration } }
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(PlaylistSongSortTypeKey, PlaylistSongSortType.CUSTOM)
  val (sortDescending, onSortDescendingChange) =
    rememberPreference(PlaylistSongSortDescendingKey, true)
  var locked by rememberPreference(PlaylistEditLockKey, defaultValue = true)

  val coroutineScope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var isSearching by rememberSaveable { mutableStateOf(false) }
  var showSongPicker by rememberSaveable { mutableStateOf(false) }

  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }

  val filteredSongs =
    remember(songs, query) {
      if (query.text.isEmpty()) {
        songs
      } else {
        songs.filter { song ->
          song.song.song.title.contains(query.text, ignoreCase = true) ||
            song.song.artists.fastAny { it.name.contains(query.text, ignoreCase = true) }
        }
      }
    }

  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearching) {
    if (isSearching) {
      focusRequester.requestFocus()
    }
  }

  LaunchedEffect(songs) {
    if (songs.isNotEmpty()) {
      viewModel.fetchSuggestions()
    }
  }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = remember { mutableStateListOf<Int>() }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  val exportSuccessMsg = stringResource(R.string.export_successful)
  val exportCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
      if (uri != null) {
        coroutineScope.launch(Dispatchers.IO) {
          try {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
              outputStream.bufferedWriter().use { writer ->
                writer.write("Title,Artist,Album,Duration,URL\n")
                songs.forEach { playlistSong ->
                  val song = playlistSong.song
                  val title = song.song.title.replace("\"", "\"\"")
                  val artist = song.artists.joinToString(", ") { it.name }.replace("\"", "\"\"")
                  val album = song.album?.title?.replace("\"", "\"\"") ?: ""
                  val duration = song.song.duration
                  val url = "${echo.music.iad1tya.echomusic.updater.CadenceLinks.WEBSITE}/watch?v=${song.song.id}"
                  writer.write("\"$title\",\"$artist\",\"$album\",$duration,$url\n")
                }
              }
            }
            withContext(Dispatchers.Main) { snackbarHostState.showSnackbar(exportSuccessMsg) }
          } catch (e: Exception) {
            reportException(e)
            withContext(Dispatchers.Main) {
              echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Export failed",
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
            )
            }
          }
        }
      }
    }

  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  } else if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  val editable: Boolean = playlist?.playlist?.isEditable == true

  LaunchedEffect(songs) {
    selection.fastForEachReversed { mapId ->
      if (songs.find { it.map.id == mapId } == null) {
        selection.remove(Integer.valueOf(mapId))
      }
    }
  }

  LaunchedEffect(songs) {
    mutableSongs.apply {
      clear()
      addAll(songs)
    }
    if (songs.isEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs.map { it.song.id }, downloads)
    }
  }

  var showEditDialog by remember { mutableStateOf(false) }

  if (showEditDialog) {
    playlist?.playlist?.let { playlistEntity ->
      TextFieldDialog(
        icon = { Icon(painter = painterResource(R.drawable.edit), contentDescription = null) },
        title = { Text(text = stringResource(R.string.edit_playlist)) },
        onDismiss = { showEditDialog = false },
        initialTextFieldValue =
          TextFieldValue(playlistEntity.name, TextRange(playlistEntity.name.length)),
        onDone = { name ->
          database.query {
            update(playlistEntity.copy(name = name, lastUpdateTime = LocalDateTime.now()))
          }
          viewModel.viewModelScope.launch(Dispatchers.IO) {
            playlistEntity.browseId?.let { YouTube.renamePlaylist(it, name) }
          }
        },
      )
    }
  }

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }

  if (showRemoveDownloadDialog) {
    DefaultDialog(
      onDismiss = { showRemoveDownloadDialog = false },
      content = {
        Text(
          text =
            stringResource(
              R.string.remove_download_playlist_confirm,
              playlist?.playlist?.name.orEmpty(),
            ),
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
            val colId = playlist?.id ?: viewModel.playlistId
            downloadCoordinator.removeCollectionDownloads(colId, songs.map { it.song.id })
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
          text =
            stringResource(
              R.string.delete_playlist_confirm,
              playlist?.playlist?.name.orEmpty(),
            ),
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
            val targetPlaylist = playlist
            val targetId = targetPlaylist?.id ?: viewModel.playlistId
            val targetBrowseId = targetPlaylist?.playlist?.browseId
            echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(context, "playlist:$targetId")
            downloadCoordinator.removeCollectionDownloads(targetId, songs.map { it.song.id })
            database.query { targetPlaylist?.let { delete(it.playlist) } }
            viewModel.viewModelScope.launch(Dispatchers.IO) {
              if (targetBrowseId != null && !targetBrowseId.startsWith("spotify:")) {
                runCatching { YouTube.deletePlaylist(targetBrowseId) }
                  .onFailure { timber.log.Timber.w(it, "Remote delete failed for $targetBrowseId") }
              }
            }
            navController.popBackStack()
          },
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  val headerItems = 2
  val lazyListState = rememberLazyListState()
  var dragInfo by remember { mutableStateOf<Pair<Int, Int>?>(null) }
  val reorderableState =
    rememberReorderableLazyListState(
      lazyListState = lazyListState,
      scrollThresholdPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) { from, to ->
      if (to.index >= headerItems && from.index >= headerItems) {
        val currentDragInfo = dragInfo
        dragInfo =
          if (currentDragInfo == null) {
            (from.index - headerItems) to (to.index - headerItems)
          } else {
            currentDragInfo.first to (to.index - headerItems)
          }

        mutableSongs.move(from.index - headerItems, to.index - headerItems)
      }
    }

  LaunchedEffect(reorderableState.isAnyItemDragging) {
    if (!reorderableState.isAnyItemDragging) {
      dragInfo?.let { (from, to) ->
        val browseId = viewModel.playlist.value?.playlist?.browseId
        val snapshotMaps =
          if (browseId != null) {
            withContext(Dispatchers.IO) { database.playlistSongMaps(viewModel.playlistId, 0) }
          } else {
            emptyList()
          }
        val movedSetVideoId = snapshotMaps.getOrNull(from)?.setVideoId
        val successorIndex = if (from > to) to else to + 1
        val successorSetVideoId = snapshotMaps.getOrNull(successorIndex)?.setVideoId

        database.transaction { move(viewModel.playlistId, from, to) }

        if (browseId != null && movedSetVideoId != null) {
          viewModel.viewModelScope.launch(Dispatchers.IO) {
            runCatching {
              YouTube.moveSongPlaylist(
                browseId,
                movedSetVideoId,
                successorSetVideoId,
              )
            }.onFailure {
              timber.log.Timber.w(it, "Remote reorder failed for $browseId")
            }
          }
        }

        dragInfo = null
      }
    }
  }

  val showTopBarTitle by remember { derivedStateOf { lazyListState.firstVisibleItemIndex > 0 } }
  val localHeroTint = rememberPlaylistTopBarTint(playlist?.thumbnails?.firstOrNull())

  Box(
    modifier = Modifier.fillMaxSize(),
  ) {
    LazyColumn(
      state = lazyListState,
      contentPadding =
        LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
    ) {
      playlist?.let { playlist ->
        if (playlist.songCount == 0 && (playlist.playlist.remoteSongCount ?: 0) == 0) {
          item(key = "empty_placeholder") {
            EmptyPlaceholder(
              icon = R.drawable.music_note,
              text = stringResource(R.string.playlist_is_empty),
              modifier = Modifier.animateItem(),
            )
          }
        } else {
          if (!isSearching) {
            item(key = "playlist_header") {
              LocalPlaylistHeader(
                playlist = playlist,
                songs = songs,
                locked = locked,
                onToggleLock = { locked = !locked },
                onShowEditDialog = { showEditDialog = true },
                onShowRemoveDownloadDialog = { showRemoveDownloadDialog = true },
                onshowDeletePlaylistDialog = { showDeletePlaylistDialog = true },
                onStartSearch = { isSearching = true },
                onExport = {
                  exportCsvLauncher.launchSafely("${playlist.playlist.name}_export.csv", context)
                },
                snackbarHostState = snackbarHostState,
                modifier = Modifier.animateItem(),
              )
            }
          }
        }
      }

      itemsIndexed(
        items = if (isSearching) filteredSongs else mutableSongs,
        key = { _, song -> song.map.id },
      ) { index, song ->
        ReorderableItem(
          state = reorderableState,
          key = song.map.id,
        ) {
          val currentItem by rememberUpdatedState(song)

          fun deleteFromPlaylist() {
            val removedMap = currentItem.map
            val removedBrowseId = playlist?.playlist?.browseId
            database.transaction {
              move(removedMap.playlistId, removedMap.position, Int.MAX_VALUE)
              delete(removedMap.copy(position = Int.MAX_VALUE))
            }
            var undone = false
            val remoteJob =
              coroutineScope.launch {
                kotlinx.coroutines.delay(5_500L)
                if (!undone && removedBrowseId != null) {
                  val setVideoIdValue =
                    removedMap.setVideoId ?: database.getSetVideoId(removedMap.songId)?.setVideoId
                  setVideoIdValue?.let { value ->
                    runCatching { YouTube.removeFromPlaylist(removedBrowseId, removedMap.songId, value) }
                      .onFailure { timber.log.Timber.w(it, "Remote remove failed for $removedBrowseId") }
                  }
                }
              }
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = context.getString(R.string.removed_from_playlist),
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
              isLong = true,
              actionLabel = context.getString(R.string.undo),
              priority = true,
              onAction = {
                undone = true
                remoteJob.cancel()
                database.transaction {
                  insert(removedMap)
                }
              },
            )
          }

          val onCheckedChange: (Boolean) -> Unit = {
            if (it) {
              selection.add(song.map.id)
            } else {
              selection.remove(Integer.valueOf(song.map.id))
            }
          }

          val content: @Composable () -> Unit = {
            val isNothing = MaterialTheme.isNothingTheme
            SongListItem(
              song = song.song,
              albumIndex = if (isNothing && !isSearching) index + 1 else null,
              isActive = song.song.id == mediaMetadata?.id,
              isPlaying = isPlaying,
              showLikedIcon = false,
              showInLibraryIcon = false,
              // Standardized everywhere: Right = Queue, Left = Save (Delete stays in ⋮ & multi-select).
              // Disable swipes while locked or selecting rows.
              isSwipeable = !locked && !inSelectMode,
              onArtistClick = null,
              shape =
                listItemShape(
                  index = index,
                  count = if (isSearching) filteredSongs.size else mutableSongs.size,
                ),
              trailingContent = {
                if (inSelectMode) {
                  Checkbox(
                    checked = selection.contains(song.map.id),
                    onCheckedChange = onCheckedChange,
                  )
                } else {
                  IconButton(
                    onClick = {
                      menuState.show {
                        SongMenu(
                          originalSong = song.song,
                          playlistSong = song,
                          playlistBrowseId = playlist?.playlist?.browseId,
                          navController = navController,
                          onDismiss = menuState::dismiss,
                        )
                      }
                    },
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.more_vert),
                      contentDescription = stringResource(R.string.more_options),
                    )
                  }

                  if (
                    sortType == PlaylistSongSortType.CUSTOM &&
                      !locked &&
                      !inSelectMode &&
                      !isSearching &&
                      editable
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.drag_handle),
                      contentDescription = null,
                      modifier = Modifier.draggableHandle().padding(12.dp),
                    )
                  }
                }
              },
              modifier =
                Modifier.fillMaxWidth()
                  .background(MaterialTheme.colorScheme.surface)
                  .combinedClickable(
                    onClick = {
                      if (inSelectMode) {
                        onCheckedChange(!selection.contains(song.map.id))
                      } else if (song.song.id == mediaMetadata?.id) {
                        playerConnection.togglePlayPause()
                      } else {
                        val activePlaylist = playlist ?: return@combinedClickable
                        playerConnection.playQueue(
                          ListQueue(
                            title = activePlaylist.playlist.name,
                            sourceKey = "local-playlist:${activePlaylist.playlist.id}",
                            items = songs.map { it.song.toMediaItem() },
                            startIndex = songs.indexOfFirst { it.map.id == song.map.id }.coerceAtLeast(0),
                          ),
                        )
                      }
                    },
                    onLongClick = {
                      if (!inSelectMode) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        inSelectMode = true
                        onCheckedChange(true)
                      }
                    },
                  ),
            )
          }

          Box(modifier = Modifier.animateItem()) { content() }
        }
      }

      item(key = "bottom_spacer") { Spacer(Modifier.height(12.dp)) }
    }

    DraggableScrollbar(
      modifier =
        Modifier.padding(
            LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
          )
          .align(Alignment.CenterEnd),
      scrollState = lazyListState,
      headerItems = 2,
    )

    TopAppBar(
      title = {
        if (inSelectMode) {
          Text(pluralStringResource(R.plurals.n_selected, selection.size, selection.size))
        } else if (isSearching) {
          TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
              Text(
                text = stringResource(R.string.search),
                style = MaterialTheme.typography.titleLarge,
              )
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors =
              TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
              ),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
          )
        } else if (showTopBarTitle) {
          val isNothing = MaterialTheme.isNothingTheme
          Text(
            text =
              if (isNothing) playlist?.playlist?.name.orEmpty().uppercase()
              else playlist?.playlist?.name.orEmpty(),
            style =
              if (isNothing) NothingTextStyles.screenTitle
              else androidx.compose.material3.LocalTextStyle.current,
          )
        }
      },
      navigationIcon = {
        if (inSelectMode) {
          IconButton(onClick = onExitSelectionMode) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = null,
            )
          }
        } else {
          IconButton(
            modifier =
              Modifier.background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                CircleShape,
              ),
            onClick = {
              if (isSearching) {
                isSearching = false
                query = TextFieldValue()
              } else {
                navController.navigateUp()
              }
            },
            onLongClick = {
              if (!isSearching) {
                navController.backToMain()
              }
            },
          ) {
            Icon(painter = painterResource(R.drawable.arrow_back), contentDescription = null)
          }
        }
      },
      actions = {
        if (inSelectMode) {
          Checkbox(
            checked = selection.size == songs.size && selection.isNotEmpty(),
            onCheckedChange = {
              if (selection.size == songs.size) {
                selection.clear()
              } else {
                selection.clear()
                selection.addAll(songs.map { it.map.id })
              }
            },
          )
          IconButton(
            enabled = selection.isNotEmpty(),
            onClick = {
              menuState.show {
                SelectionSongMenu(
                  songSelection =
                    selection.mapNotNull { mapId -> songs.find { it.map.id == mapId }?.song },
                  songPosition =
                    selection.mapNotNull { mapId -> songs.find { it.map.id == mapId }?.map },
                  onDismiss = menuState::dismiss,
                  clearAction = onExitSelectionMode,
                )
              }
            },
          ) {
            Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
          }
        } else if (!isSearching) {

          if (
            playlist?.playlist?.id?.startsWith("SPOTIFY_PLAYLIST_") == true ||
              playlist?.playlist?.id == "SPOTIFY_LIKED_SONGS"
          ) {
            var isSyncing by rememberSaveable { mutableStateOf(false) }
            IconButton(
              enabled = !isSyncing,
              onClick = {
                if (isSyncing) return@IconButton
                isSyncing = true
                coroutineScope.launch {
                  try {
                    val success = viewModel.syncWithSpotify()
                    if (success) {
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = "Synced with Spotify successfully!",
                        snackbarHostState = snackbarHostState,
                        scope = coroutineScope,
                        context = context,
                      )
                    } else {
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = "Failed to sync with Spotify.",
                        snackbarHostState = snackbarHostState,
                        scope = coroutineScope,
                        context = context,
                      )
                    }
                  } finally {
                    isSyncing = false
                  }
                }
              },
              modifier =
                Modifier.background(
                  androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                  CircleShape,
                ),
            ) {
              if (isSyncing) {
                androidx.compose.material3.CircularProgressIndicator(
                  modifier = Modifier.padding(12.dp),
                  strokeWidth = 2.dp,
                )
              } else {
                Icon(
                  painter = painterResource(R.drawable.sync),
                  contentDescription = "Sync with Spotify",
                )
              }
            }
          }
          val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
          val currentPlaylistName = playlist?.playlist?.name
          val isThisPlaylistPlaying =
            isPlaying &&
              !currentPlaylistName.isNullOrBlank() &&
              queueTitle.equals(currentPlaylistName, ignoreCase = true)
          StickyPlaylistPlayButton(
            visible = lazyListState.firstVisibleItemIndex > 0 && songs.isNotEmpty(),
            isPlaying = isThisPlaylistPlaying,
            onClick = {
              if (isThisPlaylistPlaying) {
                playerConnection.togglePlayPause()
              } else if (songs.isNotEmpty()) {
                playerConnection.playQueue(
                  ListQueue(
                    title = playlist?.playlist?.name ?: "Playlist",
                    sourceKey = playlist?.playlist?.id?.let { "local-playlist:$it" },
                    items = songs.map { it.song.toMediaItem() },
                    playbackContext =
                      playlist?.playlist?.let { entity ->
                        echo.music.iad1tya.playback.queues.PlaybackContext(
                          type = echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PLAYLIST_LOCAL,
                          id = entity.id,
                          title = entity.name,
                          subtitle = "Playlist",
                          thumbnailUrl = entity.thumbnailUrl,
                        )
                      },
                  ),
                )
              }
            },
          )
          IconButton(
            onClick = { isSearching = true },
            modifier = Modifier.playlistTopBarIconPill(if (!showTopBarTitle) 0f else 1f),
          ) {
            Icon(painter = painterResource(R.drawable.search), contentDescription = null)
          }
          playlist?.let { activePlaylist ->
            val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
            val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
            val menuDownloadState =
              remember(songs, liveDownloads, livePinnedIds) {
                val ids = songs.map { it.song.id }
                when {
                  ids.isEmpty() -> Download.STATE_STOPPED
                  ids.all { it in livePinnedIds || liveDownloads[it]?.state == Download.STATE_COMPLETED } ->
                    Download.STATE_COMPLETED
                  ids.any { liveDownloads[it]?.state == Download.STATE_DOWNLOADING || liveDownloads[it]?.state == Download.STATE_QUEUED } ->
                    Download.STATE_DOWNLOADING
                  else -> Download.STATE_STOPPED
                }
              }
            IconButton(
              onClick = {
                menuState.show {
                  LocalPlaylistMenu(
                    playlist = activePlaylist,
                    songs = songs,
                    context = context,
                    downloadState = menuDownloadState,
                    onEdit = { showEditDialog = true },
                    onSync = {
                      coroutineScope.launch {
                        val isSp =
                          activePlaylist.id.startsWith("SPOTIFY_PLAYLIST_") ||
                            activePlaylist.id == "SPOTIFY_LIKED_SONGS"
                        if (isSp) {
                          val success = viewModel.syncWithSpotify()
                          if (success) {
                            snackbarHostState.showSnackbar("Playlist synced")
                          }
                        } else {
                          activePlaylist.playlist.browseId?.let { bId ->
                            syncUtils.syncPlaylist(bId, activePlaylist.id)
                            snackbarHostState.showSnackbar("Syncing playlist…")
                          }
                        }
                      }
                    },
                    onDelete = { showDeletePlaylistDialog = true },
                    onModifyWithAi = {},
                    onDownload = {
                      if (menuDownloadState == Download.STATE_COMPLETED) {
                        showRemoveDownloadDialog = true
                      } else if (menuDownloadState == Download.STATE_DOWNLOADING) {
                        downloadCoordinator.cancelPendingForCollection(activePlaylist.id, songs.map { it.song.id })
                      } else if (songs.isNotEmpty()) {
                        downloadCoordinator.enqueueSongs(
                          collectionId = activePlaylist.id,
                          title = activePlaylist.playlist.name,
                          songs = songs.map { it.song },
                          artworkUrl = activePlaylist.thumbnails.firstOrNull(),
                        )
                      }
                    },
                    onExport = {
                      exportCsvLauncher.launchSafely(
                        "${activePlaylist.playlist.name}_export.csv",
                        context,
                      )
                    },
                    onQueue = {
                      playerConnection.addToQueue(items = songs.map { it.song.toMediaItem() })
                    },
                    onDismiss = { menuState.dismiss() },
                  )
                }
              },
              modifier = Modifier.playlistTopBarIconPill(if (!showTopBarTitle) 0f else 1f),
            ) {
              Icon(
                painter = painterResource(R.drawable.more_vert),
                contentDescription = stringResource(R.string.more_options),
              )
            }
          }
        }
      },
      colors =
        if (!showTopBarTitle && !isSearching && !inSelectMode) {
          androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
          )
        } else {
          androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor =
              localHeroTint?.copy(alpha = 0.90f)
                ?: androidx.compose.material3.MaterialTheme.colorScheme.surface,
          )
        },
    )

    SnackbarHost(
      hostState = snackbarHostState,
      modifier =
        Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime))
          .align(Alignment.BottomCenter),
    )
  }
}

@Composable
fun LocalPlaylistHeader(
  playlist: Playlist,
  songs: List<PlaylistSong>,
  locked: Boolean = true,
  onToggleLock: () -> Unit = {},
  onShowEditDialog: () -> Unit,
  onShowRemoveDownloadDialog: () -> Unit,
  onshowDeletePlaylistDialog: () -> Unit,
  onStartSearch: () -> Unit,
  onExport: () -> Unit,
  snackbarHostState: SnackbarHostState,
  modifier: Modifier,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val playerConnection = LocalPlayerConnection.current ?: return
  val context = LocalContext.current
  val database = LocalDatabase.current
  val syncUtils = LocalSyncUtils.current
  val menuState = LocalMenuState.current
  val scope = rememberCoroutineScope()
  var showAiModifyDialog by rememberSaveable { mutableStateOf(false) }

  val playlistLength = remember(songs) { songs.fastSumBy { it.song.song.duration } }

  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  val liked = playlist.playlist.bookmarkedAt != null
  val editable: Boolean = playlist.playlist.isEditable

  val overrideThumbnail = remember { mutableStateOf<String?>(null) }
  var isCustomThumbnail: Boolean =
    playlist.thumbnails.firstOrNull()?.let {
      it.contains("studio_square_thumbnail") || it.contains("content://com.oshostream.music")
    } ?: false

  val result = remember { mutableStateOf<Uri?>(null) }
  var pendingCropDestUri by remember { mutableStateOf<Uri?>(null) }
  var showEditNoteDialog by remember { mutableStateOf(false) }

  val cropLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
      if (res.resultCode == android.app.Activity.RESULT_OK) {
        val output = res.data?.let { UCrop.getOutput(it) } ?: pendingCropDestUri
        if (output != null) result.value = output
      }
    }

  val (darkMode, _) = rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)

  val cropColor = MaterialTheme.colorScheme
  val darkTheme = darkMode == DarkMode.ON || (darkMode == DarkMode.AUTO && isSystemInDarkTheme())

  val editCoverTitle = stringResource(R.string.edit_playlist_cover)
  val playlistSyncedMsg = stringResource(R.string.playlist_synced)
  val pickLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      uri?.let { sourceUri ->
        val destFile =
          java.io.File(context.cacheDir, "playlist_cover_crop_${System.currentTimeMillis()}.jpg")
        val destUri =
          FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", destFile)
        pendingCropDestUri = destUri

        val options =
          UCrop.Options().apply {
            setCompressionFormat(Bitmap.CompressFormat.JPEG)
            setCompressionQuality(90)
            setHideBottomControls(true)
            setToolbarTitle(editCoverTitle)

            setStatusBarLight(!darkTheme)

            setToolbarColor(cropColor.surface.toArgb())
            setToolbarWidgetColor(cropColor.inverseSurface.toArgb())
            setRootViewBackgroundColor(cropColor.surface.toArgb())
            setLogoColor(cropColor.surface.toArgb())
          }

        val intent =
          UCrop.of(sourceUri, destUri)
            .withAspectRatio(1f, 1f)
            .withOptions(options)
            .getIntent(context)
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        cropLauncher.launch(intent)
      }
    }

  LaunchedEffect(result.value) {
    val uri = result.value ?: return@LaunchedEffect
    withContext(Dispatchers.IO) {
      when {
        playlist.playlist.browseId == null -> {
          overrideThumbnail.value = uri.toString()
          isCustomThumbnail = true

          database.query { update(playlist.playlist.copy(thumbnailUrl = uri.toString())) }
        }
        else -> {
          val browseId = playlist.playlist.browseId
          val bytes = uriToByteArray(context, uri)
          if (browseId == null || bytes == null) {
            overrideThumbnail.value = uri.toString()
            isCustomThumbnail = true
            database.query { update(playlist.playlist.copy(thumbnailUrl = uri.toString())) }
            return@withContext
          }
          YouTube.uploadCustomThumbnailLink(browseId, bytes)
            .onSuccess { newThumbnailUrl ->
              overrideThumbnail.value = newThumbnailUrl
              isCustomThumbnail = true

              database.query { update(playlist.playlist.copy(thumbnailUrl = newThumbnailUrl)) }
            }
            .onFailure {
              if (it is ClientRequestException) {
                snackbarHostState.showSnackbar(
                  "Applied locally (${it.response.status.value} ${it.response.status.description})",
                )
              }
              reportException(it)

              overrideThumbnail.value = uri.toString()
              isCustomThumbnail = true
              database.query { update(playlist.playlist.copy(thumbnailUrl = uri.toString())) }
            }
        }
      }
    }
  }

  LaunchedEffect(songs) {
    if (songs.isEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs.map { it.song.id }, downloads)
    }
  }

  val songCount =
    if (playlist.songCount == 0 && (playlist.playlist.remoteSongCount ?: 0) != null) {
      (playlist.playlist.remoteSongCount ?: 0)
    } else {
      playlist.songCount
    }
  val statsText =
    formatPlaylistMetaFromSeconds(
      songCount = songCount,
      totalDurationSeconds = playlistLength.toLong(),
    )

  val triggerDownload: () -> Unit = {
    val downloads = downloadUtil.downloads.value
    val missingSongs = songs.filter { song ->
      !DownloadUtil.hasDownload(song.song.id, downloads)
    }
    if (missingSongs.isNotEmpty()) {
      downloadCoordinator.enqueueSongs(
        collectionId = playlist.playlist.id,
        title = playlist.playlist.name,
        songs = missingSongs.map { it.song },
        artworkUrl = playlist.thumbnails.firstOrNull(),
      )
    } else if (downloadState == Download.STATE_COMPLETED) {
      onShowRemoveDownloadDialog()
    } else {
      downloadCoordinator.removeCollectionDownloads(playlist.playlist.id, songs.map { it.song.id })
    }
  }

  val heroCoverUrl = overrideThumbnail.value ?: playlist.thumbnails.firstOrNull()

  Column(modifier = modifier.fillMaxWidth()) {
    if (showEditNoteDialog) {
      ActionPromptDialog(
        title = stringResource(R.string.edit_playlist_cover),
        onDismiss = { showEditNoteDialog = false },
        onConfirm = {
          showEditNoteDialog = false
          pickLauncher.launchSafely(
            PickVisualMediaRequest(mediaType = ActivityResultContracts.PickVisualMedia.ImageOnly),
            context,
          )
        },
        onCancel = { showEditNoteDialog = false },
      ) {
        if (playlist.playlist.browseId != null) {
          Text(
            text = stringResource(R.string.edit_playlist_cover_note),
            style = MaterialTheme.typography.bodyMedium,
          )
          Spacer(Modifier.height(8.dp))
        }
        Text(
          text = stringResource(R.string.edit_playlist_cover_note_wait),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        )
      }
    }

    PlaylistHeroHeader(
      title = playlist.playlist.name,
      metaText = statsText,
      coverUrl = heroCoverUrl,
      onPlayClick = {
        playerConnection.playQueue(
          ListQueue(
            title = playlist.playlist.name,
            sourceKey = "local-playlist:${playlist.playlist.id}",
            items = songs.map { it.song.toMediaItem() },
          ),
        )
      },
      onShuffleClick = {
        playerConnection.playShuffledQueue(
          ListQueue(
            title = playlist.playlist.name,
            sourceKey = "local-playlist:${playlist.playlist.id}",
            items = songs.shuffled().map { it.song.toMediaItem() },
          ),
        )
      },
      playEnabled = songs.isNotEmpty(),
      coverContent =
        when {
          playlist.thumbnails.isEmpty() -> {
            {
              Icon(
                painter = painterResource(R.drawable.queue_music),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint =
                  if (isNothing) nothingTokens.textMuted
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          playlist.thumbnails.size >= 4 && overrideThumbnail.value == null && !isCustomThumbnail -> {
            {
              Box(modifier = Modifier.fillMaxSize()) {
                listOf(
                    Alignment.TopStart,
                    Alignment.TopEnd,
                    Alignment.BottomStart,
                    Alignment.BottomEnd,
                  )
                  .fastForEachIndexed { index, alignment ->
                    AsyncImage(
                      model = playlist.thumbnails.getOrNull(index),
                      contentDescription = null,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.align(alignment).fillMaxSize(0.5f),
                    )
                  }
              }
            }
          }
          else -> null
        },
      leftActions = {
        IconButton(
          onClick = {
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Already in Your Library",
              snackbarHostState = snackbarHostState,
              scope = scope,
              context = context,
            )
          },
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
          ) {
            Icon(
              painter = painterResource(R.drawable.check),
              contentDescription = "In Library",
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(14.dp),
            )
          }
        }
        if (songs.isNotEmpty()) {
          val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
          val downloadUtil = echo.music.iad1tya.LocalDownloadUtil.current
          val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
          val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
          val liveJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
          val localSongsList = remember(songs) { songs.map { it.song } }
          val aggregate =
            remember(playlist.id, localSongsList, liveDownloads, livePinnedIds, liveJobs) {
              downloadCoordinator.aggregateFor(
                collectionId = playlist.id,
                songIds = localSongsList.map { it.id },
                downloads = liveDownloads,
                pinnedIds = livePinnedIds,
              )
            }
          echo.music.iad1tya.ui.component.SmartDownloadButton(
            title = playlist.playlist.name,
            aggregate = aggregate,
            iconSize = 22.dp,
            touchSize = 40.dp,
            idleTint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            onStartDownload = {
              downloadCoordinator.enqueueSongs(
                collectionId = playlist.id,
                title = playlist.playlist.name,
                songs = localSongsList,
                artworkUrl = playlist.thumbnails.firstOrNull(),
              )
            },
            onPauseAll = { downloadCoordinator.pauseAll() },
            onResumeAll = { downloadCoordinator.resumeAll() },
            onCancelPending = {
              downloadCoordinator.cancelPendingForCollection(
                collectionId = playlist.id,
                songIds = (liveJobs[playlist.id]?.songIds.orEmpty() + localSongsList.map { it.id }).distinct(),
              )
            },
            onRetryFailed = {
              downloadCoordinator.retryFailedForCollection(
                collectionId = playlist.id,
                songs = localSongsList,
              )
            },
            onConfirmRemoveAll = {
              downloadCoordinator.removeCollectionDownloads(
                collectionId = playlist.id,
                songIds = (liveJobs[playlist.id]?.songIds.orEmpty() + localSongsList.map { it.id }).distinct(),
              )
            },
          )
        } else {
          IconButton(onClick = triggerDownload, enabled = false) {
            Icon(
              painter = painterResource(R.drawable.download),
              contentDescription = stringResource(R.string.action_download),
              tint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary.copy(alpha = 0.4f),
              modifier = Modifier.size(22.dp),
            )
          }
        }
        val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
        IconButton(
          onClick = {
            if (openShare != null) {
              openShare(
                echo.music.iad1tya.ui.component.CadenceShareTarget.Playlist(
                  id = playlist.playlist.browseId ?: playlist.id,
                  title = playlist.playlist.name,
                  subtitle = "${songs.size} songs",
                  thumbnailUrl = playlist.thumbnails.firstOrNull(),
                  previewTracks =
                    songs.take(4).map { ps ->
                      echo.music.iad1tya.ui.component.SharePreviewTrack(
                        title = ps.song.song.title,
                        artist = ps.song.artists.joinToString { it.name },
                        thumbnailUrl = ps.song.song.thumbnailUrl,
                      )
                    },
                ),
              )
            } else {
              val shareText =
                playlist.playlist.browseId?.let { "https://cadenceplay.vercel.app/playlist?list=$it" }
                  ?: "${playlist.playlist.name} (${songs.size} songs)"
              val intent =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, shareText)
                }
              context.startActivity(Intent.createChooser(intent, null))
            }
          },
        ) {
          Icon(
            painter = painterResource(R.drawable.share),
            contentDescription = stringResource(R.string.share),
            tint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            modifier = Modifier.size(21.dp),
          )
        }
      },
    )
  }

  if (showAiModifyDialog) {
    AiModifyPlaylistDialog(
      playlistId = playlist.id,
      currentSongs = songs,
      onDismiss = { showAiModifyDialog = false },
    )
  }
}

@Composable
private fun MetadataChip(icon: Int, text: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(16.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

fun uriToByteArray(context: Context, uri: Uri): ByteArray? {
  return try {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
  } catch (_: SecurityException) {
    null
  }
}
