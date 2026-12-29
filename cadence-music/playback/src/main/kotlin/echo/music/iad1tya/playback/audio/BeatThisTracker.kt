package echo.music.iad1tya.playback.audio

import java.io.Closeable

/** Beats and first beats of bars found in a stretch of audio, in ms from its start. */
class TrackedBeats(val beatsMs: DoubleArray, val downbeatsMs: DoubleArray)

/** Finds the beats of a stretch of audio. */
interface BeatTracker {
  fun track(pcm: MonoPcm, shouldCancel: () -> Boolean = { false }): TrackedBeats?
}

/**
 * Lightweight no-op stub (ONNX runtime & BeatThis neural models removed for lean APK).
 */
class BeatThisTracker(melModel: ByteArray, beatModel: ByteArray) : BeatTracker, Closeable {
  override fun track(pcm: MonoPcm, shouldCancel: () -> Boolean): TrackedBeats? = null

  override fun close() = Unit

  companion object {
    const val RATE = 22_050
    const val FPS = 50.0
  }
}
