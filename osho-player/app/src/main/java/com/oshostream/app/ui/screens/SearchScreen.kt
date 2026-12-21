package com.oshostream.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.oshostream.app.data.local.FollowedChannelEntity
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.local.RecommendationEngine
import com.oshostream.app.data.local.SearchHistoryEntity
import com.oshostream.app.data.local.SpokenContentPurityGate
import com.oshostream.app.data.local.SpokenGenreL1
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.remote.InnerTubeSearchItem
import com.oshostream.app.data.remote.SearchSpellCorrection
import com.oshostream.app.data.remote.YouTubeSearchDuration
import com.oshostream.app.data.remote.YouTubeSearchOptions
import com.oshostream.app.data.remote.YouTubeSearchSort
import com.oshostream.app.data.remote.YouTubeSearchType
import com.oshostream.app.data.remote.YouTubeSearchUploadDate
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.ui.util.DisplayMetaFormatter
import com.oshostream.app.ui.components.AnimatedEqualizerBars
import com.oshostream.app.ui.components.CadenceFilterChip
import com.oshostream.app.ui.components.CadenceFollowButton
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.CadenceSkeletonMediaList
import com.oshostream.app.ui.components.CadenceSkeletonSearchResults
import com.oshostream.app.ui.components.DiscourseArtwork
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoBottomSheet
import com.oshostream.app.ui.components.OshoEmptyState
import com.oshostream.app.ui.components.OshoFollowPill
import com.oshostream.app.ui.components.OshoPlayCircleButton
import com.oshostream.app.ui.components.OshoSectionHeader
import com.oshostream.app.ui.components.OshoSeriesCoverCard
import com.oshostream.app.ui.components.OshoSheetOptionRow
import com.oshostream.app.ui.components.OshoTopTabHeader
import com.oshostream.app.ui.components.OshoUnifiedMediaRow
import com.oshostream.app.ui.components.SkeletonMediaVariant
import com.oshostream.app.ui.components.oshoPressClickable
import com.oshostream.app.ui.components.rememberDelayedSkeletonVisible
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.ThumbnailPrefetcher
import com.oshostream.app.ui.util.cleanEpisodeNotes
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatMediaDuration
import com.oshostream.app.ui.util.formatSmartEpisodeDate
import com.oshostream.app.ui.viewmodel.QuoteSearchHit
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val SEARCH_PICK_CLEAN_REGEX = Regex("[^a-z0-9 ]")
private val SEARCH_PICK_SPACE_REGEX = Regex("\\s+")
private val SEARCH_PICK_VOL_REGEX = Regex("-vol-?\\d+")
private val SEARCH_PICK_TRAIL_NUM_REGEX = Regex("-\\d+$")
private val QUOTE_STARTER_CHIPS = listOf("meditation", "silence", "love", "awareness", "freedom")

private data class CategoryTileStyle(
  val title: String,
  val subtitle: String,
  val tintHex: Long,
  val icon: ImageVector,
  val coverUrl: String? = null,
  val sourceType: ContentSource = ContentSource.OSHO_WORLD,
  val onClickAction: () -> Unit,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
  query: String,
  searchSuggestions: List<String> = emptyList(),
  searchLanguage: String,
  results: List<DiscourseSeries>,
  youtubeSearchItems: List<InnerTubeSearchItem> = emptyList(),
  cadenceLibraryMatches: List<DiscourseSeries> = emptyList(),
  searchOptions: YouTubeSearchOptions = YouTubeSearchOptions(),
  searchSpokenOnly: Boolean = false,
  searchSpellCorrection: SearchSpellCorrection? = null,
  isLoadingMoreSearch: Boolean = false,
  hasMoreSearchResults: Boolean = false,
  quoteResults: List<QuoteSearchHit>,
  allSeries: List<DiscourseSeries>,
  searchHistory: List<SearchHistoryEntity>,
  followedChannels: List<FollowedChannelEntity>,
  followedChannelIds: Set<String>,
  savedSlugs: Set<String>,
  isSearching: Boolean,
  channelPicks: List<DiscourseSeries> = emptyList(),
  recommendedSeries: List<DiscourseSeries> = emptyList(),
  downloadedSeriesSlugs: Set<String> = emptySet(),
  searchDownloadedOnly: Boolean = false,
  searchLengthFilter: String = "all",
  pinnedSearches: List<String> = emptyList(),
  personalizedThemes: List<String> = emptyList(),
  pastedLinkTarget: DiscourseSeries? = null,
  searchFocusTick: Int = 0,
  activeEpisodeSlug: String? = null,
  activeSeriesSlug: String? = null,
  isPlayerPlaying: Boolean = false,
  resolveChannelAvatar: (String) -> String? = { null },
  onQueryChange: (String) -> Unit,
  onClearSearch: () -> Unit = { onQueryChange("") },
  onSubmitSearch: () -> Unit,
  onSelectLanguage: (String) -> Unit,
  onToggleDownloadedOnly: (Boolean) -> Unit = {},
  onSelectLengthFilter: (String) -> Unit = {},
  onTogglePinSearch: (String) -> Unit = {},
  onBrowseCategorySearch: (String, String) -> Unit = { lang, q ->
    onSelectLanguage(lang)
    onQueryChange(q)
    onSubmitSearch()
  },
  onDeleteHistory: (String) -> Unit,
  onClearAllHistory: () -> Unit = {},
  onToggleSaveSeries: (DiscourseSeries) -> Unit,
  onToggleFollowChannel: (String, String, String?) -> Unit,
  onOpenSeries: (DiscourseSeries) -> Unit,
  onPlaySeriesDirect: (DiscourseSeries) -> Unit,
  onTogglePlayPause: () -> Unit = {},
  onPlayQuoteHit: (QuoteSearchHit) -> Unit,
  onBrowseCatalogClick: () -> Unit = {},
  onPrewarmSearchResults: (List<DiscourseSeries>) -> Unit = {},
  genreExploreSeries: List<DiscourseSeries> = emptyList(),
  genreExploreEpisodes: List<DiscourseEpisode> = emptyList(),
  isLoadingGenreExplore: Boolean = false,
  onExploreGenre: (String) -> Unit = {},
  onPlayEpisodeDirect: (DiscourseEpisode) -> Unit = {},
  onRecordSearchEngagement: () -> Unit = {},
  recentSearchEntities: List<DiscourseSeries> = emptyList(),
  previewCandidates: List<DiscourseEpisode> = emptyList(),
  activePreviewSlug: String? = null,
  isPreviewPlaying: Boolean = false,
  onRecordSearchEntityHit: (DiscourseSeries, Boolean) -> Unit = { _, _ -> },
  onRemoveRecentEntity: (String) -> Unit = {},
  onTogglePreviewClip: (DiscourseEpisode) -> Unit = {},
  onExplainSearchMatch: (DiscourseSeries) -> String = { "Matched your search" },
  onAddSeriesToQueueNext: (DiscourseSeries) -> Unit = {},
  onDismissRecommendation: (String, String) -> Unit = { _, _ -> },
  onShareSeries: (DiscourseSeries) -> Unit = {},
  onUpdateSearchOptions: ((YouTubeSearchOptions) -> YouTubeSearchOptions) -> Unit = {},
  onToggleSearchSpokenOnly: (Boolean) -> Unit = {},
  onResetYouTubeSearchFilters: () -> Unit = {},
  onReplaceQueryAndSuggest: (String) -> Unit = { onQueryChange(it) },
  onApplyQueryAndSubmit: (String) -> Unit = {
    onQueryChange(it)
    onSubmitSearch()
  },
  onPlaySearchEpisode: (DiscourseEpisode, Boolean) -> Unit = { ep, _ -> onPlayEpisodeDirect(ep) },
  onEnqueueEpisodeNext: (DiscourseEpisode) -> Unit = {},
  onLoadMoreSearchResults: () -> Unit = {},
  searchError: String? = null,
  personalizationCtx: com.oshostream.app.data.local.UserPersonalizationContext =
    com.oshostream.app.data.local.UserPersonalizationContext(),
) {
  var isSearchFocused by remember { mutableStateOf(false) }
  var voiceStatusMessage by remember { mutableStateOf<String?>(null) }
  var activeCategoryHeader by remember { mutableStateOf<Pair<String, String>?>(null) }
  var selectedAtlasL1 by remember { mutableStateOf<SpokenGenreL1?>(null) }
  var selectedAtlasL2Id by remember { mutableStateOf<String?>(null) }
  var resultOptionsTarget by remember { mutableStateOf<DiscourseSeries?>(null) }
  var episodeOptionsTarget by remember { mutableStateOf<DiscourseEpisode?>(null) }
  var activeResultScope by remember(query) { mutableStateOf("all") }
  var searchSortMode by rememberSaveable { mutableStateOf("relevance") }
  var showSearchFilterSheet by remember { mutableStateOf(false) }

  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val focusRequester = remember { FocusRequester() }
  val density = LocalDensity.current

  // Scroll choreography: "Search" title collapses upward on scroll while Search Pill stays pinned
  // cleanly
  val headerCollapseRangePx = with(density) { 52.dp.toPx() }
  var idleCollapseOffsetPx by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(
    results,
    channelPicks,
    recommendedSeries,
    genreExploreEpisodes,
    previewCandidates,
  ) {
    val urls = buildList {
      results.take(18).forEach { add(it.imageUrl) }
      previewCandidates.take(8).forEach { add(it.imageUrl) }
      genreExploreEpisodes.take(10).forEach { add(it.imageUrl) }
      channelPicks.take(8).forEach { add(it.imageUrl) }
      recommendedSeries.take(8).forEach { add(it.imageUrl) }
    }
    ThumbnailPrefetcher.prefetch(context, urls, targetSizePx = 280, maxCount = 28)
  }

  LaunchedEffect(searchFocusTick) {
    if (searchFocusTick > 0) {
      runCatching { focusRequester.requestFocus() }
    }
  }

  val voiceLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
      if (res.resultCode == Activity.RESULT_OK) {
        val spoken =
          res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
          voiceStatusMessage = null
          activeCategoryHeader = null
          focusManager.clearFocus()
          onQueryChange(spoken)
          onSubmitSearch()
        } else {
          voiceStatusMessage = "Couldn't catch that — try typing or tap Mic again."
        }
      }
    }

  BackHandler(
    enabled =
      !showSearchFilterSheet &&
        resultOptionsTarget == null &&
        selectedAtlasL1 == null &&
        activeCategoryHeader == null &&
        (isSearchFocused || query.isNotEmpty())
  ) {
    if (isSearchFocused) {
      focusManager.clearFocus()
      isSearchFocused = false
    } else if (query.isNotEmpty()) {
      onClearSearch()
    }
  }

  fun isDirectPlayItem(item: DiscourseSeries): Boolean =
    item.slug.startsWith("ytv:") ||
      item.slug.startsWith("rss_ep:") ||
      item.slug.startsWith("ytc_ep:")

  fun isItemCurrent(series: DiscourseSeries): Boolean {
    // Direct-play episodes must match the exact active episode slug;
    // otherwise every video from the same creator channel highlights together.
    if (isDirectPlayItem(series)) {
      return activeEpisodeSlug != null && series.slug == activeEpisodeSlug
    }
    if (activeSeriesSlug != null && series.slug == activeSeriesSlug) return true
    if (activeEpisodeSlug != null && series.slug == activeEpisodeSlug) return true
    if (series.sourceType == ContentSource.YOUTUBE_CHANNEL) {
      val chId = series.channelId
      return !chId.isNullOrBlank() && activeSeriesSlug == "ytch:$chId"
    }
    return false
  }

  val showDelayedSkeleton =
    rememberDelayedSkeletonVisible(
      pending =
        query.isNotBlank() &&
          isSearching &&
          youtubeSearchItems.isEmpty() &&
          results.isEmpty() &&
          quoteResults.isEmpty()
    )
  val uiMode =
    when {
      query.isBlank() && isSearchFocused && activeCategoryHeader == null -> "focused_recents"
      query.isBlank() && activeCategoryHeader == null -> "idle"
      query.isNotBlank() && isSearchFocused && activeCategoryHeader == null && searchLanguage != "quotes" ->
        "typing_suggestions"
      showDelayedSkeleton -> "skeleton"
      else -> "results"
    }

  val forceCollapsedHeader = uiMode != "idle"
  val targetCollapsePx = if (forceCollapsedHeader) headerCollapseRangePx else idleCollapseOffsetPx
  val animatedCollapsePx by
    animateFloatAsState(
      targetValue = targetCollapsePx,
      animationSpec = tween(durationMillis = if (forceCollapsedHeader) 170 else 60),
      label = "search_header_collapse",
    )
  val collapseFraction = (animatedCollapsePx / headerCollapseRangePx).coerceIn(0f, 1f)

  val idleScrollConnection =
    remember(headerCollapseRangePx) {
      object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          val dy = available.y
          if (dy < 0f) {
            val prev = idleCollapseOffsetPx
            val next = (prev - dy).coerceIn(0f, headerCollapseRangePx)
            idleCollapseOffsetPx = next
          } else if (dy > 0f && idleCollapseOffsetPx > 0f) {
            val next = (idleCollapseOffsetPx - dy).coerceIn(0f, headerCollapseRangePx)
            idleCollapseOffsetPx = next
          }
          return Offset.Zero
        }
      }
    }

  val channelCount =
    remember(results) { results.count { it.sourceType == ContentSource.YOUTUBE_CHANNEL } }
  val showPlaylistCount =
    remember(results) { results.count { it.sourceType == ContentSource.YOUTUBE_PLAYLIST } }
  val audiobookCount =
    remember(results) { results.count { it.sourceType == ContentSource.YOUTUBE_VIDEO } }
  val oshoCount = remember(results) { results.count { it.sourceType == ContentSource.OSHO_WORLD } }
  val quotesCount = quoteResults.size
  val activeAdvFilterCount =
    remember(
      searchLanguage,
      searchDownloadedOnly,
      searchLengthFilter,
      searchOptions,
      searchSpokenOnly,
    ) {
      (if (searchLanguage == "hindi" || searchLanguage == "english") 1 else 0) +
        (if (searchDownloadedOnly) 1 else 0) +
        (if (searchLengthFilter != "all") 1 else 0) +
        searchOptions.activeFilterCount +
        (if (searchSpokenOnly) 1 else 0)
    }
  val showSearchToolbar =
    (query.isNotBlank() || activeCategoryHeader != null || activeAdvFilterCount > 0) &&
      uiMode != "focused_recents" &&
      uiMode != "typing_suggestions"

  val validTextHistory =
    remember(searchHistory, pinnedSearches) {
      val clean = searchHistory.filter { it.queryText.trim().length >= 3 }
      clean
        .filter { h ->
          val q = h.queryText.trim().lowercase()
          val isPinned = pinnedSearches.any { it.equals(q, true) }
          if (isPinned) return@filter true
          // Drop stale half-typed prefixes (e.g., "syll" when "syllab" exists)
          clean.none { other ->
            val o = other.queryText.trim().lowercase()
            o.length > q.length && o.startsWith(q)
          }
        }
        .sortedByDescending { h -> pinnedSearches.any { it.equals(h.queryText, true) } }
    }
  val coroutineScope = rememberCoroutineScope()

  val searchWindowMetrics = rememberCadenceWindowMetrics()
  Box(
    modifier = Modifier.fillMaxSize().background(OshoColors.CanvasObsidian).statusBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier.cadenceBoundedWidth(searchWindowMetrics.contentMaxWidth).fillMaxHeight()
    ) {
      val idleListState =
        rememberSaveable(saver = androidx.compose.foundation.lazy.LazyListState.Saver) {
          androidx.compose.foundation.lazy.LazyListState()
        }
      val resultsListState =
        rememberSaveable(saver = androidx.compose.foundation.lazy.LazyListState.Saver) {
          androidx.compose.foundation.lazy.LazyListState()
        }

      // Pin-Sticky Search Chrome (cleanly stacked above scrollable feed — zero obscured items)
      Column(modifier = Modifier.fillMaxWidth().background(OshoColors.CanvasObsidian)) {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clipToBounds()
              .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val visibleFrac = (1f - collapseFraction).coerceIn(0f, 1f)
                val collapsedH = (placeable.height * visibleFrac).roundToInt()
                layout(placeable.width, collapsedH) {
                  placeable.placeRelativeWithLayer(0, collapsedH - placeable.height) {
                    alpha = visibleFrac
                  }
                }
              }
              .padding(top = 4.dp)
        ) {
          OshoTopTabHeader(title = "Search")
        }

        Row(
          modifier =
            Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          AnimatedVisibility(
            visible = isSearchFocused || query.isNotEmpty() || activeCategoryHeader != null,
            enter = expandHorizontally(tween(140)) + fadeIn(tween(140)),
            exit = shrinkHorizontally(tween(110)) + fadeOut(tween(100)),
          ) {
            IconButton(
              onClick = {
                focusManager.clearFocus()
                isSearchFocused = false
                activeCategoryHeader = null
                voiceStatusMessage = null
                idleCollapseOffsetPx = 0f
                onClearSearch()
                coroutineScope.launch { runCatching { idleListState.scrollToItem(0) } }
              },
              modifier = Modifier.padding(end = 6.dp).size(48.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(21.dp),
              )
            }
          }

          Surface(
            color = OshoColors.SurfaceElevatedL2,
            shape = RoundedCornerShape(10.dp),
            border =
              BorderStroke(
                width = if (isSearchFocused) 1.3.dp else 0.75.dp,
                color = if (isSearchFocused) OshoColors.AccentGlow else OshoColors.DividerHairline,
              ),
            modifier = Modifier.weight(1f).height(46.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxSize().padding(start = 13.dp, end = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = if (isSearchFocused) OshoColors.AccentGlow else OshoColors.TextSecondary,
                modifier = Modifier.size(19.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                  Text(
                    text = "Discourses, books, speakers or quotes",
                    color = OshoColors.TextTertiary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                var textFieldState by remember {
                  mutableStateOf(TextFieldValue(text = query, selection = TextRange(query.length)))
                }
                LaunchedEffect(query) {
                  if (query != textFieldState.text) {
                    textFieldState =
                      TextFieldValue(text = query, selection = TextRange(query.length))
                  }
                }
                BasicTextField(
                  value = textFieldState,
                  onValueChange = { nextTfv ->
                    textFieldState = nextTfv
                    if (nextTfv.text != query) {
                      activeCategoryHeader = null
                      voiceStatusMessage = null
                      onQueryChange(nextTfv.text)
                    }
                  },
                  singleLine = true,
                  maxLines = 1,
                  textStyle =
                    TextStyle(
                      color = OshoColors.TextPrimary,
                      fontSize = 15.sp,
                      fontWeight = FontWeight.SemiBold,
                    ),
                  cursorBrush = SolidColor(OshoColors.AccentGlow),
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                  keyboardActions =
                    KeyboardActions(
                      onSearch = {
                        focusManager.clearFocus()
                        isSearchFocused = false
                        onSubmitSearch()
                      }
                    ),
                  modifier =
                    Modifier.fillMaxWidth().focusRequester(focusRequester).onFocusChanged {
                      isSearchFocused = it.isFocused
                    },
                )
              }

              if (query.isNotEmpty()) {
                IconButton(
                  onClick = {
                    activeCategoryHeader = null
                    onClearSearch()
                  },
                  modifier = Modifier.size(46.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Clear search",
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              } else {
                IconButton(
                  onClick = {
                    val ok =
                      runCatching {
                          val intent =
                            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                              putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                              )
                              putExtra(
                                RecognizerIntent.EXTRA_PROMPT,
                                "Say a discourse, book or quote",
                              )
                            }
                          voiceLauncher.launch(intent)
                          true
                        }
                        .getOrDefault(false)
                    if (!ok) {
                      voiceStatusMessage = "Voice input unavailable on this device."
                    }
                  },
                  modifier = Modifier.size(46.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Voice search",
                    tint = OshoColors.TextSecondary,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }
            }
          }
        }

        if (!voiceStatusMessage.isNullOrBlank()) {
          Text(
            text = voiceStatusMessage!!,
            color = OshoColors.OfflineAmber,
            fontSize = 11.5.sp,
            modifier =
              Modifier.padding(horizontal = OshoSpacing.ScreenGutter, vertical = 4.dp).clickable {
                voiceStatusMessage = null
              },
          )
        }

        if (isSearching && query.isNotBlank()) {
          LinearProgressIndicator(
            color = OshoColors.AccentGlow,
            trackColor = Color.Transparent,
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 2.dp)
                .height(2.dp)
                .clip(CircleShape),
          )
        }

        AnimatedVisibility(
          visible = showSearchToolbar,
          enter = expandVertically(tween(150)) + fadeIn(tween(140)),
          exit = shrinkVertically(tween(120)) + fadeOut(tween(100)),
        ) {
          val dynamicScopes =
            remember(
              channelCount,
              showPlaylistCount,
              audiobookCount,
              oshoCount,
              quotesCount,
              activeResultScope,
            ) {
              buildList {
                add("all" to "All")
                if (showPlaylistCount > 0 || activeResultScope == "shows")
                  add("shows" to "Shows & Playlists ($showPlaylistCount)")
                if (audiobookCount > 0 || activeResultScope == "audiobooks")
                  add("audiobooks" to "Talks & Episodes ($audiobookCount)")
                if (channelCount > 0 || activeResultScope == "channels")
                  add("channels" to "Channels ($channelCount)")
                if (oshoCount > 0 || activeResultScope == "series")
                  add("series" to "Discourses ($oshoCount)")
                if (quotesCount > 0 || activeResultScope == "quotes")
                  add("quotes" to "Quotes ($quotesCount)")
              }
            }
          val safeScope =
            if (dynamicScopes.any { it.first == activeResultScope }) activeResultScope else "all"
          LazyRow(
            contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            item(key = "btn_search_filters") {
              val hasFilters = activeAdvFilterCount > 0
              Surface(
                color = if (hasFilters) OshoColors.AccentGlowSoft else OshoColors.SurfaceElevatedL2,
                shape = CircleShape,
                border =
                  BorderStroke(
                    width = 0.7.dp,
                    color =
                      if (hasFilters) OshoColors.AccentPrimary.copy(alpha = 0.75f)
                      else OshoColors.DividerHairline,
                  ),
                modifier =
                  Modifier.height(31.dp).clip(CircleShape).oshoPressClickable(
                    pressedScale = 0.93f
                  ) {
                    showSearchFilterSheet = true
                  },
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 11.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Search filters",
                    tint = if (hasFilters) OshoColors.AccentGlow else OshoColors.TextSecondary,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = if (hasFilters) "Filters ($activeAdvFilterCount)" else "Filters",
                    color = if (hasFilters) OshoColors.AccentGlow else OshoColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = if (hasFilters) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
            item(key = "btn_search_sort_cycle") {
              var showSortMenu by remember { mutableStateOf(false) }
              val sortLabel =
                if (searchOptions.sort != YouTubeSearchSort.RELEVANCE) searchOptions.sort.label
                else if (searchSortMode == "short") "Fewest talks"
                else if (searchSortMode == "long") "Most talks"
                else "Sort"
              Box {
                Surface(
                  color =
                    if (
                      searchOptions.sort != YouTubeSearchSort.RELEVANCE ||
                        searchSortMode != "relevance"
                    )
                      OshoColors.AccentGlowSoft
                    else OshoColors.SurfaceElevatedL2,
                  shape = CircleShape,
                  border =
                    BorderStroke(
                      0.7.dp,
                      if (
                        searchOptions.sort != YouTubeSearchSort.RELEVANCE ||
                          searchSortMode != "relevance"
                      )
                        OshoColors.AccentPrimary.copy(alpha = 0.7f)
                      else OshoColors.DividerHairline,
                    ),
                  modifier =
                    Modifier.height(31.dp)
                      .clip(CircleShape)
                      .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = "Sort search results: $sortLabel"
                      }
                      .oshoPressClickable(pressedScale = 0.93f) { showSortMenu = true },
                ) {
                  Box(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = sortLabel,
                      color =
                        if (
                          searchOptions.sort != YouTubeSearchSort.RELEVANCE ||
                            searchSortMode != "relevance"
                        )
                          OshoColors.AccentGlow
                        else OshoColors.TextSecondary,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Medium,
                    )
                  }
                }
                DropdownMenu(
                  expanded = showSortMenu,
                  onDismissRequest = { showSortMenu = false },
                  modifier = Modifier.background(OshoColors.SurfaceElevatedL2),
                ) {
                  YouTubeSearchSort.entries.forEach { sortOpt ->
                    val selected = searchOptions.sort == sortOpt && searchSortMode == "relevance"
                    DropdownMenuItem(
                      text = {
                        Text(
                          if (sortOpt == YouTubeSearchSort.RELEVANCE) "Relevance (Default)"
                          else sortOpt.label,
                          color = if (selected) OshoColors.AccentGlow else OshoColors.TextPrimary,
                        )
                      },
                      onClick = {
                        searchSortMode = "relevance"
                        onUpdateSearchOptions { it.copy(sort = sortOpt) }
                        showSortMenu = false
                      },
                    )
                  }
                  HorizontalDivider(color = OshoColors.DividerHairline)
                  DropdownMenuItem(
                    text = {
                      Text(
                        "Fewest talks (Series & Books)",
                        color =
                          if (searchSortMode == "short") OshoColors.AccentGlow
                          else OshoColors.TextPrimary,
                      )
                    },
                    onClick = {
                      searchSortMode = "short"
                      showSortMenu = false
                    },
                  )
                  DropdownMenuItem(
                    text = {
                      Text(
                        "Most talks (Series & Books)",
                        color =
                          if (searchSortMode == "long") OshoColors.AccentGlow
                          else OshoColors.TextPrimary,
                      )
                    },
                    onClick = {
                      searchSortMode = "long"
                      showSortMenu = false
                    },
                  )
                }
              }
            }
            item(key = "chip_spoken_mode") {
              val active = searchSpokenOnly
              Surface(
                color = if (active) OshoColors.AccentGlowSoft else OshoColors.SurfaceElevatedL2,
                shape = CircleShape,
                border =
                  BorderStroke(
                    0.7.dp,
                    if (active) OshoColors.AccentPrimary.copy(alpha = 0.75f)
                    else OshoColors.DividerHairline,
                  ),
                modifier =
                  Modifier.height(31.dp).clip(CircleShape).oshoPressClickable(pressedScale = 0.93f) {
                    activeResultScope = "all"
                    onToggleSearchSpokenOnly(!searchSpokenOnly)
                  },
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 12.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "Spoken / Long-form",
                    color = if (active) OshoColors.AccentGlow else OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
            items(
        YouTubeSearchType.entries,
        key = { "yt_type_${it.name}" },
        contentType = { "yt_search_type_chip" },
      ) { ytType ->
              val selected =
                searchOptions.type == ytType &&
                  activeResultScope == "all" &&
                  searchLanguage != "quotes" &&
                  !searchDownloadedOnly
              Surface(
                color = if (selected) Color.White else OshoColors.SurfaceElevatedL2,
                shape = CircleShape,
                border = if (!selected) BorderStroke(0.6.dp, OshoColors.DividerHairline) else null,
                modifier =
                  Modifier.height(31.dp).clip(CircleShape).oshoPressClickable(pressedScale = 0.93f) {
                    activeResultScope = "all"
                    if (searchDownloadedOnly) onToggleDownloadedOnly(false)
                    if (searchLanguage == "quotes") onSelectLanguage("all")
                    onUpdateSearchOptions { it.copy(type = ytType) }
                  },
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 12.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = ytType.label,
                    color = if (selected) OshoColors.CanvasObsidian else OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
            item(key = "chip_downloaded_only") {
              val selected = searchDownloadedOnly
              Surface(
                color = if (selected) Color.White else OshoColors.SurfaceElevatedL2,
                shape = CircleShape,
                border = if (!selected) BorderStroke(0.6.dp, OshoColors.DividerHairline) else null,
                modifier =
                  Modifier.height(31.dp).clip(CircleShape).oshoPressClickable(pressedScale = 0.93f) {
                    onToggleDownloadedOnly(!searchDownloadedOnly)
                  },
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 12.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "Downloaded",
                    color = if (selected) OshoColors.CanvasObsidian else OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  )
                }
              }
            }
            if (quotesCount > 0 || activeResultScope == "quotes" || searchLanguage == "quotes") {
              item(key = "chip_quotes_scope") {
                val selected = activeResultScope == "quotes" || searchLanguage == "quotes"
                Surface(
                  color = if (selected) Color.White else OshoColors.SurfaceElevatedL2,
                  shape = CircleShape,
                  border =
                    if (!selected) BorderStroke(0.6.dp, OshoColors.DividerHairline) else null,
                  modifier =
                    Modifier.height(31.dp)
                      .clip(CircleShape)
                      .oshoPressClickable(pressedScale = 0.93f) {
                        if (selected) {
                          activeResultScope = "all"
                          if (searchLanguage == "quotes") onSelectLanguage("all")
                        } else {
                          activeResultScope = "quotes"
                        }
                      },
                ) {
                  Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = if (quotesCount > 0) "Quotes ($quotesCount)" else "Quotes",
                      color = if (selected) OshoColors.CanvasObsidian else OshoColors.TextSecondary,
                      fontSize = 12.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                  }
                }
              }
            }
            if (dynamicScopes.size > 2 && youtubeSearchItems.isEmpty()) {
              items(
        dynamicScopes,
        key = { "scope_${it.first}" },
        contentType = { "search_scope_chip" },
      ) { (key, label) ->
                val selected = safeScope == key
                Surface(
                  color = if (selected) Color.White else OshoColors.SurfaceElevatedL2,
                  shape = CircleShape,
                  border =
                    if (!selected) BorderStroke(0.6.dp, OshoColors.DividerHairline) else null,
                  modifier =
                    Modifier.height(31.dp).clip(CircleShape).oshoPressClickable(
                      pressedScale = 0.93f
                    ) {
                      activeResultScope = key
                    },
                ) {
                  Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = label,
                      color = if (selected) OshoColors.CanvasObsidian else OshoColors.TextSecondary,
                      fontSize = 12.sp,
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Scrollable Body Area (positioned underneath clean header + obsidian top scrim)
      val reducedMotion = com.oshostream.app.ui.design.LocalReducedMotion.current
      // Hoist heavy discovery/topic derivations above AnimatedContent so switching focus/idle never
      // stalls Frame 0
      val starterTopics =
        remember(personalizedThemes) {
          val dynamicSeeds =
            personalizedThemes.mapNotNull { tid ->
              RecommendationEngine.MASTER_THEMES.firstOrNull { it.id == tid }?.queryKeyword
            }
          (dynamicSeeds +
              listOf(
                "carl jung",
                "ashtavakra gita",
                "dostoevsky",
                "vedanta",
                "marcus aurelius",
                "zen meditation",
                "philosophize this",
              ))
            .distinct()
            .take(8)
        }
      val explorePicks by
        produceState(
          initialValue = emptyList<DiscourseSeries>(),
          recommendedSeries,
          allSeries,
          personalizationCtx,
        ) {
          value =
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
              val pool =
                (recommendedSeries + allSeries.filter { !it.imageUrl.isNullOrBlank() })
                  .distinctBy { it.slug }
                  .filterNot {
                    com.oshostream.app.data.local.HomeScoringRanker.isSeriesExcluded(
                      it,
                      personalizationCtx,
                      allowCompletedBooksFallback = false,
                    )
                  }
                  .ifEmpty {
                    (recommendedSeries + allSeries.filter { !it.imageUrl.isNullOrBlank() })
                      .distinctBy { it.slug }
                      .filterNot {
                        com.oshostream.app.data.local.HomeScoringRanker.isSeriesExcluded(
                          it,
                          personalizationCtx,
                          allowCompletedBooksFallback = true,
                        )
                      }
                  }
              val seenFamilies = HashSet<String>()
              val seenCreators = HashSet<String>()
              var oshoAdded = 0
              val diverse = mutableListOf<DiscourseSeries>()
              for (s in pool) {
                if (diverse.size >= 12) break
                if (s.sourceType == ContentSource.OSHO_WORLD && oshoAdded >= 3) continue
                val titleBase =
                  s.title
                    .lowercase()
                    .substringBefore(" vol")
                    .substringBefore(":")
                    .replace(SEARCH_PICK_CLEAN_REGEX, " ")
                    .trim()
                    .split(SEARCH_PICK_SPACE_REGEX)
                    .take(2)
                    .joinToString("-")
                val famKey =
                  if (s.sourceType == ContentSource.OSHO_WORLD) {
                    "osho_${titleBase.ifBlank { s.slug }}"
                  } else {
                    s.slug
                      .replace(SEARCH_PICK_VOL_REGEX, "")
                      .replace(SEARCH_PICK_TRAIL_NUM_REGEX, "")
                      .lowercase()
                  }
                val crKey =
                  if (s.sourceType == ContentSource.OSHO_WORLD) {
                    famKey
                  } else {
                    (s.channelId ?: s.channelName ?: famKey).lowercase()
                  }
                if (famKey in seenFamilies || crKey in seenCreators) continue
                if (
                  s.sourceType != ContentSource.OSHO_WORLD &&
                    !SpokenContentPurityGate.evaluateTrack(
                        title = s.title,
                        uploader = s.channelName.orEmpty(),
                        episodeCount = s.episodeCount.coerceAtLeast(2),
                        isTrustedTier0 =
                          s.slug.startsWith("rss:") ||
                            YouTubeSpokenClient.isCuratedHandle(s.channelId),
                      )
                      .isClean
                )
                  continue
                seenFamilies.add(famKey)
                seenCreators.add(crKey)
                if (s.sourceType == ContentSource.OSHO_WORLD) oshoAdded++
                diverse.add(s)
              }
              diverse
            }
        }
      Box(modifier = Modifier.weight(1f).fillMaxWidth().nestedScroll(idleScrollConnection)) {
        val swapMs = if (reducedMotion) 0 else minOf(CadenceTheme.motion.tabSwitchMs, 90)
        AnimatedContent(
          targetState = uiMode,
          transitionSpec = {
            fadeIn(tween(swapMs, easing = OshoMotion.CrispEase)) togetherWith
              fadeOut(tween(swapMs, easing = OshoMotion.ExitEase))
          },
          label = "search_mode_transition",
        ) { mode ->
          when (mode) {
            "skeleton" -> {
              CadenceSkeletonSearchResults(modifier = Modifier.padding(top = 10.dp))
            }

            "typing_suggestions" -> {
              val dockPad = LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom
              val qNorm = query.trim()
              val matchingHist =
                remember(qNorm, validTextHistory) {
                  validTextHistory
                    .filter { it.queryText.contains(qNorm, ignoreCase = true) }
                    .take(3)
                }
              val mergedSug =
                remember(qNorm, matchingHist, searchSuggestions) {
                  val histTexts = matchingHist.map { it.queryText }.toHashSet()
                  searchSuggestions.filterNot { it in histTexts }.take(12)
                }
              LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = dockPad),
              ) {
                if (pastedLinkTarget != null) {
                  item(key = "typing_pasted_link") {
                    DirectLinkBanner(
                      target = pastedLinkTarget,
                      onOpen = {
                        focusManager.clearFocus()
                        isSearchFocused = false
                        onOpenSeries(pastedLinkTarget)
                      },
                    )
                  }
                }
                if (cadenceLibraryMatches.isNotEmpty()) {
                  item(key = "typing_cadence_strip") {
                    Column(modifier = Modifier.padding(bottom = 8.dp)) {
                      OshoSectionHeader("In Cadence / Library")
                      LazyRow(
                        contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        items(
        cadenceLibraryMatches.take(6),
        key = { "tcad_${it.slug}" },
        contentType = { "typeahead_cadence" },
      ) { item ->
                          OshoSeriesCoverCard(
                            series = item,
                            subtitle = item.channelName ?: item.language,
                            width = 112.dp,
                            isCurrent = isItemCurrent(item),
                            isPlaying = isItemCurrent(item) && isPlayerPlaying,
                            onClick = {
                              focusManager.clearFocus()
                              isSearchFocused = false
                              onRecordSearchEntityHit(item, isDirectPlayItem(item))
                              if (isDirectPlayItem(item)) onPlaySeriesDirect(item)
                              else onOpenSeries(item)
                            },
                          )
                        }
                      }
                    }
                  }
                }
                items(
        matchingHist,
        key = { "thist_${it.queryText}" },
        contentType = { "typeahead_history" },
      ) { hist ->
                  YouTubeSuggestionRow(
                    text = hist.queryText,
                    highlightQuery = qNorm,
                    isHistory = true,
                    onClick = {
                      focusManager.clearFocus()
                      isSearchFocused = false
                      onApplyQueryAndSubmit(hist.queryText)
                    },
                    onInsertClick = { onReplaceQueryAndSuggest(hist.queryText) },
                  )
                }
                items(
        mergedSug,
        key = { "tsug_$it" },
        contentType = { "typeahead_suggestion" },
      ) { sug ->
                  YouTubeSuggestionRow(
                    text = sug,
                    highlightQuery = qNorm,
                    isHistory = false,
                    onClick = {
                      focusManager.clearFocus()
                      isSearchFocused = false
                      onApplyQueryAndSubmit(sug)
                    },
                    onInsertClick = { onReplaceQueryAndSuggest(sug) },
                  )
                }
                if (qNorm.isNotBlank() && matchingHist.isEmpty() && mergedSug.isEmpty()) {
                  item(key = "tsug_direct_submit") {
                    YouTubeSuggestionRow(
                      text = qNorm,
                      highlightQuery = qNorm,
                      isHistory = false,
                      onClick = {
                        focusManager.clearFocus()
                        isSearchFocused = false
                        onSubmitSearch()
                      },
                      onInsertClick = { onReplaceQueryAndSuggest(qNorm) },
                    )
                  }
                }
              }
            }

            "focused_recents" -> {
              val dockPad = LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom
              LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 10.dp, bottom = dockPad),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (pastedLinkTarget != null) {
                  item(key = "focused_pasted_link") {
                    DirectLinkBanner(
                      target = pastedLinkTarget,
                      onOpen = {
                        focusManager.clearFocus()
                        isSearchFocused = false
                        onOpenSeries(pastedLinkTarget)
                      },
                    )
                  }
                }
                if (recentSearchEntities.isNotEmpty() || validTextHistory.isNotEmpty()) {
                  item(key = "focused_recents_hdr") {
                    OshoSectionHeader(
                      title = "Recents",
                      actionLabel = "Clear all",
                      onActionClick = onClearAllHistory,
                    )
                  }
                  items(
        recentSearchEntities,
        key = { "fent_${it.slug}" },
        contentType = { "recent_entity_card" },
      ) { ent ->
                    val isCh = ent.sourceType == ContentSource.YOUTUBE_CHANNEL
                    val chId = ent.channelId ?: ent.slug.removePrefix("ytch:")
                    val avatarOrThumb =
                      if (isCh) {
                        ent.imageUrl?.takeIf { it.isNotBlank() } ?: resolveChannelAvatar(chId)
                      } else ent.imageUrl
                    Row(
                      modifier =
                        Modifier.fillMaxWidth()
                          .clickable {
                            focusManager.clearFocus()
                            isSearchFocused = false
                            onRecordSearchEntityHit(ent, isDirectPlayItem(ent))
                            if (isDirectPlayItem(ent)) onPlaySeriesDirect(ent)
                            else onOpenSeries(ent)
                          }
                          .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 7.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      DiscourseArtwork(
                        imageUrl = avatarOrThumb,
                        sourceType = ent.sourceType,
                        fallbackTitle = ent.title,
                        modifier = Modifier.size(48.dp),
                        cornerRadius = if (isCh) 24 else 8,
                      )
                      Spacer(modifier = Modifier.width(12.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = ent.title,
                          color = Color.White,
                          fontSize = 14.5.sp,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        val kindLabel =
                          when {
                            isCh -> "Channel • ${ent.channelName ?: "Podcast"}"
                            isDirectPlayItem(ent) -> "Talk • ${ent.channelName ?: ent.language}"
                            ent.sourceType == ContentSource.OSHO_WORLD ->
                              "Discourse Series • ${ent.episodeCount} talks"
                            else -> "Audiobook • ${ent.channelName ?: ent.language}"
                          }
                        Text(
                          text = kindLabel,
                          color = OshoColors.TextSecondary,
                          fontSize = 12.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                      CadenceIconButton(
                        icon = Icons.Default.Clear,
                        contentDescription = "Remove recent ${ent.title}",
                        onClick = { onRemoveRecentEntity(ent.slug) },
                        tint = OshoColors.TextTertiary,
                        iconSize = 18.dp,
                      )
                    }
                  }
                  items(
        validTextHistory,
        key = { "fhist_${it.queryText}" },
        contentType = { "history_row" },
      ) { hist ->
                    val isPinned = pinnedSearches.any { it.equals(hist.queryText, true) }
                    Row(
                      modifier =
                        Modifier.fillMaxWidth()
                          .combinedClickable(
                            onClick = {
                              focusManager.clearFocus()
                              isSearchFocused = false
                              onQueryChange(hist.queryText)
                              onSubmitSearch()
                            },
                            onLongClick = { onTogglePinSearch(hist.queryText) },
                          )
                          .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 9.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Box(
                        modifier =
                          Modifier.size(44.dp)
                            .clip(CircleShape)
                            .background(
                              if (isPinned) OshoColors.AccentGlowSoft else OshoColors.SurfaceCardL1
                            ),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          if (isPinned) Icons.Default.PushPin else Icons.Default.History,
                          contentDescription = null,
                          tint = if (isPinned) OshoColors.AccentGlow else OshoColors.TextSecondary,
                          modifier = Modifier.size(19.dp),
                        )
                      }
                      Spacer(modifier = Modifier.width(12.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = hist.queryText,
                          color = Color.White,
                          fontSize = 14.5.sp,
                          fontWeight = FontWeight.Medium,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          text = if (isPinned) "Pinned search" else "Recent search",
                          color = OshoColors.TextTertiary,
                          fontSize = 11.5.sp,
                        )
                      }
                      CadenceIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Fill query ${hist.queryText}",
                        onClick = { onQueryChange(hist.queryText) },
                        tint = OshoColors.TextTertiary,
                        iconSize = 16.dp,
                        modifier = Modifier.rotate(-135f),
                      )
                      CadenceIconButton(
                        icon = Icons.Default.Clear,
                        contentDescription = "Remove ${hist.queryText}",
                        onClick = { onDeleteHistory(hist.queryText) },
                        tint = OshoColors.TextTertiary,
                        iconSize = 18.dp,
                      )
                    }
                  }
                } else {
                  item(key = "focused_starters_hdr") { OshoSectionHeader("Explore Spoken Ideas") }
                  items(
        starterTopics,
        key = { "st_$it" },
        contentType = { "starter_topic_chip" },
      ) { topic ->
                    Row(
                      modifier =
                        Modifier.fillMaxWidth()
                          .clickable {
                            focusManager.clearFocus()
                            isSearchFocused = false
                            onQueryChange(topic)
                            onSubmitSearch()
                          }
                          .padding(horizontal = OshoSpacing.ScreenGutter, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Box(
                        modifier =
                          Modifier.size(40.dp)
                            .clip(CircleShape)
                            .background(OshoColors.SurfaceCardL1),
                        contentAlignment = Alignment.Center,
                      ) {
                        Icon(
                          Icons.Default.Search,
                          contentDescription = null,
                          tint = OshoColors.TextSecondary,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                      Spacer(modifier = Modifier.width(12.dp))
                      Text(
                        text = topic.replaceFirstChar { it.uppercase() },
                        color = Color.White,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                      )
                    }
                  }
                }
              }
            }

            "idle" -> {
              val searchDockPad =
                LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom
              LazyColumn(
                state = idleListState,
                verticalArrangement = Arrangement.spacedBy(22.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = searchDockPad),
              ) {
                // Zone 1: Recent Entities / Queries Strip (only shown when clean recents exist)
                if (recentSearchEntities.isNotEmpty() || validTextHistory.isNotEmpty()) {
                  item(key = "sec_history") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                      val idleHistoryChips = remember(validTextHistory) { validTextHistory.take(6) }
                      OshoSectionHeader(
                        title = "Recently Searched",
                        actionLabel = "Clear all",
                        onActionClick = onClearAllHistory,
                      )
                      LazyRow(
                        contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        items(
        recentSearchEntities.take(6),
        key = { "rent_${it.slug}" },
        contentType = { "recent_entity_chip" },
      ) { ent ->
                          val isCh = ent.sourceType == ContentSource.YOUTUBE_CHANNEL
                          val chId = ent.channelId ?: ent.slug.removePrefix("ytch:")
                          val art =
                            if (isCh) {
                              ent.imageUrl?.takeIf { it.isNotBlank() } ?: resolveChannelAvatar(chId)
                            } else ent.imageUrl
                          Surface(
                            color = OshoColors.SurfaceCardL1,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.65.dp, OshoColors.DividerHairline),
                            modifier =
                              Modifier.width(172.dp).clip(RoundedCornerShape(10.dp)).clickable {
                                focusManager.clearFocus()
                                onRecordSearchEntityHit(ent, isDirectPlayItem(ent))
                                if (isDirectPlayItem(ent)) onPlaySeriesDirect(ent)
                                else onOpenSeries(ent)
                              },
                          ) {
                            Row(
                              modifier =
                                Modifier.padding(
                                  start = 8.dp,
                                  top = 7.dp,
                                  bottom = 7.dp,
                                  end = 4.dp,
                                ),
                              verticalAlignment = Alignment.CenterVertically,
                            ) {
                              DiscourseArtwork(
                                imageUrl = art,
                                sourceType = ent.sourceType,
                                fallbackTitle = ent.title,
                                modifier = Modifier.size(36.dp),
                                cornerRadius = if (isCh) 18 else 6,
                              )
                              Spacer(modifier = Modifier.width(8.dp))
                              Text(
                                text = ent.title,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                              )
                              CadenceIconButton(
                                icon = Icons.Default.Clear,
                                contentDescription = "Remove ${ent.title}",
                                onClick = { onRemoveRecentEntity(ent.slug) },
                                tint = OshoColors.TextTertiary,
                                iconSize = 15.dp,
                              )
                            }
                          }
                        }
                        items(
        idleHistoryChips,
        key = { "rchip_${it.queryText}" },
        contentType = { "idle_history_chip" },
      ) { hist ->
                          val isPinned = pinnedSearches.any { it.equals(hist.queryText, true) }
                          Surface(
                            color =
                              if (isPinned) OshoColors.AccentGlowSoft
                              else OshoColors.SurfaceElevatedL2,
                            shape = CircleShape,
                            modifier =
                              Modifier.clip(CircleShape)
                                .combinedClickable(
                                  onClick = {
                                    focusManager.clearFocus()
                                    onQueryChange(hist.queryText)
                                    onSubmitSearch()
                                  },
                                  onLongClick = { onTogglePinSearch(hist.queryText) },
                                ),
                          ) {
                            Row(
                              modifier =
                                Modifier.padding(
                                  start = 11.dp,
                                  end = 4.dp,
                                  top = 8.dp,
                                  bottom = 8.dp,
                                ),
                              verticalAlignment = Alignment.CenterVertically,
                            ) {
                              Icon(
                                if (isPinned) Icons.Default.PushPin else Icons.Default.History,
                                contentDescription = null,
                                tint =
                                  if (isPinned) OshoColors.AccentGlow else OshoColors.TextSecondary,
                                modifier = Modifier.size(14.dp),
                              )
                              Spacer(modifier = Modifier.width(6.dp))
                              Text(
                                hist.queryText,
                                color = OshoColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                              )
                              CadenceIconButton(
                                icon = Icons.Default.Clear,
                                contentDescription = "Remove ${hist.queryText}",
                                onClick = { onDeleteHistory(hist.queryText) },
                                tint = OshoColors.TextSecondary,
                                iconSize = 15.dp,
                              )
                            }
                          }
                        }
                      }
                    }
                  }
                }

                // Zone 2: Talks & Essays You Can Preview (tall visual story cards)
                if (previewCandidates.isNotEmpty()) {
                  item(key = "sec_preview_stories") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                      OshoSectionHeader("Talks & essays you can preview")
                      LazyRow(
                        contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        items(
        previewCandidates,
        key = { "prev_${it.slug}" },
        contentType = { "preview_candidate_card" },
      ) { ep ->
                          val isActivePrev = activePreviewSlug == ep.slug && isPreviewPlaying
                          val previewProgress = remember(ep.slug) { Animatable(0f) }
                          LaunchedEffect(isActivePrev) {
                            if (isActivePrev) {
                              previewProgress.snapTo(0f)
                              previewProgress.animateTo(
                                targetValue = 1f,
                                animationSpec =
                                  tween(durationMillis = 30_000, easing = LinearEasing),
                              )
                            } else {
                              previewProgress.snapTo(0f)
                            }
                          }
                          val previewQuote =
                            remember(ep.slug, ep.description) {
                              cleanEpisodeNotes(ep.description).takeIf { it.isNotBlank() }
                            }
                          val cardShape = RoundedCornerShape(8.dp)
                          Surface(
                            color = OshoColors.SurfaceCardL1,
                            shape = cardShape,
                            border =
                              BorderStroke(
                                width = if (isActivePrev) 1.dp else 0.7.dp,
                                color =
                                  if (isActivePrev) OshoColors.AccentGlow
                                  else OshoColors.DividerHairline,
                              ),
                            modifier =
                              Modifier.size(width = 160.dp, height = 216.dp)
                                .clip(cardShape)
                                .clickable {
                                  focusManager.clearFocus()
                                  onTogglePreviewClip(ep)
                                },
                          ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                              DiscourseArtwork(
                                imageUrl = ep.imageUrl,
                                sourceType = ep.sourceType,
                                fallbackTitle = ep.seriesTitle.ifBlank { ep.title },
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 8,
                              )
                              Box(
                                modifier =
                                  Modifier.fillMaxSize()
                                    .background(
                                      Brush.verticalGradient(
                                        listOf(
                                          Color.Black.copy(alpha = 0.28f),
                                          Color.Black.copy(
                                            alpha = if (isActivePrev) 0.45f else 0.14f
                                          ),
                                          Color.Black.copy(alpha = 0.92f),
                                        )
                                      )
                                    )
                              )
                              // Single calm top-left clip badge (no competing top-right pill)
                              Surface(
                                color =
                                  if (isActivePrev) OshoColors.AccentPrimary
                                  else Color.Black.copy(alpha = 0.62f),
                                shape = CircleShape,
                                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                              ) {
                                Row(
                                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                  verticalAlignment = Alignment.CenterVertically,
                                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                  Icon(
                                    imageVector =
                                      if (isActivePrev) Icons.Default.Pause
                                      else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint =
                                      if (isActivePrev) OshoColors.CanvasObsidian else Color.White,
                                    modifier = Modifier.size(11.dp),
                                  )
                                  Text(
                                    text = if (isActivePrev) "Playing clip" else "30s sample",
                                    color =
                                      if (isActivePrev) OshoColors.CanvasObsidian else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                  )
                                }
                              }
                              if (isActivePrev && previewQuote != null) {
                                Surface(
                                  color = Color.Black.copy(alpha = 0.56f),
                                  shape = RoundedCornerShape(6.dp),
                                  modifier =
                                    Modifier.align(Alignment.Center).padding(horizontal = 10.dp),
                                ) {
                                  Text(
                                    text = previewQuote,
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                  )
                                }
                              }
                              // Bottom metadata + separated Preview / Full actions
                              Column(
                                modifier =
                                  Modifier.align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                              ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                  Text(
                                    text = ep.title,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 15.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                  )
                                  if (ep.seriesTitle.isNotBlank()) {
                                    Text(
                                      text = ep.seriesTitle,
                                      color = OshoColors.TextSecondary,
                                      fontSize = 10.5.sp,
                                      maxLines = 1,
                                      overflow = TextOverflow.Ellipsis,
                                    )
                                  }
                                }
                                Row(
                                  modifier = Modifier.fillMaxWidth(),
                                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                                  verticalAlignment = Alignment.CenterVertically,
                                ) {
                                  Surface(
                                    color =
                                      if (isActivePrev) OshoColors.AccentGlow
                                      else Color.White.copy(alpha = 0.16f),
                                    shape = CircleShape,
                                    modifier =
                                      Modifier.weight(1f)
                                        .defaultMinSize(minHeight = 28.dp)
                                        .semantics(mergeDescendants = true) {
                                          role = Role.Button
                                          contentDescription =
                                            if (isActivePrev) "Pause preview of ${ep.title}"
                                            else "Play 30 second preview of ${ep.title}"
                                        }
                                        .clip(CircleShape)
                                        .clickable {
                                          focusManager.clearFocus()
                                          onTogglePreviewClip(ep)
                                        },
                                  ) {
                                    Row(
                                      modifier =
                                        Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                      horizontalArrangement = Arrangement.Center,
                                      verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                      Icon(
                                        imageVector =
                                          if (isActivePrev) Icons.Default.Pause
                                          else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint =
                                          if (isActivePrev) OshoColors.CanvasObsidian
                                          else Color.White,
                                        modifier = Modifier.size(12.dp),
                                      )
                                      Spacer(Modifier.width(4.dp))
                                      Text(
                                        text = if (isActivePrev) "Pause" else "Preview",
                                        color =
                                          if (isActivePrev) OshoColors.CanvasObsidian
                                          else Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                      )
                                    }
                                  }
                                  Surface(
                                    color = Color.White.copy(alpha = 0.14f),
                                    shape = CircleShape,
                                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier =
                                      Modifier.defaultMinSize(minHeight = 28.dp)
                                        .semantics(mergeDescendants = true) {
                                          role = Role.Button
                                          contentDescription = "Play full talk ${ep.title}"
                                        }
                                        .clip(CircleShape)
                                        .clickable {
                                          focusManager.clearFocus()
                                          onPlayEpisodeDirect(ep)
                                        },
                                  ) {
                                    Text(
                                      text = "Full \u2192",
                                      color = Color.White,
                                      fontSize = 10.5.sp,
                                      fontWeight = FontWeight.SemiBold,
                                      maxLines = 1,
                                      modifier =
                                        Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    )
                                  }
                                }
                              }
                              if (isActivePrev) {
                                LinearProgressIndicator(
                                  progress = { previewProgress.value },
                                  color = OshoColors.AccentGlow,
                                  trackColor = Color.White.copy(alpha = 0.16f),
                                  modifier =
                                    Modifier.align(Alignment.BottomCenter)
                                      .fillMaxWidth()
                                      .height(2.5.dp),
                                )
                              }
                            }
                          }
                        }
                      }
                    }
                  }
                }

                // Zone 3: Voices & Thinkers For You (Compact Sleek Creator Cards)
                item(key = "sec_channels") {
                  val dynamicChannels =
                    remember(channelPicks, followedChannels, personalizationCtx) {
                      val base =
                        if (channelPicks.isNotEmpty()) {
                          channelPicks
                        } else {
                          YouTubeSpokenClient.CURATED_CHANNELS.map { cur ->
                            val cachedAvatar =
                              followedChannels
                                .firstOrNull { it.channelId == cur.channelHandleOrId }
                                ?.avatarUrl
                                ?.takeIf { it.isNotBlank() }
                                ?: resolveChannelAvatar(cur.channelHandleOrId)
                            DiscourseSeries(
                              slug = "ytch:${cur.channelHandleOrId}",
                              title = cur.title,
                              language =
                                "${cur.language.replaceFirstChar { it.uppercase() }} • ${cur.subtitle}",
                              episodeCount = 0,
                              imageUrl = cachedAvatar,
                              sourceType = ContentSource.YOUTUBE_CHANNEL,
                              channelId = cur.channelHandleOrId,
                              channelName = cur.title,
                            )
                          }
                        }
                      base.filterNot {
                        com.oshostream.app.data.local.HomeScoringRanker.isSeriesExcluded(
                          it,
                          personalizationCtx,
                          allowCompletedBooksFallback = true,
                        )
                      }
                    }
                  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OshoSectionHeader("Voices & Thinkers For You")
                    LazyRow(
                      contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      items(
                        dynamicChannels,
                        key = { "rec_ch_${it.slug}" },
                        contentType = { "channel_card_compact" },
                      ) { ch ->
                        val chId = ch.channelId ?: ch.slug.removePrefix("ytch:")
                        val isFollowed = followedChannelIds.contains(chId)
                        val liveAvatar =
                          ch.imageUrl?.takeIf { it.isNotBlank() }
                            ?: followedChannels
                              .firstOrNull { it.channelId == chId }
                              ?.avatarUrl
                              ?.takeIf { it.isNotBlank() }
                            ?: resolveChannelAvatar(chId)
                        val resolvedChannel =
                          if (ch.imageUrl == liveAvatar) ch else ch.copy(imageUrl = liveAvatar)
                        val curatedSubtitle =
                          YouTubeSpokenClient.CURATED_CHANNELS.firstOrNull {
                              it.channelHandleOrId == chId
                            }
                            ?.subtitle
                        val cleanDesc =
                          curatedSubtitle
                            ?: ch.language.substringAfter(" • ", "").takeIf {
                              it.isNotBlank() && !it.equals("Trending Podcast", true)
                            }
                            ?: "Podcast & Talks"
                        Surface(
                          color = OshoColors.SurfaceCardL1,
                          shape = RoundedCornerShape(14.dp),
                          border = BorderStroke(0.65.dp, OshoColors.DividerHairline),
                          modifier =
                            Modifier.width(154.dp).clip(RoundedCornerShape(14.dp)).clickable {
                              focusManager.clearFocus()
                              onRecordSearchEntityHit(resolvedChannel, false)
                              onOpenSeries(resolvedChannel)
                            },
                        ) {
                          Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                          ) {
                            DiscourseArtwork(
                              imageUrl = liveAvatar,
                              sourceType = ContentSource.YOUTUBE_CHANNEL,
                              fallbackTitle = ch.title,
                              modifier = Modifier.size(62.dp),
                              cornerRadius = 31,
                            )
                            Text(
                              text = ch.title,
                              color = Color.White,
                              fontSize = 13.sp,
                              fontWeight = FontWeight.Bold,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                              text = cleanDesc,
                              color = OshoColors.TextSecondary,
                              fontSize = 11.sp,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                            OshoFollowPill(
                              isFollowed = isFollowed,
                              onClick = { onToggleFollowChannel(chId, ch.title, liveAvatar) },
                            )
                          }
                        }
                      }
                    }
                  }
                }

                // Zone 4: Cross-Source Picks (MMR Diverse — Never 3x Same Series!)
                if (searchLanguage == "quotes") {
                  item(key = "sec_quote_starters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      OshoSectionHeader("Search Spoken Quotes & Insights")
                      Text(
                        text = "Tap a theme to search across opened transcripts:",
                        style = OshoTypography.meta,
                        modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter),
                      )
                      LazyRow(
                        contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        items(
                          items = QUOTE_STARTER_CHIPS,
                          key = { "quote_starter_$it" },
                          contentType = { "quote_starter_chip" },
                        ) { sample ->
                          Surface(
                            color = OshoColors.SurfaceElevatedL2,
                            shape = CircleShape,
                            modifier =
                              Modifier.clip(CircleShape).clickable {
                                focusManager.clearFocus()
                                onQueryChange(sample)
                                onSubmitSearch()
                              },
                          ) {
                            Text(
                              text = "\"$sample\"",
                              color = OshoColors.AccentGlow,
                              fontSize = 12.5.sp,
                              fontWeight = FontWeight.SemiBold,
                              modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            )
                          }
                        }
                      }
                    }
                  }
                } else if (explorePicks.isNotEmpty()) {
                  item(key = "sec_explore_picks") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                      OshoSectionHeader(
                        if (recommendedSeries.isNotEmpty()) "Cross-Source Picks For You"
                        else "Explore Series"
                      )
                      LazyRow(
                        contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                      ) {
                        items(
        explorePicks,
        key = { "exp_${it.slug}" },
        contentType = { "explore_pick_card" },
      ) { item ->
                          val itemSub =
                            when (item.sourceType) {
                              ContentSource.YOUTUBE_VIDEO ->
                                item.channelName?.takeIf { it.isNotBlank() } ?: "Audiobook"
                              ContentSource.YOUTUBE_PLAYLIST ->
                                if (item.episodeCount > 0) "Book • ${item.episodeCount} ch"
                                else "Audio Book"
                              ContentSource.YOUTUBE_CHANNEL -> "Podcast Channel"
                              ContentSource.OSHO_WORLD ->
                                buildString {
                                  append(item.language.replaceFirstChar { it.uppercase() })
                                  if (item.episodeCount > 0) append(" • ${item.episodeCount} talks")
                                }
                            }
                          OshoSeriesCoverCard(
                            series = item,
                            subtitle = itemSub,
                            width = 134.dp,
                            isCurrent = isItemCurrent(item),
                            isPlaying = isItemCurrent(item) && isPlayerPlaying,
                            onClick = {
                              focusManager.clearFocus()
                              onRecordSearchEntityHit(item, false)
                              onOpenSeries(item)
                            },
                          )
                        }
                      }
                    }
                  }
                }

                // Zone 5: Tinted Editorial Browse Categories (2-Line Clean Wrap + Tilted Artwork)
                item(key = "sec_categories") {
                  val tileTints = remember {
                    listOf(
                      0xFF194B3B, // Deep Sage
                      0xFF563218, // Warm Copper
                      0xFF4B1E38, // Plum Rose
                      0xFF282259, // Midnight Indigo
                      0xFF134252, // Teal Slate
                      0xFF4F3B12, // Ochre Umber
                      0xFF3E2049, // Velvet Violet
                      0xFF144542, // Pine Emerald
                    )
                  }

                  val categoryTiles =
                    remember(allSeries, recommendedSeries, channelPicks) {
                      buildList {
                        val tilePool = (recommendedSeries + allSeries).distinctBy { it.slug }
                        val bookSample =
                          tilePool.firstOrNull {
                            (it.sourceType == ContentSource.YOUTUBE_PLAYLIST ||
                              it.sourceType == ContentSource.YOUTUBE_VIDEO) &&
                              !it.imageUrl.isNullOrBlank()
                          }
                        val channelSample =
                          (channelPicks + tilePool).firstOrNull {
                            it.sourceType == ContentSource.YOUTUBE_CHANNEL &&
                              !it.imageUrl.isNullOrBlank()
                          }
                        add(
                          CategoryTileStyle(
                            title = "Full\nAudiobooks",
                            subtitle = "LibriVox & classics",
                            tintHex = tileTints[0],
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            coverUrl = bookSample?.imageUrl,
                            sourceType = bookSample?.sourceType ?: ContentSource.YOUTUBE_PLAYLIST,
                            onClickAction = {
                              focusManager.clearFocus()
                              activeCategoryHeader =
                                "Full Audiobooks" to "Curated unabridged Hindi & English books"
                              onBrowseCategorySearch("audiobooks", "Audiobooks")
                            },
                          )
                        )
                        add(
                          CategoryTileStyle(
                            title = "Verified\nPodcasts",
                            subtitle = "Channels & RSS",
                            tintHex = tileTints[1],
                            icon = Icons.Default.Podcasts,
                            coverUrl = channelSample?.imageUrl,
                            sourceType = ContentSource.YOUTUBE_CHANNEL,
                            onClickAction = {
                              focusManager.clearFocus()
                              activeCategoryHeader =
                                "Verified Podcasts" to "Spoken podcasts, interviews & essays"
                              onBrowseCategorySearch("channels", "Podcast")
                            },
                          )
                        )
                        OshoGenreTaxonomy.ALL_L1_GENRES.forEachIndexed { idx, l1 ->
                          val tint = tileTints[(idx + 2) % tileTints.size]
                          val firstL2 = OshoGenreTaxonomy.L2_BY_L1[l1.id]?.firstOrNull()
                          val matchedSeries =
                            tilePool.firstOrNull { s ->
                              !s.imageUrl.isNullOrBlank() &&
                                (s.primaryGenreId == firstL2?.id ||
                                  s.title.contains(
                                    firstL2?.searchSeedEn?.substringBefore(' ') ?: l1.title,
                                    ignoreCase = true,
                                  ))
                            } ?: tilePool.getOrNull(idx % tilePool.size.coerceAtLeast(1))
                          val iconVec =
                            when (l1.id) {
                              "eastern_wisdom" -> Icons.Default.SelfImprovement
                              "philosophy_ideas" -> Icons.Default.Psychology
                              "psychology_mind" -> Icons.Default.Spa
                              "science_cosmos" -> Icons.Default.Science
                              "history_society" -> Icons.Default.Public
                              "literature_epics" -> Icons.AutoMirrored.Filled.MenuBook
                              else -> Icons.Default.Explore
                            }
                          val cleanTileTitle =
                            when (l1.id) {
                              "eastern_wisdom" -> "Eastern\nWisdom"
                              "philosophy_ideas" -> "Philosophy &\nIdeas"
                              "psychology_mind" -> "Mind &\nPsychology"
                              "science_cosmos" -> "Science &\nCosmos"
                              "history_society" -> "History &\nCulture"
                              "literature_epics" -> "World\nLiterature"
                              "founders_craft" -> "Founders &\nCraft"
                              "calm_sleep" -> "Calm, Sleep &\nStillness"
                              else -> l1.title
                            }
                          add(
                            CategoryTileStyle(
                              title = cleanTileTitle,
                              subtitle = firstL2?.shortLabel ?: l1.subtitle.substringBefore(","),
                              tintHex = tint,
                              icon = iconVec,
                              coverUrl = matchedSeries?.imageUrl,
                              sourceType = matchedSeries?.sourceType ?: ContentSource.OSHO_WORLD,
                              onClickAction = {
                                focusManager.clearFocus()
                                selectedAtlasL1 = l1
                                val defaultL2 = OshoGenreTaxonomy.L2_BY_L1[l1.id]?.firstOrNull()?.id
                                selectedAtlasL2Id = defaultL2
                                if (defaultL2 != null) onExploreGenre(defaultL2)
                              },
                            )
                          )
                        }
                        add(
                          CategoryTileStyle(
                            title = "Spoken\nQuotes",
                            subtitle = "Inside transcripts",
                            tintHex = tileTints[7],
                            icon = Icons.Default.FormatQuote,
                            onClickAction = {
                              focusManager.clearFocus()
                              activeCategoryHeader =
                                "Spoken Quotes" to "Search insights inside talk transcripts"
                              onBrowseCategorySearch("quotes", "meditation")
                            },
                          )
                        )
                      }
                    }
                  val browseCols = searchWindowMetrics.gridColumns
                  val categoryPairs =
                    remember(categoryTiles, browseCols) { categoryTiles.chunked(browseCols) }
                  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OshoSectionHeader("Browse all")
                    Column(
                      modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter),
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      categoryPairs.forEach { pair ->
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                          pair.forEach { tile ->
                            val tileShape = RoundedCornerShape(8.dp)
                            val tintColor = Color(tile.tintHex)
                            Surface(
                              color = OshoColors.SurfaceCardL1,
                              shape = tileShape,
                              border = BorderStroke(0.65.dp, Color.White.copy(alpha = 0.08f)),
                              modifier =
                                Modifier.weight(1f)
                                  .height(92.dp)
                                  .clip(tileShape)
                                  .oshoPressClickable(
                                    pressedScale = 0.96f,
                                    onClick = tile.onClickAction,
                                  ),
                            ) {
                              Box(
                                modifier =
                                  Modifier.fillMaxSize()
                                    .background(
                                      Brush.linearGradient(
                                        listOf(
                                          tintColor.copy(alpha = 0.86f),
                                          tintColor.copy(alpha = 0.36f),
                                        )
                                      )
                                    )
                              ) {
                                Column(
                                  modifier =
                                    Modifier.fillMaxWidth(0.66f)
                                      .align(Alignment.TopStart)
                                      .padding(start = 12.dp, top = 11.dp, bottom = 8.dp),
                                  verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                  Text(
                                    text = tile.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 17.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                  )
                                  Text(
                                    text = tile.subtitle,
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                  )
                                }
                                // Framed Tilted Right-Corner Thumbnail (Spotify clarity + Cadence
                                // cover frames)
                                Box(
                                  modifier =
                                    Modifier.align(Alignment.BottomEnd)
                                      .offset(x = 8.dp, y = 8.dp)
                                      .size(56.dp)
                                      .rotate(18f)
                                      .clip(RoundedCornerShape(8.dp))
                                      .background(Color.Black.copy(alpha = 0.32f)),
                                  contentAlignment = Alignment.Center,
                                ) {
                                  if (!tile.coverUrl.isNullOrBlank()) {
                                    DiscourseArtwork(
                                      imageUrl = tile.coverUrl,
                                      sourceType = tile.sourceType,
                                      fallbackTitle = tile.title,
                                      modifier = Modifier.fillMaxSize(),
                                      cornerRadius = 8,
                                    )
                                  } else {
                                    Icon(
                                      imageVector = tile.icon,
                                      contentDescription = null,
                                      tint = Color.White.copy(alpha = 0.82f),
                                      modifier = Modifier.size(26.dp),
                                    )
                                  }
                                }
                              }
                            }
                          }
                          repeat(browseCols - pair.size) { Spacer(modifier = Modifier.weight(1f)) }
                        }
                      }
                    }
                  }
                }

                item(key = "sec_browse_catalog_cta") {
                  Surface(
                    color = OshoColors.SurfaceCardL1,
                    shape = CircleShape,
                    border = BorderStroke(0.65.dp, OshoColors.DividerHairline),
                    modifier =
                      Modifier.fillMaxWidth()
                        .padding(horizontal = OshoSpacing.ScreenGutter)
                        .clip(CircleShape)
                        .oshoPressClickable(pressedScale = 0.97f) {
                          focusManager.clearFocus()
                          onBrowseCatalogClick()
                        },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = "Explore All ${allSeries.size} Series & Channels",
                        color = OshoColors.AccentGlow,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = OshoColors.AccentGlow,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }

            else -> {
              // "results" mode (with optional live Typeahead dropdown when focused & typing!)
              val qNorm = query.trim()
              val allChannels =
                remember(results) {
                  results.filter { it.sourceType == ContentSource.YOUTUBE_CHANNEL }
                }
              val allShowPlaylists =
                remember(results) {
                  results.filter { it.sourceType == ContentSource.YOUTUBE_PLAYLIST }
                }
              val allAudiobooks =
                remember(results) {
                  results.filter { it.sourceType == ContentSource.YOUTUBE_VIDEO }
                }
              val allOsho =
                remember(results) { results.filter { it.sourceType == ContentSource.OSHO_WORLD } }
              val effectiveScope =
                when {
                  searchLanguage == "quotes" -> "quotes"
                  activeResultScope in
                    setOf("channels", "shows", "audiobooks", "series", "quotes") ->
                    activeResultScope
                  else -> "all"
                }
              val topResult =
                remember(results, effectiveScope, qNorm) {
                  if (effectiveScope != "all" || results.isEmpty()) null
                  else
                    results.firstOrNull {
                      it.title.equals(qNorm, true) || it.title.startsWith(qNorm, true)
                    } ?: results.firstOrNull()
                }
              val channelResults =
                remember(allChannels, topResult, effectiveScope) {
                  if (effectiveScope == "channels") allChannels
                  else if (effectiveScope == "all")
                    allChannels.filterNot { it.slug == topResult?.slug }
                  else emptyList()
                }
              val showPlaylistResults =
                remember(allShowPlaylists, topResult, effectiveScope, searchSortMode) {
                  val base =
                    if (effectiveScope == "shows") allShowPlaylists
                    else if (effectiveScope == "all")
                      allShowPlaylists.filterNot { it.slug == topResult?.slug }
                    else emptyList()
                  when (searchSortMode) {
                    "short" ->
                      base.sortedBy { if (it.episodeCount > 0) it.episodeCount else Int.MAX_VALUE }
                    "long" -> base.sortedByDescending { it.episodeCount }
                    else -> base
                  }
                }
              val audiobookResults =
                remember(allAudiobooks, topResult, effectiveScope, searchSortMode) {
                  val base =
                    if (effectiveScope == "audiobooks") allAudiobooks
                    else if (effectiveScope == "all")
                      allAudiobooks.filterNot { it.slug == topResult?.slug }
                    else emptyList()
                  when (searchSortMode) {
                    "short" ->
                      base.sortedBy { if (it.episodeCount > 0) it.episodeCount else Int.MAX_VALUE }
                    "long" -> base.sortedByDescending { it.episodeCount }
                    else -> base
                  }
                }
              val oshoResults =
                remember(allOsho, topResult, effectiveScope, searchSortMode) {
                  val base =
                    if (effectiveScope == "series") allOsho
                    else if (effectiveScope == "all")
                      allOsho.filterNot { it.slug == topResult?.slug }
                    else emptyList()
                  when (searchSortMode) {
                    "short" ->
                      base.sortedBy { if (it.episodeCount > 0) it.episodeCount else Int.MAX_VALUE }
                    "long" -> base.sortedByDescending { it.episodeCount }
                    else -> base
                  }
                }
              val visibleQuotes =
                remember(quoteResults, effectiveScope) {
                  if (effectiveScope == "all" || effectiveScope == "quotes") quoteResults
                  else emptyList()
                }

              // Unified single autocomplete suggestion list when focused & typing
              val unifiedSuggestions =
                remember(qNorm, searchSuggestions, allSeries, isSearchFocused) {
                  if (!isSearchFocused || qNorm.length < 2) emptyList()
                  else {
                    val localNames =
                      allSeries
                        .asSequence()
                        .filter { it.title.contains(qNorm, true) }
                        .sortedByDescending { it.title.startsWith(qNorm, true) }
                        .map { it.title }
                        .take(3)
                        .toList()
                    (localNames + searchSuggestions).distinct().take(5)
                  }
                }

              LaunchedEffect(results) {
                if (results.isNotEmpty()) {
                  onPrewarmSearchResults(results)
                }
              }
              LaunchedEffect(effectiveScope, searchLanguage) {
                resultsListState.animateScrollToItem(0)
              }

              val useYouTubeMixedFeed =
                youtubeSearchItems.isNotEmpty() &&
                  !searchDownloadedOnly &&
                  searchLanguage != "quotes" &&
                  searchLanguage != "audiobooks" &&
                  effectiveScope == "all"

              LaunchedEffect(
                resultsListState,
                youtubeSearchItems.size,
                hasMoreSearchResults,
                isLoadingMoreSearch,
                isSearching,
                useYouTubeMixedFeed,
              ) {
                if (!useYouTubeMixedFeed || !hasMoreSearchResults) return@LaunchedEffect
                snapshotFlow {
                    val layout = resultsListState.layoutInfo
                    val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
                    lastVisible to layout.totalItemsCount
                  }
                  .collect { (lastVisible, totalCount) ->
                    if (
                      totalCount > 0 &&
                        lastVisible >= totalCount - 4 &&
                        hasMoreSearchResults &&
                        !isLoadingMoreSearch &&
                        !isSearching
                    ) {
                      onLoadMoreSearchResults()
                    }
                  }
              }

              val resultsDockPad =
                LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom
              LazyColumn(
                state = resultsListState,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = resultsDockPad),
              ) {
                if (unifiedSuggestions.isNotEmpty()) {
                  item(key = "unified_typeahead_strip") {
                    LazyRow(
                      contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      items(
        unifiedSuggestions,
        key = { "usug_$it" },
        contentType = { "unified_suggestion" },
      ) { suggestion ->
                        val matchStart = suggestion.indexOf(qNorm, ignoreCase = true)
                        val annotated =
                          remember(suggestion, qNorm) {
                            buildAnnotatedString {
                              if (matchStart >= 0) {
                                append(suggestion.take(matchStart))
                                withStyle(
                                  SpanStyle(
                                    color = OshoColors.AccentGlow,
                                    fontWeight = FontWeight.Bold,
                                  )
                                ) {
                                  append(
                                    suggestion.substring(matchStart, matchStart + qNorm.length)
                                  )
                                }
                                append(suggestion.drop(matchStart + qNorm.length))
                              } else append(suggestion)
                            }
                          }
                        Surface(
                          color = OshoColors.SurfaceCardL1,
                          shape = CircleShape,
                          border = BorderStroke(0.65.dp, OshoColors.DividerHairline),
                          modifier =
                            Modifier.clip(CircleShape).clickable {
                              focusManager.clearFocus()
                              isSearchFocused = false
                              onQueryChange(suggestion)
                              onSubmitSearch()
                            },
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                          ) {
                            Icon(
                              Icons.Default.Search,
                              contentDescription = null,
                              tint = OshoColors.TextTertiary,
                              modifier = Modifier.size(13.dp),
                            )
                            Text(
                              text = annotated,
                              color = Color.White,
                              fontSize = 12.sp,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                          }
                        }
                      }
                    }
                  }
                }

                activeCategoryHeader?.let { (catTitle, catSub) ->
                  item(key = "category_landing_hero") {
                    Surface(
                      color = OshoColors.BannerInfoBg,
                      shape = RoundedCornerShape(OshoRadius.Hero),
                      border = BorderStroke(0.6.dp, OshoColors.AccentGlow.copy(alpha = 0.25f)),
                      modifier =
                        Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
                    ) {
                      Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            "CURATED CATEGORY",
                            style = OshoTypography.microBadge,
                            color = OshoColors.AccentGlow,
                          )
                          Spacer(modifier = Modifier.height(3.dp))
                          Text(
                            catTitle,
                            color = OshoColors.TextPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                          )
                          Text(catSub, style = OshoTypography.meta)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        OshoActionPill(
                          label = "All",
                          filled = false,
                          onClick = {
                            activeCategoryHeader = null
                            onClearSearch()
                          },
                        )
                      }
                    }
                  }
                }

                if (pastedLinkTarget != null) {
                  item(key = "pasted_link_card") {
                    DirectLinkBanner(
                      target = pastedLinkTarget,
                      onOpen = {
                        focusManager.clearFocus()
                        isSearchFocused = false
                        onOpenSeries(pastedLinkTarget)
                      },
                    )
                  }
                }

                if (useYouTubeMixedFeed) {
                  searchSpellCorrection?.let { spell ->
                    val corrected = spell.correctedQuery?.takeIf { it.isNotBlank() }
                    val didYouMean = spell.didYouMeanQuery?.takeIf { it.isNotBlank() }
                    val orig = spell.originalQuery?.takeIf { it.isNotBlank() }
                    if (corrected != null || didYouMean != null) {
                      item(key = "spell_correction_banner") {
                        Surface(
                          color = OshoColors.SurfaceCardL1,
                          shape = RoundedCornerShape(10.dp),
                          border = BorderStroke(0.6.dp, OshoColors.DividerHairline),
                          modifier =
                            Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
                        ) {
                          Column(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                          ) {
                            if (corrected != null) {
                              Text(
                                text = "Showing results for $corrected",
                                color = OshoColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                              )
                              if (orig != null) {
                                Text(
                                  text = "Search instead for $orig",
                                  color = OshoColors.AccentGlow,
                                  fontSize = 12.sp,
                                  fontWeight = FontWeight.Medium,
                                  modifier =
                                    Modifier.clickable {
                                      focusManager.clearFocus()
                                      isSearchFocused = false
                                      onApplyQueryAndSubmit(orig)
                                    },
                                )
                              }
                            } else if (didYouMean != null) {
                              Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier =
                                  Modifier.clickable {
                                    focusManager.clearFocus()
                                    isSearchFocused = false
                                    onApplyQueryAndSubmit(didYouMean)
                                  },
                              ) {
                                Text(
                                  text = "Did you mean:",
                                  color = OshoColors.TextSecondary,
                                  fontSize = 12.5.sp,
                                )
                                Text(
                                  text = didYouMean,
                                  color = OshoColors.AccentGlow,
                                  fontSize = 13.sp,
                                  fontWeight = FontWeight.Bold,
                                )
                              }
                            }
                          }
                        }
                      }
                    }
                  }

                  if (cadenceLibraryMatches.isNotEmpty()) {
                    item(key = "cadence_library_strip") {
                      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OshoSectionHeader("In Cadence / Library")
                        LazyRow(
                          contentPadding = PaddingValues(horizontal = OshoSpacing.ScreenGutter),
                          horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                          items(
        cadenceLibraryMatches,
        key = { "cad_${it.slug}" },
        contentType = { "cadence_library_match" },
      ) { item ->
                            val isDl = downloadedSeriesSlugs.contains(item.slug)
                            val badge =
                              when {
                                isDl -> "Downloaded"
                                savedSlugs.contains(item.slug) -> "Saved"
                                item.sourceType == ContentSource.OSHO_WORLD ->
                                  "${item.language.replaceFirstChar { it.uppercase() }} • ${item.episodeCount} talks"
                                else -> item.channelName ?: item.language
                              }
                            OshoSeriesCoverCard(
                              series = item,
                              subtitle = badge,
                              width = 132.dp,
                              isCurrent = isItemCurrent(item),
                              isPlaying = isItemCurrent(item) && isPlayerPlaying,
                              onClick = {
                                focusManager.clearFocus()
                                isSearchFocused = false
                                onRecordSearchEntityHit(item, isDirectPlayItem(item))
                                if (isDirectPlayItem(item)) onPlaySeriesDirect(item)
                                else onOpenSeries(item)
                              },
                            )
                          }
                        }
                      }
                    }
                  }

                  if (quoteResults.isNotEmpty()) {
                    item(key = "quotes_teaser_pill") {
                      Surface(
                        color = OshoColors.SurfaceCardL1,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.6.dp, OshoColors.DividerHairline),
                        modifier =
                          Modifier.fillMaxWidth()
                            .padding(horizontal = OshoSpacing.ScreenGutter)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { activeResultScope = "quotes" },
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                          Icon(
                            Icons.Default.FormatQuote,
                            contentDescription = null,
                            tint = OshoColors.AccentGlow,
                            modifier = Modifier.size(18.dp),
                          )
                          Text(
                            text = "${quoteResults.size} matching quote${if (quoteResults.size == 1) "" else "s"} in your transcripts",
                            color = OshoColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                          )
                          Text(
                            text = "View",
                            color = OshoColors.AccentGlow,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                          )
                        }
                      }
                    }
                  }

                  itemsIndexed(
                    youtubeSearchItems,
                    key = { idx, item -> "yt_${idx}_${item.stableKey}" },
                    contentType = { _, item -> "yt_${item::class.simpleName}" },
                  ) { _, item ->
                    when (item) {
                      is InnerTubeSearchItem.Video -> {
                        val ep = item.episode
                        val isPlayingThis = activeEpisodeSlug == ep.slug && isPlayerPlaying
                        val isCurrentThis = activeEpisodeSlug == ep.slug
                        CadenceSearchVideoRow(
                          episode = ep,
                          channelAvatarUrl =
                            ep.channelAvatarUrl?.takeIf { it.isNotBlank() }
                              ?: ep.creatorHandle.takeIf { it.isNotBlank() }?.let(resolveChannelAvatar),
                          isCurrent = isCurrentThis,
                          isPlaying = isPlayingThis,
                          onClick = {
                            focusManager.clearFocus()
                            isSearchFocused = false
                            onRecordSearchEngagement()
                            onPlaySearchEpisode(ep, false)
                          },
                          onChannelClick = {
                            if (ep.seriesSlug.startsWith("ytch:")) {
                              focusManager.clearFocus()
                              isSearchFocused = false
                              onOpenSeries(
                                DiscourseSeries(
                                  slug = ep.seriesSlug,
                                  title = ep.seriesTitle,
                                  language = "all",
                                  episodeCount = 1,
                                  imageUrl = ep.channelAvatarUrl,
                                  sourceType = ContentSource.YOUTUBE_CHANNEL,
                                  channelId = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") },
                                  channelName = ep.seriesTitle,
                                )
                              )
                            }
                          },
                          onMoreClick = { episodeOptionsTarget = ep },
                        )
                      }
                      is InnerTubeSearchItem.Channel -> {
                        val ch = item.series
                        val chId = ch.channelId ?: ch.slug.removePrefix("ytch:")
                        val liveAvatar =
                          ch.imageUrl?.takeIf { it.isNotBlank() } ?: resolveChannelAvatar(chId)
                        CadenceSearchChannelRow(
                          channel = ch,
                          avatarUrl = liveAvatar,
                          isFollowed = followedChannelIds.contains(chId),
                          isCurrent = isItemCurrent(ch),
                          onClick = {
                            focusManager.clearFocus()
                            isSearchFocused = false
                            onRecordSearchEntityHit(ch, false)
                            onOpenSeries(ch)
                          },
                          onFollowClick = { onToggleFollowChannel(chId, ch.title, liveAvatar) },
                          onMoreClick = { resultOptionsTarget = ch },
                        )
                      }
                      is InnerTubeSearchItem.Playlist -> {
                        val pl = item.series
                        val isSaved = savedSlugs.contains(pl.slug)
                        val isCurrent = isItemCurrent(pl)
                        CadenceSearchPlaylistRow(
                          playlist = pl,
                          isSaved = isSaved,
                          isDownloaded = downloadedSeriesSlugs.contains(pl.slug),
                          isCurrent = isCurrent,
                          isPlaying = isCurrent && isPlayerPlaying,
                          onClick = {
                            focusManager.clearFocus()
                            isSearchFocused = false
                            onRecordSearchEntityHit(pl, false)
                            onOpenSeries(pl)
                          },
                          onMoreClick = { resultOptionsTarget = pl },
                        )
                      }
                    }
                  }
                } else {

                if (topResult != null) {
                  item(key = "top_result_${topResult.slug}") {
                    val topCurrent = isItemCurrent(topResult)
                    val topPlaying = topCurrent && isPlayerPlaying
                    val isTopCh = topResult.sourceType == ContentSource.YOUTUBE_CHANNEL
                    val topChId = topResult.channelId ?: topResult.slug.removePrefix("ytch:")
                    val resolvedTopArt =
                      if (isTopCh) {
                        topResult.imageUrl?.takeIf { it.isNotBlank() }
                          ?: resolveChannelAvatar(topChId)
                      } else topResult.imageUrl
                    val directTop = isDirectPlayItem(topResult)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                      OshoSectionHeader("Top Result")
                      Surface(
                        color = OshoColors.SurfaceElevatedL2,
                        shape = RoundedCornerShape(OshoRadius.Card),
                        border = BorderStroke(0.65.dp, Color.White.copy(alpha = 0.08f)),
                        modifier =
                          Modifier.fillMaxWidth()
                            .padding(horizontal = OshoSpacing.ScreenGutter)
                            .clip(RoundedCornerShape(OshoRadius.Card))
                            .combinedClickable(
                              onClick = {
                                focusManager.clearFocus()
                                isSearchFocused = false
                                onRecordSearchEntityHit(topResult, directTop)
                                if (directTop) {
                                  if (topCurrent) onTogglePlayPause()
                                  else onPlaySeriesDirect(topResult)
                                } else {
                                  onOpenSeries(topResult)
                                }
                              },
                              onLongClick = { resultOptionsTarget = topResult },
                            ),
                      ) {
                        Column(
                          modifier = Modifier.padding(14.dp),
                          verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                          Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                          ) {
                            Box(modifier = Modifier.size(64.dp)) {
                              DiscourseArtwork(
                                imageUrl = resolvedTopArt,
                                sourceType = topResult.sourceType,
                                fallbackTitle = topResult.title,
                                modifier = Modifier.size(64.dp),
                                cornerRadius = if (isTopCh) 32 else 10,
                              )
                              if (topCurrent) {
                                Box(
                                  modifier =
                                    Modifier.fillMaxSize()
                                      .clip(if (isTopCh) CircleShape else RoundedCornerShape(10.dp))
                                      .background(OshoColors.CanvasObsidian.copy(alpha = 0.60f)),
                                  contentAlignment = Alignment.Center,
                                ) {
                                  AnimatedEqualizerBars(
                                    isPlaying = topPlaying,
                                    color = OshoColors.AccentGlow,
                                  )
                                }
                              }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                              Text(
                                text =
                                  when {
                                    isTopCh && topResult.slug.startsWith("rss:") -> "PODCAST RSS"
                                    isTopCh -> "CHANNEL"
                                    topResult.sourceType == ContentSource.YOUTUBE_PLAYLIST ->
                                      "SHOW • PLAYLIST"
                                    directTop -> "TALK • EPISODE"
                                    topResult.sourceType == ContentSource.OSHO_WORLD ->
                                      "DISCOURSE SERIES"
                                    else -> "AUDIOBOOK"
                                  },
                                style = OshoTypography.microBadge,
                                color = OshoColors.AccentGlow,
                              )
                              Spacer(modifier = Modifier.height(2.dp))
                              Text(
                                text = topResult.title,
                                color =
                                  if (topCurrent) OshoColors.AccentGlow else OshoColors.TextPrimary,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = if (isTopCh) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                              )
                              val sub =
                                when {
                                  isTopCh -> topResult.language.ifBlank { "Podcast & Channel" }
                                  topResult.sourceType == ContentSource.YOUTUBE_PLAYLIST ->
                                    listOfNotNull(
                                        topResult.channelName?.takeIf { it.isNotBlank() },
                                        if (topResult.episodeCount > 0)
                                          "${topResult.episodeCount} episodes"
                                        else null,
                                      )
                                      .joinToString(" • ")
                                      .ifBlank { "Show playlist" }
                                  topResult.sourceType == ContentSource.OSHO_WORLD ->
                                    "Discourse • ${topResult.language.replaceFirstChar { it.uppercase() }}" +
                                      if (topResult.episodeCount > 0)
                                        " • ${topResult.episodeCount} talks"
                                      else ""
                                  else ->
                                    "${topResult.channelName ?: "Audiobook"} • ${topResult.language}"
                                }
                              Text(
                                text = sub,
                                style = OshoTypography.meta,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                              )
                            }
                            if (!isTopCh) {
                              Spacer(modifier = Modifier.width(6.dp))
                              CadenceOverflowButton(
                                itemTitle = topResult.title,
                                onClick = { resultOptionsTarget = topResult },
                              )
                              OshoPlayCircleButton(
                                isPlaying = topPlaying,
                                isCurrent = topCurrent,
                                size = 38.dp,
                                onClick = {
                                  focusManager.clearFocus()
                                  isSearchFocused = false
                                  onRecordSearchEntityHit(topResult, true)
                                  if (topCurrent) onTogglePlayPause()
                                  else onPlaySeriesDirect(topResult)
                                },
                              )
                            }
                          }
                          if (isTopCh) {
                            Row(
                              modifier = Modifier.fillMaxWidth(),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                              CadenceFollowButton(
                                channelName = topResult.title,
                                isFollowed = followedChannelIds.contains(topChId),
                                onClick = {
                                  onToggleFollowChannel(topChId, topResult.title, resolvedTopArt)
                                },
                              )
                              Spacer(modifier = Modifier.weight(1f))
                              CadenceOverflowButton(
                                itemTitle = topResult.title,
                                onClick = { resultOptionsTarget = topResult },
                              )
                              OshoPlayCircleButton(
                                isPlaying = topPlaying,
                                isCurrent = topCurrent,
                                size = 38.dp,
                                onClick = {
                                  focusManager.clearFocus()
                                  isSearchFocused = false
                                  onRecordSearchEntityHit(topResult, true)
                                  if (topCurrent) onTogglePlayPause()
                                  else onPlaySeriesDirect(topResult)
                                },
                              )
                            }
                          }
                        }
                      }
                    }
                  }
                }

                if (channelResults.isNotEmpty()) {
                  item(key = "hdr_res_ch") {
                    OshoSectionHeader("Podcasts & Channels (${channelResults.size})")
                  }
                  if (searchWindowMetrics.useTwoPane) {
                    val chPairs = channelResults.chunked(2)
                    itemsIndexed(
                      chPairs,
                      key = { idx, pair -> "ch_pair_${idx}_${pair.first().slug}" },
                      contentType = { _, _ -> "channel_card_pair" },
                    ) { _, pair ->
                      Row(
                        modifier =
                          Modifier.fillMaxWidth()
                            .padding(horizontal = CadenceTheme.spacing.gutterWide),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                      ) {
                        pair.forEach { ch ->
                          val chId = ch.channelId ?: ch.slug.removePrefix("ytch:")
                          val isFollowed = followedChannelIds.contains(chId)
                          val resolvedAvatar =
                            ch.imageUrl?.takeIf { it.isNotBlank() } ?: resolveChannelAvatar(chId)
                          val resolvedCh =
                            if (ch.imageUrl == resolvedAvatar) ch
                            else ch.copy(imageUrl = resolvedAvatar)
                          val chSub =
                            ch.language.takeIf { it.isNotBlank() }
                              ?: if (ch.slug.startsWith("rss:")) "Podcast RSS Feed"
                              else "YouTube Spoken Channel"
                          Box(modifier = Modifier.weight(1f)) {
                            OshoUnifiedMediaRow(
                              title = ch.title,
                              subtitle = chSub,
                              imageUrl = resolvedAvatar,
                              sourceType = ContentSource.YOUTUBE_CHANNEL,
                              isCurrent = isItemCurrent(ch),
                              isPlaying = isItemCurrent(ch) && isPlayerPlaying,
                              uniformSurface = false,
                              preserveArtworkAspect = true,
                              artworkSlug = ch.slug,
                              badgeLabel = if (ch.slug.startsWith("rss:")) "RSS" else null,
                              onClick = {
                                focusManager.clearFocus()
                                isSearchFocused = false
                                onRecordSearchEntityHit(resolvedCh, false)
                                onOpenSeries(resolvedCh)
                              },
                              trailingContent = {
                                CadenceFollowButton(
                                  channelName = ch.title,
                                  isFollowed = isFollowed,
                                  onClick = {
                                    onToggleFollowChannel(chId, ch.title, resolvedAvatar)
                                  },
                                )
                              },
                            )
                          }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                      }
                    }
                  } else {
                    itemsIndexed(
                      channelResults,
                      key = { idx, c -> "ch_${idx}_${c.slug}" },
                      contentType = { _, _ -> "channel_card" },
                    ) { _, ch ->
                      val chId = ch.channelId ?: ch.slug.removePrefix("ytch:")
                      val isFollowed = followedChannelIds.contains(chId)
                      val resolvedAvatar =
                        ch.imageUrl?.takeIf { it.isNotBlank() } ?: resolveChannelAvatar(chId)
                      val resolvedCh =
                        if (ch.imageUrl == resolvedAvatar) ch else ch.copy(imageUrl = resolvedAvatar)
                      val chSub =
                        ch.language.takeIf { it.isNotBlank() }
                          ?: if (ch.slug.startsWith("rss:")) "Podcast RSS Feed"
                          else "YouTube Spoken Channel"
                      Column(modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter)) {
                        OshoUnifiedMediaRow(
                          title = ch.title,
                          subtitle = chSub,
                          imageUrl = resolvedAvatar,
                          sourceType = ContentSource.YOUTUBE_CHANNEL,
                          isCurrent = isItemCurrent(ch),
                          isPlaying = isItemCurrent(ch) && isPlayerPlaying,
                          uniformSurface = false,
                          preserveArtworkAspect = true,
                          artworkSlug = ch.slug,
                          badgeLabel = if (ch.slug.startsWith("rss:")) "RSS" else null,
                          onClick = {
                            focusManager.clearFocus()
                            isSearchFocused = false
                            onRecordSearchEntityHit(resolvedCh, false)
                            onOpenSeries(resolvedCh)
                          },
                          trailingContent = {
                            CadenceFollowButton(
                              channelName = ch.title,
                              isFollowed = isFollowed,
                              onClick = { onToggleFollowChannel(chId, ch.title, resolvedAvatar) },
                            )
                          },
                        )
                        HorizontalDivider(
                          modifier = Modifier.padding(start = 64.dp),
                          color = CadenceTheme.colors.divider.copy(alpha = 0.45f),
                        )
                      }
                    }
                  }
                }

                if (showPlaylistResults.isNotEmpty()) {
                  item(key = "hdr_res_shows") {
                    OshoSectionHeader(
                      title = "Shows & Playlists (${showPlaylistResults.size})",
                      modifier = Modifier.padding(top = 6.dp),
                    )
                  }
                  if (searchWindowMetrics.useTwoPane) {
                    val showPairs = showPlaylistResults.chunked(2)
                    itemsIndexed(
                      showPairs,
                      key = { idx, pair -> "show_pair_${idx}_${pair.first().slug}" },
                      contentType = { _, _ -> "search_rich_card_pair" },
                    ) { _, pair ->
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        pair.forEach { item ->
                          val isCurrent = isItemCurrent(item)
                          Box(modifier = Modifier.weight(1f)) {
                            SearchRichResultCard(
                              series = item,
                              subtitle =
                                listOfNotNull(
                                    item.channelName?.takeIf { it.isNotBlank() },
                                    if (item.episodeCount > 0) "${item.episodeCount} episodes"
                                    else null,
                                  )
                                  .joinToString(" • ")
                                  .ifBlank { "Show playlist" },
                              isSaved = savedSlugs.contains(item.slug),
                              isDownloaded = downloadedSeriesSlugs.contains(item.slug),
                              isCurrent = isCurrent,
                              isPlaying = isCurrent && isPlayerPlaying,
                              onOpen = {
                                focusManager.clearFocus()
                                isSearchFocused = false
                                onRecordSearchEntityHit(item, false)
                                onOpenSeries(item)
                              },
                              onPlayDirect = {
                                focusManager.clearFocus()
                                isSearchFocused = false
                                onRecordSearchEntityHit(item, true)
                                if (isCurrent) onTogglePlayPause() else onPlaySeriesDirect(item)
                              },
                              onToggleSave = { onToggleSaveSeries(item) },
                              onMoreOptions = { resultOptionsTarget = item },
                              preferDirectPlayOnRowTap = false,
                            )
                          }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                      }
                    }
                  } else {
                    itemsIndexed(
                      showPlaylistResults,
                      key = { idx, s -> "show_${idx}_${s.slug}" },
                      contentType = { _, _ -> "search_rich_card" },
                    ) { _, item ->
                      val isCurrent = isItemCurrent(item)
                      SearchRichResultCard(
                        series = item,
                        subtitle =
                          listOfNotNull(
                              item.channelName?.takeIf { it.isNotBlank() },
                              if (item.episodeCount > 0) "${item.episodeCount} episodes" else null,
                            )
                            .joinToString(" • ")
                            .ifBlank { "Show playlist" },
                        isSaved = savedSlugs.contains(item.slug),
                        isDownloaded = downloadedSeriesSlugs.contains(item.slug),
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && isPlayerPlaying,
                        onOpen = {
                          focusManager.clearFocus()
                          isSearchFocused = false
                          onRecordSearchEntityHit(item, false)
                          onOpenSeries(item)
                        },
                        onPlayDirect = {
                          focusManager.clearFocus()
                          isSearchFocused = false
                          onRecordSearchEntityHit(item, true)
                          if (isCurrent) onTogglePlayPause() else onPlaySeriesDirect(item)
                        },
                        onToggleSave = { onToggleSaveSeries(item) },
                        onMoreOptions = { resultOptionsTarget = item },
                        preferDirectPlayOnRowTap = false,
                      )
                    }
                  }
                }

                if (audiobookResults.isNotEmpty()) {
                  item(key = "hdr_res_ab") {
                    OshoSectionHeader(
                      title = "Talks, Episodes & Books (${audiobookResults.size})",
                      modifier = Modifier.padding(top = 6.dp),
                    )
                  }
                  if (searchWindowMetrics.useTwoPane) {
                    val abPairs = audiobookResults.chunked(2)
                    itemsIndexed(
                      abPairs,
                      key = { idx, pair -> "ab_pair_${idx}_${pair.first().slug}" },
                      contentType = { _, _ -> "search_rich_card_pair" },
                    ) { _, pair ->
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        pair.forEach { item ->
                          val isCurrent = isItemCurrent(item)
                          val isDirect = isDirectPlayItem(item)
                          Box(modifier = Modifier.weight(1f)) {
                            SearchRichResultCard(
                              series = item,
                              subtitle = "${item.channelName ?: "Audiobook"} • ${item.language}",
                              isSaved = savedSlugs.contains(item.slug),
                              isDownloaded = downloadedSeriesSlugs.contains(item.slug),
                              isCurrent = isCurrent,
                              isPlaying = isCurrent && isPlayerPlaying,
                              onOpen = {
                                focusManager.clearFocus()
                                isSearchFocused = false
                                onRecordSearchEntityHit(item, false)
                                onOpenSeries(item)
                              },
                              onPlayDirect = {
                                focusManager.clearFocus()
                                isSearchFocused = false
                                onRecordSearchEntityHit(item, true)
                                if (isCurrent) onTogglePlayPause() else onPlaySeriesDirect(item)
                              },
                              onToggleSave = { onToggleSaveSeries(item) },
                              onMoreOptions = { resultOptionsTarget = item },
                              preferDirectPlayOnRowTap = isDirect,
                            )
                          }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                      }
                    }
                  } else {
                    itemsIndexed(
                      audiobookResults,
                      key = { idx, b -> "bk_${idx}_${b.slug}" },
                      contentType = { _, _ -> "search_rich_card" },
                    ) { _, item ->
                      val isCurrent = isItemCurrent(item)
                      val isDirect = isDirectPlayItem(item)
                      SearchRichResultCard(
                        series = item,
                        subtitle = "${item.channelName ?: "Audiobook"} • ${item.language}",
                        isSaved = savedSlugs.contains(item.slug),
                        isDownloaded = downloadedSeriesSlugs.contains(item.slug),
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && isPlayerPlaying,
                        onOpen = {
                          focusManager.clearFocus()
                          isSearchFocused = false
                          onRecordSearchEntityHit(item, false)
                          onOpenSeries(item)
                        },
                        onPlayDirect = {
                          focusManager.clearFocus()
                          isSearchFocused = false
                          onRecordSearchEntityHit(item, true)
                          if (isCurrent) onTogglePlayPause() else onPlaySeriesDirect(item)
                        },
                        onToggleSave = { onToggleSaveSeries(item) },
                        onMoreOptions = { resultOptionsTarget = item },
                        preferDirectPlayOnRowTap = isDirect,
                      )
                    }
                  }
                }

                if (oshoResults.isNotEmpty()) {
                  item(key = "hdr_res_osho") {
                    OshoSectionHeader(
                      title = "Discourse Series (${oshoResults.size})",
                      modifier = Modifier.padding(top = 6.dp),
                    )
                  }
                  itemsIndexed(
                    oshoResults,
                    key = { idx, s -> "osho_${idx}_${s.slug}" },
                    contentType = { _, _ -> "search_rich_card" },
                  ) { _, series ->
                    val isCurrent = isItemCurrent(series)
                    SearchRichResultCard(
                      series = series,
                      subtitle =
                        "Discourse • ${series.language.replaceFirstChar { it.uppercase() }}${if (series.episodeCount > 0) " • ${series.episodeCount} talks" else ""}",
                      isSaved = savedSlugs.contains(series.slug),
                      isDownloaded = downloadedSeriesSlugs.contains(series.slug),
                      isCurrent = isCurrent,
                      isPlaying = isCurrent && isPlayerPlaying,
                      onOpen = {
                        focusManager.clearFocus()
                        isSearchFocused = false
                        onRecordSearchEntityHit(series, false)
                        onOpenSeries(series)
                      },
                      onPlayDirect = {
                        focusManager.clearFocus()
                        isSearchFocused = false
                        onRecordSearchEntityHit(series, true)
                        if (isCurrent) onTogglePlayPause() else onPlaySeriesDirect(series)
                      },
                      onToggleSave = { onToggleSaveSeries(series) },
                      onMoreOptions = { resultOptionsTarget = series },
                      preferDirectPlayOnRowTap = false,
                    )
                  }
                }
                }

                if (!useYouTubeMixedFeed && visibleQuotes.isNotEmpty()) {
                  item(key = "hdr_res_quotes") {
                    OshoSectionHeader(
                      title = "Matching Spoken Quotes (${visibleQuotes.size})",
                      modifier = Modifier.padding(top = 6.dp),
                    )
                  }
                  itemsIndexed(
                    visibleQuotes,
                    key = { idx, q -> "q_${idx}_${q.episodeSlug}_${q.timestampMs}" },
                    contentType = { _, _ -> "quote_hit_card" },
                  ) { _, hit ->
                    val qShape = RoundedCornerShape(OshoRadius.Card)
                    val isQuotePlaying = hit.episodeSlug == activeEpisodeSlug
                    Surface(
                      color =
                        if (isQuotePlaying) OshoColors.SurfaceElevatedL2
                        else OshoColors.SurfaceCardL1,
                      shape = qShape,
                      modifier =
                        Modifier.fillMaxWidth()
                          .padding(horizontal = OshoSpacing.ScreenGutter)
                          .clip(qShape)
                          .clickable {
                            focusManager.clearFocus()
                            isSearchFocused = false
                            onPlayQuoteHit(hit)
                          },
                    ) {
                      Row(
                        modifier = Modifier.padding(OshoSpacing.CardPad),
                        verticalAlignment = Alignment.Top,
                      ) {
                        Icon(
                          Icons.Default.FormatQuote,
                          contentDescription = null,
                          tint = OshoColors.AccentGlow,
                          modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                          val highlightedQuote =
                            remember(hit.quoteText, qNorm) {
                              buildAnnotatedString {
                                if (qNorm.isBlank()) {
                                  append(hit.quoteText)
                                } else {
                                  val lower = hit.quoteText.lowercase()
                                  val needle = qNorm.lowercase()
                                  var start = 0
                                  while (true) {
                                    val matchIdx = lower.indexOf(needle, startIndex = start)
                                    if (matchIdx < 0) {
                                      append(hit.quoteText.substring(start))
                                      break
                                    }
                                    if (matchIdx > start)
                                      append(hit.quoteText.substring(start, matchIdx))
                                    withStyle(
                                      SpanStyle(
                                        color = OshoColors.CanvasObsidian,
                                        background = Color.White,
                                        fontWeight = FontWeight.Bold,
                                      )
                                    ) {
                                      append(
                                        hit.quoteText.substring(matchIdx, matchIdx + needle.length)
                                      )
                                    }
                                    start = matchIdx + needle.length
                                  }
                                }
                              }
                            }
                          Text(
                            highlightedQuote,
                            style = OshoTypography.body,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                          )
                          Spacer(modifier = Modifier.height(6.dp))
                          val quoteOriginLabel =
                            when (hit.sourceOrigin) {
                              "WORD_ALIGNED" -> "Transcript"
                              "OFFICIAL_CAPTIONS" -> "Transcript"
                              else -> "Generated notes"
                            }
                          Text(
                            "${hit.episodeTitle} • Jump to ${formatDuration(hit.timestampMs)} • $quoteOriginLabel",
                            style = OshoTypography.meta.merge(OshoTypography.tabular),
                            color = OshoColors.AccentGlow,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                        if (isQuotePlaying) {
                          Spacer(modifier = Modifier.width(8.dp))
                          AnimatedEqualizerBars(
                            isPlaying = isPlayerPlaying,
                            color = OshoColors.AccentGlow,
                          )
                        }
                      }
                    }
                  }
                }

                val hasVisibleResults =
                  youtubeSearchItems.isNotEmpty() ||
                    cadenceLibraryMatches.isNotEmpty() ||
                    topResult != null ||
                    channelResults.isNotEmpty() ||
                    audiobookResults.isNotEmpty() ||
                    oshoResults.isNotEmpty() ||
                    visibleQuotes.isNotEmpty()
                if (!searchError.isNullOrBlank() && hasVisibleResults && !isSearching) {
                  item(key = "partial_search_error_banner") {
                    Surface(
                      color = OshoColors.SurfaceCardL1,
                      shape = RoundedCornerShape(12.dp),
                      border = BorderStroke(0.65.dp, OshoColors.DividerHairline),
                      modifier =
                        Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Text(
                          text = searchError,
                          color = OshoColors.TextSecondary,
                          fontSize = 12.5.sp,
                          modifier = Modifier.weight(1f),
                        )
                        Text(
                          text = "Retry",
                          color = OshoColors.AccentGlow,
                          fontSize = 12.5.sp,
                          fontWeight = FontWeight.Bold,
                          modifier =
                            Modifier.clip(CircleShape)
                              .clickable { onSubmitSearch() }
                              .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                      }
                    }
                  }
                }
                if (useYouTubeMixedFeed && isLoadingMoreSearch) {
                  item(key = "yt_search_loading_more") {
                    Box(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      CircularProgressIndicator(
                        color = OshoColors.AccentGlow,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp),
                      )
                    }
                  }
                }
                if (!isSearching && !hasVisibleResults) {
                  item(key = "empty_search_results") {
                    val hasAnyFilter =
                      searchLanguage != "all" ||
                        searchDownloadedOnly ||
                        searchLengthFilter != "all" ||
                        activeResultScope != "all" ||
                        !searchOptions.isDefault ||
                        searchSpokenOnly
                    val closestLibraryMatches =
                      remember(qNorm, allSeries) {
                        if (qNorm.length < 3) emptyList()
                        else {
                          val firstTok = qNorm.take(3).lowercase()
                          allSeries
                            .filter {
                              it.title.contains(firstTok, true) ||
                                it.language.contains(firstTok, true)
                            }
                            .take(4)
                        }
                      }
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                      OshoEmptyState(
                        icon =
                          if (!searchError.isNullOrBlank()) Icons.Default.CloudOff
                          else Icons.Default.GraphicEq,
                        title =
                          if (!searchError.isNullOrBlank()) "Search Unavailable"
                          else "No Matches Found",
                        subtitle =
                          when {
                            !searchError.isNullOrBlank() -> searchError
                            searchLanguage == "quotes" || activeResultScope == "quotes" ->
                              "No quotes matched \"$query\" yet. Open any talk's Transcript tab to index it."
                            hasAnyFilter ->
                              "No results matched \"$query\" with your current filters."
                            else -> "No talks or series matched \"$query\"."
                          },
                        actionLabel =
                          when {
                            !searchError.isNullOrBlank() -> "Retry"
                            hasAnyFilter -> "Clear Filters"
                            else -> "Search Transcripts"
                          },
                        onActionClick = {
                          focusManager.clearFocus()
                          when {
                            !searchError.isNullOrBlank() -> onSubmitSearch()
                            hasAnyFilter -> {
                              activeResultScope = "all"
                              onResetYouTubeSearchFilters()
                            }
                            else -> {
                              onSelectLanguage("quotes")
                              onSubmitSearch()
                            }
                          }
                        },
                        modifier = Modifier.padding(top = 18.dp),
                      )
                      if (closestLibraryMatches.isNotEmpty()) {
                        OshoSectionHeader("Closest in Your Archive")
                        closestLibraryMatches.forEach { fallback ->
                          Box(modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter)) {
                            OshoUnifiedMediaRow(
                              title = fallback.title,
                              subtitle = "${fallback.language} • ${fallback.episodeCount} talks",
                              imageUrl = fallback.imageUrl,
                              sourceType = fallback.sourceType,
                              onClick = {
                                focusManager.clearFocus()
                                onOpenSeries(fallback)
                              },
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
        // Subtle Top Obsidian Fade Scrim inside body Box so scrolling rows melt cleanly under bar
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(10.dp)
              .align(Alignment.TopCenter)
              .background(
                Brush.verticalGradient(
                  listOf(
                    OshoColors.CanvasObsidian,
                    OshoColors.CanvasObsidian.copy(alpha = 0.45f),
                    Color.Transparent,
                  )
                )
              )
        )
      }
    }

    if (showSearchFilterSheet) {
      OshoBottomSheet(
        title = "Search Filters",
        subtitle =
          if (query.isNotBlank()) "Refine results for \"${query.trim()}\""
          else "Customize search results",
        onDismiss = { showSearchFilterSheet = false },
      ) {
        OshoSheetOptionRow(
          label = "Spoken / Long-form Only (6m+, No Music)",
          subtitle = "Filter out Shorts, brief clips, and music videos",
          icon = Icons.Default.GraphicEq,
          isSelected = searchSpokenOnly,
          onClick = { onToggleSearchSpokenOnly(!searchSpokenOnly) },
        )
        OshoSheetOptionRow(
          label = "Offline Downloaded Only",
          subtitle = "Search only audio saved on your device",
          icon = Icons.Default.CloudDone,
          isSelected = searchDownloadedOnly,
          onClick = { onToggleDownloadedOnly(!searchDownloadedOnly) },
        )
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Sort By", style = OshoTypography.microBadge, color = OshoColors.AccentGlow)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
        YouTubeSearchSort.entries,
        key = { "sheet_sort_${it.name}" },
        contentType = { "yt_sort_chip" },
      ) { sOpt ->
              val active = searchOptions.sort == sOpt
              Surface(
                color = if (active) OshoColors.AccentGlowSoft else OshoColors.SurfaceElevatedL2,
                shape = CircleShape,
                border =
                  BorderStroke(
                    0.7.dp,
                    if (active) OshoColors.AccentPrimary.copy(alpha = 0.75f)
                    else OshoColors.DividerHairline,
                  ),
                modifier =
                  Modifier.clip(CircleShape).clickable {
                    onUpdateSearchOptions { it.copy(sort = sOpt) }
                  },
              ) {
                Text(
                  text = sOpt.label,
                  color = if (active) OshoColors.AccentGlow else OshoColors.TextSecondary,
                  fontSize = 12.sp,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
              }
            }
          }
        }
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Duration", style = OshoTypography.microBadge, color = OshoColors.AccentGlow)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
        YouTubeSearchDuration.entries,
        key = { "sheet_dur_${it.name}" },
        contentType = { "yt_duration_chip" },
      ) { dOpt ->
              val active = searchOptions.duration == dOpt
              Surface(
                color = if (active) OshoColors.AccentGlowSoft else OshoColors.SurfaceElevatedL2,
                shape = CircleShape,
                border =
                  BorderStroke(
                    0.7.dp,
                    if (active) OshoColors.AccentPrimary.copy(alpha = 0.75f)
                    else OshoColors.DividerHairline,
                  ),
                modifier =
                  Modifier.clip(CircleShape).clickable {
                    onUpdateSearchOptions { it.copy(duration = dOpt) }
                  },
              ) {
                Text(
                  text = dOpt.label,
                  color = if (active) OshoColors.AccentGlow else OshoColors.TextSecondary,
                  fontSize = 12.sp,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
              }
            }
          }
        }
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Upload Date", style = OshoTypography.microBadge, color = OshoColors.AccentGlow)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
        YouTubeSearchUploadDate.entries,
        key = { "sheet_date_${it.name}" },
        contentType = { "yt_date_chip" },
      ) { uOpt ->
              val active = searchOptions.uploadDate == uOpt
              Surface(
                color = if (active) OshoColors.AccentGlowSoft else OshoColors.SurfaceElevatedL2,
                shape = CircleShape,
                border =
                  BorderStroke(
                    0.7.dp,
                    if (active) OshoColors.AccentPrimary.copy(alpha = 0.75f)
                    else OshoColors.DividerHairline,
                  ),
                modifier =
                  Modifier.clip(CircleShape).clickable {
                    onUpdateSearchOptions { it.copy(uploadDate = uOpt) }
                  },
              ) {
                Text(
                  text = uOpt.label,
                  color = if (active) OshoColors.AccentGlow else OshoColors.TextSecondary,
                  fontSize = 12.sp,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
              }
            }
          }
        }
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Language", style = OshoTypography.microBadge, color = OshoColors.AccentGlow)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "All Languages", "hindi" to "Hindi", "english" to "English").forEach {
              (key, label) ->
              val active =
                (if (searchLanguage == "hindi" || searchLanguage == "english") searchLanguage
                else "all") == key
              Surface(
                color = if (active) OshoColors.AccentGlowSoft else OshoColors.SurfaceElevatedL2,
                shape = CircleShape,
                border =
                  BorderStroke(
                    0.7.dp,
                    if (active) OshoColors.AccentPrimary.copy(alpha = 0.75f)
                    else OshoColors.DividerHairline,
                  ),
                modifier = Modifier.clip(CircleShape).clickable { onSelectLanguage(key) },
              ) {
                Text(
                  text = label,
                  color = if (active) OshoColors.AccentGlow else OshoColors.TextSecondary,
                  fontSize = 12.sp,
                  fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
              }
            }
          }
        }
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Series Length", style = OshoTypography.microBadge, color = OshoColors.AccentGlow)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "all" to "Any Size",
                "short" to "≤10 talks",
                "medium" to "11–35",
                "long" to "36+",
              )
              .forEach { (key, label) ->
                val active = searchLengthFilter == key
                Surface(
                  color = if (active) OshoColors.AccentGlowSoft else OshoColors.SurfaceElevatedL2,
                  shape = CircleShape,
                  border =
                    BorderStroke(
                      0.7.dp,
                      if (active) OshoColors.AccentPrimary.copy(alpha = 0.75f)
                      else OshoColors.DividerHairline,
                    ),
                  modifier = Modifier.clip(CircleShape).clickable { onSelectLengthFilter(key) },
                ) {
                  Text(
                    text = label,
                    color = if (active) OshoColors.AccentGlow else OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                  )
                }
              }
          }
        }
        if (
          searchDownloadedOnly ||
            searchLengthFilter != "all" ||
            searchLanguage == "hindi" ||
            searchLanguage == "english" ||
            activeResultScope != "all" ||
            !searchOptions.isDefault ||
            searchSpokenOnly
        ) {
          OshoSheetOptionRow(
            label = "Reset All Filters",
            icon = Icons.Default.Clear,
            destructive = false,
            onClick = {
              activeResultScope = "all"
              onResetYouTubeSearchFilters()
              showSearchFilterSheet = false
            },
          )
        }
      }
    }

    resultOptionsTarget?.let { target ->
      val isCh = target.sourceType == ContentSource.YOUTUBE_CHANNEL
      val chId = target.channelId ?: target.slug.removePrefix("ytch:")
      val isCur = isItemCurrent(target)
      val isSaved =
        if (isCh) followedChannelIds.contains(chId) else savedSlugs.contains(target.slug)
      val matchReason = remember(target.slug, query) { onExplainSearchMatch(target) }
      OshoBottomSheet(
        title = target.title,
        subtitle = if (isCh) "Channel & Podcast" else (target.channelName ?: "Search Match"),
        onDismiss = { resultOptionsTarget = null },
      ) {
        Surface(
          color = OshoColors.SurfaceElevatedL2,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
          Text(
            text = matchReason,
            color = OshoColors.AccentGlow,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(12.dp),
          )
        }
        OshoSheetOptionRow(
          label = if (isCur && isPlayerPlaying) "Pause" else "Play Now",
          icon = if (isCur && isPlayerPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          onClick = {
            onRecordSearchEntityHit(target, true)
            if (isCur) onTogglePlayPause() else onPlaySeriesDirect(target)
            resultOptionsTarget = null
          },
        )
        OshoSheetOptionRow(
          label = "Add to Queue Next",
          icon = Icons.AutoMirrored.Filled.PlaylistAdd,
          onClick = {
            onAddSeriesToQueueNext(target)
            resultOptionsTarget = null
          },
        )
        OshoSheetOptionRow(
          label = "Open ${if (isCh) "Channel" else "Series / Details"}",
          icon = Icons.AutoMirrored.Filled.ArrowForward,
          onClick = {
            onRecordSearchEntityHit(target, false)
            resultOptionsTarget = null
            onOpenSeries(target)
          },
        )
        OshoSheetOptionRow(
          label = "Share Link",
          icon = Icons.Default.Share,
          onClick = {
            resultOptionsTarget = null
            onShareSeries(target)
          },
        )
        OshoSheetOptionRow(
          label =
            if (isCh) {
              if (isSaved) "Unfollow Channel" else "Follow Channel"
            } else {
              if (isSaved) "Remove from Saved" else "Save to Library"
            },
          icon = if (isSaved) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
          onClick = {
            if (isCh) onToggleFollowChannel(chId, target.title, target.imageUrl)
            else onToggleSaveSeries(target)
            resultOptionsTarget = null
          },
        )
        OshoSheetOptionRow(
          label = if (isCh) "Hide this channel from recommendations" else "Not interested",
          icon = Icons.Default.VisibilityOff,
          destructive = true,
          onClick = {
            val blockKey = if (isCh) "ytch:$chId" else target.slug
            onDismissRecommendation(blockKey, target.title)
            resultOptionsTarget = null
          },
        )
      }
    }

    episodeOptionsTarget?.let { ep ->
      val isCurrent = activeEpisodeSlug == ep.slug
      OshoBottomSheet(
        title = ep.title,
        subtitle =
          listOfNotNull(
              ep.seriesTitle.takeIf { it.isNotBlank() },
              ep.durationText.takeIf { it.isNotBlank() },
            )
            .joinToString(" • "),
        onDismiss = { episodeOptionsTarget = null },
      ) {
        OshoSheetOptionRow(
          label = if (isCurrent && isPlayerPlaying) "Pause Audio" else "Play Audio",
          icon = if (isCurrent && isPlayerPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
          onClick = {
            onPlaySearchEpisode(ep, false)
            episodeOptionsTarget = null
          },
        )
        OshoSheetOptionRow(
          label = "Watch in Video Mode",
          icon = Icons.AutoMirrored.Filled.PlaylistPlay,
          onClick = {
            onPlaySearchEpisode(ep, true)
            episodeOptionsTarget = null
          },
        )
        OshoSheetOptionRow(
          label = "Add to Queue Next",
          icon = Icons.AutoMirrored.Filled.PlaylistAdd,
          onClick = {
            onEnqueueEpisodeNext(ep)
            episodeOptionsTarget = null
          },
        )
        if (ep.seriesSlug.startsWith("ytch:")) {
          OshoSheetOptionRow(
            label = "Open Channel (${ep.seriesTitle})",
            icon = Icons.AutoMirrored.Filled.ArrowForward,
            onClick = {
              episodeOptionsTarget = null
              onOpenSeries(
                DiscourseSeries(
                  slug = ep.seriesSlug,
                  title = ep.seriesTitle,
                  language = "all",
                  episodeCount = 1,
                  imageUrl = ep.channelAvatarUrl,
                  sourceType = ContentSource.YOUTUBE_CHANNEL,
                  channelId = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") },
                  channelName = ep.seriesTitle,
                )
              )
            },
          )
        }
      }
    }

    BackHandler(enabled = selectedAtlasL1 != null) { selectedAtlasL1 = null }

    AnimatedVisibility(
      visible = selectedAtlasL1 != null,
      modifier = Modifier.zIndex(10f),
      enter =
        slideInHorizontally(
          initialOffsetX = { fullWidth -> fullWidth / 4 },
          animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        ) + fadeIn(animationSpec = tween(durationMillis = 180)),
      exit =
        slideOutHorizontally(
          targetOffsetX = { fullWidth -> fullWidth / 4 },
          animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        ) + fadeOut(animationSpec = tween(durationMillis = 150)),
    ) {
      selectedAtlasL1?.let { atlasL1 ->
        val windowMetrics = rememberCadenceWindowMetrics()
        val childGenres = remember(atlasL1.id) { OshoGenreTaxonomy.L2_BY_L1[atlasL1.id].orEmpty() }
        val activeL2Id = selectedAtlasL2Id ?: childGenres.firstOrNull()?.id.orEmpty()
        val matchingSeries =
          remember(genreExploreSeries, allSeries, activeL2Id) {
            val catalogMatches =
              allSeries.filter { s ->
                s.primaryGenreId == activeL2Id || s.subGenres.contains(activeL2Id)
              }
            (genreExploreSeries + catalogMatches).distinctBy { it.slug }.take(30)
          }
        val matchingEpisodes =
          remember(genreExploreEpisodes, activeL2Id) {
            genreExploreEpisodes
              .filter { ep ->
                ep.primaryGenreId == activeL2Id ||
                  ep.subGenres.contains(activeL2Id) ||
                  ep.primaryGenreId.isBlank()
              }
              .distinctBy { it.slug }
              .take(30)
          }
        Column(
          modifier =
            Modifier.fillMaxSize()
              .background(CadenceTheme.colors.canvas)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
              )
              .statusBarsPadding()
        ) {
          Column(modifier = Modifier.cadenceBoundedWidth(windowMetrics.contentMaxWidth)) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CadenceIconButton(
                onClick = { selectedAtlasL1 = null },
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to Search",
                tint = CadenceTheme.colors.textPrimary,
              )
              Spacer(Modifier.width(4.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = atlasL1.title,
                  color = CadenceTheme.colors.textPrimary,
                  fontSize = 18.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = atlasL1.subtitle,
                  color = CadenceTheme.colors.textSecondary,
                  fontSize = 12.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            HorizontalDivider(color = CadenceTheme.colors.divider.copy(alpha = 0.55f))
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding =
                PaddingValues(top = 12.dp, bottom = LocalBottomDockInset.current + 24.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (childGenres.isNotEmpty()) {
                item(key = "atlas_subgenres") {
                  LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    items(
        childGenres,
        key = { it.id },
        contentType = { "atlas_child_genre" },
      ) { l2 ->
                      val active = activeL2Id == l2.id
                      CadenceFilterChip(
                        label = l2.title,
                        selected = active,
                        onClick = {
                          selectedAtlasL2Id = l2.id
                          onExploreGenre(l2.id)
                        },
                      )
                    }
                  }
                }
              }
              if (isLoadingGenreExplore) {
                item(key = "atlas_loading") {
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier =
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                      )
                      Text(
                        "Discovering spoken talks & series...",
                        color = OshoColors.TextSecondary,
                        fontSize = 12.sp,
                      )
                    }
                    if (matchingEpisodes.isEmpty() && matchingSeries.isEmpty()) {
                      CadenceSkeletonMediaList(count = 5, variant = SkeletonMediaVariant.VIDEO)
                    }
                  }
                }
              }
              if (matchingEpisodes.isNotEmpty()) {
                item(key = "atlas_ep_hdr") {
                  OshoSectionHeader(
                    title = "Spoken talks & episodes",
                    modifier = Modifier.padding(top = 4.dp),
                  )
                }
                itemsIndexed(
        matchingEpisodes,
        key = { idx, ep -> "atlas_ep_${idx}_${ep.slug}" },
        contentType = { _, _ -> "atlas_episode_row" },
      ) {
                  _,
                  ep ->
                  val epDate = formatSmartEpisodeDate(ep.publishedDate)
                  val epDur = formatMediaDuration(ep.durationText, ep.durationMs)
                  val epMeta =
                    listOf(ep.seriesTitle, epDate, epDur)
                      .filter { it.isNotBlank() }
                      .joinToString(" • ")
                  Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    OshoUnifiedMediaRow(
                      title =
                        com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(ep.title),
                      subtitle = epMeta,
                      imageUrl = ep.imageUrl,
                      sourceType = ep.sourceType,
                      isCurrent = ep.slug == activeEpisodeSlug,
                      isPlaying = ep.slug == activeEpisodeSlug && isPlayerPlaying,
                      uniformSurface = false,
                      preserveArtworkAspect = true,
                      artworkSlug = ep.slug,
                      onClick = {
                        selectedAtlasL1 = null
                        onPlayEpisodeDirect(ep)
                      },
                    )
                    HorizontalDivider(
                      modifier = Modifier.padding(start = 64.dp),
                      color = CadenceTheme.colors.divider.copy(alpha = 0.45f),
                    )
                  }
                }
              }
              if (matchingSeries.isNotEmpty()) {
                item(key = "atlas_series_hdr") {
                  OshoSectionHeader(
                    title = "Series & channels",
                    modifier = Modifier.padding(top = 8.dp),
                  )
                }
                itemsIndexed(
        matchingSeries,
        key = { idx, s -> "atlas_ser_${idx}_${s.slug}" },
        contentType = { _, _ -> "atlas_series_row" },
      ) {
                  _,
                  s ->
                  Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    OshoUnifiedMediaRow(
                      title = s.title,
                      subtitle = s.channelName ?: "${s.language} • ${s.episodeCount} talks",
                      imageUrl = s.imageUrl,
                      sourceType = s.sourceType,
                      isCurrent = isItemCurrent(s),
                      isPlaying = isItemCurrent(s) && isPlayerPlaying,
                      uniformSurface = false,
                      preserveArtworkAspect = true,
                      artworkSlug = s.slug,
                      onClick = {
                        selectedAtlasL1 = null
                        onOpenSeries(s)
                      },
                    )
                    HorizontalDivider(
                      modifier = Modifier.padding(start = 64.dp),
                      color = CadenceTheme.colors.divider.copy(alpha = 0.45f),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DirectLinkBanner(target: DiscourseSeries, onOpen: () -> Unit) {
  Surface(
    color = OshoColors.BannerInfoBg,
    shape = RoundedCornerShape(OshoRadius.Card),
    border = BorderStroke(0.65.dp, OshoColors.AccentGlow.copy(alpha = 0.35f)),
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = OshoSpacing.ScreenGutter)
        .clip(RoundedCornerShape(OshoRadius.Card))
        .clickable(onClick = onOpen),
  ) {
    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
      Icon(
        imageVector = Icons.Default.Link,
        contentDescription = null,
        tint = OshoColors.AccentGlow,
        modifier = Modifier.size(22.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text =
            if (target.slug.startsWith("rss:")) "PODCAST RSS FEED DETECTED"
            else "DIRECT LINK DETECTED",
          style = OshoTypography.microBadge,
          color = OshoColors.AccentGlow,
        )
        Text(
          text = target.title,
          color = OshoColors.TextPrimary,
          fontSize = 14.5.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Icon(
        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
        contentDescription = "Open link",
        tint = OshoColors.AccentGlow,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun SearchRichResultCard(
  series: DiscourseSeries,
  subtitle: String,
  isSaved: Boolean,
  isDownloaded: Boolean = false,
  isCurrent: Boolean = false,
  isPlaying: Boolean = false,
  onOpen: () -> Unit,
  onPlayDirect: () -> Unit,
  onToggleSave: () -> Unit,
  onMoreOptions: () -> Unit,
  preferDirectPlayOnRowTap: Boolean = true,
) {
  Column(modifier = Modifier.padding(horizontal = OshoSpacing.ScreenGutter)) {
    OshoUnifiedMediaRow(
      title = series.title,
      subtitle = subtitle,
      imageUrl = series.imageUrl,
      sourceType = series.sourceType,
      isCurrent = isCurrent,
      isPlaying = isPlaying,
      uniformSurface = false,
      preserveArtworkAspect = true,
      artworkSlug = series.slug,
      badgeLabel = if (isDownloaded) "Offline" else null,
      onClick = if (preferDirectPlayOnRowTap) onPlayDirect else onOpen,
      trailingContent = {
        if (isCurrent) {
          OshoPlayCircleButton(isPlaying = isPlaying, isCurrent = true, onClick = onPlayDirect)
        } else {
          CadenceOverflowButton(itemTitle = series.title, onClick = onMoreOptions)
        }
      },
    )
    HorizontalDivider(
      modifier = Modifier.padding(start = 64.dp),
      color = CadenceTheme.colors.divider.copy(alpha = 0.45f),
    )
  }
}

@Composable
private fun YouTubeSuggestionRow(
  text: String,
  highlightQuery: String,
  isHistory: Boolean,
  onClick: () -> Unit,
  onInsertClick: () -> Unit,
) {
  val annotated =
    remember(text, highlightQuery) {
      val q = highlightQuery.trim()
      val idx = if (q.isNotBlank()) text.indexOf(q, ignoreCase = true) else -1
      buildAnnotatedString {
        if (idx >= 0) {
          withStyle(SpanStyle(color = OshoColors.TextSecondary)) { append(text.take(idx)) }
          withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) {
            append(text.substring(idx, idx + q.length))
          }
          withStyle(SpanStyle(color = OshoColors.TextSecondary)) {
            append(text.drop(idx + q.length))
          }
        } else {
          withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Medium)) {
            append(text)
          }
        }
      }
    }
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(start = OshoSpacing.ScreenGutter, end = 6.dp, top = 4.dp, bottom = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = if (isHistory) Icons.Default.History else Icons.Default.Search,
      contentDescription = null,
      tint = OshoColors.TextSecondary,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(14.dp))
    Text(
      text = annotated,
      fontSize = 15.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    CadenceIconButton(
      icon = Icons.AutoMirrored.Filled.ArrowForward,
      contentDescription = "Fill query $text",
      onClick = onInsertClick,
      tint = OshoColors.TextSecondary,
      iconSize = 18.dp,
      modifier = Modifier.rotate(-135f),
    )
  }
}

@Composable
private fun CadenceSearchVideoRow(
  episode: DiscourseEpisode,
  channelAvatarUrl: String?,
  isCurrent: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onChannelClick: () -> Unit,
  onMoreClick: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter)) {
    Row(
      modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.width(124.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(8.dp))
            .background(OshoColors.SurfaceCardL1)
      ) {
        AsyncImage(
          model = episode.imageUrl,
          contentDescription = episode.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
        if (isCurrent) {
          Box(
            modifier =
              Modifier.fillMaxSize().background(OshoColors.CanvasObsidian.copy(alpha = 0.56f)),
            contentAlignment = Alignment.Center,
          ) {
            AnimatedEqualizerBars(isPlaying = isPlaying, color = OshoColors.AccentGlow)
          }
        }
        if (episode.durationText.isNotBlank()) {
          Box(
            modifier =
              Modifier.align(Alignment.BottomEnd)
                .padding(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.82f))
                .padding(horizontal = 5.dp, vertical = 1.dp)
          ) {
            Text(
              text = episode.durationText,
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
              style = OshoTypography.tabular,
            )
          }
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = episode.title,
          color = if (isCurrent) OshoColors.AccentGlow else OshoColors.TextPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          lineHeight = 18.5.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
          modifier = Modifier.clickable(onClick = onChannelClick),
        ) {
          if (!channelAvatarUrl.isNullOrBlank()) {
            DiscourseArtwork(
              imageUrl = channelAvatarUrl,
              sourceType = ContentSource.YOUTUBE_CHANNEL,
              fallbackTitle = episode.seriesTitle,
              modifier = Modifier.size(16.dp),
              cornerRadius = 8,
            )
          }
          if (episode.seriesTitle.isNotBlank()) {
            Text(
              text = episode.seriesTitle,
              color = OshoColors.TextSecondary,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        val viewsPart =
          if (episode.viewCount > 0L) {
            DisplayMetaFormatter.formatViewCount(episode.viewCount)
          } else null
        val statsLine =
          listOfNotNull(viewsPart, episode.publishedDate.takeIf { it.isNotBlank() })
            .joinToString(" • ")
        if (statsLine.isNotBlank()) {
          Text(
            text = statsLine,
            color = OshoColors.TextTertiary,
            fontSize = 11.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      CadenceOverflowButton(itemTitle = episode.title, onClick = onMoreClick)
    }
    HorizontalDivider(
      modifier = Modifier.padding(start = 136.dp),
      color = CadenceTheme.colors.divider.copy(alpha = 0.36f),
    )
  }
}

@Composable
private fun CadenceSearchPlaylistRow(
  playlist: DiscourseSeries,
  isSaved: Boolean,
  isDownloaded: Boolean,
  isCurrent: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onMoreClick: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter)) {
    Row(
      modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(
        modifier = Modifier.width(124.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        // Subtle dual stacked deck bars unmistakably signaling a Playlist/Series
        Box(
          modifier =
            Modifier.fillMaxWidth(0.76f)
              .height(3.dp)
              .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
              .background(Color.White.copy(alpha = 0.14f))
        )
        Spacer(modifier = Modifier.height(1.5.dp))
        Box(
          modifier =
            Modifier.fillMaxWidth(0.88f)
              .height(3.dp)
              .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
              .background(Color.White.copy(alpha = 0.25f))
        )
        Spacer(modifier = Modifier.height(1.5.dp))
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .aspectRatio(16f / 9f)
              .clip(RoundedCornerShape(8.dp))
              .background(OshoColors.SurfaceCardL1)
        ) {
          AsyncImage(
            model = playlist.imageUrl,
            contentDescription = playlist.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          if (isCurrent) {
            Box(
              modifier =
                Modifier.fillMaxSize().background(OshoColors.CanvasObsidian.copy(alpha = 0.56f)),
              contentAlignment = Alignment.Center,
            ) {
              AnimatedEqualizerBars(isPlaying = isPlaying, color = OshoColors.AccentGlow)
            }
          }
          Row(
            modifier =
              Modifier.align(Alignment.BottomEnd)
                .padding(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.84f))
                .padding(horizontal = 5.dp, vertical = 1.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(12.dp),
            )
            if (playlist.episodeCount > 0) {
              Text(
                text = playlist.episodeCount.toString(),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                style = OshoTypography.tabular,
              )
            }
          }
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text =
            buildString {
              append("PLAYLIST")
              if (playlist.episodeCount > 0) append(" • ${playlist.episodeCount} VIDEOS")
              if (isDownloaded) append(" • OFFLINE")
              else if (isSaved) append(" • SAVED")
            },
          style = OshoTypography.microBadge,
          color = OshoColors.AccentGlow,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = playlist.title,
          color = if (isCurrent) OshoColors.AccentGlow else OshoColors.TextPrimary,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          lineHeight = 18.5.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        playlist.channelName?.takeIf { it.isNotBlank() }?.let { owner ->
          Text(
            text = owner,
            color = OshoColors.TextSecondary,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      CadenceOverflowButton(itemTitle = playlist.title, onClick = onMoreClick)
    }
    HorizontalDivider(
      modifier = Modifier.padding(start = 136.dp),
      color = CadenceTheme.colors.divider.copy(alpha = 0.36f),
    )
  }
}

@Composable
private fun CadenceSearchChannelRow(
  channel: DiscourseSeries,
  avatarUrl: String?,
  isFollowed: Boolean,
  isCurrent: Boolean,
  onClick: () -> Unit,
  onFollowClick: () -> Unit,
  onMoreClick: () -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter)) {
    Row(
      modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      DiscourseArtwork(
        imageUrl = avatarUrl,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        fallbackTitle = channel.title,
        modifier = Modifier.size(56.dp),
        cornerRadius = 28,
      )
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "CHANNEL",
          style = OshoTypography.microBadge,
          color = OshoColors.AccentGlow,
        )
        Text(
          text = channel.title,
          color = if (isCurrent) OshoColors.AccentGlow else OshoColors.TextPrimary,
          fontSize = 15.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val chSub =
          channel.recommendationReason.ifBlank {
            channel.channelId?.takeIf { it.isNotBlank() } ?: "YouTube Channel"
          }
        Text(
          text = chSub,
          color = OshoColors.TextSecondary,
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      CadenceFollowButton(
        channelName = channel.title,
        isFollowed = isFollowed,
        onClick = onFollowClick,
      )
      CadenceOverflowButton(itemTitle = channel.title, onClick = onMoreClick)
    }
    HorizontalDivider(
      modifier = Modifier.padding(start = 68.dp),
      color = CadenceTheme.colors.divider.copy(alpha = 0.36f),
    )
  }
}
