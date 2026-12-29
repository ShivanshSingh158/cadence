package com.music.echo.ui.screens.library

import echo.music.iad1tya.db.entities.PlaylistEntity
import echo.music.iad1tya.ui.screens.library.LibraryClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryClassifierTest {

  @Test
  fun spotifyPlaylistDetectionAndNormalization() {
    val canonical =
      PlaylistEntity(
        id = "SP_37i9dQZF1DXcBWIGoYBM5M",
        name = "Today's Top Hits",
        browseId = "spotify:37i9dQZF1DXcBWIGoYBM5M",
        isEditable = false,
      )
    val legacy =
      PlaylistEntity(
        id = "sp_pl_abc123",
        name = "Legacy Pin",
        browseId = null,
        isEditable = true,
      )

    assertTrue(LibraryClassifier.isSpotifyPlaylist(canonical))
    assertTrue(LibraryClassifier.isSpotifyPlaylist(legacy))
    assertFalse(LibraryClassifier.isEditablePlaylist(canonical))
    assertFalse(LibraryClassifier.isEditablePlaylist(legacy))
    assertEquals("SP_abc123", LibraryClassifier.spotifyPlaylistDbId("sp_pl_abc123"))
    assertEquals("abc123", LibraryClassifier.spotifyRawPlaylistId(legacy))
  }

  @Test
  fun yourEpisodesMatchesCanonicalIdOnly() {
    val localYourEpisodes =
      PlaylistEntity(
        id = PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID,
        name = "Your Episodes",
        isEditable = false,
      )
    val spotifyYourEpisodes =
      PlaylistEntity(
        id = "SP_37i9dQZF1FgnTBfUlzkeKt",
        name = "Your Episodes",
        browseId = "spotify:37i9dQZF1FgnTBfUlzkeKt",
        isEditable = false,
      )

    assertTrue(LibraryClassifier.isYourEpisodes(localYourEpisodes))
    assertFalse(
      "Spotify playlist named 'Your Episodes' must NOT be hijacked as LP_YOUR_EPISODES",
      LibraryClassifier.isYourEpisodes(spotifyYourEpisodes),
    )
    assertTrue(LibraryClassifier.isSpotifyPlaylist(spotifyYourEpisodes))
  }

  @Test
  fun newEpisodesAndPodcastShowClassification() {
    val newEpisodes = PlaylistEntity(id = "LP1", name = "New Episodes", browseId = "RDPN", isEditable = false)
    val showChannel = PlaylistEntity(id = "UC123456", name = "Podcast Show", browseId = "UC123456", isEditable = false)
    val userPlaylist = PlaylistEntity(id = "LP_USER1", name = "Gym Mix", browseId = null, isEditable = true)

    assertTrue(LibraryClassifier.isNewEpisodes(newEpisodes))
    assertFalse(LibraryClassifier.isRegularPlaylist(newEpisodes))
    assertFalse(LibraryClassifier.isEditablePlaylist(newEpisodes))

    assertTrue(LibraryClassifier.isPodcastShow(showChannel))
    assertFalse(LibraryClassifier.isRegularPlaylist(showChannel))
    assertFalse(LibraryClassifier.isEditablePlaylist(showChannel))
    assertTrue(LibraryClassifier.shouldUseLocalBookmarkToggle(showChannel))

    assertTrue(LibraryClassifier.isRegularPlaylist(userPlaylist))
    assertTrue(LibraryClassifier.isEditablePlaylist(userPlaylist))
  }

  @Test
  fun albumAndArtistRouting() {
    assertEquals("spotify_album/12345", LibraryClassifier.albumRoute("SP_ALB_12345"))
    assertEquals("album/MPREb_999", LibraryClassifier.albumRoute("MPREb_999"))
    assertEquals("artist/UC999", LibraryClassifier.artistRoute("UC999", "Artist"))
    assertTrue(LibraryClassifier.isSpotifyArtist("SP_ART_abc"))
  }
}
