package com.oshostream.app.data.remote

import android.content.Context
import androidx.compose.runtime.Immutable
import com.oshostream.app.data.local.BookCoverOverrideEntity
import com.oshostream.app.data.local.ChannelRole
import com.oshostream.app.data.local.DiscoveredChannelEntity
import com.oshostream.app.data.local.DiscoveredShowEntity
import com.oshostream.app.data.local.EntityEdgeEntity
import com.oshostream.app.data.local.EpisodeCacheEntity
import com.oshostream.app.data.local.LruDiskCache
import com.oshostream.app.data.local.OshoDao
import com.oshostream.app.data.local.OshoGenreClassifier
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.local.OshoPreferences
import com.oshostream.app.data.local.SeriesCacheEntity
import com.oshostream.app.data.local.SpokenContentPurityGate
import com.oshostream.app.data.local.SpokenGenreL2
import com.oshostream.app.data.local.YouTubeFeedbackQueueEntity
import com.oshostream.app.data.local.YouTubeRelatedEntity
import com.oshostream.app.data.model.ChannelCommunityPost
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.EpisodeHeatmapPoint
import com.oshostream.app.data.model.SeriesDetailResult
import com.oshostream.app.data.model.YouTubePodcastHubResult
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Base64
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ln
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.feed.FeedInfo
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.localization.DateWrapper
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.SubtitlesStream
import org.schabi.newpipe.extractor.stream.VideoStream

enum class YouTubeFilterMode(val label: String) {
  FULL_YOUTUBE("YouTube"),
  SPOKEN("All Spoken (6m+)"),
  AUDIOBOOKS("Audiobooks (35m+)"),
  PLAYLISTS("Series & Playlists"),
  CHANNELS("Podcasts & Channels"),
}

data class YouTubeSearchPageResult(
  val orderedItems: List<InnerTubeSearchItem> = emptyList(),
  val spellCorrection: SearchSpellCorrection? = null,
  val continuationToken: String? = null,
) {
  fun toLegacySeriesList(): List<DiscourseSeries> =
    orderedItems.map { item ->
      when (item) {
        is InnerTubeSearchItem.Channel -> item.series
        is InnerTubeSearchItem.Playlist -> item.series
        is InnerTubeSearchItem.Video -> {
          val ep = item.episode
          DiscourseSeries(
            slug = ep.slug,
            title = ep.title,
            language = ep.durationText.ifBlank { "youtube" },
            episodeCount = (ep.durationMs / 1000L).toInt(),
            imageUrl = ep.imageUrl,
            sourceType = ContentSource.YOUTUBE_VIDEO,
            channelId = ep.creatorHandle.takeIf { it.isNotBlank() },
            channelName = ep.seriesTitle.takeIf { it.isNotBlank() },
          )
        }
      }
    }
}

data class CuratedSpokenChannel(
  val channelHandleOrId: String,
  val title: String,
  val subtitle: String,
  val language: String,
  val channelUrl: String,
  val role: ChannelRole = ChannelRole.PODCASTER,
  val channelId: String = "",
)

@Serializable
@Immutable
data class AudioAbrRung(
  val itag: Int = 0,
  val streamUrl: String,
  val mimeType: String = "audio/mp4",
  val codecs: String = "mp4a.40.2",
  val bitrateBps: Int = 128_000,
  val initStart: Int = -1,
  val initEnd: Int = -1,
  val indexStart: Int = -1,
  val indexEnd: Int = -1,
)

@Serializable
@Immutable
data class AudioTrackOption(
  val trackKey: String,
  val label: String,
  val shortBadge: String,
  val languageCode: String,
  val isOriginal: Boolean,
  val isAutoDubbed: Boolean,
  val streamUrl: String,
  val mimeType: String = "audio/mp4",
  val codecs: String = "mp4a.40.2",
  val bitrateBps: Int = 128_000,
  val initStart: Int = -1,
  val initEnd: Int = -1,
  val indexStart: Int = -1,
  val indexEnd: Int = -1,
  val durationMs: Long = 0L,
  val abrRungs: List<AudioAbrRung> = emptyList(),
)

@Serializable
@Immutable
data class VideoTrackOption(
  val itag: Int,
  val resolutionLabel: String,
  val width: Int,
  val height: Int,
  val fps: Int,
  val bitrateBps: Int,
  val mimeType: String,
  val codecs: String,
  val streamUrl: String,
  val initStart: Int = -1,
  val initEnd: Int = -1,
  val indexStart: Int = -1,
  val indexEnd: Int = -1,
  val durationMs: Long = 0L,
)

@Serializable
data class CachedExtractedStreams(
  val tracks: List<AudioTrackOption>,
  val videoTracks: List<VideoTrackOption> = emptyList(),
  val expiresAtMs: Long = 0L,
)

@Serializable
data class EpisodeAboutMetadata(
  val description: String,
  val uploadDate: String,
  val channelName: String,
  val channelId: String?,
  val channelAvatarUrl: String?,
  val channelBio: String,
  val youtubeCategory: String = "",
  val tags: List<String> = emptyList(),
  val primaryGenreId: String = "",
  val subGenres: List<String> = emptyList(),
  val likeRatio: Float = 0f,
  val viewCount: Long = 0L,
  val subscriberCount: Long = -1L,
  val spokenFormat: String = "",
  val extractedEntities: List<String> = emptyList(),
)

data class PlaybackStreamBundle(
  val audioTrack: AudioTrackOption? = null,
  val videoTracks: List<VideoTrackOption> = emptyList(),
  val audioTracks: List<AudioTrackOption> = emptyList(),
  val winnerSource: String = "unknown",
  val needsUnthrottledUpgrade: Boolean = false,
)

data class CuratedAudiobookEntry(
  val id: String,
  val title: String,
  val authorOrChannel: String,
  val language: String,
  val query: String,
)

private class OkHttpNewPipeDownloader(
  private val client: OkHttpClient,
  private val sessionManager: InnerTubeSessionManager? = null,
) : Downloader() {
  override fun execute(request: Request): Response {
    val method = request.httpMethod()
    val bodyBytes = request.dataToSend()
    val reqBody = if (bodyBytes != null) bodyBytes.toRequestBody() else null

    val builder = okhttp3.Request.Builder().url(request.url()).method(method, reqBody)

    val hasCustomUa = request.headers().keys.any { it.equals("User-Agent", ignoreCase = true) }
    if (!hasCustomUa) {
      builder.header("User-Agent", InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT)
    }
    if (
      request.url().contains("youtubei/v1/", ignoreCase = true) &&
        !request.headers().keys.any { it.equals("X-Goog-Visitor-Id", ignoreCase = true) }
    ) {
      sessionManager
        ?.getCachedVisitorData()
        ?.takeIf { it.isNotBlank() }
        ?.let { vis -> builder.header("X-Goog-Visitor-Id", vis) }
    }

    request.headers().forEach { (key, values) ->
      values.forEachIndexed { idx, v ->
        if (idx == 0) builder.header(key, v) else builder.addHeader(key, v)
      }
    }

    client.newCall(builder.build()).execute().use { resp ->
      if (resp.code == 429) {
        throw ReCaptchaException("Rate limited", request.url())
      }
      val respBody = resp.body?.string() ?: ""
      return Response(
        resp.code,
        resp.message,
        resp.headers.toMultimap(),
        respBody,
        resp.request.url.toString(),
      )
    }
  }
}

class YouTubeSpokenClient(
  private val httpClient: OkHttpClient,
  private val prefs: OshoPreferences? = null,
  private val dao: OshoDao? = null,
  private val diskCache: LruDiskCache? = null,
  private val appContext: Context? = null,
  private val criticalHttpClient: OkHttpClient = httpClient,
) {

  val sessionManager = InnerTubeSessionManager(httpClient, appContext)
  val innerTube =
    InnerTubeClient(
      httpClient = httpClient,
      sessionManager = sessionManager,
      criticalHttpClient = criticalHttpClient,
    )

  private val graphIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val jsonCodec = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  @Serializable
  private data class SavedContinuationCursor(
    val isChannel: Boolean,
    val tabOriginalUrl: String = "",
    val tabUrl: String = "",
    val tabId: String = "",
    val contentFilters: List<String> = emptyList(),
    val sortFilter: String = "",
    val playlistUrl: String = "",
    val seriesTitle: String = "",
    val thumb: String? = null,
    val uploader: String = "",
    val pageUrl: String? = null,
    val pageId: String? = null,
    val pageIds: List<String>? = null,
    val pageCookies: Map<String, String>? = null,
    val pageBodyBase64: String? = null,
    val nextIndex: Int = 1,
  )

  private sealed class DetailPagingCursor {
    data class ChannelCursor(
      val tab: ListLinkHandler,
      val channelTitle: String,
      val avatar: String?,
      val nextPage: Page?,
      val nextIndex: Int,
    ) : DetailPagingCursor()

    data class PlaylistCursor(
      val playlistUrl: String,
      val seriesTitle: String,
      val thumb: String?,
      val uploader: String,
      val nextPage: Page?,
      val nextIndex: Int,
    ) : DetailPagingCursor()

    data class InnerTubeChannelCursor(
      val ucId: String,
      val continuationToken: String?,
      val channelTitle: String,
      val avatar: String?,
      val nextIndex: Int,
    ) : DetailPagingCursor()

    data class InnerTubePlaylistCursor(
      val playlistId: String,
      val continuationToken: String?,
      val seriesTitle: String,
      val thumb: String?,
      val uploader: String,
      val nextIndex: Int,
    ) : DetailPagingCursor()
  }

  @Volatile private var initialized = false

  private val detailPagingCursors = ConcurrentHashMap<String, DetailPagingCursor>()

  private val streamUrlCache = ConcurrentHashMap<String, Pair<String, Long>>()
  private val audioTracksCache = ConcurrentHashMap<String, Pair<List<AudioTrackOption>, Long>>()
  private val videoTracksCache = ConcurrentHashMap<String, Pair<List<VideoTrackOption>, Long>>()
  private val homeAudiobookCache = ConcurrentHashMap<String, Pair<List<DiscourseSeries>, Long>>()
  private val videoAboutCache = ConcurrentHashMap<String, EpisodeAboutMetadata>()
  private val channelBioCache = ConcurrentHashMap<String, Pair<String, String?>>()
  private val channelAvatarCache = ConcurrentHashMap<String, Pair<String?, Long>>()
  private val channelEpisodesCache = ConcurrentHashMap<String, Pair<List<DiscourseEpisode>, Long>>()
  private val trendingPodcastCache = ConcurrentHashMap<String, Pair<List<DiscourseEpisode>, Long>>()
  private val discourseYtCache = ConcurrentHashMap<String, Pair<List<DiscourseEpisode>, Long>>()
  private val relatedGraphCache =
    ConcurrentHashMap<String, Pair<List<YouTubeRelatedEntity>, Long>>()
  private val discoveredChannelsCache =
    ConcurrentHashMap<String, Pair<List<DiscourseSeries>, Long>>()
  private val discoverySearchCursors = ConcurrentHashMap<String, Page?>()
  @Volatile private var kioskTrendingCache: Pair<List<DiscourseEpisode>, Long>? = null
  @Volatile private var forceRefreshRecsUntilMs: Long = 0L
  private val videoSubtitlesCache = ConcurrentHashMap<String, List<SubtitlesStream>>()
  private val videoCaptionUrlCache = ConcurrentHashMap<String, String>()
  private val videoStoryboardCache = ConcurrentHashMap<String, String>()
  private val videoHeatmapCache = ConcurrentHashMap<String, List<EpisodeHeatmapPoint>>()
  private val nextWatchCursors = ConcurrentHashMap<String, String?>()
  private val nextWatchItemsCache = ConcurrentHashMap<String, Pair<List<DiscourseEpisode>, Long>>()
  private val innerTubeSearchCursors = ConcurrentHashMap<String, String?>()
  @Volatile private var podcastHubCache: Pair<YouTubePodcastHubResult, Long>? = null
  @Volatile private var podcastHubCursor: String? = null
  @Volatile private var personalHomeFeedCursor: String? = null
  @Volatile private var cachedPersonalHomeChips: List<com.oshostream.app.data.model.YouTubeHomeChip> = emptyList()
  @Volatile private var activePersonalChipToken: String? = null
  @Volatile private var guestFeedSearchCursor: String? = null
  private val guestFeedSearchRotation = java.util.concurrent.atomic.AtomicInteger(0)
  private val videoChaptersCache = ConcurrentHashMap<String, List<DiscourseEpisode>>()
  private val detailCache = ConcurrentHashMap<String, SeriesDetailResult>()
  private val searchResultLruCache = ConcurrentHashMap<String, Pair<List<DiscourseSeries>, Long>>()
  private val richSearchPageLruCache =
    ConcurrentHashMap<String, Pair<YouTubeSearchPageResult, Long>>()
  private val inFlightStreamInfo = ConcurrentHashMap<String, CompletableDeferred<StreamInfo>>()
  private val inFlightMetaStreamInfo = ConcurrentHashMap<String, CompletableDeferred<StreamInfo>>()
  private val lastStreamWinnerByVideoId = ConcurrentHashMap<String, String>()

  companion object {
    const val PERSONAL_HOME_CACHE_KEY = "yt_personal_home_v1"
    const val PERSONAL_HOME_MIN_SECONDS = 120L
    const val PERSONAL_HOME_TIMEOUT_MS = 5_500L
    private const val PERSONAL_HOME_CACHE_TTL_MS = 6L * 60 * 60_000L

    /**
     * Soft spoken filter for items returned by the user's OWN authenticated YouTube Home
     * (`FEwhat_to_watch`): hides Shorts and pure music videos, while preserving news, shorter
     * talks (>= 2 min), and every real podcast/video YouTube recommended.
     */
    internal fun passesPersonalYouTubeSoftFilter(ep: DiscourseEpisode): Boolean {
      if (ep.title.isBlank()) return false
      if (ep.title.contains("#short", ignoreCase = true) || ep.title.contains("#shorts", ignoreCase = true)) {
        return false
      }
      if (looksLikeMusicPublic(ep.title, ep.seriesTitle)) return false
      if (ep.durationMs in 1L until (PERSONAL_HOME_MIN_SECONDS * 1_000L)) return false
      return true
    }

    /**
     * 80/20 YouTube-first blender: preserves YouTube's native recommendation order across the
     * primary feed, inserting 1 deduplicated Cadence boost item (followed channel upload or
     * `/next` seed pick) after every 4 YouTube Home items.
     */
    internal fun blendYouTubeFirst80_20(
      ytHome: List<DiscourseEpisode>,
      cadenceBoost: List<DiscourseEpisode>,
      targetLimit: Int,
    ): List<DiscourseEpisode> {
      if (ytHome.isEmpty()) return cadenceBoost.distinctBy { it.slug }.take(targetLimit)
      val out = ArrayList<DiscourseEpisode>(minOf(targetLimit, ytHome.size + cadenceBoost.size))
      val seen = HashSet<String>()
      var ytIdx = 0
      var boostIdx = 0
      while (out.size < targetLimit && (ytIdx < ytHome.size || boostIdx < cadenceBoost.size)) {
        var addedYtInBatch = 0
        while (addedYtInBatch < 4 && ytIdx < ytHome.size && out.size < targetLimit) {
          val ep = ytHome[ytIdx++]
          if (seen.add(ep.slug)) {
            out.add(ep)
            addedYtInBatch++
          }
        }
        while (boostIdx < cadenceBoost.size && out.size < targetLimit) {
          val ep = cadenceBoost[boostIdx++]
          if (seen.add(ep.slug)) {
            out.add(ep)
            break
          }
        }
        if (addedYtInBatch == 0 && ytIdx >= ytHome.size) break
      }
      return out
    }

    /**
     * Merges incoming series episodes with existing Room cache rows while preserving enriched
     * fields (`heatMarkersJson`, `storyboardSpec`) and skipping unchanged rows to avoid firing
     * `episode_cache_fts` DELETE+INSERT triggers on every re-sync.
     */
    internal fun mergeSeriesEpisodesForPersistence(
      seriesSlug: String,
      seriesTitle: String,
      incoming: List<DiscourseEpisode>,
      existingRows: Map<String, EpisodeCacheEntity>,
      nowMs: Long,
    ): List<EpisodeCacheEntity> {
      if (incoming.isEmpty()) return emptyList()
      val changed = ArrayList<EpisodeCacheEntity>(incoming.size)
      incoming.forEachIndexed { idx, ep ->
        val prev = existingRows[ep.slug]
        val candidate =
          EpisodeCacheEntity(
            slug = ep.slug,
            seriesSlug = seriesSlug,
            seriesTitle = seriesTitle,
            title = ep.title,
            episodeIndex = ep.index.takeIf { it > 0 } ?: (idx + 1),
            durationText = ep.durationText.ifBlank { prev?.durationText.orEmpty() },
            durationMs = ep.durationMs.takeIf { it > 0L } ?: (prev?.durationMs ?: 0L),
            audioUrl = ep.audioUrl,
            imageUrl = ep.imageUrl ?: prev?.imageUrl,
            description = ep.description.ifBlank { prev?.description.orEmpty() },
            language = ep.language,
            cachedAt = prev?.cachedAt ?: nowMs,
            audioBitrateKbps = prev?.audioBitrateKbps ?: 0,
            qualityScore = prev?.qualityScore ?: 0f,
            primaryGenreId = ep.primaryGenreId.ifBlank { prev?.primaryGenreId.orEmpty() },
            subGenresCsv =
              ep.subGenres.joinToString(",").ifBlank { prev?.subGenresCsv.orEmpty() },
            tagsCsv = ep.tags.joinToString(",").ifBlank { prev?.tagsCsv.orEmpty() },
            youtubeCategory = ep.youtubeCategory.ifBlank { prev?.youtubeCategory.orEmpty() },
            likeRatio = ep.likeRatio.takeIf { it > 0f } ?: (prev?.likeRatio ?: 0f),
            spokenFormat = ep.spokenFormat.ifBlank { prev?.spokenFormat.orEmpty() },
            sourceType = ep.sourceType.name,
            publishedDate = ep.publishedDate.ifBlank { prev?.publishedDate.orEmpty() },
            publishedEpochSec =
              prev?.publishedEpochSec?.takeIf { it > 0L } ?: (nowMs / 1000L - idx * 60L),
            channelAvatarUrl = ep.channelAvatarUrl ?: prev?.channelAvatarUrl,
            heatMarkersJson = prev?.heatMarkersJson.orEmpty(),
            storyboardSpec = prev?.storyboardSpec.orEmpty(),
          )
        if (prev == null || candidate != prev) {
          changed.add(candidate.copy(cachedAt = nowMs))
        }
      }
      return changed
    }

    private const val MIN_SPOKEN_SECONDS = 360L // 6 minutes: minimum spoken segment
    private const val MIN_PODCAST_DISCOVERY_SECONDS =
      1200L // 20 minutes: long-form Trending & discovery filter
    private const val MIN_AUDIOBOOK_SECONDS =
      2700L // 45 minutes: real human audiobooks (rejects 10m AI summaries)
    private const val STREAM_CACHE_TTL_MS = 2 * 60 * 60 * 1000L
    private const val HOME_BOOKS_CACHE_TTL_MS = 6 * 60 * 60 * 1000L
    private const val TRENDING_CACHE_TTL_MS = 2 * 60 * 60 * 1000L
    private const val CHANNEL_AVATAR_CACHE_TTL_MS = 24 * 60 * 60 * 1000L
    private const val CHANNEL_EPISODES_CACHE_TTL_MS = 2 * 60 * 60 * 1000L
    private const val DETAIL_DISK_TTL_MS = 6 * 60 * 60 * 1000L
    private const val SEARCH_LRU_TTL_MS = 5 * 60 * 1000L
    private const val CHANNEL_DELTA_STALE_MS = 20 * 60 * 1000L
    private const val CHANNEL_PRUNE_AGE_MS = 30L * 24 * 60 * 60 * 1000L
    private const val ABOUT_DISK_TTL_MS = 24 * 60 * 60 * 1000L

    private val MUSIC_BLOCK_TERMS =
      listOf(
        "official music video",
        "lyrical",
        "lyrics video",
        "full song",
        "video song",
        "audio song",
        "remix",
        "lofi",
        "lo-fi",
        "mashup",
        "jukebox",
        "unplugged song",
        "cover song",
        "ost",
        "karaoke",
        "dj mix",
      )

    private val SLOP_CLICKBAIT_TERMS =
      listOf(
        "ai voice",
        "ai audiobook",
        "text to speech",
        "tts ",
        "animated summary",
        "book summary in",
        "in 10 minutes",
        "story time ai",
        "kuku fm",
        "pocket fm",
        "seduce",
        "seduction",
        "dark psychology",
        "manipulation",
        "sigma male",
        "alpha male",
        "get rich fast",
        "billionaire secret",
        "make 2026",
        "make 2027",
        "make 2028",
        "3 steps to",
        "5 steps to",
        "hack your",
        "exposed!",
        "shocking!",
        "gone wrong",
        "secret trick",
        "viral shorts",
        "#shorts",
      )

    internal fun isSlopOrClickbait(
      title: String,
      channel: String = "",
      durationSec: Long = 0L,
      isAudiobookContext: Boolean = false,
      isTrustedTier0: Boolean = false,
      description: String = "",
      episodeCount: Int = 1,
      isSearchContext: Boolean = false,
    ): Boolean =
      isSlopOrClickbaitFiltered(
        title = title,
        channel = channel,
        durationSec = durationSec,
        isAudiobookContext = isAudiobookContext,
        allowHindiDiscourseClutter = false,
        isTrustedTier0 = isTrustedTier0,
        description = description,
        episodeCount = episodeCount,
        isSearchContext = isSearchContext,
      )

    internal fun isSlopOrClickbaitFiltered(
      title: String,
      channel: String = "",
      durationSec: Long = 0L,
      isAudiobookContext: Boolean = false,
      allowHindiDiscourseClutter: Boolean = false,
      isTrustedTier0: Boolean = false,
      description: String = "",
      episodeCount: Int = 1,
      isSearchContext: Boolean = false,
    ): Boolean {
      val eval =
        com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
          title = title,
          uploader = channel,
          description = description,
          durationMs = if (durationSec > 0L) durationSec * 1000L else 0L,
          episodeCount = episodeCount,
          isAudiobookContext = isAudiobookContext,
          isTrustedTier0 = isTrustedTier0,
          isSearchOrShowContext = isSearchContext,
        )
      if (eval.isHindiDiscourseClutter) return !allowHindiDiscourseClutter
      return !eval.isClean
    }

    internal fun looksLikeMusicPublic(title: String, channel: String): Boolean {
      val lowerTitle = title.lowercase()
      val lowerChannel = channel.lowercase()
      if (lowerChannel.endsWith("- topic") || lowerChannel.contains("vevo")) return true
      return MUSIC_BLOCK_TERMS.any { lowerTitle.contains(it) }
    }

    private val EXPIRE_PARAM_REGEX = Regex("[?&]expire=(\\d{9,12})")
    private val HTML_TAG_REGEX = Regex("<[^>]+>")
    private val NON_ALNUM_ASCII_REGEX = Regex("[^a-z0-9]")
    private val NON_ALNUM_INDIC_REGEX = Regex("[^a-z0-9\\u0900-\\u097F]")
    private val NON_ALNUM_INDIC_RUN_REGEX = Regex("[^a-z0-9\\u0900-\\u097f]+")
    private val TRIPLE_NEWLINE_REGEX = Regex("\n{3,}")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val ISO_DATE_REGEX = Regex("\\d{4}-\\d{2}-\\d{2}")
    private val RELATIVE_AGE_REGEX = Regex("(\\d+)\\s+(day|week|month|year)s?\\s+ago")
    private val YT_VIDEO_ID_BARE_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")
    private val YT_VIDEO_ID_V_REGEX = Regex("[?&]v=([a-zA-Z0-9_-]{11})")
    private val YT_VIDEO_ID_SHORT_REGEX = Regex("youtu\\.be/([a-zA-Z0-9_-]{11})")
    private val YT_VIDEO_ID_PATH_REGEX = Regex("/(?:shorts|live|embed)/([a-zA-Z0-9_-]{11})")
    private val YT_PLAYLIST_ID_REGEX = Regex("[?&]list=([a-zA-Z0-9_-]+)")
    private val YT_CHANNEL_HANDLE_REGEX = Regex("youtube\\.com/(@[a-zA-Z0-9._-]+)")
    private val YT_CHANNEL_ID_REGEX = Regex("youtube\\.com/channel/([a-zA-Z0-9_-]+)")
    private val YT_CHANNEL_CUSTOM_REGEX = Regex("youtube\\.com/c/([a-zA-Z0-9._-]+)")
    private val XTAG_LANG_REGEX = Regex("lang(?:%3d|=)([a-z]{2,3})")
    private val PAREN_SUFFIX_REGEX = Regex("\\s*\\(.*?\\)")
    private val DIGITS_REGEX = Regex("(\\d+)")
    private val EPISODE_TAG_REGEX =
      Regex("""\b(?:ep(?:isode)?|e)\s*#?\d+\b""", RegexOption.IGNORE_CASE)
    private val CAPTION_FMT_REGEX = Regex("fmt=[^&]+")
    private val CHAPTER_LINE_REGEX =
      Regex("""(?m)^\s*(?:[-•*\[]\s*)?(\d{1,2}:\d{2}(?::\d{2})?)\]?\s*[-–—|:.]?\s*(.+?)\s*$""")
    private val UPLOAD_DATE_FORMATTERS =
      listOf("MMM d, yyyy", "MMMM d, yyyy", "d MMM yyyy", "d MMMM yyyy").map {
        DateTimeFormatter.ofPattern(it, Locale.ENGLISH)
      }
    private val BOOK_BY_REGEX = Regex("\\s+by\\s+.+$", RegexOption.IGNORE_CASE)
    private val BOOK_PAREN_REGEX =
      Regex("\\((?:hindi|english|unabridged|full)[^)]*\\)", RegexOption.IGNORE_CASE)
    private val BOOK_AUDIOBOOK_REGEX =
      Regex(
        "\\b(?:full\\s+audiobook|hindi\\s+audiobook|english\\s+audiobook|audiobook|unabridged)\\b",
        RegexOption.IGNORE_CASE,
      )
    private val BOOK_NORM_REGEX = Regex("[^a-z0-9\\u0900-\\u097F|:]")

    private val HINGLISH_HINT_REGEX =
      Regex(
        """\b(hindi|hai|hain|kya|kyu|kyon|kaise|kahan|aur|samvad|charcha|parichay|jivan|jeevan|kahani|katha|geeta|gita|suno|bharat|chanakya|acharya|vivekananda|premchand|shamani|ranveer|allahbadia|lallantop|dostcast|sansad|sahitya)\b""",
        RegexOption.IGNORE_CASE,
      )

    internal fun detectSpokenLanguageHint(text: String): String {
      if (text.any { it in '\u0900'..'\u097F' }) return "hindi"
      return if (HINGLISH_HINT_REGEX.containsMatchIn(text)) "hindi" else "english"
    }

    /**
     * Filters raw `StreamInfo.getRelatedItems()` entries strictly into non-short, non-music, >=6m
     * spoken videos & playlists for persistent recommendation-graph storage.
     */
    internal fun filterRelatedSpokenInfoItems(
      sourceVideoId: String,
      items: List<InfoItem>,
      discoveredAt: Long = System.currentTimeMillis(),
      maxItems: Int = 24,
    ): List<YouTubeRelatedEntity> {
      val cleanSource =
        sourceVideoId.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
      val seenTargets = HashSet<String>()
      val out = mutableListOf<YouTubeRelatedEntity>()
      var rejectedStreamCount = 0
      for (item in items) {
        if (out.size >= maxItems) break
        when (item) {
          is StreamInfoItem -> {
            if (item.isShortFormContent || item.duration in 0 until MIN_SPOKEN_SECONDS) {
              rejectedStreamCount++
              continue
            }
            val title = item.name?.trim().orEmpty()
            val uploader = item.uploaderName?.trim().orEmpty()
            val chHandle = extractChannelHandleStatic(item.uploaderUrl)
            val isCurated = isCuratedHandle(chHandle)
            if (
              title.isBlank() ||
                isSlopOrClickbait(title, uploader, item.duration, isTrustedTier0 = isCurated)
            ) {
              rejectedStreamCount++
              continue
            }
            val vid =
              YT_VIDEO_ID_V_REGEX.find(item.url)?.groupValues?.get(1)
                ?: YT_VIDEO_ID_SHORT_REGEX.find(item.url)?.groupValues?.get(1)
                ?: continue
            if (vid == cleanSource || !seenTargets.add("ytv:$vid")) continue
            val thumb =
              selectCompactThumbnailUrl(item.thumbnails, 480)
                ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
            val avatar = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
            val relClass =
              OshoGenreClassifier.classify(
                title = title,
                description = item.shortDescription.orEmpty(),
                creatorName = uploader,
                durationMs = item.duration.coerceAtLeast(0L) * 1000L,
              )
            out.add(
              YouTubeRelatedEntity(
                edgeKey = "${cleanSource}_ytv:$vid",
                sourceVideoId = cleanSource,
                targetId = "ytv:$vid",
                targetType = "video",
                title = title,
                uploaderName = uploader.ifBlank { "YouTube Spoken" },
                uploaderHandle = chHandle,
                thumbUrl = thumb,
                avatarUrl = avatar,
                durationMs = item.duration.coerceAtLeast(0L) * 1000L,
                viewCount = item.viewCount.coerceAtLeast(0L),
                languageHint = detectSpokenLanguageHint("$title $uploader"),
                discoveredAt = discoveredAt,
                primaryGenreId =
                  if (relClass.primaryL2Id == "unclassified_low_confidence") ""
                  else relClass.primaryL2Id,
                tagsCsv = relClass.orderedSubGenres.joinToString(","),
              )
            )
          }
          is PlaylistInfoItem -> {
            val title = item.name?.trim().orEmpty()
            val uploader = item.uploaderName?.trim().orEmpty()
            if (title.isBlank() || isSlopOrClickbait(title, uploader)) continue
            val plId =
              YT_PLAYLIST_ID_REGEX.find(item.url)?.groupValues?.get(1) ?: continue
            if (!seenTargets.add("ytp:$plId")) continue
            val chHandle = extractChannelHandleStatic(item.uploaderUrl)
            val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
            val plClass =
              OshoGenreClassifier.classify(
                title = title,
                creatorName = uploader,
                episodeCount = item.streamCount.toInt().coerceAtLeast(1),
              )
            out.add(
              YouTubeRelatedEntity(
                edgeKey = "${cleanSource}_ytp:$plId",
                sourceVideoId = cleanSource,
                targetId = "ytp:$plId",
                targetType = "playlist",
                title = title,
                uploaderName = uploader.ifBlank { "Audiobook Series" },
                uploaderHandle = chHandle,
                thumbUrl = thumb,
                avatarUrl = null,
                durationMs = item.streamCount.coerceAtLeast(1L),
                viewCount = 0L,
                languageHint = detectSpokenLanguageHint("$title $uploader"),
                discoveredAt = discoveredAt,
                primaryGenreId = plClass.primaryL2Id,
                tagsCsv = plClass.orderedSubGenres.joinToString(","),
              )
            )
          }
          else -> Unit
        }
      }
      // Negative Co-Occurrence Pruning: if the related sidebar is heavily contaminated (>=4
      // rejects),
      // drop unverified uploaders from this batch and retain only Tier-0 curated targets.
      if (rejectedStreamCount >= 4 && out.isNotEmpty()) {
        val pruned = out.filter { isCuratedHandle(it.uploaderHandle) }
        if (pruned.isNotEmpty()) return pruned
        if (rejectedStreamCount > out.size * 2) return emptyList()
      }
      return out
    }

    internal fun selectCompactThumbnailUrl(
      thumbnails: List<org.schabi.newpipe.extractor.Image>?,
      preferredMaxWidth: Int = 720,
    ): String? {
      val valid = thumbnails.orEmpty().filter { !it.url.isNullOrBlank() }
      if (valid.isEmpty()) return null
      // Prefer true 16:9 thumbnails (mqdefault 320x180, hq720 1280x720) over 4:3 letterboxed
      // hqdefault/sddefault
      val sixteenNine =
        valid.filter { img ->
          val url = img.url.lowercase()
          val isLetterboxed4x3 =
            url.contains("/hqdefault.") || url.contains("/sddefault.") || url.contains("/default.")
          val aspectOk =
            img.height <= 0 ||
              img.width <= 0 ||
              kotlin.math.abs((img.width.toFloat() / img.height.toFloat()) - 1.7777f) < 0.16f
          !isLetterboxed4x3 && aspectOk
        }
      val pool = sixteenNine.ifEmpty { valid }
      val chosen =
        pool.filter { it.width in 300..preferredMaxWidth }.maxByOrNull { it.width }
          ?: pool
            .filter { it.width > 0 }
            .minByOrNull { kotlin.math.abs(it.width - preferredMaxWidth) }
          ?: pool.lastOrNull()
      val raw = chosen?.url?.trim()?.takeIf { it.isNotBlank() } ?: return null
      return if (raw.startsWith("//")) "https:$raw" else raw
    }

    private fun extractChannelHandleStatic(url: String?): String? {
      if (url.isNullOrBlank()) return null
      YT_CHANNEL_HANDLE_REGEX.find(url)?.let {
        return it.groupValues[1]
      }
      YT_CHANNEL_ID_REGEX.find(url)?.let {
        return it.groupValues[1]
      }
      YT_CHANNEL_CUSTOM_REGEX.find(url)?.let {
        return "c/${it.groupValues[1]}"
      }
      return null
    }

    // Zero hardcoded anchor channels; discovery populates dynamically via Search, iTunes/RSS,
    // LibriVox, Internet Archive & user-followed channels.
    val CURATED_CHANNELS: List<CuratedSpokenChannel> = emptyList()

    private val CURATED_HANDLE_SET: Set<String> by lazy {
      CURATED_CHANNELS.flatMap {
          listOfNotNull(
            it.channelHandleOrId.lowercase(),
            it.channelId.takeIf { id -> id.isNotBlank() }?.lowercase(),
          )
        }
        .toSet()
    }

    private val KNOWN_ROLE_HINTS: Map<String, ChannelRole> = emptyMap()

    private val CURATED_ROLE_BY_HANDLE: Map<String, ChannelRole> by lazy {
      buildMap {
        putAll(KNOWN_ROLE_HINTS)
        CURATED_CHANNELS.forEach { ch ->
          put(ch.channelHandleOrId.lowercase(), ch.role)
          if (ch.channelId.isNotBlank()) put(ch.channelId.lowercase(), ch.role)
        }
      }
    }

    private val CURATED_UCID_BY_HANDLE: Map<String, String> by lazy {
      CURATED_CHANNELS.mapNotNull { ch ->
          ch.channelId
            .takeIf { it.startsWith("UC") && it.length == 24 }
            ?.let { ch.channelHandleOrId.lowercase() to it }
        }
        .toMap()
    }

    private val CURATED_CANONICAL_ALIAS_MAP: Map<String, String> by lazy {
      buildMap {
        CURATED_CHANNELS.forEach { ch ->
          val canon = ch.channelHandleOrId.lowercase()
          put(canon, canon)
          if (ch.channelId.isNotBlank()) put(ch.channelId.lowercase(), canon)
          val normTitle = ch.title.lowercase().replace(NON_ALNUM_INDIC_REGEX, "")
          if (normTitle.length >= 4) put("name:$normTitle", canon)
        }
      }
    }

    /**
     * Resolves any @handle, UC... channelId, ytch: slug, or channel title to one canonical key so
     * the same creator never appears twice under @handle vs UC... vs RSS feed.
     */
    fun canonicalChannelKey(handleOrId: String?, title: String = ""): String {
      val cleanId = handleOrId?.trim()?.removePrefix("ytch:")?.lowercase().orEmpty()
      if (cleanId.isNotBlank()) {
        CURATED_CANONICAL_ALIAS_MAP[cleanId]?.let {
          return it
        }
      }
      val cleanTitle =
        com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(title)
          .lowercase()
          .replace(NON_ALNUM_INDIC_REGEX, "")
      if (cleanTitle.length >= 4) {
        CURATED_CANONICAL_ALIAS_MAP["name:$cleanTitle"]?.let {
          return it
        }
        return "name:$cleanTitle"
      }
      return cleanId
    }

    fun resolveCuratedUcId(handleOrId: String?): String? {
      val clean = handleOrId?.trim()?.removePrefix("ytch:").orEmpty()
      if (clean.startsWith("UC") && clean.length == 24) return clean
      return CURATED_UCID_BY_HANDLE[clean.lowercase()]
    }

    fun uulfPlaylistIdForUcId(ucId: String): String? =
      if (ucId.startsWith("UC") && ucId.length == 24) "UULF${ucId.substring(2)}" else null

    fun channelRoleForHandle(handleOrSlug: String?): ChannelRole? {
      val clean = handleOrSlug?.trim()?.removePrefix("ytch:")?.lowercase().orEmpty()
      return if (clean.isBlank()) null else CURATED_ROLE_BY_HANDLE[clean]
    }

    fun podcasterChannelsForLanguage(language: String): List<CuratedSpokenChannel> {
      val lang = language.lowercase()
      return CURATED_CHANNELS.filter { cur ->
        cur.role == ChannelRole.PODCASTER &&
          (lang == "all" ||
            lang == "channels" ||
            lang == "browse" ||
            cur.language.equals(lang, true))
      }
    }

    fun discourseChannelsForLanguage(language: String): List<CuratedSpokenChannel> {
      val lang = language.lowercase()
      return CURATED_CHANNELS.filter { cur ->
        cur.role == ChannelRole.DISCOURSE &&
          (lang != "hindi" && lang != "english" || cur.language.equals(lang, true))
      }
    }

    fun isCuratedHandle(handleOrSlug: String?): Boolean {
      val clean = handleOrSlug?.trim()?.removePrefix("ytch:")?.lowercase().orEmpty()
      return clean.isNotBlank() && clean in CURATED_HANDLE_SET
    }

    // Minimal 2-item offline fallback only; live books populate dynamically via LibriVox, Archive &
    // Search.
    val CURATED_AUDIOBOOKS =
      listOf(
        CuratedAudiobookEntry(
          id = "meditations_en",
          title = "Meditations — Marcus Aurelius (Unabridged)",
          authorOrChannel = "Marcus Aurelius • Full Classic Audiobook",
          language = "english",
          query = "meditations marcus aurelius full audiobook unabridged",
        ),
        CuratedAudiobookEntry(
          id = "godaan_hi",
          title = "Godaan — Munshi Premchand (Hindi)",
          authorOrChannel = "Munshi Premchand • Classic Sahitya Audiobook",
          language = "hindi",
          query = "munshi premchand godaan full audiobook hindi",
        ),
      )

    fun curatedAudiobooksForLanguage(language: String): List<DiscourseSeries> {
      val lang = language.lowercase()
      val filtered =
        CURATED_AUDIOBOOKS.filter { entry ->
          lang == "all" || lang == "audiobooks" || entry.language.equals(lang, true)
        }
      // Interleave Hindi and English entries neatly when viewing All
      val ordered =
        if (lang == "all" || lang == "audiobooks") {
          val hi = filtered.filter { it.language == "hindi" }
          val en = filtered.filter { it.language == "english" }
          buildList {
            val max = maxOf(hi.size, en.size)
            for (i in 0 until max) {
              hi.getOrNull(i)?.let { add(it) }
              en.getOrNull(i)?.let { add(it) }
            }
          }
        } else filtered

      return ordered.map { entry ->
        DiscourseSeries(
          slug = "yts:${entry.language}:${entry.id}:${entry.query}",
          title = entry.title,
          language = "${entry.language.replaceFirstChar { it.uppercase() }} • Audiobook",
          episodeCount = 1,
          imageUrl = null,
          sourceType = ContentSource.YOUTUBE_PLAYLIST,
          channelId = null,
          channelName = entry.authorOrChannel,
        )
      }
    }

    fun isYouTubeSlug(slug: String): Boolean =
      slug.startsWith("ytv:") ||
        slug.startsWith("ytv_orig:") ||
        slug.startsWith("ytp:") ||
        slug.startsWith("ytch:") ||
        slug.startsWith("ytc_ep:") ||
        slug.startsWith("yts:")

    internal fun isDubbedOrDescriptive(stream: AudioStream): Boolean {
      if (
        stream.audioTrackType == AudioTrackType.DUBBED ||
          stream.audioTrackType == AudioTrackType.DESCRIPTIVE
      ) {
        return true
      }
      val isAutoGen = runCatching { stream.itagItem?.isAutoGenerated == true }.getOrDefault(false)
      if (isAutoGen) return true
      val name = stream.audioTrackName?.lowercase(Locale.ENGLISH) ?: ""
      if (name.contains("dubbed") || name.contains("descriptive")) return true
      val urlLower = stream.content?.lowercase(Locale.ENGLISH) ?: ""
      return urlLower.contains("acont=dubbed") || urlLower.contains("acont%3ddubbed")
    }

    private fun parseTrackMetadata(stream: AudioStream): TrackMeta {
      val urlLower = stream.content?.lowercase(Locale.ENGLISH) ?: ""
      val hasDubbedXtag = urlLower.contains("acont=dubbed") || urlLower.contains("acont%3ddubbed")
      val hasOrigXtag = urlLower.contains("acont=original") || urlLower.contains("acont%3doriginal")
      val trackIdSuffix = stream.audioTrackId?.substringAfter('.', "") ?: ""
      val isAutoGen = runCatching { stream.itagItem?.isAutoGenerated == true }.getOrDefault(false)
      val nameLower = stream.audioTrackName?.lowercase(Locale.ENGLISH) ?: ""

      val isDescriptive =
        stream.audioTrackType == AudioTrackType.DESCRIPTIVE ||
          trackIdSuffix == "2" ||
          nameLower.contains("descriptive")
      val isDubbed =
        !isDescriptive &&
          (stream.audioTrackType == AudioTrackType.DUBBED ||
            trackIdSuffix == "3" ||
            isAutoGen ||
            hasDubbedXtag ||
            nameLower.contains("dubbed"))
      val isAutoDubbed = isDubbed && (isAutoGen || nameLower.contains("auto"))
      val isExplicitOriginal =
        !isDubbed &&
          !isDescriptive &&
          (stream.audioTrackType == AudioTrackType.ORIGINAL ||
            trackIdSuffix == "4" ||
            hasOrigXtag ||
            nameLower.contains("original"))
      val isSecondary =
        !isDubbed &&
          !isDescriptive &&
          !isExplicitOriginal &&
          (stream.audioTrackType == AudioTrackType.SECONDARY || trackIdSuffix == "1")

      val xtagLang = XTAG_LANG_REGEX.find(urlLower)?.groupValues?.getOrNull(1)
      val idLang =
        stream.audioTrackId
          ?.substringBefore('.')
          ?.substringBefore('-')
          ?.lowercase(Locale.ENGLISH)
          ?.takeIf { it.length in 2..3 && it.all(Char::isLetter) }
      val localeLang =
        stream.audioLocale?.language?.lowercase(Locale.ENGLISH)?.takeIf {
          it.isNotBlank() && it != "und"
        }
      val lang = localeLang ?: idLang ?: xtagLang ?: "orig"

      val tier =
        when {
          isExplicitOriginal -> 0
          !isDubbed && !isDescriptive && !isSecondary -> 1
          isSecondary -> 2
          isDubbed && !isAutoDubbed -> 3
          isAutoDubbed -> 4
          else -> 5
        }
      val kind =
        when (tier) {
          0 -> "orig"
          1 -> "native"
          2 -> "sec"
          3 -> "dub"
          4 -> "autodub"
          else -> "desc"
        }
      return TrackMeta(
        trackKey = "${lang}_${kind}",
        languageCode = lang,
        isOriginal = tier <= 1,
        isAutoDubbed = isAutoDubbed,
        isDubbed = isDubbed,
        isDescriptive = isDescriptive,
        tier = tier,
      )
    }

    private data class TrackMeta(
      val trackKey: String,
      val languageCode: String,
      val isOriginal: Boolean,
      val isAutoDubbed: Boolean,
      val isDubbed: Boolean,
      val isDescriptive: Boolean,
      val tier: Int,
    )

    private fun streamBitrateBps(s: AudioStream, fallbackBps: Int = 128_000): Int {
      val raw = s.bitrate.takeIf { it >= 2_000 } ?: s.averageBitrate.takeIf { it > 0 } ?: s.bitrate
      return YouTubeStreamResolver.normalizeBitrateBps(raw, fallbackBps)
    }

    private fun pickStreamQuality(pool: List<AudioStream>, dataSaver: Boolean): AudioStream? {
      if (pool.isEmpty()) return null
      if (dataSaver) {
        val efficient =
          pool
            .filter { streamBitrateBps(it) in 48_000..145_000 }
            .sortedByDescending { it.format?.suffix.equals("m4a", ignoreCase = true) }
            .maxByOrNull { streamBitrateBps(it) }
        if (efficient != null) return efficient
        return pool.minByOrNull { streamBitrateBps(it) }
      }
      // High-craft HQ selection: unlock 256 kbps Premium streams and prefer 160 kbps 48kHz Opus
      // over legacy 128 kbps M4A for richer studio clarity and transient headroom.
      return pool.maxByOrNull { s ->
        val br = streamBitrateBps(s)
        val isOpus =
          s.format?.suffix.equals("webm", ignoreCase = true) ||
            s.format?.name?.contains("opus", ignoreCase = true) == true
        val codecBonus = if (isOpus) 20_000 else 0
        br + codecBonus
      }
    }

    internal fun extractAudioTrackOptions(
      streams: List<AudioStream>,
      dataSaver: Boolean = false,
      durationMs: Long = 0L,
    ): List<AudioTrackOption> {
      val playable = streams.filter { !it.content.isNullOrBlank() }
      if (playable.isEmpty()) return emptyList()

      val grouped = linkedMapOf<String, Pair<TrackMeta, MutableList<AudioStream>>>()
      for (stream in playable) {
        val meta = parseTrackMetadata(stream)
        val bucket = grouped.getOrPut(meta.trackKey) { meta to mutableListOf() }
        bucket.second.add(stream)
      }

      return grouped.values
        .sortedWith(
          compareBy<Pair<TrackMeta, MutableList<AudioStream>>> { it.first.tier }
            .thenBy {
              when (it.first.languageCode) {
                "orig" -> 0
                "en" -> 1
                "hi" -> 2
                else -> 3
              }
            }
            .thenBy { it.first.languageCode }
        )
        .mapNotNull { (meta, bucket) ->
          val chosen = pickStreamQuality(bucket, dataSaver) ?: return@mapNotNull null
          val url = chosen.content ?: return@mapNotNull null
          val langDisplay =
            if (meta.languageCode != "orig") {
              Locale.forLanguageTag(meta.languageCode)
                .getDisplayLanguage(Locale.ENGLISH)
                .takeIf { it.isNotBlank() && !it.equals(meta.languageCode, ignoreCase = true) }
                ?.replaceFirstChar { it.uppercase() } ?: meta.languageCode.uppercase(Locale.ENGLISH)
            } else {
              chosen.audioTrackName
                ?.replace(PAREN_SUFFIX_REGEX, "")
                ?.replace("original", "", ignoreCase = true)
                ?.trim()
                ?.takeIf { it.isNotBlank() } ?: "Original"
            }
          val label =
            when {
              meta.isOriginal && meta.languageCode == "orig" -> "Original Audio"
              meta.isOriginal -> "$langDisplay (Original)"
              meta.isAutoDubbed -> "$langDisplay (AI Dubbed)"
              meta.isDescriptive -> "$langDisplay (Descriptive)"
              meta.isDubbed -> "$langDisplay (Dubbed)"
              else -> langDisplay
            }
          val codeBadge =
            if (meta.languageCode == "orig") {
              "ORIG"
            } else {
              meta.languageCode.uppercase(Locale.ENGLISH)
            }
          val shortBadge =
            when {
              meta.isOriginal -> "$codeBadge · Orig"
              meta.isDubbed -> "$codeBadge · Dub"
              meta.isDescriptive -> "$codeBadge · AD"
              else -> codeBadge
            }
          val suffix = chosen.format?.suffix?.lowercase()
          val mimeType =
            when (suffix) {
              "webm" -> "audio/webm"
              "mp3" -> "audio/mpeg"
              else -> "audio/mp4"
            }
          val codecs =
            chosen.codec?.takeIf { it.isNotBlank() }
              ?: if (mimeType == "audio/webm") "opus" else "mp4a.40.2"
          val bitrateBps = streamBitrateBps(chosen)
          val rungCandidates =
            bucket.mapNotNull { candidate ->
              val candUrl = candidate.content?.takeIf { it.startsWith("http", ignoreCase = true) }
                ?: return@mapNotNull null
              val cSuffix = candidate.format?.suffix?.lowercase()
              val cMime =
                when (cSuffix) {
                  "webm" -> "audio/webm"
                  "mp3" -> "audio/mpeg"
                  else -> "audio/mp4"
                }
              val cCodecs =
                candidate.codec?.takeIf { it.isNotBlank() }
                  ?: if (cMime == "audio/webm") "opus" else "mp4a.40.2"
              val cBr = streamBitrateBps(candidate)
              AudioAbrRung(
                itag = candidate.itag,
                streamUrl = candUrl,
                mimeType = cMime,
                codecs = cCodecs,
                bitrateBps = cBr,
                initStart = candidate.initStart,
                initEnd = candidate.initEnd,
                indexStart = candidate.indexStart,
                indexEnd = candidate.indexEnd,
              )
            }
          val rungs =
            YouTubeStreamResolver.buildSameContainerAudioRungs(
              chosenMimeType = mimeType,
              chosenCodecs = codecs,
              candidates = rungCandidates,
              maxBitrateBps = if (dataSaver) 145_000 else Int.MAX_VALUE,
            )
          AudioTrackOption(
            trackKey = meta.trackKey,
            label = label,
            shortBadge = shortBadge,
            languageCode = meta.languageCode,
            isOriginal = meta.isOriginal,
            isAutoDubbed = meta.isAutoDubbed,
            streamUrl = url,
            mimeType = mimeType,
            codecs = codecs,
            bitrateBps = bitrateBps,
            initStart = chosen.initStart,
            initEnd = chosen.initEnd,
            indexStart = chosen.indexStart,
            indexEnd = chosen.indexEnd,
            durationMs = durationMs,
            abrRungs = rungs,
          )
        }
        .let { YouTubeStreamResolver.prioritizeOriginalAudioTracks(it) }
    }

    internal fun filterOriginalAudioStreams(streams: List<AudioStream>): List<AudioStream> {
      val playable = streams.filter { !it.content.isNullOrBlank() }
      if (playable.isEmpty()) return emptyList()
      val withMeta = playable.map { it to parseTrackMetadata(it) }
      val minTier = withMeta.minOf { it.second.tier }
      if (minTier <= 2) {
        return withMeta.filter { it.second.tier == minTier }.map { it.first }
      }
      val fallbackEnOrHi =
        withMeta
          .filter { it.second.languageCode == "en" || it.second.languageCode == "hi" }
          .map { it.first }
      return fallbackEnOrHi.ifEmpty { playable }
    }

    internal fun pickBestAudioStream(
      streams: List<AudioStream>,
      dataSaver: Boolean = false,
    ): AudioStream? {
      return pickStreamQuality(filterOriginalAudioStreams(streams), dataSaver)
    }

    @Volatile private var cachedHwVp9Support: Boolean? = null

    internal fun extractMuxedAudioFallbackTracks(
      videoStreams: List<org.schabi.newpipe.extractor.stream.VideoStream>,
      dataSaver: Boolean = false,
      durationMs: Long = 0L,
    ): List<AudioTrackOption> {
      val playable =
        videoStreams.filter {
          val u = it.content.orEmpty()
          u.startsWith("http", ignoreCase = true)
        }
      if (playable.isEmpty()) return emptyList()
      fun effectiveHeight(vs: org.schabi.newpipe.extractor.stream.VideoStream): Int =
        vs.height.takeIf { it > 0 }
          ?: DIGITS_REGEX.find(vs.resolution.orEmpty())?.groupValues?.getOrNull(1)?.toIntOrNull()
          ?: 0
      val chosen =
        if (dataSaver) {
          playable.minByOrNull { effectiveHeight(it).coerceAtLeast(144) }
        } else {
          playable
            .filter { effectiveHeight(it) in 240..720 }
            .sortedByDescending { it.format?.suffix?.equals("mp4", ignoreCase = true) == true }
            .minByOrNull { kotlin.math.abs(effectiveHeight(it) - 360) } ?: playable.firstOrNull()
        } ?: return emptyList()
      val url = chosen.content ?: return emptyList()
      val suffix = chosen.format?.suffix?.lowercase()
      val mimeType = if (suffix == "webm") "video/webm" else "video/mp4"
      return listOf(
        AudioTrackOption(
          trackKey = "t0_orig",
          label = "Standard Audio (Muxed)",
          shortBadge = "ORIG",
          languageCode = "orig",
          isOriginal = true,
          isAutoDubbed = false,
          streamUrl = url,
          mimeType = mimeType,
          codecs = if (mimeType == "video/webm") "opus" else "mp4a.40.2",
          bitrateBps = if (dataSaver) 96_000 else 128_000,
          initStart = -1,
          initEnd = -1,
          indexStart = -1,
          indexEnd = -1,
          durationMs = durationMs,
        )
      )
    }

    internal fun supportsHardwareVp9(): Boolean {
      cachedHwVp9Support?.let {
        return it
      }
      val supported =
        runCatching {
            val codecs =
              android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos
            val vp9Decoders =
              codecs.filter { info ->
                !info.isEncoder &&
                  info.supportedTypes.any { it.equals("video/x-vnd.on2.vp9", ignoreCase = true) }
              }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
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

    internal fun extractVideoTrackOptions(
      videoOnlyStreams: List<VideoStream>,
      durationMs: Long = 0L,
      include240p: Boolean = false,
    ): List<VideoTrackOption> {
      val baseValid =
        videoOnlyStreams.filter { vs ->
          !vs.content.isNullOrBlank() &&
            vs.height in 240..2160 &&
            vs.initStart >= 0 &&
            vs.initEnd > vs.initStart &&
            vs.indexStart > vs.initEnd &&
            vs.indexEnd > vs.indexStart
        }
      val valid =
        if (include240p) baseValid
        else baseValid.filter { it.height >= 360 }.ifEmpty { baseValid }
      if (valid.isEmpty()) return emptyList()

      fun toTrackOption(best: VideoStream, forceWebm: Boolean): VideoTrackOption {
        val codecStr =
          best.codec?.takeIf { it.isNotBlank() } ?: if (forceWebm) "vp9" else "avc1.4d401f"
        val isWebm =
          forceWebm ||
            best.format?.suffix.equals("webm", ignoreCase = true) ||
            codecStr.startsWith("vp", ignoreCase = true) ||
            codecStr.startsWith("av01", ignoreCase = true)
        val mime = if (isWebm) "video/webm" else "video/mp4"
        val w = if (best.width > 0) best.width else (best.height * 16) / 9
        val fps = best.fps.coerceIn(24, 60)
        val br =
          best.bitrate.takeIf { it > 0 }
            ?: when {
              best.height >= 2160 -> 14_000_000
              best.height >= 1440 -> 8_000_000
              best.height >= 1080 -> 3_800_000
              best.height >= 720 -> 1_850_000
              best.height >= 480 -> 850_000
              else -> 420_000
            }
        val resLabel =
          if (fps >= 48 && best.height >= 720) "${best.height}p$fps" else "${best.height}p"
        return VideoTrackOption(
          itag = best.itag,
          resolutionLabel = resLabel,
          width = w,
          height = best.height,
          fps = fps,
          bitrateBps = br,
          mimeType = mime,
          codecs = codecStr,
          streamUrl = best.content,
          initStart = best.initStart,
          initEnd = best.initEnd,
          indexStart = best.indexStart,
          indexEnd = best.indexEnd,
          durationMs = durationMs,
        )
      }

      // Build uniform per-container ABR ladders: prefer strict VP9 WebM (never mix AV1 into
      // the same AdaptationSet) when hardware VP9 is supported across >= 3 heights, else H.264 MP4.
      val byHeight = valid.groupBy { it.height }
      val heights = byHeight.keys.sorted()

      val webmPool =
        if (supportsHardwareVp9()) {
          heights.mapNotNull { h ->
            val pool =
              byHeight[h].orEmpty().filter {
                val fmt = it.format?.suffix?.lowercase()
                val cdc = it.codec?.lowercase().orEmpty()
                (fmt == "webm" || cdc.startsWith("vp")) &&
                  !cdc.startsWith("av01") &&
                  (cdc.isBlank() || cdc.startsWith("vp"))
              }
            pool
              .maxByOrNull { it.fps * 10_000_000L + it.bitrate }
              ?.let { toTrackOption(it, forceWebm = true) }
          }
        } else {
          emptyList()
        }

      val mp4Pool =
        heights.mapNotNull { h ->
          val pool =
            byHeight[h].orEmpty().filter {
              val fmt = it.format?.suffix?.lowercase()
              val cdc = it.codec?.lowercase().orEmpty()
              !cdc.startsWith("av01") &&
                !cdc.startsWith("vp") &&
                (fmt == "mp4" || fmt == "m4v" || cdc.startsWith("avc") || cdc.contains("h264")) &&
                (cdc.isBlank() || cdc.startsWith("avc") || cdc.contains("h264"))
            }
          pool
            .maxByOrNull { it.fps * 10_000_000L + it.bitrate }
            ?.let { toTrackOption(it, forceWebm = false) }
        }

      val webmMaxH = webmPool.maxOfOrNull { it.height } ?: 0
      val mp4MaxH = mp4Pool.maxOfOrNull { it.height } ?: 0
      return when {
        webmPool.size >= 3 || (webmPool.size >= 2 && webmMaxH > mp4MaxH) -> webmPool
        mp4Pool.isNotEmpty() -> mp4Pool
        else -> webmPool
      }
    }
  }

  fun warmupInBackground() {
    graphIoScope.launch {
      // Only initialize NewPipe on IO; never auto-mint BotGuard poToken via WebView at startup
      // because cold-starting Chromium on Looper.getMainLooper() causes multi-second UI freezes.
      runCatching { ensureInit() }
    }
  }

  private fun ensureInit() {
    if (initialized) return
    synchronized(this) {
      if (!initialized) {
        NewPipe.init(OkHttpNewPipeDownloader(httpClient, sessionManager))
        initialized = true
      }
    }
    graphIoScope.launch { runCatching { sessionManager.getOrFetchVisitorData() } }
  }

  fun getCachedChannelAvatar(handleOrId: String): String? =
    channelAvatarCache[handleOrId]?.first ?: prefs?.getCachedChannelAvatar(handleOrId)

  suspend fun resolveChannelAvatar(handleOrId: String, fallbackTitle: String? = null): String? =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val cached = channelAvatarCache[handleOrId]
      if (
        cached != null &&
          !cached.first.isNullOrBlank() &&
          now - cached.second < CHANNEL_AVATAR_CACHE_TTL_MS
      ) {
        return@withContext cached.first
      }
      val directUrl =
        runCatching {
            ensureInit()
            val info = ChannelInfo.getInfo(ServiceList.YouTube, handleToChannelUrl(handleOrId))
            info.id
              ?.takeIf { it.startsWith("UC") }
              ?.let { prefs?.setCachedChannelUcId(handleOrId, it) }
            selectCompactThumbnailUrl(info.avatars, 240)?.takeIf { it.isNotBlank() }
          }
          .getOrNull()

      val resolvedUrl =
        directUrl
          ?: runCatching {
              ensureInit()
              val yt = ServiceList.YouTube
              val searchName =
                fallbackTitle?.takeIf { it.isNotBlank() }
                  ?: handleOrId.removePrefix("@").replace(".", " ")
              val qh = yt.searchQHFactory.fromQuery(searchName, listOf("channels"), "")
              val chItem =
                SearchInfo.getInfo(yt, qh)
                  .relatedItems
                  .filterIsInstance<ChannelInfoItem>()
                  .firstOrNull()
              selectCompactThumbnailUrl(chItem?.thumbnails, 240)
            }
            .getOrNull()

      if (!resolvedUrl.isNullOrBlank()) {
        channelAvatarCache[handleOrId] = resolvedUrl to now
        prefs?.setCachedChannelAvatar(handleOrId, resolvedUrl)
      }
      resolvedUrl ?: prefs?.getCachedChannelAvatar(handleOrId)
    }

  suspend fun resolveChannelHandleForQuery(creatorName: String): String? =
    withContext(Dispatchers.IO) {
      val clean = creatorName.trim()
      if (clean.length < 2) return@withContext null
      val normTarget = clean.lowercase().replace(NON_ALNUM_ASCII_REGEX, "")
      CURATED_CHANNELS.firstOrNull { cur ->
          val hNorm =
            cur.channelHandleOrId.removePrefix("@").lowercase().replace(NON_ALNUM_ASCII_REGEX, "")
          val tNorm = cur.title.lowercase().replace(NON_ALNUM_ASCII_REGEX, "")
          hNorm == normTarget ||
            tNorm == normTarget ||
            tNorm.contains(normTarget) ||
            normTarget.contains(hNorm)
        }
        ?.let {
          return@withContext it.channelHandleOrId
        }

      runCatching {
          dao
            ?.searchDiscoveredChannels(clean, 5)
            ?.firstOrNull { dc ->
              val dn = dc.channelName.lowercase().replace(NON_ALNUM_ASCII_REGEX, "")
              val hn =
                dc.channelHandle.removePrefix("@").lowercase().replace(NON_ALNUM_ASCII_REGEX, "")
              dn == normTarget ||
                hn == normTarget ||
                dn.contains(normTarget) ||
                normTarget.contains(dn)
            }
            ?.channelHandle
        }
        .getOrNull()
        ?.let {
          return@withContext it
        }

      networkGate.withPermit {
        runCatching {
            ensureInit()
            val yt = ServiceList.YouTube
            val qh = yt.searchQHFactory.fromQuery(clean, listOf("channels"), "")
            val chItems =
              SearchInfo.getInfo(yt, qh).relatedItems.filterIsInstance<ChannelInfoItem>()
            val ch =
              chItems.firstOrNull { item ->
                val itemNorm = item.name.orEmpty().lowercase().replace(NON_ALNUM_ASCII_REGEX, "")
                itemNorm.isNotBlank() &&
                  (itemNorm == normTarget ||
                    itemNorm.contains(normTarget) ||
                    normTarget.contains(itemNorm))
              } ?: chItems.firstOrNull()
            extractChannelHandle(ch?.url)
          }
          .getOrNull()
      }
    }

  suspend fun searchSpokenEpisodesForCreator(
    creatorName: String,
    channelHandle: String? = null,
    excludeSlugs: Set<String> = emptySet(),
    limit: Int = 14,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val clean = creatorName.trim()
      if (clean.length < 2) return@withContext emptyList()
      val normTarget = clean.lowercase().replace(NON_ALNUM_ASCII_REGEX, "")
      val cleanHandle = channelHandle?.trim()?.removePrefix("ytch:")?.takeIf { it.isNotBlank() }
      val handleNorm = cleanHandle?.removePrefix("@")?.lowercase()?.replace(NON_ALNUM_ASCII_REGEX, "")
      networkGate.withPermit {
        runCatching {
            ensureInit()
            val yt = ServiceList.YouTube
            val qh = yt.searchQHFactory.fromQuery("$clean full podcast talk", listOf("videos"), "")
            SearchInfo.getInfo(yt, qh)
              .relatedItems
              .filterIsInstance<StreamInfoItem>()
              .filter { item ->
                if (item.isShortFormContent || item.duration in 1L..59L) return@filter false
                val title = item.name.orEmpty()
                val uploader = item.uploaderName.orEmpty()
                if (looksLikeMusicPublic(title, uploader)) return@filter false
                val itemHandle = extractChannelHandle(item.uploaderUrl)
                val itemHandleNorm =
                  itemHandle?.removePrefix("@")?.lowercase()?.replace(NON_ALNUM_ASCII_REGEX, "")
                val uploaderNorm = uploader.lowercase().replace(NON_ALNUM_ASCII_REGEX, "")
                val matchesCreator =
                  (!handleNorm.isNullOrBlank() && itemHandleNorm == handleNorm) ||
                    (normTarget.length >= 4 &&
                      (uploaderNorm == normTarget ||
                        uploaderNorm.contains(normTarget) ||
                        normTarget.contains(uploaderNorm)))
                matchesCreator
              }
              .mapIndexedNotNull { idx, item ->
                val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                val slug = "ytv:$vid"
                if (slug in excludeSlugs) return@mapIndexedNotNull null
                val durMs = item.duration.coerceAtLeast(0L) * 1000L
                val itemHandle = extractChannelHandle(item.uploaderUrl) ?: cleanHandle
                val uploaderName = item.uploaderName?.takeIf { it.isNotBlank() } ?: clean
                val thumb =
                  selectCompactThumbnailUrl(item.thumbnails, 480)
                    ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                DiscourseEpisode(
                  slug = slug,
                  seriesSlug = itemHandle?.let { "ytch:$it" } ?: "ytv:$vid",
                  seriesTitle = uploaderName,
                  title = item.name ?: "Episode ${idx + 1}",
                  index = idx + 1,
                  durationText = formatMsText(durMs),
                  durationMs = durMs,
                  audioUrl = slug,
                  imageUrl = thumb,
                  description = item.shortDescription.orEmpty(),
                  language = detectSpokenLanguageHint("${item.name} $uploaderName"),
                  sourceType = ContentSource.YOUTUBE_CHANNEL,
                  publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
                  channelAvatarUrl =
                    selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                      ?: itemHandle?.let { getCachedChannelAvatar(it) },
                  creatorHandle = itemHandle.orEmpty(),
                )
              }
              .distinctBy { it.slug }
              .take(limit)
          }
          .getOrDefault(emptyList())
      }
    }

  private val networkGate = Semaphore(6)

  fun hasWarmStream(videoIdOrSlug: String, dataSaver: Boolean = false): Boolean {
    val videoId =
      extractVideoId(videoIdOrSlug)
        ?: videoIdOrSlug
          .removePrefix("ytv_t:")
          .removePrefix("ytv_orig:")
          .removePrefix("ytv:")
          .removePrefix("ytc_ep:")
          .substringBefore(":")
    val cacheKey = "${videoId}_tracks_${if (dataSaver) "ds" else "hq"}"
    val cached = audioTracksCache[cacheKey]
    return cached != null && System.currentTimeMillis() < cached.second && cached.first.isNotEmpty()
  }

  private suspend fun fetchStreamInfoSingleFlight(
    videoId: String,
    preserveExistingStreams: Boolean = false,
  ): StreamInfo {
    val flightMap = if (preserveExistingStreams) inFlightMetaStreamInfo else inFlightStreamInfo
    flightMap[videoId]?.let { existing ->
      return existing.await()
    }
    val created = CompletableDeferred<StreamInfo>()
    val raced = flightMap.putIfAbsent(videoId, created)
    if (raced != null) {
      return raced.await()
    }
    try {
      ensureInit()
      val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
      cacheAboutFromStreamInfo(videoId, info)
      warmCachesFromStreamInfo(videoId, info, preserveExistingStreams = preserveExistingStreams)
      if (!preserveExistingStreams) {
        lastStreamWinnerByVideoId[videoId] = "NEWPIPE"
      }
      created.complete(info)
      return info
    } catch (t: Throwable) {
      created.completeExceptionally(t)
      throw t
    } finally {
      flightMap.remove(videoId, created)
    }
  }

  private fun warmCachesFromStreamInfo(
    videoId: String,
    info: StreamInfo,
    preserveExistingStreams: Boolean = false,
  ) {
    val now = System.currentTimeMillis()
    val totalDurationMs = (info.duration * 1000L).coerceAtLeast(0L)
    val audioRaw = info.audioStreams.orEmpty()
    val videoOpts =
      extractVideoTrackOptions(info.videoOnlyStreams.orEmpty(), durationMs = totalDurationMs)
    var hqTracks =
      extractAudioTrackOptions(audioRaw, dataSaver = false, durationMs = totalDurationMs)
    var dsTracks =
      extractAudioTrackOptions(audioRaw, dataSaver = true, durationMs = totalDurationMs)
    if (hqTracks.isEmpty()) {
      val muxedStreams = info.videoStreams.orEmpty()
      hqTracks =
        extractMuxedAudioFallbackTracks(
          muxedStreams,
          dataSaver = false,
          durationMs = totalDurationMs,
        )
      dsTracks =
        extractMuxedAudioFallbackTracks(
          muxedStreams,
          dataSaver = true,
          durationMs = totalDurationMs,
        )
    }
    val firstUrl = hqTracks.firstOrNull()?.streamUrl ?: dsTracks.firstOrNull()?.streamUrl
    val realExpiryMs = firstUrl?.let { extractExpireAtMs(it) } ?: (now + STREAM_CACHE_TTL_MS)

    val hasFreshHq =
      audioTracksCache["${videoId}_tracks_hq"]?.let { now < it.second && it.first.isNotEmpty() } ==
        true
    val hasFreshVid =
      videoTracksCache[videoId]?.let { now < it.second && it.first.isNotEmpty() } == true
    val shouldWriteAudio = !preserveExistingStreams || !hasFreshHq
    val shouldWriteVideo = !preserveExistingStreams || !hasFreshVid

    if (hqTracks.isNotEmpty() && shouldWriteAudio) {
      audioTracksCache["${videoId}_tracks_hq"] = hqTracks to realExpiryMs
    }
    if (dsTracks.isNotEmpty() && shouldWriteAudio) {
      audioTracksCache["${videoId}_tracks_ds"] = dsTracks to realExpiryMs
    }
    if (videoOpts.isNotEmpty() && shouldWriteVideo) {
      val vidExp = extractExpireAtMs(videoOpts.first().streamUrl) ?: realExpiryMs
      videoTracksCache[videoId] = videoOpts to vidExp
    }
    val subs = info.subtitles.orEmpty()
    if (subs.isNotEmpty()) {
      videoSubtitlesCache[videoId] = subs
    }
    if (shouldWriteAudio || shouldWriteVideo) {
      diskCache?.let { dc ->
        graphIoScope.launch {
          val savedHq = audioTracksCache["${videoId}_tracks_hq"]?.first ?: hqTracks
          val savedDs = audioTracksCache["${videoId}_tracks_ds"]?.first ?: dsTracks
          val savedVid = videoTracksCache[videoId]?.first ?: videoOpts
          if (savedHq.isNotEmpty()) {
            dc.put(
              "stream_bundle:${videoId}_hq",
              CachedExtractedStreams(savedHq, savedVid, realExpiryMs),
            )
          }
          if (savedDs.isNotEmpty()) {
            dc.put(
              "stream_bundle:${videoId}_ds",
              CachedExtractedStreams(savedDs, savedVid, realExpiryMs),
            )
          }
        }
      }
    }
  }

  suspend fun resolveCuratedChannelAvatars(
    channels: List<CuratedSpokenChannel> = CURATED_CHANNELS
  ): Map<String, String?> = coroutineScope {
    channels
      .map { ch ->
        async(Dispatchers.IO) {
          val cached = getCachedChannelAvatar(ch.channelHandleOrId)
          if (!cached.isNullOrBlank()) {
            ch.channelHandleOrId to cached
          } else {
            networkGate.withPermit {
              ch.channelHandleOrId to resolveChannelAvatar(ch.channelHandleOrId, ch.title)
            }
          }
        }
      }
      .awaitAll()
      .toMap()
  }

  fun prepareForQuickRefresh() {
    forceRefreshRecsUntilMs = 0L
    kioskTrendingCache = null
    podcastHubCache = null
    trendingPodcastCache.clear()
    discourseYtCache.clear()
  }

  fun clearRecommendationCaches() {
    forceRefreshRecsUntilMs = System.currentTimeMillis() + 60_000L
    trendingPodcastCache.clear()
    homeAudiobookCache.clear()
    discoveredChannelsCache.clear()
    channelEpisodesCache.clear()
    discourseYtCache.clear()
    innerTubeSearchCursors.clear()
    kioskTrendingCache = null
    podcastHubCache = null
    podcastHubCursor = null
    personalHomeFeedCursor = null
    cachedPersonalHomeChips = emptyList()
    activePersonalChipToken = null
    guestFeedSearchCursor = null
    diskCache?.let { dc -> graphIoScope.launch { runCatching { dc.remove(PERSONAL_HOME_CACHE_KEY) } } }
    detailCache.keys
      .filter { it.startsWith("ytch:") || it.startsWith("ytp:") || it.startsWith("rss:") }
      .forEach { detailCache.remove(it) }
  }

  /**
   * Harvests or loads YouTube's live `/next` related graph first (capturing heatMarkers too),
   * falling back to NewPipe `StreamInfo.getInfo` only when `/next` yields no clean spoken edges.
   */
  suspend fun fetchRelatedGraphForVideo(videoIdOrSlug: String): List<YouTubeRelatedEntity> =
    withContext(Dispatchers.IO) {
      val videoId =
        extractVideoId(videoIdOrSlug)
          ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
      if (videoId.length < 6) return@withContext emptyList()
      val now = System.currentTimeMillis()
      relatedGraphCache[videoId]?.let { (list, ts) ->
        if (list.isNotEmpty() && now - ts < 12 * 60 * 60 * 1000L) return@withContext list
      }
      val dbExisting =
        runCatching { dao?.getRelatedEdgesForSources(listOf(videoId), 30).orEmpty() }
          .getOrDefault(emptyList())
      if (
        dbExisting.isNotEmpty() && now - dbExisting.maxOf { it.discoveredAt } < 12 * 60 * 60 * 1000L
      ) {
        relatedGraphCache[videoId] = dbExisting to now
        return@withContext dbExisting
      }

      val nextEdges =
        runCatching {
            val useAuth =
              sessionManager.isAccountLinked() && (prefs?.youtubeSyncReadEnabled != false)
            val nextRes = innerTube.fetchWatchNext(videoId = videoId, useAuthCookies = useAuth)
            if (nextRes.heatMarkers.isNotEmpty()) {
              videoHeatmapCache[videoId] = nextRes.heatMarkers
              persistHeatmapAndStoryboard(
                videoId,
                nextRes.heatMarkers,
                videoStoryboardCache[videoId].orEmpty(),
              )
            }
            nextRes.items
              .filter { ep ->
                val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                (ep.durationMs == 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L) &&
                  !isSlopOrClickbait(ep.title, ep.seriesTitle, ep.durationMs / 1000L) &&
                  !com.oshostream.app.data.local.SpokenContentPurityGate.isHardExcludedNewsOutlet(
                    cid,
                    ep.seriesTitle,
                  )
              }
              .take(24)
              .mapNotNull { ep ->
                val targetVid =
                  ep.slug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
                if (targetVid.isBlank()) return@mapNotNull null
                YouTubeRelatedEntity(
                  edgeKey = "${videoId}_$targetVid",
                  sourceVideoId = videoId,
                  targetId = targetVid,
                  targetType = "video",
                  title = ep.title,
                  uploaderName = ep.seriesTitle,
                  uploaderHandle = ep.creatorHandle.ifBlank { null },
                  thumbUrl = ep.imageUrl,
                  avatarUrl = ep.channelAvatarUrl,
                  durationMs = ep.durationMs,
                  languageHint = detectSpokenLanguageHint("${ep.title} ${ep.seriesTitle}"),
                  discoveredAt = now,
                )
              }
          }
          .getOrDefault(emptyList())

      if (nextEdges.isNotEmpty()) {
        relatedGraphCache[videoId] = nextEdges to now
        dao?.let { safeDao ->
          graphIoScope.launch { runCatching { safeDao.upsertRelatedEdges(nextEdges) } }
        }
        return@withContext nextEdges
      }

      networkGate.withPermit {
        runCatching {
            fetchStreamInfoSingleFlight(videoId)
            relatedGraphCache[videoId]?.first ?: emptyList()
          }
          .getOrDefault(dbExisting)
      }
    }

  /**
   * Fetches YouTube's live Trending (`FEtrending`) directly via InnerTube first, falling back to
   * NewPipe `KioskInfo` if empty, filtered strictly for clean >=6m spoken talks/podcasts.
   */
  suspend fun fetchSpokenKioskTrending(limit: Int = 10): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      kioskTrendingCache?.let { (cached, ts) ->
        if (cached.isNotEmpty() && now - ts < TRENDING_CACHE_TTL_MS)
          return@withContext cached.take(limit)
      }
      val innerTubeTrending =
        runCatching {
            innerTube
              .fetchBrowseFeed(browseId = "FEtrending", useAuthCookies = false)
              .episodes
              .filter { ep ->
                (ep.durationMs == 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L) &&
                  !isSlopOrClickbait(ep.title, ep.seriesTitle, ep.durationMs / 1000L)
              }
              .take(16)
          }
          .getOrDefault(emptyList())
      if (innerTubeTrending.isNotEmpty()) {
        kioskTrendingCache = innerTubeTrending to now
        return@withContext innerTubeTrending.take(limit)
      }
      val fetched =
        networkGate.withPermit {
          runCatching {
              ensureInit()
              val yt = ServiceList.YouTube
              val extractor = yt.kioskList.defaultKioskExtractor
              val kioskInfo = KioskInfo.getInfo(extractor)
              kioskInfo.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter {
                  !it.isShortFormContent &&
                    it.duration >= MIN_SPOKEN_SECONDS &&
                    !isSlopOrClickbait(it.name.orEmpty(), it.uploaderName.orEmpty(), it.duration)
                }
                .take(16)
                .mapIndexedNotNull { idx, item ->
                  val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                  val durMs = item.duration.coerceAtLeast(0L) * 1000L
                  val chHandle = extractChannelHandle(item.uploaderUrl)
                  val avatar =
                    selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                      ?: chHandle?.let { getCachedChannelAvatar(it) }
                  if (!avatar.isNullOrBlank() && !chHandle.isNullOrBlank()) {
                    channelAvatarCache[chHandle] = avatar to now
                    prefs?.setCachedChannelAvatar(chHandle, avatar)
                  }
                  val thumb =
                    selectCompactThumbnailUrl(item.thumbnails, 480)
                      ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                  DiscourseEpisode(
                    slug = "ytv:$vid",
                    seriesSlug = chHandle?.let { "ytch:$it" } ?: "ytv:$vid",
                    seriesTitle = item.uploaderName?.takeIf { it.isNotBlank() } ?: "YouTube Spoken",
                    title = item.name ?: "Spoken Highlight ${idx + 1}",
                    index = idx + 1,
                    durationText = formatMsText(durMs),
                    durationMs = durMs,
                    audioUrl = "ytv:$vid",
                    imageUrl = thumb,
                    description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                    language = chHandle ?: "",
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
                    channelAvatarUrl = avatar,
                    creatorHandle = chHandle.orEmpty(),
                  )
                }
            }
            .getOrDefault(emptyList())
        }
      if (fetched.isNotEmpty()) {
        kioskTrendingCache = fetched to now
      }
      fetched.take(limit)
    }

  private fun normalizeMediaUrl(raw: String?): String? {
    val t = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return if (t.startsWith("//")) "https:$t" else t
  }

  private fun formatCompactSubscribers(count: Long): String =
    when {
      count >= 1_000_000L -> String.format(Locale.ENGLISH, "%.1fM subs", count / 1_000_000.0)
      count >= 1_000L -> "${count / 1_000L}K subs"
      else -> ""
    }

  /**
   * Discovers high-authority spoken YouTube channels dynamically from user interest, creator
   * adjacency, and podcast topic queries without hardcoding channel names.
   */
  suspend fun discoverSpokenChannels(
    topicQueries: List<String>,
    languageFilter: String,
    variationSeed: Int = 0,
    limit: Int = 12,
  ): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      val cleanQueries =
        topicQueries.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(4)
      if (cleanQueries.isEmpty()) return@withContext emptyList()
      val now = System.currentTimeMillis()
      val cacheKey =
        "${languageFilter.lowercase()}_v${variationSeed % 4}_${cleanQueries.joinToString("|").lowercase()}"
      discoveredChannelsCache[cacheKey]?.let { (list, ts) ->
        if (list.isNotEmpty() && now - ts < HOME_BOOKS_CACHE_TTL_MS)
          return@withContext list.take(limit)
      }
      val scoredDiscovered = coroutineScope {
        cleanQueries
          .map { q ->
            async {
              val hasPodcastWord =
                q.contains("podcast", true) ||
                  q.contains("interview", true) ||
                  q.contains("show", true)
              val effQ =
                when {
                  languageFilter.equals("hindi", true) && !q.contains("hindi", true) ->
                    if (hasPodcastWord) "$q hindi" else "$q hindi podcast"
                  hasPodcastWord -> q
                  else -> "$q podcast"
                }
              val itChannels =
                runCatching {
                    innerTube
                      .searchDirect(effQ, InnerTubeSearchFilter.CHANNELS, useAuthCookies = false)
                      .channels
                      .filter { ch ->
                        val name = ch.title.trim()
                        val chHandle = ch.channelId ?: ch.slug.removePrefix("ytch:")
                        val role = channelRoleForHandle(chHandle)
                        val curated = isCuratedHandle(chHandle)
                        name.isNotBlank() &&
                          role != ChannelRole.AUDIOBOOK &&
                          role != ChannelRole.DISCOURSE &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned(
                            name
                          ) &&
                          !name.contains("audiobook", ignoreCase = true) &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                              title = name,
                              uploader = name,
                              episodeCount = 4,
                              isTrustedTier0 = curated,
                            )
                            .let {
                              it.isHindiDiscourseClutter ||
                                !it.isClean ||
                                it.verdict == com.oshostream.app.data.local.PurityVerdict.CLEAN_BOOK
                            }
                      }
                      .take(5)
                      .map { ch ->
                        val handle = ch.channelId ?: ch.slug.removePrefix("ytch:")
                        ch.imageUrl
                          ?.takeIf { it.isNotBlank() }
                          ?.let { thumb ->
                            channelAvatarCache[handle] = thumb to now
                            prefs?.setCachedChannelAvatar(handle, thumb)
                          }
                        val langTag =
                          if (
                            languageFilter.equals("hindi", true) ||
                              detectSpokenLanguageHint(ch.title) == "hindi"
                          )
                            "Hindi"
                          else "English"
                        50_000L to ch.copy(language = "$langTag Podcast")
                      }
                  }
                  .getOrDefault(emptyList())
              if (itChannels.isNotEmpty()) {
                return@async itChannels
              }
              networkGate.withPermit {
                runCatching {
                    ensureInit()
                    val yt = ServiceList.YouTube
                    val qh = yt.searchQHFactory.fromQuery(effQ, listOf("channels"), "")
                    SearchInfo.getInfo(yt, qh)
                      .relatedItems
                      .filterIsInstance<ChannelInfoItem>()
                      .filter { ch ->
                        val name = ch.name?.trim().orEmpty()
                        val chHandle = extractChannelHandle(ch.url)
                        val role = channelRoleForHandle(chHandle)
                        val curated = isCuratedHandle(chHandle)
                        name.isNotBlank() &&
                          role != ChannelRole.AUDIOBOOK &&
                          role != ChannelRole.DISCOURSE &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned(
                            name
                          ) &&
                          !name.contains("audiobook", ignoreCase = true) &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                              title = name,
                              uploader = name,
                              episodeCount = 4,
                              isTrustedTier0 = curated,
                            )
                            .let {
                              it.isHindiDiscourseClutter ||
                                !it.isClean ||
                                it.verdict == com.oshostream.app.data.local.PurityVerdict.CLEAN_BOOK
                            } &&
                          // Authority gate: prefer established channels (>= 25K subs when count is
                          // exposed)
                          (ch.subscriberCount <= 0L || ch.subscriberCount >= 25_000L)
                      }
                      .sortedByDescending { it.subscriberCount }
                      .take(5)
                      .mapNotNull { ch ->
                        val handle = extractChannelHandle(ch.url) ?: return@mapNotNull null
                        val thumb = selectCompactThumbnailUrl(ch.thumbnails, 240)
                        if (!thumb.isNullOrBlank()) {
                          channelAvatarCache[handle] = thumb to now
                          prefs?.setCachedChannelAvatar(handle, thumb)
                        }
                        val subsText = formatCompactSubscribers(ch.subscriberCount)
                        val langTag =
                          if (
                            languageFilter.equals("hindi", true) ||
                              detectSpokenLanguageHint(ch.name.orEmpty()) == "hindi"
                          )
                            "Hindi"
                          else "English"
                        val metaLabel =
                          if (subsText.isNotBlank()) "$langTag • $subsText" else "$langTag Podcast"
                        ch.subscriberCount to
                          DiscourseSeries(
                            slug = "ytch:$handle",
                            title = ch.name ?: handle,
                            language = metaLabel,
                            episodeCount = 0,
                            imageUrl = thumb,
                            sourceType = ContentSource.YOUTUBE_CHANNEL,
                            channelId = handle,
                            channelName = ch.name,
                          )
                      }
                  }
                  .getOrDefault(emptyList())
              }
            }
          }
          .awaitAll()
          .flatten()
          .sortedByDescending { it.first }
          .map { it.second }
          .distinctBy { it.channelId ?: it.slug }
          .take(limit)
      }
      if (scoredDiscovered.isNotEmpty()) {
        discoveredChannelsCache[cacheKey] = scoredDiscovered to now
      }
      scoredDiscovered
    }

  internal fun parseYoutubeAtomXml(
    xmlText: String,
    handle: String,
    fallbackChannelTitle: String,
    avatarUrl: String?,
    today: LocalDate = LocalDate.now(),
  ): List<DiscourseEpisode> {
    val cleanXml = xmlText.trim()
    if (cleanXml.isBlank()) return emptyList()
    return runCatching {
        val dbf =
          javax.xml.parsers.DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching {
              setFeature("http://xml.org/sax/features/external-general-entities", false)
            }
            runCatching {
              setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            }
          }
        val doc =
          dbf.newDocumentBuilder().parse(org.xml.sax.InputSource(java.io.StringReader(cleanXml)))
        val root = doc.documentElement
        fun firstDirectText(el: org.w3c.dom.Element, tag: String): String {
          val nodes = el.getElementsByTagName(tag)
          if (nodes.length == 0) return ""
          return nodes.item(0)?.textContent?.trim().orEmpty()
        }
        val rawFeedTitle = run {
          val children = root.childNodes
          var out = ""
          for (i in 0 until children.length) {
            val n = children.item(i)
            if (n is org.w3c.dom.Element && n.tagName.equals("title", true)) {
              out = n.textContent?.trim().orEmpty()
              break
            }
          }
          out
        }
        val feedAuthorName = run {
          val children = root.childNodes
          var out = ""
          for (i in 0 until children.length) {
            val n = children.item(i)
            if (n is org.w3c.dom.Element && n.tagName.equals("author", true)) {
              out = firstDirectText(n, "name")
              if (out.isNotBlank()) break
            }
          }
          out
        }
        val curatedTitle =
          CURATED_CHANNELS.firstOrNull { it.channelHandleOrId.equals(handle, ignoreCase = true) }
            ?.title
            .orEmpty()
        val cleanFallbackTitle =
          fallbackChannelTitle.takeIf { it.isNotBlank() && !it.startsWith("@") }
            ?: curatedTitle
            ?: fallbackChannelTitle
        val feedTitle =
          when {
            rawFeedTitle.isNotBlank() &&
              !rawFeedTitle.equals("Videos", ignoreCase = true) &&
              !rawFeedTitle.equals("Uploads", ignoreCase = true) &&
              !rawFeedTitle.startsWith("Uploads from ", ignoreCase = true) -> rawFeedTitle
            feedAuthorName.isNotBlank() -> feedAuthorName
            else -> cleanFallbackTitle
          }
        val entryNodes = root.getElementsByTagName("entry")
        val out = mutableListOf<DiscourseEpisode>()
        for (i in 0 until minOf(entryNodes.length, 15)) {
          val entry = entryNodes.item(i) as? org.w3c.dom.Element ?: continue
          val linkNodes = entry.getElementsByTagName("link")
          var isShortLink = false
          var fallbackLinkVid: String? = null
          for (j in 0 until linkNodes.length) {
            val href = (linkNodes.item(j) as? org.w3c.dom.Element)?.getAttribute("href").orEmpty()
            if (href.contains("/shorts/", ignoreCase = true)) {
              isShortLink = true
              break
            }
            if (fallbackLinkVid == null) {
              fallbackLinkVid = extractVideoId(href)
            }
          }
          if (isShortLink) continue
          val rawVid = firstDirectText(entry, "yt:videoId")
          val vid = if (rawVid.length == 11) rawVid else fallbackLinkVid ?: continue
          val rawTitle = firstDirectText(entry, "title")
          if (rawTitle.isBlank()) continue
          val entryAuthor = firstDirectText(entry, "name").ifBlank { feedTitle }
          val desc = firstDirectText(entry, "media:description")
          if (
            rawTitle.contains("#short", ignoreCase = true) ||
              desc.contains("#shorts", ignoreCase = true) ||
              looksLikeMusic(rawTitle, entryAuthor)
          )
            continue
          val publishedRaw = firstDirectText(entry, "published")
          var viewCount = 0L
          val statsNodes = entry.getElementsByTagName("media:statistics")
          if (statsNodes.length > 0) {
            val statsEl = statsNodes.item(0) as? org.w3c.dom.Element
            viewCount = statsEl?.getAttribute("views")?.trim()?.toLongOrNull() ?: 0L
          }
          val publishedDisplay =
            runCatching {
                val iso = publishedRaw.take(10)
                LocalDate.parse(iso).format(displayDateFormatter)
              }
              .getOrDefault(publishedRaw)
          val ageHours = SpokenContentPurityGate.parseAgeHours(publishedRaw) ?: 360L
          val velocity = SpokenContentPurityGate.computeVelocityScore(viewCount, ageHours)
          val lowTitle = rawTitle.lowercase()
          val isAudioOnly = lowTitle.contains("audio only") || lowTitle.contains("jukebox")
          out +=
            DiscourseEpisode(
              slug = "ytv:$vid",
              seriesSlug = "ytch:$handle",
              seriesTitle = entryAuthor,
              title = rawTitle,
              index = out.size + 1,
              durationText = "",
              durationMs = 0L,
              audioUrl = "ytv:$vid",
              imageUrl = "https://i.ytimg.com/vi/$vid/mqdefault.jpg",
              description = desc,
              language = handle,
              sourceType = ContentSource.YOUTUBE_CHANNEL,
              publishedDate = publishedRaw.ifBlank { publishedDisplay },
              channelAvatarUrl = avatarUrl,
              creatorHandle = handle,
              viewCount = viewCount,
              velocityScore = velocity,
              isHeroEligible = ageHours <= 336L,
              isVisualPodcast = !isAudioOnly,
            )
        }
        val posVels = out.map { it.velocityScore }.filter { it > 0.0 }.sorted()
        val medianVel = if (posVels.isNotEmpty()) posVels[posVels.size / 2] else 0.35
        val baseline = medianVel.coerceAtLeast(0.08)
        out.map { ep ->
          val surge =
            if (ep.velocityScore > 0.0) {
              (ep.velocityScore / baseline).toFloat().coerceIn(0.2f, 6.0f)
            } else 1.0f
          ep.copy(surgeRatio = surge)
        }
      }
      .getOrDefault(emptyList())
  }

  private suspend fun fetchRssFeedXml(rssUrl: String): String? =
    withContext(Dispatchers.IO) {
      networkGate.withPermit {
        runCatching {
            val req =
              okhttp3.Request.Builder()
                .url(rssUrl)
                .header(
                  "User-Agent",
                  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36",
                )
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (resp.isSuccessful) resp.body?.string() else null
            }
          }
          .getOrNull()
      }
    }

  /**
   * Fetches latest channel drops rapidly:
   * - For PODCASTER channels with a 24-char UC... ID, fetches playlist_id=UULF... (15 newest
   *   long-form uploads without Shorts) and parses <published> + <media:statistics views="..."/>
   *   directly from XML.
   * - Falls back to channel_id=UC... if UULF returns empty, then ChannelTabs if needed.
   */
  suspend fun fetchChannelFeedViaRss(
    channelHandles: List<String>,
    perChannel: Int = 3,
    forceRefresh: Boolean = false,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      if (channelHandles.isEmpty()) return@withContext emptyList()
      val now = System.currentTimeMillis()
      val bypassCache = forceRefresh || now < forceRefreshRecsUntilMs
      val tasks =
        channelHandles.distinct().take(16).map { handle ->
          async {
            if (!bypassCache) {
              val cached = channelEpisodesCache[handle]
              if (cached != null && now - cached.second < CHANNEL_EPISODES_CACHE_TTL_MS) {
                return@async cached.first.take(perChannel)
              }
              diskCache
                ?.getIfFresh<List<DiscourseEpisode>>(
                  "ch_eps_v2:$handle",
                  CHANNEL_EPISODES_CACHE_TTL_MS,
                )
                ?.takeIf { it.isNotEmpty() }
                ?.let { diskHit ->
                  channelEpisodesCache[handle] = diskHit to now
                  return@async diskHit.take(perChannel)
                }
            }
            val ucId = resolveCuratedUcId(handle) ?: prefs?.getCachedChannelUcId(handle)
            val role = channelRoleForHandle(handle)
            val curatedTitle =
              CURATED_CHANNELS.firstOrNull {
                  it.channelHandleOrId.equals(handle, ignoreCase = true) ||
                    it.channelId.equals(handle, ignoreCase = true)
                }
                ?.title
                .orEmpty()
            if (!ucId.isNullOrBlank()) {
              val avatar = getCachedChannelAvatar(handle)
              val uulfUrl =
                if (role == ChannelRole.PODCASTER) {
                  uulfPlaylistIdForUcId(ucId)?.let {
                    "https://www.youtube.com/feeds/videos.xml?playlist_id=$it"
                  }
                } else null
              val primaryXml = if (!uulfUrl.isNullOrBlank()) fetchRssFeedXml(uulfUrl) else null
              val xmlEpisodes =
                if (!primaryXml.isNullOrBlank()) {
                  parseYoutubeAtomXml(primaryXml, handle, curatedTitle.ifBlank { handle }, avatar)
                } else emptyList()
              // Note: Never fall back to raw channel_id= RSS (which leaks Shorts); use
              // ChannelTabInfo via fetchChannelRecentEpisodes instead
              if (xmlEpisodes.isNotEmpty()) {
                val enriched =
                  xmlEpisodes
                    .map { ep ->
                      val cachedEp = runCatching { dao?.getEpisodeCacheBySlug(ep.slug) }.getOrNull()
                      if (cachedEp != null && cachedEp.durationMs > 0L) {
                        ep.copy(
                          durationMs = cachedEp.durationMs,
                          durationText = formatMsText(cachedEp.durationMs),
                        )
                      } else ep
                    }
                    .filter { ep ->
                      !looksLikeMusic(ep.title, ep.seriesTitle) &&
                        !com.oshostream.app.data.local.SpokenContentPurityGate
                          .isDailyNewsOrCelebrityNoise(ep.title, ep.description) &&
                        (ep.durationMs <= 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L)
                    }
                // If UULF items still lack verified durations, resolve via NewPipe channel
                // Videos/Podcasts tab so Shorts/clips are dropped
                val needsDurationVerify = enriched.any { it.durationMs <= 0L }
                val finalDrops =
                  if (needsDurationVerify) {
                    val verifiedTabEps =
                      runCatching {
                          fetchChannelRecentEpisodes(
                            listOf(handle),
                            perChannel = perChannel + 4,
                            forceRefresh = bypassCache,
                          )
                        }
                        .getOrDefault(emptyList())
                    val verifiedBySlug = verifiedTabEps.associateBy { it.slug }
                    val merged =
                      enriched.mapNotNull { ep ->
                        val v = verifiedBySlug[ep.slug]
                        when {
                          v != null && v.durationMs >= MIN_SPOKEN_SECONDS * 1000L ->
                            ep.copy(
                              durationMs = v.durationMs,
                              durationText = v.durationText.ifBlank { formatMsText(v.durationMs) },
                              description = ep.description.ifBlank { v.description },
                            )
                          ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L -> ep
                          else -> null // Exclude Shorts or <6m clips missing from long-form tab
                        }
                      }
                    merged.ifEmpty { verifiedTabEps }
                  } else enriched
                if (finalDrops.isNotEmpty()) {
                  channelEpisodesCache[handle] = finalDrops to now
                  diskCache?.put("ch_eps_v2:$handle", finalDrops)
                  return@async finalDrops.take(perChannel)
                }
              }
            }
            fetchChannelRecentEpisodes(
              listOf(handle),
              perChannel = perChannel,
              forceRefresh = bypassCache,
            )
          }
        }
      val perChannelLists = tasks.awaitAll()
      val interleaved = mutableListOf<DiscourseEpisode>()
      val maxLen = perChannelLists.maxOfOrNull { it.size } ?: 0
      for (i in 0 until maxLen) {
        for (list in perChannelLists) {
          list.getOrNull(i)?.let { interleaved.add(it) }
        }
      }
      interleaved.distinctBy { it.slug }
    }

  /**
   * Fetches genuinely latest & trending long-form podcasts/talks by blending:
   * 1) Related spoken items from the user's YouTube listening graph
   * 2) Fast RSS uploads across followed + dynamically discovered channels
   * 3) Live spoken YouTube Kiosk trending entries
   * 4) Dynamic theme-driven recency search results ranked by View Velocity / Freshness
   */
  suspend fun fetchTrendingPodcasts(
    languageFilter: String,
    topicQueries: List<String> = emptyList(),
    discoveredHandles: List<String> = emptyList(),
    relatedGraphEpisodes: List<DiscourseEpisode> = emptyList(),
    variationSeed: Int = 0,
    forceRefresh: Boolean = false,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val normalizedTopics =
        topicQueries.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct().take(2)
      val cacheKey =
        "${languageFilter.lowercase()}_v${variationSeed % 4}_${normalizedTopics.joinToString("+").ifBlank { "default" }}"
      val now = System.currentTimeMillis()
      if (!forceRefresh && now >= forceRefreshRecsUntilMs) {
        trendingPodcastCache[cacheKey]?.let { (list, ts) ->
          if (list.isNotEmpty() && now - ts < TRENDING_CACHE_TTL_MS) {
            return@withContext list
          }
        }
        diskCache
          ?.getIfFresh<List<DiscourseEpisode>>("trend_pod_v2:$cacheKey", TRENDING_CACHE_TTL_MS)
          ?.takeIf { it.isNotEmpty() }
          ?.let { diskHit ->
            trendingPodcastCache[cacheKey] = diskHit to now
            return@withContext diskHit
          }
      }

      val currentYear = LocalDate.now().year
      val today = LocalDate.now()
      val dynamicTopic = normalizedTopics.firstOrNull()
      val secondaryTopic = normalizedTopics.getOrNull(1)
      val langKey = languageFilter.lowercase()
      // Topic-driven discovery queries so new creators & shows surface dynamically (not static
      // channel loops)
      val enEditorialSeeds =
        listOf(
          "science consciousness deep interview podcast $currentYear",
          "world history civilizations documentary full episode",
          "philosophy psychology existentialism podcast conversation $currentYear",
          "physics cosmology complexity long form podcast $currentYear",
          "classic literature ideas essay documentary podcast",
        )
      val hiEditorialSeeds =
        listOf(
          "hindi sahitya literature author interview podcast $currentYear",
          "indian history culture storytelling podcast series",
          "hindi philosophy psychology deep conversation podcast $currentYear",
          "geopolitics history hindi podcast full episode $currentYear",
          "kitabwala baithak book author conversation hindi",
        )
      val queries =
        buildList {
            if (!dynamicTopic.isNullOrBlank()) {
              when (langKey) {
                "hindi" -> add("$dynamicTopic hindi podcast conversation episode $currentYear")
                "english" -> add("$dynamicTopic podcast full episode interview $currentYear")
                else -> add("$dynamicTopic podcast interview conversation $currentYear")
              }
            }
            if (!secondaryTopic.isNullOrBlank()) {
              add("$secondaryTopic podcast conversation $currentYear")
            }
            when (langKey) {
              "hindi" -> {
                add(hiEditorialSeeds[kotlin.math.abs(variationSeed) % hiEditorialSeeds.size])
                add(hiEditorialSeeds[(kotlin.math.abs(variationSeed) + 1) % hiEditorialSeeds.size])
              }
              "english" -> {
                add(enEditorialSeeds[kotlin.math.abs(variationSeed) % enEditorialSeeds.size])
                add(enEditorialSeeds[(kotlin.math.abs(variationSeed) + 1) % enEditorialSeeds.size])
              }
              else -> {
                add(enEditorialSeeds[kotlin.math.abs(variationSeed) % enEditorialSeeds.size])
                add(hiEditorialSeeds[kotlin.math.abs(variationSeed) % hiEditorialSeeds.size])
              }
            }
          }
          .distinct()
          .take(4)

      val baselineHandles =
        CURATED_CHANNELS.filter {
            it.role == ChannelRole.PODCASTER &&
              (langKey == "all" || langKey == "channels" || it.language.equals(langKey, true))
          }
          .map { it.channelHandleOrId }
      val cleanDiscoveredHandles =
        discoveredHandles.filter { h ->
          val r = channelRoleForHandle(h)
          r != ChannelRole.AUDIOBOOK &&
            r != ChannelRole.DISCOURSE &&
            !com.oshostream.app.data.local.SpokenContentPurityGate.isHardExcludedNewsOutlet(h)
        }
      // Put dynamically discovered/user channels FIRST; use bootstrap seeds strictly as fallback
      val targetHandles = (cleanDiscoveredHandles + baselineHandles).distinct().take(12)

      val scoredCandidates = mutableListOf<Pair<Double, DiscourseEpisode>>()
      relatedGraphEpisodes
        .filter { ep ->
          val role = channelRoleForHandle(ep.creatorHandle.ifBlank { ep.language })
          com.oshostream.app.data.local.SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)
        }
        .forEachIndexed { idx, ep -> scoredCandidates.add((13.5 - idx * 0.35) to ep) }
      coroutineScope {
        val searchTasks =
          queries.map { q ->
            async {
              val innerTubeHits =
                runCatching {
                    val itRes =
                      innerTube.searchDirect(
                        query = q,
                        filter = InnerTubeSearchFilter.LONG_VIDEOS,
                        useAuthCookies = false,
                      )
                    itRes.continuationToken?.let { tok ->
                      innerTubeSearchCursors["${langKey}:$q"] = tok
                    }
                    itRes.episodes
                      .filter { ep ->
                        val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                        val role = channelRoleForHandle(cid)
                        val curatedHit = role == ChannelRole.PODCASTER
                        role != ChannelRole.AUDIOBOOK &&
                          role != ChannelRole.DISCOURSE &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate
                            .isHardExcludedNewsOutlet(cid, ep.seriesTitle) &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate
                            .isDailyNewsOrCelebrityNoise(ep.title, ep.description) &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned(
                            "${ep.title} ${ep.seriesTitle}"
                          ) &&
                          !ep.title.contains("full audiobook", ignoreCase = true) &&
                          !ep.title.contains("unabridged", ignoreCase = true) &&
                          (ep.durationMs == 0L ||
                            ep.durationMs >= MIN_PODCAST_DISCOVERY_SECONDS * 1000L) &&
                          !isSlopOrClickbait(
                            ep.title,
                            ep.seriesTitle,
                            ep.durationMs / 1000L,
                            isTrustedTier0 = curatedHit,
                          )
                      }
                      .take(12)
                      .mapIndexed { idx, ep ->
                        val isHindi =
                          ep.title.any { it in '\u0900'..'\u097F' } ||
                            detectSpokenLanguageHint("${ep.title} ${ep.seriesTitle}") == "hindi"
                        val bonus =
                          2.5 - idx * 0.2 + if (langKey == "hindi" && isHindi) 1.5 else 0.0
                        bonus to ep
                      }
                  }
                  .getOrDefault(emptyList())
              if (innerTubeHits.isNotEmpty()) {
                return@async innerTubeHits
              }
              networkGate.withPermit {
                runCatching {
                    ensureInit()
                    val yt = ServiceList.YouTube
                    val qh = yt.searchQHFactory.fromQuery(q, listOf("videos"), "")
                    val info = SearchInfo.getInfo(yt, qh)
                    discoverySearchCursors["${langKey}:$q"] = info.nextPage
                    info.relatedItems
                      .filterIsInstance<StreamInfoItem>()
                      .filter {
                        val title = it.name.orEmpty()
                        val uploader = it.uploaderName.orEmpty()
                        val h = extractChannelHandle(it.uploaderUrl)
                        val role = channelRoleForHandle(h)
                        val curatedHit = role == ChannelRole.PODCASTER
                        !it.isShortFormContent &&
                          role != ChannelRole.AUDIOBOOK &&
                          role != ChannelRole.DISCOURSE &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate
                            .isHardExcludedNewsOutlet(h.orEmpty(), uploader) &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate
                            .isDailyNewsOrCelebrityNoise(title, it.shortDescription.orEmpty()) &&
                          !com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned(
                            "$title $uploader"
                          ) &&
                          !title.contains("full audiobook", ignoreCase = true) &&
                          !title.contains("unabridged", ignoreCase = true) &&
                          it.duration >= MIN_PODCAST_DISCOVERY_SECONDS &&
                          (it.viewCount <= 0L || it.viewCount >= 3_500L) &&
                          !isSlopOrClickbait(
                            title,
                            uploader,
                            it.duration,
                            isTrustedTier0 = curatedHit,
                          )
                      }
                      .take(12)
                      .mapIndexedNotNull { idx, item ->
                        val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                        val durMs = item.duration.coerceAtLeast(0L) * 1000L
                        val thumb =
                          selectCompactThumbnailUrl(item.thumbnails, 480)
                            ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                        val chHandle = extractChannelHandle(item.uploaderUrl)
                        val uploaderAvatar =
                          selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                            ?: chHandle?.let { normalizeMediaUrl(getCachedChannelAvatar(it)) }
                        if (!uploaderAvatar.isNullOrBlank() && !chHandle.isNullOrBlank()) {
                          channelAvatarCache[chHandle] = uploaderAvatar to now
                          prefs?.setCachedChannelAvatar(chHandle, uploaderAvatar)
                        }
                        val estDate = estimateUploadDate(item.uploadDate, item.textualUploadDate)
                        val ageHours =
                          if (estDate != null) {
                            (ChronoUnit.DAYS.between(estDate, today).coerceIn(0L, 3650L) * 24L)
                          } else 360L
                        // Phase 1 View Velocity on recent episodes (<14d old, >=20m long)
                        val velocity =
                          com.oshostream.app.data.local.SpokenContentPurityGate
                            .computeVelocityScore(
                              views = item.viewCount.coerceAtLeast(1500L),
                              ageHours = ageHours,
                            )
                        val viewVelocity = if (ageHours <= 336L) velocity + 1.0 else velocity * 0.45
                        val lowTitle = (item.name ?: "").lowercase()
                        val isAudioOnly =
                          lowTitle.contains("audio only") || lowTitle.contains("jukebox")
                        val ep =
                          DiscourseEpisode(
                            slug = "ytv:$vid",
                            seriesSlug = chHandle?.let { "ytch:$it" } ?: "ytv:$vid",
                            seriesTitle =
                              item.uploaderName?.takeIf { it.isNotBlank() } ?: "Podcast Show",
                            title = item.name ?: "Episode ${idx + 1}",
                            index = idx + 1,
                            durationText = formatMsText(durMs),
                            durationMs = durMs,
                            audioUrl = "ytv:$vid",
                            imageUrl = thumb,
                            description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                            language = chHandle ?: "",
                            sourceType = ContentSource.YOUTUBE_CHANNEL,
                            publishedDate = estDate?.format(displayDateFormatter) ?: "",
                            channelAvatarUrl = uploaderAvatar,
                            creatorHandle = chHandle.orEmpty(),
                            viewCount = item.viewCount.coerceAtLeast(0L),
                            velocityScore = velocity,
                            isHeroEligible = ageHours <= 336L,
                            isVisualPodcast = !isAudioOnly,
                          )
                        viewVelocity to ep
                      }
                  }
                  .getOrDefault(emptyList())
              }
            }
          }

        val channelTask = async {
          runCatching {
              val rssDrops = fetchChannelFeedViaRss(targetHandles, perChannel = 5)
              // Enrich durations lazily on top recent podcasters via existing channel-videos fetch
              // (UULF omits duration)
              val handlesNeedingDuration =
                rssDrops
                  .filter {
                    it.durationMs <= 0L &&
                      (com.oshostream.app.data.local.SpokenContentPurityGate.parseAgeHours(
                        it.publishedDate,
                        now,
                      ) ?: 999L) <= 336L
                  }
                  .mapNotNull { it.creatorHandle.takeIf { h -> h.isNotBlank() } }
                  .distinct()
                  .take(8)
              val durationLookup =
                if (handlesNeedingDuration.isNotEmpty()) {
                  runCatching { fetchChannelRecentEpisodes(handlesNeedingDuration, perChannel = 5) }
                    .getOrDefault(emptyList())
                    .associateBy { it.slug }
                } else emptyMap()
              rssDrops.mapNotNull { rawEp ->
                val resolved = durationLookup[rawEp.slug]
                val ep =
                  if (resolved != null && resolved.durationMs > 0L) {
                    rawEp.copy(
                      durationMs = resolved.durationMs,
                      durationText =
                        resolved.durationText.ifBlank { formatMsText(resolved.durationMs) },
                    )
                  } else rawEp
                val ageHours =
                  com.oshostream.app.data.local.SpokenContentPurityGate.parseAgeHours(
                    ep.publishedDate,
                    now,
                  ) ?: 360L
                // Reject resolved videos under 20 min; allow verified 0L only from Search/Kiosk if
                // non-short, but require duration when checked
                if (ep.durationMs in 1L until (MIN_PODCAST_DISCOVERY_SECONDS * 1000L))
                  return@mapNotNull null
                if (ep.durationMs <= 0L && resolved != null) return@mapNotNull null
                val velocity =
                  com.oshostream.app.data.local.SpokenContentPurityGate.computeVelocityScore(
                    views = ep.viewCount.coerceAtLeast(500L),
                    ageHours = ageHours,
                  )
                val isCuratedPod =
                  channelRoleForHandle(ep.creatorHandle.ifBlank { ep.language }) ==
                    ChannelRole.PODCASTER
                val score =
                  (if (ageHours <= 336L) velocity + 1.5 else velocity * 0.5) +
                    (if (isCuratedPod) 0.4 else 0.0)
                score to ep
              }
            }
            .getOrDefault(emptyList())
        }

        val kioskTask = async {
          runCatching {
              fetchSpokenKioskTrending(limit = 6).mapIndexed { idx, ep ->
                val ageBoost =
                  (com.oshostream.app.data.local.SpokenContentPurityGate.computeRecencyScore(
                    ep.publishedDate,
                    today,
                  ) * 8.0)
                (ageBoost + 4.5 - idx * 0.4) to ep
              }
            }
            .getOrDefault(emptyList())
        }

        searchTasks.awaitAll().forEach { scoredCandidates.addAll(it) }
        scoredCandidates.addAll(channelTask.await())
        scoredCandidates.addAll(kioskTask.await())
      }

      val ranked =
        scoredCandidates
          .sortedByDescending { it.first }
          .map { it.second }
          .distinctBy { it.slug }
          .filter { ep ->
            val role =
              channelRoleForHandle(
                ep.creatorHandle.ifBlank { ep.language }.ifBlank { ep.seriesSlug }
              )
            com.oshostream.app.data.local.SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)
          }
          .take(30)

      if (ranked.isNotEmpty()) {
        trendingPodcastCache[cacheKey] = ranked to now
        diskCache?.put("trend_pod_v2:$cacheKey", ranked)
      }
      ranked
    }

  /**
   * Fetches YouTube Osho discourses and verified contemplative/spiritual talks for the Discourses
   * tab. Strictly rejects generic entertainment/news podcasts, audiobooks, shorts, and clickbait
   * jargon.
   */
  suspend fun fetchYouTubeDiscourses(
    languageFilter: String,
    topicQueries: List<String> = emptyList(),
    variationSeed: Int = 0,
    forceRefresh: Boolean = false,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val normTopics =
        topicQueries.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct().take(2)
      val langKey =
        when (languageFilter.lowercase()) {
          "hindi" -> "hindi"
          "english" -> "english"
          else -> "all"
        }
      val cacheKey =
        "${langKey}_v${variationSeed % 3}_${normTopics.joinToString("+").ifBlank { "osho" }}"
      val now = System.currentTimeMillis()
      val today = LocalDate.now()
      if (!forceRefresh && now >= forceRefreshRecsUntilMs) {
        discourseYtCache[cacheKey]?.let { (list, ts) ->
          if (list.isNotEmpty() && now - ts < TRENDING_CACHE_TTL_MS) return@withContext list
        }
        diskCache
          ?.getIfFresh<List<DiscourseEpisode>>("yt_disc:$cacheKey", TRENDING_CACHE_TTL_MS)
          ?.takeIf { it.isNotEmpty() }
          ?.let { hit ->
            discourseYtCache[cacheKey] = hit to now
            return@withContext hit
          }
      }

      val hiQueries =
        listOf(
          "osho hindi discourse meditation full talk",
          "osho ashtavakra mahageeta discourse hindi",
          "osho dhyan yog geeta darshan discourse hindi",
        )
      val enQueries =
        listOf(
          "osho english discourse meditation awareness",
          "osho zen philosophy discourse talk",
          "swami sarvapriyananda vedanta upanishad discourse",
        )
      val seed = kotlin.math.abs(variationSeed)
      val queries =
        buildList {
            normTopics.firstOrNull()?.let { topic ->
              when (langKey) {
                "hindi" -> add("osho $topic discourse hindi")
                "english" -> add("osho $topic discourse english")
                else -> add("osho $topic discourse")
              }
            }
            when (langKey) {
              "hindi" -> {
                add(hiQueries[seed % hiQueries.size])
                add(hiQueries[(seed + 1) % hiQueries.size])
              }
              "english" -> {
                add(enQueries[seed % enQueries.size])
                add(enQueries[(seed + 1) % enQueries.size])
              }
              else -> {
                add(hiQueries[seed % hiQueries.size])
                add(enQueries[seed % enQueries.size])
              }
            }
          }
          .distinct()
          .take(3)

      val discourseHandles = discourseChannelsForLanguage(langKey).map { it.channelHandleOrId }
      val candidates = mutableListOf<Pair<Double, DiscourseEpisode>>()
      coroutineScope {
        val rssTask = async {
          runCatching {
              fetchChannelFeedViaRss(discourseHandles, perChannel = 3).mapIndexed { idx, ep ->
                val isOsho =
                  com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned(
                    "${ep.title} ${ep.seriesTitle}"
                  )
                val base = if (isOsho) 14.0 else 10.5
                (base - idx * 0.3) to ep
              }
            }
            .getOrDefault(emptyList())
        }
        val searchTasks =
          queries.map { q ->
            async {
              val innerTubeDisc =
                runCatching {
                    innerTube
                      .searchDirect(q, InnerTubeSearchFilter.LONG_VIDEOS, useAuthCookies = false)
                      .episodes
                      .filter { ep ->
                        val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                        val role = channelRoleForHandle(cid)
                        (ep.durationMs == 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L) &&
                          com.oshostream.app.data.local.SpokenContentPurityGate
                            .isCleanYouTubeDiscourse(
                              title = ep.title,
                              uploader = ep.seriesTitle,
                              description = ep.description,
                              durationMs = ep.durationMs,
                              channelRole = role,
                            )
                      }
                      .take(10)
                      .mapIndexed { idx, ep ->
                        val isOsho =
                          com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned(
                            "${ep.title} ${ep.seriesTitle}"
                          )
                        (if (isOsho) 13.0 else 9.0) - idx * 0.25 to ep
                      }
                  }
                  .getOrDefault(emptyList())
              if (innerTubeDisc.isNotEmpty()) return@async innerTubeDisc
              networkGate.withPermit {
                runCatching {
                    ensureInit()
                    val yt = ServiceList.YouTube
                    val qh = yt.searchQHFactory.fromQuery(q, listOf("videos"), "")
                    SearchInfo.getInfo(yt, qh)
                      .relatedItems
                      .filterIsInstance<StreamInfoItem>()
                      .filter { !it.isShortFormContent && it.duration >= MIN_SPOKEN_SECONDS }
                      .take(10)
                      .mapIndexedNotNull { idx, item ->
                        val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                        val durMs = item.duration.coerceAtLeast(0L) * 1000L
                        val chHandle = extractChannelHandle(item.uploaderUrl)
                        val role = channelRoleForHandle(chHandle)
                        val title = item.name.orEmpty()
                        val uploader = item.uploaderName.orEmpty()
                        if (
                          !com.oshostream.app.data.local.SpokenContentPurityGate
                            .isCleanYouTubeDiscourse(
                              title = title,
                              uploader = uploader,
                              description = item.shortDescription.orEmpty(),
                              durationMs = durMs,
                              channelRole = role,
                            )
                        ) {
                          return@mapIndexedNotNull null
                        }
                        val thumb =
                          selectCompactThumbnailUrl(item.thumbnails, 480)
                            ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                        val avatar =
                          selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                            ?: chHandle?.let { normalizeMediaUrl(getCachedChannelAvatar(it)) }
                        val estDate = estimateUploadDate(item.uploadDate, item.textualUploadDate)
                        val isOsho =
                          com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned(
                            "$title $uploader"
                          )
                        val score =
                          (if (isOsho) 15.0 else 10.0) +
                            ln(item.viewCount.coerceAtLeast(1000L).toDouble()) - idx * 0.4
                        score to
                          DiscourseEpisode(
                            slug = "ytv:$vid",
                            seriesSlug = chHandle?.let { "ytch:$it" } ?: "ytv:$vid",
                            seriesTitle = uploader.ifBlank { "Osho Discourse" },
                            title = title,
                            index = idx + 1,
                            durationText = formatMsText(durMs),
                            durationMs = durMs,
                            audioUrl = "ytv:$vid",
                            imageUrl = thumb,
                            description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                            language =
                              chHandle
                                ?: if (detectSpokenLanguageHint("$title $uploader") == "hindi")
                                  "hindi"
                                else "english",
                            sourceType = ContentSource.YOUTUBE_VIDEO,
                            publishedDate = estDate?.format(displayDateFormatter) ?: "",
                            channelAvatarUrl = avatar,
                            creatorHandle = chHandle.orEmpty(),
                          )
                      }
                  }
                  .getOrDefault(emptyList())
              }
            }
          }
        candidates.addAll(rssTask.await())
        searchTasks.awaitAll().forEach { candidates.addAll(it) }
      }

      val finalDiscourses =
        candidates
          .sortedByDescending { it.first }
          .map { it.second }
          .distinctBy { it.slug }
          .filter { ep ->
            val role = channelRoleForHandle(ep.creatorHandle.ifBlank { ep.seriesSlug })
            com.oshostream.app.data.local.SpokenContentPurityGate.isCleanYouTubeDiscourse(
              title = ep.title,
              uploader = ep.seriesTitle,
              description = ep.description,
              tags = ep.tags,
              youtubeCategory = ep.youtubeCategory,
              durationMs = ep.durationMs,
              channelRole = role,
            )
          }
          .take(20)
      if (finalDiscourses.isNotEmpty()) {
        discourseYtCache[cacheKey] = finalDiscourses to now
        diskCache?.put("yt_disc:$cacheKey", finalDiscourses)
      }
      finalDiscourses
    }

  /**
   * Loads the next continuation page of spoken podcasts/talks for infinite scroll on Home using
   * stored NewPipe Search `Page` cursors, strictly filtered against AI-slop and clickbait.
   */
  suspend fun fetchMoreDiscoveryPodcasts(
    languageFilter: String,
    topicQueries: List<String>,
    existingSlugs: Set<String> = emptySet(),
    limit: Int = 16,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val langKey = languageFilter.lowercase()
      val now = System.currentTimeMillis()
      val today = LocalDate.now()
      val out = mutableListOf<DiscourseEpisode>()

      // 1. Advance direct InnerTube search continuation cursors first (fastest + paginated
      // infinitely)
      val innerTubeCursors =
        innerTubeSearchCursors.entries
          .filter { (key, tok) -> !tok.isNullOrBlank() && key.startsWith("${langKey}:") }
          .take(3)
      for ((cursorKey, tok) in innerTubeCursors) {
        if (out.size >= limit || tok.isNullOrBlank()) continue
        val queryText = cursorKey.substringAfter(':', "")
        val res =
          runCatching {
              innerTube.searchDirect(
                query = queryText,
                filter = InnerTubeSearchFilter.LONG_VIDEOS,
                continuation = tok,
                useAuthCookies = false,
              )
            }
            .getOrNull() ?: continue
        innerTubeSearchCursors[cursorKey] = res.continuationToken
        res.episodes
          .filter { ep ->
            ep.slug !in existingSlugs &&
              (ep.durationMs == 0L || ep.durationMs >= MIN_PODCAST_DISCOVERY_SECONDS * 1000L) &&
              !isSlopOrClickbait(ep.title, ep.seriesTitle, ep.durationMs / 1000L)
          }
          .forEach { if (out.size < limit) out.add(it) }
      }

      // 2. Also expand live YTM Podcasts hub continuation pages when more needed
      if (out.size < limit && !podcastHubCursor.isNullOrBlank()) {
        val moreHub =
          runCatching { fetchYouTubeMusicPodcastsHub(loadMore = true).episodes }
            .getOrDefault(emptyList())
        moreHub
          .filter { ep ->
            ep.slug !in existingSlugs &&
              !isSlopOrClickbait(ep.title, ep.seriesTitle, ep.durationMs / 1000L)
          }
          .forEach { if (out.size < limit) out.add(it) }
      }

      // 3. Fallback to NewPipe discovery cursors only if direct InnerTube needs more
      val matchingEntries =
        if (out.size < limit) {
          discoverySearchCursors.entries
            .filter { (key, page) -> page != null && key.startsWith("${langKey}:") }
            .take(3)
        } else emptyList()

      for ((cursorKey, page) in matchingEntries) {
        if (out.size >= limit) break
        val queryText = cursorKey.substringAfter(':', "")
        if (queryText.isBlank() || page == null) continue
        val batch =
          networkGate.withPermit {
            runCatching {
                ensureInit()
                val yt = ServiceList.YouTube
                val qh = yt.searchQHFactory.fromQuery(queryText, listOf("videos"), "")
                val moreInfo = SearchInfo.getMoreItems(yt, qh, page)
                discoverySearchCursors[cursorKey] = moreInfo.nextPage
                moreInfo.items
                  .filterIsInstance<StreamInfoItem>()
                  .filter {
                    val title = it.name.orEmpty()
                    val uploader = it.uploaderName.orEmpty()
                    !it.isShortFormContent &&
                      it.duration >= MIN_PODCAST_DISCOVERY_SECONDS &&
                      !isSlopOrClickbait(title, uploader, it.duration)
                  }
                  .mapIndexedNotNull { idx, item ->
                    val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                    val slug = "ytv:$vid"
                    if (slug in existingSlugs) return@mapIndexedNotNull null
                    val durMs = item.duration.coerceAtLeast(0L) * 1000L
                    val thumb =
                      selectCompactThumbnailUrl(item.thumbnails, 480)
                        ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                    val chHandle = extractChannelHandle(item.uploaderUrl)
                    val avatar =
                      selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                        ?: chHandle?.let { normalizeMediaUrl(getCachedChannelAvatar(it)) }
                    if (!avatar.isNullOrBlank() && !chHandle.isNullOrBlank()) {
                      channelAvatarCache[chHandle] = avatar to now
                      prefs?.setCachedChannelAvatar(chHandle, avatar)
                    }
                    val estDate = estimateUploadDate(item.uploadDate, item.textualUploadDate)
                    DiscourseEpisode(
                      slug = slug,
                      seriesSlug = chHandle?.let { "ytch:$it" } ?: slug,
                      seriesTitle = item.uploaderName?.takeIf { it.isNotBlank() } ?: "Podcast",
                      title = item.name ?: "Talk ${idx + 1}",
                      index = idx + 1,
                      durationText = formatMsText(durMs),
                      durationMs = durMs,
                      audioUrl = slug,
                      imageUrl = thumb,
                      description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                      language = chHandle ?: "",
                      sourceType = ContentSource.YOUTUBE_CHANNEL,
                      publishedDate = estDate?.format(displayDateFormatter) ?: "",
                      channelAvatarUrl = avatar,
                      creatorHandle = chHandle.orEmpty(),
                    )
                  }
              }
              .getOrDefault(emptyList())
          }
        out.addAll(batch)
      }

      // If cursors were exhausted, expand fresh secondary topic queries
      if (out.isEmpty() && topicQueries.isNotEmpty()) {
        val freshQuery =
          topicQueries.firstOrNull { !discoverySearchCursors.containsKey("${langKey}:$it") }
            ?: topicQueries.first()
        networkGate.withPermit {
          runCatching {
            ensureInit()
            val yt = ServiceList.YouTube
            val effQ =
              if (langKey == "hindi" && !freshQuery.contains("hindi", true))
                "$freshQuery hindi podcast"
              else "$freshQuery deep podcast"
            val qh = yt.searchQHFactory.fromQuery(effQ, listOf("videos"), "")
            val info = SearchInfo.getInfo(yt, qh)
            discoverySearchCursors["${langKey}:$effQ"] = info.nextPage
            info.relatedItems
              .filterIsInstance<StreamInfoItem>()
              .filter {
                !it.isShortFormContent &&
                  it.duration >= MIN_PODCAST_DISCOVERY_SECONDS &&
                  !isSlopOrClickbait(it.name.orEmpty(), it.uploaderName.orEmpty(), it.duration)
              }
              .take(limit)
              .forEachIndexed { idx, item ->
                val vid = extractVideoId(item.url) ?: return@forEachIndexed
                val slug = "ytv:$vid"
                if (slug in existingSlugs) return@forEachIndexed
                val durMs = item.duration.coerceAtLeast(0L) * 1000L
                val thumb =
                  selectCompactThumbnailUrl(item.thumbnails, 480)
                    ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                val chHandle = extractChannelHandle(item.uploaderUrl)
                val avatar =
                  selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                    ?: chHandle?.let { normalizeMediaUrl(getCachedChannelAvatar(it)) }
                val estDate = estimateUploadDate(item.uploadDate, item.textualUploadDate)
                out.add(
                  DiscourseEpisode(
                    slug = slug,
                    seriesSlug = chHandle?.let { "ytch:$it" } ?: slug,
                    seriesTitle = item.uploaderName?.takeIf { it.isNotBlank() } ?: "Podcast",
                    title = item.name ?: "Talk ${idx + 1}",
                    index = idx + 1,
                    durationText = formatMsText(durMs),
                    durationMs = durMs,
                    audioUrl = slug,
                    imageUrl = thumb,
                    description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                    language = chHandle ?: "",
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    publishedDate = estDate?.format(displayDateFormatter) ?: "",
                    channelAvatarUrl = avatar,
                  )
                )
              }
          }
        }
      }
      out.distinctBy { it.slug }.take(limit)
    }

  suspend fun fetchChannelRecentEpisodes(
    channelHandles: List<String>,
    perChannel: Int = 3,
    forceRefresh: Boolean = false,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      if (channelHandles.isEmpty()) return@withContext emptyList()
      val now = System.currentTimeMillis()
      val bypassCache = forceRefresh || now < forceRefreshRecsUntilMs
      val tasks =
        channelHandles.distinct().take(6).map { handle ->
          async {
            if (!bypassCache) {
              val cached = channelEpisodesCache[handle]
              if (cached != null && now - cached.second < CHANNEL_EPISODES_CACHE_TTL_MS) {
                return@async cached.first.take(perChannel)
              }
              diskCache
                ?.getIfFresh<List<DiscourseEpisode>>(
                  "ch_eps_v2:$handle",
                  CHANNEL_EPISODES_CACHE_TTL_MS,
                )
                ?.takeIf { it.isNotEmpty() }
                ?.let { diskHit ->
                  channelEpisodesCache[handle] = diskHit to now
                  return@async diskHit.take(perChannel)
                }
            }
            val fetched =
              networkGate.withPermit {
                runCatching {
                    ensureInit()
                    val yt = ServiceList.YouTube
                    val info = ChannelInfo.getInfo(yt, handleToChannelUrl(handle))
                    info.id
                      ?.takeIf { it.startsWith("UC") }
                      ?.let { prefs?.setCachedChannelUcId(handle, it) }
                    val avatar = selectCompactThumbnailUrl(info.avatars, 240)
                    if (!avatar.isNullOrBlank()) {
                      channelAvatarCache[handle] = avatar to now
                      prefs?.setCachedChannelAvatar(handle, avatar)
                    }
                    val targetTabs =
                      buildList {
                          info.tabs
                            .firstOrNull { it.contentFilters.contains(ChannelTabs.PODCASTS) }
                            ?.let { add(it) }
                          info.tabs
                            .firstOrNull { it.contentFilters.contains(ChannelTabs.VIDEOS) }
                            ?.let { add(it) }
                          info.tabs
                            .firstOrNull { it.contentFilters.contains(ChannelTabs.LIVESTREAMS) }
                            ?.let { add(it) }
                        }
                        .ifEmpty { info.tabs.take(1) }

                    val rawStreams = mutableListOf<StreamInfoItem>()
                    for (tab in targetTabs) {
                      val items =
                        runCatching { ChannelTabInfo.getInfo(yt, tab).relatedItems }
                          .getOrDefault(emptyList())
                          .filterIsInstance<StreamInfoItem>()
                      rawStreams.addAll(items)
                      if (
                        rawStreams.count {
                          !it.isShortFormContent && it.duration >= MIN_SPOKEN_SECONDS
                        } >= perChannel + 2
                      ) {
                        break
                      }
                    }

                    rawStreams
                      .filter {
                        !it.isShortFormContent &&
                          it.duration >= MIN_SPOKEN_SECONDS &&
                          !isSlopOrClickbait(it.name.orEmpty(), info.name.orEmpty(), it.duration)
                      }
                      .distinctBy { extractVideoId(it.url) ?: it.url }
                      .take(perChannel + 2)
                      .mapIndexedNotNull { idx, item ->
                        val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                        val durMs = item.duration.coerceAtLeast(0L) * 1000L
                        val thumb =
                          selectCompactThumbnailUrl(item.thumbnails, 480)
                            ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                        DiscourseEpisode(
                          slug = "ytv:$vid",
                          seriesSlug = "ytch:$handle",
                          seriesTitle = info.name ?: handle,
                          title = item.name ?: "Episode ${idx + 1}",
                          index = idx + 1,
                          durationText = formatMsText(durMs),
                          durationMs = durMs,
                          audioUrl = "ytv:$vid",
                          imageUrl = thumb,
                          description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                          language = handle,
                          sourceType = ContentSource.YOUTUBE_CHANNEL,
                          publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
                          channelAvatarUrl = avatar,
                        )
                      }
                  }
                  .getOrDefault(emptyList())
              }
            if (fetched.isNotEmpty()) {
              channelEpisodesCache[handle] = fetched to now
              diskCache?.put("ch_eps_v2:$handle", fetched)
            }
            fetched.take(perChannel)
          }
        }
      val perChannelLists = tasks.awaitAll()
      val interleaved = mutableListOf<DiscourseEpisode>()
      val maxLen = perChannelLists.maxOfOrNull { it.size } ?: 0
      for (i in 0 until maxLen) {
        for (list in perChannelLists) {
          list.getOrNull(i)?.let { interleaved.add(it) }
        }
      }
      interleaved.distinctBy { it.slug }
    }

  suspend fun fetchRecommendedAudiobooks(
    language: String,
    topicHint: String? = null,
    secondaryTopics: List<String> = emptyList(),
    searchHints: List<String> = emptyList(),
    variationSeed: Int = 0,
  ): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      val curatedBaseline = curatedAudiobooksForLanguage(language)
      val normTopic = topicHint?.trim()?.lowercase()?.ifBlank { null }
      val secondary =
        secondaryTopics
          .firstOrNull { !it.equals(normTopic, ignoreCase = true) }
          ?.trim()
          ?.lowercase()
      val liveSearchHint = searchHints.firstOrNull { it.isNotBlank() }?.trim()
      val hintSlug =
        liveSearchHint?.lowercase()?.replace(NON_ALNUM_INDIC_RUN_REGEX, "_")?.take(24)
          ?: "none"
      val cacheKey =
        "v5_${language.lowercase()}_${normTopic ?: "diverse"}_${secondary ?: "none"}_${hintSlug}_${variationSeed % 4}"
      val cached =
        if (System.currentTimeMillis() >= forceRefreshRecsUntilMs) homeAudiobookCache[cacheKey]
        else null
      if (
        cached != null &&
          System.currentTimeMillis() - cached.second < HOME_BOOKS_CACHE_TTL_MS &&
          cached.first.size >= 10
      ) {
        return@withContext (cached.first + curatedBaseline)
          .distinctBy {
            com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug)
          }
          .take(36)
      }
      if (System.currentTimeMillis() >= forceRefreshRecsUntilMs) {
        diskCache
          ?.getIfFresh<List<DiscourseSeries>>("home_books_v4:$cacheKey", HOME_BOOKS_CACHE_TTL_MS)
          ?.takeIf { it.size >= 10 }
          ?.let { diskHit ->
            val enrichedHit = enrichBookCoversWithOpenLibrary(diskHit)
            homeAudiobookCache[cacheKey] = enrichedHit to System.currentTimeMillis()
            return@withContext (enrichedHit + curatedBaseline)
              .distinctBy {
                com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug)
              }
              .take(36)
          }
      }

      val langWord =
        when (language.lowercase()) {
          "hindi" -> "hindi"
          "english" -> "english"
          else -> ""
        }
      val hindiExplorePool =
        listOf(
          "hindi sahitya classic upanyas full audiobook",
          "munshi premchand godaan gaban nirmala full audiobook hindi",
          "dharmveer bharati amrita pritam hindi full audiobook",
          "ramdhari singh dinkar mahadevi verma full audiobook hindi",
          "swami vivekananda rabindranath tagore hindi full audiobook",
          "chanakya neeti arthashastra full audiobook hindi",
          "harivansh rai bachchan madhushala katha hindi audiobook",
          "world classic literature novel full hindi audiobook",
          "indian philosophy history book full audiobook hindi",
        )
      val englishExplorePool =
        listOf(
          "classic literature unabridged full audiobook librivox",
          "stoicism philosophy marcus aurelius seneca full audiobook",
          "dostoevsky tolstoy kafka full audiobook unabridged",
          "carl jung psychology philosophy full audiobook",
          "world history biography unabridged full audiobook",
          "carl sagan feynman darwin science full audiobook",
          "vedanta upanishads bhagavad gita english audiobook",
          "greatest audiobooks full classic novel unabridged",
        )
      val dynamicPool =
        when (language.lowercase()) {
          "hindi" -> hindiExplorePool
          "english" -> englishExplorePool
          else -> hindiExplorePool.take(4) + englishExplorePool.take(4)
        }
      val seedIdx = kotlin.math.abs(variationSeed)
      val rotated1 = dynamicPool[seedIdx % dynamicPool.size]
      val rotated2 = dynamicPool[(seedIdx + 2) % dynamicPool.size]
      val rotated3 = dynamicPool[(seedIdx + 4) % dynamicPool.size]
      val rotated4 = dynamicPool[(seedIdx + 6) % dynamicPool.size]
      val primaryTopicQuery =
        when {
          !liveSearchHint.isNullOrBlank() -> "$liveSearchHint full audiobook $langWord".trim()
          !normTopic.isNullOrBlank() -> "$normTopic full audiobook $langWord".trim()
          else -> rotated1
        }
      val secondaryQuery =
        when {
          !secondary.isNullOrBlank() -> "$secondary full audiobook $langWord".trim()
          !normTopic.isNullOrBlank() && !liveSearchHint.isNullOrBlank() ->
            "$normTopic full audiobook $langWord".trim()
          else -> rotated2
        }

      val queries: List<Pair<String, YouTubeFilterMode>> =
        if (language.equals("hindi", true)) {
          listOf(
              primaryTopicQuery to YouTubeFilterMode.AUDIOBOOKS,
              rotated1 to YouTubeFilterMode.AUDIOBOOKS,
              rotated2 to YouTubeFilterMode.SPOKEN,
              rotated3 to YouTubeFilterMode.AUDIOBOOKS,
              rotated4 to YouTubeFilterMode.AUDIOBOOKS,
              "hindi classic upanyas novel playlist audiobook" to YouTubeFilterMode.PLAYLISTS,
            )
            .distinctBy { it.first.lowercase() }
        } else {
          listOf(
              primaryTopicQuery to YouTubeFilterMode.AUDIOBOOKS,
              rotated1 to YouTubeFilterMode.AUDIOBOOKS,
              secondaryQuery to YouTubeFilterMode.AUDIOBOOKS,
              rotated3 to YouTubeFilterMode.AUDIOBOOKS,
              rotated4 to YouTubeFilterMode.AUDIOBOOKS,
              "unabridged classic full audiobook playlist" to YouTubeFilterMode.PLAYLISTS,
            )
            .distinctBy { it.first.lowercase() }
        }

      val dynamicCatalogBooksDeferred = async {
        if (language.equals("hindi", true)) {
          runCatching { fetchDynamicArchiveHindiBooks() }.getOrDefault(emptyList())
        } else {
          (runCatching { fetchDynamicArchiveEnglishClassics() }.getOrDefault(emptyList()) +
              runCatching { fetchDynamicLibriVoxBooks(normTopic) }.getOrDefault(emptyList()))
            .distinctBy {
              com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug)
            }
        }
      }

      val audiobookChannelUploadsDeferred = async { emptyList<DiscourseSeries>() }

      val fetchedLists =
        coroutineScope {
          queries
            .map { (q, mode) ->
              async {
                runCatching {
                    search(q, mode, language)
                      .filter { ds ->
                        com.oshostream.app.data.local.SpokenContentPurityGate
                          .isCleanYouTubeAudiobookCandidate(ds)
                      }
                      .take(12)
                  }
                  .getOrDefault(emptyList())
              }
            }
            .awaitAll()
        } + listOf(dynamicCatalogBooksDeferred.await(), audiobookChannelUploadsDeferred.await())

      val interleaved = mutableListOf<DiscourseSeries>()
      val seenBookKeys = HashSet<String>()
      val maxLen = fetchedLists.maxOfOrNull { it.size } ?: 0
      for (i in 0 until maxLen) {
        for (list in fetchedLists) {
          val item = list.getOrNull(i) ?: continue
          val cleanItem =
            item.copy(
              title = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(item.title)
            )
          val bookKey =
            com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(
              cleanItem.title,
              cleanItem.slug,
            )
          if (seenBookKeys.add(bookKey)) {
            interleaved.add(cleanItem)
          }
        }
      }

      if (interleaved.isNotEmpty()) {
        val enrichedInterleaved = enrichBookCoversWithOpenLibrary(interleaved.take(36))
        homeAudiobookCache[cacheKey] = enrichedInterleaved to System.currentTimeMillis()
        diskCache?.put("home_books_v4:$cacheKey", enrichedInterleaved)
        return@withContext (enrichedInterleaved + enrichBookCoversWithOpenLibrary(curatedBaseline))
          .distinctBy {
            com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug)
          }
          .take(36)
      }
      enrichBookCoversWithOpenLibrary(
        curatedBaseline
          .distinctBy {
            com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug)
          }
          .take(18)
      )
    }

  /**
   * Resolves clean 2:3 portrait book covers from Open Library + Google Books fallback when an
   * audiobook lacks a native portrait book cover, persisting results (including negative lookups)
   * in Room `book_cover_overrides` so each book resolves externally at most once.
   */
  suspend fun enrichBookCoversWithOpenLibrary(books: List<DiscourseSeries>): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      if (books.isEmpty()) return@withContext emptyList()
      var remoteBudget = 36
      books.map { book ->
        val currentUrl = book.imageUrl.orEmpty()
        val needsPortraitCover =
          currentUrl.isBlank() ||
            currentUrl.contains("ytimg.com", ignoreCase = true) ||
            currentUrl.contains("ggpht.com", ignoreCase = true) ||
            currentUrl.contains("archive.org", ignoreCase = true)
        if (!needsPortraitCover) return@map book

        val cleanTitle =
          com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(book.title)
            .substringBefore("—")
            .substringBefore(" - ")
            .replace(BOOK_BY_REGEX, "")
            .replace(BOOK_PAREN_REGEX, "")
            .replace(BOOK_AUDIOBOOK_REGEX, "")
            .trim()
        val cleanAuthor =
          com.oshostream.app.ui.util.DisplayMetaFormatter.extractBookAuthor(
            book.title,
            book.channelName,
          )
        if (cleanTitle.isBlank()) return@map book
        val normKey =
          "ol3:${cleanTitle.lowercase()}|${cleanAuthor.lowercase()}"
            .replace(BOOK_NORM_REGEX, "")
            .take(64)

        val cached = runCatching { dao?.getBookCoverOverride(normKey) }.getOrNull()
        if (cached != null) {
          return@map if (cached.coverUrl.isNotBlank()) book.copy(imageUrl = cached.coverUrl)
          else book
        }
        if (remoteBudget <= 0) return@map book
        remoteBudget--

        val resolvedUrl =
          (fetchOpenLibraryCoverUrl(cleanTitle, cleanAuthor)
              ?: fetchGoogleBooksCoverUrl(cleanTitle, cleanAuthor))
            .orEmpty()
        runCatching {
          dao?.upsertBookCoverOverride(
            BookCoverOverrideEntity(
              normalizedBookKey = normKey,
              title = cleanTitle,
              author = cleanAuthor,
              coverUrl = resolvedUrl,
              fetchedAt = System.currentTimeMillis(),
            )
          )
        }
        if (resolvedUrl.isNotBlank()) book.copy(imageUrl = resolvedUrl) else book
      }
    }

  private suspend fun fetchOpenLibraryCoverUrl(title: String, author: String): String? =
    withContext(Dispatchers.IO) {
      networkGate.withPermit {
        fun queryCover(url: String): String? =
          runCatching {
              val req =
                okhttp3.Request.Builder()
                  .url(url)
                  .header(
                    "User-Agent",
                    "CadenceAudioApp/1.0 (https://github.com/ShivanshSingh158/cadence)",
                  )
                  .build()
              httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val docs =
                  jsonCodec.parseToJsonElement(body).jsonObject["docs"]?.jsonArray
                    ?: return@use null
                val coverId =
                  docs.firstNotNullOfOrNull { el ->
                    el.jsonObject["cover_i"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                  } ?: return@use null
                "https://covers.openlibrary.org/b/id/$coverId-M.jpg?default=false"
              }
            }
            .getOrNull()

        val encTitle = java.net.URLEncoder.encode(title, "UTF-8")
        if (author.isNotBlank()) {
          val encAuthor = java.net.URLEncoder.encode(author, "UTF-8")
          queryCover(
            "https://openlibrary.org/search.json?title=$encTitle&author=$encAuthor&limit=3"
          ) ?: queryCover("https://openlibrary.org/search.json?title=$encTitle&limit=3")
        } else {
          queryCover("https://openlibrary.org/search.json?title=$encTitle&limit=3")
        }
      }
    }

  private suspend fun fetchGoogleBooksCoverUrl(title: String, author: String): String? =
    withContext(Dispatchers.IO) {
      networkGate.withPermit {
        runCatching {
            val rawQ = if (author.isNotBlank()) "$title $author" else title
            val encQ = java.net.URLEncoder.encode(rawQ, "UTF-8")
            val req =
              okhttp3.Request.Builder()
                .url(
                  "https://www.googleapis.com/books/v1/volumes?q=$encQ&maxResults=3&printType=books"
                )
                .header(
                  "User-Agent",
                  "CadenceAudioApp/1.0 (https://github.com/ShivanshSingh158/cadence)",
                )
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) return@use null
              val body = resp.body?.string().orEmpty()
              if (body.isBlank()) return@use null
              val items =
                jsonCodec.parseToJsonElement(body).jsonObject["items"]?.jsonArray ?: return@use null
              items.firstNotNullOfOrNull { el ->
                val links = el.jsonObject["volumeInfo"]?.jsonObject?.get("imageLinks")?.jsonObject
                val rawThumb =
                  links?.get("thumbnail")?.jsonPrimitive?.contentOrNull
                    ?: links?.get("smallThumbnail")?.jsonPrimitive?.contentOrNull
                rawThumb?.replace("http://", "https://")?.replace("&edge=curl", "")?.takeIf {
                  it.isNotBlank()
                }
              }
            }
          }
          .getOrNull()
      }
    }

  private suspend fun fetchDynamicArchiveHindiBooks(): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      val cacheKey = "archive_hindi_books_v3"
      diskCache
        ?.getIfFresh<List<DiscourseSeries>>(cacheKey, HOME_BOOKS_CACHE_TTL_MS)
        ?.takeIf { it.isNotEmpty() }
        ?.let {
          return@withContext it
        }

      networkGate.withPermit {
        runCatching {
            val q =
              java.net.URLEncoder.encode(
                "((language:(Hindi OR hindi) OR title:(Premchand OR Godaan OR Gaban OR Nirmala OR Karmabhoomi OR Mansarovar OR Rashmirathi OR Madhushala OR Pinjar OR Gunahon OR गोदान OR प्रेमचंद OR गबन OR निर्मला)) AND mediatype:audio AND NOT title:(Episode OR Podcast))",
                "UTF-8",
              )
            val url =
              "https://archive.org/advancedsearch.php?q=$q&fl[]=identifier,title,creator,downloads&sort[]=downloads+desc&rows=24&page=1&output=json"
            val req =
              okhttp3.Request.Builder()
                .url(url)
                .header(
                  "User-Agent",
                  "CadenceAudioApp/1.0 (https://github.com/ShivanshSingh158/cadence)",
                )
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) return@use emptyList()
              val body = resp.body?.string().orEmpty()
              if (body.isBlank()) return@use emptyList()
              val docs =
                jsonCodec
                  .parseToJsonElement(body)
                  .jsonObject["response"]
                  ?.jsonObject
                  ?.get("docs")
                  ?.jsonArray ?: return@use emptyList()
              val epRegex = EPISODE_TAG_REGEX
              docs
                .mapNotNull { el ->
                  val obj = el.jsonObject
                  val id = obj["identifier"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                  val rawTitle =
                    obj["title"]
                      ?.let { t ->
                        runCatching { t.jsonPrimitive.contentOrNull }.getOrNull()
                          ?: runCatching { t.jsonArray.firstOrNull()?.jsonPrimitive?.contentOrNull }
                            .getOrNull()
                      }
                      .orEmpty()
                  val cleanTitle =
                    com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(rawTitle)
                  val creator =
                    obj["creator"]
                      ?.let { c ->
                        runCatching { c.jsonPrimitive.contentOrNull }.getOrNull()
                          ?: runCatching { c.jsonArray.firstOrNull()?.jsonPrimitive?.contentOrNull }
                            .getOrNull()
                      }
                      .orEmpty()
                      .ifBlank { "Hindi Classic" }
                  if (id.isBlank() || cleanTitle.isBlank()) return@mapNotNull null
                  if (epRegex.containsMatchIn(rawTitle)) return@mapNotNull null
                  val eval =
                    com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                      title = "$cleanTitle unabridged audiobook",
                      uploader = "$creator archive.org",
                      durationMs = 7_200_000L,
                      episodeCount = 6,
                      isAudiobookContext = true,
                    )
                  if (!eval.isClean) return@mapNotNull null
                  val query = "$cleanTitle $creator full audiobook hindi".trim()
                  DiscourseSeries(
                    slug = "yts:hindi:arch_$id:$query",
                    title = cleanTitle,
                    language = "Hindi • Audiobook",
                    episodeCount = 1,
                    imageUrl = null,
                    sourceType = ContentSource.YOUTUBE_PLAYLIST,
                    channelId = null,
                    channelName = creator,
                  )
                }
                .distinctBy {
                  com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(
                    it.title,
                    it.slug,
                  )
                }
                .also { parsed -> if (parsed.isNotEmpty()) diskCache?.put(cacheKey, parsed) }
            }
          }
          .getOrDefault(emptyList())
      }
    }

  private suspend fun fetchDynamicArchiveEnglishClassics(): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      val cacheKey = "archive_english_books_v2"
      diskCache
        ?.getIfFresh<List<DiscourseSeries>>(cacheKey, HOME_BOOKS_CACHE_TTL_MS)
        ?.takeIf { it.isNotEmpty() }
        ?.let {
          return@withContext it
        }

      networkGate.withPermit {
        runCatching {
            val q =
              java.net.URLEncoder.encode(
                "(subject:(philosophy OR meditation OR classics OR stoicism OR literature OR history) AND collection:librivoxaudio AND mediatype:audio AND NOT title:(Episode OR Podcast))",
                "UTF-8",
              )
            val url =
              "https://archive.org/advancedsearch.php?q=$q&fl[]=identifier,title,creator,downloads&sort[]=downloads+desc&rows=24&page=1&output=json"
            val req =
              okhttp3.Request.Builder()
                .url(url)
                .header(
                  "User-Agent",
                  "CadenceAudioApp/1.0 (https://github.com/ShivanshSingh158/cadence)",
                )
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) return@use emptyList()
              val body = resp.body?.string().orEmpty()
              if (body.isBlank()) return@use emptyList()
              val docs =
                jsonCodec
                  .parseToJsonElement(body)
                  .jsonObject["response"]
                  ?.jsonObject
                  ?.get("docs")
                  ?.jsonArray ?: return@use emptyList()
              val epRegex = EPISODE_TAG_REGEX
              docs
                .mapNotNull { el ->
                  val obj = el.jsonObject
                  val id = obj["identifier"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                  val rawTitle =
                    obj["title"]
                      ?.let { t ->
                        runCatching { t.jsonPrimitive.contentOrNull }.getOrNull()
                          ?: runCatching { t.jsonArray.firstOrNull()?.jsonPrimitive?.contentOrNull }
                            .getOrNull()
                      }
                      .orEmpty()
                  val cleanTitle =
                    com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(rawTitle)
                  val creator =
                    obj["creator"]
                      ?.let { c ->
                        runCatching { c.jsonPrimitive.contentOrNull }.getOrNull()
                          ?: runCatching { c.jsonArray.firstOrNull()?.jsonPrimitive?.contentOrNull }
                            .getOrNull()
                      }
                      .orEmpty()
                      .ifBlank { "Classic Archive" }
                  if (id.isBlank() || cleanTitle.isBlank()) return@mapNotNull null
                  if (epRegex.containsMatchIn(rawTitle)) return@mapNotNull null
                  val eval =
                    com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                      title = "$cleanTitle unabridged audiobook",
                      uploader = "$creator archive.org",
                      durationMs = 7_200_000L,
                      episodeCount = 6,
                      isAudiobookContext = true,
                    )
                  if (!eval.isClean) return@mapNotNull null
                  val query = "$cleanTitle $creator full audiobook unabridged".trim()
                  DiscourseSeries(
                    slug = "yts:english:arch_$id:$query",
                    title = cleanTitle,
                    language = "English • Audiobook",
                    episodeCount = 1,
                    imageUrl = null,
                    sourceType = ContentSource.YOUTUBE_PLAYLIST,
                    channelId = null,
                    channelName = creator,
                  )
                }
                .distinctBy {
                  com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(
                    it.title,
                    it.slug,
                  )
                }
                .also { parsed -> if (parsed.isNotEmpty()) diskCache?.put(cacheKey, parsed) }
            }
          }
          .getOrDefault(emptyList())
      }
    }

  private suspend fun fetchDynamicLibriVoxBooks(topicHint: String?): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      val genre = topicHint?.takeIf { it.isNotBlank() } ?: "Philosophy"
      val cacheKey = "librivox_v1:${genre.lowercase()}"
      diskCache
        ?.getIfFresh<List<DiscourseSeries>>(cacheKey, HOME_BOOKS_CACHE_TTL_MS)
        ?.takeIf { it.isNotEmpty() }
        ?.let {
          return@withContext it
        }

      networkGate.withPermit {
        runCatching {
            val encGenre =
              java.net.URLEncoder.encode(genre.replaceFirstChar { it.uppercase() }, "UTF-8")
            val url =
              "https://librivox.org/api/feed/audiobooks/?format=json&extended=1&genre=$encGenre&limit=8"
            val req =
              okhttp3.Request.Builder()
                .url(url)
                .header(
                  "User-Agent",
                  "CadenceAudioApp/1.0 (https://github.com/ShivanshSingh158/cadence)",
                )
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) return@use emptyList()
              val body = resp.body?.string().orEmpty()
              if (body.isBlank()) return@use emptyList()
              val booksArr =
                jsonCodec.parseToJsonElement(body).jsonObject["books"]?.jsonArray
                  ?: return@use emptyList()
              booksArr
                .mapNotNull { el ->
                  val obj = el.jsonObject
                  val id = obj["id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                  val rawTitle = obj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                  val cleanTitle =
                    com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(rawTitle)
                  val totalSecs =
                    obj["totaltimesecs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                  val lang =
                    obj["language"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank {
                      "English"
                    }
                  if (id.isBlank() || cleanTitle.isBlank() || totalSecs < 1800L)
                    return@mapNotNull null
                  val authorsArr = obj["authors"]?.jsonArray
                  val authorName =
                    authorsArr
                      ?.firstOrNull()
                      ?.jsonObject
                      ?.let { a ->
                        listOfNotNull(
                            a["first_name"]?.jsonPrimitive?.contentOrNull?.trim(),
                            a["last_name"]?.jsonPrimitive?.contentOrNull?.trim(),
                          )
                          .filter { it.isNotBlank() }
                          .joinToString(" ")
                      }
                      .orEmpty()
                      .ifBlank { "LibriVox Classic" }
                  val hours = (totalSecs / 3600L).coerceAtLeast(1L)
                  val query = "$cleanTitle $authorName full audiobook $lang".trim()
                  DiscourseSeries(
                    slug = "yts:${lang.lowercase()}:lv_$id:$query",
                    title = cleanTitle,
                    language = "$lang • ${hours}h unabridged",
                    episodeCount =
                      (obj["num_sections"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 1)
                        .coerceAtLeast(1),
                    imageUrl = null,
                    sourceType = ContentSource.YOUTUBE_PLAYLIST,
                    channelId = null,
                    channelName = authorName,
                  )
                }
                .also { parsed -> if (parsed.isNotEmpty()) diskCache?.put(cacheKey, parsed) }
            }
          }
          .getOrDefault(emptyList())
      }
    }

  suspend fun fetchAudiobookPlaylists(language: String): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      val queries =
        when (language.lowercase()) {
          "hindi" ->
            listOf("hindi audiobook full playlist", "hindi upanyas kahani audiobook series")
          "english" ->
            listOf("full audiobook playlist series", "unabridged classic audiobook chapters")
          else ->
            listOf(
              "hindi audiobook full chapters playlist",
              "hindi sahitya upanyas audiobook series",
              "unabridged audiobook full chapters playlist",
              "classic literature full audiobook playlist",
            )
        }
      val lists = coroutineScope {
        queries
          .map { q ->
            async {
              runCatching {
                  search(q, YouTubeFilterMode.PLAYLISTS, language).filter { it.episodeCount >= 2 }
                }
                .getOrDefault(emptyList())
            }
          }
          .awaitAll()
      }
      val merged =
        lists
          .flatten()
          .distinctBy {
            com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug)
          }
          .take(24)
      enrichBookCoversWithOpenLibrary(merged)
    }

  suspend fun search(
    query: String,
    mode: YouTubeFilterMode,
    languageHint: String = "all",
  ): List<DiscourseSeries> =
    withContext(Dispatchers.IO) {
      ensureInit()
      val q = query.trim()
      if (q.isBlank()) return@withContext emptyList()

      val yt = ServiceList.YouTube
      val qCacheKey = "${mode.name}|${languageHint.lowercase()}|${q.lowercase()}"
      searchResultLruCache[qCacheKey]?.let { (cachedHits, cachedAt) ->
        if (cachedHits.isNotEmpty() && System.currentTimeMillis() - cachedAt < SEARCH_LRU_TTL_MS) {
          return@withContext cachedHits
        }
      }
      val effectiveQuery =
        when (mode) {
          YouTubeFilterMode.AUDIOBOOKS -> {
            val base = if (q.contains("audiobook", true)) q else "$q full audiobook"
            if (languageHint == "hindi" && !base.contains("hindi", true)) "$base hindi" else base
          }
          YouTubeFilterMode.SPOKEN -> {
            if (languageHint == "hindi" && !q.contains("hindi", true)) "$q hindi" else q
          }
          else -> q
        }

      val contentFilters =
        when (mode) {
          YouTubeFilterMode.PLAYLISTS -> listOf("playlists")
          YouTubeFilterMode.CHANNELS -> listOf("channels")
          else -> emptyList()
        }

      // Fast direct InnerTube `/youtubei/v1/search` across WEB (+ WEB_REMIX shows on SPOKEN) before
      // NewPipe HTML fallback
      val directInnerTubeResults =
        runCatching {
            coroutineScope {
              when (mode) {
                YouTubeFilterMode.FULL_YOUTUBE -> {
                  val res =
                    innerTube.searchDirect(
                      effectiveQuery,
                      options = YouTubeSearchOptions(),
                      allowShortVideos = true,
                    )
                  YouTubeSearchPageResult(orderedItems = res.orderedSearchItems).toLegacySeriesList()
                }
                YouTubeFilterMode.CHANNELS -> {
                  val res = innerTube.searchDirect(effectiveQuery, InnerTubeSearchFilter.CHANNELS)
                  res.channels.filterNot {
                    isSlopOrClickbaitFiltered(
                      it.title,
                      it.channelName.orEmpty(),
                      episodeCount = 4,
                      isSearchContext = true,
                    )
                  }
                }
                YouTubeFilterMode.PLAYLISTS -> {
                  val res = innerTube.searchDirect(effectiveQuery, InnerTubeSearchFilter.PLAYLISTS)
                  res.playlists.filterNot { looksLikeMusic(it.title, it.channelName.orEmpty()) }
                }
                YouTubeFilterMode.AUDIOBOOKS -> {
                  val longTask = async {
                    innerTube.searchDirect(effectiveQuery, InnerTubeSearchFilter.LONG_VIDEOS)
                  }
                  val plTask = async {
                    innerTube.searchDirect(effectiveQuery, InnerTubeSearchFilter.PLAYLISTS)
                  }
                  val longEps =
                    longTask
                      .await()
                      .episodes
                      .filter { ep ->
                        (ep.durationMs == 0L || ep.durationMs >= MIN_AUDIOBOOK_SECONDS * 1000L) &&
                          !isSlopOrClickbait(
                            ep.title,
                            ep.seriesTitle,
                            ep.durationMs / 1000L,
                            isAudiobookContext = true,
                            isSearchContext = true,
                          )
                      }
                      .map { ep ->
                        DiscourseSeries(
                          slug = ep.slug,
                          title = ep.title,
                          language = ep.durationText.ifBlank { "Audiobook" },
                          episodeCount = 1,
                          imageUrl = ep.imageUrl,
                          sourceType = ContentSource.YOUTUBE_VIDEO,
                          channelId = ep.creatorHandle.ifBlank { null },
                          channelName = ep.seriesTitle,
                        )
                      }
                  val pls =
                    plTask.await().playlists.filterNot {
                      looksLikeMusic(it.title, it.channelName.orEmpty())
                    }
                  (pls + longEps).distinctBy { it.slug }
                }
                YouTubeFilterMode.SPOKEN -> {
                  val genTask = async {
                    innerTube.searchDirect(effectiveQuery, InnerTubeSearchFilter.ALL)
                  }
                  val chTask = async { innerTube.searchDirect(q, InnerTubeSearchFilter.CHANNELS) }
                  val plTask = async { innerTube.searchDirect(q, InnerTubeSearchFilter.PLAYLISTS) }
                  val ytmTask = async {
                    runCatching { innerTube.searchDirect(q, InnerTubeSearchFilter.PODCASTS_YTM) }
                      .getOrNull()
                  }
                  val genRes = genTask.await()
                  val chRes = chTask.await()
                  val plRes = plTask.await()
                  val ytmRes = ytmTask.await()
                  val chHits = (chRes.channels + genRes.channels).distinctBy { it.slug }
                  val plHits =
                    (ytmRes?.playlists.orEmpty() + plRes.playlists + genRes.playlists)
                      .distinctBy { it.slug }
                      .filterNot { looksLikeMusic(it.title, it.channelName.orEmpty()) }
                  val epHits =
                    (ytmRes?.episodes.orEmpty() + genRes.episodes)
                      .distinctBy { it.slug }
                      .filter { ep ->
                        (ep.durationMs == 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L) &&
                          !isSlopOrClickbait(
                            ep.title,
                            ep.seriesTitle,
                            ep.durationMs / 1000L,
                            isSearchContext = true,
                          )
                      }
                      .map { ep ->
                        DiscourseSeries(
                          slug = ep.slug,
                          title = ep.title,
                          language = ep.durationText.ifBlank { "Talk" },
                          episodeCount = 1,
                          imageUrl = ep.imageUrl,
                          sourceType = ContentSource.YOUTUBE_VIDEO,
                          channelId = ep.creatorHandle.ifBlank { null },
                          channelName = ep.seriesTitle,
                        )
                      }
                  (chHits.take(4) + plHits.take(10) + epHits).distinctBy { it.slug }
                }
              }
            }
          }
          .getOrDefault(emptyList())

      if (directInnerTubeResults.size >= 4) {
        searchResultLruCache[qCacheKey] = directInnerTubeResults to System.currentTimeMillis()
        return@withContext directInnerTubeResults
      }

      val info =
        if (mode == YouTubeFilterMode.SPOKEN) {
          null
        } else {
          val qh = yt.searchQHFactory.fromQuery(effectiveQuery, contentFilters, "")
          SearchInfo.getInfo(yt, qh)
        }
      val relatedItemsToParse: List<org.schabi.newpipe.extractor.InfoItem> =
        if (mode == YouTubeFilterMode.SPOKEN) {
          coroutineScope {
            val generalTask = async {
              runCatching {
                  SearchInfo.getInfo(
                      yt,
                      yt.searchQHFactory.fromQuery(effectiveQuery, emptyList(), ""),
                    )
                    .relatedItems
                }
                .getOrDefault(emptyList())
            }
            val chTask = async {
              runCatching {
                  SearchInfo.getInfo(yt, yt.searchQHFactory.fromQuery(q, listOf("channels"), ""))
                    .relatedItems
                }
                .getOrDefault(emptyList())
            }
            val plTask = async {
              runCatching {
                  SearchInfo.getInfo(yt, yt.searchQHFactory.fromQuery(q, listOf("playlists"), ""))
                    .relatedItems
                }
                .getOrDefault(emptyList())
            }
            val chItems = chTask.await()
            val plItems = plTask.await()
            val genItems = generalTask.await()
            (chItems.take(6) + plItems.take(12) + genItems)
          }
        } else {
          info?.relatedItems.orEmpty()
        }
      val officialChannelPlaylists =
        if (mode == YouTubeFilterMode.SPOKEN) {
          val qTokens = q.lowercase().split(WHITESPACE_REGEX).filter { it.length >= 3 }
          val matchedCuratedHandle =
            CURATED_CHANNELS.firstOrNull { cur ->
                val tLow = cur.title.lowercase()
                val hLow = cur.channelHandleOrId.lowercase()
                qTokens.any { tok -> tLow.contains(tok) || hLow.contains(tok) }
              }
              ?.channelHandleOrId
          val topChannelUrl =
            matchedCuratedHandle?.let { handleToChannelUrl(it) }
              ?: relatedItemsToParse.filterIsInstance<ChannelInfoItem>().firstOrNull()?.url
          if (!topChannelUrl.isNullOrBlank()) {
            runCatching {
                val chInfo =
                  networkGate.withPermit {
                    ensureInit()
                    ChannelInfo.getInfo(ServiceList.YouTube, topChannelUrl)
                  }
                val chName = chInfo.name.orEmpty()
                val handle = extractChannelHandle(chInfo.url) ?: matchedCuratedHandle
                val plTabs =
                  chInfo.tabs
                    .filter { t ->
                      t.contentFilters.contains(ChannelTabs.PLAYLISTS) ||
                        t.contentFilters.contains(ChannelTabs.PODCASTS)
                    }
                    .take(2)
                plTabs.flatMap { tab ->
                  val tabInfo =
                    runCatching {
                        networkGate.withPermit { ChannelTabInfo.getInfo(ServiceList.YouTube, tab) }
                      }
                      .getOrNull() ?: return@flatMap emptyList()
                  tabInfo.relatedItems.filterIsInstance<PlaylistInfoItem>().take(24).mapNotNull { pl
                    ->
                    val plId = extractPlaylistId(pl.url) ?: return@mapNotNull null
                    val plTitle = pl.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    if (looksLikeMusic(plTitle, chName)) return@mapNotNull null
                    val streamCnt = pl.streamCount.toInt().coerceAtLeast(1)
                    DiscourseSeries(
                      slug = "ytp:$plId",
                      title = plTitle,
                      language = "series",
                      episodeCount = streamCnt,
                      imageUrl = selectCompactThumbnailUrl(pl.thumbnails, 480),
                      sourceType = ContentSource.YOUTUBE_PLAYLIST,
                      channelId = handle,
                      channelName = chName.ifBlank { pl.uploaderName ?: "Series" },
                    )
                  }
                }
              }
              .getOrDefault(emptyList())
          } else emptyList()
        } else emptyList()
      val results = mutableListOf<DiscourseSeries>()

      // Surface matching curated channels immediately on relevant queries
      fun normThumb(raw: String?): String? {
        val t = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return if (t.startsWith("//")) "https:$t" else t
      }
      if (mode == YouTubeFilterMode.SPOKEN || mode == YouTubeFilterMode.CHANNELS) {
        CURATED_CHANNELS.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
          }
          .forEach { cur ->
            results.add(
              DiscourseSeries(
                slug = "ytch:${cur.channelHandleOrId}",
                title = cur.title,
                language = cur.language,
                episodeCount = 0,
                imageUrl = normThumb(getCachedChannelAvatar(cur.channelHandleOrId)),
                sourceType = ContentSource.YOUTUBE_CHANNEL,
                channelId = cur.channelHandleOrId,
                channelName = cur.title,
              )
            )
          }
      }

      officialChannelPlaylists.forEach { officialPl ->
        if (results.none { it.slug == officialPl.slug }) {
          results.add(officialPl)
        }
      }

      for (item in relatedItemsToParse) {
        when (item) {
          is StreamInfoItem -> {
            if (mode == YouTubeFilterMode.PLAYLISTS || mode == YouTubeFilterMode.CHANNELS) continue
            if (item.isShortFormContent) continue
            val durSec = item.duration
            val minSec =
              if (mode == YouTubeFilterMode.AUDIOBOOKS) MIN_AUDIOBOOK_SECONDS
              else MIN_SPOKEN_SECONDS
            if (durSec in 1 until minSec) continue
            val titleStr = item.name.orEmpty()
            val uploaderStr = item.uploaderName.orEmpty()
            if (
              isSlopOrClickbait(
                title = titleStr,
                channel = uploaderStr,
                durationSec = durSec,
                isAudiobookContext = mode == YouTubeFilterMode.AUDIOBOOKS,
                description = item.shortDescription.orEmpty(),
                isSearchContext = true,
              )
            )
              continue

            val videoId = extractVideoId(item.url) ?: continue
            val thumb =
              selectCompactThumbnailUrl(item.thumbnails, 480)
                ?: "https://i.ytimg.com/vi/$videoId/mqdefault.jpg"
            val uploader = item.uploaderName?.takeIf { it.isNotBlank() } ?: "Audiobook"
            val durLabel = formatShortDur(durSec)
            results.add(
              DiscourseSeries(
                slug = "ytv:$videoId",
                title = item.name ?: "Audiobook",
                language = if (durLabel.isNotBlank()) durLabel else "Audiobook",
                episodeCount = 1,
                imageUrl = thumb,
                sourceType = ContentSource.YOUTUBE_VIDEO,
                channelId = extractChannelHandle(item.uploaderUrl),
                channelName = uploader,
              )
            )
          }
          is PlaylistInfoItem -> {
            if (mode == YouTubeFilterMode.CHANNELS) continue
            val plTitle = item.name.orEmpty()
            val plUploader = item.uploaderName.orEmpty()
            val streamCnt = item.streamCount.toInt().coerceAtLeast(1)
            if (plTitle.isBlank() || looksLikeMusic(plTitle, plUploader)) continue
            if (
              mode == YouTubeFilterMode.AUDIOBOOKS &&
                isSlopOrClickbaitFiltered(
                  title = plTitle,
                  channel = plUploader,
                  isAudiobookContext = true,
                  allowHindiDiscourseClutter = true,
                  episodeCount = streamCnt,
                  isSearchContext = true,
                )
            )
              continue
            val plId = extractPlaylistId(item.url) ?: continue
            val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
            val chHandlePl = extractChannelHandle(item.uploaderUrl)
            val plSeries =
              DiscourseSeries(
                slug = "ytp:$plId",
                title = item.name ?: "Show Playlist",
                language = "series",
                episodeCount = streamCnt,
                imageUrl = thumb,
                sourceType = ContentSource.YOUTUBE_PLAYLIST,
                channelId = chHandlePl,
                channelName = item.uploaderName ?: "Series",
              )
            if (results.none { it.slug == plSeries.slug }) {
              results.add(plSeries)
            }
            if (
              !com.oshostream.app.data.local.SpokenContentPurityGate
                .isSuspectedFanCompilationPlaylist(
                  plSeries.title,
                  plSeries.channelName.orEmpty(),
                ) &&
                com.oshostream.app.data.local.SpokenContentPurityGate.isStrictSpokenShowPlaylist(
                  plSeries
                )
            ) {
              dao?.let { safeDao ->
                val nowTs = System.currentTimeMillis()
                graphIoScope.launch {
                  runCatching {
                    safeDao.upsertDiscoveredShows(
                      listOf(
                        DiscoveredShowEntity(
                          playlistSlug = plSeries.slug,
                          parentChannelSlug = chHandlePl?.let { "ytch:$it" } ?: plSeries.slug,
                          parentChannelName = plSeries.channelName.orEmpty(),
                          title = plSeries.title,
                          language =
                            detectSpokenLanguageHint(
                              "${plSeries.title} ${plSeries.channelName.orEmpty()}"
                            ),
                          episodeCount = streamCnt,
                          imageUrl = thumb,
                          topicTagsCsv = q,
                          affinityScore = 0.42f,
                          lastUpdatedAtMs = nowTs,
                        )
                      )
                    )
                  }
                }
              }
            }
          }
          is ChannelInfoItem -> {
            if (mode != YouTubeFilterMode.CHANNELS && mode != YouTubeFilterMode.SPOKEN) continue
            val handle = extractChannelHandle(item.url) ?: continue
            if (looksLikeMusic(item.name ?: "", item.name ?: "")) continue
            val thumb = selectCompactThumbnailUrl(item.thumbnails, 240)
            if (!thumb.isNullOrBlank()) {
              channelAvatarCache[handle] = thumb to System.currentTimeMillis()
              prefs?.setCachedChannelAvatar(handle, thumb)
            }
            val existingIdx = results.indexOfFirst { it.slug == "ytch:$handle" }
            if (existingIdx >= 0) {
              if (results[existingIdx].imageUrl.isNullOrBlank() && !thumb.isNullOrBlank()) {
                results[existingIdx] = results[existingIdx].copy(imageUrl = thumb)
              }
              continue
            }
            results.add(
              DiscourseSeries(
                slug = "ytch:$handle",
                title = item.name ?: handle,
                language = "podcast & channel",
                episodeCount = 0,
                imageUrl = thumb,
                sourceType = ContentSource.YOUTUBE_CHANNEL,
                channelId = handle,
                channelName = item.name,
              )
            )
          }
        }
      }
      if (results.isNotEmpty()) {
        searchResultLruCache[qCacheKey] = results to System.currentTimeMillis()
      }
      results
    }

  private val autocompleteLruCache: MutableMap<String, List<String>> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, List<String>>(64, 0.75f, true) {
        override fun removeEldestEntry(
          eldest: MutableMap.MutableEntry<String, List<String>>?
        ): Boolean = size > 80
      }
    )

  /**
   * Executes a YouTube `/youtubei/v1/search` query preserving native mixed relevance ordering,
   * spell corrections, and continuation pagination. When [spokenOnly] is false (default), returns
   * full unfiltered YouTube results including short videos, music, and all creators; when
   * [spokenOnly] is true, retains only >=6m non-music spoken items while preserving native order.
   */
  suspend fun searchYouTubePage(
    query: String,
    options: YouTubeSearchOptions = YouTubeSearchOptions(),
    continuation: String? = null,
    spokenOnly: Boolean = false,
  ): YouTubeSearchPageResult =
    withContext(Dispatchers.IO) {
      val cleanQ = query.trim()
      if (cleanQ.isBlank() && continuation.isNullOrBlank()) {
        return@withContext YouTubeSearchPageResult()
      }
      val cacheKey =
        if (continuation.isNullOrBlank()) {
          "${cleanQ.lowercase()}|${options.sort.name}|${options.uploadDate.name}|${options.type.name}|${options.duration.name}|$spokenOnly"
        } else null
      if (cacheKey != null) {
        richSearchPageLruCache[cacheKey]?.let { (cached, ts) ->
          if (System.currentTimeMillis() - ts < SEARCH_LRU_TTL_MS && cached.orderedItems.isNotEmpty()) {
            return@withContext cached
          }
        }
      }

      val feed =
        runCatching {
            innerTube.searchDirect(
              query = cleanQ,
              options = options,
              continuation = continuation,
              useAuthCookies = false,
              allowShortVideos = !spokenOnly,
            )
          }
          .getOrDefault(InnerTubeBrowseFeedResult())

      val filteredItems =
        filterSearchItems(feed.orderedSearchItems, spokenOnly = spokenOnly)

      val resolvedPage =
        if (
          filteredItems.isNotEmpty() ||
            !continuation.isNullOrBlank() ||
            feed.spellCorrection != null ||
            !options.isDefault
        ) {
          YouTubeSearchPageResult(
            orderedItems = filteredItems,
            spellCorrection = feed.spellCorrection,
            continuationToken = feed.continuationToken,
          )
        } else {
          // Safe fallback to NewPipe SearchInfo on page 1 if InnerTube returned empty
          val npItems =
            runCatching {
                val contentFilters =
                  when (options.type) {
                    YouTubeSearchType.VIDEO -> listOf("videos")
                    YouTubeSearchType.CHANNEL -> listOf("channels")
                    YouTubeSearchType.PLAYLIST -> listOf("playlists")
                    else -> emptyList()
                  }
                ensureInit()
                val yt = ServiceList.YouTube
                val info = SearchInfo.getInfo(yt, yt.searchQHFactory.fromQuery(cleanQ, contentFilters, ""))
                val rawItems =
                  info.relatedItems.mapNotNull { item ->
                    when (item) {
                      is org.schabi.newpipe.extractor.channel.ChannelInfoItem -> {
                        val handle = extractChannelHandle(item.url) ?: return@mapNotNull null
                        val title = item.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        InnerTubeSearchItem.Channel(
                          DiscourseSeries(
                            slug = "ytch:$handle",
                            title = title,
                            language = "all",
                            episodeCount = 1,
                            imageUrl = selectCompactThumbnailUrl(item.thumbnails, 240),
                            sourceType = ContentSource.YOUTUBE_CHANNEL,
                            channelId = handle,
                            channelName = title,
                          )
                        )
                      }
                      is PlaylistInfoItem -> {
                        val plId = extractPlaylistId(item.url) ?: return@mapNotNull null
                        val title = item.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        InnerTubeSearchItem.Playlist(
                          DiscourseSeries(
                            slug = "ytp:$plId",
                            title = title,
                            language = "series",
                            episodeCount = item.streamCount.toInt().coerceAtLeast(1),
                            imageUrl = selectCompactThumbnailUrl(item.thumbnails, 480),
                            sourceType = ContentSource.YOUTUBE_PLAYLIST,
                            channelName = item.uploaderName?.takeIf { it.isNotBlank() },
                          )
                        )
                      }
                      is StreamInfoItem -> {
                        val vid = extractVideoId(item.url) ?: return@mapNotNull null
                        val title = item.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val durMs = if (item.duration > 0L) item.duration * 1000L else 0L
                        val ep =
                          DiscourseEpisode(
                            slug = "ytv:$vid",
                            seriesSlug =
                              extractChannelHandle(item.uploaderUrl)?.let { "ytch:$it" } ?: "ytv:$vid",
                            seriesTitle = item.uploaderName?.takeIf { it.isNotBlank() } ?: "YouTube",
                            title = title,
                            index = 1,
                            durationText = if (item.duration > 0L) formatShortDur(item.duration) else "",
                            durationMs = durMs,
                            audioUrl = "ytv:$vid",
                            imageUrl =
                              selectCompactThumbnailUrl(item.thumbnails, 480)
                                ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                            sourceType = ContentSource.YOUTUBE_VIDEO,
                            creatorHandle = extractChannelHandle(item.uploaderUrl).orEmpty(),
                            viewCount = item.viewCount.coerceAtLeast(0L),
                          )
                        InnerTubeSearchItem.Video(ep)
                      }
                      else -> null
                    }
                  }
                filterSearchItems(rawItems, spokenOnly = spokenOnly)
              }
              .getOrDefault(emptyList())
          YouTubeSearchPageResult(orderedItems = npItems)
        }

      if (cacheKey != null && resolvedPage.orderedItems.isNotEmpty()) {
        richSearchPageLruCache[cacheKey] = resolvedPage to System.currentTimeMillis()
      }
      resolvedPage
    }

  private fun filterSearchItems(
    items: List<InnerTubeSearchItem>,
    spokenOnly: Boolean,
  ): List<InnerTubeSearchItem> {
    if (!spokenOnly) return items
    return items.filter { item ->
      when (item) {
        is InnerTubeSearchItem.Channel -> true
        is InnerTubeSearchItem.Playlist ->
          !looksLikeMusic(item.series.title, item.series.channelName.orEmpty())
        is InnerTubeSearchItem.Video -> {
          val ep = item.episode
          (ep.durationMs == 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L) &&
            !looksLikeMusic(ep.title, ep.seriesTitle) &&
            !isSlopOrClickbait(ep.title, ep.seriesTitle, ep.durationMs / 1000L, isSearchContext = true)
        }
      }
    }
  }

  /**
   * Fetches lightweight YouTube search autocomplete suggestions (~60-120ms) with LRU caching.
   * Unfiltered up to 12 results by default; optional [spokenOnly] gate.
   */
  suspend fun fetchSearchSuggestions(
    query: String,
    spokenOnly: Boolean = false,
  ): List<String> =
    withContext(Dispatchers.IO) {
      val clean = query.trim()
      if (clean.length < 2) return@withContext emptyList()
      val key = "${if (spokenOnly) "sp" else "yt"}:${clean.lowercase()}"
      autocompleteLruCache[key]?.let {
        return@withContext it
      }
      val encoded =
        runCatching { java.net.URLEncoder.encode(clean, "UTF-8") }.getOrNull()
          ?: return@withContext emptyList()
      val url =
        "https://suggestqueries-clients6.youtube.com/complete/search?client=youtube&ds=yt&q=$encoded"
      val ua =
        "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
      val out: List<String> =
        runCatching {
            val req = okhttp3.Request.Builder().url(url).header("User-Agent", ua).build()
            httpClient.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) return@use emptyList<String>()
              val raw = resp.body?.string()?.trim().orEmpty()
              if (raw.isBlank()) return@use emptyList<String>()
              val startIdx = raw.indexOf('[')
              val endIdx = raw.lastIndexOf(']')
              if (startIdx < 0 || endIdx <= startIdx) return@use emptyList<String>()
              val jsonPayload = raw.substring(startIdx, endIdx + 1)
              val root = jsonCodec.parseToJsonElement(jsonPayload).jsonArray
              val arr = root.getOrNull(1)?.jsonArray ?: return@use emptyList<String>()
              arr
                .mapNotNull { el ->
                  el.jsonArray.firstOrNull()?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { s ->
                    s.isNotBlank() &&
                      !s.equals(clean, ignoreCase = true) &&
                      (!spokenOnly ||
                        (!looksLikeMusic(s, "") &&
                          !s.contains("rashifal", ignoreCase = true) &&
                          !s.contains("horoscope", ignoreCase = true) &&
                          !s.contains("shorts", ignoreCase = true)))
                  }
                }
                .distinct()
                .take(if (spokenOnly) 8 else 12)
            }
          }
          .getOrDefault(emptyList())
      if (out.isNotEmpty()) {
        autocompleteLruCache[key] = out
      }
      out
    }

  /**
   * Reads persisted channel/playlist metadata, up to 300 episodes, related playlists, and restores
   * any serialized continuation cursor directly from Room in ~0ms.
   */
  suspend fun readCachedSeriesDetailFromRoom(seriesSlug: String): SeriesDetailResult? =
    withContext(Dispatchers.IO) {
      val safeDao = dao ?: return@withContext null
      val cachedSeries = safeDao.getSeriesCache(seriesSlug) ?: return@withContext null
      val cachedEps = safeDao.getEpisodesForSeriesLimited(seriesSlug, 1000)
      if (cachedEps.isEmpty()) return@withContext null

      val sourceType =
        runCatching { ContentSource.valueOf(cachedSeries.sourceType) }
          .getOrDefault(ContentSource.YOUTUBE_CHANNEL)
      val episodes =
        cachedEps.map { row ->
          val rowSource =
            runCatching { ContentSource.valueOf(row.sourceType) }.getOrDefault(sourceType)
          DiscourseEpisode(
            slug = row.slug,
            seriesSlug = row.seriesSlug,
            seriesTitle = row.seriesTitle,
            title = row.title,
            index = row.episodeIndex,
            durationText = row.durationText,
            durationMs = row.durationMs,
            audioUrl = row.audioUrl,
            imageUrl = row.imageUrl,
            description = row.description,
            language = row.language,
            sourceType = rowSource,
            publishedDate = row.publishedDate,
            channelAvatarUrl = row.channelAvatarUrl,
            primaryGenreId = row.primaryGenreId,
            subGenres = row.subGenresCsv.split(',').filter { it.isNotBlank() },
            tags = row.tagsCsv.split(',').filter { it.isNotBlank() },
            youtubeCategory = row.youtubeCategory,
            spokenFormat = row.spokenFormat,
            likeRatio = row.likeRatio,
          )
        }
      val relatedPlaylists =
        runCatching {
            if (cachedSeries.relatedPlaylistsJson.isNotBlank()) {
              jsonCodec.decodeFromString<List<DiscourseSeries>>(cachedSeries.relatedPlaylistsJson)
            } else emptyList()
          }
          .getOrDefault(emptyList())

      val hasRestoredCursor =
        restoreContinuationCursorFromJson(seriesSlug, cachedSeries.continuationJson)
      val totalCount =
        maxOf(cachedSeries.totalCatalogCount, cachedSeries.episodeCount, episodes.size)
      val handle =
        cachedSeries.channelHandle.ifBlank {
          if (seriesSlug.startsWith("ytch:")) seriesSlug.removePrefix("ytch:") else null
        }

      val result =
        SeriesDetailResult(
          series =
            DiscourseSeries(
              slug = cachedSeries.slug,
              title = cachedSeries.title,
              language = cachedSeries.language,
              episodeCount = totalCount,
              imageUrl = cachedSeries.imageUrl,
              sourceType = sourceType,
              channelId = handle,
              channelName = cachedSeries.title,
              totalCatalogCount = totalCount,
            ),
          episodes = episodes,
          hasMoreEpisodes =
            hasRestoredCursor ||
              (totalCount > episodes.size && detailPagingCursors.containsKey(seriesSlug)),
          description = cachedSeries.synopsis,
          subscriberCount = cachedSeries.subscriberCount,
          channelHandle = handle,
          relatedPlaylists = relatedPlaylists,
          isFromCache = true,
        )
      detailCache[seriesSlug] = result
      result
    }

  /**
   * Persists loaded channel/playlist metadata, episodes, related playlists, and active pagination
   * cursor to Room for instant offline-ready re-opens.
   */
  suspend fun persistSeriesDetailToRoom(
    detail: SeriesDetailResult,
    canonicalUcId: String? = null,
    feedEtag: String = "",
    preserveOpenedAt: Boolean = false,
  ) =
    withContext(Dispatchers.IO) {
      val safeDao = dao ?: return@withContext
      val series = detail.series
      val existing = safeDao.getSeriesCache(series.slug)
      val ucId =
        canonicalUcId?.takeIf { it.startsWith("UC") }
          ?: existing?.canonicalChannelId?.takeIf { it.startsWith("UC") }
          ?: detail.channelHandle?.let { prefs?.getCachedChannelUcId(it) }
          ?: ""
      val totalCount =
        maxOf(
          series.totalCatalogCount,
          series.episodeCount,
          existing?.totalCatalogCount ?: 0,
          detail.episodes.size,
        )
      val continuationJson =
        encodeContinuationCursorToJson(series.slug)
          ?: if (detail.hasMoreEpisodes) existing?.continuationJson.orEmpty() else ""
      val playlistsJson =
        if (detail.relatedPlaylists.isNotEmpty()) {
          runCatching { jsonCodec.encodeToString(detail.relatedPlaylists.take(80)) }
            .getOrDefault(existing?.relatedPlaylistsJson.orEmpty())
        } else {
          existing?.relatedPlaylistsJson.orEmpty()
        }
      val topVid =
        detail.episodes.firstOrNull()?.slug?.removePrefix("ytv:") ?: existing?.topVideoId.orEmpty()
      val now = System.currentTimeMillis()
      safeDao.upsertSeriesCache(
        SeriesCacheEntity(
          slug = series.slug,
          title = series.title,
          language = series.language,
          episodeCount = totalCount,
          imageUrl = series.imageUrl ?: existing?.imageUrl,
          synopsis = detail.description.ifBlank { existing?.synopsis.orEmpty() },
          lastSyncedAt = now,
          sourceType = series.sourceType.name,
          channelHandle =
            detail.channelHandle ?: series.channelId ?: existing?.channelHandle.orEmpty(),
          canonicalChannelId = ucId,
          subscriberCount =
            if (detail.subscriberCount >= 0L) detail.subscriberCount
            else (existing?.subscriberCount ?: -1L),
          totalCatalogCount = totalCount,
          topVideoId = topVid,
          feedEtag = feedEtag.ifBlank { existing?.feedEtag.orEmpty() },
          continuationJson = continuationJson,
          relatedPlaylistsJson = playlistsJson,
          lastOpenedAtMs = if (preserveOpenedAt) (existing?.lastOpenedAtMs ?: now) else now,
        )
      )
      if (detail.episodes.isNotEmpty()) {
        val existingRows = safeDao.getEpisodesForSeries(series.slug).associateBy { it.slug }
        val changedEntities =
          mergeSeriesEpisodesForPersistence(
            seriesSlug = series.slug,
            seriesTitle = series.title,
            incoming = detail.episodes,
            existingRows = existingRows,
            nowMs = now,
          )
        if (changedEntities.isNotEmpty()) {
          safeDao.upsertEpisodes(changedEntities)
        }
      }
    }

  private suspend fun persistPageAppendToRoom(
    seriesSlug: String,
    seriesTitle: String,
    appended: List<DiscourseEpisode>,
    hasMore: Boolean,
  ) {
    val safeDao = dao ?: return
    val now = System.currentTimeMillis()
    if (appended.isNotEmpty()) {
      val entities =
        appended.mapIndexed { idx, ep ->
          EpisodeCacheEntity(
            slug = ep.slug,
            seriesSlug = seriesSlug,
            seriesTitle = seriesTitle,
            title = ep.title,
            episodeIndex = ep.index,
            durationText = ep.durationText,
            durationMs = ep.durationMs,
            audioUrl = ep.audioUrl,
            imageUrl = ep.imageUrl,
            description = ep.description,
            language = ep.language,
            cachedAt = now,
            sourceType = ep.sourceType.name,
            publishedDate = ep.publishedDate,
            publishedEpochSec = now / 1000L - ep.index.toLong() * 60L - idx,
            channelAvatarUrl = ep.channelAvatarUrl,
          )
        }
      runCatching { safeDao.upsertEpisodes(entities) }
    }
    val existingSeries = safeDao.getSeriesCache(seriesSlug)
    if (existingSeries != null) {
      val nextCursorJson = if (hasMore) encodeContinuationCursorToJson(seriesSlug).orEmpty() else ""
      val newTotal =
        maxOf(
          existingSeries.totalCatalogCount,
          existingSeries.episodeCount,
          appended.lastOrNull()?.index ?: 0,
        )
      runCatching { safeDao.updateSeriesContinuation(seriesSlug, nextCursorJson, newTotal) }
    }
  }

  /**
   * Incremental channel delta-sync: checks Atom RSS (`ETag` `304` or `topVideoId` diff) so
   * unchanged channels require ZERO page scrapes, and channels with 1..14 new uploads prepend ONLY
   * the delta while preserving all previously cached older episodes and continuation cursors.
   */
  suspend fun deltaSyncChannelDetail(seriesSlug: String): SeriesDetailResult? =
    withContext(Dispatchers.IO) {
      val safeDao = dao ?: return@withContext null
      val cachedSeries = safeDao.getSeriesCache(seriesSlug) ?: return@withContext null
      val cachedDetail = readCachedSeriesDetailFromRoom(seriesSlug) ?: return@withContext null
      val now = System.currentTimeMillis()
      val missingVisibleMeta =
        cachedDetail.episodes.take(12).count {
          it.durationMs <= 0L || it.publishedDate.isBlank()
        } >= 4
      val missingPlaylistContinuation =
        seriesSlug.startsWith("ytp:") &&
          !cachedDetail.hasMoreEpisodes &&
          maxOf(cachedSeries.totalCatalogCount, cachedSeries.episodeCount) > cachedDetail.episodes.size
      val staleChannelSnapshot =
        seriesSlug.startsWith("ytch:") &&
          cachedSeries.totalCatalogCount <= 30 &&
          cachedDetail.episodes.size <= 30
      if (
        !missingVisibleMeta &&
          !missingPlaylistContinuation &&
          !staleChannelSnapshot &&
          now - cachedSeries.lastSyncedAt < CHANNEL_DELTA_STALE_MS &&
          cachedDetail.episodes.isNotEmpty()
      ) {
        safeDao.updateSeriesLastOpened(seriesSlug, now)
        return@withContext cachedDetail
      }

      if (seriesSlug.startsWith("ytch:")) {
        val handle = seriesSlug.removePrefix("ytch:")
        val ucId =
          cachedSeries.canonicalChannelId.takeIf { it.startsWith("UC") }
            ?: prefs?.getCachedChannelUcId(handle)?.takeIf { it.startsWith("UC") }
        if (!ucId.isNullOrBlank()) {
          val rssUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$ucId"
          val etagCheck = checkRssEtagStatus(rssUrl, cachedSeries.feedEtag)
          if (etagCheck.first == 304) {
            safeDao.upsertSeriesCache(cachedSeries.copy(lastSyncedAt = now, lastOpenedAtMs = now))
            return@withContext cachedDetail
          }
          val latestRss =
            runCatching {
                ensureInit()
                val feedInfo = FeedInfo.getInfo(ServiceList.YouTube, rssUrl)
                val chTitle = feedInfo.name?.takeIf { it.isNotBlank() } ?: cachedSeries.title
                val avatar = cachedSeries.imageUrl ?: getCachedChannelAvatar(handle)
                feedInfo.relatedItems
                  .filter { item ->
                    !item.isShortFormContent &&
                      !looksLikeMusic(item.name ?: "", chTitle) &&
                      (item.duration <= 0L || item.duration >= MIN_SPOKEN_SECONDS)
                  }
                  .mapIndexedNotNull { idx, item ->
                    val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                    val durMs = item.duration.coerceAtLeast(0L) * 1000L
                    val thumb =
                      selectCompactThumbnailUrl(item.thumbnails, 480)
                        ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                    DiscourseEpisode(
                      slug = "ytv:$vid",
                      seriesSlug = seriesSlug,
                      seriesTitle = chTitle,
                      title = item.name ?: "Episode ${idx + 1}",
                      index = idx + 1,
                      durationText = if (durMs > 0L) formatMsText(durMs) else "",
                      durationMs = durMs,
                      audioUrl = "ytv:$vid",
                      imageUrl = thumb,
                      description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                      language = handle,
                      sourceType = ContentSource.YOUTUBE_CHANNEL,
                      publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
                      channelAvatarUrl = avatar,
                      creatorHandle = handle,
                    )
                  }
              }
              .getOrDefault(emptyList())

          if (latestRss.isNotEmpty()) {
            val existingSlugs = cachedDetail.episodes.map { it.slug }.toHashSet()
            val deltaOnly = latestRss.filter { it.slug !in existingSlugs }
            if (deltaOnly.isEmpty() && !missingVisibleMeta) {
              val existingBySlug = cachedDetail.episodes.associateBy { it.slug }
              val rssBySlug = latestRss.associateBy { it.slug }
              val backfilled =
                cachedDetail.episodes.map { ep ->
                  val r = rssBySlug[ep.slug]
                  if (r != null && ep.publishedDate.isBlank() && r.publishedDate.isNotBlank()) {
                    ep.copy(publishedDate = r.publishedDate)
                  } else ep
                }
              val metaUpdated = backfilled != cachedDetail.episodes
              val patchedDetail =
                if (metaUpdated) cachedDetail.copy(episodes = backfilled) else cachedDetail
              if (metaUpdated)
                persistSeriesDetailToRoom(
                  patchedDetail,
                  canonicalUcId = ucId,
                  feedEtag = etagCheck.second,
                )
              else
                safeDao.upsertSeriesCache(
                  cachedSeries.copy(
                    lastSyncedAt = now,
                    lastOpenedAtMs = now,
                    feedEtag = etagCheck.second.ifBlank { cachedSeries.feedEtag },
                  )
                )
              return@withContext patchedDetail
            }
            // When delta has new episodes or stale cache lacks duration/dates, fall through
            // to full InnerTube page-1 refresh so durations AND dates populate accurately.
          }
        }
      }

      // Full page-1 refresh merged ahead of historical cached rows (coalescing richer metadata!)
      val fresh =
        runCatching { fetchDetailLive(seriesSlug) }.getOrNull() ?: return@withContext cachedDetail
      val oldBySlug = cachedDetail.episodes.associateBy { it.slug }
      val coalescedFresh =
        fresh.episodes.map { ep ->
          val old = oldBySlug[ep.slug] ?: return@map ep
          ep.copy(
            durationMs = if (ep.durationMs > 0L) ep.durationMs else old.durationMs,
            durationText = ep.durationText.ifBlank { old.durationText },
            publishedDate = ep.publishedDate.ifBlank { old.publishedDate },
          )
        }
      val freshSlugs = coalescedFresh.map { it.slug }.toHashSet()
      val olderCached = cachedDetail.episodes.filter { it.slug !in freshSlugs }
      val deltaCount = coalescedFresh.count { ep -> oldBySlug[ep.slug] == null }
      val mergedEpisodes =
        if (olderCached.isEmpty()) {
          coalescedFresh
        } else {
          val baseCount = coalescedFresh.size
          coalescedFresh + olderCached.mapIndexed { i, ep -> ep.copy(index = baseCount + i + 1) }
        }
      val mergedTotal =
        maxOf(fresh.series.totalCatalogCount, fresh.series.episodeCount, mergedEpisodes.size)
      val mergedResult =
        fresh.copy(
          series = fresh.series.copy(episodeCount = mergedTotal, totalCatalogCount = mergedTotal),
          episodes = mergedEpisodes,
          hasMoreEpisodes = fresh.hasMoreEpisodes || cachedDetail.hasMoreEpisodes,
          newSinceLastVisitCount = deltaCount.coerceAtMost(25),
          isFromCache = false,
        )
      persistSeriesDetailToRoom(mergedResult)
      mergedResult
    }

  /**
   * Server-side In-Channel Search via YouTube InnerTube `/youtubei/v1/browse`
   * (`params=EgZzZWFyY2jyBgQKAloA`), searching a channel's entire catalog without scraping
   * paginated tabs, with scoped SearchInfo fallback. Matched items are persisted into Room
   * `episode_cache` for instant subsequent FTS4 hits.
   */
  suspend fun searchWithinChannel(
    seriesSlug: String,
    query: String,
    channelNameHint: String = "",
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val cleanQuery = query.trim()
      if (cleanQuery.length < 2 || !seriesSlug.startsWith("ytch:")) return@withContext emptyList()
      val handle = seriesSlug.removePrefix("ytch:")
      val safeDao = dao
      val seriesRow = safeDao?.getSeriesCache(seriesSlug)
      var ucId =
        seriesRow?.canonicalChannelId?.takeIf { it.startsWith("UC") }
          ?: prefs?.getCachedChannelUcId(handle)?.takeIf { it.startsWith("UC") }
      if (ucId.isNullOrBlank()) {
        ucId =
          runCatching { innerTube.resolveChannelUrlToBrowseId(handleToChannelUrl(handle)) }
            .getOrNull()
            ?.also { prefs?.setCachedChannelUcId(handle, it) }
      }
      if (ucId.isNullOrBlank()) {
        runCatching {
          ensureInit()
          val info = ChannelInfo.getInfo(ServiceList.YouTube, handleToChannelUrl(handle))
          ucId =
            info.id
              ?.takeIf { it.startsWith("UC") }
              ?.also { prefs?.setCachedChannelUcId(handle, it) }
        }
      }
      val resolvedTitle =
        seriesRow?.title?.takeIf { it.isNotBlank() } ?: channelNameHint.ifBlank { handle }
      val avatar = seriesRow?.imageUrl ?: getCachedChannelAvatar(handle)

      val innerTubeHits =
        if (!ucId.isNullOrBlank()) {
          runCatching {
              fetchInnerTubeChannelSearch(
                ucId = ucId!!,
                query = cleanQuery,
                seriesSlug = seriesSlug,
                channelTitle = resolvedTitle,
                channelHandle = handle,
                avatar = avatar,
              )
            }
            .getOrDefault(emptyList())
        } else emptyList()

      val finalHits =
        if (innerTubeHits.isNotEmpty()) {
          innerTubeHits
        } else {
          runCatching {
              ensureInit()
              val yt = ServiceList.YouTube
              val qh =
                yt.searchQHFactory.fromQuery("$cleanQuery $resolvedTitle", listOf("videos"), "")
              SearchInfo.getInfo(yt, qh)
                .relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter { item ->
                  !item.isShortFormContent &&
                    item.duration > 60L &&
                    (extractChannelHandle(item.uploaderUrl).equals(handle, true) ||
                      item.uploaderName.orEmpty().contains(resolvedTitle.take(18), true))
                }
                .take(25)
                .mapIndexedNotNull { idx, item ->
                  val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                  val durMs = item.duration.coerceAtLeast(0L) * 1000L
                  val thumb =
                    selectCompactThumbnailUrl(item.thumbnails, 480)
                      ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                  DiscourseEpisode(
                    slug = "ytv:$vid",
                    seriesSlug = seriesSlug,
                    seriesTitle = resolvedTitle,
                    title = item.name ?: "Talk ${idx + 1}",
                    index = 900 + idx,
                    durationText = formatMsText(durMs),
                    durationMs = durMs,
                    audioUrl = "ytv:$vid",
                    imageUrl = thumb,
                    description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                    language = handle,
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
                    channelAvatarUrl = avatar,
                    creatorHandle = handle,
                  )
                }
            }
            .getOrDefault(emptyList())
        }

      if (finalHits.isNotEmpty() && safeDao != null) {
        val existingCount = safeDao.countEpisodesForSeries(seriesSlug)
        val now = System.currentTimeMillis()
        val entities =
          finalHits.mapIndexed { idx, ep ->
            EpisodeCacheEntity(
              slug = ep.slug,
              seriesSlug = seriesSlug,
              seriesTitle = resolvedTitle,
              title = ep.title,
              episodeIndex = existingCount + idx + 100,
              durationText = ep.durationText,
              durationMs = ep.durationMs,
              audioUrl = ep.audioUrl,
              imageUrl = ep.imageUrl,
              description = ep.description,
              language = ep.language,
              cachedAt = now,
              sourceType = ContentSource.YOUTUBE_CHANNEL.name,
              publishedDate = ep.publishedDate,
              channelAvatarUrl = avatar,
            )
          }
        runCatching { safeDao.upsertEpisodes(entities) }
      }
      finalHits
    }

  suspend fun cleanupStaleChannelCaches() =
    withContext(Dispatchers.IO) {
      val safeDao = dao ?: return@withContext
      val cutoff = System.currentTimeMillis() - CHANNEL_PRUNE_AGE_MS
      runCatching {
        safeDao.pruneStaleUnpinnedEpisodeCaches(cutoff)
        safeDao.pruneOrphanSeriesCaches(cutoff)
      }
    }

  private fun checkRssEtagStatus(url: String, storedEtag: String): Pair<Int, String> {
    if (storedEtag.isBlank()) return 200 to ""
    return runCatching {
        val req =
          okhttp3.Request.Builder()
            .url(url)
            .header("If-None-Match", storedEtag)
            .header("User-Agent", "Mozilla/5.0")
            .build()
        httpClient.newCall(req).execute().use { resp -> resp.code to resp.header("ETag").orEmpty() }
      }
      .getOrDefault(200 to "")
  }

  private fun fetchInnerTubeChannelSearch(
    ucId: String,
    query: String,
    seriesSlug: String,
    channelTitle: String,
    channelHandle: String,
    avatar: String?,
  ): List<DiscourseEpisode> {
    val bodyObj =
      kotlinx.serialization.json.buildJsonObject {
        put("browseId", kotlinx.serialization.json.JsonPrimitive(ucId))
        put("params", kotlinx.serialization.json.JsonPrimitive("EgZzZWFyY2jyBgQKAloA"))
        put("query", kotlinx.serialization.json.JsonPrimitive(query))
        put(
          "context",
          kotlinx.serialization.json.buildJsonObject {
            put(
              "client",
              kotlinx.serialization.json.buildJsonObject {
                put("clientName", kotlinx.serialization.json.JsonPrimitive("WEB"))
                put("clientVersion", kotlinx.serialization.json.JsonPrimitive("2.20241120.00.00"))
                put("hl", kotlinx.serialization.json.JsonPrimitive("en"))
              },
            )
          },
        )
      }
    val req =
      okhttp3.Request.Builder()
        .url("https://www.youtube.com/youtubei/v1/browse")
        .post(bodyObj.toString().toRequestBody())
        .header("Content-Type", "application/json")
        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
        .build()
    val rawJson =
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return emptyList()
        resp.body?.string().orEmpty()
      }
    if (rawJson.isBlank()) return emptyList()
    val root = jsonCodec.parseToJsonElement(rawJson)
    val out = mutableListOf<DiscourseEpisode>()
    val seenIds = HashSet<String>()
    fun readText(el: JsonElement?): String {
      if (el == null) return ""
      val obj = el as? JsonObject ?: return ""
      obj["simpleText"]?.jsonPrimitive?.contentOrNull?.let {
        return it
      }
      val runs = obj["runs"] as? JsonArray ?: return ""
      return runs
        .mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }
        .joinToString("")
    }
    fun walk(el: JsonElement?) {
      if (el == null || out.size >= 40) return
      when (el) {
        is JsonArray -> el.forEach { walk(it) }
        is JsonObject -> {
          val vr = el["videoRenderer"] as? JsonObject ?: el["compactVideoRenderer"] as? JsonObject
          if (vr != null) {
            val vid = vr["videoId"]?.jsonPrimitive?.contentOrNull
            if (!vid.isNullOrBlank() && seenIds.add(vid)) {
              val title = readText(vr["title"]).ifBlank { "Talk" }
              val lenText = readText(vr["lengthText"])
              val durMs = PodcastRssParser.parseDurationMs(lenText)
              if (durMs == 0L || durMs > 60_000L) {
                val pub = readText(vr["publishedTimeText"])
                val desc = readText(vr["descriptionSnippet"])
                out.add(
                  DiscourseEpisode(
                    slug = "ytv:$vid",
                    seriesSlug = seriesSlug,
                    seriesTitle = channelTitle,
                    title = title,
                    index = out.size + 1,
                    durationText = lenText.ifBlank { formatMsText(durMs) },
                    durationMs = durMs,
                    audioUrl = "ytv:$vid",
                    imageUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                    description = desc,
                    language = channelHandle,
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    publishedDate = pub,
                    channelAvatarUrl = avatar,
                  )
                )
              }
            }
          }
          el.values.forEach { walk(it) }
        }
        else -> {}
      }
    }
    walk(root)
    return out
  }

  private fun encodeContinuationCursorToJson(seriesSlug: String): String? {
    val cursor = detailPagingCursors[seriesSlug] ?: return null
    val saved =
      when (cursor) {
        is DetailPagingCursor.ChannelCursor ->
          SavedContinuationCursor(
            isChannel = true,
            tabOriginalUrl = cursor.tab.originalUrl ?: cursor.tab.url,
            tabUrl = cursor.tab.url,
            tabId = cursor.tab.id ?: "",
            contentFilters = cursor.tab.contentFilters ?: emptyList(),
            sortFilter = cursor.tab.sortFilter ?: "",
            seriesTitle = cursor.channelTitle,
            thumb = cursor.avatar,
            pageUrl = cursor.nextPage?.url,
            pageId = cursor.nextPage?.id,
            pageIds = cursor.nextPage?.ids,
            pageCookies = cursor.nextPage?.cookies,
            pageBodyBase64 = cursor.nextPage?.body?.let { Base64.getEncoder().encodeToString(it) },
            nextIndex = cursor.nextIndex,
          )
        is DetailPagingCursor.PlaylistCursor ->
          SavedContinuationCursor(
            isChannel = false,
            playlistUrl = cursor.playlistUrl,
            seriesTitle = cursor.seriesTitle,
            thumb = cursor.thumb,
            uploader = cursor.uploader,
            pageUrl = cursor.nextPage?.url,
            pageId = cursor.nextPage?.id,
            pageIds = cursor.nextPage?.ids,
            pageCookies = cursor.nextPage?.cookies,
            pageBodyBase64 = cursor.nextPage?.body?.let { Base64.getEncoder().encodeToString(it) },
            nextIndex = cursor.nextIndex,
          )
        is DetailPagingCursor.InnerTubeChannelCursor ->
          SavedContinuationCursor(
            isChannel = true,
            tabId = cursor.ucId,
            seriesTitle = cursor.channelTitle,
            thumb = cursor.avatar,
            pageId = cursor.continuationToken,
            nextIndex = cursor.nextIndex,
          )
        is DetailPagingCursor.InnerTubePlaylistCursor ->
          SavedContinuationCursor(
            isChannel = false,
            playlistUrl = cursor.playlistId,
            seriesTitle = cursor.seriesTitle,
            thumb = cursor.thumb,
            uploader = cursor.uploader,
            pageId = cursor.continuationToken,
            nextIndex = cursor.nextIndex,
          )
      }
    return runCatching { jsonCodec.encodeToString(saved) }.getOrNull()
  }

  private fun restoreContinuationCursorFromJson(seriesSlug: String, rawJson: String): Boolean {
    if (rawJson.isBlank()) return false
    val saved =
      runCatching { jsonCodec.decodeFromString<SavedContinuationCursor>(rawJson) }.getOrNull()
        ?: return false
    if (
      saved.isChannel &&
        saved.tabId.startsWith("UC") &&
        saved.tabUrl.isBlank() &&
        !saved.pageId.isNullOrBlank()
    ) {
      detailPagingCursors[seriesSlug] =
        DetailPagingCursor.InnerTubeChannelCursor(
          ucId = saved.tabId,
          continuationToken = saved.pageId,
          channelTitle = saved.seriesTitle,
          avatar = saved.thumb,
          nextIndex = saved.nextIndex,
        )
      return true
    }
    if (
      !saved.isChannel &&
        saved.playlistUrl.isNotBlank() &&
        !saved.playlistUrl.startsWith("http") &&
        !saved.pageId.isNullOrBlank()
    ) {
      detailPagingCursors[seriesSlug] =
        DetailPagingCursor.InnerTubePlaylistCursor(
          playlistId = saved.playlistUrl,
          continuationToken = saved.pageId,
          seriesTitle = saved.seriesTitle,
          thumb = saved.thumb,
          uploader = saved.uploader,
          nextIndex = saved.nextIndex,
        )
      return true
    }
    val bodyBytes =
      saved.pageBodyBase64
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
    val page =
      if (!saved.pageUrl.isNullOrBlank() || !saved.pageId.isNullOrBlank() || bodyBytes != null) {
        Page(saved.pageUrl, saved.pageId, saved.pageIds, saved.pageCookies, bodyBytes)
      } else null
    if (page == null) return false

    val cursor =
      if (saved.isChannel) {
        val handler =
          ListLinkHandler(
            saved.tabOriginalUrl.ifBlank { saved.tabUrl },
            saved.tabUrl,
            saved.tabId,
            saved.contentFilters,
            saved.sortFilter,
          )
        DetailPagingCursor.ChannelCursor(
          tab = handler,
          channelTitle = saved.seriesTitle,
          avatar = saved.thumb,
          nextPage = page,
          nextIndex = saved.nextIndex,
        )
      } else {
        DetailPagingCursor.PlaylistCursor(
          playlistUrl = saved.playlistUrl,
          seriesTitle = saved.seriesTitle,
          thumb = saved.thumb,
          uploader = saved.uploader,
          nextPage = page,
          nextIndex = saved.nextIndex,
        )
      }
    detailPagingCursors[seriesSlug] = cursor
    return true
  }

  suspend fun fetchDetail(seriesSlug: String, forceRefresh: Boolean = false): SeriesDetailResult =
    withContext(Dispatchers.IO) {
      if (!forceRefresh) {
        diskCache
          ?.getIfFresh<SeriesDetailResult>("detail:$seriesSlug", DETAIL_DISK_TTL_MS)
          ?.takeIf { it.episodes.isNotEmpty() }
          ?.let { freshDisk ->
            detailCache[seriesSlug] = freshDisk
            return@withContext freshDisk
          }
      }
      try {
        fetchDetailLive(seriesSlug).also { result ->
          if (result.episodes.isNotEmpty()) {
            detailCache[seriesSlug] = result
            diskCache?.put("detail:$seriesSlug", result)
          }
        }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (e: Exception) {
        detailCache[seriesSlug]?.let {
          return@withContext it
        }
        diskCache
          ?.getStale<SeriesDetailResult>("detail:$seriesSlug")
          ?.takeIf { it.episodes.isNotEmpty() }
          ?.let { stale ->
            detailCache[seriesSlug] = stale
            return@withContext stale
          }
        throw e
      }
    }

  private suspend fun fetchDetailLive(seriesSlug: String): SeriesDetailResult {
    ensureInit()
    val yt = ServiceList.YouTube
    return when {
      seriesSlug.startsWith("ytv:") -> {
        val videoId = seriesSlug.removePrefix("ytv:")
        val info = fetchStreamInfoSingleFlight(videoId)
        val thumb = selectCompactThumbnailUrl(info.thumbnails, 720)
        val totalMs = info.duration.coerceAtLeast(0L) * 1000L
        val desc = info.description?.content ?: ""
        val uploader = info.uploaderName?.takeIf { it.isNotBlank() } ?: "Audiobook"
        val pubDate = formatUploadDate(info.uploadDate, info.textualUploadDate)

        selectBestAudioUrl(info)?.let { url ->
          streamUrlCache[videoId] = url to System.currentTimeMillis()
        }

        val chapters = mutableListOf<DiscourseEpisode>()
        val segments = info.streamSegments
        if (!segments.isNullOrEmpty() && segments.size >= 2) {
          segments.forEachIndexed { idx, seg ->
            val startMs = seg.startTimeSeconds.coerceAtLeast(0) * 1000L
            val nextStartMs = segments.getOrNull(idx + 1)?.startTimeSeconds?.times(1000L) ?: totalMs
            val chapDurMs = (nextStartMs - startMs).coerceAtLeast(1000L)
            chapters.add(
              DiscourseEpisode(
                slug = "ytc_ep:$videoId:${idx + 1}",
                seriesSlug = seriesSlug,
                seriesTitle = info.name ?: uploader,
                title = seg.title?.takeIf { it.isNotBlank() } ?: "Chapter ${idx + 1}",
                index = idx + 1,
                durationText = formatMsText(chapDurMs),
                durationMs = totalMs,
                audioUrl = "ytv:$videoId",
                imageUrl = thumb,
                description = desc,
                language = uploader,
                sourceType = ContentSource.YOUTUBE_VIDEO,
                startPositionMs = startMs,
                publishedDate = pubDate,
              )
            )
          }
        } else {
          val parsed = parseChaptersFromDescription(desc, totalMs)
          if (parsed.size >= 2) {
            parsed.forEachIndexed { idx, (chapTitle, startMs, chapDurMs) ->
              chapters.add(
                DiscourseEpisode(
                  slug = "ytc_ep:$videoId:${idx + 1}",
                  seriesSlug = seriesSlug,
                  seriesTitle = info.name ?: uploader,
                  title = chapTitle,
                  index = idx + 1,
                  durationText = formatMsText(chapDurMs),
                  durationMs = totalMs,
                  audioUrl = "ytv:$videoId",
                  imageUrl = thumb,
                  description = desc,
                  language = uploader,
                  sourceType = ContentSource.YOUTUBE_VIDEO,
                  startPositionMs = startMs,
                  publishedDate = pubDate,
                )
              )
            }
          }
        }

        if (chapters.isEmpty()) {
          chapters.add(
            DiscourseEpisode(
              slug = "ytv:$videoId",
              seriesSlug = seriesSlug,
              seriesTitle = uploader,
              title = info.name ?: "Audiobook",
              index = 1,
              durationText = formatMsText(totalMs),
              durationMs = totalMs,
              audioUrl = "ytv:$videoId",
              imageUrl = thumb,
              description = desc,
              language = uploader,
              sourceType = ContentSource.YOUTUBE_VIDEO,
              startPositionMs = 0L,
              publishedDate = pubDate,
            )
          )
        } else if (chapters.first().startPositionMs > 5_000L) {
          val introDur = chapters.first().startPositionMs.coerceAtLeast(1_000L)
          chapters.add(
            0,
            DiscourseEpisode(
              slug = "ytv:$videoId",
              seriesSlug = seriesSlug,
              seriesTitle = info.name ?: uploader,
              title = "Opening",
              index = 0,
              durationText = formatMsText(introDur),
              durationMs = totalMs,
              audioUrl = "ytv:$videoId",
              imageUrl = thumb,
              description = desc,
              language = uploader,
              sourceType = ContentSource.YOUTUBE_VIDEO,
              startPositionMs = 0L,
              publishedDate = pubDate,
            ),
          )
        }

        val rawTitle = info.name ?: "Audiobook"
        val finalTitle =
          if (prefs?.deArrowEnabled == true) {
            SponsorBlockClient.fetchDeArrowTitle(httpClient, videoId)?.cleanTitle ?: rawTitle
          } else rawTitle

        val chHandle = extractChannelHandle(info.uploaderUrl)
        SeriesDetailResult(
          series =
            DiscourseSeries(
              slug = seriesSlug,
              title = finalTitle,
              language = uploader,
              episodeCount = chapters.size,
              imageUrl = thumb,
              sourceType = ContentSource.YOUTUBE_VIDEO,
              channelId = chHandle,
              channelName = uploader,
            ),
          episodes =
            chapters.map { ep ->
              ep.copy(
                creatorHandle = chHandle.orEmpty(),
                seriesSlug = chHandle?.let { "ytch:$it" } ?: ep.seriesSlug,
              )
            },
          description = desc,
          channelHandle = chHandle,
        )
      }

      seriesSlug.startsWith("ytp:MPSP") -> {
        val browseId = seriesSlug.removePrefix("ytp:")
        val hub = innerTube.fetchPodcastsHub(browseId = browseId)
        val showEpisodes =
          hub.episodes.mapIndexed { idx, ep ->
            ep.copy(
              seriesSlug = seriesSlug,
              index = idx + 1,
              sourceType = ContentSource.YOUTUBE_PLAYLIST,
            )
          }
        val showTitle =
          showEpisodes.firstOrNull()?.seriesTitle?.takeIf { it.isNotBlank() && it != "Podcast" }
            ?: "Podcast Series"
        val showArt = showEpisodes.firstOrNull()?.imageUrl ?: hub.shows.firstOrNull()?.imageUrl
        detailPagingCursors.remove(seriesSlug)
        SeriesDetailResult(
          series =
            DiscourseSeries(
              slug = seriesSlug,
              title = showTitle,
              language = "podcast",
              episodeCount = showEpisodes.size,
              imageUrl = showArt,
              sourceType = ContentSource.YOUTUBE_PLAYLIST,
              channelName = showTitle,
            ),
          episodes = showEpisodes,
          hasMoreEpisodes = false,
        )
      }

      seriesSlug.startsWith("ytp:") -> {
        val plId = seriesSlug.removePrefix("ytp:")
        val plUrl = "https://www.youtube.com/playlist?list=$plId"
        val useAuth = sessionManager.isAccountLinked() && (prefs?.youtubeSyncReadEnabled != false)
        val innerTubePl =
          runCatching { innerTube.fetchPlaylistBrowse(playlistId = plId, useAuthCookies = useAuth) }
            .getOrNull()
            ?.takeIf { it.episodes.isNotEmpty() }
        if (innerTubePl != null) {
          val hasMoreIt = !innerTubePl.continuationToken.isNullOrBlank()
          if (hasMoreIt) {
            detailPagingCursors[seriesSlug] =
              DetailPagingCursor.InnerTubePlaylistCursor(
                playlistId = plId,
                continuationToken = innerTubePl.continuationToken,
                seriesTitle = innerTubePl.title.ifBlank { "Audiobook Series" },
                thumb = innerTubePl.imageUrl,
                uploader = innerTubePl.ownerName,
                nextIndex = innerTubePl.episodes.size + 1,
              )
          } else {
            detailPagingCursors.remove(seriesSlug)
          }
          return SeriesDetailResult(
            series =
              DiscourseSeries(
                slug = seriesSlug,
                title = innerTubePl.title.ifBlank { "Podcast & Series" },
                language = innerTubePl.ownerName,
                episodeCount = innerTubePl.totalCount.coerceAtLeast(innerTubePl.episodes.size),
                imageUrl = innerTubePl.imageUrl,
                sourceType = ContentSource.YOUTUBE_PLAYLIST,
                channelId = innerTubePl.ownerHandle,
                channelName = innerTubePl.ownerName,
                totalCatalogCount = innerTubePl.totalCount.coerceAtLeast(innerTubePl.episodes.size),
              ),
            episodes = innerTubePl.episodes,
            hasMoreEpisodes = hasMoreIt,
            description = innerTubePl.description,
            channelHandle = innerTubePl.ownerHandle,
          )
        }
        val info = PlaylistInfo.getInfo(yt, plUrl)
        val plThumb = selectCompactThumbnailUrl(info.thumbnails, 720)
        val uploader = info.uploaderName?.takeIf { it.isNotBlank() } ?: "Podcast & Series"
        val seriesTitle = info.name ?: "Audiobook Series"
        val episodes =
          info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .mapIndexedNotNull { idx, item ->
              val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
              val durMs = item.duration.coerceAtLeast(0L) * 1000L
              val thumb =
                selectCompactThumbnailUrl(item.thumbnails, 480)
                  ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
              DiscourseEpisode(
                slug = "ytv:$vid",
                seriesSlug = seriesSlug,
                seriesTitle = seriesTitle,
                title = item.name ?: "Episode ${idx + 1}",
                index = idx + 1,
                durationText = formatMsText(durMs),
                durationMs = durMs,
                audioUrl = "ytv:$vid",
                imageUrl = thumb,
                description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                language = item.uploaderName ?: uploader,
                sourceType = ContentSource.YOUTUBE_PLAYLIST,
                publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
              )
            }

        val hasMore = info.hasNextPage() && info.nextPage != null
        if (hasMore) {
          detailPagingCursors[seriesSlug] =
            DetailPagingCursor.PlaylistCursor(
              playlistUrl = plUrl,
              seriesTitle = seriesTitle,
              thumb = plThumb,
              uploader = uploader,
              nextPage = info.nextPage,
              nextIndex = episodes.size + 1,
            )
        } else {
          detailPagingCursors.remove(seriesSlug)
        }

        val plDesc = cleanHtmlText(info.description?.content ?: "")
        SeriesDetailResult(
          series =
            DiscourseSeries(
              slug = seriesSlug,
              title = seriesTitle,
              language = uploader,
              episodeCount = info.streamCount.toInt().takeIf { it > 0 } ?: episodes.size,
              imageUrl = plThumb ?: episodes.firstOrNull()?.imageUrl,
              sourceType = ContentSource.YOUTUBE_PLAYLIST,
              channelId = extractChannelHandle(info.uploaderUrl),
              channelName = uploader,
            ),
          episodes = episodes,
          hasMoreEpisodes = hasMore,
          description = plDesc,
          channelHandle = extractChannelHandle(info.uploaderUrl),
        )
      }

      seriesSlug.startsWith("ytch:") -> {
        val handle = seriesSlug.removePrefix("ytch:")
        val channelUrl = handleToChannelUrl(handle)
        val resolvedUcId =
          handle.takeIf { it.startsWith("UC") }
            ?: prefs?.getCachedChannelUcId(handle)?.takeIf { it.startsWith("UC") }
            ?: runCatching { innerTube.resolveChannelUrlToBrowseId(channelUrl) }
              .getOrNull()
              ?.also { prefs?.setCachedChannelUcId(handle, it) }
        if (!resolvedUcId.isNullOrBlank()) {
          val useAuth = sessionManager.isAccountLinked() && (prefs?.youtubeSyncReadEnabled != false)
          val chRoot =
            runCatching { innerTube.fetchChannelBrowse(resolvedUcId, useAuthCookies = useAuth) }
              .getOrNull()
          if (chRoot != null && chRoot.title.isNotBlank()) {
            val videosTabPair =
              chRoot.tabParamsByLabel["videos"]
                ?: chRoot.tabParamsByLabel["live"]
                ?: chRoot.tabParamsByLabel["podcasts"]
            val rssDatesDeferred =
              graphIoScope.async {
                runCatching {
                    fetchChannelFeedViaRss(listOf(handle), perChannel = 15).associate {
                      it.slug to it.publishedDate
                    }
                  }
                  .getOrDefault(emptyMap())
              }
            val tabFeed =
              if (videosTabPair != null) {
                runCatching {
                    innerTube
                      .fetchChannelBrowse(
                        videosTabPair.first,
                        videosTabPair.second,
                        useAuthCookies = useAuth,
                      )
                      .feed
                  }
                  .getOrNull()
              } else null
            var rawEps = (tabFeed?.episodes.orEmpty().ifEmpty { chRoot.feed.episodes })
            val rssDates =
              if (rawEps.any { it.publishedDate.isBlank() }) rssDatesDeferred.await()
              else emptyMap()
            val primaryEps =
              rawEps
                .filter { it.durationMs == 0L || it.durationMs > 60_000L }
                .mapIndexed { idx, ep ->
                  ep.copy(
                    seriesSlug = seriesSlug,
                    seriesTitle = chRoot.title,
                    index = idx + 1,
                    publishedDate = ep.publishedDate.ifBlank { rssDates[ep.slug].orEmpty() },
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    channelAvatarUrl = chRoot.avatarUrl ?: ep.channelAvatarUrl,
                    creatorHandle = handle,
                  )
                }
            if (primaryEps.isNotEmpty()) {
              val showTabPairs =
                listOfNotNull(
                    chRoot.tabParamsByLabel["podcasts"],
                    chRoot.tabParamsByLabel["playlists"],
                  )
                  .filter { it != videosTabPair }
                  .distinct()
              val chPlaylists =
                showTabPairs
                  .flatMap { tabPair ->
                    runCatching {
                        val feedRes =
                          innerTube.fetchChannelBrowse(
                            tabPair.first,
                            tabPair.second,
                            useAuthCookies = useAuth,
                          ).feed
                        (feedRes.playlists +
                          feedRes.episodes.map { ep ->
                            DiscourseSeries(
                              slug = ep.slug,
                              title = ep.title,
                              language = "podcast",
                              episodeCount = 1,
                              imageUrl = ep.imageUrl,
                              sourceType = ContentSource.YOUTUBE_PLAYLIST,
                              channelId = handle,
                              channelName = chRoot.title,
                            )
                          })
                          .map { pl -> pl.copy(channelId = handle, channelName = chRoot.title) }
                      }
                      .getOrDefault(emptyList())
                  }
                  .distinctBy { it.slug }
              val commAndFeat =
                runCatching { fetchChannelCommunityAndFeatured(resolvedUcId, handle, chRoot.title) }
                  .getOrNull()
              val nextTok = tabFeed?.continuationToken ?: chRoot.feed.continuationToken
              val hasMoreIt = !nextTok.isNullOrBlank()
              if (hasMoreIt) {
                detailPagingCursors[seriesSlug] =
                  DetailPagingCursor.InnerTubeChannelCursor(
                    ucId = resolvedUcId,
                    continuationToken = nextTok,
                    channelTitle = chRoot.title,
                    avatar = chRoot.avatarUrl,
                    nextIndex = primaryEps.size + 1,
                  )
              } else {
                detailPagingCursors.remove(seriesSlug)
              }
              if (!chRoot.avatarUrl.isNullOrBlank()) {
                channelAvatarCache[handle] = chRoot.avatarUrl to System.currentTimeMillis()
                prefs?.setCachedChannelAvatar(handle, chRoot.avatarUrl)
              }
              val trueChannelTotal = chRoot.totalVideoCount.coerceAtLeast(primaryEps.size)
              return SeriesDetailResult(
                  series =
                    DiscourseSeries(
                      slug = seriesSlug,
                      title = chRoot.title,
                      language = detectSpokenLanguageHint(chRoot.title),
                      episodeCount = trueChannelTotal,
                      imageUrl = chRoot.avatarUrl,
                      sourceType = ContentSource.YOUTUBE_CHANNEL,
                      channelId = handle,
                      channelName = chRoot.title,
                      totalCatalogCount = trueChannelTotal,
                    ),
                  episodes = primaryEps,
                  hasMoreEpisodes = hasMoreIt,
                  description = chRoot.description,
                  subscriberCount = chRoot.subscriberCount,
                  channelHandle = handle,
                  relatedPlaylists = chPlaylists,
                  communityPosts = commAndFeat?.first.orEmpty(),
                  featuredChannels = commAndFeat?.second.orEmpty(),
                )
                .also { built ->
                  graphIoScope.launch {
                    runCatching { persistSeriesDetailToRoom(built, canonicalUcId = resolvedUcId) }
                  }
                }
            }
          }
        }
        val info = ChannelInfo.getInfo(yt, channelUrl)
        val ucId =
          info.id?.takeIf { it.startsWith("UC") }?.also { prefs?.setCachedChannelUcId(handle, it) }
        val trueUploadCountDeferred =
          graphIoScope.async {
            val safeUc = ucId ?: return@async 0
            runCatching {
                val uploadsUrl =
                  "https://www.youtube.com/playlist?list=UU${safeUc.removePrefix("UC")}"
                PlaylistInfo.getInfo(yt, uploadsUrl).streamCount.toInt().coerceAtLeast(0)
              }
              .getOrDefault(0)
          }
        val avatar = selectCompactThumbnailUrl(info.avatars, 240)
        val channelTitle = info.name ?: handle
        val channelBio = cleanHtmlText(info.description ?: "")
        channelBioCache[handle] = channelBio to avatar
        if (!avatar.isNullOrBlank()) {
          channelAvatarCache[handle] = avatar to System.currentTimeMillis()
          prefs?.setCachedChannelAvatar(handle, avatar)
        }
        val videosTab =
          info.tabs
            .firstOrNull { it.contentFilters.contains(ChannelTabs.PODCASTS) }
            ?.takeIf { info.tabs.none { t -> t.contentFilters.contains(ChannelTabs.VIDEOS) } }
            ?: info.tabs.firstOrNull { it.contentFilters.contains(ChannelTabs.VIDEOS) }
            ?: info.tabs.firstOrNull { it.contentFilters.contains(ChannelTabs.LIVESTREAMS) }
            ?: info.tabs.firstOrNull()

        val playlistTabs =
          info.tabs.filter { t ->
            t != videosTab &&
              (t.contentFilters.contains(ChannelTabs.PODCASTS) ||
                t.contentFilters.contains(ChannelTabs.PLAYLISTS))
          }
        val channelPlaylists =
          if (playlistTabs.isNotEmpty()) {
            val collected = mutableListOf<DiscourseSeries>()
            for (plTab in playlistTabs) {
              runCatching {
                var pageInfo = ChannelTabInfo.getInfo(yt, plTab)
                val pageItems = mutableListOf<PlaylistInfoItem>()
                pageItems.addAll(pageInfo.relatedItems.filterIsInstance<PlaylistInfoItem>())
                var pageNext = pageInfo.nextPage
                var pageStep = 0
                while (pageInfo.hasNextPage() && pageNext != null && pageStep < 3) {
                  val more =
                    runCatching { ChannelTabInfo.getMoreItems(yt, plTab, pageNext) }.getOrNull()
                      ?: break
                  pageItems.addAll(more.items.filterIsInstance<PlaylistInfoItem>())
                  pageNext = if (more.hasNextPage()) more.nextPage else null
                  pageStep++
                }
                pageItems
                  .mapNotNull { pl ->
                    val plId = extractPlaylistId(pl.url) ?: return@mapNotNull null
                    DiscourseSeries(
                      slug = "ytp:$plId",
                      title = pl.name ?: "Channel Series",
                      language = "playlist",
                      episodeCount = pl.streamCount.toInt().coerceAtLeast(1),
                      imageUrl = selectCompactThumbnailUrl(pl.thumbnails, 480),
                      sourceType = ContentSource.YOUTUBE_PLAYLIST,
                      channelId = handle,
                      channelName = channelTitle,
                    )
                  }
                  .forEach { collected.add(it) }
              }
            }
            collected.distinctBy { it.slug }
          } else emptyList()

        var hasMore = false
        val rssDateBackfillDeferred =
          graphIoScope.async {
            runCatching {
                fetchChannelFeedViaRss(listOf(handle), perChannel = 15).associate {
                  it.slug to it.publishedDate
                }
              }
              .getOrDefault(emptyMap())
          }
        val rawEpisodes =
          if (videosTab != null) {
            val tabInfo = ChannelTabInfo.getInfo(yt, videosTab)
            val parsed =
              tabInfo.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter { !it.isShortFormContent && it.duration > 60L }
                .mapIndexedNotNull { idx, item ->
                  val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                  val durMs = item.duration.coerceAtLeast(0L) * 1000L
                  val thumb =
                    selectCompactThumbnailUrl(item.thumbnails, 480)
                      ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                  DiscourseEpisode(
                    slug = "ytv:$vid",
                    seriesSlug = seriesSlug,
                    seriesTitle = channelTitle,
                    title = item.name ?: "Episode ${idx + 1}",
                    index = idx + 1,
                    durationText = formatMsText(durMs),
                    durationMs = durMs,
                    audioUrl = "ytv:$vid",
                    imageUrl = thumb,
                    description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                    language = channelTitle,
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
                    channelAvatarUrl = avatar,
                    creatorHandle = handle,
                  )
                }
            hasMore = tabInfo.hasNextPage() && tabInfo.nextPage != null
            if (hasMore) {
              detailPagingCursors[seriesSlug] =
                DetailPagingCursor.ChannelCursor(
                  tab = videosTab,
                  channelTitle = channelTitle,
                  avatar = avatar,
                  nextPage = tabInfo.nextPage,
                  nextIndex = parsed.size + 1,
                )
            } else {
              detailPagingCursors.remove(seriesSlug)
            }
            parsed
          } else {
            detailPagingCursors.remove(seriesSlug)
            emptyList()
          }
        val rssDates =
          if (rawEpisodes.any { it.publishedDate.isBlank() }) {
            rssDateBackfillDeferred.await()
          } else emptyMap()
        val episodes =
          if (rssDates.isEmpty()) rawEpisodes
          else {
            rawEpisodes.map { ep ->
              if (ep.publishedDate.isNotBlank()) ep
              else ep.copy(publishedDate = rssDates[ep.slug].orEmpty())
            }
          }

        val chTags = runCatching { info.tags.orEmpty() }.getOrDefault(emptyList())
        val plTitles = channelPlaylists.joinToString(" ") { it.title }
        val epTitlesSample = episodes.take(12).joinToString(" ") { it.title }
        val chClassification =
          OshoGenreClassifier.classify(
            title = channelTitle,
            tags = chTags,
            description = "$channelBio $plTitles $epTitlesSample",
            creatorName = channelTitle,
            creatorBio = channelBio,
            episodeCount = episodes.size,
          )
        dao?.let { safeDao ->
          graphIoScope.launch {
            runCatching {
              safeDao.upsertDiscoveredChannels(
                listOf(
                  DiscoveredChannelEntity(
                    channelHandle = handle,
                    channelName = channelTitle,
                    avatarUrl = avatar,
                    subscriberCount = info.subscriberCount.coerceAtLeast(0L),
                    medianDurationMs =
                      episodes
                        .map { it.durationMs }
                        .filter { it > 0L }
                        .sorted()
                        .let { d -> if (d.isEmpty()) 1_800_000L else d[d.size / 2] },
                    slopScore = 0f,
                    language = detectSpokenLanguageHint("$channelTitle $epTitlesSample"),
                    themeTagsCsv =
                      (chTags.take(6) + chClassification.orderedSubGenres)
                        .distinct()
                        .joinToString(","),
                    lastCheckedAt = System.currentTimeMillis(),
                    primaryGenreId = chClassification.primaryL2Id,
                    subGenresCsv = chClassification.orderedSubGenres.joinToString(","),
                    podcastPlaylistCount = channelPlaylists.size,
                  )
                )
              )
              val showEntities =
                channelPlaylists
                  .filter {
                    com.oshostream.app.data.local.SpokenContentPurityGate
                      .isStrictSpokenShowPlaylist(it)
                  }
                  .take(40)
                  .mapNotNull { pl ->
                    val scored =
                      com.oshostream.app.data.local.SpokenContentPurityGate
                        .scorePlaylistShowQuality(
                          title = pl.title,
                          channelName = channelTitle,
                          episodeCount = pl.episodeCount,
                          medianDurationMs = 0L,
                          avgViewCount = 0L,
                          creatorConsistency = 1.0f,
                          isOfficialChannelTab = true,
                        )
                    if (scored <= 0f) return@mapNotNull null
                    DiscoveredShowEntity(
                      playlistSlug = pl.slug,
                      parentChannelSlug = seriesSlug,
                      parentChannelName = channelTitle,
                      title = pl.title,
                      language =
                        detectSpokenLanguageHint("${pl.title} $channelTitle $epTitlesSample"),
                      episodeCount = pl.episodeCount,
                      imageUrl = pl.imageUrl,
                      topicTagsCsv =
                        (chClassification.orderedSubGenres + chTags.take(4))
                          .distinct()
                          .joinToString(","),
                      affinityScore = (scored + 0.14f).coerceIn(0.60f, 0.96f),
                      lastUpdatedAtMs = System.currentTimeMillis(),
                    )
                  }
              if (showEntities.isNotEmpty()) {
                safeDao.upsertDiscoveredShows(showEntities)
              }
            }
          }
        }
        val communityAndFeaturedDeferred =
          graphIoScope.async {
            val safeUc =
              ucId
                ?: return@async (emptyList<ChannelCommunityPost>() to emptyList<DiscourseSeries>())
            runCatching { fetchChannelCommunityAndFeatured(safeUc, handle, channelTitle) }
              .getOrDefault(emptyList<ChannelCommunityPost>() to emptyList())
          }
        val (communityPosts, featuredChannels) = communityAndFeaturedDeferred.await()
        val trueCatalogTotal =
          maxOf(runCatching { trueUploadCountDeferred.await() }.getOrDefault(0), episodes.size)
        SeriesDetailResult(
            series =
              DiscourseSeries(
                slug = seriesSlug,
                title = channelTitle,
                language = "Podcast • YouTube",
                episodeCount = trueCatalogTotal,
                imageUrl = avatar,
                sourceType = ContentSource.YOUTUBE_CHANNEL,
                channelId = handle,
                channelName = channelTitle,
                primaryGenreId = chClassification.primaryL2Id,
                subGenres = chClassification.orderedSubGenres,
                tags = chTags,
                spokenFormat = chClassification.spokenFormat.label,
                totalCatalogCount = trueCatalogTotal,
              ),
            episodes = episodes,
            hasMoreEpisodes = hasMore,
            description = channelBio,
            subscriberCount = info.subscriberCount,
            channelHandle = handle,
            relatedPlaylists = channelPlaylists,
            communityPosts = communityPosts,
            featuredChannels = featuredChannels,
          )
          .also { built ->
            graphIoScope.launch {
              runCatching { persistSeriesDetailToRoom(built, canonicalUcId = ucId) }
            }
          }
      }

      seriesSlug.startsWith("yts:") -> {
        val parts = seriesSlug.removePrefix("yts:").split(":", limit = 3)
        val langHint = parts.getOrNull(0) ?: "all"
        val idKey = parts.getOrNull(1) ?: ""
        val searchQuery = parts.getOrNull(2)?.ifBlank { idKey } ?: seriesSlug.removePrefix("yts:")
        val curatedMeta = CURATED_AUDIOBOOKS.firstOrNull { it.id == idKey }
        val title = curatedMeta?.title ?: searchQuery.replaceFirstChar { it.uppercase() }

        var primaryErr: Exception? = null
        val books =
          try {
            search(searchQuery, YouTubeFilterMode.AUDIOBOOKS, langHint)
          } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
          } catch (e: Exception) {
            primaryErr = e
            emptyList()
          }
        val finalHits =
          if (books.isNotEmpty()) books
          else {
            search(searchQuery, YouTubeFilterMode.SPOKEN, langHint).ifEmpty {
              if (primaryErr != null) throw primaryErr else emptyList()
            }
          }

        val episodes =
          finalHits
            .filter { it.slug.startsWith("ytv:") }
            .mapIndexed { idx, s ->
              val vid = s.slug.removePrefix("ytv:")
              DiscourseEpisode(
                slug = "ytv:$vid",
                seriesSlug = seriesSlug,
                seriesTitle = title,
                title = s.title,
                index = idx + 1,
                durationText = s.language,
                durationMs = 0L,
                audioUrl = "ytv:$vid",
                imageUrl = s.imageUrl,
                language = s.channelName ?: (curatedMeta?.authorOrChannel ?: "Audiobook"),
                sourceType = ContentSource.YOUTUBE_VIDEO,
              )
            }

        SeriesDetailResult(
          series =
            DiscourseSeries(
              slug = seriesSlug,
              title = title,
              language = "${langHint.replaceFirstChar { it.uppercase() }} • Audiobook Editions",
              episodeCount = episodes.size,
              imageUrl = episodes.firstOrNull()?.imageUrl,
              sourceType = ContentSource.YOUTUBE_PLAYLIST,
              channelName = curatedMeta?.authorOrChannel ?: "Audiobook Collection",
            ),
          episodes = episodes,
        )
      }

      else -> throw IllegalArgumentException("Unsupported audiobook slug: $seriesSlug")
    }
  }

  suspend fun loadMoreDetailEpisodes(seriesSlug: String): Pair<List<DiscourseEpisode>, Boolean> =
    withContext(Dispatchers.IO) {
      if (!detailPagingCursors.containsKey(seriesSlug)) {
        dao?.getSeriesCache(seriesSlug)?.continuationJson?.let { json ->
          restoreContinuationCursorFromJson(seriesSlug, json)
        }
      }
      var cursor = detailPagingCursors[seriesSlug]
      if (cursor == null && seriesSlug.startsWith("ytp:")) {
        val refreshed = runCatching { fetchDetailLive(seriesSlug) }.getOrNull()
        cursor = detailPagingCursors[seriesSlug]
        if (cursor == null && refreshed == null) {
          return@withContext (emptyList<DiscourseEpisode>() to false)
        }
        val activeCursor = cursor
        if (activeCursor is DetailPagingCursor.InnerTubePlaylistCursor && !activeCursor.continuationToken.isNullOrBlank()) {
          // Proceed directly into page 2 fetch with the freshly restored continuation token
        } else {
          val moreEps = refreshed?.episodes.orEmpty()
          return@withContext (moreEps to (refreshed?.hasMoreEpisodes == true))
        }
      }
      if (cursor == null) {
        return@withContext (emptyList<DiscourseEpisode>() to false)
      }
      ensureInit()
      val yt = ServiceList.YouTube
      when (cursor) {
        is DetailPagingCursor.ChannelCursor -> {
          val page = cursor.nextPage ?: return@withContext (emptyList<DiscourseEpisode>() to false)
          val more = ChannelTabInfo.getMoreItems(yt, cursor.tab, page)
          var nextIdx = cursor.nextIndex
          val newEps =
            more.items
              .filterIsInstance<StreamInfoItem>()
              .filter { !it.isShortFormContent && it.duration > 60L }
              .mapNotNull { item ->
                val vid = extractVideoId(item.url) ?: return@mapNotNull null
                val durMs = item.duration.coerceAtLeast(0L) * 1000L
                val thumb =
                  selectCompactThumbnailUrl(item.thumbnails, 480)
                    ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                val ep =
                  DiscourseEpisode(
                    slug = "ytv:$vid",
                    seriesSlug = seriesSlug,
                    seriesTitle = cursor.channelTitle,
                    title = item.name ?: "Episode $nextIdx",
                    index = nextIdx,
                    durationText = formatMsText(durMs),
                    durationMs = durMs,
                    audioUrl = "ytv:$vid",
                    imageUrl = thumb,
                    description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                    language = cursor.channelTitle,
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
                    channelAvatarUrl = cursor.avatar,
                  )
                nextIdx++
                ep
              }
          val hasMore = more.hasNextPage() && more.nextPage != null
          if (hasMore) {
            detailPagingCursors[seriesSlug] =
              cursor.copy(nextPage = more.nextPage, nextIndex = nextIdx)
          } else {
            detailPagingCursors.remove(seriesSlug)
          }
          persistPageAppendToRoom(seriesSlug, cursor.channelTitle, newEps, hasMore)
          newEps to hasMore
        }

        is DetailPagingCursor.PlaylistCursor -> {
          val page = cursor.nextPage ?: return@withContext (emptyList<DiscourseEpisode>() to false)
          val more = PlaylistInfo.getMoreItems(yt, cursor.playlistUrl, page)
          var nextIdx = cursor.nextIndex
          val newEps =
            more.items
              .filterIsInstance<StreamInfoItem>()
              .filter { !it.isShortFormContent }
              .mapNotNull { item ->
                val vid = extractVideoId(item.url) ?: return@mapNotNull null
                val durMs = item.duration.coerceAtLeast(0L) * 1000L
                val thumb =
                  selectCompactThumbnailUrl(item.thumbnails, 480)
                    ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                val ep =
                  DiscourseEpisode(
                    slug = "ytv:$vid",
                    seriesSlug = seriesSlug,
                    seriesTitle = cursor.seriesTitle,
                    title = item.name ?: "Episode $nextIdx",
                    index = nextIdx,
                    durationText = formatMsText(durMs),
                    durationMs = durMs,
                    audioUrl = "ytv:$vid",
                    imageUrl = thumb,
                    description = item.shortDescription?.takeIf { it.isNotBlank() } ?: "",
                    language = item.uploaderName ?: cursor.uploader,
                    sourceType = ContentSource.YOUTUBE_PLAYLIST,
                    publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
                  )
                nextIdx++
                ep
              }
          val hasMore = more.hasNextPage() && more.nextPage != null
          if (hasMore) {
            detailPagingCursors[seriesSlug] =
              cursor.copy(nextPage = more.nextPage, nextIndex = nextIdx)
          } else {
            detailPagingCursors.remove(seriesSlug)
          }
          persistPageAppendToRoom(seriesSlug, cursor.seriesTitle, newEps, hasMore)
          newEps to hasMore
        }

        is DetailPagingCursor.InnerTubeChannelCursor -> {
          val tok =
            cursor.continuationToken ?: return@withContext (emptyList<DiscourseEpisode>() to false)
          val more = innerTube.fetchChannelBrowse(cursor.ucId, continuation = tok).feed
          var nextIdx = cursor.nextIndex
          val newEps =
            more.episodes
              .filter { it.durationMs == 0L || it.durationMs > 60_000L }
              .map { ep ->
                val mapped =
                  ep.copy(
                    seriesSlug = seriesSlug,
                    seriesTitle = cursor.channelTitle,
                    index = nextIdx,
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    channelAvatarUrl = cursor.avatar ?: ep.channelAvatarUrl,
                  )
                nextIdx++
                mapped
              }
          val hasMore = !more.continuationToken.isNullOrBlank()
          if (hasMore) {
            detailPagingCursors[seriesSlug] =
              cursor.copy(continuationToken = more.continuationToken, nextIndex = nextIdx)
          } else {
            detailPagingCursors.remove(seriesSlug)
          }
          persistPageAppendToRoom(seriesSlug, cursor.channelTitle, newEps, hasMore)
          newEps to hasMore
        }

        is DetailPagingCursor.InnerTubePlaylistCursor -> {
          val tok =
            cursor.continuationToken ?: return@withContext (emptyList<DiscourseEpisode>() to false)
          val more = innerTube.fetchPlaylistBrowse(cursor.playlistId, continuation = tok)
          var nextIdx = cursor.nextIndex
          val newEps =
            more.episodes.map { ep ->
              val mapped =
                ep.copy(
                  seriesSlug = seriesSlug,
                  seriesTitle = cursor.seriesTitle,
                  index = nextIdx,
                  sourceType = ContentSource.YOUTUBE_PLAYLIST,
                )
              nextIdx++
              mapped
            }
          val hasMore = !more.continuationToken.isNullOrBlank()
          if (hasMore) {
            detailPagingCursors[seriesSlug] =
              cursor.copy(continuationToken = more.continuationToken, nextIndex = nextIdx)
          } else {
            detailPagingCursors.remove(seriesSlug)
          }
          persistPageAppendToRoom(seriesSlug, cursor.seriesTitle, newEps, hasMore)
          newEps to hasMore
        }
      }
    }

  private fun resolveCleanVideoId(videoIdOrSlug: String): String {
    extractVideoId(videoIdOrSlug)?.let {
      return it
    }
    return videoIdOrSlug
      .removePrefix("ytv_t:")
      .removePrefix("ytv_orig:")
      .removePrefix("ytv:")
      .removePrefix("ytc_ep:")
      .substringBefore(":")
      .trim()
  }

  suspend fun prefetchChaptersAndAboutIfNeeded(videoIdOrSlug: String): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val videoId = resolveCleanVideoId(videoIdOrSlug)
      val existingChapters = getCachedChapters(videoIdOrSlug)
      if (existingChapters.size >= 2 && videoAboutCache.containsKey(videoId)) {
        return@withContext existingChapters
      }
      runCatching { fetchStreamInfoSingleFlight(videoId, preserveExistingStreams = true) }
      getCachedChapters(videoIdOrSlug)
    }

  suspend fun resolveAudioTracks(
    videoIdOrSlug: String,
    dataSaver: Boolean = false,
    forceRefresh: Boolean = false,
    preferLegacyFallbackFirst: Boolean = false,
  ): List<AudioTrackOption> =
    withContext(Dispatchers.IO) {
      val videoId = resolveCleanVideoId(videoIdOrSlug)
      val now = System.currentTimeMillis()
      val modeSuffix = if (dataSaver) "ds" else "hq"
      val cacheKey = "${videoId}_tracks_$modeSuffix"
      val hasUnthrottledDirect =
        sessionManager.isAccountLinked() || !sessionManager.getCachedPoToken(videoId).isNullOrBlank()
      if (forceRefresh) {
        // Do NOT wipe memory/disk caches before fresh extraction succeeds — a transient network
        // failure should not destroy valid cached streams. Fresh writes overwrite atomically.
        inFlightStreamInfo.remove(videoId)
      } else {
        val cached = audioTracksCache[cacheKey]
        val validCached =
          cached?.first?.filter { it.streamUrl.startsWith("http", ignoreCase = true) }.orEmpty()
        val cachedPoTGatedOnly =
          validCached.isNotEmpty() &&
            validCached.all { YouTubeStreamResolver.isPoTokenGatedClientUrl(it.streamUrl) }
        if (cached != null && now < cached.second && validCached.isNotEmpty() && !cachedPoTGatedOnly) {
          return@withContext validCached
        }
        diskCache
          ?.getIfFresh<CachedExtractedStreams>(
            "stream_bundle:${videoId}_$modeSuffix",
            STREAM_CACHE_TTL_MS,
          )
          ?.takeIf { bundle ->
            now < bundle.expiresAtMs &&
              bundle.tracks.any {
                it.streamUrl.startsWith("http", ignoreCase = true) &&
                  !YouTubeStreamResolver.isPoTokenGatedClientUrl(it.streamUrl)
              }
          }
          ?.let { diskBundle ->
            val validDisk =
              diskBundle.tracks.filter { it.streamUrl.startsWith("http", ignoreCase = true) }
            audioTracksCache[cacheKey] = validDisk to diskBundle.expiresAtMs
            if (diskBundle.videoTracks.isNotEmpty()) {
              videoTracksCache[videoId] = diskBundle.videoTracks to diskBundle.expiresAtMs
            }
            return@withContext validDisk
          }
      }
      var innerTubeErr: Throwable? = null
      var legacyErr: Throwable? = null
      val tryNewPipeFirst = preferLegacyFallbackFirst || !hasUnthrottledDirect
      if (tryNewPipeFirst) {
        runCatching { fetchStreamInfoSingleFlight(videoId, preserveExistingStreams = false) }
          .onFailure { legacyErr = it }
        if (audioTracksCache[cacheKey]?.first.isNullOrEmpty()) {
          runCatching { fetchAndWarmViaMultiClientInnerTube(videoId) }
            .onFailure { innerTubeErr = it }
        }
      } else {
        runCatching { fetchAndWarmViaMultiClientInnerTube(videoId) }.onFailure { innerTubeErr = it }
        if (audioTracksCache[cacheKey]?.first.isNullOrEmpty()) {
          runCatching { fetchStreamInfoSingleFlight(videoId, preserveExistingStreams = false) }
            .onFailure { legacyErr = it }
        }
      }
      val tracks =
        audioTracksCache[cacheKey]
          ?.first
          ?.filter { it.streamUrl.startsWith("http", ignoreCase = true) }
          .orEmpty()
      if (tracks.isEmpty()) {
        val isNetworkFailure =
          isLikelyNetworkFailure(legacyErr) || isLikelyNetworkFailure(innerTubeErr)
        if (isNetworkFailure) {
          throw IllegalStateException(
            "Network error resolving audio for $videoId — check internet connection"
          )
        }
        val reason =
          innerTube.getLastPlayerFailureReason(videoId)
            ?: legacyErr?.message?.takeIf { it.isNotBlank() }?.take(120)
            ?: innerTubeErr?.message?.takeIf { it.isNotBlank() }?.take(120)
        val suffix = reason?.let { " ($it)" }.orEmpty()
        throw IllegalStateException("No playable audio stream found for $videoId$suffix")
      }
      tracks
    }

  private fun isLikelyNetworkFailure(t: Throwable?): Boolean {
    var cur = t
    while (cur != null) {
      if (
        cur is java.net.UnknownHostException ||
          cur is java.net.ConnectException ||
          cur is java.net.SocketTimeoutException
      ) {
        return true
      }
      cur = cur.cause
    }
    return false
  }

  fun getCachedVideoTracks(videoIdOrSlug: String): List<VideoTrackOption> {
    val videoId = resolveCleanVideoId(videoIdOrSlug)
    val cached = videoTracksCache[videoId] ?: return emptyList()
    return if (System.currentTimeMillis() < cached.second) cached.first else emptyList()
  }

  suspend fun resolveVideoTracks(
    videoIdOrSlug: String,
    forceRefresh: Boolean = false,
    preferLegacyFallbackFirst: Boolean = false,
  ): List<VideoTrackOption> =
    withContext(Dispatchers.IO) {
      val videoId = resolveCleanVideoId(videoIdOrSlug)
      val now = System.currentTimeMillis()
      val hasUnthrottledDirect =
        sessionManager.isAccountLinked() || !sessionManager.getCachedPoToken(videoId).isNullOrBlank()
      if (forceRefresh) {
        videoTracksCache.remove(videoId)
        audioTracksCache.remove("${videoId}_tracks_hq")
        audioTracksCache.remove("${videoId}_tracks_ds")
        inFlightStreamInfo.remove(videoId)
        diskCache?.let { dc ->
          runCatching {
            dc.remove("stream_bundle:${videoId}_hq")
            dc.remove("stream_bundle:${videoId}_ds")
          }
        }
      } else {
        val cached = videoTracksCache[videoId]
        val cachedPoTGatedOnly =
          cached?.first?.isNotEmpty() == true &&
            cached.first.all { YouTubeStreamResolver.isPoTokenGatedClientUrl(it.streamUrl) }
        if (cached != null && now < cached.second && cached.first.isNotEmpty() && !cachedPoTGatedOnly) {
          return@withContext cached.first
        }
        diskCache
          ?.getIfFresh<CachedExtractedStreams>("stream_bundle:${videoId}_hq", STREAM_CACHE_TTL_MS)
          ?.takeIf { bundle ->
            bundle.videoTracks.any { !YouTubeStreamResolver.isPoTokenGatedClientUrl(it.streamUrl) } &&
              now < bundle.expiresAtMs
          }
          ?.let { diskBundle ->
            videoTracksCache[videoId] = diskBundle.videoTracks to diskBundle.expiresAtMs
            if (diskBundle.tracks.isNotEmpty()) {
              audioTracksCache["${videoId}_tracks_hq"] = diskBundle.tracks to diskBundle.expiresAtMs
            }
            return@withContext diskBundle.videoTracks
          }
      }
      val tryNewPipeFirst = preferLegacyFallbackFirst || !hasUnthrottledDirect
      if (tryNewPipeFirst) {
        runCatching { fetchStreamInfoSingleFlight(videoId, preserveExistingStreams = false) }
        if (videoTracksCache[videoId]?.first.isNullOrEmpty()) {
          runCatching { fetchAndWarmViaMultiClientInnerTube(videoId) }
        }
      } else {
        runCatching { fetchAndWarmViaMultiClientInnerTube(videoId) }
        if (videoTracksCache[videoId]?.first.isNullOrEmpty()) {
          runCatching { fetchStreamInfoSingleFlight(videoId, preserveExistingStreams = false) }
        }
      }
      videoTracksCache[videoId]?.first.orEmpty()
    }

  fun getCachedAudioTracks(
    videoIdOrSlug: String,
    dataSaver: Boolean = false,
  ): List<AudioTrackOption> {
    val videoId = resolveCleanVideoId(videoIdOrSlug)
    val modeSuffix = if (dataSaver) "ds" else "hq"
    val cached = audioTracksCache["${videoId}_tracks_$modeSuffix"] ?: return emptyList()
    return if (System.currentTimeMillis() < cached.second) {
      cached.first.filter { it.streamUrl.startsWith("http", ignoreCase = true) }
    } else emptyList()
  }

  /**
   * Low-latency hedged resolver for user tap-to-play:
   * - Checks memory/disk caches first (0 network round-trips).
   * - On cold miss, races direct InnerTube (`/player` on [criticalHttpClient] with ZERO blocking
   *   on PoToken minting or `base.js` compile) against NewPipe (`VISIONOS`/`WEB` unthrottled)
   *   after a short hedge delay so whichever responds first wins immediately.
   * - Returns BOTH audio AND video tracks atomically from the single winning response.
   * - If an un-PoTokened native URL (`ANDROID_VR`/`IOS`) wins, marks `needsUnthrottledUpgrade=true`
   *   so `PlayerController` silently refreshes to an unthrottled URL in `STEADY_B`.
   */
  suspend fun resolvePlaybackBundleHedged(
    videoIdOrSlug: String,
    dataSaver: Boolean = false,
    forceRefresh: Boolean = false,
    preferredTrackKey: String? = null,
    preferWebCipher: Boolean = false,
    hedgeDelayMs: Long = 250L,
  ): PlaybackStreamBundle =
    withContext(Dispatchers.IO) {
      val videoId = resolveCleanVideoId(videoIdOrSlug)
      val now = System.currentTimeMillis()
      val modeSuffix = if (dataSaver) "ds" else "hq"
      val cacheKey = "${videoId}_tracks_$modeSuffix"

      if (forceRefresh) {
        // Do NOT wipe memory/disk caches before fresh extraction succeeds — a transient network
        // failure should not destroy valid cached streams. Fresh writes overwrite atomically.
        inFlightStreamInfo.remove(videoId)
      } else {
        val memTracks = getCachedAudioTracks(videoId, dataSaver)
        val memVids = getCachedVideoTracks(videoId)
        val memPoTGated =
          memTracks.isNotEmpty() &&
            memTracks.all { YouTubeStreamResolver.isPoTokenGatedClientUrl(it.streamUrl) }
        if (memTracks.isNotEmpty() && !memPoTGated) {
          val picked =
            preferredTrackKey?.let { pk -> memTracks.firstOrNull { it.trackKey == pk } }
              ?: memTracks.firstOrNull()
          return@withContext PlaybackStreamBundle(
            audioTrack = picked,
            videoTracks = memVids,
            audioTracks = memTracks,
            winnerSource = "mem_cache",
            needsUnthrottledUpgrade = false,
          )
        }
        diskCache
          ?.getIfFresh<CachedExtractedStreams>(
            "stream_bundle:${videoId}_$modeSuffix",
            STREAM_CACHE_TTL_MS,
          )
          ?.takeIf { bundle ->
            now < bundle.expiresAtMs &&
              bundle.tracks.any {
                it.streamUrl.startsWith("http", ignoreCase = true) &&
                  !YouTubeStreamResolver.isPoTokenGatedClientUrl(it.streamUrl)
              }
          }
          ?.let { diskBundle ->
            val validDisk =
              diskBundle.tracks.filter { it.streamUrl.startsWith("http", ignoreCase = true) }
            audioTracksCache[cacheKey] = validDisk to diskBundle.expiresAtMs
            if (diskBundle.videoTracks.isNotEmpty()) {
              videoTracksCache[videoId] = diskBundle.videoTracks to diskBundle.expiresAtMs
            }
            val picked =
              preferredTrackKey?.let { pk -> validDisk.firstOrNull { it.trackKey == pk } }
                ?: validDisk.firstOrNull()
            return@withContext PlaybackStreamBundle(
              audioTrack = picked,
              videoTracks = diskBundle.videoTracks,
              audioTracks = validDisk,
              winnerSource = "disk_cache",
              needsUnthrottledUpgrade = false,
            )
          }
      }

      val hasDirectPoTOrAuth =
        sessionManager.isAccountLinked() || !sessionManager.getCachedPoToken(videoId).isNullOrBlank()
      // Un-PoTokened ANDROID_VR/IOS URLs return HTTP 403 past the head window across audio & video
      // rungs, so when unlinked without a cached PoToken, always prefer unthrottled NewPipe first
      // and only hedge InnerTube after a longer grace delay.
      val startNewPipeFirst = preferWebCipher || !hasDirectPoTOrAuth
      val effectiveHedgeDelayMs = if (startNewPipeFirst) maxOf(hedgeDelayMs, 1_500L) else hedgeDelayMs
      val winner = CompletableDeferred<PlaybackStreamBundle?>()

      // Launch hedged lanes on graphIoScope (NOT structured coroutineScope) so the exact
      // millisecond the faster lane wins, tap-to-play returns immediately without waiting for
      // a slower blocking OkHttp/NewPipe read on the losing lane to unwind.
      val jobA =
        graphIoScope.launch {
          if (startNewPipeFirst) {
            val npOk =
              runCatching { fetchStreamInfoSingleFlight(videoId, preserveExistingStreams = false) }
                .isSuccess
            val tracks = if (npOk || !forceRefresh) getCachedAudioTracks(videoId, dataSaver) else emptyList()
            if (tracks.isNotEmpty()) {
              val picked =
                preferredTrackKey?.let { pk -> tracks.firstOrNull { it.trackKey == pk } }
                  ?: tracks.firstOrNull()
              winner.complete(
                PlaybackStreamBundle(
                  audioTrack = picked,
                  videoTracks = getCachedVideoTracks(videoId),
                  audioTracks = tracks,
                  winnerSource = "NEWPIPE",
                  needsUnthrottledUpgrade = false,
                )
              )
            }
          } else {
            val ok =
              runCatching {
                  fetchAndWarmViaMultiClientInnerTube(
                    videoId = videoId,
                    useCriticalClient = true,
                    allowBlockingPoToken = false,
                    allowBlockingSts = false,
                    fastNativeOnly = false,
                  )
                }
                .getOrDefault(false)
            if (ok) {
              val tracks = getCachedAudioTracks(videoId, dataSaver)
              if (tracks.isNotEmpty()) {
                val picked =
                  preferredTrackKey?.let { pk -> tracks.firstOrNull { it.trackKey == pk } }
                    ?: tracks.firstOrNull()
                val needsUpgrade =
                  picked != null &&
                    YouTubeStreamResolver.isPoTokenGatedClientUrl(picked.streamUrl)
                winner.complete(
                  PlaybackStreamBundle(
                    audioTrack = picked,
                    videoTracks = getCachedVideoTracks(videoId),
                    audioTracks = tracks,
                    winnerSource = innerTube.getLastPlayerWinner(videoId) ?: "INNERTUBE",
                    needsUnthrottledUpgrade = needsUpgrade,
                  )
                )
              }
            }
          }
        }

      val jobB =
        graphIoScope.launch {
          kotlinx.coroutines.delay(effectiveHedgeDelayMs.coerceIn(100L, 2_500L))
          if (winner.isCompleted) return@launch
          if (startNewPipeFirst) {
            val ok =
              runCatching {
                  fetchAndWarmViaMultiClientInnerTube(
                    videoId = videoId,
                    useCriticalClient = true,
                    allowBlockingPoToken = false,
                    allowBlockingSts = false,
                    fastNativeOnly = false,
                  )
                }
                .getOrDefault(false)
            if (ok) {
              val tracks = getCachedAudioTracks(videoId, dataSaver)
              if (tracks.isNotEmpty()) {
                val picked =
                  preferredTrackKey?.let { pk -> tracks.firstOrNull { it.trackKey == pk } }
                    ?: tracks.firstOrNull()
                val needsUpgrade =
                  picked != null &&
                    YouTubeStreamResolver.isPoTokenGatedClientUrl(picked.streamUrl)
                winner.complete(
                  PlaybackStreamBundle(
                    audioTrack = picked,
                    videoTracks = getCachedVideoTracks(videoId),
                    audioTracks = tracks,
                    winnerSource = "${innerTube.getLastPlayerWinner(videoId) ?: "INNERTUBE"}_hedge",
                    needsUnthrottledUpgrade = needsUpgrade,
                  )
                )
              }
            }
          } else {
            val npOk =
              runCatching { fetchStreamInfoSingleFlight(videoId, preserveExistingStreams = false) }
                .isSuccess
            val tracks = if (npOk || !forceRefresh) getCachedAudioTracks(videoId, dataSaver) else emptyList()
            if (tracks.isNotEmpty()) {
              val picked =
                preferredTrackKey?.let { pk -> tracks.firstOrNull { it.trackKey == pk } }
                  ?: tracks.firstOrNull()
              winner.complete(
                PlaybackStreamBundle(
                  audioTrack = picked,
                  videoTracks = getCachedVideoTracks(videoId),
                  audioTracks = tracks,
                  winnerSource = "NEWPIPE_hedge",
                  needsUnthrottledUpgrade = false,
                )
              )
            }
          }
        }

      val jobFallbackWatcher =
        graphIoScope.launch {
          jobA.join()
          jobB.join()
          if (!winner.isCompleted) {
            val ok =
              runCatching {
                  fetchAndWarmViaMultiClientInnerTube(
                    videoId = videoId,
                    useCriticalClient = true,
                    allowBlockingPoToken = false,
                    allowBlockingSts = false,
                    fastNativeOnly = false,
                  )
                }
                .getOrDefault(false)
            val tracks = if (ok) getCachedAudioTracks(videoId, dataSaver) else emptyList()
            if (tracks.isNotEmpty()) {
              val picked =
                preferredTrackKey?.let { pk -> tracks.firstOrNull { it.trackKey == pk } }
                  ?: tracks.firstOrNull()
              winner.complete(
                PlaybackStreamBundle(
                  audioTrack = picked,
                  videoTracks = getCachedVideoTracks(videoId),
                  audioTracks = tracks,
                  winnerSource = "${innerTube.getLastPlayerWinner(videoId) ?: "INNERTUBE"}_fallback",
                  needsUnthrottledUpgrade =
                    picked != null &&
                      YouTubeStreamResolver.isPoTokenGatedClientUrl(picked.streamUrl),
                )
              )
            } else {
              winner.complete(null)
            }
          }
        }

      val resolved =
        try {
          withTimeoutOrNull(8_000L) { winner.await() }
        } finally {
          jobA.cancel()
          jobB.cancel()
          jobFallbackWatcher.cancel()
        }
      resolved
        ?: throw IllegalStateException(
          "No playable audio stream found for $videoId" +
            (innerTube.getLastPlayerFailureReason(videoId)?.let { " ($it)" }.orEmpty())
        )
    }

  /**
   * Atomically refreshes BOTH fresh audio & video streams for fast error recovery in <1s,
   * prioritizing unthrottled ciphered streams (NewPipe `VISIONOS`/`WEB`) when PoToken is absent so
   * mid-stream seeks and Audio -> Video switches never hit 403 past the initial byte window.
   * Never wipes newly resolved audio tracks when checking video availability.
   */
  suspend fun resolveFreshPlaybackBundle(
    videoIdOrSlug: String,
    dataSaver: Boolean = false,
    preferredTrackKey: String? = null,
    preferWebCipher: Boolean = false,
  ): PlaybackStreamBundle =
    withContext(Dispatchers.IO) {
      val videoId = resolveCleanVideoId(videoIdOrSlug)
      val effectivePreferCipher =
        preferWebCipher ||
          (!sessionManager.isAccountLinked() && sessionManager.getCachedPoToken(videoId).isNullOrBlank())
      val firstBundle =
        runCatching {
            resolvePlaybackBundleHedged(
              videoIdOrSlug = videoIdOrSlug,
              dataSaver = dataSaver,
              forceRefresh = true,
              preferredTrackKey = preferredTrackKey,
              preferWebCipher = effectivePreferCipher,
              hedgeDelayMs = 200L,
            )
          }
          .getOrNull()
      if (firstBundle != null && firstBundle.audioTrack != null) {
        return@withContext firstBundle
      }
      PlaybackStreamBundle(audioTrack = null, videoTracks = getCachedVideoTracks(videoIdOrSlug))
    }

  suspend fun resolveMuxedVideoStreamUrl(videoIdOrSlug: String): String? =
    withContext(Dispatchers.IO) {
      val videoId = resolveCleanVideoId(videoIdOrSlug)
      val info = runCatching { fetchStreamInfoSingleFlight(videoId) }.getOrNull()
      val newPipeMuxed =
        info
          ?.videoStreams
          .orEmpty()
          .filter { !it.content.isNullOrBlank() && it.height in 240..1080 }
          .sortedByDescending { it.height }
          .firstOrNull { vs ->
            val fmt = vs.format?.suffix?.lowercase()
            fmt == "mp4" || fmt == "m4v" || vs.codec?.contains("avc", true) == true
          }
          ?.content
          ?: info
            ?.videoStreams
            .orEmpty()
            .filter { !it.content.isNullOrBlank() && it.height in 240..1080 }
            .maxByOrNull { it.height }
            ?.content
      if (!newPipeMuxed.isNullOrBlank()) return@withContext newPipeMuxed
      // Fallback to multi-client InnerTube video/muxed streams if NewPipe returns none
      val useAuth = sessionManager.isAccountLinked() && (prefs?.youtubeSyncReadEnabled != false)
      val res =
        runCatching {
            innerTube.fetchPlayerWithFallback(videoId = videoId, useAuthCookies = useAuth)
          }
          .getOrNull()
      res
        ?.videoTracks
        ?.filter { it.streamUrl.startsWith("http", ignoreCase = true) && it.height in 240..1080 }
        ?.maxByOrNull { it.height }
        ?.streamUrl
        ?: res
          ?.audioTracks
          ?.firstOrNull {
            it.mimeType.startsWith("video/", ignoreCase = true) &&
              it.streamUrl.startsWith("http", ignoreCase = true)
          }
          ?.streamUrl
    }

  suspend fun resolveAudioStreamUrl(
    videoIdOrSlug: String,
    dataSaver: Boolean = false,
    forceRefresh: Boolean = false,
    preferredTrackKey: String? = null,
  ): String =
    withContext(Dispatchers.IO) {
      val tracks = resolveAudioTracks(videoIdOrSlug, dataSaver, forceRefresh)
      val picked =
        if (!preferredTrackKey.isNullOrBlank()) {
          tracks.firstOrNull { it.trackKey == preferredTrackKey } ?: tracks.first()
        } else {
          tracks.first()
        }
      picked.streamUrl
    }

  private fun extractExpireAtMs(url: String): Long? {
    val m = EXPIRE_PARAM_REGEX.find(url) ?: return null
    val epochSec = m.groupValues[1].toLongOrNull() ?: return null
    val rawExpiryMs = epochSec * 1000L
    val now = System.currentTimeMillis()
    if (rawExpiryMs <= now + 60_000L) return rawExpiryMs - 60_000L
    return (rawExpiryMs - 10 * 60_000L).coerceAtLeast(now + 60_000L)
  }

  private fun selectBestAudioUrl(info: StreamInfo, dataSaver: Boolean = false): String? {
    return pickBestAudioStream(info.audioStreams.orEmpty(), dataSaver)?.content
  }

  fun getCachedChapters(videoIdOrSlug: String): List<DiscourseEpisode> {
    val videoId =
      extractVideoId(videoIdOrSlug)
        ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
    return videoChaptersCache[videoId].orEmpty()
  }

  suspend fun fetchBestSubtitleVtt(videoIdOrSlug: String): String? =
    withContext(Dispatchers.IO) {
      val videoId =
        extractVideoId(videoIdOrSlug)
          ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
      var tracks = videoSubtitlesCache[videoId]
      val directCaptionUrl = videoCaptionUrlCache[videoId]
      // Fast path: if InnerTube stream resolution already captured a caption URL, use it first
      // without triggering a heavy NewPipe HTML/JS watch-page extraction.
      if (tracks.isNullOrEmpty() && !directCaptionUrl.isNullOrBlank()) {
        val fastUrl =
          if (directCaptionUrl.contains("fmt=")) directCaptionUrl.replace(CAPTION_FMT_REGEX, "fmt=vtt")
          else if (directCaptionUrl.contains("?")) "$directCaptionUrl&fmt=vtt"
          else "$directCaptionUrl?fmt=vtt"
        val fastVtt =
          runCatching {
              val req =
                okhttp3.Request.Builder()
                  .url(fastUrl)
                  .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                  .build()
              httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string()?.takeIf { it.isNotBlank() } else null
              }
            }
            .getOrNull()
        if (fastVtt != null) return@withContext fastVtt
      }
      if (tracks == null) {
        runCatching {
          fetchStreamInfoSingleFlight(videoId, preserveExistingStreams = true)
          tracks = videoSubtitlesCache[videoId]
        }
      }
      if (tracks.isNullOrEmpty() && videoCaptionUrlCache[videoId] == null) {
        runCatching { fetchPlayerMetadataOnly(videoId) }
      }
      val list = tracks.orEmpty()
      val picked =
        list.firstOrNull {
          !it.isAutoGenerated &&
            it.languageTag.startsWith("en", true) &&
            it.format == MediaFormat.VTT
        }
          ?: list.firstOrNull {
            !it.isAutoGenerated &&
              it.languageTag.startsWith("hi", true) &&
              it.format == MediaFormat.VTT
          }
          ?: list.firstOrNull { it.languageTag.startsWith("en", true) }
          ?: list.firstOrNull { it.languageTag.startsWith("hi", true) }
          ?: list.firstOrNull()

      val subUrl =
        picked?.let { p ->
          runCatching {
              val base = p.content
              if (p.format == MediaFormat.VTT) base
              else if (base.contains("fmt=")) base.replace(CAPTION_FMT_REGEX, "fmt=vtt")
              else if (base.contains("?")) "$base&fmt=vtt" else "$base?fmt=vtt"
            }
            .getOrNull()
        }
          ?: videoCaptionUrlCache[videoId]?.let { base ->
            if (base.contains("fmt=")) base.replace(CAPTION_FMT_REGEX, "fmt=vtt")
            else if (base.contains("?")) "$base&fmt=vtt" else "$base?fmt=vtt"
          }
          ?: return@withContext null

      runCatching {
          val req =
            okhttp3.Request.Builder()
              .url(subUrl)
              .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
              .build()
          httpClient.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
          }
        }
        .getOrNull()
    }

  private fun looksLikeMusic(title: String, channel: String): Boolean {
    val lowerTitle = title.lowercase()
    val lowerChannel = channel.lowercase()
    if (lowerChannel.endsWith("- topic") || lowerChannel.contains("vevo")) return true
    if (MUSIC_BLOCK_TERMS.any { lowerTitle.contains(it) }) return true
    return false
  }

  private fun parseChaptersFromDescription(
    description: String,
    totalDurationMs: Long,
  ): List<Triple<String, Long, Long>> {
    if (description.isBlank()) return emptyList()
    val regex = CHAPTER_LINE_REGEX
    val raw = mutableListOf<Pair<String, Long>>()
    for (match in regex.findAll(description)) {
      val ts = parseTimestampMs(match.groupValues[1]) ?: continue
      val label = match.groupValues[2].trim().trimEnd('-', '–', '|')
      if (label.isNotBlank() && label.length <= 120) {
        raw.add(label to ts)
      }
    }
    if (raw.size < 2) return emptyList()
    val deduped = raw.distinctBy { it.second }.sortedBy { it.second }
    return deduped.mapIndexed { idx, (label, startMs) ->
      val nextStart = deduped.getOrNull(idx + 1)?.second ?: totalDurationMs
      val durMs = (nextStart - startMs).coerceAtLeast(1000L)
      Triple(label, startMs, durMs)
    }
  }

  private fun parseTimestampMs(ts: String): Long? {
    val parts = ts.split(":").mapNotNull { it.toLongOrNull() }
    return when (parts.size) {
      3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
      2 -> (parts[0] * 60 + parts[1]) * 1000L
      else -> null
    }
  }

  private fun extractVideoId(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val trimmed = url.trim()
    YT_VIDEO_ID_BARE_REGEX.find(trimmed)?.let {
      return it.value
    }
    YT_VIDEO_ID_V_REGEX.find(trimmed)?.let {
      return it.groupValues[1]
    }
    YT_VIDEO_ID_SHORT_REGEX.find(trimmed)?.let {
      return it.groupValues[1]
    }
    YT_VIDEO_ID_PATH_REGEX.find(trimmed)?.let {
      return it.groupValues[1]
    }
    return null
  }

  private fun extractPlaylistId(url: String?): String? {
    if (url.isNullOrBlank()) return null
    return YT_PLAYLIST_ID_REGEX.find(url)?.groupValues?.get(1)
  }

  private fun extractChannelHandle(url: String?): String? = extractChannelHandleStatic(url)

  fun parseExternalTarget(rawInput: String): DiscourseSeries? {
    val text = rawInput.trim()
    if (text.isBlank()) return null
    extractPlaylistId(text)?.let { plId ->
      return DiscourseSeries(
        slug = "ytp:$plId",
        title = "Open Linked YouTube Playlist",
        language = "YouTube Playlist",
        episodeCount = 0,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_PLAYLIST,
      )
    }
    extractVideoId(text)?.let { vid ->
      return DiscourseSeries(
        slug = "ytv:$vid",
        title = "Open YouTube Audio / Video",
        language = "YouTube Audio",
        episodeCount = 1,
        imageUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
        sourceType = ContentSource.YOUTUBE_VIDEO,
      )
    }
    extractChannelHandle(text)?.let { handle ->
      return DiscourseSeries(
        slug = "ytch:$handle",
        title = "Open Channel $handle",
        language = "YouTube Channel",
        episodeCount = 0,
        imageUrl = getCachedChannelAvatar(handle),
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = handle,
        channelName = handle,
      )
    }
    if (text.startsWith("@") && text.length in 3..45 && !text.contains(" ")) {
      return DiscourseSeries(
        slug = "ytch:$text",
        title = "Open Channel $text",
        language = "YouTube Channel",
        episodeCount = 0,
        imageUrl = getCachedChannelAvatar(text),
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = text,
        channelName = text,
      )
    }
    val lowerText = text.lowercase()
    if (
      (lowerText.startsWith("https://") || lowerText.startsWith("http://")) &&
        (lowerText.endsWith(".xml") ||
          lowerText.endsWith(".rss") ||
          lowerText.contains("/rss") ||
          lowerText.contains("/feed") ||
          lowerText.contains("feeds.") ||
          lowerText.contains("librivox.org/rss"))
    ) {
      val rssSlug = PodcastRssParser.registerKnownFeedUrl(text)
      return DiscourseSeries(
        slug = rssSlug,
        title = "Open Podcast RSS Feed",
        language = "Podcast RSS",
        episodeCount = 0,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = text,
        channelName = text.substringAfter("://").substringBefore("/"),
      )
    }
    return null
  }

  private fun handleToChannelUrl(handle: String): String {
    return when {
      handle.startsWith("http") -> handle
      handle.startsWith("@") -> "https://www.youtube.com/$handle"
      handle.startsWith("c/") -> "https://www.youtube.com/$handle"
      else -> "https://www.youtube.com/channel/$handle"
    }
  }

  private fun formatShortDur(sec: Long): String {
    if (sec <= 0) return ""
    val h = sec / 3600
    val m = (sec % 3600) / 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
  }

  private fun cacheAboutFromStreamInfo(videoId: String, info: StreamInfo): EpisodeAboutMetadata {
    val cleanDesc = cleanHtmlText(info.description?.content ?: "")
    val uploader = info.uploaderName?.takeIf { it.isNotBlank() } ?: "Creator"
    val chHandle = extractChannelHandle(info.uploaderUrl)
    val streamAvatar = selectCompactThumbnailUrl(info.uploaderAvatars, 240)
    val uploadDate = formatUploadDate(info.uploadDate, info.textualUploadDate)
    val cachedCh = if (!chHandle.isNullOrBlank()) channelBioCache[chHandle] else null
    if (!streamAvatar.isNullOrBlank() && !chHandle.isNullOrBlank()) {
      channelAvatarCache[chHandle] = streamAvatar to System.currentTimeMillis()
      prefs?.setCachedChannelAvatar(chHandle, streamAvatar)
    }
    info.subtitles?.let { subs -> if (subs.isNotEmpty()) videoSubtitlesCache[videoId] = subs }
    val totalMs = info.duration.coerceAtLeast(0L) * 1000L
    val thumb = selectCompactThumbnailUrl(info.thumbnails, 720)
    val segs = info.streamSegments
    val parsedChaps =
      if (!segs.isNullOrEmpty() && segs.size >= 2) {
        segs.mapIndexed { idx, seg ->
          val startMs = seg.startTimeSeconds.coerceAtLeast(0) * 1000L
          val nextStart = segs.getOrNull(idx + 1)?.startTimeSeconds?.times(1000L) ?: totalMs
          DiscourseEpisode(
            slug = "ytc_ep:$videoId:${idx + 1}",
            seriesSlug = "ytv:$videoId",
            seriesTitle = info.name ?: uploader,
            title = seg.title?.takeIf { it.isNotBlank() } ?: "Chapter ${idx + 1}",
            index = idx + 1,
            durationText = formatMsText((nextStart - startMs).coerceAtLeast(1000L)),
            durationMs = totalMs,
            audioUrl = "ytv:$videoId",
            imageUrl = thumb,
            language = uploader,
            sourceType = ContentSource.YOUTUBE_VIDEO,
            startPositionMs = startMs,
          )
        }
      } else {
        parseChaptersFromDescription(cleanDesc, totalMs).mapIndexed { idx, (label, startMs, chapDur)
          ->
          DiscourseEpisode(
            slug = "ytc_ep:$videoId:${idx + 1}",
            seriesSlug = "ytv:$videoId",
            seriesTitle = info.name ?: uploader,
            title = label,
            index = idx + 1,
            durationText = formatMsText(chapDur),
            durationMs = totalMs,
            audioUrl = "ytv:$videoId",
            imageUrl = thumb,
            language = uploader,
            sourceType = ContentSource.YOUTUBE_VIDEO,
            startPositionMs = startMs,
          )
        }
      }
    if (parsedChaps.size >= 2) {
      videoChaptersCache[videoId] = parsedChaps
    }
    val sourceEval =
      com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
        title = info.name.orEmpty(),
        uploader = uploader,
        description = cleanDesc,
        tags = runCatching { info.tags.orEmpty() }.getOrDefault(emptyList()),
        youtubeCategory = runCatching { info.category.orEmpty() }.getOrDefault(""),
        durationMs = totalMs,
        chaptersCount = parsedChaps.size,
        isTrustedTier0 = isCuratedHandle(chHandle),
      )
    val relatedEdges =
      if (
        sourceEval.isClean && (totalMs == 0L || totalMs >= 720_000L || isCuratedHandle(chHandle))
      ) {
        filterRelatedSpokenInfoItems(videoId, info.relatedItems.orEmpty())
      } else {
        emptyList()
      }
    if (relatedEdges.isNotEmpty()) {
      relatedGraphCache[videoId] = relatedEdges to System.currentTimeMillis()
      dao?.let { safeDao ->
        graphIoScope.launch { runCatching { safeDao.upsertRelatedEdges(relatedEdges) } }
      }
    }
    val meta =
      buildEnrichedAboutAndPersist(
        videoId = videoId,
        info = info,
        cleanDesc = cleanDesc,
        uploader = uploader,
        chHandle = chHandle,
        streamAvatar = streamAvatar,
        uploadDate = uploadDate,
        cachedCh = cachedCh,
        thumb = thumb,
        totalMs = totalMs,
        parsedChaps = parsedChaps,
      )
    videoAboutCache[videoId] = meta
    return meta
  }

  private fun buildEnrichedAboutAndPersist(
    videoId: String,
    info: StreamInfo,
    cleanDesc: String,
    uploader: String,
    chHandle: String?,
    streamAvatar: String?,
    uploadDate: String,
    cachedCh: Pair<String, String?>?,
    thumb: String?,
    totalMs: Long,
    parsedChaps: List<DiscourseEpisode>,
  ): EpisodeAboutMetadata {
    val rawTitle = info.name.orEmpty()
    val ytCategory = runCatching { info.category.orEmpty() }.getOrDefault("")
    val ytTags =
      runCatching { info.tags.orEmpty() }
        .getOrDefault(emptyList())
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .take(28)
    val views = info.viewCount.coerceAtLeast(0L)
    val likes = info.likeCount.coerceAtLeast(0L)
    val likeRatio =
      if (likes > 0L && views > 0L) (likes.toFloat() / views.toFloat()).coerceIn(0f, 0.25f) else 0f
    val subs = runCatching { info.uploaderSubscriberCount }.getOrDefault(-1L)
    val chapterLabels = parsedChaps.map { it.title }
    val classification =
      OshoGenreClassifier.classify(
        title = rawTitle,
        tags = ytTags,
        youtubeCategory = ytCategory,
        description = cleanDesc,
        chapters = chapterLabels,
        creatorName = uploader,
        creatorBio = cachedCh?.first.orEmpty(),
        seriesTitle = uploader,
        durationMs = totalMs,
      )
    val epSlug = "ytv:$videoId"
    val seriesSlug = chHandle?.let { "ytch:$it" } ?: epSlug
    val now = System.currentTimeMillis()
    dao?.let { safeDao ->
      graphIoScope.launch {
        runCatching {
          val craftScore =
            (0.40f +
                (likeRatio * 8f).coerceAtMost(0.40f) +
                if (chapterLabels.size >= 3) 0.15f else 0f)
              .coerceIn(0f, 1f)
          safeDao.upsertEpisodes(
            listOf(
              EpisodeCacheEntity(
                slug = epSlug,
                seriesSlug = seriesSlug,
                seriesTitle = uploader,
                title = rawTitle.ifBlank { uploader },
                episodeIndex = 1,
                durationText = formatMsText(totalMs),
                durationMs = totalMs,
                audioUrl = epSlug,
                imageUrl = thumb,
                description = cleanDesc.take(600),
                language = detectSpokenLanguageHint("$rawTitle $uploader"),
                cachedAt = now,
                qualityScore = craftScore,
                primaryGenreId = classification.primaryL2Id,
                subGenresCsv = classification.orderedSubGenres.joinToString(","),
                tagsCsv = ytTags.joinToString(","),
                youtubeCategory = ytCategory,
                likeRatio = likeRatio,
                spokenFormat = classification.spokenFormat.label,
              )
            )
          )
          if (!chHandle.isNullOrBlank()) {
            val existingCh =
              runCatching { safeDao.getDiscoveredChannelByHandle(chHandle) }.getOrNull()
            val trackEval =
              com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                title = rawTitle,
                uploader = uploader,
                description = cleanDesc,
                tags = ytTags,
                youtubeCategory = ytCategory,
                durationMs = totalMs,
                chaptersCount = parsedChaps.size,
                isTrustedTier0 = isCuratedHandle(chHandle),
              )
            val trackSlop =
              when {
                isCuratedHandle(chHandle) -> 0f
                !trackEval.isClean -> 0.85f
                trackEval.spokenQualityScore >= 0.72f &&
                  !OshoGenreTaxonomy.isOffTopicYouTubeCategory(ytCategory, rawTitle) -> 0.12f
                else -> 0.40f // Needs multi-sample RSS audit before Hero promotion
              }
            val blendedSlop =
              if (existingCh != null && !isCuratedHandle(chHandle)) {
                maxOf(
                  existingCh.slopScore * 0.65f + trackSlop * 0.35f,
                  if (!trackEval.isClean) 0.72f else 0f,
                )
              } else trackSlop
            safeDao.upsertDiscoveredChannels(
              listOf(
                DiscoveredChannelEntity(
                  channelHandle = chHandle,
                  channelName = uploader,
                  avatarUrl = cachedCh?.second ?: streamAvatar,
                  subscriberCount =
                    if (subs > 0L) subs else (existingCh?.subscriberCount ?: 30_000L),
                  medianDurationMs = totalMs.coerceAtLeast(600_000L),
                  slopScore = blendedSlop,
                  language = detectSpokenLanguageHint("$rawTitle $uploader"),
                  themeTagsCsv =
                    (ytTags.take(6) + classification.orderedSubGenres).distinct().joinToString(","),
                  lastCheckedAt = now,
                  primaryGenreId = classification.primaryL2Id,
                  subGenresCsv = classification.orderedSubGenres.joinToString(","),
                  avgLikeRatio = likeRatio,
                )
              )
            )
          }
          if (classification.extractedEntities.isNotEmpty()) {
            safeDao.upsertEntityEdges(
              classification.extractedEntities.map { ent ->
                EntityEdgeEntity(
                  edgeKey = "${epSlug}::${ent.key}",
                  itemKey = epSlug,
                  entityKey = ent.key,
                  entityLabel = ent.label,
                  entityType = ent.entityType,
                  confidence = ent.confidence,
                  updatedAt = now,
                )
              }
            )
          }
          // Optional caption sampling when tags are sparse (lightweight SRT/VTT head read)
          if (ytTags.size <= 2 && info.subtitles.orEmpty().isNotEmpty()) {
            sampleSubtitleKeywordsAndUpgrade(
              videoId,
              epSlug,
              info,
              safeDao,
              classification.primaryL2Id,
            )
          }
        }
      }
    }
    return EpisodeAboutMetadata(
      description = cleanDesc,
      uploadDate = uploadDate,
      channelName = uploader,
      channelId = chHandle,
      channelAvatarUrl = cachedCh?.second ?: streamAvatar,
      channelBio = cachedCh?.first ?: "",
      youtubeCategory = ytCategory,
      tags = ytTags,
      primaryGenreId = classification.primaryL2Id,
      subGenres = classification.orderedSubGenres,
      likeRatio = likeRatio,
      viewCount = views,
      subscriberCount = subs,
      spokenFormat = classification.spokenFormat.label,
      extractedEntities = classification.extractedEntities.map { it.label },
    )
  }

  private suspend fun sampleSubtitleKeywordsAndUpgrade(
    videoId: String,
    epSlug: String,
    info: StreamInfo,
    safeDao: OshoDao,
    fallbackGenreId: String,
  ) {
    val sub =
      info.subtitles.orEmpty().firstOrNull { !it.isAutoGenerated }
        ?: info.subtitles.orEmpty().firstOrNull()
        ?: return
    val rawUrl = sub.content ?: return
    runCatching {
      val urlWithFmt = if (rawUrl.contains("fmt=")) rawUrl else "$rawUrl&fmt=vtt"
      val req = okhttp3.Request.Builder().url(urlWithFmt).build()
      val bodyText =
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
        }
      if (bodyText.isBlank()) return
      val spokenSample =
        bodyText
          .lineSequence()
          .filter { line ->
            val t = line.trim()
            t.isNotBlank() &&
              !t.startsWith("WEBVTT") &&
              !t.contains("-->") &&
              !t.all { ch -> ch.isDigit() }
          }
          .take(55)
          .joinToString(" ")
          .replace(HTML_TAG_REGEX, " ")
          .take(1800)
      if (spokenSample.length < 120) return
      val reClass =
        OshoGenreClassifier.classify(
          title = info.name.orEmpty(),
          youtubeCategory = runCatching { info.category.orEmpty() }.getOrDefault(""),
          description = cleanHtmlText(info.description?.content ?: ""),
          transcriptSample = spokenSample,
          creatorName = info.uploaderName.orEmpty(),
          durationMs = info.duration.coerceAtLeast(0L) * 1000L,
        )
      val existing = safeDao.getEpisodeCacheBySlug(epSlug)
      if (existing != null && reClass.primaryL2Id != fallbackGenreId) {
        safeDao.upsertEpisodes(
          listOf(
            existing.copy(
              primaryGenreId = reClass.primaryL2Id,
              subGenresCsv = reClass.orderedSubGenres.joinToString(","),
            )
          )
        )
      }
      if (reClass.extractedEntities.isNotEmpty()) {
        safeDao.upsertEntityEdges(
          reClass.extractedEntities.map { ent ->
            EntityEdgeEntity(
              edgeKey = "${epSlug}::${ent.key}",
              itemKey = epSlug,
              entityKey = ent.key,
              entityLabel = ent.label,
              entityType = ent.entityType,
              confidence = ent.confidence * 0.9f,
            )
          }
        )
      }
    }
  }

  suspend fun fetchGenreDiscoveryBatch(
    genre: SpokenGenreL2,
    languageFilter: String = "all",
    limitPerGenre: Int = 10,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val query =
        when (languageFilter.lowercase()) {
          "hindi" -> genre.searchSeedHi
          "english" -> genre.searchSeedEn
          else ->
            if (System.currentTimeMillis() % 2L == 0L) genre.searchSeedEn else genre.searchSeedHi
        }
      val out = mutableListOf<DiscourseEpisode>()
      val channelsOut = mutableListOf<DiscoveredChannelEntity>()
      val entityOut = mutableListOf<EntityEdgeEntity>()
      val showsOut = mutableListOf<DiscoveredShowEntity>()
      val now = System.currentTimeMillis()
      networkGate.withPermit {
        runCatching {
          ensureInit()
          val yt = ServiceList.YouTube
          val qh = yt.searchQHFactory.fromQuery(query, listOf("videos"), "")
          val info = SearchInfo.getInfo(yt, qh)
          discoverySearchCursors["genre:${genre.id}"] = info.nextPage
          runCatching {
            val plQh = yt.searchQHFactory.fromQuery(query, listOf("playlists"), "")
            val plInfo = SearchInfo.getInfo(yt, plQh)
            plInfo.relatedItems.filterIsInstance<PlaylistInfoItem>().take(8).forEach { pl ->
              val plId = extractPlaylistId(pl.url) ?: return@forEach
              val plHandle = extractChannelHandle(pl.uploaderUrl)
              val plSeries =
                DiscourseSeries(
                  slug = "ytp:$plId",
                  title = pl.name.orEmpty(),
                  language = "series",
                  episodeCount = pl.streamCount.toInt().coerceAtLeast(1),
                  imageUrl = selectCompactThumbnailUrl(pl.thumbnails, 480),
                  sourceType = ContentSource.YOUTUBE_PLAYLIST,
                  channelId = plHandle,
                  channelName = pl.uploaderName.orEmpty(),
                )
              if (
                com.oshostream.app.data.local.SpokenContentPurityGate.isStrictSpokenShowPlaylist(
                  plSeries
                )
              ) {
                showsOut.add(
                  DiscoveredShowEntity(
                    playlistSlug = plSeries.slug,
                    parentChannelSlug = plHandle?.let { "ytch:$it" } ?: plSeries.slug,
                    parentChannelName = plSeries.channelName.orEmpty(),
                    title = plSeries.title,
                    language =
                      detectSpokenLanguageHint(
                        "${plSeries.title} ${plSeries.channelName.orEmpty()}"
                      ),
                    episodeCount = plSeries.episodeCount,
                    imageUrl = plSeries.imageUrl,
                    topicTagsCsv = "${genre.id},${genre.title}",
                    affinityScore = 0.56f,
                    lastUpdatedAtMs = now,
                  )
                )
              }
            }
          }
          info.relatedItems
            .filterIsInstance<StreamInfoItem>()
            .filter { item ->
              !item.isShortFormContent &&
                item.duration >= MIN_PODCAST_DISCOVERY_SECONDS &&
                !isSlopOrClickbait(item.name.orEmpty(), item.uploaderName.orEmpty(), item.duration)
            }
            .take(limitPerGenre)
            .forEachIndexed { idx, item ->
              val vid = extractVideoId(item.url) ?: return@forEachIndexed
              val durMs = item.duration.coerceAtLeast(0L) * 1000L
              val chHandle = extractChannelHandle(item.uploaderUrl)
              val chName = item.uploaderName?.takeIf { it.isNotBlank() } ?: "Spoken Talk"
              val thumb =
                selectCompactThumbnailUrl(item.thumbnails, 480)
                  ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
              val avatar = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
              if (!avatar.isNullOrBlank() && !chHandle.isNullOrBlank()) {
                channelAvatarCache[chHandle] = avatar to now
                prefs?.setCachedChannelAvatar(chHandle, avatar)
              }
              val cls =
                OshoGenreClassifier.classify(
                  title = item.name.orEmpty(),
                  description = item.shortDescription.orEmpty(),
                  creatorName = chName,
                  durationMs = durMs,
                )
              if (cls.primaryL2Id == "unclassified_low_confidence" && cls.genreConfidence < 0.40f) {
                return@forEachIndexed
              }
              val ep =
                DiscourseEpisode(
                  slug = "ytv:$vid",
                  seriesSlug = chHandle?.let { "ytch:$it" } ?: "ytv:$vid",
                  seriesTitle = chName,
                  title = item.name ?: "Talk ${idx + 1}",
                  index = idx + 1,
                  durationText = formatMsText(durMs),
                  durationMs = durMs,
                  audioUrl = "ytv:$vid",
                  imageUrl = thumb,
                  description = item.shortDescription.orEmpty(),
                  language = detectSpokenLanguageHint("${item.name} $chName"),
                  sourceType = ContentSource.YOUTUBE_CHANNEL,
                  publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate),
                  channelAvatarUrl = avatar,
                  creatorHandle = chHandle.orEmpty(),
                  primaryGenreId = cls.primaryL2Id.ifBlank { genre.id },
                  subGenres = (listOf(genre.id) + cls.orderedSubGenres).distinct().take(4),
                  spokenFormat = cls.spokenFormat.label,
                )
              out.add(ep)
              val vidEval =
                com.oshostream.app.data.local.SpokenContentPurityGate.auditChannelSamples(
                  listOf(ep.title to durMs),
                  chName,
                  isTrustedTier0 = isCuratedHandle(chHandle),
                )
              if (!chHandle.isNullOrBlank()) {
                channelsOut.add(
                  DiscoveredChannelEntity(
                    channelHandle = chHandle,
                    channelName = chName,
                    avatarUrl = avatar,
                    subscriberCount = 30_000L,
                    medianDurationMs = durMs,
                    slopScore = vidEval.slopScore,
                    language = ep.language,
                    themeTagsCsv =
                      (listOf(genre.id) + cls.orderedSubGenres).distinct().joinToString(","),
                    lastCheckedAt = now,
                    primaryGenreId = genre.id,
                    subGenresCsv = cls.orderedSubGenres.joinToString(","),
                  )
                )
              }
              cls.extractedEntities.forEach { ent ->
                entityOut.add(
                  EntityEdgeEntity(
                    edgeKey = "${ep.slug}::${ent.key}",
                    itemKey = ep.slug,
                    entityKey = ent.key,
                    entityLabel = ent.label,
                    entityType = ent.entityType,
                    confidence = ent.confidence,
                    updatedAt = now,
                  )
                )
              }
            }
        }
      }
      dao?.let { safeDao ->
        runCatching {
          if (channelsOut.isNotEmpty())
            safeDao.upsertDiscoveredChannels(channelsOut.distinctBy { it.channelHandle })
          if (showsOut.isNotEmpty())
            safeDao.upsertDiscoveredShows(showsOut.distinctBy { it.playlistSlug })
          if (entityOut.isNotEmpty()) safeDao.upsertEntityEdges(entityOut.distinctBy { it.edgeKey })
          if (out.isNotEmpty()) {
            safeDao.upsertEpisodes(
              out.map { ep ->
                EpisodeCacheEntity(
                  slug = ep.slug,
                  seriesSlug = ep.seriesSlug,
                  seriesTitle = ep.seriesTitle,
                  title = ep.title,
                  episodeIndex = ep.index,
                  durationText = ep.durationText,
                  durationMs = ep.durationMs,
                  audioUrl = ep.audioUrl,
                  imageUrl = ep.imageUrl,
                  description = ep.description.take(400),
                  language = ep.language,
                  cachedAt = now,
                  primaryGenreId = ep.primaryGenreId,
                  subGenresCsv = ep.subGenres.joinToString(","),
                  spokenFormat = ep.spokenFormat,
                )
              }
            )
          }
        }
      }
      out
    }

  /**
   * Audits a candidate show playlist (`ytp:...`) via NewPipe `PlaylistInfo` to measure: median
   * episode duration (depth/retention proxy), average viewership, and creator consistency. Rejects
   * short clip dumps, mixed fan compilations, and daily news clutter.
   */
  private suspend fun auditAndScoreShowPlaylist(
    candidate: DiscourseSeries,
    isOfficialChannelTab: Boolean,
    extraTags: List<String> = emptyList(),
  ): DiscoveredShowEntity? =
    withContext(Dispatchers.IO) {
      val plId = candidate.slug.removePrefix("ytp:")
      if (plId.isBlank()) return@withContext null
      val info =
        runCatching {
            networkGate.withPermit {
              ensureInit()
              PlaylistInfo.getInfo(
                ServiceList.YouTube,
                "https://www.youtube.com/playlist?list=$plId",
              )
            }
          }
          .getOrNull() ?: return@withContext null

      val items =
        info.relatedItems.filterIsInstance<StreamInfoItem>().filter { !it.isShortFormContent }
      if (items.size < 3) return@withContext null

      val durations = items.mapNotNull { it.duration.takeIf { d -> d > 0L }?.times(1000L) }.sorted()
      val medianDurMs = if (durations.isNotEmpty()) durations[durations.size / 2] else 0L
      if (medianDurMs in 1L until 480_000L) return@withContext null

      val positiveViews = items.mapNotNull { it.viewCount.takeIf { v -> v > 0L } }
      val avgViews = if (positiveViews.isNotEmpty()) positiveViews.average().toLong() else 0L

      val uploaderCounts =
        items
          .mapNotNull { it.uploaderName?.trim()?.takeIf { n -> n.isNotBlank() } }
          .groupingBy { it.lowercase() }
          .eachCount()
      val topUploaderEntry = uploaderCounts.maxByOrNull { it.value }
      val totalUploaders = uploaderCounts.values.sum().coerceAtLeast(1)
      val creatorConsistency = (topUploaderEntry?.value ?: 0).toFloat() / totalUploaders.toFloat()

      val canonicalCreatorName =
        candidate.channelName?.takeIf { it.isNotBlank() && !it.equals("Series", true) }
          ?: info.uploaderName?.takeIf { it.isNotBlank() }
          ?: items.firstOrNull { !it.uploaderName.isNullOrBlank() }?.uploaderName
          ?: "Audio Series"
      val topEpUploaderHandle = items.firstNotNullOfOrNull { extractChannelHandle(it.uploaderUrl) }
      val resolvedHandle =
        candidate.channelId?.takeIf { it.isNotBlank() }
          ?: extractChannelHandle(info.uploaderUrl)
          ?: topEpUploaderHandle

      val safeTitle = candidate.title.ifBlank { info.name.orEmpty() }
      val epCount =
        maxOf(candidate.episodeCount, info.streamCount.toInt().coerceAtLeast(items.size))
      val qualityScore =
        com.oshostream.app.data.local.SpokenContentPurityGate.scorePlaylistShowQuality(
          title = safeTitle,
          channelName = canonicalCreatorName,
          episodeCount = epCount,
          medianDurationMs = medianDurMs,
          avgViewCount = avgViews,
          creatorConsistency = creatorConsistency,
          isOfficialChannelTab = isOfficialChannelTab,
        )
      if (qualityScore <= 0f) return@withContext null

      val validThumbCandidates =
        listOfNotNull(
          selectCompactThumbnailUrl(info.thumbnails, 480)?.takeIf {
            !it.contains("no_thumbnail", true)
          },
          candidate.imageUrl?.takeIf { it.isNotBlank() && !it.contains("no_thumbnail", true) },
          items.firstNotNullOfOrNull {
            selectCompactThumbnailUrl(it.thumbnails, 480)?.takeIf { u ->
              !u.contains("no_thumbnail", true)
            }
          },
          items.firstNotNullOfOrNull { ep ->
            extractVideoId(ep.url)?.let { vid -> "https://i.ytimg.com/vi/$vid/mqdefault.jpg" }
          },
        )
      val thumb = validThumbCandidates.firstOrNull()
      val sampleTitles = items.take(6).joinToString(" ") { it.name.orEmpty() }
      val langHint = detectSpokenLanguageHint("$safeTitle $canonicalCreatorName $sampleTitles")
      val mergedTags = (extraTags + candidate.subGenres).distinct().joinToString(",")
      DiscoveredShowEntity(
        playlistSlug = "ytp:$plId",
        parentChannelSlug = resolvedHandle?.let { "ytch:$it" } ?: "ytp:$plId",
        parentChannelName = canonicalCreatorName,
        title = safeTitle,
        language = langHint,
        episodeCount = epCount,
        imageUrl = thumb,
        topicTagsCsv = mergedTags,
        affinityScore = qualityScore,
        lastUpdatedAtMs = System.currentTimeMillis(),
      )
    }

  /**
   * Automatically discovers, audits (for duration depth, viewership & creator consistency), and
   * curates multi-episode spoken shows from:
   * 1) Official channel `Playlists`/`Podcasts` tabs (never fan compilations)
   * 2) Dynamic spoken-series searches aligned with user topics & language
   */
  suspend fun discoverCuratedSpokenShows(
    targetChannelHandles: List<String>,
    topicQueries: List<String>,
    languageFilter: String = "all",
    forceRefresh: Boolean = false,
  ): List<DiscoveredShowEntity> =
    withContext(Dispatchers.IO) {
      val cacheKey = "curated_shows:${languageFilter.lowercase()}"
      if (!forceRefresh) {
        diskCache?.getIfFresh<List<DiscoveredShowEntity>>(cacheKey, 6L * 60 * 60_000L)?.let { hit ->
          if (hit.isNotEmpty()) return@withContext hit
        }
      }
      val candidates = mutableListOf<Triple<DiscourseSeries, Boolean, List<String>>>()
      val diverseHandles =
        targetChannelHandles
          .map { it.trim().removePrefix("ytch:") }
          .filter { it.isNotBlank() && !it.startsWith("rss:") }
          .distinctBy { it.lowercase() }
          .take(8)

      // Phase A: Official channel Playlists tabs -> captures signature shows like Alif Laila,
      // Mimansa, Kitabwala, etc.
      coroutineScope {
          diverseHandles
            .map { rawHandle ->
              async {
                runCatching {
                    val url = handleToChannelUrl(rawHandle)
                    val chInfo =
                      networkGate.withPermit {
                        ensureInit()
                        ChannelInfo.getInfo(ServiceList.YouTube, url)
                      }
                    val chName = chInfo.name?.takeIf { it.isNotBlank() } ?: rawHandle
                    val plTabs =
                      chInfo.tabs
                        .filter { t ->
                          t.contentFilters.contains(ChannelTabs.PLAYLISTS) ||
                            t.contentFilters.contains(ChannelTabs.PODCASTS)
                        }
                        .take(2)
                    val found = mutableListOf<Triple<DiscourseSeries, Boolean, List<String>>>()
                    for (tab in plTabs) {
                      val tabInfo =
                        runCatching {
                            networkGate.withPermit {
                              ChannelTabInfo.getInfo(ServiceList.YouTube, tab)
                            }
                          }
                          .getOrNull() ?: continue
                      tabInfo.relatedItems.filterIsInstance<PlaylistInfoItem>().take(10).forEach {
                        pl ->
                        val plId = extractPlaylistId(pl.url) ?: return@forEach
                        val streamCnt = pl.streamCount.toInt().coerceAtLeast(1)
                        val series =
                          DiscourseSeries(
                            slug = "ytp:$plId",
                            title = pl.name.orEmpty(),
                            language = detectSpokenLanguageHint("${pl.name.orEmpty()} $chName"),
                            episodeCount = streamCnt,
                            imageUrl = selectCompactThumbnailUrl(pl.thumbnails, 480),
                            sourceType = ContentSource.YOUTUBE_PLAYLIST,
                            channelId = rawHandle,
                            channelName = chName,
                          )
                        if (
                          com.oshostream.app.data.local.SpokenContentPurityGate
                            .isStrictSpokenShowPlaylist(series)
                        ) {
                          found.add(Triple(series, true, listOf("curated_channel")))
                        }
                      }
                    }
                    found
                  }
                  .getOrDefault(emptyList())
              }
            }
            .awaitAll()
            .flatten()
        }
        .let { candidates.addAll(it) }

      // Phase B: Dynamic multi-episode series discovery across topics (not hardcoded channels)
      val effectiveQueries = topicQueries.distinct().take(4)
      coroutineScope {
          effectiveQueries
            .map { q ->
              async {
                runCatching {
                    val yt = ServiceList.YouTube
                    val info =
                      networkGate.withPermit {
                        ensureInit()
                        val qh = yt.searchQHFactory.fromQuery(q, listOf("playlists"), "")
                        SearchInfo.getInfo(yt, qh)
                      }
                    info.relatedItems.filterIsInstance<PlaylistInfoItem>().take(6).mapNotNull { pl
                      ->
                      val plId = extractPlaylistId(pl.url) ?: return@mapNotNull null
                      val streamCnt = pl.streamCount.toInt().coerceAtLeast(1)
                      val chHandle = extractChannelHandle(pl.uploaderUrl)
                      val uploader = pl.uploaderName.orEmpty()
                      val series =
                        DiscourseSeries(
                          slug = "ytp:$plId",
                          title = pl.name.orEmpty(),
                          language = detectSpokenLanguageHint("${pl.name.orEmpty()} $uploader"),
                          episodeCount = streamCnt,
                          imageUrl = selectCompactThumbnailUrl(pl.thumbnails, 480),
                          sourceType = ContentSource.YOUTUBE_PLAYLIST,
                          channelId = chHandle,
                          channelName = uploader,
                        )
                      if (
                        com.oshostream.app.data.local.SpokenContentPurityGate
                          .isStrictSpokenShowPlaylist(series)
                      ) {
                        Triple(series, false, listOf(q))
                      } else null
                    }
                  }
                  .getOrDefault(emptyList())
              }
            }
            .awaitAll()
            .flatten()
        }
        .let { candidates.addAll(it) }

      // Prioritize candidates across distinct channels for sample retention & viewership audit
      val shortlisted = mutableListOf<Triple<DiscourseSeries, Boolean, List<String>>>()
      val seenSlugs = HashSet<String>()
      val perChannelCount = HashMap<String, Int>()
      candidates
        .sortedByDescending { (s, isOfficial, _) ->
          (if (isOfficial) 1000 else 0) + s.episodeCount.coerceIn(0, 80)
        }
        .forEach { entry ->
          val (s, _, _) = entry
          if (!seenSlugs.add(s.slug)) return@forEach
          val chKey = (s.channelId ?: s.channelName ?: s.slug).lowercase()
          val used = perChannelCount[chKey] ?: 0
          if (used >= 2) return@forEach
          perChannelCount[chKey] = used + 1
          shortlisted.add(entry)
        }

      val audited =
        coroutineScope {
            shortlisted
              .take(18)
              .map { (series, isOfficial, tags) ->
                async {
                  auditAndScoreShowPlaylist(
                    series,
                    isOfficialChannelTab = isOfficial,
                    extraTags = tags,
                  )
                }
              }
              .awaitAll()
              .filterNotNull()
          }
          .sortedByDescending { it.affinityScore }

      if (audited.isNotEmpty()) {
        dao?.let { safeDao -> runCatching { safeDao.upsertDiscoveredShows(audited) } }
        diskCache?.put(cacheKey, audited)
      }
      audited
    }

  /**
   * Resolves real 16:9 playlist thumbnails (from PlaylistInfo or first valid item `mqdefault.jpg`)
   * for any stored `DiscoveredShowEntity` rows whose artwork was missing or `no_thumbnail`.
   */
  suspend fun backfillMissingShowArtwork(
    shows: List<DiscoveredShowEntity>
  ): List<DiscoveredShowEntity> =
    withContext(Dispatchers.IO) {
      val missing =
        shows
          .filter {
            it.imageUrl.isNullOrBlank() || it.imageUrl.contains("no_thumbnail", ignoreCase = true)
          }
          .take(12)
      if (missing.isEmpty()) return@withContext emptyList()
      val updated = coroutineScope {
        missing
          .map { show ->
            async {
              val plId = show.playlistSlug.removePrefix("ytp:")
              if (plId.isBlank()) return@async null
              val info =
                runCatching {
                    networkGate.withPermit {
                      ensureInit()
                      PlaylistInfo.getInfo(
                        ServiceList.YouTube,
                        "https://www.youtube.com/playlist?list=$plId",
                      )
                    }
                  }
                  .getOrNull() ?: return@async null
              val items =
                info.relatedItems.filterIsInstance<StreamInfoItem>().filter {
                  !it.isShortFormContent
                }
              val resolved =
                selectCompactThumbnailUrl(info.thumbnails, 480)?.takeIf {
                  !it.contains("no_thumbnail", ignoreCase = true)
                }
                  ?: items.firstNotNullOfOrNull { ep ->
                    selectCompactThumbnailUrl(ep.thumbnails, 480)?.takeIf {
                      !it.contains("no_thumbnail", ignoreCase = true)
                    }
                      ?: extractVideoId(ep.url)?.let { vid ->
                        "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                      }
                  }
              if (!resolved.isNullOrBlank()) show.copy(imageUrl = resolved) else null
            }
          }
          .awaitAll()
          .filterNotNull()
      }
      if (updated.isNotEmpty()) {
        dao?.let { safeDao -> runCatching { safeDao.upsertDiscoveredShows(updated) } }
      }
      updated
    }

  suspend fun fetchVideoAboutMetadata(videoIdOrSlug: String): EpisodeAboutMetadata =
    withContext(Dispatchers.IO) {
      val videoId =
        extractVideoId(videoIdOrSlug)
          ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
      videoAboutCache[videoId]?.let { existing ->
        if (existing.channelBio.isNotBlank() || existing.channelId.isNullOrBlank()) {
          return@withContext existing
        }
      }
      diskCache
        ?.getIfFresh<EpisodeAboutMetadata>("about:$videoId", ABOUT_DISK_TTL_MS)
        ?.takeIf { it.channelBio.isNotBlank() || it.channelId.isNullOrBlank() }
        ?.let { diskHit ->
          videoAboutCache[videoId] = diskHit
          return@withContext diskHit
        }

      val existingMeta = videoAboutCache[videoId]
      val baseMeta =
        existingMeta
          ?: run {
            val streamInfo = fetchStreamInfoSingleFlight(videoId, preserveExistingStreams = true)
            videoAboutCache[videoId] ?: cacheAboutFromStreamInfo(videoId, streamInfo)
          }

      val chHandle = baseMeta.channelId
      var chBio = baseMeta.channelBio
      var chAvatar = baseMeta.channelAvatarUrl
      if (!chHandle.isNullOrBlank() && chBio.isBlank()) {
        val cachedCh = channelBioCache[chHandle]
        if (cachedCh != null) {
          chBio = cachedCh.first
          if (chAvatar.isNullOrBlank()) chAvatar = cachedCh.second
        } else {
          runCatching {
            ensureInit()
            val chInfo = ChannelInfo.getInfo(ServiceList.YouTube, handleToChannelUrl(chHandle))
            val bio = cleanHtmlText(chInfo.description ?: "")
            val av = selectCompactThumbnailUrl(chInfo.avatars, 240) ?: chAvatar
            channelBioCache[chHandle] = bio to av
            chBio = bio
            chAvatar = av
          }
        }
      }

      val result = baseMeta.copy(channelAvatarUrl = chAvatar, channelBio = chBio)
      videoAboutCache[videoId] = result
      diskCache?.put("about:$videoId", result)
      result
    }

  fun peekCachedChannelHandle(videoIdOrSlug: String): String? {
    val videoId =
      extractVideoId(videoIdOrSlug)
        ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
    return videoAboutCache[videoId]?.channelId?.takeIf { it.isNotBlank() }
  }

  suspend fun resolveChannelSlugForVideo(videoIdOrSlug: String): String? {
    val meta = runCatching { fetchVideoAboutMetadata(videoIdOrSlug) }.getOrNull() ?: return null
    return meta.channelId?.takeIf { it.isNotBlank() }?.let { "ytch:$it" }
  }

  private fun cleanHtmlText(raw: String): String {
    if (raw.isBlank()) return ""
    return runCatching {
        android.text.Html.fromHtml(raw, android.text.Html.FROM_HTML_MODE_COMPACT)
          .toString()
          .replace(TRIPLE_NEWLINE_REGEX, "\n\n")
          .trim()
      }
      .getOrDefault(raw.replace(HTML_TAG_REGEX, " ").replace(WHITESPACE_REGEX, " ").trim())
  }

  private val shortDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

  private val displayDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

  private fun formatUploadDate(uploadDate: DateWrapper?, textualDate: String?): String =
    estimateUploadDate(uploadDate, textualDate)?.let { date ->
      val fmt =
        if (date.year == java.time.LocalDate.now().year) shortDateFormatter
        else displayDateFormatter
      date.format(fmt)
    } ?: ""

  private fun estimateUploadDate(uploadDate: DateWrapper?, textualDate: String?): LocalDate? {
    uploadDate?.offsetDateTime()?.let {
      return it.toLocalDate()
    }
    val raw = textualDate?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val isoPrefix = raw.take(10)
    if (ISO_DATE_REGEX.matches(isoPrefix)) {
      runCatching {
        return LocalDate.parse(isoPrefix)
      }
    }
    val cleaned =
      raw
        .removePrefix("Streamed live on ")
        .removePrefix("Premiered ")
        .removePrefix("Streamed ")
        .trim()
    for (fmt in UPLOAD_DATE_FORMATTERS) {
      runCatching {
        return LocalDate.parse(cleaned, fmt)
      }
    }
    val lower = cleaned.lowercase(Locale.ENGLISH)
    val today = LocalDate.now()
    if (
      lower.contains("today") ||
        lower.contains("just now") ||
        lower.contains("second") ||
        lower.contains("minute") ||
        lower.contains("hour")
    ) {
      return today
    }
    if (lower.contains("yesterday")) {
      return today.minusDays(1)
    }
    val match = RELATIVE_AGE_REGEX.find(lower)
    if (match != null) {
      val amount = match.groupValues[1].toLongOrNull() ?: 0L
      return when (match.groupValues[2]) {
        "day" -> today.minusDays(amount)
        "week" -> today.minusWeeks(amount)
        "month" -> today.minusMonths(amount)
        "year" -> today.minusYears(amount)
        else -> today
      }
    }
    return null
  }

  /**
   * Multi-sample Channel Health Auditor (Pillar 2): fetches latest 5-8 uploads via fast Atom RSS
   * and scores all samples through SpokenContentPurityGate before permitting non-curated channels
   * into Home.
   */
  suspend fun auditChannelHealth(
    channelHandleOrId: String,
    uploaderName: String = "",
    subsHint: Long = -1L,
  ): com.oshostream.app.data.local.ChannelAuditResult =
    withContext(Dispatchers.IO) {
      val cleanHandle = channelHandleOrId.trim().removePrefix("ytch:")
      if (isCuratedHandle(cleanHandle)) {
        return@withContext com.oshostream.app.data.local.ChannelAuditResult(
          slopScore = 0f,
          cleanRatio = 1f,
          avgQualityScore = 0.92f,
          medianDurationMs = 2_400_000L,
          sampleCount = 8,
          trustTier = com.oshostream.app.data.local.SpokenContentPurityGate.TRUST_TIER_SANCTUM,
        )
      }
      val samples =
        runCatching {
            fetchChannelFeedViaRss(listOf(cleanHandle), perChannel = 8).map {
              it.title to it.durationMs
            }
          }
          .getOrDefault(emptyList())
      val audit =
        com.oshostream.app.data.local.SpokenContentPurityGate.auditChannelSamples(
          samples = samples,
          uploaderName = uploaderName,
          isTrustedTier0 = false,
        )
      runCatching {
        dao?.upsertDiscoveredChannel(
          DiscoveredChannelEntity(
            channelHandle = cleanHandle,
            channelName = uploaderName.ifBlank { cleanHandle },
            avatarUrl = getCachedChannelAvatar(cleanHandle),
            subscriberCount = if (subsHint > 0L) subsHint else 30_000L,
            medianDurationMs =
              audit.medianDurationMs.coerceAtLeast(if (audit.sampleCount == 0) 0L else 600_000L),
            slopScore = audit.slopScore,
            language =
              detectSpokenLanguageHint("$uploaderName ${samples.joinToString(" ") { it.first }}"),
            lastCheckedAt = System.currentTimeMillis(),
          )
        )
      }
      audit
    }

  /**
   * Pillar 7: Pre-Promotion StreamInfo Verification for Hero Spotlight slots. Enforces real
   * StreamInfo category, tags, description & likeRatio checks on unvetted YouTube picks.
   */
  suspend fun inspectAndVerifyForHero(
    candidates: List<DiscourseEpisode>,
    followedChannelIds: Set<String>,
    maxNetworkInspects: Int = 3,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val approved = mutableListOf<DiscourseEpisode>()
      var remoteInspections = 0
      for (ep in candidates) {
        if (
          ep.sourceType == ContentSource.OSHO_WORLD ||
            ep.slug.startsWith("rss:") ||
            ep.seriesSlug.startsWith("rss:")
        ) {
          approved.add(ep)
          continue
        }
        val chHandle = ep.seriesSlug.removePrefix("ytch:").ifBlank { ep.language }
        val isMixedNews =
          com.oshostream.app.data.local.SpokenContentPurityGate.isMixedNewsOutlet(chHandle)
        val isTier0 =
          !isMixedNews && (isCuratedHandle(chHandle) || followedChannelIds.contains(chHandle))
        if (isTier0) {
          val quickEval = com.oshostream.app.data.local.SpokenContentPurityGate.evaluateEpisode(ep)
          if (quickEval.isClean) approved.add(ep)
          continue
        }
        val cached = runCatching { dao?.getEpisodeCacheBySlug(ep.slug) }.getOrNull()
        if (cached != null && cached.youtubeCategory.isNotBlank()) {
          val enriched =
            ep.copy(
              description = cached.description.ifBlank { ep.description },
              youtubeCategory = cached.youtubeCategory,
              tags = cached.tagsCsv.split(',').filter { it.isNotBlank() }.ifEmpty { ep.tags },
              likeRatio = cached.likeRatio,
              primaryGenreId = cached.primaryGenreId.ifBlank { ep.primaryGenreId },
            )
          val eval =
            com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
              title = enriched.title,
              uploader = enriched.seriesTitle,
              description = enriched.description,
              tags = enriched.tags,
              youtubeCategory = enriched.youtubeCategory,
              durationMs = enriched.durationMs,
            )
          if (eval.isClean && eval.isHeroEligible) approved.add(enriched)
          continue
        }
        val vid = extractVideoId(ep.slug) ?: continue
        if (remoteInspections >= maxNetworkInspects) {
          val fallbackEval =
            com.oshostream.app.data.local.SpokenContentPurityGate.evaluateEpisode(ep)
          if (fallbackEval.isClean && fallbackEval.isHeroEligible) approved.add(ep)
          continue
        }
        remoteInspections++
        val meta =
          runCatching { networkGate.withPermit { fetchVideoAboutMetadata(vid) } }.getOrNull()
        val enriched =
          if (meta != null) {
            val subText =
              runCatching {
                  val tracks = videoSubtitlesCache[vid].orEmpty()
                  tracks
                    .firstOrNull {
                      it.languageTag.startsWith("en", true) || it.languageTag.startsWith("hi", true)
                    }
                    ?.languageTag
                    .orEmpty()
                }
                .getOrDefault("")
            ep.copy(
              description = meta.description.ifBlank { ep.description },
              youtubeCategory = meta.youtubeCategory,
              tags = meta.tags.ifEmpty { ep.tags },
              likeRatio = meta.likeRatio,
              primaryGenreId = meta.primaryGenreId.ifBlank { ep.primaryGenreId },
              spokenFormat = meta.spokenFormat.ifBlank { ep.spokenFormat },
              language = ep.language.ifBlank { subText },
            )
          } else ep
        val eval =
          com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
            title = enriched.title,
            uploader = enriched.seriesTitle,
            description = enriched.description,
            tags = enriched.tags,
            youtubeCategory = enriched.youtubeCategory,
            durationMs = enriched.durationMs,
            chaptersCount = videoChaptersCache[vid]?.size ?: 0,
          )
        if (eval.isClean && eval.isHeroEligible) approved.add(enriched)
      }
      approved
    }

  // =========================================================================
  // Direct Multi-Client InnerTube Integration (Tier 1 -> Tier 4)
  // =========================================================================

  private suspend fun fetchAndWarmViaMultiClientInnerTube(
    videoId: String,
    useCriticalClient: Boolean = false,
    allowBlockingPoToken: Boolean = true,
    allowBlockingSts: Boolean = true,
    fastNativeOnly: Boolean = false,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val useAuth = sessionManager.isAccountLinked() && (prefs?.youtubeSyncReadEnabled != false)
      val res =
        innerTube.fetchPlayerWithFallback(
          videoId = videoId,
          useAuthCookies = useAuth,
          useCriticalClient = useCriticalClient,
          allowBlockingPoToken = allowBlockingPoToken,
          allowBlockingSts = allowBlockingSts,
          fastNativeOnly = fastNativeOnly,
        )
          ?: return@withContext false
      val now = System.currentTimeMillis()
      val firstAudio = res.audioTracks.firstOrNull()?.streamUrl
      val firstVideo = res.videoTracks.firstOrNull()?.streamUrl
      val expMs =
        (firstAudio ?: firstVideo)?.let { extractExpireAtMs(it) } ?: (now + STREAM_CACHE_TTL_MS)

      val dsTracks = res.dataSaverAudioTracks.ifEmpty { res.audioTracks.sortedBy { it.bitrateBps } }
      val skipDiskPersistPoTGated =
        res.audioTracks.isNotEmpty() &&
          res.audioTracks.all { YouTubeStreamResolver.isPoTokenGatedClientUrl(it.streamUrl) }
      if (res.audioTracks.isNotEmpty()) {
        audioTracksCache["${videoId}_tracks_hq"] = res.audioTracks to expMs
        audioTracksCache["${videoId}_tracks_ds"] = dsTracks to expMs
        lastStreamWinnerByVideoId[videoId] = innerTube.getLastPlayerWinner(videoId) ?: "INNERTUBE"
      }
      if (res.videoTracks.isNotEmpty()) {
        videoTracksCache[videoId] = res.videoTracks to expMs
      }
      res.captionBaseUrl?.takeIf { it.isNotBlank() }?.let { videoCaptionUrlCache[videoId] = it }
      if (res.storyboardSpec.isNotBlank()) {
        videoStoryboardCache[videoId] = res.storyboardSpec
        persistHeatmapAndStoryboard(
          videoId,
          videoHeatmapCache[videoId].orEmpty(),
          res.storyboardSpec,
        )
      }
      if (!skipDiskPersistPoTGated) {
        diskCache?.let { dc ->
          graphIoScope.launch {
            if (res.audioTracks.isNotEmpty()) {
              dc.put(
                "stream_bundle:${videoId}_hq",
                CachedExtractedStreams(res.audioTracks, res.videoTracks, expMs),
              )
              dc.put(
                "stream_bundle:${videoId}_ds",
                CachedExtractedStreams(dsTracks, res.videoTracks, expMs),
              )
            }
          }
        }
      }
      res.audioTracks.isNotEmpty()
    }

  private suspend fun fetchPlayerMetadataOnly(videoId: String) =
    withContext(Dispatchers.IO) {
      val res = innerTube.fetchPlayerStoryboardAndCaptions(videoId) ?: return@withContext
      res.captionBaseUrl?.takeIf { it.isNotBlank() }?.let { videoCaptionUrlCache[videoId] = it }
      if (res.storyboardSpec.isNotBlank()) {
        videoStoryboardCache[videoId] = res.storyboardSpec
        persistHeatmapAndStoryboard(
          videoId,
          videoHeatmapCache[videoId].orEmpty(),
          res.storyboardSpec,
        )
      }
    }

  /**
   * Loads YouTube Music's `FEmusic_podcasts` hub via `WEB_REMIX` (with continuation support),
   * strictly filtering items through [SpokenContentPurityGate] and [looksLikeMusic].
   */
  suspend fun fetchYouTubeMusicPodcastsHub(
    browseId: String = "FEmusic_podcasts",
    params: String? = null,
    forceRefresh: Boolean = false,
    loadMore: Boolean = false,
  ): YouTubePodcastHubResult =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val isDefaultHub = browseId == "FEmusic_podcasts" && params.isNullOrBlank()
      val cont = if (isDefaultHub && loadMore) podcastHubCursor else null
      if (isDefaultHub && loadMore && cont.isNullOrBlank())
        return@withContext YouTubePodcastHubResult()
      if (isDefaultHub && !forceRefresh && !loadMore) {
        podcastHubCache?.let { (cached, ts) ->
          if (
            now - ts < TRENDING_CACHE_TTL_MS &&
              (cached.shows.isNotEmpty() || cached.episodes.isNotEmpty())
          ) {
            return@withContext cached
          }
        }
      }
      val raw =
        runCatching {
            innerTube.fetchPodcastsHub(browseId = browseId, params = params, continuation = cont)
          }
          .getOrNull() ?: return@withContext YouTubePodcastHubResult()
      if (isDefaultHub && !raw.continuationToken.isNullOrBlank()) {
        podcastHubCursor = raw.continuationToken
      } else if (isDefaultHub && loadMore) {
        podcastHubCursor = raw.continuationToken
      }

      val cleanShows =
        raw.shows
          .filter { s ->
            !looksLikeMusic(s.title, s.channelName ?: "") &&
              !isSlopOrClickbaitFiltered(s.title, s.channelName ?: "")
          }
          .distinctBy { it.slug }
      val cleanEps =
        raw.episodes
          .filter { ep ->
            !looksLikeMusic(ep.title, ep.seriesTitle) &&
              !SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(ep.title, ep.description)
          }
          .distinctBy { it.slug }

      val cleanShelves =
        raw.shelves
          .map { shelf ->
            shelf.copy(
              episodes =
                shelf.episodes
                  .filter { ep -> !looksLikeMusic(ep.title, ep.seriesTitle) }
                  .distinctBy { it.slug },
              shows =
                shelf.shows
                  .filter { s ->
                    !looksLikeMusic(s.title, s.channelName ?: "") &&
                      !isSlopOrClickbaitFiltered(s.title, s.channelName ?: "")
                  }
                  .distinctBy { it.slug },
            )
          }
          .filter { it.episodes.isNotEmpty() || it.shows.isNotEmpty() }

      val cleaned =
        YouTubePodcastHubResult(
          shows = cleanShows,
          episodes = cleanEps,
          categories = raw.categories,
          continuationToken = raw.continuationToken,
          shelves = cleanShelves,
        )
      if (isDefaultHub && !loadMore && (cleanShows.isNotEmpty() || cleanEps.isNotEmpty())) {
        podcastHubCache = cleaned to now
      }
      cleaned
    }

  /**
   * Fetches paginated `/youtubei/v1/next` recommendations & Radio mix seeds (`RDAMVM...`) for
   * infinite Queue / Up-Next playback, automatically capturing `heatMarkers` from the same call.
   */
  suspend fun fetchWatchNextRecommendations(
    videoIdOrSlug: String,
    loadMore: Boolean = false,
    forceRefresh: Boolean = false,
    preferMusicRadio: Boolean = false,
  ): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val videoId =
        extractVideoId(videoIdOrSlug)
          ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
      if (videoId.length < 6) return@withContext emptyList()

      val cacheKey = if (preferMusicRadio) "radio:$videoId" else "next:$videoId"
      val cachedEntry = nextWatchItemsCache[cacheKey]
      val existingCursor = nextWatchCursors[cacheKey]

      // Only advance via continuation when we have a cursor; NEVER drop a first-time video fetch!
      val wantsContinuation = (loadMore || forceRefresh) && !existingCursor.isNullOrBlank()
      if (loadMore && existingCursor.isNullOrBlank() && cachedEntry != null) {
        return@withContext emptyList()
      }
      val continuation = if (wantsContinuation) existingCursor else null

      if (!loadMore && !forceRefresh) {
        cachedEntry?.let { (list, ts) ->
          if (list.isNotEmpty() && System.currentTimeMillis() - ts < 30 * 60_000L) {
            return@withContext list
          }
        }
      }

      val useAuth = sessionManager.isAccountLinked() && (prefs?.youtubeSyncReadEnabled != false)
      val res =
        runCatching {
            innerTube.fetchWatchNext(
              videoId = videoId,
              playlistId = if (preferMusicRadio) "RDAMVM$videoId" else null,
              continuation = continuation,
              useMusicRemix = preferMusicRadio,
              useAuthCookies = useAuth,
            )
          }
          .getOrNull() ?: return@withContext emptyList()

      if (res.heatMarkers.isNotEmpty()) {
        videoHeatmapCache[videoId] = res.heatMarkers
        persistHeatmapAndStoryboard(
          videoId,
          res.heatMarkers,
          videoStoryboardCache[videoId].orEmpty(),
        )
      }
      nextWatchCursors[cacheKey] = res.continuationToken

      val filtered =
        res.items
          .filter { ep ->
            !looksLikeMusic(ep.title, ep.seriesTitle) &&
              !isSlopOrClickbaitFiltered(ep.title, ep.seriesTitle) &&
              (preferMusicRadio ||
                !SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(ep.title, ep.description)) &&
              (ep.durationMs == 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L)
          }
          .ifEmpty {
            res.items.filter { ep ->
              ep.durationMs == 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L
            }
          }

      // Persist as related edges so offline transitions know what YouTube `/next` connected
      dao?.let { safeDao ->
        val now = System.currentTimeMillis()
        val edges =
          filtered.take(18).mapNotNull { ep ->
            val targetVid = extractVideoId(ep.slug) ?: ep.slug.removePrefix("ytv:")
            if (targetVid.length < 6) return@mapNotNull null
            YouTubeRelatedEntity(
              edgeKey = "${videoId}_$targetVid",
              sourceVideoId = videoId,
              targetId = targetVid,
              targetType = "video",
              title = ep.title,
              uploaderName = ep.seriesTitle,
              uploaderHandle = ep.creatorHandle.takeIf { it.isNotBlank() },
              thumbUrl = ep.imageUrl,
              durationMs = ep.durationMs,
              discoveredAt = now,
            )
          }
        if (edges.isNotEmpty()) {
          runCatching { safeDao.upsertRelatedEdges(edges) }
        }
      }

      val merged =
        if (loadMore) {
          val prev = nextWatchItemsCache[cacheKey]?.first.orEmpty()
          (prev + filtered).distinctBy { it.slug }
        } else {
          filtered.distinctBy { it.slug }
        }
      if (merged.isNotEmpty()) {
        nextWatchItemsCache[cacheKey] = merged to System.currentTimeMillis()
      }
      filtered
    }

  /**
   * Fetches full normalized `heatMarkers` (Most Replayed curve) + `playerStoryboardSpecRenderer`
   * for [videoIdOrSlug], hitting Room cache first then InnerTube `/next` + `/player`.
   */
  suspend fun fetchVideoHeatmapAndStoryboard(
    videoIdOrSlug: String
  ): Pair<List<EpisodeHeatmapPoint>, String> =
    withContext(Dispatchers.IO) {
      val videoId =
        extractVideoId(videoIdOrSlug)
          ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
      if (videoId.length < 6) return@withContext (emptyList<EpisodeHeatmapPoint>() to "")

      var markers = videoHeatmapCache[videoId].orEmpty()
      var spec = videoStoryboardCache[videoId].orEmpty()

      if (markers.isEmpty() || spec.isBlank()) {
        val cached = runCatching { dao?.getEpisodeCacheBySlug("ytv:$videoId") }.getOrNull()
        if (cached != null) {
          if (markers.isEmpty() && cached.heatMarkersJson.isNotBlank()) {
            markers =
              runCatching {
                  jsonCodec.decodeFromString<List<EpisodeHeatmapPoint>>(cached.heatMarkersJson)
                }
                .getOrDefault(emptyList())
            if (markers.isNotEmpty()) videoHeatmapCache[videoId] = markers
          }
          if (spec.isBlank() && cached.storyboardSpec.isNotBlank()) {
            spec = cached.storyboardSpec
            videoStoryboardCache[videoId] = spec
          }
        }
      }

      coroutineScope {
        val nextJob =
          if (markers.isEmpty())
            async<List<EpisodeHeatmapPoint>> {
              runCatching {
                  val next = innerTube.fetchWatchNext(videoId = videoId, useAuthCookies = false)
                  if (next.heatMarkers.isNotEmpty()) {
                    videoHeatmapCache[videoId] = next.heatMarkers
                  }
                  next.heatMarkers
                }
                .getOrDefault(emptyList())
            }
          else null

        val playerJob =
          if (spec.isBlank())
            async<String> {
              runCatching {
                  fetchPlayerMetadataOnly(videoId)
                  videoStoryboardCache[videoId].orEmpty()
                }
                .getOrDefault("")
            }
          else null

        if (nextJob != null) {
          val m = nextJob.await()
          if (m.isNotEmpty()) markers = m
        }
        if (playerJob != null) {
          val s = playerJob.await()
          if (s.isNotBlank()) spec = s
        }
      }
      persistHeatmapAndStoryboard(videoId, markers, spec)
      markers to spec
    }

  private fun persistHeatmapAndStoryboard(
    videoId: String,
    markers: List<EpisodeHeatmapPoint>,
    storyboardSpec: String,
  ) {
    val safeDao = dao ?: return
    if (markers.isEmpty() && storyboardSpec.isBlank()) return
    graphIoScope.launch {
      runCatching {
        val markersJson = if (markers.isNotEmpty()) jsonCodec.encodeToString(markers) else ""
        safeDao.updateEpisodeHeatmapAndStoryboard("ytv:$videoId", markersJson, storyboardSpec)
      }
    }
  }

  /**
   * Fetches Channel Community Posts (`backstagePostRenderer`) and Featured Channels graph edges.
   */
  suspend fun fetchChannelCommunityAndFeatured(
    ucId: String,
    handle: String,
    channelTitle: String,
  ): Pair<List<ChannelCommunityPost>, List<DiscourseSeries>> =
    withContext(Dispatchers.IO) {
      if (!ucId.startsWith("UC"))
        return@withContext (emptyList<ChannelCommunityPost>() to emptyList())
      coroutineScope {
        val commDeferred = async {
          runCatching {
              innerTube
                .fetchBrowseFeed(
                  browseId = ucId,
                  params = "EgVwb3N0c_IGBAoCEgA%3D", // YouTube Channel Posts / Community tab
                  useAuthCookies = false,
                )
                .communityPosts
                .take(15)
            }
            .getOrDefault(emptyList())
        }
        val featuredDeferred = async {
          runCatching {
              innerTube
                .fetchBrowseFeed(
                  browseId = ucId,
                  params = "EghjaGFubmVsc_IGBAoCUgA%3D", // Featured / Channels tab
                  useAuthCookies = false,
                )
                .channels
                .filter { ch ->
                  !looksLikeMusic(ch.title, ch.title) &&
                    !ch.slug.equals("ytch:$ucId", ignoreCase = true)
                }
                .take(12)
            }
            .getOrDefault(emptyList())
        }
        val posts = commDeferred.await()
        val featured = featuredDeferred.await()

        if (featured.isNotEmpty() && dao != null) {
          val now = System.currentTimeMillis()
          val parentKey = "ytch:$handle"
          val edges =
            featured.map { ch ->
              val cid = ch.channelId ?: ch.slug.removePrefix("ytch:")
              val eKey = "channel:${cid.lowercase()}"
              EntityEdgeEntity(
                edgeKey = "$parentKey::$eKey",
                itemKey = parentKey,
                entityKey = eKey,
                entityLabel = ch.title,
                entityType = "FEATURED_CREATOR",
                confidence = 0.85f,
                updatedAt = now,
              )
            }
          runCatching { dao.upsertEntityEdges(edges) }
        }
        posts to featured
      }
    }

  @kotlinx.serialization.Serializable
  data class PersonalHomeFeedCacheEntry(
    val episodes: List<DiscourseEpisode> = emptyList(),
    val chips: List<com.oshostream.app.data.model.YouTubeHomeChip> = emptyList(),
    val savedAtMs: Long = 0L,
  )

  data class PersonalHomeFeedResult(
    val episodes: List<DiscourseEpisode> = emptyList(),
    val chips: List<com.oshostream.app.data.model.YouTubeHomeChip> = emptyList(),
    val isFromAuthenticatedYouTube: Boolean = false,
    val isFromCache: Boolean = false,
  )

  fun isPersonalYouTubeAuthActive(): Boolean =
    sessionManager.isAccountLinked() && (prefs?.youtubeSyncReadEnabled != false)

  suspend fun getCachedPersonalizedHomeFeed(): PersonalHomeFeedResult? {
    if (!isPersonalYouTubeAuthActive()) return null
    val cached =
      runCatching {
          diskCache?.getIfFresh<PersonalHomeFeedCacheEntry>(
            PERSONAL_HOME_CACHE_KEY,
            PERSONAL_HOME_CACHE_TTL_MS,
          )
        }
        .getOrNull() ?: return null
    if (cached.episodes.isEmpty()) return null
    if (cached.chips.isNotEmpty() && cachedPersonalHomeChips.isEmpty()) {
      cachedPersonalHomeChips = cached.chips
    }
    return PersonalHomeFeedResult(
      episodes = cached.episodes,
      chips = cached.chips,
      isFromAuthenticatedYouTube = true,
      isFromCache = true,
    )
  }

  suspend fun fetchPersonalizedHomeFeedForChip(
    chip: com.oshostream.app.data.model.YouTubeHomeChip,
    followedChannelIds: List<String> = emptyList(),
    followedSeriesSlugs: List<String> = emptyList(),
    seedVideoIds: List<String> = emptyList(),
  ): PersonalHomeFeedResult =
    withContext(Dispatchers.IO) {
      if (!isPersonalYouTubeAuthActive()) return@withContext PersonalHomeFeedResult()
      val isAll = chip.id == "all" || chip.continuationToken.isBlank()
      activePersonalChipToken = if (isAll) null else chip.continuationToken
      personalHomeFeedCursor = null
      fetchPersonalizedHomeFeedBundle(
        loadMore = false,
        advanceOnRefresh = false,
        seedVideoIds = seedVideoIds,
        followedChannelIds = followedChannelIds,
        followedSeriesSlugs = followedSeriesSlugs,
      )
    }

  suspend fun fetchPersonalizedHomeFeed(
    loadMore: Boolean = false,
    advanceOnRefresh: Boolean = false,
    themeSeeds: List<String> = emptyList(),
    seedVideoIds: List<String> = emptyList(),
    followedChannelIds: List<String> = emptyList(),
    followedSeriesSlugs: List<String> = emptyList(),
    variationSeed: Int = 0,
  ): List<DiscourseEpisode> =
    fetchPersonalizedHomeFeedBundle(
      loadMore = loadMore,
      advanceOnRefresh = advanceOnRefresh,
      themeSeeds = themeSeeds,
      seedVideoIds = seedVideoIds,
      followedChannelIds = followedChannelIds,
      followedSeriesSlugs = followedSeriesSlugs,
      variationSeed = variationSeed,
    ).episodes

  /**
   * Fetches a multi-source personalized YouTube Spoken feed combining:
   * 1. `FEwhat_to_watch` (authenticated with 5.5s timeout, soft spoken filter, native order,
   *    persistent cold-start cache, and `feedFilterChipBarRenderer` chips),
   * 2. Seeded `/youtubei/v1/next` related spoken talks derived from watched/saved `seedVideoIds`,
   * 3. Rotating multi-topic `LONG_VIDEOS` + `FEmusic_podcasts` Hub queries for Guest / fallback.
   *
   * When linked (`isAccountLinked && youtubeSyncReadEnabled`), returns an 80/20 YouTube-first blend
   * preserving YouTube's native recommendation order.
   */
  suspend fun fetchPersonalizedHomeFeedBundle(
    loadMore: Boolean = false,
    advanceOnRefresh: Boolean = false,
    themeSeeds: List<String> = emptyList(),
    seedVideoIds: List<String> = emptyList(),
    followedChannelIds: List<String> = emptyList(),
    followedSeriesSlugs: List<String> = emptyList(),
    variationSeed: Int = 0,
  ): PersonalHomeFeedResult =
    withContext(Dispatchers.IO) {
      val useAuth = isPersonalYouTubeAuthActive()
      val followedChNormalized =
        followedChannelIds.map { it.removePrefix("ytch:").lowercase() }.toHashSet()
      val followedSeriesNormalized = followedSeriesSlugs.map { it.lowercase() }.toHashSet()

      fun isFollowedEpisode(ep: DiscourseEpisode): Boolean {
        val chNorm = ep.creatorHandle.removePrefix("ytch:").lowercase()
        val seriesChNorm = ep.seriesSlug.removePrefix("ytch:").lowercase()
        val seriesNorm = ep.seriesSlug.lowercase()
        return (chNorm.isNotBlank() && chNorm in followedChNormalized) ||
          (seriesChNorm.isNotBlank() && seriesChNorm in followedChNormalized) ||
          (seriesNorm.isNotBlank() && seriesNorm in followedSeriesNormalized)
      }

      fun passesHomeSpokenFilter(ep: DiscourseEpisode): Boolean {
        if (isFollowedEpisode(ep)) {
          return ep.title.isNotBlank() && !ep.title.contains("#short", ignoreCase = true)
        }
        return !looksLikeMusic(ep.title, ep.seriesTitle) &&
          !isSlopOrClickbaitFiltered(ep.title, ep.seriesTitle, ep.durationMs / 1000L) &&
          !SpokenContentPurityGate.isHardExcludedNewsOutlet(ep.creatorHandle, ep.seriesTitle) &&
          !SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(ep.title, ep.description) &&
          (ep.durationMs == 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L)
      }

      val rotStep =
        if (loadMore || advanceOnRefresh) guestFeedSearchRotation.incrementAndGet()
        else guestFeedSearchRotation.get()
      val fallbackQueries =
        listOf(
          "philosophy psychology conversation podcast",
          "history documentary lecture deep dive",
          "science consciousness astronomy interview",
          "hindi literature spirituality discourse conversation",
          "systems thinking society long interview podcast",
        )
      val queryPool =
        (themeSeeds.filter { it.isNotBlank() } + fallbackQueries).distinct()
      val primaryIdx = kotlin.math.abs(variationSeed + rotStep) % queryPool.size
      val secondaryIdx = (primaryIdx + 1) % queryPool.size
      val primaryQuery = queryPool[primaryIdx]
      val secondaryQuery = queryPool[secondaryIdx].takeIf { it != primaryQuery }

      val wantsCursor = (loadMore || advanceOnRefresh) && !personalHomeFeedCursor.isNullOrBlank()
      val homeCont =
        when {
          wantsCursor -> personalHomeFeedCursor
          useAuth && !loadMore && !activePersonalChipToken.isNullOrBlank() -> activePersonalChipToken
          else -> null
        }
      val guestCont = if (loadMore || advanceOnRefresh) guestFeedSearchCursor else null
      val homeTimeoutMs = if (useAuth) PERSONAL_HOME_TIMEOUT_MS else 2_000L

      coroutineScope {
        val homeBrowseDeferred = async {
          val raw =
            if (useAuth || !(loadMore && homeCont.isNullOrBlank())) {
              runCatching {
                  withTimeoutOrNull(homeTimeoutMs) {
                    innerTube.fetchBrowseFeed(
                      browseId = "FEwhat_to_watch",
                      continuation = homeCont,
                      useAuthCookies = useAuth,
                    )
                  }
                }
                .getOrNull()
            } else null
          val recoveredRaw =
            if ((raw == null || raw.episodes.isEmpty()) && (advanceOnRefresh || useAuth) && homeCont != null) {
              runCatching {
                  withTimeoutOrNull(if (useAuth) 3_500L else 1_800L) {
                    innerTube.fetchBrowseFeed(
                      browseId = "FEwhat_to_watch",
                      continuation = null,
                      useAuthCookies = useAuth,
                    )
                  }
                }
                .getOrNull()
            } else raw
          if (recoveredRaw != null && !recoveredRaw.continuationToken.isNullOrBlank()) {
            personalHomeFeedCursor = recoveredRaw.continuationToken
          }
          if (useAuth && recoveredRaw != null && recoveredRaw.homeChips.isNotEmpty() && !loadMore) {
            cachedPersonalHomeChips = recoveredRaw.homeChips
          }
          val filteredHome =
            recoveredRaw?.episodes.orEmpty()
              .let { eps ->
                if (useAuth) {
                  eps.filter(::passesPersonalYouTubeSoftFilter).map { ep ->
                    if (ep.recommendationReason.isNotBlank()) ep
                    else ep.copy(recommendationReason = "From your YouTube Home")
                  }
                } else {
                  eps.filter(::passesHomeSpokenFilter)
                }
              }
          filteredHome to recoveredRaw?.homeChips.orEmpty()
        }

        val seedRelatedDeferred = async {
          val cleanSeeds =
            seedVideoIds
              .map { it.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":") }
              .filter { it.length >= 6 }
              .distinct()
              .take(3)
          if (cleanSeeds.isEmpty()) emptyList()
          else {
            cleanSeeds
              .map { seedVid ->
                async {
                  runCatching {
                      withTimeoutOrNull(if (useAuth) 2_200L else 1_500L) {
                        innerTube.fetchRelatedVideosForSeed(
                          videoId = seedVid,
                          maxItems = 8,
                          useAuthCookies = useAuth,
                        )
                      }
                    }
                    .getOrNull()
                    .orEmpty()
                }
              }
              .awaitAll()
              .flatten()
              .filter { ep ->
                if (useAuth) passesPersonalYouTubeSoftFilter(ep) else passesHomeSpokenFilter(ep)
              }
              .map { ep ->
                if (ep.recommendationReason.isNotBlank()) ep
                else ep.copy(recommendationReason = "Related to what you watched & saved")
              }
          }
        }

        val hubDeferred = async {
          if (useAuth) emptyList()
          else {
            runCatching {
                withTimeoutOrNull(1_400L) { fetchYouTubeMusicPodcastsHub(loadMore = loadMore).episodes }
              }
              .getOrNull()
              .orEmpty()
              .filter(::passesHomeSpokenFilter)
          }
        }

        val primarySearchDeferred = async {
          if (useAuth) emptyList()
          else {
            runCatching {
                withTimeoutOrNull(1_600L) {
                  val sr =
                    innerTube.searchDirect(
                      query = primaryQuery,
                      filter = InnerTubeSearchFilter.LONG_VIDEOS,
                      continuation = guestCont,
                      useAuthCookies = false,
                    )
                  guestFeedSearchCursor = sr.continuationToken
                  sr.episodes
                }
              }
              .getOrNull()
              .orEmpty()
              .filter(::passesHomeSpokenFilter)
          }
        }

        val secondarySearchDeferred = async {
          if (useAuth || loadMore || secondaryQuery == null) emptyList()
          else {
            runCatching {
                withTimeoutOrNull(1_500L) {
                  innerTube
                    .searchDirect(
                      query = secondaryQuery,
                      filter = InnerTubeSearchFilter.LONG_VIDEOS,
                      continuation = null,
                      useAuthCookies = false,
                    )
                    .episodes
                }
              }
              .getOrNull()
              .orEmpty()
              .filter(::passesHomeSpokenFilter)
          }
        }

        val (homeEps, freshChips) = homeBrowseDeferred.await()
        val relatedEps = seedRelatedDeferred.await()
        val targetLimit = if (loadMore) 24 else 40

        if (useAuth) {
          val resolvedChips =
            if (freshChips.isNotEmpty()) freshChips else cachedPersonalHomeChips
          if (homeEps.isNotEmpty()) {
            val blended = blendYouTubeFirst80_20(homeEps, relatedEps, targetLimit)
            if (!loadMore && activePersonalChipToken.isNullOrBlank()) {
              runCatching {
                diskCache?.put(
                  PERSONAL_HOME_CACHE_KEY,
                  PersonalHomeFeedCacheEntry(
                    episodes = blended,
                    chips = resolvedChips,
                    savedAtMs = System.currentTimeMillis(),
                  ),
                )
              }
            }
            return@coroutineScope PersonalHomeFeedResult(
              episodes = blended,
              chips = resolvedChips,
              isFromAuthenticatedYouTube = true,
              isFromCache = false,
            )
          }
          // Network returned empty/timed out: fall back to cached YouTube Home first, then /next
          if (!loadMore) {
            getCachedPersonalizedHomeFeed()?.let { cached ->
              return@coroutineScope cached
            }
          }
          if (relatedEps.isNotEmpty()) {
            return@coroutineScope PersonalHomeFeedResult(
              episodes = relatedEps.distinctBy { it.slug }.take(targetLimit),
              chips = resolvedChips,
              isFromAuthenticatedYouTube = true,
              isFromCache = false,
            )
          }
        }

        val hubEps = hubDeferred.await()
        val primarySearchEps = primarySearchDeferred.await()
        val secondarySearchEps = secondarySearchDeferred.await()

        val buckets =
          listOf(homeEps, relatedEps, hubEps, primarySearchEps, secondarySearchEps).filter {
            it.isNotEmpty()
          }
        val blended = mutableListOf<DiscourseEpisode>()
        val seenSlugs = HashSet<String>()
        val maxSize = buckets.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxSize) {
          for (bucket in buckets) {
            val ep = bucket.getOrNull(i) ?: continue
            if (seenSlugs.add(ep.slug)) {
              blended.add(ep)
            }
          }
        }
        PersonalHomeFeedResult(
          episodes = if (loadMore) blended.take(24) else blended.take(36),
          chips = emptyList(),
          isFromAuthenticatedYouTube = false,
          isFromCache = false,
        )
      }
    }

  /**
   * Imports Subscriptions (`FEsubscriptions`), Watch History (`FEhistory`), and Watch Later/Library
   * (`WL`). Runs strictly when the user opted in via Google/YouTube account link.
   */
  suspend fun fetchPersonalizedLibrarySnapshot():
    Triple<List<DiscourseSeries>, List<DiscourseEpisode>, List<DiscourseSeries>> =
    withContext(Dispatchers.IO) {
      if (!sessionManager.isAccountLinked() || prefs?.youtubeSyncReadEnabled == false) {
        return@withContext Triple(emptyList(), emptyList(), emptyList())
      }
      coroutineScope {
        val subsTask = async {
          runCatching {
              innerTube
                .fetchBrowseFeed(browseId = "FEsubscriptions", useAuthCookies = true)
                .channels
                .filter { !looksLikeMusic(it.title, it.title) }
            }
            .getOrDefault(emptyList())
        }
        val historyTask = async {
          runCatching {
              innerTube
                .fetchBrowseFeed(browseId = "FEhistory", useAuthCookies = true)
                .episodes
                .filter { !looksLikeMusic(it.title, it.seriesTitle) }
            }
            .getOrDefault(emptyList())
        }
        val wlTask = async {
          runCatching {
              innerTube
                .fetchBrowseFeed(browseId = "FElibrary", useAuthCookies = true)
                .playlists
                .filter { !looksLikeMusic(it.title, "") }
            }
            .getOrDefault(emptyList())
        }
        Triple(subsTask.await(), historyTask.await(), wlTask.await())
      }
    }

  suspend fun enqueueAndFlushTier4Action(actionType: String, targetKey: String, payload: String) =
    withContext(Dispatchers.IO) {
      val safeDao = dao ?: return@withContext
      if (
        actionType != "FEEDBACK" &&
          (!sessionManager.isAccountLinked() || prefs?.youtubeSyncWriteEnabled != true)
      ) {
        return@withContext
      }
      runCatching {
        safeDao.enqueueYouTubeFeedback(
          YouTubeFeedbackQueueEntity(
            actionType = actionType,
            targetKey = targetKey,
            payload = payload,
          )
        )
      }
      flushPendingFeedbackQueue()
    }

  suspend fun flushPendingFeedbackQueue() =
    withContext(Dispatchers.IO) {
      val safeDao = dao ?: return@withContext
      val pending = runCatching { safeDao.getPendingYouTubeFeedback(20) }.getOrDefault(emptyList())
      if (pending.isEmpty()) return@withContext
      val useAuth = sessionManager.isAccountLinked()
      val doneIds = mutableListOf<Long>()
      val dropIds = mutableListOf<Long>()

      for (item in pending) {
        if (item.attempts >= 3) {
          dropIds.add(item.id)
          continue
        }
        val ok =
          when (item.actionType) {
            "FEEDBACK" -> innerTube.sendFeedback(listOf(item.payload), useAuthCookies = useAuth)
            "LIKE" -> innerTube.sendLikeAction(item.targetKey, "like/like")
            "DISLIKE" -> innerTube.sendLikeAction(item.targetKey, "like/dislike")
            "SUBSCRIBE" ->
              innerTube.sendSubscriptionAction(item.targetKey, subscribe = item.payload != "false")
            "PLAYLIST_ADD" ->
              innerTube.editYouTubePlaylist(playlistId = item.payload, addVideoId = item.targetKey)
            else -> true
          }
        if (ok) doneIds.add(item.id) else safeDao.incrementYouTubeFeedbackAttempt(item.id)
      }
      val toRemove = (doneIds + dropIds).distinct()
      if (toRemove.isNotEmpty()) {
        safeDao.deleteYouTubeFeedbackByIds(toRemove)
      }
    }

  private fun formatMsText(ms: Long): String {
    val sec = ms / 1000L
    val h = sec / 3600
    val m = (sec % 3600) / 60
    val s = sec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
  }
}
