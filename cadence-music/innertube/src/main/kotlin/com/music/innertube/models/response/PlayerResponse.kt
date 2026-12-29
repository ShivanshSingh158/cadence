package com.music.innertube.models.response

import com.music.innertube.models.ResponseContext
import com.music.innertube.models.Thumbnails
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** PlayerResponse with [com.music.innertube.models.YouTubeClient.WEB_REMIX] client */
@Serializable
data class PlayerResponse(
  val responseContext: ResponseContext,
  val playabilityStatus: PlayabilityStatus,
  val playerConfig: PlayerConfig?,
  val streamingData: StreamingData?,
  val videoDetails: VideoDetails?,
  @SerialName("playbackTracking") val playbackTracking: PlaybackTracking?,
) {
  @Serializable
  data class PlayabilityStatus(
    val status: String,
    val reason: String?,
  )

  @Serializable
  data class PlayerConfig(
    val audioConfig: AudioConfig,
  ) {
    @Serializable
    data class AudioConfig(
      val loudnessDb: Double?,
      val perceptualLoudnessDb: Double?,
    )
  }

  @Serializable
  data class StreamingData(
    val formats: List<Format>?,
    val adaptiveFormats: List<Format>,
    val expiresInSeconds: Int,
  ) {
    @Serializable
    data class Format(
      val itag: Int,
      val url: String?,
      val mimeType: String,
      val bitrate: Int,
      val width: Int?,
      val height: Int?,
      val contentLength: Long?,
      val quality: String,
      val fps: Int?,
      val qualityLabel: String?,
      val averageBitrate: Int?,
      val audioQuality: String?,
      val approxDurationMs: String?,
      val audioSampleRate: Int?,
      val audioChannels: Int?,
      val loudnessDb: Double?,
      val lastModified: Long?,
      val signatureCipher: String?,
      val cipher: String?,
      val audioTrack: AudioTrack?,
      val xtags: String? = null,
      val initRange: Range? = null,
      val indexRange: Range? = null,
    ) {
      val isAudio: Boolean
        get() = width == null

      val isExplicitlyDubbed: Boolean
        get() {
          if (audioTrack?.isAutoDubbed == true) return true
          val xt = xtags.orEmpty().lowercase()
          if (
            xt.contains("acont=dubbed") ||
              xt.contains("acont=descriptive") ||
              xt.contains("acont=secondary")
          ) {
            return true
          }
          val name = audioTrack?.displayName.orEmpty().lowercase()
          return name.contains("dubbed") ||
            name.contains("auto-dub") ||
            name.contains("audio description")
        }

      val isMarkedOriginal: Boolean
        get() {
          val xt = xtags.orEmpty().lowercase()
          if (xt.contains("acont=original")) return true
          val name = audioTrack?.displayName.orEmpty().lowercase()
          if (name.contains("original")) return true
          val trackId = audioTrack?.id.orEmpty()
          // YouTube marks the creator's original track ID with ".4" (e.g. "hi.4", "en.4").
          if (trackId.endsWith(".4")) return true
          return false
        }

      val isOriginal: Boolean
        get() = !isExplicitlyDubbed && (audioTrack == null || isMarkedOriginal || audioTrack.isAutoDubbed != true)

      @Serializable
      data class Range(
        val start: String? = null,
        val end: String? = null,
      )

      @Serializable
      data class AudioTrack(
        val displayName: String?,
        val id: String?,
        val isAutoDubbed: Boolean?,
        val audioIsDefault: Boolean? = null,
      )
    }

    /** True when adaptive audio contains multiple distinct tracks or any dubbed track. */
    fun hasMultipleAudioTracks(): Boolean {
      val audioFormats = adaptiveFormats.filter { it.isAudio }
      if (audioFormats.any { it.isExplicitlyDubbed }) return true
      val trackIds = audioFormats.mapNotNull { it.audioTrack?.id?.takeIf { id -> id.isNotBlank() } }.toSet()
      return trackIds.size > 1
    }

    /**
     * Returns the safest original-language audio pool from [adaptiveFormats]:
     * 1. Explicitly marked original tracks (acont=original / "original" displayName / ".4" id)
     * 2. Single-track untagged audio (audioTrack == null) when no explicit original tag exists
     * 3. Non-dubbed tracks (preferring audioIsDefault == true)
     * 4. Full audio pool only as a last resort so playback never fails.
     */
    fun selectOriginalAudioCandidates(): List<Format> {
      val allAudio = adaptiveFormats.filter { it.isAudio }
      if (allAudio.isEmpty()) return emptyList()

      val markedOriginal = allAudio.filter { it.isMarkedOriginal && !it.isExplicitlyDubbed }
      if (markedOriginal.isNotEmpty()) return markedOriginal

      val untagged = allAudio.filter { it.audioTrack == null && !it.isExplicitlyDubbed }
      if (untagged.isNotEmpty() && !hasMultipleAudioTracks()) return untagged

      val nonDubbed = allAudio.filterNot { it.isExplicitlyDubbed }
      if (nonDubbed.isNotEmpty()) {
        val defaultNonDubbed = nonDubbed.filter { it.audioTrack?.audioIsDefault == true }
        return defaultNonDubbed.ifEmpty { nonDubbed }
      }

      return allAudio
    }
  }

  @Serializable
  data class VideoDetails(
    val videoId: String,
    val title: String?,
    val author: String?,
    val channelId: String,
    val lengthSeconds: String,
    val musicVideoType: String?,
    val viewCount: String?,
    val thumbnail: Thumbnails,
  )

  @Serializable
  data class PlaybackTracking(
    @SerialName("videostatsPlaybackUrl") val videostatsPlaybackUrl: VideostatsPlaybackUrl?,
    @SerialName("videostatsWatchtimeUrl") val videostatsWatchtimeUrl: VideostatsWatchtimeUrl?,
    @SerialName("atrUrl") val atrUrl: AtrUrl?,
  ) {
    @Serializable
    data class VideostatsPlaybackUrl(
      @SerialName("baseUrl") val baseUrl: String?,
    )

    @Serializable
    data class VideostatsWatchtimeUrl(
      @SerialName("baseUrl") val baseUrl: String?,
    )

    @Serializable
    data class AtrUrl(
      @SerialName("baseUrl") val baseUrl: String?,
    )
  }
}
