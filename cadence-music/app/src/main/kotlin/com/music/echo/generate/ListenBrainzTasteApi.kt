package echo.music.iad1tya.generate

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.data.sources.metadata.MetadataLookupResult
import echo.music.iad1tya.data.sources.metadata.MusicBrainzClient
import echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig
import echo.music.iad1tya.utils.AtomicFileWriter
import echo.music.iad1tya.utils.lastfm.SimilarArtist
import echo.music.iad1tya.utils.lastfm.SimilarTrack
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

const val DEFAULT_LB_ALGORITHM =
  "session_based_days_7500_session_300_contribution_5_threshold_10_limit_100_filter_True_skip_30"

interface ListenBrainzTasteApi {
  suspend fun getSimilarTracks(
    artist: String,
    track: String,
    userToken: String? = null,
    algorithm: String = DEFAULT_LB_ALGORITHM,
  ): Result<List<SimilarTrack>>

  suspend fun getSimilarArtists(
    artist: String,
    userToken: String? = null,
    algorithm: String = DEFAULT_LB_ALGORITHM,
  ): Result<List<SimilarArtist>>
}

data class LbHttpResponse(
  val code: Int,
  val body: String?,
)

@Serializable
private data class CachedMbid(
  val artistMbid: String? = null,
  val recordingMbid: String? = null,
  val cachedAtMs: Long = 0L,
)

@Serializable
private data class CachedSimilarTrackItem(
  val name: String,
  val artist: String,
  val match: Double? = null,
)

@Serializable
private data class CachedSimilarArtistItem(
  val name: String,
  val match: Double? = null,
)

@Serializable
private data class CachedSimilarTracksEnvelope(
  val items: List<CachedSimilarTrackItem> = emptyList(),
  val cachedAtMs: Long = 0L,
)

@Serializable
private data class CachedSimilarArtistsEnvelope(
  val items: List<CachedSimilarArtistItem> = emptyList(),
  val cachedAtMs: Long = 0L,
)

/**
 * Pure parsers & circuit breaker shared between [RealListenBrainzTasteApi] and JVM unit tests.
 */
object ListenBrainzParsers {
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  internal fun parseSimilarArtistsJson(raw: String): List<SimilarArtist> =
    runCatching {
      val root = json.parseToJsonElement(raw)
      val array = asObjectList(root)
      val maxScore =
        array.mapNotNull { it.scoreValue() }.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
      array.mapNotNull { obj ->
        val name =
          obj["name"]?.jsonPrimitive?.contentOrNull?.trim()
            ?: obj["artist_name"]?.jsonPrimitive?.contentOrNull?.trim()
            ?: obj["artist_credit_name"]?.jsonPrimitive?.contentOrNull?.trim()
        if (name.isNullOrBlank()) return@mapNotNull null
        val score = obj.scoreValue()?.let { (it / maxScore).coerceIn(0.0, 1.0) }
        SimilarArtist(name = name, match = score)
      }
    }.getOrDefault(emptyList())

  internal fun parseSimilarRecordingsJson(raw: String): List<SimilarTrack> =
    runCatching {
      val root = json.parseToJsonElement(raw)
      val array = asObjectList(root)
      val maxScore =
        array.mapNotNull { it.scoreValue() }.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
      array.mapNotNull { obj ->
        val trackName =
          obj["recording_name"]?.jsonPrimitive?.contentOrNull?.trim()
            ?: obj["name"]?.jsonPrimitive?.contentOrNull?.trim()
        val artistName =
          obj["artist_credit_name"]?.jsonPrimitive?.contentOrNull?.trim()
            ?: obj["artist_name"]?.jsonPrimitive?.contentOrNull?.trim()
            ?: obj["artist"]?.jsonPrimitive?.contentOrNull?.trim()
        if (trackName.isNullOrBlank() || artistName.isNullOrBlank()) return@mapNotNull null
        val score = obj.scoreValue()?.let { (it / maxScore).coerceIn(0.0, 1.0) }
        SimilarTrack(name = trackName, artist = artistName, match = score)
      }
    }.getOrDefault(emptyList())

  internal fun parseMetadataLookupJson(raw: String): Pair<String?, String?> =
    runCatching {
      val root = json.parseToJsonElement(raw) as? JsonObject ?: return@runCatching (null to null)
      val recMbid = root["recording_mbid"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
      val artistMbids = root["artist_mbids"] as? JsonArray
      val artistMbid =
        artistMbids?.firstOrNull()?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
      artistMbid to recMbid
    }.getOrDefault(null to null)

  private fun asObjectList(element: JsonElement): List<JsonObject> =
    when (element) {
      is JsonArray -> element.filterIsInstance<JsonObject>()
      is JsonObject -> listOf(element)
      else -> emptyList()
    }

  private fun JsonObject.scoreValue(): Double? =
    this["score"]?.jsonPrimitive?.doubleOrNull
      ?: this["similarity"]?.jsonPrimitive?.doubleOrNull
      ?: this["score"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
}

/**
 * Zero-auth collaborative-filtering recommendation client backed by the free ListenBrainz Labs API:
 * - Resolves MBIDs via existing [MusicBrainzClient] (no login required, 1.1s limiter + breaker),
 *   or via ListenBrainz `/1/metadata/lookup/` when the user has configured a ListenBrainz token.
 * - Persists 7-day similarity caches + 1-day negative MBID caches under `filesDir/rec_cache`.
 * - Trips a 30-minute circuit breaker after 2 consecutive 429/5xx/timeout errors.
 */
@Singleton
class RealListenBrainzTasteApi(
  private val cacheDir: File?,
  private val httpGet: suspend (url: String, token: String?) -> LbHttpResponse,
  private val musicBrainzLookup: suspend (artist: String, track: String) -> Pair<String?, String?>,
  private val clockMs: () -> Long,
) : ListenBrainzTasteApi {

  @Inject
  constructor(@ApplicationContext context: Context) : this(
    cacheDir = File(context.applicationContext.filesDir, "rec_cache").apply { mkdirs() },
    httpGet = { url, token -> defaultHttpGet(url, token) },
    musicBrainzLookup = { artist, track -> defaultMusicBrainzLookup(artist, track) },
    clockMs = { System.currentTimeMillis() },
  )

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }
  private val failStreak = AtomicInteger(0)
  private val cooldownUntilMs = AtomicLong(0L)

  internal fun isCircuitOpen(): Boolean {
    val until = cooldownUntilMs.get()
    if (until <= 0L) return false
    if (clockMs() >= until) {
      cooldownUntilMs.set(0L)
      return false
    }
    return true
  }

  private fun recordSuccess() {
    failStreak.set(0)
  }

  private fun recordTransientFailure() {
    if (failStreak.incrementAndGet() >= BREAKER_FAIL_THRESHOLD) {
      cooldownUntilMs.set(clockMs() + BREAKER_COOLDOWN_MS)
      failStreak.set(0)
    }
  }

  override suspend fun getSimilarTracks(
    artist: String,
    track: String,
    userToken: String?,
    algorithm: String,
  ): Result<List<SimilarTrack>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanArtist = artist.trim()
        val cleanTrack = track.trim()
        if (cleanArtist.isBlank() || cleanTrack.isBlank()) return@runCatching emptyList()

        val cacheFile = cacheFileFor("lb_sim_tr", "$cleanArtist|$cleanTrack|$algorithm")
        readTracksCache(cacheFile)?.let { return@runCatching it }
        if (isCircuitOpen()) return@runCatching emptyList()

        val (_, recMbid) = resolveMbids(cleanArtist, cleanTrack, userToken)
        if (recMbid.isNullOrBlank()) return@runCatching emptyList()

        val encMbid = URLEncoder.encode(recMbid, "UTF-8")
        val encAlgo = URLEncoder.encode(algorithm.ifBlank { DEFAULT_LB_ALGORITHM }, "UTF-8")
        val url =
          "https://labs.api.listenbrainz.org/similar-recordings/json?recording_mbid=$encMbid&algorithm=$encAlgo"
        val resp = httpGet(url, null)
        when {
          resp.code in 200..299 && !resp.body.isNullOrBlank() -> {
            recordSuccess()
            val parsed = ListenBrainzParsers.parseSimilarRecordingsJson(resp.body).take(20)
            writeTracksCache(cacheFile, parsed)
            parsed
          }
          resp.code == 429 || resp.code >= 500 || resp.code == 0 -> {
            recordTransientFailure()
            emptyList()
          }
          else -> {
            writeTracksCache(cacheFile, emptyList())
            emptyList()
          }
        }
      }.onFailure {
        if (it is CancellationException) throw it
        recordTransientFailure()
        Timber.d(it, "ListenBrainz getSimilarTracks failed for $artist - $track")
      }
    }

  override suspend fun getSimilarArtists(
    artist: String,
    userToken: String?,
    algorithm: String,
  ): Result<List<SimilarArtist>> =
    withContext(Dispatchers.IO) {
      runCatching {
        val cleanArtist = artist.trim()
        if (cleanArtist.isBlank()) return@runCatching emptyList()

        val cacheFile = cacheFileFor("lb_sim_ar", "$cleanArtist|$algorithm")
        readArtistsCache(cacheFile)?.let { return@runCatching it }
        if (isCircuitOpen()) return@runCatching emptyList()

        val (artistMbid, _) = resolveMbids(cleanArtist, "", userToken)
        if (artistMbid.isNullOrBlank()) return@runCatching emptyList()

        val encMbid = URLEncoder.encode(artistMbid, "UTF-8")
        val encAlgo = URLEncoder.encode(algorithm.ifBlank { DEFAULT_LB_ALGORITHM }, "UTF-8")
        val url =
          "https://labs.api.listenbrainz.org/similar-artists/json?artist_mbid=$encMbid&algorithm=$encAlgo"
        val resp = httpGet(url, null)
        when {
          resp.code in 200..299 && !resp.body.isNullOrBlank() -> {
            recordSuccess()
            val parsed = ListenBrainzParsers.parseSimilarArtistsJson(resp.body).take(15)
            writeArtistsCache(cacheFile, parsed)
            parsed
          }
          resp.code == 429 || resp.code >= 500 || resp.code == 0 -> {
            recordTransientFailure()
            emptyList()
          }
          else -> {
            writeArtistsCache(cacheFile, emptyList())
            emptyList()
          }
        }
      }.onFailure {
        if (it is CancellationException) throw it
        recordTransientFailure()
        Timber.d(it, "ListenBrainz getSimilarArtists failed for $artist")
      }
    }

  private suspend fun resolveMbids(
    artist: String,
    track: String,
    userToken: String?,
  ): Pair<String?, String?> {
    val mbidFile = cacheFileFor("lb_mbid", "$artist|$track")
    readMbidCache(mbidFile)?.let { return it.artistMbid to it.recordingMbid }

    val resolved: Pair<String?, String?> =
      if (!userToken.isNullOrBlank() && track.isNotBlank()) {
        val encArtist = URLEncoder.encode(artist, "UTF-8")
        val encTrack = URLEncoder.encode(track, "UTF-8")
        val url =
          "https://api.listenbrainz.org/1/metadata/lookup/?artist_name=$encArtist&recording_name=$encTrack"
        val resp = runCatching { httpGet(url, userToken) }.getOrNull()
        if (resp != null && resp.code in 200..299 && !resp.body.isNullOrBlank()) {
          ListenBrainzParsers.parseMetadataLookupJson(resp.body)
        } else {
          musicBrainzLookup(artist, track)
        }
      } else {
        musicBrainzLookup(artist, track)
      }

    writeMbidCache(mbidFile, resolved.first, resolved.second)
    return resolved
  }

  private fun cacheFileFor(prefix: String, rawKey: String): File? {
    val dir = cacheDir ?: return null
    val hash =
      MessageDigest.getInstance("SHA-256")
        .digest(rawKey.lowercase().toByteArray())
        .joinToString("") { "%02x".format(it) }
        .take(16)
    return File(dir, "${prefix}_$hash.json")
  }

  private fun readMbidCache(file: File?): CachedMbid? {
    if (file == null || !file.isFile) return null
    return runCatching {
      val parsed = json.decodeFromString<CachedMbid>(file.readText())
      val hasHit = !parsed.artistMbid.isNullOrBlank() || !parsed.recordingMbid.isNullOrBlank()
      val ttl = if (hasHit) MBID_POSITIVE_TTL_MS else MBID_NEGATIVE_TTL_MS
      if (AtomicFileWriter.withinWindow(clockMs(), parsed.cachedAtMs, ttl)) parsed else null
    }.getOrNull()
  }

  private fun writeMbidCache(file: File?, artistMbid: String?, recMbid: String?) {
    if (file == null) return
    runCatching {
      AtomicFileWriter.writeText(
        file,
        json.encodeToString(CachedMbid(artistMbid, recMbid, clockMs())),
      )
    }
  }

  private fun readTracksCache(file: File?): List<SimilarTrack>? {
    if (file == null || !file.isFile) return null
    return runCatching {
      val parsed = json.decodeFromString<CachedSimilarTracksEnvelope>(file.readText())
      if (!AtomicFileWriter.withinWindow(clockMs(), parsed.cachedAtMs, SIMILAR_TTL_MS)) return null
      parsed.items.map { SimilarTrack(name = it.name, artist = it.artist, match = it.match) }
    }.getOrNull()
  }

  private fun writeTracksCache(file: File?, items: List<SimilarTrack>) {
    if (file == null) return
    runCatching {
      val env =
        CachedSimilarTracksEnvelope(
          items = items.map { CachedSimilarTrackItem(it.name, it.artist, it.match) },
          cachedAtMs = clockMs(),
        )
      AtomicFileWriter.writeText(file, json.encodeToString(env))
    }
  }

  private fun readArtistsCache(file: File?): List<SimilarArtist>? {
    if (file == null || !file.isFile) return null
    return runCatching {
      val parsed = json.decodeFromString<CachedSimilarArtistsEnvelope>(file.readText())
      if (!AtomicFileWriter.withinWindow(clockMs(), parsed.cachedAtMs, SIMILAR_TTL_MS)) return null
      parsed.items.map { SimilarArtist(name = it.name, match = it.match) }
    }.getOrNull()
  }

  private fun writeArtistsCache(file: File?, items: List<SimilarArtist>) {
    if (file == null) return
    runCatching {
      val env =
        CachedSimilarArtistsEnvelope(
          items = items.map { CachedSimilarArtistItem(it.name, it.match) },
          cachedAtMs = clockMs(),
        )
      AtomicFileWriter.writeText(file, json.encodeToString(env))
    }
  }

  companion object {
    private const val SIMILAR_TTL_MS = 7L * 24L * 60L * 60L * 1000L
    private const val MBID_POSITIVE_TTL_MS = 30L * 24L * 60L * 60L * 1000L
    private const val MBID_NEGATIVE_TTL_MS = 24L * 60L * 60L * 1000L
    private const val BREAKER_FAIL_THRESHOLD = 2
    private const val BREAKER_COOLDOWN_MS = 30L * 60L * 1000L

    private val client by lazy {
      echo.music.iad1tya.net.CadenceHttpClient.fastMetadata
        .newBuilder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .build()
    }

    private fun defaultHttpGet(url: String, token: String?): LbHttpResponse =
      try {
        val builder =
          Request.Builder()
            .url(url)
            .addHeader("Accept", "application/json")
            .addHeader(
              "User-Agent",
              "CadenceMusic/${BuildConfig.VERSION_NAME} (https://github.com/ShivanshSingh158/cadence)",
            )
        if (!token.isNullOrBlank()) {
          builder.addHeader("Authorization", "Token $token")
        }
        client.newCall(builder.build()).execute().use { resp ->
          LbHttpResponse(code = resp.code, body = resp.body?.string())
        }
      } catch (_: Exception) {
        LbHttpResponse(code = 0, body = null)
      }

    private suspend fun defaultMusicBrainzLookup(
      artist: String,
      track: String,
    ): Pair<String?, String?> {
      if (!CadenceRemoteConfig.current.enableMusicBrainz || track.isBlank()) {
        return null to null
      }
      return when (
        val res =
          MusicBrainzClient.instance.lookupTrack(
            title = track,
            artist = artist,
            durationMs = null,
          )
      ) {
        is MetadataLookupResult.Found -> res.data.artistMbid to res.data.recordingMbid.ifBlank { null }
        else -> null to null
      }
    }
  }
}
