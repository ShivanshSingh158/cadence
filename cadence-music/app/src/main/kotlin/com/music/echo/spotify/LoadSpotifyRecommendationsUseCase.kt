package com.music.echo.spotify

import android.content.Context
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.constants.BlockedArtistsKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.Artist
import echo.music.iad1tya.db.entities.ArtistEntity
import echo.music.iad1tya.models.SimilarRecommendation
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.SpotifySessionManager
import echo.music.iad1tya.spotify.models.SpotifyHomeFeed
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import echo.music.iad1tya.spotifyimport.SpotifyImportRepository
import echo.music.iad1tya.utils.dataStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Multi-tier Spotify Recommendation Orchestrator (always-on, zero blank state):
 *
 * - **Tier 1:** Spotify GraphQL `home()` feed (Daily Mix, Discover Weekly, Release Radar, daylist,
 *   Jump back in) — lazily hydrates up to 3 priority music playlists with `Semaphore(2)`.
 * - **Tier 2:** Spotify Taste Profile (`topArtists` + `topTracks`, persisted 12h/14d) cross-seeded
 *   into native YouTube Music `artist()` / `next().relatedEndpoint` / `related()` shelves.
 * - **Tier 3:** Opportunistic Spotify REST `GET /v1/recommendations` (24h circuit breaker on
 *   `403`/`404`/`410` so deprecated endpoints never stall or trigger 429 storms).
 *
 * All results pass through [RecommendationRanker] (blocked artists, explicit/video filters,
 * cross-shelf deduplication, and artist diversity caps).
 */
@Singleton
class LoadSpotifyRecommendationsUseCase
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val spotifyImportRepository: SpotifyImportRepository,
  private val database: MusicDatabase,
  private val spotifyPlaybackResolver: SpotifyPlaybackResolver,
) {
  private val circuitBreaker by lazy { RecommendationCircuitBreaker(context) }
  private val tasteCache by lazy {
    SpotifyTasteCache(context).also { spotifyPlaybackResolver.attachPersistentCache(it) }
  }
  private val quickTilesCache by lazy { SpotifyQuickTilesCache(context) }
  private val homeSectionsCache by lazy { SpotifyHomeSectionsCache(context) }
  private val playlistHydrateSemaphore = Semaphore(2)

  private val _homeSections = MutableStateFlow<List<SpotifyHomeFeedSection>>(emptyList())
  val homeSections: StateFlow<List<SpotifyHomeFeedSection>> = _homeSections.asStateFlow()

  private val _isHomeCacheStale = MutableStateFlow(false)
  val isHomeCacheStale: StateFlow<Boolean> = _isHomeCacheStale.asStateFlow()

  private val _greeting = MutableStateFlow<String?>(null)
  val greeting: StateFlow<String?> = _greeting.asStateFlow()

  private val _podcastSections = MutableStateFlow<List<SpotifyHomeFeedSection>>(emptyList())
  val podcastSections: StateFlow<List<SpotifyHomeFeedSection>> = _podcastSections.asStateFlow()

  private val _followedArtists = MutableStateFlow<List<SpotifyHomeFeedItem.Artist>>(emptyList())
  val followedArtists: StateFlow<List<SpotifyHomeFeedItem.Artist>> = _followedArtists.asStateFlow()

  private val _recentTracks =
    MutableStateFlow<List<echo.music.iad1tya.spotify.models.SpotifyTrack>>(emptyList())
  val recentTracks: StateFlow<List<echo.music.iad1tya.spotify.models.SpotifyTrack>> =
    _recentTracks.asStateFlow()

  private val _quickTilesFlow =
    MutableStateFlow<List<echo.music.iad1tya.ui.screens.home.HomeQuickTile>>(emptyList())
  val quickTilesFlow: StateFlow<List<echo.music.iad1tya.ui.screens.home.HomeQuickTile>> =
    _quickTilesFlow.asStateFlow()

  fun resetHomeCircuitBreakers() {
    circuitBreaker.reset(RecommendationCircuitBreaker.ENDPOINT_HOME_GQL)
    circuitBreaker.reset(RecommendationCircuitBreaker.ENDPOINT_BROWSE_ALL)
    circuitBreaker.reset(RecommendationCircuitBreaker.ENDPOINT_BROWSE_PAGE)
    _isHomeCacheStale.value = false
  }

  fun clearHomeSections() {
    _homeSections.value = emptyList()
    _isHomeCacheStale.value = false
    _greeting.value = null
    _podcastSections.value = emptyList()
    _followedArtists.value = emptyList()
    _recentTracks.value = emptyList()
    _quickTilesFlow.value = emptyList()
  }

  suspend operator fun invoke(
    hideExplicit: Boolean,
    fromTimeStamp: Long,
    hideVideoSongs: Boolean = false,
  ): List<SimilarRecommendation>? =
    withContext(Dispatchers.IO) {
      val session = spotifyImportRepository.restoreSession()
      if (!session.isAuthenticated) {
        clearHomeSections()
        SpotifyRecommendationDiagnostics.updateAuthHealth(SpotifyAuthHealth.DISCONNECTED)
        return@withContext null
      }

      val activeSession = SpotifySessionManager.getSession(context)
      val accountKey =
        activeSession?.spDc?.takeIf { it.isNotBlank() }?.let { tasteCache.accountKeyFor(it) }
          ?: "default"
      val blockedArtistsRaw =
        context.dataStore.data.first()[BlockedArtistsKey] ?: emptySet()

      val shelves = mutableListOf<SimilarRecommendation>()
      val tiersUsed = mutableListOf<String>()
      var lastError: String? = null

      // Ensure fresh access token before Tier 1/2
      SpotifySessionManager.getValidAccessToken(context)

      // ── Tier 1: Spotify GraphQL home() feed (primary, non-deprecated) ──────────────────────────
      var homeFeed: SpotifyHomeFeed? = null
      var homeSectionsLoaded = false
      if (circuitBreaker.canAttempt(RecommendationCircuitBreaker.ENDPOINT_HOME_GQL)) {
        val homeResult = executeWithTokenRetry { Spotify.home(sectionItemsLimit = 50) }
        homeFeed = homeResult.getOrNull()
        if (homeFeed != null && homeFeed.sections.isNotEmpty()) {
          circuitBreaker.recordSuccess(RecommendationCircuitBreaker.ENDPOINT_HOME_GQL)
          _greeting.value = homeFeed.greeting?.trim()?.takeIf { it.isNotBlank() }
          val freshTiles = quickTilesCache.writeFromHomeFeed(accountKey, homeFeed)
          if (freshTiles.isNotEmpty()) {
            _quickTilesFlow.value = freshTiles
          }
          // Podcasts tab is strictly YouTube / RSS only (do not route Spotify podcast shelves into it).
          val recentPlayItems =
            if (circuitBreaker.canAttempt(RecommendationCircuitBreaker.ENDPOINT_RECENTLY_PLAYED)) {
              val rpResult = executeWithTokenRetry { Spotify.recentlyPlayed(limit = 20) }
              val rpItems = rpResult.getOrNull()?.items.orEmpty().map { it.track }.distinctBy { it.id }
              if (rpItems.isNotEmpty()) {
                circuitBreaker.recordSuccess(RecommendationCircuitBreaker.ENDPOINT_RECENTLY_PLAYED)
              } else {
                rpResult.exceptionOrNull()?.let { err ->
                  if (err !is CancellationException) {
                    circuitBreaker.recordFailure(RecommendationCircuitBreaker.ENDPOINT_RECENTLY_PLAYED, err)
                  }
                }
              }
              rpItems
            } else {
              emptyList()
            }
          if (recentPlayItems.isNotEmpty()) {
            _recentTracks.value = recentPlayItems
          }
          var musicSections = SpotifyHomeSectionsCache.filterMusicSections(homeFeed.sections)
          val hasNewReleases =
            musicSections.any { sec ->
              val lower = sec.title.orEmpty().lowercase()
              lower.contains("new release") || lower.contains("latest release")
            }
          val extraSections = mutableListOf<SpotifyHomeFeedSection>()
          if (!hasNewReleases) {
            val releases =
              runCatching {
                executeWithTokenRetry {
                  Spotify.newReleases(limit = 24, offset = 0, includeSingles = true)
                }
                  .getOrNull()
                  ?.albums
                  ?.items
                  .orEmpty()
              }.getOrDefault(emptyList())
            if (releases.isNotEmpty()) {
              extraSections +=
                SpotifyHomeFeedSection(
                  sectionUri = "cadence:spotify:new_releases",
                  title = "New releases from Spotify",
                  typename = "SpotifyNewReleasesSection",
                  totalCount = releases.size,
                  items =
                    releases.map { album ->
                      SpotifyHomeFeedItem.Album(
                        uri = album.uri ?: "spotify:album:${album.id}",
                        id = album.id,
                        name = album.name,
                        albumType = album.albumType,
                        artists = album.artists,
                        imageUrl = album.images.firstOrNull()?.url,
                      )
                    },
                )
            }
          }
          val followed =
            runCatching {
              executeWithTokenRetry { Spotify.myArtists(limit = 30, offset = 0) }
                .getOrNull()
                ?.items
                .orEmpty()
            }.getOrDefault(emptyList())
          if (followed.isNotEmpty()) {
            val followedItems =
              followed.map { artist ->
                SpotifyHomeFeedItem.Artist(
                  uri = artist.uri ?: "spotify:artist:${artist.id}",
                  id = artist.id,
                  name = artist.name,
                  imageUrl = artist.images.firstOrNull()?.url,
                )
              }
            _followedArtists.value = followedItems
            extraSections +=
              SpotifyHomeFeedSection(
                sectionUri = "cadence:spotify:following_artists",
                title = "Following on Spotify",
                typename = "SpotifyFollowingArtistsSection",
                totalCount = followedItems.size,
                items = followedItems,
              )
          }
          if (extraSections.isNotEmpty()) {
            musicSections = SpotifyHomeSectionsCache.filterMusicSections(musicSections + extraSections)
          }
          if (musicSections.isNotEmpty()) {
            homeSectionsCache.writeSections(
              accountKey = accountKey,
              sections = musicSections,
              source = "home_gql",
              greeting = _greeting.value,
            )
            _homeSections.value = musicSections
            _isHomeCacheStale.value = false
            homeSectionsLoaded = true
          }
          val tier1Shelves = hydrateHomeFeedShelves(homeFeed, hideExplicit)
          if (tier1Shelves.isNotEmpty()) {
            shelves.addAll(tier1Shelves)
            tiersUsed.add("T1:HomeGQL")
          }
        } else {
          val err = homeResult.exceptionOrNull()
          lastError = err?.message
          if (err != null && err !is CancellationException) {
            circuitBreaker.recordFailure(RecommendationCircuitBreaker.ENDPOINT_HOME_GQL, err)
            if ((err as? Spotify.SpotifyException)?.statusCode == 412) {
              Timber.tag(TAG).w("Spotify home() hash expired (412) — invoking fallback home sections")
              Spotify.onHashExpired?.invoke("home")
            }
          }
        }
      }

      // Hash-safe fallback: if Spotify.home() is unavailable or returned 412 (rotated GQL hash),
      // keep showing any existing real `home_gql` cache instead of clobbering it with static library
      // playlists; only use fallback sections when no usable `home_gql` cache exists.
      if (!homeSectionsLoaded) {
        val existingCached = homeSectionsCache.read(accountKey)
        if (
          existingCached != null &&
          existingCached.source == "home_gql" &&
          existingCached.isUsable()
        ) {
          _homeSections.value = existingCached.sections.map { it.toModel() }
          val ageMs = System.currentTimeMillis() - existingCached.updatedAtMs
          _isHomeCacheStale.value = ageMs > 2L * 60 * 60 * 1000L
        } else {
          val fallbackSections = buildFallbackHomeSections()
          if (fallbackSections.isNotEmpty()) {
            homeSectionsCache.writeSections(accountKey, fallbackSections, source = "fallback_library")
            _homeSections.value = fallbackSections
            _isHomeCacheStale.value = true
            if (tiersUsed.isEmpty()) tiersUsed.add("T1b:FallbackSections")
          }
        }
      }

      // ── Tier 2: Spotify Taste Profile -> YouTube Music Cross-Seeding (always works!) ──────────
      if (shelves.size < MIN_TARGET_SHELVES) {
        val profile = loadOrRefreshTasteProfile(accountKey, homeFeed)
        if (profile != null && profile.isUsable()) {
          val tier2Shelves = buildYoutubeShelvesFromSpotifyTaste(profile, hideExplicit, hideVideoSongs)
          if (tier2Shelves.isNotEmpty()) {
            shelves.addAll(tier2Shelves)
            tiersUsed.add("T2:TasteToYT")
          }
        }
      }

      // ── Tier 3: Opportunistic Spotify REST /v1/recommendations (24h CB on 403/404) ────────────
      if (
        shelves.size < MIN_TARGET_SHELVES &&
          circuitBreaker.canAttempt(RecommendationCircuitBreaker.ENDPOINT_REST_RECS)
      ) {
        val tier3 = loadRestRecommendations(fromTimeStamp, hideExplicit)
        if (tier3.isNotEmpty()) {
          shelves.addAll(tier3)
          tiersUsed.add("T3:RestRecs")
        }
      }

      // Persist L2 resolver mappings written during this run
      tasteCache.flushResolverMap()

      val ranked =
        RecommendationRanker.rankAndFilter(
          shelves = shelves,
          blockedArtistsRaw = blockedArtistsRaw,
          hideExplicit = hideExplicit,
          hideVideoSongs = hideVideoSongs,
        )

      SpotifyRecommendationDiagnostics.recordRun(
        tierUsed = tiersUsed.joinToString(" + ").ifBlank { "Fallback:LocalYT" },
        shelfCount = ranked.size,
        lastError = lastError,
        circuits = circuitBreaker.snapshotAll(),
      )

      Timber.tag(TAG).d(
        "Spotify recs finished: tiers=${tiersUsed.joinToString("+")} shelves=${ranked.size}",
      )
      return@withContext ranked.takeIf { it.isNotEmpty() }
    }

  /**
   * Hash-safe fallback when Spotify's GQL `home` persisted query hash rotates (`412`) or fails.
   * Uses independent endpoints (`libraryV3`, `me/top/artists`, `queryWhatsNewFeed`) so Home still
   * displays real Spotify mixes, playlists, artists, and new releases for the signed-in account.
   */
  private suspend fun buildFallbackHomeSections(): List<SpotifyHomeFeedSection> = coroutineScope {
    val playlistsDeferred = async {
      runCatching { executeWithTokenRetry { Spotify.myPlaylists(limit = 30, offset = 0) }.getOrNull()?.items.orEmpty() }
        .getOrDefault(emptyList())
    }
    val topArtistsDeferred = async {
      runCatching { executeWithTokenRetry { Spotify.topArtists(limit = 16, offset = 0) }.getOrNull()?.items.orEmpty() }
        .getOrDefault(emptyList())
    }
    val releasesDeferred = async {
      runCatching { executeWithTokenRetry { Spotify.newReleases(limit = 16, offset = 0) }.getOrNull()?.albums?.items.orEmpty() }
        .getOrDefault(emptyList())
    }

    val playlists = playlistsDeferred.await()
    val topArtists = topArtistsDeferred.await()
    val releases = releasesDeferred.await()

    val sections = mutableListOf<SpotifyHomeFeedSection>()

    val mixKeywords = listOf("daily mix", "discover weekly", "release radar", "daylist", "radio", "mix", "made for")
    val mixPlaylists =
      playlists.filter { pl ->
        val nameLower = pl.name.lowercase()
        val ownerLower = pl.owner?.displayName.orEmpty().lowercase()
        mixKeywords.any { kw -> nameLower.contains(kw) } || ownerLower == "spotify"
      }
    val otherPlaylists = playlists.filterNot { pl -> mixPlaylists.any { it.id == pl.id } }

    fun toFeedPlaylist(pl: echo.music.iad1tya.spotify.models.SpotifyPlaylist) =
      SpotifyHomeFeedItem.Playlist(
        uri = pl.uri ?: "spotify:playlist:${pl.id}",
        id = pl.id,
        name = pl.name,
        description = pl.description,
        format = null,
        totalCount = pl.tracks?.total ?: 0,
        imageUrl = pl.images.firstOrNull()?.url,
        extractedColorHex = null,
        ownerName = pl.owner?.displayName,
        madeForUsername = null,
      )

    if (mixPlaylists.isNotEmpty()) {
      sections += SpotifyHomeFeedSection(
        sectionUri = "cadence:spotify:mixes_and_radios",
        title = "Spotify mixes & radios",
        typename = "FallbackMixesSection",
        totalCount = mixPlaylists.size,
        items = mixPlaylists.map(::toFeedPlaylist),
      )
    }

    if (otherPlaylists.isNotEmpty()) {
      sections += SpotifyHomeFeedSection(
        sectionUri = "cadence:spotify:playlists",
        title = "Your Spotify playlists",
        typename = "FallbackPlaylistsSection",
        totalCount = otherPlaylists.size,
        items = otherPlaylists.map(::toFeedPlaylist),
      )
    }

    if (topArtists.isNotEmpty()) {
      sections += SpotifyHomeFeedSection(
        sectionUri = "cadence:spotify:top_artists",
        title = "Your top artists",
        typename = "FallbackArtistsSection",
        totalCount = topArtists.size,
        items =
          topArtists.map { artist ->
            SpotifyHomeFeedItem.Artist(
              uri = artist.uri ?: "spotify:artist:${artist.id}",
              id = artist.id,
              name = artist.name,
              imageUrl = artist.images.firstOrNull()?.url,
            )
          },
      )
    }

    if (releases.isNotEmpty()) {
      sections += SpotifyHomeFeedSection(
        sectionUri = "cadence:spotify:new_releases",
        title = "New releases from Spotify",
        typename = "FallbackReleasesSection",
        totalCount = releases.size,
        items =
          releases.map { album ->
            SpotifyHomeFeedItem.Album(
              uri = album.uri ?: "spotify:album:${album.id}",
              id = album.id,
              name = album.name,
              albumType = album.albumType,
              artists = album.artists,
              imageUrl = album.images.firstOrNull()?.url,
            )
          },
      )
    }

    sections
  }

  private suspend fun <T> executeWithTokenRetry(block: suspend () -> Result<T>): Result<T> {
    val first = block()
    val ex = first.exceptionOrNull() as? Spotify.SpotifyException
    if (ex?.statusCode == 401) {
      val refreshed = SpotifySessionManager.forceRefreshAccessToken(context)
      if (!refreshed.isNullOrBlank()) {
        return block()
      }
    }
    return first
  }

  private suspend fun hydrateHomeFeedShelves(
    feed: SpotifyHomeFeed,
    hideExplicit: Boolean,
  ): List<SimilarRecommendation> = coroutineScope {
    val priorityKeywords =
      listOf(
        "made for",
        "daily mix",
        "discover weekly",
        "release radar",
        "daylist",
        "jump back in",
        "recommended",
        "more like",
        "mixes",
        "radio",
      )
    val musicPlaylists =
      feed.sections
        .filter { section ->
          !SpotifyHomeSectionsCache.isNonMusicSectionTitle(section.title)
        }
        .sortedByDescending { section ->
          val titleLower = section.title.orEmpty().lowercase()
          if (priorityKeywords.any { kw -> titleLower.contains(kw) }) 1 else 0
        }
        .flatMap { it.items }
        .filterIsInstance<SpotifyHomeFeedItem.Playlist>()
        .distinctBy { it.id }
        .take(MAX_HYDRATED_HOME_PLAYLISTS)

    musicPlaylists
      .map { playlist ->
        async {
          playlistHydrateSemaphore.withPermit {
            try {
              val tracksResult =
                executeWithTokenRetry {
                  Spotify.playlistTracks(playlistId = playlist.id, limit = 16, offset = 0)
                }
              val spotifyTracks =
                tracksResult.getOrNull()?.items.orEmpty().mapNotNull { it.track }.take(12)
              if (spotifyTracks.isEmpty()) return@withPermit null
              val resolved = spotifyPlaybackResolver.resolveAndFilter(spotifyTracks, hideExplicit)
              if (resolved.size < 3) return@withPermit null
              val shelfHeader =
                Artist(
                  artist =
                    ArtistEntity(
                      id = playlist.id,
                      name = playlist.name,
                      thumbnailUrl = playlist.imageUrl,
                    ),
                  songCount = resolved.size,
                )
              SimilarRecommendation(title = shelfHeader, items = resolved)
            } catch (e: CancellationException) {
              throw e
            } catch (e: Exception) {
              Timber.tag(TAG).w("Failed hydrating Spotify home playlist ${playlist.id}: ${e.message}")
              null
            }
          }
        }
      }
      .awaitAll()
      .filterNotNull()
  }

  private suspend fun loadOrRefreshTasteProfile(
    accountKey: String,
    homeFeed: SpotifyHomeFeed?,
  ): SpotifyTasteCache.SpotifyTasteProfile? {
    val cached = tasteCache.readTasteProfile(accountKey)
    if (cached != null && cached.isFresh()) {
      return cached
    }

    val artists = mutableListOf<SpotifyTasteCache.CachedTasteArtist>()
    val tracks = mutableListOf<SpotifyTasteCache.CachedTasteTrack>()
    val homeSeedArtistNames =
      buildList {
        homeFeed
          ?.sections
          ?.flatMap { it.items }
          ?.filterIsInstance<SpotifyHomeFeedItem.Artist>()
          ?.map { it.name }
          ?.let(::addAll)
        homeFeed
          ?.sections
          ?.mapNotNull { sec ->
            val t = sec.title.orEmpty().trim()
            if (t.startsWith("For fans of ", ignoreCase = true)) t.substring(12).trim()
            else null
          }
          ?.filter { it.isNotBlank() }
          ?.let(::addAll)
        _followedArtists.value.map { it.name }.let(::addAll)
      }
        .distinctBy { it.lowercase() }
        .take(16)

    if (circuitBreaker.canAttempt(RecommendationCircuitBreaker.ENDPOINT_TOP_ARTISTS)) {
      val res = executeWithTokenRetry { Spotify.topArtists(timeRange = "short_term", limit = 12) }
      val items = res.getOrNull()?.items.orEmpty()
      if (items.isNotEmpty()) {
        circuitBreaker.recordSuccess(RecommendationCircuitBreaker.ENDPOINT_TOP_ARTISTS)
        artists.addAll(
          items.map {
            SpotifyTasteCache.CachedTasteArtist(
              id = it.id,
              name = it.name,
              thumbnailUrl = it.images?.firstOrNull()?.url,
              source = "short_term",
            )
          },
        )
      } else {
        res.exceptionOrNull()?.let { err ->
          if (err !is CancellationException) {
            circuitBreaker.recordFailure(RecommendationCircuitBreaker.ENDPOINT_TOP_ARTISTS, err)
          }
        }
      }
    }

    if (circuitBreaker.canAttempt(RecommendationCircuitBreaker.ENDPOINT_TOP_TRACKS)) {
      val res = executeWithTokenRetry { Spotify.topTracks(timeRange = "short_term", limit = 15) }
      val items = res.getOrNull()?.items.orEmpty()
      if (items.isNotEmpty()) {
        circuitBreaker.recordSuccess(RecommendationCircuitBreaker.ENDPOINT_TOP_TRACKS)
        tracks.addAll(
          items.map {
            SpotifyTasteCache.CachedTasteTrack(
              id = it.id,
              title = it.name,
              artistName = it.artists.firstOrNull()?.name.orEmpty(),
              durationMs = it.durationMs.toLong(),
              thumbnailUrl = it.album?.images?.firstOrNull()?.url,
              explicit = it.explicit,
            )
          },
        )
      } else {
        res.exceptionOrNull()?.let { err ->
          if (err !is CancellationException) {
            circuitBreaker.recordFailure(RecommendationCircuitBreaker.ENDPOINT_TOP_TRACKS, err)
          }
        }
      }
    }

    if (artists.isNotEmpty() || tracks.isNotEmpty() || homeSeedArtistNames.isNotEmpty()) {
      val updated =
        SpotifyTasteCache.SpotifyTasteProfile(
          accountKey = accountKey,
          updatedAtMs = System.currentTimeMillis(),
          artists = artists.distinctBy { it.name.lowercase() },
          tracks = tracks.distinctBy { it.id },
          homeSeedArtistNames = homeSeedArtistNames,
        )
      tasteCache.writeTasteProfile(updated)
      return updated
    }

    // Fall back to stale persisted taste profile (up to 14 days old)
    return cached?.takeIf { it.isUsable() }
  }

  private suspend fun buildYoutubeShelvesFromSpotifyTaste(
    profile: SpotifyTasteCache.SpotifyTasteProfile,
    hideExplicit: Boolean,
    hideVideoSongs: Boolean,
  ): List<SimilarRecommendation> = coroutineScope {
    val result = mutableListOf<SimilarRecommendation>()

    val seedArtistNames =
      (profile.artists.map { it.name to it.thumbnailUrl } +
          profile.homeSeedArtistNames.map { it to null })
        .distinctBy { it.first.trim().lowercase() }
        .shuffled()
        .take(3)

    val artistDeferreds =
      seedArtistNames.map { (name, thumb) ->
        async {
          try {
            val ytArtist =
              YouTube.search(name, YouTube.SearchFilter.FILTER_ARTIST, setLogin = false)
                .getOrNull()
                ?.items
                ?.filterIsInstance<com.music.innertube.models.ArtistItem>()
                ?.firstOrNull() ?: return@async null
            val page = YouTube.artist(ytArtist.id).getOrNull() ?: return@async null
            val items = mutableListOf<YTItem>()
            page.sections.takeLast(3).forEach { section -> items += section.items }
            val filtered =
              items
                .distinctBy { it.id }
                .filter { (!hideExplicit || !it.explicit) && (!hideVideoSongs || it !is SongItem || !it.isVideoSong) }
                .shuffled()
                .take(12)
            if (filtered.isEmpty()) return@async null
            val header =
              Artist(
                artist =
                  ArtistEntity(
                    id = ytArtist.id,
                    name = name,
                    thumbnailUrl = thumb ?: ytArtist.thumbnail,
                  ),
                songCount = filtered.size,
              )
            SimilarRecommendation(title = header, items = filtered)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            null
          }
        }
      }

    val seedTracks = profile.tracks.shuffled().take(2)
    val trackDeferreds =
      seedTracks.map { track ->
        async {
          try {
            val query = "${track.artistName} ${track.title}".trim()
            val ytSong =
              YouTube.search(query, YouTube.SearchFilter.FILTER_SONG, setLogin = false)
                .getOrNull()
                ?.items
                ?.filterIsInstance<SongItem>()
                ?.firstOrNull() ?: return@async null
            val relatedEndpoint =
              YouTube.next(WatchEndpoint(videoId = ytSong.id)).getOrNull()?.relatedEndpoint
                ?: return@async null
            val related = YouTube.related(relatedEndpoint).getOrNull() ?: return@async null
            val items =
              (related.songs.shuffled().take(10) + related.albums.shuffled().take(4))
                .distinctBy { it.id }
                .filter { (!hideExplicit || !it.explicit) && (!hideVideoSongs || it !is SongItem || !it.isVideoSong) }
                .take(12)
            if (items.isEmpty()) return@async null
            val header =
              Artist(
                artist =
                  ArtistEntity(
                    id = ytSong.id,
                    name = "Because you played ${track.title}",
                    thumbnailUrl = track.thumbnailUrl ?: ytSong.thumbnail,
                  ),
                songCount = items.size,
              )
            SimilarRecommendation(title = header, items = items)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            null
          }
        }
      }

    result.addAll(artistDeferreds.awaitAll().filterNotNull())
    result.addAll(trackDeferreds.awaitAll().filterNotNull())
    result
  }

  private suspend fun loadRestRecommendations(
    fromTimeStamp: Long,
    hideExplicit: Boolean,
  ): List<SimilarRecommendation> = coroutineScope {
    val localArtists =
      database
        .mostPlayedArtists(fromTimeStamp, limit = 8)
        .first()
        .filter { it.artist.isYouTubeArtist }
        .shuffled()
        .take(2)

    localArtists
      .map { artist ->
        async {
          try {
            val spotifyArtistId = getSpotifyArtistId(artist.artist.name) ?: return@async null
            val result =
              executeWithTokenRetry {
                Spotify.recommendations(seedArtistIds = listOf(spotifyArtistId), limit = 8)
              }
            val err = result.exceptionOrNull()
            if (err != null && err !is CancellationException) {
              circuitBreaker.recordFailure(RecommendationCircuitBreaker.ENDPOINT_REST_RECS, err)
              return@async null
            }
            val tracks = result.getOrNull()?.tracks.orEmpty()
            if (tracks.isEmpty()) return@async null
            circuitBreaker.recordSuccess(RecommendationCircuitBreaker.ENDPOINT_REST_RECS)
            val resolved = spotifyPlaybackResolver.resolveAndFilter(tracks, hideExplicit)
            if (resolved.isEmpty()) return@async null
            SimilarRecommendation(title = artist, items = resolved)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            circuitBreaker.recordFailure(RecommendationCircuitBreaker.ENDPOINT_REST_RECS, e)
            null
          }
        }
      }
      .awaitAll()
      .filterNotNull()
  }

  private suspend fun getSpotifyArtistId(artistName: String): String? {
    return Spotify.search(artistName, listOf("artist"))
      .getOrNull()
      ?.artists
      ?.items
      ?.firstOrNull()
      ?.id
  }

  companion object {
    private const val TAG = "SpotifyRecs"
    private const val MIN_TARGET_SHELVES = 3
    private const val MAX_HYDRATED_HOME_PLAYLISTS = 3
  }
}
