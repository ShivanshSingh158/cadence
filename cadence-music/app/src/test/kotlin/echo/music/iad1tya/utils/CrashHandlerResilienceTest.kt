package echo.music.iad1tya.utils

import android.content.Context
import android.content.ContextWrapper
import java.io.File
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrashHandlerResilienceTest {

  @Test
  fun `buildCrashLog handles null message cyclic cause and redacts secrets`() {
    val context = RuntimeEnvironment.getApplication()
    DiagnosticErrorLog.record("TestTag", "Authorization: Bearer super_secret_breadcrumb_token")

    val inner = NullPointerException()
    val outer = RuntimeException("Failed https://rr1---sn.googlevideo.com/videoplayback?sig=TOPSECRETSIG", inner)
    inner.initCause(outer)

    val report = CrashHandler.buildCrashLog(context, "main", outer)
    assertNotNull(report)
    assertTrue("Expected build type in report:\n$report", report.contains("type="))
    assertTrue("Expected arch in report:\n$report", report.contains("arch="))
    assertTrue("Expected breadcrumbs in report:\n$report", report.contains("Recent Breadcrumbs"))
    assertFalse("Secret URL leaked:\n$report", report.contains("TOPSECRETSIG"))
    assertFalse("Breadcrumb secret leaked:\n$report", report.contains("super_secret_breadcrumb_token"))
  }

  @Test
  fun `persistCrashReport does not throw when filesDir is blocked`() {
    val base = RuntimeEnvironment.getApplication()
    val blocker = File(base.cacheDir, "crash_blocker_file").apply {
      writeText("not a directory")
    }
    val fakeContext: Context =
      object : ContextWrapper(base) {
        override fun getFilesDir(): File = blocker
      }

    // Must not throw even when mkdirs()/write fails.
    CrashHandler.persistCrashReport(fakeContext, "sample crash")
    blocker.delete()
  }

  @Test
  fun `isTransientNetworkFailure suppresses sockets DNS timeout but never SSLException`() {
    assertTrue(CrashHandler.isTransientNetworkFailure(SocketException("reset")))
    assertTrue(CrashHandler.isTransientNetworkFailure(SocketTimeoutException()))
    assertTrue(CrashHandler.isTransientNetworkFailure(UnknownHostException("host")))
    assertFalse(CrashHandler.isTransientNetworkFailure(SSLException("cert mismatch")))
    assertFalse(CrashHandler.isTransientNetworkFailure(RuntimeException(SSLException("pinned"))))
  }
}
