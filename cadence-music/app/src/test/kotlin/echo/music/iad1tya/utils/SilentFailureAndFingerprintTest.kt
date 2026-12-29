package echo.music.iad1tya.utils

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SilentFailureAndFingerprintTest {

  @Test
  fun cancellationExceptionIsIgnoredDirectlyAndInCauseChain() {
    assertTrue(SilentFailureReporter.isCancellation(CancellationException("cancelled")))
    assertTrue(SilentFailureReporter.isCancellation(RuntimeException("wrap", CancellationException("inner"))))
    assertFalse(SilentFailureReporter.isCancellation(IllegalStateException("real bug")))
  }

  @Test
  fun v2FingerprintIsStableAcrossLineNumbersAndLambdas() {
    val fpA =
      DebugReportBuilder.computeFingerprint(
        DiagnosticCategory.CRASH,
        "IllegalStateException",
        "AppModule.provideDatabase:124",
      )
    val fpB =
      DebugReportBuilder.computeFingerprint(
        DiagnosticCategory.CRASH,
        "IllegalStateException",
        "AppModule.provideDatabase:199",
      )
    assertEquals("Same bug with shifted line number must keep same fingerprint", fpA, fpB)

    val fpL1 =
      DebugReportBuilder.computeFingerprint(
        DiagnosticCategory.NETWORK,
        "IOException",
        "MusicService\u0024\u0024ExternalSyntheticLambda12.invoke:42",
      )
    val fpL2 =
      DebugReportBuilder.computeFingerprint(
        DiagnosticCategory.NETWORK,
        "IOException",
        "MusicService\u0024r8\u0024lambda\u0024AbC_123.invoke:88",
      )
    assertEquals("R8/synthetic lambda numbers must collapse identically", fpL1, fpL2)

    val fpOther =
      DebugReportBuilder.computeFingerprint(
        DiagnosticCategory.STORAGE,
        "IllegalStateException",
        "AppModule.provideDatabase:124",
      )
    assertNotEquals("Different category must produce distinct fingerprint", fpA, fpOther)
  }

  @Test
  fun fatalBudgetIsSeparateFromExhaustedNonFatalCap() {
    val now = 1_766_800_000_000L
    val today = DiagnosticStore.utcDayKey(now)
    val exhaustedNonFatal =
      DiagnosticsRateState(
        dayKey = today,
        dailySentCount = 10,
        fatalDailySentCount = 0,
      )
    val (nonFatalOk, _) =
      DiagnosticStore.canSend(exhaustedNonFatal, "nf1", now, dedupWindowHours = 24, maxReportsPerDay = 10, isFatal = false)
    assertFalse("Non-fatal cap should block 11th non-fatal error", nonFatalOk)

    val (fatalOk, _) =
      DiagnosticStore.canSend(exhaustedNonFatal, "fatal1", now, dedupWindowHours = 24, maxReportsPerDay = 5, isFatal = true)
    assertTrue("Fatal crash MUST bypass exhausted non-fatal budget", fatalOk)

    val afterFatal = DiagnosticStore.recordSentState(exhaustedNonFatal, "fatal1", now, isFatal = true)
    assertEquals(10, afterFatal.dailySentCount)
    assertEquals(1, afterFatal.fatalDailySentCount)
  }
}
