package echo.music.iad1tya.data.sources.dictionary

import echo.music.iad1tya.net.CadenceHttpClient
import echo.music.iad1tya.net.ProviderCircuitBreaker
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

data class DictionaryDefinition(
  val definition: String,
  val example: String? = null,
)

data class DictionaryMeaning(
  val partOfSpeech: String,
  val definitions: List<DictionaryDefinition>,
)

data class DictionaryEntry(
  val word: String,
  val phonetic: String? = null,
  val audioUrl: String? = null,
  val meanings: List<DictionaryMeaning>,
)

sealed interface DictionaryResult {
  data class Found(val entry: DictionaryEntry) : DictionaryResult
  data object NotFound : DictionaryResult
  data object Unavailable : DictionaryResult
}

/**
 * Zero-key, crash-proof English dictionary client powered by Free Dictionary API
 * (`https://api.dictionaryapi.dev/api/v2/entries/en/<word>`).
 *
 * Strictly lazy-only (never called during playback), bounded by 3s timeouts, protected by
 * [ProviderCircuitBreaker], and validates returned word + audio host before exposing data.
 */
object DictionaryClient {
  private const val PROVIDER_KEY = "free_dictionary_api"
  private const val BASE_URL = "https://api.dictionaryapi.dev/api/v2/entries/en/"
  private const val MAX_CACHE_ENTRIES = 128
  private const val REQUEST_TIMEOUT_MS = 3_000L

  private val WORD_STRIP_REGEX = Regex("^[^\\p{L}'-]+|[^\\p{L}'-]+$")
  private val VALID_LATIN_WORD_REGEX = Regex("^[a-z][a-z'-]{1,31}$")
  private val TOKEN_SPLIT_REGEX = Regex("\\s+")

  private val defaultClient: OkHttpClient by lazy {
    CadenceHttpClient.base
      .newBuilder()
      .connectTimeout(2_500L, TimeUnit.MILLISECONDS)
      .readTimeout(REQUEST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
      .callTimeout(REQUEST_TIMEOUT_MS, TimeUnit.MILLISECONDS)
      .build()
  }

  private val defaultBreaker =
    ProviderCircuitBreaker(
      failureThreshold = 3,
      cooldownMs = 60_000L,
    )

  private val cache =
    object : LinkedHashMap<String, DictionaryResult>(MAX_CACHE_ENTRIES, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DictionaryResult>?): Boolean =
        size > MAX_CACHE_ENTRIES
    }

  /**
   * Sanitizes a single token for English dictionary lookup. Returns `null` for punctuation,
   * numbers, emojis, 1-letter tokens, or non-Latin scripts.
   */
  fun sanitizeWord(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.any { it.isDigit() }) return null
    val cleaned = trimmed.replace(WORD_STRIP_REGEX, "").lowercase(Locale.ROOT)
    if (!VALID_LATIN_WORD_REGEX.matches(cleaned)) return null
    return cleaned
  }

  /**
   * Extracts distinct, lookup-eligible word chips from a lyric line while preserving order.
   */
  fun extractWordsFromLine(line: String, maxWords: Int = 18): List<String> {
    if (line.isBlank()) return emptyList()
    val seen = LinkedHashSet<String>()
    for (rawToken in line.split(TOKEN_SPLIT_REGEX)) {
      val clean = sanitizeWord(rawToken) ?: continue
      seen.add(clean)
      if (seen.size >= maxWords) break
    }
    return seen.toList()
  }

  /**
   * Validates and normalizes an audio pronunciation URL to HTTPS on an expected host.
   */
  fun sanitizeAudioUrl(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val normalized =
      when {
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        else -> return null
      }
    val host = normalized.toHttpUrlOrNull()?.host?.lowercase(Locale.ROOT) ?: return null
    val allowed =
      host == "ssl.gstatic.com" ||
        host.endsWith(".gstatic.com") ||
        host == "api.dictionaryapi.dev" ||
        host.endsWith(".dictionaryapi.dev") ||
        host == "upload.wikimedia.org"
    return if (allowed) normalized else null
  }

  /**
   * Parses and strictly validates the Free Dictionary JSON payload.
   * Returns `null` if the response does not match [expectedWord] or contains no definitions.
   */
  fun parseResponse(jsonBody: String, expectedWord: String): DictionaryEntry? {
    return runCatching {
        val arr = JSONArray(jsonBody)
        if (arr.length() == 0) return null
        val obj = arr.optJSONObject(0) ?: return null
        val returnedWord = obj.optString("word").trim()
        if (returnedWord.isEmpty() || !returnedWord.equals(expectedWord, ignoreCase = true)) {
          return null
        }

        var phoneticText = obj.optString("phonetic").trim().takeIf { it.isNotEmpty() }
        var audioUrl: String? = null
        val phonetics = obj.optJSONArray("phonetics")
        if (phonetics != null) {
          for (i in 0 until phonetics.length()) {
            val ph = phonetics.optJSONObject(i) ?: continue
            if (phoneticText == null) {
              phoneticText = ph.optString("text").trim().takeIf { it.isNotEmpty() }
            }
            if (audioUrl == null) {
              audioUrl = sanitizeAudioUrl(ph.optString("audio"))
            }
            if (phoneticText != null && audioUrl != null) break
          }
        }

        val meaningsJson = obj.optJSONArray("meanings") ?: return null
        val meanings = mutableListOf<DictionaryMeaning>()
        for (i in 0 until meaningsJson.length()) {
          if (meanings.size >= 2) break
          val m = meaningsJson.optJSONObject(i) ?: continue
          val pos = m.optString("partOfSpeech").trim().ifEmpty { "word" }
          val defsJson = m.optJSONArray("definitions") ?: continue
          val defs = mutableListOf<DictionaryDefinition>()
          for (j in 0 until defsJson.length()) {
            if (defs.size >= 2) break
            val d = defsJson.optJSONObject(j) ?: continue
            val text = d.optString("definition").trim()
            if (text.isEmpty()) continue
            val example = d.optString("example").trim().takeIf { it.isNotEmpty() }
            defs.add(DictionaryDefinition(definition = text, example = example))
          }
          if (defs.isNotEmpty()) {
            meanings.add(DictionaryMeaning(partOfSpeech = pos, definitions = defs))
          }
        }

        if (meanings.isEmpty()) return null
        DictionaryEntry(
          word = returnedWord,
          phonetic = phoneticText,
          audioUrl = audioUrl,
          meanings = meanings,
        )
      }
      .getOrNull()
  }

  /**
   * Looks up [rawWord] on Free Dictionary API.
   * Accepts injectable [client], [breaker], [baseUrl], and [useCache] for deterministic unit tests.
   */
  suspend fun lookupEnglish(
    rawWord: String,
    client: OkHttpClient = defaultClient,
    breaker: ProviderCircuitBreaker = defaultBreaker,
    baseUrl: String = BASE_URL,
    useCache: Boolean = true,
  ): DictionaryResult {
    val word = sanitizeWord(rawWord) ?: return DictionaryResult.NotFound
    if (useCache) {
      synchronized(cache) {
        cache[word]?.let { return it }
      }
    }
    if (!breaker.isAllowed(PROVIDER_KEY)) {
      return DictionaryResult.Unavailable
    }

    val result =
      withContext(Dispatchers.IO) {
        withTimeoutOrNull(REQUEST_TIMEOUT_MS + 300L) {
          val encoded = URLEncoder.encode(word, "UTF-8")
          val request =
            Request.Builder()
              .url("$baseUrl$encoded")
              .header("Accept", "application/json")
              .header("User-Agent", "CadenceMusic/1.0 (Android)")
              .build()
          try {
            client.newCall(request).execute().use { resp ->
              when {
                resp.code == 404 -> {
                  breaker.recordSuccess(PROVIDER_KEY)
                  DictionaryResult.NotFound
                }
                resp.code == 429 || resp.code >= 500 -> {
                  breaker.recordFailure(PROVIDER_KEY)
                  DictionaryResult.Unavailable
                }
                !resp.isSuccessful -> DictionaryResult.Unavailable
                else -> {
                  val body = resp.body?.string().orEmpty()
                  val entry = parseResponse(body, word)
                  breaker.recordSuccess(PROVIDER_KEY)
                  if (entry != null) DictionaryResult.Found(entry) else DictionaryResult.NotFound
                }
              }
            }
          } catch (_: SocketTimeoutException) {
            breaker.recordFailure(PROVIDER_KEY)
            DictionaryResult.Unavailable
          } catch (_: IOException) {
            breaker.recordFailure(PROVIDER_KEY)
            DictionaryResult.Unavailable
          } catch (ce: CancellationException) {
            throw ce
          } catch (_: Exception) {
            DictionaryResult.Unavailable
          }
        }
          ?: run {
            breaker.recordFailure(PROVIDER_KEY)
            DictionaryResult.Unavailable
          }
      }

    if (useCache && result !is DictionaryResult.Unavailable) {
      synchronized(cache) {
        cache[word] = result
      }
    }
    return result
  }

  internal fun clearCacheForTest() {
    synchronized(cache) { cache.clear() }
  }
}
