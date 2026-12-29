package echo.music.iad1tya.podcast

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import echo.music.iad1tya.net.CadenceHttpClient
import echo.music.iad1tya.videohub.VideoFormatBundle
import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber

/**
 * Dedicated video CDN networking & head-cache layer:
 * - Reuses `CadenceHttpClient.playbackStream` HTTP/2 pool (zero duplicate pool)
 * - Stamps exact `ClientInfo.userAgent` (from MediaServiceCore) or `&c=`-matched fallback UA
 * - Maintains a 128 MB LRU `SimpleCache` storing the first 256 KB head of prewarmed DASH rungs
 * - Implements NewTube's `StartupBandwidthMeter` policy (5-min staleness, 1-4 Mbps startup cap,
 *   32 KiB / 50 ms early sample promotion, 5 s throttled persistence)
 * - Holds an expiry-checked `formatBundleCache` for instant autoplay -> player handoff
 */
@OptIn(UnstableApi::class)
object VideoStreamCache {
  private const val TAG = "VideoStreamCache"
  private const val VIDEO_HEAD_CACHE_MAX_BYTES = 128L * 1024L * 1024L
  private const val VIDEO_HEAD_WARM_BYTES = 256L * 1024L
  private const val ABR_PREFS_NAME = "cadence_abr_prefs"
  private const val KEY_EMA_BITRATE_BPS = "ema_bitrate_bps"
  private const val KEY_EMA_UPDATED_AT_MS = "ema_updated_at_ms"
  private const val KEY_EMA_NETWORK_CLASS = "ema_network_class"

  // StartupBandwidthMeter policy constants (verified from NewTube STARTUP-SPEED report)
  private const val STARTUP_HINT_MAX_AGE_MS = 5L * 60_000L
  private const val STARTUP_DEFAULT_BPS = 1_000_000L
  private const val STARTUP_CAP_BPS = 4_000_000L
  private const val EARLY_PROMOTE_BYTES = 32L * 1024L
  private const val EARLY_PROMOTE_MS = 50L
  private const val PERSIST_THROTTLE_MS = 5_000L

  private const val DEFAULT_WEB_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36"
  private const val DEFAULT_MWEB_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"
  private val DEFAULT_IOS_UA = com.music.innertube.models.YouTubeClient.IOS.userAgent
  private val DEFAULT_ANDROID_VR_UA = com.music.innertube.models.YouTubeClient.ANDROID_VR_1_65_10.userAgent
  private val DEFAULT_TVHTML5_UA = com.music.innertube.models.YouTubeClient.TVHTML5.userAgent
  private const val DEFAULT_STREAM_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

  private val cQueryRegex = Regex("""(?:[?&])c=([^&#]+)""", RegexOption.IGNORE_CASE)

  private val recentHostPreconnects: MutableMap<String, Long> =
    Collections.synchronizedMap(
      object : LinkedHashMap<String, Long>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
          size > 64
      },
    )

  private val formatBundleCache = LruCache<String, VideoFormatBundle>(48)
  private val explicitUserAgents = ConcurrentHashMap<String, String>()

  @Volatile private var headCache: SimpleCache? = null
  @Volatile private var sharedBandwidthMeter: DefaultBandwidthMeter? = null
  @Volatile private var persistedEmaBitrateBps: Long = 0L
  @Volatile private var persistedEmaUpdatedAtMs: Long = 0L
  @Volatile private var persistedEmaNetworkClass: String = ""
  @Volatile private var lastPersistElapsedMs: Long = 0L

  fun putFormatBundle(bundle: VideoFormatBundle) {
    if (bundle.videoId.isBlank() || bundle.tracks.isEmpty()) return
    synchronized(formatBundleCache) { formatBundleCache.put(bundle.videoId, bundle) }
    val ua = bundle.clientInfoUserAgent?.takeIf { it.isNotBlank() }
    if (ua != null) {
      bundle.tracks.forEach { t ->
        runCatching { Uri.parse(t.videoUrl).host }.getOrNull()?.let { host ->
          explicitUserAgents[host] = ua
        }
      }
      bundle.audioFallbackUrl?.let { url ->
        runCatching { Uri.parse(url).host }.getOrNull()?.let { host ->
          explicitUserAgents[host] = ua
        }
      }
    }
  }

  fun getFormatBundle(videoId: String): VideoFormatBundle? {
    val cached = synchronized(formatBundleCache) { formatBundleCache.get(videoId) } ?: return null
    if (cached.isExpired(SystemClock.elapsedRealtime())) {
      synchronized(formatBundleCache) { formatBundleCache.remove(videoId) }
      return null
    }
    return cached
  }

  fun clearFormatBundleCache() {
    synchronized(formatBundleCache) { formatBundleCache.evictAll() }
    explicitUserAgents.clear()
  }

  private fun loadPersistedHint(context: Context) {
    if (persistedEmaUpdatedAtMs > 0L) return
    runCatching {
      val sp = context.applicationContext.getSharedPreferences(ABR_PREFS_NAME, Context.MODE_PRIVATE)
      persistedEmaBitrateBps = sp.getLong(KEY_EMA_BITRATE_BPS, 0L)
      persistedEmaUpdatedAtMs = sp.getLong(KEY_EMA_UPDATED_AT_MS, 0L)
      persistedEmaNetworkClass = sp.getString(KEY_EMA_NETWORK_CLASS, "").orEmpty()
    }
  }

  private fun persistEmaSample(context: Context, sampleBps: Long) {
    if (sampleBps <= 0L) return
    val next = AdaptiveAbrPolicy.updateEmaBitrateBps(persistedEmaBitrateBps, sampleBps)
    persistedEmaBitrateBps = next
    val nowWall = System.currentTimeMillis()
    val nowEl = SystemClock.elapsedRealtime()
    val (netClass, _) = AdaptiveAbrPolicy.classifyNetwork(context)
    val sameNet = persistedEmaNetworkClass == netClass.name
    persistedEmaUpdatedAtMs = nowWall
    persistedEmaNetworkClass = netClass.name
    if (sameNet && nowEl - lastPersistElapsedMs < PERSIST_THROTTLE_MS) return
    lastPersistElapsedMs = nowEl
    runCatching {
      context.applicationContext
        .getSharedPreferences(ABR_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putLong(KEY_EMA_BITRATE_BPS, next)
        .putLong(KEY_EMA_UPDATED_AT_MS, nowWall)
        .putString(KEY_EMA_NETWORK_CLASS, netClass.name)
        .apply()
    }
  }

  /**
   * StartupBandwidthMeter policy:
   * - Undated, future-dated, mismatched-network, or >5-min-old hints start at 1 Mbps
   * - Recent measured hints are capped at 4 Mbps for initial frame-0 selection
   */
  fun currentEstimatedBitrateBps(context: Context): Long {
    loadPersistedHint(context)
    val (netClass, downstreamKbps) = AdaptiveAbrPolicy.classifyNetwork(context)
    val ageMs = System.currentTimeMillis() - persistedEmaUpdatedAtMs
    val hintFresh =
      persistedEmaUpdatedAtMs > 0L &&
        ageMs in 0L..STARTUP_HINT_MAX_AGE_MS &&
        persistedEmaNetworkClass == netClass.name
    if (netClass == AdaptiveAbrPolicy.NetworkClass.DATA_SAVER) {
      return AdaptiveAbrPolicy.DEFAULT_SAVER_BPS
    }
    return if (hintFresh && persistedEmaBitrateBps > 0L) {
      persistedEmaBitrateBps.coerceIn(AdaptiveAbrPolicy.MIN_VIDEO_ESTIMATE_BPS, STARTUP_CAP_BPS)
    } else if (downstreamKbps > 0) {
      STARTUP_DEFAULT_BPS.coerceAtLeast(
        AdaptiveAbrPolicy.estimateInitialBitrateBps(netClass, 0L, downstreamKbps).coerceAtMost(STARTUP_CAP_BPS),
      )
    } else {
      STARTUP_DEFAULT_BPS
    }
  }

  @Synchronized
  fun getBandwidthMeter(context: Context): DefaultBandwidthMeter {
    sharedBandwidthMeter?.let { return it }
    val appCtx = context.applicationContext
    val initialBps = currentEstimatedBitrateBps(appCtx)
    return DefaultBandwidthMeter.Builder(appCtx)
      .setInitialBitrateEstimate(initialBps)
      .setResetOnNetworkTypeChange(true)
      .build()
      .also { meter ->
        meter.addEventListener(
          android.os.Handler(android.os.Looper.getMainLooper()),
          androidx.media3.exoplayer.upstream.BandwidthMeter.EventListener { elapsedMs, bytesTransferred, bitrateEstimate ->
            if (elapsedMs >= EARLY_PROMOTE_MS && bytesTransferred >= EARLY_PROMOTE_BYTES && bitrateEstimate > 0L) {
              persistEmaSample(appCtx, bitrateEstimate)
              echo.music.iad1tya.playback.StreamingTelemetry.setMeasuredBandwidthKbps(bitrateEstimate / 1000L)
            }
          },
        )
        sharedBandwidthMeter = meter
      }
  }

  /** Fast-start LoadControl: 800 ms initial playback trigger + 20 s back-buffer + 45 s deep buffer. */
  fun buildVideoLoadControl(): DefaultLoadControl =
    DefaultLoadControl.Builder()
      .setBufferDurationsMs(
        15_000, // minBufferMs
        45_000, // maxBufferMs
        800,    // bufferForPlaybackMs (fast Spotify-grade instant first frame!)
        2_500,  // bufferForPlaybackAfterRebufferMs
      )
      .setBackBuffer(20_000, true)
      .setPrioritizeTimeOverSizeThresholds(true)
      .build()

  fun buildAdaptiveTrackSelector(context: Context): DefaultTrackSelector {
    val adaptiveFactory =
      AdaptiveTrackSelection.Factory(
        5_000,  // minDurationForQualityIncreaseMs (smooth ramp 360p -> 720p/1080p)
        8_000,  // maxDurationForQualityDecreaseMs
        15_000, // minDurationToRetainAfterDiscardMs
        0.72f,  // bandwidthFraction
      )
    return DefaultTrackSelector(context, adaptiveFactory)
  }

  val httpClient: OkHttpClient by lazy {
    CadenceHttpClient.playbackStream.newBuilder()
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .addInterceptor(youtubeCdnHeaderInterceptor())
      .build()
  }

  fun userAgentForStreamUrl(url: String): String {
    runCatching { Uri.parse(url).host }.getOrNull()?.let { host ->
      explicitUserAgents[host]?.let { return it }
    }
    val cParam = cQueryRegex.find(url)?.groupValues?.getOrNull(1)?.uppercase()
    return when (cParam) {
      "IOS" -> DEFAULT_IOS_UA
      "ANDROID_VR" -> DEFAULT_ANDROID_VR_UA
      "ANDROID" -> com.music.innertube.models.YouTubeClient.MOBILE.userAgent
      "TVHTML5" -> DEFAULT_TVHTML5_UA
      "WEB", "WEB_REMIX", "WEB_EMBEDDED_PLAYER" -> DEFAULT_WEB_UA
      "MWEB" -> DEFAULT_MWEB_UA
      else -> DEFAULT_STREAM_UA
    }
  }

  fun youtubeCdnHeaderInterceptor(): Interceptor = Interceptor { chain ->
    val req = chain.request()
    val host = req.url.host.lowercase()
    if (!host.contains("googlevideo.com") && !host.contains("youtube.com")) {
      return@Interceptor chain.proceed(req)
    }
    val cParam = req.url.queryParameter("c")?.uppercase()
    val builder = req.newBuilder().header("User-Agent", userAgentForStreamUrl(req.url.toString()))
    if (cParam == "WEB" || cParam == "MWEB" || cParam == "WEB_REMIX" || cParam == "WEB_EMBEDDED_PLAYER") {
      if (req.header("Origin") == null) builder.header("Origin", "https://www.youtube.com")
      if (req.header("Referer") == null) builder.header("Referer", "https://www.youtube.com/")
    }
    chain.proceed(builder.build())
  }

  @Synchronized
  fun getHeadCache(context: Context): SimpleCache {
    headCache?.let { return it }
    val dir = File(context.applicationContext.cacheDir, "cadence_video_head_cache")
    if (!dir.exists()) dir.mkdirs()
    return SimpleCache(
      dir,
      LeastRecentlyUsedCacheEvictor(VIDEO_HEAD_CACHE_MAX_BYTES),
      StandaloneDatabaseProvider(context.applicationContext),
    ).also { headCache = it }
  }

  @Synchronized
  fun clearHeadCache(context: Context) {
    runCatching {
      headCache?.let { cache ->
        cache.keys.toList().forEach { key -> runCatching { cache.removeResource(key) } }
      } ?: run {
        File(context.applicationContext.cacheDir, "cadence_video_head_cache").deleteRecursively()
      }
    }
  }

  suspend fun prewarmCdnHost(streamUrl: String) =
    withContext(Dispatchers.IO) {
      if (streamUrl.isBlank() || streamUrl.startsWith("${DashManifestBuilder.MPD_SCHEME}:")) return@withContext
      val host = runCatching { Uri.parse(streamUrl).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@withContext
      val now = SystemClock.elapsedRealtime()
      recentHostPreconnects[host]?.let { last -> if (now - last < 60_000L) return@withContext }
      recentHostPreconnects[host] = now
      runCatching {
        val req =
          Request.Builder()
            .url("https://$host/generate_24")
            .header("User-Agent", userAgentForStreamUrl(streamUrl))
            .head()
            .build()
        httpClient.newCall(req).execute().close()
      }.onFailure {
        runCatching {
          val req =
            Request.Builder()
              .url("https://$host/generate_204")
              .header("User-Agent", userAgentForStreamUrl(streamUrl))
              .head()
              .build()
          httpClient.newCall(req).execute().close()
        }
      }
    }

  /** Warms the first 256 KB of the matching DASH starter rung into `headCache`. */
  suspend fun prewarmVideoHead(context: Context, videoUrl: String) =
    withContext(Dispatchers.IO) {
      if (!videoUrl.startsWith("http", ignoreCase = true)) return@withContext
      runCatching {
        val cache = getHeadCache(context)
        val okFactory = OkHttpDataSource.Factory(httpClient)
        val cacheDs =
          CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(okFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            .createDataSource()
        val dataSpec = DataSpec(Uri.parse(videoUrl), 0L, VIDEO_HEAD_WARM_BYTES)
        try {
          cacheDs.open(dataSpec)
          val buffer = ByteArray(16 * 1024)
          var total = 0L
          while (total < VIDEO_HEAD_WARM_BYTES) {
            val read = cacheDs.read(buffer, 0, buffer.size)
            if (read <= 0) break
            total += read
          }
          Timber.tag(TAG).d("Prewarmed $total bytes of video head")
        } finally {
          runCatching { cacheDs.close() }
        }
      }
    }

  fun buildVideoDataSourceFactory(context: Context): DataSource.Factory {
    val appCtx = context.applicationContext
    val okFactory =
      OkHttpDataSource.Factory(httpClient)
        .setTransferListener(getBandwidthMeter(appCtx))
    val chunkedFactory =
      com.music.echo.playback.ChunkedDataSource.Factory(
        upstream = okFactory,
        chunkBytes = 512L * 1024L,
        onChunkRetry = { echo.music.iad1tya.playback.StreamingTelemetry.recordChunkRetry() },
      )
    val cachedUpstream =
      CacheDataSource.Factory()
        .setCache(getHeadCache(appCtx))
        .setUpstreamDataSourceFactory(DefaultDataSource.Factory(appCtx, chunkedFactory))
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    return DataSource.Factory {
      val fallback = cachedUpstream.createDataSource()
      MpdMemoryRoutingDataSource(fallback)
    }
  }

  private class MpdMemoryRoutingDataSource(
    private val delegate: DataSource,
  ) : BaseDataSource(false) {
    private var activeSource: DataSource? = null

    override fun open(dataSpec: DataSpec): Long {
      val uriStr = dataSpec.uri.toString()
      val target =
        if (uriStr.startsWith("${DashManifestBuilder.MPD_SCHEME}://")) {
          val bytes =
            DashManifestBuilder.decodeHierarchicalMpdBytes(uriStr)
              ?: throw IOException("Failed to decode synthetic DASH MPD")
          ByteArrayDataSource(bytes)
        } else {
          delegate
        }
      activeSource = target
      return target.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
      activeSource?.read(buffer, offset, length) ?: -1

    override fun getUri(): Uri? = activeSource?.uri

    override fun close() {
      try {
        activeSource?.close()
      } finally {
        activeSource = null
      }
    }
  }
}
