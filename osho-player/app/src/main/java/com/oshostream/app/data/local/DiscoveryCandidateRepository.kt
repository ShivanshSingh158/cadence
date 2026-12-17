package com.oshostream.app.data.local

import com.oshostream.app.BuildConfig
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.ui.util.DisplayMetaFormatter
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
data class DiscoveryBundleEpisodeDto(
  val slug: String = "",
  @SerialName("video_id") val videoId: String = "",
  @SerialName("series_slug") val seriesSlug: String = "",
  @SerialName("series_title") val seriesTitle: String = "",
  val role: String = "PODCASTER",
  val language: String = "english",
  val title: String = "",
  @SerialName("published_at") val publishedAt: String = "",
  val description: String = "",
  @SerialName("view_count") val viewCount: Long = 0L,
  @SerialName("duration_ms") val durationMs: Long = 0L,
  @SerialName("thumbnail_url") val thumbnailUrl: String = "",
  @SerialName("creator_handle") val creatorHandle: String = "",
  @SerialName("velocity_score") val velocityScore: Double = 0.0,
  @SerialName("surge_ratio") val surgeRatio: Float = 1.0f,
  @SerialName("is_hero_eligible") val isHeroEligible: Boolean = false,
  @SerialName("is_visual_podcast") val isVisualPodcast: Boolean = false,
  @SerialName("retention_score") val retentionScore: Float = 0.45f,
  @SerialName("most_replayed_peak") val mostReplayedPeak: Float = 0.50f,
  @SerialName("like_count") val likeCount: Long = 0L,
  @SerialName("comment_count") val commentCount: Long = 0L,
  @SerialName("chapter_count") val chapterCount: Int = 0,
)

@Serializable
data class DiscoveryBundleSeriesDto(
  val slug: String = "",
  @SerialName("channel_uc_id") val channelUcId: String = "",
  val role: String = "PODCASTER",
  val title: String = "",
  @SerialName("author_or_host") val authorOrHost: String = "",
  val language: String = "english",
  val subtitle: String = "",
  @SerialName("artwork_url") val artworkUrl: String = "",
  @SerialName("similar_slugs") val similarSlugs: List<String> = emptyList(),
)

@Serializable
data class DiscoveryBundleShowDto(
  val slug: String = "",
  @SerialName("parent_channel_slug") val parentChannelSlug: String = "",
  @SerialName("parent_channel_name") val parentChannelName: String = "",
  val title: String = "",
  val language: String = "hindi",
  @SerialName("episode_count") val episodeCount: Int = 0,
  @SerialName("artwork_url") val artworkUrl: String = "",
  @SerialName("topic_tags") val topicTags: String = "",
  @SerialName("quality_score") val qualityScore: Float = 0.72f,
)

@Serializable
data class DiscoveryHomeBundleDto(
  @SerialName("schema_version") val schemaVersion: Int = 2,
  @SerialName("generated_at") val generatedAt: String = "",
  @SerialName("embedding_model") val embeddingModel: String = "",
  @SerialName("podcasts_fresh") val podcastsFresh: List<DiscoveryBundleEpisodeDto> = emptyList(),
  @SerialName("trending_podcasts")
  val trendingPodcasts: List<DiscoveryBundleEpisodeDto> = emptyList(),
  @SerialName("youtube_discourses")
  val youtubeDiscourses: List<DiscoveryBundleEpisodeDto> = emptyList(),
  val audiobooks: List<DiscoveryBundleSeriesDto> = emptyList(),
  val channels: List<DiscoveryBundleSeriesDto> = emptyList(),
  @SerialName("discourse_channels")
  val discourseChannels: List<DiscoveryBundleSeriesDto> = emptyList(),
  val shows: List<DiscoveryBundleShowDto> = emptyList(),
  @SerialName("similar_by_slug") val similarBySlug: Map<String, List<String>> = emptyMap(),
)

/**
 * Pulls the pre-built discovery JSON bundle from Vercel CDN with ETag (304 Not Modified) and
 * LruDiskCache persistence, falling back cleanly to null when offline or stale (> 12h).
 */
class DiscoveryCandidateRepository(
  private val httpClient: OkHttpClient,
  private val diskCache: LruDiskCache? = null,
  private val prefs: OshoPreferences? = null,
  private val bundleUrlProvider: () -> String = {
    val base = BuildConfig.SHARE_BASE_URL.trim().trimEnd('/')
    if (base.isNotBlank()) "$base/discovery/latest_v2.json" else ""
  },
  private val bundledSeedJsonProvider: () -> String? = { null },
) {
  private val json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
  }

  private val shortTimeoutClient: OkHttpClient by lazy {
    httpClient
      .newBuilder()
      .connectTimeout(1500, TimeUnit.MILLISECONDS)
      .readTimeout(2000, TimeUnit.MILLISECONDS)
      .build()
  }

  @Volatile private var memoryCached: Pair<DiscoveryHomeBundleDto, Long>? = null

  @Volatile private var memoryEtag: String = ""

  @Volatile private var bundledSeedParsed: DiscoveryHomeBundleDto? = null

  @Volatile private var bundledSeedAttempted: Boolean = false

  private fun getBundledSeed(): DiscoveryHomeBundleDto? {
    bundledSeedParsed?.let { return it }
    if (bundledSeedAttempted) return null
    bundledSeedAttempted = true
    val raw = runCatching { bundledSeedJsonProvider() }.getOrNull()?.takeIf { it.isNotBlank() }
      ?: return null
    return runCatching { json.decodeFromString<DiscoveryHomeBundleDto>(raw) }
      .getOrNull()
      ?.also { bundledSeedParsed = it }
  }

  companion object {
    private const val CACHE_KEY_BUNDLE = "discovery_bundle_v2"
    private const val CACHE_KEY_ETAG = "discovery_etag_v2"
    private const val GITHUB_RAW_FALLBACK_URL =
      "https://raw.githubusercontent.com/ShivanshSingh158/cadence/main/web-share/discovery/latest_v2.json"
    const val FRESH_TTL_MS = 2L * 60 * 60_000L
    const val MAX_STALE_ACCEPT_MS = 12L * 60 * 60_000L
  }

  suspend fun fetchBundleOrNull(forceRefresh: Boolean = false): DiscoveryHomeBundleDto? =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      if (forceRefresh) {
        memoryCached?.let { (bundle, ts) ->
          if (now - ts < 30_000L && !isGeneratedAtExpired(bundle.generatedAt, now)) {
            return@withContext bundle
          }
        }
      }
      if (!forceRefresh) {
        memoryCached?.let { (bundle, ts) ->
          if (now - ts < FRESH_TTL_MS && !isGeneratedAtExpired(bundle.generatedAt, now)) {
            return@withContext bundle
          }
        }
        diskCache?.getIfFresh<DiscoveryHomeBundleDto>(CACHE_KEY_BUNDLE, FRESH_TTL_MS)?.let { hit ->
          if (!isGeneratedAtExpired(hit.generatedAt, now)) {
            memoryCached = hit to now
            return@withContext hit
          }
        }
      }

      val url = bundleUrlProvider().trim()
      if (!url.startsWith("http", ignoreCase = true)) {
        return@withContext loadStaleIfAcceptable(now)
      }

      val knownEtag = memoryEtag.ifBlank { diskCache?.getStale<String>(CACHE_KEY_ETAG).orEmpty() }

      val candidateUrls = buildList {
        add(url)
        if (url.contains("cadence-share.vercel.app", ignoreCase = true)) {
          add(GITHUB_RAW_FALLBACK_URL)
        }
      }
      var remoteResult: DiscoveryHomeBundleDto? = null
      for ((idx, targetUrl) in candidateUrls.withIndex()) {
        val fetched =
          runCatching {
              val reqBuilder = Request.Builder().url(targetUrl).header("Accept", "application/json")
              if (idx == 0 && !forceRefresh && knownEtag.isNotBlank()) {
                reqBuilder.header("If-None-Match", knownEtag)
              }
              shortTimeoutClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.code == 304) {
                  val existing =
                    memoryCached?.first
                      ?: diskCache?.getStale<DiscoveryHomeBundleDto>(CACHE_KEY_BUNDLE)
                  if (existing != null && !isGeneratedAtExpired(existing.generatedAt, now)) {
                    memoryCached = existing to now
                    diskCache?.put(CACHE_KEY_BUNDLE, existing)
                    return@use existing
                  }
                  return@use null
                }
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                val decoded = json.decodeFromString<DiscoveryHomeBundleDto>(body)
                if (isGeneratedAtExpired(decoded.generatedAt, now)) return@use null
                val newEtag = resp.header("ETag").orEmpty().trim()
                if (idx == 0 && newEtag.isNotBlank()) {
                  memoryEtag = newEtag
                  diskCache?.put(CACHE_KEY_ETAG, newEtag)
                }
                memoryCached = decoded to now
                diskCache?.put(CACHE_KEY_BUNDLE, decoded)
                decoded
              }
            }
            .getOrNull()
        if (fetched != null) {
          remoteResult = fetched
          break
        }
      }

      remoteResult ?: loadStaleIfAcceptable(now) ?: getBundledSeed()
    }

  fun similarSlugsForSeries(slug: String): List<String> {
    val clean = slug.trim()
    if (clean.isBlank()) return emptyList()
    val bundle = memoryCached?.first ?: return emptyList()
    return bundle.similarBySlug[clean].orEmpty()
  }

  suspend fun getCachedBundleSnapshot(): DiscoveryHomeBundleDto? =
    withContext(Dispatchers.IO) {
      memoryCached?.first
        ?: diskCache?.getStale<DiscoveryHomeBundleDto>(CACHE_KEY_BUNDLE)
        ?: getBundledSeed()
    }

  private suspend fun loadStaleIfAcceptable(now: Long): DiscoveryHomeBundleDto? {
    val candidate =
      memoryCached?.first
        ?: diskCache?.getStale<DiscoveryHomeBundleDto>(CACHE_KEY_BUNDLE)
        ?: return null
    return if (!isGeneratedAtExpired(candidate.generatedAt, now)) candidate else null
  }

  internal fun isGeneratedAtExpired(
    generatedAtIso: String,
    nowMs: Long = System.currentTimeMillis(),
  ): Boolean {
    val clean = generatedAtIso.trim()
    if (clean.isBlank()) return false
    return runCatching {
        val generated = Instant.parse(clean.replace(" ", "T"))
        val ageMs = Duration.between(generated, Instant.ofEpochMilli(nowMs)).toMillis()
        ageMs > MAX_STALE_ACCEPT_MS
      }
      .getOrDefault(false)
  }

  internal fun DiscoveryBundleEpisodeDto.toDiscourseEpisode(): DiscourseEpisode =
    DiscourseEpisode(
      slug = slug,
      seriesSlug = seriesSlug,
      seriesTitle = DisplayMetaFormatter.sanitizeTitle(seriesTitle),
      title = DisplayMetaFormatter.sanitizeTitle(title),
      index = 1,
      durationText = formatCompactDur(durationMs),
      durationMs = durationMs,
      audioUrl = slug,
      imageUrl = thumbnailUrl.ifBlank { null },
      description = description,
      language = language,
      sourceType =
        if (role == "DISCOURSE") ContentSource.YOUTUBE_VIDEO else ContentSource.YOUTUBE_CHANNEL,
      publishedDate = publishedAt,
      creatorHandle = creatorHandle,
      viewCount = viewCount,
      velocityScore = velocityScore,
      surgeRatio = surgeRatio.coerceIn(0.2f, 6.0f),
      isHeroEligible = isHeroEligible,
      isVisualPodcast = isVisualPodcast || (role == "PODCASTER"),
      retentionScore = retentionScore.coerceIn(0f, 1f),
      mostReplayedPeak = mostReplayedPeak.coerceIn(0f, 1f),
      chapterCount = chapterCount.coerceAtLeast(0),
    )

  internal fun DiscoveryBundleEpisodeDto.toRetentionMetricEntity(): EpisodeRetentionMetricEntity =
    EpisodeRetentionMetricEntity(
      slug = slug,
      viewCount = viewCount,
      likeCount = likeCount,
      commentCount = commentCount,
      durationMs = durationMs,
      surgeRatio = surgeRatio.coerceIn(0.2f, 6.0f),
      mostReplayedPeakScore = mostReplayedPeak.coerceIn(0f, 1f),
      chapterCount = chapterCount.coerceAtLeast(0),
      retentionScore = retentionScore.coerceIn(0f, 1f),
      fetchedAt = System.currentTimeMillis(),
    )

  internal fun DiscoveryBundleShowDto.toDiscoveredShowEntity(): DiscoveredShowEntity =
    DiscoveredShowEntity(
      playlistSlug = slug,
      parentChannelSlug = parentChannelSlug,
      parentChannelName = parentChannelName,
      title = DisplayMetaFormatter.sanitizeTitle(title),
      language = language.ifBlank { "hindi" },
      episodeCount = episodeCount,
      imageUrl = artworkUrl.ifBlank { null },
      topicTagsCsv = topicTags,
      affinityScore = qualityScore.coerceIn(0.45f, 0.99f),
      lastUpdatedAtMs = System.currentTimeMillis(),
    )

  internal fun DiscoveryBundleSeriesDto.toDiscourseSeries(): DiscourseSeries {
    val src =
      when (role) {
        "AUDIOBOOK" -> ContentSource.YOUTUBE_VIDEO
        "DISCOURSE" -> ContentSource.YOUTUBE_CHANNEL
        else -> ContentSource.YOUTUBE_CHANNEL
      }
    val langLabel =
      if (subtitle.isNotBlank()) {
        "${language.replaceFirstChar { it.uppercase() }} • $subtitle"
      } else language.replaceFirstChar { it.uppercase() }
    return DiscourseSeries(
      slug = slug,
      title = DisplayMetaFormatter.sanitizeTitle(title),
      language = langLabel,
      episodeCount = if (role == "AUDIOBOOK") 1 else 0,
      imageUrl = artworkUrl.ifBlank { null },
      sourceType = src,
      channelId =
        slug.removePrefix("ytch:").takeIf { slug.startsWith("ytch:") }
          ?: channelUcId.takeIf { it.isNotBlank() },
      channelName = authorOrHost.ifBlank { title },
    )
  }

  private fun formatCompactDur(durationMs: Long): String {
    if (durationMs <= 0L) return ""
    val totalMin = TimeUnit.MILLISECONDS.toMinutes(durationMs)
    val hours = totalMin / 60L
    val mins = totalMin % 60L
    val secs = TimeUnit.MILLISECONDS.toSeconds(durationMs) % 60L
    return if (hours > 0) "%d:%02d:%02d".format(hours, mins, secs) else "%d:%02d".format(mins, secs)
  }
}
