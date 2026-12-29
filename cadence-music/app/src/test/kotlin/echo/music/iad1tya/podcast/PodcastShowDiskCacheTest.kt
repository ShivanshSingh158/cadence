package echo.music.iad1tya.podcast

import com.music.innertube.models.Artist
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class PodcastShowDiskCacheTest {
  private lateinit var tempDir: File

  @Before
  fun setUp() {
    tempDir = Files.createTempDirectory("show_cache_test").toFile()
    PodcastShowDiskCache.setRootDirForTest(tempDir)
    ShowChannelLinkStore.resetForTest()
    PodcastFollowRepository.setFollowedKeysForTest(emptySet())
  }

  @After
  fun tearDown() {
    PodcastShowDiskCache.setRootDirForTest(null)
    tempDir.deleteRecursively()
  }

  @Test
  fun writesAndReadsShowSnapshotAcrossPrefixes() {
    val pl =
      PlaylistItem(
        id = "PLshow123",
        title = "Unplugged with Shubhankar",
        author = Artist(name = "Shubhankar Mishra", id = "UCshubhankar123456"),
        songCountText = "220 episodes",
        thumbnail = "https://example.com/thumb.jpg",
        playEndpoint = null,
        shuffleEndpoint = null,
        radioEndpoint = null,
        isPodcast = true,
      )
    val songs =
      listOf(
        SongItem(
          id = "ep1",
          title = "Vedika Pinto On Musafir Cafe",
          artists = listOf(Artist("Shubhankar Mishra", "UCshubhankar123456")),
          duration = 8586,
          thumbnail = "https://example.com/ep1.jpg",
          publishedText = "2 days ago",
          description = "Full conversation.",
        ),
      )

    PodcastShowDiskCache.write(CachedPodcastShowSnapshot.fromShow("MPSPPLshow123", pl, songs))

    val hit = PodcastShowDiskCache.read("VLPLshow123")
    assertNotNull(hit)
    assertEquals("PLshow123", hit!!.showKey)
    assertEquals("Unplugged with Shubhankar", hit.title)
    assertEquals(1, hit.episodes.size)
    assertEquals(8586, hit.episodes.first().durationSec)
  }

  @Test
  fun consumesHeaderSeedExactlyOnce() {
    val seed =
      PlaylistItem(
        id = "MPSPPLseed01",
        title = "Seeded Show",
        author = null,
        songCountText = "10 episodes",
        thumbnail = "https://example.com/s.jpg",
        playEndpoint = null,
        shuffleEndpoint = null,
        radioEndpoint = null,
        isPodcast = true,
      )
    PodcastShowDiskCache.seedHeaderInMemory(seed)
    assertEquals("Seeded Show", PodcastShowDiskCache.consumeHeaderSeed("PLseed01")?.title)
    assertNull(PodcastShowDiskCache.consumeHeaderSeed("PLseed01"))
  }

  @Test
  fun quarantinesCorruptJsonFileSafely() {
    val corruptKey = "PLcorrupt999"
    val validPl =
      PlaylistItem(
        id = corruptKey,
        title = "Corrupt",
        author = null,
        songCountText = null,
        thumbnail = null,
        playEndpoint = null,
        shuffleEndpoint = null,
        radioEndpoint = null,
        isPodcast = true,
      )
    PodcastShowDiskCache.write(CachedPodcastShowSnapshot.fromShow(corruptKey, validPl, emptyList()))
    val jsonFile = tempDir.listFiles()?.firstOrNull { it.extension == "json" && it.name != "index.json" }
    assertNotNull(jsonFile)
    jsonFile!!.writeText("{not valid json")
    PodcastShowDiskCache.setRootDirForTest(tempDir) // clear memory cache so disk read happens

    assertNull(PodcastShowDiskCache.read(corruptKey))
  }
}
