package echo.music.iad1tya.net

import com.music.echo.spotify.SpotifyPlaybackResolver
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig
import echo.music.iad1tya.spotify.SpotifyHashProvider
import echo.music.iad1tya.spotify.SpotifyMapper
import echo.music.iad1tya.spotify.models.SpotifySimpleArtist
import echo.music.iad1tya.spotify.models.SpotifyTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ApiDriftResilienceTest {

  @Test
  fun spotifyHashProvider_preservesPreviousHashAndRejectsInvalidHex() {
    val original = SpotifyHashProvider.getHash("home")
    val validNew = "1".repeat(64)

    val result =
      SpotifyHashProvider.updateHashes(
        mapOf(
          "home" to SpotifyHashProvider.RemoteHashEntry(hash = validNew, previousHash = null),
          "browseAll" to SpotifyHashProvider.RemoteHashEntry(hash = "not-a-valid-sha256"),
        ),
        SpotifyHashProvider.HashSource.REMOTE,
      )
    assertEquals(1, result.updated)
    assertEquals(validNew, SpotifyHashProvider.getHash("home"))
    assertEquals(original, SpotifyHashProvider.getPreviousHash("home"))

    // Restore original so other tests see clean state
    SpotifyHashProvider.updateHashes(
      mapOf("home" to SpotifyHashProvider.RemoteHashEntry(hash = original)),
      SpotifyHashProvider.HashSource.HARDCODED,
    )
  }

  @Test
  fun spotifyMapper_keepsRemixQualifierDistinction() {
    val originalScore =
      SpotifyMapper.matchScore(
        spotifyTitle = "Blinding Lights",
        spotifyArtist = "The Weeknd",
        spotifyDurationMs = 200_000,
        candidateTitle = "Blinding Lights",
        candidateArtist = "The Weeknd",
        candidateDurationSec = 200,
      )
    val remixScore =
      SpotifyMapper.matchScore(
        spotifyTitle = "Blinding Lights",
        spotifyArtist = "The Weeknd",
        spotifyDurationMs = 200_000,
        candidateTitle = "Blinding Lights (Remix)",
        candidateArtist = "The Weeknd",
        candidateDurationSec = 200,
      )
    assertTrue("Original should score higher than Remix ($originalScore vs $remixScore)", originalScore > remixScore)
  }

  @Test
  fun spotifyPlaybackResolver_returnsNullWhenNoCandidateMatches() {
    val resolver = SpotifyPlaybackResolver()
    val track =
      SpotifyTrack(
        id = "sp1",
        name = "Kesariya",
        artists = listOf(SpotifySimpleArtist(id = "a1", name = "Arijit Singh")),
        durationMs = 268_000,
      )
    val unrelated =
      SongItem(
        id = "yt_wrong",
        title = "Heavy Metal Karaoke Instrumental",
        artists = listOf(Artist(name = "Random Band", id = "ar1")),
        duration = 400,
        thumbnail = "https://example.com/t.jpg",
      )
    assertNull(resolver.findBestMatch(listOf(unrelated), track))
  }

  @Test
  fun remoteConfig_rejectsMalformedInvalidVersionAndClampsOutOfRangeValues() {
    assertNull(CadenceRemoteConfig.parse("<!doctype html><html>blocked</html>", synced = true))
    assertNull(CadenceRemoteConfig.parse("""{"configVersion": 0}""", synced = true))

    val parsed =
      CadenceRemoteConfig.parse(
        """
        {
          "configVersion": 2,
          "banner": { "actionUrl": "http://evil.example" },
          "network": { "requestTimeoutSec": 9999, "retryDelaysSec": [0, 5, 500] },
          "spotifyHashes": {
            "home": "not-a-sha256",
            "libraryV3": "${"a".repeat(64)}"
          },
          "spotify": { "disableOperations": ["browseAll", "browsePage"] },
          "lyrics": { "providerPriority": ["YouLyPlus", "LrcLib"] }
        }
        """.trimIndent(),
        synced = true,
      )
    assertNotNull(parsed)
    parsed!!
    assertEquals(60, parsed.requestTimeoutSec)
    assertEquals(listOf(1, 5, 60), parsed.retryDelaysSec)
    assertTrue(parsed.bannerActionUrl.startsWith("https://"))
    assertFalse(parsed.spotifyHashes.containsKey("home"))
    assertEquals("a".repeat(64), parsed.spotifyHashes["libraryV3"])
    assertEquals(setOf("browseAll", "browsePage"), parsed.spotifyDisabledOperations)
    assertEquals(listOf("YouLyPlus", "LrcLib"), parsed.lyricsProviderPriority)
  }
}
