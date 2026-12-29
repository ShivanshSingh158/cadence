package echo.music.iad1tya.ui.screens.playlist

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.MyTopFilter
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.DraggableScrollbar
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.ExpandableText
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.component.SortHeader
import echo.music.iad1tya.ui.menu.SelectionSongMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.menu.TopPlaylistMenu
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.makeTimeString
import echo.music.iad1tya.viewmodels.BottomPlaylistViewModel

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BottomPlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: BottomPlaylistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val focusManager = LocalFocusManager.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val maxSize = viewModel.bottom

  val songs by viewModel.bottomSongs.collectAsStateWithLifecycle(null)
  val mutableSongs = remember { mutableStateListOf<Song>() }

  val likeLength = remember(songs) { songs?.fastSumBy { it.song.duration } ?: 0 }

  var isSearching by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(isSearching) {
    if (isSearching) {
      focusRequester.requestFocus()
    }
  }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = remember { mutableStateListOf<String>() }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  val filteredSongs =
    remember(songs, query) {
      if (query.text.isEmpty()) songs ?: emptyList()
      else
        songs?.filter { song ->
          song.title.contains(query.text, true) ||
            song.artists.any { it.name.contains(query.text, true) }
        } ?: emptyList()
    }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.find { it.id == songId } == null) {
        selection.remove(songId)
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

  val sortType by viewModel.bottomPeriod.collectAsStateWithLifecycle()
  val name = stringResource(R.string.my_bottom) + " $maxSize"

  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  LaunchedEffect(songs) {
    mutableSongs.apply {
      clear()
      songs?.let { addAll(it) }
    }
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
          text = stringResource(R.string.remove_download_playlist_confirm, name),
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
            downloadCoordinator.removeCollectionDownloads("bottom_playlist", songs!!.map { it.song.id })
          },
        ) {
          Text(text = stringResource(android.R.string.ok))
        }
      },
    )
  }

  val state = rememberLazyListState()

  Box(
    modifier = Modifier.fillMaxSize(),
  ) {
    LazyColumn(
      state = state,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      if (songs != null) {
        if (songs!!.isEmpty()) {
          item(key = "empty_placeholder") {
            EmptyPlaceholder(
              icon = R.drawable.music_note,
              text = stringResource(R.string.playlist_is_empty),
            )
          }
        } else {
          if (!isSearching) {
            item(key = "playlist_header") {
              BottomPlaylistHeader(
                name = name,
                songs = songs!!,
                likeLength = likeLength,
                downloadState = downloadState,
                onShowRemoveDownloadDialog = { showRemoveDownloadDialog = true },
                menuState = menuState,
                modifier = Modifier.animateItem(),
              )
            }
          }

          item(key = "songs_header") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
            ) {
              SortHeader(
                sortType = sortType,
                sortDescending = false,
                onSortTypeChange = { viewModel.bottomPeriod.value = it },
                onSortDescendingChange = {},
                sortTypeText = { sortType ->
                  when (sortType) {
                    MyTopFilter.ALL_TIME -> R.string.all_time
                    MyTopFilter.DAY -> R.string.past_24_hours
                    MyTopFilter.WEEK -> R.string.past_week
                    MyTopFilter.MONTH -> R.string.past_month
                    MyTopFilter.YEAR -> R.string.past_year
                  }
                },
                modifier = Modifier.weight(1f),
                showDescending = false,
              )
            }
          }
        }
      }

      if (filteredSongs.isNotEmpty()) {
        itemsIndexed(
          items = filteredSongs,
          key = { _, song -> song.id },
        ) { index, song ->
          val onCheckedChange: (Boolean) -> Unit = {
            if (it) {
              selection.add(song.id)
            } else {
              selection.remove(song.id)
            }
          }

          SongListItem(
            song = song,
            isActive = song.song.id == mediaMetadata?.id,
            isPlaying = isPlaying,
            showInLibraryIcon = true,
            shape = listItemShape(index, filteredSongs.size),
            onArtistClick = null,
            trailingContent = {
              if (inSelectMode) {
                Checkbox(checked = song.id in selection, onCheckedChange = onCheckedChange)
              } else {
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
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = null,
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
                      playerConnection.togglePlayPause()
                    } else {
                      playerConnection.playQueue(
                        ListQueue(
                          title = name,
                          items = songs!!.map { it.toMediaItem() },
                          startIndex = songs!!.indexOfFirst { it.id == song.id },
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
      item(key = "bottom_spacer") { Spacer(Modifier.height(35.dp)) }
    }

    DraggableScrollbar(
      modifier =
        Modifier.padding(
            LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
          )
          .align(Alignment.CenterEnd),
      scrollState = state,
      headerItems = 2,
    )

    TopAppBar(
      title = {
        when {
          inSelectMode -> {
            Text(
              text = pluralStringResource(R.plurals.n_song, selection.size, selection.size),
              style = MaterialTheme.typography.titleLarge,
            )
          }
          isSearching -> {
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
          }
          else -> {
            Text(text = name)
          }
        }
      },
      navigationIcon = {
        IconButton(
          onClick = {
            when {
              isSearching -> {
                isSearching = false
                query = TextFieldValue()
                focusManager.clearFocus()
              }
              inSelectMode -> {
                onExitSelectionMode()
              }
              else -> {
                navController.navigateUp()
              }
            }
          },
          onLongClick = {
            if (!isSearching && !inSelectMode) {
              navController.backToMain()
            }
          },
        ) {
          Icon(
            painter =
              painterResource(if (inSelectMode) R.drawable.close else R.drawable.arrow_back),
            contentDescription = null,
          )
        }
      },
      actions = {
        if (inSelectMode) {
          Checkbox(
            checked = selection.size == filteredSongs.size && selection.isNotEmpty(),
            onCheckedChange = {
              if (selection.size == filteredSongs.size) {
                selection.clear()
              } else {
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
            Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
          }
        } else if (!isSearching) {
          val bottomScrolled = state.firstVisibleItemIndex > 0
          val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
          val isThisPlaylistPlaying =
            isPlaying && queueTitle.equals(name, ignoreCase = true)
          StickyPlaylistPlayButton(
            visible = bottomScrolled && filteredSongs.isNotEmpty(),
            isPlaying = isThisPlaylistPlaying,
            onClick = {
              if (isThisPlaylistPlaying) {
                playerConnection.togglePlayPause()
              } else if (filteredSongs.isNotEmpty()) {
                playerConnection.playQueue(
                  ListQueue(
                    title = name,
                    items = filteredSongs.map { it.toMediaItem() },
                  ),
                )
              }
            },
          )
          IconButton(
            onClick = { isSearching = true },
            modifier =
              Modifier.background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
                CircleShape,
              ),
          ) {
            Icon(painter = painterResource(R.drawable.search), contentDescription = null)
          }
        }
      },
      colors =
        if (!isSearching && !inSelectMode && state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset <= 140) {
          androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
          )
        } else {
          val tint = rememberPlaylistTopBarTint(filteredSongs.firstOrNull()?.thumbnailUrl)
          androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = tint?.copy(alpha = 0.90f) ?: MaterialTheme.colorScheme.surface,
          )
        },
    )
  }
}

@Composable
private fun BottomPlaylistHeader(
  name: String,
  songs: List<Song>,
  likeLength: Int,
  downloadState: Int,
  onShowRemoveDownloadDialog: () -> Unit,
  menuState: echo.music.iad1tya.ui.component.MenuState,
  modifier: Modifier = Modifier,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val playerConnection = LocalPlayerConnection.current ?: return
  val context = LocalContext.current
  val downloadUtil = LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current

  val bottomStats = buildString {
    append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
    if (likeLength > 0) {
      append(" • ")
      append(formatDurationCompact(likeLength * 1000L))
    }
  }

  val triggerDownload: () -> Unit = {
    val downloads = downloadUtil.downloads.value
    val missingSongs = songs.filter { song -> !DownloadUtil.hasDownload(song.id, downloads) }
    if (missingSongs.isNotEmpty()) {
      downloadCoordinator.enqueueTracks(missingSongs)
    } else if (downloadState == Download.STATE_COMPLETED) {
      onShowRemoveDownloadDialog()
    } else {
      downloadCoordinator.removeCollectionDownloads("bottom_playlist", songs.map { it.id })
    }
  }

  PlaylistHeroHeader(
    title = name,
    metaText = bottomStats,
    coverUrl = songs.firstOrNull()?.thumbnailUrl,
    onPlayClick = {
      playerConnection.playQueue(
        ListQueue(
          title = name,
          items = songs.map { it.toMediaItem() },
        ),
      )
    },
    onShuffleClick = {
      playerConnection.playShuffledQueue(
        ListQueue(
          title = name,
          items = songs.shuffled().map { it.toMediaItem() },
        ),
      )
    },
    leftActions = {
      IconButton(onClick = {}) {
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
      val downloadUtil = LocalDownloadUtil.current
      val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
      val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
      val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
      val liveJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
      val collectionId = "auto_bottom"
      val downloadAggregate =
        remember(collectionId, songs, liveDownloads, livePinnedIds, liveJobs) {
          downloadCoordinator.aggregateFor(
            collectionId = collectionId,
            songIds = songs.map { it.id },
            downloads = liveDownloads,
            pinnedIds = livePinnedIds,
          )
        }
      echo.music.iad1tya.ui.component.SmartDownloadButton(
        title = name,
        aggregate = downloadAggregate,
        iconSize = 22.dp,
        touchSize = 40.dp,
        idleTint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
        onStartDownload = {
          downloadCoordinator.enqueueSongs(
            collectionId = collectionId,
            title = name,
            songs = songs,
            artworkUrl = songs.firstOrNull()?.thumbnailUrl,
          )
        },
        onPauseAll = { downloadCoordinator.pauseAll() },
        onResumeAll = { downloadCoordinator.resumeAll() },
        onCancelPending = {
          downloadCoordinator.cancelPendingForCollection(
            collectionId = collectionId,
            songIds = liveJobs[collectionId]?.songIds ?: songs.map { it.id },
          )
        },
        onRetryFailed = { downloadCoordinator.retryFailedForCollection(collectionId, songs) },
        onConfirmRemoveAll = {
          downloadCoordinator.removeCollectionDownloads(
            collectionId = collectionId,
            songIds = liveJobs[collectionId]?.songIds ?: songs.map { it.id },
          )
        },
      )
      IconButton(
        onClick = {
          menuState.show {
            TopPlaylistMenu(
              downloadState = downloadState,
              onQueue = { playerConnection.addToQueue(songs.map { it.toMediaItem() }) },
              onDownload = triggerDownload,
              onDismiss = { menuState.dismiss() },
            )
          }
        },
      ) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = stringResource(R.string.more_options),
          tint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
          modifier = Modifier.size(22.dp),
        )
      }
    },
    modifier = modifier,
  )
}
