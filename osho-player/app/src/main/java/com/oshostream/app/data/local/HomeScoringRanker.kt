package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.ui.util.DisplayMetaFormatter
import kotlin.math.abs
import kotlin.math.exp

/**
 * Shared user-data exclusion & personalization snapshot used uniformly across Home, Search,
 * Podcasts, Books, and Auto-Queue. Pure data class so unit tests exercise it without Room.
 */
data class UserPersonalizationContext(
    val dislikedKeys: Set<String> = emptySet(),
    val dislikedCreatorNorms: Set<String> = emptySet(),
    val mutedGenreIds: Set<String> = emptySet(),
    val boostedGenreIds: Set<String> = emptySet(),
    val completedEpisodeSlugs: Set<String> = emptySet(),
    val completedVideoIds: Set<String> = emptySet(),
    val completedSeriesSlugs: Set<String> = emptySet(),
    val completedBookKeys: Set<String> = emptySet(),
    val preferredThemes: List<String> = emptyList(),
    val hindiRatio: Float = 0.5f,
    val attentionMedianMs: Long = 1_800_000L,
    val followedChannelIds: Set<String> = emptySet(),
    val creatorBanditAlphaBeta: Map<String, Pair<Float, Float>> = emptyMap(),
    val bouncedCreatorKeys: Set<String> = emptySet()
)

/**
 * Context snapshot used by pure Home & Hero scoring functions without pulling Room entities into UI.
 */
data class HeroRankingContext(
    val timeBucket: Int = 1,
    val attentionMedianMs: Long = 1_800_000L,
    val hindiRatio: Float = 0.5f,
    val preferredThemes: List<String> = emptyList(),
    val followedChannelIds: Set<String> = emptySet(),
    val watchedOrStartedSlugs: Set<String> = emptySet(),
    val listenLaterSlugs: Set<String> = emptySet(),
    val dislikedKeys: Set<String> = emptySet(),
    val bouncedCreatorKeys: Set<String> = emptySet(),
    val fatiguedHeroSlugs: Set<String> = emptySet(),
    val recentHeroSlugs: Set<String> = emptySet(),
    val windowEpoch12h: Long = SelfLearningBanditEngine.windowEpoch12h(),
    val watchVsListenRatio: Float = 0.40f,
    val creatorBanditAlphaBeta: Map<String, Pair<Float, Float>> = emptyMap(),
    val allowStaleFallback: Boolean = false
)

/**
 * Pure domain helpers extracted from RecommendationEngine & MainViewModel for velocity/surge blending,
 * multi-signal hero/video/book scoring, remote+local candidate merging, and role-locked similarity resolution.
 */
object HomeScoringRanker {

    private val HOURS_REGEX = Regex("(\\d+)\\s*h", RegexOption.IGNORE_CASE)

    fun blendedPodcastFreshness(
        publishedDate: String,
        viewCount: Long,
        surgeRatio: Float = 1.0f
    ): Float {
        val recency = SpokenContentPurityGate.computeRecencyScore(publishedDate)
        val ageHours = SpokenContentPurityGate.parseAgeHours(publishedDate) ?: 360L
        val vel = SpokenContentPurityGate.computeVelocityScore(viewCount, ageHours)
        val normalizedVel = (vel / 1.2).toFloat().coerceIn(0f, 1f)
        val normalizedSurge = ((surgeRatio - 0.5f) / 2.5f).coerceIn(0f, 1f)
        return ((recency * 0.58f) + (normalizedVel * 0.24f) + (normalizedSurge * 0.18f)).coerceIn(0.15f, 1f)
    }

    /**
     * Multi-signal score for "Featured today" podcast/talk hero candidates.
     * Returns < 0f when an item is ineligible (Shorts, watched, queued, >14d stale, or fatigued).
     */
    fun computeFeaturedTodayScore(
        ep: DiscourseEpisode,
        ctx: HeroRankingContext
    ): Float {
        if (ep.imageUrl.isNullOrBlank()) return -1f
        if (ep.slug in ctx.watchedOrStartedSlugs || ep.slug in ctx.listenLaterSlugs) return -1f
        if (ep.slug in ctx.dislikedKeys || ep.seriesSlug in ctx.dislikedKeys) return -1f
        if (ep.title.contains("#short", ignoreCase = true)) return -1f
        if (ep.durationMs in 1L until 1_200_000L) return -1f // < 20m too short for Hero
        if (!ctx.allowStaleFallback && ep.slug in ctx.fatiguedHeroSlugs) return -1f

        val ageHours = SpokenContentPurityGate.parseAgeHours(ep.publishedDate) ?: 240L
        if (!ctx.allowStaleFallback && ageHours > 336L) return -1f // Hard 14-day cap

        val rawCid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }.lowercase().trim()
        val isFollowed = rawCid.isNotBlank() && ctx.followedChannelIds.any {
            it.equals(rawCid, ignoreCase = true) || it.equals(ep.seriesSlug.removePrefix("ytch:"), ignoreCase = true)
        }
        if (!isFollowed && SpokenContentPurityGate.isMixedNewsOutlet(rawCid)) return -1f

        val rawVel = if (ep.velocityScore > 0.0) ep.velocityScore else SpokenContentPurityGate.computeVelocityScore(ep.viewCount, ageHours)
        val velNorm = (rawVel / 1.15).toFloat().coerceIn(0f, 1f)
        val surgeNorm = ((ep.surgeRatio - 0.5f) / 2.5f).coerceIn(0f, 1f)
        val retentionSignal = (
            (ep.retentionScore.coerceIn(0f, 1f) * 0.45f) +
                (ep.mostReplayedPeak.coerceIn(0f, 1f) * 0.25f) +
                (velNorm * 0.15f) +
                (surgeNorm * 0.15f)
            ).coerceIn(0f, 1f)

        val (banditAlpha, banditBeta) = ctx.creatorBanditAlphaBeta[rawCid]
            ?: ctx.creatorBanditAlphaBeta[ep.seriesTitle.lowercase().trim()]
            ?: (2.0f to 1.0f)
        val banditSample = SelfLearningBanditEngine.sampleThompsonScore(
            alpha = banditAlpha,
            beta = banditBeta,
            itemKey = ep.slug,
            windowEpoch12h = ctx.windowEpoch12h
        )

        val haystack = "${ep.title} ${ep.seriesTitle} ${ep.primaryGenreId} ${ep.tags.joinToString(" ")}".lowercase()
        val themeMatchCount = ctx.preferredThemes.take(4).count { t ->
            t.length >= 3 && haystack.contains(t.lowercase())
        }
        val themeFit = (themeMatchCount * 0.25f).coerceIn(0f, 0.70f)
        val isHindi = ep.title.any { it in '\u0900'..'\u097F' } ||
            ep.language.contains("hindi", ignoreCase = true) ||
            YouTubeSpokenClient.detectSpokenLanguageHint(haystack) == "hindi"
        val langFit = if (isHindi) ctx.hindiRatio else (1f - ctx.hindiRatio)
        val tasteScore = (
            (themeFit * 0.40f) +
                (langFit.coerceIn(0.15f, 0.90f) * 0.20f) +
                (banditSample * 0.25f) +
                (if (isFollowed) 0.30f else 0f)
            ).coerceIn(0f, 1f)

        // Format-tuned 5-day half-life decay so fresh conversations beat 3-week-old episodes
        val ageDays = ageHours / 24.0
        val recencyScore = exp(-ageDays / 5.0).toFloat().coerceIn(0.02f, 1f)

        val durMs = ep.durationMs
        val timeBracketFit = when {
            durMs <= 0L -> 0.50f
            ctx.timeBucket == 0 -> when { // Morning: crisp 20-50m
                durMs in 1_200_000L..3_000_000L -> 1.0f
                durMs in 3_000_001L..4_800_000L -> 0.72f
                else -> 0.45f
            }
            ctx.timeBucket == 2 -> when { // Night: deeper 40-110m
                durMs in 2_400_000L..6_600_000L -> 1.0f
                durMs in 1_200_000L..2_399_999L -> 0.68f
                else -> 0.52f
            }
            else -> when { // Daytime: balanced 25-85m
                durMs in 1_500_000L..5_100_000L -> 1.0f
                else -> 0.65f
            }
        }
        val medianDiff = if (durMs > 0L && ctx.attentionMedianMs > 0L) {
            (abs(durMs - ctx.attentionMedianMs).toFloat() / ctx.attentionMedianMs.coerceAtLeast(1_200_000L)).coerceIn(0f, 1f)
        } else 0.35f
        val modalityBoost = if (ep.isVisualPodcast) ctx.watchVsListenRatio * 0.20f else (1f - ctx.watchVsListenRatio) * 0.12f
        val durationFit = ((timeBracketFit * 0.55f) + ((1f - medianDiff) * 0.30f) + modalityBoost).coerceIn(0f, 1f)

        val verifiedDurBonus = if (durMs >= 1_200_000L) 1.0f else 0.45f
        val bouncePenalty = if (rawCid in ctx.bouncedCreatorKeys) 0.30f else 0f
        val seenPenalty = if (ep.slug in ctx.recentHeroSlugs) 0.22f else 0f

        val composite = (0.30f * retentionSignal) +
            (0.25f * tasteScore) +
            (0.20f * recencyScore) +
            (0.15f * durationFit) +
            (0.10f * verifiedDurBonus) -
            bouncePenalty -
            seenPenalty
        return composite.coerceAtLeast(0.01f)
    }

    fun pickFeaturedTodayEpisode(
        pool: List<DiscourseEpisode>,
        ctx: HeroRankingContext
    ): DiscourseEpisode? {
        if (pool.isEmpty()) return null
        val strictBest = pool
            .asSequence()
            .map { ep -> ep to computeFeaturedTodayScore(ep, ctx.copy(allowStaleFallback = false)) }
            .filter { it.second >= 0f }
            .maxByOrNull { it.second }
            ?.first
        if (strictBest != null) return strictBest
        return pool
            .asSequence()
            .map { ep -> ep to computeFeaturedTodayScore(ep, ctx.copy(allowStaleFallback = true)) }
            .filter { it.second >= 0f }
            .maxByOrNull { it.second }
            ?.first
    }

    fun computeWatchAndListenScore(
        ep: DiscourseEpisode,
        ctx: HeroRankingContext
    ): Float {
        if (ep.durationMs in 1L until 480_000L) return -1f
        if (ep.title.contains("#short", ignoreCase = true)) return -1f
        val ageHours = SpokenContentPurityGate.parseAgeHours(ep.publishedDate) ?: 240L
        val rawVel = if (ep.velocityScore > 0.0) ep.velocityScore else SpokenContentPurityGate.computeVelocityScore(ep.viewCount, ageHours)
        val velNorm = (rawVel / 1.15).toFloat().coerceIn(0f, 1f)
        val surgeNorm = ((ep.surgeRatio - 0.5f) / 2.5f).coerceIn(0f, 1f)
        val retentionMix = (
            (ep.retentionScore.coerceIn(0f, 1f) * 0.45f) +
                (ep.mostReplayedPeak.coerceIn(0f, 1f) * 0.25f) +
                (velNorm * 0.15f) +
                (surgeNorm * 0.15f)
            ).coerceIn(0f, 1f)

        val visualBase = when {
            ep.isVisualPodcast && ep.durationMs in 720_000L..6_000_000L -> 1.0f
            ep.isVisualPodcast -> 0.78f
            ep.durationMs >= 480_000L -> 0.60f
            else -> 0.40f
        }
        val visualWeighted = (visualBase * (0.65f + (ctx.watchVsListenRatio * 0.35f))).coerceIn(0f, 1f)
        val rawCid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }.lowercase().trim()
        val (a, b) = ctx.creatorBanditAlphaBeta[rawCid] ?: (2.0f to 1.0f)
        val banditDraw = SelfLearningBanditEngine.sampleThompsonScore(a, b, ep.slug, ctx.windowEpoch12h)
        val haystack = "${ep.title} ${ep.seriesTitle} ${ep.primaryGenreId}".lowercase()
        val themeMatch = ctx.preferredThemes.take(4).any { it.length >= 3 && haystack.contains(it.lowercase()) }
        val recency = exp(-(ageHours / 24.0) / 8.0).toFloat().coerceIn(0.05f, 1f)
        val tasteAndPace = ((if (themeMatch) 0.40f else 0.18f) + (recency * 0.35f) + (banditDraw * 0.25f)).coerceIn(0f, 1f)
        return (0.40f * retentionMix) + (0.30f * visualWeighted) + (0.30f * tasteAndPace)
    }

    fun computeBookRankScore(
        book: DiscourseSeries,
        ctx: HeroRankingContext
    ): Float {
        val haystack = "${book.title} ${book.channelName.orEmpty()} ${book.language}".lowercase()
        val img = book.imageUrl.orEmpty()
        val coverScore = when {
            img.contains("covers.openlibrary.org", ignoreCase = true) ||
                img.contains("archive.org", ignoreCase = true) ||
                book.slug.startsWith("yts:") -> 1.0f
            img.isNotBlank() -> 0.55f
            else -> 0f
        }
        val hoursHint = HOURS_REGEX.find(book.language)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val estimatedHours = when {
            hoursHint != null -> hoursHint
            book.episodeCount >= 20 -> 8
            book.episodeCount >= 8 -> 4
            else -> 3
        }
        val prefersDeepBooks = ctx.attentionMedianMs >= 2_100_000L
        val lengthFit = when {
            prefersDeepBooks && estimatedHours >= 5 -> 1.0f
            !prefersDeepBooks && estimatedHours <= 4 -> 1.0f
            else -> 0.62f
        }
        val themeHits = ctx.preferredThemes.take(4).count { it.length >= 3 && haystack.contains(it.lowercase()) }
        val themeAffinity = (0.30f + (themeHits * 0.30f)).coerceIn(0f, 1f)
        val isHindi = book.language.contains("hindi", ignoreCase = true) ||
            book.slug.startsWith("yts:hindi:") ||
            book.title.any { it in '\u0900'..'\u097F' }
        val langFit = if (isHindi) ctx.hindiRatio else (1f - ctx.hindiRatio)

        return (0.30f * lengthFit) +
            (0.30f * themeAffinity) +
            (0.25f * langFit.coerceIn(0.15f, 0.90f)) +
            (0.15f * coverScore)
    }

    fun <T> mergeCandidatesPreservingOrder(
        primary: List<T>,
        secondary: List<T>,
        keySelector: (T) -> String
    ): List<T> {
        if (primary.isEmpty()) return secondary.distinctBy(keySelector)
        if (secondary.isEmpty()) return primary.distinctBy(keySelector)
        return (primary + secondary).distinctBy(keySelector)
    }

    /**
     * Resolves domain-locked related series for "More Like This", preferring pre-computed multilingual
     * cosine neighbors from `DiscoveryCandidateRepository` before falling back to local token overlap.
     */
    fun resolveRelatedSeries(
        seed: DiscourseSeries,
        precomputedSlugs: List<String>,
        candidatePools: List<DiscourseSeries>,
        limit: Int = 10
    ): List<DiscourseSeries> {
        val seedRole = YouTubeSpokenClient.channelRoleForHandle(seed.channelId ?: seed.slug)
        val seedIsOshoOrDiscourse = inferSourceTypeFromSlug(seed.slug, seed.sourceType) == ContentSource.OSHO_WORLD ||
            seedRole == ChannelRole.DISCOURSE ||
            SpokenContentPurityGate.isOshoMentioned("${seed.title} ${seed.channelName.orEmpty()}")
        val seedIsBook = SpokenContentPurityGate.isStrictAudiobookSeries(seed, seedRole)
        val seedIsChannel = seed.sourceType == ContentSource.YOUTUBE_CHANNEL ||
            seed.slug.startsWith("ytch:") ||
            seed.slug.startsWith("rss:")

        fun matchesDomainLock(candidate: DiscourseSeries): Boolean {
            if (candidate.slug == seed.slug || candidate.imageUrl.isNullOrBlank()) return false
            val candRole = YouTubeSpokenClient.channelRoleForHandle(candidate.channelId ?: candidate.slug)
            val candIsOshoOrDiscourse = inferSourceTypeFromSlug(candidate.slug, candidate.sourceType) == ContentSource.OSHO_WORLD ||
                candRole == ChannelRole.DISCOURSE ||
                SpokenContentPurityGate.isOshoMentioned("${candidate.title} ${candidate.channelName.orEmpty()}")
            val candIsBook = SpokenContentPurityGate.isStrictAudiobookSeries(candidate, candRole)
            return when {
                seedIsOshoOrDiscourse -> candIsOshoOrDiscourse
                seedIsBook -> candIsBook
                seedIsChannel -> SpokenContentPurityGate.isStrictPodcastChannel(candidate, candRole)
                else -> !candIsOshoOrDiscourse && !candIsBook
            }
        }

        val distinctPool = candidatePools.distinctBy { it.slug }
        val bySlug = distinctPool.associateBy { it.slug }
        val semanticMatches = precomputedSlugs
            .mapNotNull { bySlug[it] }
            .filter(::matchesDomainLock)

        if (semanticMatches.size >= limit) {
            return semanticMatches.take(limit)
        }

        val usedSlugs = semanticMatches.map { it.slug }.toHashSet()
        val tokens = seed.title.lowercase().split(Regex("\\s+")).filter { it.length >= 4 }.toSet()
        val fallbackMatches = distinctPool
            .asSequence()
            .filter { it.slug !in usedSlugs && matchesDomainLock(it) }
            .sortedByDescending { cand ->
                var score = 0
                if (cand.language.equals(seed.language, true)) score += 2
                if (cand.sourceType == seed.sourceType) score += 1
                val low = cand.title.lowercase()
                tokens.forEach { t -> if (low.contains(t)) score += 4 }
                score
            }
            .take((limit - semanticMatches.size).coerceAtLeast(0))
            .toList()

        return (semanticMatches + fallbackMatches).take(limit)
    }

    private val YT_VIDEO_ID_EXTRACT_REGEX = Regex("^(?:ytv:|ytc_ep:|yt:|ytb:)([A-Za-z0-9_-]{6,})")

    /**
     * Extracts raw YouTube videoId from internal slugs (`ytv:abc`, `ytc_ep:abc:0`, `ytv_abc`), if present.
     */
    fun extractRawVideoId(slugOrId: String?): String? {
        if (slugOrId.isNullOrBlank()) return null
        val trimmed = slugOrId.trim()
        val m = YT_VIDEO_ID_EXTRACT_REGEX.find(trimmed)
        if (m != null) return m.groupValues[1]
        if (trimmed.startsWith("ytv_") && trimmed.length > 10) return trimmed.removePrefix("ytv_")
        if (trimmed.matches(Regex("[A-Za-z0-9_-]{11}"))) return trimmed
        return null
    }

    private fun normalizeCreatorKey(raw: String?): String =
        raw.orEmpty().trim().lowercase().removePrefix("@").removePrefix("ytch:").trim()

    /**
     * Builds a [UserPersonalizationContext] from the active profile, playback progress, explicit
     * disliked keys, and optional synced YouTube watch history IDs.
     */
    fun buildPersonalizationContext(
        profile: UnifiedInterestProfile,
        progressList: List<PlaybackProgressEntity>,
        dislikedKeys: Set<String>,
        seriesCatalogBySlug: Map<String, DiscourseSeries> = emptyMap(),
        followedChannelIds: Set<String> = emptySet(),
        creatorBanditAlphaBeta: Map<String, Pair<Float, Float>> = emptyMap(),
        extraCompletedVideoIds: Set<String> = emptySet()
    ): UserPersonalizationContext {
        val muted = profile.genrePreferenceModes.entries
            .filter { it.value.equals("MUTE", ignoreCase = true) }
            .map { OshoGenreTaxonomy.normalizeGenreId(it.key) }
            .toSet()
        val boosted = profile.genrePreferenceModes.entries
            .filter { it.value.equals("BOOST", ignoreCase = true) }
            .map { OshoGenreTaxonomy.normalizeGenreId(it.key) }
            .toSet()

        val completedEps = HashSet<String>()
        val completedVids = HashSet<String>(extraCompletedVideoIds)
        val completedCountBySeries = HashMap<String, Int>()
        val titleBySeries = HashMap<String, String>()

        for (p in progressList) {
            titleBySeries.putIfAbsent(p.seriesSlug, p.seriesTitle)
            val isFinished = p.isCompleted || (p.durationMs > 0L && p.positionMs >= (p.durationMs * 0.88).toLong())
            if (isFinished) {
                completedEps += p.episodeSlug
                extractRawVideoId(p.episodeSlug)?.let { completedVids += it }
                completedCountBySeries[p.seriesSlug] = (completedCountBySeries[p.seriesSlug] ?: 0) + 1
            }
        }

        val completedSeries = HashSet<String>()
        val completedBooks = HashSet<String>()
        for ((seriesSlug, finishedCount) in completedCountBySeries) {
            val catalog = seriesCatalogBySlug[seriesSlug]
            val totalCount = catalog?.episodeCount ?: if (
                seriesSlug.startsWith("ytv:") ||
                seriesSlug.startsWith("yts:") && finishedCount >= 1 && progressList.none { it.seriesSlug == seriesSlug && !it.isCompleted }
            ) 1 else 0
            val singleOrAllDone = (totalCount <= 1 && finishedCount >= 1) ||
                (totalCount > 1 && finishedCount.toFloat() / totalCount.toFloat() >= 0.85f)
            if (singleOrAllDone) {
                completedSeries += seriesSlug
                extractRawVideoId(seriesSlug)?.let { completedVids += it }
                val bookTitle = catalog?.title ?: titleBySeries[seriesSlug].orEmpty()
                if (bookTitle.isNotBlank() || seriesSlug.startsWith("yts:") || seriesSlug.startsWith("ytv:")) {
                    completedBooks += DisplayMetaFormatter.canonicalBookKey(bookTitle, seriesSlug)
                }
            }
        }

        val dislikedCreators = HashSet<String>(profile.dislikedCreators.map(::normalizeCreatorKey).filter { it.isNotBlank() })
        for (dk in dislikedKeys) {
            if (dk.startsWith("ytch:")) {
                normalizeCreatorKey(dk).takeIf { it.isNotBlank() }?.let(dislikedCreators::add)
            }
            extractRawVideoId(dk)?.let { completedVids += it }
        }

        return UserPersonalizationContext(
            dislikedKeys = dislikedKeys,
            dislikedCreatorNorms = dislikedCreators,
            mutedGenreIds = muted,
            boostedGenreIds = boosted,
            completedEpisodeSlugs = completedEps,
            completedVideoIds = completedVids,
            completedSeriesSlugs = completedSeries,
            completedBookKeys = completedBooks,
            preferredThemes = profile.topThemes,
            hindiRatio = profile.hindiRatio,
            attentionMedianMs = profile.attentionProfile.globalAttentionMedianMs,
            followedChannelIds = followedChannelIds + profile.followedCreatorNorms,
            creatorBanditAlphaBeta = creatorBanditAlphaBeta,
            bouncedCreatorKeys = profile.cooledDownCreators
        )
    }

    private fun isGenreMuted(primaryGenreId: String, subGenres: List<String>, mutedIds: Set<String>): Boolean {
        if (mutedIds.isEmpty()) return false
        val primary = primaryGenreId.takeIf { it.isNotBlank() }?.let { OshoGenreTaxonomy.normalizeGenreId(it) }
        if (primary != null) {
            if (primary in mutedIds) return true
            val parent = OshoGenreTaxonomy.L2_BY_ID[primary]?.parentL1Id
            if (parent != null && parent in mutedIds) return true
        }
        for (sub in subGenres) {
            val norm = OshoGenreTaxonomy.normalizeGenreId(sub)
            if (norm in mutedIds) return true
            val parent = OshoGenreTaxonomy.L2_BY_ID[norm]?.parentL1Id
            if (parent != null && parent in mutedIds) return true
        }
        return false
    }

    /**
     * Checks whether [ep] should be hidden by user dislikes, muted genres, or watched/completed history.
     */
    fun isEpisodeExcluded(
        ep: DiscourseEpisode,
        ctx: UserPersonalizationContext,
        allowCompletedFallback: Boolean = false
    ): Boolean {
        if (ep.slug in ctx.dislikedKeys || ep.seriesSlug in ctx.dislikedKeys) return true
        val vid = extractRawVideoId(ep.slug)
        if (vid != null && "ytv:$vid" in ctx.dislikedKeys) return true
        val handleNorm = normalizeCreatorKey(ep.creatorHandle.ifBlank { ep.seriesSlug })
        val seriesNorm = normalizeCreatorKey(ep.seriesTitle)
        if (handleNorm.isNotBlank() && (handleNorm in ctx.dislikedCreatorNorms || "ytch:$handleNorm" in ctx.dislikedKeys)) return true
        if (seriesNorm.isNotBlank() && seriesNorm in ctx.dislikedCreatorNorms) return true

        val cls = OshoGenreClassifier.classify(
            title = ep.title,
            tags = ep.tags,
            youtubeCategory = ep.youtubeCategory,
            description = ep.description,
            creatorName = ep.seriesTitle,
            durationMs = ep.durationMs,
            isOshoSource = inferSourceTypeFromSlug(ep.slug, ep.sourceType) == ContentSource.OSHO_WORLD
        )
        val resolvedGenre = ep.primaryGenreId.ifBlank { cls.primaryL2Id }
        if (isGenreMuted(resolvedGenre, ep.subGenres + cls.orderedSubGenres, ctx.mutedGenreIds)) return true

        if (!allowCompletedFallback) {
            if (ep.slug in ctx.completedEpisodeSlugs) return true
            if (vid != null && vid in ctx.completedVideoIds) return true
        }
        return false
    }

    /**
     * Checks whether [series] (channel, discourse, playlist, or audiobook) should be excluded by
     * user dislikes, muted genres, or completed history.
     */
    fun isSeriesExcluded(
        series: DiscourseSeries,
        ctx: UserPersonalizationContext,
        allowCompletedBooksFallback: Boolean = false
    ): Boolean {
        if (series.slug in ctx.dislikedKeys) return true
        val chNorm = normalizeCreatorKey(series.channelId)
        val titleNorm = normalizeCreatorKey(series.title)
        if (!series.channelId.isNullOrBlank()) {
            if ("ytch:${series.channelId}" in ctx.dislikedKeys) return true
            if (chNorm in ctx.dislikedCreatorNorms) return true
        }
        if (titleNorm in ctx.dislikedCreatorNorms) return true

        val cls = OshoGenreClassifier.classify(
            title = series.title,
            tags = series.tags,
            creatorName = series.channelName ?: series.title,
            seriesTitle = series.title,
            episodeCount = series.episodeCount,
            isOshoSource = inferSourceTypeFromSlug(series.slug, series.sourceType) == ContentSource.OSHO_WORLD
        )
        val resolvedPrimary = series.primaryGenreId.ifBlank { cls.primaryL2Id }
        if (isGenreMuted(resolvedPrimary, series.subGenres + cls.orderedSubGenres + listOf(cls.primaryL1Id), ctx.mutedGenreIds)) return true

        if (!allowCompletedBooksFallback) {
            if (series.slug in ctx.completedSeriesSlugs) return true
            val vid = extractRawVideoId(series.slug)
            if (vid != null && vid in ctx.completedVideoIds) return true
            if (series.slug.startsWith("yts:") || series.sourceType == ContentSource.YOUTUBE_PLAYLIST || series.language.contains("audiobook", true)) {
                val bookKey = DisplayMetaFormatter.canonicalBookKey(series.title, series.slug)
                if (bookKey in ctx.completedBookKeys) return true
            }
        }
        return false
    }

    /**
     * Computes a unified [-0.5f, +1.5f] taste multiplier for Search, Podcasts, Books, and Home cards.
     */
    fun computePersonalizationBoost(
        title: String,
        creator: String,
        language: String,
        genres: List<String> = emptyList(),
        creatorId: String = "",
        ctx: UserPersonalizationContext
    ): Float {
        val hay = "$title $creator $language".lowercase()
        val resolvedGenre = genres.firstOrNull()?.let { OshoGenreTaxonomy.normalizeGenreId(it) }
            ?: OshoGenreClassifier.classify(
                title = title,
                creatorName = creator,
                seriesTitle = title
            ).primaryL2Id
        if (isGenreMuted(resolvedGenre, genres, ctx.mutedGenreIds)) return -2.0f

        var boost = 0f
        if (resolvedGenre in ctx.boostedGenreIds) boost += 0.45f
        val themeMatchHits = ctx.preferredThemes.take(5).count { theme ->
            val norm = OshoGenreTaxonomy.normalizeGenreId(theme)
            val label = OshoGenreTaxonomy.L2_BY_ID[norm]?.title.orEmpty()
            (theme.length >= 3 && hay.contains(theme.lowercase())) ||
                norm == resolvedGenre ||
                (label.length >= 4 && hay.contains(label.lowercase()))
        }
        boost += (themeMatchHits * 0.20f).coerceAtMost(0.60f)

        val isHindi = language.contains("hindi", ignoreCase = true) ||
            title.any { it in '\u0900'..'\u097F' } ||
            YouTubeSpokenClient.detectSpokenLanguageHint(hay) == "hindi"
        val langPref = if (isHindi) ctx.hindiRatio else (1f - ctx.hindiRatio)
        boost += (langPref - 0.5f) * 0.30f

        val cNorm = normalizeCreatorKey(creatorId.ifBlank { creator })
        if (cNorm.isNotBlank()) {
            if (ctx.followedChannelIds.any { normalizeCreatorKey(it) == cNorm }) boost += 0.35f
            if (cNorm in ctx.bouncedCreatorKeys) boost -= 0.30f
            ctx.creatorBanditAlphaBeta[cNorm]?.let { (a, b) ->
                val mean = (a / (a + b).coerceAtLeast(1f)).coerceIn(0f, 1f)
                boost += (mean - 0.5f) * 0.35f
            }
        }
        return boost.coerceIn(-0.6f, 1.4f)
    }
}
