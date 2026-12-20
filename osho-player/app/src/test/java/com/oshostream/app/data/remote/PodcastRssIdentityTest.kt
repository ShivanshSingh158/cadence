package com.oshostream.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class PodcastRssIdentityTest {

  @Test
  fun guidBasedSlugStaysStableWhenNewEpisodeIsPrepended() {
    val feedUrl = "https://example.com/podcast/feed.xml"
    val originalXml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0">
        <channel>
          <title>Philosophy Talks</title>
          <item>
            <guid>ep-alpha-001</guid>
            <title>Episode Alpha</title>
            <enclosure url="https://cdn.example.com/alpha.mp3" type="audio/mpeg"/>
          </item>
          <item>
            <guid>ep-beta-002</guid>
            <title>Episode Beta</title>
            <enclosure url="https://cdn.example.com/beta.mp3" type="audio/mpeg"/>
          </item>
        </channel>
      </rss>
      """.trimIndent()

    val updatedXml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0">
        <channel>
          <title>Philosophy Talks</title>
          <item>
            <guid>ep-new-003</guid>
            <title>Episode New</title>
            <enclosure url="https://cdn.example.com/new.mp3" type="audio/mpeg"/>
          </item>
          <item>
            <guid>ep-alpha-001</guid>
            <title>Episode Alpha</title>
            <enclosure url="https://cdn.example.com/alpha.mp3" type="audio/mpeg"/>
          </item>
          <item>
            <guid>ep-beta-002</guid>
            <title>Episode Beta</title>
            <enclosure url="https://cdn.example.com/beta.mp3" type="audio/mpeg"/>
          </item>
        </channel>
      </rss>
      """.trimIndent()

    val original = PodcastRssParser.parseRssXml(feedUrl, originalXml)
    val updated = PodcastRssParser.parseRssXml(feedUrl, updatedXml)

    val alphaBefore = original.episodes.first { it.title == "Episode Alpha" }
    val betaBefore = original.episodes.first { it.title == "Episode Beta" }
    val alphaAfter = updated.episodes.first { it.title == "Episode Alpha" }
    val betaAfter = updated.episodes.first { it.title == "Episode Beta" }
    val newEp = updated.episodes.first { it.title == "Episode New" }

    assertEquals(alphaBefore.slug, alphaAfter.slug)
    assertEquals(betaBefore.slug, betaAfter.slug)
    assertNotEquals(newEp.slug, alphaAfter.slug)
  }

  @Test
  fun enclosureUrlFallbackUsedWhenGuidMissing() {
    val feedUrl = "https://example.com/noguid/feed.xml"
    val xml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0">
        <channel>
          <title>No Guid Pod</title>
          <item>
            <title>First</title>
            <enclosure url="https://cdn.example.com/ep1.mp3" type="audio/mpeg"/>
          </item>
          <item>
            <title>Second</title>
            <enclosure url="https://cdn.example.com/ep2.mp3" type="audio/mpeg"/>
          </item>
        </channel>
      </rss>
      """.trimIndent()

    val parsed = PodcastRssParser.parseRssXml(feedUrl, xml)
    val feedHash = PodcastRssParser.seriesSlugForFeedUrl(feedUrl).removePrefix("rss:")
    assertEquals(2, parsed.episodes.size)
    assertEquals(
      PodcastRssParser.episodeSlugForIdentity(feedHash, "", "https://cdn.example.com/ep1.mp3"),
      parsed.episodes[0].slug,
    )
    assertNotEquals(parsed.episodes[0].slug, parsed.episodes[1].slug)
  }

  @Test
  fun legacyIndexAliasResolvesToMigratedStableEpisode() {
    val feedUrl = "https://example.com/legacy/feed.xml"
    val feedHash = PodcastRssParser.seriesSlugForFeedUrl(feedUrl).removePrefix("rss:")
    val xml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <rss version="2.0">
        <channel>
          <title>Legacy Pod</title>
          <item>
            <guid>legacy-ep-1</guid>
            <title>Legacy Episode One</title>
            <enclosure url="https://cdn.example.com/legacy1.mp3" type="audio/mpeg"/>
          </item>
        </channel>
      </rss>
      """.trimIndent()

    val parsed = PodcastRssParser.parseRssXml(feedUrl, xml)
    val resolved = PodcastRssParser.resolveCachedEpisode("rss_ep:${feedHash}_1")
    assertNotNull(resolved)
    assertEquals(parsed.episodes.first().slug, resolved?.slug)
  }
}
