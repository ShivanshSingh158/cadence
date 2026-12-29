package echo.music.iad1tya.utils

import java.util.Locale

/**
 * Pure-Kotlin episode description snippet sanitizer (ported & tightened from `osho-player`'s
 * `cleanEpisodeNotes()`).
 *
 * Strips raw URLs (`https://...`, `youtu.be/...`, `bit.ly/...`, etc.), inline `"Video Link:"` /
 * `"Watch full:"` labels, social/app-download promo CTAs (English & Hindi), timestamp/chapter
 * lines, hashtag spam, leading bullets/emojis, and shouting ALL-CAPS formatting.
 *
 * Returns `null` when nothing meaningful remains so cards cleanly collapse the snippet area.
 */
object EpisodeDescriptionSanitizer {
  private val INLINE_URL_REGEX =
    Regex(
      """https?://\S+|www\.\S+|(?:youtu\.be|bit\.ly|tinyurl\.com|t\.me|wa\.me|linktr\.ee|instagram\.com|twitter\.com|x\.com|facebook\.com)/\S+""",
      RegexOption.IGNORE_CASE,
    )
  private val INLINE_LINK_LABEL_REGEX =
    Regex(
      """\s*(?:original\s+video\s+link|video\s+link|watch\s+(?:full\s+video|here)|full\s+(?:video|episode)\s+link|audio\s+link|episode\s+link|source\s+link|playlist\s+link|listen\s+on|follow\s+us\s+on|join\s+(?:our\s+)?(?:telegram|whatsapp|discord)|link)\s*[:\-–—]?\s*(?=\s|$|[|,•·])""",
      RegexOption.IGNORE_CASE,
    )
  private val TRAILING_LINK_TAIL_REGEX =
    Regex(
      """\s*(?:original\s+video\s+title|video\s+link|watch\s+full\s+video|original\s+video\s+link|follow\s+us\s+on|subscribe\s+(?:now|to))\s*[:\-–—].*$""",
      RegexOption.IGNORE_CASE,
    )
  private val PROMO_LINE_REGEX =
    Regex(
      """(?i)^.*(?:subscribe\s+now|follow\s+us\s+on|join\s+(?:live\s+sessions|our\s+telegram|whatsapp|discord)|download\s+(?:the\s+)?app|business\s+inquir(?:y|ies)|for\s+(?:business|sponsorship|more\s+updates)|copyright\s+disclaimer|affiliate\s+link|use\s+code|discount\s+code|all\s+rights\s+reserved|पुस्तकें\s+पढ़ना|मोबाइल\s+ऐप|डाउनलोड\s+करें|लाइव\s+सत्र|अधिक\s+जानकारी|वेबसाइट|ऑनलाइन\s+जुड़ने|संपर्क\s+करें).*$""",
    )
  private val TIMESTAMP_LINE_REGEX = Regex("""^\s*(?:[-•*\[]\s*)?\d{1,2}:\d{2}(?::\d{2})?\]?\s*.*$""")
  private val TIMESTAMP_HEADER_REGEX =
    Regex("""(?i)^(?:chapters?|timestamps?|key\s+moments?|time\s*stamps?|विषय\s+सूची)\s*:?\s*$""")
  private val HASHTAG_TAIL_REGEX = Regex("""(?:\s+#[A-Za-z0-9_\u0900-\u097F]+)+\s*$""")
  private val LEADING_NOISE_REGEX =
    Regex("""^\s*(?:[-•*>|:]|[\p{So}\p{Cs}])+[\s:]*""")
  private val MULTI_SPACE_REGEX = Regex("""\s{2,}""")
  private val SENTENCE_SPLIT_REGEX = Regex("""([.!?]\s+)""")
  private val REPEATED_LABEL_REGEX =
    Regex("""\b([A-Za-z]{2,20}):\s*\1:\s*""", RegexOption.IGNORE_CASE)

  /**
   * Produces a clean, URL-free snippet suitable for 2-line display on channel episode cards, or
   * `null` if the description contains only links/promos/timestamps.
   */
  fun sanitizeSnippet(raw: String?, maxChars: Int = 220): String? {
    if (raw.isNullOrBlank()) return null
    val decoded = HtmlEntityDecoder.decode(raw.replace("\r\n", "\n"), stripTags = true)
    // HtmlEntityDecoder collapses newlines, so split on raw newlines FIRST for promo/timestamp filtering!
    val lines =
      raw
        .replace("\r\n", "\n")
        .replace("\r", "\n")
        .split('\n')
        .mapNotNull { rawLine ->
          var line = HtmlEntityDecoder.decode(rawLine, stripTags = true)
          if (line.isBlank()) return@mapNotNull null
          if (TIMESTAMP_LINE_REGEX.matches(line) || TIMESTAMP_HEADER_REGEX.matches(line)) {
            return@mapNotNull null
          }
          if (PROMO_LINE_REGEX.matches(line)) return@mapNotNull null
          line = line.replace(INLINE_URL_REGEX, " ")
          line = line.replace(TRAILING_LINK_TAIL_REGEX, " ")
          line = line.replace(INLINE_LINK_LABEL_REGEX, " ")
          line = line.replace(REPEATED_LABEL_REGEX, "$1: ")
          line = line.replace(HASHTAG_TAIL_REGEX, "")
          line = line.replace(LEADING_NOISE_REGEX, "")
          line = line.replace(MULTI_SPACE_REGEX, " ").trim().trimEnd(':', '-', '–', '—', '|', '•', '·', ',').trim()
          if (line.length < 8 || line.none { it.isLetterOrDigit() }) null else line
        }
        .distinct()

    var joined = lines.joinToString(" ").replace(MULTI_SPACE_REGEX, " ").trim()
    if (joined.isBlank() && decoded.isNotBlank()) {
      // Nothing meaningful survived filtering
      return null
    }
    if (joined.length < 10) return null

    // Calm down shouting ALL-CAPS descriptions
    val letters = joined.filter { it.isLetter() }
    if (letters.length >= 16 && letters.count { it.isUpperCase() }.toFloat() / letters.length >= 0.72f) {
      val parts = joined.lowercase(Locale.ROOT).split(SENTENCE_SPLIT_REGEX)
      val seps = SENTENCE_SPLIT_REGEX.findAll(joined).toList()
      val sb = StringBuilder()
      for ((i, part) in parts.withIndex()) {
        val t = part.trimStart()
        if (t.isNotEmpty()) {
          sb.append(part.substring(0, part.length - t.length))
          sb.append(t.replaceFirstChar { it.titlecase(Locale.ROOT) })
        }
        if (i < seps.size) sb.append(seps[i].value)
      }
      joined = sb.toString()
    }

    return if (joined.length <= maxChars) joined
    else joined.take(maxChars).substringBeforeLast(' ', missingDelimiterValue = joined.take(maxChars)).trimEnd(',', ';', ':', '-') + "…"
  }
}
