package com.oshostream.app.data.local

import java.util.Calendar
import java.util.Random
import kotlin.math.ln

/**
 * Self-learning online personalization brain combining:
 * - Deterministic 12-hour rhythm windows (05:00-17:00 Day / 17:00-05:00 Night)
 * - Seeded Beta(alpha, beta) Thompson Sampling multi-armed bandits for explore vs exploit
 * - Real-time Watch-Video vs Audio-Background modality preference tracking
 * - Zero-hardcoding dynamic query synthesis from user searches, themes, and follows
 */
object SelfLearningBanditEngine {

    data class BanditSignalDelta(
        val alphaDelta: Float,
        val betaDelta: Float,
        val topicDelta: Float,
        val skipPenaltyDelta: Float,
        val watchVideoDeltaMs: Long,
        val audioListenDeltaMs: Long
    )

    /**
     * Returns a stable 12-hour epoch bucket shifting daily at 05:00 (Day Window) and 17:00 (Night Window).
     */
    fun windowEpoch12h(nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val dayIndex = nowMs / 86_400_000L
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val isNight = if (hour >= 17 || hour < 5) 1L else 0L
        return (dayIndex * 2L) + isNight
    }

    fun isNightWindow(nowMs: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return hour >= 17 || hour < 5
    }

    /**
     * Deterministic seeded Thompson draw from Beta(alpha, beta) keyed by (itemKey, 12h window).
     * Guarantees consistent ordering during a 12h session while balancing exploration & exploitation.
     */
    fun sampleThompsonScore(
        alpha: Float,
        beta: Float,
        itemKey: String,
        windowEpoch12h: Long
    ): Float {
        val a = alpha.coerceIn(0.5f, 40f).toDouble()
        val b = beta.coerceIn(0.5f, 40f).toDouble()
        val seed = (itemKey.hashCode().toLong() * 31L) xor (windowEpoch12h * 1_000_003L)
        val rng = Random(seed)
        val gx = sampleGamma(a, rng)
        val gy = sampleGamma(b, rng)
        val sum = gx + gy
        return if (sum > 0.0) (gx / sum).toFloat().coerceIn(0.05f, 0.99f) else 0.5f
    }

    private fun sampleGamma(shape: Double, rng: Random): Double {
        if (shape < 1.0) {
            val u = rng.nextDouble().coerceAtLeast(1e-9)
            return sampleGamma(shape + 1.0, rng) * Math.pow(u, 1.0 / shape)
        }
        val d = shape - (1.0 / 3.0)
        val c = 1.0 / kotlin.math.sqrt(9.0 * d)
        while (true) {
            var x: Double
            var v: Double
            do {
                x = rng.nextGaussian()
                v = 1.0 + c * x
            } while (v <= 0.0)
            v = v * v * v
            val u = rng.nextDouble().coerceAtLeast(1e-12)
            if (u < 1.0 - 0.0331 * (x * x) * (x * x)) return d * v
            if (ln(u) < 0.5 * x * x + d * (1.0 - v + ln(v))) return d * v
        }
    }

    /**
     * Computes Watch-Video vs Audio-Only preference ratio (0f = pure audio listener, 1f = prefers watching video).
     */
    fun computeWatchVsListenRatio(
        stats: List<CreatorBanditStatsEntity>,
        isNight: Boolean
    ): Float {
        val videoMs = stats.sumOf { it.totalWatchVideoMs.coerceAtLeast(0L) }
        val audioMs = stats.sumOf { it.totalAudioListenMs.coerceAtLeast(0L) }
        val total = videoMs + audioMs
        if (total < 180_000L) return if (isNight) 0.25f else 0.45f
        val base = (videoMs.toFloat() / total.toFloat()).coerceIn(0.05f, 0.95f)
        return if (isNight) (base * 0.80f).coerceIn(0.05f, 0.90f) else base
    }

    /**
     * Maps playback outcome into exact Bayesian alpha/beta and Watch-vs-Listen time updates.
     */
    fun computeRealTimeSignalDelta(
        listenedMs: Long,
        durationMs: Long,
        completed: Boolean,
        isVideoMode: Boolean,
        signalType: String
    ): BanditSignalDelta {
        val ratio = if (durationMs > 0L) (listenedMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
        val isInstantSkip = signalType == "SKIP_INSTANT" || (!completed && listenedMs in 1L until 10_000L)
        val isEarlySkip = signalType == "SKIP_EARLY" || (!completed && listenedMs in 10_000L until 120_000L && ratio < 0.12f)
        val isScrollIgnore = signalType == "SCROLL_IGNORE"
        val isReplay = signalType == "REPLAY_MOMENT"
        val isComplete = completed || ratio >= 0.75f

        val (alphaD, betaD, topicD, penD) = when {
            isInstantSkip -> listOf(0f, 1.5f, -0.35f, 0.45f)
            isEarlySkip -> listOf(0f, 1.0f, -0.20f, 0.25f)
            isScrollIgnore -> listOf(0f, 0.4f, -0.08f, 0.10f)
            isComplete -> listOf(2.4f, 0f, 0.65f, 0f)
            isReplay -> listOf(1.6f, 0f, 0.45f, 0f)
            listenedMs >= 600_000L -> listOf(1.2f, 0f, 0.35f, 0f)
            listenedMs >= 180_000L -> listOf(0.5f, 0f, 0.15f, 0f)
            else -> listOf(0.1f, 0f, 0.04f, 0f)
        }
        val safeListened = listenedMs.coerceAtLeast(0L)
        return BanditSignalDelta(
            alphaDelta = alphaD,
            betaDelta = betaD,
            topicDelta = topicD,
            skipPenaltyDelta = penD,
            watchVideoDeltaMs = if (isVideoMode) safeListened else 0L,
            audioListenDeltaMs = if (!isVideoMode) safeListened else 0L
        )
    }

    /**
     * Synthesizes fresh personalized discovery queries from real user searches, active 12h topic vectors,
     * and followed creators without depending on hardcoded topic query lists.
     */
    fun synthesizeDynamicDiscoveryQueries(
        searchHistory: List<SearchHistoryEntity>,
        topicVectors: List<UserTopicVectorEntity>,
        followedChannels: List<FollowedChannelEntity>,
        hindiRatio: Float,
        isNight: Boolean,
        maxQueries: Int = 6
    ): List<String> {
        val out = LinkedHashSet<String>()
        searchHistory
            .sortedByDescending { it.searchedAt }
            .map { it.queryText.trim() }
            .filter { it.length >= 3 }
            .take(2)
            .forEach { q ->
                out += if (q.contains("podcast", true) || q.contains("book", true) || q.contains("osho", true)) q
                else "$q long interview podcast"
            }

        topicVectors
            .sortedByDescending { vec ->
                val active = if (isNight) vec.nightAffinity else vec.dayAffinity
                active - (vec.skipPenalty * 0.5f)
            }
            .take(3)
            .forEach { vec ->
                val def = RecommendationScoringBrain.getThemeDef(vec.topicId)
                if (def != null) {
                    out += def.searchSeedQuery
                } else {
                    val suffix = if (hindiRatio >= 0.55f) "hindi podcast discourse" else "long form podcast lecture"
                    out += "${vec.topicId.replace('_', ' ')} $suffix"
                }
            }

        followedChannels
            .sortedByDescending { it.followedAt }
            .take(2)
            .forEach { ch ->
                if (ch.channelName.isNotBlank()) {
                    out += "${ch.channelName} conversation series"
                }
            }

        if (out.isEmpty()) {
            if (hindiRatio >= 0.50f) {
                out += "hindi philosophy history podcast interview"
                out += "hindi literature classic audiobook"
            }
            out += "philosophy science deep interview podcast"
            out += "ancient history documentary series"
        }
        return out.take(maxQueries)
    }

    suspend fun applyPlaybackSignal(
        dao: OshoDao,
        creatorKey: String,
        primaryGenreId: String,
        titleText: String,
        listenedMs: Long,
        durationMs: Long,
        completed: Boolean,
        isVideoMode: Boolean,
        signalType: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val delta = computeRealTimeSignalDelta(
            listenedMs = listenedMs,
            durationMs = durationMs,
            completed = completed,
            isVideoMode = isVideoMode,
            signalType = signalType
        )
        val normCreator = creatorKey.lowercase().trim()
        if (normCreator.isNotBlank()) {
            val existing = dao.getCreatorBanditStat(normCreator)
            val ratio = if (durationMs > 0L) (listenedMs.toFloat() / durationMs).coerceIn(0f, 1f) else (if (completed) 1f else 0.3f)
            val prevAvg = existing?.avgCompletionRatio ?: 0.5f
            val updated = CreatorBanditStatsEntity(
                creatorKey = normCreator,
                alpha = ((existing?.alpha ?: 2.0f) + delta.alphaDelta).coerceIn(0.5f, 40f),
                beta = ((existing?.beta ?: 1.0f) + delta.betaDelta).coerceIn(0.5f, 40f),
                totalWatchVideoMs = (existing?.totalWatchVideoMs ?: 0L) + delta.watchVideoDeltaMs,
                totalAudioListenMs = (existing?.totalAudioListenMs ?: 0L) + delta.audioListenDeltaMs,
                avgCompletionRatio = (prevAvg * 0.70f) + (ratio * 0.30f),
                lastInteractedAt = nowMs
            )
            runCatching { dao.upsertCreatorBanditStat(updated) }
        }

        val topicIds = buildList {
            if (primaryGenreId.isNotBlank()) add(OshoGenreTaxonomy.normalizeGenreId(primaryGenreId))
            addAll(RecommendationScoringBrain.detectThemes(titleText))
        }.filter { it.isNotBlank() }.distinct().take(4)

        val night = isNightWindow(nowMs)
        topicIds.forEach { tid ->
            val cur = dao.getUserTopicVector(tid)
            val curDay = cur?.dayAffinity ?: 0f
            val curNight = cur?.nightAffinity ?: 0f
            val newDay = if (!night) (curDay + delta.topicDelta).coerceIn(-4f, 12f) else curDay
            val newNight = if (night) (curNight + delta.topicDelta).coerceIn(-4f, 12f) else curNight
            val nextDur = if (durationMs > 300_000L && (completed || listenedMs >= 180_000L)) {
                val baseDur = cur?.preferredDurationMs ?: 1_800_000L
                ((baseDur * 0.7f) + (durationMs * 0.3f)).toLong().coerceIn(600_000L, 7_200_000L)
            } else {
                cur?.preferredDurationMs ?: 1_800_000L
            }
            runCatching {
                dao.upsertUserTopicVector(
                    UserTopicVectorEntity(
                        topicId = tid,
                        dayAffinity = newDay,
                        nightAffinity = newNight,
                        skipPenalty = ((cur?.skipPenalty ?: 0f) + delta.skipPenaltyDelta).coerceIn(0f, 10f),
                        preferredDurationMs = nextDur,
                        updatedAt = nowMs
                    )
                )
            }
        }
    }

    suspend fun applyCreatorBoostSignal(
        dao: OshoDao,
        creatorKey: String,
        alphaDelta: Float,
        betaDelta: Float = 0f,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val norm = creatorKey.lowercase().trim()
        if (norm.isBlank()) return
        val existing = dao.getCreatorBanditStat(norm)
        runCatching {
            dao.upsertCreatorBanditStat(
                CreatorBanditStatsEntity(
                    creatorKey = norm,
                    alpha = ((existing?.alpha ?: 2.0f) + alphaDelta).coerceIn(0.5f, 40f),
                    beta = ((existing?.beta ?: 1.0f) + betaDelta).coerceIn(0.5f, 40f),
                    totalWatchVideoMs = existing?.totalWatchVideoMs ?: 0L,
                    totalAudioListenMs = existing?.totalAudioListenMs ?: 0L,
                    avgCompletionRatio = existing?.avgCompletionRatio ?: 0.5f,
                    lastInteractedAt = nowMs
                )
            )
        }
    }
}
