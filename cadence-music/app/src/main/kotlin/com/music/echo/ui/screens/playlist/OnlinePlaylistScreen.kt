package echo.music.iad1tya.ui.screens.playlist

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import echo.music.iad1tya.extensions.toMediaItem
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEachReversed
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AppBarHeight
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.PodcastHidePlayedKey
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.db.entities.PlaylistSongMap
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.DownloadUtil
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.playback.queues.YouTubePlaylistQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.ChipsRow
import echo.music.iad1tya.ui.component.EpisodeDetails
import echo.music.iad1tya.ui.component.HeartBurstIcon
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.NavigationTitle
import echo.music.iad1tya.ui.component.OnlineBlur
import echo.music.iad1tya.ui.component.YouTubeGridItem
import echo.music.iad1tya.ui.component.YouTubeListItem
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSelectionSongMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.ui.utils.safeNavigate
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.OnlinePlaylistViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(
  ExperimentalMaterial3Api::class,
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun OnlinePlaylistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: OnlinePlaylistViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val coroutineScope = rememberCoroutineScope()

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val playlist by viewModel.playlist.collectAsStateWithLifecycle()
  val songs by viewModel.playlistSongs.collectAsStateWithLifecycle()
  val dbPlaylist by viewModel.dbPlaylist.collectAsStateWithLifecycle()
  val relatedItems by viewModel.relatedItems.collectAsStateWithLifecycle()
  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
  val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
  val error by viewModel.error.collectAsStateWithLifecycle()

  // Dedicated Spotify-style UI for Podcast shows (keeps music playlists unchanged)
  val podcastContext = LocalContext.current
  val liveKnownShowTypes by
    remember {
      echo.music.iad1tya.utils.PodcastShowStore.currentInstance()?.knownShowTypeIds
        ?: kotlinx.coroutines.flow.flowOf(emptySet())
    }.collectAsStateWithLifecycle(initialValue = emptySet())
  val liveFollowedKeys by
    echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
  val activePodcast =
    playlist?.takeIf { pl ->
      val canonical = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(pl.id)
      pl.id != "RDPN" &&
        pl.id != "SE" &&
        (pl.isPodcast ||
          pl.id in liveKnownShowTypes ||
          canonical in liveKnownShowTypes ||
          canonical in liveFollowedKeys ||
          com.music.innertube.pages.PodcastPage.isShowBrowseId(pl.id))
    }
  if (activePodcast != null) {
    echo.music.iad1tya.ui.screens.podcast.PodcastShowScreen(
      navController = navController,
      viewModel = viewModel,
      playlist = activePodcast,
    )
    return
  }

  val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)

  val lazyListState = rememberLazyListState()
  val snackbarHostState = remember { SnackbarHostState() }

  var isSearching by rememberSaveable { mutableStateOf(false) }
  // Podcast shows list the newest episode first; oldest first needs every episode loaded.
  var oldestFirst by rememberSaveable { mutableStateOf(false) }
  val isPlaylistLoaded = playlist != null
  LaunchedEffect(oldestFirst, isPlaylistLoaded) {
    if (oldestFirst && isPlaylistLoaded) viewModel.loadAllSongs()
  }
  val (hidePlayed, onHidePlayedChange) = rememberPreference(PodcastHidePlayedKey, false)
  val episodeProgress by PodcastProgress.entries.collectAsStateWithLifecycle()

  // Beyond the songs loaded up front, load the next page when the list is
  // scrolled close to its end instead of fetching the whole playlist.
  // Search covers the whole playlist, not only the pages loaded so far.
  LaunchedEffect(lazyListState, isSearching) {
    if (isSearching) {
      viewModel.loadAllSongs()
      return@LaunchedEffect
    }
    snapshotFlow {
      val info = lazyListState.layoutInfo
      val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
      // The song count is part of the key so a page that still leaves the list
      // short triggers the next one. The total item count is not: it changes
      // with the loading row, so a failed page would be requested again and again.
      (info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - LOAD_MORE_THRESHOLD) to
        songs.size
    }
      .distinctUntilChanged()
      .collect { (nearEnd, _) -> if (nearEnd) viewModel.loadMoreSongs() }
  }
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
  val context = LocalContext.current

  var downloadState by remember { mutableIntStateOf(Download.STATE_STOPPED) }

  LaunchedEffect(songs) {
    if (songs.isNullOrEmpty()) {
      downloadState = Download.STATE_STOPPED
      return@LaunchedEffect
    }
    downloadUtil.downloads.collect { downloads ->
      downloadState = DownloadUtil.computeDownloadState(songs.map { it.id }, downloads)
    }
  }

  val filteredSongs =
    remember(songs, query, oldestFirst, hidePlayed, episodeProgress, playlist) {
      val listed =
        if (hidePlayed && playlist?.isPodcast == true) {
          songs.filterNot { episodeProgress[it.id]?.finished == true }
        } else {
          songs
        }
      val ordered = if (oldestFirst) listed.asReversed() else listed
      if (query.text.isEmpty()) ordered.mapIndexed { i, s -> i to s }
      else
        ordered
          .mapIndexed { i, s -> i to s }
          .filter {
            it.second.title.contains(query.text, true) ||
              it.second.artists.fastAny { a -> a.name.contains(query.text, true) }
          }
    }

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = remember { mutableStateListOf<String>() }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearching) { if (isSearching) focusRequester.requestFocus() }

  LaunchedEffect(filteredSongs) {
    selection.fastForEachReversed { songId ->
      if (filteredSongs.find { it.second.id == songId } == null) {
        selection.remove(songId)
      }
    }
  }

  val transparentAppBar by remember {
    derivedStateOf {
      lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 150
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

  Box(Modifier.fillMaxSize()) {
    LazyColumn(
      state = lazyListState,
      contentPadding =
        LocalPlayerAwareWindowInsets.current.union(WindowInsets.ime).asPaddingValues(),
    ) {
      if (playlist == null || songs.isEmpty()) {
        if (isLoading) {
          item(key = "loading_placeholder", contentType = "loading") {
            echo.music.iad1tya.ui.component.CadenceDetailHeroSkeleton(
              showDownloadButton = true,
              trackCount = 7,
              modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            )
          }
        } else if (!error.isNullOrBlank()) {
          item(key = "playlist_error", contentType = "error") {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 32.dp, vertical = 96.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.error),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(42.dp),
              )
              Text(
                text = "Couldn't load playlist",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = error.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
              Button(
                onClick = { viewModel.retry() },
                shape = CircleShape,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
              ) {
                Text(text = stringResource(R.string.retry), fontWeight = FontWeight.SemiBold)
              }
            }
          }
        } else {
          item(key = "playlist_empty", contentType = "empty") {
            echo.music.iad1tya.ui.component.EmptyPlaceholder(
              icon = R.drawable.playlist_play,
              text = stringResource(R.string.playlist_is_empty),
              modifier = Modifier.fillMaxWidth().padding(vertical = 96.dp),
            )
          }
        }
      } else {
        playlist?.let { playlist ->
          if (!isSearching) {
            item(key = "playlist_header", contentType = "header") {
              val listedSongsMemo = remember(filteredSongs) { filteredSongs.map { it.second } }
              OnlinePlaylistHeader(
                playlist = playlist,
                songs = songs,
                dbPlaylist = dbPlaylist,
                downloadState = downloadState,
                navController = navController,
                coroutineScope = coroutineScope,
                continuation = viewModel.continuation,
                loadAllSongs = viewModel::loadAllSongs,
                listedSongs = listedSongsMemo,
                oldestFirst = oldestFirst,
              )
            }
            if (playlist.isPodcast) {
              item(key = "podcast_order") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  ChipsRow(
                    chips =
                      listOf(
                        false to stringResource(R.string.sort_newest),
                        true to stringResource(R.string.sort_oldest),
                      ),
                    currentValue = oldestFirst,
                    onValueUpdate = { oldestFirst = it },
                    modifier = Modifier.weight(1f),
                  )
                  FilterChip(
                    selected = hidePlayed,
                    onClick = { onHidePlayedChange(!hidePlayed) },
                    label = { Text(stringResource(R.string.hide_played)) },
                    modifier = Modifier.padding(end = 12.dp),
                  )
                }
              }
            }
          }

          itemsIndexed(
            items = filteredSongs,
            key = { _, pair -> "${pair.first}_${pair.second.id}" },
            contentType = { _, _ -> "song" },
          ) { index, (_, songItem) ->
            val onCheckedChange: (Boolean) -> Unit = {
              if (it) {
                selection.add(songItem.id)
              } else {
                selection.remove(songItem.id)
              }
            }

            YouTubeListItem(
              item = songItem,
              albumIndex = if (MaterialTheme.isNothingTheme && !isSearching) index + 1 else null,
              isActive = mediaMetadata?.id == songItem.id,
              isPlaying = isPlaying,
              isSelected = inSelectMode && songItem.id in selection,
              shape = listItemShape(index, filteredSongs.size),
              onArtistClick = null,
              modifier =
                Modifier.combinedClickable(
                    enabled = !hideExplicit || !songItem.explicit,
                    onClick = {
                      if (inSelectMode) {
                        onCheckedChange(songItem.id !in selection)
                      } else if (songItem.id == mediaMetadata?.id) {
                        playerConnection.togglePlayPause()
                      } else {
                        // What follows an episode is the next one out, so a show queues
                        // forward in time however the list is sorted. Further pages are
                        // older episodes, which do not follow on then.
                        val newestFirst = playlist.isPodcast && !oldestFirst
                        val listed = filteredSongs.map { it.second }
                        playerConnection.playQueue(
                          YouTubePlaylistQueue(
                            playlistId = playlist.id,
                            playlistTitle = playlist.title,
                            initialSongs = if (newestFirst) listed.asReversed() else listed,
                            initialContinuation =
                              if (oldestFirst || playlist.isPodcast) null
                              else viewModel.continuation,
                            startIndex = if (newestFirst) listed.lastIndex - index else index,
                            playbackContext =
                              echo.music.iad1tya.playback.queues.PlaybackContext(
                                type =
                                  if (playlist.isPodcast)
                                    echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
                                  else
                                    echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PLAYLIST_YT,
                                id = playlist.id,
                                title = playlist.title,
                                subtitle = if (playlist.isPodcast) "Podcast" else "Playlist • YT Music",
                                thumbnailUrl = playlist.thumbnail,
                              ),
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
              trailingContent = {
                if (inSelectMode) {
                  Checkbox(checked = songItem.id in selection, onCheckedChange = onCheckedChange)
                } else {
                  if (songItem.isPodcastEpisode && songItem.description != null) {
                    IconButton(
                      onClick = { menuState.show { EpisodeDetails(songItem, menuState::dismiss) } },
                    ) {
                      Icon(
                        painterResource(R.drawable.info),
                        stringResource(R.string.episode_details),
                      )
                    }
                  }
                  IconButton(
                    onClick = {
                      menuState.show {
                        YouTubeSongMenu(songItem, navController, menuState::dismiss)
                      }
                    },
                  ) {
                    Icon(painterResource(R.drawable.more_vert), null)
                  }
                }
              },
            )
          }

          if (isLoadingMore) {
            item(key = "loading_more") {
              Box(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center,
              ) {
                echo.music.iad1tya.ui.component.CadenceSoundwaveLoader(
                  barCount = 5,
                  maxBarHeight = 24.dp,
                )
              }
            }
          }

          if (!isSearching && (isLoading || relatedItems.isNotEmpty())) {
            item(key = "related_playlists_section") {
              val relatedCards =
                remember(relatedItems) {
                  relatedItems
                    .filterIsInstance<PlaylistItem>()
                    .take(6)
                    .map { pl ->
                      RelatedPlaylistCardData(
                        id = pl.id,
                        title = pl.title,
                        subtitle = pl.author?.name,
                        coverUrl = pl.thumbnail,
                      )
                    }
                }
              RelatedPlaylistsSection(
                items = relatedCards,
                isLoading = isLoading && relatedCards.isEmpty(),
                onItemClick = { card -> navController.safeNavigate("online_playlist/${card.id}") },
                modifier = Modifier.animateItem(),
              )
            }
          }

          item(key = "bottom_spacer") { Spacer(Modifier.height(12.dp)) }
        }
      }
    }

    TopAppBar(
      title = {
        if (inSelectMode) {
          Text(
            text = pluralStringResource(R.plurals.n_song, selection.size, selection.size),
            style = MaterialTheme.typography.titleLarge,
          )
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
        } else {
          AnimatedContent(
            targetState = !transparentAppBar,
            transitionSpec = { fadeIn().togetherWith(fadeOut()) },
            label = "TopAppBarTitle",
          ) { show ->
            if (show) {
              Text(playlist?.title ?: "")
            }
          }
        }
      },
      navigationIcon = {
        IconButton(
          modifier = Modifier.playlistTopBarIconPill(if (transparentAppBar) 0f else 1f),
          onClick = {
            if (isSearching) {
              isSearching = false
              query = TextFieldValue()
            } else if (inSelectMode) {
              onExitSelectionMode()
            } else {
              navController.navigateUp()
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
                selection.addAll(filteredSongs.map { it.second.id })
              }
            },
          )
          IconButton(
            enabled = selection.isNotEmpty(),
            onClick = {
              menuState.show {
                YouTubeSelectionSongMenu(
                  songSelection =
                    filteredSongs.filter { it.second.id in selection }.map { it.second },
                  onDismiss = menuState::dismiss,
                  clearAction = onExitSelectionMode,
                )
              }
            },
          ) {
            Icon(painter = painterResource(R.drawable.more_vert), contentDescription = null)
          }
        } else if (!isSearching) {
          val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
          val playlistTitle = playlist?.title
          val isThisPlaylistPlaying =
            isPlaying &&
              !playlistTitle.isNullOrBlank() &&
              queueTitle.equals(playlistTitle, ignoreCase = true)
          StickyPlaylistPlayButton(
            visible = lazyListState.firstVisibleItemIndex > 0 && filteredSongs.isNotEmpty(),
            isPlaying = isThisPlaylistPlaying,
            onClick = {
              if (isThisPlaylistPlaying) {
                playerConnection.togglePlayPause()
              } else if (filteredSongs.isNotEmpty()) {
                playerConnection.playQueue(
                  echo.music.iad1tya.playback.queues.ListQueue(
                    title = playlist?.title ?: "Playlist",
                    sourceKey = playlist?.id?.let { "yt-playlist:$it" },
                    items = filteredSongs.map { it.second.toMediaMetadata().toMediaItem() },
                    playbackContext =
                      playlist?.let { pl ->
                        echo.music.iad1tya.playback.queues.PlaybackContext(
                          type =
                            if (pl.isPodcast)
                              echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
                            else
                              echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PLAYLIST_YT,
                          id = pl.id,
                          title = pl.title,
                          subtitle = if (pl.isPodcast) "Podcast" else "Playlist • YT Music",
                          thumbnailUrl = pl.thumbnail,
                        )
                      },
                  ),
                )
              }
            },
          )
          IconButton(
            onClick = { isSearching = true },
            modifier = Modifier.playlistTopBarIconPill(if (transparentAppBar) 0f else 1f),
          ) {
            Icon(painter = painterResource(R.drawable.search), contentDescription = null)
          }
        }
      },
      colors =
        if (transparentAppBar && !isSearching && !inSelectMode) {
          androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
          )
        } else {
          val tint = rememberPlaylistTopBarTint(playlist?.thumbnail)
          androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor =
              tint?.copy(alpha = 0.90f)
                ?: androidx.compose.material3.MaterialTheme.colorScheme.surface,
          )
        },
    )

    SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnlinePlaylistHeader(
  playlist: PlaylistItem,
  songs: List<SongItem>,
  dbPlaylist: Playlist?,
  downloadState: Int,
  navController: NavController,
  coroutineScope: CoroutineScope,
  continuation: String?,
  loadAllSongs: suspend () -> List<SongItem>,
  listedSongs: List<SongItem>,
  oldestFirst: Boolean,
  modifier: Modifier = Modifier,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val context = LocalContext.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val database = LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val menuState = LocalMenuState.current
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val hasExplicitContent = remember(songs) { songs.any { it.explicit } }

  val density = LocalDensity.current
  val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
  val headerOffset = with(density) { -(systemBarsTopPadding + AppBarHeight).roundToPx() }

  Box(modifier = modifier.fillMaxWidth()) {
    OnlineBlur(
      thumbnailUrl = playlist.thumbnail,
      modifier = Modifier.matchParentSize().offset { IntOffset(0, headerOffset) },
    )

    Column(
      modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
      horizontalAlignment = Alignment.Start,
    ) {
      Spacer(Modifier.height(10.dp))

      val coverShape = RoundedCornerShape(8.dp)
      val coverSize = if (echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current > 600.dp) 256.dp else 212.dp
      Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(coverSize)
              .clip(coverShape)
              .background(
                if (isNothing) nothingTokens.surface1
                else MaterialTheme.colorScheme.surfaceContainer,
              )
              .then(
                if (isNothing) {
                  Modifier.border(1.dp, nothingTokens.border, coverShape)
                } else {
                  Modifier.border(0.75.dp, Color.White.copy(alpha = 0.08f), coverShape)
                },
              ),
        ) {
          Icon(
            painter = painterResource(R.drawable.music_note),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(48.dp),
          )
          if (!playlist.thumbnail.isNullOrBlank()) {
            AsyncImage(
              model = ImageRequest.Builder(LocalContext.current).data(playlist.thumbnail).build(),
              contentDescription = playlist.title,
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
            )
          }
        }
      }

      Spacer(Modifier.height(18.dp))

      Text(
        text = if (isNothing) playlist.title.uppercase() else playlist.title,
        style =
          if (isNothing) NothingTextStyles.screenTitle
          else MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        maxLines = 2,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        color = if (isNothing) nothingTokens.textPrimary else echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      )

      Spacer(Modifier.height(6.dp))

      val totalDuration = songs.sumOf { it.duration ?: 0 }.toLong()
      val countAndDurationText =
        formatPlaylistMetaFromSeconds(
          songCount = songs.size,
          totalDurationSeconds = totalDuration,
          isEpisodes = playlist.isPodcast,
        )
      val featuredArtists =
        remember(songs, playlist.author) {
          val fromSongs =
            songs
              .flatMap { it.artists }
              .filter { it.name.isNotBlank() }
              .groupingBy { it.name.trim() }
              .eachCount()
              .entries
              .sortedByDescending { it.value }
              .take(3)
              .map { entry ->
                val matchedId =
                  songs.flatMap { it.artists }.firstOrNull { it.name.trim() == entry.key }?.id
                PlaylistArtistLink(name = entry.key, ytId = matchedId)
              }
          if (fromSongs.isNotEmpty()) fromSongs
          else playlist.author?.name?.takeIf { it.isNotBlank() }?.let {
            listOf(PlaylistArtistLink(name = it, ytId = playlist.author?.id))
          }.orEmpty()
        }

      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (!playlist.isPodcast && featuredArtists.isNotEmpty()) {
          ClickablePlaylistArtistsText(
            artists = featuredArtists,
            color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
            underline = true,
            naturalList = true,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            onArtistClick = { artist ->
              val id = artist.ytId
              if (!id.isNullOrBlank()) {
                navController.safeNavigate("artist/$id")
              }
            },
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (hasExplicitContent) {
            echo.music.iad1tya.ui.component.Icon.Explicit(
              tint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            )
          }
          Text(
            text = if (isNothing) countAndDurationText.uppercase() else countAndDurationText,
            style =
              if (isNothing) NothingTextStyles.monoIndex
              else MaterialTheme.typography.bodyMedium,
            color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(Modifier.height(12.dp))

      // Single sleek Spotify-style action row (Save, Download, Share, More | Shuffle, Play)
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          // Save / Follow button (animated tick + 1.8s white card feedback)
          val isSaved = dbPlaylist?.playlist?.bookmarkedAt != null
          val rootSnackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
          var saveInFlight by remember { mutableStateOf(false) }
          echo.music.iad1tya.ui.component.SaveToggleButton(
            saved = isSaved,
            iconSize = 24.dp,
            touchSize = 40.dp,
            unsavedTint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            onClick = {
              if (saveInFlight) return@SaveToggleButton
              saveInFlight = true
              val willSave = !isSaved
              val targetDbId = dbPlaylist?.id
              val targetBrowseId = playlist.id
              if (playlist.isPodcast && targetBrowseId.isNotBlank()) {
                coroutineScope.launch(Dispatchers.IO) {
                  try {
                    echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
                      context = context,
                      database = database,
                      targetId = targetBrowseId,
                      follow = willSave,
                      displayName = playlist.title,
                      thumbnailUrl = playlist.thumbnail,
                      linkedChannelId = playlist.author?.id,
                    )
                  } finally {
                    saveInFlight = false
                  }
                }
                echo.music.iad1tya.ui.component.showLibraryFeedback(
                  message = if (willSave) "Following show" else "Unfollowed show",
                  snackbarHostState = rootSnackbarHostState,
                  scope = coroutineScope,
                  context = context,
                )
                return@SaveToggleButton
              }
              if (targetBrowseId.isNotBlank() && !playlist.isPodcast) {
                echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                  context = context,
                  kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_PLAYLIST,
                  targetId = targetBrowseId,
                  desiredSaved = willSave,
                )
              }
              if (willSave && !targetDbId.isNullOrBlank()) {
                echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
                  context = context,
                  key = "playlist:$targetDbId",
                )
              } else if (!willSave && !targetDbId.isNullOrBlank()) {
                echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
                  context = context,
                  key = "playlist:$targetDbId",
                )
              }
              coroutineScope.launch(Dispatchers.IO) {
                try {
                  if (dbPlaylist != null) {
                    database.withTransaction {
                      val currentPlaylist = dbPlaylist.playlist
                      update(currentPlaylist, playlist)
                      update(currentPlaylist.toggleLike())
                    }
                  } else {
                    val allSongs = loadAllSongs()
                    database.withTransaction {
                      val playlistEntity =
                        PlaylistEntity(
                            name = playlist.title,
                            browseId = playlist.id,
                            thumbnailUrl = playlist.thumbnail,
                            isEditable = playlist.isEditable,
                            remoteSongCount =
                              playlist.songCountText?.let {
                                Regex("""\d[\d,]*""").find(it)?.value?.replace(",", "")?.toIntOrNull()?.takeIf { n -> n > 0 }
                              },
                            playEndpointParams = playlist.playEndpoint?.params,
                            shuffleEndpointParams = playlist.shuffleEndpoint?.params,
                            radioEndpointParams = playlist.radioEndpoint?.params,
                          )
                          .toggleLike()
                      insert(playlistEntity)
                      allSongs
                        .map { it.toMediaMetadata() }
                        .onEach { insert(it) }
                        .mapIndexed { index, song ->
                          PlaylistSongMap(
                            songId = song.id,
                            playlistId = playlistEntity.id,
                            position = index,
                            setVideoId = song.setVideoId,
                          )
                        }
                        .forEach { insert(it) }
                    }
                  }
                } finally {
                  saveInFlight = false
                }
              }
              echo.music.iad1tya.ui.component.showLibraryFeedback(
                message = if (willSave) "Added to Your Library" else "Removed from Your Library",
                snackbarHostState = rootSnackbarHostState,
                scope = coroutineScope,
                context = context,
              )
            },
          )

          // App-scoped Smart 4-state Download button (survives Back navigation, instant pin!)
          val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
          val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
          val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
          val liveJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()
          val aggregate =
            remember(playlist.id, songs, liveDownloads, livePinnedIds, liveJobs) {
              downloadCoordinator.aggregateFor(
                collectionId = playlist.id,
                songIds = songs.map { it.id },
                downloads = liveDownloads,
                pinnedIds = livePinnedIds,
              )
            }
          echo.music.iad1tya.ui.component.SmartDownloadButton(
            title = playlist.title,
            aggregate = aggregate,
            iconSize = 22.dp,
            touchSize = 40.dp,
            idleTint = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            onStartDownload = {
              downloadCoordinator.enqueueOnlinePlaylist(
                playlistId = playlist.id,
                title = playlist.title,
                thumbnailUrl = playlist.thumbnail,
                initialSongs = songs,
                initialContinuation = continuation,
                isPodcast = playlist.isPodcast,
              )
            },
            onPauseAll = { downloadCoordinator.pauseAll() },
            onResumeAll = { downloadCoordinator.resumeAll() },
            onCancelPending = {
              downloadCoordinator.cancelPendingForCollection(
                collectionId = playlist.id,
                songIds = liveJobs[playlist.id]?.songIds ?: songs.map { it.id },
              )
            },
            onRetryFailed = {
              downloadCoordinator.enqueueOnlinePlaylist(
                playlistId = playlist.id,
                title = playlist.title,
                thumbnailUrl = playlist.thumbnail,
                initialSongs = songs,
                initialContinuation = continuation,
                isPodcast = playlist.isPodcast,
              )
            },
            onConfirmRemoveAll = {
              downloadCoordinator.removeCollectionDownloads(
                collectionId = playlist.id,
                songIds = liveJobs[playlist.id]?.songIds ?: songs.map { it.id },
              )
            },
          )

          // Share button
          val openShare = echo.music.iad1tya.ui.component.LocalShareSheet.current
          IconButton(
            onClick = {
              if (openShare != null) {
                openShare(
                  echo.music.iad1tya.ui.component.CadenceShareTarget.Playlist(
                    id = playlist.id,
                    title = playlist.title,
                    subtitle = playlist.author?.name ?: "YT Music",
                    thumbnailUrl = playlist.thumbnail,
                    fallbackUrl = playlist.shareLink,
                    previewTracks =
                      songs.take(4).map { s ->
                        echo.music.iad1tya.ui.component.SharePreviewTrack(
                          title = s.title,
                          artist = s.artists.joinToString { it.name },
                          thumbnailUrl = s.thumbnail,
                        )
                      },
                  ),
                )
              } else {
                val intent =
                  Intent().apply {
                    action = Intent.ACTION_SEND
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, playlist.shareLink)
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

          // More menu button
          IconButton(
            onClick = {
              menuState.show {
                YouTubePlaylistMenu(
                  playlist = playlist,
                  songs = songs,
                  coroutineScope = coroutineScope,
                  onDismiss = menuState::dismiss,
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
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Shuffle button
          IconButton(
            onClick = {
              if (songs.isNotEmpty()) {
                playerConnection.playShuffledQueue(
                  YouTubePlaylistQueue(
                    playlistId = playlist.id,
                    playlistTitle = playlist.title,
                    initialSongs = songs.shuffled(),
                    initialContinuation = continuation,
                    playbackContext =
                      echo.music.iad1tya.playback.queues.PlaybackContext(
                        type =
                          if (playlist.isPodcast)
                            echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
                          else
                            echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PLAYLIST_YT,
                        id = playlist.id,
                        title = playlist.title,
                        subtitle = if (playlist.isPodcast) "Podcast" else "Playlist • YT Music",
                        thumbnailUrl = playlist.thumbnail,
                      ),
                  ),
                )
              }
            },
          ) {
            Icon(
              painter = painterResource(R.drawable.shuffle),
              contentDescription = stringResource(R.string.shuffle_content_desc),
              tint = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
              modifier = Modifier.size(23.dp),
            )
          }

          // Primary circular Play/Pause button (Spotify-clean)
          val queueTitle by playerConnection.queueTitle.collectAsStateWithLifecycle()
          val isThisPlaylistPlaying =
            isPlaying &&
              (mediaMetadata?.album?.id == playlist.id ||
                (!playlist.title.isBlank() && queueTitle.equals(playlist.title, ignoreCase = true)))
          Surface(
            onClick = {
                      if (playlist.isPodcast) {
                        if (listedSongs.isNotEmpty()) {
                          playerConnection.playQueue(
                            YouTubePlaylistQueue(
                              playlistId = playlist.id,
                              playlistTitle = playlist.title,
                              initialSongs = if (oldestFirst) listedSongs else listedSongs.asReversed(),
                              startIndex = 0,
                            ),
                          )
                        }
                      } else if (songs.isNotEmpty()) {
                playerConnection.playQueue(
                  YouTubePlaylistQueue(
                    playlistId = playlist.id,
                    playlistTitle = playlist.title,
                    initialSongs = songs,
                    initialContinuation = continuation,
                    playbackContext =
                      echo.music.iad1tya.playback.queues.PlaybackContext(
                        type =
                          if (playlist.isPodcast)
                            echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PODCAST_SHOW
                          else
                            echo.music.iad1tya.playback.queues.PlaybackContext.TYPE_PLAYLIST_YT,
                        id = playlist.id,
                        title = playlist.title,
                        subtitle = if (playlist.isPodcast) "Podcast" else "Playlist • YT Music",
                        thumbnailUrl = playlist.thumbnail,
                      ),
                  ),
                )
              }
            },
            shape = CircleShape,
            color = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(52.dp),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
              Icon(
                painter =
                  painterResource(
                    if (isThisPlaylistPlaying) R.drawable.pause
                    else R.drawable.play,
                  ),
                contentDescription =
                  if (isThisPlaylistPlaying)
                    stringResource(R.string.pause)
                  else stringResource(R.string.play),
                modifier = Modifier.size(26.dp),
                tint = if (isNothing) nothingTokens.canvas else MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        }
      }
    }
  }
}

/** Items from the end of the list at which the next playlist page is loaded. */
private const val LOAD_MORE_THRESHOLD = 15
