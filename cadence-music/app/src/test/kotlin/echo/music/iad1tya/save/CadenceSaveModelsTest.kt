package echo.music.iad1tya.save

import echo.music.iad1tya.models.MediaMetadata
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CadenceSaveModelsTest {
  @Test
  fun primaryTapContract_unsavedSingleTap_isInstantSave() {
    val song = SaveTarget.Song(id = "abc123", title = "Midnight City")
    val action = resolvePrimarySaveTap(song, currentlySaved = false, isLongPress = false)
    assertTrue(action is PrimarySaveTapAction.InstantSave)
  }

  @Test
  fun primaryTapContract_alreadySavedSingleTap_opensSheet() {
    val song = SaveTarget.Song(id = "abc123", title = "Midnight City")
    val action = resolvePrimarySaveTap(song, currentlySaved = true, isLongPress = false)
    assertTrue(action is PrimarySaveTapAction.OpenSheet)
  }

  @Test
  fun primaryTapContract_longPress_alwaysOpensSheet() {
    val song = SaveTarget.Song(id = "abc123", title = "Midnight City")
    assertTrue(resolvePrimarySaveTap(song, currentlySaved = false, isLongPress = true) is PrimarySaveTapAction.OpenSheet)
    assertTrue(resolvePrimarySaveTap(song, currentlySaved = true, isLongPress = true) is PrimarySaveTapAction.OpenSheet)
  }

  @Test
  fun classifyMediaTarget_podcastContextRoutesToEpisode_neverSong() {
    val meta =
      MediaMetadata(
        id = "ep_001",
        title = "Deep Dive Conversation",
        duration = 3600,
        artists = listOf(MediaMetadata.Artist(id = "UC1234567890123456", name = "My Show")),
      )
    val target =
      classifyMediaTarget(
        metadata = meta,
        durationMs = 3_600_000L,
        isPodcastQueueContext = true,
      )
    assertTrue(target is SaveTarget.PodcastEpisode)
    assertFalse(target is SaveTarget.Song)
  }

  @Test
  fun classifyMediaTarget_restoredPodcastSnapshotOverridesShortDuration() {
    val meta =
      MediaMetadata(
        id = "ep_short",
        title = "Morning Briefing",
        duration = 240,
        artists = emptyList(),
      )
    val target =
      classifyMediaTarget(
        metadata = meta,
        durationMs = 240_000L,
        isPodcastQueueContext = false,
        restoredPodcastSnapshotMatches = true,
      )
    assertTrue(target is SaveTarget.PodcastEpisode)
  }

  @Test
  fun classifyMediaTarget_liveRadioRoutesToRadioStation() {
    val meta = MediaMetadata(id = "radio:station_42", title = "Chill FM", artists = emptyList(), duration = 0)
    val target = classifyMediaTarget(meta, durationMs = 0L)
    assertTrue(target is SaveTarget.RadioStation)
  }

  @Test
  fun saveOverlaySnapshot_optimisticOverridesBackedState() {
    val snap = SaveOverlaySnapshot(optimisticSaved = mapOf("song:1" to true))
    assertTrue(snap.resolve("song:1", backedSaved = false))
    assertFalse(snap.resolve("song:2", backedSaved = false))
    assertTrue(snap.resolve("song:2", backedSaved = true))
  }

  @Test
  fun saveResult_snackbarMessagesAreHonest() {
    assertEquals(
      "Added to Liked Songs · Will sync online",
      SaveResult.SavedLocallyQueued(true, "Liked Songs").snackbarMessage(isOffline = true),
    )
    assertEquals(
      "Saved on this device",
      SaveResult.SavedDeviceOnly(true, "Your Library").snackbarMessage(),
    )
    assertEquals(
      "Couldn't save — try again",
      SaveResult.FailedRolledBack(false, "").snackbarMessage(),
    )
  }
}
