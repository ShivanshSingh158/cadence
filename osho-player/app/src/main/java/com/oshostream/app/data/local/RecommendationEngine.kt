package com.oshostream.app.data.local

import androidx.compose.runtime.Immutable
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.EpisodeHeatmapPoint
import com.oshostream.app.data.model.YouTubePodcastCategoryChip
import com.oshostream.app.data.model.YouTubePodcastShelf
import com.oshostream.app.data.model.toEditorialSentenceCase
import com.oshostream.app.data.remote.OshoWorldClient
import com.oshostream.app.data.remote.PodcastRssClient
import com.oshostream.app.data.remote.YouTubeSpokenClient
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
@Immutable
data class LecturePreviewCard(
  val episode: DiscourseEpisode,
  val synopsis: String,
  val previewStartMs: Long,
  val previewDurationMs: Long = 45_000L,
  val reasonTag: String,
)

@Serializable
@Immutable
data class ListeningStats(
  val totalMinutes: Long = 0L,
  val streakDays: Int = 0,
  val completedTalks: Int = 0,
  val dailyMinutes7d: List<Int> = List(7) { 0 },
)

@Serializable
@Immutable
data class MadeForYouMix(
  val id: String,
  val title: String,
  val subtitle: String,
  val badge: String,
  val seriesList: List<DiscourseSeries> = emptyList(),
  val imageUrl: String? = null,
)

@Serializable
@Immutable
data class AttentionProfile(
  val globalAttentionMedianMs: Long = 1_800_000L, // 30m default baseline
  val p75AttentionMs: Long = 3_300_000L, // 55m p75 baseline
  val contextualMedianMs: Long = 1_800_000L, // active time-of-day attention
  val avgBounceDecisionMs: Long = 22_000L,
  val shortCompletionRate: Float = 0.65f,
  val mediumCompletionRate: Float = 0.55f,
  val deepCompletionRate: Float = 0.45f,
  val marathonCompletionRate: Float = 0.35f,
  val videoPreferenceRatio: Float = 0.30f,
  val nightCalmPreference: Float = 0.55f,
  val seriesLoyaltyRatio: Float = 0.50f,
  val sessionFatigueIndex: Float = 0.0f,
)

@Serializable
@Immutable
data class RoutinePlaylistSuggestion(
  val id: String,
  val badge: String,
  val title: String,
  val subtitle: String,
  val leftOffLabel: String,
  val timeBucket: Int,
  val sourceSlug: String,
  val sourceTitle: String,
  val resumeEpisode: DiscourseEpisode,
  val resumePositionMs: Long = 0L,
  val queue: List<DiscourseEpisode> = emptyList(),
  val imageUrl: String? = null,
  val primaryGenreId: String = "",
)

@Serializable
@Immutable
data class CrossSourceBridgePair(
  val id: String,
  val conceptLabel: String,
  val genreId: String,
  val oshoSeries: DiscourseSeries,
  val oshoEpisode: DiscourseEpisode?,
  val youtubeEpisode: DiscourseEpisode,
)

@Serializable
@Immutable
data class GenreChipUi(
  val genreId: String,
  val label: String,
  val score: Float = 0f,
  val preferenceMode: String = "NORMAL", // "BOOST" | "NORMAL" | "MUTE"
)

@Serializable
@Immutable
data class HomeRecommendations(
  val timeGreeting: String = "Picked for you",
  val madeForYouMixes: List<MadeForYouMix> = emptyList(),
  val previewCards: List<LecturePreviewCard> = emptyList(),
  val audiobookPicks: List<DiscourseSeries> = emptyList(),
  val hindiAudiobooks: List<DiscourseSeries> = emptyList(),
  val englishAudiobooks: List<DiscourseSeries> = emptyList(),
  val audiobookPlaylists: List<DiscourseSeries> = emptyList(),
  val channelPicks: List<DiscourseSeries> = emptyList(),
  val channelEpisodes: List<DiscourseEpisode> = emptyList(),
  val trendingPodcasts: List<DiscourseEpisode> = emptyList(),
  val standoutOshoEpisodes: List<DiscourseEpisode> = emptyList(),
  val bestOshoCollections: List<DiscourseSeries> = emptyList(),
  val becauseSeriesTitle: String? = null,
  val becauseSeries: List<DiscourseSeries> = emptyList(),
  val quickListens: List<DiscourseSeries> = emptyList(),
  val deepDives: List<DiscourseSeries> = emptyList(),
  val stats: ListeningStats = ListeningStats(),
  val hasMoreFeed: Boolean = true,
  val feedPage: Int = 1,
  val routinePlaylists: List<RoutinePlaylistSuggestion> = emptyList(),
  val crossSourceBridgePairs: List<CrossSourceBridgePair> = emptyList(),
  val exploreAdjacentItems: List<DiscourseEpisode> = emptyList(),
  val exploreAdjacentGenreTitle: String = "",
  val activeUserGenres: List<GenreChipUi> = emptyList(),
  val genreDistribution: Map<String, Float> = emptyMap(),
  val becauseReasonLabel: String = "",
  val featuredEntityName: String = "",
  val featuredEntityEpisodes: List<DiscourseEpisode> = emptyList(),
  val featuredLikeSeedTitle: String = "",
  val featuredLikeMix: MadeForYouMix? = null,
  val youtubeDiscourses: List<DiscourseEpisode> = emptyList(),
  val discourseChannels: List<DiscourseSeries> = emptyList(),
  val discoveredShows: List<DiscourseSeries> = emptyList(),
  val timeBucket: Int = 1,
  val attentionMedianMs: Long = 1_800_000L,
  val hindiRatio: Float = 0.5f,
  val preferredThemes: List<String> = emptyList(),
  val bouncedCreatorKeys: Set<String> = emptySet(),
  val fatiguedHeroSlugs: Set<String> = emptySet(),
  val recentHeroSlugs: Set<String> = emptySet(),
  val windowEpoch12h: Long = 0L,
  val watchVsListenRatio: Float = 0.40f,
  val creatorBanditAlphaBeta: Map<String, Pair<Float, Float>> = emptyMap(),
  val podcastCategories: List<YouTubePodcastCategoryChip> = emptyList(),
  val podcastShelves: List<YouTubePodcastShelf> = emptyList(),
  val personalYouTubeFeed: List<DiscourseEpisode> = emptyList(),
  val personalYouTubeChips: List<com.oshostream.app.data.model.YouTubeHomeChip> = emptyList(),
  val activeYouTubeHomeChipId: String = "all",
  val isPersonalYouTubeFeedActive: Boolean = false,
  val ytmPodcastShows: List<DiscourseSeries> = emptyList(),
  val cacheSchemaVersion: Int = 1,
  val refreshGeneration: Int = 0,
)

@Immutable
data class MasterTheme(
  val id: String,
  val title: String,
  val subtitle: String,
  val queryKeyword: String,
)

data class UnifiedThemeDef(
  val id: String,
  val oshoKeywords: List<String>,
  val youtubeKeywords: List<String>,
  val searchSeedQuery: String,
  val audiobookHint: String,
  val preferredTimeBuckets: Set<Int>,
)

data class UnifiedInterestProfile(
  val themeScores: Map<String, Float>,
  val normalizedThemes: Map<String, Float>,
  val topThemes: List<String>,
  val hindiRatio: Float,
  val recentSearchQueries: List<String>,
  val dislikedCreators: Set<String>,
  val preferredSeriesLength: Double,
  val timeBucket: Int,
  val sessionThemes: Map<String, Float> = emptyMap(),
  val creatorScores: Map<String, Float> = emptyMap(),
  val attentionProfile: AttentionProfile = AttentionProfile(),
  val skippedSlugsRecent: Set<String> = emptySet(),
  val engagedPlaysCount: Int = 0,
  val outputRoute: String = "speaker",
  val entityScores: Map<String, Float> = emptyMap(),
  val genrePreferenceWeights: Map<String, Float> = emptyMap(),
  val genrePreferenceModes: Map<String, String> = emptyMap(),
  val curiosityIndex: Float = 0.22f,
  val cooledDownCreators: Set<String> = emptySet(),
  val sessionSoftSkippedKeys: Set<String> = emptySet(),
  val followedCreatorNorms: Set<String> = emptySet(),
  val transitionTargets: Map<String, Float> = emptyMap(),
  val channelGenrePriors: Map<String, String> = emptyMap(),
)

/**
 * Pure, framework-free recommendation math & Sticky Lifecycle brain:
 * - 14 cross-source conceptual themes bridging Osho discourses <-> YouTube podcasts/books
 * - 14-day exponential decay + <45s early bounce penalties + 7-day search decay
 * - Sticky 4-5 session anchor boosts + 7-day cooldown fatigue damping
 * - Maximal Marginal Relevance (MMR) creator/series-family cap (max 2 per shelf)
 */
object RecommendationScoringBrain {
  const val STICKY_MAX_IMPRESSIONS = 2
  const val COOLDOWN_MS = 7L * 24L * 60L * 60L * 1000L
  const val DECAY_HALF_LIFE_DAYS = 14.0
  const val SEARCH_DECAY_DAYS = 7.0
  const val EARLY_SKIP_THRESHOLD_MS = 45_000L
  const val DEEP_LISTEN_THRESHOLD_MS = 600_000L // 10 min
  const val MIN_SPOKEN_RELATED_DURATION_MS = 420_000L // 7 min minimum for Related / Podcast picks

  private val NOISE_WORD_PATTERNS =
    listOf(
        "gta",
        "gaming",
        "gameplay",
        "prank",
        "reaction",
        "vlog",
        "giveaway",
        "challenge",
        "mrbeast",
        "minecraft",
        "fortnite",
        "roblox",
        "pubg",
        "bgmi",
        "unboxing",
        "roast",
        "meme",
        "shorts",
      )
      .map { kw -> Regex("\\b${Regex.escape(kw)}\\b") }

  fun isSpokenContentNoise(title: String, uploader: String = "", durationMs: Long = 0L): Boolean {
    val eval =
      SpokenContentPurityGate.evaluateTrack(
        title = title,
        uploader = uploader,
        durationMs = durationMs,
      )
    return !eval.isClean
  }

  val ALL_THEMES: List<UnifiedThemeDef> =
    listOf(
      UnifiedThemeDef(
        id = "meditation_zen",
        oshoKeywords =
          listOf(
            "zen",
            "tao",
            "dogen",
            "vigyan",
            "bhairav",
            "meditation",
            "dhyan",
            "silence",
            "dang",
            "hsin",
          ),
        youtubeKeywords =
          listOf(
            "meditation",
            "mindfulness",
            "sleep science",
            "breathwork",
            "consciousness",
            "stillness",
          ),
        searchSeedQuery = "meditation mindfulness consciousness",
        audiobookHint = "mindfulness meditation presence",
        preferredTimeBuckets = setOf(2, 0),
      ),
      UnifiedThemeDef(
        id = "vedanta_gita",
        oshoKeywords =
          listOf(
            "geeta",
            "gita",
            "ashtavakra",
            "upanishad",
            "kaivalya",
            "adhyatam",
            "veda",
            "sarvasar",
            "isha",
            "katha",
          ),
        youtubeKeywords =
          listOf(
            "vedanta",
            "acharya prashant",
            "sarvapriyananda",
            "advaita",
            "bhagavad gita",
            "upanishad",
          ),
        searchSeedQuery = "vedanta advaita philosophy",
        audiobookHint = "bhagavad gita vedanta philosophy",
        preferredTimeBuckets = setOf(0, 1),
      ),
      UnifiedThemeDef(
        id = "buddha_dharma",
        oshoKeywords =
          listOf("buddha", "dhammo", "dhammapada", "heart sutra", "diamond sutra", "bodhidharma"),
        youtubeKeywords =
          listOf("buddhism", "vipassana", "thich nhat hanh", "siddhartha", "zen stories"),
        searchSeedQuery = "buddhism vipassana siddhartha",
        audiobookHint = "siddhartha buddhism dharma",
        preferredTimeBuckets = setOf(2),
      ),
      UnifiedThemeDef(
        id = "mystics_devotion",
        oshoKeywords =
          listOf(
            "kabir",
            "meera",
            "nanak",
            "sufi",
            "farid",
            "ek omkar",
            "bhakti",
            "baul",
            "dadu",
            "sahajo",
            "daya",
          ),
        youtubeKeywords = listOf("rumi", "sufi", "kabir", "bhakti", "spiritual poetry", "mystic"),
        searchSeedQuery = "sufi rumi kabir poetry philosophy",
        audiobookHint = "rumi kabir mystic poetry",
        preferredTimeBuckets = setOf(2),
      ),
      UnifiedThemeDef(
        id = "krishna_tantra",
        oshoKeywords =
          listOf("krishna", "sambhog", "tantra", "alpha", "omega", "love", "ecstasy", "smriti"),
        youtubeKeywords =
          listOf("krishna philosophy", "relationships", "jung shadow", "inner freedom"),
        searchSeedQuery = "carl jung shadow inner freedom",
        audiobookHint = "carl jung depth psychology relationships",
        preferredTimeBuckets = setOf(2, 1),
      ),
      UnifiedThemeDef(
        id = "psychology_mind",
        oshoKeywords =
          listOf("psychology", "esoteric", "awareness", "mind", "courage", "creativity", "ego"),
        youtubeKeywords =
          listOf(
            "psychology",
            "carl jung",
            "human behavior",
            "therapy",
            "trauma",
            "neuroscience",
          ),
        searchSeedQuery = "human psychology carl jung neuroscience",
        audiobookHint = "psychology carl jung mindset",
        preferredTimeBuckets = setOf(0, 1),
      ),
      UnifiedThemeDef(
        id = "stoic_philosophy",
        oshoKeywords =
          listOf("paradox", "freedom", "rebellion", "solitude", "death", "art of dying", "rebel"),
        youtubeKeywords =
          listOf(
            "stoicism",
            "marcus aurelius",
            "seneca",
            "philosophy podcast",
            "existentialism",
            "viktor frankl",
          ),
        searchSeedQuery = "stoicism marcus aurelius philosophy",
        audiobookHint = "marcus aurelius meditations stoicism",
        preferredTimeBuckets = setOf(0, 2),
      ),
      UnifiedThemeDef(
        id = "india_society_geopolitics",
        oshoKeywords = listOf("bharat", "india", "mahatma", "society", "education", "revolution"),
        youtubeKeywords =
          listOf(
            "think school",
            "syllabus with rohit",
            "geopolitics",
            "indian history",
            "economy",
            "upsc",
          ),
        searchSeedQuery = "indian geopolitics history economy",
        audiobookHint = "chanakya niti indian history",
        preferredTimeBuckets = setOf(1, 0),
      ),
      UnifiedThemeDef(
        id = "founders_biographies",
        oshoKeywords =
          listOf("autobiography", "glimpses", "books i have loved", "story", "golden childhood"),
        youtubeKeywords =
          listOf(
            "founders",
            "nikhil kamath",
            "raj shamani",
            "biography",
            "beerbiceps",
            "entrepreneur",
          ),
        searchSeedQuery = "founders biography long interview",
        audiobookHint = "autobiography biography classic",
        preferredTimeBuckets = setOf(1, 0),
      ),
      UnifiedThemeDef(
        id = "self_mastery_habits",
        oshoKeywords = listOf("transformation", "discipline", "work", "joy", "living", "vivek"),
        youtubeKeywords =
          listOf(
            "atomic habits",
            "hum jeetenge",
            "deep work",
            "mindset",
            "chanakya",
            "vivekananda",
          ),
        searchSeedQuery = "swami vivekananda self mastery habits",
        audiobookHint = "atomic habits swami vivekananda",
        preferredTimeBuckets = setOf(0, 1),
      ),
      UnifiedThemeDef(
        id = "science_cosmos",
        oshoKeywords = listOf("existence", "beyond", "science", "mystery"),
        youtubeKeywords =
          listOf(
            "science explainer",
            "physics",
            "cosmos",
            "astronomy",
            "artificial intelligence",
            "ai",
          ),
        searchSeedQuery = "physics cosmos science podcast",
        audiobookHint = "cosmos science philosophy physics",
        preferredTimeBuckets = setOf(1, 2),
      ),
      UnifiedThemeDef(
        id = "finance_decision",
        oshoKeywords = listOf("greed", "fear", "wealth", "inner riches"),
        youtubeKeywords =
          listOf(
            "psychology of money",
            "rich dad",
            "behavioral economics",
            "naval ravikant",
            "morgan housel",
          ),
        searchSeedQuery = "naval ravikant psychology of money wisdom",
        audiobookHint = "psychology of money naval",
        preferredTimeBuckets = setOf(0, 1),
      ),
      UnifiedThemeDef(
        id = "classic_literature",
        oshoKeywords =
          listOf("kahlil gibran", "dostoevsky", "poets", "zarathustra", "prophet", "nietzsche"),
        youtubeKeywords =
          listOf(
            "greatest audiobooks",
            "premchand",
            "hesse",
            "literature",
            "storytelling",
            "dostoevsky",
          ),
        searchSeedQuery = "greatest audiobooks dostoevsky premchand",
        audiobookHint = "kahlil gibran dostoevsky literature",
        preferredTimeBuckets = setOf(2),
      ),
      UnifiedThemeDef(
        id = "short_reflections",
        oshoKeywords = listOf("sutras", "highlights", "wisdom", "seeds"),
        youtubeKeywords = listOf("essays", "philosophical", "perspective", "reflection"),
        searchSeedQuery = "philosophy reflection essay podcast",
        audiobookHint = "classic wisdom short philosophy",
        preferredTimeBuckets = setOf(1),
      ),
      UnifiedThemeDef(
        id = "modern_wisdom_longform",
        oshoKeywords = listOf("dialogue", "discourse", "inquiry", "questions"),
        youtubeKeywords =
          listOf("long form interview", "deep conversation", "wisdom podcast", "ideas podcast"),
        searchSeedQuery = "long form interview philosophy ideas podcast",
        audiobookHint = "thoughtful conversation essays philosophy",
        preferredTimeBuckets = setOf(1, 2),
      ),
      UnifiedThemeDef(
        id = "ancient_history_civilization",
        oshoKeywords = listOf("india", "gautam", "mahavira", "lao tzu", "upnishad", "history"),
        youtubeKeywords =
          listOf(
            "world history",
            "ancient history",
            "vedic",
            "civilization podcast",
            "archaeology",
          ),
        searchSeedQuery = "ancient civilizations history documentary podcast",
        audiobookHint = "ancient history civilization classic audiobook",
        preferredTimeBuckets = setOf(1, 2),
      ),
      UnifiedThemeDef(
        id = "neuroscience_focus",
        oshoKeywords = listOf("brain", "mind", "sleep", "breath", "body"),
        youtubeKeywords =
          listOf(
            "neuroscience",
            "brain science",
            "circadian",
            "dopamine",
            "deep focus",
            "cognition",
          ),
        searchSeedQuery = "neuroscience brain focus sleep podcast",
        audiobookHint = "neuroscience focus psychology audiobook",
        preferredTimeBuckets = setOf(0, 1),
      ),
    )

  private val themeById = ALL_THEMES.associateBy { it.id }
  private val CLEAN_CREATOR_NOISE_REGEX = Regex("[^a-z0-9\\u0900-\\u097f]")
  private val GENERIC_SERIES_LABELS =
    setOf(
      "talk",
      "audiobook",
      "podcast",
      "podcast channel",
      "youtube spoken",
      "trending podcast",
      "related spoken",
      "episode",
      "spoken talk",
      "cadence",
      "speaker",
    )
  private val themeKeywordRegexes: Map<String, Regex> by lazy {
    ALL_THEMES.flatMap { it.oshoKeywords + it.youtubeKeywords }
      .distinct()
      .filter { kw -> kw.length <= 6 && kw.all { ch -> ch.isLetterOrDigit() || ch == ' ' } }
      .associateWith { kw -> Regex("\\b${Regex.escape(kw.lowercase())}\\b") }
  }

  fun normalizeCreatorId(raw: String?): String {
    val clean =
      raw
        .orEmpty()
        .trim()
        .removePrefix("ytch:")
        .removePrefix("@")
        .substringBefore(" • ")
        .lowercase()
    if (clean in GENERIC_SERIES_LABELS) return ""
    return clean.replace(CLEAN_CREATOR_NOISE_REGEX, "").take(48)
  }

  fun resolveCanonicalCreator(ep: DiscourseEpisode): String {
    val candidates =
      listOf(
        ep.creatorHandle,
        ep.seriesSlug.takeIf { it.startsWith("ytch:") }?.removePrefix("ytch:"),
        ep.language.takeIf { it.startsWith("@") || it.startsWith("UC") },
        ep.seriesTitle,
        ep.seriesSlug.takeIf { !it.startsWith("ytv:") && !it.startsWith("ytc_ep:") },
      )
    for (c in candidates) {
      val n = normalizeCreatorId(c)
      if (n.isNotBlank()) return n
    }
    return ""
  }

  fun isSameCreatorEpisode(current: DiscourseEpisode, cand: DiscourseEpisode): Boolean {
    val curHandle =
      current.creatorHandle.ifBlank {
        current.seriesSlug.takeIf { it.startsWith("ytch:") }?.removePrefix("ytch:")
          ?: current.language.takeIf { it.startsWith("@") || it.startsWith("UC") }
          ?: ""
      }
    val candHandle =
      cand.creatorHandle.ifBlank {
        cand.seriesSlug.takeIf { it.startsWith("ytch:") }?.removePrefix("ytch:")
          ?: cand.language.takeIf { it.startsWith("@") || it.startsWith("UC") }
          ?: ""
      }
    val h1 = normalizeCreatorId(curHandle)
    val h2 = normalizeCreatorId(candHandle)
    if (h1.isNotBlank() && h2.isNotBlank() && h1 == h2) return true

    if (
      current.seriesSlug.isNotBlank() &&
        !current.seriesSlug.startsWith("ytv:") &&
        current.seriesSlug == cand.seriesSlug
    ) {
      return true
    }

    val t1 = normalizeCreatorId(current.seriesTitle)
    val t2 = normalizeCreatorId(cand.seriesTitle)
    if (
      t1.length >= 4 &&
        t2.length >= 4 &&
        (t1 == t2 || (t1.length >= 6 && t2.contains(t1)) || (t2.length >= 6 && t1.contains(t2)))
    ) {
      return true
    }
    if (h1.length >= 4 && t2.length >= 4 && (h1 == t2 || t2.contains(h1) || h1.contains(t2)))
      return true
    if (h2.length >= 4 && t1.length >= 4 && (h2 == t1 || t1.contains(h2) || h2.contains(t1)))
      return true
    return false
  }

  fun bucketForHour(hour: Int): Int =
    when (hour) {
      in 5..11 -> 0 // Morning
      in 12..17 -> 1 // Afternoon
      else -> 2 // Evening / Night
    }

  /**
   * Picks the core Most-Replayed moment inside 12%..85% of duration (avoiding sponsor intro &
   * outro) so LecturePreviewCards open directly on the highest-insight passage.
   */
  fun pickHeatmapPeakPreviewStartMs(markers: List<EpisodeHeatmapPoint>, durationMs: Long): Long {
    if (markers.isNotEmpty() && durationMs > 120_000L) {
      val minMs = (durationMs * 0.12).toLong()
      val maxMs = (durationMs * 0.85).toLong()
      val best = markers.filter { it.startMs in minMs..maxMs }.maxByOrNull { it.intensity }
      if (best != null && best.intensity >= 0.40f) {
        return (best.startMs - 4_000L).coerceAtLeast(minMs)
      }
    }
    return if (durationMs > 300_000L) 150_000L else 20_000L
  }

  fun detectThemes(text: String, episodeCount: Int = 0): List<String> {
    val lower = text.lowercase()
    val matched = LinkedHashSet<String>()
    fun containsKeyword(kw: String): Boolean {
      val kLow = kw.lowercase()
      val rx = themeKeywordRegexes[kw]
      return if (rx != null) rx.containsMatchIn(lower) else lower.contains(kLow)
    }
    for (theme in ALL_THEMES) {
      if (
        theme.oshoKeywords.any(::containsKeyword) || theme.youtubeKeywords.any(::containsKeyword)
      ) {
        matched.add(theme.id)
        OshoGenreTaxonomy.LEGACY_THEME_TO_L2[theme.id]?.let { matched.add(it) }
      }
    }
    val rich = OshoGenreClassifier.classify(title = text, episodeCount = episodeCount)
    matched.addAll(rich.orderedSubGenres)
    if (episodeCount in 1..12) {
      matched.add("short_reflections")
      matched.add("short_daily_wisdom")
    }
    return matched.toList()
  }

  fun detectGenreIdsOnly(
    title: String,
    tags: List<String> = emptyList(),
    youtubeCategory: String = "",
    description: String = "",
    creatorName: String = "",
    episodeCount: Int = 0,
  ): GenreClassificationResult =
    OshoGenreClassifier.classify(
      title = title,
      tags = tags,
      youtubeCategory = youtubeCategory,
      description = description,
      creatorName = creatorName,
      episodeCount = episodeCount,
    )

  fun computeAttentionProfile(
    events: List<ListeningEventEntity>,
    progressList: List<PlaybackProgressEntity>,
    timeBucket: Int,
    nowMs: Long = System.currentTimeMillis(),
    onboardingAttentionMs: Long = 0L,
    activeOutputRoute: String = "speaker",
  ): AttentionProfile {
    val sortedEvents = events.sortedByDescending { it.recordedAt }
    val engagedDurations =
      sortedEvents
        .filter { it.signalType != "SKIP_INSTANT" && it.listenedMs >= 10_000L }
        .map { (it.listenedMs * it.playbackSpeed.coerceIn(0.75f, 2.5f)).toLong() }
        .ifEmpty { progressList.filter { it.positionMs >= 10_000L }.map { it.positionMs } }
        .sorted()

    val defaultMedian =
      onboardingAttentionMs.takeIf { it > 0L }?.coerceIn(600_000L, 5_400_000L) ?: 1_800_000L
    val globalMedian =
      when {
        engagedDurations.size >= 3 ->
          engagedDurations[engagedDurations.size / 2].coerceIn(180_000L, 5_400_000L)
        engagedDurations.isNotEmpty() && onboardingAttentionMs > 0L -> {
          val realMedian =
            engagedDurations[engagedDurations.size / 2].coerceIn(180_000L, 5_400_000L)
          ((realMedian * 0.55) + (defaultMedian * 0.45)).toLong()
        }
        engagedDurations.isNotEmpty() ->
          engagedDurations[engagedDurations.size / 2].coerceIn(180_000L, 5_400_000L)
        else -> defaultMedian
      }
    val p75 =
      if (engagedDurations.isNotEmpty()) {
        engagedDurations[((engagedDurations.size - 1) * 0.75).toInt()].coerceIn(
          globalMedian,
          7_200_000L,
        )
      } else (globalMedian * 1.45).toLong().coerceIn(globalMedian, 7_200_000L)

    val contextDurations =
      sortedEvents
        .filter {
          it.signalType != "SKIP_INSTANT" &&
            it.listenedMs >= 10_000L &&
            (bucketForHour(it.hourOfDay) == timeBucket ||
              (!activeOutputRoute.equals("speaker", true) &&
                it.outputRoute.equals(activeOutputRoute, true)))
        }
        .map { (it.listenedMs * it.playbackSpeed.coerceIn(0.75f, 2.5f)).toLong() }
        .sorted()
    val contextualMedian =
      if (contextDurations.size >= 3) {
        ((contextDurations[contextDurations.size / 2] * 0.65) + (globalMedian * 0.35)).toLong()
      } else globalMedian

    val bounceDurations =
      sortedEvents
        .filter {
          it.signalType == "SKIP_INSTANT" ||
            it.signalType == "SKIP_EARLY" ||
            it.listenedMs in 1L..60_000L
        }
        .map { it.listenedMs.coerceAtLeast(2_000L) }
        .sorted()
    val avgBounceDecisionMs =
      if (bounceDurations.isNotEmpty()) {
        bounceDurations[bounceDurations.size / 2]
      } else 22_000L

    fun bucketCompletion(minMs: Long, maxMs: Long, fallback: Float): Float {
      val matching =
        sortedEvents.filter { it.durationMs in minMs until maxMs } +
          progressList.filter { it.durationMs in minMs until maxMs }
      if (matching.isEmpty()) return fallback
      var scoreSum = 0f
      matching.forEach { entry ->
        when (entry) {
          is ListeningEventEntity -> {
            val ratio =
              if (entry.durationMs > 0L) entry.listenedMs.toFloat() / entry.durationMs else 0f
            scoreSum +=
              if (entry.completed || ratio >= 0.80f) 1f else if (ratio >= 0.40f) 0.55f else 0.1f
          }
          is PlaybackProgressEntity -> {
            val ratio =
              if (entry.durationMs > 0L) entry.positionMs.toFloat() / entry.durationMs else 0f
            scoreSum +=
              if (entry.isCompleted || ratio >= 0.80f) 1f else if (ratio >= 0.40f) 0.55f else 0.15f
          }
        }
      }
      return (scoreSum / matching.size).coerceIn(0.15f, 1.0f)
    }

    val totalModeEvents = sortedEvents.count { it.listenedMs >= 15_000L }.coerceAtLeast(1)
    val videoEvents = sortedEvents.count { it.isVideoMode && it.listenedMs >= 15_000L }
    val videoPrefRatio =
      if (sortedEvents.isEmpty()) 0.30f
      else (videoEvents.toFloat() / totalModeEvents).coerceIn(0.10f, 0.90f)

    val nightEvents =
      sortedEvents.count { bucketForHour(it.hourOfDay) == 2 && it.listenedMs >= 60_000L }
    val nightCalmPref = (0.45f + (nightEvents.coerceAtMost(8) * 0.05f)).coerceIn(0.35f, 0.95f)

    val seriesPairs =
      sortedEvents.take(20).zipWithNext().count { (a, b) -> a.seriesSlug == b.seriesSlug }
    val seriesLoyalty =
      if (sortedEvents.size >= 4) {
        (seriesPairs.toFloat() / (sortedEvents.take(20).size - 1).coerceAtLeast(1)).coerceIn(
          0.15f,
          0.95f,
        )
      } else 0.50f

    val recentWindowMs = 90 * 60_000L
    val sessionEvents = sortedEvents.filter { (nowMs - it.recordedAt) in 0L..recentWindowMs }
    val sessionListenedMs = sessionEvents.sumOf { it.listenedMs }
    val recentSkips =
      sessionEvents.take(4).count {
        it.signalType == "SKIP_INSTANT" || it.signalType == "SKIP_EARLY"
      }
    val sessionFatigue =
      ((sessionListenedMs.toFloat() / p75.coerceAtLeast(600_000L)) * 0.55f + recentSkips * 0.22f)
        .coerceIn(0f, 1f)

    return AttentionProfile(
      globalAttentionMedianMs = globalMedian,
      p75AttentionMs = p75,
      contextualMedianMs = contextualMedian,
      avgBounceDecisionMs = avgBounceDecisionMs,
      shortCompletionRate = bucketCompletion(60_000L, 1_200_000L, 0.65f),
      mediumCompletionRate = bucketCompletion(1_200_000L, 2_700_000L, 0.55f),
      deepCompletionRate = bucketCompletion(2_700_000L, 5_400_000L, 0.45f),
      marathonCompletionRate = bucketCompletion(5_400_000L, Long.MAX_VALUE, 0.35f),
      videoPreferenceRatio = videoPrefRatio,
      nightCalmPreference = nightCalmPref,
      seriesLoyaltyRatio = seriesLoyalty,
      sessionFatigueIndex = sessionFatigue,
    )
  }

  fun computeAttentionDurationFit(durationMs: Long, attention: AttentionProfile): Float {
    if (durationMs <= 0L) return 0.55f
    val bucketScore =
      when {
        durationMs < 1_200_000L -> attention.shortCompletionRate
        durationMs < 2_700_000L -> attention.mediumCompletionRate
        durationMs < 5_400_000L -> attention.deepCompletionRate
        else -> attention.marathonCompletionRate
      }
    val targetMs =
      if (attention.sessionFatigueIndex >= 0.65f) {
        (attention.contextualMedianMs * 0.72).toLong().coerceAtLeast(600_000L)
      } else attention.contextualMedianMs
    val logRatio =
      abs(
        kotlin.math.ln(
          durationMs.coerceAtLeast(60_000L).toDouble() / targetMs.coerceAtLeast(300_000L)
        )
      )
    val gaussianFit = exp(-(logRatio * logRatio) / 1.4).toFloat()
    return (0.55f * gaussianFit + 0.45f * bucketScore).coerceIn(0.15f, 1.0f)
  }

  /**
   * Selects the standout middle-series entry episode for Osho discovery & Spotlight cards instead
   * of defaulting blindly to Episode #1 (high conceptual depth, middle index band, user theme
   * alignment, verified audio bitrate clarity, and non-bounced history).
   */
  fun selectStandoutOshoEpisode(
    series: DiscourseSeries,
    episodes: List<DiscourseEpisode>,
    profile: UnifiedInterestProfile,
    cachedAudioBySlug: Map<String, EpisodeCacheEntity> = emptyMap(),
    completedSlugs: Set<String> = emptySet(),
    inProgressEpisodeSlug: String? = null,
  ): Pair<DiscourseEpisode, String>? {
    if (inProgressEpisodeSlug != null && profile.attentionProfile.seriesLoyaltyRatio >= 0.45f) {
      val activeIdx = episodes.indexOfFirst { it.slug == inProgressEpisodeSlug }
      if (activeIdx >= 0) {
        val nextUnfinished =
          episodes.drop(activeIdx).firstOrNull {
            it.slug !in completedSlugs && it.slug !in profile.skippedSlugsRecent
          }
        if (nextUnfinished != null) {
          val talkNum =
            nextUnfinished.index.takeIf { it > 0 } ?: (episodes.indexOf(nextUnfinished) + 1)
          return nextUnfinished to "Continue Part #$talkNum"
        }
      }
    }
    val valid =
      episodes
        .filter { it.slug !in profile.skippedSlugsRecent && it.slug !in completedSlugs }
        .ifEmpty { episodes }
    if (valid.isEmpty()) return null
    val total = episodes.size.coerceAtLeast(1)

    var bestEp = valid.first()
    var bestScore = Float.NEGATIVE_INFINITY
    var bestReason = "Standout Discourse"

    for (ep in valid) {
      val zeroBased =
        (ep.index.takeIf { it > 0 }?.minus(1) ?: episodes.indexOf(ep)).coerceIn(
          0,
          (total - 1).coerceAtLeast(0),
        )
      val posFrac = if (total > 1) zeroBased.toFloat() / (total - 1).toFloat() else 0.5f

      // Middle core sweet spot: 20%..75% of series beats introductory Day-1 logistics
      val middleScore =
        when {
          total >= 5 && posFrac in 0.20f..0.75f -> 1.0f
          total >= 3 && posFrac > 0.05f && posFrac < 0.90f -> 0.65f
          else -> 0.20f
        }
      val durMs = ep.durationMs
      val durAttentionScore =
        when {
          durMs in 1..900_000L -> 0.15f // Skip short greeting intros
          else -> computeAttentionDurationFit(durMs, profile.attentionProfile)
        }
      val descDepthScore =
        when {
          ep.description.length >= 160 -> 1.0f
          ep.description.length >= 80 -> 0.65f
          else -> 0.25f
        }
      val themeResonance =
        computeAffinityForText("${ep.title} ${ep.description} ${series.title}", profile)
      val cached = cachedAudioBySlug[ep.slug]
      val clarityScore =
        when {
          cached != null && cached.audioBitrateKbps >= 112 -> 1.0f
          cached != null && cached.audioBitrateKbps >= 64 -> 0.72f
          ep.audioUrl.isNotBlank() -> 0.55f
          else -> 0.20f
        }

      val totalScore =
        (0.30f * middleScore) +
          (0.20f * durAttentionScore) +
          (0.10f * descDepthScore) +
          (0.25f * themeResonance) +
          (0.15f * clarityScore)

      if (totalScore > bestScore) {
        bestScore = totalScore
        bestEp = ep
        val talkNum = ep.index.takeIf { it > 0 } ?: (zeroBased + 1)
        bestReason =
          when {
            themeResonance >= 0.55f -> "For your focus · Talk $talkNum"
            cached != null && cached.audioBitrateKbps >= 96 -> "High clarity · Talk $talkNum"
            middleScore >= 0.9f -> "Deep inquiry · Talk $talkNum"
            else -> "Talk $talkNum"
          }
      }
    }
    return bestEp to bestReason
  }

  fun buildInterestProfile(
    events: List<ListeningEventEntity>,
    progressList: List<PlaybackProgressEntity>,
    bookmarks: List<BookmarkEntity>,
    savedSeries: List<SavedSeriesEntity>,
    followedChannels: List<FollowedChannelEntity>,
    searchHistory: List<SearchHistoryEntity>,
    dislikedKeys: Set<String>,
    allSeriesLookup: Map<String, DiscourseSeries>,
    timeBucket: Int,
    nowMs: Long = System.currentTimeMillis(),
    onboardingThemes: Set<String> = emptySet(),
    onboardingLanguage: String = "all",
    onboardingAttentionMs: Long = 0L,
    activeOutputRoute: String = "speaker",
    userGenreWeights: List<UserGenreWeightEntity> = emptyList(),
    entityEdges: List<EntityEdgeEntity> = emptyList(),
    cachedEpisodes: List<EpisodeCacheEntity> = emptyList(),
    explorationRatioMode: String = "balanced",
    sessionSoftSkippedKeys: Set<String> = emptySet(),
    downloads: List<DownloadEntity> = emptyList(),
    customPlaylists: List<CustomPlaylistEntity> = emptyList(),
    playlistTracks: List<PlaylistTrackEntity> = emptyList(),
    pinnedItems: List<PinnedLibraryItemEntity> = emptyList(),
    seriesPrefs: List<SeriesPlaybackPrefsEntity> = emptyList(),
    transcripts: List<TranscriptCacheEntity> = emptyList(),
    discoveredChannels: List<DiscoveredChannelEntity> = emptyList(),
    recentTransitions: List<ListeningTransitionEntity> = emptyList(),
  ): UnifiedInterestProfile {
    val rawScores = LinkedHashMap<String, Float>()
    val sessionRawScores = LinkedHashMap<String, Float>()
    val creatorScoresRaw = LinkedHashMap<String, Float>()
    val entityScoresRaw = LinkedHashMap<String, Float>()
    val genreModeMap = userGenreWeights.associate { it.genreId to it.preferenceMode }
    val genreWeightMap =
      userGenreWeights.associate {
        it.genreId to
          when (it.preferenceMode) {
            "BOOST" -> 1.65f
            "MUTE" -> 0f
            else -> it.explicitWeight.coerceIn(0.2f, 2.0f)
          }
      }
    val cachedEpBySlug = cachedEpisodes.associateBy { it.slug }
    val entitiesByItem = entityEdges.groupBy { it.itemKey }
    val channelGenrePriors = HashMap<String, String>()
    discoveredChannels.forEach { dc ->
      if (
        dc.primaryGenreId.isNotBlank() && OshoGenreTaxonomy.L2_BY_ID.containsKey(dc.primaryGenreId)
      ) {
        val n1 = normalizeCreatorId(dc.channelHandle)
        val n2 = normalizeCreatorId(dc.channelName)
        if (n1.isNotBlank()) channelGenrePriors[n1] = dc.primaryGenreId
        if (n2.isNotBlank()) channelGenrePriors[n2] = dc.primaryGenreId
      }
    }

    ALL_THEMES.forEach {
      rawScores[it.id] = 0f
      sessionRawScores[it.id] = 0f
    }
    OshoGenreTaxonomy.ALL_L2_GENRES.forEach {
      rawScores[it.id] = 0f
      sessionRawScores[it.id] = 0f
    }
    val recentSkippedSlugs = HashSet<String>()
    val earlyBounceCountsByCreator = HashMap<String, Int>()
    val followedCreatorKeys =
      followedChannels
        .flatMap { ch ->
          listOf(
              ch.channelId.lowercase().trim(),
              normalizeCreatorId(ch.channelId),
              normalizeCreatorId(ch.channelName),
            )
            .filter { it.isNotBlank() }
        }
        .toHashSet()
    val engagedPlaysCount =
      (events.count { it.signalType != "SKIP_INSTANT" && it.listenedMs >= 30_000L } +
          progressList.count { it.positionMs >= 60_000L })
        .coerceAtLeast(0)
    val attentionProfile =
      computeAttentionProfile(
        events = events,
        progressList = progressList,
        timeBucket = timeBucket,
        nowMs = nowMs,
        onboardingAttentionMs = onboardingAttentionMs,
        activeOutputRoute = activeOutputRoute,
      )
    val hasMultiRouteHistory = events.any { !it.outputRoute.equals("speaker", true) }

    // Brick-by-brick cold-start seeding: exponentially decays as true plays accumulate (~half-life
    // 8 plays)
    if (onboardingThemes.isNotEmpty()) {
      val seedDecay = exp(-engagedPlaysCount / 8.0).toFloat()
      val seedWeight = 2.6f * seedDecay
      for (themeId in onboardingThemes) {
        if (themeId in rawScores) {
          rawScores[themeId] = (rawScores[themeId] ?: 0f) + seedWeight
        }
      }
    }

    fun addThemeSignal(
      text: String,
      weight: Float,
      epCount: Int = 0,
      targetMap: MutableMap<String, Float> = rawScores,
    ) {
      val themes = detectThemes(text, epCount)
      for (t in themes) {
        targetMap[t] = (targetMap[t] ?: 0f) + weight
      }
    }

    fun recordCreatorScore(rawKey: String?, delta: Float) {
      val rawLower = rawKey?.lowercase()?.trim().orEmpty()
      val norm = normalizeCreatorId(rawLower)
      if (rawLower.isNotBlank()) {
        creatorScoresRaw[rawLower] = (creatorScoresRaw[rawLower] ?: 0f) + delta
      }
      if (norm.isNotBlank() && norm != rawLower) {
        creatorScoresRaw[norm] = (creatorScoresRaw[norm] ?: 0f) + delta
      }
    }

    // 1. Listening telemetry (Instagram + Spotify micro-signals with 14d decay + 45m fast session
    // window)
    for (ev in events) {
      val ageMs = (nowMs - ev.recordedAt).coerceAtLeast(0L)
      val deltaDays = ageMs / 86_400_000.0
      val decay = exp(-deltaDays / DECAY_HALF_LIFE_DAYS).toFloat()
      val timeMult = if (bucketForHour(ev.hourOfDay) == timeBucket) 1.35f else 1.0f
      val routeMult =
        if (hasMultiRouteHistory && ev.outputRoute.equals(activeOutputRoute, true)) 1.25f else 1.0f
      val ratio = if (ev.durationMs > 0L) ev.listenedMs.toFloat() / ev.durationMs else 0f
      val isInstantSkip =
        ev.signalType == "SKIP_INSTANT" || (!ev.completed && ev.listenedMs in 1L until 10_000L)
      val isEarlySkip =
        ev.signalType == "SKIP_EARLY" ||
          (!ev.completed && ev.listenedMs in 10_000L until EARLY_SKIP_THRESHOLD_MS)

      if ((isInstantSkip || isEarlySkip) && ageMs <= 72L * 3_600_000L) {
        recentSkippedSlugs.add(ev.episodeSlug)
      }

      val isCompletedSignal = ev.completed || ratio >= 0.85f
      val isGenuineCompletion =
        isCompletedSignal &&
          (ev.durationMs == 0L ||
            ev.listenedMs >= (ev.durationMs * 0.55f).toLong() ||
            ev.forwardJumpCount <= 2)

      val baseWeight =
        when {
          isGenuineCompletion -> {
            val speedBonus = if (ev.playbackSpeed >= 1.25f) 0.4f else 0f
            3.0f + speedBonus
          }
          isCompletedSignal -> 0.6f // Scrubbed false complete down-weighted
          isInstantSkip -> -2.5f
          isEarlySkip -> -1.4f
          ev.signalType == "IMPATIENT_SEEK" -> -0.5f
          ev.signalType == "REPLAY_MOMENT" || ev.rewindCount > 0 -> {
            1.6f + (ev.rewindCount * 0.6f).coerceAtMost(1.8f)
          }
          ev.listenedMs >=
            attentionProfile.globalAttentionMedianMs.coerceAtMost(DEEP_LISTEN_THRESHOLD_MS) -> 1.8f
          else -> 0.45f
        }

      val s = allSeriesLookup[ev.seriesSlug]
      val cachedEp = cachedEpBySlug[ev.episodeSlug]
      val extraTags = cachedEp?.tagsCsv?.replace(',', ' ').orEmpty()
      val labelText =
        "${ev.seriesSlug} ${s?.title.orEmpty()} ${ev.episodeSlug} ${cachedEp?.title.orEmpty()} $extraTags"
      addThemeSignal(
        labelText,
        baseWeight * decay * timeMult * routeMult,
        s?.episodeCount ?: 0,
        rawScores,
      )
      cachedEp
        ?.subGenresCsv
        ?.split(',')
        ?.filter { it.isNotBlank() }
        ?.forEach { gid ->
          rawScores[gid] = (rawScores[gid] ?: 0f) + (baseWeight * 0.8f * decay * timeMult)
        }
      entitiesByItem[ev.episodeSlug]?.forEach { edge ->
        entityScoresRaw[edge.entityKey] =
          (entityScoresRaw[edge.entityKey] ?: 0f) + (baseWeight * edge.confidence * decay)
      }

      // Dual timescale: last 45m updates fast session vibe immediately
      if (ageMs <= 45L * 60_000L) {
        addThemeSignal(labelText, baseWeight, s?.episodeCount ?: 0, sessionRawScores)
      }

      val cRaw = ev.creatorKey.ifBlank { ev.seriesSlug.removePrefix("ytch:") }
      val cRawLower = cRaw.lowercase().trim()
      val cKey = normalizeCreatorId(cRawLower)
      if (cRawLower.isNotBlank() || cKey.isNotBlank()) {
        val isBounce14d =
          !ev.completed &&
            ev.listenedMs in 1L until 120_000L &&
            ageMs <= 14L * 86_400_000L &&
            (isInstantSkip || isEarlySkip || ev.signalType == "SKIP_EARLY")
        if (isBounce14d && cKey !in followedCreatorKeys && cRawLower !in followedCreatorKeys) {
          if (cRawLower.isNotBlank()) {
            earlyBounceCountsByCreator[cRawLower] = (earlyBounceCountsByCreator[cRawLower] ?: 0) + 1
          }
          if (cKey.isNotBlank() && cKey != cRawLower) {
            earlyBounceCountsByCreator[cKey] = (earlyBounceCountsByCreator[cKey] ?: 0) + 1
          }
        }
        val cWeight =
          when {
            isInstantSkip -> -3.0f
            isEarlySkip -> -1.5f
            isGenuineCompletion -> 3.0f
            ev.rewindCount > 0 -> 2.2f
            else -> baseWeight
          }
        recordCreatorScore(cRawLower.ifBlank { cKey }, cWeight * decay)
      }
    }

    // 2. Saved progress (now incorporates speed, hourBucket & canonical creator join)
    for (p in progressList) {
      val ageMs = (nowMs - p.lastPlayedAt).coerceAtLeast(0L)
      val deltaDays = ageMs / 86_400_000.0
      val decay = exp(-deltaDays / DECAY_HALF_LIFE_DAYS).toFloat()
      val ratio = if (p.durationMs > 0L) p.positionMs.toFloat() / p.durationMs else 0f
      val base =
        when {
          p.isCompleted || ratio >= 0.85f -> 3.0f
          p.positionMs >= DEEP_LISTEN_THRESHOLD_MS -> 1.6f
          p.positionMs > 45_000L -> 0.8f
          else -> 0f
        }
      if (base != 0f) {
        val speedMult = if (p.playbackSpeed >= 1.25f) 1.12f else 1.0f
        val hourMult = if (p.lastHourBucket == timeBucket) 1.25f else 1.0f
        addThemeSignal(
          "${p.seriesSlug} ${p.seriesTitle} ${p.episodeTitle}",
          base * decay * speedMult * hourMult,
          0,
          rawScores,
        )
        if (ageMs <= 45L * 60_000L) {
          addThemeSignal(
            "${p.seriesSlug} ${p.seriesTitle} ${p.episodeTitle}",
            base * speedMult,
            0,
            sessionRawScores,
          )
        }
        recordCreatorScore(
          p.seriesSlug.takeIf { it.startsWith("ytch:") } ?: p.seriesTitle,
          base * 0.6f * decay,
        )
      }
    }

    // 3. Bookmarks (+2.2 themes + creator boost)
    for (bm in bookmarks) {
      val deltaDays = ((nowMs - bm.createdAt).coerceAtLeast(0L) / 86_400_000.0)
      val decay = exp(-deltaDays / DECAY_HALF_LIFE_DAYS).toFloat()
      addThemeSignal("${bm.seriesTitle} ${bm.episodeTitle} ${bm.note}", 2.2f * decay)
      recordCreatorScore(bm.seriesTitle, 1.4f * decay)
    }

    // 4. Library curation (Saved, Followed, Custom Playlists, Offline Downloads, Pins & Series
    // Prefs)
    for (saved in savedSeries) {
      addThemeSignal("${saved.seriesSlug} ${saved.title}", 2.0f, saved.episodeCount)
      recordCreatorScore(saved.seriesSlug.takeIf { it.startsWith("ytch:") } ?: saved.title, 1.8f)
    }
    for (ch in followedChannels) {
      addThemeSignal("${ch.channelId} ${ch.channelName}", 2.0f)
      recordCreatorScore(ch.channelId, 2.5f)
      recordCreatorScore(ch.channelName, 2.5f)
    }
    val plLastPlayed =
      customPlaylists.associate { it.playlistId to maxOf(it.updatedAt, it.lastPlayedAt) }
    for (pl in customPlaylists) {
      addThemeSignal("${pl.name} ${pl.description}", 1.8f)
    }
    for (tr in playlistTracks) {
      val plAgeDays =
        ((nowMs - maxOf(tr.addedAt, plLastPlayed[tr.playlistId] ?: 0L)).coerceAtLeast(0L) /
          86_400_000.0)
      val plDecay = exp(-plAgeDays / 30.0).toFloat()
      addThemeSignal("${tr.seriesTitle} ${tr.episodeTitle} ${tr.creatorName}", 2.5f * plDecay)
      recordCreatorScore(
        tr.seriesSlug.takeIf { it.startsWith("ytch:") }
          ?: tr.creatorName.ifBlank { tr.seriesTitle },
        2.0f * plDecay,
      )
    }
    for (dl in downloads) {
      val dlAgeDays = ((nowMs - dl.downloadedAt).coerceAtLeast(0L) / 86_400_000.0)
      val dlDecay = exp(-dlAgeDays / 30.0).toFloat()
      addThemeSignal("${dl.seriesSlug} ${dl.seriesTitle} ${dl.episodeTitle}", 2.8f * dlDecay)
      recordCreatorScore(
        dl.seriesSlug.takeIf { it.startsWith("ytch:") } ?: dl.seriesTitle,
        2.4f * dlDecay,
      )
    }
    for (pin in pinnedItems) {
      val cleanPin = pin.itemKey.removePrefix("playlist:")
      val sMatch = allSeriesLookup[cleanPin]
      val plMatch = customPlaylists.firstOrNull { it.playlistId == cleanPin }
      val pinLabel = sMatch?.title ?: plMatch?.name ?: cleanPin.removePrefix("ytch:")
      addThemeSignal(pinLabel, 3.2f)
      recordCreatorScore(cleanPin, 2.8f)
    }
    for (sp in seriesPrefs) {
      val spWeight =
        when {
          sp.notifyNewEpisodes || sp.autoDownloadNext -> 2.4f
          sp.customSpeed != null && sp.customSpeed >= 1.25f -> 1.4f
          else -> 0f
        }
      if (spWeight > 0f) {
        val sTitle = allSeriesLookup[sp.seriesSlug]?.title ?: sp.seriesSlug.removePrefix("ytch:")
        addThemeSignal(sTitle, spWeight)
        recordCreatorScore(sp.seriesSlug, spWeight)
      }
    }
    for (tc in transcripts) {
      val ents =
        OshoGenreClassifier.extractSpokenEntities(
          tc.episodeTitle,
          tc.fullText.take(1200),
          creatorName = tc.seriesTitle,
        )
      ents.forEach { ent ->
        entityScoresRaw[ent.key] = (entityScoresRaw[ent.key] ?: 0f) + (1.2f * ent.confidence)
      }
      addThemeSignal("${tc.seriesTitle} ${tc.episodeTitle}", 1.5f)
    }

    // 5. Recent Searches (7-day half-life, +1.8 + immediate session pulse)
    for (q in searchHistory) {
      val ageMs = (nowMs - q.searchedAt).coerceAtLeast(0L)
      val deltaDays = ageMs / 86_400_000.0
      val decay = exp(-deltaDays / SEARCH_DECAY_DAYS).toFloat()
      addThemeSignal(q.queryText, 1.8f * decay)
      if (ageMs <= 45L * 60_000L) {
        addThemeSignal(q.queryText, 2.0f, 0, sessionRawScores)
      }
    }

    // 6. Disliked damping (-1.2 on disliked themes/creators, canonicalized)
    val dislikedCreators = HashSet<String>()
    for (dKey in dislikedKeys) {
      val s = allSeriesLookup[dKey]
      val title = s?.title ?: dKey
      if (dKey.startsWith("ytch:")) {
        val clean = dKey.removePrefix("ytch:").lowercase()
        dislikedCreators.add(clean)
        normalizeCreatorId(clean).takeIf { it.isNotBlank() }?.let(dislikedCreators::add)
      } else if (!s?.channelId.isNullOrBlank()) {
        val clean = s!!.channelId!!.lowercase()
        dislikedCreators.add(clean)
        normalizeCreatorId(clean).takeIf { it.isNotBlank() }?.let(dislikedCreators::add)
      }
      addThemeSignal("$dKey $title", -1.2f)
    }

    // 7. Apply explicit user genre Boost / Mute overrides
    for (gw in userGenreWeights) {
      val gid = OshoGenreTaxonomy.normalizeGenreId(gw.genreId)
      when (gw.preferenceMode) {
        "BOOST" -> {
          val cur = rawScores[gid] ?: 0f
          rawScores[gid] = (cur * 1.45f) + 2.8f
          sessionRawScores[gid] = (sessionRawScores[gid] ?: 0f) + 1.5f
        }
        "MUTE" -> {
          rawScores[gid] = -6.0f
          sessionRawScores[gid] = -6.0f
        }
      }
    }

    val maxPositive = rawScores.values.maxOrNull()?.takeIf { it > 0f } ?: 1f
    val normalized = rawScores.mapValues { (_, v) -> (v / maxPositive).coerceIn(-1f, 1f) }
    val maxSessPos = sessionRawScores.values.maxOrNull()?.takeIf { it > 0f } ?: 1f
    val normalizedSession =
      if (sessionRawScores.values.any { abs(it) > 0.05f }) {
        sessionRawScores.mapValues { (_, v) -> (v / maxSessPos).coerceIn(-1f, 1f) }
      } else emptyMap()
    val maxCreatorPos = creatorScoresRaw.values.maxOfOrNull { abs(it) }?.takeIf { it > 0f } ?: 1f
    val normalizedCreators =
      creatorScoresRaw.mapValues { (_, v) -> (v / maxCreatorPos).coerceIn(-1f, 1f) }
    val maxEntPos = entityScoresRaw.values.maxOfOrNull { abs(it) }?.takeIf { it > 0f } ?: 1f
    val normalizedEntities =
      entityScoresRaw.mapValues { (_, v) -> (v / maxEntPos).coerceIn(-1f, 1f) }

    val topThemes =
      rawScores.entries.filter { it.value > 0.1f }.sortedByDescending { it.value }.map { it.key }
    val baseExplore =
      when (explorationRatioMode) {
        "familiar" -> 0.15f
        "adventurous" -> 0.36f
        else -> 0.24f
      }

    // Language ratio with true Hinglish/script detection (avoids mislabeling Hindi YT talks as
    // English!)
    val hindiEvents =
      events.count { ev ->
        val sTitle = allSeriesLookup[ev.seriesSlug]?.title.orEmpty()
        val cTitle = cachedEpBySlug[ev.episodeSlug]?.title.orEmpty()
        ev.language.equals("hindi", true) ||
          YouTubeSpokenClient.detectSpokenLanguageHint(
            "${ev.language} ${ev.seriesSlug} $sTitle $cTitle ${ev.creatorKey}"
          ) == "hindi"
      } +
        progressList.count { p ->
          YouTubeSpokenClient.detectSpokenLanguageHint(
            "${p.seriesTitle} ${p.episodeTitle} ${p.seriesSlug}"
          ) == "hindi"
        } +
        downloads.count { d ->
          YouTubeSpokenClient.detectSpokenLanguageHint(
            "${d.seriesTitle} ${d.episodeTitle} ${d.seriesSlug}"
          ) == "hindi"
        }
    val totalEngagedLangItems = (events.size + progressList.size + downloads.size).coerceAtLeast(1)
    val englishEvents = (totalEngagedLangItems - hindiEvents).coerceAtLeast(0)
    val totalLang = (hindiEvents + englishEvents).coerceAtLeast(1)
    val seedHindiRatio =
      when (onboardingLanguage.lowercase()) {
        "hindi" -> 0.85f
        "english" -> 0.15f
        else -> 0.50f
      }
    val hindiRatio =
      if (events.isEmpty() && progressList.isEmpty() && downloads.isEmpty()) {
        if (onboardingLanguage != "all") seedHindiRatio else 0.52f
      } else {
        val earnedRatio = (hindiEvents.toFloat() / totalLang).coerceIn(0.15f, 0.85f)
        if (engagedPlaysCount < 5 && onboardingLanguage != "all") {
          val earnedAlpha = engagedPlaysCount / 5f
          (earnedRatio * earnedAlpha + seedHindiRatio * (1f - earnedAlpha)).coerceIn(0.15f, 0.85f)
        } else earnedRatio
      }

    val transitionTargets = HashMap<String, Float>()
    if (recentTransitions.isNotEmpty()) {
      val maxTrans = recentTransitions.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
      for (tr in recentTransitions) {
        val ageDays = ((nowMs - tr.lastAt).coerceAtLeast(0L) / 86_400_000.0)
        val decay = exp(-ageDays / 21.0).toFloat()
        val w = (tr.count.toFloat() / maxTrans.toFloat()).coerceIn(0.1f, 1.0f) * decay
        val keyNorm =
          if (tr.transitionKind == "genre") tr.toKey
          else normalizeCreatorId(tr.toKey).ifBlank { tr.toKey.lowercase() }
        transitionTargets[keyNorm] = maxOf(transitionTargets[keyNorm] ?: 0f, w)
      }
    }

    val avgCount =
      events
        .mapNotNull { allSeriesLookup[it.seriesSlug]?.episodeCount }
        .average()
        .takeIf { !it.isNaN() } ?: 22.0

    val cooledCreators = earlyBounceCountsByCreator.filterValues { it >= 2 }.keys.toSet()

    return UnifiedInterestProfile(
      themeScores = rawScores,
      normalizedThemes = normalized,
      topThemes = topThemes,
      hindiRatio = hindiRatio,
      recentSearchQueries =
        searchHistory.sortedByDescending { it.searchedAt }.map { it.queryText }.take(5),
      dislikedCreators = dislikedCreators,
      preferredSeriesLength = avgCount,
      timeBucket = timeBucket,
      sessionThemes = normalizedSession,
      creatorScores = normalizedCreators,
      attentionProfile = attentionProfile,
      skippedSlugsRecent = recentSkippedSlugs,
      engagedPlaysCount = engagedPlaysCount,
      outputRoute = activeOutputRoute,
      entityScores = normalizedEntities,
      genrePreferenceWeights = genreWeightMap,
      genrePreferenceModes = genreModeMap,
      curiosityIndex = baseExplore,
      cooledDownCreators = cooledCreators,
      sessionSoftSkippedKeys = sessionSoftSkippedKeys,
      followedCreatorNorms = followedCreatorKeys,
      transitionTargets = transitionTargets,
      channelGenrePriors = channelGenrePriors,
    )
  }

  fun normalizeTitleDedupeKey(rawTitle: String): String {
    return rawTitle
      .lowercase()
      .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
      .replace(Regex("\\b(official|full video|full podcast|podcast|hd|4k|audio)\\b"), " ")
      .replace(Regex("[^a-z0-9\\u0900-\\u097f\\s]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
      .take(44)
  }

  fun explainPickReason(
    title: String,
    creator: String,
    durationMs: Long,
    profile: UnifiedInterestProfile,
    episodeCount: Int = 0,
  ): String {
    val detected = detectThemes("$title $creator", episodeCount)
    val matched =
      detected.filter { (profile.normalizedThemes[it] ?: 0f) > 0.25f }.ifEmpty { detected.take(2) }
    val creatorFit = profile.creatorScores[creator.lowercase().trim()] ?: 0f
    val themeStr =
      matched.take(2).joinToString(" & ") { t ->
        RecommendationEngine.MASTER_THEMES.firstOrNull { it.id == t }?.title
          ?: t.replace('_', ' ').replaceFirstChar { ch -> ch.uppercase() }
      }
    val attentionMins =
      (profile.attentionProfile.globalAttentionMedianMs / 60_000L).coerceAtLeast(10L)
    val durMins = (durationMs / 60_000L).coerceAtLeast(0L)
    val tierTag =
      when {
        YouTubeSpokenClient.isCuratedHandle(creator) -> "Curated channel"
        else -> "Spoken podcast"
      }
    val craftScore =
      SpokenContentPurityGate.scoreSpokenTalkQuality(
        title = title,
        uploader = creator,
        durationMs = durationMs,
      )
    return buildString {
      append("$tierTag (${(craftScore * 100).toInt()}%) • ")
      if (creatorFit >= 0.35f && creator.isNotBlank()) {
        append("Followed/high-retention speaker ($creator)")
      } else if (themeStr.isNotBlank()) {
        append("Aligns with your focus on $themeStr")
      } else {
        append("Matches your listening depth & themes")
      }
      if (durMins > 0L) {
        append(" • ${durMins}m (pace ~${attentionMins}m)")
      }
    }
  }

  fun computeAffinityForText(
    text: String,
    profile: UnifiedInterestProfile,
    episodeCount: Int = 0,
  ): Float {
    val themes = detectThemes(text, episodeCount)
    if (themes.isEmpty()) return 0.12f
    val longTermBest = themes.maxOf { profile.normalizedThemes[it] ?: 0f }
    val blendedTheme =
      if (profile.sessionThemes.isNotEmpty()) {
        val sessionBest = themes.maxOf { profile.sessionThemes[it] ?: 0f }
        // Cold-start first 10 plays learn faster (70% session / 30% core) before settling to 40/60
        val sessionWeight = if (profile.engagedPlaysCount < 10) 0.70f else 0.40f
        (sessionWeight * sessionBest) + ((1f - sessionWeight) * longTermBest)
      } else longTermBest
    val timeBonus =
      if (
        themes.any { themeById[it]?.preferredTimeBuckets?.contains(profile.timeBucket) == true }
      ) {
        0.18f
      } else 0f
    return (blendedTheme * 0.82f + timeBonus).coerceIn(-0.6f, 1.0f)
  }

  /**
   * Multi-objective formula combining Dual-Timescale Affinity (0.28), Creator Retention,
   * Attention-Duration Fit, RelatedGraph (0.20), Freshness/Craft, Language/Time, StickyBoost (+0.45
   * across visits 1..4), Fatigue/Cooldown (-0.95 after 5 unclicked visits or -1.2 if already
   * adopted), followed by MMR cap.
   */
  fun <T> rankWithStickyAndMmr(
    candidates: List<T>,
    impressionsByKey: Map<String, RecommendationImpressionEntity>,
    engagedKeys: Set<String>,
    dislikedKeys: Set<String>,
    profile: UnifiedInterestProfile,
    nowMs: Long = System.currentTimeMillis(),
    refreshNonce: Int = 0,
    maxResults: Int = 12,
    maxPerCreator: Int = 2,
    itemKey: (T) -> String,
    creatorKey: (T) -> String,
    textForThemes: (T) -> String,
    relatedLift: (T) -> Float,
    freshness: (T) -> Float,
    languageFit: (T) -> Float,
    alreadyGraduatedBonus: (T) -> Boolean = { false },
    durationMsProvider: (T) -> Long = { 0L },
    craftQualityProvider: (T) -> Float = { 0.55f },
    globalUsedCreators: MutableMap<String, Int>? = null,
    maxGlobalCreator: Int = 4,
    titleKeyProvider: (T) -> String = { "" },
    deprioritizeSlugs: Set<String> = emptySet(),
  ): List<T> {
    if (candidates.isEmpty()) return emptyList()

    data class ScoredCandidate<X>(
      val item: X,
      val primaryTheme: String,
      val creator: String,
      val titleDedupeKey: String,
      val score: Float,
      val isStickyAnchor: Boolean,
    )

    val scored =
      candidates
        .mapNotNull { item ->
          val key = itemKey(item)
          if (key in dislikedKeys || key in profile.skippedSlugsRecent) return@mapNotNull null
          val rawCreator = creatorKey(item).lowercase().trim()
          val normCreator = normalizeCreatorId(rawCreator).ifBlank { rawCreator }
          if (
            rawCreator.isNotBlank() &&
              (rawCreator in profile.dislikedCreators || normCreator in profile.dislikedCreators)
          )
            return@mapNotNull null

          val text = textForThemes(item)
          val durMs = durationMsProvider(item)
          val isFollowedOrUserChosen =
            normCreator in profile.followedCreatorNorms ||
              rawCreator in profile.followedCreatorNorms
          if (!isFollowedOrUserChosen) {
            val quickNoise =
              SpokenContentPurityGate.evaluateTrack(
                title = text,
                uploader = rawCreator,
                durationMs = durMs,
              )
            if (
              !quickNoise.isClean && !quickNoise.reason.startsWith("Below spoken craft threshold")
            ) {
              return@mapNotNull null
            }
          }

          val themes = detectThemes(text)
          val channelPrior = profile.channelGenrePriors[normCreator]
          val l2Primary =
            themes.firstOrNull { OshoGenreTaxonomy.L2_BY_ID.containsKey(it) }
              ?: channelPrior
              ?: themes.firstOrNull()
              ?: "general"
          val primaryTheme = l2Primary
          val prefMode =
            profile.genrePreferenceModes[l2Primary]
              ?: OshoGenreTaxonomy.L2_BY_ID[l2Primary]?.let {
                profile.genrePreferenceModes[it.parentL1Id]
              }
          if (prefMode == "MUTE") return@mapNotNull null
          val boostMult = if (prefMode == "BOOST") 0.36f else 0f
          val affinity = computeAffinityForText(text, profile) + boostMult
          val creatorFit =
            (profile.creatorScores[normCreator] ?: profile.creatorScores[rawCreator] ?: 0f) +
              if (isFollowedOrUserChosen) 0.16f else 0f
          val attentionFit =
            if (durMs > 0L) computeAttentionDurationFit(durMs, profile.attentionProfile) else 0.55f
          val craft = craftQualityProvider(item).coerceIn(0f, 1f)
          val graph = relatedLift(item).coerceIn(0f, 1f)
          val fresh = freshness(item).coerceIn(0f, 1f)
          val langTime = languageFit(item).coerceIn(0f, 1f)
          val transitionLift =
            (profile.transitionTargets[normCreator] ?: profile.transitionTargets[l2Primary] ?: 0f) *
              0.16f
          val isYtItem = key.startsWith("yt") || rawCreator.startsWith("@")
          val modeFit =
            if (isYtItem) {
              (profile.attentionProfile.videoPreferenceRatio - 0.30f) * 0.14f
            } else 0f

          val imp = impressionsByKey[key]
          val impCount = imp?.impressionCount ?: 0
          val isAdopted =
            key in engagedKeys || (imp?.engagedAt != null) || alreadyGraduatedBonus(item)
          val isInCooldown =
            imp?.cooldownUntilAt?.let { it > nowMs } == true ||
              (imp != null &&
                imp.engagedAt == null &&
                imp.impressionCount >= STICKY_MAX_IMPRESSIONS)

          val isStickyAnchor =
            !isAdopted &&
              !isInCooldown &&
              imp != null &&
              imp.impressionCount in 1 until STICKY_MAX_IMPRESSIONS

          val stickyBoost = if (isStickyAnchor) 0.45f else 0f
          // Thompson-inspired uncertainty lift encourages surfacing promising low-impression spoken
          // talks
          val uncertaintyLift =
            if (!isAdopted && !isInCooldown) {
              0.22f / sqrt((impCount + 1).toFloat())
            } else 0f
          val creatorBouncePenalty =
            if (
              normCreator.isNotBlank() &&
                (normCreator in profile.cooledDownCreators ||
                  rawCreator in profile.cooledDownCreators)
            )
              0.85f
            else 0f
          val softSkipPenalty =
            if (!isAdopted && key in profile.sessionSoftSkippedKeys) 0.72f else 0f
          val fatiguePenalty =
            when {
              isAdopted -> 1.20f
              isInCooldown -> 0.95f
              else -> 0f
            } + creatorBouncePenalty + softSkipPenalty

          val refreshRepeatPenalty =
            if (refreshNonce > 0 && key in deprioritizeSlugs && !isAdopted) 0.62f else 0f
          // Pull-to-refresh rotates discovery picks cleanly without disturbing adopted favorites
          val exploreJitter =
            if (!isAdopted && refreshNonce > 0) {
              val hash = (key.hashCode() * 31 + refreshNonce * 17) and 0x7fffffff
              val span = if (isStickyAnchor) 360 else 650
              (hash % span) / 1000.0f // +0.000 .. +0.649 rotation
            } else 0f

          val total =
            (0.28f * affinity) +
              (0.14f * creatorFit) +
              (0.14f * attentionFit) +
              (0.18f * graph) +
              (0.10f * craft) +
              (0.10f * fresh) +
              (0.10f * langTime) +
              transitionLift +
              modeFit +
              stickyBoost +
              uncertaintyLift - fatiguePenalty - refreshRepeatPenalty + exploreJitter

          val rawT = titleKeyProvider(item)
          val titleKey = if (rawT.isNotBlank()) normalizeTitleDedupeKey(rawT) else ""

          ScoredCandidate(
            item = item,
            primaryTheme = primaryTheme,
            creator = normCreator.ifBlank { rawCreator.ifBlank { key } },
            titleDedupeKey = titleKey,
            score = total,
            isStickyAnchor = isStickyAnchor,
          )
        }
        .sortedByDescending { it.score }

    // MMR pass: strictly cap any creator/series-family at [maxPerCreator], honor page creator
    // budget, dedupe re-uploads & stagger themes
    val remaining = scored.toMutableList()
    val selected = mutableListOf<T>()
    val creatorCounts = HashMap<String, Int>()
    val seenTitleKeys = HashSet<String>()
    var prevTheme: String? = null
    var prevPrevTheme: String? = null

    while (selected.size < maxResults && remaining.isNotEmpty()) {
      var chosenIdx = -1
      for (i in remaining.indices) {
        val cand = remaining[i]
        if ((creatorCounts[cand.creator] ?: 0) >= maxPerCreator) continue
        if (
          globalUsedCreators != null && (globalUsedCreators[cand.creator] ?: 0) >= maxGlobalCreator
        )
          continue
        if (cand.titleDedupeKey.isNotBlank() && cand.titleDedupeKey in seenTitleKeys) continue
        // Stagger identical themes if another strong non-duplicate candidate exists cleanly nearby
        val wouldTripleTheme =
          prevTheme != null &&
            prevPrevTheme != null &&
            cand.primaryTheme == prevTheme &&
            cand.primaryTheme == prevPrevTheme
        if (!wouldTripleTheme) {
          chosenIdx = i
          break
        }
      }
      if (chosenIdx < 0) {
        chosenIdx =
          remaining.indexOfFirst { cand ->
            (creatorCounts[cand.creator] ?: 0) < maxPerCreator &&
              (cand.titleDedupeKey.isBlank() || cand.titleDedupeKey !in seenTitleKeys)
          }
      }
      if (chosenIdx < 0) break

      val picked = remaining.removeAt(chosenIdx)
      selected.add(picked.item)
      creatorCounts[picked.creator] = (creatorCounts[picked.creator] ?: 0) + 1
      if (globalUsedCreators != null) {
        globalUsedCreators[picked.creator] = (globalUsedCreators[picked.creator] ?: 0) + 1
      }
      if (picked.titleDedupeKey.isNotBlank()) {
        seenTitleKeys.add(picked.titleDedupeKey)
      }
      prevPrevTheme = prevTheme
      prevTheme = picked.primaryTheme
    }
    return selected
  }

  /**
   * Pure adjacent-genre selector for Zone "Outside Your Usual": enforces SpokenContentPurityGate,
   * drops unclassified low-confidence items, and rotates across non-muted adjacent genres instead
   * of ever falling back to unvetted random videos.
   */
  fun selectAdjacentExplorePicks(
    cleanPool: List<DiscourseEpisode>,
    profile: UnifiedInterestProfile,
    impressionCounts: Map<String, Int> = emptyMap(),
    dislikedKeys: Set<String> = emptySet(),
  ): Pair<List<DiscourseEpisode>, String> {
    val topL2 =
      profile.topThemes.firstOrNull { OshoGenreTaxonomy.L2_BY_ID.containsKey(it) }
        ?: "meditation_mindfulness"
    val adjIds =
      (OshoGenreTaxonomy.L2_BY_ID[topL2]?.adjacentGenreIds.orEmpty() +
          listOf(
            "existentialism_meaning",
            "neuroscience_cognition",
            "ancient_civilizations",
            "physics_cosmology",
            "world_literature_classics",
          ))
        .distinct()
        .filter { profile.genrePreferenceModes[it] != "MUTE" }
        .sortedBy { gid -> profile.normalizedThemes[gid] ?: 0f }

    val vetted =
      cleanPool
        .distinctBy { it.slug }
        .filter {
          it.slug !in dislikedKeys &&
            it.slug !in profile.skippedSlugsRecent &&
            SpokenContentPurityGate.evaluateEpisode(it).isClean
        }
    if (vetted.isEmpty()) return emptyList<DiscourseEpisode>() to ""

    val classified =
      vetted
        .map { ep ->
          val cls =
            OshoGenreClassifier.classify(
              title = ep.title,
              tags = ep.tags,
              youtubeCategory = ep.youtubeCategory,
              description = ep.description,
              creatorName = ep.seriesTitle,
              durationMs = ep.durationMs,
            )
          ep to cls
        }
        .filter { (_, cls) ->
          cls.primaryL2Id != "unclassified_low_confidence" && cls.genreConfidence >= 0.45f
        }

    for (candidateAdjId in adjIds) {
      val matches =
        classified
          .filter { (ep, cls) ->
            ep.primaryGenreId == candidateAdjId ||
              candidateAdjId in ep.subGenres ||
              cls.primaryL2Id == candidateAdjId ||
              candidateAdjId in cls.orderedSubGenres
          }
          .sortedByDescending { (ep, _) -> if ((impressionCounts[ep.slug] ?: 0) == 0) 1 else 0 }
          .take(8)
          .map { (ep, cls) ->
            ep.copy(
              primaryGenreId = cls.primaryL2Id,
              recommendationReason =
                "Adjacent to ${OshoGenreTaxonomy.shortLabelForGenreId(topL2)} • ${cls.primaryL2Title}",
            )
          }
      if (matches.size >= 2) {
        val adjTitle =
          OshoGenreTaxonomy.L2_BY_ID[candidateAdjId]?.title
            ?: OshoGenreTaxonomy.titleForGenreId(candidateAdjId)
        return matches to adjTitle
      }
    }
    return emptyList<DiscourseEpisode>() to ""
  }

  /**
   * Ranks Spotify + YouTube style Up Next talks combining:
   * - Contextual conceptual similarity to [currentEpisode]
   * - Dual-timescale personal [profile] affinity & [AttentionProfile] duration fit
   * - 1-hop YouTube watch-graph edges + creator diversity MMR
   */
  fun rankQueueRecommendations(
    currentEpisode: DiscourseEpisode,
    candidates: List<DiscourseEpisode>,
    profile: UnifiedInterestProfile,
    dislikedKeys: Set<String> = emptySet(),
    excludeSlugs: Set<String> = emptySet(),
    relatedTargetIds: Set<String> = emptySet(),
    vibeFilter: String = "best",
    maxResults: Int = 14,
    refreshNonce: Int = 0,
  ): List<DiscourseEpisode> {
    if (candidates.isEmpty()) return emptyList()
    val currentText =
      "${currentEpisode.seriesTitle} ${currentEpisode.title} ${currentEpisode.description}"
    val currentThemes = detectThemes(currentText).toSet()

    data class ScoredEp(
      val ep: DiscourseEpisode,
      val primaryTheme: String,
      val creator: String,
      val score: Float,
    )

    val seenSlugs = HashSet<String>()
    val scored =
      candidates
        .mapNotNull { cand ->
          val slug = cand.slug
          if (slug == currentEpisode.slug || slug in excludeSlugs || !seenSlugs.add(slug))
            return@mapNotNull null
          if (slug in dislikedKeys || cand.seriesSlug in dislikedKeys) return@mapNotNull null
          // Respect explicit skips everywhere except manual Same Speaker inspection
          if (vibeFilter != "same_speaker" && slug in profile.skippedSlugsRecent)
            return@mapNotNull null

          val isSameCreator = isSameCreatorEpisode(currentEpisode, cand)

          // HARD vibe-filter contract (never show Osho/other speakers in Same Speaker or <45m in
          // Deep 45m+)
          when (vibeFilter) {
            "same_speaker" -> if (!isSameCreator) return@mapNotNull null
            "short" -> if (cand.durationMs !in 180_000L..1_500_000L) return@mapNotNull null
            "deep" -> if (cand.durationMs < 2_700_000L) return@mapNotNull null
          }

          val normCreator = resolveCanonicalCreator(cand)
          val rawCreator =
            cand.seriesSlug.removePrefix("ytch:").ifBlank { cand.seriesTitle }.lowercase().trim()
          if (
            vibeFilter != "same_speaker" &&
              normCreator.isNotBlank() &&
              (normCreator in profile.dislikedCreators || rawCreator in profile.dislikedCreators)
          ) {
            return@mapNotNull null
          }

          val candText = "${cand.title} ${cand.seriesTitle} ${cand.description}"
          val isFollowedCreator =
            normCreator.isNotBlank() && normCreator in profile.followedCreatorNorms
          val candEval =
            SpokenContentPurityGate.evaluateEpisode(
              ep = cand,
              bypassUserChoiceFilter =
                (vibeFilter == "same_speaker") || isSameCreator || isFollowedCreator,
            )
          if (!candEval.isClean) {
            return@mapNotNull null
          }

          val curIsBook =
            currentEpisode.seriesSlug.startsWith("yts:") ||
              currentEpisode.sourceType == ContentSource.YOUTUBE_PLAYLIST ||
              SpokenContentPurityGate.scoreBookAuthenticity(
                title = currentEpisode.title,
                uploader = currentEpisode.seriesTitle,
                durationMs = currentEpisode.durationMs,
              ) >= SpokenContentPurityGate.REAL_BOOK_MIN_SCORE
          val bookMomentumBias =
            when {
              curIsBook && candEval.verdict == PurityVerdict.CLEAN_BOOK -> 0.36f
              curIsBook && candEval.verdict != PurityVerdict.CLEAN_BOOK -> -0.28f
              else -> 0f
            }

          val text = candText
          val candThemes = detectThemes(text)
          val primaryL2 =
            cand.primaryGenreId.ifBlank {
              candThemes.firstOrNull { OshoGenreTaxonomy.L2_BY_ID.containsKey(it) }
                ?: profile.channelGenrePriors[normCreator]
                ?: candThemes.firstOrNull()
                ?: "general"
            }
          val contextMatch =
            if (currentThemes.isEmpty() || candThemes.isEmpty()) 0.25f
            else
              (candThemes.count { it in currentThemes }.toFloat() /
                  currentThemes.size.coerceAtLeast(1))
                .coerceIn(0f, 1f)
          val profileAffinity = computeAffinityForText(text, profile)
          val attentionFit =
            if (cand.durationMs > 0L)
              computeAttentionDurationFit(cand.durationMs, profile.attentionProfile)
            else 0.55f

          val curIsHindi =
            YouTubeSpokenClient.detectSpokenLanguageHint(currentText) == "hindi" ||
              currentEpisode.language.equals("hindi", true)
          val candIsHindi =
            YouTubeSpokenClient.detectSpokenLanguageHint(text) == "hindi" ||
              cand.language.equals("hindi", true)
          val langFit =
            when {
              curIsHindi && candIsHindi -> 0.16f
              curIsHindi && !candIsHindi && profile.hindiRatio > 0.55f -> -0.18f
              !curIsHindi && !candIsHindi && profile.hindiRatio < 0.45f -> 0.10f
              else -> 0f
            }

          val rawVid = slug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
          val isDirectRelated =
            slug in relatedTargetIds ||
              "ytv:$rawVid" in relatedTargetIds ||
              (rawVid.isNotBlank() && rawVid in relatedTargetIds)
          val graphLift = if (isDirectRelated) 1.0f else 0.12f
          val creatorFit =
            ((profile.creatorScores[normCreator] ?: profile.creatorScores[rawCreator] ?: 0f) +
                if (isFollowedCreator) 0.24f else if (isSameCreator) 0.18f else 0f)
              .coerceIn(-0.6f, 1.0f)
          val transitionBoost =
            (profile.transitionTargets[normCreator] ?: profile.transitionTargets[primaryL2] ?: 0f) *
              0.20f
          val isYtCand = slug.startsWith("yt") || cand.sourceType != ContentSource.OSHO_WORLD
          val modeFit =
            if (isYtCand) (profile.attentionProfile.videoPreferenceRatio - 0.30f) * 0.12f else 0f

          val refreshJitter =
            if (refreshNonce > 0) {
              val h = (slug.hashCode() * 31 + refreshNonce * 19) and 0x7fffffff
              (h % 420) / 1000.0f
            } else 0f

          val seedRelevanceFloor = if (isDirectRelated && vibeFilter == "best") 0.24f else 0f
          val candBouncePenalty =
            if (
              vibeFilter != "same_speaker" &&
                normCreator.isNotBlank() &&
                normCreator in profile.cooledDownCreators
            )
              0.85f
            else 0f
          val score =
            (0.24f * contextMatch) +
              (0.18f * profileAffinity) +
              (0.14f * attentionFit) +
              (0.32f * graphLift) +
              (0.12f * creatorFit) +
              seedRelevanceFloor +
              langFit +
              transitionBoost +
              modeFit +
              bookMomentumBias +
              refreshJitter - candBouncePenalty

          ScoredEp(
            ep = cand,
            primaryTheme = primaryL2,
            creator = normCreator.ifBlank { rawCreator.ifBlank { slug } },
            score = score,
          )
        }
        .sortedByDescending { it.score }

    val targetLimit = maxResults.coerceIn(10, 15)
    val initialMaxPerCreator = if (vibeFilter == "same_speaker") 15 else 1
    val relaxedMaxPerCreator = if (vibeFilter == "same_speaker") 15 else 2
    val remaining = scored.toMutableList()
    val selected = mutableListOf<DiscourseEpisode>()
    val creatorCounts = HashMap<String, Int>()
    var prevTheme: String? = null
    var prevPrevTheme: String? = null

    fun pickWithCap(cap: Int, limitTarget: Int) {
      while (selected.size < limitTarget && remaining.isNotEmpty()) {
        var chosenIdx = -1
        for (i in remaining.indices) {
          val cand = remaining[i]
          if ((creatorCounts[cand.creator] ?: 0) >= cap) continue
          val wouldTripleTheme =
            prevTheme != null &&
              prevPrevTheme != null &&
              cand.primaryTheme == prevTheme &&
              cand.primaryTheme == prevPrevTheme
          if (!wouldTripleTheme) {
            chosenIdx = i
            break
          }
        }
        if (chosenIdx < 0) {
          chosenIdx = remaining.indexOfFirst { (creatorCounts[it.creator] ?: 0) < cap }
        }
        if (chosenIdx < 0) break

        val picked = remaining.removeAt(chosenIdx)
        selected.add(picked.ep)
        creatorCounts[picked.creator] = (creatorCounts[picked.creator] ?: 0) + 1
        prevPrevTheme = prevTheme
        prevTheme = picked.primaryTheme
      }
    }

    pickWithCap(initialMaxPerCreator, targetLimit)
    if (selected.size < minOf(targetLimit, remaining.size + selected.size)) {
      pickWithCap(relaxedMaxPerCreator, targetLimit)
    }
    return selected
  }

  /**
   * Updates impression lifecycle when a shelf renders in a session epoch: increments
   * [impressionCount] once per sessionEpoch, keeps [engagedAt] intact, and sets 7-day cooldown
   * automatically when hitting [STICKY_MAX_IMPRESSIONS] unengaged.
   */
  fun advanceImpressionRecord(
    existing: RecommendationImpressionEntity?,
    shelfId: String,
    itemKey: String,
    sessionEpoch: Int,
    nowMs: Long = System.currentTimeMillis(),
  ): RecommendationImpressionEntity {
    val impKey = "${shelfId}::${itemKey}"
    if (existing == null) {
      return RecommendationImpressionEntity(
        impressionKey = impKey,
        itemKey = itemKey,
        shelfId = shelfId,
        impressionCount = 1,
        lastSessionEpoch = sessionEpoch,
        lastShownAt = nowMs,
      )
    }
    // Reset expired 7-day cooldown cleanly
    if (existing.cooldownUntilAt != null && existing.cooldownUntilAt <= nowMs) {
      return existing.copy(
        impressionCount = 1,
        lastSessionEpoch = sessionEpoch,
        lastShownAt = nowMs,
        cooldownUntilAt = null,
      )
    }
    // Same session window: don't burn another impression count when user switches tabs!
    if (existing.lastSessionEpoch >= sessionEpoch) {
      return existing
    }
    val nextCount = existing.impressionCount + 1
    val hitLimit = existing.engagedAt == null && nextCount >= STICKY_MAX_IMPRESSIONS
    return existing.copy(
      impressionCount = nextCount,
      lastSessionEpoch = sessionEpoch,
      lastShownAt = nowMs,
      cooldownUntilAt = if (hitLimit) nowMs + COOLDOWN_MS else existing.cooldownUntilAt,
    )
  }

  internal fun buildGenreChipsUi(profile: UnifiedInterestProfile): List<GenreChipUi> {
    val ranked =
      OshoGenreTaxonomy.ALL_L2_GENRES.map { g ->
        val rawScore = profile.normalizedThemes[g.id] ?: 0f
        val mode = profile.genrePreferenceModes[g.id] ?: "NORMAL"
        val effective =
          when (mode) {
            "BOOST" -> rawScore + 1.0f
            "MUTE" -> -2.0f
            else -> rawScore
          }
        GenreChipUi(genreId = g.id, label = g.shortLabel, score = effective, preferenceMode = mode)
      }
    val positives =
      ranked
        .filter { it.preferenceMode != "MUTE" && it.score > 0.05f }
        .sortedByDescending { it.score }
    val defaults =
      listOf(
          "meditation_mindfulness",
          "advaita_vedanta",
          "zen_taoism",
          "depth_psychology_jung",
          "neuroscience_cognition",
          "stoicism_resilience",
          "founders_entrepreneurship",
          "physics_cosmology",
          "world_literature_classics",
        )
        .mapNotNull { gid ->
          ranked.firstOrNull { it.genreId == gid && it.preferenceMode != "MUTE" }
        }
    return (positives + defaults).distinctBy { it.genreId }.take(12)
  }

  internal fun buildGenreDistribution(profile: UnifiedInterestProfile): Map<String, Float> {
    val l1Sums = LinkedHashMap<String, Float>()
    OshoGenreTaxonomy.ALL_L1_GENRES.forEach { l1Sums[it.title] = 0f }
    for (l2 in OshoGenreTaxonomy.ALL_L2_GENRES) {
      val s = (profile.normalizedThemes[l2.id] ?: 0f).coerceAtLeast(0f)
      val l1Title = OshoGenreTaxonomy.L1_BY_ID[l2.parentL1Id]?.title ?: continue
      l1Sums[l1Title] = (l1Sums[l1Title] ?: 0f) + s
    }
    val total = l1Sums.values.sum().coerceAtLeast(0.01f)
    return l1Sums.entries
      .filter { it.value > 0f }
      .sortedByDescending { it.value }
      .take(5)
      .associate { it.key to (it.value / total).coerceIn(0f, 1f) }
  }

  internal fun buildRoutinePlaylists(
    events: List<ListeningEventEntity>,
    progressList: List<PlaybackProgressEntity>,
    customPlaylists: List<CustomPlaylistEntity>,
    playlistTracks: List<PlaylistTrackEntity>,
    allSeriesLookup: Map<String, DiscourseSeries>,
    timeBucket: Int,
    nowMs: Long = System.currentTimeMillis(),
  ): List<RoutinePlaylistSuggestion> {
    fun formatLeftAt(posMs: Long, durMs: Long): String {
      val sec = (posMs / 1000L).coerceAtLeast(0L)
      val m = sec / 60L
      val h = m / 60L
      val mm = m % 60L
      val ss = sec % 60L
      val leftAt = if (h > 0) "%d:%02d:%02d".format(h, mm, ss) else "%d:%02d".format(m, ss)
      return if (durMs > posMs) {
        val remMin = ((durMs - posMs) / 60_000L).coerceAtLeast(1L)
        "Left at $leftAt • ${remMin}m left"
      } else "Left at $leftAt"
    }

    val timeBucketName =
      when (timeBucket) {
        0 -> "Morning"
        1 -> "Afternoon"
        else -> "Evening"
      }
    val out = mutableListOf<RoutinePlaylistSuggestion>()
    val usedSourceSlugs = HashSet<String>()
    val tracksByPlaylist = playlistTracks.groupBy { it.playlistId }
    val playlistById = customPlaylists.associateBy { it.playlistId }
    val progressByEp = progressList.associateBy { it.episodeSlug }

    val sameBucketEvents =
      events.filter {
        bucketForHour(it.hourOfDay) == timeBucket &&
          it.signalType != "SKIP_INSTANT" &&
          it.listenedMs >= 30_000L
      }
    val habitSeriesScores = HashMap<String, Double>()
    for (ev in sameBucketEvents) {
      val key =
        progressByEp[ev.episodeSlug]?.sourcePlaylistSlug?.takeIf { it.isNotBlank() }
          ?: ev.seriesSlug
      val ageDays = ((nowMs - ev.recordedAt).coerceAtLeast(0L) / 86_400_000.0)
      val w = exp(-ageDays / 21.0) * (1.0 + (ev.listenedMs / 600_000.0).coerceAtMost(3.0))
      habitSeriesScores[key] = (habitSeriesScores[key] ?: 0.0) + w
    }
    progressList
      .filter { it.lastHourBucket == timeBucket && it.positionMs >= 30_000L }
      .forEach { p ->
        val key = p.sourcePlaylistSlug.ifBlank { p.seriesSlug }
        habitSeriesScores[key] = (habitSeriesScores[key] ?: 0.0) + if (p.isCompleted) 1.4 else 2.2
      }

    val topHabitSlug = habitSeriesScores.entries.maxByOrNull { it.value }?.key
    if (!topHabitSlug.isNullOrBlank()) {
      val matchingProg =
        progressList
          .filter {
            (it.sourcePlaylistSlug == topHabitSlug || it.seriesSlug == topHabitSlug) &&
              !it.isCompleted
          }
          .maxByOrNull { it.lastPlayedAt }
          ?: progressList
            .filter { it.sourcePlaylistSlug == topHabitSlug || it.seriesSlug == topHabitSlug }
            .maxByOrNull { it.lastPlayedAt }

      if (topHabitSlug.startsWith("playlist:")) {
        val pid = topHabitSlug.removePrefix("playlist:")
        val pl = playlistById[pid]
        val plEps =
          tracksByPlaylist[pid]
            .orEmpty()
            .sortedBy { it.positionOrder }
            .map { it.toDiscourseEpisode() }
        if (pl != null && plEps.isNotEmpty()) {
          val resumeEp =
            matchingProg?.let { mp -> plEps.firstOrNull { it.slug == mp.episodeSlug } }
              ?: plEps.first()
          val posMs =
            if (matchingProg != null && !matchingProg.isCompleted) matchingProg.positionMs else 0L
          val leftOff =
            if (posMs > 0L) formatLeftAt(posMs, matchingProg?.durationMs ?: resumeEp.durationMs)
            else "${plEps.size} talks saved"
          val cls =
            OshoGenreClassifier.classify(
              title = "${pl.name} ${resumeEp.title}",
              creatorName = resumeEp.seriesTitle,
            )
          usedSourceSlugs.add(topHabitSlug)
          out.add(
            RoutinePlaylistSuggestion(
              id = "routine_$topHabitSlug",
              badge = "${timeBucketName.uppercase()} ROUTINE PLAYLIST",
              title = "$timeBucketName • ${pl.name}",
              subtitle = resumeEp.title,
              leftOffLabel = leftOff,
              timeBucket = timeBucket,
              sourceSlug = topHabitSlug,
              sourceTitle = pl.name,
              resumeEpisode = resumeEp.copy(startPositionMs = posMs),
              resumePositionMs = posMs,
              queue = plEps,
              imageUrl = resumeEp.imageUrl ?: pl.coverImageUrl,
              primaryGenreId = cls.primaryL2Id,
            )
          )
        }
      } else if (matchingProg != null) {
        val seriesObj = allSeriesLookup[topHabitSlug]
        val titleClean = seriesObj?.title ?: matchingProg.seriesTitle.ifBlank { topHabitSlug }
        val posMs = if (!matchingProg.isCompleted) matchingProg.positionMs else 0L
        val resumeEp =
          DiscourseEpisode(
            slug = matchingProg.episodeSlug,
            seriesSlug = matchingProg.seriesSlug,
            seriesTitle = titleClean,
            title = matchingProg.episodeTitle,
            index = 1,
            durationText = "",
            durationMs = matchingProg.durationMs,
            audioUrl = matchingProg.audioUrl,
            imageUrl = matchingProg.imageUrl ?: seriesObj?.imageUrl,
            sourceType =
              com.oshostream.app.data.model.inferSourceTypeFromSlug(matchingProg.episodeSlug),
            startPositionMs = posMs,
          )
        val leftOff =
          if (posMs > 0L) formatLeftAt(posMs, matchingProg.durationMs) else "Continue next episode"
        val cls = OshoGenreClassifier.classify(title = "$titleClean ${matchingProg.episodeTitle}")
        usedSourceSlugs.add(topHabitSlug)
        out.add(
          RoutinePlaylistSuggestion(
            id = "routine_habit_$topHabitSlug",
            badge = "YOUR ${timeBucketName.uppercase()} HABIT",
            title = "$timeBucketName: $titleClean",
            subtitle = matchingProg.episodeTitle,
            leftOffLabel = leftOff,
            timeBucket = timeBucket,
            sourceSlug = matchingProg.seriesSlug,
            sourceTitle = titleClean,
            resumeEpisode = resumeEp,
            resumePositionMs = posMs,
            queue = listOf(resumeEp),
            imageUrl = resumeEp.imageUrl,
            primaryGenreId = cls.primaryL2Id,
          )
        )
      }
    }

    progressList
      .filter { !it.isCompleted && it.positionMs >= 15_000L }
      .sortedByDescending { it.lastPlayedAt }
      .forEach { prog ->
        if (out.size >= 3) return@forEach
        val originKey = prog.sourcePlaylistSlug.ifBlank { prog.seriesSlug }
        if (!usedSourceSlugs.add(originKey)) return@forEach
        val originTitle = prog.sourcePlaylistTitle.ifBlank { prog.seriesTitle }.ifBlank { "Resume" }
        val queueEps =
          if (originKey.startsWith("playlist:")) {
            val pid = originKey.removePrefix("playlist:")
            tracksByPlaylist[pid]
              .orEmpty()
              .sortedBy { it.positionOrder }
              .map { it.toDiscourseEpisode() }
          } else emptyList()
        val resumeEp =
          queueEps.firstOrNull { it.slug == prog.episodeSlug }
            ?: DiscourseEpisode(
              slug = prog.episodeSlug,
              seriesSlug = prog.seriesSlug,
              seriesTitle = prog.seriesTitle,
              title = prog.episodeTitle,
              index = 1,
              durationText = "",
              durationMs = prog.durationMs,
              audioUrl = prog.audioUrl,
              imageUrl = prog.imageUrl,
              sourceType = com.oshostream.app.data.model.inferSourceTypeFromSlug(prog.episodeSlug),
              startPositionMs = prog.positionMs,
            )
        val badge =
          if (originKey.startsWith("playlist:")) "PLAYLIST • WHERE YOU LEFT OFF"
          else "WHERE YOU LEFT OFF"
        val cls = OshoGenreClassifier.classify(title = "$originTitle ${prog.episodeTitle}")
        out.add(
          RoutinePlaylistSuggestion(
            id = "resume_${originKey}_${prog.episodeSlug}",
            badge = badge,
            title = originTitle,
            subtitle = prog.episodeTitle,
            leftOffLabel = formatLeftAt(prog.positionMs, prog.durationMs),
            timeBucket = prog.lastHourBucket.takeIf { it >= 0 } ?: timeBucket,
            sourceSlug = originKey,
            sourceTitle = originTitle,
            resumeEpisode = resumeEp.copy(startPositionMs = prog.positionMs),
            resumePositionMs = prog.positionMs,
            queue = queueEps.ifEmpty { listOf(resumeEp) },
            imageUrl = resumeEp.imageUrl,
            primaryGenreId = cls.primaryL2Id,
          )
        )
      }

    return out
  }

  fun getThemeDef(id: String): UnifiedThemeDef? = themeById[id]

  internal fun channelDiscoveryLift(languageMeta: String): Float =
    when {
      languageMeta.contains("Related", true) -> 1.0f
      languageMeta.contains("Trending", true) -> 0.95f
      languageMeta.contains("New Match", true) -> 0.88f
      else -> 0.25f
    }

  internal fun channelDiscoveryFreshness(languageMeta: String): Float =
    when {
      languageMeta.contains("Trending", true) -> 0.95f
      languageMeta.contains("New Match", true) -> 0.90f
      else -> 0.40f
    }
}

class RecommendationEngine(
  private val dao: OshoDao,
  private val client: OshoWorldClient,
  private val youtubeClient: YouTubeSpokenClient,
  private val prefs: OshoPreferences? = null,
  private val discoveryRepository: DiscoveryCandidateRepository? = null,
  private val rssClient: PodcastRssClient = PodcastRssClient(client.httpClient),
) {
  fun similarSlugsForSeries(slug: String): List<String> =
    discoveryRepository?.similarSlugsForSeries(slug).orEmpty()

  @Volatile private var cachedQueueProfileKey: String = ""
  @Volatile private var cachedQueueProfileTsMs: Long = 0L
  @Volatile private var cachedQueueProfileValue: UnifiedInterestProfile? = null

  private suspend fun getQueueProfileCached(transitionSeeds: List<String>): UnifiedInterestProfile {
    val key = transitionSeeds.joinToString("|")
    val now = System.currentTimeMillis()
    cachedQueueProfileValue?.let { cached ->
      if (cachedQueueProfileKey == key && (now - cachedQueueProfileTsMs) < 45_000L) {
        return cached
      }
    }
    val built =
      runCatching { buildInterestProfileFromDao(transitionSeedKeys = transitionSeeds) }
        .getOrElse {
          RecommendationScoringBrain.buildInterestProfile(
            events = emptyList(),
            progressList = emptyList(),
            bookmarks = emptyList(),
            savedSeries = emptyList(),
            followedChannels = emptyList(),
            searchHistory = emptyList(),
            dislikedKeys = emptySet(),
            allSeriesLookup = emptyMap(),
            timeBucket =
              RecommendationScoringBrain.bucketForHour(
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
              ),
            onboardingThemes = prefs?.getOnboardingThemes() ?: emptySet(),
            onboardingLanguage = prefs?.onboardingLanguage ?: "all",
            onboardingAttentionMs = prefs?.onboardingAttentionMs ?: 0L,
          )
        }
    cachedQueueProfileKey = key
    cachedQueueProfileTsMs = now
    cachedQueueProfileValue = built
    return built
  }

  private fun extractYtVideoIdForQueue(ep: DiscourseEpisode): String? {
    val isYt =
      YouTubeSpokenClient.isYouTubeSlug(ep.slug) ||
        ep.seriesSlug.startsWith("yt") ||
        ep.audioUrl.startsWith("ytv:")
    if (!isYt) return null
    return ep.slug
      .removePrefix("ytv:")
      .removePrefix("ytc_ep:")
      .substringBefore(":")
      .ifBlank { ep.audioUrl.removePrefix("ytv:").substringBefore(":") }
      .takeIf { it.isNotBlank() }
  }

  private fun rankQueueWithSafeRelaxation(
    currentEpisode: DiscourseEpisode,
    candidates: List<DiscourseEpisode>,
    profile: UnifiedInterestProfile,
    disliked: Set<String>,
    excludeSlugs: Set<String>,
    completedSlugs: Set<String>,
    relatedIds: Set<String>,
    vibeFilter: String,
    limit: Int,
    refreshNonce: Int,
  ): List<DiscourseEpisode> {
    if (candidates.isEmpty()) return emptyList()
    val deduped = candidates.distinctBy { it.slug }
    var ranked =
      RecommendationScoringBrain.rankQueueRecommendations(
        currentEpisode = currentEpisode,
        candidates = deduped,
        profile = profile,
        dislikedKeys = disliked,
        excludeSlugs = excludeSlugs + completedSlugs,
        relatedTargetIds = relatedIds,
        vibeFilter = vibeFilter,
        maxResults = limit,
        refreshNonce = refreshNonce,
      )
    // If user heard/skipped many talks and strict exclusions left empty, widen within the SAME vibe
    // (keeping currentEpisode + explicitly queued/excluded + disliked excluded)
    if (ranked.isEmpty()) {
      ranked =
        RecommendationScoringBrain.rankQueueRecommendations(
          currentEpisode = currentEpisode,
          candidates = deduped,
          profile = profile,
          dislikedKeys = disliked,
          excludeSlugs = excludeSlugs + setOf(currentEpisode.slug),
          relatedTargetIds = relatedIds,
          vibeFilter = vibeFilter,
          maxResults = limit,
          refreshNonce = refreshNonce,
        )
    }
    // Final safety net for For You so clean valid talks never blank out due to heuristic threshold
    if (ranked.isEmpty() && vibeFilter == "best") {
      ranked =
        deduped
          .filter { ep ->
            ep.slug != currentEpisode.slug &&
              ep.slug !in excludeSlugs &&
              ep.slug !in disliked &&
              ep.seriesSlug !in disliked
          }
          .take(limit)
    }
    return ranked
  }

  private fun queueReasonText(
    vibeFilter: String,
    rawCreatorLabel: String,
    rankedEmpty: Boolean,
    attentionMedianMs: Long,
  ): String {
    val creatorLabel = rawCreatorLabel.ifBlank { "your listening" }
    val attentionMins = (attentionMedianMs / 60_000L).coerceAtLeast(1L)
    return when {
      vibeFilter == "same_speaker" && rankedEmpty -> "No other episodes from $creatorLabel found"
      vibeFilter == "same_speaker" -> "More from $creatorLabel"
      vibeFilter == "short" -> "Quick talks (under 25m)"
      vibeFilter == "deep" -> "Deep immersions (45m+) • ${attentionMins}m pace"
      else -> "Inspired by $creatorLabel"
    }
  }

  private fun buildQueueTransitionSeeds(ep: DiscourseEpisode): List<String> {
    val canonicalCreator = RecommendationScoringBrain.resolveCanonicalCreator(ep)
    val primaryTheme =
      RecommendationScoringBrain.detectThemes("${ep.seriesTitle} ${ep.title}")
        .firstOrNull()
        .orEmpty()
    return listOfNotNull(
      canonicalCreator.takeIf { it.isNotBlank() },
      ep.seriesSlug.takeIf { it.isNotBlank() },
      primaryTheme.takeIf { it.isNotBlank() },
    )
  }

  /**
   * Zero-network instant Phase-1 Up Next queue builder (<30ms) using in-memory Home fallback items
   * and local Room caches (creator cache, downloads, duration ranges, channel drops, cached YouTube
   * graph).
   */
  suspend fun buildInstantUpNextSeed(
    currentEpisode: DiscourseEpisode,
    excludeSlugs: Set<String>,
    vibeFilter: String = "best",
    homeFallbackPool: List<DiscourseEpisode> = emptyList(),
    limit: Int = 14,
  ): Pair<List<DiscourseEpisode>, String> =
    withContext(Dispatchers.IO) {
      val rawCreatorLabel =
        currentEpisode.seriesTitle
          .takeIf {
            it.isNotBlank() &&
              !it.equals("Talk", true) &&
              !it.equals("Audiobook", true) &&
              !it.equals("Podcast", true) &&
              !it.equals("Spoken Talk", true)
          }
          .orEmpty()
      val transitionSeeds = buildQueueTransitionSeeds(currentEpisode)
      val profile = getQueueProfileCached(transitionSeeds)
      val disliked = runCatching { dao.getDislikedKeys().toHashSet() }.getOrDefault(hashSetOf())
      val completedSlugs =
        runCatching {
            dao.getAllProgressList().filter { it.isCompleted }.map { it.episodeSlug }.toHashSet()
          }
          .getOrDefault(hashSetOf())
      val ytVid = extractYtVideoIdForQueue(currentEpisode)
      val boundedLimit = limit.coerceIn(10, 14)

      val creatorLookupHint =
        ytVid?.let { youtubeClient.peekCachedChannelHandle(it) }
          ?: currentEpisode.creatorHandle.takeIf { it.isNotBlank() }
          ?: currentEpisode.seriesSlug.takeIf { it.startsWith("ytch:") }?.removePrefix("ytch:")
          ?: currentEpisode.language.takeIf { it.startsWith("@") || it.startsWith("UC") }
      val effectiveCurrentForSeed =
        if (!creatorLookupHint.isNullOrBlank() && currentEpisode.creatorHandle.isBlank()) {
          currentEpisode.copy(creatorHandle = creatorLookupHint)
        } else {
          currentEpisode
        }
      val creatorQueryLabel = creatorLookupHint ?: rawCreatorLabel
      val localPool = coroutineScope {
        val creatorRoomDef = async {
          runCatching {
              dao
                .getCachedEpisodesByCreator(
                  effectiveCurrentForSeed.seriesSlug,
                  rawCreatorLabel.ifBlank { creatorQueryLabel },
                  40,
                )
                .map { episodeFromCacheRow(it) }
            }
            .getOrDefault(emptyList())
        }
        val downloadsDef = async {
          runCatching {
              dao.getAllDownloadsList().map { dl ->
                DiscourseEpisode(
                  slug = dl.episodeSlug,
                  seriesSlug = dl.seriesSlug,
                  seriesTitle = dl.seriesTitle,
                  title = dl.episodeTitle,
                  index = 1,
                  durationText = "",
                  durationMs = dl.durationMs,
                  audioUrl = dl.audioUrl,
                  imageUrl = dl.imageUrl,
                  sourceType = com.oshostream.app.data.model.inferSourceTypeFromSlug(dl.episodeSlug),
                )
              }
            }
            .getOrDefault(emptyList())
        }
        val rangeRoomDef = async {
          if (vibeFilter == "same_speaker") emptyList()
          else {
            val rows =
              when (vibeFilter) {
                "short" ->
                  runCatching { dao.getCachedEpisodesByDurationRange(180_000L, 1_500_000L, 60) }
                    .getOrDefault(emptyList())
                "deep" ->
                  runCatching { dao.getCachedEpisodesByDurationRange(2_700_000L, 43_200_000L, 60) }
                    .getOrDefault(emptyList())
                else ->
                  runCatching { dao.getRecentSpokenCachedEpisodes(60) }.getOrDefault(emptyList())
              }
            rows.map { episodeFromCacheRow(it) }
          }
        }
        val feedRoomDef = async {
          if (vibeFilter == "same_speaker") emptyList()
          else
            runCatching { dao.getChannelFeedItemsList(40).map { it.toDiscourseEpisode() } }
              .getOrDefault(emptyList())
        }
        val storedEdgesDef = async {
          if (vibeFilter == "same_speaker" || ytVid == null) emptyList()
          else
            runCatching { dao.getRelatedEdgesForSources(listOf(ytVid), 40) }
              .getOrDefault(emptyList())
        }

        val creatorRoom = creatorRoomDef.await()
        val dls = downloadsDef.await()
        val rangeEps = rangeRoomDef.await()
        val feedEps = feedRoomDef.await()
        val storedEdges = storedEdgesDef.await()

        if (vibeFilter == "same_speaker") {
          val matchingFallback =
            homeFallbackPool.filter {
              RecommendationScoringBrain.isSameCreatorEpisode(effectiveCurrentForSeed, it)
            }
          val matchingDls =
            dls.filter {
              RecommendationScoringBrain.isSameCreatorEpisode(effectiveCurrentForSeed, it)
            }
          (creatorRoom + matchingDls + matchingFallback).distinctBy { it.slug }
        } else {
          buildList {
              storedEdges.forEach { add(edgeToEpisode(it)) }
              addAll(homeFallbackPool)
              addAll(creatorRoom)
              addAll(dls)
              addAll(rangeEps)
              addAll(feedEps)
            }
            .distinctBy { it.slug }
        }
      }

      val relatedIds = if (ytVid != null) setOf(ytVid, "ytv:$ytVid") else emptySet()
      val ranked =
        rankQueueWithSafeRelaxation(
          currentEpisode = effectiveCurrentForSeed,
          candidates = localPool,
          profile = profile,
          disliked = disliked,
          excludeSlugs = excludeSlugs,
          completedSlugs = completedSlugs,
          relatedIds = relatedIds,
          vibeFilter = vibeFilter,
          limit = boundedLimit,
          refreshNonce = 0,
        )
      val reason =
        queueReasonText(
          vibeFilter = vibeFilter,
          rawCreatorLabel = rawCreatorLabel,
          rankedEmpty = ranked.isEmpty(),
          attentionMedianMs = profile.attentionProfile.globalAttentionMedianMs,
        )
      ranked to reason
    }

  companion object {
    private val OSHO_TITLE_VOLUME_REGEX =
      Regex(
        "(vol(?:ume)?\\.?[\\s\\-:_]*\\d+|part[\\s\\-:_]*\\d+|bhag[\\s\\-:_]*\\d+|#?\\d+[-–]\\d+)"
      )
    private val OSHO_TITLE_PAREN_REGEX = Regex("\\([^)]*\\)")
    val MASTER_THEMES =
      listOf(
        MasterTheme("gita", "Ashtavakra & Gita", "Maha Geeta, Geeta Darshan", "geeta"),
        MasterTheme("zen", "Zen & Tao", "Paradox, Silence & Spontaneity", "zen"),
        MasterTheme("tantra", "Tantra & Yoga", "Vigyan Bhairav, Alpha & Omega", "tantra"),
        MasterTheme("kabir", "Kabir & Bhakti", "Songs of Ecstasy & Devotion", "kabir"),
        MasterTheme("buddha", "Buddha & Dhammo", "Ess Dhammo, Heart Sutra", "buddha"),
        MasterTheme("krishna", "Krishna & Sufis", "Krishna Smriti, Sufi Mystics", "krishna"),
        MasterTheme("upanishad", "Upanishads", "Adhyatam, Isha, Katha", "upanishad"),
        MasterTheme("nanak", "Nanak & Mystics", "Ek Omkar, Meera, Farid", "nanak"),
      )
    const val TTL_PODCASTS_FRESH_MS = 2L * 60 * 60_000L
    const val TTL_DISCOURSES_AND_BOOKS_MS = 24L * 60 * 60_000L
    const val TTL_FOR_YOU_MS = 2L * 60 * 60_000L
    const val CURRENT_CACHE_SCHEMA_VERSION = 7

    fun poolCacheKey(languageFilter: String): String =
      when (languageFilter.lowercase()) {
        "channels",
        "podcasts_fresh" -> "podcasts_fresh"
        "osho",
        "discourses" -> "discourses"
        "audiobooks",
        "books" -> "books"
        "all",
        "for_you" -> "for_you"
        else -> "for_you_${languageFilter.lowercase()}"
      }

    fun poolTtlMs(languageFilter: String): Long =
      when (poolCacheKey(languageFilter)) {
        "discourses",
        "books" -> TTL_DISCOURSES_AND_BOOKS_MS
        else -> TTL_PODCASTS_FRESH_MS
      }
  }

  private val json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
  }

  private val sessionSoftSkipped = java.util.concurrent.ConcurrentHashMap<String, Long>()
  private val bgEnrichScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  @Volatile private var activeHomeFetchJob: Job? = null
  @Volatile private var activeBgEnrichJob: Job? = null

  fun markSessionSoftSkips(keys: Collection<String>) {
    val now = System.currentTimeMillis()
    keys.forEach { k -> if (k.isNotBlank()) sessionSoftSkipped[k] = now }
  }

  private fun activeSessionSoftSkips(nowMs: Long = System.currentTimeMillis()): Set<String> {
    val ttlMs = 20 * 60_000L
    return sessionSoftSkipped.entries
      .filter { nowMs - it.value <= ttlMs }
      .map { it.key }
      .toHashSet()
  }

  fun reRankCachedSnapshot(existing: HomeRecommendations): HomeRecommendations {
    val seed = (prefs?.recommendationRefreshNonce ?: 0) + 1
    fun <T> List<T>.rotateStep(step: Int): List<T> {
      if (size <= 2) return this
      val s = step.mod(size)
      return if (s == 0) this else drop(s) + take(s)
    }
    val rotatedMixes = existing.madeForYouMixes.rotateStep(seed)
    val rotatedTrending = existing.trendingPodcasts.rotateStep(seed * 2)
    val rotatedOsho = existing.bestOshoCollections.rotateStep(seed)
    val rotatedExplore = existing.exploreAdjacentItems.rotateStep(seed)
    val rotatedPreviews = existing.previewCards.rotateStep(seed)
    val nextHighlightMix =
      rotatedMixes.firstOrNull { it.id != existing.featuredLikeMix?.id }
        ?: rotatedMixes.firstOrNull()
    return existing.copy(
      madeForYouMixes = rotatedMixes,
      trendingPodcasts = rotatedTrending,
      bestOshoCollections = rotatedOsho,
      exploreAdjacentItems = rotatedExplore,
      previewCards = rotatedPreviews,
      featuredLikeMix = nextHighlightMix ?: existing.featuredLikeMix,
    )
  }

  suspend fun loadCachedHome(languageFilter: String): Pair<HomeRecommendations, Long>? =
    withContext(Dispatchers.IO) {
      val poolKey = poolCacheKey(languageFilter)
      val row =
        dao.getHomeFeedCache(poolKey)
          ?: dao.getHomeFeedCache("home_$languageFilter")
          ?: return@withContext null
      val decoded =
        runCatching { json.decodeFromString<HomeRecommendations>(row.payloadJson) }.getOrNull()
          ?: return@withContext null
      fun cleanBookList(list: List<DiscourseSeries>): List<DiscourseSeries> {
        val epRegex = Regex("""\b(?:ep(?:isode)?|e)\s*#?\d+\b""", RegexOption.IGNORE_CASE)
        return list
          .filterNot { epRegex.containsMatchIn(it.title) && it.slug.contains(":arch_") }
          .map { b ->
            val url = b.imageUrl.orEmpty()
            if (url.contains("archive.org/services/img/", ignoreCase = true))
              b.copy(imageUrl = null)
            else b
          }
          .distinctBy {
            com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug)
          }
      }
      val sanitized =
        decoded.copy(
          channelPicks =
            decoded.channelPicks.distinctBy { ch ->
              YouTubeSpokenClient.canonicalChannelKey(ch.channelId ?: ch.slug, ch.title)
            },
          audiobookPicks = cleanBookList(decoded.audiobookPicks),
          hindiAudiobooks = cleanBookList(decoded.hindiAudiobooks),
          englishAudiobooks = cleanBookList(decoded.englishAudiobooks),
        )
      sanitized to row.cachedAt
    }

  suspend fun saveCachedHome(languageFilter: String, rec: HomeRecommendations) =
    withContext(Dispatchers.IO) {
      runCatching {
        val now = System.currentTimeMillis()
        val encoded = json.encodeToString(rec)
        val poolKey = poolCacheKey(languageFilter)
        dao.upsertHomeFeedCache(
          HomeFeedCacheEntity(cacheKey = poolKey, payloadJson = encoded, cachedAt = now)
        )
        if (poolKey == "for_you") {
          // Preserve home_all key for Android Auto media browse compatibility
          dao.upsertHomeFeedCache(
            HomeFeedCacheEntity(cacheKey = "home_all", payloadJson = encoded, cachedAt = now)
          )
        }
      }
    }

  suspend fun recordShelfImpressions(rec: HomeRecommendations, forceNewEpoch: Boolean = false) =
    withContext(Dispatchers.IO) {
      runCatching {
        val now = System.currentTimeMillis()
        val sessionEpoch =
          prefs?.advanceSessionEpochIfNeeded(nowMs = now, forceAdvance = forceNewEpoch) ?: 1
        val existingByComposite = dao.getAllImpressions().associateBy { it.impressionKey }
        val updates = mutableListOf<RecommendationImpressionEntity>()

        fun track(shelfId: String, keys: List<String>) {
          keys.distinct().take(12).forEach { key ->
            if (key.isBlank()) return@forEach
            val comp = "${shelfId}::${key}"
            val prev = existingByComposite[comp]
            val next =
              RecommendationScoringBrain.advanceImpressionRecord(
                existing = prev,
                shelfId = shelfId,
                itemKey = key,
                sessionEpoch = sessionEpoch,
                nowMs = now,
              )
            if (
              prev == null ||
                next.lastSessionEpoch != prev.lastSessionEpoch ||
                next.impressionCount != prev.impressionCount
            ) {
              updates.add(next)
            }
          }
        }

        track("home_podcasts", rec.trendingPodcasts.map { it.slug })
        track(
          "home_channels",
          rec.channelPicks.filterNot { it.language.startsWith("Following") }.map { it.slug },
        )
        track("home_audiobooks", rec.audiobookPicks.map { it.slug })
        track("home_osho_best", rec.bestOshoCollections.map { it.slug })
        track("home_mixes", rec.madeForYouMixes.map { it.id })
        track("home_preview", rec.previewCards.map { it.episode.slug })
        track("home_yt_discourses", rec.youtubeDiscourses.map { it.slug })
        track("home_osho_standouts", rec.standoutOshoEpisodes.map { it.slug })
        val topHeroEp =
          HomeScoringRanker.pickFeaturedTodayEpisode(
            pool = (rec.trendingPodcasts + rec.channelEpisodes).distinctBy { it.slug },
            ctx =
              HeroRankingContext(
                timeBucket = rec.timeBucket,
                attentionMedianMs = rec.attentionMedianMs,
                hindiRatio = rec.hindiRatio,
                preferredThemes = rec.preferredThemes,
                bouncedCreatorKeys = rec.bouncedCreatorKeys,
                fatiguedHeroSlugs = rec.fatiguedHeroSlugs,
                recentHeroSlugs = rec.recentHeroSlugs,
              ),
          )
        topHeroEp?.slug?.let { track("home_hero", listOf(it)) }
        rec.previewCards.firstOrNull()?.episode?.slug?.let { track("home_inquiry", listOf(it)) }

        if (updates.isNotEmpty()) {
          dao.upsertImpressions(updates)
        }
      }
    }

  suspend fun computeInstantRecommendations(
    languageFilter: String,
    preloadedCatalog: List<DiscourseSeries> = emptyList(),
  ): HomeRecommendations =
    withContext(Dispatchers.IO) {
      val allSeries = preloadedCatalog
      val events = dao.getListeningEvents()
      val progressList = dao.getAllProgressList()
      val bookmarks = dao.getAllBookmarksList()
      val savedSeries = dao.getSavedSeriesList()
      val followedChannels = dao.getFollowedChannelsList()
      val searchHistory = dao.getSearchHistoryList()
      val disliked = dao.getDislikedKeys().toHashSet()
      val impressions = dao.getAllImpressions()
      val impByItem = impressions.associateBy { it.itemKey }
      val relatedEdges = runCatching { dao.getAllRelatedEdges(120) }.getOrDefault(emptyList())

      val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
      val timeBucket = RecommendationScoringBrain.bucketForHour(currentHour)
      val greeting = greetingForBucket(timeBucket)

      val seriesLookup = allSeries.associateBy { it.slug }
      val cachedEpisodes = runCatching { dao.getGenreTaggedEpisodes(180) }.getOrDefault(emptyList())
      val entityEdges = runCatching { dao.getRecentEntityEdges(200) }.getOrDefault(emptyList())
      val customPlaylists = runCatching { dao.getAllPlaylistsList() }.getOrDefault(emptyList())
      val plTracksList = runCatching { dao.getAllPlaylistTracksList() }.getOrDefault(emptyList())
      val profile =
        buildInterestProfileFromDao(
          seriesLookup = seriesLookup,
          timeBucket = timeBucket,
          events = events,
          progressList = progressList,
          bookmarks = bookmarks,
          savedSeries = savedSeries,
          followedChannels = followedChannels,
          searchHistory = searchHistory,
          disliked = disliked,
          cachedEpisodes = cachedEpisodes,
          entityEdges = entityEdges,
          customPlaylists = customPlaylists,
          plTracksList = plTracksList,
        )
      val routinePlaylists =
        RecommendationScoringBrain.buildRoutinePlaylists(
          events = events,
          progressList = progressList,
          customPlaylists = customPlaylists,
          playlistTracks = plTracksList,
          allSeriesLookup = seriesLookup,
          timeBucket = timeBucket,
        )
      val activeGenres = RecommendationScoringBrain.buildGenreChipsUi(profile)
      val genreDist = RecommendationScoringBrain.buildGenreDistribution(profile)
      val banditStatsMap =
        runCatching { dao.getCreatorBanditStats(200) }
          .getOrDefault(emptyList())
          .associate { it.creatorKey.lowercase().trim() to (it.alpha to it.beta) }
      val personalizationCtx =
        HomeScoringRanker.buildPersonalizationContext(
          profile = profile,
          progressList = progressList,
          dislikedKeys = disliked,
          seriesCatalogBySlug = seriesLookup,
          followedChannelIds = followedChannels.map { it.channelId }.toSet(),
          creatorBanditAlphaBeta = banditStatsMap,
        )
      val adoptedSlugs = buildAdoptedSlugSet(progressList, savedSeries, followedChannels)

      val bookLang =
        if (languageFilter == "hindi" || languageFilter == "english") languageFilter else "all"
      val cachedBundleInstant =
        runCatching { discoveryRepository?.getCachedBundleSnapshot() }.getOrNull()
      val instantBundleBooks =
        cachedBundleInstant
          ?.audiobooks
          ?.mapNotNull { dto ->
            discoveryRepository?.let { repo -> with(repo) { dto.toDiscourseSeries() } }
          }
          .orEmpty()
      val instantBooks =
        if (languageFilter == "channels") emptyList()
        else
          (instantBundleBooks + YouTubeSpokenClient.curatedAudiobooksForLanguage(bookLang))
            .distinctBy { it.slug }
            .filterNot { it.slug in disliked }

      val instantHindiBooks =
        instantBooks.filter {
          it.language.contains("hindi", true) ||
            it.slug.startsWith("yts:hindi:") ||
            it.title.any { c -> c in '\u0900'..'\u097F' }
        }
      val instantEnglishBooks =
        instantBooks.filterNot {
          it.language.contains("hindi", true) ||
            it.slug.startsWith("yts:hindi:") ||
            it.title.any { c -> c in '\u0900'..'\u097F' }
        }
      val instantBookPlaylists = instantBooks.filter { it.episodeCount >= 3 }

      val relatedChannels = extractChannelsFromRelatedGraph(relatedEdges)
      val instantBundleChannels =
        cachedBundleInstant
          ?.channels
          ?.mapNotNull { dto ->
            discoveryRepository?.let { repo -> with(repo) { dto.toDiscourseSeries() } }
          }
          .orEmpty()
      val instantChannels =
        buildDynamicChannelPicks(
          languageFilter = languageFilter,
          followedChannels = followedChannels,
          discoveredChannels = relatedChannels + instantBundleChannels,
          resolvedAvatars = emptyMap(),
          profile = profile,
          impressionsByKey = impByItem,
          dislikedKeys = disliked,
          refreshNonce = prefs?.recommendationRefreshNonce ?: 0,
        )
      val instantTrending =
        cachedBundleInstant
          ?.let { b ->
            discoveryRepository?.let { repo ->
              with(repo) { (b.trendingPodcasts + b.podcastsFresh).map { it.toDiscourseEpisode() } }
            }
          }
          .orEmpty()
          .distinctBy { it.slug }
          .take(20)
      val instantYtDiscourses =
        cachedBundleInstant
          ?.let { b ->
            discoveryRepository?.let { repo ->
              with(repo) { b.youtubeDiscourses.map { it.toDiscourseEpisode() } }
            }
          }
          .orEmpty()
      val instantShows =
        runCatching { dao.getDiscoveredShows(80).map { it.toDiscourseSeries() } }
          .getOrDefault(emptyList())
      val instantChannelEps =
        runCatching { dao.getChannelFeedItemsList(40).map { it.toDiscourseEpisode() } }
          .getOrDefault(emptyList())

      val dedupedCatalog = deduplicateSeriesFamily(allSeries).filterNot { it.slug in disliked }
      val rankedOsho =
        rankOshoCatalog(
          catalog = dedupedCatalog,
          languageFilter = languageFilter,
          profile = profile,
          impressionsByKey = impByItem,
          adoptedSlugs = adoptedSlugs,
          dislikedKeys = disliked,
          relatedEdges = relatedEdges,
          refreshNonce = prefs?.recommendationRefreshNonce ?: 0,
        )
      val quickListens = rankedOsho.filter { it.episodeCount in 1..15 }.take(10)
      val deepDives = rankedOsho.filter { it.episodeCount >= 25 }.take(10)
      val bestOsho = rankedOsho.take(8)
      val recentProgress = progressList.firstOrNull()
      val stats = computeStats(events, progressList)
      val instantVariationSeed = prefs?.recommendationRefreshNonce ?: 0
      val mixes =
        buildCrossSourceMadeForYouMixes(
          rankedOsho,
          instantBooks,
          instantChannels,
          timeBucket,
          profile,
          instantVariationSeed,
        )
      val cachedEpsAsEpisodes =
        cachedEpisodes.map { c ->
          DiscourseEpisode(
            slug = c.slug,
            seriesSlug = c.seriesSlug,
            seriesTitle = c.seriesTitle,
            title = c.title,
            index = c.episodeIndex,
            durationText = c.durationText,
            durationMs = c.durationMs,
            audioUrl = c.audioUrl,
            imageUrl = c.imageUrl,
            description = c.description,
            language = c.language,
            sourceType = com.oshostream.app.data.model.inferSourceTypeFromSlug(c.slug),
            primaryGenreId = c.primaryGenreId,
            subGenres = c.subGenresCsv.split(',').filter { it.isNotBlank() },
            tags = c.tagsCsv.split(',').filter { it.isNotBlank() },
            youtubeCategory = c.youtubeCategory,
            spokenFormat = c.spokenFormat,
            likeRatio = c.likeRatio,
          )
        }
      val bridgePairs =
        buildCrossSourceBridgePairs(rankedOsho, emptyList(), cachedEpsAsEpisodes, profile)
      val (exploreEps, exploreTitle) =
        buildExploreAdjacentPicks(cachedEpsAsEpisodes, relatedEdges, profile, impByItem, disliked)
      val (entityLabel, entityEps) =
        buildFeaturedEntityCarousel(
          entityEdges,
          cachedEpsAsEpisodes,
          profile,
          disliked,
          instantVariationSeed,
        )
      val (likeSeedTitle, likeMix) =
        buildFeaturedLikeHighlight(
          progressList,
          mixes,
          rankedOsho,
          cachedEpsAsEpisodes,
          recentProgress,
          instantVariationSeed,
        )

      val fatiguedHeroInstant =
        impressions
          .filter {
            it.shelfId == "home_hero" &&
              it.engagedAt == null &&
              (it.impressionCount >= 2 || (it.cooldownUntilAt ?: 0L) > System.currentTimeMillis())
          }
          .map { it.itemKey }
          .toSet()
      val recentHeroInstant =
        impressions
          .filter { it.shelfId == "home_hero" && it.engagedAt == null && it.impressionCount >= 1 }
          .map { it.itemKey }
          .toSet()

      val creatorBanditsInstant =
        runCatching { dao.getCreatorBanditStats(200) }.getOrDefault(emptyList())
      val windowEpochInstant = SelfLearningBanditEngine.windowEpoch12h()
      val watchRatioInstant =
        SelfLearningBanditEngine.computeWatchVsListenRatio(
          creatorBanditsInstant,
          SelfLearningBanditEngine.isNightWindow(),
        )
      val banditMapInstant =
        creatorBanditsInstant.associate { it.creatorKey to (it.alpha to it.beta) }

      HomeRecommendations(
        timeGreeting = greeting,
        madeForYouMixes = mixes,
        previewCards = emptyList(),
        audiobookPicks = instantBooks,
        hindiAudiobooks =
          instantHindiBooks.ifEmpty { YouTubeSpokenClient.curatedAudiobooksForLanguage("hindi") },
        englishAudiobooks =
          instantEnglishBooks.ifEmpty {
            YouTubeSpokenClient.curatedAudiobooksForLanguage("english")
          },
        audiobookPlaylists = instantBookPlaylists,
        channelPicks = instantChannels,
        channelEpisodes = instantChannelEps,
        trendingPodcasts = instantTrending,
        discoveredShows = instantShows,
        youtubeDiscourses =
          (instantYtDiscourses +
              cachedEpsAsEpisodes.filter {
                val role =
                  YouTubeSpokenClient.channelRoleForHandle(
                    it.creatorHandle.ifBlank { it.seriesSlug }
                  )
                SpokenContentPurityGate.isCleanDiscourseEpisode(it, role)
              })
            .distinctBy { it.slug }
            .take(12),
        bestOshoCollections = bestOsho,
        becauseSeriesTitle = recentProgress?.seriesTitle,
        becauseSeries =
          buildBecauseShelf(recentProgress, rankedOsho, relatedEdges, instantBooks, disliked),
        quickListens = quickListens,
        deepDives = deepDives,
        stats = stats,
        routinePlaylists = routinePlaylists,
        crossSourceBridgePairs = bridgePairs,
        exploreAdjacentItems = exploreEps,
        exploreAdjacentGenreTitle = exploreTitle,
        activeUserGenres = activeGenres,
        genreDistribution = genreDist,
        becauseReasonLabel = buildBecauseReasonLabel(recentProgress, entityEdges),
        featuredEntityName = entityLabel,
        featuredEntityEpisodes = entityEps,
        featuredLikeSeedTitle = likeSeedTitle,
        featuredLikeMix = likeMix,
        timeBucket = timeBucket,
        attentionMedianMs = profile.attentionProfile.contextualMedianMs,
        hindiRatio = profile.hindiRatio,
        preferredThemes = profile.topThemes.take(4),
        bouncedCreatorKeys = profile.cooledDownCreators + profile.dislikedCreators,
        fatiguedHeroSlugs = fatiguedHeroInstant,
        recentHeroSlugs = recentHeroInstant,
        windowEpoch12h = windowEpochInstant,
        watchVsListenRatio = watchRatioInstant,
        creatorBanditAlphaBeta = banditMapInstant,
      )
    }

  suspend fun computeHomeRecommendations(
    languageFilter: String,
    forceRefresh: Boolean = false,
    deprioritizeSlugs: Set<String> = emptySet(),
    fastBudgetMs: Long = 2_200L,
    onPartialUpdate: (HomeRecommendations) -> Unit = {},
  ): HomeRecommendations =
    withContext(Dispatchers.IO) {
      val tRecStart = System.currentTimeMillis()
      val catalogLang =
        if (languageFilter == "hindi" || languageFilter == "english") languageFilter else "all"
      val allSeries = client.fetchCatalogSeries(catalogLang)
      val tAfterCatalog = System.currentTimeMillis()
      val fastBudgetMsEffective = fastBudgetMs.coerceAtLeast(250L)
      val events: List<ListeningEventEntity>
      val progressList: List<PlaybackProgressEntity>
      val bookmarks: List<BookmarkEntity>
      val savedSeries: List<SavedSeriesEntity>
      val followedChannels: List<FollowedChannelEntity>
      val searchHistory: List<SearchHistoryEntity>
      val disliked: HashSet<String>
      val allImpressions: List<RecommendationImpressionEntity>
      val cachedEpisodes: List<EpisodeCacheEntity>
      val entityEdges: List<EntityEdgeEntity>
      val customPlaylists: List<CustomPlaylistEntity>
      val plTracksList: List<PlaylistTrackEntity>
      val relatedEdgesInit: List<YouTubeRelatedEntity>
      val persistedCleanChannels: List<DiscourseSeries>
      val creatorBandits: List<CreatorBanditStatsEntity>
      val topicVectors: List<UserTopicVectorEntity>
      val cachedBundleSeed: DiscoveryHomeBundleDto?
      coroutineScope {
        val eventsDef = async { dao.getListeningEvents() }
        val progressDef = async { dao.getAllProgressList() }
        val bookmarksDef = async { dao.getAllBookmarksList() }
        val savedDef = async { dao.getSavedSeriesList() }
        val followedDef = async { dao.getFollowedChannelsList() }
        val searchDef = async { dao.getSearchHistoryList() }
        val dislikedDef = async { dao.getDislikedKeys().toHashSet() }
        val impDef = async { dao.getAllImpressions() }
        val cachedEpDef = async {
          runCatching { dao.getGenreTaggedEpisodes(200) }.getOrDefault(emptyList())
        }
        val entityDef = async {
          runCatching { dao.getRecentEntityEdges(220) }.getOrDefault(emptyList())
        }
        val plDef = async { runCatching { dao.getAllPlaylistsList() }.getOrDefault(emptyList()) }
        val plTracksDef = async {
          runCatching { dao.getAllPlaylistTracksList() }.getOrDefault(emptyList())
        }
        val relatedDef = async {
          runCatching { dao.getAllRelatedEdges(200) }.getOrDefault(emptyList())
        }
        val cleanChDef = async {
          runCatching {
              dao.getCleanDiscoveredChannels(maxSlopScore = 0.25f, limit = 30).map { ch ->
                DiscourseSeries(
                  slug = "ytch:${ch.channelHandle}",
                  title = ch.channelName,
                  language = "${ch.language.replaceFirstChar { it.uppercase() }} • Discovered",
                  episodeCount = 0,
                  imageUrl = ch.avatarUrl,
                  sourceType = ContentSource.YOUTUBE_CHANNEL,
                  channelId = ch.channelHandle,
                  channelName = ch.channelName,
                )
              }
            }
            .getOrDefault(emptyList())
        }
        val banditsDef = async {
          runCatching { dao.getCreatorBanditStats(200) }.getOrDefault(emptyList())
        }
        val topicsDef = async {
          runCatching { dao.getUserTopicVectors(48) }.getOrDefault(emptyList())
        }
        val bundleSeedDef = async {
          runCatching { discoveryRepository?.getCachedBundleSnapshot() }.getOrNull()
        }
        events = eventsDef.await()
        progressList = progressDef.await()
        bookmarks = bookmarksDef.await()
        savedSeries = savedDef.await()
        followedChannels = followedDef.await()
        searchHistory = searchDef.await()
        disliked = dislikedDef.await()
        allImpressions = impDef.await()
        cachedEpisodes = cachedEpDef.await()
        entityEdges = entityDef.await()
        customPlaylists = plDef.await()
        plTracksList = plTracksDef.await()
        relatedEdgesInit = relatedDef.await()
        persistedCleanChannels = cleanChDef.await()
        creatorBandits = banditsDef.await()
        topicVectors = topicsDef.await()
        cachedBundleSeed = bundleSeedDef.await()
      }
      val impByItem = allImpressions.associateBy { it.itemKey }
      val adoptedSlugs = buildAdoptedSlugSet(progressList, savedSeries, followedChannels)

      val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
      val timeBucket = RecommendationScoringBrain.bucketForHour(currentHour)
      val greeting = greetingForBucket(timeBucket)
      val refreshNonce = prefs?.recommendationRefreshNonce ?: 0
      val sessionEpoch = prefs?.recommendationSessionEpoch ?: 1
      val variationSeed = ((sessionEpoch - 1) / 2) + refreshNonce

      val seriesLookup = allSeries.associateBy { it.slug }
      val profile =
        buildInterestProfileFromDao(
          seriesLookup = seriesLookup,
          timeBucket = timeBucket,
          events = events,
          progressList = progressList,
          bookmarks = bookmarks,
          savedSeries = savedSeries,
          followedChannels = followedChannels,
          searchHistory = searchHistory,
          disliked = disliked,
          cachedEpisodes = cachedEpisodes,
          entityEdges = entityEdges,
          customPlaylists = customPlaylists,
          plTracksList = plTracksList,
        )
      val routinePlaylists =
        RecommendationScoringBrain.buildRoutinePlaylists(
          events = events,
          progressList = progressList,
          customPlaylists = customPlaylists,
          playlistTracks = plTracksList,
          allSeriesLookup = seriesLookup,
          timeBucket = timeBucket,
        )
      val activeGenres = RecommendationScoringBrain.buildGenreChipsUi(profile)
      val genreDist = RecommendationScoringBrain.buildGenreDistribution(profile)
      val banditStatsMap =
        creatorBandits.associate { it.creatorKey.lowercase().trim() to (it.alpha to it.beta) }
      val personalizationCtx =
        HomeScoringRanker.buildPersonalizationContext(
          profile = profile,
          progressList = progressList,
          dislikedKeys = disliked,
          seriesCatalogBySlug = seriesLookup,
          followedChannelIds = followedChannels.map { it.channelId }.toSet(),
          creatorBanditAlphaBeta = banditStatsMap,
        )

      val tAfterProfile = System.currentTimeMillis()
      var relatedEdges = relatedEdgesInit
      val dedupedCatalog = deduplicateSeriesFamily(allSeries).filterNot { it.slug in disliked }
      val rankedOsho =
        rankOshoCatalog(
          catalog = dedupedCatalog,
          languageFilter = languageFilter,
          profile = profile,
          impressionsByKey = impByItem,
          adoptedSlugs = adoptedSlugs,
          dislikedKeys = disliked,
          relatedEdges = relatedEdges,
          refreshNonce = refreshNonce,
          deprioritizeSlugs = deprioritizeSlugs,
        )

      val recentSeries = progressList.firstOrNull()
      val oshoPoolForShelves =
        if (forceRefresh && refreshNonce > 0 && rankedOsho.size > 8) {
          val offset = (refreshNonce * 4) % (rankedOsho.size - 4).coerceAtLeast(1)
          (rankedOsho.drop(offset) + rankedOsho.take(offset)).distinctBy { it.slug }
        } else rankedOsho
      val quickListens = oshoPoolForShelves.filter { it.episodeCount in 1..15 }.take(12)
      val deepDives = oshoPoolForShelves.filter { it.episodeCount >= 25 }.take(12)
      val bestOsho = oshoPoolForShelves.take(8)
      val stats = computeStats(events, progressList)
      val bookLang =
        if (languageFilter == "hindi" || languageFilter == "english") languageFilter else "all"
      val seedBundleBooks =
        cachedBundleSeed
          ?.audiobooks
          ?.mapNotNull { dto ->
            discoveryRepository?.let { repo -> with(repo) { dto.toDiscourseSeries() } }
          }
          ?.filter { bookLang == "all" || it.language.contains(bookLang, ignoreCase = true) }
          .orEmpty()
      val seedBundleChannels =
        cachedBundleSeed
          ?.channels
          ?.mapNotNull { dto ->
            discoveryRepository?.let { repo -> with(repo) { dto.toDiscourseSeries() } }
          }
          .orEmpty()
      val initialBooks =
        if (languageFilter == "channels") emptyList()
        else
          (seedBundleBooks + YouTubeSpokenClient.curatedAudiobooksForLanguage(bookLang))
            .distinctBy { it.slug }
            .filterNot { it.slug in disliked }
      val relatedChannelsInit =
        (extractChannelsFromRelatedGraph(relatedEdges) +
            persistedCleanChannels +
            seedBundleChannels)
          .distinctBy { it.channelId ?: it.slug }
      val initialChannels =
        buildDynamicChannelPicks(
          languageFilter = languageFilter,
          followedChannels = followedChannels,
          discoveredChannels = relatedChannelsInit,
          resolvedAvatars = emptyMap(),
          profile = profile,
          impressionsByKey = impByItem,
          dislikedKeys = disliked,
          refreshNonce = refreshNonce,
        )
      val initialDiscourseChannels =
        YouTubeSpokenClient.discourseChannelsForLanguage(
            if (languageFilter == "hindi" || languageFilter == "english") languageFilter else "all"
          )
          .map { cur ->
            DiscourseSeries(
              slug = "ytch:${cur.channelHandleOrId}",
              title = cur.title,
              language = "${cur.language.replaceFirstChar { it.uppercase() }} • ${cur.subtitle}",
              episodeCount = 0,
              imageUrl = youtubeClient.getCachedChannelAvatar(cur.channelHandleOrId),
              sourceType = ContentSource.YOUTUBE_CHANNEL,
              channelId = cur.channelHandleOrId,
              channelName = cur.title,
            )
          }
      val mixes =
        buildCrossSourceMadeForYouMixes(
          rankedOsho,
          initialBooks,
          initialChannels,
          timeBucket,
          profile,
          variationSeed,
        )

      val initialDiscoveredShows =
        runCatching {
            val rawInit = dao.getDiscoveredShows(80)
            val badInit =
              rawInit
                .filter { ent ->
                  !SpokenContentPurityGate.isStrictSpokenShowPlaylist(ent.toDiscourseSeries()) ||
                    SpokenContentPurityGate.isSuspectedFanCompilationPlaylist(
                      ent.title,
                      ent.parentChannelName,
                    )
                }
                .map { it.playlistSlug }
            if (badInit.isNotEmpty()) {
              dao.deleteDiscoveredShowsBySlugs(badInit)
            }
            val cleanInit =
              rawInit
                .filterNot { it.playlistSlug in badInit }
                .map { it.toDiscourseSeries() }
                .filter { show ->
                  show.slug !in disliked &&
                    (languageFilter == "all" ||
                      languageFilter == "channels" ||
                      show.language.equals(languageFilter, ignoreCase = true) ||
                      show.language.equals("playlist", ignoreCase = true))
                }
            val perCreator = HashMap<String, Int>()
            buildList {
                cleanInit.forEach { s ->
                  val k = (s.channelId ?: s.channelName ?: s.slug).lowercase()
                  val cnt = perCreator[k] ?: 0
                  if (cnt < 2) {
                    add(s)
                    perCreator[k] = cnt + 1
                  }
                }
              }
              .take(16)
          }
          .getOrDefault(emptyList())

      val fatiguedHeroSlugs =
        allImpressions
          .filter {
            it.shelfId == "home_hero" &&
              it.engagedAt == null &&
              (it.impressionCount >= 2 || (it.cooldownUntilAt ?: 0L) > System.currentTimeMillis())
          }
          .map { it.itemKey }
          .toSet()
      val recentHeroSlugs =
        allImpressions
          .filter { it.shelfId == "home_hero" && it.engagedAt == null && it.impressionCount >= 1 }
          .map { it.itemKey }
          .toSet()
      val heroBouncedCreators = profile.cooledDownCreators + profile.dislikedCreators
      val windowEpoch12h = SelfLearningBanditEngine.windowEpoch12h()
      val isNightWin = SelfLearningBanditEngine.isNightWindow()
      val watchVsListenRatio =
        SelfLearningBanditEngine.computeWatchVsListenRatio(creatorBandits, isNightWin)
      val banditAlphaBetaMap = creatorBandits.associate { it.creatorKey to (it.alpha to it.beta) }
      var ytmCategoriesSnapshot: List<YouTubePodcastCategoryChip> = emptyList()
      var ytmShelvesSnapshot: List<YouTubePodcastShelf> = emptyList()
      val cachedPersonalHome =
        if (prefs?.offlineModeEnabled != true && languageFilter != "osho" && languageFilter != "audiobooks") {
          youtubeClient.getCachedPersonalizedHomeFeed()
        } else null
      var personalFeedSnapshot: List<DiscourseEpisode> = cachedPersonalHome?.episodes.orEmpty()
      var personalChipsSnapshot: List<com.oshostream.app.data.model.YouTubeHomeChip> =
        cachedPersonalHome?.chips.orEmpty()
      var isPersonalYouTubeActiveSnapshot: Boolean =
        cachedPersonalHome?.isFromAuthenticatedYouTube == true
      var ytmShowsSnapshot: List<DiscourseSeries> = emptyList()
      val seedTrending =
        cachedBundleSeed
          ?.let { b ->
            discoveryRepository?.let { repo ->
              with(repo) { (b.trendingPodcasts + b.podcastsFresh).map { it.toDiscourseEpisode() } }
            }
          }
          .orEmpty()
          .distinctBy { it.slug }
          .take(20)
      val seedYtDiscourses =
        cachedBundleSeed
          ?.let { b ->
            discoveryRepository?.let { repo ->
              with(repo) { b.youtubeDiscourses.map { it.toDiscourseEpisode() } }
            }
          }
          .orEmpty()
          .take(12)
      val seedHindiBooks =
        initialBooks
          .filter {
            it.language.contains("hindi", true) ||
              it.slug.startsWith("yts:hindi:") ||
              it.title.any { c -> c in '\u0900'..'\u097F' }
          }
          .ifEmpty { YouTubeSpokenClient.curatedAudiobooksForLanguage("hindi") }
      val seedEnglishBooks =
        initialBooks
          .filterNot {
            it.language.contains("hindi", true) ||
              it.slug.startsWith("yts:hindi:") ||
              it.title.any { c -> c in '\u0900'..'\u097F' }
          }
          .ifEmpty { YouTubeSpokenClient.curatedAudiobooksForLanguage("english") }
      val seedChannelEps =
        runCatching { dao.getChannelFeedItemsList(30).map { it.toDiscourseEpisode() } }
          .getOrDefault(emptyList())

      var currentSnapshot =
        HomeRecommendations(
          timeGreeting = greeting,
          madeForYouMixes = mixes,
          audiobookPicks = initialBooks,
          hindiAudiobooks = seedHindiBooks,
          englishAudiobooks = seedEnglishBooks,
          audiobookPlaylists = initialBooks.filter { it.episodeCount >= 3 },
          channelPicks = initialChannels,
          channelEpisodes = seedChannelEps,
          trendingPodcasts = seedTrending,
          discourseChannels = initialDiscourseChannels,
          discoveredShows = initialDiscoveredShows,
          youtubeDiscourses = seedYtDiscourses,
          bestOshoCollections = bestOsho,
          becauseSeriesTitle = recentSeries?.seriesTitle,
          becauseSeries =
            buildBecauseShelf(recentSeries, rankedOsho, relatedEdges, initialBooks, disliked),
          quickListens = quickListens,
          deepDives = deepDives,
          stats = stats,
          routinePlaylists = routinePlaylists,
          activeUserGenres = activeGenres,
          genreDistribution = genreDist,
          becauseReasonLabel = buildBecauseReasonLabel(recentSeries, entityEdges),
          timeBucket = timeBucket,
          attentionMedianMs = profile.attentionProfile.contextualMedianMs,
          hindiRatio = profile.hindiRatio,
          preferredThemes = profile.topThemes.take(4),
          bouncedCreatorKeys = heroBouncedCreators,
          fatiguedHeroSlugs = fatiguedHeroSlugs,
          recentHeroSlugs = recentHeroSlugs,
          windowEpoch12h = windowEpoch12h,
          watchVsListenRatio = watchVsListenRatio,
          creatorBanditAlphaBeta = banditAlphaBetaMap,
        )

      val publishMutex = Mutex()
      suspend fun publish(update: (HomeRecommendations) -> HomeRecommendations) {
        val emitted =
          publishMutex.withLock {
            currentSnapshot = update(currentSnapshot)
            currentSnapshot
          }
        onPartialUpdate(emitted)
      }

      // Prepare dynamic topic & creator-adjacency hints from unified Osho + YouTube + Search
      // profile
      val topThemeDef =
        profile.topThemes.firstOrNull()?.let { RecommendationScoringBrain.getThemeDef(it) }
      val secondThemeDef =
        profile.topThemes.getOrNull(1)?.let { RecommendationScoringBrain.getThemeDef(it) }
      val topicHint = topThemeDef?.audiobookHint
      val secondaryTopics = listOfNotNull(secondThemeDef?.audiobookHint)
      val recentYtCreators =
        (progressList
            .filter {
              YouTubeSpokenClient.isYouTubeSlug(it.episodeSlug) || it.seriesSlug.startsWith("yt")
            }
            .sortedByDescending { it.lastPlayedAt }
            .map { it.seriesTitle } + followedChannels.map { it.channelName })
          .map { it.trim() }
          .filter {
            it.length >= 3 && !it.equals("Audiobook", true) && !it.equals("Podcast Channel", true)
          }
          .distinct()
      val listenLaterTracks =
        runCatching { dao.getTracksForPlaylist(LISTEN_LATER_PLAYLIST_ID) }.getOrDefault(emptyList())
      val listenLaterCreators =
        listenLaterTracks
          .map { it.creatorName.ifBlank { it.seriesTitle }.trim() }
          .filter { it.length >= 3 }
          .distinct()
      val seedVideoIdsForYt =
        (progressList
            .filter { YouTubeSpokenClient.isYouTubeSlug(it.episodeSlug) }
            .sortedByDescending { it.lastPlayedAt }
            .map { it.episodeSlug } +
            listenLaterTracks.map { it.episodeSlug }.filter { YouTubeSpokenClient.isYouTubeSlug(it) })
          .distinct()
          .take(6)
      val followedChannelIdsNormalized =
        followedChannels.map { it.channelId.removePrefix("ytch:").lowercase() }.toHashSet()
      val followedSeriesSlugSet = savedSeries.map { it.seriesSlug.lowercase() }.toHashSet()

      fun isFromFollowedCreatorOrSeries(ep: DiscourseEpisode): Boolean {
        val cidNorm = ep.creatorHandle.removePrefix("ytch:").lowercase()
        val seriesChNorm = ep.seriesSlug.removePrefix("ytch:").lowercase()
        val seriesNorm = ep.seriesSlug.lowercase()
        return (cidNorm.isNotBlank() && cidNorm in followedChannelIdsNormalized) ||
          (seriesChNorm.isNotBlank() && seriesChNorm in followedChannelIdsNormalized) ||
          (seriesNorm.isNotBlank() && seriesNorm in followedSeriesSlugSet)
      }

      val synthesizedDynamicQueries =
        SelfLearningBanditEngine.synthesizeDynamicDiscoveryQueries(
          searchHistory = searchHistory,
          topicVectors = topicVectors,
          followedChannels = followedChannels,
          hindiRatio = profile.hindiRatio,
          isNight = isNightWin,
          maxQueries = 6,
        )
      val topicQueriesForYt =
        buildList {
            profile.recentSearchQueries.firstOrNull()?.let { add(it) }
            listenLaterTracks.firstOrNull()?.episodeTitle?.take(48)?.let { add(it) }
            (listenLaterCreators + recentYtCreators)
              .distinct()
              .let { pool ->
                pool.getOrNull(kotlin.math.abs(variationSeed) % pool.size.coerceAtLeast(1))
              }
              ?.let { creator -> add("$creator interview podcast") }
            addAll(synthesizedDynamicQueries)
            topThemeDef?.searchSeedQuery?.let { add(it) }
            secondThemeDef?.searchSeedQuery?.let { add(it) }
          }
          .distinct()

      var resolvedAvatars: Map<String, String?> = emptyMap()
      var hindiBooksResult: List<DiscourseSeries> = currentSnapshot.hindiAudiobooks
      var englishBooksResult: List<DiscourseSeries> = currentSnapshot.englishAudiobooks
      val relatedGraphChannelsInstant = extractChannelsFromRelatedGraph(relatedEdges)
      val relatedGraphEpisodesInstant =
        relatedEdges
          .filter {
            it.targetType == "video" &&
              !RecommendationScoringBrain.isSpokenContentNoise(
                it.title,
                it.uploaderName,
                it.durationMs,
              )
          }
          .take(10)
          .map { edgeToEpisode(it) }

      val fastGate = kotlinx.coroutines.CompletableDeferred<Unit>()
      val timedOutBeforeFetchComplete = java.util.concurrent.atomic.AtomicBoolean(false)
      activeHomeFetchJob?.cancel()
      val fetchJob =
        bgEnrichScope.launch {
          runCatching {
            coroutineScope {
              val relatedHarvesterDeferred = async { relatedEdges }

              val previewsDeferred = async {
                val cards =
                  if (
                    languageFilter == "audiobooks" ||
                      languageFilter == "channels" ||
                      languageFilter == "browse"
                  ) {
                    emptyList()
                  } else {
                    val basePool =
                      rankedOsho
                        .filterNot { s ->
                          val imp = impByItem[s.slug]
                          imp != null &&
                            imp.engagedAt == null &&
                            imp.impressionCount >= RecommendationScoringBrain.STICKY_MAX_IMPRESSIONS
                        }
                        .ifEmpty { rankedOsho }
                    val shift = if (basePool.size > 6) (variationSeed * 3) % basePool.size else 0
                    val rotatedPool =
                      if (shift > 0) basePool.drop(shift) + basePool.take(shift) else basePool
                    val previewCandidates = rotatedPool.take(4)
                    val cachedAudioMap =
                      runCatching {
                          dao
                            .getEpisodesForSeriesList(previewCandidates.map { it.slug })
                            .associateBy { it.slug }
                        }
                        .getOrDefault(emptyMap())
                    val inProgressBySeries =
                      progressList
                        .filter { !it.isCompleted && it.positionMs >= 30_000L }
                        .associateBy { it.seriesSlug }
                    val completedSlugs =
                      progressList.filter { it.isCompleted }.map { it.episodeSlug }.toHashSet()
                    previewCandidates
                      .mapIndexed { idx, series ->
                        async {
                          runCatching {
                              withTimeoutOrNull(1_400L) {
                                buildPreviewCardForSeries(
                                  series = series,
                                  timeBucket = timeBucket,
                                  idx = idx,
                                  profile = profile,
                                  cachedAudioBySlug = cachedAudioMap,
                                  completedSlugs = completedSlugs,
                                  inProgressEpisodeSlug =
                                    inProgressBySeries[series.slug]?.episodeSlug,
                                )
                              }
                            }
                            .getOrNull()
                        }
                      }
                      .awaitAll()
                      .filterNotNull()
                  }
                if (cards.isNotEmpty()) {
                  publish { cur ->
                    cur.copy(previewCards = cards, standoutOshoEpisodes = cards.map { it.episode })
                  }
                }
                cards
              }

              val discoveredChannelsDeferred = async { relatedGraphChannelsInstant }

              val homeCreatorBudget = java.util.concurrent.ConcurrentHashMap<String, Int>()
              val podcastHubDeferred = async {
                val hub =
                  if (
                    prefs?.offlineModeEnabled == true ||
                      languageFilter == "osho" ||
                      languageFilter == "audiobooks"
                  ) {
                    null
                  } else {
                    runCatching {
                        withTimeoutOrNull(1_600L) {
                          youtubeClient.fetchYouTubeMusicPodcastsHub(forceRefresh = forceRefresh)
                        }
                      }
                      .getOrNull()
                  }
                if (hub != null) {
                  publishMutex.withLock {
                    if (hub.categories.isNotEmpty()) ytmCategoriesSnapshot = hub.categories
                    if (hub.shelves.isNotEmpty()) ytmShelvesSnapshot = hub.shelves
                    val filteredShows =
                      hub.shows
                        .filter { show ->
                          SpokenContentPurityGate.isStrictSpokenShowPlaylist(show) &&
                            !HomeScoringRanker.isSeriesExcluded(show, personalizationCtx)
                        }
                        .sortedByDescending { show ->
                          HomeScoringRanker.computePersonalizationBoost(
                            title = show.title,
                            creator = show.channelName.orEmpty(),
                            language = show.language,
                            creatorId = show.channelId.orEmpty(),
                            ctx = personalizationCtx,
                          )
                        }
                        .take(16)
                    if (filteredShows.isNotEmpty()) ytmShowsSnapshot = filteredShows
                  }
                }
                hub
              }
              val personalHomeFeedDeferred = async {
                val isYtAuth = youtubeClient.isPersonalYouTubeAuthActive()
                val res =
                  if (
                    prefs?.offlineModeEnabled == true ||
                      languageFilter == "osho" ||
                      languageFilter == "audiobooks"
                  ) {
                    com.oshostream.app.data.remote.YouTubeSpokenClient.PersonalHomeFeedResult()
                  } else {
                    runCatching {
                        withTimeoutOrNull(if (isYtAuth) 6_000L else 2_200L) {
                          youtubeClient.fetchPersonalizedHomeFeedBundle(
                            loadMore = false,
                            advanceOnRefresh = forceRefresh,
                            themeSeeds = topicQueriesForYt,
                            seedVideoIds = seedVideoIdsForYt,
                            followedChannelIds = followedChannels.map { it.channelId },
                            followedSeriesSlugs = savedSeries.map { it.seriesSlug },
                            variationSeed = variationSeed,
                          )
                        }
                      }
                      .getOrNull()
                      ?: com.oshostream.app.data.remote.YouTubeSpokenClient.PersonalHomeFeedResult()
                  }
                if (res.episodes.isNotEmpty()) {
                  val filteredPersonal =
                    if (res.isFromAuthenticatedYouTube) {
                      // Preserve exact 80/20 YouTube-first native order; only exclude explicit dislikes.
                      res.episodes
                        .filter { ep -> ep.slug !in disliked && ep.seriesSlug !in disliked }
                        .take(40)
                    } else {
                      res.episodes
                        .filter { ep ->
                          ep.slug !in disliked &&
                            (isFromFollowedCreatorOrSeries(ep) ||
                              !HomeScoringRanker.isEpisodeExcluded(ep, personalizationCtx))
                        }
                        .take(24)
                    }
                  if (filteredPersonal.isNotEmpty()) {
                    publishMutex.withLock {
                      personalFeedSnapshot = filteredPersonal
                      if (res.chips.isNotEmpty()) personalChipsSnapshot = res.chips
                      isPersonalYouTubeActiveSnapshot = res.isFromAuthenticatedYouTube
                    }
                  }
                }
                res
              }
              val remoteBundleDeferred = async {
                runCatching {
                    withTimeoutOrNull(1_800L) {
                        discoveryRepository?.fetchBundleOrNull(forceRefresh = forceRefresh)
                      }
                      ?.also { bundle ->
                        val metrics =
                          with(discoveryRepository!!) {
                            (bundle.trendingPodcasts +
                                bundle.podcastsFresh +
                                bundle.youtubeDiscourses)
                              .distinctBy { it.slug }
                              .map { it.toRetentionMetricEntity() }
                          }
                        if (metrics.isNotEmpty()) {
                          runCatching { dao.upsertEpisodeRetentionMetrics(metrics) }
                        }
                      }
                  }
                  .getOrNull()
              }
              val youtubeDiscoursesDeferred = async {
                if (
                  languageFilter == "channels" ||
                    languageFilter == "audiobooks" ||
                    languageFilter == "browse"
                ) {
                  return@async emptyList<DiscourseEpisode>()
                }
                val remoteDiscourses =
                  remoteBundleDeferred
                    .await()
                    ?.let { bundle ->
                      val repo = discoveryRepository ?: return@let emptyList()
                      with(repo) { bundle.youtubeDiscourses.map { it.toDiscourseEpisode() } }
                        .filter { ep ->
                          languageFilter == "all" ||
                            languageFilter == "osho" ||
                            ep.language.equals(languageFilter, ignoreCase = true)
                        }
                    }
                    .orEmpty()
                val discTopicQueries = buildList {
                  profile.topThemes.take(2).forEach { themeId ->
                    RecommendationScoringBrain.getThemeDef(themeId)?.searchSeedQuery?.let {
                      add(it)
                    }
                  }
                  profile.recentSearchQueries
                    .firstOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(it) }
                }
                val localDiscourses =
                  if (remoteDiscourses.size >= 6) {
                    emptyList()
                  } else {
                    runCatching {
                        withTimeoutOrNull(1_500L) {
                          youtubeClient.fetchYouTubeDiscourses(
                            languageFilter = languageFilter,
                            topicQueries = discTopicQueries,
                            variationSeed = variationSeed,
                            forceRefresh = forceRefresh,
                          )
                        }
                      }
                      .getOrNull()
                      .orEmpty()
                  }
                val rawDiscourses =
                  HomeScoringRanker.mergeCandidatesPreservingOrder(
                      primary = remoteDiscourses,
                      secondary = localDiscourses,
                      keySelector = { it.slug },
                    )
                    .filter { ep ->
                      !HomeScoringRanker.isEpisodeExcluded(ep, personalizationCtx) &&
                        SpokenContentPurityGate.isCleanDiscourseEpisode(
                          ep,
                          YouTubeSpokenClient.channelRoleForHandle(
                            ep.creatorHandle.ifBlank { ep.seriesSlug }
                          ),
                        )
                    }
                val rankedDiscourses =
                  RecommendationScoringBrain.rankWithStickyAndMmr(
                    candidates = rawDiscourses,
                    impressionsByKey = impByItem,
                    engagedKeys = adoptedSlugs,
                    dislikedKeys = disliked,
                    profile = profile,
                    refreshNonce = refreshNonce,
                    maxResults = 16,
                    maxPerCreator = 3,
                    itemKey = { it.slug },
                    creatorKey = { it.seriesTitle.ifBlank { it.creatorHandle } },
                    textForThemes = { "${it.title} ${it.seriesTitle} ${it.description}" },
                    relatedLift = { ep ->
                      if (relatedEdges.any { e -> e.targetId == ep.slug }) 0.9f else 0.25f
                    },
                    freshness = { ep ->
                      SpokenContentPurityGate.computeRecencyScore(ep.publishedDate)
                    },
                    languageFit = { ep ->
                      val isHindi =
                        ep.title.any { c -> c in '\u0900'..'\u097F' } ||
                          ep.language.contains("hindi", true) ||
                          YouTubeSpokenClient.detectSpokenLanguageHint(
                            "${ep.title} ${ep.seriesTitle}"
                          ) == "hindi"
                      if (languageFilter == "hindi") if (isHindi) 1f else 0.1f
                      else if (languageFilter == "english") if (!isHindi) 1f else 0.1f
                      else if (isHindi) profile.hindiRatio else (1f - profile.hindiRatio)
                    },
                    durationMsProvider = { it.durationMs },
                    titleKeyProvider = { it.title },
                  )
                if (rankedDiscourses.isNotEmpty()) {
                  publish { cur -> cur.copy(youtubeDiscourses = rankedDiscourses) }
                }
                rankedDiscourses
              }

              val hindiBooksDeferred = async {
                val bookThemeHint = topThemeDef?.audiobookHint ?: topicHint
                val bookSearchHints =
                  (profile.recentSearchQueries + listOfNotNull(secondThemeDef?.audiobookHint))
                    .distinct()
                val res =
                  if (languageFilter != "osho" && languageFilter != "channels") {
                    val remoteHindi =
                      remoteBundleDeferred
                        .await()
                        ?.let { b ->
                          discoveryRepository?.let { repo ->
                            with(repo) { b.audiobooks.map { it.toDiscourseSeries() } }
                              .filter { it.language.contains("hindi", true) }
                          }
                        }
                        .orEmpty()
                    val ytHindi =
                      if (prefs?.offlineModeEnabled == true || remoteHindi.size >= 8) emptyList()
                      else {
                        runCatching {
                            withTimeoutOrNull(1_400L) {
                              youtubeClient.fetchRecommendedAudiobooks(
                                "hindi",
                                bookThemeHint,
                                secondaryTopics,
                                bookSearchHints,
                                variationSeed,
                              )
                            }
                          }
                          .getOrNull()
                          .orEmpty()
                      }
                    val cleanHindi =
                      HomeScoringRanker.mergeCandidatesPreservingOrder(
                          primary = ytHindi,
                          secondary = remoteHindi,
                          keySelector = { it.slug },
                        )
                        .distinctBy {
                          com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(
                            it.title,
                            it.slug,
                          )
                        }
                        .filter {
                          SpokenContentPurityGate.isStrictAudiobookSeries(
                            it,
                            YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug),
                          )
                        }
                        .map { b ->
                          b.copy(
                            title =
                              com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(b.title)
                          )
                        }
                    val raw =
                      cleanHindi
                        .filterNot {
                          HomeScoringRanker.isSeriesExcluded(
                            it,
                            personalizationCtx,
                            allowCompletedBooksFallback = false,
                          )
                        }
                        .ifEmpty {
                          cleanHindi.filterNot {
                            HomeScoringRanker.isSeriesExcluded(
                              it,
                              personalizationCtx,
                              allowCompletedBooksFallback = true,
                            )
                          }
                        }
                    RecommendationScoringBrain.rankWithStickyAndMmr(
                      candidates = raw,
                      impressionsByKey = impByItem,
                      engagedKeys = adoptedSlugs,
                      dislikedKeys = disliked,
                      profile = profile,
                      refreshNonce = refreshNonce,
                      maxResults = 30,
                      maxPerCreator = 4,
                      itemKey = { it.slug },
                      creatorKey = { it.channelName ?: it.channelId ?: it.title.take(18) },
                      textForThemes = { "${it.title} ${it.channelName.orEmpty()}" },
                      relatedLift = { b ->
                        if (relatedEdges.any { e -> e.targetId == b.slug }) 1.0f else 0.15f
                      },
                      freshness = { 0.6f },
                      languageFit = { 1f },
                      titleKeyProvider = {
                        com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(
                          it.title,
                          it.slug,
                        )
                      },
                    )
                  } else emptyList()
                if (res.isNotEmpty()) publish { it.copy(hindiAudiobooks = res) }
                res
              }

              val englishBooksDeferred = async {
                val bookThemeHint = topThemeDef?.audiobookHint ?: topicHint
                val bookSearchHints =
                  (profile.recentSearchQueries + listOfNotNull(secondThemeDef?.audiobookHint))
                    .distinct()
                val res =
                  if (languageFilter != "osho" && languageFilter != "channels") {
                    val remoteEnglish =
                      remoteBundleDeferred
                        .await()
                        ?.let { b ->
                          discoveryRepository?.let { repo ->
                            with(repo) { b.audiobooks.map { it.toDiscourseSeries() } }
                              .filter { !it.language.contains("hindi", true) }
                          }
                        }
                        .orEmpty()
                    val needLiveEnBooks =
                      remoteEnglish.size < 8 && prefs?.offlineModeEnabled != true
                    val ytEnglishTask = async {
                      if (!needLiveEnBooks) emptyList()
                      else
                        runCatching {
                            withTimeoutOrNull(1_400L) {
                              youtubeClient.fetchRecommendedAudiobooks(
                                "english",
                                bookThemeHint,
                                secondaryTopics,
                                bookSearchHints,
                                variationSeed,
                              )
                            }
                          }
                          .getOrNull()
                          .orEmpty()
                    }
                    val libBooksTask = async {
                      if (!needLiveEnBooks) emptyList()
                      else
                        runCatching {
                            withTimeoutOrNull(1_400L) {
                              rssClient.fetchLibriVoxClassics(limit = 20)
                            }
                          }
                          .getOrNull()
                          .orEmpty()
                    }
                    val cleanEnglish =
                      HomeScoringRanker.mergeCandidatesPreservingOrder(
                          primary = libBooksTask.await() + ytEnglishTask.await(),
                          secondary = remoteEnglish,
                          keySelector = { it.slug },
                        )
                        .distinctBy {
                          com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(
                            it.title,
                            it.slug,
                          )
                        }
                        .filter {
                          SpokenContentPurityGate.isStrictAudiobookSeries(
                            it,
                            YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug),
                          )
                        }
                        .map { b ->
                          b.copy(
                            title =
                              com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(b.title)
                          )
                        }
                    val raw =
                      cleanEnglish
                        .filterNot {
                          HomeScoringRanker.isSeriesExcluded(
                            it,
                            personalizationCtx,
                            allowCompletedBooksFallback = false,
                          )
                        }
                        .ifEmpty {
                          cleanEnglish.filterNot {
                            HomeScoringRanker.isSeriesExcluded(
                              it,
                              personalizationCtx,
                              allowCompletedBooksFallback = true,
                            )
                          }
                        }
                    RecommendationScoringBrain.rankWithStickyAndMmr(
                      candidates = raw,
                      impressionsByKey = impByItem,
                      engagedKeys = adoptedSlugs,
                      dislikedKeys = disliked,
                      profile = profile,
                      refreshNonce = refreshNonce,
                      maxResults = 34,
                      maxPerCreator = 4,
                      itemKey = { it.slug },
                      creatorKey = { it.channelName ?: it.channelId ?: it.title.take(18) },
                      textForThemes = { "${it.title} ${it.channelName.orEmpty()}" },
                      relatedLift = { b ->
                        if (relatedEdges.any { e -> e.targetId == b.slug }) 1.0f else 0.15f
                      },
                      freshness = { 0.6f },
                      languageFit = { 1f },
                      titleKeyProvider = {
                        com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(
                          it.title,
                          it.slug,
                        )
                      },
                    )
                  } else emptyList()
                if (res.isNotEmpty()) publish { it.copy(englishAudiobooks = res) }
                res
              }

              val booksDeferred = async {
                val cleanPool =
                  if (languageFilter == "channels" || languageFilter == "osho") {
                    emptyList()
                  } else {
                    val hi = hindiBooksDeferred.await()
                    val en = englishBooksDeferred.await()
                    val remoteExtra =
                      remoteBundleDeferred
                        .await()
                        ?.let { bundle ->
                          discoveryRepository?.let { repo ->
                            with(repo) { bundle.audiobooks.map { it.toDiscourseSeries() } }
                              .filter { b ->
                                bookLang == "all" ||
                                  b.language.contains(bookLang, ignoreCase = true)
                              }
                          }
                        }
                        .orEmpty()
                    val merged =
                      when (bookLang) {
                        "hindi" -> hi + remoteExtra
                        "english" -> en + remoteExtra
                        else -> {
                          // Interleave Hindi and English cleanly so both appear near the top
                          buildList {
                            val max = maxOf(hi.size, en.size)
                            for (i in 0 until max) {
                              if (profile.hindiRatio >= 0.45f) {
                                hi.getOrNull(i)?.let { add(it) }
                                en.getOrNull(i)?.let { add(it) }
                              } else {
                                en.getOrNull(i)?.let { add(it) }
                                hi.getOrNull(i)?.let { add(it) }
                              }
                            }
                            addAll(remoteExtra)
                          }
                        }
                      }
                    merged
                      .distinctBy {
                        com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(
                          it.title,
                          it.slug,
                        )
                      }
                      .filter {
                        SpokenContentPurityGate.isStrictAudiobookSeries(
                          it,
                          YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug),
                        )
                      }
                  }
                val combinedPool =
                  cleanPool
                    .filterNot {
                      HomeScoringRanker.isSeriesExcluded(
                        it,
                        personalizationCtx,
                        allowCompletedBooksFallback = false,
                      )
                    }
                    .ifEmpty {
                      cleanPool.filterNot {
                        HomeScoringRanker.isSeriesExcluded(
                          it,
                          personalizationCtx,
                          allowCompletedBooksFallback = true,
                        )
                      }
                    }
                val rankedBooks =
                  RecommendationScoringBrain.rankWithStickyAndMmr(
                    candidates = combinedPool,
                    impressionsByKey = impByItem,
                    engagedKeys = adoptedSlugs,
                    dislikedKeys = disliked,
                    profile = profile,
                    refreshNonce = refreshNonce,
                    maxResults = 65,
                    maxPerCreator = 5,
                    itemKey = { it.slug },
                    creatorKey = { it.channelName ?: it.channelId ?: it.title.take(18) },
                    textForThemes = { "${it.title} ${it.channelName.orEmpty()}" },
                    relatedLift = { b ->
                      if (relatedEdges.any { e -> e.targetId == b.slug }) 1.0f else 0.15f
                    },
                    freshness = { 0.6f },
                    languageFit = { b ->
                      val isHindi =
                        b.language.contains("hindi", true) ||
                          b.title.any { c -> c in '\u0900'..'\u097F' }
                      if (bookLang == "all")
                        if (isHindi) profile.hindiRatio else (1f - profile.hindiRatio)
                      else 1f
                    },
                    globalUsedCreators = homeCreatorBudget,
                    maxGlobalCreator = 12,
                    titleKeyProvider = {
                      com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(
                        it.title,
                        it.slug,
                      )
                    },
                  )
                if (rankedBooks.isNotEmpty()) {
                  publish { cur ->
                    cur.copy(
                      audiobookPicks = rankedBooks,
                      madeForYouMixes =
                        buildCrossSourceMadeForYouMixes(
                          rankedOsho,
                          rankedBooks,
                          cur.channelPicks,
                          timeBucket,
                          profile,
                          variationSeed,
                        ),
                    )
                  }
                }
                rankedBooks
              }

              val playlistBooksDeferred = async {
                val res =
                  if (languageFilter != "osho" && languageFilter != "channels") {
                    runCatching {
                        withTimeoutOrNull(1_200L) { youtubeClient.fetchAudiobookPlaylists("all") }
                      }
                      .getOrNull()
                      .orEmpty()
                      .filter {
                        SpokenContentPurityGate.isStrictAudiobookSeries(
                          it,
                          YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug),
                        )
                      }
                  } else emptyList()
                if (res.isNotEmpty()) publish { it.copy(audiobookPlaylists = res) }
                res
              }

              val avatarsDeferred = async {
                val discoveredList = discoveredChannelsDeferred.await()
                val latestEdges = relatedHarvesterDeferred.await()
                val remoteChannels =
                  remoteBundleDeferred
                    .await()
                    ?.channels
                    ?.map {
                      with(discoveryRepository ?: return@map null) { it.toDiscourseSeries() }
                    }
                    ?.filterNotNull()
                    .orEmpty()
                val combinedDiscovered =
                  (remoteChannels + extractChannelsFromRelatedGraph(latestEdges) + discoveredList)
                    .distinctBy { it.channelId ?: it.slug }
                val targets = buildList {
                  YouTubeSpokenClient.CURATED_CHANNELS.filter {
                      (languageFilter == "all" ||
                        languageFilter == "channels" ||
                        languageFilter == "browse" ||
                        languageFilter == "osho" ||
                        it.language.equals(languageFilter, true))
                    }
                    .forEach { add(it) }
                  followedChannels
                    .filter { fc -> none { it.channelHandleOrId == fc.channelId } }
                    .forEach { fc ->
                      add(
                        com.oshostream.app.data.remote.CuratedSpokenChannel(
                          channelHandleOrId = fc.channelId,
                          title = fc.channelName,
                          subtitle = "Following",
                          language = "following",
                          channelUrl = fc.channelUrl,
                        )
                      )
                    }
                }
                val cachedMap =
                  targets.associate { t ->
                    t.channelHandleOrId to youtubeClient.getCachedChannelAvatar(t.channelHandleOrId)
                  }
                val missingTargets =
                  targets.filter { cachedMap[it.channelHandleOrId].isNullOrBlank() }
                val fetchedMap =
                  if (missingTargets.isEmpty()) emptyMap()
                  else
                    runCatching {
                        withTimeoutOrNull(1_100L) {
                          youtubeClient.resolveCuratedChannelAvatars(missingTargets.take(10))
                        }
                      }
                      .getOrNull()
                      .orEmpty()
                val res = cachedMap + fetchedMap
                val updatedPicks =
                  buildDynamicChannelPicks(
                    languageFilter = languageFilter,
                    followedChannels = followedChannels,
                    discoveredChannels = combinedDiscovered,
                    resolvedAvatars = res,
                    profile = profile,
                    impressionsByKey = impByItem,
                    dislikedKeys = disliked,
                    refreshNonce = refreshNonce,
                  )
                resolvedAvatars = res
                if (updatedPicks.isNotEmpty()) {
                  publish { cur -> cur.copy(channelPicks = updatedPicks) }
                }
                res to updatedPicks
              }

              val channelEpsDeferred = async {
                val (_, latestChannelPicks) = avatarsDeferred.await()
                val curatedLangById =
                  YouTubeSpokenClient.CURATED_CHANNELS.associate {
                    it.channelHandleOrId to it.language
                  }
                val res =
                  if (
                    languageFilter == "channels" ||
                      languageFilter == "all" ||
                      languageFilter == "hindi" ||
                      languageFilter == "english"
                  ) {
                    val allowedHandles = latestChannelPicks.mapNotNull { it.channelId }.toHashSet()
                    val handles =
                      buildList {
                          followedChannels.forEach { fc ->
                            val role = YouTubeSpokenClient.channelRoleForHandle(fc.channelId)
                            if (role == ChannelRole.AUDIOBOOK || role == ChannelRole.DISCOURSE)
                              return@forEach
                            val hint =
                              curatedLangById[fc.channelId]
                                ?: YouTubeSpokenClient.detectSpokenLanguageHint(fc.channelName)
                            val ok =
                              languageFilter == "all" ||
                                languageFilter == "channels" ||
                                (languageFilter == "hindi" && hint == "hindi") ||
                                (languageFilter == "english" && hint != "hindi")
                            if (ok) add(fc.channelId)
                          }
                          allowedHandles.forEach { h ->
                            val role = YouTubeSpokenClient.channelRoleForHandle(h)
                            if (role != ChannelRole.AUDIOBOOK && role != ChannelRole.DISCOURSE)
                              add(h)
                          }
                        }
                        .distinct()
                        .take(if (languageFilter == "channels") 14 else 12)
                    val channelRssEps =
                      runCatching {
                          withTimeoutOrNull(1_800L) {
                            youtubeClient.fetchChannelFeedViaRss(
                              handles,
                              perChannel = if (languageFilter == "channels") 3 else 2,
                              forceRefresh = forceRefresh,
                            )
                          }
                        }
                        .getOrNull()
                        .orEmpty()
                    val followedSeriesEps =
                      if (prefs?.offlineModeEnabled != true) {
                        savedSeries
                          .filter { it.seriesSlug.startsWith("ytp:") }
                          .take(12)
                          .map { saved ->
                            async {
                              runCatching {
                                  val localCached =
                                    runCatching {
                                        youtubeClient.readCachedSeriesDetailFromRoom(saved.seriesSlug)
                                      }
                                      .getOrNull()
                                  val resolvedDetail =
                                    if (
                                      !forceRefresh &&
                                        localCached != null &&
                                        localCached.episodes.isNotEmpty()
                                    ) {
                                      localCached
                                    } else {
                                      withTimeoutOrNull(2_600L) {
                                        youtubeClient.fetchDetail(saved.seriesSlug)
                                      } ?: localCached
                                    }
                                  resolvedDetail
                                    ?.episodes
                                    .orEmpty()
                                    .take(4)
                                    .map { ep ->
                                      ep.copy(
                                        seriesSlug = saved.seriesSlug,
                                        recommendationReason =
                                          "From followed series ${saved.title}",
                                      )
                                    }
                                }
                                .getOrDefault(emptyList())
                            }
                          }
                          .awaitAll()
                          .flatten()
                      } else emptyList()
                    (followedSeriesEps + channelRssEps + seedChannelEps).distinctBy { it.slug }
                  } else emptyList()
                val followedSeriesSlugs = savedSeries.map { it.seriesSlug }.toHashSet()
                val unseenFirst =
                  res
                    .filter { ep ->
                      if (ep.slug in disliked || ep.seriesSlug in disliked) return@filter false
                      if (ep.seriesSlug in followedSeriesSlugs || isFromFollowedCreatorOrSeries(ep)) {
                        return@filter true
                      }
                      val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                      val role = YouTubeSpokenClient.channelRoleForHandle(cid)
                      if (!SpokenContentPurityGate.isStrictPodcastEpisode(ep, role))
                        return@filter false
                      when (languageFilter) {
                        "hindi" -> {
                          val hasDevanagari = ep.title.any { it in '\u0900'..'\u097F' }
                          val hint =
                            YouTubeSpokenClient.detectSpokenLanguageHint(
                              "${ep.title} ${ep.seriesTitle}"
                            )
                          hasDevanagari ||
                            hint == "hindi" ||
                            curatedLangById[cid].equals("hindi", true)
                        }
                        "english" -> {
                          val hasDevanagari = ep.title.any { it in '\u0900'..'\u097F' }
                          val hint =
                            YouTubeSpokenClient.detectSpokenLanguageHint(
                              "${ep.title} ${ep.seriesTitle}"
                            )
                          !hasDevanagari &&
                            hint != "hindi" &&
                            !curatedLangById[cid].equals("hindi", true)
                        }
                        else -> true
                      }
                    }
                    .sortedWith(
                      compareByDescending<DiscourseEpisode> { it.seriesSlug in followedSeriesSlugs }
                        .thenByDescending {
                          SpokenContentPurityGate.computeRecencyScore(it.publishedDate)
                        }
                    )
                if (unseenFirst.isNotEmpty()) publish { it.copy(channelEpisodes = unseenFirst) }
                unseenFirst
              }

              val trendingDeferred = async {
                val (resolvedAvatarMap, latestChannelPicks) = avatarsDeferred.await()
                val latestEdges = relatedHarvesterDeferred.await()
                val relatedEps =
                  latestEdges
                    .filter {
                      it.targetType == "video" &&
                        !RecommendationScoringBrain.isSpokenContentNoise(
                          it.title,
                          it.uploaderName,
                          it.durationMs,
                        )
                    }
                    .take(10)
                    .map { edgeToEpisode(it) }
                val discoveredHandles =
                  latestChannelPicks
                    .filterNot { it.language.startsWith("Following") }
                    .mapNotNull { it.channelId }
                val res =
                  if (
                    languageFilter == "audiobooks" ||
                      languageFilter == "browse" ||
                      languageFilter == "osho"
                  )
                    emptyList()
                  else {
                    val remotePodcasts =
                      remoteBundleDeferred
                        .await()
                        ?.let { bundle ->
                          val repo = discoveryRepository ?: return@let emptyList()
                          with(repo) {
                              (bundle.trendingPodcasts + bundle.podcastsFresh).map {
                                it.toDiscourseEpisode()
                              }
                            }
                            .filter { ep ->
                              when (languageFilter) {
                                "hindi" ->
                                  ep.language.equals("hindi", true) ||
                                    ep.title.any { c -> c in '\u0900'..'\u097F' }
                                "english" ->
                                  ep.language.equals("english", true) &&
                                    ep.title.none { c -> c in '\u0900'..'\u097F' }
                                else -> true
                              }
                            }
                            .distinctBy { it.slug }
                        }
                        .orEmpty()
                    val rssTask = async {
                      if (languageFilter == "hindi") emptyList()
                      else {
                        val extraRss =
                          followedChannels
                            .filter { it.channelId.startsWith("rss:") }
                            .map { it.channelUrl }
                        runCatching {
                            withTimeoutOrNull(1_400L) {
                              rssClient.fetchCuratedPodcastDrops(extraRss, perFeedLimit = 2)
                            }
                          }
                          .getOrNull()
                          .orEmpty()
                      }
                    }
                    val hubEps = podcastHubDeferred.await()?.episodes.orEmpty()
                    val personalEps = personalHomeFeedDeferred.await().episodes
                    val freshLiveFeed = (personalEps + hubEps).distinctBy { it.slug }
                    val baseMerged =
                      HomeScoringRanker.mergeCandidatesPreservingOrder(
                        freshLiveFeed,
                        remotePodcasts,
                      ) {
                        it.slug
                      }
                    val verifiedYt =
                      if (baseMerged.size >= 8) {
                        baseMerged
                      } else {
                        val ytTrendTask = async {
                          runCatching {
                              withTimeoutOrNull(1_500L) {
                                youtubeClient.fetchTrendingPodcasts(
                                  languageFilter = languageFilter,
                                  topicQueries = topicQueriesForYt,
                                  discoveredHandles = discoveredHandles,
                                  relatedGraphEpisodes = relatedEps,
                                  variationSeed = variationSeed,
                                  forceRefresh = forceRefresh,
                                )
                              }
                            }
                            .getOrNull()
                            .orEmpty()
                        }
                        val localYt =
                          runCatching {
                              val followedIds = followedChannels.map { it.channelId }.toSet()
                              withTimeoutOrNull(1_000L) {
                                youtubeClient.inspectAndVerifyForHero(
                                  ytTrendTask.await(),
                                  followedIds,
                                  maxNetworkInspects = 1,
                                )
                              }
                            }
                            .getOrNull()
                            .orEmpty()
                        HomeScoringRanker.mergeCandidatesPreservingOrder(baseMerged, localYt) {
                          it.slug
                        }
                      }
                    (rssTask.await() + verifiedYt)
                      .distinctBy { it.slug }
                      .filter { ep ->
                        if (ep.slug in disliked || ep.seriesSlug in disliked) return@filter false
                        if (isFromFollowedCreatorOrSeries(ep)) return@filter true
                        val role =
                          YouTubeSpokenClient.channelRoleForHandle(
                            ep.creatorHandle.ifBlank { ep.seriesSlug }
                          )
                        SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)
                      }
                  }
                val rankedTrending =
                  RecommendationScoringBrain.rankWithStickyAndMmr(
                    candidates = res,
                    impressionsByKey = impByItem,
                    engagedKeys = adoptedSlugs,
                    dislikedKeys = disliked,
                    profile = profile,
                    refreshNonce = refreshNonce,
                    maxResults = 24,
                    maxPerCreator = 2,
                    itemKey = { it.slug },
                    creatorKey = { it.language.ifBlank { it.seriesTitle } },
                    textForThemes = { "${it.title} ${it.seriesTitle}" },
                    relatedLift = { ep ->
                      if (latestEdges.any { e -> e.targetId == ep.slug }) 1.0f else 0.2f
                    },
                    freshness = { ep ->
                      HomeScoringRanker.blendedPodcastFreshness(
                        ep.publishedDate,
                        ep.viewCount,
                        ep.surgeRatio,
                      )
                    },
                    languageFit = { ep ->
                      val isHindi =
                        ep.title.any { c -> c in '\u0900'..'\u097F' } ||
                          YouTubeSpokenClient.detectSpokenLanguageHint(
                            "${ep.title} ${ep.seriesTitle}"
                          ) == "hindi"
                      if (languageFilter == "all" || languageFilter == "channels") {
                        if (isHindi) profile.hindiRatio else (1f - profile.hindiRatio)
                      } else 1f
                    },
                    durationMsProvider = { it.durationMs },
                    globalUsedCreators = homeCreatorBudget,
                    maxGlobalCreator = 4,
                    titleKeyProvider = { it.title },
                  )
                val trendingCreators =
                  rankedTrending.mapNotNull { ep ->
                    val handle =
                      ep.language.takeIf { it.startsWith("@") || it.startsWith("UC") }
                        ?: ep.seriesSlug.takeIf { it.startsWith("ytch:") }?.removePrefix("ytch:")
                        ?: return@mapNotNull null
                    val title = ep.seriesTitle.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val hintLang =
                      if (
                        ep.title.any { it in '\u0900'..'\u097F' } ||
                          YouTubeSpokenClient.detectSpokenLanguageHint("${ep.title} $title") ==
                            "hindi"
                      )
                        "Hindi"
                      else "English"
                    DiscourseSeries(
                      slug = "ytch:$handle",
                      title = title,
                      language = "$hintLang • Trending Podcast",
                      episodeCount = 0,
                      imageUrl =
                        ep.channelAvatarUrl ?: youtubeClient.getCachedChannelAvatar(handle),
                      sourceType = ContentSource.YOUTUBE_CHANNEL,
                      channelId = handle,
                      channelName = title,
                    )
                  }
                val discoveredSoFar =
                  (extractChannelsFromRelatedGraph(latestEdges) +
                      trendingCreators +
                      discoveredChannelsDeferred.await())
                    .distinctBy { it.channelId ?: it.slug }
                val refreshedChannelPicks =
                  buildDynamicChannelPicks(
                    languageFilter = languageFilter,
                    followedChannels = followedChannels,
                    discoveredChannels = discoveredSoFar,
                    resolvedAvatars = resolvedAvatarMap,
                    profile = profile,
                    impressionsByKey = impByItem,
                    dislikedKeys = disliked,
                    refreshNonce = refreshNonce,
                  )
                if (rankedTrending.isNotEmpty() || refreshedChannelPicks.isNotEmpty()) {
                  publish { cur ->
                    cur.copy(
                      trendingPodcasts = rankedTrending.ifEmpty { cur.trendingPodcasts },
                      channelPicks = refreshedChannelPicks.ifEmpty { cur.channelPicks },
                    )
                  }
                }
                rankedTrending
              }

              val discoveredShowsDeferred = async {
                if (languageFilter == "osho" || languageFilter == "audiobooks") {
                  return@async emptyList<DiscoveredShowEntity>()
                }
                val existing = runCatching { dao.getDiscoveredShows(100) }.getOrDefault(emptyList())
                val invalidSlugs =
                  existing
                    .filter { entity ->
                      !SpokenContentPurityGate.isStrictSpokenShowPlaylist(
                        entity.toDiscourseSeries()
                      ) ||
                        SpokenContentPurityGate.isSuspectedFanCompilationPlaylist(
                          entity.title,
                          entity.parentChannelName,
                        )
                    }
                    .map { it.playlistSlug }
                if (invalidSlugs.isNotEmpty()) {
                  runCatching { dao.deleteDiscoveredShowsBySlugs(invalidSlugs) }
                }
                val cleanExisting = existing.filterNot { it.playlistSlug in invalidSlugs }

                val remoteShows =
                  remoteBundleDeferred
                    .await()
                    ?.shows
                    ?.map {
                      with(discoveryRepository ?: return@map null) { it.toDiscoveredShowEntity() }
                    }
                    ?.filterNotNull()
                    ?.filter {
                      SpokenContentPurityGate.isStrictSpokenShowPlaylist(it.toDiscourseSeries())
                    }
                    .orEmpty()
                val ytmRawShows =
                  podcastHubDeferred.await()?.shows.orEmpty().filter {
                    SpokenContentPurityGate.isStrictSpokenShowPlaylist(it)
                  }
                val ytmPodcastShows =
                  ytmRawShows.map { show ->
                    DiscoveredShowEntity(
                      playlistSlug = show.slug,
                      parentChannelSlug = show.channelId ?: "ytch:FEmusic_podcasts",
                      parentChannelName = show.channelName ?: "YouTube Podcasts",
                      title = show.title,
                      language = languageFilter.ifBlank { "english" },
                      episodeCount = show.episodeCount.coerceAtLeast(0),
                      imageUrl = show.imageUrl,
                      topicTagsCsv = "podcast",
                      affinityScore = 0.84f,
                      lastUpdatedAtMs = System.currentTimeMillis(),
                    )
                  }
                val mergedRemoteShows =
                  (ytmPodcastShows + remoteShows).distinctBy { it.playlistSlug }
                if (mergedRemoteShows.isNotEmpty()) {
                  runCatching { dao.upsertDiscoveredShows(mergedRemoteShows) }
                }
                val combinedClean =
                  (mergedRemoteShows + cleanExisting).distinctBy { it.playlistSlug }
                if (combinedClean.isNotEmpty()) {
                  val quickSeries = combinedClean.map { it.toDiscourseSeries() }.take(16)
                  publish { cur -> cur.copy(discoveredShows = quickSeries) }
                }
                combinedClean
              }

              previewsDeferred.await()
              youtubeDiscoursesDeferred.await()
              hindiBooksResult = hindiBooksDeferred.await()
              englishBooksResult = englishBooksDeferred.await()
              booksDeferred.await()
              playlistBooksDeferred.await()
              resolvedAvatars = avatarsDeferred.await().first
              channelEpsDeferred.await()
              trendingDeferred.await()
              ytmCategoriesSnapshot =
                runCatching { podcastHubDeferred.await()?.categories.orEmpty() }
                  .getOrDefault(emptyList())
              ytmShelvesSnapshot =
                runCatching { podcastHubDeferred.await()?.shelves.orEmpty() }
                  .getOrDefault(emptyList())
              val personalBundle =
                runCatching { personalHomeFeedDeferred.await() }.getOrNull()
              if (personalBundle != null && personalBundle.isFromAuthenticatedYouTube && personalBundle.episodes.isNotEmpty()) {
                // Connected YouTube account: preserve 80/20 YouTube-first order untouched (only
                // strip explicit dislikes and optionally mix 1 fresh followed drop per 4 items if
                // not already present).
                val followedFresh =
                  runCatching {
                      channelEpsDeferred.await().filter { isFromFollowedCreatorOrSeries(it) }
                    }
                    .getOrDefault(emptyList())
                val ytClean =
                  personalBundle.episodes.filter { ep ->
                    ep.slug !in disliked && ep.seriesSlug !in disliked
                  }
                val followedClean =
                  followedFresh.filter { ep ->
                    ep.slug !in disliked && ep.seriesSlug !in disliked
                  }
                personalFeedSnapshot =
                  com.oshostream.app.data.remote.YouTubeSpokenClient.blendYouTubeFirst80_20(
                    ytHome = ytClean,
                    cadenceBoost = followedClean,
                    targetLimit = 40,
                  )
                if (personalBundle.chips.isNotEmpty()) {
                  personalChipsSnapshot = personalBundle.chips
                }
                isPersonalYouTubeActiveSnapshot = true
              } else {
                personalFeedSnapshot =
                  runCatching {
                      (personalBundle?.episodes.orEmpty() +
                          channelEpsDeferred.await().filter { isFromFollowedCreatorOrSeries(it) } +
                          podcastHubDeferred.await()?.episodes.orEmpty())
                        .distinctBy { it.slug }
                        .filter { ep ->
                          ep.slug !in disliked &&
                            ep.seriesSlug !in disliked &&
                            (isFromFollowedCreatorOrSeries(ep) ||
                              !HomeScoringRanker.isEpisodeExcluded(ep, personalizationCtx))
                        }
                        .sortedWith(
                          compareByDescending<DiscourseEpisode> { isFromFollowedCreatorOrSeries(it) }
                            .thenByDescending { ep ->
                              HomeScoringRanker.computePersonalizationBoost(
                                title = ep.title,
                                creator = ep.seriesTitle,
                                language = ep.language,
                                genres = listOf(ep.primaryGenreId) + ep.subGenres,
                                creatorId = ep.creatorHandle,
                                ctx = personalizationCtx,
                              )
                            }
                        )
                        .take(24)
                    }
                    .getOrDefault(emptyList())
              }
              ytmShowsSnapshot =
                runCatching {
                    podcastHubDeferred
                      .await()
                      ?.shows
                      .orEmpty()
                      .filter { show ->
                        SpokenContentPurityGate.isStrictSpokenShowPlaylist(show) &&
                          !HomeScoringRanker.isSeriesExcluded(show, personalizationCtx)
                      }
                      .sortedByDescending { show ->
                        HomeScoringRanker.computePersonalizationBoost(
                          title = show.title,
                          creator = show.channelName.orEmpty(),
                          language = show.language,
                          creatorId = show.channelId.orEmpty(),
                          ctx = personalizationCtx,
                        )
                      }
                      .take(16)
                  }
                  .getOrDefault(emptyList())
              discoveredShowsDeferred.await()
            }
          }
          if (timedOutBeforeFetchComplete.get()) {
            val lateSnapshot =
              publishMutex.withLock {
                currentSnapshot =
                  currentSnapshot.copy(
                    podcastCategories =
                      ytmCategoriesSnapshot.ifEmpty { currentSnapshot.podcastCategories },
                    podcastShelves =
                      ytmShelvesSnapshot.ifEmpty { currentSnapshot.podcastShelves },
                    personalYouTubeFeed =
                      personalFeedSnapshot.ifEmpty { currentSnapshot.personalYouTubeFeed },
                    personalYouTubeChips =
                      personalChipsSnapshot.ifEmpty { currentSnapshot.personalYouTubeChips },
                    isPersonalYouTubeFeedActive =
                      isPersonalYouTubeActiveSnapshot ||
                        (youtubeClient.isPersonalYouTubeAuthActive() &&
                          currentSnapshot.isPersonalYouTubeFeedActive),
                    ytmPodcastShows = ytmShowsSnapshot.ifEmpty { currentSnapshot.ytmPodcastShows },
                    cacheSchemaVersion = CURRENT_CACHE_SCHEMA_VERSION,
                    refreshGeneration = refreshNonce,
                  )
                currentSnapshot
              }
            saveCachedHome(languageFilter, lateSnapshot)
            onPartialUpdate(lateSnapshot)
          }
          fastGate.complete(Unit)
        }
      activeHomeFetchJob = fetchJob
      val tBeforeGate = System.currentTimeMillis()
      if (withTimeoutOrNull(fastBudgetMsEffective) { fastGate.await() } == null) {
        timedOutBeforeFetchComplete.set(true)
      }
      val tAfterGate = System.currentTimeMillis()

      if (prefs?.offlineModeEnabled != true && languageFilter != "browse" && fastBudgetMs >= 500L) {
        activeBgEnrichJob?.cancel()
        activeBgEnrichJob =
          bgEnrichScope.launch {
            kotlinx.coroutines.delay(3_500L)
            runCatching {
              val engagedProgressVids =
                progressList
                  .filter { p ->
                    (p.episodeSlug.startsWith("ytv:") || p.episodeSlug.startsWith("ytc_ep:")) &&
                      (p.positionMs >= 180_000L || p.isCompleted)
                  }
                  .map {
                    it.episodeSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
                  }
              val engagedEventVids =
                events
                  .filter { ev ->
                    (ev.episodeSlug.startsWith("ytv:") || ev.episodeSlug.startsWith("ytc_ep:")) &&
                      (ev.listenedMs >= 180_000L || ev.completed)
                  }
                  .map {
                    it.episodeSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
                  }
              var remoteFetches = 0
              for (vid in (engagedProgressVids + engagedEventVids).distinct().take(4)) {
                val existingCount =
                  runCatching { dao.countRelatedEdgesForSource(vid) }.getOrDefault(0)
                if (existingCount == 0 && remoteFetches < 3) {
                  remoteFetches++
                  runCatching { youtubeClient.fetchRelatedGraphForVideo(vid) }
                }
              }

              val discoveryQueries =
                topicQueriesForYt.ifEmpty {
                  listOf("academy of ideas philosophy lecture", "fall of civilizations podcast")
                }
              val discovered =
                runCatching {
                    youtubeClient.discoverSpokenChannels(
                      topicQueries = discoveryQueries,
                      languageFilter = languageFilter,
                      variationSeed = variationSeed,
                      limit = 8,
                    )
                  }
                  .getOrDefault(emptyList())
              discovered.take(4).forEach { ds ->
                val h = ds.channelId?.takeIf { it.isNotBlank() } ?: return@forEach
                runCatching {
                  youtubeClient.auditChannelHealth(
                    channelHandleOrId = h,
                    uploaderName = ds.channelName ?: ds.title,
                    subsHint = 30_000L,
                  )
                }
              }

              val existingShows =
                runCatching { dao.getDiscoveredShows(80) }.getOrDefault(emptyList())
              val missingArtwork =
                existingShows.filter {
                  it.imageUrl.isNullOrBlank() ||
                    it.imageUrl.contains("no_thumbnail", ignoreCase = true)
                }
              if (missingArtwork.isNotEmpty()) {
                runCatching { youtubeClient.backfillMissingShowArtwork(missingArtwork) }
              }
              val distinctCreators =
                existingShows
                  .distinctBy { it.parentChannelName.ifBlank { it.parentChannelSlug }.lowercase() }
                  .size
              if (existingShows.size < 8 || distinctCreators < 4) {
                val targetHandles =
                  buildList {
                      followedChannels.forEach { fc ->
                        val role = YouTubeSpokenClient.channelRoleForHandle(fc.channelId)
                        if (role != ChannelRole.AUDIOBOOK && role != ChannelRole.DISCOURSE)
                          add(fc.channelId)
                      }
                      YouTubeSpokenClient.CURATED_CHANNELS.filter { ch ->
                          val role = YouTubeSpokenClient.channelRoleForHandle(ch.channelHandleOrId)
                          role == ChannelRole.PODCASTER &&
                            (languageFilter == "all" ||
                              languageFilter == "channels" ||
                              ch.language.equals(languageFilter, ignoreCase = true))
                        }
                        .forEach { add(it.channelHandleOrId) }
                    }
                    .distinctBy { it.lowercase() }
                    .let { list ->
                      val offset = if (list.size > 6) refreshNonce % list.size else 0
                      (list.drop(offset) + list.take(offset)).take(6)
                    }
                runCatching {
                  youtubeClient.discoverCuratedSpokenShows(
                    targetChannelHandles = targetHandles,
                    topicQueries =
                      listOf(
                        "hindi storytelling series alif laila dastangoi",
                        "world history documentary series full episodes",
                      ),
                    languageFilter = languageFilter,
                    forceRefresh = false,
                  )
                }
              }

              runCatching {
                youtubeClient.enrichBookCoversWithOpenLibrary(
                  (hindiBooksResult + englishBooksResult).distinctBy { it.slug }.take(20)
                )
              }
              val allTargets =
                YouTubeSpokenClient.CURATED_CHANNELS +
                  followedChannels.map { fc ->
                    com.oshostream.app.data.remote.CuratedSpokenChannel(
                      channelHandleOrId = fc.channelId,
                      title = fc.channelName,
                      subtitle = "Following",
                      language = "following",
                      channelUrl = fc.channelUrl,
                    )
                  }
              runCatching { youtubeClient.resolveCuratedChannelAvatars(allTargets) }
            }
          }
      }

      // Persist any newly resolved channel avatars back into FollowedChannelEntity
      followedChannels.forEach { fc ->
        val freshUrl =
          resolvedAvatars[fc.channelId] ?: youtubeClient.getCachedChannelAvatar(fc.channelId)
        if (!freshUrl.isNullOrBlank() && freshUrl != fc.avatarUrl) {
          runCatching { dao.followChannel(fc.copy(avatarUrl = freshUrl)) }
        }
      }

      val baseSnap = publishMutex.withLock { currentSnapshot }
      val finalStandouts = baseSnap.standoutOshoEpisodes
      val cleanFinalYtPool =
        (baseSnap.trendingPodcasts +
            baseSnap.channelEpisodes +
            cachedEpisodes.map { c ->
              DiscourseEpisode(
                slug = c.slug,
                seriesSlug = c.seriesSlug,
                seriesTitle = c.seriesTitle,
                title = c.title,
                index = c.episodeIndex,
                durationText = c.durationText,
                durationMs = c.durationMs,
                audioUrl = c.audioUrl,
                imageUrl = c.imageUrl,
                description = c.description,
                language = c.language,
                sourceType = com.oshostream.app.data.model.inferSourceTypeFromSlug(c.slug),
                primaryGenreId = c.primaryGenreId,
                subGenres = c.subGenresCsv.split(',').filter { it.isNotBlank() },
                tags = c.tagsCsv.split(',').filter { it.isNotBlank() },
                youtubeCategory = c.youtubeCategory,
                spokenFormat = c.spokenFormat,
                likeRatio = c.likeRatio,
              )
            })
          .distinctBy { it.slug }
          .filter { SpokenContentPurityGate.evaluateEpisode(it).isClean }
      val tAfterPrep = System.currentTimeMillis()
      val bridges =
        buildCrossSourceBridgePairs(rankedOsho, finalStandouts, cleanFinalYtPool, profile)
      val tAfterBridges = System.currentTimeMillis()
      val (adjItems, adjGenreTitle) =
        buildExploreAdjacentPicks(cleanFinalYtPool, relatedEdges, profile, impByItem, disliked)
      val (featEntityName, featEntityEps) =
        buildFeaturedEntityCarousel(
          entityEdges = entityEdges,
          episodePool = (cleanFinalYtPool + finalStandouts).distinctBy { it.slug },
          profile = profile,
          dislikedKeys = disliked,
          variationSeed = variationSeed,
        )
      val (likeSeedTitle, likeMix) =
        buildFeaturedLikeHighlight(
          progressList = progressList,
          mixes = currentSnapshot.madeForYouMixes,
          rankedOsho = rankedOsho,
          episodePool = cleanFinalYtPool,
          recentProgress = recentSeries,
          variationSeed = variationSeed,
        )
      val attributedTrending =
        currentSnapshot.trendingPodcasts.map { ep ->
          if (ep.recommendationReason.isNotBlank()) ep
          else
            ep.copy(
              recommendationReason =
                RecommendationScoringBrain.explainPickReason(
                  ep.title,
                  ep.seriesTitle,
                  ep.durationMs,
                  profile,
                )
            )
        }
      val attributedOsho =
        currentSnapshot.bestOshoCollections.map { s ->
          if (s.recommendationReason.isNotBlank()) s
          else
            s.copy(
              recommendationReason =
                RecommendationScoringBrain.explainPickReason(
                  s.title,
                  s.channelName ?: "Discourse Archive",
                  3_600_000L,
                  profile,
                  s.episodeCount,
                )
            )
        }
      val followedYtpShows =
        savedSeries
          .filter { it.seriesSlug.startsWith("ytp:") }
          .map { s ->
            DiscourseSeries(
              slug = s.seriesSlug,
              title = s.title,
              language = s.language.ifBlank { "series" },
              episodeCount = s.episodeCount,
              imageUrl = s.imageUrl,
              sourceType = ContentSource.YOUTUBE_PLAYLIST,
              recommendationReason = "Following",
            )
          }
      val followedShowSlugSet = followedYtpShows.map { it.slug }.toHashSet()
      val followedChNames = followedChannels.map { it.channelName.lowercase() }.toHashSet()
      val discoveredShowSeries =
        runCatching {
            val rawEntities = dao.getDiscoveredShows(100)
            val staleIds =
              rawEntities
                .filter { ent ->
                  !SpokenContentPurityGate.isStrictSpokenShowPlaylist(ent.toDiscourseSeries()) ||
                    SpokenContentPurityGate.isSuspectedFanCompilationPlaylist(
                      ent.title,
                      ent.parentChannelName,
                    )
                }
                .map { it.playlistSlug }
            if (staleIds.isNotEmpty()) {
              dao.deleteDiscoveredShowsBySlugs(staleIds)
            }
            val cleanEntitiesBySlug =
              rawEntities
                .filterNot { it.playlistSlug in staleIds }
                .associateBy { it.playlistSlug }

            val candidates =
              (followedYtpShows + cleanEntitiesBySlug.values.map { it.toDiscourseSeries() })
                .distinctBy { it.slug }
                .filter { show ->
                  show.slug !in disliked &&
                    (show.slug in followedShowSlugSet ||
                      SpokenContentPurityGate.isStrictSpokenShowPlaylist(show)) &&
                    (languageFilter == "all" ||
                      languageFilter == "channels" ||
                      show.language.equals(languageFilter, ignoreCase = true) ||
                      show.language.equals("playlist", ignoreCase = true) ||
                      show.slug in followedShowSlugSet)
                }
                .sortedByDescending { show ->
                  val ent = cleanEntitiesBySlug[show.slug]
                  val quality = ent?.affinityScore ?: 0.55f
                  val isFollowedShow = if (show.slug in followedShowSlugSet) 1.5f else 0f
                  val isFromFollowedCh =
                    if ((show.channelName?.lowercase() ?: "") in followedChNames) 0.25f else 0f
                  val topicMatch =
                    if (
                      profile.topThemes.any { gid ->
                        ent?.topicTagsCsv?.contains(gid, ignoreCase = true) == true
                      }
                    )
                      0.15f
                    else 0f
                  isFollowedShow + quality + isFromFollowedCh + topicMatch
                }

            // Enforce channel diversity: max 2 shows per creator in recommendation pool
            val perCreatorCounts = HashMap<String, Int>()
            buildList {
                candidates.forEach { show ->
                  val creatorKey =
                    (show.channelId?.takeIf { it.isNotBlank() }
                        ?: show.channelName?.takeIf { it.isNotBlank() }
                        ?: show.slug)
                      .lowercase()
                  val used = perCreatorCounts[creatorKey] ?: 0
                  if (used < 2 || show.slug in followedShowSlugSet) {
                    add(show)
                    perCreatorCounts[creatorKey] = used + 1
                  }
                }
              }
              .take(16)
          }
          .getOrDefault(emptyList())
      val finalCommitted =
        publishMutex.withLock {
          currentSnapshot =
            currentSnapshot.copy(
              podcastCategories =
                ytmCategoriesSnapshot.ifEmpty { currentSnapshot.podcastCategories },
              podcastShelves =
                ytmShelvesSnapshot.ifEmpty { currentSnapshot.podcastShelves },
              personalYouTubeFeed =
                personalFeedSnapshot.ifEmpty { currentSnapshot.personalYouTubeFeed },
              personalYouTubeChips =
                personalChipsSnapshot.ifEmpty { currentSnapshot.personalYouTubeChips },
              isPersonalYouTubeFeedActive =
                isPersonalYouTubeActiveSnapshot ||
                  (youtubeClient.isPersonalYouTubeAuthActive() &&
                    currentSnapshot.isPersonalYouTubeFeedActive),
              ytmPodcastShows = ytmShowsSnapshot.ifEmpty { currentSnapshot.ytmPodcastShows },
              discoveredShows = discoveredShowSeries.ifEmpty { currentSnapshot.discoveredShows },
              trendingPodcasts =
                attributedTrending.map { ep ->
                  ep.copy(
                    title = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(ep.title),
                    recommendationReason =
                      com.oshostream.app.ui.util.DisplayMetaFormatter.stripInternalJargon(
                        ep.recommendationReason
                      ),
                  )
                },
              bestOshoCollections =
                attributedOsho.map { s ->
                  s.copy(
                    title = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(s.title),
                    recommendationReason =
                      com.oshostream.app.ui.util.DisplayMetaFormatter.stripInternalJargon(
                        s.recommendationReason
                      ),
                  )
                },
              youtubeDiscourses =
                currentSnapshot.youtubeDiscourses.map { ep ->
                  ep.copy(
                    title = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(ep.title),
                    recommendationReason =
                      com.oshostream.app.ui.util.DisplayMetaFormatter.stripInternalJargon(
                        ep.recommendationReason
                      ),
                  )
                },
              crossSourceBridgePairs = bridges,
              exploreAdjacentItems = adjItems,
              exploreAdjacentGenreTitle = adjGenreTitle,
              activeUserGenres = activeGenres,
              genreDistribution = genreDist,
              featuredEntityName = featEntityName,
              featuredEntityEpisodes = featEntityEps,
              featuredLikeSeedTitle = likeSeedTitle,
              featuredLikeMix = likeMix,
              cacheSchemaVersion = CURRENT_CACHE_SCHEMA_VERSION,
              refreshGeneration = refreshNonce,
            )
          currentSnapshot
        }
      onPartialUpdate(finalCommitted)

      bgEnrichScope.launch { saveCachedHome(languageFilter, finalCommitted) }
      val tEnd = System.currentTimeMillis()
      android.util.Log.i(
        "CadenceHomePerf",
        "computeHome breakdown lang=$languageFilter catalogMs=${tAfterCatalog - tRecStart} profileMs=${tAfterProfile - tAfterCatalog} setupMs=${tBeforeGate - tAfterCatalog} gateMs=${tAfterGate - tBeforeGate} postPrepMs=${tAfterPrep - tAfterGate} bridgeMs=${tAfterBridges - tAfterPrep} postMs=${tEnd - tAfterGate} totalMs=${tEnd - tRecStart}",
      )
      finalCommitted
    }

  private fun buildBecauseReasonLabel(
    recent: PlaybackProgressEntity?,
    entityEdges: List<EntityEdgeEntity>,
  ): String {
    if (recent == null) return ""
    val ent = entityEdges.firstOrNull { it.itemKey == recent.episodeSlug }?.entityLabel
    return if (!ent.isNullOrBlank() && !ent.equals(recent.seriesTitle, true)) {
      "Sharing concepts with $ent & ${recent.seriesTitle}"
    } else {
      "Matching depth & themes from ${recent.seriesTitle}"
    }
  }

  private fun buildCrossSourceBridgePairs(
    rankedOsho: List<DiscourseSeries>,
    standoutOshoEps: List<DiscourseEpisode>,
    youtubePool: List<DiscourseEpisode>,
    profile: UnifiedInterestProfile,
  ): List<CrossSourceBridgePair> {
    if (rankedOsho.isEmpty() || youtubePool.isEmpty()) return emptyList()
    val pairs = mutableListOf<CrossSourceBridgePair>()
    val usedOsho = HashSet<String>()
    val usedYt = HashSet<String>()
    val candidateGenres =
      (profile.topThemes.filter { OshoGenreTaxonomy.L2_BY_ID.containsKey(it) } +
          listOf(
            "advaita_vedanta",
            "zen_taoism",
            "depth_psychology_jung",
            "stoicism_resilience",
            "physics_cosmology",
          ))
        .distinct()
        .take(5)

    val oshoScan = rankedOsho.take(60)
    val ytScan = youtubePool.take(40)
    for (gid in candidateGenres) {
      if (pairs.size >= 2) break
      val oshoMatch =
        oshoScan.firstOrNull { s ->
          s.slug !in usedOsho &&
            (s.primaryGenreId == gid ||
              gid in s.subGenres ||
              (s.primaryGenreId.isBlank() &&
                s.subGenres.isEmpty() &&
                gid in
                  OshoGenreClassifier.classify(
                      s.title,
                      seriesTitle = s.slug,
                      episodeCount = s.episodeCount,
                      isOshoSource = true,
                    )
                    .orderedSubGenres))
        } ?: continue
      val ytMatch =
        ytScan.firstOrNull { ep ->
          ep.slug !in usedYt &&
            (ep.primaryGenreId == gid ||
              gid in ep.subGenres ||
              (ep.primaryGenreId.isBlank() &&
                ep.subGenres.isEmpty() &&
                gid in
                  OshoGenreClassifier.classify(
                      ep.title,
                      tags = ep.tags,
                      description = ep.description,
                      creatorName = ep.seriesTitle,
                    )
                    .orderedSubGenres))
        } ?: continue
      usedOsho.add(oshoMatch.slug)
      usedYt.add(ytMatch.slug)
      val oshoEp = standoutOshoEps.firstOrNull { it.seriesSlug == oshoMatch.slug }
      val label = OshoGenreTaxonomy.L2_BY_ID[gid]?.title ?: OshoGenreTaxonomy.titleForGenreId(gid)
      pairs.add(
        CrossSourceBridgePair(
          id = "bridge_${gid}_${oshoMatch.slug}",
          conceptLabel = label,
          genreId = gid,
          oshoSeries = oshoMatch,
          oshoEpisode = oshoEp,
          youtubeEpisode = ytMatch.copy(recommendationReason = "YouTube perspective on $label"),
        )
      )
    }
    return pairs
  }

  private fun buildExploreAdjacentPicks(
    ytPool: List<DiscourseEpisode>,
    relatedEdges: List<YouTubeRelatedEntity>,
    profile: UnifiedInterestProfile,
    impByKey: Map<String, RecommendationImpressionEntity>,
    dislikedKeys: Set<String>,
  ): Pair<List<DiscourseEpisode>, String> {
    val graphEps =
      relatedEdges
        .filter {
          it.targetType == "video" &&
            !RecommendationScoringBrain.isSpokenContentNoise(
              it.title,
              it.uploaderName,
              it.durationMs,
            )
        }
        .map { edgeToEpisode(it) }
    val impCounts = impByKey.mapValues { it.value.impressionCount }
    return RecommendationScoringBrain.selectAdjacentExplorePicks(
      cleanPool = ytPool + graphEps,
      profile = profile,
      impressionCounts = impCounts,
      dislikedKeys = dislikedKeys,
    )
  }

  suspend fun loadGenreExploreBatch(
    genreId: String,
    languageFilter: String,
  ): Pair<List<DiscourseSeries>, List<DiscourseEpisode>> =
    withContext(Dispatchers.IO) {
      val normGenreId = OshoGenreTaxonomy.normalizeGenreId(genreId)
      val genreDef = OshoGenreTaxonomy.L2_BY_ID[normGenreId]
      val catalogLang =
        if (languageFilter == "hindi" || languageFilter == "english") languageFilter else "all"
      val oshoAll = runCatching { client.fetchCatalogSeries(catalogLang) }.getOrDefault(emptyList())
      val matchingSeries =
        oshoAll.filter { it.primaryGenreId == normGenreId || normGenreId in it.subGenres }.take(16)

      val cached =
        dao
          .getGenreTaggedEpisodes(180)
          .filter { it.primaryGenreId == normGenreId || normGenreId in it.subGenresCsv.split(',') }
          .map { c ->
            DiscourseEpisode(
              slug = c.slug,
              seriesSlug = c.seriesSlug,
              seriesTitle = c.seriesTitle,
              title = c.title,
              index = c.episodeIndex,
              durationText = c.durationText,
              durationMs = c.durationMs,
              audioUrl = c.audioUrl,
              imageUrl = c.imageUrl,
              description = c.description,
              language = c.language,
              sourceType = com.oshostream.app.data.model.inferSourceTypeFromSlug(c.slug),
              primaryGenreId = c.primaryGenreId,
              subGenres = c.subGenresCsv.split(',').filter { it.isNotBlank() },
              tags = c.tagsCsv.split(',').filter { it.isNotBlank() },
              youtubeCategory = c.youtubeCategory,
              spokenFormat = c.spokenFormat,
              likeRatio = c.likeRatio,
              recommendationReason = "${genreDef?.shortLabel ?: "Topic"} pick",
            )
          }

      val live =
        if (cached.size < 6 && genreDef != null) {
          runCatching { youtubeClient.fetchGenreDiscoveryBatch(genreDef, languageFilter, 10) }
            .getOrDefault(emptyList())
        } else emptyList()

      val eps =
        (cached + live)
          .distinctBy { it.slug }
          .filter { SpokenContentPurityGate.evaluateEpisode(it).isClean }
          .take(18)
      matchingSeries to eps
    }

  private fun buildAdoptedSlugSet(
    progressList: List<PlaybackProgressEntity>,
    savedSeries: List<SavedSeriesEntity>,
    followedChannels: List<FollowedChannelEntity>,
  ): Set<String> = buildSet {
    progressList.forEach {
      add(it.episodeSlug)
      if (it.isCompleted || it.positionMs > 120_000L) add(it.seriesSlug)
    }
    savedSeries.forEach { add(it.seriesSlug) }
    followedChannels.forEach { add("ytch:${it.channelId}") }
  }

  private fun rankOshoCatalog(
    catalog: List<DiscourseSeries>,
    languageFilter: String,
    profile: UnifiedInterestProfile,
    impressionsByKey: Map<String, RecommendationImpressionEntity>,
    adoptedSlugs: Set<String>,
    dislikedKeys: Set<String>,
    relatedEdges: List<YouTubeRelatedEntity>,
    refreshNonce: Int,
    deprioritizeSlugs: Set<String> = emptySet(),
  ): List<DiscourseSeries> {
    val relatedThemeSet =
      relatedEdges
        .flatMap { RecommendationScoringBrain.detectThemes("${it.title} ${it.uploaderName}") }
        .toHashSet()
    val creatorKeyBySlug =
      catalog.associate { s ->
        s.slug to
          s.title
            .lowercase()
            .replace(OSHO_TITLE_VOLUME_REGEX, "")
            .replace(OSHO_TITLE_PAREN_REGEX, "")
            .trim()
            .take(18)
      }
    val liftBySlug =
      catalog.associate { s ->
        val ts = RecommendationScoringBrain.detectThemes("${s.slug} ${s.title}", s.episodeCount)
        val overlap = ts.count { it in relatedThemeSet }
        val lift = if (overlap > 0) 0.75f else if (!s.imageUrl.isNullOrBlank()) 0.35f else 0.1f
        s.slug to lift
      }
    val rankedHead =
      RecommendationScoringBrain.rankWithStickyAndMmr(
        candidates = catalog,
        impressionsByKey = impressionsByKey,
        engagedKeys = adoptedSlugs,
        dislikedKeys = dislikedKeys,
        profile = profile,
        refreshNonce = refreshNonce,
        deprioritizeSlugs = deprioritizeSlugs,
        maxResults = catalog.size.coerceAtMost(80).coerceAtLeast(1),
        maxPerCreator = 2,
        itemKey = { it.slug },
        creatorKey = { creatorKeyBySlug[it.slug] ?: it.title.take(18) },
        textForThemes = { "${it.slug} ${it.title} ${it.language}" },
        relatedLift = { liftBySlug[it.slug] ?: 0.35f },
        freshness = { s ->
          val depthDiff = abs(s.episodeCount - profile.preferredSeriesLength).toFloat()
          (1f - (depthDiff / 120f)).coerceIn(0.2f, 1f)
        },
        languageFit = { s ->
          if (languageFilter != "all") 1.0f
          else {
            if (s.language.equals("hindi", true)) profile.hindiRatio else (1f - profile.hindiRatio)
          }
        },
        alreadyGraduatedBonus = { s -> s.slug in adoptedSlugs },
      )
    return if (rankedHead.size >= catalog.size) rankedHead
    else (rankedHead + catalog.filterNot { it.slug in dislikedKeys }).distinctBy { it.slug }
  }

  private fun extractChannelsFromRelatedGraph(
    edges: List<YouTubeRelatedEntity>
  ): List<DiscourseSeries> {
    val out = mutableListOf<DiscourseSeries>()
    val seen = HashSet<String>()
    for (edge in edges) {
      val handle = edge.uploaderHandle?.takeIf { it.isNotBlank() } ?: continue
      val curated = YouTubeSpokenClient.isCuratedHandle(handle)
      // Pillar 4: Do NOT promote arbitrary 1-hop related uploaders blindly unless curated or
      // multi-item strong craft
      if (!curated) continue
      if (
        !SpokenContentPurityGate.evaluateTrack(
            title = edge.title,
            uploader = edge.uploaderName,
            durationMs = edge.durationMs,
            isTrustedTier0 = true,
          )
          .isClean
      ) {
        continue
      }
      if (!seen.add(handle)) continue
      out.add(
        DiscourseSeries(
          slug = "ytch:$handle",
          title = edge.uploaderName.ifBlank { handle },
          language = "Curated • Matches Listen",
          episodeCount = 0,
          imageUrl = edge.avatarUrl ?: youtubeClient.getCachedChannelAvatar(handle),
          sourceType = ContentSource.YOUTUBE_CHANNEL,
          channelId = handle,
          channelName = edge.uploaderName,
        )
      )
    }
    return out
  }

  internal fun buildDynamicChannelPicks(
    languageFilter: String,
    followedChannels: List<FollowedChannelEntity>,
    discoveredChannels: List<DiscourseSeries>,
    resolvedAvatars: Map<String, String?>,
    profile: UnifiedInterestProfile,
    impressionsByKey: Map<String, RecommendationImpressionEntity>,
    dislikedKeys: Set<String>,
    refreshNonce: Int,
  ): List<DiscourseSeries> {
    val curatedByKey =
      HashMap<String, com.oshostream.app.data.remote.CuratedSpokenChannel>().apply {
        YouTubeSpokenClient.CURATED_CHANNELS.forEach { ch ->
          put(ch.channelHandleOrId.lowercase(), ch)
          if (ch.channelId.isNotBlank()) put(ch.channelId.lowercase(), ch)
        }
      }
    val followedList = mutableListOf<DiscourseSeries>()
    val seenKeys = HashSet<String>()

    fun canonKey(rawId: String?, name: String): String =
      YouTubeSpokenClient.canonicalChannelKey(rawId, name)

    followedChannels.forEach { fc ->
      val cur = curatedByKey[fc.channelId.lowercase()]
      val cKey = canonKey(fc.channelId, fc.channelName)
      val inferredLang =
        cur?.language ?: YouTubeSpokenClient.detectSpokenLanguageHint(fc.channelName)
      val matchesFilter =
        when (languageFilter) {
          "all",
          "channels",
          "audiobooks",
          "browse" -> true
          "hindi" ->
            cur?.language.equals("hindi", true) ||
              inferredLang == "hindi" ||
              fc.channelName.any { it in '\u0900'..'\u097F' }
          "english" ->
            if (cur != null) cur.language.equals("english", true)
            else inferredLang != "hindi" && fc.channelName.none { it in '\u0900'..'\u097F' }
          else -> true
        }
      if (matchesFilter && "ytch:${fc.channelId}" !in dislikedKeys && seenKeys.add(cKey)) {
        val liveAvatar =
          resolvedAvatars[fc.channelId] ?: youtubeClient.getCachedChannelAvatar(fc.channelId)
        val label =
          if (cur != null) {
            "Following • ${cur.subtitle}"
          } else "Following • Spoken Channel"
        followedList.add(
          DiscourseSeries(
            slug = "ytch:${fc.channelId}",
            title = fc.channelName,
            language = label,
            episodeCount = 0,
            imageUrl = liveAvatar?.takeIf { it.isNotBlank() } ?: fc.avatarUrl,
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            channelId = fc.channelId,
            channelName = fc.channelName,
          )
        )
      }
    }

    val discoveryPool = mutableListOf<DiscourseSeries>()
    // Prioritize curated anchors first so rich @handle entries win canonical dedupe over raw
    // UC.../generic clones
    YouTubeSpokenClient.podcasterChannelsForLanguage(languageFilter).forEach { cur ->
      val cKey = canonKey(cur.channelHandleOrId, cur.title)
      if (seenKeys.add(cKey)) {
        val avatar =
          resolvedAvatars[cur.channelHandleOrId]
            ?: youtubeClient.getCachedChannelAvatar(cur.channelHandleOrId)
            ?: resolvedAvatars[cur.channelId]
        discoveryPool.add(
          DiscourseSeries(
            slug = "ytch:${cur.channelHandleOrId}",
            title = cur.title,
            language = "${cur.language.replaceFirstChar { it.uppercase() }} • ${cur.subtitle}",
            episodeCount = 0,
            imageUrl = avatar,
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            channelId = cur.channelHandleOrId,
            channelName = cur.title,
          )
        )
      }
    }

    discoveredChannels.forEach { dc ->
      val handle = dc.channelId ?: dc.slug.removePrefix("ytch:")
      val cKey = canonKey(handle, dc.title)
      val isTrustedCh =
        YouTubeSpokenClient.isCuratedHandle(handle) ||
          dc.recommendationReason == "Recommended channel" ||
          dc.recommendationReason == "Spoken podcast" ||
          dc.recommendationReason.startsWith("Audited Podcast")
      val chRole = YouTubeSpokenClient.channelRoleForHandle(handle)
      if (
        SpokenContentPurityGate.isHardExcludedNewsOutlet(handle, dc.title) ||
          (!SpokenContentPurityGate.isStrictPodcastChannel(dc, chRole) &&
            (!isTrustedCh || chRole == ChannelRole.AUDIOBOOK || chRole == ChannelRole.DISCOURSE))
      )
        return@forEach
      val cur = curatedByKey[handle.lowercase()]
      val text = "${dc.title} ${dc.language}"
      val hint = cur?.language ?: YouTubeSpokenClient.detectSpokenLanguageHint(text)
      val matchesLang =
        when (languageFilter) {
          "hindi" -> hint == "hindi" || dc.title.any { it in '\u0900'..'\u097F' }
          "english" -> hint != "hindi" && dc.title.none { it in '\u0900'..'\u097F' }
          else -> true
        }
      if (matchesLang && seenKeys.add(cKey)) {
        val av =
          dc.imageUrl?.takeIf { it.isNotBlank() }
            ?: resolvedAvatars[handle]
            ?: youtubeClient.getCachedChannelAvatar(handle)
        discoveryPool.add(dc.copy(imageUrl = av))
      }
    }

    val rankedDiscover =
      RecommendationScoringBrain.rankWithStickyAndMmr(
        candidates = discoveryPool,
        impressionsByKey = impressionsByKey,
        engagedKeys = emptySet(),
        dislikedKeys = dislikedKeys,
        profile = profile,
        refreshNonce = refreshNonce,
        maxResults = 14,
        maxPerCreator = 1,
        itemKey = { it.slug },
        creatorKey = { canonKey(it.channelId ?: it.slug, it.title) },
        textForThemes = { "${it.title} ${it.language}" },
        relatedLift = { ch -> RecommendationScoringBrain.channelDiscoveryLift(ch.language) },
        freshness = { ch -> RecommendationScoringBrain.channelDiscoveryFreshness(ch.language) },
        languageFit = { ch ->
          val isHindi = ch.language.contains("hindi", true)
          if (languageFilter == "all" || languageFilter == "channels") {
            if (isHindi) profile.hindiRatio else (1f - profile.hindiRatio)
          } else 1f
        },
      )
    return (followedList + rankedDiscover).distinctBy {
      canonKey(it.channelId ?: it.slug, it.title)
    }
  }

  private fun buildBecauseShelf(
    recent: PlaybackProgressEntity?,
    rankedOsho: List<DiscourseSeries>,
    relatedEdges: List<YouTubeRelatedEntity>,
    booksPool: List<DiscourseSeries>,
    dislikedKeys: Set<String>,
  ): List<DiscourseSeries> {
    if (recent == null) return emptyList()
    val recentSlug = recent.episodeSlug
    val recentSeriesSlug = recent.seriesSlug
    val isRecentYt =
      YouTubeSpokenClient.isYouTubeSlug(recentSlug) || recentSeriesSlug.startsWith("yt")
    val recentVid =
      if (isRecentYt) {
        recentSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
      } else null

    val recentThemes =
      RecommendationScoringBrain.detectThemes(
        "${recentSeriesSlug} ${recent.seriesTitle} ${recent.episodeTitle}"
      )
    val out = mutableListOf<DiscourseSeries>()

    // 1. If YouTube listen, prioritize clean spoken YouTube relatedItems edges for this exact video
    // first
    if (recentVid != null) {
      relatedEdges
        .filter {
          it.sourceVideoId == recentVid &&
            !RecommendationScoringBrain.isSpokenContentNoise(
              it.title,
              it.uploaderName,
              it.durationMs,
            )
        }
        .take(8)
        .map { edgeToSeries(it) }
        .filterNot { it.slug in dislikedKeys || it.slug == recentSeriesSlug }
        .forEach { out.add(it) }
    }

    // 2. Sibling Osho discourse series matching the talk's conceptual themes (works cross-source!)
    rankedOsho
      .filter { s ->
        s.slug != recentSeriesSlug &&
          RecommendationScoringBrain.detectThemes("${s.slug} ${s.title}", s.episodeCount).any {
            it in recentThemes
          }
      }
      .take(6)
      .forEach { out.add(it) }

    // 3. Bridge Audiobooks / YouTube Playlist matching the Osho discourse when recent is Osho
    if (!isRecentYt && recentThemes.isNotEmpty()) {
      booksPool
        .filter { b ->
          b.slug !in dislikedKeys &&
            RecommendationScoringBrain.detectThemes("${b.title} ${b.channelName.orEmpty()}").any {
              it in recentThemes
            }
        }
        .take(4)
        .forEach { out.add(it) }
    }

    return out.distinctBy { it.slug }.take(10)
  }

  private fun edgeToSeries(edge: YouTubeRelatedEntity): DiscourseSeries {
    val creatorLabel = edge.uploaderName.ifBlank { "Spoken Pick" }
    return if (edge.targetType == "playlist") {
      DiscourseSeries(
        slug = edge.targetId,
        title = edge.title,
        language = "$creatorLabel • Series",
        episodeCount = edge.durationMs.toInt().coerceAtLeast(1),
        imageUrl = edge.thumbUrl,
        sourceType = ContentSource.YOUTUBE_PLAYLIST,
        channelId = edge.uploaderHandle,
        channelName = edge.uploaderName,
      )
    } else {
      DiscourseSeries(
        slug = edge.targetId,
        title = edge.title,
        language = "$creatorLabel • Related",
        episodeCount = 1,
        imageUrl = edge.thumbUrl,
        sourceType = ContentSource.YOUTUBE_VIDEO,
        channelId = edge.uploaderHandle,
        channelName = edge.uploaderName,
      )
    }
  }

  private fun edgeToEpisode(edge: YouTubeRelatedEntity): DiscourseEpisode {
    val vid = edge.targetId.removePrefix("ytv:")
    return DiscourseEpisode(
      slug = "ytv:$vid",
      seriesSlug = edge.uploaderHandle?.let { "ytch:$it" } ?: "ytv:$vid",
      seriesTitle = edge.uploaderName.ifBlank { "Related Spoken" },
      title = edge.title,
      index = 1,
      durationText = "",
      durationMs = edge.durationMs,
      audioUrl = "ytv:$vid",
      imageUrl = edge.thumbUrl,
      description = "Related on YouTube",
      language = edge.uploaderHandle ?: "",
      sourceType = ContentSource.YOUTUBE_CHANNEL,
      publishedDate = "Related",
      channelAvatarUrl = edge.avatarUrl,
    )
  }

  private fun greetingForBucket(timeBucket: Int): String =
    when (timeBucket) {
      0 -> "Picked for your morning"
      1 -> "Picked for your afternoon"
      else -> "Picked for your evening"
    }

  private fun deduplicateSeriesFamily(list: List<DiscourseSeries>): List<DiscourseSeries> {
    val seenFamilies = HashSet<String>()
    val seenImages = HashSet<String>()
    val result = mutableListOf<DiscourseSeries>()
    for (s in list) {
      val baseFamily =
        s.title
          .lowercase()
          .replace(
            Regex(
              "(vol(?:ume)?\\.?[\\s\\-:_]*\\d+|part[\\s\\-:_]*\\d+|bhag[\\s\\-:_]*\\d+|#?\\d+[-–]\\d+|#\\d+)"
            ),
            "",
          )
          .replace(Regex("\\([^)]*\\)"), "")
          .replace(Regex("[^a-z0-9\\u0900-\\u097F]"), "")
          .take(18)
      val img = s.imageUrl?.takeIf { it.isNotBlank() }
      if (seenFamilies.add(baseFamily) && (img == null || seenImages.add(img))) {
        result.add(s)
      }
    }
    return result
  }

  private suspend fun buildPreviewCardForSeries(
    series: DiscourseSeries,
    timeBucket: Int,
    idx: Int,
    profile: UnifiedInterestProfile,
    cachedAudioBySlug: Map<String, EpisodeCacheEntity> = emptyMap(),
    completedSlugs: Set<String> = emptySet(),
    inProgressEpisodeSlug: String? = null,
  ): LecturePreviewCard? {
    val detail = client.fetchSeriesDetail(series.slug)
    val selection =
      RecommendationScoringBrain.selectStandoutOshoEpisode(
        series = series,
        episodes = detail.episodes,
        profile = profile,
        cachedAudioBySlug = cachedAudioBySlug,
        completedSlugs = completedSlugs,
        inProgressEpisodeSlug = inProgressEpisodeSlug,
      )
    val ep =
      selection?.first
        ?: detail.episodes.firstOrNull { it.audioUrl.isNotBlank() }
        ?: detail.episodes.firstOrNull()
        ?: return null
    val fullEp =
      if (ep.description.isBlank() || ep.audioUrl.isBlank()) {
        try {
          client.fetchEpisodeDetail(ep.slug, series.slug, series.title, ep.index)
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (_: Exception) {
          ep
        }
      } else ep

    val canonicalSeriesSlug = detail.series.slug.ifBlank { series.slug }
    val rawCanonicalTitle =
      com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(
          detail.series.title.ifBlank { series.title }
        )
        .replace(Regex("""\s+\d{1,2}-\d{1,3}$"""), "")
        .trim()
    // Avoid displaying an unrelated box-set album title (e.g. "Prem Hai Dwar Prabhu Ka 01-04")
    // beneath a named discourse talk
    val seriesPrefix = rawCanonicalTitle.lowercase().split(' ').take(2).joinToString(" ")
    val canonicalSeriesTitle =
      if (seriesPrefix.length >= 4 && !fullEp.title.lowercase().contains(seriesPrefix)) {
        "Osho"
      } else {
        rawCanonicalTitle.ifBlank { fullEp.seriesTitle }
      }
    val mergedImg =
      fullEp.imageUrl?.takeIf { it.isNotBlank() }
        ?: detail.series.imageUrl?.takeIf { it.isNotBlank() }
        ?: series.imageUrl
    val finalEp =
      fullEp.copy(
        seriesSlug = canonicalSeriesSlug,
        seriesTitle = canonicalSeriesTitle,
        imageUrl = mergedImg,
      )
    if (finalEp.audioUrl.isBlank()) return null

    val rawSynopsis = finalEp.description.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
    val langLabel = series.language.lowercase().replaceFirstChar { it.uppercase() }
    val synopsis =
      if (rawSynopsis.isBlank()) {
        "An intimate $langLabel discourse from ${series.title} exploring meditation, awareness, and inner silence."
      } else {
        toEditorialSentenceCase(rawSynopsis)
      }

    val startMs = if (finalEp.durationMs > 300_000L) 150_000L else 20_000L
    val themes =
      RecommendationScoringBrain.detectThemes("${series.slug} ${series.title}", series.episodeCount)
    val reason =
      selection?.second
        ?: when {
          themes.any { it in profile.topThemes.take(2) } -> "Matches Your Taste"
          idx == 0 && timeBucket == 0 -> "Morning Reflection"
          idx == 0 && timeBucket == 2 -> "Evening Calm"
          series.episodeCount <= 12 -> "Quick Listen"
          else -> "Deep Discourse"
        }

    return LecturePreviewCard(
      episode = finalEp,
      synopsis = synopsis,
      previewStartMs = startMs,
      previewDurationMs = 45_000L,
      reasonTag = reason,
    )
  }

  /**
   * Loads next infinite-scroll recommendation page for Zone 4: pulls continuation pages from
   * NewPipe search, fresh RSS items from clean discovered channels, and standout Osho middle talks
   * from unexplored series.
   */
  suspend fun loadMoreHomeRecommendations(
    languageFilter: String,
    currentSnapshot: HomeRecommendations,
  ): HomeRecommendations =
    withContext(Dispatchers.IO) {
      val catalogLang =
        if (languageFilter == "hindi" || languageFilter == "english") languageFilter else "all"
      val allSeries =
        runCatching { client.fetchCatalogSeries(catalogLang) }.getOrDefault(emptyList())
      val events = dao.getListeningEventsExpanded(1000)
      val progressList = dao.getAllProgressList()
      val disliked = dao.getDislikedKeys().toHashSet()
      val followedChannels = runCatching { dao.getFollowedChannelsList() }.getOrDefault(emptyList())
      val savedSeries = runCatching { dao.getSavedSeriesList() }.getOrDefault(emptyList())
      val catalogMap = allSeries.associateBy { it.slug }
      val profile =
        buildInterestProfileFromDao(
          seriesLookup = catalogMap,
          timeBucket =
            RecommendationScoringBrain.bucketForHour(
              Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            ),
          events = events,
          progressList = progressList,
          disliked = disliked,
        )
      val loadMoreCtx =
        HomeScoringRanker.buildPersonalizationContext(
          profile = profile,
          progressList = progressList,
          dislikedKeys = disliked,
          seriesCatalogBySlug = catalogMap,
        )

      val pageOffset = currentSnapshot.feedPage.coerceAtLeast(1)
      val existingSlugs =
        (currentSnapshot.trendingPodcasts +
            currentSnapshot.personalYouTubeFeed +
            currentSnapshot.channelEpisodes +
            currentSnapshot.standoutOshoEpisodes +
            currentSnapshot.youtubeDiscourses)
          .map { it.slug }
          .toHashSet()
      val existingTitleKeys =
        (currentSnapshot.trendingPodcasts +
            currentSnapshot.personalYouTubeFeed +
            currentSnapshot.standoutOshoEpisodes)
          .mapNotNull { ep ->
            RecommendationScoringBrain.normalizeTitleDedupeKey(ep.title).takeIf { it.isNotBlank() }
          }
          .toHashSet()

      val topicSeeds =
        profile.topThemes
          .mapNotNull { RecommendationScoringBrain.getThemeDef(it)?.searchSeedQuery }
          .ifEmpty {
            listOf("philosophy psychology conversation podcast", "mindset science deep talk")
          }
      val seedPool =
        (currentSnapshot.personalYouTubeFeed + currentSnapshot.trendingPodcasts).filter {
          it.slug.startsWith("ytv:")
        }
      val watchNextSeed =
        seedPool.getOrNull((pageOffset - 1) % seedPool.size.coerceAtLeast(1))?.slug

      data class LoadMoreBatch(
        val personalized: List<DiscourseEpisode>,
        val podcasts: List<DiscourseEpisode>,
        val watchNext: List<DiscourseEpisode>,
        val shows: List<DiscourseSeries>,
      )
      val (nextPersonalized, nextPodcasts, nextWatchNext, nextYtmShows) =
        coroutineScope {
          val a = async {
            runCatching {
                youtubeClient.fetchPersonalizedHomeFeed(
                  loadMore = true,
                  themeSeeds = topicSeeds,
                  seedVideoIds = seedPool.take(4).map { it.slug },
                  followedChannelIds = followedChannels.map { it.channelId },
                  followedSeriesSlugs = savedSeries.map { it.seriesSlug },
                  variationSeed = pageOffset,
                )
              }
              .getOrDefault(emptyList())
          }
          val b = async {
            runCatching {
                youtubeClient.fetchMoreDiscoveryPodcasts(
                  languageFilter = languageFilter,
                  topicQueries = topicSeeds,
                  existingSlugs = existingSlugs,
                  limit = 16,
                )
              }
              .getOrDefault(emptyList())
          }
          val c = async {
            if (watchNextSeed.isNullOrBlank()) emptyList()
            else
              runCatching {
                  youtubeClient.fetchWatchNextRecommendations(watchNextSeed, loadMore = false)
                }
                .getOrDefault(emptyList())
          }
          val d = async {
            runCatching { youtubeClient.fetchYouTubeMusicPodcastsHub(loadMore = true).shows }
              .getOrDefault(emptyList())
          }
          LoadMoreBatch(a.await(), b.await(), c.await(), d.await())
        }

      val combinedNextPodcasts =
        (nextPersonalized + nextPodcasts + nextWatchNext)
          .distinctBy { it.slug }
          .filter { ep ->
            ep.slug !in existingSlugs &&
              RecommendationScoringBrain.normalizeTitleDedupeKey(ep.title) !in existingTitleKeys &&
              !HomeScoringRanker.isEpisodeExcluded(ep, loadMoreCtx)
          }
          .sortedByDescending { ep ->
            HomeScoringRanker.computePersonalizationBoost(
              title = ep.title,
              creator = ep.seriesTitle,
              language = ep.language,
              genres = listOf(ep.primaryGenreId) + ep.subGenres,
              creatorId = ep.creatorHandle,
              ctx = loadMoreCtx,
            )
          }

      val isYtAuthActive = youtubeClient.isPersonalYouTubeAuthActive()
      val freshPersonalAppend =
        if (isYtAuthActive) {
          val ytPage =
            nextPersonalized.filter { ep ->
              ep.slug !in existingSlugs &&
                ep.slug !in disliked &&
                ep.seriesSlug !in disliked &&
                RecommendationScoringBrain.normalizeTitleDedupeKey(ep.title) !in existingTitleKeys
            }
          val boostPage =
            (nextWatchNext + nextPodcasts).filter { ep ->
              ep.slug !in existingSlugs &&
                ep.slug !in disliked &&
                ep.seriesSlug !in disliked &&
                RecommendationScoringBrain.normalizeTitleDedupeKey(ep.title) !in existingTitleKeys
            }
          com.oshostream.app.data.remote.YouTubeSpokenClient.blendYouTubeFirst80_20(
            ytHome = ytPage,
            cadenceBoost = boostPage,
            targetLimit = 24,
          )
        } else {
          nextPersonalized.filter { ep ->
            ep.slug !in existingSlugs &&
              RecommendationScoringBrain.normalizeTitleDedupeKey(ep.title) !in existingTitleKeys &&
              !HomeScoringRanker.isEpisodeExcluded(ep, loadMoreCtx)
          }
        }
      val existingShowSlugs = currentSnapshot.ytmPodcastShows.map { it.slug }.toHashSet()
      val freshShowsAppend =
        nextYtmShows.filter { show ->
          show.slug !in existingShowSlugs &&
            SpokenContentPurityGate.isStrictSpokenShowPlaylist(show) &&
            !HomeScoringRanker.isSeriesExcluded(show, loadMoreCtx)
        }

      val usedOshoSeries = currentSnapshot.standoutOshoEpisodes.map { it.seriesSlug }.toHashSet()
      val candidateOshoSeries =
        deduplicateSeriesFamily(allSeries)
          .filter {
            !HomeScoringRanker.isSeriesExcluded(
              it,
              loadMoreCtx,
              allowCompletedBooksFallback = true,
            ) && it.slug !in usedOshoSeries
          }
          .drop((pageOffset - 1) * 4)
          .take(4)

      val completedSlugs = progressList.filter { it.isCompleted }.map { it.episodeSlug }.toHashSet()
      val nextOshoStandouts = mutableListOf<DiscourseEpisode>()
      for (series in candidateOshoSeries) {
        if (nextOshoStandouts.size >= 3) break
        val card =
          runCatching {
              buildPreviewCardForSeries(
                series,
                profile.timeBucket,
                pageOffset,
                profile,
                emptyMap(),
                completedSlugs,
              )
            }
            .getOrNull()
        if (
          card != null &&
            card.episode.slug !in existingSlugs &&
            !HomeScoringRanker.isEpisodeExcluded(card.episode, loadMoreCtx)
        ) {
          nextOshoStandouts.add(card.episode)
        }
      }

      val updatedTrending =
        (currentSnapshot.trendingPodcasts + combinedNextPodcasts).distinctBy { it.slug }
      val updatedPersonal =
        (currentSnapshot.personalYouTubeFeed + freshPersonalAppend + nextWatchNext.take(4))
          .distinctBy { it.slug }
      val updatedYtmShows =
        (currentSnapshot.ytmPodcastShows + freshShowsAppend).distinctBy { it.slug }
      val updatedOsho =
        (currentSnapshot.standoutOshoEpisodes + nextOshoStandouts).distinctBy { it.slug }
      val updatedQuick =
        if (allSeries.isNotEmpty()) {
          (currentSnapshot.quickListens +
              allSeries
                .filterNot {
                  HomeScoringRanker.isSeriesExcluded(
                    it,
                    loadMoreCtx,
                    allowCompletedBooksFallback = true,
                  )
                }
                .drop(pageOffset * 8)
                .take(8))
            .distinctBy { it.slug }
        } else currentSnapshot.quickListens

      currentSnapshot.copy(
        trendingPodcasts = updatedTrending,
        personalYouTubeFeed = updatedPersonal,
        isPersonalYouTubeFeedActive =
          currentSnapshot.isPersonalYouTubeFeedActive || isYtAuthActive,
        ytmPodcastShows = updatedYtmShows,
        standoutOshoEpisodes = updatedOsho,
        quickListens = updatedQuick,
        hasMoreFeed =
          combinedNextPodcasts.isNotEmpty() ||
            nextOshoStandouts.isNotEmpty() ||
            freshShowsAppend.isNotEmpty(),
        feedPage = pageOffset + 1,
      )
    }

  private fun computeStats(
    events: List<ListeningEventEntity>,
    progressList: List<PlaybackProgressEntity>,
  ): ListeningStats {
    val totalMs = maxOf(events.sumOf { it.listenedMs }, progressList.sumOf { it.positionMs })
    val days =
      events
        .map { TimeUnit.MILLISECONDS.toDays(it.recordedAt) }
        .ifEmpty { progressList.map { TimeUnit.MILLISECONDS.toDays(it.lastPlayedAt) } }
        .distinct()
        .sortedDescending()

    val today = TimeUnit.MILLISECONDS.toDays(System.currentTimeMillis())
    var streak = 0
    if (days.isNotEmpty()) {
      var expected = if (days.first() >= today - 1) days.first() else -1L
      for (d in days) {
        if (d == expected) {
          streak++
          expected--
        } else break
      }
    }
    val daily7d =
      (6 downTo 0).map { offset ->
        val targetDay = today - offset
        val dayMs =
          events
            .filter { TimeUnit.MILLISECONDS.toDays(it.recordedAt) == targetDay }
            .sumOf { it.listenedMs }
        (dayMs / 60_000L).toInt().coerceAtLeast(0)
      }
    val completedCount = progressList.count { it.isCompleted }
    return ListeningStats(
      totalMinutes = totalMs / 60_000L,
      streakDays = streak,
      completedTalks = completedCount,
      dailyMinutes7d = daily7d,
    )
  }

  private fun buildCrossSourceMadeForYouMixes(
    seriesPool: List<DiscourseSeries>,
    booksPool: List<DiscourseSeries>,
    channelPool: List<DiscourseSeries>,
    timeBucket: Int,
    profile: UnifiedInterestProfile,
    variationSeed: Int = 0,
  ): List<MadeForYouMix> {
    fun List<DiscourseSeries>.rotateBy(offset: Int): List<DiscourseSeries> {
      if (size <= 2) return this
      val s = offset.mod(size)
      return if (s == 0) this else drop(s) + take(s)
    }

    val usedMixSlugs = HashSet<String>()
    fun pickMixItems(
      primary: List<DiscourseSeries>,
      secondary: List<DiscourseSeries>,
      pCount: Int,
      sCount: Int,
    ): List<DiscourseSeries> {
      val freshPrimary = primary.filterNot { it.slug in usedMixSlugs }.ifEmpty { primary }
      val freshSecondary = secondary.filterNot { it.slug in usedMixSlugs }.ifEmpty { secondary }
      val picked =
        (freshPrimary.take(pCount) + freshSecondary.take(sCount)).distinctBy { it.slug }.take(6)
      picked.forEach { usedMixSlugs.add(it.slug) }
      return picked
    }

    val rotatedSeries = seriesPool.rotateBy(variationSeed * 2)
    val rotatedBooks = booksPool.rotateBy(variationSeed)

    val morningClarityPool =
      pickMixItems(
        primary =
          rotatedSeries
            .filter {
              val themes =
                RecommendationScoringBrain.detectThemes("${it.slug} ${it.title}", it.episodeCount)
              "vedanta_gita" in themes ||
                "stoic_philosophy" in themes ||
                "self_mastery_habits" in themes
            }
            .ifEmpty { rotatedSeries },
        secondary =
          rotatedBooks
            .filter {
              val themes = RecommendationScoringBrain.detectThemes(it.title)
              "stoic_philosophy" in themes ||
                "vedanta_gita" in themes ||
                "self_mastery_habits" in themes
            }
            .ifEmpty { rotatedBooks },
        pCount = 4,
        sCount = 2,
      )

    val eveningStillnessPool =
      pickMixItems(
        primary =
          rotatedSeries
            .filter {
              val themes =
                RecommendationScoringBrain.detectThemes("${it.slug} ${it.title}", it.episodeCount)
              "meditation_zen" in themes ||
                "buddha_dharma" in themes ||
                "mystics_devotion" in themes
            }
            .ifEmpty { rotatedSeries },
        secondary =
          rotatedBooks
            .filter {
              val themes = RecommendationScoringBrain.detectThemes(it.title)
              "meditation_zen" in themes ||
                "mystics_devotion" in themes ||
                "classic_literature" in themes
            }
            .ifEmpty { rotatedBooks },
        pCount = 4,
        sCount = 2,
      )

    val deepInquiryPool =
      pickMixItems(
        primary = rotatedSeries.filter { it.episodeCount >= 20 }.ifEmpty { rotatedSeries },
        secondary =
          channelPool.filterNot { it.language.startsWith("Following") }.ifEmpty { channelPool },
        pCount = 4,
        sCount = 2,
      )

    val commutePool =
      pickMixItems(
        primary = rotatedSeries.filter { it.episodeCount in 1..15 }.ifEmpty { rotatedSeries },
        secondary = rotatedBooks,
        pCount = 3,
        sCount = 3,
      )

    val stoicMindPool =
      pickMixItems(
        primary =
          rotatedBooks
            .filter {
              val t = RecommendationScoringBrain.detectThemes(it.title)
              "stoic_philosophy" in t || "psychology_depth" in t || "classic_literature" in t
            }
            .ifEmpty { rotatedBooks },
        secondary =
          rotatedSeries
            .filter {
              val t = RecommendationScoringBrain.detectThemes(it.title)
              "stoic_philosophy" in t || "vedanta_gita" in t
            }
            .ifEmpty { rotatedSeries },
        pCount = 4,
        sCount = 2,
      )

    val hindiPoetryPool =
      pickMixItems(
        primary =
          rotatedSeries
            .filter {
              it.language.contains("hindi", true) || it.title.any { c -> c in '\u0900'..'\u097F' }
            }
            .ifEmpty { rotatedSeries },
        secondary =
          rotatedBooks
            .filter {
              it.language.contains("hindi", true) || it.title.any { c -> c in '\u0900'..'\u097F' }
            }
            .ifEmpty { rotatedBooks },
        pCount = 4,
        sCount = 2,
      )

    val psychologyShadowPool =
      pickMixItems(
        primary =
          (channelPool + rotatedBooks)
            .filter {
              val txt = "${it.title} ${it.language}".lowercase()
              txt.contains("jung") ||
                txt.contains("psych") ||
                txt.contains("mind") ||
                txt.contains("philos")
            }
            .ifEmpty { channelPool + rotatedBooks },
        secondary = rotatedSeries,
        pCount = 4,
        sCount = 2,
      )

    val bridgeMixPool =
      pickMixItems(
        primary = channelPool.filterNot { it.imageUrl.isNullOrBlank() }.ifEmpty { channelPool },
        secondary =
          rotatedSeries.filterNot { it.imageUrl.isNullOrBlank() }.ifEmpty { rotatedSeries },
        pCount = 3,
        sCount = 3,
      )

    val fallbackCover =
      (seriesPool + booksPool + channelPool).firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl

    fun coverFor(pool: List<DiscourseSeries>, altOffset: Int = 0): String? =
      pool.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl
        ?: (seriesPool + booksPool)
          .filter { !it.imageUrl.isNullOrBlank() }
          .let { it.getOrNull(altOffset.mod(it.size.coerceAtLeast(1)))?.imageUrl }
        ?: fallbackCover

    val catalog =
      listOfNotNull(
        if (morningClarityPool.isNotEmpty())
          MadeForYouMix(
            id = "mix_morning_clarity",
            title = "Morning Clarity Mix",
            subtitle = morningClarityPool.take(3).joinToString(", ") { it.title },
            badge = if (timeBucket == 0) "MORNING FOCUS" else "CLARITY MIX",
            seriesList = morningClarityPool,
            imageUrl = coverFor(morningClarityPool, 0),
          )
        else null,
        if (eveningStillnessPool.isNotEmpty())
          MadeForYouMix(
            id = "mix_evening_stillness",
            title = if (timeBucket == 2) "Evening Stillness Mix" else "Zen, Kabir & Mystics Mix",
            subtitle = eveningStillnessPool.take(3).joinToString(", ") { it.title },
            badge = if (timeBucket == 2) "EVENING PICK" else "STILLNESS",
            seriesList = eveningStillnessPool,
            imageUrl = coverFor(eveningStillnessPool, 1),
          )
        else null,
        if (deepInquiryPool.isNotEmpty())
          MadeForYouMix(
            id = "mix_deep_inquiry",
            title = "Deep Inquiry Mix",
            subtitle = deepInquiryPool.take(3).joinToString(", ") { it.title },
            badge = if (profile.topThemes.isNotEmpty()) "TASTE MATCH" else "DEEP DIVE",
            seriesList = deepInquiryPool,
            imageUrl = coverFor(deepInquiryPool, 2),
          )
        else null,
        if (stoicMindPool.isNotEmpty())
          MadeForYouMix(
            id = "mix_stoic_mind",
            title = "Stoic & Mind Mix",
            subtitle = stoicMindPool.take(3).joinToString(", ") { it.title },
            badge = "PHILOSOPHY",
            seriesList = stoicMindPool,
            imageUrl = coverFor(stoicMindPool, 3),
          )
        else null,
        if (hindiPoetryPool.isNotEmpty())
          MadeForYouMix(
            id = "mix_hindi_classics",
            title = "Hindi Discourses & Classics",
            subtitle = hindiPoetryPool.take(3).joinToString(", ") { it.title },
            badge = "HINDI HERITAGE",
            seriesList = hindiPoetryPool,
            imageUrl = coverFor(hindiPoetryPool, 4),
          )
        else null,
        if (psychologyShadowPool.isNotEmpty())
          MadeForYouMix(
            id = "mix_psychology_depth",
            title = "Jung & Depth Mix",
            subtitle = psychologyShadowPool.take(3).joinToString(", ") { it.title },
            badge = "INNER DEPTH",
            seriesList = psychologyShadowPool,
            imageUrl = coverFor(psychologyShadowPool, 5),
          )
        else null,
        if (commutePool.isNotEmpty())
          MadeForYouMix(
            id = "mix_commute",
            title = "Short Commute & Books Mix",
            subtitle = commutePool.take(3).joinToString(", ") { it.title },
            badge = "QUICK LISTEN",
            seriesList = commutePool,
            imageUrl = coverFor(commutePool, 6),
          )
        else null,
        if (bridgeMixPool.isNotEmpty())
          MadeForYouMix(
            id = "mix_eastern_modern",
            title = "Eastern & Modern Bridge",
            subtitle = bridgeMixPool.take(3).joinToString(", ") { it.title },
            badge = "CROSS-SOURCE",
            seriesList = bridgeMixPool,
            imageUrl = coverFor(bridgeMixPool, 7),
          )
        else null,
      )
    if (catalog.size <= 5) return catalog
    val themeToMixId =
      mapOf(
        "vedanta_gita" to "mix_morning_clarity",
        "self_mastery_habits" to "mix_morning_clarity",
        "meditation_zen" to "mix_evening_stillness",
        "buddha_dharma" to "mix_evening_stillness",
        "mystics_devotion" to "mix_evening_stillness",
        "stoic_philosophy" to "mix_stoic_mind",
        "psychology_depth" to "mix_psychology_depth",
        "classic_literature" to "mix_hindi_classics",
      )
    val themeLeadId = profile.topThemes.firstNotNullOfOrNull { themeToMixId[it] }
    val timeLeadId =
      when (timeBucket) {
        0 -> "mix_morning_clarity"
        2 -> "mix_evening_stillness"
        else -> null
      }
    val leadMix =
      catalog.firstOrNull { it.id == themeLeadId } ?: catalog.firstOrNull { it.id == timeLeadId }
    val remaining = if (leadMix != null) catalog.filter { it.id != leadMix.id } else catalog
    val rotShift =
      if (remaining.isEmpty()) 0 else kotlin.math.abs(variationSeed).mod(remaining.size)
    val rotatedTail =
      if (rotShift == 0) remaining else remaining.drop(rotShift) + remaining.take(rotShift)
    return buildList {
      if (leadMix != null) add(leadMix)
      rotatedTail.forEach { if (size < 6 && none { m -> m.id == it.id }) add(it) }
    }
  }

  private fun buildFeaturedEntityCarousel(
    entityEdges: List<EntityEdgeEntity>,
    episodePool: List<DiscourseEpisode>,
    profile: UnifiedInterestProfile,
    dislikedKeys: Set<String>,
    variationSeed: Int,
  ): Pair<String, List<DiscourseEpisode>> {
    val cleanPool =
      episodePool
        .filter { ep ->
          if (ep.slug in dislikedKeys) return@filter false
          val ev = SpokenContentPurityGate.evaluateEpisode(ep)
          ev.isClean &&
            (ep.sourceType == ContentSource.OSHO_WORLD ||
              ev.spokenQualityScore >= SpokenContentPurityGate.MIN_TALK_QUALITY_SCORE)
        }
        .distinctBy { it.slug }
    if (cleanPool.isEmpty()) return "" to emptyList()

    val curatedAnchors =
      listOf(
        "Carl Jung",
        "Marcus Aurelius",
        "Ashtavakra",
        "Buddha",
        "Dostoevsky",
        "Viktor Frankl",
        "Vivekananda",
        "Richard Dawkins",
        "Alan Watts",
      )
    val graphAnchors =
      entityEdges
        .filter {
          val clean = it.entityLabel.trim()
          clean.length in 4..28 &&
            !com.oshostream.app.ui.util.SearchAndHomePolicies.isGenericFormatEntity(clean) &&
            !clean.contains("rashifal", true) &&
            !clean.contains("bhakti", true) &&
            !clean.contains("horoscope", true)
        }
        .groupBy {
          it.entityLabel.trim().split(" ").joinToString(" ") { w ->
            w.replaceFirstChar { ch -> ch.uppercase() }
          }
        }
        .entries
        .sortedByDescending { it.value.sumOf { e -> e.confidence.toDouble() } }
        .map { it.key }
    val rankedCandidateLabels =
      (graphAnchors + curatedAnchors)
        .distinctBy { it.lowercase() }
        .mapNotNull { label ->
          val token = label.lowercase()
          val matches =
            cleanPool.filter { ep ->
              val hay = "${ep.title} ${ep.seriesTitle} ${ep.tags.joinToString(" ")}".lowercase()
              hay.contains(token)
            }
          if (matches.size >= 2) label to matches.take(8) else null
        }
    if (rankedCandidateLabels.isEmpty()) return "" to emptyList()
    val chosenIdx = kotlin.math.abs(variationSeed).mod(rankedCandidateLabels.size)
    val (entityLabel, eps) = rankedCandidateLabels[chosenIdx]
    val themed =
      eps.sortedByDescending { ep ->
        RecommendationScoringBrain.computeAffinityForText("${ep.title} ${ep.seriesTitle}", profile)
      }
    return entityLabel to themed
  }

  private fun buildFeaturedLikeHighlight(
    progressList: List<PlaybackProgressEntity>,
    mixes: List<MadeForYouMix>,
    rankedOsho: List<DiscourseSeries>,
    episodePool: List<DiscourseEpisode>,
    recentProgress: PlaybackProgressEntity?,
    variationSeed: Int,
  ): Pair<String, MadeForYouMix?> {
    val seedCandidates =
      (progressList.filter { it.positionMs >= 60_000L }.map { it.seriesTitle } +
          rankedOsho.take(3).map { it.title })
        .map { it.trim() }
        .filter { it.length >= 3 }
        .distinct()
    val seedTitle =
      seedCandidates.getOrNull(
        kotlin.math.abs(variationSeed).mod(seedCandidates.size.coerceAtLeast(1))
      ) ?: recentProgress?.seriesTitle.orEmpty()
    val distinctMixCandidates = mixes.drop(1).ifEmpty { mixes }
    if (distinctMixCandidates.isNotEmpty()) {
      val pickIdx = kotlin.math.abs(variationSeed).mod(distinctMixCandidates.size)
      val chosenMix = distinctMixCandidates[pickIdx]
      val mixGenres =
        chosenMix.seriesList.map { it.primaryGenreId }.filter { it.isNotBlank() }.toSet()
      val mixLangs =
        chosenMix.seriesList.map { it.language.lowercase() }.filter { it.isNotBlank() }.toSet()
      val epLangBySlug = episodePool.associateBy({ it.slug }, { it.language.lowercase() })
      val alignedSeed =
        (progressList
            .filter { it.positionMs >= 60_000L }
            .map { p -> p.seriesTitle to epLangBySlug[p.episodeSlug].orEmpty() } +
            rankedOsho
              .filter { it.primaryGenreId in mixGenres || it.language.lowercase() in mixLangs }
              .take(3)
              .map { s -> s.title to s.language.lowercase() })
          .firstOrNull { (t, lang) ->
            t.trim().length >= 3 && (mixLangs.isEmpty() || lang.isBlank() || lang in mixLangs)
          }
          ?.first ?: chosenMix.seriesList.firstOrNull()?.title ?: seedTitle
      return alignedSeed.ifBlank { chosenMix.title } to chosenMix
    }
    val fallbackSeries = rankedOsho.take(5)
    if (fallbackSeries.isEmpty() && episodePool.isEmpty()) return "" to null
    val fallbackMix =
      MadeForYouMix(
        id = "mix_featured_highlight",
        title = "Quiet Inquiry & Wisdom",
        subtitle = fallbackSeries.take(3).joinToString(", ") { it.title },
        badge = "FEATURED MIX",
        seriesList = fallbackSeries,
        imageUrl =
          fallbackSeries.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl
            ?: episodePool.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl,
      )
    return seedTitle.ifBlank { "Your Listening" } to fallbackMix
  }

  private suspend fun buildInterestProfileFromDao(
    seriesLookup: Map<String, DiscourseSeries> = emptyMap(),
    timeBucket: Int =
      RecommendationScoringBrain.bucketForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)),
    events: List<ListeningEventEntity>? = null,
    progressList: List<PlaybackProgressEntity>? = null,
    bookmarks: List<BookmarkEntity>? = null,
    savedSeries: List<SavedSeriesEntity>? = null,
    followedChannels: List<FollowedChannelEntity>? = null,
    searchHistory: List<SearchHistoryEntity>? = null,
    disliked: Set<String>? = null,
    cachedEpisodes: List<EpisodeCacheEntity>? = null,
    entityEdges: List<EntityEdgeEntity>? = null,
    customPlaylists: List<CustomPlaylistEntity>? = null,
    plTracksList: List<PlaylistTrackEntity>? = null,
    transitionSeedKeys: List<String> = emptyList(),
  ): UnifiedInterestProfile {
    val loadedEvents = events ?: dao.getListeningEventsExpanded(1000)
    val loadedProg = progressList ?: dao.getAllProgressList()
    val loadedBm = bookmarks ?: dao.getAllBookmarksList()
    val loadedSaved = savedSeries ?: dao.getSavedSeriesList()
    val loadedFollowed = followedChannels ?: dao.getFollowedChannelsList()
    val loadedSearch = searchHistory ?: dao.getSearchHistoryList()
    val loadedDisliked = disliked ?: dao.getDislikedKeys().toHashSet()
    val loadedCached =
      cachedEpisodes ?: runCatching { dao.getGenreTaggedEpisodes(200) }.getOrDefault(emptyList())
    val userGenreWeights = runCatching { dao.getUserGenreWeightsList() }.getOrDefault(emptyList())
    val loadedEntities =
      entityEdges ?: runCatching { dao.getRecentEntityEdges(200) }.getOrDefault(emptyList())
    val loadedDownloads = runCatching { dao.getAllDownloadsList() }.getOrDefault(emptyList())
    val loadedPlaylists =
      customPlaylists ?: runCatching { dao.getAllPlaylistsList() }.getOrDefault(emptyList())
    val loadedPlTracks =
      plTracksList ?: runCatching { dao.getAllPlaylistTracksList() }.getOrDefault(emptyList())
    val loadedPins = runCatching { dao.getPinnedItemsList() }.getOrDefault(emptyList())
    val loadedPrefs = runCatching { dao.getAllSeriesPlaybackPrefsList() }.getOrDefault(emptyList())
    val loadedTranscripts =
      runCatching { dao.getTranscriptCachesList(30) }.getOrDefault(emptyList())
    val loadedDiscCh = runCatching { dao.getAllDiscoveredChannels() }.getOrDefault(emptyList())
    val loadedTransitions =
      runCatching {
          if (transitionSeedKeys.isNotEmpty()) {
            dao.getTransitionsFrom(transitionSeedKeys.distinct(), 40)
          } else {
            dao.getRecentTransitions(60)
          }
        }
        .getOrDefault(emptyList())

    return RecommendationScoringBrain.buildInterestProfile(
      events = loadedEvents,
      progressList = loadedProg,
      bookmarks = loadedBm,
      savedSeries = loadedSaved,
      followedChannels = loadedFollowed,
      searchHistory = loadedSearch,
      dislikedKeys = loadedDisliked,
      allSeriesLookup = seriesLookup,
      timeBucket = timeBucket,
      onboardingThemes = prefs?.getOnboardingThemes() ?: emptySet(),
      onboardingLanguage = prefs?.onboardingLanguage ?: "all",
      onboardingAttentionMs = prefs?.onboardingAttentionMs ?: 0L,
      userGenreWeights = userGenreWeights,
      entityEdges = loadedEntities,
      cachedEpisodes = loadedCached,
      explorationRatioMode = prefs?.explorationRatioMode ?: "balanced",
      sessionSoftSkippedKeys = activeSessionSoftSkips(),
      downloads = loadedDownloads,
      customPlaylists = loadedPlaylists,
      playlistTracks = loadedPlTracks,
      pinnedItems = loadedPins,
      seriesPrefs = loadedPrefs,
      transcripts = loadedTranscripts,
      discoveredChannels = loadedDiscCh,
      recentTransitions = loadedTransitions,
    )
  }

  suspend fun buildCurrentInterestProfile(): UnifiedInterestProfile =
    withContext(Dispatchers.IO) { buildInterestProfileFromDao() }

  suspend fun buildUserTasteSnapshotJson(profileId: String, profileName: String): String =
    withContext(Dispatchers.IO) {
      val profile = buildCurrentInterestProfile()
      val followedChannels = dao.getFollowedChannelsList().map { it.channelId }
      val savedSeries = dao.getSavedSeriesList().map { it.seriesSlug }
      val disliked = dao.getDislikedKeys()
      val topThemesMap =
        profile.normalizedThemes.entries
          .filter { it.value > 0.05f }
          .sortedByDescending { it.value }
          .take(8)
          .associate { it.key to it.value }
      val topCreatorsMap =
        profile.creatorScores.entries
          .sortedByDescending { it.value }
          .take(10)
          .associate { it.key to it.value }
      val snapshot =
        UserTasteSnapshot(
          profileId = profileId,
          profileName = profileName,
          generatedAtMs = System.currentTimeMillis(),
          hasCompletedOnboarding = prefs?.hasCompletedOnboarding == true,
          onboardingLanguage = prefs?.onboardingLanguage ?: "all",
          onboardingThemes = prefs?.getOnboardingThemes()?.toList()?.sorted() ?: emptyList(),
          onboardingAttentionMs = prefs?.onboardingAttentionMs ?: 0L,
          hindiRatio = profile.hindiRatio,
          topThemes = topThemesMap,
          topCreators = topCreatorsMap,
          attentionGlobalMedianMs = profile.attentionProfile.globalAttentionMedianMs,
          attentionVideoAudioRatio = profile.attentionProfile.videoPreferenceRatio,
          followedChannels = followedChannels,
          savedSeriesSlugs = savedSeries,
          dislikedKeys = disliked,
          engagedPlaysCount = profile.engagedPlaysCount,
        )
      val prettyJson = Json {
        prettyPrint = true
        encodeDefaults = true
      }
      prettyJson.encodeToString(snapshot)
    }

  suspend fun importUserTasteSnapshotJson(rawJson: String): Result<UserTasteSnapshot> =
    withContext(Dispatchers.IO) {
      runCatching {
        val parser = Json { ignoreUnknownKeys = true }
        val snapshot = parser.decodeFromString<UserTasteSnapshot>(rawJson.trim())
        prefs?.let { p ->
          p.onboardingLanguage = snapshot.onboardingLanguage.ifBlank { "all" }
          if (snapshot.onboardingThemes.isNotEmpty()) {
            p.setOnboardingThemes(snapshot.onboardingThemes.toSet())
          }
          if (snapshot.onboardingAttentionMs > 0L) {
            p.onboardingAttentionMs = snapshot.onboardingAttentionMs
          }
          if (snapshot.hasCompletedOnboarding) {
            p.hasCompletedOnboarding = true
          }
        }
        val catalogBySlug =
          runCatching { client.fetchCatalogSeries("all").associateBy { it.slug } }
            .getOrDefault(emptyMap())
        snapshot.followedChannels.forEach { cid ->
          val cleanId = cid.trim()
          if (cleanId.isNotBlank()) {
            val known =
              YouTubeSpokenClient.CURATED_CHANNELS.firstOrNull {
                it.channelHandleOrId.equals(cleanId, true)
              }
            dao.followChannel(
              FollowedChannelEntity(
                channelId = cleanId,
                channelName = known?.title ?: cleanId.removePrefix("@"),
                channelUrl = known?.channelHandleOrId ?: cleanId,
                avatarUrl = youtubeClient.getCachedChannelAvatar(cleanId),
              )
            )
          }
        }
        snapshot.savedSeriesSlugs.forEach { slug ->
          val cleanSlug = slug.trim()
          if (cleanSlug.isNotBlank()) {
            val matched = catalogBySlug[cleanSlug]
            dao.saveSeries(
              SavedSeriesEntity(
                seriesSlug = cleanSlug,
                title =
                  matched?.title ?: cleanSlug.replace('-', ' ').replaceFirstChar { it.uppercase() },
                language = matched?.language ?: snapshot.onboardingLanguage,
                episodeCount = matched?.episodeCount ?: 0,
                imageUrl = matched?.imageUrl,
              )
            )
          }
        }
        snapshot.dislikedKeys.forEach { key ->
          val cleanKey = key.trim()
          if (cleanKey.isNotBlank()) {
            dao.dismissRecommendation(DislikedRecommendationEntity(targetKey = cleanKey))
          }
        }
        dao.clearHomeFeedCache()
        snapshot
      }
    }

  private fun episodeFromCacheRow(row: EpisodeCacheEntity): DiscourseEpisode {
    val rowSource =
      runCatching { ContentSource.valueOf(row.sourceType) }
        .getOrDefault(com.oshostream.app.data.model.inferSourceTypeFromSlug(row.slug))
    return DiscourseEpisode(
      slug = row.slug,
      seriesSlug = row.seriesSlug,
      seriesTitle = row.seriesTitle,
      title = row.title,
      index = row.episodeIndex,
      durationText = row.durationText,
      durationMs = row.durationMs,
      audioUrl = row.audioUrl,
      imageUrl = row.imageUrl,
      description = row.description,
      language = row.language,
      sourceType = rowSource,
      publishedDate = row.publishedDate,
      channelAvatarUrl = row.channelAvatarUrl,
      primaryGenreId = row.primaryGenreId,
      subGenres = row.subGenresCsv.split(',').filter { it.isNotBlank() },
      tags = row.tagsCsv.split(',').filter { it.isNotBlank() },
      youtubeCategory = row.youtubeCategory,
      spokenFormat = row.spokenFormat,
      likeRatio = row.likeRatio,
      creatorHandle =
        row.seriesSlug.takeIf { it.startsWith("ytch:") }?.removePrefix("ytch:").orEmpty(),
    )
  }

  /**
   * Filter-first smart Up Next queue builder:
   * - Enforces exact hard predicates for `same_speaker`, `short` (<25m), and `deep` (45m+)
   * - Seeds creator handles + inner-channel search for `same_speaker`
   * - Connects Downloads, Followed drops, Room duration ranges, Transition graph & seed-scoped
   *   YouTube graph
   */
  suspend fun buildSmartUpNextQueue(
    currentEpisode: DiscourseEpisode,
    excludeSlugs: Set<String>,
    vibeFilter: String = "best",
    homeFallbackPool: List<DiscourseEpisode> = emptyList(),
    limit: Int = 14,
    refreshNonce: Int = 0,
    isLoadMore: Boolean = false,
  ): Pair<List<DiscourseEpisode>, String> =
    withContext(Dispatchers.IO) {
      val transitionSeeds = buildQueueTransitionSeeds(currentEpisode)
      val profile = getQueueProfileCached(transitionSeeds)
      val disliked = runCatching { dao.getDislikedKeys().toHashSet() }.getOrDefault(hashSetOf())
      val isYt =
        YouTubeSpokenClient.isYouTubeSlug(currentEpisode.slug) ||
          currentEpisode.seriesSlug.startsWith("yt") ||
          currentEpisode.audioUrl.startsWith("ytv:")
      val ytVid = extractYtVideoIdForQueue(currentEpisode)

      val progressList = runCatching { dao.getAllProgressList() }.getOrDefault(emptyList())
      val completedSlugs = progressList.filter { it.isCompleted }.map { it.episodeSlug }.toHashSet()
      val upNextPersonalCtx =
        HomeScoringRanker.buildPersonalizationContext(
          profile = profile,
          progressList = progressList,
          dislikedKeys = disliked,
        )

      val rawCreatorLabel =
        currentEpisode.seriesTitle
          .takeIf {
            it.isNotBlank() &&
              !it.equals("Talk", true) &&
              !it.equals("Audiobook", true) &&
              !it.equals("Podcast", true) &&
              !it.equals("Spoken Talk", true)
          }
          .orEmpty()
      val currentThemes =
        RecommendationScoringBrain.detectThemes(
          "${currentEpisode.seriesTitle} ${currentEpisode.title} ${currentEpisode.description}"
        )
      val boundedLimit = limit.coerceIn(10, 24)

      coroutineScope {
        val watchNextDeferred = async {
          if (ytVid != null && vibeFilter != "same_speaker") {
            runCatching {
                withTimeoutOrNull(3500L) {
                    val primary =
                      youtubeClient.fetchWatchNextRecommendations(
                        videoIdOrSlug = ytVid,
                        loadMore = isLoadMore,
                        forceRefresh = !isLoadMore && refreshNonce > 0,
                        preferMusicRadio = false,
                      )
                    if (primary.size >= 6) primary
                    else {
                      val radioFallback =
                        youtubeClient.fetchWatchNextRecommendations(
                          videoIdOrSlug = ytVid,
                          loadMore = isLoadMore,
                          forceRefresh = !isLoadMore && refreshNonce > 0,
                          preferMusicRadio = true,
                        )
                      (primary + radioFallback).distinctBy { it.slug }
                    }
                  }
                  .orEmpty()
              }
              .getOrDefault(emptyList())
          } else emptyList()
        }
        val relatedDeferred = async {
          if (ytVid != null && vibeFilter != "same_speaker") {
            runCatching {
                withTimeoutOrNull(3000L) { youtubeClient.fetchRelatedGraphForVideo(ytVid) }
                  .orEmpty()
              }
              .getOrDefault(emptyList())
          } else emptyList()
        }
        val scopedStoredGraphDeferred = async {
          if (vibeFilter == "same_speaker") emptyList()
          else {
            val sessionVids =
              runCatching {
                  dao.getListeningEventsExpanded(12).take(5).mapNotNull { ev ->
                    ev.episodeSlug
                      .takeIf { it.startsWith("ytv:") || it.startsWith("ytc_ep:") }
                      ?.removePrefix("ytv:")
                      ?.removePrefix("ytc_ep:")
                      ?.substringBefore(":")
                      ?.takeIf { it.length >= 6 }
                  }
                }
                .getOrDefault(emptyList())
            val sourceVids = (listOfNotNull(ytVid) + sessionVids).distinct()
            if (sourceVids.isNotEmpty()) {
              runCatching { dao.getRelatedEdgesForSources(sourceVids, 50) }
                .getOrDefault(emptyList())
            } else emptyList()
          }
        }
        val sameCreatorDeferred = async {
          val out = mutableListOf<DiscourseEpisode>()
          // 1. Immediate Room & Downloads & Playlist lookup for creator
          val roomMatches =
            runCatching {
                dao.getCachedEpisodesByCreator(currentEpisode.seriesSlug, rawCreatorLabel, 40).map {
                  episodeFromCacheRow(it)
                }
              }
              .getOrDefault(emptyList())
          out.addAll(roomMatches)

          val cachedDl =
            runCatching {
                dao
                  .getAllDownloadsList()
                  .map { dl ->
                    DiscourseEpisode(
                      slug = dl.episodeSlug,
                      seriesSlug = dl.seriesSlug,
                      seriesTitle = dl.seriesTitle,
                      title = dl.episodeTitle,
                      index = 1,
                      durationText = "",
                      durationMs = dl.durationMs,
                      audioUrl = dl.audioUrl,
                      imageUrl = dl.imageUrl,
                      sourceType =
                        com.oshostream.app.data.model.inferSourceTypeFromSlug(dl.episodeSlug),
                    )
                  }
                  .filter { RecommendationScoringBrain.isSameCreatorEpisode(currentEpisode, it) }
              }
              .getOrDefault(emptyList())
          out.addAll(cachedDl)

          // 2. Resolve canonical channel handle if missing so Same Speaker always reaches channel
          // detail
          val cleanCreatorSearchLabel = rawCreatorLabel.removeSuffix("...").removeSuffix("…").trim()
          val explicitHandle =
            currentEpisode.creatorHandle.takeIf { it.isNotBlank() }
              ?: currentEpisode.seriesSlug.takeIf { it.startsWith("ytch:") }?.removePrefix("ytch:")
              ?: currentEpisode.language.takeIf { it.startsWith("@") || it.startsWith("UC") }
              ?: ytVid?.let { youtubeClient.peekCachedChannelHandle(it) }
              ?: roomMatches.firstNotNullOfOrNull {
                it.creatorHandle.takeIf { h -> h.isNotBlank() }
                  ?: it.seriesSlug.takeIf { s -> s.startsWith("ytch:") }?.removePrefix("ytch:")
              }
              ?: (if (vibeFilter == "same_speaker" && isYt && ytVid != null) {
                runCatching {
                    withTimeoutOrNull(3500L) {
                      youtubeClient.resolveChannelSlugForVideo(ytVid)?.removePrefix("ytch:")
                    }
                  }
                  .getOrNull()
              } else null)
              ?: (if (vibeFilter == "same_speaker" && isYt && cleanCreatorSearchLabel.length >= 2) {
                runCatching {
                    withTimeoutOrNull(4000L) {
                      youtubeClient.resolveChannelHandleForQuery(cleanCreatorSearchLabel)
                    }
                  }
                  .getOrNull()
              } else null)

          val targetChannelSlug =
            when {
              !explicitHandle.isNullOrBlank() -> "ytch:$explicitHandle"
              currentEpisode.seriesSlug.startsWith("ytch:") ||
                currentEpisode.seriesSlug.startsWith("ytp:") -> currentEpisode.seriesSlug
              else -> null
            }
          val takeCount = if (vibeFilter == "same_speaker") 18 else 3
          if (targetChannelSlug != null) {
            runCatching {
                kotlinx.coroutines
                  .withTimeoutOrNull(5000L) {
                    youtubeClient.fetchDetail(targetChannelSlug).episodes.take(takeCount)
                  }
                  .orEmpty()
              }
              .getOrDefault(emptyList())
              .let(out::addAll)
          } else if (!isYt && currentEpisode.seriesSlug.isNotBlank()) {
            runCatching {
                client
                  .fetchSeriesDetail(currentEpisode.seriesSlug)
                  ?.episodes
                  .orEmpty()
                  .take(takeCount)
              }
              .getOrDefault(emptyList())
              .let(out::addAll)
          }

          // 3. Dedicated video-search fallback when Same Speaker has < 8 items
          if (
            vibeFilter == "same_speaker" &&
              isYt &&
              cleanCreatorSearchLabel.length >= 2 &&
              out.count { it.slug != currentEpisode.slug && it.slug !in excludeSlugs } < 8
          ) {
            runCatching {
                kotlinx.coroutines
                  .withTimeoutOrNull(5500L) {
                    youtubeClient.searchSpokenEpisodesForCreator(
                      creatorName = cleanCreatorSearchLabel,
                      channelHandle = explicitHandle,
                      excludeSlugs = setOf(currentEpisode.slug),
                      limit = 16,
                    )
                  }
                  .orEmpty()
              }
              .getOrDefault(emptyList())
              .let(out::addAll)
          }
          out.distinctBy { it.slug } to explicitHandle
        }
        val filterSpecificRoomDeferred = async {
          val out = mutableListOf<DiscourseEpisode>()
          if (vibeFilter != "same_speaker") {
            val rangeRows =
              when (vibeFilter) {
                "short" ->
                  runCatching { dao.getCachedEpisodesByDurationRange(180_000L, 1_500_000L, 70) }
                    .getOrDefault(emptyList())
                "deep" ->
                  runCatching { dao.getCachedEpisodesByDurationRange(2_700_000L, 43_200_000L, 80) }
                    .getOrDefault(emptyList())
                else ->
                  runCatching { dao.getRecentSpokenCachedEpisodes(70) }.getOrDefault(emptyList())
              }
            out.addAll(rangeRows.map { episodeFromCacheRow(it) })

            // Include Downloads & Followed Channel Feed drops
            runCatching {
                dao.getAllDownloadsList().map { dl ->
                  DiscourseEpisode(
                    slug = dl.episodeSlug,
                    seriesSlug = dl.seriesSlug,
                    seriesTitle = dl.seriesTitle,
                    title = dl.episodeTitle,
                    index = 1,
                    durationText = "",
                    durationMs = dl.durationMs,
                    audioUrl = dl.audioUrl,
                    imageUrl = dl.imageUrl,
                    sourceType =
                      com.oshostream.app.data.model.inferSourceTypeFromSlug(dl.episodeSlug),
                  )
                }
              }
              .getOrDefault(emptyList())
              .let(out::addAll)

            runCatching { dao.getChannelFeedItemsList(40).map { it.toDiscourseEpisode() } }
              .getOrDefault(emptyList())
              .let(out::addAll)
          }
          out
        }
        val oshoStandoutDeferred = async {
          if (vibeFilter == "same_speaker" && isYt) return@async emptyList()
          val allSeries =
            runCatching { withTimeoutOrNull(2500L) { client.fetchCatalogSeries("all") }.orEmpty() }
              .getOrDefault(emptyList())
          val filteredSeries =
            allSeries.filter { s ->
              s.slug !in disliked &&
                s.slug != currentEpisode.seriesSlug &&
                (currentThemes.isEmpty() ||
                  RecommendationScoringBrain.detectThemes("${s.slug} ${s.title}", s.episodeCount)
                    .any { it in currentThemes })
            }
          val shift =
            if (refreshNonce > 0 && filteredSeries.size > 5)
              (refreshNonce * 3) % filteredSeries.size
            else 0
          val rotated =
            if (shift > 0) filteredSeries.drop(shift) + filteredSeries.take(shift)
            else filteredSeries
          val out = mutableListOf<DiscourseEpisode>()
          for (s in rotated.take(6)) {
            val card =
              runCatching {
                  withTimeoutOrNull(1200L) {
                    buildPreviewCardForSeries(
                      s,
                      profile.timeBucket,
                      1,
                      profile,
                      emptyMap(),
                      completedSlugs,
                    )
                  }
                }
                .getOrNull()
            if (card != null) out.add(card.episode)
          }
          out
        }

        val watchNextEps = watchNextDeferred.await()
        val directEdges = relatedDeferred.await()
        val relatedIds = buildSet {
          directEdges.forEach {
            add(it.targetId)
            add("ytv:${it.targetId}")
          }
          watchNextEps.forEach { ep ->
            add(ep.slug)
            HomeScoringRanker.extractRawVideoId(ep.slug)?.let { rawId ->
              add(rawId)
              add("ytv:$rawId")
            }
          }
        }
        val storedEdges = scopedStoredGraphDeferred.await()
        val (sameCreatorRawEps, resolvedCreatorHandle) = sameCreatorDeferred.await()
        val effectiveCurrentEp =
          if (!resolvedCreatorHandle.isNullOrBlank() && currentEpisode.creatorHandle.isBlank()) {
            currentEpisode.copy(creatorHandle = resolvedCreatorHandle)
          } else {
            currentEpisode
          }
        val sameCreatorEps =
          if (!resolvedCreatorHandle.isNullOrBlank()) {
            sameCreatorRawEps.map { ep ->
              if (ep.creatorHandle.isBlank()) ep.copy(creatorHandle = resolvedCreatorHandle) else ep
            }
          } else {
            sameCreatorRawEps
          }
        val roomAndFollowedEps = filterSpecificRoomDeferred.await()
        val oshoStandouts = oshoStandoutDeferred.await()

        val candidatePool =
          if (vibeFilter == "same_speaker") {
            // Keep Same Speaker strictly scoped to creator candidates + creator items in
            // fallback/cache!
            val matchingFallback =
              homeFallbackPool.filter {
                RecommendationScoringBrain.isSameCreatorEpisode(effectiveCurrentEp, it)
              }
            (sameCreatorEps + matchingFallback).distinctBy { it.slug }
          } else {
            buildList {
              addAll(watchNextEps)
              directEdges.forEach { add(edgeToEpisode(it)) }
              addAll(sameCreatorEps)
              addAll(roomAndFollowedEps)
              addAll(oshoStandouts)
              addAll(homeFallbackPool)
              storedEdges.forEach { add(edgeToEpisode(it)) }
            }
          }

        fun matchesVibe(ep: DiscourseEpisode): Boolean {
          if (
            ep.slug == currentEpisode.slug || ep.slug in excludeSlugs || ep.slug in completedSlugs
          )
            return false
          if (ep.slug in disliked || ep.seriesSlug in disliked) return false
          return when (vibeFilter) {
            "same_speaker" ->
              RecommendationScoringBrain.isSameCreatorEpisode(effectiveCurrentEp, ep)
            "short" -> ep.durationMs in 180_000L..1_500_000L
            "deep" -> ep.durationMs >= 2_700_000L
            else -> true
          }
        }

        val filterMatchesCount = candidatePool.count(::matchesVibe)
        val needsLiveDiscovery =
          vibeFilter != "same_speaker" &&
            ((vibeFilter == "deep" && filterMatchesCount < 8) ||
              (vibeFilter == "short" && filterMatchesCount < 6) ||
              (vibeFilter == "best" && filterMatchesCount < 6) ||
              (refreshNonce > 0 && filterMatchesCount < 14))

        val enrichedPool =
          if (needsLiveDiscovery) {
            val curIsHindi =
              YouTubeSpokenClient.detectSpokenLanguageHint(
                "${currentEpisode.title} ${currentEpisode.seriesTitle} ${currentEpisode.language}"
              ) == "hindi" || currentEpisode.language.equals("hindi", true)
            val langSuffix = if (curIsHindi) "hindi" else ""
            val themeIdx =
              if (currentThemes.isEmpty()) 0 else kotlin.math.abs(refreshNonce) % currentThemes.size
            val themeQuery =
              currentThemes.getOrNull(themeIdx)?.let {
                RecommendationScoringBrain.getThemeDef(it)?.searchSeedQuery
              }
            val cleanTitleSeed =
              currentEpisode.title
                .replace(Regex("[(\\[\\]|•]+"), " ")
                .split(Regex("\\s+"))
                .filter { it.length >= 4 }
                .take(3)
                .joinToString(" ")
            val vibeModifier =
              when (vibeFilter) {
                "short" -> "15 min 20 min short podcast talk"
                "deep" -> "full interview 1 hour audiobook philosophy"
                else -> null
              }
            val querySeed =
              listOfNotNull(
                  themeQuery,
                  cleanTitleSeed.takeIf { it.isNotBlank() && vibeFilter == "best" },
                  vibeModifier,
                  langSuffix.takeIf { it.isNotBlank() },
                )
                .distinct()
                .joinToString(" ")
                .ifBlank { "philosophy mindfulness podcast deep talk" }
            val langHint =
              if (curIsHindi || profile.hindiRatio > 0.65f) "hindi"
              else if (profile.hindiRatio < 0.35f) "english" else "all"
            val discovered =
              runCatching {
                  withTimeoutOrNull(3800L) {
                      youtubeClient.fetchMoreDiscoveryPodcasts(
                        languageFilter = langHint,
                        topicQueries = listOf(querySeed),
                        existingSlugs = excludeSlugs,
                        limit = 16,
                      )
                    }
                    .orEmpty()
                }
                .getOrDefault(emptyList())
            candidatePool + discovered
          } else candidatePool

        val filteredCandidatePool =
          enrichedPool
            .filterNot { ep ->
              HomeScoringRanker.isEpisodeExcluded(
                ep = ep,
                ctx = upNextPersonalCtx,
                allowCompletedFallback = (vibeFilter == "same_speaker"),
              )
            }
            .ifEmpty { enrichedPool }

        val ranked =
          rankQueueWithSafeRelaxation(
              currentEpisode = effectiveCurrentEp,
              candidates = filteredCandidatePool,
              profile = profile,
              disliked = disliked,
              excludeSlugs = excludeSlugs,
              completedSlugs = completedSlugs,
              relatedIds = relatedIds,
              vibeFilter = vibeFilter,
              limit = boundedLimit,
              refreshNonce = refreshNonce,
            )
            .let { strictRanked ->
              if (strictRanked.isNotEmpty() || filteredCandidatePool === enrichedPool) strictRanked
              else
                rankQueueWithSafeRelaxation(
                  currentEpisode = effectiveCurrentEp,
                  candidates = enrichedPool,
                  profile = profile,
                  disliked = disliked,
                  excludeSlugs = excludeSlugs,
                  completedSlugs = completedSlugs,
                  relatedIds = relatedIds,
                  vibeFilter = vibeFilter,
                  limit = boundedLimit,
                  refreshNonce = refreshNonce,
                )
            }

        val reason =
          queueReasonText(
            vibeFilter = vibeFilter,
            rawCreatorLabel = rawCreatorLabel,
            rankedEmpty = ranked.isEmpty(),
            attentionMedianMs = profile.attentionProfile.globalAttentionMedianMs,
          )
        ranked to reason
      }
    }
}
