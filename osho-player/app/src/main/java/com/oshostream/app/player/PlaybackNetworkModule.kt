package com.oshostream.app.player

import com.oshostream.app.data.remote.ResilientDns
import java.util.concurrent.TimeUnit
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient

/**
 * Single source of truth for isolated OkHttp connection pools across playback priority lanes.
 *
 * Separating CDN range traffic, tap-to-play stream resolution, and background enrichment guarantees
 * that scrolling prewarms, Up Next `/next` calls, Transcripts, About scrapes, or SponsorBlock can
 * never contend with active audio/video startup bytes or critical stream extraction.
 */
object PlaybackNetworkModule {
  const val TAG_PREWARM = "cadence_prewarm"

  /** Dedicated pool exclusively for ExoPlayer media range requests & active/next CDN preconnect. */
  val playbackHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(ResilientDns)
      .dispatcher(
        Dispatcher().apply {
          maxRequests = 24
          maxRequestsPerHost = 12
        }
      )
      .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
      .retryOnConnectionFailure(true)
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .writeTimeout(8, TimeUnit.SECONDS)
      .followRedirects(true)
      .addInterceptor(ExoCacheProvider.youtubeCdnHeaderInterceptor())
      .build()
  }

  /**
   * Dedicated low-latency pool exclusively for active user tap-to-play `/player` and hedged stream
   * extraction. Tight connect/read timeouts prevent dead clients from stalling audio startup.
   */
  val criticalResolverHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(ResilientDns)
      .dispatcher(
        Dispatcher().apply {
          maxRequests = 12
          maxRequestsPerHost = 6
        }
      )
      .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
      .retryOnConnectionFailure(true)
      .connectTimeout(3500, TimeUnit.MILLISECONDS)
      .readTimeout(5000, TimeUnit.MILLISECONDS)
      .writeTimeout(5000, TimeUnit.MILLISECONDS)
      .followRedirects(true)
      .build()
  }

  /**
   * Dedicated pool for user-initiated browse calls: Search, Channel/Series/Playlist open, and active
   * user Transcript/About requests. Isolated from background feeds and playback resolution.
   */
  val interactiveBrowseHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(ResilientDns)
      .dispatcher(
        Dispatcher().apply {
          maxRequests = 12
          maxRequestsPerHost = 4
        }
      )
      .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
      .retryOnConnectionFailure(true)
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  /**
   * Bounded background pool for ChannelSyncWorker, CloudSyncEngine, Up Next `/next`, Chapters/About,
   * Transcripts, Storyboards, SponsorBlock, watchtime pings, and speculative prewarms (tagged with
   * [TAG_PREWARM] so [cancelSpeculativePrewarms] can cancel them immediately).
   */
  val backgroundEnrichmentHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(ResilientDns)
      .dispatcher(
        Dispatcher().apply {
          maxRequests = 8
          maxRequestsPerHost = 2
        }
      )
      .connectionPool(ConnectionPool(6, 5, TimeUnit.MINUTES))
      .retryOnConnectionFailure(true)
      .connectTimeout(5, TimeUnit.SECONDS)
      .readTimeout(10, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  /**
   * Dedicated pool exclusively for offline downloads so large transfers never starve playback,
   * resolver, or interactive browse lanes. Attaches YouTube CDN headers to prevent 403 rejections.
   */
  val downloadHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(ResilientDns)
      .dispatcher(
        Dispatcher().apply {
          maxRequests = 6
          maxRequestsPerHost = 2
        }
      )
      .connectionPool(ConnectionPool(4, 5, TimeUnit.MINUTES))
      .retryOnConnectionFailure(true)
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .followRedirects(true)
      .addInterceptor(ExoCacheProvider.youtubeCdnHeaderInterceptor())
      .build()
  }

  /**
   * Immediately cancels any queued or running speculative prewarm HTTP calls so a fresh tap-to-play
   * gets clean sockets, bandwidth, and CPU headroom.
   */
  fun cancelSpeculativePrewarms() {
    cancelTaggedCalls(backgroundEnrichmentHttpClient, TAG_PREWARM)
    cancelTaggedCalls(interactiveBrowseHttpClient, TAG_PREWARM)
    cancelTaggedCalls(playbackHttpClient, TAG_PREWARM)
  }

  private fun cancelTaggedCalls(client: OkHttpClient, tag: String) {
    runCatching {
      val dispatcher = client.dispatcher
      dispatcher.queuedCalls().forEach { call ->
        if (call.request().tag() == tag) call.cancel()
      }
      dispatcher.runningCalls().forEach { call ->
        if (call.request().tag() == tag) call.cancel()
      }
    }
  }
}
