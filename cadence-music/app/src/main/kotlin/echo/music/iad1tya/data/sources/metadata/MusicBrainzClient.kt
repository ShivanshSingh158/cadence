package echo.music.iad1tya.data.sources.metadata

import android.content.Context
import android.content.SharedPreferences
import com.music.echo.extensions.TrackMatcher
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.net.CadenceHttpClient
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Request
import timber.log.Timber

@Serializable
data class VerifiedTrackMetadata(
  val recordingMbid: String = "",
  val artistMbid: String? = null,
  val isrc: String? = null,
  val albumTitle: String? = null,
  val releaseDate: String? = null,
  val recordLabel: String? = null,
  val songwriters: List<String> = emptyList(),
  val producers: List<String> = emptyList(),
  val durationMs: Long? = null,
  val composers: List<String> = emptyList(),
  val lyricists: List<String> = emptyList(),
  val genre: String? = null,
  val language: String? = null,
  val copyright: String? = null,
  val sourceBadges: List<String> = emptyList(),
)

data class MetadataHttpResponse(
  val code: Int,
  val body: String?,
  val retryAfterSeconds: Long? = null,
)

sealed class MetadataLookupResult<out T> {
  data class Found<T>(val data: T) : MetadataLookupResult<T>()
  data object NotFound : MetadataLookupResult<Nothing>()
  data object Error : MetadataLookupResult<Nothing>()
}

/**
 * Keyless, FOSS-safe MusicBrainz WS/2 client with:
 * - Strict 1.1s request spacing via [Mutex] (respects MusicBrainz rate limit policy)
 * - Descriptive User-Agent header
 * - Persisted circuit breaker (30m cooldown on 429/503 or Retry-After, 15m after 2 consecutive 5xx/errors)
 * - Strict anti-wrong-data matching aligned with [TrackMatcher] (±5s audio-only, no unwanted remix/cover/inst, tie rejection)
 */
class MusicBrainzClient(
  private val baseUrl: String = "https://musicbrainz.org/ws/2",
  private val userAgent: String =
    "CadenceMusic/${BuildConfig.VERSION_NAME} (https://github.com/ShivanshSingh158/cadence)",
  private val minRequestIntervalMs: Long = MIN_REQUEST_INTERVAL_MS,
  private val clockMs: () -> Long = { System.currentTimeMillis() },
  private val sleepMs: suspend (Long) -> Unit = { delay(it) },
  private val cooldownStore: CooldownStore? = null,
  private val httpGet: suspend (url: String, userAgent: String) -> MetadataHttpResponse =
    ::defaultHttpGet,
) {
  interface CooldownStore {
    fun getCooldownUntilMs(): Long
    fun setCooldownUntilMs(untilMs: Long)
  }

  private val rateLimitMutex = Mutex()
  private val lastRequestAtMs = AtomicLong(0L)
  private val cooldownUntilMs = AtomicLong(cooldownStore?.getCooldownUntilMs() ?: 0L)
  private val failStreak = AtomicInteger(0)

  fun isCircuitOpen(): Boolean {
    val until = cooldownUntilMs.get()
    if (until <= 0L) return false
    if (clockMs() >= until) {
      cooldownUntilMs.set(0L)
      cooldownStore?.setCooldownUntilMs(0L)
      return false
    }
    return true
  }

  suspend fun lookupTrack(
    title: String,
    artist: String,
    durationMs: Long?,
    isrc: String? = null,
  ): MetadataLookupResult<VerifiedTrackMetadata> {
    if (isCircuitOpen()) return MetadataLookupResult.Error
    val cleanIsrc = isrc?.trim()?.uppercase()?.takeIf { ISRC_REGEX.matches(it) }
    val cleanTitle = TrackMatcher.cleanTitleForSearch(title)
    val primaryArtist =
      artist.split(",", "&", "•", ";", "/").firstOrNull()?.trim().orEmpty()

    if (cleanIsrc == null && (cleanTitle.isBlank() || primaryArtist.isBlank())) {
      return MetadataLookupResult.NotFound
    }

    // 1. Exact ISRC match (preferred when available)
    if (cleanIsrc != null) {
      val encIsrc = encode(cleanIsrc)
      val resp = executeGet("$baseUrl/isrc/$encIsrc?inc=recordings+releases+artist-credits&fmt=json")
      when (resp) {
        null -> return MetadataLookupResult.Error
        else -> {
          if (resp.code == 404) return MetadataLookupResult.NotFound
          if (resp.code !in 200..299 || resp.body.isNullOrBlank()) return MetadataLookupResult.Error
          val mbid = extractFirstRecordingIdFromIsrc(resp.body)
          if (mbid != null) {
            return fetchRecordingDetails(mbid, knownIsrc = cleanIsrc)
          }
        }
      }
    }

    // 2. Title + Artist search with strict TrackMatcher gate + ambiguity/tie rejection.
    // Try exact quoted Lucene query first; fall back to unquoted query when zero hits come back
    // (fixes regional / transliterated titles like Punjabi & Bollywood tracks).
    val queries =
      listOf(
        "recording:\"$cleanTitle\" AND artist:\"$primaryArtist\"",
        "recording:$cleanTitle AND artist:$primaryArtist",
      )
    var bestMbid: String? = null
    for (query in queries) {
      val url = "$baseUrl/recording/?query=${encode(query)}&limit=8&fmt=json"
      val searchResp = executeGet(url) ?: return MetadataLookupResult.Error
      if (searchResp.code == 404) continue
      if (searchResp.code !in 200..299 || searchResp.body.isNullOrBlank()) {
        return MetadataLookupResult.Error
      }
      bestMbid =
        selectStrictRecordingMbid(
          jsonBody = searchResp.body,
          wantTitle = title,
          wantArtist = artist,
          durationMs = durationMs,
        )
      if (bestMbid != null) break
    }
    if (bestMbid == null) return MetadataLookupResult.NotFound

    return fetchRecordingDetails(bestMbid, knownIsrc = cleanIsrc)
  }

  /**
   * Returns a verified Wikidata Q-ID linked directly from a verified MusicBrainz artist's
   * `url-rels`, or `null` when unavailable. Never fuzzy-searches by artist name.
   */
  suspend fun fetchArtistWikidataId(artistMbid: String): String? {
    if (!MBID_REGEX.matches(artistMbid) || isCircuitOpen()) return null
    val resp = executeGet("$baseUrl/artist/$artistMbid?inc=url-rels&fmt=json") ?: return null
    if (resp.code !in 200..299 || resp.body.isNullOrBlank()) return null
    return extractWikidataIdFromArtistJson(resp.body)
  }

  private suspend fun fetchRecordingDetails(
    mbid: String,
    knownIsrc: String?,
  ): MetadataLookupResult<VerifiedTrackMetadata> {
    if (!MBID_REGEX.matches(mbid)) return MetadataLookupResult.NotFound
    val resp =
      executeGet(
        "$baseUrl/recording/$mbid?inc=artist-credits+releases+labels+artist-rels+work-rels+isrcs&fmt=json",
      ) ?: return MetadataLookupResult.Error
    if (resp.code == 404) return MetadataLookupResult.NotFound
    if (resp.code !in 200..299 || resp.body.isNullOrBlank()) return MetadataLookupResult.Error
    val parsed = parseRecordingDetails(resp.body, fallbackMbid = mbid, knownIsrc = knownIsrc)
    return if (parsed != null) MetadataLookupResult.Found(parsed) else MetadataLookupResult.NotFound
  }

  private suspend fun executeGet(url: String): MetadataHttpResponse? {
    if (isCircuitOpen()) return null
    return rateLimitMutex.withLock {
      if (isCircuitOpen()) return@withLock null
      val now = clockMs()
      val prev = lastRequestAtMs.get()
      if (prev > 0L) {
        val waitMs = minRequestIntervalMs - (now - prev)
        if (waitMs > 0L) {
          sleepMs(waitMs)
        }
      }
      lastRequestAtMs.set(clockMs())
      try {
        val resp = httpGet(url, userAgent)
        handleResponseHealth(resp)
        resp
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Timber.tag(TAG).w("MusicBrainz request failed: ${e.message}")
        recordFailure()
        null
      }
    }
  }

  private fun handleResponseHealth(resp: MetadataHttpResponse) {
    when {
      resp.code in 200..299 || resp.code == 404 -> {
        failStreak.set(0)
      }
      resp.code == 429 || resp.code == 503 -> {
        val retryAfterMs = (resp.retryAfterSeconds ?: 0L).coerceAtLeast(0L) * 1000L
        val cooldownMs = maxOf(COOLDOWN_RATE_LIMIT_MS, retryAfterMs)
        tripCircuit(cooldownMs)
      }
      resp.code >= 500 -> {
        recordFailure()
      }
    }
  }

  private fun recordFailure() {
    if (failStreak.incrementAndGet() >= FAILURE_THRESHOLD) {
      failStreak.set(0)
      tripCircuit(COOLDOWN_ERROR_MS)
    }
  }

  private fun tripCircuit(durationMs: Long) {
    val until = clockMs() + durationMs
    cooldownUntilMs.set(until)
    cooldownStore?.setCooldownUntilMs(until)
    Timber.tag(TAG).w("MusicBrainz circuit open for ${durationMs / 1000L}s")
  }

  companion object {
    private const val TAG = "MetadataEnrichment"
    const val MIN_REQUEST_INTERVAL_MS = 1_100L
    const val COOLDOWN_RATE_LIMIT_MS = 30L * 60_000L
    const val COOLDOWN_ERROR_MS = 15L * 60_000L
    private const val FAILURE_THRESHOLD = 2
    private const val TIE_SCORE_MARGIN = 10
    private const val MAX_AUDIO_ONLY_DURATION_DIFF_MS = 5_000L
    private const val PREFS_NAME = "metadata_enrichment_health"
    private const val KEY_MB_COOLDOWN = "mb_cooldown_until_ms"

    private val ISRC_REGEX = Regex("^[A-Z]{2}[A-Z0-9]{3}\\d{7}$")
    private val MBID_REGEX = Regex("^[0-9a-fA-F-]{36}$")
    private val WIKIDATA_QID_REGEX = Regex("(Q\\d+)")
    private val json = Json { ignoreUnknownKeys = true }

    private val sharedHttpClient by lazy {
      CadenceHttpClient.base
        .newBuilder()
        .connectTimeout(4_000, TimeUnit.MILLISECONDS)
        .readTimeout(6_000, TimeUnit.MILLISECONDS)
        .callTimeout(7_500, TimeUnit.MILLISECONDS)
        .build()
    }

    @Volatile private var defaultInstance: MusicBrainzClient? = null

    fun init(context: Context) {
      val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      defaultInstance =
        MusicBrainzClient(
          cooldownStore = SharedPrefsCooldownStore(sp, KEY_MB_COOLDOWN),
        )
    }

    val instance: MusicBrainzClient
      get() = defaultInstance ?: MusicBrainzClient().also { defaultInstance = it }

    internal suspend fun defaultHttpGet(url: String, userAgent: String): MetadataHttpResponse =
      withContext(Dispatchers.IO) {
        val req =
          Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
            .build()
        sharedHttpClient.newCall(req).execute().use { resp ->
          val retryAfter = resp.header("Retry-After")?.toLongOrNull()
          MetadataHttpResponse(
            code = resp.code,
            body = resp.body?.string(),
            retryAfterSeconds = retryAfter,
          )
        }
      }

    internal fun selectStrictRecordingMbid(
      jsonBody: String,
      wantTitle: String,
      wantArtist: String,
      durationMs: Long?,
    ): String? {
      val root = runCatching { json.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull() ?: return null
      val recordings = root["recordings"] as? JsonArray ?: return null

      val candidates =
        recordings.mapNotNull { el ->
          val rec = el as? JsonObject ?: return@mapNotNull null
          val id = rec.str("id")?.takeIf { MBID_REGEX.matches(it) } ?: return@mapNotNull null
          val title = rec.str("title")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
          val artistName = extractArtistCreditString(rec)
          val durSec = rec.int("length")?.let { if (it > 0) (it + 500) / 1000 else null }
          val mbScore = rec.int("score") ?: 0
          // Skip low-confidence MusicBrainz search hits upfront
          if (mbScore in 1..69) return@mapNotNull null
          TrackMatcher.MatchCandidate(
            item = RecordingCandidate(id = id, title = title, artist = artistName, lengthMs = rec.long("length")),
            title = title,
            artist = artistName,
            durationSec = durSec,
          )
        }

      // Rank strictly with audio-only ±5s window and remix/cover/instrumental rejection
      val ranked =
        TrackMatcher.rankCandidates(
          candidates = candidates,
          title = wantTitle,
          artist = wantArtist,
          durationMs = durationMs,
          isAudioOnly = true,
        )
      if (ranked.isEmpty()) return null

      val top = ranked.first()
      // Double-check strict ±5s duration if both sides provide duration
      if (durationMs != null && durationMs > 0L && top.item.lengthMs != null && top.item.lengthMs > 0L) {
        if (abs(top.item.lengthMs - durationMs) > MAX_AUDIO_ONLY_DURATION_DIFF_MS) return null
      }

      // Ambiguity / tie rejection: if a second distinct recording is within TIE_SCORE_MARGIN
      // and differs in normalized artist name (or is a different song length > 2s), bail safely.
      val second = ranked.getOrNull(1)
      if (second != null && top.score - second.score <= TIE_SCORE_MARGIN) {
        val diffArtists =
          !top.item.artist.equals(second.item.artist, ignoreCase = true)
        val diffDur =
          top.item.lengthMs != null &&
            second.item.lengthMs != null &&
            abs(top.item.lengthMs - second.item.lengthMs) > 2_000L
        if (diffArtists || diffDur) {
          return null
        }
      }

      return top.item.id
    }

    internal fun extractFirstRecordingIdFromIsrc(jsonBody: String): String? {
      val root = runCatching { json.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull() ?: return null
      val recordings = root["recordings"] as? JsonArray ?: return null
      val first = recordings.firstOrNull() as? JsonObject ?: return null
      return first.str("id")?.takeIf { MBID_REGEX.matches(it) }
    }

    internal fun parseRecordingDetails(
      jsonBody: String,
      fallbackMbid: String,
      knownIsrc: String?,
    ): VerifiedTrackMetadata? {
      val rec = runCatching { json.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull() ?: return null
      val mbid = rec.str("id")?.takeIf { MBID_REGEX.matches(it) } ?: fallbackMbid
      val isrc =
        knownIsrc
          ?: (rec["isrcs"] as? JsonArray)
            ?.firstOrNull()
            ?.let { (it as? JsonPrimitive)?.contentOrNull?.trim()?.uppercase() }
            ?.takeIf { ISRC_REGEX.matches(it) }

      val artistMbid =
        (rec["artist-credit"] as? JsonArray)
          ?.firstOrNull()
          ?.let { it as? JsonObject }
          ?.let { it["artist"] as? JsonObject }
          ?.str("id")
          ?.takeIf { MBID_REGEX.matches(it) }

      val releases = (rec["releases"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
      // Prefer official releases with an actual date, picking the earliest canonical release
      val preferredRelease =
        releases
          .filter { rel ->
            val status = rel.str("status")
            status.isNullOrBlank() || status.equals("Official", ignoreCase = true)
          }
          .sortedWith(
            compareBy<JsonObject> { rel ->
              val rg = rel["release-group"] as? JsonObject
              val primary = rg?.str("primary-type")
              when {
                primary.equals("Album", ignoreCase = true) -> 0
                primary.equals("EP", ignoreCase = true) -> 1
                primary.equals("Single", ignoreCase = true) -> 2
                else -> 3
              }
            }.thenBy { rel -> rel.str("date")?.takeIf { it.isNotBlank() } ?: "9999-99-99" },
          )
          .firstOrNull()

      val albumTitle = preferredRelease?.str("title")?.takeIf { it.isNotBlank() }
      val releaseDate = preferredRelease?.str("date")?.takeIf { it.isNotBlank() }
      val recordLabel =
        (preferredRelease?.get("label-info") as? JsonArray)
          ?.mapNotNull { el ->
            ((el as? JsonObject)?.get("label") as? JsonObject)?.str("name")?.takeIf { it.isNotBlank() }
          }
          ?.firstOrNull()

      val writers = mutableListOf<String>()
      val producers = mutableListOf<String>()
      (rec["relations"] as? JsonArray).orEmpty().forEach { relEl ->
        val rel = relEl as? JsonObject ?: return@forEach
        val type = rel.str("type").orEmpty().lowercase()
        val artistObj = rel["artist"] as? JsonObject
        val artistName = artistObj?.str("name")?.takeIf { it.isNotBlank() }
        when {
          artistName != null && (type.contains("producer") || type == "co-producer") -> {
            producers.add(artistName)
          }
          artistName != null &&
            (type.contains("composer") || type.contains("lyricist") || type.contains("writer")) -> {
            writers.add(artistName)
          }
        }
        // Check linked work relations for composer/lyricist/writer credits
        val work = rel["work"] as? JsonObject
        (work?.get("relations") as? JsonArray).orEmpty().forEach { wRelEl ->
          val wRel = wRelEl as? JsonObject ?: return@forEach
          val wType = wRel.str("type").orEmpty().lowercase()
          val wName = (wRel["artist"] as? JsonObject)?.str("name")?.takeIf { it.isNotBlank() } ?: return@forEach
          if (wType.contains("composer") || wType.contains("lyricist") || wType.contains("writer")) {
            writers.add(wName)
          }
        }
      }

      return VerifiedTrackMetadata(
        recordingMbid = mbid,
        artistMbid = artistMbid,
        isrc = isrc,
        albumTitle = albumTitle,
        releaseDate = releaseDate,
        recordLabel = recordLabel,
        songwriters = writers.distinct().take(12),
        producers = producers.distinct().take(12),
        durationMs = rec.long("length")?.takeIf { it > 0L },
      )
    }

    internal fun extractWikidataIdFromArtistJson(jsonBody: String): String? {
      val root = runCatching { json.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull() ?: return null
      val rels = root["relations"] as? JsonArray ?: return null
      for (el in rels) {
        val rel = el as? JsonObject ?: continue
        if (!rel.str("type").equals("wikidata", ignoreCase = true)) continue
        val url = (rel["url"] as? JsonObject)?.str("resource") ?: continue
        val match = WIKIDATA_QID_REGEX.find(url)
        if (match != null) return match.groupValues[1]
      }
      return null
    }

    private fun extractArtistCreditString(rec: JsonObject): String =
      (rec["artist-credit"] as? JsonArray)
        ?.mapNotNull { el ->
          val credit = el as? JsonObject ?: return@mapNotNull null
          credit.str("name") ?: (credit["artist"] as? JsonObject)?.str("name")
        }
        ?.filter { it.isNotBlank() }
        ?.joinToString(", ")
        .orEmpty()

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun JsonObject.str(key: String): String? =
      (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.int(key: String): Int? =
      (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.long(key: String): Long? =
      (this[key] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()

    private data class RecordingCandidate(
      val id: String,
      val title: String,
      val artist: String,
      val lengthMs: Long?,
    )
  }

  class SharedPrefsCooldownStore(
    private val prefs: SharedPreferences,
    private val key: String,
  ) : CooldownStore {
    override fun getCooldownUntilMs(): Long = prefs.getLong(key, 0L)
    override fun setCooldownUntilMs(untilMs: Long) {
      if (untilMs > 0L) {
        prefs.edit().putLong(key, untilMs).apply()
      } else {
        prefs.edit().remove(key).apply()
      }
    }
  }
}
