package echo.music.iad1tya.data.sources.metadata

import echo.music.iad1tya.echomusic.updater.CadenceRemoteConfig
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetadataClientsTest {

  private class FakeCooldownStore : MusicBrainzClient.CooldownStore {
    var value: Long = 0L
    override fun getCooldownUntilMs(): Long = value
    override fun setCooldownUntilMs(untilMs: Long) {
      value = untilMs
    }
  }

  private val recMbid = "11111111-1111-1111-1111-111111111111"
  private val recMbid2 = "22222222-2222-2222-2222-222222222222"
  private val artistMbid = "33333333-3333-3333-3333-333333333333"

  private fun recordingDetailsJson(
    mbid: String = recMbid,
    isrc: String = "INB122300123",
    album: String = "Making Memories",
    date: String = "2023-08-18",
    label: String = "Warner Music India",
    lengthMs: Long = 171000L,
  ): String =
    """
    {
      "id": "$mbid",
      "title": "Softly",
      "length": $lengthMs,
      "isrcs": ["$isrc"],
      "artist-credit": [
        { "name": "Karan Aujla", "artist": { "id": "$artistMbid", "name": "Karan Aujla" } }
      ],
      "releases": [
        {
          "title": "$album",
          "date": "$date",
          "status": "Official",
          "release-group": { "primary-type": "Album" },
          "label-info": [{ "label": { "name": "$label" } }]
        }
      ],
      "relations": [
        { "type": "producer", "artist": { "name": "Ikky" } },
        { "type": "lyricist", "artist": { "name": "Karan Aujla" } }
      ]
    }
    """.trimIndent()

  @Test
  fun musicBrainz_exactIsrcMatch_returnsVerifiedMetadata() = runTest {
    val calls = mutableListOf<String>()
    val client =
      MusicBrainzClient(
        sleepMs = {},
        httpGet = { url, ua ->
          calls.add(url)
          assertTrue(ua.startsWith("CadenceMusic/"))
          when {
            url.contains("/isrc/") ->
              MetadataHttpResponse(200, """{"recordings":[{"id":"$recMbid"}]}""")
            url.contains("/recording/$recMbid") ->
              MetadataHttpResponse(200, recordingDetailsJson())
            else -> MetadataHttpResponse(404, null)
          }
        },
      )

    val result =
      client.lookupTrack(
        title = "Softly",
        artist = "Karan Aujla",
        durationMs = 171_000L,
        isrc = "INB122300123",
      )

    assertTrue(result is MetadataLookupResult.Found)
    val meta = (result as MetadataLookupResult.Found).data
    assertEquals(recMbid, meta.recordingMbid)
    assertEquals(artistMbid, meta.artistMbid)
    assertEquals("INB122300123", meta.isrc)
    assertEquals("Making Memories", meta.albumTitle)
    assertEquals("2023-08-18", meta.releaseDate)
    assertEquals("Warner Music India", meta.recordLabel)
    assertEquals(listOf("Karan Aujla"), meta.songwriters)
    assertEquals(listOf("Ikky"), meta.producers)
    assertEquals(2, calls.size)
  }

  @Test
  fun musicBrainz_strict5sWindow_acceptsWithin5sAndRejects6s() = runTest {
    val searchBody =
      """
      {
        "recordings": [
          {
            "id": "$recMbid",
            "title": "Softly",
            "length": 171000,
            "score": 98,
            "artist-credit": [{ "name": "Karan Aujla" }]
          }
        ]
      }
      """.trimIndent()

    assertEquals(
      recMbid,
      MusicBrainzClient.selectStrictRecordingMbid(
        jsonBody = searchBody,
        wantTitle = "Softly",
        wantArtist = "Karan Aujla",
        durationMs = 175_500L, // +4.5s
      ),
    )

    assertNull(
      MusicBrainzClient.selectStrictRecordingMbid(
        jsonBody = searchBody,
        wantTitle = "Softly",
        wantArtist = "Karan Aujla",
        durationMs = 177_000L, // +6.0s -> rejected
      ),
    )
  }

  @Test
  fun musicBrainz_rejectsUnwantedRemixCoverInstrumentalAndTies() {
    val remixOnly =
      """
      {
        "recordings": [
          {
            "id": "$recMbid",
            "title": "Softly (Remix)",
            "length": 171000,
            "score": 99,
            "artist-credit": [{ "name": "Karan Aujla" }]
          }
        ]
      }
      """.trimIndent()
    assertNull(
      MusicBrainzClient.selectStrictRecordingMbid(
        remixOnly,
        wantTitle = "Softly",
        wantArtist = "Karan Aujla",
        durationMs = 171_000L,
      ),
    )

    // Ambiguous tie between two different artists with same score/duration -> reject safely
    val tieJson =
      """
      {
        "recordings": [
          {
            "id": "$recMbid",
            "title": "Alfaaz",
            "length": 184000,
            "score": 96,
            "artist-credit": [{ "name": "Hamza Malik" }]
          },
          {
            "id": "$recMbid2",
            "title": "Alfaaz",
            "length": 184000,
            "score": 96,
            "artist-credit": [{ "name": "Hamza Malik, Zain Zohaib" }]
          }
        ]
      }
      """.trimIndent()
    assertNull(
      MusicBrainzClient.selectStrictRecordingMbid(
        tieJson,
        wantTitle = "Alfaaz",
        wantArtist = "Hamza Malik, Zain Zohaib",
        durationMs = 184_000L,
      ),
    )
  }

  @Test
  fun musicBrainz_rateLimiterEnforces1100msGap() = runTest {
    var fakeNow = 10_000L
    val sleeps = mutableListOf<Long>()
    val client =
      MusicBrainzClient(
        minRequestIntervalMs = 1_100L,
        clockMs = { fakeNow },
        sleepMs = { ms ->
          sleeps.add(ms)
          fakeNow += ms
        },
        httpGet = { url, _ ->
          if (url.contains("/isrc/")) {
            MetadataHttpResponse(200, """{"recordings":[{"id":"$recMbid"}]}""")
          } else {
            MetadataHttpResponse(200, recordingDetailsJson())
          }
        },
      )

    client.lookupTrack("Softly", "Karan Aujla", 171_000L, isrc = "INB122300123")
    assertEquals(listOf(1_100L), sleeps)
  }

  @Test
  fun musicBrainz_429WithRetryAfter_tripsPersistedCircuitBreaker() = runTest {
    val store = FakeCooldownStore()
    val fakeNow = 50_000L
    var calls = 0
    val client =
      MusicBrainzClient(
        clockMs = { fakeNow },
        sleepMs = {},
        cooldownStore = store,
        httpGet = { _, _ ->
          calls++
          MetadataHttpResponse(429, null, retryAfterSeconds = 2_400L) // 40m
        },
      )

    val first = client.lookupTrack("Softly", "Karan Aujla", 171_000L)
    val second = client.lookupTrack("Softly", "Karan Aujla", 171_000L)

    assertTrue(first is MetadataLookupResult.Error)
    assertTrue(second is MetadataLookupResult.Error)
    assertTrue(client.isCircuitOpen())
    assertEquals(1, calls)
    assertEquals(fakeNow + 2_400_000L, store.value)
  }

  @Test
  fun musicBrainz_twoConsecutiveErrors_trips15mCooldown() = runTest {
    val store = FakeCooldownStore()
    val fakeNow = 100_000L
    val client =
      MusicBrainzClient(
        clockMs = { fakeNow },
        sleepMs = {},
        cooldownStore = store,
        httpGet = { _, _ -> throw IOException("timeout") },
      )

    assertTrue(client.lookupTrack("A", "B", 180_000L) is MetadataLookupResult.Error)
    assertFalse(client.isCircuitOpen())
    assertTrue(client.lookupTrack("A", "B", 180_000L) is MetadataLookupResult.Error)
    assertTrue(client.isCircuitOpen())
    assertEquals(fakeNow + MusicBrainzClient.COOLDOWN_ERROR_MS, store.value)
  }

  @Test
  fun wikidata_rejectsInvalidOrMissingQId_neverCallsHttp() = runTest {
    var called = false
    val client =
      WikidataClient(
        httpGet = { _, _ ->
          called = true
          MetadataHttpResponse(200, "{}")
        },
      )

    assertTrue(client.fetchArtistFacts(null) is MetadataLookupResult.NotFound)
    assertTrue(client.fetchArtistFacts("Karan Aujla") is MetadataLookupResult.NotFound)
    assertTrue(client.fetchArtistFacts("") is MetadataLookupResult.NotFound)
    assertFalse(called)
  }

  @Test
  fun wikidata_parsesSafeClaimsAndStripsUnsafeUrls() = runTest {
    val entityJson =
      """
      {
        "entities": {
          "Q999999": {
            "claims": {
              "P569": [{ "mainsnak": { "datavalue": { "value": { "time": "+1997-01-18T00:00:00Z" } } } }],
              "P19": [{ "mainsnak": { "datavalue": { "value": { "id": "Q12345" } } } }],
              "P856": [{ "mainsnak": { "datavalue": { "value": "http://insecure.example.com" } } }],
              "P2003": [{ "mainsnak": { "datavalue": { "value": "karanaujla" } } }],
              "P2002": [{ "mainsnak": { "datavalue": { "value": "karanaujla_off" } } }],
              "P1902": [{ "mainsnak": { "datavalue": { "value": "6DARBhWbfcS9E4yJzcliqQ" } } }]
            }
          }
        }
      }
      """.trimIndent()
    val placeJson =
      """
      {
        "entities": {
          "Q12345": { "labels": { "en": { "value": "Ghurala, Punjab" } } }
        }
      }
      """.trimIndent()

    val client =
      WikidataClient(
        httpGet = { url, _ ->
          if (url.contains("ids=Q999999")) MetadataHttpResponse(200, entityJson)
          else MetadataHttpResponse(200, placeJson)
        },
      )

    val result = client.fetchArtistFacts("Q999999")
    assertTrue(result is MetadataLookupResult.Found)
    val facts = (result as MetadataLookupResult.Found).data
    assertEquals("Q999999", facts.qId)
    assertEquals("Ghurala, Punjab", facts.origin)
    assertEquals(1997, facts.activeSinceYear)
    assertEquals(3, facts.officialLinks.size) // http:// P856 stripped!
    assertNull(facts.officialLinks.find { it.label == "Website" })
    assertNotNull(facts.officialLinks.find { it.url == "https://www.instagram.com/karanaujla/" })
  }

  @Test
  fun remoteConfig_parsesMetadataFlagsWithSafeDefaults() {
    val withBlock =
      """
      {
        "configVersion": 2,
        "metadata": {
          "enableMusicBrainz": false,
          "enableWikidata": true,
          "enableTheAudioDb": false,
          "maxHealerLookupsPerRun": 5
        }
      }
      """.trimIndent()
    val parsed = CadenceRemoteConfig.parse(withBlock, synced = true)
    assertNotNull(parsed)
    assertFalse(parsed!!.enableMusicBrainz)
    assertTrue(parsed.enableWikidata)
    assertFalse(parsed.enableTheAudioDb)
    assertEquals(5, parsed.maxHealerLookupsPerRun)

    // Missing "metadata" block defaults safely
    val legacy = CadenceRemoteConfig.parse("""{"configVersion":1}""", synced = true)
    assertNotNull(legacy)
    assertTrue(legacy!!.enableMusicBrainz)
    assertTrue(legacy.enableWikidata)
    assertFalse(legacy.enableTheAudioDb)
    assertEquals(10, legacy.maxHealerLookupsPerRun)
  }
}
