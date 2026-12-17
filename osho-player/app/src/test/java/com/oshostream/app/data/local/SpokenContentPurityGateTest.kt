package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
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

    @Test
    fun rejectsFanCompilationNewsPlaylists_andScoresLongFormHighRetentionShowsHigher() {
        val fanNews = DiscourseSeries(
            slug = "ytp:PLfan1",
            title = "Khabargaon Interesting News",
            language = "hindi",
            episodeCount = 117,
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_PLAYLIST,
            channelName = "Sajid Choudhary"
        )
        assertFalse(SpokenContentPurityGate.isStrictSpokenShowPlaylist(fanNews))

        val fanCopy = DiscourseSeries(
            slug = "ytp:PLfan2",
            title = "Khabar gaon",
            language = "hindi",
            episodeCount = 10,
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_PLAYLIST,
            channelName = "Ashish Agnihotri"
        )
        assertFalse(SpokenContentPurityGate.isStrictSpokenShowPlaylist(fanCopy))

        val alifLaila = DiscourseSeries(
            slug = "ytp:PLofficial1",
            title = "Alif Laila",
            language = "hindi",
            episodeCount = 42,
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_PLAYLIST,
            channelName = "Khabargaon"
        )
        assertTrue(SpokenContentPurityGate.isStrictSpokenShowPlaylist(alifLaila))

        val kitabwala = SpokenContentPurityGate.scorePlaylistShowQuality(
            title = "Kitabwala",
            channelName = "The Lallantop",
            episodeCount = 48,
            medianDurationMs = 2_400_000L,
            avgViewCount = 180_000L,
            creatorConsistency = 1.0f,
            isOfficialChannelTab = true
        )
        val shortClips = SpokenContentPurityGate.scorePlaylistShowQuality(
            title = "Quick Clips",
            channelName = "Some Channel",
            episodeCount = 30,
            medianDurationMs = 150_000L,
            avgViewCount = 200_000L,
            creatorConsistency = 1.0f,
            isOfficialChannelTab = true
        )
        assertTrue("Expected Kitabwala >= 0.75, got $kitabwala", kitabwala >= 0.75f)
        assertEquals(0f, shortClips, 0.001f)
    }

    @Test
    fun featuredTodayPrefersFreshHighSurgeOverStale_andRotatesFatiguedHero() {
        val freshTrending = DiscourseEpisode(
            slug = "ytv:freshSurge1",
            seriesSlug = "ytch:@DwarkeshPatel",
            seriesTitle = "Dwarkesh Podcast",
            title = "Deep Dialogue on Intelligence",
            index = 1,
            durationText = "1:12:00",
            durationMs = 4_320_000L,
            audioUrl = "ytv:freshSurge1",
            imageUrl = "https://i.ytimg.com/vi/freshSurge1/mqdefault.jpg",
            publishedDate = java.time.Instant.now().minusSeconds(36L * 3600L).toString(),
            creatorHandle = "@DwarkeshPatel",
            viewCount = 180_000L,
            velocityScore = 0.88,
            surgeRatio = 2.4f,
            sourceType = ContentSource.YOUTUBE_CHANNEL
        )
        val staleOld = freshTrending.copy(
            slug = "ytv:staleOld22",
            seriesTitle = "Sean Carroll",
            title = "Older Conversation from Three Weeks Ago",
            publishedDate = java.time.Instant.now().minusSeconds(21L * 86_400L).toString(),
            viewCount = 240_000L,
            velocityScore = 0.22,
            surgeRatio = 0.9f
        )
        val freshBackup = freshTrending.copy(
            slug = "ytv:freshBack2",
            title = "Fresh Backup Episode",
            publishedDate = java.time.Instant.now().minusSeconds(72L * 3600L).toString(),
            viewCount = 75_000L,
            velocityScore = 0.62,
            surgeRatio = 1.5f
        )

        val ctx = HeroRankingContext(
            timeBucket = 1,
            attentionMedianMs = 2_400_000L,
            hindiRatio = 0.2f,
            preferredThemes = listOf("philosophy", "intelligence")
        )
        val picked = HomeScoringRanker.pickFeaturedTodayEpisode(listOf(staleOld, freshTrending, freshBackup), ctx)
        assertEquals("ytv:freshSurge1", picked?.slug)

        // When top hero is fatigued across 2 ignored sessions, it rotates to freshBackup cleanly
        val rotated = HomeScoringRanker.pickFeaturedTodayEpisode(
            listOf(staleOld, freshTrending, freshBackup),
            ctx.copy(fatiguedHeroSlugs = setOf("ytv:freshSurge1"))
        )
        assertEquals("ytv:freshBack2", rotated?.slug)
    }

    @Test
    fun bookRankScoreFavorsMatchingLengthPaceAndOpenLibraryCover() {
        val conciseClassicWithCover = DiscourseSeries(
            slug = "yts:english:short1",
            title = "Siddhartha",
            language = "English • 3h 20m",
            episodeCount = 6,
            imageUrl = "https://covers.openlibrary.org/b/id/12345-M.jpg?default=false",
            sourceType = ContentSource.YOUTUBE_VIDEO,
            channelName = "Hermann Hesse"
        )
        val longBookNoCover = DiscourseSeries(
            slug = "ytv:longbook2",
            title = "Massive 15 Hour Volume",
            language = "English • 15h",
            episodeCount = 30,
            imageUrl = "https://i.ytimg.com/vi/abc/mqdefault.jpg",
            sourceType = ContentSource.YOUTUBE_VIDEO,
            channelName = "Author Two"
        )
        val shortListenerCtx = HeroRankingContext(attentionMedianMs = 1_200_000L, hindiRatio = 0.2f)
        val s1 = HomeScoringRanker.computeBookRankScore(conciseClassicWithCover, shortListenerCtx)
        val s2 = HomeScoringRanker.computeBookRankScore(longBookNoCover, shortListenerCtx)
        assertTrue("Expected matching short OpenLibrary book ($s1) > mismatched ($s2)", s1 > s2)
    }
}
