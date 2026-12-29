/** Metrolist Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package echo.music.iad1tya.utils

import android.net.ConnectivityManager
import android.net.Uri
import com.music.innertube.NewPipeExtractor
import com.music.innertube.YouTube
import com.music.innertube.models.YouTubeClient
import com.music.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_43_32
import com.music.innertube.models.YouTubeClient.Companion.ANDROID_VR_1_65_10
import com.music.innertube.models.YouTubeClient.Companion.IOS
import com.music.innertube.models.YouTubeClient.Companion.IPADOS
import com.music.innertube.models.YouTubeClient.Companion.MOBILE
import com.music.innertube.models.YouTubeClient.Companion.TVHTML5
import com.music.innertube.models.YouTubeClient.Companion.VISIONOS
import com.music.innertube.models.YouTubeClient.Companion.WEB_CREATOR
import com.music.innertube.models.YouTubeClient.Companion.WEB_REMIX
import com.music.innertube.models.response.PlayerResponse
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.utils.YTPlayerUtils.MAIN_CLIENT
import echo.music.iad1tya.utils.YTPlayerUtils.STREAM_FALLBACK_CLIENTS
import echo.music.iad1tya.utils.YTPlayerUtils.validateStatus
import echo.music.iad1tya.utils.cipher.CipherDeobfuscator
import echo.music.iad1tya.utils.potoken.PoTokenGenerator
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import timber.log.Timber

object YTPlayerUtils {
  private val extractionMutex = Mutex()
  private const val logTag = "YTPlayerUtils"
  private const val TAG = "YTPlayerUtils"

  /**
   * Which stream resolution engine to prefer.
   * - POTOKEN: Use Meld's PoToken + CipherDeobfuscator (default, most reliable)
   * - BRAVEPIPE: Use NewPipeExtractor (BravePipe) as primary
   * - AUTO: Try PoToken first, fall back to BravePipe automatically
   */
  @Volatile var forceOpusEnabled: Boolean = false

  // Auto-detection of YouTube Music Premium (itag 774 Opus 256 / 141 AAC 256 / >= 240 kbps)
  enum class YtPremiumStatus {
    SIGNED_OUT,
    UNKNOWN,
    CHECKING,
    PREMIUM,
    FREE,
  }

  private const val PREMIUM_PREFS = "yt_premium_status"
  private const val KEY_PIPED_COOLDOWN_UNTIL_MS = "piped_cooldown_until_ms"
  private const val KEY_PIPED_COOLDOWN_SET_AT_MS = "piped_cooldown_set_at_ms"
  private const val PIPED_COOLDOWN_MS = 3L * 60L * 1000L
  private val PIPED_INSTANCES =
    listOf(
      "https://pipedapi.kavin.rocks",
      "https://pipedapi.adminforge.de",
      "https://piped-api.privacy.com.de",
    )
  @Volatile private var pipedCooldownSetAtMs: Long = 0L
  @Volatile var onVisitorDataRefreshed: ((String) -> Unit)? = null
  @Volatile var lastHttpStatus: Int = 0
  @Volatile var lastProbeHost: String = ""
  private val newPipeDispatcher = Dispatchers.IO.limitedParallelism(2)
  private val refreshScope =
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

  fun pipedCooldownRemainingMs(now: Long = System.currentTimeMillis()): Long {
    val setAt = pipedCooldownSetAtMs
    if (setAt <= 0L) return 0L
    if (!echo.music.iad1tya.utils.cipher.PlayerConfigStore.withinWindow(now, setAt, PIPED_COOLDOWN_MS)) {
      return 0L
    }
    return (PIPED_COOLDOWN_MS - (now - setAt)).coerceAtLeast(0L)
  }
  private const val KEY_PREMIUM_ACTIVE = "is_premium_active"
  private const val KEY_ACCOUNT_MENU_PREMIUM = "account_menu_premium"
  private const val KEY_PREMIUM_CHECKED_MS = "last_checked_ms"
  private const val KEY_LAST_HIGH_TIER_MS = "last_high_tier_ms"
  private const val KEY_PREMIUM_COOKIE_HASH = "cookie_hash"
  // Once Premium is detected, keep it sticky until 24h passes without ANY 256 kbps track
  // (or until account switch / logout). Never flip true -> false from a single song.
  private const val PREMIUM_TRUE_EXPIRY_MS = 24L * 60L * 60L * 1000L
  // When Free / not detected yet, re-check every 10 minutes so newly purchased Premium unlocks fast.
  private const val PREMIUM_FALSE_RECHECK_INTERVAL_MS = 10L * 60L * 1000L

  @Volatile private var premiumPrefs: android.content.SharedPreferences? = null
  @Volatile private var ytPremiumActive: Boolean = false
  @Volatile private var ytAccountMenuPremium: Boolean = false
  @Volatile private var ytPremiumCheckedAtMs: Long = 0L
  @Volatile private var ytLastHighTierAtMs: Long = 0L
  @Volatile private var ytPremiumCookieHash: String = ""

  private val _ytPremiumStatus = MutableStateFlow(YtPremiumStatus.UNKNOWN)
  val ytPremiumStatus: StateFlow<YtPremiumStatus> = _ytPremiumStatus.asStateFlow()

  fun attachPremiumPrefs(context: android.content.Context) {
    val prefs =
      premiumPrefs
        ?: context.applicationContext.getSharedPreferences(PREMIUM_PREFS, android.content.Context.MODE_PRIVATE)
          .also { premiumPrefs = it }
    ytPremiumActive = prefs.getBoolean(KEY_PREMIUM_ACTIVE, false)
    ytAccountMenuPremium = prefs.getBoolean(KEY_ACCOUNT_MENU_PREMIUM, false)
    ytPremiumCheckedAtMs = prefs.getLong(KEY_PREMIUM_CHECKED_MS, 0L)
    ytLastHighTierAtMs = prefs.getLong(KEY_LAST_HIGH_TIER_MS, 0L)
    ytPremiumCookieHash = prefs.getString(KEY_PREMIUM_COOKIE_HASH, "").orEmpty()
    pipedCooldownSetAtMs = prefs.getLong(KEY_PIPED_COOLDOWN_SET_AT_MS, 0L)
    if (pipedCooldownSetAtMs == 0L) {
      val legacyUntil = prefs.getLong(KEY_PIPED_COOLDOWN_UNTIL_MS, 0L)
      if (legacyUntil > 0L) prefs.edit().remove(KEY_PIPED_COOLDOWN_UNTIL_MS).apply()
    }
    refreshPremiumStatusFlow()
  }

  private fun currentCookieHash(): String {
    val cookie = YouTube.cookie.orEmpty()
    if (cookie.isBlank()) return ""
    return cookie.hashCode().toString()
  }

  private fun refreshPremiumStatusFlow(nowMs: Long = System.currentTimeMillis()) {
    val hash = currentCookieHash()
    if (hash.isBlank()) {
      _ytPremiumStatus.value = YtPremiumStatus.SIGNED_OUT
      return
    }
    if (ytPremiumCookieHash != hash) {
      _ytPremiumStatus.value = YtPremiumStatus.CHECKING
      return
    }
    _ytPremiumStatus.value =
      when {
        ytAccountMenuPremium || (ytPremiumActive && (nowMs - ytLastHighTierAtMs < PREMIUM_TRUE_EXPIRY_MS)) ->
          YtPremiumStatus.PREMIUM
        ytPremiumCheckedAtMs == 0L -> YtPremiumStatus.CHECKING
        else -> YtPremiumStatus.FREE
      }
  }

  /** True when the signed-in account has verified YouTube Music Premium (accountMenu OR >= 240 kbps). */
  fun isYtPremiumActive(nowMs: Long = System.currentTimeMillis()): Boolean {
    val hash = currentCookieHash()
    if (hash.isBlank()) return false
    if (ytPremiumCookieHash != hash) return false
    if (ytAccountMenuPremium) return true
    if (!ytPremiumActive) return false
    return nowMs - ytLastHighTierAtMs < PREMIUM_TRUE_EXPIRY_MS
  }

  /**
   * Direct accountMenu() check for the signed-in YouTube Music "MUSIC PREMIUM" badge,
   * with a real authenticated player() fallback probe (checking for itag 774 / 141 / >= 240 kbps)
   * so accounts whose menu JSON omits expected strings still detect Premium immediately.
   */
  suspend fun checkAccountMenuPremium(): Boolean =
    withContext(Dispatchers.IO) {
      val hash = currentCookieHash()
      if (hash.isBlank()) {
        _ytPremiumStatus.value = YtPremiumStatus.SIGNED_OUT
        return@withContext false
      }
      var detected = YouTube.hasMusicPremium().getOrNull() == true
      var verifiedHighTierStream = false
      if (!detected) {
        // Fallback: probe a well-known official music track via WEB_REMIX with active auth cookies.
        val probe =
          YouTube.player(
            videoId = "kJQP7kiw5Fk",
            client = com.music.innertube.models.YouTubeClient.WEB_REMIX,
          ).getOrNull()
        if (probe != null && hasPremiumAudioFormat(probe)) {
          detected = true
          verifiedHighTierStream = true
        }
      }
      val now = System.currentTimeMillis()
      ytPremiumCookieHash = hash
      ytAccountMenuPremium = detected
      ytPremiumCheckedAtMs = now
      // Only unlock YouTube-before-JioSaavn routing once a REAL >= 240 kbps stream is confirmed.
      if (verifiedHighTierStream) {
        ytPremiumActive = true
        ytLastHighTierAtMs = now
      }
      premiumPrefs?.edit()
        ?.putBoolean(KEY_ACCOUNT_MENU_PREMIUM, ytAccountMenuPremium)
        ?.putBoolean(KEY_PREMIUM_ACTIVE, ytPremiumActive)
        ?.putLong(KEY_PREMIUM_CHECKED_MS, ytPremiumCheckedAtMs)
        ?.putLong(KEY_LAST_HIGH_TIER_MS, ytLastHighTierAtMs)
        ?.putString(KEY_PREMIUM_COOKIE_HASH, ytPremiumCookieHash)
        ?.apply()
      refreshPremiumStatusFlow(now)
      detected
    }

  /**
   * True when we should prioritize YouTube Music on the next track to verify Premium status:
   * - account switched / never checked
   * - Free status older than 10 minutes
   * - Premium status whose last 256 kbps result is older than 24h
   */
  fun needsDailyPremiumCheck(nowMs: Long = System.currentTimeMillis()): Boolean {
    val hash = currentCookieHash()
    if (hash.isBlank()) return false
    if (ytPremiumCookieHash != hash) return true
    if (ytPremiumActive) {
      return nowMs - ytLastHighTierAtMs >= PREMIUM_TRUE_EXPIRY_MS
    }
    return nowMs - ytPremiumCheckedAtMs >= PREMIUM_FALSE_RECHECK_INTERVAL_MS
  }

  /** Immediately clears the re-check cooldown (used on account switch, logout, or manual Re-check). */
  fun resetPremiumCheck(clearActiveFlag: Boolean = false) {
    ytPremiumCheckedAtMs = 0L
    if (clearActiveFlag) {
      ytPremiumActive = false
      ytAccountMenuPremium = false
      ytLastHighTierAtMs = 0L
      ytPremiumCookieHash = ""
      premiumPrefs?.edit()?.clear()?.apply()
    } else {
      premiumPrefs?.edit()
        ?.putLong(KEY_PREMIUM_CHECKED_MS, 0L)
        ?.apply()
    }
    refreshPremiumStatusFlow()
  }

  /** True when a YouTube audio format is genuinely Premium high-tier (itag 774 / 141 / >= 240 kbps). */
  fun isHighTierAudioFormat(itag: Int, bitrate: Int): Boolean =
    itag == 774 || itag == 141 || bitrate >= 240_000

  /** Checks whether a raw PlayerResponse exposes any Premium-tier audio format (itag 774 / 141 / >= 240 kbps). */
  fun hasPremiumAudioFormat(playerResponse: PlayerResponse): Boolean =
    playerResponse.streamingData?.adaptiveFormats.orEmpty().any { fmt ->
      fmt.itag == 774 ||
        fmt.itag == 141 ||
        (fmt.mimeType.startsWith("audio/") && fmt.bitrate >= 240_000)
    }

  /**
   * Never blindly skip JioSaavn AAC 320 based on a 24h sticky account flag — even Premium accounts
   * frequently receive Free-tier 138-173 kbps streams from YouTube clients. Callers prefer JioSaavn
   * AAC 320 by default and only keep YouTube per track when it genuinely serves >= 240 kbps
   * (itag 774 / 141).
   */
  @Suppress("UNUSED_PARAMETER")
  fun shouldPreferYouTubeOverJioSaavn(nowMs: Long = System.currentTimeMillis()): Boolean = false

  fun recordStreamQualityForPremium(itag: Int, bitrate: Int, isLoggedIn: Boolean) {
    val hash = currentCookieHash()
    if (!isLoggedIn || hash.isBlank()) {
      if (ytPremiumActive || ytAccountMenuPremium || ytPremiumCookieHash.isNotEmpty() || ytPremiumCheckedAtMs != 0L) {
        ytPremiumActive = false
        ytAccountMenuPremium = false
        ytPremiumCheckedAtMs = 0L
        ytLastHighTierAtMs = 0L
        ytPremiumCookieHash = ""
        premiumPrefs?.edit()?.clear()?.apply()
      }
      _ytPremiumStatus.value = YtPremiumStatus.SIGNED_OUT
      return
    }

    val now = System.currentTimeMillis()
    val accountChanged = ytPremiumCookieHash.isNotEmpty() && ytPremiumCookieHash != hash
    val isHighTier = isHighTierAudioFormat(itag, bitrate)

    ytPremiumCookieHash = hash
    ytPremiumCheckedAtMs = now

    if (accountChanged) {
      // Fresh account: start cleanly from this track's observation.
      ytAccountMenuPremium = false
      ytPremiumActive = isHighTier
      ytLastHighTierAtMs = if (isHighTier) now else 0L
    } else if (isHighTier) {
      // Verified Premium tier: mark active and refresh sticky timestamp.
      ytPremiumActive = true
      ytLastHighTierAtMs = now
    } else if (ytPremiumActive && now - ytLastHighTierAtMs >= PREMIUM_TRUE_EXPIRY_MS) {
      // Only expire true -> false after 24h with NO 256 kbps tracks seen.
      ytPremiumActive = false
      ytLastHighTierAtMs = 0L
    }

    premiumPrefs?.edit()
      ?.putBoolean(KEY_ACCOUNT_MENU_PREMIUM, ytAccountMenuPremium)
      ?.putBoolean(KEY_PREMIUM_ACTIVE, ytPremiumActive)
      ?.putLong(KEY_PREMIUM_CHECKED_MS, ytPremiumCheckedAtMs)
      ?.putLong(KEY_LAST_HIGH_TIER_MS, ytLastHighTierAtMs)
      ?.putString(KEY_PREMIUM_COOKIE_HASH, ytPremiumCookieHash)
      ?.apply()

    refreshPremiumStatusFlow(now)
  }

  @Volatile
  var playbackEngine: echo.music.iad1tya.constants.PlaybackEngine =
    echo.music.iad1tya.constants.PlaybackEngine.AUTO

  private val httpClient =
    echo.music.iad1tya.net.CadenceHttpClient.playbackResolve.newBuilder()
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .writeTimeout(8, TimeUnit.SECONDS)
      .callTimeout(10, TimeUnit.SECONDS)
      .build()

  private val fastProbeClient by lazy {
    httpClient.newBuilder()
      .connectTimeout(3, TimeUnit.SECONDS)
      .readTimeout(3500, TimeUnit.MILLISECONDS)
      .callTimeout(4, TimeUnit.SECONDS)
      .build()
  }

  private val pipedClient by lazy {
    httpClient.newBuilder()
      .connectTimeout(3, TimeUnit.SECONDS)
      .readTimeout(4, TimeUnit.SECONDS)
      .callTimeout(5, TimeUnit.SECONDS)
      .build()
  }

  private val poTokenGenerator: PoTokenGenerator
    get() = PoTokenGenerator.shared

  private fun parseExpirySecondsFromUrl(url: String): Int {
    val expireEpoch = runCatching { Uri.parse(url).getQueryParameter("expire")?.toLongOrNull() }.getOrNull()
      ?: return 21600
    val nowSec = System.currentTimeMillis() / 1000L
    return (expireEpoch - nowSec).coerceIn(60L, 21600L).toInt()
  }

  /** Kept for caller compatibility; PoTokenWebView now initializes lazily on first playback need. */
  fun initialize() = Unit

  /**
   * Size of the first media chunk ExoPlayer requests. Must stay in sync with
   * `MusicService.CHUNK_LENGTH`; kept as a local copy so this object does not have to depend on the
   * playback service. Used by [validateStatus] so the probe and the real request match.
   */
  private const val VALIDATION_CHUNK_LENGTH = 512 * 1024L

  /**
   * Compact, redacted description of a googlevideo stream URL, for logging.
   *
   * User-supplied logcats for the 403 / IO_UNSPECIFIED reports contained **no stream URL at all** —
   * zero occurrences of `googlevideo`, `expire=`, `itag=` or `pot=` across 32k lines — so every
   * conclusion had to be inferred from mime and bitrate. These are the parameters that actually
   * decide whether the CDN serves the stream. Signature material (`sig`, `signature`, `sparams`) is
   * never printed, and `pot`/`n` are reduced to presence and length.
   */
  private fun describeStreamUrl(url: String): String =
    try {
      val uri = Uri.parse(url)
      val expire = uri.getQueryParameter("expire")?.toLongOrNull()
      val nowSec = System.currentTimeMillis() / 1000
      buildString {
        append("host=").append(uri.host ?: "?")
        append(" itag=").append(uri.getQueryParameter("itag") ?: "-")
        append(" mime=").append(uri.getQueryParameter("mime") ?: "-")
        append(" c=").append(uri.getQueryParameter("c") ?: "-")
        append(" expire=").append(expire ?: "-")
        if (expire != null) append("(in ").append(expire - nowSec).append("s)")
        append(" hasPot=").append(uri.getQueryParameter("pot") != null)
        append(" nLen=").append(uri.getQueryParameter("n")?.length ?: -1)
        append(" cpn=").append(uri.getQueryParameter("cpn") ?: "-")
        append(" lmt=").append(uri.getQueryParameter("lmt") ?: "-")
        append(" sabr=").append(uri.getQueryParameter("sabr") ?: "-")
        append(" clen=").append(uri.getQueryParameter("clen") ?: "-")
      }
    } catch (e: Exception) {
      "unparseable url (${e.javaClass.simpleName})"
    }

  /**
   * Everything about a `/player` response that decides whether it can produce a playable stream.
   *
   * `urls`/`ciphers`/`bare` is the key triple: a format carrying neither a `url` nor a
   * `signatureCipher` means YouTube served a **SABR-only** response for that client, which this app
   * cannot use at all. Distinguishing that from "no suitable format" and from "playability not OK"
   * is the difference between three completely different bugs.
   */
  private fun describeResponse(client: YouTubeClient, response: PlayerResponse?): String =
    try {
      if (response == null) {
        Fix403.kv("client" to client.clientName, "response" to "NULL(requestFailed)")
      } else {
        val adaptive = response.streamingData?.adaptiveFormats.orEmpty()
        val audio = adaptive.filter { it.isAudio }
        Fix403.kv(
          "client" to client.clientName,
          "clientVersion" to client.clientVersion,
          "status" to response.playabilityStatus.status,
          "reason" to response.playabilityStatus.reason,
          "hasStreamingData" to (response.streamingData != null),
          "expiresInSeconds" to response.streamingData?.expiresInSeconds,
          "adaptiveFormats" to adaptive.size,
          "audioFormats" to audio.size,
          "urls" to adaptive.count { !it.url.isNullOrEmpty() },
          "ciphers" to
            adaptive.count { !it.signatureCipher.isNullOrEmpty() || !it.cipher.isNullOrEmpty() },
          // Neither url nor cipher => SABR-only response, unusable by this app.
          "bare" to
            adaptive.count {
              it.url.isNullOrEmpty() &&
                it.signatureCipher.isNullOrEmpty() &&
                it.cipher.isNullOrEmpty()
            },
          "audioItags" to audio.joinToString("/") { it.itag.toString() }.ifEmpty { "-" },
          "musicVideoType" to response.videoDetails?.musicVideoType,
          "title" to response.videoDetails?.title,
        )
      }
    } catch (e: Exception) {
      "describeResponse failed (${e.javaClass.simpleName}: ${e.message})"
    }

  private val MAIN_CLIENT: YouTubeClient = WEB_REMIX

  /**
   * Ordered by *measured* ability to serve a whole file, not by theory.
   *
   * The decisive measurement: an IOS/IPADOS/ANDROID_VR(old) stream URL is a **~1 MiB preview**.
   * googlevideo serves a fixed byte prefix and answers 403 to everything past it — an offset-based
   * cap, binary-searched to the byte and stable across independent resolves:
   * ```
   * videoId       itag 251 last readable byte   = seconds of audio
   * Rr1Cdli5nE8   1040807                         ~61 of 268
   * phLb_SoPBlA   1049091                         ~61 of 274
   * UbX5Yns8fHk   1019638                         ~67 of 159
   * ```
   *
   * It is not request-count, not rate, not expiry: a fresh URL asked for `bytes=524288-1048575` as
   * its *first* request already 403s, and a range straddling the cap is rejected wholesale. Adding
   * `cpn`/`rn`, the client's own User-Agent, Origin/Referer, `alr`, `ratebypass` or a bogus `pot`
   * changes nothing. This is what produced the field reports of playback dying after 30-90 seconds
   * — ExoPlayer reads ahead, so the 403 lands before the audible stall.
   *
   * VISIONOS is the exception and the reason it now leads: probed on the same three videoIds it
   * read every file start to finish (2.4 / 4.5 / 4.7 MB, 100% 206), survived 51 ranged reads paced
   * over 300 s, and returned 206 for the exact byte offsets that 403 in production.
   *
   * IOS/IPADOS are kept at the tail deliberately — upstream deleted them, but a 1 MiB preview still
   * beats no stream at all if everything above fails. They must never be reached while a client
   * above them can serve the file.
   */
  private val STREAM_FALLBACK_CLIENTS: Array<YouTubeClient> =
    arrayOf(
      VISIONOS, // only client measured to serve a complete file
      ANDROID_VR_1_65_10, // current yt-dlp/YouTube.js pin; whole-file capable
      TVHTML5,
      ANDROID_VR_1_43_32, // version-gated; kept as the control against 1.65.10
      IPADOS, // ~1 MiB preview only — last resort
      IOS, // ~1 MiB preview only — last resort
      // The only client that answers OK for age-restricted / explicit tracks, because it is the
      // only authenticated one left in the chain. Its formats are always behind the signature
      // cipher, so it only works while PlayerConfigStore has a config for the live player.
      WEB_CREATOR,
    )
  // TVHTML5_SIMPLY_EMBEDDED_PLAYER was here as the login-free age-restriction bypass. It is dead
  // server-side: measured on device across four consecutive cascades and again in isolated probes,
  // it answers `ERROR / "YouTube is no longer supported in this application or device"` every
  // time, with zero formats. Keeping it cost a round trip (~70 ms) on every resolution that had
  // to pass through it and could never succeed. The definition is left in YouTubeClient.

  /**
   * For normal content we skip the MAIN_CLIENT (WEB_REMIX) stream attempt and start at the top of
   * [STREAM_FALLBACK_CLIENTS]. WEB_REMIX returns formats behind YouTube's signature cipher /
   * n-challenge, which can no longer be solved client-side; that attempt lives at `clientIndex ==
   * -1`, not inside the array, so skipping it means starting at index 0. Metadata/history still
   * come from the WEB_REMIX response fetched above.
   *
   * This used to be `indexOf(ANDROID_VR_1_43_32)`, which was index 2 under the old ordering. Under
   * the current ordering that expression resolves to **4**, silently skipping VISIONOS, ANDROID_VR
   * 1.65.10 and both TVHTML5 entries on every normal-content playback — i.e. it would have quietly
   * disabled the entire fix. Pinned to 0 and covered by a unit test.
   */
  private val NORMAL_CONTENT_STREAM_START_INDEX: Int = 0

  /**
   * Privately-owned (uploaded) tracks need TVHTML5. Resolved by identity rather than by a hardcoded
   * index, which under the previous ordering happened to be 1 and would now point at
   * [ANDROID_VR_1_65_10].
   */
  private val PRIVATE_TRACK_STREAM_START_INDEX: Int =
    STREAM_FALLBACK_CLIENTS.indexOf(TVHTML5).takeIf { it >= 0 } ?: 0

  data class PlaybackData(
    val audioConfig: PlayerResponse.PlayerConfig.AudioConfig?,
    val videoDetails: PlayerResponse.VideoDetails?,
    val playbackTracking: PlayerResponse.PlaybackTracking?,
    val format: PlayerResponse.StreamingData.Format,
    val streamUrl: String,
    val streamExpiresInSeconds: Int,
    val headers: Map<String, String>? = null,
  )

  /**
   * Custom player response intended to use for playback. Metadata like audioConfig and videoDetails
   * are from [MAIN_CLIENT]. Format & stream can be from [MAIN_CLIENT] or [STREAM_FALLBACK_CLIENTS].
   */
  suspend fun playerResponseForPlayback(
    videoId: String,
    playlistId: String? = null,
    audioQuality: AudioQuality,
    connectivityManager: ConnectivityManager,
  ): Result<PlaybackData> = runCatching {
    if (
      videoId.isBlank() ||
        videoId.startsWith("radio_") ||
        videoId.startsWith("addon_") ||
        videoId.startsWith("hearthis_") ||
        videoId.startsWith("navidrome_") ||
        videoId.startsWith("jellyfin_")
    ) {
      return@runCatching throw IllegalArgumentException("Non-YouTube mediaId cannot be resolved via YouTube: $videoId")
    }
    val isLoggedIn = !com.music.innertube.YouTube.cookie.isNullOrBlank()
    val targetMaxKbps =
      if ((isLoggedIn && isYtPremiumActive()) || audioQuality.permitsHigh()) {
        if (audioQuality.name == "LOW") audioQuality.maxKbps.coerceAtMost(64)
        else audioQuality.maxKbps.coerceAtMost(320).let { if (isLoggedIn && isYtPremiumActive()) maxOf(it, 320) else it }
      } else {
        audioQuality.maxKbps.coerceAtMost(160)
      }

    var primaryError: Throwable? = null
    val extracted =
      try {
        echo.music.iad1tya.utils.InnerTubeXResolver.extract(
          videoId = videoId,
          maxKbps = targetMaxKbps,
          requireM4a = false,
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Throwable) {
        primaryError = e
        Timber.tag(TAG).w(e, "InnerTubeXResolver failed for $videoId; trying fallback clients")
        null
      }

    if (extracted != null) {
      val realBitrate = extracted.bitrate ?: (extracted.kbps * 1000)
      val resolvedItag = if (extracted.itag > 0) extracted.itag else 251
      if (isLoggedIn && isYtPremiumActive() && realBitrate < 200_000) {
        Timber.tag(TAG).w(
          "Premium account got low bitrate for $videoId: client=${extracted.clientName} profile=${extracted.profileId} itag=$resolvedItag kbps=${realBitrate / 1000}",
        )
      }
      recordStreamQualityForPremium(itag = resolvedItag, bitrate = realBitrate, isLoggedIn = isLoggedIn)

      return@runCatching PlaybackData(
        audioConfig =
          com.music.innertube.models.response.PlayerResponse.PlayerConfig.AudioConfig(
            loudnessDb = extracted.loudnessDb,
            perceptualLoudnessDb = extracted.perceptualLoudnessDb,
          ),
        videoDetails = null,
        playbackTracking = null,
        format =
          com.music.innertube.models.response.PlayerResponse.StreamingData.Format(
            itag = if (extracted.itag > 0) extracted.itag else 251,
            url = extracted.url,
            mimeType = extracted.mimeType,
            bitrate = realBitrate,
            width = null,
            height = null,
            contentLength = extracted.contentLength,
            quality = if (extracted.kbps >= 240) "high" else "medium",
            fps = null,
            qualityLabel = null,
            averageBitrate = realBitrate,
            audioQuality =
              if (extracted.kbps >= 240) "AUDIO_QUALITY_HIGH" else "AUDIO_QUALITY_MEDIUM",
            approxDurationMs = null,
            audioSampleRate = extracted.sampleRate ?: 48000,
            audioChannels = 2,
            loudnessDb = extracted.loudnessDb,
            lastModified = null,
            signatureCipher = null,
            cipher = null,
            audioTrack = null,
          ),
        streamUrl = extracted.url,
        streamExpiresInSeconds = parseExpirySecondsFromUrl(extracted.url),
        headers = extracted.headers,
      )
    }

    val fallback =
      fallbackPlaybackResponse(
        videoId = videoId,
        playlistId = playlistId,
        audioQuality = audioQuality,
        connectivityManager = connectivityManager,
        isLoggedIn = isLoggedIn,
      ) ?: throw (primaryError ?: Exception("No stream found via InnerTubeXResolver or fallbacks"))
    recordStreamQualityForPremium(
      itag = fallback.format.itag,
      bitrate = fallback.format.bitrate,
      isLoggedIn = isLoggedIn,
    )
    fallback
  }

  private suspend fun fallbackPlaybackResponse(
    videoId: String,
    playlistId: String?,
    audioQuality: AudioQuality,
    connectivityManager: ConnectivityManager,
    isLoggedIn: Boolean,
  ): PlaybackData? =
    withContext(Dispatchers.IO) {
      withTimeoutOrNull(FALLBACK_CASCADE_TIMEOUT_MS) {
        val isPrivateTrack = playlistId == "MLPT" || playlistId?.contains("MLPT") == true
        val startIndex =
          if (isPrivateTrack) PRIVATE_TRACK_STREAM_START_INDEX else NORMAL_CONTENT_STREAM_START_INDEX
        var cachedSignatureTimestamp: Int? = null
        var signatureTimestampFetched = false
        var visitorRefreshed = false
        var knownAgeRestricted = false

        val clientOrder =
          STREAM_FALLBACK_CLIENTS.drop(startIndex).let { base ->
            // When signed in, move WEB_CREATOR ahead of ~1 MiB preview-only IOS/IPADOS.
            if (isLoggedIn && base.contains(WEB_CREATOR)) {
              val withoutWebCreator = base.filterNot { it == WEB_CREATOR }
              val previewIdx = withoutWebCreator.indexOfFirst { it == IPADOS || it == IOS }
              if (previewIdx >= 0) {
                withoutWebCreator.toMutableList().apply { add(previewIdx, WEB_CREATOR) }
              } else base
            } else base
          }

        for (client in clientOrder) {
          if (client.loginRequired && !isLoggedIn) continue

          val sts =
            if (client.useSignatureTimestamp) {
              if (!signatureTimestampFetched) {
                signatureTimestampFetched = true
                val stsRes =
                  withTimeoutOrNull(3_000L) { getSignatureTimestampOrNull(videoId) }
                if (stsRes?.isAgeRestricted == true) knownAgeRestricted = true
                cachedSignatureTimestamp = stsRes?.timestamp
              }
              cachedSignatureTimestamp
            } else null

          var activePoTokenPair =
            if (client.useWebPoTokens) {
              YouTube.visitorData?.let { visitorData ->
                withTimeoutOrNull(3_500L) {
                  echo.music.iad1tya.utils.runSuspendCatching {
                    poTokenGenerator.getWebClientPoToken(videoId, visitorData)
                  }.getOrNull()
                }
              }
            } else null
          var poToken =
            if (client == TVHTML5 || client == WEB_CREATOR) activePoTokenPair?.videoPlayerPoToken
            else activePoTokenPair?.playerRequestPoToken

          var response =
            withTimeoutOrNull(5_000L) {
              YouTube.player(
                  videoId = videoId,
                  playlistId = playlistId,
                  client = client,
                  signatureTimestamp = sts,
                  poToken = poToken,
                )
                .getOrNull()
            }

          if (response == null) {
            Timber.tag(TAG).w("Fallback response null: ${describeResponse(client, null)}")
            continue
          }

          if (
            !visitorRefreshed &&
              response.playabilityStatus.status != "OK" &&
              response.streamingData == null
          ) {
            visitorRefreshed = true
            val freshVisitor =
              withTimeoutOrNull(3_500L) { YouTube.visitorData().getOrNull() }
                ?.takeIf { it.isNotBlank() && it != YouTube.visitorData }
            if (freshVisitor != null) {
              Timber.tag(TAG).i("Refreshed stale visitorData for $videoId after ${response.playabilityStatus.status}")
              YouTube.visitorData = freshVisitor
              onVisitorDataRefreshed?.invoke(freshVisitor)
              // Never send an old PoToken bound to the previous visitorData on retry.
              poTokenGenerator.invalidateSessionToken()
              activePoTokenPair =
                if (client.useWebPoTokens) {
                  withTimeoutOrNull(4_000L) {
                    echo.music.iad1tya.utils.runSuspendCatching {
                      poTokenGenerator.getWebClientPoToken(videoId, freshVisitor)
                    }.getOrNull()
                  }
                } else null
              poToken =
                if (client == TVHTML5 || client == WEB_CREATOR) activePoTokenPair?.videoPlayerPoToken
                else activePoTokenPair?.playerRequestPoToken
              response =
                withTimeoutOrNull(6_000L) {
                  YouTube.player(
                      videoId = videoId,
                      playlistId = playlistId,
                      client = client,
                      signatureTimestamp = sts,
                      poToken = poToken,
                    )
                    .getOrNull()
                } ?: continue
            }
          }

          if (response.playabilityStatus.status != "OK") {
            if (
              response.playabilityStatus.reason?.contains("age", ignoreCase = true) == true ||
                response.playabilityStatus.status == "LOGIN_REQUIRED"
            ) {
              knownAgeRestricted = true
            }
            Timber.tag(TAG).w("Fallback client unavailable: ${describeResponse(client, response)}")
            continue
          }
          val format = findFormat(response, audioQuality, connectivityManager) ?: continue
          val (rawStreamUrl, headers) =
            findUrlOrNull(
              format = format,
              videoId = videoId,
              playerResponse = response,
              skipNewPipe = knownAgeRestricted,
              tryInnerTubeX = false,
            ) ?: continue

          var streamUrl = rawStreamUrl
          if (client.useWebPoTokens || client.useSignatureTimestamp) {
            if (streamUrl.contains("n=")) {
              streamUrl =
                withTimeoutOrNull(4_000L) {
                  runCatching { CipherDeobfuscator.transformNParamInUrl(streamUrl) }
                    .getOrDefault(streamUrl)
                } ?: streamUrl
            }
            val streamingPot = activePoTokenPair?.streamingDataPoToken
            if (!streamingPot.isNullOrBlank() && !streamUrl.contains("pot=")) {
              val sep = if ("?" in streamUrl) "&" else "?"
              streamUrl = "$streamUrl${sep}pot=${Uri.encode(streamingPot)}"
            }
          }

          if (!validateStatus(streamUrl, format.contentLength, client.clientName)) continue

          Timber.tag(TAG).i("Fallback stream resolved for $videoId via ${client.clientName}")
          return@withTimeoutOrNull PlaybackData(
            audioConfig = response.playerConfig?.audioConfig,
            videoDetails = response.videoDetails,
            playbackTracking = response.playbackTracking,
            format = format,
            streamUrl = streamUrl,
            streamExpiresInSeconds = response.streamingData?.expiresInSeconds ?: 21600,
            headers = headers,
          )
        }
        null
      }
    }

  private const val FALLBACK_CASCADE_TIMEOUT_MS = 20_000L

  suspend fun playerResponseForMetadata(
    videoId: String,
    playlistId: String? = null,
  ): Result<PlayerResponse> {
    Timber.tag(logTag)
      .d(
        "Fetching metadata-only player response for videoId: $videoId using MAIN_CLIENT: ${MAIN_CLIENT.clientName}",
      )
    val mainResult =
      YouTube.player(
          videoId,
          playlistId,
          client = WEB_REMIX,
        )
        .onSuccess { Timber.tag(logTag).d("Successfully fetched metadata") }
        .onFailure { Timber.tag(logTag).e(it, "Failed to fetch metadata") }

    if (mainResult.getOrNull()?.playbackTracking?.videostatsPlaybackUrl?.baseUrl != null) {
      return mainResult
    }

    // WEB_REMIX without a PoToken frequently returns UNPLAYABLE with null playbackTracking,
    // which breaks YouTube Music history sync and episode progress reporting.
    val visitorData = YouTube.visitorData
    if (!visitorData.isNullOrEmpty()) {
      val poToken =
        runCatching { poTokenGenerator.getWebClientPoToken(videoId, visitorData)?.playerRequestPoToken }
          .getOrNull()
      if (!poToken.isNullOrEmpty()) {
        val poTokenResult =
          YouTube.player(
            videoId = videoId,
            playlistId = playlistId,
            client = WEB_REMIX,
            poToken = poToken,
          )
        if (poTokenResult.getOrNull()?.playbackTracking?.videostatsPlaybackUrl?.baseUrl != null) {
          return poTokenResult
        }
      }
    }

    for (fallbackClient in listOf(MOBILE, IOS, VISIONOS)) {
      val fallbackResult =
        YouTube.player(
          videoId = videoId,
          playlistId = playlistId,
          client = fallbackClient,
        )
      if (fallbackResult.getOrNull()?.playbackTracking?.videostatsPlaybackUrl?.baseUrl != null) {
        Timber.tag(logTag)
          .d("Fetched playbackTracking via fallback client: ${fallbackClient.clientName}")
        return fallbackResult
      }
    }

    return mainResult
  }

  private fun findFormat(
    playerResponse: PlayerResponse,
    audioQuality: AudioQuality,
    connectivityManager: ConnectivityManager,
  ): PlayerResponse.StreamingData.Format? {
    Timber.tag(logTag)
      .d(
        "Finding format with audioQuality: $audioQuality, network metered: ${connectivityManager.isActiveNetworkMetered}, forceOpus: $forceOpusEnabled",
      )

    var availableFormats =
      playerResponse.streamingData?.selectOriginalAudioCandidates() ?: emptyList()

    // Explicitly force Opus/WebM if enabled and available
    if (forceOpusEnabled) {
      val opusFormats = availableFormats.filter { it.mimeType.contains("audio/webm") }
      if (opusFormats.isNotEmpty()) {
        availableFormats = opusFormats
        Timber.tag(logTag).d("Forcing Opus: Filtered down to ${opusFormats.size} webm formats")
      }
    }

    val targetMaxBps =
      when (audioQuality) {
        AudioQuality.LOW -> 80_000
        AudioQuality.MEDIUM, AudioQuality.OPUS -> 180_000
        AudioQuality.HIGH, AudioQuality.LOSSLESS -> Int.MAX_VALUE
        AudioQuality.AUTO -> if (connectivityManager.isActiveNetworkMetered) 180_000 else Int.MAX_VALUE
      }
    val cappedFormats =
      availableFormats.filter { it.bitrate <= targetMaxBps }.ifEmpty {
        listOfNotNull(availableFormats.minByOrNull { it.bitrate })
      }
    val format =
      if (audioQuality == AudioQuality.LOW) {
        // Prefer lowest playable Opus/AAC for fastest start on weak 2G/3G or Data Saver.
        cappedFormats.minByOrNull { it.bitrate - (if (it.mimeType.startsWith("audio/webm")) 8_000 else 0) }
      } else {
        cappedFormats.maxByOrNull {
          it.bitrate * 1 + (if (it.mimeType.startsWith("audio/webm")) 10_240 else 0)
        }
      }

    if (format != null) {
      Timber.tag(logTag).d("Selected format: ${format.mimeType}, bitrate: ${format.bitrate}")
    } else {
      Timber.tag(logTag).d("No suitable audio format found")
    }

    return format
  }

  /**
   * Checks if the stream url returns a successful status.
   *
   * **The probe must mirror the request ExoPlayer actually issues.** `MusicService`'s resolver ends
   * with `.subrange(0, CHUNK_LENGTH)`, so the first media request is always `Range:
   * bytes=0-524287`. A Range-*less* probe is a different request, and googlevideo answers it with
   * **403 on every YouTube Music art track** (`- Topic` uploads — i.e. nearly everything this app
   * plays) while serving the ranged GET with 206. Measured:
   * ```
   * videoId       client   HEAD(noRange)  HEAD(Range0-512k)  GET(Range0-512k)
   * Rr1Cdli5nE8   IPADOS   403            206                206   "Like That"
   * phLb_SoPBlA   IPADOS   403            206                206   "Not Like Us"
   * dQw4w9WgXcQ   IPADOS   200            206                206   ordinary video
   * ```
   *
   * Ordinary videos answer 200, which is why a Range-less probe looks fine in casual testing and
   * fails systematically in production. Sending the Range makes a 403 here mean the stream really
   * is forbidden, which in turn makes rejecting it safe.
   *
   * Rules here:
   * - 2xx (200/206) → valid
   * - 405 → treat as valid (HEAD method refused outright; ExoPlayer will GET)
   * - 403/410 → invalid; move on to the next fallback client
   * - IOException (timeout/reset) → treat as valid; ExoPlayer has its own retry and killing the
   *   client here just cascades us down the fallback chain for no reason
   * - other HTTP codes (4xx/5xx) → invalid
   *
   * **The probe must also reach past the preview window.** IOS/IPADOS/old-ANDROID_VR URLs are
   * served only for a fixed prefix of roughly 1 MiB and 403 beyond it (see the
   * [STREAM_FALLBACK_CLIENTS] KDoc for the measured per-video caps). A probe that only asks for
   * `bytes=0-524287` sits entirely inside that window, so it returns 206 for a stream that is
   * guaranteed to die around 60 seconds in — it accepts precisely the URLs we need to reject.
   *
   * So when the format's `contentLength` is known we probe the **last byte of the file** instead: a
   * URL that will serve its final byte is not a truncated preview, and the check is independent of
   * where any particular cap happens to fall. We fall back to the first-chunk probe only when
   * `contentLength` is absent.
   *
   * Matches ExoPlayer's actual request headers (omits `Cookie` on googlevideo probes).
   */
  private suspend fun validateStatus(
    url: String,
    contentLength: Long? = null,
    label: String = "",
  ): Boolean {
    Timber.tag(logTag).d("Validating stream URL status")
    try {
      // Last byte when we know the size, else the first chunk ExoPlayer will ask for.
      val range =
        if (contentLength != null && contentLength > 0) {
          "bytes=${contentLength - 1}-${contentLength - 1}"
        } else {
          "bytes=0-${VALIDATION_CHUNK_LENGTH - 1}"
        }
      val requestBuilder = okhttp3.Request.Builder().head().url(url).addHeader("Range", range)
      val extraHeaders =
        echo.music.iad1tya.utils.InnerTubeXResolver.headersFor(url)
          ?: echo.music.iad1tya.utils.PlayerClient.forStreamUrl(url).mediaHeaders()
      for ((k, v) in extraHeaders) {
        requestBuilder.header(k, v)
      }

      // Match ExoPlayer's actual request headers (no Cookie header on googlevideo GETs).
      val response = fastProbeClient.executeCancellable(requestBuilder.build())
      response.close()
      val code = response.code
      lastHttpStatus = code
      lastProbeHost = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
      val accepted = response.isSuccessful || code == 405
      when {
        !accepted ->
          Timber.tag(logTag)
            .w("Stream URL REJECTED: code=$code range=$range $label ${describeStreamUrl(url)}")
        !response.isSuccessful ->
          Timber.tag(logTag)
            .w("Stream URL accepted on non-2xx code=$code (HEAD refused) range=$range $label")
        else ->
          Timber.tag(logTag).d("Stream URL validation: code=$code range=$range accepted $label")
      }
      return accepted
    } catch (e: CancellationException) {
      throw e
    } catch (e: java.io.IOException) {
      // Network timeout / reset while HEAD-probing. The stream URL itself may still
      // be fine — let ExoPlayer attempt GET rather than burning a fallback client.
      Timber.tag(logTag).w(e, "Stream URL HEAD probe failed (IO); accepting optimistically")
      return true
    } catch (e: Exception) {
      Timber.tag(logTag).e(e, "Stream URL validation failed with exception")
      reportException(e)
    }
    return false
  }

  data class SignatureTimestampResult(val timestamp: Int?, val isAgeRestricted: Boolean)

  private suspend fun getSignatureTimestampOrNull(videoId: String): SignatureTimestampResult {
    Timber.tag(logTag).d("Getting signature timestamp for videoId: $videoId")
    // Run outside extractionMutex on a bounded pool so one hung NewPipe socket cannot freeze other tracks.
    val result =
      withTimeoutOrNull(4_000L) {
        withContext(newPipeDispatcher) {
          NewPipeExtractor.getSignatureTimestamp(videoId)
        }
      } ?: Result.failure(java.util.concurrent.TimeoutException("NewPipe STS timed out"))
    return result.fold(
      onSuccess = { timestamp ->
        Timber.tag(logTag).d("Signature timestamp obtained: $timestamp")
        SignatureTimestampResult(timestamp, isAgeRestricted = false)
      },
      onFailure = { error ->
        val isAgeRestricted =
          error.message?.contains("age-restricted", ignoreCase = true) == true ||
            error.cause?.message?.contains("age-restricted", ignoreCase = true) == true
        if (isAgeRestricted) {
          Timber.tag(logTag).d("Age-restricted content detected from NewPipe")
          Timber.tag(TAG).i("Age-restricted detected early via NewPipe: videoId=$videoId")
        } else if (error is java.util.concurrent.TimeoutException) {
          Timber.tag(logTag).w(error, "NewPipe signature timestamp timed out for $videoId; continuing fallback without STS")
        } else {
          Timber.tag(logTag).e(error, "Failed to get signature timestamp")
          reportException(error)
        }
        SignatureTimestampResult(null, isAgeRestricted)
      },
    )
  }

  private suspend fun findUrlOrNull(
    format: PlayerResponse.StreamingData.Format,
    videoId: String,
    playerResponse: PlayerResponse,
    skipNewPipe: Boolean = false,
    tryInnerTubeX: Boolean = true,
  ): Pair<String, Map<String, String>?>? {
    val engine = playbackEngine
    Timber.tag(logTag)
      .d(
        "Finding stream URL for format: ${format.mimeType}, videoId: $videoId, engine: $engine, skipNewPipe: $skipNewPipe",
      )

    // First check if format already has a URL
    val directUrl = format.url
    if (!directUrl.isNullOrEmpty()) {
      Timber.tag(logTag).d("Using URL from format directly")
      return directUrl to null
    }

    // --- InnerTubeX Path ---
    if (tryInnerTubeX) {
      try {
        val extracted = InnerTubeXResolver.extract(videoId, format.bitrate / 1000)
        if (extracted != null) {
          Timber.tag(logTag).d("Stream URL obtained via InnerTubeX (client: ${extracted.clientName})")
          return extracted.url to extracted.headers
        }
      } catch (e: Exception) {
        Timber.tag(logTag).e(e, "InnerTubeX extraction failed")
      }
    }

    // --- PoToken / CipherDeobfuscator path ---
    val useCipher =
      engine == echo.music.iad1tya.constants.PlaybackEngine.POTOKEN ||
        engine == echo.music.iad1tya.constants.PlaybackEngine.AUTO
    if (useCipher) {
      val signatureCipher = format.signatureCipher ?: format.cipher
      if (!signatureCipher.isNullOrEmpty()) {
        Timber.tag(logTag)
          .d("Format has signatureCipher, using custom deobfuscation (engine=$engine)")
        try {
          val customDeobfuscatedUrl =
            CipherDeobfuscator.deobfuscateStreamUrl(signatureCipher, videoId)
          if (customDeobfuscatedUrl != null) {
            Timber.tag(logTag).d("Stream URL obtained via custom cipher deobfuscation")
            return customDeobfuscatedUrl to null
          }
        } catch (e: Exception) {
          Timber.tag(logTag).e(e, "Custom cipher deobfuscation failed")
        }
        Timber.tag(logTag).d("Custom cipher deobfuscation failed or returned null")
      }
    }

    // --- BravePipe / NewPipeExtractor path ---
    val useBravePipe =
      engine == echo.music.iad1tya.constants.PlaybackEngine.BRAVEPIPE ||
        engine == echo.music.iad1tya.constants.PlaybackEngine.AUTO
    if (useBravePipe) {
      if (skipNewPipe) {
        Timber.tag(logTag).d("Skipping NewPipe methods for age-restricted content")
      } else {
        // Try to get URL using NewPipeExtractor signature deobfuscation
        try {
          val deobfuscatedUrl = extractionMutex.withLock {
            NewPipeExtractor.getStreamUrl(format, videoId)
          }
          if (deobfuscatedUrl != null) {
            Timber.tag(logTag).d("Stream URL obtained via NewPipe deobfuscation")
            return deobfuscatedUrl to null
          }
        } catch (e: Exception) {
          Timber.tag(logTag).e(e, "NewPipe deobfuscation failed")
        }

        // Fallback: try to get URL from StreamInfo
        Timber.tag(logTag).d("Trying StreamInfo fallback for URL")
        try {
          val streamUrls = extractionMutex.withLock { YouTube.getNewPipeStreamUrls(videoId) }
          if (streamUrls.isNotEmpty()) {
            val streamUrl = streamUrls.find { it.first == format.itag }?.second
            if (streamUrl != null) {
              Timber.tag(logTag).d("Stream URL obtained from StreamInfo")
              return streamUrl to null
            }

            // If exact itag not found, try to find any audio stream
            val audioStream =
              streamUrls
                .find { urlPair ->
                  playerResponse.streamingData?.adaptiveFormats?.any {
                    it.itag == urlPair.first && it.isAudio
                  } == true
                }
                ?.second

            if (audioStream != null) {
              Timber.tag(logTag).d("Audio stream URL obtained from StreamInfo (different itag)")
              return audioStream to null
            }
          }
        } catch (e: Exception) {
          Timber.tag(logTag).e(e, "StreamInfo fallback failed")
        }
      }
    }

    // --- Emergency Piped API Fallback (multi-instance, clock-skew safe) ---
    if (pipedCooldownRemainingMs() == 0L) {
      Timber.tag(logTag).d("Trying Emergency Piped API Fallback")
      var pipedSucceeded = false
      for (instance in PIPED_INSTANCES) {
        try {
          val pipedUrl = "$instance/streams/$videoId"
          val request = okhttp3.Request.Builder().url(pipedUrl).build()
          pipedClient.executeCancellable(request).use { response ->
            lastHttpStatus = response.code
            lastProbeHost = runCatching { Uri.parse(instance).host.orEmpty() }.getOrDefault("")
            if (response.isSuccessful) {
              val body = response.body.string()
              if (echo.music.iad1tya.net.HttpSafety.looksLikeHtmlChallenge(response.header("Content-Type"), body)) {
                Timber.tag(logTag).w("Piped API ($instance) returned HTML challenge; skipping")
                continue
              }
              val json = org.json.JSONObject(body)
              val audioStreams = json.optJSONArray("audioStreams")
              if (audioStreams != null && audioStreams.length() > 0) {
                var bestUrl: String? = null
                var bestBitrate = 0
                for (i in 0 until audioStreams.length()) {
                  val stream = audioStreams.optJSONObject(i)
                  if (stream != null) {
                    val url = stream.optString("url").takeIf { it.isNotEmpty() }
                    val bitrate = stream.optInt("bitrate", 0)
                    if (url != null && bitrate > bestBitrate) {
                      bestBitrate = bitrate
                      bestUrl = url
                    }
                  }
                }
                if (bestUrl != null) {
                  pipedSucceeded = true
                  if (pipedCooldownSetAtMs != 0L) {
                    pipedCooldownSetAtMs = 0L
                    premiumPrefs?.edit()?.remove(KEY_PIPED_COOLDOWN_SET_AT_MS)?.apply()
                  }
                  Timber.tag(logTag).d("Stream URL obtained via Emergency Piped API ($instance)")
                  return bestUrl to null
                }
              }
            }
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Timber.tag(logTag).w(e, "Piped API fallback failed on $instance")
        }
      }
      if (!pipedSucceeded) {
        val now = System.currentTimeMillis()
        pipedCooldownSetAtMs = now
        premiumPrefs?.edit()?.putLong(KEY_PIPED_COOLDOWN_SET_AT_MS, now)?.apply()
        Timber.tag(logTag).w("Piped API fallback failed on all instances; cooling down for 3 min")
      }
    } else {
      Timber.tag(logTag).d("Skipping Emergency Piped API Fallback (cooldown active)")
    }

    Timber.tag(logTag).e("Failed to get stream URL")
    return null
  }

  fun forceRefreshForVideo(videoId: String, failedUrl: String? = null) {
    Timber.tag(logTag).i("Force refreshing cipher/client state for videoId: $videoId")
    if (!failedUrl.isNullOrBlank()) {
      InnerTubeXResolver.onRefused(failedUrl)
    }
    refreshScope.launch {
      runCatching { CipherDeobfuscator.onStreamRejected() }
        .onFailure { Timber.tag(logTag).w(it, "Cipher refresh on rejection failed") }
    }
  }
}
