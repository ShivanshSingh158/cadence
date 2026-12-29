package echo.music.iad1tya.spotify

import com.music.echo.spotify.SpotifyHomeSectionsCache
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifySubFilterChip
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotifyCategoryFeedCacheTest {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private fun sampleEnvelope(updatedAtMs: Long, sectionCount: Int = 2): SpotifyCategoryFeedCache.Envelope =
    SpotifyCategoryFeedCache.Envelope(
      accountKey = "abc123",
      slug = "punjabi",
      updatedAtMs = updatedAtMs,
      title = "Punjabi",
      source = "spotify_browse_page",
      subChips =
        listOf(
          SpotifySubFilterChip(id = "pw", title = "Punjabi Workout", query = "Punjabi workout"),
          SpotifySubFilterChip(id = "pl", title = "Punjabi Love", query = "Punjabi love"),
        ),
      sections =
        (1..sectionCount).map { idx ->
          SpotifyHomeSectionsCache.CachedSection(
            sectionUri = "spotify:section:$idx",
            title = "Section $idx",
            typename = "HomeGenericSectionData",
            totalCount = 1,
            items =
              listOf(
                SpotifyHomeSectionsCache.CachedItem(
                  kind = if (idx % 2 == 0) "artist" else "playlist",
                  uri = "spotify:item:$idx",
                  id = "id_$idx",
                  name = "Item $idx",
                ),
              ),
          )
        },
    )

  @Test
  fun freshnessAndStaleWindowBehaveCorrectly() {
    val now = 10_000_000_000L
    val fresh = sampleEnvelope(now - 23L * 60 * 60_000L) // 23h < 24h fresh TTL
    val stale = sampleEnvelope(now - 25L * 60 * 60_000L) // 25h > 24h fresh TTL, < 7d stale
    val expired = sampleEnvelope(now - 8L * 24 * 60 * 60_000L)

    assertTrue(fresh.isFresh(now))
    assertTrue(fresh.isUsable(now))

    assertFalse(stale.isFresh(now))
    assertTrue(stale.isUsable(now))

    assertFalse(expired.isFresh(now))
    assertFalse(expired.isUsable(now))
  }

  @Test
  fun roundTripPreservesOrderSubChipsHeaderAndItemTypes() {
    val original =
      sampleEnvelope(updatedAtMs = 1_000_000L, sectionCount = 3).copy(
        headerImageUrl = "https://example.com/banner.jpg",
        headerColorHex = "#147566",
      )
    val decoded = json.decodeFromString<SpotifyCategoryFeedCache.Envelope>(json.encodeToString(original))
    val page = decoded.toCategoryPage()

    assertEquals("Punjabi", page.title)
    assertEquals("https://example.com/banner.jpg", page.headerImageUrl)
    assertEquals("#147566", page.headerColorHex)
    assertEquals(2, page.subChips.size)
    assertEquals(listOf("Section 1", "Section 2", "Section 3"), page.sections.map { it.title })
    assertTrue(page.sections[0].items.first() is SpotifyHomeFeedItem.Playlist)
    assertTrue(page.sections[1].items.first() is SpotifyHomeFeedItem.Artist)
    assertTrue(page.sections[2].items.first() is SpotifyHomeFeedItem.Playlist)
  }
}
