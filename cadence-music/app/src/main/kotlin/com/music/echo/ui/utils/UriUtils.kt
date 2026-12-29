package echo.music.iad1tya.ui.utils

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.UriHandler
import echo.music.iad1tya.R

fun UriHandler.safeOpenUri(context: Context, uri: String) {
  if (uri.isBlank()) return

  runCatching { openUri(uri) }
    .onFailure {
      context.safeOpenUri(uri)
    }
}

fun Context.safeOpenUri(uri: Uri) {
  safeOpenUri(uri.toString())
}

fun Context.safeOpenUri(url: String) {
  if (url.isBlank()) return
  try {
    val intent =
      Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    startActivity(intent)
  } catch (_: ActivityNotFoundException) {
    try {
      val chooser =
        Intent.createChooser(Intent(Intent.ACTION_VIEW, Uri.parse(url)), null).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      startActivity(chooser)
    } catch (_: Exception) {
      copyUrlToClipboardAndToast(url)
    }
  } catch (_: Exception) {
    copyUrlToClipboardAndToast(url)
  }
}

/**
 * Opens [url] in an external browser app, explicitly excluding this app's package so App Links
 * can never bounce /download, /changelog, or /verify back into MainActivity.
 */
fun Context.safeOpenExternalBrowser(url: String) {
  if (url.isBlank()) return
  val parsed = Uri.parse(url)
  try {
    val pm = packageManager
    val probeIntent =
      Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
      }
    val defaultBrowser =
      pm.resolveActivity(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo
        ?.packageName
        ?.takeIf { it.isNotBlank() && it != packageName && it != "android" }
    val targetPackage =
      defaultBrowser
        ?: pm.queryIntentActivities(probeIntent, 0)
          .firstOrNull { info ->
            val pkg = info.activityInfo?.packageName
            !pkg.isNullOrBlank() && pkg != packageName
          }
          ?.activityInfo
          ?.packageName

    val intent =
      Intent(Intent.ACTION_VIEW, parsed).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!targetPackage.isNullOrBlank()) {
          setPackage(targetPackage)
        }
      }
    startActivity(intent)
  } catch (_: Exception) {
    safeOpenUri(url)
  }
}

private fun Context.copyUrlToClipboardAndToast(url: String) {
  runCatching {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clip = ClipData.newPlainText("URL", url)
    clipboard?.setPrimaryClip(clip)
    Toast.makeText(this, getString(R.string.link_copied), Toast.LENGTH_SHORT).show()
  }
    .onFailure {
      Toast.makeText(
          this,
          getString(R.string.error_no_stream).replace("stream", "app"),
          Toast.LENGTH_SHORT,
        )
        .show()
    }
}
