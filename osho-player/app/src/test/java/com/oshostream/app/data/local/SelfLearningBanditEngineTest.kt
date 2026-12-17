package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfLearningBanditEngineTest {

  @Test
  fun thompsonSamplingIsStableWithin12hWindowAndShiftsAcrossEpochs() {
    val sampleA1 = SelfLearningBanditEngine.sampleThompsonScore(14.0f, 1.5f, "ytv:ep1", 4000L)
    val sampleA2 = SelfLearningBanditEngine.sampleThompsonScore(14.0f, 1.5f, "ytv:ep1", 4000L)
    assertEquals(sampleA1, sampleA2, 0.0001f)

    val highAlpha = SelfLearningBanditEngine.sampleThompsonScore(18.0f, 1.0f, "ytv:fav", 4000L)
    val highBeta = SelfLearningBanditEngine.sampleThompsonScore(1.0f, 18.0f, "ytv:bad", 4000L)
    assertTrue(
      "Expected trusted arm ($highAlpha) > penalized arm ($highBeta)",
      highAlpha > highBeta,
    )

    val nextWindow = SelfLearningBanditEngine.sampleThompsonScore(4.0f, 4.0f, "ytv:ep1", 4001L)
    assertNotEquals(
      SelfLearningBanditEngine.sampleThompsonScore(4.0f, 4.0f, "ytv:ep1", 4000L),
      nextWindow,
    )
  }

  @Test
  fun realTimeSignalDeltaTracksSkipsCompletionsAndWatchVsListenMode() {
    val skipDelta =
      SelfLearningBanditEngine.computeRealTimeSignalDelta(
        listenedMs = 7_000L,
        durationMs = 3_600_000L,
        completed = false,
        isVideoMode = false,
        signalType = "SKIP_INSTANT",
      )
    assertEquals(0f, skipDelta.alphaDelta, 0.001f)
    assertTrue(skipDelta.betaDelta >= 1.5f)
    assertTrue(skipDelta.topicDelta < 0f)
    assertEquals(0L, skipDelta.watchVideoDeltaMs)
    assertEquals(7_000L, skipDelta.audioListenDeltaMs)

    val videoComplete =
      SelfLearningBanditEngine.computeRealTimeSignalDelta(
        listenedMs = 2_800_000L,
        durationMs = 3_000_000L,
        completed = true,
        isVideoMode = true,
        signalType = "COMPLETE",
      )
    assertTrue(videoComplete.alphaDelta >= 2.0f)
    assertEquals(0f, videoComplete.betaDelta, 0.001f)
    assertEquals(2_800_000L, videoComplete.watchVideoDeltaMs)
    assertEquals(0L, videoComplete.audioListenDeltaMs)
  }

  @Test
  fun dynamicQuerySynthesisLearnsFromSearchHistoryTopicsAndFollows() {
    val queries =
      SelfLearningBanditEngine.synthesizeDynamicDiscoveryQueries(
        searchHistory = listOf(SearchHistoryEntity(queryText = "rajdoot politics history")),
        topicVectors =
          listOf(UserTopicVectorEntity(topicId = "zen", dayAffinity = 5.2f, nightAffinity = 8.4f)),
        followedChannels =
          listOf(
            FollowedChannelEntity(
              channelId = "@DwarkeshPatel",
              channelName = "Dwarkesh Podcast",
              channelUrl = "https://youtube.com/@DwarkeshPatel",
              avatarUrl = null,
            )
          ),
        hindiRatio = 0.65f,
        isNight = true,
      )
    assertTrue(queries.any { it.contains("rajdoot politics history") })
    assertTrue(queries.any { it.contains("Dwarkesh Podcast") })
    assertFalse(queries.isEmpty())
  }

  @Test
  fun watchAndListenScoreRewardsHighRetentionMostReplayedVideoTalks() {
    val highRetentionVisual =
      DiscourseEpisode(
        slug = "ytv:visualTop",
        seriesSlug = "ytch:@DwarkeshPatel",
        seriesTitle = "Dwarkesh Podcast",
        title = "AI & Philosophy Long Form",
        index = 1,
        durationText = "58:00",
        durationMs = 3_480_000L,
        audioUrl = "ytv:visualTop",
        imageUrl = "https://i.ytimg.com/vi/visualTop/mqdefault.jpg",
        publishedDate = Instant.now().minusSeconds(48L * 3600L).toString(),
        creatorHandle = "@DwarkeshPatel",
        viewCount = 190_000L,
        velocityScore = 0.85,
        surgeRatio = 2.2f,
        retentionScore = 0.88f,
        mostReplayedPeak = 0.84f,
        isVisualPodcast = true,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
      )
    val weakStatic =
      highRetentionVisual.copy(
        slug = "ytv:weakStatic",
        velocityScore = 0.15,
        surgeRatio = 0.7f,
        retentionScore = 0.25f,
        mostReplayedPeak = 0.20f,
        isVisualPodcast = false,
      )
    val ctx = HeroRankingContext(watchVsListenRatio = 0.80f, preferredThemes = listOf("philosophy"))
    assertTrue(
      HomeScoringRanker.computeWatchAndListenScore(highRetentionVisual, ctx) >
        HomeScoringRanker.computeWatchAndListenScore(weakStatic, ctx)
    )
  }

  @Test
  fun thompsonSampling_guardsNaNAndNonPositiveParameters() {
    val s1 = SelfLearningBanditEngine.sampleThompsonScore(Float.NaN, 0f, "ytv:nan", 123L)
    val s2 =
      SelfLearningBanditEngine.sampleThompsonScore(-5f, Float.POSITIVE_INFINITY, "ytv:inf", 123L)
    assertFalse(s1.isNaN())
    assertFalse(s2.isNaN())
    assertTrue(s1 in 0f..1f)
    assertTrue(s2 in 0f..1f)
  }
}
