package echo.music.iad1tya.playback.audio

import java.io.Closeable

/** Where a stretch of audio has a voice (singing, rap), as ms ranges from its start. */
interface VocalDetector {
  fun vocals(
    pcm: MonoPcm,
    shouldCancel: () -> Boolean = { false },
    stopAfterFirstLongMs: Long = 0L,
  ): List<LongRange>
}

/**
 * Lightweight no-op stub (ONNX runtime & Silero VAD model removed for lean APK).
 */
class SileroVocalDetector(model: ByteArray) : VocalDetector, Closeable {
  override fun vocals(
    pcm: MonoPcm,
    shouldCancel: () -> Boolean,
    stopAfterFirstLongMs: Long,
  ): List<LongRange> = emptyList()

  override fun close() = Unit
}
