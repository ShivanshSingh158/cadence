package com.music.echo.playback

import android.os.StatFs
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import java.io.File
import java.util.TreeSet

/**
 * Unified LRU [CacheEvictor] for Cadence's single `filesDir/media_store/` cache.
 *
 * Combines:
 * 1. **Pin immunity:** any `key` in [pinnedKeys] (permanent Downloads) is NEVER evicted.
 * 2. **Automix head protection:** opening bytes of unpinned played songs stay protected within a
 *    bounded budget so Automix can analyze them without re-fetching.
 * 3. **Smart auto-cap:** scales default budget by device storage (`2 / 4 / 8 GB`).
 * 4. **1.5 GB free-space guard:** if device free space drops below [MIN_FREE_DISK_BYTES], oldest
 *    unpinned spans are trimmed automatically so the phone never runs out of storage.
 */
@UnstableApi
class PinAwareLruCacheEvictor(
  @Volatile var maxBytes: Long,
  private val storageDir: File? = null,
  private val headBytes: Long = DEFAULT_HEAD_BYTES,
  private val headBudgetBytes: Long = DEFAULT_HEAD_BUDGET_BYTES,
  private val minFreeDiskBytes: Long = MIN_FREE_DISK_BYTES,
) : CacheEvictor {

  private val lock = Any()
  private val leastRecentlyUsed = TreeSet<CacheSpan>(::compare)
  private val protectedHeads = TreeSet<CacheSpan>(::compare)
  private val pinnedSpans = HashSet<CacheSpan>()

  @Volatile var pinnedKeys: Set<String> = emptySet()

  /** Active playing track + N+1 prefetch keys exempt from LRU eviction while playing. */
  @Volatile var protectedActiveKeys: Set<String> = emptySet()

  private var protectedSize = 0L
  private var evictableSize = 0L

  private fun effectiveHeadBudgetBytes(): Long =
    if (maxBytes > 0L) minOf(headBudgetBytes, (maxBytes * 0.25).toLong()) else 0L

  private fun isHead(span: CacheSpan): Boolean = span.position < headBytes

  private fun isPinned(key: String): Boolean = key in pinnedKeys

  private fun isActiveProtected(key: String): Boolean = key in protectedActiveKeys

  override fun requiresCacheSpanTouches() = true

  override fun onCacheInitialized() = Unit

  /** Updates pinned keys dynamically (e.g. instant `< 1 ms` pin or unpin) and moves spans safely. */
  fun updatePinnedKeys(cache: Cache, newPinnedKeys: Set<String>) {
    synchronized(lock) {
      val added = newPinnedKeys - pinnedKeys
      val removed = pinnedKeys - newPinnedKeys
      pinnedKeys = newPinnedKeys

      if (added.isNotEmpty()) {
        val toPinLru = leastRecentlyUsed.filter { it.key in added }
        toPinLru.forEach {
          leastRecentlyUsed.remove(it)
          evictableSize -= it.length
          pinnedSpans.add(it)
        }
        val toPinHeads = protectedHeads.filter { it.key in added }
        toPinHeads.forEach {
          protectedHeads.remove(it)
          protectedSize -= it.length
          evictableSize -= it.length
          pinnedSpans.add(it)
        }
      }

      if (removed.isNotEmpty()) {
        val toUnpin = pinnedSpans.filter { it.key in removed }
        toUnpin.forEach { span ->
          pinnedSpans.remove(span)
          if (isHead(span) && protectedSize + span.length <= effectiveHeadBudgetBytes()) {
            protectedHeads.add(span)
            protectedSize += span.length
          } else {
            leastRecentlyUsed.add(span)
          }
          evictableSize += span.length
        }
      }
    }
    evictCache(cache, 0L)
  }

  override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
    if (length != C.LENGTH_UNSET.toLong() && !isPinned(key)) {
      evictCache(cache, length)
    }
  }

  override fun onSpanAdded(cache: Cache, span: CacheSpan) {
    synchronized(lock) {
      if (isPinned(span.key)) {
        pinnedSpans.add(span)
      } else {
        if (isHead(span) && protectedSize + span.length <= effectiveHeadBudgetBytes()) {
          protectedHeads.add(span)
          protectedSize += span.length
        } else {
          leastRecentlyUsed.add(span)
        }
        evictableSize += span.length
      }
    }
    evictCache(cache, 0L)
  }

  override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
    synchronized(lock) {
      if (pinnedSpans.remove(span)) return
      if (protectedHeads.remove(span)) {
        protectedSize -= span.length
        evictableSize -= span.length
      } else if (leastRecentlyUsed.remove(span)) {
        evictableSize -= span.length
      }
    }
  }

  override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
    onSpanRemoved(cache, oldSpan)
    onSpanAdded(cache, newSpan)
  }

  /** Reclaims unpinned space right away when [maxBytes] drops or free disk shrinks. */
  fun applyNow(cache: Cache) = evictCache(cache, 0L)

  /** Total bytes occupied by unpinned (evictable) played-song cache. */
  fun evictableBytes(): Long = synchronized(lock) { evictableSize.coerceAtLeast(0L) }

  /** Total bytes occupied by pinned permanent downloads. */
  fun pinnedBytes(): Long = synchronized(lock) { pinnedSpans.sumOf { it.length }.coerceAtLeast(0L) }

  private fun evictCache(cache: Cache, requiredSpace: Long) {
    val failedVictims = HashSet<CacheSpan>()
    while (true) {
      val overCap =
        maxBytes > 0L && synchronized(lock) { evictableSize + requiredSpace > maxBytes }
      val lowDisk = isLowOnFreeSpace(requiredSpace)
      if (!overCap && !lowDisk) return

      val victim =
        synchronized(lock) {
          val skipActive = !lowDisk // Hard free-space guard may still reclaim active unpinned tail if critical
          leastRecentlyUsed.firstOrNull {
            it !in failedVictims && (!skipActive || !isActiveProtected(it.key))
          }
            ?: leastRecentlyUsed.firstOrNull { it !in failedVictims && !isActiveProtected(it.key) }
            ?: run {
              val oldestHead =
                protectedHeads.firstOrNull {
                  it !in failedVictims && (!skipActive || !isActiveProtected(it.key))
                } ?: return
              protectedHeads.remove(oldestHead)
              protectedSize -= oldestHead.length
              leastRecentlyUsed.add(oldestHead)
              oldestHead
            }
        }
      val removed = runCatching { cache.removeSpan(victim) }.isSuccess
      val stillPresent =
        synchronized(lock) { victim in leastRecentlyUsed || victim in protectedHeads }
      if (!removed || stillPresent) {
        // Avoid 100% CPU spin if a span is locked by an active writer or fails removal.
        failedVictims.add(victim)
      }
    }
  }

  private fun isLowOnFreeSpace(requiredSpace: Long): Boolean {
    val dir = storageDir ?: return false
    if (minFreeDiskBytes <= 0L) return false
    return runCatching {
      val available = StatFs(dir.path).availableBytes
      available - requiredSpace < minFreeDiskBytes
    }.getOrDefault(false)
  }

  companion object {
    const val DEFAULT_HEAD_BYTES = 4L * 1024 * 1024
    const val DEFAULT_HEAD_BUDGET_BYTES = 96L * 1024 * 1024
    const val MIN_FREE_DISK_BYTES = 1_536L * 1024 * 1024 // 1.5 GB free-space guard

    /**
     * Computes a Spotify-like default cache cap (MB) scaled to total device storage:
     * - `< 64 GB` total → `2048 MB` (2 GB)
     * - `64–128 GB` total → `4096 MB` (4 GB)
     * - `>= 256 GB` total → `8192 MB` (8 GB)
     */
    fun computeSmartDefaultCacheMb(dir: File): Int =
      runCatching {
        val totalGb = StatFs(dir.path).totalBytes / (1024L * 1024L * 1024L)
        when {
          totalGb >= 200L -> 8192
          totalGb >= 60L -> 4096
          else -> 2048
        }
      }.getOrDefault(2048)

    private fun compare(lhs: CacheSpan, rhs: CacheSpan): Int {
      val delta = lhs.lastTouchTimestamp - rhs.lastTouchTimestamp
      return when {
        delta == 0L -> lhs.compareTo(rhs)
        delta < 0L -> -1
        else -> 1
      }
    }
  }
}
