package echo.music.iad1tya.podcast

import com.music.innertube.models.SongItem
import echo.music.iad1tya.extensions.toMediaItem
import echo.music.iad1tya.playback.queues.PlaybackContext
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.player.podcast.PodcastMediaMode
import echo.music.iad1tya.ui.player.podcast.PodcastVideoSession
import echo.music.iad1tya.utils.PodcastProgress

/**
 * Single authoritative episode launch contract shared across Hero cards, Episode Options Sheet,
 * `New from Following`, carousels, `Continue listening`, `Show all` dialog, and Episode Details.
 *
 * Guarantees:
 * - Strict `AUDIO` vs `VIDEO` mode enforcement (tapping `Play audio` never mounts video!)
 * - Never lets a short muted preview clobber a deeper saved resume point
 * - Restarts at `0L` when `finished == true` or `fraction >= 0.95f`
 * - Expands the full player consistently (`expandPlayer = true`)
 * - Same episode already loaded resumes/expands cleanly instead of restarting from `0`
 */
object PodcastPlayerLauncher {
  internal fun computeResumePositionMs(
    previewPositionMs: Long,
    savedPositionMs: Long,
    durationMs: Long,
    finished: Boolean,
  ): Long {
    if (finished) return 0L
    val best = maxOf(previewPositionMs.coerceAtLeast(0L), savedPositionMs.coerceAtLeast(0L))
    if (durationMs > 0L && best.toFloat() / durationMs.toFloat() >= 0.95f) return 0L
    return best
  }

  fun openEpisode(
    playerConnection: PlayerConnection?,
    item: SongItem,
    mode: PodcastMediaMode = PodcastMediaMode.VIDEO,
    queueItems: List<SongItem> = listOf(item),
    queueTitle: String = item.title,
    autoplayController: PodcastFeedAutoplayController? = null,
    startPositionOverrideMs: Long? = null,
    showBrowseId: String? = null,
    showTitle: String? = null,
    isOfflineDownloadedAudioOnly: Boolean = false,
  ) {
    if (playerConnection == null) return
    val handoff = autoplayController?.handoffSnapshot(item.id)
    val previewPos = handoff?.positionMs ?: 0L
    // Re-seed cached bundle immediately so InlinePodcastVideoSurface hits 0 ms resolve.
    handoff?.formatBundle?.let { VideoStreamCache.putFormatBundle(it) }
    autoplayController?.stop()

    // Respect offline audio-only downloads cleanly even under always-open-VIDEO contract.
    val effectiveMode =
      if (isOfflineDownloadedAudioOnly && echo.music.iad1tya.utils.OfflineModeController.isEffectivelyOffline.value) {
        PodcastMediaMode.AUDIO
      } else {
        mode
      }

    val saved = PodcastProgress.get(item.id)
    val durationMs =
      saved?.durationMs?.takeIf { it > 0L }
        ?: (item.duration ?: 0) * 1000L
    val resolvedStartPos =
      startPositionOverrideMs?.coerceAtLeast(0L)
        ?: computeResumePositionMs(
          previewPositionMs = previewPos,
          savedPositionMs = saved?.positionMs ?: 0L,
          durationMs = durationMs,
          finished = saved?.finished == true,
        )

    val cachedChannel = VerifiedChannelResolver.getCached(item.id)
    val effectiveShowName =
      showTitle?.takeIf { it.isNotBlank() }
        ?: cachedChannel?.cleanName
        ?: item.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() }
    val effectiveChannelId =
      showBrowseId?.takeIf { it.isNotBlank() }
        ?: cachedChannel?.channelId
        ?: item.artists.firstOrNull()?.id

    // Same episode already loaded: switch mode directly (no stale pendingSeedVideoId left armed!)
    // and preserve playback position while expanding the full player.
    val currentId = playerConnection.mediaMetadata.value?.id
    if (currentId == item.id && startPositionOverrideMs == null) {
      val st = PodcastVideoSession.state
      st.mode = effectiveMode
      if (effectiveMode == PodcastMediaMode.AUDIO) {
        st.isFirstFrameReady = false
        st.isManualFullscreen = false
      }
      if (!effectiveShowName.isNullOrBlank()) st.showNameOverride = effectiveShowName
      if (!effectiveChannelId.isNullOrBlank()) st.showChannelId = effectiveChannelId
      if (!cachedChannel?.avatarUrl.isNullOrBlank()) st.showAvatarUrl = cachedChannel?.avatarUrl
      playerConnection.service.player.play()
      playerConnection.onPlayQueueExpandRequested?.invoke()
      return
    }

    PodcastVideoSession.state.seedForLaunch(
      videoId = item.id,
      mode = effectiveMode,
      showName = effectiveShowName,
      showChannelId = effectiveChannelId,
      showAvatarUrl = cachedChannel?.avatarUrl,
    )

    val safeQueue = queueItems.ifEmpty { listOf(item) }
    val startIdx = safeQueue.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
    playerConnection.playQueue(
      queue =
        ListQueue(
          title = queueTitle,
          items = safeQueue.map { it.toMediaMetadata().toMediaItem() },
          startIndex = startIdx,
          position = resolvedStartPos,
          playbackContext =
            PlaybackContext(
              type = PlaybackContext.TYPE_PODCAST_SHOW,
              id = effectiveChannelId?.let { PodcastIdNormalizer.canonicalKey(it) },
              title = effectiveShowName ?: item.title,
              subtitle = "Podcast",
              thumbnailUrl = item.thumbnail.ifBlank { null },
            ),
        ),
      expandPlayer = true,
    )
  }
}
