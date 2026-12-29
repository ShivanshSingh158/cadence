package echo.music.iad1tya.canvas

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient

private inline fun <T> runSuspendCatching(block: () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (ce: CancellationException) {
    throw ce
  } catch (t: Throwable) {
    Result.failure(t)
  }

object AppleMusicTokenProvider {
  @Volatile var sharedOkHttpClient: OkHttpClient? = null
  @Volatile private var cachedClientPair: Pair<OkHttpClient?, HttpClient>? = null
  private val clientLock = Any()

  @Volatile var tokenOverride: String? = null
  private var cachedToken: String? = null
  private var tokenExpiry: Long = 0L
  private val mutex = Mutex()

  private const val USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

  private val BUNDLE_REGEX = Regex("""/assets/index[^"'\s]*\.js""")
  private val TOKEN_REGEX = Regex("""eyJ[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""")

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  private val httpClient: HttpClient
    get() {
      val base = sharedOkHttpClient
      cachedClientPair?.let { if (it.first === base) return it.second }
      return synchronized(clientLock) {
        cachedClientPair?.let { if (it.first === base) return@synchronized it.second }
        HttpClient(OkHttp) {
          engine {
            if (base != null) {
              preconfigured = base
            }
          }
          install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 15_000
            socketTimeoutMillis = 15_000
          }
          expectSuccess = false
        }.also { cachedClientPair = base to it }
      }
    }

  suspend fun clearToken() {
    mutex.withLock {
      cachedToken = null
      tokenExpiry = 0L
    }
  }

  suspend fun getToken(): String {
    return mutex.withLock {
      val override = tokenOverride?.takeIf { it.count { c -> c == '.' } == 2 }
      val now = System.currentTimeMillis()
      if (override != null && decodeJwtExpiryMs(override) > now + 60_000L) {
        return@withLock override
      }
      if (cachedToken != null && tokenExpiry > now + 300_000L) {
        return@withLock cachedToken!!
      }
      try {
        val token = fetchLiveToken()
        if (!token.isNullOrBlank()) {
          cachedToken = token
          return@withLock token
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        // Dynamic fetch unavailable; return empty token without falling back to a hardcoded JWT
      }
      cachedToken = null
      tokenExpiry = now + 5 * 60_000L
      ""
    }
  }

  internal fun decodeJwtExpiryMs(jwt: String): Long =
    runCatching {
      val parts = jwt.split('.')
      if (parts.size != 3) return@runCatching 0L
      val payloadJson = String(Base64.getUrlDecoder().decode(parts[1]))
      val obj = json.parseToJsonElement(payloadJson).jsonObject
      obj["exp"]?.jsonPrimitive?.content?.toLongOrNull()?.times(1000L) ?: 0L
    }.getOrDefault(0L)

  private suspend fun fetchLiveToken(): String? {
    val candidateUrls = listOf("https://music.apple.com/us/browse", "https://beta.music.apple.com")

    for (pageUrl in candidateUrls) {
      try {
        val htmlResponse =
          httpClient.get(pageUrl) {
            header("User-Agent", USER_AGENT)
            header("Accept", "text/html")
          }
        val htmlBody = htmlResponse.bodyAsText()
        val bundleMatch = BUNDLE_REGEX.find(htmlBody)?.value ?: continue
        val jsUrl =
          if (bundleMatch.startsWith("http")) bundleMatch else "https://music.apple.com$bundleMatch"

        val jsResponse =
          httpClient.get(jsUrl) {
            header("User-Agent", USER_AGENT)
          }
        val jsBody = jsResponse.bodyAsText()

        val now = System.currentTimeMillis()

        val validToken =
          TOKEN_REGEX
            .findAll(jsBody)
            .mapNotNull { match ->
              val candidate = match.value
              runCatching {
                val parts = candidate.split('.')
                if (parts.size != 3) return@runCatching null
                val payloadJson = String(Base64.getUrlDecoder().decode(parts[1]))
                val obj = json.parseToJsonElement(payloadJson).jsonObject
                val iss = obj["iss"]?.jsonPrimitive?.content
                val exp = obj["exp"]?.jsonPrimitive?.content?.toLongOrNull()?.times(1000L) ?: 0L
                if (iss == "AMPWebPlay" && exp > now + 300_000L) {
                  candidate to exp
                } else null
              }
                .getOrNull()
            }
            .maxByOrNull { it.second }

        if (validToken != null) {
          tokenExpiry = validToken.second
          return validToken.first
        }
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        continue
      }
    }
    return null
  }
}
