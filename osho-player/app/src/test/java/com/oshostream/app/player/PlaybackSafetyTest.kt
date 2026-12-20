package com.oshostream.app.player

import com.oshostream.app.data.remote.TranscriptRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSafetyTest {

  @Test
  fun voiceClarityEngineCountsFramesAccuratelyPerBufferMonoAndStereo() {
    val engine = VoiceClarityEngine()
    engine.configure(
      sampleRate = 48_000,
      channels = 2,
      preset = ClarityPreset.NATURAL_WARMTH,
    )

    val stereoBufferFrames = 512
    for (i in 0 until stereoBufferFrames) {
      engine.processStereo(0.1f, -0.1f, isLastInBuffer = (i == stereoBufferFrames - 1))
    }
    assertEquals(
      stereoBufferFrames.toLong(),
      engine.telemetry(ClarityPreset.NATURAL_WARMTH, isFloatInput = true).processedFrames,
    )

    val monoBufferFrames = 256
    for (i in 0 until monoBufferFrames) {
      engine.processMonoFrame(0.05f, isLastInBuffer = (i == monoBufferFrames - 1))
    }
    assertEquals(
      (stereoBufferFrames + monoBufferFrames).toLong(),
      engine.telemetry(ClarityPreset.NATURAL_WARMTH, isFloatInput = true).processedFrames,
    )
  }

  @Test
  fun transcriptParseWebVttDeduplicatesRollingCuesAndPreservesWordOrder() {
    val vtt =
      """
      WEBVTT

      00:00:01.000 --> 00:00:03.000
      Hello <00:00:01.500>world <00:00:02.000>today

      00:00:03.000 --> 00:00:05.000
      Hello world today
      new <00:00:03.500>spoken <00:00:04.200>line
      """.trimIndent()

    val lines = TranscriptRepository.parseWebVtt(vtt)
    assertTrue("Expected non-empty parsed VTT lines", lines.isNotEmpty())
    val combined = lines.joinToString(" ") { it.text }.lowercase()
    assertTrue(combined.contains("hello world today"))
    assertTrue(combined.contains("new spoken line"))
    val helloCount = combined.split("hello").size - 1
    assertEquals("Rolling cue prefix should not duplicate", 1, helloCount)
  }

  @Test
  fun parseWebVttHandlesClauseBoundariesWithoutAllocatingErrors() {
    val vtt =
      """
      WEBVTT

      00:00:00.000 --> 00:00:06.000
      This is a longer sentence, with punctuation; and more words! Finally another sentence.
      """.trimIndent()

    val lines = TranscriptRepository.parseWebVtt(vtt)
    assertTrue("Expected chunked lines for long cue", lines.size >= 2)
    assertTrue(lines.all { it.endMs >= it.startMs })
  }

  @Test
  fun voiceClarityEngineResetStateFlushesPendingFramesWithoutDoubleCounting() {
    val engine = VoiceClarityEngine()
    engine.configure(
      sampleRate = 48_000,
      channels = 2,
      preset = ClarityPreset.NATURAL_WARMTH,
    )

    repeat(100) { engine.processStereo(0.1f, -0.1f, isLastInBuffer = false) }
    engine.resetState()
    assertEquals(
      100L,
      engine.telemetry(ClarityPreset.NATURAL_WARMTH, isFloatInput = true).processedFrames,
    )

    repeat(20) { i -> engine.processStereo(0.1f, -0.1f, isLastInBuffer = (i == 19)) }
    assertEquals(
      120L,
      engine.telemetry(ClarityPreset.NATURAL_WARMTH, isFloatInput = true).processedFrames,
    )
  }
}
