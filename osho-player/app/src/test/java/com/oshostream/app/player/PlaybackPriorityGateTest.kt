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
  fun streamingAudio_staysBlockedUntilReadyAndAudibleProgress() {
    val clock = FakeClock()
    val gate = PlaybackPriorityGate(clockMs = clock::invoke)

    gate.beginGeneration(
      generation = 1L,
      episodeSlug = "ytv:abc",
      isLocalOrHeadCached = false,
      requireVideoFrame = false,
      startPositionMs = 0L,
    )

    // Before ExoPlayer reaches STATE_READY, all waves stay blocked
    assertFalse(gate.canRunWaveA(1L))
    assertFalse(gate.canRunWaveB(1L))
    assertFalse(gate.canRunWaveC(1L))

    // STATE_READY + isPlaying, but 0ms advance and <1.5s buffered -> still waiting for sound
    gate.onPlaybackStateReady(
      generation = 1L,
      isPlaying = true,
      playWhenReady = true,
      bufferedAheadMs = 400L,
    )
    assertFalse(gate.canRunWaveA(1L))
    assertFalse(gate.canRunWaveB(1L))

    // Audible advance (>=150ms) opens Wave A immediately, while Wave B waits for 3s buffer
    gate.onProgressSample(
      generation = 1L,
      positionMs = 180L,
      bufferedAheadMs = 1_200L,
      isPlaying = true,
    )
    assertTrue(gate.canRunWaveA(1L))
    assertEquals("stream_audible_advance", gate.state.confirmReason)
    assertFalse(gate.canRunWaveB(1L))
    assertFalse(gate.canRunWaveC(1L))

    // 3s buffer ahead opens Wave B; 8s buffer ahead opens Wave C
    gate.onProgressSample(
      generation = 1L,
      positionMs = 900L,
      bufferedAheadMs = 3_200L,
      isPlaying = true,
    )
    assertTrue(gate.canRunWaveB(1L))
    assertFalse(gate.canRunWaveC(1L))

    gate.onProgressSample(
      generation = 1L,
      positionMs = 2_400L,
      bufferedAheadMs = 8_500L,
      isPlaying = true,
    )
    assertTrue(gate.canRunWaveC(1L))
  }

  @Test
  fun videoMode_waitsForFirstFrameRenderedBeforeOpeningWaveA() {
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
      bufferedAheadMs = 2_000L,
    )
    // Audio buffer is healthy, but first video frame hasn't rendered yet -> stays blocked
    assertFalse(gate.canRunWaveA(2L))

    // First video frame rendered -> opens immediately
    gate.onVideoFirstFrameRendered("ytv:vid1")
    assertTrue(gate.canRunWaveA(2L))
    assertEquals("stream_video_first_frame", gate.state.confirmReason)
  }

  @Test
  fun videoMode_fallsBackAfterFrameTimeoutIfSurfaceDetached() {
    val clock = FakeClock()
    val gate = PlaybackPriorityGate(clockMs = clock::invoke)

    gate.beginGeneration(
      generation = 3L,
      episodeSlug = "ytv:mini_vid",
      isLocalOrHeadCached = false,
      requireVideoFrame = true,
      startPositionMs = 0L,
    )
    gate.onPlaybackStateReady(
      generation = 3L,
      isPlaying = true,
      playWhenReady = true,
      bufferedAheadMs = 2_500L,
    )
    assertFalse(gate.canRunWaveA(3L))

    clock.advance(PlaybackPriorityGate.VIDEO_FRAME_WAIT_TIMEOUT_MS + 100L)
    assertTrue(gate.canRunWaveA(3L))
    assertEquals("stream_audio_ready_video_timeout", gate.state.confirmReason)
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
    gate.onPlaybackStateReady(30L, isPlaying = true, playWhenReady = true, bufferedAheadMs = 9_000L)
    assertTrue(gate.canRunWaveB(30L))
    assertTrue(gate.canRunWaveC(30L))

    gate.onBufferingChanged(30L, isBuffering = true)
    assertFalse(gate.canRunWaveB(30L))
    assertFalse(gate.canRunWaveC(30L))
  }
}
