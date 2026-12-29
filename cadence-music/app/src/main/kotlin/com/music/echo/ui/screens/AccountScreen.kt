package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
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
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.GridItemSize
import echo.music.iad1tya.constants.GridItemsSizeKey
import echo.music.iad1tya.constants.GridThumbnailHeight
import echo.music.iad1tya.ui.component.ChipsRow
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.YouTubeGridItem
import echo.music.iad1tya.ui.component.shimmer.GridItemPlaceHolder
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.viewmodels.AccountContentType
import echo.music.iad1tya.viewmodels.AccountViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AccountScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: AccountViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current

  val coroutineScope = rememberCoroutineScope()

  val playlists by viewModel.playlists.collectAsStateWithLifecycle()
  val albums by viewModel.albums.collectAsStateWithLifecycle()
  val artists by viewModel.artists.collectAsStateWithLifecycle()
  val loadError by viewModel.loadError.collectAsStateWithLifecycle()
  val selectedContentType by viewModel.selectedContentType.collectAsStateWithLifecycle()
  val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)

  LazyVerticalGrid(
    columns =
      GridCells.Adaptive(
        minSize = GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp,
      ),
    contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
  ) {
    item(span = { GridItemSpan(maxLineSpan) }) {
      ChipsRow(
        chips =
          listOf(
            AccountContentType.PLAYLISTS to stringResource(R.string.filter_playlists),
            AccountContentType.ALBUMS to stringResource(R.string.filter_albums),
            AccountContentType.ARTISTS to stringResource(R.string.filter_artists),
          ),
        currentValue = selectedContentType,
        onValueUpdate = { viewModel.setSelectedContentType(it) },
      )
    }

    if (loadError != null && playlists.isNullOrEmpty() && albums.isNullOrEmpty() && artists.isNullOrEmpty()) {
      item(key = "account_error", span = { GridItemSpan(maxLineSpan) }) {
        androidx.compose.foundation.layout.Column(
          modifier = Modifier.padding(horizontal = 24.dp, vertical = 48.dp),
          horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        ) {
          Text(
            text = "Couldn't load your YouTube Music account",
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
          )
          androidx.compose.material3.TextButton(onClick = { viewModel.refresh() }) {
            Text("Retry")
          }
          androidx.compose.material3.TextButton(onClick = { navController.navigate("login") }) {
            Text("Sign in again")
          }
        }
      }
    }

    when (selectedContentType) {
      AccountContentType.PLAYLISTS -> {
        items(
          items = playlists.orEmpty().distinctBy { it.id },
          key = { it.id },
        ) { item ->
          YouTubeGridItem(
            item = item,
            fillMaxWidth = true,
            modifier =
              Modifier.combinedClickable(
                onClick = { navController.navigate("online_playlist/${item.id}") },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    YouTubePlaylistMenu(
                      playlist = item,
                      coroutineScope = coroutineScope,
                      onDismiss = menuState::dismiss,
                    )
                  }
                },
              ),
          )
        }

        if (playlists == null) {
          item(key = "pl_shimmer", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            echo.music.iad1tya.ui.component.CadenceGridShimmer(
              rows = 4,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        } else if (playlists.orEmpty().isEmpty() && loadError == null) {
          item(key = "pl_empty", span = { GridItemSpan(maxLineSpan) }) {
            Text(
              text = "No playlists in this YouTube Music account yet.",
              modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            )
          }
        }
      }
      AccountContentType.ALBUMS -> {
        items(items = albums.orEmpty().distinctBy { it.id }, key = { it.id }) { item ->
          YouTubeGridItem(
            item = item,
            fillMaxWidth = true,
            modifier =
              Modifier.combinedClickable(
                onClick = { navController.navigate("album/${item.id}") },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    YouTubeAlbumMenu(
                      albumItem = item,
                      navController = navController,
                      onDismiss = menuState::dismiss,
                    )
                  }
                },
              ),
          )
        }

        if (albums == null) {
          item(key = "alb_shimmer", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            echo.music.iad1tya.ui.component.CadenceGridShimmer(
              rows = 4,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        } else if (albums.orEmpty().isEmpty() && loadError == null) {
          item(key = "alb_empty", span = { GridItemSpan(maxLineSpan) }) {
            Text(
              text = "No saved albums in this YouTube Music account yet.",
              modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            )
          }
        }
      }
      AccountContentType.ARTISTS -> {
        items(items = artists.orEmpty().distinctBy { it.id }, key = { it.id }) { item ->
          YouTubeGridItem(
            item = item,
            fillMaxWidth = true,
            modifier =
              Modifier.combinedClickable(
                onClick = { navController.navigate("artist/${item.id}") },
                onLongClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
                  }
                },
              ),
          )
        }

        if (artists == null) {
          item(key = "art_shimmer", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            echo.music.iad1tya.ui.component.CadenceGridShimmer(
              rows = 4,
              circular = true,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        } else if (artists.orEmpty().isEmpty() && loadError == null) {
          item(key = "art_empty", span = { GridItemSpan(maxLineSpan) }) {
            Text(
              text = "No subscribed artists in this YouTube Music account yet.",
              modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            )
          }
        }
      }
    }
  }

  TopAppBar(
    title = { Text(stringResource(R.string.account)) },
    navigationIcon = {
      IconButton(
        onClick = navController::navigateUp,
        onLongClick = navController::backToMain,
      ) {
        Icon(
          painterResource(R.drawable.arrow_back),
          contentDescription = "Back",
        )
      }
    },
  )
}
