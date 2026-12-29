package echo.music.iad1tya.ui.screens.podcast

import android.content.Context
import android.content.Intent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.LinearProgressIndicator
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import echo.music.iad1tya.utils.EpisodeDateFormatter
import echo.music.iad1tya.utils.EpisodeDescriptionSanitizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.delay
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import echo.music.iad1tya.utils.makeTimeString
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.NewPipeChannelPage
import com.music.innertube.NewPipeChannelPlaylist
import com.music.innertube.NewPipeChannelVideo
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.podcast.PodcastContentRepository
import echo.music.iad1tya.ui.component.CadenceModalSheet
import echo.music.iad1tya.ui.component.LocalSnackbarHostState
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.ListenerFormatUtils
import kotlinx.coroutines.launch

@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
interface PodcastChannelEntryPoint {
  fun podcastShows(): echo.music.iad1tya.utils.PodcastShowStore
}

/**
 * Theme-aware Podcast & Creator Channel Screen:
 * Strictly blocks Shorts and 0-duration live/upcoming items; displays long-form VODs (>= 61s)
 * newest-first as Spotify-style Episode cards in the "Episodes" tab alongside the creator's
 * "Shows" tab with smooth infinite scroll, Retry footer, and server-side in-channel search.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodcastChannelScreen(
  navController: NavController,
  channelId: String,
) {
  val context = LocalContext.current
  val channelDb = echo.music.iad1tya.LocalDatabase.current
  val podcastShowStore =
    remember(context) {
      dagger.hilt.android.EntryPointAccessors.fromApplication(
        context.applicationContext,
        PodcastChannelEntryPoint::class.java,
      ).podcastShows()
    }
  val followedKeysLive by echo.music.iad1tya.podcast.PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
  val showChannelLinksLive by echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.collectAsStateWithLifecycle()
  val notifyMutedIdsState by podcastShowStore.notifyMutedIds.collectAsStateWithLifecycle()
  val defaultPlayNextMap by podcastShowStore.defaultPlayNextMap.collectAsStateWithLifecycle()
  val rootShareSheet = echo.music.iad1tya.ui.component.LocalShareSheet.current
  val downloadCoordinator = echo.music.iad1tya.LocalDownloadCoordinator.current
  val downloadUtil = echo.music.iad1tya.LocalDownloadUtil.current
  val downloads by downloadUtil.downloads.collectAsStateWithLifecycle()
  val episodeProgressMap by echo.music.iad1tya.utils.PodcastProgress.entries.collectAsStateWithLifecycle()
  val feedbackSnackbar = LocalSnackbarHostState.current
  val feedbackScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val bgColor = if (isNothing) nothingTokens.canvas else MaterialTheme.colorScheme.background
  val cardColor =
    if (isNothing) nothingTokens.surface1 else MaterialTheme.colorScheme.surfaceContainerLow
  val textPrimary = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface
  val textSecondary =
    if (isNothing) nothingTokens.textSecondary else MaterialTheme.colorScheme.onSurfaceVariant
  val accentColor = if (isNothing) NothingRed else MaterialTheme.colorScheme.primary
  val onAccentColor = if (isNothing) Color.White else MaterialTheme.colorScheme.onPrimary

  var channelPage by remember(channelId) { mutableStateOf<NewPipeChannelPage?>(null) }
  var isLoading by remember(channelId) { mutableStateOf(true) }
  var showAboutSheet by rememberSaveable(channelId) { mutableStateOf(false) }
  var showChannelOptionsSheet by rememberSaveable(channelId) { mutableStateOf(false) }
  var heroTint by remember(channelId) { mutableStateOf(Color(0xFF1F2A28)) }
  val resolvedChannelKey = channelPage?.channelId?.ifBlank { channelId } ?: channelId
  val isFollowing =
    remember(followedKeysLive, showChannelLinksLive, channelId, resolvedChannelKey) {
      echo.music.iad1tya.podcast.PodcastFollowRepository.isFollowedIn(
        followedSnapshot = followedKeysLive,
        linksSnapshot = showChannelLinksLive,
        targetId = resolvedChannelKey,
        linkedChannelId = channelId.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) },
      )
    }
  val notifyNewEpisodes =
    echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(resolvedChannelKey) !in notifyMutedIdsState &&
      echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(channelId) !in notifyMutedIdsState
  val defaultPlayNext =
    defaultPlayNextMap[echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(resolvedChannelKey)]
      ?: defaultPlayNextMap[echo.music.iad1tya.podcast.PodcastIdNormalizer.canonicalKey(channelId)]
      ?: true

  val episodesList = remember(channelId) { mutableStateListOf<NewPipeChannelVideo>() }
  val playlistsList = remember(channelId) { mutableStateListOf<NewPipeChannelPlaylist>() }
  var hasMoreEpisodes by remember(channelId) { mutableStateOf(false) }
  var hasMorePlaylists by remember(channelId) { mutableStateOf(false) }
  var isLoadingMoreEpisodes by remember(channelId) { mutableStateOf(false) }
  var loadMoreEpisodesError by remember(channelId) { mutableStateOf(false) }
  var isLoadingMorePlaylists by remember(channelId) { mutableStateOf(false) }

  var isRefreshing by remember(channelId) { mutableStateOf(false) }
  var isDeltaSyncing by remember(channelId) { mutableStateOf(false) }
  var newUploadsCount by remember(channelId) { mutableIntStateOf(0) }
  var isChannelSearchOpen by rememberSaveable(channelId) { mutableStateOf(false) }
  var channelSearchQuery by rememberSaveable(channelId) { mutableStateOf("") }
  var channelSearchResults by remember(channelId) { mutableStateOf<List<NewPipeChannelVideo>>(emptyList()) }
  var isSearchingChannel by remember(channelId) { mutableStateOf(false) }
  var searchGeneration by remember(channelId) { mutableIntStateOf(0) }

  val listState = rememberLazyListState()

  fun applyPage(loaded: NewPipeChannelPage, preserveScroll: Boolean = false) {
    val anchorKey =
      if (preserveScroll && listState.firstVisibleItemIndex >= 2) {
        listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key
      } else null
    val anchorOffset = if (anchorKey != null) listState.firstVisibleItemScrollOffset else 0

    channelPage = loaded
    episodesList.clear()
    playlistsList.clear()
    // Locked-in rule: drop Shorts and all 0-duration / live / upcoming items until VOD >= 61s.
    val orderedCandidates =
      (loaded.videos + loaded.podcasts)
        .filter { !it.isShort && (it.durationSec ?: 0) >= 61 }
        .distinctBy { it.id }
    episodesList.addAll(orderedCandidates)
    playlistsList.addAll(loaded.playlists.distinctBy { it.id })
    hasMoreEpisodes = loaded.hasMoreVideos
    hasMorePlaylists = loaded.hasMorePlaylists
    loadMoreEpisodesError = false
    val resolvedNotifyKey = loaded.channelId.ifBlank { channelId }
    if (echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(resolvedNotifyKey) && playlistsList.isNotEmpty()) {
      echo.music.iad1tya.podcast.ShowChannelLinkStore.linkAll(
        showIds = playlistsList.map { it.id },
        channelId = resolvedNotifyKey,
        context = context,
      )
    }
    if (loaded.name.isNotBlank()) {
      feedbackScope.launch(Dispatchers.IO) {
        context.getSharedPreferences("podcast_known_episodes", Context.MODE_PRIVATE)
          .edit()
          .putString("name_$resolvedNotifyKey", loaded.name)
          .apply()
      }
    }
    // Persist verified real episode count (never page-1 size) into Room so Library stays accurate.
    val realShowCount =
      loaded.totalVideoCount?.takeIf { it > 0 }
        ?: loaded.playlists
          .firstOrNull { it.title.equals(loaded.name, ignoreCase = true) }
          ?.streamCount
          ?.takeIf { it > 0 }
    if (realShowCount != null && echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(resolvedNotifyKey)) {
      val keysToCheck =
        (listOf(resolvedNotifyKey, channelId) + playlistsList.map { it.id })
          .filter { it.isNotBlank() }
          .distinct()
      channelDb.query {
        playlistsMatchingKeysBlocking(keysToCheck).forEach { entity ->
          if (entity.remoteSongCount != realShowCount) {
            update(entity.copy(remoteSongCount = realShowCount))
          }
        }
      }
    }
    if (anchorKey != null) {
      feedbackScope.launch {
        val idx =
          listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == anchorKey }?.index
            ?: episodesList.indexOfFirst { "ep_${it.id}" == anchorKey }.takeIf { it >= 0 }
        if (idx != null) {
          runCatching { listState.scrollToItem(idx, anchorOffset) }
        }
      }
    }
  }

  suspend fun reloadChannel(forceRefresh: Boolean) {
    if (forceRefresh) {
      isRefreshing = true
    } else {
      val cached =
        withContext(Dispatchers.IO) { PodcastContentRepository.loadChannelCached(channelId) }
      if (cached != null && cached.videos.isNotEmpty()) {
        applyPage(cached, preserveScroll = false)
        isLoading = false
        isDeltaSyncing = true
      } else {
        isLoading = true
      }
    }
    val syncResult = PodcastContentRepository.syncChannel(channelId, forceRefresh = forceRefresh)
    if (syncResult != null) {
      val hadItems = episodesList.isNotEmpty()
      applyPage(syncResult.page, preserveScroll = !forceRefresh && hadItems)
      if (syncResult.newSinceLastVisitCount > 0) {
        newUploadsCount = syncResult.newSinceLastVisitCount
      }
    }
    isLoading = false
    isRefreshing = false
    isDeltaSyncing = false
  }

  LaunchedEffect(channelId) {
    reloadChannel(forceRefresh = false)
  }

  // Extract smooth Spotify-style header tint from channel avatar via shared 96x96 LRU cache
  val avatarForTint = channelPage?.avatarUrl
  LaunchedEffect(avatarForTint) {
    val url = avatarForTint?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
    val entry =
      echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
        context = context,
        url = url,
        fallbackColor = heroTint,
      ) ?: return@LaunchedEffect
    val palette = entry.palette
    val raw =
      palette.darkVibrantSwatch?.rgb
        ?: palette.mutedSwatch?.rgb
        ?: palette.dominantSwatch?.rgb
        ?: return@LaunchedEffect
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(raw, hsl)
    hsl[1] = hsl[1].coerceIn(0.16f, 0.44f)
    hsl[2] = hsl[2].coerceIn(0.14f, 0.28f)
    heroTint = Color(ColorUtils.HSLToColor(hsl))
  }
  val animatedHeroTint by
    animateColorAsState(
      targetValue = if (isNothing) nothingTokens.surface1 else heroTint,
      animationSpec = tween(320),
      label = "channelHeroTint",
    )

  // Server-side in-channel search (debounced 250ms with generation guard against stale races)
  LaunchedEffect(isChannelSearchOpen, channelSearchQuery, channelPage?.channelId) {
    val q = channelSearchQuery.trim()
    val gen = ++searchGeneration
    if (!isChannelSearchOpen || q.length < 2) {
      channelSearchResults = emptyList()
      isSearchingChannel = false
      return@LaunchedEffect
    }
    delay(250L)
    if (gen != searchGeneration) return@LaunchedEffect
    isSearchingChannel = true
    val targetId = channelPage?.channelId?.ifBlank { channelId } ?: channelId
    val hits =
      PodcastContentRepository.searchWithinChannel(
        channelId = targetId,
        query = q,
        channelNameHint = channelPage?.name.orEmpty(),
      )
    if (gen == searchGeneration) {
      channelSearchResults = hits
      isSearchingChannel = false
    }
  }

  val tabs = remember { listOf("Episodes", "Shows") }
  var selectedTab by rememberSaveable(channelId) { mutableIntStateOf(0) }
  var autoSwitchedToPlaylists by rememberSaveable(channelId) { mutableStateOf(false) }
  LaunchedEffect(isLoading, episodesList.size, playlistsList.size) {
    if (!isLoading && !autoSwitchedToPlaylists && episodesList.isEmpty() && playlistsList.isNotEmpty()) {
      selectedTab = 1
      autoSwitchedToPlaylists = true
    }
  }
  var oldestFirst by rememberSaveable(channelId) { mutableStateOf(false) }
  var unplayedOnly by rememberSaveable(channelId) { mutableStateOf(false) }
  var downloadedOnly by rememberSaveable(channelId) { mutableStateOf(false) }
  var menuEpisode by remember(channelId) { mutableStateOf<NewPipeChannelVideo?>(null) }
  var saveEpisodeTarget by remember(channelId) { mutableStateOf<SongItem?>(null) }
  val prefSavedEpisodeIds by
    remember(context) {
      echo.music.iad1tya.utils.SavedEpisodesStore.observeIdsStatic(context)
    }.collectAsStateWithLifecycle(initialValue = emptySet())
  val yourEpisodesSongs by
    remember(channelDb) {
      channelDb.playlistSongs(
        echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID,
      )
    }.collectAsStateWithLifecycle(initialValue = emptyList())
  val savedEpisodeIds =
    remember(yourEpisodesSongs, prefSavedEpisodeIds) {
      buildSet {
        addAll(prefSavedEpisodeIds)
        yourEpisodesSongs.forEach { add(it.song.id) }
      }
    }
  val haptic = LocalHapticFeedback.current
  // Single shared LazyListState keeps the sticky TopAppBar + tab bar perfectly in sync on BOTH tabs.
  val episodesScrollState = listState
  val playlistsScrollState = listState
  val activeListState = listState
  val isCollapsed by
    remember {
      derivedStateOf {
        activeListState.firstVisibleItemIndex >= 2 ||
          (activeListState.firstVisibleItemIndex == 1 && activeListState.firstVisibleItemScrollOffset > 120)
      }
    }

  suspend fun loadNextEpisodesPage() {
    val resolvedId = channelPage?.channelId ?: return
    if (isLoadingMoreEpisodes || !hasMoreEpisodes) return
    isLoadingMoreEpisodes = true
    loadMoreEpisodesError = false
    val result = PodcastContentRepository.loadMoreChannelEpisodesResult(resolvedId)
    if (result.error) {
      loadMoreEpisodesError = true
    } else {
      val existingIds = episodesList.map { it.id }.toHashSet()
      result.episodes
        .filter { it.id !in existingIds && !it.isShort && (it.durationSec ?: 0) >= 61 }
        .forEach { episodesList.add(it) }
      hasMoreEpisodes = result.hasMore
    }
    isLoadingMoreEpisodes = false
  }

  // Infinite scroll trigger for Episodes tab (paused during in-channel search or error retry state)
  val shouldLoadMoreEpisodes by
    remember {
      derivedStateOf {
        val lastVisible = episodesScrollState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        val total = episodesScrollState.layoutInfo.totalItemsCount
        val searching = isChannelSearchOpen && channelSearchQuery.trim().length >= 2
        selectedTab == 0 && !searching && !loadMoreEpisodesError &&
          hasMoreEpisodes && !isLoadingMoreEpisodes && total > 0 && lastVisible >= total - 3
      }
    }
  LaunchedEffect(shouldLoadMoreEpisodes, channelPage?.channelId) {
    if (!shouldLoadMoreEpisodes) return@LaunchedEffect
    loadNextEpisodesPage()
  }

  // Infinite scroll trigger for Playlists tab
  val shouldLoadMorePlaylists by
    remember {
      derivedStateOf {
        val lastVisible = playlistsScrollState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        val total = playlistsScrollState.layoutInfo.totalItemsCount
        selectedTab == 1 && hasMorePlaylists && !isLoadingMorePlaylists && total > 0 && lastVisible >= total - 3
      }
    }
  LaunchedEffect(shouldLoadMorePlaylists, channelPage?.channelId) {
    val resolvedId = channelPage?.channelId ?: return@LaunchedEffect
    if (!shouldLoadMorePlaylists) return@LaunchedEffect
    isLoadingMorePlaylists = true
    val (more, stillMore) = PodcastContentRepository.loadMoreChannelPlaylists(resolvedId)
    val existingIds = playlistsList.map { it.id }.toHashSet()
    more.filter { it.id !in existingIds }.forEach { playlistsList.add(it) }
    hasMorePlaylists = stillMore
    isLoadingMorePlaylists = false
  }

  val page = channelPage
  val contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues()

  val shareChannel: () -> Unit = {
    val resolvedId = page?.channelId ?: channelId
    val openShare = rootShareSheet
    if (openShare != null) {
      openShare(
        echo.music.iad1tya.ui.component.CadenceShareTarget.PodcastShow(
          id = resolvedId,
          title = page?.name.orEmpty().ifBlank { "Podcast" },
          subtitle = "Podcast",
          thumbnailUrl = page?.avatarUrl,
        ),
      )
    } else {
      val shareUrl =
        if (resolvedId.startsWith("@")) "https://www.youtube.com/$resolvedId"
        else "https://cadenceplay.vercel.app/s/ch/$resolvedId"
      context.startActivity(
        Intent.createChooser(
          Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "${page?.name.orEmpty()}\n$shareUrl")
          },
          "Share creator",
        ),
      )
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(bgColor)) {
    when {
      isLoading -> {
        echo.music.iad1tya.ui.component.CadencePodcastChannelSkeleton(
          modifier = Modifier.fillMaxSize().statusBarsPadding(),
        )
      }
      page == null -> {
        Column(
          modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Text(
            text = "Channel unavailable",
            color = textPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
          )
          Spacer(Modifier.height(8.dp))
          Text(
            text = "Could not load this creator channel right now.",
            color = textSecondary,
            fontSize = 14.sp,
          )
        }
      }
      else -> {
        val playEpisode: (NewPipeChannelVideo) -> Unit = { vid ->
          val songItem =
            SongItem(
              id = vid.id,
              title = vid.title,
              artists = listOf(Artist(name = page.name, id = page.channelId)),
              duration = vid.durationSec,
              thumbnail = vid.thumbnailUrl.orEmpty(),
              musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
            )
          val queueSongs =
            page.videos.map { ep ->
              SongItem(
                id = ep.id,
                title = ep.title,
                artists = listOf(Artist(name = page.name, id = page.channelId)),
                duration = ep.durationSec,
                thumbnail = ep.thumbnailUrl.orEmpty(),
                musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
              )
            }.ifEmpty { listOf(songItem) }
          echo.music.iad1tya.podcast.PodcastPlayerLauncher.openEpisode(
            playerConnection = playerConnection,
            item = songItem,
            mode = echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO,
            queueItems = queueSongs,
            queueTitle = page.name,
            showBrowseId = page.channelId,
            showTitle = page.name,
          )
        }

        val queueEpisode: (NewPipeChannelVideo) -> Unit = { vid ->
          val songItem =
            SongItem(
              id = vid.id,
              title = vid.title,
              artists = listOf(Artist(name = page.name, id = page.channelId)),
              duration = vid.durationSec,
              thumbnail = vid.thumbnailUrl.orEmpty(),
              musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
            )
          val receipt = playerConnection?.addToQueueWithReceipt(listOf(songItem.toMediaItem()))
          showCadenceFeedback(
            message = "Added to queue",
            snackbarHostState = feedbackSnackbar,
            scope = feedbackScope,
            context = context,
            isLong = receipt != null && receipt.uids.isNotEmpty(),
            actionLabel = if (receipt != null && receipt.uids.isNotEmpty()) "Undo" else null,
            priority = receipt != null && receipt.uids.isNotEmpty(),
            onAction = receipt?.takeIf { it.uids.isNotEmpty() }?.let { r ->
              { playerConnection?.undoQueueInsert(r) }
            },
          )
        }

        val shareEpisode: (NewPipeChannelVideo) -> Unit = { vid ->
          if (rootShareSheet != null) {
            rootShareSheet(
              echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
                id = vid.id,
                title = vid.title,
                subtitle = page?.name.orEmpty().ifBlank { "Podcast" },
                thumbnailUrl = vid.thumbnailUrl ?: page?.avatarUrl,
                durationMs = (vid.durationSec?.toLong() ?: 0L) * 1000L,
              ),
            )
          } else {
            context.startActivity(
              Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(
                    Intent.EXTRA_TEXT,
                    "${vid.title}\nhttps://cadenceplay.vercel.app/e/v/${vid.id}",
                  )
                },
                "Share episode",
              ),
            )
          }
        }

        val pullRefreshState =
          androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
          state = pullRefreshState,
          isRefreshing = isRefreshing,
          onRefresh = { feedbackScope.launch { reloadChannel(forceRefresh = true) } },
          indicator = {
            echo.music.iad1tya.ui.component.CadencePullToRefreshIndicator(
              state = pullRefreshState,
              isRefreshing = isRefreshing,
              modifier = Modifier.align(Alignment.TopCenter),
            )
          },
          modifier = Modifier.fillMaxSize(),
        ) {
        val resumeProgress =
          remember(page.channelId, channelId, page.name, episodesList, episodeProgressMap) {
            val resolvedIdForResume = page.channelId.ifBlank { channelId }
            val epIdsForResume = episodesList.mapTo(HashSet()) { it.id }
            episodeProgressMap.values
              .filter { prog ->
                prog.isInProgress &&
                  !prog.dismissed &&
                  (prog.showBrowseId == resolvedIdForResume ||
                    prog.showBrowseId == channelId ||
                    prog.id in epIdsForResume ||
                    (!prog.show.isNullOrBlank() && prog.show.equals(page.name, ignoreCase = true)))
              }
              .maxByOrNull { it.updatedAt }
          }
        val displayedEpisodes =
          remember(
            isChannelSearchOpen,
            channelSearchQuery,
            channelSearchResults,
            oldestFirst,
            episodesList,
            episodeProgressMap,
            downloads,
            unplayedOnly,
            downloadedOnly,
          ) {
            val baseEpisodes =
              if (isChannelSearchOpen && channelSearchQuery.trim().length >= 2) {
                channelSearchResults
              } else {
                if (oldestFirst) episodesList.asReversed() else episodesList
              }
            baseEpisodes.filter { ep ->
              val prog = episodeProgressMap[ep.id]
              val isDl =
                downloads[ep.id]?.state == androidx.media3.exoplayer.offline.Download.STATE_COMPLETED
              (!unplayedOnly || prog?.finished != true) && (!downloadedOnly || isDl)
            }
          }
        LazyColumn(
          state = activeListState,
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 28.dp),
        ) {
          // 1. Clean Spotify/Apple-style gradient hero (extracted from avatar, zero noisy YouTube banner)
          item(key = "banner", contentType = "banner") {
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .background(
                    Brush.verticalGradient(
                      0f to animatedHeroTint,
                      0.72f to animatedHeroTint.copy(alpha = 0.55f),
                      1f to bgColor,
                    ),
                  )
                  .statusBarsPadding()
                  .padding(bottom = 14.dp),
            ) {
              Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
              ) {
                IconButton(
                  onClick = { navController.navigateUp() },
                  modifier = Modifier.size(44.dp),
                ) {
                  Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                  IconButton(
                    onClick = {
                      isChannelSearchOpen = !isChannelSearchOpen
                      if (isChannelSearchOpen) {
                        selectedTab = 0
                      } else {
                        channelSearchQuery = ""
                        channelSearchResults = emptyList()
                      }
                    },
                    modifier = Modifier.size(44.dp),
                  ) {
                    Icon(
                      imageVector = if (isChannelSearchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                      contentDescription = "Search channel",
                      tint = Color.White,
                      modifier = Modifier.size(21.dp),
                    )
                  }
                  IconButton(
                    onClick = { showChannelOptionsSheet = true },
                    modifier = Modifier.size(44.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.MoreVert,
                      contentDescription = "Channel options",
                      tint = Color.White,
                      modifier = Modifier.size(21.dp),
                    )
                  }
                }
              }

              Spacer(Modifier.height(6.dp))

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
              ) {
                AsyncImage(
                  model = page.avatarUrl,
                  contentDescription = page.name,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(80.dp)
                      .clip(CircleShape)
                      .background(cardColor),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Text(
                      text = page.name,
                      color = textPrimary,
                      fontSize = 23.sp,
                      fontWeight = FontWeight.Bold,
                      lineHeight = 27.sp,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    if (page.isVerified) {
                      Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Verified",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                  // Compact channel meta: "341K subscribers · 821 videos" (omits video count when 0/unknown)
                  formatChannelHeaderMeta(page.subscriberCount, page.totalVideoCount)?.let { metaLabel ->
                    Text(
                      text = metaLabel,
                      color = textSecondary,
                      fontSize = 13.5.sp,
                    )
                  }
                  if (newUploadsCount > 0 && !isDeltaSyncing) {
                    Surface(
                      onClick = {
                        newUploadsCount = 0
                        feedbackScope.launch { listState.animateScrollToItem(0) }
                      },
                      shape = CircleShape,
                      color = accentColor.copy(alpha = 0.16f),
                      modifier = Modifier.padding(top = 3.dp),
                    ) {
                      Text(
                        text = "$newUploadsCount new",
                        color = accentColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          // 2. Calm minimal action row: Follow + Bell (when following) + Share
          item(key = "header", contentType = "header") {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Surface(
                  color = if (isFollowing) cardColor else textPrimary,
                  shape = CircleShape,
                  modifier =
                    Modifier.height(42.dp)
                      .clip(CircleShape)
                      .then(
                        if (isFollowing) {
                          Modifier.border(
                            1.dp,
                            if (isNothing) nothingTokens.border else MaterialTheme.colorScheme.outlineVariant,
                            CircleShape,
                          )
                        } else Modifier,
                      )
                      .clickable {
                        val targetId = page.channelId.ifBlank { channelId }
                        val nowFollowing = !isFollowing
                        feedbackScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                          echo.music.iad1tya.podcast.PodcastFollowRepository.setFollowing(
                            context = context,
                            database = channelDb,
                            podcastShows = podcastShowStore,
                            targetId = targetId,
                            follow = nowFollowing,
                            displayName = page.name,
                            thumbnailUrl = page.avatarUrl,
                            linkedChannelId = channelId.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) },
                          )
                        }
                        echo.music.iad1tya.ui.component.showLibraryFeedback(
                          message =
                            if (nowFollowing) "Added to Your Library"
                            else "Removed from Your Library",
                          snackbarHostState = feedbackSnackbar,
                          scope = feedbackScope,
                          context = context,
                        )
                      },
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                  ) {
                    if (isFollowing) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = textPrimary,
                        modifier = Modifier.size(16.dp),
                      )
                      Spacer(Modifier.width(6.dp))
                    }
                    Text(
                      text = if (isFollowing) "Following" else "Follow",
                      color = if (isFollowing) textPrimary else bgColor,
                      fontSize = 14.sp,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
                if (isFollowing) {
                  val targetKey = page.channelId.ifBlank { channelId }
                  IconButton(
                    onClick = {
                      val next = !notifyNewEpisodes
                      podcastShowStore.setNotifyEnabled(targetKey, next)
                      if (channelId != targetKey) podcastShowStore.setNotifyEnabled(channelId, next)
                      showCadenceFeedback(
                        message = if (next) "Notifications on for new episodes" else "Notifications muted",
                        snackbarHostState = feedbackSnackbar,
                        scope = feedbackScope,
                        context = context,
                      )
                    },
                    modifier =
                      Modifier.size(42.dp)
                        .clip(CircleShape)
                        .background(cardColor)
                        .border(
                          1.dp,
                          if (isNothing) nothingTokens.border else MaterialTheme.colorScheme.outlineVariant,
                          CircleShape,
                        ),
                  ) {
                    Icon(
                      imageVector =
                        if (notifyNewEpisodes) Icons.Rounded.NotificationsActive
                        else Icons.Rounded.NotificationsOff,
                      contentDescription = "Notify on new episodes",
                      tint = if (notifyNewEpisodes) accentColor else textSecondary,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                IconButton(
                  onClick = shareChannel,
                  modifier =
                    Modifier.size(42.dp)
                      .clip(CircleShape)
                      .background(cardColor),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share creator",
                    tint = textSecondary,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }
            }
          }

          // 2b. Inline Server-Side In-Channel Search Bar (searches full 12,000+ catalog)
          if (isChannelSearchOpen) {
            item(key = "channel_search_bar", contentType = "search_bar") {
              val placeholderCount =
                page.totalVideoCount?.takeIf { it > 0 }?.let {
                  "Search ${NumberFormat.getIntegerInstance(Locale.US).format(it)} videos…"
                } ?: "Search ${page.name}…"
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = cardColor,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = textSecondary,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(Modifier.width(10.dp))
                  Box(modifier = Modifier.weight(1f)) {
                    if (channelSearchQuery.isEmpty()) {
                      Text(
                        text = placeholderCount,
                        color = textSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    BasicTextField(
                      value = channelSearchQuery,
                      onValueChange = { channelSearchQuery = it },
                      singleLine = true,
                      textStyle = TextStyle(color = textPrimary, fontSize = 14.sp),
                      cursorBrush = SolidColor(accentColor),
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                  if (channelSearchQuery.isNotEmpty()) {
                    IconButton(
                      onClick = { channelSearchQuery = "" },
                      modifier = Modifier.size(28.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = textSecondary,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          // 2c. Inline RESUME Card for the most recent in-progress episode from this channel
          if (!isChannelSearchOpen && resumeProgress != null) {
            item(key = "resume_card", contentType = "resume_card") {
              val remText =
                resumeProgress.remainingMs?.let { rem ->
                  val min = (rem / 60_000L).coerceAtLeast(1L)
                  if (min >= 60L) "${min / 60L}h ${min % 60L}m left" else "${min}m left"
                } ?: ""
              Surface(
                onClick = {
                  val targetVid =
                    episodesList.firstOrNull { it.id == resumeProgress.id }
                      ?: NewPipeChannelVideo(
                        id = resumeProgress.id,
                        title = resumeProgress.title,
                        thumbnailUrl = resumeProgress.thumbnailUrl,
                        durationSec = (resumeProgress.durationMs / 1000L).toInt().takeIf { it > 0 },
                        uploadDate = null,
                        viewCount = null,
                      )
                  playEpisode(targetVid)
                },
                shape = RoundedCornerShape(14.dp),
                color = cardColor,
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp)
                    .border(
                      0.8.dp,
                      if (isNothing) nothingTokens.border else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                      RoundedCornerShape(14.dp),
                    ),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                  Surface(
                    shape = CircleShape,
                    color = textPrimary,
                    contentColor = bgColor,
                    modifier = Modifier.size(38.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume episode",
                        modifier = Modifier.size(22.dp),
                      )
                    }
                  }
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Text(
                        text = "RESUME",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                      )
                      if (remText.isNotBlank()) {
                        Text(text = remText, color = textSecondary, fontSize = 11.5.sp)
                      }
                    }
                    Text(
                      text = resumeProgress.title,
                      color = textPrimary,
                      fontSize = 13.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    resumeProgress.fraction?.let { frac ->
                      LinearProgressIndicator(
                        progress = { frac.coerceIn(0f, 1f) },
                        color = textPrimary,
                        trackColor = textSecondary.copy(alpha = 0.25f),
                        modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                      )
                    }
                  }
                }
              }
            }
          }

          // 3. Single Clean Two-Tab Bar: Episodes | Shows (NO duplicate overlay when scrolling!)
          item(key = "tabs", contentType = "tabs") {
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.graphicsLayer { alpha = if (isCollapsed) 0f else 1f }) {
              TabRow(
                selectedTabIndex = selectedTab.coerceIn(0, 1),
                containerColor = bgColor,
                contentColor = textPrimary,
                divider = {
                  HorizontalDivider(
                    color =
                      if (isNothing) nothingTokens.border.copy(alpha = 0.5f)
                      else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                    thickness = 0.6.dp,
                  )
                },
                indicator = { tabPositions ->
                  val idx = selectedTab.coerceIn(0, (tabPositions.size - 1).coerceAtLeast(0))
                  if (tabPositions.isNotEmpty()) {
                    TabRowDefaults.SecondaryIndicator(
                      modifier = Modifier.tabIndicatorOffset(tabPositions[idx]),
                      color = accentColor,
                      height = 2.5.dp,
                    )
                  }
                },
              ) {
                tabs.forEachIndexed { index, title ->
                  Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                      Text(
                        text = title,
                        color = if (selectedTab == index) textPrimary else textSecondary,
                        fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 14.5.sp,
                      )
                    },
                  )
                }
              }
            }
            Spacer(Modifier.height(6.dp))
          }

          // 4. Tab Content
          if (selectedTab == 0) {
            val isActiveSearch = isChannelSearchOpen && channelSearchQuery.trim().length >= 2
            if (episodesList.isEmpty() && !isActiveSearch) {
              item(key = "empty_episodes", contentType = "empty_state") {
                Box(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "No long-form episodes found yet. Check Shows for organized series.",
                    color = textSecondary,
                    fontSize = 14.sp,
                  )
                }
              }
            } else {
              // Sort & Filter chip row matching PodcastShowScreen
              item(key = "channel_episode_filters", contentType = "filters") {
                Row(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  modifier =
                    Modifier.fillMaxWidth()
                      .horizontalScroll(rememberScrollState())
                      .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                  ChannelFilterChip(
                    label = if (oldestFirst) "Oldest" else "Newest",
                    selected = false,
                    leadingIcon = Icons.Rounded.SwapVert,
                    cardColor = cardColor,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    accentColor = accentColor,
                    onAccentColor = onAccentColor,
                    onClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      oldestFirst = !oldestFirst
                    },
                  )
                  ChannelFilterChip(
                    label = "Unplayed",
                    selected = unplayedOnly,
                    cardColor = cardColor,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    accentColor = accentColor,
                    onAccentColor = onAccentColor,
                    onClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      unplayedOnly = !unplayedOnly
                    },
                  )
                  ChannelFilterChip(
                    label = "Downloaded",
                    selected = downloadedOnly,
                    cardColor = cardColor,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    accentColor = accentColor,
                    onAccentColor = onAccentColor,
                    onClick = {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      downloadedOnly = !downloadedOnly
                    },
                  )
                }
              }
              if (isChannelSearchOpen && isSearchingChannel && displayedEpisodes.isEmpty()) {
                item(key = "channel_search_loading", contentType = "loading") {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    CircularProgressIndicator(
                      color = accentColor,
                      strokeWidth = 2.5.dp,
                      modifier = Modifier.size(26.dp),
                    )
                  }
                }
              } else if (isChannelSearchOpen && channelSearchQuery.trim().length >= 2 && displayedEpisodes.isEmpty()) {
                item(key = "channel_search_empty", contentType = "empty_state") {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = "No matching videos found in ${page.name}.",
                      color = textSecondary,
                      fontSize = 14.sp,
                    )
                  }
                }
              }
              items(
                items = displayedEpisodes,
                key = { "ep_${it.id}" },
                contentType = { "channel_episode" },
              ) { episode ->
                val isEpSaved = episode.id in savedEpisodeIds
                val isEpPlayed = episodeProgressMap[episode.id]?.finished == true
                val dlState = downloads[episode.id]?.state
                val isEpDownloaded =
                  dlState == androidx.media3.exoplayer.offline.Download.STATE_COMPLETED
                PodcastEpisodeChannelCard(
                  episode = episode,
                  isSaved = isEpSaved,
                  isPlayed = isEpPlayed,
                  isDownloaded = isEpDownloaded,
                  textPrimary = textPrimary,
                  textSecondary = textSecondary,
                  cardColor = cardColor,
                  dividerColor =
                    if (isNothing) nothingTokens.border.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
                  onPlay = { playEpisode(episode) },
                  onSaveClick = {
                    val songItem =
                      SongItem(
                        id = episode.id,
                        title = episode.title,
                        artists = listOf(Artist(name = page.name, id = page.channelId)),
                        duration = episode.durationSec,
                        thumbnail = episode.thumbnailUrl.orEmpty(),
                        musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
                      )
                    if (isEpSaved) {
                      saveEpisodeTarget = songItem
                    } else {
                      val epMeta = songItem.toMediaMetadata()
                      feedbackScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
                          context = context,
                          database = channelDb,
                          metadata = epMeta,
                          saved = true,
                          showTitle = page.name,
                          showBrowseId = page.channelId,
                        )
                      }
                      echo.music.iad1tya.ui.component.showLibraryFeedback(
                        message = "Added to Your Episodes",
                        snackbarHostState = feedbackSnackbar,
                        scope = feedbackScope,
                        context = context,
                      )
                    }
                  },
                  onDownloadClick = {
                    val songItem =
                      SongItem(
                        id = episode.id,
                        title = episode.title,
                        artists = listOf(Artist(name = page.name, id = page.channelId)),
                        duration = episode.durationSec,
                        thumbnail = episode.thumbnailUrl.orEmpty(),
                        musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
                      )
                    if (isEpDownloaded) {
                      downloadCoordinator.removeTrackDownloads(listOf(episode.id))
                      showCadenceFeedback(
                        message = "Removed download",
                        snackbarHostState = feedbackSnackbar,
                        scope = feedbackScope,
                        context = context,
                      )
                    } else {
                      downloadCoordinator.enqueueTrackItems(
                        listOf(songItem),
                        collectionType = echo.music.iad1tya.db.entities.PinnedDownloadEntity.TYPE_PODCAST,
                      )
                      showCadenceFeedback(
                        message = "Downloading episode…",
                        snackbarHostState = feedbackSnackbar,
                        scope = feedbackScope,
                        context = context,
                      )
                    }
                  },
                  onMoreClick = { menuEpisode = episode },
                )
              }
              if (isLoadingMoreEpisodes) {
                item(key = "ep_loading_more", contentType = "loading_more") {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    echo.music.iad1tya.ui.component.CadenceSoundwaveLoader(
                      barCount = 4,
                      maxBarHeight = 18.dp,
                      color = accentColor,
                    )
                  }
                }
              } else if (loadMoreEpisodesError && !(isChannelSearchOpen && channelSearchQuery.trim().length >= 2)) {
                item(key = "ep_load_more_error", contentType = "error_state") {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier =
                      Modifier.fillMaxWidth()
                        .padding(vertical = 18.dp, horizontal = 24.dp),
                  ) {
                    Text(
                      text = "Couldn't load more episodes.",
                      color = textSecondary,
                      fontSize = 13.sp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Surface(
                      onClick = { feedbackScope.launch { loadNextEpisodesPage() } },
                      shape = CircleShape,
                      color = cardColor,
                    ) {
                      Text(
                        text = "Retry",
                        color = accentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                      )
                    }
                  }
                }
              }
            }
          } else {
            if (playlistsList.isEmpty()) {
              item(key = "empty_playlists", contentType = "empty_state") {
                Box(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "No playlists available for this creator.",
                    color = textSecondary,
                    fontSize = 14.sp,
                  )
                }
              }
            } else {
              items(
                items = playlistsList,
                key = { "pl_${it.id}" },
                contentType = { "channel_playlist" },
              ) { pl ->
                ChannelPlaylistRow(
                  playlist = pl,
                  textPrimary = textPrimary,
                  textSecondary = textSecondary,
                  cardColor = cardColor,
                  onClick = {
                    val resolvedUc = page?.channelId?.takeIf { echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelId(it) }
                    echo.music.iad1tya.podcast.ShowChannelLinkStore.link(pl.id, resolvedUc, context)
                    echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                      navController = navController,
                      rawId = pl.id,
                      preferSpecificShowPlaylist = true,
                      seedShow =
                        com.music.innertube.models.PlaylistItem(
                          id = pl.id,
                          title = pl.title,
                          author =
                            page?.let {
                              Artist(name = it.name, id = it.channelId)
                            },
                          songCountText = pl.streamCount?.let { "$it episodes" },
                          thumbnail = pl.thumbnailUrl,
                          playEndpoint = null,
                          shuffleEndpoint = null,
                          radioEndpoint = null,
                          isPodcast = true,
                        ),
                    )
                  },
                )
              }
              if (isLoadingMorePlaylists) {
                item(key = "pl_loading_more", contentType = "loading_more") {
                  Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    echo.music.iad1tya.ui.component.CadenceSoundwaveLoader(
                      barCount = 4,
                      maxBarHeight = 18.dp,
                      color = accentColor,
                    )
                  }
                }
              }
            }
          }
        }
        }

        // Spotify-exact pinned collapsing header (Back | Channel Name | Share) + sticky Episodes | Playlists tabs
        androidx.compose.animation.AnimatedVisibility(
          visible = isCollapsed,
          enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)),
          exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)),
          modifier = Modifier.align(Alignment.TopCenter),
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(if (isNothing) bgColor else echo.music.iad1tya.ui.theme.CadenceTokens.surfaceCard)
                .statusBarsPadding(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 6.dp),
            ) {
              IconButton(onClick = { navController.navigateUp() }) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                  contentDescription = "Back",
                  tint = textPrimary,
                )
              }
              Text(
                text = page.name,
                color = textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
              )
              IconButton(onClick = shareChannel) {
                Icon(
                  imageVector = Icons.Rounded.Share,
                  contentDescription = "Share creator",
                  tint = textPrimary,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(24.dp),
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            ) {
              tabs.forEachIndexed { idx, label ->
                val selected = selectedTab == idx
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  modifier =
                    Modifier.clickable(
                      interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                      indication = null,
                    ) {
                      selectedTab = idx
                    }
                      .padding(top = 6.dp),
                ) {
                  Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) textPrimary else textSecondary,
                  )
                  Spacer(Modifier.height(6.dp))
                  Box(
                    modifier =
                      Modifier.width(if (selected) 36.dp else 0.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(if (selected) accentColor else Color.Transparent),
                  )
                }
              }
            }
            HorizontalDivider(
              thickness = 0.5.dp,
              color =
                if (isNothing) nothingTokens.border.copy(alpha = 0.5f)
                else Color.White.copy(alpha = 0.10f),
            )
          }
        }
      }
    }
  }

  // Episode Options Sheet (⋮)
  saveEpisodeTarget?.let { epItem ->
    val isSaved = epItem.id in savedEpisodeIds
    val savedCount = savedEpisodeIds.size

    echo.music.iad1tya.ui.menu.SavedInEpisodeSheet(
      episode = epItem,
      isSavedInYourEpisodes = isSaved,
      savedEpisodesCount = savedCount,
      onToggleYourEpisodes = {
        val willSave = !isSaved
        val epMeta = epItem.toMediaMetadata()
        feedbackScope.launch(kotlinx.coroutines.Dispatchers.IO) {
          echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
            context = context,
            database = channelDb,
            metadata = epMeta,
            saved = willSave,
            showTitle = page?.name,
            showBrowseId = channelId,
          )
        }
        echo.music.iad1tya.ui.component.showLibraryFeedback(
          message =
            if (willSave) "Added to Your Episodes" else "Removed from Your Episodes",
          snackbarHostState = feedbackSnackbar,
          scope = feedbackScope,
          context = context,
        )
      },
      onDismiss = { saveEpisodeTarget = null },
    )
  }

  val activeMenuEpisode = menuEpisode
  if (activeMenuEpisode != null && page != null) {
    CadenceModalSheet(
      onDismissRequest = { menuEpisode = null },
      sheetState =
        androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = activeMenuEpisode.title,
          color = textPrimary,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
        )
        HorizontalDivider(
          color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
          modifier = Modifier.padding(bottom = 4.dp),
        )
        ChannelSheetActionRow(
          icon = Icons.Rounded.PlayArrow,
          label = "Watch video",
          textPrimary = textPrimary,
          onClick = {
            menuEpisode = null
            val songItem =
              SongItem(
                id = activeMenuEpisode.id,
                title = activeMenuEpisode.title,
                artists = listOf(Artist(name = page.name, id = page.channelId)),
                duration = activeMenuEpisode.durationSec,
                thumbnail = activeMenuEpisode.thumbnailUrl.orEmpty(),
                musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
              )
            val queueSongs =
              page.videos.map { ep ->
                SongItem(
                  id = ep.id,
                  title = ep.title,
                  artists = listOf(Artist(name = page.name, id = page.channelId)),
                  duration = ep.durationSec,
                  thumbnail = ep.thumbnailUrl.orEmpty(),
                  musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
                )
              }.ifEmpty { listOf(songItem) }
            echo.music.iad1tya.podcast.PodcastPlayerLauncher.openEpisode(
              playerConnection = playerConnection,
              item = songItem,
              mode = echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.VIDEO,
              queueItems = queueSongs,
              queueTitle = page.name,
              showBrowseId = page.channelId,
              showTitle = page.name,
            )
          },
        )
        ChannelSheetActionRow(
          icon = Icons.Rounded.PlayArrow,
          label = "Play audio",
          textPrimary = textPrimary,
          onClick = {
            menuEpisode = null
            val songItem =
              SongItem(
                id = activeMenuEpisode.id,
                title = activeMenuEpisode.title,
                artists = listOf(Artist(name = page.name, id = page.channelId)),
                duration = activeMenuEpisode.durationSec,
                thumbnail = activeMenuEpisode.thumbnailUrl.orEmpty(),
                musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
              )
            echo.music.iad1tya.podcast.PodcastPlayerLauncher.openEpisode(
              playerConnection = playerConnection,
              item = songItem,
              mode = echo.music.iad1tya.ui.player.podcast.PodcastMediaMode.AUDIO,
              queueItems = listOf(songItem),
              queueTitle = page.name,
              showBrowseId = page.channelId,
              showTitle = page.name,
            )
          },
        )
        ChannelSheetActionRow(
          icon = Icons.Rounded.Add,
          label = "Add to queue",
          textPrimary = textPrimary,
          onClick = {
            menuEpisode = null
            val songItem =
              SongItem(
                id = activeMenuEpisode.id,
                title = activeMenuEpisode.title,
                artists = listOf(Artist(name = page.name, id = page.channelId)),
                duration = activeMenuEpisode.durationSec,
                thumbnail = activeMenuEpisode.thumbnailUrl.orEmpty(),
                musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
              )
            playerConnection?.addToQueue(songItem.toMediaItem())
            showCadenceFeedback(
              message = "Added to queue",
              snackbarHostState = feedbackSnackbar,
              scope = feedbackScope,
              context = context,
            )
          },
        )
        ChannelSheetActionRow(
          icon = Icons.Rounded.Share,
          label = "Share",
          textPrimary = textPrimary,
          onClick = {
            menuEpisode = null
            if (rootShareSheet != null) {
              rootShareSheet(
                echo.music.iad1tya.ui.component.CadenceShareTarget.Episode(
                  id = activeMenuEpisode.id,
                  title = activeMenuEpisode.title,
                  subtitle = page?.name.orEmpty().ifBlank { "Podcast" },
                  thumbnailUrl = activeMenuEpisode.thumbnailUrl ?: page?.avatarUrl,
                  durationMs = (activeMenuEpisode.durationSec?.toLong() ?: 0L) * 1000L,
                ),
              )
            } else {
              context.startActivity(
                Intent.createChooser(
                  Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                      Intent.EXTRA_TEXT,
                      "${activeMenuEpisode.title}\nhttps://cadenceplay.vercel.app/e/v/${activeMenuEpisode.id}",
                    )
                  },
                  "Share episode",
                ),
              )
            }
          },
        )
      }
    }
  }

  // Channel Options Sheet (Default queue rule, About, Share)
  if (showChannelOptionsSheet && page != null) {
    val targetKey = page.channelId.ifBlank { channelId }
    CadenceModalSheet(
      onDismissRequest = { showChannelOptionsSheet = false },
      sheetState =
        androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = page.name,
          color = textPrimary,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        )
        ChannelSheetActionRow(
          icon = Icons.Rounded.PlaylistAdd,
          label =
            if (defaultPlayNext) "Default queue: Play next"
            else "Default queue: Add to end",
          textPrimary = textPrimary,
          onClick = {
            val next = !defaultPlayNext
            podcastShowStore.setDefaultPlayNext(targetKey, next)
            showChannelOptionsSheet = false
            showCadenceFeedback(
              message = if (next) "Default queue: Play next" else "Default queue: Add to queue",
              snackbarHostState = feedbackSnackbar,
              scope = feedbackScope,
              context = context,
            )
          },
        )
        if (page.description.isNotBlank()) {
          ChannelSheetActionRow(
            icon = Icons.Rounded.Info,
            label = "About ${page.name}",
            textPrimary = textPrimary,
            onClick = {
              showChannelOptionsSheet = false
              showAboutSheet = true
            },
          )
        }
        ChannelSheetActionRow(
          icon = Icons.Rounded.Share,
          label = "Share channel",
          textPrimary = textPrimary,
          onClick = {
            showChannelOptionsSheet = false
            shareChannel()
          },
        )
      }
    }
  }

  // About Creator Sheet
  if (showAboutSheet && page != null) {
    CadenceModalSheet(
      onDismissRequest = { showAboutSheet = false },
      sheetState =
        androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = "About ${page.name}",
          color = textPrimary,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
        )
        formatChannelHeaderMeta(page.subscriberCount, page.totalVideoCount)?.let { meta ->
          Text(text = meta, color = textSecondary, fontSize = 13.5.sp)
        }
        Text(
          text = page.description,
          color = textPrimary.copy(alpha = 0.9f),
          fontSize = 14.5.sp,
          lineHeight = 21.sp,
        )
      }
    }
  }
}

@Composable
private fun ChannelFilterChip(
  label: String,
  selected: Boolean,
  cardColor: Color,
  textPrimary: Color,
  textSecondary: Color,
  accentColor: Color,
  onAccentColor: Color,
  leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = if (selected) echo.music.iad1tya.ui.theme.CadenceTokens.positive else echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet,
    contentColor = if (selected) Color.Black else echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
    modifier = Modifier.height(34.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.padding(horizontal = 14.dp),
    ) {
      if (leadingIcon != null) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          tint = if (selected) onAccentColor else textSecondary,
          modifier = Modifier.size(16.dp),
        )
      }
      Text(
        text = label,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun ChannelSheetActionRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  textPrimary: Color,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 13.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = textPrimary,
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = label,
      color = textPrimary,
      fontSize = 15.sp,
      fontWeight = FontWeight.Medium,
    )
  }
}

@Composable
private fun PodcastEpisodeChannelCard(
  episode: NewPipeChannelVideo,
  isSaved: Boolean,
  isPlayed: Boolean = false,
  isDownloaded: Boolean = false,
  textPrimary: Color,
  textSecondary: Color,
  cardColor: Color,
  dividerColor: Color,
  onPlay: () -> Unit,
  onSaveClick: () -> Unit,
  onDownloadClick: () -> Unit,
  onMoreClick: () -> Unit,
) {
  val smartDate =
    remember(episode.uploadDate, episode.uploadTimestampMs) {
      EpisodeDateFormatter.formatSmartEpisodeDate(
        rawDate = episode.uploadDate,
        timestampMs = episode.uploadTimestampMs,
      )
    }
  val durText =
    remember(episode.durationSec) {
      val s = episode.durationSec ?: 0
      if (s <= 0) null
      else echo.music.iad1tya.utils.formatCompactDuration(s * 1000L)
    }
  val metaLine =
    remember(smartDate, durText, isPlayed) {
      listOfNotNull(
        smartDate.takeIf { it.isNotBlank() },
        durText?.takeIf { it.isNotBlank() },
        if (isPlayed) "Played ✓" else null,
      ).joinToString(" • ")
    }
  val cleanSnippet =
    remember(episode.description) {
      EpisodeDescriptionSanitizer.sanitizeSnippet(episode.description)
    }

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .alpha(if (isPlayed) 0.62f else 1f)
        .clickable(onClick = onPlay)
        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
  ) {
    // Top row: 16:9 thumbnail + 2-line bold title (matching PodcastShowScreen)
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      AsyncImage(
        model = episode.thumbnailUrl,
        contentDescription = episode.title,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.width(92.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(cardColor),
      )
      Spacer(Modifier.width(12.dp))
      Text(
        text = episode.title,
        fontSize = 14.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Bold,
        color = textPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
    }

    if (cleanSnippet != null) {
      Spacer(Modifier.height(6.dp))
      Text(
        text = cleanSnippet,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        color = textSecondary.copy(alpha = 0.85f),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }

    if (metaLine.isNotBlank()) {
      Spacer(Modifier.height(7.dp))
      Text(
        text = metaLine,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(Modifier.height(6.dp))

    // Unified bottom action bar: ⋮  |  ↓  |  +  ────────▶  ( ▶ ) matching PodcastShowScreen
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        IconButton(onClick = onMoreClick, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = "More options",
            tint = textSecondary,
            modifier = Modifier.size(20.dp),
          )
        }
        IconButton(onClick = onDownloadClick, modifier = Modifier.size(48.dp)) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(20.dp)
                .then(
                  if (isDownloaded) {
                    Modifier.clip(CircleShape).background(echo.music.iad1tya.ui.theme.CadenceTokens.positive)
                  } else {
                    Modifier.border(1.4.dp, textSecondary, CircleShape)
                  },
                ),
          ) {
            Icon(
              imageVector = if (isDownloaded) Icons.Rounded.Check else Icons.Rounded.ArrowDownward,
              contentDescription = if (isDownloaded) "Downloaded" else "Download",
              tint = if (isDownloaded) Color.Black else textSecondary,
              modifier = Modifier.size(12.dp),
            )
          }
        }
        IconButton(onClick = onSaveClick, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector =
              if (isSaved) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
            contentDescription =
              if (isSaved) "Saved to Your Episodes" else "Save episode",
            tint =
              if (isSaved) Color.White
              else textSecondary,
            modifier = Modifier.size(22.dp),
          )
        }
      }
      Spacer(Modifier.weight(1f))
      Surface(
        onClick = onPlay,
        shape = CircleShape,
        color = Color.White,
        contentColor = Color.Black,
        modifier = Modifier.size(36.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = "Play episode",
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }
  }
  HorizontalDivider(
    color = dividerColor,
    thickness = 0.6.dp,
    modifier = Modifier.padding(horizontal = 16.dp),
  )
}

@Composable
private fun ChannelPlaylistRow(
  playlist: NewPipeChannelPlaylist,
  textPrimary: Color,
  textSecondary: Color,
  cardColor: Color,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 9.dp),
  ) {
    AsyncImage(
      model = playlist.thumbnailUrl,
      contentDescription = playlist.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.width(116.dp)
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(8.dp))
          .background(cardColor),
    )
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = playlist.title,
        color = textPrimary,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      playlist.streamCount?.let { count ->
        Text(
          text = "$count episodes",
          color = textSecondary,
          fontSize = 12.5.sp,
        )
      }
    }
  }
}

private fun formatChannelSubscribers(count: Long?): String? {
  if (count == null || count <= 0L) return null
  val raw =
    when {
      count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
      count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0)
      else -> "$count"
    }
  return ListenerFormatUtils.formatSubscribers(raw)
}

private fun formatChannelHeaderMeta(subscriberCount: Long?, totalVideoCount: Int?): String? {
  val sub = formatChannelSubscribers(subscriberCount)
  val vids =
    totalVideoCount
      ?.takeIf { it > 0 }
      ?.let { "${NumberFormat.getIntegerInstance(Locale.US).format(it)} videos" }
  return listOfNotNull(sub, vids).joinToString(" · ").takeIf { it.isNotBlank() }
}

private fun formatViews(count: Long?): String? {
  if (count == null || count < 0L) return null
  return when {
    count >= 1_000_000L -> String.format("%.1fM views", count / 1_000_000.0)
    count >= 1_000L -> String.format("%.1fK views", count / 1_000.0)
    else -> "$count views"
  }
}
