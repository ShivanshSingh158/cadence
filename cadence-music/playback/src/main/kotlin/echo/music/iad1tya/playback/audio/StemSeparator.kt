package echo.music.iad1tya.playback.audio

import java.io.Closeable

/**
 * Lightweight no-op stub (ONNX runtime & Spleeter models removed for lean APK).
 */
class StemSeparator(models: Map<Stem, ByteArray>) : Closeable {
  enum class Stem {
    VOCALS,
    DRUMS,
    BASS,
    OTHER,
  }

  fun separate(
    left: FloatArray,
    right: FloatArray,
    shouldCancel: () -> Boolean = { false },
  ): Map<Stem, Array<FloatArray>>? = null

  override fun close() = Unit

  companion object {
    const val RATE = 44_100
  }
}
