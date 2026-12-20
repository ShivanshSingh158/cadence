package com.oshostream.app.data.local

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StripedLruDiskCacheTest {

  @Serializable private data class SampleEntry(val id: String, val text: String)

  private lateinit var tempDir: File

  @Before
  fun setUp() {
    tempDir = Files.createTempDirectory("cadence_lru_test").toFile()
  }

  @After
  fun tearDown() {
    tempDir.deleteRecursively()
  }

  @Test
  fun putAndGetUsesRawTimestampHeaderWithoutDoubleJsonEscaping() = runBlocking {
    val cache = LruDiskCache(tempDir, maxSizeBytes = 1024L * 1024L)
    cache.put("k1", SampleEntry("a", "hello"))

    val loaded = cache.getIfFresh<SampleEntry>("k1", maxAgeMs = 60_000L)
    assertEquals(SampleEntry("a", "hello"), loaded)

    val files = tempDir.listFiles().orEmpty()
    assertEquals(1, files.size)
    assertFalse("No leftover .tmp file", files.first().name.endsWith(".tmp"))
    val raw = files.first().readText()
    val firstLine = raw.substringBefore('\n')
    assertNotNull("First line should be epoch timestamp", firstLine.toLongOrNull())
    val payloadLine = raw.substringAfter('\n')
    assertTrue("Payload should be raw unescaped JSON", payloadLine.startsWith("{\"id\":\"a\""))
  }

  @Test
  fun readsLegacyEnvelopeFormatCleanly() = runBlocking {
    val cache = LruDiskCache(tempDir, maxSizeBytes = 1024L * 1024L)
    val key = "legacy_key"
    cache.put(key, SampleEntry("x", "new"))
    val targetFile = tempDir.listFiles()!!.first()
    val legacyJson =
      cache.json.encodeToString(
        LruDiskCache.Envelope(
          savedAtMs = System.currentTimeMillis(),
          payloadJson = """{"id":"legacy","text":"ok"}""",
        )
      )
    targetFile.writeText(legacyJson)

    val readBack = cache.getIfFresh<SampleEntry>(key, maxAgeMs = 60_000L)
    assertEquals(SampleEntry("legacy", "ok"), readBack)
  }

  @Test
  fun concurrentReadWriteStressSucceedsAcrossStripes() = runBlocking {
    val cache = LruDiskCache(tempDir, maxSizeBytes = 5L * 1024L * 1024L)
    val jobs =
      (0 until 48).map { i ->
        async {
          val key = "item_$i"
          val entry = SampleEntry("$i", "payload_$i")
          cache.put(key, entry)
          val got = cache.getIfFresh<SampleEntry>(key, maxAgeMs = 60_000L)
          assertEquals(entry, got)
        }
      }
    jobs.awaitAll()
    val leftovers = tempDir.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
    assertTrue("Expected zero leftover .tmp files", leftovers.isEmpty())
    assertNull(cache.getIfFresh<SampleEntry>("missing", maxAgeMs = 60_000L))
  }
}
