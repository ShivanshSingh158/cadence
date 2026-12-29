package echo.music.iad1tya.ui.screens.search

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.spotify.models.SpotifyBrowseCard
import echo.music.iad1tya.viewmodels.HomeViewModel

internal fun parseSpotifyCardColor(hex: String?, fallback: Color): Color {
  if (hex.isNullOrBlank()) return fallback
  return runCatching {
    val clean = if (hex.startsWith("#")) hex else "#$hex"
    Color(android.graphics.Color.parseColor(clean))
  }.getOrDefault(fallback)
}

internal fun SpotifyBrowseCard.toDiscoverCategory(fallbackIdx: Int): DiscoverCategory {
  val palette =
    listOf(
      Color(0xFFBA1E9B),
      Color(0xFFE11D74),
      Color(0xFF4A7A8C),
      Color(0xFFDC148C),
      Color(0xFF6D6E71),
      Color(0xFFC08261),
      Color(0xFF1E4E79),
      Color(0xFF558B1E),
      Color(0xFF7C64A8),
      Color(0xFF0F766E),
    )
  val base = parseSpotifyCardColor(backgroundColorHex, palette[fallbackIdx % palette.size])
  return DiscoverCategory(
    title = title,
    searchQuery = fallbackQuery,
    startColor = base,
    endColor =
      Color(
        red = (base.red * 0.78f).coerceIn(0f, 1f),
        green = (base.green * 0.78f).coerceIn(0f, 1f),
        blue = (base.blue * 0.78f).coerceIn(0f, 1f),
        alpha = 1f,
      ),
    imageUrl = imageUrl,
  )
}

internal fun navigateForSpotifyBrowseCard(navController: NavController, card: SpotifyBrowseCard) {
  val encTitle = Uri.encode(card.title)
  val encUri = Uri.encode(card.uri)
  val encColor = Uri.encode(card.backgroundColorHex.orEmpty())
  val encImage = Uri.encode(card.imageUrl.orEmpty())
  navController.navigate("spotify_mood/$encTitle?uri=$encUri&color=$encColor&image=$encImage")
}

/**
 * Full 2-column grid for any Spotify Browse hub section ("See all" from Genres, Podcasts, Explore).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyBrowseSectionScreen(
  navController: NavController,
  sectionId: String,
  homeViewModel: HomeViewModel = echo.music.iad1tya.LocalHomeViewModel.current ?: hiltViewModel(),
) {
  val hub by homeViewModel.spotifyBrowseHub.collectAsStateWithLifecycle()
  var loadedHub by remember { mutableStateOf(hub) }

  LaunchedEffect(sectionId, hub) {
    if (hub != null) {
      loadedHub = hub
    } else if (loadedHub == null) {
      loadedHub = homeViewModel.spotifyBrowseRepository.getBrowseHub()
    }
  }

  val section =
    remember(loadedHub, sectionId) {
      loadedHub?.sections
        ?.filter { echo.music.iad1tya.spotify.SpotifyBrowseRepository.isPlayableBrowseSection(it) }
        ?.firstOrNull {
          it.id.equals(sectionId, ignoreCase = true) ||
            it.title.equals(sectionId, ignoreCase = true)
        }
    }
  val bottomPadding =
    LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
  val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
  val collapsed by remember {
    androidx.compose.runtime.derivedStateOf {
      gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 90
    }
  }
  val titleText = section?.title ?: "Browse"
  val accentColor =
    remember(section) {
      echo.music.iad1tya.ui.screens.discovery.resolveDiscoveryAccent(
        section?.items?.firstOrNull()?.backgroundColorHex,
        titleText,
      )
    }
  val items = section?.items.orEmpty()

  Box(modifier = Modifier.fillMaxSize()) {
    echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryBackdrop(accentColor = accentColor)
    if (items.isEmpty()) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().padding(bottom = bottomPadding),
      ) {
        echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryEmptyState(
          message = "No categories available right now.",
        )
      }
    } else {
      val paneW = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current
      val browseCols =
        when {
          paneW >= 1000.dp -> 5
          paneW >= 780.dp -> 4
          paneW >= 560.dp -> 3
          else -> 2
        }
      val isOdd = browseCols == 2 && items.size % 2 == 1
      LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(browseCols),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item(
          key = "browse_sec_hero",
          span = { GridItemSpan(maxLineSpan) },
        ) {
          echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryHeroHeader(
            title = titleText,
            subtitle = "${items.size} categories",
            accentColor = accentColor,
          )
        }
        itemsIndexed(
          items = items,
          key = { _, card -> "sp_browse_all_${card.pageId}" },
          span = { idx, _ ->
            if (isOdd && idx == items.lastIndex) GridItemSpan(maxLineSpan) else GridItemSpan(1)
          },
        ) { idx, card ->
          val col = idx % browseCols
          val isSpanning = isOdd && idx == items.lastIndex
          val startPad = if (col == 0 || isSpanning) 16.dp else 0.dp
          val endPad = if (col == browseCols - 1 || isSpanning) 16.dp else 0.dp
          Box(modifier = Modifier.padding(start = startPad, end = endPad)) {
            TiltedDiscoverCategoryCard(
              category = card.toDiscoverCategory(idx),
              imageUrl = card.imageUrl,
              isWideSpan = isSpanning,
              height = 96.dp,
              onClick = { navigateForSpotifyBrowseCard(navController, card) },
            )
          }
        }
      }
    }
    val onShare =
      echo.music.iad1tya.ui.screens.discovery.rememberDiscoveryShareAction(
        title = titleText,
        thumbnailUrl = items.firstOrNull()?.imageUrl,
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
