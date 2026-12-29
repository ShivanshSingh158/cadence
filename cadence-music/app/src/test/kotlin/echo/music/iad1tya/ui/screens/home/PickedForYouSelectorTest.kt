package echo.music.iad1tya.ui.screens.home

import com.music.echo.spotify.SpotifyHomeSectionsCache
import com.music.innertube.models.PlaylistItem
import com.music.innertube.pages.HomePage
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PickedForYouSelectorTest {
  private fun spPlaylist(id: String, name: String) =
    SpotifyHomeFeedItem.Playlist(
      uri = "spotify:playlist:$id",
      id = id,
      name = name,
      description = null,
      format = null,
      totalCount = 20,
      imageUrl = "https://img/$id.jpg",
      extractedColorHex = null,
      ownerName = "Spotify",
      madeForUsername = null,
    )

  private fun ytPlaylist(id: String, title: String, isPodcast: Boolean = false) =
    PlaylistItem(
      id = id,
      title = title,
      author = null,
      songCountText = null,
      thumbnail = "https://yt/$id.jpg",
      playEndpoint = null,
      shuffleEndpoint = null,
      radioEndpoint = null,
      isPodcast = isPodcast,
    )

  @Test
  fun `signed in spotify prioritizes up to 5 warm cached playlists plus 5 fresh and strips podcasts`() {
    val spSections =
      listOf(
        SpotifyHomeFeedSection(
          sectionUri = "s1",
          title = "Made for you",
          typename = "HomeGenericSectionData",
          totalCount = 12,
          items = (1..12).map { spPlaylist("sp$it", "SP Mix $it") },
        ),
        SpotifyHomeFeedSection(
          sectionUri = "pod",
          title = "Your Podcasts",
          typename = "HomeGenericSectionData",
          totalCount = 1,
          items = listOf(spPlaylist("pod1", "Ignored Podcast")),
        ),
      )
    val warmIds = setOf("sp8", "sp9", "sp10", "sp11", "sp12", "sp7")
    val pool =
      PickedForYouSelector.buildPool(
        spotifySections = spSections,
        ytHomePage = null,
        warmPlaylistIds = warmIds,
        spotifySignedIn = true,
      )
    assertEquals(10, pool.size)
    assertTrue(pool.all { it.source == PickedForYouSource.SPOTIFY })
    assertEquals(5, pool.count { it.playlistId in warmIds })
    assertTrue(pool.none { it.title.contains("Podcast", ignoreCase = true) })
  }

  @Test
  fun `signed in with empty spotify returns empty instead of falling back to local or yt`() {
    val ytPage =
      HomePage(
        chips = null,
        sections =
          listOf(
            HomePage.Section("YT Picks", null, null, null, listOf(ytPlaylist("PL1", "YT Mix 1"))),
          ),
        continuation = null,
      )
    val pool =
      PickedForYouSelector.buildPool(
        spotifySections = emptyList(),
        ytHomePage = ytPage,
        archivedSpotifyMixes = emptyList(),
        spotifySignedIn = true,
      )
    assertTrue(pool.isEmpty())
  }

  @Test
  fun `signed out falls back strictly to real youtube home playlists`() {
    val ytPage =
      HomePage(
        chips = null,
        sections =
          listOf(
            HomePage.Section(
              title = "YT Picks",
              label = null,
              thumbnail = null,
              endpoint = null,
              items =
                listOf(
                  ytPlaylist("PL1", "YT Mix 1"),
                  ytPlaylist("MPSP123", "Podcast Show", isPodcast = true),
                  ytPlaylist("PL2", "YT Mix 2"),
                ),
            ),
          ),
        continuation = null,
      )
    val pool =
      PickedForYouSelector.buildPool(
        spotifySections = emptyList(),
        ytHomePage = ytPage,
        spotifySignedIn = false,
      )
    assertEquals(2, pool.size)
    assertTrue(pool.all { it.source == PickedForYouSource.YOUTUBE })
  }

  @Test
  fun `stale v1 or local snapshot immediately rebuilds when real spotify arrives`() {
    val localPool = listOf(PickedForYouItem("local:1", PickedForYouSource.LOCAL, "1", "Gajals"))
    val oldV1 =
      PickedForYouPersistedState(
        accountKey = "acct",
        poolWindowStartMs = 1_700_000_000_000L,
        lastAppliedSlotIndex = 0L,
        pool = localPool,
        schemaVersion = 1,
      )
    assertEquals(
      PickedForYouRotationAction.REBUILD_POOL,
      PickedForYouSelector.evaluateRotation(
        state = oldV1,
        nowMs = 1_700_000_001_000L,
        hasFreshCandidates = true,
        spotifySignedIn = true,
        hasSpotifyCandidates = true,
      ),
    )

    val localV2 = oldV1.copy(schemaVersion = PickedForYouSelector.CURRENT_SCHEMA_VERSION)
    assertEquals(
      PickedForYouRotationAction.REBUILD_POOL,
      PickedForYouSelector.evaluateRotation(
        state = localV2,
        nowMs = 1_700_000_001_000L,
        hasFreshCandidates = true,
        spotifySignedIn = true,
        hasSpotifyCandidates = true,
      ),
    )
  }

  @Test
  fun `rotation honors 3h pool window 20m shuffle slot and backward NTP clock jump`() {
    val pool = (1..10).map { PickedForYouItem("sp:$it", PickedForYouSource.SPOTIFY, "$it", "Mix $it") }
    val start = 1_700_000_000_000L
    val state =
      PickedForYouPersistedState(
        accountKey = "acct",
        poolWindowStartMs = start,
        lastAppliedSlotIndex = 0L,
        pool = pool,
        schemaVersion = PickedForYouSelector.CURRENT_SCHEMA_VERSION,
      )

    assertEquals(
      PickedForYouRotationAction.KEEP,
      PickedForYouSelector.evaluateRotation(
        state,
        start + 10 * 60_000L,
        hasFreshCandidates = true,
        spotifySignedIn = true,
        hasSpotifyCandidates = true,
      ),
    )

    assertEquals(
      PickedForYouRotationAction.RESHUFFLE_SLOT(1L),
      PickedForYouSelector.evaluateRotation(
        state,
        start + 25 * 60_000L,
        hasFreshCandidates = true,
        spotifySignedIn = true,
        hasSpotifyCandidates = true,
      ),
    )

    val order0a = PickedForYouSelector.orderedPool(state, 0L)
    val order0b = PickedForYouSelector.orderedPool(state, 0L)
    val order1 = PickedForYouSelector.orderedPool(state, 1L)
    assertEquals(order0a, order0b)
    assertNotEquals(order0a.map { it.key }, order1.map { it.key })

    assertEquals(
      PickedForYouRotationAction.REBUILD_POOL,
      PickedForYouSelector.evaluateRotation(
        state,
        start + PickedForYouSelector.POOL_WINDOW_MS,
        hasFreshCandidates = true,
        spotifySignedIn = true,
        hasSpotifyCandidates = true,
      ),
    )

    assertEquals(
      PickedForYouRotationAction.REBUILD_POOL,
      PickedForYouSelector.evaluateRotation(
        state,
        start - 60_000L,
        hasFreshCandidates = true,
        spotifySignedIn = true,
        hasSpotifyCandidates = true,
      ),
    )
  }

  @Test
  fun `archived spotify mixes fill pool when live sections are momentarily empty`() {
    val archived =
      (1..6).map {
        SpotifyHomeSectionsCache.ArchivedMix(
          id = "arch$it",
          uri = "spotify:playlist:arch$it",
          name = "Daily Mix $it",
          imageUrl = "https://img/arch$it.jpg",
          seenAtMs = 1_700_000_000_000L,
        )
      }
    val pool =
      PickedForYouSelector.buildPool(
        spotifySections = emptyList(),
        ytHomePage = null,
        archivedSpotifyMixes = archived,
        spotifySignedIn = true,
      )
    assertEquals(6, pool.size)
    assertTrue(pool.all { it.source == PickedForYouSource.SPOTIFY })
  }

  @Test
  fun `excludes playlists already shown in 2x4 QuickResume grid by id and title`() {
    val spSections =
      listOf(
        SpotifyHomeFeedSection(
          sectionUri = "s1",
          title = "Made for you",
          typename = "HomeGenericSectionData",
          totalCount = 6,
          items =
            listOf(
              spPlaylist("dm1", "Daily Mix 1"),
              spPlaylist("dm2", "Daily Mix 2"),
              spPlaylist("dm3", "Daily Mix 3"),
              spPlaylist("dw1", "Discover Weekly"),
              spPlaylist("ch1", "Mix Cheema Y"),
              spPlaylist("au1", "Mix Karan Aujla"),
            ),
        ),
      )
    val pool =
      PickedForYouSelector.buildPool(
        spotifySections = spSections,
        ytHomePage = null,
        excludedPlaylistIds = setOf("dm2"),
        excludedNormalizedTitles = setOf("Daily Mix 3"),
        spotifySignedIn = true,
      )
    assertEquals(4, pool.size)
    assertTrue(pool.none { it.playlistId == "dm2" })
    assertTrue(pool.none { it.title == "Daily Mix 3" })
  }
}
