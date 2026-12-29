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
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.SongSortDescendingKey
import echo.music.iad1tya.constants.SongSortType
import echo.music.iad1tya.constants.SongSortTypeKey
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.component.DraggableScrollbar
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.ExpandableText
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.component.SortHeader
import echo.music.iad1tya.ui.menu.CachePlaylistMenu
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
import echo.music.iad1tya.viewmodels.CachePlaylistViewModel
import java.time.LocalDateTime

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CachePlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: CachePlaylistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val haptic = LocalHapticFeedback.current
  val focusManager = LocalFocusManager.current

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val cachedSongs by viewModel.cachedSongs.collectAsStateWithLifecycle()
  val hasLoaded by viewModel.hasLoaded.collectAsStateWithLifecycle()

  val (sortType, onSortTypeChange) =
    rememberEnumPreference(SongSortTypeKey, SongSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(SongSortDescendingKey, true)
  val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)

  val sortedSongs =
    remember(cachedSongs, sortType, sortDescending) {
      val sorted =
        when (sortType) {
          SongSortType.CREATE_DATE ->
            cachedSongs.sortedBy { it.song.dateDownload ?: LocalDateTime.MIN }
          SongSortType.NAME -> cachedSongs.sortedBy { it.song.title }
          SongSortType.ARTIST ->
            cachedSongs.sortedBy { song -> song.artists.joinToString(separator = "") { it.name } }
          SongSortType.PLAY_TIME -> cachedSongs.sortedBy { it.song.totalPlayTime }
        }
      if (sortDescending) sorted.reversed() else sorted
    }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = remember { mutableStateListOf<String>() }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  var isSearching by remember { mutableStateOf(false) }
  var query by remember { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }
  val lazyListState = rememberLazyListState()

  LaunchedEffect(isSearching) {
    if (isSearching) {
      focusRequester.requestFocus()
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

  val filteredSongs =
    remember(sortedSongs, query) {
      if (query.text.isEmpty()) sortedSongs
      else
        sortedSongs.filter { song ->
          song.title.contains(query.text, true) ||
            song.artists.any { it.name.contains(query.text, true) }
        }
    }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.find { it.id == songId } == null) {
        selection.remove(songId)
      }
    }
  }

  Box(
    modifier = Modifier.fillMaxSize(),
  ) {
    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      if (!hasLoaded && filteredSongs.isEmpty() && !isSearching) {
        item(key = "cache_loading") {
          echo.music.iad1tya.ui.component.CadenceListShimmer(
            count = 5,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
          )
        }
      } else if (filteredSongs.isEmpty() && !isSearching) {
        item(key = "empty_placeholder") {
          EmptyPlaceholder(
            icon = R.drawable.music_note,
            text = stringResource(R.string.playlist_is_empty),
            modifier = Modifier.animateItem(),
          )
        }
      }

      if (filteredSongs.isEmpty() && isSearching) {
        item(key = "no_results") {
          EmptyPlaceholder(
            icon = R.drawable.search,
            text = stringResource(R.string.no_results_found),
            modifier = Modifier.animateItem(),
          )
        }
      } else {
        if (filteredSongs.isNotEmpty() && !isSearching) {
          item(key = "playlist_header") {
            CachePlaylistHeader(
              songs = filteredSongs,
              context = context,
              menuState = menuState,
              modifier = Modifier.animateItem(),
            )
          }
        }

        if (filteredSongs.isNotEmpty()) {
          item(key = "sort_header") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(start = 16.dp).animateItem(),
            ) {
              SortHeader(
                sortType = sortType,
                sortDescending = sortDescending,
                onSortTypeChange = onSortTypeChange,
                onSortDescendingChange = onSortDescendingChange,
                sortTypeText = { sortType ->
                  when (sortType) {
                    SongSortType.CREATE_DATE -> R.string.sort_by_create_date
                    SongSortType.NAME -> R.string.sort_by_name
                    SongSortType.ARTIST -> R.string.sort_by_artist
                    SongSortType.PLAY_TIME -> R.string.sort_by_play_time
                  }
                },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        itemsIndexed(filteredSongs, key = { _, song -> song.id }) { index, song ->
          val onCheckedChange: (Boolean) -> Unit = {
            if (it) {
              selection.add(song.id)
            } else {
              selection.remove(song.id)
            }
          }

          SongListItem(
            song = song,
            isActive = song.id == mediaMetadata?.id,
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
                        isFromCache = true,
                      )
                    }
                  },
                ) {
                  Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
                }
              }
            },
            modifier =
              Modifier.fillMaxWidth()
                .animateItem()
                .combinedClickable(
                  onClick = {
                    if (inSelectMode) {
                      onCheckedChange(song.id !in selection)
                    } else if (song.id == mediaMetadata?.id) {
                      playerConnection.togglePlayPause()
                    } else {
                      playerConnection.playQueue(
                        ListQueue(
                          title = "Cache Songs",
                          items = sortedSongs.map { it.toMediaItem() },
                          startIndex = sortedSongs.indexOfFirst { it.id == song.id }.coerceAtLeast(0),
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

        item(key = "bottom_spacer") { Spacer(Modifier.height(12.dp)) }
      }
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
            Text(
              stringResource(R.string.cached_playlist),
              style = MaterialTheme.typography.titleLarge,
            )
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
          val cacheScrolled = lazyListState.firstVisibleItemIndex > 0
          val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
          val isThisPlaylistPlaying =
            isPlaying && queueTitle.equals("Cached", ignoreCase = true)
          StickyPlaylistPlayButton(
            visible = cacheScrolled && filteredSongs.isNotEmpty(),
            isPlaying = isThisPlaylistPlaying,
            onClick = {
              if (isThisPlaylistPlaying) {
                playerConnection.togglePlayPause()
              } else if (filteredSongs.isNotEmpty()) {
                playerConnection.playQueue(
                  ListQueue(
                    title = "Cached",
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
        if (!isSearching && !inSelectMode && lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset <= 140) {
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
private fun CachePlaylistHeader(
  songs: List<Song>,
  context: android.content.Context,
  menuState: echo.music.iad1tya.ui.component.MenuState,
  modifier: Modifier = Modifier,
) {
  val playerConnection = LocalPlayerConnection.current ?: return
  val cacheLength = remember(songs) { songs.fastSumBy { it.song.duration ?: 0 } }

  val cacheStats = buildString {
    append(pluralStringResource(R.plurals.n_song, songs.size, songs.size))
    if (cacheLength > 0) {
      append(" • ")
      append(formatDurationCompact(cacheLength * 1000L))
    }
  }

  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val triggerDownload: () -> Unit = {
    downloadCoordinator.enqueueSongs(
      collectionId = "cache_playlist",
      title = context.getString(R.string.cached_playlist),
      songs = songs,
      artworkUrl = songs.firstOrNull()?.thumbnailUrl,
    )
  }

  PlaylistHeroHeader(
    title = stringResource(R.string.cached_playlist),
    metaText = cacheStats,
    coverUrl = songs.firstOrNull()?.thumbnailUrl,
    onPlayClick = {
      playerConnection.playQueue(
        ListQueue(
          title = context.getString(R.string.cached_playlist),
          items = songs.map { it.toMediaItem() },
        ),
      )
    },
    onShuffleClick = {
      playerConnection.playShuffledQueue(
        ListQueue(
          title = context.getString(R.string.cached_playlist),
          items = songs.shuffled().map { it.toMediaItem() },
        ),
      )
    },
    leftActions = {
      IconButton(
        onClick = {},
        enabled = false,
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
      val downloadUtil = echo.music.iad1tya.LocalDownloadUtil.current
      val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
      val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
      val liveJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
      val collectionId = "cache_playlist"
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
        title = stringResource(R.string.cached_playlist),
        aggregate = downloadAggregate,
        iconSize = 22.dp,
        touchSize = 40.dp,
        idleTint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
        onStartDownload = {
          downloadCoordinator.enqueueSongs(
            collectionId = collectionId,
            title = context.getString(R.string.cached_playlist),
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
            CachePlaylistMenu(
              downloadState = Download.STATE_STOPPED,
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
