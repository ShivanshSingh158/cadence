package echo.music.iad1tya.localmedia

import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplayGainTagParserTest {
  @Test
  fun parsesId3TxxxReplayGainTrackGainWithInvertedSign() {
    val bytes = "ID3\u0003\u0000TXXX\u0000\u0000\u0000\u0020REPLAYGAIN_TRACK_GAIN\u0000-6.50 dB".toByteArray(StandardCharsets.ISO_8859_1)
    val loudnessDb = ReplayGainTagParser.parseLoudnessDb(bytes)!!
    assertEquals(6.50, loudnessDb, 0.01)
  }

  @Test
  fun parsesFlacVorbisCommentReplayGainAlbumFallback() {
    val bytes = "fLaC\u0000\u0000\u0000REPLAYGAIN_ALBUM_GAIN=+2.25 dB".toByteArray(StandardCharsets.ISO_8859_1)
    val loudnessDb = ReplayGainTagParser.parseLoudnessDb(bytes)!!
    assertEquals(-2.25, loudnessDb, 0.01)
  }

  @Test
  fun parsesOpusR128TrackGainWithLufsOffsetAndInvertedSign() {
    // Q7.8: -1280 / 256 = -5.0 dB; +5.0 offset => 0.0 dB ReplayGain => 0.0 loudnessDb
    val zeroOffset = "OpusTags\u0000R128_TRACK_GAIN=-1280".toByteArray(StandardCharsets.ISO_8859_1)
    assertEquals(0.0, ReplayGainTagParser.parseLoudnessDb(zeroOffset)!!, 0.01)

    // -2560 / 256 = -10.0 dB; +5.0 offset => -5.0 dB ReplayGain => +5.0 loudnessDb
    val loudTrack = "OpusTags\u0000R128_TRACK_GAIN=-2560".toByteArray(StandardCharsets.ISO_8859_1)
    assertEquals(5.0, ReplayGainTagParser.parseLoudnessDb(loudTrack)!!, 0.01)
  }

  @Test
  fun ignoresMissingOrOutOfRangeTags() {
    assertNull(ReplayGainTagParser.parseLoudnessDb(ByteArray(8)))
    assertNull(ReplayGainTagParser.parseLoudnessDb("NO_TAGS_HERE_AT_ALL".toByteArray(StandardCharsets.ISO_8859_1)))
    assertNull(ReplayGainTagParser.parseLoudnessDb("REPLAYGAIN_TRACK_GAIN=-99.0 dB".toByteArray(StandardCharsets.ISO_8859_1)))
  }
}
