package echo.music.iad1tya.data.sources.dictionary

import echo.music.iad1tya.net.ProviderCircuitBreaker
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DictionaryClientTest {
  @Before
  fun setUp() {
    DictionaryClient.clearCacheForTest()
  }

  private fun mockClient(handler: (String) -> Pair<Int, String>): OkHttpClient =
    OkHttpClient.Builder()
      .addInterceptor(
        Interceptor { chain ->
          val url = chain.request().url.toString()
          val (code, body) = handler(url)
          Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "ERR")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
        },
      )
      .build()

  @Test
  fun sanitizeWord_stripsPunctuationAndRejectsInvalidTokens() {
    assertEquals("melody", DictionaryClient.sanitizeWord("\"Melody!\""))
    assertEquals("don't", DictionaryClient.sanitizeWord("Don't,"))
    assertNull(DictionaryClient.sanitizeWord("a"))
    assertNull(DictionaryClient.sanitizeWord("123"))
    assertNull(DictionaryClient.sanitizeWord("word2"))
    assertNull(DictionaryClient.sanitizeWord("नमस्ते"))
    assertNull(DictionaryClient.sanitizeWord("♪"))
  }

  @Test
  fun extractWordsFromLine_deduplicatesAndPreservesOrder() {
    val words = DictionaryClient.extractWordsFromLine("Shine bright, shine like a diamond!")
    assertEquals(listOf("shine", "bright", "like", "diamond"), words)
  }

  @Test
  fun parseResponse_upgradesProtocolRelativeAudioAndValidatesHost() {
    val json =
      """
      [
        {
          "word": "hello",
          "phonetic": "/həˈloʊ/",
          "phonetics": [
            { "text": "/həˈloʊ/", "audio": "//ssl.gstatic.com/dictionary/static/sounds/hello.mp3" }
          ],
          "meanings": [
            {
              "partOfSpeech": "exclamation",
              "definitions": [
                { "definition": "Used as a greeting.", "example": "hello there!" }
              ]
            }
          ]
        }
      ]
      """
    val entry = DictionaryClient.parseResponse(json, "hello")
    assertEquals("hello", entry?.word)
    assertEquals("/həˈloʊ/", entry?.phonetic)
    assertEquals("https://ssl.gstatic.com/dictionary/static/sounds/hello.mp3", entry?.audioUrl)
    assertEquals(1, entry?.meanings?.size)
    assertEquals("Used as a greeting.", entry?.meanings?.first()?.definitions?.first()?.definition)

    // Mismatched word must be rejected (never show wrong definition)
    assertNull(DictionaryClient.parseResponse(json, "goodbye"))
    // Untrusted audio host must be stripped
    assertNull(DictionaryClient.sanitizeAudioUrl("https://evil.example.com/a.mp3"))
    assertNull(DictionaryClient.sanitizeAudioUrl("http://ssl.gstatic.com/a.mp3"))
  }

  @Test
  fun lookupEnglish_skipsNetworkForInvalidWords() = runTest {
    var calls = 0
    val client = mockClient {
      calls++
      200 to "[]"
    }
    val breaker = ProviderCircuitBreaker(failureThreshold = 3, cooldownMs = 60_000L)
    val res = DictionaryClient.lookupEnglish("12345", client = client, breaker = breaker, useCache = false)
    assertTrue(res is DictionaryResult.NotFound)
    assertEquals(0, calls)
  }

  @Test
  fun lookupEnglish_404ReturnsNotFoundWithoutTrippingBreaker() = runTest {
    val client = mockClient { 404 to """{"title":"No Definitions Found"}""" }
    val breaker = ProviderCircuitBreaker(failureThreshold = 3, cooldownMs = 60_000L)
    repeat(5) {
      val res = DictionaryClient.lookupEnglish("nonexistentword", client = client, breaker = breaker, useCache = false)
      assertTrue(res is DictionaryResult.NotFound)
    }
    assertTrue(breaker.isAllowed("free_dictionary_api"))
  }

  @Test
  fun lookupEnglish_opensBreakerAfter3ServerFailures() = runTest {
    var calls = 0
    val client = mockClient {
      calls++
      503 to ""
    }
    val breaker = ProviderCircuitBreaker(failureThreshold = 3, cooldownMs = 60_000L)
    repeat(3) {
      val res = DictionaryClient.lookupEnglish("melody", client = client, breaker = breaker, useCache = false)
      assertTrue(res is DictionaryResult.Unavailable)
    }
    assertEquals(3, calls)
    // 4th call must short-circuit without hitting network
    val res = DictionaryClient.lookupEnglish("melody", client = client, breaker = breaker, useCache = false)
    assertTrue(res is DictionaryResult.Unavailable)
    assertEquals(3, calls)
  }
}
