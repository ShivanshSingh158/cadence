package com.oshostream.app

import com.oshostream.app.data.local.RecommendationScoringBrain
import com.oshostream.app.data.local.TranscriptCacheEntity
import com.oshostream.app.data.local.TranscriptCacheFts
import com.oshostream.app.data.local.UnifiedInterestProfile
import com.oshostream.app.data.remote.SponsorBlockClient
import com.oshostream.app.data.remote.SponsorSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Part3ContractsTest {

    @Test
    fun sponsorBlock_normalizeAndMergeSegments_dropsInvalidAndMergesAdjacentSameCategory() {
        val raw = listOf(
            SponsorSegment(uuid = "", startMs = 0L, endMs = 5_000L, category = "sponsor"),
            SponsorSegment(uuid = "too-short", startMs = 1_000L, endMs = 1_400L, category = "sponsor"),
            SponsorSegment(uuid = "seg-a", startMs = 10_000L, endMs = 20_000L, category = "sponsor"),
            // Adjacent (< 2s gap) same category -> merges into seg-a..seg-b
            SponsorSegment(uuid = "seg-b", startMs = 21_500L, endMs = 30_000L, category = "sponsor"),
            // Overlapping different category -> remains distinct
            SponsorSegment(uuid = "seg-intro", startMs = 25_000L, endMs = 35_000L, category = "intro")
        )

        val normalized = SponsorBlockClient.normalizeAndMergeSegments(raw)
        assertEquals(2, normalized.size)
        assertEquals("seg-a", normalized[0].uuid)
        assertEquals(10_000L, normalized[0].startMs)
        assertEquals(30_000L, normalized[0].endMs)
        assertEquals("sponsor", normalized[0].category)

        assertEquals("seg-intro", normalized[1].uuid)
        assertEquals(25_000L, normalized[1].startMs)
        assertEquals(35_000L, normalized[1].endMs)
    }

    @Test
    fun recommendationReasons_doNotContainInternalTierOrCacheJargon() {
        val profile = UnifiedInterestProfile(
            themeScores = emptyMap(),
            normalizedThemes = emptyMap(),
            topThemes = emptyList(),
            hindiRatio = 0f,
            recentSearchQueries = emptyList(),
            dislikedCreators = emptySet(),
            preferredSeriesLength = 10.0,
            timeBucket = 1
        )
        val reason = RecommendationScoringBrain.explainPickReason(
            title = "Quiet Breath & Stillness",
            creator = "Think School",
            durationMs = 900_000L,
            profile = profile
        )
        assertFalse(reason.contains("Tier 0", ignoreCase = true))
        assertFalse(reason.contains("Audited", ignoreCase = true))
        assertFalse(reason.contains("Curated from cache", ignoreCase = true))
        assertTrue(reason.contains("Curated channel") || reason.contains("Spoken podcast"))
    }

    @Test
    fun transcriptFtsEntity_mirrorsVerifiedSearchFields() {
        val entity = TranscriptCacheEntity(
            episodeSlug = "ytv:sample",
            episodeTitle = "Philosophy & Silence",
            seriesSlug = "ytch:test",
            seriesTitle = "Lectures",
            fullText = "Silence begins when noise ends.",
            linesJson = "[]",
            isWordAligned = false,
            sourceOrigin = "OFFICIAL_CAPTIONS"
        )
        val fts = TranscriptCacheFts(
            episodeTitle = entity.episodeTitle,
            seriesTitle = entity.seriesTitle,
            fullText = entity.fullText
        )
        assertEquals("Philosophy & Silence", fts.episodeTitle)
        assertEquals("Lectures", fts.seriesTitle)
        assertTrue(fts.fullText.contains("Silence begins"))
    }
}
