package echo.music.iad1tya.podcast

import java.util.Locale

enum class PurityVerdict {
  CLEAN_PODCAST,
  REJECT_STUDY_HACK,
  REJECT_MOTIVATION_HUSTLE,
  REJECT_GAMING_ROAST_VLOG,
  REJECT_MUSIC_OR_SHORTS,
  REJECT_KIDS_CLUTTER,
  REJECT_CLICKBAIT_FORMAT,
}

data class PurityEvaluation(
  val verdict: PurityVerdict,
  val languageHint: String = "mixed",
  val isClean: Boolean = verdict == PurityVerdict.CLEAN_PODCAST,
  val reason: String = "",
)

/**
 * Lightweight, unit-testable discovery purity firewall ported from `osho-player`.
 *
 * Design principles:
 * - Runs **strictly on discovery / related feeds** — NEVER blocks channels the user follows.
 * - Evaluates video **title + description** rather than penalizing serious creators by handle alone
 *   (e.g. `@SyllabuswithRohit` covering books/philosophy is rescued when the episode itself is clean).
 * - Filters out Shorts (< 6 min), music/jukebox clips, exam/study-hack clickbait (`ICSE Class 10`,
 *   `NCERT`, `UPSC strategy`), hustle/alpha clickbait, roasts/vlogs/dating clickbait, and kids clutter.
 */
object SpokenContentPurityGate {

  const val MIN_SPOKEN_SEC = 360 // 6 minutes
  const val LANG_BOTH = "both"
  const val LANG_HINDI = "hindi"
  const val LANG_ENGLISH = "english"
  const val LANG_MIXED = "mixed"

  private val MUSIC_TERMS =
    listOf(
      "official music video",
      "official video",
      "full song",
      "lyrical video",
      "lyrics video",
      "video song",
      "audio song",
      "remix",
      "lofi",
      "lo-fi",
      "mashup",
      "jukebox",
      "unplugged song",
      "cover song",
      "karaoke",
      "dj mix",
      "bass boosted",
      "8d audio",
      "bhajan song",
      "aarti song",
      "full video 4k",
      "4k video",
    )

  private val MUSIC_LABEL_TERMS =
    listOf(
      "t-series",
      "tseries",
      "zee music",
      "sony music",
      "yrf",
      "yash raj",
      "tips official",
      "saregama",
      "speed records",
      "white hill music",
      "times music",
      "shemaroo filmi",
      "vevo",
      "- topic",
      "coke studio",
      "desi music factory",
      "set india",
      "sony liv",
      "colors tv",
      "star plus",
      "zee tv",
      "indian idol",
      "sa re ga ma pa",
      "superstar singer",
    )

  private val STUDY_HACK_PATTERNS =
    listOf(
      "how to study",
      "study for exam",
      "study for exams",
      "failure to topper",
      "become a topper",
      "topper routine",
      "topper strategy",
      "topper timetable",
      "exam strategy",
      "exam motivation",
      "exam tips",
      "board exam",
      "icse class",
      "cbse class",
      "class 10",
      "class 12",
      "class 11",
      "class 9",
      "12th board",
      "10th board",
      "crack jee",
      "crack neet",
      "crack upsc",
      "crack ssc",
      "crack cat",
      "upsc prelims strategy",
      "upsc mains strategy",
      "upsc strategy",
      "jee mains",
      "jee advanced",
      "neet 202",
      "ssc cgl",
      "ncert chapter",
      "one shot revision",
      "complete syllabus in",
      "full syllabus in",
      "mock test",
      "previous year question",
      "score 99",
      "score 95%",
      "99 percentile",
      "study timetable",
      "night before exam",
      "pass exam without studying",
      "backbenchers to topper",
      "study with me",
      "exam preparation",
    ).map { Regex("\\b${Regex.escape(it)}") }

  private val MOTIVATION_HUSTLE_PHRASES =
    listOf(
      "fearless audiobook",
      "millionaire mindset",
      "billionaire routine",
      "sigma male",
      "alpha male",
      "dark psychology",
      "manipulation technique",
      "psychological tricks to",
      "seduction",
      "high value man",
      "wake up at 4am",
      "4am morning routine",
      "10x your",
      "get rich fast",
      "passive income trick",
      "dropshipping",
      "affiliate marketing",
      "attitude status",
      "motivational status",
      "powerful motivational speech",
      "greatest motivational",
      "andrew tate",
      "david goggins edit",
      "hindi motivation speech",
      "zindagi badal dega",
      "aag laga dega",
    )

  private val CLICKBAIT_FORMAT_PHRASES =
    listOf(
      "divorce in 10 days",
      "flirting beyond",
      "livestream sale",
      "book summary in 10",
      "book summary in 5",
      "animated summary",
      "text to speech",
      "ai voice",
      "ai audiobook",
      "kinky history",
      "no f*ckin",
      "no fuckin",
      "prank call",
      "caught on camera",
      "gone wrong",
      "18+ only",
      "dirty secrets",
      "exposed!",
    )

  private val GAMING_ROAST_VLOG_REGEXES =
    listOf(
      "gameplay",
      "walkthrough",
      "playthrough",
      "valorant",
      "bgmi",
      "pubg",
      "free fire",
      "minecraft",
      "fortnite",
      "roblox",
      "esports",
      "roasting",
      "daily vlog",
      "my vlog",
      "family vlog",
      "unboxing",
      "giveaway",
      "mrbeast",
      "bigg boss",
      "bollywood gossip",
      "meme review",
      "#shorts",
      "shorts",
    ).map { Regex("\\b${Regex.escape(it)}\\b") }

  private val KIDS_TERMS =
    listOf(
      "trs kids",
      "kids podcast",
      "for kids",
      "bedtime story for kids",
      "fairy tales",
      "moral stories for kids",
      "nursery rhymes",
      "cartoon",
      "chhota bheem",
      "peppa pig",
      "kids episodes",
    )

  private val HINDI_ROMAN_MARKERS =
    listOf(
      " hai", " hain", " kya", " kaise", " kyu", " kyon", " aur ", " par ", " mein ",
      " ke ", " ki ", " ka ", " ko ", " se ", " ne ", " baat", " duniya", " zindagi",
      " sach", " kahani", " hindi", " bharat", " desh", " samaj", " itihas", " sanskrit",
      " adhyatm", " jeevan", " manushya", " samay", " vichar",
    )

  private val DEVANAGARI_REGEX = Regex("[\\u0900-\\u097F]")

  /** Evaluates a single podcast/long-form video episode for discovery feeds. */
  fun evaluateEpisode(
    title: String,
    description: String = "",
    durationSec: Int? = null,
    isFollowedChannel: Boolean = false,
    channelName: String = "",
  ): PurityEvaluation {
    val lang = detectLanguageHint("$title $description")
    if (isFollowedChannel) {
      return PurityEvaluation(PurityVerdict.CLEAN_PODCAST, languageHint = lang, reason = "followed")
    }

    val cleanTitle = title.trim()
    if (cleanTitle.isBlank()) {
      return PurityEvaluation(PurityVerdict.REJECT_CLICKBAIT_FORMAT, lang, reason = "empty_title")
    }

    val channelLower = channelName.trim().lowercase(Locale.ROOT)
    if (channelLower.isNotBlank() && MUSIC_LABEL_TERMS.any { channelLower.contains(it) }) {
      return PurityEvaluation(PurityVerdict.REJECT_MUSIC_OR_SHORTS, lang, reason = "music_label")
    }

    // Reject shorts & tiny clips when duration is known
    if (durationSec != null && durationSec in 1 until MIN_SPOKEN_SEC) {
      return PurityEvaluation(PurityVerdict.REJECT_MUSIC_OR_SHORTS, lang, reason = "short_duration")
    }

    val haystack = "${cleanTitle.lowercase(Locale.ROOT)} ${description.take(400).lowercase(Locale.ROOT)}"
    val titleLower = cleanTitle.lowercase(Locale.ROOT)

    if (MUSIC_TERMS.any { titleLower.contains(it) }) {
      return PurityEvaluation(PurityVerdict.REJECT_MUSIC_OR_SHORTS, lang, reason = "music_clip")
    }
    if (KIDS_TERMS.any { haystack.contains(it) }) {
      return PurityEvaluation(PurityVerdict.REJECT_KIDS_CLUTTER, lang, reason = "kids_clutter")
    }
    if (STUDY_HACK_PATTERNS.any { it.containsMatchIn(titleLower) }) {
      return PurityEvaluation(PurityVerdict.REJECT_STUDY_HACK, lang, reason = "study_hack")
    }
    if (CLICKBAIT_FORMAT_PHRASES.any { haystack.contains(it) }) {
      return PurityEvaluation(PurityVerdict.REJECT_CLICKBAIT_FORMAT, lang, reason = "clickbait")
    }
    if (MOTIVATION_HUSTLE_PHRASES.any { titleLower.contains(it) }) {
      return PurityEvaluation(PurityVerdict.REJECT_MOTIVATION_HUSTLE, lang, reason = "hustle")
    }
    if (GAMING_ROAST_VLOG_REGEXES.any { it.containsMatchIn(titleLower) }) {
      return PurityEvaluation(PurityVerdict.REJECT_GAMING_ROAST_VLOG, lang, reason = "gaming_roast_vlog")
    }

    return PurityEvaluation(PurityVerdict.CLEAN_PODCAST, languageHint = lang, reason = "clean")
  }

  /** Evaluates a show/channel card shown in `ChoosePodcastsScreen` discovery grids. */
  fun isCleanPodcastShow(title: String, subtitle: String = ""): Boolean {
    val combined = "${title.lowercase(Locale.ROOT)} ${subtitle.lowercase(Locale.ROOT)}".trim()
    if (combined.isBlank()) return false
    if (KIDS_TERMS.any { combined.contains(it) }) return false
    if (CLICKBAIT_FORMAT_PHRASES.any { combined.contains(it) }) return false
    if (STUDY_HACK_PATTERNS.any { it.containsMatchIn(title.lowercase(Locale.ROOT)) }) return false
    if (GAMING_ROAST_VLOG_REGEXES.any { it.containsMatchIn(title.lowercase(Locale.ROOT)) }) return false
    if (MUSIC_TERMS.any { title.lowercase(Locale.ROOT).contains(it) }) return false
    return true
  }

  /** Lightweight language hint for `Both · Hindi · English` filtering (`hindi` / `english` / `mixed`). */
  fun detectLanguageHint(text: String): String {
    if (text.isBlank()) return LANG_MIXED
    if (DEVANAGARI_REGEX.containsMatchIn(text)) return LANG_HINDI
    val padded = " ${text.lowercase(Locale.ROOT)} "
    val hindiHits = HINDI_ROMAN_MARKERS.count { padded.contains(it) }
    return when {
      hindiHits >= 2 -> LANG_HINDI
      hindiHits == 1 -> LANG_MIXED
      text.any { it.isLetter() && it.code < 128 } -> LANG_ENGLISH
      else -> LANG_MIXED
    }
  }

  /** Returns true if an item's detected language hint matches the user's selected preference. */
  fun matchesLanguagePreference(itemLanguageHint: String, preferredLanguage: String): Boolean {
    val pref = preferredLanguage.lowercase(Locale.ROOT)
    if (pref == LANG_BOTH || pref.isBlank()) return true
    val item = itemLanguageHint.lowercase(Locale.ROOT)
    if (item == LANG_MIXED || item.isBlank()) return true
    return item == pref
  }

  /**
   * Returns true if [title], [sectionTitle], or [description] matches any user-blocked topic
   * keyword/phrase (case-insensitive substring with safe whitespace normalization).
   * Callers MUST bypass this for explicitly followed channels.
   */
  fun matchesBlockedTopics(
    title: String,
    sectionTitle: String = "",
    description: String = "",
    blockedTopics: Set<String>,
  ): Boolean {
    if (blockedTopics.isEmpty()) return false
    val combined =
      "$title $sectionTitle ${description.take(240)}"
        .lowercase(Locale.ROOT)
        .replace(Regex("\\s+"), " ")
        .trim()
    if (combined.isEmpty()) return false
    return blockedTopics.any { rawTopic ->
      val topic = rawTopic.trim().lowercase(Locale.ROOT)
      if (topic.isEmpty()) return@any false
      if (topic.contains(" ")) {
        combined.contains(topic)
      } else {
        Regex("\\b${Regex.escape(topic)}\\b").containsMatchIn(combined)
      }
    }
  }
}
