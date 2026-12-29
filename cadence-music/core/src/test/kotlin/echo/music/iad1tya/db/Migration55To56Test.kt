package echo.music.iad1tya.db

import android.database.sqlite.SQLiteDatabase
import java.io.File
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class Migration55To56Test {
  private lateinit var db: SQLiteDatabase

  @Before
  fun setup() {
    db = SQLiteDatabase.create(null)
  }

  @After
  fun teardown() {
    db.close()
  }

  private fun loadSchemaJson(version: Int): JSONObject {
    val candidates =
      listOf(
        File("schemas/echo.music.iad1tya.db.InternalDatabase/$version.json"),
        File("core/schemas/echo.music.iad1tya.db.InternalDatabase/$version.json"),
      )
    val file = candidates.firstOrNull { it.isFile }
      ?: error("Could not find schema $version.json from ${File(".").absolutePath}")
    return JSONObject(file.readText())
  }

  private fun readActualIndexes(table: String): Map<String, Pair<Boolean, List<String>>> {
    val result = mutableMapOf<String, Pair<Boolean, List<String>>>()
    db.rawQuery("PRAGMA index_list(`$table`)", null).use { cursor ->
      val nameCol = cursor.getColumnIndexOrThrow("name")
      val uniqueCol = cursor.getColumnIndexOrThrow("unique")
      while (cursor.moveToNext()) {
        val indexName = cursor.getString(nameCol)
        if (indexName.startsWith("sqlite_autoindex_")) continue
        val isUnique = cursor.getInt(uniqueCol) == 1
        val cols = mutableListOf<String>()
        db.rawQuery("PRAGMA index_info(`$indexName`)", null).use { infoCursor ->
          val colNameIdx = infoCursor.getColumnIndexOrThrow("name")
          while (infoCursor.moveToNext()) {
            cols += infoCursor.getString(colNameIdx)
          }
        }
        result[indexName] = isUnique to cols
      }
    }
    return result
  }

  @Test
  fun migration55To56IsRegisteredAndMatchesExportedSchema56Indexes() {
    assertTrue(
      "ALL_MIGRATIONS must contain MIGRATION_55_56",
      ALL_MIGRATIONS.any { it.startVersion == 55 && it.endVersion == 56 },
    )

    val schema55 = loadSchemaJson(55).getJSONObject("database")
    val schema56 = loadSchemaJson(56).getJSONObject("database")
    assertEquals(55, schema55.getInt("version"))
    assertEquals(56, schema56.getInt("version"))

    // Build exact v55 tables and indexes.
    val entities55 = schema55.getJSONArray("entities")
    for (i in 0 until entities55.length()) {
      val entity = entities55.getJSONObject(i)
      val tableName = entity.getString("tableName")
      val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
      db.execSQL(createSql)
      val indices = entity.optJSONArray("indices")
      if (indices != null) {
        for (j in 0 until indices.length()) {
          val idx = indices.getJSONObject(j)
          db.execSQL(idx.getString("createSql").replace("\${TABLE_NAME}", tableName))
        }
      }
    }

    // Seed representative rows before migration to verify zero data loss.
    db.execSQL(
      "INSERT INTO song (id, title, duration, explicit, liked, totalPlayTime, isLocal, romanizeLyrics, isDownloaded, isUploaded, isVideo, hideFromQuickPicks) VALUES ('s1', 'Track', 180, 0, 1, 5000, 1, 1, 1, 0, 0, 0)",
    )
    db.execSQL(
      "INSERT INTO playlist (id, name, isEditable, isLocal, isAutoSync, isPinned) VALUES ('p1', 'Mix', 1, 1, 0, 0)",
    )
    db.execSQL(
      "INSERT INTO artist (id, name, lastUpdateTime, isLocal) VALUES ('a1', 'Artist', 1700000000, 0)",
    )
    db.execSQL(
      "INSERT INTO album (id, title, songCount, duration, explicit, lastUpdateTime, isLocal, isUploaded) VALUES ('al1', 'Album', 1, 180, 0, 1700000000, 0, 0)",
    )
    db.execSQL(
      "INSERT INTO playlist_song_map (playlistId, songId, position) VALUES ('p1', 's1', 0)",
    )
    db.execSQL(
      "INSERT INTO event (songId, timestamp, playTime) VALUES ('s1', 1700000000, 120000)",
    )
    db.execSQL(
      "INSERT INTO song_play_stats (trackKey, title, artist, totalPlayTimeMs, playCount, skipCount, lastPlayedAtMillis) VALUES ('k1', 'Track', 'Artist', 120000, 2, 0, 1700000000)",
    )
    db.execSQL(
      "INSERT INTO pinned_download (mediaId, collectionType, source, pinnedBitrateBps, targetQuality, needsQualityUpgrade, contentLength, pinnedAtMs, isAutoDownload, downloadOrder) VALUES ('s1', 'SONG', 'youtube', 128000, 'HIGH', 1, 1024, 1700000000, 0, 1)",
    )
    db.execSQL(
      "INSERT INTO recognition_history (trackId, title, artist, recognizedAt, liked) VALUES ('t1', 'Track', 'Artist', 1700000000, 0)",
    )
    db.execSQL(
      "INSERT INTO recommendation_exclusions (trackKey, excludedAtMillis, trackName, artistName) VALUES ('ex1', 1700000000, 'Skip', 'Artist')",
    )
    db.execSQL(
      "INSERT INTO speed_dial_item (id, title, type, explicit, createDate) VALUES ('sd1', 'Pinned', 'SONG', 0, 1700000000)",
    )

    // Run migration twice to confirm idempotency (IF NOT EXISTS).
    val supportDb = db.toSupportSQLiteDatabase()
    MIGRATION_55_56.migrate(supportDb)
    MIGRATION_55_56.migrate(supportDb)

    // Verify every entity's indexes match exported 56.json verbatim.
    val entities56 = schema56.getJSONArray("entities")
    for (i in 0 until entities56.length()) {
      val entity = entities56.getJSONObject(i)
      val tableName = entity.getString("tableName")
      val actual = readActualIndexes(tableName)
      val expectedIndices = entity.optJSONArray("indices")
      val expected = mutableMapOf<String, Pair<Boolean, List<String>>>()
      if (expectedIndices != null) {
        for (j in 0 until expectedIndices.length()) {
          val idx = expectedIndices.getJSONObject(j)
          val colArr = idx.getJSONArray("columnNames")
          val cols = List(colArr.length()) { colArr.getString(it) }
          expected[idx.getString("name")] = idx.getBoolean("unique") to cols
        }
      }
      assertEquals("Index mismatch on table `$tableName`", expected, actual)
    }

    // Verify seeded data survived migration intact.
    db.rawQuery("SELECT title FROM song WHERE id = 's1'", null).use { c ->
      assertTrue(c.moveToFirst())
      assertEquals("Track", c.getString(0))
    }
    db.rawQuery("SELECT position FROM playlist_song_map WHERE playlistId = 'p1' AND songId = 's1'", null)
      .use { c ->
        assertTrue(c.moveToFirst())
        assertEquals(0, c.getInt(0))
      }
    db.rawQuery("SELECT COUNT(1) FROM song_play_stats", null).use { c ->
      assertTrue(c.moveToFirst())
      assertEquals(1, c.getInt(0))
    }
    assertFalse(InternalDatabase.sharedTransactionExecutor.isShutdown)
    assertFalse(InternalDatabase.sharedQueryExecutor.isShutdown)
  }
}
