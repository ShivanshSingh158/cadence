/*
 * Cadence Music (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Adapted from Vivi Music (vivimusic Project (C) 2026, GPL-3.0)
 * https://github.com/vivizzz007/vivi-music
 */

package echo.music.iad1tya.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import echo.music.iad1tya.spotify.SpotifyAuth

internal fun createSpotifyLoginWebView(
  container: FrameLayout,
  onCookiesCaptured: (spDc: String, spKey: String) -> Unit,
  onActiveWebViewChanged: (WebView) -> Unit,
  onError: (String) -> Unit = {},
  onProgressChanged: (Int) -> Unit = {},
): WebView? {
  var captured = false
  val cookieManager = CookieManager.getInstance()
  cookieManager.setAcceptCookie(true)

  fun captureCookies(url: String?): Boolean {
    if (captured) return true
    val cookies = readSpotifyCookies(cookieManager, url)
    val spDc = cookies["sp_dc"].orEmpty()
    if (spDc.isBlank()) return false
    captured = true
    cookieManager.flush()
    onCookiesCaptured(spDc, cookies["sp_key"].orEmpty())
    return true
  }

  val webView =
    try {
      WebView(container.context)
    } catch (e: Throwable) {
      timber.log.Timber.e(e, "Spotify login WebView unavailable")
      onError("Android System WebView is unavailable or outdated. Update it in Google Play to sign in.")
      return null
    }

  return webView.apply {
    // Match dark app canvas before remote login page paints so zero #FFFFFF flash appears.
    setBackgroundColor(android.graphics.Color.BLACK)
    cookieManager.setAcceptThirdPartyCookies(this, true)
    configureSpotifyLoginWebView()
    webViewClient = SpotifyLoginClient(captureCookies = ::captureCookies, onError = onError)
    webChromeClient =
      SpotifyLoginWebChromeClient(
        container = container,
        parentWebView = this,
        captureCookies = ::captureCookies,
        onActiveWebViewChanged = onActiveWebViewChanged,
        onError = onError,
        onProgressChanged = onProgressChanged,
      )
    onActiveWebViewChanged(this)
    // Clear ONLY Spotify auth cookies instead of wiping Google/YouTube WebView sessions app-wide.
    echo.music.iad1tya.utils.clearSpotifyWebAuthCookies()
    loadUrl(SpotifyAuth.LOGIN_URL)
  }
}

internal fun FrameLayout.destroyAllSpotifyLoginWebViews() {
  for (index in childCount - 1 downTo 0) {
    val child = getChildAt(index) as? WebView ?: continue
    child.destroySpotifyLoginWebView()
  }
}

internal fun WebView.destroySpotifyLoginWebView() {
  runCatching {
    stopLoading()
    loadUrl("about:blank")
    (parent as? ViewGroup)?.removeView(this)
    destroy()
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
internal fun WebView.configureSpotifyLoginWebView() {
  settings.apply {
    javaScriptEnabled = true
    domStorageEnabled = true
    databaseEnabled = true
    javaScriptCanOpenWindowsAutomatically = true
    setSupportMultipleWindows(true)
    allowFileAccess = false
    allowContentAccess = false
    setSupportZoom(true)
    builtInZoomControls = true
    displayZoomControls = false
    loadWithOverviewMode = true
    useWideViewPort = true
    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    // Match the installed WebView Chrome version and drop the "; wv" embedded-WebView
    // marker. A hardcoded Chrome/129 UA is rejected by Google/Facebook as insecure.
    val defaultUa = userAgentString ?: WebSettings.getDefaultUserAgent(context)
    userAgentString =
      defaultUa.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
    hideRequestedWithHeader()
  }
}

@Suppress("DEPRECATION")
private fun WebSettings.hideRequestedWithHeader() {
  if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
    WebSettingsCompat.setRequestedWithHeaderOriginAllowList(this, emptySet())
  }
}

private class SpotifyLoginClient(
  private val captureCookies: (String?) -> Boolean,
  private val onError: (String) -> Unit = {},
) : WebViewClient() {
  override fun onRenderProcessGone(
    view: WebView?,
    detail: RenderProcessGoneDetail?,
  ): Boolean {
    timber.log.Timber.e("Spotify login WebView renderer terminated (didCrash=${detail?.didCrash()})")
    runCatching {
      view?.destroySpotifyLoginWebView()
    }
    onError("Browser engine restarted due to low memory. Tap Retry to continue signing in.")
    return true
  }

  override fun onReceivedError(
    view: WebView?,
    request: WebResourceRequest?,
    error: android.webkit.WebResourceError?,
  ) {
    if (request?.isForMainFrame == true) {
      onError("Couldn't load Spotify sign-in (${error?.description ?: "network error"}).")
    }
  }

  override fun onReceivedSslError(
    view: WebView?,
    handler: android.webkit.SslErrorHandler?,
    error: android.net.http.SslError?,
  ) {
    handler?.cancel()
    onError("Secure connection to Spotify failed. Check your network or device clock.")
  }

  override fun shouldOverrideUrlLoading(
    view: WebView,
    request: WebResourceRequest,
  ): Boolean =
    shouldOverrideSpotifyLoginUrl(
      view = view,
      url = request.url?.toString(),
      captureCookies = captureCookies,
    )

  @Deprecated("Deprecated in Java")
  override fun shouldOverrideUrlLoading(
    view: WebView,
    url: String?,
  ): Boolean =
    shouldOverrideSpotifyLoginUrl(view = view, url = url, captureCookies = captureCookies)

  override fun onPageStarted(
    view: WebView,
    url: String?,
    favicon: android.graphics.Bitmap?,
  ) {
    captureCookies(url)
  }

  override fun onPageFinished(
    view: WebView,
    url: String?,
  ) {
    captureCookies(url)
  }
}

internal class SpotifyLoginWebChromeClient(
  private val container: FrameLayout,
  private val parentWebView: WebView,
  private val captureCookies: (String?) -> Boolean,
  private val onActiveWebViewChanged: (WebView) -> Unit,
  private val onError: (String) -> Unit = {},
  private val onProgressChanged: (Int) -> Unit = {},
) : WebChromeClient() {
  override fun onProgressChanged(view: WebView?, newProgress: Int) {
    onProgressChanged(newProgress)
  }

  override fun onCreateWindow(
    view: WebView,
    isDialog: Boolean,
    isUserGesture: Boolean,
    resultMsg: Message,
  ): Boolean {
    closePopupWebViews()

    val popupWebView =
      WebView(view.context).apply {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(this, true)
        configureSpotifyLoginWebView()
        webViewClient = SpotifyLoginClient(captureCookies = captureCookies, onError = onError)
      }

    val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
    closePopupWebViews()
    container.addView(
      popupWebView,
      FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT,
      ),
    )
    popupWebView.bringToFront()
    popupWebView.requestFocus()
    onActiveWebViewChanged(popupWebView)
    transport.webView = popupWebView
    resultMsg.sendToTarget()
    return true
  }

  override fun onCloseWindow(window: WebView) {
    window.destroySpotifyLoginWebView()
    onActiveWebViewChanged(parentWebView)
  }

  private fun closePopupWebViews() {
    for (index in container.childCount - 1 downTo 0) {
      val child = container.getChildAt(index) as? WebView ?: continue
      if (child !== parentWebView) {
        child.destroySpotifyLoginWebView()
      }
    }
    onActiveWebViewChanged(parentWebView)
  }
}

internal fun isAllowedSpotifyAuthHost(url: String?): Boolean {
  val uri = runCatching { Uri.parse(url.orEmpty()) }.getOrNull() ?: return false
  val scheme = uri.scheme?.lowercase().orEmpty()
  if (scheme != "https" && scheme != "http") return false
  val host = uri.host?.lowercase()?.trimEnd('.').orEmpty()
  if (host.isEmpty()) return false
  return host == "spotify.com" ||
    host.endsWith(".spotify.com") ||
    host == "spotifycdn.com" ||
    host.endsWith(".spotifycdn.com") ||
    host == "google.com" ||
    host.endsWith(".google.com") ||
    host == "gstatic.com" ||
    host.endsWith(".gstatic.com") ||
    host == "googleusercontent.com" ||
    host.endsWith(".googleusercontent.com") ||
    host == "facebook.com" ||
    host.endsWith(".facebook.com") ||
    host == "fbcdn.net" ||
    host.endsWith(".fbcdn.net") ||
    host == "apple.com" ||
    host.endsWith(".apple.com") ||
    host == "appleid.cdn-apple.com" ||
    host == "recaptcha.net" ||
    host.endsWith(".recaptcha.net")
}

internal fun shouldOverrideSpotifyLoginUrl(
  view: WebView,
  url: String?,
  captureCookies: (String?) -> Boolean,
): Boolean {
  captureCookies(url)

  val targetUrl = url?.takeIf(String::isNotBlank) ?: return false
  if (targetUrl.isWebViewLoadableUrl()) {
    if (isAllowedSpotifyAuthHost(targetUrl)) return false
    runCatching {
      view.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
    }
    return true
  }

  targetUrl.intentBrowserFallbackUrl()?.let { fallbackUrl ->
    if (isAllowedSpotifyAuthHost(fallbackUrl)) {
      view.loadUrl(fallbackUrl)
    } else {
      runCatching {
        view.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))
      }
    }
    return true
  }
  return true
}

internal fun String.isWebViewLoadableUrl(): Boolean {
  val scheme = runCatching { Uri.parse(this).scheme?.lowercase() }.getOrNull()
  return scheme == "https" || scheme == "http"
}

internal fun String.intentBrowserFallbackUrl(): String? =
  runCatching { Intent.parseUri(this, Intent.URI_INTENT_SCHEME) }
    .getOrNull()
    ?.getStringExtra("browser_fallback_url")
    ?.takeIf { it.isWebViewLoadableUrl() }

internal fun readSpotifyCookies(
  cookieManager: CookieManager,
  currentUrl: String?,
): Map<String, String> {
  val urls =
    linkedSetOf(
      "https://open.spotify.com",
      "https://accounts.spotify.com",
      "https://spotify.com",
    )
  currentUrl?.toSpotifyCookieOrigin()?.let(urls::add)
  val cookies = linkedMapOf<String, String>()
  cookieManager.flush()
  urls.forEach { url ->
    cookieManager
      .getCookie(url)
      ?.split(";")
      ?.map(String::trim)
      ?.filter(String::isNotBlank)
      ?.forEach { part ->
        val separator = part.indexOf('=')
        if (separator <= 0) return@forEach
        val key = part.substring(0, separator).trim()
        val value = part.substring(separator + 1).trim()
        if (key.isNotBlank()) {
          cookies[key] = value
        }
      }
  }
  return cookies
}

internal fun String.toSpotifyCookieOrigin(): String? {
  val uri = runCatching { Uri.parse(this) }.getOrNull() ?: return null
  val host = uri.host?.lowercase() ?: return null
  if (host != "spotify.com" && !host.endsWith(".spotify.com")) return null
  val scheme =
    uri.scheme?.takeIf {
      it.equals("https", ignoreCase = true) || it.equals("http", ignoreCase = true)
    } ?: "https"
  return "$scheme://$host"
}
