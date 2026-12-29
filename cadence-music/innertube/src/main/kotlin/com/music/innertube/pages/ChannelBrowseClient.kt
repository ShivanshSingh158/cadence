package com.music.innertube.pages

import com.music.innertube.InnerTube
import com.music.innertube.NewPipeChannelPage
import com.music.innertube.NewPipeChannelPlaylist
import com.music.innertube.NewPipeChannelVideo
import com.music.innertube.YouTube
import com.music.innertube.utils.filterAddressesByIpVersion
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Direct YouTube InnerTube `WEB` channel client aligned with YouTube's live `lockupViewModel`
 * schema and `osho-player`'s proven pipeline.
 *
 * Advantages over scraping via NewPipe `ChannelInfo`:
 * - Parses BOTH modern `lockupViewModel` (`LOCKUP_CONTENT_TYPE_VIDEO` +
 *   `thumbnailBottomOverlayViewModel` duration badges) AND classic `videoRenderer`/`gridVideoRenderer`
 * - Forces the `Latest` sort chip on the `Videos` tab (never `Popular` / `Oldest`)
 * - Accurate `totalVideoCount` (`821 videos`) & `subscriberCount` from `pageHeaderViewModel`
 * - Native continuation tokens for infinite scroll without holding NewPipe extractors in memory
 * - Server-side in-channel search (`params = "EgZzZWFyY2jyBgQKAloA"`) across the full catalog
 * - Honors `YouTube.proxy`, `YouTube.proxyAuth`, `YouTube.ipVersion`, `YouTube.visitorData`,
 *   `YouTube.locale.gl`, `fastFallback`, and retries transient `IOException` once.
 */
object ChannelBrowseClient {
  private const val BROWSE_URL = "https://www.youtube.com/youtubei/v1/browse"
  private const val RESOLVE_URL = "https://www.youtube.com/youtubei/v1/navigation/resolve_url"
  private const val CLIENT_NAME_ID = "1"
  private const val CLIENT_VERSION = "2.20250501.00.00"
  private const val IN_CHANNEL_SEARCH_PARAMS = "EgZzZWFyY2jyBgQKAloA"
  internal const val MIN_LONG_FORM_SECONDS = 61
  private const val USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36"
  private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  private val CHANNEL_ID_IN_URL_REGEX = Regex("""youtube\.com/channel/(UC[A-Za-z0-9_-]{14,})""")
  private val WHITESPACE_REGEX = Regex("""\s+""")
  private val FIRST_INT_REGEX = Regex("""(\d+)""")
  private val LOCKUP_COUNT_REGEX = Regex("""(\d[\d,]*)\s*(?:video|episode)s?""", RegexOption.IGNORE_CASE)
  private val DAY_REGEX = Regex("""(\d+)\s*day""")
  private val HOUR_REGEX = Regex("""(\d+)\s*hour""")
  private val MINUTE_REGEX = Regex("""(\d+)\s*minute""")
  private val SECOND_REGEX = Regex("""(\d+)\s*second""")
  private val MONTH_ABBR_REGEX = Regex("""\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)\b""")
  private val COMPACT_COUNT_REGEX = Regex("""(\d+(?:\.\d+)?)\s*(crores?|cr|lakhs?|lacs?|[kmb])?\b""")

  private val json = Json { ignoreUnknownKeys = true }
  private val sharedPool by lazy { ConnectionPool(8, 5, TimeUnit.MINUTES) }

  @Volatile private var cachedClientBase: OkHttpClient? = null
  @Volatile private var cachedClient: OkHttpClient? = null

  /** Returns an OkHttpClient matching YouTube's live proxy / IP-version configuration. */
  fun sharedHttpClient(): OkHttpClient {
    val base = InnerTube.sharedOkHttpClient
    cachedClient?.let { existing ->
      if (cachedClientBase === base) return existing
    }
    return synchronized(this) {
      cachedClient?.let { existing ->
        if (cachedClientBase === base) return@synchronized existing
      }
      val built =
        (base?.newBuilder() ?: OkHttpClient.Builder())
          .apply {
            if (base == null) {
              connectionPool(sharedPool)
            }
          }
          .fastFallback(true)
          .connectTimeout(8, TimeUnit.SECONDS)
          .readTimeout(12, TimeUnit.SECONDS)
          .writeTimeout(8, TimeUnit.SECONDS)
          .callTimeout(18, TimeUnit.SECONDS)
          .dns(
            object : Dns {
              override fun lookup(hostname: String): List<java.net.InetAddress> {
                val addresses = Dns.SYSTEM.lookup(hostname)
                return filterAddressesByIpVersion(addresses, YouTube.ipVersion)
              }
            },
          )
          .proxySelector(
            object : ProxySelector() {
              override fun select(uri: URI?): List<Proxy> =
                listOf(YouTube.proxy ?: Proxy.NO_PROXY)

              override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {}
            },
          )
          .proxyAuthenticator { _, response ->
            if (response.request.header("Proxy-Authorization") != null) return@proxyAuthenticator null
            YouTube.proxyAuth?.let { auth ->
              response.request.newBuilder().header("Proxy-Authorization", auth).build()
            }
          }
          .build()
      cachedClientBase = base
      cachedClient = built
      built
    }
  }

  data class ChannelFeedSlice(
    val videos: List<NewPipeChannelVideo> = emptyList(),
    val playlists: List<NewPipeChannelPlaylist> = emptyList(),
    val continuationToken: String? = null,
    val latestSortSelected: Boolean? = null,
    val latestSortToken: String? = null,
  )

  data class ChannelBrowseResult(
    val ucId: String,
    val title: String = "",
    val description: String = "",
    val avatarUrl: String? = null,
    val bannerUrl: String? = null,
    val subscriberCount: Long? = null,
    val totalVideoCount: Int? = null,
    val isVerified: Boolean = false,
    val tabParamsByLabel: Map<String, Pair<String, String?>> = emptyMap(),
    val feed: ChannelFeedSlice = ChannelFeedSlice(),
  )

  fun resolveHandleToUcId(channelIdOrUrl: String): String? {
    val trimmed = channelIdOrUrl.trim()
    if (trimmed.isBlank()) return null
    if (trimmed.startsWith("UC") && trimmed.length >= 16) return trimmed
    CHANNEL_ID_IN_URL_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    val url =
      when {
        trimmed.startsWith("http", ignoreCase = true) -> trimmed
        trimmed.startsWith("@") -> "https://www.youtube.com/$trimmed"
        trimmed.startsWith("/@") || trimmed.startsWith("/c/") || trimmed.startsWith("/user/") ->
          "https://www.youtube.com$trimmed"
        trimmed.startsWith("c/", ignoreCase = true) || trimmed.startsWith("user/", ignoreCase = true) ->
          "https://www.youtube.com/$trimmed"
        else -> "https://www.youtube.com/@$trimmed"
      }
    val payload =
      buildJsonObject {
        put("context", webContext())
        put("url", JsonPrimitive(url))
      }
    val root = postJson(RESOLVE_URL, payload) ?: return null
    return root["endpoint"]
      ?.jsonObject
      ?.get("browseEndpoint")
      ?.jsonObject
      ?.get("browseId")
      ?.jsonPrimitive
      ?.contentOrNull
      ?.takeIf { it.startsWith("UC") }
  }

  fun fetchChannelBrowse(
    browseId: String,
    params: String? = null,
    continuation: String? = null,
  ): ChannelBrowseResult? {
    val payload =
      buildJsonObject {
        put("context", webContext())
        if (!continuation.isNullOrBlank()) {
          put("continuation", JsonPrimitive(continuation))
        } else {
          put("browseId", JsonPrimitive(browseId))
          if (!params.isNullOrBlank()) put("params", JsonPrimitive(params))
        }
      }
    val root = postJson(BROWSE_URL, payload) ?: return null
    return parseChannelBrowseJson(root, fallbackUcId = browseId)
  }

  /**
   * Fetches a complete [NewPipeChannelPage] (header, Latest-sorted Videos tab, Shows/Podcasts/Playlists
   * tabs, and continuation token) strictly via InnerTube `WEB` browse.
   *
   * Returns `null` whenever usable VOD videos (`>= 61s`) cannot be extracted so callers cleanly fall
   * back to `NewPipeExtractor` instead of caching a poisoned playlists-only page.
   */
  fun fetchFullChannelPage(channelIdOrUrl: String): NewPipeChannelPage? {
    val ucId = resolveHandleToUcId(channelIdOrUrl) ?: return null
    val root = fetchChannelBrowse(browseId = ucId) ?: return null
    if (root.title.isBlank()) return null

    val videosTabPair =
      root.tabParamsByLabel["videos"]
        ?: root.tabParamsByLabel["podcasts"]

    var tabFeed =
      if (videosTabPair != null) {
        fetchChannelBrowse(browseId = videosTabPair.first, params = videosTabPair.second)?.feed
      } else {
        null
      }

    // Explicitly force "Latest" sort when YouTube returns a different active sort chip (e.g. Popular/Oldest).
    if (tabFeed?.latestSortSelected == false && !tabFeed.latestSortToken.isNullOrBlank()) {
      fetchChannelBrowse(browseId = "", continuation = tabFeed.latestSortToken)?.feed?.let { latestFeed ->
        if (latestFeed.videos.isNotEmpty()) {
          tabFeed = latestFeed
        }
      }
    }

    val videos =
      (tabFeed?.videos.orEmpty().ifEmpty { root.feed.videos })
        .filter(::isEligibleLongFormVod)
        .distinctBy { it.id }

    val showTabPairs =
      listOfNotNull(
          root.tabParamsByLabel["podcasts"],
          root.tabParamsByLabel["playlists"],
        )
        .filter { it != videosTabPair }
        .distinct()

    val fetchedTabFeeds = HashMap<Pair<String, String?>, ChannelFeedSlice?>(showTabPairs.size)
    fun getCachedTabFeed(pair: Pair<String, String?>): ChannelFeedSlice? =
      fetchedTabFeeds.getOrPut(pair) {
        fetchChannelBrowse(browseId = pair.first, params = pair.second)?.feed
      }

    val playlists =
      showTabPairs
        .flatMap { pair -> getCachedTabFeed(pair)?.playlists.orEmpty() }
        .distinctBy { it.id }

    val podcastsFromTab =
      root.tabParamsByLabel["podcasts"]
        ?.takeIf { it != videosTabPair }
        ?.let { pair ->
          getCachedTabFeed(pair)
            ?.videos
            ?.filter(::isEligibleLongFormVod)
            ?.distinctBy { it.id }
        }
        .orEmpty()

    // Never return a poisoned empty-videos page when playlists exist — let NewPipe fallback run.
    if (videos.isEmpty() && podcastsFromTab.isEmpty()) return null

    val nextTok = tabFeed?.continuationToken ?: root.feed.continuationToken
    return NewPipeChannelPage(
      channelId = root.ucId.ifBlank { ucId },
      name = root.title,
      description = root.description,
      avatarUrl = root.avatarUrl,
      bannerUrl = root.bannerUrl,
      subscriberCount = root.subscriberCount,
      isVerified = root.isVerified,
      videos = videos,
      podcasts = podcastsFromTab,
      shorts = emptyList(),
      playlists = playlists,
      hasMoreVideos = !nextTok.isNullOrBlank(),
      hasMorePlaylists = false,
      totalVideoCount = root.totalVideoCount,
      continuationToken = nextTok,
    )
  }

  /** Fetches the next page of long-form VOD videos (`>= 61s`) for a channel continuation token. */
  fun fetchContinuationVideos(continuationToken: String): Pair<List<NewPipeChannelVideo>, String?> {
    if (continuationToken.isBlank()) return emptyList<NewPipeChannelVideo>() to null
    val res = fetchChannelBrowse(browseId = "", continuation = continuationToken)
      ?: return emptyList<NewPipeChannelVideo>() to null
    val items =
      res.feed.videos
        .filter(::isEligibleLongFormVod)
        .distinctBy { it.id }
    return items to res.feed.continuationToken
  }

  /** Server-side in-channel search across the creator's entire catalog (all 12,000+ videos). */
  fun searchWithinChannel(ucId: String, query: String): List<NewPipeChannelVideo> {
    val cleanUc = ucId.trim()
    val cleanQuery = query.trim()
    if (!cleanUc.startsWith("UC") || cleanQuery.length < 2) return emptyList()
    val payload =
      buildJsonObject {
        put("context", webContext())
        put("browseId", JsonPrimitive(cleanUc))
        put("params", JsonPrimitive(IN_CHANNEL_SEARCH_PARAMS))
        put("query", JsonPrimitive(cleanQuery))
      }
    val root = postJson(BROWSE_URL, payload) ?: return emptyList()
    return parseBrowseFeedJson(root).videos
      .filter(::isEligibleLongFormVod)
      .distinctBy { it.id }
  }

  private fun isEligibleLongFormVod(video: NewPipeChannelVideo): Boolean {
    if (video.isShort) return false
    val dur = video.durationSec ?: return false
    return dur >= MIN_LONG_FORM_SECONDS
  }

  private fun webContext(): JsonObject =
    buildJsonObject {
      put(
        "client",
        buildJsonObject {
          put("clientName", JsonPrimitive("WEB"))
          put("clientVersion", JsonPrimitive(CLIENT_VERSION))
          // Keep hl="en" so relative dates/counts parse deterministically; pass user's gl for region routing.
          put("hl", JsonPrimitive("en"))
          val gl = YouTube.locale.gl.takeIf { it.length == 2 } ?: Locale.getDefault().country.takeIf { it.length == 2 } ?: "IN"
          put("gl", JsonPrimitive(gl))
          YouTube.visitorData?.takeIf { it.isNotBlank() }?.let { put("visitorData", JsonPrimitive(it)) }
        },
      )
    }

  private fun postJson(url: String, payload: JsonObject): JsonObject? {
    val gl = YouTube.locale.gl.takeIf { it.length == 2 } ?: Locale.getDefault().country.takeIf { it.length == 2 } ?: "IN"
    val bodyStr = payload.toString()
    val reqBuilder =
      Request.Builder()
        .url(url)
        .post(bodyStr.toRequestBody(JSON_MEDIA_TYPE))
        .header("Content-Type", "application/json")
        .header("User-Agent", USER_AGENT)
        .header("Origin", "https://www.youtube.com")
        .header("Referer", "https://www.youtube.com/")
        .header("Accept-Language", "en-$gl,en;q=0.9")
        .header("X-YouTube-Client-Name", CLIENT_NAME_ID)
        .header("X-YouTube-Client-Version", CLIENT_VERSION)
    YouTube.visitorData?.takeIf { it.isNotBlank() }?.let {
      reqBuilder.header("X-Goog-Visitor-Id", it)
    }
    val req = reqBuilder.build()
    val client = sharedHttpClient()
    for (attempt in 0..1) {
      try {
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return null
          val body = resp.body.string()
          if (body.isBlank()) return null
          return json.parseToJsonElement(body).jsonObject
        }
      } catch (_: IOException) {
        if (attempt == 1) return null
      } catch (_: Throwable) {
        return null
      }
    }
    return null
  }

  internal fun parseChannelBrowseJson(
    root: JsonObject,
    fallbackUcId: String = "",
  ): ChannelBrowseResult {
    val header = root["header"]?.jsonObject
    val pageVm =
      header
        ?.get("pageHeaderRenderer")
        ?.jsonObject
        ?.get("content")
        ?.jsonObject
        ?.get("pageHeaderViewModel")
        ?.jsonObject
    val c4 = header?.get("c4TabbedHeaderRenderer")?.jsonObject

    val title =
      pageVm
        ?.get("title")
        ?.jsonObject
        ?.get("dynamicTextViewModel")
        ?.jsonObject
        ?.get("text")
        ?.jsonObject
        ?.get("content")
        ?.jsonPrimitive
        ?.contentOrNull
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: c4?.get("title")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()

    val description =
      pageVm
        ?.get("description")
        ?.jsonObject
        ?.get("descriptionPreviewViewModel")
        ?.jsonObject
        ?.get("description")
        ?.jsonObject
        ?.get("content")
        ?.jsonPrimitive
        ?.contentOrNull
        ?.trim()
        .orEmpty()

    val avatarUrl =
      extractBestThumbUrl(
        pageVm
          ?.get("image")
          ?.jsonObject
          ?.get("decoratedAvatarViewModel")
          ?.jsonObject
          ?.get("avatar")
          ?.jsonObject
          ?.get("avatarViewModel")
          ?.jsonObject
          ?.get("image"),
      ) ?: extractBestThumbUrl(c4?.get("avatar"))

    val bannerUrl =
      extractBestThumbUrl(
        pageVm
          ?.get("banner")
          ?.jsonObject
          ?.get("imageBannerViewModel")
          ?.jsonObject
          ?.get("image"),
      ) ?: extractBestThumbUrl(c4?.get("banner"))

    val isVerified =
      jsonContainsString(c4?.get("badges"), "VERIFIED") ||
        jsonContainsString(pageVm?.get("title"), "CHECK_CIRCLE") ||
        jsonContainsString(pageVm?.get("title"), "VERIFIED")

    var subscriberCount: Long? = null
    var totalVideoCount: Int? = null
    val metaParts = mutableListOf<String>()
    pageVm
      ?.get("metadata")
      ?.jsonObject
      ?.get("contentMetadataViewModel")
      ?.jsonObject
      ?.get("metadataRows")
      ?.jsonArray
      ?.forEach { rowEl ->
        (rowEl as? JsonObject)?.get("metadataParts")?.jsonArray?.forEach { partEl ->
          (partEl as? JsonObject)
            ?.get("text")
            ?.jsonObject
            ?.get("content")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let(metaParts::add)
        }
      }
    extractRunsText(c4?.get("subscriberCountText")).takeIf { it.isNotBlank() }?.let(metaParts::add)
    extractRunsText(c4?.get("videosCountText")).takeIf { it.isNotBlank() }?.let(metaParts::add)

    for (part in metaParts) {
      val low = part.lowercase()
      if (subscriberCount == null && low.contains("subscriber")) {
        val parsed = parseCompactCount(part)
        if (parsed > 0L) subscriberCount = parsed
      }
      if (totalVideoCount == null && low.contains("video")) {
        val parsed = parseCompactCount(part).toInt()
        if (parsed > 0) totalVideoCount = parsed
      }
    }

    val tabsMap = LinkedHashMap<String, Pair<String, String?>>()
    root["contents"]
      ?.jsonObject
      ?.get("twoColumnBrowseResultsRenderer")
      ?.jsonObject
      ?.get("tabs")
      ?.jsonArray
      ?.forEach { tEl ->
        val tr = (tEl as? JsonObject)?.get("tabRenderer")?.jsonObject ?: return@forEach
        val tabTitle = tr["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val ep = tr["endpoint"]?.jsonObject?.get("browseEndpoint")?.jsonObject
        val bid = ep?.get("browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
        val bParams = ep?.get("params")?.jsonPrimitive?.contentOrNull
        if (tabTitle.isNotBlank() && bid.isNotBlank()) {
          tabsMap[tabTitle.lowercase()] = bid to bParams
        }
      }

    val feed = parseBrowseFeedJson(root)
    val resolvedUcId =
      fallbackUcId.takeIf { it.startsWith("UC") }
        ?: tabsMap.values.firstOrNull { it.first.startsWith("UC") }?.first
        ?: fallbackUcId

    return ChannelBrowseResult(
      ucId = resolvedUcId,
      title = title,
      description = description,
      avatarUrl = normalizeHttpsUrl(avatarUrl),
      bannerUrl = normalizeHttpsUrl(bannerUrl),
      subscriberCount = subscriberCount,
      totalVideoCount = totalVideoCount,
      isVerified = isVerified,
      tabParamsByLabel = tabsMap,
      feed = feed,
    )
  }

  internal fun parseBrowseFeedJson(root: JsonObject): ChannelFeedSlice {
    val videos = ArrayList<NewPipeChannelVideo>()
    val playlists = ArrayList<NewPipeChannelPlaylist>()
    val seenVids = HashSet<String>()
    val seenPls = HashSet<String>()
    var continuationToken: String? = null
    var latestSortSelected: Boolean? = null
    var latestSortToken: String? = null

    fun captureChipSort(chipsArr: JsonArray?) {
      chipsArr?.forEach { chipEl ->
        val obj = chipEl as? JsonObject ?: return@forEach
        val vm = obj["chipViewModel"]?.jsonObject
        val classic = obj["chipCloudChipRenderer"]?.jsonObject
        val label =
          vm?.get("text")?.jsonPrimitive?.contentOrNull?.trim()
            ?: extractRunsText(classic?.get("text"))
        if (label.equals("Latest", ignoreCase = true)) {
          val selected =
            vm?.get("selected")?.jsonPrimitive?.contentOrNull?.equals("true", ignoreCase = true)
              ?: classic?.get("isSelected")?.jsonPrimitive?.contentOrNull?.equals("true", ignoreCase = true)
          latestSortSelected = selected ?: false
          val tok =
            vm
              ?.get("tapCommand")
              ?.jsonObject
              ?.get("innertubeCommand")
              ?.jsonObject
              ?.get("continuationCommand")
              ?.jsonObject
              ?.get("token")
              ?.jsonPrimitive
              ?.contentOrNull
              ?: classic
                ?.get("navigationEndpoint")
                ?.jsonObject
                ?.get("continuationCommand")
                ?.jsonObject
                ?.get("token")
                ?.jsonPrimitive
                ?.contentOrNull
          if (!tok.isNullOrBlank()) latestSortToken = tok
        }
      }
    }

    fun walk(el: JsonElement?) {
      when (el) {
        is JsonArray -> el.forEach(::walk)
        is JsonObject -> {
          el["chipBarViewModel"]?.jsonObject?.get("chips")?.jsonArray?.let(::captureChipSort)
          el["feedFilterChipBarRenderer"]?.jsonObject?.get("contents")?.jsonArray?.let(::captureChipSort)

          el["videoRenderer"]?.jsonObject?.let { vr ->
            parseVideoRenderer(vr)?.let { v ->
              if (seenVids.add(v.id)) videos.add(v)
            }
          }
          el["gridVideoRenderer"]?.jsonObject?.let { vr ->
            parseVideoRenderer(vr)?.let { v ->
              if (seenVids.add(v.id)) videos.add(v)
            }
          }
          el["playlistRenderer"]?.jsonObject?.let { pr ->
            parsePlaylistRenderer(pr)?.let { p ->
              if (seenPls.add(p.id)) playlists.add(p)
            }
          }
          el["gridPlaylistRenderer"]?.jsonObject?.let { pr ->
            parsePlaylistRenderer(pr)?.let { p ->
              if (seenPls.add(p.id)) playlists.add(p)
            }
          }
          el["lockupViewModel"]?.jsonObject?.let { lvm ->
            val pl = parseLockupPlaylist(lvm)
            if (pl != null) {
              if (seenPls.add(pl.id)) playlists.add(pl)
            } else {
              parseLockupVideo(lvm)?.let { v ->
                if (seenVids.add(v.id)) videos.add(v)
              }
            }
          }
          if (continuationToken == null) {
            el["continuationItemRenderer"]
              ?.jsonObject
              ?.get("continuationEndpoint")
              ?.jsonObject
              ?.get("continuationCommand")
              ?.jsonObject
              ?.get("token")
              ?.jsonPrimitive
              ?.contentOrNull
              ?.takeIf { it.isNotBlank() }
              ?.let { continuationToken = it }
          }
          el.values.forEach(::walk)
        }
        else -> Unit
      }
    }

    root["contents"]?.let(::walk)
    root["onResponseReceivedActions"]?.let(::walk)
    root["onResponseReceivedEndpoints"]?.let(::walk)

    return ChannelFeedSlice(
      videos = videos,
      playlists = playlists,
      continuationToken = continuationToken,
      latestSortSelected = latestSortSelected,
      latestSortToken = latestSortToken,
    )
  }

  private fun parseVideoRenderer(vr: JsonObject): NewPipeChannelVideo? {
    val id = vr["videoId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.length >= 6 } ?: return null
    val title = extractRunsText(vr["title"])
    if (title.isBlank()) return null

    // Drop Shorts explicitly via nav URL or hashtag
    val navUrl =
      vr["navigationEndpoint"]
        ?.jsonObject
        ?.get("commandMetadata")
        ?.jsonObject
        ?.get("webCommandMetadata")
        ?.jsonObject
        ?.get("url")
        ?.jsonPrimitive
        ?.contentOrNull
        .orEmpty()
    val isShort =
      navUrl.contains("/shorts/", ignoreCase = true) ||
        title.contains("#short", ignoreCase = true)
    if (isShort) return null

    var isLiveOrUpcoming = false
    var durationText = extractRunsText(vr["lengthText"])
    if (isLiveOrUpcomingText(durationText)) isLiveOrUpcoming = true
    if (durationText.isBlank()) {
      vr["thumbnailOverlays"]?.jsonArray?.forEach { ov ->
        val txt =
          extractRunsText(
            (ov as? JsonObject)
              ?.get("thumbnailOverlayTimeStatusRenderer")
              ?.jsonObject
              ?.get("text"),
          )
        if (isLiveOrUpcomingText(txt)) isLiveOrUpcoming = true
        if (txt.contains(':')) durationText = txt
      }
    }
    if (isLiveOrUpcoming || hasLiveOrUpcomingBadge(vr["badges"])) return null

    val durationSec =
      parseDurationClockSeconds(durationText).takeIf { it > 0 }
        ?: vr["lengthSeconds"]?.jsonPrimitive?.longOrNull?.takeIf { it > 0L }?.toInt()
        ?: extractAccessibilityDurationSeconds(vr)

    // Locked-in rule: hide all 0-duration / live / upcoming items until finished VOD is >= 61s.
    if (durationSec == null || durationSec < MIN_LONG_FORM_SECONDS) return null

    val published =
      extractRunsText(vr["publishedTimeText"])
        .ifBlank { extractRunsText(vr["publishedDateText"]) }
        .takeIf { it.isNotBlank() }

    val viewText =
      extractRunsText(vr["shortViewCountText"])
        .ifBlank { extractRunsText(vr["viewCountText"]) }
    val viewCount = parseCompactCount(viewText).takeIf { it > 0L }

    val description =
      extractRunsText(vr["descriptionSnippet"])
        .ifBlank {
          vr["detailedMetadataSnippets"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("snippetText")
            ?.let(::extractRunsText)
            .orEmpty()
        }
        .replace(WHITESPACE_REGEX, " ")
        .trim()
        .takeIf { it.isNotBlank() }

    val thumb =
      normalizeHttpsUrl(extractBestThumbUrl(vr["thumbnail"]))
        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"

    return NewPipeChannelVideo(
      id = id,
      title = title,
      thumbnailUrl = thumb,
      durationSec = durationSec,
      uploadDate = published,
      uploadTimestampMs = null,
      viewCount = viewCount,
      isShort = false,
      description = description,
    )
  }

  /**
   * Parses YouTube's modern `lockupViewModel` (`LOCKUP_CONTENT_TYPE_VIDEO`) cards returned on the
   * `Videos` tab since 2025/2026 — including the new `thumbnailBottomOverlayViewModel` duration badge.
   */
  private fun parseLockupVideo(lvm: JsonObject): NewPipeChannelVideo? {
    val contentType = lvm["contentType"]?.jsonPrimitive?.contentOrNull.orEmpty()
    if (
      contentType.contains("PLAYLIST", ignoreCase = true) ||
      contentType.contains("PODCAST", ignoreCase = true) ||
      lvm["contentImage"]?.jsonObject?.containsKey("collectionThumbnailViewModel") == true
    ) {
      return null
    }
    if (contentType.isNotBlank() && !contentType.contains("VIDEO", ignoreCase = true)) {
      return null
    }
    val id = lvm["contentId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.length >= 6 } ?: return null
    val meta = lvm["metadata"]?.jsonObject?.get("lockupMetadataViewModel")?.jsonObject ?: return null
    val title = meta["title"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    if (title.isBlank()) return null

    val onTapUrl =
      lvm["rendererContext"]
        ?.jsonObject
        ?.get("commandContext")
        ?.jsonObject
        ?.get("onTap")
        ?.jsonObject
        ?.get("innertubeCommand")
        ?.jsonObject
        ?.get("commandMetadata")
        ?.jsonObject
        ?.get("webCommandMetadata")
        ?.jsonObject
        ?.get("url")
        ?.jsonPrimitive
        ?.contentOrNull
        .orEmpty()
    if (onTapUrl.contains("/shorts/", ignoreCase = true) || title.contains("#short", ignoreCase = true)) {
      return null
    }

    val thumbVm = lvm["contentImage"]?.jsonObject?.get("thumbnailViewModel")?.jsonObject
    var durationText = ""
    var badgeA11yLabel: String? = null
    var isLiveOrUpcoming = false

    val overlays = thumbVm?.get("overlays")?.jsonArray.orEmpty()
    for (ov in overlays) {
      val ovObj = ov as? JsonObject ?: continue
      // 1. Live 2026 YouTube Videos tab key: `thumbnailBottomOverlayViewModel.badges[]`
      val bottomBadges =
        ovObj["thumbnailBottomOverlayViewModel"]?.jsonObject?.get("badges")?.jsonArray.orEmpty()
      for (b in bottomBadges) {
        val bVm = (b as? JsonObject)?.get("thumbnailBadgeViewModel")?.jsonObject ?: continue
        val txt = bVm["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val style = bVm["badgeStyle"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (isLiveOrUpcomingText(txt) || style.contains("LIVE", ignoreCase = true) || style.contains("UPCOMING", ignoreCase = true)) {
          isLiveOrUpcoming = true
        }
        if (txt.contains(':') && durationText.isBlank()) durationText = txt
        if (badgeA11yLabel == null) {
          badgeA11yLabel =
            bVm["rendererContext"]
              ?.jsonObject
              ?.get("accessibilityContext")
              ?.jsonObject
              ?.get("label")
              ?.jsonPrimitive
              ?.contentOrNull
        }
      }
      // 2. Classic lockup overlay: `thumbnailOverlayBadgeViewModel.thumbnailBadges[]`
      val classicBadges =
        ovObj["thumbnailOverlayBadgeViewModel"]?.jsonObject?.get("thumbnailBadges")?.jsonArray.orEmpty()
      for (b in classicBadges) {
        val bVm = (b as? JsonObject)?.get("thumbnailBadgeViewModel")?.jsonObject ?: continue
        val txt = bVm["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val style = bVm["badgeStyle"]?.jsonPrimitive?.contentOrNull.orEmpty()
        if (isLiveOrUpcomingText(txt) || style.contains("LIVE", ignoreCase = true) || style.contains("UPCOMING", ignoreCase = true)) {
          isLiveOrUpcoming = true
        }
        if (txt.contains(':') && durationText.isBlank()) durationText = txt
      }
      // 3. Legacy time status overlay
      val legacyTxt =
        extractRunsText(ovObj["thumbnailOverlayTimeStatusRenderer"]?.jsonObject?.get("text"))
      if (isLiveOrUpcomingText(legacyTxt)) isLiveOrUpcoming = true
      if (legacyTxt.contains(':') && durationText.isBlank()) durationText = legacyTxt
    }

    val cardA11yLabel =
      lvm["rendererContext"]
        ?.jsonObject
        ?.get("accessibilityContext")
        ?.jsonObject
        ?.get("label")
        ?.jsonPrimitive
        ?.contentOrNull

    if (isLiveOrUpcoming) return null

    val durationSec =
      parseDurationClockSeconds(durationText).takeIf { it > 0 }
        ?: badgeA11yLabel?.let(::parseAccessibilityDurationText)
        ?: cardA11yLabel?.let(::parseAccessibilityDurationText)

    // Locked-in rule: hide all 0-duration / live / upcoming items until finished VOD is >= 61s.
    if (durationSec == null || durationSec < MIN_LONG_FORM_SECONDS) return null

    val rows =
      meta["metadata"]
        ?.jsonObject
        ?.get("contentMetadataViewModel")
        ?.jsonObject
        ?.get("metadataRows")
        ?.jsonArray
        .orEmpty()
    val partTexts =
      rows.flatMap { rowEl ->
        (rowEl as? JsonObject)?.get("metadataParts")?.jsonArray.orEmpty().mapNotNull { partEl ->
          val partObj = partEl as? JsonObject ?: return@mapNotNull null
          partObj["text"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull?.trim()
            ?.takeIf { it.isNotBlank() }
        }
      }

    var published: String? = null
    var viewCount: Long? = null
    for (part in partTexts) {
      val low = part.lowercase(Locale.ENGLISH)
      if (
        low.contains("scheduled") ||
        low.contains("premieres ") ||
        low.contains("watching") ||
        low == "live" ||
        low.startsWith("upcoming")
      ) {
        return null
      }
      if (published == null && looksLikePublishedText(low)) {
        published = part
      }
      if (viewCount == null && low.contains("view")) {
        viewCount = parseCompactCount(part).takeIf { it > 0L }
      }
    }

    val thumb =
      normalizeHttpsUrl(extractBestThumbUrl(thumbVm?.get("image")))
        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"

    return NewPipeChannelVideo(
      id = id,
      title = title,
      thumbnailUrl = thumb,
      durationSec = durationSec,
      uploadDate = published,
      uploadTimestampMs = null,
      viewCount = viewCount,
      isShort = false,
      description = null,
    )
  }

  private fun parsePlaylistRenderer(pr: JsonObject): NewPipeChannelPlaylist? {
    val id = pr["playlistId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val title = extractRunsText(pr["title"])
    if (title.isBlank()) return null
    val countText =
      extractRunsText(pr["videoCountText"])
        .ifBlank { pr["videoCount"]?.jsonPrimitive?.contentOrNull.orEmpty() }
    val count = FIRST_INT_REGEX.find(countText.replace(",", ""))?.groupValues?.getOrNull(1)?.toIntOrNull()
    val thumb = normalizeHttpsUrl(extractBestThumbUrl(pr["thumbnail"]))
    return NewPipeChannelPlaylist(
      id = id,
      title = title,
      thumbnailUrl = thumb,
      streamCount = count?.takeIf { it > 0 },
    )
  }

  private fun parseLockupPlaylist(lvm: JsonObject): NewPipeChannelPlaylist? {
    val contentType = lvm["contentType"]?.jsonPrimitive?.contentOrNull.orEmpty()
    if (!contentType.contains("PLAYLIST", ignoreCase = true) && !contentType.contains("PODCAST", ignoreCase = true)) {
      return null
    }
    val id =
      lvm["contentId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val meta = lvm["metadata"]?.jsonObject?.get("lockupMetadataViewModel")?.jsonObject
    val title = meta?.get("title")?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    if (title.isBlank()) return null
    val thumb =
      normalizeHttpsUrl(
        extractBestThumbUrl(
          lvm["contentImage"]
            ?.jsonObject
            ?.get("collectionThumbnailViewModel")
            ?.jsonObject
            ?.get("primaryThumbnail")
            ?.jsonObject
            ?.get("thumbnailViewModel")
            ?.jsonObject
            ?.get("image"),
        ),
      )
    val overlaysEl =
      lvm["contentImage"]
        ?.jsonObject
        ?.get("collectionThumbnailViewModel")
        ?.jsonObject
        ?.get("primaryThumbnail")
        ?.jsonObject
        ?.get("thumbnailViewModel")
        ?.jsonObject
        ?.get("overlays")
    val count = findLockupOverlayCount(overlaysEl)
    return NewPipeChannelPlaylist(
      id = id,
      title = title,
      thumbnailUrl = thumb,
      streamCount = count?.takeIf { it > 0 },
    )
  }

  private fun extractAccessibilityDurationSeconds(vr: JsonObject): Int? {
    val label =
      vr["lengthText"]
        ?.jsonObject
        ?.get("accessibility")
        ?.jsonObject
        ?.get("accessibilityData")
        ?.jsonObject
        ?.get("label")
        ?.jsonPrimitive
        ?.contentOrNull
        ?: vr["title"]
          ?.jsonObject
          ?.get("accessibility")
          ?.jsonObject
          ?.get("accessibilityData")
          ?.jsonObject
          ?.get("label")
          ?.jsonPrimitive
          ?.contentOrNull
        ?: return null
    return parseAccessibilityDurationText(label)
  }

  private fun parseAccessibilityDurationText(label: String): Int? {
    val lower = label.lowercase(Locale.ENGLISH)
    val d = DAY_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    val h = HOUR_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    val m = MINUTE_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    val s = SECOND_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    val total = d * 86_400 + h * 3600 + m * 60 + s
    return total.takeIf { it > 0 }
  }

  private fun isLiveOrUpcomingText(text: String): Boolean {
    val t = text.trim().lowercase(Locale.ENGLISH)
    if (t.isBlank()) return false
    return t == "live" ||
      t == "upcoming" ||
      t == "premiere" ||
      t.startsWith("premieres") ||
      t.startsWith("scheduled") ||
      t.contains("watching now")
  }

  private fun hasLiveOrUpcomingBadge(badges: JsonElement?): Boolean =
    jsonContainsString(badges, "BADGE_STYLE_TYPE_LIVE_NOW") ||
      jsonContainsString(badges, "BADGE_STYLE_TYPE_UPCOMING")

  private fun jsonContainsString(el: JsonElement?, needle: String): Boolean =
    when (el) {
      is JsonPrimitive -> el.isString && el.content.contains(needle, ignoreCase = true)
      is JsonArray -> el.any { jsonContainsString(it, needle) }
      is JsonObject -> el.values.any { jsonContainsString(it, needle) }
      else -> false
    }

  private fun findLockupOverlayCount(el: JsonElement?): Int? =
    when (el) {
      is JsonPrimitive ->
        if (el.isString) {
          LOCKUP_COUNT_REGEX.find(el.content)?.groupValues?.getOrNull(1)?.replace(",", "")?.toIntOrNull()
        } else null
      is JsonArray -> el.firstNotNullOfOrNull(::findLockupOverlayCount)
      is JsonObject -> el.values.firstNotNullOfOrNull(::findLockupOverlayCount)
      else -> null
    }

  private fun looksLikePublishedText(low: String): Boolean {
    if (low.isBlank() || low.contains("view") || low.contains("watching") || low.contains("subscriber")) {
      return false
    }
    return low.contains("ago") ||
      low.contains("today") ||
      low.contains("yesterday") ||
      low.contains("streamed") ||
      low.contains("premiered") ||
      low.contains("just now") ||
      MONTH_ABBR_REGEX.containsMatchIn(low)
  }

  private fun extractBestThumbUrl(el: JsonElement?): String? {
    val obj = el as? JsonObject ?: return null
    val list = obj["thumbnails"]?.jsonArray ?: obj["sources"]?.jsonArray ?: return null
    return list
      .mapNotNull { it as? JsonObject }
      .maxByOrNull { it["width"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0 }
      ?.get("url")
      ?.jsonPrimitive
      ?.contentOrNull
      ?.takeIf { it.isNotBlank() }
  }

  private fun extractRunsText(el: JsonElement?): String {
    val obj = el as? JsonObject ?: return ""
    obj["simpleText"]?.jsonPrimitive?.contentOrNull?.let { if (it.isNotBlank()) return it.trim() }
    val runs = obj["runs"] as? JsonArray ?: return ""
    return runs
      .joinToString("") { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty() }
      .trim()
  }

  internal fun parseCompactCount(raw: String): Long {
    val clean = raw.lowercase(Locale.ENGLISH).replace(",", "").trim()
    val m = COMPACT_COUNT_REGEX.find(clean) ?: return 0L
    val num = m.groupValues[1].toDoubleOrNull() ?: return 0L
    val mult =
      when (m.groupValues[2]) {
        "k" -> 1_000.0
        "lakh", "lakhs", "lac", "lacs" -> 100_000.0
        "m" -> 1_000_000.0
        "crore", "crores", "cr" -> 10_000_000.0
        "b" -> 1_000_000_000.0
        else -> 1.0
      }
    return (num * mult).toLong()
  }

  internal fun parseDurationClockSeconds(clock: String): Int {
    if (clock.isBlank() || !clock.contains(':')) return 0
    val parts = clock.trim().split(':').mapNotNull { it.trim().toIntOrNull() }
    return when (parts.size) {
      2 -> parts[0] * 60 + parts[1]
      3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
      4 -> parts[0] * 86_400 + parts[1] * 3600 + parts[2] * 60 + parts[3]
      else -> 0
    }
  }

  private fun normalizeHttpsUrl(url: String?): String? {
    val trimmed = url?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
  }
}
