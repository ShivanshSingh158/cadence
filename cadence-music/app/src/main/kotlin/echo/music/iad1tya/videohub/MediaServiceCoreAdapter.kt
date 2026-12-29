package echo.music.iad1tya.videohub

import android.content.Context
import android.os.SystemClock
import com.liskovsoft.mediaserviceinterfaces.data.MediaFormat
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.youtubeapi.service.CadenceVideoHubBridge
import echo.music.iad1tya.podcast.VideoTrackOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Sole class in `app` that imports `com.liskovsoft.*`.
 * Maps MediaServiceCore DTOs into pure Cadence `VideoHub*` models and applies structural Shorts stripping.
 */
object MediaServiceCoreAdapter {
  private const val TAG = "MscAdapter"
  private const val MAX_SHORTS_TOP_UP_PAGES = 2
  private const val MIN_NON_SHORT_PAGE_ITEMS = 8

  @Volatile private var initialized = false
  @Volatile private var lastSubscriptionsGroup: MediaGroup? = null
  @Volatile private var lastWatchLaterGroup: MediaGroup? = null

  fun init(
    context: Context,
    sharedOkHttpClient: okhttp3.OkHttpClient? = null,
    onPreconnectHost: (String) -> Unit,
  ) {
    if (initialized) return
    synchronized(this) {
      if (initialized) return
      QuickJsEngineProvider.install()
      CadenceVideoHubBridge.init(context, sharedOkHttpClient, onPreconnectHost)
      initialized = true
    }
  }

  fun applyAuth(accessToken: String?, pageId: String?) {
    CadenceVideoHubBridge.applyAuthHeaders(accessToken, pageId)
  }

  fun clearAuth() {
    CadenceVideoHubBridge.clearAuthHeaders()
    lastSubscriptionsGroup = null
    lastWatchLaterGroup = null
  }

  suspend fun requestDeviceCode(): CadenceVideoHubBridge.DeviceAuthCode? =
    withContext(Dispatchers.IO) { runCatching { CadenceVideoHubBridge.requestDeviceCode() }.getOrNull() }

  suspend fun pollDeviceToken(deviceCode: String): CadenceVideoHubBridge.TokenResult =
    withContext(Dispatchers.IO) { CadenceVideoHubBridge.pollDeviceToken(deviceCode) }

  suspend fun refreshAccessToken(refreshToken: String): CadenceVideoHubBridge.TokenResult =
    withContext(Dispatchers.IO) { CadenceVideoHubBridge.refreshAccessToken(refreshToken) }

  suspend fun fetchAccounts(): List<VideoHubAccount> =
    withContext(Dispatchers.IO) {
      runCatching {
        CadenceVideoHubBridge.fetchAccounts().map { acc ->
          VideoHubAccount(
            id = acc.id,
            name = acc.name,
            email = acc.email,
            avatarUrl = acc.avatarUrl,
            channelName = acc.channelName,
            pageId = acc.pageId,
            isBrandAccount = acc.isBrand,
          )
        }
      }.getOrDefault(emptyList())
    }

  suspend fun fetchHomePage(hasAuth: Boolean): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val raw = CadenceVideoHubBridge.fetchHomeWithFallback(hasAuth) ?: return@withContext null
      val useWeb = raw.source == "WEB_HOME"
      val seen = HashSet<String>()
      val items = ArrayList<VideoHubItem>(raw.items.size)
      raw.items.forEach { m ->
        val mapped = mapNonShortItem(m) ?: return@forEach
        if (seen.add(mapped.videoId)) items.add(mapped)
      }
      val shelves =
        ShortsFilter.filterShelves(
          raw.shelves.map { s ->
            VideoHubShelf(
              title = s.title,
              items = s.items.mapNotNull(::mapNonShortItem),
              nextPageKey = s.nextPageKey,
            )
          },
        ) { true }
      var nextKey = raw.nextPageKey
      var topUps = 0
      while (items.size < MIN_NON_SHORT_PAGE_ITEMS && !nextKey.isNullOrBlank() && topUps < MAX_SHORTS_TOP_UP_PAGES) {
        topUps++
        val extra = CadenceVideoHubBridge.continueHome(nextKey, useWeb = useWeb) ?: break
        extra.items.forEach { m ->
          val mapped = mapNonShortItem(m) ?: return@forEach
          if (seen.add(mapped.videoId)) items.add(mapped)
        }
        nextKey = extra.nextPageKey.takeIf { it != nextKey }
      }
      val chips =
        raw.topicChips.mapIndexed { idx, c ->
          VideoHubTopicChip(
            id = c.params?.takeIf { it.isNotBlank() } ?: "chip_${idx}_${c.title}",
            title = c.title,
            continuationToken = c.nextPageKey,
            params = c.params,
            isSelected = idx == 0 && c.title.equals("All", ignoreCase = true),
          )
        }
      VideoHubFeedPage(
        chips = chips,
        shelves = shelves,
        items = items,
        nextPageKey = nextKey,
        source = if (useWeb) VideoHubFeedSource.WEB_HOME else VideoHubFeedSource.TV_HOME_FALLBACK,
      )
    }

  suspend fun continueHomePage(
    nextPageKey: String,
    useWeb: Boolean,
    alreadySeenIds: Set<String> = emptySet(),
  ): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val seen = HashSet(alreadySeenIds)
      val items = mutableListOf<VideoHubItem>()
      val shelves = mutableListOf<VideoHubShelf>()
      var cursor: String? = nextPageKey
      var topUps = 0

      while (!cursor.isNullOrBlank() && topUps <= MAX_SHORTS_TOP_UP_PAGES) {
        val raw = CadenceVideoHubBridge.continueHome(cursor, useWeb = useWeb) ?: break
        raw.items.forEach { m ->
          val mapped = mapNonShortItem(m) ?: return@forEach
          if (seen.add(mapped.videoId)) items.add(mapped)
        }
        shelves.addAll(
          ShortsFilter.filterShelves(
            raw.shelves.map { s ->
              VideoHubShelf(title = s.title, items = s.items.mapNotNull(::mapNonShortItem), nextPageKey = s.nextPageKey)
            },
          ) { true },
        )
        val next = raw.nextPageKey
        cursor = if (next.isNullOrBlank() || next == cursor) null else next
        if (items.size >= MIN_NON_SHORT_PAGE_ITEMS) break
        topUps++
      }

      if (items.isEmpty() && shelves.isEmpty() && cursor == null) return@withContext null
      VideoHubFeedPage(
        shelves = shelves,
        items = items,
        nextPageKey = cursor,
        source = if (useWeb) VideoHubFeedSource.WEB_HOME else VideoHubFeedSource.TV_HOME_FALLBACK,
      )
    }

  suspend fun fetchTopicChipFeed(continuationToken: String): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val raw = CadenceVideoHubBridge.fetchTopicChipFeed(continuationToken) ?: return@withContext null
      val seen = HashSet<String>()
      val items =
        raw.items.mapNotNull(::mapNonShortItem).filter { seen.add(it.videoId) }
      VideoHubFeedPage(
        shelves =
          raw.shelves.mapNotNull { s ->
            val filtered = s.items.mapNotNull(::mapNonShortItem)
            if (filtered.isEmpty()) null else VideoHubShelf(s.title, filtered, s.nextPageKey)
          },
        items = items,
        nextPageKey = raw.nextPageKey,
        source = VideoHubFeedSource.WEB_HOME,
      )
    }

  suspend fun fetchSubscriptionsPage(): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val group = CadenceVideoHubBridge.fetchSubscriptions() ?: return@withContext null
      lastSubscriptionsGroup = group
      val items = group.mediaItems.orEmpty().filterNotNull().mapNotNull(::mapNonShortItem).distinctBy { it.videoId }
      VideoHubFeedPage(
        items = items,
        nextPageKey = group.nextPageKey,
        source = VideoHubFeedSource.SUBSCRIPTIONS,
      )
    }

  suspend fun continueSubscriptionsPage(alreadySeenIds: Set<String>): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val group = lastSubscriptionsGroup ?: return@withContext null
      val next = CadenceVideoHubBridge.continueMediaGroup(group) ?: return@withContext null
      lastSubscriptionsGroup = next
      val items =
        next.mediaItems.orEmpty().filterNotNull()
          .mapNotNull(::mapNonShortItem)
          .filter { it.videoId !in alreadySeenIds }
          .distinctBy { it.videoId }
      VideoHubFeedPage(
        items = items,
        nextPageKey = next.nextPageKey,
        source = VideoHubFeedSource.SUBSCRIPTIONS,
      )
    }

  suspend fun fetchWatchLaterPage(): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val group = CadenceVideoHubBridge.fetchWatchLater() ?: return@withContext null
      lastWatchLaterGroup = group
      val items = group.mediaItems.orEmpty().filterNotNull().mapNotNull(::mapNonShortItem).distinctBy { it.videoId }
      VideoHubFeedPage(
        items = items,
        nextPageKey = group.nextPageKey,
        source = VideoHubFeedSource.WATCH_LATER,
      )
    }

  suspend fun continueWatchLaterPage(alreadySeenIds: Set<String>): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val group = lastWatchLaterGroup ?: return@withContext null
      val next = CadenceVideoHubBridge.continueMediaGroup(group) ?: return@withContext null
      lastWatchLaterGroup = next
      val items =
        next.mediaItems.orEmpty().filterNotNull()
          .mapNotNull(::mapNonShortItem)
          .filter { it.videoId !in alreadySeenIds }
          .distinctBy { it.videoId }
      VideoHubFeedPage(
        items = items,
        nextPageKey = next.nextPageKey,
        source = VideoHubFeedSource.WATCH_LATER,
      )
    }

  suspend fun resolveFormatBundle(videoId: String, forceRefresh: Boolean = false): VideoFormatBundle? =
    withContext(Dispatchers.IO) {
      if (forceRefresh) {
        CadenceVideoHubBridge.invalidateFormatCache()
      }
      val info: MediaItemFormatInfo = CadenceVideoHubBridge.fetchFormatInfo(videoId) ?: return@withContext null
      if (info.isUnplayable) {
        Timber.tag(TAG).w("MSC unplayable for $videoId: ${info.playabilityReason}")
        return@withContext null
      }
      val clientName = info.clientInfo?.clientName?.uppercase().orEmpty()
      val clientUa =
        when {
          clientName.contains("IOS") -> com.music.innertube.models.YouTubeClient.IOS.userAgent
          clientName.contains("ANDROID_VR") -> com.music.innertube.models.YouTubeClient.ANDROID_VR_1_65_10.userAgent
          clientName.contains("ANDROID") -> com.music.innertube.models.YouTubeClient.MOBILE.userAgent
          clientName.contains("TV") -> com.music.innertube.models.YouTubeClient.TVHTML5.userAgent
          clientName.contains("WEB") ->
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36"
          else -> null
        }
      val adaptive = info.adaptiveFormats.orEmpty().filterNotNull()
      val lengthSecLong = info.lengthSeconds?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
      val maxFmtMs = adaptive.maxOfOrNull { it.approxDurationMs.toLong() } ?: 0L
      val durationMs = if (maxFmtMs > 0L) maxFmtMs else lengthSecLong * 1000L
      val bestAudio =
        adaptive
          .filter { it.mimeType?.startsWith("audio/") == true && !it.url.isNullOrBlank() }
          .let { pool ->
            pool.filter {
              val bps = it.bitrate?.toIntOrNull() ?: 0
              bps in 96_000..176_000
            }.maxByOrNull { it.bitrate?.toIntOrNull() ?: 0 }
              ?: pool.maxByOrNull { it.bitrate?.toIntOrNull() ?: 0 }
          }
      val tracks = mutableListOf<VideoTrackOption>()
      for (fmt in adaptive) {
        val mime = fmt.mimeType.orEmpty()
        if (!mime.startsWith("video/") || mime.contains("av01", ignoreCase = true)) continue
        val url = fmt.url?.takeIf { it.startsWith("http") } ?: continue
        val h = fmt.height
        if (h < 240) continue
        val (initStart, initEnd) = parseRange(fmt.init)
        val (indexStart, indexEnd) = parseRange(fmt.index)
        val codecs = Regex("""codecs="([^"]+)"""").find(mime)?.groupValues?.getOrNull(1)
        tracks.add(
          VideoTrackOption(
            label = "${h}p",
            height = h,
            videoUrl = url,
            audioUrl = bestAudio?.url,
            isMuxed = false,
            videoMimeType = mime.substringBefore(';').trim(),
            audioMimeType = bestAudio?.mimeType?.substringBefore(';')?.trim(),
            codecs = codecs,
            width = fmt.width,
            fps = fmt.fps?.toIntOrNull() ?: 30,
            bitrateBps = fmt.bitrate?.toIntOrNull() ?: 500_000,
            durationMs = if (fmt.approxDurationMs > 0) fmt.approxDurationMs.toLong() else durationMs,
            itag = fmt.iTag?.toIntOrNull() ?: 0,
            initStart = initStart,
            initEnd = initEnd,
            indexStart = indexStart,
            indexEnd = indexEnd,
            userAgent = clientUa,
          ),
        )
      }
      for (fmt in info.urlFormats.orEmpty().filterNotNull()) {
        val url = fmt.url?.takeIf { it.startsWith("http") } ?: continue
        val mime = fmt.mimeType.orEmpty()
        if (mime.contains("av01", ignoreCase = true)) continue
        val h = fmt.height
        if (h < 240) continue
        tracks.add(
          VideoTrackOption(
            label = "${h}p",
            height = h,
            videoUrl = url,
            audioUrl = null,
            isMuxed = true,
            videoMimeType = mime.substringBefore(';').trim().ifBlank { "video/mp4" },
            width = fmt.width,
            fps = fmt.fps?.toIntOrNull() ?: 30,
            bitrateBps = fmt.bitrate?.toIntOrNull() ?: 500_000,
            durationMs = durationMs,
            itag = fmt.iTag?.toIntOrNull() ?: 0,
            userAgent = clientUa,
          ),
        )
      }
      val hlsUrl = info.hlsManifestUrl?.takeIf { it.startsWith("http") }
      if (tracks.isEmpty() && hlsUrl != null) {
        tracks.add(
          VideoTrackOption(
            label = "Live",
            height = 720,
            videoUrl = hlsUrl,
            isMuxed = true,
            videoMimeType = "application/x-mpegURL",
            durationMs = 0L,
            userAgent = clientUa,
          ),
        )
      }
      if (tracks.isEmpty()) return@withContext null

      val earliestExpireSec =
        tracks.mapNotNull { t ->
          runCatching { android.net.Uri.parse(t.videoUrl).getQueryParameter("expire")?.toLongOrNull() }.getOrNull()
        }.minOrNull()
      val nowSec = System.currentTimeMillis() / 1000L
      val ttlMs =
        if (earliestExpireSec != null && earliestExpireSec > nowSec) {
          ((earliestExpireSec - nowSec) * 1000L).coerceAtLeast(60_000L)
        } else {
          20L * 60_000L
        }
      VideoFormatBundle(
        videoId = videoId,
        tracks = tracks,
        audioFallbackUrl = bestAudio?.url,
        hlsManifestUrl = hlsUrl,
        dashManifestUrl = info.dashManifestUrl?.takeIf { it.startsWith("http") },
        clientInfoUserAgent = clientUa,
        cpn = CadenceVideoHubBridge.getCurrentClientPlaybackNonce().takeIf { it.isNotBlank() },
        eventId = info.eventId?.takeIf { it.isNotBlank() },
        visitorMonitoringData = info.visitorMonitoringData?.takeIf { it.isNotBlank() },
        ofParam = info.ofParam?.takeIf { it.isNotBlank() },
        durationMs = durationMs,
        isLive = info.isLive,
        createdElapsedMs = SystemClock.elapsedRealtime(),
        ttlMs = ttlMs,
        resolvedByEngine = "MEDIA_SERVICE_CORE",
      )
    }

  suspend fun sendCreateWatchRecord(
    videoId: String,
    lengthSec: Float,
    watchStartSec: Float,
    cpn: String,
    eventId: String,
    vm: String,
    ofParam: String,
    markShortFullyWatched: Boolean = false,
  ): Boolean =
    withContext(Dispatchers.IO) {
      CadenceVideoHubBridge.sendCreateWatchRecord(
        videoId, lengthSec, watchStartSec, cpn, eventId, vm, ofParam, markShortFullyWatched,
      )
    }

  suspend fun sendUpdateWatchTimeFinal(
    videoId: String,
    lengthSec: Float,
    startSec: Float,
    endSec: Float,
    cpn: String,
    eventId: String,
    vm: String,
    ofParam: String,
    markShortFullyWatched: Boolean = false,
  ): Boolean =
    withContext(Dispatchers.IO) {
      CadenceVideoHubBridge.sendUpdateWatchTimeFinal(
        videoId, lengthSec, startSec, endSec, cpn, eventId, vm, ofParam, markShortFullyWatched,
      )
    }

  private fun parseRange(rangeStr: String?): Pair<Long, Long> {
    if (rangeStr.isNullOrBlank()) return -1L to -1L
    val dash = rangeStr.indexOf('-')
    if (dash <= 0 || dash >= rangeStr.lastIndex) return -1L to -1L
    val s = rangeStr.substring(0, dash).trim().toLongOrNull() ?: return -1L to -1L
    val e = rangeStr.substring(dash + 1).trim().toLongOrNull() ?: return -1L to -1L
    return s to e
  }

  private fun mapNonShortItem(item: MediaItem): VideoHubItem? {
    val videoId = item.videoId?.takeIf { it.isNotBlank() }
    val candidate =
      ShortsFilter.Candidate(
        videoId = videoId,
        playlistId = item.playlistId,
        channelId = item.channelId,
        playlistParams = item.params,
        title = item.title,
        isMarkedShorts = item.isShorts,
        badgeText = item.badgeText,
        urlOrPath = item.reloadPageKey,
        hasNestedUploads = item.hasUploads(),
      )
    if (ShortsFilter.isShort(candidate)) return null
    val id = videoId ?: return null
    val secondText = item.secondTitle?.toString().orEmpty()
    return VideoHubItem(
      videoId = id,
      title = item.title.orEmpty(),
      channelName = item.author.orEmpty().ifBlank { secondText.substringBefore("•").trim() },
      channelId = item.channelId?.takeIf { it.isNotBlank() },
      thumbnailUrl = item.cardImageUrl.orEmpty().ifBlank { item.backgroundImageUrl.orEmpty() },
      durationMs = item.durationMs.coerceAtLeast(0L),
      publishedLabel = item.productionDate?.takeIf { it.isNotBlank() },
      percentWatched = item.percentWatched.coerceIn(0, 100),
      isLive = item.isLive,
      isUpcoming = item.isUpcoming,
      isPodcastCandidate = item.durationMs >= 15L * 60_000L,
      clickTrackingParams = item.clickTrackingParams,
      feedbackToken = item.feedbackToken,
    )
  }
}
