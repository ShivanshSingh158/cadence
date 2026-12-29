package echo.music.iad1tya.playback

import android.media.AudioManager

/**
 * Pure, framework-independent audio focus policy matching Spotify's behavior:
 * - Music smoothly ducks (20%, 180ms down / 350ms up) on `CAN_DUCK`.
 * - Spoken-word podcasts pause cleanly on `CAN_DUCK` and auto-resume after.
 * - Transient interruptions (calls, voice notes, GIFs, Reels) fade out 150ms, pause, and
 *   auto-resume with 220ms fade-in on `GAIN` — unless user manually paused, unplugged
 *   headphones/disconnected BT, started casting, or a phone call is still active.
 * - Permanent `AUDIOFOCUS_LOSS` and `ACTION_AUDIO_BECOMING_NOISY` always clear auto-resume.
 */
object AudioFocusPolicy {
  const val FADE_OUT_PAUSE_MS = 150L
  const val FADE_IN_RESUME_MS = 220L
  const val FADE_DUCK_DOWN_MS = 180L
  const val FADE_DUCK_UP_MS = 350L
  const val DUCK_VOLUME_MULTIPLIER = 0.2f

  enum class Action {
    NONE,
    FADE_PLAY,
    FADE_PAUSE_KEEP_RESUME,
    DUCK,
    RESTORE_VOLUME,
    FADE_PAUSE_CLEAR_RESUME,
    CLEAR_RESUME_ONLY,
  }

  data class Decision(
    val action: Action,
    val nextWasPausedByFocus: Boolean,
    val nextIsDucked: Boolean,
    val nextHasFocus: Boolean,
    val abandonFocus: Boolean = false,
  )

  fun evaluate(
    focusChange: Int,
    playWhenReady: Boolean,
    wasPausedByFocus: Boolean,
    isDucked: Boolean,
    isPodcastEpisode: Boolean,
    isCallActive: Boolean,
    isCasting: Boolean,
  ): Decision =
    when (focusChange) {
      AudioManager.AUDIOFOCUS_GAIN,
      AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
      -> {
        if (wasPausedByFocus && !playWhenReady && !isCallActive && !isCasting) {
          Decision(
            action = Action.FADE_PLAY,
            nextWasPausedByFocus = false,
            nextIsDucked = false,
            nextHasFocus = true,
          )
        } else if (isDucked) {
          Decision(
            action = Action.RESTORE_VOLUME,
            nextWasPausedByFocus = if (isCallActive || isCasting) wasPausedByFocus else false,
            nextIsDucked = false,
            nextHasFocus = true,
          )
        } else {
          Decision(
            action = Action.NONE,
            nextWasPausedByFocus = if (isCallActive || isCasting) wasPausedByFocus else false,
            nextIsDucked = false,
            nextHasFocus = true,
          )
        }
      }

      AudioManager.AUDIOFOCUS_LOSS ->
        Decision(
          action = if (playWhenReady) Action.FADE_PAUSE_CLEAR_RESUME else Action.CLEAR_RESUME_ONLY,
          nextWasPausedByFocus = false,
          nextIsDucked = false,
          nextHasFocus = false,
          abandonFocus = true,
        )

      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ->
        Decision(
          action = if (playWhenReady) Action.FADE_PAUSE_KEEP_RESUME else Action.NONE,
          nextWasPausedByFocus = wasPausedByFocus || playWhenReady,
          nextIsDucked = isDucked,
          nextHasFocus = false,
        )

      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        if (isPodcastEpisode) {
          // Spotify pauses spoken-word content so the listener doesn't miss words during prompts.
          Decision(
            action = if (playWhenReady) Action.FADE_PAUSE_KEEP_RESUME else Action.NONE,
            nextWasPausedByFocus = wasPausedByFocus || playWhenReady,
            nextIsDucked = false,
            nextHasFocus = false,
          )
        } else {
          Decision(
            action = if (playWhenReady) Action.DUCK else Action.NONE,
            nextWasPausedByFocus = wasPausedByFocus,
            nextIsDucked = true,
            nextHasFocus = true,
          )
        }
      }

      else ->
        Decision(
          action = Action.NONE,
          nextWasPausedByFocus = wasPausedByFocus,
          nextIsDucked = isDucked,
          nextHasFocus = false,
        )
    }

  fun isCallAudioMode(audioMode: Int): Boolean =
    audioMode == AudioManager.MODE_IN_CALL ||
      audioMode == AudioManager.MODE_IN_COMMUNICATION ||
      audioMode == AudioManager.MODE_RINGTONE
}
