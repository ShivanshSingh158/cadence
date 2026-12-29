package echo.music.iad1tya.musicflow

import echo.music.iad1tya.lyrics.LyricsUtils
import java.util.Locale

data class BestPartWindow(
  val startMs: Long,
  val endMs: Long,
  val source: Source,
) {
  enum class Source {
    HEAT_MAP,
    LYRICS_CHORUS,
    FALLBACK_RATIO,
  }

  val range: LongRange
    get() = startMs..endMs
}

/**
 * Resolves the "Best Part" hook preview window for a song or music video in Explore For You mode.
 *
 * Strategy chain (zero extra network calls):
 * 1. Optional heat-map / "Most replayed" peak timestamp (nullable hook; InnerTube PlayerResponse
 *    currently exposes no heat-map field).
 * 2. Repeated synced LRC chorus detection reusing [LyricsUtils.parseLyrics] line timestamps.
 * 3. Fallback to ~32% of the track duration (clamped to 35s..90s), looping a 28s hook.
 */
object BestPartResolver {
  private const val MIN_SONG_DURATION_MS = 25_000L
  private const val DEFAULT_RATIO = 0.32f
  private const val MIN_START_MS = 35_000L
  private const val MAX_START_MS = 90_000L
  private const val PREVIEW_DURATION_MS = 28_000L
  private const val MIN_TAIL_MS = 15_000L
  private const val MIN_CHORUS_START_MS = 15_000L
  private const val MIN_CHORUS_TAIL_MS = 20_000L
  private const val MIN_SYNCED_LINES = 6
  private const val MIN_LINE_CHARS = 10
  private val SYNCED_TAG_REGEX = Regex("""\[\d{1,2}:\d{2}([.:]\d{1,3})?]""")
  private val NON_ALNUM_REGEX = Regex("""[^\p{L}\p{N}\s]""")
  private val WHITESPACE_REGEX = Regex("""\s+""")

  fun resolveWindow(
    durationMs: Long,
    smartHookStartMs: Long? = null,
  ): LongRange? =
    resolveBestPart(
      durationMs = durationMs,
      lyricsText = null,
      heatMapPeakMs = smartHookStartMs,
    )?.range

  fun resolveBestPart(
    durationMs: Long,
    lyricsText: String? = null,
    heatMapPeakMs: Long? = null,
  ): BestPartWindow? {
    if (durationMs <= MIN_SONG_DURATION_MS) return null
    val maxStart = (durationMs - MIN_TAIL_MS).coerceAtLeast(0L)

    if (heatMapPeakMs != null && heatMapPeakMs in 0L..maxStart) {
      val endMs = (heatMapPeakMs + PREVIEW_DURATION_MS).coerceAtMost(durationMs)
      if (endMs > heatMapPeakMs + 5_000L) {
        return BestPartWindow(heatMapPeakMs, endMs, BestPartWindow.Source.HEAT_MAP)
      }
    }

    val chorusStart = detectChorusStartMs(lyricsText, durationMs)
    if (chorusStart != null && chorusStart in 0L..maxStart) {
      val endMs = (chorusStart + PREVIEW_DURATION_MS).coerceAtMost(durationMs)
      if (endMs > chorusStart + 5_000L) {
        return BestPartWindow(chorusStart, endMs, BestPartWindow.Source.LYRICS_CHORUS)
      }
    }

    val fallbackStart =
      (durationMs * DEFAULT_RATIO).toLong().coerceIn(
        minimumValue = MIN_START_MS.coerceAtMost(maxStart),
        maximumValue = MAX_START_MS.coerceAtMost(maxStart),
      )
    val fallbackEnd = (fallbackStart + PREVIEW_DURATION_MS).coerceAtMost(durationMs)
    return if (fallbackEnd > fallbackStart + 5_000L) {
      BestPartWindow(fallbackStart, fallbackEnd, BestPartWindow.Source.FALLBACK_RATIO)
    } else {
      null
    }
  }

  /**
   * Detects the most likely chorus entry timestamp from already-cached synced LRC lyrics by
   * scoring repeated normalized lines and 2-line bigrams inside `[15s .. duration - 20s]`.
   */
  fun detectChorusStartMs(
    lyricsText: String?,
    durationMs: Long,
  ): Long? {
    val raw = lyricsText?.trim().orEmpty()
    if (raw.isBlank() || durationMs <= MIN_CHORUS_START_MS + MIN_CHORUS_TAIL_MS) return null
    if (!SYNCED_TAG_REGEX.containsMatchIn(raw)) return null

    val entries =
      runCatching { LyricsUtils.parseLyrics(raw) }
        .getOrDefault(emptyList())
        .filter { it.time >= 0L && it.text.isNotBlank() }
    if (entries.size < MIN_SYNCED_LINES) return null

    val normalized = entries.map { normalizeLyricLine(it.text) }
    val lineCounts = HashMap<String, Int>()
    val bigramCounts = HashMap<String, Int>()

    for (i in normalized.indices) {
      val line = normalized[i]
      if (line.length >= MIN_LINE_CHARS) {
        lineCounts[line] = (lineCounts[line] ?: 0) + 1
      }
      if (i + 1 < normalized.size) {
        val next = normalized[i + 1]
        if (line.length >= 6 && next.length >= 6) {
          val bigram = "$line|$next"
          bigramCounts[bigram] = (bigramCounts[bigram] ?: 0) + 1
        }
      }
    }

    val maxAllowedStart = (durationMs - MIN_CHORUS_TAIL_MS).coerceAtLeast(MIN_CHORUS_START_MS)
    val preferredStart = (durationMs * 0.20f).toLong()
    val preferredEnd = (durationMs * 0.65f).toLong()

    var bestScore = 0
    var bestTimeMs: Long? = null

    for (i in entries.indices) {
      val timeMs = entries[i].time
      if (timeMs !in MIN_CHORUS_START_MS..maxAllowedStart) continue
      val line = normalized[i]
      val lCount = if (line.length >= MIN_LINE_CHARS) lineCounts[line] ?: 0 else 0
      val bCount =
        if (i + 1 < normalized.size) {
          val next = normalized[i + 1]
          if (line.length >= 6 && next.length >= 6) bigramCounts["$line|$next"] ?: 0 else 0
        } else 0
      if (lCount < 2 && bCount < 2) continue

      var score = (if (lCount >= 2) lCount * 2 else 0) + (if (bCount >= 2) bCount * 3 else 0)
      if (timeMs in preferredStart..preferredEnd) score += 2

      // Prefer strictly higher score; on ties keep the earliest chorus entry.
      if (score > bestScore) {
        bestScore = score
        bestTimeMs = timeMs
      }
    }

    return bestTimeMs
  }

  private fun normalizeLyricLine(text: String): String =
    text
      .lowercase(Locale.ROOT)
      .replace(NON_ALNUM_REGEX, " ")
      .replace(WHITESPACE_REGEX, " ")
      .trim()
}
