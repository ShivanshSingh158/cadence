package echo.music.iad1tya.net

/**
 * Lightweight response classifier & HTML/WAF challenge guard shared across API clients.
 * Prevents HTTP `200 OK` HTML challenge pages (Cloudflare, captive portals, consent walls)
 * from being parsed as JSON or poisoned into disk/negative caches.
 */
object HttpSafety {
  sealed interface ApiPayloadResult<out T> {
    data class Ok<T>(val value: T) : ApiPayloadResult<T>
    data class Blocked(val reason: String) : ApiPayloadResult<Nothing>
    data class RateLimited(val retryAfterSec: Long) : ApiPayloadResult<Nothing>
    data class SchemaDrift(val reason: String) : ApiPayloadResult<Nothing>
    data class AuthInvalid(val statusCode: Int, val reason: String) : ApiPayloadResult<Nothing>
    data class TransientError(val statusCode: Int, val reason: String) : ApiPayloadResult<Nothing>
  }

  /**
   * Returns true if [contentType] or [body] indicates an HTML/challenge/interstitial page
   * rather than a JSON payload.
   */
  fun looksLikeHtmlChallenge(contentType: String?, body: String): Boolean {
    val ct = contentType?.lowercase().orEmpty()
    if (ct.contains("text/html") || ct.contains("application/xhtml")) return true
    val trimmed = body.trimStart()
    if (trimmed.isEmpty()) return false
    val head = trimmed.take(256).lowercase()
    return head.startsWith("<!doctype html") ||
      head.startsWith("<html") ||
      head.startsWith("<?xml") ||
      head.contains("just a moment...") ||
      head.contains("cf-browser-verification") ||
      head.contains("attention required")
  }

  /**
   * Classifies an HTTP response before attempting JSON deserialization.
   * Returns `null` only when status is 2xx and body looks plausibly JSON; otherwise returns a typed error.
   */
  fun classifyBeforeJsonParse(
    statusCode: Int,
    contentType: String?,
    body: String,
    retryAfterHeader: String? = null,
  ): ApiPayloadResult<Nothing>? =
    when {
      statusCode == 401 -> ApiPayloadResult.AuthInvalid(401, "HTTP 401")
      statusCode == 429 -> {
        val retryAfter = retryAfterHeader?.trim()?.toLongOrNull()?.coerceIn(1L, 3600L) ?: 60L
        ApiPayloadResult.RateLimited(retryAfter)
      }
      statusCode == 403 -> {
        if (looksLikeHtmlChallenge(contentType, body)) {
          ApiPayloadResult.Blocked("HTTP 403 HTML challenge")
        } else {
          ApiPayloadResult.AuthInvalid(403, "HTTP 403")
        }
      }
      statusCode !in 200..299 -> ApiPayloadResult.TransientError(statusCode, "HTTP $statusCode")
      body.isBlank() -> ApiPayloadResult.SchemaDrift("Empty response body")
      looksLikeHtmlChallenge(contentType, body) ->
        ApiPayloadResult.Blocked("HTTP $statusCode returned HTML instead of JSON")
      else -> {
        val firstChar = body.trimStart().firstOrNull()
        if (firstChar != '{' && firstChar != '[') {
          ApiPayloadResult.SchemaDrift("HTTP $statusCode non-JSON prefix: '$firstChar'")
        } else {
          null
        }
      }
    }

  private val SHA256_HEX_REGEX = Regex("^[0-9a-f]{64}$")

  fun isValidSha256Hex(candidate: String): Boolean = SHA256_HEX_REGEX.matches(candidate.trim().lowercase())
}
