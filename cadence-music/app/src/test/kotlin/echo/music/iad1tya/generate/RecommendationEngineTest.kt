package echo.music.iad1tya.generate

import androidx.datastore.preferences.core.mutablePreferencesOf
import echo.music.iad1tya.constants.LastFMUsernameKey
import echo.music.iad1tya.db.entities.RecommendationExclusionEntity
import echo.music.iad1tya.db.entities.SongPlayStatsEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RecommendationEngineTest {
  private lateinit var fakeStatsDao: FakeSongPlayStatsDao
  private lateinit var fakeExclusionDao: FakeRecommendationExclusionDao
  private lateinit var fakeTasteDao: FakeTasteProfileDao
  private lateinit var fakeApi: FakeLastFmTasteApi
  private lateinit var fakeDataStore: FakePreferencesDataStore
  private lateinit var tasteProfileProvider: TasteProfileProvider
  private lateinit var engine: RecommendationEngine

  @Before
  fun setup() {
    fakeStatsDao = FakeSongPlayStatsDao()
    fakeExclusionDao = FakeRecommendationExclusionDao()
    fakeTasteDao = FakeTasteProfileDao()
    fakeApi = FakeLastFmTasteApi()
    fakeDataStore = FakePreferencesDataStore(mutablePreferencesOf(LastFMUsernameKey to "test_user"))
    tasteProfileProvider = TasteProfileProvider(fakeTasteDao, fakeApi, fakeDataStore, fakeStatsDao)
    engine =
      RecommendationEngine(
          songPlayStatsDao = fakeStatsDao,
          recommendationExclusionDao = fakeExclusionDao,
          tasteProfileProvider = tasteProfileProvider,
          lastFmTasteApi = fakeApi,
          database = null,
        )
        .apply {
          allowNullDatabaseForTesting = true
        }
  }

  @Test
  fun testNullDatabaseFailsWhenNotTestingAllowed() = runTest {
    fakeStatsDao.upsert(
      SongPlayStatsEntity(
        trackKey = "blinding lights|the weeknd",
        title = "Blinding Lights",
        artist = "The Weeknd",
        videoId = "seed_vid",
        totalPlayTimeMs = 300_000L,
        playCount = 10,
        skipCount = 0,
        lastPlayedAtMillis = System.currentTimeMillis(),
      ),
    )

    val strictEngine =
      RecommendationEngine(
        songPlayStatsDao = fakeStatsDao,
        recommendationExclusionDao = fakeExclusionDao,
        tasteProfileProvider = tasteProfileProvider,
        lastFmTasteApi = fakeApi,
        database = null,
      )
    strictEngine.allowNullDatabaseForTesting = false

    val result = strictEngine.generate(10)
    assertTrue("Null database must fail when not explicitly allowed", result.isFailure)
    assertTrue(result.exceptionOrNull()?.message?.contains("Database not available") == true)
  }

  @Test
  fun testEmptyHistoryFailsGracefully() = runTest {
    val result = engine.generate(20)
    assertTrue("Empty history should fail", result.isFailure)
    assertTrue(result.exceptionOrNull()?.message?.contains("No listening history") == true)
  }

  @Test
  fun testAllExcludedFailsGracefully() = runTest {
    fakeStatsDao.upsert(
      SongPlayStatsEntity(
        trackKey = "bad song|bad artist",
        title = "Bad Song",
        artist = "Bad Artist",
        videoId = "vid1",
        totalPlayTimeMs = 120_000L,
        playCount = 5,
        skipCount = 0,
        lastPlayedAtMillis = System.currentTimeMillis(),
      ),
    )
    fakeExclusionDao.upsert(
      RecommendationExclusionEntity(
        trackKey = "bad song|bad artist",
        excludedAtMillis = System.currentTimeMillis(),
        trackName = "Bad Song",
        artistName = "Bad Artist",
      ),
    )

    val result = engine.generate(20)
    assertTrue("All excluded should fail", result.isFailure)
    assertTrue(
      result.exceptionOrNull()?.message?.contains("All candidate tracks have been excluded") ==
        true,
    )
  }

  @Test
  fun testRecommendationSucceedsWithLocalSeedsAndLastFmSignals() = runTest {
    fakeStatsDao.upsert(
      SongPlayStatsEntity(
        trackKey = "blinding lights|the weeknd",
        title = "Blinding Lights",
        artist = "The Weeknd",
        videoId = "seed_vid",
        totalPlayTimeMs = 300_000L,
        playCount = 10,
        skipCount = 0,
        lastPlayedAtMillis = System.currentTimeMillis(),
      ),
    )

    val result = engine.generate(10)
    assertTrue("Generation should succeed", result.isSuccess)
    val playlistId = result.getOrNull()
    assertTrue(
      "PlaylistId should start with local_taste_",
      playlistId?.startsWith("local_taste_") == true,
    )
  }

  @Test
  fun testRecommendationDegradesToLocalOnlyOnLastFmFailure() = runTest {
    fakeStatsDao.upsert(
      SongPlayStatsEntity(
        trackKey = "blinding lights|the weeknd",
        title = "Blinding Lights",
        artist = "The Weeknd",
        videoId = "seed_vid",
        totalPlayTimeMs = 300_000L,
        playCount = 10,
        skipCount = 0,
        lastPlayedAtMillis = System.currentTimeMillis(),
      ),
    )

    fakeApi.shouldFail = true

    val result = engine.generate(10)
    assertTrue("Generation should succeed even when Last.fm fails", result.isSuccess)
    val playlistId = result.getOrNull()
    assertTrue(
      "PlaylistId should start with local_taste_",
      playlistId?.startsWith("local_taste_") == true,
    )
  }

  @Test
  fun testSelectWithMmrPromotesArtistDiversity() {
    fun cand(id: String, title: String, artist: String, relevance: Float, isDiscovery: Boolean = true) =
      MmrCandidate(
        song =
          com.music.innertube.models.SongItem(
            id = id,
            title = title,
            artists = listOf(com.music.innertube.models.Artist(name = artist, id = null)),
            album = null,
            duration = null,
            thumbnail = "",
          ),
        relevance = relevance,
        isDiscovery = isDiscovery,
        leadArtist = artist.lowercase(),
        allArtists = setOf(artist.lowercase()),
        titleStem = normalizeTitleStem(title),
        genres = emptySet(),
      )

    val picked =
      selectWithMmr(
        candidates =
          listOf(
            cand("1", "Track One", "Artist A", 1.00f),
            cand("2", "Track Two", "Artist A", 0.99f),
            cand("3", "Track Three", "Artist B", 0.92f),
          ),
        count = 2,
      )

    org.junit.Assert.assertEquals(listOf("1", "3"), picked.map { it.song.id })
  }

  @Test
  fun testBlendDiscoveryAndFamiliarTargetsSeventyThirty() {
    fun cand(id: String, artist: String, relevance: Float, isDiscovery: Boolean) =
      MmrCandidate(
        song =
          com.music.innertube.models.SongItem(
            id = id,
            title = "Song $id",
            artists = listOf(com.music.innertube.models.Artist(name = artist, id = null)),
            album = null,
            duration = null,
            thumbnail = "",
          ),
        relevance = relevance,
        isDiscovery = isDiscovery,
        leadArtist = artist.lowercase(),
        allArtists = setOf(artist.lowercase()),
        titleStem = "song $id",
        genres = emptySet(),
      )

    val discovery = (1..8).map { cand("d$it", "DArtist$it", 1.0f - it * 0.05f, true) }
    val familiar = (1..8).map { cand("f$it", "FArtist$it", 1.0f - it * 0.05f, false) }

    val blended = blendDiscoveryAndFamiliar(discovery, familiar, count = 10, discoveryRatio = 0.70f)
    org.junit.Assert.assertEquals(10, blended.size)
    org.junit.Assert.assertEquals(7, blended.count { it.isDiscovery })
    org.junit.Assert.assertEquals(3, blended.count { !it.isDiscovery })
  }
}
