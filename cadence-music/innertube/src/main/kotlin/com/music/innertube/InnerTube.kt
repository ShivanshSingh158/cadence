package com.music.innertube

import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.models.Context
import com.music.innertube.models.MediaInfo
import com.music.innertube.models.ReturnYouTubeDislikeResponse
import com.music.innertube.models.YouTubeClient
import com.music.innertube.models.YouTubeLocale
import com.music.innertube.models.body.*
import com.music.innertube.models.response.NextResponse
import com.music.innertube.utils.filterAddressesByIpVersion
import com.music.innertube.utils.parseCookieString
import com.music.innertube.utils.runSuspendCatching
import com.music.innertube.utils.sha1
import io.ktor.client.*
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.*
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.*
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.delay
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/** Provide access to InnerTube endpoints. For making HTTP requests, not parsing response. */
@OptIn(ExperimentalEncodingApi::class, ExperimentalSerializationApi::class)
class InnerTube {
  private val jsonFormat = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
  }

  private val ownedPool by lazy {
    okhttp3.ConnectionPool(10, 5, java.util.concurrent.TimeUnit.MINUTES)
  }
  private val ownedDispatcher by lazy {
    okhttp3.Dispatcher().apply {
      maxRequests = 64
      maxRequestsPerHost = 32
    }
  }

  private val clientLock = Any()
  @Volatile private var cachedClientBase: OkHttpClient? = sharedOkHttpClient
  @Volatile private var cachedClient: HttpClient = createClient(cachedClientBase)

  private val httpClient: HttpClient
    get() {
      val base = sharedOkHttpClient
      if (cachedClientBase === base) return cachedClient
      return synchronized(clientLock) {
        if (cachedClientBase === base) return@synchronized cachedClient
        createClient(base).also {
          cachedClient = it
          cachedClientBase = base
        }
      }
    }

  private data class AuthSnapshot(
    val cookie: String?,
    val cookieMap: Map<String, String>,
  )

  @Volatile private var authSnapshot = AuthSnapshot(null, emptyMap())

  var locale =
    YouTubeLocale(gl = Locale.getDefault().country, hl = Locale.getDefault().toLanguageTag())
  @Volatile var visitorData: String? = null
  @Volatile var dataSyncId: String? = null
  var cookie: String?
    get() = authSnapshot.cookie
    set(value) {
      authSnapshot =
        if (value == null) AuthSnapshot(null, emptyMap())
        else AuthSnapshot(value, parseCookieString(value))
    }

  private val cookieMap: Map<String, String>
    get() = authSnapshot.cookieMap

  @Volatile private var sharedHttpCache: okhttp3.Cache? = null
  @Volatile private var httpCacheDir: java.io.File? = null

  /** Sets an Android-safe cache directory for OkHttp (defaults to temp dir on JVM unit tests). */
  fun setHttpCacheDir(dir: java.io.File?) {
    synchronized(clientLock) {
      if (httpCacheDir == dir) return
      httpCacheDir = dir
      val oldCache = sharedHttpCache
      sharedHttpCache = null
      val base = sharedOkHttpClient
      cachedClient = createClient(base)
      cachedClientBase = base
      runCatching { oldCache?.close() }
    }
  }

  private fun getOrCreateHttpCache(): okhttp3.Cache {
    sharedHttpCache?.let { return it }
    return synchronized(this) {
      sharedHttpCache?.let { return@synchronized it }
      val baseDir = httpCacheDir ?: java.io.File(System.getProperty("java.io.tmpdir"), "http_cache")
      baseDir.mkdirs()
      okhttp3.Cache(
        directory = baseDir,
        maxSize = 50L * 1024L * 1024L, // 50 MB
      ).also { sharedHttpCache = it }
    }
  }

  @Volatile var proxy: Proxy? = null

  @Volatile var proxyAuth: String? = null

  @Volatile var useLoginForBrowse: Boolean = false
  @Volatile var ipVersion: com.music.innertube.models.IpVersion = com.music.innertube.models.IpVersion.AUTO

  private fun createClient(base: OkHttpClient?) =
    HttpClient(OkHttp) {
      expectSuccess = true

      install(ContentNegotiation) { json(jsonFormat) }

      install(ContentEncoding) {
        gzip(0.9F)
        deflate(0.8F)
      }

      // Dynamic proxy/proxyAuth/DNS holders share a single connection pool, dispatcher, and cache
      // without rebuilding HttpClient or interrupting in-flight calls when settings change.
      engine {
        if (base != null) {
          preconfigured = base
        }
        config {
          if (base == null) {
            connectionPool(ownedPool)
            dispatcher(ownedDispatcher)
          }

          // Timeout configurations — fail fast instead of hanging 3 minutes on flaky networks
          connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
          readTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
          writeTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
          fastFallback(true)
          dns(
            object : okhttp3.Dns {
              override fun lookup(hostname: String): List<java.net.InetAddress> {
                val addresses = okhttp3.Dns.SYSTEM.lookup(hostname)
                return filterAddressesByIpVersion(addresses, this@InnerTube.ipVersion)
              }
            },
          )

          // Enable HTTP/2 for better performance
          protocols(listOf(okhttp3.Protocol.HTTP_2, okhttp3.Protocol.HTTP_1_1))

          // Retry on connection failure
          retryOnConnectionFailure(true)

          // Reuse a single OkHttp Cache instance when no external preconfigured client supplies one
          // (or when caller explicitly configured httpCacheDir).
          if (base == null || httpCacheDir != null) {
            cache(getOrCreateHttpCache())
          }

          // Dynamic proxy configuration
          proxySelector(
            object : ProxySelector() {
              override fun select(uri: URI?): List<Proxy> =
                listOf(this@InnerTube.proxy ?: Proxy.NO_PROXY)

              override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {}
            },
          )

          // Dynamic proxy authentication with infinite-retry guard
          proxyAuthenticator { _, response ->
            if (response.request.header("Proxy-Authorization") != null) return@proxyAuthenticator null
            this@InnerTube.proxyAuth?.let { auth ->
              response.request.newBuilder().header("Proxy-Authorization", auth).build()
            }
          }
        }
      }

      // Request timeout configuration
      install(HttpTimeout) {
        requestTimeoutMillis = 15000
        connectTimeoutMillis = 8000
        socketTimeoutMillis = 12000
      }

      defaultRequest {
        url(YouTubeClient.API_URL_YOUTUBE_MUSIC)
        header("Accept", "application/json")
        // Use the user's locale instead of hardcoding en-US so region-specific
        // catalogs and language-matched recommendations are returned.
        header("Accept-Language", "${locale.hl},${locale.gl};q=0.9,en;q=0.8")
      }
    }

  companion object {
    /** Optional shared base OkHttpClient plugged in by `:app` to reuse one pool/dispatcher. */
    @Volatile var sharedOkHttpClient: OkHttpClient? = null

    /** Builds the `SAPISIDHASH` Authorization header bound to [origin]. */
    fun buildSapisidAuthHeader(
      cookieMap: Map<String, String>,
      origin: String,
      epochSeconds: Long = System.currentTimeMillis() / 1000,
    ): String? {
      val sapisid =
        cookieMap["SAPISID"]
          ?: cookieMap["__Secure-3PAPISID"]
          ?: cookieMap["__Secure-1PAPISID"]
          ?: return null
      val hash = sha1("$epochSeconds $sapisid $origin")
      return "SAPISIDHASH ${epochSeconds}_$hash"
    }

    /** Returns the full endpoint URL matching [client]'s origin (`www.youtube.com` or `music.youtube.com`). */
    fun endpointUrl(client: YouTubeClient, path: String): String =
      "${client.apiUrl}${path.trimStart('/')}"
  }

  private fun HttpRequestBuilder.ytClient(client: YouTubeClient, setLogin: Boolean = false) {
    contentType(ContentType.Application.Json)
    headers {
      append("X-Goog-Api-Format-Version", "1")
      append(
        "X-YouTube-Client-Name",
        client.clientId, /* Not a typo. The Client-Name header does contain the client id. */
      )
      append("X-YouTube-Client-Version", client.clientVersion)
      append("X-Origin", client.origin)
      append("Referer", client.referer)
      // Sent to EVERY client, including `loginSupported = false` ones. Withholding it from
      // those (on the theory that an account-bound visitor id without credentials looks like
      // a hijacked session) was tried and measured to be backwards: VISIONOS and
      // ANDROID_VR 1.65.10 — the only clients that currently mint a fully readable stream
      // URL — *require* it. Without one they answer UNPLAYABLE / LOGIN_REQUIRED with zero
      // formats. `dataSyncId` is the genuinely account-scoped identifier and stays gated on
      // `loginSupported` in YouTubeClient.toContext (`onBehalfOfUser`).
      visitorData?.let { append("X-Goog-Visitor-Id", it) }
      if (setLogin && client.loginSupported) {
        val snap = authSnapshot
        snap.cookie?.let { cookie ->
          append("cookie", cookie)
          buildSapisidAuthHeader(snap.cookieMap, client.origin)?.let { auth ->
            append("Authorization", auth)
          }
        }
      }
    }
    userAgent(client.userAgent)
    parameter("prettyPrint", false)
  }

  /**
   * Simple retry wrapper for transient IO errors (socket aborts, timeouts). Retries the given block
   * up to [maxAttempts] times with exponential backoff. Cancellation is respected since [delay]
   * will throw if the coroutine is cancelled.
   */
  private suspend fun <T> withRetry(
    maxAttempts: Int = 2,
    initialDelay: Long = 300L,
    factor: Double = 2.0,
    block: suspend () -> T,
  ): T {
    var currentDelay = initialDelay
    var attempt = 0
    while (true) {
      try {
        return block()
      } catch (e: IOException) {
        attempt++
        if (attempt >= maxAttempts) throw e
        delay(currentDelay)
        currentDelay = (currentDelay * factor).toLong()
      }
    }
  }

  suspend fun search(
    client: YouTubeClient,
    query: String? = null,
    params: String? = null,
    continuation: String? = null,
    setLogin: Boolean? = null,
  ) = withRetry {
    // When [setLogin] is null, fall back to the global browse-login preference.
    // Callers can pass `false` to force an anonymous search (no auth header,
    // no dataSyncId) so the query is NOT recorded in the user's YouTube search
    // history — used for background Spotify→YouTube matching.
    val effectiveLogin = (setLogin ?: useLoginForBrowse) && !cookie.isNullOrEmpty()
    httpClient.post("search") {
      ytClient(client, setLogin = effectiveLogin)
      setBody(
        SearchBody(
          context = client.toContext(locale, visitorData, if (effectiveLogin) dataSyncId else null),
          query = query,
          params = params,
        ),
      )
      parameter("continuation", continuation)
      parameter("ctoken", continuation)
    }
  }

  suspend fun player(
    client: YouTubeClient,
    videoId: String,
    playlistId: String?,
    signatureTimestamp: Int?,
    poToken: String? = null,
  ) =
    httpClient.post("player") {
      ytClient(client, setLogin = true)
      setBody(
        PlayerBody(
          // Must stay consistent with the X-Goog-Visitor-Id header set in ytClient.
          context =
            client.toContext(locale, visitorData, dataSyncId).let {
              if (client.isEmbedded) {
                it.copy(
                  thirdParty =
                    Context.ThirdParty(embedUrl = "https://www.youtube.com/watch?v=${videoId}"),
                )
              } else it
            },
          videoId = videoId,
          playlistId = playlistId,
          playbackContext =
            if (client.useSignatureTimestamp && signatureTimestamp != null) {
              PlayerBody.PlaybackContext(
                PlayerBody.PlaybackContext.ContentPlaybackContext(signatureTimestamp),
              )
            } else null,
          serviceIntegrityDimensions =
            if (client.useWebPoTokens && poToken != null) {
              PlayerBody.ServiceIntegrityDimensions(poToken)
            } else null,
        ),
      )
    }

  suspend fun registerPlayback(
    url: String,
    cpn: String,
    playlistId: String?,
    client: YouTubeClient = YouTubeClient.WEB_REMIX,
  ) = withRetry {
    httpClient.get(url) {
      ytClient(client, true)
      parameter("ver", "2")
      parameter("c", client.clientName)
      parameter("cpn", cpn)

      if (playlistId != null) {
        parameter("list", playlistId)
        parameter("referrer", "https://music.youtube.com/playlist?list=$playlistId")
      }
    }
  }

  suspend fun reportWatchtime(
    url: String,
    cpn: String,
    startSeconds: Double,
    positionSeconds: Double,
    lengthSeconds: Double,
    elapsedSeconds: Double,
    state: String,
    client: YouTubeClient = YouTubeClient.WEB_REMIX,
  ) = withRetry {
    httpClient.get(url) {
      ytClient(client, true)
      parameter("ver", "2")
      parameter("c", client.clientName)
      parameter("cver", client.clientVersion)
      parameter("cpn", cpn)
      parameter("cmt", positionSeconds)
      parameter("st", startSeconds)
      parameter("et", positionSeconds)
      parameter("rt", elapsedSeconds)
      parameter("rtn", elapsedSeconds)
      parameter("len", lengthSeconds)
      parameter("state", state)
    }
  }

  suspend fun browse(
    client: YouTubeClient,
    browseId: String? = null,
    params: String? = null,
    continuation: String? = null,
    setLogin: Boolean = false,
    formData: BrowseBody.FormData? = null,
  ) = withRetry {
    val effectiveLogin = (setLogin || useLoginForBrowse) && !cookie.isNullOrEmpty()
    httpClient.post(endpointUrl(client, "browse")) {
      ytClient(client, setLogin = effectiveLogin)
      setBody(
        BrowseBody(
          context = client.toContext(locale, visitorData, if (effectiveLogin) dataSyncId else null),
          browseId = browseId,
          params = params,
          continuation = continuation,
          formData = formData,
        ),
      )
    }
  }

  suspend fun next(
    client: YouTubeClient,
    videoId: String?,
    playlistId: String?,
    playlistSetVideoId: String?,
    index: Int?,
    params: String?,
    continuation: String? = null,
  ) = withRetry {
    httpClient.post(endpointUrl(client, "next")) {
      ytClient(client, setLogin = true)
      setBody(
        NextBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          videoId = videoId,
          playlistId = playlistId,
          playlistSetVideoId = playlistSetVideoId,
          index = index,
          params = params,
          continuation = continuation,
        ),
      )
    }
  }

  suspend fun feedback(client: YouTubeClient, tokens: List<String>) =
    httpClient.post("feedback") {
      ytClient(client, setLogin = true)
      setBody(
        FeedbackBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          feedbackTokens = tokens,
        ),
      )
    }

  suspend fun getSearchSuggestions(
    client: YouTubeClient,
    input: String,
  ) = withRetry {
    httpClient.post("music/get_search_suggestions") {
      ytClient(client)
      setBody(
        GetSearchSuggestionsBody(
          context = client.toContext(locale, visitorData, null),
          input = input,
        ),
      )
    }
  }

  suspend fun getQueue(
    client: YouTubeClient,
    videoIds: List<String>?,
    playlistId: String?,
  ) = withRetry {
    httpClient.post("music/get_queue") {
      ytClient(client)
      setBody(
        GetQueueBody(
          context = client.toContext(locale, visitorData, null),
          videoIds = videoIds,
          playlistId = playlistId,
        ),
      )
    }
  }

  suspend fun getTranscript(
    client: YouTubeClient,
    videoId: String,
  ) = withRetry {
    httpClient.post("https://music.youtube.com/youtubei/v1/get_transcript") {
      parameter("key", "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX3")
      headers { append("Content-Type", "application/json") }
      setBody(
        GetTranscriptBody(
          context = client.toContext(locale, null, null),
          params = Base64.Default.encode("\n${11.toChar()}$videoId".encodeToByteArray()),
        ),
      )
    }
  }

  suspend fun getSwJsData() = withRetry { httpClient.get("https://music.youtube.com/sw.js_data") }

  suspend fun accountMenu(client: YouTubeClient) = withRetry {
    httpClient.post("account/account_menu") {
      ytClient(client, setLogin = true)
      setBody(AccountMenuBody(client.toContext(locale, visitorData, dataSyncId)))
    }
  }

  suspend fun likeVideo(
    client: YouTubeClient,
    videoId: String,
  ) =
    httpClient.post("like/like") {
      ytClient(client, setLogin = true)
      setBody(
        LikeBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          target = LikeBody.Target.VideoTarget(videoId),
        ),
      )
    }

  suspend fun unlikeVideo(
    client: YouTubeClient,
    videoId: String,
  ) =
    httpClient.post("like/removelike") {
      ytClient(client, setLogin = true)
      setBody(
        LikeBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          target = LikeBody.Target.VideoTarget(videoId),
        ),
      )
    }

  suspend fun subscribeChannel(
    client: YouTubeClient,
    channelId: String,
    params: String? = null,
  ) =
    httpClient.post(endpointUrl(client, "subscription/subscribe")) {
      ytClient(client, setLogin = true)
      setBody(
        SubscribeBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          channelIds = listOf(channelId),
        ),
      )
    }

  suspend fun unsubscribeChannel(
    client: YouTubeClient,
    channelId: String,
    params: String? = null,
  ) =
    httpClient.post(endpointUrl(client, "subscription/unsubscribe")) {
      ytClient(client, setLogin = true)
      setBody(
        SubscribeBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          channelIds = listOf(channelId),
        ),
      )
    }

  suspend fun likePlaylist(
    client: YouTubeClient,
    playlistId: String,
  ) =
    httpClient.post("like/like") {
      ytClient(client, setLogin = true)
      setBody(
        LikeBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          target = LikeBody.Target.PlaylistTarget(playlistId),
        ),
      )
    }

  suspend fun unlikePlaylist(
    client: YouTubeClient,
    playlistId: String,
  ) =
    httpClient.post("like/removelike") {
      ytClient(client, setLogin = true)
      setBody(
        LikeBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          target = LikeBody.Target.PlaylistTarget(playlistId),
        ),
      )
    }

  suspend fun addToPlaylist(
    client: YouTubeClient,
    playlistId: String,
    videoId: String,
  ) =
    httpClient.post(endpointUrl(client, "browse/edit_playlist")) {
      ytClient(client, setLogin = true)
      setBody(
        EditPlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId.removePrefix("VL"),
          actions = listOf(Action.AddVideoAction(addedVideoId = videoId)),
        ),
      )
    }

  suspend fun addPlaylistToPlaylist(
    client: YouTubeClient,
    playlistId: String,
    addPlaylistId: String,
  ) =
    httpClient.post("browse/edit_playlist") {
      ytClient(client, setLogin = true)
      setBody(
        EditPlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId.removePrefix("VL"),
          actions = listOf(Action.AddPlaylistAction(addedFullListId = addPlaylistId)),
        ),
      )
    }

  suspend fun removeFromPlaylist(
    client: YouTubeClient,
    playlistId: String,
    videoId: String,
    setVideoId: String,
  ) =
    httpClient.post(endpointUrl(client, "browse/edit_playlist")) {
      ytClient(client, setLogin = true)
      setBody(
        EditPlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId.removePrefix("VL"),
          actions =
            listOf(
              Action.RemoveVideoAction(
                removedVideoId = videoId,
                setVideoId = setVideoId,
              ),
            ),
        ),
      )
    }

  suspend fun moveSongPlaylist(
    client: YouTubeClient,
    playlistId: String,
    setVideoId: String,
    successorSetVideoId: String?,
  ) =
    httpClient.post("browse/edit_playlist") {
      ytClient(client, setLogin = true)
      setBody(
        EditPlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId,
          actions =
            listOf(
              Action.MoveVideoAction(
                movedSetVideoIdSuccessor = successorSetVideoId,
                setVideoId = setVideoId,
              ),
            ),
        ),
      )
    }

  suspend fun createPlaylist(
    client: YouTubeClient,
    title: String,
  ) =
    httpClient.post("playlist/create") {
      ytClient(client, true)
      setBody(
        CreatePlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          title = title,
        ),
      )
    }

  suspend fun renamePlaylist(
    client: YouTubeClient,
    playlistId: String,
    name: String,
  ) =
    httpClient.post("browse/edit_playlist") {
      ytClient(client, setLogin = true)
      setBody(
        EditPlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId,
          actions = listOf(Action.RenamePlaylistAction(playlistName = name)),
        ),
      )
    }

  suspend fun getUploadCustomThumbnailLink(client: YouTubeClient, contentLength: Int) =
    httpClient.post("https://music.youtube.com/playlist_image_upload/playlist_custom_thumbnail") {
      ytClient(client, setLogin = true)
      headers {
        append("X-Goog-Upload-Command", "start")
        append("X-Goog-Upload-Protocol", "resumable")
        append("X-Goog-Upload-Header-Content-Length", contentLength.toString())
      }
    }

  suspend fun uploadCustomThumbnail(
    client: YouTubeClient,
    uploadId: String,
    image: ByteArray,
  ) =
    httpClient.post("https://music.youtube.com/playlist_image_upload/playlist_custom_thumbnail") {
      ytClient(client, setLogin = true)
      parameter("upload_id", uploadId)
      parameter("upload_protocol", "resumable")
      headers {
        append("X-Goog-Upload-Command", "upload, finalize")
        append("X-Goog-Upload-Offset", "0")
      }
      setBody(image)
    }

  suspend fun setThumbnailPlaylist(
    client: YouTubeClient,
    playlistId: String,
    blobId: String,
  ) =
    httpClient.post("browse/edit_playlist") {
      ytClient(client, setLogin = true)
      setBody(
        EditPlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId,
          actions =
            listOf(
              Action.SetCustomThumbnailAction(
                addedCustomThumbnail =
                  Action.SetCustomThumbnailAction.AddedCustomThumbnail(
                    playlistScottyEncryptedBlobId = blobId,
                  ),
              ),
            ),
        ),
      )
    }

  suspend fun removeThumbnailPlaylist(client: YouTubeClient, playlistId: String) =
    httpClient.post("browse/edit_playlist") {
      ytClient(client, setLogin = true)
      setBody(
        EditPlaylistBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId,
          actions = listOf(Action.RemoveCustomThumbnailAction()),
        ),
      )
    }

  suspend fun deletePlaylist(
    client: YouTubeClient,
    playlistId: String,
  ) =
    httpClient.post("playlist/delete") {
      ytClient(client, setLogin = true)
      setBody(
        PlaylistDeleteBody(
          context = client.toContext(locale, visitorData, dataSyncId),
          playlistId = playlistId,
        ),
      )
    }

  private suspend fun returnYouTubeDislike(videoId: String) = withRetry {
    httpClient.get("https://returnyoutubedislikeapi.com/Votes?videoId=$videoId") {
      contentType(ContentType.Application.Json)
    }
  }

  /**
   * Initialize a song upload to YouTube Music. Returns the upload URL in the X-Goog-Upload-URL
   * header.
   */
  suspend fun initSongUpload(filename: String, contentLength: Long) =
    httpClient.post("https://upload.youtube.com/upload/usermusic/http?authuser=0") {
      val snap = authSnapshot
      headers {
        append("X-Goog-Upload-Command", "start")
        append("X-Goog-Upload-Protocol", "resumable")
        append("X-Goog-Upload-Header-Content-Length", contentLength.toString())
        append("X-Goog-AuthUser", "0")
        append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
        snap.cookie?.let { cookieValue ->
          append("cookie", cookieValue)
          buildSapisidAuthHeader(snap.cookieMap, YouTubeClient.ORIGIN_YOUTUBE_MUSIC)?.let { auth ->
            append("Authorization", auth)
          }
        }
      }
      contentType(ContentType.Application.FormUrlEncoded)
      setBody("filename=$filename")
    }

  /** Upload song data to the provided upload URL. */
  suspend fun uploadSongData(
    uploadUrl: String,
    data: ByteArray,
    onProgress: ((Float) -> Unit)? = null,
  ) =
    httpClient.post(uploadUrl) {
      val snap = authSnapshot
      headers {
        append("X-Goog-Upload-Command", "upload, finalize")
        append("X-Goog-Upload-Offset", "0")
        append("X-Goog-AuthUser", "0")
        append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
        snap.cookie?.let { cookieValue ->
          append("cookie", cookieValue)
          buildSapisidAuthHeader(snap.cookieMap, YouTubeClient.ORIGIN_YOUTUBE_MUSIC)?.let { auth ->
            append("Authorization", auth)
          }
        }
      }
      contentType(ContentType.Application.FormUrlEncoded)
      setBody(data)
      onUpload { bytesSentTotal, contentLength ->
        contentLength?.let { onProgress?.invoke(bytesSentTotal.toFloat() / it.toFloat()) }
      }
    }

  /** Delete a privately owned (uploaded) song from YouTube Music. */
  suspend fun deletePrivatelyOwnedEntity(entityId: String) {
    val snap = authSnapshot
    val context = YouTubeClient.WEB_REMIX.toContext(locale, visitorData, null)
    val requestBody = """{"context":${jsonFormat.encodeToString(context)},"entityId":"$entityId"}"""
    httpClient.post("https://music.youtube.com/youtubei/v1/music/delete_privately_owned_entity") {
      contentType(ContentType.Application.Json)
      headers {
        append("Referer", YouTubeClient.REFERER_YOUTUBE_MUSIC)
        append("Origin", YouTubeClient.ORIGIN_YOUTUBE_MUSIC)
        snap.cookie?.let { cookieValue ->
          append("cookie", cookieValue)
          buildSapisidAuthHeader(snap.cookieMap, YouTubeClient.ORIGIN_YOUTUBE_MUSIC)?.let { auth ->
            append("Authorization", auth)
          }
        }
      }
      parameter("key", "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX3")
      parameter("prettyPrint", false)
      setBody(requestBody)
    }
  }

  suspend fun getMediaInfo(videoId: String): Result<MediaInfo> = runSuspendCatching {
    val response =
      next(client = YouTubeClient.WEB, videoId, null, null, null, null, null).body<NextResponse>()

    val baseForInfo =
      response.contents.twoColumnWatchNextResults
        ?.results
        ?.results
        ?.content
        ?.find { it?.videoSecondaryInfoRenderer != null }
        ?.videoSecondaryInfoRenderer

    val baseForTitle =
      response.contents.twoColumnWatchNextResults
        ?.results
        ?.results
        ?.content
        ?.find { it?.videoPrimaryInfoRenderer != null }
        ?.videoPrimaryInfoRenderer

    val returnYouTubeDislikeResponse =
      returnYouTubeDislike(videoId).body<ReturnYouTubeDislikeResponse>()

    return@runSuspendCatching MediaInfo(
      videoId = videoId,
      title = baseForTitle?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean),
      author =
        baseForInfo
          ?.owner
          ?.videoOwnerRenderer
          ?.title
          ?.runs
          ?.firstOrNull()
          ?.text
          ?.let(ApiText::clean),
      authorId =
        baseForInfo?.owner?.videoOwnerRenderer?.navigationEndpoint?.browseEndpoint?.browseId,
      authorThumbnail =
        baseForInfo
          ?.owner
          ?.videoOwnerRenderer
          ?.thumbnail
          ?.thumbnails
          ?.find { it.height == 48 }
          ?.url
          ?.replace("s48", "s960"),
      description = baseForInfo?.attributedDescription?.content,
      subscribers =
        baseForInfo
          ?.owner
          ?.videoOwnerRenderer
          ?.subscriberCountText
          ?.simpleText
          ?.split(" ")
          ?.firstOrNull(),
      uploadDate = baseForTitle?.dateText?.simpleText,
      viewCount = returnYouTubeDislikeResponse.viewCount,
      like = returnYouTubeDislikeResponse.likes,
      dislike = returnYouTubeDislikeResponse.dislikes,
    )
  }
}
