package com.music.paxsenix

import android.content.Context
import com.music.paxsenix.models.LyricsResponse
import com.music.paxsenix.models.SearchResponse
import com.music.paxsenix.models.SearchResult
import echo.music.iad1tya.betterlyrics.TTMLParser
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import timber.log.Timber

private inline fun <T> runSuspendCatching(block: () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (ce: CancellationException) {
    throw ce
  } catch (t: Throwable) {
    Result.failure(t)
  }

object Paxsenix {
  @Volatile var sharedOkHttpClient: OkHttpClient? = null
  @Volatile private var client: HttpClient? = null
  @Volatile private var clientBase: OkHttpClient? = null
  private var appVersion: String = "Unknown"

  private val CLEANUP_REGEX = Regex("""\s*\(.*?\)|\s*\[.*?\]""")
  private val WHITESPACE_REGEX = Regex("\\s+")
  private val jsonFormat = Json {
    isLenient = true
    ignoreUnknownKeys = true
  }

  private fun buildClient(base: OkHttpClient?): HttpClient =
    HttpClient(OkHttp) {
      engine {
        if (base != null) {
          preconfigured = base
        }
      }
      install(HttpTimeout) {
        requestTimeoutMillis = 5_000
        connectTimeoutMillis = 4_000
      }
      install(ContentNegotiation) { json(jsonFormat) }

      defaultRequest {
        url("https://lyrics.paxsenix.org")
        header("User-Agent", "CadenceMusic/$appVersion")
      }

      expectSuccess = true
    }

  fun init(context: Context) {
    val base = sharedOkHttpClient
    if (client != null && clientBase === base) return

    synchronized(this) {
      if (client != null && clientBase === base) return

      appVersion =
        try {
          context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown"
        } catch (e: Exception) {
          Timber.e(e, "Failed to get app version")
          "Unknown"
        }

      Timber.d("Initializing Paxsenix with version: $appVersion")

      client = buildClient(base)
      clientBase = base

      Timber.d("Paxsenix HTTP client initialized")
    }
  }

  private val httpClient: HttpClient
    get() {
      val current =
        client ?: throw IllegalStateException("Paxsenix.init() must be called before using Paxsenix")
      val base = sharedOkHttpClient
      if (clientBase === base) return current
      return synchronized(this) {
        val existing = client ?: throw IllegalStateException("Paxsenix.init() must be called before using Paxsenix")
        if (clientBase === base) return@synchronized existing
        buildClient(base).also {
          client = it
          clientBase = base
        }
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

  private suspend fun search(query: String): List<SearchResult> = runSuspendCatching {
    Timber.d("Searching for: $query")
    val response =
      httpClient.get("/apple-music/search") { parameter("q", query) }.body<SearchResponse>()

    Timber.d("Search results count: ${response.size}")
    response
  }
    .getOrElse { e ->
      Timber.e(e, "Search error: ${e.message}")
      emptyList()
    }

  suspend fun getLyrics(
    title: String,
    artist: String,
    duration: Int,
    album: String? = null,
  ): Result<String> = runSuspendCatching {
    val (cleanedTitle, cleanedArtist) =
      com.music.echo.metadata.cleaner.MetadataCleaner.clean(title, artist).toSearchQuery()

    Timber.d("getLyrics: title='$title', artist='$artist', duration=$duration")

    val searchQueries = buildList {
      add("$cleanedTitle $cleanedArtist")
      add(cleanedTitle)
      if (!album.isNullOrBlank()) {
        add("$cleanedTitle $cleanedArtist $album")
      }
    }

    var allResults: List<Pair<SearchResult, Double>> = emptyList()

    for (query in searchQueries) {
      if (allResults.isEmpty()) {
        val searchResults = search(query)
        if (searchResults.isNotEmpty()) {
          allResults = scoreAndFilterResults(searchResults, title, artist, duration)
        }
      }
    }

    if (allResults.isEmpty()) {
      Timber.w("No tracks found for any query")
      throw IllegalStateException("No tracks found on Paxsenix")
    }

    // Fetch top candidates in parallel; return the first word-timed result,
    // or the best plain/line-synced result if none have word timings.
    val candidates = allResults.take(5)
    return@runSuspendCatching coroutineScope {
      val jobs = candidates.map { (result, score) ->
        async {
          Timber.d("Fetching (parallel): ${result.displayName} (ID: ${result.id}, score: $score)")
          result to
            runSuspendCatching { fetchLyricsForTrackWithType(result.id) }.getOrDefault("" to false)
        }
      }

      var plainFallback: String? = null
      try {
        val remaining = jobs.toMutableList()
        while (remaining.isNotEmpty()) {
          val (_, lrcPair) = select { remaining.forEach { deferred -> deferred.onAwait { it } } }
          remaining.removeAll { it.isCompleted }
          val (lrc, hasWordTimings) = lrcPair
          if (lrc.isNotEmpty()) {
            if (hasWordTimings) {
              return@coroutineScope lrc
            } else if (plainFallback == null) {
              plainFallback = lrc
            }
          }
        }
      } finally {
        coroutineContext.cancelChildren()
      }

      plainFallback?.let {
        Timber.d("Using Paxsenix lyrics without word-level sync")
        return@coroutineScope it
      }
      Timber.w("No lyrics content from Paxsenix for matched tracks")
      throw IllegalStateException("No lyrics available from Paxsenix")
    }
  }

  private fun scoreAndFilterResults(
    results: List<SearchResult>,
    title: String,
    artist: String,
    duration: Int,
  ): List<Pair<SearchResult, Double>> {
    val durationMs = duration * 1000

    val (queryTitle, queryArtist) =
      com.music.echo.metadata.cleaner.MetadataCleaner.clean(title, artist).toSearchQuery()
    val cleanedTitle = queryTitle.replace(CLEANUP_REGEX, "").lowercase().trim()
    val cleanedArtist = queryArtist.lowercase()

    val targetIsMixed = title.contains("mixed", ignoreCase = true)
    val targetIsRemix = title.contains("remix", ignoreCase = true)

    return results
      .map { result ->
        var score = 0.0

        result.duration?.let { d ->
          val diff = abs(d - durationMs)
          when {
            diff <= 2000 -> score += 100
            diff <= 5000 -> score += 50
            diff <= 10000 -> score += 10
            else -> score -= 50
          }
        }

        val resultTitleCleaned = result.displayName.replace(CLEANUP_REGEX, "").lowercase().trim()
        when {
          resultTitleCleaned == cleanedTitle -> score += 80
          resultTitleCleaned.contains(cleanedTitle) || cleanedTitle.contains(resultTitleCleaned) ->
            score += 40
        }

        val resultIsMixed = result.displayName.contains("mixed", ignoreCase = true)
        val resultIsRemix = result.displayName.contains("remix", ignoreCase = true)
        if (resultIsMixed && !targetIsMixed) score -= 60
        if (resultIsRemix && !targetIsRemix) score -= 40

        val resultArtistLower = result.displayArtist.lowercase()
        when {
          resultArtistLower.contains(cleanedArtist) -> score += 50
          else -> {
            val artistWords = cleanedArtist.split(WHITESPACE_REGEX).filter { it.length > 2 }
            if (artistWords.any { resultArtistLower.contains(it) }) score += 25
          }
        }

        result to score
      }
      .sortedByDescending { it.second }
      .filter { it.second > 0 }
      .take(10)
  }

  private suspend fun fetchLyricsForTrackWithType(id: String): Pair<String, Boolean> {
    val result = fetchLyricsForTrack(id)
    if (result.isSuccess) {
      val lrc = result.getOrNull()!!
      val hasWordTimings = lrc.contains("<") && lrc.contains(">")
      return lrc to hasWordTimings
    }
    return "" to false
  }

  private suspend fun fetchLyricsForTrack(id: String): Result<String> = runSuspendCatching {
    Timber.d("Fetching lyrics for track ID: $id")

    val response =
      httpClient.get("/apple-music/lyrics") { parameter("id", id) }.body<LyricsResponse>()

    val lyricsType = response.type
    Timber.d("Lyrics response: type=$lyricsType")

    if (!response.ttmlContent.isNullOrBlank()) {
      val lrc = convertTTMLToAppFormat(response.ttmlContent)
      if (lrc.isNotEmpty()) {
        Timber.d("Generated LRC from ttmlContent using TTMLParser")
        return@runSuspendCatching lrc
      }
    }

    if (!response.elrcMultiPerson.isNullOrBlank()) {
      Timber.d("Using elrcMultiPerson as fallback")
      return@runSuspendCatching response.elrcMultiPerson
    }
    if (!response.elrc.isNullOrBlank()) {
      Timber.d("Using elrc as fallback")
      return@runSuspendCatching response.elrc
    }
    if (!response.plain.isNullOrBlank()) {
      Timber.d("Using plain lyrics field")
      return@runSuspendCatching response.plain
    }

    if (response.content.isEmpty()) {
      throw IllegalStateException("No lyrics found")
    }

    val hasWordLevel = lyricsType == "Syllable"
    Timber.d("Using content array as source, hasWordLevel=$hasWordLevel")

    if (!hasWordLevel) {
      val plain =
        response.content
          .map { line -> line.text.joinToString(" ") { it.text } }
          .filter { it.isNotBlank() }
          .joinToString("\n")
      return@runSuspendCatching plain
    }

    val lrc = buildString {
      response.content.forEach { line ->
        val timeMs = line.timestamp
        val minutes = timeMs / 1000 / 60
        val seconds = (timeMs / 1000) % 60
        val centiseconds = (timeMs % 1000) / 10

        val agent =
          when {
            line.background -> "{bg}"
            line.oppositeTurn -> "{agent:v2}"
            else -> "{agent:v1}"
          }

        val lineText = line.text.joinToString(" ") { it.text }

        if (lineText.isNotBlank()) {
          appendLine(
            String.format(
              Locale.US,
              "[%02d:%02d.%02d]%s%s",
              minutes,
              seconds,
              centiseconds,
              agent,
              lineText,
            ),
          )
          if (line.text.isNotEmpty()) {
            val wordsData =
              line.text.joinToString("|") { word ->
                "${word.text}:${word.timestamp.toDouble() / 1000}:${word.endtime.toDouble() / 1000}"
              }
            if (wordsData.isNotEmpty()) appendLine("<$wordsData>")
          }
        }
      }
    }

    return@runSuspendCatching lrc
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

    val searchQueries = listOf("$cleanedTitle $cleanedArtist", cleanedTitle)
    var plainFallback: String? = null
    var scoredResults: List<Pair<SearchResult, Double>> = emptyList()

    for (query in searchQueries) {
      val results = search(query)
      if (results.isEmpty()) continue
      val filtered = scoreAndFilterResults(results, title, artist, duration)
      if (filtered.isNotEmpty()) {
        scoredResults = filtered
        break
      }
    }

    // Fetch top 3 candidates in parallel; deliver word-timed result first.
    val candidates = scoredResults.take(3)
    coroutineScope {
      val jobs = candidates.map { (result, _) ->
        async {
          Timber.d("Fetching (parallel/all): ${result.displayName}")
          runSuspendCatching { fetchLyricsForTrackWithType(result.id) }.getOrDefault("" to false)
        }
      }
      try {
        val remaining = jobs.toMutableList()
        while (remaining.isNotEmpty()) {
          val (lrc, hasWordTimings) =
            select { remaining.forEach { deferred -> deferred.onAwait { it } } }
          remaining.removeAll { it.isCompleted }
          if (lrc.isNotEmpty()) {
            if (hasWordTimings) {
              callback(lrc)
              return@coroutineScope
            } else if (plainFallback == null) {
              plainFallback = lrc
            }
          }
        }
      } finally {
        coroutineContext.cancelChildren()
      }
    }

    plainFallback?.let {
      Timber.d("Offering plain/non-synced lyrics as fallback")
      callback(it)
    }
  }

  private fun convertTTMLToAppFormat(ttml: String): String {
    return try {
      val parsedLines = TTMLParser.parseTTML(ttml)
      TTMLParser.toLRC(parsedLines)
    } catch (e: Exception) {
      Timber.e(e, "TTML conversion failed: ${e.message}")
      ""
    }
  }
}
