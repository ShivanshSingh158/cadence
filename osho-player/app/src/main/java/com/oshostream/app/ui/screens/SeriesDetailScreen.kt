package com.oshostream.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.DownloadEntity
import com.oshostream.app.data.local.OshoGenreClassifier
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.SeriesPlaybackPrefsEntity
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.SeriesDetailResult
import com.oshostream.app.data.model.decodeHtmlEntities
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.ui.components.AnimatedEqualizerBars
import com.oshostream.app.ui.components.CadenceDetailTopBar
import com.oshostream.app.ui.components.CadenceFollowButton
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadencePrimaryButton
import com.oshostream.app.ui.components.CadenceSkeletonEditorialControlsAndList
import com.oshostream.app.ui.components.CadenceSkeletonHero
import com.oshostream.app.ui.components.DiscourseArtwork
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoAddToPlaylistSheet
import com.oshostream.app.ui.components.OshoBottomSheet
import com.oshostream.app.ui.components.OshoConfirmSheet
import com.oshostream.app.ui.components.OshoEmptyState
import com.oshostream.app.ui.components.OshoInlineSearchField
import com.oshostream.app.ui.components.OshoSectionHeader
import com.oshostream.app.ui.components.OshoSelectableChip
import com.oshostream.app.ui.components.OshoSeriesCoverCard
import com.oshostream.app.ui.components.OshoSheetOptionRow
import com.oshostream.app.ui.components.OshoSmartFrame
import com.oshostream.app.ui.components.OshoSwipeToQueueBox
import com.oshostream.app.ui.components.SkeletonHeroVariant
import com.oshostream.app.ui.components.oshoPressClickable
import com.oshostream.app.ui.components.oshoSwitchColors
import com.oshostream.app.ui.components.rememberDelayedSkeletonVisible
import com.oshostream.app.ui.design.CadenceIcons
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.theme.*
import com.oshostream.app.ui.util.DisplayMetaFormatter
import com.oshostream.app.ui.util.ThumbnailPrefetcher
import com.oshostream.app.ui.util.cleanEpisodeNotes
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatMediaDuration
import com.oshostream.app.ui.util.formatRemaining
import com.oshostream.app.ui.util.formatSmartEpisodeDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val COLLAPSE_WS_REGEX = Regex("\\s+")

private fun relatedSeriesSubtitle(series: DiscourseSeries): String {
  val creator =
    series.channelName?.trim()?.takeIf {
      it.isNotBlank() && !it.equals(series.title, ignoreCase = true)
    }
  val cleanLang =
    series.language
      .trim()
      .takeIf {
        it.isNotBlank() &&
          !it.equals("curated", ignoreCase = true) &&
          !it.equals("channel", ignoreCase = true)
      }
      ?.replaceFirstChar { it.uppercase() }
  val countLabel =
    if (series.episodeCount > 0) {
      "${series.episodeCount} ${if (series.sourceType == ContentSource.OSHO_WORLD) "talks" else "episodes"}"
    } else {
      cleanLang
        ?: if (series.sourceType == ContentSource.YOUTUBE_CHANNEL) "Channel" else "Audio Series"
    }
  return listOfNotNull(creator, countLabel.takeIf { it.isNotBlank() }).joinToString(" • ")
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SeriesDetailScreen(
  detail: SeriesDetailResult?,
  seedSeries: DiscourseSeries? = null,
  activeSeriesSlug: String = "",
  isLoading: Boolean,
  isSyncingDelta: Boolean = false,
  isLoadingMore: Boolean = false,
  channelSearchResults: List<DiscourseEpisode> = emptyList(),
  isSearchingChannel: Boolean = false,
  error: String?,
  currentEpisodeSlug: String?,
  isPlayingCurrent: Boolean = false,
  isSeriesSaved: Boolean,
  isChannelFollowed: Boolean = false,
  progressMap: Map<String, PlaybackProgressEntity>,
  downloadsMap: Map<String, DownloadEntity>,
  downloadProgressMap: Map<String, Float>,
  customPlaylists: List<CustomPlaylistEntity> = emptyList(),
  listenLaterSlugs: Set<String> = emptySet(),
  bookmarks: List<BookmarkEntity> = emptyList(),
  bottomBarClearance: Dp = 96.dp,
  seriesPrefs: SeriesPlaybackPrefsEntity? = null,
  relatedSeries: List<DiscourseSeries> = emptyList(),
  playbackTicks: StateFlow<PlaybackTickState> = remember { MutableStateFlow(PlaybackTickState()) },
  onBack: () -> Unit,
  onRetry: () -> Unit = {},
  onTogglePlayPause: () -> Unit = {},
  onPlayEpisode: (DiscourseEpisode, List<DiscourseEpisode>) -> Unit,
  onPlayEpisodeAtTimestamp: (DiscourseEpisode, List<DiscourseEpisode>, Long) -> Unit = { ep, q, _ ->
    onPlayEpisode(ep, q)
  },
  onPlayBookmark: (BookmarkEntity) -> Unit = {},
  onShufflePlay: (List<DiscourseEpisode>) -> Unit = {},
  onOpenSeriesPlaylist: (DiscourseSeries) -> Unit = {},
  onCreatorClick: (String) -> Unit = {},
  onToggleDownload: (DiscourseEpisode) -> Unit,
  onCancelDownload: (DiscourseEpisode) -> Unit = {},
  onLoadMoreEpisodes: () -> Unit = {},
  onLoadAllEpisodes: () -> Unit = {},
  onDownloadNextFive: (List<DiscourseEpisode>) -> Unit,
  onDownloadSelected: (List<DiscourseEpisode>) -> Unit = onDownloadNextFive,
  onAddEpisodesToPlaylist: (String, List<DiscourseEpisode>) -> Unit = { _, _ -> },
  onCreatePlaylistWithEpisodes: (String, DiscourseEpisode?) -> Unit = { _, _ -> },
  onUpdateSeriesPrefs: ((SeriesPlaybackPrefsEntity) -> SeriesPlaybackPrefsEntity) -> Unit = {},
  onMarkEpisodesPlayedBulk: (List<DiscourseEpisode>, Boolean) -> Unit = { _, _ -> },
  onToggleSaveSeries: (DiscourseSeries) -> Unit,
  onToggleFollowChannel: (String, String, String?) -> Unit = { _, _, _ -> },
  onPlayNextInQueue: (DiscourseEpisode) -> Unit,
  onToggleListenLater: (DiscourseEpisode) -> Unit = {},
  onMarkEpisodePlayed: (DiscourseEpisode, Boolean) -> Unit,
  onPrewarmEpisodes: (List<DiscourseEpisode>) -> Unit = {},
  onPrewarmEpisodePress: (DiscourseEpisode) -> Unit = {},
  onChannelSearchQuery: (String) -> Unit = {},
  onGenreTagClick: (String) -> Unit = {},
  onShareSeries: (DiscourseSeries) -> Unit = {},
  onShareEpisode: (DiscourseEpisode) -> Unit = {},
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val listState = rememberLazyListState()
  val scope = rememberCoroutineScope()
  var chapterFilter by remember { mutableStateOf("") }
  var inlineSearchExpanded by remember { mutableStateOf(false) }
  val inlineSearchFocus = remember { FocusRequester() }
  var expandAboutBio by remember { mutableStateOf(false) }
  var chapterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Unplayed, 2=Downloaded
  var sortOrder by remember { mutableStateOf(SeriesSortOrder.DEFAULT_ORDER) }
  var showSortSheet by remember { mutableStateOf(false) }
  var showDownloadSheet by remember { mutableStateOf(false) }
  var showJumpSheet by remember { mutableStateOf(false) }
  var showSeriesBookmarksSheet by remember { mutableStateOf(false) }
  var contextEpisode by remember { mutableStateOf<DiscourseEpisode?>(null) }
  var cancelDownloadCandidate by remember { mutableStateOf<DiscourseEpisode?>(null) }
  var removeDownloadCandidate by remember { mutableStateOf<DiscourseEpisode?>(null) }
  var removeBatchDownloadsCandidate by remember { mutableStateOf<List<DiscourseEpisode>?>(null) }
  var showOverflowMenu by remember { mutableStateOf(false) }
  var showSeriesPrefsSheet by remember { mutableStateOf(false) }
  var playlistTargetEpisodes by remember { mutableStateOf<List<DiscourseEpisode>?>(null) }
  var multiSelectMode by remember { mutableStateOf(false) }
  val selectedEpisodeSlugs = remember { mutableStateListOf<String>() }

  val seriesBookmarks =
    remember(bookmarks, detail?.series?.slug, detail?.episodes) {
      val sTitle = detail?.series?.title ?: return@remember emptyList()
      val epSlugs = detail?.episodes?.map { it.slug }?.toHashSet() ?: emptySet()
      bookmarks.filter {
        it.episodeSlug in epSlugs || it.seriesTitle.equals(sTitle, ignoreCase = true)
      }
    }
  BackHandler(enabled = multiSelectMode || inlineSearchExpanded || chapterFilter.isNotEmpty()) {
    when {
      multiSelectMode -> {
        multiSelectMode = false
        selectedEpisodeSlugs.clear()
      }
      else -> {
        inlineSearchExpanded = false
        chapterFilter = ""
      }
    }
  }

  val q = chapterFilter.trim().lowercase()
  LaunchedEffect(chapterFilter, detail?.series?.slug) { onChannelSearchQuery(chapterFilter) }
  val completedSlugs = remember(progressMap) { progressMap.filterValues { it.isCompleted }.keys }
  val downloadedSlugs = remember(downloadsMap) { downloadsMap.keys }
  val episodeProgressKey: Any =
    when {
      chapterMode == 1 -> completedSlugs
      sortOrder == SeriesSortOrder.IN_PROGRESS_FIRST -> progressMap
      else -> Unit
    }
  val episodeDownloadsKey: Any = if (chapterMode == 2) downloadedSlugs else Unit
  val initialDisplayed = remember(detail?.series?.slug) { detail?.episodes.orEmpty() }
  val displayedEpisodes by
    produceState(
      initialValue = initialDisplayed,
      detail?.episodes,
      channelSearchResults,
      chapterMode,
      q,
      sortOrder,
      episodeProgressKey,
      episodeDownloadsKey,
    ) {
      val base = detail?.episodes.orEmpty()
      val raw =
        if (q.length >= 2 && channelSearchResults.isNotEmpty()) {
          val seen = base.map { it.slug }.toHashSet()
          base + channelSearchResults.filter { seen.add(it.slug) }
        } else {
          base
        }
      if (raw.isEmpty()) {
        value = emptyList()
        return@produceState
      }
      value =
        if (
          chapterMode == 0 &&
            q.isBlank() &&
            sortOrder == SeriesSortOrder.DEFAULT_ORDER &&
            raw.size <= 30
        ) {
          raw.distinctBy { it.slug }
        } else {
          withContext(Dispatchers.Default) {
            filterAndSortEpisodes(
              episodes = raw,
              chapterMode = chapterMode,
              query = q,
              sortOrder = sortOrder,
              progressMap = progressMap,
              downloadsMap = downloadsMap,
            )
          }
        }
    }
  val isSequentialSort =
    sortOrder == SeriesSortOrder.DEFAULT_ORDER || sortOrder == SeriesSortOrder.REVERSE_ORDER
  val playQueueTarget =
    remember(displayedEpisodes, detail?.episodes) {
      displayedEpisodes.ifEmpty { detail?.episodes.orEmpty() }
    }
  val windowMetrics = rememberCadenceWindowMetrics()
  val headerItemOffset = if (windowMetrics.useTwoPane) 1 else 3
  val currentItemIdx =
    remember(displayedEpisodes, currentEpisodeSlug) {
      displayedEpisodes.indexOfFirst { it.slug == currentEpisodeSlug }
    }
  val downloadedInSeries =
    remember(detail?.episodes, downloadedSlugs) {
      detail?.episodes.orEmpty().count { it.slug in downloadedSlugs }
    }
  LaunchedEffect(downloadedInSeries) {
    if (downloadedInSeries == 0 && chapterMode == 2) {
      chapterMode = 0
    }
  }

  val isSequentialSeries =
    detail?.series?.let {
      it.sourceType != ContentSource.YOUTUBE_CHANNEL &&
        it.sourceType != ContentSource.YOUTUBE_PLAYLIST
    } ?: true

  val paletteColors = com.oshostream.app.ui.theme.DefaultArtworkGradient
  val headerTop = paletteColors[0]

  var heroHeightPx by remember { mutableIntStateOf(0) }
  val density = LocalDensity.current
  val topBarClearancePx = with(density) { 88.dp.toPx() }.toInt()
  val isScrolledPastHero by remember {
    derivedStateOf {
      listState.firstVisibleItemIndex >= 1 ||
        (heroHeightPx > 0 &&
          listState.firstVisibleItemScrollOffset >=
            (heroHeightPx - topBarClearancePx).coerceAtLeast(120))
    }
  }
  val topBarColor by
    animateColorAsState(
      targetValue = if (isScrolledPastHero) lerp(BgBlack, headerTop, 0.35f) else Color.Transparent,
      animationSpec = tween(200),
      label = "topbar_bg",
    )

  // Auto-scrape remaining pages of YouTube channel / playlist as user scrolls near bottom
  LaunchedEffect(
    listState,
    detail?.episodes?.size,
    detail?.hasMoreEpisodes,
    isLoadingMore,
    chapterFilter,
    chapterMode,
  ) {
    snapshotFlow {
        val info = listState.layoutInfo
        val total = info.totalItemsCount
        val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
        lastVisible to total
      }
      .collect { (lastVisible, total) ->
        if (
          detail != null &&
            detail.hasMoreEpisodes &&
            !isLoadingMore &&
            total > 0 &&
            lastVisible >= total - 7
        ) {
          onLoadMoreEpisodes()
        }
      }
  }

  Box(
    modifier = Modifier.fillMaxSize().background(BgBlack),
    contentAlignment = Alignment.TopCenter,
  ) {
    Box(modifier = Modifier.cadenceBoundedWidth(windowMetrics.contentMaxWidth).fillMaxHeight()) {
      if (isLoading) {
        if (seedSeries != null) {
          val seedIsChannel = seedSeries.sourceType == ContentSource.YOUTUBE_CHANNEL
          val seedIsYouTubeCollection =
            seedIsChannel ||
              seedSeries.sourceType == ContentSource.YOUTUBE_PLAYLIST ||
              seedSeries.sourceType == ContentSource.YOUTUBE_VIDEO ||
              seedSeries.slug.startsWith("yt") ||
              seedSeries.slug.startsWith("rss:")
          val seedIsBook =
            seedSeries.sourceType == ContentSource.YOUTUBE_VIDEO ||
              seedSeries.slug.startsWith("yts:")
          val seedPalette = com.oshostream.app.ui.theme.DefaultArtworkGradient
          Column(modifier = Modifier.fillMaxSize()) {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .background(
                    Brush.verticalGradient(
                      listOf(
                        seedPalette[0].copy(alpha = 0.85f),
                        seedPalette[0].copy(alpha = 0.34f),
                        BgBlack,
                      )
                    )
                  )
                  .statusBarsPadding()
                  .padding(top = 60.dp, start = 16.dp, end = 16.dp, bottom = 14.dp)
            ) {
              val artCorner =
                when {
                  seedIsChannel -> 999
                  seedIsYouTubeCollection -> 10
                  else -> 14
                }
              val artShape =
                when {
                  seedIsChannel -> CircleShape
                  seedIsYouTubeCollection -> RoundedCornerShape(10.dp)
                  else -> RoundedCornerShape(14.dp)
                }
              val artModifier =
                if (seedIsYouTubeCollection && !seedIsChannel) {
                  Modifier.size(width = 100.dp, height = 58.dp)
                } else {
                  Modifier.size(72.dp)
                }
              val cleanSeedTitle = DisplayMetaFormatter.sanitizeTitle(seedSeries.title)
              val seedCreator =
                seedSeries.channelName?.takeIf {
                  it.isNotBlank() && !it.equals(seedSeries.title, ignoreCase = true)
                }
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    artModifier
                      .clip(artShape)
                      .border(0.8.dp, OshoColors.DividerHairline, artShape)
                ) {
                  DiscourseArtwork(
                    imageUrl = seedSeries.imageUrl,
                    sourceType = seedSeries.sourceType,
                    fallbackTitle = cleanSeedTitle,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = artCorner,
                  )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = cleanSeedTitle,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 24.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text =
                      when {
                        seedIsChannel -> seedCreator ?: "Loading episodes..."
                        seedIsBook -> "Audiobook  ·  Loading chapters..."
                        else ->
                          "${seedSeries.language.replaceFirstChar { it.uppercase() }}  ·  Loading episodes..."
                      },
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                  color = Color.White.copy(alpha = 0.08f),
                  shape = CircleShape,
                  border = androidx.compose.foundation.BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                  modifier = Modifier.size(width = 76.dp, height = 34.dp),
                ) {}
              }
            }
            if (rememberDelayedSkeletonVisible(pending = true)) {
              com.oshostream.app.ui.components.ProvideSkeletonShimmerClock {
                CadenceSkeletonEditorialControlsAndList(
                  isChannel = seedIsChannel,
                  useEpisodeCards = seedIsYouTubeCollection,
                  includeCtaRow = true,
                  rowCount = 4,
                )
              }
            }
          }
        } else {
          val skeletonIsChannel = activeSeriesSlug.startsWith("ytch:")
          val skeletonUsesEpisodeCards =
            skeletonIsChannel ||
              activeSeriesSlug.startsWith("yt") ||
              activeSeriesSlug.startsWith("rss:")
          if (rememberDelayedSkeletonVisible(pending = true)) {
            CadenceSkeletonHero(
              variant =
                if (skeletonIsChannel) SkeletonHeroVariant.CHANNEL else SkeletonHeroVariant.SERIES,
              useEpisodeCards = skeletonUsesEpisodeCards,
              modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = 54.dp),
            )
          }
        }
      } else if (error != null) {
        val isNetworkErr =
          error.contains("resolve host", ignoreCase = true) ||
            error.contains("Unable to resolve", ignoreCase = true) ||
            error.contains("timeout", ignoreCase = true) ||
            error.contains("Failed to connect", ignoreCase = true) ||
            error.contains("Network", ignoreCase = true)
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          Surface(
            color = OshoColors.SurfaceCardL1,
            shape = RoundedCornerShape(OshoRadius.Hero),
            border = androidx.compose.foundation.BorderStroke(0.7.dp, OshoColors.DividerHairline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = null,
                tint = OshoColors.AccentGlow,
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = if (isNetworkErr) "Connection Unavailable" else "Could Not Load Content",
                color = OshoColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
              )
              Text(
                text =
                  if (isNetworkErr) {
                    "Check your Wi-Fi or mobile internet connection and tap Retry."
                  } else error,
                color = OshoColors.TextSecondary,
                fontSize = 13.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp,
              )
              Spacer(modifier = Modifier.height(4.dp))
              OshoActionPill(label = "Retry", icon = Icons.Default.Refresh, onClick = onRetry)
            }
          }
        }
      } else if (detail != null) {
        val isYt = detail.series.sourceType != ContentSource.OSHO_WORLD
        val isChannel = detail.series.sourceType == ContentSource.YOUTUBE_CHANNEL
        val isBook =
          detail.series.sourceType == ContentSource.YOUTUBE_VIDEO ||
            detail.series.slug.startsWith("yts:")
        val resumeCandidate =
          detail.episodes.firstOrNull { ep ->
            val p = progressMap[ep.slug]
            p != null && !p.isCompleted && p.positionMs > 0
          } ?: detail.episodes.firstOrNull()

        val primaryTabLabel =
          when {
            isChannel || detail.series.sourceType == ContentSource.YOUTUBE_PLAYLIST -> "Episodes"
            else -> "Chapters"
          }
        val hasMeaningfulAbout =
          remember(
            detail.description,
            detail.channelHandle,
            detail.subscriberCount,
            isChannel,
            isYt,
          ) {
            detail.description.isNotBlank() ||
              !detail.channelHandle.isNullOrBlank() ||
              detail.subscriberCount > 0L ||
              !isYt
          }
        val hasShowsPlaylists = detail.relatedPlaylists.isNotEmpty()
        val hasCommunityUpdates = detail.communityPosts.isNotEmpty()
        val hasSimilarCreators = relatedSeries.isNotEmpty() || detail.featuredChannels.isNotEmpty()
        val dynamicTabs =
          remember(
            primaryTabLabel,
            hasShowsPlaylists,
            hasCommunityUpdates,
            hasMeaningfulAbout,
            hasSimilarCreators,
          ) {
            buildList {
              add(primaryTabLabel)
              if (hasShowsPlaylists) add("Shows")
              if (hasCommunityUpdates) add("Updates")
              if (hasMeaningfulAbout) add("About")
              if (hasSimilarCreators) add("Similar")
            }
          }

        val effectiveResume =
          remember(playQueueTarget, progressMap) {
            playQueueTarget.firstOrNull { ep ->
              val p = progressMap[ep.slug]
              p != null && !p.isCompleted && p.positionMs > 0
            } ?: playQueueTarget.firstOrNull()
          }
        val isResumeActive =
          remember(effectiveResume, progressMap) {
            effectiveResume?.let { ep ->
              val p = progressMap[ep.slug]
              p != null && !p.isCompleted && p.positionMs > 0
            } == true
          }
        val showJumpControl =
          selectedTab == 0 &&
            chapterMode == 0 &&
            q.isBlank() &&
            isSequentialSort &&
            displayedEpisodes.size >= 40

        val completedInSeries =
          remember(detail.episodes, completedSlugs) {
            detail.episodes.count { it.slug in completedSlugs }
          }
        val isPlayingInThisSeries =
          remember(detail.episodes, currentEpisodeSlug) {
            currentEpisodeSlug != null && detail.episodes.any { it.slug == currentEpisodeSlug }
          }
        val stickyTopInsetPx =
          with(density) { (if (windowMetrics.useTwoPane) 12.dp else 132.dp).roundToPx() }
        val floatingPillBottomInset = LocalBottomDockInset.current + 10.dp
        val floatingPillBottomInsetPx = with(density) { floatingPillBottomInset.roundToPx() }
        val jumpToPlayingOffsetPx =
          with(density) { (if (windowMetrics.useTwoPane) 16.dp else 140.dp).roundToPx() }

        val playingPillState by
          remember(
            displayedEpisodes,
            currentEpisodeSlug,
            selectedTab,
            headerItemOffset,
            stickyTopInsetPx,
            floatingPillBottomInsetPx,
          ) {
            derivedStateOf {
              if (selectedTab != 0 || currentItemIdx < 0) {
                false to false
              } else {
                val targetListIdx = currentItemIdx + headerItemOffset
                val info = listState.layoutInfo
                if (info.visibleItemsInfo.isEmpty()) {
                  false to false
                } else {
                  val visibleTop = info.viewportStartOffset + stickyTopInsetPx
                  val visibleBottom =
                    (info.viewportEndOffset - floatingPillBottomInsetPx).coerceAtLeast(
                      visibleTop + 1
                    )
                  val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == targetListIdx }
                  if (itemInfo != null && itemInfo.size > 0) {
                    val itemTop = itemInfo.offset
                    val itemBottom = itemInfo.offset + itemInfo.size
                    val overlap =
                      (minOf(itemBottom, visibleBottom) - maxOf(itemTop, visibleTop)).coerceAtLeast(
                        0
                      )
                    val isMeaningfullyVisible = overlap >= (itemInfo.size * 0.35f).toInt()
                    if (isMeaningfullyVisible) {
                      false to false
                    } else {
                      val isAbove = itemTop < visibleTop
                      true to isAbove
                    }
                  } else {
                    val firstVisIdx = info.visibleItemsInfo.first().index
                    val isAbove = targetListIdx < firstVisIdx
                    true to isAbove
                  }
                }
              }
            }
          }
        val showJumpToPlaying = playingPillState.first
        val playingDirectionIsUp = playingPillState.second
        val showBackToTop by
          remember(selectedTab, headerItemOffset) {
            derivedStateOf {
              selectedTab == 0 && listState.firstVisibleItemIndex >= (headerItemOffset + 3)
            }
          }

        val detailCtx = LocalContext.current
        LaunchedEffect(displayedEpisodes.size, detail.series.imageUrl) {
          val urls = buildList {
            add(detail.series.imageUrl)
            displayedEpisodes.take(18).forEach { add(it.imageUrl) }
          }
          ThumbnailPrefetcher.prefetch(detailCtx, urls, targetSizePx = 280, maxCount = 20)
        }
        LaunchedEffect(
          listState.isScrollInProgress,
          selectedTab,
          displayedEpisodes.size,
          headerItemOffset,
        ) {
          if (selectedTab == 0 && !listState.isScrollInProgress && displayedEpisodes.isNotEmpty()) {
            val lastVisIdx =
              (listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) - headerItemOffset
            val lookaheadUrls =
              displayedEpisodes.drop((lastVisIdx + 1).coerceAtLeast(0)).take(14).map { it.imageUrl }
            ThumbnailPrefetcher.prefetch(
              detailCtx,
              lookaheadUrls,
              targetSizePx = 180,
              maxCount = 14,
            )
            kotlinx.coroutines.delay(350L)
            val visibleEps =
              listState.layoutInfo.visibleItemsInfo
                .mapNotNull { info ->
                  val epIdx = info.index - headerItemOffset
                  displayedEpisodes.getOrNull(epIdx)
                }
                .take(3)
            if (visibleEps.isNotEmpty()) {
              onPrewarmEpisodes(visibleEps)
            }
          }
        }
        val seriesSearchHint =
          when {
            isChannel -> "Find in this channel"
            isBook -> "Find chapter or edition"
            else -> "Find in this series"
          }
        val seriesTopicChips =
          remember(detail.series.slug, detail.series.tags, detail.series.subGenres) {
            (detail.series.subGenres.mapNotNull {
                OshoGenreTaxonomy.shortLabelForGenreId(it).takeIf { l -> l.isNotBlank() }
              } + detail.series.tags.take(6))
              .distinct()
              .take(6)
          }
        val seriesInlineSearchPanel: @Composable () -> Unit = {
          AnimatedVisibility(
            visible = inlineSearchExpanded,
            enter =
              expandVertically(OshoMotion.LayoutSizeSpring) +
                fadeIn(tween(220, easing = OshoMotion.CrispEase)),
            exit = shrinkVertically(tween(200, easing = OshoMotion.ExitEase)) + fadeOut(tween(160)),
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              OshoInlineSearchField(
                value = chapterFilter,
                onValueChange = { chapterFilter = it },
                placeholder = seriesSearchHint,
                containerColor = OshoColors.SurfaceControlTint,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              )
              if (seriesTopicChips.isNotEmpty()) {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .horizontalScroll(rememberScrollState())
                      .padding(horizontal = 16.dp, vertical = 2.dp),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  seriesTopicChips.forEach { topic ->
                    val activeChip = chapterFilter.equals(topic, ignoreCase = true)
                    Surface(
                      color =
                        if (activeChip) OshoColors.AccentPrimary else OshoColors.SurfaceControlTint,
                      shape = CircleShape,
                      modifier =
                        Modifier.clip(CircleShape).clickable {
                          chapterFilter = if (activeChip) "" else topic
                        },
                    ) {
                      Text(
                        text = topic,
                        color =
                          if (activeChip) OshoColors.OnPrimaryTeal else OshoColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (activeChip) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        val seriesHeroBlock: @Composable (Boolean) -> Unit = { includeStatusPad ->
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .onGloballyPositioned { heroHeightPx = it.size.height }
                .let { m ->
                  if (windowMetrics.useTwoPane) {
                    m
                  } else {
                    m.background(
                      Brush.verticalGradient(
                        0.0f to lerp(OshoColors.SurfaceCardL1, headerTop, 0.30f),
                        0.62f to OshoColors.SurfaceCardL1.copy(alpha = 0.48f),
                        1.0f to BgBlack,
                      )
                    )
                  }
                }
                .then(
                  if (includeStatusPad) {
                    Modifier.statusBarsPadding()
                      .padding(top = 60.dp, start = 16.dp, end = 16.dp, bottom = 12.dp)
                  } else {
                    Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp, bottom = 12.dp)
                  }
                ),
            horizontalAlignment = Alignment.Start,
          ) {
            val isPlaylist =
              !isChannel &&
                (detail.series.sourceType == ContentSource.YOUTUBE_PLAYLIST ||
                  detail.series.slug.startsWith("ytp:"))
            val isWideYt =
              !isChannel &&
                (isPlaylist ||
                  detail.series.sourceType == ContentSource.YOUTUBE_VIDEO ||
                  detail.series.slug.startsWith("ytv:"))
            val artShape = if (isChannel) CircleShape else RoundedCornerShape(12.dp)
            val artCorner = if (isChannel) 999 else 12
            val heroArtMod =
              when {
                isWideYt -> Modifier.size(width = 112.dp, height = 63.dp)
                isChannel -> Modifier.size(if (windowMetrics.isTablet) 76.dp else 64.dp)
                else -> Modifier.size(if (windowMetrics.isTablet) 84.dp else 72.dp)
              }
            val heroHeaderFollowed = if (isChannel) isChannelFollowed else isSeriesSaved
            val onHeroFollowClick: () -> Unit = {
              if (isChannel) {
                val chId = detail.series.channelId ?: detail.series.slug.removePrefix("ytch:")
                onToggleFollowChannel(chId, detail.series.title, detail.series.imageUrl)
              } else {
                onToggleSaveSeries(detail.series)
              }
            }
            val trueCatalogCount =
              maxOf(
                detail.series.totalCatalogCount,
                detail.series.episodeCount,
                detail.episodes.size,
              )

            @Composable
            fun HeroInlineFollowPill(followed: Boolean, onClick: () -> Unit) {
              Surface(
                color =
                  if (followed) OshoColors.AccentGlowSoft
                  else Color.White,
                shape = CircleShape,
                border =
                  if (followed) {
                    androidx.compose.foundation.BorderStroke(
                      0.8.dp,
                      OshoColors.AccentPrimary.copy(alpha = 0.45f),
                    )
                  } else null,
                modifier =
                  Modifier.defaultMinSize(minHeight = 34.dp)
                    .clip(CircleShape)
                    .oshoPressClickable(pressedScale = 0.94f, hapticOnTap = true, onClick = onClick),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  if (followed) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = null,
                      tint = OshoColors.AccentGlow,
                      modifier = Modifier.size(14.dp),
                    )
                    Text(
                      text = "Following",
                      color = OshoColors.AccentGlow,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                    )
                    Box(
                      modifier =
                        Modifier.size(6.dp)
                          .clip(CircleShape)
                          .background(OshoColors.AccentPrimary)
                    )
                  } else {
                    Text(
                      text = "Follow",
                      color = BgBlack,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                    )
                  }
                }
              }
            }

            // Row 1: Identity Lockup — vertical editorial stack on two-pane tablets so long
            // channel/series names never break mid-word; compact inline lockup on phones.
            val cleanTitleText = DisplayMetaFormatter.sanitizeTitle(detail.series.title)
            val handleCleanText = detail.channelHandle?.takeIf { it.startsWith("@") }
            val subShortText =
              formatSubscriberCountText(detail.subscriberCount)
                .removeSuffix(" subscribers")
                .takeIf { it.isNotBlank() }
            val countLabelText = "$trueCatalogCount videos"
            val channelMetaText =
              listOfNotNull(handleCleanText, subShortText, countLabelText).joinToString("  ·  ")
            if (windowMetrics.useTwoPane) {
              Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.Start,
              ) {
                if (isPlaylist) {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(artShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), artShape)
                        .background(OshoColors.SurfaceCardL1)
                  ) {
                    AsyncImage(
                      model = detail.series.imageUrl,
                      contentDescription = detail.series.title,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                    Text(
                      text = trueCatalogCount.toString(),
                      color = Color.White,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      style = OshoTypography.tabular,
                      modifier =
                        Modifier.align(Alignment.BottomEnd)
                          .padding(8.dp)
                          .clip(RoundedCornerShape(6.dp))
                          .background(Color.Black.copy(alpha = 0.82f))
                          .padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                  }
                } else {
                  Box(
                    modifier =
                      Modifier.size(if (isChannel) 92.dp else 108.dp)
                        .clip(artShape)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), artShape)
                        .background(OshoColors.SurfaceCardL1)
                  ) {
                    DiscourseArtwork(
                      imageUrl = detail.series.imageUrl,
                      sourceType = detail.series.sourceType,
                      fallbackTitle = detail.series.title,
                      modifier = Modifier.fillMaxSize(),
                      cornerRadius = artCorner,
                    )
                  }
                }
                Text(
                  text = cleanTitleText,
                  color = Color.White,
                  fontSize = 23.sp,
                  fontWeight = FontWeight.Bold,
                  lineHeight = 28.sp,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text =
                    if (isChannel) channelMetaText
                    else
                      when {
                        isPlaylist -> "$trueCatalogCount videos  ·  Playlist series"
                        detail.series.slug.startsWith("yts:") -> "Audiobook Editions"
                        isBook -> "Audiobook"
                        else ->
                          "${detail.series.language.lowercase().replaceFirstChar { it.uppercase() }}  ·  $trueCatalogCount talks"
                      },
                  color = OshoColors.TextSecondary,
                  fontSize = 12.5.sp,
                  style = OshoTypography.tabular,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                HeroInlineFollowPill(followed = heroHeaderFollowed, onClick = onHeroFollowClick)
                if (isSyncingDelta || isSearchingChannel) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 2.dp),
                  ) {
                    CircularProgressIndicator(
                      color = OshoColors.AccentGlow,
                      strokeWidth = 1.6.dp,
                      modifier = Modifier.size(12.dp),
                    )
                    Text(
                      text = if (isSearchingChannel) "Searching episodes…" else "Syncing latest…",
                      color = OshoColors.TextSecondary,
                      fontSize = 11.5.sp,
                    )
                  }
                }
              }
            } else Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              if (isPlaylist) {
                Column(
                  modifier = Modifier.width(114.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth(0.76f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                  )
                  Spacer(modifier = Modifier.height(1.5.dp))
                  Box(
                    modifier =
                      Modifier.fillMaxWidth(0.88f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(Color.White.copy(alpha = 0.24f))
                  )
                  Spacer(modifier = Modifier.height(1.5.dp))
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(artShape)
                        .border(0.8.dp, Color.White.copy(alpha = 0.15f), artShape)
                        .background(OshoColors.SurfaceCardL1)
                  ) {
                    AsyncImage(
                      model = detail.series.imageUrl,
                      contentDescription = detail.series.title,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                    Row(
                      modifier =
                        Modifier.align(Alignment.BottomEnd)
                          .padding(4.dp)
                          .clip(RoundedCornerShape(5.dp))
                          .background(Color.Black.copy(alpha = 0.85f))
                          .padding(horizontal = 5.dp, vertical = 2.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      Text(
                        text = trueCatalogCount.toString(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        style = OshoTypography.tabular,
                      )
                    }
                  }
                }
              } else {
                Box(
                  modifier =
                    heroArtMod
                      .clip(artShape)
                      .border(1.dp, Color.White.copy(alpha = 0.18f), artShape)
                      .background(OshoColors.SurfaceCardL1)
                ) {
                  DiscourseArtwork(
                    imageUrl = detail.series.imageUrl,
                    sourceType = detail.series.sourceType,
                    fallbackTitle = detail.series.title,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = artCorner,
                  )
                }
              }

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                val cleanTitle = DisplayMetaFormatter.sanitizeTitle(detail.series.title)
                val creatorLabel =
                  if (isYt) {
                    detail.series.channelName?.trim().orEmpty()
                  } else "${detail.series.language.replaceFirstChar { it.uppercase() }} Discourse"
                val hasRealCreator =
                  creatorLabel.isNotBlank() &&
                    !creatorLabel.equals("Series", ignoreCase = true) &&
                    !creatorLabel.equals("Podcast & Series", ignoreCase = true) &&
                    !creatorLabel.equals("Podcast & Spoken Audio", ignoreCase = true) &&
                    !creatorLabel.equals(detail.series.title, ignoreCase = true) &&
                    !creatorLabel.equals(cleanTitle, ignoreCase = true)

                if (isChannel) {
                  Text(
                    text = cleanTitle,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 23.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val handleClean = detail.channelHandle?.takeIf { it.startsWith("@") }
                  val subShort =
                    formatSubscriberCountText(detail.subscriberCount)
                      .removeSuffix(" subscribers")
                      .takeIf { it.isNotBlank() }
                  val countLabel = "$trueCatalogCount videos"
                  val metaLine =
                    listOfNotNull(handleClean, subShort, countLabel).joinToString("  ·  ")
                  Text(
                    text = metaLine,
                    color = OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    style = OshoTypography.tabular,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                } else {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = cleanTitle,
                      color = Color.White,
                      fontSize = 18.5.sp,
                      fontWeight = FontWeight.Bold,
                      lineHeight = 22.sp,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    HeroInlineFollowPill(followed = heroHeaderFollowed, onClick = onHeroFollowClick)
                  }
                  if (hasRealCreator) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(2.dp),
                      modifier =
                        Modifier.clip(RoundedCornerShape(6.dp))
                          .clickable { onCreatorClick(creatorLabel) }
                          .padding(vertical = 1.dp),
                    ) {
                      Text(
                        text = creatorLabel,
                        color = OshoColors.IceCyanTint,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                      )
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = OshoColors.IceCyanTint,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                  val typeLabel =
                    when {
                      isPlaylist -> "$trueCatalogCount videos  ·  Playlist series"
                      detail.series.slug.startsWith("yts:") -> "Audiobook Editions"
                      isBook -> "Audiobook"
                      else ->
                        "${detail.series.language.lowercase().replaceFirstChar { it.uppercase() }}  ·  $trueCatalogCount talks"
                    }
                  Text(
                    text = typeLabel,
                    color = OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    style = OshoTypography.tabular,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              if (isChannel) {
                HeroInlineFollowPill(followed = heroHeaderFollowed, onClick = onHeroFollowClick)
              }
            }

            // Optional Genre / Format Chips for Book / Discourse Series
            val heroGenres =
              remember(
                detail.series.slug,
                detail.series.primaryGenreId,
                detail.series.subGenres,
                detail.description,
              ) {
                val existing =
                  (listOf(detail.series.primaryGenreId) + detail.series.subGenres)
                    .filter { it.isNotBlank() }
                    .distinct()
                existing
                  .ifEmpty {
                    val res =
                      OshoGenreClassifier.classify(
                        title = detail.series.title,
                        description = detail.description,
                        tags = detail.series.tags,
                        isOshoSource =
                          detail.series.sourceType == ContentSource.OSHO_WORLD &&
                            !detail.series.slug.startsWith("yt"),
                      )
                    (listOf(res.primaryL2Id) + res.orderedSubGenres).distinct().take(3)
                  }
                  .take(3)
              }
            if (
              !isChannel &&
                !isPlaylist &&
                (heroGenres.isNotEmpty() || detail.series.spokenFormat.isNotBlank())
            ) {
              Spacer(modifier = Modifier.height(8.dp))
              Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                heroGenres.forEach { gId ->
                  val gLabel = OshoGenreTaxonomy.shortLabelForGenreId(gId)
                  if (gLabel.isNotBlank()) {
                    Surface(
                      color = OshoColors.SurfaceCardL1,
                      shape = CircleShape,
                      border =
                        androidx.compose.foundation.BorderStroke(
                          0.7.dp,
                          OshoColors.DividerHairline,
                        ),
                      modifier = Modifier.clip(CircleShape).clickable { onGenreTagClick(gId) },
                    ) {
                      Text(
                        text = gLabel,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      )
                    }
                  }
                }
                if (detail.series.spokenFormat.isNotBlank()) {
                  Surface(color = OshoColors.SurfaceElevatedL2, shape = CircleShape) {
                    Text(
                      text = detail.series.spokenFormat,
                      color = OshoColors.TextSecondary,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Medium,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Row 2: Mini Resume / Up-Next Dock Card (Compact Play circle + Episode Title + Progress + Quiet Shuffle)
            val heroTargetEp =
              remember(
                detail.episodes,
                currentEpisodeSlug,
                effectiveResume,
                isPlayingInThisSeries,
              ) {
                if (isPlayingInThisSeries && currentEpisodeSlug != null) {
                  detail.episodes.firstOrNull { it.slug == currentEpisodeSlug } ?: effectiveResume
                } else {
                  effectiveResume
                }
              }
            if (heroTargetEp != null) {
              val heroIsPlayingThis = isPlayingInThisSeries && isPlayingCurrent
              val heroProg = progressMap[heroTargetEp.slug]
              val progFrac =
                if (
                  heroProg != null &&
                    !heroProg.isCompleted &&
                    heroProg.durationMs > 0L &&
                    heroProg.positionMs > 0L
                ) {
                  (heroProg.positionMs.toFloat() / heroProg.durationMs.toFloat()).coerceIn(0.04f, 1f)
                } else null
              val rightTimeText =
                if (
                  heroProg != null &&
                    !heroProg.isCompleted &&
                    heroProg.durationMs > heroProg.positionMs
                ) {
                  formatRemaining(heroProg.positionMs, heroProg.durationMs)
                } else {
                  formatMediaDuration(heroTargetEp.durationText, heroTargetEp.durationMs)
                }
              val dockStatusTag =
                when {
                  heroIsPlayingThis -> {
                    val idxTag =
                      heroTargetEp.index.takeIf { it > 0 }?.let { " · PT. %02d".format(it) } ?: ""
                    "PLAYING$idxTag"
                  }
                  isPlayingInThisSeries || isResumeActive -> {
                    val idxTag =
                      heroTargetEp.index.takeIf { it > 0 }?.let { " · PT. %02d".format(it) } ?: ""
                    "RESUME$idxTag"
                  }
                  isChannel || !isSequentialSeries -> "LATEST"
                  else -> {
                    val firstIdx =
                      heroTargetEp.index.takeIf { it > 0 }?.let { " · PT. %02d".format(it) }
                        ?: " · PT. 01"
                    "UP NEXT$firstIdx"
                  }
                }

              Surface(
                color = Color.White.copy(alpha = 0.045f),
                shape = RoundedCornerShape(16.dp),
                border =
                  androidx.compose.foundation.BorderStroke(
                    0.75.dp,
                    Color.White.copy(alpha = 0.09f),
                  ),
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .oshoPressClickable(pressedScale = 0.985f, hapticOnTap = true) {
                      if (isPlayingInThisSeries) onTogglePlayPause()
                      else
                        onPlayEpisode(
                          heroTargetEp,
                          if (isChannel) listOf(heroTargetEp) else playQueueTarget,
                        )
                    },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier =
                      Modifier.size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector =
                        if (heroIsPlayingThis) Icons.Default.Pause else Icons.Default.PlayArrow,
                      contentDescription = dockStatusTag,
                      tint = BgBlack,
                      modifier = Modifier.size(19.dp),
                    )
                  }
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = dockStatusTag,
                        color = OshoColors.AccentGlow,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                      )
                      if (rightTimeText.isNotBlank()) {
                        Text(
                          text = rightTimeText,
                          color = OshoColors.TextSecondary,
                          fontSize = 11.sp,
                          style = OshoTypography.tabular,
                          maxLines = 1,
                        )
                      }
                    }
                    Text(
                      text = DisplayMetaFormatter.sanitizeTitle(heroTargetEp.title),
                      color = Color.White,
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.Medium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (progFrac != null) {
                      Box(
                        modifier =
                          Modifier.fillMaxWidth()
                            .padding(top = 1.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                      ) {
                        Box(
                          modifier =
                            Modifier.fillMaxWidth(progFrac)
                              .fillMaxHeight()
                              .background(OshoColors.AccentPrimary)
                        )
                      }
                    }
                  }
                  if (playQueueTarget.size > 1) {
                    Box(
                      modifier =
                        Modifier.size(32.dp)
                          .clip(CircleShape)
                          .background(Color.White.copy(alpha = 0.06f))
                          .oshoPressClickable(pressedScale = 0.90f, hapticOnTap = true) {
                            onShufflePlay(playQueueTarget)
                          },
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle play",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        Row(modifier = Modifier.fillMaxSize()) {
          if (windowMetrics.useTwoPane) {
            Column(
              modifier =
                Modifier.width(348.dp)
                  .fillMaxHeight()
                  .background(
                    Brush.verticalGradient(
                      0.0f to lerp(OshoColors.SurfaceCardL1, headerTop, 0.28f),
                      0.45f to OshoColors.SurfaceCardL1.copy(alpha = 0.32f),
                      0.82f to BgBlack,
                      1.0f to BgBlack,
                    )
                  )
                  .verticalScroll(rememberScrollState())
                  .padding(horizontal = 8.dp)
                  .padding(bottom = LocalBottomDockInset.current + 28.dp)
            ) {
              CadenceDetailTopBar(
                title = detail.series.title,
                showCollapsedTitle = false,
                onBack = onBack,
                onSearchClick = {
                  inlineSearchExpanded = !inlineSearchExpanded
                  if (!inlineSearchExpanded) chapterFilter = ""
                },
                searchExpanded = inlineSearchExpanded,
                moreExpanded = showOverflowMenu,
                onMoreClick = { showOverflowMenu = true },
              )
              seriesInlineSearchPanel()
              seriesHeroBlock(false)

              val leftBio = remember(detail.description) { detail.description.trim() }
              if (leftBio.isNotBlank()) {
                Column(
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 10.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 0.6.dp)
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = "About",
                    color = Color.White.copy(alpha = 0.90f),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Text(
                    text = leftBio,
                    color = OshoColors.TextSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                  )
                  val aboutTabIdx = dynamicTabs.indexOf("About")
                  if (aboutTabIdx >= 0) {
                    Text(
                      text = "Read full bio →",
                      color = OshoColors.AccentGlow,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Medium,
                      modifier =
                        Modifier.padding(top = 2.dp)
                          .clip(RoundedCornerShape(6.dp))
                          .clickable { selectedTab = aboutTabIdx }
                          .padding(vertical = 2.dp),
                    )
                  }
                }
              }

              if (detail.relatedPlaylists.isNotEmpty()) {
                Column(
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 16.dp, vertical = 8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  HorizontalDivider(color = Color.White.copy(alpha = 0.07f), thickness = 0.6.dp)
                  Spacer(modifier = Modifier.height(2.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Shows & Playlists",
                      color = Color.White.copy(alpha = 0.90f),
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.SemiBold,
                    )
                    val showsIdx = dynamicTabs.indexOf("Shows")
                    if (showsIdx >= 0) {
                      Text(
                        text = "See all (${detail.relatedPlaylists.size})",
                        color = OshoColors.AccentGlow,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable { selectedTab = showsIdx },
                      )
                    }
                  }
                  val sidebarPlaylists =
                    remember(detail.relatedPlaylists) {
                      detail.relatedPlaylists.distinctBy { it.slug }.take(3)
                    }
                  sidebarPlaylists.forEach { pl ->
                    Row(
                      modifier =
                        Modifier.fillMaxWidth()
                          .clip(RoundedCornerShape(10.dp))
                          .background(Color.White.copy(alpha = 0.04f))
                          .clickable { onOpenSeriesPlaylist(pl) }
                          .padding(horizontal = 10.dp, vertical = 8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      DiscourseArtwork(
                        imageUrl = pl.imageUrl,
                        sourceType = pl.sourceType,
                        fallbackTitle = pl.title,
                        modifier = Modifier.size(width = 48.dp, height = 28.dp),
                        cornerRadius = 5,
                      )
                      Text(
                        text = DisplayMetaFormatter.sanitizeTitle(pl.title),
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                      )
                    }
                  }
                }
              }
            }
          }
          Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (windowMetrics.useTwoPane) {
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .height(54.dp)
                    .padding(start = 12.dp, end = 20.dp),
                contentAlignment = Alignment.BottomStart,
              ) {
                DetailTabsStrip(
                  tabs = dynamicTabs,
                  selectedTab = selectedTab,
                  onSelectTab = { selectedTab = it },
                )
              }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
              val showsCols = if (windowMetrics.useTwoPane) 2 else windowMetrics.showGridColumns
              val showChunks =
                remember(detail.relatedPlaylists, showsCols) {
                  detail.relatedPlaylists.distinctBy { it.slug }.chunked(showsCols)
                }
              val uniqueCommunityPosts =
                remember(detail.communityPosts) { detail.communityPosts.distinctBy { it.postId } }
              LazyColumn(
              state = listState,
              contentPadding =
                PaddingValues(
                  top = if (windowMetrics.useTwoPane) 12.dp else 0.dp,
                  bottom = LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom,
                ),
              modifier = Modifier.fillMaxSize(),
            ) {
              if (!windowMetrics.useTwoPane) {
                // Overview-B: Centered Editorial Artwork + Clean CTA Pair over subtle Obsidian fade
                item(key = "hero") { seriesHeroBlock(true) }

                // Inline Section Tabs (fades out cleanly once docked in sticky header so tabs never
                // double)
                item(key = "tabs_bar") {
                  Box(modifier = Modifier.alpha(if (isScrolledPastHero) 0f else 1f)) {
                    DetailTabsStrip(
                      tabs = dynamicTabs,
                      selectedTab = selectedTab,
                      onSelectTab = { selectedTab = it },
                    )
                  }
                }
              }

              val activeTabTitle = dynamicTabs.getOrNull(selectedTab)
              if (activeTabTitle == "Shows") {
                item(key = "shows_playlists_grid_header") {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    OshoSectionHeader("Shows & Playlists (${detail.relatedPlaylists.size})")
                  }
                }
                items(
                  showChunks,
                  key = { pair -> "shows_row_${pair.joinToString("_") { it.slug }}" },
                  contentType = { "shows_grid_row" },
                ) { pair ->
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    pair.forEach { pl ->
                      val isWideShow =
                        pl.sourceType == ContentSource.YOUTUBE_PLAYLIST ||
                          pl.sourceType == ContentSource.YOUTUBE_VIDEO ||
                          pl.slug.startsWith("ytp:")
                      OshoSeriesCoverCard(
                        series = pl,
                        subtitle =
                          if (pl.episodeCount > 0) "${pl.episodeCount} episodes" else "Series",
                        onClick = { onOpenSeriesPlaylist(pl) },
                        width = Dp.Unspecified,
                        aspectRatioOverride = if (isWideShow) 16f / 9f else null,
                        modifier = Modifier.weight(1f),
                      )
                    }
                    repeat(showsCols - pair.size) { Spacer(modifier = Modifier.weight(1f)) }
                  }
                }
              } else if (activeTabTitle == "Updates") {
                items(
                  uniqueCommunityPosts,
                  key = { "comm_${it.postId}" },
                  contentType = { "community_post_card" },
                ) { post ->
                  Surface(
                    color = OshoColors.SurfaceCardL1,
                    shape = RoundedCornerShape(14.dp),
                    border =
                      androidx.compose.foundation.BorderStroke(0.6.dp, OshoColors.DividerHairline),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        DiscourseArtwork(
                          imageUrl = post.authorAvatarUrl ?: detail.series.imageUrl,
                          sourceType = ContentSource.YOUTUBE_CHANNEL,
                          fallbackTitle = post.authorName.ifBlank { detail.series.title },
                          modifier = Modifier.size(32.dp).clip(CircleShape),
                          cornerRadius = 180,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = post.authorName.ifBlank { detail.series.title },
                            color = OshoColors.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                          if (post.publishedText.isNotBlank()) {
                            Text(
                              text = post.publishedText,
                              color = OshoColors.TextTertiary,
                              fontSize = 11.5.sp,
                            )
                          }
                        }
                        if (post.likeCountText.isNotBlank()) {
                          Text(
                            text = "${post.likeCountText} likes",
                            color = OshoColors.TextTertiary,
                            fontSize = 11.sp,
                          )
                        }
                      }
                      Text(
                        text = post.contentText,
                        color = OshoColors.TextPrimary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                      )
                      if (!post.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                          model = post.imageUrl,
                          contentDescription = null,
                          contentScale = ContentScale.Crop,
                          modifier =
                            Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(10.dp)),
                        )
                      }
                      if (post.pollChoices.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                          post.pollChoices.forEach { choice ->
                            Surface(
                              color = Color.White.copy(alpha = 0.04f),
                              shape = RoundedCornerShape(8.dp),
                              border =
                                androidx.compose.foundation.BorderStroke(
                                  0.5.dp,
                                  OshoColors.DividerHairline,
                                ),
                              modifier = Modifier.fillMaxWidth(),
                            ) {
                              Text(
                                text = choice,
                                color = OshoColors.TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                              )
                            }
                          }
                        }
                      }
                      if (!post.linkedVideoId.isNullOrBlank()) {
                        val linkedEp =
                          DiscourseEpisode(
                            slug = "ytv:${post.linkedVideoId}",
                            seriesSlug = detail.series.slug,
                            seriesTitle = detail.series.title,
                            title =
                              post.linkedVideoTitle?.takeIf { it.isNotBlank() } ?: "Linked Episode",
                            index = 1,
                            durationText = "",
                            durationMs = 0L,
                            audioUrl = "ytv:${post.linkedVideoId}",
                            imageUrl = "https://i.ytimg.com/vi/${post.linkedVideoId}/mqdefault.jpg",
                            sourceType = ContentSource.YOUTUBE_VIDEO,
                            creatorHandle = detail.channelHandle.orEmpty(),
                          )
                        Surface(
                          color = OshoColors.SurfaceElevatedL2,
                          shape = RoundedCornerShape(10.dp),
                          modifier =
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                              onPlayEpisode(linkedEp, listOf(linkedEp))
                            },
                        ) {
                          Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                          ) {
                            Icon(
                              Icons.Default.PlayArrow,
                              contentDescription = null,
                              tint = Color.White,
                              modifier = Modifier.size(18.dp),
                            )
                            Text(
                              text = linkedEp.title,
                              color = Color.White,
                              fontSize = 12.5.sp,
                              fontWeight = FontWeight.Medium,
                              maxLines = 2,
                              overflow = TextOverflow.Ellipsis,
                              modifier = Modifier.weight(1f),
                            )
                          }
                        }
                      }
                    }
                  }
                }
              } else if (activeTabTitle == "About") {
                item(key = "about_body") {
                  val realBio = detail.description.trim()
                  val publicHandle =
                    detail.channelHandle?.takeIf { it.startsWith("@") && it.length > 2 }
                  val totalDurationMs =
                    remember(detail.episodes) {
                      detail.episodes.sumOf { it.durationMs.coerceAtLeast(0L) }
                    }
                  val timedEpisodeCount =
                    remember(detail.episodes) { detail.episodes.count { it.durationMs > 0L } }
                  val avgDurationMin =
                    remember(totalDurationMs, timedEpisodeCount) {
                      if (timedEpisodeCount > 0)
                        ((totalDurationMs / timedEpisodeCount) / 60_000L).toInt()
                      else 0
                    }
                  val statTiles = buildList {
                    val subText = formatSubscriberCountText(detail.subscriberCount)
                    if (subText.isNotBlank()) {
                      add(subText.removeSuffix(" subscribers") to "Subscribers")
                    }
                    if (detail.episodes.isNotEmpty()) {
                      val trueCount =
                        maxOf(
                          detail.series.totalCatalogCount,
                          detail.series.episodeCount,
                          detail.episodes.size,
                        )
                      val countStr = "$trueCount"
                      val unitStr =
                        when {
                          isBook -> "Chapters"
                          isChannel -> "Videos"
                          else -> "Talks"
                        }
                      add(countStr to unitStr)
                    }
                    when {
                      avgDurationMin > 0 -> add("${avgDurationMin}m" to "Avg Length")
                      completedInSeries > 0 -> add("$completedInSeries" to "Played")
                      downloadedInSeries > 0 -> add("$downloadedInSeries" to "Offline")
                      else -> {
                        val langClean =
                          detail.series.language.replace("Podcast • ", "").takeIf {
                            it.isNotBlank() && !it.equals("all", true)
                          }
                        if (langClean != null)
                          add(langClean.replaceFirstChar { c -> c.uppercase() } to "Format")
                      }
                    }
                  }

                  Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                  ) {
                    Surface(
                      color = OshoColors.SurfaceCardL1,
                      shape = RoundedCornerShape(OshoRadius.Card),
                      modifier =
                        Modifier.fillMaxWidth()
                          .padding(horizontal = 16.dp)
                          .border(
                            0.7.dp,
                            OshoColors.DividerHairline,
                            RoundedCornerShape(OshoRadius.Card),
                          ),
                    ) {
                      Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                      ) {
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                          Text(
                            text =
                              when {
                                isChannel -> "About this Channel"
                                isYt -> "About this Show"
                                else -> "About this Discourse Series"
                              },
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                          )
                        }

                        if (isChannel) {
                          val channelMeta =
                            buildList {
                                if (publicHandle != null) add(publicHandle)
                                if (avgDurationMin > 0) add("Avg length ${avgDurationMin}m")
                              }
                              .joinToString(" • ")
                          if (channelMeta.isNotBlank()) {
                            Text(
                              text = channelMeta,
                              color = TextSecondary,
                              fontSize = 12.sp,
                              fontWeight = FontWeight.Medium,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                          }
                        }

                        if (!isChannel && statTiles.isNotEmpty()) {
                          Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                          ) {
                            statTiles.take(3).forEach { (value, label) ->
                              Surface(
                                color = OshoColors.SurfaceControlTint,
                                shape = RoundedCornerShape(OshoRadius.Control),
                                modifier =
                                  Modifier.weight(1f)
                                    .border(
                                      0.6.dp,
                                      OshoColors.DividerHairline,
                                      RoundedCornerShape(OshoRadius.Control),
                                    ),
                              ) {
                                Column(
                                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                  verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                  Text(
                                    text = value,
                                    color = GlacierSky,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = OshoTypography.tabular,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                  )
                                  Text(
                                    text = label,
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                  )
                                }
                              }
                            }
                          }
                        }

                        if (realBio.isNotBlank()) {
                          Text(
                            text = realBio,
                            color = TextSecondary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.5.sp,
                            maxLines = if (expandAboutBio) 40 else 6,
                            overflow = TextOverflow.Ellipsis,
                          )
                          if (realBio.length > 220) {
                            Text(
                              text = if (expandAboutBio) "Show less" else "Read full description",
                              color = GlacierSky,
                              fontSize = 12.5.sp,
                              fontWeight = FontWeight.Bold,
                              modifier =
                                Modifier.clip(RoundedCornerShape(6.dp))
                                  .clickable { expandAboutBio = !expandAboutBio }
                                  .padding(vertical = 2.dp),
                            )
                          }
                        }

                        if (completedInSeries > 0 || downloadedInSeries > 0) {
                          Spacer(modifier = Modifier.height(6.dp))
                          Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                          ) {
                            if (completedInSeries > 0) {
                              Text(
                                text = "$completedInSeries of ${detail.episodes.size} played",
                                color = OshoColors.AccentGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = OshoTypography.tabular,
                              )
                            }
                            if (downloadedInSeries > 0) {
                              Text(
                                text = "$downloadedInSeries saved offline",
                                color = OshoColors.SuccessEmerald,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = OshoTypography.tabular,
                              )
                            }
                          }
                        }
                      }
                    }

                    if (detail.relatedPlaylists.isNotEmpty()) {
                      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OshoSectionHeader("Playlists & Shows on Channel")
                        LazyRow(
                          contentPadding = PaddingValues(horizontal = 16.dp),
                          horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                          items(
                            detail.relatedPlaylists,
                            key = { it.slug },
                            contentType = { "related_playlist_card" },
                          ) { pl ->
                            OshoSeriesCoverCard(
                              series = pl,
                              subtitle = "${pl.episodeCount} episodes",
                              onClick = { onOpenSeriesPlaylist(pl) },
                              width = 142.dp,
                            )
                          }
                        }
                      }
                    }
                  }
                }
              } else if (activeTabTitle == "Similar") {
                item(key = "related_shows_body") {
                  val mergedSimilar =
                    remember(detail.featuredChannels, relatedSeries) {
                      (detail.featuredChannels + relatedSeries).distinctBy {
                        it.channelId?.takeIf { id -> id.isNotBlank() } ?: it.slug
                      }
                    }
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    OshoSectionHeader("Fans Also Listen To")
                    if (mergedSimilar.isEmpty()) {
                      Text(
                        text = "Browse Home or Search to discover similar talks and creators.",
                        style = OshoTypography.meta,
                        modifier = Modifier.padding(horizontal = 16.dp),
                      )
                    } else {
                      val cleanRelated =
                        remember(mergedSimilar) {
                          mergedSimilar
                            .distinctBy {
                              it.channelId?.takeIf { id -> id.isNotBlank() } ?: it.slug
                            }
                            .distinctBy {
                              it.title
                                .lowercase()
                                .substringBefore("&")
                                .substringBefore("—")
                                .trim()
                                .take(18)
                            }
                        }
                      Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        cleanRelated.forEach { rel ->
                          val isChannelRel =
                            rel.sourceType == ContentSource.YOUTUBE_CHANNEL ||
                              rel.slug.startsWith("ytch:") ||
                              rel.slug.startsWith("rss:")
                          Surface(
                            color = OshoColors.SurfaceCardL1,
                            shape = RoundedCornerShape(12.dp),
                            modifier =
                              Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                onOpenSeriesPlaylist(rel)
                              },
                          ) {
                            Row(
                              modifier =
                                Modifier.fillMaxWidth()
                                  .padding(horizontal = 12.dp, vertical = 10.dp),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                              DiscourseArtwork(
                                imageUrl = rel.imageUrl,
                                sourceType = rel.sourceType,
                                fallbackTitle = rel.title,
                                modifier =
                                  Modifier.size(52.dp)
                                    .clip(
                                      if (isChannelRel) CircleShape else RoundedCornerShape(8.dp)
                                    ),
                                cornerRadius = if (isChannelRel) 180 else 8,
                              )
                              Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                              ) {
                                Text(
                                  text = DisplayMetaFormatter.sanitizeTitle(rel.title),
                                  color = OshoColors.TextPrimary,
                                  fontSize = 15.sp,
                                  fontWeight = FontWeight.SemiBold,
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                  text = relatedSeriesSubtitle(rel),
                                  color = OshoColors.TextSecondary,
                                  fontSize = 12.sp,
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis,
                                )
                              }
                              Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open ${rel.title}",
                                tint = OshoColors.TextSecondary,
                                modifier = Modifier.size(20.dp),
                              )
                            }
                          }
                        }
                      }
                    }
                  }
                }
              } else {
                // Unified Single-Row Segmented Filter + Sort & Jump Utility Bar
                item(key = "filter_strip") {
                  DetailFilterSortRow(
                    sortOrder = sortOrder,
                    chapterMode = chapterMode,
                    isSequential = isSequentialSeries,
                    totalCount =
                      maxOf(
                        detail.series.totalCatalogCount,
                        detail.series.episodeCount,
                        detail.episodes.size,
                      ),
                    showJumpControl = showJumpControl,
                    hasDownloads = downloadedInSeries > 0,
                    isLoadingMore = isLoadingMore,
                    bookmarkCount = seriesBookmarks.size,
                    onOpenSort = { showSortSheet = true },
                    onOpenJump = { showJumpSheet = true },
                    onOpenBookmarks = { showSeriesBookmarksSheet = true },
                    onSelectMode = { chapterMode = it },
                  )
                }

                // Tight, Calm Episode / Chapter Rows
                itemsIndexed(
                  displayedEpisodes,
                  key = { _, ep -> ep.slug },
                  contentType = { _, _ ->
                    if (detail.series.sourceType == ContentSource.OSHO_WORLD) "osho_row"
                    else "podcast_card"
                  },
                ) { idx, ep ->
                  val prog = progressMap[ep.slug]
                  val isCurrent = ep.slug == currentEpisodeSlug
                  val isDownloaded = downloadsMap.containsKey(ep.slug)
                  val dlProgress = downloadProgressMap[ep.slug]
                  val isCompleted = prog?.isCompleted == true
                  val useNumericBadge = detail.series.sourceType == ContentSource.OSHO_WORLD
                  val showThumb =
                    !useNumericBadge &&
                      (ep.sourceType == ContentSource.YOUTUBE_CHANNEL ||
                        ep.sourceType == ContentSource.YOUTUBE_PLAYLIST ||
                        !ep.imageUrl.isNullOrBlank())

                  val isSelectedBatch = selectedEpisodeSlugs.contains(ep.slug)

                  val rowEdgeShape =
                    if (useNumericBadge) {
                      RoundedCornerShape(
                        topStart = if (idx == 0) OshoRadius.Card else 0.dp,
                        topEnd = if (idx == 0) OshoRadius.Card else 0.dp,
                        bottomStart =
                          if (idx == displayedEpisodes.lastIndex) OshoRadius.Card else 0.dp,
                        bottomEnd =
                          if (idx == displayedEpisodes.lastIndex) OshoRadius.Card else 0.dp,
                      )
                    } else RoundedCornerShape(OshoRadius.Card)

                  OshoSwipeToQueueBox(
                    onAddToQueue = { onPlayNextInQueue(ep) },
                    enabled = !multiSelectMode,
                    swipeContainerColor = BgBlack,
                  ) {
                    Column(
                      modifier =
                        Modifier.fillMaxWidth()
                          .animateItem()
                          .padding(
                            horizontal =
                              if (useNumericBadge) OshoSpacing.ScreenGutter
                              else OshoSpacing.ScreenGutter,
                            vertical = if (!useNumericBadge) 4.dp else 0.dp,
                          )
                          .clip(rowEdgeShape)
                          .background(
                            when {
                              isSelectedBatch -> OshoColors.SurfaceControlTint
                              isCurrent -> OshoColors.SurfaceElevatedL2
                              else -> OshoColors.SurfaceCardL1
                            }
                          )
                          .then(
                            if (!useNumericBadge && isCurrent) {
                              Modifier.border(
                                0.8.dp,
                                CadenceTheme.colors.accent.copy(alpha = 0.35f),
                                rowEdgeShape,
                              )
                            } else {
                              Modifier
                            }
                          )
                          .combinedClickable(
                            onClick = {
                              if (multiSelectMode) {
                                if (isSelectedBatch) selectedEpisodeSlugs.remove(ep.slug)
                                else selectedEpisodeSlugs.add(ep.slug)
                              } else {
                                onPlayEpisode(ep, if (isChannel) listOf(ep) else playQueueTarget)
                              }
                            },
                            onLongClick = { contextEpisode = ep },
                          )
                          .padding(
                            start = if (useNumericBadge) 0.dp else 12.dp,
                            end = if (useNumericBadge) 0.dp else 10.dp,
                            top = if (!useNumericBadge) 12.dp else 0.dp,
                            bottom = if (!useNumericBadge) 10.dp else 0.dp,
                          )
                    ) {
                      if (!useNumericBadge) {
                        // Channel / Podcast Row: crisp compact horizontal layout on two-pane
                        // tablets (no stretched blank boxes), stacked editorial card on phones.
                        val editorialTitle =
                          remember(ep.slug, ep.title) {
                            DisplayMetaFormatter.sanitizeTitle(decodeHtmlEntities(ep.title))
                          }
                        val cleanDesc =
                          remember(ep.description) {
                            cleanEpisodeNotes(ep.description)
                              .replace('\n', ' ')
                              .replace(COLLAPSE_WS_REGEX, " ")
                              .trim()
                          }
                        val smartDate =
                          remember(ep.publishedDate) { formatSmartEpisodeDate(ep.publishedDate) }
                        val timePart =
                          when {
                            prog != null && !isCompleted ->
                              formatRemaining(prog.positionMs, prog.durationMs)
                            else -> formatMediaDuration(ep.durationText, ep.durationMs)
                          }
                        val metaLine = buildString {
                          if (smartDate.isNotBlank()) append(smartDate)
                          if (timePart.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(timePart)
                          }
                        }

                        if (windowMetrics.useTwoPane) {
                          Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                          ) {
                            if (multiSelectMode) {
                              Icon(
                                imageVector =
                                  if (isSelectedBatch) Icons.Default.CheckBox
                                  else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = "Select episode",
                                tint =
                                  if (isSelectedBatch) Color.White else OshoColors.TextSecondary,
                                modifier = Modifier.size(22.dp),
                              )
                            }
                            if (showThumb) {
                              OshoSmartFrame(
                                imageUrl = ep.imageUrl,
                                sourceType = ep.sourceType,
                                fallbackTitle = detail.series.title,
                                cornerRadius = OshoRadius.Thumb,
                                isCurrent = isCurrent,
                                isPlaying = isPlayingCurrent,
                                targetSizePx = 240,
                                modifier = Modifier.size(width = 132.dp, height = 74.dp),
                              )
                            }
                            Column(
                              modifier = Modifier.weight(1f),
                              verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                              Text(
                                text = editorialTitle,
                                color =
                                  if (isCurrent) CadenceTheme.colors.accent
                                  else CadenceTheme.colors.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 19.sp,
                              )
                              if (cleanDesc.isNotBlank()) {
                                Text(
                                  text = cleanDesc,
                                  color = OshoColors.TextSecondary,
                                  fontSize = 12.sp,
                                  lineHeight = 16.sp,
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis,
                                )
                              }
                              Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                              ) {
                                if (metaLine.isNotBlank()) {
                                  Text(
                                    text = metaLine,
                                    color =
                                      if (prog != null && !isCompleted)
                                        Color.White.copy(alpha = 0.88f)
                                      else OshoColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    style = OshoTypography.tabular,
                                    maxLines = 1,
                                  )
                                }
                                if (isCompleted) {
                                  if (metaLine.isNotBlank())
                                    Text(" • ", color = OshoColors.TextSecondary, fontSize = 11.5.sp)
                                  Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = OshoColors.SuccessEmerald,
                                    modifier = Modifier.size(12.dp),
                                  )
                                  Spacer(modifier = Modifier.width(3.dp))
                                  Text("Played", color = OshoColors.SuccessEmerald, fontSize = 11.5.sp)
                                } else if (isCurrent || (prog != null && prog.durationMs > 0)) {
                                  val staticRatio =
                                    if (prog != null && prog.durationMs > 0) {
                                      (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0f, 1f)
                                    } else 0f
                                  Box(
                                    modifier =
                                      Modifier.padding(
                                          start = if (metaLine.isNotBlank()) 10.dp else 0.dp
                                        )
                                        .widthIn(max = 180.dp)
                                        .weight(1f)
                                  ) {
                                    LiveEpisodeProgressStrip(
                                      isCurrent = isCurrent,
                                      staticRatio = staticRatio,
                                      playbackTicks = playbackTicks,
                                    )
                                  }
                                }
                              }
                            }
                          }
                          Spacer(modifier = Modifier.height(4.dp))
                        } else {
                          Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                          ) {
                            if (multiSelectMode) {
                              Icon(
                                imageVector =
                                  if (isSelectedBatch) Icons.Default.CheckBox
                                  else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = "Select episode",
                                tint =
                                  if (isSelectedBatch) Color.White else OshoColors.TextSecondary,
                                modifier = Modifier.padding(end = 10.dp).size(22.dp),
                              )
                            }
                            if (showThumb) {
                              OshoSmartFrame(
                                imageUrl = ep.imageUrl,
                                sourceType = ep.sourceType,
                                fallbackTitle = detail.series.title,
                                cornerRadius = OshoRadius.Thumb,
                                isCurrent = isCurrent,
                                isPlaying = isPlayingCurrent,
                                targetSizePx = 180,
                                modifier = Modifier.size(width = 108.dp, height = 68.dp),
                              )
                              Spacer(modifier = Modifier.width(12.dp))
                            }
                            Text(
                              text = editorialTitle,
                              color =
                                if (isCurrent) CadenceTheme.colors.accent
                                else CadenceTheme.colors.textPrimary,
                              fontSize = 14.5.sp,
                              fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                              maxLines = 2,
                              overflow = TextOverflow.Ellipsis,
                              lineHeight = 19.sp,
                              modifier = Modifier.weight(1f),
                            )
                          }

                          if (cleanDesc.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                              text = cleanDesc,
                              color = OshoColors.TextSecondary,
                              fontSize = 12.5.sp,
                              lineHeight = 17.5.sp,
                              maxLines = 2,
                              overflow = TextOverflow.Ellipsis,
                            )
                          }

                          val hasMetaOrProgress =
                            metaLine.isNotBlank() ||
                              isCompleted ||
                              isCurrent ||
                              (prog != null && prog.durationMs > 0)
                          if (hasMetaOrProgress) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                              modifier = Modifier.fillMaxWidth(),
                              verticalAlignment = Alignment.CenterVertically,
                            ) {
                              if (metaLine.isNotBlank()) {
                                Text(
                                  text = metaLine,
                                  color =
                                    if (prog != null && !isCompleted)
                                      Color.White.copy(alpha = 0.88f)
                                    else OshoColors.TextSecondary,
                                  fontSize = 12.sp,
                                  fontWeight = FontWeight.Medium,
                                  style = OshoTypography.tabular,
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis,
                                )
                              }
                              if (isCompleted) {
                                if (metaLine.isNotBlank())
                                  Text(" • ", color = OshoColors.TextSecondary, fontSize = 12.sp)
                                Icon(
                                  Icons.Default.CheckCircle,
                                  contentDescription = null,
                                  tint = OshoColors.SuccessEmerald,
                                  modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Played", color = OshoColors.SuccessEmerald, fontSize = 12.sp)
                              } else if (isCurrent || (prog != null && prog.durationMs > 0)) {
                                val staticRatio =
                                  if (prog != null && prog.durationMs > 0) {
                                    (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0f, 1f)
                                  } else 0f
                                Box(
                                  modifier =
                                    Modifier.padding(
                                        start = if (metaLine.isNotBlank()) 10.dp else 0.dp
                                      )
                                      .weight(1f)
                                ) {
                                  LiveEpisodeProgressStrip(
                                    isCurrent = isCurrent,
                                    staticRatio = staticRatio,
                                    playbackTicks = playbackTicks,
                                  )
                                }
                              }
                            }
                          }
                          Spacer(modifier = Modifier.height(10.dp))
                        }
                        // Balanced Left-to-Right Podcast Action Row: Utility Icons Left | Primary
                        // Play Right
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                          ) {
                            val isSavedLater = ep.slug in listenLaterSlugs
                            IconButton(
                              onClick = { onToggleListenLater(ep) },
                              modifier = Modifier.size(48.dp),
                            ) {
                              Icon(
                                imageVector =
                                  if (isSavedLater) Icons.Default.Bookmark
                                  else Icons.Default.BookmarkAdd,
                                contentDescription =
                                  if (isSavedLater) "Remove from Listen Later"
                                  else "Save to Listen Later",
                                tint =
                                  if (isSavedLater) OshoColors.AccentGlow
                                  else OshoColors.TextSecondary,
                                modifier = Modifier.size(20.dp),
                              )
                            }
                            IconButton(
                              onClick = { onPlayNextInQueue(ep) },
                              modifier = Modifier.size(48.dp),
                            ) {
                              Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = "Add to Queue",
                                tint = OshoColors.TextSecondary,
                                modifier = Modifier.size(20.dp),
                              )
                            }
                            IconButton(
                              onClick = {
                                when {
                                  dlProgress != null -> cancelDownloadCandidate = ep
                                  isDownloaded -> removeDownloadCandidate = ep
                                  else -> onToggleDownload(ep)
                                }
                              },
                              modifier = Modifier.size(48.dp),
                            ) {
                              val dlStateKey =
                                when {
                                  dlProgress != null -> "active"
                                  isDownloaded -> "done"
                                  else -> "idle"
                                }
                              AnimatedContent(
                                targetState = dlStateKey,
                                transitionSpec = {
                                  (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) +
                                      fadeIn(tween(180)))
                                    .togetherWith(scaleOut(tween(110)) + fadeOut(tween(110)))
                                },
                                label = "pod_dl_morph",
                              ) { key ->
                                when (key) {
                                  "active" ->
                                    Box(contentAlignment = Alignment.Center) {
                                      CircularProgressIndicator(
                                        progress = { (dlProgress ?: 0.1f).coerceIn(0.08f, 1f) },
                                        modifier = Modifier.size(21.dp),
                                        color = OshoColors.AccentGlow,
                                        trackColor = Color.White.copy(alpha = 0.16f),
                                        strokeWidth = 2.2.dp,
                                      )
                                      Icon(
                                        Icons.Default.Stop,
                                        contentDescription = "Tap to stop download",
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp),
                                      )
                                    }
                                  "done" ->
                                    Box(
                                      modifier =
                                        Modifier.size(21.dp)
                                          .clip(CircleShape)
                                          .background(OshoColors.SuccessEmerald),
                                      contentAlignment = Alignment.Center,
                                    ) {
                                      Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Downloaded",
                                        tint = OshoColors.CanvasObsidian,
                                        modifier = Modifier.size(13.dp),
                                      )
                                    }
                                  else ->
                                    Icon(
                                      Icons.Outlined.DownloadForOffline,
                                      contentDescription = "Download",
                                      tint = OshoColors.TextSecondary,
                                      modifier = Modifier.size(20.dp),
                                    )
                                }
                              }
                            }
                            IconButton(
                              onClick = { contextEpisode = ep },
                              modifier = Modifier.size(48.dp),
                            ) {
                              Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "More options",
                                tint = OshoColors.TextSecondary,
                                modifier = Modifier.size(20.dp),
                              )
                            }
                          }
                          Spacer(modifier = Modifier.weight(1f))
                          Box(
                            modifier =
                              Modifier.size(48.dp).clip(CircleShape).oshoPressClickable(
                                pressedScale = 0.88f,
                                hapticOnTap = true,
                              ) {
                                if (isCurrent) onTogglePlayPause()
                                else
                                  onPlayEpisode(ep, if (isChannel) listOf(ep) else playQueueTarget)
                              },
                            contentAlignment = Alignment.Center,
                          ) {
                            Box(
                              modifier =
                                Modifier.size(34.dp)
                                  .clip(CircleShape)
                                  .background(
                                    if (isCurrent) CadenceTheme.colors.accent
                                    else Color.White.copy(alpha = 0.09f)
                                  ),
                              contentAlignment = Alignment.Center,
                            ) {
                              Icon(
                                imageVector =
                                  if (isCurrent && isPlayingCurrent) Icons.Default.Pause
                                  else Icons.Default.PlayArrow,
                                contentDescription =
                                  if (isCurrent && isPlayingCurrent) "Pause" else "Play",
                                tint = if (isCurrent) CadenceTheme.colors.onPrimaryCta else CadenceTheme.colors.textPrimary,
                                modifier = Modifier.size(18.dp),
                              )
                            }
                          }
                        }
                      } else {
                        // List-A Grouped Chapter Row: 3.dp Left Bar + Index/Eq/Check + Title/Meta +
                        // 10.dp Squircle Download & Overflow
                        Row(
                          modifier =
                            Modifier.fillMaxWidth()
                              .padding(end = 10.dp, top = 12.dp, bottom = 12.dp),
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Box(
                            modifier =
                              Modifier.width(3.dp)
                                .height(28.dp)
                                .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                                .background(if (isCurrent) Color.White else Color.Transparent)
                          )
                          if (multiSelectMode) {
                            Icon(
                              imageVector =
                                if (isSelectedBatch) Icons.Default.CheckBox
                                else Icons.Default.CheckBoxOutlineBlank,
                              contentDescription = "Select episode",
                              tint = if (isSelectedBatch) Color.White else OshoColors.TextSecondary,
                              modifier = Modifier.padding(start = 8.dp, end = 6.dp).size(20.dp),
                            )
                          }
                          if (useNumericBadge) {
                            val numText = "%02d".format(ep.index.takeIf { it > 0 } ?: (idx + 1))
                            Box(
                              modifier = Modifier.width(38.dp),
                              contentAlignment = Alignment.Center,
                            ) {
                              when {
                                isCurrent ->
                                  AnimatedEqualizerBars(
                                    isPlaying = isPlayingCurrent,
                                    color = Color.White,
                                  )
                                isCompleted ->
                                  Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Played",
                                    tint = OshoColors.TextSecondary,
                                    modifier = Modifier.size(15.dp),
                                  )
                                else ->
                                  Text(
                                    text = numText,
                                    color = OshoColors.TextSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = OshoTypography.tabular,
                                  )
                              }
                            }
                          } else if (showThumb) {
                            Spacer(modifier = Modifier.width(8.dp))
                            OshoSmartFrame(
                              imageUrl = ep.imageUrl,
                              sourceType = ep.sourceType,
                              fallbackTitle = detail.series.title,
                              cornerRadius = OshoRadius.Thumb,
                              isCurrent = isCurrent,
                              isPlaying = isPlayingCurrent,
                              modifier = Modifier.size(width = 64.dp, height = 46.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                          }

                          Column(modifier = Modifier.weight(1f)) {
                            val compactTitle =
                              remember(ep.slug, ep.title) {
                                DisplayMetaFormatter.sanitizeTitle(decodeHtmlEntities(ep.title))
                              }
                            Text(
                              text = compactTitle,
                              color =
                                if (isCurrent) CadenceTheme.colors.accent
                                else CadenceTheme.colors.textPrimary,
                              fontSize = 14.5.sp,
                              fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                              lineHeight = 19.sp,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val epDurationLabel =
                              formatMediaDuration(ep.durationText, ep.durationMs)
                            val timeInfo = buildString {
                              if (!useNumericBadge && ep.publishedDate.isNotBlank())
                                append(formatSmartEpisodeDate(ep.publishedDate))
                              if (epDurationLabel.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(epDurationLabel)
                              }
                              if (prog != null && !isCompleted) {
                                if (isNotEmpty()) append(" • ")
                                append(formatRemaining(prog.positionMs, prog.durationMs))
                              }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                              if (timeInfo.isNotBlank()) {
                                Text(
                                  text = timeInfo,
                                  color =
                                    if (prog != null && !isCompleted) OshoColors.IceCyanTint
                                    else OshoColors.TextSecondary,
                                  fontSize = 12.sp,
                                  fontWeight = FontWeight.Medium,
                                  style = OshoTypography.tabular,
                                  maxLines = 1,
                                  overflow = TextOverflow.Ellipsis,
                                )
                              }
                              if (isCompleted) {
                                if (timeInfo.isNotBlank())
                                  Text(" • ", color = OshoColors.TextSecondary, fontSize = 12.sp)
                                Text("Played", color = OshoColors.TextSecondary, fontSize = 12.sp)
                              }
                            }
                            if (
                              isCurrent || (prog != null && !isCompleted && prog.durationMs > 0)
                            ) {
                              Spacer(modifier = Modifier.height(6.dp))
                              val staticRatio =
                                if (prog != null && prog.durationMs > 0) {
                                  (prog.positionMs.toFloat() / prog.durationMs).coerceIn(0f, 1f)
                                } else 0f
                              LiveEpisodeProgressStrip(
                                isCurrent = isCurrent,
                                staticRatio = staticRatio,
                                playbackTicks = playbackTicks,
                              )
                            }
                          }

                          Spacer(modifier = Modifier.width(8.dp))

                          // Uniform 34dp 10.dp Squircle Download + Overflow Menu
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                          ) {
                            val dlCircle = CircleShape
                            Box(
                              modifier =
                                Modifier.size(48.dp).clip(dlCircle).clickable {
                                  when {
                                    dlProgress != null -> cancelDownloadCandidate = ep
                                    isDownloaded -> removeDownloadCandidate = ep
                                    else -> onToggleDownload(ep)
                                  }
                                },
                              contentAlignment = Alignment.Center,
                            ) {
                              Box(
                                modifier =
                                  Modifier.size(34.dp)
                                    .clip(dlCircle)
                                    .background(OshoColors.SurfaceControlTint),
                                contentAlignment = Alignment.Center,
                              ) {
                                val dlStateKey =
                                  when {
                                    dlProgress != null -> "active"
                                    isDownloaded -> "done"
                                    else -> "idle"
                                  }
                                AnimatedContent(
                                  targetState = dlStateKey,
                                  transitionSpec = {
                                    (scaleIn(
                                        spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                      ) + fadeIn(tween(180)))
                                      .togetherWith(scaleOut(tween(110)) + fadeOut(tween(110)))
                                  },
                                  label = "ep_dl_morph",
                                ) { key ->
                                  when (key) {
                                    "active" ->
                                      Box(contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                          progress = { (dlProgress ?: 0.1f).coerceIn(0.08f, 1f) },
                                          modifier = Modifier.size(20.dp),
                                          color = Color.White,
                                          trackColor = Color.White.copy(alpha = 0.16f),
                                          strokeWidth = 2.dp,
                                        )
                                        Icon(
                                          Icons.Default.Stop,
                                          contentDescription = "Tap to stop download",
                                          tint = Color.White,
                                          modifier = Modifier.size(10.dp),
                                        )
                                      }
                                    "done" ->
                                      Icon(
                                        Icons.Default.DownloadDone,
                                        contentDescription = "Downloaded",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp),
                                      )
                                    else ->
                                      Icon(
                                        Icons.Outlined.DownloadForOffline,
                                        contentDescription = "Download",
                                        tint = OshoColors.TextSecondary,
                                        modifier = Modifier.size(18.dp),
                                      )
                                  }
                                }
                              }
                            }

                            IconButton(
                              onClick = { contextEpisode = ep },
                              modifier = Modifier.size(48.dp),
                            ) {
                              Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "More options",
                                tint = OshoColors.TextSecondary,
                                modifier = Modifier.size(18.dp),
                              )
                            }
                          }
                        }
                      }
                      if (useNumericBadge && idx < displayedEpisodes.lastIndex) {
                        HorizontalDivider(
                          modifier = Modifier.padding(start = 40.dp, end = 12.dp),
                          color = OshoColors.DividerHairline,
                          thickness = 0.7.dp,
                        )
                      }
                    }
                  } // SwipeToQueueBox
                }

                // Bottom Auto-Pagination Loading Footer (scrapes all channel pages when scrolling
                // down)
                if (isLoadingMore || detail.hasMoreEpisodes) {
                  item(key = "load_more_footer") {
                    Box(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      if (isLoadingMore) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = GlacierSky,
                            strokeWidth = 2.dp,
                          )
                          Spacer(modifier = Modifier.width(10.dp))
                          Text(
                            "Loading more episodes from YouTube...",
                            color = GlacierIce.copy(alpha = 0.8f),
                            fontSize = 12.5.sp,
                          )
                        }
                      } else {
                        TextButton(onClick = onLoadMoreEpisodes) {
                          Text(
                            "Load more episodes",
                            color = GlacierSky,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                          )
                        }
                      }
                    }
                  }
                }

                if (displayedEpisodes.isEmpty()) {
                  item(key = "series_episodes_empty") {
                    val emptyTitle =
                      when {
                        q.isNotBlank() -> "No matches for \"$chapterFilter\""
                        chapterMode == 1 -> "All talks completed"
                        chapterMode == 2 -> "No downloaded talks here"
                        else -> "No talks published yet"
                      }
                    val emptySub =
                      when {
                        q.isNotBlank() -> "Try a different keyword or clear the filter."
                        chapterMode != 0 -> "Switch back to All to see every item."
                        else -> "Check back later or tap Retry to refresh from source."
                      }
                    OshoEmptyState(
                      icon = Icons.Default.Search,
                      title = emptyTitle,
                      subtitle = emptySub,
                      actionLabel = if (q.isNotBlank() || chapterMode != 0) "Show all" else "Retry",
                      onActionClick = {
                        if (q.isNotBlank() || chapterMode != 0) {
                          chapterFilter = ""
                          chapterMode = 0
                        } else {
                          onRetry()
                        }
                      },
                    )
                  }
                }

                if (relatedSeries.isNotEmpty()) {
                  item(key = "inline_related_bridges") {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      OshoSectionHeader("More Like This & Bridges")
                      LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                      ) {
                        items(
                          relatedSeries.take(10),
                          key = { "rel_ep_${it.slug}" },
                          contentType = { "related_series_card" },
                        ) { rel ->
                          OshoSeriesCoverCard(
                            series = rel,
                            subtitle = relatedSeriesSubtitle(rel),
                            onClick = { onOpenSeriesPlaylist(rel) },
                            width = 142.dp,
                          )
                        }
                      }
                    }
                  }
                }
              }

              item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(OshoSpacing.BottomDockClearance))
              }
            }

            // Floating Multi-Select Batch Toolbar OR "Jump to Playing" pill
            androidx.compose.animation.AnimatedVisibility(
              visible = multiSelectMode,
              enter =
                slideInVertically(animationSpec = OshoMotion.ListSpring) { it } +
                  scaleIn(initialScale = 0.94f, animationSpec = tween(220)) +
                  fadeIn(tween(220, easing = OshoMotion.CrispEase)),
              exit =
                slideOutVertically(animationSpec = tween(220, easing = OshoMotion.ExitEase)) {
                  it
                } + fadeOut(tween(180)),
              modifier =
                Modifier.align(Alignment.BottomCenter)
                  .navigationBarsPadding()
                  .padding(horizontal = 14.dp, vertical = 14.dp)
                  .padding(bottom = bottomBarClearance),
            ) {
              val chosenEpisodes =
                remember(selectedEpisodeSlugs.toList(), displayedEpisodes) {
                  displayedEpisodes.filter { selectedEpisodeSlugs.contains(it.slug) }
                }
              Surface(
                color = OshoColors.SurfaceSheetL3,
                shape = RoundedCornerShape(16.dp),
                border =
                  androidx.compose.foundation.BorderStroke(
                    0.7.dp,
                    OshoColors.AccentGlow.copy(alpha = 0.45f),
                  ),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "${chosenEpisodes.size} selected",
                    color = GlacierWhite,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                  )
                  OshoActionPill(
                    label = "Playlist",
                    filled = false,
                    onClick = {
                      if (chosenEpisodes.isNotEmpty()) {
                        playlistTargetEpisodes = chosenEpisodes
                      }
                    },
                  )
                  OshoActionPill(
                    label = "DL",
                    filled = false,
                    onClick = {
                      if (chosenEpisodes.isNotEmpty()) {
                        onDownloadSelected(chosenEpisodes)
                        multiSelectMode = false
                        selectedEpisodeSlugs.clear()
                      }
                    },
                  )
                  OshoActionPill(
                    label = "Played",
                    filled = true,
                    onClick = {
                      if (chosenEpisodes.isNotEmpty()) {
                        onMarkEpisodesPlayedBulk(chosenEpisodes, true)
                        multiSelectMode = false
                        selectedEpisodeSlugs.clear()
                      }
                    },
                  )
                }
              }
            }

            // Floating Bottom Action Pills ("↑ Top" & "↓/↑ Playing") cleanly aligned above
            // MiniPlayer
            androidx.compose.animation.AnimatedVisibility(
              visible = (showJumpToPlaying || showBackToTop) && !multiSelectMode,
              enter =
                slideInVertically(animationSpec = OshoMotion.ListSpring) { it } +
                  scaleIn(initialScale = 0.90f, animationSpec = OshoMotion.PressSpring) +
                  fadeIn(tween(220, easing = OshoMotion.CrispEase)),
              exit =
                slideOutVertically(animationSpec = tween(200, easing = OshoMotion.ExitEase)) {
                  it
                } + scaleOut(targetScale = 0.90f, animationSpec = tween(180)) + fadeOut(tween(160)),
              modifier =
                Modifier.align(Alignment.BottomCenter).padding(bottom = floatingPillBottomInset),
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (showBackToTop) {
                  Surface(
                    color = CadenceTheme.colors.surface2.copy(alpha = 0.95f),
                    shape = CircleShape,
                    shadowElevation = 8.dp,
                    border =
                      androidx.compose.foundation.BorderStroke(
                        0.8.dp,
                        Color.White.copy(alpha = 0.14f),
                      ),
                    modifier =
                      Modifier.clip(CircleShape).oshoPressClickable(
                        pressedScale = 0.93f,
                        hapticOnTap = true,
                      ) {
                        scope.launch { listState.animateScrollToItem(0) }
                      },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = "Scroll to top",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                      )
                      Text(
                        text = "Top",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
                if (showJumpToPlaying) {
                  Surface(
                    color = CadenceTheme.colors.accentMuted.copy(alpha = 0.95f),
                    shape = CircleShape,
                    shadowElevation = 8.dp,
                    border =
                      androidx.compose.foundation.BorderStroke(
                        0.8.dp,
                        CadenceTheme.colors.accent.copy(alpha = 0.45f),
                      ),
                    modifier =
                      Modifier.clip(CircleShape).oshoPressClickable(
                        pressedScale = 0.93f,
                        hapticOnTap = true,
                      ) {
                        scope.launch {
                          val targetIdx = (currentItemIdx + headerItemOffset).coerceAtLeast(0)
                          listState.animateScrollToItem(
                            targetIdx,
                            scrollOffset = -jumpToPlayingOffsetPx,
                          )
                        }
                      },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Icon(
                        imageVector =
                          if (playingDirectionIsUp) Icons.Default.ArrowUpward
                          else Icons.Default.ArrowDownward,
                        contentDescription =
                          if (playingDirectionIsUp) "Scroll up to playing"
                          else "Scroll down to playing",
                        tint = CadenceTheme.colors.accent,
                        modifier = Modifier.size(14.dp),
                      )
                      Text(
                        text = "Playing",
                        color = CadenceTheme.colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
              }
            }

            // 3-slot detail top bar (48 dp Back, collapsed title, 48 dp More) + docked section tabs
            }
          }
        }
        if (!windowMetrics.useTwoPane) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                  if (isScrolledPastHero) CadenceTheme.colors.canvas else Color.Transparent
                )
          ) {
            CadenceDetailTopBar(
              title = detail.series.title,
              showCollapsedTitle = isScrolledPastHero,
              onBack = onBack,
              onSearchClick = {
                inlineSearchExpanded = !inlineSearchExpanded
                if (!inlineSearchExpanded) chapterFilter = ""
              },
              searchExpanded = inlineSearchExpanded,
              moreExpanded = showOverflowMenu,
              onMoreClick = { showOverflowMenu = true },
            )

            seriesInlineSearchPanel()
            // Docked Tabs Strip right below Safe-Area Top Bar when scrolled past hero!
            AnimatedVisibility(
              visible = isScrolledPastHero,
              enter =
                expandVertically(OshoMotion.LayoutSizeSpring) +
                  fadeIn(tween(220, easing = OshoMotion.CrispEase)),
              exit =
                shrinkVertically(tween(190, easing = OshoMotion.ExitEase)) + fadeOut(tween(150)),
            ) {
              Surface(color = lerp(BgBlack, headerTop, 0.22f)) {
                Column {
                  DetailTabsStrip(
                    tabs = dynamicTabs,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                  )
                  if (isSyncingDelta || isSearchingChannel) {
                    LinearProgressIndicator(
                      color = OshoColors.AccentPrimary,
                      trackColor = Color.Transparent,
                      modifier = Modifier.fillMaxWidth().height(2.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
      if (detail == null || isLoading || error != null) {
        CadenceIconButton(
          icon = CadenceIcons.Back,
          contentDescription = "Navigate back",
          onClick = onBack,
          modifier =
            Modifier.statusBarsPadding().padding(start = 8.dp, top = 4.dp).align(Alignment.TopStart),
        )
      }
    }
  }

  cancelDownloadCandidate?.let { ep ->
    OshoConfirmSheet(
      title = "Stop Download?",
      message = "\"${ep.title}\" is currently downloading. Do you want to stop it?",
      confirmLabel = "Stop Download",
      onConfirm = { onCancelDownload(ep) },
      onDismiss = { cancelDownloadCandidate = null },
    )
  }

  removeDownloadCandidate?.let { ep ->
    OshoConfirmSheet(
      title = "Remove Offline Download?",
      message = "Remove \"${ep.title}\" from offline storage?",
      confirmLabel = "Remove",
      onConfirm = { onToggleDownload(ep) },
      onDismiss = { removeDownloadCandidate = null },
    )
  }

  contextEpisode?.let { ep ->
    val isPlayed = progressMap[ep.slug]?.isCompleted == true
    val isDl = downloadsMap.containsKey(ep.slug)
    val isDling = downloadProgressMap.containsKey(ep.slug)
    OshoBottomSheet(
      title = "Episode Options",
      subtitle = ep.title,
      onDismiss = { contextEpisode = null },
    ) {
      OshoSheetOptionRow(
        label = "Play next in queue",
        icon = Icons.AutoMirrored.Filled.PlaylistAdd,
        onClick = {
          onPlayNextInQueue(ep)
          contextEpisode = null
        },
      )
      OshoSheetOptionRow(
        label = "Add to custom playlist",
        icon = Icons.Default.AddCircleOutline,
        onClick = {
          playlistTargetEpisodes = listOf(ep)
          contextEpisode = null
        },
      )
      OshoSheetOptionRow(
        label = "Share Talk",
        icon = Icons.Default.Share,
        onClick = {
          contextEpisode = null
          onShareEpisode(ep)
        },
      )
      OshoSheetOptionRow(
        label =
          when {
            isDling -> "Stop active download"
            isDl -> "Remove offline download"
            else -> "Download for offline"
          },
        icon = if (isDling) Icons.Default.Stop else Icons.Outlined.DownloadForOffline,
        destructive = isDling || isDl,
        onClick = {
          when {
            isDling -> cancelDownloadCandidate = ep
            else -> onToggleDownload(ep)
          }
          contextEpisode = null
        },
      )
      OshoSheetOptionRow(
        label = if (isPlayed) "Reset progress (mark unplayed)" else "Mark as played",
        icon = Icons.Default.CheckCircle,
        isSelected = isPlayed,
        onClick = {
          onMarkEpisodePlayed(ep, !isPlayed)
          contextEpisode = null
        },
      )
      val contextEpisodes = displayedEpisodes
      val epIdx = contextEpisodes.indexOfFirst { it.slug == ep.slug }
      if (epIdx > 0) {
        OshoSheetOptionRow(
          label = "Mark all ${epIdx + 1} above as played",
          icon = Icons.Default.Check,
          onClick = {
            onMarkEpisodesPlayedBulk(contextEpisodes.take(epIdx + 1), true)
            contextEpisode = null
          },
        )
      }
    }
  }

  if (showOverflowMenu && detail != null) {
    val overflowTarget = displayedEpisodes
    OshoBottomSheet(
      title = "Series Options",
      subtitle = detail.series.title,
      onDismiss = { showOverflowMenu = false },
    ) {
      val isYtChannelSeries =
        detail.series.slug.startsWith("ytch:") ||
          detail.series.sourceType == ContentSource.YOUTUBE_CHANNEL
      OshoSheetOptionRow(
        label = if (isYtChannelSeries) "Share Channel" else "Share Series",
        subtitle = "Send a direct link that opens in Cadence",
        icon = Icons.Default.Share,
        onClick = {
          showOverflowMenu = false
          onShareSeries(detail.series)
        },
      )
      OshoSheetOptionRow(
        label = "Series Rules & Intro/Outro Skip",
        subtitle = "Per-series speed & auto-skip preferences",
        icon = Icons.Default.Tune,
        isSelected =
          seriesPrefs != null &&
            (seriesPrefs.customSpeed != null ||
              seriesPrefs.introSkipSec > 0 ||
              seriesPrefs.outroSkipSec > 0),
        onClick = {
          showOverflowMenu = false
          showSeriesPrefsSheet = true
        },
      )
      OshoSheetOptionRow(
        label = if (multiSelectMode) "Exit Multi-Select" else "Select Multiple Episodes",
        subtitle = "Batch download, queue or add to playlist",
        icon = Icons.Default.CheckBox,
        isSelected = multiSelectMode,
        onClick = {
          showOverflowMenu = false
          multiSelectMode = !multiSelectMode
          if (!multiSelectMode) selectedEpisodeSlugs.clear()
        },
      )
      if (overflowTarget.size > 1) {
        OshoSheetOptionRow(
          label = "Shuffle Full List",
          icon = Icons.Default.Shuffle,
          onClick = {
            showOverflowMenu = false
            onShufflePlay(overflowTarget)
          },
        )
      }
      OshoSheetOptionRow(
        label = "Offline Download Options",
        subtitle =
          if (downloadedInSeries > 0) "$downloadedInSeries saved in this series"
          else "Download next 5, 10 or all remaining",
        icon = Icons.Outlined.DownloadForOffline,
        onClick = {
          showOverflowMenu = false
          showDownloadSheet = true
        },
      )
      if (detail.hasMoreEpisodes) {
        OshoSheetOptionRow(
          label = "Refresh Episodes",
          icon = Icons.Default.Refresh,
          onClick = {
            showOverflowMenu = false
            onLoadMoreEpisodes()
          },
        )
      }
    }
  }

  playlistTargetEpisodes?.let { targets ->
    OshoAddToPlaylistSheet(
      playlists = customPlaylists,
      onSelectPlaylist = { pid ->
        onAddEpisodesToPlaylist(pid, targets)
        multiSelectMode = false
        selectedEpisodeSlugs.clear()
      },
      onCreatePlaylist = { name ->
        onCreatePlaylistWithEpisodes(name, targets.firstOrNull())
        multiSelectMode = false
        selectedEpisodeSlugs.clear()
      },
      onDismiss = { playlistTargetEpisodes = null },
    )
  }

  if (showSeriesBookmarksSheet && detail != null) {
    OshoBottomSheet(
      title = "Series Bookmarks (${seriesBookmarks.size})",
      subtitle = detail.series.title,
      onDismiss = { showSeriesBookmarksSheet = false },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        seriesBookmarks.forEach { bm ->
          val matchedEp = detail.episodes.firstOrNull { it.slug == bm.episodeSlug }
          OshoSheetOptionRow(
            label = bm.note.ifBlank { bm.episodeTitle },
            subtitle = "${bm.episodeTitle} • ${formatDuration(bm.timestampMs)}",
            icon = Icons.Default.Bookmark,
            onClick = {
              showSeriesBookmarksSheet = false
              if (matchedEp != null) {
                onPlayEpisodeAtTimestamp(matchedEp, detail.episodes, bm.timestampMs)
              } else {
                onPlayBookmark(bm)
              }
            },
          )
        }
      }
    }
  }

  if (showDownloadSheet && detail != null) {
    val unplayedUndownloaded =
      remember(playQueueTarget, progressMap, downloadsMap) {
        playQueueTarget.filter {
          progressMap[it.slug]?.isCompleted != true && !downloadsMap.containsKey(it.slug)
        }
      }
    val downloadedInThisSeries =
      remember(detail.episodes, downloadsMap) {
        detail.episodes.filter { downloadsMap.containsKey(it.slug) }
      }
    OshoBottomSheet(
      title = "Offline Downloads",
      subtitle = detail.series.title,
      onDismiss = { showDownloadSheet = false },
    ) {
      if (unplayedUndownloaded.isNotEmpty()) {
        val batch5 = unplayedUndownloaded.take(5)
        OshoSheetOptionRow(
          label =
            if (unplayedUndownloaded.size <= 5) "Download Remaining (${batch5.size})"
            else "Download Next 5 Unplayed",
          subtitle = "Queues upcoming chapters not yet played",
          icon = Icons.Outlined.DownloadForOffline,
          onClick = {
            showDownloadSheet = false
            onDownloadNextFive(playQueueTarget)
          },
        )
        if (unplayedUndownloaded.size > 5) {
          val batch10 = unplayedUndownloaded.take(10)
          OshoSheetOptionRow(
            label = "Download Next ${batch10.size} Unplayed",
            subtitle = "Great for long commutes & offline travel",
            icon = Icons.Outlined.DownloadForOffline,
            onClick = {
              showDownloadSheet = false
              onDownloadSelected(batch10)
            },
          )
        }
        if (unplayedUndownloaded.size > 10) {
          OshoSheetOptionRow(
            label = "Download All Unplayed (${unplayedUndownloaded.size})",
            subtitle = "Downloads every unplayed item in this list",
            icon = Icons.Default.DownloadDone,
            onClick = {
              showDownloadSheet = false
              onDownloadSelected(unplayedUndownloaded)
            },
          )
        }
      } else {
        OshoSheetOptionRow(
          label = "All unplayed episodes are already downloaded",
          icon = Icons.Default.DownloadDone,
          isSelected = true,
          onClick = { showDownloadSheet = false },
        )
      }
      if (downloadedInThisSeries.isNotEmpty()) {
        OshoSheetOptionRow(
          label = "Remove ${downloadedInThisSeries.size} Downloaded",
          subtitle = "Frees local storage for this series",
          icon = Icons.Default.DeleteOutline,
          destructive = true,
          onClick = {
            showDownloadSheet = false
            removeBatchDownloadsCandidate = downloadedInThisSeries
          },
        )
      }
    }
  }

  removeBatchDownloadsCandidate?.let { batch ->
    OshoConfirmSheet(
      title = "Remove Downloaded Files?",
      message = "Remove ${batch.size} downloaded episodes from this device?",
      confirmLabel = "Remove ${batch.size}",
      destructive = true,
      onConfirm = {
        batch.forEach { onToggleDownload(it) }
        removeBatchDownloadsCandidate = null
      },
      onDismiss = { removeBatchDownloadsCandidate = null },
    )
  }

  if (showSortSheet && detail != null) {
    val total = detail.episodes.size
    val seq = isSequentialSeries && total > 1
    OshoBottomSheet(
      title = "Sort & Order",
      subtitle = detail.series.title,
      onDismiss = { showSortSheet = false },
    ) {
      listOf(
          Triple(
            SeriesSortOrder.DEFAULT_ORDER,
            if (seq) "1 to $total (Original Order)" else "Newest First",
            "Standard listening sequence",
          ),
          Triple(
            SeriesSortOrder.REVERSE_ORDER,
            if (seq) "$total to 1 (Reverse Order)" else "Oldest First",
            "Flip chapter or release direction",
          ),
          Triple(
            SeriesSortOrder.IN_PROGRESS_FIRST,
            "In Progress First",
            "Active talks you started appear at top",
          ),
          Triple(
            SeriesSortOrder.UNPLAYED_FIRST,
            "Unplayed First",
            "Keep finished talks below unplayed ones",
          ),
          Triple(
            SeriesSortOrder.SHORTEST_FIRST,
            "Shortest First",
            "Quickest duration talks at top",
          ),
          Triple(SeriesSortOrder.LONGEST_FIRST, "Longest First", "Deep-dive sessions first"),
        )
        .forEach { (option, title, sub) ->
          OshoSheetOptionRow(
            label = title,
            subtitle = sub,
            icon = Icons.Default.SwapVert,
            isSelected = sortOrder == option,
            onClick = {
              sortOrder = option
              showSortSheet = false
            },
          )
        }
    }
  }

  if (showJumpSheet && detail != null) {
    val ranges =
      remember(displayedEpisodes.size, sortOrder) {
        computeSmartSectionRanges(
          total = displayedEpisodes.size,
          reversed = sortOrder == SeriesSortOrder.REVERSE_ORDER,
        )
      }
    OshoBottomSheet(
      title = "Jump to Section",
      subtitle = "${displayedEpisodes.size} items in current list",
      onDismiss = { showJumpSheet = false },
    ) {
      if (currentItemIdx >= 0) {
        OshoSheetOptionRow(
          label = "Jump to Currently Playing (#${currentItemIdx + 1})",
          icon = Icons.Default.GraphicEq,
          isSelected = true,
          onClick = {
            showJumpSheet = false
            scope.launch {
              listState.animateScrollToItem((currentItemIdx + headerItemOffset).coerceAtLeast(0))
            }
          },
        )
        Spacer(modifier = Modifier.height(6.dp))
      }
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ranges.chunked(3).forEach { rowChunks ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            rowChunks.forEach { (startIdx, label) ->
              Surface(
                color = OshoColors.SurfaceElevatedL2,
                shape = RoundedCornerShape(10.dp),
                border =
                  androidx.compose.foundation.BorderStroke(0.7.dp, OshoColors.DividerHairline),
                modifier =
                  Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).oshoPressClickable(
                    pressedScale = 0.94f
                  ) {
                    showJumpSheet = false
                    scope.launch {
                      listState.animateScrollToItem((startIdx + headerItemOffset).coerceAtLeast(0))
                    }
                  },
              ) {
                Box(
                  modifier = Modifier.padding(vertical = 12.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = label,
                    color = OshoColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = OshoTypography.tabular,
                  )
                }
              }
            }
            repeat(3 - rowChunks.size) { Spacer(modifier = Modifier.weight(1f)) }
          }
        }
      }
    }
  }

  if (showSeriesPrefsSheet && detail != null) {
    val prefs = seriesPrefs ?: SeriesPlaybackPrefsEntity(seriesSlug = detail.series.slug)
    OshoBottomSheet(
      title = "Series Playback Rules",
      subtitle = detail.series.title,
      onDismiss = { showSeriesPrefsSheet = false },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            "Per-Series Speed",
            color = OshoColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf<Float?>(null, 0.9f, 1.0f, 1.25f, 1.5f, 1.75f).forEach { spd ->
              val sel =
                (spd == null && prefs.customSpeed == null) ||
                  (spd != null &&
                    prefs.customSpeed != null &&
                    kotlin.math.abs(prefs.customSpeed - spd) < 0.01f)
              OshoSelectableChip(
                label = if (spd == null) "Default" else "${spd}x",
                selected = sel,
                tabular = true,
                onClick = { onUpdateSeriesPrefs { it.copy(customSpeed = spd) } },
              )
            }
          }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            "Skip Intro / Outro (Seconds)",
            color = OshoColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(0, 15, 30, 45).forEach { s ->
              OshoSelectableChip(
                label = if (s == 0) "Intro Off" else "In +${s}s",
                selected = prefs.introSkipSec == s,
                tabular = true,
                onClick = { onUpdateSeriesPrefs { it.copy(introSkipSec = s) } },
              )
            }
          }
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(0, 15, 30, 60).forEach { s ->
              OshoSelectableChip(
                label = if (s == 0) "Outro Off" else "Out -${s}s",
                selected = prefs.outroSkipSec == s,
                tabular = true,
                onClick = { onUpdateSeriesPrefs { it.copy(outroSkipSec = s) } },
              )
            }
          }
        }
        Row(
          modifier =
            Modifier.fillMaxWidth().clickable {
              onUpdateSeriesPrefs { it.copy(notifyNewEpisodes = !it.notifyNewEpisodes) }
            },
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Notify Me of New Uploads",
              color = OshoColors.TextPrimary,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
            )
            Text("Send local alerts when new talks appear", style = OshoTypography.meta)
          }
          Switch(
            checked = prefs.notifyNewEpisodes,
            onCheckedChange = { checked ->
              onUpdateSeriesPrefs { it.copy(notifyNewEpisodes = checked) }
            },
            colors = oshoSwitchColors(),
          )
        }
        Row(
          modifier =
            Modifier.fillMaxWidth().clickable {
              onUpdateSeriesPrefs { it.copy(autoDownloadNext = !it.autoDownloadNext) }
            },
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Auto-Download Next Episodes",
              color = OshoColors.TextPrimary,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
            )
            Text("Automatically fetch upcoming tracks offline", style = OshoTypography.meta)
          }
          Switch(
            checked = prefs.autoDownloadNext,
            onCheckedChange = { checked ->
              onUpdateSeriesPrefs { it.copy(autoDownloadNext = checked) }
            },
            colors = oshoSwitchColors(),
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
      }
    }
  }
}

private fun formatSubscriberCountText(count: Long): String {
  if (count <= 0L) return ""
  return when {
    count >= 1_000_000L -> "%.1fM subscribers".format(count / 1_000_000f)
    count >= 1_000L -> "%.0fK subscribers".format(count / 1_000f)
    else -> "$count subscribers"
  }
}

@Composable
private fun LiveEpisodeProgressStrip(
  isCurrent: Boolean,
  staticRatio: Float,
  playbackTicks: StateFlow<PlaybackTickState>,
) {
  val ratio =
    if (isCurrent) {
      val ticks by playbackTicks.collectAsStateWithLifecycle()
      if (ticks.durationMs > 0L) (ticks.positionMs.toFloat() / ticks.durationMs).coerceIn(0f, 1f)
      else staticRatio
    } else staticRatio
  val clamped = ratio.coerceIn(0f, 1f)
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(3.dp)
        .clip(CircleShape)
        .background(Color.White.copy(alpha = 0.14f))
        .drawBehind {
          drawRect(
            color = OshoColors.AccentGlow,
            size = androidx.compose.ui.geometry.Size(size.width * clamped, size.height),
          )
        }
  )
}

private enum class SeriesSortOrder {
  DEFAULT_ORDER,
  REVERSE_ORDER,
  IN_PROGRESS_FIRST,
  UNPLAYED_FIRST,
  SHORTEST_FIRST,
  LONGEST_FIRST,
}

private fun filterAndSortEpisodes(
  episodes: List<DiscourseEpisode>,
  chapterMode: Int,
  query: String,
  sortOrder: SeriesSortOrder,
  progressMap: Map<String, PlaybackProgressEntity>,
  downloadsMap: Map<String, DownloadEntity>,
): List<DiscourseEpisode> {
  if (episodes.isEmpty()) return emptyList()
  val filtered =
    episodes
      .distinctBy { it.slug }
      .filter { ep ->
        val matchesMode =
          when (chapterMode) {
            1 -> progressMap[ep.slug]?.isCompleted != true
            2 -> downloadsMap.containsKey(ep.slug)
            else -> true
          }
        val matchesQ =
          query.isBlank() ||
            ep.title.lowercase().contains(query) ||
            ep.language.lowercase().contains(query) ||
            ep.index.toString() == query
        matchesMode && matchesQ
      }
  return when (sortOrder) {
    SeriesSortOrder.DEFAULT_ORDER -> filtered
    SeriesSortOrder.REVERSE_ORDER -> filtered.reversed()
    SeriesSortOrder.IN_PROGRESS_FIRST ->
      filtered.sortedWith(
        compareBy<DiscourseEpisode> { ep ->
            val p = progressMap[ep.slug]
            when {
              p != null && !p.isCompleted && p.positionMs > 0L -> 0
              p == null || !p.isCompleted -> 1
              else -> 2
            }
          }
          .thenByDescending { ep -> progressMap[ep.slug]?.lastPlayedAt ?: 0L }
          .thenBy { ep -> ep.index }
      )
    SeriesSortOrder.UNPLAYED_FIRST ->
      filtered.sortedWith(
        compareBy<DiscourseEpisode> { ep ->
            if (progressMap[ep.slug]?.isCompleted == true) 1 else 0
          }
          .thenBy { ep -> ep.index }
      )
    SeriesSortOrder.SHORTEST_FIRST ->
      filtered.sortedWith(
        compareBy<DiscourseEpisode> { if (it.durationMs > 0L) 0 else 1 }
          .thenBy { it.durationMs }
          .thenBy { it.index }
      )
    SeriesSortOrder.LONGEST_FIRST ->
      filtered.sortedWith(
        compareByDescending<DiscourseEpisode> { it.durationMs }.thenBy { it.index }
      )
  }
}

private fun SeriesSortOrder.shortLabel(isSequential: Boolean, totalCount: Int): String =
  when (this) {
    SeriesSortOrder.DEFAULT_ORDER ->
      if (isSequential && totalCount > 1) "1–$totalCount" else "Newest"
    SeriesSortOrder.REVERSE_ORDER ->
      if (isSequential && totalCount > 1) "$totalCount–1" else "Oldest"
    SeriesSortOrder.IN_PROGRESS_FIRST -> "Active"
    SeriesSortOrder.UNPLAYED_FIRST -> "Unplayed"
    SeriesSortOrder.SHORTEST_FIRST -> "Shortest"
    SeriesSortOrder.LONGEST_FIRST -> "Longest"
  }

private fun computeSmartSectionRanges(
  total: Int,
  reversed: Boolean,
  step: Int = 30,
): List<Pair<Int, String>> {
  if (total <= 0) return emptyList()
  val boundaries = mutableListOf<IntRange>()
  var idx = 0
  while (idx < total) {
    val remainingAfter = total - (idx + step)
    // Avoid trailing 1- or tiny-item orphan pills (like "91–91") by folding remainders < 12 into
    // the prior chunk
    val endExclusive = if (remainingAfter in 1..11) total else minOf(idx + step, total)
    boundaries.add(idx until endExclusive)
    idx = endExclusive
  }
  return boundaries.map { range ->
    val label =
      if (reversed) {
        val hi = total - range.first
        val lo = (total - range.last).coerceAtLeast(1)
        "$hi–$lo"
      } else {
        "${range.first + 1}–${range.last + 1}"
      }
    range.first to label
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailFilterSortRow(
  sortOrder: SeriesSortOrder,
  chapterMode: Int,
  isSequential: Boolean = false,
  totalCount: Int = 0,
  showJumpControl: Boolean = false,
  hasDownloads: Boolean = true,
  isLoadingMore: Boolean = false,
  bookmarkCount: Int = 0,
  onOpenSort: () -> Unit,
  onOpenJump: () -> Unit,
  onOpenBookmarks: () -> Unit = {},
  onSelectMode: (Int) -> Unit,
) {
  val sortText = sortOrder.shortLabel(isSequential, totalCount)
  val isCustomSort = sortOrder != SeriesSortOrder.DEFAULT_ORDER
  val segments =
    if (hasDownloads) listOf("All", "Unplayed", "Offline") else listOf("All", "Unplayed")

  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        segments.forEachIndexed { idx, label ->
          val selected = chapterMode == idx
          val tabShape = RoundedCornerShape(999.dp)
          Box(
            modifier =
              Modifier.defaultMinSize(minHeight = 38.dp)
                .clip(tabShape)
                .background(if (selected) OshoColors.SurfaceControlTint else Color.Transparent)
                .oshoPressClickable(pressedScale = 0.94f) { onSelectMode(idx) }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = label,
              color = if (selected) Color.White else OshoColors.TextSecondary,
              fontSize = 12.5.sp,
              fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
              maxLines = 1,
              softWrap = false,
            )
          }
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (bookmarkCount > 0) {
          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .oshoPressClickable(pressedScale = 0.93f) { onOpenBookmarks() }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Bookmark,
              contentDescription = "Series Bookmarks",
              tint = Color.White,
              modifier = Modifier.size(13.dp),
            )
            Text(
              text = "$bookmarkCount",
              color = Color.White,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              style = OshoTypography.tabular,
            )
          }
        }
        if (showJumpControl) {
          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(8.dp))
                .oshoPressClickable(pressedScale = 0.93f) { onOpenJump() }
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
              contentDescription = "Jump to section",
              tint = OshoColors.TextSecondary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Jump",
              color = OshoColors.TextSecondary,
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              softWrap = false,
            )
          }
        }

        if (isLoadingMore) {
          CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            color = OshoColors.AccentGlow,
            strokeWidth = 1.8.dp,
          )
        }

        Row(
          modifier =
            Modifier.defaultMinSize(minHeight = 38.dp)
              .clip(RoundedCornerShape(8.dp))
              .oshoPressClickable(pressedScale = 0.98f, hapticOnTap = false, onClick = onOpenSort)
              .padding(horizontal = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            Icons.Default.SwapVert,
            contentDescription = "Sort options",
            tint = if (isCustomSort) Color.White else OshoColors.TextSecondary,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = sortText,
            color = if (isCustomSort) Color.White else OshoColors.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (isCustomSort) FontWeight.SemiBold else FontWeight.Medium,
            style = OshoTypography.tabular,
            maxLines = 1,
            softWrap = false,
          )
          Icon(
            imageVector = Icons.Default.ExpandMore,
            contentDescription = null,
            tint = OshoColors.TextSecondary,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun DetailTabsStrip(tabs: List<String>, selectedTab: Int, onSelectTab: (Int) -> Unit) {
  val tabBounds =
    remember(tabs.size) {
      mutableStateListOf<Pair<Float, Float>>().apply { repeat(tabs.size) { add(0f to 0f) } }
    }
  val density = LocalDensity.current
  val scrollState = rememberScrollState()
  val safeSelected = selectedTab.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
  val targetBound = tabBounds.getOrNull(safeSelected) ?: (0f to 0f)
  val indicatorXPx by
    animateFloatAsState(
      targetValue = targetBound.first,
      animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
      label = "tab_ind_x",
    )
  val indicatorWPx by
    animateFloatAsState(
      targetValue = targetBound.second,
      animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
      label = "tab_ind_w",
    )

  Column(modifier = Modifier.fillMaxWidth()) {
    Box(
      modifier =
        Modifier.fillMaxWidth().horizontalScroll(scrollState).drawBehind {
          val w = indicatorWPx
          if (w > 0f) {
            val h = 3.dp.toPx()
            val radius = h * 0.5f
            drawRoundRect(
              color = OshoColors.AccentGlow,
              topLeft = androidx.compose.ui.geometry.Offset(indicatorXPx, size.height - h),
              size = androidx.compose.ui.geometry.Size(w, h),
              cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
            )
          }
        }
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        tabs.forEachIndexed { idx, label ->
          val isSel = selectedTab == idx
          val labelColor by
            animateColorAsState(
              targetValue = if (isSel) Color.White else TextSecondary,
              animationSpec = tween(200),
              label = "tab_lbl_col_$idx",
            )
          val tabInteraction = remember { MutableInteractionSource() }
          Box(
            modifier =
              Modifier.onGloballyPositioned { coords ->
                  val x = coords.positionInParent().x + with(density) { 18.dp.toPx() }
                  val w = coords.size.width.toFloat()
                  if (idx in tabBounds.indices && tabBounds[idx] != (x to w)) {
                    tabBounds[idx] = x to w
                  }
                }
                .clickable(interactionSource = tabInteraction, indication = null) {
                  onSelectTab(idx)
                }
                .padding(top = 8.dp, bottom = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = label,
              color = labelColor,
              fontSize = 14.sp,
              fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
  }
}

@Composable
private fun ContextOptionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 22.dp, vertical = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(icon, contentDescription = null, tint = GlacierSky, modifier = Modifier.size(20.dp))
    Spacer(modifier = Modifier.width(14.dp))
    Text(label, color = GlacierWhite, fontSize = 15.sp)
  }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun SeriesDetailScreenPreview() {
  val sampleSeries =
    DiscourseSeries("sample-discourse-01", "Inner Silence 01-12", "hindi", 12, null)
  val sampleEpisodes =
    listOf(
      DiscourseEpisode(
        "sample-ep-01",
        "sample-discourse-01",
        "Inner Silence 01-12",
        "Inner Silence 01",
        1,
        "01:39:34",
        5_974_000L,
        "",
        null,
      ),
      DiscourseEpisode(
        "sample-ep-02",
        "sample-discourse-01",
        "Inner Silence 01-12",
        "Inner Silence 02",
        2,
        "01:32:10",
        5_530_000L,
        "",
        null,
      ),
    )
  CadenceTheme {
    SeriesDetailScreen(
      detail = SeriesDetailResult(sampleSeries, sampleEpisodes),
      isLoading = false,
      error = null,
      currentEpisodeSlug = "sample-ep-01",
      isSeriesSaved = true,
      progressMap =
        mapOf(
          "sample-ep-01" to
            PlaybackProgressEntity(
              "sample-ep-01",
              "sample-discourse-01",
              "Inner Silence 01-12",
              "Inner Silence 01",
              null,
              "",
              1_800_000L,
              5_974_000L,
            )
        ),
      downloadsMap = emptyMap(),
      downloadProgressMap = emptyMap(),
      onBack = {},
      onPlayEpisode = { _, _ -> },
      onToggleDownload = {},
      onDownloadNextFive = {},
      onToggleSaveSeries = {},
      onPlayNextInQueue = {},
      onMarkEpisodePlayed = { _, _ -> },
    )
  }
}
