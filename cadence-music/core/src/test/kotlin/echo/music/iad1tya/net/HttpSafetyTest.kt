package echo.music.iad1tya.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpSafetyTest {
  @Test
  fun classifiesCloudflare200HtmlAsBlocked() {
    val html = "<!doctype html><html><head><title>Just a moment...</title></head><body>cf-browser-verification</body></html>"
    val res = HttpSafety.classifyBeforeJsonParse(200, "text/html; charset=utf-8", html)
    assertTrue(res is HttpSafety.ApiPayloadResult.Blocked)
  }

  @Test
  fun classifiesHtmlWithoutContentTypeHeaderAsBlocked() {
    val html = "<html><body>Attention Required!</body></html>"
    val res = HttpSafety.classifyBeforeJsonParse(200, null, html)
    assertTrue(res is HttpSafety.ApiPayloadResult.Blocked)
  }

  @Test
  fun classifies429WithRetryAfterHeader() {
    val res = HttpSafety.classifyBeforeJsonParse(429, "application/json", "{}", retryAfterHeader = "120")
    assertEquals(HttpSafety.ApiPayloadResult.RateLimited(120L), res)
  }

  @Test
  fun classifiesEmptyAndNonJson200AsSchemaDrift() {
    assertTrue(HttpSafety.classifyBeforeJsonParse(200, "application/json", "") is HttpSafety.ApiPayloadResult.SchemaDrift)
    assertTrue(HttpSafety.classifyBeforeJsonParse(200, "text/plain", "oops plain text") is HttpSafety.ApiPayloadResult.SchemaDrift)
  }

  @Test
  fun allowsValidJsonObjectAndArray() {
    assertNull(HttpSafety.classifyBeforeJsonParse(200, "application/json", """{"ok":true}"""))
    assertNull(HttpSafety.classifyBeforeJsonParse(200, "application/json", """[1,2,3]"""))
  }

  @Test
  fun validatesSha256HexStrictly() {
    assertTrue(HttpSafety.isValidSha256Hex("53bcb064f6cd18c23f752bc324a791194d20df612d8e1239c735144ab0399ced"))
    assertFalse(HttpSafety.isValidSha256Hex("not-a-sha256-hash"))
    assertFalse(HttpSafety.isValidSha256Hex("a".repeat(32)))
    assertFalse(HttpSafety.isValidSha256Hex("z".repeat(64)))
  }
}
