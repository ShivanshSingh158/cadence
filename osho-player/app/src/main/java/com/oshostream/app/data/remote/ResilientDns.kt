package com.oshostream.app.data.remote

import java.net.Inet4Address
import java.net.InetAddress
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Shared IPv4-first OkHttp [Dns] resolver with pooled HTTP/2 DoH fallback (Cloudflare `1.1.1.1` and
 * Google `8.8.8.8`) honoring upstream record TTLs when carrier/Wi-Fi DNS fails or sinkholes.
 */
object ResilientDns : Dns {

  private data class DnsCacheEntry(val addrs: List<InetAddress>, val expiresAtMs: Long)

  private const val DEFAULT_SYSTEM_TTL_MS = 3L * 60_000L
  private const val STALE_FALLBACK_MAX_MS = 10L * 60_000L
  private const val MIN_DOH_TTL_MS = 60_000L
  private const val MAX_DOH_TTL_MS = 1800_000L

  private const val MAX_CACHE_ENTRIES = 256
  private const val LOOKUP_STRIPE_COUNT = 32
  private val dohJson = Json { ignoreUnknownKeys = true }
  private val cacheLock = Any()
  private val cache =
    object : LinkedHashMap<String, DnsCacheEntry>(64, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DnsCacheEntry>?): Boolean =
        size > MAX_CACHE_ENTRIES
    }
  private val lookupLocks = Array(LOOKUP_STRIPE_COUNT) { Any() }

  private fun lockForHost(hostname: String): Any =
    lookupLocks[(hostname.hashCode() and Int.MAX_VALUE) and (LOOKUP_STRIPE_COUNT - 1)]

  // Pooled client using direct bootstrap DNS to avoid recursive DoH lookups.
  private val dohHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .dns(Dns.SYSTEM)
      .connectionPool(ConnectionPool(4, 3, TimeUnit.MINUTES))
      .connectTimeout(2, TimeUnit.SECONDS)
      .readTimeout(2, TimeUnit.SECONDS)
      .build()
  }

  override fun lookup(hostname: String): List<InetAddress> {
    val now = System.currentTimeMillis()
    getCached(hostname)?.let { entry ->
      if (now < entry.expiresAtMs && entry.addrs.isNotEmpty()) return entry.addrs
    }

    synchronized(lockForHost(hostname)) {
      val recheckNow = System.currentTimeMillis()
      getCached(hostname)?.let { entry ->
        if (recheckNow < entry.expiresAtMs && entry.addrs.isNotEmpty()) return entry.addrs
      }

      val systemResolved =
        try {
          Dns.SYSTEM.lookup(hostname)
            .filter { !it.isAnyLocalAddress && !it.isLoopbackAddress }
            .sortedBy { if (it is Inet4Address) 0 else 1 }
        } catch (_: UnknownHostException) {
          emptyList()
        }

      if (systemResolved.isNotEmpty()) {
        putCached(hostname, systemResolved, recheckNow + DEFAULT_SYSTEM_TTL_MS)
        return systemResolved
      }

      getCached(hostname)?.let { entry ->
        if (recheckNow < entry.expiresAtMs + STALE_FALLBACK_MAX_MS && entry.addrs.isNotEmpty()) {
          return entry.addrs
        }
      }

      val dohResult = resolveViaDoh(hostname)
      if (dohResult != null && dohResult.first.isNotEmpty()) {
        putCached(hostname, dohResult.first, recheckNow + dohResult.second)
        return dohResult.first
      }

      throw UnknownHostException("Unable to resolve host \"$hostname\"")
    }
  }

  private fun getCached(hostname: String): DnsCacheEntry? =
    synchronized(cacheLock) { cache[hostname] }

  private fun putCached(hostname: String, addrs: List<InetAddress>, expiresAtMs: Long) {
    synchronized(cacheLock) { cache[hostname] = DnsCacheEntry(addrs, expiresAtMs) }
  }

  private fun resolveViaDoh(hostname: String): Pair<List<InetAddress>, Long>? {
    val encodedHost = URLEncoder.encode(hostname.trim(), "UTF-8")
    val endpoints =
      listOf(
        "https://1.1.1.1/dns-query?name=$encodedHost&type=A",
        "https://8.8.8.8/resolve?name=$encodedHost&type=A",
      )
    for (ep in endpoints) {
      val hit =
        runCatching {
            val req = Request.Builder().url(ep).header("Accept", "application/dns-json").build()
            dohHttpClient.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) return@use null
              val body = resp.body?.string().orEmpty()
              if (body.isBlank()) return@use null
              val rootObj = dohJson.parseToJsonElement(body).jsonObject
              val answers = rootObj["Answer"] as? JsonArray ?: return@use null
              val list = mutableListOf<InetAddress>()
              var minTtlSec = 300L
              for (el in answers) {
                val item = el as? JsonObject ?: continue
                val typeCode = item["type"]?.jsonPrimitive?.intOrNull
                if (typeCode == 1) {
                  val ip = item["data"]?.jsonPrimitive?.contentOrNull?.trim()
                  val ttlSec = item["TTL"]?.jsonPrimitive?.longOrNull
                  if (ttlSec != null && ttlSec > 0L && ttlSec < minTtlSec) {
                    minTtlSec = ttlSec
                  }
                  if (!ip.isNullOrBlank()) {
                    val addr = InetAddress.getByName(ip)
                    if (!addr.isAnyLocalAddress && !addr.isLoopbackAddress) {
                      list.add(addr)
                    }
                  }
                }
              }
              if (list.isNotEmpty()) {
                val ttlMs = (minTtlSec * 1000L).coerceIn(MIN_DOH_TTL_MS, MAX_DOH_TTL_MS)
                list to ttlMs
              } else null
            }
          }
          .getOrNull()
      if (hit != null) return hit
    }
    return null
  }
}
