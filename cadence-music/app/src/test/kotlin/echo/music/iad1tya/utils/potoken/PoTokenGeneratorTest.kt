package echo.music.iad1tya.utils.potoken

import echo.music.iad1tya.utils.cipher.CipherDeobfuscator
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class PoTokenGeneratorTest {

  @Test
  fun getWebClientPoTokenOnMainThreadReturnsNullWithoutDeadlocking() {
    CipherDeobfuscator.initialize(RuntimeEnvironment.getApplication())
    val generator = PoTokenGenerator()
    try {
      val result =
        kotlinx.coroutines.runBlocking {
          generator.getWebClientPoToken(videoId = "vid123", sessionId = "sess123")
        }
      assertNull(result)
    } finally {
      generator.close()
    }
  }
}
