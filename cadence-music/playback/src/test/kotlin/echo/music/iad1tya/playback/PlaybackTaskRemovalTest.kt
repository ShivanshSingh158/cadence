package echo.music.iad1tya.playback

import androidx.media3.common.Player
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackTaskRemovalTest {
  @Test
  fun clearingTheTaskKeepsRequestedBackgroundPlaybackDuringBuffering() {
    assertFalse(shouldStopPlaybackOnTaskRemoval(false, true, Player.STATE_BUFFERING))
    assertFalse(shouldStopPlaybackOnTaskRemoval(false, true, Player.STATE_READY))
  }

  @Test
  fun stopOnTaskClearStopsPlayingAndBufferingTracks() {
    assertTrue(shouldStopPlaybackOnTaskRemoval(true, true, Player.STATE_BUFFERING))
    assertTrue(shouldStopPlaybackOnTaskRemoval(true, true, Player.STATE_READY))
  }

  @Test
  fun inactivePlaybackDoesNotKeepAServiceAlive() {
    assertTrue(shouldStopPlaybackOnTaskRemoval(false, false, Player.STATE_READY))
    assertTrue(shouldStopPlaybackOnTaskRemoval(false, true, Player.STATE_IDLE))
    assertTrue(shouldStopPlaybackOnTaskRemoval(false, true, Player.STATE_ENDED))
  }

  @Test
  fun stoppedServiceNeverRendersStalePauseState() {
    assertFalse(resolveWidgetIsPlaying(serviceRunning = false, persistedIsPlaying = true))
    assertFalse(resolveWidgetIsPlaying(serviceRunning = false, persistedIsPlaying = false))
    assertTrue(
      resolveWidgetIsPlaying(
        serviceRunning = false,
        persistedIsPlaying = true,
        optimisticIsPlaying = true,
      ),
    )
    assertTrue(resolveWidgetIsPlaying(serviceRunning = true, persistedIsPlaying = true))
    assertFalse(resolveWidgetIsPlaying(serviceRunning = true, persistedIsPlaying = false))
  }

  @Test
  fun tappingPlayPauseWhenStoppedAlwaysStartsPlayback() {
    assertTrue(nextWidgetPlayState(serviceRunning = false, persistedIsPlaying = true))
    assertTrue(nextWidgetPlayState(serviceRunning = false, persistedIsPlaying = false))
    assertTrue(nextWidgetPlayState(serviceRunning = true, persistedIsPlaying = false))
    assertFalse(nextWidgetPlayState(serviceRunning = true, persistedIsPlaying = true))
  }
}
