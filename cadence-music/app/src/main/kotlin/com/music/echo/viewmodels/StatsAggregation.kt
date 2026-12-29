package echo.music.iad1tya.viewmodels

import echo.music.iad1tya.db.entities.EventWithSong
import echo.music.iad1tya.db.entities.SongWithStats

data class StatArtistInput(
  val id: String,
  val name: String,
  val thumbnailUrl: String?,
)

data class StatEventInput(
  val songId: String,
  val title: String,
  val artistLabel: String?,
  val thumbnailUrl: String?,
  val playTimeMs: Long,
  val isVideo: Boolean,
  val durationSec: Int,
  val artists: List<StatArtistInput>,
)

object StatsAggregation {
  const val TOP_LIMIT = 10
  const val PREVIEW_LIMIT = 3

  private val PODCAST_KEYWORDS =
    listOf(
      "podcast",
      "episode",
      "ep #",
      "ep.",
      "audiobook",
      "psychopolitics",
      "summary in hindi",
      "book summary",
    )

  fun normalizeArtistKey(name: String): String =
    name.trim().replace(Regex("\\s+"), " ").lowercase()

  fun isPodcast(
    songId: String,
    title: String,
    artistLabel: String,
    durationSec: Int,
    knownPodcastIds: Set<String>,
  ): Boolean {
    if (songId in knownPodcastIds) return true
    if (durationSec >= 20 * 60) return true
    val titleLower = title.lowercase()
    val artistLower = artistLabel.lowercase()
    if (PODCAST_KEYWORDS.any { titleLower.contains(it) }) return true
    if (artistLower == "books" || artistLower.contains("podcast")) return true
    return false
  }

  fun isPodcastEvent(e: EventWithSong, knownPodcastIds: Set<String>): Boolean =
    isPodcast(
      songId = e.song.id,
      title = e.song.title,
      artistLabel = e.song.artists.joinToString(" ") { it.name },
      durationSec = e.song.song.duration,
      knownPodcastIds = knownPodcastIds,
    )

  fun filterEvents(
    allEvents: List<EventWithSong>,
    mode: StatsContentMode,
    hideVideoSongs: Boolean,
    knownPodcastIds: Set<String>,
  ): List<EventWithSong> =
    allEvents.filter { e ->
      val isPod = isPodcastEvent(e, knownPodcastIds)
      val modeMatch = if (mode == StatsContentMode.PODCASTS) isPod else !isPod
      val videoMatch =
        if (mode == StatsContentMode.MUSIC && hideVideoSongs) !e.song.song.isVideo else true
      modeMatch && videoMatch
    }

  fun aggregateTopSongs(
    events: List<StatEventInput>,
    limit: Int = Int.MAX_VALUE,
    sortByTimeListened: Boolean = false,
  ): List<SongWithStats> {
    if (events.isEmpty()) return emptyList()
    val comparator =
      if (sortByTimeListened) {
        compareByDescending<SongWithStats> { it.timeListened ?: 0L }
          .thenByDescending { it.songCountListened ?: 0 }
      } else {
        compareByDescending<SongWithStats> { it.songCountListened ?: 0 }
          .thenByDescending { it.timeListened ?: 0L }
      }
    return events
      .groupBy { it.songId }
      .values
      .map { list ->
        val sample = list.first()
        SongWithStats(
          id = sample.songId,
          title = sample.title,
          artistName = sample.artistLabel?.takeIf { it.isNotBlank() },
          thumbnailUrl = list.firstNotNullOfOrNull { it.thumbnailUrl?.takeIf(String::isNotBlank) },
          songCountListened = list.size,
          timeListened = list.sumOf { it.playTimeMs },
          isVideo = sample.isVideo,
        )
      }
      .sortedWith(comparator)
      .let { if (limit < it.size) it.take(limit) else it }
  }

  /**
   * Aggregates artists deduplicated by normalized trimmed lowercase name so the same artist never
   * appears twice under different YouTube IDs. Also avoids double-counting the same artist within
   * a single play event.
   */
  fun aggregateTopArtists(
    events: List<StatEventInput>,
    limit: Int = Int.MAX_VALUE,
    sortByTimeListened: Boolean = false,
  ): List<PastArtistSummary> {
    if (events.isEmpty()) return emptyList()

    class ArtistAcc(
      var bestId: String,
      var displayName: String,
      var artistThumb: String?,
      var fallbackThumb: String?,
      var playCount: Int = 0,
      var timeListenedMs: Long = 0L,
      val idCounts: MutableMap<String, Int> = mutableMapOf(),
    )

    val byKey = linkedMapOf<String, ArtistAcc>()
    for (event in events) {
      val seenInEvent = HashSet<String>()
      for (artist in event.artists) {
        val key = normalizeArtistKey(artist.name)
        if (key.isEmpty() || !seenInEvent.add(key)) continue
        val acc =
          byKey.getOrPut(key) {
            ArtistAcc(
              bestId = artist.id,
              displayName = artist.name.trim(),
              artistThumb = artist.thumbnailUrl?.takeIf(String::isNotBlank),
              fallbackThumb = event.thumbnailUrl?.takeIf(String::isNotBlank),
            )
          }
        acc.playCount += 1
        acc.timeListenedMs += event.playTimeMs
        val newIdCount = (acc.idCounts[artist.id] ?: 0) + 1
        acc.idCounts[artist.id] = newIdCount
        val currentBestCount = acc.idCounts[acc.bestId] ?: 0
        if (newIdCount > currentBestCount) {
          acc.bestId = artist.id
          acc.displayName = artist.name.trim()
        }
        if (acc.artistThumb.isNullOrBlank() && !artist.thumbnailUrl.isNullOrBlank()) {
          acc.artistThumb = artist.thumbnailUrl
        }
        if (acc.fallbackThumb.isNullOrBlank() && !event.thumbnailUrl.isNullOrBlank()) {
          acc.fallbackThumb = event.thumbnailUrl
        }
      }
    }

    val comparator =
      if (sortByTimeListened) {
        compareByDescending<PastArtistSummary> { it.timeListenedMs }
          .thenByDescending { it.playCount }
      } else {
        compareByDescending<PastArtistSummary> { it.playCount }
          .thenByDescending { it.timeListenedMs }
      }

    return byKey.values
      .map { acc ->
        PastArtistSummary(
          id = acc.bestId,
          name = acc.displayName,
          thumbnailUrl = acc.artistThumb ?: acc.fallbackThumb,
          playCount = acc.playCount,
          timeListenedMs = acc.timeListenedMs,
        )
      }
      .sortedWith(comparator)
      .let { if (limit < it.size) it.take(limit) else it }
  }

  fun computeTrends(
    currentIds: List<String>,
    previousIds: List<String>,
  ): Map<String, StatsRankTrend> {
    if (previousIds.isEmpty()) return emptyMap()
    val prevRank = previousIds.withIndex().associate { (idx, id) -> id to (idx + 1) }
    return currentIds.mapIndexed { idx, id ->
      val cur = idx + 1
      val prev = prevRank[id]
      val trend =
        when {
          prev == null -> StatsRankTrend.New
          prev > cur -> StatsRankTrend.Up(prev - cur)
          prev < cur -> StatsRankTrend.Down(cur - prev)
          else -> StatsRankTrend.Same
        }
      id to trend
    }.toMap()
  }

  fun toInput(e: EventWithSong): StatEventInput =
    StatEventInput(
      songId = e.song.id,
      title = e.song.title,
      artistLabel = e.song.artists.joinToString(", ") { it.name }.ifBlank { null },
      thumbnailUrl = e.song.thumbnailUrl,
      playTimeMs = e.event.playTime,
      isVideo = e.song.song.isVideo,
      durationSec = e.song.song.duration,
      artists =
        e.song.artists.map {
          StatArtistInput(id = it.id, name = it.name, thumbnailUrl = it.thumbnailUrl)
        },
    )
}
