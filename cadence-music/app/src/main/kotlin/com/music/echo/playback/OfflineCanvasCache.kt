package echo.music.iad1tya.playback

import android.content.Context
import android.net.Uri
import androidx.media3.database.DatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import echo.music.iad1tya.constants.CacheCanvasOnWifiOnlyKey
import echo.music.iad1tya.constants.MaxCanvasCacheSizeKey
import echo.music.iad1tya.utils.OfflineModeController
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.get
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import timber.log.Timber

/**
 * Separate capped LRU cache (`filesDir/canvas_cache/`) for animated Canvas looping videos.
 *
 * Keeps Canvas videos separate from permanent audio downloads so Canvas never crowds out songs.
 * Defaults to **512 MB** and caches/pre-downloads on any connection by default (users can opt into
 * Wi-Fi-only in Storage Settings via [CacheCanvasOnWifiOnlyKey]).
 */
object OfflineCanvasCache {
  private const val TAG = "OfflineCanvasCache"
  private const val DIR_NAME = "canvas_cache"
  const val DEFAULT_MAX_MB = 512
  private const val MAX_PREFETCH_BYTES = 12L * 1024L * 1024L

  @Volatile private var cache: SimpleCache? = null
  @Volatile private var currentMaxMb: Int = DEFAULT_MAX_MB

  /** Non-blocking lookup so Compose never opens SimpleCache or calls runBlocking on Main. */
  fun peek(): SimpleCache? = cache

  /** Non-blocking check for whether any bytes of [videoUrl] are already cached on disk. */
  fun isCached(videoUrl: String?): Boolean {
    val c = cache ?: return false
    val key = videoUrl?.takeIf { it.isNotBlank() }?.trim() ?: return false
    return runCatching { c.getCachedSpans(key).isNotEmpty() }.getOrDefault(false)
  }

  suspend fun getAsync(context: Context, databaseProvider: DatabaseProvider): SimpleCache? =
    cache ?: withContext(Dispatchers.IO) { get(context, databaseProvider) }

  fun get(context: Context, databaseProvider: DatabaseProvider): SimpleCache? {
    cache?.let { return it }
    synchronized(this) {
      cache?.let { return it }
      val maxMb = context.dataStore.get(MaxCanvasCacheSizeKey, DEFAULT_MAX_MB)
      currentMaxMb = maxMb
      if (maxMb <= 0) return null
      val dir = File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }
      return runCatching {
        SimpleCache(dir, LeastRecentlyUsedCacheEvictor(maxMb * 1024L * 1024L), databaseProvider)
      }.getOrNull()?.also { cache = it }
    }
  }

  /**
   * Returns whether Canvas videos may be written to disk right now.
   * Allows caching on both Wi-Fi and mobile data by default (unless user enables Wi-Fi-only),
   * while still respecting Battery Saver and Android Data Saver.
   */
  fun shouldWriteToCache(context: Context): Boolean {
    val maxMb = context.dataStore.get(MaxCanvasCacheSizeKey, DEFAULT_MAX_MB)
    if (maxMb <= 0) return false
    if (OfflineModeController.isEffectivelyOffline.value) return false
    val perf = echo.music.iad1tya.utils.DevicePerformanceGovernor.state.value
    if (perf.isPowerSaveMode || perf.isUnderMemoryPressure) return false
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
    if (cm != null && cm.restrictBackgroundStatus == android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED) {
      return false
    }
    val wifiOnly = context.dataStore.get(CacheCanvasOnWifiOnlyKey, false)
    return !wifiOnly || OfflineModeController.isWifi.value
  }

  /**
   * Best-effort bounded prefetch of a Canvas looping video into [cache] so downloaded songs replay
   * their animated Canvas smoothly offline with zero buffering.
   */
  suspend fun prefetchCanvas(
    context: Context,
    databaseProvider: DatabaseProvider,
    videoUrl: String?,
    okHttpClient: OkHttpClient,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val url = videoUrl?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
        ?: return@withContext false
      if (!shouldWriteToCache(context)) return@withContext false
      val simpleCache = get(context, databaseProvider) ?: return@withContext false
      runCatching {
        val upstream =
          DefaultDataSource.Factory(
            context.applicationContext,
            OkHttpDataSource.Factory(okHttpClient),
          )
        val cacheDs =
          CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(upstream)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            .createDataSource()
        val dataSpec =
          DataSpec.Builder()
            .setUri(Uri.parse(url))
            .setPosition(0L)
            .setLength(MAX_PREFETCH_BYTES)
            .build()
        CacheWriter(cacheDs, dataSpec, null, null).cache()
        true
      }.onFailure {
        Timber.tag(TAG).d("Canvas prefetch skipped for $url: ${it.message}")
      }.getOrDefault(false)
    }

  fun totalBytes(context: Context): Long {
    val dir = File(context.applicationContext.filesDir, DIR_NAME)
    if (!dir.exists()) return 0L
    return runCatching {
      dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }.getOrDefault(0L)
  }

  fun clear(context: Context) {
    val c = cache
    if (c != null) {
      runCatching { c.keys.toList().forEach { c.removeResource(it) } }
    } else {
      runCatching { File(context.applicationContext.filesDir, DIR_NAME).deleteRecursively() }
    }
  }
}
