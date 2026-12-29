package echo.music.iad1tya.betterlyrics

import echo.music.iad1tya.betterlyrics.models.TTMLResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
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

object BetterLyrics {
  @Volatile var sharedOkHttpClient: OkHttpClient? = null
  @Volatile private var cachedClientPair: Pair<OkHttpClient?, HttpClient>? = null
  private val clientLock = Any()

  private val jsonFormat = Json {
    isLenient = true
    ignoreUnknownKeys = true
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
          install(ContentNegotiation) { json(jsonFormat) }

          install(HttpTimeout) {
            requestTimeoutMillis = 15000
            connectTimeoutMillis = 10000
            socketTimeoutMillis = 15000
          }

          defaultRequest { url("https://lyrics-api.boidu.dev") }

          expectSuccess = false
        }.also { cachedClientPair = base to it }
      }
    }

  private suspend fun fetchTTML(
    artist: String,
    title: String,
    duration: Int = -1,
    album: String? = null,
  ): String? = runSuspendCatching {
    val response =
      client.get("/getLyrics") {
        parameter("s", title)
        parameter("a", artist)
        if (duration > 0) {
          parameter("d", duration)
        }
        if (!album.isNullOrBlank()) {
          parameter("al", album)
        }
      }
    if (response.status == HttpStatusCode.OK) {
      response.body<TTMLResponse>().ttml
    } else {
      null
    }
  }
    .getOrNull()

  suspend fun getLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
  ) = runSuspendCatching {
    // Use exact title and artist - no normalization to ensure correct sync
    // Normalizing can return wrong lyrics (e.g., radio edit vs original)
    val ttml =
      fetchTTML(artist, title, duration, album) ?: throw IllegalStateException("Lyrics unavailable")

    val parsedLines = TTMLParser.parseTTML(ttml)
    if (parsedLines.isEmpty()) {
      throw IllegalStateException("Failed to parse lyrics")
    }

    TTMLParser.toLRC(parsedLines)
  }

  suspend fun getAllLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    callback: (String) -> Unit,
  ) {
    getLyrics(title, artist, duration, album).onSuccess { lrcString -> callback(lrcString) }
  }
}
