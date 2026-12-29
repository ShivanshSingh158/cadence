package echo.music.iad1tya.podcast

import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import echo.music.iad1tya.db.entities.PodcastFeedItemEntity
import echo.music.iad1tya.utils.EpisodeDateFormatter
import echo.music.iad1tya.viewmodels.PodcastsViewModel
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectYouTubeArchitectureTest {

  private fun song(id: String, title: String, author: String, durationSec: Int = 1800) =
    SongItem(
      id = id,
      title = title,
      artists = listOf(Artist(name = author, id = "UC_$author")),
      duration = durationSec,
      thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
    )

  @Test
  fun topicClustererBuildsOnlyPersonalShelvesWithAtLeastThreeItems() {
    val items =
      listOf(
        song("1", "Nifty Stock Market Crash Explained", "FinnovationZ"),
        song("2", "Best Mutual Fund Investing Strategy", "Think School"),
        song("3", "Startup Revenue Case Study Billion", "Raj Shamani"),
        song("4", "Ancient Maurya Empire History", "SyllabuswithRohit"),
        song("5", "British Raj Partition History", "SyllabuswithRohit"),
      )
    val shelves = PersonalPodcastTopicClusterer.cluster(items, minItemsPerShelf = 3)
    assertEquals(1, shelves.size)
    assertEquals("Business & Finance", shelves.first().topic)
    assertEquals(3, shelves.first().items.size)
  }

  @Test
  fun topicClustererRespectsExcludedHeroIds() {
    val items =
      listOf(
        song("1", "Nifty Stock Market Crash", "FinnovationZ"),
        song("2", "Startup Funding Money", "Think School"),
        song("3", "Tax Planning Finance", "FinnovationZ"),
      )
    val shelves =
      PersonalPodcastTopicClusterer.cluster(
        items = items,
        minItemsPerShelf = 3,
        excludeVideoIds = setOf("1"),
      )
    assertTrue(shelves.isEmpty())
  }

  @Test
  fun directFeedGateDisablesGenericHomeWhenSignedInWithPersonalFeed() {
    assertFalse(
      PodcastsViewModel.shouldUseGenericHomeDiscovery(
        isSignedIn = true,
        followedCount = 2,
        subscriptionItemCount = 0,
      ),
    )
    assertFalse(
      PodcastsViewModel.shouldUseGenericHomeDiscovery(
        isSignedIn = true,
        followedCount = 0,
        subscriptionItemCount = 10,
      ),
    )
    assertTrue(
      PodcastsViewModel.shouldUseGenericHomeDiscovery(
        isSignedIn = false,
        followedCount = 5,
        subscriptionItemCount = 20,
      ),
    )
    assertTrue(
      PodcastsViewModel.shouldUseGenericHomeDiscovery(
        isSignedIn = true,
        followedCount = 0,
        subscriptionItemCount = 0,
      ),
    )
  }

  @Test
  fun heroFreezePreventsScrollYankWhenScrolledDown() {
    val newest =
      PodcastFeedItemEntity(
        videoId = "new_arrival",
        channelId = "UC1",
        channelName = "News Pinch",
        title = "Latest",
        publishedAtMs = 2000L,
      )
    val pinned =
      PodcastFeedItemEntity(
        videoId = "old_pinned",
        channelId = "UC2",
        channelName = "Shubhankar Mishra",
        title = "Original",
        publishedAtMs = 1000L,
      )
    val kept =
      PodcastsViewModel.selectPinnedHero(
        followedItems = listOf(newest, pinned),
        pinnedVideoId = "old_pinned",
        isUserScrolledDown = true,
      )
    assertEquals("old_pinned", kept?.videoId)

    val refreshed =
      PodcastsViewModel.selectPinnedHero(
        followedItems = listOf(newest, pinned),
        pinnedVideoId = "old_pinned",
        isUserScrolledDown = false,
      )
    assertEquals("new_arrival", refreshed?.videoId)
  }

  @Test
  fun isoTimestampFormatsCleanlyWithoutFlashingRawIso() {
    val today = LocalDate.of(2026, 12, 28)
    assertEquals(
      "Today",
      EpisodeDateFormatter.formatSmartEpisodeDate(
        rawDate = "2026-12-28T08:11:47+00:00",
        today = today,
        zoneId = ZoneOffset.UTC,
      ),
    )
    assertEquals(
      "Yesterday",
      EpisodeDateFormatter.formatSmartEpisodeDate(
        rawDate = "2026-12-27T21:00:00+00:00",
        today = today,
        zoneId = ZoneOffset.UTC,
      ),
    )
  }

  @Test
  fun upNextEngineTriggersOnlyForPodcastAndFiltersProperly() {
    assertFalse(PodcastUpNextEngine.shouldFetchMore(isPodcast = false, mediaItemCount = 1, currentIndex = 0))
    assertTrue(PodcastUpNextEngine.shouldFetchMore(isPodcast = true, mediaItemCount = 1, currentIndex = 0))
    assertTrue(PodcastUpNextEngine.shouldFetchMore(isPodcast = true, mediaItemCount = 5, currentIndex = 3))
    assertFalse(PodcastUpNextEngine.shouldFetchMore(isPodcast = true, mediaItemCount = 10, currentIndex = 2))

    val filtered =
      PodcastUpNextEngine.filterCandidates(
        candidates =
          listOf(
            song("seed", "Seed", "Creator"),
            song("dup", "Already queued", "Creator"),
            song("fin", "Already finished", "Creator"),
            song("short", "Quick clip", "Creator", durationSec = 90),
            song("hidden", "Blocked channel ep", "BadChannel"),
            song("topic", "US Breaking News live", "News"),
            song("good1", "Deep dive conversation on philosophy", "Think School", durationSec = 2400),
          ),
        seedVideoId = "seed",
        existingQueuedIds = setOf("dup"),
        finishedIds = setOf("fin"),
        hiddenChannelKeys = setOf("badchannel"),
        dismissedEpisodeIds = emptySet(),
        blockedTopics = setOf("breaking news"),
      )
    assertEquals(listOf("good1"), filtered.map { it.id })
  }

  @Test
  fun mediaPrefetcherRequiresWifiNonPowerSaveAndFreeSpace() {
    assertTrue(
      PodcastMediaPrefetcher.shouldPrefetchHeavyMedia(
        isOnWifiOrUnmetered = true,
        isPowerSaveMode = false,
        freeDiskBytes = 3L * 1024L * 1024L * 1024L,
      ),
    )
    assertFalse(
      PodcastMediaPrefetcher.shouldPrefetchHeavyMedia(
        isOnWifiOrUnmetered = false,
        isPowerSaveMode = false,
        freeDiskBytes = 5L * 1024L * 1024L * 1024L,
      ),
    )
    assertFalse(
      PodcastMediaPrefetcher.shouldPrefetchHeavyMedia(
        isOnWifiOrUnmetered = true,
        isPowerSaveMode = true,
        freeDiskBytes = 5L * 1024L * 1024L * 1024L,
      ),
    )
    assertFalse(
      PodcastMediaPrefetcher.shouldPrefetchHeavyMedia(
        isOnWifiOrUnmetered = true,
        isPowerSaveMode = false,
        freeDiskBytes = 500L * 1024L * 1024L,
      ),
    )
  }

  @Test
  fun swrFeedUiStateWindowMatches30mFreshAnd7dStale() {
    val now = 1_700_000_000_000L
    val fresh = PodcastHomeSnapshotCache.FeedUiState(savedAtMs = now - 10 * 60_000L)
    assertTrue(fresh.isFresh(now))
    assertTrue(fresh.isWithinMaxStale(now))

    val stale = PodcastHomeSnapshotCache.FeedUiState(savedAtMs = now - 45 * 60_000L)
    assertFalse(stale.isFresh(now))
    assertTrue(stale.isWithinMaxStale(now))

    val expired = PodcastHomeSnapshotCache.FeedUiState(savedAtMs = now - 8L * 24 * 60 * 60_000L)
    assertFalse(expired.isFresh(now))
    assertFalse(expired.isWithinMaxStale(now))
  }

  @Test
  fun sessionSnapshotRoundTripsAndHandlesCorruption() {
    val tmp = File.createTempFile("podcast_snap_test", ".json")
    try {
      PodcastSessionSnapshot.setFileForTest(tmp)
      PodcastSessionSnapshot.write(
        context = null,
        data =
          PodcastSessionSnapshotData(
            videoId = "abc123",
            title = "Episode One",
            showTitle = "Raj Shamani",
            mediaMode = "VIDEO",
            positionMs = 123_456L,
            durationMs = 3_600_000L,
            playbackSpeed = 1.5f,
            activeChapterIndex = 2,
            transcriptCached = true,
            upNextRelatedIds = listOf("r1", "r2", "r1"),
            savedAtMs = 1_700_000_000_000L,
          ),
        force = true,
      )
      PodcastSessionSnapshot.setFileForTest(tmp) // force disk re-read
      val restored = PodcastSessionSnapshot.read(null)
      assertNotNull(restored)
      assertEquals("abc123", restored?.videoId)
      assertEquals("VIDEO", restored?.mediaMode)
      assertEquals(123_456L, restored?.positionMs)
      assertEquals(1.5f, restored?.playbackSpeed ?: 0f, 0.001f)
      assertEquals(2, restored?.activeChapterIndex)
      assertEquals(listOf("r1", "r2"), restored?.upNextRelatedIds)

      tmp.writeText("{not valid json")
      PodcastSessionSnapshot.setFileForTest(tmp)
      assertNull(PodcastSessionSnapshot.read(null))
    } finally {
      PodcastSessionSnapshot.setFileForTest(null)
      tmp.delete()
    }
  }
}
