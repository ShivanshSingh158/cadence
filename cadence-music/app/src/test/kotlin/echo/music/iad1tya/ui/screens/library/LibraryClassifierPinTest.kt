package echo.music.iad1tya.ui.screens.library

import echo.music.iad1tya.db.entities.Playlist
import echo.music.iad1tya.db.entities.PlaylistEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryClassifierPinTest {
  @Test
  fun maxPins_isEightForTwoByFourGrid() {
    assertEquals(8, LibraryActivityStore.MAX_PINS)
  }

  @Test
  fun isSpotifyArtist_matchesPrefix() {
    assertTrue(LibraryClassifier.isSpotifyArtist("SP_ART_12345"))
    assertFalse(LibraryClassifier.isSpotifyArtist("UC1234567890"))
  }

  @Test
  fun isSpotifyPlaylist_handlesLegacyUppercaseSpPlPrefix() {
    val entity = PlaylistEntity(id = "SP_PL_abc123", name = "Roadtrip", isEditable = false)
    assertTrue(LibraryClassifier.isSpotifyPlaylist(entity))
    assertEquals("abc123", LibraryClassifier.spotifyRawPlaylistId(entity))
  }

  @Test
  fun isSpotifyYourEpisodes_doesNotHideUserPlaylistByNameOnly() {
    val userNamed =
      PlaylistEntity(
        id = "SP_my_custom_id",
        name = "Your Episodes",
        browseId = "spotify:my_custom_id",
        isEditable = true,
      )
    val canonical =
      PlaylistEntity(
        id = "SP_37i9dQZF1FgnTBfUlzkeKt",
        name = "Your Episodes",
        browseId = "spotify:37i9dQZF1FgnTBfUlzkeKt",
        isEditable = false,
      )
    assertFalse(LibraryClassifier.isSpotifyYourEpisodes(userNamed))
    assertTrue(LibraryClassifier.isSpotifyYourEpisodes(canonical))
  }

  @Test
  fun playlistSubtitle_preservesSourceAndCountTogether() {
    val entity =
      PlaylistEntity(
        id = "SP_xyz",
        name = "Coding Flow",
        browseId = "spotify:xyz",
        remoteSongCount = 42,
        isEditable = false,
      )
    val pl = Playlist(playlist = entity, songCount = 0, songThumbnails = emptyList())
    assertEquals("Playlist • Spotify • 42 songs", LibraryClassifier.playlistSubtitle(pl))
  }

  @Test
  fun librarySourceFilter_exposesExpectedLabels() {
    assertEquals(4, LibrarySourceFilter.entries.size)
    assertEquals("All sources", LibrarySourceFilter.ALL.label)
    assertEquals("On device", LibrarySourceFilter.ON_DEVICE.label)
    assertEquals("YouTube Music", LibrarySourceFilter.YOUTUBE_MUSIC.label)
    assertEquals("Spotify", LibrarySourceFilter.SPOTIFY.label)
  }
}
