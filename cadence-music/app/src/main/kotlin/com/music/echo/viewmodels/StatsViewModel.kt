package echo.music.iad1tya.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.statToPeriod
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.EventWithSong
import echo.music.iad1tya.db.entities.SongWithStats
import echo.music.iad1tya.ui.screens.OptionStats
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.reportException
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StatsContentMode(val label: String) {
  MUSIC("Music"),
  PODCASTS("Podcasts"),
}

enum class StatsTimeFilter(val label: String, val heading: String, val comparisonLabel: String) {
  WEEK("Week", "This week", "last week"),
  MONTH("Month", "This month", "last month"),
  QUARTER("3 months", "Last 3 months", "prev 3 months"),
  ALL("All time", "All time", ""),
}

sealed interface StatsRankTrend {
  data class Up(val positions: Int) : StatsRankTrend
  data class Down(val positions: Int) : StatsRankTrend
  data object Same : StatsRankTrend
  data object New : StatsRankTrend
}

data class PastArtistSummary(
  val id: String,
  val name: String,
  val thumbnailUrl: String?,
  val playCount: Int,
  val timeListenedMs: Long,
)

data class PastPeriodSummary(
  val id: String,
  val label: String,
  val fromMs: Long,
  val toMs: Long,
  val totalPlayTimeMs: Long,
  val totalPlays: Int,
  val deltaVsPreviousMs: Long?,
  val deltaVsPreviousPlays: Int?,
  val topSong: SongWithStats?,
  val topSongs: List<SongWithStats>,
  val topArtists: List<PastArtistSummary>,
)

data class PeriodWindow(
  val fromMs: Long,
  val toMs: Long,
  val prevFromMs: Long?,
  val prevToMs: Long?,
  val subtitle: String,
)

private fun computeWindow(filter: StatsTimeFilter): PeriodWindow {
  val zone = ZoneId.systemDefault()
  val now = LocalDateTime.now()
  val nowMs = now.atZone(zone).toInstant().toEpochMilli()
  val today = now.toLocalDate()
  val dayFmt = DateTimeFormatter.ofPattern("d MMM")
  val enDash = "\u2013"
  return when (filter) {
    StatsTimeFilter.WEEK -> {
      val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
      val sunday = monday.plusDays(6)
      val prevMonday = monday.minusWeeks(1)
      val sub =
        if (monday.month == sunday.month) "${monday.dayOfMonth}$enDash${sunday.format(dayFmt)}"
        else "${monday.format(dayFmt)} $enDash ${sunday.format(dayFmt)}"
      PeriodWindow(
        fromMs = monday.atStartOfDay(zone).toInstant().toEpochMilli(),
        toMs = nowMs,
        prevFromMs = prevMonday.atStartOfDay(zone).toInstant().toEpochMilli(),
        prevToMs = monday.atStartOfDay(zone).toInstant().toEpochMilli() - 1L,
        subtitle = sub,
      )
    }
    StatsTimeFilter.MONTH -> {
      val firstOfMonth = today.withDayOfMonth(1)
      val prevFirst = firstOfMonth.minusMonths(1)
      PeriodWindow(
        fromMs = firstOfMonth.atStartOfDay(zone).toInstant().toEpochMilli(),
        toMs = nowMs,
        prevFromMs = prevFirst.atStartOfDay(zone).toInstant().toEpochMilli(),
        prevToMs = firstOfMonth.atStartOfDay(zone).toInstant().toEpochMilli() - 1L,
        subtitle = today.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
      )
    }
    StatsTimeFilter.QUARTER -> {
      val start = now.minusDays(90)
      val prevStart = start.minusDays(90)
      PeriodWindow(
        fromMs = start.atZone(zone).toInstant().toEpochMilli(),
        toMs = nowMs,
        prevFromMs = prevStart.atZone(zone).toInstant().toEpochMilli(),
        prevToMs = start.atZone(zone).toInstant().toEpochMilli() - 1L,
        subtitle = "${start.toLocalDate().format(dayFmt)} $enDash ${today.format(dayFmt)}",
      )
    }
    StatsTimeFilter.ALL ->
      PeriodWindow(
        fromMs = 0L,
        toMs = nowMs,
        prevFromMs = null,
        prevToMs = null,
        subtitle = "All listening history",
      )
  }
}

private fun formatWeekRange(monday: LocalDate): String {
  val sunday = monday.plusDays(6)
  val dayFmt = DateTimeFormatter.ofPattern("d MMM")
  val yearNow = LocalDate.now().year
  val enDash = "\u2013"
  return when {
    monday.year != yearNow -> "${monday.format(dayFmt)} $enDash ${sunday.format(dayFmt)} ${sunday.year}"
    monday.month == sunday.month -> "${monday.dayOfMonth}$enDash${sunday.format(dayFmt)}"
    else -> "${monday.format(dayFmt)} $enDash ${sunday.format(dayFmt)}"
  }
}

private fun buildBucketSummary(
  id: String,
  label: String,
  fromMs: Long,
  toMs: Long,
  events: List<EventWithSong>,
  prevTotalMs: Long?,
  prevTotalPlays: Int?,
  sortByTimeListened: Boolean,
): PastPeriodSummary {
  val inputs = events.map(StatsAggregation::toInput)
  val totalPlayTimeMs = events.sumOf { it.event.playTime }
  val topSongs =
    StatsAggregation.aggregateTopSongs(
      inputs,
      limit = StatsAggregation.TOP_LIMIT,
      sortByTimeListened = sortByTimeListened,
    )
  val topArtists =
    StatsAggregation.aggregateTopArtists(
      inputs,
      limit = StatsAggregation.TOP_LIMIT,
      sortByTimeListened = sortByTimeListened,
    )

  return PastPeriodSummary(
    id = id,
    label = label,
    fromMs = fromMs,
    toMs = toMs,
    totalPlayTimeMs = totalPlayTimeMs,
    totalPlays = events.size,
    deltaVsPreviousMs = prevTotalMs?.let { totalPlayTimeMs - it },
    deltaVsPreviousPlays = prevTotalPlays?.let { events.size - it },
    topSong = topSongs.firstOrNull(),
    topSongs = topSongs,
    topArtists = topArtists,
  )
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  val database: MusicDatabase,
) : ViewModel() {
  val selectedOption = MutableStateFlow(OptionStats.WEEKS)
  val indexChips = MutableStateFlow(0)
  val selectedFilter = MutableStateFlow(StatsTimeFilter.WEEK)
  val contentMode = MutableStateFlow(StatsContentMode.MUSIC)
  private var didAutoSelectFilter = false

  /** Tracks whether Room has emitted its first snapshot so EmptyPlaceholder never flashes. */
  private val _hasLoaded = MutableStateFlow(false)
  val hasLoaded: StateFlow<Boolean> = _hasLoaded

  /** Single shared subscription to the event table so all stats pipelines avoid 5x redundant scans. */
  private val allEventsFlow: StateFlow<List<EventWithSong>> =
    database
      .events()
      .onEach { _hasLoaded.value = true }
      .flowOn(Dispatchers.IO)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  /** Single weekly bucket grouping shared by artistStreaks, songStreaks, and pastWeeklySummaries. */
  private val weeklyEventsFlow: StateFlow<Map<LocalDate, List<EventWithSong>>> =
    allEventsFlow
      .map { allEvents ->
        allEvents.groupBy {
          it.event.timestamp.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val hasDataByFilter: StateFlow<Map<StatsTimeFilter, Boolean>> =
    allEventsFlow
      .map { allEvents ->
        val zone = ZoneId.systemDefault()
        val timestamps = allEvents.map { it.event.timestamp.atZone(zone).toInstant().toEpochMilli() }
        StatsTimeFilter.entries.associateWith { filter ->
          val w = computeWindow(filter)
          timestamps.any { it in w.fromMs..w.toMs }
        }
      }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(
        viewModelScope,
        SharingStarted.Lazily,
        StatsTimeFilter.entries.associateWith { true },
      )

  val artistStreaks: StateFlow<Map<String, Int>> =
    weeklyEventsFlow
      .map { grouped ->
        val currentMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val streaks = mutableMapOf<String, Int>()
        val topPerWeek = mutableMapOf<LocalDate, Set<String>>()
        for (offset in 0..24) {
          val monday = currentMonday.minusWeeks(offset.toLong())
          val weekEvents = grouped[monday] ?: continue
          val totals = mutableMapOf<String, Long>()
          for (e in weekEvents) {
            val pt = e.event.playTime
            for (artist in e.song.artists) {
              totals[artist.id] = (totals[artist.id] ?: 0L) + pt
            }
          }
          topPerWeek[monday] =
            totals.entries.sortedByDescending { it.value }.take(10).mapTo(HashSet()) { it.key }
        }
        val currentTop = topPerWeek[currentMonday].orEmpty()
        currentTop.forEach { artistId ->
          var count = 0
          for (offset in 0..24) {
            val monday = currentMonday.minusWeeks(offset.toLong())
            if (topPerWeek[monday]?.contains(artistId) == true) count++ else break
          }
          if (count >= 2) streaks[artistId] = count
        }
        streaks.toMap()
      }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val songStreaks: StateFlow<Map<String, Int>> =
    weeklyEventsFlow
      .map { grouped ->
        val currentMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val streaks = mutableMapOf<String, Int>()
        val topPerWeek = mutableMapOf<LocalDate, Set<String>>()
        for (offset in 0..24) {
          val monday = currentMonday.minusWeeks(offset.toLong())
          val weekEvents = grouped[monday] ?: continue
          val totals = mutableMapOf<String, Long>()
          for (e in weekEvents) {
            totals[e.song.id] = (totals[e.song.id] ?: 0L) + e.event.playTime
          }
          topPerWeek[monday] =
            totals.entries.sortedByDescending { it.value }.take(10).mapTo(HashSet()) { it.key }
        }
        val currentTop = topPerWeek[currentMonday].orEmpty()
        currentTop.forEach { songId ->
          var count = 0
          for (offset in 0..24) {
            val monday = currentMonday.minusWeeks(offset.toLong())
            if (topPerWeek[monday]?.contains(songId) == true) count++ else break
          }
          if (count >= 2) streaks[songId] = count
        }
        streaks.toMap()
      }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val currentWindow: StateFlow<PeriodWindow> =
    selectedFilter
      .map { computeWindow(it) }
      .stateIn(viewModelScope, SharingStarted.Lazily, computeWindow(StatsTimeFilter.WEEK))

  private val hideVideoSongsFlow =
    context.dataStore.data
      .map {
        (try {
          it[HideVideoSongsKey]
        } catch (e: Exception) {
          null
        }) ?: false
      }
      .distinctUntilChanged()

  private fun knownPodcastIdsNow(): Set<String> =
    echo.music.iad1tya.utils.PodcastProgress.entries.value.keys

  private val filteredModeEvents =
    combine(allEventsFlow, contentMode, hideVideoSongsFlow) { allEvents, mode, hideVideo ->
        StatsAggregation.filterEvents(allEvents, mode, hideVideo, knownPodcastIdsNow())
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val windowEvents =
    combine(filteredModeEvents, currentWindow) { events, w ->
        val zone = ZoneId.systemDefault()
        events.filter { e ->
          val ts = e.event.timestamp.atZone(zone).toInstant().toEpochMilli()
          ts in w.fromMs..w.toMs
        }
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val prevWindowEvents =
    combine(filteredModeEvents, currentWindow) { events, w ->
        val pf = w.prevFromMs ?: return@combine emptyList()
        val pt = w.prevToMs ?: return@combine emptyList()
        val zone = ZoneId.systemDefault()
        events.filter { e ->
          val ts = e.event.timestamp.atZone(zone).toInstant().toEpochMilli()
          ts in pf..pt
        }
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val pureTotalPlays: StateFlow<Int> =
    windowEvents
      .map { it.size }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val purePrevTotalPlays: StateFlow<Int?> =
    combine(prevWindowEvents, currentWindow) { prev, w ->
        if (w.prevFromMs == null || w.prevToMs == null) null else prev.size
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, null)

  val pureTotalPlayTimeMs: StateFlow<Long> =
    windowEvents
      .map { list -> list.sumOf { it.event.playTime } }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

  val purePrevTotalPlayTimeMs: StateFlow<Long?> =
    combine(prevWindowEvents, currentWindow) { prev, w ->
        if (w.prevFromMs == null || w.prevToMs == null) null else prev.sumOf { it.event.playTime }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, null)

  val pureTopSongsStats: StateFlow<List<SongWithStats>> =
    combine(windowEvents, contentMode) { events, mode ->
        StatsAggregation.aggregateTopSongs(
          events.map(StatsAggregation::toInput),
          sortByTimeListened = mode == StatsContentMode.PODCASTS,
        )
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val pureTopSongsTopTen: StateFlow<List<SongWithStats>> =
    pureTopSongsStats
      .map { it.take(StatsAggregation.TOP_LIMIT) }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val pureTopArtists: StateFlow<List<PastArtistSummary>> =
    combine(windowEvents, contentMode) { events, mode ->
        StatsAggregation.aggregateTopArtists(
          events.map(StatsAggregation::toInput),
          sortByTimeListened = mode == StatsContentMode.PODCASTS,
        )
      }
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val pureTopArtistsTopTen: StateFlow<List<PastArtistSummary>> =
    pureTopArtists
      .map { it.take(StatsAggregation.TOP_LIMIT) }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val pureSongTrends: StateFlow<Map<String, StatsRankTrend>> =
    combine(pureTopSongsStats, prevWindowEvents, currentWindow, contentMode) { cur, prevEvents, w, mode ->
        if (w.prevFromMs == null || prevEvents.isEmpty()) return@combine emptyMap()
        val prevTop =
          StatsAggregation.aggregateTopSongs(
            prevEvents.map(StatsAggregation::toInput),
            sortByTimeListened = mode == StatsContentMode.PODCASTS,
          )
        StatsAggregation.computeTrends(cur.map { it.id }, prevTop.map { it.id })
      }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val pureArtistTrends: StateFlow<Map<String, StatsRankTrend>> =
    combine(pureTopArtists, prevWindowEvents, currentWindow, contentMode) { cur, prevEvents, w, mode ->
        if (w.prevFromMs == null || prevEvents.isEmpty()) return@combine emptyMap()
        val prevTop =
          StatsAggregation.aggregateTopArtists(
            prevEvents.map(StatsAggregation::toInput),
            sortByTimeListened = mode == StatsContentMode.PODCASTS,
          )
        StatsAggregation.computeTrends(cur.map { it.id }, prevTop.map { it.id })
      }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val pureUniqueSongsCount: StateFlow<Int> =
    pureTopSongsStats.map { it.size }.stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val pureUniqueArtistsCount: StateFlow<Int> =
    pureTopArtists.map { it.size }.stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val totalPlayTime =
    currentWindow
      .flatMapLatest { w -> database.getTotalPlayTimeInRange(w.fromMs, w.toMs) }
      .map { it ?: 0L }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

  val prevTotalPlayTime: StateFlow<Long?> =
    currentWindow
      .flatMapLatest { w ->
        val pf = w.prevFromMs
        val pt = w.prevToMs
        if (pf == null || pt == null) kotlinx.coroutines.flow.flowOf(null)
        else database.getTotalPlayTimeInRange(pf, pt).map { it ?: 0L }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, null)

  val allTimePlayTime =
    database
      .getTotalPlayTimeInRange(0, Long.MAX_VALUE)
      .map { it ?: 0L }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

  val uniqueSongsCount =
    currentWindow
      .flatMapLatest { w -> database.getUniqueSongCountInRange(w.fromMs, w.toMs) }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val uniqueArtistsCount =
    currentWindow
      .flatMapLatest { w -> database.getUniqueArtistCountInRange(w.fromMs, w.toMs) }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val uniqueAlbumsCount =
    currentWindow
      .flatMapLatest { w -> database.getUniqueAlbumCountInRange(w.fromMs, w.toMs) }
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val allTimeSongsCount =
    database
      .getUniqueSongCountInRange(0, Long.MAX_VALUE)
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val allTimeArtistsCount =
    database
      .getUniqueArtistCountInRange(0, Long.MAX_VALUE)
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val allTimeAlbumsCount =
    database
      .getUniqueAlbumCountInRange(0, Long.MAX_VALUE)
      .stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val mostPlayedSongsStats =
    combine(currentWindow, hideVideoSongsFlow) { w, hideVideo -> w to hideVideo }
      .flatMapLatest { (w, hideVideoSongs) ->
        database
          .mostPlayedSongsStats(fromTimeStamp = w.fromMs, limit = -1, toTimeStamp = w.toMs)
          .map { songs ->
            (if (hideVideoSongs) songs.filter { !it.isVideo } else songs)
              .sortedByDescending { it.timeListened ?: 0L }
          }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val prevSongsRanked =
    combine(currentWindow, hideVideoSongsFlow) { w, hideVideo -> w to hideVideo }
      .flatMapLatest { (w, hideVideoSongs) ->
        val pf = w.prevFromMs
        val pt = w.prevToMs
        if (pf == null || pt == null) kotlinx.coroutines.flow.flowOf(emptyList())
        else {
          database
            .mostPlayedSongsStats(fromTimeStamp = pf, limit = -1, toTimeStamp = pt)
            .map { songs ->
              (if (hideVideoSongs) songs.filter { !it.isVideo } else songs)
                .sortedByDescending { it.timeListened ?: 0L }
            }
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val songTrends: StateFlow<Map<String, StatsRankTrend>> =
    combine(mostPlayedSongsStats, prevSongsRanked, currentWindow) { cur, prev, w ->
        if (w.prevFromMs == null) return@combine emptyMap()
        val prevRankMap = prev.mapIndexed { idx, s -> s.id to (idx + 1) }.toMap()
        cur.mapIndexed { idx, s ->
            val currentRank = idx + 1
            val prevRank = prevRankMap[s.id]
            val trend =
              when {
                prevRank == null -> StatsRankTrend.New
                prevRank > currentRank -> StatsRankTrend.Up(prevRank - currentRank)
                prevRank < currentRank -> StatsRankTrend.Down(currentRank - prevRank)
                else -> StatsRankTrend.Same
              }
            s.id to trend
          }
          .toMap()
      }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val mostPlayedSongs =
    combine(currentWindow, hideVideoSongsFlow) { w, hideVideo -> w to hideVideo }
      .flatMapLatest { (w, hideVideoSongs) ->
        database
          .mostPlayedSongs(fromTimeStamp = w.fromMs, limit = -1, toTimeStamp = w.toMs)
          .map { songs -> if (hideVideoSongs) songs.filter { !it.song.isVideo } else songs }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val mostPlayedArtists =
    currentWindow
      .flatMapLatest { w ->
        database
          .mostPlayedArtists(w.fromMs, limit = -1, toTimeStamp = w.toMs)
          .map { artists ->
            artists
              .filter { it.artist.isYouTubeArtist }
              .sortedByDescending { it.timeListened ?: 0 }
          }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val prevArtistsRanked =
    currentWindow
      .flatMapLatest { w ->
        val pf = w.prevFromMs
        val pt = w.prevToMs
        if (pf == null || pt == null) kotlinx.coroutines.flow.flowOf(emptyList())
        else {
          database
            .mostPlayedArtists(pf, limit = -1, toTimeStamp = pt)
            .map { artists ->
              artists
                .filter { it.artist.isYouTubeArtist }
                .sortedByDescending { it.timeListened ?: 0 }
            }
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val artistTrends: StateFlow<Map<String, StatsRankTrend>> =
    combine(mostPlayedArtists, prevArtistsRanked, currentWindow) { cur, prev, w ->
        if (w.prevFromMs == null) return@combine emptyMap()
        val prevRankMap = prev.mapIndexed { idx, a -> a.id to (idx + 1) }.toMap()
        cur.mapIndexed { idx, a ->
            val currentRank = idx + 1
            val prevRank = prevRankMap[a.id]
            val trend =
              when {
                prevRank == null -> StatsRankTrend.New
                prevRank > currentRank -> StatsRankTrend.Up(prevRank - currentRank)
                prevRank < currentRank -> StatsRankTrend.Down(currentRank - prevRank)
                else -> StatsRankTrend.Same
              }
            a.id to trend
          }
          .toMap()
      }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val mostPlayedAlbums =
    currentWindow
      .flatMapLatest { w ->
        database.mostPlayedAlbums(w.fromMs, limit = -1, toTimeStamp = w.toMs)
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val pastWeeklySummaries: StateFlow<List<PastPeriodSummary>> =
    combine(filteredModeEvents, contentMode) { modeEvents, mode ->
        val byTime = mode == StatsContentMode.PODCASTS
        val grouped =
          modeEvents.groupBy {
            it.event.timestamp.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
          }
        val currentMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val zone = ZoneId.systemDefault()
        val sortedWeeks = grouped.keys.filter { it.isBefore(currentMonday) }.sortedDescending().take(12)
        sortedWeeks.map { monday ->
          val weekEvents = grouped[monday].orEmpty()
          val prevEvents = grouped[monday.minusWeeks(1)]
          val prevTotal = prevEvents?.sumOf { it.event.playTime }
          val prevPlays = prevEvents?.size
          val fromMs = monday.atStartOfDay(zone).toInstant().toEpochMilli()
          val toMs = monday.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
          buildBucketSummary(
            id = "week_$monday",
            label = formatWeekRange(monday),
            fromMs = fromMs,
            toMs = toMs,
            events = weekEvents,
            prevTotalMs = prevTotal,
            prevTotalPlays = prevPlays,
            sortByTimeListened = byTime,
          )
        }
      }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val pastMonthlySummaries: StateFlow<List<PastPeriodSummary>> =
    combine(filteredModeEvents, contentMode) { modeEvents, mode ->
        val byTime = mode == StatsContentMode.PODCASTS
        val currentMonth = YearMonth.now()
        val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
        val zone = ZoneId.systemDefault()
        val grouped =
          modeEvents
            .groupBy { YearMonth.from(it.event.timestamp) }
            .filterKeys { it.isBefore(currentMonth) }
        val sortedMonths = grouped.keys.sortedDescending().take(12)
        sortedMonths.map { ym ->
          val monthEvents = grouped[ym].orEmpty()
          val prevEvents = grouped[ym.minusMonths(1)]
          val prevTotal = prevEvents?.sumOf { it.event.playTime }
          val prevPlays = prevEvents?.size
          val fromMs = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
          val toMs = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
          buildBucketSummary(
            id = "month_$ym",
            label = ym.format(monthFmt),
            fromMs = fromMs,
            toMs = toMs,
            events = monthEvents,
            prevTotalMs = prevTotal,
            prevTotalPlays = prevPlays,
            sortByTimeListened = byTime,
          )
        }
      }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val firstEvent = database.firstEvent().stateIn(viewModelScope, SharingStarted.Lazily, null)

  init {
    viewModelScope.launch {
      hasDataByFilter.collect { availability ->
        if (!didAutoSelectFilter && availability.values.any { it }) {
          val current = selectedFilter.value
          if (availability[current] == false) {
            val fallback = StatsTimeFilter.entries.firstOrNull { availability[it] == true }
            if (fallback != null) {
              selectedFilter.value = fallback
            }
          }
          didAutoSelectFilter = true
        }
      }
    }
    viewModelScope.launch {
      mostPlayedArtists.collect { artists ->
        artists
          .take(15)
          .map { it.artist }
          .filter {
            val thumb = it.thumbnailUrl
            thumb.isNullOrBlank() ||
              !thumb.contains("googleusercontent.com", ignoreCase = true) ||
              Duration.between(it.lastUpdateTime, LocalDateTime.now()) > Duration.ofHours(24)
          }
          .forEach { artist ->
            YouTube.artist(artist.id).onSuccess { artistPage ->
              database.query { update(artist, artistPage) }
            }
          }
      }
    }
    viewModelScope.launch {
      mostPlayedAlbums.collect { albums ->
        albums
          .filter { it.album.songCount == 0 }
          .forEach { album ->
            YouTube.album(album.id)
              .onSuccess { albumPage ->
                database.query { update(album.album, albumPage, album.artists) }
              }
              .onFailure {
                reportException(it)
                val appErr = echo.music.iad1tya.utils.AppError.from(it)
                if (appErr is echo.music.iad1tya.utils.AppError.HttpClientError && appErr.code == 404) {
                  database.query { delete(album.album) }
                }
              }
          }
      }
    }
  }
}
