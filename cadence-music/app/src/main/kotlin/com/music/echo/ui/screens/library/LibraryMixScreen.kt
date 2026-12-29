package echo.music.iad1tya.ui.screens.library

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Brush
import echo.music.iad1tya.ui.theme.cadencePressScale
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AlbumViewTypeKey
import echo.music.iad1tya.constants.CONTENT_TYPE_HEADER
import echo.music.iad1tya.constants.CONTENT_TYPE_PLAYLIST
import echo.music.iad1tya.constants.GridItemSize
import echo.music.iad1tya.constants.GridItemsSizeKey
import echo.music.iad1tya.constants.GridThumbnailHeight
import echo.music.iad1tya.constants.LibraryViewType
import echo.music.iad1tya.constants.MixSortDescendingKey
import echo.music.iad1tya.constants.MixSortType
import echo.music.iad1tya.constants.MixSortTypeKey
import echo.music.iad1tya.constants.ShowDownloadedPlaylistKey
import echo.music.iad1tya.constants.ShowLikedPlaylistKey
import echo.music.iad1tya.constants.ShowTopPlaylistKey
import echo.music.iad1tya.constants.YtmSyncKey
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.ui.component.AlbumGridItem
import echo.music.iad1tya.ui.component.AlbumListItem
import echo.music.iad1tya.ui.component.ArtistGridItem
import echo.music.iad1tya.ui.component.ArtistListItem
import echo.music.iad1tya.ui.component.CadenceModalSheet
import echo.music.iad1tya.ui.component.LibraryPlaylistGridItem
import echo.music.iad1tya.ui.component.LibraryPlaylistListItem
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.PlaylistThumbnail
import echo.music.iad1tya.ui.menu.AlbumMenu
import echo.music.iad1tya.ui.menu.ArtistMenu
import echo.music.iad1tya.ui.menu.PlaylistMenu
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.libraryPlaylistRoute
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.LibraryMixViewModel
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface LibraryFeedItem {
  val key: String
  val title: String
  val isPinned: Boolean
  val pinIndex: Int
  val lastActivityAt: Long
  val addedAt: Long

  data class Smart(
    override val key: String,
    override val title: String,
    val subtitle: String,
    val iconRes: Int,
    val gradientColors: List<Color>,
    val route: String,
    override val isPinned: Boolean,
    override val pinIndex: Int,
    override val lastActivityAt: Long,
    override val addedAt: Long,
  ) : LibraryFeedItem

  data class UserPlaylist(
    val data: Playlist,
    override val key: String,
    override val title: String,
    override val isPinned: Boolean,
    override val pinIndex: Int,
    override val lastActivityAt: Long,
    override val addedAt: Long,
  ) : LibraryFeedItem

  data class SavedAlbum(
    val data: Album,
    override val key: String,
    override val title: String,
    override val isPinned: Boolean,
    override val pinIndex: Int,
    override val lastActivityAt: Long,
    override val addedAt: Long,
  ) : LibraryFeedItem

  data class FollowedArtist(
    val data: Artist,
    override val key: String,
    override val title: String,
    override val isPinned: Boolean,
    override val pinIndex: Int,
    override val lastActivityAt: Long,
    override val addedAt: Long,
  ) : LibraryFeedItem
}

private fun LocalDateTime?.toEpochMs(): Long =
  this?.atZone(java.time.ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: 0L

@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun LibraryMixScreen(
  navController: NavController,
  filterContent: @Composable () -> Unit,
  searchQuery: String = "",
  sourceFilter: LibrarySourceFilter = LibrarySourceFilter.ALL,
  showSpotifyPlaylists: Boolean = true,
  showYouTubePlaylists: Boolean = true,
  viewModel: LibraryMixViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  var viewTypeRaw by rememberPreference(
    LibraryFilterPrefs.MixViewTypeKey,
    LibraryViewType.LIST.name,
  )
  var viewType by remember(viewTypeRaw) {
    mutableStateOf(
      runCatching { LibraryViewType.valueOf(viewTypeRaw) }.getOrDefault(LibraryViewType.LIST),
    )
  }
  val setViewType: (LibraryViewType) -> Unit = { next ->
    viewType = next
    viewTypeRaw = next.name
  }
  val (sortType, onSortTypeChange) = rememberEnumPreference(MixSortTypeKey, MixSortType.LAST_UPDATED)
  val (sortDescending, onSortDescendingChange) = rememberPreference(MixSortDescendingKey, true)
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  var showAllPlaylists by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

  val (ytmSync) = rememberPreference(YtmSyncKey, true)
  val (showLiked) = rememberPreference(ShowLikedPlaylistKey, true)
  val (showDownloaded) = rememberPreference(ShowDownloadedPlaylistKey, true)
  val (showTop) = rememberPreference(ShowTopPlaylistKey, true)

  val topSize by viewModel.topValue.collectAsStateWithLifecycle(initialValue = "50")
  val likedCount by viewModel.likedSongsCount.collectAsStateWithLifecycle()
  val downloadedCount by viewModel.downloadedSongsCount.collectAsStateWithLifecycle()
  val topSongsCount by viewModel.topSongsCount.collectAsStateWithLifecycle()
  val albums by viewModel.albums.collectAsStateWithLifecycle()
  val artists by viewModel.artists.collectAsStateWithLifecycle()
  val playlists by viewModel.playlists.collectAsStateWithLifecycle()
  val hasLoaded by viewModel.hasLoaded.collectAsStateWithLifecycle()
  val activitySnapshot by viewModel.activitySnapshot.collectAsStateWithLifecycle()
  val snackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
  val downloadUtil = echo.music.iad1tya.LocalDownloadUtil.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val liveDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val livePinnedIds by downloadUtil.pinnedIds.collectAsStateWithLifecycle()
  val liveDownloadJobs by downloadCoordinator.jobs.collectAsStateWithLifecycle()

  val likedTitle = "Liked Songs"
  val downloadedTitle = "Downloaded"
  val topTitle = stringResource(R.string.my_top) + " $topSize"
  val savedEpIds by
    remember(context) { echo.music.iad1tya.utils.SavedEpisodesStore.observeIdsStatic(context) }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  val yourEpisodesCount = savedEpIds.size
  val prefShowIds = rememberPrefShowIds()

  val likedSubtitle = pluralStringResource(R.plurals.n_song, likedCount, likedCount)
  val downloadedSubtitle = pluralStringResource(R.plurals.n_song, downloadedCount, downloadedCount)
  val yourEpisodesSubtitle =
    if (yourEpisodesCount == 1) "1 episode" else "$yourEpisodesCount episodes"

  // One-time default 2×4 seed (never re-adds defaults if user unpins them later!)
  LaunchedEffect(hasLoaded, likedCount, yourEpisodesCount, downloadedCount) {
    if (!hasLoaded) return@LaunchedEffect
    val defaults = buildList {
      add("smart:liked")
      if (yourEpisodesCount > 0) add("smart:your_episodes")
      if (downloadedCount > 0) add("smart:downloaded")
    }
    viewModel.seedDefaultPinsOnce(defaults)
  }

  // Unified Spotify-style feed: Liked Songs, Your Episodes & Downloaded sit directly as clean smart rows.
  // Empty smart collections hide automatically unless manually pinned.
  val normalizedQuery = searchQuery.trim()
  val unifiedItems =
    remember(
      playlists,
      albums,
      artists,
      prefShowIds,
      likedCount,
      yourEpisodesCount,
      downloadedCount,
      showLiked,
      showDownloaded,
      sourceFilter,
      showSpotifyPlaylists,
      showYouTubePlaylists,
      activitySnapshot,
      sortType,
      sortDescending,
      normalizedQuery,
      likedTitle,
      downloadedTitle,
      likedSubtitle,
      yourEpisodesSubtitle,
      downloadedSubtitle,
    ) {
      val items = mutableListOf<LibraryFeedItem>()

      if (showLiked && (likedCount > 0 || activitySnapshot.isPinned("smart:liked"))) {
        val key = "smart:liked"
        items +=
          LibraryFeedItem.Smart(
            key = key,
            title = likedTitle,
            subtitle = "Playlist • $likedSubtitle",
            iconRes = R.drawable.favorite,
            gradientColors = listOf(Color(0xFF450AF5), Color(0xFF8E8EE5), Color(0xFFC4EFD9)),
            route = "auto_playlist/liked",
            isPinned = activitySnapshot.isPinned(key),
            pinIndex = activitySnapshot.pinIndex(key),
            lastActivityAt = activitySnapshot.lastActivity(key),
            addedAt = 0L,
          )
      }

      if (yourEpisodesCount > 0 || activitySnapshot.isPinned("smart:your_episodes")) {
        val key = "smart:your_episodes"
        items +=
          LibraryFeedItem.Smart(
            key = key,
            title = "Your Episodes",
            subtitle = "Podcasts • $yourEpisodesSubtitle",
            iconRes = R.drawable.radio,
            gradientColors = listOf(Color(0xFF065F46), Color(0xFF1ED760)),
            route = "your_episodes",
            isPinned = activitySnapshot.isPinned(key),
            pinIndex = activitySnapshot.pinIndex(key),
            lastActivityAt = activitySnapshot.lastActivity(key),
            addedAt = 0L,
          )
      }

      if (showDownloaded && (downloadedCount > 0 || activitySnapshot.isPinned("smart:downloaded"))) {
        val key = "smart:downloaded"
        items +=
          LibraryFeedItem.Smart(
            key = key,
            title = downloadedTitle,
            subtitle = "Offline • $downloadedSubtitle",
            iconRes = R.drawable.offline,
            gradientColors = listOf(Color(0xFF064E3B), Color(0xFF10B981)),
            route = "downloaded_hub",
            isPinned = activitySnapshot.isPinned(key),
            pinIndex = activitySnapshot.pinIndex(key),
            lastActivityAt = activitySnapshot.lastActivity(key),
            addedAt = 0L,
          )
      }

      playlists
        .distinctBy { it.id }
        .filter { pl ->
          matchesPlaylistSource(
            playlist = pl,
            prefShowIds = prefShowIds,
            sourceFilter = sourceFilter,
            showSpotifyPlaylists = showSpotifyPlaylists,
            showYouTubePlaylists = showYouTubePlaylists,
          )
        }
        .forEach { p ->
        val key = "playlist:${p.id}"
        val dbUpdated = maxOf(p.playlist.lastUpdateTime.toEpochMs(), p.playlist.createdAt.toEpochMs())
        val isPinned = activitySnapshot.isPinned(key)
        items +=
          LibraryFeedItem.UserPlaylist(
            data = p,
            key = key,
            title = p.playlist.name,
            isPinned = isPinned,
            pinIndex = activitySnapshot.pinIndex(key).takeIf { it >= 0 } ?: Int.MAX_VALUE,
            lastActivityAt = maxOf(activitySnapshot.lastActivity(key), dbUpdated),
            addedAt = p.playlist.createdAt.toEpochMs(),
          )
      }

      artists
        .distinctBy { it.id }
        .filter { a -> matchesArtistSource(a, sourceFilter) }
        .forEach { a ->
        val key = "artist:${a.id}"
        val dbUpdated = maxOf(a.artist.lastUpdateTime.toEpochMs(), a.artist.bookmarkedAt.toEpochMs())
        items +=
          LibraryFeedItem.FollowedArtist(
            data = a,
            key = key,
            title = a.artist.name,
            isPinned = activitySnapshot.isPinned(key),
            pinIndex = activitySnapshot.pinIndex(key),
            lastActivityAt = maxOf(activitySnapshot.lastActivity(key), dbUpdated),
            addedAt = a.artist.bookmarkedAt.toEpochMs(),
          )
      }

      albums
        .distinctBy { it.id }
        .filter { al -> matchesAlbumSource(al, sourceFilter) }
        .forEach { al ->
        val key = "album:${al.id}"
        val dbUpdated = maxOf(al.album.lastUpdateTime.toEpochMs(), al.album.bookmarkedAt.toEpochMs())
        items +=
          LibraryFeedItem.SavedAlbum(
            data = al,
            key = key,
            title = al.album.title,
            isPinned = activitySnapshot.isPinned(key),
            pinIndex = activitySnapshot.pinIndex(key),
            lastActivityAt = maxOf(activitySnapshot.lastActivity(key), dbUpdated),
            addedAt = al.album.bookmarkedAt.toEpochMs(),
          )
      }

      // Cross-Library search: matches title + artist/source/creator subtitle.
      val filtered =
        if (normalizedQuery.isEmpty()) items
        else items.filter { item ->
          when (item) {
            is LibraryFeedItem.Smart ->
              item.title.contains(normalizedQuery, ignoreCase = true) ||
                item.subtitle.contains(normalizedQuery, ignoreCase = true)
            is LibraryFeedItem.UserPlaylist ->
              item.title.contains(normalizedQuery, ignoreCase = true) ||
                LibraryClassifier.playlistSubtitle(item.data, prefShowIds)
                  .contains(normalizedQuery, ignoreCase = true)
            is LibraryFeedItem.SavedAlbum ->
              item.title.contains(normalizedQuery, ignoreCase = true) ||
                item.data.artists.any { it.name.contains(normalizedQuery, ignoreCase = true) }
            is LibraryFeedItem.FollowedArtist ->
              item.title.contains(normalizedQuery, ignoreCase = true) ||
                "artist".contains(normalizedQuery, ignoreCase = true)
          }
        }

      val pinned =
        filtered.filter { it.isPinned }.sortedWith(
          compareBy<LibraryFeedItem> { it.pinIndex }
            .thenComparator { a, b -> NaturalSortComparator.compare(a.title, b.title) },
        )

      val unpinnedComparator: Comparator<LibraryFeedItem> =
        when (sortType) {
          MixSortType.LAST_UPDATED ->
            if (sortDescending) compareByDescending { it.lastActivityAt }
            else compareBy { it.lastActivityAt }
          MixSortType.CREATE_DATE ->
            if (sortDescending) compareByDescending { it.addedAt }
            else compareBy { it.addedAt }
          MixSortType.NAME ->
            Comparator { a, b ->
              val c = NaturalSortComparator.compare(a.title, b.title)
              if (sortDescending) -c else c
            }
        }

      val unpinned = filtered.filterNot { it.isPinned }.sortedWith(unpinnedComparator)
      pinned + unpinned
    }

  var actionSheetItem by remember { mutableStateOf<LibraryFeedItem?>(null) }

  val coroutineScope = rememberCoroutineScope()
  val lazyListState = rememberLazyListState()
  val lazyGridState = rememberLazyGridState()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsStateWithLifecycle()

  LaunchedEffect(scrollToTop?.value) {
    if (scrollToTop?.value == true) {
      when (viewType) {
        LibraryViewType.LIST -> lazyListState.animateScrollToItem(0)
        LibraryViewType.GRID -> lazyGridState.animateScrollToItem(0)
      }
      backStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  // Smoothly reset scroll position whenever sort or search changes.
  LaunchedEffect(sortType, sortDescending, normalizedQuery) {
    when (viewType) {
      LibraryViewType.LIST -> if (lazyListState.firstVisibleItemIndex > 0) lazyListState.scrollToItem(0)
      LibraryViewType.GRID -> if (lazyGridState.firstVisibleItemIndex > 0) lazyGridState.scrollToItem(0)
    }
  }

  LaunchedEffect(Unit) {
    if (ytmSync) {
      withContext(Dispatchers.IO) { viewModel.syncAllLibrary() }
    } else {
      viewModel.syncSpotifyIfNeeded()
    }
  }

  val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
  val pullRefreshState = rememberPullToRefreshState()

  val headerContent =
    @Composable {
      SpotifyLibrarySortBar(
        sortType = sortType,
        sortDescending = sortDescending,
        viewType = viewType,
        onSortTypeChange = onSortTypeChange,
        onSortDescendingChange = onSortDescendingChange,
        onToggleViewType = {
          setViewType(
            if (viewType == LibraryViewType.LIST) LibraryViewType.GRID
            else LibraryViewType.LIST,
          )
        },
      )
    }

  val pinnedGridItems =
    remember(unifiedItems) {
      unifiedItems.filter { it.isPinned }.take(LibraryActivityStore.MAX_PINS)
    }
  val listFeedItems =
    remember(unifiedItems, pinnedGridItems) {
      val pinnedKeys = pinnedGridItems.mapTo(HashSet()) { it.key }
      unifiedItems.filterNot { it.key in pinnedKeys }
    }
  // A8: keep default Library -> All crisp by capping unpinned items at 12 with a clean expander.
  val defaultListBudget = 12
  val shouldCollapseOverflow =
    normalizedQuery.isEmpty() && !showAllPlaylists && listFeedItems.size > defaultListBudget
  val displayedListItems =
    remember(listFeedItems, shouldCollapseOverflow) {
      if (shouldCollapseOverflow) listFeedItems.take(defaultListBudget) else listFeedItems
    }
  val hiddenOverflowCount = (listFeedItems.size - displayedListItems.size).coerceAtLeast(0)

  // Automatically prune deleted/unfollowed pins when unfiltered library has loaded.
  LaunchedEffect(hasLoaded, playlists, albums, artists) {
    if (!hasLoaded || normalizedQuery.isNotEmpty() || sourceFilter != LibrarySourceFilter.ALL) return@LaunchedEffect
    val validKeys =
      buildSet {
        playlists.forEach { add("playlist:${it.id}") }
        albums.forEach { add("album:${it.id}") }
        artists.forEach { add("artist:${it.id}") }
      }
    viewModel.pruneMissingPins(validKeys)
  }
  val hasHeaderFilter = false // Owned persistently by LibraryScreen above all tabs

  PullToRefreshBox(
    state = pullRefreshState,
    isRefreshing = isRefreshing,
    onRefresh = viewModel::refresh,
    modifier = Modifier.fillMaxSize(),
    indicator = {
      echo.music.iad1tya.ui.component.CadencePullToRefreshIndicator(
        state = pullRefreshState,
        isRefreshing = isRefreshing,
        modifier = Modifier.align(Alignment.TopCenter),
      )
    },
  ) {
    when (viewType) {
      LibraryViewType.LIST -> {
        Box(modifier = Modifier.fillMaxSize()) {
          LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
            modifier = Modifier.fillMaxSize(),
          ) {
          if (hasHeaderFilter) {
            item(key = "filter", contentType = CONTENT_TYPE_HEADER) { filterContent() }
          }
          item(key = "header", contentType = CONTENT_TYPE_HEADER) { headerContent() }

          if (pinnedGridItems.isNotEmpty()) {
            item(key = "pinned_grid_block", contentType = "pinned_grid") {
              PinnedLibraryTwoColumnGrid(
                items = pinnedGridItems,
                onItemClick = { item ->
                  viewModel.markOpened(item.key)
                  when (item) {
                    is LibraryFeedItem.Smart -> navController.navigate(item.route)
                    is LibraryFeedItem.UserPlaylist ->
                      navController.navigate(LibraryClassifier.playlistRoute(item.data.playlist, prefShowIds))
                    is LibraryFeedItem.FollowedArtist ->
                      navController.navigate(LibraryClassifier.artistRoute(item.data.id, item.data.artist.name))
                    is LibraryFeedItem.SavedAlbum ->
                      navController.navigate(LibraryClassifier.albumRoute(item.data.id))
                  }
                },
                onItemLongClick = { item ->
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  actionSheetItem = item
                },
                modifier = Modifier.padding(bottom = 8.dp),
              )
            }
          }

          if (!hasLoaded && unifiedItems.isEmpty()) {
            items(count = 6, key = { "lib_skel_$it" }) {
              echo.music.iad1tya.ui.component.shimmer.ListItemPlaceHolder()
            }
          } else if (unifiedItems.isEmpty()) {
            item(key = "empty_library", contentType = CONTENT_TYPE_HEADER) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text =
                    if (normalizedQuery.isNotEmpty()) "No matches for \"$normalizedQuery\""
                    else stringResource(R.string.library_playlist_empty),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                if (normalizedQuery.isEmpty()) {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    androidx.compose.material3.FilledTonalButton(
                      onClick = { navController.navigate("search") },
                    ) {
                      Text("Explore music")
                    }
                    androidx.compose.material3.OutlinedButton(
                      onClick = { navController.navigate("local_songs") },
                    ) {
                      Text("Local files")
                    }
                  }
                }
              }
            }
          } else {
            items(
              items = displayedListItems,
              key = { it.key },
              contentType = { it::class.simpleName ?: CONTENT_TYPE_PLAYLIST },
            ) { item ->
              when (item) {
                is LibraryFeedItem.Smart ->
                  LibrarySwipeToPinRow(
                    isPinned = item.isPinned,
                    onTogglePin = {
                      val nowPinned = viewModel.togglePin(item.key)
                      if (!nowPinned && !item.isPinned) {
                        Toast.makeText(
                            context,
                            "You can pin up to ${LibraryActivityStore.MAX_PINS} items",
                            Toast.LENGTH_SHORT,
                          )
                          .show()
                      }
                    },
                    modifier = Modifier.animateItem(),
                  ) {
                    SpotifySmartCollectionRow(
                      title = item.title,
                      subtitle = item.subtitle,
                      iconRes = item.iconRes,
                      gradientColors = item.gradientColors,
                      isPinned = item.isPinned,
                      onClick = {
                        viewModel.markOpened(item.key)
                        navController.navigate(item.route)
                      },
                      onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        actionSheetItem = item
                      },
                    )
                  }

                is LibraryFeedItem.UserPlaylist -> {
                  val plAgg =
                    remember(item.data.id, item.data.playlist.browseId, liveDownloads, livePinnedIds, liveDownloadJobs) {
                      val matchedJob =
                        liveDownloadJobs[item.data.id]
                          ?: item.data.playlist.browseId?.let { bid ->
                            liveDownloadJobs[bid]
                              ?: if (bid.startsWith("spotify:")) liveDownloadJobs["SP_${bid.removePrefix("spotify:")}"] else null
                          }
                      if (matchedJob != null) {
                        downloadCoordinator.aggregateFor(
                          collectionId = matchedJob.collectionId,
                          songIds = matchedJob.songIds,
                          downloads = liveDownloads,
                          pinnedIds = livePinnedIds,
                        )
                      } else null
                    }
                  LibrarySwipeToPinRow(
                    isPinned = item.isPinned,
                    onTogglePin = {
                      val nowPinned = viewModel.togglePin(item.key)
                      if (!nowPinned && !item.isPinned) {
                        Toast.makeText(
                            context,
                            "You can pin up to ${LibraryActivityStore.MAX_PINS} items",
                            Toast.LENGTH_SHORT,
                          )
                          .show()
                      }
                    },
                    modifier = Modifier.animateItem(),
                  ) {
                    UnifiedPlaylistRow(
                      playlist = item.data,
                      isPinned = item.isPinned,
                      prefShowIds = prefShowIds,
                      downloadAggregate = plAgg,
                      onClick = {
                        viewModel.markOpened(item.key)
                        navController.navigate(LibraryClassifier.playlistRoute(item.data.playlist, prefShowIds))
                      },
                      onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        actionSheetItem = item
                      },
                      onMoreClick = {
                        val isYourEp = LibraryClassifier.isYourEpisodes(item.data.playlist)
                        menuState.show {
                          if (isYourEp) {
                            echo.music.iad1tya.ui.menu.YourEpisodesMenu(
                              playlistId = item.data.id,
                              coroutineScope = coroutineScope,
                              onDismiss = menuState::dismiss,
                            )
                          } else {
                            PlaylistMenu(
                              playlist = item.data,
                              coroutineScope = coroutineScope,
                              onDismiss = menuState::dismiss,
                            )
                          }
                        }
                      },
                    )
                  }
                }

                is LibraryFeedItem.FollowedArtist ->
                  ArtistListItem(
                    artist = item.data,
                    subtitleOverride = "Artist",
                    trailingContent = {
                      IconButton(
                        onClick = {
                          menuState.show {
                            ArtistMenu(
                              originalArtist = item.data,
                              coroutineScope = coroutineScope,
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
                    },
                    modifier =
                      Modifier.fillMaxWidth()
                        .animateItem()
                        .combinedClickable(
                          onClick = {
                            viewModel.markOpened(item.key)
                            navController.navigate(
                              LibraryClassifier.artistRoute(item.data.id, item.data.artist.name),
                            )
                          },
                          onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            actionSheetItem = item
                          },
                        ),
                  )

                is LibraryFeedItem.SavedAlbum ->
                  AlbumListItem(
                    album = item.data,
                    isActive = item.data.id == mediaMetadata?.album?.id,
                    isPlaying = isPlaying,
                    subtitleOverride =
                      echo.music.iad1tya.ui.component.CadenceSubtitleFormatter.format(
                        "Album",
                        item.data.artists.joinToString(", ") { it.name }.ifBlank { null },
                        rowTitle = item.data.album.title,
                      ),
                    trailingContent = {
                      IconButton(
                        onClick = {
                          menuState.show {
                            AlbumMenu(
                              originalAlbum = item.data,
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
                    },
                    modifier =
                      Modifier.fillMaxWidth()
                        .animateItem()
                        .combinedClickable(
                          onClick = {
                            viewModel.markOpened(item.key)
                            navController.navigate(LibraryClassifier.albumRoute(item.data.id))
                          },
                          onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            actionSheetItem = item
                          },
                        ),
                  )
              }
            }
            if (hiddenOverflowCount > 0) {
              item(key = "more_playlists_expander", contentType = CONTENT_TYPE_HEADER) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 10.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(CadenceTokens.surfaceCard)
                      .combinedClickable(onClick = { showAllPlaylists = true })
                      .padding(vertical = 12.dp),
                ) {
                  Text(
                    text = "More playlists & items ($hiddenOverflowCount)",
                    style = MaterialTheme.typography.labelLarge,
                    color = CadenceTokens.textPrimary,
                  )
                }
              }
            } else if (showAllPlaylists && listFeedItems.size > defaultListBudget && normalizedQuery.isEmpty()) {
              item(key = "fewer_playlists_expander", contentType = CONTENT_TYPE_HEADER) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 10.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(CadenceTokens.surfaceCard)
                      .combinedClickable(onClick = { showAllPlaylists = false })
                      .padding(vertical = 12.dp),
                ) {
                  Text(
                    text = "Show less",
                    style = MaterialTheme.typography.labelLarge,
                    color = CadenceTokens.textSecondary,
                  )
                }
              }
            }
          }
          }
          val dateFmt = remember { java.time.format.DateTimeFormatter.ofPattern("MMM yyyy") }
          SpotifyFastScroller(
            lazyListState = lazyListState,
            itemCount = displayedListItems.size,
            headerItemCount = if (pinnedGridItems.isNotEmpty()) 2 else 1,
            resetKey = Triple(sortType, sortDescending, normalizedQuery),
            labelForIndex = { idx ->
              val item = listFeedItems.getOrNull(idx) ?: return@SpotifyFastScroller null
              when (sortType) {
                MixSortType.NAME -> item.title.firstOrNull()?.uppercaseChar()?.toString()
                MixSortType.LAST_UPDATED -> {
                  val ms = item.lastActivityAt
                  if (ms > 0L) {
                    java.time.Instant.ofEpochMilli(ms)
                      .atZone(java.time.ZoneId.systemDefault())
                      .format(dateFmt)
                      .uppercase()
                  } else {
                    item.title.firstOrNull()?.uppercaseChar()?.toString()
                  }
                }
                else -> item.title.firstOrNull()?.uppercaseChar()?.toString()
              }
            },
          )
        }
      }

      LibraryViewType.GRID -> {
        val libCols =
          echo.music.iad1tya.ui.adaptive.adaptiveGridColumns(
            paneWidthDp = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current,
            minTileWidth = 116.dp,
            minColumns = 3,
            maxColumns = 6,
            horizontalPadding = 32.dp,
            spacing = 8.dp,
          )
        LazyVerticalGrid(
          state = lazyGridState,
          columns = GridCells.Fixed(libCols),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
          modifier = Modifier.fillMaxSize(),
        ) {
          if (hasHeaderFilter) {
            item(
              key = "filter",
              span = { GridItemSpan(maxLineSpan) },
              contentType = CONTENT_TYPE_HEADER,
            ) {
              filterContent()
            }
          }

          item(
            key = "header",
            span = { GridItemSpan(maxLineSpan) },
            contentType = CONTENT_TYPE_HEADER,
          ) {
            headerContent()
          }

          if (pinnedGridItems.isNotEmpty()) {
            item(
              key = "pinned_grid_block_grid",
              span = { GridItemSpan(maxLineSpan) },
              contentType = "pinned_grid",
            ) {
              PinnedLibraryTwoColumnGrid(
                items = pinnedGridItems,
                onItemClick = { item ->
                  viewModel.markOpened(item.key)
                  when (item) {
                    is LibraryFeedItem.Smart -> navController.navigate(item.route)
                    is LibraryFeedItem.UserPlaylist ->
                      navController.navigate(LibraryClassifier.playlistRoute(item.data.playlist, prefShowIds))
                    is LibraryFeedItem.FollowedArtist ->
                      navController.navigate(LibraryClassifier.artistRoute(item.data.id, item.data.artist.name))
                    is LibraryFeedItem.SavedAlbum ->
                      navController.navigate(LibraryClassifier.albumRoute(item.data.id))
                  }
                },
                onItemLongClick = { item ->
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  actionSheetItem = item
                },
                modifier = Modifier.padding(bottom = 8.dp),
              )
            }
          }

          if (!hasLoaded && unifiedItems.isEmpty()) {
            items(
              count = 6,
              key = { "lib_grid_skel_$it" },
              contentType = { "skeleton" },
              span = { GridItemSpan(maxLineSpan) },
            ) {
              echo.music.iad1tya.ui.component.shimmer.ListItemPlaceHolder()
            }
          } else items(
            items = listFeedItems,
            key = { it.key },
            contentType = { it::class.simpleName ?: CONTENT_TYPE_PLAYLIST },
          ) { item ->
            when (item) {
              is LibraryFeedItem.Smart ->
                SpotifySmartCollectionGridTile(
                  title = item.title,
                  subtitle = item.subtitle,
                  iconRes = item.iconRes,
                  gradientColors = item.gradientColors,
                  onClick = {
                    viewModel.markOpened(item.key)
                    navController.navigate(item.route)
                  },
                  modifier = Modifier.animateItem(),
                )

              is LibraryFeedItem.UserPlaylist ->
                LibraryPlaylistGridItem(
                  navController = navController,
                  menuState = menuState,
                  coroutineScope = coroutineScope,
                  playlist = item.data,
                  modifier = Modifier.animateItem(),
                )

              is LibraryFeedItem.FollowedArtist ->
                ArtistGridItem(
                  artist = item.data,
                  fillMaxWidth = true,
                  modifier =
                    Modifier.fillMaxWidth()
                      .animateItem()
                      .combinedClickable(
                        onClick = {
                          viewModel.markOpened(item.key)
                          navController.navigate(
                            LibraryClassifier.artistRoute(item.data.id, item.data.artist.name),
                          )
                        },
                        onLongClick = {
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          actionSheetItem = item
                        },
                      ),
                )

              is LibraryFeedItem.SavedAlbum ->
                AlbumGridItem(
                  album = item.data,
                  isActive = item.data.id == mediaMetadata?.album?.id,
                  isPlaying = isPlaying,
                  coroutineScope = coroutineScope,
                  fillMaxWidth = true,
                  modifier =
                    Modifier.fillMaxWidth()
                      .animateItem()
                      .combinedClickable(
                        onClick = {
                          viewModel.markOpened(item.key)
                          navController.navigate(LibraryClassifier.albumRoute(item.data.id))
                        },
                        onLongClick = {
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          actionSheetItem = item
                        },
                      ),
                )
            }
          }
        }
        SpotifyFastGridScroller(
          lazyGridState = lazyGridState,
          itemCount = listFeedItems.size,
          headerItemCount = if (pinnedGridItems.isNotEmpty()) 2 else 1,
          resetKey = Triple(sortType, sortDescending, normalizedQuery),
          labelForIndex = { idx ->
            listFeedItems.getOrNull(idx)?.title?.firstOrNull()?.uppercaseChar()?.toString()
          },
        )
      }
    }
  }

  // Long-press unified Spotify-style action sheet:
  // Podcasts -> LibraryPodcastActionSheet ("Stop Following" + "Pin podcast" with Undo)
  // Playlists / Smart / Albums / Artists -> clean unified sheet
  actionSheetItem?.let { target ->
    val isPodcastTarget =
      target is LibraryFeedItem.UserPlaylist &&
        LibraryClassifier.isPodcastShow(target.data.playlist, prefShowIds)

    if (isPodcastTarget && target is LibraryFeedItem.UserPlaylist) {
      val podcastDb = echo.music.iad1tya.LocalDatabase.current
      val pl = target.data
      LibraryPodcastActionSheet(
        title = pl.playlist.name,
        subtitle = "Podcast",
        thumbnailUrl = pl.thumbnails.firstOrNull() ?: pl.playlist.thumbnailUrl,
        isPinned = target.isPinned,
        onStopFollowing = {
          val removedShowBrowseId = pl.playlist.browseId
          val removedEntity = pl.playlist
          val targetId = removedShowBrowseId?.takeIf { it.isNotBlank() } ?: pl.id
          viewModel.removeActivityKey(target.key)
          coroutineScope.launch(Dispatchers.IO) {
            echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
              context = context,
              database = podcastDb,
              targetId = targetId,
              follow = false,
              displayName = removedEntity.name,
              thumbnailUrl = removedEntity.thumbnailUrl,
              deferRemoteMs = 4_000L,
              deferSpeedDialDbId = pl.id,
            )
          }
          snackbarHostState?.let { host ->
            coroutineScope.launch {
              val res =
                host.showSnackbar(
                  message = "Unfollowed ${removedEntity.name}",
                  actionLabel = "Undo",
                  duration = androidx.compose.material3.SnackbarDuration.Short,
                )
              if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                coroutineScope.launch(Dispatchers.IO) {
                  echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
                    context = context,
                    database = podcastDb,
                    targetId = targetId,
                    follow = true,
                    displayName = removedEntity.name,
                    thumbnailUrl = removedEntity.thumbnailUrl,
                  )
                }
              }
            }
          }
        },
        onTogglePin = {
          val nowPinned = viewModel.togglePin(target.key)
          if (!nowPinned && !target.isPinned) {
            Toast.makeText(
                context,
                "All ${LibraryActivityStore.MAX_PINS} pin slots are full — unpin one to replace",
                Toast.LENGTH_SHORT,
              )
              .show()
          }
        },
        onDismiss = { actionSheetItem = null },
      )
      return@let
    }

    CadenceModalSheet(
      onDismissRequest = { actionSheetItem = null },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Text(
          text = target.title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )

        val transparentItemColors =
          androidx.compose.material3.ListItemDefaults.colors(
            containerColor = Color.Transparent,
            headlineColor = CadenceTokens.textPrimary,
            leadingIconColor = CadenceTokens.textPrimary,
          )

        ListItem(
          colors = transparentItemColors,
          headlineContent = {
            Text(if (target.isPinned) "Unpin from top" else "Pin to top")
          },
          leadingContent = {
            Icon(
              painter = painterResource(R.drawable.ic_push_pin),
              contentDescription = null,
              tint = if (target.isPinned) CadenceTokens.accent else CadenceTokens.textPrimary,
              modifier = Modifier.size(20.dp),
            )
          },
          modifier =
            Modifier.combinedClickable(
              onClick = {
                val nowPinned = viewModel.togglePin(target.key)
                if (!nowPinned && !target.isPinned) {
                  Toast.makeText(
                      context,
                      "You can pin up to ${LibraryActivityStore.MAX_PINS} items",
                      Toast.LENGTH_SHORT,
                    )
                    .show()
                }
                actionSheetItem = null
              },
            ),
        )

        if (target.isPinned && activitySnapshot.pinnedOrder.size > 1) {
          val idx = activitySnapshot.pinIndex(target.key)
          if (idx > 0) {
            ListItem(
              colors = transparentItemColors,
              headlineContent = { Text("Move pin up") },
              leadingContent = {
                Icon(
                  painter = painterResource(R.drawable.arrow_upward),
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
              },
              modifier =
                Modifier.combinedClickable(
                  onClick = {
                    viewModel.movePin(target.key, -1)
                    actionSheetItem = null
                  },
                ),
            )
          }
          if (idx in 0 until activitySnapshot.pinnedOrder.lastIndex) {
            ListItem(
              colors = transparentItemColors,
              headlineContent = { Text("Move pin down") },
              leadingContent = {
                Icon(
                  painter = painterResource(R.drawable.arrow_downward),
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
              },
              modifier =
                Modifier.combinedClickable(
                  onClick = {
                    viewModel.movePin(target.key, 1)
                    actionSheetItem = null
                  },
                ),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedLibraryTwoColumnGrid(
  items: List<LibraryFeedItem>,
  onItemClick: (LibraryFeedItem) -> Unit,
  onItemLongClick: (LibraryFeedItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val configuration = androidx.compose.ui.platform.LocalConfiguration.current
  val pinColumns = if (configuration.screenWidthDp >= 600) 4 else 2
  val rows = remember(items, pinColumns) { items.chunked(pinColumns) }
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
  ) {
    rows.forEach { rowItems ->
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        rowItems.forEach { item ->
          val interaction = remember { MutableInteractionSource() }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 56.dp)
                .cadencePressScale(interaction, pressedScale = 0.97f)
                .clip(RoundedCornerShape(6.dp))
                .background(CadenceTokens.surfaceCard)
                .combinedClickable(
                  interactionSource = interaction,
                  indication = null,
                  onClick = { onItemClick(item) },
                  onLongClick = { onItemLongClick(item) },
                ),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.size(56.dp).background(CadenceTokens.surfaceElevated),
            ) {
              when (item) {
                is LibraryFeedItem.Smart -> {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize().background(Brush.linearGradient(item.gradientColors)),
                  ) {
                    Icon(
                      painter = painterResource(item.iconRes),
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
                is LibraryFeedItem.UserPlaylist -> {
                  if (LibraryClassifier.isYourEpisodes(item.data.playlist)) {
                    echo.music.iad1tya.ui.menu.YourEpisodesTile(sizeDp = 56)
                  } else {
                    PlaylistThumbnail(
                      thumbnails = item.data.thumbnails,
                      size = 56.dp,
                      shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp),
                      placeHolder = {
                        Box(
                          contentAlignment = Alignment.Center,
                          modifier = Modifier.fillMaxSize().background(CadenceTokens.surfaceElevated),
                        ) {
                          Icon(
                            painter = painterResource(R.drawable.music_note),
                            contentDescription = null,
                            tint = CadenceTokens.textSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(22.dp),
                          )
                        }
                      },
                    )
                  }
                }
                is LibraryFeedItem.FollowedArtist -> {
                  val thumbContext = LocalContext.current
                  val thumbPx = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.roundToPx() }
                  val thumbRequest =
                    remember(item.data.artist.thumbnailUrl, thumbPx) {
                      echo.music.iad1tya.utils.ArtworkCacheKey.request(
                        context = thumbContext,
                        rawUrl = item.data.artist.thumbnailUrl,
                        sizePx = thumbPx,
                      )
                    }
                  coil3.compose.AsyncImage(
                    model = thumbRequest,
                    contentDescription = item.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().padding(4.dp).clip(CircleShape),
                  )
                }
                is LibraryFeedItem.SavedAlbum -> {
                  val thumbContext = LocalContext.current
                  val thumbPx = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.roundToPx() }
                  val thumbRequest =
                    remember(item.data.album.thumbnailUrl, thumbPx) {
                      echo.music.iad1tya.utils.ArtworkCacheKey.request(
                        context = thumbContext,
                        rawUrl = item.data.album.thumbnailUrl,
                        sizePx = thumbPx,
                      )
                    }
                  coil3.compose.AsyncImage(
                    model = thumbRequest,
                    contentDescription = item.title,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                }
              }
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f).padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            ) {
              Text(
                text = item.title,
                color = CadenceTokens.textPrimary,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Spacer(Modifier.width(4.dp))
              Icon(
                painter = painterResource(R.drawable.ic_push_pin),
                contentDescription = "Pinned",
                tint = CadenceTokens.accent,
                modifier = Modifier.size(12.dp),
              )
            }
          }
        }
        repeat(2 - rowItems.size) {
          Spacer(Modifier.weight(1f))
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UnifiedPlaylistRow(
  playlist: Playlist,
  isPinned: Boolean,
  prefShowIds: Set<String> = emptySet(),
  downloadAggregate: echo.music.iad1tya.playback.CollectionDownloadAggregate? = null,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onMoreClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isYourEpisodes = LibraryClassifier.isYourEpisodes(playlist.playlist)
  val isPodcastShow = LibraryClassifier.isPodcastShow(playlist.playlist, prefShowIds)
  val subtitle = LibraryClassifier.playlistSubtitle(playlist, prefShowIds)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
  ) {
    if (isYourEpisodes) {
      echo.music.iad1tya.ui.menu.YourEpisodesTile(sizeDp = 56)
    } else {
      PlaylistThumbnail(
        thumbnails = playlist.thumbnails,
        size = 56.dp,
        shape = RoundedCornerShape(6.dp),
        placeHolder = {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().background(CadenceTokens.surfaceElevated),
        ) {
          Icon(
            painter = painterResource(R.drawable.music_note),
            contentDescription = null,
            tint = CadenceTokens.textSecondary.copy(alpha = 0.7f),
            modifier = Modifier.size(24.dp),
          )
        }
      },
    )
    }

    Spacer(Modifier.width(14.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = playlist.playlist.name,
        color = CadenceTokens.textPrimary,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (isPinned) {
          Icon(
            painter = painterResource(R.drawable.ic_push_pin),
            contentDescription = "Pinned",
            tint = CadenceTokens.accent,
            modifier = Modifier.size(12.dp),
          )
        }
        if (downloadAggregate != null) {
          when (downloadAggregate.status) {
            echo.music.iad1tya.playback.CollectionDownloadStatus.COMPLETED -> {
              echo.music.iad1tya.ui.component.Icon.Download(
                state = androidx.media3.exoplayer.offline.Download.STATE_COMPLETED,
                percentDownloaded = 100f,
                isPinned = true,
              )
            }
            echo.music.iad1tya.playback.CollectionDownloadStatus.DOWNLOADING,
            echo.music.iad1tya.playback.CollectionDownloadStatus.PREPARING -> {
              echo.music.iad1tya.ui.component.Icon.Download(
                state = androidx.media3.exoplayer.offline.Download.STATE_DOWNLOADING,
                percentDownloaded = downloadAggregate.progressFraction * 100f,
              )
            }
            echo.music.iad1tya.playback.CollectionDownloadStatus.PAUSED -> {
              echo.music.iad1tya.ui.component.Icon.Download(
                state = androidx.media3.exoplayer.offline.Download.STATE_QUEUED,
              )
            }
            else -> {}
          }
        }
        if (!isYourEpisodes && !isPodcastShow) {
          val isSpotifySrc = LibraryClassifier.isSpotifyPlaylist(playlist.playlist)
          val isLocalSrc = LibraryClassifier.isEditablePlaylist(playlist.playlist) && !isSpotifySrc
          val sourceDotColor =
            when {
              isSpotifySrc -> CadenceTokens.spotifyBrand
              isLocalSrc -> CadenceTokens.textTertiary
              else -> CadenceTokens.negative
            }
          Box(
            modifier =
              Modifier.size(6.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(sourceDotColor),
          )
        }
        Text(
          text =
            if (
              downloadAggregate?.status ==
                echo.music.iad1tya.playback.CollectionDownloadStatus.DOWNLOADING
            ) {
              "Downloading ${downloadAggregate.completedCount}/${downloadAggregate.totalCount} • $subtitle"
            } else subtitle,
          color = CadenceTokens.textSecondary,
          fontSize = 13.sp,
          lineHeight = 18.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    if (!isPodcastShow) {
      IconButton(onClick = onMoreClick) {
        Icon(
          painter = painterResource(R.drawable.more_vert),
          contentDescription = stringResource(R.string.more_options),
          tint = CadenceTokens.textSecondary,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}
