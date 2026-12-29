package echo.music.iad1tya.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.YouTubeAlbumRadio
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.screens.home.ArtistFeatureShelf
import echo.music.iad1tya.ui.screens.home.DiscoveryPairBlock
import echo.music.iad1tya.ui.screens.home.HomeArtistSeedShelf
import echo.music.iad1tya.ui.screens.home.HomeFeedBlock
import echo.music.iad1tya.ui.screens.home.HomeFeedComposer
import echo.music.iad1tya.ui.screens.home.HomeFeedInput
import echo.music.iad1tya.ui.screens.home.HomeFeedSkeleton
import echo.music.iad1tya.ui.screens.home.HomeQuickTile
import echo.music.iad1tya.ui.screens.home.HomeStickyHeader
import echo.music.iad1tya.ui.screens.home.MoodDiscoveryGrid
import echo.music.iad1tya.ui.screens.home.NativeVideoShelf
import echo.music.iad1tya.ui.screens.home.QuickPicksSwipeList
import echo.music.iad1tya.ui.screens.home.QuickResumeGrid
import echo.music.iad1tya.ui.screens.home.QuickTileSource
import echo.music.iad1tya.ui.screens.home.QuickTileSpecial
import echo.music.iad1tya.ui.screens.home.SpotifyCardPreviewPlayer
import echo.music.iad1tya.ui.screens.home.SpotifyHomeSectionRow
import echo.music.iad1tya.ui.screens.home.RecentsMixedRow
import echo.music.iad1tya.ui.screens.home.SpotlightReleaseCard
import echo.music.iad1tya.ui.screens.home.WideShelfRow
import echo.music.iad1tya.ui.utils.safeNavigate
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun Song.toHomeSongItem(): SongItem =
  SongItem(
    id = id,
    title = title,
    artists = artists.map { com.music.innertube.models.Artist(name = it.name, id = it.id) },
    album = album?.let { com.music.innertube.models.Album(name = it.title, id = it.id) },
    duration = song.duration,
    thumbnail = thumbnailUrl.orEmpty(),
    explicit = song.explicit,
  )

private fun NavController.navigateHomePlaylist(playlist: PlaylistItem) {
  val playlistId = playlist.id.removePrefix("VL")
  val isLikelyOnlinePlaylist =
    playlistId.startsWith("PL") ||
      playlistId.startsWith("OL") ||
      playlistId.startsWith("RD") ||
      playlistId.startsWith("UU") ||
      playlistId.startsWith("FL") ||
      playlistId.startsWith("MPSP")
  when {
    playlistId == "LM" -> safeNavigate("auto_playlist/liked")
    playlistId == "SE" -> safeNavigate("online_playlist/SE")
    !isLikelyOnlinePlaylist -> safeNavigate("local_playlist/$playlistId")
    else -> safeNavigate("online_playlist/$playlistId")
  }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  navController: NavController,
  snackbarHostState: SnackbarHostState,
  viewModel: HomeViewModel = echo.music.iad1tya.LocalHomeViewModel.current ?: hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val context = androidx.compose.ui.platform.LocalContext.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val appContext = context.applicationContext
  val cardPreviewPlayer =
    remember(appContext, playerConnection) {
      SpotifyCardPreviewPlayer(
        context = appContext,
        onRequestPauseMainPlayer = { playerConnection.service.pauseForInAppPreview() },
        onRequestResumeMainPlayer = { playerConnection.service.resumeAfterInAppPreview() },
      )
    }
  val activePreviewPlaylistId by cardPreviewPlayer.activePlaylistId.collectAsStateWithLifecycle()
  val previewTrackLabel by cardPreviewPlayer.currentTrackLabel.collectAsStateWithLifecycle()
  val isPreviewBuffering by cardPreviewPlayer.isBuffering.collectAsStateWithLifecycle()
  val isPreviewPlaying by cardPreviewPlayer.isPlaying.collectAsStateWithLifecycle()
  var directPlayLoadingPlaylistId by remember { mutableStateOf<String?>(null) }
  var activeDirectPlayPlaylistId by remember { mutableStateOf<String?>(null) }
  var selectedPodcastEpisodeTile by
    remember { mutableStateOf<echo.music.iad1tya.ui.screens.home.HomeQuickTile?>(null) }
  var isRadioTabSelected by remember { mutableStateOf(false) }
  val remoteConfig by echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.state.collectAsStateWithLifecycle()
  val showRadioChip = remoteConfig.enableLiveRadio || remoteConfig.enableHearthisMixes
  LaunchedEffect(showRadioChip) {
    if (!showRadioChip) isRadioTabSelected = false
  }

  val homePage by viewModel.homePage.collectAsStateWithLifecycle()
  val extraHomeShelves by viewModel.extraHomeShelves.collectAsStateWithLifecycle()
  val explorePage by viewModel.explorePage.collectAsStateWithLifecycle()
  val spotlightRelease by viewModel.spotlightRelease.collectAsStateWithLifecycle()
  val spotifyHomeSections by viewModel.spotifyHomeSections.collectAsStateWithLifecycle()
  val homeRotationSeed by viewModel.homeRotationSeed.collectAsStateWithLifecycle()
  val isSpotifyHomeCacheStale by viewModel.isSpotifyHomeCacheStale.collectAsStateWithLifecycle()
  val spotifyGreeting by viewModel.spotifyGreeting.collectAsStateWithLifecycle()
  val pickedForYouItems by viewModel.pickedForYouItems.collectAsStateWithLifecycle()
  val pickedForYouLeadTracks by viewModel.pickedForYouLeadTracks.collectAsStateWithLifecycle()
  val pickedForYouAwaitingFeed by viewModel.pickedForYouAwaitingFeed.collectAsStateWithLifecycle()
  val isDataSaverEnabled by viewModel.isDataSaverEnabled.collectAsStateWithLifecycle()
  val downloadUtil = echo.music.iad1tya.LocalDownloadUtil.current
  val isPlayerSheetActive = echo.music.iad1tya.ui.theme.LocalIsPlayerSheetActive.current
  val homeCanvasPool =
    remember(appContext) {
      echo.music.iad1tya.ui.player.CanvasPlayerPool(
        context = appContext,
        downloadCache = echo.music.iad1tya.playback.OfflineCanvasCache.peek(),
        maxPlayers = 3,
      )
    }
  val homeCanvasPreloader = remember { echo.music.iad1tya.ui.player.CanvasPreloader() }
  val homeCanvasMap by homeCanvasPreloader.canvasMap.collectAsStateWithLifecycle()
  LaunchedEffect(appContext, downloadUtil) {
    val cache =
      echo.music.iad1tya.playback.OfflineCanvasCache.getAsync(
        appContext,
        downloadUtil.databaseProvider,
      )
    homeCanvasPool.attachCache(cache)
  }
  val quickPicks by viewModel.quickPicks.collectAsStateWithLifecycle()
  val forgottenFavorites by viewModel.forgottenFavorites.collectAsStateWithLifecycle()
  val similarRecommendations by viewModel.similarRecommendations.collectAsStateWithLifecycle()
  val accountPlaylists by viewModel.accountPlaylists.collectAsStateWithLifecycle()
  val keepListening by viewModel.keepListening.collectAsStateWithLifecycle()
  val selectedChip by viewModel.selectedChip.collectAsStateWithLifecycle()
  val homeFilterChips by viewModel.homeFilterChips.collectAsStateWithLifecycle()
  val selectedFilterChip by viewModel.selectedFilterChip.collectAsStateWithLifecycle()
  val selectedGenreSections by viewModel.selectedGenreSections.collectAsStateWithLifecycle()
  val selectedGenreSubChips by viewModel.selectedGenreSubChips.collectAsStateWithLifecycle()
  val selectedGenreSubChip by viewModel.selectedGenreSubChip.collectAsStateWithLifecycle()
  val isLoadingGenreFeed by viewModel.isLoadingGenreFeed.collectAsStateWithLifecycle()
  val accountName by viewModel.accountName.collectAsStateWithLifecycle()
  val accountImageUrl by viewModel.accountImageUrl.collectAsStateWithLifecycle()
  val accountDrawer = echo.music.iad1tya.ui.screens.home.LocalAccountDrawer.current

  val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
  val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
  val isLoadingMore by viewModel.isLoadingMore.collectAsStateWithLifecycle()
  val hasMoreFallbackChips by viewModel.hasMoreFallbackChips.collectAsStateWithLifecycle()
  val paginationError by viewModel.paginationError.collectAsStateWithLifecycle()

  val hideVideoSongs by rememberPreference(HideVideoSongsKey, defaultValue = false)

  val paneWidthDp = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current
  val quickResumeCols =
    when {
      paneWidthDp >= 780.dp -> 4
      paneWidthDp >= 560.dp -> 3
      else -> 2
    }
  // Law of Closure: on phones size shelves so ~28-32% of the 3rd card always peeks
  // (width = 16dp pad + card + 12dp gap + card + 12dp gap + 0.32 * card).
  val wideCardSize =
    when {
      paneWidthDp >= 780.dp -> 176.dp
      paneWidthDp >= 560.dp -> 168.dp
      else -> ((paneWidthDp - 40.dp) / 2.32f).coerceIn(124.dp, 184.dp)
    }

  val listState =
    rememberLazyListState(
      initialFirstVisibleItemIndex = viewModel.savedHomeScrollIndex,
      initialFirstVisibleItemScrollOffset = viewModel.savedHomeScrollOffset,
    )
  val pullRefreshState = rememberPullToRefreshState()
  // Track whether the user has manually scrolled Home in HomeViewModel so async blocks
  // prepended at index 0 only pin cold-open, never resetting scroll when pressing Back.
  LaunchedEffect(listState) {
    snapshotFlow {
      Triple(
        listState.isScrollInProgress,
        listState.firstVisibleItemIndex,
        listState.firstVisibleItemScrollOffset,
      )
    }
      .collect { (inProgress, index, offset) ->
        viewModel.onHomeScrollChanged(inProgress)
        if (inProgress) viewModel.hasUserScrolledHome = true
        if (viewModel.lastComposedFeedBlocks.isNotEmpty() && (index > 0 || offset > 0 || inProgress)) {
          viewModel.savedHomeScrollIndex = index
          viewModel.savedHomeScrollOffset = offset
        }
      }
  }

  // Auto-refresh Spotify Home on warm resume if cache is older than 30 minutes (morning/evening mixes).
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  var isHomeResumed by remember { mutableStateOf(true) }
  androidx.compose.runtime.DisposableEffect(lifecycleOwner, cardPreviewPlayer, homeCanvasPool) {
    val observer =
      androidx.lifecycle.LifecycleEventObserver { _, event ->
        when (event) {
          androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
            isHomeResumed = true
            viewModel.refreshSpotifyIfStale()
            viewModel.refreshPickedForYouIfDue()
          }
          androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
            isHomeResumed = false
            homeCanvasPool.pauseAll()
          }
          androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
            isHomeResumed = false
            cardPreviewPlayer.stop(resumeMain = false)
            homeCanvasPool.pauseAll()
          }
          else -> Unit
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      cardPreviewPlayer.release()
      homeCanvasPreloader.dispose()
      homeCanvasPool.dispose()
    }
  }

  // Handle bottom-bar Home tab re-tap -> scroll to top
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val scrollToTopRequested =
    navBackStackEntry?.savedStateHandle?.getStateFlow("scrollToTop", false)
      ?.collectAsStateWithLifecycle()
      ?.value == true
  LaunchedEffect(scrollToTopRequested) {
    if (scrollToTopRequested) {
      viewModel.savedHomeScrollIndex = 0
      viewModel.savedHomeScrollOffset = 0
      listState.animateScrollToItem(0)
      navBackStackEntry?.savedStateHandle?.set("scrollToTop", false)
    }
  }

  // Show ↑ Top pill past item 3
  val showBackToTop by remember { derivedStateOf { listState.firstVisibleItemIndex >= 3 } }

  LaunchedEffect(Unit) {
    viewModel.maybeRefreshPillShuffle(force = false)
  }

  // Clear chip filter cleanly on system Back
  BackHandler(enabled = selectedChip != null || selectedFilterChip != null || isRadioTabSelected) {
    if (isRadioTabSelected) {
      isRadioTabSelected = false
    } else {
      viewModel.toggleFilterChip(null)
    }
  }

  // Unified reactive 2x4 quick-resume grid from HomeViewModel:
  // Slot 1: Liked Songs (fixed) | Slots 2-8: Last-played -> Spotify (30m cached) -> Speed Dial -> YT fallback
  val quickTiles by viewModel.quickTiles.collectAsStateWithLifecycle()

  val recentsItems =
    remember(keepListening) {
      keepListening.orEmpty().mapNotNull { local ->
        when (local) {
          is Song -> local.toHomeSongItem()
          is Album ->
            AlbumItem(
              browseId = local.id,
              playlistId = local.album.playlistId.orEmpty(),
              title = local.title,
              artists = local.artists.map { com.music.innertube.models.Artist(it.name, it.id) },
              year = local.album.year,
              thumbnail = local.thumbnailUrl.orEmpty(),
              explicit = false,
            )
          is Artist ->
            ArtistItem(local.id, local.artist.name, local.thumbnailUrl.orEmpty(), null, null, null, null)
          is Playlist ->
            PlaylistItem(
              id = local.id,
              title = local.playlist.name,
              author = null,
              songCountText = null,
              thumbnail = local.thumbnails.firstOrNull(),
              playEndpoint = null,
              shuffleEndpoint = null,
              radioEndpoint = null,
            )
        }
      }.distinctBy { it.id }
    }

  val artistShelves =
    remember(similarRecommendations) {
      similarRecommendations.orEmpty().mapIndexedNotNull { idx, rec ->
        when (val t = rec.title) {
          is Artist ->
            HomeArtistSeedShelf(
              key = "ar_${idx}_${t.id}",
              artistName = t.artist.name,
              artistId = t.id,
              avatarUrl = t.thumbnailUrl,
              items = rec.items,
            )
          is Album ->
            HomeArtistSeedShelf(
              key = "al_${idx}_${t.id}",
              artistName = t.title,
              artistId = t.artists.firstOrNull()?.id,
              avatarUrl = t.thumbnailUrl,
              items = rec.items,
            )
          is Song ->
            HomeArtistSeedShelf(
              key = "sg_${idx}_${t.id}",
              artistName = t.title,
              artistId = t.artists.firstOrNull()?.id,
              avatarUrl = t.thumbnailUrl,
              items = rec.items,
            )
          else -> null
        }
      }
    }

  val offlineState = echo.music.iad1tya.utils.LocalOfflineState.current
  val quickPickSongs = remember(quickPicks) { quickPicks.orEmpty().map { it.toHomeSongItem() } }
  val forgottenSongs = remember(forgottenFavorites) { forgottenFavorites.orEmpty().map { it.toHomeSongItem() } }

  // Compose blocks off the main thread (Dispatchers.Default) -> zero scroll/frame jank.
  // Seeded from HomeViewModel so pressing Back renders the exact feed on frame 0 with no scroll clamp.
  var feedBlocks by remember { mutableStateOf(viewModel.lastComposedFeedBlocks) }
  LaunchedEffect(
    homePage,
    extraHomeShelves,
    quickTiles,
    recentsItems,
    quickPickSongs,
    forgottenSongs,
    explorePage,
    spotlightRelease,
    spotifyHomeSections,
    spotifyGreeting,
    artistShelves,
    selectedChip,
    selectedFilterChip,
    selectedGenreSections,
    selectedGenreSubChips,
    selectedGenreSubChip,
    hideVideoSongs,
    homeRotationSeed,
    pickedForYouItems,
    pickedForYouAwaitingFeed,
    offlineState.isEffectivelyOffline,
  ) {
    val activeSpotifyGenreTitle =
      selectedFilterChip
        ?.takeIf { it.source == echo.music.iad1tya.ui.screens.home.HomeFilterChipSource.SPOTIFY_GENRE }
        ?.title
    val input =
      HomeFeedInput(
        homePage = homePage,
        quickTiles = quickTiles,
        recents = recentsItems,
        quickPickSongs = quickPickSongs,
        forgottenSongs = forgottenSongs,
        newReleaseAlbums = explorePage?.newReleaseAlbums.orEmpty(),
        artistRecommendations = artistShelves,
        moods = explorePage?.moodAndGenres.orEmpty(),
        extraShelves = extraHomeShelves,
        isChipFiltered = selectedChip != null || activeSpotifyGenreTitle != null,
        hideVideoSongs = hideVideoSongs,
        personalizedSpotlight = spotlightRelease,
        spotifyHomeSections = spotifyHomeSections,
        spotifyGreeting = spotifyGreeting,
        selectedSpotifyGenreTitle = activeSpotifyGenreTitle,
        selectedGenreSections = selectedGenreSections,
        selectedGenreSubChips = selectedGenreSubChips,
        selectedGenreSubChipId = selectedGenreSubChip?.id,
        shuffleSeed = homeRotationSeed,
        pickedForYouPlaylists = pickedForYouItems,
        showPickedForYouSkeleton = pickedForYouAwaitingFeed && !offlineState.isEffectivelyOffline,
      )
    val nextBlocks = withContext(Dispatchers.Default) { HomeFeedComposer.compose(input) }
    val nextTopKey = nextBlocks.firstOrNull()?.key
    val prevTopKey = viewModel.lastHomeTopBlockKey
    val topPrepended = nextTopKey != null && prevTopKey != null && nextTopKey != prevTopKey
    feedBlocks = nextBlocks
    viewModel.lastComposedFeedBlocks = nextBlocks
    if (topPrepended && !viewModel.hasUserScrolledHome && viewModel.savedHomeScrollIndex == 0) {
      listState.scrollToItem(0)
    }
    if (nextTopKey != null) {
      viewModel.lastHomeTopBlockKey = nextTopKey
    }
  }

  // 5-item lookahead prefetch -> invisible seamless infinite scroll across Stages 1 → 5
  LaunchedEffect(listState) {
    snapshotFlow {
      val info = listState.layoutInfo
      val total = info.totalItemsCount
      val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
      total > 0 && lastVisible >= total - 10
    }
      .distinctUntilChanged()
      .collect { nearEnd ->
        if (nearEnd) viewModel.loadNextFeedPage()
      }
  }

  val latestMediaMetadata by androidx.compose.runtime.rememberUpdatedState(mediaMetadata)
  val openItem: (YTItem) -> Unit =
    remember(playerConnection, navController) {
      { item ->
        when (item) {
          is SongItem -> {
            if (item.id == latestMediaMetadata?.id) playerConnection.togglePlayPause()
            else playerConnection.playQueue(YouTubeQueue(WatchEndpoint(videoId = item.id), item.toMediaMetadata()))
          }
          is AlbumItem -> navController.safeNavigate("album/${item.id}")
          is ArtistItem -> navController.safeNavigate("artist/${item.id}")
          is PlaylistItem -> navController.navigateHomePlaylist(item)
        }
      }
    }

  val playItem: (YTItem) -> Unit =
    remember(playerConnection, navController) {
      { item ->
        when (item) {
          is SongItem -> playerConnection.playQueue(YouTubeQueue(WatchEndpoint(videoId = item.id), item.toMediaMetadata()))
          is AlbumItem -> playerConnection.playQueue(YouTubeAlbumRadio(item.playlistId))
          is PlaylistItem -> item.playEndpoint?.let { playerConnection.playQueue(YouTubeQueue(it)) } ?: navController.navigateHomePlaylist(item)
          is ArtistItem -> item.playEndpoint?.let { playerConnection.playQueue(YouTubeQueue(it)) } ?: navController.safeNavigate("artist/${item.id}")
        }
      }
    }

  val openMenu: (YTItem) -> Unit =
    remember(haptic, menuState, navController, scope) {
      { item ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuState.show {
          when (item) {
            is SongItem -> YouTubeSongMenu(song = item, navController = navController, onDismiss = menuState::dismiss)
            is AlbumItem -> YouTubeAlbumMenu(albumItem = item, navController = navController, onDismiss = menuState::dismiss)
            is ArtistItem -> YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
            is PlaylistItem -> YouTubePlaylistMenu(playlist = item, coroutineScope = scope, onDismiss = menuState::dismiss)
          }
        }
      }
    }

  // Hoist derived Spotify lookup maps once per feedBlocks update (not per section card).
  val followedArtistAvatars =
    remember(feedBlocks) {
      feedBlocks
        .filterIsInstance<HomeFeedBlock.SpotifySection>()
        .flatMap { it.items }
        .filterIsInstance<echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Artist>()
        .associate { it.name.lowercase() to it.imageUrl }
    }
  val artistAvatarLookup: (String) -> String? =
    remember(followedArtistAvatars) {
      { name -> followedArtistAvatars[name.lowercase()] }
    }
  val moodAnchorKey =
    remember(feedBlocks, selectedFilterChip, selectedChip) {
      // Explore moods & genres belongs ONLY inside "All", never inside individual pills.
      if (selectedFilterChip != null || selectedChip != null) return@remember null
      val spotifyBlocks =
        feedBlocks.filterIsInstance<HomeFeedBlock.SpotifySection>()
      // Purely structural anchor: right after the 2nd multi-item carousel from Spotify
      // (zero hardcoded section titles).
      val multiItemCarousels = spotifyBlocks.filter { it.items.size > 1 }
      multiItemCarousels.getOrNull(1)?.key
        ?: multiItemCarousels.firstOrNull()?.key
        ?: spotifyBlocks.getOrNull(1)?.key
        ?: spotifyBlocks.firstOrNull()?.key
    }
  val coverUrlsByMood =
    remember(feedBlocks) {
      val playlists =
        feedBlocks
          .filterIsInstance<HomeFeedBlock.SpotifySection>()
          .flatMap { it.items }
          .filterIsInstance<echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Playlist>()
      buildMap {
        echo.music.iad1tya.ui.component.defaultMoodVibeCards.forEach { card ->
          val match =
            playlists.firstOrNull { pl ->
              !pl.imageUrl.isNullOrBlank() &&
                (pl.name.contains(card.title, ignoreCase = true) ||
                  pl.description.orEmpty().contains(card.title, ignoreCase = true))
            }
          match?.imageUrl?.let { put(card.title, it) }
        }
      }
    }

  var reportedFullyDrawn by remember { mutableStateOf(false) }
  LaunchedEffect(feedBlocks.isNotEmpty()) {
    if (feedBlocks.isNotEmpty() && !reportedFullyDrawn) {
      reportedFullyDrawn = true
      runCatching { (context as? android.app.Activity)?.reportFullyDrawn() }
    }
  }

  val bottomPadding =
    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding() + 24.dp
  val topHeaderInset = 60.dp
  val baseCanvas = echo.music.iad1tya.ui.theme.CadenceTokens.canvas
  val reducedMotion = echo.music.iad1tya.ui.theme.LocalReducedMotion.current
  val perfState by echo.music.iad1tya.utils.DevicePerformanceGovernor.state.collectAsStateWithLifecycle()
  val isLightCanvas = baseCanvas.red + baseCanvas.green + baseCanvas.blue > 2.2f

  // Dynamic muted artwork-tinted top gradient via ArtworkPaletteCache (WCAG >= 4.5:1 safe, zero main-thread Palette)
  val tintArtworkUrl =
    mediaMetadata?.thumbnailUrl?.takeIf { it.isNotBlank() }
      ?: quickTiles.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
  var targetHeaderTint by remember(baseCanvas) { mutableStateOf(Color.Transparent) }
  LaunchedEffect(tintArtworkUrl, isLightCanvas, isRadioTabSelected) {
    if (isLightCanvas || isRadioTabSelected || tintArtworkUrl.isNullOrBlank()) {
      targetHeaderTint = Color.Transparent
      return@LaunchedEffect
    }
    val entry =
      echo.music.iad1tya.ui.theme.ArtworkPaletteCache.getOrExtract(
        context = context,
        url = tintArtworkUrl,
        fallbackColor = baseCanvas,
      )
    targetHeaderTint =
      if (entry != null) {
        echo.music.iad1tya.ui.theme.ArtworkPaletteCache.clampDarkTint(
          raw = entry.darkMutedColor.takeIf { it != baseCanvas } ?: entry.dominantColor,
          maxSaturation = 0.36f,
          minValue = 0.16f,
          maxValue = 0.28f,
        )
      } else {
        Color.Transparent
      }
  }
  val animatedHeaderTint by
    animateColorAsState(
      targetValue = targetHeaderTint,
      animationSpec =
        tween(
          durationMillis = if (reducedMotion || !perfState.allowAnimatedGlow) 0 else 450,
          easing = echo.music.iad1tya.ui.theme.CadenceMotion.BalancedEase,
        ),
      label = "home_artwork_header_tint",
    )
  // Scroll-phase-only fade lambda (read strictly inside graphicsLayer / drawBehind -> zero shelf recomposition!)
  val headerScrollFractionProvider: () -> Float =
    remember(listState) {
      {
        if (listState.firstVisibleItemIndex > 0) 1f
        else (listState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
      }
    }

  val showSpotifyBanner = echo.music.iad1tya.ui.component.rememberShouldShowConnectSpotifyBanner()
  val (spotifyNeedsReauth, onSpotifyNeedsReauthChange) =
    echo.music.iad1tya.utils.rememberPreference(
      echo.music.iad1tya.constants.SpotifyNeedsReauthKey,
      false,
    )
  val isPickedRowVisible by
    remember {
      derivedStateOf {
        listState.layoutInfo.visibleItemsInfo.any { it.key == "picked_for_you_shelf" }
      }
    }
  val allowPickedLiveCanvas =
    isHomeResumed &&
      isPickedRowVisible &&
      !isRadioTabSelected &&
      selectedChip == null &&
      selectedFilterChip == null &&
      !isPlayerSheetActive &&
      activePreviewPlaylistId == null &&
      !isDataSaverEnabled &&
      !offlineState.isEffectivelyOffline &&
      perfState.allowCanvas &&
      !reducedMotion
  LaunchedEffect(allowPickedLiveCanvas) {
    if (!allowPickedLiveCanvas) homeCanvasPool.pauseAll()
  }
  LaunchedEffect(pickedForYouLeadTracks, allowPickedLiveCanvas) {
    if (!allowPickedLiveCanvas) return@LaunchedEffect
    // Skip redundant fuzzy searches when direct Spotify.getCanvas(trackId) already resolved canvasUrl!
    val refs =
      pickedForYouLeadTracks.values.mapNotNull { lead ->
        if (!lead.canvasUrl.isNullOrBlank()) return@mapNotNull null
        val id = lead.mediaId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        echo.music.iad1tya.ui.player.CanvasTrackRef(
          mediaId = id,
          title = lead.title,
          artist = lead.artist,
          album = lead.album,
        )
      }
    if (refs.isNotEmpty()) homeCanvasPreloader.prefetch(appContext, refs)
  }

  Box(modifier = Modifier.fillMaxSize().background(baseCanvas)) {
    // Draw-phase multi-stop eased vertical artwork wash behind HomeHeader + 2x4 quick-picks (zero hard seam!)
    if (!isLightCanvas && !isRadioTabSelected) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(340.dp)
            .align(Alignment.TopCenter)
            .graphicsLayer {
              val f = headerScrollFractionProvider()
              alpha = (1f - f * 0.92f).coerceIn(0f, 1f)
            }
            .drawBehind {
              if (animatedHeaderTint.alpha > 0.005f) {
                drawRect(
                  brush =
                    Brush.verticalGradient(
                      0.00f to animatedHeaderTint.copy(alpha = 0.62f),
                      0.36f to animatedHeaderTint.copy(alpha = 0.30f),
                      0.70f to animatedHeaderTint.copy(alpha = 0.09f),
                      1.00f to Color.Transparent,
                    ),
                )
              }
            },
      )
    }

    if (isRadioTabSelected && showRadioChip) {
      echo.music.iad1tya.ui.screens.home.HomeRadioSection(
        enableLiveRadio = remoteConfig.enableLiveRadio,
        enableHearthisMixes = remoteConfig.enableHearthisMixes,
        activeMediaId = mediaMetadata?.id,
        isPlaying = isPlaying,
        onPlayQueue = { queue -> playerConnection.playQueue(queue) },
        onTogglePlayPause = { playerConnection.togglePlayPause() },
        contentPadding = PaddingValues(top = topHeaderInset + 6.dp, bottom = bottomPadding),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
      )
    } else {
    PullToRefreshBox(
      state = pullRefreshState,
      isRefreshing = isRefreshing,
      onRefresh = { viewModel.refresh() },
      indicator = {
        echo.music.iad1tya.ui.component.CadencePullToRefreshIndicator(
          state = pullRefreshState,
          isRefreshing = isRefreshing,
          modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 60.dp),
        )
      },
      modifier = Modifier.fillMaxSize(),
    ) {
      LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = topHeaderInset, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
      ) {
        if (offlineState.isEffectivelyOffline) {
          item(key = "home_offline_backup", contentType = "offline_backup") {
            echo.music.iad1tya.ui.screens.home.HomeOfflineBackupSection(navController = navController)
          }
        }
        if (spotifyNeedsReauth && !(isLoading && feedBlocks.isEmpty())) {
          item(key = "spotify_reauth_banner", contentType = "spotify_banner") {
            androidx.compose.material3.Surface(
              shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
              androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Spotify session expired",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "Your downloads and playback still work. Sign in to reconnect.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                androidx.compose.material3.TextButton(
                  onClick = {
                    onSpotifyNeedsReauthChange(false)
                    navController.navigate("settings/spotify_login")
                  },
                ) {
                  Text("Sign in", fontWeight = FontWeight.SemiBold)
                }
                androidx.compose.material3.TextButton(
                  onClick = { onSpotifyNeedsReauthChange(false) },
                ) {
                  Text("Dismiss")
                }
              }
            }
          }
        } else if (showSpotifyBanner && !(isLoading && feedBlocks.isEmpty())) {
          item(key = "connect_spotify_banner", contentType = "spotify_banner") {
            echo.music.iad1tya.ui.component.ConnectSpotifyBanner(
              navController = navController,
              visible = true,
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }
        if (isSpotifyHomeCacheStale && spotifyHomeSections.isNotEmpty() && !isRadioTabSelected) {
          item(key = "spotify_stale_pill", contentType = "stale_pill") {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
              modifier =
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                  .clip(CircleShape)
                  .clickable { viewModel.refresh() },
            ) {
              Text(
                text = "Showing saved feed · Tap to refresh",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          }
        }
        if ((isLoading || isLoadingGenreFeed) && feedBlocks.isEmpty()) {
          item(key = "home_skeleton", contentType = "skeleton") {
            if (selectedFilterChip != null || selectedChip != null) {
              echo.music.iad1tya.ui.screens.home.CategoryFeedSkeleton()
            } else {
              HomeFeedSkeleton()
            }
          }
        } else if (!isLoading && feedBlocks.isEmpty()) {
          item(key = "home_empty_retry", contentType = "empty") {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 64.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text =
                  if (offlineState.isEffectivelyOffline) "You're offline"
                  else "Couldn't load your feed",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (offlineState.isEffectivelyOffline) {
                    "Reconnect or play your downloaded songs below"
                  } else {
                    "The server didn't respond properly. Tap Retry to try again."
                  },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = { viewModel.refresh() },
                shape = CircleShape,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
              ) {
                Text(text = "Retry", fontWeight = FontWeight.SemiBold)
              }
            }
          }
        } else {
          items(
            items = feedBlocks,
            key = { it.key },
            contentType = { it.archetype },
          ) { block ->
            when (block) {
              is HomeFeedBlock.SpotifyGreeting -> Unit

              is HomeFeedBlock.SpotifySubChips -> {
                androidx.compose.foundation.lazy.LazyRow(
                  contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                ) {
                  items(
                    items = block.chips,
                    key = { it.id },
                    contentType = { "home_sub_chip" },
                  ) { chip ->
                    val isSelected = chip.id == block.selectedChipId
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier =
                        Modifier.clip(CircleShape)
                          .background(
                            if (isSelected) echo.music.iad1tya.ui.theme.CadenceTokens.positive
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                          )
                          .clickable { viewModel.toggleGenreSubChip(chip) }
                          .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                      Text(
                        text = chip.title,
                        color =
                          if (isSelected) androidx.compose.ui.graphics.Color.Black
                          else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                      )
                    }
                  }
                }
              }

              is HomeFeedBlock.SpotifySection -> {
                SpotifyHomeSectionRow(
                  title = block.title,
                  items = block.items,
                  cardSize = wideCardSize,
                  headerEntityName = block.headerEntityName,
                  headerEntityUri = block.headerEntityUri,
                  headerEntityImageUrl = block.headerEntityImageUrl,
                  onShowAllClick = {
                    cardPreviewPlayer.stop(resumeMain = false)
                    val encoded = android.net.Uri.encode(block.sectionKey)
                    navController.navigate("spotify_home_section/$encoded")
                  },
                  onItemClick = { item ->
                    cardPreviewPlayer.stop(resumeMain = false)
                    openSpotifyHomeItem(item, navController, context, scope)
                  },
                  onPlayPlaylistClick = { playlist ->
                    cardPreviewPlayer.stop(resumeMain = false)
                    if (activeDirectPlayPlaylistId == playlist.id && isPlaying) {
                      playerConnection.player.pause()
                    } else if (activeDirectPlayPlaylistId == playlist.id && !isPlaying && mediaMetadata != null) {
                      playerConnection.player.play()
                    } else {
                      playSpotifyPlaylistDirectly(
                        playlist = playlist,
                        playerConnection = playerConnection,
                        context = context,
                        scope = scope,
                        onLoadingChanged = { loading ->
                          directPlayLoadingPlaylistId = if (loading) playlist.id else null
                        },
                        onStarted = { activeDirectPlayPlaylistId = playlist.id },
                      )
                    }
                  },
                  onTogglePreviewPlaylist = { playlist ->
                    cardPreviewPlayer.togglePreview(playlist.id)
                  },
                  activePreviewPlaylistId = activePreviewPlaylistId,
                  previewTrackLabel = previewTrackLabel,
                  isPreviewBuffering = isPreviewBuffering,
                  isPreviewPlaying = isPreviewPlaying,
                  directPlayLoadingPlaylistId = directPlayLoadingPlaylistId,
                  activeDirectPlayPlaylistId = activeDirectPlayPlaylistId,
                  activeMediaId = mediaMetadata?.id,
                  isMainPlayerPlaying = isPlaying,
                  artistAvatarLookup = artistAvatarLookup,
                )
                if (block.key == moodAnchorKey) {
                  echo.music.iad1tya.ui.component.ExploreMoodsEditorialRow(
                    onMoodClick = { mood ->
                      navController.navigate(
                        "spotify_mood/${android.net.Uri.encode(mood)}",
                      )
                    },
                    coverUrlsByMood = coverUrlsByMood,
                  )
                }
              }

              is HomeFeedBlock.QuickResume -> {
                QuickResumeGrid(
                  tiles = block.tiles,
                  columns = quickResumeCols,
                  activeMediaId = mediaMetadata?.id,
                  isPlaying = isPlaying,
                  onTileClick = { tile ->
                    when {
                      tile.special == QuickTileSpecial.LIKED_SONGS -> {
                        if (feedBlocks.any { it is HomeFeedBlock.SpotifySection }) {
                          navController.navigate("spotify_playlist/liked?title=Liked%20Songs")
                        } else {
                          navController.navigate("auto_playlist/liked")
                        }
                      }
                      tile.special == QuickTileSpecial.DOWNLOADED ->
                        navController.navigate("auto_playlist/downloaded")
                      tile.source == QuickTileSource.SPOTIFY && !tile.spotifyPlaylistId.isNullOrBlank() -> {
                        val encTitle = android.net.Uri.encode(tile.title)
                        val encCover = android.net.Uri.encode(tile.thumbnailUrl.orEmpty())
                        navController.navigate(
                          "spotify_playlist/${tile.spotifyPlaylistId}?title=$encTitle&cover=$encCover",
                        )
                      }
                      tile.source == QuickTileSource.PODCAST && !tile.podcastEpisodeId.isNullOrBlank() -> {
                        selectedPodcastEpisodeTile = tile
                      }
                      tile.source == QuickTileSource.PODCAST && !tile.podcastShowId.isNullOrBlank() -> {
                        val rawId = tile.podcastShowId.removePrefix("MPSP")
                        navController.navigate("online_playlist/$rawId")
                      }
                      else -> tile.item?.let(openItem)
                    }
                  },
                  onTileLongClick = { tile -> tile.item?.let(openMenu) },
                )
                if (isLoadingGenreFeed) {
                  Spacer(Modifier.height(14.dp))
                  echo.music.iad1tya.ui.screens.home.CategoryFeedSkeleton()
                }
              }

              is HomeFeedBlock.PickedForYou -> {
                echo.music.iad1tya.ui.screens.home.PickedForYouRow(
                  items = block.items,
                  isLoading = block.isLoading,
                  canvasPool = homeCanvasPool,
                  canvasMap = homeCanvasMap,
                  leadTracksByKey = pickedForYouLeadTracks,
                  allowLiveCanvas = allowPickedLiveCanvas,
                  onVisibleCardsChanged = { visible, prewarm ->
                    viewModel.resolveLeadTracksForPickedCards(visible + prewarm)
                  },
                  onCardClick = { item ->
                    cardPreviewPlayer.stop(resumeMain = false)
                    homeCanvasPool.releaseAll()
                    val seedSource =
                      when (item.source) {
                        echo.music.iad1tya.ui.screens.home.PickedForYouSource.SPOTIFY ->
                          echo.music.iad1tya.musicflow.MusicFlowSeed.PlaylistSource.SPOTIFY
                        echo.music.iad1tya.ui.screens.home.PickedForYouSource.YOUTUBE ->
                          echo.music.iad1tya.musicflow.MusicFlowSeed.PlaylistSource.YOUTUBE
                        echo.music.iad1tya.ui.screens.home.PickedForYouSource.LOCAL ->
                          echo.music.iad1tya.musicflow.MusicFlowSeed.PlaylistSource.LOCAL
                        echo.music.iad1tya.ui.screens.home.PickedForYouSource.AUTO_LIKED ->
                          echo.music.iad1tya.musicflow.MusicFlowSeed.PlaylistSource.AUTO_LIKED
                        echo.music.iad1tya.ui.screens.home.PickedForYouSource.AUTO_DOWNLOADED ->
                          echo.music.iad1tya.musicflow.MusicFlowSeed.PlaylistSource.AUTO_DOWNLOADED
                      }
                    val lead = pickedForYouLeadTracks[item.key]
                    val seedLead =
                      lead?.let {
                        echo.music.iad1tya.musicflow.SeedLeadTrack(
                          spotifyTrackId = it.spotifyTrackId,
                          youtubeVideoId = it.mediaId,
                          title = it.title,
                          artist = it.artist,
                          album = it.album,
                          coverUrl = it.albumArtUrl ?: item.coverUrl,
                          durationMs = it.durationMs,
                          canvasUrl = it.canvasUrl,
                        )
                      }
                    echo.music.iad1tya.musicflow.MusicFlowSeedBus.set(
                      echo.music.iad1tya.musicflow.MusicFlowSeed.Playlist(
                        source = seedSource,
                        playlistId = item.playlistId,
                        title = item.title,
                        coverUrl = item.coverUrl,
                        fallbackVideoId = item.fallbackVideoId ?: lead?.mediaId,
                        shuffle = true,
                        leadTrack = seedLead,
                      ),
                    )
                    navController.safeNavigate("music_flow")
                  },
                )
              }

              is HomeFeedBlock.Spotlight ->
                SpotlightReleaseCard(
                  block = block,
                  onClick = openItem,
                  onPlayClick = playItem,
                  onMoreClick = openMenu,
                )

              is HomeFeedBlock.WideShelf ->
                WideShelfRow(
                  title = block.title,
                  eyebrow = block.eyebrow,
                  items = block.items,
                  cardSize = wideCardSize,
                  headerAvatarUrl = block.headerAvatarUrl,
                  actionLabel = block.actionLabel,
                  isVideoShelf = block.isVideoShelf,
                  isStackedSongs = block.isStackedSongs,
                  activeMediaId = mediaMetadata?.id,
                  isPlaying = isPlaying,
                  onPlayAllClick =
                    block.playAllEndpoint?.let { ep ->
                      { playerConnection.playQueue(YouTubeQueue(ep)) }
                    },
                  onHeaderClick =
                    block.browseEndpoint?.let { ep ->
                      {
                        val rawId = ep.browseId
                        val playlistRouteId =
                          when {
                            rawId == "RDPN" || rawId == "SE" -> rawId
                            rawId.startsWith("VL") -> rawId.removePrefix("VL")
                            com.music.innertube.pages.PodcastPage.isShowBrowseId(rawId) ->
                              com.music.innertube.pages.PodcastPage.showId(rawId)
                            else -> null
                          }
                        when {
                          rawId == "FEmusic_moods_and_genres" -> navController.navigate("mood_and_genres")
                          playlistRouteId != null && ep.params == null ->
                            navController.navigate("online_playlist/${android.net.Uri.encode(playlistRouteId)}")
                          ep.params != null -> navController.navigate("youtube_browse/${android.net.Uri.encode(rawId)}?params=${android.net.Uri.encode(ep.params)}")
                          else -> navController.navigate("browse/${android.net.Uri.encode(rawId)}")
                        }
                      }
                    },
                  onItemClick = openItem,
                  onItemLongClick = openMenu,
                )

              is HomeFeedBlock.RecentsRow ->
                RecentsMixedRow(
                  items = block.items,
                  activeMediaId = mediaMetadata?.id,
                  isPlaying = isPlaying,
                  onShowAllClick = { navController.navigate("history") },
                  onItemClick = openItem,
                  onItemLongClick = openMenu,
                )

              is HomeFeedBlock.ArtistFeature ->
                ArtistFeatureShelf(
                  block = block,
                  cardSize = (wideCardSize - 8.dp).coerceAtLeast(142.dp),
                  activeMediaId = mediaMetadata?.id,
                  isPlaying = isPlaying,
                  onArtistClick = { id -> navController.navigate("artist/$id") },
                  onItemClick = openItem,
                  onItemLongClick = openMenu,
                )

              is HomeFeedBlock.QuickPicksList ->
                QuickPicksSwipeList(
                  title = block.title,
                  songs = block.songs,
                  activeMediaId = mediaMetadata?.id,
                  isPlaying = isPlaying,
                  onPlayAll = {
                    playerConnection.playQueue(
                      ListQueue(
                        title = block.title,
                        items = block.songs.map { it.toMediaMetadata().toMediaItem() },
                      ),
                    )
                  },
                  onSongClick = openItem,
                  onSongMoreClick = openMenu,
                )

              is HomeFeedBlock.MoodGrid ->
                MoodDiscoveryGrid(
                  moods = block.moods,
                  onMoodClick = { mood ->
                    navController.safeNavigate("youtube_browse/${mood.endpoint.browseId}?params=${mood.endpoint.params}")
                  },
                  onMoreClick = { navController.safeNavigate("mood_and_genres") },
                )

              is HomeFeedBlock.VideoRow ->
                NativeVideoShelf(
                  title = block.title,
                  videos = block.videos,
                  onVideoClick = openItem,
                  onVideoLongClick = openMenu,
                )

              is HomeFeedBlock.DiscoveryPair ->
                DiscoveryPairBlock(
                  title = block.title,
                  items = block.items,
                  onItemClick = openItem,
                  onItemLongClick = openMenu,
                )
            }
          }

          if (paginationError != null) {
            item(key = "pagination_retry", contentType = "retry") {
              Box(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Surface(
                  onClick = { if (!isLoadingMore) viewModel.retryLoadMore() },
                  enabled = !isLoadingMore,
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                  Text(
                    text = if (isLoadingMore) "Loading…" else "Couldn't load more • Tap to retry",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                  )
                }
              }
            }
          } else if (isLoadingMore) {
            item(key = "loading_more_footer", contentType = "loader") {
              Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }

        item(key = "home_end_spacer") { Spacer(Modifier.height(8.dp)) }
      }
    }
    }

    HomeStickyHeader(
      showBackToTop = showBackToTop && !isRadioTabSelected,
      accountImageUrl = accountImageUrl,
      chips = homePage?.chips.orEmpty(),
      selectedChip = selectedChip,
      showRadioChip = showRadioChip,
      isRadioSelected = isRadioTabSelected,
      scrimAlphaProvider = if (isRadioTabSelected) { { 1f } } else headerScrollFractionProvider,
      filterChips = homeFilterChips,
      selectedFilterChipId = selectedFilterChip?.id,
      onFilterChipClick = { chip ->
        isRadioTabSelected = false
        viewModel.toggleFilterChip(chip)
      },
      onRadioClick = {
        isRadioTabSelected = true
        if (selectedChip != null || selectedFilterChip != null) {
          viewModel.toggleFilterChip(null)
        }
      },
      onAvatarClick = { accountDrawer.open(accountName, accountImageUrl) },
      onAllClick = {
        isRadioTabSelected = false
        viewModel.toggleFilterChip(null)
      },
      onChipClick = {
        isRadioTabSelected = false
        viewModel.toggleChip(it)
      },
      onBackToTopClick = {
        viewModel.savedHomeScrollIndex = 0
        viewModel.savedHomeScrollOffset = 0
        scope.launch { listState.animateScrollToItem(0) }
      },
      modifier = Modifier.align(Alignment.TopCenter),
    )

    selectedPodcastEpisodeTile?.let { tile ->
      val epId = tile.podcastEpisodeId.orEmpty()
      val epProgress = echo.music.iad1tya.utils.PodcastProgress.get(epId)
      val showId = tile.podcastShowId ?: epProgress?.showBrowseId
      val showTitle = epProgress?.show?.takeIf { it.isNotBlank() }
      val epSong =
        com.music.innertube.models.SongItem(
          id = epId,
          title = epProgress?.title?.takeIf { it.isNotBlank() } ?: tile.title,
          artists =
            listOfNotNull(
              showTitle?.let { com.music.innertube.models.Artist(name = it, id = showId) },
            ),
          duration =
            epProgress?.durationMs?.takeIf { it > 0L }?.let { (it / 1000L).toInt() },
          thumbnail = epProgress?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: tile.thumbnailUrl.orEmpty(),
          musicVideoType =
            com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs
              .WatchEndpointMusicConfig.MUSIC_VIDEO_TYPE_PODCAST_EPISODE,
        )
      echo.music.iad1tya.ui.screens.podcast.PodcastEpisodeDetailsSheet(
        episode = epSong,
        navController = navController,
        showTitle = showTitle,
        showBrowseId = showId,
        onDismiss = { selectedPodcastEpisodeTile = null },
      )
    }
  }
}
