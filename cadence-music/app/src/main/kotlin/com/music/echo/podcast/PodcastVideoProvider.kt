package echo.music.iad1tya.podcast

import android.content.Context
import android.os.SystemClock
import com.music.innertube.NewPipeExtractor
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_OMV
import com.music.innertube.models.YouTubeClient
import echo.music.iad1tya.videohub.VideoFormatBundle
import echo.music.iad1tya.videohub.VideoHubRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import timber.log.Timber

data class VideoTrackOption(
  val label: String, // e.g. "1080p", "720p", "480p", "360p"
  val height: Int,
  val videoUrl: String,
  val audioUrl: String? = null,
  val isMuxed: Boolean = true,
  val videoMimeType: String? = null,
  val audioMimeType: String? = null,
  val codecs: String? = null,
  val width: Int = 0,
  val fps: Int = 30,
  val bitrateBps: Int = 0,
  val durationMs: Long = 0L,
  val itag: Int = 0,
  val initStart: Long = -1L,
  val initEnd: Long = -1L,
  val indexStart: Long = -1L,
  val indexEnd: Long = -1L,
  val userAgent: String? = null,
)

/**
 * Unified video stream provider:
 * 1. Primary: `MediaServiceCore` (QuickJS-KT + cached poToken + HTTP/2 pool, 2.5 s bounded timeout)
 * 2. Silent Fallback A: Existing `InnerTube` direct clients (`VISIONOS`, `TVHTML5`)
 * 3. Silent Fallback B: `NewPipeExtractor v0.27.1`
 *
 * Replaces duplicate `YouTubeCipherEngine.kt` (retired cleanly).
 */
object PodcastVideoProvider {
  private const val TAG = "PodcastVideoProvider"

  /**
   * Parallel background prewarm for podcasts/episodes:
   * resolves tracks via single-flight circuit breaker, picks the exact DASH starter rung via
   * [AdaptiveAbrPolicy], and warms DNS/TLS + 256 KB head bytes IN PARALLEL.
   */
  suspend fun prewarmForPodcast(
    context: Context,
    videoId: String,
    prewarmAudio: Boolean = false,
  ) =
    withContext(Dispatchers.IO) {
      if (videoId.isBlank()) return@withContext
      val tracks = resolveVideoTracks(videoId = videoId, context = context, forceRefresh = false)
      val (netClass, downstreamKbps) = AdaptiveAbrPolicy.classifyNetwork(context)
      val estimatedBps =
        VideoStreamCache.currentEstimatedBitrateBps(context)
          .takeIf { it > 0L }
          ?: AdaptiveAbrPolicy.estimateInitialBitrateBps(netClass, 0L, downstreamKbps)
      val starter =
        AdaptiveAbrPolicy.selectStartupPrewarmTrack(
          videoTracks = tracks,
          networkClass = netClass,
          estimatedBitrateBps = estimatedBps,
        )
          ?: tracks.firstOrNull { DashManifestBuilder.hasValidRanges(it) }
          ?: tracks.firstOrNull { it.isMuxed && it.height in 360..720 }
          ?: tracks.minByOrNull { it.height }
          ?: return@withContext
      coroutineScope {
        val hostJob = async { VideoStreamCache.prewarmCdnHost(starter.videoUrl) }
        val headJob = async { VideoStreamCache.prewarmVideoHead(context, starter.videoUrl) }
        val audioHostJob =
          if (prewarmAudio && !starter.audioUrl.isNullOrBlank()) {
            async { VideoStreamCache.prewarmCdnHost(starter.audioUrl) }
          } else null
        hostJob.await()
        headJob.await()
        audioHostJob?.await()
      }
    }

  /**
   * Recovery ladder ALWAYS forces a fresh resolve (`forceRefresh = true`) when called after a
   * playback 403/expiry error, eliminating the stale-cache retry loop.
   */
  suspend fun resolveRecoveryVideoTracks(
    videoId: String,
    context: Context? = null,
    excludedItags: Set<Int> = emptySet(),
    preferH264Only: Boolean = false,
    failedHeights: Set<Int> = emptySet(),
    forceRefresh: Boolean = true,
  ): List<VideoTrackOption> {
    val all = resolveVideoTracks(videoId = videoId, context = context, forceRefresh = forceRefresh)
    val filtered =
      AdaptiveAbrPolicy.filterRetryVideoTracks(
        videoTracks = all,
        excludedItags = excludedItags,
        preferH264Only = preferH264Only,
        include240p = false,
      )
    val minHeight = AdaptiveAbrPolicy.computeRetryMinHeight(filtered, failedHeights)
    return if (minHeight > 0) {
      filtered.filter { it.height >= minHeight }.ifEmpty { filtered }
    } else {
      filtered
    }
  }

  suspend fun resolveVideoTracks(
    videoId: String,
    context: Context? = null,
    forceRefresh: Boolean = false,
  ): List<VideoTrackOption> =
    withContext(Dispatchers.IO) {
      val bundle =
        VideoHubRepository.resolveStreamBundle(
          videoId = videoId,
          forceRefresh = forceRefresh,
          secondaryResolver = { resolveViaInnerTubeFallback(videoId) },
          newPipeResolver = { resolveViaNewPipeFallback(videoId) },
        ) ?: return@withContext emptyList()
      dedupeLadder(bundle.tracks)
    }

  private suspend fun resolveViaInnerTubeFallback(videoId: String): VideoFormatBundle? {
    val results = mutableListOf<VideoTrackOption>()
    var matchedUa: String? = null
    var durationMs = 0L
    var bestAudioUrl: String? = null
    // Non-ciphered / low-friction fallback clients (VISIONOS first since TVHTML5 without sts/poToken often fails)
    val clients = listOf(YouTubeClient.VISIONOS, YouTubeClient.TVHTML5, YouTubeClient.ANDROID_VR_1_65_10)
    for (client in clients) {
      try {
        val response = YouTube.player(videoId = videoId, client = client).getOrNull()
        val streamingData = response?.streamingData ?: continue
        val hasMultiAudio = streamingData.hasMultipleAudioTracks()
        val originalAudioPool = streamingData.selectOriginalAudioCandidates()
        val bestAudioFormat =
          originalAudioPool
            .mapNotNull { fmt ->
              val u = fmt.url?.takeIf { !YouTubeStreamResolver.isPoTokenGatedClientUrl(it) }
                ?: return@mapNotNull null
              fmt to u
            }
            .let { list ->
              list.filter { (fmt, _) ->
                val bps = YouTubeStreamResolver.normalizeBitrateBps(fmt.bitrate)
                bps in 96_000..176_000
              }.maxByOrNull { (fmt, _) -> fmt.bitrate }
                ?: list.maxByOrNull { (fmt, _) -> fmt.bitrate }
            }
        val bestAudio = bestAudioFormat?.second
        val bestAudioMime = bestAudioFormat?.first?.mimeType?.substringBefore(';')?.trim()
        if (!hasMultiAudio || bestAudio == null) {
          for (f in streamingData.formats.orEmpty()) {
            if (hasMultiAudio && f.isExplicitlyDubbed) continue
            val url = f.url?.takeIf { !YouTubeStreamResolver.isPoTokenGatedClientUrl(it) } ?: continue
            val h = f.height ?: continue
            if (h >= 240 && !f.mimeType.contains("av01", ignoreCase = true)) {
              results.add(
                VideoTrackOption(
                  label = "${h}p",
                  height = h,
                  videoUrl = url,
                  audioUrl = null,
                  isMuxed = true,
                  videoMimeType = f.mimeType.substringBefore(';').trim(),
                  width = f.width ?: 0,
                  fps = f.fps ?: 30,
                  bitrateBps = YouTubeStreamResolver.normalizeBitrateBps(f.averageBitrate ?: f.bitrate, 500_000),
                  durationMs = f.approxDurationMs?.toLongOrNull() ?: 0L,
                  itag = f.itag,
                  userAgent = client.userAgent,
                ),
              )
            }
          }
        }
        for (f in
          streamingData.adaptiveFormats.filter {
            (it.width != null || it.mimeType.startsWith("video/")) &&
              !it.mimeType.contains("av01", ignoreCase = true)
          }) {
          val url = f.url?.takeIf { !YouTubeStreamResolver.isPoTokenGatedClientUrl(it) } ?: continue
          val h = f.height ?: continue
          if (h >= 240) {
            val codecStr = Regex("""codecs="([^"]+)"""").find(f.mimeType)?.groupValues?.getOrNull(1)
            val dMs = f.approxDurationMs?.toLongOrNull() ?: 0L
            if (dMs > durationMs) durationMs = dMs
            results.add(
              VideoTrackOption(
                label = "${h}p",
                height = h,
                videoUrl = url,
                audioUrl = bestAudio,
                isMuxed = false,
                videoMimeType = f.mimeType.substringBefore(';').trim(),
                audioMimeType = bestAudioMime,
                codecs = codecStr,
                width = f.width ?: 0,
                fps = f.fps ?: 30,
                bitrateBps = YouTubeStreamResolver.normalizeBitrateBps(f.averageBitrate ?: f.bitrate, 500_000),
                durationMs = dMs,
                itag = f.itag,
                initStart = f.initRange?.start?.toLongOrNull() ?: -1L,
                initEnd = f.initRange?.end?.toLongOrNull() ?: -1L,
                indexStart = f.indexRange?.start?.toLongOrNull() ?: -1L,
                indexEnd = f.indexRange?.end?.toLongOrNull() ?: -1L,
                userAgent = client.userAgent,
              ),
            )
          }
        }
        if (results.isNotEmpty()) {
          matchedUa = client.userAgent
          bestAudioUrl = bestAudio
          Timber.tag(TAG).d("Resolved ${results.size} tracks via InnerTube fallback (${client.clientName})")
          break
        }
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "InnerTube fallback failed for $videoId (${client.clientName})")
      }
    }
    if (results.isEmpty()) return null
    return VideoFormatBundle(
      videoId = videoId,
      tracks = dedupeLadder(results),
      audioFallbackUrl = bestAudioUrl,
      clientInfoUserAgent = matchedUa,
      durationMs = durationMs,
      createdElapsedMs = SystemClock.elapsedRealtime(),
      resolvedByEngine = "YT_PLAYER_UTILS",
    )
  }

  private fun resolveViaNewPipeFallback(videoId: String): VideoFormatBundle? {
    val results = mutableListOf<VideoTrackOption>()
    try {
      val npTracks = NewPipeExtractor.getVideoTracks(videoId)
      for (t in npTracks) {
        if (t.videoUrl.contains("av01", ignoreCase = true)) continue
        if (YouTubeStreamResolver.isPoTokenGatedClientUrl(t.videoUrl)) continue
        results.add(
          VideoTrackOption(
            label = t.label,
            height = t.height,
            videoUrl = t.videoUrl,
            audioUrl = t.audioUrl?.takeUnless { YouTubeStreamResolver.isPoTokenGatedClientUrl(it) },
            isMuxed = t.isMuxed,
            videoMimeType = if (t.videoUrl.contains("webm", ignoreCase = true)) "video/webm" else "video/mp4",
            audioMimeType = t.audioMimeType,
          ),
        )
      }
      if (results.isNotEmpty()) {
        Timber.tag(TAG).d("Resolved ${results.size} tracks via NewPipeExtractor fallback")
      }
    } catch (e: Exception) {
      Timber.tag(TAG).w(e, "NewPipe fallback failed for $videoId")
    }
    if (results.isEmpty()) return null
    return VideoFormatBundle(
      videoId = videoId,
      tracks = dedupeLadder(results),
      createdElapsedMs = SystemClock.elapsedRealtime(),
      resolvedByEngine = "NEWPIPE",
    )
  }

  private fun dedupeLadder(results: List<VideoTrackOption>): List<VideoTrackOption> {
    val adaptiveLadder =
      YouTubeStreamResolver.selectBestVideoTracks(
        tracks = results.filter { !it.isMuxed },
        preferVp9 = true,
        include240p = true,
      )
    val muxedFallback =
      results.filter { it.isMuxed }
        .groupBy { it.height }
        .mapNotNull { (_, group) -> group.firstOrNull { it.videoMimeType == "video/mp4" } ?: group.firstOrNull() }
    return (adaptiveLadder + muxedFallback)
      .groupBy { it.height }
      .mapNotNull { (_, group) ->
        group.firstOrNull { DashManifestBuilder.hasValidRanges(it) }
          ?: group.firstOrNull { it.isMuxed && it.videoMimeType == "video/mp4" }
          ?: group.firstOrNull { it.isMuxed }
          ?: group.firstOrNull()
      }
      .sortedByDescending { it.height }
  }

  suspend fun findOfficialMusicVideoId(title: String, artist: String): String? =
    withContext(Dispatchers.IO) {
      if (title.isBlank()) return@withContext null
      try {
        val cleanTitle = cleanSongTitle(title)
        val cleanArtist = cleanArtistName(artist)
        val queries =
          listOfNotNull(
            if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist" else cleanTitle,
            if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist official music video"
            else "$cleanTitle official video",
          ).distinct()

        for (query in queries) {
          val result = YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO).getOrNull()
          val items = result?.items?.filterIsInstance<SongItem>().orEmpty()
          if (items.isEmpty()) continue
          val omvMatch =
            items.firstOrNull { item ->
              item.musicVideoType == MUSIC_VIDEO_TYPE_OMV &&
                (item.title.contains(cleanTitle, ignoreCase = true) ||
                  cleanTitle.contains(item.title, ignoreCase = true))
            } ?: items.firstOrNull { it.musicVideoType == MUSIC_VIDEO_TYPE_OMV }
          if (omvMatch != null) return@withContext omvMatch.id
          val officialTitleMatch = items.firstOrNull { item ->
            val lower = item.title.lowercase()
            (lower.contains("official") || lower.contains("video") || lower.contains("mv")) &&
              (item.title.contains(cleanTitle, ignoreCase = true) ||
                cleanTitle.contains(item.title, ignoreCase = true)) &&
              item.musicVideoType != MUSIC_VIDEO_TYPE_ATV
          }
          if (officialTitleMatch != null) return@withContext officialTitleMatch.id
          val anyVideoMatch = items.firstOrNull { item ->
            item.musicVideoType != MUSIC_VIDEO_TYPE_ATV &&
              (item.title.contains(cleanTitle, ignoreCase = true) ||
                cleanTitle.contains(item.title, ignoreCase = true))
          }
          if (anyVideoMatch != null) return@withContext anyVideoMatch.id
        }
        null
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Failed to find official music video for $title by $artist")
        null
      }
    }

  private fun cleanSongTitle(raw: String): String =
    raw
      .replace(Regex("\\s*\\[[^]]*]"), "")
      .replace(Regex("\\s*\\((?:feat\\.?|ft\\.?|featuring|with)\\b[^)]*\\)", RegexOption.IGNORE_CASE), "")
      .replace(
        Regex(
          "\\s*\\((?:official\\s*)?(?:music\\s*)?(?:video|mv|lyrics?|audio|visualizer|live|remaster(?:ed)?|version|edit|mix|remix)[^)]*\\)",
          RegexOption.IGNORE_CASE,
        ),
        "",
      )
      .replace(
        Regex(
          "\\s*-\\s*(?:official\\s*)?(?:music\\s*)?(?:video|mv|lyrics?|audio|visualizer|live|remaster(?:ed)?|version|edit|mix|remix)\\b.*$",
          RegexOption.IGNORE_CASE,
        ),
        "",
      )
      .trim('-', ' ', '(', ')')
      .replace(Regex("\\s+"), " ")
      .trim()

  private fun cleanArtistName(raw: String): String =
    raw
      .split(Regex("(?:\\s*,\\s*|\\s*&\\s*|\\s+×\\s+|\\s+x\\s+|\\bfeat\\.?\\b|\\bft\\.?\\b|\\bfeaturing\\b|\\bwith\\b)", RegexOption.IGNORE_CASE), limit = 2)
      .firstOrNull()
      .orEmpty()
      .replace(Regex("\\s+"), " ")
      .trim()

  /**
   * Picks lightweight stream for muted feed autoplay (muxed 360p-480p preferred; falls back to
   * DASH starter rung when video is multi-audio).
   */
  fun selectPreviewTrack(tracks: List<VideoTrackOption>): VideoTrackOption? {
    if (tracks.isEmpty()) return null
    val muxedMp4 = tracks.filter { it.isMuxed && it.videoMimeType == "video/mp4" }
    val muxed = tracks.filter { it.isMuxed }
    return muxedMp4.firstOrNull { it.height in 360..480 }
      ?: muxedMp4.minByOrNull { kotlin.math.abs(it.height - 360) }
      ?: muxed.firstOrNull { it.height in 360..480 }
      ?: muxed.minByOrNull { kotlin.math.abs(it.height - 360) }
      ?: tracks.firstOrNull { it.height in 360..480 }
      ?: tracks.minByOrNull { it.height }
  }
}
