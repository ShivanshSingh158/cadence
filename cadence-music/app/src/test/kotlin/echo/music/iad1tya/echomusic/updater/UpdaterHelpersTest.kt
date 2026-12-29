package echo.music.iad1tya.echomusic.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterHelpersTest {
  private fun sampleManifest(variants: Map<String, ApkVariant> = emptyMap()): CadenceUpdateManifest =
    CadenceUpdateManifest(
      latestVersionName = "1.4.29",
      latestVersionCode = 190,
      minSupportedVersionCode = 186,
      forceUpdate = false,
      releaseDate = "2026-12-26",
      sizeMb = "40.2",
      apkUrl = "https://github.com/ShivanshSingh158/cadence/releases/download/v1.4.29/universal.apk",
      sha256 = "universal_sha",
      title = "New update available",
      message = "Update available",
      changelog = listOf(ChangelogSection("What's new", listOf("First fix", "Second fix", "Third fix", "Fourth fix"))),
      variants = variants,
    )

  @Test
  fun resolveForDevice_prefersArm64VariantWhenAvailable() {
    val arm64 =
      ApkVariant(
        abi = "arm64-v8a",
        apkUrl = "https://github.com/ShivanshSingh158/cadence/releases/download/v1.4.29/arm64.apk",
        sizeMb = "19.8",
        sha256 = "arm64_sha",
      )
    val target = sampleManifest(mapOf("arm64-v8a" to arm64)).resolveForDevice(arrayOf("arm64-v8a", "armeabi-v7a"))
    assertEquals("arm64-v8a", target.abi)
    assertEquals(arm64.apkUrl, target.apkUrl)
    assertEquals("19.8", target.sizeMb)
    assertEquals("arm64_sha", target.sha256)
  }

  @Test
  fun resolveForDevice_fallsBackToUniversalWhenNoVariantMatches() {
    val arm64 =
      ApkVariant(
        abi = "arm64-v8a",
        apkUrl = "https://github.com/ShivanshSingh158/cadence/releases/download/v1.4.29/arm64.apk",
        sizeMb = "19.8",
        sha256 = "arm64_sha",
      )
    val target = sampleManifest(mapOf("arm64-v8a" to arm64)).resolveForDevice(arrayOf("x86_64"))
    assertEquals("universal", target.abi)
    assertTrue(target.apkUrl.endsWith("universal.apk"))
    assertEquals("40.2", target.sizeMb)
  }

  @Test
  fun resolveForDevice_ignoresInsecureVariantUrls() {
    val insecure =
      ApkVariant(
        abi = "arm64-v8a",
        apkUrl = "http://example.com/arm64.apk",
        sizeMb = "19.8",
        sha256 = "bad",
      )
    val target = sampleManifest(mapOf("arm64-v8a" to insecure)).resolveForDevice(arrayOf("arm64-v8a"))
    assertEquals("universal", target.abi)
    assertTrue(target.apkUrl.startsWith("https://"))
  }

  @Test
  fun parseContentRangeStartAndTotal_handlesValidAndInvalidHeaders() {
    assertEquals(1024L to 4096L, parseContentRangeStartAndTotal("bytes 1024-2047/4096"))
    assertEquals(0L to 100L, parseContentRangeStartAndTotal("bytes 0-99/100"))
    assertNull(parseContentRangeStartAndTotal("bytes 1024-2047/*"))
    assertNull(parseContentRangeStartAndTotal("bytes 2048-1024/4096"))
    assertNull(parseContentRangeStartAndTotal("invalid"))
    assertNull(parseContentRangeStartAndTotal(null))
  }

  @Test
  fun formatDownloadProgress_includesSpeedAndEtaWhenAvailable() {
    val formatted =
      formatDownloadProgress(
        downloadedBytes = (12.4 * 1024 * 1024).toLong(),
        totalBytes = (19.8 * 1024 * 1024).toLong(),
        progress = 0.62f,
        speedBytesPerSec = (3.2 * 1024 * 1024).toLong(),
        etaSeconds = 2L,
      )
    assertEquals("12.4 MB / 19.8 MB · 62% · 3.2 MB/s · ~2s left", formatted)

    val withMinutes =
      formatDownloadProgress(
        downloadedBytes = (5.0 * 1024 * 1024).toLong(),
        totalBytes = (20.0 * 1024 * 1024).toLong(),
        progress = 0.25f,
        speedBytesPerSec = (200 * 1024).toLong(),
        etaSeconds = 75L,
      )
    assertEquals("5.0 MB / 20.0 MB · 25% · 0.2 MB/s · ~1m 15s left", withMinutes)

    val withoutExtras =
      formatDownloadProgress(
        downloadedBytes = (12.4 * 1024 * 1024).toLong(),
        totalBytes = (19.8 * 1024 * 1024).toLong(),
        progress = 0.62f,
      )
    assertEquals("12.4 MB / 19.8 MB · 62%", withoutExtras)
  }

  @Test
  fun shortHighlights_capsToThreeItems() {
    assertEquals(listOf("First fix", "Second fix", "Third fix"), sampleManifest().shortHighlights(3))
  }

  @Test
  fun findMatchingPatch_matchesExactBaseVersionAbiAndSha() {
    val patch =
      ApkDeltaPatch(
        baseVersionCode = 189,
        baseSha256 = "abc123",
        abi = "arm64-v8a",
        patchUrl = "https://github.com/ShivanshSingh158/cadence/releases/download/v1.4.29/p.cadpat",
        sizeMb = "3.4",
        sha256 = "patch_sha",
      )
    val manifest = sampleManifest().copy(patches = listOf(patch))
    assertEquals(patch, manifest.findMatchingPatch(189, "ABC123", "arm64-v8a"))
    assertNull(manifest.findMatchingPatch(188, "abc123", "arm64-v8a"))
    assertNull(manifest.findMatchingPatch(189, "different", "arm64-v8a"))
    assertNull(manifest.findMatchingPatch(189, "abc123", "x86_64"))
  }

  @Test
  fun getRetryDelayMs_usesSmartCappedBackoff() {
    assertEquals(15_000L, getRetryDelayMs(0))
    assertEquals(30_000L, getRetryDelayMs(1))
    assertEquals(60_000L, getRetryDelayMs(2))
    assertEquals(300_000L, getRetryDelayMs(3))
    assertEquals(900_000L, getRetryDelayMs(4))
    assertEquals(1_800_000L, getRetryDelayMs(5))
    assertEquals(1_800_000L, getRetryDelayMs(20))
  }
}
