package echo.music.iad1tya.polish

import com.music.echo.spotify.SpotifyHomeSectionsCache
import echo.music.iad1tya.podcast.SpokenContentPurityGate
import echo.music.iad1tya.spotify.Spotify
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection
import echo.music.iad1tya.spotify.models.SpotifySimpleArtist
import echo.music.iad1tya.ui.screens.home.HomeFeedComposer
import echo.music.iad1tya.utils.HtmlEntityDecoder
import echo.music.iad1tya.utils.ListenerFormatUtils
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyHomeAndPolishTest {

  @Test
  fun htmlEntityDecoder_decodesDecimalHexNamedAndCleanCommaSpacing() {
    val raw = """<p>Who belong to the &#34;Qawwal&#34; &amp; &#x27;Sufi&#x27; &nbsp;lineage &mdash; 100%.</p>"""
    assertEquals(
      """Who belong to the "Qawwal" & 'Sufi' lineage — 100%.""",
      HtmlEntityDecoder.decode(raw),
    )
    val links = """<a href=spotify:playlist:1>Navaan Sandhu</a>, <a href=spotify:playlist:2>Jxggi</a>, and more"""
    assertEquals("Navaan Sandhu, Jxggi, and more", HtmlEntityDecoder.decode(links))
    assertEquals("&quot;", HtmlEntityDecoder.decode("&amp;quot;"))
  }

  @Test
  fun listenerFormatUtils_formatsIndianGroupingAndPreservesCompact() {
    assertEquals("15,85,158", ListenerFormatUtils.formatIndianNumber(1_585_158L))
    assertEquals("1,00,00,000", ListenerFormatUtils.formatIndianNumber(10_000_000L))
    assertEquals("999", ListenerFormatUtils.formatIndianNumber(999L))
    assertEquals("15,85,158 monthly listeners", ListenerFormatUtils.formatMonthlyListeners("1585158"))
    assertEquals("3,41,000 subscribers", ListenerFormatUtils.formatSubscribers("341000"))
    assertEquals("70.3M monthly listeners", ListenerFormatUtils.formatMonthlyListeners("70.3m"))
    assertEquals("1.2K subscribers", ListenerFormatUtils.formatSubscribers("1.2k subscribers"))
  }

  @Test
  fun filterMusicSections_zeroDropForSingleItemsAndDistinctMadeFor() {
    fun pl(id: String, name: String) =
      SpotifyHomeFeedItem.Playlist(
        uri = "spotify:playlist:$id",
        id = id,
        name = name,
        description = null,
        format = null,
        totalCount = 50,
        imageUrl = null,
        extractedColorHex = null,
        ownerName = "Spotify",
        madeForUsername = null,
      )

    val sections =
      listOf(
        SpotifyHomeFeedSection("s0", "", "HomeShortsSectionData", 8, listOf(pl("0", "Short"))),
        SpotifyHomeFeedSection("s1", "Recently played", "HomeRecentlyPlayedSectionData", 1, listOf(pl("1", "Recent"))),
        SpotifyHomeFeedSection("s2", "More like Jagjit Singh", "HomeFeedBaselineSectionData", 1, listOf(pl("2", "Ghazals"))),
        SpotifyHomeFeedSection("s3", "Made For ShivansH!!!!!", "HomeGenericSectionData", 1, listOf(pl("3", "Daily Mix"))),
        SpotifyHomeFeedSection("s4", "Made for you", "HomeFeedBaselineSectionData", 1, listOf(pl("4", "This Is Jokhay"))),
        SpotifyHomeFeedSection("s5", "Showstoppers of 2026", "HomeGenericSectionData", 2, listOf(pl("5", "Hit 1"), pl("6", "Hit 2"))),
        SpotifyHomeFeedSection("s6", "Brand New Future Shelf", "HomeFutureSectionData", 1, listOf(pl("7", "Future Card"))),
        SpotifyHomeFeedSection("s7", "Top podcasts", "HomeGenericSectionData", 2, listOf(pl("8", "Pod 1"), pl("9", "Pod 2"))),
        SpotifyHomeFeedSection("s8", "Episodes for you", "HomeGenericSectionData", 2, listOf(pl("10", "Ep 1"), pl("11", "Ep 2"))),
      )

    val filtered = SpotifyHomeSectionsCache.filterMusicSections(sections)
    val titles = filtered.map { it.title }
    assertTrue("Should keep 1-item Recently played", "Recently played" in titles)
    assertTrue("Should keep 1-item More like Jagjit Singh", "More like Jagjit Singh" in titles)
    assertTrue("Should keep Made For ShivansH!!!!! separately", "Made For ShivansH!!!!!" in titles)
    assertTrue("Should keep Made for you separately", "Made for you" in titles)
    assertTrue("Should keep music title containing 'show'", "Showstoppers of 2026" in titles)
    assertTrue("Should keep unknown future 1-item section", "Brand New Future Shelf" in titles)
    assertFalse("Should drop genuine podcast section", "Top podcasts" in titles)
    assertFalse("Should drop genuine episodes section", "Episodes for you" in titles)
  }

  @Test
  fun parseGenericHomeItem_parsesFutureWrappersAndSkipsUpsells() {
    val futureJson: JsonObject =
      Json.parseToJsonElement(
        """
        {
          "uri": "spotify:playlist:abc123",
          "name": "Soundtrack &#34;Friday&#34;",
          "description": "Curated for tonight",
          "images": { "items": [ { "sources": [ { "url": "https://i.scdn.co/test.jpg" } ], "extractedColors": { "colorDark": { "hex": "#123456" } } } ] }
        }
        """.trimIndent(),
      ).jsonObject

    val parsed = Spotify.parseGenericHomeItem("FutureCardResponseWrapper", futureJson, futureJson)
    assertNotNull(parsed)
    assertEquals("Soundtrack \"Friday\"", parsed!!.name)
    assertEquals("Curated for tonight", parsed.subtitle)
    assertEquals("https://i.scdn.co/test.jpg", parsed.imageUrl)
    assertEquals("#123456", parsed.extractedColorHex)

    val upsellJson: JsonObject =
      Json.parseToJsonElement("""{ "uri": "spotify:upsell:premium", "name": "Get Premium" }""").jsonObject
    assertNull(Spotify.parseGenericHomeItem("PromoWrapper", upsellJson, upsellJson))
  }

  @Test
  fun purityGate_rejectsMusicLabelsAndTvMusicShows() {
    assertFalse(
      SpokenContentPurityGate.evaluateEpisode(
        title = "Darmiyaan | Full Video 4k",
        channelName = "T-Series",
        durationSec = 380,
      ).isClean,
    )
    assertFalse(
      SpokenContentPurityGate.evaluateEpisode(
        title = "Sanu Da ने गाया Rim Jhim Song | Indian Idol",
        channelName = "SET India",
        durationSec = 620,
      ).isClean,
    )
    assertTrue(
      SpokenContentPurityGate.evaluateEpisode(
        title = "A Free Man's Worship — Bertrand Russell Deep Dive",
        channelName = "SyllabuswithRohit",
        durationSec = 2400,
      ).isClean,
    )
  }

  @Test
  fun rotateSpotifySections_isDeterministicPerSeedAndPinsFollowingLast() {
    fun sec(
      title: String,
      sectionUri: String = "u:$title",
      typename: String = "HomeGenericSectionData",
      size: Int = 2,
    ) =
      SpotifyHomeFeedSection(
        sectionUri = sectionUri,
        title = title,
        typename = typename,
        totalCount = size,
        items = (1..size).map { i ->
          SpotifyHomeFeedItem.Track(
            "spotify:track:$title:$i",
            "$title-$i",
            "$title $i",
            listOf(SpotifySimpleArtist("a", "Art")),
          )
        },
      )

    val input =
      listOf(
        sec("Your top mixes"),
        sec("Recommended Stations"),
        sec("For fans of Amrinder Gill"),
        sec("Made for you", size = 1, typename = "HomeFeedBaselineSectionData"),
        sec("Based on your recent listening", size = 1, typename = "HomeFeedBaselineSectionData"),
        sec("New releases from Spotify"),
        sec(
          title = "Following on Spotify",
          sectionUri = "cadence:spotify:following_artists",
          typename = "SpotifyFollowingArtistsSection",
        ),
      )

    val a = HomeFeedComposer.rotateSpotifySections(input, seed = 42).map { it.title }
    val b = HomeFeedComposer.rotateSpotifySections(input, seed = 42).map { it.title }
    val c = HomeFeedComposer.rotateSpotifySections(input, seed = 99).map { it.title }

    assertEquals(a, b)
    assertEquals(input.size, a.toSet().size)
    assertEquals("Following on Spotify", a.last())
    assertEquals("Following on Spotify", c.last())
  }

  @Test
  fun baselineMadeForYouCards_stayDistinctAndInterleaveWithCarousels() {
    fun pl(id: String, name: String) =
      SpotifyHomeFeedItem.Playlist(
        uri = "spotify:playlist:$id",
        id = id,
        name = name,
        description = null,
        format = null,
        totalCount = 50,
        imageUrl = null,
        extractedColorHex = null,
        ownerName = "Spotify",
        madeForUsername = null,
      )

    val sections =
      listOf(
        SpotifyHomeFeedSection("b1", "Made for you", "HomeFeedBaselineSectionData", 1, listOf(pl("1", "Indie Mix"))),
        SpotifyHomeFeedSection("b2", "Made for you", "HomeFeedBaselineSectionData", 1, listOf(pl("2", "Indie Pop Mix"))),
        SpotifyHomeFeedSection("b3", "Made for you", "HomeFeedBaselineSectionData", 1, listOf(pl("3", "No Lies Radio"))),
        SpotifyHomeFeedSection("c1", "Your top mixes", "HomeGenericSectionData", 3, listOf(pl("4", "Mix 1"), pl("5", "Mix 2"))),
        SpotifyHomeFeedSection("c2", "Charts", "HomeGenericSectionData", 2, listOf(pl("6", "Top 50"), pl("7", "Viral 50"))),
        SpotifyHomeFeedSection("c3", "Fresh new music", "HomeGenericSectionData", 2, listOf(pl("8", "Fresh 1"), pl("9", "Fresh 2"))),
      )

    val filtered = SpotifyHomeSectionsCache.filterMusicSections(sections)
    assertEquals(3, filtered.count { it.title == "Made for you" && it.items.size == 1 })

    val rotated = HomeFeedComposer.rotateSpotifySections(filtered, seed = 7)
    var streak = 0
    var maxStreak = 0
    for (sec in rotated) {
      if (sec.items.size == 1 && sec.items.first() is SpotifyHomeFeedItem.Playlist) {
        streak++
        maxStreak = maxOf(maxStreak, streak)
      } else {
        streak = 0
      }
    }
    assertTrue("Expected at most 2 featured cards back-to-back, got $maxStreak", maxStreak <= 2)
  }

  @Test
  fun rotateSpotifySections_preservesExactCarouselOrderAndCyclicallyRotatesWithoutHardcodedWords() {
    fun sec(title: String, size: Int = 2, typename: String = "HomeGenericSectionData", uri: String = "u:$title") =
      SpotifyHomeFeedSection(
        sectionUri = uri,
        title = title,
        typename = typename,
        totalCount = size,
        items = (1..size).map { i ->
          SpotifyHomeFeedItem.Track(
            "spotify:track:$title:$i",
            "$title-$i",
            "$title $i",
            listOf(SpotifySimpleArtist("a", "Art")),
          )
        },
      )

    val input =
      listOf(
        sec("Made For ShivansH!!!!!"),
        sec("Your top mixes"),
        sec("Shelf Alpha"),
        sec("Shelf Beta"),
        sec("Spotlight 1", size = 1, typename = "HomeFeedBaselineSectionData"),
        sec("Spotlight 2", size = 1, typename = "HomeFeedBaselineSectionData"),
        sec("Following", uri = "cadence:spotify:following_artists", typename = "SpotifyFollowingArtistsSection"),
      )

    // seed = 0 keeps Spotify's exact carousel order, leads with first 2 carousels, pins tail last.
    val seed0 = HomeFeedComposer.rotateSpotifySections(input, seed = 0).map { it.title }
    assertEquals("Made For ShivansH!!!!!", seed0[0])
    assertEquals("Your top mixes", seed0[1])
    assertEquals("Following", seed0.last())

    // seed = 0 also preserves a leading single-item spotlight (e.g. "New release from <Artist>").
    val spotlightFirst =
      listOf(
        sec("New release from Yo Yo Honey Singh", size = 1, typename = "HomeFeedBaselineSectionData"),
        sec("Your top mixes"),
        sec("Made For ShivansH!!!!!"),
        sec("Following", uri = "cadence:spotify:following_artists", typename = "SpotifyFollowingArtistsSection"),
      )
    val spotlightOrdered0 = HomeFeedComposer.rotateSpotifySections(spotlightFirst, seed = 0).map { it.title }
    assertEquals(
      listOf("New release from Yo Yo Honey Singh", "Your top mixes", "Made For ShivansH!!!!!", "Following"),
      spotlightOrdered0,
    )

    // seed = 1 cyclically shifts carousels by 1 without scattering adjacent pairs.
    val seed1 = HomeFeedComposer.rotateSpotifySections(input, seed = 1).map { it.title }
    assertEquals("Your top mixes", seed1[0])
    assertEquals("Shelf Alpha", seed1[1])
    assertEquals("Following", seed1.last())
  }

  @Test
  fun compose_preservesYoutubeServerOrderAndSingleItemShelvesBeforeLocalBlocks() {
    val songA = com.music.innertube.models.SongItem(id = "sA", title = "Song A", artists = emptyList(), thumbnail = "https://example.com/a.jpg", explicit = false)
    val songB = com.music.innertube.models.SongItem(id = "sB", title = "Song B", artists = emptyList(), thumbnail = "https://example.com/b.jpg", explicit = false)
    val songC = com.music.innertube.models.SongItem(id = "sC", title = "Song C", artists = emptyList(), thumbnail = "https://example.com/c.jpg", explicit = false)
    val homePage =
      com.music.innertube.pages.HomePage(
        chips = emptyList(),
        sections =
          listOf(
            com.music.innertube.pages.HomePage.Section("YT First", null, null, null, listOf(songA)),
            com.music.innertube.pages.HomePage.Section("YT Second", null, null, null, listOf(songB, songC)),
          ),
      )

    val composed0 =
      HomeFeedComposer.compose(
        echo.music.iad1tya.ui.screens.home.HomeFeedInput(
          homePage = homePage,
          quickTiles = emptyList(),
          recents = emptyList(),
          quickPickSongs = listOf(songA, songB, songC, songA.copy(id = "sD")),
          forgottenSongs = emptyList(),
          newReleaseAlbums = emptyList(),
          artistRecommendations = emptyList(),
          moods = emptyList(),
          extraShelves = emptyList(),
          isChipFiltered = false,
          hideVideoSongs = false,
          shuffleSeed = 0,
        ),
      )
    val wideTitles0 = composed0.filterIsInstance<echo.music.iad1tya.ui.screens.home.HomeFeedBlock.WideShelf>().map { it.title }
    assertEquals(listOf("YT First", "YT Second"), wideTitles0)

    val lastWideIdx = composed0.indexOfLast { it is echo.music.iad1tya.ui.screens.home.HomeFeedBlock.WideShelf }
    val quickPicksIdx = composed0.indexOfFirst { it is echo.music.iad1tya.ui.screens.home.HomeFeedBlock.QuickPicksList }
    assertTrue("Expected Quick picks after all live YT shelves", quickPicksIdx > lastWideIdx)

    val composed1 =
      HomeFeedComposer.compose(
        echo.music.iad1tya.ui.screens.home.HomeFeedInput(
          homePage = homePage,
          quickTiles = emptyList(),
          recents = emptyList(),
          quickPickSongs = emptyList(),
          forgottenSongs = emptyList(),
          newReleaseAlbums = emptyList(),
          artistRecommendations = emptyList(),
          moods = emptyList(),
          extraShelves = emptyList(),
          isChipFiltered = false,
          hideVideoSongs = false,
          shuffleSeed = 1,
        ),
      )
    val wideTitles1 = composed1.filterIsInstance<echo.music.iad1tya.ui.screens.home.HomeFeedBlock.WideShelf>().map { it.title }
    assertEquals(listOf("YT Second", "YT First"), wideTitles1)
  }

  @Test
  fun compose_mapsStackedSongsAndVideoShelvesFromRealApiMetadata() {
    val songAtv =
      com.music.innertube.models.SongItem(
        id = "atv1",
        title = "ATV Song",
        artists = emptyList(),
        thumbnail = "https://lh3.googleusercontent.com/s1=w544-h544-l90-rj",
        musicVideoType = "MUSIC_VIDEO_TYPE_ATV",
      )
    val songOmv =
      com.music.innertube.models.SongItem(
        id = "omv1",
        title = "Official Track",
        artists = emptyList(),
        thumbnail = "https://lh3.googleusercontent.com/s2=w544-h544-l90-rj",
        musicVideoType = "MUSIC_VIDEO_TYPE_OMV",
      )
    val page =
      com.music.innertube.pages.HomePage(
        chips = emptyList(),
        sections =
          listOf(
            com.music.innertube.pages.HomePage.Section(
              title = "Quick picks",
              label = "Start radio",
              thumbnail = null,
              endpoint = null,
              items = listOf(songAtv),
              numItemsPerColumn = 4,
              headerAvatarUrl = "https://lh3.googleusercontent.com/av.jpg",
              actionLabel = "Play all",
            ),
            com.music.innertube.pages.HomePage.Section(
              title = "Trending videos",
              label = null,
              thumbnail = null,
              endpoint = null,
              items = listOf(songOmv),
              numItemsPerColumn = 1,
            ),
          ),
      )

    val wideShelves =
      HomeFeedComposer.compose(
        echo.music.iad1tya.ui.screens.home.HomeFeedInput(
          homePage = page,
          quickTiles = emptyList(),
          recents = emptyList(),
          quickPickSongs = emptyList(),
          forgottenSongs = emptyList(),
          newReleaseAlbums = emptyList(),
          artistRecommendations = emptyList(),
          moods = emptyList(),
          extraShelves = emptyList(),
          isChipFiltered = false,
          hideVideoSongs = false,
        ),
      ).filterIsInstance<echo.music.iad1tya.ui.screens.home.HomeFeedBlock.WideShelf>()

    assertEquals(2, wideShelves.size)
    assertTrue(wideShelves[0].isStackedSongs)
    assertEquals("https://lh3.googleusercontent.com/av.jpg", wideShelves[0].headerAvatarUrl)
    assertEquals("Play all", wideShelves[0].actionLabel)
    assertTrue(wideShelves[1].isVideoShelf)
  }
}
