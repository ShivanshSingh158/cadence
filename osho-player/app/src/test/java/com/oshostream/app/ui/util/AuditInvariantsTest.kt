package com.oshostream.app.ui.util

import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.model.SyncLine
import com.oshostream.app.ui.components.findActiveLineIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditInvariantsTest {

    @Test
    fun matchesSeriesLength_enforcesNonOverlappingBoundaries() {
        assertTrue(SearchAndHomePolicies.matchesSeriesLength(1, "short"))
        assertTrue(SearchAndHomePolicies.matchesSeriesLength(10, "short"))
        assertFalse(SearchAndHomePolicies.matchesSeriesLength(11, "short"))

        assertFalse(SearchAndHomePolicies.matchesSeriesLength(10, "medium"))
        assertTrue(SearchAndHomePolicies.matchesSeriesLength(11, "medium"))
        assertTrue(SearchAndHomePolicies.matchesSeriesLength(35, "medium"))
        assertFalse(SearchAndHomePolicies.matchesSeriesLength(36, "medium"))

        assertFalse(SearchAndHomePolicies.matchesSeriesLength(35, "long"))
        assertTrue(SearchAndHomePolicies.matchesSeriesLength(36, "long"))
        assertTrue(SearchAndHomePolicies.matchesSeriesLength(91, "long"))

        assertTrue(SearchAndHomePolicies.matchesSeriesLength(0, "all"))
    }

    @Test
    fun homeFeedPolicies_distinguishUnplayedAndRuntimeBounds() {
        assertTrue(SearchAndHomePolicies.isEpisodeUnplayed(null))
        assertTrue(
            SearchAndHomePolicies.isEpisodeUnplayed(
                PlaybackProgressEntity(
                    episodeSlug = "ep1",
                    seriesSlug = "ser1",
                    seriesTitle = "Series",
                    episodeTitle = "Ep 1",
                    audioUrl = "https://cdn.example/1.mp3",
                    imageUrl = null,
                    positionMs = 10_000L,
                    durationMs = 1_800_000L,
                    isCompleted = false
                )
            )
        )
        assertFalse(
            SearchAndHomePolicies.isEpisodeUnplayed(
                PlaybackProgressEntity(
                    episodeSlug = "ep1",
                    seriesSlug = "ser1",
                    seriesTitle = "Series",
                    episodeTitle = "Ep 1",
                    audioUrl = "https://cdn.example/1.mp3",
                    imageUrl = null,
                    positionMs = 60_000L,
                    durationMs = 1_800_000L,
                    isCompleted = false
                )
            )
        )

        val progressMap = mapOf(
            "ep1" to PlaybackProgressEntity(
                episodeSlug = "ep1",
                seriesSlug = "ser_started",
                seriesTitle = "Started Series",
                episodeTitle = "Ep 1",
                audioUrl = "https://cdn.example/1.mp3",
                imageUrl = null,
                positionMs = 20_000L,
                durationMs = 1_800_000L,
                isCompleted = false
            )
        )
        assertFalse(SearchAndHomePolicies.isSeriesUnplayed("ser_started", progressMap))
        assertTrue(SearchAndHomePolicies.isSeriesUnplayed("ser_fresh", progressMap))

        assertFalse(SearchAndHomePolicies.isShortRuntime(0L))
        assertTrue(SearchAndHomePolicies.isShortRuntime(1_500_000L))
        assertFalse(SearchAndHomePolicies.isShortRuntime(1_500_001L))

        assertFalse(SearchAndHomePolicies.isDeepRuntime(2_699_999L))
        assertTrue(SearchAndHomePolicies.isDeepRuntime(2_700_000L))
    }

    @Test
    fun findActiveLineIndex_mapsFilteredTranscriptLinesAccurately() {
        val lines = listOf(
            SyncLine(startMs = 0L, endMs = 4_000L, text = "Intro silence"),
            SyncLine(startMs = 4_001L, endMs = 9_000L, text = "Compassion is awareness"),
            SyncLine(startMs = 9_001L, endMs = 14_000L, text = "Closing reflection")
        )
        val activeSourceIdx = findActiveLineIndex(lines, 6_000L)
        assertEquals(1, activeSourceIdx)

        val displayedFiltered = lines.mapIndexedNotNull { idx, line ->
            if (line.text.contains("reflection", ignoreCase = true) || line.text.contains("Compassion", ignoreCase = true)) {
                idx to line
            } else null
        }
        val visibleIdx = displayedFiltered.indexOfFirst { it.first == activeSourceIdx }
        assertEquals(0, visibleIdx)
    }

    @Test
    fun homePolicies_normalizeTitlesAndRejectGenericEntities() {
        assertEquals(
            SearchAndHomePolicies.normalizeHomeDedupKey("Meditations of Marcus Aurelius - Complete"),
            SearchAndHomePolicies.normalizeHomeDedupKey("MEDITATION MARCUS AURELIUS [Full Audiobook]")
        )
        assertEquals(
            SearchAndHomePolicies.normalizeHomeDedupKey("Vedanta Society of New York"),
            SearchAndHomePolicies.normalizeHomeDedupKey("Vedanta Society of New York - Archives")
        )
        assertTrue(SearchAndHomePolicies.isGenericFormatEntity("Poem"))
        assertTrue(SearchAndHomePolicies.isGenericFormatEntity("Audiobook"))
        assertFalse(SearchAndHomePolicies.isGenericFormatEntity("Carl Jung"))
        assertFalse(SearchAndHomePolicies.isGenericFormatEntity("Stoicism"))
    }
}
