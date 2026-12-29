package echo.music.iad1tya.playback

import echo.music.iad1tya.models.MediaMetadata

data class LyricsWithProvider(
  val lyrics: String?,
  val providerName: String,
  val isTransientFailure: Boolean = false,
)

interface ILyricsHelper {
  suspend fun getLyrics(mediaMetadata: MediaMetadata): LyricsWithProvider
}
