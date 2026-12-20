package com.oshostream.app.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reactive state machine implementing Spotify-style Audio-First startup gating (v2).
 *
 * Key invariants:
 * 1. [PlaybackPhase.AUDIBLE] unlocks as soon as real audio playback starts (even when Video Mode is
 *    ON — video decoding/GOP fetch never blocks audio confirmation or Wave A zero-network tasks).
 * 2. [PlaybackPhase.STEADY_B] enforces both buffer headroom (>=4s for streaming) AND hysteresis
 *    (>=600ms after [PlaybackPhase.AUDIBLE]) so Wave A and Wave B never burst within 1ms of each
 *    other.
 * 3. [PlaybackPhase.STEADY_C] unlocks speculative prewarming / chapter warming / Wi-Fi downloads
 *    only when buffered headroom reaches >=10s.
 * 4. Callers subscribe to [phaseFlow] instead of polling with `delay(40/50/60/100)` loops.
 */
class PlaybackPriorityGate(
  private val clockMs: () -> Long = { System.currentTimeMillis() },
) {

  enum class PlaybackPhase {
    IDLE,
    RESOLVING,
    PREPARING,
    AUDIBLE,
    VIDEO_FIRST_FRAME,
    STEADY_B,
    STEADY_C,
  }

  companion object {
    const val FEATURE_TRANSCRIPT = "transcript"
    const val FEATURE_ABOUT = "about"
    const val FEATURE_CHAPTERS = "chapters"
    const val FEATURE_QUEUE = "queue"
    const val FEATURE_STORYBOARD = "storyboard"

    /** Minimum audible advance or buffer ahead required to confirm streaming audio startup. */
    const val AUDIO_CONFIRM_MIN_ADVANCE_MS = 120L
    const val AUDIO_CONFIRM_MIN_BUFFER_MS = 1_200L

    /** Pause-while-ready grace window allowing lightweight Wave A metadata without Wave B/C load. */
    const val PAUSED_METADATA_SETTLE_MS = 800L

    /** Minimum post-audible hysteresis + ahead-buffer thresholds before firing Wave B & Wave C. */
    const val WAVE_B_HYSTERESIS_MS = 600L
    const val WAVE_B_MIN_BUFFER_MS = 4_000L
    const val WAVE_C_MIN_BUFFER_MS = 10_000L
  }

  data class State(
    val generation: Long = 0L,
    val episodeSlug: String = "",
    val phase: PlaybackPhase = PlaybackPhase.IDLE,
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
    /** True when playback is healthy enough for Wave B (auto-transcript / live Up Next / `/next`). */
    val isWaveBReady: Boolean
      get() = phase == PlaybackPhase.STEADY_B || phase == PlaybackPhase.STEADY_C

    /** True when playback buffer has generous headroom for Wave C (speculative prewarm / Wi-Fi DL). */
    val isWaveCReady: Boolean
      get() = phase == PlaybackPhase.STEADY_C

    fun isFeatureBypassed(feature: String): Boolean = feature in bypassedFeatures
  }

  @Volatile private var _state = State()
  val state: State
    get() = _state

  private val _stateFlow = MutableStateFlow(State())
  val stateFlow: StateFlow<State> = _stateFlow.asStateFlow()

  private val _phaseFlow = MutableStateFlow(PlaybackPhase.IDLE)
  val phaseFlow: StateFlow<PlaybackPhase> = _phaseFlow.asStateFlow()

  private fun commit(next: State): State {
    _state = next
    _stateFlow.value = next
    if (_phaseFlow.value != next.phase) {
      _phaseFlow.value = next.phase
    }
    return next
  }

  /** Begins tracking a brand-new playback tap/transition and clears stale bypass flags. */
  @Synchronized
  fun beginGeneration(
    generation: Long,
    episodeSlug: String,
    isLocalOrHeadCached: Boolean,
    requireVideoFrame: Boolean,
    startPositionMs: Long,
  ): State {
    return commit(
      State(
        generation = generation,
        episodeSlug = episodeSlug,
        phase = PlaybackPhase.RESOLVING,
        isLocalOrHeadCached = isLocalOrHeadCached,
        requireVideoFrame = requireVideoFrame,
        startPositionMs = startPositionMs.coerceAtLeast(0L),
        latestPositionMs = startPositionMs.coerceAtLeast(0L),
      )
    )
  }

  @Synchronized
  fun markPreparing(generation: Long): State {
    val cur = _state
    if (cur.generation != generation || cur.playbackConfirmed) return cur
    return commit(cur.copy(phase = PlaybackPhase.PREPARING))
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
    return commit(
      evaluateState(
        cur.copy(
          isLocalOrHeadCached = isLocalOrHeadCached ?: cur.isLocalOrHeadCached,
          requireVideoFrame = requireVideoFrame ?: cur.requireVideoFrame,
          startPositionMs = startPositionMs?.coerceAtLeast(0L) ?: cur.startPositionMs,
        )
      )
    )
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
    return commit(
      evaluateState(
        cur.copy(
          preparedReady = true,
          preparedAtMs = if (cur.preparedAtMs > 0L) cur.preparedAtMs else now,
          isPlaying = isPlaying,
          playWhenReady = playWhenReady,
          isBuffering = false,
          bufferedAheadMs = bufferedAheadMs.coerceAtLeast(cur.bufferedAheadMs),
        )
      )
    )
  }

  @Synchronized
  fun onIsPlayingChanged(generation: Long, isPlaying: Boolean, playWhenReady: Boolean): State {
    val cur = _state
    if (cur.generation != generation) return cur
    return commit(evaluateState(cur.copy(isPlaying = isPlaying, playWhenReady = playWhenReady)))
  }

  @Synchronized
  fun onBufferingChanged(generation: Long, isBuffering: Boolean): State {
    val cur = _state
    if (cur.generation != generation) return cur
    return commit(evaluateState(cur.copy(isBuffering = isBuffering)))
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
    return commit(
      evaluateState(
        cur.copy(
          latestPositionMs = positionMs.coerceAtLeast(0L),
          bufferedAheadMs = bufferedAheadMs.coerceAtLeast(0L),
          isPlaying = isPlaying,
        )
      )
    )
  }

  @Synchronized
  fun onVideoFirstFrameRendered(episodeSlug: String): State {
    val cur = _state
    if (cur.episodeSlug != episodeSlug || cur.episodeSlug.isBlank()) return cur
    return commit(evaluateState(cur.copy(videoFirstFrameRendered = true)))
  }

  @Synchronized
  fun bypassFeature(feature: String, generation: Long = _state.generation): State {
    val cur = _state
    if (cur.generation != generation) return cur
    return commit(cur.copy(bypassedFeatures = cur.bypassedFeatures + feature))
  }

  /**
   * Re-evaluates whether Wave A (zero-network local metadata / SponsorBlock) is permitted either
   * because audio playback is confirmed OR because the user paused a ready stream long enough.
   */
  @Synchronized
  fun canRunWaveA(generation: Long): Boolean {
    val evaluated = commit(evaluateState(_state))
    if (evaluated.generation != generation) return false
    if (evaluated.playbackConfirmed) return true
    if (evaluated.preparedReady && !evaluated.playWhenReady && evaluated.preparedAtMs > 0L) {
      return clockMs() - evaluated.preparedAtMs >= PAUSED_METADATA_SETTLE_MS
    }
    return false
  }

  @Synchronized
  fun canRunWaveB(generation: Long): Boolean {
    val evaluated = commit(evaluateState(_state))
    return evaluated.generation == generation && evaluated.isWaveBReady
  }

  @Synchronized
  fun canRunWaveC(generation: Long): Boolean {
    val evaluated = commit(evaluateState(_state))
    return evaluated.generation == generation && evaluated.isWaveCReady
  }

  @Synchronized
  fun canRunSpeculativePrewarm(): Boolean {
    val cur = _state
    return cur.phase == PlaybackPhase.IDLE || cur.phase == PlaybackPhase.STEADY_C
  }

  private fun evaluateState(candidate: State): State {
    val now = clockMs()
    var next = candidate
    if (!next.playbackConfirmed && next.preparedReady && next.isPlaying) {
      val posAdvance = (next.latestPositionMs - next.startPositionMs).coerceAtLeast(0L)
      val audibleOk =
        next.isLocalOrHeadCached ||
          posAdvance >= AUDIO_CONFIRM_MIN_ADVANCE_MS ||
          next.bufferedAheadMs >= AUDIO_CONFIRM_MIN_BUFFER_MS
      if (audibleOk) {
        val reason =
          when {
            next.isLocalOrHeadCached && next.videoFirstFrameRendered -> "local_video_frame"
            next.isLocalOrHeadCached -> "local_or_cached"
            next.videoFirstFrameRendered -> "stream_video_first_frame"
            posAdvance >= AUDIO_CONFIRM_MIN_ADVANCE_MS -> "stream_audible_advance"
            else -> "stream_audio_buffer_healthy"
          }
        next = next.copy(playbackConfirmed = true, confirmedAtMs = now, confirmReason = reason)
      }
    }

    val healthyPlaying = next.playbackConfirmed && next.isPlaying && !next.isBuffering
    val elapsedSinceAudible =
      if (next.confirmedAtMs > 0L) (now - next.confirmedAtMs).coerceAtLeast(0L) else 0L
    val hysteresisMet = next.isLocalOrHeadCached || elapsedSinceAudible >= WAVE_B_HYSTERESIS_MS
    val waveBBufferMet = next.isLocalOrHeadCached || next.bufferedAheadMs >= WAVE_B_MIN_BUFFER_MS
    val waveCBufferMet = next.isLocalOrHeadCached || next.bufferedAheadMs >= WAVE_C_MIN_BUFFER_MS

    val phase =
      when {
        !next.playbackConfirmed ->
          if (next.phase == PlaybackPhase.PREPARING) PlaybackPhase.PREPARING
          else PlaybackPhase.RESOLVING
        healthyPlaying && hysteresisMet && waveCBufferMet -> PlaybackPhase.STEADY_C
        healthyPlaying && hysteresisMet && waveBBufferMet -> PlaybackPhase.STEADY_B
        next.videoFirstFrameRendered -> PlaybackPhase.VIDEO_FIRST_FRAME
        else -> PlaybackPhase.AUDIBLE
      }
    return next.copy(phase = phase)
  }
}
