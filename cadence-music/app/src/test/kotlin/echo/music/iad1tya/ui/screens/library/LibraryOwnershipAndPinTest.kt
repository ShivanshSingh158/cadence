package echo.music.iad1tya.ui.screens.library

import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.spotify.SpotifyAccountScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class LibraryOwnershipAndPinTest {

  @Test
  fun spotifyAccountKeysIsolateDistinctAccountsAndRejectBlank() {
    val keyA = SpotifyAccountScope.accountKeyFor("sp_dc_account_A_token")
    val keyB = SpotifyAccountScope.accountKeyFor("sp_dc_account_B_token")
    assertEquals("", SpotifyAccountScope.accountKeyFor("   "))
    assertEquals(16, keyA.length)
    assertNotEquals("Account A and B must have distinct scoped keys", keyA, keyB)
    assertEquals(keyA, SpotifyAccountScope.accountKeyFor("  sp_dc_account_A_token  "))
  }

  @Test
  fun classifierSeparatesLocalSpotifyPodcastAndSystemItems() {
    val localPl =
      PlaylistEntity(
        id = "local_1",
        name = "Road Trip",
        isLocal = true,
        isEditable = true,
      )
    val spotifyPl =
      PlaylistEntity(
        id = "SP_37i9dQZF1DXcBWIGoYBM5M",
        name = "Today's Top Hits",
        browseId = "spotify:37i9dQZF1DXcBWIGoYBM5M",
        isEditable = false,
      )
    val yourEps =
      PlaylistEntity(
        id = PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID,
        name = "Your Episodes",
        isLocal = true,
      )
    val spYourEps =
      PlaylistEntity(
        id = "SP_37i9dQZF1FgnTBfUlzkeKt",
        name = "Your Episodes",
        browseId = "spotify:37i9dQZF1FgnTBfUlzkeKt",
      )
    val podcastShow =
      PlaylistEntity(
        id = "UC1234567890",
        name = "Deep Talks",
        browseId = "UC1234567890",
      )

    assertTrue(LibraryClassifier.isEditablePlaylist(localPl))
    assertTrue(LibraryClassifier.isSpotifyPlaylist(spotifyPl))
    assertFalse(LibraryClassifier.isEditablePlaylist(spotifyPl))
    assertTrue(LibraryClassifier.isYourEpisodes(yourEps))
    assertTrue(LibraryClassifier.isSpotifyYourEpisodes(spYourEps))
    assertTrue(LibraryClassifier.isSystemSpecial(spYourEps))
    assertTrue(LibraryClassifier.isPodcastShow(podcastShow))
    assertFalse(LibraryClassifier.isRegularPlaylist(podcastShow))
    assertEquals("your_episodes", LibraryClassifier.playlistRoute(yourEps))
    assertEquals("local_playlist/local_1", LibraryClassifier.playlistRoute(localPl))
    assertTrue(LibraryClassifier.playlistRoute(spotifyPl).startsWith("spotify_playlist/"))
    assertTrue(LibraryClassifier.playlistRoute(podcastShow).startsWith("podcast_channel/"))
  }

  @Test
  fun activitySnapshotTracksMaxPinsAndRecency() {
    val snap =
      LibraryActivitySnapshot(
        lastActivityByKey = mapOf("playlist:1" to 5000L),
        pinnedOrder = listOf("smart:liked", "playlist:1"),
      )
    assertTrue(snap.isPinned("smart:liked"))
    assertEquals(1, snap.pinIndex("playlist:1"))
    assertEquals(5000L, snap.lastActivity("playlist:1"))
    assertFalse(snap.isPinned("playlist:missing"))
    assertEquals(4, LibraryActivityStore.MAX_PINS)
  }
}
