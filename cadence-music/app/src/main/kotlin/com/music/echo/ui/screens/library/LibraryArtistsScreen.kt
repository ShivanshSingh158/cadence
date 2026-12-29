package echo.music.iad1tya.ui.screens.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ArtistFilter
import echo.music.iad1tya.constants.ArtistFilterKey
import echo.music.iad1tya.constants.ArtistSortDescendingKey
import echo.music.iad1tya.constants.ArtistSortType
import echo.music.iad1tya.constants.ArtistSortTypeKey
import echo.music.iad1tya.constants.ArtistViewTypeKey
import echo.music.iad1tya.constants.CONTENT_TYPE_ARTIST
import echo.music.iad1tya.constants.CONTENT_TYPE_HEADER
import echo.music.iad1tya.constants.GridItemSize
import echo.music.iad1tya.constants.GridItemsSizeKey
import echo.music.iad1tya.constants.GridThumbnailHeight
import echo.music.iad1tya.constants.LibraryViewType
import echo.music.iad1tya.constants.YtmSyncKey
import echo.music.iad1tya.ui.component.ChipsRow
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.LibraryArtistGridItem
import echo.music.iad1tya.ui.component.LibraryArtistListItem
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.SortHeader
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.LibraryArtistsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun LibraryArtistsScreen(
  navController: NavController,
  onDeselect: () -> Unit,
  searchQuery: String = "",
  viewModel: LibraryArtistsViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  var viewType by rememberEnumPreference(ArtistViewTypeKey, LibraryViewType.GRID)

  var filter by rememberEnumPreference(ArtistFilterKey, ArtistFilter.LIKED)
  val (sortType, onSortTypeChange) =
    rememberEnumPreference(ArtistSortTypeKey, ArtistSortType.CREATE_DATE)
  val (sortDescending, onSortDescendingChange) = rememberPreference(ArtistSortDescendingKey, true)
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  val (ytmSync) = rememberPreference(YtmSyncKey, true)

  val filterContent = @Composable {}

  LaunchedEffect(Unit) {
    if (ytmSync) {
      withContext(Dispatchers.IO) { viewModel.sync() }
    }
  }

  val rawArtists by viewModel.allArtists.collectAsStateWithLifecycle()
  val normalizedQuery = searchQuery.trim()
  val artists =
    remember(rawArtists, normalizedQuery) {
      if (normalizedQuery.isEmpty()) rawArtists
      else rawArtists.filter { it.artist.name.contains(normalizedQuery, ignoreCase = true) }
    }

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

  LaunchedEffect(sortType, sortDescending, normalizedQuery) {
    when (viewType) {
      LibraryViewType.LIST -> if (lazyListState.firstVisibleItemIndex > 0) lazyListState.scrollToItem(0)
      LibraryViewType.GRID -> if (lazyGridState.firstVisibleItemIndex > 0) lazyGridState.scrollToItem(0)
    }
  }

  val headerContent =
    @Composable {
      SpotifyMinimalSortHeader(
        sortType = sortType,
        sortDescending = sortDescending,
        onSortTypeChange = onSortTypeChange,
        onSortDescendingChange = onSortDescendingChange,
        sortTypeText = { sortType ->
          when (sortType) {
            ArtistSortType.CREATE_DATE -> R.string.sort_by_create_date
            ArtistSortType.NAME -> R.string.sort_by_name
            ArtistSortType.SONG_COUNT -> R.string.sort_by_song_count
            ArtistSortType.PLAY_TIME -> R.string.sort_by_play_time
          }
        },
        trailingText = pluralStringResource(R.plurals.n_artist, artists.size, artists.size),
        viewType = viewType,
        onToggleViewType = {
          viewType =
            if (viewType == LibraryViewType.LIST) LibraryViewType.GRID
            else LibraryViewType.LIST
        },
      )
    }

  Box(
    modifier = Modifier.fillMaxSize(),
  ) {
    when (viewType) {
      LibraryViewType.LIST -> {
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

          if (artists.isEmpty()) {
            item(key = "empty_placeholder") {
              EmptyPlaceholder(
                icon = R.drawable.artist,
                text = stringResource(R.string.library_artist_empty),
                modifier = Modifier.animateItem(),
              )
            }
          }

          items(
            items = artists.distinctBy { it.id },
            key = { it.id },
            contentType = { CONTENT_TYPE_ARTIST },
          ) { artist ->
            LibraryArtistListItem(
              navController = navController,
              menuState = menuState,
              coroutineScope = coroutineScope,
              modifier = Modifier.animateItem(),
              artist = artist,
            )
          }
        }
        val artistListItems = remember(artists) { artists.distinctBy { it.id } }
        SpotifyFastScroller(
          lazyListState = lazyListState,
          itemCount = artistListItems.size,
          headerItemCount = 2,
          resetKey = Triple(sortType, sortDescending, normalizedQuery),
          labelForIndex = { idx ->
            artistListItems.getOrNull(idx)?.artist?.name?.firstOrNull()?.uppercaseChar()?.toString()
          },
        )
      }
      LibraryViewType.GRID -> {
        val artCols =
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
          columns = GridCells.Fixed(artCols),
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

          if (artists.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
              EmptyPlaceholder(
                icon = R.drawable.artist,
                text = stringResource(R.string.library_artist_empty),
                modifier = Modifier.animateItem(),
              )
            }
          }

          items(
            items = artists.distinctBy { it.id },
            key = { it.id },
            contentType = { CONTENT_TYPE_ARTIST },
          ) { artist ->
            LibraryArtistGridItem(
              navController = navController,
              menuState = menuState,
              coroutineScope = coroutineScope,
              modifier = Modifier.animateItem(),
              artist = artist,
            )
          }
        }
        val artistGridItems = remember(artists) { artists.distinctBy { it.id } }
        SpotifyFastGridScroller(
          lazyGridState = lazyGridState,
          itemCount = artistGridItems.size,
          headerItemCount = 2,
          resetKey = Triple(sortType, sortDescending, normalizedQuery),
          labelForIndex = { idx ->
            artistGridItems.getOrNull(idx)?.artist?.name?.firstOrNull()?.uppercaseChar()?.toString()
          },
        )
      }
    }
  }
}
