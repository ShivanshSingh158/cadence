package echo.music.iad1tya

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.datastore.preferences.core.edit
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.allowHardware
import coil3.request.crossfade
import com.music.innertube.YouTube
import com.music.innertube.models.IpVersion
import com.music.innertube.models.YouTubeLocale
import com.music.kugou.KuGou
import dagger.hilt.android.HiltAndroidApp
import echo.music.iad1tya.constants.*
import echo.music.iad1tya.di.ApplicationScope
import echo.music.iad1tya.extensions.toEnum
import echo.music.iad1tya.extensions.toInetSocketAddress
import echo.music.iad1tya.utils.AppContextHolder
import echo.music.iad1tya.utils.CrashHandler
import echo.music.iad1tya.utils.LocalAlbumArtFetcher
import echo.music.iad1tya.utils.NewEpisodesWorker
import echo.music.iad1tya.utils.YouTubeThumbnailFallbackInterceptor
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.reportException
import java.net.Authenticator
import java.net.PasswordAuthentication
import java.net.Proxy
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import timber.log.Timber

@HiltAndroidApp
class App : Application(), SingletonImageLoader.Factory, Configuration.Provider {

  @Inject @ApplicationScope lateinit var applicationScope: CoroutineScope

  override val workManagerConfiguration: Configuration
    get() =
      Configuration.Builder()
        .setMinimumLoggingLevel(
          if (BuildConfig.DEBUG) android.util.Log.DEBUG else android.util.Log.ERROR,
        )
        .build()

  override fun startForegroundService(service: Intent): android.content.ComponentName? {
    return try {
      super.startForegroundService(service)
    } catch (e: Exception) {
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
          e is android.app.ForegroundServiceStartNotAllowedException
      ) {
        Timber.e(e, "Suppressed ForegroundServiceStartNotAllowedException in App")
        runCatching {
          echo.music.iad1tya.utils.SilentFailureReporter.onForegroundServiceBlocked(this, service.action, e)
        }
        null
      } else {
        throw e
      }
    }
  }

  private fun getCurrentProcessName(): String? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      Application.getProcessName()
    } else {
      val pid = android.os.Process.myPid()
      val manager = getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
      manager?.runningAppProcesses?.firstOrNull { it.pid == pid }?.processName
    }
  }

  private fun isCrashProcess(): Boolean {
    return getCurrentProcessName() == "$packageName:crash"
  }

  private fun isMainProcess(): Boolean {
    val processName = getCurrentProcessName()
    return processName == null || processName == packageName
  }

  override fun onCreate() {
    echo.music.iad1tya.utils.perfTrace(echo.music.iad1tya.utils.DebugPerfTracing.APP_ON_CREATE) {
      if (isMainProcess()) {
        echo.music.iad1tya.viewmodels.BackupRestoreViewModel.applyPendingRestoreIfNeeded(this)
      }
      super.onCreate()

      if (isCrashProcess()) {
        CrashHandler.install(this)
        return
      }

      // Removed destructive database deletion to preserve user data

      CrashHandler.install(this)

      if (!isMainProcess()) {
        return
      }

      AppContextHolder.initialize(this)
    echo.music.iad1tya.utils.DevicePerformanceGovernor.initialize(this)
    registerActivityLifecycleCallbacks(
      object : android.app.Application.ActivityLifecycleCallbacks {
        private var startedActivities = 0

        override fun onActivityStarted(activity: android.app.Activity) {
          if (startedActivities == 0) {
            echo.music.iad1tya.utils.DevicePerformanceGovernor.onForegroundResume()
          }
          startedActivities++
        }

        override fun onActivityStopped(activity: android.app.Activity) {
          startedActivities = (startedActivities - 1).coerceAtLeast(0)
        }

        override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
        override fun onActivityResumed(activity: android.app.Activity) {}
        override fun onActivityPaused(activity: android.app.Activity) {}
        override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
        override fun onActivityDestroyed(activity: android.app.Activity) {}
      },
    )

    if (BuildConfig.DEBUG) {
      Timber.plant(Timber.DebugTree())
      enableDebugStrictMode()
    } else {
      Timber.plant(echo.music.iad1tya.utils.ReleaseDiagnosticTree())
    }
    // Wire ALL 112+ reportException() sites into the background SilentFailureReporter
    echo.music.iad1tya.utils.exceptionReporter = { throwable ->
      echo.music.iad1tya.utils.SilentFailureReporter.reportNonFatal(this@App, throwable)
    }
    echo.music.iad1tya.spotify.Spotify.logger = { level, message ->
      val safeMsg = echo.music.iad1tya.utils.SecretRedactor.redact(message)
      when (level) {
        "E" -> Timber.tag("Spotify").e("%s", safeMsg)
        "W" -> Timber.tag("Spotify").w("%s", safeMsg)
        else -> Timber.tag("Spotify").d("%s", safeMsg)
      }
    }

    applicationScope.launch(Dispatchers.IO) {
      wireSharedHttpClients()
      cachedCoilCacheSize =
        dataStore.data
          .map {
            (try {
              it[MaxImageCacheSizeKey]
            } catch (e: Exception) {
              null
            }) ?: 512
          }
          .first()
    }

    applicationScope.launch {
      initializeSettings()
      observeSettingsChanges()
    }

    // Keep OfflineModeController lightweight/sync; move JSON/asset parsing & system IPC off Main.
    echo.music.iad1tya.utils.OfflineModeController.init(this@App)
    applicationScope.launch(Dispatchers.IO) {
      runCatching { echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig.loadCached(this@App) }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching {
          val nm = getSystemService(NotificationManager::class.java)
          nm?.activeNotifications
            ?.filter { it.notification.channelId == "listen_together_channel" }
            ?.forEach { nm.cancel(it.tag, it.id) }
        }
      }
      runCatching { echo.music.iad1tya.data.sources.TrackSourceOverrideStore.init(this@App) }
      runCatching { echo.music.iad1tya.data.sources.extra.ExtraAudioSources.init(this@App) }
      runCatching { echo.music.iad1tya.utils.cipher.CipherDeobfuscator.initialize(this@App) }
    }
    echo.music.iad1tya.utils.YTPlayerUtils.onVisitorDataRefreshed = { freshVisitor ->
      applicationScope.launch(Dispatchers.IO) {
        runCatching {
          dataStore.edit { settings -> settings[VisitorDataKey] = freshVisitor }
        }
      }
    }

    // Use a dedicated single-thread daemon executor so THREAD_PRIORITY_BACKGROUND never poisons
    // shared Dispatchers.IO worker threads. Defer non-critical background registries/workers well
    // past the cold-start Home window, and do NOT eagerly spin up PoToken/InnerTubeX WebViews.
    val bgInitExecutor =
      java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "cadence-bg-init").apply { isDaemon = true }
      }
    val bgInitDispatcher = bgInitExecutor.asCoroutineDispatcher()
    applicationScope.launch(bgInitDispatcher) {
      try {
        kotlinx.coroutines.delay(2_500L)
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
        echo.music.iad1tya.data.sources.radio.RadioStreamRegistry.init(this@App)
        echo.music.iad1tya.data.sources.radio.RadioBrowserClient.init(this@App)
        echo.music.iad1tya.data.sources.radio.HearthisClient.init(this@App)
        echo.music.iad1tya.playback.OfflineArtworkStore.init(this@App)
        echo.music.iad1tya.data.sources.metadata.MetadataEnrichmentRepository.init(this@App)
        // YTPlayerUtils.initialize() and InnerTubeXResolver.init() are intentionally omitted
        // here to avoid spawning two WebView renderers during cold-start Home scrolling.
        kotlinx.coroutines.delay(35_000L)
        echo.music.iad1tya.playback.OfflineMetadataHealerWorker.enqueue(this@App)
        NewEpisodesWorker.schedule(this@App)
        runCatching { echo.music.iad1tya.utils.ProcessExitReporter.collectAndReport(this@App) }
        echo.music.iad1tya.utils.DiagnosticUploadWorker.enqueue(this@App, initialDelaySec = 45L)
      } finally {
        bgInitExecutor.shutdown()
      }
    }
    }
  }

  private fun wireSharedHttpClients() {
    val shared = echo.music.iad1tya.net.CadenceHttpClient.base
    // Pin MediaServiceCore onto Cadence's shared HTTP/2 OkHttpClient BEFORE any MSC service init!
    runCatching {
      echo.music.iad1tya.videohub.VideoHubRepository.init(this@App, shared) { host ->
        applicationScope.launch(Dispatchers.IO) {
          echo.music.iad1tya.podcast.VideoStreamCache.prewarmCdnHost("https://$host/")
        }
      }
    }
    com.music.innertube.InnerTube.sharedOkHttpClient = shared
    echo.music.iad1tya.applecanvas.AppleMusicCanvasProvider.sharedOkHttpClient = shared
    echo.music.iad1tya.artistvideo.ArtistVideoCanvasProvider.sharedOkHttpClient = shared
    echo.music.iad1tya.betterlyrics.BetterLyrics.sharedOkHttpClient = shared
    echo.music.iad1tya.canvas.AppleMusicArtistBackgroundProvider.sharedOkHttpClient = shared
    echo.music.iad1tya.canvas.AppleMusicTokenProvider.sharedOkHttpClient = shared
    echo.music.iad1tya.canvas.TidalCanvasProvider.sharedOkHttpClient = shared
    echo.music.iad1tya.echomusiccanvas.echomusicCanvasProvider.sharedOkHttpClient = shared
    com.music.kugou.KuGou.sharedOkHttpClient = shared
    com.music.lrclib.LrcLib.sharedOkHttpClient = shared
    echo.music.iad1tya.api.DeepLService.sharedOkHttpClient = shared
    echo.music.iad1tya.api.MistralService.sharedOkHttpClient = shared
    echo.music.iad1tya.api.OpenRouterService.sharedOkHttpClient = shared
    echo.music.iad1tya.api.OpenRouterStreamingService.sharedOkHttpClient = shared
    com.music.paxsenix.Paxsenix.sharedOkHttpClient = shared
    com.music.shazamkit.Shazam.sharedOkHttpClient = shared
    com.music.simpmusic.SimpMusicLyrics.sharedOkHttpClient = shared
    com.music.echo.unison.Unison.sharedOkHttpClient = shared
    com.music.youlyplus.YouLyPlus.sharedOkHttpClient = shared
  }

  private fun enableDebugStrictMode() {
    android.os.StrictMode.setThreadPolicy(
      android.os.StrictMode.ThreadPolicy.Builder()
        .detectDiskReads()
        .detectDiskWrites()
        .detectNetwork()
        .penaltyLog()
        .build(),
    )
    android.os.StrictMode.setVmPolicy(
      android.os.StrictMode.VmPolicy.Builder()
        .detectLeakedSqlLiteObjects()
        .detectLeakedClosableObjects()
        .detectActivityLeaks()
        .penaltyLog()
        .build(),
    )
  }

  private suspend fun initializeSettings() {
    val settings = dataStore.data.first()
    val locale = Locale.getDefault()
    val languageTag = locale.language

    val currentAudioQuality =
      runCatching { settings[AudioQualityKey]?.toEnum(defaultValue = AudioQuality.OPUS) }.getOrNull() ?: AudioQuality.OPUS
    val currentDownloadQuality =
      runCatching { settings[DownloadQualityKey]?.toEnum(defaultValue = DownloadQuality.YOUTUBE) }.getOrNull()
        ?: DownloadQuality.YOUTUBE
    val resolvedCountry = resolveEffectiveCountry(settingsCountry = runCatching { settings[ContentCountryKey] }.getOrNull(), locale = locale)
    YouTube.locale =
      YouTubeLocale(
        gl = resolvedCountry.first,
        hl =
          runCatching { settings[ContentLanguageKey] }.getOrNull()?.takeIf { it != SYSTEM_DEFAULT }
            ?: locale.language.takeIf { it in LanguageCodeToName }
            ?: languageTag.takeIf { it in LanguageCodeToName }
            ?: "en",
      )
    lastRegionSource = resolvedCountry.second

    if (languageTag == "zh-TW") {
      KuGou.useTraditionalChinese = true
    }

    if (runCatching { settings[ProxyEnabledKey] }.getOrNull() == true) {
      val username = runCatching { settings[ProxyUsernameKey] }.getOrNull().orEmpty()
      val password = runCatching { settings[ProxyPasswordKey] }.getOrNull().orEmpty()
      val type = runCatching { settings[ProxyTypeKey] }.getOrNull().toEnum(defaultValue = Proxy.Type.HTTP)

      if (username.isNotEmpty() || password.isNotEmpty()) {
        if (type == Proxy.Type.HTTP) {
          YouTube.proxyAuth = Credentials.basic(username, password)
        } else {
          Authenticator.setDefault(
            object : Authenticator() {
              override fun getPasswordAuthentication(): PasswordAuthentication =
                PasswordAuthentication(username, password.toCharArray())
            },
          )
        }
      }
      try {
        runCatching { settings[ProxyUrlKey] }.getOrNull()?.let { YouTube.proxy = Proxy(type, it.toInetSocketAddress()) }
      } catch (e: Exception) {
        withContext(Dispatchers.Main) {
          Toast.makeText(this@App, getString(R.string.failed_to_parse_proxy), Toast.LENGTH_SHORT)
            .show()
        }
        reportException(e)
      }
    }

    YouTube.useLoginForBrowse = runCatching { settings[UseLoginForBrowse] }.getOrNull() ?: true
    YouTube.ipVersion =
      runCatching { settings[IpVersionKey] }.getOrNull()?.toEnum(defaultValue = IpVersion.AUTO) ?: IpVersion.AUTO

    // Set playback engine preference
    val engineName = runCatching { settings[echo.music.iad1tya.constants.PlaybackEngineKey] }.getOrNull()
    echo.music.iad1tya.utils.YTPlayerUtils.playbackEngine =
      try {
        if (engineName != null) echo.music.iad1tya.constants.PlaybackEngine.valueOf(engineName)
        else echo.music.iad1tya.constants.PlaybackEngine.AUTO
      } catch (_: Exception) {
        echo.music.iad1tya.constants.PlaybackEngine.AUTO
      }

    echo.music.iad1tya.playback.CadenceNotificationChannels.init(this)
  }

  private fun observeSettingsChanges() {
    // Single batched DataStore collector (replaces 5 separate concurrent disk/proto reads).
    applicationScope.launch(Dispatchers.IO) {
      var lastVisitorData: String? = null
      var lastDataSyncId: String? = null
      var lastCookie: String? = null
      var lastLocaleKey: Triple<String?, String?, String?>? = null
      var lastIpVersion: String? = null
      var lastFmInitialized = false

      dataStore.data.collect { prefs ->
        echo.music.iad1tya.utils.cachedSettingsPreferences = prefs
        val visitorData = runCatching { prefs[VisitorDataKey] }.getOrNull()
        if (visitorData != lastVisitorData) {
          lastVisitorData = visitorData
          YouTube.visitorData =
            visitorData?.takeIf { it != "null" }
              ?: YouTube.visitorData().getOrNull()?.also { newVisitorData ->
                dataStore.edit { settings -> settings[VisitorDataKey] = newVisitorData }
              }
        }

        val lastFmEnabled = runCatching { prefs[EnableLastFMScrobblingKey] }.getOrNull() == true
        if (lastFmEnabled && !lastFmInitialized) {
          lastFmInitialized = true
          echo.music.iad1tya.utils.lastfm.LastFM.initialize(
            apiKey = BuildConfig.LASTFM_API_KEY.takeIf { it.isNotEmpty() } ?: "",
            secret = BuildConfig.LASTFM_SECRET.takeIf { it.isNotEmpty() } ?: "",
          )
        }

        val dataSyncId = runCatching { prefs[DataSyncIdKey] }.getOrNull()
        if (dataSyncId != lastDataSyncId) {
          lastDataSyncId = dataSyncId
          YouTube.dataSyncId = parseDataSyncId(dataSyncId)
          val prevHash = echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.currentAccountHash()
          echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.setAccountAndLocale(
            context = this@App,
            cookie = runCatching { prefs[InnerTubeCookieKey] }.getOrNull(),
            dataSyncId = dataSyncId,
            gl = YouTube.locale.gl,
            hl = YouTube.locale.hl,
          )
          val nextHash = echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.currentAccountHash()
          echo.music.iad1tya.utils.SavedEpisodesStore.setActiveAccountHash(this@App, nextHash)
          if (prevHash != nextHash && prevHash != "signed_out") {
            echo.music.iad1tya.podcast.PodcastSessionSnapshot.clear(this@App)
            echo.music.iad1tya.podcast.PodcastShowDiskCache.clear(this@App)
          }
        }

        val cookie = runCatching { prefs[InnerTubeCookieKey] }.getOrNull()
        if (cookie != lastCookie) {
          val hadPreviousCookie = lastCookie != null
          lastCookie = cookie
          try {
            YouTube.cookie = cookie
            val currentSyncId = runCatching { prefs[DataSyncIdKey] }.getOrNull()
            echo.music.iad1tya.ui.screens.home.HomeSnapshotCache.setAccountKey(
              this@App,
              cookie,
              currentSyncId,
            )
            val prevHash = echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.currentAccountHash()
            echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.setAccountAndLocale(
              context = this@App,
              cookie = cookie,
              dataSyncId = currentSyncId,
              gl = YouTube.locale.gl,
              hl = YouTube.locale.hl,
            )
            val nextHash = echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.currentAccountHash()
            echo.music.iad1tya.utils.SavedEpisodesStore.setActiveAccountHash(this@App, nextHash)
            if (prevHash != nextHash && hadPreviousCookie) {
              echo.music.iad1tya.podcast.PodcastSessionSnapshot.clear(this@App)
              echo.music.iad1tya.podcast.PodcastShowDiskCache.clear(this@App)
            }
            if (hadPreviousCookie) {
              echo.music.iad1tya.utils.InnerTubeXResolver.onSessionChanged()
            }
          } catch (e: Exception) {
            Timber.e(e, "Could not parse cookie. Skipping update without wiping session.")
          }
        }

        val localeKey =
          Triple(
            runCatching { prefs[ContentCountryKey] }.getOrNull(),
            runCatching { prefs[ContentLanguageKey] }.getOrNull(),
            runCatching { prefs[AppLanguageKey] }.getOrNull(),
          )
        if (localeKey != lastLocaleKey) {
          lastLocaleKey = localeKey
          val (contentCountry, contentLanguage, appLanguage) = localeKey
          val systemLocale = Locale.getDefault()
          val effectiveAppLocale =
            appLanguage?.takeUnless { it == SYSTEM_DEFAULT }?.let { Locale.forLanguageTag(it) }
              ?: systemLocale
          val resolved = resolveEffectiveCountry(contentCountry, effectiveAppLocale)
          lastRegionSource = resolved.second

          val nextGl = resolved.first
          val nextHl =
            contentLanguage?.takeIf { it != SYSTEM_DEFAULT }
              ?: effectiveAppLocale.toLanguageTag().takeIf { it in LanguageCodeToName }
              ?: effectiveAppLocale.language.takeIf { it in LanguageCodeToName }
              ?: "en"
          YouTube.locale = YouTubeLocale(gl = nextGl, hl = nextHl)
          echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.setAccountAndLocale(
            context = this@App,
            cookie = runCatching { prefs[InnerTubeCookieKey] }.getOrNull(),
            dataSyncId = runCatching { prefs[DataSyncIdKey] }.getOrNull(),
            gl = nextGl,
            hl = nextHl,
          )
        }

        val ipVersion = runCatching { prefs[IpVersionKey] }.getOrNull()
        if (ipVersion != lastIpVersion) {
          lastIpVersion = ipVersion
          YouTube.ipVersion = ipVersion?.toEnum(defaultValue = IpVersion.AUTO) ?: IpVersion.AUTO
        }
      }
    }
  }

  @Volatile private var cachedCoilCacheSize: Int? = null
  @Volatile private var imageLoaderRef: java.lang.ref.WeakReference<ImageLoader>? = null

  /**
   * Resolves the effective YouTube country code (`gl`) preferring explicit setting, then
   * SIM country, network country, and device locale before falling back to `"US"`.
   */
  private fun resolveEffectiveCountry(
    settingsCountry: String?,
    locale: Locale,
  ): Pair<String, String> {
    settingsCountry?.trim()?.uppercase(Locale.ROOT)?.takeIf {
      it.isNotEmpty() && settingsCountry != SYSTEM_DEFAULT && it in CountryCodeToName
    }?.let { return it to "pref" }

    val tm = runCatching {
      getSystemService(android.content.Context.TELEPHONY_SERVICE) as? android.telephony.TelephonyManager
    }.getOrNull()
    tm?.simCountryIso?.trim()?.uppercase(Locale.ROOT)?.takeIf {
      it.length == 2 && it in CountryCodeToName
    }?.let { return it to "sim" }
    tm?.networkCountryIso?.trim()?.uppercase(Locale.ROOT)?.takeIf {
      it.length == 2 && it in CountryCodeToName
    }?.let { return it to "network" }

    locale.country.uppercase(Locale.ROOT).takeIf { it.length == 2 && it in CountryCodeToName }
      ?.let { return it to "locale" }
    Locale.getDefault().country.uppercase(Locale.ROOT).takeIf { it.length == 2 && it in CountryCodeToName }
      ?.let { return it to "locale" }
    return "US" to "fallback"
  }

  override fun newImageLoader(context: PlatformContext): ImageLoader {
    // Never block the main thread with runBlocking on first image load.
    val cacheSize = cachedCoilCacheSize ?: 512
    return ImageLoader.Builder(this)
      .apply {
        crossfade(false)
        allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        components {
          add(echo.music.iad1tya.playback.OfflineArtworkStore.OfflineCoilInterceptor(this@App))
          add(YouTubeThumbnailFallbackInterceptor())
          add(LocalAlbumArtFetcher.Factory())
          add(
            coil3.network.okhttp.OkHttpNetworkFetcherFactory(
              callFactory = { echo.music.iad1tya.net.CadenceHttpClient.base },
            ),
          )
        }

        val perf = echo.music.iad1tya.utils.DevicePerformanceGovernor.state.value
        val boundedImageDispatcher = Dispatchers.IO.limitedParallelism(perf.maxConcurrentImageLoads)
        fetcherCoroutineContext(boundedImageDispatcher)
        decoderCoroutineContext(boundedImageDispatcher)

        // Cap memory cache by device tier so low-RAM phones never bloat heap or hit GC pauses.
        memoryCache {
          MemoryCache.Builder()
            .maxSizeBytes(perf.coilMemoryCacheBytes)
            .build()
        }
        if (cacheSize == 0) {
          diskCachePolicy(CachePolicy.DISABLED)
        } else {
          diskCache(
            DiskCache.Builder()
              .directory(cacheDir.resolve("coil"))
              .maxSizeBytes(cacheSize * 1024 * 1024L)
              .build(),
          )
        }
      }
      .build()
      .also { imageLoaderRef = java.lang.ref.WeakReference(it) }
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (!isMainProcess()) return
    echo.music.iad1tya.utils.DevicePerformanceGovernor.onTrimMemory(level)
    if (echo.music.iad1tya.playback.MixAnalysisPolicy.isLowMemoryTrimLevel(level)) {
      runCatching { echo.music.iad1tya.utils.DiagnosticErrorLog.flushBreadcrumbs(this) }
    }
    try {
      val cache = imageLoaderRef?.get()?.memoryCache ?: return
      if (echo.music.iad1tya.playback.MixAnalysisPolicy.isLowMemoryTrimLevel(level)) {
        cache.clear()
      } else if (
        level == android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
          level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_MODERATE ||
          level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
      ) {
        cache.trimToSize(cache.maxSize / 4)
      }
    } catch (_: Throwable) {}
  }

  companion object {
    @Volatile var lastRegionSource: String = "fallback"
      private set

    internal fun parseDataSyncId(raw: String?): String? {
      val clean = raw?.trim().orEmpty()
      if (clean.isEmpty()) return null
      if (!clean.contains("||")) return clean
      val first = clean.substringBefore("||").trim()
      val second = clean.substringAfter("||").trim()
      return second.ifEmpty { first }.takeIf { it.isNotEmpty() }
    }

    suspend fun forgetAccount(context: Context) {
      Timber.d("forgetAccount: Starting logout process")

      Timber.d("forgetAccount: Clearing DataStore preferences")
      context.dataStore.edit { settings ->
        settings.remove(InnerTubeCookieKey)
        settings.remove(VisitorDataKey)
        settings.remove(DataSyncIdKey)
        settings.remove(AccountNameKey)
        settings.remove(AccountEmailKey)
        settings.remove(AccountChannelHandleKey)
        if (settings[echo.music.iad1tya.constants.SpotifySpDcKey].orEmpty().isBlank()) {
          settings[echo.music.iad1tya.constants.HasSkippedAuthGateKey] = false
          settings[echo.music.iad1tya.constants.SpotifyPromptLastDismissedAtMsKey] = 0L
        }
      }
      Timber.d("forgetAccount: DataStore preferences cleared")

      Timber.d("forgetAccount: Clearing YouTube object auth state")
      echo.music.iad1tya.ui.screens.search.RecentSearchOpenedStore.clearAll(context)
      echo.music.iad1tya.viewmodels.SearchPreloader.clear()
      Timber.d(
        "forgetAccount: Before - hasCookie=%s, hasVisitorData=%s, hasDataSyncId=%s",
        !YouTube.cookie.isNullOrBlank(),
        !YouTube.visitorData.isNullOrBlank(),
        !YouTube.dataSyncId.isNullOrBlank(),
      )
      YouTube.cookie = null
      YouTube.visitorData = null
      YouTube.dataSyncId = null
      echo.music.iad1tya.utils.YTPlayerUtils.resetPremiumCheck(clearActiveFlag = true)
      echo.music.iad1tya.ui.screens.home.HomeSnapshotCache.clearAccountKey(context)
      echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.clearAll(context)
      echo.music.iad1tya.podcast.PodcastSessionSnapshot.clear(context)
      echo.music.iad1tya.podcast.PodcastShowDiskCache.clear(context)
      echo.music.iad1tya.utils.SavedEpisodesStore.setActiveAccountHash(context, "signed_out")
      runCatching {
        context.filesDir.resolve("podcast_channel_cache").deleteRecursively()
      }
      runCatching {
        context.getSharedPreferences("verified_channel_cache", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("podcast_channel_probe_cache", Context.MODE_PRIVATE).edit().clear().apply()
        context.getSharedPreferences("podcast_known_episodes", Context.MODE_PRIVATE).edit().clear().apply()
      }
      echo.music.iad1tya.playback.AutoHomeSnapshotStore.clearAll(context)
      echo.music.iad1tya.spotify.LibrarySyncQueue.clearAllStatic(context)
      runCatching { echo.music.iad1tya.playback.MusicService.currentInstance()?.clearSongUrlCache() }
      echo.music.iad1tya.utils.InnerTubeXResolver.onSessionChanged()
      Timber.d(
        "forgetAccount: After - hasCookie=%s, hasVisitorData=%s, hasDataSyncId=%s",
        !YouTube.cookie.isNullOrBlank(),
        !YouTube.visitorData.isNullOrBlank(),
        !YouTube.dataSyncId.isNullOrBlank(),
      )

      Timber.d("forgetAccount: Clearing scoped Google/YouTube WebView cookies")
      withContext(Dispatchers.Main) {
        echo.music.iad1tya.utils.clearGoogleWebAuthCookies()
      }
      Timber.d("forgetAccount: Logout process complete")
    }
  }
}
