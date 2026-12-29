package echo.music.iad1tya.echomusiccanvas

import echo.music.iad1tya.canvas.CanvasArtwork
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.cache.HttpCache
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

@Serializable data class echomusicCanvasManifest(val items: List<echomusicCanvasItem> = emptyList())

@Serializable data class echomusicCanvasItem(val song: String, val artist: String, val url: String)

object echomusicCanvasProvider {
  private const val BASE_URL = "https://canvas.echomusic.fun/canvas.json"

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
            connectTimeoutMillis = 12_000
            requestTimeoutMillis = 18_000
            socketTimeoutMillis = 18_000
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
    val value: echomusicCanvasManifest?,
    val expiresAtMs: Long,
  )

  @Volatile private var manifestCache: CacheEntry? = null
  private const val TTL_MS = 30L * 60_000L
  private val ttlMs = TTL_MS

  private suspend fun fetchManifest(): echomusicCanvasManifest? {
    val currentCache = manifestCache
    if (currentCache != null && currentCache.expiresAtMs > System.currentTimeMillis()) {
      return currentCache.value
    }

    return try {
      val manifest: echomusicCanvasManifest = client.get(BASE_URL).body()

      manifestCache = CacheEntry(value = manifest, expiresAtMs = System.currentTimeMillis() + ttlMs)
      manifest
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      null
    }
  }

  suspend fun getBySongArtist(
    song: String,
    artist: String,
  ): CanvasArtwork? {
    if (song.isBlank() || artist.isBlank()) return null

    val manifest = fetchManifest() ?: return null

    val target =
      manifest.items.firstOrNull { item ->
        val matchSong =
          song.contains(item.song, ignoreCase = true) || item.song.contains(song, ignoreCase = true)
        val matchArtist =
          artist.contains(item.artist, ignoreCase = true) ||
            item.artist.contains(artist, ignoreCase = true)
        matchSong && matchArtist
      }

    if (target != null) {
      return CanvasArtwork(
        name = target.song,
        artist = target.artist,
        videoUrl = target.url,
        animated = target.url,
      )
    } else {
      return null
    }
  }
}
