package echo.music.iad1tya.data.sources.radio

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RadioIntegrationTest {
  @Before
  fun setUp() {
    RadioStreamRegistry.clearForTests()
    HearthisClient.resetForTests()
  }

  @Test
  fun radioStreamRegistry_deadStationExpiresAfter24Hours() {
    val t0 = 1_700_000_000_000L
    RadioStreamRegistry.markStationDead("uuid-1", nowMs = t0)
    assertTrue(RadioStreamRegistry.isStationDead("uuid-1", nowMs = t0))
    assertTrue(RadioStreamRegistry.isStationDead("radio_uuid-1", nowMs = t0 + 23L * 3600_000L))
    assertFalse(RadioStreamRegistry.isStationDead("uuid-1", nowMs = t0 + 25L * 3600_000L))
  }

  @Test
  fun radioStreamRegistry_capsAt50EntriesAndRejectsHttp() {
    RadioStreamRegistry.registerStation(
      RadioStation(uuid = "http-only", name = "Bad", streamUrl = "http://example.com/live.mp3"),
    )
    assertNull(RadioStreamRegistry.resolveStreamUrl("radio_http-only"))

    for (i in 1..60) {
      RadioStreamRegistry.registerStation(
        RadioStation(
          uuid = "s$i",
          name = "Station $i",
          streamUrl = "https://example.com/s$i.mp3",
        ),
        nowMs = i.toLong() * 1000L,
      )
    }
    // Oldest entries (s1..s10) evicted; newest (s60) retained
    assertNull(RadioStreamRegistry.resolveStreamUrl("radio_s1"))
    assertEquals("https://example.com/s60.mp3", RadioStreamRegistry.resolveStreamUrl("radio_s60"))
  }

  @Test
  fun radioBrowser_filtersHttpLowBitratePlaylistAndDeadStations() {
    val now = 10_000L
    RadioStreamRegistry.markStationDead("dead-uuid", nowMs = now)
    val raw =
      """
      [
        {"stationuuid":"ok-1","name":"LoFi Radio","url_resolved":"https://stream.example.com/lofi.mp3","bitrate":128,"lastcheckok":1,"country":"India"},
        {"stationuuid":"http-1","name":"HTTP Radio","url_resolved":"http://stream.example.com/lofi.mp3","bitrate":128,"lastcheckok":1},
        {"stationuuid":"low-1","name":"Low Bitrate","url_resolved":"https://stream.example.com/low.mp3","bitrate":24,"lastcheckok":1},
        {"stationuuid":"pls-1","name":"Playlist Wrap","url_resolved":"https://stream.example.com/live.pls","bitrate":128,"lastcheckok":1},
        {"stationuuid":"dead-uuid","name":"Dead Radio","url_resolved":"https://stream.example.com/dead.mp3","bitrate":128,"lastcheckok":1},
        {"stationuuid":"bad-check","name":"Broken Radio","url_resolved":"https://stream.example.com/broken.mp3","bitrate":128,"lastcheckok":0}
      ]
      """.trimIndent()

    val parsed = RadioBrowserClient.parseStationsJson(raw, nowMs = now)
    assertEquals(1, parsed.size)
    assertEquals("ok-1", parsed.first().uuid)
  }

  @Test
  fun radioBrowser_failsOverFromFirstMirrorToSecondMirror() = runBlocking {
    val calls = mutableListOf<String>()
    val client =
      OkHttpClient.Builder()
        .addInterceptor { chain ->
          val url = chain.request().url.toString()
          calls += url
          assertTrue(chain.request().header("User-Agent")?.startsWith("CadenceMusic/") == true)
          if (url.startsWith("https://mirror1.test")) {
            Response.Builder()
              .request(chain.request())
              .protocol(Protocol.HTTP_1_1)
              .code(503)
              .message("Unavailable")
              .body("".toResponseBody("text/plain".toMediaType()))
              .build()
          } else {
            val json =
              """[{"stationuuid":"m2","name":"Hindi Hits","url_resolved":"https://cdn.test/hindi.mp3","bitrate":128,"lastcheckok":1,"country":"India"}]"""
            Response.Builder()
              .request(chain.request())
              .protocol(Protocol.HTTP_1_1)
              .code(200)
              .message("OK")
              .body(json.toResponseBody("application/json".toMediaType()))
              .build()
          }
        }
        .build()

    val result =
      RadioBrowserClient.fetchStations(
        category = RadioCategory.HINDI,
        client = client,
        mirrorsOverride = listOf("https://mirror1.test", "https://mirror2.test"),
      )
    assertFalse(result.failed)
    assertEquals(1, result.items.size)
    assertEquals("m2", result.items.first().uuid)
    assertEquals(2, calls.size)
  }

  @Test
  fun hearthis_parsesValidDropsMalformedAndHonors429Cooldown() = runBlocking {
    val raw =
      """
      [
        {"id":"101","title":"Sunset Deep House","duration":3600,"stream_url":"https://stream.hearthis.at/101.mp3","user":{"username":"DJ Pulse"},"genre":"Deep House"},
        {"id":"102","title":"No Stream","duration":3600,"user":{"username":"DJ X"}},
        {"id":"103","title":"HTTP Only","duration":3600,"stream_url":"http://stream.hearthis.at/103.mp3","user":{"username":"DJ Y"}},
        {"id":"104","title":"Too Short","duration":30,"stream_url":"https://stream.hearthis.at/104.mp3","user":{"username":"DJ Z"}}
      ]
      """.trimIndent()
    val parsed = HearthisClient.parseMixesJson(raw)
    assertEquals(1, parsed.size)
    assertEquals("101", parsed.first().id)

    val callCount = AtomicInteger(0)
    val rateLimitedClient =
      OkHttpClient.Builder()
        .addInterceptor { chain ->
          callCount.incrementAndGet()
          Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(429)
            .message("Too Many Requests")
            .header("Retry-After", "90")
            .body("{}".toResponseBody("application/json".toMediaType()))
            .build()
        }
        .build()

    val first =
      HearthisClient.fetchPopularMixes(
        client = rateLimitedClient,
        baseUrlOverride = "https://hearthis.test",
        nowMs = 1_000_000L,
      )
    assertTrue(first.failed)
    assertTrue(first.items.isEmpty())
    assertTrue(HearthisClient.isInCooldown(nowMs = 1_050_000L))

    // Second call inside 90s cooldown must skip network entirely
    val second =
      HearthisClient.fetchPopularMixes(
        client = rateLimitedClient,
        baseUrlOverride = "https://hearthis.test",
        nowMs = 1_050_000L,
      )
    assertTrue(second.failed)
    assertEquals(1, callCount.get())
  }

  @Test
  fun radioStation_resolvesArtworkFallbacksAndFrequency() {
    val bigFm =
      RadioStation(
        uuid = "big927",
        name = "BIG 92.7 FM",
        streamUrl = "https://stream.example.com/big.mp3",
        faviconUrl = "http://insecure.example.com/favicon.ico",
        homepageUrl = "https://www.bigfmindia.com/live",
      )
    assertEquals("92.7", extractStationFrequency(bigFm.name))
    assertEquals("bigfmindia.com", extractHomepageDomain(bigFm.homepageUrl))
    assertEquals("https://icon.horse/icon/bigfmindia.com", bigFm.bestArtworkUrl)
    assertEquals("https://icon.horse/icon/bigfmindia.com", bigFm.fallbackArtworkUrl)

    val withHttpsLogo =
      bigFm.copy(faviconUrl = "https://cdn.bigfmindia.com/logo.png")
    assertEquals("https://cdn.bigfmindia.com/logo.png", withHttpsLogo.bestArtworkUrl)
    assertEquals("https://icon.horse/icon/bigfmindia.com", withHttpsLogo.fallbackArtworkUrl)

    val icoFallback =
      bigFm.copy(faviconUrl = "https://cdn.bigfmindia.com/favicon.ico")
    assertEquals("https://icon.horse/icon/bigfmindia.com", icoFallback.bestArtworkUrl)

    assertNull(extractStationFrequency("Vividh Bharati"))
  }

  @Test
  fun radioStreamRegistry_togglesFavoritesById() {
    val station =
      RadioStation(
        uuid = "fav-1",
        name = "BIG 92.7 FM",
        streamUrl = "https://stream.example.com/big.mp3",
        country = "India",
        bitrateKbps = 128,
        codec = "MP3",
      )
    RadioStreamRegistry.registerStation(station)
    assertFalse(RadioStreamRegistry.isFavorite(station.mediaId))
    assertEquals(true, RadioStreamRegistry.toggleFavoriteById(station.mediaId))
    assertTrue(RadioStreamRegistry.isFavorite(station.mediaId))
    assertEquals(1, RadioStreamRegistry.favorites.value.size)
    assertEquals(false, RadioStreamRegistry.toggleFavoriteById(station.mediaId))
    assertFalse(RadioStreamRegistry.isFavorite(station.mediaId))
  }

  @Test
  fun hearthis_fetchMixesForCategory_queriesRegionalAndNeverFallsBackToGlobal() = runBlocking {
    val requestedUrls = mutableListOf<String>()
    val client =
      OkHttpClient.Builder()
        .addInterceptor { chain ->
          val url = chain.request().url.toString()
          requestedUrls += url
          val json =
            when {
              url.contains("t=bollywood") ->
                """[{"id":"b1","title":"Bollywood Club Mix","duration":3600,"stream_url":"https://s.hearthis.at/b1.mp3","user":{"username":"DJ Kabir"},"genre":"Bollywood"},{"id":"u1","title":"Generic Track","duration":1800,"stream_url":"https://s.hearthis.at/u1.mp3","user":{"username":"DJ Other"},"genre":"Trance"}]"""
              url.contains("t=hindi") ->
                """[{"id":"b1","title":"Bollywood Club Mix","duration":3600,"stream_url":"https://s.hearthis.at/b1.mp3","user":{"username":"DJ Kabir"},"genre":"Bollywood"},{"id":"h1","title":"Hindi Retro Remixes","duration":2400,"stream_url":"https://s.hearthis.at/h1.mp3","user":{"username":"DJ Rohan"},"genre":"Hindi"}]"""
              else -> "[]"
            }
          Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(json.toResponseBody("application/json".toMediaType()))
            .build()
        }
        .build()

    val hindi =
      HearthisClient.fetchMixesForCategory(
        category = RadioCategory.HINDI,
        client = client,
        baseUrlOverride = "https://hearthis.test",
        nowMs = 5_000_000L,
      )
    assertFalse(hindi.failed)
    assertEquals(3, hindi.items.size)
    // Relevant Bollywood/Hindi matches ranked ahead of generic non-matching item
    assertTrue(hindi.items.take(2).map { it.id }.containsAll(listOf("b1", "h1")))
    assertEquals("u1", hindi.items.last().id)
    assertTrue(requestedUrls.none { it.contains("/feed/") })

    requestedUrls.clear()
    val news =
      HearthisClient.fetchMixesForCategory(
        category = RadioCategory.NEWS,
        client = client,
        baseUrlOverride = "https://hearthis.test",
        nowMs = 5_000_000L,
      )
    assertTrue(news.items.isEmpty())
    assertEquals(0, requestedUrls.size)

    val punjabiEmpty =
      HearthisClient.fetchMixesForCategory(
        category = RadioCategory.PUNJABI,
        client = client,
        baseUrlOverride = "https://hearthis.test",
        nowMs = 5_000_000L,
      )
    assertTrue(punjabiEmpty.items.isEmpty())
    assertTrue(requestedUrls.none { it.contains("/feed/") })
  }

  @Test
  fun radioFormatters_normalizeNamesMonogramsAndDurations() {
    assertEquals("Bollywood 90s Radio", formatStationDisplayName("bollywood 90s radio"))
    assertEquals("BIG 92.7 FM", formatStationDisplayName("BIG 92.7 FM"))
    assertEquals("AIR Vividh Bharati HD", formatStationDisplayName("air vividh bharati hd"))

    assertEquals("92.7", extractStationMonogram("BIG 92.7 FM"))
    assertEquals("B90", extractStationMonogram("Bollywood 90s Radio"))
    assertEquals("CR", extractStationMonogram("Chillwave Radio"))
    assertEquals("DF", extractStationMonogram("Diverse FM"))

    assertEquals("58m", formatMixDuration(3480))
    assertEquals("1h 12m", formatMixDuration(4320))
    assertEquals("2h", formatMixDuration(7200))
    assertNull(formatMixDuration(0))
  }
}
