package echo.music.iad1tya.utils

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticStoreTest {

  @Test
  fun atomicWriteAndCorruptRecoveryWorkCleanly() {
    val dir = Files.createTempDirectory("diag_test").toFile()
    try {
      val stateFile = File(dir, "report_state.json")
      val state =
        DiagnosticsRateState(
          dayKey = "2026-12-26",
          dailySentCount = 2,
          sentFingerprints = mapOf("fp1" to 1000L),
          pendingPayloads = listOf("""{"fingerprint":"fp2"}"""),
        )
      DiagnosticStore.writeRateStateToFile(stateFile, state)
      val loaded = DiagnosticStore.readRateStateFromFile(stateFile)
      assertEquals(2, loaded.dailySentCount)
      assertEquals(1000L, loaded.sentFingerprints["fp1"])
      assertEquals(1, loaded.pendingPayloads.size)

      // Corrupt JSON recovers safely without throwing
      stateFile.writeText("{not valid json!!!")
      val recovered = DiagnosticStore.readRateStateFromFile(stateFile)
      assertEquals(0, recovered.dailySentCount)
      assertFalse(stateFile.exists())
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  fun dedupWindowAndDailyCapAreEnforced() {
    val now = 1_766_700_000_000L
    val today = DiagnosticStore.utcDayKey(now)
    val initial = DiagnosticsRateState(dayKey = today, dailySentCount = 0)

    val (ok1, _) = DiagnosticStore.canSend(initial, "fpA", now, dedupWindowHours = 24, maxReportsPerDay = 5)
    assertTrue(ok1)

    val afterSend = DiagnosticStore.recordSentState(initial, "fpA", now)
    val (dupBlocked, _) = DiagnosticStore.canSend(afterSend, "fpA", now + 60_000L, 24, 5)
    assertFalse("Duplicate within 24h must be blocked", dupBlocked)

    val (afterWindow, _) = DiagnosticStore.canSend(afterSend, "fpA", now + 25 * 3_600_000L, 24, 5)
    assertTrue("Same fingerprint allowed after 24h", afterWindow)

    val maxed = DiagnosticsRateState(dayKey = today, dailySentCount = 5)
    val (dailyBlocked, _) = DiagnosticStore.canSend(maxed, "fpNew", now, 24, 5)
    assertFalse("6th report on same day must be blocked", dailyBlocked)
  }

  @Test
  fun pendingQueueCapsAtMaxAndDeduplicatesFingerprint() {
    var state = DiagnosticsRateState()
    repeat(DiagnosticStore.MAX_PENDING_QUEUE + 2) { i ->
      state = DiagnosticStore.enqueuePendingState(state, """{"fingerprint":"fp$i"}""", "fp$i")
    }
    assertEquals(DiagnosticStore.MAX_PENDING_QUEUE, state.pendingPayloads.size)
    // Re-enqueuing existing fingerprint replaces rather than growing
    val lastKey = "fp${DiagnosticStore.MAX_PENDING_QUEUE + 1}"
    state = DiagnosticStore.enqueuePendingState(state, """{"fingerprint":"$lastKey","v":2}""", lastKey)
    assertEquals(DiagnosticStore.MAX_PENDING_QUEUE, state.pendingPayloads.size)
    assertTrue(state.pendingPayloads.last().contains("\"v\":2"))
  }

  @Test
  fun corruptBreadcrumbFileRecoversGracefully() {
    val dir = Files.createTempDirectory("diag_crumbs").toFile()
    try {
      val f = File(dir, "breadcrumbs.log")
      f.writeText("<<<corrupt>>>")
      val crumbs = DiagnosticStore.readBreadcrumbsFromFile(f)
      assertTrue(crumbs.isEmpty())
      assertFalse(f.exists())
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  fun autoReportingIsDisabledByDefaultOptIn() {
    assertFalse(echo.music.iad1tya.constants.SHARE_ANONYMOUS_REPORTS_DEFAULT)
  }
}
