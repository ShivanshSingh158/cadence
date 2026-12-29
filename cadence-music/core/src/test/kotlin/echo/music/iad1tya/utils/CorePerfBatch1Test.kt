package echo.music.iad1tya.utils

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import echo.music.iad1tya.ui.utils.resize
import echo.music.iad1tya.ui.utils.ytimgFallbackUrl
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class CorePerfBatch1Test {
  private class FakePreferencesDataStore(initial: Preferences) : DataStore<Preferences> {
    private val state = MutableStateFlow(initial)
    override val data: Flow<Preferences> = state

    override suspend fun updateData(
      transform: suspend (t: Preferences) -> Preferences,
    ): Preferences {
      val updated = transform(state.value)
      state.value = updated
      return updated
    }
  }

  @After
  fun tearDown() {
    cachedSettingsPreferences = null
    PlaybackLogManager.clearLogs()
  }

  @Test
  fun youtubeUtilsResizeAndFallbackMatchExpectedVariants() {
    assertEquals(
      "https://i.ytimg.com/vi/abc/maxresdefault.jpg",
      "https://i.ytimg.com/vi/abc/hqdefault.jpg".resize(width = 1200),
    )
    assertEquals(
      "https://i.ytimg.com/vi/abc/hqdefault.jpg",
      "https://i.ytimg.com/vi/abc/sddefault.jpg".resize(width = 500),
    )
    assertEquals(
      "https://lh3.googleusercontent.com/xyz=w1200-h1200",
      "https://lh3.googleusercontent.com/xyz=s226".resize(height = 1080),
    )
    assertEquals(
      "https://i.ytimg.com/vi/abc/hq720.jpg",
      ytimgFallbackUrl("https://i.ytimg.com/vi/abc/maxresdefault.jpg?sqp=1"),
    )
  }

  @Test
  fun playbackLogManagerFormatsTimestampAndCapsEntries() {
    PlaybackLogManager.clearLogs()
    repeat(510) { i ->
      PlaybackLogManager.log(PlaybackLogLevel.INFO, "msg-$i")
    }
    val logs = PlaybackLogManager.logs.value
    assertEquals(500, logs.size)
    assertEquals("msg-10", logs.first().message)
    assertEquals("msg-509", logs.last().message)
    assertTrue(
      "Expected HH:mm:ss.SSS format, got ${logs.last().timestamp}",
      Regex("^\\d{2}:\\d{2}:\\d{2}\\.\\d{3}$").matches(logs.last().timestamp),
    )
  }

  @Test
  fun dataStoreWarmAndCachedHelpersAvoidBlockingAndPreserveValues() = runTest {
    val strKey = stringPreferencesKey("sample_str")
    val boolKey = booleanPreferencesKey("sample_bool")
    val store = FakePreferencesDataStore(preferencesOf(strKey to "hello", boolKey to true))

    cachedSettingsPreferences = null
    // On Robolectric main thread, synchronous get() must not block and returns null/default.
    assertNull(store.get(strKey))
    assertEquals(false, store.get(boolKey, false))

    val warmed = store.warmSettingsCache()
    assertEquals("hello", warmed?.get(strKey))
    assertEquals("hello", store.getCached(strKey))
    assertEquals(true, store.getCached(boolKey, false))
    assertEquals("hello", store.getAsync(strKey))
    assertEquals(true, store.getAsync(boolKey, false))
  }
}
