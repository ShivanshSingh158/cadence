package com.music.innertube.pages

import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.response.BrowseResponse
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseResultPodcastTest {

  @OptIn(ExperimentalSerializationApi::class)
  private val json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
  }

  private fun decode(raw: String): BrowseResponse =
    json.decodeFromString(BrowseResponse.serializer(), raw)

  @Test
  fun parsesTwoColumnNewEpisodesPlaylistShelfAndHeader() {
    val raw =
      """
      {
        "responseContext": {},
        "contents": {
          "twoColumnBrowseResultsRenderer": {
            "tabs": [
              {
                "tabRenderer": {
                  "content": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "musicResponsiveHeaderRenderer": {
                            "title": { "runs": [ { "text": "Your new episodes" } ] },
                            "subtitle": { "runs": [ { "text": "Auto playlist" } ] },
                            "buttons": []
                          }
                        }
                      ]
                    }
                  }
                }
              }
            ],
            "secondaryContents": {
              "sectionListRenderer": {
                "contents": [
                  {
                    "musicPlaylistShelfRenderer": {
                      "playlistId": "RDPN",
                      "contents": [
                        {
                          "musicMultiRowListItemRenderer": {
                            "title": { "runs": [ { "text": "HILARIOUS Advice from Gen Z's FAV Ankur Warikoo" } ] },
                            "secondTitle": {
                              "runs": [
                                {
                                  "text": "PGX Raw & Real",
                                  "navigationEndpoint": {
                                    "browseEndpoint": { "browseId": "MPSPPL123456" }
                                  }
                                }
                              ]
                            },
                            "subtitle": { "runs": [ { "text": "271K views" }, { "text": " • " }, { "text": "2d ago" } ] },
                            "thumbnail": {
                              "musicThumbnailRenderer": {
                                "thumbnail": {
                                  "thumbnails": [ { "url": "https://i.ytimg.com/vi/ep1/hqdefault.jpg", "width": 480, "height": 360 } ]
                                }
                              }
                            },
                            "onTap": {
                              "watchEndpoint": { "videoId": "ep1" }
                            },
                            "playbackProgress": {
                              "musicPlaybackProgressRenderer": {
                                "durationText": { "runs": [ { "text": "1 hr 40 min" } ] },
                                "playbackProgressPercentage": 0
                              }
                            }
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
      }
      """.trimIndent()

    val result = BrowseResult.fromBrowseResponse(decode(raw))
    assertEquals("Your new episodes", result.title)
    assertEquals(1, result.items.size)
    val items = result.items.first().items
    assertEquals(1, items.size)
    val ep = items.first() as SongItem
    assertEquals("ep1", ep.id)
    assertEquals("PGX Raw & Real", ep.artists.first().name)
    assertTrue(ep.isPodcastEpisode)
    assertEquals(6000, ep.duration)
  }

  @Test
  fun parsesDirectSectionListMusicShelfMultiRowEpisodes() {
    val raw =
      """
      {
        "responseContext": {},
        "header": {
          "musicHeaderRenderer": {
            "title": { "runs": [ { "text": "Episodes" } ] }
          }
        },
        "contents": {
          "sectionListRenderer": {
            "contents": [
              {
                "musicShelfRenderer": {
                  "title": { "runs": [ { "text": "Latest" } ] },
                  "contents": [
                    {
                      "musicMultiRowListItemRenderer": {
                        "title": { "runs": [ { "text": "Psychopolitics in Hindi" } ] },
                        "secondTitle": { "runs": [ { "text": "Psychology" } ] },
                        "thumbnail": {
                          "musicThumbnailRenderer": {
                            "thumbnail": {
                              "thumbnails": [ { "url": "https://i.ytimg.com/vi/ep2/hqdefault.jpg", "width": 480, "height": 360 } ]
                            }
                          }
                        },
                        "onTap": { "watchEndpoint": { "videoId": "ep2" } }
                      }
                    }
                  ]
                }
              }
            ]
          }
        }
      }
      """.trimIndent()

    val result = BrowseResult.fromBrowseResponse(decode(raw))
    assertEquals("Episodes", result.title)
    assertEquals("Latest", result.items.first().title)
    val ep = result.items.first().items.first() as SongItem
    assertEquals("ep2", ep.id)
    assertTrue(ep.isPodcastEpisode)
  }

  @Test
  fun parsesCarouselWithPodcastShowAndTwoRowEpisode() {
    val raw =
      """
      {
        "responseContext": {},
        "contents": {
          "singleColumnBrowseResultsRenderer": {
            "tabs": [
              {
                "tabRenderer": {
                  "content": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "musicCarouselShelfRenderer": {
                            "header": {
                              "musicCarouselShelfBasicHeaderRenderer": {
                                "title": { "runs": [ { "text": "Shows & Episodes" } ] }
                              }
                            },
                            "itemSize": "MUSIC_CAROUSEL_SHELF_ITEM_SIZE_SMALL",
                            "contents": [
                              {
                                "musicTwoRowItemRenderer": {
                                  "aspectRatio": "MUSIC_TWO_ROW_ITEM_THUMBNAIL_ASPECT_RATIO_SQUARE",
                                  "title": { "runs": [ { "text": "Episode Card" } ] },
                                  "subtitle": { "runs": [ { "text": "54 minutes left" }, { "text": " • " }, { "text": "Some Show", "navigationEndpoint": { "browseEndpoint": { "browseId": "MPSPPL999" } } } ] },
                                  "thumbnailRenderer": {
                                    "musicThumbnailRenderer": {
                                      "thumbnail": {
                                        "thumbnails": [ { "url": "https://i.ytimg.com/vi/ep3/hqdefault.jpg", "width": 480, "height": 360 } ]
                                      }
                                    }
                                  },
                                  "navigationEndpoint": {
                                    "browseEndpoint": {
                                      "browseId": "MPEDep3",
                                      "browseEndpointContextSupportedConfigs": {
                                        "browseEndpointContextMusicConfig": {
                                          "pageType": "MUSIC_PAGE_TYPE_NON_MUSIC_AUDIO_TRACK_PAGE"
                                        }
                                      }
                                    }
                                  }
                                }
                              },
                              {
                                "musicTwoRowItemRenderer": {
                                  "aspectRatio": "MUSIC_TWO_ROW_ITEM_THUMBNAIL_ASPECT_RATIO_SQUARE",
                                  "title": { "runs": [ { "text": "My Podcast Show" } ] },
                                  "subtitle": { "runs": [ { "text": "Host Name", "navigationEndpoint": { "browseEndpoint": { "browseId": "UC123" } } } ] },
                                  "thumbnailRenderer": {
                                    "musicThumbnailRenderer": {
                                      "thumbnail": {
                                        "thumbnails": [ { "url": "https://i.ytimg.com/vi/show1/hqdefault.jpg", "width": 480, "height": 360 } ]
                                      }
                                    }
                                  },
                                  "navigationEndpoint": {
                                    "browseEndpoint": { "browseId": "MPSPPLshow1" }
                                  }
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

    val result = BrowseResult.fromBrowseResponse(decode(raw))
    assertEquals(1, result.items.size)
    val items = result.items.first().items
    assertEquals(2, items.size)
    val ep = items[0] as SongItem
    assertEquals("ep3", ep.id)
    assertTrue(ep.isPodcastEpisode)
    val show = items[1] as PlaylistItem
    assertEquals("PLshow1", show.id)
    assertTrue(show.isPodcast)
  }
}
