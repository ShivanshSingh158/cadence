package echo.music.iad1tya.echomusic.updater

import android.content.Context
import android.util.Log
import echo.music.iad1tya.net.CadenceHttpClient
import echo.music.iad1tya.net.HttpSafety
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

data class SmartShuffleConfig(
  val halfLifeDays: Double = 14.0,
  val mmrLambda: Float = 0.72f,
  val discoveryRatio: Float = 0.70f,
  val discoveryMin: Float = 0.40f,
  val discoveryMax: Float = 0.85f,
  val interleaveInterval: Int = 3,
  val enableListenBrainzSignals: Boolean = true,
  val enableAdaptiveDiscovery: Boolean = true,
  val enableBeatVibeTieBreaker: Boolean = true,
  val listenBrainzAlgorithm: String =
    "session_based_days_7500_session_300_contribution_5_threshold_10_limit_100_filter_True_skip_30",
)

data class CadenceRemoteConfigData(
  val configVersion: Int = 1,
  val updatedAt: String = "",
  val bannerEnabled: Boolean = false,
  val bannerTitle: String = "",
  val bannerMessage: String = "",
  val bannerActionLabel: String = "",
  val bannerActionUrl: String = CadenceLinks.WEBSITE,
  val minEpisodeDurationSec: Int = 300,
  val maxCreatorEpisodes: Int = 12,
  val preferRealChannelFeed: Boolean = true,
  val enableSpotifyRecommendations: Boolean = true,
  val enableLosslessAddons: Boolean = true,
  val enableKiloTranslation: Boolean = true,
  val enableMixTransitions: Boolean = true,
  val screenOffVolumeKeysDefault: Boolean = false,
  val enableLiveRadio: Boolean = true,
  val enableHearthisMixes: Boolean = true,
  val enableSmartShuffle: Boolean = true,
  val smartShuffle: SmartShuffleConfig = SmartShuffleConfig(),
  val enableMusicBrainz: Boolean = true,
  val enableWikidata: Boolean = true,
  val enableTheAudioDb: Boolean = false,
  val maxHealerLookupsPerRun: Int = 10,
  val requestTimeoutSec: Int = 30,
  val retryDelaysSec: List<Int> = listOf(3, 6, 12, 24),
  val lyricsProviderPriority: List<String> = emptyList(),
  val lyricsDisabledProviders: Set<String> = emptySet(),
  val spotifyHashes: Map<String, String> = emptyMap(),
  val spotifyDisabledOperations: Set<String> = emptySet(),
  val spotifyTotpNuanceUrl: String? = null,
  val youtubeDisabledClients: Set<String> = emptySet(),
  val youtubePipedMirrors: List<String> = emptyList(),
  val appleMusicTokenOverride: String? = null,
  val tidalTokenOverride: String? = null,
  val diagnosticsEnabled: Boolean = true,
  val diagnosticsAutoUploadEnabled: Boolean = true,
  val diagnosticsMaxReportsPerDay: Int = 5,
  val diagnosticsFatalMaxReportsPerDay: Int = 5,
  val diagnosticsNonFatalMaxReportsPerDay: Int = 10,
  val diagnosticsHeartbeatEnabled: Boolean = true,
  val diagnosticsDedupWindowHours: Int = 24,
  val diagnosticsMaxPayloadKb: Int = 20,
  val diagnosticsSampleRate: Double = 1.0,
  val diagnosticsMinVersionCode: Int = 192,
  val syncedFromServer: Boolean = false,
)

/**
 * Lightweight zero-APK OTA configuration client backed by https://cadenceplay.vercel.app/api/config.
 * Instantly delivers updated flags, thresholds, URLs, banners, hashes, and kill-switches with safe
 * defaults, ETag conditional refresh, HTML-challenge protection, and downgrade rejection.
 */
object CadenceRemoteConfig {
  private const val TAG = "CadenceRemoteConfig"
  private const val PREFS = "cadence_remote_config"
  private const val KEY_JSON = "cached_json"
  private const val KEY_ETAG = "cached_etag"
  private const val KEY_SYNCED_MS = "last_synced_ms"
  private const val HASH_EXPIRY_REFRESH_COOLDOWN_MS = 2L * 60L * 1000L
  private const val MAX_REMOTE_CONFIG_BYTES = 512 * 1024

  private val lastHashTriggeredRefreshMs = AtomicLong(0L)

  private val _state = MutableStateFlow(CadenceRemoteConfigData())
  val state: StateFlow<CadenceRemoteConfigData> = _state.asStateFlow()

  val current: CadenceRemoteConfigData
    get() = _state.value

  fun loadCached(context: Context) {
    val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    val raw = sp.getString(KEY_JSON, null) ?: return
    parse(raw, synced = true)?.let { parsed ->
      _state.value = parsed
      applyRuntimeOverrides(
        context = context,
        parsed = parsed,
        source = echo.music.iad1tya.spotify.SpotifyHashProvider.HashSource.CACHED,
      )
    }
  }

  fun lastSyncedMs(context: Context): Long =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_SYNCED_MS, 0L)

  suspend fun refreshOnHashExpired(context: Context, operationName: String): Boolean {
    val now = System.currentTimeMillis()
    val prev = lastHashTriggeredRefreshMs.get()
    if (now - prev < HASH_EXPIRY_REFRESH_COOLDOWN_MS) return false
    if (!lastHashTriggeredRefreshMs.compareAndSet(prev, now)) return false
    Log.i(TAG, "Expedited remote config refresh triggered by expired hash: $operationName")
    return refresh(context, targetOperation = operationName)
  }

  suspend fun refresh(context: Context, targetOperation: String? = null): Boolean =
    withContext(Dispatchers.IO) {
      val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      val savedEtag = sp.getString(KEY_ETAG, null)?.takeIf { it.isNotBlank() }
      try {
        val request =
          Request.Builder()
            .url(CadenceLinks.API_CONFIG)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("Accept", "application/json")
            .apply {
              if (savedEtag != null && targetOperation == null) {
                header("If-None-Match", savedEtag)
              }
            }
            .build()
        CadenceHttpClient.fastMetadata.newCall(request).execute().use { response ->
          val code = response.code
          if (code == 304) {
            sp.edit().putLong(KEY_SYNCED_MS, System.currentTimeMillis()).apply()
            return@withContext true
          }
          if (!response.isSuccessful) return@withContext false
          val raw = response.body?.readUtf8Capped(MAX_REMOTE_CONFIG_BYTES)
            ?: return@withContext false
          if (HttpSafety.classifyBeforeJsonParse(code, response.header("Content-Type"), raw) != null) {
            Log.w(TAG, "Remote config rejected non-JSON/HTML payload (HTTP $code)")
            return@withContext false
          }
          val parsed = parse(raw, synced = true) ?: return@withContext false
          val currentVersion = _state.value.configVersion
          if (_state.value.syncedFromServer && parsed.configVersion < currentVersion) {
            Log.w(TAG, "Rejected configVersion downgrade ${parsed.configVersion} < $currentVersion")
            return@withContext false
          }
          val newEtag = response.header("ETag")?.trim().orEmpty()
          sp.edit()
            .putString(KEY_JSON, raw)
            .putString(KEY_ETAG, newEtag)
            .putLong(KEY_SYNCED_MS, System.currentTimeMillis())
            .apply()
          _state.value = parsed
          applyRuntimeOverrides(
            context = context,
            parsed = parsed,
            source = echo.music.iad1tya.spotify.SpotifyHashProvider.HashSource.REMOTE,
            resetOperationBreaker = targetOperation,
          )
          true
        }
      } catch (e: Exception) {
        Log.w(TAG, "Remote config refresh skipped: ${e.message}")
        false
      }
    }

  internal fun parse(raw: String, synced: Boolean): CadenceRemoteConfigData? =
    try {
      val root = JSONObject(raw)
      val configVersion = root.optInt("configVersion", 1)
      if (configVersion < 1) return null
      val banner = root.optJSONObject("banner")
      val podcasts = root.optJSONObject("podcasts")
      val features = root.optJSONObject("features")
      val metadata = root.optJSONObject("metadata")
      val lyrics = root.optJSONObject("lyrics")
      val spotify = root.optJSONObject("spotify")
      val youtube = root.optJSONObject("youtube")
      val canvas = root.optJSONObject("canvas")
      val network = root.optJSONObject("network")
      val diagnostics = root.optJSONObject("diagnostics")
      val smartShuffleObj = root.optJSONObject("smartShuffle")
      val parsedDiscoveryMin =
        (smartShuffleObj?.optDouble("discoveryMin", 0.40) ?: 0.40).coerceIn(0.20, 0.65).toFloat()
      val parsedDiscoveryMax =
        (smartShuffleObj?.optDouble("discoveryMax", 0.85) ?: 0.85)
          .coerceIn((parsedDiscoveryMin + 0.05).toDouble(), 0.95)
          .toFloat()
      val parsedDiscoveryRatio =
        (smartShuffleObj?.optDouble("discoveryRatio", 0.70) ?: 0.70)
          .toFloat()
          .coerceIn(parsedDiscoveryMin, parsedDiscoveryMax)
      val parsedSmartShuffle =
        SmartShuffleConfig(
          halfLifeDays =
            (smartShuffleObj?.optDouble("halfLifeDays", 14.0) ?: 14.0).coerceIn(3.0, 90.0),
          mmrLambda =
            (smartShuffleObj?.optDouble("mmrLambda", 0.72) ?: 0.72).coerceIn(0.30, 0.95).toFloat(),
          discoveryRatio = parsedDiscoveryRatio,
          discoveryMin = parsedDiscoveryMin,
          discoveryMax = parsedDiscoveryMax,
          interleaveInterval =
            (smartShuffleObj?.optInt("interleaveInterval", 3) ?: 3).coerceIn(2, 6),
          enableListenBrainzSignals =
            smartShuffleObj?.optBoolean("enableListenBrainzSignals", true) ?: true,
          enableAdaptiveDiscovery =
            smartShuffleObj?.optBoolean("enableAdaptiveDiscovery", true) ?: true,
          enableBeatVibeTieBreaker =
            smartShuffleObj?.optBoolean("enableBeatVibeTieBreaker", true) ?: true,
          listenBrainzAlgorithm =
            smartShuffleObj?.optString("listenBrainzAlgorithm")?.trim()?.takeIf { it.isNotBlank() }
              ?: SmartShuffleConfig().listenBrainzAlgorithm,
        )
      val hashesObj = root.optJSONObject("spotifyHashes")
      val parsedHashes =
        if (hashesObj != null) {
          buildMap {
            val keys = hashesObj.keys()
            while (keys.hasNext()) {
              val k = keys.next()
              val v = hashesObj.optString(k).trim().lowercase()
              if (k.isNotBlank() && HttpSafety.isValidSha256Hex(v)) put(k, v)
            }
          }
        } else {
          emptyMap()
        }
      val parsedRetryDelays =
        network?.optJSONArray("retryDelaysSec")?.toStringOrIntList()?.mapNotNull {
          it.toIntOrNull()?.coerceIn(1, 60)
        }?.takeIf { it.isNotEmpty() } ?: listOf(3, 6, 12, 24)
      val parsedLyricsPriority =
        lyrics?.optJSONArray("providerPriority")?.toStringList().orEmpty()
      val parsedLyricsDisabled =
        lyrics?.optJSONArray("disabledProviders")?.toStringList()?.toSet().orEmpty()
      val parsedSpotifyDisabled =
        spotify?.optJSONArray("disableOperations")?.toStringList()?.toSet().orEmpty()
      val parsedTotpUrl =
        spotify?.optString("totpNuanceUrl")?.trim()?.takeIf {
          it.startsWith("https://") &&
            (it.contains("github.com/") || it.contains("githubusercontent.com/") || it.contains("cadenceplay.vercel.app/"))
        }
      val parsedYtDisabled =
        youtube?.optJSONArray("disabledClients")?.toStringList()?.toSet().orEmpty()
      val parsedPipedMirrors =
        youtube?.optJSONArray("pipedMirrors")?.toStringList()
          ?.filter { it.startsWith("https://") }
          .orEmpty()
      val appleTokenOverride =
        canvas?.optString("appleMusicTokenOverride")?.trim()?.takeIf { it.count { c -> c == '.' } == 2 }
      val tidalTokenOverride =
        canvas?.optString("tidalTokenOverride")?.trim()?.takeIf { it.length >= 8 }

      CadenceRemoteConfigData(
        configVersion = configVersion,
        updatedAt = root.optString("updatedAt").trim(),
        bannerEnabled = banner?.optBoolean("enabled", false) ?: false,
        bannerTitle = banner?.optString("title").orEmpty().trim(),
        bannerMessage = banner?.optString("message").orEmpty().trim(),
        bannerActionLabel = banner?.optString("actionLabel").orEmpty().trim(),
        bannerActionUrl =
          banner?.optString("actionUrl")?.takeIf { it.startsWith("https://") }
            ?: CadenceLinks.WEBSITE,
        minEpisodeDurationSec =
          (podcasts?.optInt("minEpisodeDurationSec", 300) ?: 300).coerceIn(60, 1800),
        maxCreatorEpisodes =
          (podcasts?.optInt("maxCreatorEpisodes", 12) ?: 12).coerceIn(4, 30),
        preferRealChannelFeed = podcasts?.optBoolean("preferRealChannelFeed", true) ?: true,
        enableSpotifyRecommendations =
          features?.optBoolean("enableSpotifyRecommendations", true) ?: true,
        enableLosslessAddons = features?.optBoolean("enableLosslessAddons", true) ?: true,
        enableKiloTranslation = features?.optBoolean("enableKiloTranslation", true) ?: true,
        enableMixTransitions = features?.optBoolean("enableMixTransitions", true) ?: true,
        screenOffVolumeKeysDefault =
          features?.optBoolean("screenOffVolumeKeysDefault", false) ?: false,
        enableLiveRadio = features?.optBoolean("enableLiveRadio", true) ?: true,
        enableHearthisMixes = features?.optBoolean("enableHearthisMixes", true) ?: true,
        enableSmartShuffle = features?.optBoolean("enableSmartShuffle", true) ?: true,
        smartShuffle = parsedSmartShuffle,
        enableMusicBrainz = metadata?.optBoolean("enableMusicBrainz", true) ?: true,
        enableWikidata = metadata?.optBoolean("enableWikidata", true) ?: true,
        enableTheAudioDb = metadata?.optBoolean("enableTheAudioDb", false) ?: false,
        maxHealerLookupsPerRun =
          (metadata?.optInt("maxHealerLookupsPerRun", 10) ?: 10).coerceIn(0, 30),
        requestTimeoutSec = (network?.optInt("requestTimeoutSec", 30) ?: 30).coerceIn(10, 60),
        retryDelaysSec = parsedRetryDelays,
        lyricsProviderPriority = parsedLyricsPriority,
        lyricsDisabledProviders = parsedLyricsDisabled,
        spotifyHashes = parsedHashes,
        spotifyDisabledOperations = parsedSpotifyDisabled,
        spotifyTotpNuanceUrl = parsedTotpUrl,
        youtubeDisabledClients = parsedYtDisabled,
        youtubePipedMirrors = parsedPipedMirrors,
        appleMusicTokenOverride = appleTokenOverride,
        tidalTokenOverride = tidalTokenOverride,
        diagnosticsEnabled = diagnostics?.optBoolean("enabled", true) ?: true,
        diagnosticsAutoUploadEnabled = diagnostics?.optBoolean("autoUploadEnabled", true) ?: true,
        diagnosticsMaxReportsPerDay =
          (diagnostics?.optInt("maxReportsPerDay", 5) ?: 5).coerceIn(1, 20),
        diagnosticsFatalMaxReportsPerDay =
          (diagnostics?.optInt("fatalMaxReportsPerDay", 5) ?: 5).coerceIn(1, 20),
        diagnosticsNonFatalMaxReportsPerDay =
          (diagnostics?.optInt("nonFatalMaxReportsPerDay", diagnostics?.optInt("maxReportsPerDay", 10) ?: 10) ?: 10)
            .coerceIn(1, 30),
        diagnosticsHeartbeatEnabled = diagnostics?.optBoolean("heartbeatEnabled", true) ?: true,
        diagnosticsDedupWindowHours =
          (diagnostics?.optInt("dedupWindowHours", 24) ?: 24).coerceIn(1, 168),
        diagnosticsMaxPayloadKb =
          (diagnostics?.optInt("maxPayloadKb", 20) ?: 20).coerceIn(8, 24),
        diagnosticsSampleRate =
          (diagnostics?.optDouble("sampleRate", 1.0) ?: 1.0).coerceIn(0.0, 1.0),
        diagnosticsMinVersionCode =
          (diagnostics?.optInt("minVersionCode", 192) ?: 192).coerceAtLeast(1),
        syncedFromServer = synced,
      )
    } catch (e: Exception) {
      Log.w(TAG, "Failed to parse remote config: ${e.message}")
      null
    }

  private fun JSONArray.toStringList(): List<String> = buildList {
    for (i in 0 until length()) {
      val s = optString(i).trim()
      if (s.isNotBlank()) add(s)
    }
  }

  private fun JSONArray.toStringOrIntList(): List<String> = buildList {
    for (i in 0 until length()) {
      val s = optString(i).trim()
      if (s.isNotBlank()) add(s)
    }
  }

  private fun applyRuntimeOverrides(
    context: Context,
    parsed: CadenceRemoteConfigData,
    source: echo.music.iad1tya.spotify.SpotifyHashProvider.HashSource,
    resetOperationBreaker: String? = null,
  ) {
    if (parsed.spotifyHashes.isNotEmpty()) {
      val entries =
        parsed.spotifyHashes.mapValues { (_, hash) ->
          echo.music.iad1tya.spotify.SpotifyHashProvider.RemoteHashEntry(hash = hash)
        }
      val result =
        runCatching {
          echo.music.iad1tya.spotify.SpotifyHashProvider.updateHashes(entries, source)
        }.getOrNull()
      if (result != null && result.updated > 0) {
        val cb = com.music.echo.spotify.RecommendationCircuitBreaker(context)
        if (resetOperationBreaker != null) {
          val ep =
            when (resetOperationBreaker) {
              "home" -> com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_HOME_GQL
              "browseAll" -> com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_ALL
              "browsePage" -> com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_PAGE
              else -> null
            }
          if (ep != null) cb.reset(ep)
        } else {
          cb.reset(com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_HOME_GQL)
          cb.reset(com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_ALL)
          cb.reset(com.music.echo.spotify.RecommendationCircuitBreaker.ENDPOINT_BROWSE_PAGE)
        }
      }
    }
    echo.music.iad1tya.spotify.Spotify.disabledOperations = parsed.spotifyDisabledOperations
    echo.music.iad1tya.spotify.SpotifyAuth.nuanceUrlOverride = parsed.spotifyTotpNuanceUrl
    echo.music.iad1tya.canvas.AppleMusicTokenProvider.tokenOverride = parsed.appleMusicTokenOverride
    echo.music.iad1tya.canvas.TidalCanvasProvider.tokenOverride = parsed.tidalTokenOverride
  }
}
