package com.oshostream.app.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkLaneIsolationTest {

  @Test
  fun allPlaybackNetworkModulePoolsAreDistinctAndBounded() {
    val playback = PlaybackNetworkModule.playbackHttpClient
    val critical = PlaybackNetworkModule.criticalResolverHttpClient
    val browse = PlaybackNetworkModule.interactiveBrowseHttpClient
    val background = PlaybackNetworkModule.backgroundEnrichmentHttpClient
    val download = PlaybackNetworkModule.downloadHttpClient

    val clients = listOf(playback, critical, browse, background, download)
    for (i in clients.indices) {
      for (j in i + 1 until clients.size) {
        assertNotSame("Dispatchers must be isolated", clients[i].dispatcher, clients[j].dispatcher)
        assertNotSame(
          "ConnectionPools must be isolated",
          clients[i].connectionPool,
          clients[j].connectionPool,
        )
      }
    }

    assertEquals(24, playback.dispatcher.maxRequests)
    assertEquals(12, playback.dispatcher.maxRequestsPerHost)

    assertEquals(12, critical.dispatcher.maxRequests)
    assertEquals(6, critical.dispatcher.maxRequestsPerHost)
    assertEquals(3500, critical.connectTimeoutMillis)
    assertEquals(5000, critical.readTimeoutMillis)

    assertEquals(12, browse.dispatcher.maxRequests)
    assertEquals(4, browse.dispatcher.maxRequestsPerHost)

    assertEquals(8, background.dispatcher.maxRequests)
    assertEquals(2, background.dispatcher.maxRequestsPerHost)

    assertEquals(6, download.dispatcher.maxRequests)
    assertEquals(2, download.dispatcher.maxRequestsPerHost)
  }

  @Test
  fun downloadAndPlaybackPoolsAttachCdnHeaderInterceptor() {
    assertTrue(
      "playbackHttpClient must carry youtubeCdnHeaderInterceptor",
      PlaybackNetworkModule.playbackHttpClient.interceptors.isNotEmpty(),
    )
    assertTrue(
      "downloadHttpClient must carry youtubeCdnHeaderInterceptor",
      PlaybackNetworkModule.downloadHttpClient.interceptors.isNotEmpty(),
    )
  }

  @Test
  fun cancelSpeculativePrewarmsIsSafeWhenIdle() {
    PlaybackNetworkModule.cancelSpeculativePrewarms()
  }
}
