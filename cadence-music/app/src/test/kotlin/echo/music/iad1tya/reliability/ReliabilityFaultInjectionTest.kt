package echo.music.iad1tya.reliability

import com.sun.net.httpserver.HttpServer
import echo.music.iad1tya.data.sources.extra.ExtraAudioSources
import echo.music.iad1tya.utils.DiagnosticErrorLog
import echo.music.iad1tya.utils.YTPlayerUtils
import echo.music.iad1tya.utils.cipher.PlayerConfigStore
import java.net.InetSocketAddress
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic JVM fault-injection tests for Cadence's reliability & edge-case fixes:
 * - Backward NTP clock skew across cooldown/TTL helpers
 * - Diagnostic secret redaction (auth=, key=, apikey=, token=, signed URLs, emails)
 * - Fast-fail timeouts and HTTP 403 / 429 / 503 handling via local loopback server
 * - Non-blocking coroutine deadline cancellation
 */
class ReliabilityFaultInjectionTest {

  @Test
  fun `withinWindow rejects negative delta after backward clock jump`() {
    val setAt = 1_700_000_000_000L
    val windowMs = 120_000L
    // Normal active window
    assertTrue(PlayerConfigStore.withinWindow(setAt + 30_000L, setAt, windowMs))
    // Expired window
    assertFalse(PlayerConfigStore.withinWindow(setAt + windowMs, setAt, windowMs))
    // Backward NTP jump of -2 hours MUST NOT wedge cooldown active
    assertFalse(PlayerConfigStore.withinWindow(setAt - 7_200_000L, setAt, windowMs))
  }

  @Test
  fun `cooldown helpers return zero on backward clock skew when unset`() {
    val futureNow = System.currentTimeMillis() + 3_600_000L
    val pastNow = System.currentTimeMillis() - 7_200_000L
    assertEquals(0L, ExtraAudioSources.saavnCooldownRemainingMs(pastNow))
    assertEquals(0L, ExtraAudioSources.saavnCooldownRemainingMs(futureNow))
    assertEquals(0L, YTPlayerUtils.pipedCooldownRemainingMs(pastNow))
    assertEquals(0L, YTPlayerUtils.pipedCooldownRemainingMs(futureNow))
  }

  @Test
  fun `diagnostic redact scrubs signed URLs, cookies, emails, auth, key, and token params`() {
    val raw =
      "Failed https://rr1.googlevideo.com/videoplayback?sig=abc&pot=xyz " +
        "auth=secret123 apikey=AIzaFake key=k999 token=tok_abc cookie=SID=123 " +
        "sp_dc=abcd user@example.com"
    val clean = DiagnosticErrorLog.redact(raw)
    assertFalse("signed sig leaked: $clean", clean.contains("sig=abc"))
    assertFalse("signed pot leaked: $clean", clean.contains("pot=xyz"))
    assertFalse("auth leaked: $clean", clean.contains("secret123"))
    assertFalse("apikey leaked: $clean", clean.contains("AIzaFake"))
    assertFalse("key leaked: $clean", clean.contains("k999"))
    assertFalse("token leaked: $clean", clean.contains("tok_abc"))
    assertFalse("cookie leaked: $clean", clean.contains("SID=123"))
    assertFalse("sp_dc leaked: $clean", clean.contains("abcd"))
    assertFalse("email leaked: $clean", clean.contains("user@example.com"))
    assertTrue("query params must be redacted: $clean", clean.contains("?[REDACTED]"))
    assertTrue(clean.contains("[REDACTED_EMAIL]"))
  }

  @Test
  fun `non blocking timeout cancels hung suspend call promptly`() = runBlocking {
    val start = System.nanoTime()
    val result = withTimeoutOrNull(250L) {
      delay(30_000L)
      "never"
    }
    val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
    assertNull(result)
    assertTrue("Expected prompt cancel <= 1500ms, took ${elapsedMs}ms", elapsedMs <= 1_500L)
  }

  @Test
  fun `okhttp client enforces callTimeout on slow response and fast fails on 403 429 503`() {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val port = server.address.port
    server.createContext("/slow") { ex ->
      Thread.sleep(2_500L)
      val body = "too-slow".toByteArray()
      ex.sendResponseHeaders(200, body.size.toLong())
      ex.responseBody.use { it.write(body) }
    }
    for (code in listOf(403, 429, 503)) {
      server.createContext("/status/$code") { ex ->
        val body = "err".toByteArray()
        ex.sendResponseHeaders(code, body.size.toLong())
        ex.responseBody.use { it.write(body) }
      }
    }
    server.start()
    try {
      val client =
        OkHttpClient.Builder()
          .fastFallback(true)
          .connectTimeout(500, TimeUnit.MILLISECONDS)
          .readTimeout(800, TimeUnit.MILLISECONDS)
          .callTimeout(1_000, TimeUnit.MILLISECONDS)
          .build()

      for (code in listOf(403, 429, 503)) {
        val req = Request.Builder().url("http://127.0.0.1:$port/status/$code").build()
        client.newCall(req).execute().use { resp ->
          assertEquals(code, resp.code)
        }
      }

      val slowStart = System.nanoTime()
      val slowReq = Request.Builder().url("http://127.0.0.1:$port/slow").build()
      val timedOut =
        try {
          client.newCall(slowReq).execute().use { false }
        } catch (_: Exception) {
          true
        }
      val slowElapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - slowStart)
      assertTrue("Expected callTimeout on /slow", timedOut)
      assertTrue("Expected /slow failure <= 1800ms, took ${slowElapsedMs}ms", slowElapsedMs <= 1_800L)
    } finally {
      server.stop(0)
    }
  }
}
