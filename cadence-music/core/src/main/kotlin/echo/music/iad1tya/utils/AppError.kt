package echo.music.iad1tya.utils

import io.ktor.client.plugins.ResponseException
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.serialization.SerializationException
import org.json.JSONException

/**
 * Lightweight sealed error taxonomy shared across modules so transient network errors,
 * HTTP client/server failures, schema drift, storage faults, and unsupported content are
 * never collapsed to `null` or `"Unknown error"`.
 */
sealed class AppError(
  val diagnosticCode: String,
  val userMessage: String,
  val isRetryable: Boolean,
  val cause: Throwable? = null,
) {

  class NoInternet(cause: Throwable? = null) :
    AppError(
      diagnosticCode = "NET_OFFLINE",
      userMessage = "You're offline. Check your connection and try again.",
      isRetryable = true,
      cause = cause,
    )

  class Timeout(val phase: String = "request", cause: Throwable? = null) :
    AppError(
      diagnosticCode = "NET_TIMEOUT",
      userMessage = "Connection timed out. Please try again.",
      isRetryable = true,
      cause = cause,
    )

  class StreamInterrupted(cause: Throwable? = null) :
    AppError(
      diagnosticCode = "NET_STREAM_INTERRUPTED",
      userMessage = "Stream was interrupted. Tap Retry to reload.",
      isRetryable = true,
      cause = cause,
    )

  class TlsError(cause: Throwable? = null) :
    AppError(
      diagnosticCode = "NET_TLS",
      userMessage = "Secure connection failed. Check your network or clock.",
      isRetryable = false,
      cause = cause,
    )

  class HttpClientError(
    val code: Int,
    val retryAfterSec: Long? = null,
    cause: Throwable? = null,
  ) :
    AppError(
      diagnosticCode = "HTTP_$code",
      userMessage =
        when (code) {
          401 -> "Session expired. Please sign in again."
          403 -> "Access denied or blocked in your region (HTTP 403)."
          404 -> "Content not found (HTTP 404)."
          408 -> "Request timed out (HTTP 408). Try again."
          429 ->
            if (retryAfterSec != null && retryAfterSec > 0L) {
              "Too many requests. Try again in ${retryAfterSec}s."
            } else {
              "Rate limited (HTTP 429). Try again shortly."
            }
          else -> "Request failed (HTTP $code)."
        },
      isRetryable = code == 429 || code == 408,
      cause = cause,
    )

  class HttpServerError(val code: Int, cause: Throwable? = null) :
    AppError(
      diagnosticCode = "HTTP_$code",
      userMessage = "Server error (HTTP $code). Try again shortly.",
      isRetryable = true,
      cause = cause,
    )

  class SchemaDrift(val source: String = "upstream", cause: Throwable? = null) :
    AppError(
      diagnosticCode = "SCHEMA_DRIFT",
      userMessage = "Unexpected response from $source.",
      isRetryable = false,
      cause = cause,
    )

  class StorageError(val reason: Reason, cause: Throwable? = null) :
    AppError(
      diagnosticCode =
        when (reason) {
          Reason.FULL_DISK -> "STORAGE_FULL"
          Reason.PERMISSION_REVOKED -> "STORAGE_PERMISSION"
          Reason.CORRUPT_ARCHIVE -> "STORAGE_CORRUPT"
        },
      userMessage =
        when (reason) {
          Reason.FULL_DISK -> "Storage is full. Free up space and try again."
          Reason.PERMISSION_REVOKED -> "Storage access was revoked. Please re-select the folder."
          Reason.CORRUPT_ARCHIVE -> "File appears corrupted or incomplete."
        },
      isRetryable = false,
      cause = cause,
    ) {
    enum class Reason {
      FULL_DISK,
      PERMISSION_REVOKED,
      CORRUPT_ARCHIVE,
    }
  }

  class IntegrityError(val reason: Reason, cause: Throwable? = null) :
    AppError(
      diagnosticCode =
        when (reason) {
          Reason.SHA256_MISMATCH -> "INTEGRITY_SHA256"
          Reason.PACKAGE_OR_SIG_MISMATCH -> "INTEGRITY_SIG"
        },
      userMessage =
        when (reason) {
          Reason.SHA256_MISMATCH -> "Downloaded file failed integrity check."
          Reason.PACKAGE_OR_SIG_MISMATCH -> "Package signature does not match this app."
        },
      isRetryable = true,
      cause = cause,
    ) {
    enum class Reason {
      SHA256_MISMATCH,
      PACKAGE_OR_SIG_MISMATCH,
    }
  }

  class Unsupported(val reason: Reason, cause: Throwable? = null) :
    AppError(
      diagnosticCode = "UNSUPPORTED_${reason.name}",
      userMessage =
        when (reason) {
          Reason.AGE_RESTRICTED -> "This item is age-restricted."
          Reason.REGION_LOCKED -> "This item is unavailable in your region."
          Reason.DRM -> "Protected playback is not supported."
          Reason.REMOVED -> "This item is no longer available."
        },
      isRetryable = false,
      cause = cause,
    ) {
    enum class Reason {
      AGE_RESTRICTED,
      REGION_LOCKED,
      DRM,
      REMOVED,
    }
  }

  class Unknown(val typeName: String, cause: Throwable? = null) :
    AppError(
      diagnosticCode = "ERR_${typeName.uppercase().take(24)}",
      userMessage = "Something went wrong. Please try again.",
      isRetryable = false,
      cause = cause,
    )

  /** Only confirmed HTTP 404 or explicit removals may populate persistent negative caches. */
  val allowsNegativeCache: Boolean
    get() =
      (this is HttpClientError && code == 404) ||
        (this is Unsupported && reason == Unsupported.Reason.REMOVED)

  fun toShortDiagnostic(): String =
    "$diagnosticCode: ${cause?.message?.let { SecretRedactor.redact(it).take(100) } ?: userMessage}"

  companion object {
    fun fromHttpStatus(
      code: Int,
      retryAfterSec: Long? = null,
      cause: Throwable? = null,
    ): AppError =
      when (code) {
        in 400..499 -> HttpClientError(code, retryAfterSec, cause)
        in 500..599 -> HttpServerError(code, cause)
        else -> Unknown("HTTP_$code", cause)
      }

    fun from(
      throwable: Throwable,
      httpCode: Int? = null,
      retryAfterSec: Long? = null,
      source: String = "upstream",
    ): AppError {
      if (httpCode != null) {
        return fromHttpStatus(httpCode, retryAfterSec, throwable)
      }
      if (throwable is ResponseException) {
        val status = throwable.response.status.value
        val retryAfter = throwable.response.headers["Retry-After"]?.toLongOrNull()
        return fromHttpStatus(status, retryAfter, throwable)
      }

      val msg = throwable.message.orEmpty()
      val msgLower = msg.lowercase()

      // Support module-local exceptions carrying `statusCode: Int` (e.g. SpotifyException)
      // without creating a reverse module dependency from :core to :app.
      val reflectedStatus =
        runCatching {
          val field = throwable.javaClass.getMethod("getStatusCode")
          (field.invoke(throwable) as? Int)
        }.getOrNull()
      if (reflectedStatus != null && reflectedStatus in 400..599) {
        val reflectedRetry =
          runCatching {
            val field = throwable.javaClass.getMethod("getRetryAfterSec")
            (field.invoke(throwable) as? Long)?.takeIf { it > 0L }
          }.getOrNull()
        return fromHttpStatus(reflectedStatus, reflectedRetry, throwable)
      }

      return when (throwable) {
        is UnknownHostException,
        is ConnectException,
        is NoRouteToHostException,
        -> NoInternet(throwable)
        is SocketTimeoutException,
        is TimeoutCancellationException,
        -> Timeout(cause = throwable)
        is SSLException -> TlsError(throwable)
        is SerializationException,
        is JSONException,
        -> SchemaDrift(source, throwable)
        is SecurityException -> StorageError(StorageError.Reason.PERMISSION_REVOKED, throwable)
        is FileNotFoundException ->
          if (msgLower.contains("permission") || msgLower.contains("eacces")) {
            StorageError(StorageError.Reason.PERMISSION_REVOKED, throwable)
          } else {
            HttpClientError(404, cause = throwable)
          }
        is IOException ->
          when {
            msgLower.contains("enospc") || msgLower.contains("no space left") ->
              StorageError(StorageError.Reason.FULL_DISK, throwable)
            msgLower.contains("eacces") || msgLower.contains("permission denied") ->
              StorageError(StorageError.Reason.PERMISSION_REVOKED, throwable)
            msgLower.contains("not found") -> HttpClientError(404, cause = throwable)
            msgLower.contains("network is unreachable") ||
              msgLower.contains("no route to host") ||
              msgLower.contains("unable to resolve host") ||
              msgLower.contains("failed to connect") ||
              msgLower.contains("offline") -> NoInternet(throwable)
            else -> StreamInterrupted(throwable)
          }
        else -> {
          when {
            msgLower.contains("enospc") || msgLower.contains("no space left") ->
              StorageError(StorageError.Reason.FULL_DISK, throwable)
            else -> Unknown(throwable.javaClass.simpleName.ifBlank { "Throwable" }, throwable)
          }
        }
      }
    }
  }
}
