package echo.music.iad1tya.save

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvImportSummaryTest {
  @Test
  fun toastMessage_reportsPartialAndZeroHonestly() {
    assertEquals(
      "No matching songs found (10 skipped)",
      CsvImportSummary(10, 0, 10).toastMessage("Favorites"),
    )
    assertEquals(
      "Imported 42/48 songs to Roadtrip (6 unmatched)",
      CsvImportSummary(48, 42, 6).toastMessage("Roadtrip"),
    )
    assertEquals(
      "Imported 12 songs to Gym",
      CsvImportSummary(12, 12, 0).toastMessage("Gym"),
    )
  }
}
