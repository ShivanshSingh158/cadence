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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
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
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.viewmodels.NewReleaseViewModel

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NewReleaseScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: NewReleaseViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val newReleaseAlbums by viewModel.newReleaseAlbums.collectAsStateWithLifecycle()

  val coroutineScope = rememberCoroutineScope()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
  val titleText = stringResource(R.string.new_release_albums)
  val accentColor =
    androidx.compose.runtime.remember(titleText) {
      echo.music.iad1tya.ui.screens.discovery.resolveDiscoveryAccent("#558B1E", titleText)
    }
  val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
  val collapsed by
    androidx.compose.runtime.remember {
      androidx.compose.runtime.derivedStateOf {
        gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 90
      }
    }
  val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

  androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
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
      modifier = Modifier.fillMaxSize(),
    ) {
      item(
        key = "nr_hero",
        span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
      ) {
        echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryHeroHeader(
          title = titleText,
          subtitle =
            if (newReleaseAlbums.isNotEmpty()) "${newReleaseAlbums.size} fresh albums"
            else null,
          accentColor = accentColor,
        )
      }

      items(
        items = newReleaseAlbums.distinctBy { it.id },
        key = { it.id },
      ) { album ->
        YouTubeGridItem(
          item = album,
          isActive = mediaMetadata?.album?.id == album.id,
          isPlaying = isPlaying,
          fillMaxWidth = true,
          coroutineScope = coroutineScope,
          modifier =
            Modifier.combinedClickable(
              onClick = { navController.navigate("album/${album.id}") },
              onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuState.show {
                  YouTubeAlbumMenu(
                    albumItem = album,
                    navController = navController,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
            ),
        )
      }

      if (newReleaseAlbums.isEmpty()) {
        item(
          key = "nr_shimmer",
          span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) },
        ) {
          echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryGridSkeleton(rows = 4)
        }
      }
    }

    val onShare =
      echo.music.iad1tya.ui.screens.discovery.rememberDiscoveryShareAction(
        title = titleText,
        thumbnailUrl = newReleaseAlbums.firstOrNull()?.thumbnail,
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
