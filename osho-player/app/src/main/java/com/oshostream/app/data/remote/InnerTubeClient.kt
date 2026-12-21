package com.oshostream.app.data.remote

import android.media.MediaCodecList
import android.os.Build
import com.oshostream.app.data.model.ChannelCommunityPost
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.EpisodeHeatmapPoint
import com.oshostream.app.data.model.YouTubeHomeChip
import com.oshostream.app.data.model.YouTubePodcastCategoryChip
import com.oshostream.app.data.model.YouTubePodcastHubResult
import com.oshostream.app.data.model.YouTubePodcastShelf
import java.io.IOException
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

enum class InnerTubeClientProfile(
  val clientName: String,
  val clientNameHeaderId: String,
  val defaultVersion: String,
  val host: String,
  val userAgent: String,
  val deviceMake: String? = null,
  val deviceModel: String? = null,
  val osName: String? = null,
  val osVersion: String? = null,
  val androidSdkVersion: Int? = null,
) {
  WEB(
    clientName = "WEB",
    clientNameHeaderId = "1",
    defaultVersion = InnerTubeSessionManager.DEFAULT_WEB_CLIENT_VERSION,
    host = "https://www.youtube.com",
    userAgent = InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT,
  ),
  WEB_REMIX(
    clientName = "WEB_REMIX",
    clientNameHeaderId = "67",
    defaultVersion = InnerTubeSessionManager.DEFAULT_WEB_REMIX_VERSION,
    host = "https://music.youtube.com",
    userAgent = InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT,
  ),
  ANDROID_VR(
    clientName = "ANDROID_VR",
    clientNameHeaderId = "28",
    defaultVersion = InnerTubeSessionManager.DEFAULT_ANDROID_VR_VERSION,
    host = "https://www.youtube.com",
    userAgent =
      "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; Quest 3 Build/SQ3A.220605.009.A1) gzip",
    deviceMake = "Oculus",
    deviceModel = "Quest 3",
    osName = "Android",
    osVersion = "12L",
    androidSdkVersion = 32,
  ),
  IOS(
    clientName = "IOS",
    clientNameHeaderId = "5",
    defaultVersion = InnerTubeSessionManager.DEFAULT_IOS_VERSION,
    host = "https://www.youtube.com",
    userAgent = "com.google.ios.youtube/20.11.6 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
    deviceMake = "Apple",
    deviceModel = "iPhone16,2",
    osName = "iPhone OS",
    osVersion = "18.3.2",
  ),
  TVHTML5(
    clientName = "TVHTML5",
    clientNameHeaderId = "7",
    defaultVersion = InnerTubeSessionManager.DEFAULT_TVHTML5_VERSION,
    host = "https://www.youtube.com",
    userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version",
  ),
  MWEB(
    clientName = "MWEB",
    clientNameHeaderId = "2",
    defaultVersion = InnerTubeSessionManager.DEFAULT_MWEB_VERSION,
    host = "https://m.youtube.com",
    userAgent =
      "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36",
  ),
  WEB_EMBEDDED_PLAYER(
    clientName = "WEB_EMBEDDED_PLAYER",
    clientNameHeaderId = "56",
    defaultVersion = InnerTubeSessionManager.DEFAULT_WEB_CLIENT_VERSION,
    host = "https://www.youtube.com",
    userAgent = InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT,
  ),
}

data class InnerTubeNextResult(
  val items: List<DiscourseEpisode> = emptyList(),
  val continuationToken: String? = null,
  val heatMarkers: List<EpisodeHeatmapPoint> = emptyList(),
)

data class InnerTubePlayerResult(
  val videoId: String,
  val title: String = "",
  val author: String = "",
  val channelId: String = "",
  val durationMs: Long = 0L,
  val viewCount: Long = 0L,
  val audioTracks: List<AudioTrackOption> = emptyList(),
  val videoTracks: List<VideoTrackOption> = emptyList(),
  val captionBaseUrl: String? = null,
  val storyboardSpec: String = "",
  val clientUsed: String = "",
  val dataSaverAudioTracks: List<AudioTrackOption> = emptyList(),
  val playabilityStatus: String = "",
  val playabilityReason: String = "",
  val hlsManifestUrl: String? = null,
)

data class InnerTubeBrowseFeedResult(
  val episodes: List<DiscourseEpisode> = emptyList(),
  val channels: List<DiscourseSeries> = emptyList(),
  val playlists: List<DiscourseSeries> = emptyList(),
  val communityPosts: List<ChannelCommunityPost> = emptyList(),
  val continuationToken: String? = null,
  val orderedSearchItems: List<InnerTubeSearchItem> = emptyList(),
  val spellCorrection: SearchSpellCorrection? = null,
  val homeChips: List<YouTubeHomeChip> = emptyList(),
)

enum class YouTubeSearchSort(val label: String, val protoValue: Int) {
  RELEVANCE("Relevance", 0),
  RATING("Rating", 1),
  UPLOAD_DATE("Upload date", 2),
  VIEW_COUNT("View count", 3),
}

enum class YouTubeSearchUploadDate(val label: String, val protoValue: Int?) {
  ANY("Anytime", null),
  LAST_HOUR("Last hour", 1),
  TODAY("Today", 2),
  THIS_WEEK("This week", 3),
  THIS_MONTH("This month", 4),
  THIS_YEAR("This year", 5),
}

enum class YouTubeSearchType(val label: String, val protoValue: Int?) {
  ALL("All", null),
  VIDEO("Videos", 1),
  CHANNEL("Channels", 2),
  PLAYLIST("Playlists", 3),
  PODCAST("Podcasts", null),
}

enum class YouTubeSearchDuration(val label: String, val protoValue: Int?) {
  ANY("Any", null),
  UNDER_4_MIN("Under 4 min", 1),
  BETWEEN_4_AND_20_MIN("4–20 min", 3),
  OVER_20_MIN("Over 20 min", 2),
}

data class YouTubeSearchOptions(
  val sort: YouTubeSearchSort = YouTubeSearchSort.RELEVANCE,
  val uploadDate: YouTubeSearchUploadDate = YouTubeSearchUploadDate.ANY,
  val type: YouTubeSearchType = YouTubeSearchType.ALL,
  val duration: YouTubeSearchDuration = YouTubeSearchDuration.ANY,
) {
  val isDefault: Boolean
    get() =
      sort == YouTubeSearchSort.RELEVANCE &&
        uploadDate == YouTubeSearchUploadDate.ANY &&
        type == YouTubeSearchType.ALL &&
        duration == YouTubeSearchDuration.ANY

  val activeFilterCount: Int
    get() =
      (if (sort != YouTubeSearchSort.RELEVANCE) 1 else 0) +
        (if (uploadDate != YouTubeSearchUploadDate.ANY) 1 else 0) +
        (if (duration != YouTubeSearchDuration.ANY) 1 else 0)
}

object InnerTubeSearchParams {
  /** Encodes YouTube `/youtubei/v1/search` `params` proto2 token as URL-safe/standard base64. */
  fun encode(options: YouTubeSearchOptions): String? {
    if (options.type == YouTubeSearchType.PODCAST) return null
    val filterOut = java.io.ByteArrayOutputStream()
    options.uploadDate.protoValue?.let { v ->
      filterOut.write(0x08)
      filterOut.write(v)
    }
    options.type.protoValue?.let { v ->
      filterOut.write(0x10)
      filterOut.write(v)
    }
    options.duration.protoValue?.let { v ->
      filterOut.write(0x18)
      filterOut.write(v)
    }
    val filterBytes = filterOut.toByteArray()
    if (options.sort == YouTubeSearchSort.RELEVANCE && filterBytes.isEmpty()) return null
    val out = java.io.ByteArrayOutputStream()
    if (options.sort != YouTubeSearchSort.RELEVANCE) {
      out.write(0x08)
      out.write(options.sort.protoValue)
    }
    if (filterBytes.isNotEmpty()) {
      out.write(0x12)
      out.write(filterBytes.size)
      out.write(filterBytes)
    }
    return java.util.Base64.getEncoder().encodeToString(out.toByteArray())
  }
}

sealed interface InnerTubeSearchItem {
  val stableKey: String

  data class Video(val episode: DiscourseEpisode) : InnerTubeSearchItem {
    override val stableKey: String get() = episode.slug
  }

  data class Channel(val series: DiscourseSeries) : InnerTubeSearchItem {
    override val stableKey: String get() = series.slug
  }

  data class Playlist(val series: DiscourseSeries) : InnerTubeSearchItem {
    override val stableKey: String get() = series.slug
  }
}

data class SearchSpellCorrection(
  val correctedQuery: String? = null,
  val originalQuery: String? = null,
  val didYouMeanQuery: String? = null,
)

data class InnerTubeChannelBrowseResult(
  val ucId: String = "",
  val title: String = "",
  val description: String = "",
  val avatarUrl: String? = null,
  val subscriberCount: Long = -1L,
  val totalVideoCount: Int = 0,
  val tabParamsByLabel: Map<String, Pair<String, String?>> = emptyMap(),
  val feed: InnerTubeBrowseFeedResult = InnerTubeBrowseFeedResult(),
)

data class InnerTubePlaylistBrowseResult(
  val playlistId: String = "",
  val title: String = "",
  val description: String = "",
  val ownerName: String = "",
  val ownerHandle: String? = null,
  val imageUrl: String? = null,
  val totalCount: Int = 0,
  val episodes: List<DiscourseEpisode> = emptyList(),
  val continuationToken: String? = null,
)

enum class InnerTubeSearchFilter(val params: String?) {
  ALL(null),
  VIDEOS("EgIQAQ=="),
  LONG_VIDEOS("EgIYAg=="),
  CHANNELS("EgIQAg=="),
  PLAYLISTS("EgIQAw=="),
  PODCASTS_YTM(null),
}

/**
 * Direct multi-client InnerTube engine supporting:
 * - YouTube Music Podcasts (`FEmusic_podcasts` via `WEB_REMIX`)
 * - Watch-Next & Radio Mixes (`RDAMVM...`) with infinite continuations (`/youtubei/v1/next`)
 * - `macroMarkersListEntity` / `heatMarkerRenderer` extraction
 * - Direct `/youtubei/v1/player` multi-client fallback (`ANDROID_VR`, `IOS`, `TVHTML5`, `WEB`,
 *   `MWEB`)
 *     + `playerStoryboardSpecRenderer` & `captions` URL extraction
 * - Channel Community Posts & Featured Channels (`/browse`)
 * - Personalized feeds (`FEwhat_to_watch`, `FEsubscriptions`, `FEhistory`, `WL`)
 * - Opt-in playback telemetry (`/api/stats/playback`, `/api/stats/watchtime`) & mutations
 *   (`/feedback`, `like`, `subscribe`, `edit_playlist`)
 */
class InnerTubeClient(
  private val httpClient: OkHttpClient,
  private val sessionManager: InnerTubeSessionManager,
  private val criticalHttpClient: OkHttpClient = httpClient,
  internal val cipherEngine: YouTubeCipherEngine = YouTubeCipherEngine(httpClient),
  private val supportsHardwareVp9: () -> Boolean = ::detectHardwareVp9Support,
) {
  private data class WatchTimeSessionState(
    val cpn: String,
    val lastSec: Long,
    val updatedAtMs: Long,
  )

  private val jsonCodec = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
  }
  private val lastPlayerFailureReasonByVideoId = ConcurrentHashMap<String, String>()
  private val lastPlayerWinnerByVideoId = ConcurrentHashMap<String, String>()
  private val watchNextCache = ConcurrentHashMap<String, Pair<InnerTubeNextResult, Long>>()
  private val inFlightWatchNext = ConcurrentHashMap<String, CompletableDeferred<InnerTubeNextResult>>()
  private val clientFailureCounts = ConcurrentHashMap<String, Int>()
  private val clientCooldownUntilMs = ConcurrentHashMap<String, Long>()
  private val watchTimeSessionByVideoId = ConcurrentHashMap<String, WatchTimeSessionState>()

  fun getLastPlayerFailureReason(videoId: String): String? =
    lastPlayerFailureReasonByVideoId[videoId]?.takeIf { it.isNotBlank() }

  fun getLastPlayerWinner(videoId: String): String? =
    lastPlayerWinnerByVideoId[videoId]?.takeIf { it.isNotBlank() }

  internal fun isClientInCooldown(
    profile: InnerTubeClientProfile,
    useAuth: Boolean,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    val until = clientCooldownUntilMs[clientHealthKey(profile, useAuth)] ?: return false
    return nowMs < until
  }

  internal fun resetClientHealthForTesting() {
    clientFailureCounts.clear()
    clientCooldownUntilMs.clear()
  }

  private fun clientHealthKey(profile: InnerTubeClientProfile, useAuth: Boolean): String =
    "${profile.clientName}|$useAuth"

  private fun recordClientSuccess(profile: InnerTubeClientProfile, useAuth: Boolean) {
    val key = clientHealthKey(profile, useAuth)
    clientFailureCounts.remove(key)
    clientCooldownUntilMs.remove(key)
  }

  internal fun recordClientFailure(
    profile: InnerTubeClientProfile,
    useAuth: Boolean,
    severe: Boolean,
  ) {
    val key = clientHealthKey(profile, useAuth)
    val count = (clientFailureCounts[key] ?: 0) + 1
    clientFailureCounts[key] = count
    if (severe && count >= 2) {
      clientCooldownUntilMs[key] = System.currentTimeMillis() + CLIENT_COOLDOWN_MS
    }
  }

  // -------------------------------------------------------------------------
  // 1. YouTube Music Podcasts (`FEmusic_podcasts`)
  // -------------------------------------------------------------------------

  suspend fun fetchPodcastsHub(
    browseId: String = "FEmusic_podcasts",
    params: String? = null,
    continuation: String? = null,
  ): YouTubePodcastHubResult =
    withContext(Dispatchers.IO) {
      val root =
        executeInnerTubePost(
          profile = InnerTubeClientProfile.WEB_REMIX,
          endpoint = "browse",
          useAuthCookies = false,
        ) {
          if (!continuation.isNullOrBlank()) {
            put("continuation", continuation)
          } else {
            put("browseId", browseId)
            if (!params.isNullOrBlank()) put("params", params)
          }
        } ?: return@withContext YouTubePodcastHubResult()
      parsePodcastsHubJson(root)
    }

  // -------------------------------------------------------------------------
  // 2. Watch Next & Radio Mixes (`/youtubei/v1/next`) + Heat Markers
  // -------------------------------------------------------------------------

  suspend fun fetchRelatedVideosForSeed(
    videoId: String,
    maxItems: Int = 12,
    useAuthCookies: Boolean = false,
  ): List<DiscourseEpisode> {
    val cleanVid = videoId.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":").trim()
    if (cleanVid.length < 6) return emptyList()
    return fetchWatchNext(videoId = cleanVid, useAuthCookies = useAuthCookies)
      .items
      .filter { ep -> ep.slug.removePrefix("ytv:") != cleanVid }
      .take(maxItems)
  }

  suspend fun fetchWatchNext(
    videoId: String,
    playlistId: String? = null,
    continuation: String? = null,
    useMusicRemix: Boolean = false,
    useAuthCookies: Boolean = false,
    forceRefresh: Boolean = false,
  ): InnerTubeNextResult =
    withContext(Dispatchers.IO) {
      val cacheKey =
        "$videoId|${playlistId.orEmpty()}|${continuation.orEmpty()}|$useMusicRemix|$useAuthCookies"
      val now = System.currentTimeMillis()
      // Share a single `/next` HTTP round-trip across Up Next, Related Graph, and Heatmap/Chapters
      // when continuation is empty (initial page for a video).
      if (continuation.isNullOrBlank() && !forceRefresh) {
        watchNextCache[cacheKey]?.let { (cached, ts) ->
          if (now - ts < WATCH_NEXT_CACHE_TTL_MS) {
            return@withContext cached
          }
        }
        inFlightWatchNext[cacheKey]?.let { existing ->
          return@withContext existing.await()
        }
        val created = CompletableDeferred<InnerTubeNextResult>()
        val raced = inFlightWatchNext.putIfAbsent(cacheKey, created)
        if (raced != null) return@withContext raced.await()
        try {
          val fetched =
            fetchWatchNextUncached(
              videoId = videoId,
              playlistId = playlistId,
              continuation = continuation,
              useMusicRemix = useMusicRemix,
              useAuthCookies = useAuthCookies,
            )
          if (fetched.items.isNotEmpty() || fetched.heatMarkers.isNotEmpty()) {
            if (watchNextCache.size > 64) watchNextCache.clear()
            watchNextCache[cacheKey] = fetched to System.currentTimeMillis()
          }
          created.complete(fetched)
          return@withContext fetched
        } catch (t: Throwable) {
          created.completeExceptionally(t)
          throw t
        } finally {
          inFlightWatchNext.remove(cacheKey, created)
        }
      }
      fetchWatchNextUncached(
        videoId = videoId,
        playlistId = playlistId,
        continuation = continuation,
        useMusicRemix = useMusicRemix,
        useAuthCookies = useAuthCookies,
      )
    }

  private suspend fun fetchWatchNextUncached(
    videoId: String,
    playlistId: String?,
    continuation: String?,
    useMusicRemix: Boolean,
    useAuthCookies: Boolean,
  ): InnerTubeNextResult {
    val primaryProfile =
      if (useMusicRemix) InnerTubeClientProfile.WEB_REMIX else InnerTubeClientProfile.WEB
    suspend fun runAttempt(
      profile: InnerTubeClientProfile,
      withAuth: Boolean,
    ): InnerTubeNextResult? {
      val root =
        executeInnerTubePost(profile = profile, endpoint = "next", useAuthCookies = withAuth) {
          if (!continuation.isNullOrBlank()) {
            put("continuation", continuation)
          } else {
            put("videoId", videoId)
            if (!playlistId.isNullOrBlank()) put("playlistId", playlistId)
          }
        } ?: return null
      return parseWatchNextJson(root, seedVideoId = videoId)
    }

    val first = runAttempt(primaryProfile, useAuthCookies)
    if (first != null && (first.items.isNotEmpty() || first.heatMarkers.isNotEmpty())) {
      return first
    }
    if (useAuthCookies && continuation.isNullOrBlank()) {
      val anonFallback = runAttempt(primaryProfile, false)
      if (anonFallback != null && anonFallback.items.isNotEmpty()) return anonFallback
    }
    if (continuation.isNullOrBlank()) {
      val mwebFallback = runAttempt(InnerTubeClientProfile.MWEB, false)
      if (mwebFallback != null && mwebFallback.items.isNotEmpty()) return mwebFallback
    }
    return first ?: InnerTubeNextResult()
  }

  // -------------------------------------------------------------------------
  // 3. Direct Multi-Client `/youtubei/v1/player` + Storyboards
  // -------------------------------------------------------------------------

  suspend fun fetchPlayerWithFallback(
    videoId: String,
    useAuthCookies: Boolean = false,
    useCriticalClient: Boolean = false,
    allowBlockingPoToken: Boolean = true,
    allowBlockingSts: Boolean = true,
    fastNativeOnly: Boolean = false,
    requestTag: String? = null,
  ): InnerTubePlayerResult? =
    withContext(Dispatchers.IO) {
      val baseVisitorData =
        if (allowBlockingPoToken) sessionManager.getOrFetchVisitorData()
        else sessionManager.getCachedVisitorData()
      val cachedPoToken = sessionManager.getCachedPoToken(videoId)
      if (cachedPoToken.isNullOrBlank()) {
        sessionManager.warmPoTokenInBackground(videoId)
      }
      val activeClient = if (useCriticalClient) criticalHttpClient else httpClient

      // Expanded multi-client ladder covering native un-ciphered clients, TVHTML5,
      // embedded player, and web clients (with anonymous fallback if linked cookies are stale).
    val ladder: List<Pair<InnerTubeClientProfile, Boolean>> =
      if (fastNativeOnly) {
        listOf(
          InnerTubeClientProfile.ANDROID_VR to false,
          InnerTubeClientProfile.IOS to false,
        )
      } else if (useAuthCookies && sessionManager.isAccountLinked()) {
        listOf(
          InnerTubeClientProfile.WEB to true,
          InnerTubeClientProfile.TVHTML5 to true,
          InnerTubeClientProfile.ANDROID_VR to false,
          InnerTubeClientProfile.IOS to false,
          InnerTubeClientProfile.TVHTML5 to false,
          InnerTubeClientProfile.WEB_EMBEDDED_PLAYER to false,
          InnerTubeClientProfile.MWEB to true,
        )
      } else if (!cachedPoToken.isNullOrBlank()) {
        listOf(
          InnerTubeClientProfile.WEB to false,
          InnerTubeClientProfile.TVHTML5 to false,
          InnerTubeClientProfile.WEB_EMBEDDED_PLAYER to false,
          InnerTubeClientProfile.ANDROID_VR to false,
          InnerTubeClientProfile.IOS to false,
          InnerTubeClientProfile.MWEB to false,
        )
      } else {
        listOf(
          InnerTubeClientProfile.ANDROID_VR to false,
          InnerTubeClientProfile.IOS to false,
          InnerTubeClientProfile.TVHTML5 to false,
          InnerTubeClientProfile.WEB_EMBEDDED_PLAYER to false,
          InnerTubeClientProfile.MWEB to false,
          InnerTubeClientProfile.WEB to false,
        )
      }

      var partialVideoOnly: InnerTubePlayerResult? = null
      var lastFailureReason: String? = null
      var sawSessionOrBotBlock = false
      var cachedStsForHtml5: Int? = null

      suspend fun tryAttempt(
        profile: InnerTubeClientProfile,
        allowAuthForClient: Boolean,
        visitorForAttempt: String?,
        allowPoToken: Boolean,
      ): InnerTubePlayerResult? {
        val isHtml5Client =
          profile == InnerTubeClientProfile.WEB ||
            profile == InnerTubeClientProfile.MWEB ||
            profile == InnerTubeClientProfile.TVHTML5 ||
            profile == InnerTubeClientProfile.WEB_EMBEDDED_PLAYER
        val effectivePoToken =
          if (allowPoToken && isHtml5Client) {
            if (allowBlockingPoToken)
              cachedPoToken ?: sessionManager.getOrMintPoToken(videoId, allowPoTokenMint = true)
            else cachedPoToken
          } else if (allowPoToken && profile == InnerTubeClientProfile.IOS) {
            cachedPoToken
          } else {
            null
          }
        val activeSts =
          if (isHtml5Client) {
            cachedStsForHtml5
              ?: (if (allowBlockingSts) cipherEngine.getSignatureTimestamp()
                 else cipherEngine.getCachedOrDefaultSignatureTimestamp())
                .also { cachedStsForHtml5 = it }
          } else {
            YouTubeCipherEngine.DEFAULT_SIGNATURE_TIMESTAMP
          }
        var httpStatusFailure: Int? = null
        val root =
          executeInnerTubePost(
            profile = profile,
            endpoint = "player",
            useAuthCookies = allowAuthForClient,
            explicitVisitorData = visitorForAttempt,
            includeVisitorData = true,
            clientOverride = activeClient,
            requestTag = requestTag,
            onHttpError = { code -> httpStatusFailure = code },
          ) {
            put("videoId", videoId)
            put("contentCheckOk", true)
            put("racyCheckOk", true)
            if (profile == InnerTubeClientProfile.WEB_EMBEDDED_PLAYER) {
              putJsonObject("thirdParty") { put("embedUrl", "https://www.youtube.com/") }
            }
            if (!effectivePoToken.isNullOrBlank()) {
              putJsonObject("serviceIntegrityDimensions") { put("poToken", effectivePoToken) }
            }
            if (isHtml5Client) {
              putJsonObject("playbackContext") {
                putJsonObject("contentPlaybackContext") {
                  put("html5Preference", "HTML5_PREF_WANTS")
                  put("signatureTimestamp", activeSts)
                }
              }
            }
          }
        if (root == null) {
          if (httpStatusFailure != null) {
            val severe = httpStatusFailure == 403 || httpStatusFailure == 429
            if (severe) sawSessionOrBotBlock = true
            recordClientFailure(profile, allowAuthForClient, severe = severe)
            lastFailureReason = "${profile.clientName} HTTP $httpStatusFailure"
          }
          return null
        }

        val (playStatus, playReason) = extractPlayabilityStatusAndReason(root)
        if (playStatus.isNotBlank() && playStatus != "OK") {
          val msg = playReason.ifBlank { playStatus }
          lastFailureReason = "$playStatus: $msg"
          val isBotCheck =
            playStatus == "LOGIN_REQUIRED" ||
              msg.contains("bot", ignoreCase = true) ||
              msg.contains("Sign in", ignoreCase = true)
          if (isBotCheck) {
            sawSessionOrBotBlock = true
            recordClientFailure(profile, allowAuthForClient, severe = true)
          }
        }
        val parsed =
          parsePlayerJson(root, fallbackVideoId = videoId, clientName = profile.clientName)
        if (parsed == null) {
          recordClientFailure(profile, allowAuthForClient, severe = false)
          return null
        }
        if (parsed.audioTracks.isNotEmpty()) {
          recordClientSuccess(profile, allowAuthForClient)
          return parsed
        }
        if (parsed.videoTracks.isNotEmpty() && partialVideoOnly == null) {
          partialVideoOnly = parsed
        }
        return null
      }

      val nowMs = System.currentTimeMillis()
      val (healthyLadder, cooledDownLadder) =
        ladder.partition { (profile, allowAuth) -> !isClientInCooldown(profile, allowAuth, nowMs) }
      for ((profile, allowAuth) in healthyLadder + cooledDownLadder) {
        val res =
          tryAttempt(
            profile = profile,
            allowAuthForClient = allowAuth,
            visitorForAttempt = baseVisitorData,
            allowPoToken = true,
          )
        if (res != null && res.audioTracks.isNotEmpty()) {
          lastPlayerFailureReasonByVideoId.remove(videoId)
          lastPlayerWinnerByVideoId[videoId] = profile.clientName
          return@withContext res
        }
      }

      // If YouTube flagged the guest visitorData / PoToken, rotate session once and retry
      // clean unauthenticated ANDROID_VR and TVHTML5 before giving up.
      if (sawSessionOrBotBlock && !fastNativeOnly) {
        sessionManager.invalidateGuestSession()
        val freshVisitor = sessionManager.getOrFetchVisitorData(forceRefresh = true)
        for (profile in listOf(InnerTubeClientProfile.ANDROID_VR, InnerTubeClientProfile.TVHTML5)) {
          val res =
            tryAttempt(
              profile = profile,
              allowAuthForClient = false,
              visitorForAttempt = freshVisitor,
              allowPoToken = false,
            )
          if (res != null && res.audioTracks.isNotEmpty()) {
            lastPlayerFailureReasonByVideoId.remove(videoId)
            lastPlayerWinnerByVideoId[videoId] = "${profile.clientName}_retry"
            return@withContext res
          }
        }
      }

      if (!lastFailureReason.isNullOrBlank()) {
        lastPlayerFailureReasonByVideoId[videoId] = lastFailureReason!!
      }
      partialVideoOnly
    }

  /**
   * Lightweight `/player` metadata call extracting only storyboard sprite sheets & caption URLs
   * without returning unverified media streams into ExoPlayer caches.
   */
  suspend fun fetchPlayerStoryboardAndCaptions(videoId: String): InnerTubePlayerResult? =
    withContext(Dispatchers.IO) {
      val root =
        executeInnerTubePost(
          profile = InnerTubeClientProfile.ANDROID_VR,
          endpoint = "player",
          useAuthCookies = false,
          explicitVisitorData = null,
        ) {
          put("videoId", videoId)
          put("contentCheckOk", true)
          put("racyCheckOk", true)
        } ?: return@withContext null
      val parsed =
        parsePlayerJson(
          root,
          fallbackVideoId = videoId,
          clientName = InnerTubeClientProfile.ANDROID_VR.clientName,
        ) ?: return@withContext null
      parsed.copy(audioTracks = emptyList(), videoTracks = emptyList())
    }

  // -------------------------------------------------------------------------
  // 4. Personalized Browse & Channel Community / Featured Tabs (`/browse`)
  // -------------------------------------------------------------------------

  suspend fun fetchBrowseFeed(
    browseId: String,
    params: String? = null,
    continuation: String? = null,
    profile: InnerTubeClientProfile = InnerTubeClientProfile.WEB,
    useAuthCookies: Boolean = false,
  ): InnerTubeBrowseFeedResult =
    withContext(Dispatchers.IO) {
      val root =
        executeInnerTubePost(
          profile = profile,
          endpoint = "browse",
          useAuthCookies = useAuthCookies,
        ) {
          if (!continuation.isNullOrBlank()) {
            put("continuation", continuation)
          } else {
            put("browseId", browseId)
            if (!params.isNullOrBlank()) put("params", params)
          }
        } ?: return@withContext InnerTubeBrowseFeedResult()
      parseBrowseFeedJson(root)
    }

  /**
   * Direct `/youtubei/v1/search` across standard YouTube (`WEB`) or YouTube Music (`WEB_REMIX`),
   * returning structured episodes, channels, playlists, and continuation tokens.
   */
  suspend fun searchDirect(
    query: String,
    filter: InnerTubeSearchFilter = InnerTubeSearchFilter.ALL,
    continuation: String? = null,
    useAuthCookies: Boolean = false,
    allowShortVideos: Boolean = false,
  ): InnerTubeBrowseFeedResult =
    searchDirectInternal(
      query = query,
      params = filter.params,
      profile =
        if (filter == InnerTubeSearchFilter.PODCASTS_YTM) {
          InnerTubeClientProfile.WEB_REMIX
        } else {
          InnerTubeClientProfile.WEB
        },
      continuation = continuation,
      useAuthCookies = useAuthCookies,
      allowShortVideos = allowShortVideos,
    )

  /**
   * Rich `/youtubei/v1/search` using structured sort/type/duration/upload-date options and
   * optional pagination continuation token, preserving native YouTube ordering and short clips.
   */
  suspend fun searchDirect(
    query: String,
    options: YouTubeSearchOptions,
    continuation: String? = null,
    useAuthCookies: Boolean = false,
    allowShortVideos: Boolean = true,
  ): InnerTubeBrowseFeedResult =
    searchDirectInternal(
      query = query,
      params = InnerTubeSearchParams.encode(options),
      profile =
        if (options.type == YouTubeSearchType.PODCAST) {
          InnerTubeClientProfile.WEB_REMIX
        } else {
          InnerTubeClientProfile.WEB
        },
      continuation = continuation,
      useAuthCookies = useAuthCookies,
      allowShortVideos = allowShortVideos,
    )

  private suspend fun searchDirectInternal(
    query: String,
    params: String?,
    profile: InnerTubeClientProfile,
    continuation: String?,
    useAuthCookies: Boolean,
    allowShortVideos: Boolean,
  ): InnerTubeBrowseFeedResult =
    withContext(Dispatchers.IO) {
      val root =
        executeInnerTubePost(
          profile = profile,
          endpoint = "search",
          useAuthCookies = useAuthCookies,
        ) {
          if (!continuation.isNullOrBlank()) {
            put("continuation", continuation)
          } else {
            put("query", query)
            params?.let { put("params", it) }
          }
        } ?: return@withContext InnerTubeBrowseFeedResult()
      parseSearchOrBrowseRoot(root, allowShortVideos = allowShortVideos)
    }

  /**
   * Resolves a vanity handle/URL (`https://www.youtube.com/@DwarkeshPatel`) directly to `UC...`
   * browseId.
   */
  suspend fun resolveChannelUrlToBrowseId(channelUrl: String): String? =
    withContext(Dispatchers.IO) {
      val root =
        executeInnerTubePost(
          profile = InnerTubeClientProfile.WEB,
          endpoint = "navigation/resolve_url",
          useAuthCookies = false,
        ) {
          put("url", channelUrl)
        } ?: return@withContext null
      root["endpoint"]
        ?.jsonObject
        ?.get("browseEndpoint")
        ?.jsonObject
        ?.get("browseId")
        ?.jsonPrimitive
        ?.contentOrNull
        ?.takeIf { it.startsWith("UC") }
    }

  /**
   * Fetches a channel `/browse` page directly (metadata header, tabs map, + initial
   * videos/podcasts/playlists).
   */
  suspend fun fetchChannelBrowse(
    ucId: String,
    params: String? = null,
    continuation: String? = null,
    useAuthCookies: Boolean = false,
  ): InnerTubeChannelBrowseResult =
    withContext(Dispatchers.IO) {
      val root =
        executeInnerTubePost(
          profile = InnerTubeClientProfile.WEB,
          endpoint = "browse",
          useAuthCookies = useAuthCookies,
        ) {
          if (!continuation.isNullOrBlank()) {
            put("continuation", continuation)
          } else {
            put("browseId", ucId)
            if (!params.isNullOrBlank()) put("params", params)
          }
        } ?: return@withContext InnerTubeChannelBrowseResult(ucId = ucId)
      parseChannelBrowseJson(root, fallbackUcId = ucId)
    }

  /**
   * Fetches a standard YouTube playlist (`PL...` / `VLPL...`) directly via `/youtubei/v1/browse`.
   */
  suspend fun fetchPlaylistBrowse(
    playlistId: String,
    continuation: String? = null,
    useAuthCookies: Boolean = false,
  ): InnerTubePlaylistBrowseResult =
    withContext(Dispatchers.IO) {
      val cleanId = playlistId.removePrefix("VL").removePrefix("ytp:")
      val root =
        executeInnerTubePost(
          profile = InnerTubeClientProfile.WEB,
          endpoint = "browse",
          useAuthCookies = useAuthCookies,
        ) {
          if (!continuation.isNullOrBlank()) {
            put("continuation", continuation)
          } else {
            put("browseId", if (cleanId.startsWith("MPSP")) cleanId else "VL$cleanId")
          }
        } ?: return@withContext InnerTubePlaylistBrowseResult(playlistId = cleanId)
      parsePlaylistBrowseJson(root, cleanId)
    }

  // -------------------------------------------------------------------------
  // 5. Tier 4 Opt-In Telemetry & Write Mutations
  // -------------------------------------------------------------------------

  suspend fun sendFeedback(feedbackTokens: List<String>, useAuthCookies: Boolean): Boolean =
    withContext(Dispatchers.IO) {
      val cleanTokens = feedbackTokens.filter { it.isNotBlank() }.distinct()
      if (cleanTokens.isEmpty()) return@withContext false
      val root =
        executeInnerTubePost(
          profile = InnerTubeClientProfile.WEB,
          endpoint = "feedback",
          useAuthCookies = useAuthCookies,
        ) {
          put("feedbackTokens", buildJsonArray { cleanTokens.forEach { add(JsonPrimitive(it)) } })
          put("isFeedbackTokenUnencrypted", false)
          put("shouldMerge", false)
        }
      root != null
    }

  suspend fun sendLikeAction(
    videoId: String,
    endpointAction: String, // "like/like" | "like/dislike" | "like/removelike"
  ): Boolean =
    withContext(Dispatchers.IO) {
      if (!sessionManager.isAccountLinked() || !sessionManager.isWriteSyncEnabled())
        return@withContext false
      val cleanAction = endpointAction.trimStart('/')
      val root =
        executeInnerTubePost(
          profile = InnerTubeClientProfile.WEB,
          endpoint = cleanAction,
          useAuthCookies = true,
        ) {
          putJsonObject("target") { put("videoId", videoId) }
        }
      root != null
    }

  suspend fun sendSubscriptionAction(channelId: String, subscribe: Boolean): Boolean =
    withContext(Dispatchers.IO) {
      if (!sessionManager.isAccountLinked() || !sessionManager.isWriteSyncEnabled())
        return@withContext false
      if (!channelId.startsWith("UC")) return@withContext false
      val ep = if (subscribe) "subscription/subscribe" else "subscription/unsubscribe"
      val root =
        executeInnerTubePost(
          profile = InnerTubeClientProfile.WEB,
          endpoint = ep,
          useAuthCookies = true,
        ) {
          put("channelIds", buildJsonArray { add(JsonPrimitive(channelId)) })
        }
      root != null
    }

  suspend fun editYouTubePlaylist(
    playlistId: String,
    addVideoId: String? = null,
    removeSetVideoId: String? = null,
  ): Boolean =
    withContext(Dispatchers.IO) {
      if (!sessionManager.isAccountLinked() || !sessionManager.isWriteSyncEnabled())
        return@withContext false
      val cleanPl = playlistId.removePrefix("ytp:").trim()
      if (cleanPl.isBlank()) return@withContext false
      val root =
        executeInnerTubePost(
          profile = InnerTubeClientProfile.WEB,
          endpoint = "browse/edit_playlist",
          useAuthCookies = true,
        ) {
          put("playlistId", cleanPl)
          put(
            "actions",
            buildJsonArray {
              if (!addVideoId.isNullOrBlank()) {
                add(
                  buildJsonObject {
                    put("action", "ACTION_ADD_VIDEO")
                    put("addedVideoId", addVideoId)
                  }
                )
              } else if (!removeSetVideoId.isNullOrBlank()) {
                add(
                  buildJsonObject {
                    put("action", "ACTION_REMOVE_VIDEO")
                    put("setVideoId", removeSetVideoId)
                  }
                )
              }
            },
          )
        }
      root != null
    }

  suspend fun pingWatchTimeStats(
    videoId: String,
    positionSec: Long,
    durationSec: Long,
    isInitialPlayback: Boolean,
    isPlaying: Boolean = true,
  ): Boolean =
    withContext(Dispatchers.IO) {
      if (!sessionManager.isAccountLinked() || !sessionManager.isWriteSyncEnabled())
        return@withContext false
      val cookie = sessionManager.getCookieHeaderSync() ?: return@withContext false
      val clampedPos = positionSec.coerceAtLeast(0L)
      val clampedDur = durationSec.coerceAtLeast(1L)
      val now = System.currentTimeMillis()
      val prevSession = watchTimeSessionByVideoId[videoId]
      val cpn: String
      val stSec: Long
      if (isInitialPlayback || prevSession == null || now - prevSession.updatedAtMs > 600_000L) {
        cpn = UUID.randomUUID().toString().replace("-", "").take(16)
        stSec = clampedPos
      } else {
        cpn = prevSession.cpn
        stSec = prevSession.lastSec.coerceIn(0L, clampedPos)
      }
      if (watchTimeSessionByVideoId.size >= 64 && !watchTimeSessionByVideoId.containsKey(videoId)) {
        watchTimeSessionByVideoId.clear()
      }
      watchTimeSessionByVideoId[videoId] = WatchTimeSessionState(cpn, clampedPos, now)
      val path = if (isInitialPlayback) "playback" else "watchtime"
      val q = buildString {
        append("https://www.youtube.com/api/stats/$path")
        append("?ns=yt&el=detailpage&cpn=").append(URLEncoder.encode(cpn, "UTF-8"))
        append("&docid=").append(URLEncoder.encode(videoId, "UTF-8"))
        append("&len=").append(clampedDur)
        append("&cmt=").append(clampedPos)
        if (!isInitialPlayback) {
          append("&st=").append(stSec)
          append("&et=").append(clampedPos)
        }
        append("&state=").append(if (isPlaying) "playing" else "paused")
      }
      runCatching {
          val reqBuilder =
            Request.Builder()
              .url(q)
              .header("User-Agent", InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT)
              .header("Referer", "https://www.youtube.com/watch?v=$videoId")
              .header("Cookie", cookie)
          sessionManager.getCachedVisitorData()?.let { reqBuilder.header("X-Goog-Visitor-Id", it) }
          httpClient.newCall(reqBuilder.build()).execute().use { resp -> resp.isSuccessful }
        }
        .getOrDefault(false)
    }

  // -------------------------------------------------------------------------
  // Core HTTP Execution
  // -------------------------------------------------------------------------

  private suspend fun executeInnerTubePost(
    profile: InnerTubeClientProfile,
    endpoint: String,
    useAuthCookies: Boolean,
    explicitVisitorData: String? = null,
    includeVisitorData: Boolean = true,
    clientOverride: OkHttpClient = httpClient,
    requestTag: String? = null,
    onHttpError: ((Int) -> Unit)? = null,
    buildBody: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
  ): JsonObject? {
    val visitor =
      if (includeVisitorData) {
        explicitVisitorData ?: sessionManager.getOrFetchVisitorData()
      } else {
        null
      }
    val version = sessionManager.getClientVersion(profile.clientName, profile.defaultVersion)
    val bodyJson =
      buildJsonObject {
          putJsonObject("context") {
            putJsonObject("client") {
              put("clientName", profile.clientName)
              put("clientVersion", version)
              put("hl", "en")
              put("gl", "US")
              if (!visitor.isNullOrBlank()) put("visitorData", visitor)
              profile.deviceMake?.let { put("deviceMake", it) }
              profile.deviceModel?.let { put("deviceModel", it) }
              profile.osName?.let { put("osName", it) }
              profile.osVersion?.let { put("osVersion", it) }
              profile.androidSdkVersion?.let { put("androidSdkVersion", it) }
            }
          }
          buildBody()
        }
        .toString()

    val url = "${profile.host}/youtubei/v1/$endpoint?prettyPrint=false"
    val reqBuilder =
      Request.Builder()
        .url(url)
        .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .header("User-Agent", profile.userAgent)
        .header("Origin", profile.host)
        .header("Referer", "${profile.host}/")
        .header("X-YouTube-Client-Name", profile.clientNameHeaderId)
        .header("X-YouTube-Client-Version", version)
    if (!requestTag.isNullOrBlank()) {
      reqBuilder.tag(requestTag)
    }

    if (!visitor.isNullOrBlank()) {
      reqBuilder.header("X-Goog-Visitor-Id", visitor)
    }
    sessionManager
      .buildAuthHeaders(origin = profile.host, useAuthCookies = useAuthCookies)
      .forEach { (k, v) -> reqBuilder.header(k, v) }

    val req = reqBuilder.build()
    for (attempt in 0..1) {
      try {
        clientOverride.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            onHttpError?.invoke(resp.code)
            return null
          }
          val raw = resp.body?.string().orEmpty()
          if (raw.isBlank()) return null
          return jsonCodec.parseToJsonElement(raw) as? JsonObject
        }
      } catch (_: IOException) {
        if (attempt == 1) return null
      } catch (_: Throwable) {
        return null
      }
    }
    return null
  }

  // -------------------------------------------------------------------------
  // Pure JSON Parsers (Unit-Testable Without Network)
  // -------------------------------------------------------------------------

  companion object {
    private const val CLIENT_COOLDOWN_MS = 5L * 60_000L
    private const val WATCH_NEXT_CACHE_TTL_MS = 10L * 60_000L
    private val CODECS_REGEX = Regex("""codecs="([^"]+)"""")

    @Volatile private var cachedHwVp9Support: Boolean? = null

    private fun detectHardwareVp9Support(): Boolean {
      cachedHwVp9Support?.let {
        return it
      }
      val supported =
        runCatching {
            val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            val vp9Decoders =
              codecs.filter { info ->
                !info.isEncoder &&
                  info.supportedTypes.any { it.equals("video/x-vnd.on2.vp9", ignoreCase = true) }
              }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              vp9Decoders.any {
                !it.isSoftwareOnly || it.name.contains("goldfish", ignoreCase = true)
              }
            } else {
              vp9Decoders.any {
                !it.name.startsWith("OMX.google.", ignoreCase = true) &&
                  !it.name.startsWith("c2.android.", ignoreCase = true)
              }
            }
          }
          .getOrDefault(true)
      cachedHwVp9Support = supported
      return supported
    }

    private val EXCLUDED_YTM_SHELVES =
      setOf(
        "cricket",
        "indian premier league",
        "india national cricket team",
        "bollywood",
        "soap operas",
        "animated films",
        "late-night talk shows",
        "illustrations",
        "sports",
        "gaming",
        "tv & film",
      )
  }

  internal fun parsePodcastsHubJson(root: JsonObject): YouTubePodcastHubResult {
    val shows = mutableListOf<DiscourseSeries>()
    val episodes = mutableListOf<DiscourseEpisode>()
    val categories = mutableListOf<YouTubePodcastCategoryChip>()
    val seenShows = HashSet<String>()
    val seenEps = HashSet<String>()
    val seenCats = HashSet<String>()
    data class MutableShelf(
      val title: String,
      var params: String = "",
      var browseId: String = "FEmusic_podcasts",
      val episodes: MutableList<DiscourseEpisode> = mutableListOf(),
      val shows: MutableList<DiscourseSeries> = mutableListOf(),
      val seenEpSlugs: HashSet<String> = HashSet(),
      val seenShowSlugs: HashSet<String> = HashSet(),
    )
    val shelfMap = LinkedHashMap<String, MutableShelf>()
    fun getOrCreateShelf(
      title: String,
      browseId: String = "FEmusic_podcasts",
      params: String = "",
    ): MutableShelf {
      val existing = shelfMap[title]
      if (existing != null) {
        if (params.isNotBlank() && existing.params.isBlank()) {
          existing.params = params
          existing.browseId = browseId
        }
        return existing
      }
      return MutableShelf(title = title, params = params, browseId = browseId).also {
        shelfMap[title] = it
      }
    }

    fun parseMultiRowEpisode(row: JsonObject, shelfTag: String): DiscourseEpisode? {
      val title = extractRunsText(row["title"])
      if (title.isBlank()) return null
      val navVid =
        row["onTap"]
          ?.jsonObject
          ?.get("watchEndpoint")
          ?.jsonObject
          ?.get("videoId")
          ?.jsonPrimitive
          ?.contentOrNull
          ?: row["overlay"]
            ?.jsonObject
            ?.get("musicItemThumbnailOverlayRenderer")
            ?.jsonObject
            ?.get("content")
            ?.jsonObject
            ?.get("musicPlayButtonRenderer")
            ?.jsonObject
            ?.get("playNavigationEndpoint")
            ?.jsonObject
            ?.get("watchEndpoint")
            ?.jsonObject
            ?.get("videoId")
            ?.jsonPrimitive
            ?.contentOrNull
          ?: return null
      val secondTitle = extractRunsText(row["secondTitle"])
      val showBrowseId =
        extractBrowseIdFromRuns(row["secondTitle"])?.takeIf {
          it.startsWith("MPSP") || it.startsWith("VL") || it.startsWith("UC")
        }
      val cleanShowId = showBrowseId?.removePrefix("VL").orEmpty()
      val showSlug =
        when {
          cleanShowId.startsWith("UC") -> "ytch:$cleanShowId"
          cleanShowId.isNotBlank() -> "ytp:$cleanShowId"
          else -> "ytp:FEmusic_podcasts"
        }
      val subText = extractRunsText(row["subtitle"])
      val published =
        subText.substringAfter(" • ", "").trim().takeIf { !it.contains("view", true) }.orEmpty()
      val durText =
        extractRunsText(
            row["playbackProgress"]
              ?.jsonObject
              ?.get("musicPlaybackProgressRenderer")
              ?.jsonObject
              ?.get("durationText")
          )
          .removePrefix("•")
          .trim()
      val durMs =
        parseHumanSubtitleDurationMs(durText).takeIf { it > 0L }
          ?: parseHumanSubtitleDurationMs(subText)
      if (durMs in 1L..60_000L) return null
      val desc = extractRunsText(row["description"])
      val thumb =
        extractBestThumbUrl(
          row["thumbnail"]?.jsonObject?.get("musicThumbnailRenderer")?.jsonObject?.get("thumbnail")
        ) ?: "https://i.ytimg.com/vi/$navVid/mqdefault.jpg"
      val epSlug = "ytv:$navVid"
      return DiscourseEpisode(
        slug = epSlug,
        seriesSlug = showSlug,
        seriesTitle =
          secondTitle.ifBlank { subText.substringBefore(" • ").ifBlank { "YouTube Podcasts" } },
        title = title,
        index = episodes.size + 1,
        durationText = durText,
        durationMs = durMs,
        audioUrl = epSlug,
        imageUrl = thumb,
        description = desc,
        publishedDate = published,
        sourceType = ContentSource.YOUTUBE_VIDEO,
        creatorHandle = if (cleanShowId.startsWith("UC")) cleanShowId else "",
        tags = if (shelfTag.isNotBlank()) listOf(shelfTag) else emptyList(),
        spokenFormat = "podcast",
      )
    }

    var continuationToken: String? = null

    fun captureContinuation(obj: JsonObject) {
      if (continuationToken != null) return
      val tok =
        obj["nextContinuationData"]?.jsonObject?.get("continuation")?.jsonPrimitive?.contentOrNull
          ?: obj["continuationCommand"]?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull
      if (!tok.isNullOrBlank()) continuationToken = tok
    }

    fun walk(el: JsonElement?, activeShelf: String = "") {
      when (el) {
        is JsonArray -> el.forEach { walk(it, activeShelf) }
        is JsonObject -> {
          captureContinuation(el)
          el["musicCarouselShelfRenderer"]?.jsonObject?.let { shelf ->
            val hdr =
              shelf["header"]?.jsonObject?.get("musicCarouselShelfBasicHeaderRenderer")?.jsonObject
            val shelfTitle = extractRunsText(hdr?.get("title"))
            val shelfNorm = shelfTitle.lowercase().trim()
            if (shelfNorm in EXCLUDED_YTM_SHELVES) return
            val moreBrowse =
              hdr
                ?.get("moreContentButton")
                ?.jsonObject
                ?.get("buttonRenderer")
                ?.jsonObject
                ?.get("navigationEndpoint")
                ?.jsonObject
                ?.get("browseEndpoint")
                ?.jsonObject
            val moreId = moreBrowse?.get("browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
            val moreParams = moreBrowse?.get("params")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (shelfTitle.isNotBlank() && shelfNorm != "popular shows") {
              val chipBrowseId = moreId.ifBlank { "FEmusic_podcasts" }
              val chipParams = moreParams.ifBlank { "shelf:$shelfTitle" }
              val chipKey = "$chipBrowseId|$chipParams"
              getOrCreateShelf(shelfTitle, browseId = chipBrowseId, params = chipParams)
              if (seenCats.add(chipKey)) {
                categories.add(
                  YouTubePodcastCategoryChip(
                    id = chipKey,
                    label = shelfTitle,
                    params = chipParams,
                    browseId = chipBrowseId,
                  )
                )
              }
            } else if (shelfTitle.isNotBlank()) {
              getOrCreateShelf(shelfTitle)
            }
            walk(shelf["contents"], activeShelf = shelfTitle.ifBlank { activeShelf })
            return
          }

          el["chipCloudChipRenderer"]?.jsonObject?.let { chip ->
            val label = extractRunsText(chip["text"])
            val navBrowse =
              chip["navigationEndpoint"]?.jsonObject?.get("browseEndpoint")?.jsonObject
            val bId = navBrowse?.get("browseId")?.jsonPrimitive?.contentOrNull.orEmpty()
            val params = navBrowse?.get("params")?.jsonPrimitive?.contentOrNull.orEmpty()
            if (label.isNotBlank() && bId.isNotBlank()) {
              val key = "$bId|$params"
              if (seenCats.add(key)) {
                categories.add(
                  YouTubePodcastCategoryChip(
                    id = key,
                    label = label,
                    params = params,
                    browseId = bId,
                  )
                )
              }
            }
          }

          el["musicMultiRowListItemRenderer"]?.jsonObject?.let { row ->
            parseMultiRowEpisode(row, activeShelf)?.let { ep ->
              if (seenEps.add(ep.slug)) episodes.add(ep)
              if (activeShelf.isNotBlank()) {
                val shelf = getOrCreateShelf(activeShelf)
                if (shelf.seenEpSlugs.add(ep.slug)) shelf.episodes.add(ep)
              }
            }
          }

          el["musicTwoRowItemRenderer"]?.jsonObject?.let { card ->
            val title = extractRunsText(card["title"])
            val subtitle = extractRunsText(card["subtitle"])
            val nav = card["navigationEndpoint"]?.jsonObject
            val browseId =
              nav?.get("browseEndpoint")?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull
            val watchVid =
              nav?.get("watchEndpoint")?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
            val thumb =
              extractBestThumbUrl(
                card["thumbnailRenderer"]
                  ?.jsonObject
                  ?.get("musicThumbnailRenderer")
                  ?.jsonObject
                  ?.get("thumbnail")
              )
            if (title.isNotBlank() && !browseId.isNullOrBlank()) {
              val cleanId = browseId.removePrefix("VL")
              val slug = if (cleanId.startsWith("UC")) "ytch:$cleanId" else "ytp:$cleanId"
              if (seenShows.add(slug)) {
                val show =
                  DiscourseSeries(
                    slug = slug,
                    title = title,
                    language = "podcast",
                    episodeCount = 0,
                    imageUrl = thumb,
                    sourceType =
                      if (cleanId.startsWith("UC")) ContentSource.YOUTUBE_CHANNEL
                      else ContentSource.YOUTUBE_PLAYLIST,
                    channelName = subtitle.ifBlank { "YouTube Podcasts" },
                    spokenFormat = "podcast_show",
                  )
                shows.add(show)
                if (activeShelf.isNotBlank()) {
                  val shelf = getOrCreateShelf(activeShelf)
                  if (shelf.seenShowSlugs.add(slug)) shelf.shows.add(show)
                }
              } else if (activeShelf.isNotBlank()) {
                shows.firstOrNull { it.slug == slug }?.let { existingShow ->
                  val shelf = getOrCreateShelf(activeShelf)
                  if (shelf.seenShowSlugs.add(slug)) shelf.shows.add(existingShow)
                }
              }
            } else if (title.isNotBlank() && !watchVid.isNullOrBlank()) {
              val slug = "ytv:$watchVid"
              val parsedDurMs = parseHumanSubtitleDurationMs(subtitle)
              if (seenEps.add(slug) && (parsedDurMs == 0L || parsedDurMs > 60_000L)) {
                val ep =
                  DiscourseEpisode(
                    slug = slug,
                    seriesSlug = "ytp:FEmusic_podcasts",
                    seriesTitle = subtitle.substringBefore(" • ").ifBlank { "Podcast" },
                    title = title,
                    index = episodes.size + 1,
                    durationText = "",
                    durationMs = parsedDurMs,
                    audioUrl = slug,
                    imageUrl = thumb ?: "https://i.ytimg.com/vi/$watchVid/mqdefault.jpg",
                    sourceType = ContentSource.YOUTUBE_VIDEO,
                    tags = if (activeShelf.isNotBlank()) listOf(activeShelf) else emptyList(),
                    spokenFormat = "podcast",
                  )
                episodes.add(ep)
                if (activeShelf.isNotBlank()) {
                  val shelf = getOrCreateShelf(activeShelf)
                  if (shelf.seenEpSlugs.add(slug)) shelf.episodes.add(ep)
                }
              } else if (activeShelf.isNotBlank()) {
                episodes.firstOrNull { it.slug == slug }?.let { existingEp ->
                  val shelf = getOrCreateShelf(activeShelf)
                  if (shelf.seenEpSlugs.add(slug)) shelf.episodes.add(existingEp)
                }
              }
            }
          }

          el["musicResponsiveListItemRenderer"]?.jsonObject?.let { row ->
            parseMusicResponsiveEpisode(row)?.let { ep ->
              if (seenEps.add(ep.slug)) episodes.add(ep.copy(index = episodes.size + 1))
            }
          }
          el.values.forEach { walk(it, activeShelf) }
        }
        else -> Unit
      }
    }
    walk(root)
    val builtShelves =
      shelfMap.values
        .map {
          YouTubePodcastShelf(
            title = it.title,
            params = it.params,
            browseId = it.browseId,
            episodes = it.episodes,
            shows = it.shows,
          )
        }
        .filter { it.episodes.isNotEmpty() || it.shows.isNotEmpty() }
    return YouTubePodcastHubResult(
      shows = shows,
      episodes = episodes,
      categories = categories,
      continuationToken = continuationToken,
      shelves = builtShelves,
    )
  }

  internal fun parseWatchNextJson(root: JsonObject, seedVideoId: String = ""): InnerTubeNextResult {
    val items = mutableListOf<DiscourseEpisode>()
    val seenIds = HashSet<String>()
    val heatMarkers = mutableListOf<EpisodeHeatmapPoint>()
    var nextContinuation: String? = null

    fun captureContinuation(obj: JsonObject) {
      if (nextContinuation != null) return
      val tok =
        obj["nextRadioContinuationData"]
          ?.jsonObject
          ?.get("continuation")
          ?.jsonPrimitive
          ?.contentOrNull
          ?: obj["nextContinuationData"]
            ?.jsonObject
            ?.get("continuation")
            ?.jsonPrimitive
            ?.contentOrNull
          ?: obj["continuationCommand"]?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull
      if (!tok.isNullOrBlank()) nextContinuation = tok
    }

    fun walk(el: JsonElement?) {
      when (el) {
        is JsonArray -> el.forEach(::walk)
        is JsonObject -> {
          captureContinuation(el)

          el["heatMarkerRenderer"]?.jsonObject?.let { hm ->
            val start =
              hm["timeRangeStartMillis"]?.jsonPrimitive?.longOrNull
                ?: hm["startMillis"]?.jsonPrimitive?.longOrNull
            val dur =
              hm["markerDurationMillis"]?.jsonPrimitive?.longOrNull
                ?: hm["durationMillis"]?.jsonPrimitive?.longOrNull
                ?: 0L
            val intensity =
              hm["heatMarkerIntensityScoreNormalized"]?.jsonPrimitive?.doubleOrNull
                ?: hm["intensityScoreNormalized"]?.jsonPrimitive?.doubleOrNull
            if (start != null && intensity != null) {
              heatMarkers.add(
                EpisodeHeatmapPoint(
                  startMs = start.coerceAtLeast(0L),
                  durationMs = dur.coerceAtLeast(0L),
                  intensity = intensity.toFloat().coerceIn(0f, 1f),
                )
              )
            }
          }

          // Extract `macroMarkersListEntity.markersList.markers` (modern YouTube heatmap structure)
          el["macroMarkersListEntity"]
            ?.jsonObject
            ?.get("markersList")
            ?.jsonObject
            ?.get("markers")
            ?.jsonArray
            ?.forEach { mk ->
              val obj = mk as? JsonObject ?: return@forEach
              val start = obj["startMillis"]?.jsonPrimitive?.longOrNull
              val dur = obj["durationMillis"]?.jsonPrimitive?.longOrNull ?: 0L
              val intensity = obj["intensityScoreNormalized"]?.jsonPrimitive?.doubleOrNull
              if (start != null && intensity != null) {
                heatMarkers.add(
                  EpisodeHeatmapPoint(
                    startMs = start.coerceAtLeast(0L),
                    durationMs = dur.coerceAtLeast(0L),
                    intensity = intensity.toFloat().coerceIn(0f, 1f),
                  )
                )
              }
            }

          val renderer =
            el["compactVideoRenderer"] as? JsonObject
              ?: el["lockupViewModel"] as? JsonObject
              ?: el["playlistPanelVideoRenderer"] as? JsonObject
              ?: el["videoRenderer"] as? JsonObject
          if (renderer != null) {
            parseVideoLikeRenderer(renderer, fallbackIndex = items.size + 1)?.let { ep ->
              val vid = ep.slug.removePrefix("ytv:")
              if (vid != seedVideoId && seenIds.add(vid)) {
                items.add(ep)
              }
            }
          }

          el.values.forEach(::walk)
        }
        else -> Unit
      }
    }
    walk(root)

    val sortedMarkers = heatMarkers.distinctBy { it.startMs }.sortedBy { it.startMs }
    return InnerTubeNextResult(
      items = items,
      continuationToken = nextContinuation,
      heatMarkers = sortedMarkers,
    )
  }

  internal fun extractPlayabilityStatusAndReason(root: JsonObject): Pair<String, String> {
    val playabilityObj = root["playabilityStatus"]?.jsonObject ?: return "" to ""
    val status = playabilityObj["status"]?.jsonPrimitive?.contentOrNull.orEmpty()
    val reason =
      playabilityObj["reason"]?.jsonPrimitive?.contentOrNull
        ?: playabilityObj["errorScreen"]
          ?.jsonObject
          ?.get("playerErrorMessageRenderer")
          ?.jsonObject
          ?.get("reason")
          ?.jsonObject
          ?.get("simpleText")
          ?.jsonPrimitive
          ?.contentOrNull
        ?: playabilityObj["messages"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.contentOrNull
        ?: ""
    return status to reason
  }

  internal fun parsePlayerJson(
    root: JsonObject,
    fallbackVideoId: String,
    clientName: String,
  ): InnerTubePlayerResult? {
    val (playabilityStatus, playabilityReason) = extractPlayabilityStatusAndReason(root)
    val isPlayable = playabilityStatus.isBlank() || playabilityStatus == "OK"
    val details = root["videoDetails"]?.jsonObject
    val vid = details?.get("videoId")?.jsonPrimitive?.contentOrNull ?: fallbackVideoId
    val title = details?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()
    val author = details?.get("author")?.jsonPrimitive?.contentOrNull.orEmpty()
    val channelId = details?.get("channelId")?.jsonPrimitive?.contentOrNull.orEmpty()
    val durationMs = (details?.get("lengthSeconds")?.jsonPrimitive?.longOrNull ?: 0L) * 1000L
    val viewCount = details?.get("viewCount")?.jsonPrimitive?.longOrNull ?: 0L

    val storyboardSpec =
      root["storyboards"]
        ?.jsonObject
        ?.get("playerStoryboardSpecRenderer")
        ?.jsonObject
        ?.get("spec")
        ?.jsonPrimitive
        ?.contentOrNull
        .orEmpty()

    val captionBaseUrl =
      root["captions"]
        ?.jsonObject
        ?.get("playerCaptionsTracklistRenderer")
        ?.jsonObject
        ?.get("captionTracks")
        ?.jsonArray
        ?.firstNotNullOfOrNull { el ->
          val obj = el as? JsonObject ?: return@firstNotNullOfOrNull null
          val lang = obj["languageCode"]?.jsonPrimitive?.contentOrNull.orEmpty()
          val baseUrl = obj["baseUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
          if (baseUrl.isNotBlank() && (lang.startsWith("en") || lang.startsWith("hi"))) baseUrl
          else null
        }
        ?: root["captions"]
          ?.jsonObject
          ?.get("playerCaptionsTracklistRenderer")
          ?.jsonObject
          ?.get("captionTracks")
          ?.jsonArray
          ?.firstOrNull()
          ?.jsonObject
          ?.get("baseUrl")
          ?.jsonPrimitive
          ?.contentOrNull

    val streamingData = if (isPlayable) root["streamingData"]?.jsonObject else null
    val adaptive = streamingData?.get("adaptiveFormats")?.jsonArray.orEmpty()
    val muxedFormats = streamingData?.get("formats")?.jsonArray.orEmpty()
    val hlsManifestUrl =
      streamingData?.get("hlsManifestUrl")?.jsonPrimitive?.contentOrNull?.takeIf {
        it.startsWith("http")
      }
    val rawAudioCandidates = mutableListOf<AudioTrackOption>()
    val drcAudioCandidates = mutableListOf<AudioTrackOption>()
    val rawAudioRungsByTrack = mutableMapOf<String, MutableList<AudioAbrRung>>()
    val videoTracks = mutableListOf<VideoTrackOption>()

    for (fmtEl in adaptive) {
      val fmt = fmtEl as? JsonObject ?: continue
      val url = resolveFormatUrl(fmt) ?: continue
      val rawMime = fmt["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
      val cleanMime = rawMime.substringBefore(';').trim().lowercase()
      val codecs = CODECS_REGEX.find(rawMime)?.groupValues?.getOrNull(1).orEmpty()
      val bitrate = fmt["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
      val initRange = fmt["initRange"]?.jsonObject
      val indexRange = fmt["indexRange"]?.jsonObject
      val initStart = (initRange?.get("start")?.jsonPrimitive?.longOrNull ?: -1L).toInt()
      val initEnd = (initRange?.get("end")?.jsonPrimitive?.longOrNull ?: -1L).toInt()
      val indexStart = (indexRange?.get("start")?.jsonPrimitive?.longOrNull ?: -1L).toInt()
      val indexEnd = (indexRange?.get("end")?.jsonPrimitive?.longOrNull ?: -1L).toInt()
      val itag = fmt["itag"]?.jsonPrimitive?.intOrNull ?: 0

      if (cleanMime.startsWith("audio/")) {
        val trackObj = fmt["audioTrack"]?.jsonObject
        val trackId = trackObj?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty()
        val displayName = trackObj?.get("displayName")?.jsonPrimitive?.contentOrNull.orEmpty()
        val isDrc =
          fmt["isDrc"]?.jsonPrimitive?.contentOrNull == "true" ||
            trackId.contains(".drc", ignoreCase = true)
        val isAutoDubbed =
          displayName.contains("auto-dubbed", ignoreCase = true) ||
            (trackObj?.get("audioIsDefault")?.jsonPrimitive?.contentOrNull == "false" &&
              trackId.contains(".auto", ignoreCase = true))
        val isOriginal =
          displayName.contains("original", ignoreCase = true) ||
            trackId.endsWith(".4") ||
            (!isAutoDubbed &&
              (trackObj?.get("audioIsDefault")?.jsonPrimitive?.contentOrNull == "true" ||
                trackObj == null))
        val langCode = trackId.substringBefore('.').ifBlank { if (isOriginal) "orig" else "und" }
        val tier =
          when {
            isOriginal && !isAutoDubbed -> 0
            !isAutoDubbed -> 2
            else -> 3
          }
        val trackKey = "t${tier}_${langCode}"
        val label =
          when {
            isOriginal && displayName.isNotBlank() -> displayName
            displayName.isNotBlank() -> displayName
            else -> "Original Audio"
          }
        val badge = if (isOriginal) "ORIG" else langCode.uppercase().take(4)
        val option =
          AudioTrackOption(
            trackKey = trackKey,
            label = label,
            shortBadge = badge,
            languageCode = langCode,
            isOriginal = isOriginal && !isAutoDubbed,
            isAutoDubbed = isAutoDubbed,
            streamUrl = url,
            mimeType = cleanMime,
            codecs = codecs.ifBlank { if (cleanMime == "audio/webm") "opus" else "mp4a.40.2" },
            bitrateBps = bitrate.coerceAtLeast(32_000),
            initStart = initStart,
            initEnd = initEnd,
            indexStart = indexStart,
            indexEnd = indexEnd,
            durationMs = durationMs,
          )
        if (isDrc) {
          drcAudioCandidates.add(option)
        } else {
          rawAudioCandidates.add(option)
          rawAudioRungsByTrack
            .getOrPut(trackKey) { mutableListOf() }
            .add(
              AudioAbrRung(
                itag = itag,
                streamUrl = url,
                mimeType = cleanMime,
                codecs = option.codecs,
                bitrateBps = option.bitrateBps,
                initStart = initStart,
                initEnd = initEnd,
                indexStart = indexStart,
                indexEnd = indexEnd,
              )
            )
        }
      } else if (cleanMime.startsWith("video/")) {
        val height = fmt["height"]?.jsonPrimitive?.intOrNull ?: continue
        if (height !in 240..2160) continue
        if (
          initStart < 0 || initEnd <= initStart || indexStart <= initEnd || indexEnd <= indexStart
        )
          continue
        val width = fmt["width"]?.jsonPrimitive?.intOrNull ?: ((height * 16) / 9)
        val fps = fmt["fps"]?.jsonPrimitive?.intOrNull ?: 30
        val resLabel = if (fps >= 48 && height >= 720) "${height}p$fps" else "${height}p"
        videoTracks.add(
          VideoTrackOption(
            itag = if (itag > 0) itag else height,
            resolutionLabel = resLabel,
            width = width,
            height = height,
            fps = fps,
            bitrateBps = bitrate.coerceAtLeast(250_000),
            mimeType = cleanMime,
            codecs = codecs.ifBlank { if (cleanMime == "video/webm") "vp9" else "avc1.4d401f" },
            streamUrl = url,
            initStart = initStart,
            initEnd = initEnd,
            indexStart = indexStart,
            indexEnd = indexEnd,
            durationMs = durationMs,
          )
        )
      }
    }

    // Fall back to DRC audio tracks when non-DRC adaptive audio is absent
    if (rawAudioCandidates.isEmpty() && drcAudioCandidates.isNotEmpty()) {
      rawAudioCandidates.addAll(drcAudioCandidates)
    }

    // Fall back to progressive muxed formats (e.g. itag 18/22 MP4) when adaptive audio is empty
    if (rawAudioCandidates.isEmpty() && muxedFormats.isNotEmpty()) {
      for (fmtEl in muxedFormats) {
        val fmt = fmtEl as? JsonObject ?: continue
        val url = resolveFormatUrl(fmt) ?: continue
        val rawMime = fmt["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val cleanMime = rawMime.substringBefore(';').trim().lowercase().ifBlank { "video/mp4" }
        val codecs = CODECS_REGEX.find(rawMime)?.groupValues?.getOrNull(1).orEmpty()
        val bitrate = fmt["bitrate"]?.jsonPrimitive?.intOrNull ?: 192_000
        rawAudioCandidates.add(
          AudioTrackOption(
            trackKey = "t0_orig",
            label = "Standard Audio (Muxed)",
            shortBadge = "ORIG",
            languageCode = "orig",
            isOriginal = true,
            isAutoDubbed = false,
            streamUrl = url,
            mimeType = cleanMime,
            codecs = codecs.ifBlank { "mp4a.40.2" },
            bitrateBps = bitrate.coerceAtLeast(64_000),
            initStart = -1,
            initEnd = -1,
            indexStart = -1,
            indexEnd = -1,
            durationMs = durationMs,
          )
        )
      }
    }

    // HQ: unlock 256kbps+ Premium AAC/Opus and apply +20k clarity preference for 48kHz Opus,
    // attaching a same-container ascending ABR rung ladder for instant start -> HQ ramp.
    val audioTracks =
      rawAudioCandidates
        .groupBy { it.trackKey }
        .values
        .mapNotNull { group ->
          val chosen =
            group.maxByOrNull { t ->
              val isOpus =
                t.mimeType == "audio/webm" || t.codecs.contains("opus", ignoreCase = true)
              t.bitrateBps + if (isOpus) 20_000 else 0
            } ?: return@mapNotNull null
          val rungs =
            YouTubeStreamResolver.buildSameContainerAudioRungs(
              chosenMimeType = chosen.mimeType,
              chosenCodecs = chosen.codecs,
              candidates = rawAudioRungsByTrack[chosen.trackKey].orEmpty(),
            )
          chosen.copy(abrRungs = rungs)
        }
    val dataSaverTracks =
      rawAudioCandidates
        .groupBy { it.trackKey }
        .values
        .mapNotNull { group ->
          val chosen =
            group
              .filter { it.bitrateBps in 48_000..145_000 }
              .sortedByDescending { it.mimeType == "audio/mp4" }
              .maxByOrNull { it.bitrateBps } ?: group.minByOrNull { it.bitrateBps }
              ?: return@mapNotNull null
          val rungs =
            YouTubeStreamResolver.buildSameContainerAudioRungs(
              chosenMimeType = chosen.mimeType,
              chosenCodecs = chosen.codecs,
              candidates = rawAudioRungsByTrack[chosen.trackKey].orEmpty(),
              maxBitrateBps = 145_000,
            )
          chosen.copy(abrRungs = rungs)
        }

    if (
      audioTracks.isEmpty() &&
        videoTracks.isEmpty() &&
        storyboardSpec.isBlank() &&
        hlsManifestUrl.isNullOrBlank()
    )
      return null
    return InnerTubePlayerResult(
      videoId = vid,
      title = title,
      author = author,
      channelId = channelId,
      durationMs = durationMs,
      viewCount = viewCount,
      audioTracks = YouTubeStreamResolver.prioritizeOriginalAudioTracks(audioTracks),
      videoTracks =
        YouTubeStreamResolver.selectBestVideoTracks(
          videoTracks,
          maxHeight = 2160,
          preferVp9 = supportsHardwareVp9(),
          include240p = false,
        ),
      captionBaseUrl = captionBaseUrl,
      storyboardSpec = storyboardSpec,
      clientUsed = clientName,
      dataSaverAudioTracks = YouTubeStreamResolver.prioritizeOriginalAudioTracks(dataSaverTracks),
      playabilityStatus = playabilityStatus,
      playabilityReason = playabilityReason,
      hlsManifestUrl = hlsManifestUrl,
    )
  }

  internal fun resolveFormatUrl(fmt: JsonObject): String? {
    val direct = fmt["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") }
    if (direct != null) return cipherEngine.transformNParameterInUrl(direct)
    val cipherRaw =
      fmt["signatureCipher"]?.jsonPrimitive?.contentOrNull
        ?: fmt["cipher"]?.jsonPrimitive?.contentOrNull
        ?: return null
    return cipherEngine.decodeSignatureCipher(cipherRaw)
  }

  internal fun parseSearchOrBrowseRoot(
    root: JsonObject,
    allowShortVideos: Boolean = false,
  ): InnerTubeBrowseFeedResult {
    val base = parseBrowseFeedJson(root, allowShortVideos = allowShortVideos)
    val ytmHub =
      if (
        root.toString().contains("musicTwoRowItemRenderer") ||
          root.toString().contains("musicResponsiveListItemRenderer") ||
          root.toString().contains("musicMultiRowListItemRenderer")
      ) {
        parsePodcastsHubJson(root)
      } else null
    if (ytmHub == null) return base
    val mergedEpisodes = (base.episodes + ytmHub.episodes).distinctBy { it.slug }
    val mergedPlaylists = (base.playlists + ytmHub.shows).distinctBy { it.slug }
    val existingKeys = base.orderedSearchItems.map { it.stableKey }.toHashSet()
    val extraOrdered = buildList {
      addAll(base.orderedSearchItems)
      ytmHub.shows.forEach { sh ->
        if (existingKeys.add(sh.slug)) add(InnerTubeSearchItem.Playlist(sh))
      }
      ytmHub.episodes.forEach { ep ->
        if (existingKeys.add(ep.slug)) add(InnerTubeSearchItem.Video(ep))
      }
    }
    return base.copy(
      episodes = mergedEpisodes,
      playlists = mergedPlaylists,
      continuationToken = base.continuationToken ?: ytmHub.continuationToken,
      orderedSearchItems = extraOrdered,
    )
  }

  internal fun parseChannelBrowseJson(
    root: JsonObject,
    fallbackUcId: String = "",
  ): InnerTubeChannelBrowseResult {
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
        ?.contentOrNull ?: c4?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()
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
          ?.get("image")
      ) ?: extractBestThumbUrl(c4?.get("avatar"))

    var subscriberCount = -1L
    var totalVideoCount = 0
    val chMetaParts = mutableListOf<String>()
    pageVm
      ?.get("metadata")
      ?.jsonObject
      ?.get("contentMetadataViewModel")
      ?.jsonObject
      ?.get("metadataRows")
      ?.jsonArray
      ?.forEach { rowEl ->
        (rowEl as? JsonObject)?.get("metadataParts")?.jsonArray?.forEach { partEl ->
          val txt =
            (partEl as? JsonObject)
              ?.get("text")
              ?.jsonObject
              ?.get("content")
              ?.jsonPrimitive
              ?.contentOrNull
              ?.trim()
          if (!txt.isNullOrBlank()) chMetaParts.add(txt)
        }
      }
    extractRunsText(c4?.get("subscriberCountText")).takeIf { it.isNotBlank() }?.let {
      chMetaParts.add(it)
    }
    extractRunsText(c4?.get("videosCountText")).takeIf { it.isNotBlank() }?.let {
      chMetaParts.add(it)
    }
    for (part in chMetaParts) {
      val low = part.lowercase()
      if (subscriberCount < 0L && low.contains("subscriber")) {
        val parsed = parseCompactViewCount(part)
        if (parsed > 0L) subscriberCount = parsed
      }
      if (totalVideoCount <= 0 && low.contains("video")) {
        val parsed = parseCompactViewCount(part).toInt()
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
    val ucId =
      fallbackUcId.ifBlank {
        tabsMap.values.firstOrNull { it.first.startsWith("UC") }?.first.orEmpty()
      }
    return InnerTubeChannelBrowseResult(
      ucId = ucId,
      title = title,
      description = description,
      avatarUrl = avatarUrl,
      subscriberCount = subscriberCount,
      totalVideoCount = totalVideoCount,
      tabParamsByLabel = tabsMap,
      feed = feed,
    )
  }

  internal fun parsePlaylistBrowseJson(
    root: JsonObject,
    playlistId: String,
  ): InnerTubePlaylistBrowseResult {
    val headerRoot = root["header"]?.jsonObject
    val headerObj =
      headerRoot?.get("playlistHeaderRenderer")?.jsonObject
        ?: headerRoot?.get("musicDetailHeaderRenderer")?.jsonObject
        ?: headerRoot?.get("musicResponsiveHeaderRenderer")?.jsonObject
    val pageHeader = headerRoot?.get("pageHeaderRenderer")?.jsonObject
    val pageVm = pageHeader?.get("content")?.jsonObject?.get("pageHeaderViewModel")?.jsonObject
    val plMeta = root["metadata"]?.jsonObject?.get("playlistMetadataRenderer")?.jsonObject

    val title =
      extractRunsText(headerObj?.get("title"))
        .ifBlank {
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
            .orEmpty()
        }
        .ifBlank { pageHeader?.get("pageTitle")?.jsonPrimitive?.contentOrNull?.trim().orEmpty() }
        .ifBlank { plMeta?.get("title")?.jsonPrimitive?.contentOrNull?.trim().orEmpty() }

    val description =
      extractRunsText(headerObj?.get("description") ?: headerObj?.get("descriptionText"))
        .ifBlank {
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
        }
        .ifBlank { plMeta?.get("description")?.jsonPrimitive?.contentOrNull?.trim().orEmpty() }

    val pageMetaRows =
      pageVm
        ?.get("metadata")
        ?.jsonObject
        ?.get("contentMetadataViewModel")
        ?.jsonObject
        ?.get("metadataRows")
        ?.jsonArray
        .orEmpty()

    var vmOwnerName = ""
    var vmOwnerId: String? = null
    var vmTotalCount = 0
    for (rowEl in pageMetaRows) {
      val parts = (rowEl as? JsonObject)?.get("metadataParts")?.jsonArray.orEmpty()
      for (partEl in parts) {
        val partObj = partEl as? JsonObject ?: continue
        val avatarStack = partObj["avatarStack"]?.jsonObject?.get("avatarStackViewModel")?.jsonObject
        if (avatarStack != null) {
          val rawCreator =
            avatarStack["text"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
          if (rawCreator.isNotBlank() && vmOwnerName.isBlank()) {
            vmOwnerName = rawCreator.removePrefix("by ").removePrefix("By ").trim()
          }
          val navId =
            avatarStack["rendererContext"]
              ?.jsonObject
              ?.get("commandContext")
              ?.jsonObject
              ?.get("onTap")
              ?.jsonObject
              ?.get("innertubeCommand")
              ?.jsonObject
              ?.get("browseEndpoint")
              ?.jsonObject
              ?.get("browseId")
              ?.jsonPrimitive
              ?.contentOrNull
          if (!navId.isNullOrBlank() && vmOwnerId == null) vmOwnerId = navId
        }
        val partText =
          partObj["text"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (partText.contains("video", ignoreCase = true) || partText.contains("episode", ignoreCase = true)) {
          val parsed = partText.replace(",", "").filter { it.isDigit() }.toIntOrNull()
          if (parsed != null && parsed > 0) vmTotalCount = parsed
        }
      }
    }

    val ownerText =
      extractRunsText(headerObj?.get("ownerText") ?: headerObj?.get("subtitle"))
        .ifBlank { vmOwnerName }
        .ifBlank { "Series" }
    val ownerId = extractBrowseIdFromRuns(headerObj?.get("ownerText")) ?: vmOwnerId
    val totalCount =
      extractRunsText(headerObj?.get("numVideosText"))
        .replace(",", "")
        .filter { it.isDigit() }
        .toIntOrNull()
        ?.takeIf { it > 0 }
        ?: vmTotalCount

    val feed = parseBrowseFeedJson(root, allowShortVideos = true)
    val hubEps = if (feed.episodes.isEmpty()) parsePodcastsHubJson(root).episodes else emptyList()
    val finalEps =
      (feed.episodes + hubEps)
        .distinctBy { it.slug }
        .mapIndexed { i, ep ->
          ep.copy(
            seriesSlug = "ytp:$playlistId",
            seriesTitle = title.ifBlank { ep.seriesTitle },
            index = i + 1,
            sourceType = ContentSource.YOUTUBE_PLAYLIST,
          )
        }
    val imageUrl =
      extractBestThumbUrl(
        headerObj
          ?.get("playlistHeaderBanner")
          ?.jsonObject
          ?.get("heroPlaylistThumbnailRenderer")
          ?.jsonObject
          ?.get("thumbnail")
          ?: headerObj
            ?.get("thumbnail")
            ?.jsonObject
            ?.get("musicThumbnailRenderer")
            ?.jsonObject
            ?.get("thumbnail")
          ?: pageVm
            ?.get("heroImage")
            ?.jsonObject
            ?.get("contentPreviewImageViewModel")
            ?.jsonObject
            ?.get("image")
      ) ?: finalEps.firstOrNull()?.imageUrl
    return InnerTubePlaylistBrowseResult(
      playlistId = playlistId,
      title = title,
      description = description,
      ownerName = ownerText,
      ownerHandle = ownerId,
      imageUrl = imageUrl,
      totalCount = totalCount.takeIf { it > 0 } ?: finalEps.size,
      episodes = finalEps,
      continuationToken = feed.continuationToken,
    )
  }

  internal fun parseBrowseFeedJson(
    root: JsonObject,
    allowShortVideos: Boolean = false,
  ): InnerTubeBrowseFeedResult {
    val episodes = mutableListOf<DiscourseEpisode>()
    val channels = mutableListOf<DiscourseSeries>()
    val playlists = mutableListOf<DiscourseSeries>()
    val posts = mutableListOf<ChannelCommunityPost>()
    val orderedItems = mutableListOf<InnerTubeSearchItem>()
    val homeChips = mutableListOf<YouTubeHomeChip>()
    val seenEpIds = HashSet<String>()
    val seenChIds = HashSet<String>()
    val seenPlIds = HashSet<String>()
    val seenPostIds = HashSet<String>()
    val seenChipIds = HashSet<String>()
    var continuation: String? = null
    var correctedQuery: String? = null
    var originalQuery: String? = null
    var didYouMeanQuery: String? = null

    fun walk(el: JsonElement?) {
      when (el) {
        is JsonArray -> el.forEach(::walk)
        is JsonObject -> {
          if (continuation == null) {
            val tok =
              el["continuationCommand"]?.jsonObject?.get("token")?.jsonPrimitive?.contentOrNull
                ?: el["nextContinuationData"]
                  ?.jsonObject
                  ?.get("continuation")
                  ?.jsonPrimitive
                  ?.contentOrNull
            if (!tok.isNullOrBlank()) continuation = tok
          }

          el["showingResultsForRenderer"]?.jsonObject?.let { srf ->
            val corr =
              extractRunsText(srf["correctedQuery"]).ifBlank {
                srf["correctedQueryEndpoint"]
                  ?.jsonObject
                  ?.get("searchEndpoint")
                  ?.jsonObject
                  ?.get("query")
                  ?.jsonPrimitive
                  ?.contentOrNull
                  .orEmpty()
              }
            val orig =
              extractRunsText(srf["originalQuery"]).ifBlank {
                srf["originalQueryEndpoint"]
                  ?.jsonObject
                  ?.get("searchEndpoint")
                  ?.jsonObject
                  ?.get("query")
                  ?.jsonPrimitive
                  ?.contentOrNull
                  .orEmpty()
              }
            if (corr.isNotBlank()) {
              correctedQuery = corr
              if (orig.isNotBlank()) originalQuery = orig
            }
          }

          el["didYouMeanRenderer"]?.jsonObject?.let { dym ->
            val sugg =
              extractRunsText(dym["correctedQuery"]).ifBlank {
                dym["didYouMeanEndpoint"]
                  ?.jsonObject
                  ?.get("searchEndpoint")
                  ?.jsonObject
                  ?.get("query")
                  ?.jsonPrimitive
                  ?.contentOrNull
                  .orEmpty()
              }
            if (sugg.isNotBlank()) didYouMeanQuery = sugg
          }

          el["feedFilterChipBarRenderer"]?.jsonObject?.get("contents")?.jsonArray?.forEach { chipEl ->
            val chip = (chipEl as? JsonObject)?.get("chipCloudChipRenderer")?.jsonObject
              ?: return@forEach
            val label = extractRunsText(chip["text"]).trim()
            if (label.isBlank() || label.equals("Shorts", ignoreCase = true)) return@forEach
            val navEndpoint = chip["navigationEndpoint"]?.jsonObject
            val token =
              navEndpoint
                ?.get("continuationCommand")
                ?.jsonObject
                ?.get("token")
                ?.jsonPrimitive
                ?.contentOrNull
                ?: chip["reloadContinuationData"]
                  ?.jsonObject
                  ?.get("continuation")
                  ?.jsonPrimitive
                  ?.contentOrNull
                ?: ""
            val isSelected = chip["isSelected"]?.jsonPrimitive?.contentOrNull.equals("true", ignoreCase = true)
            val id = label.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "chip" }
            if (seenChipIds.add(id)) {
              homeChips.add(
                YouTubeHomeChip(
                  id = id,
                  label = label,
                  continuationToken = token,
                  isSelected = isSelected,
                )
              )
            }
          }

          el["backstagePostRenderer"]?.jsonObject?.let { post ->
            val pid = post["postId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val text = extractRunsText(post["contentText"])
            if (pid.isNotBlank() && text.isNotBlank() && seenPostIds.add(pid)) {
              val author = extractRunsText(post["authorText"])
              val avatar = extractBestThumbUrl(post["authorThumbnail"])
              val pub = extractRunsText(post["publishedTimeText"])
              val likes = post["voteCount"]?.jsonObject?.let { extractRunsText(it) }.orEmpty()
              val att = post["backstageAttachment"]?.jsonObject
              val img =
                att?.get("backstageImageRenderer")?.jsonObject?.let {
                  extractBestThumbUrl(it["image"])
                }
              val vidObj = att?.get("videoRenderer")?.jsonObject
              val linkedVid = vidObj?.get("videoId")?.jsonPrimitive?.contentOrNull
              val linkedTitle = vidObj?.get("title")?.let { extractRunsText(it) }
              val pollChoices =
                att
                  ?.get("pollRenderer")
                  ?.jsonObject
                  ?.get("choices")
                  ?.jsonArray
                  ?.mapNotNull { ch ->
                    extractRunsText((ch as? JsonObject)?.get("text")).takeIf { it.isNotBlank() }
                  }
                  .orEmpty()
              posts.add(
                ChannelCommunityPost(
                  postId = pid,
                  authorName = author,
                  authorAvatarUrl = avatar,
                  publishedText = pub,
                  contentText = text,
                  imageUrl = img,
                  likeCountText = likes,
                  pollChoices = pollChoices,
                  linkedVideoId = linkedVid,
                  linkedVideoTitle = linkedTitle,
                )
              )
            }
          }

          val chRenderer =
            el["channelRenderer"] as? JsonObject ?: el["gridChannelRenderer"] as? JsonObject
          if (chRenderer != null) {
            val cid = chRenderer["channelId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val title = extractRunsText(chRenderer["title"])
            val thumb = extractBestThumbUrl(chRenderer["thumbnail"])
            val handleUrl =
              chRenderer["navigationEndpoint"]
                ?.jsonObject
                ?.get("browseEndpoint")
                ?.jsonObject
                ?.get("canonicalBaseUrl")
                ?.jsonPrimitive
                ?.contentOrNull
                .orEmpty()
            val chSlug =
              if (handleUrl.startsWith("/@")) {
                "ytch:${handleUrl.removePrefix("/")}"
              } else if (cid.startsWith("UC")) {
                "ytch:$cid"
              } else ""
            if (
              chSlug.isNotBlank() && title.isNotBlank() && seenChIds.add(cid.ifBlank { chSlug })
            ) {
              val subText =
                extractRunsText(chRenderer["subscriberCountText"])
                  .ifBlank { extractRunsText(chRenderer["videoCountText"]) }
              val videoText = extractRunsText(chRenderer["videoCountText"])
              val chMeta =
                listOfNotNull(
                    subText.takeIf { it.isNotBlank() },
                    videoText.takeIf { it.isNotBlank() && it != subText },
                  )
                  .joinToString(" • ")
              val chSeries =
                DiscourseSeries(
                  slug = chSlug,
                  title = title,
                  language = "all",
                  episodeCount = 1,
                  imageUrl = thumb,
                  sourceType = ContentSource.YOUTUBE_CHANNEL,
                  channelId = handleUrl.removePrefix("/").takeIf { it.startsWith("@") } ?: cid,
                  channelName = title,
                  recommendationReason = chMeta,
                )
              channels.add(chSeries)
              orderedItems.add(InnerTubeSearchItem.Channel(chSeries))
            }
          }

          val plRenderer =
            el["playlistRenderer"] as? JsonObject ?: el["gridPlaylistRenderer"] as? JsonObject
          if (plRenderer != null) {
            val plId = plRenderer["playlistId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val title = extractRunsText(plRenderer["title"])
            val thumb = extractBestThumbUrl(plRenderer["thumbnails"] ?: plRenderer["thumbnail"])
            val count =
              extractRunsText(plRenderer["videoCountText"]).filter { it.isDigit() }.toIntOrNull()
                ?: 1
            val ownerName =
              extractRunsText(plRenderer["longBylineText"] ?: plRenderer["shortBylineText"])
                .ifBlank { null }
            val ownerId =
              extractBrowseIdFromRuns(plRenderer["longBylineText"] ?: plRenderer["shortBylineText"])
            if (plId.isNotBlank() && title.isNotBlank() && seenPlIds.add(plId)) {
              val plSeries =
                DiscourseSeries(
                  slug = "ytp:$plId",
                  title = title,
                  language = "series",
                  episodeCount = count,
                  imageUrl = thumb,
                  sourceType = ContentSource.YOUTUBE_PLAYLIST,
                  channelId = ownerId,
                  channelName = ownerName,
                )
              playlists.add(plSeries)
              orderedItems.add(InnerTubeSearchItem.Playlist(plSeries))
            }
          }

          el["lockupViewModel"]?.jsonObject?.let { lockup ->
            val cId = lockup["contentId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val cType = lockup["contentType"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val isPl =
              cType.contains("PLAYLIST", true) ||
                cId.startsWith("PL") ||
                cId.startsWith("OLAK") ||
                lockup["contentImage"]?.jsonObject?.containsKey("collectionThumbnailViewModel") ==
                  true
            if (isPl && cId.isNotBlank()) {
              val meta = lockup["metadata"]?.jsonObject?.get("lockupMetadataViewModel")?.jsonObject
              val title =
                meta
                  ?.get("title")
                  ?.jsonObject
                  ?.get("content")
                  ?.jsonPrimitive
                  ?.contentOrNull
                  ?.trim()
                  .orEmpty()
              val rows =
                meta
                  ?.get("metadata")
                  ?.jsonObject
                  ?.get("contentMetadataViewModel")
                  ?.jsonObject
                  ?.get("metadataRows")
                  ?.jsonArray
                  .orEmpty()
              val ownerPart =
                rows
                  .getOrNull(0)
                  ?.jsonObject
                  ?.get("metadataParts")
                  ?.jsonArray
                  ?.firstOrNull()
                  ?.jsonObject
                  ?.get("text")
                  ?.jsonObject
              val ownerName =
                ownerPart?.get("content")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
              val ownerBrowseId =
                ownerPart
                  ?.get("commandRuns")
                  ?.jsonArray
                  ?.firstOrNull()
                  ?.jsonObject
                  ?.get("onTap")
                  ?.jsonObject
                  ?.get("innertubeCommand")
                  ?.jsonObject
                  ?.get("browseEndpoint")
                  ?.jsonObject
                  ?.get("browseId")
                  ?.jsonPrimitive
                  ?.contentOrNull
              val thumb =
                extractBestThumbUrl(
                  lockup["contentImage"]
                    ?.jsonObject
                    ?.get("collectionThumbnailViewModel")
                    ?.jsonObject
                    ?.get("primaryThumbnail")
                    ?.jsonObject
                    ?.get("thumbnailViewModel")
                    ?.jsonObject
                    ?.get("image")
                )
              var epCount = 1
              lockup["contentImage"]
                ?.jsonObject
                ?.get("collectionThumbnailViewModel")
                ?.jsonObject
                ?.get("primaryThumbnail")
                ?.jsonObject
                ?.get("thumbnailViewModel")
                ?.jsonObject
                ?.get("overlays")
                ?.jsonArray
                ?.forEach { ov ->
                  val badges =
                    (ov as? JsonObject)
                      ?.get("thumbnailOverlayBadgeViewModel")
                      ?.jsonObject
                      ?.get("thumbnailBadges")
                      ?.jsonArray
                      .orEmpty()
                  badges.forEach { b ->
                    val txt =
                      (b as? JsonObject)
                        ?.get("thumbnailBadgeViewModel")
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        .orEmpty()
                    txt.filter { it.isDigit() }.toIntOrNull()?.let { if (it > 0) epCount = it }
                  }
                }
              if (title.isNotBlank() && seenPlIds.add(cId)) {
                val plSeries =
                  DiscourseSeries(
                    slug = "ytp:$cId",
                    title = title,
                    language = "series",
                    episodeCount = epCount,
                    imageUrl = thumb,
                    sourceType = ContentSource.YOUTUBE_PLAYLIST,
                    channelId = ownerBrowseId,
                    channelName = ownerName,
                  )
                playlists.add(plSeries)
                orderedItems.add(InnerTubeSearchItem.Playlist(plSeries))
              }
            } else {
              parseVideoLikeRenderer(
                  lockup,
                  fallbackIndex = episodes.size + 1,
                  allowShortVideos = allowShortVideos,
                )
                ?.let { ep ->
                  val vid = ep.slug.removePrefix("ytv:")
                  if (seenEpIds.add(vid)) {
                    episodes.add(ep)
                    orderedItems.add(InnerTubeSearchItem.Video(ep))
                  }
                }
            }
          }

          val vidRenderer =
            el["videoRenderer"] as? JsonObject
              ?: el["gridVideoRenderer"] as? JsonObject
              ?: el["playlistVideoRenderer"] as? JsonObject
              ?: el["compactVideoRenderer"] as? JsonObject
          if (vidRenderer != null) {
            parseVideoLikeRenderer(
                vidRenderer,
                fallbackIndex = episodes.size + 1,
                allowShortVideos = allowShortVideos,
              )
              ?.let { ep ->
                val vid = ep.slug.removePrefix("ytv:")
                if (seenEpIds.add(vid)) {
                  episodes.add(ep)
                  orderedItems.add(InnerTubeSearchItem.Video(ep))
                }
              }
          }

          el.values.forEach(::walk)
        }
        else -> Unit
      }
    }
    walk(root)
    val spell =
      if (!correctedQuery.isNullOrBlank() || !didYouMeanQuery.isNullOrBlank()) {
        SearchSpellCorrection(
          correctedQuery = correctedQuery,
          originalQuery = originalQuery,
          didYouMeanQuery = didYouMeanQuery,
        )
      } else null
    return InnerTubeBrowseFeedResult(
      episodes = episodes,
      channels = channels,
      playlists = playlists,
      communityPosts = posts,
      continuationToken = continuation,
      orderedSearchItems = orderedItems,
      spellCorrection = spell,
      homeChips = homeChips,
    )
  }

  // -------------------------------------------------------------------------
  // Internal JSON Field Helpers
  // -------------------------------------------------------------------------

  private fun parseMusicResponsiveEpisode(row: JsonObject): DiscourseEpisode? {
    val nav =
      row["navigationEndpoint"]?.jsonObject
        ?: row["overlay"]
          ?.jsonObject
          ?.get("musicItemThumbnailOverlayRenderer")
          ?.jsonObject
          ?.get("content")
          ?.jsonObject
          ?.get("musicPlayButtonRenderer")
          ?.jsonObject
          ?.get("playNavigationEndpoint")
          ?.jsonObject
    val vid =
      nav?.get("watchEndpoint")?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
        ?: return null
    val cols = row["flexColumns"]?.jsonArray.orEmpty()
    val title =
      cols
        .getOrNull(0)
        ?.jsonObject
        ?.get("musicResponsiveListItemFlexColumnRenderer")
        ?.jsonObject
        ?.get("text")
        ?.let(::extractRunsText)
        .orEmpty()
    if (title.isBlank()) return null
    val sub =
      cols
        .getOrNull(1)
        ?.jsonObject
        ?.get("musicResponsiveListItemFlexColumnRenderer")
        ?.jsonObject
        ?.get("text")
        ?.let(::extractRunsText)
        .orEmpty()
    val thumb =
      extractBestThumbUrl(
        row["thumbnail"]?.jsonObject?.get("musicThumbnailRenderer")?.jsonObject?.get("thumbnail")
      )
    val slug = "ytv:$vid"
    return DiscourseEpisode(
      slug = slug,
      seriesSlug = "ytp:FEmusic_podcasts",
      seriesTitle = sub.substringBefore(" • ").ifBlank { "Podcast" },
      title = title,
      index = 1,
      durationText = "",
      durationMs = 0L,
      audioUrl = slug,
      imageUrl = thumb ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg",
      sourceType = ContentSource.YOUTUBE_VIDEO,
      spokenFormat = "podcast",
    )
  }

  private fun parseVideoLikeRenderer(
    renderer: JsonObject,
    fallbackIndex: Int,
    allowShortVideos: Boolean = false,
  ): DiscourseEpisode? {
    fun looksLikeDateOrAge(text: String): Boolean {
      val t = text.trim().lowercase()
      if (t.isBlank() || t.contains("view") || t.contains("watching") || t.contains("subscriber"))
        return false
      return t.contains("ago") ||
        t.contains("today") ||
        t.contains("yesterday") ||
        t.contains("streamed") ||
        t.contains("premiered") ||
        Regex("""\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)\b""").containsMatchIn(t)
    }

    fun extractAccessibilityDurationMs(el: JsonObject): Long {
      val a11y =
        el["accessibility"]
          ?.jsonObject
          ?.get("accessibilityData")
          ?.jsonObject
          ?.get("label")
          ?.jsonPrimitive
          ?.contentOrNull
          ?: el["rendererContext"]
            ?.jsonObject
            ?.get("accessibilityContext")
            ?.jsonObject
            ?.get("label")
            ?.jsonPrimitive
            ?.contentOrNull
          ?: return 0L
      val lower = a11y.lowercase()
      val hrs =
        Regex("""(\d+)\s+hour""").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
      val mins =
        Regex("""(\d+)\s+minute""").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
      val secs =
        Regex("""(\d+)\s+second""").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
      return ((hrs * 3600L) + (mins * 60L) + secs) * 1000L
    }

    fun formatCompactClock(durMs: Long): String {
      if (durMs <= 0L) return ""
      val totalSec = durMs / 1000L
      val h = totalSec / 3600L
      val m = (totalSec % 3600L) / 60L
      val s = totalSec % 60L
      return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    // Handle modern YouTube Home / Channel / Next `lockupViewModel` cards cleanly alongside classic
    // renderers
    renderer["contentId"]
      ?.jsonPrimitive
      ?.contentOrNull
      ?.takeIf { it.length >= 6 }
      ?.let { lockupVid ->
        val meta = renderer["metadata"]?.jsonObject?.get("lockupMetadataViewModel")?.jsonObject
        val title =
          meta
            ?.get("title")
            ?.jsonObject
            ?.get("content")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            .orEmpty()
        if (title.isNotBlank()) {
          val rows =
            meta
              ?.get("metadata")
              ?.jsonObject
              ?.get("contentMetadataViewModel")
              ?.jsonObject
              ?.get("metadataRows")
              ?.jsonArray
              .orEmpty()
          val allParts =
            rows.flatMap { rowEl ->
              (rowEl as? JsonObject)?.get("metadataParts")?.jsonArray.orEmpty().mapNotNull { partEl
                ->
                val textObj = (partEl as? JsonObject)?.get("text")?.jsonObject
                val txt =
                  textObj?.get("content")?.jsonPrimitive?.contentOrNull?.trim()
                    ?: (partEl as? JsonObject)
                      ?.get("accessibilityLabel")
                      ?.jsonPrimitive
                      ?.contentOrNull
                      ?.trim()
                val onTapCmd =
                  textObj
                    ?.get("commandRuns")
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("onTap")
                    ?.jsonObject
                    ?.get("innertubeCommand")
                    ?.jsonObject
                val rawBrowseId =
                  onTapCmd
                    ?.get("browseEndpoint")
                    ?.jsonObject
                    ?.get("browseId")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    .orEmpty()
                val handleFromUrl =
                  onTapCmd
                    ?.get("commandMetadata")
                    ?.jsonObject
                    ?.get("webCommandMetadata")
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.trim()
                    ?.let { url ->
                      Regex("""/@([A-Za-z0-9._-]+)""").find(url)?.groupValues?.getOrNull(1)?.let {
                        "@$it"
                      }
                    }
                    .orEmpty()
                val browseId = rawBrowseId.ifBlank { handleFromUrl }
                txt?.takeIf { it.isNotBlank() }?.let { it to browseId }
              }
            }
          val ownerEntry =
            allParts.firstOrNull { it.second.startsWith("UC") || it.second.startsWith("@") }
              ?: allParts.firstOrNull { (txt, _) ->
                val low = txt.lowercase()
                !looksLikeDateOrAge(txt) && !low.contains("view") && !low.contains("watching")
              }
          val ownerText = ownerEntry?.first ?: "Spoken Channel"
          val channelId = ownerEntry?.second.orEmpty()
          val published =
            allParts.firstOrNull { (txt, _) -> looksLikeDateOrAge(txt) }?.first
              ?: rows
                .getOrNull(1)
                ?.jsonObject
                ?.get("metadataParts")
                ?.jsonArray
                ?.lastOrNull()
                ?.jsonObject
                ?.get("text")
                ?.jsonObject
                ?.get("content")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { !it.contains("view", ignoreCase = true) }
                .orEmpty()

          val thumbVm = renderer["contentImage"]?.jsonObject?.get("thumbnailViewModel")?.jsonObject
          val thumb =
            extractBestThumbUrl(thumbVm?.get("image"))
              ?: "https://i.ytimg.com/vi/$lockupVid/mqdefault.jpg"
          var durationText = ""
          val badgeOverlays =
            thumbVm?.get("overlays")?.jsonArray.orEmpty() +
              renderer["thumbnailOverlays"]?.jsonArray.orEmpty()
          for (ov in badgeOverlays) {
            val ovObj = ov as? JsonObject ?: continue
            val badges =
              ovObj["thumbnailOverlayBadgeViewModel"]
                ?.jsonObject
                ?.get("thumbnailBadges")
                ?.jsonArray
                .orEmpty()
            for (b in badges) {
              val t =
                (b as? JsonObject)
                  ?.get("thumbnailBadgeViewModel")
                  ?.jsonObject
                  ?.get("text")
                  ?.jsonPrimitive
                  ?.contentOrNull
                  ?.trim()
                  .orEmpty()
              if (t.contains(':')) durationText = t
            }
            if (durationText.isBlank()) {
              val classicTime =
                extractRunsText(
                  ovObj["thumbnailOverlayTimeStatusRenderer"]?.jsonObject?.get("text")
                )
              if (classicTime.contains(':')) durationText = classicTime
            }
          }
          val durMs =
            parseDurationClockMs(durationText).takeIf { it > 0L }
              ?: extractAccessibilityDurationMs(renderer)
          if (durationText.isBlank() && durMs > 0L) {
            durationText = formatCompactClock(durMs)
          }
          if (!allowShortVideos && durMs in 1L..60_000L) return null
          val viewCount =
            allParts
              .firstOrNull { (txt, _) ->
                val low = txt.lowercase()
                low.contains("view") || low.contains("watching")
              }
              ?.first
              ?.let(::parseCompactViewCount) ?: 0L
          val channelAvatar =
            extractBestThumbUrl(
              meta
                ?.get("image")
                ?.jsonObject
                ?.get("decoratedAvatarViewModel")
                ?.jsonObject
                ?.get("avatar")
                ?.jsonObject
                ?.get("avatarViewModel")
                ?.jsonObject
                ?.get("image")
            )
          val slug = "ytv:$lockupVid"
          val channelSlug =
            when {
              channelId.startsWith("UC") || channelId.startsWith("@") -> "ytch:$channelId"
              else -> "ytp:feed"
            }
          return DiscourseEpisode(
            slug = slug,
            seriesSlug = channelSlug,
            seriesTitle = ownerText,
            title = title,
            index = fallbackIndex,
            durationText = durationText,
            durationMs = durMs,
            audioUrl = slug,
            imageUrl = thumb,
            publishedDate = published,
            channelAvatarUrl = channelAvatar,
            sourceType = ContentSource.YOUTUBE_VIDEO,
            creatorHandle = channelId,
            viewCount = viewCount,
          )
        }
      }

    val vid =
      renderer["videoId"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val title = extractRunsText(renderer["title"])
    if (title.isBlank()) return null
    var durationText = extractRunsText(renderer["lengthText"])
    if (durationText.isBlank()) {
      renderer["thumbnailOverlays"]?.jsonArray?.forEach { ov ->
        val txt =
          extractRunsText(
            (ov as? JsonObject)?.get("thumbnailOverlayTimeStatusRenderer")?.jsonObject?.get("text")
          )
        if (txt.contains(':')) durationText = txt
      }
    }
    val durMs =
      parseDurationClockMs(durationText).takeIf { it > 0L }
        ?: (renderer["lengthSeconds"]?.jsonPrimitive?.longOrNull?.takeIf { it > 0L }?.times(1000L))
        ?: extractAccessibilityDurationMs(renderer)
    if (durationText.isBlank() && durMs > 0L) {
      durationText = formatCompactClock(durMs)
    }
    // Strictly drop obvious YouTube Shorts (< 60s when length is known) unless full search allows them
    if (!allowShortVideos && durMs in 1L..60_000L) return null

    val ownerText =
      extractRunsText(
          renderer["longBylineText"] ?: renderer["shortBylineText"] ?: renderer["ownerText"]
        )
        .ifBlank { "Spoken Channel" }
    val channelId =
      extractBrowseIdFromRuns(renderer["longBylineText"] ?: renderer["ownerText"]).orEmpty()
    val published =
      extractRunsText(renderer["publishedTimeText"])
        .ifBlank { extractRunsText(renderer["publishedDateText"]) }
        .ifBlank {
          extractRunsText(renderer["videoInfo"])
            .split('•')
            .map { it.trim() }
            .firstOrNull { looksLikeDateOrAge(it) }
            .orEmpty()
        }
    val viewText =
      extractRunsText(renderer["shortViewCountText"])
        .ifBlank { extractRunsText(renderer["viewCountText"]) }
        .ifBlank {
          extractRunsText(renderer["videoInfo"])
            .split('•')
            .map { it.trim() }
            .firstOrNull {
              val low = it.lowercase()
              low.contains("view") || low.contains("watching")
            }
            .orEmpty()
        }
    val viewCount = parseCompactViewCount(viewText)
    val channelAvatar =
      extractBestThumbUrl(
        renderer["channelThumbnailSupportedRenderers"]
          ?.jsonObject
          ?.get("channelThumbnailWithLinkRenderer")
          ?.jsonObject
          ?.get("thumbnail")
      )
    val thumb =
      extractBestThumbUrl(renderer["thumbnail"]) ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
    val feedbackToken = extractFeedbackToken(renderer).orEmpty()

    val slug = "ytv:$vid"
    return DiscourseEpisode(
      slug = slug,
      seriesSlug = if (channelId.startsWith("UC")) "ytch:$channelId" else "ytp:next",
      seriesTitle = ownerText,
      title = title,
      index = fallbackIndex,
      durationText = durationText,
      durationMs = durMs,
      audioUrl = slug,
      imageUrl = thumb,
      publishedDate = published,
      channelAvatarUrl = channelAvatar,
      sourceType = ContentSource.YOUTUBE_VIDEO,
      creatorHandle = channelId,
      viewCount = viewCount,
      feedbackToken = feedbackToken,
    )
  }

  private fun parseHumanSubtitleDurationMs(subtitle: String): Long {
    if (subtitle.isBlank()) return 0L
    Regex("(\\d{1,2}:\\d{2}(?::\\d{2})?)").find(subtitle)?.let { m ->
      val ms = parseDurationClockMs(m.groupValues[1])
      if (ms > 0L) return ms
    }
    val hr =
      Regex("(\\d+)\\s*hr").find(subtitle.lowercase())?.groupValues?.getOrNull(1)?.toLongOrNull()
        ?: 0L
    val min =
      Regex("(\\d+)\\s*min").find(subtitle.lowercase())?.groupValues?.getOrNull(1)?.toLongOrNull()
        ?: 0L
    return ((hr * 3600L) + (min * 60L)) * 1000L
  }

  private fun extractFeedbackToken(obj: JsonObject): String? {
    var found: String? = null
    fun walk(el: JsonElement?) {
      if (found != null) return
      when (el) {
        is JsonArray -> el.forEach(::walk)
        is JsonObject -> {
          el["feedbackEndpoint"]
            ?.jsonObject
            ?.get("feedbackToken")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?.let {
              found = it
              return
            }
          el.values.forEach(::walk)
        }
        else -> Unit
      }
    }
    walk(obj["menu"])
    return found
  }

  private fun extractBrowseIdFromRuns(el: JsonElement?): String? {
    val runs = (el as? JsonObject)?.get("runs") as? JsonArray ?: return null
    for (r in runs) {
      val bid =
        (r as? JsonObject)
          ?.get("navigationEndpoint")
          ?.jsonObject
          ?.get("browseEndpoint")
          ?.jsonObject
          ?.get("browseId")
          ?.jsonPrimitive
          ?.contentOrNull
      if (!bid.isNullOrBlank()) return bid
    }
    return null
  }

  private fun extractBestThumbUrl(el: JsonElement?): String? {
    val arr =
      (el as? JsonObject)?.get("thumbnails") as? JsonArray
        ?: (el as? JsonObject)?.get("sources") as? JsonArray
        ?: return null
    return arr.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull?.let {
      if (it.startsWith("//")) "https:$it" else it
    }
  }

  private fun extractRunsText(el: JsonElement?): String {
    val obj = el as? JsonObject ?: return ""
    obj["simpleText"]?.jsonPrimitive?.contentOrNull?.let { if (it.isNotBlank()) return it }
    val runs = obj["runs"] as? JsonArray ?: return ""
    return runs
      .joinToString("") { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty() }
      .trim()
  }

  private fun parseCompactViewCount(raw: String): Long {
    val clean = raw.lowercase().replace(",", "").trim()
    val m = Regex("""(\d+(?:\.\d+)?)\s*([kmb])?""").find(clean) ?: return 0L
    val num = m.groupValues[1].toDoubleOrNull() ?: return 0L
    val mult =
      when (m.groupValues[2]) {
        "k" -> 1_000.0
        "m" -> 1_000_000.0
        "b" -> 1_000_000_000.0
        else -> 1.0
      }
    return (num * mult).toLong()
  }

  private fun parseDurationClockMs(clock: String): Long {
    if (clock.isBlank() || !clock.contains(':')) return 0L
    val parts = clock.trim().split(':').mapNotNull { it.toLongOrNull() }
    return when (parts.size) {
      2 -> (parts[0] * 60L + parts[1]) * 1000L
      3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
      else -> 0L
    }
  }
}
