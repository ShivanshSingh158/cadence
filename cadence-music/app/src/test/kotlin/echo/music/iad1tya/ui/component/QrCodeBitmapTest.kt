package echo.music.iad1tya.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeBitmapTest {
  @Test
  fun encodesValidShareUrlIntoSquareMatrix() {
    val matrix = encodeQrMatrix("https://cadenceplay.vercel.app/artist/UC123456", sizePx = 256)
    assertNotNull(matrix)
    assertEquals(256, matrix!!.width)
    assertEquals(256, matrix.height)
    var darkCount = 0
    for (y in 0 until matrix.height) {
      for (x in 0 until matrix.width) {
        if (matrix.get(x, y)) darkCount++
      }
    }
    assertTrue("QR matrix should contain dark modules", darkCount > 100)
  }

  @Test
  fun returnsNullSafelyForBlankOversizedOrInvalidSizeInputs() {
    assertNull(encodeQrMatrix(""))
    assertNull(encodeQrMatrix("   "))
    assertNull(encodeQrMatrix("a".repeat(1025)))
    assertNull(encodeQrMatrix("https://cadenceplay.vercel.app", sizePx = 32))
    assertNull(encodeQrMatrix("https://cadenceplay.vercel.app", sizePx = 2048))
  }
}
