package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.menu.ArtistMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.viewmodels.StatsAggregation
import echo.music.iad1tya.viewmodels.StatsRankTrend
import echo.music.iad1tya.viewmodels.StatsTimeFilter
import echo.music.iad1tya.viewmodels.StatsViewModel

private fun periodPhrase(filter: StatsTimeFilter): String =
  when (filter) {
    StatsTimeFilter.WEEK -> "this week"
    StatsTimeFilter.MONTH -> "this month"
    StatsTimeFilter.QUARTER -> "in the last 3 months"
    StatsTimeFilter.ALL -> "all time"
  }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TopArtistsDetailScreen(
  navController: NavController,
  viewModel: StatsViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val context = androidx.compose.ui.platform.LocalContext.current
  val coroutineScope = rememberCoroutineScope()

  val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
  val contentMode by viewModel.contentMode.collectAsStateWithLifecycle()
  val currentWindow by viewModel.currentWindow.collectAsStateWithLifecycle()
  val artists by viewModel.pureTopArtistsTopTen.collectAsStateWithLifecycle()
  val uniqueArtistsCount by viewModel.pureUniqueArtistsCount.collectAsStateWithLifecycle()
  val totalPlayTimeMs by viewModel.pureTotalPlayTimeMs.collectAsStateWithLifecycle()
  val artistEntities by viewModel.mostPlayedArtists.collectAsStateWithLifecycle()
  val artistEntitiesById = remember(artistEntities) { artistEntities.associateBy { it.id } }
  val trends by viewModel.pureArtistTrends.collectAsStateWithLifecycle()
  val streaks by viewModel.artistStreaks.collectAsStateWithLifecycle()
  val isPodcastMode = contentMode == echo.music.iad1tya.viewmodels.StatsContentMode.PODCASTS

  val topInset = WindowInsets.statusBars.asPaddingValues()
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
      .asPaddingValues()

  Box(modifier = Modifier.fillMaxSize().background(StatsPalette.Canvas)) {
    LazyColumn(
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = topInset.calculateTopPadding() + 64.dp,
          bottom = bottomInset.calculateBottomPadding() + 28.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      item(key = "top_artists_header") {
        val accent = MaterialTheme.colorScheme.primary
        val highlight =
          if (isPodcastMode) formatMinutesShort(totalPlayTimeMs)
          else "$uniqueArtistsCount ${if (uniqueArtistsCount == 1) "artist" else "artists"}"
        Column(modifier = Modifier.padding(bottom = 16.dp)) {
          Text(
            text = currentWindow.subtitle,
            color = StatsPalette.TextSecondary,
            fontSize = 13.5.sp,
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text =
              buildAnnotatedString {
                append("You listened to ")
                withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) {
                  append(highlight)
                }
                if (isPodcastMode) append(" of podcasts ") else append(" ")
                append(periodPhrase(selectedFilter))
              },
            color = StatsPalette.TextPrimary,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      itemsIndexed(
        items = artists,
        key = { _, a -> a.id },
        contentType = { _, _ -> "artist_row" },
      ) { idx, artist ->
        val trend = trends[artist.id]
        val streak = streaks[artist.id] ?: 0
        val entity = artistEntitiesById[artist.id]
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .combinedClickable(
                onClick = { navController.navigate("artist/${artist.id}") },
                onLongClick = {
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
              .padding(vertical = 8.dp, horizontal = 2.dp),
        ) {
          Column(
            modifier = Modifier.width(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            if (trend is StatsRankTrend.Up) {
              Text(text = "▲", color = StatsPalette.UpGreen, fontSize = 8.sp)
            }
            Text(
              text = "${idx + 1}",
              color = StatsPalette.TextPrimary,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              style = TextStyle(fontFeatureSettings = "tnum"),
            )
            if (trend is StatsRankTrend.Down) {
              Text(text = "▼", color = StatsPalette.DownCoral, fontSize = 8.sp)
            }
          }
          Spacer(Modifier.width(10.dp))
          ArtistCircleAvatar(
            name = artist.name,
            imageUrl = artist.thumbnailUrl,
            size = 56.dp,
          )
          Spacer(Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = artist.name,
              color = StatsPalette.TextPrimary,
              fontSize = 16.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val metric =
              if (isPodcastMode) formatMinutesShort(artist.timeListenedMs)
              else formatPlaysCount(artist.playCount)
            val subtitle =
              if (streak >= 2) "$metric · $streak weeks in top 10"
              else metric
            Spacer(Modifier.height(2.dp))
            Text(
              text = subtitle,
              color = StatsPalette.TextSecondary,
              fontSize = 12.5.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(fontFeatureSettings = "tnum"),
            )
          }
          if (entity != null) {
            IconButton(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menuState.show {
                  ArtistMenu(
                    originalArtist = entity,
                    coroutineScope = coroutineScope,
                    onDismiss = menuState::dismiss,
                  )
                }
              },
            ) {
              Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Artist options",
                tint = StatsPalette.TextSecondary,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }

    CenterAlignedTopAppBar(
      title = {
        Text(
          text = if (isPodcastMode) "Top shows" else "Top artists",
          color = StatsPalette.TextPrimary,
          fontSize = 17.sp,
          fontWeight = FontWeight.SemiBold,
        )
      },
      navigationIcon = {
        IconButton(onClick = navController::navigateUp) {
          Icon(
            painterResource(R.drawable.arrow_back),
            contentDescription = "Back",
            tint = StatsPalette.TextPrimary,
          )
        }
      },
      actions = {
        IconButton(
          onClick = {
            val heading = if (isPodcastMode) "Top shows" else "Top artists"
            val lines =
              artists.take(StatsAggregation.TOP_LIMIT).mapIndexed { i, a ->
                val m = if (isPodcastMode) formatMinutesShort(a.timeListenedMs) else formatPlaysCount(a.playCount)
                "${i + 1}. ${a.name} ($m)"
              }
            val text = "$heading (${currentWindow.subtitle})\n" + lines.joinToString("\n")
            val sendIntent =
              android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT, text)
              }
            context.startActivity(android.content.Intent.createChooser(sendIntent, null))
          },
        ) {
          Icon(
            painterResource(R.drawable.share),
            contentDescription = "Share",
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
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TopSongsDetailScreen(
  navController: NavController,
  viewModel: StatsViewModel = hiltViewModel(),
) {
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val context = androidx.compose.ui.platform.LocalContext.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
  val contentMode by viewModel.contentMode.collectAsStateWithLifecycle()
  val currentWindow by viewModel.currentWindow.collectAsStateWithLifecycle()
  val songsStats by viewModel.pureTopSongsTopTen.collectAsStateWithLifecycle()
  val uniqueSongsCount by viewModel.pureUniqueSongsCount.collectAsStateWithLifecycle()
  val totalPlayTimeMs by viewModel.pureTotalPlayTimeMs.collectAsStateWithLifecycle()
  val songsFull by viewModel.mostPlayedSongs.collectAsStateWithLifecycle()
  val trends by viewModel.pureSongTrends.collectAsStateWithLifecycle()
  val streaks by viewModel.songStreaks.collectAsStateWithLifecycle()
  val songsFullById = remember(songsFull) { songsFull.associateBy { it.id } }
  val isPodcastMode = contentMode == echo.music.iad1tya.viewmodels.StatsContentMode.PODCASTS

  val topInset = WindowInsets.statusBars.asPaddingValues()
  val bottomInset =
    LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
      .asPaddingValues()

  Box(modifier = Modifier.fillMaxSize().background(StatsPalette.Canvas)) {
    LazyColumn(
      contentPadding =
        PaddingValues(
          start = 16.dp,
          end = 16.dp,
          top = topInset.calculateTopPadding() + 64.dp,
          bottom = bottomInset.calculateBottomPadding() + 28.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      item(key = "top_songs_header") {
        val accent = MaterialTheme.colorScheme.primary
        val highlight =
          if (isPodcastMode) formatMinutesShort(totalPlayTimeMs)
          else "$uniqueSongsCount ${if (uniqueSongsCount == 1) "song" else "songs"}"
        Column(modifier = Modifier.padding(bottom = 16.dp)) {
          Text(
            text = currentWindow.subtitle,
            color = StatsPalette.TextSecondary,
            fontSize = 13.5.sp,
          )
          Spacer(Modifier.height(6.dp))
          Text(
            text =
              buildAnnotatedString {
                append("You listened to ")
                withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) {
                  append(highlight)
                }
                if (isPodcastMode) append(" of podcasts ") else append(" ")
                append(periodPhrase(selectedFilter))
              },
            color = StatsPalette.TextPrimary,
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
          )
          if (!isPodcastMode && songsStats.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Surface(
              color = StatsPalette.Card,
              shape = CircleShape,
              modifier =
                Modifier.clip(CircleShape).clickable {
                  val topItems = songsStats.mapNotNull { songsFullById[it.id] }
                  if (topItems.isNotEmpty()) {
                    playerConnection.playShuffledQueue(
                      ListQueue(
                        title = "Top songs",
                        items = topItems.map { it.toMediaMetadata().toMediaItem() }.shuffled(),
                      ),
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
                  imageVector = Icons.Filled.Shuffle,
                  contentDescription = null,
                  tint = StatsPalette.TextPrimary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = "Shuffle top 10",
                  color = StatsPalette.TextPrimary,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }

      itemsIndexed(
        items = songsStats,
        key = { _, s -> s.id },
        contentType = { _, _ -> "song_row" },
      ) { idx, song ->
        val isActive = song.id == mediaMetadata?.id
        val trend = trends[song.id]
        val streak = streaks[song.id] ?: 0
        val plays = song.songCountListened ?: 0
        val songThumbReq = rememberThumbRequest(song.thumbnailUrl, 56.dp)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .combinedClickable(
                onClick = {
                  if (isActive) {
                    playerConnection.togglePlayPause()
                  } else {
                    val matched = songsFullById[song.id] ?: songsFull.getOrNull(idx)
                    playerConnection.playQueue(
                      YouTubeQueue(
                        endpoint = WatchEndpoint(song.id),
                        preloadItem = matched?.toMediaMetadata(),
                      ),
                    )
                  }
                },
                onLongClick = {
                  val matched = songsFullById[song.id] ?: songsFull.getOrNull(idx)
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
              .padding(vertical = 8.dp, horizontal = 2.dp),
        ) {
          Column(
            modifier = Modifier.width(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            if (trend is StatsRankTrend.Up) {
              Text(text = "▲", color = StatsPalette.UpGreen, fontSize = 8.sp)
            }
            Text(
              text = "${idx + 1}",
              color = if (isActive) StatsPalette.UpGreen else StatsPalette.TextPrimary,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              style = TextStyle(fontFeatureSettings = "tnum"),
            )
            if (trend is StatsRankTrend.Down) {
              Text(text = "▼", color = StatsPalette.DownCoral, fontSize = 8.sp)
            }
          }
          Spacer(Modifier.width(10.dp))
          AsyncImage(
            model = songThumbReq,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)),
          )
          Spacer(Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = song.title,
              color = if (isActive) StatsPalette.UpGreen else StatsPalette.TextPrimary,
              fontSize = 15.5.sp,
              fontWeight = FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            song.artistName?.takeIf { it.isNotBlank() }?.let { artist ->
              Spacer(Modifier.height(1.dp))
              Text(
                text = artist,
                color = StatsPalette.TextSecondary,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            val metric =
              if (isPodcastMode) formatMinutesShort(song.timeListened ?: 0L)
              else formatPlaysCount(plays)
            Spacer(Modifier.height(1.dp))
            Text(
              text =
                if (streak >= 2) "$metric · $streak weeks in top 10"
                else metric,
              color = StatsPalette.TextMuted,
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = TextStyle(fontFeatureSettings = "tnum"),
            )
          }
          IconButton(
            onClick = {
              val matched = songsFullById[song.id] ?: songsFull.getOrNull(idx)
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
          ) {
            Icon(
              imageVector = Icons.Filled.MoreVert,
              contentDescription = "Song options",
              tint = StatsPalette.TextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }

    CenterAlignedTopAppBar(
      title = {
        Text(
          text = if (isPodcastMode) "Top podcast episodes" else "Top songs",
          color = StatsPalette.TextPrimary,
          fontSize = 17.sp,
          fontWeight = FontWeight.SemiBold,
        )
      },
      navigationIcon = {
        IconButton(onClick = navController::navigateUp) {
          Icon(
            painterResource(R.drawable.arrow_back),
            contentDescription = "Back",
            tint = StatsPalette.TextPrimary,
          )
        }
      },
      actions = {
        IconButton(
          onClick = {
            val heading = if (isPodcastMode) "Top podcast episodes" else "Top songs"
            val lines =
              songsStats.take(StatsAggregation.TOP_LIMIT).mapIndexed { i, s ->
                val m =
                  if (isPodcastMode) formatMinutesShort(s.timeListened ?: 0L)
                  else formatPlaysCount(s.songCountListened ?: 0)
                "${i + 1}. ${s.title} ($m)"
              }
            val text = "$heading (${currentWindow.subtitle})\n" + lines.joinToString("\n")
            val sendIntent =
              android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT, text)
              }
            context.startActivity(android.content.Intent.createChooser(sendIntent, null))
          },
        ) {
          Icon(
            painterResource(R.drawable.share),
            contentDescription = "Share",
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
  }
}
