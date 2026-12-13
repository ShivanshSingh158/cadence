package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class ChannelRole {
    PODCASTER,
    AUDIOBOOK,
    DISCOURSE
}

enum class PurityVerdict {
    CLEAN_BOOK,
    CLEAN_PODCAST,
    CLEAN_PHILOSOPHY_DISCOURSE,
    ISOLATE_HINDI_DISCOURSE,
    REJECT_STUDY_HACK,
    REJECT_MOTIVATION_HUSTLE,
    REJECT_GAMING_ROAST_VLOG,
    REJECT_MUSIC_OR_SHORTS,
    REJECT_CATEGORY,
    REJECT_CLICKBAIT_FORMAT
}

data class PurityEvaluation(
    val verdict: PurityVerdict,
    val bookAuthenticityScore: Float = 0f,
    val spokenQualityScore: Float = 0f,
    val isHeroEligible: Boolean = false,
    val isClean: Boolean = verdict == PurityVerdict.CLEAN_BOOK ||
        verdict == PurityVerdict.CLEAN_PODCAST ||
        verdict == PurityVerdict.CLEAN_PHILOSOPHY_DISCOURSE,
    val isHindiDiscourseClutter: Boolean = verdict == PurityVerdict.ISOLATE_HINDI_DISCOURSE,
    val reason: String = ""
)

data class ChannelAuditResult(
    val slopScore: Float,
    val cleanRatio: Float,
    val avgQualityScore: Float,
    val medianDurationMs: Long,
    val sampleCount: Int,
    val trustTier: Int // 0 = Verified Sanctum, 1 = Audited Discovery, 2 = Unvetted / Quarantine
)

/**
 * 7-Layer Algorithmic Content Purity Firewall & Real-Book Safeguard Engine.
 *
 * Design principles:
 * - Zero manual channel blacklists: catches study-hack clickbait, motivational/alpha hustle,
 *   fake "Fearless Audiobook" SEO summaries, gaming/roasts/vlogs, and off-topic categories structurally.
 * - Intellectual & Book Rescue: serious channels whose legacy handle/bio mentions "Syllabus" or "UPSC"
 *   (e.g. `@SyllabuswithRohit` covering The Consolation of Philosophy / The God Delusion) are NEVER
 *   penalized for channel-name keywords — only actual study-hack/clickbait video uploads are rejected.
 * - Hindi Discourse Isolation: separates generic non-Osho Hindi pravachan/baba/motivational discourse
 *   clutter out of `Books`, `English`, and default `All` discovery feeds.
 */
object SpokenContentPurityGate {

    const val MIN_SPOKEN_SEC = 360L          // 6 minutes
    const val MIN_AUDIOBOOK_SEC = 2_700L     // 45 minutes
    const val REAL_BOOK_MIN_SCORE = 0.60f
    const val MIN_TALK_QUALITY_SCORE = 0.48f
    const val HERO_TALK_QUALITY_SCORE = 0.68f
    const val TRUST_TIER_SANCTUM = 0
    const val TRUST_TIER_AUDITED = 1
    const val TRUST_TIER_QUARANTINE = 2

    private val MUSIC_TERMS = listOf(
        "official music video", "official video", "full song", "lyrical video",
        "lyrics video", "video song", "audio song", "remix", "lofi", "lo-fi",
        "mashup", "jukebox", "unplugged song", "cover song", "karaoke",
        "dj mix", "bass boosted", "8d audio", "bhajan song", "aarti song"
    )
    private val EXTRA_NOISE_BOUNDARY_REGEXES = listOf("ost", "tts", "pyq")
        .map { Regex("\\b${Regex.escape(it)}\\b") }

    // Evaluated against VIDEO TITLE + HOOK DESCRIPTION (NOT uploader name/subtitle!)
    private val STUDY_HACK_TITLE_PATTERNS = listOf(
        "how to study", "study for exam", "study for exams", "failure to topper",
        "failure -> topper", "failure to 100", "become a topper", "topper routine",
        "topper strategy", "topper timetable", "toppers study", "exam strategy",
        "exam motivation", "exam tips", "board exam", "class 10", "class 12",
        "12th board", "10th board", "crack jee", "crack neet", "crack upsc",
        "crack ssc", "crack cat", "upsc prelims strategy", "upsc mains strategy",
        "upsc strategy", "jee mains", "jee advanced", "neet 202", "ssc cgl",
        "ncert chapter", "one shot revision", "complete syllabus in",
        "full syllabus in", "mock test", "previous year question", "pyq ",
        "score 99", "score 95%", "99 percentile", "study timetable",
        "4 hrs", "16 hours study", "14 hours study", "night before exam",
        "pass exam without studying", "backbenchers to topper"
    ).map { kw -> Regex("\\b${Regex.escape(kw)}") }

    private val STUDY_HACK_PHRASES = listOf(
        "how to study", "study for exam", "failure to topper", "failure -> topper",
        "score 99", "board exam", "crack jee", "crack neet", "crack upsc",
        "study timetable", "topper strategy", "mock test", "one shot revision",
        "study with me", "syllabus in 1", "exam preparation", "neet aspirant",
        "jee aspirant", "upsc aspirant", "cgpa", "backbencher", "4 hrs",
        "booklist", "book list", "prelims strategy", "mains strategy"
    )

    private val MOTIVATION_HUSTLE_PHRASES = listOf(
        "fearless audiobook", "strategic networking", "powerful people",
        "how to build connections", "my body my rules", "millionaire mindset",
        "billionaire routine", "sigma male", "alpha male", "dark psychology",
        "manipulation technique", "psychological tricks to", "seduction",
        "seduce ", "high value man", "no one cares about you", "wake up at 4am",
        "4am morning routine", "10x your", "change your life in", "stop wasting time",
        "nobody is coming to save", "broken heart motivation", "attitude status",
        "get rich fast", "passive income trick", "dropshipping", "affiliate marketing",
        "make $10", "earn 1 lakh", "motivational status", "powerful motivational speech",
        "greatest motivational", "andrew tate", "david goggins edit",
        "best motivational video", "morning motivation", "hindi motivation speech",
        "zindagi badal dega", "aag laga dega", "jeetna hai", "success mindset tricks",
        "ranveer allahbadia", "beerbiceps", "raj shamani"
    )

    private val FAKE_BOOK_SUMMARY_PHRASES = listOf(
        "book summary", "audiobook summary", "hindi book summary", "in 10 minutes",
        "in 15 minutes", "in 20 minutes", "in 5 minutes", "animated summary",
        "book explained", "novel explained", "chapters explained", "chapter explained",
        "summary & analysis", "story explained in",
        "animated book", "key takeaways from", "top 5 lessons from", "top 10 lessons",
        "book notes", "book review", "rich dad poor dad", "48 laws of power summary",
        "think and grow rich", "law of attraction", "manifest your dream",
        "ai voice", "ai audiobook", "text to speech", "kuku fm", "pocket fm",
        "story time ai", "summary in hindi"
    )

    private val GAMING_ROAST_VLOG_WORDS = listOf(
        "gameplay", "walkthrough", "playthrough", "valorant",
        "bgmi", "pubg", "free fire", "minecraft", "fortnite", "roblox", "esports",
        "reacts to", "roasting", "reply to ", "q&a vlog", "daily vlog", "my vlog",
        "family vlog", "unboxing", "giveaway", "mrbeast",
        "bigg boss", "bollywood gossip", "meme review", "#shorts",
        "elvish", "lakshay chaudhary", "triggered insaan", "fukra insaan",
        "carryminati", "round2hell", "sourav joshi",
        "dhruv rathee", "nitish rajput", "abhi and niyu", "bhakti fest"
    )

    private val GAMING_WORD_REGEXES = listOf(
        "gta", "gaming", "gameplay", "valorant", "bgmi", "pubg", "minecraft",
        "fortnite", "roblox", "prank", "reaction", "roast", "exposed",
        "controversy", "challenge", "vlog", "unboxing", "meme",
        "shorts", "giveaway", "mrbeast"
    ).map { Regex("\\b${Regex.escape(it)}\\b") }

    private val HINDI_DISCOURSE_CLUTTER_TERMS = listOf(
        "pravachan", "satsang", "katha", "bhagwat katha", "ram katha",
        "shiv puran", "hanuman chalisa", "premanand ji", "bageshwar dham",
        "dhirendra shastri", "jaya kishori", "aniruddhacharya", "pradeep mishra",
        "radhe radhe", "baba ji", "santosh santoshi", "gita saar",
        "amrit vani", "satsang bhajan", "adhyatmik pravachan",
        "horoscope", "rashifal", "राशिफल", "astrology", "astro tak", "astro ",
        "kundli", "कुंडली", "ज्योतिष", "वास्तु", "टोटका", "vastu",
        "bhakti times", "bhakti sagar", "bhakti se", "bhakti chamatkar",
        "bhagya", "vandan", "krishnamrit", "कृष्णामृत", "radha krishna",
        "radha-krishna", "bhajan", "geeta suno", "गीता सुनो",
        "राशि के लिए", "शुभ रहेगा आज", "पौराणिक कथा", "शनिदेव", "राहु केतु"
    )

    // Devanagari & Hinglish AI-slop soap-opera / horoscope / superstitious bait patterns
    private val DEVANAGARI_SLOP_CLICKBAIT_TERMS = listOf(
        "के साथ जो हुआ", "जरूर सुने", "जरूर सुनें", "जरूर देखें",
        "हर समस्या का समाधान", "जानकर हैरान", "दिल दहला", "रो पड़ेंगे",
        "किस्मत चमक", "मौन रहकर जवाब", "बचकर रहें", "सच्चाई जानकर",
        "रात को गीता", "सोने से पहले रोज गीता", "हर चिंता दूर",
        "सास", "बहू", "देवरानी", "जेठानी", "सौतन", "देवियाँ", "देवि",
        "पति पत्नी की कहानी", "गरीब बनाम अमीर", "9 दिसंबर", "december 9 horoscope",
        "aaj ka rashifal", "today horoscope", "zodiac prediction",
        "katha kahani", "hindi moral story", "garud puran katha"
    )

    private val WATERMARK_SPAM_PATTERNS = listOf(
        "subscribe:@", "subscribe :@", "subscribe now @", "@govind_mo"
    )

    private val SPOKEN_CRAFT_FORMAT_MARKERS = listOf(
        "podcast", "interview", "conversation", "lecture", "lectures",
        "discourse", "discourses", "audiobook", "unabridged", "essay",
        "documentary", "dialogue", "dialogues", "episode", "ep.", "ep ",
        "pt.", "part ", "chapter", "reading", "hosted by", "ft.", "feat.",
        "with ", "symposium", "seminar", "keynote", "series", "volume",
        "vol.", "analysis", "explained", "biography", "talk show",
        "fireside chat", "colloquium", "monograph", "panel"
    )

    private val THOUGHTFUL_DISCIPLINE_MARKERS = listOf(
        "philosophy", "psychology", "neuroscience", "quantum", "physics",
        "biology", "evolution", "history", "civilization", "literature",
        "economics", "geopolitics", "consciousness", "mindfulness", "meditation",
        "vedanta", "upanishad", "buddhism", "taoism", "tao ", "zen ",
        "stoicism", "stoic", "existentialism", "epistemology", "anthropology",
        "cosmology", "astronomy", "sociology", "biography", "poetry",
        "classic", "classics", "osho", "krishnamurti", "sarvapriyananda",
        "vivekananda", "jung", "freud", "nietzsche", "dostoevsky",
        "tolstoy", "aurelius", "boethius", "dawkins", "feynman", "sagan",
        "huberman", "fridman", "dwarkesh", "philosophize this", "in our time",
        "rest is history", "librivox", "lallantop", "khabargaon", "syllabuswithrohit",
        "kitabwala", "sahitya", "academy of ideas"
    )

    private val ACCEPTED_DEEP_CATEGORIES = setOf(
        "education", "science & technology", "nonprofits & activism", "documentary"
    )

    private val TIMESTAMP_MARKER_REGEX = Regex("""\b\d{1,2}:\d{2}\b""")

    private val INTELLECTUAL_THINKER_OR_CLASSIC_RESCUE = listOf(
        "consolation of philosophy", "god delusion", "boethius", "richard dawkins",
        "dostoevsky", "tolstoy", "karamazov", "crime and punishment", "nietzsche",
        "spinoza", "schopenhauer", "marcus aurelius", "meditations", "seneca",
        "epictetus", "plato", "aristotle", "socrates", "kant ", "hegel",
        "carl jung", "sigmund freud", "viktor frankl", "man's search for meaning",
        "hermann hesse", "siddhartha", "franz kafka", "albert camus", "sartre",
        "bertrand russell", "alan watts", "krishnamurti", "sarvapriyananda",
        "vivekananda", "munshi premchand", "godaan", "tagore", "dinkar",
        "rashmirathi", "feynman", "carl sagan", "cosmos", "darwin", "kahneman",
        "harari", "sapiens", "mcgilchrist", "oliver sacks", "aldous huxley",
        "george orwell", "1984 ", "brave new world", "joseph campbell",
        "upanishad", "ashtavakra", "dhammapada", "bhagavad gita", "tao te ching",
        "lao tzu", "arthashastra", "kautilya", "montaigne", "descartes",
        "fall of civilizations", "philosophy", "existentialism", "epistemology",
        "quantum mechanics", "neuroscience", "geopolitics", "history of india"
    )

    private val CANONICAL_BOOK_AUTHORS_AND_WORKS = listOf(
        "marcus aurelius", "meditations", "seneca", "letters from a stoic",
        "epictetus", "enchiridion", "discourses", "plato", "republic", "apology",
        "aristotle", "nicomachean ethics", "boethius", "consolation of philosophy",
        "dostoevsky", "crime and punishment", "brothers karamazov", "notes from underground",
        "the idiot", "demons", "leo tolstoy", "war and peace", "anna karenina",
        "death of ivan ilyich", "kingdom of god is within you", "franz kafka",
        "metamorphosis", "the trial", "the castle", "albert camus", "the stranger",
        "myth of sisyphus", "the plague", "hermann hesse", "siddhartha", "steppenwolf",
        "demian", "nietzsche", "thus spoke zarathustra", "beyond good and evil",
        "genealogy of morals", "schopenhauer", "world as will", "bertrand russell",
        "problems of philosophy", "conquest of happiness", "carl jung", "red book",
        "man and his symbols", "archetypes", "modern man in search of a soul",
        "viktor frankl", "man's search for meaning", "richard dawkins", "god delusion",
        "selfish gene", "feynman", "carl sagan", "cosmos", "pale blue dot",
        "charles darwin", "origin of species", "george orwell", "1984", "animal farm",
        "aldous huxley", "brave new world", "doors of perception", "perennial philosophy",
        "alan watts", "wisdom of insecurity", "the way of zen", "krishnamurti",
        "freedom from the known", "think on these things", "munshi premchand",
        "godaan", "gaban", "karmabhoomi", "nirmala", "sevasadan", "mansarovar",
        "rabindranath tagore", "gitanjali", "gora", "home and the world",
        "swami vivekananda", "karma yoga", "raja yoga", "jnana yoga", "bhakti yoga",
        "ramdhari singh dinkar", "rashmirathi", "kurukshetra", "urvashi",
        "bhagavad gita", "ashtavakra gita", "upanishad", "dhammapada",
        "tao te ching", "lao tzu", "art of war", "sun tzu", "machiavelli",
        "the prince", "montaigne", "spinoza", "ethics", "joseph campbell",
        "hero with a thousand faces", "kahneman", "thinking, fast and slow",
        "yuval noah harari", "sapiens", "homo deus", "oliver sacks",
        "the man who mistook", "william james", "varieties of religious experience",
        "iain mcgilchrist", "master and his emissary", "the iliad", "iliad",
        "odyssey", "homer", "dante", "divine comedy", "shakespeare",
        "herman melville", "moby dick", "mary shelley", "frankenstein",
        "bram stoker", "dracula", "jane austen", "pride and prejudice",
        "charles dickens", "great expectations", "tale of two cities",
        "victor hugo", "les miserables", "chekhov", "turgenev", "gogol",
        "arthashastra", "kautilya", "chanakya niti", "panchatantra"
    )

    private val UNABRIDGED_BOOK_MARKERS = listOf(
        "unabridged", "complete and unabridged", "complete audiobook",
        "full audiobook", "full book", "read by", "narrated by",
        "translated by", "complete book", "audiobook chapters", "all chapters",
        "chapter 1", "part 1", "librivox", "greatest audiobooks", "penguin classic"
    )

    private val HIGH_CRAFT_BOOK_PUBLISHERS = listOf(
        "librivox", "greatest audiobooks", "penguin", "harperaudio",
        "oxford", "cambridge", "princeton", "yale", "mit", "gutenberg",
        "audible", "bbc", "sahitya", "classic audiobooks", "philosophy audiobooks"
    )

    private val HARD_REJECT_CATEGORIES = setOf(
        "gaming", "comedy", "sports", "autos & vehicles", "pets & animals",
        "music", "film & animation"
    )

    private val SUSPECT_CATEGORIES = setOf(
        "entertainment", "howto & style", "people & blogs"
    )

    private val SHOUT_HYPE_HOOK_REGEX = Regex(
        """\b(failure\s*(to|->|vs)\s*topper|\d+\s*secrets?\s*(to|of)|99%\s*(people|fail)|in\s+just\s+\d+\s*(hrs?|hours?|days?|minutes?)|top\s*\d+\s*hacks?)\b""",
        RegexOption.IGNORE_CASE
    )

    private fun countTitleEmojis(text: String): Int {
        var count = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val type = Character.getType(cp)
            val isEmojiCp = type == Character.OTHER_SYMBOL.toInt() ||
                cp in 0x1F300..0x1FAFF ||
                cp in 0x2600..0x27BF
            if (isEmojiCp) count++
            i += Character.charCount(cp)
        }
        return count
    }

    fun evaluateTrack(
        title: String,
        uploader: String = "",
        description: String = "",
        tags: List<String> = emptyList(),
        youtubeCategory: String = "",
        durationMs: Long = 0L,
        episodeCount: Int = 1,
        chaptersCount: Int = 0,
        isOshoSource: Boolean = false,
        isAudiobookContext: Boolean = false,
        isTrustedTier0: Boolean = false,
        bypassUserChoiceFilter: Boolean = false
    ): PurityEvaluation {
        val cleanTitle = title.trim()
        val cleanUploader = uploader.trim()
        val cleanDesc = description.take(1500).trim()
        val durationSec = if (durationMs > 0L) durationMs / 1000L else 0L
        val normTitle = cleanTitle.lowercase(Locale.ENGLISH)
        val normUploader = cleanUploader.lowercase(Locale.ENGLISH)
        val normTags = tags.joinToString(" ").lowercase(Locale.ENGLISH)
        val titleAndDesc = "$normTitle ${cleanDesc.lowercase(Locale.ENGLISH)} $normTags".trim()
        val fullText = "$normTitle $normUploader ${cleanDesc.lowercase(Locale.ENGLISH)} $normTags".trim()

        // Archive discourse series/episodes bypass YouTube slop gates cleanly
        if (isOshoSource) {
            return PurityEvaluation(
                verdict = PurityVerdict.CLEAN_PHILOSOPHY_DISCOURSE,
                spokenQualityScore = 1.0f,
                isHeroEligible = true,
                reason = "Curated archive discourse"
            )
        }

        // 0. Music & ultra-short Shorts gate
        if (normUploader.endsWith("- topic") || normUploader.contains("vevo") ||
            MUSIC_TERMS.any { normTitle.contains(it) } ||
            EXTRA_NOISE_BOUNDARY_REGEXES[0].containsMatchIn(normTitle)
        ) {
            return PurityEvaluation(PurityVerdict.REJECT_MUSIC_OR_SHORTS, reason = "Music / Vevo / Remix")
        }
        val minDurationSec = when {
            bypassUserChoiceFilter -> 60L
            isAudiobookContext && episodeCount <= 1 -> MIN_AUDIOBOOK_SEC
            else -> MIN_SPOKEN_SEC
        }
        if (durationSec in 1L until minDurationSec) {
            return PurityEvaluation(PurityVerdict.REJECT_MUSIC_OR_SHORTS, reason = "Too short (< ${minDurationSec / 60}m)")
        }
        if (bypassUserChoiceFilter) {
            return PurityEvaluation(
                verdict = PurityVerdict.CLEAN_PODCAST,
                spokenQualityScore = 0.78f,
                isHeroEligible = true,
                reason = "User-chosen / followed speaker"
            )
        }

        val hasIntellectualRescue = (durationSec == 0L || durationSec >= 1_200L) &&
            INTELLECTUAL_THINKER_OR_CLASSIC_RESCUE.any { normTitle.contains(it) || titleAndDesc.contains(it) }

        // 1. Study-hack & exam-cram clickbait (evaluated strictly on VIDEO title/hook — never uploader name!)
        val titleStudyHackHit = STUDY_HACK_PHRASES.any { normTitle.contains(it) } ||
            STUDY_HACK_TITLE_PATTERNS.any { it.containsMatchIn(normTitle) } ||
            EXTRA_NOISE_BOUNDARY_REGEXES[2].containsMatchIn(normTitle) ||
            STUDY_HACK_PHRASES.any { titleAndDesc.contains(it) && !hasIntellectualRescue }
        if (titleStudyHackHit && !hasIntellectualRescue) {
            return PurityEvaluation(PurityVerdict.REJECT_STUDY_HACK, reason = "Exam-coaching / study-hack pattern")
        }

        // 2. Motivational hustle, networking-with-powerful-people, alpha/sigma slop
        if (MOTIVATION_HUSTLE_PHRASES.any { fullText.contains(it) }) {
            return PurityEvaluation(PurityVerdict.REJECT_MOTIVATION_HUSTLE, reason = "Motivational / hustle / alpha slop")
        }

        // 3. Book summaries & fake AI audiobook clones
        if (FAKE_BOOK_SUMMARY_PHRASES.any { fullText.contains(it) } ||
            EXTRA_NOISE_BOUNDARY_REGEXES[1].containsMatchIn(fullText)
        ) {
            return PurityEvaluation(PurityVerdict.REJECT_MOTIVATION_HUSTLE, reason = "Book summary / AI TTS / hustle clone")
        }

        // 4. Gaming, roast drama, reaction & lifestyle vlogs
        if (GAMING_ROAST_VLOG_WORDS.any { normTitle.contains(it) } ||
            GAMING_WORD_REGEXES.any { it.containsMatchIn(fullText) }
        ) {
            return PurityEvaluation(PurityVerdict.REJECT_GAMING_ROAST_VLOG, reason = "Gaming / roast / reaction / vlog")
        }

        // 4b. Script-agnostic Devanagari AI soap-opera, occult & horoscope bait gate + watermark promo gate
        if (DEVANAGARI_SLOP_CLICKBAIT_TERMS.any { fullText.contains(it) } ||
            WATERMARK_SPAM_PATTERNS.any { fullText.contains(it) }
        ) {
            return PurityEvaluation(
                verdict = PurityVerdict.REJECT_CLICKBAIT_FORMAT,
                reason = "Devanagari clickbait / horoscope / watermark promo bait"
            )
        }

        // 5. Shouty clickbait & visual hysteria patterns (counting surrogate-pair emojis accurately!)
        val latinLetters = cleanTitle.filter { it in 'A'..'Z' || it in 'a'..'z' }
        val shoutRatio = if (latinLetters.length >= 14) {
            latinLetters.count { it.isUpperCase() }.toFloat() / latinLetters.length
        } else 0f
        val emojiCount = countTitleEmojis(cleanTitle)
        val isClickbaitSyntax = shoutRatio >= 0.52f ||
            cleanTitle.contains("!!") ||
            cleanTitle.contains("??") ||
            cleanTitle.contains("?!") ||
            cleanTitle.contains("!?") ||
            cleanTitle.contains("->") ||
            (cleanTitle.contains("...") && cleanTitle.contains("!")) ||
            SHOUT_HYPE_HOOK_REGEX.containsMatchIn(cleanTitle) ||
            emojiCount >= 2
        if (isClickbaitSyntax && (!hasIntellectualRescue || emojiCount >= 2)) {
            return PurityEvaluation(PurityVerdict.REJECT_CLICKBAIT_FORMAT, reason = "Clickbait framing / shout typography")
        }

        // 6. Strict YouTube Category gate
        val normCat = youtubeCategory.trim().lowercase(Locale.ENGLISH)
        if (normCat.isNotBlank() && normCat in HARD_REJECT_CATEGORIES) {
            return PurityEvaluation(PurityVerdict.REJECT_CATEGORY, reason = "Rejected YouTube category: $youtubeCategory")
        }
        if (normCat in SUSPECT_CATEGORIES && !hasIntellectualRescue && durationSec in 1L until 2_100L) {
            return PurityEvaluation(PurityVerdict.REJECT_CATEGORY, reason = "Short/medium $youtubeCategory video lacks intellectual depth")
        }

        // 7. Generic non-Osho Hindi religious/motivational pravachan & horoscope clutter isolation
        val hasOshoSignal = isOshoMentioned(fullText)
        val hasHoroscopeOrBabaSpam = HOROSCOPE_OR_BABA_CLUTTER_TERMS.any { fullText.contains(it) }
        if (hasHoroscopeOrBabaSpam || (!hasOshoSignal && HINDI_DISCOURSE_CLUTTER_TERMS.any { fullText.contains(it) })) {
            return PurityEvaluation(PurityVerdict.ISOLATE_HINDI_DISCOURSE, reason = "Generic Hindi spiritual discourse / katha / horoscope")
        }

        // 8. Real Book vs Positive-Proof Spoken Craft scoring (eliminates default-allow loophole!)
        val bookScore = scoreBookAuthenticity(
            title = cleanTitle,
            uploader = cleanUploader,
            description = cleanDesc,
            tags = tags,
            durationMs = durationMs,
            episodeCount = episodeCount,
            chaptersCount = chaptersCount
        )
        val talkScore = scoreSpokenTalkQuality(
            title = cleanTitle,
            uploader = cleanUploader,
            description = cleanDesc,
            tags = tags,
            youtubeCategory = youtubeCategory,
            durationMs = durationMs,
            episodeCount = episodeCount,
            chaptersCount = chaptersCount,
            isTrustedTier0 = isTrustedTier0
        )
        if (bookScore >= REAL_BOOK_MIN_SCORE) {
            return PurityEvaluation(
                verdict = PurityVerdict.CLEAN_BOOK,
                bookAuthenticityScore = bookScore,
                spokenQualityScore = maxOf(talkScore, bookScore),
                isHeroEligible = true,
                reason = "Verified Real Book (score=${"%.2f".format(Locale.US, bookScore)})"
            )
        }
        if (isAudiobookContext) {
            // Inside explicit Books shelf/queries, reject unverified non-books
            return PurityEvaluation(
                verdict = PurityVerdict.REJECT_MOTIVATION_HUSTLE,
                bookAuthenticityScore = bookScore,
                spokenQualityScore = talkScore,
                reason = "Below real-book authenticity bar ($bookScore)"
            )
        }

        if (!isTrustedTier0 && talkScore < MIN_TALK_QUALITY_SCORE) {
            return PurityEvaluation(
                verdict = PurityVerdict.REJECT_CLICKBAIT_FORMAT,
                bookAuthenticityScore = bookScore,
                spokenQualityScore = talkScore,
                reason = "Below spoken craft threshold (score=${"%.2f".format(Locale.US, talkScore)})"
            )
        }

        return PurityEvaluation(
            verdict = PurityVerdict.CLEAN_PODCAST,
            bookAuthenticityScore = bookScore,
            spokenQualityScore = talkScore,
            isHeroEligible = isTrustedTier0 || talkScore >= HERO_TALK_QUALITY_SCORE,
            reason = if (isTrustedTier0) "Verified Sanctum Talk" else "Audited Spoken Talk (score=${"%.2f".format(Locale.US, talkScore)})"
        )
    }

    fun evaluateSeries(series: DiscourseSeries, isAudiobookContext: Boolean = false): PurityEvaluation {
        val isOsho = inferSourceTypeFromSlug(series.slug, series.sourceType) == ContentSource.OSHO_WORLD
        val looksBookSeries = isAudiobookContext ||
            series.slug.startsWith("yts:") ||
            series.title.contains("audiobook", ignoreCase = true) ||
            series.title.contains("full book", ignoreCase = true)
        return evaluateTrack(
            title = series.title,
            uploader = series.channelName.orEmpty(),
            description = "${series.language} ${series.recommendationReason}",
            tags = series.subGenres,
            durationMs = if (looksBookSeries) 7_200_000L else 0L,
            episodeCount = series.episodeCount.coerceAtLeast(1),
            isOshoSource = isOsho,
            isAudiobookContext = looksBookSeries
        )
    }

    fun evaluateEpisode(
        ep: DiscourseEpisode,
        isAudiobookContext: Boolean = false,
        bypassUserChoiceFilter: Boolean = false
    ): PurityEvaluation {
        val isOsho = inferSourceTypeFromSlug(ep.slug, ep.sourceType) == ContentSource.OSHO_WORLD &&
            inferSourceTypeFromSlug(ep.seriesSlug, ep.sourceType) == ContentSource.OSHO_WORLD
        val looksBookEp = isAudiobookContext || ep.seriesSlug.startsWith("yts:") || ep.spokenFormat.equals("Audiobook", true)
        return evaluateTrack(
            title = ep.title,
            uploader = ep.seriesTitle,
            description = ep.description,
            tags = ep.tags + ep.subGenres,
            youtubeCategory = ep.youtubeCategory,
            durationMs = ep.durationMs,
            episodeCount = 1,
            isOshoSource = isOsho,
            isAudiobookContext = looksBookEp,
            bypassUserChoiceFilter = bypassUserChoiceFilter
        )
    }

    /**
     * Scores [0.0f .. 1.0f] how likely [title]/[uploader] represents a genuine, unabridged book
     * rather than a summary channel, SEO clone, or self-help hustle video.
     */
    fun scoreBookAuthenticity(
        title: String,
        uploader: String = "",
        description: String = "",
        tags: List<String> = emptyList(),
        durationMs: Long = 0L,
        episodeCount: Int = 1,
        chaptersCount: Int = 0
    ): Float {
        val normTitle = title.lowercase(Locale.ENGLISH)
        val normUploader = uploader.lowercase(Locale.ENGLISH)
        val normDesc = description.take(1500).lowercase(Locale.ENGLISH)
        val full = "$normTitle $normUploader $normDesc ${tags.joinToString(" ").lowercase(Locale.ENGLISH)}"

        if (FAKE_BOOK_SUMMARY_PHRASES.any { full.contains(it) } || EXTRA_NOISE_BOUNDARY_REGEXES[1].containsMatchIn(full)) return 0f
        if (MOTIVATION_HUSTLE_PHRASES.any { full.contains(it) }) return 0f
        if (STUDY_HACK_PHRASES.any { normTitle.contains(it) }) return 0f
        if (durationMs in 1L until (MIN_AUDIOBOOK_SEC * 1000L) && episodeCount <= 1) return 0f

        var score = 0f

        // +0.44 for canonical classic authors / literary or philosophical works
        if (CANONICAL_BOOK_AUTHORS_AND_WORKS.any { full.contains(it) }) {
            score += 0.44f
        }

        // +0.26 for unabridged / narrator / chapter structure markers (+0.10 explicit unabridged bonus)
        if (UNABRIDGED_BOOK_MARKERS.any { full.contains(it) } || chaptersCount >= 4 || episodeCount >= 4) {
            score += 0.26f
        }
        if (full.contains("unabridged") || full.contains("narrated by") || full.contains("translated by")) {
            score += 0.10f
        }

        // +0.20 for recognized audiobook archive / serious publisher uploader
        if (HIGH_CRAFT_BOOK_PUBLISHERS.any { normUploader.contains(it) || normTitle.contains(it) }) {
            score += 0.20f
        }

        // +0.18 for true single-volume length >= 2h, or +0.12 for >= 1h
        when {
            durationMs >= 7_200_000L -> score += 0.18f
            durationMs >= 3_600_000L -> score += 0.12f
            episodeCount >= 6 -> score += 0.14f
        }

        // Small baseline boost when explicitly saying audiobook without any disqualifier
        if ((normTitle.contains("audiobook") || normTitle.contains("full book")) && score > 0f) {
            score += 0.08f
        }

        return score.coerceIn(0f, 1f)
    }

    /**
     * Positive craft quality score [0.0f .. 1.0f] for non-Osho spoken podcasts, lectures,
     * and documentaries. Eliminates the Default-Allow loophole: internet candidates must earn
     * placement through format markers, discipline depth, duration fit, and structure.
     */
    fun scoreSpokenTalkQuality(
        title: String,
        uploader: String = "",
        description: String = "",
        tags: List<String> = emptyList(),
        youtubeCategory: String = "",
        durationMs: Long = 0L,
        episodeCount: Int = 1,
        chaptersCount: Int = 0,
        isTrustedTier0: Boolean = false
    ): Float {
        val normTitle = title.lowercase(Locale.ENGLISH)
        val normUploader = uploader.lowercase(Locale.ENGLISH)
        val normDesc = description.take(1500).lowercase(Locale.ENGLISH)
        val normTags = tags.joinToString(" ").lowercase(Locale.ENGLISH)
        val full = "$normTitle $normUploader $normDesc $normTags".trim()
        val normCat = youtubeCategory.trim().lowercase(Locale.ENGLISH)

        if (normCat in HARD_REJECT_CATEGORIES) return 0f
        if (DEVANAGARI_SLOP_CLICKBAIT_TERMS.any { full.contains(it) }) return 0f
        if (HINDI_DISCOURSE_CLUTTER_TERMS.any { full.contains(it) }) return 0f
        if (FAKE_BOOK_SUMMARY_PHRASES.any { full.contains(it) }) return 0f
        if (MOTIVATION_HUSTLE_PHRASES.any { full.contains(it) }) return 0f
        if (GAMING_ROAST_VLOG_WORDS.any { normTitle.contains(it) }) return 0f
        if (countTitleEmojis(title) >= 2) return 0f

        var score = 0f
        if (isTrustedTier0) score += 0.35f

        // +0.30 Spoken craft format signal
        if (SPOKEN_CRAFT_FORMAT_MARKERS.any { full.contains(it) } ||
            title.contains("#") && normTitle.contains("ep") ||
            episodeCount >= 3
        ) {
            score += 0.30f
        }

        // +0.28..0.34 Intellectual thinker, archive, science, literature, philosophy discipline
        val disciplineHits = THOUGHTFUL_DISCIPLINE_MARKERS.count { full.contains(it) } +
            CANONICAL_BOOK_AUTHORS_AND_WORKS.count { full.contains(it) }
        if (disciplineHits >= 2) {
            score += 0.34f
        } else if (disciplineHits == 1) {
            score += 0.28f
        }

        // +0.25 Duration depth fit (short 6-12m videos face a strict bar unless Tier-0 or deep discipline)
        val durMin = if (durationMs > 0L) durationMs / 60_000L else -1L
        when {
            durMin >= 25L -> score += 0.25f
            durMin >= 15L -> score += 0.20f
            durMin >= 12L -> score += 0.16f
            durMin >= 6L -> score += 0.05f
            episodeCount >= 4 -> score += 0.16f
        }

        // +0.20 Rich structural metadata (chapters, verified academic category, substantive description)
        val hasTimestamps = TIMESTAMP_MARKER_REGEX.findAll(description).count() >= 2
        val hasSubstantiveDesc = description.length >= 120 &&
            !normDesc.contains("whatsapp") &&
            !normDesc.contains("rashifal")
        if (chaptersCount >= 2 || hasTimestamps || normCat in ACCEPTED_DEEP_CATEGORIES ||
            hasSubstantiveDesc || tags.size >= 3
        ) {
            score += 0.20f
        }

        return score.coerceIn(0f, 1f)
    }

    /**
     * Multi-sample Channel Health Audit across latest RSS/video uploads.
     * Quarantines any unfollowed channel whose recent catalog slips below 75% clean ratio
     * or whose median duration is short-form (<15m).
     */
    fun auditChannelSamples(
        samples: List<Pair<String, Long>>,
        uploaderName: String = "",
        isTrustedTier0: Boolean = false
    ): ChannelAuditResult {
        if (isTrustedTier0) {
            return ChannelAuditResult(
                slopScore = 0f,
                cleanRatio = 1f,
                avgQualityScore = 0.90f,
                medianDurationMs = 2_400_000L,
                sampleCount = samples.size,
                trustTier = TRUST_TIER_SANCTUM
            )
        }
        if (samples.isEmpty()) {
            return ChannelAuditResult(
                slopScore = 0.50f,
                cleanRatio = 0f,
                avgQualityScore = 0f,
                medianDurationMs = 0L,
                sampleCount = 0,
                trustTier = TRUST_TIER_QUARANTINE
            )
        }
        var cleanCount = 0
        var qualitySum = 0f
        val durations = mutableListOf<Long>()
        for ((t, durMs) in samples) {
            val ev = evaluateTrack(title = t, uploader = uploaderName, durationMs = durMs)
            if (ev.isClean) {
                cleanCount++
                qualitySum += ev.spokenQualityScore
            }
            if (durMs > 0L) durations += durMs
        }
        val total = samples.size
        val flagged = total - cleanCount
        val cleanRatio = cleanCount.toFloat() / total.toFloat()
        val avgQuality = if (cleanCount > 0) qualitySum / cleanCount.toFloat() else 0f
        val medianDurMs = if (durations.isNotEmpty()) {
            durations.sorted()[durations.size / 2]
        } else 0L

        val betaSlop = ((flagged + 0.5f) / (total + 3.0f)).coerceIn(0f, 1f)
        val quarantined = cleanRatio < 0.75f ||
            flagged >= 2 && total <= 8 ||
            (medianDurMs in 1L until 900_000L) ||
            avgQuality < MIN_TALK_QUALITY_SCORE
        val finalSlop = if (quarantined) maxOf(betaSlop, 0.72f) else betaSlop
        val tier = when {
            quarantined || finalSlop >= 0.35f -> TRUST_TIER_QUARANTINE
            cleanRatio >= 0.80f && avgQuality >= 0.56f && (medianDurMs == 0L || medianDurMs >= 1_080_000L) -> TRUST_TIER_AUDITED
            else -> TRUST_TIER_QUARANTINE
        }
        return ChannelAuditResult(
            slopScore = finalSlop,
            cleanRatio = cleanRatio,
            avgQualityScore = avgQuality,
            medianDurationMs = medianDurMs,
            sampleCount = total,
            trustTier = tier
        )
    }

    fun computeChannelSlopScore(
        sampleTitlesAndDurations: List<Pair<String, Long>>,
        uploaderName: String = ""
    ): Float = auditChannelSamples(sampleTitlesAndDurations, uploaderName).slopScore

    private val OSHO_IDENTITY_TERMS = listOf(
        "osho", "ओशो", "rajneesh", "रजनीश", "acharya rajneesh", "bhagwan shree rajneesh",
        "osho international", "osho hindi", "osho world", "sambhog se samadhi"
    )

    private val CONTEMPLATIVE_DISCOURSE_TERMS = listOf(
        "sarvapriyananda", "vedanta society", "advaita", "upanishad", "ashtavakra",
        "j krishnamurti", "jiddu krishnamurti", "krishnamurti foundation",
        "ramana maharshi", "nisargadatta", "alan watts", "zen master",
        "tao te ching", "dhammapada", "vigyan bhairav"
    )

    private val HOROSCOPE_OR_BABA_CLUTTER_TERMS = listOf(
        "premanand ji", "bageshwar dham", "dhirendra shastri", "jaya kishori",
        "aniruddhacharya", "pradeep mishra", "baba ji", "santosh santoshi",
        "horoscope", "rashifal", "राशिफल", "astrology", "astro tak", "astro ",
        "kundli", "कुंडली", "ज्योतिष", "वास्तु", "टोटका", "vastu",
        "bhakti times", "bhakti sagar", "bhakti se", "bhakti chamatkar",
        "राशि के लिए", "शुभ रहेगा आज", "पौराणिक कथा", "शनिदेव", "राहु केतु",
        "garud puran katha", "aaj ka rashifal", "today horoscope", "zodiac prediction"
    )

    fun isOshoMentioned(text: String): Boolean {
        val lower = text.lowercase(Locale.ENGLISH)
        return OSHO_IDENTITY_TERMS.any { lower.contains(it) }
    }

    /**
     * Exact Phase 1 View Velocity ranking formula for Trending Podcasts (<14d old, >=20m long):
     * VelocityScore = log10(views + 1) / (ageHours + 6)^0.85
     */
    fun computeVelocityScore(views: Long, ageHours: Long): Double {
        val safeViews = views.coerceAtLeast(0L).toDouble()
        val safeAgeHours = ageHours.coerceAtLeast(0L).toDouble()
        return kotlin.math.log10(safeViews + 1.0) / Math.pow(safeAgeHours + 6.0, 0.85)
    }

    /**
     * Parses upload age in hours from ISO instant/date or relative display strings ("3 hours ago", "2d ago").
     */
    fun parseAgeHours(publishedDate: String, nowMs: Long = System.currentTimeMillis()): Long? {
        val raw = publishedDate.trim()
        if (raw.isBlank()) return null
        val lower = raw.lowercase(Locale.ENGLISH)
            .removePrefix("streamed ")
            .removePrefix("premiered ")
            .removePrefix("published ")
            .trim()
        if (lower == "just now") return 0L
        Regex("""(\d+)\s+minute""").find(lower)?.groupValues?.get(1)?.toLongOrNull()?.let { return 0L }
        Regex("""(\d+)\s+hour""").find(lower)?.groupValues?.get(1)?.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
        runCatching {
            val instant = java.time.OffsetDateTime.parse(raw).toInstant()
            return ((nowMs - instant.toEpochMilli()) / 3_600_000L).coerceAtLeast(0L)
        }
        val today = java.time.Instant.ofEpochMilli(nowMs).atZone(java.time.ZoneOffset.UTC).toLocalDate()
        return parseAgeDays(raw, today)?.let { (it * 24L).coerceAtLeast(0L) }
    }

    /**
     * Parses upload age in days from ISO dates, display dates ("12 Oct 2026", "Oct 12, 2026"),
     * or relative strings ("2 days ago", "3 hours ago", "Today"). Returns null if unparseable.
     */
    fun parseAgeDays(publishedDate: String, today: LocalDate = LocalDate.now()): Long? {
        val raw = publishedDate.trim()
        if (raw.isBlank()) return null
        val lower = raw.lowercase(Locale.ENGLISH)
            .removePrefix("streamed ")
            .removePrefix("premiered ")
            .removePrefix("published ")
            .trim()
        if (lower == "today" || lower.contains("hour ago") || lower.contains("hours ago") ||
            lower.contains("minute ago") || lower.contains("minutes ago") || lower == "just now"
        ) {
            return 0L
        }
        if (lower == "yesterday") return 1L
        Regex("""(\d+)\s+day""").find(lower)?.groupValues?.get(1)?.toLongOrNull()?.let { return it.coerceAtLeast(0L) }
        Regex("""(\d+)\s+week""").find(lower)?.groupValues?.get(1)?.toLongOrNull()?.let { return (it * 7L).coerceAtLeast(0L) }
        Regex("""(\d+)\s+month""").find(lower)?.groupValues?.get(1)?.toLongOrNull()?.let { return (it * 30L).coerceAtLeast(0L) }
        Regex("""(\d+)\s+year""").find(lower)?.groupValues?.get(1)?.toLongOrNull()?.let { return (it * 365L).coerceAtLeast(0L) }

        val isoHead = raw.take(10)
        runCatching { LocalDate.parse(isoHead) }.getOrNull()?.let { date ->
            return ChronoUnit.DAYS.between(date, today).coerceAtLeast(0L)
        }
        val formats = listOf(
            DateTimeFormatter.ofPattern("d MMM uuuu", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("EEE, d MMM uuuu", Locale.ENGLISH)
        )
        for (fmt in formats) {
            runCatching { LocalDate.parse(raw, fmt) }.getOrNull()?.let { date ->
                return ChronoUnit.DAYS.between(date, today).coerceAtLeast(0L)
            }
        }
        runCatching {
            val md = java.time.MonthDay.parse(raw, DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
            var candidate = md.atYear(today.year)
            if (candidate.isAfter(today)) candidate = md.atYear(today.year - 1)
            ChronoUnit.DAYS.between(candidate, today).coerceAtLeast(0L)
        }.getOrNull()?.let { return it }
        return null
    }

    /**
     * Steep recency decay so newly uploaded podcast videos rise cleanly above old catalog uploads.
     */
    fun computeRecencyScore(publishedDate: String, today: LocalDate = LocalDate.now()): Float {
        val ageDays = parseAgeDays(publishedDate, today) ?: return 0.28f
        return when {
            ageDays <= 1L -> 1.00f
            ageDays <= 3L -> 0.95f
            ageDays <= 7L -> 0.88f
            ageDays <= 14L -> 0.78f
            ageDays <= 30L -> 0.66f
            ageDays <= 90L -> 0.48f
            else -> 0.28f
        }
    }

    fun formatRelativeFreshness(publishedDate: String, today: LocalDate = LocalDate.now()): String? {
        val raw = publishedDate.trim()
        if (raw.isBlank()) return null
        val ageDays = parseAgeDays(raw, today) ?: return raw
        return when {
            ageDays == 0L -> "Today"
            ageDays == 1L -> "Yesterday"
            ageDays <= 6L -> "${ageDays}d ago"
            ageDays <= 27L -> "${(ageDays / 7L).coerceAtLeast(1L)}w ago"
            else -> raw
        }
    }

    /**
     * Strict gate for YouTube talks surfaced inside the Discourses mode: accepts Osho talks and verified
     * contemplative/spiritual discourses while blocking generic podcasts, audiobooks, clickbait jargon, and spam.
     */
    fun isCleanYouTubeDiscourse(
        title: String,
        uploader: String = "",
        description: String = "",
        tags: List<String> = emptyList(),
        youtubeCategory: String = "",
        durationMs: Long = 0L,
        channelRole: ChannelRole? = null
    ): Boolean {
        val full = "$title $uploader $description ${tags.joinToString(" ")}".lowercase(Locale.ENGLISH)
        if (HOROSCOPE_OR_BABA_CLUTTER_TERMS.any { full.contains(it) }) return false
        if (channelRole == ChannelRole.PODCASTER || channelRole == ChannelRole.AUDIOBOOK) return false
        if (scoreBookAuthenticity(title, uploader, description, tags, durationMs) >= REAL_BOOK_MIN_SCORE &&
            !isOshoMentioned(full)
        ) {
            return false
        }
        val isDiscourseIdentity = channelRole == ChannelRole.DISCOURSE ||
            isOshoMentioned(full) ||
            CONTEMPLATIVE_DISCOURSE_TERMS.any { full.contains(it) }
        if (!isDiscourseIdentity) return false
        val eval = evaluateTrack(
            title = title,
            uploader = uploader,
            description = description,
            tags = tags,
            youtubeCategory = youtubeCategory,
            durationMs = durationMs,
            isTrustedTier0 = channelRole == ChannelRole.DISCOURSE || isOshoMentioned(full)
        )
        return eval.isClean && !eval.isHindiDiscourseClutter
    }

    fun isCleanDiscourseEpisode(
        ep: DiscourseEpisode,
        channelRole: ChannelRole? = null
    ): Boolean {
        val inferredSrc = inferSourceTypeFromSlug(ep.slug, ep.sourceType)
        if (inferredSrc == ContentSource.OSHO_WORLD && !ep.slug.startsWith("yts:") && !ep.seriesSlug.startsWith("yts:")) {
            return true
        }
        if (ep.slug.startsWith("yts:") || ep.seriesSlug.startsWith("yts:")) return false
        return isCleanYouTubeDiscourse(
            title = ep.title,
            uploader = ep.seriesTitle,
            description = ep.description,
            tags = ep.tags + ep.subGenres,
            youtubeCategory = ep.youtubeCategory,
            durationMs = ep.durationMs,
            channelRole = channelRole
        )
    }

    fun isStrictPodcastChannel(
        series: DiscourseSeries,
        channelRole: ChannelRole? = null
    ): Boolean {
        if (inferSourceTypeFromSlug(series.slug, series.sourceType) == ContentSource.OSHO_WORLD) return false
        if (series.slug.startsWith("yts:") || series.slug.startsWith("ytp:")) return false
        if (channelRole == ChannelRole.AUDIOBOOK || channelRole == ChannelRole.DISCOURSE) return false
        val text = "${series.title} ${series.channelName.orEmpty()} ${series.language}".lowercase(Locale.ENGLISH)
        if (isOshoMentioned(text)) return false
        if (text.contains("audiobook") || text.contains("librivox")) return false
        val eval = evaluateTrack(
            title = series.title,
            uploader = series.channelName.orEmpty(),
            description = series.language,
            tags = series.tags + series.subGenres,
            episodeCount = series.episodeCount.coerceAtLeast(4),
            isAudiobookContext = false,
            isTrustedTier0 = channelRole == ChannelRole.PODCASTER
        )
        return eval.isClean && !eval.isHindiDiscourseClutter && eval.verdict != PurityVerdict.CLEAN_BOOK
    }

    fun isStrictPodcastEpisode(
        ep: DiscourseEpisode,
        channelRole: ChannelRole? = null
    ): Boolean {
        if (inferSourceTypeFromSlug(ep.slug, ep.sourceType) == ContentSource.OSHO_WORLD) return false
        if (ep.seriesSlug.startsWith("yts:") || ep.slug.startsWith("yts:")) return false
        if (channelRole == ChannelRole.AUDIOBOOK || channelRole == ChannelRole.DISCOURSE) return false
        val text = "${ep.title} ${ep.seriesTitle} ${ep.description} ${ep.spokenFormat}".lowercase(Locale.ENGLISH)
        if (isOshoMentioned(text)) return false
        if (ep.spokenFormat.equals("Audiobook", true) ||
            text.contains("full audiobook") ||
            text.contains("unabridged")
        ) {
            return false
        }
        val eval = evaluateTrack(
            title = ep.title,
            uploader = ep.seriesTitle,
            description = ep.description,
            tags = ep.tags + ep.subGenres,
            youtubeCategory = ep.youtubeCategory,
            durationMs = ep.durationMs,
            isAudiobookContext = false,
            isTrustedTier0 = channelRole == ChannelRole.PODCASTER
        )
        return eval.isClean && !eval.isHindiDiscourseClutter && eval.verdict == PurityVerdict.CLEAN_PODCAST
    }

    fun isStrictAudiobookSeries(
        series: DiscourseSeries,
        channelRole: ChannelRole? = null
    ): Boolean {
        if (inferSourceTypeFromSlug(series.slug, series.sourceType) == ContentSource.OSHO_WORLD) return false
        if (channelRole == ChannelRole.PODCASTER || channelRole == ChannelRole.DISCOURSE) return false
        if (series.slug.startsWith("yts:")) return true
        val lower = "${series.title} ${series.channelName.orEmpty()} ${series.language}".lowercase(Locale.ENGLISH)
        if (isOshoMentioned(lower) && !lower.contains("book")) return false
        if (series.slug.startsWith("rss:")) {
            return lower.contains("librivox") || lower.contains("audiobook") ||
                evaluateSeries(series, isAudiobookContext = true).verdict == PurityVerdict.CLEAN_BOOK
        }
        if (series.slug.startsWith("ytp:")) {
            val isNotPodcast = !lower.contains("podcast") && !lower.contains("episode") && !lower.contains("interview")
            return isNotPodcast && evaluateSeries(series, isAudiobookContext = true).verdict == PurityVerdict.CLEAN_BOOK
        }
        if (series.slug.startsWith("ytch:")) return channelRole == ChannelRole.AUDIOBOOK
        return evaluateSeries(series, isAudiobookContext = true).verdict == PurityVerdict.CLEAN_BOOK
    }

    fun isStrictAudiobookEpisode(
        ep: DiscourseEpisode,
        channelRole: ChannelRole? = null
    ): Boolean {
        if (inferSourceTypeFromSlug(ep.slug, ep.sourceType) == ContentSource.OSHO_WORLD) return false
        if (channelRole == ChannelRole.PODCASTER || channelRole == ChannelRole.DISCOURSE) return false
        if (ep.seriesSlug.startsWith("yts:")) return true
        val lower = "${ep.title} ${ep.seriesTitle} ${ep.spokenFormat}".lowercase(Locale.ENGLISH)
        if (isOshoMentioned(lower) && !lower.contains("audiobook")) return false
        if (ep.spokenFormat.equals("Audiobook", true)) {
            return evaluateEpisode(ep, isAudiobookContext = true).isClean
        }
        return evaluateEpisode(ep, isAudiobookContext = true).verdict == PurityVerdict.CLEAN_BOOK
    }
}
