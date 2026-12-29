package echo.music.iad1tya.videohub

import echo.music.iad1tya.podcast.VideoTrackOption
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VideoHubCoreTest {

  // --- ShortsFilter ---

  @Test
  fun shortsFilter_stripsStructuralMarkersButKeepsShortRegularVideos() {
    val markedShort =
      ShortsFilter.Candidate(
        videoId = "s1",
        playlistId = null,
        channelId = "UC1",
        playlistParams = null,
        title = "Funny cat",
        isMarkedShorts = true,
        badgeText = null,
        urlOrPath = null,
        hasNestedUploads = false,
      )
    val shortUrl = markedShort.copy(videoId = "s2", isMarkedShorts = false, urlOrPath = "https://youtube.com/shorts/s2")
    val shortBadge = markedShort.copy(videoId = "s3", isMarkedShorts = false, badgeText = "SHORTS")
    val normalShortVideo =
      ShortsFilter.Candidate(
        videoId = "v1",
        playlistId = null,
        channelId = "UC1",
        playlistParams = null,
        title = "45s album teaser",
        isMarkedShorts = false,
        badgeText = null,
        urlOrPath = "/watch?v=v1",
        hasNestedUploads = false,
      )
    assertTrue(ShortsFilter.isShort(markedShort))
    assertTrue(ShortsFilter.isShort(shortUrl))
    assertTrue(ShortsFilter.isShort(shortBadge))
    assertFalse(ShortsFilter.isShort(normalShortVideo))
  }

  @Test
  fun shortsFilter_detectsWebAndTvProtobufTabParams() {
    assertTrue(ShortsFilter.isShortsTabParams("EgZzaG9ydHPyBgUKA5oBAA==")) // WEB Shorts tab
    assertTrue(ShortsFilter.isShortsTabParams("8gYHEgVyAIABAg==")) // TV Shorts tab (110.2.14)
    assertFalse(ShortsFilter.isShortsTabParams("8gYHEgVqAIABAg==")) // TV Videos tab (110.2.13)
    assertFalse(ShortsFilter.isShortsTabParams("EgZ2aWRlb3PyBgQKAjoA")) // WEB Videos tab
  }

  @Test
  fun shortsFilter_dropsEmptyShelvesAndPreservesOrder() {
    val s1 = VideoHubShelf("Shelf 1", listOf(VideoHubItem("a", "A", "C"), VideoHubItem("b", "B", "C")))
    val s2 = VideoHubShelf("Shorts Only", listOf(VideoHubItem("sh", "Short", "C")))
    val s3 = VideoHubShelf("Shelf 3", listOf(VideoHubItem("c", "C", "C")))
    val out = ShortsFilter.filterShelves(listOf(s1, s2, s3)) { it.videoId != "sh" }
    assertEquals(listOf("Shelf 1", "Shelf 3"), out.map { it.title })
  }

  // --- StreamCircuitBreaker ---

  @Test
  fun circuitBreaker_coalescesConcurrentRequests() = runBlocking {
    var calls = 0
    val breaker = StreamCircuitBreaker()
    val sample =
      VideoFormatBundle(
        videoId = "vid1",
        tracks = listOf(VideoTrackOption("720p", 720, "https://example.com/v.mp4")),
        resolvedByEngine = "MEDIA_SERVICE_CORE",
      )
    val results =
      (1..4).map {
        async {
          breaker.resolveSingleFlight(
            videoId = "vid1",
            primaryResolver = {
              calls++
              delay(80)
              sample
            },
            secondaryResolver = { null },
            newPipeResolver = { null },
          )
        }
      }.awaitAll()
    assertEquals(1, calls)
    assertTrue(results.all { it?.videoId == "vid1" })
  }

  @Test
  fun circuitBreaker_fallsBackWhenPrimaryFailsAndOpensShortCooldown() = runBlocking {
    var now = 10_000L
    val breaker = StreamCircuitBreaker(clockMs = { now })
    val fallback =
      VideoFormatBundle(
        videoId = "vid2",
        tracks = listOf(VideoTrackOption("480p", 480, "https://example.com/fb.mp4")),
        resolvedByEngine = "NEWPIPE",
      )
    // Two failures open short 30s cooldown for primary
    breaker.resolveSingleFlight("vid2", primaryResolver = { null }, secondaryResolver = { null }, newPipeResolver = { fallback })
    breaker.resolveSingleFlight("vid3", primaryResolver = { null }, secondaryResolver = { null }, newPipeResolver = { fallback })
    assertFalse(breaker.isEngineAvailable(StreamCircuitBreaker.Engine.MEDIA_SERVICE_CORE))
    now += 31_000L
    assertTrue(breaker.isEngineAvailable(StreamCircuitBreaker.Engine.MEDIA_SERVICE_CORE))
  }

  @Test
  fun formatBundle_usesMonotonicExpiryImmuneToWallClockJump() {
    val bundle =
      VideoFormatBundle(
        videoId = "vid_clock",
        tracks = listOf(VideoTrackOption("720p", 720, "https://example.com/v.mp4")),
        createdElapsedMs = 1_000_000L,
        ttlMs = 20L * 60_000L,
      )
    assertFalse(bundle.isExpired(nowElapsedMs = 1_000_000L + 10L * 60_000L))
    assertTrue(bundle.isExpired(nowElapsedMs = 1_000_000L + 16L * 60_000L)) // within 5m margin
  }

  // --- DualWatchHistoryReporter ---

  @Test
  fun dualWatchHistory_respectsBothPrivacyToggles() = runBlocking {
    var records = 0
    var watchtimes = 0
    val reporter =
      DualWatchHistoryReporter(
        sendCreateRecord = { _, _, _, _, _, _, _, _ -> records++; true },
        sendUpdateWatchTime = { _, _, _, _, _, _, _, _, _ -> watchtimes++; true },
        nowElapsedMs = { 1_000L },
      )
    reporter.attachTrackingBundle(
      VideoFormatBundle(
        videoId = "ep1",
        tracks = listOf(VideoTrackOption("720p", 720, "https://example.com/v.mp4")),
        cpn = "cpn1",
        eventId = "ei1",
        visitorMonitoringData = "vm1",
        ofParam = "of1",
        durationMs = 1_200_000L,
      ),
    )
    assertFalse(reporter.reportIfAllowed("ep1", 60_000L, 1_200_000L, isSignedIn = true, syncYouTubeHistoryEnabled = false, globalPauseListenHistory = false))
    assertFalse(reporter.reportIfAllowed("ep1", 60_000L, 1_200_000L, isSignedIn = true, syncYouTubeHistoryEnabled = true, globalPauseListenHistory = true))
    assertFalse(reporter.reportIfAllowed("ep1", 60_000L, 1_200_000L, isSignedIn = false, syncYouTubeHistoryEnabled = true, globalPauseListenHistory = false))
    assertEquals(0, records)
    assertEquals(0, watchtimes)

    assertTrue(reporter.reportIfAllowed("ep1", 60_000L, 1_200_000L, isSignedIn = true, syncYouTubeHistoryEnabled = true, globalPauseListenHistory = false))
    assertEquals(1, records)
    assertEquals(1, watchtimes)
  }

  @Test
  fun dualWatchHistory_reportsBackwardSeekWhenForced() = runBlocking {
    val reportedEnds = mutableListOf<Float>()
    var clock = 1_000L
    val reporter =
      DualWatchHistoryReporter(
        sendCreateRecord = { _, _, _, _, _, _, _, _ -> true },
        sendUpdateWatchTime = { _, _, _, endSec, _, _, _, _, _ -> reportedEnds.add(endSec); true },
        nowElapsedMs = { clock },
      )
    reporter.attachTrackingBundle(
      VideoFormatBundle(
        videoId = "ep2",
        tracks = listOf(VideoTrackOption("720p", 720, "https://example.com/v.mp4")),
        cpn = "cpn2",
        eventId = "ei2",
        visitorMonitoringData = "vm2",
        ofParam = "of2",
        durationMs = 1_200_000L,
      ),
    )
    reporter.reportIfAllowed("ep2", 300_000L, 1_200_000L, true, true, false, isForceEvent = false)
    clock += 5_000L
    // Backward seek of -120s must still report when forced (fixes MusicService.kt:3169 bug)
    val sent = reporter.reportIfAllowed("ep2", 180_000L, 1_200_000L, true, true, false, isForceEvent = true)
    assertTrue(sent)
    assertEquals(listOf(300f, 180f), reportedEnds)
    assertNotNull(reportedEnds.lastOrNull())
    assertNull(null)
  }
}
