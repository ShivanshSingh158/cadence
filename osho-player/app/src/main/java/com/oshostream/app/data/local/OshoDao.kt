package com.oshostream.app.data.local

import androidx.room.Dao
import androidx.room.Transaction

/**
 * Unified Room DAO composing 6 domain DAOs ([ProgressDao], [CatalogDao], [PlaylistDao],
 * [ChannelFeedDao], [BanditDao], [SyncDao]) so callers and Hilt modules can depend on either the
 * narrow domain contract or the aggregate facade cleanly.
 */
@Dao
interface OshoDao : ProgressDao, CatalogDao, PlaylistDao, ChannelFeedDao, BanditDao, SyncDao {
  @Transaction
  suspend fun wipeLocalUserLibrary() {
    clearAllProgress()
    clearSavedSeries()
    clearFollowedChannels()
    clearAllBookmarks()
    clearPlaylistTracks()
    clearCustomPlaylists()
    clearPinnedItems()
    clearUserGenreWeights()
    clearDislikedRecommendations()
    clearSearchHistory()
    clearOutbox()
  }

  companion object {
    const val SQLITE_IN_BATCH_SIZE = com.oshostream.app.data.local.SQLITE_IN_BATCH_SIZE
  }
}
