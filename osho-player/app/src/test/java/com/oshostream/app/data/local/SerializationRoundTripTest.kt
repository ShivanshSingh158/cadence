package com.oshostream.app.data.local

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.SeriesDetailResult
import com.oshostream.app.data.model.SyncLine
import com.oshostream.app.data.remote.AudioTrackOption
import com.oshostream.app.data.remote.CachedExtractedStreams
import com.oshostream.app.data.remote.VideoTrackOption
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class SerializationRoundTripTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun homeRecommendations_roundTripsViaKotlinxSerialization() {
        val original = HomeRecommendations(
            timeGreeting = "Picked for your evening",
            madeForYouMixes = listOf(
                MadeForYouMix(
                    id = "mix_zen",
                    title = "Daily Mix 1 • Zen & Tao",
                    subtitle = "Tao, Zen, Buddha",
                    badge = "MADE FOR YOU",
                    seriesList = listOf(
                        DiscourseSeries(
                            slug = "zen-manifesto",
                            title = "The Zen Manifesto",
                            language = "english",
                            episodeCount = 11,
                            imageUrl = null
                        )
                    )
                )
            ),
            channelPicks = listOf(
                DiscourseSeries(
                    slug = "ytch:@ThinkSchool",
                    title = "Think School",
                    language = "english",
                    episodeCount = 0,
                    imageUrl = "https://example.com/avatar.jpg",
                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                    channelId = "@ThinkSchool",
                    channelName = "Think School"
                )
            ),
            trendingPodcasts = listOf(
                DiscourseEpisode(
                    slug = "ytv:abc123",
                    seriesSlug = "ytch:@ThinkSchool",
                    seriesTitle = "Think School",
                    title = "Sample Discourse",
                    index = 1,
                    durationText = "42:10",
                    durationMs = 2_530_000L,
                    audioUrl = "ytv:abc123",
                    imageUrl = "https://example.com/thumb.jpg",
                    sourceType = ContentSource.YOUTUBE_CHANNEL
                )
            ),
            stats = ListeningStats(totalMinutes = 120L, streakDays = 4, completedTalks = 3)
        )

        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<HomeRecommendations>(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun syncLines_roundTripCleanly() {
        val lines = listOf(SyncLine(text = "Silence speaks.", startMs = 1000L, endMs = 4500L))
        val encoded = json.encodeToString(lines)
        val decoded = json.decodeFromString<List<SyncLine>>(encoded)
        assertEquals(lines, decoded)
    }

    @Test
    fun seriesDetailResult_roundTripsCleanly() {
        val detail = SeriesDetailResult(
            series = DiscourseSeries(
                slug = "ytch:@ThinkSchool",
                title = "Think School",
                language = "English • Geopolitics",
                episodeCount = 12,
                imageUrl = "https://example.com/a.jpg",
                sourceType = ContentSource.YOUTUBE_CHANNEL,
                channelId = "@ThinkSchool",
                channelName = "Think School"
            ),
            episodes = listOf(
                DiscourseEpisode(
                    slug = "ytv:xyz987",
                    seriesSlug = "ytch:@ThinkSchool",
                    seriesTitle = "Think School",
                    title = "Case Study",
                    index = 1,
                    durationText = "24:00",
                    durationMs = 1_440_000L,
                    audioUrl = "ytv:xyz987",
                    imageUrl = "https://example.com/t.jpg",
                    sourceType = ContentSource.YOUTUBE_CHANNEL
                )
            ),
            hasMoreEpisodes = true,
            description = "Deep explainers"
        )
        val encoded = json.encodeToString(detail)
        val decoded = json.decodeFromString<SeriesDetailResult>(encoded)
        assertEquals(detail, decoded)
    }

    @Test
    fun cachedExtractedStreams_roundTripCleanly() {
        val bundle = CachedExtractedStreams(
            tracks = listOf(
                AudioTrackOption(
                    trackKey = "orig",
                    label = "Original Audio",
                    shortBadge = "ORIG",
                    languageCode = "hi",
                    isOriginal = true,
                    isAutoDubbed = false,
                    streamUrl = "https://example.com/audio.m4a",
                    mimeType = "audio/mp4",
                    codecs = "mp4a.40.2",
                    bitrateBps = 128_000,
                    initStart = 0,
                    initEnd = 700,
                    indexStart = 701,
                    indexEnd = 2400,
                    durationMs = 1_800_000L
                )
            ),
            videoTracks = listOf(
                VideoTrackOption(
                    itag = 136,
                    resolutionLabel = "720p",
                    width = 1280,
                    height = 720,
                    fps = 30,
                    bitrateBps = 1_500_000,
                    mimeType = "video/mp4",
                    codecs = "avc1.4d401f",
                    streamUrl = "https://example.com/video.mp4",
                    initStart = 0,
                    initEnd = 720,
                    indexStart = 721,
                    indexEnd = 3000,
                    durationMs = 1_800_000L
                )
            ),
            expiresAtMs = 1_900_000_000_000L
        )
        val encoded = json.encodeToString(bundle)
        val decoded = json.decodeFromString<CachedExtractedStreams>(encoded)
        assertEquals(bundle, decoded)
    }

    @Test
    fun userTasteSnapshot_roundTripsCleanly() {
        val snap = UserTasteSnapshot(
            version = 1,
            profileId = "u_work",
            profileName = "Focus Profile",
            generatedAtMs = 1_760_000_000_000L,
            hasCompletedOnboarding = true,
            onboardingLanguage = "hindi",
            onboardingThemes = listOf("vedanta_gita", "meditation_zen"),
            onboardingAttentionMs = 2_400_000L,
            hindiRatio = 0.78f,
            topThemes = mapOf("vedanta_gita" to 0.94f, "meditation_zen" to 0.72f),
            topCreators = mapOf("@acharyaprashant" to 0.89f),
            attentionGlobalMedianMs = 2_100_000L,
            attentionVideoAudioRatio = 0.45f,
            followedChannels = listOf("@AcharyaPrashant"),
            savedSeriesSlugs = listOf("zen-manifesto"),
            dislikedKeys = listOf("ytv:noisy123"),
            engagedPlaysCount = 12
        )
        val encoded = json.encodeToString(snap)
        val decoded = json.decodeFromString<UserTasteSnapshot>(encoded)
        assertEquals(snap, decoded)
    }
}
