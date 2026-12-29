package echo.music.iad1tya.ui.screens.search

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as lazyGridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items as lazyColumnItems
import androidx.compose.foundation.lazy.itemsIndexed as lazyColumnItemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.music.innertube.NewPipeChannelSearchItem
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.utils.YouTubeUrlParser
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalHomeViewModel
import echo.music.iad1tya.LocalIsPlayerExpanded
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.PauseSearchHistoryKey
import echo.music.iad1tya.db.entities.SearchHistory
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.models.toSongEntity
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.podcast.PodcastFollowRepository
import echo.music.iad1tya.spotify.models.BrowseSectionKind
import echo.music.iad1tya.ui.component.CadenceListShimmer
import echo.music.iad1tya.ui.component.CadenceSectionActionLink
import echo.music.iad1tya.ui.component.EmptyPlaceholder
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.SwipeToSongBox
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.menu.AddToPlaylistDialog
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.screens.home.AccountAvatar
import echo.music.iad1tya.ui.screens.home.LocalAccountDrawer
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.NothingFonts
import echo.music.iad1tya.ui.theme.NothingRed
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.CadenceBackgroundScope
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.HomeViewModel
import echo.music.iad1tya.viewmodels.MoodAndGenresViewModel
import echo.music.iad1tya.viewmodels.SearchTabState
import echo.music.iad1tya.viewmodels.UnifiedSearchStage
import echo.music.iad1tya.viewmodels.SearchMode
import echo.music.iad1tya.viewmodels.UnifiedSearchTab
import echo.music.iad1tya.viewmodels.UnifiedSearchViewModel
import java.time.LocalDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
object PodcastSearchLaunchTrigger {
  var pendingOpen by mutableStateOf(false)
}

@Composable
fun SearchScreen(
  navController: NavController,
  pureBlack: Boolean,
  initialQuery: String? = null,
  initialTab: UnifiedSearchTab = UnifiedSearchTab.ALL,
  homeViewModel: HomeViewModel = LocalHomeViewModel.current ?: hiltViewModel(),
  moodAndGenresViewModel: MoodAndGenresViewModel = hiltViewModel(),
  searchViewModel: UnifiedSearchViewModel = hiltViewModel(),
) {
  val database = LocalDatabase.current
  val context = LocalContext.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current
  val focusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current
  val menuState = LocalMenuState.current
  val isPlayerExpanded = LocalIsPlayerExpanded.current
  val playerConnection = LocalPlayerConnection.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val moodAndGenresList by moodAndGenresViewModel.moodAndGenres.collectAsStateWithLifecycle()
  val categoryArtwork by moodAndGenresViewModel.artwork.collectAsStateWithLifecycle()
  val spotifyBrowseHub by homeViewModel.spotifyBrowseHub.collectAsStateWithLifecycle()
  val accountName by homeViewModel.accountName.collectAsStateWithLifecycle()
  val accountImageUrl by homeViewModel.accountImageUrl.collectAsStateWithLifecycle()
  val accountDrawer = LocalAccountDrawer.current
  val homePage by homeViewModel.homePage.collectAsStateWithLifecycle()
  val hideVideoSongs by rememberPreference(HideVideoSongsKey, defaultValue = false)
  val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)

  val uiState by searchViewModel.uiState.collectAsStateWithLifecycle()
  val emptyPlayingFlow = remember { MutableStateFlow(false) }
  val emptyMetadataFlow = remember { MutableStateFlow<echo.music.iad1tya.models.MediaMetadata?>(null) }
  val isPlaying by (playerConnection?.isEffectivelyPlaying ?: emptyPlayingFlow).collectAsStateWithLifecycle()
  val mediaMetadata by (playerConnection?.mediaMetadata ?: emptyMetadataFlow).collectAsStateWithLifecycle()

  var textFieldValue by
    rememberSaveable(stateSaver = TextFieldValue.Saver) {
      val seed = initialQuery.orEmpty()
      mutableStateOf(TextFieldValue(seed, TextRange(seed.length)))
    }
  var showClearRecentsDialog by remember { mutableStateOf(false) }
  var playlistDialogSong by remember { mutableStateOf<SongItem?>(null) }
  val savingItemIds = remember { mutableStateMapOf<String, Boolean>() }

  val isSearchActive = uiState.stage != UnifiedSearchStage.IDLE_DISCOVER
  val gridState = rememberLazyGridState()
  val listState = rememberLazyListState()
  val maxHeaderCollapsePx = with(density) { 48.dp.toPx() }
  var headerCollapsePx by remember { mutableFloatStateOf(0f) }
  var measuredHeaderHeightPx by remember { mutableIntStateOf(0) }

  // Track whether the user manually scrolled the current view so async prepends
  // (Music preview -> ranked list, Podcast channels arriving above shows) stay
  // pinned at index 0 until the user actually scrolls.
  var userScrolledCurrentView by remember(
    uiState.stage,
    uiState.submittedQuery,
    uiState.activeTab,
    uiState.searchMode,
  ) {
    mutableStateOf(false)
  }
  LaunchedEffect(listState, uiState.stage, uiState.submittedQuery, uiState.activeTab, uiState.searchMode) {
    listState.interactionSource.interactions.collect { interaction ->
      if (interaction is DragInteraction.Start) {
        userScrolledCurrentView = true
      }
    }
  }
  LaunchedEffect(uiState.stage, uiState.submittedQuery, uiState.activeTab, uiState.searchMode) {
    listState.scrollToItem(0)
  }

  val activeTopItemKey =
    when (uiState.stage) {
      UnifiedSearchStage.SUBMITTED -> {
        val tabState = uiState.tabStates[uiState.activeTab] as? SearchTabState.Success
        tabState?.items?.firstOrNull()?.id
      }
      UnifiedSearchStage.TYPING -> uiState.typingTopItems.firstOrNull()?.id
      else -> null
    }
  val activeTopChannelKey =
    when (uiState.stage) {
      UnifiedSearchStage.SUBMITTED ->
        if (uiState.searchMode == SearchMode.PODCAST && uiState.activeTab == UnifiedSearchTab.PODCASTS) {
          uiState.matchedChannels.firstOrNull()?.channelId
        } else {
          null
        }
      UnifiedSearchStage.TYPING ->
        if (uiState.searchMode == SearchMode.PODCAST) {
          uiState.typingChannels.firstOrNull()?.channelId
        } else {
          null
        }
      else -> null
    }
  val activeTopSuggestionKey =
    if (uiState.stage == UnifiedSearchStage.TYPING) uiState.querySuggestions.firstOrNull() else null

  LaunchedEffect(activeTopItemKey, activeTopChannelKey, activeTopSuggestionKey) {
    if (!userScrolledCurrentView) {
      listState.scrollToItem(0)
    }
  }

  // Seed deep-linked queries (`search/{query}?mode=...`) once without double URL-decoding.
  LaunchedEffect(initialQuery, initialTab) {
    if (!initialQuery.isNullOrBlank()) {
      textFieldValue = TextFieldValue(initialQuery, TextRange(initialQuery.length))
      searchViewModel.seedExternalQuery(initialQuery, initialTab)
      focusManager.clearFocus(force = true)
      keyboardController?.hide()
    }
  }

  // Keep TextFieldValue synced when ViewModel updates query (e.g. suggestion fill / clear / dismiss),
  // without clobbering a process-death-restored rememberSaveable query with an initial blank VM state.
  var hasSeenVmQuerySync by remember { mutableStateOf(false) }
  LaunchedEffect(uiState.query) {
    if (!hasSeenVmQuerySync) {
      hasSeenVmQuerySync = true
      if (uiState.query.isBlank() && textFieldValue.text.isNotBlank()) {
        searchViewModel.seedExternalQuery(textFieldValue.text, initialTab)
        return@LaunchedEffect
      }
    }
    if (textFieldValue.text != uiState.query) {
      textFieldValue = TextFieldValue(uiState.query, TextRange(uiState.query.length))
    }
  }

  // Dismiss keyboard smoothly when scrolling results or suggestions.
  LaunchedEffect(listState) {
    snapshotFlow { listState.isScrollInProgress }
      .distinctUntilChanged()
      .filter { it }
      .collect { keyboardController?.hide() }
  }

  // Trigger pagination when footer sentinel becomes visible.
  LaunchedEffect(listState, uiState.activeTab, uiState.stage) {
    if (uiState.stage != UnifiedSearchStage.SUBMITTED) return@LaunchedEffect
    snapshotFlow { listState.layoutInfo.visibleItemsInfo.any { it.key == "load_more_sentinel" } }
      .filter { it }
      .collect { searchViewModel.loadMore() }
  }

  val openSearchSmooth: (UnifiedSearchTab) -> Unit = { tab ->
    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    headerCollapsePx = maxHeaderCollapsePx
    searchViewModel.openSearch(tab)
    coroutineScope.launch {
      withFrameNanos { }
      runCatching { focusRequester.requestFocus() }
      keyboardController?.show()
    }
  }

  LaunchedEffect(PodcastSearchLaunchTrigger.pendingOpen) {
    if (PodcastSearchLaunchTrigger.pendingOpen) {
      PodcastSearchLaunchTrigger.pendingOpen = false
      openSearchSmooth(UnifiedSearchTab.PODCASTS)
    }
  }

  // Observe double-tap ("openSearchInput") and single re-tap ("searchRetap") from bottom nav bar.
  val savedStateHandle = navController.currentBackStackEntry?.savedStateHandle
  val openSearchSignal by
    (savedStateHandle?.getStateFlow("openSearchInput", 0L) ?: remember { MutableStateFlow(0L) })
      .collectAsStateWithLifecycle()
  val retapSignal by
    (savedStateHandle?.getStateFlow("searchRetap", 0L) ?: remember { MutableStateFlow(0L) })
      .collectAsStateWithLifecycle()

  LaunchedEffect(openSearchSignal) {
    if (openSearchSignal > 0L) {
      savedStateHandle?.set("openSearchInput", 0L)
      openSearchSmooth(uiState.activeTab)
    }
  }
  LaunchedEffect(retapSignal) {
    if (retapSignal > 0L) {
      savedStateHandle?.set("searchRetap", 0L)
      if (isSearchActive) {
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
      } else if (
        gridState.firstVisibleItemIndex > 0 ||
          gridState.firstVisibleItemScrollOffset > 0 ||
          headerCollapsePx > 1f
      ) {
        animate(
          initialValue = headerCollapsePx,
          targetValue = 0f,
          animationSpec = tween(220),
        ) { value, _ -> headerCollapsePx = value }
        if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) {
          gridState.animateScrollToItem(0)
        }
      } else {
        openSearchSmooth(UnifiedSearchTab.ALL)
      }
    }
  }

  val submitQuery: (String, UnifiedSearchTab) -> Unit = { raw, tab ->
    val clean = raw.trim()
    if (clean.isNotEmpty()) {
      focusManager.clearFocus(force = true)
      keyboardController?.hide()
      when (val parsedUrl = YouTubeUrlParser.parse(clean)) {
        is YouTubeUrlParser.ParsedUrl.Video -> {
          playerConnection?.playQueue(YouTubeQueue(WatchEndpoint(videoId = parsedUrl.id)))
        }
        is YouTubeUrlParser.ParsedUrl.Artist -> {
          navController.navigate("artist/${parsedUrl.id}") { launchSingleTop = true }
        }
        null -> {
          textFieldValue = TextFieldValue(clean, TextRange(clean.length))
          searchViewModel.submitSearch(clean, tab)
          coroutineScope.launch { listState.scrollToItem(0) }
        }
      }
      if (!pauseSearchHistory) {
        coroutineScope.launch(Dispatchers.IO) {
          database.query { insert(SearchHistory(query = clean)) }
        }
      }
    }
  }

  val speechRecognizerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        val spokenText =
          result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spokenText.isNullOrBlank()) {
          submitQuery(spokenText, uiState.activeTab)
        }
      }
    }

  val imeBottomPx = WindowInsets.ime.getBottom(density)
  // Strict Back priority: Dialog -> Keyboard -> Results (step to typing/recents) -> Recents/Typing -> Exit tab.
  BackHandler(enabled = isSearchActive || imeBottomPx > 0 || showClearRecentsDialog) {
    when {
      showClearRecentsDialog -> showClearRecentsDialog = false
      imeBottomPx > 0 -> {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
      }
      uiState.stage == UnifiedSearchStage.SUBMITTED && !initialQuery.isNullOrBlank() -> {
        navController.navigateUp()
      }
      uiState.stage == UnifiedSearchStage.SUBMITTED -> {
        searchViewModel.onBackFromResultsToRecents()
      }
      else -> {
        searchViewModel.dismissToDiscover()
        headerCollapsePx = 0f
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
      }
    }
  }

  val collapseConnection =
    remember(maxHeaderCollapsePx) {
      object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
          if (uiState.stage != UnifiedSearchStage.IDLE_DISCOVER) return Offset.Zero
          val next = (headerCollapsePx - available.y).coerceIn(0f, maxHeaderCollapsePx)
          headerCollapsePx = next
          return Offset.Zero
        }
      }
    }

  val discoverSections = remember(moodAndGenresList) { buildDiscoverSections(moodAndGenresList) }
  var reportedFullyDrawn by remember { mutableStateOf(false) }
  LaunchedEffect(spotifyBrowseHub, discoverSections.isNotEmpty()) {
    if (!reportedFullyDrawn && (spotifyBrowseHub != null || discoverSections.isNotEmpty())) {
      reportedFullyDrawn = true
      runCatching { (context as? Activity)?.reportFullyDrawn() }
    }
  }
  val visualPlaylists =
    remember(homePage, hideVideoSongs) {
      if (hideVideoSongs) emptyList()
      else {
        homePage?.sections
          .orEmpty()
          .flatMap { it.items }
          .filterIsInstance<PlaylistItem>()
          .distinctBy { it.id }
          .take(8)
      }
    }

  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val accentColor = if (isNothing) NothingRed else CadenceTokens.accent
  val canvasBg =
    when {
      isNothing -> tokens.canvas
      pureBlack -> Color.Black
      else -> MaterialTheme.colorScheme.background
    }
  val bottomPadding =
    LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()
  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val collapseFraction by remember {
    derivedStateOf {
      if (isSearchActive) 1f else (headerCollapsePx / maxHeaderCollapsePx).coerceIn(0f, 1f)
    }
  }

  val openMenu: (YTItem) -> Unit = { item ->
    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    menuState.show {
      when (item) {
        is SongItem ->
          YouTubeSongMenu(song = item, navController = navController, onDismiss = menuState::dismiss)
        is AlbumItem ->
          YouTubeAlbumMenu(albumItem = item, navController = navController, onDismiss = menuState::dismiss)
        is ArtistItem ->
          YouTubeArtistMenu(artist = item, onDismiss = menuState::dismiss)
        is PlaylistItem ->
          YouTubePlaylistMenu(playlist = item, coroutineScope = coroutineScope, onDismiss = menuState::dismiss)
      }
    }
  }

  val openItem: (YTItem) -> Unit = { item ->
    if (!pauseSearchHistory) RecentSearchOpenedStore.record(context, item)
    when (item) {
      is SongItem -> {
        if (item.id == mediaMetadata?.id) {
          playerConnection?.togglePlayPause()
        } else if (item.isPodcastEpisode) {
          // Podcast episodes MUST play directly, never start music radio!
          playerConnection?.playQueue(
            YouTubeQueue(WatchEndpoint(videoId = item.id), item.toMediaMetadata()),
          )
        } else {
          playerConnection?.playQueue(YouTubeQueue.radio(item.toMediaMetadata()))
        }
      }
      is AlbumItem -> navController.navigate("album/${item.id}") { launchSingleTop = true }
      is ArtistItem -> navController.navigate("artist/${item.id}") { launchSingleTop = true }
      is PlaylistItem ->
        echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
          navController = navController,
          rawId = item.id,
          linkedChannelId = item.author?.id,
          seedShow = if (item.isPodcast) item else null,
        )
    }
  }

  val toggleChannelFollow: (NewPipeChannelSearchItem, Boolean) -> Unit = { ch, currentlyFollowing ->
    if (savingItemIds[ch.channelId] != true) {
      savingItemIds[ch.channelId] = true
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      CadenceBackgroundScope.io.launch {
        try {
          val ok =
            PodcastFollowRepository.setFollowing(
              context = context,
              database = database,
              targetId = ch.channelId,
              follow = !currentlyFollowing,
              displayName = ch.name,
              thumbnailUrl = ch.avatarUrl,
            )
          withContext(Dispatchers.Main) {
            if (ok) {
              showCadenceFeedback(
                message = if (!currentlyFollowing) "Following ${ch.name}" else "Unfollowed ${ch.name}",
                context = context,
              )
            }
          }
        } finally {
          withContext(Dispatchers.Main) { savingItemIds.remove(ch.channelId) }
        }
      }
    }
  }

  val renderSearchRow: @Composable LazyItemScope.(YTItem, Boolean) -> Unit = { item, isRecent ->
    val isActive =
      when (item) {
        is SongItem -> mediaMetadata?.id == item.id
        is AlbumItem -> mediaMetadata?.album?.id == item.id
        else -> false
      }
    val dbSong by
      remember(item.id) { if (item is SongItem) database.song(item.id) else flowOf(null) }
        .collectAsStateWithLifecycle(initialValue = null)
    val dbAlbum by
      remember(item.id) { if (item is AlbumItem) database.album(item.id) else flowOf(null) }
        .collectAsStateWithLifecycle(initialValue = null)
    val dbPlaylist by
      remember(item.id) {
          if (item is PlaylistItem) database.playlistByBrowseId(item.id) else flowOf(null)
        }
        .collectAsStateWithLifecycle(initialValue = null)
    val dbArtist by
      remember(item.id) { if (item is ArtistItem) database.artist(item.id) else flowOf(null) }
        .collectAsStateWithLifecycle(initialValue = null)
    val followedKeysLive by
      PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
    val showChannelLinksLive by
      echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.collectAsStateWithLifecycle()
    val isEpisodeItem =
      item is SongItem &&
        echo.music.iad1tya.utils.PodcastProgress.isPodcastPlayback(
          metadata = item.toMediaMetadata(),
          durationMs = (item.duration ?: 0) * 1000L,
        )
    val savedEpIdsSearch by
      remember(context) { echo.music.iad1tya.utils.SavedEpisodesStore.observeIdsStatic(context) }
        .collectAsStateWithLifecycle(initialValue = emptySet())
    val isSaved =
      when (item) {
        is SongItem -> if (isEpisodeItem) item.id in savedEpIdsSearch else dbSong?.song?.liked == true
        is AlbumItem -> dbAlbum?.album?.bookmarkedAt != null
        is PlaylistItem ->
          if (item.isPodcast || echo.music.iad1tya.podcast.PodcastIdNormalizer.isChannelOrHandle(item.id) || echo.music.iad1tya.podcast.PodcastIdNormalizer.isShowBrowsePrefix(item.id)) {
            PodcastFollowRepository.isFollowedIn(followedKeysLive, showChannelLinksLive, item.id, item.author?.id)
          } else {
            dbPlaylist?.playlist?.bookmarkedAt != null
          }
        is ArtistItem -> dbArtist?.artist?.bookmarkedAt != null
      }

    // Locked A1 contract: unsaved `+` saves directly (+ "Change" snackbar); checked `✓` opens Save to... sheet.
    val onToggleSave: () -> Unit = {
      if (item is SongItem && isSaved) {
        playlistDialogSong = item
      } else if (savingItemIds[item.id] != true) {
        savingItemIds[item.id] = true
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        CadenceBackgroundScope.io.launch {
          try {
            if (item is SongItem && isEpisodeItem) {
              val remoteOk =
                echo.music.iad1tya.utils.SavedEpisodesStore.setSavedInRoomAndPrefs(
                  context = context,
                  database = database,
                  metadata = item.toMediaMetadata(),
                  saved = true,
                  autoDownload = true,
                  syncWatchLater = true,
                )
              withContext(Dispatchers.Main) {
                showCadenceFeedback(
                  message =
                    if (remoteOk) "Saved to Your Episodes"
                    else "Saved to Your Episodes · Will sync online",
                  context = context,
                  actionLabel = "Change",
                  onAction = { playlistDialogSong = item },
                )
              }
            } else if (item is SongItem) {
              val existing = dbSong?.song
              val now = LocalDateTime.now()
              if (existing != null) {
                database.query {
                  update(
                    existing.copy(
                      liked = true,
                      likedDate = existing.likedDate ?: now,
                      inLibrary = existing.inLibrary ?: now,
                    ),
                  )
                }
              } else {
                val media = item.toMediaMetadata()
                database.insert(media)
                database.query {
                  update(
                    media.toSongEntity().copy(
                      liked = true,
                      likedDate = now,
                      inLibrary = now,
                    ),
                  )
                }
              }
              if (!com.music.innertube.YouTube.cookie.isNullOrBlank()) {
                echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
                  context,
                  echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_LIKE_SONG,
                  item.id,
                  true,
                )
              }
              withContext(Dispatchers.Main) {
                showCadenceFeedback(
                  message =
                    if (!com.music.innertube.YouTube.cookie.isNullOrBlank())
                      "Added to Liked Songs · Will sync online"
                    else "Added to Liked Songs",
                  context = context,
                  actionLabel = "Change",
                  onAction = { playlistDialogSong = item },
                )
              }
            } else {
              val outcome = toggleSaveLibraryItemResult(database, item)
              withContext(Dispatchers.Main) {
                val msg =
                  when (outcome) {
                    SaveLibraryResult.Saved ->
                      if (item is ArtistItem) "Following ${item.title}" else "Added to Your Library"
                    SaveLibraryResult.Removed ->
                      if (item is ArtistItem) "Unfollowed ${item.title}" else "Removed from Your Library"
                    is SaveLibraryResult.Failed -> outcome.message
                  }
                showCadenceFeedback(message = msg, context = context)
              }
            }
          } finally {
            withContext(Dispatchers.Main) { savingItemIds.remove(item.id) }
          }
        }
      }
    }

    val rowContent: @Composable () -> Unit = {
      UnifiedSearchRow(
        item = item,
        isActive = isActive,
        isPlaying = isPlaying,
        isSaved = isSaved,
        accentColor = accentColor,
        onClick = { openItem(item) },
        onLongClick = { openMenu(item) },
        onMoreClick = { openMenu(item) },
        onToggleSave = onToggleSave,
        onRemoveRecent =
          if (isRecent) {
            {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              RecentSearchOpenedStore.dismiss(context, item.id)
            }
          } else null,
        modifier = if (item is SongItem) Modifier.fillMaxWidth() else Modifier.animateItem(),
      )
    }

    if (item is SongItem) {
      SwipeToSongBox(
        mediaItem = item.toMediaItem(),
        modifier = Modifier.animateItem(),
      ) {
        rowContent()
      }
    } else {
      rowContent()
    }
  }

  val renderChannelRow: @Composable LazyItemScope.(NewPipeChannelSearchItem) -> Unit = { ch ->
    val followedKeysLive by
      PodcastFollowRepository.followedKeys.collectAsStateWithLifecycle()
    val showChannelLinksLive by
      echo.music.iad1tya.podcast.ShowChannelLinkStore.showToChannel.collectAsStateWithLifecycle()
    val isFollowing =
      remember(followedKeysLive, showChannelLinksLive, ch.channelId) {
        PodcastFollowRepository.isFollowedIn(
          followedSnapshot = followedKeysLive,
          linksSnapshot = showChannelLinksLive,
          targetId = ch.channelId,
        )
      }
    UnifiedChannelRow(
      channel = ch,
      isFollowing = isFollowing,
      accentColor = accentColor,
      onClick = {
        if (!pauseSearchHistory) {
          RecentSearchOpenedStore.record(
            context,
            PlaylistItem(
              id = ch.channelId,
              title = ch.name,
              author = null,
              songCountText = null,
              thumbnail = ch.avatarUrl,
              playEndpoint = null,
              shuffleEndpoint = null,
              radioEndpoint = null,
              isPodcast = true,
            ),
          )
        }
        echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
          navController = navController,
          rawId = ch.channelId,
        )
      },
      onToggleFollow = { toggleChannelFollow(ch, isFollowing) },
      modifier = Modifier.animateItem(),
    )
  }

  if (showClearRecentsDialog) {
    AlertDialog(
      onDismissRequest = { showClearRecentsDialog = false },
      title = { Text(stringResource(R.string.clear_search_history)) },
      text = { Text(stringResource(R.string.clear_search_history_confirm)) },
      confirmButton = {
        TextButton(
          onClick = {
            showClearRecentsDialog = false
            RecentSearchOpenedStore.clearAll(context)
          },
        ) {
          Text("Clear")
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearRecentsDialog = false }) {
          Text("Cancel")
        }
      },
    )
  }

  playlistDialogSong?.let { song ->
    val songMeta = remember(song.id) { song.toMediaMetadata() }
    echo.music.iad1tya.ui.menu.SavedInCurrentMediaSheet(
      isVisible = true,
      mediaMetadata = songMeta,
      durationMs = songMeta.duration.takeIf { it > 0 }?.times(1000L) ?: 0L,
      onDismiss = { playlistDialogSong = null },
    )
  }

  val fallbackHeaderHeight =
    when (uiState.stage) {
      UnifiedSearchStage.SUBMITTED ->
        if (uiState.isOffline) statusBarTop + 66.dp else statusBarTop + 118.dp
      UnifiedSearchStage.RECENTS, UnifiedSearchStage.TYPING -> statusBarTop + 66.dp
      UnifiedSearchStage.IDLE_DISCOVER -> statusBarTop + 114.dp
    }
  val topHeaderHeight =
    if (measuredHeaderHeightPx > 0 && uiState.stage != UnifiedSearchStage.IDLE_DISCOVER) {
      with(density) { measuredHeaderHeightPx.toDp() }
    } else {
      fallbackHeaderHeight
    }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(canvasBg)
        .nestedScroll(collapseConnection),
  ) {
    AnimatedContent(
      targetState = uiState.stage,
      transitionSpec = {
        ContentTransform(
          targetContentEnter =
            fadeIn(tween(150)) + slideInVertically(tween(180)) { if (targetState != UnifiedSearchStage.IDLE_DISCOVER) it / 32 else -it / 32 },
          initialContentExit = fadeOut(tween(110)),
        )
      },
      label = "unifiedSearchStage",
      modifier = Modifier.fillMaxSize(),
    ) { stage ->
      when (stage) {
        UnifiedSearchStage.IDLE_DISCOVER -> {
          val spSections =
            remember(spotifyBrowseHub) {
              spotifyBrowseHub?.sections.orEmpty()
                .filter { echo.music.iad1tya.spotify.SpotifyBrowseRepository.isPlayableBrowseSection(it) }
                .map { sec ->
                  sec.copy(
                    items =
                      sec.items.filter {
                        echo.music.iad1tya.spotify.SpotifyBrowseRepository.isPlayableBrowseCard(it)
                      },
                  )
                }
                .filter { it.items.isNotEmpty() }
            }
          val paneW = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current
          val searchGridCols =
            when {
              paneW >= 1200.dp -> 5
              paneW >= 780.dp -> 4
              paneW >= 560.dp -> 3
              else -> 2
            }
          LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(searchGridCols),
            contentPadding =
              PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusBarTop + 114.dp,
                bottom = bottomPadding + 24.dp,
              ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
          ) {
            if (spSections.isNotEmpty()) {
              spSections.forEach { spSec ->
                val previewLimit =
                  when (spSec.kind) {
                    BrowseSectionKind.MORE_FOR_YOU -> Int.MAX_VALUE
                    BrowseSectionKind.GENRES -> 6
                    BrowseSectionKind.PODCASTS -> 0
                    BrowseSectionKind.EXPLORE -> 6
                    BrowseSectionKind.OTHER -> 6
                  }
                val previewCards = spSec.items.take(previewLimit)
                val hasSeeAll = spSec.items.size > previewCards.size
                item(
                  key = "sp_browse_hdr_${spSec.id}",
                  span = { GridItemSpan(maxLineSpan) },
                  contentType = "section_header",
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = spSec.title,
                      style =
                        MaterialTheme.typography.titleMedium.copy(
                          fontSize = 20.sp,
                          fontWeight = FontWeight.Bold,
                          letterSpacing = (-0.35).sp,
                        ),
                      color = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface,
                    )
                    if (hasSeeAll) {
                      CadenceSectionActionLink(
                        label = "See all",
                        onClick = {
                          navController.navigate("spotify_browse_section/${Uri.encode(spSec.id)}") {
                            launchSingleTop = true
                          }
                        },
                      )
                    }
                  }
                }
                val isOddSp = searchGridCols == 2 && previewCards.size % 2 == 1
                lazyGridItemsIndexed(
                  items = previewCards,
                  key = { _, card -> "sp_card_${spSec.id}_${card.pageId}" },
                  span = { idx, _ ->
                    if (isOddSp && idx == previewCards.lastIndex) {
                      GridItemSpan(maxLineSpan)
                    } else {
                      GridItemSpan(1)
                    }
                  },
                  contentType = { _, _ -> "category_tile" },
                ) { idx, card ->
                  TiltedDiscoverCategoryCard(
                    category = card.toDiscoverCategory(idx),
                    imageUrl = card.imageUrl,
                    isWideSpan = isOddSp && idx == previewCards.lastIndex,
                    height = if (searchGridCols >= 4) 72.dp else 96.dp,
                    onClick = { navigateForSpotifyBrowseCard(navController, card) },
                  )
                }
              }
            } else {
              item(
                key = "start_browsing_title",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "section_header",
              ) {
                Text(
                  text = "Start browsing",
                  style =
                    MaterialTheme.typography.titleMedium.copy(
                      fontSize = 20.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = (-0.35).sp,
                    ),
                  color = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                )
              }
              lazyGridItemsIndexed(
                items = START_BROWSE_ITEMS,
                key = { _, it -> "start_${it.route}_${it.title}" },
                contentType = { _, _ -> "start_tile" },
              ) { _, item ->
                StartBrowseTile(
                  item = item,
                  onClick = { navController.navigate(item.route) { launchSingleTop = true } },
                )
              }
            }

            if (visualPlaylists.isNotEmpty()) {
              item(
                key = "visual_strip_title",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "section_header",
              ) {
                Text(
                  text = "Playlists you can watch",
                  style =
                    MaterialTheme.typography.titleMedium.copy(
                      fontSize = 17.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = (-0.2).sp,
                    ),
                  color = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                )
              }
              item(
                key = "visual_strip_row",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "visual_strip",
              ) {
                LazyRow(
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  contentPadding = PaddingValues(end = 4.dp),
                  modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                ) {
                  lazyColumnItems(
                    items = visualPlaylists,
                    key = { "vis_${it.id}" },
                    contentType = { "visual_playlist" },
                  ) { playlist ->
                    VisualDiscoverCard(
                      title = playlist.title,
                      subtitle = playlist.author?.name,
                      thumbnailUrl = playlist.thumbnail,
                      onClick = {
                        val encTitle = Uri.encode(playlist.title)
                        val encCover = Uri.encode(playlist.thumbnail.orEmpty())
                        navController.navigate(
                          "watch_playlist/${Uri.encode(playlist.id)}?title=$encTitle&cover=$encCover",
                        ) {
                          launchSingleTop = true
                        }
                      },
                    )
                  }
                }
              }
            }

            if (spSections.isEmpty()) {
              discoverSections.forEachIndexed { sectionIdx, section ->
                section.title?.let { title ->
                  item(
                    key = "section_$sectionIdx",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "section_header",
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = title,
                        style =
                          MaterialTheme.typography.titleMedium.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.35).sp,
                          ),
                        color = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface,
                      )
                      CadenceSectionActionLink(
                        onClick = { navController.navigate("mood_and_genres") { launchSingleTop = true } },
                      )
                    }
                  }
                }
                val cats = section.categories
                val isOddCount = cats.size % 2 == 1
                lazyGridItemsIndexed(
                  items = cats,
                  key = { _, it -> "${sectionIdx}_${it.ytParams ?: it.title}" },
                  span = { idx, _ ->
                    if (isOddCount && idx == cats.lastIndex) GridItemSpan(maxLineSpan)
                    else GridItemSpan(1)
                  },
                  contentType = { _, _ -> "category_tile" },
                ) { idx, category ->
                  val params = category.ytParams
                  if (category.imageUrl == null && params != null) {
                    LaunchedEffect(params) {
                      moodAndGenresViewModel.loadArtwork(
                        category.browseId ?: MOODS_AND_GENRES_CATEGORY,
                        params,
                      )
                    }
                  }
                  TiltedDiscoverCategoryCard(
                    category = category,
                    imageUrl = category.imageUrl ?: params?.let { categoryArtwork[it] },
                    isWideSpan = isOddCount && idx == cats.lastIndex,
                    onClick = { navController.navigate(category.route()) { launchSingleTop = true } },
                  )
                }
              }
            }
          }
        }

        UnifiedSearchStage.RECENTS, UnifiedSearchStage.TYPING, UnifiedSearchStage.SUBMITTED -> {
          if (uiState.isOffline) {
            Column(
              modifier = Modifier.fillMaxSize().padding(top = topHeaderHeight),
            ) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(10.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clickable { navController.navigate("offline_backup") },
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                  Icon(
                    painter = painterResource(R.drawable.offline),
                    contentDescription = null,
                    tint = CadenceTokens.positive,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text =
                      if (uiState.searchMode == SearchMode.PODCAST) {
                        "Offline — showing saved podcasts & episodes"
                      } else {
                        "Offline — showing music library & downloads"
                      },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                  )
                  Text(
                    text = "Downloads",
                    style = MaterialTheme.typography.labelMedium,
                    color = CadenceTokens.positive,
                  )
                }
              }
              Box(modifier = Modifier.weight(1f)) {
                LocalSearchScreen(
                  query = uiState.query,
                  navController = navController,
                  onDismiss = {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                  },
                  isFromCache = true,
                  pureBlack = pureBlack,
                  isPodcastMode = uiState.searchMode == SearchMode.PODCAST,
                )
              }
            }
          } else {
            LazyColumn(
              state = listState,
              contentPadding =
                LocalPlayerAwareWindowInsets.current
                  .only(WindowInsetsSides.Bottom)
                  .union(WindowInsets.ime)
                  .asPaddingValues()
                  .let { insets ->
                    PaddingValues(
                      top = topHeaderHeight,
                      bottom = insets.calculateBottomPadding() + 16.dp,
                    )
                  },
              modifier = Modifier.fillMaxSize(),
            ) {
              when (stage) {
                UnifiedSearchStage.RECENTS -> {
                  if (uiState.recentItems.isNotEmpty()) {
                    item(key = "recents_hdr") {
                      Row(
                        modifier =
                          Modifier.fillMaxWidth()
                            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                      ) {
                        Text(
                          text = if (isNothing) "RECENTS" else "Recents",
                          style =
                            if (isNothing) NothingTextStyles.sectionHeader
                            else
                              MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.35).sp,
                              ),
                          color = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                        Box(
                          contentAlignment = Alignment.Center,
                          modifier =
                            Modifier.heightIn(min = 48.dp)
                              .clip(RoundedCornerShape(8.dp))
                              .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showClearRecentsDialog = true
                              }
                              .padding(horizontal = 8.dp),
                        ) {
                          Text(
                            text = if (isNothing) "CLEAR ALL" else "Clear all",
                            style =
                              if (isNothing) NothingTextStyles.monoBadge
                              else MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = if (isNothing) tokens.textSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                    }
                    lazyColumnItems(
                      items = uiState.recentItems,
                      key = { "recent_${it::class.java.simpleName}_${it.id}" },
                      contentType = { it::class.simpleName ?: "recent_item" },
                    ) { item ->
                      renderSearchRow(item, true)
                    }
                  } else {
                    item(key = "recents_empty") {
                      Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 56.dp),
                      ) {
                        Text(
                          text = "No recent plays yet",
                          style = MaterialTheme.typography.titleMedium,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                          text =
                            if (uiState.searchMode == SearchMode.PODCAST) {
                              "Podcasts, episodes & channels you open show up here"
                            } else {
                              "Songs, artists & albums you open show up here"
                            },
                          style = MaterialTheme.typography.bodyMedium,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                    }
                  }
                }

                UnifiedSearchStage.TYPING -> {
                  // In Podcast/YouTube mode, matching YouTube channels always lead at the top.
                  if (uiState.searchMode == SearchMode.PODCAST && uiState.typingChannels.isNotEmpty()) {
                    item(key = "typing_ch_hdr") {
                      Text(
                        text = "Podcasts & channels",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                      )
                    }
                    lazyColumnItems(
                      items = uiState.typingChannels,
                      key = { "tch_${it.channelId}" },
                      contentType = { "typing_channel" },
                    ) { ch ->
                      renderChannelRow(ch)
                    }
                  }

                  if (uiState.querySuggestions.isNotEmpty()) {
                    lazyColumnItemsIndexed(
                      items = uiState.querySuggestions,
                      key = { idx, s -> "sq_${idx}_$s" },
                      contentType = { _, _ -> "query_suggestion" },
                    ) { _, suggestion ->
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                          Modifier.fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                              submitQuery(suggestion, uiState.activeTab)
                            }
                            .padding(start = 16.dp, end = 4.dp),
                      ) {
                        Icon(
                          painter = painterResource(R.drawable.search),
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                          text = suggestion,
                          style = MaterialTheme.typography.bodyLarge,
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f),
                        )
                        IconButton(
                          onClick = {
                            textFieldValue = TextFieldValue(suggestion, TextRange(suggestion.length))
                            searchViewModel.onQueryChange(suggestion)
                          },
                          modifier = Modifier.size(48.dp),
                        ) {
                          Icon(
                            painter = painterResource(R.drawable.arrow_top_left),
                            contentDescription = "Fill query",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                          )
                        }
                      }
                    }
                  }

                  if (uiState.searchMode == SearchMode.MUSIC && uiState.typingTopItems.isNotEmpty()) {
                    val topMatch = uiState.typingTopItems.first()
                    val isTopActive =
                      when (topMatch) {
                        is SongItem -> mediaMetadata?.id == topMatch.id
                        is AlbumItem -> mediaMetadata?.album?.id == topMatch.id
                        else -> false
                      }
                    if (uiState.isFromLink) {
                      item(key = "typing_link_hdr") {
                        Text(
                          text = stringResource(R.string.parsed_from_link),
                          fontSize = 20.sp,
                          fontWeight = FontWeight.Bold,
                          letterSpacing = (-0.35).sp,
                          color = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface,
                          modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp),
                        )
                      }
                    }
                    item(key = "typing_top_hero_${topMatch.id}") {
                      val heroCard: @Composable () -> Unit = {
                        TopResultHeroCard(
                          item = topMatch,
                          isActive = isTopActive,
                          isPlaying = isPlaying,
                          accentColor = accentColor,
                          onClick = { openItem(topMatch) },
                          onPlayClick = { openItem(topMatch) },
                          onLongClick = { openMenu(topMatch) },
                        )
                      }
                      if (topMatch is SongItem) {
                        SwipeToSongBox(
                          mediaItem = topMatch.toMediaItem(),
                          modifier = Modifier.animateItem(),
                        ) {
                          heroCard()
                        }
                      } else {
                        heroCard()
                      }
                    }
                    val remainingTop = uiState.typingTopItems.drop(1)
                    lazyColumnItems(
                      items = remainingTop,
                      key = { "tip_${it::class.java.simpleName}_${it.id}" },
                      contentType = { it::class.simpleName ?: "typing_item" },
                    ) { item ->
                      renderSearchRow(item, false)
                    }
                  }

                  if (
                    uiState.isTypingLoading &&
                      uiState.querySuggestions.isEmpty() &&
                      uiState.typingTopItems.isEmpty() &&
                      uiState.typingChannels.isEmpty()
                  ) {
                    item(key = "typing_shimmer") { CadenceListShimmer(count = 6) }
                  }
                }

                UnifiedSearchStage.SUBMITTED -> {
                  val tab = uiState.activeTab
                  if (tab == UnifiedSearchTab.CHANNELS) {
                    when {
                      uiState.channelsLoading && uiState.matchedChannels.isEmpty() ->
                        item(key = "ch_shimmer") { CadenceListShimmer(count = 6) }
                      uiState.channelsError != null && uiState.matchedChannels.isEmpty() ->
                        item(key = "ch_err") {
                          SearchErrorState(
                            message = uiState.channelsError!!,
                            onRetry = searchViewModel::retryActiveTab,
                          )
                        }
                      uiState.matchedChannels.isEmpty() ->
                        item(key = "ch_empty") {
                          EmptyPlaceholder(
                            icon = R.drawable.search,
                            text = stringResource(R.string.no_results_found),
                          )
                        }
                      else ->
                        lazyColumnItems(
                          items = uiState.matchedChannels,
                          key = { "sub_ch_${it.channelId}" },
                          contentType = { "search_channel" },
                        ) { ch ->
                          renderChannelRow(ch)
                        }
                    }
                  } else {
                    val tabState = uiState.tabStates[tab] ?: SearchTabState.Loading
                    // Keep matching YouTube channels strictly inside Podcast mode (never mixed into Music All).
                    val showInlineChannels =
                      uiState.searchMode == SearchMode.PODCAST &&
                        tab == UnifiedSearchTab.PODCASTS &&
                        uiState.matchedChannels.isNotEmpty()
                    if (showInlineChannels) {
                      item(key = "inline_ch_hdr_pod") {
                        Text(
                          text = "Creators & channels",
                          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                        )
                      }
                      lazyColumnItems(
                        items = uiState.matchedChannels.take(5),
                        key = { "pod_ch_${it.channelId}" },
                        contentType = { "inline_podcast_channel" },
                      ) { ch ->
                        renderChannelRow(ch)
                      }
                    }

                    when (tabState) {
                      SearchTabState.Idle, SearchTabState.Loading ->
                        item(key = "sub_shimmer") { CadenceListShimmer(count = 8) }
                      is SearchTabState.Error ->
                        item(key = "sub_err") {
                          SearchErrorState(
                            message = tabState.message,
                            onRetry = searchViewModel::retryActiveTab,
                          )
                        }
                      SearchTabState.Empty ->
                        if (!showInlineChannels) {
                          item(key = "sub_empty") {
                            EmptyPlaceholder(
                              icon = R.drawable.search,
                              text = stringResource(R.string.no_results_found),
                            )
                          }
                        }
                      is SearchTabState.Success -> {
                        val showHeroCard =
                          tab == UnifiedSearchTab.ALL &&
                            uiState.searchMode == SearchMode.MUSIC &&
                            tabState.items.isNotEmpty()
                        val listItems =
                          if (showHeroCard) tabState.items.drop(1) else tabState.items
                        if (showHeroCard) {
                          val heroItem = tabState.items.first()
                          val isHeroActive =
                            when (heroItem) {
                              is SongItem -> mediaMetadata?.id == heroItem.id
                              is AlbumItem -> mediaMetadata?.album?.id == heroItem.id
                              else -> false
                            }
                          item(key = "sub_top_hero_${heroItem.id}") {
                            val heroCard: @Composable () -> Unit = {
                              TopResultHeroCard(
                                item = heroItem,
                                isActive = isHeroActive,
                                isPlaying = isPlaying,
                                accentColor = accentColor,
                                onClick = { openItem(heroItem) },
                                onPlayClick = { openItem(heroItem) },
                                onLongClick = { openMenu(heroItem) },
                              )
                            }
                            if (heroItem is SongItem) {
                              SwipeToSongBox(
                                mediaItem = heroItem.toMediaItem(),
                                modifier = Modifier.animateItem(),
                              ) {
                                heroCard()
                              }
                            } else {
                              heroCard()
                            }
                          }
                          if (listItems.isNotEmpty()) {
                            item(key = "sub_results_hdr") {
                              Spacer(Modifier.height(6.dp))
                            }
                          }
                        }
                        lazyColumnItems(
                          items = listItems,
                          key = { "sub_${tab.name}_${it::class.java.simpleName}_${it.id}" },
                          contentType = { it::class.simpleName ?: "search_result" },
                        ) { item ->
                          renderSearchRow(item, false)
                        }
                        if (tabState.continuation != null || tabState.isLoadingMore) {
                          item(key = "load_more_sentinel") { CadenceListShimmer(count = 3) }
                        }
                      }
                    }
                  }
                }

                UnifiedSearchStage.IDLE_DISCOVER -> Unit
              }
            }
          }
        }
      }
    }

    // Collapsing Header + 360dp-safe Pinned Search Bar + Unified Filter Chips
    val headerScrimBrush =
      remember(canvasBg) {
        Brush.verticalGradient(
          0.0f to canvasBg,
          0.82f to canvasBg.copy(alpha = 0.97f),
          1.0f to Color.Transparent,
        )
      }
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .align(Alignment.TopCenter)
          .onSizeChanged { size ->
            if (size.height > 0) {
              measuredHeaderHeightPx = size.height
            }
          }
          .background(headerScrimBrush)
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(bottom = 6.dp),
    ) {
      if (!isSearchActive && collapseFraction < 0.99f) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .graphicsLayer {
                alpha = (1f - collapseFraction * 1.4f).coerceIn(0f, 1f)
                translationY = -collapseFraction * maxHeaderCollapsePx * 0.45f
              }
              .height(with(density) { (maxHeaderCollapsePx * (1f - collapseFraction)).toDp() })
              .padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (isNothing) {
              Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(NothingRed))
            } else {
              Box(
                modifier =
                  Modifier.clip(CircleShape)
                    .clickable { accountDrawer.open(accountName.ifBlank { "Guest" }, accountImageUrl) },
              ) {
                AccountAvatar(
                  name = accountName.ifBlank { "Guest" },
                  imageUrl = accountImageUrl,
                  size = 32.dp,
                )
              }
            }
            Text(
              text =
                if (isNothing) stringResource(R.string.search).uppercase()
                else stringResource(R.string.search),
              style =
                if (isNothing) NothingTextStyles.screenTitle
                else
                  MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                    letterSpacing = (-0.3).sp,
                  ),
              color = if (isNothing) tokens.textPrimary else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      // 360dp-safe Search Bar: NO redundant (•) toggle inside the bar -> +92dp for full placeholder!
      val isLightBg = MaterialTheme.colorScheme.background == Color.White
      val searchBarShape = if (isSearchActive) CircleShape else RoundedCornerShape(8.dp)
      val searchBarBg =
        when {
          isNothing -> tokens.surface2
          isSearchActive -> MaterialTheme.colorScheme.surfaceContainerHigh
          isLightBg -> MaterialTheme.colorScheme.surfaceContainerHigh
          else -> Color.White
        }
      val searchBarFg =
        when {
          isNothing -> tokens.textPrimary
          isSearchActive -> MaterialTheme.colorScheme.onSurface
          isLightBg -> MaterialTheme.colorScheme.onSurface
          else -> Color(0xFF121212)
        }
      val searchBarPlaceholder =
        when {
          isNothing -> tokens.textSecondary
          isSearchActive -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
          isLightBg -> MaterialTheme.colorScheme.onSurfaceVariant
          else -> Color(0xFF4A4A4F)
        }

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = if (isSearchActive) 8.dp else 4.dp, bottom = 4.dp)
            .heightIn(min = 48.dp)
            .clip(searchBarShape)
            .background(searchBarBg)
            .clickable {
              if (!isSearchActive) openSearchSmooth(UnifiedSearchTab.ALL)
            }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          IconButton(
            onClick = {
              when {
                isSearchActive && !initialQuery.isNullOrBlank() -> navController.navigateUp()
                isSearchActive -> {
                  searchViewModel.dismissToDiscover()
                  headerCollapsePx = 0f
                  focusManager.clearFocus(force = true)
                  keyboardController?.hide()
                }
                else -> openSearchSmooth(UnifiedSearchTab.ALL)
              }
            },
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
          ) {
            Icon(
              painter =
                painterResource(if (isSearchActive) R.drawable.arrow_back else R.drawable.search),
              contentDescription = if (isSearchActive) "Back" else "Search",
              tint = searchBarFg,
              modifier = Modifier.size(21.dp),
            )
          }

          Box(modifier = Modifier.weight(1f)) {
            if (textFieldValue.text.isEmpty()) {
              Text(
                text =
                  when {
                    isNothing && uiState.searchMode == SearchMode.PODCAST -> "SEARCH PODCASTS..."
                    isNothing -> "SEARCH MUSIC..."
                    uiState.searchMode == SearchMode.PODCAST -> "Search podcasts, episodes, channels..."
                    else -> "What do you want to listen to?"
                  },
                style =
                  if (isNothing) NothingTextStyles.monoTimer.copy(color = searchBarPlaceholder)
                  else
                    MaterialTheme.typography.bodyLarge.copy(
                      color = searchBarPlaceholder,
                      fontSize = 15.sp,
                      lineHeight = 20.sp,
                      fontWeight = if (isSearchActive) FontWeight.Normal else FontWeight.Medium,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            BasicTextField(
              value = textFieldValue,
              onValueChange = { next ->
                textFieldValue = next
                searchViewModel.onQueryChange(next.text)
              },
              modifier =
                Modifier.fillMaxWidth()
                  .focusRequester(focusRequester)
                  .onFocusChanged {
                    if (it.isFocused && uiState.stage == UnifiedSearchStage.IDLE_DISCOVER) {
                      searchViewModel.openSearch(uiState.activeTab)
                    }
                  },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
              keyboardActions = KeyboardActions(onSearch = { submitQuery(textFieldValue.text, uiState.activeTab) }),
              textStyle =
                TextStyle(
                  color = searchBarFg,
                  fontFamily =
                    if (isNothing) NothingFonts.Sans else MaterialTheme.typography.bodyLarge.fontFamily,
                  fontSize = 15.sp,
                ),
              cursorBrush = SolidColor(accentColor),
            )
          }

          if (textFieldValue.text.isNotEmpty()) {
            IconButton(
              onClick = {
                textFieldValue = TextFieldValue("")
                searchViewModel.clearQuery()
                runCatching { focusRequester.requestFocus() }
                keyboardController?.show()
              },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.close),
                contentDescription = stringResource(R.string.clear_search),
                tint = searchBarFg.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp),
              )
            }
          } else {
            IconButton(
              onClick = {
                try {
                  val intent =
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                      putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                      )
                      putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search...")
                    }
                  speechRecognizerLauncher.launch(intent)
                } catch (_: Exception) {
                  showCadenceFeedback(
                    message = "Voice search isn't available on this device",
                    context = context,
                  )
                }
              },
              modifier = Modifier.size(48.dp),
            ) {
              Icon(
                painter = painterResource(R.drawable.mic),
                contentDescription = "Voice Search",
                tint = searchBarFg.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp),
              )
            }
          }

          if (isSearchActive) {
            val isPodcastSearch = uiState.searchMode == SearchMode.PODCAST
            // Compact 48dp icon toggle keeps full "What do you want to listen to?" visible on 360dp phones
            IconButton(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                searchViewModel.toggleSearchMode()
                coroutineScope.launch { listState.scrollToItem(0) }
              },
              modifier = Modifier.size(48.dp),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.size(32.dp)
                    .clip(CircleShape)
                    .background(
                      if (isPodcastSearch) accentColor.copy(alpha = 0.20f)
                      else searchBarFg.copy(alpha = 0.10f),
                    ),
              ) {
                Icon(
                  painter =
                    painterResource(if (isPodcastSearch) R.drawable.music_note else R.drawable.radio),
                  contentDescription =
                    if (isPodcastSearch) "Switch to music search"
                    else "Switch to podcast & YouTube search",
                  tint = if (isPodcastSearch) accentColor else searchBarFg,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }

      // Clean mode-scoped filter chips (Music tabs vs Podcast/YouTube tabs)
      if (uiState.stage == UnifiedSearchStage.SUBMITTED && !uiState.isOffline) {
        val visibleTabs = UnifiedSearchTab.tabsFor(uiState.searchMode)
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 2.dp),
        ) {
          visibleTabs.forEach { tab ->
            val selected = uiState.activeTab == tab
            echo.music.iad1tya.ui.component.CadenceFilterChip(
              label = tab.label,
              selected = selected,
              containerColor = if (selected) accentColor else MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor =
                if (selected) {
                  if (isNothing) Color.White else MaterialTheme.colorScheme.onPrimary
                } else {
                  MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                },
              onClick = {
                searchViewModel.selectTab(tab)
                coroutineScope.launch { listState.animateScrollToItem(0) }
              },
            )
          }
        }
      }
    }
  }

  DisposableEffect(lifecycleOwner, isPlayerExpanded) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          if (isPlayerExpanded) {
            keyboardController?.hide()
            focusManager.clearFocus()
          }
        }
        Lifecycle.Event.ON_PAUSE -> {
          focusManager.clearFocus()
          keyboardController?.hide()
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    if (isPlayerExpanded) {
      keyboardController?.hide()
      focusManager.clearFocus()
    }
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }
}

@Composable
private fun SearchErrorState(
  message: String,
  onRetry: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 64.dp),
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Button(onClick = onRetry) {
      Text("Retry")
    }
  }
}
