package echo.music.iad1tya.podcast

import com.music.innertube.NewPipeExtractor
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import echo.music.iad1tya.ui.player.podcast.PodcastChapterItem
import echo.music.iad1tya.ui.player.podcast.PodcastTranscriptLine
import echo.music.iad1tya.utils.EpisodeDateFormatter
import echo.music.iad1tya.utils.EpisodeDescriptionSanitizer
import java.io.StringReader
import java.util.concurrent.ConcurrentHashMap
import javax.xml.parsers.SAXParserFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import timber.log.Timber

data class PodcastEnrichmentBundle(
  val videoId: String,
  val description: String,
  val uploadDate: String?,
  val showName: String?,
  val showAvatarUrl: String?,
  val channelId: String? = null,
  val channelUrl: String? = null,
  val subtitleLanguage: String?,
  val transcriptLines: List<PodcastTranscriptLine>,
  val chapters: List<PodcastChapterItem>,
  val creatorEpisodes: List<SongItem> = emptyList(),
  val relatedVideos: List<SongItem> = emptyList(),
)

/**
 * Single-flight, LRU-cached enrichment repository for podcasts & long videos.
 * Reuses osho-player's proven WebVTT timedtext caption parsing and description chapter
 * extraction pipeline on top of NewPipeExtractor.
 */
object PodcastContentRepository {
  private const val TAG = "PodcastContentRepo"
  private val httpClient: OkHttpClient
    get() = com.music.innertube.pages.ChannelBrowseClient.sharedHttpClient()
  private const val MAX_MEMORY_CACHE = 48
  private const val MAX_CHANNEL_CACHE = 60
  private val memoryCache: MutableMap<String, PodcastEnrichmentBundle> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, PodcastEnrichmentBundle>(MAX_MEMORY_CACHE, 0.75f, true) {
        override fun removeEldestEntry(
          eldest: MutableMap.MutableEntry<String, PodcastEnrichmentBundle>?,
        ): Boolean = size > MAX_MEMORY_CACHE
      },
    )
  private val channelCache: MutableMap<String, com.music.innertube.NewPipeChannelPage> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, com.music.innertube.NewPipeChannelPage>(MAX_CHANNEL_CACHE, 0.75f, true) {
        override fun removeEldestEntry(
          eldest: MutableMap.MutableEntry<String, com.music.innertube.NewPipeChannelPage>?,
        ): Boolean = size > MAX_CHANNEL_CACHE
      },
    )
  private val channelDiskCache: PodcastChannelDiskCache? by lazy {
    runCatching {
      val ctx = echo.music.iad1tya.utils.AppContextHolder.appContext
      PodcastChannelDiskCache(
        rootDir = java.io.File(ctx.filesDir, "podcast_channel_cache"),
        isProtectedKey = { key ->
          val canonical = PodcastIdNormalizer.canonicalKey(key)
          val followed = PodcastFollowRepository.followedKeys.value
          val links = ShowChannelLinkStore.showToChannel.value
          if (PodcastFollowRepository.isFollowedIn(followed, links, canonical)) {
            true
          } else {
            val ids =
              ctx.getSharedPreferences(echo.music.iad1tya.utils.PodcastShowStore.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .getStringSet(echo.music.iad1tya.utils.PodcastShowStore.KEY_IDS, null)
                .orEmpty()
            ids.any { it.equals(key, ignoreCase = true) || PodcastIdNormalizer.canonicalKey(it).equals(canonical, ignoreCase = true) }
          }
        },
      )
    }.getOrNull()
  }
  private val channelEtags = ConcurrentHashMap<String, String>()
  private val channelContinuations = ConcurrentHashMap<String, String>()
  private const val CHANNEL_DELTA_STALE_MS = 20 * 60_000L
  private const val MIN_GOOD_DURATION_COVERAGE = 0.75f
  private const val MIN_LONG_FORM_SECONDS = 61

  private val rssSaxFactory: SAXParserFactory by lazy {
    SAXParserFactory.newInstance().apply {
      isNamespaceAware = false
      runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
      runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
      runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }
  }

  private data class UulfRssResponse(
    val statusCode: Int,
    val etag: String,
    val entries: List<com.music.innertube.NewPipeChannelVideo> = emptyList(),
  )

  data class LoadMoreEpisodesResult(
    val episodes: List<com.music.innertube.NewPipeChannelVideo> = emptyList(),
    val hasMore: Boolean = false,
    val error: Boolean = false,
  )

  private data class TimedChannelSearch(
    val items: List<com.music.innertube.NewPipeChannelSearchItem>,
    val cachedAtMs: Long,
  )

  private val channelSearchCache = ConcurrentHashMap<String, TimedChannelSearch>()
  private const val CHANNEL_SEARCH_TTL_MS = 10 * 60_000L
  private const val CHANNEL_SEARCH_EMPTY_TTL_MS = 30_000L
  private val negativeCache = ConcurrentHashMap<String, Long>()
  private const val NEGATIVE_TTL_MS = 10 * 60_000L

  data class ChannelSyncResult(
    val page: com.music.innertube.NewPipeChannelPage,
    val isFromCache: Boolean = false,
    val newSinceLastVisitCount: Int = 0,
    val source: String = "cache",
  )

  internal fun coalesceChannelEpisode(
    fresh: com.music.innertube.NewPipeChannelVideo,
    previous: com.music.innertube.NewPipeChannelVideo?,
  ): com.music.innertube.NewPipeChannelVideo {
    if (previous == null) return fresh
    val preferredDate =
      when {
        EpisodeDateFormatter.isIsoDate(fresh.uploadDate) -> fresh.uploadDate
        EpisodeDateFormatter.isIsoDate(previous.uploadDate) -> previous.uploadDate
        !fresh.uploadDate.isNullOrBlank() -> fresh.uploadDate
        else -> previous.uploadDate
      }
    return fresh.copy(
      durationSec = fresh.durationSec?.takeIf { it >= MIN_LONG_FORM_SECONDS }
        ?: previous.durationSec?.takeIf { it >= MIN_LONG_FORM_SECONDS },
      uploadDate = preferredDate,
      uploadTimestampMs = fresh.uploadTimestampMs?.takeIf { it > 0L } ?: previous.uploadTimestampMs,
      viewCount = fresh.viewCount?.takeIf { it > 0L } ?: previous.viewCount,
      thumbnailUrl = fresh.thumbnailUrl?.takeIf { it.isNotBlank() } ?: previous.thumbnailUrl,
      description = fresh.description?.takeIf { it.isNotBlank() } ?: previous.description,
    )
  }

  /**
   * Deterministic newest-first ordering that fixes out-of-order topical playlists or mixed
   * relative/ISO dates without churning YouTube's verified `Latest` page order.
   *
   * Rule: items with authoritative `uploadTimestampMs` or exact ISO-8601 dates are sorted strictly
   * newest-first ahead of older timestamps; items without any timestamp keep their original tab order.
   */
  internal fun sortEpisodesNewestFirst(
    episodes: List<com.music.innertube.NewPipeChannelVideo>,
    nowMs: Long = System.currentTimeMillis(),
  ): List<com.music.innertube.NewPipeChannelVideo> {
    if (episodes.size <= 1) return episodes
    data class Ranked(
      val ep: com.music.innertube.NewPipeChannelVideo,
      val idx: Int,
      val epochMs: Long?,
      val isExact: Boolean,
    )
    val ranked =
      episodes.mapIndexed { idx, ep ->
        val exact = (ep.uploadTimestampMs ?: 0L) > 0L || EpisodeDateFormatter.isIsoDate(ep.uploadDate)
        val epoch = EpisodeDateFormatter.parseEpochMs(ep.uploadDate, ep.uploadTimestampMs, nowMs)
        Ranked(ep, idx, epoch, exact)
      }
    return ranked
      .sortedWith { a, b ->
        when {
          a.epochMs == null && b.epochMs == null -> a.idx.compareTo(b.idx)
          a.epochMs == null -> 1
          b.epochMs == null -> -1
          a.isExact && b.isExact -> {
            val cmp = b.epochMs.compareTo(a.epochMs)
            if (cmp != 0) cmp else a.idx.compareTo(b.idx)
          }
          // When one side is coarse relative ("1 day ago"), only reorder if gap clearly exceeds 24h.
          kotlin.math.abs(b.epochMs - a.epochMs) > 86_400_000L -> b.epochMs.compareTo(a.epochMs)
          else -> a.idx.compareTo(b.idx)
        }
      }
      .map { it.ep }
  }

  /** Instant `0 ms` memory/disk lookup for channel opens with zero network latency. */
  fun loadChannelCached(channelIdOrUrl: String): com.music.innertube.NewPipeChannelPage? {
    val cleanKey = channelIdOrUrl.trim()
    if (cleanKey.isBlank()) return null
    channelCache[cleanKey]?.let { return it }
    val snap = channelDiskCache?.read(cleanKey) ?: return null
    val page = snap.toChannelPage()
    channelCache[cleanKey] = page
    if (snap.canonicalUcId.isNotBlank()) channelCache[snap.canonicalUcId] = page
    if (snap.feedEtag.isNotBlank()) channelEtags[snap.canonicalUcId.ifBlank { cleanKey }] = snap.feedEtag
    snap.continuationToken?.takeIf { it.isNotBlank() }?.let {
      channelContinuations[snap.canonicalUcId.ifBlank { cleanKey }] = it
    }
    return page
  }

  /**
   * Single conditional `GET` against YouTube's `UULF<id>` Atom RSS feed (newest 15 long-form
   * uploads, zero Shorts). Replaces the dead `HEAD` ETag probe since YouTube omits `ETag` headers
   * on `feeds/videos.xml` — returns parsed exact ISO timestamps + `<media:description>` directly!
   */
  private fun fetchUulfRssConditional(ucId: String, previousEtag: String): UulfRssResponse {
    if (!ucId.startsWith("UC") || ucId.length < 16) return UulfRssResponse(0, previousEtag)
    val uulfId = "UULF" + ucId.removePrefix("UC")
    val url = "https://www.youtube.com/feeds/videos.xml?playlist_id=$uulfId"
    return runCatching {
      val req =
        Request.Builder()
          .url(url)
          .get()
          .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
          .apply {
            if (previousEtag.isNotBlank()) header("If-None-Match", previousEtag)
          }
          .build()
      httpClient.newCall(req).execute().use { resp ->
        val nextEtag = resp.header("ETag")?.trim().orEmpty().ifBlank { previousEtag }
        if (resp.code == 304) return@use UulfRssResponse(304, nextEtag)
        if (!resp.isSuccessful) return@use UulfRssResponse(resp.code, nextEtag)
        val xml = resp.body.string()
        UulfRssResponse(resp.code, nextEtag, parseYouTubeAtomXml(xml))
      }
    }.getOrDefault(UulfRssResponse(0, previousEtag))
  }

  /**
   * Hardened InnerTube-first channel pipeline:
   * 1. Returns healthy v2 disk cache (`< 20 min` & duration coverage `>= 75%`) with 0 network bytes.
   * 2. Runs conditional `GET UULF` Atom RSS (`304` OR matching `topVideoId` + healthy ISO metadata
   *    short-circuits the heavier `/browse` scrape!).
   * 3. Primary live fetch: `ChannelBrowseClient` (`lockupViewModel` + `thumbnailBottomOverlayViewModel`
   *    + `Latest` chip enforcement) **in parallel** with `UULF` RSS for exact ISO dates &
   *    `<media:description>` backfill on the newest 15 uploads.
   * 4. Falls back to `NewPipeExtractor.getChannelPage()` only if InnerTube returns `null`/empty.
   * 5. Coalesces non-destructively (ISO beats relative, `>= 61s` beats null), sorts deterministically
   *    newest-first, clears stale continuations on refresh, and writes one canonical atomic snapshot.
   */
  suspend fun syncChannel(
    channelIdOrUrl: String,
    forceRefresh: Boolean = false,
  ): ChannelSyncResult? =
    withContext(Dispatchers.IO) {
      val cleanKey = channelIdOrUrl.trim()
      if (cleanKey.isBlank()) return@withContext null
      val startMs = System.currentTimeMillis()
      val cachedSnap =
        channelDiskCache?.read(cleanKey)
          ?: channelCache[cleanKey]?.channelId?.takeIf { it.isNotBlank() }?.let { channelDiskCache?.read(it) }
      val cachedPage = cachedSnap?.toChannelPage() ?: channelCache[cleanKey]
      val now = System.currentTimeMillis()
      val cacheHealthy =
        cachedSnap != null &&
          cachedSnap.schemaVersion == CachedChannelSnapshot.CURRENT_SCHEMA_VERSION &&
          cachedSnap.episodes.isNotEmpty() &&
          cachedSnap.topDurationCoverage() >= MIN_GOOD_DURATION_COVERAGE
      val isCacheFresh =
        cacheHealthy &&
          now >= cachedSnap!!.lastSyncedAtMs &&
          (now - cachedSnap!!.lastSyncedAtMs < CHANNEL_DELTA_STALE_MS)

      if (!forceRefresh && isCacheFresh && cachedPage != null) {
        channelDiskCache?.touchOpened(cachedSnap!!.canonicalUcId.ifBlank { cachedSnap.cacheKey }, now)
        val withDur = cachedPage.videos.count { (it.durationSec ?: 0) >= MIN_LONG_FORM_SECONDS }
        Timber.tag("ChannelSync").d(
          "channel=${cachedPage.channelId} source=cache_fresh durOk=$withDur/${cachedPage.videos.size} total=${cachedPage.totalVideoCount} ms=${System.currentTimeMillis() - startMs}",
        )
        return@withContext ChannelSyncResult(page = cachedPage, isFromCache = true, source = "cache_fresh")
      }

      val knownUcId =
        cleanKey.takeIf { it.startsWith("UC") && it.length >= 16 }
          ?: cachedSnap?.canonicalUcId?.takeIf { it.startsWith("UC") && it.length >= 16 }
      var latestEtag = cachedSnap?.feedEtag.orEmpty().ifBlank {
        knownUcId?.let { channelEtags[it].orEmpty() }.orEmpty()
      }

      // Fast conditional GET delta check on healthy v2 caches before running full /browse scrape.
      var preFetchedRss: List<com.music.innertube.NewPipeChannelVideo> = emptyList()
      if (!forceRefresh && cacheHealthy && knownUcId != null) {
        val rssRes = fetchUulfRssConditional(knownUcId, latestEtag)
        latestEtag = rssRes.etag
        if (rssRes.statusCode == 304 && cachedPage != null) {
          val touched = cachedSnap!!.copy(lastSyncedAtMs = now, lastOpenedAtMs = now, feedEtag = latestEtag)
          channelDiskCache?.write(touched, aliasKeys = listOf(cleanKey))
          channelEtags[knownUcId] = latestEtag
          Timber.tag("ChannelSync").d(
            "channel=$knownUcId source=etag_304 ms=${System.currentTimeMillis() - startMs}",
          )
          return@withContext ChannelSyncResult(page = cachedPage, isFromCache = true, source = "etag_304")
        }
        preFetchedRss = rssRes.entries
        val newestRssId = preFetchedRss.firstOrNull()?.id.orEmpty()
        if (
          cachedPage != null &&
          newestRssId.isNotBlank() &&
          newestRssId == cachedSnap!!.topVideoId &&
          cachedSnap.topIsoDateCoverage() >= MIN_GOOD_DURATION_COVERAGE
        ) {
          // Zero new uploads! Backfill any missing ISO dates / cleaned descriptions & skip /browse.
          val rssById = preFetchedRss.associateBy { it.id }
          val patchedVideos =
            cachedPage.videos.map { ep ->
              val rss = rssById[ep.id] ?: return@map ep
              mergeRssMetadata(ep, rss)
            }
          val patchedPage = cachedPage.copy(videos = patchedVideos)
          channelCache[cleanKey] = patchedPage
          channelCache[knownUcId] = patchedPage
          if (latestEtag.isNotBlank()) channelEtags[knownUcId] = latestEtag
          channelDiskCache?.write(
            CachedChannelSnapshot.fromPage(
              cacheKey = knownUcId,
              page = patchedPage,
              feedEtag = latestEtag,
              syncedAtMs = now,
              openedAtMs = now,
            ),
            aliasKeys = listOf(cleanKey),
          )
          Timber.tag("ChannelSync").d(
            "channel=$knownUcId source=rss_unchanged ms=${System.currentTimeMillis() - startMs}",
          )
          return@withContext ChannelSyncResult(page = patchedPage, isFromCache = true, source = "rss_unchanged")
        }
      }

      // Parallel fetch: InnerTube WEB browse (Videos Latest tab) + UULF Atom RSS (exact ISO + descriptions)
      var source = "innertube"
      val (liveBrowsePage, parallelRss) =
        coroutineScope {
          val browseJob =
            async(Dispatchers.IO) {
              runCatching {
                com.music.innertube.pages.ChannelBrowseClient.fetchFullChannelPage(cleanKey)
              }.getOrNull()
            }
          val rssJob =
            if (preFetchedRss.isEmpty() && knownUcId != null) {
              async(Dispatchers.IO) {
                fetchUulfRssConditional(knownUcId, latestEtag)
              }
            } else null
          browseJob.await() to rssJob?.await()
        }

      var livePage = liveBrowsePage
      if (parallelRss != null) {
        if (parallelRss.etag.isNotBlank()) latestEtag = parallelRss.etag
        if (preFetchedRss.isEmpty()) preFetchedRss = parallelRss.entries
      }

      // Fallback: NewPipeExtractor channel scrape if InnerTube returned null/empty
      if (livePage == null) {
        source = "newpipe"
        livePage = runCatching { NewPipeExtractor.getChannelPage(cleanKey) }.getOrNull()
      }

      if (livePage == null) {
        return@withContext cachedPage?.let {
          ChannelSyncResult(page = it, isFromCache = true, source = "cache_offline")
        }
      }

      val resolvedId = livePage.channelId.ifBlank { cleanKey }
      // If we just resolved a handle to UC... for the first time, fetch UULF RSS for exact ISO dates + descriptions!
      if (preFetchedRss.isEmpty() && resolvedId.startsWith("UC") && resolvedId.length >= 16) {
        val lateRss = fetchUulfRssConditional(resolvedId, latestEtag)
        if (lateRss.etag.isNotBlank()) latestEtag = lateRss.etag
        preFetchedRss = lateRss.entries
      }

      val prevById =
        cachedPage
          ?.let { (it.videos + it.podcasts).associateBy { ep -> ep.id } }
          .orEmpty()

      // Strictly exclude Shorts and 0-duration live/upcoming items until finished VOD is >= 61s.
      val rawCandidates =
        (livePage.videos + livePage.podcasts)
          .filter { !it.isShort && (it.durationSec ?: 0) >= MIN_LONG_FORM_SECONDS }
          .distinctBy { it.id }

      val rssById = preFetchedRss.associateBy { it.id }

      // Coalesce: InnerTube duration + UULF exact ISO timestamp & sanitized description + cached fields.
      val coalescedFresh =
        rawCandidates.map { ep ->
          val withRss = rssById[ep.id]?.let { rss -> mergeRssMetadata(ep, rss) } ?: ep
          coalesceChannelEpisode(withRss, prevById[ep.id])
        }

      val freshIds = coalescedFresh.map { it.id }.toHashSet()
      val olderCached =
        if (forceRefresh) {
          // On explicit refresh, drop stale pre-upgrade cached items that could hide ordering problems.
          emptyList()
        } else {
          cachedPage?.videos.orEmpty().filter { it.id !in freshIds && (it.durationSec ?: 0) >= MIN_LONG_FORM_SECONDS }
        }
      val deltaCount = if (prevById.isEmpty()) 0 else coalescedFresh.count { it.id !in prevById }
      val mergedVideos = sortEpisodesNewestFirst((coalescedFresh + olderCached).distinctBy { it.id }, now)

      val finalVideos =
        if (mergedVideos.isEmpty()) {
          fetchUploadsViaInnertube(resolvedId, livePage.playlists)
        } else {
          mergedVideos
        }

      // Clear stale continuation cursors when fresh page has no continuation token.
      val nextToken = livePage.continuationToken?.takeIf { it.isNotBlank() }
      if (nextToken != null) {
        channelContinuations[resolvedId] = nextToken
      } else {
        channelContinuations.remove(resolvedId)
        if (cleanKey != resolvedId) channelContinuations.remove(cleanKey)
      }

      val finalPage =
        livePage.copy(
          channelId = resolvedId,
          videos = finalVideos,
          podcasts = emptyList(),
          totalVideoCount =
            listOfNotNull(livePage.totalVideoCount, cachedPage?.totalVideoCount, finalVideos.size)
              .maxOrNull(),
          continuationToken = nextToken,
          hasMoreVideos = nextToken != null || (!forceRefresh && cachedPage?.hasMoreVideos == true),
          playlists = livePage.playlists.ifEmpty { cachedPage?.playlists.orEmpty() },
        )

      channelCache[cleanKey] = finalPage
      channelCache[resolvedId] = finalPage
      if (latestEtag.isNotBlank()) channelEtags[resolvedId] = latestEtag

      // Write ONE canonical file keyed by resolved UC... ID + alias mapping from @handle.
      val snapshot =
        CachedChannelSnapshot.fromPage(
          cacheKey = resolvedId,
          page = finalPage,
          feedEtag = latestEtag,
          syncedAtMs = now,
        )
      channelDiskCache?.write(snapshot, aliasKeys = listOf(cleanKey))

      val withDur = finalVideos.take(15).count { (it.durationSec ?: 0) >= MIN_LONG_FORM_SECONDS }
      val withDate = finalVideos.take(15).count { !it.uploadDate.isNullOrBlank() }
      Timber.tag("ChannelSync").d(
        "channel=$resolvedId source=$source durOk=$withDur/${minOf(15, finalVideos.size)} dateOk=$withDate/${minOf(15, finalVideos.size)} new=$deltaCount total=${finalPage.totalVideoCount} ms=${System.currentTimeMillis() - startMs}",
      )

      ChannelSyncResult(
        page = finalPage,
        isFromCache = false,
        newSinceLastVisitCount = deltaCount.coerceAtMost(25),
        source = source,
      )
    }

  private fun mergeRssMetadata(
    ep: com.music.innertube.NewPipeChannelVideo,
    rss: com.music.innertube.NewPipeChannelVideo,
  ): com.music.innertube.NewPipeChannelVideo =
    ep.copy(
      // Always prefer UULF RSS exact ISO-8601 publish timestamp over coarse relative "19 hours ago".
      uploadDate =
        when {
          EpisodeDateFormatter.isIsoDate(rss.uploadDate) -> rss.uploadDate
          !ep.uploadDate.isNullOrBlank() -> ep.uploadDate
          else -> rss.uploadDate
        },
      uploadTimestampMs = rss.uploadTimestampMs?.takeIf { it > 0L } ?: ep.uploadTimestampMs,
      viewCount = ep.viewCount?.takeIf { it > 0L } ?: rss.viewCount,
      description = ep.description?.takeIf { it.isNotBlank() } ?: rss.description,
    )

  suspend fun loadChannel(
    channelIdOrUrl: String,
    forceRefresh: Boolean = false,
  ): com.music.innertube.NewPipeChannelPage? =
    syncChannel(channelIdOrUrl, forceRefresh = forceRefresh)?.page

  /**
   * Fetches the channel's UULF Atom RSS feed (strictly newest -> oldest long-form uploads
   * WITHOUT Shorts), matching osho-player's proven real-time feed pipeline.
   */
  fun fetchUulfUploadsViaRss(channelId: String): List<com.music.innertube.NewPipeChannelVideo> {
    if (!channelId.startsWith("UC") || channelId.length < 16) return emptyList()
    val uulfId = "UULF" + channelId.removePrefix("UC")
    return fetchPlaylistAtomRss(uulfId)
  }

  /**
   * Robust channel latest-uploads fallback chain (modeled on osho-player):
   * 1. `UULF<id>` Atom RSS (newest long-form uploads, zero Shorts)
   * 2. Innertube `UU<id>` uploads playlist (filtered >= 120s)
   * 3. NewPipe channel page Videos + Podcasts tabs (non-Shorts >= 120s)
   * Never falls back to raw `channel_id=` RSS (which leaks Shorts).
   */
  private val uulfEmptyFallbackAtMs = ConcurrentHashMap<String, Long>()
  private const val UULF_404_FALLBACK_TTL_MS = 6L * 60 * 60_000L

  /** Clears the live channel disk + in-memory cache cleanly under lock (used by StorageSettings & logout). */
  fun clearChannelCaches() {
    channelCache.clear()
    channelEtags.clear()
    channelContinuations.clear()
    channelDiskCache?.clear()
  }

  fun clearNegativeCaches() {
    uulfEmptyFallbackAtMs.clear()
    negativeCache.clear()
  }

  suspend fun fetchLatestUploadsWithFallback(
    channelId: String,
    maxItems: Int = 8,
    allowHeavyScrape: Boolean = true,
    bypassNegativeCache: Boolean = false,
  ): List<com.music.innertube.NewPipeChannelVideo> =
    withContext(Dispatchers.IO) {
      if (!channelId.startsWith("UC") || channelId.length < 16) return@withContext emptyList()
      val now = System.currentTimeMillis()
      val cached404At = uulfEmptyFallbackAtMs[channelId] ?: 0L
      val skipRss =
        !bypassNegativeCache && cached404At > 0L && now >= cached404At && (now - cached404At) < UULF_404_FALLBACK_TTL_MS

      if (!skipRss) {
        val fromUulf = fetchUulfUploadsViaRss(channelId)
        if (fromUulf.isNotEmpty()) {
          uulfEmptyFallbackAtMs.remove(channelId)
          return@withContext fromUulf.take(maxItems)
        }
        // Record 404/empty RSS so brand-new/live-only/Shorts-only channels fall back cleanly
        // to ChannelBrowseClient instead of returning empty forever.
        uulfEmptyFallbackAtMs[channelId] = now
      }

      if (!allowHeavyScrape) {
        val browseFallback =
          runCatching {
            com.music.innertube.pages.ChannelBrowseClient.fetchFullChannelPage(channelId)
          }.getOrNull()
        val vids =
          browseFallback?.videos.orEmpty()
            .filter { !it.isShort && (it.durationSec == null || it.durationSec!! >= 120) }
            .distinctBy { it.id }
        if (vids.isNotEmpty()) return@withContext vids.take(maxItems)
        return@withContext emptyList()
      }

      val fromInnertube = fetchUploadsViaInnertube(channelId, emptyList())
      if (fromInnertube.isNotEmpty()) return@withContext fromInnertube.take(maxItems)

      val page = runCatching { NewPipeExtractor.getChannelPage(channelId) }.getOrNull()
      if (page != null) {
        return@withContext (page.videos + page.podcasts)
          .filter { !it.isShort && (it.durationSec == null || it.durationSec!! >= 120) }
          .distinctBy { it.id }
          .take(maxItems)
      }
      emptyList()
    }

  /**
   * Fetches any YouTube playlist's Atom RSS feed (`PL...`, `UU...`, `UULF...`) newest -> oldest
   * using an XXE-hardened SAX parser extracting exact ISO `<published>` timestamps and cleaned
   * `<media:description>` snippets.
   */
  fun fetchPlaylistAtomRss(playlistId: String): List<com.music.innertube.NewPipeChannelVideo> {
    val cleanId = playlistId.removePrefix("MPSP").removePrefix("VL").trim()
    if (cleanId.isBlank()) return emptyList()
    val url = "https://www.youtube.com/feeds/videos.xml?playlist_id=$cleanId"
    val xml =
      runCatching {
        val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          resp.body.string()
        }
      }.getOrNull() ?: return emptyList()
    return parseYouTubeAtomXml(xml)
  }

  internal fun parseYouTubeAtomXml(xml: String): List<com.music.innertube.NewPipeChannelVideo> {
    val cleanXml = xml.trim()
    if (cleanXml.isBlank()) return emptyList()
    val out = ArrayList<com.music.innertube.NewPipeChannelVideo>(15)
    runCatching {
      val handler =
        object : DefaultHandler() {
          private val buf = StringBuilder()
          private var inEntry = false
          private var videoId = ""
          private var title = ""
          private var published = ""
          private var description = ""
          private var thumbUrl = ""
          private var views: Long? = null
          private var isShortLink = false

          override fun startElement(
            uri: String?,
            localName: String?,
            qName: String?,
            attributes: Attributes?,
          ) {
            val tag = (qName ?: localName ?: "").lowercase()
            buf.setLength(0)
            if (tag == "entry") {
              inEntry = true
              videoId = ""
              title = ""
              published = ""
              description = ""
              thumbUrl = ""
              views = null
              isShortLink = false
            } else if (inEntry) {
              when (tag) {
                "link" -> {
                  val href = attributes?.getValue("href").orEmpty()
                  if (href.contains("/shorts/", ignoreCase = true)) isShortLink = true
                }
                "media:thumbnail" -> {
                  val u = attributes?.getValue("url")?.trim().orEmpty()
                  if (u.isNotBlank() && thumbUrl.isBlank()) thumbUrl = u
                }
                "media:statistics" -> {
                  val v = attributes?.getValue("views")?.trim()?.toLongOrNull()
                  if (v != null && v >= 0L) views = v
                }
              }
            }
          }

          override fun characters(ch: CharArray, start: Int, length: Int) {
            if (inEntry) buf.append(ch, start, length)
          }

          override fun endElement(uri: String?, localName: String?, qName: String?) {
            val tag = (qName ?: localName ?: "").lowercase()
            if (!inEntry) return
            val text = buf.toString().trim()
            when (tag) {
              "yt:videoid" -> if (videoId.isBlank()) videoId = text
              "title" -> if (title.isBlank()) title = echo.music.iad1tya.utils.HtmlEntityDecoder.decode(text)
              "published" -> if (published.isBlank()) published = text
              "media:description" -> if (description.isBlank()) description = text
              "entry" -> {
                inEntry = false
                if (!isShortLink && videoId.length >= 6 && title.isNotBlank() && !title.contains("#short", ignoreCase = true)) {
                  val instantMs =
                    published.takeIf { it.isNotBlank() }?.let {
                      runCatching { java.time.OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull()
                    }
                  val cleanDesc = EpisodeDescriptionSanitizer.sanitizeSnippet(description)
                  out.add(
                    com.music.innertube.NewPipeChannelVideo(
                      id = videoId,
                      title = title,
                      thumbnailUrl = thumbUrl.ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" },
                      durationSec = null,
                      uploadDate = published.takeIf { it.isNotBlank() },
                      uploadTimestampMs = instantMs,
                      viewCount = views,
                      isShort = false,
                      description = cleanDesc,
                    ),
                  )
                }
              }
            }
            buf.setLength(0)
          }
        }
      rssSaxFactory.newSAXParser().parse(InputSource(StringReader(cleanXml)), handler)
    }
    return out
  }

  /**
   * Reliable fallback chain for followed podcast playlists (`MPSP...` / `PL...` / `VLPL...`):
   * 1. `YouTube.podcast(id)`
   * 2. `YouTube.playlist(id)`
   * 3. `PL...` Atom RSS (`feeds/videos.xml?playlist_id=PL...`)
   */
  suspend fun fetchPlaylistUpdatesWithFallback(
    playlistId: String,
    showNameFallback: String = "",
    maxItems: Int = 8,
    allowHeavyScrape: Boolean = true,
  ): List<SongItem> =
    withContext(Dispatchers.IO) {
      val cleanId = playlistId.trim()
      if (cleanId.isBlank()) return@withContext emptyList()
      val normalizedPl = cleanId.removePrefix("MPSP").removePrefix("VL")

      val fromRss = fetchPlaylistAtomRss(normalizedPl)
      if (fromRss.isNotEmpty()) {
        return@withContext fromRss.take(maxItems).map { v ->
          SongItem(
            id = v.id,
            title = v.title,
            artists =
              listOfNotNull(
                showNameFallback.takeIf { it.isNotBlank() }?.let {
                  Artist(name = VerifiedChannelResolver.sanitizeChannelName(it), id = cleanId)
                },
              ),
            duration = v.durationSec,
            thumbnail = v.thumbnailUrl ?: "https://i.ytimg.com/vi/${v.id}/hqdefault.jpg",
            publishedText = v.uploadDate,
            explicit = false,
            musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
          )
        }
      }

      if (!allowHeavyScrape) return@withContext emptyList()

      val fromPodcast =
        runCatching { com.music.innertube.YouTube.podcast(cleanId).getOrNull()?.songs }
          .getOrNull()
          .orEmpty()
      if (fromPodcast.isNotEmpty()) return@withContext fromPodcast.take(maxItems)

      val fromPlaylist =
        runCatching { com.music.innertube.YouTube.playlist(normalizedPl).getOrNull()?.songs }
          .getOrNull()
          .orEmpty()
      fromPlaylist.take(maxItems)
    }

  /**
   * Lightweight collaborative-graph lookup used by background feed sync & NewEpisodesWorker.
   * Skips WebVTT captions, chapters, and full channel page fetches; preserves cached canonical
   * `UC...` channel IDs from [VerifiedChannelResolver].
   */
  suspend fun loadRelatedVideos(
    videoId: String,
    maxItems: Int = 12,
  ): List<SongItem> =
    withContext(Dispatchers.IO) {
      if (videoId.isBlank()) return@withContext emptyList()
      val appCtx = runCatching { echo.music.iad1tya.utils.AppContextHolder.appContext }.getOrNull()
      if (echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) {
        return@withContext memoryCache[videoId]?.relatedVideos
          ?.take(maxItems)
          ?: appCtx?.let {
            echo.music.iad1tya.utils.PodcastOfflineCache.read(it, videoId)?.relatedVideos?.take(maxItems)
          }.orEmpty()
      }
      memoryCache[videoId]?.relatedVideos?.takeIf { it.isNotEmpty() }?.let {
        return@withContext it.take(maxItems)
      }
      // Fast path: InnerTube WEB_YOUTUBE /next reuses warm H2 pool (~150-300 ms, no HTML scrape).
      val fastRelated =
        runCatching {
          com.music.innertube.YouTube.relatedWatchVideos(
            videoId = videoId,
            maxItems = maxItems,
            minDurationSec = 300,
          ).getOrNull()
        }.getOrNull()
      if (!fastRelated.isNullOrEmpty()) {
        return@withContext fastRelated.map { item ->
          val cached = VerifiedChannelResolver.getCached(item.id)
          val rawArtist = item.artists.firstOrNull()
          val cleanAuthor =
            cached?.cleanName
              ?: VerifiedChannelResolver.sanitizeChannelName(rawArtist?.name.orEmpty())
          val resolvedCid =
            cached?.channelId
              ?: rawArtist?.id?.takeIf { it.startsWith("UC") && it.length >= 16 }
          item.copy(
            artists =
              if (cleanAuthor.isNotBlank() || resolvedCid != null) {
                listOf(Artist(name = cleanAuthor, id = resolvedCid))
              } else {
                item.artists
              },
            musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
          )
        }
      }
      val raw = runCatching { NewPipeExtractor.getPodcastEnrichment(videoId) }.getOrNull()
        ?: return@withContext emptyList()

      // Opportunistically record the seed video's authoritative owner channel identity.
      val ownerCid = raw.uploaderChannelId?.trim().orEmpty()
      val ownerName = VerifiedChannelResolver.sanitizeChannelName(raw.uploaderName, raw.uploaderName)
      if (ownerCid.startsWith("UC") && ownerCid.length >= 16 && ownerName.isNotBlank()) {
        VerifiedChannelResolver.put(
          VerifiedChannel(
            videoId = videoId,
            channelId = ownerCid,
            cleanName = ownerName,
            avatarUrl = raw.uploaderAvatarUrl?.takeIf { it.isNotBlank() },
          ),
        )
      }

      raw.relatedVideos
        .asSequence()
        .filter { it.id.isNotBlank() && it.id != videoId }
        .filter { it.durationSec == null || it.durationSec!! >= 300 }
        .distinctBy { it.id }
        .map { rv ->
          val cached = VerifiedChannelResolver.getCached(rv.id)
          val cleanAuthor =
            cached?.cleanName
              ?: VerifiedChannelResolver.sanitizeChannelName(rv.author)
          SongItem(
            id = rv.id,
            title = rv.title,
            artists = listOf(Artist(name = cleanAuthor, id = cached?.channelId)),
            duration = rv.durationSec,
            thumbnail =
              rv.thumbnailUrl?.takeIf { it.isNotBlank() }
                ?: "https://i.ytimg.com/vi/${rv.id}/hqdefault.jpg",
            explicit = false,
            musicVideoType = "MUSIC_VIDEO_TYPE_PODCAST_EPISODE",
          )
        }
        .take(maxItems)
        .toList()
    }

  /**
   * Uploads fallback when both `ChannelBrowseClient` and `NewPipeExtractor` returned empty videos.
   * Strictly checks ONLY the channel's canonical `UU<id>` uploads playlist (newest -> oldest).
   * NEVER substitutes an arbitrary topical `PL...` playlist as the channel's episode list!
   */
  private suspend fun fetchUploadsViaInnertube(
    channelId: String,
    @Suppress("UNUSED_PARAMETER") playlists: List<com.music.innertube.NewPipeChannelPlaylist>,
  ): List<com.music.innertube.NewPipeChannelVideo> {
    if (!channelId.startsWith("UC") || channelId.length < 16) return emptyList()
    val uploadsId = "UU" + channelId.removePrefix("UC")
    val page = runCatching { com.music.innertube.YouTube.playlist(uploadsId).getOrNull() }.getOrNull()
    return page?.songs
      ?.filter { song -> (song.duration ?: 0) >= MIN_LONG_FORM_SECONDS }
      ?.map { song ->
        com.music.innertube.NewPipeChannelVideo(
          id = song.id,
          title = song.title,
          thumbnailUrl = song.thumbnail,
          durationSec = song.duration,
          uploadDate = song.publishedText,
          viewCount = null,
          isShort = false,
          description = song.description,
        )
      }
      ?.distinctBy { it.id }
      .orEmpty()
  }

  suspend fun loadMoreChannelEpisodesResult(
    channelId: String,
  ): LoadMoreEpisodesResult =
    withContext(Dispatchers.IO) {
      if (channelId.isBlank()) return@withContext LoadMoreEpisodesResult()
      val token = channelContinuations[channelId]
      if (!token.isNullOrBlank()) {
        val callResult =
          runCatching {
            com.music.innertube.pages.ChannelBrowseClient.fetchContinuationVideos(token)
          }
        if (callResult.isFailure) {
          return@withContext LoadMoreEpisodesResult(hasMore = true, error = true)
        }
        val (rawMore, nextToken) = callResult.getOrThrow()
        val prev = channelCache[channelId]
        val existingIds = prev?.videos?.map { it.id }?.toHashSet().orEmpty()
        val novelMore = rawMore.filter { it.id !in existingIds && !it.isShort && (it.durationSec ?: 0) >= MIN_LONG_FORM_SECONDS }

        if (!nextToken.isNullOrBlank() && novelMore.isNotEmpty()) {
          channelContinuations[channelId] = nextToken
        } else if (nextToken.isNullOrBlank() || novelMore.isEmpty()) {
          channelContinuations.remove(channelId)
        }

        if (novelMore.isNotEmpty()) {
          prev?.let { existing ->
            val updated =
              existing.copy(
                videos = (existing.videos + novelMore).distinctBy { it.id },
                continuationToken = if (novelMore.isNotEmpty()) nextToken else null,
                hasMoreVideos = !nextToken.isNullOrBlank(),
              )
            channelCache[channelId] = updated
            channelDiskCache?.write(
              CachedChannelSnapshot.fromPage(
                cacheKey = channelId,
                page = updated,
                feedEtag = channelEtags[channelId].orEmpty(),
                syncedAtMs = System.currentTimeMillis(),
              ),
            )
          }
          return@withContext LoadMoreEpisodesResult(
            episodes = novelMore,
            hasMore = !nextToken.isNullOrBlank(),
          )
        }
        // Exhausted continuation cleanly — zero duplicate spinner loop!
        return@withContext LoadMoreEpisodesResult(hasMore = false)
      }
      val npResult = runCatching { NewPipeExtractor.getMoreChannelVideos(channelId) }
      if (npResult.isFailure) {
        return@withContext LoadMoreEpisodesResult(hasMore = true, error = true)
      }
      val (more, hasMore) = npResult.getOrThrow()
      val cleanMore = more.filter { !it.isShort && (it.durationSec ?: 0) >= MIN_LONG_FORM_SECONDS }
      LoadMoreEpisodesResult(episodes = cleanMore, hasMore = hasMore && cleanMore.isNotEmpty())
    }

  suspend fun loadMoreChannelEpisodes(
    channelId: String,
  ): Pair<List<com.music.innertube.NewPipeChannelVideo>, Boolean> {
    val res = loadMoreChannelEpisodesResult(channelId)
    return res.episodes to res.hasMore
  }

  /**
   * Server-side In-Channel Search (`params = "EgZzZWFyY2jyBgQKAloA"`) across the creator's entire
   * catalog (all 12,000+ videos), with offline/error fallback filtering cached episodes.
   */
  suspend fun searchWithinChannel(
    channelId: String,
    query: String,
    channelNameHint: String = "",
  ): List<com.music.innertube.NewPipeChannelVideo> =
    withContext(Dispatchers.IO) {
      val cleanQuery = query.trim()
      if (cleanQuery.length < 2) return@withContext emptyList()
      val ucId =
        channelId.takeIf { it.startsWith("UC") && it.length >= 16 }
          ?: com.music.innertube.pages.ChannelBrowseClient.resolveHandleToUcId(channelId)
      if (!ucId.isNullOrBlank()) {
        val hits =
          runCatching {
            com.music.innertube.pages.ChannelBrowseClient.searchWithinChannel(ucId, cleanQuery)
          }.getOrDefault(emptyList())
        if (hits.isNotEmpty()) return@withContext hits
      }
      // Offline / transient error fallback: filter already-cached episodes by title/description
      val qLow = cleanQuery.lowercase()
      loadChannelCached(channelId)
        ?.videos
        ?.filter { ep ->
          ep.title.lowercase().contains(qLow) ||
            ep.description.orEmpty().lowercase().contains(qLow)
        }
        .orEmpty()
    }

  suspend fun loadMoreChannelPlaylists(
    channelId: String,
  ): Pair<List<com.music.innertube.NewPipeChannelPlaylist>, Boolean> =
    withContext(Dispatchers.IO) {
      if (channelId.isBlank()) return@withContext emptyList<com.music.innertube.NewPipeChannelPlaylist>() to false
      runCatching { NewPipeExtractor.getMoreChannelPlaylists(channelId) }
        .getOrDefault(emptyList<com.music.innertube.NewPipeChannelPlaylist>() to false)
    }

  /** Shared channel relevance matcher used consistently by typing AND submitted search views. */
  fun matchesChannelQuery(channelName: String, query: String): Boolean {
    val cleanName = channelName.trim()
    if (cleanName.isEmpty() || cleanName.endsWith("- Topic", ignoreCase = true)) return false
    val qLower = query.trim().lowercase()
    val nameLower = cleanName.lowercase()
    val normQuery = qLower.replace(Regex("""\s+"""), "")
    val normName = nameLower.replace(Regex("""\s+"""), "")
    if (normQuery.length < 2) return false
    if (normName.contains(normQuery) || normQuery.contains(normName)) return true
    val qTokens = qLower.split(Regex("""\s+""")).filter { it.length >= 2 }
    if (qTokens.isEmpty()) return false
    val matchedCount = qTokens.count { nameLower.contains(it) }
    return matchedCount >= if (qTokens.size <= 2) 1 else (qTokens.size + 1) / 2
  }

  suspend fun searchChannels(query: String): List<com.music.innertube.NewPipeChannelSearchItem> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim().lowercase()
      if (trimmed.length < 2) return@withContext emptyList()
      val now = System.currentTimeMillis()
      channelSearchCache[trimmed]?.let { cached ->
        val ttl = if (cached.items.isNotEmpty()) CHANNEL_SEARCH_TTL_MS else CHANNEL_SEARCH_EMPTY_TTL_MS
        if (now - cached.cachedAtMs < ttl) return@withContext cached.items
      }
      val results = runCatching { NewPipeExtractor.searchChannels(query.trim()) }.getOrDefault(emptyList())
      // Only cache non-empty results long-term; empty responses expire after 30s so transient errors self-heal.
      channelSearchCache[trimmed] = TimedChannelSearch(results, now)
      results
    }

  private data class TimedSuggestions(val items: List<String>, val cachedAtMs: Long)
  private val suggestionCache = ConcurrentHashMap<String, TimedSuggestions>()
  private const val SUGGESTION_TTL_MS = 5 * 60_000L

  suspend fun searchSuggestions(query: String): List<String> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim().lowercase()
      if (trimmed.isEmpty()) return@withContext emptyList()
      val now = System.currentTimeMillis()
      suggestionCache[trimmed]?.let { cached ->
        if (now - cached.cachedAtMs < SUGGESTION_TTL_MS) return@withContext cached.items
      }
      val results = runCatching { NewPipeExtractor.searchSuggestions(query.trim()) }.getOrDefault(emptyList())
      if (results.isNotEmpty()) {
        suggestionCache[trimmed] = TimedSuggestions(results, now)
      }
      results
    }

  private val TIMESTAMP_REGEX = Regex("""(?:(\d{1,2}):)?(\d{1,2}):(\d{2})""")
  private val CHAPTER_LINE_REGEX =
    Regex("""^\s*(?:[-•*]\s*)?(?:\[?((?:\d{1,2}:)?\d{1,2}:\d{2})\]?)\s*[-–—:|]?\s*(.+?)\s*$""")
  private val VTT_TIME_REGEX =
    Regex("""((?:\d{1,2}:)?\d{2}:\d{2}[.,]\d{3})\s*-->\s*((?:\d{1,2}:)?\d{2}:\d{2}[.,]\d{3})""")
  private val TAG_REGEX = Regex("""<[^>]+>""")

  suspend fun loadEnrichment(
    videoId: String,
    fallbackDurationMs: Long,
  ): PodcastEnrichmentBundle? =
    withContext(Dispatchers.IO) {
      if (videoId.isBlank()) return@withContext null

      memoryCache[videoId]?.let { return@withContext it }

      val appCtx = runCatching { echo.music.iad1tya.utils.AppContextHolder.appContext }.getOrNull()
      val isOffline = echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value
      if (appCtx != null) {
        val cached = echo.music.iad1tya.utils.PodcastOfflineCache.read(appCtx, videoId)
        if (cached != null) {
          memoryCache[videoId] = cached
          if (isOffline) return@withContext cached
        } else if (isOffline) {
          return@withContext null
        }
      } else if (isOffline) {
        return@withContext null
      }

      val negAt = negativeCache[videoId]
      val nowCheck = System.currentTimeMillis()
      if (negAt != null && nowCheck >= negAt && nowCheck - negAt < NEGATIVE_TTL_MS) {
        return@withContext null
      }

      try {
        val raw = NewPipeExtractor.getPodcastEnrichment(videoId)
        if (raw == null) {
          negativeCache[videoId] = System.currentTimeMillis()
          return@withContext null
        }

        val totalDur = if (raw.durationMs > 0L) raw.durationMs else fallbackDurationMs

        // 1. Fetch & parse WebVTT transcript (Read along + live [CC] captions)
        val transcript =
          raw.subtitleVttUrl?.let { url -> fetchAndParseVtt(url) }.orEmpty()

        // 2. Chapters: prefer native YouTube segments, fallback to description timestamps
        val chapters =
          if (raw.chapters.isNotEmpty()) {
            raw.chapters.mapIndexed { idx, ch ->
              val nextStart = raw.chapters.getOrNull(idx + 1)?.startMs ?: totalDur
              PodcastChapterItem(
                title = ch.title,
                startMs = ch.startMs,
                durationMs = (nextStart - ch.startMs).coerceAtLeast(0L),
                thumbnailUrl = ch.thumbnailUrl,
              )
            }
          } else {
            parseChaptersFromDescription(raw.description, totalDur)
          }

        // 3. "More from <Creator>": fetch directly from the REAL creator channel via loadChannel()
        //    (UULF long-form RSS feed + Videos tab + Podcasts tab — zero Shorts or random music clips).
        val creatorName = raw.uploaderName?.trim().orEmpty()
        fun normalizeChannel(name: String): String =
          name.lowercase().replace(Regex("[^a-z0-9]"), "")
        val creatorNorm = normalizeChannel(creatorName)
        fun isExactCreator(author: String?): Boolean {
          if (creatorNorm.isBlank() || author.isNullOrBlank()) return false
          val norm = normalizeChannel(author)
          return norm == creatorNorm || (norm.contains(creatorNorm) && norm.length <= creatorNorm.length + 8)
        }

        val nativeMapped =
          raw.relatedVideos
            .filter { it.id != videoId }
            .map { rv ->
              SongItem(
                id = rv.id,
                title = rv.title,
                artists = listOf(Artist(name = rv.author, id = null)),
                duration = rv.durationSec,
                thumbnail = rv.thumbnailUrl.orEmpty(),
                explicit = false,
              )
            }

        val channelKey =
          raw.uploaderChannelId?.takeIf { it.isNotBlank() }
            ?: raw.uploaderUrl?.takeIf { it.isNotBlank() }
            ?: if (creatorName.isNotBlank()) {
              runCatching {
                NewPipeExtractor.searchChannels(creatorName)
                  .firstOrNull { isExactCreator(it.name) }
                  ?.channelId
              }.getOrNull()
            } else {
              null
            }

        val realChannelPage =
          channelKey?.let { key ->
            runCatching { loadChannel(key, forceRefresh = false) }.getOrNull()
          }

        val resolvedChannelId = realChannelPage?.channelId?.takeIf { it.isNotBlank() } ?: raw.uploaderChannelId
        val resolvedChannelName =
          VerifiedChannelResolver.sanitizeChannelName(
            realChannelPage?.name?.takeIf { it.isNotBlank() } ?: creatorName,
            realChannelPage?.name?.takeIf { it.isNotBlank() } ?: creatorName,
          )
        val resolvedAvatarUrl =
          realChannelPage?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: raw.uploaderAvatarUrl?.takeIf { it.isNotBlank() }
        if (resolvedChannelId != null && resolvedChannelId.startsWith("UC") && resolvedChannelName.isNotBlank()) {
          VerifiedChannelResolver.put(
            VerifiedChannel(
              videoId = videoId,
              channelId = resolvedChannelId,
              cleanName = resolvedChannelName,
              avatarUrl = resolvedAvatarUrl,
              subscriberCount = realChannelPage?.subscriberCount,
              isVerified = realChannelPage?.isVerified == true,
            ),
          )
        }

        val remoteCfg = echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.current
        val minDurSec = remoteCfg.minEpisodeDurationSec
        val maxEpisodes = remoteCfg.maxCreatorEpisodes

        val channelLongFormEpisodes =
          if (realChannelPage != null && remoteCfg.preferRealChannelFeed) {
            (realChannelPage.videos + realChannelPage.podcasts)
              .asSequence()
              .filter { v ->
                v.id != videoId &&
                  !v.isShort &&
                  (v.durationSec == null || v.durationSec!! >= minDurSec)
              }
              .distinctBy { it.id }
              .map { v ->
                SongItem(
                  id = v.id,
                  title = v.title,
                  artists = listOf(Artist(name = resolvedChannelName, id = resolvedChannelId)),
                  duration = v.durationSec,
                  thumbnail =
                    v.thumbnailUrl?.takeIf { it.isNotBlank() }
                      ?: "https://i.ytimg.com/vi/${v.id}/hqdefault.jpg",
                  explicit = false,
                )
              }
              .take(maxEpisodes)
              .toList()
          } else {
            emptyList()
          }

        val creatorEpisodes =
          if (channelLongFormEpisodes.isNotEmpty()) {
            channelLongFormEpisodes
          } else {
            // Fallback strictly excludes Shorts / short clips (< minDurSec) so unrelated clips never hijack the shelf.
            nativeMapped
              .filter { item ->
                isExactCreator(item.artists.firstOrNull()?.name) &&
                  (item.duration == null || item.duration!! >= minDurSec)
              }
              .distinctBy { it.id }
              .take(maxEpisodes)
          }

        val creatorIds = creatorEpisodes.mapTo(mutableSetOf()) { it.id }
        val related =
          nativeMapped
            .filter { item ->
              item.id !in creatorIds &&
                (item.duration == null || item.duration!! >= 300)
            }
            .distinctBy { it.id }
            .take(8)

        val bundle =
          PodcastEnrichmentBundle(
            videoId = videoId,
            description = raw.description,
            uploadDate = raw.uploadDate,
            showName = resolvedChannelName.ifBlank { raw.uploaderName },
            showAvatarUrl = resolvedAvatarUrl ?: raw.uploaderAvatarUrl,
            channelId = resolvedChannelId ?: raw.uploaderChannelId,
            channelUrl = raw.uploaderUrl,
            subtitleLanguage = raw.subtitleLanguage,
            transcriptLines = transcript,
            chapters = chapters,
            creatorEpisodes = creatorEpisodes,
            relatedVideos = related,
          )

        // Store in bounded LRU memoryCache (removeEldestEntry caps at MAX_MEMORY_CACHE = 48).
        memoryCache[videoId] = bundle
        appCtx?.let { ctx -> echo.music.iad1tya.utils.PodcastOfflineCache.write(ctx, bundle) }
        Timber.tag(TAG)
          .d(
            "Enriched $videoId: ${transcript.size} captions, ${chapters.size} chapters, ${creatorEpisodes.size} from creator, ${related.size} related",
          )
        bundle
      } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
      } catch (e: Exception) {
        val appErr = echo.music.iad1tya.utils.AppError.from(e)
        Timber.tag(TAG).w(e, "Failed enriching $videoId [${appErr.diagnosticCode}]")
        if (appErr.allowsNegativeCache) {
          negativeCache[videoId] = System.currentTimeMillis()
        }
        null
      }
    }

  private fun fetchAndParseVtt(url: String): List<PodcastTranscriptLine> {
    return try {
      val req =
        Request.Builder()
          .url(url)
          .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
          .build()
      val vtt =
        httpClient.newCall(req).execute().use { resp ->
          if (resp.isSuccessful) resp.body?.string() else null
        } ?: return emptyList()
      parseWebVtt(vtt)
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun parseWebVtt(rawVtt: String): List<PodcastTranscriptLine> {
    val lines = rawVtt.replace("\r\n", "\n").replace("\r", "\n").split("\n")
    val out = mutableListOf<PodcastTranscriptLine>()
    var i = 0
    while (i < lines.size) {
      val match = VTT_TIME_REGEX.find(lines[i])
      if (match == null) {
        i++
        continue
      }
      val startMs = parseVttTimeMs(match.groupValues[1])
      val endMs = parseVttTimeMs(match.groupValues[2])
      i++
      val textBuilder = StringBuilder()
      while (i < lines.size && lines[i].isNotBlank()) {
        val cleaned =
          echo.music.iad1tya.utils.HtmlEntityDecoder.decode(lines[i], stripTags = true)
            .replace(Regex(">>+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isNotEmpty()) {
          if (textBuilder.isNotEmpty()) textBuilder.append(' ')
          textBuilder.append(cleaned)
        }
        i++
      }
      val cueText = textBuilder.toString().replace(Regex("\\s+"), " ").trim()
      if (cueText.isNotEmpty() && endMs > startMs) {
        // Drop ultra-short flash transition cues that YouTube auto-captions emit between lines
        if (endMs - startMs < 120L) continue
        out.add(PodcastTranscriptLine(startMs = startMs, endMs = endMs, text = cueText))
      }
    }

    // Ported from Cadence (osho-player) TranscriptRepository:
    // Strip exact trailing/leading word overlap against the last 16 emitted words so
    // YouTube's rolling 2-line auto-captions NEVER repeat phrases across consecutive cues.
    val deduplicated = mutableListOf<PodcastTranscriptLine>()
    val recentWords = ArrayDeque<String>()

    fun normWord(w: String): String =
      w.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    for (cue in out) {
      val words = cue.text.split(' ').filter { it.isNotBlank() }
      if (words.isEmpty()) continue
      val normWords = words.map(::normWord)
      val recentList = recentWords.toList()
      val maxOverlap = minOf(recentList.size, normWords.size, 16)
      var overlapCount = 0
      for (k in maxOverlap downTo 1) {
        var matched = true
        for (j in 0 until k) {
          if (recentList[recentList.size - k + j] != normWords[j]) {
            matched = false
            break
          }
        }
        if (matched) {
          overlapCount = k
          break
        }
      }
      if (overlapCount == normWords.size) continue
      val novelWords = words.drop(overlapCount)
      val novelText = novelWords.joinToString(" ").trim()
      if (novelText.isBlank()) continue
      deduplicated.add(cue.copy(text = novelText))
      novelWords.forEach { w ->
        val nw = normWord(w)
        if (nw.isNotEmpty()) {
          recentWords.addLast(nw)
          while (recentWords.size > 16) recentWords.removeFirst()
        }
      }
    }

    // Clamp overlapping end times so consecutive cues advance cleanly on beat with zero duplicate overlap
    for (idx in 0 until deduplicated.lastIndex) {
      val cur = deduplicated[idx]
      val next = deduplicated[idx + 1]
      if (cur.endMs > next.startMs) {
        deduplicated[idx] = cur.copy(endMs = maxOf(cur.startMs + 80L, next.startMs))
      }
    }
    return deduplicated
  }

  private fun parseVttTimeMs(raw: String): Long {
    val normalized = raw.replace(',', '.')
    val parts = normalized.split(':')
    val secParts = parts.last().split('.')
    val sec = secParts[0].toLongOrNull() ?: 0L
    val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLongOrNull() ?: 0L
    return when (parts.size) {
      3 -> {
        val h = parts[0].toLongOrNull() ?: 0L
        val m = parts[1].toLongOrNull() ?: 0L
        h * 3_600_000L + m * 60_000L + sec * 1_000L + ms
      }
      2 -> {
        val m = parts[0].toLongOrNull() ?: 0L
        m * 60_000L + sec * 1_000L + ms
      }
      else -> sec * 1_000L + ms
    }
  }

  private fun parseChaptersFromDescription(
    description: String,
    totalDurationMs: Long,
  ): List<PodcastChapterItem> {
    if (description.isBlank()) return emptyList()
    val raw = mutableListOf<Pair<String, Long>>()
    description.lines().forEach { line ->
      val m = CHAPTER_LINE_REGEX.find(line) ?: return@forEach
      val timeStr = m.groupValues[1]
      val title = m.groupValues[2].trim(' ', '-', '–', '—', ':', '|')
      if (title.isBlank() || title.length > 100) return@forEach
      val tMatch = TIMESTAMP_REGEX.find(timeStr) ?: return@forEach
      val h = tMatch.groupValues[1].toLongOrNull() ?: 0L
      val min = tMatch.groupValues[2].toLongOrNull() ?: 0L
      val s = tMatch.groupValues[3].toLongOrNull() ?: 0L
      val ms = h * 3_600_000L + min * 60_000L + s * 1_000L
      raw.add(title to ms)
    }
    if (raw.size < 2) return emptyList()
    val sorted = raw.sortedBy { it.second }.distinctBy { it.second }
    return sorted.mapIndexed { idx, (title, startMs) ->
      val nextStart = sorted.getOrNull(idx + 1)?.second ?: totalDurationMs
      PodcastChapterItem(
        title = title,
        startMs = startMs,
        durationMs = (nextStart - startMs).coerceAtLeast(0L),
      )
    }
  }
}
