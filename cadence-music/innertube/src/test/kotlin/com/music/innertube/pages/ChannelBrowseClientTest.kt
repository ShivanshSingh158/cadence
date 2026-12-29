package com.music.innertube.pages

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelBrowseClientTest {
  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun parsesPageHeaderVideosDurationsDescriptionsAndContinuation() {
    val raw =
      """
      {
        "header": {
          "pageHeaderRenderer": {
            "content": {
              "pageHeaderViewModel": {
                "title": { "dynamicTextViewModel": { "text": { "content": "Khabargaon" } } },
                "description": { "descriptionPreviewViewModel": { "description": { "content": "Stories & deep talks" } } },
                "metadata": {
                  "contentMetadataViewModel": {
                    "metadataRows": [
                      {
                        "metadataParts": [
                          { "text": { "content": "1.5M subscribers" } },
                          { "text": { "content": "12K videos" } }
                        ]
                      }
                    ]
                  }
                }
              }
            }
          }
        },
        "contents": {
          "twoColumnBrowseResultsRenderer": {
            "tabs": [
              {
                "tabRenderer": {
                  "title": "Videos",
                  "endpoint": { "browseEndpoint": { "browseId": "UC1234567890123456", "params": "EgZ2aWRlb3M=" } },
                  "content": {
                    "richGridRenderer": {
                      "contents": [
                        {
                          "richItemRenderer": {
                            "content": {
                              "videoRenderer": {
                                "videoId": "vidLong0001",
                                "title": { "runs": [ { "text": "Nagarjuna Philosophy" } ] },
                                "lengthText": { "simpleText": "1:13:20" },
                                "publishedTimeText": { "simpleText": "3 hours ago" },
                                "shortViewCountText": { "simpleText": "85K views" },
                                "descriptionSnippet": { "runs": [ { "text": "What if everything you believe is a construct?" } ] },
                                "thumbnail": { "thumbnails": [ { "url": "https://i.ytimg.com/vi/vidLong0001/hqdefault.jpg", "width": 480 } ] },
                                "navigationEndpoint": { "commandMetadata": { "webCommandMetadata": { "url": "/watch?v=vidLong0001" } } }
                              }
                            }
                          }
                        },
                        {
                          "richItemRenderer": {
                            "content": {
                              "videoRenderer": {
                                "videoId": "vidShort001",
                                "title": { "runs": [ { "text": "Quick clip #shorts" } ] },
                                "lengthText": { "simpleText": "0:45" },
                                "navigationEndpoint": { "commandMetadata": { "webCommandMetadata": { "url": "/shorts/vidShort001" } } }
                              }
                            }
                          }
                        },
                        {
                          "richItemRenderer": {
                            "content": {
                              "videoRenderer": {
                                "videoId": "vidTiny0002",
                                "title": { "runs": [ { "text": "55 second teaser" } ] },
                                "lengthText": { "simpleText": "0:55" },
                                "navigationEndpoint": { "commandMetadata": { "webCommandMetadata": { "url": "/watch?v=vidTiny0002" } } }
                              }
                            }
                          }
                        },
                        {
                          "continuationItemRenderer": {
                            "continuationEndpoint": {
                              "continuationCommand": { "token": "CONT_TOKEN_ABC" }
                            }
                          }
                        }
                      ]
                    }
                  }
                }
              }
            ]
          }
        }
      }
      """.trimIndent()

    val root = json.parseToJsonElement(raw).jsonObject
    val parsed = ChannelBrowseClient.parseChannelBrowseJson(root, fallbackUcId = "UC1234567890123456")

    assertEquals("Khabargaon", parsed.title)
    assertEquals("Stories & deep talks", parsed.description)
    assertEquals(1_500_000L, parsed.subscriberCount)
    assertEquals(12_000, parsed.totalVideoCount)
    assertNotNull(parsed.tabParamsByLabel["videos"])
    assertEquals("CONT_TOKEN_ABC", parsed.feed.continuationToken)

    // Shorts and <=60s clips must be excluded; only vidLong0001 remains.
    assertEquals(1, parsed.feed.videos.size)
    val ep = parsed.feed.videos.first()
    assertEquals("vidLong0001", ep.id)
    assertEquals(4400, ep.durationSec)
    assertEquals("3 hours ago", ep.uploadDate)
    assertEquals(85_000L, ep.viewCount)
    assertEquals("What if everything you believe is a construct?", ep.description)
  }

  @Test
  fun parsesSearchResultsWithDetailedMetadataSnippets() {
    val raw =
      """
      {
        "contents": {
          "twoColumnBrowseResultsRenderer": {
            "tabs": [
              {
                "tabRenderer": {
                  "content": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "itemSectionRenderer": {
                            "contents": [
                              {
                                "videoRenderer": {
                                  "videoId": "searchVid01",
                                  "title": { "runs": [ { "text": "Dune Episode 69" } ] },
                                  "lengthText": { "simpleText": "54:00" },
                                  "publishedTimeText": { "simpleText": "1 day ago" },
                                  "detailedMetadataSnippets": [
                                    { "snippetText": { "runs": [ { "text": "Deep dive into " }, { "text": "Dune worldbuilding" } ] } }
                                  ]
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
              }
            ]
          }
        }
      }
      """.trimIndent()

    val root = json.parseToJsonElement(raw).jsonObject
    val slice = ChannelBrowseClient.parseBrowseFeedJson(root)
    assertEquals(1, slice.videos.size)
    val ep = slice.videos.first()
    assertEquals("searchVid01", ep.id)
    assertEquals(3240, ep.durationSec)
    assertEquals("1 day ago", ep.uploadDate)
    assertTrue(ep.description?.contains("Dune worldbuilding") == true)
  }

  @Test
  fun parsesLockupViewModelWithBottomOverlayDurationLatestChipAndFiltersLiveAndShorts() {
    val raw =
      """
      {
        "contents": {
          "twoColumnBrowseResultsRenderer": {
            "tabs": [
              {
                "tabRenderer": {
                  "title": "Videos",
                  "selected": true,
                  "content": {
                    "richGridRenderer": {
                      "header": {
                        "chipBarViewModel": {
                          "chips": [
                            { "chipViewModel": { "text": "Latest", "selected": false, "tapCommand": { "innertubeCommand": { "continuationCommand": { "token": "LATEST_TOK" } } } } },
                            { "chipViewModel": { "text": "Popular", "selected": true } }
                          ]
                        }
                      },
                      "contents": [
                        {
                          "richItemRenderer": {
                            "content": {
                              "lockupViewModel": {
                                "contentId": "WIjCZBQHGCc",
                                "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                                "contentImage": {
                                  "thumbnailViewModel": {
                                    "image": { "sources": [ { "url": "https://i.ytimg.com/vi/WIjCZBQHGCc/hq720.jpg", "width": 720 } ] },
                                    "overlays": [
                                      {
                                        "thumbnailBottomOverlayViewModel": {
                                          "badges": [
                                            { "thumbnailBadgeViewModel": { "text": "4:31:32", "badgeStyle": "THUMBNAIL_OVERLAY_BADGE_STYLE_DEFAULT" } }
                                          ]
                                        }
                                      }
                                    ]
                                  }
                                },
                                "metadata": {
                                  "lockupMetadataViewModel": {
                                    "title": { "content": "Foundations of Hindi Literature" },
                                    "metadata": {
                                      "contentMetadataViewModel": {
                                        "metadataRows": [
                                          { "metadataParts": [ { "text": { "content": "SyllabuswithRohit" } } ] },
                                          { "metadataParts": [ { "text": { "content": "20K views" } }, { "text": { "content": "1 day ago" } } ] }
                                        ]
                                      }
                                    }
                                  }
                                }
                              }
                            }
                          }
                        },
                        {
                          "richItemRenderer": {
                            "content": {
                              "lockupViewModel": {
                                "contentId": "LIVE_NOW_01",
                                "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                                "contentImage": {
                                  "thumbnailViewModel": {
                                    "overlays": [
                                      {
                                        "thumbnailBottomOverlayViewModel": {
                                          "badges": [
                                            { "thumbnailBadgeViewModel": { "text": "LIVE", "badgeStyle": "THUMBNAIL_OVERLAY_BADGE_STYLE_LIVE" } }
                                          ]
                                        }
                                      }
                                    ]
                                  }
                                },
                                "metadata": { "lockupMetadataViewModel": { "title": { "content": "Live Q&A Stream" } } }
                              }
                            }
                          }
                        },
                        {
                          "richItemRenderer": {
                            "content": {
                              "lockupViewModel": {
                                "contentId": "EXACT_60S_1",
                                "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                                "contentImage": {
                                  "thumbnailViewModel": {
                                    "overlays": [
                                      { "thumbnailBottomOverlayViewModel": { "badges": [ { "thumbnailBadgeViewModel": { "text": "1:00" } } ] } }
                                    ]
                                  }
                                },
                                "metadata": { "lockupMetadataViewModel": { "title": { "content": "Borderline 60s Short" } } }
                              }
                            }
                          }
                        },
                        {
                          "richItemRenderer": {
                            "content": {
                              "lockupViewModel": {
                                "contentId": "EXACT_61S_1",
                                "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                                "contentImage": {
                                  "thumbnailViewModel": {
                                    "overlays": [
                                      { "thumbnailBottomOverlayViewModel": { "badges": [ { "thumbnailBadgeViewModel": { "text": "1:01" } } ] } }
                                    ]
                                  }
                                },
                                "metadata": { "lockupMetadataViewModel": { "title": { "content": "Valid 61s Episode" } } }
                              }
                            }
                          }
                        },
                        {
                          "richItemRenderer": {
                            "content": {
                              "lockupViewModel": {
                                "contentId": "NO_DUR_0001",
                                "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                                "contentImage": { "thumbnailViewModel": {} },
                                "metadata": { "lockupMetadataViewModel": { "title": { "content": "Upcoming Premiere" } } }
                              }
                            }
                          }
                        }
                      ]
                    }
                  }
                }
              }
            ]
          }
        }
      }
      """.trimIndent()

    val root = json.parseToJsonElement(raw).jsonObject
    val slice = ChannelBrowseClient.parseBrowseFeedJson(root)
    assertEquals(false, slice.latestSortSelected)
    assertEquals("LATEST_TOK", slice.latestSortToken)
    assertEquals(listOf("WIjCZBQHGCc", "EXACT_61S_1"), slice.videos.map { it.id })
    assertEquals(16292, slice.videos[0].durationSec)
    assertEquals("1 day ago", slice.videos[0].uploadDate)
    assertEquals(20_000L, slice.videos[0].viewCount)
    assertEquals(61, slice.videos[1].durationSec)
  }

  @Test
  fun parsesC4HeaderVideoCountFourPartDurationAndIndianUnits() {
    val raw =
      """
      {
        "header": {
          "c4TabbedHeaderRenderer": {
            "title": "Think School",
            "subscriberCountText": { "simpleText": "3.4 lakh subscribers" },
            "videosCountText": { "runs": [ { "text": "821" }, { "text": " videos" } ] }
          }
        }
      }
      """.trimIndent()
    val parsed = ChannelBrowseClient.parseChannelBrowseJson(json.parseToJsonElement(raw).jsonObject, "UC_TS")
    assertEquals(340_000L, parsed.subscriberCount)
    assertEquals(821, parsed.totalVideoCount)

    assertEquals(90_213, ChannelBrowseClient.parseDurationClockSeconds("25:03:33"))
    assertEquals(90_213, ChannelBrowseClient.parseDurationClockSeconds("1:01:03:33"))
    assertEquals(12_000_000L, ChannelBrowseClient.parseCompactCount("1.2 crore subscribers"))
  }
}
