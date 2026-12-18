package com.oshostream.app

import com.oshostream.app.data.local.ChannelRole
import com.oshostream.app.data.local.DiscoveryCandidateRepository
import com.oshostream.app.data.local.DiscoveryHomeBundleDto
import com.oshostream.app.data.local.HomeScoringRanker
import com.oshostream.app.data.local.ListeningEventEntity
import com.oshostream.app.data.local.RecommendationEngine
import com.oshostream.app.data.local.RecommendationScoringBrain
import com.oshostream.app.data.local.SpokenContentPurityGate
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.remote.AudioTrackOption
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.data.remote.YouTubeStreamResolver
import com.oshostream.app.ui.util.DisplayMetaFormatter
import com.oshostream.app.ui.util.formatSmartEpisodeDate
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeModeSeparationTest {

  @Test
  fun discourseGate_acceptsOshoAndContemplativeTalks_andRejectsPodcastsBooksAndJargon() {
    val oshoArchive =
      DiscourseEpisode(
        slug = "sambhog-se-samadhi-1",
        seriesSlug = "sambhog-se-samadhi",
        seriesTitle = "Sambhog Se Samadhi Ki Aur",
        title = "Chapter 1: Inner Transformation",
        index = 1,
        durationText = "58:00",
        durationMs = 3_480_000L,
        audioUrl = "https://example.com/1.mp3",
        imageUrl = null,
        sourceType = ContentSource.OSHO_WORLD,
      )
    assertTrue(SpokenContentPurityGate.isCleanDiscourseEpisode(oshoArchive))

    val oshoYtHindi =
      DiscourseEpisode(
        slug = "ytv:oshohindi01",
        seriesSlug = "ytch:@OSHOHindi",
        seriesTitle = "OSHO Hindi",
        title = "Osho Pravachan — Dhyan Aur Maun Ka Rahasya",
        index = 1,
        durationText = "42:10",
        durationMs = 2_530_000L,
        audioUrl = "ytv:oshohindi01",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_VIDEO,
        creatorHandle = "@OSHOHindi",
      )
    assertTrue(SpokenContentPurityGate.isCleanDiscourseEpisode(oshoYtHindi, ChannelRole.DISCOURSE))

    val podcasterEpisode =
      DiscourseEpisode(
        slug = "ytv:pod01",
        seriesSlug = "ytch:@DwarkeshPatel",
        seriesTitle = "Dwarkesh Podcast",
        title = "AI Scaling Laws & Compute Clusters Podcast Episode",
        index = 1,
        durationText = "1:45:00",
        durationMs = 6_300_000L,
        audioUrl = "ytv:pod01",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        creatorHandle = "@DwarkeshPatel",
      )
    assertFalse(
      SpokenContentPurityGate.isCleanDiscourseEpisode(podcasterEpisode, ChannelRole.PODCASTER)
    )

    val audiobook =
      DiscourseEpisode(
        slug = "ytv:book01",
        seriesSlug = "ytch:@GreatestAudioBooks",
        seriesTitle = "Greatest AudioBooks",
        title = "Crime and Punishment — Fyodor Dostoevsky Complete Unabridged Audiobook",
        index = 1,
        durationText = "10:00:00",
        durationMs = 36_000_000L,
        audioUrl = "ytv:book01",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        creatorHandle = "@GreatestAudioBooks",
      )
    assertFalse(SpokenContentPurityGate.isCleanDiscourseEpisode(audiobook, ChannelRole.AUDIOBOOK))

    val horoscopeSpam =
      DiscourseEpisode(
        slug = "ytv:spam01",
        seriesSlug = "ytch:@astro",
        seriesTitle = "Astro Tak",
        title = "Aaj Ka Rashifal Kundli Prediction 2026",
        index = 1,
        durationText = "20:00",
        durationMs = 1_200_000L,
        audioUrl = "ytv:spam01",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_VIDEO,
      )
    assertFalse(SpokenContentPurityGate.isCleanDiscourseEpisode(horoscopeSpam))
  }

  @Test
  fun podcastGate_keepsPodcastersPure_andRejectsBooksAndOshoDiscourses() {
    assertEquals(ChannelRole.PODCASTER, YouTubeSpokenClient.channelRoleForHandle("@Dostcast"))
    assertEquals(ChannelRole.PODCASTER, YouTubeSpokenClient.channelRoleForHandle("@TheLallantop"))
    assertEquals(ChannelRole.PODCASTER, YouTubeSpokenClient.channelRoleForHandle("@DwarkeshPatel"))
    assertEquals(ChannelRole.DISCOURSE, YouTubeSpokenClient.channelRoleForHandle("@OSHOHindi"))
    assertEquals(
      ChannelRole.AUDIOBOOK,
      YouTubeSpokenClient.channelRoleForHandle("@LibriVoxAudiobooks"),
    )

    val dostcastShow =
      DiscourseSeries(
        slug = "ytch:@Dostcast",
        title = "Dostcast",
        language = "Hindi • Conversations",
        episodeCount = 0,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@Dostcast",
        channelName = "Dostcast",
      )
    assertTrue(SpokenContentPurityGate.isStrictPodcastChannel(dostcastShow, ChannelRole.PODCASTER))

    val audiobookCh =
      DiscourseSeries(
        slug = "ytch:@GreatestAudioBooks",
        title = "Greatest AudioBooks",
        language = "English • Unabridged classic literature",
        episodeCount = 0,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@GreatestAudioBooks",
        channelName = "Greatest AudioBooks",
      )
    assertFalse(SpokenContentPurityGate.isStrictPodcastChannel(audiobookCh, ChannelRole.AUDIOBOOK))

    val oshoCh =
      DiscourseSeries(
        slug = "ytch:@OSHOInternational",
        title = "OSHO International",
        language = "English • Meditation talks",
        episodeCount = 0,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@OSHOInternational",
        channelName = "OSHO International",
      )
    assertFalse(SpokenContentPurityGate.isStrictPodcastChannel(oshoCh, ChannelRole.DISCOURSE))

    val freshHindiPod =
      DiscourseEpisode(
        slug = "ytv:dostnew01",
        seriesSlug = "ytch:@Dostcast",
        seriesTitle = "Dostcast",
        title = "India Geopolitics, History & Literature Deep Conversation Podcast",
        index = 1,
        durationText = "1:18:00",
        durationMs = 4_680_000L,
        audioUrl = "ytv:dostnew01",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        publishedDate = "2026-12-12",
        creatorHandle = "@Dostcast",
      )
    assertTrue(SpokenContentPurityGate.isStrictPodcastEpisode(freshHindiPod, ChannelRole.PODCASTER))

    val disguisedBook =
      DiscourseEpisode(
        slug = "ytv:godaan01",
        seriesSlug = "ytch:@hindibooks",
        seriesTitle = "Hindi Sahitya Audio",
        title = "Godaan — Munshi Premchand Full Audiobook Hindi",
        index = 1,
        durationText = "8:20:00",
        durationMs = 30_000_000L,
        audioUrl = "ytv:godaan01",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
      )
    assertFalse(SpokenContentPurityGate.isStrictPodcastEpisode(disguisedBook))
  }

  @Test
  fun recencyParser_ranksNewVideosHigherThanOldVideos() {
    val today = LocalDate.of(2026, 12, 13)
    val todayScore = SpokenContentPurityGate.computeRecencyScore("2026-12-13", today)
    val twoDaysScore = SpokenContentPurityGate.computeRecencyScore("2 days ago", today)
    val twoWeeksScore = SpokenContentPurityGate.computeRecencyScore("2026-11-25", today)
    val oldScore = SpokenContentPurityGate.computeRecencyScore("2024-03-10", today)

    assertTrue(todayScore > twoDaysScore)
    assertTrue(twoDaysScore > twoWeeksScore)
    assertTrue(twoWeeksScore > oldScore)
    assertEquals("Today", SpokenContentPurityGate.formatRelativeFreshness("2026-12-13", today))
    assertEquals("2d ago", SpokenContentPurityGate.formatRelativeFreshness("2026-12-11", today))
  }

  @Test
  fun bookGate_acceptsBooksAndPlaylists_andRejectsPodcastsAndOsho() {
    val curatedBook = YouTubeSpokenClient.curatedAudiobooksForLanguage("hindi").first()
    assertTrue(SpokenContentPurityGate.isStrictAudiobookSeries(curatedBook))

    val oshoSeries =
      DiscourseSeries(
        slug = "tao-upanishad",
        title = "Tao Upanishad",
        language = "hindi",
        episodeCount = 24,
        imageUrl = null,
        sourceType = ContentSource.OSHO_WORLD,
      )
    assertFalse(SpokenContentPurityGate.isStrictAudiobookSeries(oshoSeries))

    val podChannel =
      DiscourseSeries(
        slug = "ytch:@lexfridman",
        title = "Lex Fridman Podcast",
        language = "English • Science conversations",
        episodeCount = 0,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@lexfridman",
        channelName = "Lex Fridman Podcast",
      )
    assertFalse(SpokenContentPurityGate.isStrictAudiobookSeries(podChannel, ChannelRole.PODCASTER))

    val bookPlaylist =
      DiscourseSeries(
        slug = "ytp:PLbook123",
        title = "Crime and Punishment — Complete Unabridged Audiobook Chapters",
        language = "series",
        episodeCount = 12,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_PLAYLIST,
      )
    assertTrue(SpokenContentPurityGate.isStrictAudiobookSeries(bookPlaylist))
  }

  @Test
  fun preferenceScoring_surfacesPreferredHindiAndPhilosophyItemsFirst() {
    val now = 1_765_000_000_000L
    val profile =
      RecommendationScoringBrain.buildInterestProfile(
        events =
          listOf(
            ListeningEventEntity(
              episodeSlug = "ytv:hi_phil",
              seriesSlug = "ytch:@SyllabuswithRohit",
              creatorKey = "syllabus with rohit",
              language = "hindi",
              hourOfDay = 20,
              durationMs = 3_600_000L,
              listenedMs = 3_400_000L,
              completed = true,
              recordedAt = now - 600_000L,
            )
          ),
        progressList = emptyList(),
        bookmarks = emptyList(),
        savedSeries = emptyList(),
        followedChannels = emptyList(),
        searchHistory = emptyList(),
        dislikedKeys = emptySet(),
        allSeriesLookup = emptyMap(),
        timeBucket = 3,
        nowMs = now,
        onboardingLanguage = "hindi",
        onboardingThemes = setOf("western_philosophy", "indian_history"),
      )
    val hiCandidate =
      DiscourseSeries(
        slug = "yts:hindi:godaan_hi",
        title = "Godaan — Munshi Premchand Hindi Philosophy & Literature",
        language = "Hindi • Unabridged",
        episodeCount = 1,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_VIDEO,
        channelName = "Munshi Premchand",
      )
    val unrelatedCandidate =
      DiscourseSeries(
        slug = "ytv:random_en",
        title = "Sleep Health Protocol Basics",
        language = "English",
        episodeCount = 1,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_VIDEO,
        channelName = "Unknown Host",
      )
    val ranked =
      RecommendationScoringBrain.rankWithStickyAndMmr(
        candidates = listOf(unrelatedCandidate, hiCandidate),
        impressionsByKey = emptyMap(),
        engagedKeys = emptySet(),
        dislikedKeys = emptySet(),
        profile = profile,
        refreshNonce = 0,
        maxResults = 2,
        itemKey = { it.slug },
        creatorKey = { it.channelName ?: it.title },
        textForThemes = { "${it.title} ${it.language}" },
        relatedLift = { 0.5f },
        freshness = { 0.6f },
        languageFit = { b ->
          val isHindi = b.language.contains("hindi", true) || b.slug.startsWith("yts:hindi:")
          if (isHindi) profile.hindiRatio else (1f - profile.hindiRatio)
        },
      )
    assertEquals(hiCandidate.slug, ranked.first().slug)
  }

  @Test
  fun curatedChannels_allHaveValid24CharUcIds_andUulfSwapWorks() {
    assertTrue(YouTubeSpokenClient.CURATED_CHANNELS.isNotEmpty())
    YouTubeSpokenClient.CURATED_CHANNELS.forEach { ch ->
      assertTrue(
        "Missing UC ID for ${ch.channelHandleOrId}",
        ch.channelId.startsWith("UC") && ch.channelId.length == 24,
      )
      assertEquals(ch.channelId, YouTubeSpokenClient.resolveCuratedUcId(ch.channelHandleOrId))
    }
    assertEquals(
      "UULFXl4i9dYBrFOabk0xGmbkRA",
      YouTubeSpokenClient.uulfPlaylistIdForUcId("UCXl4i9dYBrFOabk0xGmbkRA"),
    )
  }

  @Test
  fun uulfAtomParser_extractsPublishedDateAndViewStatistics() {
    val sampleXml =
      """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/">
              <title>Dwarkesh Podcast</title>
              <entry>
                <yt:videoId>dQw4w9WgXcQ</yt:videoId>
                <title>Richard Sutton on Intelligence Podcast</title>
                <published>2026-12-12T15:30:00+00:00</published>
                <media:group>
                  <media:description>Deep conversation about reinforcement learning.</media:description>
                  <media:community>
                    <media:statistics views="142500"/>
                  </media:community>
                </media:group>
              </entry>
            </feed>
        """
        .trimIndent()
    val client = YouTubeSpokenClient(OkHttpClient())
    val parsed =
      client.parseYoutubeAtomXml(
        xmlText = sampleXml,
        handle = "@DwarkeshPatel",
        fallbackChannelTitle = "Dwarkesh Podcast",
        avatarUrl = null,
      )
    assertEquals(1, parsed.size)
    assertEquals("ytv:dQw4w9WgXcQ", parsed[0].slug)
    assertEquals(142_500L, parsed[0].viewCount)
    assertEquals("2026-12-12T15:30:00+00:00", parsed[0].publishedDate)
  }

  @Test
  fun velocityScore_rewardsFreshPopularEpisodes_andExplainedBookSpamIsRejected() {
    val vNew = SpokenContentPurityGate.computeVelocityScore(views = 120_000L, ageHours = 12L)
    val vOld = SpokenContentPurityGate.computeVelocityScore(views = 500_000L, ageHours = 720L)
    assertTrue("Expected fresh high-velocity ($vNew) > stale viral ($vOld)", vNew > vOld)

    assertEquals(
      0f,
      SpokenContentPurityGate.scoreBookAuthenticity(
        "Crime and Punishment Book Explained in 10 Minutes"
      ),
      0.001f,
    )
  }

  @Test
  fun roomPoolCacheKeysAndTtls_matchPhase2Specs() {
    assertEquals("podcasts_fresh", RecommendationEngine.poolCacheKey("channels"))
    assertEquals("discourses", RecommendationEngine.poolCacheKey("osho"))
    assertEquals("books", RecommendationEngine.poolCacheKey("audiobooks"))
    assertEquals("for_you", RecommendationEngine.poolCacheKey("all"))

    assertEquals(
      RecommendationEngine.TTL_PODCASTS_FRESH_MS,
      RecommendationEngine.poolTtlMs("channels"),
    )
    assertEquals(
      RecommendationEngine.TTL_DISCOURSES_AND_BOOKS_MS,
      RecommendationEngine.poolTtlMs("osho"),
    )
    assertEquals(
      RecommendationEngine.TTL_DISCOURSES_AND_BOOKS_MS,
      RecommendationEngine.poolTtlMs("audiobooks"),
    )
  }

  @Test
  fun displayMetaFormatter_sanitizesTitlesAndFormatsCleanTokensWithoutJargon() {
    val cleaned =
      DisplayMetaFormatter.sanitizeTitle(
        "Man's Search for Meaning [Full Audiobook] | Viktor Frankl #philosophy #books"
      )
    assertEquals("Man's Search for Meaning", cleaned)
    assertEquals(
      "",
      DisplayMetaFormatter.stripInternalJargon("Real Book • Tier 0 • Audited Podcast • New Match"),
    )

    val podMeta =
      DisplayMetaFormatter.formatPodcastMeta(
        creator = "Dwarkesh Patel",
        publishedDate = "2026-12-11",
        durationText = "",
        durationMs = 5_040_000L,
        viewCount = 142_500L,
        isTrending = true,
      )
    assertTrue(podMeta.contains("Dwarkesh Patel"))
    assertTrue(podMeta.contains("142K views"))
    assertTrue(podMeta.contains("1h 24m"))

    val nonTrendingMeta =
      DisplayMetaFormatter.formatPodcastMeta(
        creator = "Dwarkesh Patel",
        publishedDate = "2026-12-11",
        durationMs = 5_040_000L,
        viewCount = 142_500L,
        isTrending = false,
      )
    assertFalse(nonTrendingMeta.contains("views"))

    assertEquals(
      "Viktor Frankl  •  4h 40m",
      DisplayMetaFormatter.formatBookMeta("Viktor Frankl", durationMs = 16_800_000L),
    )
    assertEquals(
      "91 parts  •  Hindi",
      DisplayMetaFormatter.formatDiscourseMeta(
        "Osho",
        episodeCount = 91,
        language = "hindi",
        isSeries = true,
      ),
    )
  }

  @Test
  fun discoveryV2Bundle_deserializesCorrectly_andEnforces12HourStalenessBound() {
    val raw =
      """
            {
              "schema_version": 2,
              "generated_at": "2026-12-13T10:00:00Z",
              "embedding_model": "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2",
              "podcasts_fresh": [
                {
                  "slug": "ytv:abc123",
                  "video_id": "abc123",
                  "series_slug": "ytch:@DwarkeshPatel",
                  "series_title": "Dwarkesh Podcast",
                  "role": "PODCASTER",
                  "language": "english",
                  "title": "AI Scaling Laws",
                  "published_at": "2026-12-12T10:00:00Z",
                  "view_count": 150000,
                  "duration_ms": 5040000,
                  "thumbnail_url": "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
                  "creator_handle": "@DwarkeshPatel",
                  "velocity_score": 0.91,
                  "is_hero_eligible": true
                }
              ],
              "trending_podcasts": [],
              "youtube_discourses": [],
              "audiobooks": [],
              "channels": [],
              "discourse_channels": [],
              "similar_by_slug": {
                "ytch:@nikhil.kamath": ["ytch:@DwarkeshPatel", "ytch:@lexfridman"]
              }
            }
        """
        .trimIndent()
    val dto =
      Json {
          ignoreUnknownKeys = true
          coerceInputValues = true
        }
        .decodeFromString<DiscoveryHomeBundleDto>(raw)
    assertEquals(2, dto.schemaVersion)
    assertEquals("sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2", dto.embeddingModel)
    assertEquals(1, dto.podcastsFresh.size)
    assertEquals("ytv:abc123", dto.podcastsFresh.first().slug)
    assertEquals(
      listOf("ytch:@DwarkeshPatel", "ytch:@lexfridman"),
      dto.similarBySlug["ytch:@nikhil.kamath"],
    )

    val repo = DiscoveryCandidateRepository(httpClient = OkHttpClient())
    val baseMs = Instant.parse("2026-12-13T10:00:00Z").toEpochMilli()
    assertFalse(repo.isGeneratedAtExpired("2026-12-13T10:00:00Z", baseMs + 4L * 3_600_000L))
    assertTrue(repo.isGeneratedAtExpired("2026-12-13T10:00:00Z", baseMs + 13L * 3_600_000L))
  }

  @Test
  fun homeScoringRanker_relatedSeriesUsesPrecomputedVectors_whileBlockingCrossDomainBleed() {
    val nikhil =
      DiscourseSeries(
        slug = "ytch:@nikhil.kamath",
        title = "WTF is with Nikhil Kamath",
        imageUrl = "https://img/nikhil.jpg",
        language = "english",
        episodeCount = 25,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@nikhil.kamath",
        channelName = "Nikhil Kamath",
      )
    val dostcast =
      DiscourseSeries(
        slug = "ytch:@Dostcast",
        title = "Dostcast",
        imageUrl = "https://img/dostcast.jpg",
        language = "hindi",
        episodeCount = 40,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@Dostcast",
        channelName = "Dostcast",
      )
    val dwarkesh =
      DiscourseSeries(
        slug = "ytch:@DwarkeshPatel",
        title = "Dwarkesh Podcast",
        imageUrl = "https://img/dwarkesh.jpg",
        language = "english",
        episodeCount = 30,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@DwarkeshPatel",
        channelName = "Dwarkesh Patel",
      )
    val oshoBleed =
      DiscourseSeries(
        slug = "ytch:@OSHOHindi",
        title = "Osho Discourse on Life and Wisdom",
        imageUrl = "https://img/osho.jpg",
        language = "hindi",
        episodeCount = 80,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        channelId = "@OSHOHindi",
        channelName = "OSHO Hindi",
      )

    val resolved =
      HomeScoringRanker.resolveRelatedSeries(
        seed = nikhil,
        precomputedSlugs = listOf("ytch:@OSHOHindi", "ytch:@Dostcast"),
        candidatePools = listOf(nikhil, dwarkesh, dostcast, oshoBleed),
        limit = 10,
      )
    assertFalse(resolved.any { it.slug == "ytch:@OSHOHindi" })
    assertEquals("ytch:@Dostcast", resolved.first().slug)
    assertTrue(resolved.any { it.slug == "ytch:@DwarkeshPatel" })
  }

  @Test
  fun homeScoringRanker_and_streamResolver_scoreVelocityAndPrioritizeOriginalTracks() {
    val freshViral = HomeScoringRanker.blendedPodcastFreshness("2026-12-12", 500_000L)
    val olderLow = HomeScoringRanker.blendedPodcastFreshness("2025-01-01", 200L)
    assertTrue(freshViral > olderLow)

    val dubbed =
      AudioTrackOption(
        trackKey = "hi_dub",
        label = "Hindi (AI Dubbed)",
        shortBadge = "HI · AI",
        languageCode = "hi",
        isOriginal = false,
        isAutoDubbed = true,
        streamUrl = "https://example.com/dub.m4a",
        mimeType = "audio/mp4",
        codecs = "mp4a.40.2",
        bitrateBps = 256_000,
      )
    val original =
      AudioTrackOption(
        trackKey = "orig",
        label = "Original Audio",
        shortBadge = "ORIG",
        languageCode = "orig",
        isOriginal = true,
        isAutoDubbed = false,
        streamUrl = "https://example.com/orig.m4a",
        mimeType = "audio/mp4",
        codecs = "mp4a.40.2",
        bitrateBps = 128_000,
      )
    val ordered = YouTubeStreamResolver.prioritizeOriginalAudioTracks(listOf(dubbed, original))
    assertEquals("orig", ordered.first().trackKey)
  }

  @Test
  fun dailyNewsAndCelebrityNoise_areBlockedFromFeaturedAndPodcasts_evenFromMixedCuratedOutlets() {
    val concertNews =
      DiscourseEpisode(
        slug = "ytv:concert01",
        seriesSlug = "ytch:@TheLallantop",
        seriesTitle = "The Lallantop",
        title =
          "Guru Randhawa Delhi Concert में Singer Pawan Singh की सरप्राइज़ एंट्री, फिर जो हुआ...",
        index = 1,
        durationText = "",
        durationMs = 0L,
        audioUrl = "ytv:concert01",
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        publishedDate = "2026-12-13T13:15:13+00:00",
        creatorHandle = "@TheLallantop",
      )
    assertFalse(SpokenContentPurityGate.isStrictPodcastEpisode(concertNews, ChannelRole.PODCASTER))
    assertTrue(SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(concertNews.title))
  }

  @Test
  fun isoTimestampAndUulfVideosFeedTitle_resolveCleanlyWithoutRawStrings() {
    val formattedDate = formatSmartEpisodeDate("2025-11-03T13:15:13+00:00", currentYear = 2026)
    assertFalse(formattedDate.contains("T13:15"))
    assertEquals("3 Nov 2025", formattedDate)

    val uulfXml =
      """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/">
              <title>Videos</title>
              <entry>
                <yt:videoId>dQw4w9WgXcQ</yt:videoId>
                <title>Dwarkesh Interview on Scaling</title>
                <author><name>Dwarkesh Patel</name></author>
                <published>2026-12-11T15:30:00+00:00</published>
              </entry>
            </feed>
        """
        .trimIndent()
    val yt = YouTubeSpokenClient(OkHttpClient())
    val eps = yt.parseYoutubeAtomXml(uulfXml, "@DwarkeshPatel", "Dwarkesh Podcast", null)
    assertEquals(1, eps.size)
    assertEquals("Dwarkesh Patel", eps.first().seriesTitle)
  }

  @Test
  fun nonHardcodedChannelShowsAndSearchQueries_passShowAndSearchGates() {
    val frenchRevShow =
      DiscourseSeries(
        slug = "ytp:PL_frenchrev01",
        title = "French Revolution | Complete World History Series",
        language = "hindi",
        episodeCount = 12,
        imageUrl = "https://img/rev.jpg",
        sourceType = ContentSource.YOUTUBE_PLAYLIST,
        channelId = "@Khabargaon",
        channelName = "Khabargaon",
      )
    assertTrue(SpokenContentPurityGate.isStrictSpokenShowPlaylist(frenchRevShow))

    val alifLailaShow =
      DiscourseSeries(
        slug = "ytp:PL_aliflaila01",
        title = "Alif Laila",
        language = "hindi",
        episodeCount = 8,
        imageUrl = "https://img/alif.jpg",
        sourceType = ContentSource.YOUTUBE_PLAYLIST,
        channelId = "@Khabargaon",
        channelName = "Khabargaon",
      )
    assertTrue(SpokenContentPurityGate.isStrictSpokenShowPlaylist(alifLailaShow))

    val rajdootSearch =
      SpokenContentPurityGate.evaluateTrack(
        title = "Rajdoot Political Thriller Episode",
        uploader = "Regional Storyteller",
        durationMs = 1_500_000L,
        isSearchOrShowContext = true,
      )
    assertTrue(rajdootSearch.isClean)
  }

  @Test
  fun formatSmartEpisodeDate_handlesAllDateFormatsForSameAndPastYears() {
    val curYear = LocalDate.now().year
    assertEquals(
      "20 Nov",
      com.oshostream.app.ui.util.formatSmartEpisodeDate("$curYear-11-20", currentYear = curYear),
    )
    assertEquals(
      "20 Dec 2025",
      com.oshostream.app.ui.util.formatSmartEpisodeDate("2025-12-20T10:15:00Z", currentYear = 2026),
    )
    assertEquals(
      "20 Nov",
      com.oshostream.app.ui.util.formatSmartEpisodeDate(
        "Premiered Nov 20, $curYear",
        currentYear = curYear,
      ),
    )
    assertTrue(
      com.oshostream.app.ui.util
        .formatSmartEpisodeDate("2 weeks ago", currentYear = curYear)
        .isNotBlank()
    )
  }

  @Test
  fun deHardcodedBootstrapChannels_excludeSansadTvAndRejectNewsCrimeAndMovieReviews() {
    val handles = YouTubeSpokenClient.CURATED_CHANNELS.map { it.channelHandleOrId.lowercase() }
    assertTrue(YouTubeSpokenClient.CURATED_CHANNELS.size <= 14)
    assertFalse(handles.contains("@sansadtv"))
    assertFalse(handles.contains("@thelallantop"))

    val sansadEp =
      DiscourseEpisode(
        slug = "ytv:sansad01",
        seriesSlug = "ytch:@SansadTV",
        seriesTitle = "Sansad TV",
        title = "DEEP INSIDE: The Four IAS IPS IFOS Explained",
        index = 1,
        durationText = "1h 12m",
        durationMs = 4_320_000L,
        audioUrl = "ytv:sansad01",
        imageUrl = "https://img/sansad.jpg",
        sourceType = ContentSource.YOUTUBE_CHANNEL,
        creatorHandle = "@SansadTV",
      )
    assertFalse(SpokenContentPurityGate.isStrictPodcastEpisode(sansadEp, ChannelRole.PODCASTER))

    assertTrue(
      SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(
        "Shocking Crime Cases: DNA, Fingerprints & Blood"
      )
    )
    assertTrue(
      SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(
        "Ramayana Honest Movie Review vs Real Ramayan"
      )
    )
    assertTrue(
      SpokenContentPurityGate.isDailyNewsOrCelebrityNoise("Bitcoin Crash: Quantum Breakdown")
    )
    assertFalse(
      SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(
        "Secret Hindu Books: Vedas, Upanishads, and Puranas"
      )
    )
  }

  @Test
  fun canonicalBookKey_deduplicatesSameBookAcrossScriptsAndUploaders() {
    val k1 = DisplayMetaFormatter.canonicalBookKey("Godaan — Munshi Premchand (Hindi)")
    val k2 = DisplayMetaFormatter.canonicalBookKey("Godaan by Premchand Full Hindi Audiobook Ep 1")
    val k3 = DisplayMetaFormatter.canonicalBookKey("गोदान | प्रेमचंद संपूर्ण ऑडियोबुक")
    assertEquals(k1, k2)
    assertEquals(k1, k3)

    val e1 = DisplayMetaFormatter.canonicalBookKey("1984 by George Orwell - Full Hindi Audiobook")
    val e2 = DisplayMetaFormatter.canonicalBookKey("1984 (Unabridged Classic)")
    assertEquals(e1, e2)

    val ep1 = DisplayMetaFormatter.canonicalBookKey("Mahabharata Episode 1: Birth of Bhishma")
    val ep2 = DisplayMetaFormatter.canonicalBookKey("Mahabharata Episode 14 - The Contest")
    assertEquals(ep1, ep2)
  }

  @Test
  fun cleanYouTubeAudiobookCandidate_acceptsRealLongFormNovelsAndRejectsSummaries() {
    val hindiNovel =
      DiscourseSeries(
        slug = "ytv:gunahon01",
        title = "Gunahon Ka Devta by Dharmveer Bharati Full Hindi Audiobook",
        language = "4h 12m",
        episodeCount = 1,
        imageUrl = "https://i.ytimg.com/vi/gunahon01/mqdefault.jpg",
        sourceType = ContentSource.YOUTUBE_VIDEO,
        channelName = "Hindi Literature Voice",
      )
    assertTrue(SpokenContentPurityGate.isCleanYouTubeAudiobookCandidate(hindiNovel))
    assertTrue(SpokenContentPurityGate.isStrictAudiobookSeries(hindiNovel))

    val summaryJunk =
      DiscourseSeries(
        slug = "ytv:sum01",
        title = "Godaan Book Summary in 10 Minutes Hindi",
        language = "10m",
        episodeCount = 1,
        imageUrl = null,
        sourceType = ContentSource.YOUTUBE_VIDEO,
        channelName = "Quick Book Notes",
      )
    assertFalse(SpokenContentPurityGate.isCleanYouTubeAudiobookCandidate(summaryJunk))
    assertFalse(SpokenContentPurityGate.isStrictAudiobookSeries(summaryJunk))
  }

  @Test
  fun canonicalChannelKey_deduplicatesHandlesUcIdsAndTitles() {
    val dostHandle = YouTubeSpokenClient.canonicalChannelKey("@Dostcast", "Dostcast")
    val dostUc = YouTubeSpokenClient.canonicalChannelKey("UCpeRzRS1b1NvY4og1huE7jw", "Dostcast")
    val dostRss = YouTubeSpokenClient.canonicalChannelKey("rss:dostcast", "Dostcast")
    assertEquals(dostHandle, dostUc)
    assertEquals(dostHandle, dostRss)

    val restHandle =
      YouTubeSpokenClient.canonicalChannelKey("@restishistorypod", "The Rest Is History")
    val restUc =
      YouTubeSpokenClient.canonicalChannelKey("UCUYK0BJZF3yNb2fw1EdAXUQ", "The Rest Is History")
    assertEquals(restHandle, restUc)
  }

  @Test
  fun followedCreatorBypass_allowsFollowedChannelAndSeries_whileFilteringUnfollowedColdSlop() {
    val shortFollowedEp =
      DiscourseEpisode(
        slug = "ytv:followedShort1",
        seriesSlug = "ytp:PLRajdoot552",
        seriesTitle = "Khabargaon",
        title = "Quick 3m Episode Update",
        index = 1,
        durationText = "3:15",
        durationMs = 195_000L,
        audioUrl = "ytv:followedShort1",
        imageUrl = "https://i.ytimg.com/vi/followedShort1/mqdefault.jpg",
        sourceType = ContentSource.YOUTUBE_VIDEO,
        creatorHandle = "@Khabargaon",
      )
    val coldShortNews =
      DiscourseEpisode(
        slug = "ytv:coldNews99",
        seriesSlug = "ytch:@RandomNewsTV",
        seriesTitle = "Breaking News TV",
        title = "LIVE Breaking Updates Today",
        index = 1,
        durationText = "3:15",
        durationMs = 195_000L,
        audioUrl = "ytv:coldNews99",
        imageUrl = "https://i.ytimg.com/vi/coldNews99/mqdefault.jpg",
        sourceType = ContentSource.YOUTUBE_VIDEO,
        creatorHandle = "@RandomNewsTV",
      )
    val savedSlugs = setOf("ytp:PLRajdoot552")
    val followedChannelIds = setOf("@Khabargaon")
    fun isFollowed(ep: DiscourseEpisode): Boolean {
      val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
      return ep.seriesSlug in savedSlugs || followedChannelIds.any { it.equals(cid, true) }
    }
    assertTrue(isFollowed(shortFollowedEp))
    assertFalse(isFollowed(coldShortNews))
    assertFalse(
      SpokenContentPurityGate.isStrictPodcastEpisode(coldShortNews, ChannelRole.PODCASTER)
    )
    assertTrue(
      SpokenContentPurityGate.isHardExcludedNewsOutlet(
        "ytch:@NBCNews",
        "NBC Nightly News with Tom Llamas",
      )
    )
    assertTrue(
      SpokenContentPurityGate.isDailyNewsOrCelebrityNoise("NBC Nightly News Full Episode - Dec 17")
    )
  }

  @Test
  fun listenLaterRetention_keepsStartedUnfinishedTracks_andExcludesCompletedOnly() {
    val tracks =
      listOf(
        com.oshostream.app.data.local.PlaylistTrackEntity(
          playlistId = "listen_later",
          episodeSlug = "ytv:started123",
          seriesSlug = "ytch:@Dostcast",
          seriesTitle = "Dostcast",
          episodeTitle = "Started Episode",
          durationText = "45:00",
          durationMs = 2_700_000L,
          audioUrl = "ytv:started123",
          imageUrl = null,
          language = "hindi",
        ),
        com.oshostream.app.data.local.PlaylistTrackEntity(
          playlistId = "listen_later",
          episodeSlug = "ytv:done456",
          seriesSlug = "ytch:@Dostcast",
          seriesTitle = "Dostcast",
          episodeTitle = "Completed Episode",
          durationText = "45:00",
          durationMs = 2_700_000L,
          audioUrl = "ytv:done456",
          imageUrl = null,
          language = "hindi",
        ),
      )
    val progress =
      listOf(
        com.oshostream.app.data.local.PlaybackProgressEntity(
          episodeSlug = "ytv:started123",
          seriesSlug = "ytch:@Dostcast",
          seriesTitle = "Dostcast",
          episodeTitle = "Started Episode",
          imageUrl = null,
          positionMs = 45_000L,
          durationMs = 2_700_000L,
          audioUrl = "ytv:started123",
          isCompleted = false,
        ),
        com.oshostream.app.data.local.PlaybackProgressEntity(
          episodeSlug = "ytv:done456",
          seriesSlug = "ytch:@Dostcast",
          seriesTitle = "Dostcast",
          episodeTitle = "Completed Episode",
          imageUrl = null,
          positionMs = 2_650_000L,
          durationMs = 2_700_000L,
          audioUrl = "ytv:done456",
          isCompleted = true,
        ),
      )
    val completedIds =
      progress
        .filter { p ->
          p.isCompleted || (p.durationMs > 0L && p.positionMs >= (p.durationMs * 0.94).toLong())
        }
        .map { it.episodeSlug }
        .toSet()
    val retained = tracks.filter { it.episodeSlug !in completedIds }
    assertEquals(1, retained.size)
    assertEquals("ytv:started123", retained.first().episodeSlug)
  }
}
