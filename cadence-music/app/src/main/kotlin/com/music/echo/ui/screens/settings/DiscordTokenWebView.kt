package echo.music.iad1tya.ui.screens.settings

import android.annotation.SuppressLint
import android.content.Intent
import android.net.http.SslError
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import timber.log.Timber

private fun isAllowedDiscordAuthHost(host: String): Boolean {
  val h = host.trim().lowercase().trimEnd('.')
  return h == "discord.com" ||
    h.endsWith(".discord.com") ||
    h == "discordapp.com" ||
    h.endsWith(".discordapp.com") ||
    h == "hcaptcha.com" ||
    h.endsWith(".hcaptcha.com") ||
    h == "cloudflare.com" ||
    h.endsWith(".cloudflare.com")
}

private fun isDiscordTokenOrigin(url: String?): Boolean {
  if (url.isNullOrBlank()) return false
  val uri = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return false
  val host = uri.host?.lowercase().orEmpty()
  val path = uri.path.orEmpty()
  return (host == "discord.com" || host == "ptb.discord.com" || host == "canary.discord.com") &&
    (path.startsWith("/channels") || path.startsWith("/app"))
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DiscordTokenWebView(onTokenExtracted: (String) -> Unit) {
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var pageProgress by remember { mutableIntStateOf(0) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var retryNonce by remember { mutableIntStateOf(0) }

  DisposableEffect(retryNonce) {
    onDispose {
      webViewRef?.let { wv ->
        runCatching {
          wv.stopLoading()
          wv.loadUrl("about:blank")
          (wv.parent as? ViewGroup)?.removeView(wv)
          wv.destroy()
        }
      }
      webViewRef = null
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    if (pageProgress in 1..99 && errorMessage == null) {
      LinearProgressIndicator(
        progress = { pageProgress / 100f },
        modifier = Modifier.fillMaxWidth(),
      )
    }

    if (errorMessage != null) {
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(errorMessage.orEmpty())
          TextButton(
            onClick = {
              errorMessage = null
              pageProgress = 0
              retryNonce++
            },
          ) {
            Text("Retry")
          }
        }
      }
    } else {
      androidx.compose.runtime.key(retryNonce) {
        AndroidView(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          factory = { context ->
            val instance =
              try {
                WebView(context)
              } catch (e: Throwable) {
                Timber.e(e, "Discord WebView unavailable")
                errorMessage = "Android System WebView is unavailable or outdated. Update it in Google Play to continue."
                return@AndroidView View(context)
              }
            instance.apply {
              // Match dark app canvas before Discord paints so zero #FFFFFF flash appears.
              setBackgroundColor(android.graphics.Color.BLACK)
              layoutParams =
                ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
              settings.javaScriptEnabled = true
              settings.domStorageEnabled = true
              settings.loadWithOverviewMode = true
              settings.useWideViewPort = true
              settings.allowFileAccess = false
              settings.allowContentAccess = false
              settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
              val defaultUa = settings.userAgentString ?: WebSettings.getDefaultUserAgent(context)
              settings.userAgentString =
                defaultUa.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+\\s*"), "")

              addJavascriptInterface(
                object : Any() {
                  @JavascriptInterface
                  fun onToken(token: String?) {
                    val cleanToken = token?.replace("\"", "")?.trim().orEmpty()
                    if (cleanToken.isBlank() || cleanToken == "null" || cleanToken.any(Char::isWhitespace)) {
                      return
                    }
                    post {
                      // Only accept tokens extracted from an authenticated discord.com origin.
                      if (isDiscordTokenOrigin(url)) {
                        onTokenExtracted(cleanToken)
                      }
                    }
                  }
                },
                "DiscordInterface",
              )

              webChromeClient =
                object : WebChromeClient() {
                  override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    pageProgress = newProgress
                  }
                }
              webViewClient =
                object : WebViewClient() {
                  override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                  ): Boolean {
                    Timber.e("Discord WebView renderer terminated (didCrash=${detail?.didCrash()})")
                    runCatching {
                      if (view != null) {
                        (view.parent as? ViewGroup)?.removeView(view)
                        view.destroy()
                      }
                    }
                    webViewRef = null
                    errorMessage = "Browser engine restarted due to low memory. Tap Retry to continue."
                    return true
                  }

                  override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                  ) {
                    if (request?.isForMainFrame == true) {
                      errorMessage = "Couldn't load Discord (${error?.description ?: "network error"})."
                    }
                  }

                  override fun onReceivedSslError(
                    view: WebView?,
                    handler: SslErrorHandler?,
                    error: SslError?,
                  ) {
                    handler?.cancel()
                    errorMessage = "Secure connection to Discord failed. Check your network or device clock."
                  }

                  override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest,
                  ): Boolean {
                    val reqUrl = request.url ?: return false
                    val scheme = reqUrl.scheme?.lowercase().orEmpty()
                    val host = reqUrl.host?.lowercase().orEmpty()
                    if (scheme == "https" && isAllowedDiscordAuthHost(host)) {
                      return false
                    }
                    if (scheme == "https" || scheme == "http") {
                      runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, reqUrl))
                      }
                    }
                    return true
                  }

                  override fun onPageFinished(view: WebView, url: String) {
                    super.onPageFinished(view, url)
                    pageProgress = 100
                    if (isDiscordTokenOrigin(url)) {
                      view.evaluateJavascript(
                        """
                        (function() {
                            try {
                                var iframe = document.createElement('iframe');
                                document.head.append(iframe);
                                var pd = Object.getOwnPropertyDescriptor(iframe.contentWindow, 'localStorage');
                                iframe.remove();
                                Object.defineProperty(window, 'localStorage', pd);
                                var t = window.localStorage.getItem('token');
                                if (t) {
                                    DiscordInterface.onToken(t);
                                }
                            } catch(e) {
                                DiscordInterface.onToken(null);
                            }
                        })();
                        """
                          .trimIndent(),
                        null,
                      )
                    }
                  }
                }
              webViewRef = this
              loadUrl("https://discord.com/login")
            }
          },
          update = { _ -> },
        )
      }
    }
  }
}
