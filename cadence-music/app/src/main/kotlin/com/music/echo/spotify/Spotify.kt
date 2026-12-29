/*
 * Cadence Music (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package echo.music.iad1tya.spotify

import echo.music.iad1tya.spotify.models.SpotifyAlbum
import echo.music.iad1tya.spotify.models.SpotifyArtist
import echo.music.iad1tya.spotify.models.SpotifyImage
import echo.music.iad1tya.spotify.models.SpotifyPaging
import echo.music.iad1tya.spotify.models.SpotifyPlaylist
import echo.music.iad1tya.spotify.models.SpotifyPlaylistOwner
import echo.music.iad1tya.spotify.models.SpotifyPlaylistTrack
import echo.music.iad1tya.spotify.models.SpotifyPlaylistTracksRef
import echo.music.iad1tya.spotify.models.SpotifyRecommendations
import echo.music.iad1tya.spotify.models.SpotifySavedTrack
import echo.music.iad1tya.spotify.models.SpotifySearchResult
import echo.music.iad1tya.spotify.models.SpotifySimpleAlbum
import echo.music.iad1tya.spotify.models.SpotifySimpleArtist
import echo.music.iad1tya.spotify.models.SpotifyTrack
import echo.music.iad1tya.spotify.models.SpotifyUser
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Spotify API client that uses the internal GraphQL API (api-partner.spotify.com) for most
 * operations, falling back to the public REST API (api.spotify.com/v1/) only for endpoints without
 * a GraphQL equivalent (top tracks/artists, recommendations, related artists).
 *
 * GraphQL persisted-query hashes sourced from:
 * https://github.com/sonic-liberation/hetu_spotify_gql_client
 */
object Spotify {
  @Volatile var accessToken: String? = null

  private const val GQL_URL = "https://api-partner.spotify.com/pathfinder/v2/query"

  private fun randomUserAgent(): String {
    val osOptions =
      arrayOf(
        "Windows NT 10.0; Win64; x64",
        "Macintosh; Intel Mac OS X 10_15_7",
        "X11; Linux x86_64",
      )
    val chromeBase = 140
    val chromeMajor = chromeBase - (0..4).random()
    val chromePatch = (0..499).random()
    val os = osOptions.random()
    return "Mozilla/5.0 ($os) AppleWebKit/537.36 (KHTML, like Gecko) " +
      "Chrome/$chromeMajor.0.$chromePatch.0 Safari/537.36"
  }

  private val json = Json {
    isLenient = true
    ignoreUnknownKeys = true
    coerceInputValues = true
  }

  private val sharedOkHttpClient by lazy {
    echo.music.iad1tya.net.CadenceHttpClient.base
      .newBuilder()
      .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
      .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
      .writeTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
      .callTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
      .build()
  }

  private val restClient by lazy {
    HttpClient(OkHttp) {
      engine {
        preconfigured = sharedOkHttpClient
      }
      install(ContentNegotiation) { json(json) }
      defaultRequest {
        url("https://api.spotify.com/v1/")
        header("User-Agent", randomUserAgent())
        header("app-platform", "WebPlayer")
        header("Origin", "https://open.spotify.com")
        header("Referer", "https://open.spotify.com/")
      }
      expectSuccess = false
    }
  }

  private val gqlClient by lazy {
    HttpClient(OkHttp) {
      engine {
        preconfigured = sharedOkHttpClient
      }
      defaultRequest {
        header("User-Agent", randomUserAgent())
        header("app-platform", "WebPlayer")
        header("Origin", "https://open.spotify.com")
        header("Referer", "https://open.spotify.com/")
        header("Accept", "application/json")
      }
      expectSuccess = false
    }
  }

  class SpotifyException(
    val statusCode: Int,
    override val message: String,
    val retryAfterSec: Long = 0,
    val isConfirmedInvalidSession: Boolean = false,
  ) : Exception(message)

  /**
   * Remote kill-switch set of disabled Spotify operations (e.g. `browseAll`, `browsePage`,
   * `recommendations`). Populated by `CadenceRemoteConfig` so dead endpoints fail in 0 ms.
   */
  @Volatile var disabledOperations: Set<String> = emptySet()

  @Volatile var logger: ((level: String, message: String) -> Unit)? = null

  private fun log(
    level: String,
    message: String,
  ) {
    logger?.invoke(level, message)
  }

  // ── JSON navigation helpers ──────────────────────────────────────────

  private fun JsonObject.obj(key: String): JsonObject? =
    try {
      this[key]?.takeIf { it !is JsonNull }?.jsonObject
    } catch (_: Exception) {
      null
    }

  private fun JsonObject.str(key: String): String? =
    try {
      this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull
    } catch (_: Exception) {
      null
    }

  private fun JsonObject.int(key: String): Int? =
    try {
      this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.intOrNull
    } catch (_: Exception) {
      null
    }

  private fun JsonObject.arr(key: String): JsonArray? =
    try {
      this[key]?.takeIf { it !is JsonNull }?.jsonArray
    } catch (_: Exception) {
      null
    }

  private fun JsonObject.bool(key: String): Boolean? =
    try {
      this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.content?.toBooleanStrictOrNull()
    } catch (_: Exception) {
      null
    }

  // ── GraphQL core ─────────────────────────────────────────────────────

  /**
   * Callback invoked when a GQL hash is rejected (PersistedQueryNotFound). The app module sets this
   * to trigger a remote hash refresh.
   */
  @Volatile var onHashExpired: ((operationName: String) -> Unit)? = null

  private suspend fun graphqlPost(
    operationName: String,
    variables: JsonObject = buildJsonObject {},
  ): JsonObject {
    val token =
      accessToken
        ?: throw SpotifyException(401, "Not authenticated").also {
          log("E", "GQL $operationName — no token")
        }

    if (operationName in disabledOperations) {
      throw SpotifyException(412, "Operation $operationName disabled by remote config")
    }

    val primaryHash = SpotifyHashProvider.getHash(operationName)
    val hashCandidates = buildList {
      add(primaryHash)
      SpotifyHashProvider.getPreviousHash(operationName)?.let { prev ->
        if (prev != primaryHash) add(prev)
      }
    }

    for ((hashIdx, sha256Hash) in hashCandidates.withIndex()) {
      val body = buildGqlBody(operationName, sha256Hash, variables)
      val result = executeGqlWithRetries(operationName, token, body)

      if (result.isPersistedQueryNotFound) {
        if (hashIdx < hashCandidates.lastIndex) {
          log("W", "GQL $operationName hash rejected, trying previous_hash")
          continue
        }
        log("E", "GQL $operationName all known hashes rejected, triggering remote refresh")
        onHashExpired?.invoke(operationName)
        throw SpotifyException(
          412,
          "PersistedQueryNotFound for $operationName — hash may have rotated",
        )
      }

      return result.json
        ?: throw SpotifyException(
          502,
          "Empty GQL response for $operationName",
        )
    }

    throw SpotifyException(412, "No valid hash found for $operationName")
  }

  private fun buildGqlBody(
    operationName: String,
    sha256Hash: String,
    variables: JsonObject,
  ): JsonObject = buildJsonObject {
    put("variables", variables)
    put("operationName", operationName)
    putJsonObject("extensions") {
      putJsonObject("persistedQuery") {
        put("version", 1)
        put("sha256Hash", sha256Hash)
      }
    }
  }

  private class GqlResult(
    val json: JsonObject?,
    val isPersistedQueryNotFound: Boolean,
  )

  private suspend fun executeGqlWithRetries(
    operationName: String,
    token: String,
    body: JsonObject,
  ): GqlResult {
    val maxRetries = 3
    for (attempt in 0 until maxRetries) {
      log(
        "D",
        "GQL POST $operationName (auth=present, len=${token.length})" +
          if (attempt > 0) " [retry $attempt]" else "",
      )

      val response =
        gqlClient.post(GQL_URL) {
          header("Authorization", "Bearer $token")
          setBody(
            TextContent(
              body.toString(),
              ContentType.Application.Json.withParameter("charset", "UTF-8"),
            ),
          )
        }

      log("D", "GQL POST $operationName -> ${response.status.value}")

      if (response.status == HttpStatusCode.Unauthorized) {
        throw SpotifyException(401, "Token expired or invalid")
      }
      if (response.status == HttpStatusCode.TooManyRequests) {
        val retryAfter = response.headers["Retry-After"]?.toLongOrNull() ?: (2L * (attempt + 1))
        if (attempt < maxRetries - 1 && retryAfter <= 8L) {
          log(
            "W",
            "GQL $operationName -> 429, waiting ${retryAfter}s (attempt ${attempt + 1}/$maxRetries)",
          )
          delay(retryAfter * 1000)
          continue
        }
        throw SpotifyException(429, "Rate limited", retryAfterSec = retryAfter)
      }
      if (response.status == HttpStatusCode.PreconditionFailed) {
        return GqlResult(json = null, isPersistedQueryNotFound = true)
      }
      if (response.status.value !in 200..299) {
        val safeSnippet =
          echo.music.iad1tya.utils.SecretRedactor.redact(response.bodyAsText()).take(160)
        log("E", "GQL $operationName FAILED: ${response.status.value} — $safeSnippet")
        throw SpotifyException(
          response.status.value,
          "GraphQL error ${response.status.value}: $safeSnippet",
        )
      }

      val rawBody = response.bodyAsText()
      val classified =
        echo.music.iad1tya.net.HttpSafety.classifyBeforeJsonParse(
          statusCode = response.status.value,
          contentType = response.headers["Content-Type"],
          body = rawBody,
          retryAfterHeader = response.headers["Retry-After"],
        )
      if (classified != null) {
        when (classified) {
          is echo.music.iad1tya.net.HttpSafety.ApiPayloadResult.Blocked ->
            throw SpotifyException(503, "GraphQL blocked (${classified.reason})")
          is echo.music.iad1tya.net.HttpSafety.ApiPayloadResult.SchemaDrift ->
            throw SpotifyException(502, "GraphQL schema drift (${classified.reason})")
          is echo.music.iad1tya.net.HttpSafety.ApiPayloadResult.RateLimited ->
            throw SpotifyException(429, "Rate limited", retryAfterSec = classified.retryAfterSec)
          is echo.music.iad1tya.net.HttpSafety.ApiPayloadResult.AuthInvalid ->
            throw SpotifyException(classified.statusCode, classified.reason)
          is echo.music.iad1tya.net.HttpSafety.ApiPayloadResult.TransientError ->
            throw SpotifyException(classified.statusCode, classified.reason)
          is echo.music.iad1tya.net.HttpSafety.ApiPayloadResult.Ok -> Unit
        }
      }

      val responseJson =
        runCatching { json.parseToJsonElement(rawBody) as? JsonObject }.getOrNull()
          ?: throw SpotifyException(502, "GraphQL schema drift: non-object JSON payload")

      val errors = responseJson.arr("errors")
      if (errors != null && errors.isNotEmpty()) {
        val errorMsg = (errors[0] as? JsonObject)?.str("message") ?: "Unknown GraphQL error"
        if (errorMsg.contains("PersistedQueryNotFound", ignoreCase = true)) {
          return GqlResult(json = null, isPersistedQueryNotFound = true)
        }
        log("E", "GQL $operationName returned error: $errorMsg")
        throw SpotifyException(400, "GraphQL: $errorMsg")
      }

      return GqlResult(json = responseJson, isPersistedQueryNotFound = false)
    }

    throw SpotifyException(429, "Rate limited after $maxRetries retries")
  }

  // ── REST core (fallback for endpoints without GQL equivalent) ────────

  private suspend inline fun <reified T> authenticatedGet(
    endpoint: String,
    failFastOn429: Boolean = false,
    crossinline block: io.ktor.client.request.HttpRequestBuilder.() -> Unit = {},
  ): T {
    val token =
      accessToken
        ?: throw SpotifyException(401, "Not authenticated").also {
          log("E", "REST $endpoint — no token")
        }

    val maxRetries = if (failFastOn429) 1 else 3
    val maxRetryDelaySec = 3L
    for (attempt in 0 until maxRetries) {
      log(
        "D",
        "REST GET ${echo.music.iad1tya.utils.SecretRedactor.redactUrl(endpoint)} (auth=present, len=${token.length})" +
          if (attempt > 0) " [retry $attempt]" else "",
      )
      val response =
        restClient.get(endpoint) {
          header("Authorization", "Bearer $token")
          block()
        }
      log("D", "REST GET $endpoint -> ${response.status.value}")

      if (response.status == HttpStatusCode.Unauthorized) {
        throw SpotifyException(401, "Token expired or invalid")
      }
      if (response.status == HttpStatusCode.TooManyRequests) {
        val retryAfter = response.headers["Retry-After"]?.toLongOrNull() ?: (2L * (attempt + 1))
        if (failFastOn429 || retryAfter > maxRetryDelaySec) {
          log("W", "REST $endpoint -> 429, failing fast (retryAfter=${retryAfter}s)")
          throw SpotifyException(429, "Rate limited", retryAfterSec = retryAfter)
        }
        if (attempt < maxRetries - 1) {
          log(
            "W",
            "REST $endpoint -> 429, waiting ${retryAfter}s (attempt ${attempt + 1}/$maxRetries)",
          )
          delay(retryAfter * 1000)
          continue
        }
        throw SpotifyException(429, "Rate limited", retryAfterSec = retryAfter)
      }
      if (response.status.value !in 200..299) {
        val bodyText = response.bodyAsText()
        log("E", "REST $endpoint FAILED: ${response.status.value} — ${bodyText.take(200)}")
        throw SpotifyException(
          response.status.value,
          "Spotify API error ${response.status.value}: $bodyText",
        )
      }
      val rawText = response.bodyAsText()
      if (echo.music.iad1tya.net.HttpSafety.looksLikeHtmlChallenge(response.headers["Content-Type"], rawText)) {
        throw SpotifyException(503, "REST $endpoint returned HTML challenge instead of JSON")
      }
      return json.decodeFromString<T>(rawText)
    }

    throw SpotifyException(429, "Rate limited after $maxRetries retries")
  }

  // ── GQL response converters ──────────────────────────────────────────

  private fun parseGqlImage(source: JsonObject): SpotifyImage? {
    val url = source.str("url") ?: return null
    return SpotifyImage(url = url, height = source.int("height"), width = source.int("width"))
  }

  private fun parseGqlImages(sources: JsonArray?): List<SpotifyImage> =
    sources?.mapNotNull { parseGqlImage(it.jsonObject) } ?: emptyList()

  private fun parseGqlSimpleArtist(artistObj: JsonObject): SpotifySimpleArtist? {
    val uri = artistObj.str("uri") ?: return null
    return SpotifySimpleArtist(
      id = uri.substringAfterLast(":"),
      name = artistObj.obj("profile")?.str("name") ?: "",
      uri = uri,
    )
  }

  /**
   * Parses the common track data structure shared across multiple GQL operations (fetchPlaylist,
   * fetchLibraryTracks, queryArtistOverview, etc.).
   *
   * @param albumOverride When non-null, used instead of the `albumOfTrack` field (needed for
   *   album-track responses where no albumOfTrack is present).
   * @param uriOverride When non-null, used as the track URI instead of reading it from [trackData].
   *   Needed when the URI lives on a wrapper object (e.g. `track._uri`) rather than inside
   *   `track.data`.
   */
  private fun parseGqlTrack(
    trackData: JsonObject,
    albumOverride: SpotifySimpleAlbum? = null,
    uriOverride: String? = null,
  ): SpotifyTrack {
    val uri = uriOverride ?: trackData.str("uri") ?: trackData.str("_uri") ?: ""
    val trackId = uri.substringAfterLast(":")

    val artists =
      trackData.obj("artists")?.arr("items")?.mapNotNull { elem ->
        parseGqlSimpleArtist(elem.jsonObject)
      } ?: emptyList()

    val album =
      albumOverride
        ?: run {
          val albumData = trackData.obj("albumOfTrack")
          val albumUri = albumData?.str("uri") ?: ""
          val albumId = albumUri.substringAfterLast(":")
          SpotifySimpleAlbum(
            id = albumId,
            name = albumData?.str("name") ?: "",
            images = parseGqlImages(albumData?.obj("coverArt")?.arr("sources")),
            uri = albumUri.ifEmpty { null },
          )
        }

    return SpotifyTrack(
      id = trackId,
      name = trackData.str("name") ?: "",
      artists = artists,
      album = album,
      durationMs = parseGqlTrackDurationMs(trackData),
      uri = uri.ifEmpty { null },
    )
  }

  /**
   * Extracts track duration in ms from GQL track payload. Tries multiple keys because different
   * operations may return duration as nested (duration.totalMilliseconds) or flat (durationMs /
   * duration_ms).
   */
  private fun parseGqlTrackDurationMs(trackData: JsonObject): Int {
    // Direct or nested trackDuration/duration objects
    trackData.obj("trackDuration")?.int("totalMilliseconds")?.let { if (it > 0) return it }
    trackData.obj("duration")?.int("totalMilliseconds")?.let { if (it > 0) return it }
    trackData.obj("track")?.obj("trackDuration")?.int("totalMilliseconds")?.let {
      if (it > 0) return it
    }
    trackData.obj("track")?.obj("duration")?.int("totalMilliseconds")?.let { if (it > 0) return it }
    // Flat milliseconds fields
    trackData.int("durationMs")?.let { if (it > 0) return it }
    trackData.int("duration_ms")?.let { if (it > 0) return it }
    trackData.obj("track")?.int("duration_ms")?.let { if (it > 0) return it }
    trackData.obj("track")?.int("durationMs")?.let { if (it > 0) return it }
    // Some APIs return duration in seconds
    trackData.int("duration")?.let { sec -> if (sec > 0) return sec * 1000 }
    trackData.obj("track")?.int("duration")?.let { sec -> if (sec > 0) return sec * 1000 }
    return 0
  }

  /**
   * Flattens the nested `images.items[].sources[]` structure used by playlists in the GQL response.
   */
  private fun parseGqlPlaylistImages(imagesObj: JsonObject?): List<SpotifyImage> =
    imagesObj?.arr("items")?.flatMap { imageGroup ->
      parseGqlImages(imageGroup.jsonObject.arr("sources"))
    } ?: emptyList()

  // ── User Profile (GQL with REST fallback) ──────────────────────────

  suspend fun me(): Result<SpotifyUser> = runCatching {
    try {
      val response = graphqlPost(operationName = "profileAttributes")
      val profile =
        response.obj("data")?.obj("me")?.obj("profile")
          ?: throw SpotifyException(500, "Invalid profileAttributes response")

      val uri = profile.str("uri") ?: ""
      SpotifyUser(
        id = uri.substringAfterLast(":"),
        displayName = profile.str("name"),
        email = null,
        images = parseGqlImages(profile.obj("avatar")?.arr("sources")),
      )
    } catch (e: Exception) {
      log("W", "GQL me() failed, falling back to REST: ${e.message}")
      authenticatedGet<SpotifyUser>("me")
    }
  }

  // ── Playlists (GQL: libraryV3) ──────────────────────────────────────

  suspend fun myPlaylists(
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyPlaylist>> = runCatching {
    val vars = buildJsonObject {
      putJsonArray("filters") { add("Playlists") }
      put("order", null as String?)
      put("textFilter", "")
      putJsonArray("features") {
        add("LIKED_SONGS")
        add("YOUR_EPISODES_V2")
        add("PRERELEASES")
        add("EVENTS")
      }
      put("limit", limit)
      put("offset", offset)
      // Ask Spotify to return every leaf playlist regardless of folder
      // nesting. Without flatten=true the response only contains root-
      // level items: top-level playlists plus FolderResponseWrapper
      // entries whose contents are never expanded — the parser below
      // ignores non-PlaylistResponseWrapper items, so anything inside
      // a folder would otherwise be invisible (issues #46, #78).
      put("flatten", true)
      putJsonArray("expandedFolders") {}
      put("folderUri", null as String?)
      put("includeFoldersWhenFlattening", false)
    }

    val response =
      graphqlPost(
        operationName = "libraryV3",
        variables = vars,
      )

    val libraryData =
      response.obj("data")?.obj("me")?.obj("libraryV3")
        ?: throw SpotifyException(500, "Invalid libraryV3 response")

    val totalCount = libraryData.int("totalCount") ?: 0
    val pagingInfo = libraryData.obj("pagingInfo")

    val playlists =
      libraryData.arr("items")?.mapNotNull { itemElem ->
        val wrapper = itemElem.jsonObject.obj("item") ?: return@mapNotNull null
        if (wrapper.str("__typename") != "PlaylistResponseWrapper") return@mapNotNull null
        parsePlaylistWrapper(wrapper)
      } ?: emptyList()

    SpotifyPaging(
      items = playlists,
      total = totalCount,
      limit = pagingInfo?.int("limit") ?: limit,
      offset = pagingInfo?.int("offset") ?: offset,
    )
  }

  // ── Library hierarchy (GQL: libraryV3, folders preserved) ───────────

  /**
   * Returns one level of the user's library tree. When [folderUri] is null the response is the
   * library root: top-level playlists plus folder containers. When [folderUri] is set, Spotify
   * treats that folder as the root and returns its direct children (which may include sub-folders).
   *
   * Use this for UIs that want to mirror the user's folder organization. For a flat list of every
   * playlist regardless of nesting, use [myPlaylists].
   */
  suspend fun myLibraryNode(
    folderUri: String? = null,
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<echo.music.iad1tya.spotify.models.SpotifyLibraryItem>> = runCatching {
    val vars = buildJsonObject {
      putJsonArray("filters") { add("Playlists") }
      put("order", null as String?)
      put("textFilter", "")
      putJsonArray("features") {
        add("LIKED_SONGS")
        add("YOUR_EPISODES_V2")
        add("PRERELEASES")
        add("EVENTS")
      }
      put("limit", limit)
      put("offset", offset)
      // flatten=false preserves folder boundaries; folderUri scopes
      // the response to a single level (null = root).
      put("flatten", false)
      putJsonArray("expandedFolders") {}
      if (folderUri != null) put("folderUri", folderUri) else put("folderUri", null as String?)
      put("includeFoldersWhenFlattening", true)
    }

    val response =
      graphqlPost(
        operationName = "libraryV3",
        variables = vars,
      )

    val libraryData =
      response.obj("data")?.obj("me")?.obj("libraryV3")
        ?: throw SpotifyException(500, "Invalid libraryV3 response")

    val totalCount = libraryData.int("totalCount") ?: 0
    val pagingInfo = libraryData.obj("pagingInfo")

    val rawItems = libraryData.arr("items").orEmpty()
    // Diagnostic: dump every wrapper's __typename so we can spot any
    // schema variation Spotify ships (the names have shifted historically).
    // Trim once we're confident the recognized set is stable.
    log("D", "myLibraryNode(folder=$folderUri): ${rawItems.size} raw items")
    val typeCounts = mutableMapOf<String, Int>()
    rawItems.forEach { itemElem ->
      val wrapper = itemElem.jsonObject.obj("item")
      val tn = wrapper?.str("__typename") ?: "<missing>"
      typeCounts[tn] = (typeCounts[tn] ?: 0) + 1
    }
    log("D", "myLibraryNode: typename counts = $typeCounts")

    val items = rawItems.mapNotNull { itemElem ->
      val wrapper = itemElem.jsonObject.obj("item") ?: return@mapNotNull null
      val typeName = wrapper.str("__typename") ?: ""
      when {
        typeName == "PlaylistResponseWrapper" || typeName.contains("Playlist", ignoreCase = true) ->
          parsePlaylistWrapper(wrapper)?.let {
            echo.music.iad1tya.spotify.models.SpotifyLibraryItem.Playlist(it)
          }
        typeName == "FolderResponseWrapper" || typeName.contains("Folder", ignoreCase = true) ->
          parseFolderWrapper(wrapper)?.let {
            echo.music.iad1tya.spotify.models.SpotifyLibraryItem.Folder(it)
          }
            ?: run {
              // Folder typename matched but parsing returned null —
              // likely a shape we don't know. Dump the keys so we
              // can update parseFolderWrapper.
              log(
                "W",
                "myLibraryNode: failed to parse folder wrapper, keys=${wrapper.keys}, dataKeys=${wrapper.obj("data")?.keys}",
              )
              null
            }
        else -> {
          log("D", "myLibraryNode: skipping unknown __typename='$typeName'")
          null
        }
      }
    }

    SpotifyPaging(
      items = items,
      total = totalCount,
      limit = pagingInfo?.int("limit") ?: limit,
      offset = pagingInfo?.int("offset") ?: offset,
    )
  }

  private fun parsePlaylistWrapper(wrapper: JsonObject): SpotifyPlaylist? {
    val data = wrapper.obj("data") ?: return null
    if (data.str("__typename") != "Playlist") return null
    val playlistUri = wrapper.str("_uri") ?: return null
    val playlistId = playlistUri.substringAfterLast(":")
    val ownerData = data.obj("ownerV2")?.obj("data")
    val ownerId = ownerData?.str("uri")?.substringAfterLast(":") ?: ownerData?.str("id") ?: ""
    return SpotifyPlaylist(
      id = playlistId,
      name = data.str("name") ?: "",
      description = data.str("description"),
      images = parseGqlPlaylistImages(data.obj("images")),
      owner =
        SpotifyPlaylistOwner(
          id = ownerId,
          displayName = ownerData?.str("name"),
          uri = ownerData?.str("uri"),
        ),
      tracks = SpotifyPlaylistTracksRef(total = parsePlaylistTrackCount(data)),
      uri = playlistUri,
    )
  }

  private fun parsePlaylistTrackCount(data: JsonObject): Int? =
    data.obj("content")?.int("totalCount")
      ?: data.obj("contents")?.int("totalCount")
      ?: data.obj("tracks")?.int("totalCount")
      ?: data.obj("tracksV2")?.int("totalCount")
      ?: data.int("totalCount")
      ?: data.int("trackCount")
      ?: data.int("numTracks")

  private fun parseFolderWrapper(
    wrapper: JsonObject,
  ): echo.music.iad1tya.spotify.models.SpotifyLibraryFolder? {
    val uri = wrapper.str("_uri") ?: return null
    // Spotify has shipped this object under several shapes over time; the name
    // and child count have lived in `data` and at the root of the wrapper.
    // Try both so we don't break on a future field reshuffle.
    val name = wrapper.obj("data")?.str("name") ?: wrapper.str("name") ?: return null
    val total =
      wrapper.obj("data")?.int("totalLength")
        ?: wrapper.obj("data")?.int("numberOfItems")
        ?: wrapper.int("totalLength")
        ?: 0
    return echo.music.iad1tya.spotify.models.SpotifyLibraryFolder(
      uri = uri,
      name = name,
      totalChildren = total,
    )
  }

  // ── Library Artists (GQL: libraryV3 with Artists filter) ───────────

  suspend fun myArtists(
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyArtist>> = runCatching {
    val vars = buildJsonObject {
      putJsonArray("filters") { add("Artists") }
      put("order", null as String?)
      put("textFilter", "")
      putJsonArray("features") {
        add("LIKED_SONGS")
        add("YOUR_EPISODES_V2")
        add("PRERELEASES")
        add("EVENTS")
      }
      put("limit", limit)
      put("offset", offset)
      put("flatten", false)
      putJsonArray("expandedFolders") {}
      put("folderUri", null as String?)
      put("includeFoldersWhenFlattening", true)
    }

    val response =
      graphqlPost(
        operationName = "libraryV3",
        variables = vars,
      )

    val libraryData =
      response.obj("data")?.obj("me")?.obj("libraryV3")
        ?: throw SpotifyException(500, "Invalid libraryV3 response")

    val totalCount = libraryData.int("totalCount") ?: 0
    val pagingInfo = libraryData.obj("pagingInfo")

    val artists =
      libraryData.arr("items")?.mapNotNull { itemElem ->
        val wrapper = itemElem.jsonObject.obj("item") ?: return@mapNotNull null
        val typeName = wrapper.str("__typename") ?: ""
        if (!typeName.contains("Artist", ignoreCase = true)) return@mapNotNull null
        val data = wrapper.obj("data") ?: return@mapNotNull null

        val artistUri = wrapper.str("_uri") ?: data.str("uri") ?: return@mapNotNull null
        val artistId = artistUri.substringAfterLast(":")

        val name = data.obj("profile")?.str("name") ?: data.str("name") ?: return@mapNotNull null

        val images =
          data.obj("visuals")?.obj("avatarImage")?.arr("sources")?.let { parseGqlImages(it) }
            ?: emptyList()

        SpotifyArtist(
          id = artistId,
          name = name,
          images = images,
          uri = artistUri,
        )
      } ?: emptyList()

    SpotifyPaging(
      items = artists,
      total = totalCount,
      limit = pagingInfo?.int("limit") ?: limit,
      offset = pagingInfo?.int("offset") ?: offset,
    )
  }

  // ── Playlist detail (GQL: fetchPlaylist) ────────────────────────────

  suspend fun playlist(playlistId: String): Result<SpotifyPlaylist> = runCatching {
    val vars = buildJsonObject {
      put("uri", "spotify:playlist:$playlistId")
      put("offset", 0)
      put("limit", 25)
      put("enableWatchFeedEntrypoint", true)
    }

    val response =
      graphqlPost(
        operationName = "fetchPlaylist",
        variables = vars,
      )

    val playlist =
      response.obj("data")?.obj("playlistV2")
        ?: throw SpotifyException(500, "Invalid fetchPlaylist response")

    val ownerData = playlist.obj("ownerV2")?.obj("data")
    val ownerUri = ownerData?.str("uri") ?: ""

    val images =
      playlist.obj("images")?.arr("items")?.firstOrNull()?.let {
        parseGqlImages(it.jsonObject.arr("sources"))
      } ?: emptyList()

    SpotifyPlaylist(
      id = playlistId,
      name = playlist.str("name") ?: "",
      description = playlist.str("description"),
      images = images,
      owner =
        SpotifyPlaylistOwner(
          id = ownerUri.substringAfterLast(":"),
          displayName = ownerData?.str("name"),
          uri = ownerUri.ifEmpty { null },
        ),
      tracks = SpotifyPlaylistTracksRef(total = parsePlaylistTrackCount(playlist)),
      collaborative = (playlist.obj("members")?.arr("items")?.size ?: 0) > 1,
    )
  }

  suspend fun playlistTracks(
    playlistId: String,
    limit: Int = 100,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyPlaylistTrack>> = runCatching {
    val vars = buildJsonObject {
      put("uri", "spotify:playlist:$playlistId")
      put("offset", offset)
      put("limit", limit)
      put("enableWatchFeedEntrypoint", false)
    }

    val response =
      graphqlPost(
        operationName = "fetchPlaylist",
        variables = vars,
      )

    val content =
      response.obj("data")?.obj("playlistV2")?.obj("content")
        ?: throw SpotifyException(500, "No content in fetchPlaylist response")

    val tracks =
      content.arr("items")?.mapNotNull { elem ->
        val itemWrapper = elem.jsonObject.obj("itemV2") ?: return@mapNotNull null
        val itemData = itemWrapper.obj("data") ?: return@mapNotNull null
        val wrapperUri = itemWrapper.str("_uri") ?: itemWrapper.str("uri")
        val uid = elem.jsonObject.str("uid") ?: itemWrapper.str("uid")
        SpotifyPlaylistTrack(
          track = parseGqlTrack(itemData, uriOverride = wrapperUri),
          uid = uid,
        )
      } ?: emptyList()

    SpotifyPaging(
      items = tracks,
      total = content.int("totalCount") ?: 0,
      limit = limit,
      offset = offset,
    )
  }

  // ── Playlist Mutations (GQL) ──────────────────────────────────────

  /**
   * Adds tracks to a Spotify playlist via GQL mutation.
   *
   * @param playlistId Playlist ID (without the `spotify:playlist:` prefix).
   * @param trackUris Full Spotify URIs, e.g. `["spotify:track:abc123"]`.
   */
  suspend fun addTracksToPlaylist(
    playlistId: String,
    trackUris: List<String>,
  ): Result<Unit> = runCatching {
    val vars = buildJsonObject {
      put("playlistUri", "spotify:playlist:$playlistId")
      putJsonArray("playlistItemUris") { trackUris.forEach { add(it) } }
      putJsonObject("newPosition") {
        put("moveType", "BOTTOM_OF_PLAYLIST")
        put("fromUid", JsonNull)
      }
    }
    log(
      "D",
      "addTracksToPlaylist: sending mutation for $playlistId with ${trackUris.size} tracks, vars=$vars",
    )
    kotlinx.coroutines.withTimeout(20_000L) {
      graphqlPost(
        operationName = "addToPlaylist",
        variables = vars,
      )
    }
    log("D", "addTracksToPlaylist: added ${trackUris.size} tracks to $playlistId")
  }

  /**
   * Removes tracks from a Spotify playlist via GQL mutation. Requires the playlist-scoped [uid] for
   * each item (returned by fetchPlaylist in each content item).
   */
  suspend fun removeTracksFromPlaylist(
    playlistId: String,
    items: List<PlaylistItemRef>,
  ): Result<Unit> = runCatching {
    val vars = buildJsonObject {
      put("playlistUri", "spotify:playlist:$playlistId")
      putJsonArray("uids") { items.forEach { item -> add(item.uid) } }
    }
    graphqlPost(
      operationName = "removeFromPlaylist",
      variables = vars,
    )
    log("D", "removeTracksFromPlaylist: removed ${items.size} items from $playlistId")
  }

  /**
   * Moves items within a Spotify playlist via GQL mutation. [uids] are playlist-scoped item
   * identifiers returned by fetchPlaylist. [beforeUid] is the uid of the item the moved items
   * should be placed before, or null to move to the end of the playlist.
   */
  suspend fun moveItemsInPlaylist(
    playlistId: String,
    uids: List<String>,
    beforeUid: String?,
  ): Result<Unit> = runCatching {
    val vars = buildJsonObject {
      put("playlistUri", "spotify:playlist:$playlistId")
      putJsonArray("uids") { uids.forEach { add(it) } }
      putJsonObject("newPosition") {
        if (beforeUid != null) {
          put("moveType", "BEFORE_UID")
          put("fromUid", beforeUid)
        } else {
          put("moveType", "BOTTOM_OF_PLAYLIST")
          put("fromUid", JsonNull)
        }
      }
    }
    graphqlPost(
      operationName = "moveItemsInPlaylist",
      variables = vars,
    )
    log("D", "moveItemsInPlaylist: moved ${uids.size} items (before=$beforeUid) in $playlistId")
  }

  /** Renames a playlist and/or updates its description via GQL mutation. */
  suspend fun editPlaylistAttributes(
    playlistId: String,
    newName: String? = null,
    newDescription: String? = null,
  ): Result<Unit> = runCatching {
    val vars = buildJsonObject {
      put("playlistUri", "spotify:playlist:$playlistId")
      if (newName != null) put("newName", newName)
      if (newDescription != null) put("newDescription", newDescription)
    }
    graphqlPost(
      operationName = "editPlaylistAttributes",
      variables = vars,
    )
    log("D", "editPlaylistAttributes: updated $playlistId (name=$newName)")
  }

  /** Reference to a specific item inside a playlist, needed for removal/reorder. */
  data class PlaylistItemRef(
    val uri: String,
    val uid: String,
  )

  // ── Liked Songs (GQL: fetchLibraryTracks) ───────────────────────────

  suspend fun likedSongs(
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifySavedTrack>> = runCatching {
    val vars = buildJsonObject {
      put("offset", offset)
      put("limit", limit)
    }

    val response =
      graphqlPost(
        operationName = "fetchLibraryTracks",
        variables = vars,
      )

    val tracksData =
      response.obj("data")?.obj("me")?.obj("library")?.obj("tracks")
        ?: throw SpotifyException(500, "Invalid fetchLibraryTracks response")

    val savedTracks =
      tracksData.arr("items")?.mapNotNull { elem ->
        val trackWrapper = elem.jsonObject.obj("track") ?: return@mapNotNull null
        val trackData = trackWrapper.obj("data") ?: return@mapNotNull null
        val wrapperUri = trackWrapper.str("_uri") ?: trackWrapper.str("uri")
        SpotifySavedTrack(track = parseGqlTrack(trackData, uriOverride = wrapperUri))
      } ?: emptyList()

    SpotifyPaging(
      items = savedTracks,
      total = tracksData.int("totalCount") ?: 0,
      limit = limit,
      offset = offset,
    )
  }

  // ── Library Mutations (GQL: addToLibrary / removeFromLibrary) ──────

  /**
   * Saves tracks/albums/playlists to the user's Spotify library (like).
   *
   * @param uris Full Spotify URIs, e.g. `["spotify:track:abc123"]`.
   */
  suspend fun addToLibrary(uris: List<String>): Result<Unit> = runCatching {
    val vars = buildJsonObject { putJsonArray("libraryItemUris") { uris.forEach { add(it) } } }
    graphqlPost(
      operationName = "addToLibrary",
      variables = vars,
    )
    log("D", "addToLibrary: added ${uris.size} items")
  }

  /**
   * Removes tracks/albums/playlists from the user's Spotify library (unlike).
   *
   * @param uris Full Spotify URIs, e.g. `["spotify:track:abc123"]`.
   */
  suspend fun removeFromLibrary(uris: List<String>): Result<Unit> = runCatching {
    val vars = buildJsonObject { putJsonArray("libraryItemUris") { uris.forEach { add(it) } } }
    graphqlPost(
      operationName = "removeFromLibrary",
      variables = vars,
    )
    log("D", "removeFromLibrary: removed ${uris.size} items")
  }

  /**
   * Saves (follows) a playlist into the user's Spotify library via the official REST endpoint.
   * Note: Spotify's GraphQL `addToLibrary` rejects `spotify:playlist:*` URIs.
   */
  suspend fun followPlaylist(playlistId: String): Result<Unit> = runCatching {
    val cleanId = playlistId.substringAfterLast(":").trim()
    require(cleanId.isNotEmpty()) { "playlistId must not be blank" }
    val token = accessToken ?: throw SpotifyException(401, "Not authenticated")
    val response =
      restClient.put("playlists/$cleanId/followers") {
        header("Authorization", "Bearer $token")
        setBody(
          TextContent(
            """{"public":false}""",
            ContentType.Application.Json,
          ),
        )
      }
    log("D", "REST PUT playlists/$cleanId/followers -> ${response.status.value}")
    if (response.status == HttpStatusCode.Unauthorized) {
      throw SpotifyException(401, "Token expired or invalid")
    }
    if (response.status == HttpStatusCode.TooManyRequests) {
      val retryAfter = response.headers["Retry-After"]?.toLongOrNull() ?: 2L
      throw SpotifyException(429, "Rate limited", retryAfterSec = retryAfter)
    }
    if (response.status.value !in 200..299) {
      val bodyText = response.bodyAsText()
      log("E", "REST PUT playlists/$cleanId/followers FAILED: ${response.status.value} — ${bodyText.take(200)}")
      throw SpotifyException(
        response.status.value,
        "Spotify API error ${response.status.value}: $bodyText",
      )
    }
  }

  /**
   * Removes (unfollows) a playlist from the user's Spotify library via the official REST endpoint.
   * Note: Spotify's GraphQL `removeFromLibrary` rejects `spotify:playlist:*` URIs.
   */
  suspend fun unfollowPlaylist(playlistId: String): Result<Unit> = runCatching {
    val cleanId = playlistId.substringAfterLast(":").trim()
    require(cleanId.isNotEmpty()) { "playlistId must not be blank" }
    val token = accessToken ?: throw SpotifyException(401, "Not authenticated")
    val response =
      restClient.delete("playlists/$cleanId/followers") {
        header("Authorization", "Bearer $token")
      }
    log("D", "REST DELETE playlists/$cleanId/followers -> ${response.status.value}")
    if (response.status == HttpStatusCode.Unauthorized) {
      throw SpotifyException(401, "Token expired or invalid")
    }
    if (response.status == HttpStatusCode.TooManyRequests) {
      val retryAfter = response.headers["Retry-After"]?.toLongOrNull() ?: 2L
      throw SpotifyException(429, "Rate limited", retryAfterSec = retryAfter)
    }
    if (response.status.value !in 200..299) {
      val bodyText = response.bodyAsText()
      log("E", "REST DELETE playlists/$cleanId/followers FAILED: ${response.status.value} — ${bodyText.take(200)}")
      throw SpotifyException(
        response.status.value,
        "Spotify API error ${response.status.value}: $bodyText",
      )
    }
  }

  // ── Saved Albums & Recently Played (safe REST with failFast) ────────

  suspend fun savedAlbums(
    limit: Int = 30,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifySavedAlbumWrapper>> = runCatching {
    authenticatedGet("me/albums", failFastOn429 = true) {
      parameter("limit", limit)
      parameter("offset", offset)
    }
  }

  suspend fun recentlyPlayed(
    limit: Int = 20,
  ): Result<SpotifyPaging<SpotifyPlayHistoryItem>> = runCatching {
    authenticatedGet("me/player/recently-played", failFastOn429 = true) {
      parameter("limit", limit)
    }
  }

  // ── Top Tracks (REST fallback — no GQL equivalent) ──────────────────

  suspend fun topTracks(
    timeRange: String = "medium_term",
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyTrack>> = runCatching {
    authenticatedGet("me/top/tracks", failFastOn429 = true) {
      parameter("time_range", timeRange)
      parameter("limit", limit)
      parameter("offset", offset)
    }
  }

  // ── Top Artists (REST fallback — no GQL equivalent) ─────────────────

  suspend fun topArtists(
    timeRange: String = "medium_term",
    limit: Int = 50,
    offset: Int = 0,
  ): Result<SpotifyPaging<SpotifyArtist>> = runCatching {
    authenticatedGet("me/top/artists", failFastOn429 = true) {
      parameter("time_range", timeRange)
      parameter("limit", limit)
      parameter("offset", offset)
    }
  }

  // ── Recommendations (REST fallback — no GQL equivalent) ─────────────

  suspend fun recommendations(
    seedTrackIds: List<String> = emptyList(),
    seedArtistIds: List<String> = emptyList(),
    seedGenres: List<String> = emptyList(),
    limit: Int = 50,
  ): Result<SpotifyRecommendations> = runCatching {
    if ("recommendations" in disabledOperations) {
      throw SpotifyException(410, "Operation recommendations disabled by remote config")
    }
    authenticatedGet("recommendations") {
      if (seedTrackIds.isNotEmpty()) parameter("seed_tracks", seedTrackIds.joinToString(","))
      if (seedArtistIds.isNotEmpty()) parameter("seed_artists", seedArtistIds.joinToString(","))
      if (seedGenres.isNotEmpty()) parameter("seed_genres", seedGenres.joinToString(","))
      parameter("limit", limit)
    }
  }

  // ── Search (GQL: searchDesktop) ─────────────────────────────────────

  suspend fun search(
    query: String,
    types: List<String> = listOf("track"),
    limit: Int = 20,
    offset: Int = 0,
  ): Result<SpotifySearchResult> = runCatching {
    val vars = buildJsonObject {
      put("searchTerm", query)
      put("offset", offset)
      put("limit", limit)
      put("numberOfTopResults", 5)
      put("includeAudiobooks", false)
      put("includeArtistHasConcertsField", false)
      put("includePreReleases", false)
      put("includeLocalConcertsField", false)
      put("includeAuthors", false)
    }

    val response =
      graphqlPost(
        operationName = "searchDesktop",
        variables = vars,
      )

    val searchData =
      response.obj("data")?.obj("searchV2")
        ?: throw SpotifyException(500, "Invalid searchDesktop response")

    val tracksSection = searchData.obj("tracksV2")
    val trackItems =
      tracksSection?.arr("items")?.mapNotNull { elem ->
        val itemWrapper = elem.jsonObject.obj("item") ?: return@mapNotNull null
        if (itemWrapper.str("__typename") != "TrackResponseWrapper") return@mapNotNull null
        val data = itemWrapper.obj("data") ?: return@mapNotNull null
        if (data.str("__typename") != "Track") return@mapNotNull null
        val wrapperUri = itemWrapper.str("_uri") ?: itemWrapper.str("uri")
        parseGqlTrack(data, uriOverride = wrapperUri)
      } ?: emptyList()

    val albumsSection = searchData.obj("albumsV2")
    val albumItems =
      albumsSection?.arr("items")?.mapNotNull { elem ->
        val wrapper = elem.jsonObject
        if (wrapper.str("__typename") != "AlbumResponseWrapper") return@mapNotNull null
        val data = wrapper.obj("data") ?: return@mapNotNull null
        if (data.str("__typename") != "Album") return@mapNotNull null
        parseGqlSearchAlbum(data)
      } ?: emptyList()

    val artistsSection = searchData.obj("artists")
    val artistItems =
      artistsSection?.arr("items")?.mapNotNull { elem ->
        val wrapper = elem.jsonObject
        if (wrapper.str("__typename") != "ArtistResponseWrapper") return@mapNotNull null
        val data = wrapper.obj("data") ?: return@mapNotNull null
        if (data.str("__typename") != "Artist") return@mapNotNull null
        parseGqlSearchArtist(data)
      } ?: emptyList()

    val playlistsSection = searchData.obj("playlists")
    val playlistItems =
      playlistsSection?.arr("items")?.mapNotNull { elem ->
        val wrapper = elem.jsonObject
        if (wrapper.str("__typename") != "PlaylistResponseWrapper") return@mapNotNull null
        val data = wrapper.obj("data") ?: return@mapNotNull null
        if (data.str("__typename") != "Playlist") return@mapNotNull null
        parseGqlSearchPlaylist(data)
      } ?: emptyList()

    SpotifySearchResult(
      tracks =
        SpotifyPaging(
          items = trackItems,
          total = tracksSection?.int("totalCount") ?: 0,
          limit = limit,
          offset = offset,
        ),
      albums =
        if (albumItems.isNotEmpty()) {
          SpotifyPaging(
            items = albumItems,
            total = albumsSection?.int("totalCount") ?: 0,
            limit = limit,
            offset = offset,
          )
        } else {
          null
        },
      artists =
        if (artistItems.isNotEmpty()) {
          SpotifyPaging(
            items = artistItems,
            total = artistsSection?.int("totalCount") ?: 0,
            limit = limit,
            offset = offset,
          )
        } else {
          null
        },
      playlists =
        if (playlistItems.isNotEmpty()) {
          SpotifyPaging(
            items = playlistItems,
            total = playlistsSection?.int("totalCount") ?: 0,
            limit = limit,
            offset = offset,
          )
        } else {
          null
        },
    )
  }

  private fun parseGqlSearchAlbum(data: JsonObject): SpotifyAlbum {
    val uri = data.str("uri") ?: ""
    return SpotifyAlbum(
      id = uri.substringAfterLast(":"),
      name = data.str("name") ?: "",
      albumType = data.str("type")?.lowercase(),
      artists =
        data.obj("artists")?.arr("items")?.mapNotNull { parseGqlSimpleArtist(it.jsonObject) }
          ?: emptyList(),
      images = parseGqlImages(data.obj("coverArt")?.arr("sources")),
      releaseDate = data.obj("date")?.int("year")?.toString(),
      uri = uri.ifEmpty { null },
    )
  }

  private fun parseGqlSearchArtist(data: JsonObject): SpotifyArtist {
    val uri = data.str("uri") ?: ""
    return SpotifyArtist(
      id = uri.substringAfterLast(":"),
      name = data.obj("profile")?.str("name") ?: "",
      images = parseGqlImages(data.obj("visuals")?.obj("avatarImage")?.arr("sources")),
      uri = uri.ifEmpty { null },
    )
  }

  private fun parseGqlSearchPlaylist(data: JsonObject): SpotifyPlaylist {
    val uri = data.str("uri") ?: ""
    val ownerData = data.obj("ownerV2")?.obj("data")
    val ownerUri = ownerData?.str("uri") ?: ""

    return SpotifyPlaylist(
      id = uri.substringAfterLast(":"),
      name = data.str("name") ?: "",
      description = data.str("description"),
      images = parseGqlPlaylistImages(data.obj("images")),
      owner =
        SpotifyPlaylistOwner(
          id = ownerUri.substringAfterLast(":"),
          displayName = ownerData?.str("name"),
          uri = ownerUri.ifEmpty { null },
        ),
      uri = uri.ifEmpty { null },
    )
  }

  // ── Browse: New Releases (GQL: queryWhatsNewFeed) ───────────────────

  suspend fun newReleases(
    limit: Int = 20,
    offset: Int = 0,
    includeSingles: Boolean = true,
  ): Result<NewReleasesResponse> = runCatching {
    val vars = buildJsonObject {
      put("offset", offset)
      put("limit", limit)
      put("onlyUnPlayedItems", false)
      putJsonArray("includedContentTypes") {
        // Spotify's WhatsNewFeedContentType! enum rejects "SINGLE" (returns HTTP 400);
        // "ALBUM" already includes album & single releases in the live feed.
        add("ALBUM")
      }
    }

    val response =
      graphqlPost(
        operationName = "queryWhatsNewFeed",
        variables = vars,
      )

    val feedData =
      response.obj("data")?.obj("whatsNewFeedItems")
        ?: throw SpotifyException(500, "Invalid queryWhatsNewFeed response")

    val pagingInfo = feedData.obj("pagingInfo")

    val albums =
      feedData.arr("items")?.mapNotNull { elem ->
        val content = elem.jsonObject.obj("content") ?: return@mapNotNull null
        if (content.str("__typename") != "AlbumResponseWrapper") return@mapNotNull null
        val data = content.obj("data") ?: return@mapNotNull null
        if (data.str("__typename") != "Album") return@mapNotNull null

        val uri = data.str("uri") ?: return@mapNotNull null
        SpotifyAlbum(
          id = uri.substringAfterLast(":"),
          name = data.str("name") ?: "",
          albumType = data.str("albumType")?.lowercase(),
          artists =
            data.obj("artists")?.arr("items")?.mapNotNull { parseGqlSimpleArtist(it.jsonObject) }
              ?: emptyList(),
          images = parseGqlImages(data.obj("coverArt")?.arr("sources")),
          releaseDate = data.obj("date")?.str("isoString"),
          uri = uri,
        )
      } ?: emptyList()

    NewReleasesResponse(
      albums =
        SpotifyPaging(
          items = albums,
          total = feedData.int("totalCount") ?: 0,
          limit = pagingInfo?.int("limit") ?: limit,
          offset = pagingInfo?.int("offset") ?: offset,
        ),
    )
  }

  // ── Home feed (GQL: home) ──────────────────────────────────────────
  //
  // Returns the fully personalized Spotify home: Daily Mix, Discover Weekly,
  // Release Radar, "Jump back in", "More like <artist>", daylist, etc.
  // Shape matches open.spotify.com landing page, one request for ~21 sections.

  private val homeMutex = Mutex()
  private var inFlightHomeKey: String? = null
  private var inFlightHomeDeferred:
    kotlinx.coroutines.CompletableDeferred<Result<echo.music.iad1tya.spotify.models.SpotifyHomeFeed>>? =
    null
  @Volatile private var lastHomeMemoKey: String? = null
  @Volatile private var lastHomeMemoAtMs: Long = 0L
  @Volatile private var lastHomeMemoValue: echo.music.iad1tya.spotify.models.SpotifyHomeFeed? = null
  private const val HOME_MEMO_TTL_MS = 5_000L

  private val SKIPPED_HOME_WRAPPERS =
    setOf(
      "PodcastOrAudiobookResponseWrapper",
      "EpisodeOrChapterResponseWrapper",
      "ShowResponseWrapper",
      "AudiobookResponseWrapper",
      "NotFound",
    )

  private val PROMO_SKIP_KEYWORDS =
    listOf("spotify:upsell:", "spotify:ad:", "spotify:promo:", "get premium", "try premium")

  suspend fun home(
    sectionItemsLimit: Int = 50,
    timeZone: String = java.util.TimeZone.getDefault().id,
    facet: String = "music-chip",
    allowFallbackToAll: Boolean = true,
  ): Result<echo.music.iad1tya.spotify.models.SpotifyHomeFeed> {
    val memoKey = "$timeZone:$sectionItemsLimit:$facet"
    var existingInFlight:
      kotlinx.coroutines.CompletableDeferred<Result<echo.music.iad1tya.spotify.models.SpotifyHomeFeed>>? =
      null
    var ownerDeferred:
      kotlinx.coroutines.CompletableDeferred<Result<echo.music.iad1tya.spotify.models.SpotifyHomeFeed>>? =
      null

    homeMutex.withLock {
      val now = System.currentTimeMillis()
      val memo = lastHomeMemoValue
      if (memo != null && memoKey == lastHomeMemoKey && now - lastHomeMemoAtMs < HOME_MEMO_TTL_MS) {
        log("D", "spotifyHome: returning single-flight memo (${memo.sections.size} sections, facet=$facet)")
        return Result.success(memo)
      }
      val active = inFlightHomeDeferred
      if (active != null && inFlightHomeKey == memoKey && active.isActive) {
        existingInFlight = active
      } else {
        val created =
          kotlinx.coroutines.CompletableDeferred<Result<echo.music.iad1tya.spotify.models.SpotifyHomeFeed>>()
        inFlightHomeKey = memoKey
        inFlightHomeDeferred = created
        ownerDeferred = created
      }
    }

    if (existingInFlight != null) {
      return existingInFlight!!.await()
    }

    val deferred = ownerDeferred!!
    try {
      // Release homeMutex during HTTP calls and retries so other keys/memo checks never stall.
      val primary = fetchHomeInternal(sectionItemsLimit, timeZone, facet)
      val feed = primary.getOrNull()
      val shouldFallback =
        allowFallbackToAll &&
          facet.isNotBlank() &&
          (feed == null || feed.sections.count { it.typename != "HomeShortsSectionData" } < 4)

      val finalResult =
        if (shouldFallback) {
          log(
            "W",
            "spotifyHome: facet='$facet' returned ${feed?.sections?.size ?: "error"} — falling back to facet=''",
          )
          fetchHomeInternal(sectionItemsLimit, timeZone, "")
        } else {
          primary
        }

      homeMutex.withLock {
        finalResult.getOrNull()?.let { ok ->
          lastHomeMemoKey = memoKey
          lastHomeMemoAtMs = System.currentTimeMillis()
          lastHomeMemoValue = ok
        }
        if (inFlightHomeDeferred === deferred) {
          inFlightHomeDeferred = null
          inFlightHomeKey = null
        }
      }
      deferred.complete(finalResult)
      return finalResult
    } catch (t: Throwable) {
      kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
        homeMutex.withLock {
          if (inFlightHomeDeferred === deferred) {
            inFlightHomeDeferred = null
            inFlightHomeKey = null
          }
        }
      }
      if (t is kotlinx.coroutines.CancellationException) {
        deferred.cancel(t)
      } else {
        deferred.completeExceptionally(t)
      }
      throw t
    }
  }

  private suspend fun fetchHomeInternal(
    sectionItemsLimit: Int,
    timeZone: String,
    facet: String,
  ): Result<echo.music.iad1tya.spotify.models.SpotifyHomeFeed> = runCatching {
    log("D", "spotifyHome: GQL home() request — timeZone=$timeZone limit=$sectionItemsLimit facet=$facet")
    val vars = buildJsonObject {
      put("homeEndUserIntegration", "INTEGRATION_WEB_PLAYER")
      put("timeZone", timeZone)
      put("sp_t", "")
      put("facet", facet)
      put("sectionItemsLimit", sectionItemsLimit)
      put("includeEpisodeContentRatingsV2", false)
    }

    val response =
      graphqlPost(
        operationName = "home",
        variables = vars,
      )

    val homeData =
      response.obj("data")?.obj("home")
        ?: run {
          log(
            "E",
            "spotifyHome: GQL response has no data.home — keys=${response.obj("data")?.keys}",
          )
          throw SpotifyException(500, "Invalid home response")
        }

    val greeting = homeData.obj("greeting")?.str("transformedLabel")
    log("D", "spotifyHome: GQL home() OK greeting='$greeting' facet='$facet'")

    val sectionElements =
      homeData.obj("sectionContainer")?.obj("sections")?.arr("items")
        ?: run {
          log("W", "spotifyHome: no sectionContainer.sections.items in response")
          return@runCatching echo.music.iad1tya.spotify.models.SpotifyHomeFeed(
            greeting = greeting,
            sections = emptyList(),
          )
        }

    log("D", "spotifyHome: parsing ${sectionElements.size} raw sections (facet='$facet')")
    val sections =
      sectionElements.mapIndexedNotNull { idx, elem ->
        val obj = elem.jsonObject
        val parsed = parseHomeSection(obj)
        if (echo.music.iad1tya.BuildConfig.DEBUG) {
          val secData = obj.obj("data")
          val secTypename = secData?.str("__typename").orEmpty()
          val secTitleObj = secData?.obj("title")
          val secTitle =
            (secTitleObj?.str("transformedLabel")
              ?: secTitleObj?.str("translatedBaseText")
              ?: secTitleObj?.str("text"))
              .orEmpty()
          val rawItems = obj.obj("sectionItems")?.arr("items")
          val wrapperCounts = mutableMapOf<String, Int>()
          rawItems?.forEach { itemElem ->
            val w = itemElem.jsonObject.obj("content")?.str("__typename") ?: "null"
            wrapperCounts[w] = (wrapperCounts[w] ?: 0) + 1
          }
          val genericCount =
            parsed?.items?.count { it is echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Generic } ?: 0
          val droppedCount = (rawItems?.size ?: 0) - (parsed?.items?.size ?: 0)
          log(
            "D",
            "spotifyHome[$idx]: title='$secTitle' type=$secTypename total=${parsed?.totalCount ?: 0} parsed=${parsed?.items?.size ?: 0} generic=$genericCount dropped=$droppedCount wrappers=$wrapperCounts",
          )
        }
        parsed
      }
    log("D", "spotifyHome: parsed ${sections.size}/${sectionElements.size} sections successfully")

    echo.music.iad1tya.spotify.models.SpotifyHomeFeed(
      greeting = greeting,
      sections = sections,
    )
  }

  private fun parseHomeSection(
    sectionObj: JsonObject,
  ): echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection? {
    val sectionData = sectionObj.obj("data") ?: return null
    val typename = sectionData.str("__typename") ?: return null
    val titleObj = sectionData.obj("title")
    val title =
      titleObj?.str("transformedLabel")
        ?: titleObj?.str("translatedBaseText")
        ?: titleObj?.str("text")

    val sectionItems = sectionObj.obj("sectionItems")
    val totalCount = sectionItems?.int("totalCount") ?: 0
    val itemElements = sectionItems?.arr("items") ?: return null

    val items = itemElements.mapNotNull { itemElem -> parseHomeItem(itemElem.jsonObject) }

    if (items.isEmpty()) return null

    // Optional official header entity (e.g. Artist profile for "For fans of <Artist>" or
    // "New release from <Artist>"). Handles both wrapped (`headerEntity.data`) and direct shapes.
    val rawHeaderEntity = sectionData.obj("headerEntity")
    val headerData = rawHeaderEntity?.obj("data") ?: rawHeaderEntity
    val headerEntityUri = headerData?.str("uri")?.takeIf { it.isNotBlank() }
    val headerEntityName =
      (headerData?.obj("profile")?.str("name") ?: headerData?.str("name"))
        ?.trim()
        ?.takeIf { it.isNotBlank() }
    val headerEntityImageUrl =
      headerData
        ?.obj("visuals")
        ?.obj("avatarImage")
        ?.arr("sources")
        ?.firstOrNull()
        ?.jsonObject
        ?.str("url")
        ?: headerData
          ?.obj("images")
          ?.arr("items")
          ?.firstOrNull()
          ?.jsonObject
          ?.arr("sources")
          ?.firstOrNull()
          ?.jsonObject
          ?.str("url")
        ?: headerData
          ?.obj("coverArt")
          ?.arr("sources")
          ?.firstOrNull()
          ?.jsonObject
          ?.str("url")

    return echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection(
      sectionUri = sectionObj.str("uri") ?: "",
      title = title,
      typename = typename,
      totalCount = totalCount,
      items = items,
      headerEntityName = headerEntityName,
      headerEntityUri = headerEntityUri,
      headerEntityImageUrl = headerEntityImageUrl,
    )
  }

  private fun parseHomeItem(
    itemObj: JsonObject,
  ): echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem? {
    val content = itemObj.obj("content") ?: return null
    val wrapper = content.str("__typename") ?: return null
    if (wrapper in SKIPPED_HOME_WRAPPERS) return null
    val data = content.obj("data") ?: return null

    return when (wrapper) {
      "PlaylistResponseWrapper" -> parseHomePlaylist(data)
      "AlbumResponseWrapper" -> parseHomeAlbum(data)
      "ArtistResponseWrapper" -> parseHomeArtist(data)
      "TrackResponseWrapper" -> parseHomeTrack(data)
      else -> parseGenericHomeItem(wrapper = wrapper, itemObj = itemObj, data = data)
    }
  }

  private fun parseHomeTrack(
    data: JsonObject,
  ): echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Track? {
    val uri = data.str("uri") ?: return null
    val name = data.str("name")?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val artists =
      data.obj("artists")?.arr("items")?.mapNotNull { parseGqlSimpleArtist(it.jsonObject) }
        ?: emptyList()
    val albumObj = data.obj("albumOfTrack") ?: data.obj("album")
    val coverSource = albumObj?.obj("coverArt")?.arr("sources")?.firstOrNull()?.jsonObject
    val colorHex =
      albumObj?.obj("coverArt")?.obj("extractedColors")?.obj("colorDark")?.str("hex")
    return echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Track(
      uri = uri,
      id = uri.substringAfterLast(":"),
      name = name,
      artists = artists,
      albumName = albumObj?.str("name"),
      imageUrl = coverSource?.str("url"),
      extractedColorHex = colorHex,
    )
  }

  /**
   * Future-proof universal parser for ANY unknown displayable Spotify GQL home item wrapper.
   * Skips upsells/ads/empty placeholders cleanly; extracts uri, title, subtitle, art, and accent hex.
   */
  internal fun parseGenericHomeItem(
    wrapper: String,
    itemObj: JsonObject,
    data: JsonObject,
  ): echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Generic? {
    val uri = (data.str("uri") ?: itemObj.str("uri")).orEmpty().trim()
    val cardRep = data.obj("cardRepresentation") ?: data
    val rawName =
      cardRep.obj("title")?.str("transformedLabel")
        ?: cardRep.obj("title")?.str("translatedBaseText")
        ?: cardRep.obj("title")?.str("text")
        ?: data.obj("title")?.str("transformedLabel")
        ?: data.obj("title")?.str("text")
        ?: data.str("name")
    val name = echo.music.iad1tya.utils.HtmlEntityDecoder.decode(rawName).takeIf { it.isNotBlank() }
      ?: return null

    // Skip ads / Premium upsells / non-music podcast URIs
    val uriLower = uri.lowercase()
    val nameLower = name.lowercase()
    if (
      uriLower.startsWith("spotify:show:") ||
      uriLower.startsWith("spotify:episode:") ||
      uriLower.startsWith("spotify:audiobook:") ||
      PROMO_SKIP_KEYWORDS.any { uriLower.contains(it) || nameLower.contains(it) }
    ) {
      return null
    }

    val rawSubtitle =
      data.str("description")
        ?: data.str("subtitle")
        ?: cardRep.obj("subtitle")?.str("transformedLabel")
        ?: cardRep.obj("subtitle")?.str("text")
        ?: data.obj("ownerV2")?.obj("data")?.str("name")
    val subtitle =
      echo.music.iad1tya.utils.HtmlEntityDecoder.decode(rawSubtitle).takeIf { it.isNotBlank() }

    val imageUrl =
      data.obj("images")?.arr("items")?.firstOrNull()?.jsonObject?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
        ?: data.obj("coverArt")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
        ?: cardRep.obj("artwork")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
        ?: data.obj("visuals")?.obj("avatarImage")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
    if (uri.isBlank() && imageUrl.isNullOrBlank()) return null

    val colorHex =
      data.obj("images")?.arr("items")?.firstOrNull()?.jsonObject?.obj("extractedColors")?.obj("colorDark")?.str("hex")
        ?: data.obj("coverArt")?.obj("extractedColors")?.obj("colorDark")?.str("hex")
        ?: cardRep.obj("backgroundColor")?.str("hex")
        ?: data.obj("backgroundColor")?.str("hex")

    val safeId =
      uri.substringAfterLast(":").takeIf { it.isNotBlank() }
        ?: "${wrapper}_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(32)}"

    return echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Generic(
      uri = uri,
      id = safeId,
      name = name,
      subtitle = subtitle,
      imageUrl = imageUrl,
      extractedColorHex = colorHex,
      wrapperType = wrapper,
      actionUri = data.str("uri") ?: itemObj.str("uri"),
    )
  }

  private fun parseHomePlaylist(
    data: JsonObject,
  ): echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Playlist? {
    val uri = data.str("uri") ?: return null
    val imageItem = data.obj("images")?.arr("items")?.firstOrNull()?.jsonObject
    val imageUrl = imageItem?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
    val colorHex = imageItem?.obj("extractedColors")?.obj("colorDark")?.str("hex")
    val madeFor =
      data
        .arr("attributes")
        ?.firstOrNull { it.jsonObject.str("key") == "madeFor.username" }
        ?.jsonObject
        ?.str("value")

    return echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Playlist(
      uri = uri,
      id = uri.substringAfterLast(":"),
      name = data.str("name") ?: "",
      description = data.str("description"),
      format = data.str("format"),
      totalCount = data.obj("content")?.int("totalCount") ?: 0,
      imageUrl = imageUrl,
      extractedColorHex = colorHex,
      ownerName = data.obj("ownerV2")?.obj("data")?.str("name"),
      madeForUsername = madeFor,
    )
  }

  private fun parseHomeAlbum(
    data: JsonObject,
  ): echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Album? {
    val uri = data.str("uri") ?: return null
    val artists =
      data.obj("artists")?.arr("items")?.mapNotNull { parseGqlSimpleArtist(it.jsonObject) }
        ?: emptyList()
    val imageUrl = data.obj("coverArt")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")

    return echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Album(
      uri = uri,
      id = uri.substringAfterLast(":"),
      name = data.str("name") ?: "",
      albumType = data.str("type")?.lowercase(),
      artists = artists,
      imageUrl = imageUrl,
    )
  }

  private fun parseHomeArtist(
    data: JsonObject,
  ): echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Artist? {
    val uri = data.str("uri") ?: return null
    val profile = data.obj("profile")
    val imageUrl =
      data.obj("visuals")?.obj("avatarImage")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
    return echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem.Artist(
      uri = uri,
      id = uri.substringAfterLast(":"),
      name = profile?.str("name") ?: "",
      imageUrl = imageUrl,
    )
  }

  // ── Browse Hub (GQL: browseAll / browsePage) ────────────────────────

  suspend fun browseAll(
    timeZone: String = java.util.TimeZone.getDefault().id,
  ): Result<echo.music.iad1tya.spotify.models.SpotifyBrowseHub> = runCatching {
    val vars = buildJsonObject {
      put("timeZone", timeZone)
      putJsonObject("pagePagination") {
        put("offset", 0)
        put("limit", 10)
      }
      putJsonObject("sectionPagination") {
        put("offset", 0)
        put("limit", 10)
      }
    }
    val response =
      graphqlPost(
        operationName = "browseAll",
        variables = vars,
      )
    val browseRoot =
      response.obj("data")?.obj("browseStart")
        ?: response.obj("data")?.obj("browse")
        ?: throw SpotifyException(500, "Invalid browseAll response")
    val sectionItems =
      browseRoot.obj("sections")?.arr("items")
        ?: browseRoot.obj("sectionContainer")?.obj("sections")?.arr("items")
        ?: return@runCatching echo.music.iad1tya.spotify.models.SpotifyBrowseHub(emptyList())

    val sections =
      sectionItems.mapNotNull { elem ->
        val secObj = elem.jsonObject
        val secData = secObj.obj("data") ?: return@mapNotNull null
        val titleObj = secData.obj("title")
        val title =
          (titleObj?.str("transformedLabel")
            ?: titleObj?.str("translatedBaseText")
            ?: titleObj?.str("text"))
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: return@mapNotNull null
        val rawCards = secObj.obj("sectionItems")?.arr("items") ?: return@mapNotNull null
        val cards =
          rawCards.mapNotNull { cardElem ->
            val wrapper = cardElem.jsonObject
            val content = wrapper.obj("content") ?: return@mapNotNull null
            val data = content.obj("data") ?: return@mapNotNull null
            val cardRep = data.obj("cardRepresentation") ?: data
            val cardTitleObj = cardRep.obj("title")
            val cardTitle =
              (cardTitleObj?.str("transformedLabel")
                ?: cardTitleObj?.str("translatedBaseText")
                ?: cardTitleObj?.str("text")
                ?: data.str("name"))
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            val uri = wrapper.str("uri") ?: data.str("uri") ?: ""
            val bgHex =
              cardRep.obj("backgroundColor")?.str("hex")
                ?: data.obj("backgroundColor")?.str("hex")
                ?: cardRep.obj("artwork")?.arr("sources")?.firstOrNull()?.jsonObject?.str("hex")
            val imgUrl =
              cardRep.obj("artwork")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
                ?: data.obj("images")?.arr("items")?.firstOrNull()?.jsonObject
                  ?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
            val pageId =
              uri.substringAfterLast(":").takeIf { it.isNotBlank() }
                ?: cardTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_")
            echo.music.iad1tya.spotify.models.SpotifyBrowseCard(
              uri = uri,
              pageId = pageId,
              title = cardTitle,
              backgroundColorHex = bgHex,
              imageUrl = imgUrl,
              fallbackQuery = cardTitle,
            )
          }
        if (cards.isEmpty()) return@mapNotNull null
        val lower = title.lowercase()
        val kind =
          when {
            lower.contains("more for you") ->
              echo.music.iad1tya.spotify.models.BrowseSectionKind.MORE_FOR_YOU
            lower.contains("genre") ->
              echo.music.iad1tya.spotify.models.BrowseSectionKind.GENRES
            lower.contains("podcast") ->
              echo.music.iad1tya.spotify.models.BrowseSectionKind.PODCASTS
            lower.contains("explore") || lower.contains("discover") || lower.contains("browse all") ->
              echo.music.iad1tya.spotify.models.BrowseSectionKind.EXPLORE
            else -> echo.music.iad1tya.spotify.models.BrowseSectionKind.OTHER
          }
        val secId =
          secObj.str("uri")?.substringAfterLast(":")?.takeIf { it.isNotBlank() }
            ?: title.lowercase().replace(Regex("[^a-z0-9]+"), "_")
        echo.music.iad1tya.spotify.models.SpotifyBrowseSection(
          id = secId,
          title = title,
          kind = kind,
          items = cards.distinctBy { it.pageId },
        )
      }
    echo.music.iad1tya.spotify.models.SpotifyBrowseHub(
      sections = sections,
      source = "spotify_browse_all",
    )
  }

  suspend fun browsePage(
    pageUri: String,
    sectionItemsLimit: Int = 24,
    timeZone: String = java.util.TimeZone.getDefault().id,
  ): Result<echo.music.iad1tya.spotify.models.SpotifyCategoryPage> = runCatching {
    val vars = buildJsonObject {
      put("uri", pageUri)
      put("timeZone", timeZone)
      put("sectionItemsLimit", sectionItemsLimit)
    }
    val response =
      graphqlPost(
        operationName = "browsePage",
        variables = vars,
      )
    val pageData =
      response.obj("data")?.obj("browse")
        ?: response.obj("data")?.obj("page")
        ?: throw SpotifyException(500, "Invalid browsePage response")
    val headerTitle =
      pageData.obj("header")?.obj("title")?.str("transformedLabel")
        ?: pageData.obj("title")?.str("transformedLabel")
        ?: ""
    val headerObj = pageData.obj("header")
    val headerImageUrl =
      headerObj?.obj("backgroundImage")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
        ?: headerObj?.obj("image")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
        ?: headerObj?.obj("coverArt")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
    val headerColorHex =
      headerObj?.obj("extractedColors")?.obj("colorRaw")?.str("hex")
        ?: headerObj?.obj("extractedColors")?.obj("colorDark")?.str("hex")
        ?: headerObj?.obj("backgroundColor")?.str("hex")
        ?: pageData.obj("backgroundColor")?.str("hex")
    val subChips = parseBrowseSubChips(pageData)
    val sectionElements =
      pageData.obj("sections")?.arr("items")
        ?: pageData.obj("sectionContainer")?.obj("sections")?.arr("items")
        ?: return@runCatching echo.music.iad1tya.spotify.models.SpotifyCategoryPage(
          title = headerTitle,
          sections = emptyList(),
          subChips = subChips,
          source = "spotify_browse_page",
          headerImageUrl = headerImageUrl,
          headerColorHex = headerColorHex,
        )
    val sections = sectionElements.mapNotNull { elem -> parseHomeSection(elem.jsonObject) }
    echo.music.iad1tya.spotify.models.SpotifyCategoryPage(
      title = headerTitle,
      sections = sections,
      subChips = subChips,
      source = "spotify_browse_page",
      headerImageUrl = headerImageUrl,
      headerColorHex = headerColorHex,
    )
  }

  private fun parseBrowseSubChips(
    pageData: JsonObject,
  ): List<echo.music.iad1tya.spotify.models.SpotifySubFilterChip> {
    val rawArrays =
      listOfNotNull(
        pageData.obj("header")?.arr("chips"),
        pageData.obj("header")?.arr("subfeedChips"),
        pageData.obj("sectionContainer")?.arr("chips"),
        pageData.arr("chips"),
        pageData.arr("filterChips"),
      )
    val out = mutableListOf<echo.music.iad1tya.spotify.models.SpotifySubFilterChip>()
    val seen = HashSet<String>()
    for (arr in rawArrays) {
      for (elem in arr) {
        val obj = elem as? JsonObject ?: continue
        val label =
          obj.obj("label")?.str("transformedLabel")
            ?: obj.obj("title")?.str("transformedLabel")
            ?: obj.str("label")
            ?: obj.str("title")
            ?: obj.str("name")
            ?: continue
        val trimmed = label.trim()
        if (trimmed.isEmpty() || !seen.add(trimmed.lowercase())) continue
        val chipUri = obj.str("uri") ?: obj.str("facetUri")
        val id = (chipUri ?: trimmed.lowercase().replace(Regex("[^a-z0-9]+"), "_")).trim('_')
        out +=
          echo.music.iad1tya.spotify.models.SpotifySubFilterChip(
            id = id.ifBlank { trimmed.lowercase() },
            title = trimmed,
            uri = chipUri,
            query = trimmed,
          )
      }
    }
    return out
  }

  // ── Albums (GQL: getAlbum) ──────────────────────────────────────────

  suspend fun album(albumId: String): Result<SpotifyAlbum> = runCatching {
    val vars = buildJsonObject {
      put("uri", "spotify:album:$albumId")
      put("locale", "")
      put("offset", 0)
      put("limit", 50)
    }

    val response =
      graphqlPost(
        operationName = "getAlbum",
        variables = vars,
      )

    val albumData =
      response.obj("data")?.obj("albumUnion")
        ?: throw SpotifyException(500, "Invalid getAlbum response")

    val artists =
      albumData.obj("artists")?.arr("items")?.mapNotNull { parseGqlSimpleArtist(it.jsonObject) }
        ?: emptyList()

    val albumImages = parseGqlImages(albumData.obj("coverArt")?.arr("sources"))

    val albumSimple =
      SpotifySimpleAlbum(
        id = albumId,
        name = albumData.str("name") ?: "",
        images = albumImages,
        releaseDate = albumData.obj("date")?.str("isoString"),
        albumType = albumData.str("type")?.lowercase(),
        artists = artists,
        uri = "spotify:album:$albumId",
      )

    val tracksData = albumData.obj("tracksV2")
    val trackItems =
      tracksData?.arr("items")?.mapNotNull { elem ->
        val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
        parseGqlTrack(trackObj, albumOverride = albumSimple)
      } ?: emptyList()

    SpotifyAlbum(
      id = albumId,
      name = albumData.str("name") ?: "",
      albumType = albumData.str("type")?.lowercase(),
      artists = artists,
      images = albumImages,
      releaseDate = albumData.obj("date")?.str("isoString"),
      totalTracks = tracksData?.int("totalCount") ?: 0,
      tracks = SpotifyPaging(items = trackItems, total = tracksData?.int("totalCount") ?: 0),
      uri = "spotify:album:$albumId",
    )
  }

  // ── Artists (GQL: queryArtistOverview) ───────────────────────────────

  suspend fun artist(artistId: String): Result<SpotifyArtist> = runCatching {
    val vars = buildJsonObject {
      put("uri", "spotify:artist:$artistId")
      put("locale", "")
    }

    val response =
      graphqlPost(
        operationName = "queryArtistOverview",
        variables = vars,
      )

    val artistData =
      response.obj("data")?.obj("artistUnion")
        ?: throw SpotifyException(500, "Invalid queryArtistOverview response")

    SpotifyArtist(
      id = artistId,
      name = artistData.obj("profile")?.str("name") ?: "",
      images = parseGqlImages(artistData.obj("visuals")?.obj("avatarImage")?.arr("sources")),
      uri = "spotify:artist:$artistId",
    )
  }

  suspend fun artistTopTracks(
    artistId: String,
    market: String = "US",
  ): Result<ArtistTopTracksResponse> = runCatching {
    val vars = buildJsonObject {
      put("uri", "spotify:artist:$artistId")
      put("locale", "")
    }

    val response =
      graphqlPost(
        operationName = "queryArtistOverview",
        variables = vars,
      )

    val artistData =
      response.obj("data")?.obj("artistUnion")
        ?: throw SpotifyException(500, "Invalid queryArtistOverview response")

    val topTracksItems =
      artistData.obj("discography")?.obj("topTracks")?.arr("items") ?: JsonArray(emptyList())

    val tracks = topTracksItems.mapNotNull { elem ->
      val trackObj = elem.jsonObject.obj("track") ?: return@mapNotNull null
      parseGqlTrack(trackObj)
    }

    ArtistTopTracksResponse(tracks = tracks)
  }

  /**
   * Extracts related artists from the GQL queryArtistOverview endpoint. This avoids the
   * rate-limited REST /related-artists endpoint entirely.
   */
  suspend fun artistRelatedArtists(artistId: String): Result<List<SpotifyArtist>> = runCatching {
    val vars = buildJsonObject {
      put("uri", "spotify:artist:$artistId")
      put("locale", "")
    }

    val response =
      graphqlPost(
        operationName = "queryArtistOverview",
        variables = vars,
      )

    val artistData =
      response.obj("data")?.obj("artistUnion")
        ?: throw SpotifyException(500, "Invalid queryArtistOverview response")

    val relatedItems =
      artistData.obj("relatedContent")?.obj("relatedArtists")?.arr("items")
        ?: JsonArray(emptyList())

    relatedItems.mapNotNull { elem ->
      val uri = elem.jsonObject.str("uri") ?: return@mapNotNull null
      val id = uri.substringAfterLast(":")
      val name = elem.jsonObject.obj("profile")?.str("name") ?: return@mapNotNull null
      val images =
        parseGqlImages(elem.jsonObject.obj("visuals")?.obj("avatarImage")?.arr("sources"))
      SpotifyArtist(id = id, name = name, images = images, uri = uri)
    }
  }

  // ── Related Artists (REST fallback) ─────────────────────────────────

  suspend fun relatedArtists(artistId: String): Result<RelatedArtistsResponse> = runCatching {
    authenticatedGet("artists/$artistId/related-artists")
  }

  suspend fun getCanvas(trackId: String): String? = runCatching {
    if (!isAuthenticated()) return@runCatching null
    val vars = buildJsonObject {
      put("trackUri", "spotify:track:$trackId")
    }
    val response = graphqlPost("canvas", vars)
    response.obj("data")?.obj("trackUnion")?.obj("canvas")?.str("url")
  }
    .getOrNull()

  suspend fun getCanvasForSong(title: String, artist: String): String? = runCatching {
    if (!isAuthenticated()) return@runCatching null
    val searchResult =
      search(query = "$title $artist", types = listOf("track"), limit = 5).getOrNull()
    val topTrack = searchResult?.tracks?.items?.firstOrNull() ?: return@runCatching null
    getCanvas(topTrack.id)
  }
    .getOrNull()

  fun isAuthenticated(): Boolean = accessToken != null

  /**
   * Fetches rich artist overview metadata (`stats.monthlyListeners`, `profile.verified`,
   * `profile.biography.text`, hero/avatar images, `profile.externalLinks`) via the proven live
   * `queryArtistOverview` persisted GraphQL query.
   */
  suspend fun artistOverview(
    artistId: String,
  ): Result<echo.music.iad1tya.spotify.models.SpotifyArtistOverview> = runCatching {
    val cleanId = artistId.substringAfterLast(":").trim()
    val vars = buildJsonObject {
      put("uri", "spotify:artist:$cleanId")
      put("locale", "")
      put("includePrerelease", false)
    }
    val response = graphqlPost(operationName = "queryArtistOverview", variables = vars)
    val union =
      response.obj("data")?.obj("artistUnion")
        ?: throw SpotifyException(500, "Invalid queryArtistOverview response")
    val profile = union.obj("profile")
    val name = profile?.str("name")?.trim().orEmpty()
    val verified = profile?.bool("verified") ?: false
    val rawBio = profile?.obj("biography")?.str("text")
    val bio =
      rawBio
        ?.let { echo.music.iad1tya.utils.HtmlEntityDecoder.decode(it) }
        ?.takeIf { it.isNotBlank() }
    val monthlyListeners =
      union.obj("stats")?.let { stats ->
        stats["monthlyListeners"]?.let { elem ->
          runCatching { elem.jsonPrimitive.content.toLongOrNull() }.getOrNull()
        }
      }
    val avatarUrl =
      union.obj("visuals")?.obj("avatarImage")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
    val headerUrl =
      union.obj("visuals")?.obj("headerImage")?.arr("sources")?.firstOrNull()?.jsonObject?.str("url")
    val extLinks =
      profile?.obj("externalLinks")?.arr("items")?.mapNotNull { elem ->
        val obj = elem.jsonObject
        val url = obj.str("url")?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null
        val label =
          obj.str("name")?.lowercase()?.replaceFirstChar { it.uppercase() }
            ?: runCatching { android.net.Uri.parse(url).host?.removePrefix("www.") }.getOrNull()
            ?: "Link"
        echo.music.iad1tya.spotify.models.SpotifyArtistExternalLink(label = label, url = url)
      }.orEmpty()

    echo.music.iad1tya.spotify.models.SpotifyArtistOverview(
      id = cleanId,
      name = name,
      avatarUrl = avatarUrl,
      headerImageUrl = headerUrl,
      monthlyListeners = monthlyListeners,
      verified = verified,
      biography = bio,
      externalLinks = extLinks,
    )
  }

  private val artistOverviewCache =
    object : LinkedHashMap<String, Pair<Long, echo.music.iad1tya.spotify.models.SpotifyArtistOverview>>(128, 0.75f, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, Pair<Long, echo.music.iad1tya.spotify.models.SpotifyArtistOverview>>?,
      ): Boolean = size > 120
    }

  private val artistWordRegexCache =
    object : LinkedHashMap<String, Regex>(64, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Regex>?): Boolean =
        size > 64
    }
  private val featParenRegex = Regex("\\s*\\((feat\\.|ft\\.|featuring)[^)]*\\)")
  private val nonAlnumRegex = Regex("[^a-z0-9]+")

  private fun cachedArtistWordRegex(key: String, clean: String): Regex =
    synchronized(artistWordRegexCache) {
      artistWordRegexCache[key]
        ?: Regex("\\b${Regex.escape(clean)}\\b", RegexOption.IGNORE_CASE).also {
          artistWordRegexCache[key] = it
        }
    }

  suspend fun findArtistOverviewByName(
    artistName: String,
  ): echo.music.iad1tya.spotify.models.SpotifyArtistOverview? {
    val clean = artistName.trim()
    if (clean.isBlank() || !isAuthenticated()) return null
    val key = clean.lowercase()
    val cached = synchronized(artistOverviewCache) { artistOverviewCache[key] }
    if (cached != null && System.currentTimeMillis() - cached.first < 6L * 60 * 60_000L) {
      return cached.second
    }
    return runCatching {
      val searchRes =
        search(query = clean, types = listOf("artist"), limit = 5).getOrNull()
          ?: return@runCatching null
      val wordRegex =
        if (clean.length >= 4) cachedArtistWordRegex(key, clean)
        else null
      val matched =
        searchRes.artists?.items?.firstOrNull {
          it.name.equals(clean, ignoreCase = true)
        } ?: wordRegex?.let { rx ->
          searchRes.artists?.items?.firstOrNull { rx.containsMatchIn(it.name) }
        } ?: return@runCatching null
      val overview = artistOverview(matched.id).getOrNull() ?: return@runCatching null
      synchronized(artistOverviewCache) {
        artistOverviewCache[key] = System.currentTimeMillis() to overview
      }
      overview
    }.getOrNull()
  }

  /**
   * Fetches exact Spotify play counts for an artist's top tracks via the existing
   * `queryArtistOverview` persisted GraphQL query.
   */
  suspend fun artistTopTrackPlayCounts(artistName: String): Map<String, Long> =
    runCatching {
      if (artistName.isBlank() || !isAuthenticated()) return@runCatching emptyMap()
      val searchRes =
        search(query = artistName, types = listOf("artist"), limit = 5).getOrNull()
          ?: return@runCatching emptyMap()
      val matchedArtist =
        searchRes.artists?.items?.firstOrNull {
          it.name.equals(artistName, ignoreCase = true)
        } ?: searchRes.artists?.items?.firstOrNull() ?: return@runCatching emptyMap()
      val artistUri =
        matchedArtist.uri?.takeIf { it.startsWith("spotify:artist:") }
          ?: "spotify:artist:${matchedArtist.id}"

      val vars = buildJsonObject {
        put("uri", artistUri)
        put("locale", "")
        put("includePrerelease", false)
      }
      val response = graphqlPost(operationName = "queryArtistOverview", variables = vars)
      val topTracks =
        response
          .obj("data")
          ?.obj("artistUnion")
          ?.obj("discography")
          ?.obj("topTracks")
          ?.arr("items")
          ?: return@runCatching emptyMap()

      buildMap {
        for (elem in topTracks) {
          val trackObj = elem.jsonObject.obj("track") ?: continue
          val name = trackObj.str("name")?.trim()?.takeIf { it.isNotEmpty() } ?: continue
          val playcount = trackObj.str("playcount")?.toLongOrNull() ?: continue
          val norm = normalizeTrackTitleForPlayCount(name)
          if (norm.isNotEmpty() && !containsKey(norm)) put(norm, playcount)
          val baseNorm =
            normalizeTrackTitleForPlayCount(name.substringBefore("(").substringBefore(" - "))
          if (baseNorm.isNotEmpty() && !containsKey(baseNorm)) put(baseNorm, playcount)
        }
      }
    }.getOrDefault(emptyMap())

  fun normalizeTrackTitleForPlayCount(raw: String): String =
    raw
      .lowercase()
      .replace(featParenRegex, "")
      .replace(nonAlnumRegex, " ")
      .trim()

  fun formatExactPlayCount(count: Long): String =
    java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(count)
}

@kotlinx.serialization.Serializable
data class ArtistTopTracksResponse(val tracks: List<SpotifyTrack> = emptyList())

@kotlinx.serialization.Serializable
data class RelatedArtistsResponse(val artists: List<SpotifyArtist> = emptyList())

@kotlinx.serialization.Serializable
data class NewReleasesResponse(val albums: SpotifyPaging<SpotifyAlbum>? = null)

@kotlinx.serialization.Serializable
data class SpotifySavedAlbumWrapper(
  @kotlinx.serialization.SerialName("added_at") val addedAt: String? = null,
  val album: SpotifyAlbum,
)

@kotlinx.serialization.Serializable
data class SpotifyPlayHistoryItem(
  val track: SpotifyTrack,
  @kotlinx.serialization.SerialName("played_at") val playedAt: String? = null,
)
