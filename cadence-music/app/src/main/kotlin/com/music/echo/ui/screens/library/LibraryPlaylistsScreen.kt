package echo.music.iad1tya.ui.screens.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.music.innertube.utils.parseCookieString
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.CONTENT_TYPE_HEADER
import echo.music.iad1tya.constants.CONTENT_TYPE_PLAYLIST
import echo.music.iad1tya.constants.GridItemSize
import echo.music.iad1tya.constants.GridItemsSizeKey
import echo.music.iad1tya.constants.GridThumbnailHeight
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.LibraryViewType
import echo.music.iad1tya.constants.PlaylistSortDescendingKey
import echo.music.iad1tya.constants.PlaylistSortType
import echo.music.iad1tya.constants.PlaylistSortTypeKey
import echo.music.iad1tya.constants.PlaylistViewTypeKey
import echo.music.iad1tya.constants.ShowBottomPlaylistKey
import echo.music.iad1tya.constants.ShowCachedPlaylistKey
import echo.music.iad1tya.constants.ShowDownloadedPlaylistKey
import echo.music.iad1tya.constants.ShowExportedPlaylistKey
import echo.music.iad1tya.constants.ShowLikedPlaylistKey
import echo.music.iad1tya.constants.ShowTopPlaylistKey
import echo.music.iad1tya.constants.YtmSyncKey
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.ui.component.AutoPlaylistButton
import echo.music.iad1tya.ui.component.LibraryPlaylistGridItem
import echo.music.iad1tya.ui.component.LibraryPlaylistListItem
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.NothingSectionHeader
import echo.music.iad1tya.ui.component.SortHeader
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.LibraryPlaylistsViewModel
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class PlaylistSourceSubFilter(val label: String) {
  ALL("All"),
  BY_YOU("By You"),
  YT_MUSIC("YT Music"),
  SPOTIFY("Spotify"),
}

@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun LibraryPlaylistsScreen(
  navController: NavController,
  filterContent: @Composable () -> Unit,
  searchQuery: String = "",
  viewModel: LibraryPlaylistsViewModel = hiltViewModel(),
  initialTextFieldValue: String? = null,
  allowSyncing: Boolean = true,
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current

  val coroutineScope = rememberCoroutineScope()

  var viewType by rememberEnumPreference(PlaylistViewTypeKey, LibraryViewType.LIST)
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(PlaylistSortTypeKey, PlaylistSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(PlaylistSortDescendingKey, true)
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)

  val playlists by viewModel.allPlaylists.collectAsStateWithLifecycle()
  val contextForShows = androidx.compose.ui.platform.LocalContext.current
  val liveKnownShowTypes by
    remember {
      echo.music.iad1tya.utils.PodcastShowStore.currentInstance()?.knownShowTypeIds
        ?: kotlinx.coroutines.flow.flowOf(emptySet())
    }.collectAsStateWithLifecycle(initialValue = emptySet())
  val liveFollowedShowKeys by
    echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
  var fallbackFollowedShowIds by remember { mutableStateOf<Set<String>>(emptySet()) }
  LaunchedEffect(liveKnownShowTypes, liveFollowedShowKeys) {
    if (liveKnownShowTypes.isEmpty() && liveFollowedShowKeys.isEmpty()) {
      fallbackFollowedShowIds =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          val prefs =
            contextForShows.getSharedPreferences("podcast_shows", android.content.Context.MODE_PRIVATE)
          buildSet {
            addAll(prefs.getStringSet("known_show_type_ids", emptySet()).orEmpty())
            addAll(prefs.getStringSet("ids", emptySet()).orEmpty())
          }
        }
    }
  }
  val followedShowIds =
    remember(liveKnownShowTypes, liveFollowedShowKeys, fallbackFollowedShowIds) {
      if (liveKnownShowTypes.isNotEmpty() || liveFollowedShowKeys.isNotEmpty()) {
        liveKnownShowTypes + liveFollowedShowKeys
      } else {
        fallbackFollowedShowIds
      }
    }
  var sourceSubFilter by remember { androidx.compose.runtime.mutableStateOf(PlaylistSourceSubFilter.ALL) }
  val normalizedQuery = searchQuery.trim()
  val filteredPlaylists =
    remember(playlists, followedShowIds, sourceSubFilter, normalizedQuery) {
      playlists
        .distinctBy { it.id }
        .filter { p ->
          val entity = p.playlist
          if (!LibraryClassifier.isRegularPlaylist(entity, followedShowIds)) return@filter false
          if (LibraryClassifier.isSpotifyYourEpisodes(entity)) return@filter false
          // Skip empty remote playlists (like synced 0-song Spotify playlists),
          // while keeping user-created local empty playlists so you can add songs to them.
          val isRemoteEmpty =
            !entity.isLocal &&
              !entity.isEditable &&
              maxOf(p.songCount, entity.remoteSongCount ?: 0) == 0
          !isRemoteEmpty
        }
        .filter { p ->
          when (sourceSubFilter) {
            PlaylistSourceSubFilter.ALL -> true
            PlaylistSourceSubFilter.BY_YOU ->
              LibraryClassifier.isEditablePlaylist(p.playlist, followedShowIds)
            PlaylistSourceSubFilter.YT_MUSIC ->
              !LibraryClassifier.isSpotifyPlaylist(p.playlist) &&
                !LibraryClassifier.isEditablePlaylist(p.playlist, followedShowIds) &&
                !p.playlist.browseId.isNullOrBlank()
            PlaylistSourceSubFilter.SPOTIFY -> LibraryClassifier.isSpotifyPlaylist(p.playlist)
          }
        }
        .filter {
          normalizedQuery.isEmpty() ||
            it.playlist.name.contains(normalizedQuery, ignoreCase = true)
        }
    }

  val lazyListState = rememberLazyListState()
  val lazyGridState = rememberLazyGridState()

  val backStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsStateWithLifecycle()

  val (innerTubeCookie) = rememberPreference(InnerTubeCookieKey, "")
  val isLoggedIn = remember(innerTubeCookie) { "SAPISID" in parseCookieString(innerTubeCookie) }

  val (ytmSync) = rememberPreference(YtmSyncKey, true)

  LaunchedEffect(Unit) {
    if (ytmSync) {
      withContext(Dispatchers.IO) { viewModel.sync() }
    }
  }

  LaunchedEffect(scrollToTop?.value) {
    if (scrollToTop?.value == true) {
      when (viewType) {
        LibraryViewType.LIST -> lazyListState.animateScrollToItem(0)
        LibraryViewType.GRID -> lazyGridState.animateScrollToItem(0)
      }
      backStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  LaunchedEffect(sourceSubFilter, sortType, sortDescending, normalizedQuery) {
    when (viewType) {
      LibraryViewType.LIST -> if (lazyListState.firstVisibleItemIndex > 0) lazyListState.scrollToItem(0)
      LibraryViewType.GRID -> if (lazyGridState.firstVisibleItemIndex > 0) lazyGridState.scrollToItem(0)
    }
  }
  val subFilterChips =
    @Composable {
      androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
      ) {
        PlaylistSourceSubFilter.entries.forEach { chip ->
          val selected = sourceSubFilter == chip
          androidx.compose.material3.FilterChip(
            selected = selected,
            onClick = { sourceSubFilter = chip },
            label = {
              Text(
                text = chip.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
              )
            },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
            colors =
              androidx.compose.material3.FilterChipDefaults.filterChipColors(
                selectedContainerColor = echo.music.iad1tya.ui.theme.CadenceTokens.accent,
                selectedLabelColor = Color.Black,
              ),
          )
        }
      }
    }

  val headerContent =
    @Composable {
      androidx.compose.foundation.layout.Column {
        subFilterChips()
        SpotifyMinimalSortHeader(
          sortType = sortType,
          sortDescending = sortDescending,
          onSortTypeChange = onSortTypeChange,
          onSortDescendingChange = onSortDescendingChange,
          sortTypeText = { sortType ->
            when (sortType) {
              PlaylistSortType.CREATE_DATE -> R.string.sort_by_create_date
              PlaylistSortType.NAME -> R.string.sort_by_name
              PlaylistSortType.SONG_COUNT -> R.string.sort_by_song_count
              PlaylistSortType.LAST_UPDATED -> R.string.sort_by_last_updated
            }
          },
          trailingText =
            pluralStringResource(R.plurals.n_playlist, filteredPlaylists.size, filteredPlaylists.size),
          viewType = viewType,
          onToggleViewType = {
            viewType =
              if (viewType == LibraryViewType.LIST) LibraryViewType.GRID
              else LibraryViewType.LIST
          },
        )
      }
    }

  Box(
    modifier = Modifier.fillMaxSize(),
  ) {
    when (viewType) {
      LibraryViewType.LIST -> {
        val distinctPlaylists = filteredPlaylists
        LazyColumn(
          state = lazyListState,
          contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
          item(
            key = "filter",
            contentType = CONTENT_TYPE_HEADER,
          ) {
            filterContent()
          }

          item(
            key = "header",
            contentType = CONTENT_TYPE_HEADER,
          ) {
            headerContent()
          }

          distinctPlaylists.let { playlists ->
            if (playlists.isEmpty()) {
              item(key = "empty_placeholder") {
                androidx.compose.foundation.layout.Column(
                  modifier =
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 56.dp),
                  horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                ) {
                  androidx.compose.material3.Text(
                    text =
                      if (normalizedQuery.isNotEmpty()) "No playlists match \"$normalizedQuery\""
                      else if (sourceSubFilter != PlaylistSourceSubFilter.ALL) "No ${sourceSubFilter.label} playlists yet"
                      else "No playlists yet",
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                  )
                  Spacer(Modifier.height(6.dp))
                  androidx.compose.material3.Text(
                    text = "Tap + above to create or import a playlist",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            items(
              items = distinctPlaylists,
              key = { it.id },
              contentType = { CONTENT_TYPE_PLAYLIST },
            ) { playlist ->
              val spotifySubtitle = LibraryClassifier.playlistSubtitle(playlist, followedShowIds)
              LibraryPlaylistListItem(
                navController = navController,
                menuState = menuState,
                coroutineScope = coroutineScope,
                playlist = playlist,
                subtitleOverride = spotifySubtitle,
                showTrailingMenu = false,
                modifier = Modifier.animateItem(),
              )
            }
          }
        }
        val listItems = distinctPlaylists
        val dateFmt = remember { java.time.format.DateTimeFormatter.ofPattern("MMM yyyy") }
        SpotifyFastScroller(
          lazyListState = lazyListState,
          itemCount = listItems.size,
          headerItemCount = 2,
          resetKey = Triple(sourceSubFilter, sortType, normalizedQuery),
          labelForIndex = { idx ->
            val p = listItems.getOrNull(idx) ?: return@SpotifyFastScroller null
            when (sortType) {
              PlaylistSortType.NAME -> p.playlist.name.firstOrNull()?.uppercaseChar()?.toString()
              PlaylistSortType.CREATE_DATE ->
                p.playlist.bookmarkedAt?.format(dateFmt)?.uppercase()
                  ?: p.playlist.lastUpdateTime?.format(dateFmt)?.uppercase()
                  ?: "RECENT"
              else -> p.playlist.name.firstOrNull()?.uppercaseChar()?.toString()
            }
          },
        )
      }
      LibraryViewType.GRID -> {
        val plCols =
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
          columns = GridCells.Fixed(plCols),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
        ) {
          item(
            key = "filter",
            span = { GridItemSpan(maxLineSpan) },
            contentType = CONTENT_TYPE_HEADER,
          ) {
            filterContent()
          }

          item(
            key = "header",
            span = { GridItemSpan(maxLineSpan) },
            contentType = CONTENT_TYPE_HEADER,
          ) {
            headerContent()
          }

          filteredPlaylists.let { list ->
            if (list.isEmpty()) {
              item(key = "empty_grid_spacer", span = { GridItemSpan(maxLineSpan) }, contentType = "spacer") {}
            }

            items(
              items = list,
              key = { it.id },
              contentType = { CONTENT_TYPE_PLAYLIST },
            ) { playlist ->
              LibraryPlaylistGridItem(
                navController = navController,
                menuState = menuState,
                coroutineScope = coroutineScope,
                playlist = playlist,
                modifier = Modifier.animateItem(),
              )
            }
          }
        }
        val gridItems = filteredPlaylists
        SpotifyFastGridScroller(
          lazyGridState = lazyGridState,
          itemCount = gridItems.size,
          headerItemCount = 2,
          resetKey = Triple(sourceSubFilter, sortType, normalizedQuery),
          labelForIndex = { idx ->
            gridItems.getOrNull(idx)?.playlist?.name?.firstOrNull()?.uppercaseChar()?.toString()
          },
        )
      }
    }
  }
}
