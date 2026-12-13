package com.oshostream.app

import com.oshostream.app.data.local.DownloadPhase
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.SyncLine
import com.oshostream.app.data.model.SyncedTranscript
import com.oshostream.app.data.model.TranscriptProvenance
import com.oshostream.app.data.remote.TranscriptRepository
import com.oshostream.app.ui.util.CompactSharedPlaylistPayload
import com.oshostream.app.ui.util.CompactSharedTrack
import com.oshostream.app.ui.util.ShareLinkBuilder
import com.oshostream.app.ui.viewmodel.QuoteSearchHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Part2ContractsTest {

    @Test
    fun transcriptProvenance_distinguishesVerifiedFromGeneratedNotes() {
        assertTrue(TranscriptProvenance.WORD_ALIGNED.isVerified)
        assertEquals("Transcript", TranscriptProvenance.WORD_ALIGNED.badgeLabel)

        assertTrue(TranscriptProvenance.OFFICIAL_CAPTIONS.isVerified)
        assertEquals("Official captions", TranscriptProvenance.OFFICIAL_CAPTIONS.badgeLabel)

        assertFalse(TranscriptProvenance.GENERATED_NOTES.isVerified)
        assertEquals("Generated notes", TranscriptProvenance.GENERATED_NOTES.badgeLabel)
    }

    @Test
    fun syncedTranscript_defaultsProvenanceFromAlignmentFlag() {
        val sampleLines = listOf(SyncLine(text = "Silence begins.", startMs = 1_000L, endMs = 3_000L))

        val aligned = SyncedTranscript(
            episodeSlug = "ep-aligned",
            isWordAligned = true,
            lines = sampleLines
        )
        assertEquals(TranscriptProvenance.WORD_ALIGNED, aligned.provenance)

        val unaligned = SyncedTranscript(
            episodeSlug = "ep-notes",
            isWordAligned = false,
            lines = sampleLines
        )
        assertEquals(TranscriptProvenance.GENERATED_NOTES, unaligned.provenance)
    }

    @Test
    fun buildUniversalTranscript_marksGeneratedNotesProvenance() {
        val generated = TranscriptRepository.buildUniversalTranscript(
            slug = "ep-universal",
            rawText = "Awareness is effortless. Silence speaks clearly.",
            durationMs = 300_000L
        )
        assertFalse(generated.isWordAligned)
        assertEquals(TranscriptProvenance.GENERATED_NOTES, generated.provenance)
        assertFalse(generated.provenance.isVerified)
    }

    @Test
    fun downloadPhase_coversFullLifecycleInOrder() {
        assertEquals(
            listOf(
                DownloadPhase.QUEUED,
                DownloadPhase.PREPARING,
                DownloadPhase.DOWNLOADING,
                DownloadPhase.VERIFYING,
                DownloadPhase.COMPLETE,
                DownloadPhase.FAILED
            ),
            DownloadPhase.entries
        )
    }

    @Test
    fun compactSharedPlaylistPayload_defaultsToAnonymousListenerCreator() {
        val payload = CompactSharedPlaylistPayload(
            n = "Morning Stillness",
            tr = listOf(
                CompactSharedTrack(
                    g = "ytv:abc123",
                    ss = "ser-1",
                    s = "Stillness Series",
                    t = "Just Listening",
                    d = 120_000L
                )
            )
        )
        assertEquals("Cadence Listener", payload.c)

        val episodes = ShareLinkBuilder.compactTracksToEpisodes(payload)
        assertEquals(1, episodes.size)
        assertEquals(ContentSource.YOUTUBE_VIDEO, episodes[0].sourceType)
        assertEquals("ytv:abc123", episodes[0].audioUrl)
        assertEquals("Stillness Series", episodes[0].seriesTitle)
    }

    @Test
    fun quoteSearchHit_defaultsSourceOriginToGeneratedNotes() {
        val hit = QuoteSearchHit(
            episodeSlug = "ep-1",
            seriesSlug = "ser-1",
            seriesTitle = "Series",
            episodeTitle = "Talk 1",
            quoteText = "Be silent.",
            timestampMs = 42_000L
        )
        assertEquals("GENERATED_NOTES", hit.sourceOrigin)
    }
}
