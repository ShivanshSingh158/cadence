package com.music.lrclib

import com.music.lrclib.models.Track
import com.music.lrclib.models.bestMatchingFor
import com.music.lrclib.models.bestMatchingForRelaxed
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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

object LrcLib {
  private const val MAX_QUERY_ATTEMPTS = 3
  private val LRC_TIMESTAMP_REGEX = Regex("""^\[(\d{1,3}):(\d{2})\.(\d{1,3})\](.*)$""")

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
          install(HttpTimeout) {
            connectTimeoutMillis = 5_000
            requestTimeoutMillis = 6_000
            socketTimeoutMillis = 5_000
          }

          install(ContentNegotiation) { json(jsonFormat) }

          defaultRequest {
            url("https://lrclib.net")
            header(HttpHeaders.UserAgent, "CadenceMusic/Android (https://cadenceplay.vercel.app)")
            header(HttpHeaders.Accept, "application/json")
          }

          expectSuccess = true
        }.also { cachedClientPair = base to it }
      }
    }

  private fun cleanTitle(title: String, artist: String = ""): String {
    return com.music.echo.metadata.cleaner.MetadataCleaner.clean(title, artist)
      .toSearchQuery()
      .first
  }

  private fun cleanArtist(artist: String, title: String = ""): String {
    return com.music.echo.metadata.cleaner.MetadataCleaner.clean(title, artist)
      .toSearchQuery()
      .second
  }

  private suspend fun queryLyricsWithParams(
    trackName: String? = null,
    artistName: String? = null,
    albumName: String? = null,
    query: String? = null,
  ): List<Track> = runSuspendCatching {
    client
      .get("/api/search") {
        if (query != null) parameter("q", query)
        if (trackName != null) parameter("track_name", trackName)
        if (artistName != null) parameter("artist_name", artistName)
        if (albumName != null) parameter("album_name", albumName)
      }
      .body<List<Track>>()
  }
    .getOrDefault(emptyList())

  private suspend fun queryLyrics(
    artist: String,
    title: String,
    album: String? = null,
  ): List<Track> {
    val cleaned = com.music.echo.metadata.cleaner.MetadataCleaner.clean(title, artist)
    val (cleanedTitle, cleanedArtist) = cleaned.toSearchQuery()
    val primaryArtist = cleaned.primaryArtist
    var attempts = 0

    // Cap total search fan-out to MAX_QUERY_ATTEMPTS (primary + up to 2 fallbacks).
    suspend fun tryQuery(
      trackName: String? = null,
      artistName: String? = null,
      albumName: String? = null,
      query: String? = null,
    ): List<Track> {
      if (attempts >= MAX_QUERY_ATTEMPTS) return emptyList()
      attempts++
      return queryLyricsWithParams(
          trackName = trackName,
          artistName = artistName,
          albumName = albumName,
          query = query,
        )
        .filter { it.syncedLyrics != null || it.plainLyrics != null }
    }

    // Strategy 1: Search with cleaned title and primary artist
    var results = tryQuery(trackName = cleanedTitle, artistName = primaryArtist, albumName = album)
    if (results.isNotEmpty()) return results

    // Strategy 1b: Fallback to full cleaned artist if different from primary artist
    if (primaryArtist != cleanedArtist) {
      results = tryQuery(trackName = cleanedTitle, artistName = cleanedArtist, albumName = album)
      if (results.isNotEmpty()) return results
    }

    // Strategy 2: Use q parameter with combined artist + title (drops album constraint)
    results = tryQuery(query = "$cleanedArtist $cleanedTitle")
    if (results.isNotEmpty()) return results

    // Strategy 3: Fallback to cleaned title only if attempts remain
    results = tryQuery(trackName = cleanedTitle)
    return results
  }

  suspend fun getLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
  ) = runSuspendCatching {
    val (cleanedTitle, cleanedArtist) =
      com.music.echo.metadata.cleaner.MetadataCleaner.clean(title, artist).toSearchQuery()
    val tracks = queryLyrics(artist, title, album)

    val res =
      when {
        duration == -1 -> {
          tracks
            .bestMatchingFor(duration, cleanedTitle, cleanedArtist)
            ?.let { track -> track.syncedLyrics ?: track.plainLyrics }
            ?.let(LrcLib::Lyrics)
        }
        else -> {
          // Try with relaxed duration matching (±5 seconds instead of ±2)
          tracks
            .bestMatchingForRelaxed(duration)
            ?.let { track -> track.syncedLyrics ?: track.plainLyrics }
            ?.let(LrcLib::Lyrics)
        }
      }

    if (res != null) {
      return@runSuspendCatching res.text
    } else {
      throw IllegalStateException("Lyrics unavailable")
    }
  }

  suspend fun getAllLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    callback: (String) -> Unit,
  ) {
    val (cleanedTitle, cleanedArtist) =
      com.music.echo.metadata.cleaner.MetadataCleaner.clean(title, artist).toSearchQuery()
    val tracks = queryLyrics(artist, title, album)
    var count = 0
    var plain = 0

    val sortedTracks =
      when {
        duration == -1 -> {
          tracks.sortedByDescending { track ->
            var score = 0.0

            if (track.syncedLyrics != null) score += 1.0

            val titleSimilarity = calculateStringSimilarity(cleanedTitle, track.trackName)
            val artistSimilarity = calculateStringSimilarity(cleanedArtist, track.artistName)
            score += (titleSimilarity + artistSimilarity) / 2.0

            score
          }
        }
        else -> {
          tracks.sortedBy { abs(it.duration.toInt() - duration) }
        }
      }

    sortedTracks.forEach { track ->
      currentCoroutineContext().ensureActive()
      if (count <= 4) {
        if (track.syncedLyrics != null && duration == -1) {
          count++
          track.syncedLyrics.let(callback)
        } else {
          // Relaxed duration matching (±5 seconds)
          if (track.syncedLyrics != null && abs(track.duration.toInt() - duration) <= 5) {
            count++
            track.syncedLyrics.let(callback)
          }
          if (
            track.plainLyrics != null && abs(track.duration.toInt() - duration) <= 5 && plain == 0
          ) {
            count++
            plain++
            track.plainLyrics.let(callback)
          }
        }
      }
    }
  }

  private fun calculateStringSimilarity(str1: String, str2: String): Double {
    val s1 = str1.trim().lowercase()
    val s2 = str2.trim().lowercase()

    if (s1 == s2) return 1.0
    if (s1.isEmpty() || s2.isEmpty()) return 0.0

    return when {
      s1.contains(s2) || s2.contains(s1) -> 0.8
      else -> {
        val maxLength = maxOf(s1.length, s2.length)
        val distance = levenshteinDistance(s1, s2)
        1.0 - (distance.toDouble() / maxLength)
      }
    }
  }

  private fun levenshteinDistance(str1: String, str2: String): Int {
    if (str1 == str2) return 0
    if (str1.isEmpty()) return str2.length
    if (str2.isEmpty()) return str1.length

    val (longer, shorter) =
      if (str1.length >= str2.length) str1 to str2 else str2 to str1
    val len1 = longer.length
    val len2 = shorter.length
    var prev = IntArray(len2 + 1) { it }
    var curr = IntArray(len2 + 1)

    for (i in 1..len1) {
      curr[0] = i
      val c1 = longer[i - 1]
      for (j in 1..len2) {
        val cost = if (c1 == shorter[j - 1]) 0 else 1
        curr[j] =
          minOf(
            prev[j] + 1, // deletion
            curr[j - 1] + 1, // insertion
            prev[j - 1] + cost, // substitution
          )
      }
      val tmp = prev
      prev = curr
      curr = tmp
    }

    return prev[len2]
  }

  suspend fun lyrics(
    artist: String,
    title: String,
  ) = runSuspendCatching { queryLyrics(artist = artist, title = title, album = null) }

  @JvmInline
  value class Lyrics(
    val text: String,
  ) {
    val sentences
      get() = runCatching {
        buildMap {
          put(0L, "")
          text.trim().lineSequence().forEach { line ->
            val match = LRC_TIMESTAMP_REGEX.matchEntire(line) ?: return@forEach
            val minutes = match.groupValues[1].toLongOrNull() ?: return@forEach
            val seconds = match.groupValues[2].toLongOrNull() ?: return@forEach
            val fracStr = match.groupValues[3]
            val fracRaw = fracStr.toLongOrNull() ?: return@forEach
            val millis =
              when (fracStr.length) {
                1 -> fracRaw * 100L
                2 -> fracRaw * 10L
                else -> fracRaw
              }
            val timeMs = minutes * 60_000L + seconds * 1_000L + millis
            put(timeMs, match.groupValues[4])
          }
        }
      }
        .getOrNull()
  }
}
