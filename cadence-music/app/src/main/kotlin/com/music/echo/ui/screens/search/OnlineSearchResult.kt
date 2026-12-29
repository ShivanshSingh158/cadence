package echo.music.iad1tya.ui.screens.search

import echo.music.iad1tya.extensions.toMediaItem

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ALBUM
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_ARTIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_COMMUNITY_PLAYLIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_EPISODE
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_FEATURED_PLAYLIST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_PODCAST
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_SONG
import com.music.innertube.YouTube.SearchFilter.Companion.FILTER_VIDEO
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.MiniPlayerBottomSpacing
import echo.music.iad1tya.constants.MiniPlayerHeight
import echo.music.iad1tya.constants.NavigationBarHeight
import echo.music.iad1tya.constants.PauseSearchHistoryKey
import echo.music.iad1tya.db.entities.SearchHistory
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.models.toSongEntity
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.shimmer.ListItemPlaceHolder
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.OnlineSearchViewModel
import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OnlineSearchResult(
  navController: NavController,
  viewModel: OnlineSearchViewModel = hiltViewModel(),
  pureBlack: Boolean = false,
  isPodcastMode: Boolean = false,
) {
  val appContext = androidx.compose.ui.platform.LocalContext.current
  val database = LocalDatabase.current
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val haptic = LocalHapticFeedback.current
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val coroutineScope = rememberCoroutineScope()
  val lazyListState = rememberLazyListState()
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)

  var isSearchFocused by remember { mutableStateOf(false) }
  var isInitialFocus by remember { mutableStateOf(true) }
  var moreReleasesExpanded by rememberSaveable { mutableStateOf(true) }

  BackHandler(enabled = isSearchFocused) {
    isSearchFocused = false
    focusManager.clearFocus(force = true)
    keyboardController?.hide()
  }

  val encodedQuery = navController.currentBackStackEntry?.arguments?.getString("query") ?: ""
  val decodedQuery =
    remember(encodedQuery) {
      try {
        URLDecoder.decode(encodedQuery, "UTF-8")
      } catch (_: Exception) {
        encodedQuery
      }
    }

  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) {
      mutableStateOf(TextFieldValue(decodedQuery, TextRange(decodedQuery.length)))
    }

  val onSearch: (String) -> Unit = remember(isPodcastMode) {
    { searchQuery ->
      if (searchQuery.isNotEmpty()) {
        isSearchFocused = false
        isInitialFocus = true
        focusManager.clearFocus(force = true)
        keyboardController?.hide()

        val encoded = URLEncoder.encode(searchQuery.trim(), "UTF-8")
        val targetRoute = if (isPodcastMode) "search/$encoded?mode=podcast" else "search/$encoded"
        val currentEncoded = URLEncoder.encode(decodedQuery, "UTF-8")
        val currentRoute = if (isPodcastMode) "search/$currentEncoded?mode=podcast" else "search/$currentEncoded"
        navController.navigate(targetRoute) {
          popUpTo(currentRoute) { inclusive = true }

          if (!pauseSearchHistory) {
            coroutineScope.launch(Dispatchers.IO) {
              database.query { insert(SearchHistory(query = searchQuery)) }
            }
          }
        }
      }
    }
  }

  LaunchedEffect(decodedQuery) {
    isSearchFocused = false
    isInitialFocus = true
    query = TextFieldValue(decodedQuery, TextRange(decodedQuery.length))
    focusManager.clearFocus(force = true)
    keyboardController?.hide()
    androidx.compose.runtime.withFrameNanos { }
    isInitialFocus = false
  }

  val searchFilter by viewModel.filter.collectAsStateWithLifecycle()
  val searchSummary = viewModel.summaryPage
  var userSelectedFilterManually by rememberSaveable(decodedQuery) { mutableStateOf(false) }

  // In Podcasts mode, default to Podcasts filter; in Music mode, stay strictly in YouTube Music.
  LaunchedEffect(decodedQuery, isPodcastMode) {
    if (userSelectedFilterManually) return@LaunchedEffect
    if (isPodcastMode) {
      if (viewModel.filter.value != FILTER_PODCAST && viewModel.filter.value != FILTER_EPISODE) {
        viewModel.filter.value = FILTER_PODCAST
      }
    } else if (viewModel.filter.value == FILTER_PODCAST || viewModel.filter.value == FILTER_EPISODE) {
      viewModel.filter.value = null
    }
    lazyListState.scrollToItem(0)
  }

  var matchedChannels by
    remember(decodedQuery, isPodcastMode) {
      mutableStateOf<List<com.music.innertube.NewPipeChannelSearchItem>>(emptyList())
    }
  LaunchedEffect(decodedQuery, isPodcastMode) {
    val trimmed = decodedQuery.trim()
    if (isPodcastMode && trimmed.length >= 2) {
      val channels = echo.music.iad1tya.podcast.PodcastContentRepository.searchChannels(trimmed)
      val normQuery = trimmed.lowercase().replace(Regex("""\s+"""), "")
      val filtered =
        channels
          .filter { ch ->
            !ch.name.trim().endsWith("- Topic", ignoreCase = true) &&
              ch.name.lowercase().replace(Regex("""\s+"""), "").let { normName ->
                normName.contains(normQuery) || normQuery.contains(normName)
              }
          }
          .take(10)
      matchedChannels = filtered
    } else {
      matchedChannels = emptyList()
    }
  }
  val itemsPage by
    remember(searchFilter) {
      derivedStateOf { searchFilter?.value?.let { viewModel.viewStateMap[it] } }
    }

  LaunchedEffect(lazyListState) {
    snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.any { it.key == "loading" } }
      .collect { shouldLoadMore ->
        if (!shouldLoadMore) return@collect
        viewModel.loadMore()
      }
  }

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val accentColor = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary

  val openMenu: (YTItem) -> Unit = { item ->
    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    menuState.show {
      when (item) {
        is SongItem ->
          YouTubeSongMenu(
            song = item,
            navController = navController,
            onDismiss = menuState::dismiss,
          )
        is AlbumItem ->
          YouTubeAlbumMenu(
            albumItem = item,
            navController = navController,
            onDismiss = menuState::dismiss,
          )
        is ArtistItem ->
          YouTubeArtistMenu(
            artist = item,
            onDismiss = menuState::dismiss,
          )
        is PlaylistItem ->
          YouTubePlaylistMenu(
            playlist = item,
            coroutineScope = coroutineScope,
            onDismiss = menuState::dismiss,
          )
      }
    }
  }

  val openItem: (YTItem) -> Unit = { item ->
    if (!pauseSearchHistory) {
      RecentSearchOpenedStore.record(appContext, item)
    }
    when (item) {
      is SongItem -> {
        if (item.id == mediaMetadata?.id) {
          playerConnection.togglePlayPause()
        } else if (item.isPodcastEpisode || echo.music.iad1tya.utils.PodcastProgress.isPodcastPlayback(item.toMediaMetadata(), (item.duration ?: 0) * 1000L)) {
          val resumePos = echo.music.iad1tya.utils.PodcastProgress.get(item.id)?.takeIf { !it.finished }?.positionMs ?: 0L
          playerConnection.playQueue(
            echo.music.iad1tya.playback.queues.ListQueue(
              title = item.title,
              items = listOf(item.toMediaMetadata().toMediaItem()),
              startIndex = 0,
              position = resumePos,
            ),
          )
        } else {
          playerConnection.playQueue(
            YouTubeQueue(WatchEndpoint(videoId = item.id), item.toMediaMetadata()),
          )
        }
      }
      is AlbumItem -> navController.navigate("album/${item.id}")
      is ArtistItem -> navController.navigate("artist/${item.id}")
      is PlaylistItem ->
        echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
          navController = navController,
          rawId = item.id,
          linkedChannelId = item.author?.id,
          seedShow = if (item.isPodcast) item else null,
        )
    }
  }

  val renderSearchRow: @Composable LazyItemScope.(YTItem, Boolean) -> Unit = { item, insideCard ->
    val isActive =
      when (item) {
        is SongItem -> mediaMetadata?.id == item.id
        is AlbumItem -> mediaMetadata?.album?.id == item.id
        else -> false
      }
    val dbSong by
      remember(item.id) {
          if (item is SongItem) database.song(item.id) else kotlinx.coroutines.flow.flowOf(null)
        }
        .collectAsStateWithLifecycle(initialValue = null)
    val dbAlbum by
      remember(item.id) {
          if (item is AlbumItem) database.album(item.id) else kotlinx.coroutines.flow.flowOf(null)
        }
        .collectAsStateWithLifecycle(initialValue = null)
    val dbPlaylist by
      remember(item.id) {
          if (item is PlaylistItem) database.playlistByBrowseId(item.id) else kotlinx.coroutines.flow.flowOf(null)
        }
        .collectAsStateWithLifecycle(initialValue = null)
    val dbArtist by
      remember(item.id) {
          if (item is ArtistItem) database.artist(item.id) else kotlinx.coroutines.flow.flowOf(null)
        }
        .collectAsStateWithLifecycle(initialValue = null)
    val rowContext = androidx.compose.ui.platform.LocalContext.current
    val isEpisodeItem =
      item is SongItem &&
        echo.music.iad1tya.utils.PodcastProgress.isPodcastPlayback(
          metadata = item.toMediaMetadata(),
          durationMs = (item.duration ?: 0) * 1000L,
        )
    val savedEpIdsRes by
      remember(rowContext) { echo.music.iad1tya.utils.SavedEpisodesStore.observeIdsStatic(rowContext) }
        .collectAsStateWithLifecycle(initialValue = emptySet())
    val followedKeysRes by echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
    val showLinksRes by echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.collectAsStateWithLifecycle()
    val isSaved =
      when (item) {
        is SongItem -> if (isEpisodeItem) item.id in savedEpIdsRes else dbSong?.song?.liked == true
        is AlbumItem -> dbAlbum?.album?.bookmarkedAt != null
        is PlaylistItem ->
          if (item.isPodcast || echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelOrHandle(item.id) || echo.music.iad1tya.podcast.PodcastIdNormalizer.isShowBrowsePrefix(item.id)) {
            echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(followedKeysRes, showLinksRes, item.id, item.author?.id)
          } else {
            dbPlaylist?.playlist?.bookmarkedAt != null
          }
        is ArtistItem -> dbArtist?.artist?.bookmarkedAt != null
      }
    val showSavedInSheet = remember(item.id) { mutableStateOf(false) }

    if (showSavedInSheet.value && item is SongItem) {
      echo.music.iad1tya.ui.menu.SavedInCurrentMediaSheet(
        isVisible = true,
        mediaMetadata = item.toMediaMetadata(),
        durationMs = (item.duration ?: 0) * 1000L,
        launchedFromPodcast = isEpisodeItem,
        onDismiss = { showSavedInSheet.value = false },
      )
    }

    val rowContent: @Composable () -> Unit = {
      SpotifySearchResultRow(
        item = item,
        isActive = isActive,
        isPlaying = isPlaying,
        isLiked = isSaved,
        accentColor = echo.music.iad1tya.ui.theme.CadenceTokens.positive,
        insideCard = insideCard,
        onClick = { openItem(item) },
        onLongClick = { openMenu(item) },
        onMoreClick = { openMenu(item) },
        onToggleLike =
          when (item) {
            is SongItem -> {
              {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (!isSaved) {
                  coroutineScope.launch(Dispatchers.IO) {
                    if (isEpisodeItem) {
                      val ok =
                        echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
                          context = rowContext,
                          database = database,
                          metadata = item.toMediaMetadata(),
                          saved = true,
                          autoDownload = true,
                          syncWatchLater = true,
                        )
                      kotlinx.coroutines.withContext(Dispatchers.Main) {
                        echo.music.iad1tya.ui.component.showCadenceFeedback(
                          message = if (ok) "Saved to Your Episodes" else "Saved to Your Episodes · Will sync online",
                          context = rowContext,
                          actionLabel = "Change",
                          onAction = { showSavedInSheet.value = true },
                        )
                      }
                    } else {
                      val existing = dbSong?.song
                      val now = java.time.LocalDateTime.now()
                      if (existing != null) {
                        database.query {
                          update(
                            existing.copy(
                              liked = true,
                              likedDate = existing.likedDate ?: now,
                              inLibrary = existing.inLibrary ?: now,
                            ),
                          )
                        }
                      } else {
                        val media = item.toMediaMetadata()
                        database.insert(media)
                        database.query {
                          update(
                            media.toSongEntity().copy(
                              liked = true,
                              likedDate = now,
                              inLibrary = now,
                            ),
                          )
                        }
                      }
                      if (!com.music.innertube.YouTube.cookie.isNullOrBlank()) {
                        echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                          rowContext,
                          echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
                          item.id,
                          true,
                        )
                      }
                      kotlinx.coroutines.withContext(Dispatchers.Main) {
                        echo.music.iad1tya.ui.component.showCadenceFeedback(
                          message =
                            if (!com.music.innertube.YouTube.cookie.isNullOrBlank())
                              "Added to Liked Songs · Will sync online"
                            else "Added to Liked Songs",
                          context = rowContext,
                          actionLabel = "Change",
                          onAction = { showSavedInSheet.value = true },
                        )
                      }
                    }
                  }
                } else {
                  showSavedInSheet.value = true
                }
              }
            }
            is AlbumItem, is PlaylistItem, is ArtistItem -> {
              {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
                  val outcome = toggleSaveLibraryItemResult(database, item)
                  kotlinx.coroutines.withContext(Dispatchers.Main) {
                    val msg =
                      when (outcome) {
                        SaveLibraryResult.Saved ->
                          if (item is ArtistItem) "Following ${item.title}"
                          else "Added to Your Library"
                        SaveLibraryResult.Removed ->
                          if (item is ArtistItem) "Unfollowed ${item.title}"
                          else "Removed from Your Library"
                        is SaveLibraryResult.Failed -> outcome.message
                      }
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = msg,
                      context = rowContext,
                    )
                  }
                }
              }
            }
          },
        modifier = if (item is SongItem) Modifier.fillMaxWidth() else Modifier.animateItem(),
      )
    }
    if (item is SongItem) {
      echo.music.iad1tya.ui.component.SwipeToSongBox(
        mediaItem = item.toMediaItem(),
        modifier = Modifier.animateItem(),
      ) {
        rowContent()
      }
    } else {
      rowContent()
    }
  }

  val bgColor =
    when {
      isNothing -> nothingTokens.canvas
      pureBlack -> Color.Black
      else -> MaterialTheme.colorScheme.background
    }

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(bgColor)
        .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)),
  ) {
    // Spotify-compact Search Bar: ←  [ compact pill            × ]
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .padding(start = 4.dp, end = 14.dp, top = 6.dp, bottom = 4.dp),
    ) {
      IconButton(
        onClick = { navController.navigateUp() },
        modifier = Modifier.size(48.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.arrow_back),
          contentDescription = stringResource(R.string.dismiss),
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(21.dp),
        )
      }

      Spacer(Modifier.width(2.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.weight(1f)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(
              if (isNothing) nothingTokens.surface1
              else MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            .padding(start = 16.dp, end = 2.dp),
      ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
          if (query.text.isEmpty()) {
            Text(
              text = stringResource(R.string.search_yt_music),
              style = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle =
              MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
              ),
            cursorBrush = SolidColor(accentColor),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch(query.text) }),
            modifier =
              Modifier.fillMaxWidth().onFocusChanged { focusState ->
                if (focusState.isFocused && !isInitialFocus) {
                  isSearchFocused = true
                }
              },
          )
        }

        if (query.text.isNotEmpty()) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(48.dp)
                .clip(CircleShape)
                .clickable { query = TextFieldValue("") },
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(18.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.clear_search),
                tint = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(12.dp),
              )
            }
          }
        }
      }
    }

    val offlineState = echo.music.iad1tya.utils.LocalOfflineState.current
    if (offlineState.isEffectivelyOffline && !isSearchFocused) {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(10.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clickable { navController.navigate("offline_backup") },
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.offline),
            contentDescription = null,
            tint = echo.music.iad1tya.ui.theme.CadenceTokens.positive,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Showing offline results",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = "Downloads",
            style = MaterialTheme.typography.labelMedium,
            color = echo.music.iad1tya.ui.theme.CadenceTokens.positive,
          )
        }
      }
      Box(modifier = Modifier.weight(1f)) {
        LocalSearchScreen(
          query = query.text,
          navController = navController,
          onDismiss = { navController.navigateUp() },
          isFromCache = true,
          pureBlack = pureBlack,
        )
      }
      return@Column
    }

    // Clean two-mode separation:
    // - Music mode: 100% pure YouTube Music tabs (no NewPipe channels, no creator rows).
    // - Podcasts mode: NewPipe Channels (up to 10) + YT Music Podcasts & Episodes tabs only.
    val showCreatorChannels = isPodcastMode && matchedChannels.isNotEmpty()
    val filterChips =
      if (isPodcastMode) {
        listOf(
          FILTER_PODCAST to stringResource(R.string.filter_podcasts),
          FILTER_EPISODE to stringResource(R.string.filter_episodes),
        )
      } else {
        listOf(
          null to stringResource(R.string.filter_all),
          FILTER_SONG to stringResource(R.string.filter_songs),
          FILTER_VIDEO to stringResource(R.string.filter_videos),
          FILTER_ALBUM to stringResource(R.string.filter_albums),
          FILTER_COMMUNITY_PLAYLIST to stringResource(R.string.filter_playlists),
          FILTER_ARTIST to stringResource(R.string.filter_artists),
          FILTER_FEATURED_PLAYLIST to stringResource(R.string.filter_featured_playlists),
        )
      }

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 2.dp),
    ) {
      filterChips.forEach { (filterValue, label) ->
        val isSelected = searchFilter == filterValue
        echo.music.iad1tya.ui.component.CadenceFilterChip(
          label = label,
          selected = isSelected,
          containerColor = if (isSelected) accentColor else MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor =
            if (isSelected) {
              if (isNothing) Color.White else MaterialTheme.colorScheme.onPrimary
            } else {
              MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
            },
          onClick = {
            userSelectedFilterManually = true
            if (viewModel.filter.value != filterValue) {
              viewModel.filter.value = filterValue
            }
            coroutineScope.launch { lazyListState.animateScrollToItem(0) }
          },
        )
      }
    }

    val ranked = searchSummary?.ranked.orEmpty()
    val allSummaryItems = searchSummary?.summaries?.flatMap { it.items }.orEmpty()
    val merged =
      remember(ranked, allSummaryItems) {
        val seenIds = HashSet<String>()
        val seenMeta = HashSet<String>()
        val out = ArrayList<YTItem>(ranked.size + allSummaryItems.size)
        (ranked + allSummaryItems).forEach { item ->
          val artistKey =
            when (item) {
              is SongItem -> item.artists.firstOrNull()?.name.orEmpty()
              is AlbumItem -> item.artists?.firstOrNull()?.name.orEmpty()
              is PlaylistItem -> item.author?.name.orEmpty()
              is ArtistItem -> ""
            }
              .trim()
              .lowercase()
          val typeKey = item::class.java.simpleName
          val metaKey = "$typeKey|${item.title.trim().lowercase()}|$artistKey"
          if (seenIds.add(item.id) && seenMeta.add(metaKey)) out.add(item)
        }
        out
      }

    Box(modifier = Modifier.weight(1f)) {
      LazyColumn(
        state = lazyListState,
        contentPadding =
          LocalPlayerAwareWindowInsets.current
            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
            .asPaddingValues(),
        modifier = Modifier.fillMaxSize(),
      ) {
        if (showCreatorChannels) {
          item(key = "creator_channels_header") {
            Text(
              text = "Podcasts & creators",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            )
          }
          items(matchedChannels.size, key = { idx -> "creator_${matchedChannels[idx].channelId}" }) { idx ->
            val channel = matchedChannels[idx]
            val subText =
              remember(channel.subscriberCount) {
                val c = channel.subscriberCount
                if (c == null || c <= 0L) null
                else {
                  val raw =
                    when {
                      c >= 1_000_000L -> String.format("%.1fM", c / 1_000_000.0)
                      c >= 1_000L -> String.format("%.1fK", c / 1_000.0)
                      else -> "$c"
                    }
                  echo.music.iad1tya.utils.ListenerFormatUtils.formatSubscribers(raw)
                }
              }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    navController.navigate("podcast_channel/${android.net.Uri.encode(channel.channelId)}")
                  }
                  .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
              coil3.compose.AsyncImage(
                model = channel.avatarUrl,
                contentDescription = channel.name,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier =
                  Modifier.size(48.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = channel.name,
                  style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = listOfNotNull("Creator", subText).joinToString(" • "),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        if (searchFilter == null) {
          // Build a clean deduplicated unified feed just like Spotify Search

          // Render results directly in exact YouTube Music order (no fake "More releases" box)
          val restResults = merged.drop(1)

          val primaryResult = merged.firstOrNull()
          if (primaryResult != null) {
            val isPrimaryActive =
              when (primaryResult) {
                is SongItem -> mediaMetadata?.id == primaryResult.id
                is AlbumItem -> mediaMetadata?.album?.id == primaryResult.id
                else -> false
              }
            item(key = "primary_${primaryResult.id}") {
              val heroCard: @Composable () -> Unit = {
                TopResultHeroCard(
                  item = primaryResult,
                  isActive = isPrimaryActive,
                  isPlaying = isPlaying,
                  accentColor = accentColor,
                  onClick = { openItem(primaryResult) },
                  onPlayClick = { openItem(primaryResult) },
                  onLongClick = { openMenu(primaryResult) },
                )
              }
              if (primaryResult is SongItem) {
                echo.music.iad1tya.ui.component.SwipeToSongBox(
                  mediaItem = primaryResult.toMediaItem(),
                  modifier = Modifier.animateItem(),
                ) {
                  heroCard()
                }
              } else {
                heroCard()
              }
            }
            if (restResults.isNotEmpty()) {
              item(key = "rest_spacer") { Spacer(Modifier.height(6.dp)) }
            }
          }

          itemsIndexed(
            items = restResults,
            key = { _, item -> "all_${item.id}" },
          ) { _, item ->
            renderSearchRow(item, false)
          }

          if (viewModel.summaryLoading && searchSummary != null) {
            item(key = "more_coming") { echo.music.iad1tya.ui.component.CadenceListShimmer(count = 5) }
          } else if (searchSummary != null && merged.isEmpty()) {
            item {
              EmptyPlaceholder(
                icon = R.drawable.search,
                text = stringResource(R.string.no_results_found),
              )
            }
          }
        } else {
          val filteredItems = itemsPage?.items.orEmpty().distinctBy { it.id }
          itemsIndexed(
            items = filteredItems,
            key = { _, it -> "filtered_${it.id}" },
          ) { _, item ->
            renderSearchRow(item, false)
          }

          if (itemsPage?.continuation != null) {
            item(key = "loading") { echo.music.iad1tya.ui.component.CadenceListShimmer(count = 3) }
          }

          if (itemsPage?.items?.isEmpty() == true) {
            item {
              EmptyPlaceholder(
                icon = R.drawable.search,
                text = stringResource(R.string.no_results_found),
              )
            }
          }
        }

        if (
          (searchFilter == null && searchSummary == null) ||
            (searchFilter != null && itemsPage == null)
        ) {
          item { echo.music.iad1tya.ui.component.CadenceListShimmer(count = 8) }
        }

        item(key = "bottom_spacer") {
          Spacer(modifier = Modifier.height(12.dp))
        }
      }

      if (isSearchFocused) {
        OnlineSearchScreen(
          query = query.text,
          onQueryChange = { query = it },
          navController = navController,
          onSearch = onSearch,
          onDismiss = {
            isSearchFocused = false
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
          },
          pureBlack = pureBlack,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpotifySearchResultRow(
  item: YTItem,
  isActive: Boolean,
  isPlaying: Boolean,
  isLiked: Boolean,
  accentColor: Color,
  insideCard: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onMoreClick: () -> Unit,
  onToggleLike: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val subtitle =
    remember(item) {
      when (item) {
        is SongItem -> {
          val type = if (item.isPodcastEpisode) "Episode" else if (item.isVideoSong) "Video" else "Song"
          val artists = item.artists.joinToString(", ") { it.name }
          echo.music.iad1tya.ui.component.CadenceSubtitleFormatter.format(
            type,
            artists,
            rowTitle = item.title,
          )
        }
        is AlbumItem -> {
          val artists = item.artists?.joinToString(", ") { it.name }.orEmpty()
          val year = item.year?.toString().orEmpty()
          echo.music.iad1tya.ui.component.CadenceSubtitleFormatter.format(
            "Album",
            artists,
            year,
            rowTitle = item.title,
          )
        }
        is ArtistItem -> "Artist"
        is PlaylistItem -> {
          val type = if (item.isPodcast) "Podcast" else "Playlist"
          echo.music.iad1tya.ui.component.CadenceSubtitleFormatter.format(
            type,
            item.author?.name,
            rowTitle = item.title,
          )
        }
      }
    }

  val isArtist = item is ArtistItem
  val isSong = item is SongItem
  val isVideo = item is SongItem && item.isVideoSong
  val horizontalPad = if (insideCard) 12.dp else 14.dp

  val context = androidx.compose.ui.platform.LocalContext.current
  val thumbModel =
    remember(item.thumbnail) {
      coil3.request.ImageRequest.Builder(context)
        .data(item.thumbnail)
        .size(144)
        .build()
    }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(
          start = horizontalPad,
          end = if (isArtist) horizontalPad else if (insideCard) 6.dp else 8.dp,
          top = 6.dp,
          bottom = 6.dp,
        ),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(48.dp)
          .clip(if (isArtist) CircleShape else RoundedCornerShape(6.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
      Icon(
        painter =
          painterResource(
            if (isArtist) R.drawable.artist else R.drawable.music_note,
          ),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.size(20.dp),
      )
      AsyncImage(
        model = thumbModel,
        contentDescription = item.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }

    Spacer(Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (isActive && isPlaying) {
          Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(14.dp),
          )
          Spacer(Modifier.width(4.dp))
        }
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleMedium,
          color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (isVideo) {
          Icon(
            imageVector = Icons.Rounded.SmartDisplay,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(12.dp),
          )
        }
        if (item.explicit) {
          echo.music.iad1tya.ui.component.Icon.Explicit(
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            trailingSpacing = 0.dp,
          )
        }
        Text(
          text = subtitle,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          fontSize = 12.5.sp,
          lineHeight = 16.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Spacer(Modifier.width(6.dp))

    if (isArtist) {
      if (onToggleLike != null) {
        val pillBorder =
          if (isLiked) accentColor.copy(alpha = 0.8f)
          else MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.heightIn(min = 48.dp)
              .clip(CircleShape)
              .clickable(onClick = onToggleLike),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.heightIn(min = 32.dp)
                .clip(CircleShape)
                .border(1.dp, pillBorder, CircleShape)
                .padding(horizontal = 14.dp, vertical = 4.dp),
          ) {
            Text(
              text = if (isLiked) "Following" else "Follow",
              style = MaterialTheme.typography.labelMedium,
              color = if (isLiked) accentColor else MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
            )
          }
        }
      }
    } else {
      // Canonical trailing order: [+ / ✓ (48dp)] -> [â‹® (48dp)]
      if (onToggleLike != null) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(48.dp)
              .clip(CircleShape)
              .clickable(onClick = onToggleLike),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(20.dp)
                .clip(CircleShape)
                .background(if (isLiked) accentColor else Color.Transparent)
                .then(
                  if (!isLiked) Modifier.border(1.4.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                  else Modifier,
                ),
          ) {
            Icon(
              painter = painterResource(if (isLiked) R.drawable.check else R.drawable.add),
              contentDescription = if (isLiked) stringResource(R.string.liked) else stringResource(R.string.save),
              tint = if (isLiked) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(13.dp),
            )
          }
        }
      }

      if (isSong) {
        IconButton(
          onClick = onMoreClick,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.more_vert),
            contentDescription = stringResource(R.string.more_options),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}
