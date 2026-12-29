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
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Keyless Radio Browser client with HTTPS mirror discovery, strict 4s/5s/8s timeouts,
 * 30-minute disk cache, HTTPS-only stream filtering, and 24-hour dead-station exclusion.
 */
object RadioBrowserClient {
  private const val PREFS_NAME = "cadence_radio_browser_cache"
  private const val KEY_MIRRORS = "mirrors_v1"
  private const val KEY_MIRRORS_AT = "mirrors_at_ms"
  private const val KEY_CACHE_PREFIX = "stations_"
  private const val KEY_CACHE_TIME_PREFIX = "stations_at_"
  private const val CACHE_TTL_MS = 30L * 60L * 1000L // 30 minutes
  private const val MIRROR_TTL_MS = 24L * 60L * 60L * 1000L // 24 hours
  private const val MAX_MIRROR_ATTEMPTS = 2
  private const val MIN_BITRATE_KBPS = 48
  private const val USER_AGENT =
    "CadenceMusic/Android (https://github.com/ShivanshSingh158/cadence)"

  private val DEFAULT_MIRRORS =
    listOf(
      "https://de1.api.radio-browser.info",
      "https://fi1.api.radio-browser.info",
      "https://nl1.api.radio-browser.info",
      "https://at1.api.radio-browser.info",
    )

  private val json = Json { ignoreUnknownKeys = true }

  @Volatile private var prefs: SharedPreferences? = null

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
    prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  suspend fun fetchStations(
    category: RadioCategory = RadioCategory.TOP,
    query: String = "",
    limit: Int = 25,
    client: OkHttpClient = defaultClient,
    mirrorsOverride: List<String>? = null,
    nowMs: Long = System.currentTimeMillis(),
  ): RadioFetchResult<RadioStation> =
    withContext(Dispatchers.IO) {
      val cleanQuery = query.trim()
      val cacheKey =
        if (cleanQuery.isNotBlank()) "q_${cleanQuery.lowercase()}"
        else "cat_${category.name.lowercase()}"

      val cached = readCachedStations(cacheKey)
      val cachedAt = readCachedTime(cacheKey)
      val isFresh = cached != null && (nowMs - cachedAt) in 0 until CACHE_TTL_MS
      if (isFresh) {
        val filtered = filterPlayableStations(cached, nowMs)
        if (filtered.isNotEmpty()) {
          filtered.forEach { RadioStreamRegistry.registerStation(it, nowMs) }
          return@withContext RadioFetchResult(items = filtered, fromStaleCache = false)
        }
      }

      val pathAndQuery = buildStationPath(category, cleanQuery, limit)
      val mirrors = mirrorsOverride?.takeIf { it.isNotEmpty() } ?: getHealthyMirrors(client, nowMs)

      for (baseUrl in mirrors.take(MAX_MIRROR_ATTEMPTS)) {
        val body = executeGet("$baseUrl$pathAndQuery", client) ?: continue
        val parsed = parseStationsJson(body, nowMs)
        if (parsed.isNotEmpty()) {
          writeCachedStations(cacheKey, parsed, nowMs)
          parsed.forEach { RadioStreamRegistry.registerStation(it, nowMs) }
          return@withContext RadioFetchResult(items = parsed, fromStaleCache = false)
        }
      }

      // Outage fallback: serve stale disk cache if available, otherwise return empty cleanly
      val staleFiltered = cached?.let { filterPlayableStations(it, nowMs) }.orEmpty()
      if (staleFiltered.isNotEmpty()) {
        staleFiltered.forEach { RadioStreamRegistry.registerStation(it, nowMs) }
        RadioFetchResult(items = staleFiltered, fromStaleCache = true, failed = true)
      } else {
        RadioFetchResult(items = emptyList(), fromStaleCache = false, failed = true)
      }
    }

  /**
   * Silent best-effort click ping required by Radio Browser etiquette. Never throws or blocks playback.
   */
  suspend fun pingStationClick(stationUuid: String, client: OkHttpClient = defaultClient) =
    withContext(Dispatchers.IO) {
      val cleanUuid = stationUuid.removePrefix(RADIO_MEDIA_PREFIX).trim()
      if (cleanUuid.isBlank()) return@withContext
      val mirror = cachedMirrorList().firstOrNull() ?: DEFAULT_MIRRORS.first()
      runCatching {
        val request =
          Request.Builder()
            .url("$mirror/json/url/${encode(cleanUuid)}")
            .post(ByteArray(0).toRequestBody(null))
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().close()
      }
    }

  internal fun parseStationsJson(raw: String, nowMs: Long = System.currentTimeMillis()): List<RadioStation> {
    val array = runCatching { json.parseToJsonElement(raw) as? JsonArray }.getOrNull() ?: return emptyList()
    val result = mutableListOf<RadioStation>()
    val seenUrls = HashSet<String>()
    for (element in array) {
      val obj = element as? JsonObject ?: continue
      val uuid = obj.str("stationuuid") ?: continue
      if (RadioStreamRegistry.isStationDead(uuid, nowMs)) continue

      val name = obj.str("name")?.trim()?.takeIf { it.isNotBlank() } ?: continue
      val resolvedUrl = (obj.str("url_resolved") ?: obj.str("url"))?.trim().orEmpty()
      if (!isAllowedStreamUrl(resolvedUrl)) continue

      val bitrate = obj.int("bitrate") ?: 0
      if (bitrate in 1 until MIN_BITRATE_KBPS) continue

      val lastCheckOk = obj.int("lastcheckok") ?: 1
      if (lastCheckOk != 1) continue

      if (!seenUrls.add(resolvedUrl)) continue
      result +=
        RadioStation(
          uuid = uuid,
          name = name,
          streamUrl = resolvedUrl,
          faviconUrl = obj.str("favicon")?.trim()?.takeIf { it.startsWith("https://") },
          homepageUrl = obj.str("homepage")?.trim()?.takeIf { it.isNotBlank() },
          country = obj.str("country")?.trim().orEmpty(),
          language = obj.str("language")?.trim().orEmpty(),
          tags = obj.str("tags")?.trim().orEmpty(),
          bitrateKbps = bitrate,
          codec = obj.str("codec")?.trim().orEmpty(),
        )
    }
    return result
  }

  internal fun isAllowedStreamUrl(url: String): Boolean {
    if (!url.startsWith("https://", ignoreCase = true)) return false
    val path = url.substringBefore("?").substringBefore("#").lowercase()
    // Skip legacy playlist wrappers that ExoPlayer cannot always stream directly
    if (path.endsWith(".pls") || path.endsWith(".asx") || path.endsWith(".ram") || path.endsWith(".m3u")) {
      return false
    }
    return true
  }

  private fun buildStationPath(category: RadioCategory, query: String, limit: Int): String {
    val safeLimit = limit.coerceIn(5, 40)
    val params = mutableListOf(
      "hidebroken=true",
      "order=clickcount",
      "reverse=true",
      "limit=$safeLimit",
      "lastcheckok=1",
    )
    if (query.isNotBlank()) {
      params += "name=${encode(query)}"
    } else {
      category.tag?.let { params += "tag=${encode(it)}" }
      category.countryCode?.let { params += "countrycode=${encode(it)}" }
      category.language?.let { params += "language=${encode(it)}" }
    }
    return "/json/stations/search?${params.joinToString("&")}"
  }

  private fun getHealthyMirrors(client: OkHttpClient, nowMs: Long): List<String> {
    val sp = prefs
    val savedAt = sp?.getLong(KEY_MIRRORS_AT, 0L) ?: 0L
    val cached = cachedMirrorList()
    if (cached.isNotEmpty() && (nowMs - savedAt) in 0 until MIRROR_TTL_MS) {
      return cached
    }
    val raw = executeGet("https://all.api.radio-browser.info/json/servers", client)
    if (raw != null) {
      val discovered =
        runCatching { json.parseToJsonElement(raw) as? JsonArray }
          .getOrNull()
          ?.mapNotNull { el ->
            val host = (el as? JsonObject)?.str("name")?.trim()?.takeIf { it.isNotBlank() }
              ?: return@mapNotNull null
            if (host.contains("api.radio-browser.info")) "https://$host" else null
          }
          ?.distinct()
          ?.sortedBy { host ->
            when {
              host.contains("de1.") -> 0
              host.contains("fi1.") -> 1
              host.contains("nl1.") -> 2
              host.contains("at1.") -> 3
              else -> 4
            }
          }
          .orEmpty()
      if (discovered.isNotEmpty()) {
        sp?.edit()
          ?.putString(KEY_MIRRORS, json.encodeToString(discovered))
          ?.putLong(KEY_MIRRORS_AT, nowMs)
          ?.apply()
        return discovered
      }
    }
    return DEFAULT_MIRRORS
  }

  private fun cachedMirrorList(): List<String> {
    val raw = prefs?.getString(KEY_MIRRORS, null) ?: return emptyList()
    return runCatching { json.decodeFromString<List<String>>(raw) }.getOrNull().orEmpty()
  }

  private fun executeGet(url: String, client: OkHttpClient): String? =
    runCatching {
      val request =
        Request.Builder()
          .url(url)
          .header("User-Agent", USER_AGENT)
          .header("Accept", "application/json")
          .build()
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return null
        response.body?.string()
      }
    }.getOrNull()

  private fun filterPlayableStations(stations: List<RadioStation>, nowMs: Long): List<RadioStation> =
    stations.filter { isAllowedStreamUrl(it.streamUrl) && !RadioStreamRegistry.isStationDead(it.uuid, nowMs) }

  private fun readCachedStations(cacheKey: String): List<RadioStation>? {
    val raw = prefs?.getString("$KEY_CACHE_PREFIX$cacheKey", null) ?: return null
    return runCatching { json.decodeFromString<List<RadioStation>>(raw) }.getOrNull()
  }

  private fun readCachedTime(cacheKey: String): Long =
    prefs?.getLong("$KEY_CACHE_TIME_PREFIX$cacheKey", 0L) ?: 0L

  private fun writeCachedStations(cacheKey: String, stations: List<RadioStation>, nowMs: Long) {
    prefs?.edit()
      ?.putString("$KEY_CACHE_PREFIX$cacheKey", json.encodeToString(stations))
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
