package echo.music.iad1tya.data.sources.extra

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import com.music.echo.extensions.AddonStreamResponse
import com.music.echo.extensions.TrackMatcher
import echo.music.iad1tya.net.CadenceHttpClient
import echo.music.iad1tya.utils.executeCancellable
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

data class SourceHealthResult(
  val target: String,
  val ok: Boolean,
  val latencyMs: Long,
  val detail: String,
)

data class ExtraStreamResult(
  val url: String,
  val sourceName: String,
  val qualityLabel: String,
  val codec: String,
  val providerTrackId: String? = null,
)

data class SaavnCandidate(
  val id: String,
  val title: String,
  val artist: String,
  val album: String,
  val durationSec: Int?,
  val has320: Boolean,
  val durationDiffMs: Long?,
  val score: Int,
)

data class SaavnRichCredits(
  val album: String? = null,
  val label: String? = null,
  val releaseDate: String? = null,
  val year: String? = null,
  val language: String? = null,
  val composers: List<String> = emptyList(),
  val lyricists: List<String> = emptyList(),
  val singers: List<String> = emptyList(),
  val copyright: String? = null,
)

/**
 * Built-in extra audio source (JioSaavn AAC up to 320 kbps).
 * Monochrome FLAC source has been removed.
 */
object ExtraAudioSources {
  private val json = Json { ignoreUnknownKeys = true }
  private val richCreditsCache = java.util.concurrent.ConcurrentHashMap<String, SaavnRichCredits>()

  private fun creditsKey(title: String, artist: String): String {
    val cleanTitle = TrackMatcher.cleanTitleForSearch(title).lowercase().trim()
    val primaryArtist =
      artist.split(",", "&", "•", ";", "/").firstOrNull()?.lowercase()?.trim().orEmpty()
    return "$cleanTitle|$primaryArtist"
  }

  /** Instant 0ms lookup for rich credits already extracted during playback stream resolution. */
  fun getCachedRichCredits(title: String, artist: String): SaavnRichCredits? =
    richCreditsCache[creditsKey(title, artist)]

  internal fun extractRichCreditsFromSong(song: JsonObject): SaavnRichCredits? {
    val more = song["more_info"] as? JsonObject ?: return null
    fun str(obj: JsonObject, key: String): String? =
      (obj[key] as? JsonPrimitive)?.contentOrNull?.let(::decodeHtmlEntities)?.trim()?.takeIf {
        it.isNotBlank() && !it.equals("null", ignoreCase = true)
      }
    fun names(obj: JsonObject, key: String): List<String> =
      str(obj, key)
        ?.split(",", ";", "&")
        ?.map { it.trim() }
        ?.filter { it.length >= 2 }
        ?.distinct()
        .orEmpty()

    val album = str(more, "album")
    val label = str(more, "label")
    val releaseDate = str(more, "release_date")
    val year = str(song, "year") ?: str(more, "year")
    val language = str(song, "language")?.replaceFirstChar { it.uppercase() }
    val composers = names(more, "music")
    val lyricists = names(more, "lyricist")
    val singers = names(more, "singers")
    val copyright = str(more, "copyright_text")

    if (
      album == null &&
        label == null &&
        releaseDate == null &&
        year == null &&
        language == null &&
        composers.isEmpty() &&
        lyricists.isEmpty() &&
        copyright == null
    ) {
      return null
    }
    return SaavnRichCredits(
      album = album,
      label = label,
      releaseDate = releaseDate,
      year = year,
      language = language,
      composers = composers,
      lyricists = lyricists,
      singers = singers,
      copyright = copyright,
    )
  }

  /**
   * Keyless JioSaavn rich-credits lookup (composer, lyricist, label, release date, language,
   * copyright). Reuses the 0ms in-memory cache populated by playback whenever available.
   */
  suspend fun lookupRichCredits(
    title: String,
    artist: String,
    durationMs: Long?,
  ): SaavnRichCredits? =
    withContext(Dispatchers.IO) {
      val key = creditsKey(title, artist)
      richCreditsCache[key]?.let { return@withContext it }
      if (isCreditsOnCooldown()) return@withContext null
      val queries = TrackMatcher.buildSearchQueries(title, artist)
      var matchedSong: JsonObject? = null
      for ((query, wantTitle, wantArtist) in queries.take(2)) {
        if (isCreditsOnCooldown()) break
        val url =
          "$SAAVN_API?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=android&p=1&n=5&q=${encode(query)}"
        val req =
          Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("Cookie", "explicit_content=1")
            .build()
        val body =
          try {
            httpClient.executeCancellable(req).use { resp ->
              if (resp.isSuccessful) {
                recordCreditsSuccess()
                resp.body?.string()
              } else {
                recordCreditsFailure(resp.code)
                null
              }
            }
          } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
          } catch (_: Exception) {
            recordCreditsFailure(null)
            null
          } ?: continue

        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: continue
        val results = root["results"] as? JsonArray ?: continue
        val candidates =
          results.mapNotNull { el ->
            val song = el as? JsonObject ?: return@mapNotNull null
            val more = song["more_info"] as? JsonObject ?: return@mapNotNull null
            val songTitle =
              decodeHtmlEntities(
                (song["title"] as? JsonPrimitive)?.contentOrNull
                  ?: (song["song"] as? JsonPrimitive)?.contentOrNull
                  ?: return@mapNotNull null,
              )
            val songArtist = decodeHtmlEntities(extractSaavnArtist(song, more))
            val durSec =
              (more["duration"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
                ?: (more["duration"] as? JsonPrimitive)?.intOrNull
            TrackMatcher.MatchCandidate(song, songTitle, songArtist, durSec)
          }
        matchedSong =
          TrackMatcher.selectBestMatch(
            candidates = candidates,
            title = wantTitle,
            artist = wantArtist,
            durationMs = durationMs,
            isAudioOnly = true,
          )
        if (matchedSong != null) break
      }
      val credits = matchedSong?.let(::extractRichCreditsFromSong)
      if (credits != null) {
        if (richCreditsCache.size > 200) richCreditsCache.clear()
        richCreditsCache[key] = credits
      }
      credits
    }

  private val httpClient =
    CadenceHttpClient.playbackResolve.newBuilder()
      .connectTimeout(4000, TimeUnit.MILLISECONDS)
      .readTimeout(5000, TimeUnit.MILLISECONDS)
      .callTimeout(7000, TimeUnit.MILLISECONDS)
      .build()

  private val bitrateProbeClient by lazy {
    httpClient.newBuilder()
      .connectTimeout(2500, TimeUnit.MILLISECONDS)
      .readTimeout(3000, TimeUnit.MILLISECONDS)
      .callTimeout(3500, TimeUnit.MILLISECONDS)
      .build()
  }

  private const val COOLDOWN_RATE_LIMIT_MS = 60_000L
  private const val COOLDOWN_FAILURE_MS = 45_000L
  private const val COOLDOWN_AUTH_REQUIRED_MS = 60_000L
  private const val FAILURE_THRESHOLD = 2
  private const val PREFS_NAME = "extra_audio_sources_health"
  private const val KEY_SAAVN_COOLDOWN_UNTIL = "saavn_cooldown_until_ms"
  private const val KEY_SAAVN_COOLDOWN_SET_AT = "saavn_cooldown_set_at_ms"
  private const val KEY_SAAVN_COOLDOWN_DURATION = "saavn_cooldown_duration_ms"

  @Volatile private var prefs: SharedPreferences? = null
  private val saavnCooldownUntilMs = AtomicLong(0L)
  private val saavnCooldownSetAtMs = AtomicLong(0L)
  private val saavnCooldownDurationMs = AtomicLong(0L)
  private val saavnFailStreak = AtomicInteger(0)
  // Isolated credits cooldown so non-critical UI metadata never disables playback resolution.
  private val creditsCooldownUntilMs = AtomicLong(0L)
  private val creditsFailStreak = AtomicInteger(0)

  private fun isCreditsOnCooldown(): Boolean =
    System.currentTimeMillis() < creditsCooldownUntilMs.get()

  private fun recordCreditsSuccess() {
    creditsFailStreak.set(0)
    creditsCooldownUntilMs.set(0L)
  }

  private fun recordCreditsFailure(code: Int?) {
    if (code == 429 || (code != null && code >= 500) || creditsFailStreak.incrementAndGet() >= FAILURE_THRESHOLD) {
      creditsCooldownUntilMs.set(System.currentTimeMillis() + COOLDOWN_FAILURE_MS)
      creditsFailStreak.set(0)
    }
  }

  fun init(context: Context) {
    val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs = sp
    val setAt = sp.getLong(KEY_SAAVN_COOLDOWN_SET_AT, 0L)
    val dur = sp.getLong(KEY_SAAVN_COOLDOWN_DURATION, 0L)
    if (
      setAt > 0L &&
        dur > 0L &&
        echo.music.iad1tya.utils.cipher.PlayerConfigStore.withinWindow(
          System.currentTimeMillis(),
          setAt,
          dur,
        )
    ) {
      saavnCooldownSetAtMs.set(setAt)
      saavnCooldownDurationMs.set(dur)
    } else {
      sp.edit()
        .remove(KEY_SAAVN_COOLDOWN_UNTIL)
        .remove(KEY_SAAVN_COOLDOWN_SET_AT)
        .remove(KEY_SAAVN_COOLDOWN_DURATION)
        .apply()
    }
  }

  fun saavnCooldownRemainingMs(now: Long = System.currentTimeMillis()): Long {
    val setAt = saavnCooldownSetAtMs.get()
    val dur = saavnCooldownDurationMs.get()
    if (setAt <= 0L || dur <= 0L) return 0L
    if (!echo.music.iad1tya.utils.cipher.PlayerConfigStore.withinWindow(now, setAt, dur)) {
      return 0L
    }
    return (dur - (now - setAt)).coerceAtLeast(0L)
  }

  private fun persistSaavnCooldown(setAtMs: Long, durationMs: Long) {
    prefs?.edit()?.let { editor ->
      if (setAtMs > 0L && durationMs > 0L) {
        editor.putLong(KEY_SAAVN_COOLDOWN_SET_AT, setAtMs)
        editor.putLong(KEY_SAAVN_COOLDOWN_DURATION, durationMs)
      } else {
        editor.remove(KEY_SAAVN_COOLDOWN_SET_AT)
        editor.remove(KEY_SAAVN_COOLDOWN_DURATION)
        editor.remove(KEY_SAAVN_COOLDOWN_UNTIL)
      }
      editor.apply()
    }
  }

  private fun isOnCooldown(cooldownUntil: AtomicLong): Boolean =
    saavnCooldownRemainingMs() > 0L

  private fun recordSuccess(streak: AtomicInteger, cooldownUntil: AtomicLong) {
    streak.set(0)
    saavnCooldownUntilMs.set(0L)
    saavnCooldownDurationMs.set(0L)
    if (saavnCooldownSetAtMs.getAndSet(0L) != 0L) {
      persistSaavnCooldown(0L, 0L)
    }
  }

  private fun recordHttpFailure(
    code: Int,
    streak: AtomicInteger,
    cooldownUntil: AtomicLong,
    retryAfterSec: Long? = null,
  ) {
    when {
      code == 401 || code == 403 -> {
        // Require threshold so a single transient VPN/WAF 403 never locks out JioSaavn.
        if (streak.incrementAndGet() >= FAILURE_THRESHOLD) {
          val now = System.currentTimeMillis()
          saavnCooldownSetAtMs.set(now)
          saavnCooldownDurationMs.set(COOLDOWN_AUTH_REQUIRED_MS)
          cooldownUntil.set(now + COOLDOWN_AUTH_REQUIRED_MS)
          streak.set(0)
          // Never persist transient 401/403 cooldowns across restarts.
        }
      }
      code == 429 || code == 503 -> {
        val dur = retryAfterSec?.coerceIn(5L, 900L)?.times(1000L) ?: COOLDOWN_RATE_LIMIT_MS
        val now = System.currentTimeMillis()
        saavnCooldownSetAtMs.set(now)
        saavnCooldownDurationMs.set(dur)
        cooldownUntil.set(now + dur)
        streak.set(0)
        persistSaavnCooldown(now, dur)
      }
      code >= 500 -> {
        val now = System.currentTimeMillis()
        saavnCooldownSetAtMs.set(now)
        saavnCooldownDurationMs.set(COOLDOWN_FAILURE_MS)
        cooldownUntil.set(now + COOLDOWN_FAILURE_MS)
        streak.set(0)
        persistSaavnCooldown(now, COOLDOWN_FAILURE_MS)
      }
      else -> recordTransportFailure(streak, cooldownUntil)
    }
  }

  private fun recordTransportFailure(streak: AtomicInteger, cooldownUntil: AtomicLong) {
    if (streak.incrementAndGet() >= FAILURE_THRESHOLD) {
      val now = System.currentTimeMillis()
      saavnCooldownSetAtMs.set(now)
      saavnCooldownDurationMs.set(COOLDOWN_FAILURE_MS)
      cooldownUntil.set(now + COOLDOWN_FAILURE_MS)
      streak.set(0)
      persistSaavnCooldown(now, COOLDOWN_FAILURE_MS)
    }
  }

  private const val SAAVN_API = "https://www.jiosaavn.com/api.php"
  private const val SAAVN_MEDIA_KEY = "38346591"
  private const val USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

  @Volatile var lastDiagnostic: String = "No tracks resolved yet"
    private set

  private fun noteDiag(msg: String) {
    lastDiagnostic = msg
    android.util.Log.i("LosslessDiag", msg)
  }

  suspend fun testJioSaavn(): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val url =
          "$SAAVN_API?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=android&p=1&n=1&q=test"
        val req =
          Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("Cookie", "explicit_content=1")
            .build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) error("HTTP ${resp.code}")
          "JioSaavn reachable (AAC up to 320 kbps)"
        }
      }
    }

  suspend fun resolveAsAddonStream(
    title: String?,
    artist: String?,
    durationMs: Long? = null,
    enableJioSaavn: Boolean,
    pinnedSaavnId: String? = null,
    bypassCooldown: Boolean = false,
  ): AddonStreamResponse? {
    val result =
      resolveStream(
        title = title.orEmpty(),
        artist = artist.orEmpty(),
        durationMs = durationMs,
        enableJioSaavn = enableJioSaavn,
        pinnedSaavnId = pinnedSaavnId,
        bypassCooldown = bypassCooldown,
      ) ?: return null
    val qTag = if (result.qualityLabel.contains("320")) "aac320" else "aac160"
    return AddonStreamResponse(
      url = result.url,
      format = "aac",
      quality = result.qualityLabel,
      streamQuality = result.qualityLabel,
      audioQuality = "HIGH",
      codec = result.codec,
      sourceTag = "saavn:$qTag",
    )
  }

  suspend fun resolveStream(
    title: String,
    artist: String,
    durationMs: Long? = null,
    enableJioSaavn: Boolean,
    pinnedSaavnId: String? = null,
    bypassCooldown: Boolean = false,
  ): ExtraStreamResult? =
    withContext(Dispatchers.IO) {
      val allowed = bypassCooldown || !isOnCooldown(saavnCooldownUntilMs)
      if (enableJioSaavn && !pinnedSaavnId.isNullOrBlank() && allowed) {
        resolveSaavnById(pinnedSaavnId)?.let {
          noteDiag("JioSaavn pinned ${it.qualityLabel}: $title ($pinnedSaavnId)")
          return@withContext it
        }
      }
      if (title.isBlank() || artist.isBlank()) return@withContext null
      val queries = TrackMatcher.buildSearchQueries(title, artist)
      if (queries.isEmpty()) return@withContext null

      if (enableJioSaavn && allowed) {
        resolveJioSaavn(queries, durationMs, bypassCooldown = bypassCooldown)?.let {
          noteDiag("JioSaavn ${it.qualityLabel}: $title")
          return@withContext it
        }
      }
      noteDiag("Fallback YouTube (no extra source hit): $title")
      null
    }

  /**
   * Lists top JioSaavn candidates for the Version Picker sheet so the user can see exact
   * durations & delta vs YouTube and pin the exact right master for any song.
   */
  suspend fun listSaavnCandidates(
    title: String,
    artist: String,
    durationMs: Long?,
  ): List<SaavnCandidate> =
    withContext(Dispatchers.IO) {
      if (title.isBlank() || isOnCooldown(saavnCooldownUntilMs)) return@withContext emptyList()
      val queries = TrackMatcher.buildSearchQueries(title, artist).ifEmpty {
        listOf(Triple(title, title, artist))
      }
      val seenIds = LinkedHashSet<String>()
      val allItems = mutableListOf<TrackMatcher.MatchCandidate<JsonObject>>()
      for ((query, _, _) in queries.take(2)) {
        val url =
          "$SAAVN_API?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=android&p=1&n=8&q=${encode(query)}"
        val req =
          Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("Cookie", "explicit_content=1")
            .build()
        val body =
          runCatching {
            httpClient.newCall(req).execute().use { resp ->
              if (resp.isSuccessful) resp.body?.string() else null
            }
          }.getOrNull() ?: continue
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: continue
        val results = root["results"] as? JsonArray ?: continue
        for (el in results) {
          val song = el as? JsonObject ?: continue
          val id = (song["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
          if (!seenIds.add(id)) continue
          val more = song["more_info"] as? JsonObject ?: continue
          val encrypted = (more["encrypted_media_url"] as? JsonPrimitive)?.contentOrNull
          if (encrypted.isNullOrBlank() || decryptSaavnUrl(encrypted) == null) continue
          val songTitle =
            decodeHtmlEntities(
              (song["title"] as? JsonPrimitive)?.contentOrNull
                ?: (song["song"] as? JsonPrimitive)?.contentOrNull
                ?: continue,
            )
          val songArtist = decodeHtmlEntities(extractSaavnArtist(song, more))
          val durSec =
            (more["duration"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
              ?: (more["duration"] as? JsonPrimitive)?.intOrNull
          allItems.add(TrackMatcher.MatchCandidate(song, songTitle, songArtist, durSec))
        }
      }
      if (allItems.isEmpty()) return@withContext emptyList()
      val ranked =
        TrackMatcher.rankCandidates(
          candidates = allItems,
          title = title,
          artist = artist,
          durationMs = durationMs,
        )
      // If strict ranking filtered out everything (e.g. >25s diff), still show top raw results
      // so the user can manually pick any version.
      val chosen =
        if (ranked.isNotEmpty()) {
          ranked.take(6).map { it.item to Pair(it.score, it.durationDiffMs) }
        } else {
          allItems.take(6).map { mc ->
            val diff =
              if (durationMs != null && durationMs > 0 && mc.durationSec != null && mc.durationSec > 0) {
                kotlin.math.abs(mc.durationSec * 1000L - durationMs)
              } else null
            mc.item to Pair(0, diff)
          }
        }
      chosen.mapNotNull { (song, meta) ->
        val id = (song["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
        val more = song["more_info"] as? JsonObject ?: return@mapNotNull null
        val songTitle =
          decodeHtmlEntities(
            (song["title"] as? JsonPrimitive)?.contentOrNull
              ?: (song["song"] as? JsonPrimitive)?.contentOrNull
              ?: return@mapNotNull null,
          )
        val songArtist = decodeHtmlEntities(extractSaavnArtist(song, more))
        val album = decodeHtmlEntities((more["album"] as? JsonPrimitive)?.contentOrNull.orEmpty())
        val durSec =
          (more["duration"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
            ?: (more["duration"] as? JsonPrimitive)?.intOrNull
        val has320 =
          (more["320kbps"] as? JsonPrimitive)?.contentOrNull.equals("true", ignoreCase = true)
        SaavnCandidate(
          id = id,
          title = songTitle,
          artist = songArtist,
          album = album,
          durationSec = durSec,
          has320 = has320,
          durationDiffMs = meta.second,
          score = meta.first,
        )
      }
    }

  private suspend fun resolveSaavnById(songId: String): ExtraStreamResult? =
    try {
      val url =
        "$SAAVN_API?__call=song.getDetails&_format=json&_marker=0&api_version=4&ctx=android&pids=${encode(songId)}"
      val req =
        Request.Builder()
          .url(url)
          .header("Accept", "application/json")
          .header("User-Agent", USER_AGENT)
          .header("Cookie", "explicit_content=1")
          .build()
      val body =
        httpClient.executeCancellable(req).use { resp ->
          if (resp.isSuccessful) {
            recordSuccess(saavnFailStreak, saavnCooldownUntilMs)
            resp.body?.string()
          } else {
            val retryAfter = resp.header("Retry-After")?.trim()?.toLongOrNull()
            recordHttpFailure(resp.code, saavnFailStreak, saavnCooldownUntilMs, retryAfter)
            null
          }
        }
      val root = body?.let { json.parseToJsonElement(it) as? JsonObject }
      val song =
        root?.let {
          (it["songs"] as? JsonArray)?.firstOrNull() as? JsonObject
            ?: it[songId] as? JsonObject
        }
      song?.let { buildStreamResultFromSong(it) }
    } catch (ce: kotlinx.coroutines.CancellationException) {
      throw ce
    } catch (_: Exception) {
      null
    }

  private suspend fun buildStreamResultFromSong(song: JsonObject): ExtraStreamResult? {
    val more = song["more_info"] as? JsonObject ?: return null
    val encrypted =
      (more["encrypted_media_url"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        ?: return null
    val decrypted = decryptSaavnUrl(encrypted) ?: return null
    val has320 =
      (more["320kbps"] as? JsonPrimitive)?.contentOrNull.equals("true", ignoreCase = true)
    val bestUrl = if (has320) upgradeSaavnBitrate(decrypted, 320) else decrypted
    val got320 = has320 && bestUrl.contains("_320.", ignoreCase = true)
    return ExtraStreamResult(
      url = bestUrl,
      sourceName = "JioSaavn",
      qualityLabel = if (got320) "AAC 320" else "AAC 160",
      codec = "AAC",
      providerTrackId = (song["id"] as? JsonPrimitive)?.contentOrNull,
    )
  }

  private suspend fun resolveJioSaavn(
    queries: List<Triple<String, String, String>>,
    durationMs: Long?,
    bypassCooldown: Boolean = false,
  ): ExtraStreamResult? =
    try {
      var matchedSong: JsonObject? = null
      for ((query, wantTitle, wantArtist) in queries.take(2)) {
        if (!bypassCooldown && isOnCooldown(saavnCooldownUntilMs)) break
        val url =
          "$SAAVN_API?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=android&p=1&n=5&q=${encode(query)}"
        val req =
          Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .header("Cookie", "explicit_content=1")
            .build()
        val body =
          try {
            httpClient.executeCancellable(req).use { resp ->
              if (resp.isSuccessful) {
                recordSuccess(saavnFailStreak, saavnCooldownUntilMs)
                resp.body?.string()
              } else {
                val retryAfter = resp.header("Retry-After")?.trim()?.toLongOrNull()
                recordHttpFailure(resp.code, saavnFailStreak, saavnCooldownUntilMs, retryAfter)
                null
              }
            }
          } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
          } catch (_: Exception) {
            recordTransportFailure(saavnFailStreak, saavnCooldownUntilMs)
            null
          } ?: continue

        val root = json.parseToJsonElement(body) as? JsonObject ?: continue
        val results = root["results"] as? JsonArray ?: continue
        val candidates =
          results.mapNotNull { el ->
            val song = el as? JsonObject ?: return@mapNotNull null
            val more = song["more_info"] as? JsonObject ?: return@mapNotNull null
            val encrypted =
              (more["encrypted_media_url"] as? JsonPrimitive)?.contentOrNull?.takeIf {
                it.isNotBlank()
              } ?: return@mapNotNull null
            if (decryptSaavnUrl(encrypted) == null) return@mapNotNull null

            val songTitle =
              decodeHtmlEntities(
                (song["title"] as? JsonPrimitive)?.contentOrNull
                  ?: (song["song"] as? JsonPrimitive)?.contentOrNull
                  ?: return@mapNotNull null,
              )
            val songArtist = decodeHtmlEntities(extractSaavnArtist(song, more))
            val durSec =
              (more["duration"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
                ?: (more["duration"] as? JsonPrimitive)?.intOrNull
            TrackMatcher.MatchCandidate(song, songTitle, songArtist, durSec)
          }
        matchedSong =
          TrackMatcher.selectBestMatch(
            candidates = candidates,
            title = wantTitle,
            artist = wantArtist,
            durationMs = durationMs,
            isAudioOnly = true,
          )
        if (matchedSong != null) break
      }

      val song = matchedSong
      if (song != null) {
        extractRichCreditsFromSong(song)?.let { credits ->
          queries.firstOrNull()?.let { (_, wantTitle, wantArtist) ->
            if (richCreditsCache.size > 200) richCreditsCache.clear()
            richCreditsCache[creditsKey(wantTitle, wantArtist)] = credits
          }
        }
        buildStreamResultFromSong(song)
      } else {
        null
      }
    } catch (ce: kotlinx.coroutines.CancellationException) {
      throw ce
    } catch (_: Exception) {
      null
    }

  private fun extractSaavnArtist(song: JsonObject, more: JsonObject): String {
    val artistMap = more["artistMap"] as? JsonObject
    val primary = artistMap?.get("primary_artists") as? JsonArray
    val primaryNames =
      primary
        ?.mapNotNull { el ->
          ((el as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull?.takeIf {
            it.isNotBlank()
          }
        }
        .orEmpty()
    if (primaryNames.isNotEmpty()) return primaryNames.joinToString(", ")

    val singers = (more["singers"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    if (singers != null) return singers

    return (song["subtitle"] as? JsonPrimitive)?.contentOrNull.orEmpty()
  }

  private fun decodeHtmlEntities(value: String): String =
    value
      .replace("&amp;", "&")
      .replace("&quot;", "\"")
      .replace("&#039;", "'")
      .replace("&apos;", "'")
      .replace("&lt;", "<")
      .replace("&gt;", ">")

  private fun decryptSaavnUrl(encrypted: String): String? =
    runCatching {
      val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
      cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(SAAVN_MEDIA_KEY.toByteArray(), "DES"))
      val rawBytes = Base64.decode(encrypted.trim(), Base64.DEFAULT)
      String(cipher.doFinal(rawBytes), Charsets.UTF_8).trim()
    }.getOrNull()?.let { url ->
      when {
        url.startsWith("https://", ignoreCase = true) -> url
        url.startsWith("http://", ignoreCase = true) -> "https://" + url.removePrefix("http://")
        else -> null
      }
    }

  private suspend fun upgradeSaavnBitrate(url: String, kbps: Int): String {
    val pattern = Regex("_(12|48|96|160|320)\\.(mp4|m4a|aac|mp3)(?=[?#]|$)", RegexOption.IGNORE_CASE)
    val match = pattern.find(url) ?: return url
    val candidate = url.replaceRange(match.range, "_$kbps.${match.groupValues[2]}")
    val req =
      Request.Builder()
        .url(candidate)
        .header("User-Agent", USER_AGENT)
        // Probe first 64 KB (not 2 bytes) so truncated/stub edge responses do not pass.
        .header("Range", "bytes=0-65535")
        .build()
    val ok =
      try {
        bitrateProbeClient.executeCancellable(req).use { resp ->
          val ct = resp.header("Content-Type")?.lowercase().orEmpty()
          val statusOk = resp.code == 206 || resp.code == 200
          val typeOk =
            !echo.music.iad1tya.net.HttpSafety.looksLikeHtmlChallenge(ct, "") &&
              (ct.isEmpty() || ct.startsWith("audio/") || ct.startsWith("video/") || ct.contains("octet-stream"))
          val declaredLen = resp.body?.contentLength() ?: -1L
          val hasBytes =
            if (declaredLen >= 0L) {
              declaredLen >= 1024L
            } else {
              // Chunked HTTP/2 responses report contentLength == -1; verify >= 1024 readable bytes.
              val stream = resp.body?.byteStream()
              val buf = ByteArray(1024)
              var read = 0
              if (stream != null) {
                while (read < buf.size) {
                  val n = stream.read(buf, read, buf.size - read)
                  if (n <= 0) break
                  read += n
                }
              }
              read >= 1024
            }
          statusOk && typeOk && hasBytes
        }
      } catch (ce: kotlinx.coroutines.CancellationException) {
        throw ce
      } catch (_: Exception) {
        false
      }
    return if (ok) candidate else url
  }

  private fun encode(text: String): String =
    URLEncoder.encode(text, "UTF-8").replace("+", "%20")
}
