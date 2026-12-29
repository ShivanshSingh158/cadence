package echo.music.iad1tya.playback

import androidx.core.net.toUri
import androidx.media3.datasource.DataSpec
import echo.music.iad1tya.utils.InnerTubeXResolver
import echo.music.iad1tya.utils.PlayerClient
import echo.music.iad1tya.utils.YTPlayerUtils.PlaybackData

internal data class ResolvedStream(
  val url: String,
  val expiresAtMs: Long,
  val headers: Map<String, String>,
  val isFromExtension: Boolean = false,
  val sourceTag: String = "",
  val mimeType: String = "",
  val bitrate: Int = 0,
  val itag: Int = 0,
  val contentLength: Long? = null,
  val approxDurationMs: Long? = null,
  val initRangeEnd: Long? = null,
  val indexRangeStart: Long? = null,
  val indexRangeEnd: Long? = null,
) {
  fun resolve(dataSpec: DataSpec): DataSpec =
    dataSpec
      .buildUpon()
      .setUri(url.toUri())
      .setHttpRequestHeaders(dataSpec.httpRequestHeaders + headers)
      .build()

  companion object {
    fun from(
      playbackData: PlaybackData,
      nowMs: Long = System.currentTimeMillis(),
      isFromExtension: Boolean = false,
      sourceTag: String = "",
    ): ResolvedStream =
      ResolvedStream(
        url = playbackData.streamUrl,
        expiresAtMs = nowMs + playbackData.streamExpiresInSeconds * 1000L,
        headers =
          playbackData.headers
            ?: InnerTubeXResolver.headersFor(playbackData.streamUrl)
            ?: PlayerClient.forStreamUrl(playbackData.streamUrl).mediaHeaders(),
        isFromExtension = isFromExtension,
        sourceTag = sourceTag,
        mimeType = playbackData.format.mimeType.substringBefore(';'),
        bitrate = playbackData.format.bitrate,
        itag = playbackData.format.itag,
        contentLength = playbackData.format.contentLength,
        approxDurationMs = playbackData.format.approxDurationMs?.toLongOrNull(),
        initRangeEnd = playbackData.format.initRange?.end?.toLongOrNull(),
        indexRangeStart = playbackData.format.indexRange?.start?.toLongOrNull(),
        indexRangeEnd = playbackData.format.indexRange?.end?.toLongOrNull(),
      )
  }
}
