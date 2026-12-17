package com.oshostream.app.ui.util

import com.oshostream.app.data.local.SpokenContentPurityGate
import java.util.Collections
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
    private val SPLIT_SEPARATOR_REGEX = Regex("""[•·|]""")
    private val titleCache: MutableMap<String, String> = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
                size > 512
        }
    )

    /**
     * Strips YouTube SEO clutter (`| ...`, `#hashtags`, `[Full Podcast]`, `(Hindi Audiobook)`, etc.)
     * and any internal system labels before saving or rendering.
     */
    fun sanitizeTitle(raw: String): String {
        if (raw.isBlank()) return ""
        titleCache[raw]?.let { return it }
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
        val result = trimmed.ifBlank { raw.trim() }
        titleCache[raw] = result
        return result
    }

    /**
     * Removes any leaked internal taxonomy/trust labels so Compose only ever receives human text.
     */
    fun stripInternalJargon(raw: String): String {
        val cleaned = raw
            .replace(INTERNAL_JARGON_REGEX, "")
            .split(SPLIT_SEPARATOR_REGEX)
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
        val freshness = SpokenContentPurityGate.formatRelativeFreshness(publishedDate)
            ?.let { rel ->
                if (rel == publishedDate.trim() && (rel.contains('T') || Regex("""^\d{4}-\d{2}-\d{2}""").containsMatchIn(rel))) {
                    formatSmartEpisodeDate(rel)
                } else {
                    rel
                }
            }
            .orEmpty()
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

    private val BOOK_PREFIX_EP_REGEX = Regex("""^(?:ep(?:isode)?|part|chapter|ch\.?)\s*\d+\s*[:\-—|]\s*""", RegexOption.IGNORE_CASE)
    private val BOOK_TAIL_EP_REGEX = Regex("""\s*[:\-—|]?\s*\b(?:ep(?:isode)?|part|chapter|ch\.?|vol(?:ume)?)\s*#?\d+.*$""", RegexOption.IGNORE_CASE)
    private val BOOK_BY_TAIL_REGEX = Regex("""\s+by\s+.*$""", RegexOption.IGNORE_CASE)
    private val BOOK_NOISE_WORDS_REGEX = Regex(
        """\b(?:full|complete|unabridged|abridged|hindi|english|urdu|audio\s*book|audiobook|book|novel|upanyas|kahani|sahitya|edition|editions|series|classic|classics|part\s*\d+|ep(?:isode)?\s*\d+|chapter\s*\d+|vol(?:ume)?\s*\d+)\b|भाग\s*\d+|संपूर्ण|ऑडियोबुक|उपन्यास""",
        RegexOption.IGNORE_CASE
    )
    private val BOOK_SCRIPT_ALIASES = mapOf(
        "गोदान" to "godaan",
        "गबन" to "gaban",
        "निर्मला" to "nirmala",
        "कर्मभूमि" to "karmabhoomi",
        "रंगभूमि" to "rangbhoomi",
        "सेवासदन" to "sevasadan",
        "मानसरोवर" to "mansarovar",
        "रश्मिरथी" to "rashmirathi",
        "मधुशाला" to "madhushala",
        "गुनाहोंकादेवता" to "gunahonkadevta",
        "पिंजर" to "pinjar",
        "चित्रलेखा" to "chitralekha",
        "मैलाआंचल" to "mailaaanchal",
        "रागदरबारी" to "raagdarbari",
        "श्रीमद्भगवद्गीता" to "bhagavadgita",
        "भगवद्गीता" to "bhagavadgita",
        "भगवतगीता" to "bhagavadgita",
        "चाणक्यनीति" to "chanakyaniti",
        "अर्थशास्त्र" to "arthashastra",
        "पंचतंत्र" to "panchatantra"
    )

    /**
     * Normalizes a book title across languages/uploaders so the same book never repeats across Home shelves.
     */
    fun canonicalBookKey(title: String, fallbackSlug: String = ""): String {
        val cleaned = sanitizeTitle(title)
            .replace("\"", "")
            .replace("'", "")
            .replace(BOOK_PREFIX_EP_REGEX, "")
            .replace(BOOK_TAIL_EP_REGEX, "")
        val core = cleaned
            .substringBefore("—")
            .substringBefore(" - ")
            .substringBefore(" • ")
            .substringBefore(": ")
            .replace(BOOK_BY_TAIL_REGEX, "")
            .replace(BOOK_NOISE_WORDS_REGEX, " ")
            .lowercase(Locale.ENGLISH)
            .replace(Regex("[^a-z0-9\\u0900-\\u097F]"), "")
            .trim()
        val mapped = BOOK_SCRIPT_ALIASES[core] ?: core
        return mapped.take(36).ifBlank { fallbackSlug.lowercase(Locale.ENGLISH) }
    }

    /**
     * Extracts book author from `"Title by Author"`, `"Title — Author"`, or clean channel attribution.
     */
    fun extractBookAuthor(title: String, channelName: String? = null): String {
        val cleaned = sanitizeTitle(title)
        val byMatch = Regex("""\s+by\s+([^—\-|\(\[\•]+)""", RegexOption.IGNORE_CASE)
            .find(cleaned)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (byMatch.length >= 3) return byMatch
        val dashTail = cleaned.substringAfter("—", "").trim().ifBlank {
            cleaned.substringAfter(" - ", "").trim()
        }.replace(Regex("""\((?:hindi|english|unabridged|full)[^)]*\)""", RegexOption.IGNORE_CASE), "").trim()
        if (dashTail.length in 3..42 &&
            !dashTail.contains("audiobook", ignoreCase = true) &&
            !dashTail.contains("classic", ignoreCase = true) &&
            !dashTail.contains("english", ignoreCase = true) &&
            !dashTail.contains("hindi", ignoreCase = true)
        ) {
            return dashTail
        }
        return channelName
            ?.substringBefore("•")
            ?.trim()
            ?.takeIf {
                it.length >= 3 &&
                    !it.contains("Audiobook", ignoreCase = true) &&
                    !it.contains("Series", ignoreCase = true) &&
                    !it.contains("Stories", ignoreCase = true) &&
                    !it.contains("Stories with", ignoreCase = true) &&
                    !it.contains("Classic", ignoreCase = true) &&
                    !it.contains("Channel", ignoreCase = true)
            }
            .orEmpty()
    }
}
