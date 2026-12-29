package echo.music.iad1tya.spotify

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.spotify.models.BrowseSectionKind
import echo.music.iad1tya.spotify.models.SpotifyBrowseCard
import echo.music.iad1tya.spotify.models.SpotifyBrowseHub
import echo.music.iad1tya.spotify.models.SpotifyBrowseSection
import echo.music.iad1tya.spotify.models.SpotifyCategoryPage
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection
import echo.music.iad1tya.spotify.models.SpotifySimpleArtist
import echo.music.iad1tya.spotify.models.SpotifySubFilterChip
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

/**
 * Single cached source of truth for Spotify Browse categories (`More for you`, `Genres`,
 * `Podcasts`, `Explore`) powering both the **Home top genre pills** and the **Search / Browse hub**.
 *
 * Zero-blank cascade:
 * 1. Live `Spotify.browseAll()` GQL -> persisted per-account (30m fresh / 7d stale fallback).
 * 2. Cached `spotify_browse_hub_<accountKey>.json` if fresh or on transient error / `412`.
 * 3. Curated Indian + Global Spotify-backed fallback hub (every card resolves LIVE Spotify playlists
 *    via `Spotify.search()` when tapped!).
 * 4. Returns `null` only when Spotify is disconnected so UI cleanly falls back to YouTube Music.
 */
@Singleton
class SpotifyBrowseRepository
@Inject
constructor(
  @ApplicationContext private val context: Context,
) {
  @Serializable
  private data class CachedBrowseEnvelope(
    val accountKey: String,
    val updatedAtMs: Long,
    val hub: SpotifyBrowseHub,
  ) {
    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
      echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(nowMs, updatedAtMs, FRESH_TTL_MS)

    fun isUsable(nowMs: Long = System.currentTimeMillis()): Boolean =
      hub.sections.isNotEmpty() &&
        echo.music.iad1tya.utils.AtomicFileWriter.withinWindow(nowMs, updatedAtMs, STALE_MAX_MS)
  }

  private data class CachedCategoryFeed(
    val page: SpotifyCategoryPage,
    val cachedAtMs: Long,
  )

  private val cacheDir = File(context.applicationContext.filesDir, "rec_cache").apply { mkdirs() }
  private val categoryDiskCache = SpotifyCategoryFeedCache(context)
  private val circuitBreaker = com.music.echo.spotify.RecommendationCircuitBreaker(context)
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }
  private val cacheLock = Any()
  private val categoryFeedCache =
    object : LinkedHashMap<String, CachedCategoryFeed>(32, 0.75f, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, CachedCategoryFeed>?,
      ): Boolean = size > MAX_MEMORY_CATEGORY_FEEDS
    }
  private val lastDiskPruneMs = AtomicLong(0L)

  init {
    context.applicationContext.registerComponentCallbacks(
      object : ComponentCallbacks2 {
        override fun onTrimMemory(level: Int) {
          if (
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
              level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
          ) {
            synchronized(cacheLock) { categoryFeedCache.clear() }
          }
        }

        override fun onConfigurationChanged(newConfig: Configuration) = Unit

        @Deprecated("Deprecated in Java")
        override fun onLowMemory() {
          synchronized(cacheLock) { categoryFeedCache.clear() }
        }
      },
    )
  }

  private fun getCachedMem(key: String): CachedCategoryFeed? =
    synchronized(cacheLock) { categoryFeedCache[key] }

  private fun putCachedMem(key: String, value: CachedCategoryFeed) {
    synchronized(cacheLock) { categoryFeedCache[key] = value }
  }

  private fun pruneRecCacheIfNeeded(force: Boolean = false) {
    val now = System.currentTimeMillis()
    val prev = lastDiskPruneMs.get()
    if (!force && now - prev < DISK_PRUNE_INTERVAL_MS) return
    if (!force && !lastDiskPruneMs.compareAndSet(prev, now)) return
    runCatching {
      val files = cacheDir.listFiles()?.filter { it.isFile } ?: return@runCatching
      var totalBytes = files.sumOf { it.length() }
      if (files.size <= MAX_REC_CACHE_FILES && totalBytes <= MAX_REC_CACHE_BYTES) {
        return@runCatching
      }
      val sorted = files.sortedBy { it.lastModified() }
      var remaining = files.size
      for (file in sorted) {
        if (remaining <= MAX_REC_CACHE_FILES && totalBytes <= MAX_REC_CACHE_BYTES) break
        val len = file.length()
        if (file.delete()) {
          remaining--
          totalBytes -= len
        }
      }
    }.onFailure { Timber.tag(TAG).w("Failed pruning rec_cache: ${it.message}") }
  }

  private fun accountKeyFor(spDc: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(spDc.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }.take(12)
  }

  private fun cacheFile(accountKey: String): File =
    File(cacheDir, "spotify_browse_hub_$accountKey.json")

  private fun readEnvelope(accountKey: String): CachedBrowseEnvelope? =
    runCatching {
      val f = cacheFile(accountKey)
      if (!f.isFile) return null
      json.decodeFromString<CachedBrowseEnvelope>(f.readText())
    }.getOrNull()

  private fun writeEnvelope(accountKey: String, hub: SpotifyBrowseHub) {
    runCatching {
      val target = cacheFile(accountKey)
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(
        target,
        json.encodeToString(
          CachedBrowseEnvelope(
            accountKey = accountKey,
            updatedAtMs = System.currentTimeMillis(),
            hub = hub,
          ),
        ),
      )
      pruneRecCacheIfNeeded()
    }.onFailure { Timber.tag(TAG).w("Failed writing browse hub cache: ${it.message}") }
  }

  fun clearAllCaches() {
    synchronized(cacheLock) { categoryFeedCache.clear() }
    categoryDiskCache.clearAll()
    runCatching {
      cacheDir.listFiles()
        ?.filter { it.name.startsWith("spotify_browse_hub_") }
        ?.forEach { it.delete() }
    }
  }

  suspend fun getBrowseHub(forceRefresh: Boolean = false): SpotifyBrowseHub? =
    withContext(Dispatchers.IO) {
      val session = SpotifySessionManager.getSession(context)
      val spDc = session?.spDc?.takeIf { it.isNotBlank() } ?: return@withContext null
      val accountKey = accountKeyFor(spDc)
      val cached = readEnvelope(accountKey)

      if (!forceRefresh && cached != null && cached.isFresh()) {
        return@withContext filterPlayableHub(cached.hub)
      }

      // Ensure valid access token before Pathfinder query
      SpotifySessionManager.getValidAccessToken(context)

      if (circuitBreaker.canAttempt(com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_ALL)) {
        val liveResult = executeWithTokenRetry { Spotify.browseAll() }
        val liveHub = liveResult.getOrNull()?.let { filterPlayableHub(it) }
        if (liveHub != null && liveHub.sections.isNotEmpty()) {
          circuitBreaker.recordSuccess(com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_ALL)
          writeEnvelope(accountKey, liveHub)
          return@withContext liveHub
        }

        val err = liveResult.exceptionOrNull()
        if (err != null) {
          circuitBreaker.recordFailure(com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_ALL, err)
        }
        if ((err as? Spotify.SpotifyException)?.statusCode == 412) {
          Timber.tag(TAG).w("Spotify browseAll hash expired (412) — using cache/curated hub")
          Spotify.onHashExpired?.invoke("browseAll")
        } else if (err != null) {
          Timber.tag(TAG).w("Spotify browseAll failed: ${err.message}")
        }
      }

      if (cached != null && cached.isUsable()) {
        return@withContext filterPlayableHub(cached.hub)
      }

      val baseFallback = filterPlayableHub(curatedFallbackHub())
      val enriched = enrichHubWithLiveCovers(baseFallback)
      if (enriched.sections.flatMap { it.items }.any { !it.imageUrl.isNullOrBlank() }) {
        writeEnvelope(accountKey, enriched)
      }
      enriched
    }

  /**
   * Resolves real Spotify playlist covers for fallback Browse Hub cards (parallel, bounded
   * timeout) so Search Hub never uses fake stock photos. Result is persisted for 24h.
   */
  private suspend fun enrichHubWithLiveCovers(hub: SpotifyBrowseHub): SpotifyBrowseHub =
    coroutineScope {
      val needsArt =
        hub.sections
          .flatMap { it.items }
          .filter { it.imageUrl.isNullOrBlank() }
          .distinctBy { it.pageId }
          .take(16)
      if (needsArt.isEmpty()) return@coroutineScope hub

      val coverByPageId =
        withTimeoutOrNull(4_500L) {
          needsArt
            .map { card ->
              async {
                val thumb =
                  runCatching {
                      Spotify.search(
                          query = card.fallbackQuery,
                          types = listOf("playlist"),
                          limit = 1,
                        )
                        .getOrNull()
                        ?.playlists
                        ?.items
                        ?.firstOrNull()
                        ?.let { SpotifyMapper.getPlaylistThumbnail(it) }
                    }
                    .getOrNull()
                card.pageId to thumb
              }
            }
            .map { it.await() }
            .filter { !it.second.isNullOrBlank() }
            .associate { it.first to it.second }
        }.orEmpty()

      if (coverByPageId.isEmpty()) return@coroutineScope hub
      hub.copy(
        source = "spotify_live_enriched_hub",
        sections =
          hub.sections.map { sec ->
            sec.copy(
              items =
                sec.items.map { card ->
                  coverByPageId[card.pageId]?.let { cover -> card.copy(imageUrl = cover) } ?: card
                },
            )
          },
      )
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

  private fun categoryCacheSlug(
    card: SpotifyBrowseCard,
    subChip: SpotifySubFilterChip? = null,
  ): String =
    if (subChip != null) "${card.pageId}__${subChip.id}"
    else "${card.pageId}_${card.fallbackQuery.lowercase()}"

  /**
   * Returns any cached (fresh or stale up to 7d) [SpotifyCategoryPage] immediately for zero-flash
   * pill switching and instant cold-start persistence, along with a freshness flag for SWR.
   */
  suspend fun getCachedCategoryPage(
    card: SpotifyBrowseCard,
    subChip: SpotifySubFilterChip? = null,
  ): Pair<SpotifyCategoryPage, Boolean>? =
    withContext(Dispatchers.IO) {
      val session = SpotifySessionManager.getSession(context)
      val spDc = session?.spDc?.takeIf { it.isNotBlank() } ?: return@withContext null
      val accountKey = accountKeyFor(spDc)
      val slug = categoryCacheSlug(card, subChip)
      val memKey = "$accountKey:$slug"
      val now = System.currentTimeMillis()
      getCachedMem(memKey)?.let { mem ->
        val fresh = (now - mem.cachedAtMs) < SpotifyCategoryFeedCache.FRESH_TTL_MS
        return@withContext mem.page to fresh
      }
      val disk = categoryDiskCache.read(accountKey, slug) ?: return@withContext null
      if (!disk.isUsable(now)) return@withContext null
      val page = disk.toCategoryPage()
      putCachedMem(memKey, CachedCategoryFeed(page, disk.updatedAtMs))
      page to disk.isFresh(now)
    }

  /**
   * Loads full, server-driven sections for a selected Spotify genre/category pill (or sub-chip).
   *
   * Priority:
   * 1. Account-scoped disk + memory cache (30m fresh / 7d stale SWR fallback).
   * 2. Live `Spotify.browsePage(uri)` when URI is a real Spotify page/genre URI — preserves exact
   *    server order, ALL section types, and Spotify's own sub-filter chips (zero hardcoding).
   * 3. Dynamic multi-shelf fallback via parallel `Spotify.search(types = playlist, album, artist,
   *    track)` + contextual sub-queries so pills ALWAYS feel rich, varied, and scrollable even
   *    when `browsePage` is disabled or returns `412`.
   */
  suspend fun loadCategoryPage(
    card: SpotifyBrowseCard,
    subChip: SpotifySubFilterChip? = null,
    forceRefresh: Boolean = false,
  ): SpotifyCategoryPage =
    withContext(Dispatchers.IO) {
      val session = SpotifySessionManager.getSession(context)
      val spDc = session?.spDc?.takeIf { it.isNotBlank() }
        ?: return@withContext SpotifyCategoryPage(card.title, emptyList())
      val accountKey = accountKeyFor(spDc)
      val slug = categoryCacheSlug(card, subChip)
      val memKey = "$accountKey:$slug"
      val now = System.currentTimeMillis()

      if (!forceRefresh) {
        getCachedMem(memKey)?.let { mem ->
          if (now - mem.cachedAtMs < SpotifyCategoryFeedCache.FRESH_TTL_MS) {
            return@withContext mem.page
          }
        }
        val disk = categoryDiskCache.read(accountKey, slug)
        if (disk != null && disk.isFresh(now)) {
          val page = disk.toCategoryPage()
          putCachedMem(memKey, CachedCategoryFeed(page, disk.updatedAtMs))
          return@withContext page
        }
      }

      SpotifySessionManager.getValidAccessToken(context)

      val targetUri = subChip?.uri?.takeIf { it.isNotBlank() } ?: card.uri
      // 1. Try real Spotify browsePage GQL if URI is a genuine Spotify page/genre URI
      if (
        (targetUri.startsWith("spotify:page:") || targetUri.startsWith("spotify:genre:")) &&
          circuitBreaker.canAttempt(com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_PAGE)
      ) {
        val pageRes = executeWithTokenRetry { Spotify.browsePage(targetUri) }
        val livePage = pageRes.getOrNull()
        val liveSections = livePage?.sections.orEmpty().filter { it.items.isNotEmpty() }
        if (livePage != null && liveSections.isNotEmpty()) {
          circuitBreaker.recordSuccess(com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_PAGE)
      val page =
        livePage.copy(
          title = livePage.title.ifBlank { subChip?.title ?: card.title },
          sections = liveSections,
          source = "spotify_browse_page",
          headerImageUrl = livePage.headerImageUrl ?: card.imageUrl,
          headerColorHex = livePage.headerColorHex ?: card.backgroundColorHex,
        )
          putCachedMem(memKey, CachedCategoryFeed(page, now))
          categoryDiskCache.write(accountKey, slug, page, now)
          pruneRecCacheIfNeeded()
          return@withContext page
        }
        val err = pageRes.exceptionOrNull()
        if (err != null) {
          circuitBreaker.recordFailure(com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_PAGE, err)
        }
        if ((err as? Spotify.SpotifyException)?.statusCode == 412) {
          Spotify.onHashExpired?.invoke("browsePage")
        }
      }

      // 2. Dynamic multi-shelf fallback via parallel Spotify searchDesktop queries
      val builtPage = buildMultiShelfFallbackPage(card, subChip)
      if (builtPage.sections.isNotEmpty()) {
        putCachedMem(memKey, CachedCategoryFeed(builtPage, now))
        categoryDiskCache.write(accountKey, slug, builtPage, now)
        pruneRecCacheIfNeeded()
        return@withContext builtPage
      }

      // 3. Stale disk fallback so users never see an empty screen on transient network errors
      val stale = categoryDiskCache.read(accountKey, slug)
      if (stale != null && stale.isUsable(now)) {
        return@withContext stale.toCategoryPage()
      }
      SpotifyCategoryPage(title = subChip?.title ?: card.title, sections = emptyList())
    }

  /** Backward-compatible convenience wrapper returning only sections. */
  suspend fun loadCategoryFeed(
    card: SpotifyBrowseCard,
    forceRefresh: Boolean = false,
  ): List<SpotifyHomeFeedSection> = loadCategoryPage(card, subChip = null, forceRefresh = forceRefresh).sections

  private suspend fun buildMultiShelfFallbackPage(
    card: SpotifyBrowseCard,
    subChip: SpotifySubFilterChip?,
  ): SpotifyCategoryPage = coroutineScope {
    val activeTitle = subChip?.title ?: card.title
    val baseQuery = (subChip?.query ?: card.fallbackQuery).trim().ifBlank { activeTitle }

    val primaryDeferred = async {
      withTimeoutOrNull(6_000L) {
        executeWithTokenRetry {
          Spotify.search(
            query = baseQuery,
            types = listOf("playlist", "album", "artist", "track"),
            limit = 24,
          )
        }.getOrNull()
      }
    }

    val subChipDescriptors =
      if (subChip == null) {
        listOf(
          SpotifySubFilterChip(id = "${card.pageId}_workout", title = "$activeTitle Workout", query = "$baseQuery workout"),
          SpotifySubFilterChip(id = "${card.pageId}_love", title = "$activeTitle Love", query = "$baseQuery love romantic"),
          SpotifySubFilterChip(id = "${card.pageId}_hip_hop", title = "$activeTitle Hip Hop", query = "$baseQuery hip hop"),
          SpotifySubFilterChip(id = "${card.pageId}_chill", title = "$activeTitle Chill", query = "$baseQuery chill"),
        )
      } else {
        emptyList()
      }

    // Fan out contextual sub-queries in parallel so the category feed scrolls richly like Spotify.
    val subShelfQueries =
      if (subChip == null) {
        listOf(
          "$activeTitle Hip Hop" to "$baseQuery hip hop",
          "$activeTitle Love" to "$baseQuery love",
          "$activeTitle Mood Booster" to "$baseQuery hits party",
          "Up Next in $activeTitle" to "$baseQuery new releases",
        )
      } else {
        emptyList()
      }

    val subShelfDeferreds =
      subShelfQueries.map { (shelfTitle, q) ->
        async {
          shelfTitle to
            withTimeoutOrNull(5_500L) {
              executeWithTokenRetry {
                Spotify.search(
                  query = q,
                  types = listOf("playlist", "album"),
                  limit = 16,
                )
              }.getOrNull()
            }
        }
      }

    val primary = primaryDeferred.await()
    val sections = mutableListOf<SpotifyHomeFeedSection>()
    val seenPlaylistIds = HashSet<String>()
    val seenAlbumIds = HashSet<String>()

    if (primary != null) {
      val playlists =
        primary.playlists?.items.orEmpty()
          .filter { it.id.isNotBlank() && it.name.isNotBlank() && seenPlaylistIds.add(it.id) }
      if (playlists.isNotEmpty()) {
        sections +=
          SpotifyHomeFeedSection(
            sectionUri = "cadence:genre:${card.pageId}:playlists",
            title = "Popular $activeTitle playlists",
            typename = "SpotifyGenrePlaylistsSection",
            totalCount = playlists.size,
            items =
              playlists.map { pl ->
                SpotifyHomeFeedItem.Playlist(
                  uri = pl.uri ?: "spotify:playlist:${pl.id}",
                  id = pl.id,
                  name = pl.name,
                  description = pl.description,
                  format = null,
                  totalCount = pl.tracks?.total ?: 0,
                  imageUrl = SpotifyMapper.getPlaylistThumbnail(pl),
                  extractedColorHex = null,
                  ownerName = pl.owner?.displayName,
                  madeForUsername = null,
                )
              },
          )
      }

      val albums =
        primary.albums?.items.orEmpty()
          .filter { it.id.isNotBlank() && it.name.isNotBlank() && seenAlbumIds.add(it.id) }
      if (albums.isNotEmpty()) {
        sections +=
          SpotifyHomeFeedSection(
            sectionUri = "cadence:genre:${card.pageId}:albums",
            title = "Popular $activeTitle albums",
            typename = "SpotifyGenreAlbumsSection",
            totalCount = albums.size,
            items =
              albums.map { al ->
                SpotifyHomeFeedItem.Album(
                  uri = al.uri ?: "spotify:album:${al.id}",
                  id = al.id,
                  name = al.name,
                  albumType = al.albumType,
                  artists = al.artists.map { SpotifySimpleArtist(id = it.id, name = it.name) },
                  imageUrl = al.images.firstOrNull()?.url,
                )
              },
          )
      }

      val artists =
        primary.artists?.items.orEmpty()
          .filter { it.id.isNotBlank() && it.name.isNotBlank() }
          .distinctBy { it.id }
      if (artists.isNotEmpty()) {
        sections +=
          SpotifyHomeFeedSection(
            sectionUri = "cadence:genre:${card.pageId}:artists",
            title = "$activeTitle artists",
            typename = "SpotifyGenreArtistsSection",
            totalCount = artists.size,
            items =
              artists.map { ar ->
                SpotifyHomeFeedItem.Artist(
                  uri = ar.uri ?: "spotify:artist:${ar.id}",
                  id = ar.id,
                  name = ar.name,
                  imageUrl = ar.images.firstOrNull()?.url,
                )
              },
          )
      }

      val tracks =
        primary.tracks?.items.orEmpty()
          .filter { it.id.isNotBlank() && it.name.isNotBlank() }
          .distinctBy { it.id }
      if (tracks.isNotEmpty()) {
        sections +=
          SpotifyHomeFeedSection(
            sectionUri = "cadence:genre:${card.pageId}:tracks",
            title = "Trending $activeTitle",
            typename = "SpotifyGenreTracksSection",
            totalCount = tracks.size,
            items =
              tracks.map { tr ->
                SpotifyHomeFeedItem.Track(
                  uri = tr.uri ?: "spotify:track:${tr.id}",
                  id = tr.id,
                  name = tr.name,
                  artists = tr.artists.map { SpotifySimpleArtist(id = it.id, name = it.name) },
                  albumName = tr.album?.name,
                  imageUrl = tr.album?.images?.firstOrNull()?.url,
                )
              },
          )
      }
    }

    // Append distinct contextual mood/sub-genre shelves below
    subShelfDeferreds.forEachIndexed { idx, deferred ->
      val (shelfTitle, res) = deferred.await()
      if (res == null) return@forEachIndexed
      val extraPlaylists =
        res.playlists?.items.orEmpty()
          .filter { it.id.isNotBlank() && it.name.isNotBlank() && seenPlaylistIds.add(it.id) }
      val extraAlbums =
        res.albums?.items.orEmpty()
          .filter { it.id.isNotBlank() && it.name.isNotBlank() && seenAlbumIds.add(it.id) }
      val items = mutableListOf<SpotifyHomeFeedItem>()
      extraPlaylists.forEach { pl ->
        items +=
          SpotifyHomeFeedItem.Playlist(
            uri = pl.uri ?: "spotify:playlist:${pl.id}",
            id = pl.id,
            name = pl.name,
            description = pl.description,
            format = null,
            totalCount = pl.tracks?.total ?: 0,
            imageUrl = SpotifyMapper.getPlaylistThumbnail(pl),
            extractedColorHex = null,
            ownerName = pl.owner?.displayName,
            madeForUsername = null,
          )
      }
      if (items.size < 6) {
        extraAlbums.take(10).forEach { al ->
          items +=
            SpotifyHomeFeedItem.Album(
              uri = al.uri ?: "spotify:album:${al.id}",
              id = al.id,
              name = al.name,
              albumType = al.albumType,
              artists = al.artists.map { SpotifySimpleArtist(id = it.id, name = it.name) },
              imageUrl = al.images.firstOrNull()?.url,
            )
        }
      }
      if (items.size >= 3) {
        sections +=
          SpotifyHomeFeedSection(
            sectionUri = "cadence:genre:${card.pageId}:sub_$idx",
            title = shelfTitle,
            typename = "SpotifyGenreDynamicSection",
            totalCount = items.size,
            items = items,
          )
      }
    }

    SpotifyCategoryPage(
      title = activeTitle,
      sections = sections,
      subChips = subChipDescriptors,
      source = "spotify_search_multishelf_fallback",
      headerImageUrl = card.imageUrl,
      headerColorHex = card.backgroundColorHex,
    )
  }

  /**
   * Finds a cached category section by `sectionUri` or normalized title so "Show all" works from
   * any [SpotifyMoodScreen] shelf as well as Home pills.
   */
  fun findCachedSectionByKey(sectionKey: String): SpotifyHomeFeedSection? {
    val needle = sectionKey.trim()
    if (needle.isEmpty()) return null
    val snapshot = synchronized(cacheLock) { categoryFeedCache.values.toList() }
    for (entry in snapshot) {
      val hit =
        entry.page.sections.firstOrNull { sec ->
          sec.sectionUri == needle || sec.title.orEmpty().equals(needle, ignoreCase = true)
        }
      if (hit != null) return hit
    }
    return null
  }

  companion object {
    private const val TAG = "SpotifyBrowseRepo"
    const val FRESH_TTL_MS = 24L * 60 * 60_000L // 1 day fresh disk cache
    private const val STALE_MAX_MS = 7L * 24 * 60 * 60_000L
    private const val MAX_MEMORY_CATEGORY_FEEDS = 24
    private const val MAX_REC_CACHE_FILES = 120
    private const val MAX_REC_CACHE_BYTES = 16L * 1024L * 1024L
    private const val DISK_PRUNE_INTERVAL_MS = 60_000L

    private val unplayableCategoryKeywords =
      listOf("podcast", "audiobook", "live event", "live events", "au-\ndiobook")

    fun isPlayableBrowseCard(card: SpotifyBrowseCard): Boolean {
      val titleLower = card.title.lowercase().replace("\n", " ").replace("-", "")
      val uriLower = card.uri.lowercase()
      val queryLower = card.fallbackQuery.lowercase()
      if (uriLower.contains("podcast") || uriLower.contains("audiobook") || uriLower.contains("live-event") || uriLower.contains("live_event")) {
        return false
      }
      return unplayableCategoryKeywords.none { kw ->
        val normKw = kw.replace("\n", " ").replace("-", "")
        titleLower.contains(normKw) || queryLower.contains(normKw)
      }
    }

    fun isPlayableBrowseSection(section: SpotifyBrowseSection): Boolean {
      if (section.kind == BrowseSectionKind.PODCASTS) return false
      val lower = section.title.lowercase()
      if (lower.contains("podcast") || lower.contains("audiobook") || lower.contains("live event")) {
        return false
      }
      return true
    }

    fun filterPlayableHub(hub: SpotifyBrowseHub): SpotifyBrowseHub =
      hub.copy(
        sections =
          hub.sections
            .filter(::isPlayableBrowseSection)
            .map { sec -> sec.copy(items = sec.items.filter(::isPlayableBrowseCard)) }
            .filter { it.items.isNotEmpty() },
      )

    /**
     * Curated Spotify-backed fallback mirroring Spotify's playable music Browse layout
     * (`More for you`, `Genres`, `Explore`). Unplayable Spotify sections (Podcasts, Audiobooks,
     * Live Events) are excluded completely.
     */
    fun curatedFallbackHub(): SpotifyBrowseHub =
      SpotifyBrowseHub(
        source = "curated_spotify_fallback",
        sections =
          listOf(
            SpotifyBrowseSection(
              id = "more_for_you",
              title = "More for you",
              kind = BrowseSectionKind.MORE_FOR_YOU,
              items =
                listOf(
                  SpotifyBrowseCard("cadence:browse:new_releases", "new_releases", "New Releases", "#558B1E", imageUrl = null, fallbackQuery = "New Music Friday"),
                  SpotifyBrowseCard("cadence:browse:charts", "charts", "Charts", "#7C64A8", imageUrl = null, fallbackQuery = "Top 50 Global"),
                  SpotifyBrowseCard("cadence:browse:radar", "radar", "Discover Weekly", "#147566", imageUrl = null, fallbackQuery = "Discover Weekly"),
                  SpotifyBrowseCard("cadence:browse:fresh", "fresh", "Fresh Finds", "#D81B60", imageUrl = null, fallbackQuery = "Fresh Finds"),
                ),
            ),
            SpotifyBrowseSection(
              id = "genres",
              title = "Genres",
              kind = BrowseSectionKind.GENRES,
              items =
                listOf(
                  SpotifyBrowseCard("cadence:genre:punjabi", "punjabi", "Punjabi", "#BA1E9B", imageUrl = null, fallbackQuery = "Punjabi"),
                  SpotifyBrowseCard("cadence:genre:hindi", "hindi", "Hindi", "#E11D74", imageUrl = null, fallbackQuery = "Hindi Bollywood"),
                  SpotifyBrowseCard("cadence:genre:hip_hop", "hip_hop", "Hip-Hop", "#4A7A8C", imageUrl = null, fallbackQuery = "Hip-Hop"),
                  SpotifyBrowseCard("cadence:genre:soul", "soul", "Soul", "#DC148C", imageUrl = null, fallbackQuery = "Soul Classics"),
                  SpotifyBrowseCard("cadence:genre:ghazals", "ghazals", "Ghazals", "#6D6E71", imageUrl = null, fallbackQuery = "Ghazals"),
                  SpotifyBrowseCard("cadence:genre:devotional", "devotional", "Devotional", "#C08261", imageUrl = null, fallbackQuery = "Devotional Bhajans"),
                  SpotifyBrowseCard("cadence:genre:romance", "romance", "Romance", "#BE185D", imageUrl = null, fallbackQuery = "Romantic Hindi"),
                  SpotifyBrowseCard("cadence:genre:chill", "chill", "Chill", "#1E4E79", imageUrl = null, fallbackQuery = "Chill Vibes"),
                  SpotifyBrowseCard("cadence:genre:workout", "workout", "Workout", "#B91C1C", imageUrl = null, fallbackQuery = "Workout"),
                  SpotifyBrowseCard("cadence:genre:indie", "indie", "Indie", "#0F766E", imageUrl = null, fallbackQuery = "Indie India"),
                  SpotifyBrowseCard("cadence:genre:pop", "pop", "Pop", "#0284C7", imageUrl = null, fallbackQuery = "Pop Hits"),
                  SpotifyBrowseCard("cadence:genre:focus", "focus", "Focus", "#4338CA", imageUrl = null, fallbackQuery = "Deep Focus"),
                  SpotifyBrowseCard("cadence:genre:lofi", "lofi", "Lo-Fi", "#6D28D9", imageUrl = null, fallbackQuery = "Lofi Beats"),
                  SpotifyBrowseCard("cadence:genre:party", "party", "Party", "#D97706", imageUrl = null, fallbackQuery = "Party Hits"),
                  SpotifyBrowseCard("cadence:genre:sufi", "sufi", "Sufi", "#78350F", imageUrl = null, fallbackQuery = "Sufi"),
                  SpotifyBrowseCard("cadence:genre:rock", "rock", "Rock", "#991B1B", imageUrl = null, fallbackQuery = "Rock Classics"),
                ),
            ),
            SpotifyBrowseSection(
              id = "explore",
              title = "Explore",
              kind = BrowseSectionKind.EXPLORE,
              items =
                listOf(
                  SpotifyBrowseCard("cadence:explore:discover", "discover", "Discover", "#7E57C2", imageUrl = null, fallbackQuery = "Discover Music"),
                  SpotifyBrowseCard("cadence:explore:radio", "radio", "Radio", "#E91E63", imageUrl = null, fallbackQuery = "Radio Hits"),
                  SpotifyBrowseCard("cadence:explore:soundtracks", "soundtracks", "Soundtracks", "#1D4ED8", imageUrl = null, fallbackQuery = "Movie Soundtracks"),
                  SpotifyBrowseCard("cadence:explore:gaming", "gaming", "Gaming", "#283593", imageUrl = null, fallbackQuery = "Gaming Music"),
                  SpotifyBrowseCard("cadence:explore:sleep", "sleep", "Sleep", "#334155", imageUrl = null, fallbackQuery = "Sleep Relax"),
                  SpotifyBrowseCard("cadence:explore:made_for_you", "made_for_you", "Made For You", "#9F6B54", imageUrl = null, fallbackQuery = "Daily Mix"),
                ),
            ),
          ),
      )
  }
}
