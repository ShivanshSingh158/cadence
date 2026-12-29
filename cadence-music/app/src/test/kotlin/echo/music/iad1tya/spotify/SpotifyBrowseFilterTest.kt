package echo.music.iad1tya.spotify

import echo.music.iad1tya.spotify.models.BrowseSectionKind
import echo.music.iad1tya.spotify.models.SpotifyBrowseCard
import echo.music.iad1tya.spotify.models.SpotifyBrowseHub
import echo.music.iad1tya.spotify.models.SpotifyBrowseSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyBrowseFilterTest {

  @Test
  fun removesPodcastsAudiobooksAndLiveEventsWhileKeepingMusic() {
    val hub =
      SpotifyBrowseHub(
        sections =
          listOf(
            SpotifyBrowseSection(
              id = "more_for_you",
              title = "More for you",
              kind = BrowseSectionKind.MORE_FOR_YOU,
              items =
                listOf(
                  SpotifyBrowseCard("spotify:page:music", "music", "Music"),
                  SpotifyBrowseCard("spotify:page:podcasts", "podcasts", "Podcasts"),
                  SpotifyBrowseCard("spotify:page:audiobooks", "audiobooks", "Audiobooks"),
                  SpotifyBrowseCard("spotify:page:live-events", "live_events", "Live Events"),
                  SpotifyBrowseCard("spotify:page:new-releases", "new_releases", "New Releases"),
                ),
            ),
            SpotifyBrowseSection(
              id = "podcasts",
              title = "Podcasts",
              kind = BrowseSectionKind.PODCASTS,
              items =
                listOf(
                  SpotifyBrowseCard("spotify:page:podcast-charts", "pc", "Podcast Charts"),
                ),
            ),
            SpotifyBrowseSection(
              id = "genres",
              title = "Genres",
              kind = BrowseSectionKind.GENRES,
              items =
                listOf(
                  SpotifyBrowseCard("spotify:genre:punjabi", "punjabi", "Punjabi"),
                  SpotifyBrowseCard("spotify:genre:hindi", "hindi", "Hindi"),
                ),
            ),
          ),
      )

    val filtered = SpotifyBrowseRepository.filterPlayableHub(hub)
    assertEquals(listOf("more_for_you", "genres"), filtered.sections.map { it.id })
    assertEquals(listOf("Music", "New Releases"), filtered.sections[0].items.map { it.title })
    assertEquals(listOf("Punjabi", "Hindi"), filtered.sections[1].items.map { it.title })
  }

  @Test
  fun curatedFallbackHasZeroPodcastsUnsplashOrDuplicatesAndBalancedMoreForYou() {
    val hub = SpotifyBrowseRepository.curatedFallbackHub()
    assertTrue(hub.sections.none { it.kind == BrowseSectionKind.PODCASTS })
    val allCards = hub.sections.flatMap { it.items }
    assertFalse(allCards.any { it.title.contains("Podcast", ignoreCase = true) })
    assertFalse(allCards.any { it.imageUrl?.contains("unsplash", ignoreCase = true) == true })
    assertEquals(
      "Duplicate cards should not appear across sections",
      allCards.size,
      allCards.map { it.title.lowercase() }.distinct().size,
    )
    val moreForYou = hub.sectionOf(BrowseSectionKind.MORE_FOR_YOU)!!
    assertEquals(4, moreForYou.items.size)
  }

  @Test
  fun browseFreshTtlIsOneFullDay() {
    assertEquals(24L * 60 * 60_000L, SpotifyBrowseRepository.FRESH_TTL_MS)
    assertEquals(24L * 60 * 60_000L, SpotifyCategoryFeedCache.FRESH_TTL_MS)
  }
}
