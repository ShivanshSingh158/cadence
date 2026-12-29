package echo.music.iad1tya.viewmodels

import android.content.Context
import timber.log.Timber
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.echo.spotify.LoadSpotifyRecommendationsUseCase
import com.music.echo.spotify.SpotifyHomeSectionsCache
import com.music.echo.spotify.SpotifyQuickTilesCache
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection
import echo.music.iad1tya.ui.screens.home.HomeQuickTile
import echo.music.iad1tya.ui.screens.home.QuickTileSource
import echo.music.iad1tya.ui.screens.home.QuickTileSpecial
import com.music.innertube.models.ArtistItem
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YTItem
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterPodcasts
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.pages.ExplorePage
import com.music.innertube.pages.HomePage
import com.music.innertube.utils.completed
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.BlockedArtistsKey
import echo.music.iad1tya.constants.DislikedSongsKey
import echo.music.iad1tya.constants.HideExplicitKey
import echo.music.iad1tya.constants.HideVideoSongsKey
import echo.music.iad1tya.constants.HideYoutubeShortsKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.QuickPicks
import echo.music.iad1tya.constants.QuickPicksKey
import echo.music.iad1tya.constants.RecommendationSource
import echo.music.iad1tya.constants.RecommendationSourceKey
import echo.music.iad1tya.constants.ShowHomeCommunityKey
import echo.music.iad1tya.constants.ShowHomeHeroCarouselKey
import echo.music.iad1tya.constants.SongSortType
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.Album
import echo.music.iad1tya.db.entities.LocalItem
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.db.entities.SpeedDialItem
import echo.music.iad1tya.extensions.filterVideoSongs
import echo.music.iad1tya.extensions.toEnum
import echo.music.iad1tya.models.SimilarRecommendation
import echo.music.iad1tya.utils.PodcastProgress
import echo.music.iad1tya.utils.SyncUtils
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.filterQuickPickSongs
import echo.music.iad1tya.utils.get
import echo.music.iad1tya.utils.reportException
import echo.music.iad1tya.utils.selectHeroCarouselSongs
import echo.music.iad1tya.utils.toCarouselSong
import javax.inject.Inject
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

data class DailyDiscoverItem(
  val seed: Song,
  val recommendation: YTItem,
  val relatedEndpoint: BrowseEndpoint?,
)

data class CommunityPlaylistItem(val playlist: PlaylistItem, val songs: List<SongItem>)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel
@Inject
constructor(
  @ApplicationContext val context: Context,
  val database: MusicDatabase,
  val syncUtils: SyncUtils,
  val loadSpotifyRecommendationsUseCase: LoadSpotifyRecommendationsUseCase,
  val spotifyBrowseRepository: echo.music.iad1tya.spotify.SpotifyBrowseRepository,
) : ViewModel() {
  val isRefreshing = MutableStateFlow(false)
  val isLoading = MutableStateFlow(false)
  val isRandomizing = MutableStateFlow(false)

  // Persisted UI state so pressing Back from any playlist/album/artist/mood returns instantly
  // to the exact card & pixel offset with zero empty-frame jump to index 0.
  var lastComposedFeedBlocks: List<echo.music.iad1tya.ui.screens.home.HomeFeedBlock> = emptyList()
  var savedHomeScrollIndex: Int = 0
  var savedHomeScrollOffset: Int = 0
  var hasUserScrolledHome: Boolean = false
  var lastHomeTopBlockKey: String? = null

  private val quickPicksEnum =
    context.dataStore.data
      .map {
        (try {
            it[QuickPicksKey]
          } catch (e: Exception) {
            null
          })
          .toEnum(QuickPicks.QUICK_PICKS)
      }
      .distinctUntilChanged()

  private val quickPicksSource = MutableStateFlow<List<Song>?>(null)
  val dailyDiscover = MutableStateFlow<List<DailyDiscoverItem>?>(null)
  val forgottenFavorites = MutableStateFlow<List<Song>?>(null)
  val keepListening = MutableStateFlow<List<LocalItem>?>(null)
  val similarRecommendations = MutableStateFlow<List<SimilarRecommendation>?>(null)
  val accountPlaylists = MutableStateFlow<List<PlaylistItem>?>(null)
  val homePage = MutableStateFlow<HomePage?>(null)
  val explorePage = MutableStateFlow<ExplorePage?>(null)
  val spotlightRelease =
    MutableStateFlow<echo.music.iad1tya.ui.screens.home.PersonalizedSpotlight?>(null)
  private var spotlightCandidates: List<echo.music.iad1tya.ui.screens.home.PersonalizedSpotlight> =
    emptyList()
  private var spotlightRotationIndex = 0

  val isDataSaverEnabled: StateFlow<Boolean> =
    context.dataStore.data
      .map { prefs -> prefs[echo.music.iad1tya.constants.DataSaverEnabledKey] ?: false }
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

  private val pickedForYouStore by lazy {
    echo.music.iad1tya.ui.screens.home.PickedForYouStore(context)
  }
  private val pickedForYouMutex = Mutex()
  private val inFlightPickedLeadKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())
  private val _pickedForYouItems =
    MutableStateFlow<List<echo.music.iad1tya.ui.screens.home.PickedForYouItem>>(emptyList())
  val pickedForYouItems: StateFlow<List<echo.music.iad1tya.ui.screens.home.PickedForYouItem>> =
    _pickedForYouItems.asStateFlow()
  private val _pickedForYouLeadTracks =
    MutableStateFlow<Map<String, echo.music.iad1tya.ui.screens.home.LeadTrackRef>>(emptyMap())
  val pickedForYouLeadTracks: StateFlow<Map<String, echo.music.iad1tya.ui.screens.home.LeadTrackRef>> =
    _pickedForYouLeadTracks.asStateFlow()
  private val _pickedForYouAwaitingFeed = MutableStateFlow(true)
  val pickedForYouAwaitingFeed: StateFlow<Boolean> = _pickedForYouAwaitingFeed.asStateFlow()
  @Volatile private var pickedForYouState: echo.music.iad1tya.ui.screens.home.PickedForYouPersistedState? = null
  @Volatile var isHomeScrollInProgress: Boolean = false
  @Volatile private var pendingPickedRotationCheck: Boolean = false

  fun onHomeScrollChanged(inProgress: Boolean) {
    isHomeScrollInProgress = inProgress
    if (!inProgress && pendingPickedRotationCheck) {
      pendingPickedRotationCheck = false
      refreshPickedForYouIfDue()
    }
  }

  /**
   * Evaluates the persisted 3-hour pool window and 20-minute deterministic shuffle slot for
   * Home's "Picked for you" shelf. Frame-0 reads SpotifyHomeSectionsCache + readArchive() so real
   * Spotify playlists appear immediately, and NEVER locks onto local Room playlists.
   */
  fun refreshPickedForYouIfDue() {
    if (isHomeScrollInProgress) {
      pendingPickedRotationCheck = true
      return
    }
    viewModelScope.launch(Dispatchers.IO) {
      pickedForYouMutex.withLock {
        if (isHomeScrollInProgress) {
          pendingPickedRotationCheck = true
          return@withLock
        }
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull()
        val spDc = prefs?.get(SpotifySpDcKey).orEmpty()
        val ytCookie = prefs?.get(InnerTubeCookieKey)
        val spotifySignedIn = spDc.isNotBlank()
        val accountKey = pickedForYouStore.accountKeyFor(spDc, ytCookie)
        val rawState =
          pickedForYouState?.takeIf { it.accountKey == accountKey }
            ?: pickedForYouStore.read(accountKey)?.also { pickedForYouState = it }
        // Discard stale v1 or non-Spotify persisted state when signed into Spotify.
        val currentState =
          if (
            rawState != null &&
              (rawState.schemaVersion < echo.music.iad1tya.ui.screens.home.PickedForYouSelector.CURRENT_SCHEMA_VERSION ||
                (spotifySignedIn && rawState.pool.any { it.source != echo.music.iad1tya.ui.screens.home.PickedForYouSource.SPOTIFY }))
          ) {
            null
          } else {
            rawState
          }

        val spAccountKey = if (spotifySignedIn) spotifyHomeSectionsCache.accountKeyFor(spDc) else ""
        val spSections =
          if (spotifySignedIn) {
            spotifyHomeSections.value.ifEmpty {
              spotifyHomeSectionsCache.read(spAccountKey)
                ?.takeIf { it.isUsable() }
                ?.sections
                ?.map { it.toModel() }
                .orEmpty()
            }
          } else {
            emptyList()
          }
        val archivedSpotify =
          if (spotifySignedIn) spotifyHomeSectionsCache.readArchive(spAccountKey)
          else emptyList()
        val hasSpotifyCandidates =
          spSections.any { it.items.any { item -> item is echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Playlist } } ||
            archivedSpotify.isNotEmpty()
        val ytPage = homePage.value
        val hasYtCandidates =
          ytPage?.sections?.any { it.items.any { item -> item is PlaylistItem } } == true
        val hasFreshCandidates = if (spotifySignedIn) hasSpotifyCandidates else hasYtCandidates

        // Exclude every playlist already shown in the 2x4 QuickResume grid (by ID and title).
        val topQuickTiles = quickTiles.value.take(8)
        val excludedIds =
          topQuickTiles.mapNotNullTo(HashSet()) { tile ->
            tile.spotifyPlaylistId?.takeIf { it.isNotBlank() }
              ?: tile.item?.id?.removePrefix("VL")?.takeIf { it.isNotBlank() }
          }
        val excludedNormTitles =
          topQuickTiles.mapNotNullTo(HashSet()) { tile ->
            echo.music.iad1tya.ui.screens.home.HomeFeedComposer.normalizeTitle(tile.title)
              .takeIf { it.isNotBlank() }
          }
        val poolHasQuickResumeDup =
          currentState?.pool?.any { item ->
            item.playlistId.lowercase() in excludedIds.mapTo(HashSet()) { it.lowercase() } ||
              echo.music.iad1tya.ui.screens.home.HomeFeedComposer.normalizeTitle(item.title) in excludedNormTitles
          } == true

        val nowMs = System.currentTimeMillis()
        val rawAction =
          echo.music.iad1tya.ui.screens.home.PickedForYouSelector.evaluateRotation(
            state = currentState,
            nowMs = nowMs,
            hasFreshCandidates = hasFreshCandidates,
            spotifySignedIn = spotifySignedIn,
            hasSpotifyCandidates = hasSpotifyCandidates,
          )
        val action =
          if (poolHasQuickResumeDup && hasFreshCandidates) {
            echo.music.iad1tya.ui.screens.home.PickedForYouRotationAction.REBUILD_POOL
          } else {
            rawAction
          }

        when (action) {
          echo.music.iad1tya.ui.screens.home.PickedForYouRotationAction.KEEP -> {
            if (currentState != null) {
              _pickedForYouItems.value =
                echo.music.iad1tya.ui.screens.home.PickedForYouSelector.orderedPool(
                  currentState,
                  currentState.lastAppliedSlotIndex,
                )
              _pickedForYouLeadTracks.value = currentState.leadTracksByKey
              _pickedForYouAwaitingFeed.value = false
            }
          }
          is echo.music.iad1tya.ui.screens.home.PickedForYouRotationAction.RESHUFFLE_SLOT -> {
            if (currentState != null) {
              val updated =
                currentState.copy(
                  lastAppliedSlotIndex = action.slotIndex,
                  leadTracksByKey =
                    currentState.leadTracksByKey.filterValues { it.slotIndex == action.slotIndex },
                )
              pickedForYouState = updated
              pickedForYouStore.write(updated)
              _pickedForYouItems.value =
                echo.music.iad1tya.ui.screens.home.PickedForYouSelector.orderedPool(
                  updated,
                  action.slotIndex,
                )
              _pickedForYouLeadTracks.value = updated.leadTracksByKey
              _pickedForYouAwaitingFeed.value = false
            }
          }
          echo.music.iad1tya.ui.screens.home.PickedForYouRotationAction.REBUILD_POOL -> {
            if (spotifySignedIn && !hasSpotifyCandidates) {
              // Keep calm fixed-height skeleton until real Spotify playlists arrive; NEVER lock local pool.
              _pickedForYouAwaitingFeed.value = currentState == null
              return@withLock
            }
            val candidateSpIds = buildSet {
              spSections.forEach { sec ->
                sec.items.filterIsInstance<echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Playlist>()
                  .forEach { if (it.id.isNotBlank()) add(it.id) }
              }
              archivedSpotify.forEach { if (it.id.isNotBlank()) add(it.id) }
            }
            val warmIds =
              candidateSpIds.filter { com.music.echo.spotify.SpotifyPlaylistCache.hasCache(context, it) }.toSet()

            val pool =
              echo.music.iad1tya.ui.screens.home.PickedForYouSelector.buildPool(
                spotifySections = spSections,
                ytHomePage = ytPage,
                archivedSpotifyMixes = archivedSpotify,
                warmPlaylistIds = warmIds,
                excludedPlaylistIds = excludedIds,
                excludedNormalizedTitles = excludedNormTitles,
                spotifySignedIn = spotifySignedIn,
                previousPool = currentState?.pool.orEmpty(),
              )
            if (pool.isNotEmpty()) {
              // Surgical stability on QuickResume dup swaps: preserve existing non-overlapping order
              // and cached lead Canvas tracks whenever we are inside the same 3h window.
              val keepWindow =
                poolHasQuickResumeDup &&
                  currentState != null &&
                  nowMs >= currentState.poolWindowStartMs &&
                  (nowMs - currentState.poolWindowStartMs) < echo.music.iad1tya.ui.screens.home.PickedForYouSelector.POOL_WINDOW_MS
              val updated =
                echo.music.iad1tya.ui.screens.home.PickedForYouPersistedState(
                  accountKey = accountKey,
                  poolWindowStartMs = if (keepWindow) currentState!!.poolWindowStartMs else nowMs,
                  lastAppliedSlotIndex = if (keepWindow) currentState!!.lastAppliedSlotIndex else 0L,
                  pool = pool,
                  leadTracksByKey =
                    if (keepWindow) {
                      currentState!!.leadTracksByKey.filterKeys { k -> pool.any { it.key == k } }
                    } else {
                      emptyMap()
                    },
                  schemaVersion = echo.music.iad1tya.ui.screens.home.PickedForYouSelector.CURRENT_SCHEMA_VERSION,
                )
              pickedForYouState = updated
              pickedForYouStore.write(updated)
              _pickedForYouItems.value =
                echo.music.iad1tya.ui.screens.home.PickedForYouSelector.orderedPool(
                  updated,
                  updated.lastAppliedSlotIndex,
                )
              _pickedForYouLeadTracks.value = updated.leadTracksByKey
              _pickedForYouAwaitingFeed.value = false
            } else {
              _pickedForYouAwaitingFeed.value = spotifySignedIn
            }
          }
        }
      }
    }
  }

  /**
   * Resolves direct Spotify Canvas URLs for all visible cards + next 2 lookahead cards,
   * using bounded concurrency so scrolling left/right starts immediately.
   */
  fun resolveLeadTracksForPickedCards(
    items: List<echo.music.iad1tya.ui.screens.home.PickedForYouItem>,
    forceRetryMissingCanvas: Boolean = false,
  ) {
    items.distinctBy { it.key }.forEach { item ->
      resolveLeadTrackForPickedCard(item, forceRetryMissingCanvas = forceRetryMissingCanvas)
    }
  }

  /**
   * Cache-first direct Spotify Canvas resolver for a single portrait card:
   * 1. Reads tracks from [com.music.echo.spotify.SpotifyPlaylistCache] (0 ms!) or fetches live and caches back.
   * 2. Calls direct [echo.music.iad1tya.spotify.Spotify.getCanvas] on up to 5 tracks (concurrency=2)
   *    with zero YouTube search blocking.
   * 3. Stores both direct `canvasUrl` and song `albumArtUrl` inside the active 20m slot.
   */
  fun resolveLeadTrackForPickedCard(
    item: echo.music.iad1tya.ui.screens.home.PickedForYouItem,
    forceRetryMissingCanvas: Boolean = false,
  ) {
    val stateSnapshot = pickedForYouState ?: return
    val slot = stateSnapshot.lastAppliedSlotIndex
    val existing = stateSnapshot.leadTracksByKey[item.key]
    if (
      existing != null &&
        existing.slotIndex == slot &&
        (!forceRetryMissingCanvas || !existing.canvasUrl.isNullOrBlank())
    ) {
      return
    }
    val flightKey = "${item.key}@$slot"
    if (!inFlightPickedLeadKeys.add(flightKey)) return

    viewModelScope.launch(Dispatchers.IO) {
      try {
        val lead: echo.music.iad1tya.ui.screens.home.LeadTrackRef? =
          when (item.source) {
            echo.music.iad1tya.ui.screens.home.PickedForYouSource.SPOTIFY -> {
              val cached = com.music.echo.spotify.SpotifyPlaylistCache.read(context, item.playlistId)
              val rawTracks =
                if (cached != null && cached.tracks.isNotEmpty()) {
                  cached.tracks
                } else {
                  echo.music.iad1tya.spotify.SpotifySessionManager.getValidAccessToken(context)
                  val fetched =
                    runCatching {
                      echo.music.iad1tya.spotify.Spotify.playlistTracks(
                        playlistId = item.playlistId,
                        limit = 15,
                        offset = 0,
                      ).getOrNull()?.items.orEmpty()
                    }.getOrDefault(emptyList())
                      .mapNotNull { it.track }
                      .filter { it.id.isNotBlank() && it.name.isNotBlank() }
                  if (fetched.isNotEmpty()) {
                    com.music.echo.spotify.SpotifyPlaylistCache.save(
                      context = context,
                      playlistId = item.playlistId,
                      title = item.title,
                      coverUrl = item.coverUrl,
                      totalCount = fetched.size,
                      tracks = fetched,
                    )
                  }
                  fetched
                }
              if (rawTracks.isEmpty()) return@launch
              val startOffset =
                ((item.key.hashCode().toLong() xor slot).mod(rawTracks.size.toLong())).toInt()
              val rotated = rawTracks.drop(startOffset) + rawTracks.take(startOffset)
              val candidates = rotated.take(5)

              // Direct Spotify.getCanvas(trackId) with bounded concurrency = 2 (no fuzzy search!).
              val sem = Semaphore(2)
              val canvasResults =
                coroutineScope {
                  candidates.map { tr ->
                    async {
                      sem.withPermit {
                        val url =
                          withTimeoutOrNull(4_000L) {
                            echo.music.iad1tya.spotify.Spotify.getCanvas(tr.id)
                          }?.takeIf { it.isNotBlank() }
                        tr to url
                      }
                    }
                  }.awaitAll()
                }
              val winner = canvasResults.firstOrNull { it.second != null } ?: (candidates.first() to null)
              val chosen = winner.first
              val canvasUrl = winner.second
              echo.music.iad1tya.ui.screens.home.LeadTrackRef(
                spotifyTrackId = chosen.id,
                title = chosen.name,
                artist = chosen.artists.joinToString(", ") { it.name }.trim(),
                album = chosen.album?.name.orEmpty(),
                albumArtUrl = chosen.album?.images?.firstOrNull()?.url ?: item.coverUrl,
                canvasUrl = canvasUrl,
                durationMs = chosen.durationMs,
                slotIndex = slot,
              )
            }
            echo.music.iad1tya.ui.screens.home.PickedForYouSource.YOUTUBE -> {
              val songs =
                runCatching { YouTube.playlist(item.playlistId).getOrNull()?.songs.orEmpty() }
                  .getOrDefault(emptyList())
              val picked =
                songs.getOrNull(
                  ((item.key.hashCode().toLong() xor slot).mod(songs.size.coerceAtLeast(1).toLong())).toInt(),
                ) ?: songs.firstOrNull()
              picked?.let { s ->
                echo.music.iad1tya.ui.screens.home.LeadTrackRef(
                  mediaId = s.id,
                  title = s.title,
                  artist = s.artists.joinToString(", ") { it.name },
                  album = s.album?.name.orEmpty(),
                  albumArtUrl = s.thumbnail,
                  durationMs = (s.duration ?: 0) * 1000,
                  slotIndex = slot,
                )
              }
            }
            else -> null
          }
        if (lead != null) {
          pickedForYouMutex.withLock {
            val latest = pickedForYouState ?: return@withLock
            if (latest.lastAppliedSlotIndex != slot) return@withLock
            val updated = latest.copy(leadTracksByKey = latest.leadTracksByKey + (item.key to lead))
            pickedForYouState = updated
            pickedForYouStore.write(updated)
            _pickedForYouLeadTracks.value = updated.leadTracksByKey
          }
        }
      } finally {
        inFlightPickedLeadKeys.remove(flightKey)
      }
    }
  }
  val communityPlaylists = MutableStateFlow<List<CommunityPlaylistItem>?>(null)
  val selectedChip = MutableStateFlow<HomePage.Chip?>(null)
  private val previousHomePage = MutableStateFlow<HomePage?>(null)

  // Live Spotify Browse hub & unified Home filter pills (Spotify genres -> YT Music chips fallback)
  val spotifyBrowseHub =
    MutableStateFlow<echo.music.iad1tya.spotify.models.SpotifyBrowseHub?>(null)
  val selectedFilterChip =
    MutableStateFlow<echo.music.iad1tya.ui.screens.home.HomeFilterChip?>(null)
  val selectedGenreSections =
    MutableStateFlow<List<SpotifyHomeFeedSection>>(emptyList())
  val selectedGenreSubChips =
    MutableStateFlow<List<echo.music.iad1tya.spotify.models.SpotifySubFilterChip>>(emptyList())
  val selectedGenreSubChip =
    MutableStateFlow<echo.music.iad1tya.spotify.models.SpotifySubFilterChip?>(null)
  val isLoadingGenreFeed = MutableStateFlow(false)
  private var genreFeedJob: kotlinx.coroutines.Job? = null

  private val pillShufflePrefs by lazy {
    context.getSharedPreferences("home_pill_shuffle", Context.MODE_PRIVATE)
  }
  private val pillShuffleSeed = MutableStateFlow(currentPillBucket() xor 0x5EED_CAFE_1234L)

  private fun currentPillBucket(nowMs: Long = System.currentTimeMillis()): Long =
    nowMs / PILL_SHUFFLE_INTERVAL_MS

  private fun loadOrInitPillShuffleSeed(nowMs: Long = System.currentTimeMillis()): Long {
    val bucket = currentPillBucket(nowMs)
    val savedBucket = pillShufflePrefs.getLong("bucket", -1L)
    val savedSeed = pillShufflePrefs.getLong("seed", 0L)
    return if (savedBucket == bucket && savedSeed != 0L) {
      savedSeed
    } else {
      val next = bucket xor 0x5EED_CAFE_1234L
      pillShufflePrefs.edit().putLong("bucket", bucket).putLong("seed", next).apply()
      next
    }
  }

  /**
   * Advances the pill shuffle seed when a new 30-minute window starts (or on manual refresh),
   * never reordering while a pill is actively selected. Runs SharedPreferences I/O off Main.
   */
  fun maybeRefreshPillShuffle(force: Boolean = false) {
    if (!force && selectedFilterChip.value != null) return
    viewModelScope.launch(Dispatchers.IO) {
      val bucket = currentPillBucket()
      val savedBucket = pillShufflePrefs.getLong("bucket", -1L)
      if (force || bucket != savedBucket) {
        val next = if (force) System.nanoTime() else (bucket xor 0x5EED_CAFE_1234L)
        pillShufflePrefs.edit().putLong("bucket", bucket).putLong("seed", next).apply()
        pillShuffleSeed.value = next
      }
    }
  }

  val homeFilterChips: StateFlow<List<echo.music.iad1tya.ui.screens.home.HomeFilterChip>> =
    combine(
      context.dataStore.data
        .map { prefs -> prefs[SpotifySpDcKey].orEmpty() }
        .distinctUntilChanged(),
      spotifyBrowseHub,
      homePage,
      pillShuffleSeed,
    ) { spDc, hub, page, seed ->
      val spGenres =
        if (spDc.isNotBlank()) {
          hub?.allGenreCards().orEmpty()
        } else {
          emptyList()
        }
      val baseChips =
        if (spGenres.isNotEmpty()) {
          spGenres.distinctBy { it.pageId }.map { card ->
            echo.music.iad1tya.ui.screens.home.HomeFilterChip(
              id = "sp_${card.pageId}",
              title = card.title,
              source = echo.music.iad1tya.ui.screens.home.HomeFilterChipSource.SPOTIFY_GENRE,
              spotifyCard = card,
            )
          }
        } else {
          page?.chips.orEmpty()
            .filterNot {
              it.title.equals("Podcasts", ignoreCase = true) ||
                it.title.equals("Podcast", ignoreCase = true)
            }
            .map { yt ->
              echo.music.iad1tya.ui.screens.home.HomeFilterChip(
                id = "yt_${yt.title.lowercase()}",
                title = yt.title,
                source = echo.music.iad1tya.ui.screens.home.HomeFilterChipSource.YOUTUBE_CHIP,
                ytChip = yt,
              )
            }
        }
      // Include Radio inside the shuffled pool so ONLY "All" stays pinned first.
      val radioChip =
        echo.music.iad1tya.ui.screens.home.HomeFilterChip(
          id = "cadence_radio",
          title = "Radio",
          source = echo.music.iad1tya.ui.screens.home.HomeFilterChipSource.RADIO,
        )
      (baseChips + radioChip).shuffled(Random(seed))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  private companion object {
    const val PILL_SHUFFLE_INTERVAL_MS = 30L * 60L * 1000L // 30 minutes
  }

  private val carouselAccountSongs = MutableStateFlow<List<SongItem>>(emptyList())
  private val accountPlaylistMutex = Mutex()
  private val carouselRadioSongs = MutableStateFlow<List<SongItem>>(emptyList())
  private val carouselShuffleSeed = MutableStateFlow(Random.nextInt())
  val homeRotationSeed: StateFlow<Int> = carouselShuffleSeed.asStateFlow()
  private val carouselLibrary =
    combine(database.carouselLibrarySongs(), carouselAccountSongs, carouselShuffleSeed) {
      local,
      account,
      seed ->
      local.map { it.toCarouselSong() }.shuffled(Random(seed)) to account.shuffled(Random(seed))
    }
  private data class CarouselPrefs(
    val disliked: Set<String>,
    val blockedArtists: Set<String>,
    val hideExplicit: Boolean,
    val hideVideoSongs: Boolean,
  )

  private val carouselFilters =
    combine(
      context.dataStore.data
        .map { prefs ->
          CarouselPrefs(
            disliked =
              prefs[DislikedSongsKey].orEmpty().map { it.substringBefore("||") }.toSet(),
            blockedArtists = prefs[BlockedArtistsKey].orEmpty(),
            hideExplicit = prefs[HideExplicitKey] ?: false,
            hideVideoSongs = prefs[HideVideoSongsKey] ?: false,
          )
        }
        .distinctUntilChanged(),
      database.hiddenFromQuickPicksSongIds(),
    ) { preferences, hidden ->
      preferences to hidden.toSet()
    }
  val quickPicks: StateFlow<List<Song>?> =
    combine(quickPicksSource, carouselFilters) { songs, filters ->
        val (prefs, hidden) = filters
        songs?.let {
          filterQuickPickSongs(
            it,
            hidden + prefs.disliked,
            prefs.blockedArtists,
            prefs.hideExplicit,
            prefs.hideVideoSongs,
          )
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
  private val carouselRecommendations =
    combine(carouselRadioSongs, similarRecommendations, dailyDiscover, homePage) {
      radio,
      similar,
      discover,
      home ->
      (radio +
          similar.orEmpty().flatMap { it.items }.filterIsInstance<SongItem>() +
          discover.orEmpty().mapNotNull { it.recommendation as? SongItem } +
          home?.sections.orEmpty().flatMap { it.items }.filterIsInstance<SongItem>())
        .distinctBy { it.id }
    }

  val heroSongs: StateFlow<List<SongItem>> =
    combine(
        database.recentlyPlayedSongs(),
        carouselLibrary,
        carouselRecommendations,
        carouselFilters,
      ) { recent, library, recommendations, filters ->
        val (prefs, hidden) = filters
        selectHeroCarouselSongs(
          recentlyPlayed = recent.map { it.toCarouselSong() },
          library = library.first,
          account = library.second,
          excludedSongIds = hidden + prefs.disliked,
          blockedArtists = prefs.blockedArtists,
          recommendations = recommendations,
          hideExplicit = prefs.hideExplicit,
          hideVideoSongs = prefs.hideVideoSongs,
        )
      }
      .flowOn(Dispatchers.IO)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val aiRecommendedPlaylist =
    database
      .playlistsByNameAsc()
      .map { playlists -> playlists.find { it.playlist.name == "From your taste by Cadence Music" } }
      .flatMapLatest { playlist ->
        if (playlist != null && playlist.songCount > 0) {
          database.playlistSongs(playlist.playlist.id).map { playlistSongs ->
            playlist to playlistSongs.map { it.song }
          }
        } else {
          flowOf(null)
        }
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, null)

  val allLocalItems = MutableStateFlow<List<LocalItem>>(emptyList())
  val allYtItems = MutableStateFlow<List<YTItem>>(emptyList())

  val speedDialItems: StateFlow<List<YTItem>> =
    combine(database.speedDialDao.getAll(), keepListening, quickPicks) {
        pinned,
        keepListening,
        quick ->
        val pinnedItems =
          pinned
            .filterNot {
              it.id.startsWith("sp_pl_") || it.id.startsWith("SP_")
            }
            .map { it.toYTItem() }
        val filled = pinnedItems.toMutableList()
        val targetSize = 27

        if (filled.size < targetSize) {

          keepListening?.let { k ->
            val needed = targetSize - filled.size
            val available =
              k.filter { item -> filled.none { p -> p.id == item.id } }
                .mapNotNull { item ->
                  when (item) {
                    is Song ->
                      SongItem(
                        id = item.id,
                        title = item.title,
                        artists = item.artists.map { Artist(name = it.name, id = it.id) },
                        thumbnail = item.thumbnailUrl ?: "",
                        explicit = false,
                      )
                    is Album ->
                      AlbumItem(
                        browseId = item.id,
                        playlistId = item.album.playlistId ?: "",
                        title = item.title,
                        artists = item.artists.map { Artist(name = it.name, id = it.id) },
                        year = item.album.year,
                        thumbnail = item.thumbnailUrl ?: "",
                      )
                    else -> null
                  }
                }
            filled.addAll(available.take(needed))
          }
        }

        if (filled.size < targetSize) {

          quick?.let { q ->
            val needed = targetSize - filled.size
            val available =
              q.filter { song -> filled.none { p -> p.id == song.id } }
                .map { song ->
                  SongItem(
                    id = song.id,
                    title = song.title,
                    artists = song.artists.map { Artist(name = it.name, id = it.id) },
                    thumbnail = song.thumbnailUrl ?: "",
                    explicit = false,
                  )
                }
            filled.addAll(available.take(needed))
          }
        }

        filled.take(targetSize)
      }
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val spotifyQuickTilesCache by lazy { SpotifyQuickTilesCache(context) }
  private val spotifyHomeSectionsCache by lazy { SpotifyHomeSectionsCache(context) }
  private val spotifyQuickTiles: StateFlow<List<HomeQuickTile>> =
    combine(
      context.dataStore.data
        .map { prefs -> prefs[SpotifySpDcKey].orEmpty() }
        .distinctUntilChanged(),
      loadSpotifyRecommendationsUseCase.quickTilesFlow,
    ) { spDc, liveTiles ->
      if (spDc.isBlank()) {
        emptyList()
      } else if (liveTiles.isNotEmpty()) {
        liveTiles
      } else {
        val key = spotifyQuickTilesCache.accountKeyFor(spDc)
        val cached = spotifyQuickTilesCache.read(key)
        if (cached != null && cached.isUsable()) {
          cached.tiles.map { it.toHomeQuickTile() }
        } else {
          emptyList()
        }
      }
    }
      .flowOn(Dispatchers.IO)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val isSpotifyHomeCacheStale: StateFlow<Boolean> =
    loadSpotifyRecommendationsUseCase.isHomeCacheStale

  val spotifyHomeSections: StateFlow<List<SpotifyHomeFeedSection>> =
    combine(
      context.dataStore.data
        .map { prefs -> prefs[SpotifySpDcKey].orEmpty() }
        .distinctUntilChanged(),
      loadSpotifyRecommendationsUseCase.homeSections,
    ) { spDc, liveSections ->
      if (spDc.isBlank()) {
        emptyList()
      } else if (liveSections.isNotEmpty()) {
        liveSections
      } else {
        val key = spotifyHomeSectionsCache.accountKeyFor(spDc)
        val cached = spotifyHomeSectionsCache.read(key)
        if (cached != null && cached.isUsable()) {
          cached.sections.map { it.toModel() }
        } else {
          emptyList()
        }
      }
    }
      .flowOn(Dispatchers.IO)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val spotifyGreeting: StateFlow<String?> =
    combine(
      context.dataStore.data
        .map { prefs -> prefs[SpotifySpDcKey].orEmpty() }
        .distinctUntilChanged(),
      loadSpotifyRecommendationsUseCase.greeting,
    ) { spDc, liveGreeting ->
      if (spDc.isBlank()) {
        null
      } else if (!liveGreeting.isNullOrBlank()) {
        liveGreeting
      } else {
        val key = spotifyHomeSectionsCache.accountKeyFor(spDc)
        spotifyHomeSectionsCache.read(key)?.greeting?.takeIf { it.isNotBlank() }
      }
    }
      .flowOn(Dispatchers.IO)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  private val quickTilesInputA =
    combine(
      database.recentlyPlayedSongs(limit = 40),
      PodcastProgress.entries,
      spotifyQuickTiles,
    ) { recent, podcastEntries, spTiles ->
      Triple(recent, podcastEntries, spTiles)
    }

  private val quickTilesInputB =
    combine(
      database.speedDialDao.getAll(),
      accountPlaylists,
      homePage,
    ) { pinned, accPlaylists, page ->
      Triple(pinned, accPlaylists.orEmpty(), page?.sections.orEmpty().flatMap { it.items })
    }

  private var widgetTileSyncJob: kotlinx.coroutines.Job? = null
  @Volatile private var lastSyncedWidgetTileKeys: List<String> = emptyList()

  private fun scheduleWidgetTileSync(tiles: List<HomeQuickTile>) {
    if (tiles.isEmpty()) return
    val keySnapshot = tiles.take(5).map { "${it.key}:${it.title}:${it.thumbnailUrl.orEmpty()}" }
    if (keySnapshot == lastSyncedWidgetTileKeys) return
    widgetTileSyncJob?.cancel()
    widgetTileSyncJob =
      viewModelScope.launch(Dispatchers.IO) {
        kotlinx.coroutines.delay(750L)
        if (keySnapshot != lastSyncedWidgetTileKeys) {
          lastSyncedWidgetTileKeys = keySnapshot
          echo.music.iad1tya.widget.EchoMusicWidgetManager.saveSyncedHomeTiles(context, tiles)
        }
      }
  }

  /**
   * Unified 2x4 Home Quick-Resume Grid:
   * - Slot 1: Always fixed `Liked Songs`
   * - Slots 2-8 (strict priority cascade, deduplicated & context-grouped):
   *   1. True Last-Played (chronological, NOT shuffled; albums collapsed, podcast shows max 2)
   *   2. Spotify Recent / Top Mixes (30-min cached from GQL home())
   *   3. Pinned Speed Dial items
   *   4. YouTube Music account playlists -> Home fallback
   */
  val quickTiles: StateFlow<List<HomeQuickTile>> =
    combine(quickTilesInputA, quickTilesInputB) { (recentSongs, podcastEntries, spTiles), (pinned, accPlaylists, ytHomeItems) ->
      buildHomeQuickTiles(
        recentSongs = recentSongs,
        podcastEntries = podcastEntries.values.toList(),
        spotifyTiles = spTiles,
        pinnedSpeedDial = pinned,
        accountPlaylists = accPlaylists,
        ytHomeItems = ytHomeItems,
      ).also(::scheduleWidgetTileSync)
    }
      .flowOn(Dispatchers.IO)
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
      )

  private fun buildHomeQuickTiles(
    recentSongs: List<Song>,
    podcastEntries: List<echo.music.iad1tya.utils.EpisodeProgress>,
    spotifyTiles: List<HomeQuickTile>,
    pinnedSpeedDial: List<SpeedDialItem>,
    accountPlaylists: List<PlaylistItem>,
    ytHomeItems: List<YTItem>,
  ): List<HomeQuickTile> {
    val result = ArrayList<HomeQuickTile>(8)
    val seenKeys = HashSet<String>()
    val seenNormalizedTitles = HashSet<String>()
    var podcastCount = 0

    fun normalizeTitle(raw: String): String =
      raw.lowercase().replace(Regex("[^a-z0-9]"), "")

    fun isLikedCollection(idKey: String, title: String): Boolean {
      val id = idKey.trim()
      val norm = normalizeTitle(title)
      return id.equals("LM", ignoreCase = true) ||
        id.equals("VLLM", ignoreCase = true) ||
        id.equals("tile_liked", ignoreCase = true) ||
        id.equals("smart:liked", ignoreCase = true) ||
        norm == "likedsongs" ||
        norm == "likedmusic"
    }

    fun canAdd(idKey: String, title: String, isPodcast: Boolean = false): Boolean {
      if (result.size >= 8) return false
      if (isPodcast && podcastCount >= 3) return false
      // Deduplicate Liked Songs vs YouTube Music's "Liked Music" (LM) playlist
      val canonicalKey = if (isLikedCollection(idKey, title)) "canonical:liked" else idKey
      if (canonicalKey.isNotBlank() && !seenKeys.add(canonicalKey)) return false
      val norm = normalizeTitle(title)
      if (norm.isNotBlank() && !seenNormalizedTitles.add(norm)) return false
      return true
    }

    // Priority 0 — User-pinned items in exact serial order (1st pin -> slot 1, 2nd -> slot 2, etc.)
    // No item (including Liked Songs) is auto-pinned by default.
    for (sd in pinnedSpeedDial) {
      if (sd.id.startsWith("sp_pl_") || sd.id.startsWith("SP_")) {
        val spId =
          sd.id
            .removePrefix("sp_pl_")
            .removePrefix("SP_")
        if (canAdd("sp_$spId", sd.title)) {
          result.add(
            HomeQuickTile(
              key = "tile_sd_${sd.id}",
              title = sd.title,
              thumbnailUrl = sd.thumbnailUrl,
              source = QuickTileSource.SPOTIFY,
              spotifyPlaylistId = spId,
            ),
          )
        }
        if (result.size >= 8) return result
        continue
      }
      val yt = sd.toYTItem()
      if (canAdd(yt.id, yt.title)) {
        result.add(
          HomeQuickTile(
            key = "tile_sd_${yt.id}",
            title = yt.title,
            thumbnailUrl = yt.thumbnail,
            item = yt,
            isArtist = yt is ArtistItem,
          ),
        )
      }
      if (result.size >= 8) return result
    }

    // Priority 1 — True Last-Played (context-grouped albums + up to 3 in-progress podcast tiles)
    // Individual songs are held back as Priority 4 fallback (max 2) so playlists/mixes/podcasts dominate.
    val seenAlbumIds = HashSet<String>()
    val seenShowIds = HashSet<String>()

    val recentPodcastShows =
      podcastEntries
        .filter {
          !it.dismissed &&
            !it.needsMetadata &&
            !it.showBrowseId.isNullOrBlank() &&
            it.title.isNotBlank() &&
            !it.title.equals("Saved episode", ignoreCase = true)
        }
        .sortedByDescending { it.updatedAt }
        .filter { seenShowIds.add(it.showBrowseId!!) }
        .take(3)
        .map { ep ->
          val prog = ep.fraction?.coerceIn(0f, 1f)?.takeIf { !ep.finished && it > 0.02f }
          val remainingMs = ep.remainingMs?.takeIf { !ep.finished && it > 0L }
          val remainingText =
            remainingMs?.let { ms ->
              val totalMin = ms / 60_000L
              when {
                totalMin < 1L -> "<1m left"
                totalMin < 60L -> "${totalMin}m left"
                else -> {
                  val hrs = totalMin / 60L
                  val mins = totalMin % 60L
                  if (mins == 0L) "${hrs}h left" else "${hrs}h ${mins}m left"
                }
              }
            }
          val displayTitle =
            if (prog != null && ep.title.isNotBlank()) ep.title
            else ep.show?.takeIf { it.isNotBlank() } ?: ep.title
          HomeQuickTile(
            key = "tile_pod_${ep.showBrowseId}",
            title = displayTitle,
            thumbnailUrl = ep.thumbnailUrl,
            source = QuickTileSource.PODCAST,
            podcastShowId = ep.showBrowseId,
            podcastEpisodeId = ep.id,
            progressFraction = prog,
            remainingLabel = remainingText,
            lastPlayedAtMs = ep.updatedAt,
          )
        }

    val recentAlbumTiles = mutableListOf<HomeQuickTile>()
    val recentSongFallbackTiles = mutableListOf<HomeQuickTile>()
    for (song in recentSongs) {
      val album = song.album
      if (album != null && album.id.isNotBlank()) {
        if (seenAlbumIds.add(album.id)) {
          val albumItem =
            AlbumItem(
              browseId = album.id,
              playlistId = album.playlistId.orEmpty(),
              title = album.title,
              artists = song.artists.map { Artist(name = it.name, id = it.id) },
              year = album.year,
              thumbnail = album.thumbnailUrl ?: song.thumbnailUrl.orEmpty(),
              explicit = false,
            )
          recentAlbumTiles.add(
            HomeQuickTile(
              key = "tile_last_al_${album.id}",
              title = album.title,
              thumbnailUrl = album.thumbnailUrl ?: song.thumbnailUrl,
              item = albumItem,
            ),
          )
        }
      } else if (recentSongFallbackTiles.size < 2) {
        val songItem =
          SongItem(
            id = song.id,
            title = song.title,
            artists = song.artists.map { Artist(name = it.name, id = it.id) },
            album = null,
            duration = song.song.duration,
            thumbnail = song.thumbnailUrl.orEmpty(),
            explicit = song.song.explicit,
          )
        recentSongFallbackTiles.add(
          HomeQuickTile(
            key = "tile_last_s_${song.id}",
            title = song.title,
            thumbnailUrl = song.thumbnailUrl,
            item = songItem,
          ),
        )
      }
      if (recentAlbumTiles.size >= 8 && recentSongFallbackTiles.size >= 2) break
    }

    // Balance the 2×4 grid so live Spotify mixes ALWAYS appear when connected instead of being
    // crowded out at 8/8 by recent local albums & podcasts.
    val reservedPodcastSlots = recentPodcastShows.size.coerceAtMost(if (spotifyTiles.isNotEmpty()) 2 else 3)
    val reservedSpotifySlots = if (spotifyTiles.isNotEmpty()) spotifyTiles.size.coerceAtMost(4) else 0
    val firstPassAlbumCap = (8 - reservedPodcastSlots - reservedSpotifySlots).coerceAtLeast(1)
    for (tile in recentAlbumTiles) {
      val idKey = tile.item?.id ?: tile.key
      if (canAdd(idKey, tile.title)) result.add(tile)
      if (result.size >= firstPassAlbumCap) break
    }
    for (podTile in recentPodcastShows) {
      if (podcastCount >= reservedPodcastSlots) break
      if (canAdd("pod_${podTile.podcastShowId}", podTile.title, isPodcast = true)) {
        podcastCount++
        result.add(podTile)
      }
      if (result.size >= 8) return result
    }
    // Priority 2 — Spotify Recent / Top Mixes (live, updated on every refresh)
    var spotifyAdded = 0
    for (sp in spotifyTiles) {
      if (spotifyAdded >= reservedSpotifySlots) break
      val idKey = sp.spotifyPlaylistId ?: sp.item?.id ?: sp.key
      if (canAdd(idKey, sp.title)) {
        result.add(sp)
        spotifyAdded++
      }
      if (result.size >= 8) return result
    }
    // Backfill any remaining slots from leftover recent albums then leftover Spotify tiles
    for (tile in recentAlbumTiles) {
      val idKey = tile.item?.id ?: tile.key
      if (canAdd(idKey, tile.title)) result.add(tile)
      if (result.size >= 8) return result
    }
    for (sp in spotifyTiles) {
      val idKey = sp.spotifyPlaylistId ?: sp.item?.id ?: sp.key
      if (canAdd(idKey, sp.title)) result.add(sp)
      if (result.size >= 8) return result
    }

    // Priority 3 — YouTube Music account playlists -> Home playlists/albums/artists
    for (pl in accountPlaylists) {
      if (canAdd(pl.id, pl.title)) {
        result.add(HomeQuickTile("tile_apl_${pl.id}", pl.title, pl.thumbnail, pl))
      }
      if (result.size >= 8) return result
    }
    for (yt in ytHomeItems) {
      if (yt is PlaylistItem || yt is AlbumItem || yt is ArtistItem) {
        if (canAdd(yt.id, yt.title)) {
          result.add(
            HomeQuickTile(
              key = "tile_yt_${yt.id}",
              title = yt.title,
              thumbnailUrl = yt.thumbnail,
              item = yt,
              isArtist = yt is ArtistItem,
            ),
          )
        }
      }
      if (result.size >= 8) return result
    }

    // Priority 4 — Fallback: at most 2 individual recent songs ONLY if fewer than 8 tiles filled
    for (tile in recentSongFallbackTiles) {
      val idKey = tile.item?.id ?: tile.key
      if (canAdd(idKey, tile.title)) result.add(tile)
      if (result.size >= 8) return result
    }

    return result
  }

  suspend fun getRandomItem(): YTItem? {
    try {
      isRandomizing.value = true

      kotlinx.coroutines.delay(1000)

      val userSongs = mutableListOf<YTItem>()
      val otherSources = mutableListOf<YTItem>()

      quickPicks.value?.let { songs ->
        userSongs.addAll(
          songs.map { song ->
            SongItem(
              id = song.id,
              title = song.title,
              artists = song.artists.map { Artist(name = it.name, id = it.id) },
              thumbnail = song.thumbnailUrl ?: "",
              explicit = false,
            )
          },
        )
      }

      keepListening.value?.let { items ->
        items.forEach { item ->
          when (item) {
            is Song ->
              userSongs.add(
                SongItem(
                  id = item.id,
                  title = item.title,
                  artists = item.artists.map { Artist(name = it.name, id = it.id) },
                  thumbnail = item.thumbnailUrl ?: "",
                  explicit = false,
                ),
              )
            is Album ->
              otherSources.add(
                AlbumItem(
                  browseId = item.id,
                  playlistId = item.album.playlistId ?: "",
                  title = item.title,
                  artists = item.artists.map { Artist(name = it.name, id = it.id) },
                  year = item.album.year,
                  thumbnail = item.thumbnailUrl ?: "",
                ),
              )
            else -> {}
          }
        }
      }

      otherSources.addAll(allYtItems.value)

      val item =
        if (userSongs.isNotEmpty() && (otherSources.isEmpty() || Random.nextFloat() < 0.8f)) {
          userSongs.distinctBy { it.id }.shuffled().firstOrNull()
        } else {
          otherSources.distinctBy { it.id }.shuffled().firstOrNull()
        } ?: userSongs.firstOrNull() ?: otherSources.firstOrNull()

      return item
    } finally {
      isRandomizing.value = false
    }
  }

  val accountName = MutableStateFlow("Guest")

  /**
   * YouTube Music's "Listen again", recognized in any language by the account's name it carries
   * above its title. It is left out of Home: it mostly held podcast episodes, which Home keeps
   * apart, so it showed one or two songs.
   */
  private fun isListenAgain(section: com.music.innertube.pages.HomePage.Section): Boolean {
    val label = section.label?.trim().orEmpty()
    if (label.isEmpty()) return false
    val name = context.dataStore.get(echo.music.iad1tya.constants.AccountNameKey, "").trim()
    return name.isNotEmpty() && label.equals(name, ignoreCase = true)
  }

  val accountImageUrl = MutableStateFlow<String?>(null)

  fun togglePin(item: YTItem) {
    viewModelScope.launch(Dispatchers.IO) {
      val speedDialItem = SpeedDialItem.fromYTItem(item)
      val isPinned = database.speedDialDao.isPinned(speedDialItem.id).first()
      if (isPinned) {
        database.speedDialDao.delete(speedDialItem.id)
      } else {
        database.speedDialDao.insert(speedDialItem)
      }
    }
  }

  private suspend fun getDailyDiscover() {
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val likedSongs = database.likedSongsByCreateDateAsc().first()
    if (likedSongs.isEmpty()) return

    val seeds = likedSongs.shuffled().distinctBy { it.id }.take(5)

    val items = java.util.Collections.synchronizedList(mutableListOf<DailyDiscoverItem>())

    kotlinx.coroutines.coroutineScope {
      seeds
        .map { seed ->
          launch(Dispatchers.IO) {
            val endpoint =
              YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.relatedEndpoint
            if (endpoint != null) {
              YouTube.related(endpoint).onSuccess { page ->
                val recommendations =
                  page.songs
                    .filter { item ->
                      if (hideVideoSongs && item.isVideoSong) return@filter false
                      if (item.explicit) return@filter false
                      true
                    }
                    .shuffled()

                val recommendation = recommendations.firstOrNull { rec -> rec.id != seed.id }

                if (recommendation != null) {
                  items.add(
                    DailyDiscoverItem(
                      seed = seed,
                      recommendation = recommendation,
                      relatedEndpoint = endpoint,
                    ),
                  )
                }
              }
            }
          }
        }
        .forEach { it.join() }
    }

    dailyDiscover.value = items.toList().distinctBy { it.recommendation.id }.shuffled()
  }

  private suspend fun getQuickPicks(includeNetwork: Boolean = true) {
    val preferences = context.dataStore.data.first()
    val hideVideoSongs = preferences[HideVideoSongsKey] ?: false
    val hidden = database.hiddenFromQuickPicksSongIds().first().toSet()
    fun List<Song>.eligible() =
      filterQuickPickSongs(
        this,
        hidden,
        preferences[BlockedArtistsKey].orEmpty(),
        preferences[HideExplicitKey] ?: false,
        hideVideoSongs,
      )
    when (quickPicksEnum.first()) {
      QuickPicks.QUICK_PICKS -> {
        val relatedSongs = database.quickPicks().first().eligible()
        val forgotten = database.forgottenFavorites().first().eligible().take(8)
        val ytSimilarSongs = mutableListOf<Song>()

        if (includeNetwork) {
          val recentSong = database.events().first().firstOrNull()?.song
          if (recentSong != null) {
            val endpoint =
              YouTube.next(WatchEndpoint(videoId = recentSong.id)).getOrNull()?.relatedEndpoint
            if (endpoint != null) {
              YouTube.related(endpoint).onSuccess { page ->
                val candidateIds = page.songs.take(10).map { it.id }
                if (candidateIds.isNotEmpty()) {
                  val localById = database.getSongsByIds(candidateIds).associateBy { it.id }
                  candidateIds.forEach { id ->
                    val localSong = localById[id] ?: return@forEach
                    if (!hideVideoSongs || !localSong.song.isVideo) {
                      ytSimilarSongs.add(localSong)
                    }
                  }
                }
              }
            }
          }
        }

        val combined = (relatedSongs + forgotten + ytSimilarSongs).eligible().shuffled().take(20)

        quickPicksSource.value =
          combined
            .ifEmpty { relatedSongs.shuffled().take(20) }
            .ifEmpty {
              database.songs(SongSortType.CREATE_DATE, true).first().eligible().shuffled().take(20)
            }
      }
      QuickPicks.LAST_LISTEN -> {
        val song = database.events().first().firstOrNull()?.song
        if (song != null && database.hasRelatedSongs(song.id)) {
          quickPicksSource.value =
            database.getRelatedSongs(song.id).first().eligible().shuffled().take(20)
        } else {
          val fallbackSongs = database.quickPicks().first().eligible()
          quickPicksSource.value =
            fallbackSongs.shuffled().take(20).ifEmpty {
              database.songs(SongSortType.CREATE_DATE, true).first().eligible().shuffled().take(20)
            }
        }
      }
    }
  }

  private suspend fun getCommunityPlaylists() {
    val fromTimeStamp = System.currentTimeMillis() - 86400000L * 7 * 4
    val artistSeeds =
      database
        .mostPlayedArtists(fromTimeStamp, limit = 10)
        .first()
        .filter { it.artist.isYouTubeArtist }
        .shuffled()
        .take(3)
    val songSeeds = database.mostPlayedSongs(fromTimeStamp, limit = 5).first().shuffled().take(2)

    val candidatePlaylists = java.util.Collections.synchronizedList(mutableListOf<PlaylistItem>())

    kotlinx.coroutines.coroutineScope {
      artistSeeds.map { seed ->
        launch(Dispatchers.IO) {
          YouTube.artist(seed.id).onSuccess { page ->
            page.sections.forEach { section ->
              section.items.filterIsInstance<PlaylistItem>().forEach { playlist ->
                if (
                  playlist.author?.name != "YouTube Music" &&
                    playlist.author?.name != "YouTube" &&
                    playlist.author?.name != "Playlist" &&
                    playlist.author?.name != seed.artist.name &&
                    !playlist.id.startsWith("RD") &&
                    !playlist.id.startsWith("OLAK")
                ) {
                  candidatePlaylists.add(playlist)
                }
              }
            }
          }
        }
      }

      songSeeds.map { seed ->
        launch(Dispatchers.IO) {
          val endpoint = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()?.relatedEndpoint
          if (endpoint != null) {
            YouTube.related(endpoint).onSuccess { page ->
              page.playlists.forEach { playlist ->
                if (
                  playlist.author?.name != "YouTube Music" &&
                    playlist.author?.name != "YouTube" &&
                    playlist.author?.name != "Playlist" &&
                    !playlist.id.startsWith("RD") &&
                    !playlist.id.startsWith("OLAK")
                ) {
                  candidatePlaylists.add(playlist)
                }
              }
            }
          }
        }
      }
    }

    val uniqueCandidates = candidatePlaylists.distinctBy { it.id }.shuffled().take(5)

    val playlists = java.util.Collections.synchronizedList(mutableListOf<CommunityPlaylistItem>())

    kotlinx.coroutines.coroutineScope {
      uniqueCandidates
        .map { playlist ->
          launch(Dispatchers.IO) {
            YouTube.playlist(playlist.id).onSuccess { page ->
              val songs = page.songs.take(10)
              if (songs.isNotEmpty()) {

                val songCountText = page.playlist.songCountText ?: playlist.songCountText
                val updatedPlaylist = playlist.copy(songCountText = songCountText)
                playlists.add(CommunityPlaylistItem(updatedPlaylist, songs))
              }
            }
          }
        }
        .forEach { it.join() }
    }

    communityPlaylists.value = playlists.shuffled()
  }

  private suspend fun loadLocalDataPhase() {
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)

    // Local-only quick picks during Wave 1 so YouTube.home() starts immediately with zero waterfall.
    getQuickPicks(includeNetwork = false)

    forgottenFavorites.value =
      database.forgottenFavorites().first().filterVideoSongs(hideVideoSongs).shuffled().take(20)

    val fromTimeStamp = System.currentTimeMillis() - 86400000L * 7 * 2
    val keepListeningSongs =
      database
        .mostPlayedSongs(fromTimeStamp, limit = 15, offset = 5)
        .first()
        .filterVideoSongs(hideVideoSongs)
        .shuffled()
        .take(10)
    val keepListeningAlbums =
      database
        .mostPlayedAlbums(fromTimeStamp, limit = 8, offset = 2)
        .first()
        .filter { it.album.thumbnailUrl != null }
        .shuffled()
        .take(5)
    val keepListeningArtists =
      database
        .mostPlayedArtists(fromTimeStamp)
        .first()
        .filter { it.artist.isYouTubeArtist && it.artist.thumbnailUrl != null }
        .shuffled()
        .take(5)
    keepListening.value =
      (keepListeningSongs + keepListeningAlbums + keepListeningArtists).shuffled()

    allLocalItems.value =
      (quickPicks.value.orEmpty() +
          forgottenFavorites.value.orEmpty() +
          keepListening.value.orEmpty())
        .filter { it is Song || it is Album }
  }

  private suspend fun loadSimilarRecommendations() {
    val prefs = context.dataStore.data.first()
    val hideExplicit = prefs[HideExplicitKey] ?: false
    val hideVideoSongs = prefs[HideVideoSongsKey] ?: false
    val fromTimeStamp = System.currentTimeMillis() - 86400000L * 7 * 2

    val isSpotifyConnected = !prefs[SpotifySpDcKey].isNullOrBlank()
    val recommendationSource =
      prefs[RecommendationSourceKey]?.let {
        it.toEnum(
          if (isSpotifyConnected) RecommendationSource.SPOTIFY else RecommendationSource.YOUTUBE,
        )
      } ?: if (isSpotifyConnected) RecommendationSource.SPOTIFY else RecommendationSource.YOUTUBE

    if (isSpotifyConnected && recommendationSource == RecommendationSource.SPOTIFY) {
      val spotifyRecs =
        try {
          loadSpotifyRecommendationsUseCase(
            hideExplicit = hideExplicit,
            fromTimeStamp = fromTimeStamp,
            hideVideoSongs = hideVideoSongs,
          )
        } catch (e: Exception) {
          null
        }

      if (!spotifyRecs.isNullOrEmpty()) {
        // Keep Spotify recommendations stable until refresh so cards don't jump under the user's thumb.
        similarRecommendations.value = spotifyRecs
        // updateAllYtItems()
        return
      }
    }

    coroutineScope {
      val artistDeferreds =
        database
          .mostPlayedArtists(fromTimeStamp, limit = 15)
          .first()
          .filter { it.artist.isYouTubeArtist }
          .shuffled()
          .take(4)
          .map { artist ->
            async(Dispatchers.IO) {
              val items = mutableListOf<YTItem>()
              YouTube.artist(artist.id).onSuccess { page ->
                page.sections.takeLast(3).forEach { section -> items += section.items }
              }
              SimilarRecommendation(
                title = artist,
                items =
                  items
                    .distinctBy { item -> item.id }
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                    .shuffled()
                    .take(12)
                    .ifEmpty {
                      return@async null
                    },
              )
            }
          }

      val songDeferreds =
        database
          .mostPlayedSongs(fromTimeStamp, limit = 15)
          .first()
          .filter { it.album != null }
          .shuffled()
          .take(3)
          .map { song ->
            async(Dispatchers.IO) {
              val endpoint =
                YouTube.next(WatchEndpoint(videoId = song.id)).getOrNull()?.relatedEndpoint
                  ?: return@async null
              val page = YouTube.related(endpoint).getOrNull() ?: return@async null
              SimilarRecommendation(
                title = song,
                items =
                  (page.songs.shuffled().take(10) +
                      page.albums.shuffled().take(5) +
                      page.artists.shuffled().take(3) +
                      page.playlists.shuffled().take(3))
                    .distinctBy { it.id }
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                    .shuffled()
                    .ifEmpty {
                      return@async null
                    },
              )
            }
          }

      val albumDeferreds =
        database
          .mostPlayedAlbums(fromTimeStamp, limit = 10)
          .first()
          .filter { it.album.thumbnailUrl != null }
          .shuffled()
          .take(2)
          .map { album ->
            async(Dispatchers.IO) {
              val items = mutableListOf<YTItem>()
              YouTube.album(album.id).onSuccess { page -> page.otherVersions.let { items += it } }
              album.artists.firstOrNull()?.id?.let { artistId ->
                YouTube.artist(artistId).onSuccess { page ->
                  page.sections.lastOrNull()?.items?.let { items += it }
                }
              }
              SimilarRecommendation(
                title = album,
                items =
                  items
                    .distinctBy { it.id }
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                    .shuffled()
                    .take(10)
                    .ifEmpty {
                      return@async null
                    },
              )
            }
          }

      val blockedRaw = prefs[echo.music.iad1tya.constants.BlockedArtistsKey] ?: emptySet()
      val results = (artistDeferreds + songDeferreds + albumDeferreds).awaitAll()
      similarRecommendations.value =
        com.music.echo.spotify.RecommendationRanker.rankAndFilter(
          shelves = results.filterNotNull().shuffled(),
          blockedArtistsRaw = blockedRaw,
          hideExplicit = hideExplicit,
          hideVideoSongs = hideVideoSongs,
        )
    }
  }

  private var wave2Job: kotlinx.coroutines.Job? = null

  private suspend fun loadNetworkDataPhase(isRefresh: Boolean = false) {
    val prefs = context.dataStore.data.first()
    val hideExplicit = prefs[HideExplicitKey] ?: false
    val hideVideoSongs = prefs[HideVideoSongsKey] ?: false
    val hideYoutubeShorts = prefs[HideYoutubeShortsKey] ?: false

    val homeCompleted = kotlinx.coroutines.CompletableDeferred<Unit>()
    val browseJob =
      viewModelScope.launch(Dispatchers.IO) {
        val hub = runCatching { spotifyBrowseRepository.getBrowseHub() }.getOrNull()
        if (hub != null) {
          spotifyBrowseHub.value = hub
        }
      }

    // Wave 1 (immediate): Primary YouTube.home() + instant disk snapshot save.
    // Runs immediately in parallel with HomeSnapshotCache.read() and local DB reads.
    try {
      YouTube.home()
        .onSuccess { page ->
          page.sections.forEachIndexed { idx, s ->
            val videoCount = s.items.count { it is SongItem && it.isVideoSong }
            val explicitCount = s.items.count { it.explicit }
            Timber.tag("YTHome").d(
              "ytHome[$idx]: title='${s.title}' renderer=${s.rendererType} numPerCol=${s.numItemsPerColumn} items=${s.items.size} videos=$videoCount explicit=$explicitCount avatar=${s.headerAvatarUrl != null} action=${s.actionLabel} playAll=${s.playAllEndpoint != null}",
            )
          }
          val filteredSections =
            page.sections
              .filterNot { it.isStationListenTogether || isListenAgain(it) }
              .mapNotNull { section ->
                // Podcasts have their own chip; keep the music Home free of them.
                val filteredItems =
                  section.items
                    .filterPodcasts()
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                    .filterYoutubeShorts(hideYoutubeShorts)
                if (filteredItems.isEmpty()) null else section.copy(items = filteredItems)
              }
          val cleanedPage = page.copy(sections = filteredSections)
          homePage.value = cleanedPage
          echo.music.iad1tya.ui.screens.home.HomeSnapshotCache.write(context, cleanedPage)

          // Fallback: if anonymous YouTube.home() returned only playlist shelves (no SongItems)
          // and carouselRadioSongs is empty, seed the Hero Carousel from the first playlist.
          val hasDirectSongs =
            filteredSections.any { section -> section.items.any { it is SongItem } }
          if (!hasDirectSongs && carouselRadioSongs.value.isEmpty()) {
            val firstPlaylist =
              filteredSections
                .asSequence()
                .flatMap { it.items.asSequence() }
                .filterIsInstance<PlaylistItem>()
                .firstOrNull()
            if (firstPlaylist != null) {
              val fallbackSongs =
                withTimeoutOrNull(10_000) {
                    YouTube.playlist(firstPlaylist.id).getOrNull()?.songs
                  }
                  .orEmpty()
                  .filterExplicit(hideExplicit)
                  .filterVideoSongs(hideVideoSongs)
              if (fallbackSongs.isNotEmpty() && carouselRadioSongs.value.isEmpty()) {
                carouselRadioSongs.value = fallbackSongs.take(15)
              }
            }
          }
        }
        .onFailure { reportException(it) }
    } finally {
      homeCompleted.complete(Unit)
      isLoading.value = false
      allYtItems.value =
        similarRecommendations.value?.flatMap { it.items }.orEmpty() +
          homePage.value?.sections?.flatMap { it.items }.orEmpty()
    }

    // Wave 2 (staggered past TTFD: +2–4s on cold start, short on explicit pull-to-refresh)
    // so YouTube.home() owns the connection pool and TTFD stays clean.
    wave2Job?.cancel()
    val quickPicksDelayMs = if (isRefresh) 0L else 2_000L
    val discoverDelayMs = if (isRefresh) 150L else 2_400L
    val exploreDelayMs = if (isRefresh) 250L else 3_000L
    val similarDelayMs = if (isRefresh) 400L else 3_800L
    wave2Job =
      viewModelScope.launch(Dispatchers.IO) {
        homeCompleted.await()
        coroutineScope {
          launch {
            if (quickPicksDelayMs > 0L) kotlinx.coroutines.delay(quickPicksDelayMs)
            runCatching { getQuickPicks(includeNetwork = true) }
          }
          launch {
            if (discoverDelayMs > 0L) kotlinx.coroutines.delay(discoverDelayMs)
            if (context.dataStore.get(ShowHomeHeroCarouselKey, true)) {
              loadCarouselRadioSongs()
            }
            getDailyDiscover()
            if (context.dataStore.get(ShowHomeCommunityKey, false)) {
              getCommunityPlaylists()
            }
          }
          launch {
            if (exploreDelayMs > 0L) kotlinx.coroutines.delay(exploreDelayMs)
            val newReleases =
              YouTube.explore()
                .onSuccess { page ->
                  explorePage.value =
                    page.copy(newReleaseAlbums = page.newReleaseAlbums.filterExplicit(hideExplicit))
                }
                .onFailure { reportException(it) }
                .getOrNull()
                ?.newReleaseAlbums
                ?.filterExplicit(hideExplicit)
                .orEmpty()
            loadPersonalizedSpotlight(newReleases, hideExplicit)
          }
          launch {
            if (similarDelayMs > 0L) kotlinx.coroutines.delay(similarDelayMs)
            loadSimilarRecommendations()
            allYtItems.value =
              similarRecommendations.value?.flatMap { it.items }.orEmpty() +
                homePage.value?.sections?.flatMap { it.items }.orEmpty()
          }
        }
        browseJob.join()
      }
  }

  private suspend fun load(isRefresh: Boolean = false) {
    if (homePage.value == null) {
      isLoading.value = true
    }

    coroutineScope {
      // Run HomeSnapshotCache.read(), pure-local DB reads, and YouTube.home() IMMEDIATELY in parallel.
      if (homePage.value == null) {
        launch(Dispatchers.IO) {
          val cached = echo.music.iad1tya.ui.screens.home.HomeSnapshotCache.read(context)
          if (cached != null && homePage.compareAndSet(null, cached.homePage)) {
            isLoading.value = false
          }
        }
      }
      launch(Dispatchers.IO) { loadLocalDataPhase() }
      launch(Dispatchers.IO) { loadNetworkDataPhase(isRefresh = isRefresh) }
    }

    isLoading.value = false
  }

  private val _isLoadingMore = MutableStateFlow(false)
  val isLoadingMore: StateFlow<Boolean> = _isLoadingMore
  val hasMoreFallbackChips = MutableStateFlow(true)
  private var fallbackChipCursor = 0

  val homeFeedStage =
    MutableStateFlow(echo.music.iad1tya.ui.screens.home.HomeFeedStage.PRIMARY_HOME)
  val extraHomeShelves = MutableStateFlow<List<HomePage.Section>>(emptyList())
  val paginationError = MutableStateFlow<String?>(null)
  private var artistSeedCursor = 0
  private var moodBrowseCursor = 0
  private var tasteRadioCursor = 0
  private var paginationFailStreak = 0
  private val infiniteStageMutex = Mutex()
  private val maxExtraShelves = 36

  fun retryLoadMore() {
    paginationError.value = null
    loadMoreYouTubeItems(homePage.value?.continuation)
  }

  private fun buildArtistSeedIds(): List<Pair<String, String>> {
    val out = ArrayList<Pair<String, String>>()
    val seen = HashSet<String>()
    similarRecommendations.value.orEmpty().forEach { rec ->
      val titleObj = rec.title
      if (titleObj is echo.music.iad1tya.db.entities.Artist && seen.add(titleObj.id)) {
        out.add(titleObj.id to titleObj.artist.name)
      }
    }
    homePage.value?.sections.orEmpty().forEach { section ->
      section.items.forEach { item ->
        when (item) {
          is com.music.innertube.models.ArtistItem -> {
            if (seen.add(item.id)) out.add(item.id to item.title)
          }
          is SongItem -> {
            item.artists.firstOrNull()?.let { a ->
              if (a.id != null && seen.add(a.id!!)) out.add(a.id!! to a.name)
            }
          }
          is AlbumItem -> {
            item.artists?.firstOrNull()?.let { a ->
              if (a.id != null && seen.add(a.id!!)) out.add(a.id!! to a.name)
            }
          }
          else -> Unit
        }
      }
    }
    return out
  }

  private fun buildTasteRadioQueries(): List<String> {
    val baseSeeds =
      buildArtistSeedIds().map { it.second }.distinct().take(6).ifEmpty {
        listOf("Bollywood", "Chill Hindi", "Punjabi hits", "Indie pop", "Acoustic")
      }
    val suffixes = listOf("mix", "essentials", "late night", "throwbacks", "acoustic", "radio")
    val out = ArrayList<String>()
    for (suffix in suffixes) {
      for (seed in baseSeeds) {
        out.add("$seed $suffix")
      }
    }
    return out
  }

  fun loadNextFeedPage() {
    if (_isLoadingMore.value || isLoading.value) return
    loadMoreYouTubeItems(homePage.value?.continuation)
  }

  fun loadMoreYouTubeItems(continuation: String?) {
    if (_isLoadingMore.value) return
    val currentPage = homePage.value
    val isMainHome = selectedChip.value == null
    if (extraHomeShelves.value.size >= maxExtraShelves && continuation == null) return

    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

    viewModelScope.launch(Dispatchers.IO) {
      if (!infiniteStageMutex.tryLock()) return@launch
      _isLoadingMore.value = true
      paginationError.value = null
      try {
        // STAGE 1: Real YouTube Music continuation token
        if (continuation != null) {
          homeFeedStage.value = echo.music.iad1tya.ui.screens.home.HomeFeedStage.PRIMARY_HOME
          var currentContinuation: String? = continuation
          var hasNewItems = false
          while (currentContinuation != null && !hasNewItems) {
            val nextSections =
              withTimeoutOrNull(10_000) { YouTube.home(currentContinuation).getOrNull() } ?: break
            currentContinuation = nextSections.continuation
            val isPodcastChip =
              selectedChip.value?.title?.contains("podcast", ignoreCase = true) == true
            val existingTitles =
              (homePage.value?.sections.orEmpty() + extraHomeShelves.value)
                .map { echo.music.iad1tya.ui.screens.home.HomeFeedComposer.normalizeTitle(it.title) }
                .toSet()
            val newSections =
              (if (isMainHome) nextSections.sections
                else
                  PodcastProgress.withoutContinueShelf(
                    nextSections.sections,
                    context.getString(R.string.continue_listening),
                  ))
                .filterNot { it.isStationListenTogether || isListenAgain(it) }
                .filterNot {
                  echo.music.iad1tya.ui.screens.home.HomeFeedComposer.normalizeTitle(it.title) in
                    existingTitles
                }
                .mapNotNull { section ->
                  val filteredItems =
                    section.items
                      .let { items ->
                        if (isMainHome) items.filterPodcasts()
                        else if (isPodcastChip) {
                          items.filter {
                            (it is SongItem && it.isPodcastEpisode) ||
                              (it is PlaylistItem && it.isPodcast)
                          }
                        } else items
                      }
                      .filterExplicit(hideExplicit)
                      .filterVideoSongs(hideVideoSongs)
                      .filterYoutubeShorts(hideYoutubeShorts)
                  if (filteredItems.isEmpty()) null else section.copy(items = filteredItems)
                }
            if (newSections.isNotEmpty()) {
              hasNewItems = true
              paginationFailStreak = 0
            }
            homePage.value =
              nextSections.copy(
                chips = homePage.value?.chips,
                continuation = currentContinuation,
                sections = homePage.value?.sections.orEmpty() + newSections,
              )
          }
          if (hasNewItems) return@launch
        }

        if (!isMainHome || currentPage == null) return@launch

        // STAGE 2: Mood / Activity Chips Sweep (2 chips parallel per page)
        val moodChips =
          currentPage.chips.orEmpty().filter { chip ->
            !chip.title.equals("Uploaded", ignoreCase = true) &&
              !chip.title.contains("podcast", ignoreCase = true) &&
              chip.endpoint != null
          }
        if (fallbackChipCursor < moodChips.size) {
          homeFeedStage.value = echo.music.iad1tya.ui.screens.home.HomeFeedStage.MOOD_CHIPS
          val batch = moodChips.drop(fallbackChipCursor).take(2)
          fallbackChipCursor += batch.size
          val existingTitles =
            (homePage.value?.sections.orEmpty() + extraHomeShelves.value)
              .map { echo.music.iad1tya.ui.screens.home.HomeFeedComposer.normalizeTitle(it.title) }
              .toSet()
          val fetched =
            coroutineScope {
              batch.map { chip ->
                async {
                  val browseId = chip.endpoint?.browseId ?: "FEmusic_home"
                  withTimeoutOrNull(8_000) {
                    YouTube.home(browseId = browseId, params = chip.endpoint?.params).getOrNull()
                  }
                    ?.sections
                    .orEmpty()
                }
              }.awaitAll().flatten()
            }
          val newSections =
            fetched
              .filterNot { it.isStationListenTogether || isListenAgain(it) }
              .filterNot {
                echo.music.iad1tya.ui.screens.home.HomeFeedComposer.normalizeTitle(it.title) in
                  existingTitles
              }
              .mapNotNull { section ->
                val filteredItems =
                  section.items
                    .filterPodcasts()
                    .filterExplicit(hideExplicit)
                    .filterVideoSongs(hideVideoSongs)
                    .filterYoutubeShorts(hideYoutubeShorts)
                if (filteredItems.isEmpty()) null else section.copy(items = filteredItems)
              }
              .distinctBy {
                echo.music.iad1tya.ui.screens.home.HomeFeedComposer.normalizeTitle(it.title)
              }
          if (newSections.isNotEmpty()) {
            paginationFailStreak = 0
            extraHomeShelves.update { it + newSections }
            hasMoreFallbackChips.value = true
            return@launch
          }
        }

        // STAGE 3: Artist & Related Graph (works signed-in & anonymous!)
        val artistSeeds = buildArtistSeedIds()
        if (artistSeedCursor < artistSeeds.size) {
          homeFeedStage.value = echo.music.iad1tya.ui.screens.home.HomeFeedStage.ARTIST_GRAPH
          val batch = artistSeeds.drop(artistSeedCursor).take(2)
          artistSeedCursor += batch.size
          val newShelves =
            coroutineScope {
              batch.map { (artistId, artistName) ->
                async {
                  val page =
                    withTimeoutOrNull(8_000) { YouTube.artist(artistId).getOrNull() }
                      ?: return@async emptyList()
                  page.sections.mapNotNull { sec ->
                    val items =
                      sec.items
                        .filterExplicit(hideExplicit)
                        .filterVideoSongs(hideVideoSongs)
                        .filterYoutubeShorts(hideYoutubeShorts)
                    if (items.size < 3) null
                    else
                      HomePage.Section(
                        title = "${sec.title} • $artistName",
                        label = "More like $artistName",
                        thumbnail = page.artist.thumbnail,
                        endpoint = sec.moreEndpoint,
                        items = items.take(12),
                      )
                  }.take(2)
                }
              }.awaitAll().flatten()
            }
          if (newShelves.isNotEmpty()) {
            paginationFailStreak = 0
            extraHomeShelves.update { it + newShelves }
            hasMoreFallbackChips.value = true
            return@launch
          }
        }

        // STAGE 4: Explore Moods & Genres Browse Pages
        val moods = explorePage.value?.moodAndGenres.orEmpty()
        if (moodBrowseCursor < moods.size) {
          homeFeedStage.value = echo.music.iad1tya.ui.screens.home.HomeFeedStage.EXPLORE_GENRES
          val mood = moods[moodBrowseCursor++]
          val result =
            withTimeoutOrNull(8_000) {
              YouTube.browse(mood.endpoint.browseId, mood.endpoint.params).getOrNull()
            }
          val newShelves =
            result?.items.orEmpty().mapNotNull { group ->
              val items =
                group.items
                  .filterExplicit(hideExplicit)
                  .filterVideoSongs(hideVideoSongs)
                  .filterYoutubeShorts(hideYoutubeShorts)
              if (items.size < 3) null
              else
                HomePage.Section(
                  title = group.title?.takeIf { it.isNotBlank() } ?: mood.title,
                  label = mood.title,
                  thumbnail = null,
                  endpoint = mood.endpoint,
                  items = items.take(12),
                )
            }.take(2)
          if (newShelves.isNotEmpty()) {
            paginationFailStreak = 0
            extraHomeShelves.update { it + newShelves }
            hasMoreFallbackChips.value = true
            return@launch
          }
        }

        // STAGE 5: Taste-Seeded Infinite Playlist Radio
        val queries = buildTasteRadioQueries()
        if (queries.isNotEmpty() && extraHomeShelves.value.size < maxExtraShelves) {
          homeFeedStage.value = echo.music.iad1tya.ui.screens.home.HomeFeedStage.TASTE_RADIO
          val query = queries[tasteRadioCursor % queries.size]
          tasteRadioCursor++
          val searchResult =
            withTimeoutOrNull(8_000) {
              YouTube.search(query, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST).getOrNull()
            }
          val items =
            searchResult?.items.orEmpty()
              .filterExplicit(hideExplicit)
              .filterYoutubeShorts(hideYoutubeShorts)
              .take(12)
          if (items.size >= 3) {
            paginationFailStreak = 0
            extraHomeShelves.update {
              it +
                HomePage.Section(
                  title = query.replaceFirstChar { ch -> ch.uppercase() },
                  label = "Discover",
                  thumbnail = null,
                  endpoint = null,
                  items = items,
                )
            }
            hasMoreFallbackChips.value = extraHomeShelves.value.size < maxExtraShelves
          } else {
            paginationFailStreak++
            if (paginationFailStreak >= 2) {
              paginationError.value = "Couldn't load more recommendations"
            }
          }
        } else {
          hasMoreFallbackChips.value = false
        }
      } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
      } catch (e: Exception) {
        paginationFailStreak++
        reportException(e)
        paginationError.value = "Couldn't load more right now"
      } finally {
        _isLoadingMore.value = false
        infiniteStageMutex.unlock()
      }
    }
  }

  fun toggleFilterChip(chip: echo.music.iad1tya.ui.screens.home.HomeFilterChip?) {
    if (chip == null || chip.id == selectedFilterChip.value?.id) {
      genreFeedJob?.cancel()
      selectedFilterChip.value = null
      selectedGenreSections.value = emptyList()
      selectedGenreSubChips.value = emptyList()
      selectedGenreSubChip.value = null
      isLoadingGenreFeed.value = false
      toggleChip(null)
      return
    }
    when (chip.source) {
      echo.music.iad1tya.ui.screens.home.HomeFilterChipSource.SPOTIFY_GENRE -> {
        val card = chip.spotifyCard ?: return
        // Restore main Home page if we previously came from a YT chip
        previousHomePage.value?.let { homePage.value = it }
        previousHomePage.value = null
        selectedChip.value = null
        selectedFilterChip.value = chip
        selectedGenreSubChip.value = null
        loadSpotifyCategoryWithSwr(chip, card, subChip = null, forceRefresh = false)
      }
      echo.music.iad1tya.ui.screens.home.HomeFilterChipSource.YOUTUBE_CHIP -> {
        genreFeedJob?.cancel()
        selectedFilterChip.value = chip
        selectedGenreSections.value = emptyList()
        selectedGenreSubChips.value = emptyList()
        selectedGenreSubChip.value = null
        isLoadingGenreFeed.value = false
        toggleChip(chip.ytChip)
      }
      echo.music.iad1tya.ui.screens.home.HomeFilterChipSource.RADIO -> {
        // Handled directly by HomeHeader / HomeScreen's Radio tab toggle
        Unit
      }
    }
  }

  fun toggleGenreSubChip(subChip: echo.music.iad1tya.spotify.models.SpotifySubFilterChip?) {
    val activeChip = selectedFilterChip.value ?: return
    val card = activeChip.spotifyCard ?: return
    val nextSubChip =
      if (subChip == null || subChip.id == selectedGenreSubChip.value?.id) null
      else subChip
    selectedGenreSubChip.value = nextSubChip
    loadSpotifyCategoryWithSwr(activeChip, card, subChip = nextSubChip, forceRefresh = false)
  }

  private fun loadSpotifyCategoryWithSwr(
    chip: echo.music.iad1tya.ui.screens.home.HomeFilterChip,
    card: echo.music.iad1tya.spotify.models.SpotifyBrowseCard,
    subChip: echo.music.iad1tya.spotify.models.SpotifySubFilterChip?,
    forceRefresh: Boolean,
  ) {
    genreFeedJob?.cancel()
    val expectedChipId = chip.id
    val expectedSubId = subChip?.id
    genreFeedJob =
      viewModelScope.launch(Dispatchers.IO) {
        var hadCached = false
        if (!forceRefresh) {
          val cachedPair =
            echo.music.iad1tya.utils.runSuspendCatching {
                spotifyBrowseRepository.getCachedCategoryPage(card, subChip)
              }
              .getOrNull()
          if (cachedPair != null && selectedFilterChip.value?.id == expectedChipId && selectedGenreSubChip.value?.id == expectedSubId) {
            val (cachedPage, isFresh) = cachedPair
            hadCached = cachedPage.sections.isNotEmpty()
            if (hadCached) {
              selectedGenreSections.value = cachedPage.sections
              if (subChip == null || cachedPage.subChips.isNotEmpty()) {
                selectedGenreSubChips.value = cachedPage.subChips
              }
              isLoadingGenreFeed.value = false
              if (isFresh) return@launch
            }
          }
        }

        if (
          !hadCached &&
            !forceRefresh &&
            selectedFilterChip.value?.id == expectedChipId &&
            selectedGenreSubChip.value?.id == expectedSubId
        ) {
          selectedGenreSections.value = emptyList()
          if (subChip == null) selectedGenreSubChips.value = emptyList()
          isLoadingGenreFeed.value = true
        } else if (
          !hadCached &&
            selectedGenreSections.value.isEmpty() &&
            selectedFilterChip.value?.id == expectedChipId &&
            selectedGenreSubChip.value?.id == expectedSubId
        ) {
          isLoadingGenreFeed.value = true
        }

        try {
          val page =
            echo.music.iad1tya.utils.runSuspendCatching {
                spotifyBrowseRepository.loadCategoryPage(card, subChip = subChip, forceRefresh = forceRefresh)
              }
              .getOrNull()
          if (selectedFilterChip.value?.id == expectedChipId && selectedGenreSubChip.value?.id == expectedSubId) {
            if (page != null && page.sections.isNotEmpty()) {
              selectedGenreSections.value = page.sections
              if (subChip == null || page.subChips.isNotEmpty()) {
                selectedGenreSubChips.value = page.subChips
              }
            }
          }
        } finally {
          if (selectedFilterChip.value?.id == expectedChipId && selectedGenreSubChip.value?.id == expectedSubId) {
            isLoadingGenreFeed.value = false
          }
        }
      }
  }

  fun toggleChip(chip: HomePage.Chip?) {
    if (
      chip == null ||
        chip.title.equals("Podcasts", ignoreCase = true) ||
        chip.title.equals("Podcast", ignoreCase = true) ||
        (chip.title.equals(selectedChip.value?.title, ignoreCase = true) &&
          previousHomePage.value != null)
    ) {
      previousHomePage.value?.let { homePage.value = it }
      previousHomePage.value = null
      selectedChip.value = null
      return
    }

    if (selectedChip.value == null) {
      previousHomePage.value = homePage.value
    }

    viewModelScope.launch(Dispatchers.IO) { loadChip(chip) }
  }

  private suspend fun loadChip(chip: HomePage.Chip): Boolean {
    if (
      chip.title.equals("Podcasts", ignoreCase = true) ||
        chip.title.equals("Podcast", ignoreCase = true)
    ) {
      selectedChip.value = null
      return false
    }
    val hideExplicit = context.dataStore.get(HideExplicitKey, false)
    val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
    val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
    val browseId = chip.endpoint?.browseId ?: "FEmusic_home"
    val nextSections =
      YouTube.home(browseId = browseId, params = chip.endpoint?.params).getOrNull() ?: return false

    val isPodcastChip = chip.title.contains("podcast", ignoreCase = true)

    homePage.value =
      nextSections.copy(
        chips = homePage.value?.chips,
        sections =
          PodcastProgress.withoutContinueShelf(
              nextSections.sections,
              context.getString(R.string.continue_listening),
            )
            .filterNot { it.isStationListenTogether || isListenAgain(it) }
            .mapNotNull { section ->
              val filteredItems =
                section.items
                  .let { items ->
                    if (isPodcastChip) {
                      items.filter {
                        (it is SongItem && it.isPodcastEpisode) ||
                          (it is PlaylistItem && it.isPodcast)
                      }
                    } else {
                      items
                    }
                  }
                  .filterExplicit(hideExplicit)
                  .filterVideoSongs(hideVideoSongs)
                  .filterYoutubeShorts(hideYoutubeShorts)
              if (filteredItems.isEmpty()) null else section.copy(items = filteredItems)
            },
      )
    selectedChip.value = chip
    return true
  }

  private suspend fun loadAccountPlaylists() = accountPlaylistMutex.withLock {
    fetchAccountPlaylists()
  }

  private suspend fun fetchAccountPlaylists() {
    val cookie = YouTube.cookie ?: return
    val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)
    YouTube.library("FEmusic_liked_playlists")
      .completed()
      .onSuccess {
        if (YouTube.cookie != cookie) return@onSuccess
        accountPlaylists.value =
          it.items
            .filterIsInstance<PlaylistItem>()
            .filterNot { it.id == "SE" }
            .filterYoutubeShorts(hideYoutubeShorts)
      }
      .onFailure { reportException(it) }

    if (YouTube.cookie != cookie) return
    // Avoid crawling every playlist (.completed()) during the cold-start Home window.
    // The redesigned Home no longer depends on carouselAccountSongs on Frame 1.
    if (!context.dataStore.get(ShowHomeHeroCarouselKey, false)) return
    kotlinx.coroutines.delay(8_000L)
    if (YouTube.cookie != cookie) return
    val playlists = accountPlaylists.value.orEmpty()
    val semaphore = Semaphore(3)
    val songs = coroutineScope {
      val library = async {
        val result =
          withTimeoutOrNull(15000) {
              YouTube.library("FEmusic_liked_videos")
                .completed()
                .getOrNull()
                ?.items
                .orEmpty()
                .filterIsInstance<SongItem>()
            }
            .orEmpty()
        addCarouselAccountSongs(cookie, result)
        result
      }
      val playlistSongs =
        (listOf("LM") + playlists.map { it.id })
          .distinct()
          .filterNot { it == "SE" || (hideYoutubeShorts && it.startsWith("SS")) }
          .map { id ->
            async {
              semaphore.withPermit {
                var firstSongs = emptyList<SongItem>()
                withTimeoutOrNull(15000) {
                  val page = YouTube.playlist(id)
                  firstSongs = page.getOrNull()?.songs.orEmpty()
                  addCarouselAccountSongs(cookie, firstSongs)
                  val allSongs = page.completed().getOrNull()?.songs ?: firstSongs
                  addCarouselAccountSongs(cookie, allSongs)
                  allSongs
                } ?: firstSongs
              }
            }
          }
          .awaitAll()
      library.await() + playlistSongs.flatten()
    }
    if (YouTube.cookie == cookie) {
      carouselAccountSongs.update { current -> (current + songs).distinctBy { it.id } }
      if (
        carouselRadioSongs.value.isEmpty() &&
          songs.isNotEmpty() &&
          context.dataStore.get(ShowHomeHeroCarouselKey, true)
      ) {
        loadCarouselRadioSongs()
      }
    }
  }

  private fun addCarouselAccountSongs(cookie: String, songs: List<SongItem>) {
    if (YouTube.cookie == cookie) {
      carouselAccountSongs.update { current -> (current + songs).distinctBy { it.id } }
    }
  }

  private suspend fun loadCarouselRadioSongs() {
    val disliked =
      context.dataStore.get(DislikedSongsKey, emptySet()).map { it.substringBefore("||") }.toSet()
    val seeds =
      selectHeroCarouselSongs(
        recentlyPlayed =
          database
            .recentlyPlayedSongs()
            .first()
            .filterNot { it.song.isLocal }
            .map { it.toCarouselSong() },
        library =
          database
            .carouselLibrarySongs()
            .first()
            .filterNot { it.song.isLocal }
            .map { it.toCarouselSong() },
        account = carouselAccountSongs.value,
        excludedSongIds = database.hiddenFromQuickPicksSongIds().first().toSet() + disliked,
        blockedArtists = context.dataStore.get(BlockedArtistsKey, emptySet()),
        recommendations = emptyList(),
        hideExplicit = context.dataStore.get(HideExplicitKey, false),
        hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false),
        limit = 3,
      )
    carouselRadioSongs.value = coroutineScope {
      seeds
        .map { seed ->
          async {
            withTimeoutOrNull(15000) {
                val next = YouTube.next(WatchEndpoint(videoId = seed.id)).getOrNull()
                val related = next?.relatedEndpoint?.let { YouTube.related(it).getOrNull()?.songs }
                (related.orEmpty() + next?.items.orEmpty()).filterNot { it.id == seed.id }
              }
              .orEmpty()
          }
        }
        .awaitAll()
        .flatten()
        .distinctBy { it.id }
    }
  }

  private fun normalizeSpotlightArtistName(raw: String): String =
    raw.lowercase()
      .replace(Regex("[^a-z0-9 ]"), " ")
      .trim()
      .replace(Regex("\\s+"), " ")

  private suspend fun loadPersonalizedSpotlight(
    exploreNewReleases: List<AlbumItem>,
    hideExplicit: Boolean,
  ) {
    val prefs = context.dataStore.data.first()
    val blockedRaw = prefs[echo.music.iad1tya.constants.BlockedArtistsKey] ?: emptySet()
    val (blockedIds, blockedNames) =
      com.music.echo.spotify.RecommendationRanker.parseBlockedArtists(blockedRaw)

    val followedArtists =
      runCatching { database.artistsBookmarkedByCreateDateAsc().first() }.getOrDefault(emptyList())
    val recentFromMs = System.currentTimeMillis() - 30L * 86_400_000L
    val recentArtists =
      runCatching { database.mostPlayedArtists(recentFromMs, limit = 15).first() }
        .getOrDefault(emptyList())

    val eligibleArtists =
      (followedArtists + recentArtists)
        .filter { artist ->
          artist.artist.isYouTubeArtist &&
            artist.id !in blockedIds &&
            normalizeSpotlightArtistName(artist.artist.name) !in blockedNames
        }
        .distinctBy { it.id }

    if (eligibleArtists.isEmpty()) {
      spotlightCandidates = emptyList()
      spotlightRelease.value = null
      return
    }

    val eligibleById = eligibleArtists.associateBy { it.id }
    val eligibleByName =
      eligibleArtists
        .mapNotNull { a ->
          val key = normalizeSpotlightArtistName(a.artist.name)
          if (key.isNotBlank()) key to a else null
        }
        .toMap()

    val matched = LinkedHashMap<String, echo.music.iad1tya.ui.screens.home.PersonalizedSpotlight>()

    // Step A: Match YouTube Music's New Releases feed strictly against followed/recent artists.
    for (album in exploreNewReleases) {
      if (hideExplicit && album.explicit) continue
      if (echo.music.iad1tya.ui.screens.home.HomeFeedComposer.isLikelyVideoThumbnail(album)) continue
      val matchedArtist =
        album.artists.orEmpty().firstNotNullOfOrNull { ref ->
          ref.id?.let { eligibleById[it] }
            ?: eligibleByName[normalizeSpotlightArtistName(ref.name)]
        } ?: continue
      matched.putIfAbsent(
        album.id,
        echo.music.iad1tya.ui.screens.home.PersonalizedSpotlight(
          item = album,
          artistName = matchedArtist.artist.name,
          artistAvatarUrl = matchedArtist.artist.thumbnailUrl,
        ),
      )
    }

    // Step B: If fewer than 3 matches, check up to 4 eligible artists for an explicit
    // "Latest release" / "New release" section only — never older catalog albums.
    if (matched.size < 3) {
      val seed = carouselShuffleSeed.value
      val toCheck = eligibleArtists.shuffled(Random(seed)).take(4)
      val fetched =
        coroutineScope {
          toCheck
            .map { artist ->
              async(Dispatchers.IO) {
                val page =
                  withTimeoutOrNull(6_000L) { YouTube.artist(artist.id).getOrNull() }
                    ?: return@async null
                val latestSection =
                  page.sections.firstOrNull { section ->
                    val t = section.title.lowercase()
                    t.contains("latest release") || t.contains("new release")
                  } ?: return@async null
                val album =
                  latestSection.items
                    .filterIsInstance<AlbumItem>()
                    .firstOrNull { item ->
                      (!hideExplicit || !item.explicit) &&
                        !echo.music.iad1tya.ui.screens.home.HomeFeedComposer
                          .isLikelyVideoThumbnail(item)
                    } ?: return@async null
                echo.music.iad1tya.ui.screens.home.PersonalizedSpotlight(
                  item = album,
                  artistName = artist.artist.name,
                  artistAvatarUrl = artist.artist.thumbnailUrl ?: page.artist.thumbnail,
                )
              }
            }
            .awaitAll()
            .filterNotNull()
        }
      for (entry in fetched) {
        matched.putIfAbsent(entry.item.id, entry)
      }
    }

    val candidates = matched.values.toList()
    spotlightCandidates = candidates
    val spPrefs = context.getSharedPreferences("home_spotlight", Context.MODE_PRIVATE)
    val savedIndex = spPrefs.getInt("rotation_idx", 0)
    spotlightRotationIndex = maxOf(spotlightRotationIndex, savedIndex)
    spotlightRelease.value =
      if (candidates.isEmpty()) null
      else candidates[spotlightRotationIndex.mod(candidates.size)]
  }

  private var isAutoRefreshingSpotify = false
  private var lastHomeAutoRefreshMs = System.currentTimeMillis()

  /**
   * Refreshes both Spotify Home (when connected) and YouTube Music Home in the background on warm
   * app resume whenever the cached feed is older than 30 minutes.
   * Safe against rate limits via TTL + single-flight guard + RecommendationCircuitBreaker.
   */
  fun refreshSpotifyIfStale() {
    if (isAutoRefreshingSpotify) return
    val now = System.currentTimeMillis()
    val staleByTimer = now - lastHomeAutoRefreshMs >= 30L * 60 * 1000L
    viewModelScope.launch {
      val spDc = context.dataStore.data.first()[SpotifySpDcKey].orEmpty()
      val spotifyStale =
        if (spDc.isNotBlank()) {
          val key = spotifyHomeSectionsCache.accountKeyFor(spDc)
          val cached = spotifyHomeSectionsCache.read(key)
          cached == null || !cached.isFresh()
        } else {
          false
        }
      if (!staleByTimer && !spotifyStale) return@launch
      isAutoRefreshingSpotify = true
      lastHomeAutoRefreshMs = now
      try {
        // Refresh YouTube Music Home feed (always) + Spotify recommendations/sections (if connected)
        load()
      } finally {
        isAutoRefreshingSpotify = false
      }
    }
  }

  fun refresh() {
    if (isRefreshing.value) return
    carouselShuffleSeed.value = Random.nextInt()
    maybeRefreshPillShuffle(force = true)
    spotlightRotationIndex++
    runCatching {
      context.getSharedPreferences("home_spotlight", Context.MODE_PRIVATE)
        .edit()
        .putInt("rotation_idx", spotlightRotationIndex)
        .apply()
    }
    if (spotlightCandidates.isNotEmpty()) {
      spotlightRelease.value =
        spotlightCandidates[spotlightRotationIndex.mod(spotlightCandidates.size)]
    }
    selectedFilterChip.value?.let { active ->
      val card = active.spotifyCard
      if (active.source == echo.music.iad1tya.ui.screens.home.HomeFilterChipSource.SPOTIFY_GENRE && card != null) {
        loadSpotifyCategoryWithSwr(active, card, subChip = selectedGenreSubChip.value, forceRefresh = true)
      }
    }
    fallbackChipCursor = 0
    artistSeedCursor = 0
    moodBrowseCursor = 0
    tasteRadioCursor = 0
    paginationFailStreak = 0
    paginationError.value = null
    // Preserve visible cached extraHomeShelves during SWR pull-to-refresh (no skeleton flash).
    homeFeedStage.value = echo.music.iad1tya.ui.screens.home.HomeFeedStage.PRIMARY_HOME
    hasMoreFallbackChips.value = true
    // Rotate mood chips on manual refresh so different moods appear first
    homePage.value?.let { page ->
      val existingChips = page.chips
      if (!existingChips.isNullOrEmpty() && existingChips.size > 1) {
        homePage.value = page.copy(chips = existingChips.shuffled())
      }
    }
    viewModelScope.launch(Dispatchers.IO) {
      try {
        isRefreshing.value = true
        // Manual pull-to-refresh bypasses the 30-min Spotify caches AND resets tripped
        // Home/Browse circuit breakers so fresh live mixes retry immediately.
        runCatching { SpotifyQuickTilesCache.clearAll(context) }
        runCatching { SpotifyHomeSectionsCache.clearAll(context) }
        runCatching { loadSpotifyRecommendationsUseCase.resetHomeCircuitBreakers() }
        loadSpotifyRecommendationsUseCase.clearHomeSections()
        // load() rebuilds the main Home; a selected visible chip keeps showing its own page.
        val chip = selectedChip.value
        load(isRefresh = true)
        val isHiddenChip =
          chip?.title?.equals("Podcasts", ignoreCase = true) == true ||
            chip?.title?.equals("Podcast", ignoreCase = true) == true
        if (chip != null && !isHiddenChip) {
          previousHomePage.value = homePage.value
          if (!loadChip(chip)) {
            selectedChip.value = null
            previousHomePage.value = null
          }
        } else if (isHiddenChip) {
          selectedChip.value = null
          previousHomePage.value = null
        }
      } finally {
        isRefreshing.value = false
      }
    }

    viewModelScope.launch(Dispatchers.IO) { syncUtils.tryAutoSync() }
  }

  init {
    // Load pill shuffle seed off the Main thread (never in constructor).
    viewModelScope.launch(Dispatchers.IO) {
      pillShuffleSeed.value = loadOrInitPillShuffleSeed()
    }

    // Keep "Picked for you" synced to latest loaded feeds & QuickResume (dedupes against 2x4 grid)
    // without overriding its 3h/20m timers.
    viewModelScope.launch(Dispatchers.IO) {
      combine(spotifyHomeSections, homePage, accountPlaylists, quickTiles) { sp, yt, acc, tiles ->
        val tileKey = tiles.take(8).joinToString(",") { it.spotifyPlaylistId ?: it.key }
        "${sp.size}|${yt?.sections?.size ?: 0}|${acc?.size ?: 0}|$tileKey"
      }
        .distinctUntilChanged()
        .collect {
          refreshPickedForYouIfDue()
        }
    }

    // Auto-refresh cleanly on Offline -> Online reconnect so stale feeds & missing Canvas URLs wake up.
    viewModelScope.launch(Dispatchers.IO) {
      var wasOffline = echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value
      echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline
        .collect { isOffline ->
          if (wasOffline && !isOffline) {
            refreshSpotifyIfStale()
            refreshPickedForYouIfDue()
            val currentItems = _pickedForYouItems.value
            if (currentItems.isNotEmpty()) {
              resolveLeadTracksForPickedCards(
                items = currentItems.take(5),
                forceRetryMissingCanvas = true,
              )
            }
          }
          wasOffline = isOffline
        }
    }

    // Self-heal missing or placeholder podcast episode metadata so Home Quick Grid never shows
    // "Saved episode" or blank icons.
    viewModelScope.launch(Dispatchers.IO) {
      PodcastProgress.entries.collect { entries ->
        val missingIds = entries.values.filter { it.needsMetadata }.map { it.id }
        if (missingIds.isNotEmpty()) {
          PodcastProgress.hydrateMissingMetadata(missingIds, database)
        }
      }
    }

    // The optional sections follow their settings at once: turned on, they load without a
    // refresh of Home; turned off, their data is dropped.
    viewModelScope.launch(Dispatchers.IO) {
      context.dataStore.data
        .map { it[ShowHomeCommunityKey] ?: false }
        .distinctUntilChanged()
        .drop(1)
        .collect { enabled ->
          if (enabled) getCommunityPlaylists() else communityPlaylists.value = null
        }
    }
    viewModelScope.launch(Dispatchers.IO) {
      context.dataStore.data
        .map { it[ShowHomeHeroCarouselKey] ?: true }
        .distinctUntilChanged()
        .drop(1)
        .collect { enabled ->
          if (enabled) {
            loadAccountPlaylists()
            loadCarouselRadioSongs()
          } else {
            carouselRadioSongs.value = emptyList()
          }
        }
    }

    viewModelScope.launch(Dispatchers.IO) {
      context.dataStore.data
        .map {
          (try {
            it[InnerTubeCookieKey]
          } catch (e: Exception) {
            null
          })
        }
        .distinctUntilChanged()
        .first()

      load()
    }

    viewModelScope.launch(Dispatchers.IO) {
      kotlinx.coroutines.delay(12_000L)
      syncUtils.tryAutoSync()
    }

    viewModelScope.launch(Dispatchers.IO) {
      context.dataStore.data
        .map {
          (try {
            it[InnerTubeCookieKey]
          } catch (e: Exception) {
            null
          })
        }
        .distinctUntilChanged()
        .collectLatest { cookie ->
          carouselAccountSongs.value = emptyList()
          accountPlaylists.value = null
          spotlightCandidates = emptyList()
          spotlightRelease.value = null
          spotlightRotationIndex = 0
          if (!cookie.isNullOrEmpty()) {
            YouTube.cookie = cookie
            // Seed persisted account name immediately so UI never flashes "Guest" offline
            val cachedName =
              context.dataStore.get(echo.music.iad1tya.constants.AccountNameKey, "").trim()
            if (cachedName.isNotEmpty()) {
              accountName.value = cachedName
            }
            YouTube.accountInfo()
              .onSuccess { info ->
                accountName.value = info.name
                accountImageUrl.value = info.thumbnailUrl
              }
              .onFailure { reportException(it) }
            loadAccountPlaylists()
          } else {
            YouTube.cookie = null
            accountName.value = "Guest"
            accountImageUrl.value = null
          }
        }
    }

    viewModelScope.launch(Dispatchers.IO) {
      context.dataStore.data
        .map {
          (try {
            it[HideYoutubeShortsKey]
          } catch (e: Exception) {
            null
          }) ?: false
        }
        .distinctUntilChanged()
        .collect {
          if (YouTube.cookie != null && accountPlaylists.value != null) {
            loadAccountPlaylists()
          }
        }
    }
  }
}
