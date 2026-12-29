package echo.music.iad1tya.localmedia

import java.io.InputStream
import java.nio.charset.StandardCharsets

/**
 * Zero-dependency, bounded-read ReplayGain / EBU R128 loudness parser for local audio files.
 *
 * Returns Cadence's `FormatEntity.loudnessDb` sign convention:
 * positive means louder than target (so MusicService reduces gain by `-loudnessDb * 100` mB).
 * Specifically: `loudnessDb = -replayGainDb`.
 *
 * Supports:
 * - ID3v2 TXXX `REPLAYGAIN_TRACK_GAIN` / `REPLAYGAIN_ALBUM_GAIN`
 * - FLAC / Ogg Vorbis comments `REPLAYGAIN_TRACK_GAIN` / `REPLAYGAIN_ALBUM_GAIN`
 * - Ogg Opus `R128_TRACK_GAIN` / `R128_ALBUM_GAIN` (Q7.8 fixed-point, +5.0 dB offset from -23 LUFS)
 */
object ReplayGainTagParser {
  private const val MAX_HEADER_BYTES = 128 * 1024 // 128 KB cap keeps MediaStore scans fast
  private const val MAX_ABS_GAIN_DB = 24.0
  private const val R128_TO_REPLAYGAIN_OFFSET_DB = 5.0

  private val ReplayGainTrackRegex =
    Regex("""REPLAYGAIN_TRACK_GAIN[\x00=\s:]+([+-]?\d+(?:\.\d+)?)\s*(?:dB)?""", RegexOption.IGNORE_CASE)
  private val ReplayGainAlbumRegex =
    Regex("""REPLAYGAIN_ALBUM_GAIN[\x00=\s:]+([+-]?\d+(?:\.\d+)?)\s*(?:dB)?""", RegexOption.IGNORE_CASE)
  private val R128TrackRegex =
    Regex("""R128_TRACK_GAIN=([+-]?\d+)""", RegexOption.IGNORE_CASE)
  private val R128AlbumRegex =
    Regex("""R128_ALBUM_GAIN=([+-]?\d+)""", RegexOption.IGNORE_CASE)

  fun readLoudnessDb(inputStream: InputStream): Double? =
    runCatching {
      val buffer = ByteArray(MAX_HEADER_BYTES)
      var total = 0
      while (total < MAX_HEADER_BYTES) {
        val read = inputStream.read(buffer, total, MAX_HEADER_BYTES - total)
        if (read <= 0) break
        total += read
      }
      if (total <= 0) null else parseLoudnessDb(buffer, total)
    }.getOrNull()

  fun parseLoudnessDb(bytes: ByteArray, length: Int = bytes.size): Double? {
    val safeLen = length.coerceIn(0, bytes.size)
    if (safeLen < 16) return null
    val text = String(bytes, 0, safeLen, StandardCharsets.ISO_8859_1)

    parseReplayGainDb(text, ReplayGainTrackRegex)?.let { return toLoudnessDb(it) }
    parseR128GainDb(text, R128TrackRegex)?.let { return toLoudnessDb(it) }
    parseReplayGainDb(text, ReplayGainAlbumRegex)?.let { return toLoudnessDb(it) }
    parseR128GainDb(text, R128AlbumRegex)?.let { return toLoudnessDb(it) }
    return null
  }

  private fun parseReplayGainDb(text: String, regex: Regex): Double? {
    val match = regex.find(text) ?: return null
    val db = match.groupValues.getOrNull(1)?.toDoubleOrNull() ?: return null
    return db.takeIf { it.isFinite() && kotlin.math.abs(it) <= MAX_ABS_GAIN_DB }
  }

  private fun parseR128GainDb(text: String, regex: Regex): Double? {
    val match = regex.find(text) ?: return null
    val q78 = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
    val db = (q78 / 256.0) + R128_TO_REPLAYGAIN_OFFSET_DB
    return db.takeIf { it.isFinite() && kotlin.math.abs(it) <= MAX_ABS_GAIN_DB }
  }

  /** Converts ReplayGain adjustment dB (e.g. -6.5 dB for a loud track) to `FormatEntity.loudnessDb` (+6.5). */
  internal fun toLoudnessDb(replayGainDb: Double): Double = -replayGainDb
}
