package echo.music.iad1tya.utils

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

fun clearPlaybackWebAuthSession(context: Context) {
  clearWebAuthStorage(context)
  val cookieManager = CookieManager.getInstance()
  cookieManager.removeSessionCookies(null)
  cookieManager.removeAllCookies(null)
  cookieManager.flush()
}

suspend fun clearWebAuthSession(context: Context) {
  withContext(Dispatchers.Main.immediate) {
    clearWebAuthStorage(context)
    val cookieManager = CookieManager.getInstance()
    suspendCancellableCoroutine<Unit> { continuation ->
      cookieManager.removeSessionCookies {
        cookieManager.removeAllCookies {
          cookieManager.flush()
          if (continuation.isActive) {
            continuation.resume(Unit)
          }
        }
      }
    }
  }
}

/**
 * Expires only the cookies belonging to [origins] / [cookieNames] so disconnecting one service
 * (e.g. Spotify) never wipes another service's WebView session (e.g. Google/YouTube or Discord).
 */
fun clearScopedCookies(origins: List<String>, cookieNames: List<String> = emptyList()) {
  runCatching {
    val cookieManager = CookieManager.getInstance()
    origins.forEach { origin ->
      val namesToClear =
        if (cookieNames.isNotEmpty()) {
          cookieNames
        } else {
          cookieManager
            .getCookie(origin)
            ?.split(";")
            ?.mapNotNull { part -> part.substringBefore("=").trim().takeIf { it.isNotEmpty() } }
            .orEmpty()
        }
      namesToClear.forEach { name ->
        cookieManager.setCookie(origin, "$name=; Max-Age=0; Path=/; Secure")
        cookieManager.setCookie(origin, "$name=; Max-Age=0; Path=/")
      }
    }
    cookieManager.flush()
  }
}

fun clearGoogleWebAuthCookies() {
  clearScopedCookies(
    origins =
      listOf(
        "https://accounts.google.com",
        "https://google.com",
        "https://.google.com",
        "https://music.youtube.com",
        "https://www.youtube.com",
        "https://youtube.com",
        "https://.youtube.com",
      ),
  )
}

fun clearSpotifyWebAuthCookies() {
  clearScopedCookies(
    origins =
      listOf(
        "https://accounts.spotify.com",
        "https://open.spotify.com",
        "https://spotify.com",
        "https://.spotify.com",
      ),
    cookieNames = listOf("sp_dc", "sp_key", "sp_t", "sp_landing", "sp_adid"),
  )
}

fun clearDiscordWebAuthCookies() {
  clearScopedCookies(
    origins = listOf("https://discord.com", "https://.discord.com", "https://discordapp.com"),
  )
}

fun resetAuthWebViewSession(
  context: Context,
  webView: WebView,
  clearCookies: Boolean = true,
  onReady: () -> Unit,
) {
  webView.stopLoading()
  webView.clearHistory()
  webView.clearFormData()
  webView.clearCache(true)
  clearWebAuthStorage(context)

  val cookieManager = CookieManager.getInstance()
  cookieManager.setAcceptCookie(true)
  cookieManager.setAcceptThirdPartyCookies(webView, true)
  if (!clearCookies) {
    onReady()
    return
  }

  cookieManager.removeSessionCookies {
    cookieManager.removeAllCookies {
      cookieManager.flush()
      cookieManager.setAcceptCookie(true)
      cookieManager.setAcceptThirdPartyCookies(webView, true)
      onReady()
    }
  }
}

private fun clearWebAuthStorage(context: Context) {
  val appContext = context.applicationContext
  WebStorage.getInstance().deleteAllData()
  WebViewDatabase.getInstance(appContext).apply {
    clearFormData()
    clearHttpAuthUsernamePassword()
    clearUsernamePassword()
  }
}
