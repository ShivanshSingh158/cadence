package echo.music.iad1tya.utils

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ObservabilityTest {

  private class FakeHttpException(
    val statusCode: Int,
    override val message: String,
    val retryAfterSec: Long = 0L,
  ) : Exception(message)

  @Test
  fun `runSuspendCatching rethrows CancellationException`() = runTest {
    var threw = false
    try {
      runSuspendCatching { throw CancellationException("cancelled") }
    } catch (_: CancellationException) {
      threw = true
    }
    assertTrue("CancellationException must propagate", threw)
  }

  @Test
  fun `runSuspendCatching rethrows TimeoutCancellationException`() = runTest {
    var threw = false
    try {
      withTimeout(10) {
        runSuspendCatching {
          kotlinx.coroutines.delay(500)
        }
      }
    } catch (_: CancellationException) {
      threw = true
    }
    assertTrue("TimeoutCancellationException must propagate", threw)
  }

  @Test
  fun `runSuspendCatching wraps non-cancellation IOException`() = runTest {
    val result = runSuspendCatching<String> { throw IOException("boom") }
    assertTrue(result.isFailure)
    assertTrue(result.exceptionOrNull() is IOException)
  }

  @Test
  fun `AppError distinguishes transient vs 404 negative cache rules`() {
    val err403 = AppError.from(FakeHttpException(403, "Forbidden"))
    assertEquals("HTTP_403", err403.diagnosticCode)
    assertFalse(err403.allowsNegativeCache)

    val err404 = AppError.from(FakeHttpException(404, "Not found"))
    assertEquals("HTTP_404", err404.diagnosticCode)
    assertTrue(err404.allowsNegativeCache)

    val err429 = AppError.from(FakeHttpException(429, "Too many", retryAfterSec = 12L))
    assertEquals("HTTP_429", err429.diagnosticCode)
    assertTrue(err429.isRetryable)
    assertTrue(err429.userMessage.contains("12s"))
    assertFalse(err429.allowsNegativeCache)

    val err503 = AppError.from(FakeHttpException(503, "Down"))
    assertEquals("HTTP_503", err503.diagnosticCode)
    assertTrue(err503.isRetryable)
    assertFalse(err503.allowsNegativeCache)

    val errTimeout = AppError.from(SocketTimeoutException())
    assertEquals("NET_TIMEOUT", errTimeout.diagnosticCode)
    assertTrue(errTimeout.isRetryable)
    assertTrue(errTimeout.userMessage.isNotBlank())
    assertFalse(errTimeout.allowsNegativeCache)

    val errOffline = AppError.from(UnknownHostException("music.youtube.com"))
    assertEquals("NET_OFFLINE", errOffline.diagnosticCode)
    assertTrue(errOffline.isRetryable)
    assertFalse(errOffline.allowsNegativeCache)

    val errTruncated = AppError.from(IOException("Stream ended early: 12000 bytes missing"))
    assertEquals("NET_STREAM_INTERRUPTED", errTruncated.diagnosticCode)
    assertTrue(errTruncated.isRetryable)
    assertFalse(errTruncated.userMessage.contains("offline", ignoreCase = true))

    val errTls = AppError.from(SSLException("cert failed"))
    assertEquals("NET_TLS", errTls.diagnosticCode)
    assertFalse(errTls.isRetryable)
    assertFalse(errTls.allowsNegativeCache)

    val errSchema = AppError.from(SerializationException("unexpected field"), source = "Spotify")
    assertEquals("SCHEMA_DRIFT", errSchema.diagnosticCode)
    assertFalse(errSchema.allowsNegativeCache)

    val errDisk = AppError.from(IOException("write failed: ENOSPC"))
    assertEquals("STORAGE_FULL", errDisk.diagnosticCode)
    assertFalse(errDisk.allowsNegativeCache)

    val errPerm = AppError.from(SecurityException("SAF revoked"))
    assertEquals("STORAGE_PERMISSION", errPerm.diagnosticCode)
    assertFalse(errPerm.allowsNegativeCache)
  }

  @Test
  fun `SecretRedactor strips tokens cookies keys signed URLs emails and private hosts`() {
    val samples = listOf(
      "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.secretPayload.sig123 HTTP 429" to "eyJhbGciOiJIUzI1NiJ9",
      "Authorization: DeepL-Auth-Key deeplSecret999:fx failed" to "deeplSecret999",
      "Proxy-Authorization: Basic dXNlcjpwYXNzd29yZA==" to "dXNlcjpwYXNzd29yZA==",
      "Cookie: sp_dc=AQB_super_secret_cookie; SAPISID=sapisid_val | status=401" to "AQB_super_secret_cookie",
      "Cookie: __Secure-3PSID=nested_secret_xyz | status=403" to "nested_secret_xyz",
      """{"api_key":"sk-live-supersecret42","op":"chat"}""" to "sk-live-supersecret42",
      "https://rr1---sn.googlevideo.com/videoplayback?sig=SIGSECRET&pot=POTSECRET&n=NSECRET" to "SIGSECRET",
      "https://objects.githubusercontent.com/pkg.apk?X-Amz-Signature=AMZSECRET99&token=TOKSECRET" to "AMZSECRET99",
      "Failed for alice.smith@example.com on http://192.168.1.42:8096/Users" to "alice.smith@example.com",
      "Server http://192.168.1.42:8096/Users unreachable" to "192.168.1.42",
    )

    for ((input, secret) in samples) {
      val redacted = SecretRedactor.redact(input)
      assertFalse("Secret leaked in '$redacted' from '$input'", redacted.contains(secret))
    }

    val preserved = SecretRedactor.redact("Authorization: Bearer topSecret123 GQL Home HTTP 429")
    assertTrue("Useful status/op context must remain: $preserved", preserved.contains("HTTP 429"))
    assertTrue("Useful status/op context must remain: $preserved", preserved.contains("GQL Home"))

    val cookiePreserved =
      SecretRedactor.redact("Cookie: sp_dc=secretVal123; SAPISID=sap999 | status=401")
    assertTrue("Cookie redaction must keep status: $cookiePreserved", cookiePreserved.contains("status=401"))
    assertFalse("Secondary cookie leaked: $cookiePreserved", cookiePreserved.contains("sap999"))
  }

  @Test
  fun `formatThrowableSummary handles cyclic cause chain and redacts secrets`() {
    val a = RuntimeException("Bearer super_secret_token_abc")
    val b = IllegalStateException("wrapped", a)
    a.initCause(b)

    val summary = SecretRedactor.formatThrowableSummary(b)
    assertFalse("Secret leaked in summary: $summary", summary.contains("super_secret_token_abc"))
    assertTrue("Expected cause chain class: $summary", summary.contains("RuntimeException"))
    assertTrue("Expected top class: $summary", summary.contains("IllegalStateException"))
  }
}
