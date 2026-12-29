package echo.music.iad1tya.playback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SleepTimer(
  private val scope: CoroutineScope,
  var player: Player,
) : Player.Listener {
  private var sleepTimerJob: Job? = null
  var triggerTime by mutableLongStateOf(-1L)
    private set

  var pauseWhenSongEnd by mutableStateOf(false)
    private set

  /** When >= 0, fades out and pauses when playback reaches this episode chapter boundary (ms). */
  var pauseAtChapterEndMs by mutableLongStateOf(-1L)
    private set

  val isActive: Boolean
    get() = triggerTime != -1L || pauseWhenSongEnd || pauseAtChapterEndMs != -1L

  fun start(minute: Int) {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    pauseAtChapterEndMs = -1L
    if (minute == -1) {
      pauseWhenSongEnd = true
      triggerTime = -1L
    } else {
      pauseWhenSongEnd = false
      triggerTime = System.currentTimeMillis() + minute.minutes.inWholeMilliseconds
      sleepTimerJob = scope.launch {
        val delayTime = triggerTime - System.currentTimeMillis()
        if (delayTime > 0) {
          delay(delayTime)
        }
        fadeOutAndPause()
        triggerTime = -1L
      }
    }
  }

  /** Smart "End of chapter" timer for podcasts with chapter markers. */
  fun startEndOfChapter(chapterEndMs: Long) {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    pauseWhenSongEnd = false
    triggerTime = -1L
    if (chapterEndMs <= 0L) {
      pauseWhenSongEnd = true
      pauseAtChapterEndMs = -1L
      return
    }
    pauseAtChapterEndMs = chapterEndMs
    sleepTimerJob = scope.launch {
      while (pauseAtChapterEndMs > 0L) {
        val pos = player.currentPosition
        if (pos >= pauseAtChapterEndMs - 500L) {
          pauseAtChapterEndMs = -1L
          fadeOutAndPause()
          break
        }
        delay(500L)
      }
    }
  }

  private suspend fun fadeOutAndPause() {
    val initialVolume = player.volume
    val fadeDuration = 3000L
    val steps = 30
    val stepDelay = fadeDuration / steps
    for (i in steps downTo 1) {
      player.volume = initialVolume * (i.toFloat() / steps)
      delay(stepDelay)
    }
    player.pause()
    player.volume = initialVolume
  }

  fun notifySongTransition() {
    if (pauseWhenSongEnd) {
      pauseWhenSongEnd = false
      scope.launch { fadeOutAndPause() }
    }
  }

  fun clear() {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    pauseWhenSongEnd = false
    pauseAtChapterEndMs = -1L
    triggerTime = -1L
  }

  override fun onMediaItemTransition(
    mediaItem: MediaItem?,
    reason: Int,
  ) {
    if (pauseWhenSongEnd || pauseAtChapterEndMs != -1L) {
      pauseWhenSongEnd = false
      pauseAtChapterEndMs = -1L
      scope.launch { fadeOutAndPause() }
    }
  }

  override fun onPlaybackStateChanged(
    @Player.State playbackState: Int,
  ) {
    if (playbackState == Player.STATE_ENDED && pauseWhenSongEnd) {
      pauseWhenSongEnd = false
      scope.launch { fadeOutAndPause() }
    }
  }
}
