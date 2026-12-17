package com.oshostream.app.player

import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.SimpleCache
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@UnstableApi
class DynamicLruCacheEvictorTest {

  private fun writeTestSpan(cache: SimpleCache, key: String, position: Long, length: Long) {
    val hole = cache.startReadWrite(key, position, length)
    try {
      val file = cache.startFile(key, position, length)
      file.parentFile?.mkdirs()
      file.writeBytes(ByteArray(length.toInt()))
      cache.commitFile(file, length)
    } finally {
      cache.releaseHoleSpan(hole)
    }
  }

  @Test
  fun dynamicEvictor_preservesOpeningHeadSpansUnderPressureAndRespectsMaxBytes() {
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    val dir = File(ctx.filesDir, "test_dyn_evict_${System.nanoTime()}").apply { mkdirs() }
    val evictor =
      DynamicLruCacheEvictor(maxBytes = 2048L, headBytes = 512L, headBudgetBytes = 1024L)
    val dbProvider = StandaloneDatabaseProvider(ctx)
    val cache = SimpleCache(dir, evictor, dbProvider)
    try {
      // Write a head span at position 0 (256 bytes) and two tail spans exceeding maxBytes
      writeTestSpan(cache, "track_a", 0L, 256L)
      writeTestSpan(cache, "track_a", 1024L, 1024L)
      writeTestSpan(cache, "track_b", 2048L, 1280L)

      assertTrue("Head span must stay protected", cache.getCachedBytes("track_a", 0L, 256L) == 256L)
      assertTrue("Cache size must respect ceiling", cache.cacheSpace <= 2048L)
    } finally {
      cache.release()
      dir.deleteRecursively()
    }
  }
}
