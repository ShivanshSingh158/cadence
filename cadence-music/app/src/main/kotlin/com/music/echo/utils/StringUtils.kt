package echo.music.iad1tya.utils

import java.math.BigInteger
import java.security.MessageDigest

/** Formats a duration in ms to `H:MM:SS` (e.g. `25:03:33`, never `1:01:03:33`) or `M:SS`. */
fun makeTimeString(duration: Long?): String {
  if (duration == null || duration < 0) return ""
  var sec = duration / 1000
  val hour = sec / 3600
  sec %= 3600
  val minute = sec / 60
  sec %= 60
  return when {
    hour > 0 -> "%d:%02d:%02d".format(hour, minute, sec)
    else -> "%d:%02d".format(minute, sec)
  }
}

/**
 * Normalizes any raw `D:HH:MM:SS` / `H:MM:SS` / `MM:SS` string or millisecond duration
 * into clean `H:MM:SS` (when [compact] = false) or `25h 3m` (when [compact] = true).
 */
fun formatEpisodeDuration(durationMs: Long?, compact: Boolean = false): String {
  if (durationMs == null || durationMs <= 0L) return ""
  return if (compact) formatCompactDuration(durationMs) else makeTimeString(durationMs)
}

fun formatEpisodeDuration(rawText: String?, compact: Boolean = false): String {
  if (rawText.isNullOrBlank()) return ""
  val parts = rawText.trim().split(":").map { it.trim().toLongOrNull() ?: return rawText.trim() }
  val totalSec =
    when (parts.size) {
      2 -> parts[0] * 60L + parts[1]
      3 -> parts[0] * 3600L + parts[1] * 60L + parts[2]
      4 -> parts[0] * 86_400L + parts[1] * 3600L + parts[2] * 60L + parts[3]
      else -> return rawText.trim()
    }
  return formatEpisodeDuration(totalSec * 1000L, compact = compact)
}

fun formatCompactDuration(durationMs: Long?): String {
  if (durationMs == null || durationMs <= 0L) return ""
  val totalMinutes = (durationMs / 60_000L).coerceAtLeast(1L)
  val hours = totalMinutes / 60L
  val minutes = totalMinutes % 60L
  return when {
    hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
    hours > 0L -> "${hours}h"
    else -> "${minutes}m"
  }
}

fun md5(str: String): String {
  val md = MessageDigest.getInstance("MD5")
  return BigInteger(1, md.digest(str.toByteArray())).toString(16).padStart(32, '0')
}

fun joinByBullet(vararg str: String?) =
  str.filterNot { it.isNullOrEmpty() }.joinToString(separator = " • ")
