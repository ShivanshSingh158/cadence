package echo.music.iad1tya.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.menu.ArtistMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.viewmodels.PastPeriodSummary
import echo.music.iad1tya.viewmodels.StatsContentMode
import echo.music.iad1tya.viewmodels.StatsTimeFilter
import echo.music.iad1tya.viewmodels.StatsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
  navController: NavController,
  viewModel: StatsViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val lazyListState = rememberLazyListState()

  val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
  val contentMode by viewModel.contentMode.collectAsStateWithLifecycle()
  val currentWindow by viewModel.currentWindow.collectAsStateWithLifecycle()
  val totalPlays by viewModel.pureTotalPlays.collectAsStateWithLifecycle()
  val prevTotalPlays by viewModel.purePrevTotalPlays.collectAsStateWithLifecycle()
  val totalPlayTime by viewModel.pureTotalPlayTimeMs.collectAsStateWithLifecycle()
  val prevTotalPlayTime by viewModel.purePrevTotalPlayTimeMs.collectAsStateWithLifecycle()
  val allTimePlayTime by viewModel.allTimePlayTime.collectAsStateWithLifecycle()
  val uniqueSongsCount by viewModel.pureUniqueSongsCount.collectAsStateWithLifecycle()
  val uniqueArtistsCount by viewModel.pureUniqueArtistsCount.collectAsStateWithLifecycle()
  val uniqueAlbumsCount by viewModel.uniqueAlbumsCount.collectAsStateWithLifecycle()
  val topSongs by viewModel.pureTopSongsTopTen.collectAsStateWithLifecycle()
  val mostPlayedSongs by viewModel.mostPlayedSongs.collectAsStateWithLifecycle()
  val topArtists by viewModel.pureTopArtistsTopTen.collectAsStateWithLifecycle()
  val mostPlayedArtists by viewModel.mostPlayedArtists.collectAsStateWithLifecycle()
  val songTrends by viewModel.pureSongTrends.collectAsStateWithLifecycle()
  val artistTrends by viewModel.pureArtistTrends.collectAsStateWithLifecycle()
  val pastWeeklySummaries by viewModel.pastWeeklySummaries.collectAsStateWithLifecycle()
  val pastMonthlySummaries by viewModel.pastMonthlySummaries.collectAsStateWithLifecycle()
  val hasLoaded by viewModel.hasLoaded.collectAsStateWithLifecycle()

  val isPodcastMode = contentMode == StatsContentMode.PODCASTS

  var showHistorySheet by remember { mutableStateOf(false) }
  var showInfoSheet by remember { mutableStateOf(false) }
  var showPeriodPickerSheet by remember { mutableStateOf(false) }
  var selectedPastSummary by remember { mutableStateOf<PastPeriodSummary?>(null) }

  val mostPlayedSongsById = remember(mostPlayedSongs) { mostPlayedSongs.associateBy { it.id } }
  val mostPlayedArtistsById = remember(mostPlayedArtists) { mostPlayedArtists.associateBy { it.id } }

  val pastSummaries =
    when (selectedFilter) {
      StatsTimeFilter.MONTH -> pastMonthlySummaries
      else -> pastWeeklySummaries
    }
  val pastSectionTitle =
    if (selectedFilter == StatsTimeFilter.MONTH) "Past months" else "Past weeks"

  Box(modifier = Modifier.fillMaxSize().background(StatsPalette.Canvas)) {
    val topInset = WindowInsets.statusBars.asPaddingValues()
    val bottomInset =
      LocalPlayerAwareWindowInsets.current
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
        .asPaddingValues()

    LazyColumn(
      state = lazyListState,
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = topInset.calculateTopPadding() + 64.dp,
          bottom = bottomInset.calculateBottomPadding() + 32.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(20.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      // Ultra-compact single-line period chip ("This week ▾ · 21–27 Dec")
      item(key = "stats_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Surface(
            color = StatsPalette.Card,
            shape = CircleShape,
            modifier =
              Modifier.clip(CircleShape).clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showPeriodPickerSheet = true
              },
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
              Text(
                text = "${selectedFilter.heading} ▾",
                color = StatsPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
              )
              if (currentWindow.subtitle.isNotBlank()) {
                Text(
                  text = "· ${currentWindow.subtitle}",
                  color = StatsPalette.TextSecondary,
                  fontSize = 13.sp,
                )
              }
            }
          }
          Icon(
            imageVector = Icons.Outlined.HelpOutline,
            contentDescription = "How stats work",
            tint = StatsPalette.TextSecondary,
            modifier =
              Modifier.size(20.dp)
                .clip(CircleShape)
                .clickable { showInfoSheet = true },
          )
        }
      }

      if (!hasLoaded) {
        item(key = "stats_loading") {
          echo.music.iad1tya.ui.component.CadenceListShimmer(
            count = 5,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
          )
        }
      } else if (topSongs.isEmpty() && topArtists.isEmpty()) {
        item(key = "stats_empty") {
          StatsEmptyState(
            isPodcastMode = isPodcastMode,
            onExplore = { navController.backToMain() },
          )
        }
      } else {
        // Spotify-clean borderless Bento overview grid (Time listened + Top song/episode + Top artist/show)
        item(key = "stats_bento_overview") {
          val leadArtist = topArtists.firstOrNull()
          val leadSong = topSongs.firstOrNull()
          StatsBentoOverviewGrid(
            totalPlayTimeMs = totalPlayTime,
            prevPlayTimeMs = prevTotalPlayTime,
            totalPlays = totalPlays,
            prevPlays = prevTotalPlays,
            comparisonLabel = selectedFilter.comparisonLabel,
            topSong = leadSong,
            topArtist = leadArtist,
            topArtistTrend = leadArtist?.let { artistTrends[it.id] },
            isPodcastMode = isPodcastMode,
            onTimeClick = { showHistorySheet = true },
            onTopSongClick = {
              navController.navigate("stats/top_songs") { launchSingleTop = true }
            },
            onTopArtistClick = {
              navController.navigate("stats/top_artists") { launchSingleTop = true }
            },
          )
        }

        // Open borderless Top 3 preview -> "Show all" opens full Top 10 detail screen
        if (topSongs.isNotEmpty()) {
          item(key = "top_songs_section") {
            TopRankedSongsCard(
              songs = topSongs,
              trends = songTrends,
              activeSongId = mediaMetadata?.id,
              title = if (isPodcastMode) "Top podcast episodes" else "Top songs",
              isPodcastMode = isPodcastMode,
              onShowAll = {
                navController.navigate("stats/top_songs") { launchSingleTop = true }
              },
              onShuffleTop =
                if (isPodcastMode) null
                else {
                  {
                    val items = topSongs.mapNotNull { mostPlayedSongsById[it.id] }
                    if (items.isNotEmpty()) {
                      playerConnection.playShuffledQueue(
                        ListQueue(
                          title = selectedFilter.heading,
                          items = items.map { it.toMediaMetadata().toMediaItem() }.shuffled(),
                        ),
                      )
                    }
                  }
                },
              onPlaySong = { _, song ->
                if (song.id == mediaMetadata?.id) {
                  playerConnection.togglePlayPause()
                } else {
                  val matched = mostPlayedSongsById[song.id]
                  playerConnection.playQueue(
                    YouTubeQueue(
                      endpoint = WatchEndpoint(song.id),
                      preloadItem = matched?.toMediaMetadata(),
                    ),
                  )
                }
              },
              onOpenSongMenu = { _, song ->
                val matched = mostPlayedSongsById[song.id]
                if (matched != null) {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    SongMenu(
                      originalSong = matched,
                      navController = navController,
                      onDismiss = menuState::dismiss,
                    )
                  }
                }
              },
            )
          }
        }

        // Open borderless Top 3 Artists (Music) or Top 3 Shows (Podcasts, ranked by time!)
        if (topArtists.isNotEmpty()) {
          item(key = "top_artists_section") {
            TopRankedArtistsCard(
              artists = topArtists,
              trends = artistTrends,
              title = if (isPodcastMode) "Top shows" else "Top artists",
              isPodcastMode = isPodcastMode,
              onShowAll = {
                navController.navigate("stats/top_artists") { launchSingleTop = true }
              },
              onOpenArtist = { artist -> navController.navigate("artist/${artist.id}") { launchSingleTop = true } },
              onOpenArtistMenu = { artist ->
                val entity = mostPlayedArtistsById[artist.id]
                if (entity != null) {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  menuState.show {
                    ArtistMenu(
                      originalArtist = entity,
                      coroutineScope = coroutineScope,
                      onDismiss = menuState::dismiss,
                    )
                  }
                }
              },
            )
          }
        }
      }

      // Past weeks / Past months timeline
      if (pastSummaries.isNotEmpty()) {
        item(key = "past_header", contentType = "section_header") {
          Text(
            text = pastSectionTitle,
            color = StatsPalette.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
        items(
          items = pastSummaries,
          key = { it.id },
          contentType = { "past_period" },
        ) { summary ->
          PastPeriodCard(
            summary = summary,
            isPodcastMode = isPodcastMode,
            onClick = { selectedPastSummary = summary },
          )
        }
      }
    }

    CenterAlignedTopAppBar(
      title = {
        // Sleek compact segmented switcher inside TopBar: [ Music | Podcasts ]
        Surface(
          color = StatsPalette.Card,
          shape = CircleShape,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(3.dp),
          ) {
            echo.music.iad1tya.viewmodels.StatsContentMode.entries.forEach { mode ->
              val isSelected = contentMode == mode
              Surface(
                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                shape = CircleShape,
                modifier =
                  Modifier.clip(CircleShape).clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.contentMode.value = mode
                  },
              ) {
                Text(
                  text = mode.label,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.surface
                    else StatsPalette.TextSecondary,
                  fontSize = 13.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                )
              }
            }
          }
        }
      },
      navigationIcon = {
        IconButton(
          onClick = navController::navigateUp,
          onLongClick = navController::backToMain,
        ) {
          Icon(
            painterResource(R.drawable.arrow_back),
            contentDescription = "Back",
            tint = StatsPalette.TextPrimary,
          )
        }
      },
      actions = {
        IconButton(onClick = { showHistorySheet = true }) {
          Icon(
            painter = painterResource(R.drawable.history),
            contentDescription = "Activity history",
            tint = StatsPalette.TextPrimary,
          )
        }
      },
      colors =
        TopAppBarDefaults.centerAlignedTopAppBarColors(
          containerColor = StatsPalette.Canvas.copy(alpha = 0.94f),
          scrolledContainerColor = StatsPalette.Canvas,
        ),
    )

    if (showInfoSheet) {
      StatsInfoSheet(onDismiss = { showInfoSheet = false })
    }

    if (showPeriodPickerSheet) {
      echo.music.iad1tya.ui.component.CadenceModalSheet(
        onDismissRequest = { showPeriodPickerSheet = false },
        sheetState =
          androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Time range",
            color = StatsPalette.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 6.dp),
          )
          StatsTimeFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            Surface(
              color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
              shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.selectedFilter.value = filter
                    showPeriodPickerSheet = false
                  },
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              ) {
                Text(
                  text = filter.heading,
                  color = if (selected) MaterialTheme.colorScheme.primary else StatsPalette.TextPrimary,
                  fontSize = 15.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
                if (selected) {
                  Text(
                    text = "✓",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
          Spacer(Modifier.height(16.dp))
        }
      }
    }

    selectedPastSummary?.let { summary ->
      PeriodDetailSheet(
        summary = summary,
        isPodcastMode = isPodcastMode,
        onPlaySong = { song ->
          playerConnection.playQueue(
            YouTubeQueue(endpoint = WatchEndpoint(song.id)),
          )
        },
        onOpenArtist = { artistId -> navController.navigate("artist/$artistId") },
        onDismiss = { selectedPastSummary = null },
      )
    }

    if (showHistorySheet) {
      ActivityHistoryBottomSheet(
        onDismiss = { showHistorySheet = false },
        totalPlayTimeMs = totalPlayTime,
        allTimePlayTimeMs = allTimePlayTime,
        uniqueSongs = uniqueSongsCount,
        uniqueArtists = uniqueArtistsCount,
        uniqueAlbums = uniqueAlbumsCount,
        periodLabel = selectedFilter.heading,
      )
    }
  }
}
