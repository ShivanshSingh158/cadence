package echo.music.iad1tya.data.sources.metadata

import android.content.Context
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.net.CadenceHttpClient
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Request
import timber.log.Timber

@Serializable
data class VerifiedSocialLink(
  val label: String,
  val url: String,
)

@Serializable
data class VerifiedArtistFacts(
  val qId: String = "",
  val origin: String? = null,
  val activeSinceYear: Int? = null,
  val officialLinks: List<VerifiedSocialLink> = emptyList(),
  val bioFallback: String? = null,
  val tags: List<String> = emptyList(),
)

/**
 * Keyless read-only Wikidata client.
 *
 * SAFETY RULE: NEVER fuzzy-searches Wikidata by artist name (prevents wrong-person/movie collisions).
 * Callers must pass a verified `Q-ID` resolved from either:
 * 1. MusicBrainz artist `url-rels` (`type == "wikidata"`), OR
 * 2. Wikipedia's `pageprops.wikibase_item` for an already-verified music page.
 */
class WikidataClient(
  private val baseUrl: String = "https://www.wikidata.org/w/api.php",
  private val userAgent: String =
    "CadenceMusic/${BuildConfig.VERSION_NAME} (https://github.com/ShivanshSingh158/cadence)",
  private val clockMs: () -> Long = { System.currentTimeMillis() },
  private val cooldownStore: MusicBrainzClient.CooldownStore? = null,
  private val httpGet: suspend (url: String, userAgent: String) -> MetadataHttpResponse =
    ::defaultHttpGet,
) {
  private val cooldownUntilMs = AtomicLong(cooldownStore?.getCooldownUntilMs() ?: 0L)
  private val failStreak = AtomicInteger(0)

  fun isCircuitOpen(): Boolean {
    val until = cooldownUntilMs.get()
    if (until <= 0L) return false
    if (clockMs() >= until) {
      cooldownUntilMs.set(0L)
      cooldownStore?.setCooldownUntilMs(0L)
      return false
    }
    return true
  }

  suspend fun fetchArtistFacts(qId: String?): MetadataLookupResult<VerifiedArtistFacts> {
    val validQId = qId?.trim()?.uppercase()?.takeIf { QID_REGEX.matches(it) }
      ?: return MetadataLookupResult.NotFound
    if (isCircuitOpen()) return MetadataLookupResult.Error

    val url = "$baseUrl?action=wbgetentities&ids=$validQId&props=claims|labels&languages=en&format=json"
    val resp = executeGet(url) ?: return MetadataLookupResult.Error
    if (resp.code == 404) return MetadataLookupResult.NotFound
    if (resp.code !in 200..299 || resp.body.isNullOrBlank()) return MetadataLookupResult.Error

    val parsed = parseEntity(resp.body, validQId) ?: return MetadataLookupResult.NotFound

    // Optionally resolve origin place label (single batched lookup only if an origin Q-ID exists)
    val originQId = extractOriginQId(resp.body, validQId)
    val originLabel =
      if (originQId != null && !isCircuitOpen()) {
        fetchLabel(originQId)
      } else null

    return MetadataLookupResult.Found(parsed.copy(origin = originLabel))
  }

  private suspend fun fetchLabel(qId: String): String? {
    if (!QID_REGEX.matches(qId)) return null
    val url = "$baseUrl?action=wbgetentities&ids=$qId&props=labels&languages=en&format=json"
    val resp = executeGet(url) ?: return null
    if (resp.code !in 200..299 || resp.body.isNullOrBlank()) return null
    val root = runCatching { json.parseToJsonElement(resp.body) as? JsonObject }.getOrNull() ?: return null
    return ((root["entities"] as? JsonObject)?.get(qId) as? JsonObject)
      ?.let { it["labels"] as? JsonObject }
      ?.let { it["en"] as? JsonObject }
      ?.str("value")
      ?.takeIf { it.isNotBlank() }
  }

  private suspend fun executeGet(url: String): MetadataHttpResponse? {
    if (isCircuitOpen()) return null
    return try {
      val resp = httpGet(url, userAgent)
      when {
        resp.code in 200..299 || resp.code == 404 -> failStreak.set(0)
        resp.code == 429 || resp.code == 503 -> {
          val retryAfterMs = (resp.retryAfterSeconds ?: 0L).coerceAtLeast(0L) * 1000L
          tripCircuit(maxOf(COOLDOWN_RATE_LIMIT_MS, retryAfterMs))
        }
        resp.code >= 500 -> recordFailure()
      }
      resp
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Timber.tag(TAG).w("Wikidata request failed: ${e.message}")
      recordFailure()
      null
    }
  }

  private fun recordFailure() {
    if (failStreak.incrementAndGet() >= FAILURE_THRESHOLD) {
      failStreak.set(0)
      tripCircuit(COOLDOWN_ERROR_MS)
    }
  }

  private fun tripCircuit(durationMs: Long) {
    val until = clockMs() + durationMs
    cooldownUntilMs.set(until)
    cooldownStore?.setCooldownUntilMs(until)
    Timber.tag(TAG).w("Wikidata circuit open for ${durationMs / 1000L}s")
  }

  companion object {
    private const val TAG = "MetadataEnrichment"
    const val COOLDOWN_RATE_LIMIT_MS = 30L * 60_000L
    const val COOLDOWN_ERROR_MS = 15L * 60_000L
    private const val FAILURE_THRESHOLD = 2
    private const val PREFS_NAME = "metadata_enrichment_health"
    private const val KEY_WD_COOLDOWN = "wd_cooldown_until_ms"

    private val QID_REGEX = Regex("^Q\\d+$")
    private val YEAR_REGEX = Regex("\\+?(\\d{4})-")
    private val SAFE_HANDLE_REGEX = Regex("^[A-Za-z0-9._-]+$")
    private val json = Json { ignoreUnknownKeys = true }

    private val ALLOWED_SOCIAL_HOSTS =
      setOf(
        "instagram.com",
        "www.instagram.com",
        "x.com",
        "twitter.com",
        "www.twitter.com",
        "facebook.com",
        "www.facebook.com",
        "youtube.com",
        "www.youtube.com",
        "open.spotify.com",
        "en.wikipedia.org",
      )

    private val sharedHttpClient by lazy {
      CadenceHttpClient.base
        .newBuilder()
        .connectTimeout(4_000, TimeUnit.MILLISECONDS)
        .readTimeout(6_000, TimeUnit.MILLISECONDS)
        .callTimeout(7_500, TimeUnit.MILLISECONDS)
        .build()
    }

    @Volatile private var defaultInstance: WikidataClient? = null

    fun init(context: Context) {
      val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      defaultInstance =
        WikidataClient(
          cooldownStore = MusicBrainzClient.SharedPrefsCooldownStore(sp, KEY_WD_COOLDOWN),
        )
    }

    val instance: WikidataClient
      get() = defaultInstance ?: WikidataClient().also { defaultInstance = it }

    internal suspend fun defaultHttpGet(url: String, userAgent: String): MetadataHttpResponse =
      withContext(Dispatchers.IO) {
        val req =
          Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", userAgent)
            .build()
        sharedHttpClient.newCall(req).execute().use { resp ->
          val retryAfter = resp.header("Retry-After")?.toLongOrNull()
          MetadataHttpResponse(
            code = resp.code,
            body = resp.body?.string(),
            retryAfterSeconds = retryAfter,
          )
        }
      }

    internal fun parseEntity(jsonBody: String, qId: String): VerifiedArtistFacts? {
      val root = runCatching { json.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull() ?: return null
      val entity = (root["entities"] as? JsonObject)?.get(qId) as? JsonObject ?: return null
      if (entity["missing"] != null) return null
      val claims = entity["claims"] as? JsonObject ?: return null

      // Birth year (P569) or formed/inception year (P571)
      val year =
        extractYearClaim(claims, "P571")
          ?: extractYearClaim(claims, "P569")

      val links = mutableListOf<VerifiedSocialLink>()
      // Official website (P856) — strictly HTTPS with valid host
      extractStringClaim(claims, "P856")?.let { rawUrl ->
        sanitizeOfficialHttpsUrl(rawUrl)?.let { safeUrl ->
          links.add(VerifiedSocialLink(label = "Website", url = safeUrl))
        }
      }
      // Instagram (P2003)
      extractStringClaim(claims, "P2003")?.takeIf { SAFE_HANDLE_REGEX.matches(it) }?.let { handle ->
        links.add(VerifiedSocialLink(label = "Instagram", url = "https://www.instagram.com/$handle/"))
      }
      // X / Twitter (P2002)
      extractStringClaim(claims, "P2002")?.takeIf { SAFE_HANDLE_REGEX.matches(it) }?.let { handle ->
        links.add(VerifiedSocialLink(label = "X (Twitter)", url = "https://x.com/$handle"))
      }
      // Spotify artist ID (P1902)
      extractStringClaim(claims, "P1902")?.takeIf { SAFE_HANDLE_REGEX.matches(it) }?.let { id ->
        links.add(VerifiedSocialLink(label = "Spotify", url = "https://open.spotify.com/artist/$id"))
      }

      return VerifiedArtistFacts(
        qId = qId,
        origin = null,
        activeSinceYear = year,
        officialLinks = links.filter { isSafeExternalUrl(it.url) }.distinctBy { it.label },
      )
    }

    internal fun extractOriginQId(jsonBody: String, qId: String): String? {
      val root = runCatching { json.parseToJsonElement(jsonBody) as? JsonObject }.getOrNull() ?: return null
      val claims =
        ((root["entities"] as? JsonObject)?.get(qId) as? JsonObject)?.get("claims") as? JsonObject
          ?: return null
      return extractEntityIdClaim(claims, "P740") // location of formation (bands)
        ?: extractEntityIdClaim(claims, "P19") // place of birth (solo artists)
    }

    internal fun isSafeExternalUrl(rawUrl: String): Boolean {
      val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
      if (!uri.scheme.equals("https", ignoreCase = true)) return false
      val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() && it.contains('.') } ?: return false
      // Block IP literals / localhost
      if (host == "localhost" || host.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$"))) return false
      return true
    }

    internal fun sanitizeOfficialHttpsUrl(rawUrl: String): String? {
      val trimmed = rawUrl.trim()
      val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
      val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() && it.contains('.') } ?: return null
      if (!uri.scheme.equals("https", ignoreCase = true)) return null
      if (host == "localhost" || host.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$"))) return null
      // Ensure official links either match allowlisted hosts or are clean non-redirect HTTPS URLs
      if (host in ALLOWED_SOCIAL_HOSTS) return trimmed
      return if (uri.userInfo == null && trimmed.length <= 200) trimmed else null
    }

    private fun extractStringClaim(claims: JsonObject, prop: String): String? =
      (claims[prop] as? JsonArray)
        ?.firstOrNull()
        ?.let { it as? JsonObject }
        ?.let { it["mainsnak"] as? JsonObject }
        ?.let { it["datavalue"] as? JsonObject }
        ?.str("value")
        ?.trim()
        ?.takeIf { it.isNotBlank() }

    private fun extractEntityIdClaim(claims: JsonObject, prop: String): String? =
      (claims[prop] as? JsonArray)
        ?.firstOrNull()
        ?.let { it as? JsonObject }
        ?.let { it["mainsnak"] as? JsonObject }
        ?.let { it["datavalue"] as? JsonObject }
        ?.let { it["value"] as? JsonObject }
        ?.str("id")
        ?.takeIf { QID_REGEX.matches(it) }

    private fun extractYearClaim(claims: JsonObject, prop: String): Int? {
      val timeStr =
        (claims[prop] as? JsonArray)
          ?.firstOrNull()
          ?.let { it as? JsonObject }
          ?.let { it["mainsnak"] as? JsonObject }
          ?.let { it["datavalue"] as? JsonObject }
          ?.let { it["value"] as? JsonObject }
          ?.str("time")
          ?: return null
      return YEAR_REGEX.find(timeStr)?.groupValues?.get(1)?.toIntOrNull()
        ?.takeIf { it in 1900..2100 }
    }

    private fun JsonObject.str(key: String): String? =
      (this[key] as? JsonPrimitive)?.contentOrNull
  }
}
