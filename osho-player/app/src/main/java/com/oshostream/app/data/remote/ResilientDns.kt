package com.oshostream.app.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Dns
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

/**
 * Shared IPv4-first OkHttp [Dns] resolver with Cloudflare (`1.1.1.1`) and Google (`8.8.8.8`)
 * DNS-over-HTTPS fallback when carrier/Wi-Fi DNS fails to resolve or sinkholes hosts.
 */
object ResilientDns : Dns {

    private val dohJson = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, Pair<List<InetAddress>, Long>>()

    override fun lookup(hostname: String): List<InetAddress> {
        val now = System.currentTimeMillis()
        cache[hostname]?.let { (addrs, ts) ->
            if (now - ts < 3 * 60_000L && addrs.isNotEmpty()) return addrs
        }

        val systemResolved = try {
            Dns.SYSTEM.lookup(hostname)
                .filter { !it.isAnyLocalAddress && !it.isLoopbackAddress }
                .sortedBy { if (it is Inet4Address) 0 else 1 }
        } catch (_: UnknownHostException) {
            emptyList()
        }

        if (systemResolved.isNotEmpty()) {
            cache[hostname] = systemResolved to now
            return systemResolved
        }

        cache[hostname]?.let { (addrs, ts) ->
            if (now - ts < 10 * 60_000L && addrs.isNotEmpty()) return addrs
        }

        val dohAddrs = resolveViaDoh(hostname)
        if (dohAddrs.isNotEmpty()) {
            cache[hostname] = dohAddrs to now
            return dohAddrs
        }

        throw UnknownHostException("Unable to resolve host \"$hostname\"")
    }

    private fun resolveViaDoh(hostname: String): List<InetAddress> {
        val encodedHost = URLEncoder.encode(hostname.trim(), "UTF-8")
        val endpoints = listOf(
            "https://1.1.1.1/dns-query?name=$encodedHost&type=A",
            "https://8.8.8.8/resolve?name=$encodedHost&type=A"
        )
        for (ep in endpoints) {
            runCatching {
                val conn = (URL(ep).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2000
                    readTimeout = 2000
                    setRequestProperty("Accept", "application/dns-json")
                }
                conn.inputStream.buffered().use { stream ->
                    val rootObj = dohJson.parseToJsonElement(stream.bufferedReader().readText()).jsonObject
                    val answers = rootObj["Answer"] as? JsonArray ?: return@runCatching
                    val list = mutableListOf<InetAddress>()
                    for (el in answers) {
                        val item = el as? JsonObject ?: continue
                        val typeCode = item["type"]?.jsonPrimitive?.intOrNull
                        if (typeCode == 1) {
                            val ip = item["data"]?.jsonPrimitive?.contentOrNull?.trim()
                            if (!ip.isNullOrBlank()) {
                                val addr = InetAddress.getByName(ip)
                                if (!addr.isAnyLocalAddress && !addr.isLoopbackAddress) {
                                    list.add(addr)
                                }
                            }
                        }
                    }
                    if (list.isNotEmpty()) return list
                }
            }
        }
        return emptyList()
    }
}
