package com.oshostream.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {
  @Query("SELECT * FROM saved_series ORDER BY savedAt DESC")
  fun observeSavedSeries(): Flow<List<SavedSeriesEntity>>

  @Query("SELECT * FROM saved_series ORDER BY savedAt DESC")
  suspend fun getSavedSeriesList(): List<SavedSeriesEntity>

  @Query("SELECT * FROM saved_series WHERE seriesSlug = :slug LIMIT 1")
  suspend fun getSavedSeries(slug: String): SavedSeriesEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveSeries(series: SavedSeriesEntity)

  @Query("DELETE FROM saved_series WHERE seriesSlug = :slug") suspend fun unsaveSeries(slug: String)

  @Query("SELECT * FROM custom_playlists ORDER BY updatedAt DESC")
  fun observePlaylists(): Flow<List<CustomPlaylistEntity>>

  @Query("SELECT * FROM custom_playlists ORDER BY updatedAt DESC")
  suspend fun getAllPlaylistsList(): List<CustomPlaylistEntity>

  @Query("SELECT * FROM custom_playlists WHERE playlistId = :playlistId LIMIT 1")
  suspend fun getPlaylistById(playlistId: String): CustomPlaylistEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPlaylist(playlist: CustomPlaylistEntity)

  @Query("DELETE FROM custom_playlists WHERE playlistId = :playlistId")
  suspend fun deletePlaylist(playlistId: String)

  @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
  suspend fun deletePlaylistTracks(playlistId: String)

  @Query(
    "SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY positionOrder ASC, addedAt ASC"
  )
  fun observeTracksForPlaylist(playlistId: String): Flow<List<PlaylistTrackEntity>>

  @Query(
    "SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY positionOrder ASC, addedAt ASC"
  )
  suspend fun getTracksForPlaylist(playlistId: String): List<PlaylistTrackEntity>

  @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, positionOrder ASC")
  fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylistTrack(track: PlaylistTrackEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylistTracks(tracks: List<PlaylistTrackEntity>)

  @Transaction
  suspend fun replacePlaylistTracks(playlistId: String, tracks: List<PlaylistTrackEntity>) {
    deletePlaylistTracks(playlistId)
    if (tracks.isNotEmpty()) {
      insertPlaylistTracks(tracks)
    }
  }

  @Transaction
  suspend fun deletePlaylistWithTracks(playlistId: String) {
    deletePlaylistTracks(playlistId)
    deletePlaylist(playlistId)
    unpinItem("pl:$playlistId")
  }

  @Query("DELETE FROM playlist_tracks WHERE id = :id") suspend fun deletePlaylistTrackById(id: Long)

  @Query(
    "DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND episodeSlug = :episodeSlug"
  )
  suspend fun deleteTrackFromPlaylistBySlug(playlistId: String, episodeSlug: String)

  @Query("UPDATE playlist_tracks SET positionOrder = :order WHERE id = :id")
  suspend fun updatePlaylistTrackOrder(id: Long, order: Int)

  @Query("UPDATE custom_playlists SET updatedAt = :updatedAt WHERE playlistId = :playlistId")
  suspend fun touchPlaylistUpdatedAt(
    playlistId: String,
    updatedAt: Long = System.currentTimeMillis(),
  )

  @Query("UPDATE custom_playlists SET lastPlayedAt = :playedAt WHERE playlistId = :playlistId")
  suspend fun updatePlaylistLastPlayed(
    playlistId: String,
    playedAt: Long = System.currentTimeMillis(),
  )

  @Query(
    "UPDATE custom_playlists SET sortOrderMode = :sortOrderMode, updatedAt = :updatedAt WHERE playlistId = :playlistId"
  )
  suspend fun updatePlaylistSortMode(
    playlistId: String,
    sortOrderMode: String,
    updatedAt: Long = System.currentTimeMillis(),
  )

  @Query("SELECT * FROM pinned_library_items ORDER BY pinnedAt DESC")
  fun observePinnedItems(): Flow<List<PinnedLibraryItemEntity>>

  @Query("SELECT * FROM pinned_library_items ORDER BY pinnedAt DESC")
  suspend fun getPinnedItemsList(): List<PinnedLibraryItemEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun pinItem(item: PinnedLibraryItemEntity)

  @Query("DELETE FROM pinned_library_items WHERE itemKey = :itemKey")
  suspend fun unpinItem(itemKey: String)

  @Query("SELECT * FROM series_playback_prefs")
  fun observeAllSeriesPlaybackPrefs(): Flow<List<SeriesPlaybackPrefsEntity>>

  @Query("SELECT * FROM series_playback_prefs WHERE seriesSlug = :seriesSlug LIMIT 1")
  suspend fun getSeriesPlaybackPrefs(seriesSlug: String): SeriesPlaybackPrefsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSeriesPlaybackPrefs(prefs: SeriesPlaybackPrefsEntity)
}
