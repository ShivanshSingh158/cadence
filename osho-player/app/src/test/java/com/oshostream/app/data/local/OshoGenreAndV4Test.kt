package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.remote.PodcastRssParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OshoGenreAndV4Test {

    @Test
    fun classify_combinesYouTubeTagsCategoryChaptersAndEntities() {
        val result = OshoGenreClassifier.classify(
            title = "How Meditation Rewires Your Brain ft. Dr. Andrew Huberman",
            tags = listOf("neuroscience", "dopamine", "mindfulness", "neuroplasticity"),
            youtubeCategory = "Science & Technology",
            description = "Deep dive into #neuroscience #awareness and cortical plasticity with Alan Watts quotes.",
            chapters = listOf("00:00 Dopamine baseline", "18:30 Prefrontal focus"),
            creatorName = "Huberman Lab",
            durationMs = 5_400_000L
        )

        assertEquals("psychology_mind", result.primaryL1Id)
        assertEquals("neuroscience_cognition", result.primaryL2Id)
        assertEquals(SpokenFormat.LONGFORM_CONVERSATION, result.spokenFormat)
        val labels = result.extractedEntities.map { it.label.lowercase() }
        assertTrue(labels.any { it.contains("andrew huberman") || it.contains("alan watts") })
        assertTrue(labels.any { it.contains("neuroscience") })
    }

    @Test
    fun classify_wordBoundaryPreventsShortTokenCollisionInBrain() {
        val result = OshoGenreClassifier.classify(
            title = "Inside the Human Brain and Plasticity",
            description = "How brain waves shape memory and synaptic strength over years.",
            youtubeCategory = "Education"
        )
        assertNotEquals("ai_computing", result.primaryL2Id)
        assertEquals("neuroscience_cognition", result.primaryL2Id)
    }

    @Test
    fun classify_recognizesOshoGitaSeriesAsAdvaitaVedanta() {
        val result = OshoGenreClassifier.classify(
            title = "Geeta Darshan",
            seriesTitle = "Geeta Darshan Vol 1",
            creatorName = "Osho",
            isOshoSource = true
        )
        assertEquals("eastern_wisdom", result.primaryL1Id)
        assertEquals("advaita_vedanta", result.primaryL2Id)
        assertEquals(SpokenFormat.QNA_DIALOGUE, result.spokenFormat)

        val soloResult = OshoGenreClassifier.classify(
            title = "Ashtavakra Mahageeta",
            seriesTitle = "Ashtavakra Mahageeta",
            creatorName = "Osho",
            isOshoSource = true
        )
        assertEquals("advaita_vedanta", soloResult.primaryL2Id)
        assertEquals(SpokenFormat.SOLO_DISCOURSE, soloResult.spokenFormat)
    }

    @Test
    fun buildRoutinePlaylists_tracksMorningCustomPlaylistAndExactLeftOffTimestamp() {
        val now = 1_765_000_000_000L
        val playlistId = "pl_morning_gita"
        val ep1 = DiscourseEpisode(
            slug = "ep_maha_geeta_14",
            seriesSlug = "maha-geeta",
            seriesTitle = "Maha Geeta",
            title = "Ashtavakra & Maha Geeta Pravachan 14",
            index = 14,
            durationText = "1:02:12",
            durationMs = 3_732_000L,
            audioUrl = "https://cdn.oshoworld.com/14.mp3",
            imageUrl = null,
            sourceType = ContentSource.OSHO_WORLD
        )
        val progress = PlaybackProgressEntity(
            episodeSlug = ep1.slug,
            seriesSlug = "maha-geeta",
            seriesTitle = "Maha Geeta",
            episodeTitle = ep1.title,
            imageUrl = null,
            audioUrl = ep1.audioUrl,
            positionMs = 2_052_000L, // 34m 12s
            durationMs = 3_732_000L, // 62m 12s -> 28m left
            isCompleted = false,
            lastPlayedAt = now - 60_000L,
            sourcePlaylistSlug = "playlist:$playlistId",
            sourcePlaylistTitle = "Maha Geeta",
            lastHourBucket = 0
        )
        val eventMorning = ListeningEventEntity(
            episodeSlug = ep1.slug,
            seriesSlug = "maha-geeta",
            language = "hindi",
            hourOfDay = 7,
            durationMs = 3_732_000L,
            listenedMs = 900_000L,
            completed = false,
            recordedAt = now - 86_400_000L,
            signalType = "HEARTBEAT"
        )
        val playlist = CustomPlaylistEntity(
            playlistId = playlistId,
            name = "Maha Geeta"
        )
        val track = PlaylistTrackEntity(
            id = 1L,
            playlistId = playlistId,
            episodeSlug = ep1.slug,
            seriesSlug = ep1.seriesSlug,
            seriesTitle = ep1.seriesTitle,
            episodeTitle = ep1.title,
            durationText = ep1.durationText,
            durationMs = ep1.durationMs,
            audioUrl = ep1.audioUrl,
            imageUrl = null
        )

        val routines = RecommendationScoringBrain.buildRoutinePlaylists(
            events = listOf(eventMorning),
            progressList = listOf(progress),
            customPlaylists = listOf(playlist),
            playlistTracks = listOf(track),
            allSeriesLookup = emptyMap(),
            timeBucket = 0,
            nowMs = now
        )

        assertTrue(routines.isNotEmpty())
        val top = routines.first()
        assertEquals("MORNING ROUTINE PLAYLIST", top.badge)
        assertEquals("Morning • Maha Geeta", top.title)
        assertTrue(top.leftOffLabel.contains("Left at 34:12"))
        assertTrue(top.leftOffLabel.contains("28m left"))
        assertEquals(2_052_000L, top.resumePositionMs)
        assertEquals("playlist:$playlistId", top.sourceSlug)
    }

    @Test
    fun buildInterestProfile_honorsBoostMuteAndExplorationRatio() {
        val now = 1_765_000_000_000L
        val stoicSeries = DiscourseSeries(
            slug = "stoic_talks",
            title = "Marcus Aurelius Meditations & Stoicism",
            language = "english",
            episodeCount = 12,
            imageUrl = null,
            primaryGenreId = "stoicism_resilience"
        )
        val advSeries = DiscourseSeries(
            slug = "adv_talks",
            title = "Advaita Vedanta & Non-Duality",
            language = "english",
            episodeCount = 12,
            imageUrl = null,
            primaryGenreId = "advaita_vedanta"
        )
        val progress = listOf(
            PlaybackProgressEntity(
                episodeSlug = "ep_stoic_1",
                seriesSlug = "stoic_talks",
                seriesTitle = stoicSeries.title,
                episodeTitle = "Meditations on Adversity",
                imageUrl = null,
                audioUrl = "",
                positionMs = 1_200_000L,
                durationMs = 1_800_000L,
                isCompleted = true,
                lastPlayedAt = now - 3_600_000L
            )
        )
        val weights = listOf(
            UserGenreWeightEntity(genreId = "advaita_vedanta", preferenceMode = "BOOST", explicitWeight = 2.0f),
            UserGenreWeightEntity(genreId = "stoicism_resilience", preferenceMode = "MUTE", explicitWeight = 0.0f)
        )

        val profile = RecommendationScoringBrain.buildInterestProfile(
            events = emptyList(),
            progressList = progress,
            bookmarks = emptyList(),
            savedSeries = listOf(SavedSeriesEntity("adv_talks", advSeries.title, "english", 12, null)),
            followedChannels = emptyList(),
            searchHistory = emptyList(),
            dislikedKeys = emptySet(),
            allSeriesLookup = mapOf("stoic_talks" to stoicSeries, "adv_talks" to advSeries),
            timeBucket = 0,
            nowMs = now,
            userGenreWeights = weights,
            explorationRatioMode = "adventurous"
        )

        assertEquals(0.36f, profile.curiosityIndex, 0.001f)
        assertEquals("MUTE", profile.genrePreferenceModes["stoicism_resilience"])
        assertEquals("BOOST", profile.genrePreferenceModes["advaita_vedanta"])
        val advScore = profile.themeScores["advaita_vedanta"] ?: 0f
        val stoicScore = profile.themeScores["stoicism_resilience"] ?: 0f
        assertTrue("Boosted genre ($advScore) should outrank muted ($stoicScore)", advScore > stoicScore)
        assertFalse(stoicScore > 0.5f)
    }

    @Test
    fun podcastRssParser_extractsItunesCategoryIntoPrimaryGenre() {
        val rss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd">
              <channel>
                <title>Cosmic Horizons</title>
                <description>Deep physics and astronomy interviews.</description>
                <itunes:category text="Science">
                  <itunes:category text="Physics" />
                </itunes:category>
                <item>
                  <title>Quantum Gravity &amp; Black Holes</title>
                  <enclosure url="https://cdn.example.com/q1.mp3" type="audio/mpeg" />
                  <itunes:duration>52:10</itunes:duration>
                  <category>Cosmology</category>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val parsed = PodcastRssParser.parseRssXml("https://example.com/cosmos.xml", rss)
        assertEquals("physics_cosmology", parsed.series.primaryGenreId)
        assertEquals("physics_cosmology", parsed.episodes.first().primaryGenreId)
    }
}
