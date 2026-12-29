package echo.music.iad1tya.musicflow

import androidx.media3.common.Player
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.MusicService
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.playback.queues.Queue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Computes the effective target volume from a canonical baseline so rapid swipes, loop fades, and
 * mute toggles can never drift downward.
 */
internal fun resolveEffectiveTargetVolume(baselineVolume: Float, isMuted: Boolean): Float =
  if (isMuted) 0f else baselineVolume.coerceIn(0.2f, 1f)

class PlayerConnectionMusicFlowPlayer(
  private val connection: PlayerConnection,
  private val session: MusicFlowSession,
  private val queueTitle: String,
) : MusicFlowPlayer {
  private val service: MusicService
    get() = connection.service

  private val fadeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var fadeJob: Job? = null
  private var pendingSeekJob: Job? = null

  // Captured once per session — never re-read mid-fade, eliminating rapid-swipe volume drop bugs.
  private var baselineVolume: Float =
    runCatching { connection.player.volume.coerceIn(0.2f, 1f) }.getOrDefault(1f)
  @Volatile private var sessionMuted: Boolean = false

  override fun currentMediaId(): String? = connection.player.currentMediaItem?.mediaId

  override fun queueMediaIds(): List<String> {
    val player = connection.player
    return List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId }
  }

  override fun ownsQueue(handle: Any): Boolean = service.activeQueue.value === handle

  override fun isAnyFlowQueueActive(): Boolean = service.activeQueue.value is MusicFlowQueue

  override fun takeoverBlock(): TakeoverBlock? =
    when {
      connection.shouldBlockPlaybackChanges?.invoke() == true -> TakeoverBlock.LISTEN_TOGETHER_GUEST
      service.castConnectionHandler?.isCasting?.value == true -> TakeoverBlock.CASTING
      else -> null
    }

  private fun cancelPendingJobs() {
    fadeJob?.cancel()
    fadeJob = null
    pendingSeekJob?.cancel()
    pendingSeekJob = null
  }

  fun setMuted(muted: Boolean) {
    sessionMuted = muted
    cancelPendingJobs()
    connection.player.volume = resolveEffectiveTargetVolume(baselineVolume, muted)
  }

  fun restoreVolume() {
    cancelPendingJobs()
    sessionMuted = false
    val restored = baselineVolume
    try {
      connection.player.volume = restored
    } catch (_: Exception) {
      // Ignore if player already released during teardown.
    }
  }

  fun dispose() {
    restoreVolume()
    fadeScope.cancel()
  }

  fun fadeAndSeekTo(positionMs: Long, fadeDurationMs: Long = LOOP_FADE_DURATION_MS) {
    val player = connection.player
    cancelPendingJobs()
    if (sessionMuted) {
      player.volume = 0f
      player.seekTo(positionMs.coerceAtLeast(0L))
      return
    }
    performWithFade(player, fadeDurationMs) {
      player.seekTo(positionMs.coerceAtLeast(0L))
    }
  }

  /**
   * Commits a clean switch to FULL song playback at 0:00 while preserving the active shuffled
   * playlist queue in the shared Main Player and restoring canonical volume.
   */
  fun switchToFullSongFromStart() {
    cancelPendingJobs()
    clearPauseAtEnd()
    sessionMuted = false
    val player = connection.player
    player.volume = resolveEffectiveTargetVolume(baselineVolume, isMuted = false)
    player.seekTo(0L)
    if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
      player.prepare()
    }
    player.playWhenReady = true
  }

  override fun seekTo(queueIndex: Int, playWhenReady: Boolean) {
    val player = connection.player
    cancelPendingJobs()
    performWithFade(player, SWIPE_FADE_DURATION_MS) {
      player.seekTo(queueIndex, 0L)
      if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
        player.prepare()
      }
      player.playWhenReady = playWhenReady
    }
  }

  override fun startQueue(
    items: List<MusicFlowItem>,
    startIndex: Int,
    playWhenReady: Boolean,
  ): Any {
    cancelPendingJobs()
    val queue = MusicFlowQueue(queueTitle, items, startIndex, session)
    val startSongId = items.getOrNull(startIndex)?.songId
    val sameSong = startSongId != null && connection.player.currentMediaItem?.mediaId == startSongId
    if (sameSong) {
      // Seamless takeover: keep the user's song playing from its current position without stutter.
      val preservedPositionMs = connection.player.currentPosition.coerceAtLeast(0L)
      service.playQueue(queue, playWhenReady)
      if (preservedPositionMs > 1_000L) {
        pendingSeekJob =
          fadeScope.launch {
            delay(120L)
            if (connection.player.currentMediaItem?.mediaId == startSongId) {
              connection.player.seekTo(preservedPositionMs)
            }
          }
      }
    } else {
      performWithFade(connection.player, SWIPE_FADE_DURATION_MS) {
        service.playQueue(queue, playWhenReady)
      }
    }
    return queue
  }

  private fun performWithFade(
    player: Player,
    durationMs: Long,
    switchAction: () -> Unit,
  ) {
    fadeJob?.cancel()
    if (sessionMuted) {
      player.volume = 0f
      switchAction()
      return
    }
    val targetVol = resolveEffectiveTargetVolume(baselineVolume, isMuted = false)
    val halfMs = (durationMs / 2L).coerceAtLeast(40L)
    fadeJob =
      fadeScope.launch {
        val steps = 4
        val stepMs = (halfMs / steps).coerceAtLeast(10L)
        for (i in steps - 1 downTo 0) {
          player.volume = targetVol * (i.toFloat() / steps.toFloat())
          delay(stepMs)
        }
        switchAction()
        for (i in 1..steps) {
          player.volume =
            resolveEffectiveTargetVolume(baselineVolume, sessionMuted) *
              (i.toFloat() / steps.toFloat())
          delay(stepMs)
        }
        player.volume = resolveEffectiveTargetVolume(baselineVolume, sessionMuted)
      }
  }

  override fun append(handle: Any, items: List<MusicFlowItem>) {
    if (!ownsQueue(handle)) return
    service.addToQueue(items.map { it.song.toMediaItem() })
  }

  override fun setPauseAtEnd(handle: Any, pause: Boolean) {
    if (handle is Queue) service.setPauseAtEndOfItems(handle, pause)
  }

  override fun clearPauseAtEnd() {
    val active = service.activeQueue.value
    service.setPauseAtEndOfItems(active, false)
  }

  override fun snapshot(): Any? = service.snapshotQueue()

  override fun restore(snapshot: Any, playWhenReady: Boolean) {
    if (snapshot is MusicService.QueueSnapshot)
      service.restoreQueueSnapshot(snapshot, playWhenReady)
  }

  override fun isPlaying(): Boolean = connection.isPlaying.value

  private companion object {
    const val SWIPE_FADE_DURATION_MS = 150L
    const val LOOP_FADE_DURATION_MS = 250L
  }
}
