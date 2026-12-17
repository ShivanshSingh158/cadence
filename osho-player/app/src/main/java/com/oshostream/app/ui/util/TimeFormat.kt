package com.oshostream.app.ui.util

import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SMART_CURRENT_YEAR_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

private val SMART_FULL_DATE_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

private val PARSE_DAY_MONTH_YEAR_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

private val EXTRA_DATE_FORMATTERS: List<DateTimeFormatter> = listOf(
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH),
    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH),
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH),
    DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH)
)

private val SHORT_MONTH_DAY_FORMATTERS: List<DateTimeFormatter> = listOf(
    DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH),
    DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH),
    DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
)

private val RELATIVE_AGO_REGEX = Regex("""(\d+)\s+(second|minute|hour|day|week|month|year)s?\s+ago""")

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

fun formatRemaining(positionMs: Long, durationMs: Long): String {
    if (durationMs <= 0L) return ""
    val remMin = ((durationMs - positionMs).coerceAtLeast(0L) / 60_000L)
    return if (remMin >= 60) {
        val h = remMin / 60
        val m = remMin % 60
        "${h}h ${m}m left"
    } else if (remMin > 0) {
        "${remMin}m left"
    } else {
        "< 1m left"
    }
}

/**
 * Compact duration used by browsable media rows and cards.
 * Both duration milliseconds and legacy colon strings resolve to one display grammar:
 * "1h 25m", "35m", or "<1m".
 */
fun formatMediaDuration(durationText: String = "", durationMs: Long = 0L): String {
    val resolvedMs = when {
        durationMs > 0L -> durationMs
        else -> parseDurationTextToMs(durationText)
    }
    if (resolvedMs <= 0L) {
        return durationText.trim()
            .takeIf { it.matches(Regex("""(?i)^(live|upcoming|new)$""")) }
            ?.replaceFirstChar { it.titlecase() }
            .orEmpty()
    }
    val totalMinutes = resolvedMs / 60_000L
    return when {
        totalMinutes < 1L -> "<1m"
        totalMinutes < 60L -> "${totalMinutes}m"
        else -> "${totalMinutes / 60L}h ${totalMinutes % 60L}m"
    }
}

private fun parseDurationTextToMs(raw: String): Long {
    val value = raw.trim()
    if (value.isBlank()) return 0L
    val colonParts = value.split(':')
    if (colonParts.size in 2..3 && colonParts.all { it.trim().all(Char::isDigit) }) {
        val seconds = colonParts.mapNotNull { it.trim().toLongOrNull() }
        if (seconds.size == colonParts.size) {
            val totalSeconds = when (seconds.size) {
                2 -> seconds[0] * 60L + seconds[1]
                else -> seconds[0] * 3600L + seconds[1] * 60L + seconds[2]
            }
            return totalSeconds * 1000L
        }
    }
    val hourMatch = Regex("""(?i)(\d+)\s*(?:h|hr|hour|hours)""").find(value)
    val minuteMatch = Regex("""(?i)(\d+)\s*(?:m|min|minute|minutes)""").find(value)
    val hours = hourMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
    val minutes = minuteMatch?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
    if (hours > 0L || minutes > 0L) return (hours * 60L + minutes) * 60_000L
    return value.toLongOrNull()?.takeIf { it > 0L }?.let { it * 60_000L } ?: 0L
}

/**
 * Formats cached or fetched episode dates cleanly:
 * - Same calendar year as [currentYear]: "3 Jan" (omits year)
 * - Earlier or other years: "3 Nov 2025" (keeps 4-digit year)
 */
fun formatSmartEpisodeDate(
    rawDate: String,
    currentYear: Int = LocalDate.now().year
): String {
    val trimmed = rawDate
        .trim()
        .removePrefix("Streamed live on ")
        .removePrefix("Premiered ")
        .removePrefix("Streamed ")
        .trim()
    if (trimmed.isBlank()) return ""
    val parsed = runCatching {
        when {
            Regex("""^\d{4}-\d{2}-\d{2}$""").matches(trimmed) ->
                LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE)
            trimmed.contains('T') -> runCatching {
                OffsetDateTime.parse(trimmed)
                    .atZoneSameInstant(ZoneId.systemDefault())
                    .toLocalDate()
            }.getOrElse {
                Instant.parse(trimmed)
                    .atZone(ZoneId.systemDefault())
                    .toLocalDate()
            }
            else -> {
                var matched: LocalDate? = null
                for (fmt in EXTRA_DATE_FORMATTERS) {
                    matched = runCatching { LocalDate.parse(trimmed, fmt) }.getOrNull()
                    if (matched != null) break
                }
                if (matched == null) {
                    for (fmt in SHORT_MONTH_DAY_FORMATTERS) {
                        val md = runCatching { MonthDay.parse(trimmed, fmt) }.getOrNull()
                        if (md != null) {
                            matched = md.atYear(currentYear)
                            break
                        }
                    }
                }
                if (matched == null) {
                    val lower = trimmed.lowercase(Locale.ENGLISH)
                    val today = LocalDate.now()
                    matched = when {
                        lower == "today" || lower.contains("just now") -> today
                        lower == "yesterday" -> today.minusDays(1)
                        else -> {
                            val rel = RELATIVE_AGO_REGEX.find(lower)
                            if (rel != null) {
                                val amount = rel.groupValues[1].toLongOrNull() ?: 0L
                                when (rel.groupValues[2]) {
                                    "second", "minute", "hour" -> today
                                    "day" -> today.minusDays(amount)
                                    "week" -> today.minusWeeks(amount)
                                    "month" -> today.minusMonths(amount)
                                    "year" -> today.minusYears(amount)
                                    else -> null
                                }
                            } else null
                        }
                    }
                }
                matched
            }
        }
    }.getOrNull()

    if (parsed != null) {
        val today = LocalDate.now()
        return when {
            parsed == today -> "Today"
            parsed == today.minusDays(1) -> "Yesterday"
            parsed.year == currentYear -> parsed.format(SMART_CURRENT_YEAR_FMT)
            else -> parsed.format(SMART_FULL_DATE_FMT)
        }
    }

    // Fallback for already-short or partial strings like "03 Jan 2026" or "03 Jan"
    val currentYearSuffix = " $currentYear"
    if (trimmed.endsWith(currentYearSuffix)) {
        return trimmed.removeSuffix(currentYearSuffix).trim().replaceFirst(Regex("^0+(?=\\d)"), "")
    }
    return trimmed.replaceFirst(Regex("^0+(?=\\d)"), "")
}

private val HTML_AMP_REGEX = Regex("&amp;", RegexOption.IGNORE_CASE)
private val HTML_QUOT_REGEX = Regex("&quot;", RegexOption.IGNORE_CASE)
private val HTML_APOS_REGEX = Regex("&#39;|&apos;", RegexOption.IGNORE_CASE)
private val RANGE_HASH_REGEX = Regex("""\s*#\s*\d+\s*[-–]\s*\d+\b""")
private val PAREN_DEVANAGARI_REGEX = Regex("""\s*\([^)]*[\u0900-\u097F][^)]*\)""")
private val YOUTUBE_TAG_REGEX = Regex("""\s*[\(\[](?:full audiobook|official audio|official video|audio ?book|hindi audiobook|english audiobook|hd|4k)[\)\]]""", RegexOption.IGNORE_CASE)
private val YOUTUBE_PIPE_TAIL_REGEX = Regex("""\s*(?:\|\||\|)\s+.*$""")
private val TRAILING_OPEN_PAREN_REGEX = Regex("""\s*\([^)]*$""")
private val HASHTAG_TAIL_REGEX = Regex("""(\s+#[A-Za-z0-9_]+)+\s*$""")
private val MULTI_SPACE_REGEX = Regex("""\s{2,}""")
private val NON_ALNUM_REGEX = Regex("""[^a-z0-9\u0900-\u097F]+""")
private val TRAILING_INDEX_REGEX = Regex("""\s*(?:#|ep\.?|part|pt\.?)?\s*\d{1,3}\s*$""", RegexOption.IGNORE_CASE)

/**
 * Cleans noisy catalog or fetched YouTube/Osho titles at display time:
 * - Decodes common HTML entities
 * - Drops redundant parenthetical Devanagari transliteration when Latin letters already exist
 * - Strips YouTube `|| Author (Year)` / `| Channel` suffixes and truncated trailing `(` brackets
 * - Removes range suffixes like "# 1-17" and generic "[Full Audiobook]" / "(Official Video)" tags
 */
private val editorialTitleCache = java.util.Collections.synchronizedMap(
    object : LinkedHashMap<String, String>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 512
    }
)

fun cleanEditorialTitle(raw: String): String {
    editorialTitleCache[raw]?.let { return it }
    var text = raw.trim()
    if (text.isBlank()) return ""
    text = text
        .replace(HTML_AMP_REGEX, "&")
        .replace(HTML_QUOT_REGEX, "\"")
        .replace(HTML_APOS_REGEX, "'")
    val hasLatin = text.any { it in 'A'..'Z' || it in 'a'..'z' }
    if (hasLatin) {
        text = text.replace(PAREN_DEVANAGARI_REGEX, "")
    }
    text = text
        .replace(RANGE_HASH_REGEX, "")
        .replace(YOUTUBE_TAG_REGEX, "")
        .replace(YOUTUBE_PIPE_TAIL_REGEX, "")
        .replace(TRAILING_OPEN_PAREN_REGEX, "")
        .replace(HASHTAG_TAIL_REGEX, "")
        .replace(MULTI_SPACE_REGEX, " ")
        .trim()
        .trimEnd('-', '|', '•', ':')
        .trim()
    val cleaned = text.ifBlank { raw.trim() }
    editorialTitleCache[raw] = cleaned
    return cleaned
}

private val SENTENCE_SPLIT_REGEX = Regex("""([.!?]\s+|\n+)""")
private val INLINE_URL_REGEX = Regex("""https?://\S+|(?:bit\.ly|tinyurl\.com|t\.me|wa\.me)/\S+""", RegexOption.IGNORE_CASE)
private val PROMO_LINE_REGEX = Regex(
    """(?im)^.*(?:https?://|bit\.ly/|tinyurl\.com/|wa\.me/|t\.me/|acharyaprashant\.org|instagram\.com|twitter\.com|facebook\.com|youtube\.com|subscribe\s+now|follow\s+us\s+on|join\s+(?:live\s+sessions|our\s+telegram)|want\s+to\s+meet|be\s+a\s+part\s+of|download\s+(?:the\s+)?app|business\s+inquiries|for\s+more\s+updates|पुस्तकें\s+पढ़ना|मोबाइल\s+ऐप|डाउनलोड\s+करें|फ्रेमवर्क|वीडियो\s+श्रृंखला|लाइव\s+सत्र|अधिक\s+जानकारी|वेबसाइट|ऑनलाइन\s+जुड़ने|संपर्क\s+करें).*$"""
)
private val TIMESTAMP_LINE_REGEX = Regex("""^\s*(?:[-•*\[]\s*)?\d{1,2}:\d{2}(?::\d{2})?\]?\s*.*$""")
private val TIMESTAMP_HEADER_REGEX = Regex("""(?im)^(?:chapters?|timestamps?|key\s+moments?|time\s*stamps?|विषय\s+सूची)\s*:?\s*$""")
private val REPEATED_LABEL_PREFIX_REGEX = Regex("""\b([A-Za-z]{2,20}):\s*\1:\s*""", RegexOption.IGNORE_CASE)
private val LEADING_NOISE_REGEX = Regex("""^\s*(?:[-•*>|]|[👉🔴📚📲📄📖🎧✨🔥🎥🎓🙏✅💬🕊️👨🏼‍🏫🎙️📌])+[\s:]*""")

/**
 * Normalizes episode notes for calm editorial display:
 * - Decodes HTML entities and trims promotional URL, app-download CTA (Hindi & English), and timestamp lines
 * - Strips noisy leading emojis/bullets and hashtag tails
 * - Converts shouting ALL-CAPS descriptions into readable sentence case
 */
fun cleanEpisodeNotes(raw: String): String {
    var text = raw.trim()
    if (text.isBlank()) return ""
    text = text
        .replace(HTML_AMP_REGEX, "&")
        .replace(HTML_QUOT_REGEX, "\"")
        .replace(HTML_APOS_REGEX, "'")
        .replace("\r\n", "\n")

    val filteredLines = text
        .lines()
        .map { line ->
            line
                .replace(LEADING_NOISE_REGEX, "")
                .replace(REPEATED_LABEL_PREFIX_REGEX, "$1: ")
                .replace(INLINE_URL_REGEX, "")
                .replace(HASHTAG_TAIL_REGEX, "")
                .trim()
        }
        .filter { line ->
            line.isNotEmpty() &&
                !PROMO_LINE_REGEX.matches(line) &&
                !TIMESTAMP_LINE_REGEX.matches(line) &&
                !TIMESTAMP_HEADER_REGEX.matches(line) &&
                line.any { it.isLetterOrDigit() }
        }
        .distinct()

    if (filteredLines.isEmpty()) return ""
    text = filteredLines.joinToString("\n\n")

    val letters = text.filter { it.isLetter() }
    val upperCount = letters.count { it.isUpperCase() }
    if (letters.length >= 16 && upperCount.toFloat() / letters.length >= 0.72f) {
        val parts = text.lowercase(Locale.ROOT).split(SENTENCE_SPLIT_REGEX)
        val matches = SENTENCE_SPLIT_REGEX.findAll(text).toList()
        val rebuilt = StringBuilder()
        for ((i, part) in parts.withIndex()) {
            val trimmed = part.trimStart()
            if (trimmed.isNotEmpty()) {
                val leadingLen = part.length - trimmed.length
                if (leadingLen > 0) rebuilt.append(part.substring(0, leadingLen))
                rebuilt.append(trimmed.replaceFirstChar { ch -> ch.titlecase(Locale.ROOT) })
            }
            if (i < matches.size) {
                rebuilt.append(matches[i].value)
            }
        }
        text = rebuilt.toString()
    }

    return text
        .replace(Regex("""\n{3,}"""), "\n\n")
        .replace(Regex("""[ \t]{2,}"""), " ")
        .trim()
}

private fun normalizeComparisonKey(raw: String): String =
    cleanEditorialTitle(raw)
        .replace(TRAILING_INDEX_REGEX, "")
        .lowercase(Locale.ROOT)
        .replace(NON_ALNUM_REGEX, "")

/**
 * Builds a concise subtitle that NEVER echoes the title word-for-word when episode & series names overlap
 * (e.g., Title "Vedanta Seven Steps to Samadhi 01" + Series "Vedanta Seven Steps to Samadhi" -> "Osho • 2:03:42").
 */
fun formatNonRepeatingSubtitle(
    title: String,
    seriesTitle: String,
    fallbackCreator: String = "Speaker",
    vararg extraParts: String
): String {
    val cleanSeries = cleanEditorialTitle(seriesTitle)
    val titleKey = normalizeComparisonKey(title)
    val seriesKey = normalizeComparisonKey(cleanSeries)
    val overlaps = seriesKey.isNotBlank() && titleKey.isNotBlank() && (
        titleKey == seriesKey ||
            (seriesKey.length >= 5 && (titleKey.contains(seriesKey) || seriesKey.contains(titleKey)))
        )
    val extras = extraParts.map { it.trim() }.filter { it.isNotBlank() }
    val lead = when {
        overlaps -> if (extras.isEmpty()) fallbackCreator.trim() else ""
        cleanSeries.isNotBlank() -> cleanSeries
        else -> fallbackCreator.trim()
    }
    return buildList {
        if (lead.isNotBlank()) add(lead)
        addAll(extras)
    }.distinct().joinToString(" • ")
}

/**
 * Resolves a truthful, non-misleading creator/kind label across all sources so YouTube
 * talks and podcasts are never mislabeled as "Book".
 */
fun formatSpokenItemSubtitle(
    slug: String,
    audioUrl: String,
    seriesTitle: String,
    creatorName: String? = null,
    episodeTitle: String = "",
    tailMetric: String = ""
): String {
    val cleanCreator = cleanEditorialTitle(creatorName.orEmpty())
    val cleanSeries = cleanEditorialTitle(seriesTitle)
    val displayOwner = when {
        slug.startsWith("rss:") || slug.startsWith("rss_ep:") || slug.startsWith("ytch:") || slug.startsWith("ytc_ep:") ->
            cleanCreator.ifBlank { cleanSeries }.ifBlank { "Podcast" }
        slug.startsWith("yts:") || audioUrl.contains("librivox", ignoreCase = true) ||
            episodeTitle.contains("audiobook", ignoreCase = true) || seriesTitle.contains("audiobook", ignoreCase = true) ->
            listOfNotNull("Book", cleanCreator.ifBlank { cleanSeries }.takeIf { it.isNotBlank() }).joinToString(" • ")
        slug.startsWith("ytv:") || slug.startsWith("ytp:") ->
            cleanSeries.ifBlank { cleanCreator }.ifBlank { "Spoken Talk" }
        else ->
            cleanSeries.ifBlank { cleanCreator }.ifBlank { "Talk" }
    }
    return if (tailMetric.isNotBlank()) "$displayOwner • $tailMetric" else displayOwner
}
