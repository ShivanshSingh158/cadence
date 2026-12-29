@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package echo.music.iad1tya.ui.screens.podcast

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.models.PlaylistItem
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.viewmodels.PodcastsViewModel
import kotlinx.coroutines.delay

private data class PodcastCategoryTile(
  val label: String,
  val query: String,
  val color: Color,
)

private val PODCAST_CATEGORIES =
  listOf(
    PodcastCategoryTile(label = "History", query = "history", color = Color(0xFF4318FF)),
    PodcastCategoryTile(label = "Education", query = "education", color = Color(0xFF005C4B)),
    PodcastCategoryTile(label = "Culture", query = "culture society", color = Color(0xFF9A5200)),
    PodcastCategoryTile(label = "Self-help", query = "self improvement psychology", color = Color(0xFFB50055)),
    PodcastCategoryTile(label = "Business", query = "business startups finance", color = Color(0xFF0E6BA8)),
    PodcastCategoryTile(label = "Tech & AI", query = "technology AI", color = Color(0xFF6D28D9)),
  )

private sealed interface ChooseGridEntry {
  val key: String

  data class Show(val item: PlaylistItem) : ChooseGridEntry {
    override val key: String = "show_${item.id}"
  }

  data class Category(val tile: PodcastCategoryTile) : ChooseGridEntry {
    override val key: String = "cat_${tile.label}"
  }
}

/**
 * Spotify-style "Choose podcasts" picker allowing users to search, browse categories,
 * and tap any podcast show to follow/unfollow it directly into their Podcasts grid.
 */
@Composable
fun ChoosePodcastsScreen(
  navController: NavController,
  viewModel: PodcastsViewModel = hiltViewModel(),
) {
  val haptic = LocalHapticFeedback.current
  val discoverShows by viewModel.discoverShows.collectAsStateWithLifecycle()
  val isLoading by viewModel.discoverLoading.collectAsStateWithLifecycle()
  val selectedCategory by viewModel.selectedDiscoverCategory.collectAsStateWithLifecycle()
  val preferredLanguage by viewModel.preferredLanguage.collectAsStateWithLifecycle()
  val followedPodcasts by viewModel.podcasts.collectAsStateWithLifecycle()
  val followedKeysLive by echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
  val showChannelLinksLive by echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.collectAsStateWithLifecycle()
  val context = androidx.compose.ui.platform.LocalContext.current
  val pinnedFollowedItems =
    remember(followedPodcasts, followedKeysLive, showChannelLinksLive) {
      followedPodcasts.mapNotNull { pl ->
        val rawId = pl.playlist.browseId?.takeIf(String::isNotBlank) ?: return@mapNotNull null
        val canonical = echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(rawId)
        if (canonical.isBlank() || echo.music.iad1tya.podcast.PodcastIdNormalizer.isRandomLocalDbId(canonical)) {
          return@mapNotNull null
        }
        PlaylistItem(
          id = canonical,
          title = pl.playlist.name.ifBlank { canonical },
          author = null,
          songCountText = null,
          thumbnail = pl.playlist.thumbnailUrl ?: pl.thumbnails.firstOrNull(),
          playEndpoint = null,
          shuffleEndpoint = null,
          radioEndpoint = null,
          isPodcast = true,
        )
      }
    }
  val totalFollowingCount =
    remember(followedKeysLive, pinnedFollowedItems) {
      if (followedKeysLive.isNotEmpty()) followedKeysLive.size else pinnedFollowedItems.size
    }

  var searchText by remember { mutableStateOf("") }

  LaunchedEffect(Unit) {
    if (discoverShows.isEmpty()) {
      viewModel.loadDiscoverShows()
    }
  }

  // Debounced search as user types
  LaunchedEffect(searchText) {
    if (searchText.isBlank()) return@LaunchedEffect
    delay(350L)
    viewModel.searchDiscoverShows(searchText.trim())
  }

  // Pin currently followed podcasts at the top of the grid (deduped via alias links),
  // interleaving category tiles cleanly when browsing the default feed.
  val gridEntries =
    remember(pinnedFollowedItems, discoverShows, searchText, selectedCategory, followedKeysLive, showChannelLinksLive) {
      val list = mutableListOf<ChooseGridEntry>()
      val seenPrimary = HashSet<String>()
      val q = searchText.trim()
      val includeCategories = q.isEmpty() && selectedCategory == null

      val matchingPinned =
        if (q.isEmpty()) pinnedFollowedItems
        else pinnedFollowedItems.filter { it.title.contains(q, ignoreCase = true) }

      matchingPinned.forEach { pinned ->
        val primary =
          echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(pinned.id, showChannelLinksLive)
            ?: echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(pinned.id)
        if (seenPrimary.add(primary)) {
          list += ChooseGridEntry.Show(pinned)
        }
      }

      var catIndex = 0
      discoverShows.forEachIndexed { idx, show ->
        val primary =
          echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(show.id, showChannelLinksLive)
            ?: show.author?.id?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
            ?: echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(show.id)
        if (seenPrimary.add(primary)) {
          list += ChooseGridEntry.Show(show)
        }
        if (includeCategories && (idx + 1) % 2 == 0 && catIndex < PODCAST_CATEGORIES.size) {
          list += ChooseGridEntry.Category(PODCAST_CATEGORIES[catIndex])
          catIndex += 1
        }
      }
      if (includeCategories && (discoverShows.isNotEmpty() || matchingPinned.isNotEmpty())) {
        while (catIndex < PODCAST_CATEGORIES.size) {
          list += ChooseGridEntry.Category(PODCAST_CATEGORIES[catIndex])
          catIndex += 1
        }
      }
      list
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(CadenceTokens.canvas),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
      // Header row
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
      ) {
        IconButton(onClick = { navController.navigateUp() }) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = CadenceTokens.textPrimary,
          )
        }
        Text(
          text = selectedCategory ?: "Choose podcasts",
          fontSize = 26.sp,
          fontWeight = FontWeight.Bold,
          color = CadenceTokens.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (selectedCategory != null) {
          Text(
            text = "All",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = CadenceTokens.positive,
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .clickable {
                  searchText = ""
                  viewModel.loadDiscoverShows()
                }
                .padding(horizontal = 10.dp, vertical = 6.dp),
          )
        }
      }

      // Crisp Spotify-style white search field
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(46.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = Color(0xFF1F1F1F),
            modifier = Modifier.size(22.dp),
          )
          Spacer(Modifier.width(10.dp))
          Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (searchText.isEmpty()) {
              Text(
                text = "Search podcasts or hosts",
                fontSize = 15.sp,
                color = Color(0xFF5A5A5A),
              )
            }
            BasicTextField(
              value = searchText,
              onValueChange = {
                searchText = it
                if (it.isBlank()) viewModel.loadDiscoverShows()
              },
              singleLine = true,
              textStyle =
                TextStyle(
                  color = Color(0xFF121212),
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Medium,
                ),
              cursorBrush = SolidColor(Color(0xFF121212)),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions =
                KeyboardActions(
                  onSearch = {
                    if (searchText.isNotBlank()) viewModel.searchDiscoverShows(searchText.trim())
                  },
                ),
              modifier = Modifier.fillMaxWidth(),
            )
          }
          if (searchText.isNotEmpty()) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Clear",
              tint = Color(0xFF424242),
              modifier =
                Modifier.size(20.dp)
                  .clip(CircleShape)
                  .clickable {
                    searchText = ""
                    viewModel.loadDiscoverShows()
                  },
            )
          }
        }
      }

      Spacer(Modifier.height(10.dp))

      // Language chip toggle (Both / Hindi / English)
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      ) {
        listOf(
          "both" to "Both",
          "hindi" to "Hindi",
          "english" to "English",
        ).forEach { (code, label) ->
          val selected = preferredLanguage.equals(code, ignoreCase = true)
          Surface(
            shape = CircleShape,
            color = if (selected) CadenceTokens.positive else CadenceTokens.surfaceCard,
            modifier =
              Modifier.clip(CircleShape)
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  viewModel.setPreferredLanguage(code)
                  if (searchText.isNotBlank()) {
                    viewModel.searchDiscoverShows(searchText.trim())
                  } else {
                    val activeCat = PODCAST_CATEGORIES.firstOrNull { it.label == selectedCategory }
                    viewModel.loadDiscoverShows(activeCat?.query, activeCat?.label)
                  }
                },
          ) {
            Text(
              text = label,
              fontSize = 12.5.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              color = if (selected) Color.Black else CadenceTokens.textPrimary,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(12.dp))

      if (isLoading && discoverShows.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          echo.music.iad1tya.ui.component.CadenceSoundwaveLoader(
            barCount = 5,
            maxBarHeight = 26.dp,
          )
        }
      } else {
        val paneW = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current
        val chooseCols =
          echo.music.iad1tya.ui.adaptive.adaptiveGridColumns(
            paneWidthDp = paneW,
            minTileWidth = 112.dp,
            minColumns = 3,
            maxColumns = 7,
            horizontalPadding = 32.dp,
            spacing = 12.dp,
          )
        LazyVerticalGrid(
          columns = GridCells.Fixed(chooseCols),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 180.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(18.dp),
          modifier = Modifier.fillMaxSize(),
        ) {
          if (discoverShows.isEmpty() && !isLoading) {
            item(key = "choose_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty_state") {
              Text(
                text = "No podcasts found. Try another search.",
                color = CadenceTokens.textSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
              )
            }
          }

          items(
            count = gridEntries.size,
            key = { gridEntries[it].key },
            contentType = { gridEntries[it]::class.simpleName },
          ) { index ->
            when (val entry = gridEntries[index]) {
              is ChooseGridEntry.Show -> {
                val show = entry.item
                val isFollowed =
                  echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
                    followedSnapshot = followedKeysLive,
                    linksSnapshot = showChannelLinksLive,
                    targetId = show.id,
                    linkedChannelId = show.author?.id,
                  )
                val borderColor by
                  animateColorAsState(
                    targetValue = if (isFollowed) CadenceTokens.positive else Color.Transparent,
                    animationSpec = tween(180),
                    label = "followBorder",
                  )
                val interaction = remember(show.id) { MutableInteractionSource() }

                @OptIn(ExperimentalFoundationApi::class)
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier =
                    Modifier.fillMaxWidth()
                      .cadencePressScale(interaction, pressedScale = 0.94f)
                      .combinedClickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          viewModel.toggleFollowShow(show) { nowFollowed ->
                            echo.music.iad1tya.ui.component.showCadenceFeedback(
                              message = if (nowFollowed) "Following ${show.title}" else "Unfollowed ${show.title}",
                              context = context,
                            )
                          }
                        },
                        onLongClick = {
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                            navController = navController,
                            rawId = show.id,
                            linkedChannelId = show.author?.id,
                            seedShow = show,
                          )
                        },
                      ),
                ) {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .aspectRatio(1f)
                        .border(width = if (isFollowed) 2.5.dp else 0.dp, color = borderColor, shape = RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(CadenceTokens.surfaceCard),
                  ) {
                    val density = androidx.compose.ui.platform.LocalDensity.current
                    val showThumbPx =
                      remember(paneW, chooseCols, density) {
                        with(density) { (((paneW - 32.dp) / chooseCols).toPx().toInt()).coerceAtLeast(180) }
                      }
                    val showThumbReq =
                      remember(show.thumbnail, showThumbPx, context) {
                        echo.music.iad1tya.utils.ArtworkCacheKey.request(
                          context = context,
                          rawUrl = show.thumbnail,
                          sizePx = showThumbPx,
                        )
                      }
                    AsyncImage(
                      model = showThumbReq,
                      contentDescription = show.title,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                    if (isFollowed) {
                      Box(
                        modifier =
                          Modifier.fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.16f)),
                      )
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                          Modifier.align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(CadenceTokens.positive)
                            .border(1.5.dp, Color.Black, CircleShape),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Check,
                          contentDescription = "Following",
                          tint = Color.Black,
                          modifier = Modifier.size(15.dp),
                        )
                      }
                    }
                  }
                  Spacer(Modifier.height(6.dp))
                  Text(
                    text = show.title,
                    fontSize = 12.5.sp,
                    fontWeight = if (isFollowed) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (isFollowed) CadenceTokens.positive else CadenceTokens.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                  )
                  Text(
                    text = if (echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(show.id)) "Channel" else "Show",
                    fontSize = 10.sp,
                    color = CadenceTokens.textSecondary,
                    maxLines = 1,
                  )
                }
              }

              is ChooseGridEntry.Category -> {
                val cat = entry.tile
                val interaction = remember(cat.label) { MutableInteractionSource() }
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.fillMaxWidth()
                        .aspectRatio(1f)
                        .cadencePressScale(interaction, pressedScale = 0.94f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(cat.color)
                        .clickable(
                          interactionSource = interaction,
                          indication = null,
                        ) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          searchText = ""
                          viewModel.loadDiscoverShows(
                            categoryQuery = cat.query,
                            categoryLabel = cat.label,
                          )
                        }
                        .padding(10.dp),
                  ) {
                    Text(
                      text = "More in\n${cat.label}",
                      color = Color.White,
                      fontSize = 13.5.sp,
                      fontWeight = FontWeight.Bold,
                      textAlign = TextAlign.Center,
                      lineHeight = 18.sp,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Floating Spotify-style white pill "Done" button
    Button(
      onClick = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        navController.navigateUp()
      },
      shape = RoundedCornerShape(999.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = Color.White,
          contentColor = Color.Black,
        ),
      elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
      contentPadding = PaddingValues(horizontal = 32.dp, vertical = 12.dp),
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .windowInsetsPadding(
            LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom),
          )
          .padding(bottom = 16.dp),
    ) {
      Text(
        text = if (totalFollowingCount > 0) "Done · $totalFollowingCount following" else "Done",
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}
