package com.music.echo.extensions

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.net.CadenceHttpClient
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.executeCancellable
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class AddonEndpoint(
  val id: String,
  val name: String,
  val url: String,
  val enabled: Boolean = true,
  val fallbackUrls: List<String> = emptyList(),
)

@Serializable
data class AddonSearchResponse(
  val tracks: List<AddonTrack> = emptyList(),
)

@Serializable
data class AddonTrack(
  val id: String = "",
  val title: String = "",
  val artist: String = "",
  val duration: Int? = null,
  val artworkURL: String? = null,
  val albumArtworkURL: String? = null,
)

@Serializable
data class AddonStreamResponse(
  val url: String = "",
  val format: String = "",
  val quality: String = "",
  val streamQuality: String = "",
  val audioQuality: String = "",
  val codec: String? = null,
  val sourceTag: String? = null,
)

@Serializable
data class AddonManifest(
  val id: String = "",
  val name: String = "",
  val version: String = "",
)

@Singleton
class ExtensionManager
@Inject
constructor(
  @ApplicationContext private val context: Context,
) {
  /**
   * Addon requests run inside the player's blocking resolve path, so a configured-but-unreachable
   * host must fail fast instead of stacking several default 10s timeouts per base and delaying the
   * YouTube fallback.
   */
  private val httpClient =
    CadenceHttpClient.playbackResolve.newBuilder()
      .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
      .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
      .callTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
      .dns(
        object : okhttp3.Dns {
          override fun lookup(hostname: String): List<java.net.InetAddress> {
            val system =
              runCatching { okhttp3.Dns.SYSTEM.lookup(hostname) }
                .getOrDefault(emptyList())
            if (system.isNotEmpty()) return CadenceHttpClient.filterByIpVersion(system)
            // Hardcoded Vercel anycast IPv4s are fallback-only when system DNS fails/returns empty,
            // so IPv6-only carriers and split-horizon DNS keep working normally.
            if (hostname.endsWith(".vercel.app", ignoreCase = true)) {
              val vercelFallback =
                listOfNotNull(
                  runCatching { java.net.InetAddress.getByName("76.76.21.21") }.getOrNull(),
                  runCatching { java.net.InetAddress.getByName("76.76.21.22") }.getOrNull(),
                )
              if (vercelFallback.isNotEmpty()) return vercelFallback
            }
            return CadenceHttpClient.filterByIpVersion(okhttp3.Dns.SYSTEM.lookup(hostname))
          }
        },
      )
      .build()
  private val ADDONS_KEY = stringPreferencesKey("extensions_addons_list")
  private val json = Json { ignoreUnknownKeys = true }

    /** When the host last answered 429/503, "too many requests right now". */
    @Volatile
    private var lastRateLimitAtMs = 0L

    private val hostCooldownPrefs by lazy {
      context.applicationContext.getSharedPreferences("extension_host_health", Context.MODE_PRIVATE)
    }

    private val hostCooldownUntilMs =
      java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Long>>().apply {
        val now = System.currentTimeMillis()
        runCatching {
          hostCooldownPrefs.all.forEach { (key, value) ->
            val raw = (value as? String) ?: return@forEach
            val parts = raw.split(':')
            if (parts.size == 2) {
              val setAt = parts[0].toLongOrNull() ?: return@forEach
              val durationMs = parts[1].toLongOrNull() ?: return@forEach
              if (echo.music.iad1tya.utils.cipher.PlayerConfigStore.withinWindow(now, setAt, durationMs)) {
                put(key, setAt to durationMs)
              }
            }
          }
        }
      }

    private val fastFailoverClient by lazy {
      httpClient.newBuilder()
        .connectTimeout(2500, java.util.concurrent.TimeUnit.MILLISECONDS)
        .readTimeout(4000, java.util.concurrent.TimeUnit.MILLISECONDS)
        .callTimeout(5000, java.util.concurrent.TimeUnit.MILLISECONDS)
        .build()
    }

    private fun isHostOnCooldown(baseUrl: String): Boolean {
      val key = baseUrl.trimEnd('/')
      val (setAt, durationMs) = hostCooldownUntilMs[key] ?: return false
      if (
        echo.music.iad1tya.utils.cipher.PlayerConfigStore.withinWindow(
          System.currentTimeMillis(),
          setAt,
          durationMs,
        )
      ) {
        return true
      }
      hostCooldownUntilMs.remove(key)
      hostCooldownPrefs.edit().remove(key).apply()
      return false
    }

    private fun markHostCooldown(baseUrl: String, durationMs: Long = 45_000L) {
      val key = baseUrl.trimEnd('/')
      val setAt = System.currentTimeMillis()
      hostCooldownUntilMs[key] = setAt to durationMs
      hostCooldownPrefs.edit().putString(key, "$setAt:$durationMs").apply()
    }

    private fun clearHostCooldown(baseUrl: String) {
      val key = baseUrl.trimEnd('/')
      hostCooldownUntilMs.remove(key)
      hostCooldownPrefs.edit().remove(key).apply()
    }

    fun activeCooldownCount(): Int {
      val now = System.currentTimeMillis()
      return hostCooldownUntilMs.values.count { (setAt, dur) ->
        echo.music.iad1tya.utils.cipher.PlayerConfigStore.withinWindow(now, setAt, dur)
      }
    }

    suspend fun testEndpoint(baseUrl: String): echo.music.iad1tya.data.sources.extra.SourceHealthResult =
      withContext(Dispatchers.IO) {
        val clean = sanitizeUrl(baseUrl).trimEnd('/')
        val start = System.currentTimeMillis()
        runCatching {
          val req = Request.Builder().url("$clean/manifest.json").build()
          fastFailoverClient.newCall(req).execute().use { resp ->
            val ms = System.currentTimeMillis() - start
            if (resp.isSuccessful) {
              clearHostCooldown(clean)
              echo.music.iad1tya.data.sources.extra.SourceHealthResult(clean, true, ms, "OK • ${ms}ms")
            } else {
              markHostCooldown(clean, if (resp.code == 429) 60_000L else 45_000L)
              echo.music.iad1tya.data.sources.extra.SourceHealthResult(clean, false, ms, "HTTP ${resp.code}")
            }
          }
        }.getOrElse { err ->
          val ms = System.currentTimeMillis() - start
          markHostCooldown(clean, 45_000L)
          echo.music.iad1tya.data.sources.extra.SourceHealthResult(clean, false, ms, err.javaClass.simpleName)
        }
      }

    /**
     * True while the add-on host is still pacing requests. A lookup while it is would only extend
     * the pacing window, and the song can play from YouTube at once instead.
     */
    fun isPacing(now: Long = System.currentTimeMillis()): Boolean =
        lastRateLimitAtMs != 0L &&
          echo.music.iad1tya.utils.cipher.PlayerConfigStore.withinWindow(
            now,
            lastRateLimitAtMs,
            RATE_LIMIT_COOLDOWN_MS,
          )

    /** The host answered 429/503: recorded once, so the caller can skip it for a while. */
    @androidx.annotation.VisibleForTesting
    internal fun noteRateLimit(code: Int, now: Long = System.currentTimeMillis()) {
        lastRateLimitAtMs = now
        android.util.Log.i("ExtensionManager", "Add-on host is pacing requests (HTTP $code)")
    }

    private fun isPacingStatus(code: Int): Boolean = code == 429 || code == 503

  fun sanitizeUrl(url: String): String {
    var u = url.trim()
    if (!u.startsWith("http://") && !u.startsWith("https://")) {
      u = "https://$u"
    }
    u = u.removeSuffix("/")
    if (u.endsWith("/manifest.json", ignoreCase = true)) {
      u = u.substringBeforeLast("/manifest.json")
    }
    return u.removeSuffix("/")
  }

  val addonsFlow: kotlinx.coroutines.flow.Flow<List<AddonEndpoint>>
    get() =
      context.dataStore.data.map { prefs ->
        val jsonStr = prefs[ADDONS_KEY] ?: "[]"
        try {
          json.decodeFromString<List<AddonEndpoint>>(jsonStr).map {
            it.copy(url = sanitizeUrl(it.url))
          }
        } catch (_: Exception) {
          emptyList()
        }
      }

  suspend fun getAddons(): List<AddonEndpoint> = addonsFlow.first()

  suspend fun hasEnabledAddons(): Boolean = getAddons().any { it.enabled }

  suspend fun fetchAddonName(baseUrl: String): String? =
    withContext(Dispatchers.IO) {
      try {
        val manifestUrl = "${baseUrl.removeSuffix("/")}/manifest.json"
        val request = Request.Builder().url(manifestUrl).build()
        val response = httpClient.newCall(request).execute()
        response.use { res ->
          val body = res.body?.string()
          if (res.isSuccessful && !body.isNullOrEmpty()) {
            val manifest = json.decodeFromString<AddonManifest>(body)
            if (manifest.name.isNotBlank()) return@withContext manifest.name
          }
        }
      } catch (e: Exception) {
        android.util.Log.w(
          "ExtensionManager",
          "Could not fetch manifest for $baseUrl: ${e.message}",
        )
      }
      null
    }

  suspend fun addAddon(endpoint: AddonEndpoint) {
    val sanitizedUrl = sanitizeUrl(endpoint.url)
    val resolvedName =
      if (endpoint.name.isBlank()) {
        fetchAddonName(sanitizedUrl) ?: "Custom Addon"
      } else {
        endpoint.name
      }
    val current = getAddons().toMutableList()
    current.add(endpoint.copy(name = resolvedName, url = sanitizedUrl))
    context.dataStore.edit {
      it[ADDONS_KEY] = json.encodeToString(current)
    }
  }

  suspend fun toggleAddon(id: String, enabled: Boolean) {
    val current = getAddons().map { if (it.id == id) it.copy(enabled = enabled) else it }
    context.dataStore.edit {
      it[ADDONS_KEY] = json.encodeToString(current)
    }
  }

  suspend fun removeAddon(id: String) {
    val current = getAddons().filter { it.id != id }
    context.dataStore.edit {
      it[ADDONS_KEY] = json.encodeToString(current)
    }
  }

  private fun baseUrlFor(addon: AddonEndpoint): String = sanitizeUrl(addon.url)

  private fun encodeQuery(value: String): String = URLEncoder.encode(value, "UTF-8")

  /**
   * Robust addon-track parsing. The public track id itself is base64url and contains `_`/`-`, so a
   * naive split("_") breaks. Match by addon id prefix.
   */
  private fun findAddonForFullId(
    fullId: String,
    addons: List<AddonEndpoint>,
  ): Pair<AddonEndpoint, String>? {
    if (!fullId.startsWith("addon_")) return null
    val rest = fullId.removePrefix("addon_")
    // Longest addon-id match first so similar prefixes don't collide.
    for (addon in addons.sortedByDescending { it.id.length }) {
      if (rest == addon.id) return addon to ""
      if (rest.startsWith(addon.id + "_")) {
        return addon to rest.removePrefix(addon.id + "_")
      }
    }
    return null
  }

  private fun selectBestMatch(
    tracks: List<AddonTrack>,
    title: String,
    artist: String,
    durationMs: Long?,
  ): AddonTrack? =
    TrackMatcher.selectBestMatch(
      candidates =
        tracks
          .filter { it.id.isNotBlank() && it.title.isNotBlank() }
          .map { TrackMatcher.MatchCandidate(it, it.title, it.artist, it.duration) },
      title = title,
      artist = artist,
      durationMs = durationMs,
    )

  suspend fun search(query: String): List<SongItem> =
    withContext(Dispatchers.IO) {
      val addons = getAddons().filter { it.enabled }
      val results = mutableListOf<SongItem>()

      for (addon in addons) {
        try {
          val baseUrl = baseUrlFor(addon)
          val searchUrl = "${baseUrl.removeSuffix("/")}/search?q=${encodeQuery(query)}"
          val request = Request.Builder().url(searchUrl).build()
          httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string()
            if (response.isSuccessful && !body.isNullOrEmpty()) {
              val addonResponse: AddonSearchResponse = json.decodeFromString(body)
              val addonResults = addonResponse.tracks
              results.addAll(
                addonResults.map {
                  SongItem(
                    id = "addon_${addon.id}_${it.id}",
                    title = it.title,
                    artists = listOf(Artist(name = it.artist, id = null)),
                    thumbnail = it.artworkURL ?: it.albumArtworkURL ?: "",
                    duration = it.duration,
                  )
                },
              )
            } else if (isPacingStatus(response.code)) {
              noteRateLimit(response.code)
              markHostCooldown(baseUrl, RATE_LIMIT_COOLDOWN_MS)
            }
          }
        } catch (ce: kotlinx.coroutines.CancellationException) {
          throw ce
        } catch (e: Exception) {
          timber.log.Timber.tag("ExtensionManager").w(e, "Addon search failed for ${addon.name}")
        }
      }
      results
    }

  suspend fun getStreamUrl(fullId: String): String? =
    withContext(Dispatchers.IO) {
      // fullId format: addon_{addonId}_{trackId}; trackId itself may contain "_".
      val addons = getAddons().filter { it.enabled }
      val (addon, trackId) = findAddonForFullId(fullId, addons) ?: return@withContext null
      if (trackId.isBlank()) return@withContext null

      try {
        val baseUrl = baseUrlFor(addon)
        // BitChord contract is /stream/:id (path param), not /stream?id=.
        // Encoded as a single path segment so ? # / in ids can't split the URL.
        val streamUrlReq =
          "${baseUrl.removeSuffix("/")}/stream/${Uri.encode(trackId)}?quality=LOSSLESS"
        val request = Request.Builder().url(streamUrlReq).build()
        httpClient.newCall(request).execute().use { response ->
          val body = response.body?.string()
          if (response.isSuccessful && !body.isNullOrEmpty()) {
            val streamRes: AddonStreamResponse = json.decodeFromString(body)
            return@withContext streamRes.url
          } else if (isPacingStatus(response.code)) {
            noteRateLimit(response.code)
            markHostCooldown(baseUrl, RATE_LIMIT_COOLDOWN_MS)
          }
        }
      } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
      } catch (e: Exception) {
        timber.log.Timber.tag("ExtensionManager").w(e, "Addon stream fetch failed for ${addon.name}")
      }
      null
    }

  private fun cleanTitleForSearch(title: String): String = TrackMatcher.cleanTitleForSearch(title)

  /**
   * Resolves a playable add-on stream for the requested track.
   *
   * When [preferredAddonId] identifies an enabled provider, only that provider is queried. A
   * missing or disabled preferred provider is treated as Automatic and searches all enabled
   * providers. A miss returns null rather than silently selecting a different source.
   */
  suspend fun resolveStream(
    title: String?,
    artist: String?,
    duration: Long?,
    videoId: String,
    preferredAddonId: String? = null,
  ): AddonStreamResponse? =
    withContext(Dispatchers.IO) {
      val addons = getAddons().filter { it.enabled }
      val preferredAddon = addons.firstOrNull { it.id == preferredAddonId }
      val selectedAddons = if (preferredAddon == null) addons else listOf(preferredAddon)
      if (selectedAddons.isEmpty()) return@withContext null

      if (videoId.startsWith("addon_")) {
        val directMatch = findAddonForFullId(videoId, selectedAddons)
        if (directMatch != null && directMatch.second.isNotBlank()) {
          val (targetAddon, trackId) = directMatch
          val streamUrlReq =
            "${baseUrlFor(targetAddon).removeSuffix("/")}/stream/${Uri.encode(trackId)}?quality=LOSSLESS"
          return@withContext fetchStream(streamUrlReq)
        } else if (preferredAddonId == null) {
          return@withContext null
        }
        // When another provider is explicitly selected, the original add-on
        // ID cannot be reused. Continue below and match the queue metadata.
      }

      if (title == null || artist == null) return@withContext null

      val candidates = TrackMatcher.buildSearchQueries(title, artist).take(MAX_PLAYBACK_QUERIES)

      // Cap total addon resolution latency at 8s so slow third-party hosts fail over promptly.
      kotlinx.coroutines.withTimeoutOrNull(RESOLVE_GLOBAL_BUDGET_MS) {
      for (addon in selectedAddons) {
        val configuredBases =
          (listOf(baseUrlFor(addon)) + addon.fallbackUrls.map(::sanitizeUrl))
            .filter { it.isNotBlank() }
            .distinct()
        val searchBases = buildList {
          for (configured in configuredBases) {
            if (configured !in this) add(configured)
            val hostRoot = stripSourcePrefix(configured)
            if (hostRoot != null) {
              BASE_ALTERNATIVES.forEach { alternative ->
                val candidate = hostRoot + alternative
                if (candidate !in this) add(candidate)
              }
            }
          }
        }

        for (searchBase in searchBases) {
          if (isHostOnCooldown(searchBase)) {
            android.util.Log.i("LosslessDiag", "Addon skip $searchBase (cooldown)")
            continue
          }
          var match: AddonTrack? = null
          var skipRemainingQueriesForBase = false
          for ((query, wantTitle, wantArtist) in candidates) {
            android.util.Log.d("ExtensionManager", "Searching add-on $searchBase for $query")
            val searchUrl = "${searchBase.removeSuffix("/")}/search?q=${encodeQuery(query)}"
            val searchResponse =
              try {
                fastFailoverClient.executeCancellable(Request.Builder().url(searchUrl).build())
              } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
              } catch (e: Exception) {
                // Skip this base on ANY timeout or connection failure instead of multiplying retries.
                if (isHostUnreachable(e) || e is java.net.SocketTimeoutException) {
                  markHostCooldown(searchBase)
                  android.util.Log.e(
                    "ExtensionManager",
                    "Add-on connection/timeout failed for $searchBase",
                    e,
                  )
                  skipRemainingQueriesForBase = true
                  break
                }
                android.util.Log.e(
                  "ExtensionManager",
                  "Add-on search request failed for $searchBase",
                  e,
                )
                break
              }

            val currentMatch =
              try {
                searchResponse.use { response ->
                  val body = response.body?.string()
                  if (!response.isSuccessful || body.isNullOrEmpty()) {
                    if (isPacingStatus(response.code)) {
                      noteRateLimit(response.code)
                      val retryAfterMs =
                        response.header("Retry-After")?.trim()?.toLongOrNull()
                          ?.coerceIn(5L, 900L)?.times(1000L) ?: RATE_LIMIT_COOLDOWN_MS
                      markHostCooldown(searchBase, retryAfterMs)
                      skipRemainingQueriesForBase = true
                    } else if (response.code >= 500 || response.code == 401 || response.code == 403) {
                      // HTTP 404 means this track is missing on the host, NOT that the host is down.
                      markHostCooldown(searchBase)
                      skipRemainingQueriesForBase = true
                    }
                    android.util.Log.e(
                      "ExtensionManager",
                      "Search failed: ${response.code} from $searchBase",
                    )
                    null
                  } else {
                    selectBestMatch(
                      json.decodeFromString<AddonSearchResponse>(body).tracks,
                      wantTitle,
                      wantArtist,
                      duration,
                    )
                  }
                }
              } catch (e: Exception) {
                android.util.Log.e("ExtensionManager", "Add-on response failed for $searchBase", e)
                null
              }

            if (currentMatch != null) {
              match = currentMatch
              break
            }
            if (skipRemainingQueriesForBase) break
          }

          val matchedTrack = match
          if (matchedTrack == null) {
            android.util.Log.e(
              "ExtensionManager",
              "No reliable add-on match for $title - $artist on $searchBase",
            )
            continue
          }
          android.util.Log.d(
            "ExtensionManager",
            "Matched track: ${matchedTrack.title} by ${matchedTrack.artist}. Fetching stream...",
          )
          val streamUrlReq =
            "${searchBase.removeSuffix("/")}/stream/${Uri.encode(matchedTrack.id)}?quality=LOSSLESS"
          val streamData = fetchStream(streamUrlReq)?.copy(sourceTag = "addon:${addon.id}")
          if (streamData != null) return@withTimeoutOrNull streamData
        }
      }
      null
      }
    }

  private suspend fun fetchStream(url: String): AddonStreamResponse? =
    try {
      fastFailoverClient.executeCancellable(Request.Builder().url(url).build()).use { response ->
        val body = response.body?.string()
        if (response.isSuccessful && !body.isNullOrEmpty()) {
          json.decodeFromString<AddonStreamResponse>(body)
        } else {
          if (isPacingStatus(response.code)) {
            noteRateLimit(response.code)
          }
          android.util.Log.e(
            "ExtensionManager",
            "Stream request failed: ${response.code} ${response.message}",
          )
          null
        }
      }
    } catch (ce: kotlinx.coroutines.CancellationException) {
      throw ce
    } catch (e: Exception) {
      android.util.Log.e("ExtensionManager", "Add-on stream request failed", e)
      null
    }

  /**
   * True when [e], thrown by `Call.execute()`, means the host itself could not be reached (DNS,
   * refused, no route, connect timeout). Only these apply to every base on the same host; read
   * timeouts, TLS and protocol errors come from a reachable server and may not affect the other
   * prefixes.
   */
  private fun isHostUnreachable(e: Exception): Boolean =
    when (e) {
      is java.net.UnknownHostException,
      is java.net.ConnectException,
      is java.net.NoRouteToHostException -> true
      // OkHttp reports a connect timeout as SocketTimeoutException("connect timed out"),
      // the same type as a read timeout, so tell them apart by message.
      is java.net.SocketTimeoutException ->
        e.message?.contains("connect", ignoreCase = true) == true
      else -> false
    }

  /**
   * Removes a trailing BitChord source prefix ("/a", "/b", "/c") from a base URL.
   *
   * Only the last path segment is considered: a plain substring search would also match inside the
   * scheme ("https://host" contains "/a" in "//a…"), which truncated the URL to "https:/" and
   * produced unusable candidates.
   */
  private fun stripSourcePrefix(baseUrl: String): String? {
    val trimmed = baseUrl.removeSuffix("/")
    val lastSlash = trimmed.lastIndexOf('/')
    if (lastSlash < 0) return null
    val schemeEnd = trimmed.indexOf("://")
    // Do not treat the scheme separator as a path segment boundary.
    if (schemeEnd >= 0 && lastSlash <= schemeEnd + 2) return null
    val lastSegment = trimmed.substring(lastSlash + 1)
    return if (SOURCE_PREFIXES.contains(lastSegment)) {
      trimmed.substring(0, lastSlash)
    } else {
      null
    }
  }

  private companion object {
    const val RATE_LIMIT_COOLDOWN_MS = 2 * 60_000L
    const val RESOLVE_GLOBAL_BUDGET_MS = 3_500L
    const val MAX_PLAYBACK_QUERIES = 2

    /** Isolated BitChord source prefixes tried when the configured one fails. */
    val BASE_ALTERNATIVES = listOf("", "/c", "/a")
    val SOURCE_PREFIXES = setOf("a", "b", "c")
  }
}
