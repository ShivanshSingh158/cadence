package com.oshostream.app.player

/**
 * Pure state machine implementing Spotify-style Audio/Video-First startup gating.
 *
 * Non-essential enrichment (SponsorBlock, About/Chapters, Heatmap/Storyboard, Transcripts, Live
 * Recommendations, Next-Track Prefetch, Chapter Packet Warming, Wi-Fi Auto-Download) waits until
 * the active [generation] proves that real audio/video playback is underway rather than relying on
 * arbitrary fixed wall-clock timers.
 *
 * Explicit user gestures ("transcript", "about", "chapters", "queue", "storyboard") can register
 * an on-demand bypass for that specific feature without unblocking unrelated speculative traffic.
 */
class PlaybackPriorityGate(
  private val clockMs: () -> Long = { System.currentTimeMillis() },
) {

  companion object {
    const val FEATURE_TRANSCRIPT = "transcript"
    const val FEATURE_ABOUT = "about"
    const val FEATURE_CHAPTERS = "chapters"
    const val FEATURE_QUEUE = "queue"
    const val FEATURE_STORYBOARD = "storyboard"

    /** Minimum audible advance or buffer ahead required to confirm streaming audio startup. */
    const val AUDIO_CONFIRM_MIN_ADVANCE_MS = 150L
    const val AUDIO_CONFIRM_MIN_BUFFER_MS = 1_500L

    /** Safety ceiling after STATE_READY if Video surface is detached (e.g. minimized player). */
    const val VIDEO_FRAME_WAIT_TIMEOUT_MS = 4_000L

    /** Pause-while-ready grace window allowing lightweight Wave A metadata without Wave C load. */
    const val PAUSED_METADATA_SETTLE_MS = 800L

    /** Minimum healthy ahead-buffer thresholds before firing Wave B (network UI) & Wave C (bulk). */
    const val WAVE_B_MIN_BUFFER_MS = 3_000L
    const val WAVE_C_MIN_BUFFER_MS = 8_000L
  }

  data class State(
    val generation: Long = 0L,
    val episodeSlug: String = "",
    val isLocalOrHeadCached: Boolean = false,
    val requireVideoFrame: Boolean = false,
    val startPositionMs: Long = 0L,
    val preparedReady: Boolean = false,
    val preparedAtMs: Long = 0L,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = true,
    val isBuffering: Boolean = false,
    val latestPositionMs: Long = 0L,
    val bufferedAheadMs: Long = 0L,
    val videoFirstFrameRendered: Boolean = false,
    val playbackConfirmed: Boolean = false,
    val confirmedAtMs: Long = 0L,
    val confirmReason: String? = null,
    val bypassedFeatures: Set<String> = emptySet(),
  ) {
    /**
     * True when playback is healthy enough for Wave B (auto-transcript / live Up Next / pagination).
     */
    val isWaveBReady: Boolean
      get() =
        playbackConfirmed &&
          isPlaying &&
          !isBuffering &&
          (isLocalOrHeadCached || bufferedAheadMs >= WAVE_B_MIN_BUFFER_MS)

    /**
     * True when playback buffer has generous headroom for Wave C (speculative prewarm / Wi-Fi DL).
     */
    val isWaveCReady: Boolean
      get() =
        playbackConfirmed &&
          isPlaying &&
          !isBuffering &&
          (isLocalOrHeadCached || bufferedAheadMs >= WAVE_C_MIN_BUFFER_MS)

    fun isFeatureBypassed(feature: String): Boolean = feature in bypassedFeatures
  }

  @Volatile private var _state = State()
  val state: State
    get() = _state

  /** Begins tracking a brand-new playback tap/transition and clears stale bypass flags. */
  @Synchronized
  fun beginGeneration(
    generation: Long,
    episodeSlug: String,
    isLocalOrHeadCached: Boolean,
    requireVideoFrame: Boolean,
    startPositionMs: Long,
  ): State {
    _state =
      State(
        generation = generation,
        episodeSlug = episodeSlug,
        isLocalOrHeadCached = isLocalOrHeadCached,
        requireVideoFrame = requireVideoFrame,
        startPositionMs = startPositionMs.coerceAtLeast(0L),
        latestPositionMs = startPositionMs.coerceAtLeast(0L),
      )
    return _state
  }

  @Synchronized
  fun updateEpisodeMode(
    generation: Long,
    isLocalOrHeadCached: Boolean? = null,
    requireVideoFrame: Boolean? = null,
    startPositionMs: Long? = null,
  ): State {
    val cur = _state
    if (cur.generation != generation) return cur
    _state =
      evaluateConfirmation(
        cur.copy(
          isLocalOrHeadCached = isLocalOrHeadCached ?: cur.isLocalOrHeadCached,
          requireVideoFrame = requireVideoFrame ?: cur.requireVideoFrame,
          startPositionMs = startPositionMs?.coerceAtLeast(0L) ?: cur.startPositionMs,
        )
      )
    return _state
  }

  @Synchronized
  fun onPlaybackStateReady(
    generation: Long,
    isPlaying: Boolean,
    playWhenReady: Boolean,
    bufferedAheadMs: Long,
  ): State {
    val cur = _state
    if (cur.generation != generation) return cur
    val now = clockMs()
    _state =
      evaluateConfirmation(
        cur.copy(
          preparedReady = true,
          preparedAtMs = if (cur.preparedAtMs > 0L) cur.preparedAtMs else now,
          isPlaying = isPlaying,
          playWhenReady = playWhenReady,
          isBuffering = false,
          bufferedAheadMs = bufferedAheadMs.coerceAtLeast(cur.bufferedAheadMs),
        )
      )
    return _state
  }

  @Synchronized
  fun onIsPlayingChanged(generation: Long, isPlaying: Boolean, playWhenReady: Boolean): State {
    val cur = _state
    if (cur.generation != generation) return cur
    _state =
      evaluateConfirmation(
        cur.copy(isPlaying = isPlaying, playWhenReady = playWhenReady)
      )
    return _state
  }

  @Synchronized
  fun onBufferingChanged(generation: Long, isBuffering: Boolean): State {
    val cur = _state
    if (cur.generation != generation) return cur
    _state = evaluateConfirmation(cur.copy(isBuffering = isBuffering))
    return _state
  }

  @Synchronized
  fun onProgressSample(
    generation: Long,
    positionMs: Long,
    bufferedAheadMs: Long,
    isPlaying: Boolean,
  ): State {
    val cur = _state
    if (cur.generation != generation) return cur
    _state =
      evaluateConfirmation(
        cur.copy(
          latestPositionMs = positionMs.coerceAtLeast(0L),
          bufferedAheadMs = bufferedAheadMs.coerceAtLeast(0L),
          isPlaying = isPlaying,
        )
      )
    return _state
  }

  @Synchronized
  fun onVideoFirstFrameRendered(episodeSlug: String): State {
    val cur = _state
    if (cur.episodeSlug != episodeSlug || cur.episodeSlug.isBlank()) return cur
    _state = evaluateConfirmation(cur.copy(videoFirstFrameRendered = true))
    return _state
  }

  @Synchronized
  fun bypassFeature(feature: String, generation: Long = _state.generation): State {
    val cur = _state
    if (cur.generation != generation) return cur
    _state = cur.copy(bypassedFeatures = cur.bypassedFeatures + feature)
    return _state
  }

  /**
   * Re-evaluates whether Wave A (lightweight UX metadata) is permitted either because playback
   * confirmed OR because the user explicitly paused a ready stream for [PAUSED_METADATA_SETTLE_MS].
   */
  @Synchronized
  fun canRunWaveA(generation: Long): Boolean {
    val evaluated = evaluateConfirmation(_state)
    _state = evaluated
    if (evaluated.generation != generation) return false
    if (evaluated.playbackConfirmed) return true
    if (evaluated.preparedReady && !evaluated.playWhenReady && evaluated.preparedAtMs > 0L) {
      return clockMs() - evaluated.preparedAtMs >= PAUSED_METADATA_SETTLE_MS
    }
    return false
  }

  @Synchronized
  fun canRunWaveB(generation: Long): Boolean {
    val evaluated = evaluateConfirmation(_state)
    _state = evaluated
    return evaluated.generation == generation && evaluated.isWaveBReady
  }

  @Synchronized
  fun canRunWaveC(generation: Long): Boolean {
    val evaluated = evaluateConfirmation(_state)
    _state = evaluated
    return evaluated.generation == generation && evaluated.isWaveCReady
  }

  private fun evaluateConfirmation(candidate: State): State {
    if (candidate.playbackConfirmed) return candidate
    if (!candidate.preparedReady || !candidate.isPlaying) return candidate

    val posAdvance = (candidate.latestPositionMs - candidate.startPositionMs).coerceAtLeast(0L)
    val audibleOk =
      candidate.isLocalOrHeadCached ||
        posAdvance >= AUDIO_CONFIRM_MIN_ADVANCE_MS ||
        candidate.bufferedAheadMs >= AUDIO_CONFIRM_MIN_BUFFER_MS

    if (!audibleOk) return candidate

    val now = clockMs()
    val videoOk =
      !candidate.requireVideoFrame ||
        candidate.videoFirstFrameRendered ||
        (candidate.preparedAtMs > 0L && now - candidate.preparedAtMs >= VIDEO_FRAME_WAIT_TIMEOUT_MS)

    if (!videoOk) return candidate

    val reason =
      when {
        candidate.isLocalOrHeadCached && candidate.videoFirstFrameRendered -> "local_video_frame"
        candidate.isLocalOrHeadCached -> "local_or_cached"
        candidate.videoFirstFrameRendered -> "stream_video_first_frame"
        candidate.requireVideoFrame -> "stream_audio_ready_video_timeout"
        posAdvance >= AUDIO_CONFIRM_MIN_ADVANCE_MS -> "stream_audible_advance"
        else -> "stream_audio_buffer_healthy"
      }
    return candidate.copy(
      playbackConfirmed = true,
      confirmedAtMs = now,
      confirmReason = reason,
    )
  }
}
