package com.music.innertube.pages

import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.MusicCardShelfRenderer
import com.music.innertube.models.MusicResponsiveListItemRenderer
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.Run
import com.music.innertube.models.SongItem
import com.music.innertube.models.clean
import com.music.innertube.models.splitBySeparator
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchParserSanitizerTest {

  @OptIn(ExperimentalSerializationApi::class)
  private val json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
  }

  @Test
  fun musicCardShelfPlaylistNeverDuplicatesPlaylistOrCommas() {
    val raw =
      """
      {
        "title": { "runs": [ { "text": "Old school French vibes" } ] },
        "subtitle": {
          "runs": [
            { "text": "Playlist" },
            { "text": " • " },
            { "text": "YouTube Music" }
          ]
        },
        "thumbnail": {
          "musicThumbnailRenderer": {
            "thumbnail": {
              "thumbnails": [ { "url": "https://i.ytimg.com/vi/abc/hqdefault.jpg", "width": 480, "height": 360 } ]
            }
          }
        },
        "buttons": [],
        "onTap": {
          "browseEndpoint": {
            "browseId": "VLPL12345",
            "browseEndpointContextSupportedConfigs": {
              "browseEndpointContextMusicConfig": {
                "pageType": "MUSIC_PAGE_TYPE_PLAYLIST"
              }
            }
          }
        }
      }
      """.trimIndent()

    val renderer = json.decodeFromString(MusicCardShelfRenderer.serializer(), raw)
    val item = SearchSummaryPage.fromMusicCardShelfRenderer(renderer) as PlaylistItem
    assertEquals("PL12345", item.id)
    assertEquals("YouTube Music", item.author?.name)
    assertFalse(item.author?.name.orEmpty().contains("Playlist"))
    assertFalse(item.author?.name.orEmpty().contains(","))
  }

  @Test
  fun searchPagePlaylistDropsLeadingPlaylistTypeAndExtractsCount() {
    val raw =
      """
      {
        "flexColumns": [
          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Chill Mix" } ] } } },
          {
            "musicResponsiveListItemFlexColumnRenderer": {
              "text": {
                "runs": [
                  { "text": "Playlist" },
                  { "text": " • " },
                  { "text": "YouTube Music" },
                  { "text": " • " },
                  { "text": "50 songs" }
                ]
              }
            }
          }
        ],
        "thumbnail": {
          "musicThumbnailRenderer": {
            "thumbnail": {
              "thumbnails": [ { "url": "https://i.ytimg.com/vi/xyz/hqdefault.jpg", "width": 480, "height": 360 } ]
            }
          }
        },
        "navigationEndpoint": {
          "browseEndpoint": {
            "browseId": "VLPLmix",
            "browseEndpointContextSupportedConfigs": {
              "browseEndpointContextMusicConfig": {
                "pageType": "MUSIC_PAGE_TYPE_PLAYLIST"
              }
            }
          }
        }
      }
      """.trimIndent()

    val renderer = json.decodeFromString(MusicResponsiveListItemRenderer.serializer(), raw)
    val item = SearchPage.toYTItem(renderer) as PlaylistItem
    assertEquals("YouTube Music", item.author?.name)
    assertEquals("50 songs", item.songCountText)
  }

  @Test
  fun runsCleanDropsLeadingSongEvenWhenArtistHasAmpersandOrComma() {
    val runs =
      listOf(
        Run("Song", null),
        Run(" • ", null),
        Run("Drake & 21 Savage", null),
        Run(" • ", null),
        Run("3:20", null),
      )
    val cleaned = runs.splitBySeparator().clean()
    assertEquals("Drake & 21 Savage", cleaned.first().joinToString("") { it.text })
  }

  @Test
  fun artistWithoutShuffleOrRadioIsNotDropped() {
    val raw =
      """
      {
        "flexColumns": [
          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Karan Aujla - Topic" } ] } } },
          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Artist" } ] } } }
        ],
        "thumbnail": {
          "musicThumbnailRenderer": {
            "thumbnail": {
              "thumbnails": [ { "url": "https://i.ytimg.com/vi/a/hqdefault.jpg", "width": 480, "height": 360 } ]
            }
          }
        },
        "navigationEndpoint": {
          "browseEndpoint": {
            "browseId": "UCartist123",
            "browseEndpointContextSupportedConfigs": {
              "browseEndpointContextMusicConfig": {
                "pageType": "MUSIC_PAGE_TYPE_ARTIST"
              }
            }
          }
        }
      }
      """.trimIndent()

    val renderer = json.decodeFromString(MusicResponsiveListItemRenderer.serializer(), raw)
    val artist = SearchSummaryPage.fromMusicResponsiveListItemRenderer(renderer) as ArtistItem
    assertNotNull(artist)
    assertEquals("Karan Aujla", artist.title)
  }

  @Test
  fun unknownRowWithoutVideoIdIsNotMisclassifiedAsSong() {
    val raw =
      """
      {
        "flexColumns": [
          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Promo Banner" } ] } } }
        ]
      }
      """.trimIndent()
    val renderer = json.decodeFromString(MusicResponsiveListItemRenderer.serializer(), raw)
    assertFalse(renderer.isSong)
  }

  @Test
  fun apiTextHelpersStripTopicAndExtractYearAndDuration() {
    assertEquals("Karan Aujla", ApiText.stripTopicSuffix("Karan Aujla - Topic"))
    assertEquals(2024, ApiText.extractYear(listOf("Single", "Prem Dhillon", "2024")))
    assertEquals("3:45", ApiText.extractDuration(listOf("Song", "Artist", "3:45", "10M plays")))
  }

  @Test
  fun blendTopResultsPreventsMoodPlaylistsFromBuryingSuggestedTracks() {
    val oldSkool = SongItem("s1", "Old Skool", listOf(Artist("Prem Dhillon", null)), thumbnail = "")
    val inDaClub = SongItem("s2", "In Da Club", listOf(Artist("50 Cent", null)), thumbnail = "")
    val gangstas = SongItem("s3", "Gangsta's Paradise", listOf(Artist("Coolio", null)), thumbnail = "")
    val p1 = PlaylistItem("p1", "Old school French vibes", Artist("YouTube Music", null), null, null, null, null, null)
    val p2 = PlaylistItem("p2", "Timeless Gospel Hits", Artist("YouTube Music", null), null, null, null, null, null)
    val p3 = PlaylistItem("p3", "Classic Salsa Hits", Artist("YouTube Music", null), null, null, null, null, null)
    val p4 = PlaylistItem("p4", "Amapiano Hits 2024", Artist("YouTube Music", null), null, null, null, null, null)
    val summary = SearchSummaryPage(emptyList(), listOf(p1, p2, p3, p4, oldSkool))

    val blended =
      SearchRanking.blendTopResults(
        query = "old school",
        suggestedItems = listOf(oldSkool, inDaClub, gangstas),
        summary = summary,
        maxPlaylistsInAll = 3,
      )

    assertEquals(listOf("s1", "s2", "s3"), blended.take(3).map { it.id })
    assertTrue(blended.count { it is PlaylistItem } <= 3)
  }

  @Test
  fun albumWithoutTypePrefixStillExtractsArtistAndYear() {
    val raw =
      """
      {
        "flexColumns": [
          { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [ { "text": "Four You" } ] } } },
          {
            "musicResponsiveListItemFlexColumnRenderer": {
              "text": {
                "runs": [
                  { "text": "Karan Aujla" },
                  { "text": " • " },
                  { "text": "2023" }
                ]
              }
            }
          }
        ],
        "thumbnail": {
          "musicThumbnailRenderer": {
            "thumbnail": {
              "thumbnails": [ { "url": "https://i.ytimg.com/vi/al/hqdefault.jpg", "width": 480, "height": 360 } ]
            }
          }
        },
        "overlay": {
          "musicItemThumbnailOverlayRenderer": {
            "content": {
              "musicPlayButtonRenderer": {
                "playNavigationEndpoint": {
                  "watchPlaylistEndpoint": { "playlistId": "OLAK5uy" }
                }
              }
            }
          }
        },
        "navigationEndpoint": {
          "browseEndpoint": {
            "browseId": "MPREb_123",
            "browseEndpointContextSupportedConfigs": {
              "browseEndpointContextMusicConfig": {
                "pageType": "MUSIC_PAGE_TYPE_ALBUM"
              }
            }
          }
        }
      }
      """.trimIndent()
    val renderer = json.decodeFromString(MusicResponsiveListItemRenderer.serializer(), raw)
    val album = SearchPage.toYTItem(renderer) as AlbumItem
    assertEquals("Karan Aujla", album.artists?.firstOrNull()?.name)
    assertEquals(2023, album.year)
  }
}
