package echo.music.iad1tya.podcast

import com.music.innertube.models.SongItem

/**
 * Pure, zero-network personal topic clusterer that builds `"By Topic"` shelves strictly from
 * the user's own followed creators, Gmail YouTube subscriptions, Watch Later / Saved episodes,
 * and related graph items. Never injects hardcoded Western lists or external search queries.
 */
object PersonalPodcastTopicClusterer {

  data class TopicShelf(
    val topic: String,
    val items: List<SongItem>,
  )

  private data class TopicRule(
    val label: String,
    val keywords: List<String>,
    val weightMultiplier: Int = 1,
  )

  private val RULES =
    listOf(
      TopicRule(
        label = "Business & Finance",
        keywords =
          listOf(
            "business", "finance", "money", "stock market", "stocks", "invest", "investing",
            "startup", "economy", "economic", "gdp", "nifty", "sensex", "crypto", "wealth",
            "tax", "mutual fund", "earning", "revenue", "billion", "crore", "banking",
            "central bank", "reserve bank", "rbi", "finnovation", "think school", "case study",
            "marketing", "entrepreneur", "ceo", "founder",
          ),
      ),
      TopicRule(
        label = "History & Culture",
        keywords =
          listOf(
            "history", "historical", "empire", "dynasty", "ancient", "civilization", "museum",
            "heritage", "culture", "mughal", "maurya", "gupta", "british raj", "partition",
            "independence", "1947", "revolution", "medieval", "mythology", "itihas", "इतिहास",
            "संस्कृति", "syllabuswithrohit", "world war",
          ),
      ),
      TopicRule(
        label = "Current Affairs & Geopolitics",
        keywords =
          listOf(
            "geopolitics", "geopolitical", "parliament", "supreme court", "foreign policy",
            "public policy", "union budget", "diplomacy", "border", "china", "pakistan",
            "west bank", "gaza", "ukraine", "nato", "election", "firstpost", "palki",
            "khabargaon", "shubhankar", "dhruv", "mohak", "nitish", "explainer", "ground report",
            "news pinch", "दुनिया",
          ),
      ),
      TopicRule(
        label = "Science & Tech",
        keywords =
          listOf(
            "science", "tech", "technology", "ai", "artificial intelligence", "llm", "space",
            "isro", "nasa", "physics", "quantum", "biology", "neuroscience", "microchip",
            "semiconductor", "robot", "robotics", "software", "engineering", "coding",
            "gadget", "future tech", "विज्ञान",
          ),
      ),
      TopicRule(
        label = "Philosophy & Mind",
        keywords =
          listOf(
            "philosophy", "mindset", "psychology", "habit", "focus", "stoic", "meaning of life",
            "consciousness", "meditation", "osho", "gita", "vedanta", "zen", "wisdom",
            "mental health", "discipline", "ego", "emotion", "silence", "दर्शन", "ध्यान",
          ),
      ),
      TopicRule(
        label = "Health & Medicine",
        keywords =
          listOf(
            "health", "doctor", "liver", "heart health", "cardio", "sleep", "diet", "nutrition",
            "protein", "fitness", "workout", "hormone", "cancer", "diabetes", "blood sugar",
            "alcohol", "longevity", "brain health", "gut health", "huberman", "dr.", "medical",
            "स्वास्थ्य",
          ),
      ),
      TopicRule(
        label = "Literature & Ideas",
        keywords =
          listOf(
            "book", "books", "literature", "author", "novel", "poetry", "poet", "writing",
            "sahitya", "saahitya", "storytelling", "reading", "essay", "biography", "cinema",
            "film", "filmmaking", "साहित्य", "किताब", "पुस्तक",
          ),
      ),
    )

  private val WORD_BOUNDARY_KEYWORDS =
    setOf(
      "ai", "llm", "gdp", "ceo", "rbi", "tax", "zen", "ego", "tech", "bank", "book", "books",
      "film", "diet", "novel", "story", "focus", "space", "coding", "robot", "money", "border",
      "health", "sleep", "cancer", "poet", "essay", "author", "invest", "stocks", "crypto",
    )

  private val COMPILED_WORD_REGEXES: Map<String, Regex> =
    RULES.flatMap { it.keywords }
      .filter { kw ->
        !kw.contains(' ') && kw.all { ch -> ch.code < 128 } && (kw.length <= 4 || kw in WORD_BOUNDARY_KEYWORDS)
      }
      .distinct()
      .associateWith { kw ->
        if (kw.endsWith(".")) {
          // Avoid dead `\b` after `.` so "Dr. Huberman" matches cleanly.
          Regex("""\b${Regex.escape(kw)}(?=\s|$)""")
        } else {
          Regex("""\b${Regex.escape(kw)}\b""")
        }
      }

  /**
   * Groups [items] into personal topic shelves.
   *
   * @param items Strictly user-owned / subscription / watch-history / related items.
   * @param minItemsPerShelf Shelves with fewer than this count are omitted to avoid sparse clutter.
   * @param maxShelves Maximum number of topic shelves emitted.
   * @param excludeVideoIds Optional IDs already featured above (e.g. top hero) so shelves feel fresh.
   */
  fun cluster(
    items: List<SongItem>,
    minItemsPerShelf: Int = 3,
    maxShelves: Int = 5,
    maxItemsPerShelf: Int = 10,
    excludeVideoIds: Set<String> = emptySet(),
  ): List<TopicShelf> {
    if (items.isEmpty()) return emptyList()
    val deduped =
      items
        .filter { it.id.isNotBlank() && it.id !in excludeVideoIds }
        .distinctBy { it.id }
    if (deduped.size < minItemsPerShelf) return emptyList()

    val buckets = LinkedHashMap<String, MutableList<SongItem>>()
    val usedIds = HashSet<String>()

    for (item in deduped) {
      val cleanDesc =
        item.description?.take(220)
          ?.replace(Regex("""(?i)subscribe|follow us|sponsored|promo code|https?://\S+"""), " ")
          .orEmpty()
      val hay =
        buildString {
          append(item.title)
          append(' ')
          item.artists.firstOrNull()?.name?.let { append(it) }
          if (cleanDesc.isNotBlank()) {
            append(' ')
            append(cleanDesc)
          }
        }.lowercase()

      var bestRule: String? = null
      var bestScore = 0
      for (rule in RULES) {
        var score = 0
        for (kw in rule.keywords) {
          val wordRe = COMPILED_WORD_REGEXES[kw]
          when {
            wordRe != null -> if (wordRe.containsMatchIn(hay)) score += 2 * rule.weightMultiplier
            kw.contains(' ') -> if (hay.contains(kw)) score += 3 * rule.weightMultiplier
            else -> if (hay.contains(kw)) score += 2 * rule.weightMultiplier
          }
        }
        if (score > bestScore) {
          bestScore = score
          bestRule = rule.label
        }
      }
      if (bestRule != null && bestScore > 0 && usedIds.add(item.id)) {
        buckets.getOrPut(bestRule) { mutableListOf() }.add(item)
      }
    }

    return buckets.entries
      .filter { it.value.size >= minItemsPerShelf }
      .sortedByDescending { it.value.size }
      .take(maxShelves)
      .map { (topic, list) ->
        TopicShelf(topic = topic, items = list.take(maxItemsPerShelf))
      }
  }
}
