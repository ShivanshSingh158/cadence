package echo.music.iad1tya.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.LocalHomeViewModel
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.spotify.models.SpotifyBrowseCard
import echo.music.iad1tya.spotify.models.SpotifyCategoryPage
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifySubFilterChip
import echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryBackdrop
import echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryEmptyState
import echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryHeroHeader
import echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryTopBar
import echo.music.iad1tya.ui.screens.discovery.resolveDiscoveryAccent
import echo.music.iad1tya.ui.screens.home.CategoryFeedSkeleton
import echo.music.iad1tya.ui.screens.home.SpotifyHomeSectionRow
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.viewmodels.HomeViewModel
import kotlinx.coroutines.launch

/**
 * Spotify-parity Browse Category Detail screen (New Releases, Charts, Hindi, Punjabi, Fresh Finds,
 * etc.).
 *
 * Features:
 * - Dynamic gradient & optional artwork banner header derived from real card/Spotify metadata.
 * - Share action in header bar.
 * - 24-hour (1-day) disk cache with stale-while-revalidate & manual pull-to-refresh.
 * - Exact server-ordered horizontal shelves (circular Artists, square Playlists/Albums/Tracks,
 *   "Show all" grid navigation on any section).
 * - Dedicated shelf-only [CategoryFeedSkeleton] on cold load (zero fake 2×4 grid / spinner).
 * - Respects persistent bottom navigation bar + mini-player insets.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyMoodScreen(
  navController: NavController,
  mood: String,
  uri: String? = null,
  initialColorHex: String? = null,
  initialImageUrl: String? = null,
  homeViewModel: HomeViewModel = LocalHomeViewModel.current ?: hiltViewModel(),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current
  val isPlaying by
    playerConnection?.isPlaying?.collectAsStateWithLifecycle(initialValue = false)
      ?: remember { mutableStateOf(false) }
  val mediaMetadata by
    playerConnection?.mediaMetadata?.collectAsStateWithLifecycle(initialValue = null)
      ?: remember { mutableStateOf(null) }

  val browseRepo = homeViewModel.spotifyBrowseRepository
  val baseCard =
    remember(mood, uri, initialColorHex, initialImageUrl) {
      val pageId =
        uri?.substringAfterLast(":")?.takeIf { it.isNotBlank() }
          ?: mood.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "category" }
      SpotifyBrowseCard(
        uri = uri.orEmpty(),
        pageId = pageId,
        title = mood,
        backgroundColorHex = initialColorHex,
        imageUrl = initialImageUrl,
        fallbackQuery = mood,
      )
    }

  var pageData by remember(baseCard) { mutableStateOf<SpotifyCategoryPage?>(null) }
  var selectedSubChip by remember(baseCard) { mutableStateOf<SpotifySubFilterChip?>(null) }
  var isLoading by remember(baseCard) { mutableStateOf(true) }
  var isRefreshing by remember(baseCard) { mutableStateOf(false) }
  var errorMsg by remember(baseCard) { mutableStateOf<String?>(null) }
  var directPlayLoadingId by remember { mutableStateOf<String?>(null) }
  var activeDirectPlayId by remember { mutableStateOf<String?>(null) }

  fun fetchPage(subChip: SpotifySubFilterChip?, forceRefresh: Boolean) {
    scope.launch {
      if (forceRefresh) {
        isRefreshing = true
      } else {
        val cached = browseRepo.getCachedCategoryPage(baseCard, subChip)
        if (cached != null && cached.first.sections.isNotEmpty()) {
          pageData =
            if (subChip != null && cached.first.subChips.isEmpty()) {
              cached.first.copy(subChips = pageData?.subChips.orEmpty())
            } else {
              cached.first
            }
          isLoading = false
          if (cached.second) return@launch
        } else {
          isLoading = true
        }
      }

      errorMsg = null
      val loaded =
        runCatching {
          browseRepo.loadCategoryPage(baseCard, subChip = subChip, forceRefresh = forceRefresh)
        }.getOrElse { err ->
          errorMsg = err.message ?: "Couldn't load $mood"
          null
        }

      if (loaded != null && loaded.sections.isNotEmpty()) {
        pageData =
          if (subChip != null && loaded.subChips.isEmpty()) {
            loaded.copy(subChips = pageData?.subChips.orEmpty())
          } else {
            loaded
          }
      } else if (pageData == null) {
        errorMsg = errorMsg ?: "No music found for \"$mood\""
      }

      isLoading = false
      isRefreshing = false
    }
  }

  LaunchedEffect(baseCard) {
    selectedSubChip = null
    fetchPage(subChip = null, forceRefresh = false)
  }

  val accentColor =
    remember(pageData?.headerColorHex, initialColorHex, mood) {
      resolveDiscoveryAccent(pageData?.headerColorHex ?: initialColorHex, mood)
    }
  val heroImageUrl = pageData?.headerImageUrl ?: initialImageUrl
  val sections = pageData?.sections.orEmpty()
  val subChips = pageData?.subChips.orEmpty()
  val bgColor = MaterialTheme.colorScheme.background
  val listState = rememberLazyListState()
  val headerCollapsed by remember {
    derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 120 }
  }
  val screenWidth = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current
  val cardSize =
    when {
      screenWidth >= 840.dp -> 176.dp
      screenWidth >= 600.dp -> 168.dp
      else -> ((screenWidth - 40.dp) / 2.32f).coerceIn(124.dp, 184.dp)
    }
  val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
  val artistAvatars =
    remember(sections) {
      sections
        .flatMap { it.items }
        .filterIsInstance<SpotifyHomeFeedItem.Artist>()
        .associate { it.name.lowercase() to it.imageUrl }
    }

  val firstShareCover =
    remember(heroImageUrl, sections) {
      heroImageUrl?.takeIf { it.isNotBlank() }
        ?: sections
          .asSequence()
          .flatMap { it.items.asSequence() }
          .mapNotNull { item ->
            when (item) {
              is SpotifyHomeFeedItem.Playlist -> item.imageUrl
              is SpotifyHomeFeedItem.Album -> item.imageUrl
              is SpotifyHomeFeedItem.Artist -> item.imageUrl
              is SpotifyHomeFeedItem.Track -> item.imageUrl
              else -> null
            }?.takeIf { it.isNotBlank() }
          }
          .firstOrNull()
    }
  val onShare =
    echo.music.iad1tya.ui.screens.discovery.rememberDiscoveryShareAction(
      title = pageData?.title?.takeIf { it.isNotBlank() } ?: mood,
      thumbnailUrl = firstShareCover,
      spotifyUri = uri,
    )

  Box(modifier = Modifier.fillMaxSize().background(bgColor)) {
    CadenceDiscoveryBackdrop(accentColor = accentColor)

    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = { fetchPage(subChip = selectedSubChip, forceRefresh = true) },
      modifier = Modifier.fillMaxSize(),
    ) {
      LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = bottomInset + 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        item(key = "category_hero") {
          CadenceDiscoveryHeroHeader(
            title = pageData?.title?.takeIf { it.isNotBlank() } ?: mood,
            accentColor = accentColor,
            imageUrl = heroImageUrl,
          )
        }

        // In-place sub-filter chips row (when returned by Spotify browsePage or fallback)
        if (subChips.isNotEmpty()) {
          item(key = "category_sub_chips") {
            LazyRow(
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              items(subChips, key = { it.id }) { chip ->
                val isSelected = chip.id == selectedSubChip?.id
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.clip(CircleShape)
                      .background(
                        if (isSelected) CadenceTokens.positive
                        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                      )
                      .clickable {
                        val next = if (isSelected) null else chip
                        selectedSubChip = next
                        fetchPage(subChip = next, forceRefresh = false)
                      }
                      .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                  Text(
                    text = chip.title,
                    color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }

        when {
          isLoading && sections.isEmpty() -> {
            item(key = "category_skeleton") {
              CategoryFeedSkeleton()
            }
          }
          sections.isEmpty() -> {
            item(key = "category_empty") {
              CadenceDiscoveryEmptyState(
                message = errorMsg ?: "No music available for \"$mood\" right now",
                onAction = { fetchPage(subChip = selectedSubChip, forceRefresh = true) },
              )
            }
          }
          else -> {
            itemsIndexed(
              items = sections,
              key = { idx, sec -> "cat_sec_${idx}_${sec.sectionUri.ifBlank { sec.title.orEmpty() }}" },
            ) { _, sec ->
              val title = sec.title?.trim().orEmpty()
              val sectionKey = sec.sectionUri.ifBlank { title }
              SpotifyHomeSectionRow(
                title = title,
                items = sec.items,
                cardSize = cardSize,
                headerEntityName = sec.headerEntityName,
                headerEntityUri = sec.headerEntityUri,
                headerEntityImageUrl = sec.headerEntityImageUrl,
                onShowAllClick = {
                  val encoded = Uri.encode(sectionKey)
                  navController.navigate("spotify_home_section/$encoded")
                },
                onItemClick = { item ->
                  openSpotifyHomeItem(item, navController, context, scope)
                },
                onPlayPlaylistClick = { playlist ->
                  if (playerConnection == null) {
                    openSpotifyHomeItem(playlist, navController, context, scope)
                  } else if (activeDirectPlayId == playlist.id && isPlaying) {
                    playerConnection.player.pause()
                  } else if (activeDirectPlayId == playlist.id && !isPlaying && mediaMetadata != null) {
                    playerConnection.player.play()
                  } else {
                    playSpotifyPlaylistDirectly(
                      playlist = playlist,
                      playerConnection = playerConnection,
                      context = context,
                      scope = scope,
                      onLoadingChanged = { loading ->
                        directPlayLoadingId = if (loading) playlist.id else null
                      },
                      onStarted = { activeDirectPlayId = playlist.id },
                    )
                  }
                },
                directPlayLoadingPlaylistId = directPlayLoadingId,
                activeDirectPlayPlaylistId = activeDirectPlayId,
                isMainPlayerPlaying = isPlaying,
                artistAvatarLookup = { name -> artistAvatars[name.lowercase()] },
              )
            }
          }
        }
      }
    }

    CadenceDiscoveryTopBar(
      title = pageData?.title?.takeIf { it.isNotBlank() } ?: mood,
      accentColor = accentColor,
      collapsed = headerCollapsed,
      onBack = { navController.navigateUp() },
      onShare = onShare,
    )
  }
}
