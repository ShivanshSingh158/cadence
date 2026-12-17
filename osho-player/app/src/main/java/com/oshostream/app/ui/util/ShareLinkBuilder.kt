package com.oshostream.app.ui.util

import android.net.Uri
import android.util.Base64
import com.oshostream.app.BuildConfig
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

enum class ShareCardMode {
    COVER,
    QUOTE
}

sealed interface ShareTarget {
    val kindLabel: String
    val title: String
    val creator: String
    val imageUrls: List<String?>
    val sourceType: ContentSource

    data class SeriesTarget(
        val seriesSlug: String,
        override val title: String,
        override val creator: String,
        val imageUrl: String?,
        override val sourceType: ContentSource,
        val rssFeedUrl: String? = null
    ) : ShareTarget {
        override val kindLabel: String
            get() = when {
                seriesSlug.startsWith("ytch:") || sourceType == ContentSource.YOUTUBE_CHANNEL -> "CHANNEL"
                seriesSlug.startsWith("yts:") || seriesSlug.startsWith("rss:") -> "AUDIOBOOK"
                seriesSlug.startsWith("ytp:") || sourceType == ContentSource.YOUTUBE_PLAYLIST -> "SERIES"
                else -> "SERIES"
            }
        override val imageUrls: List<String?> = listOf(imageUrl)
    }

    data class EpisodeTarget(
        val episodeSlug: String,
        val seriesSlug: String,
        override val title: String,
        override val creator: String,
        val imageUrl: String?,
        override val sourceType: ContentSource,
        val currentPositionMs: Long = 0L,
        val audioUrl: String = "",
        val initialQuoteSnippet: String = "",
        val durationMs: Long = 0L
    ) : ShareTarget {
        override val kindLabel: String = "SPOKEN TALK"
        override val imageUrls: List<String?> = listOf(imageUrl)
    }

    data class PlaylistTarget(
        val playlistId: String,
        override val title: String,
        val description: String,
        override val creator: String,
        val coverUrl: String?,
        val tracks: List<DiscourseEpisode>
    ) : ShareTarget {
        override val kindLabel: String = "PLAYLIST"
        override val sourceType: ContentSource = ContentSource.OSHO_WORLD
        override val imageUrls: List<String?>
            get() = tracks.mapNotNull { it.imageUrl?.takeIf(String::isNotBlank) }
                .distinct()
                .ifEmpty { listOfNotNull(coverUrl) }
    }

    data class MixTarget(
        val mixId: String,
        override val title: String,
        override val creator: String,
        val coverUrl: String?,
        val artworkUrls: List<String?>,
        val seedSlugs: List<String>
    ) : ShareTarget {
        override val kindLabel: String = "CURATED MIX"
        override val sourceType: ContentSource = ContentSource.OSHO_WORLD
        override val imageUrls: List<String?>
            get() = artworkUrls.filterNotNull().ifEmpty { listOfNotNull(coverUrl) }
    }
}

sealed interface CadenceDeepLink {
    data class OpenSeries(
        val slug: String,
        val titleHint: String = "",
        val creatorHint: String = "",
        val feedUrl: String? = null
    ) : CadenceDeepLink

    data class OpenEpisode(
        val episodeSlug: String,
        val timestampMs: Long = 0L,
        val seriesSlugHint: String = "",
        val titleHint: String = "",
        val creatorHint: String = "",
        val imageUrlHint: String? = null
    ) : CadenceDeepLink

    data class OpenSharedPlaylist(
        val shareCode: String,
        val fallbackPayload: CompactSharedPlaylistPayload? = null
    ) : CadenceDeepLink

    data class OpenMix(
        val mixId: String,
        val seedSlugs: List<String> = emptyList(),
        val titleHint: String = ""
    ) : CadenceDeepLink

    data class ResolveShortCode(
        val kind: String,
        val shortCode: String,
        val timestampMs: Long = 0L
    ) : CadenceDeepLink
}

@Serializable
data class CompactSharedTrack(
    val g: String,
    val ss: String = "",
    val s: String = "",
    val t: String,
    val d: Long = 0L,
    val a: String = "",
    val i: String? = null
)

@Serializable
data class CompactSharedPlaylistPayload(
    val n: String,
    val desc: String = "",
    val c: String = "Cadence Listener",
    val img: String? = null,
    val tr: List<CompactSharedTrack> = emptyList()
)

object ShareLinkBuilder {

    private const val SHORT_ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"
    private const val SHORT_DIGITS = "23456789"
    private val AT_TIMESTAMP_REGEX = Regex("""^(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?$""")
    private val CLEAN_SERIES_SLUG_REGEX = Regex("""^[a-z0-9][a-z0-9\-_]{1,80}$""")
    private val QUERY_TIMESTAMP_TRIM_REGEX = Regex("""([?&])(at|t)=[^&]*""")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun shareBaseUrl(): String = BuildConfig.SHARE_BASE_URL.ifBlank { "https://cadence-share.vercel.app" }.trimEnd('/')

    fun shareHost(): String = BuildConfig.SHARE_HOST.ifBlank { "cadence-share.vercel.app" }.lowercase()

    fun deterministicShareCode(playlistId: String, ownerSalt: String = ""): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("cadence_pl:${playlistId.trim()}:${ownerSalt.trim()}".toByteArray(Charsets.UTF_8))
        return buildString(10) {
            for (i in 0 until 10) {
                append(SHORT_ALPHABET[(digest[i].toInt() and 0xFF) % SHORT_ALPHABET.length])
            }
        }
    }

    fun deterministicShortCode(kind: String, slug: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("cadence_sl:${kind.lowercase()}:${slug.trim()}".toByteArray(Charsets.UTF_8))
        val raw = buildString(8) {
            for (i in 0 until 8) {
                append(SHORT_ALPHABET[(digest[i].toInt() and 0xFF) % SHORT_ALPHABET.length])
            }
        }
        return if (raw.any { it in '2'..'9' }) {
            raw
        } else {
            val digit = SHORT_DIGITS[(digest[8].toInt() and 0xFF) % SHORT_DIGITS.length]
            digit + raw.substring(1)
        }
    }

    fun isShortCode(rawSlug: String): Boolean {
        if (rawSlug.length !in 7..12) return false
        if (rawSlug.contains(':') || rawSlug.contains('-') || rawSlug.contains('_') || rawSlug.contains('/')) {
            return false
        }
        return rawSlug.all { it in 'a'..'z' || it in '0'..'9' } && rawSlug.any { it.isDigit() }
    }

    fun formatCompactTimestamp(positionMs: Long): String {
        if (positionMs < 5_000L) return ""
        val totalSec = positionMs / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return when {
            h > 0L -> "${h}h${m}m${s}s"
            m > 0L -> "${m}m${s}s"
            else -> "${s}s"
        }
    }

    fun parseCompactTimestamp(rawAt: String?): Long {
        val clean = rawAt?.trim()?.lowercase().orEmpty()
        if (clean.isBlank()) return 0L
        val m = AT_TIMESTAMP_REGEX.matchEntire(clean) ?: return 0L
        val hours = m.groupValues[1].toLongOrNull() ?: 0L
        val mins = m.groupValues[2].toLongOrNull() ?: 0L
        val secs = m.groupValues[3].toLongOrNull() ?: 0L
        if (hours == 0L && mins == 0L && secs == 0L) return 0L
        return ((hours * 3600L) + (mins * 60L) + secs) * 1000L
    }

    fun withTimestamp(baseUrl: String, positionMs: Long, includeTimestamp: Boolean): String {
        val stripped = baseUrl
            .replace(QUERY_TIMESTAMP_TRIM_REGEX, "$1")
            .replace("?&", "?")
            .replace("&&", "&")
            .trimEnd('?', '&')
        if (!includeTimestamp || positionMs < 5_000L) return stripped
        val token = formatCompactTimestamp(positionMs)
        if (token.isBlank()) return stripped
        val sep = if ('?' in stripped) '&' else '?'
        return "$stripped${sep}at=$token"
    }

    fun buildSeriesShareUrl(target: ShareTarget.SeriesTarget): String {
        val slug = target.seriesSlug.trim()
        if (slug.startsWith("ytch:")) {
            val chId = slug.removePrefix("ytch:").trim()
            if (chId.isNotBlank() && !chId.contains('/')) {
                return "${shareBaseUrl()}/s/ch/${encodeSegment(chId)}"
            }
        }
        if (CLEAN_SERIES_SLUG_REGEX.matches(slug) && target.rssFeedUrl.isNullOrBlank()) {
            return "${shareBaseUrl()}/s/o/${encodeSegment(slug)}"
        }
        val encodedSlug = encodeSegment(slug)
        val params = buildQuery(
            "src" to target.rssFeedUrl.orEmpty().take(280),
            "ti" to if (target.rssFeedUrl.isNullOrBlank()) "" else target.title.take(60)
        )
        return "${shareBaseUrl()}/s/$encodedSlug$params"
    }

    fun buildEpisodeShareUrl(
        target: ShareTarget.EpisodeTarget,
        includeTimestamp: Boolean
    ): String {
        val slug = target.episodeSlug.trim()
        val rawYtId = extractYouTubeVideoId(slug)
        val base = if (rawYtId != null) {
            "${shareBaseUrl()}/e/v/$rawYtId"
        } else {
            val encodedSlug = encodeSegment(slug)
            val params = buildQuery(
                "s" to target.seriesSlug.take(100),
                "ti" to target.title.take(70)
            )
            "${shareBaseUrl()}/e/$encodedSlug$params"
        }
        return withTimestamp(base, target.currentPositionMs, includeTimestamp)
    }

    fun buildMixShareUrl(target: ShareTarget.MixTarget): String {
        val encodedId = encodeSegment(target.mixId)
        val seeds = target.seedSlugs.filter { it.isNotBlank() }.distinct().take(6).joinToString(",")
        val params = buildQuery(
            "seeds" to seeds,
            "ti" to target.title.take(64)
        )
        return "${shareBaseUrl()}/m/$encodedId$params"
    }

    fun buildPlaylistShareUrl(
        shareCode: String,
        target: ShareTarget.PlaylistTarget,
        includeCompactFallback: Boolean
    ): String {
        val encodedCode = encodeSegment(shareCode)
        val compact = if (includeCompactFallback) {
            encodeCompactPlaylistPayload(target)
        } else ""
        val params = if (compact.isNotBlank()) buildQuery("d" to compact) else ""
        return "${shareBaseUrl()}/p/$encodedCode$params"
    }

    fun extractYouTubeVideoId(slug: String): String? {
        val trimmed = slug.trim()
        val raw = when {
            trimmed.startsWith("ytv:") -> trimmed.removePrefix("ytv:").substringBefore(':')
            trimmed.startsWith("ytc_ep:") -> trimmed.removePrefix("ytc_ep:").substringBefore(':')
            else -> return null
        }.trim()
        return raw.takeIf { it.length in 8..16 && it.all { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' } }
    }

    fun encodeCompactPlaylistPayload(target: ShareTarget.PlaylistTarget): String {
        val compactObj = CompactSharedPlaylistPayload(
            n = target.title.take(80),
            desc = target.description.take(120),
            c = target.creator.ifBlank { "Cadence Listener" }.take(40),
            img = target.coverUrl ?: target.tracks.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl,
            tr = target.tracks.take(20).map { ep ->
                CompactSharedTrack(
                    g = ep.slug,
                    ss = ep.seriesSlug,
                    s = ep.seriesTitle.take(48),
                    t = ep.title.take(90),
                    d = ep.durationMs,
                    a = if (ep.audioUrl == ep.slug) "" else ep.audioUrl.take(220),
                    i = ep.imageUrl?.take(200)
                )
            }
        )
        return runCatching {
            val raw = json.encodeToString(compactObj).toByteArray(Charsets.UTF_8)
            val baos = ByteArrayOutputStream()
            GZIPOutputStream(baos).use { it.write(raw) }
            Base64.encodeToString(baos.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }.getOrDefault("")
    }

    fun decodeCompactPlaylistPayload(encoded: String?): CompactSharedPlaylistPayload? {
        val clean = encoded?.trim().takeIf { !it.isNullOrBlank() } ?: return null
        return runCatching {
            val bytes = Base64.decode(clean, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val rawJson = runCatching {
                GZIPInputStream(ByteArrayInputStream(bytes)).bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrElse {
                String(bytes, Charsets.UTF_8)
            }
            json.decodeFromString<CompactSharedPlaylistPayload>(rawJson)
        }.getOrNull()
    }

    fun parseIncomingUri(uriString: String?): CadenceDeepLink? {
        val raw = uriString?.trim().takeIf { !it.isNullOrBlank() } ?: return null
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val segments = uri.pathSegments.orEmpty()

        val (kind, slug) = when {
            scheme == "oshostream" && host == "open" && segments.size >= 2 -> {
                segments[0].lowercase() to segments.drop(1).joinToString("/")
            }
            (scheme == "https" || scheme == "http") &&
                (host == shareHost() || host.endsWith(".vercel.app") && host.startsWith("cadence-share")) &&
                segments.size >= 2 -> {
                segments[0].lowercase() to segments.drop(1).joinToString("/")
            }
            else -> return null
        }

        val cleanSlug = Uri.decode(slug).trim()
        if (cleanSlug.isBlank()) return null

        val tsMs = parseCompactTimestamp(uri.getQueryParameter("at"))
            .takeIf { it > 0L }
            ?: uri.getQueryParameter("t")?.toLongOrNull()?.coerceAtLeast(0L)
            ?: 0L

        if (kind in setOf("e", "s", "m") && isShortCode(cleanSlug)) {
            return CadenceDeepLink.ResolveShortCode(
                kind = kind,
                shortCode = cleanSlug.lowercase(),
                timestampMs = tsMs
            )
        }

        val normalizedSlug = when {
            kind == "e" && cleanSlug.startsWith("v/") -> "ytv:${cleanSlug.removePrefix("v/")}"
            kind == "s" && cleanSlug.startsWith("ch/") -> "ytch:${cleanSlug.removePrefix("ch/")}"
            kind == "s" && cleanSlug.startsWith("o/") -> cleanSlug.removePrefix("o/")
            else -> cleanSlug
        }

        return when (kind) {
            "s" -> CadenceDeepLink.OpenSeries(
                slug = normalizedSlug,
                titleHint = uri.getQueryParameter("ti").orEmpty(),
                creatorHint = uri.getQueryParameter("c").orEmpty(),
                feedUrl = uri.getQueryParameter("src")?.takeIf { it.isNotBlank() }
            )
            "e" -> CadenceDeepLink.OpenEpisode(
                episodeSlug = normalizedSlug,
                timestampMs = tsMs,
                seriesSlugHint = uri.getQueryParameter("s").orEmpty(),
                titleHint = uri.getQueryParameter("ti").orEmpty(),
                creatorHint = uri.getQueryParameter("c").orEmpty(),
                imageUrlHint = uri.getQueryParameter("img")?.takeIf { it.isNotBlank() }
            )
            "p" -> CadenceDeepLink.OpenSharedPlaylist(
                shareCode = normalizedSlug,
                fallbackPayload = decodeCompactPlaylistPayload(uri.getQueryParameter("d"))
            )
            "m" -> CadenceDeepLink.OpenMix(
                mixId = normalizedSlug,
                seedSlugs = uri.getQueryParameter("seeds")
                    ?.split(',')
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty(),
                titleHint = uri.getQueryParameter("ti").orEmpty()
            )
            else -> null
        }
    }

    fun compactTracksToEpisodes(payload: CompactSharedPlaylistPayload): List<DiscourseEpisode> {
        return payload.tr.mapIndexed { idx, t ->
            val src = inferSourceTypeFromSlug(t.g)
            val resolvedAudio = t.a.ifBlank {
                if (t.g.startsWith("ytv:") || t.g.startsWith("ytc_ep:")) t.g else ""
            }
            DiscourseEpisode(
                slug = t.g,
                seriesSlug = t.ss.ifBlank { t.g },
                seriesTitle = t.s.ifBlank { payload.n },
                title = t.t,
                index = idx + 1,
                durationText = if (t.d > 0L) formatDuration(t.d) else "",
                durationMs = t.d,
                audioUrl = resolvedAudio,
                imageUrl = t.i ?: payload.img,
                sourceType = src
            )
        }
    }

    private fun encodeSegment(raw: String): String =
        URLEncoder.encode(raw, "UTF-8").replace("+", "%20")

    private fun buildQuery(vararg pairs: Pair<String, String>): String {
        val nonEmpty = pairs.filter { it.second.isNotBlank() }
        if (nonEmpty.isEmpty()) return ""
        return nonEmpty.joinToString("&", prefix = "?") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
    }
}
