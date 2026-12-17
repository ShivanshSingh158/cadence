package com.oshostream.app.data.local

import androidx.compose.runtime.Immutable

enum class SpokenFormat(val label: String) {
  SOLO_DISCOURSE("Discourse"),
  LONGFORM_CONVERSATION("Conversation"),
  AUDIOBOOK_FULL("Audiobook"),
  NARRATED_ESSAY("Essay"),
  GUIDED_PRACTICE("Guided Practice"),
  QNA_DIALOGUE("Q&A Dialogue"),
  PODCAST_EPISODE("Podcast"),
}

@Immutable
data class SpokenGenreL1(
  val id: String,
  val title: String,
  val subtitle: String,
  val iconKey: String,
)

@Immutable
data class SpokenGenreL2(
  val id: String,
  val parentL1Id: String,
  val title: String,
  val shortLabel: String,
  val oshoKeywords: List<String>,
  val youtubeKeywords: List<String>,
  val rssCategories: List<String>,
  val youtubeCategories: List<String>,
  val searchSeedEn: String,
  val searchSeedHi: String,
  val adjacentGenreIds: List<String>,
  val preferredTimeBuckets: Set<Int>,
  val negativeKeywords: List<String> = emptyList(),
)

@Immutable
data class GenreClassificationResult(
  val primaryL1Id: String,
  val primaryL2Id: String,
  val primaryL2Title: String,
  val subGenreScores: Map<String, Float>,
  val orderedSubGenres: List<String>,
  val spokenFormat: SpokenFormat,
  val extractedEntities: List<ExtractedEntity>,
  val genreConfidence: Float = 1.0f,
)

@Immutable
data class ExtractedEntity(
  val key: String,
  val label: String,
  val entityType: String, // "guest" | "thinker" | "hashtag" | "book"
  val confidence: Float = 1.0f,
)

object OshoGenreTaxonomy {

  val ALL_L1_GENRES: List<SpokenGenreL1> =
    listOf(
      SpokenGenreL1(
        "eastern_wisdom",
        "Eastern Wisdom & Mystics",
        "Vedanta, Zen, Buddha, Tantra & Sufi",
        "self_improvement",
      ),
      SpokenGenreL1(
        "philosophy_ideas",
        "Philosophy & Big Ideas",
        "Stoicism, Existentialism, Ethics & Inquiry",
        "psychology",
      ),
      SpokenGenreL1(
        "psychology_mind",
        "Mind & Neuroscience",
        "Depth Psychology, Brain, Trauma & Awareness",
        "neurology",
      ),
      SpokenGenreL1(
        "science_cosmos",
        "Science, AI & Cosmos",
        "Physics, Frontier Tech, Biology & Explainers",
        "science",
      ),
      SpokenGenreL1(
        "history_society",
        "History & Geopolitics",
        "Ancient Worlds, India, Strategy & Culture",
        "public",
      ),
      SpokenGenreL1(
        "founders_wealth",
        "Founders, Craft & Wealth",
        "Startups, Biographies, Habits & Finance",
        "trending_up",
      ),
      SpokenGenreL1(
        "literature_epics",
        "Literature & Epics",
        "World Classics, Indian Poetry & Mythology",
        "menu_book",
      ),
      SpokenGenreL1(
        "calm_focus",
        "Calm, Sleep & Essays",
        "Night Contemplation, Breathwork & Criticism",
        "nights_stay",
      ),
    )

  val ALL_L2_GENRES: List<SpokenGenreL2> =
    listOf(
      // 1. Eastern Wisdom & Mystics
      SpokenGenreL2(
        id = "meditation_mindfulness",
        parentL1Id = "eastern_wisdom",
        title = "Meditation & Mindfulness",
        shortLabel = "Meditation",
        oshoKeywords =
          listOf(
            "meditation",
            "dhyan",
            "awareness",
            "witnessing",
            "vipassana",
            "silent sitting",
            "vigyan",
          ),
        youtubeKeywords =
          listOf(
            "meditation",
            "mindfulness",
            "waking up",
            "sam harris",
            "tara brach",
            "presence",
            "guided meditation",
            "dhyan",
          ),
        rssCategories = listOf("religion & spirituality", "spirituality", "mental health"),
        youtubeCategories = listOf("Education", "Nonprofits & Activism"),
        searchSeedEn = "meditation mindfulness consciousness deep talk",
        searchSeedHi = "dhyan meditation osho mindfulness hindi",
        adjacentGenreIds =
          listOf("zen_taoism", "consciousness_perception", "breathwork_body_awareness"),
        preferredTimeBuckets = setOf(0, 2),
      ),
      SpokenGenreL2(
        id = "advaita_vedanta",
        parentL1Id = "eastern_wisdom",
        title = "Advaita, Gita & Vedanta",
        shortLabel = "Vedanta & Gita",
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
            "vedanta",
          ),
        youtubeKeywords =
          listOf(
            "vedanta",
            "advaita",
            "acharya prashant",
            "sarvapriyananda",
            "bhagavad gita",
            "upanishad",
            "nonduality",
            "non-duality",
          ),
        rssCategories = listOf("religion & spirituality", "philosophy", "hinduism"),
        youtubeCategories = listOf("Education", "Nonprofits & Activism"),
        searchSeedEn = "advaita vedanta sarvapriyananda upanishad talk",
        searchSeedHi = "acharya prashant ashtavakra gita vedanta hindi",
        adjacentGenreIds =
          listOf("buddha_dharma", "stoicism_resilience", "consciousness_perception"),
        preferredTimeBuckets = setOf(0, 1),
      ),
      SpokenGenreL2(
        id = "zen_taoism",
        parentL1Id = "eastern_wisdom",
        title = "Zen & Taoism",
        shortLabel = "Zen & Tao",
        oshoKeywords =
          listOf(
            "zen",
            "tao",
            "dogen",
            "hsin",
            "dang",
            "chuang tzu",
            "lao tzu",
            "bodhidharma",
            "koan",
            "spontaneity",
          ),
        youtubeKeywords =
          listOf(
            "zen",
            "taoism",
            "alan watts",
            "lao tzu",
            "tao te ching",
            "zen stories",
            "nonduality",
          ),
        rssCategories = listOf("philosophy", "religion & spirituality", "buddhism"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "alan watts zen taoism philosophy lecture",
        searchSeedHi = "zen stories tao philosophy hindi podcast",
        adjacentGenreIds =
          listOf("meditation_mindfulness", "buddha_dharma", "existentialism_meaning"),
        preferredTimeBuckets = setOf(2, 0),
      ),
      SpokenGenreL2(
        id = "buddha_dharma",
        parentL1Id = "eastern_wisdom",
        title = "Buddha & Dharma",
        shortLabel = "Buddhism",
        oshoKeywords =
          listOf(
            "buddha",
            "dhammo",
            "dhammapada",
            "heart sutra",
            "diamond sutra",
            "es dhammo",
            "gautam",
          ),
        youtubeKeywords =
          listOf(
            "buddhism",
            "thich nhat hanh",
            "vipassana",
            "dharma",
            "four noble truths",
            "dhamma",
          ),
        rssCategories = listOf("buddhism", "religion & spirituality"),
        youtubeCategories = listOf("Education", "Nonprofits & Activism"),
        searchSeedEn = "buddhism philosophy dharma lecture podcast",
        searchSeedHi = "gautam buddha dhammapada vipassana hindi",
        adjacentGenreIds = listOf("meditation_mindfulness", "advaita_vedanta", "zen_taoism"),
        preferredTimeBuckets = setOf(2, 0),
      ),
      SpokenGenreL2(
        id = "sufi_bhakti_mystics",
        parentL1Id = "eastern_wisdom",
        title = "Sufi, Kabir & Mystics",
        shortLabel = "Mystics",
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
            "hasid",
          ),
        youtubeKeywords =
          listOf("rumi", "sufi", "kabir", "bhakti", "mysticism", "spiritual poetry", "bulleh shah"),
        rssCategories = listOf("religion & spirituality", "arts", "books"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "rumi sufi mysticism poetry lecture",
        searchSeedHi = "kabir sufi bhakti mystics hindi talk",
        adjacentGenreIds =
          listOf("world_literature_classics", "indian_lit_poetry", "tantra_inner_alchemy"),
        preferredTimeBuckets = setOf(2),
      ),
      SpokenGenreL2(
        id = "tantra_inner_alchemy",
        parentL1Id = "eastern_wisdom",
        title = "Tantra & Inner Alchemy",
        shortLabel = "Tantra & Yoga",
        oshoKeywords =
          listOf(
            "tantra",
            "vigyan bhairav",
            "shiva",
            "sambhog",
            "krishna",
            "alpha",
            "omega",
            "ecstasy",
            "smriti",
            "chakra",
            "kundalini",
          ),
        youtubeKeywords =
          listOf(
            "tantra",
            "vigyan bhairav",
            "kundalini",
            "kashmir shaivism",
            "shiva philosophy",
            "yoga philosophy",
          ),
        rssCategories = listOf("spirituality", "religion & spirituality"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "kashmir shaivism tantra consciousness philosophy",
        searchSeedHi = "vigyan bhairav tantra shiva philosophy hindi",
        adjacentGenreIds =
          listOf("depth_psychology_jung", "advaita_vedanta", "trauma_emotional_healing"),
        preferredTimeBuckets = setOf(2, 1),
      ),

      // 2. Philosophy & Big Ideas
      SpokenGenreL2(
        id = "stoicism_resilience",
        parentL1Id = "philosophy_ideas",
        title = "Stoicism & Resilience",
        shortLabel = "Stoicism",
        oshoKeywords = listOf("paradox", "rebel", "freedom", "discipline", "courage", "strength"),
        youtubeKeywords =
          listOf(
            "stoicism",
            "marcus aurelius",
            "seneca",
            "epictetus",
            "daily stoic",
            "ryan holiday",
            "meditations",
          ),
        rssCategories = listOf("philosophy", "self-improvement"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "stoicism marcus aurelius philosophy deep dive",
        searchSeedHi = "stoicism marcus aurelius philosophy hindi",
        adjacentGenreIds = listOf("existentialism_meaning", "deep_work_habits", "advaita_vedanta"),
        preferredTimeBuckets = setOf(0, 1),
      ),
      SpokenGenreL2(
        id = "existentialism_meaning",
        parentL1Id = "philosophy_ideas",
        title = "Existentialism & Meaning",
        shortLabel = "Existential",
        oshoKeywords =
          listOf(
            "zarathustra",
            "nietzsche",
            "art of dying",
            "death",
            "solitude",
            "rebellion",
            "aloneness",
          ),
        youtubeKeywords =
          listOf(
            "existentialism",
            "nietzsche",
            "viktor frankl",
            "camus",
            "sartre",
            "philosophize this",
            "meaning of life",
            "absurdism",
          ),
        rssCategories = listOf("philosophy", "society & culture"),
        youtubeCategories = listOf("Education", "Entertainment"),
        searchSeedEn = "philosophize this existentialism nietzsche camus",
        searchSeedHi = "existentialism nietzsche frankl philosophy hindi",
        adjacentGenreIds =
          listOf("depth_psychology_jung", "stoicism_resilience", "world_literature_classics"),
        preferredTimeBuckets = setOf(2, 1),
      ),
      SpokenGenreL2(
        id = "ethics_moral_inquiry",
        parentL1Id = "philosophy_ideas",
        title = "Critical Inquiry & Ethics",
        shortLabel = "Inquiry",
        oshoKeywords =
          listOf("krishnamurti", "truth", "question", "revolution", "intelligence", "doubt"),
        youtubeKeywords =
          listOf(
            "krishnamurti",
            "j krishnamurti",
            "moral philosophy",
            "rationality",
            "epistemology",
            "sean carroll philosophy",
          ),
        rssCategories = listOf("philosophy", "education"),
        youtubeCategories = listOf("Education", "Science & Technology"),
        searchSeedEn = "j krishnamurti dialogue philosophy ethics",
        searchSeedHi = "krishnamurti philosophy critical thinking hindi",
        adjacentGenreIds = listOf("advaita_vedanta", "explainers_systems", "culture_sociology_law"),
        preferredTimeBuckets = setOf(1, 0),
      ),
      SpokenGenreL2(
        id = "comparative_religion",
        parentL1Id = "philosophy_ideas",
        title = "Comparative Traditions",
        shortLabel = "Traditions",
        oshoKeywords =
          listOf("mahavira", "jesus", "mustard seed", "jain", "christian", "hasidic", "prophet"),
        youtubeKeywords =
          listOf(
            "comparative religion",
            "joseph campbell",
            "world religions",
            "theology podcast",
            "jainism",
            "myth",
          ),
        rssCategories = listOf("religion & spirituality", "history"),
        youtubeCategories = listOf("Education"),
        searchSeedEn = "comparative religion joseph campbell mythology podcast",
        searchSeedHi = "mahavira jainism indian philosophy lecture",
        adjacentGenreIds =
          listOf("mythology_epics", "sufi_bhakti_mystics", "ancient_civilizations"),
        preferredTimeBuckets = setOf(1, 2),
      ),

      // 3. Mind & Neuroscience
      SpokenGenreL2(
        id = "depth_psychology_jung",
        parentL1Id = "psychology_mind",
        title = "Depth Psychology & Jung",
        shortLabel = "Carl Jung",
        oshoKeywords =
          listOf(
            "psychology",
            "esoteric",
            "ego",
            "unconscious",
            "dream",
            "repression",
            "condition",
          ),
        youtubeKeywords =
          listOf(
            "carl jung",
            "depth psychology",
            "shadow work",
            "archetypes",
            "jordan peterson psychology",
            "psychoanalysis",
            "freud",
            "ego",
          ),
        rssCategories = listOf("mental health", "social sciences", "philosophy"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "carl jung depth psychology shadow archetypes lecture",
        searchSeedHi = "carl jung psychology human mind hindi podcast",
        adjacentGenreIds =
          listOf("existentialism_meaning", "trauma_emotional_healing", "tantra_inner_alchemy"),
        preferredTimeBuckets = setOf(1, 2),
      ),
      SpokenGenreL2(
        id = "neuroscience_cognition",
        parentL1Id = "psychology_mind",
        title = "Neuroscience & Brain",
        shortLabel = "Neuroscience",
        oshoKeywords = listOf("brain", "mind", "sleep", "concentration", "attention"),
        youtubeKeywords =
          listOf(
            "neuroscience",
            "huberman",
            "huberman lab",
            "dopamine",
            "circadian",
            "cognition",
            "neurobiology",
            "lisa feldman",
          ),
        rssCategories = listOf("science", "health & fitness", "mental health"),
        youtubeCategories = listOf("Education", "Science & Technology"),
        searchSeedEn = "huberman lab neuroscience brain cognition podcast",
        searchSeedHi = "neuroscience brain dopamine focus hindi podcast",
        adjacentGenreIds =
          listOf("deep_work_habits", "evolution_biology_longevity", "consciousness_perception"),
        preferredTimeBuckets = setOf(0, 1),
      ),
      SpokenGenreL2(
        id = "trauma_emotional_healing",
        parentL1Id = "psychology_mind",
        title = "Emotions, Trauma & Love",
        shortLabel = "Healing & Love",
        oshoKeywords =
          listOf("love", "relationship", "fear", "anger", "jealousy", "compassion", "intimacy"),
        youtubeKeywords =
          listOf(
            "gabor mate",
            "trauma",
            "attachment theory",
            "healthygamergg",
            "dr k",
            "emotional regulation",
            "relationships podcast",
          ),
        rssCategories = listOf("mental health", "relationships", "self-improvement"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "gabor mate trauma emotional healing podcast",
        searchSeedHi = "relationships emotional healing psychology hindi podcast",
        adjacentGenreIds =
          listOf("depth_psychology_jung", "meditation_mindfulness", "breathwork_body_awareness"),
        preferredTimeBuckets = setOf(2, 1),
      ),
      SpokenGenreL2(
        id = "consciousness_perception",
        parentL1Id = "psychology_mind",
        title = "Consciousness & Reality",
        shortLabel = "Consciousness",
        oshoKeywords = listOf("consciousness", "witness", "nirvana", "samadhi", "awakening"),
        youtubeKeywords =
          listOf(
            "consciousness",
            "anil seth",
            "donald hoffman",
            "david chalmers",
            "panpsychism",
            "hard problem of consciousness",
          ),
        rssCategories = listOf("science", "philosophy"),
        youtubeCategories = listOf("Science & Technology", "Education"),
        searchSeedEn = "consciousness anil seth donald hoffman podcast",
        searchSeedHi = "consciousness mind philosophy science hindi",
        adjacentGenreIds = listOf("physics_cosmology", "meditation_mindfulness", "advaita_vedanta"),
        preferredTimeBuckets = setOf(1, 2),
      ),

      // 4. Science, AI & Cosmos
      SpokenGenreL2(
        id = "physics_cosmology",
        parentL1Id = "science_cosmos",
        title = "Physics & Cosmos",
        shortLabel = "Cosmos",
        oshoKeywords = listOf("existence", "universe", "infinity", "cosmos", "stars", "mystery"),
        youtubeKeywords =
          listOf(
            "quantum",
            "physics",
            "cosmology",
            "sean carroll",
            "brian cox",
            "astrophysics",
            "roger penrose",
            "relativity",
            "universe",
          ),
        rssCategories = listOf("physics", "astronomy", "natural sciences", "science"),
        youtubeCategories = listOf("Science & Technology", "Education"),
        searchSeedEn = "sean carroll physics cosmology podcast longform",
        searchSeedHi = "quantum physics cosmos universe hindi podcast",
        adjacentGenreIds =
          listOf("consciousness_perception", "explainers_systems", "ai_compute_frontier"),
        preferredTimeBuckets = setOf(1, 2),
      ),
      SpokenGenreL2(
        id = "ai_compute_frontier",
        parentL1Id = "science_cosmos",
        title = "AI & Tech Frontier",
        shortLabel = "AI & Frontier",
        oshoKeywords = listOf("machine", "technology", "future"),
        youtubeKeywords =
          listOf(
            "artificial intelligence",
            "ai",
            "agi",
            "dwarkesh",
            "lex fridman",
            "machine learning",
            "andrej karpathy",
            "demis hassabis",
          ),
        rssCategories = listOf("technology", "science"),
        youtubeCategories = listOf("Science & Technology", "Education"),
        searchSeedEn = "dwarkesh patel lex fridman artificial intelligence podcast",
        searchSeedHi = "artificial intelligence future technology hindi podcast",
        adjacentGenreIds =
          listOf("founders_entrepreneurship", "neuroscience_cognition", "physics_cosmology"),
        preferredTimeBuckets = setOf(0, 1),
      ),
      SpokenGenreL2(
        id = "evolution_biology_longevity",
        parentL1Id = "science_cosmos",
        title = "Biology & Longevity",
        shortLabel = "Biology",
        oshoKeywords = listOf("body", "nature", "evolution", "life energy"),
        youtubeKeywords =
          listOf(
            "evolutionary biology",
            "peter attia",
            "longevity",
            "genetics",
            "robert sapolsky",
            "nick lane",
            "microbiology",
          ),
        rssCategories = listOf("science", "life sciences", "health & fitness"),
        youtubeCategories = listOf("Science & Technology", "Education"),
        searchSeedEn = "robert sapolsky peter attia biology longevity podcast",
        searchSeedHi = "biology evolution health longevity hindi podcast",
        adjacentGenreIds =
          listOf("neuroscience_cognition", "breathwork_body_awareness", "explainers_systems"),
        preferredTimeBuckets = setOf(0, 1),
      ),
      SpokenGenreL2(
        id = "explainers_systems",
        parentL1Id = "science_cosmos",
        title = "Systems & Big Explainers",
        shortLabel = "Systems",
        oshoKeywords = listOf("ecology", "science", "pattern"),
        youtubeKeywords =
          listOf(
            "kurzgesagt",
            "veritasium",
            "systems thinking",
            "complexity",
            "complexity science",
            "santa fe institute",
          ),
        rssCategories = listOf("science", "education"),
        youtubeCategories = listOf("Science & Technology", "Education"),
        searchSeedEn = "veritasium systems complexity science documentary podcast",
        searchSeedHi = "science systems explainer documentary hindi",
        adjacentGenreIds =
          listOf("physics_cosmology", "ai_compute_frontier", "geopolitics_macro_strategy"),
        preferredTimeBuckets = setOf(1, 0),
      ),

      // 5. History & Geopolitics
      SpokenGenreL2(
        id = "ancient_civilizations",
        parentL1Id = "history_society",
        title = "Ancient Civilizations",
        shortLabel = "Ancient History",
        oshoKeywords = listOf("mohenjo", "vedic", "greece", "egypt", "ancient", "history"),
        youtubeKeywords =
          listOf(
            "fall of civilizations",
            "ancient history",
            "archaeology",
            "dan carlin",
            "hardcore history",
            "bronze age",
            "mesopotamia",
          ),
        rssCategories = listOf("history"),
        youtubeCategories = listOf("Education", "Film & Animation"),
        searchSeedEn = "fall of civilizations ancient history podcast documentary",
        searchSeedHi = "ancient civilizations history documentary hindi",
        adjacentGenreIds =
          listOf("indian_history_bharat", "comparative_religion", "world_literature_classics"),
        preferredTimeBuckets = setOf(1, 2),
      ),
      SpokenGenreL2(
        id = "indian_history_bharat",
        parentL1Id = "history_society",
        title = "Indian History & Culture",
        shortLabel = "India & Roots",
        oshoKeywords =
          listOf("bharat", "india", "mahatma", "gandhi", "golden", "indian", "cultural"),
        youtubeKeywords =
          listOf(
            "indian history",
            "bharat",
            "sanjeev sanyal",
            "william dalrymple",
            "seen and unseen",
            "mughal",
            "maurya",
            "indus valley",
          ),
        rssCategories = listOf("history", "society & culture"),
        youtubeCategories = listOf("Education", "News & Politics"),
        searchSeedEn = "indian history empire podcast sanjeev sanyal",
        searchSeedHi = "indian history bharat podcast hindi storytelling",
        adjacentGenreIds =
          listOf("geopolitics_macro_strategy", "mythology_epics", "ancient_civilizations"),
        preferredTimeBuckets = setOf(1, 0),
      ),
      SpokenGenreL2(
        id = "geopolitics_macro_strategy",
        parentL1Id = "history_society",
        title = "Geopolitics & Strategy",
        shortLabel = "Geopolitics",
        oshoKeywords = listOf("society", "politics", "power", "nation", "war", "peace"),
        youtubeKeywords =
          listOf(
            "geopolitics",
            "think school",
            "abhi and niyu",
            "international relations",
            "foreign policy",
            "macroeconomics",
            "strategy",
          ),
        rssCategories = listOf("news", "government", "business"),
        youtubeCategories = listOf("News & Politics", "Education"),
        searchSeedEn = "geopolitics macroeconomics strategy podcast",
        searchSeedHi = "geopolitics india world affairs hindi podcast",
        adjacentGenreIds =
          listOf("indian_history_bharat", "behavioral_finance_wealth", "explainers_systems"),
        preferredTimeBuckets = setOf(0, 1),
        negativeKeywords =
          listOf(
            "how to study",
            "study for exam",
            "failure to topper",
            "topper",
            "study timetable",
            "board exam",
            "mock test",
            "ncert chapter",
            "crack jee",
            "crack neet",
            "crack ssc",
            "fearless audiobook",
            "strategic networking",
          ),
      ),
      SpokenGenreL2(
        id = "culture_sociology_law",
        parentL1Id = "history_society",
        title = "Society, Culture & Education",
        shortLabel = "Culture",
        oshoKeywords = listOf("education", "family", "marriage", "youth", "modern", "crowd"),
        youtubeKeywords =
          listOf(
            "sociology",
            "cultural commentary",
            "seen and unseen",
            "amit varma",
            "modern society",
            "anthropology",
          ),
        rssCategories = listOf("society & culture", "education"),
        youtubeCategories = listOf("People & Blogs", "Education"),
        searchSeedEn = "society culture anthropology conversation podcast",
        searchSeedHi = "amit varma society culture hindi podcast",
        adjacentGenreIds =
          listOf("ethics_moral_inquiry", "narrative_essays_radio", "cultural_criticism_film"),
        preferredTimeBuckets = setOf(1, 2),
      ),

      // 6. Founders, Craft & Wealth
      SpokenGenreL2(
        id = "founders_entrepreneurship",
        parentL1Id = "founders_wealth",
        title = "Founders & Startups",
        shortLabel = "Founders",
        oshoKeywords = listOf("creativity", "genius", "vision", "risk"),
        youtubeKeywords =
          listOf(
            "founders podcast",
            "acquired",
            "how i built this",
            "nikhil kamath",
            "raj shamani",
            "startup",
            "entrepreneurship",
            "david senra",
          ),
        rssCategories = listOf("business", "entrepreneurship"),
        youtubeCategories = listOf("Education", "People & Blogs", "News & Politics"),
        searchSeedEn = "founders podcast acquired entrepreneurship longform",
        searchSeedHi = "indian founders business podcast raj shamani hindi",
        adjacentGenreIds =
          listOf("behavioral_finance_wealth", "biographies_greats", "ai_compute_frontier"),
        preferredTimeBuckets = setOf(0, 1),
      ),
      SpokenGenreL2(
        id = "behavioral_finance_wealth",
        parentL1Id = "founders_wealth",
        title = "Wealth & Decision Making",
        shortLabel = "Finance & Decisions",
        oshoKeywords = listOf("greed", "wealth", "inner riches", "poverty", "money"),
        youtubeKeywords =
          listOf(
            "naval ravikant",
            "psychology of money",
            "morgan housel",
            "behavioral economics",
            "investing",
            "charlie munger",
            "warren buffett",
          ),
        rssCategories = listOf("investing", "business"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "naval ravikant psychology of money investing wisdom",
        searchSeedHi = "psychology of money financial wisdom hindi podcast",
        adjacentGenreIds =
          listOf("founders_entrepreneurship", "stoicism_resilience", "geopolitics_macro_strategy"),
        preferredTimeBuckets = setOf(0, 1),
      ),
      SpokenGenreL2(
        id = "deep_work_habits",
        parentL1Id = "founders_wealth",
        title = "Deep Work & Habits",
        shortLabel = "Deep Focus",
        oshoKeywords = listOf("work", "effort", "intelligence", "living", "energy", "vivek"),
        youtubeKeywords =
          listOf(
            "cal newport",
            "deep work",
            "atomic habits",
            "james clear",
            "productivity",
            "time management",
            "focus habits",
            "vivekananda",
          ),
        rssCategories = listOf("self-improvement", "careers", "education"),
        youtubeCategories = listOf("Education", "Howto & Style"),
        searchSeedEn = "cal newport deep work habits focus podcast",
        searchSeedHi = "self mastery vivekananda habits focus hindi",
        adjacentGenreIds =
          listOf("neuroscience_cognition", "stoicism_resilience", "founders_entrepreneurship"),
        preferredTimeBuckets = setOf(0, 1),
        negativeKeywords =
          listOf(
            "how to study",
            "study for exam",
            "topper",
            "fearless audiobook",
            "strategic networking",
            "powerful people",
            "sigma",
            "alpha male",
            "my body my rules",
          ),
      ),
      SpokenGenreL2(
        id = "biographies_greats",
        parentL1Id = "founders_wealth",
        title = "Biographies & Legends",
        shortLabel = "Biographies",
        oshoKeywords =
          listOf(
            "autobiography",
            "glimpses",
            "childhood",
            "books i have loved",
            "ramakrishna",
            "gurdjieff",
          ),
        youtubeKeywords =
          listOf(
            "biography",
            "steve jobs",
            "richard feynman",
            "nikola tesla",
            "einstein",
            "historical biography",
            "leonardo da vinci",
          ),
        rssCategories = listOf("history", "society & culture", "business"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "great thinkers scientists biography audio documentary",
        searchSeedHi = "great thinkers autobiography hindi audiobook",
        adjacentGenreIds =
          listOf("founders_entrepreneurship", "world_literature_classics", "physics_cosmology"),
        preferredTimeBuckets = setOf(1, 2),
      ),

      // 7. Literature, Epics & Storytelling
      SpokenGenreL2(
        id = "world_literature_classics",
        parentL1Id = "literature_epics",
        title = "World Literature Classics",
        shortLabel = "World Classics",
        oshoKeywords =
          listOf("kahlil gibran", "prophet", "dostoevsky", "poets", "kafka", "tolstoy"),
        youtubeKeywords =
          listOf(
            "dostoevsky",
            "hermann hesse",
            "siddhartha",
            "franz kafka",
            "tolstoy",
            "kahlil gibran",
            "classic audiobook",
            "world literature",
          ),
        rssCategories = listOf("books", "fiction"),
        youtubeCategories = listOf("Education", "Entertainment", "Film & Animation"),
        searchSeedEn = "classic literature dostoevsky hesse audiobook discussion",
        searchSeedHi = "world literature classics audiobook hindi",
        adjacentGenreIds =
          listOf("existentialism_meaning", "sufi_bhakti_mystics", "indian_lit_poetry"),
        preferredTimeBuckets = setOf(2, 1),
      ),
      SpokenGenreL2(
        id = "indian_lit_poetry",
        parentL1Id = "literature_epics",
        title = "Indian Literature & Poetry",
        shortLabel = "Hindi Sahitya",
        oshoKeywords =
          listOf("geet", "kavita", "madhushala", "rabindranath", "tagore", "premchand"),
        youtubeKeywords =
          listOf(
            "premchand",
            "munshi premchand",
            "rashmirathi",
            "ramdhari singh dinkar",
            "harivansh rai bachchan",
            "hindi sahitya",
            "kahani",
          ),
        rssCategories = listOf("books", "fiction", "arts"),
        youtubeCategories = listOf("Education", "Entertainment"),
        searchSeedEn = "indian literature tagore poetry audio essay",
        searchSeedHi = "munshi premchand dinkar hindi sahitya audiobook",
        adjacentGenreIds =
          listOf("sufi_bhakti_mystics", "indian_history_bharat", "world_literature_classics"),
        preferredTimeBuckets = setOf(2, 0),
      ),
      SpokenGenreL2(
        id = "mythology_epics",
        parentL1Id = "literature_epics",
        title = "Mythology & Epics",
        shortLabel = "Mythology",
        oshoKeywords = listOf("ramayana", "mahabharata", "purana", "shiva", "hanuman", "sita"),
        youtubeKeywords =
          listOf(
            "mahabharata",
            "ramayana",
            "devdutt pattanaik",
            "ami ganatra",
            "greek mythology",
            "puranas",
            "epic storytelling",
          ),
        rssCategories = listOf("history", "religion & spirituality", "fiction"),
        youtubeCategories = listOf("Education", "Entertainment"),
        searchSeedEn = "mythology epics mahabharata joseph campbell podcast",
        searchSeedHi = "mahabharata ramayana mythology hindi podcast",
        adjacentGenreIds =
          listOf("indian_history_bharat", "comparative_religion", "advaita_vedanta"),
        preferredTimeBuckets = setOf(1, 2),
      ),
      SpokenGenreL2(
        id = "narrative_essays_radio",
        parentL1Id = "literature_epics",
        title = "Narrative Essays & Longform",
        shortLabel = "Longform Essays",
        oshoKeywords = listOf("discourse", "diary", "reflections"),
        youtubeKeywords =
          listOf(
            "video essay",
            "philosophical essay",
            "in our time",
            "bbc radio",
            "the knowledge project",
            "shane parrish",
            "modern wisdom",
          ),
        rssCategories = listOf("arts", "society & culture", "education"),
        youtubeCategories = listOf("Education", "Entertainment", "People & Blogs"),
        searchSeedEn = "the knowledge project modern wisdom longform essay",
        searchSeedHi = "philosophical narrative essay hindi podcast",
        adjacentGenreIds =
          listOf("culture_sociology_law", "cultural_criticism_film", "ethics_moral_inquiry"),
        preferredTimeBuckets = setOf(1, 2),
      ),

      // 8. Calm, Sleep & Essays
      SpokenGenreL2(
        id = "sleep_night_contemplation",
        parentL1Id = "calm_focus",
        title = "Sleep & Night Reflections",
        shortLabel = "Night & Sleep",
        oshoKeywords =
          listOf("night", "silence", "moon", "evening", "dream", "darkness", "peace", "rest"),
        youtubeKeywords =
          listOf(
            "nsdr",
            "sleep story",
            "bedtime philosophy",
            "night contemplation",
            "sleep meditation",
            "calm voice",
            "nothing much happens",
          ),
        rssCategories = listOf("health & fitness", "mental health"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "nsdr non sleep deep rest calm night philosophy",
        searchSeedHi = "night peace sleep contemplation meditation hindi",
        adjacentGenreIds =
          listOf("meditation_mindfulness", "zen_taoism", "breathwork_body_awareness"),
        preferredTimeBuckets = setOf(2),
      ),
      SpokenGenreL2(
        id = "breathwork_body_awareness",
        parentL1Id = "calm_focus",
        title = "Breathwork & Somatic Calm",
        shortLabel = "Breath & Body",
        oshoKeywords =
          listOf(
            "breath",
            "yoga",
            "relaxation",
            "tantric",
            "body",
            "catharsis",
            "natraj",
            "nadabrahma",
          ),
        youtubeKeywords =
          listOf(
            "breathwork",
            "pranayama",
            "yoga nidra",
            "vagus nerve",
            "physiological sigh",
            "somatic therapy",
          ),
        rssCategories = listOf("health & fitness", "alternative health"),
        youtubeCategories = listOf("Health & Fitness", "Education", "Howto & Style"),
        searchSeedEn = "yoga nidra breathwork physiology calm podcast",
        searchSeedHi = "pranayama yoga nidra breathwork meditation hindi",
        adjacentGenreIds =
          listOf(
            "meditation_mindfulness",
            "sleep_night_contemplation",
            "evolution_biology_longevity",
          ),
        preferredTimeBuckets = setOf(0, 2),
      ),
      SpokenGenreL2(
        id = "short_daily_wisdom",
        parentL1Id = "calm_focus",
        title = "Daily Crisp Contemplations",
        shortLabel = "Daily Wisdom",
        oshoKeywords = listOf("sutras", "gems", "seeds", "morning", "sunrise", "insights"),
        youtubeKeywords =
          listOf(
            "daily wisdom",
            "short essay",
            "stoic reflection",
            "mindset shift",
            "perspectives",
          ),
        rssCategories = listOf("philosophy", "self-improvement"),
        youtubeCategories = listOf("Education", "People & Blogs"),
        searchSeedEn = "short philosophical reflection perspective talk",
        searchSeedHi = "short wisdom insight philosophy hindi",
        adjacentGenreIds =
          listOf("stoicism_resilience", "meditation_mindfulness", "deep_work_habits"),
        preferredTimeBuckets = setOf(0),
      ),
      SpokenGenreL2(
        id = "creative_flow_art",
        parentL1Id = "calm_focus",
        title = "Creativity, Art & Spontaneity",
        shortLabel = "Creativity & Art",
        oshoKeywords =
          listOf("creativity", "dance", "song", "laughter", "celebration", "art", "music", "poet"),
        youtubeKeywords =
          listOf(
            "rick rubin",
            "the creative act",
            "creativity podcast",
            "flow state",
            "design philosophy",
            "art history",
          ),
        rssCategories = listOf("arts", "design"),
        youtubeCategories = listOf("Education", "Entertainment", "People & Blogs"),
        searchSeedEn = "rick rubin creativity art flow philosophy podcast",
        searchSeedHi = "creativity art music flow philosophy hindi",
        adjacentGenreIds =
          listOf("zen_taoism", "world_literature_classics", "narrative_essays_radio"),
        preferredTimeBuckets = setOf(1, 2),
      ),
      SpokenGenreL2(
        id = "true_crime_investigative",
        parentL1Id = "history_society",
        title = "Investigative & Deep Dives",
        shortLabel = "Investigative",
        oshoKeywords = emptyList(),
        youtubeKeywords =
          listOf(
            "investigative journalism",
            "documentary podcast",
            "lemonade stand",
            "case study",
            "forensic",
            "darknet diaries",
          ),
        rssCategories = listOf("true crime", "news", "society & culture"),
        youtubeCategories = listOf("News & Politics", "Education"),
        searchSeedEn = "darknet diaries investigative documentary podcast",
        searchSeedHi = "investigative documentary case study hindi podcast",
        adjacentGenreIds =
          listOf(
            "geopolitics_macro_strategy",
            "culture_sociology_law",
            "founders_entrepreneurship",
          ),
        preferredTimeBuckets = setOf(1, 2),
      ),
      SpokenGenreL2(
        id = "cultural_criticism_film",
        parentL1Id = "literature_epics",
        title = "Cinema & Cultural Criticism",
        shortLabel = "Cinema & Essays",
        oshoKeywords = listOf("drama", "storytelling"),
        youtubeKeywords =
          listOf(
            "cinema philosophy",
            "film analysis",
            "storytelling breakdown",
            "nerdwriter",
            "every frame",
            "screenwriting",
          ),
        rssCategories = listOf("tv & film", "arts"),
        youtubeCategories = listOf("Film & Animation", "Entertainment", "Education"),
        searchSeedEn = "cinema philosophy film analysis video essay",
        searchSeedHi = "cinema storytelling philosophy hindi essay",
        adjacentGenreIds =
          listOf("narrative_essays_radio", "creative_flow_art", "depth_psychology_jung"),
        preferredTimeBuckets = setOf(2, 1),
      ),
    )

  val L1_BY_ID: Map<String, SpokenGenreL1> = ALL_L1_GENRES.associateBy { it.id }
  val L2_BY_ID: Map<String, SpokenGenreL2> = ALL_L2_GENRES.associateBy { it.id }
  val L2_BY_L1: Map<String, List<SpokenGenreL2>> = ALL_L2_GENRES.groupBy { it.parentL1Id }

  val LEGACY_THEME_TO_L2: Map<String, String> =
    mapOf(
      "meditation_zen" to "zen_taoism",
      "vedanta_gita" to "advaita_vedanta",
      "buddha_dharma" to "buddha_dharma",
      "mystics_devotion" to "sufi_bhakti_mystics",
      "krishna_tantra" to "tantra_inner_alchemy",
      "psychology_mind" to "depth_psychology_jung",
      "stoic_philosophy" to "stoicism_resilience",
      "india_society_geopolitics" to "geopolitics_macro_strategy",
      "founders_biographies" to "founders_entrepreneurship",
      "self_mastery_habits" to "deep_work_habits",
      "science_cosmos" to "physics_cosmology",
      "finance_decision" to "behavioral_finance_wealth",
      "classic_literature" to "world_literature_classics",
      "short_reflections" to "short_daily_wisdom",
      "modern_wisdom_longform" to "narrative_essays_radio",
      "ancient_history_civilization" to "ancient_civilizations",
      "neuroscience_focus" to "neuroscience_cognition",
    )

  fun normalizeGenreId(id: String): String = LEGACY_THEME_TO_L2[id] ?: id

  fun titleForGenreId(id: String): String {
    val norm = normalizeGenreId(id)
    return L2_BY_ID[norm]?.title
      ?: L1_BY_ID[norm]?.title
      ?: norm.replace('_', ' ').split(' ').joinToString(" ") { w ->
        w.replaceFirstChar { it.uppercase() }
      }
  }

  fun shortLabelForGenreId(id: String): String {
    val norm = normalizeGenreId(id)
    if (norm == "unclassified_low_confidence") return ""
    return L2_BY_ID[norm]?.shortLabel
      ?: L1_BY_ID[norm]?.title
      ?: norm.replace('_', ' ').replaceFirstChar { it.uppercase() }
  }

  private val OFF_TOPIC_YT_CATEGORIES =
    setOf(
      "gaming",
      "comedy",
      "sports",
      "autos & vehicles",
      "pets & animals",
      "music",
      "film & animation",
    )

  fun isOffTopicYouTubeCategory(category: String?, title: String = ""): Boolean {
    val cat = category?.trim()?.lowercase() ?: return false
    if (cat.isBlank()) return false
    if (cat in OFF_TOPIC_YT_CATEGORIES) {
      // Keep exceptions when title explicitly clarifies philosophical/book analysis
      val t = title.lowercase()
      val clearlySpoken =
        t.contains("philosophy") ||
          t.contains("audiobook") ||
          t.contains("podcast") ||
          t.contains("interview") ||
          t.contains("osho") ||
          t.contains("lecture")
      return !clearlySpoken
    }
    return false
  }
}

object OshoGenreClassifier {

  private class CompiledMatcher(
    val genre: SpokenGenreL2,
    val tokenMatchers: List<Pair<String, Regex?>>,
  ) {
    val rssSet: Set<String> = genre.rssCategories.map { it.lowercase() }.toSet()
    val ytCatSet: Set<String> = genre.youtubeCategories.map { it.lowercase() }.toSet()
  }

  private val matchers: List<CompiledMatcher> =
    OshoGenreTaxonomy.ALL_L2_GENRES.map { genre ->
      val allKws = (genre.oshoKeywords + genre.youtubeKeywords).distinct()
      val compiled =
        allKws.map { kw ->
          val clean = kw.trim().lowercase()
          val needsBoundary = clean.length <= 5 && !clean.contains(' ')
          val regex = if (needsBoundary) Regex("\\b${Regex.escape(clean)}\\b") else null
          clean to regex
        }
      CompiledMatcher(genre, compiled)
    }

  private val HASHTAG_REGEX = Regex("#([A-Za-z][A-Za-z0-9_]{2,32})")
  private val GUEST_PATTERNS =
    listOf(
      Regex(
        """(?:^|\n|\|)\s*(?:guest|with|feat\.?|featuring|ft\.?)\s*[:\-–]?\s*([A-Z][a-z]{2,18}(?:\s+[A-Z][a-z]{2,18}){1,2})"""
      ),
      Regex("""\bwith\s+([A-Z][a-z]{2,18}\s+[A-Z][a-z]{2,18})(?:\s*[\|•\-\n]|$)"""),
    )

  private val NOTABLE_THINKERS: List<String> =
    listOf(
      "Osho",
      "Carl Jung",
      "Marcus Aurelius",
      "Nietzsche",
      "Friedrich Nietzsche",
      "Viktor Frankl",
      "Swami Vivekananda",
      "Swami Sarvapriyananda",
      "Acharya Prashant",
      "J. Krishnamurti",
      "Alan Watts",
      "Naval Ravikant",
      "Andrew Huberman",
      "Lex Fridman",
      "Dwarkesh Patel",
      "Dostoevsky",
      "Hermann Hesse",
      "Kahlil Gibran",
      "Rumi",
      "Kabir",
      "Ashtavakra",
      "Gautam Buddha",
      "Lao Tzu",
      "Gabor Mate",
      "Cal Newport",
      "Morgan Housel",
      "Sean Carroll",
      "Dan Carlin",
      "Munshi Premchand",
      "Chanakya",
      "Seneca",
      "Epictetus",
    )

  private val GUEST_NOISE_WORDS =
    setOf(
      "The",
      "This",
      "That",
      "Full",
      "Podcast",
      "Video",
      "Audio",
      "Show",
      "Episode",
      "Part",
      "Hindi",
      "English",
    )

  private val BLOCKED_ENTITY_LABELS =
    setOf(
      "geeta",
      "gita",
      "rashifal",
      "horoscope",
      "astro",
      "astrology",
      "bhakti",
      "comedy",
      "shorts",
      "viral",
      "trending",
      "podcast",
      "video",
      "audio",
      "hindi",
      "english",
      "story",
      "kahani",
      "motivation",
      "study",
      "exam",
      "upsc",
    )

  fun extractSpokenEntities(
    title: String,
    description: String = "",
    tags: List<String> = emptyList(),
    chapters: List<String> = emptyList(),
    creatorName: String = "",
  ): List<ExtractedEntity> {
    val out = LinkedHashMap<String, ExtractedEntity>()

    fun addEntity(type: String, rawLabel: String, conf: Float) {
      val clean = rawLabel.trim().replace(Regex("\\s+"), " ")
      if (clean.length < 3 || clean.length > 48) return
      val norm = clean.lowercase()
      if (norm in BLOCKED_ENTITY_LABELS) return
      val displayLabel =
        clean.split(" ").joinToString(" ") { w ->
          if (w.isNotEmpty() && w[0].isLowerCase()) w.replaceFirstChar { ch -> ch.uppercaseChar() }
          else w
        }
      val key = "${type}:$norm"
      val existing = out[key]
      if (existing == null || conf > existing.confidence) {
        out[key] =
          ExtractedEntity(key = key, label = displayLabel, entityType = type, confidence = conf)
      }
    }

    // 1. Hashtags in title or description
    val combinedText = "$title\n$description"
    HASHTAG_REGEX.findAll(combinedText).forEach { m ->
      val tag = m.groupValues[1]
      if (
        !tag.equals("shorts", true) && !tag.equals("viral", true) && !tag.equals("trending", true)
      ) {
        addEntity("hashtag", tag, 0.85f)
      }
    }

    // 2. Explicit YouTube tags (high confidence semantic descriptors)
    tags.take(12).forEach { t -> if (t.trim().length in 3..36) addEntity("topic", t.trim(), 0.90f) }

    // 3. Featured guests parsed from titles/descriptions/chapters
    val guestCorpus =
      listOf(title, description.take(900), chapters.take(10).joinToString(" | ")).joinToString("\n")
    for (pat in GUEST_PATTERNS) {
      pat.findAll(guestCorpus).forEach { m ->
        val candidate = m.groupValues[1].trim()
        val words = candidate.split(" ")
        if (
          words.size in 2..3 &&
            words.none { it in GUEST_NOISE_WORDS } &&
            !candidate.equals(creatorName.trim(), ignoreCase = true)
        ) {
          addEntity("guest", candidate, 0.95f)
        }
      }
    }

    // 4. Canonical thinkers / authors / hosts across Osho & YouTube
    val fullCorpusLower =
      "$title ${description.take(1500)} ${tags.joinToString(" ")} $creatorName".lowercase()
    for (thinker in NOTABLE_THINKERS) {
      if (fullCorpusLower.contains(thinker.lowercase())) {
        addEntity("thinker", thinker, 1.0f)
      }
    }

    return out.values.sortedByDescending { it.confidence }.take(16)
  }

  fun inferSpokenFormat(
    title: String,
    description: String = "",
    creatorName: String = "",
    episodeCount: Int = 0,
    durationMs: Long = 0L,
    isOshoSeries: Boolean = false,
  ): SpokenFormat {
    val text = "$title ${description.take(500)} $creatorName".lowercase()
    return when {
      text.contains("audiobook") ||
        text.contains("full book") ||
        text.contains("narrated by") ||
        (durationMs >= 7_200_000L && !text.contains("podcast") && !text.contains("interview")) ->
        SpokenFormat.AUDIOBOOK_FULL
      text.contains("yoga nidra") ||
        text.contains("nsdr") ||
        text.contains("guided meditation") ||
        text.contains("breathwork") ||
        text.contains("sleep story") -> SpokenFormat.GUIDED_PRACTICE
      isOshoSeries &&
        (text.contains("question:") || text.contains("darshan") || text.contains("q&a")) ->
        SpokenFormat.QNA_DIALOGUE
      text.contains("interview") ||
        text.contains("conversation") ||
        text.contains("ft.") ||
        text.contains("featuring") ||
        text.contains("panel") ||
        text.contains("rogan") ||
        text.contains("lex fridman") ||
        text.contains("dwarkesh") ||
        text.contains("shamani") ||
        text.contains("kamath") -> SpokenFormat.LONGFORM_CONVERSATION
      isOshoSeries ||
        text.contains("alan watts") ||
        text.contains("krishnamurti") ||
        text.contains("acharya prashant") ||
        text.contains("sarvapriyananda") ||
        episodeCount >= 10 -> SpokenFormat.SOLO_DISCOURSE
      text.contains("with ") -> SpokenFormat.LONGFORM_CONVERSATION
      text.contains("documentary") ||
        text.contains("video essay") ||
        text.contains("fall of civilizations") ||
        text.contains("veritasium") ||
        text.contains("kurzgesagt") -> SpokenFormat.NARRATED_ESSAY
      else -> SpokenFormat.PODCAST_EPISODE
    }
  }

  fun classify(
    title: String,
    tags: List<String> = emptyList(),
    youtubeCategory: String = "",
    rssCategories: List<String> = emptyList(),
    description: String = "",
    chapters: List<String> = emptyList(),
    transcriptSample: String = "",
    creatorName: String = "",
    creatorBio: String = "",
    seriesTitle: String = "",
    episodeCount: Int = 0,
    durationMs: Long = 0L,
    isOshoSource: Boolean = false,
    creatorPriorityGenreId: String = "",
  ): GenreClassificationResult {
    val scores = LinkedHashMap<String, Float>(OshoGenreTaxonomy.ALL_L2_GENRES.size)
    val hitCounts = LinkedHashMap<String, Int>(OshoGenreTaxonomy.ALL_L2_GENRES.size)

    // Strict purity veto first: study-hacks / hustle slop / roast / gaming must NEVER receive valid
    // genres
    if (!isOshoSource) {
      val purity =
        SpokenContentPurityGate.evaluateTrack(
          title = "$title $seriesTitle".trim(),
          uploader = creatorName,
          description = description,
          tags = tags,
          youtubeCategory = youtubeCategory,
          durationMs = durationMs,
        )
      val isStructuralSlopReject =
        !purity.isClean &&
          !purity.isHindiDiscourseClutter &&
          !purity.reason.startsWith("Below spoken craft threshold")
      if (isStructuralSlopReject) {
        val format =
          inferSpokenFormat(
            title = "$title $seriesTitle",
            description = description,
            creatorName = creatorName,
            episodeCount = episodeCount,
            durationMs = durationMs,
            isOshoSeries = false,
          )
        return GenreClassificationResult(
          primaryL1Id = "unclassified",
          primaryL2Id = "unclassified_low_confidence",
          primaryL2Title = "Unclassified",
          subGenreScores = emptyMap(),
          orderedSubGenres = emptyList(),
          spokenFormat = format,
          extractedEntities = emptyList(),
          genreConfidence = 0f,
        )
      }
    }

    val fieldSources =
      listOf(
        tags.joinToString(" ").lowercase() to 2.2f,
        rssCategories.joinToString(" ").lowercase() to 2.0f,
        chapters.joinToString(" ").lowercase() to 1.6f,
        "${description.take(1600)} ${transcriptSample.take(1200)}".lowercase() to 1.3f,
        "$title $seriesTitle".lowercase() to 1.25f,
        "$creatorName ${creatorBio.take(400)}".lowercase() to 1.0f,
      )
    val negativeCorpus =
      "$title $seriesTitle ${description.take(600)} ${tags.joinToString(" ")}".lowercase()

    val normYtCat = youtubeCategory.trim().lowercase()
    val normRssSet = rssCategories.map { it.trim().lowercase() }.toSet()

    for (matcher in matchers) {
      if (!isOshoSource && matcher.genre.negativeKeywords.any { negativeCorpus.contains(it) }) {
        continue
      }
      var total = 0f
      var totalHits = 0
      for ((text, weight) in fieldSources) {
        if (text.isBlank()) continue
        var hits = 0
        for ((kw, boundaryRegex) in matcher.tokenMatchers) {
          val matched =
            if (boundaryRegex != null) {
              boundaryRegex.containsMatchIn(text)
            } else {
              text.contains(kw)
            }
          if (matched) hits++
        }
        if (hits > 0) {
          totalHits += hits
          val cappedHits = hits.coerceAtMost(4)
          total += weight * (0.65f + 0.35f * cappedHits)
        }
      }
      if (normYtCat.isNotBlank() && normYtCat in matcher.ytCatSet) {
        total += 0.25f
      }
      if (normRssSet.isNotEmpty() && normRssSet.any { it in matcher.rssSet }) {
        total += 1.4f
      }
      if (total > 0.1f) {
        scores[matcher.genre.id] = total
        hitCounts[matcher.genre.id] = totalHits
      }
    }

    val entities =
      extractSpokenEntities(
        title = "$title $seriesTitle",
        description = description,
        tags = tags,
        chapters = chapters,
        creatorName = creatorName,
      )

    if (scores.isEmpty()) {
      if (isOshoSource) {
        val fallback =
          if (durationMs in 1L..1_100_000L) "short_daily_wisdom" else "meditation_mindfulness"
        scores[fallback] = 0.5f
        hitCounts[fallback] = 1
      } else if (
        creatorPriorityGenreId.isNotBlank() &&
          OshoGenreTaxonomy.L2_BY_ID.containsKey(creatorPriorityGenreId)
      ) {
        scores[creatorPriorityGenreId] = 1.45f
        hitCounts[creatorPriorityGenreId] = 2
      } else {
        val format =
          inferSpokenFormat(
            title = "$title $seriesTitle",
            description = description,
            creatorName = creatorName,
            episodeCount = episodeCount,
            durationMs = durationMs,
            isOshoSeries = false,
          )
        return GenreClassificationResult(
          primaryL1Id = "unclassified",
          primaryL2Id = "unclassified_low_confidence",
          primaryL2Title = "Unclassified",
          subGenreScores = emptyMap(),
          orderedSubGenres = emptyList(),
          spokenFormat = format,
          extractedEntities = entities,
          genreConfidence = 0f,
        )
      }
    }

    val bestEntry = scores.maxByOrNull { it.value }!!
    val bestHits = hitCounts[bestEntry.key] ?: 0
    // Single accidental weak word hit (without entity/RSS support) on YouTube -> reject ambiguity
    if (!isOshoSource && bestEntry.value < 1.35f && bestHits < 2 && entities.isEmpty()) {
      val format =
        inferSpokenFormat(
          title = "$title $seriesTitle",
          description = description,
          creatorName = creatorName,
          episodeCount = episodeCount,
          durationMs = durationMs,
          isOshoSeries = false,
        )
      return GenreClassificationResult(
        primaryL1Id = "unclassified",
        primaryL2Id = "unclassified_low_confidence",
        primaryL2Title = "Unclassified",
        subGenreScores = emptyMap(),
        orderedSubGenres = emptyList(),
        spokenFormat = format,
        extractedEntities = entities,
        genreConfidence = 0f,
      )
    }

    val maxRaw = scores.values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
    val normalized =
      scores.entries
        .sortedByDescending { it.value }
        .take(5)
        .associate { it.key to (it.value / maxRaw).coerceIn(0f, 1f) }

    val primaryL2Id = normalized.keys.first()
    val primaryL2 = OshoGenreTaxonomy.L2_BY_ID[primaryL2Id]
    val confidence = if (isOshoSource) 0.92f else (bestEntry.value / 3.4f).coerceIn(0.38f, 1.0f)
    val format =
      inferSpokenFormat(
        title = "$title $seriesTitle",
        description = description,
        creatorName = creatorName,
        episodeCount = episodeCount,
        durationMs = durationMs,
        isOshoSeries = isOshoSource,
      )

    return GenreClassificationResult(
      primaryL1Id = primaryL2?.parentL1Id ?: "philosophy_ideas",
      primaryL2Id = primaryL2Id,
      primaryL2Title = primaryL2?.title ?: OshoGenreTaxonomy.titleForGenreId(primaryL2Id),
      subGenreScores = normalized,
      orderedSubGenres = normalized.keys.toList(),
      spokenFormat = format,
      extractedEntities = entities,
      genreConfidence = confidence,
    )
  }
}
