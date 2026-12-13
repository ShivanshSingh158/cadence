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
        val initialQuoteSnippet: String = ""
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

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun shareBaseUrl(): String = BuildConfig.SHARE_BASE_URL.ifBlank { "https://cadence-share.vercel.app" }.trimEnd('/')

    fun shareHost(): String = BuildConfig.SHARE_HOST.ifBlank { "cadence-share.vercel.app" }.lowercase()

    fun deterministicShareCode(playlistId: String, ownerSalt: String = ""): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("cadence_pl:${playlistId.trim()}:${ownerSalt.trim()}".toByteArray(Charsets.UTF_8))
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        return buildString(10) {
            for (i in 0 until 10) {
                append(alphabet[(digest[i].toInt() and 0xFF) % alphabet.length])
            }
        }
    }

    fun buildSeriesShareUrl(target: ShareTarget.SeriesTarget): String {
        val encodedSlug = encodeSegment(target.seriesSlug)
        val params = buildQuery(
            "ti" to target.title.take(90),
            "c" to target.creator.take(50),
            "img" to target.imageUrl.orEmpty().take(240),
            "src" to target.rssFeedUrl.orEmpty().take(280)
        )
        return "${shareBaseUrl()}/s/$encodedSlug$params"
    }

    fun buildEpisodeShareUrl(
        target: ShareTarget.EpisodeTarget,
        includeTimestamp: Boolean
    ): String {
        val encodedSlug = encodeSegment(target.episodeSlug)
        val ts = if (includeTimestamp && target.currentPositionMs >= 5_000L) target.currentPositionMs.toString() else ""
        val params = buildQuery(
            "t" to ts,
            "s" to target.seriesSlug.take(120),
            "ti" to target.title.take(90),
            "c" to target.creator.take(50),
            "img" to target.imageUrl.orEmpty().take(240)
        )
        return "${shareBaseUrl()}/e/$encodedSlug$params"
    }

    fun buildMixShareUrl(target: ShareTarget.MixTarget): String {
        val encodedId = encodeSegment(target.mixId)
        val seeds = target.seedSlugs.filter { it.isNotBlank() }.distinct().take(8).joinToString(",")
        val params = buildQuery(
            "seeds" to seeds,
            "ti" to target.title.take(80),
            "img" to target.coverUrl.orEmpty().take(240)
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
        val params = buildQuery(
            "ti" to target.title.take(80),
            "c" to target.creator.take(50),
            "d" to compact
        )
        return "${shareBaseUrl()}/p/$encodedCode$params"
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

        return when (kind) {
            "s" -> CadenceDeepLink.OpenSeries(
                slug = cleanSlug,
                titleHint = uri.getQueryParameter("ti").orEmpty(),
                creatorHint = uri.getQueryParameter("c").orEmpty(),
                feedUrl = uri.getQueryParameter("src")?.takeIf { it.isNotBlank() }
            )
            "e" -> CadenceDeepLink.OpenEpisode(
                episodeSlug = cleanSlug,
                timestampMs = uri.getQueryParameter("t")?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                seriesSlugHint = uri.getQueryParameter("s").orEmpty(),
                titleHint = uri.getQueryParameter("ti").orEmpty(),
                creatorHint = uri.getQueryParameter("c").orEmpty(),
                imageUrlHint = uri.getQueryParameter("img")?.takeIf { it.isNotBlank() }
            )
            "p" -> CadenceDeepLink.OpenSharedPlaylist(
                shareCode = cleanSlug,
                fallbackPayload = decodeCompactPlaylistPayload(uri.getQueryParameter("d"))
            )
            "m" -> CadenceDeepLink.OpenMix(
                mixId = cleanSlug,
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
