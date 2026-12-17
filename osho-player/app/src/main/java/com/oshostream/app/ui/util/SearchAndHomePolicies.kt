package com.oshostream.app.ui.util

import com.oshostream.app.data.local.PlaybackProgressEntity

/**
 * Shared boundary predicates for Search series-length filters and Home feed duration/unplayed
 * rules.
 */
object SearchAndHomePolicies {
  fun matchesSeriesLength(episodeCount: Int, filter: String): Boolean =
    when (filter) {
      "short" -> episodeCount in 1..10
      "medium" -> episodeCount in 11..35
      "long" -> episodeCount >= 36
      else -> true
    }

  fun isEpisodeUnplayed(progress: PlaybackProgressEntity?): Boolean =
    progress == null || (!progress.isCompleted && progress.positionMs < 15_000L)

  fun isSeriesUnplayed(
    seriesSlug: String,
    progressMap: Map<String, PlaybackProgressEntity>,
  ): Boolean =
    progressMap.values.none { p ->
      p.seriesSlug == seriesSlug && (p.isCompleted || p.positionMs >= 15_000L)
    }

  fun isShortRuntime(durationMs: Long): Boolean = durationMs in 1L..1_500_000L

  fun isDeepRuntime(durationMs: Long): Boolean = durationMs >= 2_700_000L

  private val BRACKET_OR_PAREN_REGEX = Regex("""\[[^\]]*]|\([^)]*\)""")
  private val NON_WORD_REGEX = Regex("""[^\p{L}\p{N}\s]""")
  private val WHITESPACE_REGEX = Regex("""\s+""")
  private val DEDUP_NOISE_WORDS =
    setOf(
      "of",
      "the",
      "a",
      "an",
      "by",
      "complete",
      "unabridged",
      "full",
      "audiobook",
      "book",
      "part",
      "pt",
      "episode",
      "ep",
      "chapter",
      "ch",
      "vol",
      "volume",
      "official",
      "archives",
      "archive",
      "clips",
      "hindi",
      "english",
    )

  private val GENERIC_FORMAT_ENTITIES =
    setOf(
      "poem",
      "poems",
      "poetry",
      "story",
      "stories",
      "podcast",
      "podcasts",
      "book",
      "books",
      "audiobook",
      "audiobooks",
      "lecture",
      "lectures",
      "chapter",
      "chapters",
      "part",
      "video",
      "videos",
      "episode",
      "episodes",
      "talk",
      "talks",
      "hindi",
      "english",
      "audio",
      "summary",
      "review",
      "geeta",
      "gita",
      "bhakti",
      "rashifal",
      "horoscope",
    )

  fun normalizeHomeDedupKey(raw: String): String {
    val cleaned =
      BRACKET_OR_PAREN_REGEX.replace(raw.lowercase(), " ")
        .let { NON_WORD_REGEX.replace(it, " ") }
        .let { WHITESPACE_REGEX.replace(it, " ").trim() }
    if (cleaned.isBlank()) return ""
    return cleaned
      .split(' ')
      .filter { tok ->
        tok.isNotBlank() &&
          tok !in DEDUP_NOISE_WORDS &&
          !(tok.length <= 3 && tok.all { it.isDigit() })
      }
      .map { tok ->
        when (tok) {
          "meditations" -> "meditation"
          "discourses" -> "discourse"
          "lectures" -> "lecture"
          else -> tok
        }
      }
      .joinToString(" ")
  }

  fun isGenericFormatEntity(label: String): Boolean {
    val norm = label.trim().lowercase()
    if (norm.isBlank()) return true
    return norm in GENERIC_FORMAT_ENTITIES
  }
}
