package echo.music.iad1tya.podcast

import echo.music.iad1tya.db.entities.PodcastFeedItemEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastFeedAssemblyTest {

  private fun item(
    id: String,
    channelId: String,
    bucket: String,
    publishedAtMs: Long,
    lang: String = "english",
  ) =
    PodcastFeedItemEntity(
      videoId = id,
      channelId = channelId,
      channelName = "Channel $channelId",
      title = "Episode $id",
      durationSec = 2400,
      publishedAtMs = publishedAtMs,
      feedBucket = bucket,
      languageHint = lang,
      cachedAtMs = publishedAtMs,
    )

  @Test
  fun hiddenChannelsNeverBlockFollowedShowsButFilterRelated() {
    val hidden = setOf("UC_NOISY")
    val entries =
      listOf(
        item("f1", "UC_NOISY", PodcastFeedItemEntity.BUCKET_FOLLOWED, 200L),
        item("r1", "UC_NOISY", PodcastFeedItemEntity.BUCKET_RELATED, 190L),
        item("r2", "UC_GOOD", PodcastFeedItemEntity.BUCKET_RELATED, 180L),
      )

    val visible =
      entries.filter { e ->
        val isFollowed = e.feedBucket == PodcastFeedItemEntity.BUCKET_FOLLOWED
        isFollowed || e.channelId !in hidden
      }

    assertEquals(listOf("f1", "r2"), visible.map { it.videoId })
  }

  @Test
  fun chronologicalUulfOrderingAndDeduplicationPreserved() {
    val raw =
      listOf(
        item("ep_old", "UC1", PodcastFeedItemEntity.BUCKET_FOLLOWED, 1_000L),
        item("ep_new", "UC1", PodcastFeedItemEntity.BUCKET_FOLLOWED, 3_000L),
        item("ep_mid", "UC1", PodcastFeedItemEntity.BUCKET_FOLLOWED, 2_000L),
        item("ep_new", "UC1", PodcastFeedItemEntity.BUCKET_RELATED, 3_000L),
      )
    val dedupedSorted =
      raw
        .sortedWith(
          compareByDescending<PodcastFeedItemEntity> {
            it.feedBucket == PodcastFeedItemEntity.BUCKET_FOLLOWED
          }.thenByDescending { it.publishedAtMs },
        )
        .distinctBy { it.videoId }

    assertEquals(listOf("ep_new", "ep_mid", "ep_old"), dedupedSorted.map { it.videoId })
    assertTrue(dedupedSorted.first().feedBucket == PodcastFeedItemEntity.BUCKET_FOLLOWED)
  }

  @Test
  fun fiveMinuteSeedThresholdIgnoresAccidentalShortTaps() {
    val thresholdMs = 5 * 60_000L
    val playedMs = listOf(12_000L, 45_000L, 299_999L, 300_000L, 1_200_000L)
    val eligible = playedMs.filter { it >= thresholdMs }
    assertEquals(listOf(300_000L, 1_200_000L), eligible)
    assertFalse(12_000L >= thresholdMs)
  }

  @Test
  fun interleaveByChannelCapsHighVolumeBurstsWithoutDroppingItems() {
    val entries =
      listOf(
        item("fp1", "", PodcastFeedItemEntity.BUCKET_RELATED, 900L).copy(channelName = "Firstpost"),
        item("fp2", "", PodcastFeedItemEntity.BUCKET_RELATED, 890L).copy(channelName = "Firstpost"),
        item("fp3", "", PodcastFeedItemEntity.BUCKET_RELATED, 880L).copy(channelName = "Firstpost"),
        item("fp4", "", PodcastFeedItemEntity.BUCKET_RELATED, 870L).copy(channelName = "Firstpost"),
        item("fp5", "", PodcastFeedItemEntity.BUCKET_RELATED, 860L).copy(channelName = "Firstpost"),
        item("ap1", "UC_APNA", PodcastFeedItemEntity.BUCKET_RELATED, 850L).copy(channelName = "Apna College"),
        item("bt1", "UC_BTECH", PodcastFeedItemEntity.BUCKET_RELATED, 840L).copy(channelName = "BTech Wallah"),
      )

    val interleaved = echo.music.iad1tya.viewmodels.PodcastsViewModel.interleaveByChannel(entries, maxPerWindow = 2)
    assertEquals(entries.size, interleaved.size)
    assertEquals(listOf("fp1", "fp2", "ap1", "bt1", "fp3", "fp4", "fp5"), interleaved.map { it.videoId })
  }
}
