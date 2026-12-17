package com.oshostream.app.common

import android.os.Process
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Qualifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class IoDispatcher

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class DefaultDispatcher

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class AnalysisDispatcher

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class ApplicationScope

/**
 * Shared dispatchers including Echo-parity low-priority audio analysis pool so waveform/ASR work
 * never starves ExoPlayer playback threads.
 */
object AppCoroutineDispatchers {
  val io: CoroutineDispatcher = Dispatchers.IO
  val default: CoroutineDispatcher = Dispatchers.Default

  private val threadId = AtomicInteger(1)
  val analysis: CoroutineDispatcher by lazy {
    Executors.newFixedThreadPool(2) { runnable ->
        Thread(
            {
              runCatching {
                Process.setThreadPriority(
                  Process.THREAD_PRIORITY_BACKGROUND + Process.THREAD_PRIORITY_MORE_FAVORABLE
                )
              }
              runnable.run()
            },
            "cadence-analysis-${threadId.getAndIncrement()}",
          )
          .apply { isDaemon = true }
      }
      .asCoroutineDispatcher()
  }
}
