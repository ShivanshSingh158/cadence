package echo.music.iad1tya.echomusic.updater

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkDeltaPatcherTest {
  private fun sha256(bytes: ByteArray): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(bytes)

  private fun buildCadPatch(
    baseBytes: ByteArray,
    targetBytes: ByteArray,
    baseCode: Int,
    targetCode: Int,
    copyOffset: Long,
    copyLen: Int,
    insertBytes: ByteArray,
  ): ByteArray {
    val gzOut = ByteArrayOutputStream()
    GZIPOutputStream(gzOut).use { gz ->
      val copyOp =
        ByteBuffer.allocate(1 + 8 + 4)
          .put(ApkDeltaPatcher.OP_COPY.toByte())
          .putLong(copyOffset)
          .putInt(copyLen)
          .array()
      gz.write(copyOp)
      val insHeader =
        ByteBuffer.allocate(1 + 4)
          .put(ApkDeltaPatcher.OP_INSERT.toByte())
          .putInt(insertBytes.size)
          .array()
      gz.write(insHeader)
      gz.write(insertBytes)
      gz.write(ApkDeltaPatcher.OP_EOF)
    }

    val header =
      ByteBuffer.allocate(8 + 4 + 4 + 8 + 32 + 32)
        .put(ApkDeltaPatcher.MAGIC)
        .putInt(baseCode)
        .putInt(targetCode)
        .putLong(targetBytes.size.toLong())
        .put(sha256(baseBytes))
        .put(sha256(targetBytes))
        .array()
    return header + gzOut.toByteArray()
  }

  @Test
  fun applyPatch_roundTripsIdentically() {
    val dir = kotlin.io.path.createTempDirectory("cadpatch_ok").toFile()
    try {
      val baseBytes = ByteArray(2048) { (it % 251).toByte() }
      val insertBytes = "UPDATED_PAYLOAD_BLOCK".toByteArray()
      val targetBytes = baseBytes.copyOfRange(0, 1500) + insertBytes

      val baseFile = File(dir, "base.apk").apply { writeBytes(baseBytes) }
      val patchFile =
        File(dir, "update.cadpat").apply {
          writeBytes(buildCadPatch(baseBytes, targetBytes, 189, 190, 0L, 1500, insertBytes))
        }
      val outFile = File(dir, "target.apk")

      val result =
        ApkDeltaPatcher.applyPatch(
          baseFile = baseFile,
          patchFile = patchFile,
          outputFile = outFile,
          expectedBaseVersionCode = 189,
          expectedTargetVersionCode = 190,
          checkFreeSpace = false,
        )
      assertTrue(result is ApkDeltaPatcher.PatchResult.Success)
      assertArrayEquals(targetBytes, outFile.readBytes())
      assertEquals(
        ApkDeltaPatcher.computeSha256Hex(outFile),
        (result as ApkDeltaPatcher.PatchResult.Success).targetSha256Hex,
      )
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  fun applyPatch_returnsFallbackOnBaseShaMismatch() {
    val dir = kotlin.io.path.createTempDirectory("cadpatch_badbase").toFile()
    try {
      val baseBytes = ByteArray(1024) { (it % 199).toByte() }
      val wrongBase = ByteArray(1024) { ((it + 7) % 199).toByte() }
      val insertBytes = "NEW".toByteArray()
      val targetBytes = baseBytes.copyOfRange(0, 500) + insertBytes

      val baseFile = File(dir, "base.apk").apply { writeBytes(wrongBase) }
      val patchFile =
        File(dir, "update.cadpat").apply {
          writeBytes(buildCadPatch(baseBytes, targetBytes, 189, 190, 0L, 500, insertBytes))
        }
      val outFile = File(dir, "target.apk")

      val result =
        ApkDeltaPatcher.applyPatch(
          baseFile = baseFile,
          patchFile = patchFile,
          outputFile = outFile,
          expectedBaseVersionCode = 189,
          expectedTargetVersionCode = 190,
          checkFreeSpace = false,
        )
      assertTrue(result is ApkDeltaPatcher.PatchResult.FallbackToFull)
      assertFalse(outFile.exists())
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  fun applyPatch_returnsFallbackOnTruncatedCorruptPatch() {
    val dir = kotlin.io.path.createTempDirectory("cadpatch_corrupt").toFile()
    try {
      val baseBytes = ByteArray(1024) { (it % 173).toByte() }
      val insertBytes = "CORRUPT_TEST".toByteArray()
      val targetBytes = baseBytes.copyOfRange(0, 500) + insertBytes
      val validPatch = buildCadPatch(baseBytes, targetBytes, 189, 190, 0L, 500, insertBytes)

      val baseFile = File(dir, "base.apk").apply { writeBytes(baseBytes) }
      val patchFile =
        File(dir, "update.cadpat").apply {
          writeBytes(validPatch.copyOfRange(0, validPatch.size - 10))
        }
      val outFile = File(dir, "target.apk")

      val result =
        ApkDeltaPatcher.applyPatch(
          baseFile = baseFile,
          patchFile = patchFile,
          outputFile = outFile,
          expectedBaseVersionCode = 189,
          expectedTargetVersionCode = 190,
          checkFreeSpace = false,
        )
      assertTrue(result is ApkDeltaPatcher.PatchResult.FallbackToFull)
      assertFalse(outFile.exists())
      assertFalse(File(dir, "target.apk.patchout.part").exists())
    } finally {
      dir.deleteRecursively()
    }
  }
}
