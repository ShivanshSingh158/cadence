package echo.music.iad1tya.videohub

import echo.music.iad1tya.podcast.VideoTrackOption

/**
 * Pure Cadence domain models for the Video & Podcast Hub.
 * Zero `com.liskovsoft.*` types leak past `MediaServiceCoreAdapter` into Compose UI or Music ViewModels.
 */
data class VideoHubAccount(
  val id: String,
  val name: String,
  val email: String? = null,
  val avatarUrl: String? = null,
  val channelName: String? = null,
  val pageId: String? = null,
  val isBrandAccount: Boolean = false,
  val isSelected: Boolean = false,
)

sealed interface VideoHubAuthState {
  data object SignedOut : VideoHubAuthState

  data class Pairing(
    val userCode: String,
    val verificationUrl: String,
    val expiresAtMs: Long,
    val remainingSec: Int,
  ) : VideoHubAuthState

  data class SignedIn(
    val accounts: List<VideoHubAccount>,
    val selectedAccount: VideoHubAccount,
  ) : VideoHubAuthState

  data class TokenExpired(
    val reason: String,
    val lastAccountName: String? = null,
  ) : VideoHubAuthState
}

enum class VideoHubFeedSource {
  WEB_HOME,
  TV_HOME_FALLBACK,
  SUBSCRIPTIONS,
  WATCH_LATER,
  PODCAST_DISCOVERY,
  CACHED_SNAPSHOT,
}

data class VideoHubTopicChip(
  val id: String,
  val title: String,
  val continuationToken: String? = null,
  val params: String? = null,
  val isSelected: Boolean = false,
)

data class VideoHubItem(
  val videoId: String,
  val title: String,
  val channelName: String,
  val channelId: String? = null,
  val channelAvatarUrl: String? = null,
  val thumbnailUrl: String = "",
  val durationMs: Long = 0L,
  val publishedLabel: String? = null,
  val viewCountLabel: String? = null,
  val percentWatched: Int = 0,
  val isLive: Boolean = false,
  val isUpcoming: Boolean = false,
  val isVerified: Boolean = false,
  val isPodcastCandidate: Boolean = false,
  val clickTrackingParams: String? = null,
  val feedbackToken: String? = null,
)

data class VideoHubShelf(
  val title: String?,
  val items: List<VideoHubItem>,
  val nextPageKey: String? = null,
)

data class VideoHubFeedPage(
  val chips: List<VideoHubTopicChip> = emptyList(),
  val shelves: List<VideoHubShelf> = emptyList(),
  val items: List<VideoHubItem> = emptyList(),
  val nextPageKey: String? = null,
  val source: VideoHubFeedSource = VideoHubFeedSource.WEB_HOME,
  val fetchedAtMs: Long = System.currentTimeMillis(),
)

data class VideoFormatBundle(
  val videoId: String,
  val tracks: List<VideoTrackOption>,
  val audioFallbackUrl: String? = null,
  val hlsManifestUrl: String? = null,
  val dashManifestUrl: String? = null,
  val clientInfoUserAgent: String? = null,
  val cpn: String? = null,
  val eventId: String? = null,
  val visitorMonitoringData: String? = null,
  val ofParam: String? = null,
  val durationMs: Long = 0L,
  val isLive: Boolean = false,
  val createdElapsedMs: Long = 0L,
  val ttlMs: Long = 20L * 60_000L,
  val resolvedByEngine: String = "MEDIA_SERVICE_CORE",
) {
  /** Clock-jump immune expiry check using monotonic elapsedRealtime delta (with margin). */
  fun isExpired(nowElapsedMs: Long, marginMs: Long = 5L * 60_000L): Boolean {
    if (createdElapsedMs <= 0L || ttlMs <= 0L) return false
    return (nowElapsedMs - createdElapsedMs) >= (ttlMs - marginMs).coerceAtLeast(30_000L)
  }

  val hasTrackingParams: Boolean
    get() = !cpn.isNullOrBlank() && !eventId.isNullOrBlank() && !visitorMonitoringData.isNullOrBlank() && !ofParam.isNullOrBlank()
}
