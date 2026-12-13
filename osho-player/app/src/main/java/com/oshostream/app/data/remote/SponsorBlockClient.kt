package com.oshostream.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class SponsorSegment(
    val uuid: String,
    val startMs: Long,
    val endMs: Long,
    val category: String
) {
    val label: String
        get() = when (category.lowercase()) {
            "sponsor" -> "Sponsor"
            "intro" -> "Intro"
            "outro" -> "Outro"
            "selfpromo" -> "Self-Promo"
            "interaction" -> "Reminder"
            else -> category.replaceFirstChar { it.uppercase() }
        }
}

data class DeArrowBranding(
    val cleanTitle: String?,
    val timestampSec: Double?
)

/**
 * Clean privacy-preserving REST client for public SponsorBlock (`/api/skipSegments/{sha256Prefix}`)
 * and DeArrow (`/api/branding`) APIs using OshoStream's shared OkHttpClient (zero third-party
 * dependencies).
 */
object SponsorBlockClient {
    private const val BASE_URL = "https://sponsor.ajay.app/api"
    private val json = Json { ignoreUnknownKeys = true }
    private val segmentCache = ConcurrentHashMap<String, List<SponsorSegment>>()
    private val deArrowCache = ConcurrentHashMap<String, DeArrowBranding>()

    fun sha256Prefix4(videoId: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(videoId.toByteArray(Charsets.UTF_8))
        return buildString(4) {
            append(String.format("%02x", digest[0]))
            append(String.format("%02x", digest[1]))
        }
    }

    /**
     * Parses either direct `/api/skipSegments?videoID=...` array or hashed
     * `/api/skipSegments/{hashPrefix}` response array filtered to [targetVideoId] (if provided).
     */
    fun parseSkipSegmentsJson(
        rawJson: String,
        targetVideoId: String? = null,
        allowedCategories: Set<String> = emptySet()
    ): List<SponsorSegment> {
        if (rawJson.isBlank()) return emptyList()
        val parsed = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonArray
            ?: return emptyList()

        val result = mutableListOf<SponsorSegment>()
        for (elem in parsed) {
            val obj = elem as? JsonObject ?: continue
            val segmentsArr = if (obj.containsKey("segments")) {
                val vid = obj["videoID"]?.jsonPrimitive?.content
                if (!targetVideoId.isNullOrBlank() && vid != targetVideoId) continue
                obj["segments"]?.jsonArray ?: continue
            } else {
                // Unhashed format: element itself is a segment object
                listOf(obj)
            }
            for (segElem in segmentsArr) {
                val segObj = segElem as? JsonObject ?: continue
                val cat = segObj["category"]?.jsonPrimitive?.content?.lowercase() ?: continue
                if (allowedCategories.isNotEmpty() && cat !in allowedCategories) continue
                val span = segObj["segment"]?.jsonArray ?: continue
                if (span.size < 2) continue
                val startSec = span[0].jsonPrimitive.doubleOrNull ?: continue
                val endSec = span[1].jsonPrimitive.doubleOrNull ?: continue
                val startMs = (startSec * 1000.0).toLong().coerceAtLeast(0L)
                val endMs = (endSec * 1000.0).toLong().coerceAtLeast(0L)
                if (endMs <= startMs + 750L) continue
                val uuid = segObj["UUID"]?.jsonPrimitive?.content ?: "${cat}_$startMs"
                result.add(SponsorSegment(uuid = uuid, startMs = startMs, endMs = endMs, category = cat))
            }
        }
        return normalizeAndMergeSegments(result)
    }

    /**
     * Removes malformed/zero-length segments, clamps boundaries, and merges overlapping or
     * adjacent (< 2s) segments of the same category so auto-skip never double-jumps.
     */
    fun normalizeAndMergeSegments(segments: List<SponsorSegment>): List<SponsorSegment> {
        if (segments.isEmpty()) return emptyList()
        val valid = segments
            .filter { it.uuid.isNotBlank() && it.startMs >= 0L && it.endMs > it.startMs + 750L }
            .sortedBy { it.startMs }
        if (valid.isEmpty()) return emptyList()
        val merged = mutableListOf<SponsorSegment>()
        for (seg in valid) {
            val prev = merged.lastOrNull()
            if (prev != null &&
                prev.category.equals(seg.category, ignoreCase = true) &&
                seg.startMs <= prev.endMs + 2_000L
            ) {
                merged[merged.lastIndex] = prev.copy(endMs = maxOf(prev.endMs, seg.endMs))
            } else {
                merged.add(seg)
            }
        }
        return merged
    }

    fun findActiveSegment(
        segments: List<SponsorSegment>,
        positionMs: Long,
        ignoredUuids: Set<String>
    ): SponsorSegment? {
        if (segments.isEmpty()) return null
        return segments.firstOrNull { seg ->
            seg.uuid !in ignoredUuids &&
                positionMs >= seg.startMs &&
                positionMs < (seg.endMs - 600L)
        }
    }

    fun parseDeArrowBrandingJson(rawJson: String): DeArrowBranding? {
        if (rawJson.isBlank()) return null
        val root = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() as? JsonObject
            ?: return null
        val titles = root["titles"]?.jsonArray
        val firstTitleObj = titles?.firstOrNull() as? JsonObject
        val votes = firstTitleObj?.get("votes")?.jsonPrimitive?.content?.toIntOrNull() ?: 0
        val cleanTitle = firstTitleObj?.get("title")?.jsonPrimitive?.content
            ?.replace(">", "")
            ?.trim()
            ?.takeIf { it.isNotBlank() && votes >= 0 }

        val thumbs = root["thumbnails"]?.jsonArray
        val firstThumbObj = thumbs?.firstOrNull() as? JsonObject
        val ts = firstThumbObj?.get("timestamp")?.jsonPrimitive?.doubleOrNull
        return if (cleanTitle != null || ts != null) DeArrowBranding(cleanTitle, ts) else null
    }

    suspend fun fetchSegments(
        httpClient: OkHttpClient,
        videoId: String,
        categories: Set<String>
    ): List<SponsorSegment> = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.length < 6) return@withContext emptyList()
        val cacheKey = "${cleanId}_${categories.sorted().joinToString(",")}"
        segmentCache[cacheKey]?.let { return@withContext it }

        val prefix = sha256Prefix4(cleanId)
        val catsJson = categories.ifEmpty { setOf("sponsor", "intro", "outro", "selfpromo") }
            .joinToString(",", "[", "]") { "\"$it\"" }
        val encodedCats = URLEncoder.encode(catsJson, "UTF-8")
        val url = "$BASE_URL/skipSegments/$prefix?categories=$encodedCats"

        val parsed = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Cadence/1.0 (SponsorBlock Client)")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList<SponsorSegment>()
                val body = resp.body?.string().orEmpty()
                parseSkipSegmentsJson(body, targetVideoId = cleanId, allowedCategories = categories)
            }
        }.getOrDefault(emptyList())

        if (segmentCache.size > 256) segmentCache.clear()
        segmentCache[cacheKey] = parsed
        parsed
    }

    suspend fun fetchDeArrowTitle(
        httpClient: OkHttpClient,
        videoId: String
    ): DeArrowBranding? = withContext(Dispatchers.IO) {
        val cleanId = videoId.trim()
        if (cleanId.length < 6) return@withContext null
        deArrowCache[cleanId]?.let { return@withContext it }
        val url = "$BASE_URL/branding?videoID=$cleanId"
        val parsed = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Cadence/1.0 (DeArrow Client)")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                parseDeArrowBrandingJson(resp.body?.string().orEmpty())
            }
        }.getOrNull()
        if (parsed != null) {
            if (deArrowCache.size > 256) deArrowCache.clear()
            deArrowCache[cleanId] = parsed
        }
        parsed
    }
}
