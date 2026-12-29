package echo.music.iad1tya.musicflow

import android.content.Context
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.filterBlockedArtists
import com.music.innertube.models.filterDislikedSongs
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.DataSaverEnabledKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.MusicFlowHideRecentKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.utils.dataStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber

class MusicFlowOfflineException(cause: Throwable?) : Exception(cause)

data class MusicFlowSignals(
  val filter: MusicFlowCandidateFilter,
  val likedArtists: Set<String>,
)

interface MusicFlowCursor {
  val hasMore: Boolean

  suspend fun next(): List<MusicFlowItem>
}

interface MusicFlowFeedSource {
  suspend fun signals(): MusicFlowSignals

  fun open(nowPlaying: SongItem?, seed: MusicFlowSeed = MusicFlowSeed.Global): MusicFlowCursor

  suspend fun offlineCandidates(): List<MusicFlowItem>
}

@Singleton
class MusicFlowRepository
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val database: MusicDatabase,
  private val spotifyPlaybackResolver: com.music.echo.spotify.SpotifyPlaybackResolver,
) : MusicFlowFeedSource {

  override suspend fun signals(): MusicFlowSignals =
    withContext(Dispatchers.IO) {
      val hideRecent = context.dataStore.data.first()[MusicFlowHideRecentKey] ?: true
      val liked = database.likedSongsByCreateDateAsc().first()
      MusicFlowSignals(
        filter =
          MusicFlowCandidateFilter(
            excludedTrackKeys =
              database.recommendationExclusionDao.getAll().map { it.trackKey }.toSet(),
            hiddenSongIds = database.hiddenFromQuickPicksSongIds().first().toSet(),
            recentSongIds =
              if (hideRecent) {
                database.recentlyPlayedSongs(RECENT_EXCLUSION_LIMIT).first().map { it.id }.toSet()
              } else {
                emptySet()
              },
          ),
        likedArtists = liked.flatMap { song -> song.artists.map { it.id } }.toSet(),
      )
    }

  override fun open(nowPlaying: SongItem?, seed: MusicFlowSeed): MusicFlowCursor =
    when (seed) {
      MusicFlowSeed.Global -> RadioCursor(nowPlaying)
      is MusicFlowSeed.Playlist -> PlaylistExploreCursor(seed)
      is MusicFlowSeed.ArtistSongs -> SeededExploreCursor(seed)
      is MusicFlowSeed.SimilarToArtist -> SeededExploreCursor(seed)
      is MusicFlowSeed.SimilarToSong -> SeededExploreCursor(seed)
    }

  override suspend fun offlineCandidates(): List<MusicFlowItem> =
    withContext(Dispatchers.IO) {
      database
        .downloadedSongsByCreateDateAsc()
        .first()
        .shuffled()
        .map { it.toMusicFlowSongItem() }
        .applyContentFilters()
        .map { MusicFlowItem(it, MusicFlowSource.OFFLINE) }
    }

  private suspend fun List<SongItem>.applyContentFilters(): List<SongItem> {
    val preferences = context.dataStore.data.first()
    val hideVideos =
      (preferences[HideVideoSongsKey] ?: false) || (preferences[DataSaverEnabledKey] ?: false)
    return filterExplicit(preferences[HideExplicitKey] ?: false)
      .filterVideoSongs(hideVideos)
      .filterBlockedArtists()
      .filterDislikedSongs()
  }

  private data class Seed(val song: SongItem, val source: MusicFlowSource)

  private inner class RadioCursor(private val nowPlaying: SongItem?) : MusicFlowCursor {
    private var seeds: ArrayDeque<Seed>? = null
    private var tailEndpoint: WatchEndpoint? = null
    private var tailContinuation: String? = null
    private var tailSource = MusicFlowSource.CATALOG
    private var exhausted = false

    override val hasMore: Boolean
      get() = !exhausted

    override suspend fun next(): List<MusicFlowItem> =
      withContext(Dispatchers.IO) {
        val queue = seeds ?: loadSeeds().also { seeds = it }
        val batch = mutableListOf<List<MusicFlowItem>>()
        var networkFailure: Throwable? = null

        repeat(SEEDS_PER_BATCH) {
          val seed = queue.removeFirstOrNull() ?: return@repeat
          runCatching {
            radio(
              WatchEndpoint(videoId = seed.song.id, playlistId = "RDAMVM${seed.song.id}"),
              null,
            )
          }
            .onSuccess { (songs, endpoint, continuation) ->
              batch += songs.map { MusicFlowItem(it, seed.source) }
              tailEndpoint = endpoint
              tailContinuation = continuation
              tailSource = seed.source
            }
            .onFailure {
              if (it is CancellationException) throw it
              networkFailure = it
              Timber.tag(TAG).w(it, "Radio fetch failed for a Music Flow seed")
            }
        }

        if (batch.isEmpty()) {
          val endpoint = tailEndpoint
          val continuation = tailContinuation
          if (endpoint != null && continuation != null) {
            runCatching { radio(endpoint, continuation) }
              .onSuccess { (songs, nextEndpoint, nextContinuation) ->
                batch += songs.map { MusicFlowItem(it, tailSource) }
                tailEndpoint = nextEndpoint
                tailContinuation = nextContinuation
              }
              .onFailure {
                if (it is CancellationException) throw it
                networkFailure = it
                tailContinuation = null
              }
          }
        }

        if (batch.isEmpty() && networkFailure != null) {
          throw MusicFlowOfflineException(networkFailure)
        }
        if (queue.isEmpty() && tailContinuation == null) exhausted = true
        interleave(batch)
      }

    private suspend fun radio(
      endpoint: WatchEndpoint,
      continuation: String?,
    ): Triple<List<SongItem>, WatchEndpoint, String?> {
      val result = YouTube.next(endpoint, continuation).getOrThrow()
      return Triple(result.items.applyContentFilters(), result.endpoint, result.continuation)
    }

    private suspend fun loadSeeds(): ArrayDeque<Seed> {
      val recent =
        database.recentlyPlayedSongs(SEED_LIMIT).first().map { it.seed(MusicFlowSource.HISTORY) }
      val liked =
        database
          .likedSongsByCreateDateAsc()
          .first()
          .takeLast(LIKED_POOL)
          .shuffled()
          .take(SEED_LIMIT)
          .map { it.seed(MusicFlowSource.LIKED) }
      val quickPicks =
        database.quickPicks().first().take(SEED_LIMIT).map { it.seed(MusicFlowSource.QUICK_PICKS) }
      val personal =
        listOfNotNull(nowPlaying?.let { Seed(it, MusicFlowSource.NOW_PLAYING) }) +
          interleave(listOf(recent, liked, quickPicks))
      val seeds = personal.ifEmpty { catalogSeeds() }
      return ArrayDeque(seeds.distinctBy { it.song.id })
    }

    private suspend fun catalogSeeds(): List<Seed> = runCatching {
      YouTube.home().getOrThrow()
    }
      .getOrNull()
      ?.sections
      ?.flatMap { section -> section.items.filterIsInstance<SongItem>() }
      ?.applyContentFilters()
      ?.take(SEED_LIMIT)
      ?.map { Seed(it, MusicFlowSource.CATALOG) }
      .orEmpty()

    private fun Song.seed(source: MusicFlowSource) = Seed(toMusicFlowSongItem(), source)
  }

  private inner class PlaylistExploreCursor(
    private val seed: MusicFlowSeed.Playlist,
  ) : MusicFlowCursor {
    private var initialLoaded = false
    private var pendingSpotifyTracks = ArrayDeque<echo.music.iad1tya.spotify.models.SpotifyTrack>()
    private var lastPlaylistSongId: String? = seed.fallbackVideoId
    private var tailEndpoint: WatchEndpoint? = null
    private var tailContinuation: String? = null
    private var radioStarted = false
    private var exhausted = false

    override val hasMore: Boolean
      get() = !exhausted

    override suspend fun next(): List<MusicFlowItem> =
      withContext(Dispatchers.IO) {
        if (!initialLoaded) {
          initialLoaded = true
          when (seed.source) {
            MusicFlowSeed.PlaylistSource.SPOTIFY -> loadSpotifyInitial()
            MusicFlowSeed.PlaylistSource.YOUTUBE -> loadYouTubePlaylist()
            MusicFlowSeed.PlaylistSource.LOCAL -> loadLocalPlaylist()
            MusicFlowSeed.PlaylistSource.AUTO_LIKED -> loadAutoLiked()
            MusicFlowSeed.PlaylistSource.AUTO_DOWNLOADED -> loadAutoDownloaded()
          }
        } else if (pendingSpotifyTracks.isNotEmpty()) {
          resolveNextSpotifyBatch()
        } else {
          loadRadioContinuation()
        }
      }

    private var emittedLeadSongId: String? = null

    private suspend fun loadSpotifyInitial(): List<MusicFlowItem> {
      val hideExplicit = context.dataStore.data.first()[HideExplicitKey] ?: false
      val lead = seed.leadTrack

      // Instant song #1 via @Singleton SpotifyPlaybackResolver (L1 RAM + L2 SpotifyTasteCache).
      val instantLeadSong: SongItem? =
        if (lead != null) {
          val synthTrack =
            echo.music.iad1tya.spotify.models.SpotifyTrack(
              id = lead.spotifyTrackId.orEmpty(),
              name = lead.title,
              artists =
                lead.artist.split(",").map { it.trim() }.filter { it.isNotBlank() }
                  .map { echo.music.iad1tya.spotify.models.SpotifySimpleArtist(name = it) },
              album =
                echo.music.iad1tya.spotify.models.SpotifySimpleAlbum(
                  name = lead.album,
                  images =
                    lead.coverUrl?.takeIf { it.isNotBlank() }?.let {
                      listOf(echo.music.iad1tya.spotify.models.SpotifyImage(url = it))
                    }.orEmpty(),
                ),
              durationMs = lead.durationMs,
            )
          if (!lead.youtubeVideoId.isNullOrBlank()) {
            SongItem(
              id = lead.youtubeVideoId,
              title = lead.title,
              artists =
                lead.artist.split(",").map { it.trim() }.filter { it.isNotBlank() }
                  .map { com.music.innertube.models.Artist(name = it, id = null) },
              album = lead.album.takeIf { it.isNotBlank() }?.let { com.music.innertube.models.Album(name = it, id = "") },
              duration = (lead.durationMs / 1000).takeIf { it > 0 },
              thumbnail = lead.coverUrl.orEmpty(),
            )
          } else {
            spotifyPlaybackResolver.resolveTrack(synthTrack, hideExplicit = hideExplicit)
          }
        } else null

      // Cache-first track list (0 ms hit when playlist was already opened/cached!).
      val cachedPlaylist = com.music.echo.spotify.SpotifyPlaylistCache.read(context, seed.playlistId)
      val tracks: List<echo.music.iad1tya.spotify.models.SpotifyTrack> =
        if (cachedPlaylist != null && cachedPlaylist.tracks.isNotEmpty()) {
          cachedPlaylist.tracks
        } else {
          echo.music.iad1tya.spotify.SpotifySessionManager.getValidAccessToken(context)
          val firstAttempt =
            runCatching {
              echo.music.iad1tya.spotify.Spotify.playlistTracks(
                playlistId = seed.playlistId,
                limit = SPOTIFY_PLAYLIST_LIMIT,
                offset = 0,
              ).getOrThrow()
            }
          val fetched =
            firstAttempt.getOrElse { err ->
              if (err is CancellationException) throw err
              // Retry once after forcing a fresh token in case session just rotated.
              Timber.tag(TAG).w(err, "Spotify playlist fetch failed for ${seed.playlistId}, retrying with fresh token")
              runCatching {
                echo.music.iad1tya.spotify.SpotifySessionManager.getValidAccessToken(context)
                echo.music.iad1tya.spotify.Spotify.playlistTracks(
                  playlistId = seed.playlistId,
                  limit = SPOTIFY_PLAYLIST_LIMIT,
                  offset = 0,
                ).getOrThrow()
              }.getOrElse { retryErr ->
                if (retryErr is CancellationException) throw retryErr
                if (instantLeadSong != null) {
                  emittedLeadSongId = instantLeadSong.id
                  lastPlaylistSongId = instantLeadSong.id
                  return listOf(MusicFlowItem(instantLeadSong, MusicFlowSource.CATALOG))
                }
                if (seed.fallbackVideoId != null) return loadRadioContinuation()
                throw MusicFlowOfflineException(retryErr)
              }
            }
          val parsed = fetched.items.mapNotNull { it.track }.filter { it.name.isNotBlank() }
          if (parsed.isNotEmpty()) {
            com.music.echo.spotify.SpotifyPlaylistCache.save(
              context = context,
              playlistId = seed.playlistId,
              title = seed.title,
              coverUrl = seed.coverUrl,
              totalCount = parsed.size,
              tracks = parsed,
            )
          }
          parsed
        }

      val leadSpotifyId = lead?.spotifyTrackId?.takeIf { it.isNotBlank() }
      val remaining =
        tracks.filterNot { tr -> leadSpotifyId != null && tr.id == leadSpotifyId }
      val ordered = if (seed.shuffle) remaining.shuffled() else remaining
      pendingSpotifyTracks = ArrayDeque(ordered)

      if (instantLeadSong != null) {
        emittedLeadSongId = instantLeadSong.id
        lastPlaylistSongId = instantLeadSong.id
        return listOf(MusicFlowItem(instantLeadSong, MusicFlowSource.CATALOG))
      }

      val resolved = resolveNextSpotifyBatch()
      if (resolved.isEmpty() && seed.fallbackVideoId != null) {
        return loadRadioContinuation()
      }
      return resolved
    }

    private suspend fun resolveNextSpotifyBatch(): List<MusicFlowItem> {
      val batch = mutableListOf<echo.music.iad1tya.spotify.models.SpotifyTrack>()
      repeat(SPOTIFY_RESOLVE_BATCH_SIZE) {
        pendingSpotifyTracks.removeFirstOrNull()?.let(batch::add)
      }
      if (batch.isEmpty()) return emptyList()
      val hideExplicit = context.dataStore.data.first()[HideExplicitKey] ?: false
      val songs =
        coroutineScope {
          batch.map { tr ->
            async(Dispatchers.IO) {
              spotifyPlaybackResolver.resolveTrack(tr, hideExplicit = hideExplicit)
            }
          }.awaitAll().filterNotNull()
        }
          .filterNot { it.id == emittedLeadSongId }
          .distinctBy { it.id }
          .applyContentFiltersMixVideos()
      songs.lastOrNull()?.id?.let { lastPlaylistSongId = it }
      return songs.map { MusicFlowItem(it, MusicFlowSource.CATALOG) }
    }

    private suspend fun loadYouTubePlaylist(): List<MusicFlowItem> {
      val cleanId = seed.playlistId.removePrefix("VL")
      val songs =
        runCatching {
          val page = YouTube.playlist(cleanId).getOrThrow()
          if (page.songs.isNotEmpty()) {
            page.songs
          } else if (cleanId.startsWith("OLAK5uy_")) {
            YouTube.album(cleanId).getOrNull()?.songs.orEmpty()
          } else {
            emptyList()
          }
        }.getOrElse { err ->
          if (err is CancellationException) throw err
          Timber.tag(TAG).w(err, "YouTube playlist fetch failed for $cleanId")
          if (seed.fallbackVideoId != null) return loadRadioContinuation()
          throw MusicFlowOfflineException(err)
        }
      val ordered = (if (seed.shuffle) songs.shuffled() else songs).distinctBy { it.id }
      val filtered = ordered.applyContentFiltersMixVideos()
      filtered.lastOrNull()?.id?.let { lastPlaylistSongId = it }
      if (filtered.isEmpty() && seed.fallbackVideoId != null) {
        return loadRadioContinuation()
      }
      return filtered.map { MusicFlowItem(it, MusicFlowSource.CATALOG) }
    }

    private suspend fun loadLocalPlaylist(): List<MusicFlowItem> {
      val songs =
        runCatching { database.playlistSongs(seed.playlistId).first() }
          .getOrDefault(emptyList())
          .map { it.song.toMusicFlowSongItem() }
      val ordered = (if (seed.shuffle) songs.shuffled() else songs).distinctBy { it.id }
      ordered.lastOrNull()?.id?.let { lastPlaylistSongId = it }
      return ordered.map { MusicFlowItem(it, MusicFlowSource.OFFLINE) }
    }

    private suspend fun loadAutoLiked(): List<MusicFlowItem> {
      val songs =
        runCatching { database.likedSongsByCreateDateAsc().first() }
          .getOrDefault(emptyList())
          .map { it.toMusicFlowSongItem() }
      val ordered = (if (seed.shuffle) songs.shuffled() else songs).distinctBy { it.id }
      ordered.lastOrNull()?.id?.let { lastPlaylistSongId = it }
      return ordered.map { MusicFlowItem(it, MusicFlowSource.LIKED) }
    }

    private suspend fun loadAutoDownloaded(): List<MusicFlowItem> {
      val songs =
        runCatching { database.downloadedSongsByCreateDateAsc().first() }
          .getOrDefault(emptyList())
          .map { it.toMusicFlowSongItem() }
      val ordered = (if (seed.shuffle) songs.shuffled() else songs).distinctBy { it.id }
      ordered.lastOrNull()?.id?.let { lastPlaylistSongId = it }
      return ordered.map { MusicFlowItem(it, MusicFlowSource.OFFLINE) }
    }

    private suspend fun loadRadioContinuation(): List<MusicFlowItem> {
      val result =
        if (!radioStarted) {
          val seedVideoId = lastPlaylistSongId?.takeIf { it.isNotBlank() } ?: run {
            exhausted = true
            return emptyList()
          }
          radioStarted = true
          runCatching {
            YouTube.next(
              WatchEndpoint(videoId = seedVideoId, playlistId = "RDAMVM$seedVideoId"),
              null,
            ).getOrThrow()
          }.getOrElse { err ->
            if (err is CancellationException) throw err
            exhausted = true
            return emptyList()
          }
        } else {
          val endpoint = tailEndpoint
          val continuation = tailContinuation
          if (endpoint == null || continuation == null) {
            exhausted = true
            return emptyList()
          }
          runCatching { YouTube.next(endpoint, continuation).getOrThrow() }
            .getOrElse { err ->
              if (err is CancellationException) throw err
              tailContinuation = null
              exhausted = true
              return emptyList()
            }
        }
      tailEndpoint = result.endpoint
      tailContinuation = result.continuation
      if (result.continuation == null) exhausted = true
      return result.items
        .applyContentFiltersMixVideos()
        .distinctBy { it.id }
        .map { MusicFlowItem(it, MusicFlowSource.CATALOG) }
    }

    private suspend fun List<SongItem>.applyContentFiltersMixVideos(): List<SongItem> {
      val preferences = context.dataStore.data.first()
      return filterExplicit(preferences[HideExplicitKey] ?: false)
        .filterBlockedArtists()
        .filterDislikedSongs()
    }
  }

  private inner class SeededExploreCursor(
    private val seed: MusicFlowSeed,
  ) : MusicFlowCursor {
    private var initialLoaded = false
    private var tailEndpoint: WatchEndpoint? = null
    private var tailContinuation: String? = null
    private var exhausted = false

    override val hasMore: Boolean
      get() = !exhausted

    override suspend fun next(): List<MusicFlowItem> =
      withContext(Dispatchers.IO) {
        if (!initialLoaded) {
          initialLoaded = true
          when (seed) {
            is MusicFlowSeed.ArtistSongs -> loadArtistSongs(seed)
            is MusicFlowSeed.SimilarToArtist -> loadSimilarToArtist(seed)
            is MusicFlowSeed.SimilarToSong -> loadSimilarToSong(seed)
            is MusicFlowSeed.Playlist,
            MusicFlowSeed.Global -> emptyList()
          }
        } else {
          val endpoint = tailEndpoint
          val continuation = tailContinuation
          if (endpoint == null || continuation == null) {
            exhausted = true
            return@withContext emptyList()
          }
          runCatching { YouTube.next(endpoint, continuation).getOrThrow() }
            .fold(
              onSuccess = { result ->
                tailEndpoint = result.endpoint
                tailContinuation = result.continuation
                if (result.continuation == null) exhausted = true
                result.items
                  .applyContentFiltersMixVideos()
                  .map { MusicFlowItem(it, MusicFlowSource.CATALOG) }
              },
              onFailure = {
                if (it is CancellationException) throw it
                tailContinuation = null
                exhausted = true
                emptyList()
              },
            )
        }
      }

    private suspend fun loadArtistSongs(seed: MusicFlowSeed.ArtistSongs): List<MusicFlowItem> {
      val fromArtist =
        seed.artistId?.takeIf { it.isNotBlank() }?.let { id ->
          runCatching { YouTube.artist(id).getOrNull() }.getOrNull()
            ?.sections
            ?.flatMap { it.items }
            ?.filterIsInstance<SongItem>()
            .orEmpty()
            .applyContentFiltersMixVideos()
        }.orEmpty()

      val seedVideoId = fromArtist.firstOrNull()?.id ?: seed.fallbackVideoId
      val radioItems =
        seedVideoId?.let { vid ->
          runCatching {
            YouTube.next(WatchEndpoint(videoId = vid, playlistId = "RDAMVM$vid"), null).getOrNull()
          }.getOrNull()?.also { res ->
            tailEndpoint = res.endpoint
            tailContinuation = res.continuation
          }?.items.orEmpty().applyContentFiltersMixVideos()
        }.orEmpty()

      val matchingArtistRadio =
        radioItems.filter { item ->
          item.artists.any { a ->
            (seed.artistId != null && a.id == seed.artistId) ||
              a.name.equals(seed.artistName, ignoreCase = true)
          }
        }
      val otherRadio = radioItems - matchingArtistRadio.toSet()
      val merged = (fromArtist + matchingArtistRadio + otherRadio).distinctBy { it.id }
      if (tailContinuation == null) exhausted = true
      return merged.map { MusicFlowItem(it, MusicFlowSource.CATALOG) }
    }

    private suspend fun loadSimilarToArtist(
      seed: MusicFlowSeed.SimilarToArtist,
    ): List<MusicFlowItem> {
      val seedVideoId =
        seed.fallbackVideoId
          ?: seed.artistId?.takeIf { it.isNotBlank() }?.let { id ->
            runCatching { YouTube.artist(id).getOrNull() }.getOrNull()
              ?.sections
              ?.flatMap { it.items }
              ?.filterIsInstance<SongItem>()
              ?.firstOrNull()
              ?.id
          }
          ?: return emptyList<MusicFlowItem>().also { exhausted = true }

      val result =
        runCatching {
          YouTube.next(WatchEndpoint(videoId = seedVideoId, playlistId = "RDAMVM$seedVideoId"), null)
            .getOrThrow()
        }.getOrElse {
          if (it is CancellationException) throw it
          exhausted = true
          throw MusicFlowOfflineException(it)
        }
      tailEndpoint = result.endpoint
      tailContinuation = result.continuation
      if (result.continuation == null) exhausted = true

      val filtered = result.items.applyContentFiltersMixVideos()
      val otherArtists =
        filtered.filter { item ->
          item.artists.none { a ->
            (seed.artistId != null && a.id == seed.artistId) ||
              a.name.equals(seed.artistName, ignoreCase = true)
          }
        }
      val sameArtist = filtered - otherArtists.toSet()
      return (otherArtists + sameArtist).distinctBy { it.id }
        .map { MusicFlowItem(it, MusicFlowSource.CATALOG) }
    }

    private suspend fun loadSimilarToSong(seed: MusicFlowSeed.SimilarToSong): List<MusicFlowItem> {
      val result =
        runCatching {
          YouTube.next(
            WatchEndpoint(videoId = seed.videoId, playlistId = "RDAMVM${seed.videoId}"),
            null,
          ).getOrThrow()
        }.getOrElse {
          if (it is CancellationException) throw it
          exhausted = true
          throw MusicFlowOfflineException(it)
        }
      tailEndpoint = result.endpoint
      tailContinuation = result.continuation
      if (result.continuation == null) exhausted = true
      return result.items
        .applyContentFiltersMixVideos()
        .distinctBy { it.id }
        .map { MusicFlowItem(it, MusicFlowSource.CATALOG) }
    }

    /**
     * Explore For You intentionally mixes both songs and music videos while still respecting
     * explicit, blocked-artist, and disliked-song filters.
     */
    private suspend fun List<SongItem>.applyContentFiltersMixVideos(): List<SongItem> {
      val preferences = context.dataStore.data.first()
      return filterExplicit(preferences[HideExplicitKey] ?: false)
        .filterBlockedArtists()
        .filterDislikedSongs()
    }
  }

  private companion object {
    const val TAG = "MusicFlowRepository"
    const val SEEDS_PER_BATCH = 2
    const val SEED_LIMIT = 6
    const val LIKED_POOL = 40
    const val RECENT_EXCLUSION_LIMIT = 30
    const val SPOTIFY_PLAYLIST_LIMIT = 50
    const val SPOTIFY_RESOLVE_BATCH_SIZE = 8
  }
}

internal fun <T> interleave(sources: List<List<T>>): List<T> = buildList {
  for (index in 0 until (sources.maxOfOrNull { it.size } ?: 0)) {
    sources.forEach { source -> source.getOrNull(index)?.let { add(it) } }
  }
}
