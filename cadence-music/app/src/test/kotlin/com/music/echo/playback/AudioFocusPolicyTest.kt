package echo.music.iad1tya.playback

import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFocusPolicyTest {
  @Test
  fun `can duck smoothly ducks music`() {
    val d =
      AudioFocusPolicy.evaluate(
        focusChange = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
        playWhenReady = true,
        wasPausedByFocus = false,
        isDucked = false,
        isPodcastEpisode = false,
        isCallActive = false,
        isCasting = false,
      )
    assertEquals(AudioFocusPolicy.Action.DUCK, d.action)
    assertTrue(d.nextIsDucked)
    assertFalse(d.nextWasPausedByFocus)
  }

  @Test
  fun `can duck pauses spoken word podcast instead of ducking`() {
    val d =
      AudioFocusPolicy.evaluate(
        focusChange = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
        playWhenReady = true,
        wasPausedByFocus = false,
        isDucked = false,
        isPodcastEpisode = true,
        isCallActive = false,
        isCasting = false,
      )
    assertEquals(AudioFocusPolicy.Action.FADE_PAUSE_KEEP_RESUME, d.action)
    assertTrue(d.nextWasPausedByFocus)
    assertFalse(d.nextIsDucked)
  }

  @Test
  fun `transient loss while buffering still remembers resume intent`() {
    // playWhenReady=true represents buffering OR playing
    val d =
      AudioFocusPolicy.evaluate(
        focusChange = AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
        playWhenReady = true,
        wasPausedByFocus = false,
        isDucked = false,
        isPodcastEpisode = false,
        isCallActive = false,
        isCasting = false,
      )
    assertEquals(AudioFocusPolicy.Action.FADE_PAUSE_KEEP_RESUME, d.action)
    assertTrue(d.nextWasPausedByFocus)
    assertFalse(d.nextHasFocus)
  }

  @Test
  fun `gain after transient loss fades back in when no call active`() {
    val d =
      AudioFocusPolicy.evaluate(
        focusChange = AudioManager.AUDIOFOCUS_GAIN,
        playWhenReady = false,
        wasPausedByFocus = true,
        isDucked = false,
        isPodcastEpisode = false,
        isCallActive = false,
        isCasting = false,
      )
    assertEquals(AudioFocusPolicy.Action.FADE_PLAY, d.action)
    assertFalse(d.nextWasPausedByFocus)
    assertTrue(d.nextHasFocus)
  }

  @Test
  fun `gain during active phone call never auto resumes`() {
    val d =
      AudioFocusPolicy.evaluate(
        focusChange = AudioManager.AUDIOFOCUS_GAIN,
        playWhenReady = false,
        wasPausedByFocus = true,
        isDucked = false,
        isPodcastEpisode = false,
        isCallActive = true,
        isCasting = false,
      )
    assertEquals(AudioFocusPolicy.Action.NONE, d.action)
    assertTrue(d.nextWasPausedByFocus)
  }

  @Test
  fun `gain after manual pause never auto resumes`() {
    val d =
      AudioFocusPolicy.evaluate(
        focusChange = AudioManager.AUDIOFOCUS_GAIN,
        playWhenReady = false,
        wasPausedByFocus = false,
        isDucked = false,
        isPodcastEpisode = false,
        isCallActive = false,
        isCasting = false,
      )
    assertEquals(AudioFocusPolicy.Action.NONE, d.action)
    assertFalse(d.nextWasPausedByFocus)
  }

  @Test
  fun `gain after duck restores volume smoothly`() {
    val d =
      AudioFocusPolicy.evaluate(
        focusChange = AudioManager.AUDIOFOCUS_GAIN,
        playWhenReady = true,
        wasPausedByFocus = false,
        isDucked = true,
        isPodcastEpisode = false,
        isCallActive = false,
        isCasting = false,
      )
    assertEquals(AudioFocusPolicy.Action.RESTORE_VOLUME, d.action)
    assertFalse(d.nextIsDucked)
  }

  @Test
  fun `permanent loss clears resume intent and abandons focus`() {
    val d =
      AudioFocusPolicy.evaluate(
        focusChange = AudioManager.AUDIOFOCUS_LOSS,
        playWhenReady = true,
        wasPausedByFocus = true,
        isDucked = true,
        isPodcastEpisode = false,
        isCallActive = false,
        isCasting = false,
      )
    assertEquals(AudioFocusPolicy.Action.FADE_PAUSE_CLEAR_RESUME, d.action)
    assertFalse(d.nextWasPausedByFocus)
    assertFalse(d.nextIsDucked)
    assertTrue(d.abandonFocus)
  }
}
