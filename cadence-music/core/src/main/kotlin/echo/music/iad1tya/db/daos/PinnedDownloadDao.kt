package echo.music.iad1tya.db.daos

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import echo.music.iad1tya.db.entities.PinnedDownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PinnedDownloadDao {
  @Query("SELECT * FROM pinned_download ORDER BY pinnedAtMs DESC")
  fun observeAll(): Flow<List<PinnedDownloadEntity>>

  @Query("SELECT mediaId FROM pinned_download")
  fun observeAllIds(): Flow<List<String>>

  @Query("SELECT mediaId FROM pinned_download")
  fun getAllIdsBlocking(): List<String>

  @Query("SELECT * FROM pinned_download")
  suspend fun getAll(): List<PinnedDownloadEntity>

  @Query("SELECT * FROM pinned_download WHERE mediaId = :mediaId LIMIT 1")
  suspend fun getById(mediaId: String): PinnedDownloadEntity?

  @Query("SELECT * FROM pinned_download WHERE needsQualityUpgrade = 1 ORDER BY pinnedAtMs ASC")
  suspend fun getPendingQualityUpgrades(): List<PinnedDownloadEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: PinnedDownloadEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(entities: List<PinnedDownloadEntity>)

  @Query("DELETE FROM pinned_download WHERE mediaId = :mediaId")
  suspend fun delete(mediaId: String)

  @Query("DELETE FROM pinned_download WHERE mediaId IN (:mediaIds)")
  suspend fun deleteAll(mediaIds: List<String>)

  @Query("DELETE FROM pinned_download")
  suspend fun clear()
}
