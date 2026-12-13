package com.oshostream.app.data.remote

import com.oshostream.app.data.model.SyncLine
import com.oshostream.app.ui.components.resolveSingleLineLiveCaption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptParserTest {

    @Test
    fun parseWebVtt_stripsTagsDeduplicatesAndParsesHours() {
        val sampleVtt = """
            WEBVTT

            00:00:01.000 --> 00:00:03.500
            <c>Meditation</c> begins with awareness.

            00:00:03.600 --> 00:00:06.000
            Meditation begins with awareness.

            01:02:03.500 --> 01:02:07.000
            Love &amp; silence go together.
        """.trimIndent()

        val lines = TranscriptRepository.parseWebVtt(sampleVtt)
        assertEquals(2, lines.size)
        assertEquals("Meditation begins with awareness.", lines[0].text)
        assertEquals(1_000L, lines[0].startMs)
        assertEquals("Love & silence go together.", lines[1].text)
        assertEquals(3_723_500L, lines[1].startMs)
    }

    @Test
    fun parseWebVtt_stripsRollingYouTubeOverlapAndSplitsLongCuesSingleLine() {
        val rollingVtt = """
            WEBVTT

            00:00:01.000 --> 00:00:03.000
            suddenly runs up to a horse.

            00:00:03.000 --> 00:00:03.010
            suddenly runs up to a horse.

            00:00:03.010 --> 00:00:07.000
            suddenly runs up to a horse.
            He embraces it and then, bursting into tears cleanly.
        """.trimIndent()

        val lines = TranscriptRepository.parseWebVtt(rollingVtt)
        assertTrue(lines.size >= 2)
        assertTrue(lines.all { it.text.length <= 42 })
        val combined = lines.joinToString(" ") { it.text }
        assertEquals(1, Regex("suddenly runs up to a horse").findAll(combined).count())
    }

    @Test
    fun resolveSingleLineLiveCaption_splitsLongCueByTimestampAndHidesOutsideBounds() {
        val longLine = SyncLine(
            text = "suddenly runs up to a horse. He embraces it and then, bursting into tears.",
            startMs = 2_000L,
            endMs = 10_000L
        )
        val lines = listOf(longLine)

        assertNull(resolveSingleLineLiveCaption(lines, 500L, maxChars = 34))

        val early = resolveSingleLineLiveCaption(lines, 2_300L, maxChars = 34)
        val late = resolveSingleLineLiveCaption(lines, 9_200L, maxChars = 34)
        assertTrue(!early.isNullOrBlank() && early.length <= 34)
        assertTrue(!late.isNullOrBlank() && late.length <= 34)
        assertFalse(early == late)

        assertNull(resolveSingleLineLiveCaption(lines, 13_000L, maxChars = 34))
    }

    @Test
    fun buildUniversalTranscript_splitsHindiAndEnglishWithIntroOffset() {
        val text = "ध्यान क्या है।Awareness is the key. Let go cleanly!"
        val result = TranscriptRepository.buildUniversalTranscript("test-slug", text, 600_000L)

        assertFalse(result.isWordAligned)
        assertEquals("test-slug", result.episodeSlug)
        assertTrue(result.lines.isNotEmpty())
        assertEquals(25_000L, result.lines.first().startMs)
    }
}
