package echo.music.iad1tya.utils

import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formats cached or live episode upload dates cleanly in the device's local timezone:
 * - Today -> "Today"
 * - Yesterday -> "Yesterday"
 * - Same calendar year -> "25 Dec"
 * - Older years -> "25 Dec 2025"
 * - Missing/unrecognized -> "" (never fakes "Today"!)
 *
 * Handles exact ISO-8601 timestamps, RFC-1123 RSS dates, short month/day with proper past-year
 * rollover (Dec 28 viewed on Jan 5 -> Dec 28 of previous year), abbreviated English relative strings
 * ("13 hr ago", "2 wk ago", "3d ago"), and common Hindi relative strings ("2 दिन पहले", "3 घंटे पहले").
 */
object EpisodeDateFormatter {
  private val SMART_CURRENT_YEAR_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

  private val SMART_FULL_DATE_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

  private val EXTRA_DATE_FORMATTERS: List<DateTimeFormatter> =
    listOf(
      DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH),
    )

  private val SHORT_MONTH_DAY_FORMATTERS: List<DateTimeFormatter> =
    listOf(
      DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH),
      DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH),
    )

  private val ISO_DATE_ONLY_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")
  private val ISO_DATE_TIME_REGEX = Regex("""^\d{4}-\d{2}-\d{2}T.+""")
  private val PREFIX_CLEAN_REGEX =
    Regex(
      """^(?:streamed\s+live\s+on|premiered\s+on|published\s+on|scheduled\s+for|premiered|streamed)\s+""",
      RegexOption.IGNORE_CASE,
    )
  private val RELATIVE_EN_REGEX =
    Regex(
      """(\d+)\s*(second|seconds|sec|secs|s|minute|minutes|min|mins|m|hour|hours|hr|hrs|h|day|days|d|week|weeks|wk|wks|w|month|months|mo|mos|year|years|yr|yrs|y)\s*ago""",
      RegexOption.IGNORE_CASE,
    )
  private val RELATIVE_HI_REGEX =
    Regex("""(\d+)\s*(सेकंड|मिनट|घंटा|घंटे|दिन|सप्ताह|हफ्ता|हफ्ते|महीना|महीने|साल|वर्ष)\s*पहले""")

  /** Returns `true` when [rawDate] carries an exact ISO-8601 date or timestamp. */
  fun isIsoDate(rawDate: String?): Boolean {
    val clean = stripPrefixes(rawDate) ?: return false
    return ISO_DATE_TIME_REGEX.matches(clean) || ISO_DATE_ONLY_REGEX.matches(clean)
  }

  /**
   * Resolves the best known UTC epoch milliseconds for deterministic newest-first sorting, or
   * `null` when no date/timestamp is recognized. Never fabricates "now".
   */
  fun parseEpochMs(
    rawDate: String?,
    timestampMs: Long? = null,
    nowMs: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): Long? {
    if (timestampMs != null && timestampMs > 0L) return timestampMs
    val trimmed = stripPrefixes(rawDate) ?: return null

    if (ISO_DATE_TIME_REGEX.matches(trimmed)) {
      runCatching { return OffsetDateTime.parse(trimmed).toInstant().toEpochMilli() }
      runCatching { return Instant.parse(trimmed).toEpochMilli() }
    }
    if (ISO_DATE_ONLY_REGEX.matches(trimmed)) {
      runCatching {
        return LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE)
          .atStartOfDay(zoneId)
          .toInstant()
          .toEpochMilli()
      }
    }
    runCatching {
      return ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME)
        .toInstant()
        .toEpochMilli()
    }

    val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
    val lower = trimmed.lowercase(Locale.ENGLISH)
    when {
      lower == "today" || lower == "आज" || lower.contains("just now") -> return nowMs
      lower == "yesterday" || lower == "कल" -> return nowMs - 86_400_000L
    }

    RELATIVE_EN_REGEX.find(lower)?.let { m ->
      val amount = m.groupValues[1].toLongOrNull() ?: return@let
      val unitMs =
        when (m.groupValues[2].lowercase(Locale.ENGLISH)) {
          "s", "sec", "secs", "second", "seconds" -> 1_000L
          "m", "min", "mins", "minute", "minutes" -> 60_000L
          "h", "hr", "hrs", "hour", "hours" -> 3_600_000L
          "d", "day", "days" -> 86_400_000L
          "w", "wk", "wks", "week", "weeks" -> 7L * 86_400_000L
          "mo", "mos", "month", "months" -> 30L * 86_400_000L
          "y", "yr", "yrs", "year", "years" -> 365L * 86_400_000L
          else -> return@let
        }
      return (nowMs - amount * unitMs).coerceAtLeast(1L)
    }

    RELATIVE_HI_REGEX.find(trimmed)?.let { m ->
      val amount = m.groupValues[1].toLongOrNull() ?: return@let
      val unitMs =
        when (m.groupValues[2]) {
          "सेकंड" -> 1_000L
          "मिनट" -> 60_000L
          "घंटा", "घंटे" -> 3_600_000L
          "दिन" -> 86_400_000L
          "सप्ताह", "हफ्ता", "हफ्ते" -> 7L * 86_400_000L
          "महीना", "महीने" -> 30L * 86_400_000L
          "साल", "वर्ष" -> 365L * 86_400_000L
          else -> return@let
        }
      return (nowMs - amount * unitMs).coerceAtLeast(1L)
    }

    parseAbsoluteDateWithRollover(trimmed, today)?.let { date ->
      return date.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }
    return null
  }

  fun formatSmartEpisodeDate(
    rawDate: String?,
    timestampMs: Long? = null,
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
  ): String {
    val parsedFromTimestamp =
      timestampMs
        ?.takeIf { it > 0L }
        ?.let { runCatching { Instant.ofEpochMilli(it).atZone(zoneId).toLocalDate() }.getOrNull() }

    val parsed = parsedFromTimestamp ?: parseLocalDate(rawDate, today, zoneId)
    if (parsed != null) {
      return when {
        parsed == today -> "Today"
        parsed == today.minusDays(1) -> "Yesterday"
        parsed.year == today.year -> parsed.format(SMART_CURRENT_YEAR_FMT)
        else -> parsed.format(SMART_FULL_DATE_FMT)
      }
    }
    return stripPrefixes(rawDate).orEmpty()
  }

  private fun stripPrefixes(rawDate: String?): String? {
    var text = rawDate?.trim()?.takeIf { it.isNotBlank() } ?: return null
    while (true) {
      val stripped = PREFIX_CLEAN_REGEX.replaceFirst(text, "").trim()
      if (stripped == text) break
      text = stripped
    }
    return text.takeIf { it.isNotBlank() }
  }

  private fun parseLocalDate(
    rawDate: String?,
    today: LocalDate,
    zoneId: ZoneId,
  ): LocalDate? {
    val trimmed = stripPrefixes(rawDate) ?: return null

    if (ISO_DATE_ONLY_REGEX.matches(trimmed)) {
      runCatching { return LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE) }
    }
    if (ISO_DATE_TIME_REGEX.matches(trimmed)) {
      runCatching {
        return OffsetDateTime.parse(trimmed).atZoneSameInstant(zoneId).toLocalDate()
      }
      runCatching {
        return Instant.parse(trimmed).atZone(zoneId).toLocalDate()
      }
    }
    runCatching {
      return ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME)
        .withZoneSameInstant(zoneId)
        .toLocalDate()
    }

    parseAbsoluteDateWithRollover(trimmed, today)?.let { return it }

    val lower = trimmed.lowercase(Locale.ENGLISH)
    when {
      lower == "today" || lower == "आज" || lower.contains("just now") -> return today
      lower == "yesterday" || lower == "कल" -> return today.minusDays(1)
    }

    RELATIVE_EN_REGEX.find(lower)?.let { rel ->
      val amount = rel.groupValues[1].toLongOrNull() ?: return@let
      return when (rel.groupValues[2].lowercase(Locale.ENGLISH)) {
        "s", "sec", "secs", "second", "seconds",
        "m", "min", "mins", "minute", "minutes",
        "h", "hr", "hrs", "hour", "hours" -> today
        "d", "day", "days" -> today.minusDays(amount)
        "w", "wk", "wks", "week", "weeks" -> today.minusWeeks(amount)
        "mo", "mos", "month", "months" -> today.minusMonths(amount)
        "y", "yr", "yrs", "year", "years" -> today.minusYears(amount)
        else -> null
      }
    }

    RELATIVE_HI_REGEX.find(trimmed)?.let { rel ->
      val amount = rel.groupValues[1].toLongOrNull() ?: return@let
      return when (rel.groupValues[2]) {
        "सेकंड", "मिनट", "घंटा", "घंटे" -> today
        "दिन" -> today.minusDays(amount)
        "सप्ताह", "हफ्ता", "हफ्ते" -> today.minusWeeks(amount)
        "महीना", "महीने" -> today.minusMonths(amount)
        "साल", "वर्ष" -> today.minusYears(amount)
        else -> null
      }
    }

    return null
  }

  private fun parseAbsoluteDateWithRollover(trimmed: String, today: LocalDate): LocalDate? {
    for (fmt in EXTRA_DATE_FORMATTERS) {
      runCatching { return LocalDate.parse(trimmed, fmt) }
    }
    for (fmt in SHORT_MONTH_DAY_FORMATTERS) {
      val md = runCatching { MonthDay.parse(trimmed, fmt) }.getOrNull()
      if (md != null) {
        val candidate = runCatching { md.atYear(today.year) }.getOrNull() ?: continue
        // Roll backward across calendar year boundaries (e.g. "28 Dec" viewed on 5 Jan -> last year).
        return if (candidate.isAfter(today)) candidate.minusYears(1) else candidate
      }
    }
    return null
  }
}
