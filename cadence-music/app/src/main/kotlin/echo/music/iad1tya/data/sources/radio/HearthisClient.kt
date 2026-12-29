package echo.music.iad1tya.data.sources.radio

import android.content.Context
import android.content.SharedPreferences
import echo.music.iad1tya.net.CadenceHttpClient
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Anonymous read-only Hearthis.at API v2 client for DJ mixes and live sets.
 * Respects 429 Retry-After cooldowns, enforces 4s/5s/8s timeouts, caches results for 30 minutes,
 * and drops malformed or non-HTTPS items cleanly so the shelf never crashes or shows broken rows.
 */
object HearthisClient {
  private const val BASE_URL = "https://api-v2.hearthis.at"
  private const val PREFS_NAME = "cadence_hearthis_cache"
  private const val KEY_COOLDOWN_UNTIL = "cooldown_until_ms"
  private const val KEY_CACHE_PREFIX = "mixes_"
  private const val KEY_CACHE_TIME_PREFIX = "mixes_at_"
  private const val CACHE_TTL_MS = 30L * 60L * 1000L // 30 minutes
  private const val MIN_COOLDOWN_SEC = 30L
  private const val MAX_COOLDOWN_SEC = 3600L
  private const val MIN_MIX_DURATION_SEC = 60
  private const val USER_AGENT =
    "CadenceMusic/Android (https://github.com/ShivanshSingh158/cadence)"

  private val json = Json { ignoreUnknownKeys = true }

  @Volatile private var prefs: SharedPreferences? = null
  @Volatile private var cooldownUntilMs: Long = 0L

  private val defaultClient: OkHttpClient by lazy {
    CadenceHttpClient.base
      .newBuilder()
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(5, TimeUnit.SECONDS)
      .callTimeout(8, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  fun init(context: Context) {
    val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs = sp
    cooldownUntilMs = sp.getLong(KEY_COOLDOWN_UNTIL, 0L)
  }

  /**
   * Fetches DJ mixes strictly tailored to [category]:
   * - `TOP` uses the global popular feed.
   * - Categories with empty `mixQueries` (like `NEWS`) return empty with zero network calls.
   * - Language/mood categories (`HINDI`, `PUNJABI`, `ENGLISH`, etc.) query Hearthis.at search,
   *   dedupe & relevance-rank results, cache for 30 minutes, and NEVER fall back to unrelated
   *   global Trance/Deep House sets when no regional mixes exist.
   */
  suspend fun fetchMixesForCategory(
    category: RadioCategory,
    count: Int = 15,
    client: OkHttpClient = defaultClient,
    baseUrlOverride: String? = null,
    nowMs: Long = System.currentTimeMillis(),
  ): RadioFetchResult<HearthisMix> =
    withContext(Dispatchers.IO) {
      if (category == RadioCategory.TOP) {
        return@withContext fetchPopularMixes(
          count = count,
          client = client,
          baseUrlOverride = baseUrlOverride,
          nowMs = nowMs,
        )
      }
      val queries = category.mixQueries
      if (queries.isEmpty()) {
        return@withContext RadioFetchResult(items = emptyList(), fromStaleCache = false)
      }

      val cacheKey = "cat_${category.name.lowercase()}"
      val cached = readCachedMixes(cacheKey)
      val cachedAt = readCachedTime(cacheKey)
      if (!cached.isNullOrEmpty() && (nowMs - cachedAt) in 0 until CACHE_TTL_MS) {
        cached.forEach { RadioStreamRegistry.registerMix(it, nowMs) }
        return@withContext RadioFetchResult(items = cached, fromStaleCache = false)
      }

      if (nowMs < cooldownUntilMs) {
        return@withContext if (!cached.isNullOrEmpty()) {
          cached.forEach { RadioStreamRegistry.registerMix(it, nowMs) }
          RadioFetchResult(items = cached, fromStaleCache = true, failed = true)
        } else {
          RadioFetchResult(items = emptyList(), fromStaleCache = false, failed = true)
        }
      }

      val base = baseUrlOverride ?: BASE_URL
      val safeCount = count.coerceIn(5, 25)
      val merged = LinkedHashMap<String, HearthisMix>()
      val keywords = queries.flatMap { it.lowercase().split(" ") }.filter { it.length >= 3 }.distinct()
      var anyNetworkSuccess = false

      for (q in queries) {
        if (nowMs < cooldownUntilMs) break
        val url = "$base/search/?t=${encode(q)}&type=tracks&page=1&count=$safeCount"
        val body = executeGet(url, client, nowMs) ?: continue
        anyNetworkSuccess = true
        parseMixesJson(body).forEach { mix ->
          merged.putIfAbsent(mix.id, mix)
        }
        if (merged.size >= safeCount) break
      }

      val ranked =
        merged.values
          .sortedByDescending { mix ->
            val hay = "${mix.title} ${mix.genre} ${mix.artistName}".lowercase()
            keywords.count { kw -> hay.contains(kw) }
          }
          .take(safeCount)

      if (ranked.isNotEmpty()) {
        writeCachedMixes(cacheKey, ranked, nowMs)
        ranked.forEach { RadioStreamRegistry.registerMix(it, nowMs) }
        return@withContext RadioFetchResult(items = ranked, fromStaleCache = false)
      }

      if (!anyNetworkSuccess && !cached.isNullOrEmpty()) {
        cached.forEach { RadioStreamRegistry.registerMix(it, nowMs) }
        return@withContext RadioFetchResult(items = cached, fromStaleCache = true, failed = true)
      }

      RadioFetchResult(items = emptyList(), fromStaleCache = false, failed = !anyNetworkSuccess)
    }

  suspend fun fetchPopularMixes(
    genre: String? = null,
    count: Int = 15,
    client: OkHttpClient = defaultClient,
    baseUrlOverride: String? = null,
    nowMs: Long = System.currentTimeMillis(),
  ): RadioFetchResult<HearthisMix> =
    withContext(Dispatchers.IO) {
      val cleanGenre = genre?.trim()?.lowercase().orEmpty()
      val cacheKey = if (cleanGenre.isNotBlank()) "genre_$cleanGenre" else "popular"
      val base = baseUrlOverride ?: BASE_URL
      val safeCount = count.coerceIn(5, 25)
      val url =
        if (cleanGenre.isNotBlank()) {
          "$base/categories/${encode(cleanGenre)}/?type=popular&page=1&count=$safeCount"
        } else {
          "$base/feed/?type=popular&page=1&count=$safeCount"
        }
      fetchWithCache(cacheKey, url, client, nowMs)
    }

  suspend fun searchMixes(
    query: String,
    count: Int = 15,
    client: OkHttpClient = defaultClient,
    baseUrlOverride: String? = null,
    nowMs: Long = System.currentTimeMillis(),
  ): RadioFetchResult<HearthisMix> =
    withContext(Dispatchers.IO) {
      val cleanQuery = query.trim()
      if (cleanQuery.isBlank()) return@withContext fetchPopularMixes(count = count, client = client, baseUrlOverride = baseUrlOverride, nowMs = nowMs)
      val base = baseUrlOverride ?: BASE_URL
      val safeCount = count.coerceIn(5, 25)
      val url = "$base/search/?t=${encode(cleanQuery)}&page=1&count=$safeCount"
      fetchWithCache("q_${cleanQuery.lowercase()}", url, client, nowMs)
    }

  private fun fetchWithCache(
    cacheKey: String,
    url: String,
    client: OkHttpClient,
    nowMs: Long,
  ): RadioFetchResult<HearthisMix> {
    val cached = readCachedMixes(cacheKey)
    val cachedAt = readCachedTime(cacheKey)
    if (!cached.isNullOrEmpty() && (nowMs - cachedAt) in 0 until CACHE_TTL_MS) {
      cached.forEach { RadioStreamRegistry.registerMix(it, nowMs) }
      return RadioFetchResult(items = cached, fromStaleCache = false)
    }

    if (nowMs < cooldownUntilMs) {
      return if (!cached.isNullOrEmpty()) {
        cached.forEach { RadioStreamRegistry.registerMix(it, nowMs) }
        RadioFetchResult(items = cached, fromStaleCache = true, failed = true)
      } else {
        RadioFetchResult(items = emptyList(), fromStaleCache = false, failed = true)
      }
    }

    val body = executeGet(url, client, nowMs)

    if (body != null) {
      val parsed = parseMixesJson(body)
      if (parsed.isNotEmpty()) {
        writeCachedMixes(cacheKey, parsed, nowMs)
        parsed.forEach { RadioStreamRegistry.registerMix(it, nowMs) }
        return RadioFetchResult(items = parsed, fromStaleCache = false)
      }
    }

    return if (!cached.isNullOrEmpty()) {
      cached.forEach { RadioStreamRegistry.registerMix(it, nowMs) }
      RadioFetchResult(items = cached, fromStaleCache = true, failed = true)
    } else {
      RadioFetchResult(items = emptyList(), fromStaleCache = false, failed = true)
    }
  }

  private fun executeGet(url: String, client: OkHttpClient, nowMs: Long): String? =
    runCatching {
      val request =
        Request.Builder()
          .url(url)
          .header("User-Agent", USER_AGENT)
          .header("Accept", "application/json")
          .build()
      client.newCall(request).execute().use { response ->
        if (response.code == 429) {
          val retryAfterSec =
            response.header("Retry-After")?.toLongOrNull()?.coerceIn(MIN_COOLDOWN_SEC, MAX_COOLDOWN_SEC)
              ?: 120L
          setCooldownUntil(nowMs + retryAfterSec * 1000L)
          return@use null
        }
        if (!response.isSuccessful) return@use null
        response.body?.string()
      }
    }.getOrNull()

  internal fun parseMixesJson(raw: String): List<HearthisMix> {
    val array = runCatching { json.parseToJsonElement(raw) as? JsonArray }.getOrNull() ?: return emptyList()
    val result = mutableListOf<HearthisMix>()
    val seenIds = HashSet<String>()
    for (element in array) {
      val obj = element as? JsonObject ?: continue
      val id = obj.str("id")?.trim()?.takeIf { it.isNotBlank() } ?: continue
      if (!seenIds.add(id)) continue

      val title = obj.str("title")?.trim()?.takeIf { it.isNotBlank() } ?: continue
      val streamUrl = obj.str("stream_url")?.trim().orEmpty()
      if (!streamUrl.startsWith("https://", ignoreCase = true)) continue

      val duration = obj.int("duration") ?: 0
      if (duration <= MIN_MIX_DURATION_SEC) continue

      val userObj = obj["user"] as? JsonObject
      val artistName =
        userObj?.str("username")?.trim()?.takeIf { it.isNotBlank() }
          ?: obj.str("username")?.trim().orEmpty()
      val artworkUrl =
        listOf(obj.str("artwork_url"), obj.str("thumb"))
          .firstOrNull { !it.isNullOrBlank() && it.trim().startsWith("https://") }
          ?.trim()
      result +=
        HearthisMix(
          id = id,
          title = title,
          artistName = artistName,
          genre = obj.str("genre")?.trim().orEmpty(),
          durationSec = duration,
          streamUrl = streamUrl,
          artworkUrl = artworkUrl,
          permalinkUrl = obj.str("permalink_url")?.trim()?.takeIf { it.startsWith("https://") },
        )
    }
    return result
  }

  internal fun isInCooldown(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs < cooldownUntilMs

  internal fun resetForTests() {
    prefs = null
    cooldownUntilMs = 0L
  }

  private fun setCooldownUntil(untilMs: Long) {
    cooldownUntilMs = untilMs
    prefs?.edit()?.putLong(KEY_COOLDOWN_UNTIL, untilMs)?.apply()
  }

  private fun readCachedMixes(cacheKey: String): List<HearthisMix>? {
    val raw = prefs?.getString("$KEY_CACHE_PREFIX$cacheKey", null) ?: return null
    return runCatching { json.decodeFromString<List<HearthisMix>>(raw) }.getOrNull()
  }

  private fun readCachedTime(cacheKey: String): Long =
    prefs?.getLong("$KEY_CACHE_TIME_PREFIX$cacheKey", 0L) ?: 0L

  private fun writeCachedMixes(cacheKey: String, mixes: List<HearthisMix>, nowMs: Long) {
    prefs?.edit()
      ?.putString("$KEY_CACHE_PREFIX$cacheKey", json.encodeToString(mixes))
      ?.putLong("$KEY_CACHE_TIME_PREFIX$cacheKey", nowMs)
      ?.apply()
  }

  private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

  private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

  private fun JsonObject.int(key: String): Int? {
    val prim = this[key] as? JsonPrimitive ?: return null
    return prim.intOrNull ?: prim.contentOrNull?.toIntOrNull()
  }
}
