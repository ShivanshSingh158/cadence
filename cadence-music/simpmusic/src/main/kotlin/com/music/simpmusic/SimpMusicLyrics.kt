package com.music.simpmusic

import com.music.simpmusic.models.LyricsData
import com.music.simpmusic.models.SimpMusicApiResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlin.math.abs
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

object SimpMusicLyrics {
  private const val BASE_URL = "https://api-lyrics.simpmusic.org/v1/"
  private const val FALLBACK_URL = "https://vivi-yt-music-server.onrender.com/v1/"

  @Volatile var sharedOkHttpClient: OkHttpClient? = null
  @Volatile private var cachedClientPair: Pair<OkHttpClient?, HttpClient>? = null
  private val clientLock = Any()

  private val jsonFormat = Json {
    isLenient = true
    ignoreUnknownKeys = true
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
          install(ContentNegotiation) { json(jsonFormat) }

          install(HttpTimeout) {
            requestTimeoutMillis = 15000
            connectTimeoutMillis = 10000
            socketTimeoutMillis = 15000
          }

          defaultRequest {
            url(BASE_URL)
            header(HttpHeaders.Accept, "application/json")
            header(HttpHeaders.UserAgent, "SimpMusicLyrics/1.0")
            header(HttpHeaders.ContentType, "application/json")
          }

          expectSuccess = false
        }.also { cachedClientPair = base to it }
      }
    }

  suspend fun getLyricsByVideoId(videoId: String): List<LyricsData> {
    val primaryAttempt = runSuspendCatching {
      val response = client.get(BASE_URL + videoId)

      if (response.status == HttpStatusCode.OK) {
        val apiResponse = response.body<SimpMusicApiResponse>()
        if (apiResponse.success) {
          apiResponse.data
        } else {
          emptyList() // Successfully responded, but no lyrics
        }
      } else {
        null // Return null to trigger fallback (e.g. 502, 403, etc.)
      }
    }
      .getOrNull()

    if (primaryAttempt != null) {
      return primaryAttempt
    }

    // Fallback attempt
    return runSuspendCatching {
        val response = client.get(FALLBACK_URL + videoId)

        if (response.status == HttpStatusCode.OK) {
          val apiResponse = response.body<SimpMusicApiResponse>()
          if (apiResponse.success) {
            apiResponse.data
          } else {
            emptyList()
          }
        } else {
          emptyList()
        }
      }
      .getOrDefault(emptyList())
  }

  suspend fun getLyrics(
    videoId: String,
    duration: Int = 0,
  ): Result<String> = runSuspendCatching {
    val tracks = getLyricsByVideoId(videoId)

    if (tracks.isEmpty()) {
      throw IllegalStateException("Lyrics unavailable")
    }

    // Filter tracks that match duration within tolerance (10 seconds)
    val validTracks =
      if (duration > 0) {
        tracks.filter { track -> abs((track.duration ?: 0) - duration) <= 10 }
      } else {
        tracks
      }

    if (validTracks.isEmpty()) {
      throw IllegalStateException("Lyrics unavailable")
    }

    val bestMatch =
      if (duration > 0 && validTracks.size > 1) {
        validTracks.minByOrNull { track -> abs((track.duration ?: 0) - duration) }
      } else {
        validTracks.firstOrNull()
      }

    // Prioritize richSyncLyrics for word-by-word sync, then syncedLyrics, then plainLyrics
    val lyrics =
      bestMatch?.richSyncLyrics?.takeIf { it.isNotBlank() }
        ?: bestMatch?.syncedLyrics?.takeIf { it.isNotBlank() }
        ?: bestMatch?.plainLyrics?.takeIf { it.isNotBlank() }
        ?: throw IllegalStateException("Lyrics unavailable")

    lyrics
  }

  suspend fun getAllLyrics(
    videoId: String,
    duration: Int = 0,
    callback: (String) -> Unit,
  ) {
    val tracks = getLyricsByVideoId(videoId)
    var count = 0
    var plain = 0

    val sortedTracks =
      if (duration > 0) {
        tracks.sortedBy { abs((it.duration ?: 0) - duration) }
      } else {
        tracks
      }

    sortedTracks.forEach { track ->
      if (count <= 4) {
        // Check duration match - relaxed to 10 seconds or skip if duration is 0
        val durationMatch = duration <= 0 || abs((track.duration ?: 0) - duration) <= 10

        // Prioritize richSyncLyrics for word-by-word sync
        if (track.richSyncLyrics != null && track.richSyncLyrics.isNotBlank() && durationMatch) {
          count++
          callback(track.richSyncLyrics)
        } else if (track.syncedLyrics != null && track.syncedLyrics.isNotBlank() && durationMatch) {
          count++
          callback(track.syncedLyrics)
        }
        if (
          track.plainLyrics != null && track.plainLyrics.isNotBlank() && durationMatch && plain == 0
        ) {
          count++
          plain++
          callback(track.plainLyrics)
        }
      }
    }
  }
}
