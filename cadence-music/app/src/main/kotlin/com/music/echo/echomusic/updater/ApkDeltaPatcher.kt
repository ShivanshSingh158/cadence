package echo.music.iad1tya.echomusic.updater

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * Pure-Kotlin, zero-dependency binary delta patcher for Cadence Music APKs.
 *
 * Patch format (`CADPAT01`):
 * - 8 bytes magic: `"CADPAT01"`
 * - 4 bytes `baseVersionCode` (Int32 BE)
 * - 4 bytes `targetVersionCode` (Int32 BE)
 * - 8 bytes `targetSizeBytes` (Int64 BE)
 * - 32 bytes `baseSha256` (raw bytes)
 * - 32 bytes `targetSha256` (raw bytes)
 * - GZIP stream of ops:
 *   - `0x00` + Int64 `offset` + Int32 `length`: copy bytes from base APK
 *   - `0x01` + Int32 `length` + raw bytes: insert literal bytes
 *   - `0xFF`: end of stream
 *
 * Verifies base version, base SHA-256, free storage, and output target SHA-256 atomically.
 * On any mismatch or failure it deletes temp files and returns [PatchResult.FallbackToFull] so the
 * caller seamlessly downloads the full APK instead.
 */
object ApkDeltaPatcher {
  val MAGIC: ByteArray = "CADPAT01".toByteArray(Charsets.US_ASCII)
  const val OP_COPY: Int = 0x00
  const val OP_INSERT: Int = 0x01
  const val OP_EOF: Int = 0xFF
  private const val BUFFER_SIZE = 64 * 1024
  private const val MAX_TARGET_APK_BYTES = 250L * 1024L * 1024L

  sealed class PatchResult {
    data class Success(val outputFile: File, val targetSha256Hex: String) : PatchResult()
    data class FallbackToFull(val reason: String) : PatchResult()
  }

  fun computeSha256Bytes(file: File): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    BufferedInputStream(FileInputStream(file), BUFFER_SIZE).use { input ->
      val buf = ByteArray(BUFFER_SIZE)
      while (true) {
        val read = input.read(buf)
        if (read < 0) break
        digest.update(buf, 0, read)
      }
    }
    return digest.digest()
  }

  fun computeSha256Hex(file: File): String = computeSha256Bytes(file).toHex()

  fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

  fun applyPatch(
    baseFile: File,
    patchFile: File,
    outputFile: File,
    expectedBaseVersionCode: Int,
    expectedTargetVersionCode: Int,
    expectedBaseSha256Hex: String? = null,
    expectedTargetSha256Hex: String? = null,
    checkFreeSpace: Boolean = true,
  ): PatchResult {
    if (!baseFile.exists() || !baseFile.canRead() || baseFile.length() <= 0L) {
      return PatchResult.FallbackToFull("Base APK is unreadable.")
    }
    if (!patchFile.exists() || patchFile.length() <= 88L) {
      return PatchResult.FallbackToFull("Patch file is missing or too small.")
    }

    val parentDir = outputFile.parentFile ?: return PatchResult.FallbackToFull("Invalid output directory.")
    if (!parentDir.exists() && !parentDir.mkdirs()) {
      return PatchResult.FallbackToFull("Could not create output directory.")
    }
    val tempOut = File(parentDir, "${outputFile.name}.patchout.part")
    if (tempOut.exists()) tempOut.delete()

    try {
      DataInputStream(BufferedInputStream(FileInputStream(patchFile), BUFFER_SIZE)).use { header ->
        val magic = ByteArray(8)
        header.readFully(magic)
        if (!magic.contentEquals(MAGIC)) {
          return PatchResult.FallbackToFull("Invalid patch magic header.")
        }

        val patchBaseCode = header.readInt()
        val patchTargetCode = header.readInt()
        val targetSizeBytes = header.readLong()
        val patchBaseSha = ByteArray(32).also { header.readFully(it) }
        val patchTargetSha = ByteArray(32).also { header.readFully(it) }

        if (expectedBaseVersionCode > 0 && patchBaseCode != expectedBaseVersionCode) {
          return PatchResult.FallbackToFull(
            "Patch base version ($patchBaseCode) does not match installed ($expectedBaseVersionCode).",
          )
        }
        if (expectedTargetVersionCode > 0 && patchTargetCode != expectedTargetVersionCode) {
          return PatchResult.FallbackToFull(
            "Patch target version ($patchTargetCode) does not match expected ($expectedTargetVersionCode).",
          )
        }
        if (targetSizeBytes <= 0L || targetSizeBytes > MAX_TARGET_APK_BYTES) {
          return PatchResult.FallbackToFull("Invalid target size in patch header.")
        }
        if (!expectedBaseSha256Hex.isNullOrBlank() &&
          !patchBaseSha.toHex().equals(expectedBaseSha256Hex.trim(), ignoreCase = true)
        ) {
          return PatchResult.FallbackToFull("Patch base SHA-256 header mismatch.")
        }
        if (!expectedTargetSha256Hex.isNullOrBlank() &&
          !patchTargetSha.toHex().equals(expectedTargetSha256Hex.trim(), ignoreCase = true)
        ) {
          return PatchResult.FallbackToFull("Patch target SHA-256 header mismatch.")
        }

        if (checkFreeSpace) {
          val requiredBytes = (targetSizeBytes * 5L) / 2L
          if (parentDir.usableSpace < requiredBytes) {
            return PatchResult.FallbackToFull("Insufficient free storage to apply delta patch.")
          }
        }

        val actualBaseSha = computeSha256Bytes(baseFile)
        if (!actualBaseSha.contentEquals(patchBaseSha)) {
          return PatchResult.FallbackToFull("Installed base APK SHA-256 does not match patch.")
        }

        val baseLen = baseFile.length()
        val outDigest = MessageDigest.getInstance("SHA-256")
        var totalWritten = 0L
        val buffer = ByteArray(BUFFER_SIZE)

        RandomAccessFile(baseFile, "r").use { raf ->
          DataInputStream(BufferedInputStream(GZIPInputStream(header, BUFFER_SIZE), BUFFER_SIZE)).use { ops ->
            BufferedOutputStream(FileOutputStream(tempOut), BUFFER_SIZE).use { out ->
              while (true) {
                val op = ops.read()
                if (op < 0 || op == OP_EOF) break
                when (op) {
                  OP_COPY -> {
                    val offset = ops.readLong()
                    val length = ops.readInt()
                    if (offset < 0L || length < 0 || offset > baseLen || length.toLong() > baseLen - offset) {
                      tempOut.delete()
                      return PatchResult.FallbackToFull("Patch copy range out of bounds.")
                    }
                    raf.seek(offset)
                    var remaining = length
                    while (remaining > 0) {
                      val toRead = minOf(remaining, buffer.size)
                      if (totalWritten + toRead > targetSizeBytes) {
                        tempOut.delete()
                        return PatchResult.FallbackToFull("Patched output exceeded expected size.")
                      }
                      val read = raf.read(buffer, 0, toRead)
                      if (read <= 0) {
                        tempOut.delete()
                        return PatchResult.FallbackToFull("Unexpected EOF reading base APK.")
                      }
                      out.write(buffer, 0, read)
                      outDigest.update(buffer, 0, read)
                      remaining -= read
                      totalWritten += read
                    }
                  }
                  OP_INSERT -> {
                    val length = ops.readInt()
                    if (length < 0 || totalWritten + length.toLong() > targetSizeBytes) {
                      tempOut.delete()
                      return PatchResult.FallbackToFull("Invalid insert length in patch.")
                    }
                    var remaining = length
                    while (remaining > 0) {
                      val toRead = minOf(remaining, buffer.size)
                      if (totalWritten + toRead > targetSizeBytes) {
                        tempOut.delete()
                        return PatchResult.FallbackToFull("Patched output exceeded expected size.")
                      }
                      ops.readFully(buffer, 0, toRead)
                      out.write(buffer, 0, toRead)
                      outDigest.update(buffer, 0, toRead)
                      remaining -= toRead
                      totalWritten += toRead
                    }
                  }
                  else -> {
                    tempOut.delete()
                    return PatchResult.FallbackToFull("Unknown patch opcode: $op")
                  }
                }
                if (totalWritten > targetSizeBytes) {
                  tempOut.delete()
                  return PatchResult.FallbackToFull("Patched output exceeded expected size.")
                }
              }
              out.flush()
            }
          }
        }

        if (totalWritten != targetSizeBytes) {
          tempOut.delete()
          return PatchResult.FallbackToFull("Patched size mismatch ($totalWritten != $targetSizeBytes).")
        }

        val actualTargetSha = outDigest.digest()
        if (!actualTargetSha.contentEquals(patchTargetSha)) {
          tempOut.delete()
          return PatchResult.FallbackToFull("Patched output SHA-256 verification failed.")
        }

        if (!echo.music.iad1tya.utils.AtomicFileWriter.moveAtomic(tempOut, outputFile)) {
          tempOut.delete()
          return PatchResult.FallbackToFull("Failed to commit patched APK atomically.")
        }
        return PatchResult.Success(outputFile, actualTargetSha.toHex())
      }
    } catch (e: EOFException) {
      tempOut.delete()
      return PatchResult.FallbackToFull("Patch stream ended unexpectedly.")
    } catch (e: Exception) {
      tempOut.delete()
      return PatchResult.FallbackToFull(e.message ?: "Delta patch failed.")
    }
  }
}
