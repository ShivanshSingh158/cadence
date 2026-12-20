package com.oshostream.app.data.local

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Lightweight atomic LRU disk cache with striped per-key locking, single-pass raw JSON framing
 * (timestamp header line + raw payload JSON, no double JSON escaping), fast hex hashing,
 * zero mtime syscalls on read, and lazy periodic size trimming.
 */
class LruDiskCache(
  private val dir: File,
  private val maxSizeBytes: Long = 50L * 1024L * 1024L,
) {
  constructor(
    context: Context,
    folderName: String = "osho_disk_lru",
    maxSizeBytes: Long = 50L * 1024L * 1024L,
  ) : this(File(context.cacheDir, folderName), maxSizeBytes)

  @Serializable data class Envelope(val savedAtMs: Long, val payloadJson: String)

  val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val stripeLocks = Array(STRIPE_COUNT) { Mutex() }
  private val trimMutex = Mutex()
  private val writeCounter = AtomicInteger(0)
  private val approxBytes = AtomicLong(-1L)

  init {
    dir.mkdirs()
  }

  private fun lockForKey(key: String): Mutex =
    stripeLocks[(key.hashCode() and Int.MAX_VALUE) and (STRIPE_COUNT - 1)]

  private fun keyToFile(key: String): File {
    val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
    val chars = CharArray(40)
    for (i in 0 until 20) {
      val b = digest[i].toInt() and 0xFF
      chars[i * 2] = HEX_LUT[b ushr 4]
      chars[i * 2 + 1] = HEX_LUT[b and 0x0F]
    }
    return File(dir, "${String(chars)}.json")
  }

  suspend inline fun <reified T> getIfFresh(key: String, maxAgeMs: Long): T? =
    getWithTimestamp<T>(key)?.let { (value, savedAt) ->
      if (System.currentTimeMillis() - savedAt <= maxAgeMs) value else null
    }

  suspend inline fun <reified T> getStale(key: String): T? = getWithTimestamp<T>(key)?.first

  suspend inline fun <reified T> getWithTimestamp(key: String): Pair<T, Long>? =
    readEnvelope(key)?.let { env ->
      runCatching { json.decodeFromString<T>(env.payloadJson) to env.savedAtMs }.getOrNull()
    }

  suspend inline fun <reified T> put(key: String, value: T) {
    val encoded = runCatching { json.encodeToString(value) }.getOrNull() ?: return
    writeEnvelope(key, encoded)
  }

  suspend fun readEnvelope(key: String): Envelope? =
    withContext(Dispatchers.IO) {
      lockForKey(key).withLock {
        val file = keyToFile(key)
        if (!file.exists()) return@withLock null
        runCatching {
            val raw = file.readText()
            parseRawOrLegacyEnvelope(raw)
          }
          .getOrNull()
      }
    }

  suspend fun writeEnvelope(key: String, payloadJson: String) =
    withContext(Dispatchers.IO) {
      val savedAtMs = System.currentTimeMillis()
      val content = "$savedAtMs\n$payloadJson"
      val contentLen = content.toByteArray(Charsets.UTF_8).size.toLong()
      lockForKey(key).withLock {
        runCatching {
          if (!dir.exists()) dir.mkdirs()
          val target = keyToFile(key)
          val prevLen = if (target.exists()) target.length() else 0L
          val tmp = File(dir, "${target.name}.tmp")
          tmp.writeText(content)
          if (!tmp.renameTo(target)) {
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
              tmp.copyTo(target, overwrite = true)
              tmp.delete()
            }
          }
          if (approxBytes.get() >= 0L) {
            approxBytes.addAndGet(contentLen - prevLen)
          }
        }
      }
      val count = writeCounter.incrementAndGet()
      val curApprox = approxBytes.get()
      val overBudget = curApprox > (maxSizeBytes * 11L) / 10L
      if (overBudget || count % TRIM_WRITE_INTERVAL == 0) {
        trimToMaxSizeIfNeeded()
      }
    }

  suspend fun remove(key: String) =
    withContext(Dispatchers.IO) {
      lockForKey(key).withLock {
        val f = keyToFile(key)
        val len = if (f.exists()) f.length() else 0L
        if (f.delete() && approxBytes.get() >= 0L) {
          approxBytes.addAndGet(-len)
        }
      }
    }

  suspend fun clear() =
    withContext(Dispatchers.IO) {
      trimMutex.withLock {
        dir.listFiles()?.forEach { it.delete() }
        approxBytes.set(0L)
      }
    }

  private fun parseRawOrLegacyEnvelope(raw: String): Envelope? {
    if (raw.isEmpty()) return null
    val nlIdx = raw.indexOf('\n')
    if (nlIdx > 0 && nlIdx <= 20) {
      val ts = raw.substring(0, nlIdx).toLongOrNull()
      if (ts != null) {
        return Envelope(ts, raw.substring(nlIdx + 1))
      }
    }
    return runCatching { json.decodeFromString<Envelope>(raw) }.getOrNull()
  }

  private suspend fun trimToMaxSizeIfNeeded() {
    if (!trimMutex.tryLock()) return
    try {
      val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
      var total = files.sumOf { it.length() }
      approxBytes.set(total)
      if (total <= maxSizeBytes) return
      val targetBytes = (maxSizeBytes * 8L) / 10L
      val sorted = files.sortedBy { it.lastModified() }
      for (f in sorted) {
        if (total <= targetBytes) break
        val len = f.length()
        if (f.delete()) {
          total -= len
        }
      }
      approxBytes.set(total.coerceAtLeast(0L))
    } finally {
      trimMutex.unlock()
    }
  }

  companion object {
    private const val STRIPE_COUNT = 16
    private const val TRIM_WRITE_INTERVAL = 32
    private val HEX_LUT = "0123456789abcdef".toCharArray()
  }
}
