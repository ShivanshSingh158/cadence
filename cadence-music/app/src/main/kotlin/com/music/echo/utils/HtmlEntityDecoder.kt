package echo.music.iad1tya.utils

/**
 * Pure Kotlin HTML tag & entity decoder (works identically on Android and JVM unit tests).
 * Handles named entities (`&quot;`, `&apos;`, `&amp;`, `&lt;`, `&gt;`, `&nbsp;`, etc.) as well as
 * decimal (`&#34;`, `&#39;`, `&#8217;`) and hexadecimal (`&#x27;`, `&#x2019;`) numeric references.
 */
object HtmlEntityDecoder {
  private val htmlTagRegex = Regex("<[^>]*>")
  private val decimalEntityRegex = Regex("&#(\\d+);")
  private val hexEntityRegex = Regex("&#[xX]([0-9a-fA-F]+);")
  private val whitespaceRegex = Regex("\\s+")

  private val namedEntities =
    mapOf(
      "&quot;" to "\"",
      "&apos;" to "'",
      "&amp;" to "&",
      "&lt;" to "<",
      "&gt;" to ">",
      "&nbsp;" to " ",
      "&ndash;" to "–",
      "&mdash;" to "—",
      "&hellip;" to "…",
      "&lsquo;" to "‘",
      "&rsquo;" to "’",
      "&ldquo;" to "“",
      "&rdquo;" to "”",
    )

  fun decode(raw: String?, stripTags: Boolean = true): String {
    if (raw.isNullOrEmpty()) return ""
    var text = if (stripTags) raw.replace(htmlTagRegex, "") else raw

    // Decode numeric decimal entities first (e.g. &#34; -> ")
    text =
      decimalEntityRegex.replace(text) { m ->
        val code = m.groupValues[1].toIntOrNull()
        if (code != null && code in 1..0x10FFFF) {
          String(Character.toChars(code))
        } else {
          m.value
        }
      }

    // Decode numeric hex entities (e.g. &#x27; -> ')
    text =
      hexEntityRegex.replace(text) { m ->
        val code = m.groupValues[1].toIntOrNull(16)
        if (code != null && code in 1..0x10FFFF) {
          String(Character.toChars(code))
        } else {
          m.value
        }
      }

    // Decode named entities (&amp; last to avoid double-unescaping sequences like &amp;quot;)
    namedEntities.forEach { (entity, replacement) ->
      if (entity != "&amp;") {
        text = text.replace(entity, replacement, ignoreCase = true)
      }
    }
    text = text.replace("&amp;", "&", ignoreCase = true)

    return text.replace(whitespaceRegex, " ").trim()
  }
}
