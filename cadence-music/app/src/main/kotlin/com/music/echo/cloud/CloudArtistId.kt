package com.music.echo.cloud

import java.security.MessageDigest
import java.util.Locale

private const val HEX_CHARS = "0123456789abcdef"

/**
 * Generates a deterministic, collision-resistant artist ID from a normalized artist name using a
 * 64-bit SHA-256 hex prefix instead of JVM `String.hashCode()`.
 */
internal fun stableCloudArtistId(prefix: String, rawArtistName: String): String {
  val normalized = rawArtistName.trim().lowercase(Locale.ROOT)
  val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
  val hex = buildString(16) {
    for (i in 0 until 8) {
      val b = digest[i].toInt() and 0xFF
      append(HEX_CHARS[b ushr 4])
      append(HEX_CHARS[b and 0x0F])
    }
  }
  return "${prefix}_artist_$hex"
}
