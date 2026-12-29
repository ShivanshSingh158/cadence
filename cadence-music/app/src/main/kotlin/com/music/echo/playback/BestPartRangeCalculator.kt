package echo.music.iad1tya.playback

/**
 * Pure JVM-testable byte-range planner for Best-Part speculative prefetching.
 *
 * Ensures ExoPlayer can decode and seek straight to `[windowStartMs - 1s, windowEndMs + 2s]`
 * without downloading the full song:
 * 1. Always includes container header / init segment bytes (`initRange` or 128 KB head).
 * 2. Always includes container index / Cues bytes (`indexRange` or trailing 256 KB for WebM).
 * 3. Includes padded Best-Part audio window bytes estimated from `contentLength` or `bitrateBps`.
 * 4. Coalesces overlapping/adjacent spans and enforces a strict 1.5 MB per-song prefetch cap.
 * 5. Skips HLS/manifest streams cleanly so ExoPlayer manages segments natively.
 */
object BestPartRangeCalculator {
  const val MAX_PREFETCH_BYTES_PER_SONG = 1_572_864L // 1.5 MB
  const val DEFAULT_HEAD_BYTES = 128L * 1024L
  const val WEBM_TAIL_CUES_BYTES = 256L * 1024L
  const val FALLBACK_HEAD_BYTES = 512L * 1024L
  const val WINDOW_PRE_PAD_MS = 1_000L
  const val WINDOW_POST_PAD_MS = 2_000L
  const val COALESCE_GAP_BYTES = 16L * 1024L

  data class ByteRange(
    val start: Long,
    val length: Long,
  ) {
    val endExclusive: Long
      get() = start + length
  }

  fun planRanges(
    url: String,
    mimeType: String,
    contentLength: Long?,
    durationMs: Long,
    bitrateBps: Int,
    initRangeEnd: Long? = null,
    indexRangeStart: Long? = null,
    indexRangeEnd: Long? = null,
    windowStartMs: Long? = null,
    windowEndMs: Long? = null,
    maxTotalBytes: Long = MAX_PREFETCH_BYTES_PER_SONG,
  ): List<ByteRange> {
    val lowerUrl = url.lowercase()
    val lowerMime = mimeType.lowercase()
    if (
      lowerUrl.contains(".m3u8") ||
      lowerMime.contains("mpegurl") ||
      lowerMime.contains("hls")
    ) {
      return emptyList()
    }

    val totalCap = maxTotalBytes.coerceAtLeast(0L)
    if (totalCap == 0L) return emptyList()

    val totalLength = contentLength?.takeIf { it > 0L }
    if (totalLength == null && bitrateBps <= 0) {
      return listOf(ByteRange(0L, minOf(FALLBACK_HEAD_BYTES, totalCap)))
    }

    val chosen = mutableListOf<ByteRange>()
    var usedBudget = 0L

    fun clampRange(start: Long, length: Long): ByteRange? {
      if (length <= 0L) return null
      val safeStart = start.coerceAtLeast(0L)
      if (totalLength != null && safeStart >= totalLength) return null
      val safeLen =
        if (totalLength != null) minOf(length, totalLength - safeStart) else length
      return if (safeLen > 0L) ByteRange(safeStart, safeLen) else null
    }

    fun addWithBudget(candidate: ByteRange?) {
      candidate ?: return
      val remaining = totalCap - usedBudget
      if (remaining <= 0L) return
      val trimmedLen = minOf(candidate.length, remaining)
      if (trimmedLen <= 0L) return
      chosen.add(ByteRange(candidate.start, trimmedLen))
      usedBudget += trimmedLen
    }

    // 1. Container init / header bytes (EBML/Tracks/ftyp/moov).
    val headLength =
      initRangeEnd?.takeIf { it >= 0L }?.let { it + 1L }
        ?.coerceAtMost(FALLBACK_HEAD_BYTES)
        ?: DEFAULT_HEAD_BYTES
    addWithBudget(clampRange(0L, headLength))

    // 2. Container index / Cues bytes (DASH sidx or WebM trailing Cues).
    val explicitIndex =
      if (indexRangeStart != null && indexRangeEnd != null && indexRangeEnd >= indexRangeStart) {
        clampRange(indexRangeStart, (indexRangeEnd - indexRangeStart + 1L).coerceAtMost(WEBM_TAIL_CUES_BYTES))
      } else null
    if (explicitIndex != null) {
      addWithBudget(explicitIndex)
    } else if (lowerMime.contains("webm") && totalLength != null && totalLength > 512L * 1024L) {
      addWithBudget(clampRange(totalLength - WEBM_TAIL_CUES_BYTES, WEBM_TAIL_CUES_BYTES))
    }

    // 3. Target Best-Part hook window [startMs - 1s, endMs + 2s].
    if (windowStartMs != null && windowEndMs != null && windowEndMs > windowStartMs) {
      val paddedStartMs = (windowStartMs - WINDOW_PRE_PAD_MS).coerceAtLeast(0L)
      val paddedEndMs =
        if (durationMs > 0L) (windowEndMs + WINDOW_POST_PAD_MS).coerceAtMost(durationMs)
        else windowEndMs + WINDOW_POST_PAD_MS

      val estStart: Long
      val estEnd: Long
      if (totalLength != null && durationMs > 0L) {
        estStart = ((totalLength.toDouble() * paddedStartMs) / durationMs).toLong()
        estEnd = ((totalLength.toDouble() * paddedEndMs) / durationMs).toLong()
      } else {
        val bytesPerSec = (bitrateBps.coerceAtLeast(32_000) / 8.0)
        estStart = ((bytesPerSec * paddedStartMs) / 1000.0).toLong()
        estEnd = ((bytesPerSec * paddedEndMs) / 1000.0).toLong()
      }
      val windowLen = (estEnd - estStart).coerceAtLeast(128L * 1024L)
      addWithBudget(clampRange(estStart, windowLen))
    } else if (usedBudget < minOf(FALLBACK_HEAD_BYTES, totalCap)) {
      // Short song / no Best-Part window: warm head only.
      addWithBudget(clampRange(0L, FALLBACK_HEAD_BYTES))
    }

    return coalesceRanges(chosen)
  }

  private fun coalesceRanges(ranges: List<ByteRange>): List<ByteRange> {
    if (ranges.size <= 1) return ranges
    val sorted = ranges.sortedBy { it.start }
    val merged = ArrayList<ByteRange>(sorted.size)
    var cur = sorted[0]
    for (i in 1 until sorted.size) {
      val next = sorted[i]
      if (next.start <= cur.endExclusive + COALESCE_GAP_BYTES) {
        val newEnd = maxOf(cur.endExclusive, next.endExclusive)
        cur = ByteRange(cur.start, newEnd - cur.start)
      } else {
        merged.add(cur)
        cur = next
      }
    }
    merged.add(cur)
    return merged
  }
}
