package com.oshostream.app.data.remote

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalYouTubeFeedTest {
  private fun ep(
    id: String,
    title: String = "Deep Talk $id",
    seriesTitle: String = "Podcast Show",
    durationMs: Long = 1_800_000L,
  ) =
    DiscourseEpisode(
      slug = "ytv:$id",
      seriesSlug = "ytch:@creator_$id",
      seriesTitle = seriesTitle,
      title = title,
      index = 1,
      durationText = "30:00",
      durationMs = durationMs,
      audioUrl = "https://www.youtube.com/watch?v=$id",
      imageUrl = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
      sourceType = ContentSource.YOUTUBE_VIDEO,
    )

  @Test
  fun softFilter_hidesShortsUnderTwoMinAndMusic_allowsNewsAndShortTalks() {
    assertFalse(YouTubeSpokenClient.passesPersonalYouTubeSoftFilter(ep("s1", "Wild clip #shorts")))
    assertFalse(YouTubeSpokenClient.passesPersonalYouTubeSoftFilter(ep("s2", "Quick clip #short")))
    assertFalse(
      YouTubeSpokenClient.passesPersonalYouTubeSoftFilter(ep("d1", "Too short", durationMs = 95_000L))
    )
    assertFalse(
      YouTubeSpokenClient.passesPersonalYouTubeSoftFilter(
        ep("m1", "Artist - Official Music Video", durationMs = 240_000L)
      )
    )
    // Allows >= 2 min talks and news outlets YouTube picked for the user
    assertTrue(
      YouTubeSpokenClient.passesPersonalYouTubeSoftFilter(
        ep("n1", "Breaking budget discussion", seriesTitle = "BBC News", durationMs = 150_000L)
      )
    )
    assertTrue(
      YouTubeSpokenClient.passesPersonalYouTubeSoftFilter(ep("u1", "Fresh interview", durationMs = 0L))
    )
  }

  @Test
  fun blendYouTubeFirst80_20_preservesNativeOrderAndDeduplicates() {
    val yt = (1..8).map { ep("yt$it") }
    val boost = listOf(ep("yt2"), ep("cad1"), ep("cad2"), ep("yt5"), ep("cad3"))
    val blended = YouTubeSpokenClient.blendYouTubeFirst80_20(yt, boost, targetLimit = 12)
    assertEquals(
      listOf(
        "ytv:yt1",
        "ytv:yt2",
        "ytv:yt3",
        "ytv:yt4",
        "ytv:cad1",
        "ytv:yt5",
        "ytv:yt6",
        "ytv:yt7",
        "ytv:yt8",
        "ytv:cad2",
        "ytv:cad3",
      ),
      blended.map { it.slug },
    )
  }

  @Test
  fun blendYouTubeFirst80_20_fallsBackToBoostWhenYouTubeEmpty() {
    val boost = listOf(ep("c1"), ep("c2"), ep("c1"))
    val blended = YouTubeSpokenClient.blendYouTubeFirst80_20(emptyList(), boost, targetLimit = 10)
    assertEquals(listOf("ytv:c1", "ytv:c2"), blended.map { it.slug })
  }

  @Test
  fun parseBrowseFeedJson_extractsHomeChipsAndDropsShorts() {
    val json =
      Json.parseToJsonElement(
        """
        {
          "contents": {
            "twoColumnBrowseResultsRenderer": {
              "tabs": [{
                "tabRenderer": {
                  "content": {
                    "richGridRenderer": {
                      "header": {
                        "feedFilterChipBarRenderer": {
                          "contents": [
                            { "chipCloudChipRenderer": { "text": { "runs": [{ "text": "All" }] }, "isSelected": true } },
                            { "chipCloudChipRenderer": { "text": { "runs": [{ "text": "Shorts" }] }, "navigationEndpoint": { "continuationCommand": { "token": "tok_shorts" } } } },
                            { "chipCloudChipRenderer": { "text": { "runs": [{ "text": "Podcasts" }] }, "navigationEndpoint": { "continuationCommand": { "token": "tok_podcasts" } } } },
                            { "chipCloudChipRenderer": { "text": { "simpleText": "Recently uploaded" }, "navigationEndpoint": { "continuationCommand": { "token": "tok_recent" } } } }
                          ]
                        }
                      },
                      "contents": []
                    }
                  }
                }
              }]
            }
          }
        }
        """.trimIndent()
      ).jsonObject

    val http = OkHttpClient()
    val client = InnerTubeClient(http, InnerTubeSessionManager(http))
    val parsed = client.parseBrowseFeedJson(json)
    assertEquals(listOf("All", "Podcasts", "Recently uploaded"), parsed.homeChips.map { it.label })
    assertTrue(parsed.homeChips[0].isSelected)
    assertEquals("tok_podcasts", parsed.homeChips[1].continuationToken)
    assertEquals("tok_recent", parsed.homeChips[2].continuationToken)
  }
}
