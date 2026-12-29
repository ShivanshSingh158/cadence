package echo.music.iad1tya.ui.component

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pure-JVM QR matrix encoder (easy to unit test without Android Bitmap dependencies).
 * Returns `null` safely if [content] is blank, oversized, or encoding fails.
 */
fun encodeQrMatrix(content: String, sizePx: Int = 512): BitMatrix? {
  val trimmed = content.trim()
  if (trimmed.isEmpty() || trimmed.length > 1024 || sizePx !in 64..1024) return null
  return runCatching {
      val hints =
        mapOf(
          EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
          EncodeHintType.MARGIN to 1,
          EncodeHintType.CHARACTER_SET to "UTF-8",
        )
      QRCodeWriter().encode(trimmed, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    }
    .getOrNull()
}

/**
 * Generates an offline, high-contrast QR [Bitmap] from [content].
 * Never touches the network and returns `null` safely on invalid input.
 */
fun generateQrBitmap(
  content: String,
  sizePx: Int = 512,
  foregroundColor: Int = AndroidColor.BLACK,
  backgroundColor: Int = AndroidColor.WHITE,
): Bitmap? {
  val matrix = encodeQrMatrix(content, sizePx) ?: return null
  return runCatching {
      val width = matrix.width
      val height = matrix.height
      val pixels = IntArray(width * height)
      for (y in 0 until height) {
        val rowOffset = y * width
        for (x in 0 until width) {
          pixels[rowOffset + x] = if (matrix.get(x, y)) foregroundColor else backgroundColor
        }
      }
      Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
      }
    }
    .getOrNull()
}

/**
 * Renders a crisp, camera-scannable white-framed QR card generated completely offline.
 * Silently omits itself if encoding fails so surrounding Copy/Share buttons remain usable.
 */
@Composable
fun CadenceQrCodeCard(
  content: String,
  modifier: Modifier = Modifier,
  size: Dp = 176.dp,
  cornerRadius: Dp = 16.dp,
  quietZonePadding: Dp = 12.dp,
) {
  val qrBitmap by
    produceState<Bitmap?>(initialValue = null, key1 = content) {
      value =
        withContext(Dispatchers.Default) {
          generateQrBitmap(content = content, sizePx = 512)
        }
    }

  val bitmap = qrBitmap ?: return
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(size)
        .clip(RoundedCornerShape(cornerRadius))
        .background(Color.White)
        .padding(quietZonePadding),
  ) {
    Image(
      bitmap = bitmap.asImageBitmap(),
      contentDescription = "QR code",
      contentScale = ContentScale.Fit,
      filterQuality = FilterQuality.None,
      modifier = Modifier.fillMaxSize(),
    )
  }
}
