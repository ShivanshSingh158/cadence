package com.oshostream.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class ContentSource {
  OSHO_WORLD,
  YOUTUBE_VIDEO,
  YOUTUBE_PLAYLIST,
  YOUTUBE_CHANNEL,
}

fun inferSourceTypeFromSlug(slug: String, explicitType: ContentSource? = null): ContentSource {
  val normalized = slug.trim().lowercase()
  return when {
    normalized.startsWith("ytch:") ||
      normalized.startsWith("rss:") ||
      normalized.startsWith("rss_ep:") -> ContentSource.YOUTUBE_CHANNEL
    normalized.startsWith("ytp:") -> ContentSource.YOUTUBE_PLAYLIST
    normalized.startsWith("ytv:") ||
      normalized.startsWith("yts:") ||
      normalized.startsWith("ytc_ep:") -> ContentSource.YOUTUBE_VIDEO
    else -> explicitType ?: ContentSource.OSHO_WORLD
  }
}

private val SENTENCE_SPLIT_REGEX = Regex("(?<=[.!?])\\s+")
private val PROPER_NOUN_RESTORE =
  listOf(
      "osho" to "Osho",
      "gita" to "Gita",
      "zen" to "Zen",
      "kabir" to "Kabir",
      "buddha" to "Buddha",
      "tantra" to "Tantra",
      "yoga" to "Yoga",
      "sufi" to "Sufi",
      "tao" to "Tao",
      "krishna" to "Krishna",
      "shiva" to "Shiva",
      "mahavira" to "Mahavira",
      "nanak" to "Nanak",
      "meera" to "Meera",
      "upanishad" to "Upanishad",
      "india" to "India",
    )
    .map { (lower, proper) -> Regex("\\b$lower\\b") to proper }

fun decodeHtmlEntities(raw: String): String {
  if (!raw.contains('&')) return raw
  return raw
    .replace("&apos;", "'")
    .replace("&#39;", "'")
    .replace("&#x27;", "'")
    .replace("&quot;", "\"")
    .replace("&#34;", "\"")
    .replace("&amp;", "&")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")
    .replace("&#x2F;", "/")
}

fun toEditorialSentenceCase(raw: String): String {
  val trimmed = decodeHtmlEntities(raw).trim()
  if (trimmed.isEmpty()) return ""
  val letters = trimmed.filter { it.isLetter() }
  if (letters.length < 8) return trimmed
  val upperRatio = letters.count { it.isUpperCase() }.toFloat() / letters.length
  if (upperRatio < 0.65f) return trimmed

  return trimmed.split(SENTENCE_SPLIT_REGEX).joinToString(" ") { sentence ->
    var s =
      sentence.lowercase().replaceFirstChar { ch ->
        if (ch.isLowerCase()) ch.titlecase() else ch.toString()
      }
    for ((regex, proper) in PROPER_NOUN_RESTORE) {
      s = s.replace(regex, proper)
    }
    s.replace(Regex("\\bi\\b"), "I")
  }
}

@Serializable
@Immutable
data class DiscourseSeries(
  val slug: String,
  val title: String,
  val language: String,
  val episodeCount: Int,
  val imageUrl: String?,
  val sourceType: ContentSource = ContentSource.OSHO_WORLD,
  val channelId: String? = null,
  val channelName: String? = null,
  val primaryGenreId: String = "",
  val subGenres: List<String> = emptyList(),
  val tags: List<String> = emptyList(),
  val spokenFormat: String = "",
  val recommendationReason: String = "",
  val totalCatalogCount: Int = 0,
)

@Serializable
@Immutable
data class DiscourseEpisode(
  val slug: String,
  val seriesSlug: String,
  val seriesTitle: String,
  val title: String,
  val index: Int,
  val durationText: String,
  val durationMs: Long,
  val audioUrl: String,
  val imageUrl: String?,
  val description: String = "",
  val language: String = "hindi",
  val sourceType: ContentSource = ContentSource.OSHO_WORLD,
  val startPositionMs: Long = 0L,
  val publishedDate: String = "",
  val channelAvatarUrl: String? = null,
  val primaryGenreId: String = "",
  val subGenres: List<String> = emptyList(),
  val tags: List<String> = emptyList(),
  val youtubeCategory: String = "",
  val spokenFormat: String = "",
  val likeRatio: Float = 0f,
  val recommendationReason: String = "",
  val creatorHandle: String = "",
  val viewCount: Long = 0L,
  val velocityScore: Double = 0.0,
  val surgeRatio: Float = 1.0f,
  val isHeroEligible: Boolean = false,
  val isVisualPodcast: Boolean = false,
  val retentionScore: Float = 0.45f,
  val mostReplayedPeak: Float = 0.50f,
  val chapterCount: Int = 0,
  val feedbackToken: String = "",
  val storyboardSpec: String = "",
)

@Serializable
@Immutable
data class EpisodeHeatmapPoint(val startMs: Long, val durationMs: Long, val intensity: Float)

@Serializable
@Immutable
data class ChannelCommunityPost(
  val postId: String,
  val authorName: String,
  val authorAvatarUrl: String? = null,
  val publishedText: String = "",
  val contentText: String = "",
  val imageUrl: String? = null,
  val likeCountText: String = "",
  val pollChoices: List<String> = emptyList(),
  val linkedVideoId: String? = null,
  val linkedVideoTitle: String? = null,
)

@Serializable
@Immutable
data class YouTubePodcastCategoryChip(
  val id: String,
  val label: String,
  val params: String = "",
  val browseId: String = "FEmusic_podcasts",
)

@Serializable
@Immutable
data class YouTubeHomeChip(
  val id: String,
  val label: String,
  val continuationToken: String = "",
  val isSelected: Boolean = false,
)

@Serializable
@Immutable
data class YouTubePodcastShelf(
  val title: String,
  val params: String = "",
  val browseId: String = "FEmusic_podcasts",
  val episodes: List<DiscourseEpisode> = emptyList(),
  val shows: List<DiscourseSeries> = emptyList(),
)

@Serializable
@Immutable
data class YouTubePodcastHubResult(
  val shows: List<DiscourseSeries> = emptyList(),
  val episodes: List<DiscourseEpisode> = emptyList(),
  val categories: List<YouTubePodcastCategoryChip> = emptyList(),
  val continuationToken: String? = null,
  val shelves: List<YouTubePodcastShelf> = emptyList(),
)

@Serializable
@Immutable
data class SeriesDetailResult(
  val series: DiscourseSeries,
  val episodes: List<DiscourseEpisode>,
  val hasMoreEpisodes: Boolean = false,
  val description: String = "",
  val subscriberCount: Long = -1L,
  val channelHandle: String? = null,
  val relatedPlaylists: List<DiscourseSeries> = emptyList(),
  val communityPosts: List<ChannelCommunityPost> = emptyList(),
  val featuredChannels: List<DiscourseSeries> = emptyList(),
  val newSinceLastVisitCount: Int = 0,
  val isFromCache: Boolean = false,
)

private val DESCRIPTION_TS_REGEX =
  Regex(
    "(?m)[\\[\\(]?(\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\b)[\\]\\)]?\\s*(?:[-–—:|]\\s*)?([^\\n]{0,54})"
  )

fun extractDescriptionTimestamps(desc: String): List<Pair<Long, String>> {
  if (desc.isBlank()) return emptyList()
  val list = mutableListOf<Pair<Long, String>>()
  val seenMs = HashSet<Long>()
  DESCRIPTION_TS_REGEX.findAll(desc).forEach { match ->
    if (list.size >= 16) return@forEach
    val rawTs = match.groupValues[1]
    val parts = rawTs.split(":").mapNotNull { it.toLongOrNull() }
    val valid =
      when (parts.size) {
        2 -> parts[1] in 0..59
        3 -> parts[1] in 0..59 && parts[2] in 0..59
        else -> false
      }
    if (!valid) return@forEach
    val ms =
      when (parts.size) {
        2 -> (parts[0] * 60L + parts[1]) * 1000L
        3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
        else -> 0L
      }
    if (!seenMs.add(ms)) return@forEach
    val topic = match.groupValues[2].trim().trimEnd('-', '–', ':', '|')
    val label = if (topic.isNotBlank()) "$rawTs $topic" else rawTs
    list.add(ms to label)
  }
  return list
}

fun isMeaningfulEpisodeNotes(desc: String): Boolean {
  val clean = desc.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
  if (clean.length < 18) return false
  val lower = clean.lowercase()
  if (lower.startsWith("full-length audio discourse") || lower == "related on youtube") return false
  return clean.count { it == ' ' } >= 2
}
