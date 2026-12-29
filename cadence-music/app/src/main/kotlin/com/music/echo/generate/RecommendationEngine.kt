package echo.music.iad1tya.generate

import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.daos.RecommendationExclusionDao
import echo.music.iad1tya.db.daos.SongPlayStatsDao
import echo.music.iad1tya.db.entities.SongPlayStatsEntity
import echo.music.iad1tya.utils.lastfm.LastFmTasteApi
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

const val SIMILAR_TRACK_BONUS = 2.0f
const val SIMILAR_ARTIST_BONUS = 1.0f
const val TAG_MATCH_BONUS = 1.5f
const val GENRE_MATCH_BONUS = 1.0f
const val DEFAULT_DISCOVERY_RATIO = 0.70f
const val DEFAULT_MMR_LAMBDA = 0.72f
const val MAX_BEAT_VIBE_BONUS = 0.12f

/**
 * Gentle DJ-aware vibe tie-breaker using existing Room `beat_info` BPM & musical key.
 * - Direct, half-time, and double-time BPM closeness up to +0.08f.
 * - Same key / Circle-of-Fifths adjacent / relative major-minor up to +0.04f.
 * - Returns 0f whenever either track lacks analysis (never penalizes unanalyzed streams).
 */
fun computeBeatVibeBonus(
  seedBpm: Float?,
  seedKeyPitchClass: Int?,
  seedKeyIsMinor: Boolean?,
  candBpm: Float?,
  candKeyPitchClass: Int?,
  candKeyIsMinor: Boolean?,
): Float {
  if (seedBpm == null || candBpm == null || seedBpm <= 0f || candBpm <= 0f) return 0f
  val minBpmDiff =
    minOf(
      kotlin.math.abs(candBpm - seedBpm),
      kotlin.math.abs(candBpm * 2f - seedBpm),
      kotlin.math.abs(candBpm - seedBpm * 2f),
    )
  val bpmScore =
    when {
      minBpmDiff <= 6f -> 1.0f
      minBpmDiff <= 15f -> 1.0f - (minBpmDiff - 6f) / 18f
      minBpmDiff <= 25f -> (0.5f - (minBpmDiff - 15f) / 20f).coerceAtLeast(0f)
      else -> 0f
    }

  val keyScore =
    if (
      seedKeyPitchClass != null &&
      candKeyPitchClass != null &&
      seedKeyIsMinor != null &&
      candKeyIsMinor != null
    ) {
      val dist =
        minOf(
          kotlin.math.abs(seedKeyPitchClass - candKeyPitchClass),
          12 - kotlin.math.abs(seedKeyPitchClass - candKeyPitchClass),
        )
      when {
        seedKeyPitchClass == candKeyPitchClass && seedKeyIsMinor == candKeyIsMinor -> 1.0f
        dist == 5 || dist == 7 -> 0.8f
        dist == 3 && seedKeyIsMinor != candKeyIsMinor -> 0.7f
        else -> 0f
      }
    } else 0f

  return (bpmScore * 0.08f + keyScore * 0.04f).coerceIn(0f, MAX_BEAT_VIBE_BONUS)
}

data class QueueSeed(
  val videoId: String,
  val title: String,
  val artist: String,
)

data class MmrCandidate(
  val song: SongItem,
  val relevance: Float,
  val isDiscovery: Boolean,
  val leadArtist: String,
  val allArtists: Set<String>,
  val titleStem: String,
  val genres: Set<String>,
)

fun normalizeTitleStem(title: String): String =
  title
    .lowercase()
    .replace(Regex("\\((feat|ft|remix|slowed|reverb|live|acoustic|version|edit)[^)]*\\)"), "")
    .replace(Regex("\\[[^]]*\\]"), "")
    .replace(Regex("[^a-z0-9 ]"), " ")
    .replace(Regex("\\s+"), " ")
    .trim()

fun candidateSimilarity(a: MmrCandidate, b: MmrCandidate): Float {
  var sim = 0f
  if (a.leadArtist.isNotBlank() && a.leadArtist == b.leadArtist) {
    sim += 0.60f
  } else if (a.allArtists.isNotEmpty() && b.allArtists.isNotEmpty()) {
    val overlap = a.allArtists.intersect(b.allArtists).size
    if (overlap > 0) sim += 0.25f
  }
  if (a.titleStem.isNotBlank() && a.titleStem == b.titleStem) {
    sim += 0.40f
  }
  if (a.genres.isNotEmpty() && b.genres.isNotEmpty()) {
    val union = a.genres.union(b.genres).size
    if (union > 0) {
      val jaccard = a.genres.intersect(b.genres).size.toFloat() / union.toFloat()
      sim += 0.25f * jaccard
    }
  }
  return sim.coerceIn(0f, 1f)
}

/**
 * Maximal Marginal Relevance (MMR) greedy selection balancing taste relevance against
 * redundancy with tracks already selected.
 */
fun selectWithMmr(
  candidates: List<MmrCandidate>,
  count: Int,
  lambda: Float = DEFAULT_MMR_LAMBDA,
): List<MmrCandidate> {
  if (candidates.isEmpty() || count <= 0) return emptyList()
  val pool = candidates.toMutableList()
  val selected = ArrayList<MmrCandidate>(minOf(count, pool.size))
  val safeLambda = lambda.coerceIn(0f, 1f)

  while (pool.isNotEmpty() && selected.size < count) {
    var bestIdx = 0
    var bestMmr = Float.NEGATIVE_INFINITY
    for (i in pool.indices) {
      val cand = pool[i]
      val maxSim =
        if (selected.isEmpty()) 0f
        else selected.maxOf { chosen -> candidateSimilarity(cand, chosen) }
      val mmr = safeLambda * cand.relevance - (1f - safeLambda) * maxSim
      if (mmr > bestMmr) {
        bestMmr = mmr
        bestIdx = i
      }
    }
    selected.add(pool.removeAt(bestIdx))
  }
  return selected
}

/** Normalizes scores within a pool onto [0.0, 1.0] so discovery tracks aren't drowned out. */
fun normalizePoolScores(rawScores: List<Float>): List<Float> {
  if (rawScores.isEmpty()) return emptyList()
  val maxScore = rawScores.maxOrNull() ?: return rawScores
  val minScore = rawScores.minOrNull() ?: return rawScores
  val span = maxScore - minScore
  return if (span <= 1e-4f) {
    rawScores.map { if (maxScore > 0f) 0.5f else 0f }
  } else {
    rawScores.map { ((it - minScore) / span).coerceIn(0f, 1f) }
  }
}

/**
 * Selects [count] items targeting ~[discoveryRatio] new discoveries and the remainder familiar
 * tracks, while falling back cleanly if either pool is smaller than its quota.
 */
fun blendDiscoveryAndFamiliar(
  discovery: List<MmrCandidate>,
  familiar: List<MmrCandidate>,
  count: Int,
  discoveryRatio: Float = DEFAULT_DISCOVERY_RATIO,
  lambda: Float = DEFAULT_MMR_LAMBDA,
): List<MmrCandidate> {
  if (count <= 0) return emptyList()
  val targetDiscovery = kotlin.math.round(count * discoveryRatio.coerceIn(0f, 1f)).toInt()
  val targetFamiliar = (count - targetDiscovery).coerceAtLeast(0)

  val pickedDiscovery = selectWithMmr(discovery, targetDiscovery, lambda)
  val pickedFamiliar = selectWithMmr(familiar, targetFamiliar, lambda)
  val usedIds = (pickedDiscovery + pickedFamiliar).mapTo(HashSet()) { it.song.id }
  val combined = ArrayList<MmrCandidate>(count)
  combined.addAll(pickedDiscovery)
  combined.addAll(pickedFamiliar)

  if (combined.size < count) {
    val leftovers =
      (discovery + familiar).filter { it.song.id !in usedIds }
    combined.addAll(selectWithMmr(leftovers, count - combined.size, lambda))
  }

  // Final diversity-aware interleaving order so discoveries and familiar picks alternate smoothly.
  return selectWithMmr(combined, count, lambda = 0.65f)
}

fun scoreCandidateWithExternals(
  baseScore: Float,
  isSimilarTrack: Boolean = false,
  isSimilarArtist: Boolean = false,
  matchesTopGenre: Boolean = false,
  matchesGenrePreference: Boolean = false,
): Float {
  var score = baseScore
  if (isSimilarTrack) score += SIMILAR_TRACK_BONUS
  if (isSimilarArtist) score += SIMILAR_ARTIST_BONUS
  if (matchesTopGenre) score += TAG_MATCH_BONUS
  if (matchesGenrePreference) score += GENRE_MATCH_BONUS
  return score
}

@Singleton
open class RecommendationEngine
@Inject
constructor(
  private val songPlayStatsDao: SongPlayStatsDao,
  private val recommendationExclusionDao: RecommendationExclusionDao,
  private val tasteProfileProvider: TasteProfileProvider,
  private val lastFmTasteApi: LastFmTasteApi,
  private val genresRepository: GenresRepository? = null,
  private val database: MusicDatabase? = null,
  private val listenBrainzTasteApi: ListenBrainzTasteApi? = null,
  private val smartShuffleFeedbackStore: SmartShuffleFeedbackStore? = null,
) : LocalTasteEngine(songPlayStatsDao, recommendationExclusionDao, database) {
  var allowNullDatabaseForTesting: Boolean = false

  override suspend fun generate(count: Int): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val exclusions = recommendationExclusionDao.getAll().map { it.trackKey }.toSet()
        val timeOfDay = currentTimeOfDay()

        val now = System.currentTimeMillis()
        val thirtyDaysAgo = now - 30L * 86_400_000L

        val recentStats =
          songPlayStatsDao.mostPlayedSince(thirtyDaysAgo, limit = 100).ifEmpty {
            songPlayStatsDao.recentlyPlayed(limit = 20)
          }

        if (recentStats.isEmpty()) {
          return@withContext Result.failure(
            IllegalStateException("No listening history available yet"),
          )
        }

        val likedSongs = database?.likedSongsByRowIdAsc()?.firstOrNull().orEmpty()
        val likedKeys =
          likedSongs
            .map { song ->
              trackKeyOf(song.song.title, song.artists.joinToString(", ") { it.name })
            }
            .toSet()

        val eligibleSeeds =
          recentStats
            .filter { it.trackKey !in exclusions && applyCandidateFilter(it) }
            .sortedByDescending { scoreStats(it, likedKeys, timeOfDay) }

        if (eligibleSeeds.isEmpty()) {
          return@withContext Result.failure(
            IllegalStateException("All candidate tracks have been excluded"),
          )
        }

        // 1. Fetch taste profile (cached 1hr) and top genres
        val tasteProfile = runCatching { tasteProfileProvider.get() }.getOrNull()
        val userTopGenres = mutableSetOf<String>()
        tasteProfile?.topGenres?.forEach { userTopGenres.add(it.lowercase()) }
        genresRepository?.let { repo ->
          runCatching {
            repo.topGenres(15).forEach { userTopGenres.add(it.genre.lowercase()) }
          }
        }

        // 2. Fetch external signals from Last.fm in parallel with seed expansion
        val topSeeds = eligibleSeeds.take(3)
        val similarTrackKeys = mutableSetOf<String>()
        val similarArtistNames = mutableSetOf<String>()
        val externalCandidates = mutableListOf<SongItem>()

        try {
          coroutineScope {
            val externalJobs = topSeeds.map { seed ->
              async {
                val similarTracksRes = lastFmTasteApi.getSimilarTracks(seed.artist, seed.title)
                val similarArtistsRes = lastFmTasteApi.getSimilarArtists(seed.artist)
                seed to
                  Pair(
                    similarTracksRes.getOrNull().orEmpty(),
                    similarArtistsRes.getOrNull().orEmpty(),
                  )
              }
            }
            val results = externalJobs.map { it.await() }
            for ((_, pair) in results) {
              val (tracks, artists) = pair
              for (t in tracks) {
                similarTrackKeys.add(trackKeyOf(t.name, t.artist))
              }
              for (a in artists) {
                similarArtistNames.add(a.name.trim().lowercase())
              }

              // Resolve top similar tracks on YouTube if not already excluded
              for (track in tracks.take(5)) {
                val key = trackKeyOf(track.name, track.artist)
                if (key in exclusions) continue

                // Search YouTube Music for playable item
                val searchResult = runCatching {
                  YouTube.search(
                      query = "${track.artist} ${track.name}",
                      filter = YouTube.SearchFilter.FILTER_SONG,
                    )
                    .getOrNull()
                }
                  .getOrNull()

                val songItem = searchResult?.items?.filterIsInstance<SongItem>()?.firstOrNull()
                if (songItem != null) {
                  externalCandidates.add(songItem)
                }
              }
            }
          }
        } catch (e: Exception) {
          Timber.d(e, "External signal expansion failed, falling back to local seeds")
        }

        // 3. Local YouTube related tracks expansion (Slice 1 path)
        val seedVideoIds = eligibleSeeds.mapNotNull { it.videoId }.distinct().take(5)
        val localCandidates = mutableListOf<SongItem>()

        for (videoId in seedVideoIds) {
          val nextResult = runCatching {
            YouTube.next(WatchEndpoint(videoId = videoId)).getOrNull()
          }
            .getOrNull()

          nextResult?.items?.filterIsInstance<SongItem>()?.let { localCandidates.addAll(it) }

          nextResult?.relatedEndpoint?.let { endpoint ->
            runCatching {
              YouTube.related(endpoint).getOrNull()?.songs
            }
              .getOrNull()
              ?.let { localCandidates.addAll(it) }
          }
        }

        // 4. Merge candidates and calculate composite scores
        data class CandidateWithScore(val song: SongItem, val score: Float)
        val seenKeys = mutableSetOf<String>()
        seenKeys.addAll(exclusions)

        // Cap combined candidates before scoring (e.g. count * 3)
        val maxCandidatesToScore = (count * 3).coerceAtLeast(30)
        val combinedCandidates =
          (externalCandidates + localCandidates)
            .distinctBy { it.id }
            .filter { songItem ->
              val artistName = songItem.artists.joinToString(", ") { it.name }.trim()
              val key = trackKeyOf(songItem.title, artistName)
              if (key in seenKeys) false
              else {
                seenKeys.add(key)
                true
              }
            }
            .take(maxCandidatesToScore)

        // Batch Room stats lookups instead of calling find for each candidate
        val candidateKeys = combinedCandidates.map { songItem ->
          val artistName = songItem.artists.joinToString(", ") { it.name }.trim()
          trackKeyOf(songItem.title, artistName)
        }
        val statsByKey: Map<String, SongPlayStatsEntity> =
          songPlayStatsDao.findByKeys(candidateKeys).associateBy { it.trackKey }

        // Resolve genres once per distinct artist in parallel within a timeout
        val distinctArtists =
          combinedCandidates
            .mapNotNull { it.artists.firstOrNull()?.name?.trim()?.takeIf { a -> a.isNotBlank() } }
            .distinct()

        val genresByArtist: Map<String, List<String>> =
          if (genresRepository != null && distinctArtists.isNotEmpty()) {
            kotlinx.coroutines.withTimeoutOrNull(2000L) {
              coroutineScope {
                distinctArtists
                  .map { artist ->
                    async {
                      val dummyKey = "track|${artist.lowercase()}"
                      val genres = runCatching {
                        genresRepository.genresForTrack(dummyKey)
                      }
                        .getOrDefault(emptyList())
                      artist.lowercase() to genres
                    }
                  }
                  .map { it.await() }
                  .toMap()
              }
            } ?: emptyMap()
          } else {
            emptyMap()
          }

        val scoredCandidates = mutableListOf<CandidateWithScore>()

        for (songItem in combinedCandidates) {
          val artistName = songItem.artists.joinToString(", ") { it.name }.trim()
          val key = trackKeyOf(songItem.title, artistName)

          val localStats = statsByKey[key]
          val baseScore =
            if (localStats != null) {
              scoreStats(localStats, likedKeys, timeOfDay)
            } else {
              // Unplayed discovery candidate base score
              5.0f
            }

          val isSimilarTrack = key in similarTrackKeys
          val isSimilarArtist = artistName.lowercase() in similarArtistNames
          val leadArtist = songItem.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
          val candidateGenres = genresByArtist[leadArtist].orEmpty()

          val hasGenreIntersection =
            if (userTopGenres.isNotEmpty() && candidateGenres.isNotEmpty()) {
              candidateGenres.any { it.lowercase() in userTopGenres }
            } else {
              false
            }

          val matchesTopGenre = hasGenreIntersection
          val matchesGenrePref =
            if (userTopGenres.isNotEmpty()) {
              hasGenreIntersection ||
                userTopGenres.any { g ->
                  val regex = "\\b${Regex.escape(g)}\\b".toRegex(RegexOption.IGNORE_CASE)
                  regex.containsMatchIn(songItem.title) || regex.containsMatchIn(artistName)
                }
            } else {
              false
            }

          val finalScore =
            scoreCandidateWithExternals(
              baseScore = baseScore,
              isSimilarTrack = isSimilarTrack,
              isSimilarArtist = isSimilarArtist,
              matchesTopGenre = matchesTopGenre,
              matchesGenrePreference = matchesGenrePref,
            )

          scoredCandidates.add(CandidateWithScore(songItem, finalScore))
        }

        val sortedSongs = scoredCandidates.sortedByDescending { it.score }.map { it.song }

        val smartCfg = echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.current.smartShuffle
        val finalSongs =
          blendWithMmrRanking(
            combinedCandidates = combinedCandidates,
            statsByKey = statsByKey,
            likedKeys = likedKeys,
            timeOfDay = timeOfDay,
            nowMs = now,
            similarTrackKeys = similarTrackKeys,
            similarArtistNames = similarArtistNames,
            userTopGenres = userTopGenres,
            genresByArtist = genresByArtist,
            sessionSkipPenalties = emptyMap(),
            count = count,
            discoveryRatio = smartCfg.discoveryRatio,
            mmrLambda = smartCfg.mmrLambda,
            halfLifeDays = smartCfg.halfLifeDays,
          )

        val resolvedSongs =
          if (finalSongs.size >= 5) {
            finalSongs
          } else {
            // Fallback to local items if needed
            val localFallbackItems =
              eligibleSeeds
                .filter { it.videoId != null }
                .take(count)
                .map { stats ->
                  SongItem(
                    id = stats.videoId!!,
                    title = stats.title,
                    artists =
                      listOf(com.music.innertube.models.Artist(name = stats.artist, id = null)),
                    album = null,
                    duration = null,
                    thumbnail = stats.artworkUrl.orEmpty(),
                  )
                }
            (finalSongs + localFallbackItems).distinctBy { it.id }.take(count)
          }

        if (resolvedSongs.isEmpty()) {
          return@withContext super.generate(count)
        }

        val playlistId = "local_taste_${System.currentTimeMillis()}"
        val playlistName = "Taste Mix (${timeOfDay.replaceFirstChar { it.uppercase() }})"

        if (database == null && !allowNullDatabaseForTesting) {
          return@withContext Result.failure(
            IllegalStateException("Database not available to persist playlist"),
          )
        }

        persistPlaylist(playlistId, playlistName, resolvedSongs)

        Result.success(playlistId)
      } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Timber.e(e, "RecommendationEngine generation failed, attempting local fallback")
        super.generate(count)
      }
    }

  /**
   * Lightweight, playlist-free candidate generator for live Smart Shuffle mid-queue injection.
   *
   * Blends current queue seeds, historical `song_play_stats` / `event` backfill, YouTube Music
   * related tracks, and Last.fm similarity signals with exponential time decay, Laplace-smoothed
   * skip ratios, normalized ~70% discovery / ~30% familiar pools, and MMR diversity selection.
   */
  suspend fun suggestForQueue(
    seeds: List<QueueSeed>,
    excludeMediaIds: Set<String>,
    excludeTrackKeys: Set<String>,
    sessionSkipPenalties: Map<String, Float> = emptyMap(),
    count: Int = 6,
    discoveryRatio: Float? = null,
    listenBrainzToken: String? = null,
  ): List<SongItem> =
    withContext(Dispatchers.IO) {
      if (count <= 0) return@withContext emptyList()
      try {
        val smartCfg = echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.current.smartShuffle
        val effectiveDiscoveryRatio =
          when {
            discoveryRatio != null ->
              discoveryRatio.coerceIn(smartCfg.discoveryMin, smartCfg.discoveryMax)
            smartCfg.enableAdaptiveDiscovery && smartShuffleFeedbackStore != null ->
              smartShuffleFeedbackStore.effectiveDiscoveryRatio(smartCfg)
            else -> smartCfg.discoveryRatio
          }
        val now = System.currentTimeMillis()
        val timeOfDay = currentTimeOfDay()
        val exclusions =
          runCatching { recommendationExclusionDao.getAll().map { it.trackKey }.toSet() }
            .getOrDefault(emptySet())
        val blockedKeys = exclusions + excludeTrackKeys
        val blockedIds = excludeMediaIds

        val likedKeys =
          runCatching {
              database?.likedSongsByRowIdAsc()?.firstOrNull().orEmpty()
                .map { song ->
                  trackKeyOf(song.song.title, song.artists.joinToString(", ") { it.name })
                }
                .toSet()
            }
            .getOrDefault(emptySet())

        val recentStats =
          runCatching {
              songPlayStatsDao.mostPlayedSince(now - 60L * 86_400_000L, limit = 80).ifEmpty {
                songPlayStatsDao.recentlyPlayed(limit = 30)
              }
            }
            .getOrDefault(emptyList())

        val historySeeds =
          recentStats
            .filter { it.videoId != null && it.trackKey !in exclusions && applyCandidateFilter(it) }
            .sortedByDescending {
              val trackPen = sessionSkipPenalties[it.trackKey] ?: 0f
              val artistPen = sessionSkipPenalties["artist:${it.artist.substringBefore(",").trim().lowercase()}"] ?: 0f
              scoreStatsV2(
                stats = it,
                likedKeys = likedKeys,
                timeOfDay = timeOfDay,
                nowMs = now,
                sessionSkipPenalty = trackPen + artistPen,
                halfLifeDays = smartCfg.halfLifeDays,
              )
            }
            .take(2)
            .map { QueueSeed(it.videoId!!, it.title, it.artist) }

        val activeSeeds = (seeds.take(3) + historySeeds).distinctBy { it.videoId }.take(4)
        if (activeSeeds.isEmpty()) return@withContext emptyList()

        val tasteProfile = runCatching { tasteProfileProvider.get() }.getOrNull()
        val userTopGenres = mutableSetOf<String>()
        tasteProfile?.topGenres?.forEach { userTopGenres.add(it.lowercase()) }
        genresRepository?.let { repo ->
          withTimeoutOrNull(1500L) {
            runCatching { repo.topGenres(12).forEach { userTopGenres.add(it.genre.lowercase()) } }
          }
        }

        val similarTrackKeys = mutableSetOf<String>()
        val similarArtistNames = mutableSetOf<String>()
        val externalCandidates = mutableListOf<SongItem>()
        val localCandidates = mutableListOf<SongItem>()

        coroutineScope {
          val ytJob = async {
            val collected = mutableListOf<SongItem>()
            for (seed in activeSeeds) {
              val nextResult =
                withTimeoutOrNull(4_000L) {
                  runCatching { YouTube.next(WatchEndpoint(videoId = seed.videoId)).getOrNull() }
                    .getOrNull()
                }
              nextResult?.items?.filterIsInstance<SongItem>()?.let { collected.addAll(it) }
              nextResult?.relatedEndpoint?.let { endpoint ->
                withTimeoutOrNull(3_000L) {
                  runCatching { YouTube.related(endpoint).getOrNull()?.songs }.getOrNull()
                }?.let { collected.addAll(it) }
              }
            }
            collected
          }

          val lfmJob = async {
            withTimeoutOrNull(3_500L) {
              val foundTracks = mutableSetOf<String>()
              val foundArtists = mutableSetOf<String>()
              val resolved = mutableListOf<SongItem>()
              for (seed in activeSeeds.take(2)) {
                val leadArtist = seed.artist.substringBefore(",").trim()
                if (leadArtist.isBlank()) continue
                val simTracks =
                  runCatching { lastFmTasteApi.getSimilarTracks(leadArtist, seed.title).getOrNull() }
                    .getOrNull()
                    .orEmpty()
                val simArtists =
                  runCatching { lastFmTasteApi.getSimilarArtists(leadArtist).getOrNull() }
                    .getOrNull()
                    .orEmpty()
                simTracks.forEach { foundTracks.add(trackKeyOf(it.name, it.artist)) }
                simArtists.forEach { foundArtists.add(it.name.trim().lowercase()) }
                for (track in simTracks.take(3)) {
                  val key = trackKeyOf(track.name, track.artist)
                  if (key in blockedKeys) continue
                  val hit =
                    runCatching {
                        YouTube.search(
                            query = "${track.artist} ${track.name}",
                            filter = YouTube.SearchFilter.FILTER_SONG,
                          )
                          .getOrNull()
                          ?.items
                          ?.filterIsInstance<SongItem>()
                          ?.firstOrNull()
                      }
                      .getOrNull()
                  if (hit != null) resolved.add(hit)
                }
              }
              Triple(foundTracks, foundArtists, resolved)
            }
          }

          val lbJob =
            if (smartCfg.enableListenBrainzSignals && listenBrainzTasteApi != null) {
              async {
                withTimeoutOrNull(3_500L) {
                  val foundTracks = mutableSetOf<String>()
                  val foundArtists = mutableSetOf<String>()
                  val resolved = mutableListOf<SongItem>()
                  for (seed in activeSeeds.take(2)) {
                    val leadArtist = seed.artist.substringBefore(",").trim()
                    if (leadArtist.isBlank()) continue
                    val simTracks =
                      runCatching {
                          listenBrainzTasteApi
                            .getSimilarTracks(
                              artist = leadArtist,
                              track = seed.title,
                              userToken = listenBrainzToken,
                              algorithm = smartCfg.listenBrainzAlgorithm,
                            )
                            .getOrNull()
                        }
                        .getOrNull()
                        .orEmpty()
                    val simArtists =
                      runCatching {
                          listenBrainzTasteApi
                            .getSimilarArtists(
                              artist = leadArtist,
                              userToken = listenBrainzToken,
                              algorithm = smartCfg.listenBrainzAlgorithm,
                            )
                            .getOrNull()
                        }
                        .getOrNull()
                        .orEmpty()
                    simTracks.forEach { foundTracks.add(trackKeyOf(it.name, it.artist)) }
                    simArtists.forEach { foundArtists.add(it.name.trim().lowercase()) }
                    for (track in simTracks.take(3)) {
                      val key = trackKeyOf(track.name, track.artist)
                      if (key in blockedKeys) continue
                      val hit =
                        runCatching {
                            YouTube.search(
                                query = "${track.artist} ${track.name}",
                                filter = YouTube.SearchFilter.FILTER_SONG,
                              )
                              .getOrNull()
                              ?.items
                              ?.filterIsInstance<SongItem>()
                              ?.firstOrNull()
                          }
                          .getOrNull()
                      if (hit != null) resolved.add(hit)
                    }
                  }
                  Triple(foundTracks, foundArtists, resolved)
                }
              }
            } else null

          localCandidates.addAll(ytJob.await())
          lfmJob.await()?.let { (tKeys, aNames, resolved) ->
            similarTrackKeys.addAll(tKeys)
            similarArtistNames.addAll(aNames)
            externalCandidates.addAll(resolved)
          }
          lbJob?.await()?.let { (tKeys, aNames, resolved) ->
            similarTrackKeys.addAll(tKeys)
            similarArtistNames.addAll(aNames)
            externalCandidates.addAll(resolved)
          }
        }

        val seenKeys = blockedKeys.toMutableSet()
        val combinedCandidates =
          (externalCandidates + localCandidates)
            .distinctBy { it.id }
            .filter { songItem ->
              if (songItem.id in blockedIds) return@filter false
              val artistName = songItem.artists.joinToString(", ") { it.name }.trim()
              val key = trackKeyOf(songItem.title, artistName)
              val leadKey = "artist:${songItem.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()}"
              if ((sessionSkipPenalties[key] ?: 0f) >= SESSION_EARLY_SKIP_TRACK_PENALTY) {
                return@filter false
              }
              if (key in seenKeys) false
              else {
                seenKeys.add(key)
                leadKey.isNotEmpty()
              }
            }
            .take((count * 6).coerceAtLeast(36))

        if (combinedCandidates.isEmpty()) return@withContext emptyList()

        val candidateKeys = combinedCandidates.map { songItem ->
          val artistName = songItem.artists.joinToString(", ") { it.name }.trim()
          trackKeyOf(songItem.title, artistName)
        }
        val statsByKey =
          runCatching { songPlayStatsDao.findByKeys(candidateKeys).associateBy { it.trackKey } }
            .getOrDefault(emptyMap())

        val distinctArtists =
          combinedCandidates
            .mapNotNull { it.artists.firstOrNull()?.name?.trim()?.takeIf { a -> a.isNotBlank() } }
            .distinct()
        val genresByArtist: Map<String, List<String>> =
          if (genresRepository != null && distinctArtists.isNotEmpty()) {
            withTimeoutOrNull(1500L) {
              coroutineScope {
                distinctArtists
                  .map { artist ->
                    async {
                      val key = "track|${artist.lowercase()}"
                      val genres =
                        runCatching { genresRepository.genresForTrack(key) }.getOrDefault(emptyList())
                      artist.lowercase() to genres
                    }
                  }
                  .map { it.await() }
                  .toMap()
              }
            } ?: emptyMap()
          } else {
            emptyMap()
          }

        val beatVibeBonusById: Map<String, Float> =
          if (smartCfg.enableBeatVibeTieBreaker && database != null && activeSeeds.isNotEmpty()) {
            runCatching {
              val seedBeat = database.beatInfo(activeSeeds.first().videoId)
              if (seedBeat != null && seedBeat.bpm > 0f) {
                val candIds = combinedCandidates.map { it.id }.distinct()
                val candBeats =
                  candIds.chunked(500).flatMap { database.beatInfos(it) }.associateBy { it.songId }
                candIds.associateWith { id ->
                  val cb = candBeats[id]
                  computeBeatVibeBonus(
                    seedBpm = seedBeat.bpm,
                    seedKeyPitchClass = seedBeat.keyPitchClass,
                    seedKeyIsMinor = seedBeat.keyIsMinor,
                    candBpm = cb?.bpm,
                    candKeyPitchClass = cb?.keyPitchClass,
                    candKeyIsMinor = cb?.keyIsMinor,
                  )
                }
              } else {
                emptyMap()
              }
            }.getOrDefault(emptyMap())
          } else {
            emptyMap()
          }

        blendWithMmrRanking(
          combinedCandidates = combinedCandidates,
          statsByKey = statsByKey,
          likedKeys = likedKeys,
          timeOfDay = timeOfDay,
          nowMs = now,
          similarTrackKeys = similarTrackKeys,
          similarArtistNames = similarArtistNames,
          userTopGenres = userTopGenres,
          genresByArtist = genresByArtist,
          sessionSkipPenalties = sessionSkipPenalties,
          count = count,
          discoveryRatio = effectiveDiscoveryRatio,
          mmrLambda = smartCfg.mmrLambda,
          halfLifeDays = smartCfg.halfLifeDays,
          beatVibeBonusById = beatVibeBonusById,
          applySessionCooldown = true,
        )
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        Timber.d(e, "suggestForQueue failed cleanly")
        emptyList()
      }
    }

  private fun blendWithMmrRanking(
    combinedCandidates: List<SongItem>,
    statsByKey: Map<String, SongPlayStatsEntity>,
    likedKeys: Set<String>,
    timeOfDay: String,
    nowMs: Long,
    similarTrackKeys: Set<String>,
    similarArtistNames: Set<String>,
    userTopGenres: Set<String>,
    genresByArtist: Map<String, List<String>>,
    sessionSkipPenalties: Map<String, Float>,
    count: Int,
    discoveryRatio: Float,
    mmrLambda: Float = DEFAULT_MMR_LAMBDA,
    halfLifeDays: Double = DEFAULT_HALF_LIFE_DAYS,
    beatVibeBonusById: Map<String, Float> = emptyMap(),
    applySessionCooldown: Boolean = false,
  ): List<SongItem> {
    data class RawEntry(
      val song: SongItem,
      val rawBase: Float,
      val extBonus: Float,
      val penalty: Float,
      val isDiscovery: Boolean,
      val leadArtist: String,
      val allArtists: Set<String>,
      val genres: Set<String>,
    )

    val entries = ArrayList<RawEntry>(combinedCandidates.size)
    for (songItem in combinedCandidates) {
      val artistName = songItem.artists.joinToString(", ") { it.name }.trim()
      val key = trackKeyOf(songItem.title, artistName)
      val leadArtist = songItem.artists.firstOrNull()?.name?.trim()?.lowercase().orEmpty()
      val allArtists = songItem.artists.mapNotNull { it.name.trim().lowercase().takeIf(String::isNotBlank) }.toSet()
      val stats = statsByKey[key]

      // 24h cooldown avoids echoing tracks already heard today during queue injection.
      if (applySessionCooldown && stats != null && stats.lastPlayedAtMillis > 0L && (nowMs - stats.lastPlayedAtMillis) < SESSION_COOLDOWN_MS) {
        continue
      }

      val isDiscovery =
        stats == null ||
          (key !in likedKeys && (nowMs - stats.lastPlayedAtMillis) > 7L * 86_400_000L && stats.playCount == 0)

      val trackPenalty = sessionSkipPenalties[key] ?: 0f
      val artistPenalty = sessionSkipPenalties["artist:$leadArtist"] ?: 0f
      val totalPenalty = (trackPenalty + artistPenalty).coerceAtLeast(0f)

      val rawBase =
        if (stats != null) {
          scoreStatsV2(
            stats = stats,
            likedKeys = likedKeys,
            timeOfDay = timeOfDay,
            nowMs = nowMs,
            sessionSkipPenalty = totalPenalty,
            halfLifeDays = halfLifeDays,
          )
        } else {
          0.5f
        }

      val candidateGenres = genresByArtist[leadArtist].orEmpty().map { it.lowercase() }.toSet()
      val hasGenreIntersection =
        userTopGenres.isNotEmpty() && candidateGenres.any { it in userTopGenres }
      val matchesGenrePref =
        hasGenreIntersection ||
          (userTopGenres.isNotEmpty() &&
            userTopGenres.any { g ->
              val regex = "\\b${Regex.escape(g)}\\b".toRegex(RegexOption.IGNORE_CASE)
              regex.containsMatchIn(songItem.title) || regex.containsMatchIn(artistName)
            })

      val extBonus =
        scoreCandidateWithExternals(
          baseScore = 0f,
          isSimilarTrack = key in similarTrackKeys,
          isSimilarArtist = leadArtist in similarArtistNames || artistName.lowercase() in similarArtistNames,
          matchesTopGenre = hasGenreIntersection,
          matchesGenrePreference = matchesGenrePref,
        )

      entries.add(
        RawEntry(
          song = songItem,
          rawBase = rawBase,
          extBonus = extBonus,
          penalty = totalPenalty,
          isDiscovery = isDiscovery,
          leadArtist = leadArtist,
          allArtists = allArtists,
          genres = candidateGenres,
        ),
      )
    }

    if (entries.isEmpty()) return emptyList()

    val maxExtBonus = SIMILAR_TRACK_BONUS + SIMILAR_ARTIST_BONUS + TAG_MATCH_BONUS + GENRE_MATCH_BONUS
    val discoveryRaw = entries.filter { it.isDiscovery }
    val familiarRaw = entries.filterNot { it.isDiscovery }

    val discoveryNorm = normalizePoolScores(discoveryRaw.map { it.rawBase })
    val familiarNorm = normalizePoolScores(familiarRaw.map { it.rawBase })

    val discoveryCandidates =
      discoveryRaw.mapIndexed { idx, e ->
        val vibeBonus = beatVibeBonusById[e.song.id] ?: 0f
        val relevance =
          (discoveryNorm[idx] * 0.45f + (e.extBonus / maxExtBonus) * 0.55f + vibeBonus - e.penalty * 0.15f)
            .coerceIn(0f, 1f)
        MmrCandidate(
          song = e.song,
          relevance = relevance,
          isDiscovery = true,
          leadArtist = e.leadArtist,
          allArtists = e.allArtists,
          titleStem = normalizeTitleStem(e.song.title),
          genres = e.genres,
        )
      }

    val familiarCandidates =
      familiarRaw.mapIndexed { idx, e ->
        val vibeBonus = beatVibeBonusById[e.song.id] ?: 0f
        val relevance =
          (familiarNorm[idx] * 0.65f + (e.extBonus / maxExtBonus) * 0.35f + vibeBonus - e.penalty * 0.15f)
            .coerceIn(0f, 1f)
        MmrCandidate(
          song = e.song,
          relevance = relevance,
          isDiscovery = false,
          leadArtist = e.leadArtist,
          allArtists = e.allArtists,
          titleStem = normalizeTitleStem(e.song.title),
          genres = e.genres,
        )
      }

    return blendDiscoveryAndFamiliar(
      discovery = discoveryCandidates,
      familiar = familiarCandidates,
      count = count,
      discoveryRatio = discoveryRatio,
      lambda = mmrLambda,
    ).map { it.song }
  }
}
