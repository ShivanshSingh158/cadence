package echo.music.iad1tya.playback

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Lock-free, privacy-safe playback resilience telemetry exposed to [DebugReportBuilder].
 * Zero PII, zero URLs, zero cookies — strictly aggregate counters and rates.
 */
object StreamingTelemetry {
  private val measuredBandwidthKbps = AtomicLong(0L)
  private val bufferAheadMs = AtomicLong(0L)
  private val cacheHits = AtomicLong(0L)
  private val cacheMisses = AtomicLong(0L)
  private val rebufferCount = AtomicInteger(0)
  private val rebufferTotalMs = AtomicLong(0L)
  private val sourceSwitchCount = AtomicInteger(0)
  private val audioOnlyRescueCount = AtomicInteger(0)
  private val chunkRetryCount = AtomicInteger(0)
  @Volatile var selectedQuality: String = "AUTO"

  data class Snapshot(
    val measuredBandwidthKbps: Long,
    val selectedQuality: String,
    val bufferAheadMs: Long,
    val cacheHitRatio: Double,
    val rebufferCount: Int,
    val rebufferTotalMs: Long,
    val sourceSwitchCount: Int,
    val audioOnlyRescueCount: Int,
    val chunkRetryCount: Int,
  )

  fun setMeasuredBandwidthKbps(kbps: Long) {
    if (kbps > 0L) measuredBandwidthKbps.set(kbps)
  }

  fun setBufferAheadMs(ms: Long) {
    bufferAheadMs.set(ms.coerceAtLeast(0L))
  }

  fun recordCacheHit() {
    cacheHits.incrementAndGet()
  }

  fun recordCacheMiss() {
    cacheMisses.incrementAndGet()
  }

  fun recordRebuffer(durationMs: Long) {
    rebufferCount.incrementAndGet()
    if (durationMs > 0L) rebufferTotalMs.addAndGet(durationMs)
  }

  fun recordSourceSwitch() {
    sourceSwitchCount.incrementAndGet()
  }

  fun recordAudioOnlyRescue() {
    audioOnlyRescueCount.incrementAndGet()
  }

  fun recordChunkRetry() {
    chunkRetryCount.incrementAndGet()
  }

  fun snapshot(): Snapshot {
    val hits = cacheHits.get()
    val misses = cacheMisses.get()
    val total = hits + misses
    val ratio = if (total > 0L) hits.toDouble() / total.toDouble() else 0.0
    return Snapshot(
      measuredBandwidthKbps = measuredBandwidthKbps.get(),
      selectedQuality = selectedQuality,
      bufferAheadMs = bufferAheadMs.get(),
      cacheHitRatio = ratio,
      rebufferCount = rebufferCount.get(),
      rebufferTotalMs = rebufferTotalMs.get(),
      sourceSwitchCount = sourceSwitchCount.get(),
      audioOnlyRescueCount = audioOnlyRescueCount.get(),
      chunkRetryCount = chunkRetryCount.get(),
    )
  }
}
