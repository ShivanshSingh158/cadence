package echo.music.iad1tya.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.http.SslError
import android.os.Message
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.edit
import androidx.navigation.NavController
import com.music.innertube.YouTube
import com.music.innertube.utils.parseCookieString
import echo.music.iad1tya.BuildConfig
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.AccountChannelHandleKey
import echo.music.iad1tya.constants.AccountEmailKey
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.constants.DataSyncIdKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.SavedAccountsKey
import echo.music.iad1tya.constants.VisitorDataKey
import echo.music.iad1tya.models.AccountData
import echo.music.iad1tya.models.isSameAccount
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.utils.clearGoogleWebAuthCookies
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

// Strict domain suffix match: rejects phishing domains like google.evil.com or youtube.phishing.xyz
private val ALLOWED_LOGIN_HOSTS_REGEX =
  Regex(
    """^(?:[a-z0-9-]+\.)*(?:google\.com|google\.[a-z]{2,3}|google\.co\.[a-z]{2}|google\.com\.[a-z]{2}|youtube\.com|gstatic\.com|googleusercontent\.com|googleapis\.com|googlevideo\.com|g\.co)$""",
    RegexOption.IGNORE_CASE,
  )

private fun isAllowedLoginHost(host: String): Boolean {
  val normalized = host.trim().lowercase().trimEnd('.')
  if (normalized.isEmpty()) return false
  return ALLOWED_LOGIN_HOSTS_REGEX.matches(normalized)
}

private fun hasUsableYouTubeAuthCookie(cookie: String?): Boolean {
  if (cookie.isNullOrBlank()) return false
  return "SAPISID" in parseCookieString(cookie)
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class, DelicateCoroutinesApi::class)
@Composable
fun LoginScreen(navController: NavController) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var visitorData by remember { mutableStateOf("") }
  var dataSyncId by remember { mutableStateOf("") }
  var innerTubeCookie by rememberPreference(InnerTubeCookieKey, "")
  var accountName by rememberPreference(AccountNameKey, "")
  var accountEmail by rememberPreference(AccountEmailKey, "")
  var accountChannelHandle by rememberPreference(AccountChannelHandleKey, "")
  var savedAccountsJson by rememberPreference(SavedAccountsKey, "[]")
  var hasCompletedLogin by remember { mutableStateOf(false) }

  var isValidatingAuth by remember { mutableStateOf(false) }
  var authErrorMessage by remember { mutableStateOf<String?>(null) }
  var pageProgress by remember { mutableIntStateOf(0) }
  var webViewUnavailable by remember { mutableStateOf(false) }

  var webView by remember { mutableStateOf<WebView?>(null) }

  DisposableEffect(Unit) {
    onDispose {
      webView?.let { wv ->
        runCatching {
          wv.stopLoading()
          wv.loadUrl("about:blank")
          (wv.parent as? ViewGroup)?.removeView(wv)
          wv.destroy()
        }
      }
      webView = null
    }
  }

  fun processSuccessfulAuth(capturedCookie: String) {
    if (hasCompletedLogin || isValidatingAuth) return
    isValidatingAuth = true
    authErrorMessage = null

    coroutineScope.launch {
      // Wait briefly so async JS evaluation for VISITOR_DATA & DATASYNC_ID completes
      var waitedMs = 0
      while ((visitorData.isBlank() || dataSyncId.isBlank()) && waitedMs < 3_500) {
        delay(200)
        waitedMs += 200
      }

      YouTube.cookie = capturedCookie
      YouTube.dataSyncId = dataSyncId
      YouTube.visitorData = visitorData

      Timber.d("Login: Validating accountInfo (hasVisitor=${visitorData.isNotBlank()}, hasSyncId=${dataSyncId.isNotBlank()})")

      YouTube.accountInfo()
        .onSuccess { info ->
          hasCompletedLogin = true
          innerTubeCookie = capturedCookie
          accountName = info.name
          accountEmail = info.email.orEmpty()
          accountChannelHandle = info.channelHandle.orEmpty()

          val newAccount =
            AccountData(
              name = info.name,
              email = info.email.orEmpty(),
              channelHandle = info.channelHandle.orEmpty(),
              cookie = capturedCookie,
              visitorData = visitorData,
              dataSyncId = dataSyncId,
              avatarUrl = info.thumbnailUrl.orEmpty(),
            )
          val accounts =
            try {
                Json.decodeFromString<List<AccountData>>(savedAccountsJson)
              } catch (e: Exception) {
                emptyList()
              }
              .toMutableList()
          accounts.removeAll { acc -> acc.isSameAccount(newAccount) }
          accounts.add(newAccount)
          val encodedAccounts = Json.encodeToString(accounts)

          // Atomically persist active session AND savedAccounts list together so a newly
          // added account or its fresh dataSyncId/visitorData can never be lost or mixed.
          context.dataStore.edit { prefs ->
            prefs[InnerTubeCookieKey] = capturedCookie
            if (visitorData.isNotBlank()) prefs[VisitorDataKey] = visitorData
            else prefs.remove(VisitorDataKey)
            if (dataSyncId.isNotBlank()) prefs[DataSyncIdKey] = dataSyncId
            else prefs.remove(DataSyncIdKey)
            prefs[AccountNameKey] = info.name
            prefs[AccountEmailKey] = info.email.orEmpty()
            prefs[AccountChannelHandleKey] = info.channelHandle.orEmpty()
            prefs[SavedAccountsKey] = encodedAccounts
          }
          savedAccountsJson = encodedAccounts

          Timber.d("Login: Successfully logged in as ${info.name}, navigating back...")

          webView?.apply {
            stopLoading()
            clearHistory()
            clearCache(true)
            clearFormData()
          }

          android.widget.Toast.makeText(
              context,
              "Logged in as ${info.name}",
              android.widget.Toast.LENGTH_SHORT,
            )
            .show()

          if (!navController.navigateUp()) {
            navController.backToMain()
          }
        }
        .onFailure { error ->
          Timber.e(error, "Login: accountInfo() failed — refusing to save broken placeholder account")
          isValidatingAuth = false
          authErrorMessage = "Could not fetch your Google profile yet. Please wait a second and tap Retry."
        }
    }
  }

  Column(
    modifier = Modifier.windowInsetsPadding(LocalPlayerAwareWindowInsets.current).fillMaxSize(),
  ) {
    TopAppBar(
      title = { Text(stringResource(R.string.login)) },
      navigationIcon = {
        IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
          Icon(painterResource(R.drawable.arrow_back), contentDescription = "Back")
        }
      },
    )
    if (pageProgress in 1..99 && !webViewUnavailable) {
      LinearProgressIndicator(
        progress = { pageProgress / 100f },
        modifier = Modifier.fillMaxWidth(),
      )
    }

    if (webViewUnavailable) {
      androidx.compose.foundation.layout.Box(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
        contentAlignment = androidx.compose.ui.Alignment.Center,
      ) {
        Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
          Text("Android System WebView is unavailable or outdated. Update it in Google Play to sign in.")
          androidx.compose.material3.TextButton(onClick = { navController.navigateUp() }) {
            Text("Go back")
          }
        }
      }
    } else {
      AndroidView(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        factory = { webViewContext ->
          val instance =
            try {
              WebView(webViewContext)
            } catch (e: Throwable) {
              Timber.e(e, "Login WebView unavailable")
              webViewUnavailable = true
              return@AndroidView android.view.View(webViewContext)
            }
          instance.apply {
            webViewClient =
              object : WebViewClient() {
                override fun onRenderProcessGone(
                  view: WebView?,
                  detail: RenderProcessGoneDetail?,
                ): Boolean {
                  Timber.e("Login WebView renderer terminated (didCrash=${detail?.didCrash()})")
                  runCatching {
                    if (view != null) {
                      (view.parent as? ViewGroup)?.removeView(view)
                      view.destroy()
                    }
                  }
                  webView = null
                  isValidatingAuth = false
                  authErrorMessage = "Browser engine restarted due to low memory. Tap Retry to continue signing in."
                  return true
                }

                override fun onReceivedError(
                  view: WebView?,
                  request: WebResourceRequest?,
                  error: WebResourceError?,
                ) {
                  if (request?.isForMainFrame == true) {
                    isValidatingAuth = false
                    authErrorMessage = "Couldn't load Google sign-in (${error?.description ?: "network error"}). Check your connection and tap Retry."
                  }
                }

                override fun onReceivedSslError(
                  view: WebView?,
                  handler: SslErrorHandler?,
                  error: SslError?,
                ) {
                  handler?.cancel()
                  isValidatingAuth = false
                  authErrorMessage = "Secure connection to Google failed. Please check your date/time or network."
                }

                override fun shouldOverrideUrlLoading(
                  view: WebView,
                  request: WebResourceRequest,
                ): Boolean {
                  val url = request.url ?: return false
                  val host = url.host?.lowercase().orEmpty()
                  val scheme = url.scheme?.lowercase().orEmpty()

                  if (scheme != "http" && scheme != "https") {
                    try {
                      context.startActivity(Intent(Intent.ACTION_VIEW, url))
                    } catch (e: Exception) {
                      Timber.w(e, "Cannot open scheme: $url")
                    }
                    return true
                  }

                  if (isAllowedLoginHost(host)) {
                    return false
                  }

                  try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, url))
                  } catch (e: Exception) {
                    Timber.w(e, "Cannot open external URL: $url")
                  }
                  return true
                }

                override fun onPageFinished(view: WebView, url: String?) {
                  pageProgress = 100
                  if (url?.contains("youtube.com") == true) {
                    evaluateJavascript(
                      "(function() { return (window.yt && window.yt.config_) ? window.yt.config_.VISITOR_DATA : ''; })();",
                    ) { value ->
                      val unquoted = value?.removeSurrounding("\"")
                      if (!unquoted.isNullOrEmpty() && unquoted != "null") {
                        visitorData = unquoted
                      }
                    }
                    evaluateJavascript(
                      "(function() { return (window.yt && window.yt.config_) ? window.yt.config_.DATASYNC_ID : ''; })();",
                    ) { value ->
                      val unquoted = value?.removeSurrounding("\"")
                      if (!unquoted.isNullOrEmpty() && unquoted != "null") {
                        dataSyncId = unquoted.substringBefore("||")
                      }
                    }
                  }

                  val cm = CookieManager.getInstance()
                  cm.flush()
                  val musicCookie = cm.getCookie("https://music.youtube.com")
                  val ytCookie = cm.getCookie("https://www.youtube.com")
                  val currentCookie =
                    if (!url.isNullOrEmpty()) cm.getCookie(url) else null
                  val effectiveCookie =
                    listOfNotNull(musicCookie, ytCookie, currentCookie)
                      .firstOrNull { hasUsableYouTubeAuthCookie(it) }

                  val hasAuthToken = effectiveCookie != null
                  val isYouTube = url?.contains("youtube.com") == true

                  // Require SAPISID so saved sessions always match MainActivity / SyncUtils checks.
                  if (isYouTube && hasAuthToken && !hasCompletedLogin) {
                    processSuccessfulAuth(effectiveCookie!!)
                  }
                }
              }

            webChromeClient =
              object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                  pageProgress = newProgress
                }

                override fun onCreateWindow(
                  view: WebView?,
                  isDialog: Boolean,
                  isUserGesture: Boolean,
                  resultMsg: Message?,
                ): Boolean {
                  val href = view?.hitTestResult?.extra
                  if (!href.isNullOrBlank() && (href.startsWith("https://") || href.startsWith("http://"))) {
                    view.post { view.loadUrl(href) }
                  }
                  return false
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                  if (BuildConfig.DEBUG) {
                    Timber.d(
                      "Login WebView: ${consoleMessage?.message()} [${consoleMessage?.sourceId()}:${consoleMessage?.lineNumber()}]",
                    )
                  }
                  return super.onConsoleMessage(consoleMessage)
                }
              }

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
              mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW

              // Mask embedded WebView signature so Google 2FA and modern auth flows execute without
              // rejection
              val defaultUa = userAgentString ?: WebSettings.getDefaultUserAgent(context)
              userAgentString =
                defaultUa.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
            }

            addJavascriptInterface(
              object {
                @JavascriptInterface
                fun onRetrieveVisitorData(newVisitorData: String?) {
                  if (!newVisitorData.isNullOrEmpty() && newVisitorData != "null") {
                    coroutineScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                      visitorData = newVisitorData
                    }
                  }
                }

                @JavascriptInterface
                fun onRetrieveDataSyncId(newDataSyncId: String?) {
                  if (!newDataSyncId.isNullOrEmpty() && newDataSyncId != "null") {
                    val cleaned = newDataSyncId.substringBefore("||")
                    coroutineScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                      dataSyncId = cleaned
                    }
                  }
                }
              },
              "Android",
            )
            webView = this

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)
            clearGoogleWebAuthCookies()
            post {
              loadUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com")
            }
          }
        },
      )
    }
  }

  if (isValidatingAuth || authErrorMessage != null) {
    androidx.compose.foundation.layout.Box(
      modifier =
        Modifier.fillMaxSize()
          .windowInsetsPadding(LocalPlayerAwareWindowInsets.current),
      contentAlignment = androidx.compose.ui.Alignment.BottomCenter,
    ) {
      androidx.compose.material3.Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
        color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
      ) {
        androidx.compose.foundation.layout.Row(
          verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          if (isValidatingAuth) {
            androidx.compose.material3.CircularProgressIndicator(
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.width(12.dp))
            Text("Verifying your Google account…")
          } else if (authErrorMessage != null) {
            Text(
              text = authErrorMessage.orEmpty(),
              modifier = Modifier.weight(1f),
            )
            androidx.compose.material3.TextButton(
              onClick = {
                val cm = CookieManager.getInstance()
                cm.flush()
                val cookie =
                  listOfNotNull(
                      cm.getCookie("https://music.youtube.com"),
                      cm.getCookie("https://www.youtube.com"),
                    )
                    .firstOrNull { hasUsableYouTubeAuthCookie(it) }
                if (cookie != null) {
                  processSuccessfulAuth(cookie)
                } else {
                  authErrorMessage = null
                  webView?.loadUrl(
                    "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com",
                  )
                }
              },
            ) {
              Text("Retry")
            }
          }
        }
      }
    }
  }

  BackHandler(enabled = webView?.canGoBack() == true) { webView?.goBack() }
}
