package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.remote.YouTubeSpokenClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenContentPurityGateTest {

    @Test
    fun rejectsStudyHackMotivationGamingRoast_withoutBlacklists() {
        val studyHack = SpokenContentPurityGate.evaluateTrack(
            title = "How to Study for Exams (FAILURE -> TOPPER 4 HRS)",
            uploader = "Random Study Channel",
            durationMs = 2_400_000L
        )
        assertFalse(studyHack.isClean)
        assertEquals(PurityVerdict.REJECT_STUDY_HACK, studyHack.verdict)

        val fakeBook = SpokenContentPurityGate.evaluateTrack(
            title = "The Art of Strategic Networking (HOW TO BUILD CONNECTIONS WITH POWERFUL PEOPLE)",
            uploader = "Fearless Audiobook",
            durationMs = 3_600_000L,
            isAudiobookContext = true
        )
        assertFalse(fakeBook.isClean)
        assertEquals(PurityVerdict.REJECT_MOTIVATION_HUSTLE, fakeBook.verdict)

        val roast = SpokenContentPurityGate.evaluateTrack(
            title = "Lakshay Chaudhary Roast & Controversy EXPOSED",
            uploader = "Commentary Bro",
            durationMs = 1_500_000L
        )
        assertFalse(roast.isClean)

        val gaming = SpokenContentPurityGate.evaluateTrack(
            title = "BGMI Intense Gameplay Live Stream",
            uploader = "Gamer Pro",
            durationMs = 5_400_000L
        )
        assertFalse(gaming.isClean)
    }

    @Test
    fun protectsSyllabusWithRohitPhilosophyAndBookDiscussions() {
        val consolation = SpokenContentPurityGate.evaluateTrack(
            title = "The Consolation of Philosophy (Hindi)",
            uploader = "Syllabus with Rohit",
            description = "Boethius deep philosophy book exploration",
            durationMs = 5_400_000L
        )
        assertTrue(consolation.isClean)

        val godDelusion = SpokenContentPurityGate.evaluateTrack(
            title = "The God Delusion",
            uploader = "Syllabus with Rohit",
            description = "Richard Dawkins book philosophical analysis",
            durationMs = 4_800_000L
        )
        assertTrue(godDelusion.isClean)

        assertFalse(YouTubeSpokenClient.isSlopOrClickbait("The Consolation of Philosophy (Hindi)", "Syllabus with Rohit", 5400L))
    }

    @Test
    fun realBookAuthenticity_acceptsUnabridgedClassicsAndRejectsSummaries() {
        val dostoevsky = SpokenContentPurityGate.scoreBookAuthenticity(
            title = "Crime and Punishment — Fyodor Dostoevsky (Complete & Unabridged Audiobook)",
            uploader = "Greatest AudioBooks",
            durationMs = 36_000_000L
        )
        assertTrue("Expected real book >= 0.60, got $dostoevsky", dostoevsky >= SpokenContentPurityGate.REAL_BOOK_MIN_SCORE)

        val premchand = SpokenContentPurityGate.scoreBookAuthenticity(
            title = "Godaan — Munshi Premchand Full Audiobook Hindi",
            uploader = "Hindi Sahitya Audio",
            durationMs = 28_800_000L
        )
        assertTrue("Expected Hindi classic >= 0.60, got $premchand", premchand >= SpokenContentPurityGate.REAL_BOOK_MIN_SCORE)

        val summary = SpokenContentPurityGate.scoreBookAuthenticity(
            title = "Rich Dad Poor Dad Book Summary in 15 Minutes Hindi",
            uploader = "Fast Summary",
            durationMs = 900_000L
        )
        assertEquals(0f, summary, 0.001f)

        val fearless = SpokenContentPurityGate.scoreBookAuthenticity(
            title = "How to Build Connections With Powerful People • Fearless Audiobook",
            uploader = "Fearless Audiobook",
            durationMs = 4_200_000L
        )
        assertEquals(0f, fearless, 0.001f)
    }

    @Test
    fun isolatesHindiPravachanClutter_whileKeepingOshoCurated() {
        val pravachan = SpokenContentPurityGate.evaluateTrack(
            title = "Aaj Ka Satsang Pravachan • Premanand Ji Maharaj Katha",
            uploader = "Bhakti Marg",
            durationMs = 2_400_000L
        )
        assertFalse(pravachan.isClean)
        assertTrue(pravachan.isHindiDiscourseClutter)

        val osho = SpokenContentPurityGate.evaluateTrack(
            title = "Ashtavakra Mahageeta Discourse 12",
            uploader = "Osho",
            durationMs = 3_600_000L,
            isOshoSource = true
        )
        assertTrue(osho.isClean)
        assertEquals(PurityVerdict.CLEAN_PHILOSOPHY_DISCOURSE, osho.verdict)
    }

    @Test
    fun genreClassifier_neverMislabeledStudyHackAsGeopolitics_andExploreNeverFallsBackToGarbage() {
        val cls = OshoGenreClassifier.classify(
            title = "How to Study for Exams (FAILURE -> TOPPER 4 HRS)",
            creatorName = "Topper Guide",
            youtubeCategory = "Education",
            durationMs = 1_800_000L
        )
        assertNotEquals("geopolitics_macro_strategy", cls.primaryL2Id)
        assertEquals("unclassified_low_confidence", cls.primaryL2Id)
        assertEquals(0f, cls.genreConfidence, 0.001f)

        val profile = RecommendationScoringBrain.buildInterestProfile(
            events = emptyList(),
            progressList = emptyList(),
            bookmarks = emptyList(),
            savedSeries = emptyList(),
            followedChannels = emptyList(),
            searchHistory = emptyList(),
            dislikedKeys = emptySet(),
            allSeriesLookup = emptyMap(),
            timeBucket = 0
        )

        val dirtyOnly = listOf(
            DiscourseEpisode(
                slug = "ytv:badstudy1234",
                seriesSlug = "ytch:@badstudy",
                seriesTitle = "Exam Strategy",
                title = "How to Study for Exams (FAILURE -> TOPPER 4 HRS)",
                index = 1,
                durationText = "30:00",
                durationMs = 1_800_000L,
                audioUrl = "ytv:badstudy1234",
                imageUrl = null,
                sourceType = ContentSource.YOUTUBE_CHANNEL
            )
        )
        val (exploreItems, _) = RecommendationScoringBrain.selectAdjacentExplorePicks(
            cleanPool = dirtyOnly,
            profile = profile
        )
        assertTrue("Expected empty adjacent explore on dirty pool, got ${exploreItems.size}", exploreItems.isEmpty())
    }

    @Test
    fun channelContagionAndTwoSkipCooldownWorkAutomatically() {
        val sloppyScore = SpokenContentPurityGate.computeChannelSlopScore(
            sampleTitlesAndDurations = listOf(
                "How to Study for Exams FAILURE -> TOPPER" to 1_800_000L,
                "Secret Manipulation Tricks Dark Psychology" to 1_200_000L,
                "BGMI Live Stream Gameplay" to 4_000_000L
            ),
            uploaderName = "Noise Hub"
        )
        assertTrue("Slop channel score expected >= 0.35, got $sloppyScore", sloppyScore >= 0.35f)

        val now = 1_765_000_000_000L
        val profile = RecommendationScoringBrain.buildInterestProfile(
            events = listOf(
                ListeningEventEntity(
                    episodeSlug = "ytv:bounce1",
                    seriesSlug = "ytch:@noisy",
                    creatorKey = "noisy creator",
                    language = "english",
                    hourOfDay = 9,
                    durationMs = 3_600_000L,
                    listenedMs = 40_000L,
                    completed = false,
                    recordedAt = now - 3_600_000L,
                    signalType = "SKIP_EARLY"
                ),
                ListeningEventEntity(
                    episodeSlug = "ytv:bounce2",
                    seriesSlug = "ytch:@noisy",
                    creatorKey = "noisy creator",
                    language = "english",
                    hourOfDay = 9,
                    durationMs = 3_600_000L,
                    listenedMs = 25_000L,
                    completed = false,
                    recordedAt = now - 1_800_000L,
                    signalType = "SKIP_EARLY"
                )
            ),
            progressList = emptyList(),
            bookmarks = emptyList(),
            savedSeries = emptyList(),
            followedChannels = emptyList(),
            searchHistory = emptyList(),
            dislikedKeys = emptySet(),
            allSeriesLookup = emptyMap(),
            timeBucket = 0,
            nowMs = now
        )
        assertTrue("noisy creator" in profile.cooledDownCreators)
    }
}
