package com.music.innertube

import com.music.innertube.models.YouTubeClient
import com.music.innertube.models.YouTubeLocale
import com.music.innertube.utils.sha1
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebYouTubeAuthAndFeedTest {

  @Test
  fun webYoutubeUsesMainSiteOriginAndSupportsLogin() {
    val yt = YouTubeClient.WEB_YOUTUBE
    assertTrue(yt.loginSupported)
    assertEquals(YouTubeClient.ORIGIN_YOUTUBE, yt.origin)
    assertEquals(YouTubeClient.REFERER_YOUTUBE, yt.referer)
    assertEquals(YouTubeClient.API_URL_YOUTUBE, yt.apiUrl)
    assertEquals(
      "https://www.youtube.com/youtubei/v1/browse",
      InnerTube.endpointUrl(yt, "browse"),
    )
    assertEquals(
      "https://www.youtube.com/youtubei/v1/subscription/subscribe",
      InnerTube.endpointUrl(yt, "subscription/subscribe"),
    )
    val ctx = yt.toContext(YouTubeLocale("IN", "en"), "vis123", "sync456")
    assertEquals("sync456", ctx.user?.onBehalfOfUser)
    assertEquals("IN", ctx.client.gl)
  }

  @Test
  fun anonymousWebAndWebRemixRemainIsolated() {
    assertFalse(YouTubeClient.WEB.loginSupported)
    val anonCtx = YouTubeClient.WEB.toContext(YouTubeLocale("IN", "en"), "vis", "sync456")
    assertNull(anonCtx.user?.onBehalfOfUser)

    assertTrue(YouTubeClient.WEB_REMIX.loginSupported)
    assertEquals(YouTubeClient.ORIGIN_YOUTUBE_MUSIC, YouTubeClient.WEB_REMIX.origin)
    assertEquals(
      "https://music.youtube.com/youtubei/v1/browse",
      InnerTube.endpointUrl(YouTubeClient.WEB_REMIX, "browse"),
    )
  }

  @Test
  fun sapisidHashMatchesTargetOrigin() {
    val cookies = mapOf("SAPISID" to "secret_sapisid_value")
    val ts = 1_700_000_000L
    val ytAuth = InnerTube.buildSapisidAuthHeader(cookies, YouTubeClient.ORIGIN_YOUTUBE, ts)
    val musicAuth = InnerTube.buildSapisidAuthHeader(cookies, YouTubeClient.ORIGIN_YOUTUBE_MUSIC, ts)

    assertEquals(
      "SAPISIDHASH ${ts}_${sha1("$ts secret_sapisid_value https://www.youtube.com")}",
      ytAuth,
    )
    assertNotEquals(ytAuth, musicAuth)
    assertNull(InnerTube.buildSapisidAuthHeader(emptyMap(), YouTubeClient.ORIGIN_YOUTUBE, ts))
  }

  @Test
  fun parseChannelsFeedExtractsChannelRendererAndContinuation() {
    val json =
      """
      {
        "contents": {
          "items": [
            {
              "channelRenderer": {
                "channelId": "UC1234567890abcdef",
                "title": { "simpleText": "Figuring Out" },
                "thumbnail": { "thumbnails": [{ "url": "//yt3.ggpht.com/avatar.jpg" }] }
              }
            },
            {
              "continuationCommand": { "token": "CONT_TOKEN_1" }
            }
          ]
        }
      }
      """.trimIndent()
    val (channels, cont) = YouTube.parseChannelsFeedJson(json)
    assertEquals(1, channels.size)
    assertEquals("UC1234567890abcdef", channels[0].id)
    assertEquals("Figuring Out", channels[0].title)
    assertEquals("https://yt3.ggpht.com/avatar.jpg", channels[0].thumbnail)
    assertEquals("CONT_TOKEN_1", cont)
  }

  @Test
  fun parseSubscriptionFeedParsesLongFormAndSkipsShorts() {
    val json =
      """
      {
        "items": [
          {
            "videoRenderer": {
              "videoId": "SHORT000001",
              "title": { "runs": [{ "text": "Quick clip" }] },
              "lengthText": { "simpleText": "0:55" },
              "ownerText": { "runs": [{ "text": "Creator A", "navigationEndpoint": { "browseEndpoint": { "browseId": "UCaaaaaaaaaaaaaaaa" } } }] }
            }
          },
          {
            "videoRenderer": {
              "videoId": "LONG0000001",
              "title": { "runs": [{ "text": "Full Podcast Episode 42" }] },
              "lengthText": { "simpleText": "1:12:30" },
              "publishedTimeText": { "simpleText": "2 hours ago" },
              "ownerText": { "runs": [{ "text": "Raj Shamani", "navigationEndpoint": { "browseEndpoint": { "browseId": "UCbbbbbbbbbbbbbbbb" } } }] },
              "thumbnail": { "thumbnails": [{ "url": "https://i.ytimg.com/vi/LONG0000001/hqdefault.jpg" }] }
            }
          },
          {
            "lockupViewModel": {
              "contentId": "LOCKUP00001",
              "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
              "contentImage": {
                "thumbnailViewModel": {
                  "image": { "sources": [{ "url": "https://i.ytimg.com/vi/LOCKUP00001/hqdefault.jpg" }] },
                  "overlays": [{ "thumbnailBadgeViewModel": { "text": "45:10" } }]
                }
              },
              "metadata": {
                "lockupMetadataViewModel": {
                  "title": { "content": "Deep History Conversation" },
                  "metadata": {
                    "contentMetadataViewModel": {
                      "metadataRows": [
                        { "metadataParts": [{ "text": { "content": "SyllabuswithRohit" } }] },
                        { "metadataParts": [{ "text": { "content": "1 day ago" } }] }
                      ]
                    }
                  }
                }
              }
            }
          },
          { "continuationCommand": { "token": "SUB_CONT_2" } }
        ]
      }
      """.trimIndent()

    val (items, cont) = YouTube.parseSubscriptionFeedJson(json, minDurationSec = 360)
    assertEquals(2, items.size)
    assertEquals("LONG0000001", items[0].id)
    assertEquals("UCbbbbbbbbbbbbbbbb", items[0].artists.first().id)
    assertEquals(4350, items[0].duration)
    assertEquals("LOCKUP00001", items[1].id)
    assertEquals("SyllabuswithRohit", items[1].artists.first().name)
    assertEquals(2710, items[1].duration)
    assertEquals("SUB_CONT_2", cont)
  }

  @Test
  fun classifyAuthStateDistinguishesSignedOutExpiredAndDegraded() {
    assertEquals(
      YouTube.YouTubeAuthState.SIGNED_OUT,
      YouTube.classifyAuthState(httpStatus = 200, cookiePresent = false),
    )
    assertEquals(
      YouTube.YouTubeAuthState.SESSION_EXPIRED,
      YouTube.classifyAuthState(httpStatus = 401, cookiePresent = true),
    )
    assertEquals(
      YouTube.YouTubeAuthState.SESSION_EXPIRED,
      YouTube.classifyAuthState(httpStatus = 403, cookiePresent = true),
    )
    assertEquals(
      YouTube.YouTubeAuthState.SESSION_EXPIRED,
      YouTube.classifyAuthState(httpStatus = 200, bodySnippet = """{"status":"LOGIN_REQUIRED"}""", cookiePresent = true),
    )
    assertEquals(
      YouTube.YouTubeAuthState.SYNC_DEGRADED,
      YouTube.classifyAuthState(httpStatus = 429, cookiePresent = true),
    )
    assertEquals(
      YouTube.YouTubeAuthState.OK,
      YouTube.classifyAuthState(httpStatus = 200, bodySnippet = """{"items":[]}""", cookiePresent = true),
    )
  }

  @Test
  fun parseSubscriptionFeedJsonKeepsContinuationWhenMaxItemsReachedAndParsesCompactVideo() {
    val json =
      """
      {
        "contents": [
          {
            "lockupViewModel": {
              "contentId": "FIRSTPOST01",
              "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
              "contentImage": {
                "thumbnailViewModel": {
                  "image": { "sources": [{ "url": "https://i.ytimg.com/vi/FIRSTPOST01/hqdefault.jpg" }] },
                  "overlays": [{ "thumbnailBadgeViewModel": { "text": "1:12:00" } }]
                }
              },
              "metadata": {
                "lockupMetadataViewModel": {
                  "title": { "content": "Live Debate" },
                  "metadata": {
                    "contentMetadataViewModel": {
                      "metadataRows": [
                        {
                          "metadataParts": [
                            {
                              "text": {
                                "content": "Firstpost",
                                "commandRuns": [
                                  {
                                    "onTap": {
                                      "innertubeCommand": {
                                        "browseEndpoint": { "browseId": "UCz8QaiQxApLq8sLNcszYyJw" }
                                      }
                                    }
                                  }
                                ]
                              }
                            }
                          ]
                        },
                        { "metadataParts": [{ "text": { "content": "Streamed 1 hour ago" } }] }
                      ]
                    }
                  }
                }
              }
            }
          },
          {
            "compactVideoRenderer": {
              "videoId": "COMPACT0001",
              "title": { "simpleText": "Related Long Interview" },
              "shortBylineText": {
                "runs": [
                  {
                    "text": "Think School",
                    "navigationEndpoint": {
                      "browseEndpoint": { "browseId": "UCKZozRVHRYsYHGEyNKuhhdA" }
                    }
                  }
                ]
              },
              "lengthText": { "simpleText": "42:15" },
              "publishedTimeText": { "simpleText": "2 days ago" },
              "thumbnail": { "thumbnails": [{ "url": "https://i.ytimg.com/vi/COMPACT0001/hqdefault.jpg" }] }
            }
          },
          { "continuationCommand": { "token": "SUB_CONT_AFTER_CAP" } }
        ]
      }
      """.trimIndent()

    val (cappedItems, cont) = YouTube.parseSubscriptionFeedJson(json, minDurationSec = 360, maxItems = 1)
    assertEquals(1, cappedItems.size)
    assertEquals("FIRSTPOST01", cappedItems[0].id)
    assertEquals("UCz8QaiQxApLq8sLNcszYyJw", cappedItems[0].artists.first().id)
    assertEquals("SUB_CONT_AFTER_CAP", cont)

    val (allItems, _) = YouTube.parseSubscriptionFeedJson(json, minDurationSec = 360, maxItems = 5)
    assertEquals(2, allItems.size)
    assertEquals("COMPACT0001", allItems[1].id)
    assertEquals("UCKZozRVHRYsYHGEyNKuhhdA", allItems[1].artists.first().id)
    assertEquals(2535, allItems[1].duration)
  }
}
