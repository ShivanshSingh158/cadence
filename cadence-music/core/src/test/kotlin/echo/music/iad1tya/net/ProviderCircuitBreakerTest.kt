package echo.music.iad1tya.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderCircuitBreakerTest {

  @Test
  fun opensAfterThresholdAndClosesAfterCooldown() {
    var now = 1_000L
    val breaker =
      ProviderCircuitBreaker(
        failureThreshold = 3,
        cooldownMs = 60_000L,
        clockMs = { now },
      )

    assertTrue(breaker.isAllowed("lrclib"))

    breaker.recordFailure("lrclib")
    breaker.recordFailure("lrclib")
    assertTrue("Should remain allowed below threshold", breaker.isAllowed("lrclib"))

    breaker.recordFailure("lrclib")
    assertFalse("Should open circuit on 3rd failure", breaker.isAllowed("lrclib"))
    assertEquals(60_000L, breaker.remainingCooldownMs("lrclib"))

    now += 59_999L
    assertFalse("Should stay open just before cooldown expires", breaker.isAllowed("lrclib"))

    now += 1L
    assertTrue("Should allow single half-open probe once cooldown expires", breaker.isAllowed("lrclib"))
    assertFalse("Should block concurrent callers while half-open probe is in flight", breaker.isAllowed("lrclib"))
    assertEquals(0L, breaker.remainingCooldownMs("lrclib"))
    breaker.recordSuccess("lrclib")
    assertTrue("Should allow normal traffic after probe succeeds", breaker.isAllowed("lrclib"))
  }

  @Test
  fun successResetsFailureCountAndCooldown() {
    var now = 0L
    val breaker = ProviderCircuitBreaker(failureThreshold = 2, cooldownMs = 30_000L, clockMs = { now })

    breaker.recordFailure("kugou")
    breaker.recordSuccess("kugou")
    breaker.recordFailure("kugou")
    assertTrue("Success should have reset failure streak", breaker.isAllowed("kugou"))

    breaker.recordFailure("kugou")
    assertFalse(breaker.isAllowed("kugou"))
    breaker.recordSuccess("kugou")
    assertTrue(breaker.isAllowed("kugou"))
  }

  @Test
  fun overrideCooldownOpensImmediately() {
    val now = 5_000L
    val breaker = ProviderCircuitBreaker(failureThreshold = 5, cooldownMs = 60_000L, clockMs = { now })

    breaker.recordFailure("saavn", overrideCooldownMs = 45_000L)
    assertFalse(breaker.isAllowed("saavn"))
    assertEquals(45_000L, breaker.remainingCooldownMs("saavn"))
  }
}
