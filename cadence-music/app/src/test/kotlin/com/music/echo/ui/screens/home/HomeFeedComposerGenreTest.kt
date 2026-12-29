package echo.music.iad1tya.ui.screens.home

import echo.music.iad1tya.spotify.SpotifyBrowseRepository
import echo.music.iad1tya.spotify.models.BrowseSectionKind
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFeedComposerGenreTest {
  private fun sampleTiles(): List<HomeQuickTile> =
    (1..8).map { i ->
      HomeQuickTile(
        key = "tile_$i",
        title = "Tile $i",
        thumbnailUrl = null,
      )
    }

  private fun sampleGenreSection(idx: Int): SpotifyHomeFeedSection =
    SpotifyHomeFeedSection(
      sectionUri = "cadence:genre:punjabi:$idx",
      title = "Punjabi Section $idx",
      typename = "SpotifyGenrePlaylistsSection",
      totalCount = 2,
      items =
        listOf(
          SpotifyHomeFeedItem.Playlist(
            uri = "spotify:playlist:p${idx}1",
            id = "p${idx}1",
            name = "Playlist ${idx}A",
            description = null,
            format = null,
            totalCount = 20,
            imageUrl = null,
            extractedColorHex = null,
            ownerName = "Spotify",
            madeForUsername = null,
          ),
        ),
    )

  @Test
  fun `quick resume grid is compact 2x2 when chip filter is active and 2x4 in All`() {
    val allBlocks =
      HomeFeedComposer.compose(
        HomeFeedInput(
          homePage = null,
          quickTiles = sampleTiles(),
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
      )
    assertTrue(allBlocks.firstOrNull() is HomeFeedBlock.QuickResume)
    assertEquals(8, (allBlocks.first() as HomeFeedBlock.QuickResume).tiles.size)

    val filteredBlocks =
      HomeFeedComposer.compose(
        HomeFeedInput(
          homePage = null,
          quickTiles = sampleTiles(),
          recents = emptyList(),
          quickPickSongs = emptyList(),
          forgottenSongs = emptyList(),
          newReleaseAlbums = emptyList(),
          artistRecommendations = emptyList(),
          moods = emptyList(),
          extraShelves = emptyList(),
          isChipFiltered = true,
          hideVideoSongs = false,
        ),
      )
    assertTrue(filteredBlocks.firstOrNull() is HomeFeedBlock.QuickResume)
    assertEquals(4, (filteredBlocks.first() as HomeFeedBlock.QuickResume).tiles.size)
  }

  @Test
  fun `spotify genre pill emits sub-chips and every section in exact server order`() {
    val subChips =
      listOf(
        echo.music.iad1tya.spotify.models.SpotifySubFilterChip("w", "Punjabi Workout", query = "Punjabi workout"),
        echo.music.iad1tya.spotify.models.SpotifySubFilterChip("l", "Punjabi Love", query = "Punjabi love"),
      )
    val orderedSections = (1..7).map { sampleGenreSection(it) }
    val blocks =
      HomeFeedComposer.compose(
        HomeFeedInput(
          homePage = null,
          quickTiles = sampleTiles(),
          recents = emptyList(),
          quickPickSongs = emptyList(),
          forgottenSongs = emptyList(),
          newReleaseAlbums = emptyList(),
          artistRecommendations = emptyList(),
          moods = emptyList(),
          extraShelves = emptyList(),
          isChipFiltered = true,
          hideVideoSongs = false,
          selectedSpotifyGenreTitle = "Punjabi",
          selectedGenreSections = orderedSections,
          selectedGenreSubChips = subChips,
          selectedGenreSubChipId = "l",
        ),
      )
    assertTrue(blocks[0] is HomeFeedBlock.QuickResume)
    assertEquals(4, (blocks[0] as HomeFeedBlock.QuickResume).tiles.size)
    assertTrue(blocks[1] is HomeFeedBlock.SpotifySubChips)
    assertEquals("l", (blocks[1] as HomeFeedBlock.SpotifySubChips).selectedChipId)
    val sectionBlocks = blocks.filterIsInstance<HomeFeedBlock.SpotifySection>()
    assertEquals(7, sectionBlocks.size)
    assertEquals(
      orderedSections.map { it.title },
      sectionBlocks.map { it.title },
    )
  }

  @Test
  fun `curated fallback hub contains playable music sections only without podcasts`() {
    val hub = SpotifyBrowseRepository.curatedFallbackHub()
    assertTrue(hub.sectionOf(BrowseSectionKind.MORE_FOR_YOU) != null)
    assertTrue(hub.sectionOf(BrowseSectionKind.GENRES) != null)
    assertTrue(hub.sectionOf(BrowseSectionKind.PODCASTS) == null)
    assertTrue(hub.sectionOf(BrowseSectionKind.EXPLORE) != null)
    assertTrue(hub.allGenreCards().size >= 12)
  }

  @Test
  fun `picked for you renders right after quick resume on All tab and hides when filtered`() {
    val picked =
      listOf(
        PickedForYouItem("sp:p1", PickedForYouSource.SPOTIFY, "p1", "Late Night Mix"),
        PickedForYouItem("yt:p2", PickedForYouSource.YOUTUBE, "p2", "Chill Punjabi"),
      )
    val spSection = sampleGenreSection(1).copy(sectionUri = "spotify:section:1", title = "Made for you")

    val allBlocks =
      HomeFeedComposer.compose(
        HomeFeedInput(
          homePage = null,
          quickTiles = sampleTiles(),
          recents = emptyList(),
          quickPickSongs = emptyList(),
          forgottenSongs = emptyList(),
          newReleaseAlbums = emptyList(),
          artistRecommendations = emptyList(),
          moods = emptyList(),
          extraShelves = emptyList(),
          isChipFiltered = false,
          hideVideoSongs = false,
          spotifyHomeSections = listOf(spSection),
          pickedForYouPlaylists = picked,
        ),
      )
    assertTrue(allBlocks[0] is HomeFeedBlock.QuickResume)
    assertTrue(allBlocks[1] is HomeFeedBlock.PickedForYou)
    assertTrue(allBlocks[2] is HomeFeedBlock.SpotifySection)
    assertEquals(2, (allBlocks[1] as HomeFeedBlock.PickedForYou).items.size)

    val filteredBlocks =
      HomeFeedComposer.compose(
        HomeFeedInput(
          homePage = null,
          quickTiles = sampleTiles(),
          recents = emptyList(),
          quickPickSongs = emptyList(),
          forgottenSongs = emptyList(),
          newReleaseAlbums = emptyList(),
          artistRecommendations = emptyList(),
          moods = emptyList(),
          extraShelves = emptyList(),
          isChipFiltered = true,
          hideVideoSongs = false,
          pickedForYouPlaylists = picked,
        ),
      )
    assertTrue(filteredBlocks.none { it is HomeFeedBlock.PickedForYou })
  }
}
