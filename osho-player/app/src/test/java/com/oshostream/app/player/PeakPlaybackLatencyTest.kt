package com.oshostream.app.player

import com.oshostream.app.data.remote.AudioAbrRung
import com.oshostream.app.data.remote.AudioTrackOption
import com.oshostream.app.data.remote.YouTubeCipherEngine
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Test

class PeakPlaybackLatencyTest {

  @Test
  fun fastRungCacheKeyFor_matchesPrewarmLowestRungKey() {
    val hqUrl = "https://example.com/audio_251"
    val lowUrl = "https://example.com/audio_249"
    val track =
      AudioTrackOption(
        trackKey = "en_orig",
        label = "English",
        shortBadge = "EN",
        languageCode = "en",
        isOriginal = true,
        isAutoDubbed = false,
        streamUrl = hqUrl,
        mimeType = "audio/webm",
        codecs = "opus",
        bitrateBps = 160_000,
        abrRungs =
          listOf(
            AudioAbrRung(itag = 249, streamUrl = lowUrl, bitrateBps = 50_000),
            AudioAbrRung(itag = 251, streamUrl = hqUrl, bitrateBps = 160_000),
          ),
      )

    assertEquals(
      "ytv_t:abc123:en_orig:r249",
      ExoCacheProvider.fastRungCacheKeyFor("ytv_t:abc123:en_orig", track),
    )
  }

  @Test
  fun fastRungCacheKeyFor_returnsBaseKeyWhenPrimaryIsLowestOrNullForSingleRung() {
    val single =
      AudioTrackOption(
        trackKey = "en_orig",
        label = "English",
        shortBadge = "EN",
        languageCode = "en",
        isOriginal = true,
        isAutoDubbed = false,
        streamUrl = "https://example.com/audio_140",
        bitrateBps = 128_000,
        abrRungs = listOf(AudioAbrRung(itag = 140, streamUrl = "https://example.com/audio_140")),
      )
    assertNull(ExoCacheProvider.fastRungCacheKeyFor("ytv_t:x:en_orig", single))

    val primaryIsLowest =
      single.copy(
        abrRungs =
          listOf(
            AudioAbrRung(itag = 139, streamUrl = "https://example.com/audio_140", bitrateBps = 48_000),
            AudioAbrRung(itag = 140, streamUrl = "https://example.com/audio_high", bitrateBps = 128_000),
          )
      )
    assertEquals(
      "ytv_t:x:en_orig",
      ExoCacheProvider.fastRungCacheKeyFor("ytv_t:x:en_orig", primaryIsLowest),
    )
  }

  @Test
  fun playbackNetworkModule_isolatesAllThreeConnectionPoolsAndDispatchers() {
    val cdn = PlaybackNetworkModule.playbackHttpClient
    val critical = PlaybackNetworkModule.criticalResolverHttpClient
    val background = PlaybackNetworkModule.backgroundEnrichmentHttpClient

    assertNotSame(cdn.connectionPool, critical.connectionPool)
    assertNotSame(cdn.connectionPool, background.connectionPool)
    assertNotSame(critical.connectionPool, background.connectionPool)

    assertNotSame(cdn.dispatcher, critical.dispatcher)
    assertNotSame(cdn.dispatcher, background.dispatcher)
    assertNotSame(critical.dispatcher, background.dispatcher)
  }

  @Test
  fun cipherEngine_returnsDefaultStsWithoutNetworkBlocking() {
    val engine = YouTubeCipherEngine(OkHttpClient())
    assertEquals(
      YouTubeCipherEngine.DEFAULT_SIGNATURE_TIMESTAMP,
      engine.getCachedOrDefaultSignatureTimestamp(),
    )
  }
}
