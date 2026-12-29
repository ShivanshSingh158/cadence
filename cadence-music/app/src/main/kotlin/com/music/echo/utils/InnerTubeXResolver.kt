package echo.music.iad1tya.utils

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.PoTokenResult
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.TokenProviderCapabilities
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import com.metrolist.innertubex.models.YouTubeLocale
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.utils.potoken.PoTokenGenerator
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import timber.log.Timber

/**
 * YouTube stream extraction through InnerTubeX's live-benchmarked client catalog and cipher tiers.
 */
object InnerTubeXResolver {

  private const val TAG = "Cadence_Extractor"

  /** A stream InnerTubeX found, and the identity its media fetch has to wear. */
  class Extracted(
    val videoId: String,
    val url: String,
    val kbps: Int,
    val mimeType: String,
    val loudnessDb: Double?,
    val perceptualLoudnessDb: Double? = null,
    val clientName: String,
    /** InnerTubeX's catalog id for the exact client variant; what exclusions key on. */
    val profileId: String,
    val headers: Map<String, String>,
    val itag: Int = 0,
    val bitrate: Int? = null,
    val sampleRate: Int? = null,
    val contentLength: Long? = null,
  )

  private var prefs: SharedPreferences? = null
  private var poTokens: PoTokenGenerator? = null
  private var playerDir: File? = null
  private var warmup: Job? = null
  private val warmDispatcher by lazy {
    java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
      Thread(runnable, "cadence-itx-warm").apply {
        isDaemon = true
        priority = Thread.NORM_PRIORITY - 1
      }
    }.asCoroutineDispatcher()
  }

  fun init(context: Context) {
    val app = context.applicationContext
    prefs = app.getSharedPreferences("innertubex_player_config", Context.MODE_PRIVATE)
    failedQuickJsHash = prefs?.getString(KEY_FAILED_QUICKJS_HASH, null)
    failedQuickJsAtMs = prefs?.getLong(KEY_FAILED_QUICKJS_AT_MS, 0L) ?: 0L
    poTokens = PoTokenGenerator.shared
    playerDir = File(app.filesDir, "innertubex_players").apply { mkdirs() }
    scope.launch { warm(WARM_DELAY_MS) }
  }

  /** Remaining cooldown (ms) from a timeout or hash-scoped QuickJS failure, for diagnostics. */
  fun quickJsCooldownRemainingMs(): Long {
    val flatRem = (quickJsCooldownUntilMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
    if (flatRem > 0L) return flatRem
    if (isCurrentHashQuickJsBlocked()) {
      val setAt = failedQuickJsAtMs
      return (QUICKJS_HASH_COOLDOWN_MS - (System.currentTimeMillis() - setAt)).coerceAtLeast(0L)
    }
    return 0L
  }

  fun failedQuickJsHash(): String? = failedQuickJsHash?.takeIf { isCurrentHashQuickJsBlocked() }

  private fun isCurrentHashQuickJsBlocked(): Boolean {
    val badHash = failedQuickJsHash ?: return false
    val activeHash =
      lastObservedPlayerHash
        ?: echo.music.iad1tya.utils.cipher.CipherDeobfuscator.lastUsedPlayerHash
    if (!activeHash.isNullOrBlank() && activeHash != badHash) {
      // YouTube rotated the player JS — automatically clear the stale hash block.
      failedQuickJsHash = null
      failedQuickJsAtMs = 0L
      prefs?.edit()?.remove(KEY_FAILED_QUICKJS_HASH)?.remove(KEY_FAILED_QUICKJS_AT_MS)?.apply()
      return false
    }
    return echo.music.iad1tya.utils.cipher.PlayerConfigStore.withinWindow(
      System.currentTimeMillis(),
      failedQuickJsAtMs,
      QUICKJS_HASH_COOLDOWN_MS,
    )
  }

  /**
   * Pays the cold costs before a track needs them: the player config, the EJS solver (8.7s in
   * QuickJS when zemer-cipher lacks the player's hash), and the BotGuard WebView behind WEB_REMIX's
   * PoToken. Measured cold, those put an age-restricted track 15-20s from first audio when paid on
   * the play path.
   */
  private fun warm(delayMs: Long) {
    warmup?.cancel()
    warmup = scope.launch {
      delay(delayMs)
      withContext(warmDispatcher) {
        // Isolated to the dedicated warm daemon thread so Dispatchers.IO workers stay unthrottled.
        runCatching { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND) }
        val start = SystemClock.elapsedRealtime()
        runCatching {
          innerTube.cookie = com.music.innertube.YouTube.cookie
          innerTube.visitorData = com.music.innertube.YouTube.visitorData
          val activeLocale = com.music.innertube.YouTube.locale
          innerTube.locale = YouTubeLocale(gl = activeLocale.gl, hl = activeLocale.hl)
          extractor.prewarm()
        }
          .onFailure { if (it is CancellationException) throw it }
          .onFailure {
            Timber.tag(TAG).w("InnerTubeX warm-up failed: ${it.message}")
            DiagnosticErrorLog.record(TAG, "Warm-up failed: ${it.message}", it)
          }
          .onSuccess {
            Timber.tag(TAG).d(TAG, "InnerTubeX warmed in ${SystemClock.elapsedRealtime() - start}ms")
          }
      }
    }
  }

  /**
   * EJS preprocessed players, kept across processes. Solving a player from scratch is the 8.7s
   * step; a preprocessed one is reused per player version, so only the first launch after YouTube
   * rotates its player pays it.
   */
  private fun readPlayer(key: String): String? =
    runCatching {
      val file = playerDir?.let { File(it, key) }?.takeIf { it.isFile } ?: return null
      file.readText().takeIf { it.isNotBlank() }
    }.onFailure { err ->
      Timber.tag(TAG).w(err, "Failed reading cached player $key; removing corrupt entry")
      DiagnosticErrorLog.record(TAG, "Corrupt cached player $key removed", err)
      runCatching { playerDir?.let { File(it, key).delete() } }
    }.getOrNull()

  private fun writePlayer(key: String, value: String?) {
    val dir = playerDir ?: return
    val file = File(dir, key)
    if (value == null) {
      runCatching { file.delete() }
      return
    }
    val tmp = File(dir, "$key.tmp")
    runCatching {
      tmp.writeText(value)
      if (!tmp.renameTo(file)) {
        file.delete()
        if (!tmp.renameTo(file)) {
          file.writeText(value)
          tmp.delete()
        }
      }
      // Players rotate every few days; only the newest are worth their megabytes.
      dir
        .listFiles()
        ?.filter { !it.name.endsWith(".tmp") }
        ?.sortedByDescending { it.lastModified() }
        ?.drop(KEPT_PLAYERS)
        ?.forEach { it.delete() }
    }.onFailure { err ->
      Timber.tag(TAG).w(err, "Failed writing cached player $key")
      DiagnosticErrorLog.record(TAG, "Failed writing cached player $key", err)
      runCatching { tmp.delete() }
    }
  }

  /**
   * BotGuard PoTokens minted in a hidden WebView; what WEB_REMIX needs for age-restricted tracks.
   */
  private val tokenProvider =
    object : TokenProvider {
      override val capabilities =
        TokenProviderCapabilities(
          providers = setOf(PoTokenProviderKind.WEB_BOTGUARD),
          usesWebView = true,
        )

      override suspend fun getPoToken(
        videoId: String,
        visitorData: String,
        cookie: String?,
      ): PoTokenResult? =
        poTokens?.getWebClientPoToken(videoId, visitorData)?.let { token ->
          PoTokenResult(
            playerRequestToken = token.playerRequestPoToken,
            streamingDataToken = token.streamingDataPoToken,
            visitorData = visitorData,
          )
        }

      override suspend fun close() {}
    }

  private val http =
    HttpClient(OkHttp) {
      engine {
        preconfigured =
          echo.music.iad1tya.net.CadenceHttpClient.playbackResolve.newBuilder()
            .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(7, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(9, java.util.concurrent.TimeUnit.SECONDS)
            .build()
      }
      install(ContentNegotiation) {
        json(
          Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = true
          },
        )
      }
      install(HttpTimeout) {
        requestTimeoutMillis = 9_000
        connectTimeoutMillis = 5_000
        socketTimeoutMillis = 7_000
      }
      expectSuccess = false
    }

  private val logger = InnerTubeLogger { event ->
    if (event.level == InnerTubeLogLevel.DEBUG && !BuildConfig.DEBUG) return@InnerTubeLogger
    val details =
      if (event.details.isEmpty()) ""
      else
        event.details.entries.joinToString(prefix = " [", postfix = "]") { "${it.key}=${it.value}" }
    val line = "ITX ${event.tag}: ${event.message}$details"
    val observedHash = PLAYER_HASH_LOG_REGEX.find(line)?.groupValues?.getOrNull(1)
    if (!observedHash.isNullOrBlank()) {
      lastObservedPlayerHash = observedHash
    }
    if (line.contains("QuickJsException") || line.contains("EJS solve failed")) {
      quickJsCooldownUntilMs = SystemClock.elapsedRealtime() + QUICKJS_COOLDOWN_MS
      if (!observedHash.isNullOrBlank()) {
        val nowWall = System.currentTimeMillis()
        failedQuickJsHash = observedHash
        failedQuickJsAtMs = nowWall
        prefs?.edit()
          ?.putString(KEY_FAILED_QUICKJS_HASH, observedHash)
          ?.putLong(KEY_FAILED_QUICKJS_AT_MS, nowWall)
          ?.apply()
      }
    }
    if (event.level == InnerTubeLogLevel.INFO || event.level == InnerTubeLogLevel.DEBUG)
      Timber.tag(TAG).d(line)
    else Timber.tag(TAG).w(line)
  }

  private val repository =
    object : PlayerConfigRepository {
      override val enabled: Boolean
        get() = prefs != null

      override val sourceUrl: String = PLAYER_CONFIG_URL
      override val defaultSourceUrl: String = PLAYER_CONFIG_URL
      override var cachedJson: String
        get() = prefs?.getString("json", "").orEmpty()
        set(value) {
          prefs?.edit()?.putString("json", value)?.apply()
        }

      override var cachedAtMs: Long
        get() = prefs?.getLong("cached_at_ms", 0L) ?: 0L
        set(value) {
          prefs?.edit()?.putLong("cached_at_ms", value)?.apply()
        }

      override var cachedSourceUrl: String
        get() = prefs?.getString("source_url", "").orEmpty()
        set(value) {
          prefs?.edit()?.putString("source_url", value)?.apply()
        }

      override var cachedEtag: String
        get() = prefs?.getString("etag", "").orEmpty()
        set(value) {
          prefs?.edit()?.putString("etag", value)?.apply()
        }
    }

  private val innerTube = InnerTube(http, logger = logger)
  private val remoteStore = RemotePlayerConfigStore(http, repository, logger)
  private val cipherService = YouTubeCipherService(http, remoteStore, logger)
  private val extractor =
    InnerTubeExtractor(
      configParser = YtConfigParserImpl(http, innerTube, remoteStore, logger),
      cipherService = cipherService,
      innerTube = innerTube,
      tokenProvider = tokenProvider,
      logger = logger,
    )

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  /** What each minted URL was, so its fetch can be dressed and its refusal attributed (LRU-bounded). */
  private val mintedLock = Any()
  private val minted =
    object : LinkedHashMap<String, Extracted>(MAX_REMEMBERED + 1, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Extracted>?): Boolean =
        size > MAX_REMEMBERED
    }

  /** Clients refused a track mid-playback, by videoId, and until when. */
  private val excluded = ConcurrentHashMap<String, ConcurrentHashMap<String, Long>>()

  /** Guard against overlapping QuickJS/runBlocking calls that ignore coroutine cancellation. */
  private val inFlightExtractions = AtomicInteger(0)
  @Volatile private var quickJsCooldownUntilMs = 0L
  @Volatile private var failedQuickJsHash: String? = null
  @Volatile private var failedQuickJsAtMs: Long = 0L
  @Volatile private var lastObservedPlayerHash: String? = null

  /**
   * InnerTubeX picks one format per ask and has no bitrate ceiling of its own: [maxKbps] only
   * chooses between its smallest and best rungs, and [requireM4a] asks for its best AAC-in-MP4.
   *
   * @return a stream for [videoId], or null when every client InnerTubeX would try is refused or
   *   [skipClients] has ruled it out.
   * @throws com.metrolist.innertubex.extraction.StreamResolveException with a reason when
   *   InnerTubeX exhausted its catalog.
   */
  suspend fun extract(
    videoId: String,
    maxKbps: Int,
    skipClients: Set<String> = emptySet(),
    requireM4a: Boolean = false,
  ): Extracted? {
    val now = SystemClock.elapsedRealtime()
    if (now < quickJsCooldownUntilMs || isCurrentHashQuickJsBlocked()) {
      Timber.tag(TAG).d("Skipping InnerTubeX for $videoId (QuickJS cooldown active)")
      return null
    }
    // Atomic single-flight claim avoids TOCTOU race where two callers pass get() > 0 simultaneously.
    if (!inFlightExtractions.compareAndSet(0, 1)) {
      Timber.tag(TAG).w("Skipping InnerTubeX for $videoId (previous extraction still unwinding)")
      return null
    }
    var handedToAsync = false
    val startMs = SystemClock.elapsedRealtime()
    val deferred =
      try {
        innerTube.cookie = com.music.innertube.YouTube.cookie
        innerTube.visitorData = com.music.innertube.YouTube.visitorData
        val activeLocale = com.music.innertube.YouTube.locale
        innerTube.locale = YouTubeLocale(gl = activeLocale.gl, hl = activeLocale.hl)
        scope.async {
          try {
            extractor.extract(
              videoId = videoId,
              hints =
                ContentHints()
                  .withStreamCapabilities(allowHls = false, allowSabr = false, allowBoundedRange = true),
              excludedClients = excludedFor(videoId) + skipClients,
              audioQuality =
                when {
                  requireM4a -> AudioQuality.MP4
                  maxKbps <= LOW_KBPS -> AudioQuality.LOW
                  maxKbps > 160 -> AudioQuality.HIGH
                  else -> AudioQuality.AUTO
                },
              clientPlaybackNonce = generateClientPlaybackNonce(),
            )
          } finally {
            inFlightExtractions.compareAndSet(1, 0)
          }
        }.also { handedToAsync = true }
      } finally {
        if (!handedToAsync) {
          inFlightExtractions.compareAndSet(1, 0)
        }
      }
    val stream =
      try {
        withTimeoutOrNull(EXTRACT_TIMEOUT_MS) { deferred.await() }
      } finally {
        if (!deferred.isCompleted) deferred.cancel()
      }
    val elapsedMs = SystemClock.elapsedRealtime() - startMs
    if (stream == null) {
      // Do NOT trip the QuickJS cooldown on generic network/5G timeouts — only actual
      // QuickJsException / EJS solve failures (recorded by logger above) poison QuickJS.
      Timber.tag(TAG).w("InnerTubeX timed out or returned null for $videoId after ${elapsedMs}ms")
      return null
    }
    Timber.tag(TAG).d("InnerTubeX extracted $videoId via ${stream.clientName} in ${elapsedMs}ms")
    check(stream.sabrBootstrap == null) { "SABR is not supported by this playback engine" }
    val mime = stream.mimeType.orEmpty()
    val extracted =
      Extracted(
        videoId = videoId,
        url = stream.audioUrl,
        kbps = (stream.bitrate ?: 0) / 1000,
        mimeType =
          if (stream.codecs.isNullOrBlank()) mime else "$mime; codecs=\"${stream.codecs}\"",
        loudnessDb = stream.loudnessDb,
        perceptualLoudnessDb = stream.perceptualLoudnessDb,
        clientName = stream.clientName,
        profileId = stream.profileId,
        headers = stream.headers,
        itag = stream.itag,
        bitrate = stream.bitrate,
        sampleRate = stream.sampleRate,
        contentLength = stream.contentLengthBytes,
      )
    synchronized(mintedLock) {
      minted[extracted.url] = extracted
    }
    return extracted
  }

  /** Headers the media fetch for [url] must carry, when InnerTubeX minted it. */
  fun headersFor(url: String): Map<String, String>? =
    synchronized(mintedLock) { minted[url]?.headers }

  /**
   * Records that googlevideo refused [url] mid-playback.
   *
   * @return the videoId it was minted for, or null when InnerTubeX did not mint it.
   */
  fun onRefused(url: String): String? {
    val refused = synchronized(mintedLock) { minted.remove(url) } ?: return null
    exclude(refused.videoId, refused.profileId)
    // A refused ciphered URL is the signal the remote cipher config may be stale; it has its own
    // cooldown.
    scope.launch { runCatching { cipherService.refreshAfterStreamRejection() } }
    return refused.videoId
  }

  fun exclude(videoId: String, profileId: String) {
    Timber.tag(TAG).w("InnerTubeX: $profileId refused $videoId; skipping it for this track")
    excluded.getOrPut(videoId) { ConcurrentHashMap() }[profileId] =
      SystemClock.elapsedRealtime() + EXCLUDE_MS
  }

  fun onSessionChanged() {
    excluded.clear()
    synchronized(mintedLock) { minted.clear() }
    // A new cookie or visitor means a new player config and PoToken binding.
    if (prefs != null) warm(0)
  }

  private fun excludedFor(videoId: String): Set<String> {
    val entries = excluded[videoId] ?: return emptySet()
    val now = SystemClock.elapsedRealtime()
    entries.entries.removeAll { it.value <= now }
    return entries.keys.toSet()
  }

  private const val PLAYER_CONFIG_URL =
    "https://raw.githubusercontent.com/ZemerTeam/zemer-cipher/master/library/src/main/assets/player_configs.json"
  private const val LOW_KBPS = 64
  private const val EXTRACT_TIMEOUT_MS = 5_000L
  private const val QUICKJS_COOLDOWN_MS = 60 * 1000L
  private const val QUICKJS_HASH_COOLDOWN_MS = 45L * 60L * 1000L
  private const val KEY_FAILED_QUICKJS_HASH = "failed_quickjs_hash"
  private const val KEY_FAILED_QUICKJS_AT_MS = "failed_quickjs_at_ms"
  private val PLAYER_HASH_LOG_REGEX = Regex("""player=([a-zA-Z0-9_-]+)""")
  private const val EXCLUDE_MS = 10 * 60 * 1000L
  private const val MAX_REMEMBERED = 64
  /** Off the cold-start path; the first tap on a track is rarely sooner. */
  private const val WARM_DELAY_MS = 2_000L
  private const val KEPT_PLAYERS = 3
}
