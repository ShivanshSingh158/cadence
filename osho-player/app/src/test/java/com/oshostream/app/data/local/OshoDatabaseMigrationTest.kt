package com.oshostream.app.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OshoDatabaseMigrationTest {
  private val testDbNames = mutableListOf<String>()

  @After
  fun tearDown() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    testDbNames.forEach { name ->
      OshoDatabase.closeInstance(name)
      ctx.deleteDatabase(name)
    }
  }

  @Test
  fun exportedSchemaV23AssetExists() {
    val stream =
      requireNotNull(
        javaClass.classLoader?.getResourceAsStream(
          "com.oshostream.app.data.local.OshoDatabase/23.json"
        )
      ) {
        "Expected exported Room schema 23.json on test classpath"
      }
    val schemaJson = stream.bufferedReader().use { it.readText() }
    assertTrue(schemaJson.contains("\"version\": 23"))
    assertTrue(schemaJson.contains("episode_cache_fts"))
    assertTrue(schemaJson.contains("transcript_cache_fts"))
    assertTrue(schemaJson.contains("index_episode_cache_primaryGenreId"))
  }

  @Test
  fun freshDatabaseOpensAtV23AndSupportsFtsAndDao() = runBlocking {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_fresh_${System.nanoTime()}.db"
    testDbNames.add(dbName)

    val db = OshoDatabase.getInstance(ctx, dbName)
    assertTrue(db.openHelper.writableDatabase.isOpen)
    assertEquals(23, db.openHelper.writableDatabase.version)

    val dao = db.oshoDao()
    val ep =
      EpisodeCacheEntity(
        slug = "ytv:test123",
        seriesSlug = "ytch:test",
        seriesTitle = "Test Series",
        title = "Meditation Awareness Talk",
        episodeIndex = 1,
        durationText = "45:00",
        durationMs = 2_700_000L,
        audioUrl = "https://example.com/audio.m4a",
        imageUrl = null,
        description = "Spoken discourse on awareness",
        language = "english",
        cachedAt = 1_700_000_000_000L,
      )
    dao.upsertEpisodes(listOf(ep))
    val loaded = dao.getEpisodeCache("ytv:test123")
    assertNotNull(loaded)
    assertEquals("Meditation Awareness Talk", loaded?.title)
  }

  @Test
  fun migrateFromV1ToV23SucceedsWithoutDataLossAndAddsIndices() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_mig_${System.nanoTime()}.db"
    testDbNames.add(dbName)
    val dbFile = ctx.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()

    // Create minimal v1 schema (playback_progress, bookmarks, downloads) and seed one row
    SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { v1 ->
      v1.execSQL(
        """CREATE TABLE IF NOT EXISTS `playback_progress` (
                    `episodeSlug` TEXT NOT NULL, `seriesSlug` TEXT NOT NULL, `seriesTitle` TEXT NOT NULL,
                    `episodeTitle` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL,
                    `playbackSpeed` REAL NOT NULL, `audioUrl` TEXT NOT NULL, `imageUrl` TEXT,
                    `lastPlayedAt` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL, PRIMARY KEY(`episodeSlug`)
                )"""
      )
      v1.execSQL(
        """CREATE TABLE IF NOT EXISTS `bookmarks` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `episodeSlug` TEXT NOT NULL,
                    `episodeTitle` TEXT NOT NULL, `seriesTitle` TEXT NOT NULL,
                    `timestampMs` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL
                )"""
      )
      v1.execSQL(
        """CREATE TABLE IF NOT EXISTS `downloads` (
                    `episodeSlug` TEXT NOT NULL, `seriesSlug` TEXT NOT NULL, `seriesTitle` TEXT NOT NULL,
                    `episodeTitle` TEXT NOT NULL, `audioUrl` TEXT NOT NULL, `localPath` TEXT NOT NULL,
                    `fileSizeBytes` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, `imageUrl` TEXT,
                    `downloadedAt` INTEGER NOT NULL, PRIMARY KEY(`episodeSlug`)
                )"""
      )
      v1.execSQL(
        """INSERT INTO `playback_progress` VALUES (
                    'ep-v1', 'ser-v1', 'Series V1', 'Episode V1', 12000, 60000, 1.0,
                    'https://example.com/a.mp3', NULL, 1700000000, 0
                )"""
      )
      v1.version = 1
    }

    val db = OshoDatabase.getInstance(ctx, dbName)
    val sqlite = db.openHelper.writableDatabase
    assertEquals(23, sqlite.version)

    sqlite
      .query(
        "SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_episode_cache_cachedAt'"
      )
      .use { idxCursor -> assertTrue(idxCursor.moveToFirst()) }

    sqlite
      .query("SELECT episodeTitle, positionMs FROM playback_progress WHERE episodeSlug = 'ep-v1'")
      .use { c ->
        assertTrue(c.moveToFirst())
        assertEquals("Episode V1", c.getString(0))
        assertEquals(12_000L, c.getLong(1))
      }
  }
}
