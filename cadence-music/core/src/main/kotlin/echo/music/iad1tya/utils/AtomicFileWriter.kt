package echo.music.iad1tya.utils

import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Crash-safe atomic file writer and corrupt-file recovery helpers.
 *
 * Guarantees that a `SIGKILL` or `ENOSPC` mid-write NEVER truncates or destroys the previous
 * committed [target] file:
 * 1. Writes full content to a sibling `<name>.tmp` file in the same directory.
 * 2. Flushes and calls `fd.sync()` so bytes hit durable storage before the swap.
 * 3. Atomically replaces [target] via `Files.move(..., ATOMIC_MOVE, REPLACE_EXISTING)` on API 26+
 *    (falling back to checked `renameTo` without deleting [target] first).
 * 4. Always cleans up `.tmp` on failure.
 */
object AtomicFileWriter {

  /** Atomically writes UTF-8 text to [target]. Returns `true` iff committed cleanly. */
  fun writeText(target: File, content: String): Boolean =
    writeBytes(target, content.toByteArray(Charsets.UTF_8))

  /** Atomically writes raw [bytes] to [target]. Returns `true` iff committed cleanly. */
  fun writeBytes(target: File, bytes: ByteArray): Boolean {
    val parent = target.parentFile ?: return false
    if (!parent.exists() && !parent.mkdirs()) return false
    val tmp = File(parent, "${target.name}.tmp")
    return try {
      FileOutputStream(tmp, false).use { out ->
        out.write(bytes)
        out.flush()
        runCatching { out.fd.sync() }
      }
      moveAtomic(tmp, target)
    } catch (_: Exception) {
      runCatching { tmp.delete() }
      false
    }
  }

  /** Atomically streams [writer] output into a sibling temp file and replaces [target]. */
  fun writeStream(target: File, writer: (FileOutputStream) -> Unit): Boolean {
    val parent = target.parentFile ?: return false
    if (!parent.exists() && !parent.mkdirs()) return false
    val tmp = File(parent, "${target.name}.tmp")
    return try {
      FileOutputStream(tmp, false).use { out ->
        writer(out)
        out.flush()
        runCatching { out.fd.sync() }
      }
      moveAtomic(tmp, target)
    } catch (_: Exception) {
      runCatching { tmp.delete() }
      false
    }
  }

  /**
   * Moves [source] onto [target] atomically without deleting [target] first.
   * Returns `false` (and leaves [target] intact) if the swap fails.
   */
  fun moveAtomic(source: File, target: File): Boolean {
    if (!source.exists()) return false
    // SDK_INT == 0 on desktop JVM unit tests; Files.move handles REPLACE_EXISTING on Windows too.
    if (Build.VERSION.SDK_INT == 0 || Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      try {
        Files.move(
          source.toPath(),
          target.toPath(),
          StandardCopyOption.ATOMIC_MOVE,
          StandardCopyOption.REPLACE_EXISTING,
        )
        return true
      } catch (_: Exception) {
        try {
          Files.move(
            source.toPath(),
            target.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
          )
          return true
        } catch (_: Exception) {
          // Fall through to File.renameTo
        }
      }
    }
    val renamed = source.renameTo(target)
    if (!renamed) {
      runCatching { source.delete() }
    }
    return renamed
  }

  /**
   * Quarantines a corrupt file as `<name>.corrupt` (replacing any prior quarantine copy) so the
   * app stops failing to parse it on every launch while preserving evidence for debugging.
   */
  fun quarantineCorrupt(file: File): File? {
    if (!file.exists()) return null
    val corrupt = File(file.parentFile ?: return null, "${file.name}.corrupt")
    return try {
      if (corrupt.exists()) corrupt.delete()
      if (moveAtomic(file, corrupt)) corrupt else {
        file.delete()
        null
      }
    } catch (_: Exception) {
      runCatching { file.delete() }
      null
    }
  }

  /**
   * Clock-skew-safe TTL check: returns `true` iff [stampMs] is in `[nowMs - windowMs, nowMs]`.
   * If NTP jumps the wall clock backward so `nowMs - stampMs < 0`, returns `false` (stale)
   * instead of freezing caches or cooldowns for the duration of the skew.
   */
  fun withinWindow(nowMs: Long, stampMs: Long, windowMs: Long): Boolean =
    stampMs > 0L && (nowMs - stampMs) in 0L until windowMs
}
