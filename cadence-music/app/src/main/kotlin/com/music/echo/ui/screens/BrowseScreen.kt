package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.GridItemSize
import echo.music.iad1tya.constants.GridItemsSizeKey
import echo.music.iad1tya.constants.GridThumbnailHeight
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.YouTubeGridItem
import echo.music.iad1tya.ui.component.shimmer.GridItemPlaceHolder
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.viewmodels.BrowseViewModel

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  browseId: String?,
  viewModel: BrowseViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val title by viewModel.title.collectAsStateWithLifecycle()
  val items by viewModel.items.collectAsStateWithLifecycle()
  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
  val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

  val coroutineScope = rememberCoroutineScope()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  val titleText = title?.takeIf { it.isNotBlank() } ?: "Browse"
  val accentColor =
    androidx.compose.runtime.remember(titleText) {
      echo.music.iad1tya.ui.screens.discovery.resolveDiscoveryAccent(null, titleText)
    }
  val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
  val collapsed by
    androidx.compose.runtime.remember {
      androidx.compose.runtime.derivedStateOf {
        gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 90
      }
    }
  val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

  androidx.compose.foundation.layout.Box(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
    echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryBackdrop(accentColor = accentColor)
    LazyVerticalGrid(
      state = gridState,
      columns =
        GridCells.Adaptive(
          minSize = GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp,
        ),
      contentPadding =
        androidx.compose.foundation.layout.PaddingValues(
          start = 8.dp,
          end = 8.dp,
          bottom = bottomInset + 24.dp,
        ),
      modifier = androidx.compose.ui.Modifier.fillMaxSize(),
    ) {
      item(
        key = "browse_hero",
        span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
      ) {
        echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryHeroHeader(
          title = titleText,
          accentColor = accentColor,
        )
      }
      val loadedItems = items.orEmpty()
      if (isLoading && loadedItems.isEmpty()) {
        item(key = "browse_shimmer", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
          echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryGridSkeleton(rows = 4)
        }
      } else if (loadedItems.isEmpty()) {
        item(key = "browse_empty", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
          echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryEmptyState(
            message = errorMessage ?: "Nothing here right now.",
            onAction = viewModel::load,
          )
        }
      } else {
        val uniqueItems = loadedItems.distinctBy { it.id }
        val sectionSongs = uniqueItems.filterIsInstance<SongItem>()
        items(items = uniqueItems, key = { it.id }) { item ->
          YouTubeGridItem(
            item = item,
            isActive = item is SongItem && mediaMetadata?.id == item.id,
            isPlaying = isPlaying,
            fillMaxWidth = true,
            coroutineScope = coroutineScope,
            modifier =
              Modifier.combinedClickable(
                onClick = {
                  when (item) {
                    is SongItem -> {
                      if (item.id == mediaMetadata?.id) {
                        playerConnection.togglePlayPause()
                      } else {
                        val startIdx = sectionSongs.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                        playerConnection.playQueue(
                          queue =
                            ListQueue(
                              title = title?.takeIf { it.isNotBlank() } ?: "Episodes",
                              items = sectionSongs.map { it.toMediaMetadata().toMediaItem() },
                              startIndex = startIdx,
                            ),
                          expandPlayer = true,
                        )
                      }
                    }
                    is AlbumItem -> navController.navigate("album/${item.id}")
                    is PlaylistItem -> navController.navigate("online_playlist/${item.id}")
                    is ArtistItem -> navController.navigate("artist/${item.id}")
                  }
                },
                onLongClick = {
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
                      is PlaylistItem -> {
                        YouTubePlaylistMenu(
                          playlist = item,
                          coroutineScope = coroutineScope,
                          onDismiss = menuState::dismiss,
                        )
                      }
                      is ArtistItem -> {
                        YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
                      }
                    }
                  }
                },
              ),
          )
        }
      }
    }

    val onShare =
      echo.music.iad1tya.ui.screens.discovery.rememberDiscoveryShareAction(
        title = titleText,
        thumbnailUrl = items?.firstOrNull()?.thumbnail,
      )
    echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryTopBar(
      title = titleText,
      accentColor = accentColor,
      collapsed = collapsed,
      onBack = { navController.navigateUp() },
      onShare = onShare,
    )
  }
}
