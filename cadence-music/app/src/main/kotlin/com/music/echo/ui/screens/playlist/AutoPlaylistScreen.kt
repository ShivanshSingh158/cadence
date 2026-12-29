package echo.music.iad1tya.ui.screens.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachReversed
import androidx.compose.ui.util.fastSumBy
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.DownloadedSongSortDescendingKey
import echo.music.iad1tya.constants.DownloadedSongSortTypeKey
import echo.music.iad1tya.constants.SongSortDescendingKey
import echo.music.iad1tya.constants.SongSortType
import echo.music.iad1tya.constants.SongSortTypeKey
import echo.music.iad1tya.constants.YtmSyncKey
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.DraggableScrollbar
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.IconButton as EchoIconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.MenuState
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.menu.AutoPlaylistMenu
import echo.music.iad1tya.ui.menu.SelectionSongMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.AutoPlaylistViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AutoPlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: AutoPlaylistViewModel = hiltViewModel(),
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val context = LocalContext.current
  val localShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val focusManager = LocalFocusManager.current
  val playerConnection = LocalPlayerConnection.current
  val isPlaying by (playerConnection?.isEffectivelyPlaying ?: flowOf(false)).collectAsStateWithLifecycle(false)
  val mediaMetadata by
    (playerConnection?.mediaMetadata ?: flowOf<MediaMetadata?>(null)).collectAsStateWithLifecycle(null)

  val playlistId = viewModel.playlist
  val playlistType =
    when (playlistId) {
      "liked" -> PlaylistType.LIKE
      "downloaded" -> PlaylistType.DOWNLOAD
      "uploaded" -> PlaylistType.UPLOADED
      "exported" -> PlaylistType.EXPORTED
      else -> PlaylistType.OTHER
    }

  val playlist =
    when (playlistType) {
      PlaylistType.LIKE -> "Liked Songs"
      PlaylistType.DOWNLOAD -> "Downloads"
      PlaylistType.UPLOADED -> stringResource(R.string.uploaded_playlist)
      PlaylistType.EXPORTED -> stringResource(R.string.action_exported)
      PlaylistType.OTHER -> stringResource(R.string.offline)
    }

  val songs by viewModel.likedSongs.collectAsStateWithLifecycle(null)
  var isSearching by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf(TextFieldValue()) }
  var selectedArtistFilter by rememberSaveable { mutableStateOf<String?>(null) }
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(isSearching) {
    if (isSearching) {
      focusRequester.requestFocus()
    }
  }

  val (ytmSync) = rememberPreference(YtmSyncKey, true)
  val likeLength = remember(songs) { songs?.fastSumBy { it.song.duration } ?: 0 }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = remember { mutableStateListOf<String>() }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  } else if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  val (sortType, onSortTypeChange) =
    rememberEnumPreference(
      if (playlistId == "downloaded") DownloadedSongSortTypeKey else SongSortTypeKey,
      SongSortType.CREATE_DATE,
    )
  val (sortDescending, onSortDescendingChange) =
    rememberPreference(
      if (playlistId == "downloaded") DownloadedSongSortDescendingKey else SongSortDescendingKey,
      true,
    )

  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  LaunchedEffect(Unit) {
    if (ytmSync) {
      withContext(Dispatchers.IO) {
        if (playlistType == PlaylistType.LIKE) viewModel.syncLikedSongs()
        if (playlistType == PlaylistType.UPLOADED) viewModel.syncUploadedSongs()
      }
    }
  }

  LaunchedEffect(songs) {
    if (songs.isNullOrEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs?.map { it.song.id }, downloads)
    }
  }

  var showRemoveDownloadDialog by remember { mutableStateOf(false) }
  if (showRemoveDownloadDialog) {
    DefaultDialog(
      onDismiss = { showRemoveDownloadDialog = false },
      content = {
        Text(
          text = stringResource(R.string.remove_download_playlist_confirm, playlist),
          style = MaterialTheme.typography.bodyLarge,
          modifier = Modifier.padding(horizontal = 18.dp),
        )
      },
      buttons = {
        TextButton(onClick = { showRemoveDownloadDialog = false }) {
          Text(text = stringResource(android.R.string.cancel))
        }
        TextButton(
          onClick = {
            showRemoveDownloadDialog = false
            downloadCoordinator.removeCollectionDownloads("auto:$playlistType", songs.orEmpty().map { it.song.id })
          },
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  // Quick artist pills for fast filtering (especially handy in large Liked / Downloads lists)
  val topArtists =
    remember(songs) {
      songs
        .orEmpty()
        .flatMap { s -> s.artists.map { it.name.trim() } }
        .filter { it.isNotBlank() }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedByDescending { it.value }
        .take(6)
        .map { it.key }
    }

  val filteredSongs =
    remember(songs, query, selectedArtistFilter) {
      val base = songs.orEmpty()
      val byArtist =
        if (selectedArtistFilter == null) base
        else base.filter { s -> s.artists.any { it.name.equals(selectedArtistFilter, true) } }
      if (query.text.isEmpty()) byArtist
      else
        byArtist.filter { song ->
          song.song.title.contains(query.text, true) ||
            song.artists.any { it.name.contains(query.text, true) }
        }
    }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.find { it.id == songId } == null) selection.remove(songId)
    }
  }

  val listState = rememberLazyListState()
  val showCompactTopBarTitle by remember {
    derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 140 }
  }

  val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
  val pullRefreshState = rememberPullToRefreshState()
  val canRefresh = playlistType == PlaylistType.LIKE || playlistType == PlaylistType.UPLOADED

  val bgColor = if (isNothing) nothingTokens.canvas else MaterialTheme.colorScheme.background
  val primaryColor = MaterialTheme.colorScheme.primary
  // Atmospheric top wash derived cleanly from Cadence theme tokens (NO Spotify green!)
  val heroTint =
    when (playlistType) {
      PlaylistType.LIKE -> lerp(primaryColor, Color(0xFF1F2B7A), 0.58f)
      PlaylistType.DOWNLOAD -> lerp(primaryColor, Color(0xFF0E4F5E), 0.62f)
      PlaylistType.UPLOADED -> lerp(primaryColor, Color(0xFF3E2A68), 0.55f)
      PlaylistType.EXPORTED -> lerp(primaryColor, Color(0xFF283A5A), 0.60f)
      PlaylistType.OTHER -> MaterialTheme.colorScheme.surfaceContainerHigh
    }

  val triggerDownloadAll: () -> Unit = {
    val allSongs = songs.orEmpty()
    val downloads = downloadUtil.downloads.value
    val pinned = downloadUtil.pinnedIds.value
    val missingSongs =
      allSongs.filter { it.id !in pinned && !DownloadUtil.hasDownload(it.song.id, downloads) }
    if (missingSongs.isNotEmpty()) {
      downloadCoordinator.enqueueSongs(
        collectionId = "auto:$playlistType",
        title = playlist,
        songs = allSongs,
        artworkUrl = allSongs.firstOrNull()?.thumbnailUrl,
      )
    } else if (downloadState == Download.STATE_COMPLETED) {
      showRemoveDownloadDialog = true
    } else {
      downloadCoordinator.cancelPendingForCollection("auto:$playlistType", allSongs.map { it.id })
    }
  }

  val playList: (Boolean) -> Unit = { shuffled ->
    val target = if (filteredSongs.isNotEmpty()) filteredSongs else songs.orEmpty()
    if (target.isNotEmpty()) {
      val queue =
        ListQueue(
          title = playlist,
          sourceKey = "auto-playlist:$playlistId",
          items = (if (shuffled) target.shuffled() else target).map { it.toMediaItem() },
        )
      if (shuffled) {
        playerConnection?.playShuffledQueue(queue)
      } else {
        playerConnection?.playQueue(queue)
      }
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(bgColor)
        .then(
          if (canRefresh) {
            Modifier.pullToRefresh(
              state = pullRefreshState,
              isRefreshing = isRefreshing,
              onRefresh = viewModel::refresh,
            )
          } else Modifier,
        ),
  ) {
    // Full-bleed Spotify-style atmospheric gradient wash behind header & top songs
    if (!isNothing) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(340.dp)
            .background(
              Brush.verticalGradient(
                0.0f to heroTint.copy(alpha = 0.88f),
                0.52f to heroTint.copy(alpha = 0.34f),
                1.0f to Color.Transparent,
              ),
            ),
      )
    }

    LazyColumn(
      state = listState,
      contentPadding =
        PaddingValues(
          top = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateTopPadding(),
          bottom = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding() + 28.dp,
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      item(key = "spotify_auto_header") {
        SpotifyAutoPlaylistHeader(
          title = playlist,
          playlistType = playlistType,
          songCount = songs?.size ?: 0,
          totalDurationSec = likeLength,
          downloadState = downloadState,
          sortType = sortType,
          sortDescending = sortDescending,
          topArtists = topArtists,
          coverUrl =
            if (playlistType == PlaylistType.LIKE) {
              "https://misc.scdn.co/liked-songs/liked-songs-640.png"
            } else {
              songs?.firstOrNull()?.thumbnailUrl
            },
          selectedArtistFilter = selectedArtistFilter,
          onSelectArtistFilter = { artist ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            selectedArtistFilter = if (selectedArtistFilter == artist) null else artist
          },
          onSortTypeChange = { next ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (sortType == next) onSortDescendingChange(!sortDescending)
            else onSortTypeChange(next)
          },
          onToggleSortDirection = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSortDescendingChange(!sortDescending)
          },
          onPlayClick = { playList(false) },
          autoSongs = songs.orEmpty(),
          onShuffleClick = { playList(true) },
          onDownloadClick = triggerDownloadAll,
          onRemoveAllDownloadsClick = { showRemoveDownloadDialog = true },
          onMoreClick = {
            val openShare = localShareSheet
            if (openShare != null && filteredSongs.isNotEmpty()) {
              openShare(
                echo.music.iad1tya.ui.component.CadenceShareTarget.Playlist(
                  id =
                    when (playlistType) {
                      PlaylistType.LIKE -> "LP_LIKED"
                      PlaylistType.DOWNLOAD -> "LP_DOWNLOADED"
                      PlaylistType.UPLOADED -> "LP_UPLOADED"
                      PlaylistType.EXPORTED -> "LP_EXPORTED"
                      PlaylistType.OTHER -> "LP_OTHER"
                    },
                  title =
                    when (playlistType) {
                      PlaylistType.LIKE -> "Liked Songs"
                      PlaylistType.DOWNLOAD -> "Downloaded"
                      PlaylistType.UPLOADED -> "Uploaded"
                      PlaylistType.EXPORTED -> "Exported"
                      PlaylistType.OTHER -> "Playlist"
                    },
                  subtitle = "${filteredSongs.size} songs",
                  thumbnailUrl = filteredSongs.firstOrNull()?.song?.thumbnailUrl,
                  previewTracks =
                    filteredSongs.take(4).map { s ->
                      echo.music.iad1tya.ui.component.SharePreviewTrack(
                        title = s.song.title,
                        artist = s.artists.joinToString { it.name },
                        thumbnailUrl = s.song.thumbnailUrl,
                      )
                    },
                ),
              )
            } else {
              menuState.show {
                AutoPlaylistMenu(
                  downloadState = downloadState,
                  onQueue = { playerConnection?.addToQueue(filteredSongs.map { it.toMediaItem() }) },
                  onDownload = triggerDownloadAll,
                  onDismiss = menuState::dismiss,
                )
              }
            }
          },
        )
      }

      if (songs != null && songs!!.isEmpty()) {
        item(key = "empty_placeholder") {
          Spacer(Modifier.height(24.dp))
          EmptyPlaceholder(
            icon = if (playlistType == PlaylistType.DOWNLOAD) R.drawable.download else R.drawable.music_note,
            text =
              if (playlistType == PlaylistType.DOWNLOAD) "No downloaded songs yet"
              else stringResource(R.string.playlist_is_empty),
          )
        }
      } else if (filteredSongs.isEmpty() && songs != null) {
        item(key = "filter_empty") {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
          ) {
            Text(
              text = "No matching songs",
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        itemsIndexed(
          items = filteredSongs,
          key = { _, song -> song.id },
          contentType = { _, _ -> "auto_song" },
        ) { index, song ->
          val onCheckedChange: (Boolean) -> Unit = {
            if (it) selection.add(song.id) else selection.remove(song.id)
          }

          val isCurrentActive = song.song.id == mediaMetadata?.id
          SongListItem(
            song = song,
            isActive = isCurrentActive,
            isPlaying = isPlaying,
            showLikedIcon = false,
            showInLibraryIcon = false,
            shape =
              if (isCurrentActive) RoundedCornerShape(10.dp)
              else listItemShape(index, filteredSongs.size),
            onArtistClick = null,
            trailingContent = {
              if (inSelectMode) {
                Checkbox(checked = song.id in selection, onCheckedChange = onCheckedChange)
              } else {
                if (isCurrentActive && playlistType == PlaylistType.LIKE) {
                  Icon(
                    imageVector = androidx.compose.material.icons.Icons.Rounded.CheckCircle,
                    contentDescription = "Liked",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 4.dp).size(20.dp),
                  )
                }
                IconButton(
                  onClick = {
                    menuState.show {
                      SongMenu(
                        originalSong = song,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                      )
                    }
                  },
                ) {
                  Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "More options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            },
            modifier =
              Modifier.fillMaxWidth()
                .combinedClickable(
                  onClick = {
                    if (inSelectMode) {
                      onCheckedChange(song.id !in selection)
                    } else if (song.song.id == mediaMetadata?.id) {
                      playerConnection?.togglePlayPause()
                    } else {
                      playerConnection?.playQueue(
                        ListQueue(
                          title = playlist,
                          sourceKey = "auto-playlist:$playlistId",
                          items = filteredSongs.map { it.toMediaItem() },
                          startIndex = filteredSongs.indexOfFirst { it.id == song.id }.coerceAtLeast(0),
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
                )
                .animateItem(),
          )
        }
      }
    }

    DraggableScrollbar(
      modifier =
        Modifier.padding(
            LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
          )
          .align(Alignment.CenterEnd),
      scrollState = listState,
      headerItems = 1,
    )

    if (canRefresh) {
      echo.music.iad1tya.ui.component.CadencePullToRefreshIndicator(
        isRefreshing = isRefreshing,
        state = pullRefreshState,
        modifier =
          Modifier.align(Alignment.TopCenter)
            .padding(WindowInsets.statusBars.asPaddingValues()),
      )
    }

    // Compact sticky top bar fading smoothly to heroTint when scrolled
    val barBg =
      when {
        isSearching || inSelectMode -> MaterialTheme.colorScheme.surfaceContainerLow
        showCompactTopBarTitle -> (if (isNothing) nothingTokens.canvas else heroTint.copy(alpha = 0.96f))
        else -> Color.Transparent
      }

    TopAppBar(
      title = {
        when {
          inSelectMode ->
            Text(
              text = pluralStringResource(R.plurals.n_song, selection.size, selection.size),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
          isSearching ->
            TextField(
              value = query,
              onValueChange = { query = it },
              placeholder = { Text(text = "Find in $playlist") },
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyLarge,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              colors =
                TextFieldDefaults.colors(
                  focusedContainerColor = Color.Transparent,
                  unfocusedContainerColor = Color.Transparent,
                  focusedIndicatorColor = Color.Transparent,
                  unfocusedIndicatorColor = Color.Transparent,
                ),
              modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
          else ->
            AnimatedVisibility(
              visible = showCompactTopBarTitle,
              enter = fadeIn() + expandVertically(),
              exit = fadeOut() + shrinkVertically(),
            ) {
              Text(
                text = playlist,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
        }
      },
      navigationIcon = {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.padding(start = 8.dp)
              .size(38.dp)
              .clip(CircleShape)
              .background(
                if (isSearching || inSelectMode) Color.Transparent
                else Color.Black.copy(alpha = 0.28f),
              ),
        ) {
          EchoIconButton(
            onClick = {
              when {
                isSearching -> {
                  isSearching = false
                  query = TextFieldValue()
                  focusManager.clearFocus()
                }
                inSelectMode -> onExitSelectionMode()
                else -> navController.navigateUp()
              }
            },
            onLongClick = {
              if (!isSearching && !inSelectMode) navController.backToMain()
            },
          ) {
            Icon(
              painter = painterResource(if (inSelectMode) R.drawable.close else R.drawable.arrow_back),
              contentDescription = "Back",
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      },
      actions = {
        if (inSelectMode) {
          Checkbox(
            checked = selection.size == filteredSongs.size && selection.isNotEmpty(),
            onCheckedChange = {
              if (selection.size == filteredSongs.size) selection.clear()
              else {
                selection.clear()
                selection.addAll(filteredSongs.map { it.id })
              }
            },
          )
          IconButton(
            enabled = selection.isNotEmpty(),
            onClick = {
              menuState.show {
                SelectionSongMenu(
                  songSelection = filteredSongs.filter { it.id in selection },
                  onDismiss = menuState::dismiss,
                  clearAction = onExitSelectionMode,
                )
              }
            },
          ) {
            Icon(imageVector = Icons.Rounded.MoreVert, contentDescription = "More options")
          }
        } else if (isSearching && query.text.isNotEmpty()) {
          IconButton(onClick = { query = TextFieldValue() }) {
            Icon(imageVector = Icons.Rounded.Close, contentDescription = "Clear")
          }
        } else if (!isSearching) {
          val queueTitle by
            (playerConnection?.queueTitle ?: kotlinx.coroutines.flow.flowOf(null))
              .collectAsStateWithLifecycle(initialValue = null)
          val isThisPlaylistPlaying =
            isPlaying && queueTitle.equals(playlist, ignoreCase = true)
          StickyPlaylistPlayButton(
            visible = listState.firstVisibleItemIndex > 0 && filteredSongs.isNotEmpty(),
            isPlaying = isThisPlaylistPlaying,
            onClick = {
              if (isThisPlaylistPlaying) {
                playerConnection?.togglePlayPause()
              } else if (filteredSongs.isNotEmpty()) {
                playerConnection?.playQueue(
                  ListQueue(
                    title = playlist,
                    sourceKey = "auto-playlist:$playlistId",
                    items = filteredSongs.map { it.toMediaItem() },
                  ),
                )
              }
            },
          )
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.padding(end = 8.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable { isSearching = true },
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = "Search in $playlist",
              tint = Color.White,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      },
      colors = TopAppBarDefaults.topAppBarColors(containerColor = barBg),
    )
  }
}

@Composable
private fun SpotifyAutoPlaylistHeader(
  title: String,
  playlistType: PlaylistType,
  songCount: Int,
  totalDurationSec: Int,
  downloadState: Int,
  sortType: SongSortType,
  sortDescending: Boolean,
  topArtists: List<String>,
  coverUrl: String? = null,
  selectedArtistFilter: String?,
  onSelectArtistFilter: (String) -> Unit,
  onSortTypeChange: (SongSortType) -> Unit,
  onToggleSortDirection: () -> Unit,
  onPlayClick: () -> Unit,
  onShuffleClick: () -> Unit,
  onDownloadClick: () -> Unit,
  onRemoveAllDownloadsClick: () -> Unit,
  onMoreClick: () -> Unit,
  autoSongs: List<Song> = emptyList(),
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val primary = MaterialTheme.colorScheme.primary
  val onPrimary = MaterialTheme.colorScheme.onPrimary
  val onSurface = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface
  val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

  val context = LocalContext.current
  val localShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val syncStatus by com.music.echo.spotify.SpotifyTwoWaySyncManager.syncStatus.collectAsStateWithLifecycle()
  LaunchedEffect(playlistType) {
    if (playlistType == PlaylistType.LIKE) {
      com.music.echo.spotify.SpotifyTwoWaySyncManager.flushPendingRetries(context)
    }
  }

  val meta =
    buildString {
      append(formatPlaylistMetaFromSeconds(songCount, totalDurationSec.toLong()))
      if (playlistType == PlaylistType.DOWNLOAD) {
        append(" • Offline")
      }
    }

  Column(modifier = Modifier.fillMaxWidth()) {
    PlaylistHeroHeader(
      title = title,
      metaText = meta,
      coverUrl = coverUrl,
      onPlayClick = onPlayClick,
      onShuffleClick = onShuffleClick,
      playEnabled = songCount > 0,
      leftActions = {
        IconButton(onClick = {}, enabled = songCount > 0) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(22.dp)
                .clip(CircleShape)
                .background(primary),
          ) {
            Icon(
              painter = painterResource(R.drawable.check),
              contentDescription = "In Library",
              tint = Color.Black,
              modifier = Modifier.size(14.dp),
            )
          }
        }
        if (playlistType == PlaylistType.DOWNLOAD) {
          IconButton(
            enabled = songCount > 0,
            onClick = onRemoveAllDownloadsClick,
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Clear downloads",
              tint = onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
          }
        } else {
          val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
          val downloadUtil = echo.music.iad1tya.LocalDownloadUtil.current
          val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
          val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
          val liveJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
          val collectionId = "auto:$playlistType"
          val autoAggregate =
            remember(collectionId, autoSongs, liveDownloads, livePinnedIds, liveJobs) {
              downloadCoordinator.aggregateFor(
                collectionId = collectionId,
                songIds = autoSongs.map { it.id },
                downloads = liveDownloads,
                pinnedIds = livePinnedIds,
              )
            }
          echo.music.iad1tya.ui.component.SmartDownloadButton(
            title = title,
            aggregate = autoAggregate,
            iconSize = 22.dp,
            touchSize = 40.dp,
            idleTint = onSurfaceVariant,
            onStartDownload = {
              downloadCoordinator.enqueueSongs(
                collectionId = collectionId,
                title = title,
                songs = autoSongs,
                artworkUrl = coverUrl,
              )
            },
            onPauseAll = { downloadCoordinator.pauseAll() },
            onResumeAll = { downloadCoordinator.resumeAll() },
            onCancelPending = {
              downloadCoordinator.cancelPendingForCollection(
                collectionId,
                (liveJobs[collectionId]?.songIds.orEmpty() + autoSongs.map { it.id }).distinct(),
              )
            },
            onRetryFailed = {
              downloadCoordinator.retryFailedForCollection(collectionId, autoSongs)
            },
            onConfirmRemoveAll = {
              downloadCoordinator.removeCollectionDownloads(
                collectionId,
                (liveJobs[collectionId]?.songIds.orEmpty() + autoSongs.map { it.id }).distinct(),
              )
            },
          )
        }
        IconButton(
          onClick = onMoreClick,
          enabled = songCount > 0,
        ) {
          Icon(
            painter = painterResource(R.drawable.share),
            contentDescription = stringResource(R.string.share),
            tint = onSurfaceVariant,
            modifier = Modifier.size(21.dp),
          )
        }
      },
    )

    if (songCount > 0 && playlistType != PlaylistType.LIKE) {
      Spacer(Modifier.height(6.dp))

      // Clean Spotify-style pill row: Sort modes + top artist quick filters
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        item(key = "sort_dir") {
          Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
            shape = CircleShape,
            modifier =
              Modifier.heightIn(min = 32.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleSortDirection),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
              Icon(
                imageVector =
                  if (sortDescending) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = "Sort direction",
                tint = onSurface,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }

        val sortOptions =
          listOf(
            SongSortType.CREATE_DATE to "Recent",
            SongSortType.NAME to "Title",
            SongSortType.ARTIST to "Artist",
            SongSortType.PLAY_TIME to "Most played",
          )
        items(items = sortOptions, key = { "sort_${it.first.name}" }) { (type, label) ->
          val selected = sortType == type && selectedArtistFilter == null
          Surface(
            color =
              if (selected) primary
              else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
            shape = CircleShape,
            modifier =
              Modifier.heightIn(min = 32.dp)
                .clip(CircleShape)
                .clickable { onSortTypeChange(type) },
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
              Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) onPrimary else onSurface.copy(alpha = 0.90f),
                maxLines = 1,
              )
            }
          }
        }

        items(items = topArtists, key = { "artist_filter_$it" }) { artist ->
          val selected = selectedArtistFilter == artist
          Surface(
            color =
              if (selected) primary
              else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
            shape = CircleShape,
            modifier =
              Modifier.heightIn(min = 32.dp)
                .clip(CircleShape)
                .clickable { onSelectArtistFilter(artist) },
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            ) {
              Text(
                text = artist,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) onPrimary else onSurface.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

enum class PlaylistType {
  LIKE,
  DOWNLOAD,
  UPLOADED,
  EXPORTED,
  OTHER,
}
