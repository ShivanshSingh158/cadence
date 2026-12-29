package echo.music.iad1tya.musicflow

/** The narrow slice of the shared player Music Flow is allowed to drive. */
interface MusicFlowPlayer {
  fun currentMediaId(): String?

  fun queueMediaIds(): List<String>

  fun ownsQueue(handle: Any): Boolean

  fun isAnyFlowQueueActive(): Boolean

  fun takeoverBlock(): TakeoverBlock?

  fun seekTo(queueIndex: Int, playWhenReady: Boolean)

  fun startQueue(items: List<MusicFlowItem>, startIndex: Int, playWhenReady: Boolean): Any

  fun append(handle: Any, items: List<MusicFlowItem>)

  fun setPauseAtEnd(handle: Any, pause: Boolean)

  fun clearPauseAtEnd()

  fun snapshot(): Any?

  fun restore(snapshot: Any, playWhenReady: Boolean)

  fun isPlaying(): Boolean
}

/**
 * Turns settled-page selections into commands on the single shared player. Requests carry a
 * monotonically increasing id; anything older than the newest request is dropped so a burst of
 * swipes can only ever command the final destination.
 */
class MusicFlowCoordinator(
  private val session: MusicFlowSession,
  private val player: MusicFlowPlayer,
) {
  private var latestRequestId = 0L

  fun nextRequestId(): Long = ++latestRequestId

  fun ownsPlayback(): Boolean = session.queueHandle?.let(player::ownsQueue) == true

  fun select(
    requestId: Long,
    songId: String,
    playWhenReady: Boolean,
    autoNext: Boolean,
  ): MusicFlowPlaybackStatus {
    if (requestId < latestRequestId) return MusicFlowPlaybackStatus.Switching
    if (player.currentMediaId() == songId && ownsPlayback()) return MusicFlowPlaybackStatus.Synced

    val handle = session.queueHandle
    if (handle != null && player.ownsQueue(handle)) {
      val queueIndex = player.queueMediaIds().indexOf(songId)
      if (queueIndex >= 0) {
        player.seekTo(queueIndex, playWhenReady)
        return MusicFlowPlaybackStatus.Switching
      }
    }

    return claimOwnershipInternal(songId, playWhenReady, autoNext)
  }

  /**
   * Immediately claims playback ownership for the Music Flow queue — even when the shared player
   * is already playing [songId] from a different queue. Saves the previous queue snapshot first so
   * the user can restore it anytime from the 3-dot menu.
   */
  fun claimOwnership(
    songId: String,
    playWhenReady: Boolean,
    autoNext: Boolean,
  ): MusicFlowPlaybackStatus {
    if (ownsPlayback() && player.currentMediaId() == songId) {
      return MusicFlowPlaybackStatus.Synced
    }
    return claimOwnershipInternal(songId, playWhenReady, autoNext)
  }

  private fun claimOwnershipInternal(
    songId: String,
    playWhenReady: Boolean,
    autoNext: Boolean,
  ): MusicFlowPlaybackStatus {
    player.takeoverBlock()?.let {
      return MusicFlowPlaybackStatus.Blocked(it)
    }

    val items = session.state.value.items
    val startIndex = items.indexOfFirst { it.songId == songId }
    if (startIndex < 0) return MusicFlowPlaybackStatus.Idle

    if (!player.isAnyFlowQueueActive()) {
      session.queueSnapshot = player.snapshot()
    }
    val newHandle = player.startQueue(items, startIndex, playWhenReady)
    session.queueHandle = newHandle
    player.setPauseAtEnd(newHandle, !autoNext)
    return if (player.currentMediaId() == songId) {
      MusicFlowPlaybackStatus.Synced
    } else {
      MusicFlowPlaybackStatus.Switching
    }
  }

  fun applyAutoNext(autoNext: Boolean) {
    session.queueHandle?.takeIf(player::ownsQueue)?.let { player.setPauseAtEnd(it, !autoNext) }
  }

  fun clearPauseAtEnd() {
    player.clearPauseAtEnd()
  }

  fun appendIfOwned(items: List<MusicFlowItem>) {
    if (items.isEmpty()) return
    session.queueHandle?.takeIf(player::ownsQueue)?.let { player.append(it, items) }
  }

  fun canRestorePreviousQueue(): Boolean = session.queueSnapshot != null && ownsPlayback()

  /** Restores the queue that was playing before Flow took over, only while Flow still owns it. */
  fun restorePreviousQueue(): Boolean {
    val snapshot = session.queueSnapshot ?: return false
    if (!ownsPlayback()) {
      session.queueSnapshot = null
      return false
    }
    player.restore(snapshot, player.isPlaying())
    session.queueSnapshot = null
    session.queueHandle = null
    return true
  }

  /**
   * Drops the snapshot once another source (playlist, radio, cast, Listen Together) replaced the
   * Flow queue.
   */
  fun invalidateIfSuperseded() {
    val handle = session.queueHandle ?: return
    if (!player.ownsQueue(handle)) {
      session.queueHandle = null
      session.queueSnapshot = null
    }
  }
}
