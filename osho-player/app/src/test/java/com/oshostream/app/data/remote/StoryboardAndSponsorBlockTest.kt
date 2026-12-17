package com.oshostream.app.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryboardAndSponsorBlockTest {

  @Test
  fun storyboardResolver_preservesFullSighTokenWithoutCorruption() {
    val spec =
      "https://i.ytimg.com/sb/dQw4w9WgXcQ/storyboard3_L\$L/\$N.jpg?sigh=abc|160#90#100#5#5#2000#M\$M#rs\$testSighValue"
    val level = StoryboardResolver.parseBestLevel(spec)!!
    assertEquals("rs\$testSighValue", level.sigh)
    val url = level.buildSheetUrl(0)
    assertTrue(url.contains("sigh=rs\$testSighValue"))
  }

  @Test
  fun sponsorBlockParser_mergesAdjacentSameCategoryAndExcludesShortSegments() {
    val json =
      """
      [
        {
          "videoID": "vid123456",
          "segments": [
            {"UUID": "u1", "category": "sponsor", "segment": [10.0, 20.0]},
            {"UUID": "u2", "category": "sponsor", "segment": [21.5, 30.0]},
            {"UUID": "u3", "category": "intro", "segment": [0.0, 0.4]}
          ]
        }
      ]
      """
        .trimIndent()
    val merged =
      SponsorBlockClient.parseSkipSegmentsJson(
        rawJson = json,
        targetVideoId = "vid123456",
        allowedCategories = setOf("sponsor", "intro"),
      )
    assertEquals(1, merged.size)
    assertEquals(10_000L, merged.first().startMs)
    assertEquals(30_000L, merged.first().endMs)
  }

  @Test
  fun mockWebServer_smokeTestForHttpResponses() = runBlocking {
    val server = MockWebServer()
    server.enqueue(MockResponse().setResponseCode(500).setBody("error"))
    server.start()
    try {
      val client = OkHttpClient()
      val req = okhttp3.Request.Builder().url(server.url("/health")).build()
      client.newCall(req).execute().use { resp -> assertEquals(500, resp.code) }
    } finally {
      server.shutdown()
    }
  }
}
