package com.oshostream.app.data.remote

import androidx.compose.runtime.Immutable
import com.oshostream.app.data.local.BookCoverOverrideEntity
import com.oshostream.app.data.local.ChannelRole
import com.oshostream.app.data.local.DiscoveredChannelEntity
import com.oshostream.app.data.local.EntityEdgeEntity
import com.oshostream.app.data.local.EpisodeCacheEntity
import com.oshostream.app.data.local.LruDiskCache
import com.oshostream.app.data.local.OshoDao
import com.oshostream.app.data.local.OshoGenreClassifier
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.local.OshoPreferences
import com.oshostream.app.data.local.SeriesCacheEntity
import com.oshostream.app.data.local.SpokenGenreL2
import com.oshostream.app.data.local.YouTubeRelatedEntity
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
import java.util.Base64
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.SeriesDetailResult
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ln
import kotlin.math.pow

enum class YouTubeFilterMode(val label: String) {
    SPOKEN("All Spoken (6m+)"),
    AUDIOBOOKS("Audiobooks (35m+)"),
    PLAYLISTS("Series & Playlists"),
    CHANNELS("Podcasts & Channels")
}

data class CuratedSpokenChannel(
    val channelHandleOrId: String,
    val title: String,
    val subtitle: String,
    val language: String,
    val channelUrl: String,
    val role: ChannelRole = ChannelRole.PODCASTER,
    val channelId: String = ""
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
    val durationMs: Long = 0L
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
    val durationMs: Long = 0L
)

@Serializable
data class CachedExtractedStreams(
    val tracks: List<AudioTrackOption>,
    val videoTracks: List<VideoTrackOption> = emptyList(),
    val expiresAtMs: Long = 0L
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
    val extractedEntities: List<String> = emptyList()
)

data class CuratedAudiobookEntry(
    val id: String,
    val title: String,
    val authorOrChannel: String,
    val language: String,
    val query: String
)

private class OkHttpNewPipeDownloader(
    private val client: OkHttpClient
) : Downloader() {
    override fun execute(request: Request): Response {
        val method = request.httpMethod()
        val bodyBytes = request.dataToSend()
        val reqBody = if (bodyBytes != null) bodyBytes.toRequestBody() else null

        val builder = okhttp3.Request.Builder()
            .url(request.url())
            .method(method, reqBody)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")

        request.headers().forEach { (key, values) ->
            values.forEach { v -> builder.addHeader(key, v) }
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
                resp.request.url.toString()
            )
        }
    }
}

class YouTubeSpokenClient(
    private val httpClient: OkHttpClient,
    private val prefs: OshoPreferences? = null,
    private val dao: OshoDao? = null,
    private val diskCache: LruDiskCache? = null
) {

    private val graphIoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jsonCodec = Json { ignoreUnknownKeys = true; encodeDefaults = true }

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
        val nextIndex: Int = 1
    )

    private sealed class DetailPagingCursor {
        data class ChannelCursor(
            val tab: ListLinkHandler,
            val channelTitle: String,
            val avatar: String?,
            val nextPage: Page?,
            val nextIndex: Int
        ) : DetailPagingCursor()

        data class PlaylistCursor(
            val playlistUrl: String,
            val seriesTitle: String,
            val thumb: String?,
            val uploader: String,
            val nextPage: Page?,
            val nextIndex: Int
        ) : DetailPagingCursor()
    }

    @Volatile
    private var initialized = false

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
    private val relatedGraphCache = ConcurrentHashMap<String, Pair<List<YouTubeRelatedEntity>, Long>>()
    private val discoveredChannelsCache = ConcurrentHashMap<String, Pair<List<DiscourseSeries>, Long>>()
    private val discoverySearchCursors = ConcurrentHashMap<String, Page?>()
    @Volatile
    private var kioskTrendingCache: Pair<List<DiscourseEpisode>, Long>? = null
    @Volatile
    private var forceRefreshRecsUntilMs: Long = 0L
    private val videoSubtitlesCache = ConcurrentHashMap<String, List<SubtitlesStream>>()
    private val videoChaptersCache = ConcurrentHashMap<String, List<DiscourseEpisode>>()
    private val detailCache = ConcurrentHashMap<String, SeriesDetailResult>()
    private val searchResultLruCache = ConcurrentHashMap<String, Pair<List<DiscourseSeries>, Long>>()
    private val inFlightStreamInfo = ConcurrentHashMap<String, CompletableDeferred<StreamInfo>>()

    companion object {
        private const val MIN_SPOKEN_SECONDS = 360L       // 6 minutes: minimum spoken segment
        private const val MIN_PODCAST_DISCOVERY_SECONDS = 1200L // 20 minutes: long-form Trending & discovery filter
        private const val MIN_AUDIOBOOK_SECONDS = 2700L   // 45 minutes: real human audiobooks (rejects 10m AI summaries)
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

        private val MUSIC_BLOCK_TERMS = listOf(
            "official music video", "lyrical", "lyrics video", "full song",
            "video song", "audio song", "remix", "lofi", "lo-fi", "mashup",
            "jukebox", "unplugged song", "cover song", "ost", "karaoke", "dj mix"
        )

        private val SLOP_CLICKBAIT_TERMS = listOf(
            "ai voice", "ai audiobook", "text to speech", "tts ", "animated summary",
            "book summary in", "in 10 minutes", "story time ai", "kuku fm", "pocket fm",
            "seduce", "seduction", "dark psychology", "manipulation", "sigma male",
            "alpha male", "get rich fast", "billionaire secret", "make 2026", "make 2027",
            "make 2028", "3 steps to", "5 steps to", "hack your", "exposed!", "shocking!",
            "gone wrong", "secret trick", "viral shorts", "#shorts"
        )

        internal fun isSlopOrClickbait(
            title: String,
            channel: String = "",
            durationSec: Long = 0L,
            isAudiobookContext: Boolean = false,
            isTrustedTier0: Boolean = false
        ): Boolean = isSlopOrClickbaitFiltered(
            title = title,
            channel = channel,
            durationSec = durationSec,
            isAudiobookContext = isAudiobookContext,
            allowHindiDiscourseClutter = false,
            isTrustedTier0 = isTrustedTier0
        )

        internal fun isSlopOrClickbaitFiltered(
            title: String,
            channel: String = "",
            durationSec: Long = 0L,
            isAudiobookContext: Boolean = false,
            allowHindiDiscourseClutter: Boolean = false,
            isTrustedTier0: Boolean = false
        ): Boolean {
            val eval = com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                title = title,
                uploader = channel,
                durationMs = if (durationSec > 0L) durationSec * 1000L else 0L,
                isAudiobookContext = isAudiobookContext,
                isTrustedTier0 = isTrustedTier0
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

        private val HINGLISH_HINT_REGEX = Regex(
            """\b(hindi|hai|hain|kya|kyu|kyon|kaise|kahan|aur|samvad|charcha|parichay|jivan|jeevan|kahani|katha|geeta|gita|suno|bharat|chanakya|acharya|vivekananda|premchand|shamani|ranveer|allahbadia|lallantop|dostcast|sansad|sahitya)\b""",
            RegexOption.IGNORE_CASE
        )

        internal fun detectSpokenLanguageHint(text: String): String {
            if (text.any { it in '\u0900'..'\u097F' }) return "hindi"
            return if (HINGLISH_HINT_REGEX.containsMatchIn(text)) "hindi" else "english"
        }

        /**
         * Filters raw `StreamInfo.getRelatedItems()` entries strictly into non-short, non-music,
         * >=6m spoken videos & playlists for persistent recommendation-graph storage.
         */
        internal fun filterRelatedSpokenInfoItems(
            sourceVideoId: String,
            items: List<InfoItem>,
            discoveredAt: Long = System.currentTimeMillis(),
            maxItems: Int = 24
        ): List<YouTubeRelatedEntity> {
            val cleanSource = sourceVideoId.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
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
                        if (title.isBlank() || isSlopOrClickbait(title, uploader, item.duration, isTrustedTier0 = isCurated)) {
                            rejectedStreamCount++
                            continue
                        }
                        val vid = Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(item.url)?.groupValues?.get(1)
                            ?: Regex("youtu\\.be/([a-zA-Z0-9_-]{11})").find(item.url)?.groupValues?.get(1)
                            ?: continue
                        if (vid == cleanSource || !seenTargets.add("ytv:$vid")) continue
                        val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                            ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                        val avatar = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                        val relClass = OshoGenreClassifier.classify(
                            title = title,
                            description = item.shortDescription.orEmpty(),
                            creatorName = uploader,
                            durationMs = item.duration.coerceAtLeast(0L) * 1000L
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
                                primaryGenreId = if (relClass.primaryL2Id == "unclassified_low_confidence") "" else relClass.primaryL2Id,
                                tagsCsv = relClass.orderedSubGenres.joinToString(",")
                            )
                        )
                    }
                    is PlaylistInfoItem -> {
                        val title = item.name?.trim().orEmpty()
                        val uploader = item.uploaderName?.trim().orEmpty()
                        if (title.isBlank() || isSlopOrClickbait(title, uploader)) continue
                        val plId = Regex("[?&]list=([a-zA-Z0-9_-]+)").find(item.url)?.groupValues?.get(1)
                            ?: continue
                        if (!seenTargets.add("ytp:$plId")) continue
                        val chHandle = extractChannelHandleStatic(item.uploaderUrl)
                        val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                        val plClass = OshoGenreClassifier.classify(
                            title = title,
                            creatorName = uploader,
                            episodeCount = item.streamCount.toInt().coerceAtLeast(1)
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
                                tagsCsv = plClass.orderedSubGenres.joinToString(",")
                            )
                        )
                    }
                    else -> Unit
                }
            }
            // Negative Co-Occurrence Pruning: if the related sidebar is heavily contaminated (>=4 rejects),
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
            preferredMaxWidth: Int = 720
        ): String? {
            val valid = thumbnails.orEmpty().filter { !it.url.isNullOrBlank() }
            if (valid.isEmpty()) return null
            // Prefer true 16:9 thumbnails (mqdefault 320x180, hq720 1280x720) over 4:3 letterboxed hqdefault/sddefault
            val sixteenNine = valid.filter { img ->
                val url = img.url.lowercase()
                val isLetterboxed4x3 = url.contains("/hqdefault.") || url.contains("/sddefault.") || url.contains("/default.")
                val aspectOk = img.height <= 0 || img.width <= 0 ||
                    kotlin.math.abs((img.width.toFloat() / img.height.toFloat()) - 1.7777f) < 0.16f
                !isLetterboxed4x3 && aspectOk
            }
            val pool = sixteenNine.ifEmpty { valid }
            val chosen = pool
                .filter { it.width in 300..preferredMaxWidth }
                .maxByOrNull { it.width }
                ?: pool.filter { it.width > 0 }.minByOrNull { kotlin.math.abs(it.width - preferredMaxWidth) }
                ?: pool.lastOrNull()
            val raw = chosen?.url?.trim()?.takeIf { it.isNotBlank() } ?: return null
            return if (raw.startsWith("//")) "https:$raw" else raw
        }

        private fun extractChannelHandleStatic(url: String?): String? {
            if (url.isNullOrBlank()) return null
            Regex("youtube\\.com/(@[a-zA-Z0-9._-]+)").find(url)?.let { return it.groupValues[1] }
            Regex("youtube\\.com/channel/([a-zA-Z0-9_-]+)").find(url)?.let { return it.groupValues[1] }
            Regex("youtube\\.com/c/([a-zA-Z0-9._-]+)").find(url)?.let { return "c/${it.groupValues[1]}" }
            return null
        }

        val CURATED_CHANNELS = listOf(
            // Dedicated Podcasters & Long-Form Conversation Shows (English + Hindi)
            CuratedSpokenChannel(
                channelHandleOrId = "@SyllabuswithRohit",
                title = "Syllabus with Rohit",
                subtitle = "Philosophy, classic books, geopolitics & deep thinking",
                language = "hindi",
                channelUrl = "https://www.youtube.com/@SyllabuswithRohit",
                role = ChannelRole.PODCASTER,
                channelId = "UCNZnK6NfDQ9VM5prellZhPw"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@TheLallantop",
                title = "The Lallantop Baithak & Kitabwala",
                subtitle = "Long-form Hindi conversations with authors, historians & thinkers",
                language = "hindi",
                channelUrl = "https://www.youtube.com/@TheLallantop",
                role = ChannelRole.PODCASTER,
                channelId = "UCx8Z14PpntdaxCt2hakbQLQ"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@Dostcast",
                title = "Dostcast",
                subtitle = "Candid Hindi podcasts on culture, ideas, science & society",
                language = "hindi",
                channelUrl = "https://www.youtube.com/@Dostcast",
                role = ChannelRole.PODCASTER,
                channelId = "UCpeRzRS1b1NvY4og1huE7jw"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@nikhil.kamath",
                title = "WTF with Nikhil Kamath",
                subtitle = "Long-form debates on tech, economics & society",
                language = "english",
                channelUrl = "https://www.youtube.com/@nikhil.kamath",
                role = ChannelRole.PODCASTER,
                channelId = "UCnC8SAZzQiBGYVSKZ_S3y4Q"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@DwarkeshPatel",
                title = "Dwarkesh Podcast",
                subtitle = "History, science, AI & deep long-form interviews",
                language = "english",
                channelUrl = "https://www.youtube.com/@DwarkeshPatel",
                role = ChannelRole.PODCASTER,
                channelId = "UCXl4i9dYBrFOabk0xGmbkRA"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@lexfridman",
                title = "Lex Fridman Podcast",
                subtitle = "Science, philosophy, history & consciousness talks",
                language = "english",
                channelUrl = "https://www.youtube.com/@lexfridman",
                role = ChannelRole.PODCASTER,
                channelId = "UCSHZKyawb77ixDdsGog4iWA"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@hubermanlab",
                title = "Huberman Lab",
                subtitle = "Neuroscience, focus, sleep & cognition",
                language = "english",
                channelUrl = "https://www.youtube.com/@hubermanlab",
                role = ChannelRole.PODCASTER,
                channelId = "UC2D2CMWXMOVWx7giW1n3LIg"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@philosophizethispodcast",
                title = "Philosophize This!",
                subtitle = "Deep accessible history of world philosophy & thinkers",
                language = "english",
                channelUrl = "https://www.youtube.com/@philosophizethispodcast",
                role = ChannelRole.PODCASTER,
                channelId = "UCjnpuIGovFFUBLG5BeHzTag"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@restishistorypod",
                title = "The Rest Is History",
                subtitle = "Masterful narrative history, civilizations & figures",
                language = "english",
                channelUrl = "https://www.youtube.com/@restishistorypod",
                role = ChannelRole.PODCASTER,
                channelId = "UCUYK0BJZF3yNb2fw1EdAXUQ"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@FallofCivilizations",
                title = "Fall of Civilizations",
                subtitle = "Long-form historical documentaries on ancient empires",
                language = "english",
                channelUrl = "https://www.youtube.com/@FallofCivilizations",
                role = ChannelRole.PODCASTER,
                channelId = "UCT6Y5JJPKe_JDMivpKgVXew"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@seancarroll",
                title = "Sean Carroll's Mindscape",
                subtitle = "Physics, consciousness, philosophy & complexity science",
                language = "english",
                channelUrl = "https://www.youtube.com/@seancarroll",
                role = ChannelRole.PODCASTER,
                channelId = "UCRhV1rWIpm_pU19bBm_2RXw"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@ThinkSchool",
                title = "Think School",
                subtitle = "Indian history, geopolitics & structural case studies",
                language = "english",
                channelUrl = "https://www.youtube.com/@ThinkSchool",
                role = ChannelRole.PODCASTER,
                channelId = "UCKZozRVHRYsYHGEyNKuhhdA"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@Vox",
                title = "Vox",
                subtitle = "Deep-dive audio explainers & essays",
                language = "english",
                channelUrl = "https://www.youtube.com/@Vox",
                role = ChannelRole.PODCASTER,
                channelId = "UCLXo7UDZvByw2ixzpQCufnA"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@kurzgesagt",
                title = "Kurzgesagt",
                subtitle = "Philosophy, cosmos & big-picture science",
                language = "english",
                channelUrl = "https://www.youtube.com/@kurzgesagt",
                role = ChannelRole.PODCASTER,
                channelId = "UCsXVk37bltHxD1rDPwtNM8Q"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@SansadTV",
                title = "Sansad TV Documentaries",
                subtitle = "Constitutional history, heritage & policy documentaries",
                language = "hindi",
                channelUrl = "https://www.youtube.com/@SansadTV",
                role = ChannelRole.PODCASTER,
                channelId = "UCISgnSNwqQ2i8lhCun3KtQg"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@SahityaTak",
                title = "Sahitya Tak",
                subtitle = "Hindi literature, authors, poetry & classic book talks",
                language = "hindi",
                channelUrl = "https://www.youtube.com/@SahityaTak",
                role = ChannelRole.PODCASTER,
                channelId = "UC6c1617Hv9xPoV2XFiA7gGw"
            ),
            // Osho & Contemplative Discourse Channels
            CuratedSpokenChannel(
                channelHandleOrId = "@OSHOInternational",
                title = "OSHO International",
                subtitle = "Original English talks on meditation, awareness & Zen",
                language = "english",
                channelUrl = "https://www.youtube.com/@OSHOInternational",
                role = ChannelRole.DISCOURSE,
                channelId = "UCS0s6BFzIcvC2gTH52_vBEA"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@OSHOHindi",
                title = "OSHO Hindi",
                subtitle = "Original Hindi discourses on Dhyan, Gita & Ashtavakra",
                language = "hindi",
                channelUrl = "https://www.youtube.com/@OSHOHindi",
                role = ChannelRole.DISCOURSE,
                channelId = "UC6Qv9cHXwzTTAczQud_6WzA"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@VedantaNY",
                title = "Vedanta Society of New York",
                subtitle = "Swami Sarvapriyananda lectures on Advaita & Upanishads",
                language = "english",
                channelUrl = "https://www.youtube.com/@VedantaNY",
                role = ChannelRole.DISCOURSE,
                channelId = "UCZOKv_xnTzyLD9RJmbBUV9Q"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@dr.michaelsugrue",
                title = "Prof. Michael Sugrue",
                subtitle = "University lectures on Plato, Marcus Aurelius & classics",
                language = "english",
                channelUrl = "https://www.youtube.com/@dr.michaelsugrue",
                role = ChannelRole.DISCOURSE,
                channelId = "UCFaYLR_1aryjfB7hLrKGRaQ"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@academyofideas",
                title = "Academy of Ideas",
                subtitle = "Carl Jung, Nietzsche, Dostoevsky & depth psychology essays",
                language = "english",
                channelUrl = "https://www.youtube.com/@academyofideas",
                role = ChannelRole.DISCOURSE,
                channelId = "UCiRiQGCHGjDLT9FQXFW0I3A"
            ),
            // Dedicated Unabridged Audiobook Channels
            CuratedSpokenChannel(
                channelHandleOrId = "@GreatestAudioBooks",
                title = "Greatest AudioBooks",
                subtitle = "Unabridged classic literature & philosophy",
                language = "english",
                channelUrl = "https://www.youtube.com/@GreatestAudioBooks",
                role = ChannelRole.AUDIOBOOK,
                channelId = "UCf099SXtegD4kv9-M3GIgnw"
            ),
            CuratedSpokenChannel(
                channelHandleOrId = "@LibriVoxAudiobooks",
                title = "LibriVox Audiobooks",
                subtitle = "Public-domain unabridged classic literature readings",
                language = "english",
                channelUrl = "https://www.youtube.com/@LibriVoxAudiobooks",
                role = ChannelRole.AUDIOBOOK,
                channelId = "UCsHiFXTYJrc6ZKK_HJMX6jA"
            )
        )

        private val CURATED_HANDLE_SET: Set<String> by lazy {
            CURATED_CHANNELS.flatMap {
                listOfNotNull(it.channelHandleOrId.lowercase(), it.channelId.takeIf { id -> id.isNotBlank() }?.lowercase())
            }.toSet()
        }

        private val CURATED_ROLE_BY_HANDLE: Map<String, ChannelRole> by lazy {
            buildMap {
                CURATED_CHANNELS.forEach { ch ->
                    put(ch.channelHandleOrId.lowercase(), ch.role)
                    if (ch.channelId.isNotBlank()) put(ch.channelId.lowercase(), ch.role)
                }
            }
        }

        private val CURATED_UCID_BY_HANDLE: Map<String, String> by lazy {
            CURATED_CHANNELS.mapNotNull { ch ->
                ch.channelId.takeIf { it.startsWith("UC") && it.length == 24 }
                    ?.let { ch.channelHandleOrId.lowercase() to it }
            }.toMap()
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
                    (lang == "all" || lang == "channels" || lang == "browse" || cur.language.equals(lang, true))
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

        val CURATED_AUDIOBOOKS = listOf(
            CuratedAudiobookEntry(
                id = "meditations_en",
                title = "Meditations — Marcus Aurelius (Unabridged)",
                authorOrChannel = "Marcus Aurelius • Full Classic Audiobook",
                language = "english",
                query = "meditations marcus aurelius full audiobook unabridged"
            ),
            CuratedAudiobookEntry(
                id = "crime_punishment_en",
                title = "Crime and Punishment — Fyodor Dostoevsky",
                authorOrChannel = "Fyodor Dostoevsky • Full Audiobook",
                language = "english",
                query = "crime and punishment dostoevsky full audiobook unabridged"
            ),
            CuratedAudiobookEntry(
                id = "siddhartha_en",
                title = "Siddhartha — Hermann Hesse (Unabridged)",
                authorOrChannel = "Hermann Hesse • Classic Fiction",
                language = "english",
                query = "siddhartha hermann hesse full audiobook unabridged"
            ),
            CuratedAudiobookEntry(
                id = "mans_search_meaning_en",
                title = "Man's Search for Meaning — Viktor Frankl",
                authorOrChannel = "Viktor Frankl • Full Classic Book",
                language = "english",
                query = "man's search for meaning viktor frankl full audiobook"
            ),
            CuratedAudiobookEntry(
                id = "godaan_hi",
                title = "Godaan — Munshi Premchand (Hindi)",
                authorOrChannel = "Munshi Premchand • Classic Sahitya Audiobook",
                language = "hindi",
                query = "munshi premchand godaan full audiobook hindi"
            ),
            CuratedAudiobookEntry(
                id = "raja_yoga_hi",
                title = "Raja Yoga & Karma Yoga — Swami Vivekananda",
                authorOrChannel = "Swami Vivekananda • Classic Hindi Edition",
                language = "hindi",
                query = "swami vivekananda karma yoga full audiobook hindi"
            ),
            CuratedAudiobookEntry(
                id = "rashmirathi_hi",
                title = "Rashmirathi — Ramdhari Singh Dinkar (Hindi)",
                authorOrChannel = "Ramdhari Singh Dinkar • Epic Poetry",
                language = "hindi",
                query = "ramdhari singh dinkar rashmirathi full audiobook hindi"
            ),
            CuratedAudiobookEntry(
                id = "gita_hi",
                title = "Shrimad Bhagavad Gita (Complete Hindi)",
                authorOrChannel = "Complete Hindi Classic Reading",
                language = "hindi",
                query = "bhagavad gita complete unabridged audiobook hindi"
            ),
            CuratedAudiobookEntry(
                id = "orwell_1984_en",
                title = "1984 — George Orwell (Unabridged)",
                authorOrChannel = "George Orwell • Classic Literature",
                language = "english",
                query = "1984 george orwell full audiobook unabridged"
            ),
            CuratedAudiobookEntry(
                id = "art_of_war_en",
                title = "The Art of War — Sun Tzu (Unabridged)",
                authorOrChannel = "Sun Tzu • Classic Translation",
                language = "english",
                query = "the art of war sun tzu full audiobook unabridged"
            ),
            CuratedAudiobookEntry(
                id = "ashtavakra_hi",
                title = "Ashtavakra Gita (Unabridged Hindi)",
                authorOrChannel = "Advaita Classic Reading",
                language = "hindi",
                query = "ashtavakra gita full audiobook hindi"
            ),
            CuratedAudiobookEntry(
                id = "gita_en",
                title = "Bhagavad Gita (Unabridged English)",
                authorOrChannel = "Complete Classic Edition",
                language = "english",
                query = "bhagavad gita full audiobook english unabridged"
            )
        )

        fun curatedAudiobooksForLanguage(language: String): List<DiscourseSeries> {
            val lang = language.lowercase()
            val filtered = CURATED_AUDIOBOOKS.filter { entry ->
                lang == "all" || lang == "audiobooks" || entry.language.equals(lang, true)
            }
            // Interleave Hindi and English entries neatly when viewing All
            val ordered = if (lang == "all" || lang == "audiobooks") {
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
                    channelName = entry.authorOrChannel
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
            if (stream.audioTrackType == AudioTrackType.DUBBED ||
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

            val isDescriptive = stream.audioTrackType == AudioTrackType.DESCRIPTIVE ||
                trackIdSuffix == "2" ||
                nameLower.contains("descriptive")
            val isDubbed = !isDescriptive && (
                stream.audioTrackType == AudioTrackType.DUBBED ||
                    trackIdSuffix == "3" ||
                    isAutoGen ||
                    hasDubbedXtag ||
                    nameLower.contains("dubbed")
                )
            val isAutoDubbed = isDubbed && (isAutoGen || nameLower.contains("auto"))
            val isExplicitOriginal = !isDubbed && !isDescriptive && (
                stream.audioTrackType == AudioTrackType.ORIGINAL ||
                    trackIdSuffix == "4" ||
                    hasOrigXtag ||
                    nameLower.contains("original")
                )
            val isSecondary = !isDubbed && !isDescriptive && !isExplicitOriginal &&
                (stream.audioTrackType == AudioTrackType.SECONDARY || trackIdSuffix == "1")

            val xtagLang = Regex("lang(?:%3d|=)([a-z]{2,3})").find(urlLower)?.groupValues?.getOrNull(1)
            val idLang = stream.audioTrackId
                ?.substringBefore('.')
                ?.substringBefore('-')
                ?.lowercase(Locale.ENGLISH)
                ?.takeIf { it.length in 2..3 && it.all(Char::isLetter) }
            val localeLang = stream.audioLocale?.language
                ?.lowercase(Locale.ENGLISH)
                ?.takeIf { it.isNotBlank() && it != "und" }
            val lang = localeLang ?: idLang ?: xtagLang ?: "orig"

            val tier = when {
                isExplicitOriginal -> 0
                !isDubbed && !isDescriptive && !isSecondary -> 1
                isSecondary -> 2
                isDubbed && !isAutoDubbed -> 3
                isAutoDubbed -> 4
                else -> 5
            }
            val kind = when (tier) {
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
                tier = tier
            )
        }

        private data class TrackMeta(
            val trackKey: String,
            val languageCode: String,
            val isOriginal: Boolean,
            val isAutoDubbed: Boolean,
            val isDubbed: Boolean,
            val isDescriptive: Boolean,
            val tier: Int
        )

        private fun pickStreamQuality(pool: List<AudioStream>, dataSaver: Boolean): AudioStream? {
            if (pool.isEmpty()) return null
            if (dataSaver) {
                val efficient = pool
                    .filter { it.averageBitrate in 48_000..145_000 }
                    .sortedByDescending { it.format?.suffix.equals("m4a", ignoreCase = true) }
                    .maxByOrNull { it.averageBitrate }
                if (efficient != null) return efficient
                return pool.minByOrNull { it.averageBitrate.coerceAtLeast(1) }
            }
            // Prefer voice-optimal 96-165 kbps streams (M4A itag 140 / Opus itag 251): transparent
            // spoken clarity at ~50% fewer bytes per packet than 256+ kbps for faster seeks.
            val voiceOptimal = pool.filter { it.averageBitrate in 96_000..165_000 }
            if (voiceOptimal.isNotEmpty()) {
                val optM4a = voiceOptimal.filter { it.format?.suffix.equals("m4a", ignoreCase = true) }
                    .maxByOrNull { it.averageBitrate }
                val optOpus = voiceOptimal.filter {
                    it.format?.suffix.equals("webm", ignoreCase = true) ||
                        it.format?.name?.contains("opus", ignoreCase = true) == true
                }.maxByOrNull { it.averageBitrate }
                return optM4a ?: optOpus ?: voiceOptimal.maxByOrNull { it.averageBitrate }
            }
            val m4a = pool.filter { it.format?.suffix.equals("m4a", ignoreCase = true) }
                .maxByOrNull { it.averageBitrate }
            val opus = pool.filter {
                it.format?.suffix.equals("webm", ignoreCase = true) ||
                    it.format?.name?.contains("opus", ignoreCase = true) == true
            }.maxByOrNull { it.averageBitrate }
            return m4a ?: opus ?: pool.maxByOrNull { it.averageBitrate }
        }

        internal fun extractAudioTrackOptions(
            streams: List<AudioStream>,
            dataSaver: Boolean = false,
            durationMs: Long = 0L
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
                    val langDisplay = if (meta.languageCode != "orig") {
                        Locale.forLanguageTag(meta.languageCode)
                            .getDisplayLanguage(Locale.ENGLISH)
                            .takeIf { it.isNotBlank() && !it.equals(meta.languageCode, ignoreCase = true) }
                            ?.replaceFirstChar { it.uppercase() }
                            ?: meta.languageCode.uppercase(Locale.ENGLISH)
                    } else {
                        chosen.audioTrackName
                            ?.replace(Regex("\\s*\\(.*?\\)"), "")
                            ?.replace("original", "", ignoreCase = true)
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?: "Original"
                    }
                    val label = when {
                        meta.isOriginal && meta.languageCode == "orig" -> "Original Audio"
                        meta.isOriginal -> "$langDisplay (Original)"
                        meta.isAutoDubbed -> "$langDisplay (AI Dubbed)"
                        meta.isDescriptive -> "$langDisplay (Descriptive)"
                        meta.isDubbed -> "$langDisplay (Dubbed)"
                        else -> langDisplay
                    }
                    val codeBadge = if (meta.languageCode == "orig") {
                        "ORIG"
                    } else {
                        meta.languageCode.uppercase(Locale.ENGLISH)
                    }
                    val shortBadge = when {
                        meta.isOriginal -> "$codeBadge · Orig"
                        meta.isDubbed -> "$codeBadge · Dub"
                        meta.isDescriptive -> "$codeBadge · AD"
                        else -> codeBadge
                    }
                    val suffix = chosen.format?.suffix?.lowercase()
                    val mimeType = when (suffix) {
                        "webm" -> "audio/webm"
                        "mp3" -> "audio/mpeg"
                        else -> "audio/mp4"
                    }
                    val codecs = chosen.codec?.takeIf { it.isNotBlank() } ?: if (mimeType == "audio/webm") "opus" else "mp4a.40.2"
                    val bitrateBps = chosen.averageBitrate.takeIf { it > 0 }
                        ?: chosen.bitrate.takeIf { it > 0 }
                        ?: 128_000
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
                        durationMs = durationMs
                    )
                }.let { YouTubeStreamResolver.prioritizeOriginalAudioTracks(it) }
        }

        internal fun filterOriginalAudioStreams(streams: List<AudioStream>): List<AudioStream> {
            val playable = streams.filter { !it.content.isNullOrBlank() }
            if (playable.isEmpty()) return emptyList()
            val withMeta = playable.map { it to parseTrackMetadata(it) }
            val minTier = withMeta.minOf { it.second.tier }
            if (minTier <= 2) {
                return withMeta.filter { it.second.tier == minTier }.map { it.first }
            }
            val fallbackEnOrHi = withMeta.filter {
                it.second.languageCode == "en" || it.second.languageCode == "hi"
            }.map { it.first }
            return fallbackEnOrHi.ifEmpty { playable }
        }

        internal fun pickBestAudioStream(
            streams: List<AudioStream>,
            dataSaver: Boolean = false
        ): AudioStream? {
            return pickStreamQuality(filterOriginalAudioStreams(streams), dataSaver)
        }

        internal fun extractVideoTrackOptions(
            videoOnlyStreams: List<VideoStream>,
            durationMs: Long = 0L
        ): List<VideoTrackOption> {
            val valid = videoOnlyStreams.filter { vs ->
                !vs.content.isNullOrBlank() &&
                    vs.height in 240..1080 &&
                    vs.initStart >= 0 &&
                    vs.initEnd > vs.initStart &&
                    vs.indexStart > vs.initEnd &&
                    vs.indexEnd > vs.indexStart
            }
            if (valid.isEmpty()) return emptyList()

            val byHeight = valid.groupBy { it.height }
            val picked = byHeight.keys.sorted().mapNotNull { h ->
                val pool = byHeight[h].orEmpty()
                // Prefer H.264/AVC (mp4/avc1) for smooth hardware decoding & rapid keyframe seeking
                val avc = pool.filter {
                    val fmt = it.format?.suffix?.lowercase()
                    val cdc = it.codec?.lowercase().orEmpty()
                    fmt == "mp4" || fmt == "m4v" || cdc.startsWith("avc") || cdc.contains("h264")
                }.maxByOrNull { it.fps * 10_000_000L + it.bitrate }
                val best = avc ?: pool.maxByOrNull { it.bitrate } ?: return@mapNotNull null

                val codecStr = best.codec?.takeIf { it.isNotBlank() } ?: "avc1.4d401f"
                val isWebm = best.format?.suffix.equals("webm", ignoreCase = true) ||
                    codecStr.startsWith("vp", ignoreCase = true) ||
                    codecStr.startsWith("av01", ignoreCase = true)
                val mime = if (isWebm) "video/webm" else "video/mp4"
                val w = if (best.width > 0) best.width else (best.height * 16) / 9
                val fps = best.fps.coerceIn(24, 60)
                val br = best.bitrate.takeIf { it > 0 } ?: when {
                    best.height >= 1080 -> 3_200_000
                    best.height >= 720 -> 1_650_000
                    best.height >= 480 -> 820_000
                    else -> 420_000
                }
                VideoTrackOption(
                    itag = best.itag,
                    resolutionLabel = "${best.height}p",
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
                    durationMs = durationMs
                )
            }
            // Prefer consistent container across ABR ladder so Media3 switches resolutions seamlessly
            val mp4Pool = picked.filter { it.mimeType == "video/mp4" }
            val webmPool = picked.filter { it.mimeType == "video/webm" }
            return if (mp4Pool.size >= webmPool.size && mp4Pool.isNotEmpty()) mp4Pool else webmPool.ifEmpty { picked }
        }
    }

    fun warmupInBackground() {
        graphIoScope.launch {
            runCatching { ensureInit() }
        }
    }

    private fun ensureInit() {
        if (initialized) return
        synchronized(this) {
            if (!initialized) {
                NewPipe.init(OkHttpNewPipeDownloader(httpClient))
                initialized = true
            }
        }
    }

    fun getCachedChannelAvatar(handleOrId: String): String? =
        channelAvatarCache[handleOrId]?.first ?: prefs?.getCachedChannelAvatar(handleOrId)

    suspend fun resolveChannelAvatar(
        handleOrId: String,
        fallbackTitle: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = channelAvatarCache[handleOrId]
        if (cached != null && !cached.first.isNullOrBlank() && now - cached.second < CHANNEL_AVATAR_CACHE_TTL_MS) {
            return@withContext cached.first
        }
        val directUrl = runCatching {
            ensureInit()
            val info = ChannelInfo.getInfo(ServiceList.YouTube, handleToChannelUrl(handleOrId))
            info.id?.takeIf { it.startsWith("UC") }?.let { prefs?.setCachedChannelUcId(handleOrId, it) }
            selectCompactThumbnailUrl(info.avatars, 240)?.takeIf { it.isNotBlank() }
        }.getOrNull()

        val resolvedUrl = directUrl ?: runCatching {
            ensureInit()
            val yt = ServiceList.YouTube
            val searchName = fallbackTitle?.takeIf { it.isNotBlank() }
                ?: handleOrId.removePrefix("@").replace(".", " ")
            val qh = yt.searchQHFactory.fromQuery(searchName, listOf("channels"), "")
            val chItem = SearchInfo.getInfo(yt, qh).relatedItems.filterIsInstance<ChannelInfoItem>().firstOrNull()
            selectCompactThumbnailUrl(chItem?.thumbnails, 240)
        }.getOrNull()

        if (!resolvedUrl.isNullOrBlank()) {
            channelAvatarCache[handleOrId] = resolvedUrl to now
            prefs?.setCachedChannelAvatar(handleOrId, resolvedUrl)
        }
        resolvedUrl ?: prefs?.getCachedChannelAvatar(handleOrId)
    }

    suspend fun resolveChannelHandleForQuery(creatorName: String): String? = withContext(Dispatchers.IO) {
        val clean = creatorName.trim()
        if (clean.length < 2) return@withContext null
        val normTarget = clean.lowercase().replace(Regex("[^a-z0-9]"), "")
        CURATED_CHANNELS.firstOrNull { cur ->
            val hNorm = cur.channelHandleOrId.removePrefix("@").lowercase().replace(Regex("[^a-z0-9]"), "")
            val tNorm = cur.title.lowercase().replace(Regex("[^a-z0-9]"), "")
            hNorm == normTarget || tNorm == normTarget || tNorm.contains(normTarget) || normTarget.contains(hNorm)
        }?.let { return@withContext it.channelHandleOrId }

        runCatching {
            dao?.searchDiscoveredChannels(clean, 5)?.firstOrNull { dc ->
                val dn = dc.channelName.lowercase().replace(Regex("[^a-z0-9]"), "")
                val hn = dc.channelHandle.removePrefix("@").lowercase().replace(Regex("[^a-z0-9]"), "")
                dn == normTarget || hn == normTarget || dn.contains(normTarget) || normTarget.contains(dn)
            }?.channelHandle
        }.getOrNull()?.let { return@withContext it }

        networkGate.withPermit {
            runCatching {
                ensureInit()
                val yt = ServiceList.YouTube
                val qh = yt.searchQHFactory.fromQuery(clean, listOf("channels"), "")
                val ch = SearchInfo.getInfo(yt, qh).relatedItems.filterIsInstance<ChannelInfoItem>()
                    .firstOrNull { item ->
                        val itemNorm = item.name.orEmpty().lowercase().replace(Regex("[^a-z0-9]"), "")
                        itemNorm.isNotBlank() && (itemNorm == normTarget || itemNorm.contains(normTarget) || normTarget.contains(itemNorm))
                    }
                    ?: SearchInfo.getInfo(yt, qh).relatedItems.filterIsInstance<ChannelInfoItem>().firstOrNull()
                extractChannelHandle(ch?.url)
            }.getOrNull()
        }
    }

    suspend fun searchSpokenEpisodesForCreator(
        creatorName: String,
        channelHandle: String? = null,
        excludeSlugs: Set<String> = emptySet(),
        limit: Int = 14
    ): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        val clean = creatorName.trim()
        if (clean.length < 2) return@withContext emptyList()
        val normTarget = clean.lowercase().replace(Regex("[^a-z0-9]"), "")
        val cleanHandle = channelHandle?.trim()?.removePrefix("ytch:")?.takeIf { it.isNotBlank() }
        val handleNorm = cleanHandle?.removePrefix("@")?.lowercase()?.replace(Regex("[^a-z0-9]"), "")
        networkGate.withPermit {
            runCatching {
                ensureInit()
                val yt = ServiceList.YouTube
                val qh = yt.searchQHFactory.fromQuery("$clean full podcast talk", listOf("videos"), "")
                SearchInfo.getInfo(yt, qh).relatedItems
                    .filterIsInstance<StreamInfoItem>()
                    .filter { item ->
                        if (item.isShortFormContent || item.duration in 1L..59L) return@filter false
                        val title = item.name.orEmpty()
                        val uploader = item.uploaderName.orEmpty()
                        if (looksLikeMusicPublic(title, uploader)) return@filter false
                        val itemHandle = extractChannelHandle(item.uploaderUrl)
                        val itemHandleNorm = itemHandle?.removePrefix("@")?.lowercase()?.replace(Regex("[^a-z0-9]"), "")
                        val uploaderNorm = uploader.lowercase().replace(Regex("[^a-z0-9]"), "")
                        val matchesCreator = (!handleNorm.isNullOrBlank() && itemHandleNorm == handleNorm) ||
                            (normTarget.length >= 4 && (uploaderNorm == normTarget || uploaderNorm.contains(normTarget) || normTarget.contains(uploaderNorm)))
                        matchesCreator
                    }
                    .mapIndexedNotNull { idx, item ->
                        val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                        val slug = "ytv:$vid"
                        if (slug in excludeSlugs) return@mapIndexedNotNull null
                        val durMs = item.duration.coerceAtLeast(0L) * 1000L
                        val itemHandle = extractChannelHandle(item.uploaderUrl) ?: cleanHandle
                        val uploaderName = item.uploaderName?.takeIf { it.isNotBlank() } ?: clean
                        val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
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
                            channelAvatarUrl = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                                ?: itemHandle?.let { getCachedChannelAvatar(it) },
                            creatorHandle = itemHandle.orEmpty()
                        )
                    }
                    .distinctBy { it.slug }
                    .take(limit)
            }.getOrDefault(emptyList())
        }
    }

    private val networkGate = Semaphore(6)

    fun hasWarmStream(videoIdOrSlug: String, dataSaver: Boolean = false): Boolean {
        val videoId = extractVideoId(videoIdOrSlug)
            ?: videoIdOrSlug.removePrefix("ytv_t:").removePrefix("ytv_orig:").removePrefix("ytv:")
                .removePrefix("ytc_ep:").substringBefore(":")
        val cacheKey = "${videoId}_tracks_${if (dataSaver) "ds" else "hq"}"
        val cached = audioTracksCache[cacheKey]
        return cached != null && System.currentTimeMillis() < cached.second && cached.first.isNotEmpty()
    }

    private suspend fun fetchStreamInfoSingleFlight(videoId: String): StreamInfo {
        inFlightStreamInfo[videoId]?.let { existing ->
            return existing.await()
        }
        val created = CompletableDeferred<StreamInfo>()
        val raced = inFlightStreamInfo.putIfAbsent(videoId, created)
        if (raced != null) {
            return raced.await()
        }
        try {
            ensureInit()
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
            cacheAboutFromStreamInfo(videoId, info)
            warmCachesFromStreamInfo(videoId, info)
            created.complete(info)
            return info
        } catch (t: Throwable) {
            created.completeExceptionally(t)
            throw t
        } finally {
            inFlightStreamInfo.remove(videoId, created)
        }
    }

    private fun warmCachesFromStreamInfo(videoId: String, info: StreamInfo) {
        val now = System.currentTimeMillis()
        val totalDurationMs = (info.duration * 1000L).coerceAtLeast(0L)
        val audioRaw = info.audioStreams.orEmpty()
        val videoOpts = extractVideoTrackOptions(info.videoOnlyStreams.orEmpty(), durationMs = totalDurationMs)
        val hqTracks = extractAudioTrackOptions(audioRaw, dataSaver = false, durationMs = totalDurationMs)
        val dsTracks = extractAudioTrackOptions(audioRaw, dataSaver = true, durationMs = totalDurationMs)
        val firstUrl = hqTracks.firstOrNull()?.streamUrl ?: dsTracks.firstOrNull()?.streamUrl
        val realExpiryMs = firstUrl?.let { extractExpireAtMs(it) } ?: (now + STREAM_CACHE_TTL_MS)

        if (hqTracks.isNotEmpty()) {
            audioTracksCache["${videoId}_tracks_hq"] = hqTracks to realExpiryMs
        }
        if (dsTracks.isNotEmpty()) {
            audioTracksCache["${videoId}_tracks_ds"] = dsTracks to realExpiryMs
        }
        if (videoOpts.isNotEmpty()) {
            val vidExp = extractExpireAtMs(videoOpts.first().streamUrl) ?: realExpiryMs
            videoTracksCache[videoId] = videoOpts to vidExp
        }
        val subs = info.subtitles.orEmpty()
        if (subs.isNotEmpty()) {
            videoSubtitlesCache[videoId] = subs
        }
        diskCache?.let { dc ->
            graphIoScope.launch {
                if (hqTracks.isNotEmpty()) {
                    dc.put(
                        "stream_bundle:${videoId}_hq",
                        CachedExtractedStreams(hqTracks, videoOpts, realExpiryMs)
                    )
                }
                if (dsTracks.isNotEmpty()) {
                    dc.put(
                        "stream_bundle:${videoId}_ds",
                        CachedExtractedStreams(dsTracks, videoOpts, realExpiryMs)
                    )
                }
            }
        }
    }

    suspend fun resolveCuratedChannelAvatars(
        channels: List<CuratedSpokenChannel> = CURATED_CHANNELS
    ): Map<String, String?> = coroutineScope {
        channels.map { ch ->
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
        }.awaitAll().toMap()
    }

    fun clearRecommendationCaches() {
        forceRefreshRecsUntilMs = System.currentTimeMillis() + 15_000L
        trendingPodcastCache.clear()
        homeAudiobookCache.clear()
        discoveredChannelsCache.clear()
        kioskTrendingCache = null
    }

    /**
     * Harvests or loads YouTube's live collaborative `relatedItems` graph for a spoken video.
     */
    suspend fun fetchRelatedGraphForVideo(videoIdOrSlug: String): List<YouTubeRelatedEntity> = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(videoIdOrSlug)
            ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
        if (videoId.length < 6) return@withContext emptyList()
        val now = System.currentTimeMillis()
        relatedGraphCache[videoId]?.let { (list, ts) ->
            if (list.isNotEmpty() && now - ts < 12 * 60 * 60 * 1000L) return@withContext list
        }
        val dbExisting = runCatching { dao?.getRelatedEdgesForSources(listOf(videoId), 30).orEmpty() }.getOrDefault(emptyList())
        if (dbExisting.isNotEmpty() && now - dbExisting.maxOf { it.discoveredAt } < 12 * 60 * 60 * 1000L) {
            relatedGraphCache[videoId] = dbExisting to now
            return@withContext dbExisting
        }
        networkGate.withPermit {
            runCatching {
                fetchStreamInfoSingleFlight(videoId)
                relatedGraphCache[videoId]?.first ?: emptyList()
            }.getOrDefault(dbExisting)
        }
    }

    /**
     * Fetches YouTube's live Trending kiosk entries filtered strictly for spoken podcasts/talks (>=6m, non-music).
     */
    suspend fun fetchSpokenKioskTrending(limit: Int = 10): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        kioskTrendingCache?.let { (cached, ts) ->
            if (cached.isNotEmpty() && now - ts < TRENDING_CACHE_TTL_MS) return@withContext cached.take(limit)
        }
        val fetched = networkGate.withPermit {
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
                        val avatar = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                            ?: chHandle?.let { getCachedChannelAvatar(it) }
                        if (!avatar.isNullOrBlank() && !chHandle.isNullOrBlank()) {
                            channelAvatarCache[chHandle] = avatar to now
                            prefs?.setCachedChannelAvatar(chHandle, avatar)
                        }
                        val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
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
                            creatorHandle = chHandle.orEmpty()
                        )
                    }
            }.getOrDefault(emptyList())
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

    private fun formatCompactSubscribers(count: Long): String = when {
        count >= 1_000_000L -> String.format(Locale.ENGLISH, "%.1fM subs", count / 1_000_000.0)
        count >= 1_000L -> "${count / 1_000L}K subs"
        else -> ""
    }

    /**
     * Discovers high-authority spoken YouTube channels dynamically from user interest, creator adjacency,
     * and podcast topic queries without hardcoding channel names.
     */
    suspend fun discoverSpokenChannels(
        topicQueries: List<String>,
        languageFilter: String,
        variationSeed: Int = 0,
        limit: Int = 12
    ): List<DiscourseSeries> = withContext(Dispatchers.IO) {
        val cleanQueries = topicQueries.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(4)
        if (cleanQueries.isEmpty()) return@withContext emptyList()
        val now = System.currentTimeMillis()
        val cacheKey = "${languageFilter.lowercase()}_v${variationSeed % 4}_${cleanQueries.joinToString("|").lowercase()}"
        discoveredChannelsCache[cacheKey]?.let { (list, ts) ->
            if (list.isNotEmpty() && now - ts < HOME_BOOKS_CACHE_TTL_MS) return@withContext list.take(limit)
        }
        val scoredDiscovered = coroutineScope {
            cleanQueries.map { q ->
                async {
                    networkGate.withPermit {
                        runCatching {
                            ensureInit()
                            val yt = ServiceList.YouTube
                            val hasPodcastWord = q.contains("podcast", true) || q.contains("interview", true) || q.contains("show", true)
                            val effQ = when {
                                languageFilter.equals("hindi", true) && !q.contains("hindi", true) ->
                                    if (hasPodcastWord) "$q hindi" else "$q hindi podcast"
                                hasPodcastWord -> q
                                else -> "$q podcast"
                            }
                            val qh = yt.searchQHFactory.fromQuery(effQ, listOf("channels"), "")
                            SearchInfo.getInfo(yt, qh).relatedItems
                                .filterIsInstance<ChannelInfoItem>()
                                .filter { ch ->
                                    val name = ch.name?.trim().orEmpty()
                                    val chHandle = extractChannelHandle(ch.url)
                                    val role = channelRoleForHandle(chHandle)
                                    val curated = isCuratedHandle(chHandle)
                                    name.isNotBlank() &&
                                        role != ChannelRole.AUDIOBOOK &&
                                        role != ChannelRole.DISCOURSE &&
                                        !com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned(name) &&
                                        !name.contains("audiobook", ignoreCase = true) &&
                                        !com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                                            title = name,
                                            uploader = name,
                                            episodeCount = 4,
                                            isTrustedTier0 = curated
                                        ).let { it.isHindiDiscourseClutter || !it.isClean || it.verdict == com.oshostream.app.data.local.PurityVerdict.CLEAN_BOOK } &&
                                        // Authority gate: prefer established channels (>= 25K subs when count is exposed)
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
                                    val langTag = if (languageFilter.equals("hindi", true) ||
                                        detectSpokenLanguageHint(ch.name.orEmpty()) == "hindi"
                                    ) "Hindi" else "English"
                                    val metaLabel = if (subsText.isNotBlank()) "$langTag • $subsText" else "$langTag Podcast"
                                    ch.subscriberCount to DiscourseSeries(
                                        slug = "ytch:$handle",
                                        title = ch.name ?: handle,
                                        language = metaLabel,
                                        episodeCount = 0,
                                        imageUrl = thumb,
                                        sourceType = ContentSource.YOUTUBE_CHANNEL,
                                        channelId = handle,
                                        channelName = ch.name
                                    )
                                }
                        }.getOrDefault(emptyList())
                    }
                }
            }.awaitAll().flatten()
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
        today: LocalDate = LocalDate.now()
    ): List<DiscourseEpisode> {
        val cleanXml = xmlText.trim()
        if (cleanXml.isBlank()) return emptyList()
        return runCatching {
            val dbf = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val doc = dbf.newDocumentBuilder().parse(org.xml.sax.InputSource(java.io.StringReader(cleanXml)))
            val root = doc.documentElement
            fun firstDirectText(el: org.w3c.dom.Element, tag: String): String {
                val nodes = el.getElementsByTagName(tag)
                if (nodes.length == 0) return ""
                return nodes.item(0)?.textContent?.trim().orEmpty()
            }
            val feedTitle = run {
                val children = root.childNodes
                var out = ""
                for (i in 0 until children.length) {
                    val n = children.item(i)
                    if (n is org.w3c.dom.Element && n.tagName.equals("title", true)) {
                        out = n.textContent?.trim().orEmpty()
                        break
                    }
                }
                out.ifBlank { fallbackChannelTitle }
            }
            val entryNodes = root.getElementsByTagName("entry")
            val out = mutableListOf<DiscourseEpisode>()
            for (i in 0 until minOf(entryNodes.length, 15)) {
                val entry = entryNodes.item(i) as? org.w3c.dom.Element ?: continue
                val rawVid = firstDirectText(entry, "yt:videoId")
                val vid = if (rawVid.length == 11) rawVid else {
                    val linkNodes = entry.getElementsByTagName("link")
                    var found: String? = null
                    for (j in 0 until linkNodes.length) {
                        val href = (linkNodes.item(j) as? org.w3c.dom.Element)?.getAttribute("href").orEmpty()
                        found = extractVideoId(href)
                        if (found != null) break
                    }
                    found ?: continue
                }
                val rawTitle = firstDirectText(entry, "title")
                if (rawTitle.isBlank()) continue
                if (looksLikeMusic(rawTitle, feedTitle)) continue
                val publishedRaw = firstDirectText(entry, "published")
                val desc = firstDirectText(entry, "media:description")
                var viewCount = 0L
                val statsNodes = entry.getElementsByTagName("media:statistics")
                if (statsNodes.length > 0) {
                    val statsEl = statsNodes.item(0) as? org.w3c.dom.Element
                    viewCount = statsEl?.getAttribute("views")?.trim()?.toLongOrNull() ?: 0L
                }
                val publishedDisplay = runCatching {
                    val iso = publishedRaw.take(10)
                    LocalDate.parse(iso).format(displayDateFormatter)
                }.getOrDefault(publishedRaw)
                out += DiscourseEpisode(
                    slug = "ytv:$vid",
                    seriesSlug = "ytch:$handle",
                    seriesTitle = feedTitle,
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
                    viewCount = viewCount
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private suspend fun fetchRssFeedXml(rssUrl: String): String? = withContext(Dispatchers.IO) {
        networkGate.withPermit {
            runCatching {
                val req = okhttp3.Request.Builder()
                    .url(rssUrl)
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.string() else null
                }
            }.getOrNull()
        }
    }

    /**
     * Fetches latest channel drops rapidly:
     * - For PODCASTER channels with a 24-char UC... ID, fetches playlist_id=UULF... (15 newest long-form
     *   uploads without Shorts) and parses <published> + <media:statistics views="..."/> directly from XML.
     * - Falls back to channel_id=UC... if UULF returns empty, then ChannelTabs if needed.
     */
    suspend fun fetchChannelFeedViaRss(
        channelHandles: List<String>,
        perChannel: Int = 3
    ): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        if (channelHandles.isEmpty()) return@withContext emptyList()
        val now = System.currentTimeMillis()
        val tasks = channelHandles.distinct().take(16).map { handle ->
            async {
                val cached = channelEpisodesCache[handle]
                if (cached != null && now - cached.second < CHANNEL_EPISODES_CACHE_TTL_MS) {
                    return@async cached.first.take(perChannel)
                }
                diskCache?.getIfFresh<List<DiscourseEpisode>>("ch_eps:$handle", CHANNEL_EPISODES_CACHE_TTL_MS)
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { diskHit ->
                        channelEpisodesCache[handle] = diskHit to now
                        return@async diskHit.take(perChannel)
                    }
                val ucId = resolveCuratedUcId(handle) ?: prefs?.getCachedChannelUcId(handle)
                val role = channelRoleForHandle(handle)
                if (!ucId.isNullOrBlank()) {
                    val avatar = getCachedChannelAvatar(handle)
                    val uulfUrl = if (role == ChannelRole.PODCASTER) {
                        uulfPlaylistIdForUcId(ucId)?.let { "https://www.youtube.com/feeds/videos.xml?playlist_id=$it" }
                    } else null
                    val fallbackUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$ucId"
                    val primaryXml = if (!uulfUrl.isNullOrBlank()) fetchRssFeedXml(uulfUrl) else null
                    var xmlEpisodes = if (!primaryXml.isNullOrBlank()) {
                        parseYoutubeAtomXml(primaryXml, handle, handle, avatar)
                    } else emptyList()
                    if (xmlEpisodes.isEmpty()) {
                        val fbXml = fetchRssFeedXml(fallbackUrl)
                        if (!fbXml.isNullOrBlank()) {
                            xmlEpisodes = parseYoutubeAtomXml(fbXml, handle, handle, avatar)
                        }
                    }
                    // Merge any cached episode durations already known in Room so UI shows duration cleanly
                    val enriched = xmlEpisodes.map { ep ->
                        val cachedEp = runCatching { dao?.getEpisodeCacheBySlug(ep.slug) }.getOrNull()
                        if (cachedEp != null && cachedEp.durationMs > 0L) {
                            ep.copy(
                                durationMs = cachedEp.durationMs,
                                durationText = formatMsText(cachedEp.durationMs)
                            )
                        } else ep
                    }.filter { ep ->
                        !looksLikeMusic(ep.title, ep.seriesTitle) &&
                            (ep.durationMs <= 0L || ep.durationMs >= MIN_SPOKEN_SECONDS * 1000L)
                    }
                    if (enriched.isNotEmpty()) {
                        channelEpisodesCache[handle] = enriched to now
                        diskCache?.put("ch_eps:$handle", enriched)
                        return@async enriched.take(perChannel)
                    }
                }
                fetchChannelRecentEpisodes(listOf(handle), perChannel = perChannel)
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
        forceRefresh: Boolean = false
    ): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        val normalizedTopics = topicQueries.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct().take(2)
        val cacheKey = "${languageFilter.lowercase()}_v${variationSeed % 4}_${normalizedTopics.joinToString("+").ifBlank { "default" }}"
        val now = System.currentTimeMillis()
        if (!forceRefresh && now >= forceRefreshRecsUntilMs) {
            trendingPodcastCache[cacheKey]?.let { (list, ts) ->
                if (list.isNotEmpty() && now - ts < TRENDING_CACHE_TTL_MS) {
                    return@withContext list
                }
            }
            diskCache?.getIfFresh<List<DiscourseEpisode>>("trend_pod:$cacheKey", TRENDING_CACHE_TTL_MS)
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
        val enEditorialSeeds = listOf(
            "dwarkesh patel podcast full episode $currentYear",
            "lex fridman podcast latest full conversation $currentYear",
            "huberman lab podcast latest full episode $currentYear",
            "philosophize this philosophy history podcast $currentYear",
            "fall of civilizations podcast documentary full episode",
            "the rest is history podcast full episode $currentYear",
            "sean carroll mindscape podcast conversation $currentYear"
        )
        val hiEditorialSeeds = listOf(
            "lallantop baithak kitabwala hindi interview latest $currentYear",
            "dostcast hindi podcast full episode $currentYear",
            "khabargaon hindi podcast conversation latest $currentYear",
            "nikhil kamath wtf podcast full episode $currentYear",
            "syllabuswithrohit philosophy book podcast hindi $currentYear",
            "sansad tv documentary history heritage india hindi"
        )
        val queries = buildList {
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
        }.distinct().take(4)

        val baselineHandles = CURATED_CHANNELS
            .filter {
                it.role == ChannelRole.PODCASTER &&
                    (langKey == "all" || langKey == "channels" || it.language.equals(langKey, true))
            }
            .map { it.channelHandleOrId }
        val cleanDiscoveredHandles = discoveredHandles.filter { h ->
            val r = channelRoleForHandle(h)
            r != ChannelRole.AUDIOBOOK && r != ChannelRole.DISCOURSE
        }
        val targetHandles = (baselineHandles + cleanDiscoveredHandles).distinct().take(12)

        val scoredCandidates = mutableListOf<Pair<Double, DiscourseEpisode>>()
        relatedGraphEpisodes
            .filter { ep ->
                val role = channelRoleForHandle(ep.creatorHandle.ifBlank { ep.language })
                com.oshostream.app.data.local.SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)
            }
            .forEachIndexed { idx, ep ->
                scoredCandidates.add((13.5 - idx * 0.35) to ep)
            }
        coroutineScope {
            val searchTasks = queries.map { q ->
                async {
                    networkGate.withPermit {
                        runCatching {
                            ensureInit()
                            val yt = ServiceList.YouTube
                            val qh = yt.searchQHFactory.fromQuery(q, listOf("videos"), "")
                            val info = SearchInfo.getInfo(yt, qh)
                            discoverySearchCursors["${langKey}:$q"] = info.nextPage
                            info.relatedItems.filterIsInstance<StreamInfoItem>()
                                .filter {
                                    val title = it.name.orEmpty()
                                    val uploader = it.uploaderName.orEmpty()
                                    val h = extractChannelHandle(it.uploaderUrl)
                                    val role = channelRoleForHandle(h)
                                    val curatedHit = role == ChannelRole.PODCASTER
                                    !it.isShortFormContent &&
                                        role != ChannelRole.AUDIOBOOK &&
                                        role != ChannelRole.DISCOURSE &&
                                        !com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned("$title $uploader") &&
                                        !title.contains("full audiobook", ignoreCase = true) &&
                                        !title.contains("unabridged", ignoreCase = true) &&
                                        it.duration >= MIN_PODCAST_DISCOVERY_SECONDS &&
                                        (it.viewCount <= 0L || it.viewCount >= 3_500L) &&
                                        !isSlopOrClickbait(title, uploader, it.duration, isTrustedTier0 = curatedHit)
                                }
                                .take(12)
                                .mapIndexedNotNull { idx, item ->
                                    val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                                    val durMs = item.duration.coerceAtLeast(0L) * 1000L
                                    val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                                        ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                                    val chHandle = extractChannelHandle(item.uploaderUrl)
                                    val uploaderAvatar = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                                        ?: chHandle?.let { normalizeMediaUrl(getCachedChannelAvatar(it)) }
                                    if (!uploaderAvatar.isNullOrBlank() && !chHandle.isNullOrBlank()) {
                                        channelAvatarCache[chHandle] = uploaderAvatar to now
                                        prefs?.setCachedChannelAvatar(chHandle, uploaderAvatar)
                                    }
                                    val estDate = estimateUploadDate(item.uploadDate, item.textualUploadDate)
                                    val ageHours = if (estDate != null) {
                                        (ChronoUnit.DAYS.between(estDate, today).coerceIn(0L, 3650L) * 24L)
                                    } else 360L
                                    // Phase 1 View Velocity on recent episodes (<14d old, >=20m long)
                                    val velocity = com.oshostream.app.data.local.SpokenContentPurityGate.computeVelocityScore(
                                        views = item.viewCount.coerceAtLeast(1500L),
                                        ageHours = ageHours
                                    )
                                    val viewVelocity = if (ageHours <= 336L) velocity + 1.0 else velocity * 0.45
                                    val ep = DiscourseEpisode(
                                        slug = "ytv:$vid",
                                        seriesSlug = chHandle?.let { "ytch:$it" } ?: "ytv:$vid",
                                        seriesTitle = item.uploaderName?.takeIf { it.isNotBlank() } ?: "Podcast Show",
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
                                        viewCount = item.viewCount.coerceAtLeast(0L)
                                    )
                                    viewVelocity to ep
                                }
                        }.getOrDefault(emptyList())
                    }
                }
            }

            val channelTask = async {
                runCatching {
                    val rssDrops = fetchChannelFeedViaRss(targetHandles, perChannel = 5)
                    // Enrich durations lazily on top recent podcasters via existing channel-videos fetch (UULF omits duration)
                    val handlesNeedingDuration = rssDrops
                        .filter { it.durationMs <= 0L && (com.oshostream.app.data.local.SpokenContentPurityGate.parseAgeHours(it.publishedDate, now) ?: 999L) <= 336L }
                        .mapNotNull { it.creatorHandle.takeIf { h -> h.isNotBlank() } }
                        .distinct()
                        .take(3)
                    val durationLookup = if (handlesNeedingDuration.isNotEmpty()) {
                        runCatching { fetchChannelRecentEpisodes(handlesNeedingDuration, perChannel = 5) }
                            .getOrDefault(emptyList())
                            .associateBy { it.slug }
                    } else emptyMap()
                    rssDrops.mapNotNull { rawEp ->
                        val resolved = durationLookup[rawEp.slug]
                        val ep = if (resolved != null && resolved.durationMs > 0L) {
                            rawEp.copy(
                                durationMs = resolved.durationMs,
                                durationText = resolved.durationText.ifBlank { formatMsText(resolved.durationMs) }
                            )
                        } else rawEp
                        val ageHours = com.oshostream.app.data.local.SpokenContentPurityGate.parseAgeHours(ep.publishedDate, now) ?: 360L
                        // Phase 1 strict filter: reject resolved videos under 20 min for Trending Velocity
                        if (ep.durationMs in 1L until (MIN_PODCAST_DISCOVERY_SECONDS * 1000L)) return@mapNotNull null
                        val velocity = com.oshostream.app.data.local.SpokenContentPurityGate.computeVelocityScore(
                            views = ep.viewCount.coerceAtLeast(500L),
                            ageHours = ageHours
                        )
                        val isCuratedPod = channelRoleForHandle(ep.creatorHandle.ifBlank { ep.language }) == ChannelRole.PODCASTER
                        val score = (if (ageHours <= 336L) velocity + 1.5 else velocity * 0.5) + (if (isCuratedPod) 0.4 else 0.0)
                        score to ep
                    }
                }.getOrDefault(emptyList())
            }

            val kioskTask = async {
                runCatching {
                    fetchSpokenKioskTrending(limit = 6).mapIndexed { idx, ep ->
                        val ageBoost = (com.oshostream.app.data.local.SpokenContentPurityGate.computeRecencyScore(ep.publishedDate, today) * 8.0)
                        (ageBoost + 4.5 - idx * 0.4) to ep
                    }
                }.getOrDefault(emptyList())
            }

            searchTasks.awaitAll().forEach { scoredCandidates.addAll(it) }
            scoredCandidates.addAll(channelTask.await())
            scoredCandidates.addAll(kioskTask.await())
        }

        val ranked = scoredCandidates
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.slug }
            .filter { ep ->
                val role = channelRoleForHandle(ep.creatorHandle.ifBlank { ep.language }.ifBlank { ep.seriesSlug })
                com.oshostream.app.data.local.SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)
            }
            .take(30)

        if (ranked.isNotEmpty()) {
            trendingPodcastCache[cacheKey] = ranked to now
            diskCache?.put("trend_pod:$cacheKey", ranked)
        }
        ranked
    }

    /**
     * Fetches YouTube Osho discourses and verified contemplative/spiritual talks for the Discourses tab.
     * Strictly rejects generic entertainment/news podcasts, audiobooks, shorts, and clickbait jargon.
     */
    suspend fun fetchYouTubeDiscourses(
        languageFilter: String,
        topicQueries: List<String> = emptyList(),
        variationSeed: Int = 0,
        forceRefresh: Boolean = false
    ): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        val normTopics = topicQueries.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct().take(2)
        val langKey = when (languageFilter.lowercase()) {
            "hindi" -> "hindi"
            "english" -> "english"
            else -> "all"
        }
        val cacheKey = "${langKey}_v${variationSeed % 3}_${normTopics.joinToString("+").ifBlank { "osho" }}"
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        if (!forceRefresh && now >= forceRefreshRecsUntilMs) {
            discourseYtCache[cacheKey]?.let { (list, ts) ->
                if (list.isNotEmpty() && now - ts < TRENDING_CACHE_TTL_MS) return@withContext list
            }
            diskCache?.getIfFresh<List<DiscourseEpisode>>("yt_disc:$cacheKey", TRENDING_CACHE_TTL_MS)
                ?.takeIf { it.isNotEmpty() }
                ?.let { hit ->
                    discourseYtCache[cacheKey] = hit to now
                    return@withContext hit
                }
        }

        val hiQueries = listOf(
            "osho hindi discourse meditation full talk",
            "osho ashtavakra mahageeta discourse hindi",
            "osho dhyan yog geeta darshan discourse hindi"
        )
        val enQueries = listOf(
            "osho english discourse meditation awareness",
            "osho zen philosophy discourse talk",
            "swami sarvapriyananda vedanta upanishad discourse"
        )
        val seed = kotlin.math.abs(variationSeed)
        val queries = buildList {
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
        }.distinct().take(3)

        val discourseHandles = discourseChannelsForLanguage(langKey).map { it.channelHandleOrId }
        val candidates = mutableListOf<Pair<Double, DiscourseEpisode>>()
        coroutineScope {
            val rssTask = async {
                runCatching {
                    fetchChannelFeedViaRss(discourseHandles, perChannel = 3).mapIndexed { idx, ep ->
                        val isOsho = com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned("${ep.title} ${ep.seriesTitle}")
                        val base = if (isOsho) 14.0 else 10.5
                        (base - idx * 0.3) to ep
                    }
                }.getOrDefault(emptyList())
            }
            val searchTasks = queries.map { q ->
                async {
                    networkGate.withPermit {
                        runCatching {
                            ensureInit()
                            val yt = ServiceList.YouTube
                            val qh = yt.searchQHFactory.fromQuery(q, listOf("videos"), "")
                            SearchInfo.getInfo(yt, qh).relatedItems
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
                                    if (!com.oshostream.app.data.local.SpokenContentPurityGate.isCleanYouTubeDiscourse(
                                            title = title,
                                            uploader = uploader,
                                            description = item.shortDescription.orEmpty(),
                                            durationMs = durMs,
                                            channelRole = role
                                        )
                                    ) {
                                        return@mapIndexedNotNull null
                                    }
                                    val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                                        ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                                    val avatar = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                                        ?: chHandle?.let { normalizeMediaUrl(getCachedChannelAvatar(it)) }
                                    val estDate = estimateUploadDate(item.uploadDate, item.textualUploadDate)
                                    val isOsho = com.oshostream.app.data.local.SpokenContentPurityGate.isOshoMentioned("$title $uploader")
                                    val score = (if (isOsho) 15.0 else 10.0) + ln(item.viewCount.coerceAtLeast(1000L).toDouble()) - idx * 0.4
                                    score to DiscourseEpisode(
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
                                        language = chHandle ?: if (detectSpokenLanguageHint("$title $uploader") == "hindi") "hindi" else "english",
                                        sourceType = ContentSource.YOUTUBE_VIDEO,
                                        publishedDate = estDate?.format(displayDateFormatter) ?: "",
                                        channelAvatarUrl = avatar,
                                        creatorHandle = chHandle.orEmpty()
                                    )
                                }
                        }.getOrDefault(emptyList())
                    }
                }
            }
            candidates.addAll(rssTask.await())
            searchTasks.awaitAll().forEach { candidates.addAll(it) }
        }

        val finalDiscourses = candidates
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
                    channelRole = role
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
        limit: Int = 16
    ): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        val langKey = languageFilter.lowercase()
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val matchingEntries = discoverySearchCursors.entries
            .filter { (key, page) -> page != null && key.startsWith("${langKey}:") }
            .take(3)
        val out = mutableListOf<DiscourseEpisode>()

        for ((cursorKey, page) in matchingEntries) {
            if (out.size >= limit) break
            val queryText = cursorKey.substringAfter(':', "")
            if (queryText.isBlank() || page == null) continue
            val batch = networkGate.withPermit {
                runCatching {
                    ensureInit()
                    val yt = ServiceList.YouTube
                    val qh = yt.searchQHFactory.fromQuery(queryText, listOf("videos"), "")
                    val moreInfo = SearchInfo.getMoreItems(yt, qh, page)
                    discoverySearchCursors[cursorKey] = moreInfo.nextPage
                    moreInfo.items.filterIsInstance<StreamInfoItem>()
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
                            val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                                ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                            val chHandle = extractChannelHandle(item.uploaderUrl)
                            val avatar = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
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
                                creatorHandle = chHandle.orEmpty()
                            )
                        }
                }.getOrDefault(emptyList())
            }
            out.addAll(batch)
        }

        // If cursors were exhausted, expand fresh secondary topic queries
        if (out.isEmpty() && topicQueries.isNotEmpty()) {
            val freshQuery = topicQueries.firstOrNull { !discoverySearchCursors.containsKey("${langKey}:$it") } ?: topicQueries.first()
            networkGate.withPermit {
                runCatching {
                    ensureInit()
                    val yt = ServiceList.YouTube
                    val effQ = if (langKey == "hindi" && !freshQuery.contains("hindi", true)) "$freshQuery hindi podcast" else "$freshQuery deep podcast"
                    val qh = yt.searchQHFactory.fromQuery(effQ, listOf("videos"), "")
                    val info = SearchInfo.getInfo(yt, qh)
                    discoverySearchCursors["${langKey}:$effQ"] = info.nextPage
                    info.relatedItems.filterIsInstance<StreamInfoItem>()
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
                            val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                                ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                            val chHandle = extractChannelHandle(item.uploaderUrl)
                            val avatar = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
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
                                    channelAvatarUrl = avatar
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
        perChannel: Int = 3
    ): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        if (channelHandles.isEmpty()) return@withContext emptyList()
        val now = System.currentTimeMillis()
        val tasks = channelHandles.distinct().take(6).map { handle ->
            async {
                val cached = channelEpisodesCache[handle]
                if (cached != null && now - cached.second < CHANNEL_EPISODES_CACHE_TTL_MS) {
                    return@async cached.first.take(perChannel)
                }
                diskCache?.getIfFresh<List<DiscourseEpisode>>("ch_eps:$handle", CHANNEL_EPISODES_CACHE_TTL_MS)
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { diskHit ->
                        channelEpisodesCache[handle] = diskHit to now
                        return@async diskHit.take(perChannel)
                    }
                val fetched = networkGate.withPermit {
                    runCatching {
                        ensureInit()
                        val yt = ServiceList.YouTube
                        val info = ChannelInfo.getInfo(yt, handleToChannelUrl(handle))
                        info.id?.takeIf { it.startsWith("UC") }?.let { prefs?.setCachedChannelUcId(handle, it) }
                        val avatar = selectCompactThumbnailUrl(info.avatars, 240)
                        if (!avatar.isNullOrBlank()) {
                            channelAvatarCache[handle] = avatar to now
                            prefs?.setCachedChannelAvatar(handle, avatar)
                        }
                        val targetTabs = buildList {
                            info.tabs.firstOrNull { it.contentFilters.contains(ChannelTabs.PODCASTS) }?.let { add(it) }
                            info.tabs.firstOrNull { it.contentFilters.contains(ChannelTabs.VIDEOS) }?.let { add(it) }
                            info.tabs.firstOrNull { it.contentFilters.contains(ChannelTabs.LIVESTREAMS) }?.let { add(it) }
                        }.ifEmpty { info.tabs.take(1) }

                        val rawStreams = mutableListOf<StreamInfoItem>()
                        for (tab in targetTabs) {
                            val items = runCatching { ChannelTabInfo.getInfo(yt, tab).relatedItems }
                                .getOrDefault(emptyList())
                                .filterIsInstance<StreamInfoItem>()
                            rawStreams.addAll(items)
                            if (rawStreams.count { !it.isShortFormContent && it.duration >= MIN_SPOKEN_SECONDS } >= perChannel + 2) {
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
                                val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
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
                                    channelAvatarUrl = avatar
                                )
                            }
                    }.getOrDefault(emptyList())
                }
                if (fetched.isNotEmpty()) {
                    channelEpisodesCache[handle] = fetched to now
                    diskCache?.put("ch_eps:$handle", fetched)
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
        variationSeed: Int = 0
    ): List<DiscourseSeries> = withContext(Dispatchers.IO) {
        val curatedBaseline = curatedAudiobooksForLanguage(language)
        val normTopic = topicHint?.trim()?.lowercase()?.ifBlank { null }
        val secondary = secondaryTopics.firstOrNull { !it.equals(normTopic, ignoreCase = true) }?.trim()?.lowercase()
        val liveSearchHint = searchHints.firstOrNull { it.isNotBlank() }?.trim()
        val cacheKey = "${language.lowercase()}_${normTopic ?: "diverse"}_${secondary ?: "none"}_${variationSeed % 3}"
        val cached = if (System.currentTimeMillis() >= forceRefreshRecsUntilMs) homeAudiobookCache[cacheKey] else null
        if (cached != null && System.currentTimeMillis() - cached.second < HOME_BOOKS_CACHE_TTL_MS) {
            return@withContext (cached.first + curatedBaseline)
                .distinctBy { it.title.lowercase().take(24) }
                .take(18)
        }
        if (System.currentTimeMillis() >= forceRefreshRecsUntilMs) {
            diskCache?.getIfFresh<List<DiscourseSeries>>("home_books:$cacheKey", HOME_BOOKS_CACHE_TTL_MS)
                ?.takeIf { it.isNotEmpty() }
                ?.let { diskHit ->
                    homeAudiobookCache[cacheKey] = diskHit to System.currentTimeMillis()
                    return@withContext (diskHit + curatedBaseline)
                        .distinctBy { it.title.lowercase().take(24) }
                        .take(18)
                }
        }

        val langWord = when (language.lowercase()) {
            "hindi" -> "hindi"
            "english" -> "english"
            else -> ""
        }
        val explorationPool = when (language.lowercase()) {
            "hindi" -> listOf(
                "munshi premchand godaan full audiobook hindi",
                "swami vivekananda karma yoga full audiobook hindi",
                "ramdhari singh dinkar rashmirathi audiobook hindi",
                "rabindranath tagore classic stories hindi audiobook"
            )
            "english" -> listOf(
                "marcus aurelius meditations stoicism full audiobook unabridged",
                "fyodor dostoevsky crime and punishment full audiobook unabridged",
                "siddhartha hermann hesse full audiobook unabridged",
                "viktor frankl man's search for meaning full audiobook"
            )
            else -> listOf(
                "classic philosophy dostoevsky full audiobook unabridged",
                "marcus aurelius meditations full audiobook librivox",
                "munshi premchand swami vivekananda full audiobook hindi",
                "carl jung viktor frankl full audiobook"
            )
        }
        val rotatedExplore = explorationPool[variationSeed.coerceAtLeast(0) % explorationPool.size]
        val primaryTopicQuery = when {
            !normTopic.isNullOrBlank() -> "$normTopic full audiobook $langWord".trim()
            !liveSearchHint.isNullOrBlank() -> "$liveSearchHint full audiobook $langWord".trim()
            else -> explorationPool[(variationSeed + 1).coerceAtLeast(0) % explorationPool.size]
        }
        val secondaryQuery = when {
            !secondary.isNullOrBlank() -> "$secondary audiobook series $langWord".trim()
            !liveSearchHint.isNullOrBlank() && !normTopic.isNullOrBlank() -> "$liveSearchHint audiobook $langWord".trim()
            else -> rotatedExplore
        }

        val queries: List<Pair<String, YouTubeFilterMode>> = listOf(
            primaryTopicQuery to YouTubeFilterMode.AUDIOBOOKS,
            rotatedExplore to if (language.equals("hindi", true)) YouTubeFilterMode.SPOKEN else YouTubeFilterMode.AUDIOBOOKS,
            secondaryQuery to YouTubeFilterMode.PLAYLISTS
        ).distinctBy { it.first.lowercase() }

        val fetchedLists = coroutineScope {
            queries.map { (q, mode) ->
                async {
                    runCatching {
                        search(q, mode, language).filter { ds ->
                            com.oshostream.app.data.local.SpokenContentPurityGate.scoreBookAuthenticity(
                                title = ds.title,
                                uploader = ds.channelName.orEmpty(),
                                description = ds.language,
                                episodeCount = ds.episodeCount.coerceAtLeast(1)
                            ) >= com.oshostream.app.data.local.SpokenContentPurityGate.REAL_BOOK_MIN_SCORE
                        }.take(6)
                    }.getOrDefault(emptyList())
                }
            }.awaitAll()
        }

        val interleaved = mutableListOf<DiscourseSeries>()
        val seenTitles = HashSet<String>()
        val maxLen = fetchedLists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (list in fetchedLists) {
                val item = list.getOrNull(i) ?: continue
                val normTitle = item.title.lowercase().replace(Regex("[^a-z0-9\\u0900-\\u097F]"), "").take(22)
                if (seenTitles.add(normTitle)) {
                    interleaved.add(item)
                }
            }
        }

        if (interleaved.isNotEmpty()) {
            val enrichedInterleaved = enrichBookCoversWithOpenLibrary(interleaved)
            homeAudiobookCache[cacheKey] = enrichedInterleaved to System.currentTimeMillis()
            diskCache?.put("home_books:$cacheKey", enrichedInterleaved)
            val enrichedAll = enrichBookCoversWithOpenLibrary(
                (enrichedInterleaved + curatedBaseline)
                    .distinctBy { it.title.lowercase().take(24) }
                    .take(18)
            )
            return@withContext enrichedAll
        }
        enrichBookCoversWithOpenLibrary(
            curatedBaseline
                .distinctBy { it.title.lowercase().take(24) }
                .take(18)
        )
    }

    /**
     * Resolves clean 2:3 portrait book covers from Open Library when an audiobook lacks a native book cover,
     * persisting results (including negative lookups) in Room `book_cover_overrides` so each book hits
     * Open Library at most once.
     */
    suspend fun enrichBookCoversWithOpenLibrary(books: List<DiscourseSeries>): List<DiscourseSeries> = withContext(Dispatchers.IO) {
        if (books.isEmpty()) return@withContext emptyList()
        books.map { book ->
            val currentUrl = book.imageUrl.orEmpty()
            val needsPortraitCover = currentUrl.isBlank() ||
                currentUrl.contains("ytimg.com", ignoreCase = true) ||
                currentUrl.contains("ggpht.com", ignoreCase = true)
            if (!needsPortraitCover) return@map book

            val cleanTitle = com.oshostream.app.ui.util.cleanEditorialTitle(book.title)
                .substringBefore("—")
                .substringBefore(" - ")
                .trim()
            val cleanAuthor = book.channelName
                ?.substringBefore("•")
                ?.trim()
                ?.takeIf { !it.contains("Audiobook", ignoreCase = true) && !it.contains("Series", ignoreCase = true) }
                ?: ""
            if (cleanTitle.isBlank()) return@map book
            val normKey = "${cleanTitle.lowercase()}|${cleanAuthor.lowercase()}"
                .replace(Regex("[^a-z0-9\\u0900-\\u097F|]"), "")
                .take(64)

            val cached = runCatching { dao?.getBookCoverOverride(normKey) }.getOrNull()
            if (cached != null) {
                return@map if (cached.coverUrl.isNotBlank()) book.copy(imageUrl = cached.coverUrl) else book
            }

            val resolvedUrl = fetchOpenLibraryCoverUrl(cleanTitle, cleanAuthor).orEmpty()
            runCatching {
                dao?.upsertBookCoverOverride(
                    BookCoverOverrideEntity(
                        normalizedBookKey = normKey,
                        title = cleanTitle,
                        author = cleanAuthor,
                        coverUrl = resolvedUrl,
                        fetchedAt = System.currentTimeMillis()
                    )
                )
            }
            if (resolvedUrl.isNotBlank()) book.copy(imageUrl = resolvedUrl) else book
        }
    }

    private suspend fun fetchOpenLibraryCoverUrl(title: String, author: String): String? = withContext(Dispatchers.IO) {
        networkGate.withPermit {
            runCatching {
                val encTitle = java.net.URLEncoder.encode(title, "UTF-8")
                val encAuthor = java.net.URLEncoder.encode(author, "UTF-8")
                val url = if (author.isNotBlank()) {
                    "https://openlibrary.org/search.json?title=$encTitle&author=$encAuthor&limit=3"
                } else {
                    "https://openlibrary.org/search.json?title=$encTitle&limit=3"
                }
                val req = okhttp3.Request.Builder()
                    .url(url)
                    .header("User-Agent", "CadenceAudioApp/1.0 (https://github.com/ShivanshSingh158/cadence)")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@use null
                    val docs = jsonCodec.parseToJsonElement(body).jsonObject["docs"]?.jsonArray ?: return@use null
                    val coverId = docs.firstNotNullOfOrNull { el ->
                        el.jsonObject["cover_i"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()
                    } ?: return@use null
                    "https://covers.openlibrary.org/b/id/$coverId-M.jpg?default=false"
                }
            }.getOrNull()
        }
    }

    suspend fun fetchAudiobookPlaylists(language: String): List<DiscourseSeries> = withContext(Dispatchers.IO) {
        val q = when (language.lowercase()) {
            "hindi" -> "hindi audiobook playlist"
            "english" -> "full audiobook playlist series"
            else -> "audiobook full chapters playlist"
        }
        runCatching { search(q, YouTubeFilterMode.PLAYLISTS, language).take(10) }
            .getOrDefault(emptyList())
    }

    suspend fun search(
        query: String,
        mode: YouTubeFilterMode,
        languageHint: String = "all"
    ): List<DiscourseSeries> = withContext(Dispatchers.IO) {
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
        val effectiveQuery = when (mode) {
            YouTubeFilterMode.AUDIOBOOKS -> {
                val base = if (q.contains("audiobook", true)) q else "$q full audiobook"
                if (languageHint == "hindi" && !base.contains("hindi", true)) "$base hindi" else base
            }
            YouTubeFilterMode.SPOKEN -> {
                if (languageHint == "hindi" && !q.contains("hindi", true)) "$q hindi" else q
            }
            else -> q
        }

        val contentFilters = when (mode) {
            YouTubeFilterMode.PLAYLISTS -> listOf("playlists")
            YouTubeFilterMode.CHANNELS -> listOf("channels")
            else -> emptyList()
        }

        val qh = yt.searchQHFactory.fromQuery(effectiveQuery, contentFilters, "")
        val info = SearchInfo.getInfo(yt, qh)
        val results = mutableListOf<DiscourseSeries>()

        // Surface matching curated channels immediately on relevant queries
        fun normThumb(raw: String?): String? {
            val t = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
            return if (t.startsWith("//")) "https:$t" else t
        }
        if (mode == YouTubeFilterMode.SPOKEN || mode == YouTubeFilterMode.CHANNELS) {
            CURATED_CHANNELS.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true)
            }.forEach { cur ->
                results.add(
                    DiscourseSeries(
                        slug = "ytch:${cur.channelHandleOrId}",
                        title = cur.title,
                        language = cur.language,
                        episodeCount = 0,
                        imageUrl = normThumb(getCachedChannelAvatar(cur.channelHandleOrId)),
                        sourceType = ContentSource.YOUTUBE_CHANNEL,
                        channelId = cur.channelHandleOrId,
                        channelName = cur.title
                    )
                )
            }
        }

        for (item in info.relatedItems) {
            when (item) {
                is StreamInfoItem -> {
                    if (mode == YouTubeFilterMode.PLAYLISTS || mode == YouTubeFilterMode.CHANNELS) continue
                    if (item.isShortFormContent) continue
                    val durSec = item.duration
                    val minSec = if (mode == YouTubeFilterMode.AUDIOBOOKS) MIN_AUDIOBOOK_SECONDS else MIN_SPOKEN_SECONDS
                    if (durSec in 1 until minSec) continue
                    val titleStr = item.name.orEmpty()
                    val uploaderStr = item.uploaderName.orEmpty()
                    if (isSlopOrClickbait(titleStr, uploaderStr, durSec, mode == YouTubeFilterMode.AUDIOBOOKS)) continue

                    val videoId = extractVideoId(item.url) ?: continue
                    val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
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
                            channelName = uploader
                        )
                    )
                }
                is PlaylistInfoItem -> {
                    if (mode == YouTubeFilterMode.CHANNELS) continue
                    val plTitle = item.name.orEmpty()
                    val plUploader = item.uploaderName.orEmpty()
                    if (plTitle.isBlank() || isSlopOrClickbaitFiltered(plTitle, plUploader, isAudiobookContext = mode == YouTubeFilterMode.AUDIOBOOKS, allowHindiDiscourseClutter = true)) continue
                    val plId = extractPlaylistId(item.url) ?: continue
                    val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                    results.add(
                        DiscourseSeries(
                            slug = "ytp:$plId",
                            title = item.name ?: "Audiobook Series",
                            language = "series",
                            episodeCount = item.streamCount.toInt().coerceAtLeast(1),
                            imageUrl = thumb,
                            sourceType = ContentSource.YOUTUBE_PLAYLIST,
                            channelId = extractChannelHandle(item.uploaderUrl),
                            channelName = item.uploaderName ?: "Series"
                        )
                    )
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
                            channelName = item.name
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

    private val autocompleteLruCache: MutableMap<String, List<String>> = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, List<String>>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>?): Boolean = size > 80
        }
    )

    /**
     * Fetches lightweight spoken YouTube search autocomplete suggestions (~60-120ms) with LRU caching.
     */
    suspend fun fetchSearchSuggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2) return@withContext emptyList()
        val key = clean.lowercase()
        autocompleteLruCache[key]?.let { return@withContext it }
        val encoded = runCatching { java.net.URLEncoder.encode(clean, "UTF-8") }.getOrNull() ?: return@withContext emptyList()
        val url = "https://suggestqueries-clients6.youtube.com/complete/search?client=youtube&ds=yt&q=$encoded"
        val ua = "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        val out: List<String> = runCatching {
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .build()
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
                arr.mapNotNull { el ->
                    el.jsonArray.firstOrNull()?.jsonPrimitive?.contentOrNull?.trim()
                        ?.takeIf { s ->
                            s.isNotBlank() &&
                                !s.equals(clean, ignoreCase = true) &&
                                !looksLikeMusic(s, "") &&
                                !s.contains("rashifal", ignoreCase = true) &&
                                !s.contains("horoscope", ignoreCase = true) &&
                                !s.contains("shorts", ignoreCase = true)
                        }
                }.distinct().take(6)
            }
        }.getOrDefault(emptyList())
        if (out.isNotEmpty()) {
            autocompleteLruCache[key] = out
        }
        out
    }

    /**
     * Reads persisted channel/playlist metadata, up to 300 episodes, related playlists, and
     * restores any serialized continuation cursor directly from Room in ~0ms.
     */
    suspend fun readCachedSeriesDetailFromRoom(seriesSlug: String): SeriesDetailResult? = withContext(Dispatchers.IO) {
        val safeDao = dao ?: return@withContext null
        val cachedSeries = safeDao.getSeriesCache(seriesSlug) ?: return@withContext null
        val cachedEps = safeDao.getEpisodesForSeriesLimited(seriesSlug, 300)
        if (cachedEps.isEmpty()) return@withContext null

        val sourceType = runCatching { ContentSource.valueOf(cachedSeries.sourceType) }
            .getOrDefault(ContentSource.YOUTUBE_CHANNEL)
        val episodes = cachedEps.map { row ->
            val rowSource = runCatching { ContentSource.valueOf(row.sourceType) }.getOrDefault(sourceType)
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
                likeRatio = row.likeRatio
            )
        }
        val relatedPlaylists = runCatching {
            if (cachedSeries.relatedPlaylistsJson.isNotBlank()) {
                jsonCodec.decodeFromString<List<DiscourseSeries>>(cachedSeries.relatedPlaylistsJson)
            } else emptyList()
        }.getOrDefault(emptyList())

        val hasRestoredCursor = restoreContinuationCursorFromJson(seriesSlug, cachedSeries.continuationJson)
        val totalCount = maxOf(cachedSeries.totalCatalogCount, cachedSeries.episodeCount, episodes.size)
        val handle = cachedSeries.channelHandle.ifBlank {
            if (seriesSlug.startsWith("ytch:")) seriesSlug.removePrefix("ytch:") else null
        }

        val result = SeriesDetailResult(
            series = DiscourseSeries(
                slug = cachedSeries.slug,
                title = cachedSeries.title,
                language = cachedSeries.language,
                episodeCount = totalCount,
                imageUrl = cachedSeries.imageUrl,
                sourceType = sourceType,
                channelId = handle,
                channelName = cachedSeries.title,
                totalCatalogCount = totalCount
            ),
            episodes = episodes,
            hasMoreEpisodes = hasRestoredCursor || (totalCount > episodes.size && detailPagingCursors.containsKey(seriesSlug)),
            description = cachedSeries.synopsis,
            subscriberCount = cachedSeries.subscriberCount,
            channelHandle = handle,
            relatedPlaylists = relatedPlaylists,
            isFromCache = true
        )
        detailCache[seriesSlug] = result
        result
    }

    /**
     * Persists loaded channel/playlist metadata, episodes, related playlists, and active
     * pagination cursor to Room for instant offline-ready re-opens.
     */
    suspend fun persistSeriesDetailToRoom(
        detail: SeriesDetailResult,
        canonicalUcId: String? = null,
        feedEtag: String = "",
        preserveOpenedAt: Boolean = false
    ) = withContext(Dispatchers.IO) {
        val safeDao = dao ?: return@withContext
        val series = detail.series
        val existing = safeDao.getSeriesCache(series.slug)
        val ucId = canonicalUcId?.takeIf { it.startsWith("UC") }
            ?: existing?.canonicalChannelId?.takeIf { it.startsWith("UC") }
            ?: detail.channelHandle?.let { prefs?.getCachedChannelUcId(it) }
            ?: ""
        val totalCount = maxOf(
            series.totalCatalogCount,
            series.episodeCount,
            existing?.totalCatalogCount ?: 0,
            detail.episodes.size
        )
        val continuationJson = encodeContinuationCursorToJson(series.slug)
            ?: if (detail.hasMoreEpisodes) existing?.continuationJson.orEmpty() else ""
        val playlistsJson = if (detail.relatedPlaylists.isNotEmpty()) {
            runCatching { jsonCodec.encodeToString(detail.relatedPlaylists.take(16)) }.getOrDefault(existing?.relatedPlaylistsJson.orEmpty())
        } else {
            existing?.relatedPlaylistsJson.orEmpty()
        }
        val topVid = detail.episodes.firstOrNull()?.slug?.removePrefix("ytv:")
            ?: existing?.topVideoId.orEmpty()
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
                channelHandle = detail.channelHandle ?: series.channelId ?: existing?.channelHandle.orEmpty(),
                canonicalChannelId = ucId,
                subscriberCount = if (detail.subscriberCount >= 0L) detail.subscriberCount else (existing?.subscriberCount ?: -1L),
                totalCatalogCount = totalCount,
                topVideoId = topVid,
                feedEtag = feedEtag.ifBlank { existing?.feedEtag.orEmpty() },
                continuationJson = continuationJson,
                relatedPlaylistsJson = playlistsJson,
                lastOpenedAtMs = if (preserveOpenedAt) (existing?.lastOpenedAtMs ?: now) else now
            )
        )
        if (detail.episodes.isNotEmpty()) {
            val existingRows = safeDao.getEpisodesForSeries(series.slug).associateBy { it.slug }
            val entities = detail.episodes.mapIndexed { idx, ep ->
                val prev = existingRows[ep.slug]
                EpisodeCacheEntity(
                    slug = ep.slug,
                    seriesSlug = series.slug,
                    seriesTitle = series.title,
                    title = ep.title,
                    episodeIndex = ep.index.takeIf { it > 0 } ?: (idx + 1),
                    durationText = ep.durationText.ifBlank { prev?.durationText.orEmpty() },
                    durationMs = ep.durationMs.takeIf { it > 0L } ?: (prev?.durationMs ?: 0L),
                    audioUrl = ep.audioUrl,
                    imageUrl = ep.imageUrl ?: prev?.imageUrl,
                    description = ep.description.ifBlank { prev?.description.orEmpty() },
                    language = ep.language,
                    cachedAt = now,
                    audioBitrateKbps = prev?.audioBitrateKbps ?: 0,
                    qualityScore = prev?.qualityScore ?: 0f,
                    primaryGenreId = ep.primaryGenreId.ifBlank { prev?.primaryGenreId.orEmpty() },
                    subGenresCsv = ep.subGenres.joinToString(",").ifBlank { prev?.subGenresCsv.orEmpty() },
                    tagsCsv = ep.tags.joinToString(",").ifBlank { prev?.tagsCsv.orEmpty() },
                    youtubeCategory = ep.youtubeCategory.ifBlank { prev?.youtubeCategory.orEmpty() },
                    likeRatio = ep.likeRatio.takeIf { it > 0f } ?: (prev?.likeRatio ?: 0f),
                    spokenFormat = ep.spokenFormat.ifBlank { prev?.spokenFormat.orEmpty() },
                    sourceType = ep.sourceType.name,
                    publishedDate = ep.publishedDate.ifBlank { prev?.publishedDate.orEmpty() },
                    publishedEpochSec = prev?.publishedEpochSec?.takeIf { it > 0L } ?: (now / 1000L - idx * 60L),
                    channelAvatarUrl = ep.channelAvatarUrl ?: prev?.channelAvatarUrl
                )
            }
            safeDao.upsertEpisodes(entities)
        }
    }

    private suspend fun persistPageAppendToRoom(
        seriesSlug: String,
        seriesTitle: String,
        appended: List<DiscourseEpisode>,
        hasMore: Boolean
    ) {
        val safeDao = dao ?: return
        val now = System.currentTimeMillis()
        if (appended.isNotEmpty()) {
            val entities = appended.mapIndexed { idx, ep ->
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
                    channelAvatarUrl = ep.channelAvatarUrl
                )
            }
            runCatching { safeDao.upsertEpisodes(entities) }
        }
        val existingSeries = safeDao.getSeriesCache(seriesSlug)
        if (existingSeries != null) {
            val nextCursorJson = if (hasMore) encodeContinuationCursorToJson(seriesSlug).orEmpty() else ""
            val newTotal = maxOf(existingSeries.totalCatalogCount, existingSeries.episodeCount, appended.lastOrNull()?.index ?: 0)
            runCatching { safeDao.updateSeriesContinuation(seriesSlug, nextCursorJson, newTotal) }
        }
    }

    /**
     * Incremental channel delta-sync: checks Atom RSS (`ETag` `304` or `topVideoId` diff) so unchanged
     * channels require ZERO page scrapes, and channels with 1..14 new uploads prepend ONLY the delta
     * while preserving all previously cached older episodes and continuation cursors.
     */
    suspend fun deltaSyncChannelDetail(seriesSlug: String): SeriesDetailResult? = withContext(Dispatchers.IO) {
        val safeDao = dao ?: return@withContext null
        val cachedSeries = safeDao.getSeriesCache(seriesSlug) ?: return@withContext null
        val cachedDetail = readCachedSeriesDetailFromRoom(seriesSlug) ?: return@withContext null
        val now = System.currentTimeMillis()
        if (now - cachedSeries.lastSyncedAt < CHANNEL_DELTA_STALE_MS && cachedDetail.episodes.isNotEmpty()) {
            safeDao.updateSeriesLastOpened(seriesSlug, now)
            return@withContext cachedDetail
        }

        if (seriesSlug.startsWith("ytch:")) {
            val handle = seriesSlug.removePrefix("ytch:")
            val ucId = cachedSeries.canonicalChannelId.takeIf { it.startsWith("UC") }
                ?: prefs?.getCachedChannelUcId(handle)?.takeIf { it.startsWith("UC") }
            if (!ucId.isNullOrBlank()) {
                val rssUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$ucId"
                val etagCheck = checkRssEtagStatus(rssUrl, cachedSeries.feedEtag)
                if (etagCheck.first == 304) {
                    safeDao.upsertSeriesCache(cachedSeries.copy(lastSyncedAt = now, lastOpenedAtMs = now))
                    return@withContext cachedDetail
                }
                val latestRss = runCatching {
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
                            val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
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
                                creatorHandle = handle
                            )
                        }
                }.getOrDefault(emptyList())

                if (latestRss.isNotEmpty()) {
                    val existingSlugs = cachedDetail.episodes.map { it.slug }.toHashSet()
                    val deltaOnly = latestRss.filter { it.slug !in existingSlugs }
                    if (deltaOnly.isEmpty()) {
                        safeDao.upsertSeriesCache(
                            cachedSeries.copy(
                                lastSyncedAt = now,
                                lastOpenedAtMs = now,
                                feedEtag = etagCheck.second.ifBlank { cachedSeries.feedEtag }
                            )
                        )
                        return@withContext cachedDetail
                    }
                    if (deltaOnly.size < latestRss.size && deltaOnly.size <= 14) {
                        safeDao.shiftSeriesEpisodeIndices(seriesSlug, deltaOnly.size)
                        val updatedEps = deltaOnly.mapIndexed { i, ep -> ep.copy(index = i + 1) } +
                            cachedDetail.episodes.map { it.copy(index = it.index + deltaOnly.size) }
                        val newTotal = maxOf(cachedDetail.series.totalCatalogCount, cachedDetail.series.episodeCount) + deltaOnly.size
                        val mergedDetail = cachedDetail.copy(
                            series = cachedDetail.series.copy(
                                episodeCount = newTotal,
                                totalCatalogCount = newTotal
                            ),
                            episodes = updatedEps,
                            newSinceLastVisitCount = deltaOnly.size,
                            isFromCache = false
                        )
                        persistSeriesDetailToRoom(mergedDetail, canonicalUcId = ucId, feedEtag = etagCheck.second)
                        return@withContext mergedDetail
                    }
                }
            }
        }

        // Full page-1 refresh merged ahead of historical cached rows (preserves older loaded pages!)
        val fresh = runCatching { fetchDetailLive(seriesSlug) }.getOrNull() ?: return@withContext cachedDetail
        val freshSlugs = fresh.episodes.map { it.slug }.toHashSet()
        val olderCached = cachedDetail.episodes.filter { it.slug !in freshSlugs }
        val deltaCount = fresh.episodes.count { ep -> cachedDetail.episodes.none { it.slug == ep.slug } }
        val mergedEpisodes = if (olderCached.isEmpty()) {
            fresh.episodes
        } else {
            val baseCount = fresh.episodes.size
            fresh.episodes + olderCached.mapIndexed { i, ep -> ep.copy(index = baseCount + i + 1) }
        }
        val mergedTotal = maxOf(fresh.series.totalCatalogCount, fresh.series.episodeCount, mergedEpisodes.size)
        val mergedResult = fresh.copy(
            series = fresh.series.copy(episodeCount = mergedTotal, totalCatalogCount = mergedTotal),
            episodes = mergedEpisodes,
            hasMoreEpisodes = fresh.hasMoreEpisodes || cachedDetail.hasMoreEpisodes,
            newSinceLastVisitCount = deltaCount.coerceAtMost(25),
            isFromCache = false
        )
        persistSeriesDetailToRoom(mergedResult)
        mergedResult
    }

    /**
     * Server-side In-Channel Search via YouTube InnerTube `/youtubei/v1/browse` (`params=EgZzZWFyY2jyBgQKAloA`),
     * searching a channel's entire catalog without scraping paginated tabs, with scoped SearchInfo fallback.
     * Matched items are persisted into Room `episode_cache` for instant subsequent FTS4 hits.
     */
    suspend fun searchWithinChannel(
        seriesSlug: String,
        query: String,
        channelNameHint: String = ""
    ): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2 || !seriesSlug.startsWith("ytch:")) return@withContext emptyList()
        val handle = seriesSlug.removePrefix("ytch:")
        val safeDao = dao
        val seriesRow = safeDao?.getSeriesCache(seriesSlug)
        var ucId = seriesRow?.canonicalChannelId?.takeIf { it.startsWith("UC") }
            ?: prefs?.getCachedChannelUcId(handle)?.takeIf { it.startsWith("UC") }
        if (ucId.isNullOrBlank()) {
            runCatching {
                ensureInit()
                val info = ChannelInfo.getInfo(ServiceList.YouTube, handleToChannelUrl(handle))
                ucId = info.id?.takeIf { it.startsWith("UC") }?.also {
                    prefs?.setCachedChannelUcId(handle, it)
                }
            }
        }
        val resolvedTitle = seriesRow?.title?.takeIf { it.isNotBlank() }
            ?: channelNameHint.ifBlank { handle }
        val avatar = seriesRow?.imageUrl ?: getCachedChannelAvatar(handle)

        val innerTubeHits = if (!ucId.isNullOrBlank()) {
            runCatching {
                fetchInnerTubeChannelSearch(
                    ucId = ucId!!,
                    query = cleanQuery,
                    seriesSlug = seriesSlug,
                    channelTitle = resolvedTitle,
                    channelHandle = handle,
                    avatar = avatar
                )
            }.getOrDefault(emptyList())
        } else emptyList()

        val finalHits = if (innerTubeHits.isNotEmpty()) {
            innerTubeHits
        } else {
            runCatching {
                ensureInit()
                val yt = ServiceList.YouTube
                val qh = yt.searchQHFactory.fromQuery("$cleanQuery $resolvedTitle", listOf("videos"), "")
                SearchInfo.getInfo(yt, qh).relatedItems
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
                        val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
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
                            creatorHandle = handle
                        )
                    }
            }.getOrDefault(emptyList())
        }

        if (finalHits.isNotEmpty() && safeDao != null) {
            val existingCount = safeDao.countEpisodesForSeries(seriesSlug)
            val now = System.currentTimeMillis()
            val entities = finalHits.mapIndexed { idx, ep ->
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
                    channelAvatarUrl = avatar
                )
            }
            runCatching { safeDao.upsertEpisodes(entities) }
        }
        finalHits
    }

    suspend fun cleanupStaleChannelCaches() = withContext(Dispatchers.IO) {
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
            val req = okhttp3.Request.Builder()
                .url(url)
                .header("If-None-Match", storedEtag)
                .header("User-Agent", "Mozilla/5.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                resp.code to resp.header("ETag").orEmpty()
            }
        }.getOrDefault(200 to "")
    }

    private fun fetchInnerTubeChannelSearch(
        ucId: String,
        query: String,
        seriesSlug: String,
        channelTitle: String,
        channelHandle: String,
        avatar: String?
    ): List<DiscourseEpisode> {
        val bodyObj = kotlinx.serialization.json.buildJsonObject {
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
                        }
                    )
                }
            )
        }
        val req = okhttp3.Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/browse")
            .post(bodyObj.toString().toRequestBody())
            .header("Content-Type", "application/json")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .build()
        val rawJson = httpClient.newCall(req).execute().use { resp ->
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
            obj["simpleText"]?.jsonPrimitive?.contentOrNull?.let { return it }
            val runs = obj["runs"] as? JsonArray ?: return ""
            return runs.mapNotNull { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull }.joinToString("")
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
                                        channelAvatarUrl = avatar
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
        val saved = when (cursor) {
            is DetailPagingCursor.ChannelCursor -> SavedContinuationCursor(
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
                nextIndex = cursor.nextIndex
            )
            is DetailPagingCursor.PlaylistCursor -> SavedContinuationCursor(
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
                nextIndex = cursor.nextIndex
            )
        }
        return runCatching { jsonCodec.encodeToString(saved) }.getOrNull()
    }

    private fun restoreContinuationCursorFromJson(seriesSlug: String, rawJson: String): Boolean {
        if (rawJson.isBlank()) return false
        val saved = runCatching { jsonCodec.decodeFromString<SavedContinuationCursor>(rawJson) }.getOrNull()
            ?: return false
        val bodyBytes = saved.pageBodyBase64?.takeIf { it.isNotBlank() }?.let {
            runCatching { Base64.getDecoder().decode(it) }.getOrNull()
        }
        val page = if (!saved.pageUrl.isNullOrBlank() || !saved.pageId.isNullOrBlank() || bodyBytes != null) {
            Page(saved.pageUrl, saved.pageId, saved.pageIds, saved.pageCookies, bodyBytes)
        } else null
        if (page == null) return false

        val cursor = if (saved.isChannel) {
            val handler = ListLinkHandler(
                saved.tabOriginalUrl.ifBlank { saved.tabUrl },
                saved.tabUrl,
                saved.tabId,
                saved.contentFilters,
                saved.sortFilter
            )
            DetailPagingCursor.ChannelCursor(
                tab = handler,
                channelTitle = saved.seriesTitle,
                avatar = saved.thumb,
                nextPage = page,
                nextIndex = saved.nextIndex
            )
        } else {
            DetailPagingCursor.PlaylistCursor(
                playlistUrl = saved.playlistUrl,
                seriesTitle = saved.seriesTitle,
                thumb = saved.thumb,
                uploader = saved.uploader,
                nextPage = page,
                nextIndex = saved.nextIndex
            )
        }
        detailPagingCursors[seriesSlug] = cursor
        return true
    }

    suspend fun fetchDetail(seriesSlug: String): SeriesDetailResult = withContext(Dispatchers.IO) {
        diskCache?.getIfFresh<SeriesDetailResult>("detail:$seriesSlug", DETAIL_DISK_TTL_MS)
            ?.takeIf { it.episodes.isNotEmpty() }
            ?.let { freshDisk ->
                detailCache[seriesSlug] = freshDisk
                return@withContext freshDisk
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
            detailCache[seriesSlug]?.let { return@withContext it }
            diskCache?.getStale<SeriesDetailResult>("detail:$seriesSlug")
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
                                publishedDate = pubDate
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
                                    publishedDate = pubDate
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
                            publishedDate = pubDate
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
                            publishedDate = pubDate
                        )
                    )
                }

                val rawTitle = info.name ?: "Audiobook"
                val finalTitle = if (prefs?.deArrowEnabled == true) {
                    SponsorBlockClient.fetchDeArrowTitle(httpClient, videoId)?.cleanTitle ?: rawTitle
                } else rawTitle

                val chHandle = extractChannelHandle(info.uploaderUrl)
                SeriesDetailResult(
                    series = DiscourseSeries(
                        slug = seriesSlug,
                        title = finalTitle,
                        language = uploader,
                        episodeCount = chapters.size,
                        imageUrl = thumb,
                        sourceType = ContentSource.YOUTUBE_VIDEO,
                        channelId = chHandle,
                        channelName = uploader
                    ),
                    episodes = chapters.map { ep ->
                        ep.copy(
                            creatorHandle = chHandle.orEmpty(),
                            seriesSlug = chHandle?.let { "ytch:$it" } ?: ep.seriesSlug
                        )
                    },
                    description = desc,
                    channelHandle = chHandle
                )
            }

            seriesSlug.startsWith("ytp:") -> {
                val plId = seriesSlug.removePrefix("ytp:")
                val plUrl = "https://www.youtube.com/playlist?list=$plId"
                val info = PlaylistInfo.getInfo(yt, plUrl)
                val plThumb = selectCompactThumbnailUrl(info.thumbnails, 720)
                val uploader = info.uploaderName?.takeIf { it.isNotBlank() } ?: "Podcast & Series"
                val seriesTitle = info.name ?: "Audiobook Series"
                val episodes = info.relatedItems.filterIsInstance<StreamInfoItem>()
                    .filter { !it.isShortFormContent }
                    .mapIndexedNotNull { idx, item ->
                        val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                        val durMs = item.duration.coerceAtLeast(0L) * 1000L
                        val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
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
                            publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate)
                        )
                    }

                val hasMore = info.hasNextPage() && info.nextPage != null
                if (hasMore) {
                    detailPagingCursors[seriesSlug] = DetailPagingCursor.PlaylistCursor(
                        playlistUrl = plUrl,
                        seriesTitle = seriesTitle,
                        thumb = plThumb,
                        uploader = uploader,
                        nextPage = info.nextPage,
                        nextIndex = episodes.size + 1
                    )
                } else {
                    detailPagingCursors.remove(seriesSlug)
                }

                val plDesc = cleanHtmlText(info.description?.content ?: "")
                SeriesDetailResult(
                    series = DiscourseSeries(
                        slug = seriesSlug,
                        title = seriesTitle,
                        language = uploader,
                        episodeCount = info.streamCount.toInt().takeIf { it > 0 } ?: episodes.size,
                        imageUrl = plThumb ?: episodes.firstOrNull()?.imageUrl,
                        sourceType = ContentSource.YOUTUBE_PLAYLIST,
                        channelId = extractChannelHandle(info.uploaderUrl),
                        channelName = uploader
                    ),
                    episodes = episodes,
                    hasMoreEpisodes = hasMore,
                    description = plDesc,
                    channelHandle = extractChannelHandle(info.uploaderUrl)
                )
            }

            seriesSlug.startsWith("ytch:") -> {
                val handle = seriesSlug.removePrefix("ytch:")
                val channelUrl = handleToChannelUrl(handle)
                val info = ChannelInfo.getInfo(yt, channelUrl)
                val ucId = info.id?.takeIf { it.startsWith("UC") }?.also {
                    prefs?.setCachedChannelUcId(handle, it)
                }
                val trueUploadCountDeferred = graphIoScope.async {
                    val safeUc = ucId ?: return@async 0
                    runCatching {
                        val uploadsUrl = "https://www.youtube.com/playlist?list=UU${safeUc.removePrefix("UC")}"
                        PlaylistInfo.getInfo(yt, uploadsUrl).streamCount.toInt().coerceAtLeast(0)
                    }.getOrDefault(0)
                }
                val avatar = selectCompactThumbnailUrl(info.avatars, 240)
                val channelTitle = info.name ?: handle
                val channelBio = cleanHtmlText(info.description ?: "")
                channelBioCache[handle] = channelBio to avatar
                if (!avatar.isNullOrBlank()) {
                    channelAvatarCache[handle] = avatar to System.currentTimeMillis()
                    prefs?.setCachedChannelAvatar(handle, avatar)
                }
                val videosTab = info.tabs.firstOrNull {
                    it.contentFilters.contains(ChannelTabs.PODCASTS)
                }?.takeIf { info.tabs.none { t -> t.contentFilters.contains(ChannelTabs.VIDEOS) } }
                    ?: info.tabs.firstOrNull { it.contentFilters.contains(ChannelTabs.VIDEOS) }
                    ?: info.tabs.firstOrNull { it.contentFilters.contains(ChannelTabs.LIVESTREAMS) }
                    ?: info.tabs.firstOrNull()

                val playlistsTab = info.tabs.firstOrNull { t ->
                    t != videosTab && (t.contentFilters.contains(ChannelTabs.PODCASTS) || t.contentFilters.contains(ChannelTabs.PLAYLISTS))
                }
                val channelPlaylists = if (playlistsTab != null) {
                    runCatching {
                        ChannelTabInfo.getInfo(yt, playlistsTab).relatedItems
                            .filterIsInstance<PlaylistInfoItem>()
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
                                    channelName = channelTitle
                                )
                            }
                            .distinctBy { it.slug }
                            .take(16)
                    }.getOrDefault(emptyList())
                } else emptyList()

                var hasMore = false
                val episodes = if (videosTab != null) {
                    val tabInfo = ChannelTabInfo.getInfo(yt, videosTab)
                    val parsed = tabInfo.relatedItems.filterIsInstance<StreamInfoItem>()
                        .filter { !it.isShortFormContent && it.duration > 60L }
                        .mapIndexedNotNull { idx, item ->
                            val vid = extractVideoId(item.url) ?: return@mapIndexedNotNull null
                            val durMs = item.duration.coerceAtLeast(0L) * 1000L
                            val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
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
                                creatorHandle = handle
                            )
                        }
                    hasMore = tabInfo.hasNextPage() && tabInfo.nextPage != null
                    if (hasMore) {
                        detailPagingCursors[seriesSlug] = DetailPagingCursor.ChannelCursor(
                            tab = videosTab,
                            channelTitle = channelTitle,
                            avatar = avatar,
                            nextPage = tabInfo.nextPage,
                            nextIndex = parsed.size + 1
                        )
                    } else {
                        detailPagingCursors.remove(seriesSlug)
                    }
                    parsed
                } else {
                    detailPagingCursors.remove(seriesSlug)
                    emptyList()
                }

                val chTags = runCatching { info.tags.orEmpty() }.getOrDefault(emptyList())
                val plTitles = channelPlaylists.joinToString(" ") { it.title }
                val epTitlesSample = episodes.take(12).joinToString(" ") { it.title }
                val chClassification = OshoGenreClassifier.classify(
                    title = channelTitle,
                    tags = chTags,
                    description = "$channelBio $plTitles $epTitlesSample",
                    creatorName = channelTitle,
                    creatorBio = channelBio,
                    episodeCount = episodes.size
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
                                        medianDurationMs = episodes.map { it.durationMs }.filter { it > 0L }.sorted().let { d ->
                                            if (d.isEmpty()) 1_800_000L else d[d.size / 2]
                                        },
                                        slopScore = 0f,
                                        language = detectSpokenLanguageHint("$channelTitle $epTitlesSample"),
                                        themeTagsCsv = (chTags.take(6) + chClassification.orderedSubGenres).distinct().joinToString(","),
                                        lastCheckedAt = System.currentTimeMillis(),
                                        primaryGenreId = chClassification.primaryL2Id,
                                        subGenresCsv = chClassification.orderedSubGenres.joinToString(","),
                                        podcastPlaylistCount = channelPlaylists.size
                                    )
                                )
                            )
                        }
                    }
                }
                val trueCatalogTotal = maxOf(
                    runCatching { trueUploadCountDeferred.await() }.getOrDefault(0),
                    episodes.size
                )
                SeriesDetailResult(
                    series = DiscourseSeries(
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
                        totalCatalogCount = trueCatalogTotal
                    ),
                    episodes = episodes,
                    hasMoreEpisodes = hasMore,
                    description = channelBio,
                    subscriberCount = info.subscriberCount,
                    channelHandle = handle,
                    relatedPlaylists = channelPlaylists
                ).also { built ->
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
                val books = try {
                    search(searchQuery, YouTubeFilterMode.AUDIOBOOKS, langHint)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    primaryErr = e
                    emptyList()
                }
                val finalHits = if (books.isNotEmpty()) books else {
                    search(searchQuery, YouTubeFilterMode.SPOKEN, langHint).ifEmpty {
                        if (primaryErr != null) throw primaryErr else emptyList()
                    }
                }

                val episodes = finalHits.filter { it.slug.startsWith("ytv:") }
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
                            sourceType = ContentSource.YOUTUBE_VIDEO
                        )
                    }

                SeriesDetailResult(
                    series = DiscourseSeries(
                        slug = seriesSlug,
                        title = title,
                        language = "${langHint.replaceFirstChar { it.uppercase() }} • Audiobook Editions",
                        episodeCount = episodes.size,
                        imageUrl = episodes.firstOrNull()?.imageUrl,
                        sourceType = ContentSource.YOUTUBE_PLAYLIST,
                        channelName = curatedMeta?.authorOrChannel ?: "Audiobook Collection"
                    ),
                    episodes = episodes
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
            val cursor = detailPagingCursors[seriesSlug] ?: return@withContext (emptyList<DiscourseEpisode>() to false)
            ensureInit()
            val yt = ServiceList.YouTube
            when (cursor) {
                is DetailPagingCursor.ChannelCursor -> {
                    val page = cursor.nextPage ?: return@withContext (emptyList<DiscourseEpisode>() to false)
                    val more = ChannelTabInfo.getMoreItems(yt, cursor.tab, page)
                    var nextIdx = cursor.nextIndex
                    val newEps = more.items.filterIsInstance<StreamInfoItem>()
                        .filter { !it.isShortFormContent && it.duration > 60L }
                        .mapNotNull { item ->
                            val vid = extractVideoId(item.url) ?: return@mapNotNull null
                            val durMs = item.duration.coerceAtLeast(0L) * 1000L
                            val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                                ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                            val ep = DiscourseEpisode(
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
                                channelAvatarUrl = cursor.avatar
                            )
                            nextIdx++
                            ep
                        }
                    val hasMore = more.hasNextPage() && more.nextPage != null
                    if (hasMore) {
                        detailPagingCursors[seriesSlug] = cursor.copy(
                            nextPage = more.nextPage,
                            nextIndex = nextIdx
                        )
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
                    val newEps = more.items.filterIsInstance<StreamInfoItem>()
                        .filter { !it.isShortFormContent }
                        .mapNotNull { item ->
                            val vid = extractVideoId(item.url) ?: return@mapNotNull null
                            val durMs = item.duration.coerceAtLeast(0L) * 1000L
                            val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                                ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                            val ep = DiscourseEpisode(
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
                                publishedDate = formatUploadDate(item.uploadDate, item.textualUploadDate)
                            )
                            nextIdx++
                            ep
                        }
                    val hasMore = more.hasNextPage() && more.nextPage != null
                    if (hasMore) {
                        detailPagingCursors[seriesSlug] = cursor.copy(
                            nextPage = more.nextPage,
                            nextIndex = nextIdx
                        )
                    } else {
                        detailPagingCursors.remove(seriesSlug)
                    }
                    persistPageAppendToRoom(seriesSlug, cursor.seriesTitle, newEps, hasMore)
                    newEps to hasMore
                }
            }
        }

    suspend fun resolveAudioTracks(
        videoIdOrSlug: String,
        dataSaver: Boolean = false,
        forceRefresh: Boolean = false
    ): List<AudioTrackOption> = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(videoIdOrSlug)
            ?: videoIdOrSlug.removePrefix("ytv_t:").removePrefix("ytv_orig:").removePrefix("ytv:")
                .removePrefix("ytc_ep:").substringBefore(":")
        val now = System.currentTimeMillis()
        val modeSuffix = if (dataSaver) "ds" else "hq"
        val cacheKey = "${videoId}_tracks_$modeSuffix"
        if (!forceRefresh) {
            val cached = audioTracksCache[cacheKey]
            if (cached != null && now < cached.second && cached.first.isNotEmpty()) {
                return@withContext cached.first
            }
            diskCache?.getIfFresh<CachedExtractedStreams>("stream_bundle:${videoId}_$modeSuffix", STREAM_CACHE_TTL_MS)
                ?.takeIf { it.tracks.isNotEmpty() && now < it.expiresAtMs }
                ?.let { diskBundle ->
                    audioTracksCache[cacheKey] = diskBundle.tracks to diskBundle.expiresAtMs
                    if (diskBundle.videoTracks.isNotEmpty()) {
                        videoTracksCache[videoId] = diskBundle.videoTracks to diskBundle.expiresAtMs
                    }
                    return@withContext diskBundle.tracks
                }
        }
        fetchStreamInfoSingleFlight(videoId)
        val tracks = audioTracksCache[cacheKey]?.first
        if (tracks.isNullOrEmpty()) {
            throw IllegalStateException("No playable audio stream found for $videoId")
        }
        tracks
    }

    fun getCachedVideoTracks(videoIdOrSlug: String): List<VideoTrackOption> {
        val videoId = extractVideoId(videoIdOrSlug)
            ?: videoIdOrSlug.removePrefix("ytv_t:").removePrefix("ytv_orig:").removePrefix("ytv:")
                .removePrefix("ytc_ep:").substringBefore(":")
        val cached = videoTracksCache[videoId] ?: return emptyList()
        return if (System.currentTimeMillis() < cached.second) cached.first else emptyList()
    }

    suspend fun resolveVideoTracks(
        videoIdOrSlug: String,
        forceRefresh: Boolean = false
    ): List<VideoTrackOption> = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(videoIdOrSlug)
            ?: videoIdOrSlug.removePrefix("ytv_t:").removePrefix("ytv_orig:").removePrefix("ytv:")
                .removePrefix("ytc_ep:").substringBefore(":")
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = videoTracksCache[videoId]
            if (cached != null && now < cached.second && cached.first.isNotEmpty()) {
                return@withContext cached.first
            }
            diskCache?.getIfFresh<CachedExtractedStreams>("stream_bundle:${videoId}_hq", STREAM_CACHE_TTL_MS)
                ?.takeIf { it.videoTracks.isNotEmpty() && now < it.expiresAtMs }
                ?.let { diskBundle ->
                    videoTracksCache[videoId] = diskBundle.videoTracks to diskBundle.expiresAtMs
                    if (diskBundle.tracks.isNotEmpty()) {
                        audioTracksCache["${videoId}_tracks_hq"] = diskBundle.tracks to diskBundle.expiresAtMs
                    }
                    return@withContext diskBundle.videoTracks
                }
        }
        fetchStreamInfoSingleFlight(videoId)
        videoTracksCache[videoId]?.first.orEmpty()
    }

    suspend fun resolveMuxedVideoStreamUrl(videoIdOrSlug: String): String? = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(videoIdOrSlug)
            ?: videoIdOrSlug.removePrefix("ytv_t:").removePrefix("ytv_orig:").removePrefix("ytv:")
                .removePrefix("ytc_ep:").substringBefore(":")
        val info = runCatching { fetchStreamInfoSingleFlight(videoId) }.getOrNull() ?: return@withContext null
        info.videoStreams.orEmpty()
            .filter { !it.content.isNullOrBlank() && it.height in 240..1080 }
            .sortedByDescending { it.height }
            .firstOrNull { vs ->
                val fmt = vs.format?.suffix?.lowercase()
                fmt == "mp4" || fmt == "m4v" || vs.codec?.contains("avc", true) == true
            }?.content
            ?: info.videoStreams.orEmpty()
                .filter { !it.content.isNullOrBlank() && it.height in 240..1080 }
                .maxByOrNull { it.height }
                ?.content
    }

    suspend fun resolveAudioStreamUrl(
        videoIdOrSlug: String,
        dataSaver: Boolean = false,
        forceRefresh: Boolean = false,
        preferredTrackKey: String? = null
    ): String = withContext(Dispatchers.IO) {
        val tracks = resolveAudioTracks(videoIdOrSlug, dataSaver, forceRefresh)
        val picked = if (!preferredTrackKey.isNullOrBlank()) {
            tracks.firstOrNull { it.trackKey == preferredTrackKey } ?: tracks.first()
        } else {
            tracks.first()
        }
        picked.streamUrl
    }

    private fun extractExpireAtMs(url: String): Long? {
        val m = Regex("[?&]expire=(\\d{9,12})").find(url) ?: return null
        val epochSec = m.groupValues[1].toLongOrNull() ?: return null
        return (epochSec * 1000L - 10 * 60_000L).coerceAtLeast(System.currentTimeMillis() + 60_000L)
    }

    private fun selectBestAudioUrl(info: StreamInfo, dataSaver: Boolean = false): String? {
        return pickBestAudioStream(info.audioStreams.orEmpty(), dataSaver)?.content
    }

    fun getCachedChapters(videoIdOrSlug: String): List<DiscourseEpisode> {
        val videoId = extractVideoId(videoIdOrSlug)
            ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
        return videoChaptersCache[videoId].orEmpty()
    }

    suspend fun fetchBestSubtitleVtt(videoIdOrSlug: String): String? = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(videoIdOrSlug)
            ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
        var tracks = videoSubtitlesCache[videoId]
        if (tracks == null) {
            runCatching {
                fetchStreamInfoSingleFlight(videoId)
                tracks = videoSubtitlesCache[videoId]
            }
        }
        val list = tracks.orEmpty()
        if (list.isEmpty()) return@withContext null
        val picked = list.firstOrNull { !it.isAutoGenerated && it.languageTag.startsWith("en", true) && it.format == MediaFormat.VTT }
            ?: list.firstOrNull { !it.isAutoGenerated && it.languageTag.startsWith("hi", true) && it.format == MediaFormat.VTT }
            ?: list.firstOrNull { it.languageTag.startsWith("en", true) }
            ?: list.firstOrNull { it.languageTag.startsWith("hi", true) }
            ?: list.firstOrNull()
            ?: return@withContext null

        val subUrl = runCatching {
            val base = picked.content
            if (picked.format == MediaFormat.VTT) base
            else if (base.contains("fmt=")) base.replace(Regex("fmt=[^&]+"), "fmt=vtt")
            else if (base.contains("?")) "$base&fmt=vtt"
            else "$base?fmt=vtt"
        }.getOrNull() ?: return@withContext null

        runCatching {
            val req = okhttp3.Request.Builder()
                .url(subUrl)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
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
        totalDurationMs: Long
    ): List<Triple<String, Long, Long>> {
        if (description.isBlank()) return emptyList()
        val regex = Regex("""(?m)^\s*(?:[-•*\[]\s*)?(\d{1,2}:\d{2}(?::\d{2})?)\]?\s*[-–—|:.]?\s*(.+?)\s*$""")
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
        Regex("[?&]v=([a-zA-Z0-9_-]{11})").find(url)?.let { return it.groupValues[1] }
        Regex("youtu\\.be/([a-zA-Z0-9_-]{11})").find(url)?.let { return it.groupValues[1] }
        Regex("/shorts/([a-zA-Z0-9_-]{11})").find(url)?.let { return it.groupValues[1] }
        return null
    }

    private fun extractPlaylistId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return Regex("[?&]list=([a-zA-Z0-9_-]+)").find(url)?.groupValues?.get(1)
    }

    private fun extractChannelHandle(url: String?): String? {
        if (url.isNullOrBlank()) return null
        Regex("youtube\\.com/(@[a-zA-Z0-9._-]+)").find(url)?.let { return it.groupValues[1] }
        Regex("youtube\\.com/channel/([a-zA-Z0-9_-]+)").find(url)?.let { return it.groupValues[1] }
        Regex("youtube\\.com/c/([a-zA-Z0-9._-]+)").find(url)?.let { return "c/${it.groupValues[1]}" }
        return null
    }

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
                sourceType = ContentSource.YOUTUBE_PLAYLIST
            )
        }
        extractVideoId(text)?.let { vid ->
            return DiscourseSeries(
                slug = "ytv:$vid",
                title = "Open YouTube Audio / Video",
                language = "YouTube Audio",
                episodeCount = 1,
                imageUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                sourceType = ContentSource.YOUTUBE_VIDEO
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
                channelName = handle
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
                channelName = text
            )
        }
        val lowerText = text.lowercase()
        if ((lowerText.startsWith("https://") || lowerText.startsWith("http://")) &&
            (lowerText.endsWith(".xml") || lowerText.endsWith(".rss") ||
                lowerText.contains("/rss") || lowerText.contains("/feed") ||
                lowerText.contains("feeds.") || lowerText.contains("librivox.org/rss"))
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
                channelName = text.substringAfter("://").substringBefore("/")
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
        info.subtitles?.let { subs ->
            if (subs.isNotEmpty()) videoSubtitlesCache[videoId] = subs
        }
        val totalMs = info.duration.coerceAtLeast(0L) * 1000L
        val thumb = selectCompactThumbnailUrl(info.thumbnails, 720)
        val segs = info.streamSegments
        val parsedChaps = if (!segs.isNullOrEmpty() && segs.size >= 2) {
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
                    startPositionMs = startMs
                )
            }
        } else {
            parseChaptersFromDescription(cleanDesc, totalMs).mapIndexed { idx, (label, startMs, chapDur) ->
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
                    startPositionMs = startMs
                )
            }
        }
        if (parsedChaps.size >= 2) {
            videoChaptersCache[videoId] = parsedChaps
        }
        val sourceEval = com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
            title = info.name.orEmpty(),
            uploader = uploader,
            description = cleanDesc,
            tags = runCatching { info.tags.orEmpty() }.getOrDefault(emptyList()),
            youtubeCategory = runCatching { info.category.orEmpty() }.getOrDefault(""),
            durationMs = totalMs,
            chaptersCount = parsedChaps.size,
            isTrustedTier0 = isCuratedHandle(chHandle)
        )
        val relatedEdges = if (sourceEval.isClean && (totalMs == 0L || totalMs >= 720_000L || isCuratedHandle(chHandle))) {
            filterRelatedSpokenInfoItems(videoId, info.relatedItems.orEmpty())
        } else {
            emptyList()
        }
        if (relatedEdges.isNotEmpty()) {
            relatedGraphCache[videoId] = relatedEdges to System.currentTimeMillis()
            dao?.let { safeDao ->
                graphIoScope.launch {
                    runCatching { safeDao.upsertRelatedEdges(relatedEdges) }
                }
            }
        }
        val meta = buildEnrichedAboutAndPersist(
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
            parsedChaps = parsedChaps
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
        parsedChaps: List<DiscourseEpisode>
    ): EpisodeAboutMetadata {
        val rawTitle = info.name.orEmpty()
        val ytCategory = runCatching { info.category.orEmpty() }.getOrDefault("")
        val ytTags = runCatching { info.tags.orEmpty() }.getOrDefault(emptyList())
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(28)
        val views = info.viewCount.coerceAtLeast(0L)
        val likes = info.likeCount.coerceAtLeast(0L)
        val likeRatio = if (likes > 0L && views > 0L) (likes.toFloat() / views.toFloat()).coerceIn(0f, 0.25f) else 0f
        val subs = runCatching { info.uploaderSubscriberCount }.getOrDefault(-1L)
        val chapterLabels = parsedChaps.map { it.title }
        val classification = OshoGenreClassifier.classify(
            title = rawTitle,
            tags = ytTags,
            youtubeCategory = ytCategory,
            description = cleanDesc,
            chapters = chapterLabels,
            creatorName = uploader,
            creatorBio = cachedCh?.first.orEmpty(),
            seriesTitle = uploader,
            durationMs = totalMs
        )
        val epSlug = "ytv:$videoId"
        val seriesSlug = chHandle?.let { "ytch:$it" } ?: epSlug
        val now = System.currentTimeMillis()
        dao?.let { safeDao ->
            graphIoScope.launch {
                runCatching {
                    val craftScore = (0.40f + (likeRatio * 8f).coerceAtMost(0.40f) + if (chapterLabels.size >= 3) 0.15f else 0f)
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
                                spokenFormat = classification.spokenFormat.label
                            )
                        )
                    )
                    if (!chHandle.isNullOrBlank()) {
                        val existingCh = runCatching { safeDao.getDiscoveredChannelByHandle(chHandle) }.getOrNull()
                        val trackEval = com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                            title = rawTitle,
                            uploader = uploader,
                            description = cleanDesc,
                            tags = ytTags,
                            youtubeCategory = ytCategory,
                            durationMs = totalMs,
                            chaptersCount = parsedChaps.size,
                            isTrustedTier0 = isCuratedHandle(chHandle)
                        )
                        val trackSlop = when {
                            isCuratedHandle(chHandle) -> 0f
                            !trackEval.isClean -> 0.85f
                            trackEval.spokenQualityScore >= 0.72f && !OshoGenreTaxonomy.isOffTopicYouTubeCategory(ytCategory, rawTitle) -> 0.12f
                            else -> 0.40f // Needs multi-sample RSS audit before Hero promotion
                        }
                        val blendedSlop = if (existingCh != null && !isCuratedHandle(chHandle)) {
                            maxOf(existingCh.slopScore * 0.65f + trackSlop * 0.35f, if (!trackEval.isClean) 0.72f else 0f)
                        } else trackSlop
                        safeDao.upsertDiscoveredChannels(
                            listOf(
                                DiscoveredChannelEntity(
                                    channelHandle = chHandle,
                                    channelName = uploader,
                                    avatarUrl = cachedCh?.second ?: streamAvatar,
                                    subscriberCount = if (subs > 0L) subs else (existingCh?.subscriberCount ?: 30_000L),
                                    medianDurationMs = totalMs.coerceAtLeast(600_000L),
                                    slopScore = blendedSlop,
                                    language = detectSpokenLanguageHint("$rawTitle $uploader"),
                                    themeTagsCsv = (ytTags.take(6) + classification.orderedSubGenres).distinct().joinToString(","),
                                    lastCheckedAt = now,
                                    primaryGenreId = classification.primaryL2Id,
                                    subGenresCsv = classification.orderedSubGenres.joinToString(","),
                                    avgLikeRatio = likeRatio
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
                                    updatedAt = now
                                )
                            }
                        )
                    }
                    // Optional caption sampling when tags are sparse (lightweight SRT/VTT head read)
                    if (ytTags.size <= 2 && info.subtitles.orEmpty().isNotEmpty()) {
                        sampleSubtitleKeywordsAndUpgrade(videoId, epSlug, info, safeDao, classification.primaryL2Id)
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
            extractedEntities = classification.extractedEntities.map { it.label }
        )
    }

    private fun sampleSubtitleKeywordsAndUpgrade(
        videoId: String,
        epSlug: String,
        info: StreamInfo,
        safeDao: OshoDao,
        fallbackGenreId: String
    ) {
        val sub = info.subtitles.orEmpty()
            .firstOrNull { !it.isAutoGenerated }
            ?: info.subtitles.orEmpty().firstOrNull()
            ?: return
        val rawUrl = sub.content ?: return
        runCatching {
            val urlWithFmt = if (rawUrl.contains("fmt=")) rawUrl else "$rawUrl&fmt=vtt"
            val req = okhttp3.Request.Builder().url(urlWithFmt).build()
            val bodyText = httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
            }
            if (bodyText.isBlank()) return
            val spokenSample = bodyText.lineSequence()
                .filter { line ->
                    val t = line.trim()
                    t.isNotBlank() && !t.startsWith("WEBVTT") && !t.contains("-->") && !t.all { ch -> ch.isDigit() }
                }
                .take(55)
                .joinToString(" ")
                .replace(Regex("<[^>]+>"), " ")
                .take(1800)
            if (spokenSample.length < 120) return
            val reClass = OshoGenreClassifier.classify(
                title = info.name.orEmpty(),
                youtubeCategory = runCatching { info.category.orEmpty() }.getOrDefault(""),
                description = cleanHtmlText(info.description?.content ?: ""),
                transcriptSample = spokenSample,
                creatorName = info.uploaderName.orEmpty(),
                durationMs = info.duration.coerceAtLeast(0L) * 1000L
            )
            kotlinx.coroutines.runBlocking {
                val existing = safeDao.getEpisodeCacheBySlug(epSlug)
                if (existing != null && reClass.primaryL2Id != fallbackGenreId) {
                    safeDao.upsertEpisodes(
                        listOf(
                            existing.copy(
                                primaryGenreId = reClass.primaryL2Id,
                                subGenresCsv = reClass.orderedSubGenres.joinToString(",")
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
                                confidence = ent.confidence * 0.9f
                            )
                        }
                    )
                }
            }
        }
    }

    suspend fun fetchGenreDiscoveryBatch(
        genre: SpokenGenreL2,
        languageFilter: String = "all",
        limitPerGenre: Int = 10
    ): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        val query = when (languageFilter.lowercase()) {
            "hindi" -> genre.searchSeedHi
            "english" -> genre.searchSeedEn
            else -> if (System.currentTimeMillis() % 2L == 0L) genre.searchSeedEn else genre.searchSeedHi
        }
        val out = mutableListOf<DiscourseEpisode>()
        val channelsOut = mutableListOf<DiscoveredChannelEntity>()
        val entityOut = mutableListOf<EntityEdgeEntity>()
        val now = System.currentTimeMillis()
        networkGate.withPermit {
            runCatching {
                ensureInit()
                val yt = ServiceList.YouTube
                val qh = yt.searchQHFactory.fromQuery(query, listOf("videos"), "")
                val info = SearchInfo.getInfo(yt, qh)
                discoverySearchCursors["genre:${genre.id}"] = info.nextPage
                info.relatedItems.filterIsInstance<StreamInfoItem>()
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
                        val thumb = selectCompactThumbnailUrl(item.thumbnails, 480)
                            ?: "https://i.ytimg.com/vi/$vid/mqdefault.jpg"
                        val avatar = selectCompactThumbnailUrl(item.uploaderAvatars, 240)
                        if (!avatar.isNullOrBlank() && !chHandle.isNullOrBlank()) {
                            channelAvatarCache[chHandle] = avatar to now
                            prefs?.setCachedChannelAvatar(chHandle, avatar)
                        }
                        val cls = OshoGenreClassifier.classify(
                            title = item.name.orEmpty(),
                            description = item.shortDescription.orEmpty(),
                            creatorName = chName,
                            durationMs = durMs
                        )
                        if (cls.primaryL2Id == "unclassified_low_confidence" && cls.genreConfidence < 0.40f) {
                            return@forEachIndexed
                        }
                        val ep = DiscourseEpisode(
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
                            spokenFormat = cls.spokenFormat.label
                        )
                        out.add(ep)
                        val vidEval = com.oshostream.app.data.local.SpokenContentPurityGate.auditChannelSamples(
                            listOf(ep.title to durMs),
                            chName,
                            isTrustedTier0 = isCuratedHandle(chHandle)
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
                                    themeTagsCsv = (listOf(genre.id) + cls.orderedSubGenres).distinct().joinToString(","),
                                    lastCheckedAt = now,
                                    primaryGenreId = genre.id,
                                    subGenresCsv = cls.orderedSubGenres.joinToString(",")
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
                                    updatedAt = now
                                )
                            )
                        }
                    }
            }
        }
        dao?.let { safeDao ->
            runCatching {
                if (channelsOut.isNotEmpty()) safeDao.upsertDiscoveredChannels(channelsOut.distinctBy { it.channelHandle })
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
                                spokenFormat = ep.spokenFormat
                            )
                        }
                    )
                }
            }
        }
        out
    }

    suspend fun fetchVideoAboutMetadata(videoIdOrSlug: String): EpisodeAboutMetadata = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(videoIdOrSlug)
            ?: videoIdOrSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
        videoAboutCache[videoId]?.let { existing ->
            if (existing.channelBio.isNotBlank() || existing.channelId.isNullOrBlank()) {
                return@withContext existing
            }
        }
        diskCache?.getIfFresh<EpisodeAboutMetadata>("about:$videoId", ABOUT_DISK_TTL_MS)
            ?.takeIf { it.channelBio.isNotBlank() || it.channelId.isNullOrBlank() }
            ?.let { diskHit ->
                videoAboutCache[videoId] = diskHit
                return@withContext diskHit
            }

        val existingMeta = videoAboutCache[videoId]
        val baseMeta = existingMeta ?: run {
            fetchStreamInfoSingleFlight(videoId)
            videoAboutCache[videoId] ?: cacheAboutFromStreamInfo(videoId, fetchStreamInfoSingleFlight(videoId))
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

        val result = baseMeta.copy(
            channelAvatarUrl = chAvatar,
            channelBio = chBio
        )
        videoAboutCache[videoId] = result
        diskCache?.put("about:$videoId", result)
        result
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
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
        }.getOrDefault(
            raw.replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        )
    }

    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    private val displayDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    private fun formatUploadDate(uploadDate: DateWrapper?, textualDate: String?): String =
        estimateUploadDate(uploadDate, textualDate)?.let { date ->
            val fmt = if (date.year == java.time.LocalDate.now().year) shortDateFormatter else displayDateFormatter
            date.format(fmt)
        } ?: ""

    private fun estimateUploadDate(uploadDate: DateWrapper?, textualDate: String?): LocalDate? {
        uploadDate?.offsetDateTime()?.let {
            return it.toLocalDate()
        }
        val raw = textualDate?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val isoPrefix = raw.take(10)
        if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(isoPrefix)) {
            runCatching { return LocalDate.parse(isoPrefix) }
        }
        val cleaned = raw
            .removePrefix("Streamed live on ")
            .removePrefix("Premiered ")
            .removePrefix("Streamed ")
            .trim()
        for (pattern in listOf("MMM d, yyyy", "MMMM d, yyyy", "d MMM yyyy", "d MMMM yyyy")) {
            runCatching {
                val fmt = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)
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
        val match = Regex("(\\d+)\\s+(day|week|month|year)s?\\s+ago").find(lower)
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
     * and scores all samples through SpokenContentPurityGate before permitting non-curated channels into Home.
     */
    suspend fun auditChannelHealth(
        channelHandleOrId: String,
        uploaderName: String = "",
        subsHint: Long = -1L
    ): com.oshostream.app.data.local.ChannelAuditResult = withContext(Dispatchers.IO) {
        val cleanHandle = channelHandleOrId.trim().removePrefix("ytch:")
        if (isCuratedHandle(cleanHandle)) {
            return@withContext com.oshostream.app.data.local.ChannelAuditResult(
                slopScore = 0f,
                cleanRatio = 1f,
                avgQualityScore = 0.92f,
                medianDurationMs = 2_400_000L,
                sampleCount = 8,
                trustTier = com.oshostream.app.data.local.SpokenContentPurityGate.TRUST_TIER_SANCTUM
            )
        }
        val samples = runCatching {
            fetchChannelFeedViaRss(listOf(cleanHandle), perChannel = 8)
                .map { it.title to it.durationMs }
        }.getOrDefault(emptyList())
        val audit = com.oshostream.app.data.local.SpokenContentPurityGate.auditChannelSamples(
            samples = samples,
            uploaderName = uploaderName,
            isTrustedTier0 = false
        )
        runCatching {
            dao?.upsertDiscoveredChannel(
                DiscoveredChannelEntity(
                    channelHandle = cleanHandle,
                    channelName = uploaderName.ifBlank { cleanHandle },
                    avatarUrl = getCachedChannelAvatar(cleanHandle),
                    subscriberCount = if (subsHint > 0L) subsHint else 30_000L,
                    medianDurationMs = audit.medianDurationMs.coerceAtLeast(if (audit.sampleCount == 0) 0L else 600_000L),
                    slopScore = audit.slopScore,
                    language = detectSpokenLanguageHint("$uploaderName ${samples.joinToString(" ") { it.first }}"),
                    lastCheckedAt = System.currentTimeMillis()
                )
            )
        }
        audit
    }

    /**
     * Pillar 7: Pre-Promotion StreamInfo Verification for Hero Spotlight slots.
     * Enforces real StreamInfo category, tags, description & likeRatio checks on unvetted YouTube picks.
     */
    suspend fun inspectAndVerifyForHero(
        candidates: List<DiscourseEpisode>,
        followedChannelIds: Set<String>,
        maxNetworkInspects: Int = 3
    ): List<DiscourseEpisode> = withContext(Dispatchers.IO) {
        val approved = mutableListOf<DiscourseEpisode>()
        var remoteInspections = 0
        for (ep in candidates) {
            if (ep.sourceType == ContentSource.OSHO_WORLD ||
                ep.slug.startsWith("rss:") ||
                ep.seriesSlug.startsWith("rss:")
            ) {
                approved.add(ep)
                continue
            }
            val chHandle = ep.seriesSlug.removePrefix("ytch:").ifBlank { ep.language }
            val isTier0 = isCuratedHandle(chHandle) || followedChannelIds.contains(chHandle)
            if (isTier0) {
                val quickEval = com.oshostream.app.data.local.SpokenContentPurityGate.evaluateEpisode(ep)
                if (quickEval.isClean) approved.add(ep)
                continue
            }
            val cached = runCatching { dao?.getEpisodeCacheBySlug(ep.slug) }.getOrNull()
            if (cached != null && cached.youtubeCategory.isNotBlank()) {
                val enriched = ep.copy(
                    description = cached.description.ifBlank { ep.description },
                    youtubeCategory = cached.youtubeCategory,
                    tags = cached.tagsCsv.split(',').filter { it.isNotBlank() }.ifEmpty { ep.tags },
                    likeRatio = cached.likeRatio,
                    primaryGenreId = cached.primaryGenreId.ifBlank { ep.primaryGenreId }
                )
                val eval = com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                    title = enriched.title,
                    uploader = enriched.seriesTitle,
                    description = enriched.description,
                    tags = enriched.tags,
                    youtubeCategory = enriched.youtubeCategory,
                    durationMs = enriched.durationMs
                )
                if (eval.isClean && eval.isHeroEligible) approved.add(enriched)
                continue
            }
            val vid = extractVideoId(ep.slug) ?: continue
            if (remoteInspections >= maxNetworkInspects) {
                val fallbackEval = com.oshostream.app.data.local.SpokenContentPurityGate.evaluateEpisode(ep)
                if (fallbackEval.isClean && fallbackEval.isHeroEligible) approved.add(ep)
                continue
            }
            remoteInspections++
            val meta = runCatching {
                networkGate.withPermit { fetchVideoAboutMetadata(vid) }
            }.getOrNull()
            val enriched = if (meta != null) {
                val subText = runCatching {
                    val tracks = videoSubtitlesCache[vid].orEmpty()
                    tracks.firstOrNull { it.languageTag.startsWith("en", true) || it.languageTag.startsWith("hi", true) }
                        ?.languageTag.orEmpty()
                }.getOrDefault("")
                ep.copy(
                    description = meta.description.ifBlank { ep.description },
                    youtubeCategory = meta.youtubeCategory,
                    tags = meta.tags.ifEmpty { ep.tags },
                    likeRatio = meta.likeRatio,
                    primaryGenreId = meta.primaryGenreId.ifBlank { ep.primaryGenreId },
                    spokenFormat = meta.spokenFormat.ifBlank { ep.spokenFormat },
                    language = ep.language.ifBlank { subText }
                )
            } else ep
            val eval = com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                title = enriched.title,
                uploader = enriched.seriesTitle,
                description = enriched.description,
                tags = enriched.tags,
                youtubeCategory = enriched.youtubeCategory,
                durationMs = enriched.durationMs,
                chaptersCount = videoChaptersCache[vid]?.size ?: 0
            )
            if (eval.isClean && eval.isHeroEligible) approved.add(enriched)
        }
        approved
    }

    private fun formatMsText(ms: Long): String {
        val sec = ms / 1000L
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }
}
