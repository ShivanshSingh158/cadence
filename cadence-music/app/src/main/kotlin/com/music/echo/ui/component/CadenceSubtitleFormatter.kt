package echo.music.iad1tya.ui.component

import echo.music.iad1tya.podcast.VerifiedChannelResolver
import echo.music.iad1tya.utils.formatCompactDuration
import echo.music.iad1tya.utils.makeTimeString

/**
 * Single canonical subtitle sanitizer & formatter across Home, Search, Podcasts, Library, and Queue.
 *
 * Grammar: `Type • Primary Creator • Secondary Meta`
 * - Strips trailing `" - Topic"` and redundant pipe/podcast wrappers via [VerifiedChannelResolver]
 * - Drops blank, null, literal `"null"`, duplicate tokens (case-insensitive), and tokens matching the row title
 * - Always joins strictly with `" • "` (never `" | "`)
 */
object CadenceSubtitleFormatter {
  private val TOPIC_SUFFIX = Regex("""\s*-\s*Topic\s*$""", RegexOption.IGNORE_CASE)
  private val MULTISPACE = Regex("""\s+""")
  private val STRAY_EDGE_PUNCT = Regex("""^[,•·|\s]+|[,•·|\s]+$""")
  private val DURATION_PARTS_REGEX = Regex("""^\d+(:\d{1,2}){1,3}$""")
  private val COMMA_BULLET_REGEX = Regex("""\s*,\s*•\s*""")
  private val BULLET_COMMA_REGEX = Regex("""\s*•\s*,\s*""")

  fun cleanToken(raw: String?, isCreator: Boolean = false): String {
    if (raw.isNullOrBlank()) return ""
    var value = raw.trim()
    if (value.equals("null", ignoreCase = true)) return ""
    value = value.replace(TOPIC_SUFFIX, "")
    if (isCreator) {
      value = VerifiedChannelResolver.sanitizeChannelName(value)
    }
    value = value.replace(STRAY_EDGE_PUNCT, "")
    value = value.replace(MULTISPACE, " ").trim()
    // Collapse accidental ", •" or "• ," fragments inside upstream strings
    value =
      value
        .replace(COMMA_BULLET_REGEX, " • ")
        .replace(BULLET_COMMA_REGEX, " • ")
        .trim()
    if (value.equals("null", ignoreCase = true)) return ""
    return value
  }

  /**
   * Formats subtitle segments cleanly with `" • "`.
   * Any segment matching [rowTitle] (case-insensitive) or duplicating an earlier segment is dropped
   * so rows never render `"Playlist • Playlist, • , YouTube Music"` or `"Podcast • <Show Title>"`.
   */
  fun format(
    vararg rawSegments: String?,
    rowTitle: String? = null,
    sanitizeCreatorAt: Int = 1,
  ): String {
    val normalizedTitle = rowTitle?.let { cleanToken(it).lowercase() }.orEmpty()
    val seen = LinkedHashSet<String>()
    val result = mutableListOf<String>()

    rawSegments.forEachIndexed { idx, raw ->
      if (raw.isNullOrBlank()) return@forEachIndexed
      // Split embedded bullet fragments first; let VerifiedChannelResolver handle "Show | Channel"
      // on the creator slot before any pipe splitting.
      val preSanitized =
        if (idx == sanitizeCreatorAt && raw.contains("|") && !raw.contains("•") && !raw.contains("·")) {
          VerifiedChannelResolver.sanitizeChannelName(raw)
        } else {
          raw
        }
      val subParts = preSanitized.split("•", "·", "|")
      subParts.forEach { part ->
        val cleaned = cleanToken(part, isCreator = idx == sanitizeCreatorAt)
        if (cleaned.isEmpty()) return@forEach
        val key = cleaned.lowercase()
        // Never duplicate the row's own title in its subtitle (e.g. "Podcast • My Show")
        if (normalizedTitle.isNotEmpty() && key == normalizedTitle && result.isNotEmpty()) {
          return@forEach
        }
        // Normalize any embedded 4-part D:HH:MM:SS duration string
        val normalized =
          if (DURATION_PARTS_REGEX.matches(cleaned)) {
            formatEpisodeDurationString(cleaned, compact = false).ifBlank { cleaned }
          } else {
            cleaned
          }
        if (seen.add(normalized.lowercase())) {
          result += normalized
        }
      }
    }
    return result.joinToString(" • ")
  }

  /**
   * Parses any 2-, 3-, or 4-part duration string (`MM:SS`, `H:MM:SS`, or `D:HH:MM:SS` like `1:01:03:33`)
   * into total milliseconds.
   */
  fun parseDurationToMs(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    val parts = raw.trim().split(":").map { it.trim().toLongOrNull() ?: return null }
    val totalSeconds =
      when (parts.size) {
        2 -> parts[0] * 60L + parts[1]
        3 -> parts[0] * 3600L + parts[1] * 60L + parts[2]
        4 -> parts[0] * 86_400L + parts[1] * 3600L + parts[2] * 60L + parts[3]
        else -> return null
      }
    return if (totalSeconds >= 0L) totalSeconds * 1000L else null
  }

  /** Normalizes any `D:HH:MM:SS` / `H:MM:SS` / `MM:SS` string to `HH:MM:SS` or compact `25h 3m`. */
  fun formatEpisodeDurationString(raw: String?, compact: Boolean = false): String {
    val ms = parseDurationToMs(raw) ?: return raw?.trim().orEmpty()
    return if (compact) formatCompactDuration(ms) else makeTimeString(ms)
  }
}
