package echo.music.iad1tya.utils

import android.content.Context
import android.os.Build
import com.music.echo.spotify.SpotifyTwoWaySyncManager
import com.music.innertube.YouTube
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.utils.cipher.CipherDeobfuscator
import echo.music.iad1tya.utils.cipher.PlayerJsFetcher
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class DiagnosticKind {
  CRASH,
  ANR,
  NATIVE_CRASH,
  OS_KILL,
  NON_FATAL,
  SILENT_ANOMALY,
  PLAYBACK_ERROR,
  UPDATE_ERROR,
  BACKUP_ERROR,
  DOWNLOAD_ERROR,
  USER_REPORT,
}

enum class DiagnosticSeverity {
  FATAL,
  ERROR,
  WARN,
}

enum class DiagnosticCategory {
  NETWORK,
  TIMEOUT,
  AUTH,
  HTTP_4XX,
  HTTP_5XX,
  SCHEMA_DRIFT,
  STORAGE,
  INTEGRITY,
  OS_LIFECYCLE,
  CRASH,
  OTHER,
}

data class DiagnosticPayload(
  val fingerprint: String,
  val kind: DiagnosticKind,
  val severity: DiagnosticSeverity,
  val category: DiagnosticCategory,
  val jsonString: String,
  val previewSummary: String,
) {
  val sizeBytes: Int get() = jsonString.toByteArray(Charsets.UTF_8).size
}

/**
 * Thread-safe ring buffer of the last 150 redacted playback/network diagnostics (<= 30 KB).
 * Delegates all redaction to [SecretRedactor].
 */
object DiagnosticErrorLog {
  private const val MAX_ENTRIES = 150
  private const val MAX_TOTAL_CHARS = 30_000
  private val lock = Any()
  private val entries = ArrayDeque<String>(MAX_ENTRIES)
  private val structured = ArrayDeque<DiagnosticBreadcrumb>(MAX_ENTRIES)
  private var totalChars = 0

  private val timeFormat =
    ThreadLocal.withInitial {
      SimpleDateFormat("HH:mm:ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
    }

  fun record(tag: String, summary: String, throwable: Throwable? = null) {
    val category = classifyThrowable(throwable, summary)
    val level = if (throwable != null) "E" else "W"
    recordEvent(
      tag = tag,
      summary = summary,
      level = level,
      category = category,
      throwable = throwable,
    )
  }

  fun recordEvent(
    tag: String,
    summary: String,
    level: String = "W",
    category: DiagnosticCategory = DiagnosticCategory.OTHER,
    host: String? = null,
    httpStatus: Int? = null,
    elapsedMs: Long? = null,
    throwable: Throwable? = null,
  ) {
    val ts = timeFormat.get()?.format(Date()) ?: "00:00:00"
    val cleanSummary = redact(summary).take(220)
    val cleanHost = host?.let { SecretRedactor.redactHost(it) }?.take(80)
      ?.takeIf { !it.contains("[REDACTED_HOST]") }
      ?: host?.substringBefore('?')?.substringBefore('/')?.take(80)
    val errPart =
      throwable?.let { t ->
        " | ${SecretRedactor.formatThrowableSummary(t, maxFrames = 3, maxMsgLen = 120)}"
      }.orEmpty()
    val line = "[$ts] $tag: $cleanSummary$errPart"
    val crumb =
      DiagnosticBreadcrumb(
        ts = ts,
        level = level,
        category = category.name,
        tag = tag.take(40),
        msg = (cleanSummary + errPart).take(220),
        host = cleanHost,
        httpStatus = httpStatus,
        elapsedMs = elapsedMs,
      )
    synchronized(lock) {
      while (entries.size >= MAX_ENTRIES || (totalChars + line.length > MAX_TOTAL_CHARS && entries.isNotEmpty())) {
        totalChars -= entries.removeFirst().length
      }
      entries.addLast(line)
      totalChars += line.length
      if (structured.size >= MAX_ENTRIES) {
        structured.removeFirst()
      }
      structured.addLast(crumb)
    }
  }

  fun classifyThrowable(throwable: Throwable?, summary: String = ""): DiagnosticCategory {
    val s = summary.lowercase()
    return when {
      throwable is java.net.SocketTimeoutException || s.contains("timeout") -> DiagnosticCategory.TIMEOUT
      throwable is java.net.UnknownHostException ||
        throwable is java.net.SocketException ||
        throwable is javax.net.ssl.SSLException ||
        s.contains("offline") ||
        s.contains("network") -> DiagnosticCategory.NETWORK
      throwable is java.io.IOException && (s.contains("enospc") || s.contains("space") || s.contains("backup") || s.contains("restore")) ->
        DiagnosticCategory.STORAGE
      throwable is SecurityException || s.contains("401") || s.contains("login_required") || s.contains("auth") ->
        DiagnosticCategory.AUTH
      s.contains("429") || s.contains("403") || s.contains("404") -> DiagnosticCategory.HTTP_4XX
      s.contains("500") || s.contains("502") || s.contains("503") || s.contains("504") -> DiagnosticCategory.HTTP_5XX
      s.contains("persistedquerynotfound") || s.contains("schema") || s.contains("json") ->
        DiagnosticCategory.SCHEMA_DRIFT
      s.contains("sha256") || s.contains("checksum") || s.contains("patch") || s.contains("signature") ->
        DiagnosticCategory.INTEGRITY
      s.contains("foregroundservice") || s.contains("wakelock") -> DiagnosticCategory.OS_LIFECYCLE
      else -> DiagnosticCategory.OTHER
    }
  }

  fun snapshotNewestFirst(): List<String> =
    synchronized(lock) { entries.toList().asReversed() }

  fun snapshotBreadcrumbs(limit: Int = 50): List<DiagnosticBreadcrumb> =
    synchronized(lock) { structured.toList().takeLast(limit) }

  fun flushBreadcrumbs(context: Context) {
    val snap = synchronized(lock) { structured.toList() }
    if (snap.isNotEmpty()) {
      DiagnosticStore.persistBreadcrumbs(context, snap)
    }
  }

  internal fun redact(input: String): String = SecretRedactor.redact(input)
}

/**
 * Release-safe Timber tree that records WARN/ERROR diagnostics into [DiagnosticErrorLog]
 * with automatic token/cookie/URL/email redaction (zero stdout spam, zero external SDKs).
 */
class ReleaseDiagnosticTree : timber.log.Timber.Tree() {
  override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
    if (priority < android.util.Log.WARN) return
    val level = if (priority >= android.util.Log.ERROR) "E" else "W"
    DiagnosticErrorLog.record("${tag ?: "Cadence"}[$level]", message, t)
  }
}

/**
 * Builds a minimal, privacy-safe plain-text debug report for Settings -> Advanced.
 * Explicitly NEVER reads or exports cookies, tokens, emails, account names, or proxy credentials.
 */
object DebugReportBuilder {

  suspend fun build(context: Context): String =
    withContext(Dispatchers.IO) {
      val appContext = context.applicationContext
      val prefs = runCatching { appContext.dataStore.data.first() }.getOrNull()

      val isoNow =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
          .apply { timeZone = TimeZone.getTimeZone("UTC") }
          .format(Date())

      val runtime = Runtime.getRuntime()
      val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
      val maxMb = runtime.maxMemory() / (1024 * 1024)

      val ytSignedIn = !YouTube.cookie.isNullOrBlank()
      val ytPremiumStatus =
        when {
          !ytSignedIn -> "UNKNOWN (signed out)"
          YTPlayerUtils.isYtPremiumActive() -> "PREMIUM"
          else -> "FREE"
        }
      val spotifyConnected = runCatching { !prefs?.get(SpotifySpDcKey).isNullOrBlank() }.getOrDefault(false)
      val spotifySync = SpotifyTwoWaySyncManager.syncStatus.value.name
      val playbackEngine = YTPlayerUtils.playbackEngine.name
      val lastCipherHash = CipherDeobfuscator.lastUsedPlayerHash ?: "none"

      val cachePrefs = appContext.getSharedPreferences("cadence_cache_meta", Context.MODE_PRIVATE)
      val playerCacheVersion = cachePrefs.getInt("player_cache_version", -1)

      val mediaStoreDir = dirStats(File(appContext.filesDir, "media_store"))
      val legacyExoDir = dirStats(File(appContext.filesDir, "exoplayer"))
      val legacyDlDir = dirStats(File(appContext.filesDir, "download"))
      val pinnedCount = echo.music.iad1tya.di.AppModule.playerCacheEvictor?.pinnedKeys?.size ?: 0
      val coilDir = dirStats(File(appContext.cacheDir, "coil"))
      val cipherDir = dirStats(File(appContext.filesDir, "cipher_cache"))
      val itxDir = dirStats(File(appContext.filesDir, "innertubex_players"))
      val cipherInfo = runCatching { PlayerJsFetcher.getCacheInfo() }.getOrDefault(emptyMap())
      val cipherAgeHours =
        (cipherInfo["ageMs"] as? Long)?.let { "${it / (1000L * 60L * 60L)}h" } ?: "n/a"

      val offlineState = echo.music.iad1tya.utils.OfflineModeController.state.value
      val dataSaver = runCatching { prefs?.get(echo.music.iad1tya.constants.DataSaverEnabledKey) ?: false }.getOrDefault(false)
      val audioOffload = runCatching { prefs?.get(echo.music.iad1tya.constants.AudioOffload) ?: false }.getOrDefault(false)
      val webViewVer =
        runCatching {
          android.webkit.WebView.getCurrentWebViewPackage()?.let { "${it.packageName} ${it.versionName}" }
        }.getOrNull() ?: "unknown"
      val saavnCdSec = echo.music.iad1tya.data.sources.extra.ExtraAudioSources.saavnCooldownRemainingMs() / 1000L
      val pipedCdSec = YTPlayerUtils.pipedCooldownRemainingMs() / 1000L
      val qjsCdSec = InnerTubeXResolver.quickJsCooldownRemainingMs() / 1000L
      val qjsBadHash = InnerTubeXResolver.failedQuickJsHash() ?: "none"
      val service = echo.music.iad1tya.playback.MusicService.currentInstance()
      val addonRlCdSec = (service?.addonRateLimitRemainingMs() ?: 0L) / 1000L
      val addonStallCdSec = (service?.addonStallCooldownRemainingMs() ?: 0L) / 1000L

      val errors = DiagnosticErrorLog.snapshotNewestFirst()
      val freeRamMb =
        runCatching {
          val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
          val info = android.app.ActivityManager.MemoryInfo()
          am?.getMemoryInfo(info)
          "${info.availMem / (1024 * 1024)}MB / ${info.totalMem / (1024 * 1024)}MB (lowMem=${info.lowMemory})"
        }.getOrDefault("n/a")
      val freeDiskFilesMb =
        runCatching { "${android.os.StatFs(appContext.filesDir.absolutePath).availableBytes / (1024 * 1024)}MB" }
          .getOrDefault("n/a")
      val freeDiskCacheMb =
        runCatching { "${android.os.StatFs(appContext.cacheDir.absolutePath).availableBytes / (1024 * 1024)}MB" }
          .getOrDefault("n/a")
      val netInfo =
        runCatching {
          val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
          val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
          val vpn = caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
          val validated = caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
          "vpn=$vpn validated=$validated"
        }.getOrDefault("n/a")
      val lastCrash = CrashHandler.readLastCrashReport(appContext)

      buildString {
        appendLine("Cadence Music Debug Report")
        appendLine("==========================")
        appendLine("Generated: $isoNow")
        appendLine("App: ${BuildConfig.VERSION_NAME} (versionCode=${BuildConfig.VERSION_CODE}, type=${BuildConfig.BUILD_TYPE}, arch=${BuildConfig.ARCHITECTURE})")
        appendLine("Package: ${appContext.packageName}")
        appendLine("Device: ${Build.MANUFACTURER} / ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
        appendLine("WebView: $webViewVer")
        appendLine("Locale: ${Locale.getDefault().toLanguageTag()} | Heap used/max: ${usedMb}MB / ${maxMb}MB")
        appendLine("FreeRAM: $freeRamMb | FreeDisk files/cache: $freeDiskFilesMb / $freeDiskCacheMb")
        appendLine()
        appendLine("Network & Policy")
        appendLine("----------------")
        appendLine("ipVersion: ${YouTube.ipVersion.name} | proxyConfigured: ${YouTube.proxy != null}")
        appendLine("connectivity: ${offlineState.connectivity.name} | isWifi: ${offlineState.isWifi} | $netInfo | manualOffline: ${offlineState.manualOfflineMode}")
        appendLine("dataSaver: $dataSaver | audioOffload: $audioOffload")
        appendLine("lastProbe: http=${YTPlayerUtils.lastHttpStatus} host=${YTPlayerUtils.lastProbeHost.ifBlank { "none" }}")
        appendLine()
        appendLine("Cooldowns & Circuit Breakers")
        appendLine("----------------------------")
        appendLine("saavnCooldown: ${saavnCdSec}s | pipedCooldown: ${pipedCdSec}s")
        appendLine("quickJsCooldown: ${qjsCdSec}s (blockedHash=$qjsBadHash)")
        appendLine("addonRateLimitCooldown: ${addonRlCdSec}s | addonStallCooldown: ${addonStallCdSec}s")
        appendLine()
        appendLine("Playback & Account Status (Redacted)")
        appendLine("------------------------------------")
        appendLine("ytSignedIn: $ytSignedIn")
        appendLine("ytPremiumStatus: $ytPremiumStatus")
        appendLine("spotifyConnected: $spotifyConnected")
        appendLine("spotifySyncStatus: $spotifySync")
        // Redacted podcast sync diagnostics (strictly zero cookies, tokens, or emails)
        runCatching {
          val pDiag = echo.music.iad1tya.viewmodels.PodcastsViewModel.lastDiagnostics
          val podJson =
            JSONObject()
              .put("authState", pDiag.authState)
              .put("cookiePresent", !YouTube.cookie.isNullOrBlank())
              .put("dataSyncIdPresent", !YouTube.dataSyncId.isNullOrBlank())
              .put("originUsed", com.music.innertube.models.YouTubeClient.ORIGIN_YOUTUBE)
              .put("gl", YouTube.locale.gl)
              .put("hl", YouTube.locale.hl)
              .put("regionSource", echo.music.iad1tya.App.lastRegionSource)
              .put("feChannelsStatus", pDiag.feChannelsStatus ?: -1)
              .put("feChannelsCount", pDiag.feChannelsCount)
              .put("feSubsStatus", pDiag.feSubsStatus ?: -1)
              .put("feSubsCount", pDiag.feSubsCount)
              .put("uulfOk", pDiag.uulfOk)
              .put("uulfTimeout", pDiag.uulfTimeout)
              .put("tier1Count", pDiag.tier1Count)
              .put("tier2Count", pDiag.tier2Count)
              .put("tier3Count", pDiag.tier3Count)
              .put("filteredByPurity", pDiag.filteredByPurity)
              .put("filteredByTopic", pDiag.filteredByTopic)
              .put("filteredByHidden", pDiag.filteredByHidden)
              .put("cacheAccountMatch", pDiag.cacheAccountMatch)
              .put("queuePending", echo.music.iad1tya.spotify.LibrarySyncQueue.countStatic(context))
              .put("queueFailed", echo.music.iad1tya.spotify.LibrarySyncQueue.failedCountStatic(context))
              .put("elapsedMs", pDiag.elapsedMs)
          appendLine("podcastSyncDiagnostics: $podJson")
        }
        val streamMetrics = echo.music.iad1tya.playback.StreamingTelemetry.snapshot()
        appendLine("playbackEngine: $playbackEngine")
        appendLine("lastCipherPlayerHash: $lastCipherHash")
        appendLine("measuredBandwidthKbps: ${streamMetrics.measuredBandwidthKbps} | selectedQuality: ${streamMetrics.selectedQuality}")
        appendLine("bufferAheadMs: ${streamMetrics.bufferAheadMs} | cacheHitRatio: ${String.format(Locale.US, "%.2f", streamMetrics.cacheHitRatio)}")
        appendLine("rebuffers: ${streamMetrics.rebufferCount} (${streamMetrics.rebufferTotalMs}ms) | sourceSwitches: ${streamMetrics.sourceSwitchCount} | audioOnlyRescues: ${streamMetrics.audioOnlyRescueCount} | chunkRetries: ${streamMetrics.chunkRetryCount}")
        appendLine()
        appendLine("Cache Health & Sizes")
        appendLine("--------------------")
        appendLine("player_cache_version: $playerCacheVersion")
        appendLine("media_store (unified): ${formatMb(mediaStoreDir.first)} MB (files=${mediaStoreDir.second}, pinnedIds=$pinnedCount)")
        appendLine("legacy exoplayer/download: ${formatMb(legacyExoDir.first)} MB / ${formatMb(legacyDlDir.first)} MB")
        appendLine("coil (imageCache): ${formatMb(coilDir.first)} MB (files=${coilDir.second})")
        appendLine("cipher_cache: ${formatMb(cipherDir.first)} MB (hash=${cipherInfo["hash"] ?: "n/a"}, age=$cipherAgeHours)")
        appendLine("innertubex_players: ${formatMb(itxDir.first)} MB (files=${itxDir.second})")
        if (lastCrash != null) {
          appendLine()
          appendLine("Last Persisted Crash (truncated, redacted)")
          appendLine("------------------------------------------")
          appendLine(SecretRedactor.redact(lastCrash).take(1_500))
        }
        appendLine()
        appendLine("Last ${errors.size} Playback / Network Errors (newest first, redacted)")
        appendLine("----------------------------------------------------------")
        if (errors.isEmpty()) {
          appendLine("(none recorded in this session)")
        } else {
          errors.forEach { appendLine(it) }
        }
      }
    }

  private fun dirStats(dir: File): Pair<Long, Int> {
    if (!dir.exists()) return 0L to 0
    var bytes = 0L
    var count = 0
    runCatching {
      dir.walkTopDown().forEach { f ->
        if (f.isFile) {
          bytes += f.length()
          count++
        }
      }
    }
    return bytes to count
  }

  private fun formatMb(bytes: Long): String =
    String.format(Locale.US, "%.1f", bytes / (1024.0 * 1024.0))

  /**
   * Cross-version stable v2 fingerprint (omits versionCode so regressions reopen & group cleanly).
   * Strips line number suffixes from app frames so unrelated edits don't split identical bugs.
   */
  fun computeFingerprint(
    category: DiagnosticCategory,
    exceptionClass: String,
    topFrame: String,
  ): String {
    val stableFrame =
      topFrame
        .substringBefore(':')
        .replace(Regex("""\u0024\u0024ExternalSyntheticLambda\d+"""), "lambda")
        .replace(Regex("""\u0024r8\u0024lambda\u0024[A-Za-z0-9_-]+"""), "lambda")
    val seed = "v2|${category.name}|$exceptionClass|$stableFrame"
    val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
    return digest.take(8).joinToString("") { "%02x".format(it) }
  }

  /**
   * Builds a compact, strictly redacted structured JSON payload (`<= maxPayloadBytes`)
   * safe for opt-in transmission to `/api/report` and cross-process `:crash` persistence.
   */
  fun buildStructuredPayload(
    context: Context,
    kind: DiagnosticKind,
    severity: DiagnosticSeverity,
    category: DiagnosticCategory,
    throwable: Throwable? = null,
    userNote: String? = null,
    breadcrumbsOverride: List<DiagnosticBreadcrumb>? = null,
    exitInfo: JSONObject? = null,
    summaryOverride: String? = null,
    suppressedCount: Int = 0,
    maxPayloadBytes: Int = 20 * 1024,
  ): DiagnosticPayload {
    val appContext = context.applicationContext
    val isoNow =
      SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date())

    val rt = Runtime.getRuntime()
    val maxHeapMb = rt.maxMemory() / (1024 * 1024)
    val usedHeapMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
    val freeRamMb =
      runCatching {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        info.availMem / (1024 * 1024)
      }.getOrDefault(-1L)
    val freeDiskMb =
      runCatching { android.os.StatFs(appContext.filesDir.absolutePath).availableBytes / (1024 * 1024) }
        .getOrDefault(-1L)

    var netTransport = "NONE"
    var netUnderlying = "NONE"
    var netValidated = false
    runCatching {
      val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
      val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
      if (caps != null) {
        netValidated = caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        netUnderlying =
          when {
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELLULAR"
            caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
            else -> "OTHER"
          }
        netTransport =
          if (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)) "VPN"
          else netUnderlying
      }
    }

    val liveService = runCatching { echo.music.iad1tya.playback.MusicService.currentInstance() }.getOrNull()
    val trace = liveService?.activeStreamTrace?.value
    val cooldownsObj =
      JSONObject()
        .put("saavnSec", runCatching { echo.music.iad1tya.data.sources.extra.ExtraAudioSources.saavnCooldownRemainingMs() / 1000L }.getOrDefault(0L))
        .put("pipedSec", runCatching { YTPlayerUtils.pipedCooldownRemainingMs() / 1000L }.getOrDefault(0L))
        .put("quickJsSec", runCatching { InnerTubeXResolver.quickJsCooldownRemainingMs() / 1000L }.getOrDefault(0L))
        .put("addonRlSec", (liveService?.addonRateLimitRemainingMs() ?: 0L) / 1000L)
        .put("addonStallSec", (liveService?.addonStallCooldownRemainingMs() ?: 0L) / 1000L)
    val streamMetrics = echo.music.iad1tya.playback.StreamingTelemetry.snapshot()
    val traceObj =
      JSONObject()
        .put("activeSource", trace?.activeSource ?: liveService?.activeTrackSourceSnapshot ?: "idle")
        .put("mimeType", trace?.mimeType.orEmpty())
        .put("bitrate", trace?.bitrate ?: 0)
        .put("itag", trace?.itag ?: 0)
        .put("cacheState", trace?.cacheState ?: "UNKNOWN")
        .put("elapsedMs", trace?.totalElapsedMs ?: 0L)
        .put("loudnessDb", trace?.loudnessDb ?: JSONObject.NULL)
        .put("failedQjsHash", runCatching { InnerTubeXResolver.failedQuickJsHash() ?: "none" }.getOrDefault("none"))
        .put("measuredBandwidthKbps", streamMetrics.measuredBandwidthKbps)
        .put("selectedQuality", streamMetrics.selectedQuality)
        .put("bufferAheadMs", streamMetrics.bufferAheadMs)
        .put("cacheHitRatio", streamMetrics.cacheHitRatio)
        .put("rebufferCount", streamMetrics.rebufferCount)
        .put("rebufferTotalMs", streamMetrics.rebufferTotalMs)
        .put("sourceSwitchCount", streamMetrics.sourceSwitchCount)
        .put("audioOnlyRescue", streamMetrics.audioOnlyRescueCount)
        .put("chunkRetryCount", streamMetrics.chunkRetryCount)
        .put(
          "fallbackChain",
          JSONArray().apply {
            trace?.fallbackChain?.take(8)?.forEach { put(SecretRedactor.redact(it).take(80)) }
          },
        )

    val offlineState = runCatching { OfflineModeController.state.value }.getOrNull()
    val ytSignedIn = runCatching { !YouTube.cookie.isNullOrBlank() }.getOrDefault(false)
    val ytPremium =
      runCatching {
        when {
          !ytSignedIn -> "UNKNOWN"
          YTPlayerUtils.isYtPremiumActive() -> "PREMIUM"
          else -> "FREE"
        }
      }.getOrDefault("UNKNOWN")
    val playbackEngine = runCatching { YTPlayerUtils.playbackEngine.name }.getOrDefault("unknown")
    val lastCipherHash = runCatching { CipherDeobfuscator.lastUsedPlayerHash ?: "none" }.getOrDefault("none")
    val ipVersion = runCatching { YouTube.ipVersion.name }.getOrDefault("AUTO")
    val proxyEnabled = runCatching { YouTube.proxy != null }.getOrDefault(false)

    val errClass = throwable?.javaClass?.simpleName ?: kind.name
    val errMsg =
      (summaryOverride ?: throwable?.message)
        ?.let { SecretRedactor.redact(it).take(240) }
        .orEmpty()
    val topFramesList =
      throwable?.stackTrace
        ?.take(25)
        ?.map { "${it.className}.${it.methodName}:${it.lineNumber}" }
        .orEmpty()
    val primaryFrame =
      throwable?.stackTrace
        ?.firstOrNull {
          it.className.startsWith("echo.music.") || it.className.startsWith("com.music.")
        }
        ?.let { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
        ?: topFramesList.firstOrNull()?.substringAfterLast('.')
        ?: kind.name
    val causeChain = JSONArray()
    if (throwable != null) {
      val visited = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Throwable, Boolean>())
      var cur: Throwable? = throwable.cause
      var depth = 0
      while (cur != null && visited.add(cur) && depth < 5) {
        causeChain.put("${cur.javaClass.simpleName}: ${cur.message?.let { SecretRedactor.redact(it).take(140) }.orEmpty()}")
        cur = cur.cause
        depth++
      }
    }

    val fingerprint = computeFingerprint(category, errClass, primaryFrame)
    val installId = runCatching { DiagnosticStore.getOrCreateInstallId(appContext) }.getOrDefault("anon")
    val cleanNote = userNote?.trim()?.takeIf { it.isNotEmpty() }?.let { SecretRedactor.redact(it).take(280) }
    val crumbs =
      (breadcrumbsOverride ?: DiagnosticErrorLog.snapshotBreadcrumbs(50)
        .ifEmpty { DiagnosticStore.readBreadcrumbs(appContext, 50) })
        .takeLast(50)
        .toMutableList()

    fun assemble(currentCrumbs: List<DiagnosticBreadcrumb>, frameLimit: Int): JSONObject {
      val framesArr = JSONArray()
      topFramesList.take(frameLimit).forEach { framesArr.put(it) }
      val crumbArr = JSONArray()
      currentCrumbs.forEach { crumbArr.put(it.toJson()) }
      val dataSaverOn =
        runCatching {
          val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
            cm?.restrictBackgroundStatus == android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        }.getOrDefault(false)
      return JSONObject()
        .put("schemaVersion", 2)
        .put("fingerprintVersion", 2)
        .put("installId", installId)
        .put("fingerprint", fingerprint)
        .put("timestamp", isoNow)
        .put("kind", kind.name)
        .put("severity", severity.name)
        .put("category", category.name)
        .put("title", "$errClass @ $primaryFrame".take(120))
        .apply {
          if (suppressedCount > 0) put("suppressedCount", suppressedCount)
          if (exitInfo != null) put("exitInfo", exitInfo)
        }
        .put(
          "app",
          JSONObject()
            .put("versionName", BuildConfig.VERSION_NAME)
            .put("versionCode", BuildConfig.VERSION_CODE)
            .put("arch", BuildConfig.ARCHITECTURE)
            .put("flavor", BuildConfig.FLAVOR)
            .put("buildType", BuildConfig.BUILD_TYPE)
            .put("package", appContext.packageName),
        )
        .put(
          "device",
          JSONObject()
            .put("manufacturer", Build.MANUFACTURER)
            .put("model", Build.MODEL)
            .put("androidRelease", Build.VERSION.RELEASE)
            .put("sdkInt", Build.VERSION.SDK_INT)
            .put("usedHeapMb", usedHeapMb)
            .put("maxRamMb", maxHeapMb)
            .put("freeRamMb", freeRamMb)
            .put("freeDiskMb", freeDiskMb),
        )
        .put(
          "network",
          JSONObject()
            .put("transport", netTransport)
            .put("underlying", netUnderlying)
            .put("validated", netValidated)
            .put("ipVersion", ipVersion)
            .put("proxyEnabled", proxyEnabled)
            .put("offlineMode", offlineState?.manualOfflineMode ?: false)
            .put("dataSaver", dataSaverOn)
            .put("lastHttpStatus", runCatching { YTPlayerUtils.lastHttpStatus }.getOrDefault(0))
            .put("lastProbeHost", runCatching {
              val rawHost = YTPlayerUtils.lastProbeHost.trim().lowercase()
              val allowed = rawHost.isEmpty() || rawHost.endsWith("youtube.com") || rawHost.endsWith("googlevideo.com") || rawHost.endsWith("ytimg.com") || rawHost.endsWith("googleapis.com")
              if (allowed) SecretRedactor.redact(rawHost).take(80) else "[EXTERNAL_HOST]"
            }.getOrDefault("")),
        )
        .put(
          "playback",
          JSONObject()
            .put("ytSignedIn", ytSignedIn)
            .put("ytPremium", ytPremium)
            .put("engine", playbackEngine)
            .put("lastCipherHash", lastCipherHash)
            .put("cooldowns", cooldownsObj)
            .put("streamTrace", traceObj),
        )
        .put(
          "error",
          JSONObject()
            .put("class", errClass)
            .put("message", errMsg)
            .put("causeChain", causeChain)
            .put("topFrames", framesArr),
        )
        .put("breadcrumbs", crumbArr)
        .apply {
          if (cleanNote != null) put("userNote", cleanNote)
        }
    }

    var frameLimit = 25
    var payloadObj = assemble(crumbs, frameLimit)
    var serialized = payloadObj.toString()
    while (serialized.toByteArray(Charsets.UTF_8).size > maxPayloadBytes && crumbs.isNotEmpty()) {
      crumbs.removeAt(0)
      payloadObj = assemble(crumbs, frameLimit)
      serialized = payloadObj.toString()
    }
    if (serialized.toByteArray(Charsets.UTF_8).size > maxPayloadBytes) {
      frameLimit = 8
      serialized = assemble(emptyList(), frameLimit).toString()
    }

    val preview =
      "App ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT}) · Net: $netTransport (validated=$netValidated) · ${crumbs.size} redacted events"

    return DiagnosticPayload(
      fingerprint = fingerprint,
      kind = kind,
      severity = severity,
      category = category,
      jsonString = serialized,
      previewSummary = preview,
    )
  }
}
