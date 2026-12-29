package echo.music.iad1tya.podcast

import com.music.innertube.NewPipeChannelPage
import com.music.innertube.NewPipeChannelVideo
import echo.music.iad1tya.utils.EpisodeDateFormatter
import echo.music.iad1tya.utils.EpisodeDescriptionSanitizer
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelPipelineTest {

  @Test
  fun formatsSmartRelativeAndAbsoluteDates() {
    val zone = ZoneId.of("Asia/Kolkata")
    val today = LocalDate.of(2026, 12, 27)

    assertEquals("Today", EpisodeDateFormatter.formatSmartEpisodeDate("3 hours ago", today = today, zoneId = zone))
    assertEquals("Yesterday", EpisodeDateFormatter.formatSmartEpisodeDate("1 day ago", today = today, zoneId = zone))
    assertEquals("25 Dec", EpisodeDateFormatter.formatSmartEpisodeDate("2026-12-25", today = today, zoneId = zone))
    assertEquals("25 Dec 2025", EpisodeDateFormatter.formatSmartEpisodeDate("25 Dec 2025", today = today, zoneId = zone))
    assertEquals("Today", EpisodeDateFormatter.formatSmartEpisodeDate("Streamed live on 27 Dec 2026", today = today, zoneId = zone))

    val tsToday = Instant.parse("2026-12-27T04:00:00Z").toEpochMilli()
    assertEquals("Today", EpisodeDateFormatter.formatSmartEpisodeDate("20 Dec", timestampMs = tsToday, today = today, zoneId = zone))
  }

  @Test
  fun coalescePreservesKnownMetadataWhenFreshIsSparse() {
    val previous =
      NewPipeChannelVideo(
        id = "abc123",
        title = "Old title",
        thumbnailUrl = "https://img/old.jpg",
        durationSec = 3240,
        uploadDate = "2026-12-27T04:00:00Z",
        uploadTimestampMs = 123456L,
        viewCount = 50000L,
        description = "Rich description",
      )
    val fresh =
      NewPipeChannelVideo(
        id = "abc123",
        title = "Updated title",
        thumbnailUrl = null,
        durationSec = null,
        uploadDate = "",
        uploadTimestampMs = null,
        viewCount = 52000L,
        description = null,
      )

    val merged = PodcastContentRepository.coalesceChannelEpisode(fresh, previous)
    assertEquals("Updated title", merged.title)
    assertEquals(3240, merged.durationSec)
    assertEquals("2026-12-27T04:00:00Z", merged.uploadDate)
    assertEquals(123456L, merged.uploadTimestampMs)
    assertEquals(52000L, merged.viewCount)
    assertEquals("https://img/old.jpg", merged.thumbnailUrl)
    assertEquals("Rich description", merged.description)
  }

  @Test
  fun diskCachePersistsAndPrunesOldestChannelsLru() {
    val dir = Files.createTempDirectory("ch_cache_test").toFile()
    try {
      val cache = PodcastChannelDiskCache(rootDir = dir, maxChannels = 2)
      fun page(id: String) =
        NewPipeChannelPage(
          channelId = id,
          name = "Channel $id",
          description = "Bio $id",
          avatarUrl = null,
          bannerUrl = null,
          subscriberCount = 1000L,
          isVerified = true,
          videos =
            listOf(
              NewPipeChannelVideo(
                id = "ep_$id",
                title = "Episode $id",
                thumbnailUrl = "https://img/$id.jpg",
                durationSec = 1800,
                uploadDate = "2026-12-27T00:00:00Z",
                viewCount = 100L,
              ),
            ),
          podcasts = emptyList(),
          shorts = emptyList(),
          playlists = emptyList(),
          totalVideoCount = 42,
        )

      cache.write(CachedChannelSnapshot.fromPage("UC1", page("UC1"), "etag1", syncedAtMs = 100L, openedAtMs = 100L))
      cache.write(CachedChannelSnapshot.fromPage("UC2", page("UC2"), "etag2", syncedAtMs = 200L, openedAtMs = 200L))
      cache.write(CachedChannelSnapshot.fromPage("UC3", page("UC3"), "etag3", syncedAtMs = 300L, openedAtMs = 300L))

      assertNull(cache.read("UC1"))
      assertNotNull(cache.read("UC2"))
      val uc3 = cache.read("UC3")
      assertNotNull(uc3)
      assertEquals("etag3", uc3!!.feedEtag)
      assertEquals(42, uc3.totalVideoCount)
      assertEquals(1800, uc3.episodes.first().durationSec)
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  fun handlesYearRolloverHindiRelativeDatesAndExactIstBoundaries() {
    val ist = ZoneId.of("Asia/Kolkata")
    val jan5 = LocalDate.of(2026, 1, 5)
    assertEquals("28 Dec 2025", EpisodeDateFormatter.formatSmartEpisodeDate("28 Dec", today = jan5, zoneId = ist))
    assertEquals("", EpisodeDateFormatter.formatSmartEpisodeDate(null, today = jan5, zoneId = ist))
    assertEquals("", EpisodeDateFormatter.formatSmartEpisodeDate("   ", today = jan5, zoneId = ist))

    val dec27 = LocalDate.of(2026, 12, 27)
    // Khabargaon Guillotine published 2026-12-26T13:30:13+00:00 (19:00 IST on 26 Dec) -> Yesterday!
    assertEquals(
      "Yesterday",
      EpisodeDateFormatter.formatSmartEpisodeDate("2026-12-26T13:30:13+00:00", today = dec27, zoneId = ist),
    )
    assertEquals("Today", EpisodeDateFormatter.formatSmartEpisodeDate("13 hr ago", today = dec27, zoneId = ist))
    assertEquals("13 Dec", EpisodeDateFormatter.formatSmartEpisodeDate("2 wk ago", today = dec27, zoneId = ist))
    assertEquals("25 Dec", EpisodeDateFormatter.formatSmartEpisodeDate("2 दिन पहले", today = dec27, zoneId = ist))
    assertEquals("Today", EpisodeDateFormatter.formatSmartEpisodeDate("3 घंटे पहले", today = dec27, zoneId = ist))
  }

  @Test
  fun coalescePrefersIsoOverRelativeAndSortFixesOutOfOrderOldUploads() {
    val prevIso =
      NewPipeChannelVideo(
        id = "vid1",
        title = "Foundations",
        thumbnailUrl = null,
        durationSec = 16291,
        uploadDate = "2026-12-25T19:16:35-08:00",
        uploadTimestampMs = Instant.parse("2026-12-26T03:16:35Z").toEpochMilli(),
        viewCount = 100L,
        description = "Cleaned desc",
      )
    val freshRelative =
      NewPipeChannelVideo(
        id = "vid1",
        title = "Foundations",
        thumbnailUrl = null,
        durationSec = 16291,
        uploadDate = "1 day ago",
        uploadTimestampMs = null,
        viewCount = 200L,
        description = null,
      )
    val merged = PodcastContentRepository.coalesceChannelEpisode(freshRelative, prevIso)
    assertEquals("2026-12-25T19:16:35-08:00", merged.uploadDate)
    assertEquals(prevIso.uploadTimestampMs, merged.uploadTimestampMs)
    assertEquals(200L, merged.viewCount)
    assertEquals("Cleaned desc", merged.description)

    val marchOld =
      NewPipeChannelVideo(
        id = "old_mar",
        title = "Old March Episode",
        thumbnailUrl = null,
        durationSec = 7020,
        uploadDate = "2026-03-08T10:05:18-07:00",
        uploadTimestampMs = Instant.parse("2026-03-08T17:05:18Z").toEpochMilli(),
        viewCount = null,
      )
    val sorted = PodcastContentRepository.sortEpisodesNewestFirst(listOf(marchOld, prevIso))
    assertEquals(listOf("vid1", "old_mar"), sorted.map { it.id })
  }

  @Test
  fun descriptionSanitizerStripsRawUrlsAndPromoBoilerplate() {
    val raw =
      "Original Source: Huberman Lab Podcast hosted by Dr. Andrew Huberman Video Link: https://youtu.be/nDLb8_wgX50\n" +
        "Original Video Title: How to Build Inner Strength\n" +
        "00:00 Intro\n" +
        "Subscribe now for more updates https://bit.ly/xyz"
    val clean = EpisodeDescriptionSanitizer.sanitizeSnippet(raw)
    assertEquals("Original Source: Huberman Lab Podcast hosted by Dr. Andrew Huberman", clean)
    assertNull(EpisodeDescriptionSanitizer.sanitizeSnippet("https://youtu.be/abc123\nhttps://t.me/channel"))
  }

  @Test
  fun atomXmlParserExtractsExactIsoPublishedCleanDescriptionAndSkipsShorts() {
    val xml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/">
        <entry>
          <yt:videoId>WIjCZBQHGCc</yt:videoId>
          <title>Foundations of Hindi Literature</title>
          <link rel="alternate" href="https://www.youtube.com/watch?v=WIjCZBQHGCc"/>
          <published>2026-12-26T03:16:35+00:00</published>
          <media:group>
            <media:thumbnail url="https://i.ytimg.com/vi/WIjCZBQHGCc/hqdefault.jpg"/>
            <media:description>A deep dive into Hindi literature. Watch more: https://youtu.be/abc</media:description>
            <media:community><media:statistics views="20123"/></media:community>
          </media:group>
        </entry>
        <entry>
          <yt:videoId>SHORT_99999</yt:videoId>
          <title>Quick #shorts</title>
          <link rel="alternate" href="https://www.youtube.com/shorts/SHORT_99999"/>
          <published>2026-12-27T01:00:00+00:00</published>
        </entry>
      </feed>
      """.trimIndent()
    val parsed = PodcastContentRepository.parseYouTubeAtomXml(xml)
    assertEquals(1, parsed.size)
    assertEquals("WIjCZBQHGCc", parsed[0].id)
    assertEquals("2026-12-26T03:16:35+00:00", parsed[0].uploadDate)
    assertEquals(20_123L, parsed[0].viewCount)
    assertTrue(parsed[0].description?.contains("https://") != true)
    assertTrue(parsed[0].description?.contains("deep dive into Hindi literature") == true)
  }

  @Test
  fun diskCacheBustsOldSchemaProtectsFollowedChannelsUsesAliasAndRecoversCorrupt() {
    val dir = Files.createTempDirectory("ch_cache_v2_test").toFile()
    try {
      val cache =
        PodcastChannelDiskCache(
          rootDir = dir,
          maxChannels = 2,
          isProtectedKey = { it.equals("UC_FOLLOWED", ignoreCase = true) },
        )
      fun page(id: String) =
        NewPipeChannelPage(
          channelId = id,
          name = "Channel $id",
          description = "Bio",
          avatarUrl = null,
          bannerUrl = null,
          subscriberCount = 1000L,
          isVerified = true,
          videos =
            listOf(
              NewPipeChannelVideo(
                id = "ep_$id",
                title = "Ep $id",
                thumbnailUrl = null,
                durationSec = 900,
                uploadDate = "2026-12-26T00:00:00Z",
                viewCount = 10L,
              ),
            ),
          podcasts = emptyList(),
          shorts = emptyList(),
          playlists = emptyList(),
          totalVideoCount = 10,
        )

      // Oldest channel is FOLLOWED -> must survive eviction when 3rd channel arrives!
      cache.write(
        CachedChannelSnapshot.fromPage("UC_FOLLOWED", page("UC_FOLLOWED"), "", syncedAtMs = 10L, openedAtMs = 10L),
        aliasKeys = listOf("@followed"),
      )
      cache.write(CachedChannelSnapshot.fromPage("UC_OTHER_1", page("UC_OTHER_1"), "", syncedAtMs = 20L, openedAtMs = 20L))
      cache.write(CachedChannelSnapshot.fromPage("UC_OTHER_2", page("UC_OTHER_2"), "", syncedAtMs = 30L, openedAtMs = 30L))

      // Alias lookup resolves to the single canonical file without wasting a slot
      assertNotNull(cache.read("@followed"))
      assertNotNull(cache.read("UC_FOLLOWED"))
      assertNull(cache.read("UC_OTHER_1"))
      assertNotNull(cache.read("UC_OTHER_2"))

      // Outdated schemaVersion=1 must be busted cleanly
      val oldSnap =
        CachedChannelSnapshot.fromPage("UC_OLD", page("UC_OLD"), "", syncedAtMs = 40L, openedAtMs = 40L)
          .copy(schemaVersion = 1)
      val digest = java.security.MessageDigest.getInstance("SHA-256").digest("uc_old".toByteArray())
      val hex = digest.take(20).joinToString("") { "%02x".format(it) }
      File(dir, "$hex.json").writeText(
        kotlinx.serialization.json.Json { encodeDefaults = true }.encodeToString(CachedChannelSnapshot.serializer(), oldSnap),
      )
      assertNull(cache.read("UC_OLD"))

      // Corrupt JSON quarantines without throwing
      val corruptDigest = java.security.MessageDigest.getInstance("SHA-256").digest("uc_bad".toByteArray())
      val corruptHex = corruptDigest.take(20).joinToString("") { "%02x".format(it) }
      File(dir, "$corruptHex.json").writeText("{not valid json!!!")
      assertNull(cache.read("UC_BAD"))
      assertTrue(File(dir, "$corruptHex.json.corrupt").exists())
    } finally {
      dir.deleteRecursively()
    }
  }
}
