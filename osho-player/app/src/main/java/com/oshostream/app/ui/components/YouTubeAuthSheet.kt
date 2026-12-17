package com.oshostream.app.ui.components

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import com.oshostream.app.data.remote.InnerTubeSessionManager
import com.oshostream.app.ui.theme.OshoColors

/**
 * Full-screen, keyboard-aware WebView dialog for connecting a user's YouTube account via mobile
 * Google Sign-In. Captures `SAPISID` cookies across SPA history transitions (`doUpdateVisitedHistory`)
 * and page completions, encrypts locally via Android Keystore, and never runs inside nested sheets.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeAuthSheet(
    onCookiesCaptured: (cookieHeader: String, label: String) -> Unit,
    onDismiss: () -> Unit
) {
    var capturedOnce by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentHost by remember { mutableStateOf("accounts.google.com") }
    var pageProgress by remember { mutableIntStateOf(10) }
    var statusHint by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }

    fun mergeYouTubeCookies(cm: CookieManager): String {
        val parts = LinkedHashMap<String, String>()
        listOf("https://www.youtube.com", "https://m.youtube.com").forEach { domain ->
            cm.getCookie(domain).orEmpty().split(";").forEach { raw ->
                val pair = raw.trim()
                val eq = pair.indexOf('=')
                if (eq > 0) {
                    parts[pair.substring(0, eq).trim()] = pair.substring(eq + 1).trim()
                }
            }
        }
        return parts.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun tryFinalizeConnection(view: WebView?, manualVerify: Boolean = false) {
        if (capturedOnce) return
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        val cookieStr = mergeYouTubeCookies(cm)
        val sapisid = InnerTubeSessionManager.extractSapisidFromCookies(cookieStr)
        if (sapisid.isNullOrBlank()) {
            if (manualVerify) {
                statusHint = "Finish signing in on Google first — cookies aren't ready yet."
            }
            return
        }
        capturedOnce = true
        runCatching { cm.flush() }
        if (view == null) {
            onCookiesCaptured(cookieStr, "YouTube Account")
            onDismiss()
            return
        }
        view.evaluateJavascript(
            """
            (function(){
              try {
                var cfg = window.ytcfg && window.ytcfg.data_ ? window.ytcfg.data_ : {};
                return cfg.ACCOUNT_NAME || cfg.SESSION_INDEX || "YouTube Account";
              } catch(e){ return "YouTube Account"; }
            })();
            """.trimIndent()
        ) { rawLabel ->
            val cleanLabel = rawLabel?.trim('"')?.takeIf { it.isNotBlank() && it != "null" }
                ?: "YouTube Account"
            onCookiesCaptured(cookieStr, cleanLabel)
            onDismiss()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            val wv = webViewRef
            if (wv != null && wv.canGoBack()) {
                wv.goBack()
            } else {
                onDismiss()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(OshoColors.CanvasObsidian)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Compact browser header bar — Center has weight(1f) so buttons never clip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = {
                        val wv = webViewRef
                        if (wv != null && wv.canGoBack()) wv.goBack() else onDismiss()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (canGoBack) "Back" else "Close",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = OshoColors.SuccessEmerald,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Sign in to YouTube",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "$currentHost • Stored encrypted on device",
                        color = OshoColors.TextTertiary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reload",
                        tint = OshoColors.TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (pageProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { pageProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp),
                    color = OshoColors.AccentPrimary,
                    trackColor = OshoColors.SurfaceCardL1
                )
            } else {
                HorizontalDivider(color = OshoColors.DividerHairline, thickness = 0.5.dp)
            }

            // Full-bleed edge-to-edge WebView (no inner rounded clipping hiding "Next" CTA)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(OshoColors.CanvasObsidian)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            webViewRef = this
                            setBackgroundColor(0xFF0E0E10.toInt())
                            runCatching {
                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(true)
                                cm.setAcceptThirdPartyCookies(this, true)
                            }
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            // Preserve native mobile Android Chrome layout while removing "; wv" marker
                            val defaultUa = settings.userAgentString.orEmpty()
                            settings.userAgentString = if (defaultUa.isNotBlank()) {
                                defaultUa.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
                            } else {
                                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Mobile Safari/537.36"
                            }
                            isVerticalScrollBarEnabled = true
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: android.graphics.Bitmap?
                                ) {
                                    super.onPageStarted(view, url, favicon)
                                    val curUrl = url.orEmpty()
                                    runCatching { curUrl.toUri().host }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                                        currentHost = it
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    statusHint = null
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean
                                ) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    canGoBack = view?.canGoBack() == true
                                    val curUrl = url.orEmpty()
                                    runCatching { curUrl.toUri().host }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                                        currentHost = it
                                    }
                                    if (curUrl.contains("youtube.com")) {
                                        tryFinalizeConnection(view, manualVerify = false)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    canGoBack = view?.canGoBack() == true
                                    val curUrl = url.orEmpty()
                                    runCatching { curUrl.toUri().host }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                                        currentHost = it
                                    }
                                    if (curUrl.contains("youtube.com")) {
                                        tryFinalizeConnection(view, manualVerify = false)
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: android.webkit.RenderProcessGoneDetail?
                                ): Boolean {
                                    statusHint = "Browser session reset — tap Refresh or close to retry."
                                    return true
                                }
                            }
                            loadUrl(
                                "https://accounts.google.com/ServiceLogin?service=youtube&passive=true&continue=https%3A%2F%2Fm.youtube.com%2F%3Fapp%3Dm&hl=en"
                            )
                        }
                    }
                )
            }

            HorizontalDivider(color = OshoColors.DividerHairline, thickness = 0.5.dp)

            // Compact bottom bar with privacy note & manual verify CTA
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OshoColors.SurfaceCardL1)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnimatedVisibility(visible = !statusHint.isNullOrBlank()) {
                    Text(
                        text = statusHint.orEmpty(),
                        color = OshoColors.OfflineAmber,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Secondary account supported • No ads inside Cadence",
                        color = OshoColors.TextTertiary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    )
                    Surface(
                        color = OshoColors.SurfaceElevatedL2,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(0.8.dp, OshoColors.DividerHairline, CircleShape)
                            .clickable { tryFinalizeConnection(webViewRef, manualVerify = true) }
                    ) {
                        Text(
                            text = "Verify & Finish",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
