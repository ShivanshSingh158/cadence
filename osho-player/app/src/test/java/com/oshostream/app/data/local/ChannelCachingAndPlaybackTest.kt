package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.SeriesDetailResult
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelCachingAndPlaybackTest {

    @Test
    fun seriesDetail_preservesTrueTotalCatalogCountAndDeltaCountAcrossSerialization() {
        val series = DiscourseSeries(
            slug = "ytch:@ThinkSchool",
            title = "Think School",
            language = "Podcast • YouTube",
            episodeCount = 1482,
            imageUrl = "https://example.com/thumb.jpg",
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            channelId = "@ThinkSchool",
            channelName = "Think School",
            totalCatalogCount = 1482
        )
        val detail = SeriesDetailResult(
            series = series,
            episodes = listOf(
                DiscourseEpisode(
                    slug = "ytv:abc123",
                    seriesSlug = series.slug,
                    seriesTitle = series.title,
                    title = "Case Study",
                    index = 1,
                    durationText = "28:10",
                    durationMs = 1_690_000L,
                    audioUrl = "ytv:abc123",
                    imageUrl = null,
                    sourceType = ContentSource.YOUTUBE_CHANNEL
                )
            ),
            hasMoreEpisodes = true,
            newSinceLastVisitCount = 3,
            isFromCache = true
        )

        val json = Json { encodeDefaults = true }
        val encoded = json.encodeToString(SeriesDetailResult.serializer(), detail)
        val decoded = json.decodeFromString(SeriesDetailResult.serializer(), encoded)

        assertEquals(1482, decoded.series.totalCatalogCount)
        assertEquals(3, decoded.newSinceLastVisitCount)
        assertTrue(decoded.isFromCache)
        assertTrue(decoded.hasMoreEpisodes)
    }

    @Test
    fun seriesCacheEntity_defaultsSupportIncrementalDeltaTracking() {
        val row = SeriesCacheEntity(
            slug = "ytch:@hubermanlab",
            title = "Andrew Huberman",
            language = "Podcast • YouTube",
            episodeCount = 410,
            imageUrl = null,
            sourceType = "YOUTUBE_CHANNEL",
            channelHandle = "@hubermanlab",
            canonicalChannelId = "UC2D2CMWXMOVWx7giW1n3LIg",
            totalCatalogCount = 410,
            topVideoId = "h_test_1",
            feedEtag = "W/\"etag-1\"",
            continuationJson = "{\"isChannel\":true,\"nextIndex\":31}"
        )
        assertEquals(410, row.totalCatalogCount)
        assertEquals("UC2D2CMWXMOVWx7giW1n3LIg", row.canonicalChannelId)
        assertEquals("h_test_1", row.topVideoId)
    }
}
