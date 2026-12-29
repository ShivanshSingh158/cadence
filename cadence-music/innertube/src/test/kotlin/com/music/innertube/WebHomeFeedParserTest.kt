package com.music.innertube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebHomeFeedParserTest {
  @Test
  fun parsesVideoRendererAndLockupViewModelWithChipsAndContinuation() {
    val json =
      """
      {
        "header": {
          "feedFilterChipBarRenderer": {
            "contents": [
              {
                "chipCloudChipRenderer": {
                  "text": { "simpleText": "All" },
                  "isSelected": true
                }
              },
              {
                "chipCloudChipRenderer": {
                  "text": { "simpleText": "Podcasts" },
                  "isSelected": false,
                  "navigationEndpoint": {
                    "continuationCommand": { "token": "CHIP_PODCASTS_TOKEN" }
                  }
                }
              }
            ]
          }
        },
        "contents": {
          "twoColumnBrowseResultsRenderer": {
            "tabs": [
              {
                "tabRenderer": {
                  "content": {
                    "richGridRenderer": {
                      "contents": [
                        {
                          "richItemRenderer": {
                            "content": {
                              "videoRenderer": {
                                "videoId": "vid_news_1",
                                "title": { "runs": [{ "text": "Akhilesh Yadav Backdoor Meeting" }] },
                                "ownerText": {
                                  "runs": [
                                    {
                                      "text": "News Pinch",
                                      "navigationEndpoint": {
                                        "browseEndpoint": { "browseId": "UCnews1" }
                                      }
                                    }
                                  ]
                                },
                                "ownerBadges": [
                                  {
                                    "metadataBadgeRenderer": {
                                      "icon": { "iconType": "CHECK_CIRCLE_THICK" },
                                      "style": "BADGE_STYLE_TYPE_VERIFIED"
                                    }
                                  }
                                ],
                                "channelThumbnailSupportedRenderers": {
                                  "channelThumbnailWithLinkRenderer": {
                                    "thumbnail": {
                                      "thumbnails": [
                                        { "url": "//yt3.ggpht.com/newspinch-avatar=s68" }
                                      ]
                                    }
                                  }
                                },
                                "thumbnail": {
                                  "thumbnails": [
                                    { "url": "https://i.ytimg.com/vi/vid_news_1/hqdefault.jpg" },
                                    { "url": "https://i.ytimg.com/vi/vid_news_1/maxresdefault.jpg" }
                                  ]
                                },
                                "lengthText": { "simpleText": "22:31" },
                                "shortViewCountText": { "simpleText": "145K views" },
                                "publishedTimeText": { "simpleText": "12 hours ago" },
                                "thumbnailOverlays": [
                                  {
                                    "thumbnailOverlayResumePlaybackRenderer": {
                                      "percentDurationWatched": 37
                                    }
                                  }
                                ]
                              }
                            }
                          }
                        },
                        {
                          "richItemRenderer": {
                            "content": {
                              "lockupViewModel": {
                                "contentId": "vid_zero1_2",
                                "contentType": "LOCKUP_CONTENT_TYPE_VIDEO",
                                "contentImage": {
                                  "thumbnailViewModel": {
                                    "image": {
                                      "sources": [
                                        { "url": "https://i.ytimg.com/vi/vid_zero1_2/hq720.jpg" }
                                      ]
                                    },
                                    "overlays": [
                                      {
                                        "thumbnailBottomOverlayViewModel": {
                                          "badges": [
                                            { "thumbnailBadgeViewModel": { "text": "15:46" } }
                                          ],
                                          "progressBar": {
                                            "thumbnailOverlayProgressBarViewModel": {
                                              "startPercent": 52
                                            }
                                          }
                                        }
                                      }
                                    ]
                                  }
                                },
                                "metadata": {
                                  "lockupMetadataViewModel": {
                                    "title": { "content": "Fix Your Finances for 2027" },
                                    "image": {
                                      "decoratedAvatarViewModel": {
                                        "avatar": {
                                          "avatarViewModel": {
                                            "image": {
                                              "sources": [
                                                { "url": "https://yt3.ggpht.com/zero1=s68" }
                                              ]
                                            }
                                          }
                                        },
                                        "rendererContext": {
                                          "commandContext": {
                                            "onTap": {
                                              "innertubeCommand": {
                                                "browseEndpoint": { "browseId": "UCzero1" }
                                              }
                                            }
                                          }
                                        }
                                      }
                                    },
                                    "metadata": {
                                      "contentMetadataViewModel": {
                                        "metadataRows": [
                                          {
                                            "metadataParts": [
                                              {
                                                "text": {
                                                  "content": "Zero1 by Zerodha",
                                                  "attachmentRuns": [
                                                    {
                                                      "element": {
                                                        "type": {
                                                          "imageType": {
                                                            "image": {
                                                              "sources": [
                                                                {
                                                                  "clientResource": {
                                                                    "imageName": "CHECK_CIRCLE_FILLED"
                                                                  }
                                                                }
                                                              ]
                                                            }
                                                          }
                                                        }
                                                      }
                                                    }
                                                  ]
                                                }
                                              }
                                            ]
                                          },
                                          {
                                            "metadataParts": [
                                              { "text": { "content": "225K views" } },
                                              { "text": { "content": "3 days ago" } }
                                            ]
                                          }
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
                              "videoRenderer": {
                                "videoId": "vid_live_3",
                                "title": { "simpleText": "Live Budget Debate" },
                                "ownerText": { "runs": [{ "text": "Khabargaon" }] },
                                "badges": [
                                  {
                                    "metadataBadgeRenderer": {
                                      "style": "BADGE_STYLE_TYPE_LIVE_NOW",
                                      "label": "LIVE"
                                    }
                                  }
                                ],
                                "shortViewCountText": { "simpleText": "18K watching" }
                              }
                            }
                          }
                        },
                        {
                          "continuationItemRenderer": {
                            "continuationEndpoint": {
                              "continuationCommand": { "token": "NEXT_PAGE_TOKEN" }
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

    val res = YouTube.parseWebHomeFeedJson(json)
    assertEquals(2, res.chips.size)
    assertEquals("All", res.chips[0].title)
    assertTrue(res.chips[0].isSelected)
    assertEquals("CHIP_PODCASTS_TOKEN", res.chips[1].continuationToken)
    assertEquals("NEXT_PAGE_TOKEN", res.continuationToken)

    assertEquals(3, res.items.size)

    val first = res.items[0]
    assertEquals("vid_news_1", first.videoId)
    assertEquals("News Pinch", first.channelName)
    assertEquals("UCnews1", first.channelId)
    assertEquals("https://yt3.ggpht.com/newspinch-avatar=s68", first.channelAvatarUrl)
    assertEquals("https://i.ytimg.com/vi/vid_news_1/maxresdefault.jpg", first.thumbnailUrl)
    assertEquals(22 * 60 + 31, first.durationSec)
    assertEquals("145K views", first.viewCountLabel)
    assertEquals("12 hours ago", first.publishedLabel)
    assertEquals(37, first.percentWatched)
    assertTrue(first.isVerified)
    assertFalse(first.isLive)

    val second = res.items[1]
    assertEquals("vid_zero1_2", second.videoId)
    assertEquals("Zero1 by Zerodha", second.channelName)
    assertEquals("UCzero1", second.channelId)
    assertEquals("https://yt3.ggpht.com/zero1=s68", second.channelAvatarUrl)
    assertEquals(15 * 60 + 46, second.durationSec)
    assertEquals("225K views", second.viewCountLabel)
    assertEquals("3 days ago", second.publishedLabel)
    assertEquals(52, second.percentWatched)
    assertTrue(second.isVerified)

    val live = res.items[2]
    assertEquals("vid_live_3", live.videoId)
    assertTrue(live.isLive)
    assertNull(live.durationSec)
    assertEquals("18K watching", live.viewCountLabel)
  }

  @Test
  fun stripsAllShortsPostsNudgesAndAds() {
    val json =
      """
      {
        "contents": {
          "richGridRenderer": {
            "contents": [
              { "reelShelfRenderer": { "items": [{ "videoRenderer": { "videoId": "bad_short_1", "title": { "simpleText": "S1" } } }] } },
              { "shortsLockupViewModel": { "videoRenderer": { "videoId": "bad_short_2", "title": { "simpleText": "S2" } } } },
              { "reelItemRenderer": { "videoId": "bad_short_3" } },
              {
                "richShelfRenderer": {
                  "title": { "simpleText": "Shorts" },
                  "contents": [{ "videoRenderer": { "videoId": "bad_short_4", "title": { "simpleText": "S4" } } }]
                }
              },
              {
                "richItemRenderer": {
                  "content": {
                    "videoRenderer": {
                      "videoId": "bad_short_url",
                      "title": { "simpleText": "Vertical clip" },
                      "navigationEndpoint": {
                        "commandMetadata": { "webCommandMetadata": { "url": "/shorts/bad_short_url" } }
                      }
                    }
                  }
                }
              },
              {
                "richItemRenderer": {
                  "content": {
                    "videoRenderer": {
                      "videoId": "bad_short_badge",
                      "title": { "simpleText": "Badge short" },
                      "thumbnailOverlays": [
                        { "thumbnailOverlayTimeStatusRenderer": { "style": "SHORTS" } }
                      ]
                    }
                  }
                }
              },
              { "backstagePostThreadRenderer": { "videoRenderer": { "videoId": "bad_post_1", "title": { "simpleText": "P1" } } } },
              { "postRenderer": { "videoRenderer": { "videoId": "bad_post_2", "title": { "simpleText": "P2" } } } },
              { "pollRenderer": { "videoRenderer": { "videoId": "bad_poll", "title": { "simpleText": "Poll" } } } },
              { "feedNudgeRenderer": { "title": { "simpleText": "Got it, we'll show you fewer Shorts on Home" } } },
              { "adSlotRenderer": { "videoRenderer": { "videoId": "bad_ad", "title": { "simpleText": "Ad" } } } },
              { "promotedVideoRenderer": { "videoId": "bad_promo", "title": { "simpleText": "Promo" } } },
              {
                "richItemRenderer": {
                  "content": {
                    "videoRenderer": {
                      "videoId": "good_keep_1",
                      "title": { "simpleText": "Real Long Video" },
                      "ownerText": { "runs": [{ "text": "In Other Words" }] },
                      "lengthText": { "simpleText": "18:10" }
                    }
                  }
                }
              }
            ]
          }
        }
      }
      """.trimIndent()

    val res = YouTube.parseWebHomeFeedJson(json)
    assertEquals(1, res.items.size)
    assertEquals("good_keep_1", res.items[0].videoId)
    assertNotNull(res.items[0].durationSec)
  }
}
