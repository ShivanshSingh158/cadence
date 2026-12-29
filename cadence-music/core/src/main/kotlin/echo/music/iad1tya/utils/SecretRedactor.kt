package echo.music.iad1tya.utils

import java.net.URI
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Centralized, zero-allocation-friendly privacy redactor for logs, ring-buffer breadcrumbs,
 * crash reports, and exported debug reports.
 *
 * Never lets auth tokens, cookies, API keys, signed stream URLs, emails, or private/LAN server
 * hosts leak into shareable diagnostics.
 */
object SecretRedactor {

  private val cookieHeaderRegex =
    Regex("""(?i)\b(cookie|set-cookie)\s*[:=]\s*[^\r\n|]+""")

  private val authHeaderRegex =
    Regex(
      """(?i)\b(authorization|proxy-authorization)\s*[:=]\s*(?:(?:bearer|basic|token|deepl-auth-key|digest)\s+)?[^\s,;\]"&']+""",
    )

  private val sensitiveKvRegex =
    Regex(
      """(?i)(?:"|\b)(cookie|set-cookie|sp_dc|sp_key|sapisid|hsid|ssid|login_info|potoken|visitordata|datasyncid|lastfmsession|listenbrainz|discord_token|discord|auth|api_key|apikey|x-api-key|x-tidal-token|x-goog-visitor-id|access_token|refresh_token|sessiontoken|password|pass|client_secret|proxyauth|openrouter|deepl|token|key)(?:"|\b)\s*[:=]\s*"?([^\s,;\]"&'}]+)"?""",
    )

  private val signedUrlRegex =
    Regex(
      """https?://[^\s\]"')>]+""",
      RegexOption.IGNORE_CASE,
    )

  private val sensitiveUrlParamRegex =
    Regex(
      """(?i)(?:googlevideo\.com|[?&](?:sig|lsig|signature|pot|token|access_token|api_key|apikey|key|password|p|t|s|u|expire|ip|n|totp|sp_dc|x-amz-signature|x-amz-credential|x-amz-security-token)=)""",
    )

  private val emailRegex =
    Regex("""[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}""")

  private val privateIpv4Regex =
    Regex("""\b(?:10\.\d{1,3}\.\d{1,3}\.\d{1,3}|127\.\d{1,3}\.\d{1,3}\.\d{1,3}|192\.168\.\d{1,3}\.\d{1,3}|172\.(?:1[6-9]|2\d|3[01])\.\d{1,3}\.\d{1,3})\b""")

  private val extStorageRegex =
    Regex("""/storage/emulated/\d+/[^\s,;\]"')]+""")

  private val bearerStandaloneRegex =
    Regex("""(?i)\bbearer\s+[a-z0-9._~+/=-]{12,}""")

  /** Redacts tokens, headers, cookies, signed query strings, emails, and private LAN IPs. */
  fun redact(input: String): String {
    if (input.isEmpty()) return input
    var out = input
    out =
      signedUrlRegex.replace(out) { match ->
        val raw = match.value
        when {
          sensitiveUrlParamRegex.containsMatchIn(raw) -> redactUrl(raw)
          isPrivateHostUrl(raw) -> redactHost(raw)
          else -> raw
        }
      }
    out = cookieHeaderRegex.replace(out) { "${it.groupValues[1]}=[REDACTED]" }
    out = authHeaderRegex.replace(out) { "${it.groupValues[1]}=[REDACTED]" }
    out =
      sensitiveKvRegex.replace(out) { match ->
        val key = match.groupValues[1]
        val full = match.value
        val sep = if (full.contains('=')) "=" else ":"
        if (full.startsWith("\"")) "\"$key\"$sep\"[REDACTED]\"" else "$key$sep[REDACTED]"
      }
    out = emailRegex.replace(out, "[REDACTED_EMAIL]")
    out = bearerStandaloneRegex.replace(out, "Bearer [REDACTED]")
    out = extStorageRegex.replace(out, "[EXT_STORAGE]")
    out = privateIpv4Regex.replace(out, "[REDACTED_IP]")
    return out
  }

  /** Preserves scheme://host/path (or redacts host if private/LAN) while dropping query secrets. */
  fun redactUrl(url: String): String {
    if (url.isBlank()) return url
    val parsed =
      try {
        URI(url)
      } catch (_: Exception) {
        return "[REDACTED_URL]"
      }
    val scheme = parsed.scheme ?: return "[REDACTED_URL]"
    val rawHost = parsed.host ?: return "[REDACTED_URL]"
    val host = if (isPrivateOrLocalHost(rawHost)) "[REDACTED_HOST]" else rawHost
    val portPart = if (parsed.port > 0) ":${parsed.port}" else ""
    val path = parsed.rawPath.orEmpty().take(96)
    val querySuffix = if (parsed.rawQuery.isNullOrEmpty()) "" else "?[REDACTED]"
    return "$scheme://$host$portPart$path$querySuffix"
  }

  /** Masks private/self-hosted server URLs down to scheme://[REDACTED_HOST][:port]. */
  fun redactHost(url: String): String {
    if (url.isBlank()) return "[REDACTED_HOST]"
    val parsed =
      try {
        URI(url)
      } catch (_: Exception) {
        return "[REDACTED_HOST]"
      }
    val scheme = parsed.scheme ?: "http"
    val portPart = if (parsed.port > 0) ":${parsed.port}" else ""
    return "$scheme://[REDACTED_HOST]$portPart"
  }

  private fun isPrivateHostUrl(url: String): Boolean {
    val host =
      try {
        URI(url).host
      } catch (_: Exception) {
        return false
      } ?: return false
    return isPrivateOrLocalHost(host)
  }

  internal fun isPrivateOrLocalHost(host: String): Boolean {
    val lower = host.lowercase()
    return lower == "localhost" ||
      lower.endsWith(".local") ||
      lower.endsWith(".lan") ||
      lower.endsWith(".home") ||
      privateIpv4Regex.matches(lower)
  }

  /**
   * Formats a cycle-safe exception summary including class name, redacted message,
   * top stack frames, cause chain, and suppressed exceptions.
   */
  fun formatThrowableSummary(
    throwable: Throwable,
    maxFrames: Int = 3,
    maxMsgLen: Int = 120,
    maxCauses: Int = 4,
  ): String {
    val visited = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
    val parts = ArrayList<String>(maxCauses)
    var current: Throwable? = throwable
    var depth = 0
    while (current != null && visited.add(current) && depth < maxCauses) {
      val msg = current.message?.let { redact(it).take(maxMsgLen) }.orEmpty()
      val prefix = if (depth == 0) "" else "causedBy="
      val frames =
        if (depth == 0 && maxFrames > 0) {
          current.stackTrace
            .take(maxFrames)
            .joinToString(" <- ") {
              "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}"
            }
            .takeIf { it.isNotBlank() }
            ?.let { " [$it]" }
            .orEmpty()
        } else {
          ""
        }
      parts.add("$prefix${current.javaClass.simpleName}: $msg$frames")
      val suppressed = current.suppressed
      if (suppressed.isNotEmpty() && depth == 0) {
        val supNames = suppressed.take(2).joinToString(",") { it.javaClass.simpleName }
        parts.add("suppressed=[$supNames]")
      }
      current = current.cause
      depth++
    }
    return parts.joinToString(" | ")
  }
}
