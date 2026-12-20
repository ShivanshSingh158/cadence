package com.oshostream.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPriorityGateTest {

  private class FakeClock(var nowMs: Long = 10_000L) {
    operator fun invoke(): Long = nowMs

    fun advance(deltaMs: Long) {
      nowMs += deltaMs
    }
  }

  @Test
  fun streamingAudio_followsAudibleThenSteadyBHysteresisThenSteadyC() {
    val clock = FakeClock()
    val gate = PlaybackPriorityGate(clockMs = clock::invoke)

    assertTrue(gate.canRunSpeculativePrewarm())
    assertEquals(PlaybackPriorityGate.PlaybackPhase.IDLE, gate.phaseFlow.value)

    gate.beginGeneration(
      generation = 1L,
      episodeSlug = "ytv:abc",
      isLocalOrHeadCached = false,
      requireVideoFrame = false,
      startPositionMs = 0L,
    )
    assertEquals(PlaybackPriorityGate.PlaybackPhase.RESOLVING, gate.phaseFlow.value)
    assertFalse(gate.canRunSpeculativePrewarm())
    assertFalse(gate.canRunWaveA(1L))
    assertFalse(gate.canRunWaveB(1L))
    assertFalse(gate.canRunWaveC(1L))

    gate.markPreparing(1L)
    assertEquals(PlaybackPriorityGate.PlaybackPhase.PREPARING, gate.phaseFlow.value)
    assertFalse(gate.canRunSpeculativePrewarm())

    // STATE_READY + isPlaying, but 0ms advance and <1.2s buffered -> still waiting for sound
    gate.onPlaybackStateReady(
      generation = 1L,
      isPlaying = true,
      playWhenReady = true,
      bufferedAheadMs = 400L,
    )
    assertFalse(gate.canRunWaveA(1L))
    assertFalse(gate.canRunWaveB(1L))

    // Audible advance (>=120ms) opens Wave A immediately (phase = AUDIBLE)
    gate.onProgressSample(
      generation = 1L,
      positionMs = 180L,
      bufferedAheadMs = 1_200L,
      isPlaying = true,
    )
    assertTrue(gate.canRunWaveA(1L))
    assertEquals("stream_audible_advance", gate.state.confirmReason)
    assertEquals(PlaybackPriorityGate.PlaybackPhase.AUDIBLE, gate.phaseFlow.value)
    assertFalse(gate.canRunWaveB(1L))
    assertFalse(gate.canRunWaveC(1L))

    // Even if buffer jumps to 5s immediately, Wave B waits for >=600ms post-audible hysteresis
    gate.onProgressSample(
      generation = 1L,
      positionMs = 250L,
      bufferedAheadMs = 5_000L,
      isPlaying = true,
    )
    assertFalse(gate.canRunWaveB(1L))
    assertEquals(PlaybackPriorityGate.PlaybackPhase.AUDIBLE, gate.phaseFlow.value)

    // After hysteresis elapses, STEADY_B opens while STEADY_C still waits for >=10s buffer
    clock.advance(PlaybackPriorityGate.WAVE_B_HYSTERESIS_MS + 10L)
    assertTrue(gate.canRunWaveB(1L))
    assertEquals(PlaybackPriorityGate.PlaybackPhase.STEADY_B, gate.phaseFlow.value)
    assertFalse(gate.canRunWaveC(1L))
    assertFalse(gate.canRunSpeculativePrewarm())

    // 10s+ buffer opens STEADY_C and allows speculative prewarms again
    gate.onProgressSample(
      generation = 1L,
      positionMs = 2_400L,
      bufferedAheadMs = 10_500L,
      isPlaying = true,
    )
    assertTrue(gate.canRunWaveC(1L))
    assertEquals(PlaybackPriorityGate.PlaybackPhase.STEADY_C, gate.phaseFlow.value)
    assertTrue(gate.canRunSpeculativePrewarm())
  }

  @Test
  fun videoMode_audioFirstDoesNotBlockAudibleOrWaveAOnFirstVideoFrame() {
    val clock = FakeClock()
    val gate = PlaybackPriorityGate(clockMs = clock::invoke)

    gate.beginGeneration(
      generation = 2L,
      episodeSlug = "ytv:vid1",
      isLocalOrHeadCached = false,
      requireVideoFrame = true,
      startPositionMs = 0L,
    )

    gate.onPlaybackStateReady(
      generation = 2L,
      isPlaying = true,
      playWhenReady = true,
      bufferedAheadMs = 1_500L,
    )
    // Audio is already flowing healthy -> AUDIBLE unlocks immediately without waiting on video GOP!
    assertTrue(gate.canRunWaveA(2L))
    assertEquals(PlaybackPriorityGate.PlaybackPhase.AUDIBLE, gate.phaseFlow.value)
    assertFalse(gate.state.videoFirstFrameRendered)

    // When video frame renders later, phase advances cleanly to VIDEO_FIRST_FRAME
    gate.onVideoFirstFrameRendered("ytv:vid1")
    assertTrue(gate.state.videoFirstFrameRendered)
    assertEquals(PlaybackPriorityGate.PlaybackPhase.VIDEO_FIRST_FRAME, gate.phaseFlow.value)
  }

  @Test
  fun localOrCachedAudio_confirmsAllWavesImmediatelyOnReadyPlaying() {
    val clock = FakeClock()
    val gate = PlaybackPriorityGate(clockMs = clock::invoke)

    gate.beginGeneration(
      generation = 4L,
      episodeSlug = "osho:1",
      isLocalOrHeadCached = true,
      requireVideoFrame = false,
      startPositionMs = 5_000L,
    )
    assertFalse(gate.canRunWaveA(4L))

    gate.onPlaybackStateReady(
      generation = 4L,
      isPlaying = true,
      playWhenReady = true,
      bufferedAheadMs = 200L,
    )
    assertTrue(gate.canRunWaveA(4L))
    assertTrue(gate.canRunWaveB(4L))
    assertTrue(gate.canRunWaveC(4L))
    assertTrue(gate.canRunSpeculativePrewarm())
    assertEquals("local_or_cached", gate.state.confirmReason)
  }

  @Test
  fun rapidGenerationSwitch_invalidatesOldGenerationAndClearsBypasses() {
    val clock = FakeClock()
    val gate = PlaybackPriorityGate(clockMs = clock::invoke)

    gate.beginGeneration(10L, "ytv:first", isLocalOrHeadCached = true, requireVideoFrame = false, 0L)
    gate.bypassFeature(PlaybackPriorityGate.FEATURE_TRANSCRIPT, 10L)
    gate.onPlaybackStateReady(10L, isPlaying = true, playWhenReady = true, bufferedAheadMs = 1_000L)
    assertTrue(gate.canRunWaveA(10L))
    assertTrue(gate.state.isFeatureBypassed(PlaybackPriorityGate.FEATURE_TRANSCRIPT))

    // User rapidly skips to episode 11
    gate.beginGeneration(11L, "ytv:second", isLocalOrHeadCached = false, requireVideoFrame = false, 0L)
    assertFalse(gate.canRunWaveA(10L))
    assertFalse(gate.canRunWaveB(10L))
    assertFalse(gate.canRunWaveC(10L))
    assertFalse(gate.canRunWaveA(11L))
    assertFalse(gate.state.isFeatureBypassed(PlaybackPriorityGate.FEATURE_TRANSCRIPT))
    assertFalse(gate.canRunSpeculativePrewarm())
  }

  @Test
  fun pausedReadySettle_allowsLightweightWaveAWithoutUnblockingHeavyWaveBC() {
    val clock = FakeClock()
    val gate = PlaybackPriorityGate(clockMs = clock::invoke)

    gate.beginGeneration(20L, "ytv:paused", isLocalOrHeadCached = false, requireVideoFrame = false, 0L)
    gate.onPlaybackStateReady(
      generation = 20L,
      isPlaying = false,
      playWhenReady = false,
      bufferedAheadMs = 1_800L,
    )
    assertFalse(gate.canRunWaveA(20L))

    clock.advance(PlaybackPriorityGate.PAUSED_METADATA_SETTLE_MS + 50L)
    assertTrue(gate.canRunWaveA(20L))
    assertFalse(gate.canRunWaveB(20L))
    assertFalse(gate.canRunWaveC(20L))
  }

  @Test
  fun rebuffering_suppressesWaveBAndWaveC() {
    val clock = FakeClock()
    val gate = PlaybackPriorityGate(clockMs = clock::invoke)

    gate.beginGeneration(30L, "ytv:rebuf", isLocalOrHeadCached = false, requireVideoFrame = false, 0L)
    gate.onPlaybackStateReady(30L, isPlaying = true, playWhenReady = true, bufferedAheadMs = 11_000L)
    clock.advance(PlaybackPriorityGate.WAVE_B_HYSTERESIS_MS + 10L)
    assertTrue(gate.canRunWaveB(30L))
    assertTrue(gate.canRunWaveC(30L))

    gate.onBufferingChanged(30L, isBuffering = true)
    assertFalse(gate.canRunWaveB(30L))
    assertFalse(gate.canRunWaveC(30L))
    assertFalse(gate.canRunSpeculativePrewarm())
  }
}
