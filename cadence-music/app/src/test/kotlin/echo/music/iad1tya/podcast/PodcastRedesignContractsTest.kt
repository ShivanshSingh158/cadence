package echo.music.iad1tya.podcast

import echo.music.iad1tya.App
import echo.music.iad1tya.spotify.LibrarySyncQueue
import echo.music.iad1tya.utils.PodcastSyncState
import echo.music.iad1tya.viewmodels.PodcastFeedFilter
import echo.music.iad1tya.viewmodels.sanitizeDiscoverySectionTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastRedesignContractsTest {

  @Test
  fun failedSyncUsesShortBackoffInsteadOfSixHourLockout() {
    val t0 = 1_700_000_000_000L
    // Failed 1x: blocked at +5m, allowed at +11m
    assertFalse(PodcastYouTubeSyncManager.shouldRunAutoSync(t0 + 5 * 60_000L, lastSuccessMs = 0L, lastAttemptMs = t0, failureCount = 1, force = false))
    assertTrue(PodcastYouTubeSyncManager.shouldRunAutoSync(t0 + 11 * 60_000L, lastSuccessMs = 0L, lastAttemptMs = t0, failureCount = 1, force = false))
    // Failed 2x: 20m backoff
    assertFalse(PodcastYouTubeSyncManager.shouldRunAutoSync(t0 + 15 * 60_000L, lastSuccessMs = 0L, lastAttemptMs = t0, failureCount = 2, force = false))
    assertTrue(PodcastYouTubeSyncManager.shouldRunAutoSync(t0 + 21 * 60_000L, lastSuccessMs = 0L, lastAttemptMs = t0, failureCount = 2, force = false))
    // Successful sync waits 6h unless forced
    assertFalse(PodcastYouTubeSyncManager.shouldRunAutoSync(t0 + 60 * 60_000L, lastSuccessMs = t0, lastAttemptMs = t0, failureCount = 0, force = false))
    assertTrue(PodcastYouTubeSyncManager.shouldRunAutoSync(t0 + 60 * 60_000L, lastSuccessMs = t0, lastAttemptMs = t0, failureCount = 0, force = true))
    // Clock skew backward forces refresh
    assertTrue(PodcastYouTubeSyncManager.shouldRunAutoSync(t0 - 1_000L, lastSuccessMs = t0, lastAttemptMs = t0, failureCount = 0, force = false))
  }

  @Test
  fun topicAndPurityFirewallBlockClickbaitAndPoliticsButNeverFollowedShows() {
    val blocked = setOf("politics", "us news", "breaking news", "ukraine war")
    assertTrue(SpokenContentPurityGate.matchesBlockedTopics("Why Trump Sealed His Fate", sectionTitle = "Politics", blockedTopics = blocked))
    assertTrue(SpokenContentPurityGate.matchesBlockedTopics("Crimea's Next Move", sectionTitle = "Ukraine War Updates", blockedTopics = blocked))
    assertFalse(SpokenContentPurityGate.matchesBlockedTopics("Startup Lessons with Nikhil Kamath", sectionTitle = "Business", blockedTopics = blocked))

    // Clickbait inside carousels is caught uniformly
    assertFalse(SpokenContentPurityGate.evaluateEpisode(title = "NO F*CKING EXCUSES", durationSec = 2400).isClean)
    // Followed channels are 100% exempt
    assertTrue(SpokenContentPurityGate.evaluateEpisode(title = "NO F*CKING EXCUSES", durationSec = 120, isFollowedChannel = true).isClean)
  }

  @Test
  fun snapshotCacheIsolatesAccountsAndLocales() {
    val a = PodcastHomeSnapshotCache.computeAccountHash("SAPISID=AAA; __Secure=1", "sync1")
    val b = PodcastHomeSnapshotCache.computeAccountHash("SAPISID=BBB; __Secure=2", "sync2")
    val out = PodcastHomeSnapshotCache.computeAccountHash(null, null)
    assertEquals("signed_out", out)
    assertNotEquals(a, b)

    val fileAIn = PodcastHomeSnapshotCache.scopedFileName(a, "IN", "en", "both")
    val fileAUs = PodcastHomeSnapshotCache.scopedFileName(a, "US", "en", "both")
    val fileBIn = PodcastHomeSnapshotCache.scopedFileName(b, "IN", "en", "both")
    assertNotEquals(fileAIn, fileAUs)
    assertNotEquals(fileAIn, fileBIn)
  }

  @Test
  fun syncStateMigrationAndQueueBackoffAreDeterministic() {
    assertEquals(PodcastSyncState.LOCAL_SIGNED_OUT, PodcastSyncState.fromPersisted("LOCAL"))
    assertEquals(PodcastSyncState.PENDING_RETRY, PodcastSyncState.fromPersisted("PENDING"))
    assertEquals(PodcastSyncState.FAILED, PodcastSyncState.fromPersisted("FAILED"))
    assertEquals(PodcastSyncState.SYNCED, PodcastSyncState.fromPersisted("SYNCED"))

    assertEquals(30_000L, LibrarySyncQueue.nextBackoffDelayMs(1))
    assertEquals(120_000L, LibrarySyncQueue.nextBackoffDelayMs(2))
    assertEquals(600_000L, LibrarySyncQueue.nextBackoffDelayMs(3))
    assertEquals(1_800_000L, LibrarySyncQueue.nextBackoffDelayMs(4))
    assertEquals(7_200_000L, LibrarySyncQueue.nextBackoffDelayMs(5))
  }

  @Test
  fun parseDataSyncIdHandlesBrandAccounts() {
    assertNull(App.parseDataSyncId(null))
    assertNull(App.parseDataSyncId("   "))
    assertEquals("123456", App.parseDataSyncId("123456"))
    assertEquals("123456", App.parseDataSyncId("123456||"))
    assertEquals("789012", App.parseDataSyncId("||789012"))
    assertEquals("789012", App.parseDataSyncId("123456||789012"))
  }

  @Test
  fun launcherResumePositionNeverClobbersDeeperSavedOrReplaysFinished() {
    assertEquals(
      300_000L,
      PodcastPlayerLauncher.computeResumePositionMs(
        previewPositionMs = 12_000L,
        savedPositionMs = 300_000L,
        durationMs = 3_600_000L,
        finished = false,
      ),
    )
    assertEquals(
      45_000L,
      PodcastPlayerLauncher.computeResumePositionMs(
        previewPositionMs = 45_000L,
        savedPositionMs = 10_000L,
        durationMs = 3_600_000L,
        finished = false,
      ),
    )
    assertEquals(
      0L,
      PodcastPlayerLauncher.computeResumePositionMs(
        previewPositionMs = 3_500_000L,
        savedPositionMs = 3_500_000L,
        durationMs = 3_600_000L,
        finished = false,
      ),
    )
    assertEquals(
      0L,
      PodcastPlayerLauncher.computeResumePositionMs(
        previewPositionMs = 120_000L,
        savedPositionMs = 120_000L,
        durationMs = 3_600_000L,
        finished = true,
      ),
    )
  }

  @Test
  fun discoveryTitlesAreHonestAndFakeVideoPillRemoved() {
    assertEquals("Topic · History & Culture", sanitizeDiscoverySectionTitle("History"))
    assertEquals("More in History & Culture", sanitizeDiscoverySectionTitle("More from History"))
    assertNull(sanitizeDiscoverySectionTitle("Films"))
    assertEquals(
      listOf("All", "Unplayed", "Following", "Downloaded", "Saved"),
      PodcastFeedFilter.entries.map { it.label },
    )
  }
}
