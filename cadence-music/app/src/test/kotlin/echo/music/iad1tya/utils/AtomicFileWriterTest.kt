package echo.music.iad1tya.utils

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AtomicFileWriterTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun writeTextCreatesAndAtomicallyReplacesFile() {
    val target = File(tempFolder.root, "state.json")
    assertTrue(AtomicFileWriter.writeText(target, """{"v":1}"""))
    assertEquals("""{"v":1}""", target.readText())
    assertFalse(File(tempFolder.root, "state.json.tmp").exists())

    assertTrue(AtomicFileWriter.writeText(target, """{"v":2,"ok":true}"""))
    assertEquals("""{"v":2,"ok":true}""", target.readText())
    assertFalse(File(tempFolder.root, "state.json.tmp").exists())
  }

  @Test
  fun writeStreamCleansTempFileAndPreservesOriginalOnException() {
    val target = File(tempFolder.root, "queue.dat")
    assertTrue(AtomicFileWriter.writeText(target, "original"))

    val ok = AtomicFileWriter.writeStream(target) { out ->
      out.write("partial".toByteArray())
      throw IllegalStateException("simulated ENOSPC")
    }

    assertFalse(ok)
    assertEquals("original", target.readText())
    assertFalse(File(tempFolder.root, "queue.dat.tmp").exists())
  }

  @Test
  fun quarantineCorruptMovesFileAsideAndHandlesMissing() {
    val missing = File(tempFolder.root, "does_not_exist.json")
    assertNull(AtomicFileWriter.quarantineCorrupt(missing))

    val corrupt = File(tempFolder.root, "broken.json")
    corrupt.writeText("{truncated")
    val moved = AtomicFileWriter.quarantineCorrupt(corrupt)

    assertNotNull(moved)
    assertFalse(corrupt.exists())
    assertEquals("{truncated", moved!!.readText())
  }

  @Test
  fun withinWindowRejectsBackwardAndForwardClockSkew() {
    val window = 60_000L
    val now = 1_000_000L

    // Fresh: just written and within window
    assertTrue(AtomicFileWriter.withinWindow(nowMs = now, stampMs = now, windowMs = window))
    assertTrue(AtomicFileWriter.withinWindow(nowMs = now, stampMs = now - 59_999L, windowMs = window))

    // Expired: forward jump past window
    assertFalse(AtomicFileWriter.withinWindow(nowMs = now, stampMs = now - 60_000L, windowMs = window))
    assertFalse(AtomicFileWriter.withinWindow(nowMs = now + 3_600_000L, stampMs = now, windowMs = window))

    // Backward NTP jump: stamp is in the future
    assertFalse(AtomicFileWriter.withinWindow(nowMs = now, stampMs = now + 5_000L, windowMs = window))

    // Zero / negative stamp
    assertFalse(AtomicFileWriter.withinWindow(nowMs = now, stampMs = 0L, windowMs = window))
    assertFalse(AtomicFileWriter.withinWindow(nowMs = now, stampMs = -10L, windowMs = window))
  }
}
