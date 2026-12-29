package echo.music.iad1tya.generate

import echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartShuffleV2Test {

  @Test
  fun feedbackStore_zeroHistoryReturnsBaseRatio() {
    val ratio =
      SmartShuffleFeedbackStore.computeEffectiveDiscoveryRatio(
        baseRatio = 0.70f,
        acceptCount = 0f,
        rejectCount = 0f,
        minRatio = 0.40f,
        maxRatio = 0.85f,
      )
    assertEquals(0.70f, ratio, 0.001f)
  }

  @Test
  fun feedbackStore_acceptsShiftUpAndClampsAtMax() {
    val shifted =
      SmartShuffleFeedbackStore.computeEffectiveDiscoveryRatio(
        baseRatio = 0.70f,
        acceptCount = 10f,
        rejectCount = 0f,
        minRatio = 0.40f,
        maxRatio = 0.85f,
      )
    assertTrue("Expected > 0.70f after 10/10 accepts, got $shifted", shifted > 0.80f)
    assertTrue("Expected <= 0.85f clamp, got $shifted", shifted <= 0.85f)

    val clamped =
      SmartShuffleFeedbackStore.computeEffectiveDiscoveryRatio(
        baseRatio = 0.80f,
        acceptCount = 50f,
        rejectCount = 0f,
        minRatio = 0.40f,
        maxRatio = 0.85f,
      )
    assertEquals(0.85f, clamped, 0.001f)
  }

  @Test
  fun feedbackStore_earlySkipsShiftDownAndClampAtMin() {
    val shifted =
      SmartShuffleFeedbackStore.computeEffectiveDiscoveryRatio(
        baseRatio = 0.70f,
        acceptCount = 0f,
        rejectCount = 10f,
        minRatio = 0.40f,
        maxRatio = 0.85f,
      )
    assertTrue("Expected < 0.60f after 10/10 skips, got $shifted", shifted < 0.60f)

    val clamped =
      SmartShuffleFeedbackStore.computeEffectiveDiscoveryRatio(
        baseRatio = 0.50f,
        acceptCount = 0f,
        rejectCount = 50f,
        minRatio = 0.40f,
        maxRatio = 0.85f,
      )
    assertEquals(0.40f, clamped, 0.001f)
  }

  @Test
  fun beatVibeBonus_exactAndHalfDoubleTimeMatch() {
    val exact =
      computeBeatVibeBonus(
        seedBpm = 120f,
        seedKeyPitchClass = 0,
        seedKeyIsMinor = false,
        candBpm = 122f,
        candKeyPitchClass = 0,
        candKeyIsMinor = false,
      )
    assertEquals(MAX_BEAT_VIBE_BONUS, exact, 0.001f)

    val halfTime =
      computeBeatVibeBonus(
        seedBpm = 140f,
        seedKeyPitchClass = 0,
        seedKeyIsMinor = false,
        candBpm = 70f,
        candKeyPitchClass = 7, // Fifth (Camelot adjacent)
        candKeyIsMinor = false,
      )
    assertTrue("Expected half-time + fifth bonus > 0.10f, got $halfTime", halfTime > 0.10f)

    val far =
      computeBeatVibeBonus(
        seedBpm = 80f,
        seedKeyPitchClass = 0,
        seedKeyIsMinor = false,
        candBpm = 130f,
        candKeyPitchClass = 6,
        candKeyIsMinor = true,
      )
    assertEquals(0f, far, 0.001f)

    val missing = computeBeatVibeBonus(null, 0, false, 120f, 0, false)
    assertEquals(0f, missing, 0.001f)
  }

  @Test
  fun remoteConfig_parsesAndClampsSmartShuffleFieldsSafely() {
    val defaults = CadenceRemoteConfig.parse("""{"configVersion":1}""", synced = false)!!
    assertEquals(14.0, defaults.smartShuffle.halfLifeDays, 0.001)
    assertEquals(0.72f, defaults.smartShuffle.mmrLambda, 0.001f)
    assertEquals(0.70f, defaults.smartShuffle.discoveryRatio, 0.001f)
    assertEquals(3, defaults.smartShuffle.interleaveInterval)
    assertTrue(defaults.smartShuffle.enableListenBrainzSignals)

    val extreme =
      CadenceRemoteConfig.parse(
        """
        {
          "configVersion": 2,
          "smartShuffle": {
            "halfLifeDays": 999.0,
            "mmrLambda": -1.0,
            "discoveryMin": 0.99,
            "discoveryMax": 0.10,
            "discoveryRatio": 0.99,
            "interleaveInterval": 1,
            "enableListenBrainzSignals": false
          }
        }
        """.trimIndent(),
        synced = true,
      )!!
    assertEquals(90.0, extreme.smartShuffle.halfLifeDays, 0.001)
    assertEquals(0.30f, extreme.smartShuffle.mmrLambda, 0.001f)
    assertEquals(0.65f, extreme.smartShuffle.discoveryMin, 0.001f)
    assertEquals(0.70f, extreme.smartShuffle.discoveryMax, 0.001f)
    assertEquals(0.70f, extreme.smartShuffle.discoveryRatio, 0.001f)
    assertEquals(2, extreme.smartShuffle.interleaveInterval)
    assertFalse(extreme.smartShuffle.enableListenBrainzSignals)
  }

  @Test
  fun listenBrainzParsers_handlesValidAndMalformedPayloads() {
    val artists =
      ListenBrainzParsers.parseSimilarArtistsJson(
        """[{"name":"Artist A","score":100},{"artist_name":"Artist B","score":50}]""",
      )
    assertEquals(2, artists.size)
    assertEquals("Artist A", artists[0].name)
    assertEquals(1.0, artists[0].match!!, 0.001)
    assertEquals(0.5, artists[1].match!!, 0.001)

    val tracks =
      ListenBrainzParsers.parseSimilarRecordingsJson(
        """[{"recording_name":"Track X","artist_credit_name":"Artist X","score":80}]""",
      )
    assertEquals(1, tracks.size)
    assertEquals("Track X", tracks[0].name)
    assertEquals("Artist X", tracks[0].artist)

    val (mbidA, mbidR) =
      ListenBrainzParsers.parseMetadataLookupJson(
        """{"artist_mbids":["a-1"],"recording_mbid":"r-1"}""",
      )
    assertEquals("a-1", mbidA)
    assertEquals("r-1", mbidR)

    assertTrue(ListenBrainzParsers.parseSimilarArtistsJson("not-json").isEmpty())
    assertTrue(ListenBrainzParsers.parseSimilarRecordingsJson("{}").isEmpty())
  }

  @Test
  fun listenBrainzApi_opensCircuitBreakerAfterTwoTransientFailures() = runTest {
    var now = 1_000_000L
    var httpCalls = 0
    val api =
      RealListenBrainzTasteApi(
        cacheDir = null,
        httpGet = { _, _ ->
          httpCalls++
          LbHttpResponse(code = 503, body = null)
        },
        musicBrainzLookup = { _, _ -> "artist-mbid-1" to "rec-mbid-1" },
        clockMs = { now },
      )

    assertTrue(api.getSimilarArtists("A").getOrDefault(emptyList()).isEmpty())
    assertFalse(api.isCircuitOpen())
    assertTrue(api.getSimilarArtists("B").getOrDefault(emptyList()).isEmpty())
    assertTrue("Expected circuit breaker to open after 2x 503", api.isCircuitOpen())

    val callsBeforeBlocked = httpCalls
    assertTrue(api.getSimilarArtists("C").getOrDefault(emptyList()).isEmpty())
    assertEquals(callsBeforeBlocked, httpCalls)

    // After 30m cooldown, circuit closes again.
    now += 31L * 60L * 1000L
    assertFalse(api.isCircuitOpen())
  }
}
