package echo.music.iad1tya.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachReversed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.utils.parseCookieString
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.HistorySource
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.db.entities.EventWithSong
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.extensions.metadata
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.playback.queues.PlaybackContext
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.component.LocalMenuState
import echo.music.iad1tya.ui.menu.SelectionMediaMetadataMenu
import echo.music.iad1tya.ui.menu.SongMenu
import echo.music.iad1tya.ui.menu.YouTubeSongMenu
import echo.music.iad1tya.utils.EpisodeProgress
import echo.music.iad1tya.utils.SavedEpisodeRecord
import echo.music.iad1tya.utils.rememberPreference
import echo.music.iad1tya.viewmodels.DateAgo
import echo.music.iad1tya.viewmodels.HistoryViewModel
import echo.music.iad1tya.viewmodels.RecentsCategory
import echo.music.iad1tya.viewmodels.RecentsEntry
import echo.music.iad1tya.viewmodels.RecentsSubFilter
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SpotifyGreen: Color
  @Composable get() = echo.music.iad1tya.ui.theme.CadenceTokens.accent
private val SpotifyPillDark = Color(0xFF2A2A2A)
private val SpotifyMutedText: Color
  @Composable get() = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary
private val SpotifyChevronOutline = Color(0xFF727272)
private val SpotifyProgressTrack = Color(0xFF3E3E3E)
private val LikedGradient =
  Brush.linearGradient(
    colors = listOf(Color(0xFF450AF5), Color(0xFF8E8EE5), Color(0xFFC4EFD9)),
  )
private val LikedBadgeGradient =
  Brush.linearGradient(
    colors = listOf(Color(0xFF5D2AF6), Color(0xFFB5A9F6)),
  )
private val YourEpisodesGreen = Color(0xFF1E8E3E)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
  navController: NavController,
  viewModel: HistoryViewModel = hiltViewModel(),
) {
  val context = LocalContext.current
  val menuState = LocalMenuState.current
  val haptic = LocalHapticFeedback.current
  val playerConnection = LocalPlayerConnection.current ?: return
  val mediaMetadata by playerConnection.mediaMetadata.collectAsStateWithLifecycle()

  var inSelectMode by rememberSaveable { mutableStateOf(false) }
  val selection = remember { mutableStateListOf<Long>() }
  val onExitSelectionMode = {
    inSelectMode = false
    selection.clear()
  }

  var isSearching by rememberSaveable { mutableStateOf(false) }
  var showOverflowMenu by remember { mutableStateOf(false) }
  var query by
    rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearching) {
    if (isSearching) focusRequester.requestFocus()
  }
  if (isSearching) {
    BackHandler {
      isSearching = false
      query = TextFieldValue()
    }
  } else if (inSelectMode) {
    BackHandler(onBack = onExitSelectionMode)
  }

  val historySource by viewModel.historySource.collectAsStateWithLifecycle()
  val historyPage by viewModel.historyPage.collectAsStateWithLifecycle()
  val timelineByDate by viewModel.timelineByDate.collectAsStateWithLifecycle()
  val rawEvents by viewModel.rawEvents.collectAsStateWithLifecycle()

  var category by rememberSaveable { mutableStateOf(RecentsCategory.ALL) }
  var subFilter by rememberSaveable { mutableStateOf(RecentsSubFilter.ALL) }
  val expandedKeys = remember { mutableStateMapOf<String, Boolean>() }
  var detailsSheetEpisode by remember { mutableStateOf<EpisodeProgress?>(null) }

  val innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
  val isLoggedIn = remember(innerTubeCookie) { "SAPISID" in parseCookieString(innerTubeCookie) }

  val dateFormatter = remember {
    DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())
  }

  fun dateAgoToString(dateAgo: DateAgo): String =
    when (dateAgo) {
      DateAgo.Today -> context.getString(R.string.today)
      DateAgo.Yesterday -> context.getString(R.string.yesterday)
      DateAgo.ThisWeek -> context.getString(R.string.this_week)
      DateAgo.LastWeek -> context.getString(R.string.last_week)
      is DateAgo.Other -> dateAgo.date.format(dateFormatter)
    }

  // Debounce search text so filtering only runs on trimmed text after typing pauses
  val rawQueryText = query.text.trim()
  var debouncedQuery by remember { mutableStateOf(rawQueryText) }
  LaunchedEffect(rawQueryText) {
    if (rawQueryText.isEmpty()) {
      debouncedQuery = ""
    } else {
      kotlinx.coroutines.delay(150L)
      debouncedQuery = rawQueryText
    }
  }

  // Apply category, sub-filter (Saved/Played), and search query reactively
  val filteredTimeline =
    remember(timelineByDate, category, subFilter, debouncedQuery) {
      val q = debouncedQuery
      timelineByDate
        .mapValues { (_, entries) ->
          entries.filter { entry ->
            val matchesCategory =
              when (category) {
                RecentsCategory.ALL -> true
                RecentsCategory.MUSIC -> !entry.isPodcast
                RecentsCategory.PODCASTS -> entry.isPodcast
              }
            val matchesSubFilter =
              when (subFilter) {
                RecentsSubFilter.ALL -> true
                RecentsSubFilter.SAVED -> entry.isSaved
                RecentsSubFilter.PLAYED -> !entry.isSaved
              }
            val matchesQuery =
              if (q.isEmpty()) true
              else matchesSearchQuery(entry, q)
            matchesCategory && matchesSubFilter && matchesQuery
          }
        }
        .filterValues { it.isNotEmpty() }
    }

  val filteredRemoteContent =
    remember(historyPage, debouncedQuery) {
      val q = debouncedQuery
      if (q.isEmpty()) {
        historyPage?.sections
      } else {
        historyPage
          ?.sections
          ?.map { section ->
            section.copy(
              songs =
                section.songs.filter { song ->
                  song.title.contains(q, ignoreCase = true) ||
                    song.artists.any { it.name.contains(q, ignoreCase = true) }
                },
            )
          }
          ?.filter { it.songs.isNotEmpty() }
      }
    }

  val remoteSectionKeysByTitle =
    remember(filteredRemoteContent) {
      filteredRemoteContent.orEmpty().associate { section ->
        val seen = HashMap<String, Int>(section.songs.size)
        section.title to
          section.songs.map { song ->
            val base = "remote_${section.title}_${song.id}"
            val occ = seen.getOrDefault(base, 0)
            seen[base] = occ + 1
            if (occ == 0) base else "$base#$occ"
          }
      }
    }

  LaunchedEffect(rawEvents) {
    selection.fastForEachReversed { eventId ->
      if (rawEvents.find { it.event.id == eventId } == null) {
        selection.remove(eventId)
      }
    }
  }

  val lazyListState = rememberLazyListState()
  val bgColor = MaterialTheme.colorScheme.background

  Column(
    modifier =
      Modifier.fillMaxSize()
        .background(bgColor)
        .statusBarsPadding(),
  ) {
    // Spotify centered header: [←]   Recents   [🔍] [⋮]
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(56.dp)
          .padding(horizontal = 4.dp),
    ) {
      if (inSelectMode) {
        IconButton(
          onClick = onExitSelectionMode,
          modifier = Modifier.align(Alignment.CenterStart),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Cancel selection",
            tint = Color.White,
          )
        }
        Text(
          text = pluralStringResource(R.plurals.n_selected, selection.size, selection.size),
          color = Color.White,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.align(Alignment.Center),
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.align(Alignment.CenterEnd),
        ) {
          Checkbox(
            checked = selection.size == rawEvents.size && rawEvents.isNotEmpty(),
            onCheckedChange = {
              selection.clear()
              if (it) selection.addAll(rawEvents.map { e -> e.event.id })
            },
          )
          IconButton(
            enabled = selection.isNotEmpty(),
            onClick = {
              menuState.show {
                SelectionMediaMetadataMenu(
                  songSelection =
                    selection.mapNotNull { eventId ->
                      rawEvents.find { it.event.id == eventId }?.song?.toMediaItem()?.metadata
                    },
                  onDismiss = menuState::dismiss,
                  clearAction = onExitSelectionMode,
                  currentItems = emptyList(),
                )
              }
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreVert,
              contentDescription = "Actions",
              tint = Color.White,
            )
          }
        }
      } else if (isSearching) {
        IconButton(
          onClick = {
            isSearching = false
            query = TextFieldValue()
          },
          modifier = Modifier.align(Alignment.CenterStart),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = Color.White,
          )
        }
        TextField(
          value = query,
          onValueChange = { query = it },
          placeholder = {
            Text(
              text = "Search recents",
              color = SpotifyMutedText,
              fontSize = 16.sp,
            )
          },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          colors =
            TextFieldDefaults.colors(
              focusedContainerColor = Color.Transparent,
              unfocusedContainerColor = Color.Transparent,
              focusedIndicatorColor = Color.Transparent,
              unfocusedIndicatorColor = Color.Transparent,
              cursorColor = SpotifyGreen,
            ),
          modifier =
            Modifier.fillMaxWidth()
              .padding(start = 48.dp, end = 48.dp)
              .align(Alignment.Center)
              .focusRequester(focusRequester),
        )
        if (query.text.isNotEmpty()) {
          IconButton(
            onClick = { query = TextFieldValue() },
            modifier = Modifier.align(Alignment.CenterEnd),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.clear_search),
              tint = Color.White,
            )
          }
        }
      } else {
        IconButton(
          onClick = { navController.navigateUp() },
          modifier = Modifier.align(Alignment.CenterStart),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = Color.White,
          )
        }
        Text(
          text = if (historySource == HistorySource.REMOTE) "YT Music History" else "Recents",
          color = Color.White,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.align(Alignment.Center),
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.align(Alignment.CenterEnd),
        ) {
          IconButton(onClick = { isSearching = true }) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = "Search",
              tint = Color.White,
              modifier = Modifier.size(22.dp),
            )
          }
          Box {
            IconButton(onClick = { showOverflowMenu = true }) {
              Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "More options",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
              )
            }
            DropdownMenu(
              expanded = showOverflowMenu,
              onDismissRequest = { showOverflowMenu = false },
              containerColor = echo.music.iad1tya.ui.theme.CadenceTokens.surfaceElevated,
            ) {
              if (historySource == HistorySource.REMOTE) {
                DropdownMenuItem(
                  text = { Text("Device Recents", color = Color.White) },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.History,
                      contentDescription = null,
                      tint = Color.White,
                    )
                  },
                  onClick = {
                    showOverflowMenu = false
                    viewModel.historySource.value = HistorySource.LOCAL
                  },
                )
              } else if (isLoggedIn) {
                DropdownMenuItem(
                  text = { Text("YT Music History", color = Color.White) },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.History,
                      contentDescription = null,
                      tint = Color.White,
                    )
                  },
                  onClick = {
                    showOverflowMenu = false
                    viewModel.historySource.value = HistorySource.REMOTE
                    viewModel.fetchRemoteHistory()
                  },
                )
              }
              if (category != RecentsCategory.ALL || subFilter != RecentsSubFilter.ALL) {
                DropdownMenuItem(
                  text = { Text("Reset filters", color = Color.White) },
                  leadingIcon = {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = null,
                      tint = Color.White,
                    )
                  },
                  onClick = {
                    showOverflowMenu = false
                    category = RecentsCategory.ALL
                    subFilter = RecentsSubFilter.ALL
                  },
                )
              }
            }
          }
        }
      }
    }

    // Exact Spotify animated split-pill filter strip (hidden when viewing YT Music Remote)
    if (historySource == HistorySource.LOCAL) {
      SpotifyRecentsSplitPillBar(
        category = category,
        subFilter = subFilter,
        onSelectCategory = { next ->
          if (category == next) {
            category = RecentsCategory.ALL
            subFilter = RecentsSubFilter.ALL
          } else {
            category = next
            subFilter = RecentsSubFilter.ALL
          }
        },
        onSelectSubFilter = { next ->
          subFilter = if (subFilter == next) RecentsSubFilter.ALL else next
        },
        onClearSubFilter = { subFilter = RecentsSubFilter.ALL },
        onResetAll = {
          category = RecentsCategory.ALL
          subFilter = RecentsSubFilter.ALL
        },
      )
    }

    LazyColumn(
      state = lazyListState,
      contentPadding =
        PaddingValues(
          start =
            LocalPlayerAwareWindowInsets.current
              .only(WindowInsetsSides.Start)
              .asPaddingValues()
              .calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
          end =
            LocalPlayerAwareWindowInsets.current
              .only(WindowInsetsSides.End)
              .asPaddingValues()
              .calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
          bottom =
            LocalPlayerAwareWindowInsets.current
              .only(WindowInsetsSides.Bottom)
              .asPaddingValues()
              .calculateBottomPadding() + 28.dp,
        ),
      modifier = Modifier.fillMaxSize(),
    ) {
      if (historySource == HistorySource.REMOTE && isLoggedIn) {
        val sections = filteredRemoteContent.orEmpty()
        if (sections.isEmpty()) {
          item(key = "empty_remote") {
            RecentsEmptyState(
              title = "No YT Music history yet",
              subtitle = "Tracks played on YouTube Music will appear here.",
            )
          }
        } else {
          sections.forEach { section ->
            stickyHeader(key = "remote_header_${section.title}", contentType = "date_header") {
              RecentsDateHeader(title = section.title, bgColor = bgColor)
            }
            val remoteSectionKeys = remoteSectionKeysByTitle[section.title].orEmpty()
            itemsIndexed(
              items = section.songs,
              key = { index, song -> remoteSectionKeys.getOrElse(index) { "remote_${section.title}_${song.id}#$index" } },
              contentType = { _, _ -> "remote_song" },
            ) { _, song ->
              val isActive = song.id == mediaMetadata?.id
              val remoteThumb = rememberThumbRequest(song.thumbnail, 48.dp)
              val remoteArtistText =
                remember(song.id, song.artists) { song.artists.joinToString(", ") { it.name } }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .combinedClickable(
                      onClick = {
                        if (isActive) playerConnection.togglePlayPause()
                        else playerConnection.playQueue(YouTubeQueue.radio(song.toMediaMetadata()))
                      },
                      onLongClick = {
                        menuState.show {
                          YouTubeSongMenu(
                            song = song,
                            navController = navController,
                            onDismiss = menuState::dismiss,
                            onHistoryRemoved = { viewModel.fetchRemoteHistory() },
                          )
                        }
                      },
                    )
                    .padding(start = 16.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
              ) {
                AsyncImage(
                  model = remoteThumb,
                  contentDescription = song.title,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(48.dp)
                      .clip(RoundedCornerShape(4.dp))
                      .background(Color(0xFF1F1F1F)),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = song.title,
                    color = if (isActive) SpotifyGreen else Color.White,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Spacer(Modifier.height(2.dp))
                  Text(
                    text = remoteArtistText,
                    color = SpotifyMutedText,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = {
                    menuState.show {
                      YouTubeSongMenu(
                        song = song,
                        navController = navController,
                        onDismiss = menuState::dismiss,
                        onHistoryRemoved = { viewModel.fetchRemoteHistory() },
                      )
                    }
                  },
                ) {
                  Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.more_options),
                    tint = SpotifyMutedText,
                  )
                }
              }
            }
          }
        }
      } else {
        if (filteredTimeline.isEmpty()) {
          item(key = "empty_local") {
            val (emptyTitle, emptySub) =
              when {
                query.text.isNotEmpty() ->
                  "No matching recents" to "Try searching a different title, artist, or show."
                category == RecentsCategory.PODCASTS && subFilter == RecentsSubFilter.SAVED ->
                  "No saved podcasts yet" to "Save an episode or follow a show to see it here."
                category == RecentsCategory.PODCASTS ->
                  "No podcast activity yet" to "Episodes you play or save will show up here by day."
                subFilter == RecentsSubFilter.SAVED ->
                  "Nothing saved yet" to "Liked songs, playlists, albums, and artists appear here."
                else ->
                  "No recent activity yet" to "Everything you play and save will show up here by day."
              }
            RecentsEmptyState(title = emptyTitle, subtitle = emptySub)
          }
        } else {
          filteredTimeline.forEach { (dateAgo, entries) ->
            val dateLabel = dateAgoToString(dateAgo)
            stickyHeader(key = "date_header_$dateLabel", contentType = "date_header") {
              RecentsDateHeader(title = dateLabel, bgColor = bgColor)
            }

            entries.forEach { entry ->
              renderRecentsEntry(
                entry = entry,
                dateLabel = dateLabel,
                expandedKeys = expandedKeys,
                selection = selection,
                inSelectMode = inSelectMode,
                onEnterSelectMode = { eventId ->
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  inSelectMode = true
                  selection.add(eventId)
                },
                activeSongId = mediaMetadata?.id,
                navController = navController,
                playerConnection = playerConnection,
                menuState = menuState,
                onPodcastEpisodeClick = { detailsSheetEpisode = it },
              )
            }
          }
        }
      }
    }
  }

  detailsSheetEpisode?.let { ep ->
    val showName = ep.show?.takeIf { it.isNotBlank() }
    val epSong =
      SongItem(
        id = ep.id,
        title = ep.title,
        artists = listOfNotNull(showName?.let { Artist(name = it, id = ep.showBrowseId) }),
        duration = if (ep.durationMs > 0L) (ep.durationMs / 1000L).toInt() else null,
        thumbnail = ep.thumbnailUrl.orEmpty(),
        musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
      )
    echo.music.iad1tya.ui.screens.podcast.PodcastEpisodeDetailsSheet(
      episode = epSong,
      navController = navController,
      showTitle = showName,
      showBrowseId = ep.showBrowseId,
      onDismiss = { detailsSheetEpisode = null },
    )
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.renderRecentsEntry(
  entry: RecentsEntry,
  dateLabel: String,
  expandedKeys: MutableMap<String, Boolean>,
  selection: MutableList<Long>,
  inSelectMode: Boolean,
  onEnterSelectMode: (Long) -> Unit,
  activeSongId: String?,
  navController: NavController,
  playerConnection: echo.music.iad1tya.playback.PlayerConnection,
  menuState: echo.music.iad1tya.ui.component.MenuState,
  onPodcastEpisodeClick: (EpisodeProgress) -> Unit,
) {
  when (entry) {
    is RecentsEntry.PlayedContextGroup ->
      renderPlayedContextGroup(
        entry = entry,
        expandedKeys = expandedKeys,
        selection = selection,
        inSelectMode = inSelectMode,
        onEnterSelectMode = onEnterSelectMode,
        activeSongId = activeSongId,
        navController = navController,
        playerConnection = playerConnection,
        menuState = menuState,
      )
    is RecentsEntry.UnnamedSongsGroup ->
      renderUnnamedSongsGroup(
        entry = entry,
        dateLabel = dateLabel,
        expandedKeys = expandedKeys,
        selection = selection,
        inSelectMode = inSelectMode,
        onEnterSelectMode = onEnterSelectMode,
        activeSongId = activeSongId,
        navController = navController,
        playerConnection = playerConnection,
        menuState = menuState,
      )
    is RecentsEntry.SavedLikedSongsGroup ->
      renderSavedLikedSongsGroup(
        entry = entry,
        expandedKeys = expandedKeys,
        activeSongId = activeSongId,
        navController = navController,
        playerConnection = playerConnection,
        menuState = menuState,
      )
    is RecentsEntry.SavedCollectionItem ->
      item(key = entry.key, contentType = "saved_collection") {
        RecentsSavedCollectionRow(
          entry = entry,
          onClick = { navController.navigate(entry.route) },
        )
      }
    is RecentsEntry.PodcastEpisodePlayedItem ->
      renderPodcastEpisodePlayedItem(
        entry = entry,
        navController = navController,
        onEpisodeClick = onPodcastEpisodeClick,
      )
    is RecentsEntry.SavedYourEpisodesGroup ->
      renderSavedYourEpisodesGroup(
        entry = entry,
        expandedKeys = expandedKeys,
        navController = navController,
        playerConnection = playerConnection,
      )
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.renderPlayedContextGroup(
  entry: RecentsEntry.PlayedContextGroup,
  expandedKeys: MutableMap<String, Boolean>,
  selection: MutableList<Long>,
  inSelectMode: Boolean,
  onEnterSelectMode: (Long) -> Unit,
  activeSongId: String?,
  navController: NavController,
  playerConnection: echo.music.iad1tya.playback.PlayerConnection,
  menuState: echo.music.iad1tya.ui.component.MenuState,
) {
  val isExpanded = expandedKeys[entry.key] == true
  item(key = entry.key, contentType = "played_context") {
    RecentsPlayedContextRow(
      entry = entry,
      isExpanded = isExpanded,
      onBodyClick = {
        val dest = entry.route
        if (!dest.isNullOrBlank()) navController.navigate(dest)
        else expandedKeys[entry.key] = !isExpanded
      },
      onToggleExpand = { expandedKeys[entry.key] = !isExpanded },
    )
  }
  if (!isExpanded) return
  itemsIndexed(
    items = entry.events,
    key = { _, ev -> "${entry.key}_ev_${ev.event.id}" },
    contentType = { _, _ -> "track_child" },
  ) { startIdx, event ->
    val isActive = event.song.id == activeSongId
    val isSelected = event.event.id in selection
    Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp).animateItem()) {
      RecentsTrackRow(
        event = event,
        isActive = isActive,
        inSelectMode = inSelectMode,
        isSelected = isSelected,
        onClick = {
          if (inSelectMode) {
            if (isSelected) selection.remove(event.event.id) else selection.add(event.event.id)
          } else if (isActive) {
            playerConnection.togglePlayPause()
          } else {
            playerConnection.playQueue(
              ListQueue(
                title = entry.title,
                items = entry.events.map { it.song.toMediaItem() },
                startIndex = startIdx,
                playbackContext =
                  PlaybackContext(
                    type = entry.contextType,
                    id = entry.contextId,
                    title = entry.title,
                    thumbnailUrl = entry.thumbnailUrl,
                  ),
              ),
            )
          }
        },
        onLongClick = { if (!inSelectMode) onEnterSelectMode(event.event.id) },
        onMenuClick = {
          menuState.show {
            SongMenu(
              originalSong = event.song,
              event = event.event,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        },
      )
    }
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.renderUnnamedSongsGroup(
  entry: RecentsEntry.UnnamedSongsGroup,
  dateLabel: String,
  expandedKeys: MutableMap<String, Boolean>,
  selection: MutableList<Long>,
  inSelectMode: Boolean,
  onEnterSelectMode: (Long) -> Unit,
  activeSongId: String?,
  navController: NavController,
  playerConnection: echo.music.iad1tya.playback.PlayerConnection,
  menuState: echo.music.iad1tya.ui.component.MenuState,
) {
  val isExpanded = expandedKeys[entry.key] == true
  item(key = entry.key, contentType = "unnamed_group") {
    RecentsUnnamedGroupRow(
      events = entry.events,
      isExpanded = isExpanded,
      onToggleExpand = { expandedKeys[entry.key] = !isExpanded },
    )
  }
  if (!isExpanded) return
  itemsIndexed(
    items = entry.events,
    key = { _, ev -> "${entry.key}_ev_${ev.event.id}" },
    contentType = { _, _ -> "track_child" },
  ) { startIdx, event ->
    val isActive = event.song.id == activeSongId
    val isSelected = event.event.id in selection
    Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp).animateItem()) {
      RecentsTrackRow(
        event = event,
        isActive = isActive,
        inSelectMode = inSelectMode,
        isSelected = isSelected,
        onClick = {
          if (inSelectMode) {
            if (isSelected) selection.remove(event.event.id) else selection.add(event.event.id)
          } else if (isActive) {
            playerConnection.togglePlayPause()
          } else {
            playerConnection.playQueue(
              ListQueue(
                title = dateLabel,
                items = entry.events.map { it.song.toMediaItem() },
                startIndex = startIdx,
              ),
            )
          }
        },
        onLongClick = { if (!inSelectMode) onEnterSelectMode(event.event.id) },
        onMenuClick = {
          menuState.show {
            SongMenu(
              originalSong = event.song,
              event = event.event,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        },
      )
    }
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.renderSavedLikedSongsGroup(
  entry: RecentsEntry.SavedLikedSongsGroup,
  expandedKeys: MutableMap<String, Boolean>,
  activeSongId: String?,
  navController: NavController,
  playerConnection: echo.music.iad1tya.playback.PlayerConnection,
  menuState: echo.music.iad1tya.ui.component.MenuState,
) {
  val isExpanded = expandedKeys[entry.key] == true
  item(key = entry.key, contentType = "liked_added") {
    RecentsLikedAddedRow(
      songs = entry.songs,
      isExpanded = isExpanded,
      onBodyClick = { navController.navigate("auto_playlist/liked") },
      onToggleExpand = { expandedKeys[entry.key] = !isExpanded },
    )
  }
  if (!isExpanded) return
  itemsIndexed(
    items = entry.songs,
    key = { _, s -> "${entry.key}_song_${s.id}" },
    contentType = { _, _ -> "song_child" },
  ) { startIdx, song ->
    val isActive = song.id == activeSongId
    Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp).animateItem()) {
      RecentsSongSimpleRow(
        song = song,
        isActive = isActive,
        onClick = {
          if (isActive) {
            playerConnection.togglePlayPause()
          } else {
            playerConnection.playQueue(
              ListQueue(
                title = "Liked Songs",
                sourceKey = "auto-playlist:liked",
                items = entry.songs.map { it.toMediaItem() },
                startIndex = startIdx,
                playbackContext =
                  PlaybackContext(
                    type = PlaybackContext.TYPE_LIKED_SONGS,
                    id = "liked",
                    title = "Liked Songs",
                    subtitle = "Playlist",
                  ),
              ),
            )
          }
        },
        onMenuClick = {
          menuState.show {
            SongMenu(
              originalSong = song,
              navController = navController,
              onDismiss = menuState::dismiss,
            )
          }
        },
      )
    }
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.renderPodcastEpisodePlayedItem(
  entry: RecentsEntry.PodcastEpisodePlayedItem,
  navController: NavController,
  onEpisodeClick: (EpisodeProgress) -> Unit,
) {
  item(key = entry.key, contentType = "podcast_ep") {
    RecentsPodcastEpisodeRow(
      progress = entry.progress,
      hasShowRoute = !entry.showRoute.isNullOrBlank(),
      onPlayClick = { onEpisodeClick(entry.progress) },
      onOpenShow = { entry.showRoute?.let { navController.navigate(it) } },
    )
  }
}

private fun androidx.compose.foundation.lazy.LazyListScope.renderSavedYourEpisodesGroup(
  entry: RecentsEntry.SavedYourEpisodesGroup,
  expandedKeys: MutableMap<String, Boolean>,
  navController: NavController,
  playerConnection: echo.music.iad1tya.playback.PlayerConnection,
) {
  val isExpanded = expandedKeys[entry.key] == true
  item(key = entry.key, contentType = "your_episodes_added") {
    RecentsYourEpisodesAddedRow(
      episodes = entry.episodes,
      isExpanded = isExpanded,
      onBodyClick = { navController.navigate("your_episodes") },
      onToggleExpand = { expandedKeys[entry.key] = !isExpanded },
    )
  }
  if (!isExpanded) return
  itemsIndexed(
    items = entry.episodes,
    key = { _, rec -> "${entry.key}_ep_${rec.id}" },
    contentType = { _, _ -> "saved_ep_child" },
  ) { _, rec ->
    Box(modifier = Modifier.fillMaxWidth().padding(start = 16.dp).animateItem()) {
      RecentsSavedEpisodeChildRow(
        record = rec,
        onClick = {
          val rawTitle = rec.title
          val cleanTitle =
            if (!rawTitle.isNullOrBlank() && !rawTitle.equals("Saved episode", ignoreCase = true)) {
              rawTitle
            } else {
              rec.showTitle?.takeIf { it.isNotBlank() } ?: "Loading episode…"
            }
          val showName = rec.showTitle?.takeIf { it.isNotBlank() }
          val songItem =
            SongItem(
              id = rec.id,
              title = cleanTitle,
              artists = listOfNotNull(showName?.let { Artist(name = it, id = rec.showBrowseId) }),
              duration = if (rec.durationMs > 0L) (rec.durationMs / 1000L).toInt() else null,
              thumbnail = rec.thumbnailUrl.orEmpty(),
              musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
            )
          playerConnection.playQueue(
            YouTubeQueue(
              WatchEndpoint(videoId = rec.id),
              songItem.toMediaMetadata(),
            ),
          )
        },
      )
    }
  }
}

private enum class PillBarState {
  DEFAULT,
  CATEGORY_OPEN,
  SPLIT_ACTIVE,
}

/**
 * Exact Spotify split-pill filter bar:
 * - DEFAULT:       [Music] [Podcasts]
 * - CATEGORY_OPEN: [✕] [Music (green)] [Saved] [Played]
 * - SPLIT_ACTIVE:  [✕] [Music │ Played] (fused single #1DB954 pill divided cleanly in 2)
 */
@Composable
private fun SpotifyRecentsSplitPillBar(
  category: RecentsCategory,
  subFilter: RecentsSubFilter,
  onSelectCategory: (RecentsCategory) -> Unit,
  onSelectSubFilter: (RecentsSubFilter) -> Unit,
  onClearSubFilter: () -> Unit,
  onResetAll: () -> Unit,
) {
  val barState =
    when {
      category == RecentsCategory.ALL -> PillBarState.DEFAULT
      subFilter == RecentsSubFilter.ALL -> PillBarState.CATEGORY_OPEN
      else -> PillBarState.SPLIT_ACTIVE
    }

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp)
        .animateContentSize(
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = Spring.StiffnessMediumLow,
            ),
        ),
  ) {
    AnimatedContent(
      targetState = Triple(barState, category, subFilter),
      transitionSpec = {
        val enter =
          fadeIn(tween(180)) +
            slideInHorizontally(
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              initialOffsetX = { if (targetState.first == PillBarState.DEFAULT) -it / 6 else it / 8 },
            )
        val exit =
          fadeOut(tween(130)) +
            slideOutHorizontally(
              animationSpec = tween(130),
              targetOffsetX = { if (targetState.first == PillBarState.DEFAULT) it / 8 else -it / 8 },
            )
        enter togetherWith exit
      },
      label = "recentsSplitPills",
    ) { (state, activeCategory, activeSub) ->
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        when (state) {
          PillBarState.DEFAULT -> {
            RecentsPillButton(
              label = "Music",
              selected = false,
              onClick = { onSelectCategory(RecentsCategory.MUSIC) },
            )
            RecentsPillButton(
              label = "Podcasts",
              selected = false,
              onClick = { onSelectCategory(RecentsCategory.PODCASTS) },
            )
          }

          PillBarState.CATEGORY_OPEN -> {
            RecentsCloseCircle(onClick = onResetAll)
            RecentsPillButton(
              label = activeCategory.label,
              selected = true,
              onClick = { onSelectCategory(activeCategory) },
            )
            RecentsPillButton(
              label = "Saved",
              selected = false,
              onClick = { onSelectSubFilter(RecentsSubFilter.SAVED) },
            )
            RecentsPillButton(
              label = "Played",
              selected = false,
              onClick = { onSelectSubFilter(RecentsSubFilter.PLAYED) },
            )
          }

          PillBarState.SPLIT_ACTIVE -> {
            RecentsCloseCircle(onClick = onResetAll)
            // Single fused Spotify green pill cleanly divided in 2 clickable halves
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.height(32.dp)
                  .clip(CircleShape)
                  .background(SpotifyGreen),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.fillMaxHeight()
                    .clickable(onClick = onClearSubFilter)
                    .padding(start = 15.dp, end = 12.dp),
              ) {
                Text(
                  text = activeCategory.label,
                  color = Color.Black,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
              Box(
                modifier =
                  Modifier.width(1.dp)
                    .fillMaxHeight()
                    .background(Color.Black.copy(alpha = 0.25f)),
              )
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.fillMaxHeight()
                    .clickable(onClick = onClearSubFilter)
                    .padding(start = 12.dp, end = 15.dp),
              ) {
                Text(
                  text = activeSub.label,
                  color = Color.Black,
                  fontSize = 13.sp,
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

@Composable
private fun RecentsCloseCircle(onClick: () -> Unit) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(32.dp)
        .clip(CircleShape)
        .background(SpotifyPillDark)
        .clickable(onClick = onClick),
  ) {
    Icon(
      imageVector = Icons.Rounded.Close,
      contentDescription = "Clear filter",
      tint = Color.White,
      modifier = Modifier.size(16.dp),
    )
  }
}

@Composable
private fun RecentsPillButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.height(32.dp)
        .clip(CircleShape)
        .background(if (selected) SpotifyGreen else SpotifyPillDark)
        .clickable(onClick = onClick)
        .padding(horizontal = 15.dp),
  ) {
    Text(
      text = label,
      color = if (selected) Color.Black else Color.White,
      fontSize = 13.sp,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
    )
  }
}

@Composable
private fun RecentsDateHeader(
  title: String,
  bgColor: Color,
) {
  Text(
    text = title,
    color = Color.White,
    fontSize = 20.sp,
    fontWeight = FontWeight.Bold,
    modifier =
      Modifier.fillMaxWidth()
        .background(bgColor)
        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
  )
}

@Composable
private fun RecentsExpandChevronCircle(
  isExpanded: Boolean,
  onClick: () -> Unit,
) {
  val rotation by
    animateFloatAsState(
      targetValue = if (isExpanded) 180f else 0f,
      animationSpec = spring(stiffness = Spring.StiffnessMedium),
      label = "recentsChevron",
    )
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier.size(40.dp)
        .clip(CircleShape)
        .clickable(onClick = onClick),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(26.dp)
          .clip(CircleShape)
          .border(1.dp, SpotifyChevronOutline, CircleShape),
    ) {
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowDown,
        contentDescription = if (isExpanded) "Collapse" else "Expand",
        tint = SpotifyMutedText,
        modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = rotation },
      )
    }
  }
}

@Composable
private fun RecentsPlayedContextRow(
  entry: RecentsEntry.PlayedContextGroup,
  isExpanded: Boolean,
  onBodyClick: () -> Unit,
  onToggleExpand: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.weight(1f)
          .clip(RoundedCornerShape(6.dp))
          .clickable(onClick = onBodyClick),
    ) {
      if (entry.isLikedSongs) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(56.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(LikedGradient),
        ) {
          Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = "Liked Songs",
            tint = Color.White,
            modifier = Modifier.size(24.dp),
          )
        }
      } else {
        AsyncImage(
          model = rememberThumbRequest(entry.thumbnailUrl, 56.dp),
          contentDescription = entry.title,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(56.dp)
              .clip(if (entry.isArtist) CircleShape else RoundedCornerShape(4.dp))
              .background(Color(0xFF1F1F1F)),
        )
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = entry.title,
          color = Color.White,
          fontSize = 16.sp,
          lineHeight = 21.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = entry.subtitle,
          color = SpotifyMutedText,
          fontSize = 13.sp,
          lineHeight = 18.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    RecentsExpandChevronCircle(isExpanded = isExpanded, onClick = onToggleExpand)
  }
}

@Composable
private fun RecentsUnnamedGroupRow(
  events: List<EventWithSong>,
  isExpanded: Boolean,
  onToggleExpand: () -> Unit,
) {
  val coverUrl = events.firstOrNull()?.song?.song?.thumbnailUrl
  val count = events.size
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onToggleExpand)
        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
  ) {
    Box(modifier = Modifier.width(60.dp).height(56.dp)) {
      if (count > 1) {
        Box(
          modifier =
            Modifier.size(48.dp)
              .align(Alignment.CenterEnd)
              .offset(x = (-1).dp)
              .clip(RoundedCornerShape(4.dp))
              .background(Color.White.copy(alpha = 0.14f)),
        )
      }
      AsyncImage(
        model = rememberThumbRequest(coverUrl, 56.dp),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.size(56.dp)
            .align(Alignment.CenterStart)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1F1F1F)),
      )
    }
    Spacer(Modifier.width(10.dp))
    Text(
      text = if (count == 1) "1 song played" else "$count songs played",
      color = Color.White,
      fontSize = 16.sp,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.weight(1f),
    )
    RecentsExpandChevronCircle(isExpanded = isExpanded, onClick = onToggleExpand)
  }
}

@Composable
private fun RecentsLikedAddedRow(
  songs: List<Song>,
  isExpanded: Boolean,
  onBodyClick: () -> Unit,
  onToggleExpand: () -> Unit,
) {
  val latestCover = songs.firstOrNull()?.song?.thumbnailUrl
  val count = songs.size
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.weight(1f)
          .clip(RoundedCornerShape(6.dp))
          .clickable(onClick = onBodyClick),
    ) {
      Box(modifier = Modifier.size(56.dp)) {
        AsyncImage(
          model = rememberThumbRequest(latestCover, 56.dp),
          contentDescription = "Liked Songs",
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(56.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(LikedGradient),
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(20.dp)
              .align(Alignment.BottomStart)
              .offset(x = (-3).dp, y = 3.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(LikedBadgeGradient),
        ) {
          Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(12.dp),
          )
        }
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Liked Songs",
          color = Color.White,
          fontSize = 16.sp,
          lineHeight = 21.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = SpotifyGreen,
            modifier = Modifier.size(14.dp),
          )
          Spacer(Modifier.width(5.dp))
          Text(
            text =
              if (count == 1) "1 song added • Playlist"
              else "$count songs added • Playlist",
            color = SpotifyMutedText,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    RecentsExpandChevronCircle(isExpanded = isExpanded, onClick = onToggleExpand)
  }
}

@Composable
private fun RecentsYourEpisodesAddedRow(
  episodes: List<SavedEpisodeRecord>,
  isExpanded: Boolean,
  onBodyClick: () -> Unit,
  onToggleExpand: () -> Unit,
) {
  val latestCover = episodes.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
  val count = episodes.size
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.weight(1f)
          .clip(RoundedCornerShape(6.dp))
          .clickable(onClick = onBodyClick),
    ) {
      Box(modifier = Modifier.size(56.dp)) {
        if (!latestCover.isNullOrBlank()) {
          AsyncImage(
            model = rememberThumbRequest(latestCover, 56.dp),
            contentDescription = "Your Episodes",
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(56.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF0A4B2E)),
          )
        } else {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.size(56.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(YourEpisodesGreen),
          ) {
            Icon(
              imageVector = Icons.Rounded.Bookmark,
              contentDescription = null,
              tint = Color(0xFF9DF0B8),
              modifier = Modifier.size(26.dp),
            )
          }
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(20.dp)
              .align(Alignment.BottomStart)
              .offset(x = (-3).dp, y = 3.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(YourEpisodesGreen),
        ) {
          Icon(
            imageVector = Icons.Rounded.Bookmark,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(12.dp),
          )
        }
      }
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Your Episodes",
          color = Color.White,
          fontSize = 16.sp,
          lineHeight = 21.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = SpotifyGreen,
            modifier = Modifier.size(14.dp),
          )
          Spacer(Modifier.width(5.dp))
          Text(
            text = if (count == 1) "1 episode added" else "$count episodes added",
            color = SpotifyMutedText,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
    RecentsExpandChevronCircle(isExpanded = isExpanded, onClick = onToggleExpand)
  }
}

@Composable
private fun RecentsSavedCollectionRow(
  entry: RecentsEntry.SavedCollectionItem,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
  ) {
    AsyncImage(
      model = rememberThumbRequest(entry.thumbnailUrl, 56.dp),
      contentDescription = entry.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(56.dp)
          .clip(if (entry.isCircular) CircleShape else RoundedCornerShape(4.dp))
          .background(Color(0xFF1F1F1F)),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = entry.title,
        color = Color.White,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          tint = SpotifyGreen,
          modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
          text = entry.subtitle,
          color = SpotifyMutedText,
          fontSize = 13.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = "Open",
      tint = SpotifyMutedText,
      modifier = Modifier.size(22.dp),
    )
  }
}

@Composable
private fun RecentsPodcastEpisodeRow(
  progress: EpisodeProgress,
  hasShowRoute: Boolean,
  onPlayClick: () -> Unit,
  onOpenShow: () -> Unit,
) {
  val remainingLabel = formatEpisodeRemaining(progress)
  val fraction = progress.fraction ?: 0f
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
  ) {
    Row(
      verticalAlignment = Alignment.Top,
      modifier =
        Modifier.weight(1f)
          .clip(RoundedCornerShape(6.dp))
          .clickable(onClick = onPlayClick),
    ) {
      AsyncImage(
        model = rememberThumbRequest(progress.thumbnailUrl, 56.dp),
        contentDescription = progress.title,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.size(56.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1F1F1F)),
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = progress.title,
          color = Color.White,
          fontSize = 15.sp,
          lineHeight = 20.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text =
            if (!progress.show.isNullOrBlank()) "Episode • ${progress.show}"
            else "Episode",
          color = SpotifyMutedText,
          fontSize = 13.sp,
          lineHeight = 17.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (remainingLabel != null) {
          Spacer(Modifier.height(6.dp))
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = remainingLabel,
              color = SpotifyMutedText,
              fontSize = 12.sp,
            )
            if (fraction > 0f) {
              Spacer(Modifier.width(8.dp))
              Box(
                modifier =
                  Modifier.width(72.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(SpotifyProgressTrack),
              ) {
                Box(
                  modifier =
                    Modifier.fillMaxHeight()
                      .fillMaxWidth(fraction.coerceIn(0.04f, 1f))
                      .clip(CircleShape)
                      .background(SpotifyGreen),
                )
              }
            }
          }
        }
      }
    }
    if (hasShowRoute) {
      IconButton(onClick = onOpenShow) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          contentDescription = "Open podcast show",
          tint = SpotifyMutedText,
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}

@Composable
private fun RecentsSavedEpisodeChildRow(
  record: SavedEpisodeRecord,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(start = 12.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
  ) {
    AsyncImage(
      model = rememberThumbRequest(record.thumbnailUrl, 48.dp),
      contentDescription = record.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(48.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xFF1F1F1F)),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      val displayTitle =
        record.title?.takeIf {
          it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true)
        } ?: record.showTitle?.takeIf { it.isNotBlank() } ?: "Loading episode…"
      Text(
        text = displayTitle,
        color = Color.White,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      record.showTitle?.takeIf { it.isNotBlank() }?.let { show ->
        Spacer(Modifier.height(2.dp))
        Text(
          text = show,
          color = SpotifyMutedText,
          fontSize = 13.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentsTrackRow(
  event: EventWithSong,
  isActive: Boolean,
  inSelectMode: Boolean,
  isSelected: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  onMenuClick: () -> Unit,
) {
  val artistLabel =
    remember(event.song.id, event.song.artists) { event.song.artists.joinToString(", ") { it.name } }
  val thumbReq = rememberThumbRequest(event.song.song.thumbnailUrl, 48.dp)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
  ) {
    AsyncImage(
      model = thumbReq,
      contentDescription = event.song.song.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(48.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xFF1F1F1F)),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = event.song.song.title,
        color = if (isActive) SpotifyGreen else Color.White,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (event.song.song.explicit) {
          ExplicitBadge()
        }
        Text(
          text = artistLabel,
          color = SpotifyMutedText,
          fontSize = 13.sp,
          lineHeight = 18.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    if (inSelectMode) {
      Checkbox(checked = isSelected, onCheckedChange = { onClick() })
    } else {
      IconButton(onClick = onMenuClick) {
        Icon(
          imageVector = Icons.Rounded.MoreVert,
          contentDescription = stringResource(R.string.more_options),
          tint = SpotifyMutedText,
        )
      }
    }
  }
}

@Composable
private fun RecentsSongSimpleRow(
  song: Song,
  isActive: Boolean,
  onClick: () -> Unit,
  onMenuClick: () -> Unit,
) {
  val artistLabel =
    remember(song.id, song.artists) { song.artists.joinToString(", ") { it.name } }
  val thumbReq = rememberThumbRequest(song.song.thumbnailUrl, 48.dp)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
  ) {
    AsyncImage(
      model = thumbReq,
      contentDescription = song.song.title,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(48.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(Color(0xFF1F1F1F)),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = song.song.title,
        color = if (isActive) SpotifyGreen else Color.White,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (song.song.explicit) {
          ExplicitBadge()
        }
        Text(
          text = artistLabel,
          color = SpotifyMutedText,
          fontSize = 13.sp,
          lineHeight = 18.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    IconButton(onClick = onMenuClick) {
      Icon(
        imageVector = Icons.Rounded.MoreVert,
        contentDescription = stringResource(R.string.more_options),
        tint = SpotifyMutedText,
      )
    }
  }
}

@Composable
private fun ExplicitBadge() {
  Box(modifier = Modifier.padding(end = 5.dp)) {
    echo.music.iad1tya.ui.component.Icon.Explicit(
      tint = SpotifyMutedText,
      trailingSpacing = 0.dp,
    )
  }
}

@Composable
private fun RecentsEmptyState(
  title: String,
  subtitle: String,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 64.dp),
  ) {
    Text(
      text = title,
      color = Color.White,
      fontSize = 17.sp,
      fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = subtitle,
      color = SpotifyMutedText,
      fontSize = 14.sp,
    )
  }
}

private fun formatEpisodeRemaining(progress: EpisodeProgress): String? {
  if (progress.finished) return "Played"
  val remainingMs = progress.remainingMs ?: return null
  if (remainingMs <= 0L) return "Played"
  val totalMinutes = remainingMs / 60_000L
  return when {
    totalMinutes < 1L -> "<1min left"
    totalMinutes < 60L -> "${totalMinutes}min left"
    else -> {
      val hrs = totalMinutes / 60L
      val mins = totalMinutes % 60L
      if (mins == 0L) "${hrs}h left" else "${hrs}h ${mins}m left"
    }
  }
}

private fun matchesSearchQuery(entry: RecentsEntry, query: String): Boolean {
  return when (entry) {
    is RecentsEntry.PlayedContextGroup ->
      entry.title.contains(query, ignoreCase = true) ||
        entry.subtitle.contains(query, ignoreCase = true) ||
        entry.events.any {
          it.song.song.title.contains(query, ignoreCase = true) ||
            it.song.artists.any { a -> a.name.contains(query, ignoreCase = true) }
        }
    is RecentsEntry.UnnamedSongsGroup ->
      entry.events.any {
        it.song.song.title.contains(query, ignoreCase = true) ||
          it.song.artists.any { a -> a.name.contains(query, ignoreCase = true) }
      }
    is RecentsEntry.SavedLikedSongsGroup ->
      "liked songs".contains(query, ignoreCase = true) ||
        entry.songs.any {
          it.song.title.contains(query, ignoreCase = true) ||
            it.artists.any { a -> a.name.contains(query, ignoreCase = true) }
        }
    is RecentsEntry.SavedCollectionItem ->
      entry.title.contains(query, ignoreCase = true) ||
        entry.subtitle.contains(query, ignoreCase = true)
    is RecentsEntry.PodcastEpisodePlayedItem ->
      entry.progress.title.contains(query, ignoreCase = true) ||
        entry.progress.show?.contains(query, ignoreCase = true) == true
    is RecentsEntry.SavedYourEpisodesGroup ->
      "your episodes".contains(query, ignoreCase = true) ||
        entry.episodes.any {
          it.title?.contains(query, ignoreCase = true) == true ||
            it.showTitle?.contains(query, ignoreCase = true) == true
        }
  }
}
