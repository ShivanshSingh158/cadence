package com.oshostream.app.ui.util

import com.oshostream.app.data.local.SpokenContentPurityGate
import java.util.Locale

/**
 * Single source of truth for sanitizing YouTube/RSS titles and formatting
 * calm, jargon-free 2-3 token metadata strings across Home, Player, Channel, and Search.
 */
object DisplayMetaFormatter {

    private val INTERNAL_JARGON_REGEX = Regex(
        """\b(?:real\s+book|tier\s*0|audited\s+podcast|new\s+match|spoken\s+channel)\b""",
        RegexOption.IGNORE_CASE
    )
    private val SEO_BRACKET_REGEX = Regex(
        """\s*[\[\(]\s*(?:full\s+(?:podcast|audiobook|episode|video|lecture|talk|discourse)|unabridged|hindi\s+audiobook|english\s+audiobook|official\s+(?:video|audio)|hd|4k|audio\s+only)[^\]\)]*[\]\)]""",
        RegexOption.IGNORE_CASE
    )
    private val PIPE_TAIL_REGEX = Regex("""\s*\|\|?.*$""")
    private val HASH_TAIL_REGEX = Regex("""(?:\s+#[^\s#]+)+$""")
    private val MULTI_SPACE_REGEX = Regex("""\s{2,}""")

    /**
     * Strips YouTube SEO clutter (`| ...`, `#hashtags`, `[Full Podcast]`, `(Hindi Audiobook)`, etc.)
     * and any internal system labels before saving or rendering.
     */
    fun sanitizeTitle(raw: String): String {
        val base = cleanEditorialTitle(raw)
        val trimmed = base
            .replace(SEO_BRACKET_REGEX, "")
            .replace(PIPE_TAIL_REGEX, "")
            .replace(HASH_TAIL_REGEX, "")
            .let(::stripInternalJargon)
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .trimEnd('-', '|', '•', ':')
            .trim()
        return trimmed.ifBlank { raw.trim() }
    }

    /**
     * Removes any leaked internal taxonomy/trust labels so Compose only ever receives human text.
     */
    fun stripInternalJargon(raw: String): String {
        val cleaned = raw
            .replace(INTERNAL_JARGON_REGEX, "")
            .split(Regex("""[•·|]"""))
            .map { it.replace(MULTI_SPACE_REGEX, " ").trim().trim('-', ':').trim() }
            .filter { it.isNotBlank() }
            .joinToString("  •  ")
        return cleaned
    }

    fun formatViewCount(views: Long): String = when {
        views >= 1_000_000L -> String.format(Locale.ENGLISH, "%.1fM views", views / 1_000_000.0).replace(".0M", "M")
        views >= 1_000L -> "${views / 1_000L}K views"
        views > 0L -> "$views views"
        else -> ""
    }

    /**
     * Podcast card metadata:
     * e.g. `Dwarkesh Patel  •  2d ago  •  1h 24m` (adds `•  142K views` only on Trending rails).
     */
    fun formatPodcastMeta(
        creator: String,
        publishedDate: String = "",
        durationText: String = "",
        durationMs: Long = 0L,
        viewCount: Long = 0L,
        isTrending: Boolean = false
    ): String {
        val cleanCreator = sanitizeTitle(creator).ifBlank { "Podcast" }
        val freshness = SpokenContentPurityGate.formatRelativeFreshness(publishedDate).orEmpty()
        val duration = formatMediaDuration(durationText, durationMs)
        val tokens = mutableListOf(cleanCreator)
        if (freshness.isNotBlank()) tokens += freshness
        if (duration.isNotBlank()) tokens += duration
        if (isTrending && viewCount >= 1_000L && tokens.size < 4) {
            tokens += formatViewCount(viewCount)
        }
        return tokens.filter { it.isNotBlank() }.take(if (isTrending) 4 else 3).joinToString("  •  ")
    }

    /**
     * Discourse card metadata:
     * Series -> e.g. `91 parts  •  Hindi`
     * Episode -> e.g. `Osho  •  1h 12m`
     */
    fun formatDiscourseMeta(
        speaker: String,
        episodeCount: Int = 0,
        language: String = "",
        durationText: String = "",
        durationMs: Long = 0L,
        isSeries: Boolean = false
    ): String {
        if (isSeries) {
            val parts = when {
                episodeCount == 1 -> "1 part"
                episodeCount > 1 -> "$episodeCount parts"
                else -> "Series"
            }
            val cleanLang = stripInternalJargon(language.substringBefore('•').trim())
                .takeIf { it.isNotBlank() && !it.equals("all", true) }
                ?.replaceFirstChar { it.titlecase(Locale.ENGLISH) }
                ?: "Hindi"
            return "$parts  •  $cleanLang"
        }
        val cleanSpeaker = sanitizeTitle(speaker).ifBlank { "Osho" }
        val duration = formatMediaDuration(durationText, durationMs)
        return listOf(cleanSpeaker, duration).filter { it.isNotBlank() }.take(2).joinToString("  •  ")
    }

    /**
     * Book card metadata:
     * e.g. `Viktor Frankl  •  4h 40m` (falls back cleanly to `12 chapters` or `Hindi` when duration is unknown).
     */
    fun formatBookMeta(
        author: String,
        durationText: String = "",
        durationMs: Long = 0L,
        episodeCount: Int = 0,
        language: String = ""
    ): String {
        val cleanAuthor = stripInternalJargon(author)
            .substringBefore('•')
            .trim()
            .let(::sanitizeTitle)
            .ifBlank { "Audiobook" }
        val duration = formatMediaDuration(durationText, durationMs)
        val tail = when {
            duration.isNotBlank() -> duration
            episodeCount > 1 -> "$episodeCount chapters"
            else -> stripInternalJargon(language.substringBefore('•').trim())
                .takeIf { it.isNotBlank() && !it.equals("all", true) && !it.equals("series", true) }
                ?.replaceFirstChar { it.titlecase(Locale.ENGLISH) }
                ?: ""
        }
        return listOf(cleanAuthor, tail).filter { it.isNotBlank() }.take(2).joinToString("  •  ")
    }

    /**
     * Podcaster channel card subtitle (max 2 clean tokens, zero jargon).
     */
    fun formatChannelMeta(
        languageField: String,
        subscriberCount: Long = -1L
    ): String {
        val cleanLang = stripInternalJargon(
            languageField.substringBefore('•').substringBefore('|').trim()
        ).takeIf {
            it.isNotBlank() && !it.equals("all", true) && !it.equals("following", true) &&
                !it.equals("channel", true)
        }?.replaceFirstChar { it.titlecase(Locale.ENGLISH) }
        val subs = when {
            subscriberCount >= 1_000_000L -> String.format(Locale.ENGLISH, "%.1fM subs", subscriberCount / 1_000_000.0).replace(".0M", "M")
            subscriberCount >= 1_000L -> "${subscriberCount / 1_000L}K subs"
            else -> ""
        }
        return listOfNotNull(cleanLang?.let { "$it podcast" }, subs.takeIf { it.isNotBlank() })
            .take(2)
            .joinToString("  •  ")
            .ifBlank { "Podcast" }
    }
}
