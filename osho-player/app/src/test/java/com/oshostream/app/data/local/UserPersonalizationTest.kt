package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserPersonalizationTest {

    private fun baseProfile(
        topThemes: List<String> = listOf("philosophy", "meditation_zen"),
        hindiRatio: Float = 0.7f,
        genreModes: Map<String, String> = mapOf(
            "science_technology" to "MUTE",
            "meditation_mindfulness" to "BOOST"
        ),
        cooledCreators: Set<String> = setOf("spamhost")
    ) = UnifiedInterestProfile(
        themeScores = emptyMap(),
        normalizedThemes = emptyMap(),
        topThemes = topThemes,
        hindiRatio = hindiRatio,
        recentSearchQueries = listOf("kabir"),
        dislikedCreators = setOf("badcreator"),
        preferredSeriesLength = 15.0,
        timeBucket = 1,
        genrePreferenceModes = genreModes,
        cooledDownCreators = cooledCreators,
        followedCreatorNorms = setOf("dostcast")
    )

    @Test
    fun completedEpisode_excludesAcrossSlugVariantsAndSyncedVideoIds() {
        val progress = listOf(
            PlaybackProgressEntity(
                episodeSlug = "ytv:abc12345678",
                seriesSlug = "ytch:@Mindscape",
                seriesTitle = "Mindscape",
                episodeTitle = "Quantum Foundations",
                imageUrl = null,
                audioUrl = "",
                positionMs = 3_600_000L,
                durationMs = 3_600_000L,
                isCompleted = true
            ),
            PlaybackProgressEntity(
                episodeSlug = "osho-ep-1",
                seriesSlug = "osho-series-1",
                seriesTitle = "Geeta Darshan",
                episodeTitle = "Pravachan 1",
                imageUrl = null,
                audioUrl = "",
                positionMs = 900_000L,
                durationMs = 1_000_000L,
                isCompleted = false // 90% >= 88% counts as finished
            )
        )
        val ctx = HomeScoringRanker.buildPersonalizationContext(
            profile = baseProfile(),
            progressList = progress,
            dislikedKeys = setOf("ytch:@BadPodcast"),
            extraCompletedVideoIds = setOf("histVid99999")
        )

        val sameVideoChannelEp = DiscourseEpisode(
            slug = "ytc_ep:abc12345678:0",
            seriesSlug = "ytch:@Mindscape",
            seriesTitle = "Mindscape",
            title = "Quantum Foundations",
            index = 0,
            durationText = "60m",
            durationMs = 3_600_000L,
            audioUrl = "",
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_CHANNEL
        )
        val syncedHistoryEp = sameVideoChannelEp.copy(slug = "ytv:histVid99999", title = "Synced History Video")
        val ninetyPctEp = sameVideoChannelEp.copy(slug = "osho-ep-1", seriesSlug = "osho-series-1", title = "Pravachan 1")
        val dislikedCreatorEp = sameVideoChannelEp.copy(slug = "ytv:fresh001", seriesSlug = "ytch:@BadPodcast", creatorHandle = "@BadPodcast")
        val freshCleanEp = sameVideoChannelEp.copy(
            slug = "ytv:freshclean01",
            seriesSlug = "ytch:@Dostcast",
            seriesTitle = "Dostcast",
            title = "Deep Meditation Dialogue",
            primaryGenreId = "meditation_mindfulness",
            creatorHandle = "@Dostcast"
        )

        assertTrue(HomeScoringRanker.isEpisodeExcluded(sameVideoChannelEp, ctx))
        assertTrue(HomeScoringRanker.isEpisodeExcluded(syncedHistoryEp, ctx))
        assertTrue(HomeScoringRanker.isEpisodeExcluded(ninetyPctEp, ctx))
        assertTrue(HomeScoringRanker.isEpisodeExcluded(dislikedCreatorEp, ctx))
        assertFalse(HomeScoringRanker.isEpisodeExcluded(freshCleanEp, ctx))
    }

    @Test
    fun completedBooksAndMutedGenres_excludedStrictWithFallbackSupport() {
        val finishedBook = DiscourseSeries(
            slug = "yts:english:siddhartha",
            title = "Siddhartha",
            language = "English • Audiobook",
            episodeCount = 1,
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_PLAYLIST
        )
        val mutedSeries = DiscourseSeries(
            slug = "ytch:@TechHype",
            title = "AI Coding Benchmarks and GPU Hardware Review",
            language = "English • Science & Technology",
            episodeCount = 10,
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            primaryGenreId = "science_technology",
            tags = listOf("science_technology")
        )
        val freshBook = DiscourseSeries(
            slug = "yts:hindi:godaan",
            title = "Godaan - Munshi Premchand",
            language = "Hindi • Audiobook",
            episodeCount = 12,
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_PLAYLIST
        )
        val progress = listOf(
            PlaybackProgressEntity(
                episodeSlug = "yts:english:siddhartha:ep0",
                seriesSlug = "yts:english:siddhartha",
                seriesTitle = "Siddhartha",
                episodeTitle = "Siddhartha Full",
                imageUrl = null,
                audioUrl = "",
                positionMs = 5_000_000L,
                durationMs = 5_000_000L,
                isCompleted = true
            )
        )
        val ctx = HomeScoringRanker.buildPersonalizationContext(
            profile = baseProfile(),
            progressList = progress,
            dislikedKeys = emptySet(),
            seriesCatalogBySlug = mapOf(
                finishedBook.slug to finishedBook,
                freshBook.slug to freshBook
            )
        )

        // Completed book excluded in primary pass, but permitted when allowCompletedBooksFallback = true
        assertTrue(HomeScoringRanker.isSeriesExcluded(finishedBook, ctx, allowCompletedBooksFallback = false))
        assertFalse(HomeScoringRanker.isSeriesExcluded(finishedBook, ctx, allowCompletedBooksFallback = true))

        // Muted genre stays excluded even under fallback
        assertTrue(HomeScoringRanker.isSeriesExcluded(mutedSeries, ctx, allowCompletedBooksFallback = true))
        assertFalse(HomeScoringRanker.isSeriesExcluded(freshBook, ctx, allowCompletedBooksFallback = false))
    }

    @Test
    fun personalizationBoost_favorsBoostedGenreHindiFollowedCreatorAndPenalizesBounced() {
        val ctx = HomeScoringRanker.buildPersonalizationContext(
            profile = baseProfile(hindiRatio = 0.85f),
            progressList = emptyList(),
            dislikedKeys = emptySet(),
            followedChannelIds = setOf("dostcast"),
            creatorBanditAlphaBeta = mapOf(
                "dostcast" to (9.0f to 1.0f),
                "spamhost" to (1.0f to 6.0f)
            )
        )

        val highAffinity = HomeScoringRanker.computePersonalizationBoost(
            title = "Kabir and Meditation Awareness",
            creator = "Dostcast",
            language = "Hindi",
            genres = listOf("meditation_mindfulness"),
            creatorId = "@Dostcast",
            ctx = ctx
        )
        val lowAffinity = HomeScoringRanker.computePersonalizationBoost(
            title = "Random English Clip",
            creator = "SpamHost",
            language = "English",
            genres = emptyList(),
            creatorId = "@SpamHost",
            ctx = ctx
        )
        val mutedScore = HomeScoringRanker.computePersonalizationBoost(
            title = "Gadget Tech Spec",
            creator = "Tech",
            language = "English",
            genres = listOf("science_technology"),
            creatorId = "@Tech",
            ctx = ctx
        )

        assertTrue("Expected positive affinity > 0.4, was $highAffinity", highAffinity > 0.4f)
        assertTrue("Expected followed Hindi meditation to beat bounced creator ($highAffinity <= $lowAffinity)", highAffinity > lowAffinity + 0.5f)
        assertEquals(-2.0f, mutedScore, 0.01f)
    }

    @Test
    fun refreshNonceWithDeprioritizeSlugs_rotatesTopDiscoveryPicksCleanly() {
        val profile = baseProfile(topThemes = listOf("philosophy"), hindiRatio = 0.5f, genreModes = emptyMap(), cooledCreators = emptySet())
        val items = (1..8).map { i ->
            DiscourseSeries(
                slug = "series-$i",
                title = "Philosophy Discourse Volume $i",
                language = "English",
                episodeCount = 12,
                imageUrl = null,
                channelId = "creator-$i",
                channelName = "Creator $i"
            )
        }
        val firstPass = RecommendationScoringBrain.rankWithStickyAndMmr(
            candidates = items,
            impressionsByKey = emptyMap(),
            engagedKeys = emptySet(),
            dislikedKeys = emptySet(),
            profile = profile,
            refreshNonce = 0,
            maxResults = 4,
            maxPerCreator = 1,
            itemKey = { it.slug },
            creatorKey = { it.channelId.orEmpty() },
            textForThemes = { it.title },
            relatedLift = { 0.5f },
            freshness = { 0.5f },
            languageFit = { 0.5f }
        )
        val refreshedPass = RecommendationScoringBrain.rankWithStickyAndMmr(
            candidates = items,
            impressionsByKey = emptyMap(),
            engagedKeys = emptySet(),
            dislikedKeys = emptySet(),
            profile = profile,
            refreshNonce = 2,
            deprioritizeSlugs = firstPass.map { it.slug }.toSet(),
            maxResults = 4,
            maxPerCreator = 1,
            itemKey = { it.slug },
            creatorKey = { it.channelId.orEmpty() },
            textForThemes = { it.title },
            relatedLift = { 0.5f },
            freshness = { 0.5f },
            languageFit = { 0.5f }
        )
        assertEquals(4, firstPass.size)
        assertEquals(4, refreshedPass.size)
        assertFalse(
            "Expected refreshed picks to rotate away from exact initial list",
            firstPass.map { it.slug } == refreshedPass.map { it.slug }
        )
    }

    @Test
    fun rankQueueRecommendations_prioritizesDirectWatchNextOverGenericRoomFallback() {
        val profile = baseProfile(
            topThemes = listOf("philosophy"),
            hindiRatio = 0.5f,
            genreModes = emptyMap(),
            cooledCreators = emptySet()
        ).copy(
            creatorScores = mapOf("old favorite podcast" to 0.9f)
        )
        val currentEp = DiscourseEpisode(
            slug = "ytv:seedVideo123",
            seriesSlug = "ytch:@Dwarkesh",
            seriesTitle = "Dwarkesh Podcast",
            title = "AI Scaling and Future History",
            index = 0,
            durationText = "1h 15m",
            durationMs = 4_500_000L,
            audioUrl = "ytv:seedVideo123",
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_VIDEO
        )
        val watchNextPick = DiscourseEpisode(
            slug = "ytv:watchNextTarget1",
            seriesSlug = "ytch:@Lex",
            seriesTitle = "Lex Fridman Podcast",
            title = "Deep Conversation on Intelligence",
            index = 1,
            durationText = "58m",
            durationMs = 3_480_000L,
            audioUrl = "ytv:watchNextTarget1",
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_VIDEO
        )
        val oldHomeFallback = DiscourseEpisode(
            slug = "ytv:oldFallback1",
            seriesSlug = "ytch:@OldFav",
            seriesTitle = "Old Favorite Podcast",
            title = "General Philosophy Talk",
            index = 2,
            durationText = "45m",
            durationMs = 2_700_000L,
            audioUrl = "ytv:oldFallback1",
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_VIDEO
        )
        val ranked = RecommendationScoringBrain.rankQueueRecommendations(
            currentEpisode = currentEp,
            candidates = listOf(oldHomeFallback, watchNextPick),
            profile = profile,
            relatedTargetIds = setOf("watchNextTarget1", "ytv:watchNextTarget1"),
            vibeFilter = "best",
            maxResults = 10,
            refreshNonce = 0
        )
        assertTrue(ranked.isNotEmpty())
        assertEquals("ytv:watchNextTarget1", ranked.first().slug)
    }
}
