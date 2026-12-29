package echo.music.iad1tya.echomusic.updater

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class ApkDeltaPatcherAndUpdaterTest {
  @get:Rule val temp = TemporaryFolder()

  private fun sha256(bytes: ByteArray): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(bytes)

  private fun buildPatch(
    baseCode: Int,
    targetCode: Int,
    baseBytes: ByteArray,
    targetBytes: ByteArray,
    opsBlock: DataOutputStream.() -> Unit,
  ): File {
    val patchFile = temp.newFile("test.cadpat")
    DataOutputStream(patchFile.outputStream()).use { out ->
      out.write(ApkDeltaPatcher.MAGIC)
      out.writeInt(baseCode)
      out.writeInt(targetCode)
      out.writeLong(targetBytes.size.toLong())
      out.write(sha256(baseBytes))
      out.write(sha256(targetBytes))
      GZIPOutputStream(out).use { gz ->
        DataOutputStream(gz).use { ops ->
          ops.opsBlock()
          ops.writeByte(ApkDeltaPatcher.OP_EOF)
          ops.flush()
        }
      }
    }
    return patchFile
  }

  @Test
  fun patchRoundTripMatchesTargetBytesAndSha() {
    val baseBytes = "HELLO_CADENCE_BASE_APK_CONTENT_V191".toByteArray()
    val suffix = "_UPDATED_V192_PATCH_TAIL".toByteArray()
    val targetBytes = baseBytes.copyOfRange(0, 14) + suffix
    val baseFile = temp.newFile("base.apk").apply { writeBytes(baseBytes) }
    val outFile = File(temp.root, "out.apk")
    val patchFile =
      buildPatch(191, 192, baseBytes, targetBytes) {
        writeByte(ApkDeltaPatcher.OP_COPY)
        writeLong(0L)
        writeInt(14)
        writeByte(ApkDeltaPatcher.OP_INSERT)
        writeInt(suffix.size)
        write(suffix)
      }

    val result =
      ApkDeltaPatcher.applyPatch(
        baseFile = baseFile,
        patchFile = patchFile,
        outputFile = outFile,
        expectedBaseVersionCode = 191,
        expectedTargetVersionCode = 192,
        checkFreeSpace = false,
      )
    assertTrue(result is ApkDeltaPatcher.PatchResult.Success)
    assertEquals(targetBytes.toList(), outFile.readBytes().toList())
  }

  @Test
  fun copyRangeLongOverflowReturnsFallbackToFull() {
    val baseBytes = "SMALL_BASE".toByteArray()
    val targetBytes = "SMALL_BASE".toByteArray()
    val baseFile = temp.newFile("base_ovf.apk").apply { writeBytes(baseBytes) }
    val outFile = File(temp.root, "out_ovf.apk")
    val patchFile =
      buildPatch(191, 192, baseBytes, targetBytes) {
        writeByte(ApkDeltaPatcher.OP_COPY)
        writeLong(Long.MAX_VALUE - 2L)
        writeInt(10)
      }

    val result =
      ApkDeltaPatcher.applyPatch(
        baseFile = baseFile,
        patchFile = patchFile,
        outputFile = outFile,
        expectedBaseVersionCode = 191,
        expectedTargetVersionCode = 192,
        checkFreeSpace = false,
      )
    assertTrue(result is ApkDeltaPatcher.PatchResult.FallbackToFull)
    assertFalse(outFile.exists())
  }

  @Test
  fun baseShaMismatchReturnsFallbackToFull() {
    val baseBytes = "BASE_A".toByteArray()
    val otherBase = "BASE_B".toByteArray()
    val baseFile = temp.newFile("base_bad.apk").apply { writeBytes(baseBytes) }
    val outFile = File(temp.root, "out_bad.apk")
    val patchFile =
      buildPatch(191, 192, otherBase, otherBase) {
        writeByte(ApkDeltaPatcher.OP_COPY)
        writeLong(0L)
        writeInt(otherBase.size)
      }

    val result =
      ApkDeltaPatcher.applyPatch(
        baseFile = baseFile,
        patchFile = patchFile,
        outputFile = outFile,
        expectedBaseVersionCode = 191,
        expectedTargetVersionCode = 192,
        checkFreeSpace = false,
      )
    assertTrue(result is ApkDeltaPatcher.PatchResult.FallbackToFull)
  }

  @Test
  fun contentRangeParserValidatesStrictBounds() {
    assertEquals(1024L to 4096L, parseContentRangeStartAndTotal("bytes 1024-2047/4096"))
    assertNull(parseContentRangeStartAndTotal("bytes 1024-2047/*"))
    assertNull(parseContentRangeStartAndTotal("bytes 500-400/1000"))
    assertNull(parseContentRangeStartAndTotal(null))
  }

  @Test
  fun resolveForDevicePicksVariantOrUniversalFallback() {
    val json =
      """
      {
        "latestVersionName": "1.4.31",
        "latestVersionCode": 192,
        "minSupportedVersionCode": 186,
        "forceUpdate": false,
        "sizeMb": "55.0",
        "apkUrl": "https://example.com/cadence-universal.apk",
        "sha256": "${"a".repeat(64)}",
        "variants": {
          "arm64-v8a": {
            "apkUrl": "https://example.com/cadence-arm64.apk",
            "sizeMb": "40.0",
            "sha256": "${"b".repeat(64)}"
          }
        }
      }
      """.trimIndent()
    val manifest = parseCadenceManifest(json)!!
    assertEquals("https://example.com/cadence-arm64.apk", manifest.resolveForDevice(arrayOf("arm64-v8a")).apkUrl)
    assertEquals("https://example.com/cadence-universal.apk", manifest.resolveForDevice(arrayOf("armeabi-v7a")).apkUrl)
    assertEquals("https://example.com/cadence-universal.apk", manifest.resolveForDevice(arrayOf("x86_64")).apkUrl)
  }

  @Test
  fun resolveForDeviceRejectsArm64OnlyTopLevelUrlOnOtherAbis() {
    val json =
      """
      {
        "latestVersionName": "1.4.34",
        "latestVersionCode": 195,
        "minSupportedVersionCode": 190,
        "forceUpdate": false,
        "sizeMb": "40.3",
        "apkUrl": "https://example.com/cadence-music-v1.4.34-arm64.apk",
        "sha256": "${"a".repeat(64)}",
        "variants": {
          "arm64-v8a": {
            "apkUrl": "https://example.com/cadence-music-v1.4.34-arm64.apk",
            "sizeMb": "40.3",
            "sha256": "${"a".repeat(64)}"
          }
        }
      }
      """.trimIndent()
    val manifest = parseCadenceManifest(json)!!
    assertEquals("https://example.com/cadence-music-v1.4.34-arm64.apk", manifest.resolveForDevice(arrayOf("arm64-v8a")).apkUrl)
    assertEquals("", manifest.resolveForDevice(arrayOf("armeabi-v7a")).apkUrl)
    assertEquals("", manifest.resolveForDevice(arrayOf("x86_64")).apkUrl)
  }

  @Test
  fun oversizedInsertLengthFailsFastWithoutWritingExcessBytes() {
    val baseBytes = "BASE".toByteArray()
    val targetBytes = "TARGET".toByteArray()
    val baseFile = temp.newFile("base_ins.apk").apply { writeBytes(baseBytes) }
    val outFile = File(temp.root, "out_ins.apk")
    val patchFile =
      buildPatch(194, 195, baseBytes, targetBytes) {
        writeByte(ApkDeltaPatcher.OP_INSERT)
        writeInt(100_000_000)
      }
    val result =
      ApkDeltaPatcher.applyPatch(
        baseFile = baseFile,
        patchFile = patchFile,
        outputFile = outFile,
        expectedBaseVersionCode = 194,
        expectedTargetVersionCode = 195,
        checkFreeSpace = false,
      )
    assertTrue(result is ApkDeltaPatcher.PatchResult.FallbackToFull)
    assertFalse(outFile.exists())
  }
}
