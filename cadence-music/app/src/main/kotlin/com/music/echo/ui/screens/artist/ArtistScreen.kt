package echo.music.iad1tya.ui.screens.artist

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEach
import androidx.datastore.preferences.core.edit
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalListenTogetherManager
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.artistvideo.ArtistVideo
import echo.music.iad1tya.canvas.AppleMusicArtistBackgroundProvider
import echo.music.iad1tya.constants.AppBarHeight
import echo.music.iad1tya.constants.BlockedArtistsKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.ShowArtistBackgroundVideoKey
import echo.music.iad1tya.constants.ShowArtistDescriptionKey
import echo.music.iad1tya.constants.ShowArtistSubscriberCountKey
import echo.music.iad1tya.constants.ShowArtistVideoKey
import echo.music.iad1tya.constants.ShowMonthlyListenersKey
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.AlbumGridItem
import echo.music.iad1tya.ui.component.ExpandableText
import echo.music.iad1tya.ui.component.HideOnScrollFAB
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LinkSegment
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.component.NavigationTitle
import echo.music.iad1tya.ui.component.NothingArtworkFrame
import echo.music.iad1tya.ui.component.NothingDottedDivider
import echo.music.iad1tya.ui.component.NothingPillButton
import echo.music.iad1tya.ui.component.SongListItem
import echo.music.iad1tya.ui.component.YouTubeGridItem
import echo.music.iad1tya.ui.component.YouTubeListItem
import echo.music.iad1tya.ui.component.shimmer.ButtonPlaceholder
import echo.music.iad1tya.ui.component.shimmer.ListItemPlaceHolder
import echo.music.iad1tya.ui.component.shimmer.TextPlaceholder
import echo.music.iad1tya.ui.menu.AlbumMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.menu.YouTubeAlbumMenu
import echo.music.iad1tya.ui.menu.YouTubeArtistMenu
import echo.music.iad1tya.ui.menu.YouTubePlaylistMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.ui.utils.fadingEdge
import echo.music.iad1tya.ui.utils.isScrollingUp
import echo.music.iad1tya.ui.utils.resize
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.listItemShape
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.ArtistViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun rememberArtistThumbRequest(
  url: String?,
  sizeDp: androidx.compose.ui.unit.Dp,
): coil3.request.ImageRequest? {
  val context = LocalContext.current
  val density = androidx.compose.ui.platform.LocalDensity.current
  val sizePx = remember(sizeDp, density) { with(density) { sizeDp.roundToPx() }.coerceAtLeast(1) }
  return remember(url, sizePx, context) {
    echo.music.iad1tya.utils.ArtworkCacheKey.request(
      context = context,
      rawUrl = url,
      sizePx = sizePx,
    )
  }
}

@OptIn(
  ExperimentalFoundationApi::class,
  ExperimentalMaterial3Api::class,
  ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun ArtistScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: ArtistViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val database = LocalDatabase.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current ?: return
  val listenTogetherManager = LocalListenTogetherManager.current
  val isGuest = listenTogetherManager?.isGuestPlaybackRestricted == true
  val isPlaying by playerConnection.isEffectivelyPlaying.collectAsStateWithLifecycle()
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val artistPage = viewModel.artistPage
  val libraryArtist by viewModel.libraryArtist.collectAsStateWithLifecycle()
  val librarySongs by viewModel.librarySongs.collectAsStateWithLifecycle()
  val libraryAlbums by viewModel.libraryAlbums.collectAsStateWithLifecycle()
  val artistVideoUrl by viewModel.artistVideoUrl.collectAsStateWithLifecycle()
  val artistVideoSong by viewModel.artistVideoSong.collectAsStateWithLifecycle()
  val spotifyPlayCounts by viewModel.spotifyPlayCounts.collectAsStateWithLifecycle()
  val extraPopularSongs by viewModel.extraPopularSongs.collectAsStateWithLifecycle()
  val savedLibrarySongIds = remember(librarySongs) { librarySongs.map { it.song.id }.toSet() }
  val hideExplicit by rememberPreference(key = HideExplicitKey, defaultValue = false)
  val filteredLibrarySongs =
    remember(librarySongs, hideExplicit) {
      val base = if (hideExplicit) librarySongs.filter { !it.song.explicit } else librarySongs
      base.distinctBy { it.id }
    }
  val filteredLibraryAlbums =
    remember(libraryAlbums, hideExplicit) {
      val base = if (hideExplicit) libraryAlbums.filter { !it.album.explicit } else libraryAlbums
      base.distinctBy { it.id }
    }
  val artistTitleForRelated = artistPage?.artist?.title.orEmpty()
  var spotifyRelatedArtists by
    remember(artistTitleForRelated) {
      mutableStateOf<List<echo.music.iad1tya.spotify.models.SpotifyArtist>>(emptyList())
    }
  val needsSpotifyRelatedFallback =
    artistPage != null && artistPage.sections.none { it.items.firstOrNull() is ArtistItem }
  LaunchedEffect(artistTitleForRelated, needsSpotifyRelatedFallback) {
    if (
      !needsSpotifyRelatedFallback ||
        !echo.music.iad1tya.spotify.Spotify.isAuthenticated() ||
        artistTitleForRelated.isBlank()
    ) {
      return@LaunchedEffect
    }
    spotifyRelatedArtists =
      withContext(Dispatchers.IO) {
        val spArtistId =
          echo.music.iad1tya.spotify.Spotify.search(
              query = artistTitleForRelated,
              types = listOf("artist"),
              limit = 3,
            )
            .getOrNull()
            ?.artists
            ?.items
            ?.firstOrNull()
            ?.id
            ?: return@withContext emptyList()
        echo.music.iad1tya.spotify.Spotify.artistRelatedArtists(spArtistId)
          .getOrNull()
          .orEmpty()
          .take(12)
      }
  }
  val showArtistDescription by
    rememberPreference(key = ShowArtistDescriptionKey, defaultValue = true)
  val showArtistSubscriberCount by
    rememberPreference(key = ShowArtistSubscriberCountKey, defaultValue = true)
  val showMonthlyListeners by rememberPreference(key = ShowMonthlyListenersKey, defaultValue = true)
  val dataSaverEnabled by
    rememberPreference(key = echo.music.iad1tya.constants.DataSaverEnabledKey, defaultValue = false)
  val showArtistVideoPref by rememberPreference(key = ShowArtistVideoKey, defaultValue = true)
  val showArtistVideo = if (dataSaverEnabled) false else showArtistVideoPref
  val showArtistBackgroundVideoPref by
    rememberPreference(key = ShowArtistBackgroundVideoKey, defaultValue = true)
  val showArtistBackgroundVideo = if (dataSaverEnabled) false else showArtistBackgroundVideoPref

  val lazyListState = rememberLazyListState()
  val snackbarHostState = remember { SnackbarHostState() }
  var showLocal by rememberSaveable { mutableStateOf(false) }
  var selectedArtistTab by rememberSaveable { mutableStateOf("music") }
  var expandPopularSongs by rememberSaveable { mutableStateOf(false) }
  var showArtistOptionsSheet by rememberSaveable { mutableStateOf(false) }
  var showArtistAboutPage by rememberSaveable { mutableStateOf(false) }
  var fallbackWikiBio by remember(viewModel.artistId) { mutableStateOf<String?>(null) }
  var fallbackWikiUrl by remember(viewModel.artistId) { mutableStateOf<String?>(null) }
  var fallbackWikiTitle by remember(viewModel.artistId) { mutableStateOf<String?>(null) }
  var verifiedArtistFacts by
    remember(viewModel.artistId) {
      mutableStateOf<echo.music.iad1tya.data.sources.metadata.VerifiedArtistFacts?>(null)
    }
  LaunchedEffect(artistPage?.artist?.id, artistPage?.description) {
    val page = artistPage
    if (page != null && page.description.isNullOrBlank()) {
      kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val summary = echo.music.iad1tya.utils.Wikipedia.fetchArtistBio(page.artist.title)
        if (summary != null) {
          fallbackWikiBio = summary.extract?.takeIf { it.isNotBlank() }
          fallbackWikiTitle = summary.title?.takeIf { it.isNotBlank() }
          fallbackWikiUrl =
            summary.title?.takeIf { it.isNotBlank() }?.let { title ->
              "https://en.wikipedia.org/wiki/${title.replace(" ", "_")}"
            }
        }
      }
    }
  }
  LaunchedEffect(showArtistAboutPage, artistPage?.artist?.id, fallbackWikiTitle, librarySongs.size) {
    val page = artistPage ?: return@LaunchedEffect
    if (!showArtistAboutPage || verifiedArtistFacts != null) return@LaunchedEffect
    val resolvedWikiTitle =
      fallbackWikiTitle
        ?: kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          echo.music.iad1tya.utils.Wikipedia.fetchArtistBio(page.artist.title)
            ?.title
            ?.takeIf { it.isNotBlank() }
            ?.also { title ->
              fallbackWikiTitle = title
              if (fallbackWikiUrl.isNullOrBlank()) {
                fallbackWikiUrl = "https://en.wikipedia.org/wiki/${title.replace(" ", "_")}"
              }
            }
        }
    val artistMbid =
      if (resolvedWikiTitle.isNullOrBlank()) {
        librarySongs.firstOrNull()?.let { sample ->
          echo.music.iad1tya.data.sources.metadata.MetadataEnrichmentRepository.getTrackMetadata(
            songId = sample.id,
            title = sample.song.title,
            artist = page.artist.title,
            durationMs = sample.song.duration.takeIf { it > 0 }?.times(1000L),
            isLocal = sample.song.isLocal,
          )?.artistMbid
        }
      } else {
        null
      }
    if (resolvedWikiTitle.isNullOrBlank() && artistMbid.isNullOrBlank()) return@LaunchedEffect
    verifiedArtistFacts =
      echo.music.iad1tya.data.sources.metadata.MetadataEnrichmentRepository.getArtistFacts(
        artistId = page.artist.id,
        wikipediaPageTitle = resolvedWikiTitle,
        artistMbid = artistMbid,
      )
  }
  val density = LocalDensity.current

  val blockedArtists by
    context.dataStore.data
      .map { it[BlockedArtistsKey] ?: emptySet() }
      .collectAsStateWithLifecycle(initialValue = emptySet())
  val blockedEntry = blockedArtists.find { it.startsWith("${viewModel.artistId}||") }
  val isBlocked = blockedEntry != null || blockedArtists.contains(viewModel.artistId)
  val onToggleBlock: () -> Unit = {
    coroutineScope.launch {
      context.dataStore.edit { prefs ->
        val current = prefs[BlockedArtistsKey] ?: emptySet()
        if (isBlocked) {
          val toRemove = current.filter {
            it == viewModel.artistId || it.startsWith("${viewModel.artistId}||")
          }
          prefs[BlockedArtistsKey] = current - toRemove.toSet()
        } else {
          val name = artistPage?.artist?.title ?: libraryArtist?.artist?.name ?: "Unknown Artist"
          prefs[BlockedArtistsKey] = current + "${viewModel.artistId}||${name}"
        }
      }
    }
  }
  val relatedArtists =
    remember(artistPage) {
      artistPage?.sections
        ?.flatMap { it.items }
        ?.filterIsInstance<ArtistItem>()
        ?.distinctBy { it.id }
        .orEmpty()
    }

  val systemBarsTopPadding = WindowInsets.systemBars.asPaddingValues().calculateTopPadding()
  val headerOffset = with(density) { -(systemBarsTopPadding + AppBarHeight).roundToPx() }

  val topBarCollapseRangePx = with(density) { 180.dp.toPx() }
  val topBarCollapseProgress: () -> Float =
    remember(lazyListState, topBarCollapseRangePx) {
      {
        if (lazyListState.firstVisibleItemIndex > 0) 1f
        else (lazyListState.firstVisibleItemScrollOffset / topBarCollapseRangePx).coerceIn(0f, 1f)
      }
    }
  val transparentAppBar by remember {
    derivedStateOf {
      lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset < 180
    }
  }

  val isSubscribed = libraryArtist?.artist?.bookmarkedAt != null
  val artistSwipeToQueue by
    echo.music.iad1tya.utils.rememberPreference(
      echo.music.iad1tya.constants.SwipeToSongKey,
      defaultValue = true,
    )
  val onToggleSubscribe: () -> Unit = {
    val willSubscribe = !isSubscribed
    val artist = libraryArtist?.artist
    val targetChannelId = artist?.channelId ?: artistPage?.artist?.channelId
    val targetId = artist?.id ?: artistPage?.artist?.id
    if (!targetChannelId.isNullOrBlank()) {
      echo.music.iad1tya.spotify.LibrarySyncQueue.enqueueStatic(
        context = context,
        kind = echo.music.iad1tya.spotify.LibrarySyncQueue.Kind.YT_SUBSCRIBE_ARTIST,
        targetId = targetChannelId,
        desiredSaved = willSubscribe,
      )
    }
    if (!targetId.isNullOrBlank()) {
      if (willSubscribe) {
        echo.music.iad1tya.ui.screens.library.LibraryActivityStore.markOpenedStatic(
          context = context,
          key = "artist:$targetId",
        )
      } else {
        echo.music.iad1tya.ui.screens.library.LibraryActivityStore.removeStatic(
          context = context,
          key = "artist:$targetId",
        )
      }
    }
    database.transaction {
      if (artist != null) {
        update(artist.copy(bookmarkedAt = if (willSubscribe) java.time.LocalDateTime.now() else null))
      } else {
        artistPage?.artist?.let {
          insert(
            ArtistEntity(
              id = it.id,
              name = it.title,
              channelId = it.channelId,
              thumbnailUrl = it.thumbnail,
              bookmarkedAt = java.time.LocalDateTime.now(),
            ),
          )
        }
      }
    }
    echo.music.iad1tya.ui.component.showLibraryFeedback(
      message = if (willSubscribe) "Added to Your Library" else "Removed from Your Library",
      snackbarHostState = null,
      scope = coroutineScope,
      context = context,
    )
  }

  val primaryAlbumRelease =
    remember(artistPage) {
      artistPage?.sections?.asSequence()
        ?.flatMap { it.items.asSequence() }
        ?.filterIsInstance<AlbumItem>()
        ?.firstOrNull()
    }
  val hasVideoSection =
    remember(artistPage) {
      artistPage?.sections?.any { section ->
        section.title.contains("video", ignoreCase = true)
      } == true
    }

  LaunchedEffect(libraryArtist) { showLocal = libraryArtist?.artist?.isLocal == true }

  val isEffectivelyOffline = echo.music.iad1tya.utils.LocalOfflineState.current.isEffectivelyOffline
  val artistDownloadUtil = echo.music.iad1tya.LocalDownloadUtil.current
  val artistPinnedIds by artistDownloadUtil.pinnedIds.collectAsStateWithLifecycle()
  val offlineArtistSongCount =
    remember(isEffectivelyOffline, showLocal, librarySongs, artistPinnedIds) {
      if (!isEffectivelyOffline || showLocal || librarySongs.isEmpty()) 0
      else {
        val mediaStore = artistDownloadUtil.playerCache
        librarySongs.count { s ->
          if (s.id in artistPinnedIds) {
            true
          } else {
            val len =
              androidx.media3.datasource.cache.ContentMetadata.getContentLength(
                mediaStore.getContentMetadata(s.id),
              )
            len > 0L && mediaStore.isCached(s.id, 0L, len)
          }
        }
      }
    }

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      state = lazyListState,
      contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) {
      if (artistPage == null && !showLocal) {
        item(key = "shimmer") {
          echo.music.iad1tya.ui.component.CadenceArtistHeroSkeleton(
            trackCount = 5,
            modifier = Modifier.offset { IntOffset(x = 0, y = headerOffset) },
          )
        }
      } else {
        item(key = "header") {
          val thumbnail = artistPage?.artist?.thumbnail ?: libraryArtist?.artist?.thumbnailUrl
          val artistName = artistPage?.artist?.title ?: libraryArtist?.artist?.name

          var backgroundVideoUrl by remember { mutableStateOf<String?>(null) }
          var songVideoShown by remember { mutableStateOf(false) }
          LaunchedEffect(artistName, showArtistBackgroundVideo) {
            if (artistName != null && showArtistBackgroundVideo) {
              withContext(Dispatchers.IO) {
                backgroundVideoUrl = AppleMusicArtistBackgroundProvider.getByArtistName(artistName)
              }
            }
          }

          Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val isNothing = MaterialTheme.isNothingTheme
            val nothingTokens = MaterialTheme.nothing
            val isTablet = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current > 600.dp
            val heroTopInset = systemBarsTopPadding + AppBarHeight
            val artHeightDp = (if (isTablet) 420.dp else 340.dp) + heroTopInset
            val artHeightPx = with(density) { artHeightDp.toPx() }

            // The artist's own background video, or else the video of a top song: shown over
            // the photo once it plays, instead of in a small square next to the name.
            val headerVideoUrl =
              backgroundVideoUrl?.takeIf { showArtistBackgroundVideo }
                ?: artistVideoUrl?.takeIf { showArtistVideo }
            if (!isNothing && (thumbnail != null || headerVideoUrl != null)) {
              Box(
                modifier =
                  Modifier.fillMaxWidth()
                    .layout { measurable, constraints ->
                      val fullHeightPx = artHeightDp.roundToPx()
                      val placeable =
                        measurable.measure(
                          constraints.copy(minHeight = fullHeightPx, maxHeight = fullHeightPx),
                        )
                      layout(placeable.width, 0) {
                        placeable.place(0, headerOffset)
                      }
                    },
              ) {
                Box(modifier = Modifier.fillMaxSize()) {
                  if (thumbnail != null) {
                    AsyncImage(
                      model = thumbnail.resize(1200, 1200),
                      contentDescription = null,
                      modifier = Modifier.fillMaxSize(),
                      contentScale = ContentScale.Crop,
                      alignment = Alignment.TopCenter,
                    )
                  }
                  if (headerVideoUrl != null) {
                    ArtistVideo(
                      videoUrl = headerVideoUrl,
                      modifier = Modifier.fillMaxSize(),
                      onClick = {},
                      onReadyChange = { ready ->
                        songVideoShown = ready && headerVideoUrl == artistVideoUrl
                      },
                    )
                  }
                  // Spotify-style subtle scrim: light top shade for button legibility on bright
                  // posters, fully clear middle so the artist stays vibrant, smooth bottom fade
                  // only right behind the overlapping name and stats.
                  Box(
                    modifier =
                      Modifier.fillMaxSize()
                        .background(
                          Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.56f),
                            0.18f to Color.Black.copy(alpha = 0.16f),
                            0.58f to Color.Transparent,
                            0.84f to MaterialTheme.colorScheme.background.copy(alpha = 0.62f),
                            1f to MaterialTheme.colorScheme.background,
                          ),
                        ),
                  )
                }
              }
            }

            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(
                    top =
                      if (isNothing) {
                        12.dp
                      } else if (thumbnail != null) {
                        if (isTablet) 290.dp else 212.dp
                      } else {
                        16.dp
                      },
                  ),
            ) {
              if (isNothing && thumbnail != null) {
                NothingArtworkFrame(
                  cornerRadius = 24.dp,
                  showCropMarks = true,
                  modifier =
                    Modifier.align(Alignment.CenterHorizontally)
                      .size(if (isTablet) 240.dp else 196.dp),
                ) {
                  AsyncImage(
                    model = thumbnail.resize(1200, 1200),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                  )
                }
                Spacer(Modifier.height(16.dp))
              }
              Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(bottom = 4.dp),
                ) {
                  Text(
                    text =
                      if (isNothing) (artistName ?: "Unknown").uppercase()
                      else (artistName ?: "Unknown"),
                    style =
                      if (isNothing) NothingTextStyles.displayHeader
                      else MaterialTheme.typography.headlineLarge,
                    color =
                      if (isNothing) nothingTokens.textPrimary
                      else Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = if (isNothing) 28.sp else 36.sp,
                    lineHeight = if (isNothing) 32.sp else 40.sp,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  if (!isNothing && !showLocal) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                      imageVector = Icons.Filled.Verified,
                      contentDescription = "Verified artist",
                      tint = echo.music.iad1tya.ui.theme.CadenceTokens.accent,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                }

                // Clean Spotify-style listener count line (no redundant clutter)
                val monthlyText =
                  if (showMonthlyListeners) {
                    echo.music.iad1tya.utils.ListenerFormatUtils.formatMonthlyListeners(
                      artistPage?.monthlyListenerCount,
                      stringResource(R.string.monthly_listeners),
                    )
                  } else null
                val subscriberText =
                  if (showArtistSubscriberCount && monthlyText == null) {
                    echo.music.iad1tya.utils.ListenerFormatUtils.formatSubscribers(
                      artistPage?.subscriberCountText,
                      stringResource(R.string.subscribers),
                    )
                  } else null
                val primaryMeta = monthlyText ?: subscriberText
                if (primaryMeta != null) {
                  Text(
                    text = primaryMeta,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                  )
                }

                // The song whose video plays at the top: says what the video is, and plays it.
                val videoSong = artistVideoSong
                if (songVideoShown && videoSong != null) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                      Modifier.padding(bottom = 14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f))
                        .clickable {
                          videoSong.endpoint?.let { playerConnection.playQueue(YouTubeQueue(it)) }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.music_note),
                      contentDescription = null,
                      modifier = Modifier.size(15.dp),
                      tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = videoSong.title,
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                Column(
                  modifier = Modifier.fillMaxWidth().padding(top = 0.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  if (isNothing) {
                    NothingPillButton(
                      text =
                        stringResource(
                          if (isSubscribed) R.string.subscribed else R.string.subscribe,
                        ),
                      iconRes = if (isSubscribed) R.drawable.subscribed else R.drawable.subscribe,
                      onClick = onToggleSubscribe,
                      primary = isSubscribed,
                      modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      if (!showLocal && !isGuest) {
                        artistPage?.artist?.radioEndpoint?.let { radioEndpoint ->
                          NothingPillButton(
                            text = stringResource(R.string.radio),
                            iconRes = R.drawable.radio,
                            onClick = { playerConnection.playQueue(YouTubeQueue(radioEndpoint)) },
                            primary = false,
                            modifier = Modifier.weight(1f),
                          )
                        }
                      }

                      if (!showLocal && !isGuest) {
                        artistPage?.artist?.shuffleEndpoint?.let { shuffleEndpoint ->
                          NothingPillButton(
                            text = stringResource(R.string.shuffle),
                            iconRes = R.drawable.shuffle,
                            onClick = {
                              playerConnection.playQueue(YouTubeQueue(shuffleEndpoint))
                            },
                            primary = true,
                            modifier = Modifier.weight(1f),
                          )
                        }
                      } else if (librarySongs.isNotEmpty() && !isGuest) {
                        NothingPillButton(
                          text = stringResource(R.string.shuffle),
                          iconRes = R.drawable.shuffle,
                          onClick = {
                            val shuffledSongs = librarySongs.shuffled()
                            if (shuffledSongs.isNotEmpty()) {
                              playerConnection.playShuffledQueue(
                                ListQueue(
                                  title = libraryArtist?.artist?.name ?: "Unknown Artist",
                                  items = shuffledSongs.map { it.toMediaItem() },
                                ),
                              )
                            }
                          },
                          primary = true,
                          modifier = Modifier.weight(1f),
                        )
                      }

                      NothingPillButton(
                        text = if (isBlocked) "Blocked" else "Block",
                        onClick = onToggleBlock,
                        primary = isBlocked,
                        modifier = Modifier.weight(1f),
                      )
                    }
                    NothingDottedDivider(modifier = Modifier.padding(top = 8.dp))
                  } else {
                    // Spotify-style horizontal action bar:
                    // Left: mini release artwork · Follow pill · Radio  |  Right: Shuffle · Play circle
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        val previewArt = primaryAlbumRelease?.thumbnail ?: thumbnail
                        if (!previewArt.isNullOrBlank()) {
                          AsyncImage(
                            model = previewArt,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier =
                              Modifier.size(34.dp, 42.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
                                .clickable {
                                  primaryAlbumRelease?.let { navController.navigate("album/${it.id}") }
                                },
                          )
                        }
                        Surface(
                          shape = CircleShape,
                          color = if (isSubscribed) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                          border =
                            BorderStroke(
                              1.dp,
                              if (isSubscribed) Color.White.copy(alpha = 0.3f)
                              else Color.White.copy(alpha = 0.45f),
                            ),
                          modifier = Modifier.height(34.dp).semantics { role = Role.Button },
                          onClick = onToggleSubscribe,
                        ) {
                          Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 20.dp),
                          ) {
                            Text(
                              text = if (isSubscribed) stringResource(R.string.following_state) else stringResource(R.string.follow_action),
                              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                              color = Color.White,
                              maxLines = 1,
                            )
                          }
                        }

                        if (!showLocal && !isGuest) {
                          artistPage?.artist?.radioEndpoint?.let { radioEndpoint ->
                            IconButton(
                              onClick = { playerConnection.playQueue(YouTubeQueue(radioEndpoint)) },
                              modifier = Modifier.size(36.dp),
                            ) {
                              Icon(
                                painter = painterResource(R.drawable.radio),
                                contentDescription = stringResource(R.string.radio),
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(22.dp),
                              )
                            }
                          }
                        }
                      }

                      val isArtistShuffleOn by playerConnection.shuffleModeEnabled.collectAsStateWithLifecycle()
                      val artistHaptic = LocalHapticFeedback.current
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        if (!showLocal && !isGuest) {
                          artistPage?.artist?.shuffleEndpoint?.let { shuffleEndpoint ->
                            Box(
                              contentAlignment = Alignment.Center,
                              modifier =
                                Modifier.size(44.dp)
                                  .clip(CircleShape)
                                  .background(
                                    if (isArtistShuffleOn)
                                      echo.music.iad1tya.ui.theme.CadenceTokens.positive.copy(alpha = 0.16f)
                                    else Color.Transparent,
                                  )
                                  .clickable {
                                    artistHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val nextShuffle = !isArtistShuffleOn
                                    playerConnection.player.shuffleModeEnabled = nextShuffle
                                    if (nextShuffle) {
                                      playerConnection.playQueue(YouTubeQueue(shuffleEndpoint))
                                    }
                                  },
                            ) {
                              Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                              ) {
                                Icon(
                                  painter = painterResource(R.drawable.shuffle),
                                  contentDescription = stringResource(R.string.shuffle),
                                  tint =
                                    if (isArtistShuffleOn)
                                      echo.music.iad1tya.ui.theme.CadenceTokens.positive
                                    else Color.White.copy(alpha = 0.85f),
                                  modifier = Modifier.size(22.dp),
                                )
                                if (isArtistShuffleOn) {
                                  Spacer(Modifier.height(2.dp))
                                  Box(
                                    modifier =
                                      Modifier.size(4.dp)
                                        .clip(CircleShape)
                                        .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
                                  )
                                }
                              }
                            }
                          }
                        } else if (librarySongs.isNotEmpty() && !isGuest) {
                          Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                              Modifier.size(44.dp)
                                .clip(CircleShape)
                                .background(
                                  if (isArtistShuffleOn)
                                    echo.music.iad1tya.ui.theme.CadenceTokens.positive.copy(alpha = 0.16f)
                                  else Color.Transparent,
                                )
                                .clickable {
                                  artistHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                  val nextShuffle = !isArtistShuffleOn
                                  playerConnection.player.shuffleModeEnabled = nextShuffle
                                  if (nextShuffle) {
                                    val shuffledSongs = librarySongs.shuffled()
                                    if (shuffledSongs.isNotEmpty()) {
                                      playerConnection.playShuffledQueue(
                                        ListQueue(
                                          title = libraryArtist?.artist?.name ?: "Unknown Artist",
                                          items = shuffledSongs.map { it.toMediaItem() },
                                        ),
                                      )
                                    }
                                  }
                                },
                          ) {
                            Column(
                              horizontalAlignment = Alignment.CenterHorizontally,
                              verticalArrangement = Arrangement.Center,
                            ) {
                              Icon(
                                painter = painterResource(R.drawable.shuffle),
                                contentDescription = stringResource(R.string.shuffle),
                                tint =
                                  if (isArtistShuffleOn)
                                    echo.music.iad1tya.ui.theme.CadenceTokens.positive
                                  else Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(22.dp),
                              )
                              if (isArtistShuffleOn) {
                                Spacer(Modifier.height(2.dp))
                                Box(
                                  modifier =
                                    Modifier.size(4.dp)
                                      .clip(CircleShape)
                                      .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
                                )
                              }
                            }
                          }
                        }

                        Surface(
                          shape = CircleShape,
                          color = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(48.dp).semantics { role = Role.Button },
                          onClick = {
                            if (showLocal) {
                              if (librarySongs.isNotEmpty()) {
                                playerConnection.playQueue(
                                  ListQueue(
                                    title = libraryArtist?.artist?.name ?: "Unknown Artist",
                                    items = librarySongs.map { it.toMediaItem() },
                                  ),
                                )
                              }
                            } else {
                              val songSection =
                                artistPage?.sections?.find { section ->
                                  (section.items.firstOrNull() as? SongItem)?.album != null
                                }
                              val songs =
                                songSection?.items?.filterIsInstance<SongItem>()?.map { it.toMediaItem() }
                                  .orEmpty()
                              if (songs.isNotEmpty()) {
                                playerConnection.playQueue(
                                  ListQueue(
                                    title = artistPage?.artist?.title ?: "Artist",
                                    items = songs,
                                  ),
                                )
                              } else {
                                artistPage?.artist?.shuffleEndpoint?.let {
                                  playerConnection.playQueue(YouTubeQueue(it))
                                }
                              }
                            }
                          },
                        ) {
                          Box(contentAlignment = Alignment.Center) {
                            Icon(
                              imageVector = Icons.Filled.PlayArrow,
                              contentDescription = "Play",
                              tint = MaterialTheme.colorScheme.onPrimary,
                              modifier = Modifier.size(30.dp),
                            )
                          }
                        }
                      }
                    }
                  }
                }
              }
              Spacer(modifier = Modifier.height(4.dp))
            }
          }
        }

        // Sticky Spotify-style Music | Video tab strip (100% solid opaque to prevent text bleed)
        if (!showLocal && artistPage != null && hasVideoSection) {
          stickyHeader(key = "artist_tabs_sticky") {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .background(MaterialTheme.colorScheme.background)
                  .padding(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(24.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              listOf("music" to "Music", "video" to "Video").forEach { (key, label) ->
                val selected = selectedArtistTab == key
                Column(
                  modifier =
                    Modifier.clickable { selectedArtistTab = key }
                      .padding(top = 6.dp, bottom = 4.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Text(
                    text = label,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                  Box(
                    modifier =
                      Modifier.width(if (selected) 36.dp else 0.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary),
                  )
                }
              }
            }
          }
        }

        // Songs available offline shortcut row — shown ONLY when offline (no internet or manual Offline Mode)
        // AND the artist actually has at least 1 downloaded / 100%-cached song ready without internet.
        if (isEffectivelyOffline && !showLocal && offlineArtistSongCount > 0) {
          item(key = "artist_offline_songs_row") {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { navController.navigate("artist/${viewModel.artistId}/offline") }
                  .padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.size(46.dp)) {
                val offlineAvatarReq =
                  rememberArtistThumbRequest(
                    artistPage?.artist?.thumbnail ?: libraryArtist?.artist?.thumbnailUrl,
                    46.dp,
                  )
                AsyncImage(
                  model = offlineAvatarReq,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
                Box(
                  modifier =
                    Modifier.align(Alignment.BottomEnd)
                      .size(18.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.background)
                      .padding(2.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    painter = painterResource(R.drawable.ic_offline_backup),
                    contentDescription = null,
                    tint = echo.music.iad1tya.ui.theme.CadenceTokens.positive,
                    modifier = Modifier.size(12.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Songs available offline",
                  color = MaterialTheme.colorScheme.onSurface,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text =
                    if (offlineArtistSongCount == 1) "1 song • Ready without internet"
                    else "$offlineArtistSongCount songs • Ready without internet",
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 13.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }

        // Liked songs shortcut row (Spotify-style)
        if (!showLocal && librarySongs.isNotEmpty()) {
          item(key = "artist_liked_songs_row", contentType = "artist_shortcut_row") {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clickable { navController.navigate("artist/${viewModel.artistId}/songs") }
                  .padding(horizontal = 16.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(modifier = Modifier.size(46.dp)) {
                val likedAvatarReq =
                  rememberArtistThumbRequest(
                    artistPage?.artist?.thumbnail ?: libraryArtist?.artist?.thumbnailUrl,
                    46.dp,
                  )
                AsyncImage(
                  model = likedAvatarReq,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize().clip(CircleShape),
                )
                Box(
                  modifier =
                    Modifier.align(Alignment.BottomEnd)
                      .size(18.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.background)
                      .padding(2.dp)
                      .clip(CircleShape)
                      .background(echo.music.iad1tya.ui.theme.CadenceTokens.positive),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(9.dp),
                  )
                }
              }
              Spacer(modifier = Modifier.width(14.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Liked songs",
                  color = MaterialTheme.colorScheme.onSurface,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text =
                    "${librarySongs.size} ${if (librarySongs.size == 1) "song" else "songs"} • ${artistPage?.artist?.title ?: libraryArtist?.artist?.name.orEmpty()}",
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  fontSize = 13.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
              )
            }
          }
        }

        if (showLocal) {
          if (librarySongs.isNotEmpty()) {
            item(key = "local_songs_title", contentType = "section_title") {
              NavigationTitle(
                title = stringResource(R.string.songs),
                modifier = Modifier.animateItem(),
                onClick = { navController.navigate("artist/${viewModel.artistId}/songs") },
              )
            }

            itemsIndexed(
              items = filteredLibrarySongs,
              key = { _, item -> "local_song_${item.id}" },
              contentType = { _, _ -> "library_song" },
            ) { index, song ->
              SongListItem(
                song = song,
                showInLibraryIcon = true,
                isActive = song.id == mediaMetadata?.id,
                isPlaying = isPlaying,
                shape = listItemShape(index, filteredLibrarySongs.size),
                trailingContent = {
                  IconButton(
                    onClick = {
                      menuState.show {
                        SongMenu(
                          originalSong = song,
                          navController = navController,
                          onDismiss = menuState::dismiss,
                        )
                      }
                    },
                  ) {
                    Icon(
                      painter = painterResource(R.drawable.more_vert),
                      contentDescription = null,
                    )
                  }
                },
                modifier =
                  Modifier.fillMaxWidth()
                    .combinedClickable(
                      onClick = {
                        if (song.id == mediaMetadata?.id) {
                          playerConnection.togglePlayPause()
                        } else {
                          playerConnection.playQueue(
                            ListQueue(
                              title = libraryArtist?.artist?.name ?: "Unknown Artist",
                              items = librarySongs.map { it.toMediaItem() },
                              startIndex = index,
                            ),
                          )
                        }
                      },
                      onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuState.show {
                          SongMenu(
                            originalSong = song,
                            navController = navController,
                            onDismiss = menuState::dismiss,
                          )
                        }
                      },
                    )
                    .animateItem(),
              )
            }
          }

          if (libraryAlbums.isNotEmpty()) {
            item(key = "local_albums_title", contentType = "section_title") {
              NavigationTitle(
                title = stringResource(R.string.albums),
                modifier = Modifier.animateItem(),
                onClick = { navController.navigate("artist/${viewModel.artistId}/albums") },
              )
            }

            item(key = "local_albums_list", contentType = "horizontal_carousel") {
              LazyRow(
                contentPadding =
                  WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues(),
              ) {
                itemsIndexed(
                  items = filteredLibraryAlbums,
                  key = { _, it -> "local_album_${it.id}" },
                  contentType = { _, _ -> "library_album" },
                ) { _, album ->
                  AlbumGridItem(
                    album = album,
                    isActive = mediaMetadata?.album?.id == album.id,
                    isPlaying = isPlaying,
                    coroutineScope = coroutineScope,
                    modifier =
                      Modifier.combinedClickable(
                          onClick = { navController.navigate("album/${album.id}") },
                          onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuState.show {
                              AlbumMenu(
                                originalAlbum = album,
                                navController = navController,
                                onDismiss = menuState::dismiss,
                              )
                            }
                          },
                        )
                        .animateItem(),
                  )
                }
              }
            }
          }
        } else {
          val sectionsToShow =
            artistPage?.sections.orEmpty().filter { section ->
              if (!hasVideoSection) true
              else if (selectedArtistTab == "video") section.title.contains("video", ignoreCase = true)
              else !section.title.contains("video", ignoreCase = true)
            }

          var emittedFirstSection = false
          sectionsToShow.fastForEach { section ->
            if (section.items.isNotEmpty()) {
              val isFirstSection = !emittedFirstSection
              emittedFirstSection = true
              val hasShortcutAbove = offlineArtistSongCount > 0 || librarySongs.isNotEmpty()
              val sectionTopPadding = if (isFirstSection && hasShortcutAbove) 8.dp else 20.dp
              val isSongsSection = (section.items.firstOrNull() as? SongItem)?.album != null
              val isAlbumOrSingleSection =
                section.items.firstOrNull() is AlbumItem &&
                  (section.title.contains("album", ignoreCase = true) ||
                    section.title.contains("release", ignoreCase = true) ||
                    section.title.contains("single", ignoreCase = true))
              val isArtistSimilarSection = section.items.firstOrNull() is ArtistItem
              val sectionItems = section.items.distinctBy { it.id }

              item(key = "section_${section.title}") {
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .padding(start = 16.dp, end = 16.dp, top = sectionTopPadding, bottom = 10.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text =
                      when {
                        isSongsSection && section.title.contains("top", ignoreCase = true) -> stringResource(R.string.popular_section)
                        else -> section.title
                      },
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                  )
                  section.moreEndpoint?.let { ep ->
                    echo.music.iad1tya.ui.component.CadenceSectionActionLink(
                      onClick = {
                        navController.navigate(
                          artistItemsRoute(viewModel.artistId, ep.browseId, ep.params),
                        )
                      },
                    )
                  }
                }
              }

              if (isSongsSection) {
                val baseSongs = sectionItems.filterIsInstance<SongItem>()
                val mergedSongs =
                  if (extraPopularSongs.size > baseSongs.size) {
                    (baseSongs + extraPopularSongs).distinctBy { it.id }.take(10)
                  } else {
                    baseSongs.take(10)
                  }
                val canExpandMore = mergedSongs.size > 5 || section.moreEndpoint != null
                val visibleSongs =
                  if (expandPopularSongs) mergedSongs else mergedSongs.take(5)
                itemsIndexed(
                  items = visibleSongs,
                  key = { _, it -> "youtube_song_${section.title}_${it.id}" },
                  contentType = { _, _ -> "youtube_song" },
                ) { index, song ->
                  val isCurrent = mediaMetadata?.id == song.id
                  val isSavedInLibrary = song.id in savedLibrarySongIds
                  val normalizedTitle =
                    remember(song.title) {
                      echo.music.iad1tya.spotify.Spotify.normalizeTrackTitleForPlayCount(song.title)
                    }
                  val exactSpotifyCount =
                    spotifyPlayCounts[normalizedTitle]
                      ?: spotifyPlayCounts[
                        echo.music.iad1tya.spotify.Spotify.normalizeTrackTitleForPlayCount(
                          song.title.substringBefore("(").substringBefore(" - "),
                        ),
                      ]
                  val countDisplay =
                    remember(exactSpotifyCount, song.playsText) {
                      when {
                        exactSpotifyCount != null ->
                          echo.music.iad1tya.spotify.Spotify.formatExactPlayCount(exactSpotifyCount)
                        !song.playsText.isNullOrBlank() -> song.playsText
                        else -> null
                      }
                    }
                  val songRowContent: @Composable () -> Unit = {
                    Row(
                      modifier =
                        Modifier.fillMaxWidth()
                          .combinedClickable(
                            onClick = {
                              if (isCurrent) {
                                playerConnection.togglePlayPause()
                              } else {
                                playerConnection.playQueue(
                                  YouTubeQueue(
                                    WatchEndpoint(videoId = song.id),
                                    song.toMediaMetadata(),
                                  ),
                                )
                              }
                            },
                            onLongClick = {
                              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                              menuState.show {
                                YouTubeSongMenu(
                                  song = song,
                                  navController = navController,
                                  onDismiss = menuState::dismiss,
                                )
                              }
                            },
                          )
                          .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                    Text(
                      text = "${index + 1}",
                      color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                      fontSize = 14.sp,
                      fontWeight = FontWeight.Medium,
                      textAlign = TextAlign.Center,
                      modifier = Modifier.width(24.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    val songThumbReq = rememberArtistThumbRequest(song.thumbnail, 48.dp)
                    AsyncImage(
                      model = songThumbReq,
                      contentDescription = song.title,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(48.dp).clip(RoundedCornerShape(4.dp)),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = song.title,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                      ) {
                        if (song.explicit) {
                          echo.music.iad1tya.ui.component.Icon.Explicit(
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            trailingSpacing = 0.dp,
                          )
                        }
                        if (song.isVideoSong) {
                          Text(
                            text = "Video •",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp,
                            maxLines = 1,
                          )
                        }
                        Text(
                          text =
                            countDisplay
                              ?: song.artists.joinToString(", ") { it.name }.ifBlank {
                                artistPage?.artist?.title.orEmpty()
                              },
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          fontSize = 13.sp,
                          lineHeight = 17.sp,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }
                    if (isSavedInLibrary) {
                      Icon(
                        painter = painterResource(R.drawable.ic_player_check_circle),
                        contentDescription = "Saved in library",
                        tint = echo.music.iad1tya.ui.theme.CadenceTokens.accent,
                        modifier = Modifier.padding(end = 2.dp).size(20.dp),
                      )
                    }
                    IconButton(
                      onClick = {
                        menuState.show {
                          YouTubeSongMenu(
                            song = song,
                            navController = navController,
                            onDismiss = menuState::dismiss,
                          )
                        }
                      },
                    ) {
                      Icon(
                        painter = painterResource(R.drawable.more_vert),
                        contentDescription = stringResource(R.string.more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    }
                  }
                  if (artistSwipeToQueue) {
                    echo.music.iad1tya.ui.component.SwipeToSongBox(
                      mediaItem = song.toMediaItem(),
                      modifier = Modifier.fillMaxWidth().animateItem(),
                    ) {
                      songRowContent()
                    }
                  } else {
                    Box(modifier = Modifier.fillMaxWidth().animateItem()) {
                      songRowContent()
                    }
                  }
                }

                if (canExpandMore) {
                  item(key = "popular_see_more_${section.title}") {
                    Box(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Surface(
                        color = Color.Transparent,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                        modifier =
                          Modifier.clip(CircleShape).clickable {
                            val next = !expandPopularSongs
                            if (next && mergedSongs.size <= 5) {
                              section.moreEndpoint?.let { ep ->
                                viewModel.loadExtraPopularSongsIfNeeded(ep.browseId, ep.params)
                              }
                            }
                            expandPopularSongs = next
                          },
                      ) {
                        Text(
                          text = if (expandPopularSongs) stringResource(R.string.show_less) else stringResource(R.string.see_more),
                          color = MaterialTheme.colorScheme.onSurface,
                          fontSize = 13.sp,
                          fontWeight = FontWeight.SemiBold,
                          modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                        )
                      }
                    }
                  }
                }

                // Compact horizontal Spotify-style "Artist Pick" editorial card right below Popular songs
                if (selectedArtistTab == "music" && primaryAlbumRelease != null) {
                  item(key = "artist_pick_card") {
                    Column(
                      modifier =
                        Modifier.fillMaxWidth()
                          .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                    ) {
                      Text(
                        text = stringResource(R.string.artist_pick),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 12.dp),
                      )
                      Row(
                        modifier =
                          Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { navController.navigate("album/${primaryAlbumRelease.id}") }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        val latestReleaseReq = rememberArtistThumbRequest(primaryAlbumRelease.thumbnail, 80.dp)
                        AsyncImage(
                          model = latestReleaseReq,
                          contentDescription = primaryAlbumRelease.title,
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(
                          modifier = Modifier.weight(1f),
                          verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                          ) {
                            val artistAvatarReq = rememberArtistThumbRequest(artistPage?.artist?.thumbnail ?: primaryAlbumRelease.thumbnail, 20.dp)
                            AsyncImage(
                              model = artistAvatarReq,
                              contentDescription = null,
                              contentScale = ContentScale.Crop,
                              modifier = Modifier.size(20.dp).clip(CircleShape),
                            )
                            Text(
                              text = "Posted by ${artistPage?.artist?.title.orEmpty()}",
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                              fontSize = 12.5.sp,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                          }
                          Text(
                            text = primaryAlbumRelease.title,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                          Text(
                            text = listOfNotNull("New Release", primaryAlbumRelease.year?.toString())
                              .joinToString(" • "),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.5.sp,
                          )
                        }
                      }
                    }
                  }
                }
              } else if (isAlbumOrSingleSection && selectedArtistTab == "music") {
                // Vertical Spotify-style releases list (Albums / Singles & EPs)
                val visibleReleases = sectionItems.take(4)
                itemsIndexed(
                  items = visibleReleases,
                  key = { _, it -> "youtube_release_${section.title}_${it.id}" },
                  contentType = { _, _ -> "youtube_release" },
                ) { idx, raw ->
                  val album = raw as AlbumItem
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .combinedClickable(
                          onClick = { navController.navigate("album/${album.id}") },
                          onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuState.show {
                              YouTubeAlbumMenu(
                                albumItem = album,
                                navController = navController,
                                onDismiss = menuState::dismiss,
                              )
                            }
                          },
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    val releaseThumbReq = rememberArtistThumbRequest(album.thumbnail, 68.dp)
                    AsyncImage(
                      model = releaseThumbReq,
                      contentDescription = album.title,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(68.dp).clip(RoundedCornerShape(8.dp)),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      if (idx == 0 && section.title.contains("album", ignoreCase = true)) {
                        Text(
                          text = "Latest release",
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          fontSize = 12.sp,
                          fontWeight = FontWeight.Medium,
                        )
                      }
                      Text(
                        text = album.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = listOfNotNull(
                            if (section.title.contains("single", ignoreCase = true)) "Single" else "Album",
                            album.year?.toString(),
                          )
                          .joinToString(" • "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                      )
                    }
                  }
                }
                section.moreEndpoint?.let { ep ->
                  item(key = "see_discography_${section.title}") {
                    Box(
                      modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Surface(
                        color = Color.Transparent,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier =
                          Modifier.clip(CircleShape).clickable {
                            navController.navigate(
                              artistItemsRoute(viewModel.artistId, ep.browseId, ep.params),
                            )
                          },
                      ) {
                        Text(
                          text = if (section.title.contains("single", ignoreCase = true)) "See all singles" else "See discography",
                          color = MaterialTheme.colorScheme.onSurface,
                          fontSize = 13.sp,
                          fontWeight = FontWeight.SemiBold,
                          modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                        )
                      }
                    }
                  }
                }
              } else if (isArtistSimilarSection) {
                // Consistent circular artist avatars for "Fans also like"
                item(key = "section_artists_${section.title}", contentType = "horizontal_carousel") {
                  LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                  ) {
                    items(
                      items = sectionItems,
                      key = { "youtube_similar_artist_${it.id}" },
                      contentType = { "similar_artist" },
                    ) { raw ->
                      val artistItem = raw as ArtistItem
                      Column(
                        modifier =
                          Modifier.width(126.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .combinedClickable(
                              onClick = { navController.navigate("artist/${artistItem.id}") },
                              onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuState.show {
                                  YouTubeArtistMenu(
                                    artist = artistItem,
                                    onDismiss = menuState::dismiss,
                                  )
                                }
                              },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                      ) {
                        val similarThumbReq = rememberArtistThumbRequest(artistItem.thumbnail, 122.dp)
                        AsyncImage(
                          model = similarThumbReq,
                          contentDescription = artistItem.title,
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.size(122.dp).clip(CircleShape),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                          text = artistItem.title,
                          color = MaterialTheme.colorScheme.onSurface,
                          fontSize = 14.sp,
                          fontWeight = FontWeight.SemiBold,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          textAlign = TextAlign.Center,
                        )
                      }
                    }
                  }
                }
              } else {
                item(key = "section_list_${section.title}", contentType = "horizontal_carousel") {
                  LazyRow(
                    contentPadding =
                      WindowInsets.systemBars.only(WindowInsetsSides.Horizontal).asPaddingValues(),
                  ) {
                    items(
                      items = sectionItems,
                      key = { "youtube_album_${it.id}" },
                      contentType = { "youtube_grid_item" },
                    ) { item ->
                      YouTubeGridItem(
                        item = item,
                        isActive =
                          when (item) {
                            is SongItem -> mediaMetadata?.id == item.id
                            is AlbumItem -> mediaMetadata?.album?.id == item.id
                            else -> false
                          },
                        isPlaying = isPlaying,
                        coroutineScope = coroutineScope,
                        thumbnailRatio = if (section.title.contains("video", ignoreCase = true)) 16f / 9f else 1f,
                        modifier =
                          Modifier.combinedClickable(
                              onClick = {
                                when (item) {
                                  is SongItem ->
                                    playerConnection.playQueue(
                                      YouTubeQueue(
                                        WatchEndpoint(videoId = item.id),
                                        item.toMediaMetadata(),
                                      ),
                                    )
                                  is AlbumItem -> navController.navigate("album/${item.id}")
                                  is ArtistItem -> navController.navigate("artist/${item.id}")
                                  is PlaylistItem ->
                                    navController.navigate("online_playlist/${item.id}")
                                }
                              },
                              onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuState.show {
                                  when (item) {
                                    is SongItem ->
                                      YouTubeSongMenu(
                                        song = item,
                                        navController = navController,
                                        onDismiss = menuState::dismiss,
                                      )
                                    is AlbumItem ->
                                      YouTubeAlbumMenu(
                                        albumItem = item,
                                        navController = navController,
                                        onDismiss = menuState::dismiss,
                                      )
                                    is ArtistItem ->
                                      YouTubeArtistMenu(
                                        artist = item,
                                        onDismiss = menuState::dismiss,
                                      )
                                    is PlaylistItem ->
                                      YouTubePlaylistMenu(
                                        playlist = item,
                                        coroutineScope = coroutineScope,
                                        onDismiss = menuState::dismiss,
                                      )
                                  }
                                }
                              },
                            )
                            .animateItem(),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Fallback "Fans also like" powered by Spotify.artistRelatedArtists() when YT Music omits it
        if (!showLocal && needsSpotifyRelatedFallback && spotifyRelatedArtists.isNotEmpty()) {
          item(key = "spotify_related_artists_fallback", contentType = "horizontal_carousel") {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp)) {
              Text(
                text = "Fans also like",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
              )
              LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
              ) {
                items(
                  items = spotifyRelatedArtists,
                  key = { "sp_rel_${it.id}" },
                  contentType = { "related_artist" },
                ) { rel ->
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier =
                      Modifier.width(104.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                          coroutineScope.launch {
                            val ytId =
                              kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                com.music.innertube.YouTube.search(
                                    query = rel.name,
                                    filter = com.music.innertube.YouTube.SearchFilter.FILTER_ARTIST,
                                  )
                                  .getOrNull()
                                  ?.items
                                  ?.filterIsInstance<ArtistItem>()
                                  ?.firstOrNull()
                                  ?.id
                              }
                            if (!ytId.isNullOrBlank()) {
                              navController.navigate("artist/$ytId")
                            }
                          }
                        },
                  ) {
                    val relThumbReq = rememberArtistThumbRequest(rel.images.firstOrNull()?.url, 96.dp)
                    AsyncImage(
                      model = relThumbReq,
                      contentDescription = rel.name,
                      contentScale = ContentScale.Crop,
                      modifier =
                        Modifier.size(96.dp)
                          .clip(CircleShape)
                          .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                      text = rel.name,
                      color = MaterialTheme.colorScheme.onSurface,
                      style = MaterialTheme.typography.bodySmall,
                      fontWeight = FontWeight.Medium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }

        // Rich Spotify-style About card with artist photo, Verified check, listeners, Follow pill, 3-line bio + see more, opening full Artist About page
        if (!showLocal && showArtistDescription && artistPage != null) {
          val bioRuns = artistPage.descriptionRuns
          val resolvedBio = artistPage.description?.takeIf { it.isNotBlank() } ?: fallbackWikiBio
          val monthly = artistPage.monthlyListenerCount?.takeIf { it.isNotBlank() }
          val subs = artistPage.subscriberCountText?.takeIf { it.isNotBlank() }
          val aboutPhoto = artistPage.artist.thumbnail

          if (!resolvedBio.isNullOrEmpty() || !bioRuns.isNullOrEmpty() || monthly != null || subs != null) {
            item(key = "spotify_about_card") {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 22.dp),
              ) {
                Text(
                  text = stringResource(R.string.about_section),
                  color = MaterialTheme.colorScheme.onSurface,
                  fontSize = 20.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(bottom = 12.dp),
                )
                Surface(
                  shape = RoundedCornerShape(16.dp),
                  color = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceCard,
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(16.dp))
                      .clickable { showArtistAboutPage = true },
                ) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    if (!aboutPhoto.isNullOrBlank()) {
                      Box(modifier = Modifier.fillMaxWidth().height(196.dp)) {
                        AsyncImage(
                          model = aboutPhoto.resize(1200, 1200),
                          contentDescription = artistPage.artist.title,
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                          modifier =
                            Modifier.fillMaxSize()
                              .background(
                                Brush.verticalGradient(
                                  0f to Color.Transparent,
                                  0.58f to Color.Transparent,
                                  1f to echo.music.iad1tya.ui.theme.CadenceTokens.surfaceCard,
                                ),
                              ),
                        )
                      }
                    }
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(18.dp),
                      verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                          Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                          ) {
                            Text(
                              text = artistPage.artist.title,
                              color = MaterialTheme.colorScheme.onSurface,
                              fontSize = 20.sp,
                              fontWeight = FontWeight.Bold,
                              maxLines = 1,
                              overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                              imageVector = Icons.Filled.Verified,
                              contentDescription = null,
                              tint = echo.music.iad1tya.ui.theme.CadenceTokens.accent,
                              modifier = Modifier.size(18.dp),
                            )
                          }
                          val statsLabel =
                            echo.music.iad1tya.utils.ListenerFormatUtils.formatMonthlyListeners(
                              monthly,
                              stringResource(R.string.monthly_listeners),
                            )
                              ?: echo.music.iad1tya.utils.ListenerFormatUtils.formatSubscribers(
                                subs,
                                stringResource(R.string.subscribers),
                              )
                          if (statsLabel != null) {
                            Text(
                              text = statsLabel,
                              color = MaterialTheme.colorScheme.onSurfaceVariant,
                              fontSize = 13.sp,
                            )
                          }
                        }
                        Surface(
                          color = if (isSubscribed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f) else Color.Transparent,
                          shape = CircleShape,
                          border =
                            BorderStroke(
                              1.dp,
                              if (isSubscribed) MaterialTheme.colorScheme.outline
                              else MaterialTheme.colorScheme.outlineVariant,
                            ),
                          modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleSubscribe),
                        ) {
                          Text(
                            text = if (isSubscribed) "Following" else "Follow",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                          )
                        }
                      }
                      if (!resolvedBio.isNullOrBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                          Text(
                            text = resolvedBio,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                          )
                          Text(
                            text = "see more",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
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
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier =
        Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current)
          .align(Alignment.BottomCenter),
    )
  }

  val isNothingAppBar = MaterialTheme.isNothingTheme
  val nothingAppBarTokens = MaterialTheme.nothing
  val appBarBgColor =
    if (isNothingAppBar) nothingAppBarTokens.canvas else MaterialTheme.colorScheme.background
  val appBarOnSurface = MaterialTheme.colorScheme.onSurface
  val collapseProg = topBarCollapseProgress()
  val appBarIconTint =
    if (isNothingAppBar) Color.White
    else androidx.compose.ui.graphics.lerp(Color.White, appBarOnSurface, collapseProg)
  TopAppBar(
    title = {
      Text(
        text =
          if (isNothingAppBar) artistPage?.artist?.title.orEmpty().uppercase()
          else artistPage?.artist?.title.orEmpty(),
        style =
          if (isNothingAppBar) NothingTextStyles.screenTitle
          else androidx.compose.material3.LocalTextStyle.current,
        modifier =
          Modifier.graphicsLayer {
            alpha = ((topBarCollapseProgress() - 0.55f) / 0.45f).coerceIn(0f, 1f)
          },
      )
    },
    navigationIcon = {
      IconButton(
        onClick = navController::navigateUp,
        onLongClick = navController::backToMain,
        modifier =
          Modifier.drawBehind {
              if (isNothingAppBar) {
                drawCircle(color = nothingAppBarTokens.surface1)
              } else {
                val pillAlpha = ((1f - topBarCollapseProgress()) * 0.40f).coerceIn(0f, 0.40f)
                if (pillAlpha > 0.005f) {
                  drawCircle(color = Color.Black.copy(alpha = pillAlpha))
                }
              }
            }
            .then(
              if (isNothingAppBar) Modifier.border(1.dp, nothingAppBarTokens.border, CircleShape)
              else Modifier,
            ),
      ) {
        Icon(
          painterResource(R.drawable.arrow_back),
          contentDescription = null,
          tint = appBarIconTint,
        )
      }
    },
    actions = {
      val currentArtistId = artistPage?.artist?.id ?: viewModel.artistId
      val currentArtistTitle = artistPage?.artist?.title
      val isThisArtistPlaying =
        isPlaying &&
          mediaMetadata?.artists?.any { artist ->
            (!currentArtistId.isNullOrBlank() && artist.id == currentArtistId) ||
              (!currentArtistTitle.isNullOrBlank() && artist.name.equals(currentArtistTitle, ignoreCase = true))
          } == true
      val showStickyPlay =
        lazyListState.firstVisibleItemIndex > 0 && artistPage?.artist?.playEndpoint != null
      echo.music.iad1tya.ui.screens.playlist.StickyPlaylistPlayButton(
        visible = showStickyPlay,
        isPlaying = isThisArtistPlaying,
        onClick = {
          if (isThisArtistPlaying) {
            playerConnection.togglePlayPause()
          } else {
            artistPage?.artist?.playEndpoint?.let { ep ->
              playerConnection.playQueue(YouTubeQueue(ep))
            }
          }
        },
      )
      IconButton(
        modifier =
          Modifier.drawBehind {
              if (isNothingAppBar) {
                drawCircle(color = nothingAppBarTokens.surface1)
              } else {
                val pillAlpha = ((1f - topBarCollapseProgress()) * 0.40f).coerceIn(0f, 0.40f)
                if (pillAlpha > 0.005f) {
                  drawCircle(color = Color.Black.copy(alpha = pillAlpha))
                }
              }
            }
            .then(
              if (isNothingAppBar) Modifier.border(1.dp, nothingAppBarTokens.border, CircleShape)
              else Modifier,
            ),
        onClick = { showArtistOptionsSheet = true },
      ) {
        Icon(
          painterResource(R.drawable.more_vert),
          contentDescription = "More options",
          tint = appBarIconTint,
        )
      }
    },
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = appBarBgColor.copy(alpha = collapseProg),
        scrolledContainerColor = appBarBgColor.copy(alpha = collapseProg),
        titleContentColor = appBarOnSurface,
        navigationIconContentColor = appBarOnSurface,
        actionIconContentColor = appBarOnSurface,
      ),
  )

  if (showArtistAboutPage && artistPage != null) {
    val aboutBio = artistPage.description?.takeIf { it.isNotBlank() } ?: fallbackWikiBio
    val aboutLinks =
      remember(
        aboutBio,
        artistPage.descriptionRuns,
        artistPage.artist.shareLink,
        fallbackWikiUrl,
        verifiedArtistFacts,
      ) {
        val extraRunUrls =
          verifiedArtistFacts?.officialLinks?.map { it.label to it.url }.orEmpty()
        extractArtistSocialLinks(
          description = aboutBio,
          runUrls =
            artistPage.descriptionRuns
              ?.mapNotNull { run ->
                val url = run.navigationEndpoint?.urlEndpoint?.url ?: return@mapNotNull null
                run.text to url
              }
              .orEmpty() + extraRunUrls,
          artistShareLink = artistPage.artist.shareLink,
          wikipediaUrl = fallbackWikiUrl,
        )
      }
    val aboutAlbums =
      remember(artistPage.sections) {
        artistPage.sections
          .flatMap { it.items }
          .filterIsInstance<com.music.innertube.models.AlbumItem>()
          .distinctBy { it.id }
      }
    val earliestYear = remember(aboutAlbums) { aboutAlbums.mapNotNull { it.year }.minOrNull() }

    ArtistAboutFullScreenDialog(
      artistName = artistPage.artist.title,
      artistThumbnail = artistPage.artist.thumbnail,
      monthlyListenerRaw = artistPage.monthlyListenerCount,
      subscriberCountRaw = artistPage.subscriberCountText,
      bioText = aboutBio,
      releaseCount = aboutAlbums.size,
      earliestReleaseYear = earliestYear,
      socialLinks = aboutLinks,
      origin = verifiedArtistFacts?.origin,
      activeSinceYear = verifiedArtistFacts?.activeSinceYear,
      onDismiss = { showArtistAboutPage = false },
    )
  }

  if (showArtistOptionsSheet) {
    val sheetArtistName = artistPage?.artist?.title ?: libraryArtist?.artist?.name ?: "Artist"
    val sheetThumb = artistPage?.artist?.thumbnail ?: libraryArtist?.artist?.thumbnailUrl
    val sheetMonthly =
      echo.music.iad1tya.utils.ListenerFormatUtils.formatMonthlyListeners(
        artistPage?.monthlyListenerCount,
        stringResource(R.string.monthly_listeners),
      ) ?: echo.music.iad1tya.utils.ListenerFormatUtils.formatSubscribers(
        artistPage?.subscriberCountText,
        stringResource(R.string.subscribers),
      )
    ArtistOptionsBottomSheet(
      artistId = viewModel.artistId,
      artistName = sheetArtistName,
      artistThumbnail = sheetThumb,
      shareLink = artistPage?.artist?.shareLink,
      isFollowing = isSubscribed,
      isBlocked = isBlocked,
      hasRadio = artistPage?.artist?.radioEndpoint != null || librarySongs.isNotEmpty(),
      monthlyListenersText = sheetMonthly,
      description = artistPage?.description,
      relatedArtists = relatedArtists,
      onDismiss = { showArtistOptionsSheet = false },
      onToggleFollow = onToggleSubscribe,
      onToggleBlock = onToggleBlock,
      onStartJam = { navController.navigate("listen_together_from_topbar") },
      onGoToRadio = {
        val radioEndpoint = artistPage?.artist?.radioEndpoint
        if (radioEndpoint != null) {
          playerConnection.playQueue(YouTubeQueue(radioEndpoint))
        } else if (librarySongs.isNotEmpty()) {
          playerConnection.playShuffledQueue(
            ListQueue(
              title = "$sheetArtistName Radio",
              items = librarySongs.shuffled().map { it.toMediaItem() },
            ),
          )
        }
      },
      onOpenRelatedArtist = { related ->
        navController.navigate("artist/${related.id}")
      },
    )
  }
}

internal fun artistItemsRoute(
  artistId: String,
  browseId: String?,
  params: String?,
): String {
  val encodedArtist = android.net.Uri.encode(artistId)
  val encodedBrowse = android.net.Uri.encode(browseId.orEmpty())
  val encodedParams = android.net.Uri.encode(params.orEmpty())
  return "artist/$encodedArtist/items?browseId=$encodedBrowse&params=$encodedParams"
}
