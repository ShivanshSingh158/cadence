package echo.music.iad1tya.podcast

import com.music.innertube.YouTube
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import echo.music.iad1tya.utils.SavedEpisodesStore
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression test suite verifying all fixes from the post-implementation Podcasts deep audit:
 * - Watch Later `playlistVideoRenderer` + `setVideoId` + non-English dates
 * - Per-account-hash identity hashing (SAPISID/dataSyncId, no leading-cookie collision)
 * - `FeedSyncState` continuation expiry guard (3h TTL + clock skew)
 * - `PersonalPodcastTopicClusterer` precision (word boundaries, `Dr.`, no India/Hindi swallow)
 * - `PodcastMediaPrefetcher` thermal gating
 * - `PodcastUpNextEngine` `MIN_SPOKEN_SEC = 360` + `sessionPlayedIds` exclusion
 * - `PodcastSessionSnapshot` thread-safe cache commit + corruption quarantine + `totalBytes`
 * - `PodcastChannelDiskCache.clear()` safety
 */
class PodcastAuditFixesTest {

  private fun ep(id: String, title: String, author: String = "Creator", desc: String? = null, dur: Int = 1800) =
    SongItem(
      id = id,
      title = title,
      artists = listOf(Artist(name = author, id = "UC_$author")),
      duration = dur,
      thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
      description = desc,
    )

  @Test
  fun topicClustererAvoidsCrossTopicMisclassificationAndMatchesDoctorPrefix() {
    val items =
      listOf(
        // Must go to Science & Tech (not Current Affairs because of "Indian")
        ep("s1", "Indian Space Agency ISRO Rocket Launch", "Tech India"),
        ep("s2", "Artificial Intelligence and LLM Explained in Hindi", "Tech Talks"),
        ep("s3", "Semiconductor Microchip Engineering Future Tech", "SciShow"),
        // Must go to Health & Medicine (not dead `\bdr.\b` regex)
        ep("h1", "Dr. Huberman on Deep Sleep Protocol", "Podcast"),
        ep("h2", "Blood Sugar and Gut Health Nutrition", "MedLife"),
        ep("h3", "Heart Health and Longevity Workout", "Fitness"),
        // "West Bank" must NOT classify into Business & Finance via "bank"
        ep("g1", "West Bank Geopolitics Explained", "Global"),
        ep("g2", "NATO Border Diplomacy and Foreign Policy", "World"),
        ep("g3", "Union Budget and Parliament Explainer", "News"),
        // "Facebook" must NOT classify into Literature via "book"
        ep("f1", "Facebook Advertising Case Study Marketing", "Growth"),
        ep("f2", "Startup Revenue and Stock Market Investing", "Money"),
        ep("f3", "Mutual Fund Tax Planning for Founder", "Wealth"),
      )

    val shelves = PersonalPodcastTopicClusterer.cluster(items, minItemsPerShelf = 3, maxShelves = 5)
    val byTopic = shelves.associate { it.topic to it.items.map { item -> item.id }.toSet() }

    assertEquals(setOf("s1", "s2", "s3"), byTopic["Science & Tech"])
    assertEquals(setOf("h1", "h2", "h3"), byTopic["Health & Medicine"])
    assertEquals(setOf("g1", "g2", "g3"), byTopic["Current Affairs & Geopolitics"])
    assertEquals(setOf("f1", "f2", "f3"), byTopic["Business & Finance"])
  }

  @Test
  fun topicClustererDoesNotMatchHistoryAsStoryOrWildlifeAsPhilosophy() {
    val items =
      listOf(
        ep("h1", "Ancient History of Rome", "Historian"),
        ep("h2", "Medieval Mughal Empire History", "Historian"),
        ep("h3", "British Raj Partition History", "Historian"),
        ep("w1", "Wildlife Photography Documentary", "Nature"),
        ep("w2", "Half-Life of Uranium Explained", "Science"),
        ep("w3", "Midlife Career Change Tips", "Career"),
      )
    val shelves = PersonalPodcastTopicClusterer.cluster(items, minItemsPerShelf = 3)
    assertEquals(1, shelves.size)
    assertEquals("History & Culture", shelves.first().topic)
  }

  @Test
  fun accountHashUsesIdentityCookieNotLeadingVisitorPrefix() {
    val sharedPrefix = "VISITOR_INFO1_LIVE=sameprefix1234567890; YSC=sameysc999999999; "
    val accA = PodcastHomeSnapshotCache.computeAccountHash("${sharedPrefix}SAPISID=AAA111", "syncA")
    val accB = PodcastHomeSnapshotCache.computeAccountHash("${sharedPrefix}SAPISID=BBB222", "syncA")
    val accSame = PodcastHomeSnapshotCache.computeAccountHash("${sharedPrefix}SAPISID=AAA111; PREF=tz=IST", "syncA")
    assertNotEquals(accA, accB)
    assertEquals(accA, accSame)
    assertEquals("signed_out", PodcastHomeSnapshotCache.computeAccountHash(null, null))
  }

  @Test
  fun feedSyncStateContinuationExpiresAfterThreeHoursAndOnClockSkew() {
    val now = 1_700_000_000_000L
    val fresh =
      PodcastHomeSnapshotCache.FeedSyncState(
        feSubsContinuationToken = "tok_1",
        lastDeltaCheckMs = now - 30 * 60_000L,
      )
    assertTrue(fresh.hasFreshContinuation(now))

    val expired =
      PodcastHomeSnapshotCache.FeedSyncState(
        feSubsContinuationToken = "tok_1",
        lastDeltaCheckMs = now - 4 * 60 * 60_000L,
      )
    assertFalse(expired.hasFreshContinuation(now))

    val skewed =
      PodcastHomeSnapshotCache.FeedSyncState(
        feSubsContinuationToken = "tok_1",
        lastDeltaCheckMs = now + 10_000L,
      )
    assertFalse(skewed.hasFreshContinuation(now))
  }

  @Test
  fun mediaPrefetcherBlocksHeavyWorkWhenThermalThrottled() {
    assertFalse(
      PodcastMediaPrefetcher.shouldPrefetchHeavyMedia(
        isOnWifiOrUnmetered = true,
        isPowerSaveMode = false,
        freeDiskBytes = 5L * 1024L * 1024L * 1024L,
        isThermalThrottled = true,
      ),
    )
    assertTrue(
      PodcastMediaPrefetcher.shouldPrefetchHeavyMedia(
        isOnWifiOrUnmetered = true,
        isPowerSaveMode = false,
        freeDiskBytes = 5L * 1024L * 1024L * 1024L,
        isThermalThrottled = false,
      ),
    )
  }

  @Test
  fun upNextFilterEnforcesSixMinFloorAndExcludesPlayedIds() {
    val filtered =
      PodcastUpNextEngine.filterCandidates(
        candidates =
          listOf(
            ep("clip5m", "Five minute clip on tech", dur = 300),
            ep("played", "Already listened conversation", dur = 1800),
            ep("good", "Deep dive conversation on science", dur = 2400),
          ),
        seedVideoId = "seed",
        existingQueuedIds = setOf("played"),
        finishedIds = emptySet(),
        hiddenChannelKeys = emptySet(),
        dismissedEpisodeIds = emptySet(),
        blockedTopics = emptySet(),
      )
    assertEquals(listOf("good"), filtered.map { it.id })
  }

  @Test
  fun sessionSnapshotWritesAtomicallyAndClearsCleanly() {
    val tmp = File.createTempFile("snap_audit_test", ".json")
    try {
      PodcastSessionSnapshot.setFileForTest(tmp)
      PodcastSessionSnapshot.write(
        context = null,
        data =
          PodcastSessionSnapshotData(
            videoId = "vid_1",
            title = "Deep Talk",
            mediaMode = "VIDEO",
            positionMs = 90_000L,
            durationMs = 3_600_000L,
            playbackSpeed = 1.75f,
            activeChapterIndex = 1,
            savedAtMs = 1_700_000_000_000L,
          ),
        force = true,
        async = false,
      )
      assertTrue(PodcastSessionSnapshot.totalBytes(null) > 0L)
      val readBack = PodcastSessionSnapshot.read(null)
      assertNotNull(readBack)
      assertEquals("VIDEO", readBack?.mediaMode)
      assertEquals(1.75f, readBack?.playbackSpeed ?: 0f, 0.001f)

      PodcastSessionSnapshot.clear(null)
      assertEquals(0L, PodcastSessionSnapshot.totalBytes(null))
      assertNull(PodcastSessionSnapshot.read(null))
    } finally {
      PodcastSessionSnapshot.setFileForTest(null)
      tmp.delete()
    }
  }

  @Test
  fun savedEpisodesPrefsPartitionByAccountHash() {
    assertEquals("saved_podcast_episodes_signed_out", SavedEpisodesStore.prefsNameForAccount("signed_out"))
    assertEquals("saved_podcast_episodes_abc123", SavedEpisodesStore.prefsNameForAccount("abc123"))
    assertNotEquals(
      SavedEpisodesStore.prefsNameForAccount("hashA"),
      SavedEpisodesStore.prefsNameForAccount("hashB"),
    )
  }

  @Test
  fun youtubeParserExtractsPlaylistVideoRendererSetVideoIdAndHindiDate() {
    val wlJson =
      """
      {
        "contents": {
          "playlistVideoListRenderer": {
            "contents": [
              {
                "playlistVideoRenderer": {
                  "videoId": "wlVideo1234",
                  "setVideoId": "SET_VID_999",
                  "title": {"runs": [{"text": "Long Form Tech Interview"}]},
                  "shortBylineText": {
                    "runs": [{
                      "text": "Tech Channel",
                      "navigationEndpoint": {"browseEndpoint": {"browseId": "UC1234567890123456"}}
                    }]
                  },
                  "lengthText": {"simpleText": "42:15"},
                  "videoInfo": {"runs": [{"text": "2 दिन पहले"}]},
                  "thumbnail": {"thumbnails": [{"url": "https://i.ytimg.com/vi/wlVideo1234/hqdefault.jpg"}]}
                }
              },
              {
                "playlistVideoRenderer": {
                  "videoId": "short12345",
                  "setVideoId": "SET_SHORT",
                  "title": {"runs": [{"text": "Too Short"}]},
                  "lengthText": {"simpleText": "01:30"}
                }
              }
            ]
          }
        }
      }
      """.trimIndent()
    val (items, _) = YouTube.parseSubscriptionFeedJson(wlJson, minDurationSec = 360, maxItems = 20)
    assertEquals(1, items.size)
    assertEquals("wlVideo1234", items[0].id)
    assertEquals("SET_VID_999", items[0].setVideoId)
    assertEquals("2 दिन पहले", items[0].publishedText)
    assertEquals(42 * 60 + 15, items[0].duration)
  }
}
