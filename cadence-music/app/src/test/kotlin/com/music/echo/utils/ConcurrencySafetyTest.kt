package echo.music.iad1tya.utils

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConcurrencySafetyTest {

  @Test
  fun runSuspendCatchingRethrowsCancellationException() {
    try {
      runSuspendCatching<String> { throw CancellationException("cancelled") }
      fail("CancellationException must be rethrown")
    } catch (_: CancellationException) {
      // expected
    }
  }

  @Test
  fun runSuspendCatchingWrapsNormalExceptions() {
    val result = runSuspendCatching<String> { throw IllegalStateException("boom") }
    assertTrue(result.isFailure)
    assertEquals("boom", result.exceptionOrNull()?.message)
  }

  @Test
  fun atomicSingleFlightRejectsOverlappingCalls() = runTest {
    val inFlight = AtomicInteger(0)
    val accepted = AtomicInteger(0)

    val jobs =
      (1..10).map {
        async {
          if (!inFlight.compareAndSet(0, 1)) return@async false
          try {
            accepted.incrementAndGet()
            delay(100)
            true
          } finally {
            inFlight.compareAndSet(1, 0)
          }
        }
      }

    advanceTimeBy(100)
    val results = jobs.map { it.await() }
    assertEquals(1, accepted.get())
    assertEquals(1, results.count { it })
    assertEquals(0, inFlight.get())
  }

  @Test
  fun boundedSemaphoreNeverExceedsMaxConcurrency() = runTest {
    val maxConcurrency = 3
    val semaphore = Semaphore(maxConcurrency)
    val current = AtomicInteger(0)
    val peak = AtomicInteger(0)

    val jobs =
      (1..50).map {
        launch {
          semaphore.withPermit {
            val now = current.incrementAndGet()
            peak.updateAndGet { prev -> maxOf(prev, now) }
            delay(10)
            current.decrementAndGet()
          }
        }
      }

    jobs.forEach { it.join() }
    assertTrue("Peak $peak exceeded $maxConcurrency", peak.get() <= maxConcurrency)
    assertEquals(0, current.get())
  }

  @Test
  fun cancellingSlowOperationPreventsStaleOverwrite() = runTest {
    var latestValue = "none"
    val first =
      launch {
        delay(500)
        latestValue = "stale_first"
      }
    advanceTimeBy(100)
    first.cancel()
    val second =
      launch {
        delay(50)
        latestValue = "fresh_second"
      }
    second.join()
    advanceTimeBy(1_000)
    assertEquals("fresh_second", latestValue)
  }

  @Test
  fun timeoutOverCancellableSuspendingWorkReturnsPromptly() = runTest {
    var cancelled = false
    val result =
      withTimeoutOrNull(100L) {
        try {
          delay(10_000L)
          "late"
        } catch (ce: CancellationException) {
          cancelled = true
          throw ce
        }
      }
    assertEquals(null, result)
    assertTrue(cancelled)
  }
}
