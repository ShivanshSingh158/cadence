package echo.music.iad1tya.artistvideo

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

private inline fun <T> runSuspendCatching(block: () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (ce: CancellationException) {
    throw ce
  } catch (t: Throwable) {
    Result.failure(t)
  }

object ArtistVideoCanvasProvider {
  private const val BASE_URL = "https://artwork-archivetune.koiiverse.cloud/"

  @Volatile var sharedOkHttpClient: OkHttpClient? = null
  @Volatile private var cachedClientPair: Pair<OkHttpClient?, HttpClient>? = null
  private val clientLock = Any()

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
  }

  private val client: HttpClient
    get() {
      val base = sharedOkHttpClient
      cachedClientPair?.let { if (it.first === base) return it.second }
      return synchronized(clientLock) {
        cachedClientPair?.let { if (it.first === base) return@synchronized it.second }
        HttpClient(OkHttp) {
          engine {
            if (base != null) {
              preconfigured = base
            }
          }
          install(ContentNegotiation) { json(json) }
          install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 30_000
            socketTimeoutMillis = 30_000
          }
          install(ContentEncoding) {
            gzip()
            deflate()
          }
          install(HttpCache)
          expectSuccess = false
        }.also { cachedClientPair = base to it }
      }
    }

  private data class CacheEntry(
    val value: ArtistVideoResponse?,
    val expiresAtMs: Long,
  )

  private val cache = ConcurrentHashMap<String, CacheEntry>()
  private val ttlMs = 30L * 60_000L
  private const val MAX_CACHE_SIZE = 200

  private fun putCache(key: String, entry: CacheEntry) {
    if (cache.size >= MAX_CACHE_SIZE) {
      val now = System.currentTimeMillis()
      cache.entries.removeIf { it.value.expiresAtMs <= now }
      if (cache.size >= MAX_CACHE_SIZE) {
        cache.entries
          .sortedBy { it.value.expiresAtMs }
          .take(cache.size - MAX_CACHE_SIZE + 1)
          .forEach { cache.remove(it.key) }
      }
    }
    cache[key] = entry
  }

  suspend fun getBySongArtist(
    song: String,
    artist: String,
    album: String? = null,
    duration: Int? = null,
  ): ArtistVideoResponse? {
    val key = cacheKey("sa", song, artist, album.orEmpty(), duration?.toString().orEmpty())
    cache[key]?.let { entry ->
      if (entry.expiresAtMs > System.currentTimeMillis()) return entry.value
      cache.remove(key)
    }

    val response = runSuspendCatching {
      client.get(BASE_URL) {
        parameter("s", song)
        parameter("a", artist)
        if (album != null) parameter("al", album)
        if (duration != null && duration > 0) parameter("d", duration)
      }
    }
      .getOrNull()

    val value =
      when (response?.status) {
        HttpStatusCode.OK -> runSuspendCatching { response.body<ArtistVideoResponse>() }.getOrNull()
        else -> null
      }

    putCache(
      key,
      CacheEntry(
        value = value,
        expiresAtMs = System.currentTimeMillis() + ttlMs,
      ),
    )

    return value
  }

  private fun cacheKey(prefix: String, vararg parts: String): String {
    val normalized = parts.map { it.trim().lowercase(Locale.ROOT) }.joinToString("|")
    return "$prefix|$normalized"
  }
}

@Serializable
data class ArtistVideoResponse(
  val name: String? = null,
  val artist: String? = null,
  @SerialName("albumId") val albumId: String? = null,
  val static: String? = null,
  val animated: String? = null,
  val videoUrl: String? = null,
) {
  val preferredAnimationUrl: String?
    get() = animated ?: videoUrl
}
