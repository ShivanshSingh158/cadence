package com.music.echo.metadata.cleaner

/**
 * Cleans short display text (artist names, titles) coming from the YouTube Music API.
 *
 * YouTube sometimes HTML-escapes `&` and then splits artist runs on the raw `&`, leaving orphan
 * fragments such as `"amp; The Pharaoh"` as an artist run (observed for "Sabin Rai & The Pharaoh":
 * runs are `Sabin Rai` / ` & ` / `amp; The Pharaoh`, each with its own browseId). Rendered via
 * `joinToString(", ")`, that shows up as `"Sabin Rai, amp; The Pharaoh"`.
 *
 * This decodes HTML entities and drops those orphan `xxx;` fragments, which can never be legitimate
 * display text.
 *
 * Only named-entity fragments (`amp;`, `quot;`, `apos;`, `lt;`, `gt;`, `nbsp;`) are treated as
 * split remnants: as standalone tokens they never occur in legitimate text. Numeric fragments such
 * as `#123;` are left alone because they occur naturally (e.g. "Issue #123; please check").
 */
object ApiText {

  private val HEX_ENTITY_REGEX = "&#x([0-9a-fA-F]+);".toRegex()
  private val DEC_ENTITY_REGEX = "&#(\\d+);".toRegex()
  private val ORPHAN_FRAGMENT_REGEX = "(?:^|(?<=\\s))(?:amp|quot|apos|lt|gt|nbsp);\\s*".toRegex()
  private val TOPIC_SUFFIX_REGEX = "\\s*-\\s*Topic\\s*$".toRegex(RegexOption.IGNORE_CASE)
  private val YEAR_REGEX = "\\b(19|20)\\d{2}\\b".toRegex()
  private val DURATION_REGEX = "^\\d{1,2}:\\d{2}(?::\\d{2})?$".toRegex()
  private val COUNT_REGEX =
    "^\\d[\\d.,\\s]*[KkMmBb]?\\s*(?:songs?|tracks?|episodes?|videos?|views?|plays?|subscribers?|listeners?|items?|minutes?|mins?|hours?|hrs?|secs?|seconds?)(?:\\s+(?:left|ago))?$"
      .toRegex(RegexOption.IGNORE_CASE)
  private val ENTITY_TYPE_LABELS =
    setOf(
      "song",
      "songs",
      "video",
      "videos",
      "episode",
      "episodes",
      "album",
      "albums",
      "single",
      "singles",
      "ep",
      "eps",
      "playlist",
      "playlists",
      "community playlist",
      "featured playlist",
      "podcast",
      "podcasts",
      "show",
      "shows",
      "artist",
      "artists",
      "channel",
      "channels",
      "audiobook",
      "audiobooks",
      "profile",
      "top result",
    )

  fun clean(raw: String): String {
    var text = raw
    text =
      HEX_ENTITY_REGEX.replace(text) { match ->
        match.groupValues[1]
          .toIntOrNull(16)
          ?.takeIf { it in 0..0x10FFFF }
          ?.let { String(Character.toChars(it)) } ?: match.value
      }
    text =
      DEC_ENTITY_REGEX.replace(text) { match ->
        match.groupValues[1]
          .toIntOrNull()
          ?.takeIf { it in 0..0x10FFFF }
          ?.let { String(Character.toChars(it)) } ?: match.value
      }
    text =
      text
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
    text = ORPHAN_FRAGMENT_REGEX.replace(text, "")
    return text.trim()
  }

  /** Strips YouTube Music's auto-generated " - Topic" suffix from artist/channel names. */
  fun stripTopicSuffix(raw: String): String =
    clean(raw).replace(TOPIC_SUFFIX_REGEX, "").trim()

  /** True when [raw] is a standalone entity-type prefix like "Playlist", "Song", or "Single". */
  fun isEntityTypeLabel(raw: String): Boolean {
    val normalized = clean(raw).lowercase().trim('•', '·', ',', ' ')
    return normalized in ENTITY_TYPE_LABELS
  }

  /** True when [raw] is a count/stat token like "50 songs", "1.2M views", or "12K plays". */
  fun isCountLabel(raw: String): Boolean {
    val normalized = clean(raw).trim('•', '·', ',', ' ')
    return COUNT_REGEX.matches(normalized)
  }

  /** Extracts a clean 4-digit release year from subtitle tokens. */
  fun extractYear(tokens: Iterable<String>): Int? =
    tokens.firstNotNullOfOrNull { token ->
      val trimmed = clean(token)
      if (trimmed.length == 4) trimmed.toIntOrNull()?.takeIf { it in 1900..2099 }
      else YEAR_REGEX.find(trimmed)?.value?.toIntOrNull()?.takeIf { it in 1900..2099 }
    }

  /** Extracts a clean `mm:ss` or `hh:mm:ss` duration token from subtitle parts. */
  fun extractDuration(tokens: Iterable<String>): String? =
    tokens.firstOrNull { DURATION_REGEX.matches(clean(it)) }?.let(::clean)

  /**
   * Splits a bullet-separated playlist subtitle into `(owner, songCountText)`,
   * dropping duplicated entity-type labels ("Playlist") and stray separators/commas.
   */
  fun parsePlaylistMeta(tokens: List<String>): Pair<String?, String?> {
    var owner: String? = null
    var count: String? = null
    for (raw in tokens) {
      val cleaned = clean(raw).trim('•', '·', ',', ' ')
      if (cleaned.isEmpty() || isEntityTypeLabel(cleaned)) continue
      if (count == null && isCountLabel(cleaned)) {
        count = cleaned
      } else if (owner == null) {
        owner = stripTopicSuffix(cleaned).takeIf { it.isNotEmpty() }
      }
    }
    return owner to count
  }
}
