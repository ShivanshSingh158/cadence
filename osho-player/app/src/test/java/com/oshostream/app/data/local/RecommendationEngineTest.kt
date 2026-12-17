package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.extractDescriptionTimestamps
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.data.model.isMeaningfulEpisodeNotes
import com.oshostream.app.data.model.toEditorialSentenceCase
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.ui.viewmodel.selectLatestResumeTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

class RecommendationEngineTest {

  @Test
  fun stickyWindow_holdsAtSession1_thenEnters7DayCooldownAtSession2() {
    val t0 = 1_700_000_000_000L
    val itemKey = "vigyan-bhairav-tantra"
    val shelf = "home_osho_best"

    var rec =
      RecommendationScoringBrain.advanceImpressionRecord(
        null,
        shelf,
        itemKey,
        sessionEpoch = 1,
        nowMs = t0,
      )
    assertEquals(1, rec.impressionCount)
    assertNull(rec.cooldownUntilAt)

    // Repeated UI render in same sessionEpoch MUST NOT increment impression count
    val sameEpoch =
      RecommendationScoringBrain.advanceImpressionRecord(
        rec,
        shelf,
        itemKey,
        sessionEpoch = 1,
        nowMs = t0 + 5_000L,
      )
    assertEquals(1, sameEpoch.impressionCount)

    // Visit 2 unclicked hits 1-2 impression cap and starts 7-day cooldown
    val hitTime = t0 + 2 * 3_600_000L
    rec =
      RecommendationScoringBrain.advanceImpressionRecord(
        rec,
        shelf,
        itemKey,
        sessionEpoch = 2,
        nowMs = hitTime,
      )
    assertEquals(2, rec.impressionCount)
    assertNotNull(rec.cooldownUntilAt)
    assertEquals(hitTime + RecommendationScoringBrain.COOLDOWN_MS, rec.cooldownUntilAt)

    // Cooldown expires cleanly after 7 days
    val after7Days =
      RecommendationScoringBrain.advanceImpressionRecord(
        rec,
        shelf,
        itemKey,
        sessionEpoch = 12,
        nowMs = hitTime + RecommendationScoringBrain.COOLDOWN_MS + 1000L,
      )
    assertEquals(1, after7Days.impressionCount)
    assertNull(after7Days.cooldownUntilAt)
  }

  @Test
  fun interestProfile_bridgesYouTubeToOsho_andAppliesEarlySkipBouncePenalty() {
    val now = 1_700_000_000_000L
    val events =
      listOf(
        // Deep completed YouTube Vedanta podcast (+3.0 boost)
        ListeningEventEntity(
          episodeSlug = "ytv:abc12345678",
          seriesSlug = "ytch:@AcharyaPrashant",
          language = "hindi",
          hourOfDay = 8,
          durationMs = 3_600_000L,
          listenedMs = 3_400_000L,
          completed = true,
          recordedAt = now - 3_600_000L,
        ),
        // Early <45s skip on finance show (-1.4 bounce penalty)
        ListeningEventEntity(
          episodeSlug = "ytv:fin12345678",
          seriesSlug = "naval ravikant psychology of money",
          language = "english",
          hourOfDay = 8,
          durationMs = 2_400_000L,
          listenedMs = 20_000L,
          completed = false,
          recordedAt = now - 1_800_000L,
        ),
      )
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = events,
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = listOf(SearchHistoryEntity("bhagavad gita", searchedAt = now - 60_000L)),
        dislikedKeys = emptySet(),
        allSeriesLookup =
          mapOf(
            "ytch:@AcharyaPrashant" to
              DiscourseSeries(
                "ytch:@AcharyaPrashant",
                "Acharya Prashant Vedanta",
                "hindi",
                0,
                null,
              ),
            "naval ravikant psychology of money" to
              DiscourseSeries(
                "naval ravikant psychology of money",
                "Psychology of Money",
                "english",
                1,
                null,
              ),
          ),
        timeBucket = 0,
        nowMs = now,
      )

    assertTrue((profile.themeScores["vedanta_gita"] ?: 0f) > 3f)
    assertTrue((profile.themeScores["finance_decision"] ?: 0f) < 0f)

    // Osho Ashtavakra Gita inherits positive affinity directly from YouTube + Search signal
    val oshoGitaAffinity =
      RecommendationScoringBrain.computeAffinityForText("Ashtavakra Maha Geeta", profile)
    val financeAffinity =
      RecommendationScoringBrain.computeAffinityForText("Psychology of Money Naval", profile)
    assertTrue(oshoGitaAffinity > financeAffinity)
  }

  @Test
  fun mmrDiversityRanking_capsCreatorAndRotatesCooledDownPicks() {
    val now = 1_700_000_000_000L
    val candidates =
      listOf(
        DiscourseSeries("s1", "Ashtavakra Geeta 1", "hindi", 15, null, channelName = "SameCreator"),
        DiscourseSeries("s2", "Ashtavakra Geeta 2", "hindi", 15, null, channelName = "SameCreator"),
        DiscourseSeries("s3", "Ashtavakra Geeta 3", "hindi", 15, null, channelName = "SameCreator"),
        DiscourseSeries(
          "s4",
          "Tao The Three Treasures",
          "english",
          20,
          null,
          channelName = "OtherCreator",
        ),
        DiscourseSeries(
          "s5",
          "Vigyan Bhairav Tantra",
          "hindi",
          40,
          null,
          channelName = "StickyCreator",
        ),
      )
    val impressions =
      mapOf(
        // s5 has 1 impression -> gets StickyBoost (+0.45)
        "s5" to
          RecommendationImpressionEntity(
            "home_osho_best::s5",
            "s5",
            "home_osho_best",
            impressionCount = 1,
            lastSessionEpoch = 1,
            lastShownAt = now,
          ),
        // s1 already reached 2 unclicked impressions -> cooldown
        "s1" to
          RecommendationImpressionEntity(
            "home_osho_best::s1",
            "s1",
            "home_osho_best",
            impressionCount = 2,
            lastSessionEpoch = 2,
            lastShownAt = now,
            cooldownUntilAt = now + RecommendationScoringBrain.COOLDOWN_MS,
          ),
      )
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 0,
        nowMs = now,
      )

    val ranked =
      RecommendationScoringBrain.rankWithStickyAndMmr(
        candidates = candidates,
        impressionsByKey = impressions,
        engagedKeys = emptySet(),
        dislikedKeys = emptySet(),
        profile = profile,
        nowMs = now,
        maxResults = 5,
        maxPerCreator = 2,
        itemKey = { it.slug },
        creatorKey = { it.channelName ?: it.slug },
        textForThemes = { it.title },
        relatedLift = { 0.3f },
        freshness = { 0.5f },
        languageFit = { 0.8f },
      )

    // Sticky item s5 stays anchored #1
    assertEquals("s5", ranked.first().slug)
    // Creator cap (max 2) drops 3rd SameCreator item and cooled-down s1 sinks below fresh s2/s3/s4
    val sameCreatorCount = ranked.count { it.channelName == "SameCreator" }
    assertEquals(2, sameCreatorCount)
    assertTrue(
      ranked.indexOfFirst { it.slug == "s4" } <
        ranked.indexOfFirst { it.slug == "s1" }.let { if (it < 0) Int.MAX_VALUE else it }
    )
  }

  @Test
  fun filterRelatedSpokenInfoItems_dropsMusicShortsAndShortClips() {
    val validSpoken =
      StreamInfoItem(
          0,
          "https://www.youtube.com/watch?v=valid123456",
          "Deep Carl Jung Podcast",
          StreamType.VIDEO_STREAM,
        )
        .apply {
          duration = 2400L // 40m
          uploaderName = "Philosophy Channel"
          uploaderUrl = "https://www.youtube.com/@PhilosophyCh"
          viewCount = 55_000L
        }
    val shortClip =
      StreamInfoItem(
          0,
          "https://www.youtube.com/watch?v=short123456",
          "3 Minute Clip",
          StreamType.VIDEO_STREAM,
        )
        .apply {
          duration = 180L // 3m (< 360s threshold)
          uploaderName = "Clips"
        }
    val musicTrack =
      StreamInfoItem(
          0,
          "https://www.youtube.com/watch?v=music123456",
          "Relaxing Official Music Video",
          StreamType.VIDEO_STREAM,
        )
        .apply {
          duration = 600L
          uploaderName = "Artist - Topic"
        }
    val shortsItem =
      StreamInfoItem(
          0,
          "https://www.youtube.com/shorts/short999999",
          "Quick Quote",
          StreamType.VIDEO_STREAM,
        )
        .apply {
          duration = 400L
          isShortFormContent = true
          uploaderName = "ShortsCreator"
        }

    val items: List<InfoItem> = listOf(shortClip, musicTrack, shortsItem, validSpoken)
    val result =
      YouTubeSpokenClient.filterRelatedSpokenInfoItems("source00001", items, discoveredAt = 1234L)

    assertEquals(1, result.size)
    assertEquals("ytv:valid123456", result.first().targetId)
    assertEquals("@PhilosophyCh", result.first().uploaderHandle)
    assertFalse(result.any { it.targetId.contains("short") || it.targetId.contains("music") })
  }

  @Test
  fun inferSourceTypeFromSlug_classifiesChannelsPlaylistsVideosAndOshoCleanly() {
    assertEquals(ContentSource.YOUTUBE_CHANNEL, inferSourceTypeFromSlug("ytch:@SarthakGoswami"))
    assertEquals(ContentSource.YOUTUBE_PLAYLIST, inferSourceTypeFromSlug("ytp:PL12345"))
    assertEquals(ContentSource.YOUTUBE_VIDEO, inferSourceTypeFromSlug("ytv:abc12345678"))
    assertEquals(ContentSource.YOUTUBE_VIDEO, inferSourceTypeFromSlug("yts:english:songs-of-kabir"))
    assertEquals(ContentSource.YOUTUBE_VIDEO, inferSourceTypeFromSlug("ytc_ep:vid123:cid"))
    assertEquals(ContentSource.OSHO_WORLD, inferSourceTypeFromSlug("maha-geeta-01-91"))
  }

  @Test
  fun toEditorialSentenceCase_normalizesAllCapsPreservingProperNounsAndMixedCase() {
    val allCaps = "THE QUESTIONER IS ASKING OSHO ABOUT ZEN, GITA AND KABIR."
    assertEquals(
      "The questioner is asking Osho about Zen, Gita and Kabir.",
      toEditorialSentenceCase(allCaps),
    )
    val mixedCase = "An intimate Hindi discourse exploring meditation and inner stillness."
    assertEquals(mixedCase, toEditorialSentenceCase(mixedCase))
  }

  @Test
  fun spokenContentNoise_blocksGamingAndShortClipsWhileKeepingLongFormTalks() {
    assertTrue(
      RecommendationScoringBrain.isSpokenContentNoise(
        "GTA 6 Gameplay Trailer",
        "GamingChannel",
        900_000L,
      )
    )
    assertTrue(
      RecommendationScoringBrain.isSpokenContentNoise("Morning Reflection", "Philosophy", 180_000L)
    )
    assertFalse(
      RecommendationScoringBrain.isSpokenContentNoise(
        "Advaita Vedanta & Stillness",
        "Swami Sarvapriyananda",
        2_700_000L,
      )
    )
  }

  @Test
  fun selectLatestResumeTarget_picksMostRecentTimestampInsteadOfLowestIndex() {
    val ep1 =
      DiscourseEpisode(
        "ep-1",
        "maha-geeta",
        "Maha Geeta",
        "Talk 01",
        1,
        "60:00",
        3_600_000L,
        "u1",
        null,
      )
    val ep3 =
      DiscourseEpisode(
        "ep-3",
        "maha-geeta",
        "Maha Geeta",
        "Talk 03",
        3,
        "60:00",
        3_600_000L,
        "u3",
        null,
      )
    val progressMap =
      mapOf(
        "ep-1" to
          PlaybackProgressEntity(
            episodeSlug = "ep-1",
            seriesSlug = "maha-geeta",
            seriesTitle = "Maha Geeta",
            episodeTitle = "Talk 01",
            audioUrl = "u1",
            imageUrl = null,
            positionMs = 500_000L,
            durationMs = 3_600_000L,
            isCompleted = false,
            lastPlayedAt = 1_000L,
          ),
        "ep-3" to
          PlaybackProgressEntity(
            episodeSlug = "ep-3",
            seriesSlug = "maha-geeta",
            seriesTitle = "Maha Geeta",
            episodeTitle = "Talk 03",
            audioUrl = "u3",
            imageUrl = null,
            positionMs = 1_200_000L,
            durationMs = 3_600_000L,
            isCompleted = false,
            lastPlayedAt = 9_999L,
          ),
      )
    val selected = selectLatestResumeTarget("maha-geeta", listOf(ep1, ep3), progressMap)
    assertEquals("ep-3", selected?.slug)
  }

  @Test
  fun extractDescriptionTimestamps_parsesValidMinutesAndHours_andFiltersBoilerplateNotes() {
    val desc =
      """
            00:00 Intro
            [04:12] - What is Witnessing?
            1:05:30 Closing Meditation
            12:89 Invalid Timestamp
        """
        .trimIndent()
    val parsed = extractDescriptionTimestamps(desc)
    assertEquals(3, parsed.size)
    assertEquals(0L, parsed[0].first)
    assertEquals("00:00 Intro", parsed[0].second)
    assertEquals((4 * 60 + 12) * 1000L, parsed[1].first)
    assertEquals("04:12 What is Witnessing?", parsed[1].second)
    assertEquals((3600 + 5 * 60 + 30) * 1000L, parsed[2].first)

    assertFalse(isMeaningfulEpisodeNotes("Full-length audio discourse & notes."))
    assertTrue(
      isMeaningfulEpisodeNotes("Osho explores the art of effortless awareness and silence.")
    )
  }

  @Test
  fun channelDiscoveryWeights_prioritizeLiveRelatedTrendingAndNewMatchOverStaticCurated() {
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 1,
      )
    val curatedStatic =
      DiscourseSeries(
        slug = "ytch:@ThinkSchool",
        title = "Think School",
        language = "English • Business",
        episodeCount = 0,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@ThinkSchool",
      )
    val liveTrending =
      DiscourseSeries(
        slug = "ytch:@TheDiaryOfACEO",
        title = "The Diary Of A CEO",
        language = "English • Trending Podcast",
        episodeCount = 0,
        imageUrl = "https://example.com/doac.jpg",
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@TheDiaryOfACEO",
      )
    val liveDiscovered =
      DiscourseSeries(
        slug = "ytch:@ModernWisdom",
        title = "Modern Wisdom",
        language = "English • New Match • 1.2M subs",
        episodeCount = 0,
        imageUrl = "https://example.com/mw.jpg",
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@ModernWisdom",
      )
    val ranked =
      RecommendationScoringBrain.rankWithStickyAndMmr(
        candidates = listOf(curatedStatic, liveTrending, liveDiscovered),
        impressionsByKey = emptyMap(),
        engagedKeys = emptySet(),
        dislikedKeys = emptySet(),
        profile = profile,
        maxResults = 14,
        maxPerCreator = 1,
        itemKey = { it.slug },
        creatorKey = { it.channelId ?: it.slug },
        textForThemes = { "${it.title} ${it.language}" },
        relatedLift = { ch -> RecommendationScoringBrain.channelDiscoveryLift(ch.language) },
        freshness = { ch -> RecommendationScoringBrain.channelDiscoveryFreshness(ch.language) },
        languageFit = { 1f },
      )
    assertEquals(3, ranked.size)
    assertTrue(ranked[0].slug == liveTrending.slug || ranked[0].slug == liveDiscovered.slug)
    assertEquals(curatedStatic.slug, ranked.last().slug)
  }

  @Test
  fun attentionProfile_computesPersonalAttentionAndBucketCompletion() {
    val now = 1_700_000_000_000L
    val events =
      listOf(
        ListeningEventEntity(
          episodeSlug = "ep1",
          seriesSlug = "s1",
          language = "english",
          hourOfDay = 9,
          durationMs = 1_200_000L, // 20m
          listenedMs = 1_100_000L, // 18m completed
          completed = true,
          recordedAt = now - 86_400_000L,
        ),
        ListeningEventEntity(
          episodeSlug = "ep2",
          seriesSlug = "s2",
          language = "english",
          hourOfDay = 9,
          durationMs = 1_500_000L, // 25m
          listenedMs = 1_400_000L, // 23m completed
          completed = true,
          recordedAt = now - 43_200_000L,
        ),
        ListeningEventEntity(
          episodeSlug = "ep3",
          seriesSlug = "s3",
          language = "english",
          hourOfDay = 21,
          durationMs = 5_400_000L, // 90m marathon abandoned early
          listenedMs = 300_000L,
          completed = false,
          recordedAt = now - 3_600_000L,
        ),
      )
    val attention =
      RecommendationScoringBrain.computeAttentionProfile(
        events,
        emptyList(),
        timeBucket = 0,
        nowMs = now,
      )
    assertTrue(attention.mediumCompletionRate > attention.marathonCompletionRate)
    val medFit = RecommendationScoringBrain.computeAttentionDurationFit(1_320_000L, attention)
    val marathonFit = RecommendationScoringBrain.computeAttentionDurationFit(6_000_000L, attention)
    assertTrue(medFit > marathonFit)
  }

  @Test
  fun instantSkipAndRewindSignals_updateDualTimescaleAndCreatorScores() {
    val now = 1_700_000_000_000L
    val events =
      listOf(
        // Instant <10s skip on hype creator 10m ago
        ListeningEventEntity(
          episodeSlug = "ytv:bad1",
          seriesSlug = "ytch:@HypeShow",
          language = "english",
          hourOfDay = 8,
          durationMs = 2_400_000L,
          listenedMs = 5_000L,
          completed = false,
          recordedAt = now - 600_000L,
          signalType = "SKIP_INSTANT",
          creatorKey = "@hypeshow",
        ),
        // Deep listen + 2 rewinds on mindfulness show 5m ago
        ListeningEventEntity(
          episodeSlug = "ytv:good1",
          seriesSlug = "ytch:@CalmMind",
          language = "english",
          hourOfDay = 8,
          durationMs = 3_600_000L,
          listenedMs = 1_800_000L,
          completed = false,
          recordedAt = now - 300_000L,
          signalType = "REPLAY_MOMENT",
          playbackSpeed = 1.5f,
          rewindCount = 2,
          creatorKey = "@calmmind",
        ),
      )
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = events,
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup =
          mapOf(
            "ytch:@HypeShow" to
              DiscourseSeries("ytch:@HypeShow", "Naval Psychology", "english", 0, null),
            "ytch:@CalmMind" to
              DiscourseSeries(
                "ytch:@CalmMind",
                "Meditation Stillness Consciousness",
                "english",
                0,
                null,
              ),
          ),
        timeBucket = 0,
        nowMs = now,
      )
    assertTrue("ytv:bad1" in profile.skippedSlugsRecent)
    assertTrue((profile.creatorScores["@calmmind"] ?: 0f) > 0f)
    assertTrue((profile.creatorScores["@hypeshow"] ?: 0f) < 0f)
    assertTrue((profile.sessionThemes["meditation_zen"] ?: 0f) > 0f)
  }

  @Test
  fun standoutOshoSelector_picksMiddleRichEpisodeOverShortEp1() {
    val series = DiscourseSeries("vedanta-series", "Vedanta Seven Steps", "english", 10, null)
    val episodes =
      (1..10).map { idx ->
        DiscourseEpisode(
          slug = "ep-$idx",
          seriesSlug = "vedanta-series",
          seriesTitle = "Vedanta Seven Steps",
          title = if (idx == 5) "Vedanta Meditation and Silence" else "Vedanta Talk $idx",
          index = idx,
          durationText = if (idx == 1) "12:00" else "58:00",
          durationMs = if (idx == 1) 720_000L else 3_480_000L,
          audioUrl = "https://cdn.example.com/$idx.mp3",
          imageUrl = null,
          description =
            if (idx == 5) {
              "Osho answers a deep seeker question on effortless witnessing, stillness, and awareness beyond thought and meditation."
            } else "",
        )
      }
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = listOf(SearchHistoryEntity("meditation stillness")),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 0,
      )
    val cachedAudio =
      mapOf(
        "ep-1" to
          EpisodeCacheEntity(
            "ep-1",
            "vedanta-series",
            "Vedanta",
            "Talk 1",
            1,
            "12:00",
            720_000L,
            "u1",
            null,
            audioBitrateKbps = 48,
          ),
        "ep-5" to
          EpisodeCacheEntity(
            "ep-5",
            "vedanta-series",
            "Vedanta",
            "Talk 5",
            5,
            "58:00",
            3_480_000L,
            "u5",
            null,
            audioBitrateKbps = 128,
          ),
      )
    val selected =
      RecommendationScoringBrain.selectStandoutOshoEpisode(series, episodes, profile, cachedAudio)
    assertNotNull(selected)
    assertEquals("ep-5", selected!!.first.slug)
  }

  @Test
  fun slopFirewall_rejectsAiSummariesAndClickbaitAndKeepsHumanTalks() {
    assertTrue(
      YouTubeSpokenClient.isSlopOrClickbait(
        "Atomic Habits Full Audiobook (AI Voice)",
        "Audio Summary",
        900L,
        isAudiobookContext = true,
      )
    )
    assertTrue(
      YouTubeSpokenClient.isSlopOrClickbait(
        "Psychology of Seduction: 3 Steps to Dominate",
        "RandomHustle",
        1800L,
      )
    )
    assertTrue(
      YouTubeSpokenClient.isSlopOrClickbait("Make 2027 Your Year!!", "Clickbait Channel", 1400L)
    )
    assertTrue(
      YouTubeSpokenClient.isSlopOrClickbait(
        "SHOCKING SECRET TRICK TO GET RICH FAST NOW",
        "FakeCoach",
        1200L,
      )
    )
    assertFalse(
      YouTubeSpokenClient.isSlopOrClickbait(
        "Why Silence Transforms Human Consciousness",
        "Acharya Prashant",
        3_200L,
      )
    )
    assertFalse(
      YouTubeSpokenClient.isSlopOrClickbait(
        "Meditations by Marcus Aurelius (Complete Audiobook)",
        "Vox Stoica",
        14_400L,
        isAudiobookContext = true,
      )
    )
  }

  @Test
  fun coldStartProfiles_divergeOnLaunchZeroByOnboardingSeedsAndLanguage() {
    val foundersProfile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 0,
        onboardingThemes = setOf("founders_biographies", "neuroscience_focus"),
        onboardingLanguage = "english",
        onboardingAttentionMs = 900_000L,
      )
    val vedantaProfile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 0,
        onboardingThemes = setOf("vedanta_gita", "mystics_devotion"),
        onboardingLanguage = "hindi",
        onboardingAttentionMs = 4_200_000L,
      )

    assertEquals(0.15f, foundersProfile.hindiRatio, 0.01f)
    assertEquals(0.85f, vedantaProfile.hindiRatio, 0.01f)
    assertEquals(900_000L, foundersProfile.attentionProfile.globalAttentionMedianMs)
    assertEquals(4_200_000L, vedantaProfile.attentionProfile.globalAttentionMedianMs)

    val founderScoreA =
      RecommendationScoringBrain.computeAffinityForText(
        "Startup Founder Biography Brain",
        foundersProfile,
      )
    val founderScoreB =
      RecommendationScoringBrain.computeAffinityForText(
        "Startup Founder Biography Brain",
        vedantaProfile,
      )
    val gitaScoreA =
      RecommendationScoringBrain.computeAffinityForText(
        "Bhagavad Gita Vedanta Non-Duality",
        foundersProfile,
      )
    val gitaScoreB =
      RecommendationScoringBrain.computeAffinityForText(
        "Bhagavad Gita Vedanta Non-Duality",
        vedantaProfile,
      )

    assertTrue(founderScoreA > founderScoreB)
    assertTrue(gitaScoreB > gitaScoreA)
  }

  @Test
  fun coldStartSeedWeight_decaysAsRealEngagedPlaysGrow() {
    val zeroPlays =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 0,
        onboardingThemes = setOf("stoic_philosophy"),
        onboardingLanguage = "english",
        onboardingAttentionMs = 1_800_000L,
      )
    val now = 1_700_000_000_000L
    val earnedEvents =
      (1..10).map { i ->
        ListeningEventEntity(
          episodeSlug = "ep-$i",
          seriesSlug = "s-med-$i",
          language = "hindi",
          hourOfDay = 8,
          durationMs = 2_400_000L,
          listenedMs = 2_100_000L,
          completed = true,
          recordedAt = now - i * 3_600_000L,
          creatorKey = "@osho",
        )
      }
    val tenPlays =
      RecommendationScoringBrain.buildInterestProfile(
        events = earnedEvents,
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup =
          (1..10).associate { i ->
            "s-med-$i" to DiscourseSeries("s-med-$i", "Meditation Zen Awareness", "hindi", 20, null)
          },
        timeBucket = 0,
        nowMs = now,
        onboardingThemes = setOf("stoic_philosophy"),
        onboardingLanguage = "english",
        onboardingAttentionMs = 1_800_000L,
      )

    val stoicBefore = zeroPlays.themeScores["stoic_philosophy"] ?: 0f
    val stoicAfter = tenPlays.themeScores["stoic_philosophy"] ?: 0f
    assertTrue(stoicBefore > stoicAfter)
    assertEquals("meditation_zen", tenPlays.topThemes.firstOrNull())
  }

  @Test
  fun profileManager_isolatesStorageNamesAndComputesInitials() {
    assertEquals("osho_stream.db", ProfileManager.dbNameForProfile("default"))
    assertEquals("osho_stream_prefs", ProfileManager.prefsNameForProfile("default"))
    assertEquals("osho_disk_lru", ProfileManager.diskCacheFolderForProfile("default"))

    val secondId = "aarav_9f1a2b"
    assertEquals("osho_stream_aarav_9f1a2b.db", ProfileManager.dbNameForProfile(secondId))
    assertEquals("osho_prefs_aarav_9f1a2b", ProfileManager.prefsNameForProfile(secondId))
    assertEquals("osho_disk_lru_aarav_9f1a2b", ProfileManager.diskCacheFolderForProfile(secondId))

    assertEquals("AA", ProfileManager.computeInitials("Aarav"))
    assertEquals("AS", ProfileManager.computeInitials("Aarav Sharma"))
  }

  @Test
  fun rankQueueRecommendations_respectsVibeFiltersSlopAndRelatedGraph() {
    val current =
      DiscourseEpisode(
        slug = "ytv:cur1",
        seriesSlug = "ytch:@AcharyaPrashant",
        seriesTitle = "Acharya Prashant",
        title = "Vedanta and Bhagavad Gita Inquiry",
        index = 1,
        durationText = "38:00",
        durationMs = 2_280_000L,
        audioUrl = "ytv:cur1",
        imageUrl = null,
      )
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 0,
        onboardingThemes = setOf("vedanta_gita", "meditation_zen"),
        onboardingLanguage = "hindi",
        onboardingAttentionMs = 2_100_000L,
      )
    val slopTalk =
      DiscourseEpisode(
        "ytv:slop1",
        "ytch:@Fake",
        "Fake",
        "SHOCKING SECRET TRICK NOW!!",
        1,
        "10:00",
        600_000L,
        "ytv:slop1",
        null,
      )
    val alreadyQueued =
      DiscourseEpisode(
        "ytv:q1",
        "ytch:@AcharyaPrashant",
        "Acharya Prashant",
        "Vedanta Q1",
        2,
        "20:00",
        1_200_000L,
        "ytv:q1",
        null,
      )
    val shortMatch =
      DiscourseEpisode(
        "ytv:short1",
        "ytch:@OtherSage",
        "Swami Sarvapriyananda",
        "Short Vedanta Clarity",
        3,
        "14:00",
        840_000L,
        "ytv:short1",
        null,
      )
    val deepMatch =
      DiscourseEpisode(
        "ytv:deep1",
        "ytch:@OtherSage2",
        "Osho Hindi",
        "Deep Ashtavakra Gita Meditation",
        4,
        "55:00",
        3_300_000L,
        "ytv:deep1",
        null,
      )
    val sameSpeaker =
      DiscourseEpisode(
        "ytv:sp1",
        "ytch:@AcharyaPrashant",
        "Acharya Prashant",
        "Understanding Ego and Silence",
        5,
        "32:00",
        1_920_000L,
        "ytv:sp1",
        null,
      )
    val candidates = listOf(slopTalk, alreadyQueued, shortMatch, deepMatch, sameSpeaker)

    val bestRanked =
      RecommendationScoringBrain.rankQueueRecommendations(
        currentEpisode = current,
        candidates = candidates,
        profile = profile,
        excludeSlugs = setOf("ytv:q1"),
        relatedTargetIds = setOf("ytv:short1"),
        vibeFilter = "best",
      )
    assertTrue(slopTalk !in bestRanked)
    assertTrue(alreadyQueued !in bestRanked)
    assertEquals(3, bestRanked.size)

    val shortRanked =
      RecommendationScoringBrain.rankQueueRecommendations(
        currentEpisode = current,
        candidates = candidates,
        profile = profile,
        excludeSlugs = setOf("ytv:q1"),
        vibeFilter = "short",
      )
    assertEquals("ytv:short1", shortRanked.first().slug)

    val deepRanked =
      RecommendationScoringBrain.rankQueueRecommendations(
        currentEpisode = current,
        candidates = candidates,
        profile = profile,
        excludeSlugs = setOf("ytv:q1"),
        vibeFilter = "deep",
      )
    assertEquals("ytv:deep1", deepRanked.first().slug)

    val sameSpeakerRanked =
      RecommendationScoringBrain.rankQueueRecommendations(
        currentEpisode = current,
        candidates = candidates,
        profile = profile,
        excludeSlugs = setOf("ytv:q1"),
        vibeFilter = "same_speaker",
      )
    assertEquals("ytv:sp1", sameSpeakerRanked.first().slug)
  }

  @Test
  fun scrubbedFalseComplete_isDownWeightedComparedToGenuineListen() {
    val now = 1_760_000_000_000L
    val scrubbedEvent =
      ListeningEventEntity(
        episodeSlug = "ytv:scrubbed",
        seriesSlug = "philosophy-series",
        language = "english",
        hourOfDay = 10,
        durationMs = 3_600_000L,
        listenedMs = 40_000L, // far below 55%
        completed = true,
        recordedAt = now - 1_000L,
        signalType = "COMPLETE",
        forwardJumpCount = 8,
        creatorKey = "scrubcreator",
      )
    val genuineEvent =
      ListeningEventEntity(
        episodeSlug = "ytv:genuine",
        seriesSlug = "ashtavakra-mahagita",
        language = "hindi",
        hourOfDay = 10,
        durationMs = 3_600_000L,
        listenedMs = 3_200_000L,
        completed = true,
        recordedAt = now - 1_000L,
        signalType = "COMPLETE",
        forwardJumpCount = 1,
        creatorKey = "osho",
      )
    val seriesLookup =
      mapOf(
        "philosophy-series" to
          DiscourseSeries("philosophy-series", "Philosophy & Stoic Logic", "english", 10, null),
        "ashtavakra-mahagita" to
          DiscourseSeries("ashtavakra-mahagita", "Ashtavakra Mahagita Vedanta", "hindi", 10, null),
      )
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = listOf(scrubbedEvent, genuineEvent),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = seriesLookup,
        timeBucket = 0,
        nowMs = now,
      )
    assertTrue(
      (profile.creatorScores["osho"] ?: 0f) > (profile.creatorScores["scrubcreator"] ?: 0f)
    )
  }

  @Test
  fun rankWithStickyAndMmr_deduplicatesReuploadedTitlesAndRespectsGlobalBudget() {
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 0,
        onboardingThemes = setOf("vedanta_gita"),
      )
    val orig =
      DiscourseEpisode(
        "ytv:a1",
        "ytch:@ChannelA",
        "Channel A",
        "What is Awareness (Full Video)",
        1,
        "32:00",
        1_920_000L,
        "ytv:a1",
        null,
      )
    val reupload =
      DiscourseEpisode(
        "ytv:b1",
        "ytch:@FanChannelB",
        "Fan Channel B",
        "What is Awareness [Official]",
        2,
        "32:00",
        1_920_000L,
        "ytv:b1",
        null,
      )
    val distinctTalk =
      DiscourseEpisode(
        "ytv:c1",
        "ytch:@ChannelC",
        "Channel C",
        "Gita Chapter 2 Deep Inquiry",
        3,
        "40:00",
        2_400_000L,
        "ytv:c1",
        null,
      )

    val globalBudget = HashMap<String, Int>()
    val ranked =
      RecommendationScoringBrain.rankWithStickyAndMmr(
        candidates = listOf(orig, reupload, distinctTalk),
        impressionsByKey = emptyMap(),
        engagedKeys = emptySet(),
        dislikedKeys = emptySet(),
        profile = profile,
        maxResults = 5,
        maxPerCreator = 2,
        itemKey = { it.slug },
        creatorKey = { it.seriesTitle },
        textForThemes = { "${it.title} ${it.seriesTitle}" },
        relatedLift = { 0.3f },
        freshness = { 0.8f },
        languageFit = { 1.0f },
        globalUsedCreators = globalBudget,
        maxGlobalCreator = 4,
        titleKeyProvider = { it.title },
      )
    assertEquals(2, ranked.size)
    assertTrue(ranked.any { it.slug == "ytv:c1" })
  }

  @Test
  fun selectStandoutOshoEpisode_continuesInProgressSeriesBeforeJumpingToMiddle() {
    val now = 1_760_000_000_000L
    val events =
      (1..5).map { i ->
        ListeningEventEntity(
          episodeSlug = "s1-$i",
          seriesSlug = "s1",
          language = "hindi",
          hourOfDay = 9,
          durationMs = 2_400_000L,
          listenedMs = 1_500_000L,
          completed = i < 5,
          recordedAt = now - i * 1_000L,
        )
      }
    val series = DiscourseSeries("s1", "Vigyan Bhairav Tantra", "hindi", 8, null)
    val episodes =
      (1..8).map { idx ->
        DiscourseEpisode(
          "s1-$idx",
          "s1",
          "Vigyan Bhairav Tantra",
          "Discourse #$idx",
          idx,
          "42:00",
          2_520_000L,
          "https://cdn.osho.com/$idx.mp3",
          null,
        )
      }
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = events,
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = mapOf("s1" to series),
        timeBucket = 0,
        nowMs = now,
      )
    val selected =
      RecommendationScoringBrain.selectStandoutOshoEpisode(
        series = series,
        episodes = episodes,
        profile = profile,
        completedSlugs = setOf("s1-1", "s1-2"),
        inProgressEpisodeSlug = "s1-3",
      )
    assertNotNull(selected)
    assertEquals("s1-3", selected!!.first.slug)
    assertTrue(selected.second.startsWith("Continue Part #3"))
  }

  @Test
  fun explainPickReason_highlightsMatchedThemeAndPace() {
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 0,
        onboardingThemes = setOf("meditation_zen"),
        onboardingAttentionMs = 2_400_000L,
      )
    val reason =
      RecommendationScoringBrain.explainPickReason(
        title = "Mindfulness & Zen Silence",
        creator = "Osho",
        durationMs = 2_100_000L,
        profile = profile,
      )
    assertTrue(reason.contains("35m"))
    assertTrue(reason.contains("40m"))
  }

  @Test
  fun queueShaper_prevents300ChannelDumpAndCapsOrderedSeriesTo15() {
    val channelEps =
      (1..300).map { i ->
        DiscourseEpisode(
          slug = "ytv:ep$i",
          seriesSlug = "ytch:@SyllabuswithRohit",
          seriesTitle = "SyllabuswithRohit",
          title = "Philosophy Talk $i",
          index = i,
          durationText = "45:00",
          durationMs = 2_700_000L,
          audioUrl = "ytv:ep$i",
          imageUrl = null,
          sourceType = ContentSource.YOUTUBE_CHANNEL,
        )
      }
    val manualEp =
      DiscourseEpisode(
        slug = "ytv:manual1",
        seriesSlug = "ytch:@AcharyaPrashant",
        seriesTitle = "Acharya Prashant",
        title = "Pinned Talk",
        index = 1,
        durationText = "20:00",
        durationMs = 1_200_000L,
        audioUrl = "ytv:manual1",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
      )

    // Playing 1 video from a 300-episode YouTube channel should NOT queue all 300 uploads!
    val channelQueue =
      com.oshostream.app.player.QueueShaper.shapePlayQueue(
        episode = channelEps[0],
        suppliedQueue = channelEps,
        existingQueue = listOf(manualEp),
        manualQueueSlugs = setOf(manualEp.slug),
        sourceSlug = "ytch:@SyllabuswithRohit",
      )
    assertEquals(2, channelQueue.size)
    assertEquals("ytv:ep1", channelQueue[0].slug)
    assertEquals("ytv:manual1", channelQueue[1].slug)

    // Playing an ordered Osho discourse series with 60 talks caps cleanly at 15 (1 current + 14
    // upcoming)
    val oshoSeriesEps =
      (1..60).map { i ->
        DiscourseEpisode(
          slug = "gita-$i",
          seriesSlug = "gita-darshan",
          seriesTitle = "Gita Darshan",
          title = "Pravachan $i",
          index = i,
          durationText = "60:00",
          durationMs = 3_600_000L,
          audioUrl = "https://cdn.oshoworld.com/$i.mp3",
          imageUrl = null,
          sourceType = ContentSource.OSHO_WORLD,
        )
      }
    val oshoQueue =
      com.oshostream.app.player.QueueShaper.shapePlayQueue(
        episode = oshoSeriesEps[9],
        suppliedQueue = oshoSeriesEps,
        existingQueue = emptyList(),
        manualQueueSlugs = emptySet(),
        sourceSlug = "gita-darshan",
      )
    assertEquals(com.oshostream.app.player.QueueShaper.MAX_TOTAL_QUEUE_SIZE, oshoQueue.size)
    assertEquals("gita-10", oshoQueue.first().slug)
    assertEquals(
      "gita-${9 + com.oshostream.app.player.QueueShaper.MAX_TOTAL_QUEUE_SIZE}",
      oshoQueue.last().slug,
    )

    // Standalone tap drops stale non-manual items from a prior 300-item queue
    val standaloneQueue =
      com.oshostream.app.player.QueueShaper.shapePlayQueue(
        episode = channelEps[5],
        suppliedQueue = emptyList(),
        existingQueue = oshoQueue + manualEp,
        manualQueueSlugs = setOf(manualEp.slug),
        sourceSlug = null,
      )
    assertEquals(listOf("ytv:ep6", "ytv:manual1"), standaloneQueue.map { it.slug })
  }

  @Test
  fun rankQueueRecommendations_prioritizesDiversityAndCapped14Items() {
    val current =
      DiscourseEpisode(
        slug = "ytv:cur_hin",
        seriesSlug = "ytch:@SyllabuswithRohit",
        seriesTitle = "SyllabuswithRohit",
        title = "The Consolation of Philosophy (Hindi)",
        index = 1,
        durationText = "90:00",
        durationMs = 5_400_000L,
        audioUrl = "ytv:cur_hin",
        imageUrl = null,
        language = "hindi",
        sourceType = ContentSource.YOUTUBE_CHANNEL,
      )
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 0,
        onboardingThemes = setOf("vedanta_gita", "meditation_zen"),
        onboardingLanguage = "hindi",
        onboardingAttentionMs = 2_400_000L,
      )
    val candidates =
      (1..30).map { i ->
        DiscourseEpisode(
          slug = "ytv:cand$i",
          seriesSlug = "ytch:@Creator${i % 15}",
          seriesTitle = "Creator ${i % 15}",
          title = "Philosophy Darshan $i (Hindi)",
          index = i,
          durationText = "35:00",
          durationMs = 2_100_000L,
          audioUrl = "ytv:cand$i",
          imageUrl = null,
          language = "hindi",
          sourceType = ContentSource.YOUTUBE_CHANNEL,
        )
      }
    val ranked =
      RecommendationScoringBrain.rankQueueRecommendations(
        currentEpisode = current,
        candidates = candidates,
        profile = profile,
        vibeFilter = "best",
        maxResults = 14,
      )
    assertEquals(14, ranked.size)
    val uniqueCreators = ranked.map { it.seriesSlug }.distinct().size
    assertTrue(uniqueCreators >= 10)
  }

  @Test
  fun rankQueueRecommendations_enforcesHardVibeContractsAndCrossSessionSignals() {
    val now = 1_765_000_000_000L
    val current =
      DiscourseEpisode(
        slug = "ytv:raj_now",
        seriesSlug = "ytch:@rajshamani",
        seriesTitle = "Raj Shamani",
        title = "You Can Change Your Emotional Patterns",
        index = 1,
        durationText = "2:30:40",
        durationMs = 9_040_000L,
        audioUrl = "ytv:raj_now",
        imageUrl = null,
        creatorHandle = "@rajshamani",
        sourceType = ContentSource.YOUTUBE_CHANNEL,
      )
    val rajSameByName =
      DiscourseEpisode(
        slug = "ytv:raj_2",
        seriesSlug = "ytv:raj_2",
        seriesTitle = "Raj Shamani",
        title = "Neuroscience & Emotional Clarity",
        index = 2,
        durationText = "1:02:00",
        durationMs = 3_720_000L,
        audioUrl = "ytv:raj_2",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_VIDEO,
      )
    val oshoOther =
      DiscourseEpisode(
        slug = "living-tao-03",
        seriesSlug = "living-tao",
        seriesTitle = "Living Tao",
        title = "Living Tao 03",
        index = 3,
        durationText = "1:24:15",
        durationMs = 5_055_000L,
        audioUrl = "https://cdn.example/tao03.mp3",
        imageUrl = null,
        sourceType = ContentSource.OSHO_WORLD,
      )
    val advaitMedium =
      DiscourseEpisode(
        slug = "ytv:adv1",
        seriesSlug = "ytch:@AdvaitAnkit",
        seriesTitle = "Advait Ankit",
        title = "Carl Jung: Analytical Psychology",
        index = 1,
        durationText = "35:41",
        durationMs = 2_141_000L,
        audioUrl = "ytv:adv1",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
      )
    val quickTalk =
      DiscourseEpisode(
        slug = "ytv:q20",
        seriesSlug = "ytch:@OtherThinker",
        seriesTitle = "Think School",
        title = "Stoic Discipline in 18 Minutes",
        index = 1,
        durationText = "18:00",
        durationMs = 1_080_000L,
        audioUrl = "ytv:q20",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
      )
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events = emptyList(),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 1,
        downloads =
          listOf(
            DownloadEntity(
              episodeSlug = "ytv:dl_hinglish",
              seriesSlug = "ytch:@rajshamani",
              seriesTitle = "Raj Shamani",
              episodeTitle = "Manas aur Jeevan Samvad Podcast",
              audioUrl = "",
              localPath = "/tmp/dl.mp3",
              fileSizeBytes = 1024L,
              durationMs = 1_800_000L,
              imageUrl = null,
              downloadedAt = now - 86_400_000L,
            )
          ),
        recentTransitions =
          listOf(
            ListeningTransitionEntity(
              edgeKey = "ytch:@rajshamani::ytch:@OtherThinker",
              fromKey = "ytch:@rajshamani",
              toKey = "ytch:@OtherThinker",
              transitionKind = "creator",
              count = 4,
              lastAt = now - 3_600_000L,
            )
          ),
        nowMs = now,
      )
    assertTrue((profile.transitionTargets["otherthinker"] ?: 0f) > 0f)
    assertTrue(profile.hindiRatio >= 0.5f)

    val candidates = listOf(rajSameByName, oshoOther, advaitMedium, quickTalk)

    val sameSpeakerList =
      RecommendationScoringBrain.rankQueueRecommendations(
        currentEpisode = current,
        candidates = candidates,
        profile = profile,
        vibeFilter = "same_speaker",
      )
    assertEquals(listOf("ytv:raj_2"), sameSpeakerList.map { it.slug })

    val deepList =
      RecommendationScoringBrain.rankQueueRecommendations(
        currentEpisode = current,
        candidates = candidates,
        profile = profile,
        vibeFilter = "deep",
      )
    assertTrue(deepList.isNotEmpty())
    assertTrue(deepList.all { it.durationMs >= 2_700_000L })
    assertTrue(deepList.none { it.slug == "ytv:adv1" || it.slug == "ytv:q20" })

    val shortList =
      RecommendationScoringBrain.rankQueueRecommendations(
        currentEpisode = current,
        candidates = candidates,
        profile = profile,
        vibeFilter = "short",
      )
    assertEquals(listOf("ytv:q20"), shortList.map { it.slug })
  }

  @Test
  fun discoveryBundle_forceRefreshWithinWarmWindow_reusesMemorySnapshotWithoutNetworkStall() =
    kotlinx.coroutines.runBlocking {
      var networkHits = 0
      val client =
        okhttp3.OkHttpClient.Builder()
          .addInterceptor { chain ->
            networkHits++
            okhttp3.Response.Builder()
              .request(chain.request())
              .protocol(okhttp3.Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(
                okhttp3.ResponseBody.create(
                  null,
                  """{"schema_version":2,"generated_at":"${java.time.Instant.now()}","trending_podcasts":[]}""",
                )
              )
              .build()
          }
          .build()
      val repo =
        DiscoveryCandidateRepository(
          httpClient = client,
          bundleUrlProvider = { "https://example.com/discovery/latest_v2.json" },
        )
      val first = repo.fetchBundleOrNull(forceRefresh = false)
      assertNotNull(first)
      assertEquals(1, networkHits)

      // Rapid pull-to-refresh reuses fresh <30s memory bundle cleanly with 0 blocking network hits
      val second = repo.fetchBundleOrNull(forceRefresh = true)
      assertNotNull(second)
      assertEquals(1, networkHits)
    }
}
