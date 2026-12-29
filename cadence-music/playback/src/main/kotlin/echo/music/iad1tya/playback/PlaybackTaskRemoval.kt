package echo.music.iad1tya.playback

import androidx.media3.common.Player

fun shouldStopPlaybackOnTaskRemoval(
  stopOnTaskClear: Boolean,
  playWhenReady: Boolean,
  playbackState: Int,
): Boolean =
  stopOnTaskClear ||
    !playWhenReady ||
    playbackState == Player.STATE_IDLE ||
    playbackState == Player.STATE_ENDED

/**
 * Resolves the playing icon state rendered by home-screen widgets.
 * When the playback service is not running, persisted `isPlaying = true` must be ignored
 * unless an explicit optimistic override is provided for an in-flight user tap.
 */
fun resolveWidgetIsPlaying(
  serviceRunning: Boolean,
  persistedIsPlaying: Boolean,
  optimisticIsPlaying: Boolean? = null,
): Boolean = optimisticIsPlaying ?: (serviceRunning && persistedIsPlaying)

/**
 * Computes the optimistic target play state when the user taps the widget Play/Pause button.
 * If the service is dead, a tap always starts playback (`true`) rather than inverting stale state.
 */
fun nextWidgetPlayState(
  serviceRunning: Boolean,
  persistedIsPlaying: Boolean,
): Boolean = !(serviceRunning && persistedIsPlaying)
