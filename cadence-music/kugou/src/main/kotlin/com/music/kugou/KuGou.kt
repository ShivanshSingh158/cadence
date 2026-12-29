package com.music.kugou

import com.music.kugou.models.DownloadLyricsResponse
import com.music.kugou.models.Keyword
import com.music.kugou.models.SearchLyricsResponse
import com.music.kugou.models.SearchSongResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.encodeURLParameter
import io.ktor.serialization.kotlinx.json.json
import java.lang.Integer.min
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.ExperimentalSerializationApi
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

@OptIn(ExperimentalSerializationApi::class, ExperimentalEncodingApi::class)
private val jsonFormat = Json {
  ignoreUnknownKeys = true
  explicitNulls = false
  encodeDefaults = true
}

@Volatile private var cachedKuGouClientPair: Pair<OkHttpClient?, HttpClient>? = null
private val kuGouClientLock = Any()

@OptIn(ExperimentalEncodingApi::class)
private fun kuGouClient(): HttpClient {
  val base = KuGou.sharedOkHttpClient
  cachedKuGouClientPair?.let { if (it.first === base) return it.second }
  return synchronized(kuGouClientLock) {
    cachedKuGouClientPair?.let { if (it.first === base) return@synchronized it.second }
    HttpClient(OkHttp) {
      expectSuccess = true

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

      defaultRequest {
        header(HttpHeaders.UserAgent, "CadenceMusic/Android (https://cadenceplay.vercel.app)")
        header(HttpHeaders.Accept, "application/json")
      }

      install(ContentNegotiation) {
        json(jsonFormat)
        json(jsonFormat, ContentType.Text.Plain)
      }

      install(ContentEncoding) {
        gzip()
        deflate()
      }
    }.also { cachedKuGouClientPair = base to it }
  }
}

private const val PAGE_SIZE = 8
private const val HEAD_CUT_LIMIT = 30

/** KuGou Lyrics Library Modified from [ViMusic](https://github.com/vfsfitvnm/ViMusic) */
object KuGou {
  @Volatile var sharedOkHttpClient: OkHttpClient? = null
  var useTraditionalChinese: Boolean = false

  suspend fun getLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
  ): Result<String> = runSuspendCatching {
    val keyword = generateKeyword(title, artist, album)
    getLyricsCandidate(keyword, duration)?.let { candidate ->
      Base64.Default.decode(downloadLyrics(candidate.id, candidate.accesskey).content)
        .decodeToString()
        .normalize()
    } ?: throw IllegalStateException("No lyrics candidate")
  }

  suspend fun getAllPossibleLyricsOptions(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
    callback: (String) -> Unit,
  ) {
    val keyword = generateKeyword(title, artist, album)
    searchSongs(keyword).data.info.forEach {
      currentCoroutineContext().ensureActive()
      if (duration == -1 || abs(it.duration - duration) <= DURATION_TOLERANCE) {
        searchLyricsByHash(it.hash).candidates.firstOrNull()?.let { candidate ->
          Base64.Default.decode(downloadLyrics(candidate.id, candidate.accesskey).content)
            .decodeToString()
            .normalize()
            .let(callback)
        }
      }
    }
    searchLyricsByKeyword(keyword, duration).candidates.forEach { candidate ->
      currentCoroutineContext().ensureActive()
      Base64.Default.decode(downloadLyrics(candidate.id, candidate.accesskey).content)
        .decodeToString()
        .normalize()
        .let(callback)
    }
  }

  suspend fun getLyricsCandidate(keyword: Keyword, duration: Int): SearchLyricsResponse.Candidate? {
    searchSongs(keyword).data.info.forEach { song ->
      if (
        duration == -1 || abs(song.duration - duration) <= DURATION_TOLERANCE
      ) { // if duration == -1, we don't care duration
        val candidate = searchLyricsByHash(song.hash).candidates.firstOrNull()
        if (candidate != null) return candidate
      }
    }
    return searchLyricsByKeyword(keyword, duration).candidates.firstOrNull()
  }

  suspend fun searchSongs(keyword: Keyword) =
    kuGouClient()
      .get("https://mobileservice.kugou.com/api/v3/search/song") {
        parameter("version", 9108)
        parameter("plat", 0)
        parameter("pagesize", PAGE_SIZE)
        parameter("showtype", 0)
        val searchQuery = buildString {
          append(keyword.title)
          append(" - ")
          append(keyword.artist)
          if (!keyword.album.isNullOrBlank()) {
            append(" ")
            append(keyword.album)
          }
        }
        url.encodedParameters.append("keyword", searchQuery.encodeURLParameter(spaceToPlus = false))
      }
      .body<SearchSongResponse>()

  private suspend fun searchLyricsByKeyword(keyword: Keyword, duration: Int) =
    kuGouClient()
      .get("https://lyrics.kugou.com/search") {
        parameter("ver", 1)
        parameter("man", "yes")
        parameter("client", "pc")
        parameter(
          "duration",
          duration.takeIf { it != -1 }?.times(1000),
        ) // if duration == -1, we don't care duration
        val searchQuery = buildString {
          append(keyword.title)
          append(" - ")
          append(keyword.artist)
          if (!keyword.album.isNullOrBlank()) {
            append(" ")
            append(keyword.album)
          }
        }
        url.encodedParameters.append("keyword", searchQuery.encodeURLParameter(spaceToPlus = false))
      }
      .body<SearchLyricsResponse>()

  private suspend fun searchLyricsByHash(hash: String) =
    kuGouClient()
      .get("https://lyrics.kugou.com/search") {
        parameter("ver", 1)
        parameter("man", "yes")
        parameter("client", "pc")
        parameter("hash", hash)
      }
      .body<SearchLyricsResponse>()

  private suspend fun downloadLyrics(id: Long, accessKey: String) =
    kuGouClient()
      .get("https://lyrics.kugou.com/download") {
        parameter("fmt", "lrc")
        parameter("charset", "utf8")
        parameter("client", "pc")
        parameter("ver", 1)
        parameter("id", id)
        parameter("accesskey", accessKey)
      }
      .body<DownloadLyricsResponse>()

  private fun normalizeTitle(title: String) =
    title
      .replace(PAREN_ASCII_REGEX, "")
      .replace(PAREN_CJK_REGEX, "")
      .replace(CORNER_SINGLE_REGEX, "")
      .replace(CORNER_DOUBLE_REGEX, "")
      .replace(ANGLE_ASCII_REGEX, "")
      .replace(ANGLE_DOUBLE_REGEX, "")
      .replace(ANGLE_SINGLE_REGEX, "")
      .replace(ANGLE_FULLWIDTH_REGEX, "")

  private fun normalizeArtist(artist: String) =
    artist
      .replace(", ", "、")
      .replace(" & ", "、")
      .replace(".", "")
      .replace("和", "、")
      .replace(PAREN_ASCII_REGEX, "")
      .replace(PAREN_CJK_REGEX, "")

  fun generateKeyword(title: String, artist: String, album: String? = null) =
    Keyword(normalizeTitle(title), normalizeArtist(artist), album)

  private fun String.normalize(): String =
    lines()
      .filter { line -> line.matches(ACCEPTED_REGEX) }
      .let { lines ->
        // Remove useless information such as singer, writer, composer, guitar, etc.
        var headCutLine = 0
        for (i in min(HEAD_CUT_LIMIT, lines.lastIndex) downTo 0) {
          if (lines[i].matches(BANNED_REGEX)) {
            headCutLine = i + 1
            break
          }
        }
        val filteredLines = lines.drop(headCutLine)

        var tailCutLine = 0
        for (i in min(lines.size - HEAD_CUT_LIMIT, lines.lastIndex) downTo 0) {
          if (lines[lines.lastIndex - i].matches(BANNED_REGEX)) {
            tailCutLine = i + 1
            break
          }
        }
        val finalLines = filteredLines.dropLast(tailCutLine)

        return@let finalLines.joinToString("\n")
      }

  private val PAREN_ASCII_REGEX = Regex("\\(.*\\)")
  private val PAREN_CJK_REGEX = Regex("（.*）")
  private val CORNER_SINGLE_REGEX = Regex("「.*」")
  private val CORNER_DOUBLE_REGEX = Regex("『.*』")
  private val ANGLE_ASCII_REGEX = Regex("<.*>")
  private val ANGLE_DOUBLE_REGEX = Regex("《.*》")
  private val ANGLE_SINGLE_REGEX = Regex("〈.*〉")
  private val ANGLE_FULLWIDTH_REGEX = Regex("＜.*＞")

  @Suppress("RegExpRedundantEscape")
  private val ACCEPTED_REGEX = "\\[(\\d\\d):(\\d\\d)\\.(\\d{2,3})\\].*".toRegex()
  private val BANNED_REGEX = ".+].+[:：].+".toRegex()

  private const val DURATION_TOLERANCE = 8
}
