package echo.music.iad1tya.data.sources.metadata

import com.music.echo.extensions.TrackMatcher
import echo.music.iad1tya.net.CadenceHttpClient
import echo.music.iad1tya.utils.runSuspendCatching
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.Request

data class ItunesTrackInfo(
  val albumTitle: String? = null,
  val genre: String? = null,
  val releaseDate: String? = null,
  val artworkUrl1000: String? = null,
)

/**
 * Keyless HTTPS iTunes Search API client for filling missing genre, album title, and release date
 * on tracks unavailable in MusicBrainz/JioSaavn. Strictly bounded by 4s timeouts and ±5s
 * [TrackMatcher] audio-only matching.
 */
object ItunesMetadataClient {
  private const val BASE_URL = "https://itunes.apple.com/search"
  private val json = Json { ignoreUnknownKeys = true }

  private val client by lazy {
    CadenceHttpClient.base
      .newBuilder()
      .connectTimeout(3000, TimeUnit.MILLISECONDS)
      .readTimeout(4000, TimeUnit.MILLISECONDS)
      .build()
  }

  suspend fun lookupTrack(
    title: String,
    artist: String,
    durationMs: Long?,
  ): ItunesTrackInfo? =
    withContext(Dispatchers.IO) {
      val cleanTitle = TrackMatcher.cleanTitleForSearch(title)
      val primaryArtist =
        artist.split(",", "&", "•", ";", "/").firstOrNull()?.trim().orEmpty()
      if (cleanTitle.isBlank() || primaryArtist.isBlank()) return@withContext null

      val term = URLEncoder.encode("$cleanTitle $primaryArtist", "UTF-8")
      val req =
        Request.Builder()
          .url("$BASE_URL?entity=song&limit=6&term=$term")
          .header("Accept", "application/json")
          .build()
      val body =
        runSuspendCatching {
          client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
          }
        }.getOrNull() ?: return@withContext null

      parseItunesResponse(body, title, artist, durationMs)
    }

  internal fun parseItunesResponse(
    rawJson: String,
    wantTitle: String,
    wantArtist: String,
    durationMs: Long?,
  ): ItunesTrackInfo? {
    val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return null
    val results = root["results"] as? JsonArray ?: return null
    val candidates =
      results.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val trackName = (obj["trackName"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
          ?: return@mapNotNull null
        val artistName = (obj["artistName"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val durSec =
          (obj["trackTimeMillis"] as? JsonPrimitive)?.longOrNull?.let { (it / 1000L).toInt() }
        TrackMatcher.MatchCandidate(obj, trackName, artistName, durSec)
      }
    val best =
      TrackMatcher.selectBestMatch(
        candidates = candidates,
        title = wantTitle,
        artist = wantArtist,
        durationMs = durationMs,
        isAudioOnly = true,
      ) ?: return null

    val albumTitle = (best["collectionName"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    val genre = (best["primaryGenreName"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    val releaseDate =
      (best["releaseDate"] as? JsonPrimitive)?.contentOrNull?.take(10)?.takeIf { it.isNotBlank() }
    val art =
      (best["artworkUrl100"] as? JsonPrimitive)?.contentOrNull
        ?.replace("100x100bb", "1000x1000bb")
        ?.takeIf { it.startsWith("https://") }

    if (albumTitle == null && genre == null && releaseDate == null && art == null) return null
    return ItunesTrackInfo(
      albumTitle = albumTitle,
      genre = genre,
      releaseDate = releaseDate,
      artworkUrl1000 = art,
    )
  }
}
