package com.oshostream.app.data.remote

import com.oshostream.app.data.local.EpisodeCacheEntity
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesPersistenceIntegrityTest {

  private fun baseEpisode() =
    DiscourseEpisode(
      slug = "ytv:abc123def45",
      seriesSlug = "ytch:test",
      seriesTitle = "Test Channel",
      title = "Episode 1",
      index = 1,
      durationText = "42:10",
      durationMs = 2_530_000L,
      audioUrl = "ytv:abc123def45",
      imageUrl = "https://i.ytimg.com/vi/abc123def45/hqdefault.jpg",
      description = "Deep talk",
      language = "english",
      sourceType = ContentSource.YOUTUBE_VIDEO,
      publishedDate = "2026-01-01",
    )

  private fun existingEntity(heat: String, storyboard: String) =
    EpisodeCacheEntity(
      slug = "ytv:abc123def45",
      seriesSlug = "ytch:test",
      seriesTitle = "Test Channel",
      title = "Episode 1",
      episodeIndex = 1,
      durationText = "42:10",
      durationMs = 2_530_000L,
      audioUrl = "ytv:abc123def45",
      imageUrl = "https://i.ytimg.com/vi/abc123def45/hqdefault.jpg",
      description = "Deep talk",
      language = "english",
      cachedAt = 1000L,
      audioBitrateKbps = 128,
      qualityScore = 0.9f,
      sourceType = ContentSource.YOUTUBE_VIDEO.name,
      publishedDate = "2026-01-01",
      publishedEpochSec = 1767225600L,
      heatMarkersJson = heat,
      storyboardSpec = storyboard,
    )

  @Test
  fun unchangedEpisodeIsSkippedToAvoidFts4Rewrite() {
    val existing = existingEntity(heat = "[{\"s\":0,\"i\":0.8}]", storyboard = "https://sb/spec")
    val changed =
      YouTubeSpokenClient.mergeSeriesEpisodesForPersistence(
        seriesSlug = "ytch:test",
        seriesTitle = "Test Channel",
        incoming = listOf(baseEpisode()),
        existingRows = mapOf(existing.slug to existing),
        nowMs = 999_999L,
      )
    assertTrue("Unchanged episode must be skipped to prevent FTS4 storm", changed.isEmpty())
  }

  @Test
  fun changedEpisodePreservesHeatMarkersAndStoryboardSpec() {
    val heat = "[{\"s\":10,\"i\":0.95}]"
    val storyboard = "https://i.ytimg.com/sb/abc/storyboard"
    val existing = existingEntity(heat = heat, storyboard = storyboard)
    val renamed = baseEpisode().copy(title = "Episode 1 (Updated Title)")

    val changed =
      YouTubeSpokenClient.mergeSeriesEpisodesForPersistence(
        seriesSlug = "ytch:test",
        seriesTitle = "Test Channel",
        incoming = listOf(renamed),
        existingRows = mapOf(existing.slug to existing),
        nowMs = 2_000_000L,
      )
    assertEquals(1, changed.size)
    assertEquals("Episode 1 (Updated Title)", changed[0].title)
    assertEquals(heat, changed[0].heatMarkersJson)
    assertEquals(storyboard, changed[0].storyboardSpec)
    assertEquals(2_000_000L, changed[0].cachedAt)
  }
}
