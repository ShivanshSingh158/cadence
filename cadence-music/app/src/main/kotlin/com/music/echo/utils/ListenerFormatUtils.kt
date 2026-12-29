package echo.music.iad1tya.utils

/**
 * Shared formatter so monthly listener, subscriber, and count strings read cleanly and
 * consistently across the entire app:
 * - Compact tokens (e.g. "70.3m" -> "70.3M", "1.2k" -> "1.2K")
 * - Full integers use Indian 3,2,2 digit grouping (e.g. "1585158" -> "15,85,158")
 */
object ListenerFormatUtils {
  private val suffixRegex = Regex("""(?i)\b(monthly(\s+listeners?)?|listeners?)\b""")
  private val compactNumberRegex = Regex("""^([\d.,]+)\s*([kmb])$""", RegexOption.IGNORE_CASE)
  private val plainOrGroupedIntegerRegex = Regex("""^\d[\d,]*$""")

  /** Formats a positive/non-negative integer using Indian numbering (15,85,158). */
  fun formatIndianNumber(value: Long): String {
    val isNeg = value < 0
    val digits = (if (isNeg) -value else value).toString()
    if (digits.length <= 3) return if (isNeg) "-$digits" else digits
    val lastThree = digits.takeLast(3)
    val rest = digits.dropLast(3)
    val groupedRest =
      rest
        .reversed()
        .chunked(2)
        .joinToString(",")
        .reversed()
    val out = "$groupedRest,$lastThree"
    return if (isNeg) "-$out" else out
  }

  /** Returns just the normalized numeric count (e.g. "10.1M", "850K", "15,85,158"). */
  fun normalizeCount(raw: String?): String? {
    val cleaned =
      raw
        ?.replace(suffixRegex, "")
        ?.replace(Regex("""\s+"""), " ")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: return null

    val match = compactNumberRegex.matchEntire(cleaned)
    if (match != null) {
      return "${match.groupValues[1]}${match.groupValues[2].uppercase()}"
    }

    if (plainOrGroupedIntegerRegex.matches(cleaned)) {
      val numeric = cleaned.replace(",", "").toLongOrNull()
      if (numeric != null) return formatIndianNumber(numeric)
    }

    return cleaned
  }

  /** Returns full formatted string (e.g. "15,85,158 monthly listeners"). */
  fun formatMonthlyListeners(
    raw: String?,
    label: String = "monthly listeners",
  ): String? {
    val count = normalizeCount(raw) ?: return null
    val normalizedLabel =
      if (label.equals("monthly", ignoreCase = true) || label.isBlank()) "monthly listeners"
      else label.trim()
    return "$count $normalizedLabel"
  }

  /** Normalizes subscriber counts (e.g. "2.4m" -> "2.4M subscribers", "341000" -> "3,41,000 subscribers"). */
  fun formatSubscribers(
    raw: String?,
    label: String = "subscribers",
  ): String? {
    val cleaned =
      raw
        ?.replace(Regex("""(?i)\bsubscribers?\b"""), "")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: return null
    val count = normalizeCount(cleaned) ?: return null
    return "$count $label"
  }
}
