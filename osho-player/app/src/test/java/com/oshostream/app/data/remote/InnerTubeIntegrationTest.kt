package com.oshostream.app.data.remote

import com.oshostream.app.data.local.RecommendationScoringBrain
import com.oshostream.app.data.model.EpisodeHeatmapPoint
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerTubeIntegrationTest {

  private val json = Json { ignoreUnknownKeys = true }
  private val httpClient = OkHttpClient()
  private val sessionManager = InnerTubeSessionManager(httpClient, appContext = null)
  private val client = InnerTubeClient(httpClient, sessionManager)

  @Test
  fun sapisidHash_computesValidSha1AuthHeaderAndExtractsCookie() {
    val cookieHeader =
      "PREF=tz=Asia.Calcutta; SAPISID=my_secret_sapi_token; __Secure-3PAPISID=backup_3p"
    val extracted = InnerTubeSessionManager.extractSapisidFromCookies(cookieHeader)
    assertEquals("my_secret_sapi_token", extracted)

    val authHeader =
      InnerTubeSessionManager.computeSapisidHash(
        sapisid = extracted!!,
        origin = "https://www.youtube.com",
        epochSeconds = 1_700_000_000L,
      )
    assertTrue(authHeader.startsWith("SAPISIDHASH 1700000000_"))
    val digestPart = authHeader.substringAfter("SAPISIDHASH 1700000000_")
    assertEquals(40, digestPart.length)
    assertTrue(digestPart.all { it in '0'..'9' || it in 'a'..'f' })

    // Cookie fallback when SAPISID absent
    val fallback =
      InnerTubeSessionManager.extractSapisidFromCookies("SID=abc; __Secure-3PAPISID=three_p_tok")
    assertEquals("three_p_tok", fallback)

    // Auth headers must strictly stay empty when useAuthCookies = false
    assertTrue(sessionManager.buildAuthHeaders(useAuthCookies = false).isEmpty())
  }

  @Test
  fun storyboardResolver_parsesSpecAndComputesSheetGeometry() {
    val spec =
      "https://i.ytimg.com/sb/VID123/storyboard3_L\$L/\$N.jpg?sqp=abc|" +
        "48#27#100#10#10#0#default#rs\$LOW_SIG|" +
        "80#45#120#10#10#5000#M\$M#rs\$MID_SIG|" +
        "160#90#120#5#5#5000#M\$M#rs\$HIGH_SIG"

    val best = StoryboardResolver.parseBestLevel(spec)
    assertNotNull(best)
    assertEquals(2, best!!.levelIndex)
    assertEquals(160, best.tileWidth)
    assertEquals(90, best.tileHeight)
    assertEquals(25, best.framesPerSheet)

    // Position 135_000ms @ 5000ms/frame = frame 27 -> sheet 1, indexInSheet 2 -> col=2, row=0
    val frame = StoryboardResolver.resolveFrame(best, positionMs = 135_000L, durationMs = 600_000L)
    assertNotNull(frame)
    assertEquals(27, frame!!.frameIndex)
    assertEquals(2, frame.col)
    assertEquals(0, frame.row)
    assertEquals(320, frame.srcX)
    assertEquals(0, frame.srcY)
    assertEquals(
      "https://i.ytimg.com/sb/VID123/storyboard3_L2/M1.jpg?sqp=abc&sigh=rs\$HIGH_SIG",
      frame.sheetUrl,
    )
  }

  @Test
  fun innerTubeClient_parsesPodcastsHubCategoriesShowsAndEpisodes() {
    val payload =
      """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [
                            {
                              "chipCloudRenderer": {
                                "chips": [
                                  {
                                    "chipCloudChipRenderer": {
                                      "text": {"runs": [{"text": "Philosophy"}]},
                                      "navigationEndpoint": {"browseEndpoint": {"browseId": "FEmusic_podcasts", "params": "ggMKEghwaGlsb3NvcGg="}}
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "musicCarouselShelfRenderer": {
                                "contents": [
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": {"runs": [{"text": "The Seen and the Unseen"}]},
                                      "subtitle": {"runs": [{"text": "Amit Varma"}]},
                                      "navigationEndpoint": {"browseEndpoint": {"browseId": "VLPLshow123"}}
                                    }
                                  },
                                  {
                                    "musicTwoRowItemRenderer": {
                                      "title": {"runs": [{"text": "How Markets Shape Cities"}]},
                                      "subtitle": {"runs": [{"text": "Mindscape Podcast"}]},
                                      "navigationEndpoint": {"watchEndpoint": {"videoId": "epVideo987"}}
                                    }
                                  }
                                ]
                              }
                            }
                          ]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """
        .trimIndent()

    val hub = client.parsePodcastsHubJson(json.parseToJsonElement(payload).jsonObject)
    assertEquals(1, hub.categories.size)
    assertEquals("Philosophy", hub.categories.first().label)
    assertEquals(1, hub.shows.size)
    assertEquals("ytp:PLshow123", hub.shows.first().slug)
    assertEquals(0, hub.shows.first().episodeCount)
    assertTrue(
      com.oshostream.app.data.local.SpokenContentPurityGate.isStrictSpokenShowPlaylist(
        hub.shows.first()
      )
    )
    assertEquals(1, hub.episodes.size)
    assertEquals("ytv:epVideo987", hub.episodes.first().slug)
  }

  @Test
  fun innerTubeClient_parsesMusicMultiRowEpisodesAndShelfCategories() {
    val payload =
      """
            {
              "contents": {
                "singleColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [
                            {
                              "musicCarouselShelfRenderer": {
                                "header": {
                                  "musicCarouselShelfBasicHeaderRenderer": {
                                    "title": {"runs": [{"text": "Ancient History"}]}
                                  }
                                },
                                "contents": [
                                  {
                                    "musicMultiRowListItemRenderer": {
                                      "title": {"runs": [{"text": "Fall of Bronze Age Civilizations"}]},
                                      "secondTitle": {"runs": [{"text": "History Deep Dive", "navigationEndpoint": {"browseEndpoint": {"browseId": "MPSPPLhist001"}}}]},
                                      "subtitle": {"runs": [{"text": "420K views"}, {"text": " • "}, {"text": "2d ago"}]},
                                      "playbackProgress": {"musicPlaybackProgressRenderer": {"durationText": {"runs": [{"text": " • "}, {"text": "58 min"}]}}},
                                      "thumbnail": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://i.ytimg.com/vi/histVid77/hq720.jpg"}]}}},
                                      "onTap": {"watchEndpoint": {"videoId": "histVid77"}}
                                    }
                                  }
                                ]
                              }
                            },
                            {
                              "musicCarouselShelfRenderer": {
                                "header": {
                                  "musicCarouselShelfBasicHeaderRenderer": {
                                    "title": {"runs": [{"text": "Cricket"}]}
                                  }
                                },
                                "contents": [
                                  {
                                    "musicMultiRowListItemRenderer": {
                                      "title": {"runs": [{"text": "IPL Highlights"}]},
                                      "onTap": {"watchEndpoint": {"videoId": "noiseVid01"}}
                                    }
                                  }
                                ]
                              }
                            }
                          ]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """
        .trimIndent()

    val hub = client.parsePodcastsHubJson(json.parseToJsonElement(payload).jsonObject)
    assertEquals(1, hub.categories.size)
    assertEquals("Ancient History", hub.categories.first().label)
    assertTrue(hub.categories.first().params.startsWith("shelf:"))
    assertEquals(1, hub.episodes.size)
    val ep = hub.episodes.first()
    assertEquals("ytv:histVid77", ep.slug)
    assertEquals("ytp:MPSPPLhist001", ep.seriesSlug)
    assertEquals("History Deep Dive", ep.seriesTitle)
    assertEquals(58L * 60_000L, ep.durationMs)
    assertTrue(ep.tags.contains("Ancient History"))
  }

  @Test
  fun innerTubeClient_parsesModernHomeLockupViewModel() {
    val payload =
      """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "richGridRenderer": {
                          "contents": [{
                            "richItemRenderer": {
                              "content": {
                                "lockupViewModel": {
                                  "contentId": "homeLockupVid01",
                                  "contentImage": {
                                    "thumbnailViewModel": {
                                      "image": {"sources": [{"url": "https://i.ytimg.com/vi/homeLockupVid01/hqdefault.jpg"}]},
                                      "overlays": [{"thumbnailOverlayBadgeViewModel": {"thumbnailBadges": [{"thumbnailBadgeViewModel": {"text": "58:14"}}]}}]
                                    }
                                  },
                                  "metadata": {
                                    "lockupMetadataViewModel": {
                                      "title": {"content": "Long-Form Philosophy Dialogue"},
                                      "metadata": {
                                        "contentMetadataViewModel": {
                                          "metadataRows": [
                                            {"metadataParts": [{"text": {"content": "Sean Carroll", "commandRuns": [{"onTap": {"innertubeCommand": {"browseEndpoint": {"browseId": "UCsean123"}}}}]}}]},
                                            {"metadataParts": [{"text": {"content": "12K views"}}, {"text": {"content": "2 days ago"}}]}
                                          ]
                                        }
                                      }
                                    }
                                  }
                                }
                              }
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """
        .trimIndent()
    val feed = client.parseBrowseFeedJson(json.parseToJsonElement(payload).jsonObject)
    assertEquals(1, feed.episodes.size)
    assertEquals("ytv:homeLockupVid01", feed.episodes.first().slug)
    assertEquals("Sean Carroll", feed.episodes.first().seriesTitle)
    assertEquals(3_494_000L, feed.episodes.first().durationMs)
  }

  @Test
  fun innerTubeClient_parsesWatchNextContinuationsHeatMarkersAndFeedbackTokens() {
    val payload =
      """
            {
              "contents": {
                "twoColumnWatchNextResults": {
                  "secondaryResults": {
                    "secondaryResults": {
                      "results": [
                        {
                          "compactVideoRenderer": {
                            "videoId": "talk_long_001",
                            "title": {"simpleText": "Stoicism for Deep Thinkers"},
                            "longBylineText": {"runs": [{"text": "Academy of Ideas", "navigationEndpoint": {"browseEndpoint": {"browseId": "UCchan001"}}}]},
                            "lengthText": {"simpleText": "42:10"},
                            "menu": {
                              "menuRenderer": {
                                "items": [
                                  {"menuServiceItemRenderer": {"serviceEndpoint": {"feedbackEndpoint": {"feedbackToken": "fb_tok_999"}}}}
                                ]
                              }
                            }
                          }
                        },
                        {
                          "compactVideoRenderer": {
                            "videoId": "short_clip_002",
                            "title": {"simpleText": "30 Second Highlight"},
                            "lengthText": {"simpleText": "0:35"}
                          }
                        }
                      ],
                      "continuations": [
                        {"nextRadioContinuationData": {"continuation": "cont_radio_abc"}}
                      ]
                    }
                  }
                }
              },
              "frameworkUpdates": {
                "entityBatchUpdate": {
                  "mutations": [
                    {
                      "payload": {
                        "macroMarkersListEntity": {
                          "markersList": {
                            "markers": [
                              {"startMillis": "0", "durationMillis": "30000", "intensityScoreNormalized": 0.15},
                              {"startMillis": "1200000", "durationMillis": "30000", "intensityScoreNormalized": 0.94}
                            ]
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """
        .trimIndent()

    val next =
      client.parseWatchNextJson(
        json.parseToJsonElement(payload).jsonObject,
        seedVideoId = "seed_vid",
      )
    assertEquals("cont_radio_abc", next.continuationToken)
    assertEquals(1, next.items.size)
    assertEquals("ytv:talk_long_001", next.items.first().slug)
    assertEquals("fb_tok_999", next.items.first().feedbackToken)
    assertEquals(2, next.heatMarkers.size)
    assertEquals(1_200_000L, next.heatMarkers[1].startMs)
    assertEquals(0.94f, next.heatMarkers[1].intensity, 0.01f)
  }

  @Test
  fun innerTubeClient_parsesPlayerAdaptiveStreamsAndStoryboards() {
    val payload =
      """
            {
              "videoDetails": {
                "videoId": "playVid123",
                "title": "Consciousness Explained",
                "author": "Science Salon",
                "channelId": "UCsci999",
                "lengthSeconds": "3600",
                "viewCount": "450000"
              },
              "storyboards": {
                "playerStoryboardSpecRenderer": {
                  "spec": "https://i.ytimg.com/sb/playVid123/storyboard3_L${'$'}L/${'$'}N.jpg|80#45#60#10#10#5000#M${'$'}M#rs${'$'}SIG1"
                }
              },
              "captions": {
                "playerCaptionsTracklistRenderer": {
                  "captionTracks": [
                    {"languageCode": "en", "baseUrl": "https://www.youtube.com/api/timedtext?v=playVid123"}
                  ]
                }
              },
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 64000,
                    "url": "https://rr1.googlevideo.com/videoplayback?id=dubbed",
                    "audioTrack": {"id": "hi.auto", "displayName": "Hindi (auto-dubbed)", "audioIsDefault": false},
                    "initRange": {"start": "0", "end": "500"},
                    "indexRange": {"start": "501", "end": "2400"}
                  },
                  {
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 140000,
                    "url": "https://rr1.googlevideo.com/videoplayback?id=orig",
                    "audioTrack": {"id": "en.4", "displayName": "English original", "audioIsDefault": true},
                    "initRange": {"start": "0", "end": "520"},
                    "indexRange": {"start": "521", "end": "2500"}
                  },
                  {
                    "mimeType": "video/mp4; codecs=\"avc1.4d401f\"",
                    "bitrate": 1200000,
                    "width": 1280,
                    "height": 720,
                    "fps": 30,
                    "url": "https://rr1.googlevideo.com/videoplayback?id=vid720",
                    "initRange": {"start": "0", "end": "700"},
                    "indexRange": {"start": "701", "end": "3400"}
                  }
                ]
              }
            }
        """
        .trimIndent()

    val player =
      client.parsePlayerJson(
        json.parseToJsonElement(payload).jsonObject,
        "playVid123",
        "ANDROID_VR",
      )
    assertNotNull(player)
    assertEquals(2, player!!.audioTracks.size)
    // Original non-dubbed audio must rank first!
    assertTrue(player.audioTracks.first().isOriginal)
    assertFalse(player.audioTracks.first().isAutoDubbed)
    assertEquals(1, player.videoTracks.size)
    assertEquals(720, player.videoTracks.first().height)
    assertTrue(player.storyboardSpec.contains("storyboard3_L"))
    assertTrue(player.captionBaseUrl!!.contains("timedtext"))
  }

  @Test
  fun innerTubeClient_parsesCommunityPostsAndFeaturedChannels() {
    val payload =
      """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "backstagePostRenderer": {
                                    "postId": "UgkxPost1",
                                    "authorText": {"runs": [{"text": "Mindscape"}]},
                                    "publishedTimeText": {"runs": [{"text": "2 days ago"}]},
                                    "contentText": {"runs": [{"text": "Reading list for Episode 300!"}]},
                                    "backstageAttachment": {
                                      "pollRenderer": {
                                        "choices": [
                                          {"text": {"runs": [{"text": "Quantum Foundations"}]}},
                                          {"text": {"runs": [{"text": "Emergence"}]}}
                                        ]
                                      }
                                    }
                                  }
                                },
                                {
                                  "gridChannelRenderer": {
                                    "channelId": "UCfeat777",
                                    "title": {"simpleText": "Closer To Truth"}
                                  }
                                }
                              ]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """
        .trimIndent()

    val feed = client.parseBrowseFeedJson(json.parseToJsonElement(payload).jsonObject)
    assertEquals(1, feed.communityPosts.size)
    assertEquals("Reading list for Episode 300!", feed.communityPosts.first().contentText)
    assertEquals(
      listOf("Quantum Foundations", "Emergence"),
      feed.communityPosts.first().pollChoices,
    )
    assertEquals(1, feed.channels.size)
    assertEquals("ytch:UCfeat777", feed.channels.first().slug)
  }

  @Test
  fun heatmapPreviewStart_picksPeakInsideCoreIntervalAndSkipsIntro() {
    val duration = 1_000_000L
    val markers =
      listOf(
        EpisodeHeatmapPoint(
          startMs = 20_000L,
          durationMs = 10_000L,
          intensity = 0.99f,
        ), // intro <12% (ignored)
        EpisodeHeatmapPoint(
          startMs = 450_000L,
          durationMs = 10_000L,
          intensity = 0.86f,
        ), // core peak
        EpisodeHeatmapPoint(
          startMs = 950_000L,
          durationMs = 10_000L,
          intensity = 0.95f,
        ), // outro >85% (ignored)
      )
    val start = RecommendationScoringBrain.pickHeatmapPeakPreviewStartMs(markers, duration)
    assertEquals(446_000L, start)
  }

  @Test
  fun innerTubeClient_parsesSearchPlaylistLockupViewModelAndChannels() {
    val payload =
      """
            {
              "contents": {
                "twoColumnSearchResultsRenderer": {
                  "primaryContents": {
                    "sectionListRenderer": {
                      "contents": [{
                        "itemSectionRenderer": {
                          "contents": [
                            {
                              "channelRenderer": {
                                "channelId": "UCkhabar99",
                                "title": {"simpleText": "Khabargaon"},
                                "navigationEndpoint": {"browseEndpoint": {"canonicalBaseUrl": "/@Khabargaon"}}
                              }
                            },
                            {
                              "lockupViewModel": {
                                "contentId": "PLalifLaila123",
                                "contentType": "LOCKUP_CONTENT_TYPE_PLAYLIST",
                                "contentImage": {
                                  "collectionThumbnailViewModel": {
                                    "primaryThumbnail": {
                                      "thumbnailViewModel": {
                                        "image": {"sources": [{"url": "https://i.ytimg.com/vi/abc/hqdefault.jpg"}]},
                                        "overlays": [{"thumbnailOverlayBadgeViewModel": {"thumbnailBadges": [{"thumbnailBadgeViewModel": {"text": "42 episodes"}}]}}]
                                      }
                                    }
                                  }
                                },
                                "metadata": {
                                  "lockupMetadataViewModel": {
                                    "title": {"content": "Alif Laila by Khabargaon"},
                                    "metadata": {
                                      "contentMetadataViewModel": {
                                        "metadataRows": [{
                                          "metadataParts": [{"text": {"content": "Khabargaon", "commandRuns": [{"onTap": {"innertubeCommand": {"browseEndpoint": {"browseId": "UCkhabar99"}}}}]}}]
                                        }]
                                      }
                                    }
                                  }
                                }
                              }
                            }
                          ]
                        }
                      }]
                    }
                  }
                }
              }
            }
        """
        .trimIndent()

    val res = client.parseSearchOrBrowseRoot(json.parseToJsonElement(payload).jsonObject)
    assertEquals(1, res.channels.size)
    assertEquals("ytch:@Khabargaon", res.channels.first().slug)
    assertEquals(1, res.playlists.size)
    val pl = res.playlists.first()
    assertEquals("ytp:PLalifLaila123", pl.slug)
    assertEquals("Alif Laila by Khabargaon", pl.title)
    assertEquals(42, pl.episodeCount)
    assertEquals("Khabargaon", pl.channelName)
  }

  @Test
  fun innerTubeClient_parsesModernChannelPageHeaderTabsAndPlaylistBrowse() {
    val chPayload =
      """
            {
              "header": {
                "pageHeaderRenderer": {
                  "content": {
                    "pageHeaderViewModel": {
                      "title": {"dynamicTextViewModel": {"text": {"content": "Dwarkesh Patel"}}},
                      "description": {"descriptionPreviewViewModel": {"description": {"content": "Long-form deep interviews"}}},
                      "image": {"decoratedAvatarViewModel": {"avatar": {"avatarViewModel": {"image": {"sources": [{"url": "https://yt3.ggpht.com/dwarkesh.jpg"}]}}}}}
                    }
                  }
                }
              },
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [
                    {"tabRenderer": {"title": "Videos", "endpoint": {"browseEndpoint": {"browseId": "UCdwarkesh", "params": "tab_v"}}}},
                    {"tabRenderer": {"title": "Podcasts", "endpoint": {"browseEndpoint": {"browseId": "UCdwarkesh", "params": "tab_p"}}}}
                  ]
                }
              }
            }
        """
        .trimIndent()
    val ch =
      client.parseChannelBrowseJson(
        json.parseToJsonElement(chPayload).jsonObject,
        fallbackUcId = "UCdwarkesh",
      )
    assertEquals("Dwarkesh Patel", ch.title)
    assertEquals("Long-form deep interviews", ch.description)
    assertEquals("https://yt3.ggpht.com/dwarkesh.jpg", ch.avatarUrl)
    assertEquals("tab_p", ch.tabParamsByLabel["podcasts"]?.second)

    val modernMetaPayload =
      """
            {
              "header": {
                "pageHeaderRenderer": {
                  "content": {
                    "pageHeaderViewModel": {
                      "title": {"dynamicTextViewModel": {"text": {"content": "Dostcast"}}},
                      "metadata": {
                        "contentMetadataViewModel": {
                          "metadataRows": [
                            {"metadataParts": [{"text": {"content": "@dostcast"}}]},
                            {"metadataParts": [{"text": {"content": "1.31M subscribers"}}, {"text": {"content": "540 videos"}}]}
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
                    {"tabRenderer": {"title": "Videos", "endpoint": {"browseEndpoint": {"browseId": "UCdost123", "params": "vid_p"}}}},
                    {"tabRenderer": {"title": "Podcasts", "endpoint": {"browseEndpoint": {"browseId": "UCdost123", "params": "pod_p"}}}}
                  ]
                }
              }
            }
        """
        .trimIndent()
    val dost =
      client.parseChannelBrowseJson(
        json.parseToJsonElement(modernMetaPayload).jsonObject,
        fallbackUcId = "UCdost123",
      )
    assertEquals("Dostcast", dost.title)
    assertEquals(1_310_000L, dost.subscriberCount)
    assertEquals(540, dost.totalVideoCount)
    assertEquals("vid_p", dost.tabParamsByLabel["videos"]?.second)

    val plPayload =
      """
            {
              "header": {
                "playlistHeaderRenderer": {
                  "title": {"runs": [{"text": "Interviews Archive"}]},
                  "numVideosText": {"runs": [{"text": "18 videos"}]},
                  "ownerText": {"runs": [{"text": "Dwarkesh Podcast", "navigationEndpoint": {"browseEndpoint": {"browseId": "UCdwarkesh"}}}]}
                }
              },
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "itemSectionRenderer": {
                              "contents": [{
                                "playlistVideoListRenderer": {
                                  "contents": [
                                    {
                                      "playlistVideoRenderer": {
                                        "videoId": "plEp001",
                                        "title": {"runs": [{"text": "Episode One Deep Talk"}]},
                                        "lengthText": {"simpleText": "54:20"}
                                      }
                                    },
                                    {
                                      "continuationItemRenderer": {
                                        "continuationEndpoint": {"continuationCommand": {"token": "pl_next_page_tok"}}
                                      }
                                    }
                                  ]
                                }
                              }]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """
        .trimIndent()
    val pl =
      client.parsePlaylistBrowseJson(
        json.parseToJsonElement(plPayload).jsonObject,
        playlistId = "PLarch123",
      )
    assertEquals("Interviews Archive", pl.title)
    assertEquals(18, pl.totalCount)
    assertEquals(1, pl.episodes.size)
    assertEquals("ytv:plEp001", pl.episodes.first().slug)
    assertEquals("pl_next_page_tok", pl.continuationToken)
  }

  @Test
  fun parsePlayerJson_gatesPlayabilityAndPrefersAacLcAndH264OverHeAacAndAv1() {
    val unplayable =
      """
            {
              "playabilityStatus": {"status": "LOGIN_REQUIRED"},
              "streamingData": {
                "adaptiveFormats": [
                  {"itag": 140, "url": "https://cdn.example.com/a.m4a", "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"", "bitrate": 128000}
                ]
              }
            }
        """
        .trimIndent()
    assertEquals(
      null,
      client.parsePlayerJson(json.parseToJsonElement(unplayable).jsonObject, "vidX", "ANDROID_VR"),
    )

    val playable =
      """
            {
              "playabilityStatus": {"status": "OK"},
              "videoDetails": {"videoId": "vidY", "title": "Deep Lecture", "author": "Speaker", "channelId": "UCspk", "lengthSeconds": "3600"},
              "storyboards": {"playerStoryboardSpecRenderer": {"spec": "https://i.ytimg.com/sb/vidY/storyboard3_L${'$'}L/${'$'}N.jpg|160#90#50#5#5#5000#M${'$'}M#rs${'$'}SIG"}},
              "streamingData": {
                "adaptiveFormats": [
                  {"itag": 139, "url": "https://cdn.example.com/48k.m4a", "mimeType": "audio/mp4; codecs=\"mp4a.40.5\"", "bitrate": 48000, "initRange": {"start": "0", "end": "700"}, "indexRange": {"start": "701", "end": "2000"}},
                  {"itag": 140, "url": "https://cdn.example.com/128k.m4a", "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"", "bitrate": 128000, "initRange": {"start": "0", "end": "700"}, "indexRange": {"start": "701", "end": "2000"}},
                  {"itag": 401, "url": "https://cdn.example.com/2160av1.mp4", "mimeType": "video/mp4; codecs=\"av01.0.12M.08\"", "height": 2160, "width": 3840, "fps": 30, "bitrate": 8000000, "initRange": {"start": "0", "end": "700"}, "indexRange": {"start": "701", "end": "2000"}},
                  {"itag": 399, "url": "https://cdn.example.com/1080av1.mp4", "mimeType": "video/mp4; codecs=\"av01.0.08M.08\"", "height": 1080, "width": 1920, "fps": 30, "bitrate": 2400000, "initRange": {"start": "0", "end": "700"}, "indexRange": {"start": "701", "end": "2000"}},
                  {"itag": 137, "url": "https://cdn.example.com/1080avc.mp4", "mimeType": "video/mp4; codecs=\"avc1.640028\"", "height": 1080, "width": 1920, "fps": 30, "bitrate": 2200000, "initRange": {"start": "0", "end": "700"}, "indexRange": {"start": "701", "end": "2000"}},
                  {"itag": 136, "url": "https://cdn.example.com/no_idx.mp4", "mimeType": "video/mp4; codecs=\"avc1.4d401f\"", "height": 720, "width": 1280, "fps": 30, "bitrate": 1200000}
                ]
              }
            }
        """
        .trimIndent()
    val parsed = client.parsePlayerJson(json.parseToJsonElement(playable).jsonObject, "vidY", "IOS")
    assertNotNull(parsed)
    assertEquals(1, parsed!!.audioTracks.size)
    assertEquals("https://cdn.example.com/128k.m4a", parsed.audioTracks.first().streamUrl)
    assertEquals(1, parsed.videoTracks.size)
    assertEquals(137, parsed.videoTracks.first().itag)
    assertTrue(parsed.videoTracks.first().codecs.startsWith("avc1"))
  }

  @Test
  fun parseChannelBrowseJson_extractsChannelLockupDatesAndDurationsWhenOwnerOmitted() {
    val channelGridPayload =
      """
            {
              "header": {
                "pageHeaderRenderer": {
                  "content": {
                    "pageHeaderViewModel": {
                      "title": {"dynamicTextViewModel": {"text": {"content": "Indian Express Hindi"}}}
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
                        "content": {
                          "richGridRenderer": {
                            "contents": [
                              {
                                "richItemRenderer": {
                                  "content": {
                                    "lockupViewModel": {
                                      "contentId": "chVid12345",
                                      "contentImage": {
                                        "thumbnailViewModel": {
                                          "image": {"sources": [{"url": "https://i.ytimg.com/vi/chVid12345/hqdefault.jpg"}]},
                                          "overlays": [
                                            {
                                              "thumbnailOverlayBadgeViewModel": {
                                                "thumbnailBadges": [
                                                  {"thumbnailBadgeViewModel": {"text": "34:18"}}
                                                ]
                                              }
                                            }
                                          ]
                                        }
                                      },
                                      "metadata": {
                                        "lockupMetadataViewModel": {
                                          "title": {"content": "Explained Episode On Modern Policy"},
                                          "metadata": {
                                            "contentMetadataViewModel": {
                                              "metadataRows": [
                                                {
                                                  "metadataParts": [
                                                    {"text": {"content": "45K views"}},
                                                    {"text": {"content": "2 days ago"}}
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
        """
        .trimIndent()

    val result =
      client.parseChannelBrowseJson(
        json.parseToJsonElement(channelGridPayload).jsonObject,
        "UCieHindi123",
      )
    assertEquals(1, result.feed.episodes.size)
    val ep = result.feed.episodes.first()
    assertEquals("2 days ago", ep.publishedDate)
    assertEquals("34:18", ep.durationText)
    assertEquals(2_058_000L, ep.durationMs)
  }

  @Test
  fun parsePlayerJson_fallsBackToDrcAudioOnlyWhenNonDrcAbsent() {
    val drcOnlyPayload =
      """
            {
              "playabilityStatus": {"status": "OK"},
              "videoDetails": {"videoId": "VNFyjjrvNXM", "title": "Osho Talk", "lengthSeconds": "7026"},
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "itag": 251,
                    "url": "https://cdn.example/drc_opus.webm",
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 140000,
                    "isDrc": true
                  }
                ]
              }
            }
        """
        .trimIndent()
    val res =
      client.parsePlayerJson(
        json.parseToJsonElement(drcOnlyPayload).jsonObject,
        "VNFyjjrvNXM",
        "ANDROID_VR",
      )
    assertNotNull(res)
    assertEquals(1, res!!.audioTracks.size)
    assertEquals("https://cdn.example/drc_opus.webm", res.audioTracks.first().streamUrl)

    val bothPayload =
      """
            {
              "playabilityStatus": {"status": "OK"},
              "videoDetails": {"videoId": "VNFyjjrvNXM", "title": "Osho Talk", "lengthSeconds": "7026"},
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "itag": 251,
                    "url": "https://cdn.example/normal_opus.webm",
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 128000,
                    "isDrc": false
                  },
                  {
                    "itag": 251,
                    "url": "https://cdn.example/drc_opus.webm",
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 160000,
                    "isDrc": true
                  }
                ]
              }
            }
        """
        .trimIndent()
    val resBoth =
      client.parsePlayerJson(
        json.parseToJsonElement(bothPayload).jsonObject,
        "VNFyjjrvNXM",
        "ANDROID_VR",
      )
    assertNotNull(resBoth)
    assertEquals("https://cdn.example/normal_opus.webm", resBoth!!.audioTracks.first().streamUrl)
  }

  @Test
  fun parsePlayerJson_fallsBackToProgressiveMuxedFormatsAndCapturesPlayabilityReason() {
    val muxedOnlyPayload =
      """
            {
              "playabilityStatus": {"status": "OK"},
              "videoDetails": {"videoId": "VNFyjjrvNXM", "title": "Osho Talk", "lengthSeconds": "7026"},
              "streamingData": {
                "formats": [
                  {
                    "itag": 18,
                    "url": "https://cdn.example/muxed_18.mp4",
                    "mimeType": "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"",
                    "bitrate": 450000
                  }
                ],
                "adaptiveFormats": [
                  {
                    "itag": 137,
                    "url": "https://cdn.example/vid_1080.mp4",
                    "mimeType": "video/mp4; codecs=\"avc1.640028\"",
                    "bitrate": 2500000,
                    "width": 1920,
                    "height": 1080,
                    "initRange": {"start": "0", "end": "700"},
                    "indexRange": {"start": "701", "end": "1500"}
                  }
                ]
              }
            }
        """
        .trimIndent()
    val muxRes =
      client.parsePlayerJson(
        json.parseToJsonElement(muxedOnlyPayload).jsonObject,
        "VNFyjjrvNXM",
        "WEB",
      )
    assertNotNull(muxRes)
    assertEquals(1, muxRes!!.audioTracks.size)
    assertEquals("https://cdn.example/muxed_18.mp4", muxRes.audioTracks.first().streamUrl)
    assertEquals(-1, muxRes.audioTracks.first().initStart)
    assertEquals(1, muxRes.videoTracks.size)

    val blockedPayload =
      """
            {
              "playabilityStatus": {
                "status": "LOGIN_REQUIRED",
                "reason": "Sign in to confirm you're not a bot"
              }
            }
        """
        .trimIndent()
    val blockedJson = json.parseToJsonElement(blockedPayload).jsonObject
    val (status, reason) = client.extractPlayabilityStatusAndReason(blockedJson)
    assertEquals("LOGIN_REQUIRED", status)
    assertEquals("Sign in to confirm you're not a bot", reason)
    assertEquals(null, client.parsePlayerJson(blockedJson, "VNFyjjrvNXM", "IOS"))
  }

  @Test
  fun innerTubeSearchParams_encodesYouTubeFilterAndSortProtoTokensCorrectly() {
    assertEquals(null, InnerTubeSearchParams.encode(YouTubeSearchOptions()))
    assertEquals(
      "EgIQAQ==",
      InnerTubeSearchParams.encode(YouTubeSearchOptions(type = YouTubeSearchType.VIDEO)),
    )
    assertEquals(
      "EgIQAg==",
      InnerTubeSearchParams.encode(YouTubeSearchOptions(type = YouTubeSearchType.CHANNEL)),
    )
    assertEquals(
      "EgIQAw==",
      InnerTubeSearchParams.encode(YouTubeSearchOptions(type = YouTubeSearchType.PLAYLIST)),
    )
    assertEquals(
      "EgIYAg==",
      InnerTubeSearchParams.encode(YouTubeSearchOptions(duration = YouTubeSearchDuration.OVER_20_MIN)),
    )
    // Combined sort=VIEW_COUNT (3), uploadDate=THIS_MONTH (4), type=VIDEO (1), duration=4..20m (3)
    val combo =
      InnerTubeSearchParams.encode(
        YouTubeSearchOptions(
          sort = YouTubeSearchSort.VIEW_COUNT,
          uploadDate = YouTubeSearchUploadDate.THIS_MONTH,
          type = YouTubeSearchType.VIDEO,
          duration = YouTubeSearchDuration.BETWEEN_4_AND_20_MIN,
        )
      )
    assertNotNull(combo)
    assertEquals("CAMSBggEEAEYAw==", combo)
  }

  @Test
  fun parseSearchOrBrowseRoot_preservesNativeMixedOrderMetadataShortClipsAndSpellCheck() {
    val payload =
      """
            {
              "contents": {
                "twoColumnSearchResultsRenderer": {
                  "primaryContents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "itemSectionRenderer": {
                            "contents": [
                              {
                                "showingResultsForRenderer": {
                                  "correctedQuery": {"runs": [{"text": "sandeep maheshwari"}]},
                                  "originalQuery": {"runs": [{"text": "sandep maheswari"}]}
                                }
                              },
                              {
                                "videoRenderer": {
                                  "videoId": "shortVid45s",
                                  "title": {"runs": [{"text": "Quick 45s Clip"}]},
                                  "lengthText": {"simpleText": "0:45"},
                                  "shortViewCountText": {"simpleText": "1.4M views"},
                                  "publishedTimeText": {"simpleText": "2 weeks ago"},
                                  "longBylineText": {"runs": [{"text": "Creator Clip", "navigationEndpoint": {"browseEndpoint": {"browseId": "UCclip01"}}}]},
                                  "channelThumbnailSupportedRenderers": {
                                    "channelThumbnailWithLinkRenderer": {
                                      "thumbnail": {"thumbnails": [{"url": "https://yt3.ggpht.com/avatar1.jpg"}]}
                                    }
                                  }
                                }
                              },
                              {
                                "channelRenderer": {
                                  "channelId": "UCsandeep02",
                                  "title": {"simpleText": "Sandeep Maheshwari"},
                                  "subscriberCountText": {"simpleText": "28.5M subscribers"},
                                  "navigationEndpoint": {"browseEndpoint": {"canonicalBaseUrl": "/@SandeepSeminars"}}
                                }
                              },
                              {
                                "playlistRenderer": {
                                  "playlistId": "PLtalk99",
                                  "title": {"simpleText": "Mindfulness Series"},
                                  "videoCountText": {"runs": [{"text": "14 videos"}]},
                                  "longBylineText": {"runs": [{"text": "Sandeep Maheshwari"}]}
                                }
                              },
                              {
                                "continuationItemRenderer": {
                                  "continuationEndpoint": {"continuationCommand": {"token": "search_page_2_tok"}}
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
        """
        .trimIndent()

    val root = json.parseToJsonElement(payload).jsonObject
    val fullRes = client.parseSearchOrBrowseRoot(root, allowShortVideos = true)
    assertEquals(3, fullRes.orderedSearchItems.size)
    assertTrue(fullRes.orderedSearchItems[0] is InnerTubeSearchItem.Video)
    assertTrue(fullRes.orderedSearchItems[1] is InnerTubeSearchItem.Channel)
    assertTrue(fullRes.orderedSearchItems[2] is InnerTubeSearchItem.Playlist)

    val vid = (fullRes.orderedSearchItems[0] as InnerTubeSearchItem.Video).episode
    assertEquals("ytv:shortVid45s", vid.slug)
    assertEquals(1_400_000L, vid.viewCount)
    assertEquals("https://yt3.ggpht.com/avatar1.jpg", vid.channelAvatarUrl)
    assertEquals("2 weeks ago", vid.publishedDate)

    val ch = (fullRes.orderedSearchItems[1] as InnerTubeSearchItem.Channel).series
    assertEquals("28.5M subscribers", ch.recommendationReason)

    assertNotNull(fullRes.spellCorrection)
    assertEquals("sandeep maheshwari", fullRes.spellCorrection!!.correctedQuery)
    assertEquals("sandep maheswari", fullRes.spellCorrection!!.originalQuery)
    assertEquals("search_page_2_tok", fullRes.continuationToken)

    // Curated spoken feeds still filter out <=60s Shorts
    val spokenRes = client.parseSearchOrBrowseRoot(root, allowShortVideos = false)
    assertEquals(0, spokenRes.episodes.size)
  }

  @Test
  fun parsePlaylistBrowseJson_extractsModernPageHeaderViewModelTitleCreatorTotalAndItems() {
    val payload =
      """
            {
              "header": {
                "pageHeaderRenderer": {
                  "pageTitle": "Rajdoot | राजदूत",
                  "content": {
                    "pageHeaderViewModel": {
                      "title": {"dynamicTextViewModel": {"text": {"content": "Rajdoot | राजदूत"}}},
                      "heroImage": {
                        "contentPreviewImageViewModel": {
                          "image": {"sources": [{"url": "https://i.ytimg.com/vi/hero1/hqdefault.jpg"}]}
                        }
                      },
                      "metadata": {
                        "contentMetadataViewModel": {
                          "metadataRows": [
                            {
                              "metadataParts": [
                                {
                                  "avatarStack": {
                                    "avatarStackViewModel": {
                                      "text": {"content": "by Khabargaon"},
                                      "rendererContext": {
                                        "commandContext": {
                                          "onTap": {"innertubeCommand": {"browseEndpoint": {"browseId": "UCkhabar1"}}}
                                        }
                                      }
                                    }
                                  }
                                }
                              ]
                            },
                            {
                              "metadataParts": [
                                {"text": {"content": "Playlist"}},
                                {"text": {"content": "552 videos"}}
                              ]
                            }
                          ]
                        }
                      }
                    }
                  }
                }
              },
              "metadata": {
                "playlistMetadataRenderer": {
                  "title": "Rajdoot | राजदूत",
                  "description": "Daily World News"
                }
              },
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "itemSectionRenderer": {
                              "contents": [{
                                "playlistVideoListRenderer": {
                                  "contents": [
                                    {
                                      "playlistVideoRenderer": {
                                        "videoId": "vid552_1",
                                        "title": {"runs": [{"text": "China UN Ep"}]},
                                        "lengthText": {"simpleText": "21:10"}
                                      }
                                    },
                                    {
                                      "continuationItemRenderer": {
                                        "continuationEndpoint": {"continuationCommand": {"token": "pl_page2_tok"}}
                                      }
                                    }
                                  ]
                                }
                              }]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """
        .trimIndent()

    val res =
      client.parsePlaylistBrowseJson(
        json.parseToJsonElement(payload).jsonObject,
        playlistId = "PLBbFm31sQqQdB7B6bWIl1-FEI5KSM2b7G",
      )
    assertEquals("Rajdoot | राजदूत", res.title)
    assertEquals("Khabargaon", res.ownerName)
    assertEquals("UCkhabar1", res.ownerHandle)
    assertEquals(552, res.totalCount)
    assertEquals("https://i.ytimg.com/vi/hero1/hqdefault.jpg", res.imageUrl)
    assertEquals("pl_page2_tok", res.continuationToken)
    assertEquals(1, res.episodes.size)
  }

  @Test
  fun innerTubeClient_parseWatchNextJson_extractsRelatedLockupHandleAndFiltersShorts() {
    val payload =
      """
            {
              "contents": {
                "twoColumnWatchNextResults": {
                  "secondaryResults": {
                    "secondaryResults": {
                      "results": [
                        {
                          "lockupViewModel": {
                            "contentId": "relVideo1234",
                            "contentImage": {
                              "thumbnailViewModel": {
                                "image": {"sources": [{"url": "https://i.ytimg.com/vi/relVideo1234/hqdefault.jpg"}]},
                                "overlays": [{"thumbnailOverlayBadgeViewModel": {"thumbnailBadges": [{"thumbnailBadgeViewModel": {"text": "48:20"}}]}}]
                              }
                            },
                            "metadata": {
                              "lockupMetadataViewModel": {
                                "title": {"content": "Ancient Vedanta and Modern Physics Conversation"},
                                "metadata": {
                                  "contentMetadataViewModel": {
                                    "metadataRows": [{
                                      "metadataParts": [{
                                        "text": {
                                          "content": "Khabargaon",
                                          "commandRuns": [{"onTap": {"innertubeCommand": {"commandMetadata": {"webCommandMetadata": {"url": "/@Khabargaon"}}}}}]
                                        }
                                      }]
                                    }]
                                  }
                                }
                              }
                            }
                          }
                        },
                        {
                          "compactVideoRenderer": {
                            "videoId": "shortClip999",
                            "title": {"simpleText": "Tiny Clip"},
                            "lengthText": {"simpleText": "0:35"},
                            "longBylineText": {"runs": [{"text": "Random Clips"}]}
                          }
                        }
                      ]
                    }
                  }
                }
              }
            }
        """
        .trimIndent()

    val nextRes =
      client.parseWatchNextJson(json.parseToJsonElement(payload).jsonObject, seedVideoId = "seed001")
    assertEquals(1, nextRes.items.size)
    val rel = nextRes.items.first()
    assertEquals("ytv:relVideo1234", rel.slug)
    assertEquals("ytch:@Khabargaon", rel.seriesSlug)
    assertEquals("@Khabargaon", rel.creatorHandle)
    assertEquals(48 * 60_000L + 20_000L, rel.durationMs)
    assertEquals("https://i.ytimg.com/vi/relVideo1234/hqdefault.jpg", rel.imageUrl)
  }
}
