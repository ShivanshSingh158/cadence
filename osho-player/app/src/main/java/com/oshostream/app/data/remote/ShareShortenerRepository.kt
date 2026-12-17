package com.oshostream.app.data.remote

import com.oshostream.app.data.local.AuthSessionManager
import com.oshostream.app.ui.util.CadenceDeepLink
import com.oshostream.app.ui.util.ShareLinkBuilder
import com.oshostream.app.ui.util.ShareTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Mints and resolves clean ~40-character short URLs (`cadence-share.vercel.app/<kind>/<code>`)
 * via `/api/shorten` and Supabase `public.share_links`, with instant canonical local fallback.
 */
class ShareShortenerRepository(
    private val authSessionManager: AuthSessionManager,
    baseHttpClient: OkHttpClient
) {
    private val httpClient = baseHttpClient.newBuilder()
        .connectTimeout(1500, TimeUnit.MILLISECONDS)
        .readTimeout(1800, TimeUnit.MILLISECONDS)
        .callTimeout(2200, TimeUnit.MILLISECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val mintedCache = ConcurrentHashMap<String, String>()

    suspend fun shortenOrFallback(target: ShareTarget): String = withContext(Dispatchers.IO) {
        val (kind, canonicalSlug, fallbackUrl) = when (target) {
            is ShareTarget.EpisodeTarget -> Triple(
                "e",
                target.episodeSlug.trim(),
                ShareLinkBuilder.buildEpisodeShareUrl(target, includeTimestamp = false)
            )
            is ShareTarget.SeriesTarget -> Triple(
                "s",
                target.seriesSlug.trim(),
                ShareLinkBuilder.buildSeriesShareUrl(target)
            )
            is ShareTarget.MixTarget -> Triple(
                "m",
                target.mixId.trim(),
                ShareLinkBuilder.buildMixShareUrl(target)
            )
            is ShareTarget.PlaylistTarget -> {
                val code = ShareLinkBuilder.deterministicShareCode(target.playlistId)
                Triple(
                    "p",
                    code,
                    ShareLinkBuilder.buildPlaylistShareUrl(code, target, includeCompactFallback = true)
                )
            }
        }
        val cacheKey = "$kind:$canonicalSlug"
        mintedCache[cacheKey]?.let { return@withContext it }

        val shortCode = if (target is ShareTarget.PlaylistTarget) {
            ShareLinkBuilder.deterministicShareCode(target.playlistId)
        } else {
            ShareLinkBuilder.deterministicShortCode(kind, canonicalSlug)
        }

        val payloadObj = buildJsonObject {
            put("kind", kind)
            put("slug", canonicalSlug)
            put("preferredCode", shortCode)
            put("title", target.title.take(140))
            put("creator", target.creator.take(90))
            target.imageUrls.firstOrNull { !it.isNullOrBlank() }?.let { put("imageUrl", it.take(360)) }
            when (target) {
                is ShareTarget.EpisodeTarget -> {
                    put("seriesSlug", target.seriesSlug.take(200))
                    if (target.initialQuoteSnippet.isNotBlank()) {
                        put("extra", buildJsonObject { put("quote", target.initialQuoteSnippet.take(240)) })
                    }
                }
                is ShareTarget.SeriesTarget -> {
                    target.rssFeedUrl?.let { put("feedUrl", it.take(360)) }
                }
                is ShareTarget.MixTarget -> {
                    put("extra", buildJsonObject {
                        put("seeds", buildJsonArray {
                            target.seedSlugs.take(8).forEach { add(JsonPrimitive(it)) }
                        })
                    })
                }
                is ShareTarget.PlaylistTarget -> Unit
            }
        }

        val mintedUrl = runCatching {
            val req = Request.Builder()
                .url("${ShareLinkBuilder.shareBaseUrl()}/api/shorten")
                .header("Content-Type", "application/json")
                .post(payloadObj.toString().toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                val obj = json.parseToJsonElement(body).jsonObject
                obj["url"]?.jsonPrimitive?.contentOrNull?.takeIf { it.startsWith("http") }
            }
        }.getOrNull()

        if (!mintedUrl.isNullOrBlank()) {
            mintedCache[cacheKey] = mintedUrl
            return@withContext mintedUrl
        }
        fallbackUrl
    }

    suspend fun resolveShortCode(link: CadenceDeepLink.ResolveShortCode): CadenceDeepLink? = withContext(Dispatchers.IO) {
        val supa = authSessionManager.supabaseClient
        if (supa.isConfigured) {
            val row = supa.selectPublicRows(
                table = "share_links",
                queryParams = "short_code=eq.${link.shortCode}&select=*&limit=1"
            ).getOrNull()?.firstOrNull() as? JsonObject
            if (row != null) {
                return@withContext mapRowToDeepLink(
                    kind = row["kind"]?.jsonPrimitive?.contentOrNull ?: link.kind,
                    slug = row["target_slug"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    seriesSlug = row["series_slug"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    title = row["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    creator = row["creator"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    imageUrl = (row["image_url"] as? JsonPrimitive)?.contentOrNull,
                    feedUrl = (row["feed_url"] as? JsonPrimitive)?.contentOrNull,
                    extra = row["extra_json"] as? JsonObject,
                    timestampMs = link.timestampMs
                )
            }
        }

        runCatching {
            val req = Request.Builder()
                .url("${ShareLinkBuilder.shareBaseUrl()}/${link.kind}/${link.shortCode}?format=json")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                mapRowToDeepLink(
                    kind = obj["kind"]?.jsonPrimitive?.contentOrNull ?: link.kind,
                    slug = obj["slug"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    seriesSlug = obj["seriesSlug"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    creator = obj["creator"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                    imageUrl = (obj["imageUrl"] as? JsonPrimitive)?.contentOrNull,
                    feedUrl = (obj["feedUrl"] as? JsonPrimitive)?.contentOrNull,
                    extra = obj["extra"] as? JsonObject,
                    timestampMs = link.timestampMs
                )
            }
        }.getOrNull()
    }

    private fun mapRowToDeepLink(
        kind: String,
        slug: String,
        seriesSlug: String,
        title: String,
        creator: String,
        imageUrl: String?,
        feedUrl: String?,
        extra: JsonObject?,
        timestampMs: Long
    ): CadenceDeepLink? {
        if (slug.isBlank()) return null
        return when (kind.lowercase()) {
            "e" -> CadenceDeepLink.OpenEpisode(
                episodeSlug = slug,
                timestampMs = timestampMs,
                seriesSlugHint = seriesSlug,
                titleHint = title,
                creatorHint = creator,
                imageUrlHint = imageUrl?.takeIf { it.isNotBlank() }
            )
            "s" -> CadenceDeepLink.OpenSeries(
                slug = slug,
                titleHint = title,
                creatorHint = creator,
                feedUrl = feedUrl?.takeIf { it.isNotBlank() }
            )
            "m" -> {
                val seeds = (extra?.get("seeds") as? JsonArray)
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    .orEmpty()
                CadenceDeepLink.OpenMix(
                    mixId = slug,
                    seedSlugs = seeds,
                    titleHint = title
                )
            }
            "p" -> CadenceDeepLink.OpenSharedPlaylist(shareCode = slug)
            else -> null
        }
    }
}
