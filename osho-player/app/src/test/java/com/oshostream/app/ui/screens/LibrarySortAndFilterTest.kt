package com.oshostream.app.ui.screens

import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.FollowedChannelEntity
import com.oshostream.app.data.local.LISTEN_LATER_PLAYLIST_ID
import com.oshostream.app.data.local.PlaylistTrackEntity
import com.oshostream.app.data.local.SavedSeriesEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySortAndFilterTest {

  private val sampleChannels =
    listOf(
      FollowedChannelEntity(
        channelId = "UC_khabar",
        channelName = "Khabargaon",
        channelUrl = "https://youtube.com/@Khabargaon",
        avatarUrl = null,
        followedAt = 2000L,
      ),
      FollowedChannelEntity(
        channelId = "rss:https://feed.example.com/mind",
        channelName = "Mindfulness Daily",
        channelUrl = "https://feed.example.com/mind",
        avatarUrl = null,
        followedAt = 4000L,
      ),
    )

  private val samplePlaylists =
    listOf(
      CustomPlaylistEntity(
        playlistId = LISTEN_LATER_PLAYLIST_ID,
        name = "Listen Later",
        updatedAt = 9999L,
      ),
      CustomPlaylistEntity(
        playlistId = "pl_morning",
        name = "Morning Meditation",
        updatedAt = 3500L,
        lastPlayedAt = 3800L,
      ),
    )

  private val sampleTracks =
    mapOf(
      "pl_morning" to
        listOf(
          PlaylistTrackEntity(
            playlistId = "pl_morning",
            episodeSlug = "osho-1",
            seriesSlug = "sambhog",
            seriesTitle = "Sambhog",
            episodeTitle = "Chapter 1",
            durationText = "40:00",
            durationMs = 2_400_000L,
            audioUrl = "https://example.com/1.mp3",
            imageUrl = null,
          )
        )
    )

  private val sampleSeries =
    listOf(
      SavedSeriesEntity(
        seriesSlug = "ytpl:PL_rajdoot",
        title = "Rajdoot",
        language = "hindi",
        episodeCount = 552,
        imageUrl = null,
        savedAt = 3000L,
      ),
      SavedSeriesEntity(
        seriesSlug = "ytch:UC_khabar",
        title = "Khabargaon Duplicate",
        language = "channel",
        episodeCount = 0,
        imageUrl = null,
        savedAt = 1000L,
      ),
    )

  @Test
  fun normalizeLibraryFilterKey_mapsLegacyTabsToUnifiedSpotifyPills() {
    assertEquals("all", normalizeLibraryFilterKey("all"))
    assertEquals("channels", normalizeLibraryFilterKey("channels"))
    assertEquals("playlists_series", normalizeLibraryFilterKey("playlists"))
    assertEquals("playlists_series", normalizeLibraryFilterKey("saved"))
    assertEquals("playlists_series", normalizeLibraryFilterKey("playlists_series"))
    assertEquals("downloads", normalizeLibraryFilterKey("downloads"))
    assertEquals("downloads", normalizeLibraryFilterKey("offline"))
    assertEquals("history_moments", normalizeLibraryFilterKey("progress"))
    assertEquals("history_moments", normalizeLibraryFilterKey("moments"))
    assertEquals("history_moments", normalizeLibraryFilterKey("bookmarks"))
    assertEquals("all", normalizeLibraryFilterKey("unknown_tab"))
  }

  @Test
  fun buildUnifiedLibraryEntries_excludesListenLaterAndDeduplicatesFollowedChannels() {
    val entries =
      buildUnifiedLibraryEntries(
        followedChannels = sampleChannels,
        customPlaylists = samplePlaylists,
        tracksByPlaylist = sampleTracks,
        savedSeries = sampleSeries,
        pinnedItemKeys = emptySet(),
        filterKey = "all",
        query = "",
        sortMode = LibrarySortMode.RECENT,
        sortDescending = false,
      )

    assertFalse(entries.any { it.slug == "pl:$LISTEN_LATER_PLAYLIST_ID" })
    assertEquals(4, entries.size)
    // Channel "ytch:UC_khabar" overrides duplicate SavedSeriesEntity entry with same slug
    assertEquals(1, entries.count { it.slug == "ytch:UC_khabar" })
    // Sorted by RECENT descending: Mindfulness Daily (4000), Morning Meditation (3800), Rajdoot (3000), Khabargaon (2000)
    assertEquals(
      listOf("Mindfulness Daily", "Morning Meditation", "Rajdoot", "Khabargaon"),
      entries.map { it.title },
    )
  }

  @Test
  fun buildUnifiedLibraryEntries_alwaysFloatsPinnedItemsFirstRegardlessOfSort() {
    val entries =
      buildUnifiedLibraryEntries(
        followedChannels = sampleChannels,
        customPlaylists = samplePlaylists,
        tracksByPlaylist = sampleTracks,
        savedSeries = sampleSeries,
        pinnedItemKeys = setOf("ytpl:PL_rajdoot", "pl:pl_morning"),
        filterKey = "all",
        query = "",
        sortMode = LibrarySortMode.TITLE,
        sortDescending = false,
      )

    // Pinned items sort alphabetically among themselves, then unpinned alphabetically
    assertEquals(
      listOf("Morning Meditation", "Rajdoot", "Khabargaon", "Mindfulness Daily"),
      entries.map { it.title },
    )
    assertTrue(entries[0].kind == LibraryItemKind.PLAYLIST)
    assertTrue(entries[1].kind == LibraryItemKind.SERIES)
  }

  @Test
  fun buildUnifiedLibraryEntries_scopesChannelsAndPlaylistsSeriesFiltersCleanly() {
    val channelsOnly =
      buildUnifiedLibraryEntries(
        followedChannels = sampleChannels,
        customPlaylists = samplePlaylists,
        tracksByPlaylist = sampleTracks,
        savedSeries = sampleSeries,
        pinnedItemKeys = emptySet(),
        filterKey = "channels",
        query = "",
        sortMode = LibrarySortMode.TITLE,
        sortDescending = false,
      )
    assertEquals(listOf("Khabargaon", "Mindfulness Daily"), channelsOnly.map { it.title })

    val playlistsAndSeriesOnly =
      buildUnifiedLibraryEntries(
        followedChannels = sampleChannels,
        customPlaylists = samplePlaylists,
        tracksByPlaylist = sampleTracks,
        savedSeries = sampleSeries,
        pinnedItemKeys = emptySet(),
        filterKey = "playlists",
        query = "",
        sortMode = LibrarySortMode.WEIGHT,
        sortDescending = false,
      )
    assertEquals(listOf("Rajdoot", "Morning Meditation"), playlistsAndSeriesOnly.map { it.title })
  }
}
