package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.data.remote.YouTubeSpokenClient

/**
 * Pure domain helpers extracted from RecommendationEngine & MainViewModel for velocity/recency blending,
 * remote+local candidate merging, and role-locked similarity resolution.
 */
object HomeScoringRanker {

    fun blendedPodcastFreshness(publishedDate: String, viewCount: Long): Float {
        val recency = SpokenContentPurityGate.computeRecencyScore(publishedDate)
        val ageHours = SpokenContentPurityGate.parseAgeHours(publishedDate) ?: 360L
        val vel = SpokenContentPurityGate.computeVelocityScore(viewCount, ageHours)
        val normalizedVel = (vel / 1.2).toFloat().coerceIn(0f, 1f)
        return ((recency * 0.72f) + (normalizedVel * 0.28f)).coerceIn(0.15f, 1f)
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
}
