package com.oshostream.app.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

/**
 * Lightweight 50 MB atomic LRU disk cache (matching Echo Music's FileKache pattern without reflection).
 * Entries carry write timestamps so callers can implement TTL + stale-while-revalidate seamlessly.
 */
class LruDiskCache(
    context: Context,
    folderName: String = "osho_disk_lru",
    private val maxSizeBytes: Long = 50L * 1024L * 1024L
) {
    @Serializable
    data class Envelope(
        val savedAtMs: Long,
        val payloadJson: String
    )

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dir = File(context.cacheDir, folderName).apply { mkdirs() }
    private val writeMutex = Mutex()

    private fun keyToFile(key: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(40)
        return File(dir, "$digest.json")
    }

    suspend inline fun <reified T> getIfFresh(key: String, maxAgeMs: Long): T? =
        getWithTimestamp<T>(key)?.let { (value, savedAt) ->
            if (System.currentTimeMillis() - savedAt <= maxAgeMs) value else null
        }

    suspend inline fun <reified T> getStale(key: String): T? =
        getWithTimestamp<T>(key)?.first

    suspend inline fun <reified T> getWithTimestamp(key: String): Pair<T, Long>? =
        readEnvelope(key)?.let { env ->
            runCatching {
                json.decodeFromString<T>(env.payloadJson) to env.savedAtMs
            }.getOrNull()
        }

    suspend inline fun <reified T> put(key: String, value: T) {
        val encoded = runCatching { json.encodeToString(value) }.getOrNull() ?: return
        writeEnvelope(key, encoded)
    }

    suspend fun readEnvelope(key: String): Envelope? = withContext(Dispatchers.IO) {
        val file = keyToFile(key)
        if (!file.exists()) return@withContext null
        runCatching {
            file.setLastModified(System.currentTimeMillis())
            json.decodeFromString<Envelope>(file.readText())
        }.getOrNull()
    }

    suspend fun writeEnvelope(key: String, payloadJson: String) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val target = keyToFile(key)
                val tmp = File(dir, "${target.name}.tmp")
                val envJson = json.encodeToString(Envelope(System.currentTimeMillis(), payloadJson))
                tmp.writeText(envJson)
                if (target.exists()) target.delete()
                tmp.renameTo(target)
                trimToMaxSizeLocked()
            }
        }
    }

    suspend fun remove(key: String) = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            keyToFile(key).delete()
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            dir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun trimToMaxSizeLocked() {
        val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
        var total = files.sumOf { it.length() }
        if (total <= maxSizeBytes) return
        val sorted = files.sortedBy { it.lastModified() }
        for (f in sorted) {
            if (total <= (maxSizeBytes * 8L) / 10L) break
            val len = f.length()
            if (f.delete()) {
                total -= len
            }
        }
    }
}
