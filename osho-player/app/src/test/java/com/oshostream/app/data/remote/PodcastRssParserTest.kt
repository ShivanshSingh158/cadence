package com.oshostream.app.data.remote

import com.oshostream.app.data.model.ContentSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PodcastRssParserTest {

    @Test
    fun parseDurationMs_handlesSecondsMmSsAndHhMmSs() {
        assertEquals(2530_000L, PodcastRssParser.parseDurationMs("2530"))
        assertEquals(2535_000L, PodcastRssParser.parseDurationMs("42:15"))
        assertEquals(3910_000L, PodcastRssParser.parseDurationMs("1:05:10"))
        assertEquals("42:15", PodcastRssParser.formatRssDurationText(2535_000L))
        assertEquals("1:05:10", PodcastRssParser.formatRssDurationText(3910_000L))
    }

    @Test
    fun parseRssXml_extractsChannelMetadataAndAudioEpisodes() {
        val sampleRss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd">
              <channel>
                <title>Founders Deep Dive</title>
                <description><![CDATA[<p>Notes on history &amp; builders.</p>]]></description>
                <itunes:image href="https://example.com/cover.jpg" />
                <item>
                  <title>Ep 1: Edwin Land</title>
                  <enclosure url="https://cdn.example.com/ep1.mp3" type="audio/mpeg" />
                  <itunes:duration>48:20</itunes:duration>
                  <pubDate>Tue, 01 Dec 2026 10:00:00 GMT</pubDate>
                  <description>Instant invention talk.</description>
                </item>
                <item>
                  <title>Video Trailer Only</title>
                  <enclosure url="https://cdn.example.com/trailer.mp4" type="video/mp4" />
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val result = PodcastRssParser.parseRssXml("https://example.com/feed.xml", sampleRss)
        assertTrue(result.series.slug.startsWith("rss:"))
        assertEquals("Founders Deep Dive", result.series.title)
        assertEquals("https://example.com/cover.jpg", result.series.imageUrl)
        assertEquals(ContentSource.YOUTUBE_CHANNEL, result.series.sourceType)
        assertEquals(1, result.episodes.size)
        val ep = result.episodes.first()
        assertTrue(ep.slug.startsWith("rss_ep:"))
        assertEquals("Ep 1: Edwin Land", ep.title)
        assertEquals("https://cdn.example.com/ep1.mp3", ep.audioUrl)
        assertEquals(2900_000L, ep.durationMs)
        assertEquals("48:20", ep.durationText)
    }

    @Test
    fun parseOpmlFeeds_extractsUniqueHttpFeeds() {
        val opml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <opml version="2.0">
              <body>
                <outline text="Philosophy">
                  <outline text="Philosophize This" title="Philosophize This!" xmlUrl="https://feeds.example.com/phil.xml" />
                  <outline text="Huberman Lab" xmlUrl="https://feeds.example.com/huberman.xml" />
                  <outline text="Dup" xmlUrl="https://feeds.example.com/phil.xml" />
                </outline>
              </body>
            </opml>
        """.trimIndent()

        val feeds = PodcastRssParser.parseOpmlFeeds(opml)
        assertEquals(2, feeds.size)
        assertEquals("Philosophize This!" to "https://feeds.example.com/phil.xml", feeds[0])
        assertEquals("Huberman Lab" to "https://feeds.example.com/huberman.xml", feeds[1])
    }
}
