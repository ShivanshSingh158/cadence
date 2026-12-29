@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, FlowPreview::class)

package echo.music.iad1tya.ui.screens.podcast

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.core.net.toUri
import echo.music.iad1tya.LocalDownloadUtil
import echo.music.iad1tya.playback.ExoDownloadService
import echo.music.iad1tya.podcast.PodcastPlayerLauncher
import echo.music.iad1tya.ui.player.podcast.PodcastMediaMode
import echo.music.iad1tya.utils.SavedEpisodesStore
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import coil3.compose.AsyncImage
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ThumbnailCornerRadius
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.podcast.PodcastFeedAutoplayController
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.NavigationTitle
import echo.music.iad1tya.ui.component.rememberEpisodesInProgress
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.viewmodels.PodcastFeedBlock
import echo.music.iad1tya.viewmodels.PodcastsViewModel
import kotlin.math.abs
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@Composable
fun PodcastsScreen(
  navController: NavController,
  viewModel: PodcastsViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val playerConnection = LocalPlayerConnection.current
  val coroutineScope = rememberCoroutineScope()

  val podcasts by viewModel.podcasts.collectAsStateWithLifecycle()
  val feedBlocks by viewModel.feedBlocks.collectAsStateWithLifecycle()
  val activeFilter by viewModel.activeFilter.collectAsStateWithLifecycle()
  val isCaughtUp by viewModel.isCaughtUp.collectAsStateWithLifecycle()
  val isOfflineCachedFeed by viewModel.isOfflineCachedFeed.collectAsStateWithLifecycle()
  val authBannerState by viewModel.authBannerState.collectAsStateWithLifecycle()
  val partialTimeoutCount by viewModel.partialTimeoutCount.collectAsStateWithLifecycle()
  val verifiedChannels by viewModel.verifiedChannels.collectAsStateWithLifecycle()
  val channelAvatars by viewModel.channelAvatars.collectAsStateWithLifecycle()
  val unreadShowIds by viewModel.unreadShowIds.collectAsStateWithLifecycle()
  val savedEpisodeIds by viewModel.savedEpisodeIds.collectAsStateWithLifecycle()
  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
  val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
  val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
  val loadMoreError by viewModel.loadMoreError.collectAsStateWithLifecycle()
  val paginationExhausted by viewModel.paginationExhausted.collectAsStateWithLifecycle()
  val episodesInProgress = rememberEpisodesInProgress(limit = 30)
  val database = echo.music.iad1tya.LocalDatabase.current
  val downloadUtil = LocalDownloadUtil.current
  val allDownloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val savedRecords by viewModel.savedEpisodeRecords.collectAsStateWithLifecycle()
  val rootShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val showContinueListeningSheet = remember { androidx.compose.runtime.mutableStateOf(false) }
  var optionsSheetTarget by remember { mutableStateOf<SongItem?>(null) }
  var detailsSheetTarget by remember { mutableStateOf<SongItem?>(null) }
  var showVideoHubSignInSheet by remember { mutableStateOf(false) }
  val videoHubAuthState by echo.music.iad1tya.videohub.VideoHubRepository.authState.collectAsStateWithLifecycle()
  val videoHubHomeFeed by echo.music.iad1tya.videohub.VideoHubRepository.homeFeed.collectAsStateWithLifecycle()
  val videoHubLoadingMore by echo.music.iad1tya.videohub.VideoHubRepository.isLoadingMore.collectAsStateWithLifecycle()
  val videoHubStatusBanner by echo.music.iad1tya.videohub.VideoHubRepository.statusBanner.collectAsStateWithLifecycle()
  val musicCookiePref by echo.music.iad1tya.utils.rememberPreference(
    echo.music.iad1tya.constants.InnerTubeCookieKey,
    defaultValue = "",
  )
  val musicDataSyncIdPref by echo.music.iad1tya.utils.rememberPreference(
    echo.music.iad1tya.constants.DataSyncIdKey,
    defaultValue = "",
  )
  val effectiveMusicCookie =
    musicCookiePref.takeIf { it.isNotBlank() } ?: com.music.innertube.YouTube.cookie.orEmpty()
  val hasMusicCookie = effectiveMusicCookie.contains("SAPISID")
  val musicCookieKey =
    remember(effectiveMusicCookie, musicDataSyncIdPref) {
      if (hasMusicCookie) {
        "${musicDataSyncIdPref.ifBlank { com.music.innertube.YouTube.dataSyncId.orEmpty() }}|${effectiveMusicCookie.take(64)}"
      } else {
        ""
      }
    }
  val canShowYtHome =
    hasMusicCookie || videoHubAuthState is echo.music.iad1tya.videohub.VideoHubAuthState.SignedIn
  val hasRealYtHomeFeed =
    canShowYtHome && videoHubHomeFeed?.items?.isNotEmpty() == true
  val topicChips = videoHubHomeFeed?.chips.orEmpty()
  val showTopicChipsRow =
    activeFilter == echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL &&
      canShowYtHome &&
      topicChips.isNotEmpty()

  var lastLoadedMusicCookieKey by remember { mutableStateOf<String?>(null) }
  var videoHubSubsPage by remember { mutableStateOf<echo.music.iad1tya.videohub.VideoHubFeedPage?>(null) }
  var videoHubWatchLaterPage by remember { mutableStateOf<echo.music.iad1tya.videohub.VideoHubFeedPage?>(null) }
  LaunchedEffect(videoHubAuthState, activeFilter, musicCookieKey) {
    val accountChanged = lastLoadedMusicCookieKey != null && lastLoadedMusicCookieKey != musicCookieKey
    if (accountChanged) {
      videoHubSubsPage = null
      videoHubWatchLaterPage = null
    }
    if (canShowYtHome) {
      when (activeFilter) {
        echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL ->
          if (videoHubHomeFeed == null || accountChanged || videoHubHomeFeed?.source == echo.music.iad1tya.videohub.VideoHubFeedSource.TV_HOME_FALLBACK && hasMusicCookie) {
            lastLoadedMusicCookieKey = musicCookieKey
            echo.music.iad1tya.videohub.VideoHubRepository.loadHomeFeed(forceRefresh = accountChanged)
          }
        echo.music.iad1tya.viewmodels.PodcastFeedFilter.SUBSCRIPTIONS ->
          if (videoHubSubsPage == null || accountChanged) {
            lastLoadedMusicCookieKey = musicCookieKey
            videoHubSubsPage = echo.music.iad1tya.videohub.VideoHubRepository.fetchSubscriptions()
          }
        echo.music.iad1tya.viewmodels.PodcastFeedFilter.SAVED ->
          if (videoHubWatchLaterPage == null || accountChanged) {
            lastLoadedMusicCookieKey = musicCookieKey
            videoHubWatchLaterPage = echo.music.iad1tya.videohub.VideoHubRepository.fetchWatchLater()
          }
        else -> Unit
      }
    }
  }
  // Manage Following moved to dedicated ManageFollowingScreen ("manage_following").

  val autoplayController =
    remember(context, playerConnection) {
      PodcastFeedAutoplayController(
        context = context.applicationContext,
        onRequestPauseMainPlayer = { playerConnection?.service?.pauseForInAppPreview() },
        onRequestResumeMainPlayer = { playerConnection?.service?.resumeAfterInAppPreview() },
      )
    }
  val activeVideoId by autoplayController.activeVideoId.collectAsStateWithLifecycle()
  val isMuted by autoplayController.isMuted.collectAsStateWithLifecycle()
  val isFirstFrameRendered by autoplayController.isFirstFrameRendered.collectAsStateWithLifecycle()
  val autoplayEnabled by autoplayController.autoplayEnabled.collectAsStateWithLifecycle()
  val autoplayMode by autoplayController.autoplayMode.collectAsStateWithLifecycle()
  val snackbarHostState = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current

  // Lifecycle-safe pause / resume / release for the single shared ExoPlayer
  DisposableEffect(lifecycleOwner, autoplayController) {
    val observer =
      LifecycleEventObserver { _, event ->
        when (event) {
          Lifecycle.Event.ON_PAUSE,
          Lifecycle.Event.ON_STOP -> autoplayController.pause()
          Lifecycle.Event.ON_RESUME -> autoplayController.resume()
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      autoplayController.release()
    }
  }

  val lazyListState = rememberLazyListState()
  var userManuallyScrolled by remember { mutableStateOf(false) }

  LaunchedEffect(lazyListState) {
    snapshotFlow { lazyListState.isScrollInProgress }
      .distinctUntilChanged()
      .collect { scrolling ->
        if (scrolling) userManuallyScrolled = true
      }
  }

  // Prevent Compose LazyColumn from anchoring on "Saved for later" when Following / Continue listening
  // hydrate asynchronously above it on cold open (only before the user starts scrolling).
  LaunchedEffect(podcasts.isNotEmpty(), episodesInProgress.isNotEmpty()) {
    if (!userManuallyScrolled && !lazyListState.isScrollInProgress && lazyListState.firstVisibleItemIndex > 0) {
      lazyListState.scrollToItem(0)
    }
  }

  // Feed scroll state to ViewModel (freezes top hero to kill scroll yank) and autoplay controller (pauses decoding on fling).
  LaunchedEffect(lazyListState) {
    snapshotFlow {
      Triple(
        lazyListState.firstVisibleItemIndex > 0 || lazyListState.firstVisibleItemScrollOffset > 120,
        lazyListState.firstVisibleItemIndex,
        lazyListState.firstVisibleItemScrollOffset,
      )
    }
      .distinctUntilChanged()
      .collect { (scrolled, idx, off) ->
        viewModel.setUserScrolledDown(scrolled, idx, off)
      }
  }

  LaunchedEffect(lazyListState, autoplayController) {
    snapshotFlow { lazyListState.isScrollInProgress }
      .distinctUntilChanged()
      .collect { scrolling ->
        autoplayController.onScrollStateChanged(scrolling)
      }
  }

  DisposableEffect(Unit) {
    onDispose { viewModel.persistFeedUiStateNow() }
  }
  val pullRefreshState = rememberPullToRefreshState()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTop =
    backStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)?.collectAsStateWithLifecycle()

  LaunchedEffect(scrollToTop?.value) {
    if (scrollToTop?.value == true) {
      lazyListState.animateScrollToItem(0)
      backStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  LaunchedEffect(Unit) {
    // Coalesced: Wave 1 populates unread dots & followed episodes directly (no duplicate 20-channel RSS storm!).
    viewModel.loadPodcastSections()
  }

  // Truly never-ending scroll trigger: re-evaluate as feedBlocks grows so short/appended feeds never stall
  val useLegacyFeedOnAll =
    !(activeFilter == echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL && hasRealYtHomeFeed)
  LaunchedEffect(lazyListState, feedBlocks.size, useLegacyFeedOnAll) {
    if (!useLegacyFeedOnAll) return@LaunchedEffect
    snapshotFlow {
      val lastIndex = lazyListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
      val total = lazyListState.layoutInfo.totalItemsCount
      total >= 2 && lastIndex >= total - 5
    }
      .distinctUntilChanged()
      .collect { nearEnd ->
        if (nearEnd && !isLoadingMore && !loadMoreError && !paginationExhausted) {
          viewModel.loadMorePodcastSections()
        }
      }
  }

  // Single-card inline video autoplay: pick the HeroEpisodeCard closest to viewport center
  val isShortHeightAutoplay = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current.isShortHeight
  LaunchedEffect(lazyListState, feedBlocks, autoplayEnabled, isShortHeightAutoplay) {
    if (!autoplayEnabled) {
      autoplayController.stop()
      return@LaunchedEffect
    }
    snapshotFlow {
      val layoutInfo = lazyListState.layoutInfo
      val viewportStart = layoutInfo.viewportStartOffset + layoutInfo.beforeContentPadding
      val viewportEnd = (layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding).coerceAtLeast(viewportStart + 1)
      val viewportCenter = (viewportStart + viewportEnd) / 2f
      val minVisibleRatio = if (isShortHeightAutoplay) 0.45f else 0.65f

      layoutInfo.visibleItemsInfo
        .filter { itemInfo -> itemInfo.contentType == "hero_episode" }
        .mapNotNull { itemInfo ->
          val itemStart = itemInfo.offset
          val itemEnd = itemInfo.offset + itemInfo.size
          val visibleHeight = (minOf(itemEnd, viewportEnd) - maxOf(itemStart, viewportStart)).coerceAtLeast(0)
          val visibleRatio = if (itemInfo.size > 0) visibleHeight.toFloat() / itemInfo.size else 0f
          if (visibleRatio < minVisibleRatio) return@mapNotNull null
          val centerDist = abs((itemStart + itemEnd) / 2f - viewportCenter)
          (itemInfo.key as? String) to centerDist
        }
        .minByOrNull { it.second }
        ?.first
    }
      .distinctUntilChanged()
      .debounce(250L)
      .collect { centeredKey ->
        val videoId =
          centeredKey?.let { key ->
            when {
              key.startsWith("yt_home_") -> key.removePrefix("yt_home_")
              key.startsWith("yt_sub_") -> key.removePrefix("yt_sub_")
              else ->
                feedBlocks
                  .firstOrNull { it.key == key }
                  ?.let { (it as? PodcastFeedBlock.HeroEpisodeCard)?.item?.id }
            }
          }
        if (videoId != null) {
          val savedPos = PodcastProgress.get(videoId)?.positionMs ?: 0L
          autoplayController.activate(videoId = videoId, startPositionMs = savedPos)
        } else {
          autoplayController.pause()
        }
      }
  }

  val playEpisodeAudio: (SongItem, String, List<SongItem>) -> Unit = { item, queueTitle, queue ->
    PodcastPlayerLauncher.openEpisode(
      playerConnection = playerConnection,
      item = item,
      mode = PodcastMediaMode.AUDIO,
      queueItems = queue.ifEmpty { listOf(item) },
      queueTitle = queueTitle,
      autoplayController = autoplayController,
      showBrowseId = verifiedChannels[item.id]?.channelId ?: item.artists.firstOrNull()?.id,
      showTitle = verifiedChannels[item.id]?.cleanName ?: item.artists.firstOrNull()?.name,
    )
  }

  val watchEpisodeVideo: (SongItem, String, List<SongItem>?, Boolean) -> Unit = { item, queueTitle, queueOverride, isOfflineAudioOnly ->
    val feedEpisodes =
      queueOverride?.ifEmpty { null }
        ?: feedBlocks.filterIsInstance<PodcastFeedBlock.HeroEpisodeCard>().map { it.item }
          .ifEmpty { listOf(item) }
    PodcastPlayerLauncher.openEpisode(
      playerConnection = playerConnection,
      item = item,
      mode = PodcastMediaMode.VIDEO,
      queueItems = feedEpisodes,
      queueTitle = queueTitle,
      autoplayController = autoplayController,
      showBrowseId = verifiedChannels[item.id]?.channelId ?: item.artists.firstOrNull()?.id,
      showTitle = verifiedChannels[item.id]?.cleanName ?: item.artists.firstOrNull()?.name,
      isOfflineDownloadedAudioOnly = isOfflineAudioOnly,
    )
  }

  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val toggleEpisodeDownload: (SongItem, Int?) -> Unit = { item, currentDlState ->
    when (currentDlState) {
      Download.STATE_COMPLETED,
      Download.STATE_DOWNLOADING,
      Download.STATE_QUEUED -> {
        downloadCoordinator.removeTrackDownloads(listOf(item.id))
        echo.music.iad1tya.ui.component.showCadenceFeedback(
          message = if (currentDlState == Download.STATE_COMPLETED) "Removed download" else "Cancelled download",
          snackbarHostState = snackbarHostState,
          scope = coroutineScope,
          context = context,
        )
      }
      else -> {
        downloadCoordinator.enqueueTrackItems(
          listOf(item),
          collectionType = echo.music.iad1tya.db.entities.PinnedDownloadEntity.TYPE_PODCAST,
        )
        echo.music.iad1tya.ui.component.showCadenceFeedback(
          message =
            if (currentDlState == Download.STATE_FAILED || currentDlState == Download.STATE_STOPPED) "Retrying download…"
            else "Downloading episode…",
          snackbarHostState = snackbarHostState,
          scope = coroutineScope,
          context = context,
        )
      }
    }
  }

  val layoutDirection = LocalLayoutDirection.current
  val playerAwarePadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val stickyChromeHeight = if (showTopicChipsRow) 132.dp else 92.dp
  val podcastsContentPadding =
    PaddingValues(
      start = playerAwarePadding.calculateStartPadding(layoutDirection),
      top = statusBarTop + stickyChromeHeight + 8.dp,
      end = playerAwarePadding.calculateEndPadding(layoutDirection),
      bottom = playerAwarePadding.calculateBottomPadding(),
    )
  val headerScrollFractionProvider: () -> Float =
    remember(lazyListState) {
      {
        if (lazyListState.firstVisibleItemIndex > 0) 1f
        else (lazyListState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
      }
    }
  val configuration = LocalConfiguration.current
  val newFromFollowingCardWidth = if (configuration.screenWidthDp <= 400) 236.dp else 248.dp
  val podcastAccountDrawer = echo.music.iad1tya.ui.screens.home.LocalAccountDrawer.current
  val podcastAccountName by
    echo.music.iad1tya.utils.rememberPreference(
      echo.music.iad1tya.constants.AccountNameKey,
      defaultValue = "",
    )
  val podcastHomeViewModel: echo.music.iad1tya.viewmodels.HomeViewModel =
    echo.music.iad1tya.LocalHomeViewModel.current
      ?: androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
  val podcastAccountImageUrl by podcastHomeViewModel.accountImageUrl.collectAsStateWithLifecycle()

  val progressEntriesMap by PodcastProgress.entries.collectAsStateWithLifecycle()
  val podcastPinnedIds by
    remember(database) { database.pinnedDownloadDao.observeAllIds() }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  // Live 100% offline Downloaded episodes list (includes unstarted TYPE_PODCAST downloads!)
  val downloadedEpisodes =
    remember(allDownloads, progressEntriesMap, savedRecords, podcastPinnedIds) {
      val savedMap = savedRecords
      allDownloads.values
        .filter { dl ->
          dl.state == Download.STATE_COMPLETED ||
            dl.state == Download.STATE_DOWNLOADING ||
            dl.state == Download.STATE_QUEUED ||
            dl.state == Download.STATE_FAILED
        }
        .mapNotNull { dl ->
          val id = dl.request.id
          val prog = progressEntriesMap[id]
          val rec = savedMap[id]
          val reqTitle = runCatching { dl.request.data.decodeToString() }.getOrNull()?.takeIf { it.isNotBlank() && !it.startsWith("{") }
          if (prog == null && rec == null && id !in podcastPinnedIds) return@mapNotNull null
          val title = prog?.title?.takeIf { it.isNotBlank() } ?: rec?.title?.takeIf { it.isNotBlank() } ?: reqTitle.orEmpty()
          val durMs = prog?.durationMs?.takeIf { it > 0L } ?: rec?.durationMs ?: 0L
          val showName = prog?.show?.takeIf { it.isNotBlank() } ?: rec?.showTitle.orEmpty()
          val showId = prog?.showBrowseId ?: rec?.showBrowseId
          val thumb = prog?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: rec?.thumbnailUrl.orEmpty()
          val epSong =
            com.music.innertube.models.SongItem(
              id = id,
              title = title.ifBlank { "Episode" },
              artists = listOfNotNull(showName.takeIf { it.isNotBlank() }?.let { com.music.innertube.models.Artist(it, showId) }),
              thumbnail = thumb,
              duration = (durMs / 1000L).toInt().takeIf { it > 0 },
              musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
            )
          val meta = epSong.toMediaMetadata()
          if (id !in podcastPinnedIds && !PodcastProgress.isPodcastPlayback(meta, durMs, prog)) {
            return@mapNotNull null
          }
          Triple(
            epSong,
            dl.state,
            dl.percentDownloaded.toInt().coerceIn(0, 100),
          )
        }
    }
  // Split Saved tab cleanly: local/Cadence podcast saves + YouTube Watch Later (>= 6 min videos kept visible!)
  val savedPodcastEpisodesList =
    remember(savedRecords) {
      savedRecords.values
        .filter { it.source != "wl" }
        .sortedByDescending { it.savedAtMs }
        .map { rec ->
          com.music.innertube.models.SongItem(
            id = rec.id,
            title = rec.title?.takeIf { it.isNotBlank() } ?: "Saved episode",
            artists = listOfNotNull(rec.showTitle?.takeIf { it.isNotBlank() }?.let { com.music.innertube.models.Artist(it, rec.showBrowseId) }),
            thumbnail = rec.thumbnailUrl.orEmpty(),
            duration = (rec.durationMs / 1000L).toInt().takeIf { it > 0 },
            musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
          )
        }
    }
  val watchLaterList =
    remember(savedRecords, videoHubWatchLaterPage) {
      val local =
        savedRecords.values
          .filter { it.source == "wl" }
          .sortedByDescending { it.savedAtMs }
          .map { rec ->
            com.music.innertube.models.SongItem(
              id = rec.id,
              title = rec.title?.takeIf { it.isNotBlank() } ?: "Watch Later",
              artists = listOfNotNull(rec.showTitle?.takeIf { it.isNotBlank() }?.let { com.music.innertube.models.Artist(it, rec.showBrowseId) }),
              thumbnail = rec.thumbnailUrl.orEmpty(),
              duration = (rec.durationMs / 1000L).toInt().takeIf { it > 0 },
              musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
            )
          }
      val remote =
        videoHubWatchLaterPage?.items.orEmpty().map { v ->
          com.music.innertube.models.SongItem(
            id = v.videoId,
            title = v.title,
            artists = listOfNotNull(v.channelName.takeIf { it.isNotBlank() }?.let { com.music.innertube.models.Artist(it, v.channelId) }),
            thumbnail = v.thumbnailUrl,
            duration = (v.durationMs / 1000L).toInt().takeIf { it > 0 },
            publishedText = v.publishedLabel,
            musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
          )
        }
      (remote + local).distinctBy { it.id }
    }
  val savedEpisodesList =
    remember(savedPodcastEpisodesList, watchLaterList) {
      savedPodcastEpisodesList + watchLaterList
    }

  val showFollowingAndContinue =
    activeFilter != echo.music.iad1tya.viewmodels.PodcastFeedFilter.DOWNLOADED &&
      activeFilter != echo.music.iad1tya.viewmodels.PodcastFeedFilter.SAVED &&
      activeFilter != echo.music.iad1tya.viewmodels.PodcastFeedFilter.SUBSCRIPTIONS

  PullToRefreshBox(
    state = pullRefreshState,
    isRefreshing = isRefreshing,
    onRefresh = {
      viewModel.refresh()
      if (canShowYtHome) {
        coroutineScope.launch {
          when (activeFilter) {
            echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL ->
              echo.music.iad1tya.videohub.VideoHubRepository.loadHomeFeed(forceRefresh = true)
            echo.music.iad1tya.viewmodels.PodcastFeedFilter.SUBSCRIPTIONS ->
              videoHubSubsPage = echo.music.iad1tya.videohub.VideoHubRepository.fetchSubscriptions()
            echo.music.iad1tya.viewmodels.PodcastFeedFilter.SAVED ->
              videoHubWatchLaterPage = echo.music.iad1tya.videohub.VideoHubRepository.fetchWatchLater()
            else -> Unit
          }
        }
      }
    },
    indicator = {
      echo.music.iad1tya.ui.component.CadencePullToRefreshIndicator(
        state = pullRefreshState,
        isRefreshing = isRefreshing,
        modifier =
          Modifier.align(Alignment.TopCenter)
            .padding(top = statusBarTop + stickyChromeHeight),
      )
    },
    modifier = Modifier.fillMaxSize(),
  ) {
    // Exact Spotify Hero Stage (Images 4 & 7): always single full-width rounded stage (no 2-col pairing)
    val isPairedHeroLayout = false
    val heroPaneW = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current
    val groupedBlocks =
      remember(feedBlocks, isPairedHeroLayout) {
        if (!isPairedHeroLayout) emptyList()
        else {
          val out = mutableListOf<List<PodcastFeedBlock>>()
          var i = 0
          while (i < feedBlocks.size) {
            val cur = feedBlocks[i]
            val nxt = feedBlocks.getOrNull(i + 1)
            if (cur is PodcastFeedBlock.HeroEpisodeCard && nxt is PodcastFeedBlock.HeroEpisodeCard) {
              out.add(listOf(cur, nxt))
              i += 2
            } else {
              out.add(listOf(cur))
              i += 1
            }
          }
          out
        }
      }
      val renderFeedBlock: @Composable (PodcastFeedBlock, Modifier) -> Unit = { block, mod ->
        when (block) {
          is PodcastFeedBlock.HeroEpisodeCard -> {
            val ep = block.item
            val verified = verifiedChannels[ep.id]
            // Resolve real creator avatar once per hero episode (avoid redundant re-runs on isLoading flips).
            LaunchedEffect(ep.id) {
              viewModel.resolveChannelAvatar(ep)
            }
            SpotifyPodcastHeroCard(
              sectionTitle = block.sectionTitle,
              item = ep,
              showAvatarUrl = verified?.avatarUrl ?: channelAvatars[ep.id],
              channelNameOverride = verified?.cleanName,
              channelIdOverride = verified?.channelId,
              isSaved = ep.id in savedEpisodeIds,
              isAutoplayActive = autoplayEnabled && activeVideoId == ep.id,
              isFirstFrameRendered = isFirstFrameRendered && activeVideoId == ep.id,
              isMuted = isMuted,
              autoplayPlayer = if (activeVideoId == ep.id) autoplayController.player else null,
              onCardClick = { watchEpisodeVideo(ep, block.sectionTitle, null, false) },
              onPlayClick = {
                val feedEpisodes =
                  feedBlocks.filterIsInstance<PodcastFeedBlock.HeroEpisodeCard>().map { it.item }
                    .ifEmpty { listOf(ep) }
                watchEpisodeVideo(ep, block.sectionTitle, feedEpisodes, false)
              },
              onWatchVideoClick = { watchEpisodeVideo(ep, block.sectionTitle, null, false) },
              onOpenOptions = { optionsSheetTarget = ep },
              onToggleSave = {
                viewModel.toggleSavedEpisode(
                  episodeId = ep.id,
                  title = ep.title,
                  showTitle = verified?.cleanName ?: ep.artists.firstOrNull()?.name,
                  showBrowseId = verified?.channelId ?: ep.artists.firstOrNull()?.id,
                  thumbnailUrl = ep.thumbnail,
                  durationMs = (ep.duration ?: 0) * 1000L,
                  onRemoteSyncFailed = {
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = "Saved locally — will sync to Watch Later online",
                      snackbarHostState = snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                    )
                  },
                )
              },
              onToggleMute = {
                if (activeVideoId != ep.id) {
                  autoplayController.activate(ep.id, PodcastProgress.get(ep.id)?.positionMs ?: 0L)
                }
                autoplayController.toggleMute()
              },
              onSeekTo = { positionMs ->
                if (activeVideoId != ep.id) {
                  autoplayController.activate(ep.id, positionMs)
                } else {
                  autoplayController.seekTo(positionMs)
                }
              },
              onAddToQueue = {
                playerConnection?.addToQueue(listOf(ep.toMediaMetadata().toMediaItem()))
                echo.music.iad1tya.ui.component.showCadenceFeedback(
                  message = "Added to queue",
                  snackbarHostState = snackbarHostState,
                  scope = coroutineScope,
                  context = context,
                )
              },
              onShareTimestamp = {
                val posMs =
                  autoplayController.currentPositionMs(ep.id)
                    .takeIf { it > 0L }
                    ?: PodcastProgress.get(ep.id)?.positionMs
                    ?: 0L
                rootShareSheet?.invoke(
                  echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
                    id = ep.id,
                    title = ep.title,
                    subtitle = verified?.cleanName ?: ep.artists.firstOrNull()?.name.orEmpty(),
                    thumbnailUrl = ep.thumbnail,
                    positionMs = posMs,
                    durationMs = (ep.duration ?: 0) * 1000L,
                  ),
                )
              },
              onMarkPlayed = {
                PodcastProgress.markFinished(ep.toMediaMetadata(), (ep.duration ?: 0) * 1000L)
              },
              onGoToShow = { showId ->
                echo.music.iad1tya.podcast.PodcastNavigation.openVerifiedCreatorForEpisode(
                  navController = navController,
                  scope = coroutineScope,
                  videoId = ep.id,
                  knownChannelId = verified?.channelId,
                  fallbackShowId = showId,
                  onFailure = {
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = "Couldn't verify channel right now",
                      snackbarHostState = snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                    )
                  },
                )
              },
              onHideChannel = {
                val chName = verified?.cleanName ?: ep.artists.firstOrNull()?.name.orEmpty().ifBlank { "channel" }
                val chKey =
                  verified?.channelId?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
                    ?: ep.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() }?.let { echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(it) }
                    ?: chName.trim().lowercase()
                viewModel.hideChannel(chKey, chName)
                echo.music.iad1tya.ui.component.showCadenceFeedback(
                  message = "Hidden $chName",
                  snackbarHostState = snackbarHostState,
                  scope = coroutineScope,
                  context = context,
                  actionLabel = "Undo",
                  onAction = { viewModel.unhideChannel(chKey) },
                )
              },
              modifier = mod,
            )
          }

          is PodcastFeedBlock.HorizontalCarousel -> {
            Column(modifier = mod.fillMaxWidth()) {
              NavigationTitle(
                title = block.title,
                label = block.label,
                verticalPadding = 6.dp,
                onClick =
                  block.endpoint?.let { endpoint ->
                    {
                      val rawId = endpoint.browseId
                      val encBrowseId = android.net.Uri.encode(rawId)
                      val playlistRouteId =
                        when {
                          rawId == "RDPN" || rawId == "SE" -> rawId
                          rawId.startsWith("VL") -> rawId.removePrefix("VL")
                          com.music.innertube.pages.PodcastPage.isShowBrowseId(rawId) ->
                            com.music.innertube.pages.PodcastPage.showId(rawId)
                          else -> null
                        }
                      when {
                        playlistRouteId != null && endpoint.params == null ->
                          navController.navigate(
                            "online_playlist/${android.net.Uri.encode(playlistRouteId)}",
                          )
                        endpoint.params != null ->
                          navController.navigate(
                            "youtube_browse/$encBrowseId?params=${android.net.Uri.encode(endpoint.params)}",
                          )
                        else -> navController.navigate("browse/$encBrowseId")
                      }
                    }
                  },
              )
              val isNewFromFollowing = block.key == "followed_new"
              val carouselRowState = rememberLazyListState()
              val snapBehavior = rememberSnapFlingBehavior(lazyListState = carouselRowState)
              val sectionSongs =
                remember(block.items) { block.items.filterIsInstance<SongItem>() }
              LazyRow(
                state = carouselRowState,
                flingBehavior = if (isNewFromFollowing) snapBehavior else androidx.compose.foundation.gestures.ScrollableDefaults.flingBehavior(),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                itemsIndexed(
                  block.items,
                  key = { _, item -> "${block.key}_${item.id}" },
                  contentType = { _, item -> if (item is PlaylistItem) "podcast_show_card" else "podcast_episode_card" },
                ) { _, item ->
                  when (item) {
                    is PlaylistItem -> {
                      val showThumbReq =
                        remember(item.thumbnail) {
                          echo.music.iad1tya.utils.ArtworkCacheKey.request(
                            context = context,
                            rawUrl = item.thumbnail,
                            sizePx = 360,
                          )
                        }
                      Column(
                        Modifier.width(120.dp).clickable {
                          echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                            navController = navController,
                            rawId = item.id,
                            linkedChannelId = item.author?.id,
                            seedShow = item,
                          )
                        },
                      ) {
                        AsyncImage(
                          model = showThumbReq,
                          contentDescription = item.title,
                          contentScale = ContentScale.Crop,
                          modifier =
                            Modifier.fillMaxWidth()
                              .aspectRatio(1f)
                              .clip(RoundedCornerShape(10.dp)),
                        )
                        Text(
                          text = item.title,
                          style = MaterialTheme.typography.bodyMedium,
                          maxLines = 2,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.padding(top = 6.dp),
                        )
                        item.author?.name?.let { author ->
                          Text(
                            text = author,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                    }

                    is SongItem -> {
                      NewFromFollowingCard(
                        item = item,
                        cardWidthDp = if (isNewFromFollowing) newFromFollowingCardWidth else 220.dp,
                        onClick = { watchEpisodeVideo(item, block.title, sectionSongs, false) },
                        onMoreClick = { optionsSheetTarget = item },
                      )
                    }

                    else -> Unit
                  }
                }
              }
            }
          }
        }
      }
    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = lazyListState,
      contentPadding = podcastsContentPadding,
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      // Compact circular Following creator strip (hidden on Downloaded / Saved pills)
      if (showFollowingAndContinue && (podcasts.isNotEmpty() || !isLoading)) {
        item(key = "podcast_following_strip", contentType = "following_strip") {
          var seenShowIds by remember { mutableStateOf<Set<String>>(emptySet()) }
          LaunchedEffect(context) {
            seenShowIds =
              kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                context.getSharedPreferences("podcast_seen_shows", android.content.Context.MODE_PRIVATE)
                  .getStringSet("seen_ids", emptySet())
                  .orEmpty()
                  .toSet()
              }
          }
          FollowingCreatorStrip(
            shows = podcasts,
            unreadShowIds = unreadShowIds,
            seenShowIds = seenShowIds,
            onShowClick = { browseId ->
              if (browseId !in seenShowIds) {
                val updated = seenShowIds + browseId
                seenShowIds = updated
                coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                  context.getSharedPreferences("podcast_seen_shows", android.content.Context.MODE_PRIVATE)
                    .edit()
                    .putStringSet("seen_ids", updated)
                    .apply()
                }
              }
              echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                navController = navController,
                rawId = browseId,
                preferPrimaryShowForChannel = true,
              )
            },
            onAddShowClick = { navController.navigate("choose_podcasts") },
            onSeeAllClick = { navController.navigate("manage_following") { launchSingleTop = true } },
          )
        }
      }

      // Reactive filter chips moved into pinned sticky header above (Row 2).

      // YouTube Video Hub auth status card + exact signed-in Home feed (minus Shorts & community posts!)
      if (activeFilter == echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL) {
        if (!canShowYtHome) {
          when (videoHubAuthState) {
            is echo.music.iad1tya.videohub.VideoHubAuthState.SignedOut -> {
              item(key = "video_hub_signin_cta", contentType = "status_banner") {
                androidx.compose.material3.Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = CadenceTokens.surfaceSheet,
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 16.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .clickable { showVideoHubSignInSheet = true },
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.ic_smart_display),
                      contentDescription = null,
                      tint = CadenceTokens.positive,
                      modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Sign in to see your real YouTube feed",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CadenceTokens.textPrimary,
                      )
                      Text(
                        text = "Exact Home feed (zero Shorts) & watch-history sync",
                        fontSize = 11.5.sp,
                        color = CadenceTokens.textSecondary,
                      )
                    }
                    Text(
                      text = "Sign in",
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color.Black,
                      modifier =
                        Modifier.clip(CircleShape)
                          .background(Color.White)
                          .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                  }
                }
              }
            }
            is echo.music.iad1tya.videohub.VideoHubAuthState.TokenExpired -> {
              item(key = "video_hub_expired_cta", contentType = "status_banner") {
                androidx.compose.material3.Surface(
                  shape = RoundedCornerShape(14.dp),
                  color = Color(0xFF2B2214),
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(horizontal = 16.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .clickable { showVideoHubSignInSheet = true },
                ) {
                  Text(
                    text = "YouTube Video Hub session expired — tap to reconnect (Music stays signed in).",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFFFD180),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                  )
                }
              }
            }
            else -> Unit
          }
        } else {
          val ytFeed = videoHubHomeFeed
          if (!videoHubStatusBanner.isNullOrBlank()) {
            item(key = "video_hub_status_pill", contentType = "status_banner") {
              Text(
                text = videoHubStatusBanner!!,
                fontSize = 12.sp,
                color = CadenceTokens.textSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
              )
            }
          }
          if (ytFeed != null && ytFeed.items.isNotEmpty()) {
            val ytSongs =
              ytFeed.items.map { v ->
                SongItem(
                  id = v.videoId,
                  title = v.title,
                  artists = listOfNotNull(v.channelName.takeIf { it.isNotBlank() }?.let { com.music.innertube.models.Artist(it, v.channelId) }),
                  thumbnail = v.thumbnailUrl,
                  duration = (v.durationMs / 1000L).toInt().takeIf { it > 0 },
                  publishedText = v.publishedLabel,
                  musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
                )
              }
            items(
              items = ytSongs,
              key = { "yt_home_${it.id}" },
              contentType = { "hero_episode" },
            ) { ep ->
              val verified = verifiedChannels[ep.id]
              val rawItem = ytFeed.items.firstOrNull { it.videoId == ep.id }
              val metaSubtitle =
                listOfNotNull(rawItem?.viewCountLabel, rawItem?.publishedLabel)
                  .joinToString(" • ")
                  .ifBlank { null }
              SpotifyPodcastHeroCard(
                sectionTitle = null,
                item = ep,
                showAvatarUrl = rawItem?.channelAvatarUrl ?: verified?.avatarUrl ?: channelAvatars[ep.id],
                channelNameOverride = rawItem?.channelName?.takeIf { it.isNotBlank() } ?: verified?.cleanName,
                channelIdOverride = rawItem?.channelId ?: verified?.channelId,
                isLive = rawItem?.isLive == true,
                isVerified = rawItem?.isVerified == true,
                metaSubtitleOverride = metaSubtitle,
                isSaved = ep.id in savedEpisodeIds,
                isAutoplayActive = autoplayEnabled && activeVideoId == ep.id,
                isFirstFrameRendered = isFirstFrameRendered && activeVideoId == ep.id,
                isMuted = isMuted,
                autoplayPlayer = if (activeVideoId == ep.id) autoplayController.player else null,
                onCardClick = { watchEpisodeVideo(ep, "YouTube Home", ytSongs, false) },
                onPlayClick = { watchEpisodeVideo(ep, "YouTube Home", ytSongs, false) },
                onWatchVideoClick = { watchEpisodeVideo(ep, "YouTube Home", ytSongs, false) },
                onOpenOptions = { optionsSheetTarget = ep },
                onToggleSave = {
                  viewModel.toggleSavedEpisode(
                    episodeId = ep.id,
                    title = ep.title,
                    showTitle = rawItem?.channelName,
                    showBrowseId = rawItem?.channelId,
                    thumbnailUrl = ep.thumbnail,
                    durationMs = (ep.duration ?: 0) * 1000L,
                  )
                },
                onToggleMute = {
                  if (activeVideoId != ep.id) {
                    autoplayController.activate(ep.id, PodcastProgress.get(ep.id)?.positionMs ?: 0L)
                  }
                  autoplayController.toggleMute()
                },
                onSeekTo = { positionMs ->
                  if (activeVideoId != ep.id) {
                    autoplayController.activate(ep.id, positionMs)
                  } else {
                    autoplayController.seekTo(positionMs)
                  }
                },
                onAddToQueue = {
                  playerConnection?.addToQueue(listOf(ep.toMediaMetadata().toMediaItem()))
                  echo.music.iad1tya.ui.component.showCadenceFeedback(
                    message = "Added to queue",
                    snackbarHostState = snackbarHostState,
                    scope = coroutineScope,
                    context = context,
                  )
                },
                onShareTimestamp = {
                  val posMs =
                    autoplayController.currentPositionMs(ep.id)
                      .takeIf { it > 0L }
                      ?: PodcastProgress.get(ep.id)?.positionMs
                      ?: 0L
                  rootShareSheet?.invoke(
                    echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
                      id = ep.id,
                      title = ep.title,
                      subtitle = verified?.cleanName ?: rawItem?.channelName.orEmpty(),
                      thumbnailUrl = ep.thumbnail,
                      positionMs = posMs,
                      durationMs = (ep.duration ?: 0) * 1000L,
                    ),
                  )
                },
                onMarkPlayed = {
                  PodcastProgress.markFinished(ep.toMediaMetadata(), (ep.duration ?: 0) * 1000L)
                },
                onGoToShow = { showId ->
                  echo.music.iad1tya.podcast.PodcastNavigation.openVerifiedCreatorForEpisode(
                    navController = navController,
                    scope = coroutineScope,
                    videoId = ep.id,
                    knownChannelId = rawItem?.channelId ?: verified?.channelId,
                    fallbackShowId = showId,
                    onFailure = {
                      echo.music.iad1tya.ui.component.showCadenceFeedback(
                        message = "Couldn't verify channel right now",
                        snackbarHostState = snackbarHostState,
                        scope = coroutineScope,
                        context = context,
                      )
                    },
                  )
                },
              )
            }
            if (!ytFeed.nextPageKey.isNullOrBlank()) {
              item(key = "yt_home_endless_trigger", contentType = "loading") {
                LaunchedEffect(ytFeed.nextPageKey, ytFeed.items.size) {
                  echo.music.iad1tya.videohub.VideoHubRepository.loadMoreHome()
                }
                if (videoHubLoadingMore) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                  ) {
                    androidx.compose.material3.CircularProgressIndicator(
                      color = CadenceTokens.positive,
                      strokeWidth = 2.dp,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Dedicated Subscriptions feed tab (cookie-first / MediaServiceCore + endless continuation)
      if (activeFilter == echo.music.iad1tya.viewmodels.PodcastFeedFilter.SUBSCRIPTIONS) {
        val subs = videoHubSubsPage
        if (!canShowYtHome) {
          item(key = "subs_signin_empty", contentType = "empty_state") {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
            ) {
              Text(
                text = "Sign in to view your YouTube Subscriptions",
                color = CadenceTokens.textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
              )
              androidx.compose.material3.Surface(
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier.clip(CircleShape).clickable { showVideoHubSignInSheet = true },
              ) {
                Text(
                  text = "Sign in",
                  color = Color.Black,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                )
              }
            }
          }
        } else if (subs == null) {
          item(key = "subs_loading", contentType = "loading") {
            PodcastFeedShimmer()
          }
        } else if (subs.items.isNotEmpty()) {
          val subSongs =
            subs.items.map { v ->
              SongItem(
                id = v.videoId,
                title = v.title,
                artists = listOfNotNull(v.channelName.takeIf { it.isNotBlank() }?.let { com.music.innertube.models.Artist(it, v.channelId) }),
                thumbnail = v.thumbnailUrl,
                duration = (v.durationMs / 1000L).toInt().takeIf { it > 0 },
                publishedText = v.publishedLabel,
                musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
              )
            }
          items(
            items = subSongs,
            key = { "yt_sub_${it.id}" },
            contentType = { "hero_episode" },
          ) { ep ->
            val rawItem = subs.items.firstOrNull { it.videoId == ep.id }
            val metaSubtitle =
              listOfNotNull(rawItem?.viewCountLabel, rawItem?.publishedLabel)
                .joinToString(" • ")
                .ifBlank { null }
            SpotifyPodcastHeroCard(
              sectionTitle = null,
              item = ep,
              showAvatarUrl = rawItem?.channelAvatarUrl ?: channelAvatars[ep.id],
              channelNameOverride = rawItem?.channelName?.takeIf { it.isNotBlank() },
              channelIdOverride = rawItem?.channelId,
              isLive = rawItem?.isLive == true,
              isVerified = rawItem?.isVerified == true,
              metaSubtitleOverride = metaSubtitle,
              isSaved = ep.id in savedEpisodeIds,
              isAutoplayActive = autoplayEnabled && activeVideoId == ep.id,
              isFirstFrameRendered = isFirstFrameRendered && activeVideoId == ep.id,
              isMuted = isMuted,
              autoplayPlayer = if (activeVideoId == ep.id) autoplayController.player else null,
              onCardClick = { watchEpisodeVideo(ep, "Subscriptions", subSongs, false) },
              onPlayClick = { watchEpisodeVideo(ep, "Subscriptions", subSongs, false) },
              onWatchVideoClick = { watchEpisodeVideo(ep, "Subscriptions", subSongs, false) },
              onOpenOptions = { optionsSheetTarget = ep },
              onToggleSave = {
                viewModel.toggleSavedEpisode(
                  episodeId = ep.id,
                  title = ep.title,
                  showTitle = rawItem?.channelName,
                  showBrowseId = rawItem?.channelId,
                  thumbnailUrl = ep.thumbnail,
                  durationMs = (ep.duration ?: 0) * 1000L,
                )
              },
              onToggleMute = {
                if (activeVideoId != ep.id) {
                  autoplayController.activate(ep.id, PodcastProgress.get(ep.id)?.positionMs ?: 0L)
                }
                autoplayController.toggleMute()
              },
              onSeekTo = { positionMs ->
                if (activeVideoId != ep.id) {
                  autoplayController.activate(ep.id, positionMs)
                } else {
                  autoplayController.seekTo(positionMs)
                }
              },
              onAddToQueue = {
                playerConnection?.addToQueue(listOf(ep.toMediaMetadata().toMediaItem()))
                echo.music.iad1tya.ui.component.showCadenceFeedback(
                  message = "Added to queue",
                  snackbarHostState = snackbarHostState,
                  scope = coroutineScope,
                  context = context,
                )
              },
              onShareTimestamp = {
                val posMs =
                  autoplayController.currentPositionMs(ep.id)
                    .takeIf { it > 0L }
                    ?: PodcastProgress.get(ep.id)?.positionMs
                    ?: 0L
                rootShareSheet?.invoke(
                  echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
                    id = ep.id,
                    title = ep.title,
                    subtitle = rawItem?.channelName.orEmpty(),
                    thumbnailUrl = ep.thumbnail,
                    positionMs = posMs,
                    durationMs = (ep.duration ?: 0) * 1000L,
                  ),
                )
              },
              onMarkPlayed = {
                PodcastProgress.markFinished(ep.toMediaMetadata(), (ep.duration ?: 0) * 1000L)
              },
              onGoToShow = { showId ->
                echo.music.iad1tya.podcast.PodcastNavigation.openVerifiedCreatorForEpisode(
                  navController = navController,
                  scope = coroutineScope,
                  videoId = ep.id,
                  knownChannelId = rawItem?.channelId,
                  fallbackShowId = showId,
                  onFailure = {
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = "Couldn't verify channel right now",
                      snackbarHostState = snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                    )
                  },
                )
              },
            )
          }
          if (!subs.nextPageKey.isNullOrBlank()) {
            item(key = "yt_subs_more", contentType = "loading") {
              LaunchedEffect(subs.nextPageKey, subs.items.size) {
                val seen = subs.items.mapTo(HashSet()) { it.videoId }
                echo.music.iad1tya.videohub.VideoHubRepository.continueSubscriptions(seen)?.let { next ->
                  videoHubSubsPage =
                    subs.copy(items = subs.items + next.items, nextPageKey = next.nextPageKey)
                }
              }
            }
          }
        }
      }

      // Honest status banner for session expiry / degraded sync / slow channels (never silent US dump)
      if (!isOfflineCachedFeed && authBannerState == com.music.innertube.YouTube.YouTubeAuthState.SESSION_EXPIRED) {
        item(key = "podcast_auth_expired_banner", contentType = "status_banner") {
          androidx.compose.material3.Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { navController.navigate("settings/account") },
          ) {
            Text(
              text = "YouTube session expired — tap to sign in again and restore your subscriptions.",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
          }
        }
      } else if (!isOfflineCachedFeed && partialTimeoutCount > 0 && !isRefreshing) {
        item(key = "podcast_partial_timeout_banner", contentType = "status_banner") {
          androidx.compose.material3.Surface(
            shape = RoundedCornerShape(12.dp),
            color = CadenceTokens.surfaceSheet,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          ) {
            Text(
              text = "Some followed channels took too long — pull to refresh to retry.",
              fontSize = 12.5.sp,
              color = CadenceTokens.textSecondary,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
          }
        }
      }

      // Graceful offline-first banner when showing cached "New from Following" & episodes
      if (isOfflineCachedFeed && feedBlocks.isNotEmpty()) {
        item(key = "podcast_offline_banner", contentType = "offline_banner") {
          androidx.compose.material3.Surface(
            shape = RoundedCornerShape(12.dp),
            color = CadenceTokens.surfaceSheet,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.offline),
                contentDescription = null,
                tint = CadenceTokens.textSecondary,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Offline · Showing your saved & cached episodes",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = CadenceTokens.textSecondary,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      // "Continue listening" compact single-row card (hidden on empty or Downloaded/Saved pills)
      if (showFollowingAndContinue && episodesInProgress.isNotEmpty()) {
        item(key = "podcast_continue_hero", contentType = "continue_hero") {
          ContinueListeningHeroCard(
            episode = episodesInProgress.firstOrNull(),
            totalInProgressCount = episodesInProgress.size,
            onResumeClick = { ep ->
              val epSong =
                com.music.innertube.models.SongItem(
                  id = ep.id,
                  title = ep.title,
                  artists =
                    listOfNotNull(
                      ep.show?.let { com.music.innertube.models.Artist(name = it, id = ep.showBrowseId) },
                    ),
                  thumbnail = ep.thumbnailUrl.orEmpty(),
                  explicit = false,
                  duration = (ep.durationMs / 1000L).toInt().takeIf { it > 0 },
                  musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
                )
              watchEpisodeVideo(epSong, ep.title, listOf(epSong), false)
            },
            onShowAllClick = { showContinueListeningSheet.value = true },
          )
        }
      }

      // Dedicated 100% offline Downloaded episodes tab
      if (activeFilter == echo.music.iad1tya.viewmodels.PodcastFeedFilter.DOWNLOADED) {
        if (downloadedEpisodes.isEmpty()) {
          item(key = "downloaded_empty", contentType = "empty_state") {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.download),
                contentDescription = null,
                tint = CadenceTokens.textSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = "No downloaded episodes yet",
                color = CadenceTokens.textSecondary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
              )
              androidx.compose.material3.Surface(
                shape = CircleShape,
                color = CadenceTokens.surfaceSheet,
                modifier =
                  Modifier.clip(CircleShape)
                    .clickable { viewModel.setFeedFilter(echo.music.iad1tya.viewmodels.PodcastFeedFilter.FOLLOWING) },
              ) {
                Text(
                  text = "Browse Following",
                  color = CadenceTokens.textPrimary,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                )
              }
            }
          }
        } else {
          items(
            items = downloadedEpisodes,
            key = { "dl_${it.first.id}" },
            contentType = { "downloaded_episode" },
          ) { (ep, dlState, dlPct) ->
            val dlThumbReq =
              remember(ep.thumbnail) {
                echo.music.iad1tya.utils.ArtworkCacheKey.request(
                  context = context,
                  rawUrl = ep.thumbnail,
                  sizePx = 264,
                  widthPx = 264,
                  heightPx = 150,
                )
              }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clickable {
                    watchEpisodeVideo(
                      ep,
                      "Downloaded",
                      downloadedEpisodes.map { it.first },
                      dlState == Download.STATE_COMPLETED,
                    )
                  }
                  .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
              AsyncImage(
                model = dlThumbReq,
                contentDescription = ep.title,
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier.size(width = 88.dp, height = 50.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CadenceTokens.surfaceCard),
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = ep.title,
                  color = CadenceTokens.textPrimary,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
                val statusLabel =
                  when (dlState) {
                    Download.STATE_COMPLETED -> "Downloaded"
                    Download.STATE_DOWNLOADING -> "Downloading $dlPct%"
                    else -> "Queued"
                  }
                Text(
                  text = listOfNotNull(ep.artists.firstOrNull()?.name, statusLabel).joinToString(" • "),
                  color = if (dlState == Download.STATE_COMPLETED) CadenceTokens.positive else CadenceTokens.textSecondary,
                  fontSize = 11.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              IconButton(onClick = { optionsSheetTarget = ep }) {
                Icon(
                  painter = painterResource(R.drawable.more_vert),
                  contentDescription = "Episode options",
                  tint = CadenceTokens.textSecondary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }

      // Dedicated 100% offline Saved tab split into "Saved episodes" + YouTube "Watch Later"
      if (activeFilter == echo.music.iad1tya.viewmodels.PodcastFeedFilter.SAVED) {
        if (savedPodcastEpisodesList.isEmpty() && watchLaterList.isEmpty()) {
          item(key = "saved_empty", contentType = "empty_state") {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.add),
                contentDescription = null,
                tint = CadenceTokens.textSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = "Save episodes with + to watch or listen later",
                color = CadenceTokens.textSecondary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        } else {
          if (savedPodcastEpisodesList.isNotEmpty()) {
            item(key = "saved_header_episodes", contentType = "section_header") {
              Text(
                text = "Saved episodes (${savedPodcastEpisodesList.size})",
                color = CadenceTokens.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              )
            }
            items(
              items = savedPodcastEpisodesList,
              key = { "saved_ep_${it.id}" },
              contentType = { "saved_episode" },
            ) { ep ->
              val savedThumbReq =
                remember(ep.thumbnail) {
                  echo.music.iad1tya.utils.ArtworkCacheKey.request(
                    context = context,
                    rawUrl = ep.thumbnail,
                    sizePx = 264,
                    widthPx = 264,
                    heightPx = 150,
                  )
                }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable { watchEpisodeVideo(ep, "Saved episodes", savedPodcastEpisodesList, false) }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
              ) {
                AsyncImage(
                  model = savedThumbReq,
                  contentDescription = ep.title,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(width = 88.dp, height = 50.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(CadenceTokens.surfaceCard),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = ep.title,
                    color = CadenceTokens.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  ep.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let { showName ->
                    Text(
                      text = showName,
                      color = CadenceTokens.textSecondary,
                      fontSize = 11.5.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                IconButton(onClick = { optionsSheetTarget = ep }) {
                  Icon(
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = "Episode options",
                    tint = CadenceTokens.textSecondary,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
          }
          if (watchLaterList.isNotEmpty()) {
            item(key = "saved_header_watch_later", contentType = "section_header") {
              Text(
                text = "Watch Later (${watchLaterList.size})",
                color = CadenceTokens.textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).padding(top = 6.dp),
              )
            }
            items(
              items = watchLaterList,
              key = { "saved_wl_${it.id}" },
              contentType = { "watch_later_episode" },
            ) { ep ->
              val wlThumbReq =
                remember(ep.thumbnail) {
                  echo.music.iad1tya.utils.ArtworkCacheKey.request(
                    context = context,
                    rawUrl = ep.thumbnail,
                    sizePx = 264,
                    widthPx = 264,
                    heightPx = 150,
                  )
                }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable { watchEpisodeVideo(ep, "Watch Later", watchLaterList, false) }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
              ) {
                AsyncImage(
                  model = wlThumbReq,
                  contentDescription = ep.title,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(width = 88.dp, height = 50.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(CadenceTokens.surfaceCard),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = ep.title,
                    color = CadenceTokens.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                  )
                  ep.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let { showName ->
                    Text(
                      text = showName,
                      color = CadenceTokens.textSecondary,
                      fontSize = 11.5.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
                IconButton(onClick = { optionsSheetTarget = ep }) {
                  Icon(
                    painter = painterResource(R.drawable.more_vert),
                    contentDescription = "Episode options",
                    tint = CadenceTokens.textSecondary,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }
            }
            val wlPage = videoHubWatchLaterPage
            if (wlPage != null && !wlPage.nextPageKey.isNullOrBlank()) {
              item(key = "yt_wl_endless_trigger", contentType = "loading") {
                LaunchedEffect(wlPage.nextPageKey, wlPage.items.size) {
                  val seen = wlPage.items.mapTo(HashSet()) { it.videoId }
                  echo.music.iad1tya.videohub.VideoHubRepository.continueWatchLater(seen)?.let { next ->
                    videoHubWatchLaterPage =
                      wlPage.copy(items = wlPage.items + next.items, nextPageKey = next.nextPageKey)
                  }
                }
              }
            }
          }
        }
      }

      // Compact horizontal "Saved for later" shelf (local + Watch Later) inside the All tab (legacy fallback only)
      if (
        useLegacyFeedOnAll &&
          activeFilter == echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL &&
          savedEpisodesList.isNotEmpty()
      ) {
        item(key = "saved_for_later_shelf", contentType = "carousel") {
          Column(modifier = Modifier.fillMaxWidth().animateItem()) {
            NavigationTitle(
              title = "Saved for later",
              label = "See all",
              verticalPadding = 6.dp,
              onClick = { viewModel.setFeedFilter(echo.music.iad1tya.viewmodels.PodcastFeedFilter.SAVED) },
            )
            val savedRowState = rememberLazyListState()
            LazyRow(
              state = savedRowState,
              flingBehavior = rememberSnapFlingBehavior(lazyListState = savedRowState),
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              itemsIndexed(
                savedEpisodesList.take(12),
                key = { _, ep -> "saved_shelf_${ep.id}" },
              ) { _, ep ->
                NewFromFollowingCard(
                  item = ep,
                  cardWidthDp = 232.dp,
                  onClick = { watchEpisodeVideo(ep, "Saved for later", savedEpisodesList, false) },
                  onMoreClick = { optionsSheetTarget = ep },
                )
              }
            }
          }
        }
      }

      // Interleaved never-ending vertical feed: 16:9 hero video/episode cards + carousels (suppressed when real YT Home is active on All!)
      // On Expanded Landscape (Q4), consecutive HeroEpisodeCards pair into 2-column rows (~315dp tall!)
      if (!useLegacyFeedOnAll) {
        // Real FEwhat_to_watch Home feed already owns the All feed below Following + Continue listening.
      } else if (isPairedHeroLayout) {
        items(
          items = groupedBlocks,
          key = { g -> g.joinToString("_") { it.key } },
          contentType = { g ->
            if (g.first() is PodcastFeedBlock.HeroEpisodeCard) "hero_episode" else "carousel"
          },
        ) { group ->
          if (group.size == 2) {
            androidx.compose.runtime.CompositionLocalProvider(
              echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp provides ((heroPaneW - 16.dp) / 2f).coerceAtLeast(300.dp),
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().animateItem(),
              ) {
                renderFeedBlock(group[0], Modifier.weight(1f))
                renderFeedBlock(group[1], Modifier.weight(1f))
              }
            }
          } else {
            val single = group[0]
            if (single is PodcastFeedBlock.HeroEpisodeCard) {
              androidx.compose.runtime.CompositionLocalProvider(
                echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp provides ((heroPaneW - 16.dp) / 2f).coerceAtLeast(300.dp),
              ) {
                Row(modifier = Modifier.fillMaxWidth().animateItem()) {
                  renderFeedBlock(single, Modifier.weight(1f))
                  Spacer(Modifier.weight(1f))
                }
              }
            } else {
              renderFeedBlock(single, Modifier.animateItem())
            }
          }
        }
      } else {
        items(
          items = feedBlocks,
          key = { it.key },
          contentType = { block ->
            when (block) {
              is PodcastFeedBlock.HeroEpisodeCard -> "hero_episode"
              is PodcastFeedBlock.HorizontalCarousel -> "carousel"
            }
          },
        ) { block ->
          renderFeedBlock(block, Modifier.animateItem())
        }
      }

      // Compact Explore by Topic strip (hidden on Downloaded / Saved pills & when real YT Home owns All)
      if (useLegacyFeedOnAll && showFollowingAndContinue && !isLoading && feedBlocks.isNotEmpty()) {
        item(key = "podcast_explore_topics", contentType = "explore_topics") {
          Column(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "Explore by topic",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = CadenceTokens.textPrimary,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyRow(
              contentPadding = PaddingValues(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              val topics =
                listOf(
                  "History" to "history",
                  "Business" to "business startups finance",
                  "Science" to "science curiosity",
                  "Tech & AI" to "technology AI",
                  "Philosophy" to "philosophy psychology",
                )
              items(
                items = topics,
                key = { (label, _) -> "topic_$label" },
                contentType = { "topic_chip" },
              ) { (label, query) ->
                androidx.compose.material3.Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = CadenceTokens.surfaceSheet,
                  modifier =
                    Modifier.clip(RoundedCornerShape(12.dp))
                      .clickable {
                        viewModel.loadDiscoverShows(categoryQuery = query, categoryLabel = label)
                        navController.navigate("choose_podcasts")
                      },
                ) {
                  Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CadenceTokens.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                  )
                }
              }
            }
          }
        }
      }

      if (useLegacyFeedOnAll && isLoadingMore) {
        item(key = "podcast_loading_more", contentType = "loading_more") {
          Box(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            contentAlignment = Alignment.Center,
          ) {
            echo.music.iad1tya.ui.component.CadenceSoundwaveLoader(
              barCount = 5,
              maxBarHeight = 24.dp,
            )
          }
        }
      } else if (useLegacyFeedOnAll && showFollowingAndContinue && loadMoreError && feedBlocks.isNotEmpty()) {
        item(key = "podcast_load_more_error", contentType = "load_more_error") {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp),
          ) {
            Text(
              text = "Couldn't load more episodes",
              color = CadenceTokens.textSecondary,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
            )
            androidx.compose.material3.Surface(
              shape = CircleShape,
              color = CadenceTokens.surfaceSheet,
              modifier = Modifier.clip(CircleShape).clickable { viewModel.retryLoadMore() },
            ) {
              Text(
                text = "Retry",
                color = CadenceTokens.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
              )
            }
          }
        }
      } else if (useLegacyFeedOnAll && showFollowingAndContinue && paginationExhausted && feedBlocks.isNotEmpty()) {
        item(key = "podcast_all_caught_up", contentType = "caught_up") {
          Box(
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "All caught up",
              color = CadenceTokens.textSecondary,
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      }

      if (useLegacyFeedOnAll && isLoading && feedBlocks.isEmpty()) {
        item(key = "podcast_loading", contentType = "loading") {
          PodcastFeedShimmer()
        }
      } else if (useLegacyFeedOnAll && showFollowingAndContinue && !isLoading && feedBlocks.isEmpty()) {
        item(key = "podcast_empty", contentType = "empty") {
          val (emptyTitle, emptyActionLabel, onEmptyAction) =
            when (activeFilter) {
              echo.music.iad1tya.viewmodels.PodcastFeedFilter.FOLLOWING ->
                Triple(
                  if (podcasts.isEmpty()) "Follow shows to see new episodes here"
                  else "No new episodes from followed shows yet",
                  if (podcasts.isEmpty()) "Find podcasts" else "Refresh",
                ) {
                  if (podcasts.isEmpty()) navController.navigate("choose_podcasts")
                  else viewModel.refresh()
                }
              echo.music.iad1tya.viewmodels.PodcastFeedFilter.UNPLAYED ->
                Triple(
                  "You're all caught up on unplayed episodes",
                  "Show all",
                ) { viewModel.setFeedFilter(echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL) }
              echo.music.iad1tya.viewmodels.PodcastFeedFilter.DOWNLOADED,
              echo.music.iad1tya.viewmodels.PodcastFeedFilter.SAVED,
              echo.music.iad1tya.viewmodels.PodcastFeedFilter.SUBSCRIPTIONS,
              echo.music.iad1tya.viewmodels.PodcastFeedFilter.PODCASTS,
              echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL ->
                Triple(
                  stringResource(R.string.library_podcast_empty),
                  "Refresh",
                ) { viewModel.refresh() }
            }
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 32.dp).animateItem(),
          ) {
            Icon(
              painter = painterResource(R.drawable.radio),
              contentDescription = null,
              tint = CadenceTokens.textSecondary.copy(alpha = 0.7f),
              modifier = Modifier.size(40.dp),
            )
            Text(
              text = emptyTitle,
              color = CadenceTokens.textSecondary,
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Medium,
            )
            androidx.compose.material3.Surface(
              shape = CircleShape,
              color = CadenceTokens.surfaceSheet,
              modifier = Modifier.clip(CircleShape).clickable(onClick = onEmptyAction),
            ) {
              Text(
                text = emptyActionLabel,
                color = CadenceTokens.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
              )
            }
          }
        }
      }

      item(key = "podcast_bottom_spacer", contentType = "spacer") {
        Spacer(Modifier.height(16.dp))
      }
    }

    // Pinned Sticky Chrome matching HomeStickyHeader (Row 1 Header + Row 2 Filter Pills + GPU Scrim)
    val canvasColor = CadenceTokens.canvas
    val themedScrimBrush =
      remember(canvasColor) {
        Brush.verticalGradient(
          0.0f to canvasColor,
          0.88f to canvasColor,
          1.0f to Color.Transparent,
        )
      }
    val chipRowState = rememberLazyListState()
    val showChipStartFade by remember {
      derivedStateOf {
        chipRowState.firstVisibleItemIndex > 0 || chipRowState.firstVisibleItemScrollOffset > 0
      }
    }
    val chipFadeBrush =
      remember(canvasColor) {
        Brush.horizontalGradient(0.0f to canvasColor, 1.0f to Color.Transparent)
      }

    Box(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
      // Scroll-phase-only sticky scrim (zero GPU blur, zero clock bleed)
      Box(
        modifier =
          Modifier.matchParentSize()
            .graphicsLayer { alpha = headerScrollFractionProvider().coerceIn(0f, 1f) }
            .background(themedScrimBrush),
      )
      Column(
        modifier = Modifier.fillMaxWidth().statusBarsPadding(),
      ) {
        // Row 1: Compact AccountAvatar + "Podcasts" (tap to scroll top) + 3 monochrome icons
        Row(
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 12.dp, end = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.weight(1f).clickable {
                coroutineScope.launch { lazyListState.animateScrollToItem(0) }
              },
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(40.dp)
                  .clip(CircleShape)
                  .clickable {
                    podcastAccountDrawer.open(
                      name = podcastAccountName.ifBlank { "Guest" },
                      imageUrl = podcastAccountImageUrl,
                    )
                  },
            ) {
              echo.music.iad1tya.ui.screens.home.AccountAvatar(
                name = podcastAccountName.ifBlank { "Guest" },
                imageUrl = podcastAccountImageUrl,
                size = 32.dp,
              )
            }
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Podcasts",
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = (-0.35).sp,
              color = CadenceTokens.textPrimary,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(48.dp)
                  .clip(CircleShape)
                  .clickable { navController.navigate("manage_following") { launchSingleTop = true } },
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(CadenceTokens.surfaceSheet),
              ) {
                Icon(
                  imageVector = androidx.compose.material.icons.Icons.Rounded.Tune,
                  contentDescription = "Manage following & choices",
                  tint = CadenceTokens.textPrimary,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(48.dp)
                  .clip(CircleShape)
                  .clickable {
                    echo.music.iad1tya.ui.screens.search.PodcastSearchLaunchTrigger.pendingOpen = true
                    navController.navigate(echo.music.iad1tya.ui.screens.Screens.Search.route) {
                      launchSingleTop = true
                    }
                  },
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(CadenceTokens.surfaceSheet),
              ) {
                Icon(
                  painter = painterResource(R.drawable.search),
                  contentDescription = "Search podcasts & channels",
                  tint = CadenceTokens.textPrimary,
                  modifier = Modifier.size(19.dp),
                )
              }
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(48.dp)
                  .clip(CircleShape)
                  .clickable {
                    val nextMode = autoplayController.cycleAutoplayMode()
                    val msg =
                      when (nextMode) {
                        PodcastFeedAutoplayController.AUTOPLAY_WIFI_ONLY -> "Video previews: Wi-Fi only"
                        PodcastFeedAutoplayController.AUTOPLAY_ALWAYS -> "Video previews: Always on"
                        else -> "Video previews: Off"
                      }
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = msg,
                      snackbarHostState = snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                    )
                  },
            ) {
              Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(CadenceTokens.surfaceSheet),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  painter =
                    painterResource(
                      if (autoplayMode != PodcastFeedAutoplayController.AUTOPLAY_OFF) R.drawable.ic_smart_display
                      else R.drawable.volume_off,
                    ),
                  contentDescription = "Cycle video preview mode",
                  tint = CadenceTokens.textPrimary,
                  modifier = Modifier.size(19.dp),
                )
                if (autoplayMode != PodcastFeedAutoplayController.AUTOPLAY_OFF) {
                  Box(
                    modifier =
                      Modifier.align(Alignment.TopEnd)
                        .padding(top = 5.dp, end = 5.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                          if (autoplayMode == PodcastFeedAutoplayController.AUTOPLAY_WIFI_ONLY) CadenceTokens.positive
                          else Color.White,
                        ),
                  )
                }
              }
            }
          }
        }

        // Row 2: Pinned honest Filter Pills (All · Unplayed · Following · Downloaded · Saved)
        Box(modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
          LazyRow(
            state = chipRowState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
          ) {
            items(
              items = echo.music.iad1tya.viewmodels.PodcastFeedFilter.entries,
              key = { it.name },
              contentType = { "feed_filter_chip" },
            ) { filter ->
              val selected = activeFilter == filter
              echo.music.iad1tya.ui.component.CadenceFilterChip(
                label = filter.label,
                selected = selected,
                onClick = {
                  if (selected && filter != echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL) {
                    viewModel.setFeedFilter(echo.music.iad1tya.viewmodels.PodcastFeedFilter.ALL)
                  } else {
                    viewModel.setFeedFilter(filter)
                  }
                  coroutineScope.launch { lazyListState.animateScrollToItem(0) }
                },
              )
            }
          }
          if (showChipStartFade) {
            Box(
              modifier =
                Modifier.align(Alignment.CenterStart)
                  .width(24.dp)
                  .height(44.dp)
                  .background(chipFadeBrush),
            )
          }
        }

        // Row 3 (contextual): Server-driven YouTube Home topic chips on All (cookie OR TV OAuth)
        if (showTopicChipsRow) {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp),
          ) {
            items(items = topicChips, key = { "yt_chip_${it.id}" }) { chip ->
              echo.music.iad1tya.ui.component.CadenceFilterChip(
                label = chip.title,
                selected = chip.isSelected,
                onClick = {
                  coroutineScope.launch {
                    echo.music.iad1tya.videohub.VideoHubRepository.selectTopicChip(chip)
                    lazyListState.animateScrollToItem(0)
                  }
                },
              )
            }
          }
        }
      }
    }
    }

  if (showVideoHubSignInSheet) {
    echo.music.iad1tya.videohub.VideoHubSignInSheet(
      onDismiss = { showVideoHubSignInSheet = false },
      musicSignedIn = !com.music.innertube.YouTube.cookie.isNullOrBlank(),
      onOpenMusicLogin = { navController.navigate("login") },
    )
  }
  }

  // Full-screen Podcast Continue Listening screen (replaces cramped modal sheet & Music History!)
  if (showContinueListeningSheet.value) {
    val fullBg =
      if (MaterialTheme.colorScheme.background == androidx.compose.ui.graphics.Color.White)
        MaterialTheme.colorScheme.background
      else echo.music.iad1tya.ui.theme.CadenceTokens.canvas
    androidx.compose.ui.window.Dialog(
      onDismissRequest = { showContinueListeningSheet.value = false },
      properties =
        androidx.compose.ui.window.DialogProperties(
          usePlatformDefaultWidth = false,
          decorFitsSystemWindows = false,
        ),
    ) {
      val clLayout = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize(),
      ) {
      Column(
        modifier =
          Modifier
            .then(
              if (clLayout.isCompactPhone) Modifier.fillMaxSize()
              else Modifier
                .widthIn(max = echo.music.iad1tya.ui.theme.CadenceTokens.sheetMaxWidthExpanded)
                .fillMaxWidth()
                .heightIn(max = (clLayout.windowHeightDp * 0.86f).coerceAtLeast(320.dp))
                .clip(RoundedCornerShape(24.dp)),
            )
            .background(fullBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
        ) {
          IconButton(onClick = { showContinueListeningSheet.value = false }) {
            Icon(
              painter = painterResource(R.drawable.arrow_back),
              contentDescription = "Back",
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(22.dp),
            )
          }
          Spacer(Modifier.width(4.dp))
          Text(
            text = "Continue listening",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }
        if (episodesInProgress.isEmpty()) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize().padding(32.dp),
          ) {
            Text(
              text = "No episodes in progress",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 15.sp,
            )
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
          ) {
            items(
              items = episodesInProgress,
              key = { "cl_${it.id}" },
              contentType = { "continue_listening_row" },
            ) { ep ->
              val remainText =
                echo.music.iad1tya.utils.formatCompactDuration(ep.remainingMs)
                  .takeIf { it.isNotBlank() }
                  ?.let { "$it left" }
              val cleanShow =
                ep.show?.takeIf { it.isNotBlank() }?.let {
                  echo.music.iad1tya.podcast.VerifiedChannelResolver.sanitizeChannelName(it)
                }?.takeIf { it.isNotBlank() }
              val meta = listOfNotNull(cleanShow, remainText).joinToString(" • ")
              val progressFrac =
                if (ep.durationMs > 0L) (ep.positionMs.toFloat() / ep.durationMs.toFloat()).coerceIn(0f, 1f)
                else 0f

              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable {
                      showContinueListeningSheet.value = false
                      val epSong =
                        SongItem(
                          id = ep.id,
                          title = ep.title,
                          artists =
                            listOfNotNull(
                              ep.show?.let { com.music.innertube.models.Artist(name = it, id = ep.showBrowseId) },
                            ),
                          thumbnail = ep.thumbnailUrl.orEmpty(),
                          explicit = false,
                          duration = (ep.durationMs / 1000L).toInt().takeIf { it > 0 },
                          musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
                        )
                      watchEpisodeVideo(epSong, ep.title, listOf(epSong), false)
                    }
                    .padding(horizontal = 20.dp, vertical = 10.dp),
              ) {
                val clThumbReq =
                  remember(ep.thumbnailUrl) {
                    echo.music.iad1tya.utils.ArtworkCacheKey.request(
                      context = context,
                      rawUrl = ep.thumbnailUrl,
                      sizePx = 252,
                      widthPx = 252,
                      heightPx = 142,
                    )
                  }
                AsyncImage(
                  model = clThumbReq,
                  contentDescription = ep.title,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.width(84.dp)
                      .aspectRatio(16f / 9f)
                      .clip(RoundedCornerShape(8.dp))
                      .background(CadenceTokens.surfaceCard),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = ep.title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    lineHeight = 18.sp,
                    overflow = TextOverflow.Ellipsis,
                  )
                  if (meta.isNotBlank()) {
                    Text(
                      text = meta,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      style = androidx.compose.ui.text.TextStyle(
                        fontSize = 12.sp,
                        fontFeatureSettings = "tnum",
                      ),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                  ) {
                    Box(
                      modifier =
                        Modifier.fillMaxWidth(progressFrac)
                          .height(3.dp)
                          .clip(CircleShape)
                          .background(CadenceTokens.positive),
                    )
                  }
                }
                IconButton(
                  onClick = {
                    PodcastProgress.dismiss(ep.id)
                    echo.music.iad1tya.ui.component.showCadenceFeedback(
                      message = "Removed from Continue listening",
                      snackbarHostState = snackbarHostState,
                      scope = coroutineScope,
                      context = context,
                      actionLabel = "Undo",
                      onAction = { PodcastProgress.restore(ep.id) },
                    )
                  },
                ) {
                  Icon(
                    painter = painterResource(R.drawable.close),
                    contentDescription = "Remove",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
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

  // New rounded Episode Options Bottom Sheet (replaces raw floating DropdownMenu)
  optionsSheetTarget?.let { ep ->
    val verified = verifiedChannels[ep.id]
    val chName = verified?.cleanName ?: ep.artists.firstOrNull()?.name.orEmpty()
    val chId = verified?.channelId ?: ep.artists.firstOrNull()?.id
    val posMs =
      autoplayController.currentPositionMs(ep.id)
        .takeIf { it > 0L }
        ?: PodcastProgress.get(ep.id)?.positionMs
        ?: 0L
    PodcastEpisodeOptionsSheet(
      item = ep,
      channelName = chName,
      showBrowseId = chId,
      isSaved = ep.id in savedEpisodeIds,
      currentPositionMs = posMs,
      onDismiss = { optionsSheetTarget = null },
      onWatchVideo = { watchEpisodeVideo(ep, chName.ifBlank { ep.title }, null, false) },
      onPlayAudio = {
        val feedEpisodes =
          feedBlocks.filterIsInstance<PodcastFeedBlock.HeroEpisodeCard>().map { it.item }
            .ifEmpty { listOf(ep) }
        playEpisodeAudio(ep, chName.ifBlank { ep.title }, feedEpisodes)
      },
      onToggleSave = {
        viewModel.toggleSavedEpisode(
          episodeId = ep.id,
          title = ep.title,
          showTitle = chName.ifBlank { null },
          showBrowseId = chId,
          thumbnailUrl = ep.thumbnail,
          durationMs = (ep.duration ?: 0) * 1000L,
          onRemoteSyncFailed = {
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Saved locally — will sync to Watch Later online",
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
            )
          },
        )
      },
      onDownloadClick = { dlState -> toggleEpisodeDownload(ep, dlState) },
      onPlayNext = {
        playerConnection?.playNext(ep.toMediaMetadata().toMediaItem())
        echo.music.iad1tya.ui.component.showCadenceFeedback(
          message = "Playing next",
          snackbarHostState = snackbarHostState,
          scope = coroutineScope,
          context = context,
        )
      },
      onAddToQueue = {
        playerConnection?.addToQueue(listOf(ep.toMediaMetadata().toMediaItem()))
        echo.music.iad1tya.ui.component.showCadenceFeedback(
          message = "Added to queue",
          snackbarHostState = snackbarHostState,
          scope = coroutineScope,
          context = context,
        )
      },
      onTogglePlayed = { markPlayed ->
        if (markPlayed) {
          PodcastProgress.markFinished(ep.toMediaMetadata(), (ep.duration ?: 0) * 1000L)
        } else {
          PodcastProgress.markUnplayed(ep.id)
        }
        echo.music.iad1tya.ui.component.showCadenceFeedback(
          message = if (markPlayed) "Marked as played" else "Marked as unplayed",
          snackbarHostState = snackbarHostState,
          scope = coroutineScope,
          context = context,
          actionLabel = "Undo",
          onAction = {
            if (markPlayed) PodcastProgress.markUnplayed(ep.id)
            else PodcastProgress.markFinished(ep.toMediaMetadata(), (ep.duration ?: 0) * 1000L)
          },
        )
      },
      onShare = {
        rootShareSheet?.invoke(
          echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
            id = ep.id,
            title = ep.title,
            subtitle = chName,
            thumbnailUrl = ep.thumbnail,
            positionMs = posMs,
            durationMs = (ep.duration ?: 0) * 1000L,
          ),
        )
      },
      onViewDetails = { detailsSheetTarget = ep },
      onGoToChannel = { target ->
        echo.music.iad1tya.podcast.PodcastNavigation.openVerifiedCreatorForEpisode(
          navController = navController,
          scope = coroutineScope,
          videoId = ep.id,
          knownChannelId = verified?.channelId,
          fallbackShowId = target,
          onFailure = {
            echo.music.iad1tya.ui.component.showCadenceFeedback(
              message = "Couldn't verify channel right now",
              snackbarHostState = snackbarHostState,
              scope = coroutineScope,
              context = context,
            )
          },
        )
      },
      onNotInterested = {
        viewModel.dismissEpisode(ep.id)
        echo.music.iad1tya.ui.component.showCadenceFeedback(
          message = "Removed from feed",
          snackbarHostState = snackbarHostState,
          scope = coroutineScope,
          context = context,
          actionLabel = "Undo",
          onAction = { viewModel.restoreEpisode(ep.id) },
        )
      },
      onHideChannel = {
        val safeName = chName.ifBlank { "channel" }
        val chKey =
          verified?.channelId?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
            ?: chId?.takeIf { it.isNotBlank() }?.let { echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(it) }
            ?: safeName.trim().lowercase()
        viewModel.hideChannel(chKey, safeName)
        echo.music.iad1tya.ui.component.showCadenceFeedback(
          message = "Hidden $safeName",
          snackbarHostState = snackbarHostState,
          scope = coroutineScope,
          context = context,
          actionLabel = "Undo",
          onAction = { viewModel.unhideChannel(chKey) },
        )
      },
    )
  }

  detailsSheetTarget?.let { ep ->
    PodcastEpisodeDetailsSheet(
      episode = ep,
      showTitle = verifiedChannels[ep.id]?.cleanName ?: ep.artists.firstOrNull()?.name,
      showBrowseId = verifiedChannels[ep.id]?.channelId ?: ep.artists.firstOrNull()?.id,
      navController = navController,
      onDismiss = { detailsSheetTarget = null },
    )
  }
}
