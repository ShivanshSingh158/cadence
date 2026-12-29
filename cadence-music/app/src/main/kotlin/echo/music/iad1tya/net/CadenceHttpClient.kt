package echo.music.iad1tya.net

import com.music.innertube.YouTube
import com.music.innertube.models.IpVersion
import echo.music.iad1tya.BuildConfig
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import timber.log.Timber

/**
 * Shared, tiered OkHttpClient registry so Cadence Music reuses a single [ConnectionPool],
 * dynamic [ProxySelector]/[Dns] policy, and Happy Eyeballs (`fastFallback`) while isolating
 * slow workloads via per-tier [Dispatcher] bulkheads.
 *
 * NOTE: Never use [fastMetadata] or [base] for full media downloads or WebSockets.
 */
object CadenceHttpClient {
  private val sharedPool: ConnectionPool by lazy {
    ConnectionPool(16, 5, TimeUnit.MINUTES)
  }

  internal fun filterByIpVersion(addresses: List<InetAddress>): List<InetAddress> =
    when (YouTube.ipVersion) {
      IpVersion.IPV4 -> addresses.filterIsInstance<Inet4Address>().ifEmpty { addresses }
      IpVersion.IPV6 -> addresses.filterIsInstance<Inet6Address>().ifEmpty { addresses }
      IpVersion.AUTO -> addresses
    }

  private val dynamicDns: Dns =
    object : Dns {
      override fun lookup(hostname: String): List<InetAddress> =
        filterByIpVersion(Dns.SYSTEM.lookup(hostname))
    }

  private val dynamicProxySelector: ProxySelector =
    object : ProxySelector() {
      override fun select(uri: URI?): List<Proxy> =
        listOf(YouTube.proxy ?: Proxy.NO_PROXY)

      override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
    }

  private val debugEventListenerFactory: EventListener.Factory =
    EventListener.Factory { call ->
      if (!BuildConfig.DEBUG) EventListener.NONE else RedactedTimingListener(call.request().url.host)
    }

  private fun bulkheadDispatcher(maxRequests: Int, maxRequestsPerHost: Int): Dispatcher =
    Dispatcher().apply {
      this.maxRequests = maxRequests
      this.maxRequestsPerHost = maxRequestsPerHost
    }

  val base: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectionPool(sharedPool)
      .dispatcher(bulkheadDispatcher(maxRequests = 48, maxRequestsPerHost = 16))
      .fastFallback(true)
      .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
      .dns(dynamicDns)
      .proxySelector(dynamicProxySelector)
      .proxyAuthenticator { _, response ->
        if (response.request.header("Proxy-Authorization") != null) return@proxyAuthenticator null
        YouTube.proxyAuth?.let { auth ->
          response.request.newBuilder().header("Proxy-Authorization", auth).build()
        }
      }
      .eventListenerFactory(debugEventListenerFactory)
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .callTimeout(20, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .build()
  }

  /** Fast client for non-critical metadata (lyrics, canvas, sponsorblock, uptime probes). */
  val fastMetadata: OkHttpClient by lazy {
    base.newBuilder()
      .dispatcher(bulkheadDispatcher(maxRequests = 48, maxRequestsPerHost = 16))
      .connectTimeout(4, TimeUnit.SECONDS)
      .readTimeout(6, TimeUnit.SECONDS)
      .writeTimeout(6, TimeUnit.SECONDS)
      .callTimeout(8, TimeUnit.SECONDS)
      .build()
  }

  /** Tight fail-fast tier for stream resolution and addon lookup on the playback path. */
  val playbackResolve: OkHttpClient by lazy {
    base.newBuilder()
      .dispatcher(bulkheadDispatcher(maxRequests = 32, maxRequestsPerHost = 16))
      .connectTimeout(6, TimeUnit.SECONDS)
      .readTimeout(8, TimeUnit.SECONDS)
      .writeTimeout(8, TimeUnit.SECONDS)
      .callTimeout(10, TimeUnit.SECONDS)
      .build()
  }

  /** Long-lived streaming tier (video/canvas bytes) with no hard callTimeout cap. */
  val playbackStream: OkHttpClient by lazy {
    base.newBuilder()
      .dispatcher(bulkheadDispatcher(maxRequests = 32, maxRequestsPerHost = 16))
      .connectTimeout(8, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .callTimeout(0, TimeUnit.SECONDS)
      .build()
  }

  /** Downloads and large media transfers (no callTimeout so valid large files finish). */
  val downloads: OkHttpClient by lazy {
    base.newBuilder()
      .dispatcher(bulkheadDispatcher(maxRequests = 16, maxRequestsPerHost = 4))
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .callTimeout(0, TimeUnit.SECONDS)
      .build()
  }

  /** AI generation endpoints need longer read windows and an isolated bulkhead dispatcher. */
  val ai: OkHttpClient by lazy {
    base.newBuilder()
      .dispatcher(bulkheadDispatcher(maxRequests = 8, maxRequestsPerHost = 4))
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(60, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .callTimeout(90, TimeUnit.SECONDS)
      .build()
  }

  /** Long-lived WebSocket tier (Discord Gateway, etc.) with keep-alive pings and no read/call cap. */
  val webSocket: OkHttpClient by lazy {
    base.newBuilder()
      .dispatcher(bulkheadDispatcher(maxRequests = 8, maxRequestsPerHost = 4))
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(0, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .callTimeout(0, TimeUnit.SECONDS)
      .pingInterval(30, TimeUnit.SECONDS)
      .build()
  }

  /**
   * Debug-only timing listener that logs ONLY host, status, protocol, timings, cache hit,
   * and failure class name — never full URLs, query parameters, headers, cookies, or tokens.
   */
  private class RedactedTimingListener(private val host: String) : EventListener() {
    private val callStartNs = System.nanoTime()
    private var dnsStartNs = 0L
    private var dnsMs = -1L
    private var connectStartNs = 0L
    private var connectMs = -1L
    private var tlsStartNs = 0L
    private var tlsMs = -1L
    private var reqSentNs = 0L
    private var ttfbMs = -1L
    private var statusCode = -1
    private var protocol = "-"
    private var cacheHit = false

    private fun msSince(startNs: Long): Long =
      if (startNs <= 0L) -1L else TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNs)

    override fun dnsStart(call: Call, domainName: String) {
      dnsStartNs = System.nanoTime()
    }

    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
      dnsMs = msSince(dnsStartNs)
    }

    override fun connectStart(call: Call, inetSocketAddress: java.net.InetSocketAddress, proxy: Proxy) {
      connectStartNs = System.nanoTime()
    }

    override fun secureConnectStart(call: Call) {
      tlsStartNs = System.nanoTime()
    }

    override fun secureConnectEnd(call: Call, handshake: Handshake?) {
      tlsMs = msSince(tlsStartNs)
    }

    override fun connectEnd(
      call: Call,
      inetSocketAddress: java.net.InetSocketAddress,
      proxy: Proxy,
      protocol: Protocol?,
    ) {
      connectMs = msSince(connectStartNs)
      if (protocol != null) this.protocol = protocol.toString()
    }

    override fun requestHeadersEnd(call: Call, request: okhttp3.Request) {
      reqSentNs = System.nanoTime()
    }

    override fun responseHeadersEnd(call: Call, response: Response) {
      ttfbMs = msSince(reqSentNs)
      statusCode = response.code
      protocol = response.protocol.toString()
      cacheHit = response.cacheResponse != null && response.networkResponse == null
    }

    override fun callEnd(call: Call) {
      val totalMs = msSince(callStartNs)
      val msg =
        "host=$host code=$statusCode proto=$protocol dns=${dnsMs}ms conn=${connectMs}ms tls=${tlsMs}ms ttfb=${ttfbMs}ms total=${totalMs}ms cache=$cacheHit"
      if (statusCode >= 400) Timber.tag("Net").w(msg) else Timber.tag("Net").d(msg)
    }

    override fun callFailed(call: Call, ioe: IOException) {
      val totalMs = msSince(callStartNs)
      Timber.tag("Net")
        .w("host=$host fail=${ioe.javaClass.simpleName} proto=$protocol dns=${dnsMs}ms conn=${connectMs}ms tls=${tlsMs}ms ttfb=${ttfbMs}ms total=${totalMs}ms")
    }
  }
}
