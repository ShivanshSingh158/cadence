package com.oshostream.app.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.oshostream.app.data.remote.AudioTrackOption
import com.oshostream.app.data.remote.InnerTubeClientProfile
import com.oshostream.app.data.remote.InnerTubeSessionManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import okhttp3.Call
import okhttp3.Interceptor
import okhttp3.OkHttpClient

@OptIn(UnstableApi::class)
object ExoCacheProvider {
  private const val MAX_CACHE_BYTES = 512L * 1024L * 1024L // 512 MB LRU sparse packet cache
  private const val STREAM_KEY_REGISTRY_MAX = 256
  private const val META_STREAM_SIG = "osho_sig"
  private const val CACHE_FORMAT_MARKER = "cache_format_v3.ok"
  private const val STREAM_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  private const val VIDEO_HEAD_CACHE_MAX_BYTES = 32L * 1024L * 1024L

  @Volatile private var cacheInstance: SimpleCache? = null
  @Volatile private var downloadCacheInstance: SimpleCache? = null
  @Volatile private var videoHeadCacheInstance: SimpleCache? = null
  @Volatile private var appContextRef: Context? = null

  @Volatile private var saverPacketMode: Boolean = false

  // True access-ordered LRU caches replace destructive wholesale .clear() resets
  private val streamKeyRegistry: MutableMap<String, String> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
          size > STREAM_KEY_REGISTRY_MAX
      }
    )
  private val uncachedVideoUrls: MutableMap<String, Boolean> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, Boolean>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean =
          size > STREAM_KEY_REGISTRY_MAX
      }
    )
  private val recentPrewarmKeys: MutableMap<String, Long> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
          size > STREAM_KEY_REGISTRY_MAX
      }
    )
  private val recentHostPreconnects: MutableMap<String, Long> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, Long>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
          size > 64
      }
    )
  private val videoHeadUrlKeys: MutableMap<String, String> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, String>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
          size > STREAM_KEY_REGISTRY_MAX
      }
    )
  const val FAST_HEAD_WARM_BYTES: Long = 128L * 1024L
  private const val VIDEO_HEAD_WARM_BYTES: Long = 96L * 1024L

  private fun isSyntheticOrLocalUri(url: String): Boolean {
    return url.startsWith("data:") ||
      url.startsWith("file:") ||
      url.startsWith("content:") ||
      url.startsWith("${DashManifestBuilder.MPD_SCHEME}:")
  }

  private val videoEpisodeSlugRegistry: MutableMap<String, String> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, String>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
          size > STREAM_KEY_REGISTRY_MAX
      }
    )

  private val cQueryRegex = Regex("""(?:[?&])c=([^&#]+)""", RegexOption.IGNORE_CASE)

  fun userAgentForStreamUrl(url: String): String {
    val cParam = cQueryRegex.find(url)?.groupValues?.getOrNull(1)?.uppercase()
    return when (cParam) {
      "IOS" -> InnerTubeClientProfile.IOS.userAgent
      "ANDROID_VR" -> InnerTubeClientProfile.ANDROID_VR.userAgent
      "ANDROID" -> "com.google.android.youtube/19.28.35 (Linux; U; Android 14; en_US) gzip"
      "TVHTML5" -> InnerTubeClientProfile.TVHTML5.userAgent
      "WEB",
      "WEB_REMIX",
      "WEB_EMBEDDED_PLAYER" -> InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT
      "MWEB" -> InnerTubeClientProfile.MWEB.userAgent
      "VISIONOS" -> STREAM_USER_AGENT
      else -> STREAM_USER_AGENT
    }
  }

  /**
   * OkHttp interceptor that stamps each YouTube CDN (`googlevideo.com`) range request with the
   * exact `User-Agent` (and `Origin`/`Referer` for WEB clients) matching its `&c=` client token,
   * eliminating HTTP 403 rejections caused by client/UA mismatches.
   */
  fun youtubeCdnHeaderInterceptor(): Interceptor = Interceptor { chain ->
    val req = chain.request()
    val host = req.url.host.lowercase()
    if (!host.contains("googlevideo.com") && !host.contains("youtube.com")) {
      return@Interceptor chain.proceed(req)
    }
    val cParam = req.url.queryParameter("c")?.uppercase()
    val ua = userAgentForStreamUrl(req.url.toString())
    val builder = req.newBuilder().header("User-Agent", ua)
    if (
      cParam == "WEB" ||
        cParam == "MWEB" ||
        cParam == "WEB_REMIX" ||
        cParam == "WEB_EMBEDDED_PLAYER"
    ) {
      if (req.header("Origin") == null) builder.header("Origin", "https://www.youtube.com")
      if (req.header("Referer") == null) builder.header("Referer", "https://www.youtube.com/")
    }
    chain.proceed(builder.build())
  }

  fun registerVideoEpisodeKey(streamUrl: String, episodeSlug: String) {
    if (streamUrl.isBlank() || episodeSlug.isBlank() || isSyntheticOrLocalUri(streamUrl)) return
    videoEpisodeSlugRegistry[streamUrl] = episodeSlug
  }

  fun lookupVideoEpisodeKey(streamUrl: String): String? = videoEpisodeSlugRegistry[streamUrl]

  fun registerUncachedVideoUrl(streamUrl: String) {
    if (streamUrl.isBlank() || isSyntheticOrLocalUri(streamUrl)) return
    uncachedVideoUrls[streamUrl] = true
  }

  fun isUncachedVideoUrl(streamUrl: String): Boolean = uncachedVideoUrls.containsKey(streamUrl)

  fun invalidateVideoHeadsForEpisode(episodeSlug: String) {
    if (episodeSlug.isBlank()) return
    val matchingUrls =
      synchronized(videoEpisodeSlugRegistry) {
        videoEpisodeSlugRegistry.entries.filter { it.value == episodeSlug }.map { it.key }
      }
    val ctx = appContextRef
    val keysToEvict = mutableSetOf<String>()
    matchingUrls.forEach { url ->
      keysToEvict.add(videoHeadCacheKey(url))
      videoHeadUrlKeys.remove(url)?.let { keysToEvict.add(it) }
      uncachedVideoUrls.remove(url)
    }
    if (ctx != null && keysToEvict.isNotEmpty()) {
      runCatching {
        val cache = getVideoHeadCache(ctx)
        keysToEvict.forEach { k -> runCatching { cache.removeResource(k) } }
      }
    }
  }

  private fun videoHeadCacheKey(streamUrl: String): String {
    val sig = PacketRangePlanner.extractStreamSignature(streamUrl)
    return videoEpisodeSlugRegistry[streamUrl]?.let { "vh:$it:$sig" }
      ?: "vh:$sig:${streamUrl.hashCode()}"
  }

  fun hasCachedVideoHead(streamUrl: String): Boolean {
    if (streamUrl.isBlank()) return false
    val ctx = appContextRef ?: return false
    val key = videoHeadUrlKeys[streamUrl] ?: videoHeadCacheKey(streamUrl)
    return runCatching { getVideoHeadCache(ctx).getCachedBytes(key, 0L, 16L * 1024L) >= 8L * 1024L }
      .getOrDefault(false)
  }

  enum class HeadCacheHit {
    NONE,
    FAST_RUNG_HIT,
    HQ_HEAD_HIT,
  }

  /**
   * Computes the exact rung-isolated cache key written by `prewarmYouTubeAudioFastStart` so
   * cache-hit checks and `OshoPlaybackService.onMediaItemTransition` always query the same slot.
   */
  fun fastRungCacheKeyFor(baseCacheKey: String, audioTrack: AudioTrackOption?): String? {
    if (baseCacheKey.isBlank() || audioTrack == null || audioTrack.abrRungs.size < 2) return null
    val fastRung = audioTrack.abrRungs.minByOrNull { it.bitrateBps } ?: return null
    val rungSuffix = if (fastRung.itag > 0) "r${fastRung.itag}" else "b${fastRung.bitrateBps / 1000}"
    return if (fastRung.streamUrl == audioTrack.streamUrl) baseCacheKey else "$baseCacheKey:$rungSuffix"
  }

  /**
   * Warms DNS + TLS + HTTP/2 keep-alive socket to the resolved CDN edge host (e.g.
   * `*.googlevideo.com`) before playback or video switching begins so first-byte latency avoids a
   * cold handshake. Callers targeting live ExoPlayer playback should pass
   * [PlaybackNetworkModule.playbackHttpClient] or use [prewarmPlaybackCdnHost].
   */
  fun prewarmCdnHost(
    okHttpClient: OkHttpClient,
    streamUrl: String,
    requestTag: String? = null,
  ) {
    if (streamUrl.isBlank() || isSyntheticOrLocalUri(streamUrl)) return
    val parsed = runCatching { Uri.parse(streamUrl) }.getOrNull() ?: return
    val host = parsed.host?.takeIf { it.isNotBlank() } ?: return
    val now = System.currentTimeMillis()
    val poolHostKey = "${System.identityHashCode(okHttpClient.connectionPool)}|$host"
    recentHostPreconnects[poolHostKey]?.let { lastAt -> if (now - lastAt < 60_000L) return }
    recentHostPreconnects[poolHostKey] = now
    runCatching {
      val probeUrl = "${parsed.scheme ?: "https"}://$host/generate_204"
      val reqBuilder =
        okhttp3.Request.Builder()
          .url(probeUrl)
          .header("User-Agent", userAgentForStreamUrl(streamUrl))
          .head()
      if (!requestTag.isNullOrBlank()) reqBuilder.tag(requestTag)
      ensureCdnHeadersClient(okHttpClient).newCall(reqBuilder.build()).execute().close()
    }
  }

  /** Warms the EXACT OkHttp `ConnectionPool` used by `OshoPlaybackService`'s ExoPlayer instance. */
  fun prewarmPlaybackCdnHost(streamUrl: String, requestTag: String? = null) {
    prewarmCdnHost(PlaybackNetworkModule.playbackHttpClient, streamUrl, requestTag)
  }

  fun hasHeadPacketCached(
    context: Context,
    cacheKey: String,
    minBytes: Long = 16L * 1024L,
  ): Boolean {
    if (cacheKey.isBlank()) return false
    return runCatching { getCache(context).getCachedBytes(cacheKey, 0L, 64L * 1024L) >= minBytes }
      .getOrDefault(false)
  }

  /**
   * Checks both the lowest fast-start ABR rung slot and the HQ base cache key so DASH MPDs
   * accurately detect prewarmed bytes written by `prewarmYouTubeAudioFastStart`.
   */
  fun inspectHeadCache(
    context: Context,
    baseCacheKey: String?,
    fastRungCacheKey: String? = null,
    minBytes: Long = 16L * 1024L,
  ): HeadCacheHit {
    if (!fastRungCacheKey.isNullOrBlank() && hasHeadPacketCached(context, fastRungCacheKey, minBytes)) {
      return HeadCacheHit.FAST_RUNG_HIT
    }
    if (!baseCacheKey.isNullOrBlank() && hasHeadPacketCached(context, baseCacheKey, minBytes)) {
      return HeadCacheHit.HQ_HEAD_HIT
    }
    return HeadCacheHit.NONE
  }

  fun hasAnyHeadCached(
    context: Context,
    baseCacheKey: String?,
    fastRungCacheKey: String? = null,
    minBytes: Long = 16L * 1024L,
  ): Boolean = inspectHeadCache(context, baseCacheKey, fastRungCacheKey, minBytes) != HeadCacheHit.NONE

  /**
   * Fetches ONLY the tiny video container header (`init + sidx`) + first GOP keyframe (`<=96 KB`)
   * into the dedicated disk-backed `video_head_cache` so switching Audio -> Video displays the
   * first frame fast without heap copies or evicting audio `player_cache`.
   */
  fun prewarmVideoHead(
    okHttpClient: OkHttpClient,
    streamUrl: String,
    indexEnd: Int = -1,
    requestTag: String? = null,
  ) {
    if (streamUrl.isBlank() || isSyntheticOrLocalUri(streamUrl)) return
    val ctx = appContextRef ?: return
    val key = videoHeadCacheKey(streamUrl)
    videoHeadUrlKeys[streamUrl] = key
    val targetBytes =
      if (indexEnd > 0) {
        (indexEnd + 1L + 48L * 1024L).coerceIn(32L * 1024L, VIDEO_HEAD_WARM_BYTES)
      } else {
        VIDEO_HEAD_WARM_BYTES
      }
    runCatching {
      val vCache = getVideoHeadCache(ctx)
      if (vCache.getCachedBytes(key, 0L, targetBytes) >= targetBytes / 2) return
      prewarmCdnHost(okHttpClient, streamUrl, requestTag)
      val baseCdn = ensureCdnHeadersClient(okHttpClient)
      val cdnClient =
        if (!requestTag.isNullOrBlank()) {
          baseCdn
            .newBuilder()
            .addInterceptor { chain ->
              chain.proceed(chain.request().newBuilder().tag(requestTag).build())
            }
            .build()
        } else {
          baseCdn
        }
      val httpFactory = OkHttpDataSource.Factory(cdnClient).setUserAgent(STREAM_USER_AGENT)
      val sinkFactory = CacheDataSink.Factory().setCache(vCache).setFragmentSize(2L * 1024L * 1024L)
      val ds =
        CacheDataSource.Factory()
          .setCache(vCache)
          .setUpstreamDataSourceFactory(httpFactory)
          .setCacheWriteDataSinkFactory(sinkFactory)
          .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
          .createDataSource()
      val spec =
        DataSpec.Builder()
          .setUri(Uri.parse(streamUrl))
          .setKey(key)
          .setPosition(0L)
          .setLength(targetBytes)
          .build()
      CacheWriter(ds, spec, null, null).cache()
    }
  }

  fun setSaverPacketMode(enabled: Boolean) {
    saverPacketMode = enabled
  }

  fun currentPacketSizeBytes(): Long =
    if (saverPacketMode) {
      PacketRangePlanner.PACKET_BYTES_DATA_SAVER
    } else {
      PacketRangePlanner.PACKET_BYTES_WIFI
    }

  fun currentStreamSliceSizeBytes(): Long =
    if (saverPacketMode) {
      PacketRangePlanner.PACKET_BYTES_DATA_SAVER
    } else {
      PacketRangePlanner.STREAM_SLICE_BYTES_WIFI
    }

  fun registerStreamCacheKey(streamUrl: String, cacheKey: String) {
    if (streamUrl.isBlank() || cacheKey.isBlank()) return
    if (isSyntheticOrLocalUri(streamUrl)) {
      return
    }
    streamKeyRegistry[streamUrl] = cacheKey
  }

  /**
   * Registers the primary HQ URL under [baseCacheKey] and each lower [AudioAbrRung] URL under a
   * rung-isolated suffix (`$baseCacheKey:r<kbps>`) so different-bitrate DASH representations never
   * collide inside `SimpleCache`.
   */
  fun registerAudioAbrCacheKeys(baseCacheKey: String, audioTrack: AudioTrackOption) {
    if (baseCacheKey.isBlank()) return
    registerStreamCacheKey(audioTrack.streamUrl, baseCacheKey)
    audioTrack.abrRungs.forEach { rung ->
      if (rung.streamUrl.isNotBlank() && rung.streamUrl != audioTrack.streamUrl) {
        val rungSuffix = if (rung.itag > 0) "r${rung.itag}" else "b${rung.bitrateBps / 1000}"
        registerStreamCacheKey(rung.streamUrl, "$baseCacheKey:$rungSuffix")
      }
    }
  }

  fun lookupStreamCacheKey(streamUrl: String): String? = streamKeyRegistry[streamUrl]

  /**
   * Stable cache key factory: preserves sparse cached 512 KB packets across YouTube signed URL
   * rotations, and keeps synthetic `data:` MPD manifests completely out of audio keys.
   */
  private val stableCacheKeyFactory = CacheKeyFactory { dataSpec ->
    val scheme = dataSpec.uri.scheme?.lowercase()
    if (
      scheme == "data" ||
        scheme == "file" ||
        scheme == "content" ||
        scheme == DashManifestBuilder.MPD_SCHEME
    ) {
      return@CacheKeyFactory "${scheme}_${dataSpec.uri.toString().hashCode()}"
    }
    val explicitKey = dataSpec.key
    if (!explicitKey.isNullOrBlank()) {
      return@CacheKeyFactory explicitKey
    }
    val mapped = streamKeyRegistry[dataSpec.uri.toString()]
    if (!mapped.isNullOrBlank()) {
      return@CacheKeyFactory mapped
    }
    CacheKeyFactory.DEFAULT.buildCacheKey(dataSpec)
  }

  fun getCache(context: Context): SimpleCache {
    val appCtx = context.applicationContext
    appContextRef = appCtx
    return cacheInstance
      ?: synchronized(this) {
        cacheInstance
          ?: run {
              // Persistent player_cache in filesDir (protected from OS cacheDir sweeps)
              val cacheDir = File(appCtx.filesDir, "player_cache")
              val marker = File(cacheDir, CACHE_FORMAT_MARKER)
              if (cacheDir.exists() && !marker.exists()) {
                cacheDir.deleteRecursively()
              }
              cacheDir.mkdirs()
              if (!marker.exists()) {
                runCatching { marker.createNewFile() }
              }
              // Clean legacy cacheDir/exo_audio_cache once migrated
              val legacyCacheDir = File(appCtx.cacheDir, "exo_audio_cache")
              if (legacyCacheDir.exists()) {
                runCatching { legacyCacheDir.deleteRecursively() }
              }
              SimpleCache(
                cacheDir,
                DynamicLruCacheEvictor(MAX_CACHE_BYTES),
                StandaloneDatabaseProvider(appCtx),
              )
            }
            .also { cacheInstance = it }
      }
  }

  /**
   * Dedicated persistent `@DownloadCache`-equivalent store (`NoOpCacheEvictor`) isolated from the
   * bounded `player_cache`.
   */
  fun getDownloadCache(context: Context): SimpleCache {
    val appCtx = context.applicationContext
    return downloadCacheInstance
      ?: synchronized(this) {
        downloadCacheInstance
          ?: SimpleCache(
              File(appCtx.filesDir, "download_cache").apply { mkdirs() },
              NoOpCacheEvictor(),
              StandaloneDatabaseProvider(appCtx),
            )
            .also { downloadCacheInstance = it }
      }
  }

  private fun getVideoHeadCache(context: Context): SimpleCache {
    val appCtx = context.applicationContext
    return videoHeadCacheInstance
      ?: synchronized(this) {
        videoHeadCacheInstance
          ?: SimpleCache(
              File(appCtx.cacheDir, "video_head_cache").apply { mkdirs() },
              LeastRecentlyUsedCacheEvictor(VIDEO_HEAD_CACHE_MAX_BYTES),
              StandaloneDatabaseProvider(appCtx),
            )
            .also { videoHeadCacheInstance = it }
      }
  }

  fun evictCacheKey(context: Context, cacheKey: String) {
    if (cacheKey.isBlank()) return
    runCatching { getCache(context).removeResource(cacheKey) }
  }

  private fun ensureCdnHeadersClient(okHttpClient: OkHttpClient): OkHttpClient {
    val alreadyAttached =
      okHttpClient.interceptors.any { it.javaClass.name.contains("ExoCacheProvider") }
    return if (alreadyAttached) okHttpClient
    else okHttpClient.newBuilder().addInterceptor(youtubeCdnHeaderInterceptor()).build()
  }

  private fun createCacheDataSourceFactory(
    context: Context,
    okHttpClient: OkHttpClient,
    forPrewarm: Boolean = false,
  ): CacheDataSource.Factory {
    val rawHttpFactory =
      OkHttpDataSource.Factory(ensureCdnHeadersClient(okHttpClient)).setUserAgent(STREAM_USER_AGENT)
    val packetHttpFactory =
      BoundedRangeDataSource.Factory(
        upstreamFactory = rawHttpFactory,
        packetSizeBytesProvider = {
          if (forPrewarm) currentPacketSizeBytes() else currentStreamSliceSizeBytes()
        },
      )
    val upstreamFactory = DefaultDataSource.Factory(context, packetHttpFactory)

    val cache = getCache(context)
    val cacheSinkFactory =
      CacheDataSink.Factory()
        .setCache(cache)
        .setFragmentSize(
          2L * 1024L * 1024L
        ) // >= 2 MB recommended minimum avoids CacheDataSink fragmentation warnings

    return CacheDataSource.Factory()
      .setCache(cache)
      .setUpstreamDataSourceFactory(upstreamFactory)
      .setCacheWriteDataSinkFactory(cacheSinkFactory)
      .setCacheKeyFactory(stableCacheKeyFactory)
      .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
  }

  /**
   * Routes `data:`, `file:`, and `content:` URIs directly through [DefaultDataSource] so in-memory
   * DASH MPDs and offline files never collide with or churn `SimpleCache` packet slots, while all
   * `http`/`https` streams go through 512 KB packetized [CacheDataSource].
   */
  private class SchemeBypassDataSourceFactory(
    private val directFactory: DataSource.Factory,
    private val uncachedVideoFactory: DataSource.Factory,
    private val cachedFactory: DataSource.Factory,
  ) : DataSource.Factory {
    override fun createDataSource(): DataSource {
      return SchemeBypassDataSource(
        direct = directFactory.createDataSource(),
        uncachedVideo = uncachedVideoFactory.createDataSource(),
        cached = cachedFactory.createDataSource(),
      )
    }
  }

  private class SchemeBypassDataSource(
    private val direct: DataSource,
    private val uncachedVideo: DataSource,
    private val cached: DataSource,
  ) : BaseDataSource(/* isNetwork= */ false) {
    private var active: DataSource? = null

    @Throws(IOException::class)
    override fun open(dataSpec: DataSpec): Long {
      val uriStr = dataSpec.uri.toString()
      val scheme = dataSpec.uri.scheme?.lowercase()
      val chosen =
        when {
          scheme == DashManifestBuilder.MPD_SCHEME -> {
            val mpdBytes =
              DashManifestBuilder.decodeHierarchicalMpdBytes(uriStr)
                ?: throw IOException("Malformed in-memory DASH manifest URI")
            ByteArrayDataSource(mpdBytes)
          }
          scheme == "data" || scheme == "file" || scheme == "content" || scheme == "asset" -> direct
          isUncachedVideoUrl(uriStr) -> {
            uncachedVideo
          }
          else -> cached
        }
      active = chosen
      transferInitializing(dataSpec)
      val len = chosen.open(dataSpec)
      transferStarted(dataSpec)
      return len
    }

    @Throws(IOException::class)
    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
      val a = active ?: return C.RESULT_END_OF_INPUT
      val read = a.read(buffer, offset, length)
      if (read > 0) bytesTransferred(read)
      return read
    }

    override fun getUri(): Uri? = active?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
      active?.responseHeaders ?: emptyMap()

    @Throws(IOException::class)
    override fun close() {
      val target = active
      active = null
      if (target != null) {
        try {
          target.close()
        } finally {
          transferEnded()
        }
      }
    }
  }

  fun buildDataSourceFactory(
    context: Context,
    okHttpClient: OkHttpClient,
    uriResolver: ((DataSpec) -> DataSpec)? = null,
  ): DataSource.Factory {
    val cdnClient = ensureCdnHeadersClient(okHttpClient)
    val cacheFactory = createCacheDataSourceFactory(context, cdnClient)
    val resolvingCacheFactory =
      if (uriResolver != null) {
        ResolvingDataSource.Factory(cacheFactory) { dataSpec -> uriResolver(dataSpec) }
      } else {
        cacheFactory
      }
    val rawHttpFactory = OkHttpDataSource.Factory(cdnClient).setUserAgent(STREAM_USER_AGENT)
    val videoHeadReadOnlyFactory =
      CacheDataSource.Factory()
        .setCache(getVideoHeadCache(context))
        .setUpstreamDataSourceFactory(rawHttpFactory)
        .setCacheWriteDataSinkFactory(null)
        .setCacheKeyFactory { spec ->
          val u = spec.uri.toString()
          videoHeadUrlKeys[u] ?: videoHeadCacheKey(u)
        }
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    val resolvingVideoFactory =
      if (uriResolver != null) {
        ResolvingDataSource.Factory(videoHeadReadOnlyFactory) { dataSpec -> uriResolver(dataSpec) }
      } else {
        videoHeadReadOnlyFactory
      }
    val directFactory = DefaultDataSource.Factory(context)
    return SchemeBypassDataSourceFactory(
      directFactory,
      resolvingVideoFactory,
      resolvingCacheFactory,
    )
  }

  /**
   * Pre-warms only the small container header + `sidx`/`Cues` seek index (~2-16 KB) into
   * [SimpleCache].
   */
  fun prewarmInitAndIndex(
    context: Context,
    okHttpClient: OkHttpClient,
    url: String,
    cacheKey: String,
    indexEnd: Int,
    requestTag: String? = null,
  ) {
    if (url.isBlank() || isSyntheticOrLocalUri(url)) return
    registerStreamCacheKey(url, cacheKey)
    val headerBytes =
      if (indexEnd > 0) (indexEnd + 1L).coerceIn(2048L, 32L * 1024L) else 16L * 1024L
    prewarmPacketAtOffset(
      context = context,
      okHttpClient = okHttpClient,
      url = url,
      cacheKey = cacheKey,
      byteOffset = 0L,
      lengthBytes = headerBytes,
      requestTag = requestTag,
    )
  }

  /**
   * Pre-warms a bounded packet (up to 512 KB / 256 KB on saver) starting at [byteOffset] into
   * [SimpleCache] under [cacheKey] without blocking normal playback.
   */
  fun prewarmPacketAtOffset(
    context: Context,
    okHttpClient: OkHttpClient,
    url: String,
    cacheKey: String,
    byteOffset: Long,
    lengthBytes: Long = currentPacketSizeBytes(),
    requestTag: String? = null,
  ) {
    if (url.isBlank() || isSyntheticOrLocalUri(url)) return
    val safeOffset = byteOffset.coerceAtLeast(0L)
    val safeLength = lengthBytes.coerceIn(2048L, PacketRangePlanner.PACKET_BYTES_WIFI)
    registerStreamCacheKey(url, cacheKey)
    val dedupeKey = "$cacheKey@$safeOffset:$safeLength"
    val now = System.currentTimeMillis()
    recentPrewarmKeys[dedupeKey]?.let { lastAt -> if (now - lastAt < 45_000L) return }
    recentPrewarmKeys[dedupeKey] = now
    runCatching {
      prewarmCdnHost(okHttpClient, url, requestTag)
      val cache = getCache(context)
      recordStreamSignature(cache, cacheKey, url)
      val alreadyCached = cache.getCachedBytes(cacheKey, safeOffset, safeLength)
      if (alreadyCached >= safeLength / 2) return
      val taggedClient =
        if (!requestTag.isNullOrBlank()) {
          okHttpClient
            .newBuilder()
            .addInterceptor { chain ->
              chain.proceed(chain.request().newBuilder().tag(requestTag).build())
            }
            .build()
        } else {
          okHttpClient
        }
      val factory = createCacheDataSourceFactory(context, taggedClient, forPrewarm = true)
      val dataSource = factory.createDataSource()
      val spec =
        DataSpec.Builder()
          .setUri(Uri.parse(url))
          .setKey(cacheKey)
          .setPosition(safeOffset)
          .setLength(safeLength)
          .build()
      CacheWriter(dataSource, spec, null, null).cache()
    }
  }

  /**
   * Reads already-cached header/`sidx` bytes cleanly from [SimpleCache] (zero network I/O) and
   * parses exact ISO BMFF segment offsets for precision <100 ms chapter jumps.
   */
  fun readCachedSidxSegments(
    context: Context,
    cacheKey: String,
    indexStart: Int,
    indexEnd: Int,
  ): List<PacketRangePlanner.SidxSegment> {
    if (cacheKey.isBlank() || indexEnd <= indexStart || indexStart < 0) return emptyList()
    return runCatching {
        val cache = getCache(context)
        val reqStart = indexStart.toLong()
        val reqLen = (indexEnd - indexStart + 1).toLong().coerceAtMost(64L * 1024L)
        if (cache.getCachedBytes(cacheKey, reqStart, reqLen) < reqLen) {
          return emptyList()
        }
        val cacheOnlyDs =
          CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(null)
            .setCacheWriteDataSinkFactory(null)
            .setCacheKeyFactory(stableCacheKeyFactory)
            .createDataSource()
        val out = ByteArrayOutputStream(reqLen.toInt())
        val buf = ByteArray(8192)
        cacheOnlyDs.open(
          DataSpec.Builder()
            .setUri(Uri.parse("cache://sidx"))
            .setKey(cacheKey)
            .setPosition(reqStart)
            .setLength(reqLen)
            .build()
        )
        try {
          while (true) {
            val read = cacheOnlyDs.read(buf, 0, buf.size)
            if (read <= 0) break
            out.write(buf, 0, read)
          }
        } finally {
          runCatching { cacheOnlyDs.close() }
        }
        PacketRangePlanner.parseMp4SidxBox(
          headerBytes = out.toByteArray(),
          bufferFileOffset = reqStart,
          expectedSidxFileOffset = reqStart,
        )
      }
      .getOrDefault(emptyList())
  }

  fun isPacketCached(
    context: Context,
    cacheKey: String,
    byteOffset: Long,
    lengthBytes: Long = PacketRangePlanner.CHAPTER_PACKET_BYTES,
  ): Boolean {
    if (cacheKey.isBlank()) return false
    return runCatching {
        val cache = getCache(context)
        val safeOffset = byteOffset.coerceAtLeast(0L)
        val safeLen = lengthBytes.coerceIn(2048L, PacketRangePlanner.PACKET_BYTES_WIFI)
        cache.getCachedBytes(cacheKey, safeOffset, safeLen) >= safeLen / 2
      }
      .getOrDefault(false)
  }

  /**
   * Checks purely on disk which chapters of [chapterStartsMs] already have their 256 KB start
   * packet sitting in `exo_audio_cache`.
   */
  fun measureCachedChapterIndices(
    context: Context,
    cacheKey: String,
    chapterStartsMs: List<Long>,
    durationMs: Long,
    bitrateBps: Int,
    indexStart: Int,
    indexEnd: Int,
  ): Set<Int> {
    if (cacheKey.isBlank() || chapterStartsMs.isEmpty()) return emptySet()
    val sidxSegments = readCachedSidxSegments(context, cacheKey, indexStart, indexEnd)
    val headerFloor = if (indexEnd > 0) (indexEnd + 1L) else 0L
    val warmed = HashSet<Int>()
    chapterStartsMs.forEachIndexed { idx, startMs ->
      val offset =
        PacketRangePlanner.resolveByteOffsetForChapter(
          chapterStartMs = startMs,
          durationMs = durationMs,
          bitrateBps = bitrateBps,
          minStartByte = headerFloor,
          sidxSegments = sidxSegments,
        )
      if (isPacketCached(context, cacheKey, offset, PacketRangePlanner.CHAPTER_PACKET_BYTES)) {
        warmed.add(idx)
      }
    }
    return warmed
  }

  /**
   * Warms a bounded 256 KB packet at each chapter start timestamp so tapping any chapter on a 1–3
   * hour talk starts in <100 ms directly from `exo_audio_cache`.
   */
  fun warmChapterPackets(
    context: Context,
    okHttpClient: OkHttpClient,
    url: String,
    cacheKey: String,
    chapterStartsMs: List<Long>,
    durationMs: Long,
    bitrateBps: Int,
    indexStart: Int = -1,
    indexEnd: Int = -1,
    maxChapters: Int = chapterStartsMs.size,
    shouldContinue: () -> Boolean = { true },
    onChapterWarmed: (Int) -> Unit = {},
  ) {
    if (url.isBlank() || cacheKey.isBlank() || chapterStartsMs.isEmpty()) return
    if (isSyntheticOrLocalUri(url)) return
    if (!shouldContinue()) return

    prewarmInitAndIndex(context, okHttpClient, url, cacheKey, indexEnd)
    val sidxSegments = readCachedSidxSegments(context, cacheKey, indexStart, indexEnd)
    val headerFloor = if (indexEnd > 0) (indexEnd + 1L) else 0L
    val limit = chapterStartsMs.size.coerceAtMost(maxChapters.coerceAtLeast(1))

    for (idx in 0 until limit) {
      if (!shouldContinue()) return
      val targetOffset =
        PacketRangePlanner.resolveByteOffsetForChapter(
          chapterStartMs = chapterStartsMs[idx],
          durationMs = durationMs,
          bitrateBps = bitrateBps,
          minStartByte = headerFloor,
          sidxSegments = sidxSegments,
        )
      prewarmPacketAtOffset(
        context = context,
        okHttpClient = okHttpClient,
        url = url,
        cacheKey = cacheKey,
        byteOffset = targetOffset,
        lengthBytes = PacketRangePlanner.CHAPTER_PACKET_BYTES,
      )
      if (
        isPacketCached(context, cacheKey, targetOffset, PacketRangePlanner.CHAPTER_PACKET_BYTES)
      ) {
        onChapterWarmed(idx)
      }
    }
  }

  data class CachedPromotionMatch(
    val cacheKey: String,
    val cachedBytes: Long,
    val cachedTotalLength: Long,
    val signature: String,
  )

  /**
   * Finds compatible cached byte spans in `exo_audio_cache` for [candidateKeys] before
   * `DownloadHelper` downloads from network, rejecting stale/different-bitrate cache keys.
   */
  fun inspectCacheForDownload(
    context: Context,
    candidateKeys: List<String>,
    targetUrl: String,
    remoteTotalLength: Long = -1L,
  ): CachedPromotionMatch? {
    if (candidateKeys.isEmpty() || targetUrl.isBlank()) return null
    val targetSig = PacketRangePlanner.extractStreamSignature(targetUrl)
    return runCatching {
        val cache = getCache(context)
        candidateKeys
          .distinct()
          .mapNotNull { key ->
            val spans = cache.getCachedSpans(key)
            if (spans.isEmpty()) return@mapNotNull null
            val cachedSum = spans.sumOf { it.length }
            if (cachedSum <= 0L) return@mapNotNull null
            val meta = cache.getContentMetadata(key)
            val cachedLen = ContentMetadata.getContentLength(meta)
            val cachedSig = meta.get(META_STREAM_SIG, "").orEmpty()
            if (
              !PacketRangePlanner.isStreamSignatureCompatible(
                cachedSig,
                targetSig,
                cachedLen,
                remoteTotalLength,
              )
            ) {
              return@mapNotNull null
            }
            CachedPromotionMatch(
              cacheKey = key,
              cachedBytes = cachedSum,
              cachedTotalLength = cachedLen,
              signature = cachedSig,
            )
          }
          .maxByOrNull { it.cachedBytes }
      }
      .getOrNull()
  }

  /**
   * Builds a read-through [DataSource] backed by `exo_audio_cache` (without writing new download
   * spans back into the 512 MB streaming cache) so `DownloadHelper` copies every already-cached
   * packet directly from disk and fetches only missing byte holes over HTTP Range bursts.
   */
  fun buildDownloadPromotionDataSource(
    context: Context,
    okHttpCallFactory: Call.Factory,
    networkBytesCounter: AtomicLong,
  ): DataSource {
    val rawHttpFactory =
      OkHttpDataSource.Factory(okHttpCallFactory)
        .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
    val packetHttpFactory =
      BoundedRangeDataSource.Factory(
        upstreamFactory = rawHttpFactory,
        packetSizeBytesProvider = { PacketRangePlanner.DOWNLOAD_CHUNK_BYTES },
      )
    val countingUpstreamFactory =
      DataSource.Factory {
        CountingUpstreamDataSource(packetHttpFactory.createDataSource(), networkBytesCounter)
      }
    return CacheDataSource.Factory()
      .setCache(getCache(context))
      .setUpstreamDataSourceFactory(countingUpstreamFactory)
      .setCacheWriteDataSinkFactory(null) // Promote cached packets without evicting streaming cache
      .setCacheKeyFactory(stableCacheKeyFactory)
      .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
      .createDataSource()
  }

  private fun recordStreamSignature(cache: SimpleCache, cacheKey: String, url: String) {
    val newSig = PacketRangePlanner.extractStreamSignature(url, cacheKey)
    val existingSig = cache.getContentMetadata(cacheKey).get(META_STREAM_SIG, "").orEmpty()
    if (existingSig.isNotBlank() && existingSig != newSig) {
      cache.removeResource(cacheKey)
    }
    if (existingSig != newSig) {
      cache.applyContentMetadataMutations(
        cacheKey,
        ContentMetadataMutations().set(META_STREAM_SIG, newSig),
      )
    }
  }

  private class CountingUpstreamDataSource(
    private val delegate: DataSource,
    private val networkBytesCounter: AtomicLong,
  ) : BaseDataSource(/* isNetwork= */ true) {
    override fun open(dataSpec: DataSpec): Long {
      transferInitializing(dataSpec)
      val len = delegate.open(dataSpec)
      transferStarted(dataSpec)
      return len
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
      val read = delegate.read(buffer, offset, length)
      if (read > 0) {
        networkBytesCounter.addAndGet(read.toLong())
        bytesTransferred(read)
      }
      return read
    }

    override fun getUri(): Uri? = delegate.uri

    override fun getResponseHeaders(): Map<String, List<String>> = delegate.responseHeaders

    override fun close() {
      try {
        delegate.close()
      } finally {
        transferEnded()
      }
    }
  }

  /**
   * Pre-warms header/seek index + the target packet at [positionMs] (aligned to 512 KB packet
   * slots) so resumes at 28:00 or jumps to 30:00 hit disk or finish before playback starts.
   */
  fun prewarmEpisodeAtPosition(
    context: Context,
    okHttpClient: OkHttpClient,
    url: String,
    cacheKey: String,
    positionMs: Long,
    durationMs: Long,
    bitrateBps: Int,
    indexEnd: Int = -1,
    requestTag: String? = null,
  ) {
    if (url.isBlank() || isSyntheticOrLocalUri(url)) return
    val packetSize = currentPacketSizeBytes()
    if (positionMs <= 1000L) {
      // Single HTTP range request covering header + sidx index + first ~7-12s audio frames
      val headLen =
        if (indexEnd > 0) {
          (indexEnd + 1L + FAST_HEAD_WARM_BYTES).coerceIn(FAST_HEAD_WARM_BYTES, packetSize)
        } else {
          FAST_HEAD_WARM_BYTES
        }
      prewarmPacketAtOffset(
        context = context,
        okHttpClient = okHttpClient,
        url = url,
        cacheKey = cacheKey,
        byteOffset = 0L,
        lengthBytes = headLen,
        requestTag = requestTag,
      )
      return
    }
    prewarmInitAndIndex(context, okHttpClient, url, cacheKey, indexEnd, requestTag = requestTag)
    val headerFloor = if (indexEnd > 0) (indexEnd + 1L) else 0L
    val est =
      PacketRangePlanner.estimateByteOffsetForPosition(
        positionMs = positionMs,
        durationMs = durationMs,
        bitrateBps = bitrateBps,
        minStartByte = headerFloor,
      )
    val targetOffset = PacketRangePlanner.alignToPacketBoundary(est, packetSize)
    prewarmPacketAtOffset(
      context = context,
      okHttpClient = okHttpClient,
      url = url,
      cacheKey = cacheKey,
      byteOffset = targetOffset,
      lengthBytes = packetSize,
      requestTag = requestTag,
    )
  }

  /** Backwards-compatible convenience entry point for head-packet warming. */
  fun prewarmAudioChunk(
    context: Context,
    okHttpClient: OkHttpClient,
    url: String,
    cacheKey: String,
    lengthBytes: Long = currentPacketSizeBytes(),
  ) {
    prewarmPacketAtOffset(
      context = context,
      okHttpClient = okHttpClient,
      url = url,
      cacheKey = cacheKey,
      byteOffset = 0L,
      lengthBytes = lengthBytes,
    )
  }

  /** Checks available device storage via StatFs before writing offline downloads/cache packets. */
  fun hasEnoughStorageBytes(context: Context, requiredBytes: Long = 64L * 1024L * 1024L): Boolean {
    return runCatching {
        val stat = android.os.StatFs(context.filesDir.absolutePath)
        stat.availableBytes >= requiredBytes
      }
      .getOrDefault(true)
  }

  fun getAudioPacketCacheBytes(context: Context): Long {
    return runCatching { getCache(context).cacheSpace }.getOrDefault(0L)
  }

  fun getCoilDiskCacheBytes(context: Context): Long {
    return runCatching {
        File(context.cacheDir, "coil_image_cache")
          .walkTopDown()
          .filter { it.isFile }
          .sumOf { it.length() }
      }
      .getOrDefault(0L)
  }

  fun clearTransientMediaCaches(context: Context) {
    runCatching {
      val cache = getCache(context)
      cache.keys.toList().forEach { k -> runCatching { cache.removeResource(k) } }
    }
    runCatching {
      val vCache = getVideoHeadCache(context)
      vCache.keys.toList().forEach { k -> runCatching { vCache.removeResource(k) } }
    }
    runCatching { File(context.cacheDir, "coil_image_cache").deleteRecursively() }
    videoHeadUrlKeys.clear()
  }
}
