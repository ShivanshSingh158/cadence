package com.oshostream.app

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.oshostream.app.data.local.AuthSessionManager
import com.oshostream.app.data.local.CloudSyncEngine
import com.oshostream.app.data.local.DiscoveryCandidateRepository
import com.oshostream.app.data.local.DownloadHelper
import com.oshostream.app.data.local.LruDiskCache
import com.oshostream.app.data.local.OshoDatabase
import com.oshostream.app.data.local.OshoPreferences
import com.oshostream.app.data.local.ProfileManager
import com.oshostream.app.data.local.RecommendationEngine
import com.oshostream.app.data.local.UserProfile
import com.oshostream.app.data.remote.OshoWorldClient
import com.oshostream.app.data.remote.TranscriptRepository
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.player.PlayerController
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request

class OshoStreamApp : Application(), ImageLoaderFactory {

  inner class ProfileSession(val profile: UserProfile) {
    val dbName: String = ProfileManager.dbNameForProfile(profile.id)
    val database: OshoDatabase by lazy { OshoDatabase.getInstance(this@OshoStreamApp, dbName) }
    val preferences: OshoPreferences by lazy {
      OshoPreferences(this@OshoStreamApp, ProfileManager.prefsNameForProfile(profile.id))
    }
    val diskCache: LruDiskCache by lazy {
      LruDiskCache(
        this@OshoStreamApp,
        folderName = ProfileManager.diskCacheFolderForProfile(profile.id),
        maxSizeBytes = 50L * 1024L * 1024L,
      )
    }
    val oshoClient: OshoWorldClient by lazy {
      OshoWorldClient(
        this@OshoStreamApp,
        database.oshoDao(),
        com.oshostream.app.player.PlaybackNetworkModule.interactiveBrowseHttpClient,
      )
    }
    val podcastRssClient: com.oshostream.app.data.remote.PodcastRssClient by lazy {
      com.oshostream.app.data.remote.PodcastRssClient(
        com.oshostream.app.player.PlaybackNetworkModule.backgroundEnrichmentHttpClient
      )
    }
    val youtubeClient: YouTubeSpokenClient by lazy {
      YouTubeSpokenClient(
        httpClient = com.oshostream.app.player.PlaybackNetworkModule.interactiveBrowseHttpClient,
        prefs = preferences,
        dao = database.oshoDao(),
        diskCache = diskCache,
        appContext = this@OshoStreamApp,
        criticalHttpClient =
          com.oshostream.app.player.PlaybackNetworkModule.criticalResolverHttpClient,
      )
    }
    val transcriptRepository: TranscriptRepository by lazy {
      TranscriptRepository(this@OshoStreamApp, oshoClient, youtubeClient, database.oshoDao())
    }
    val downloadHelper: DownloadHelper by lazy {
      DownloadHelper(this@OshoStreamApp, oshoClient, youtubeClient, database.oshoDao())
    }
    val playerController: PlayerController by lazy {
      PlayerController(
        this@OshoStreamApp,
        database.oshoDao(),
        oshoClient,
        youtubeClient,
        preferences,
      )
    }
    val discoveryRepository: DiscoveryCandidateRepository by lazy {
      DiscoveryCandidateRepository(
        httpClient = com.oshostream.app.player.PlaybackNetworkModule.backgroundEnrichmentHttpClient,
        diskCache = diskCache,
        prefs = preferences,
        bundledSeedJsonProvider = {
          runCatching {
              assets.open("discovery_seed_v2.json").bufferedReader().use { it.readText() }
            }
            .getOrNull()
        },
      )
    }
    val recommendationEngine: RecommendationEngine by lazy {
      RecommendationEngine(
        database.oshoDao(),
        oshoClient,
        youtubeClient,
        preferences,
        discoveryRepository,
        rssClient = podcastRssClient,
      )
    }
    val cloudSyncEngine: CloudSyncEngine by lazy {
      CloudSyncEngine(
        this@OshoStreamApp,
        database.oshoDao(),
        preferences,
        profileManager,
        authSessionManager,
        database = database,
      )
    }
  }

  private val authHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(com.oshostream.app.data.remote.ResilientDns)
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .build()
  }

  @Volatile private var authSessionInitialized = false
  private val lastNetworkSyncEnqueueAtMs = java.util.concurrent.atomic.AtomicLong(0L)

  val authSessionManager: AuthSessionManager by lazy {
    authSessionInitialized = true
    AuthSessionManager(this@OshoStreamApp, authHttpClient)
  }

  val profileManager: ProfileManager by lazy { ProfileManager(this) }

  @Volatile private var _session: ProfileSession? = null
  private val sessionLock = Any()

  private fun currentSession(): ProfileSession {
    _session?.let {
      return it
    }
    return synchronized(sessionLock) {
      _session
        ?: ProfileSession(profileManager.getActiveProfile()).also {
          _session = it
          _activeProfile.value = it.profile
        }
    }
  }

  private val _activeProfile =
    MutableStateFlow(
      UserProfile(ProfileManager.DEFAULT_PROFILE_ID, "Personal", "P", 0L, isDefault = true)
    )
  val activeProfile: StateFlow<UserProfile> = _activeProfile.asStateFlow()

  val database: OshoDatabase
    get() = currentSession().database

  val preferences: OshoPreferences
    get() = currentSession().preferences

  val diskCache: LruDiskCache
    get() = currentSession().diskCache

  val oshoClient: OshoWorldClient
    get() = currentSession().oshoClient

  val podcastRssClient: com.oshostream.app.data.remote.PodcastRssClient
    get() = currentSession().podcastRssClient

  val youtubeClient: YouTubeSpokenClient
    get() = currentSession().youtubeClient

  val transcriptRepository: TranscriptRepository
    get() = currentSession().transcriptRepository

  val downloadHelper: DownloadHelper
    get() = currentSession().downloadHelper

  val playerController: PlayerController
    get() = currentSession().playerController

  val recommendationEngine: RecommendationEngine
    get() = currentSession().recommendationEngine

  val cloudSyncEngine: CloudSyncEngine
    get() = currentSession().cloudSyncEngine

  fun switchProfile(profileId: String): UserProfile {
    val prevSession = _session
    val target = profileManager.setActiveProfile(profileId)
    synchronized(sessionLock) {
      prevSession?.let { old ->
        runCatching { old.playerController.releaseForProfileSwitch() }
        runCatching { old.youtubeClient.clearRecommendationCaches() }
        if (old.profile.id != target.id) {
          runCatching { OshoDatabase.closeInstance(old.dbName) }
        }
      }
      val next = ProfileSession(target)
      _session = next
      _activeProfile.value = target
      return target
    }
  }

  fun createAndSwitchProfile(rawName: String): UserProfile {
    val created = profileManager.createProfile(rawName, activate = true)
    return switchProfile(created.id)
  }

  private val _networkStatus = MutableStateFlow(NetworkStatus.NOT_CONNECTED)
  val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()
  val isUnmetered: Boolean
    get() = networkStatus.value == NetworkStatus.UNMETERED

  private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  // Kept for backward compatibility; core lanes live in PlaybackNetworkModule.
  private val apiHttpClient: OkHttpClient
    get() = com.oshostream.app.player.PlaybackNetworkModule.backgroundEnrichmentHttpClient

  private val imageHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(com.oshostream.app.data.remote.ResilientDns)
      .dispatcher(
        Dispatcher().apply {
          maxRequests = 24
          maxRequestsPerHost = 8
        }
      )
      .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
      .retryOnConnectionFailure(true)
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  override fun onCreate() {
    super.onCreate()
    registerReactiveConnectivity()
    appInitScope.launch {
      _activeProfile.value = profileManager.getActiveProfile()
      com.oshostream.app.data.local.ChannelSyncWorker.schedulePeriodic(this@OshoStreamApp)
      com.oshostream.app.data.local.CloudSyncWorker.schedulePeriodic(this@OshoStreamApp)
    }
    // Lightweight DNS-only pre-resolve for critical hosts (no sequential HEAD probe burst).
    appInitScope.launch(Dispatchers.IO) {
      listOf("i.ytimg.com", "www.youtube.com").forEach { host ->
        runCatching { com.oshostream.app.data.remote.ResilientDns.lookup(host) }
      }
    }
  }

  private fun registerReactiveConnectivity() {
    runCatching {
      val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
      fun computeStatus(): NetworkStatus {
        val net = cm.activeNetwork ?: return NetworkStatus.NOT_CONNECTED
        val caps = cm.getNetworkCapabilities(net) ?: return NetworkStatus.NOT_CONNECTED
        val hasNet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasNet) return NetworkStatus.NOT_CONNECTED
        return if (
          !cm.isActiveNetworkMetered || caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        ) {
          NetworkStatus.UNMETERED
        } else {
          NetworkStatus.METERED
        }
      }
      fun maybeEnqueueNetworkSync() {
        if (!authSessionInitialized) return
        val now = System.currentTimeMillis()
        val prev = lastNetworkSyncEnqueueAtMs.get()
        if (now - prev < 10_000L) return
        if (!lastNetworkSyncEnqueueAtMs.compareAndSet(prev, now)) return
        val state = authSessionManager.authState.value
        if (state.status == com.oshostream.app.data.local.AuthStatus.SIGNED_IN && state.isConfigured) {
          com.oshostream.app.data.local.CloudSyncWorker.enqueueOneShot(this@OshoStreamApp)
        }
      }
      _networkStatus.value = computeStatus()
      cm.registerDefaultNetworkCallback(
        object : ConnectivityManager.NetworkCallback() {
          override fun onAvailable(network: Network) {
            _networkStatus.value = computeStatus()
            maybeEnqueueNetworkSync()
          }

          override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            val prev = _networkStatus.value
            val next = computeStatus()
            _networkStatus.value = next
            if (prev == NetworkStatus.NOT_CONNECTED && next != NetworkStatus.NOT_CONNECTED) {
              maybeEnqueueNetworkSync()
            }
          }

          override fun onLost(network: Network) {
            _networkStatus.value = computeStatus()
          }
        }
      )
    }
  }

  override fun newImageLoader(): ImageLoader {
    return ImageLoader.Builder(this)
      .okHttpClient(imageHttpClient)
      .allowHardware(true)
      .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
      .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.18).build() }
      .diskCache {
        DiskCache.Builder()
          .directory(File(cacheDir, "coil_image_cache"))
          .maxSizeBytes(250L * 1024L * 1024L) // Dedicated 250 MB thumbnail disk cache
          .build()
      }
      .respectCacheHeaders(false)
      .crossfade(false)
      .build()
  }
}
