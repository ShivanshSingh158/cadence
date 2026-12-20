package com.oshostream.app.data.remote

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Manages InnerTube identity, session rotation, anti-bot attestation, and strict isolation between:
 * 1. Anonymous Guest Session (`visitorData` + headless `poToken`) — used for catalog discovery,
 *    search, Trending, `/next` continuations, and CDN/RSS helpers.
 * 2. Opt-In Google Account Session (Keystore-encrypted `SAPISID` cookies + `SAPISIDHASH`) —
 *    strictly gated to user-requested personal feeds (`FEwhat_to_watch`, `FEsubscriptions`,
 *    `FEhistory`, `WL`, Premium/age-gated streams, and opted-in Tier 4 telemetry/mutations).
 */
class InnerTubeSessionManager(
  private val httpClient: OkHttpClient,
  private val appContext: Context? = null,
  private val prefsName: String = "cadence_innertube_session",
) {
  companion object {
    const val DEFAULT_WEB_USER_AGENT =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Safari/537.36"
    const val DEFAULT_WEB_CLIENT_VERSION = "2.20250501.00.00"
    const val DEFAULT_WEB_REMIX_VERSION = "1.20250501.01.00"
    const val DEFAULT_ANDROID_VR_VERSION = "1.65.10"
    const val DEFAULT_IOS_VERSION = "20.11.6"
    const val DEFAULT_TVHTML5_VERSION = "7.20250501.16.00"
    const val DEFAULT_MWEB_VERSION = "2.20250501.00.00"

    private const val KEYSTORE_ALIAS = "cadence_yt_cookie_aes_v1"
    private const val PREF_VISITOR_DATA = "guest_visitor_data"
    private const val PREF_VISITOR_FETCHED_AT = "guest_visitor_fetched_at"
    private const val PREF_COOKIE_ENC = "yt_cookie_enc_v1"
    private const val PREF_YT_ACCOUNT_LABEL = "yt_account_label"
    private const val PREF_READ_SYNC_ENABLED = "yt_read_sync_enabled"
    private const val PREF_WRITE_SYNC_ENABLED = "yt_write_sync_enabled"
    private const val PREF_PO_TOKEN_VALUE = "guest_pot_value"
    private const val PREF_PO_TOKEN_VISITOR = "guest_pot_visitor"
    private const val PREF_PO_TOKEN_AT = "guest_pot_at"
    private const val PREF_CLIENT_VERSIONS_JSON = "client_version_overrides"

    private const val VISITOR_TTL_MS = 12L * 3_600_000L
    private const val PO_TOKEN_TTL_MS = 6L * 3_600_000L
    private const val PO_TOKEN_MINT_TIMEOUT_MS = 8_000L
    private const val PO_TOKEN_FAILURE_COOLDOWN_MS = 120_000L
    private const val MAX_PER_VIDEO_PO_TOKENS = 128

    private val VISITOR_DATA_HTML_REGEX = Regex("\"(Cg[A-Za-z0-9_\\-=%]{10,})\"")
    private val YOUTUBE_COOKIE_SCOPES =
      listOf(
        "https://www.youtube.com",
        "https://music.youtube.com",
        "https://m.youtube.com",
        "https://youtube.com",
        "https://accounts.google.com",
      )

    /**
     * Computes standard InnerTube `Authorization` header: `SAPISIDHASH <epochSec>_<sha1("$epochSec
     * $sapisid $origin")>`
     */
    fun computeSapisidHash(
      sapisid: String,
      origin: String = "https://www.youtube.com",
      epochSeconds: Long = System.currentTimeMillis() / 1000L,
    ): String {
      val clean = sapisid.trim()
      if (clean.isBlank()) return ""
      val payload = "$epochSeconds $clean $origin"
      val digest = MessageDigest.getInstance("SHA-1").digest(payload.toByteArray(Charsets.UTF_8))
      val hex = digest.joinToString("") { "%02x".format(it) }
      return "SAPISIDHASH ${epochSeconds}_$hex"
    }

    fun extractSapisidFromCookies(cookieHeader: String): String? {
      if (cookieHeader.isBlank()) return null
      val parts = cookieHeader.split(';')
      var primary: String? = null
      var fallback3p: String? = null
      var fallback1p: String? = null
      for (raw in parts) {
        val eq = raw.indexOf('=')
        if (eq <= 0) continue
        val k = raw.substring(0, eq).trim()
        val v = raw.substring(eq + 1).trim()
        if (v.isBlank()) continue
        when (k) {
          "SAPISID" -> primary = v
          "__Secure-3PAPISID" -> fallback3p = v
          "__Secure-1PAPISID" -> fallback1p = v
        }
      }
      return primary ?: fallback3p ?: fallback1p
    }
  }

  private val jsonCodec = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }
  private val prefs by lazy {
    appContext?.applicationContext?.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
  }

  private val visitorMutex = Mutex()
  private val poTokenMutex = Mutex()
  private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Volatile private var poTokenCooldownUntilMs: Long = 0L

  @Volatile private var memoryVisitorData: String? = null

  @Volatile private var memoryVisitorFetchedAt: Long = 0L

  @Volatile private var memoryCookieHeader: String? = null

  @Volatile private var memoryAccountLabel: String? = null

  @Volatile private var memoryReadSyncEnabled: Boolean = true

  @Volatile private var memoryWriteSyncEnabled: Boolean = false

  @Volatile private var memoryPoToken: String? = null

  @Volatile private var memoryPoTokenVisitor: String? = null

  @Volatile private var memoryPoTokenAt: Long = 0L

  private val perVideoPoTokens = ConcurrentHashMap<String, Pair<String, Long>>()
  private val clientVersionOverrides = ConcurrentHashMap<String, String>()

  init {
    prefs?.getString(PREF_CLIENT_VERSIONS_JSON, null)?.let { raw ->
      updateClientVersionOverrides(raw)
    }
  }

  fun getClientVersion(clientKey: String, defaultVersion: String): String =
    clientVersionOverrides[clientKey]?.takeIf { it.isNotBlank() } ?: defaultVersion

  fun updateClientVersionOverrides(rawJson: String) {
    if (rawJson.isBlank()) return
    runCatching {
      val obj = jsonCodec.parseToJsonElement(rawJson).jsonObject
      obj.forEach { (k, v) ->
        v.jsonPrimitive.content
          .takeIf { it.isNotBlank() }
          ?.let { ver -> clientVersionOverrides[k] = ver }
      }
      prefs?.edit()?.putString(PREF_CLIENT_VERSIONS_JSON, rawJson)?.apply()
    }
  }

  fun getCachedVisitorData(): String? {
    val now = System.currentTimeMillis()
    val mem = memoryVisitorData
    if (!mem.isNullOrBlank() && now - memoryVisitorFetchedAt < VISITOR_TTL_MS) return mem
    val stored = prefs?.getString(PREF_VISITOR_DATA, null)?.takeIf { it.isNotBlank() }
    val at = prefs?.getLong(PREF_VISITOR_FETCHED_AT, 0L) ?: 0L
    if (!stored.isNullOrBlank() && now - at < VISITOR_TTL_MS) {
      memoryVisitorData = stored
      memoryVisitorFetchedAt = at
      return stored
    }
    return null
  }

  suspend fun getOrFetchVisitorData(forceRefresh: Boolean = false): String? {
    if (!forceRefresh) {
      getCachedVisitorData()?.let {
        return it
      }
    }
    return visitorMutex.withLock {
      if (!forceRefresh) {
        getCachedVisitorData()?.let {
          return@withLock it
        }
      }
      val fetched =
        withContext(Dispatchers.IO) { fetchVisitorDataFromEndpoint() ?: fetchVisitorDataFromHtml() }
      if (!fetched.isNullOrBlank()) {
        val now = System.currentTimeMillis()
        memoryVisitorData = fetched
        memoryVisitorFetchedAt = now
        prefs
          ?.edit()
          ?.putString(PREF_VISITOR_DATA, fetched)
          ?.putLong(PREF_VISITOR_FETCHED_AT, now)
          ?.apply()
      }
      fetched
    }
  }

  /**
   * Clears cached guest visitorData and minted PoTokens so the next request rotates cleanly to a
   * fresh anonymous InnerTube session after bot-check/LOGIN_REQUIRED errors.
   */
  fun invalidateGuestSession() {
    memoryVisitorData = null
    memoryVisitorFetchedAt = 0L
    memoryPoToken = null
    memoryPoTokenVisitor = null
    memoryPoTokenAt = 0L
    perVideoPoTokens.clear()
    prefs
      ?.edit()
      ?.remove(PREF_VISITOR_DATA)
      ?.remove(PREF_VISITOR_FETCHED_AT)
      ?.remove(PREF_PO_TOKEN_VALUE)
      ?.remove(PREF_PO_TOKEN_VISITOR)
      ?.remove(PREF_PO_TOKEN_AT)
      ?.apply()
  }

  private fun fetchVisitorDataFromEndpoint(): String? =
    runCatching {
        val bodyJson =
          buildJsonObject {
              putJsonObject("context") {
                putJsonObject("client") {
                  put("clientName", "WEB")
                  put("clientVersion", getClientVersion("WEB", DEFAULT_WEB_CLIENT_VERSION))
                  put("hl", "en")
                  put("gl", "US")
                }
              }
            }
            .toString()
        val req =
          Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
            .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("User-Agent", DEFAULT_WEB_USER_AGENT)
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          val raw = resp.body?.string().orEmpty()
          if (raw.isBlank()) return@use null
          val root = jsonCodec.parseToJsonElement(raw).jsonObject
          root["responseContext"]?.jsonObject?.get("visitorData")?.jsonPrimitive?.content?.takeIf {
            it.isNotBlank()
          }
        }
      }
      .getOrNull()

  private fun fetchVisitorDataFromHtml(): String? =
    runCatching {
        val req =
          Request.Builder()
            .url("https://www.youtube.com/sw.js_data")
            .header("User-Agent", DEFAULT_WEB_USER_AGENT)
            .build()
        httpClient.newCall(req).execute().use { resp ->
          val raw = resp.body?.string().orEmpty()
          val m = VISITOR_DATA_HTML_REGEX.find(raw)
          m?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        }
      }
      .getOrNull()

  // -------------------------------------------------------------------------
  // Opt-In Google Cookie Auth (Keystore AES-GCM Encrypted)
  // -------------------------------------------------------------------------

  fun isAccountLinked(): Boolean = !getCookieHeaderSync().isNullOrBlank()

  fun isReadSyncEnabled(): Boolean =
    prefs?.getBoolean(PREF_READ_SYNC_ENABLED, memoryReadSyncEnabled) ?: memoryReadSyncEnabled

  fun setReadSyncEnabled(enabled: Boolean) {
    memoryReadSyncEnabled = enabled
    prefs?.edit()?.putBoolean(PREF_READ_SYNC_ENABLED, enabled)?.apply()
  }

  fun isWriteSyncEnabled(): Boolean =
    prefs?.getBoolean(PREF_WRITE_SYNC_ENABLED, memoryWriteSyncEnabled) ?: memoryWriteSyncEnabled

  fun setWriteSyncEnabled(enabled: Boolean) {
    memoryWriteSyncEnabled = enabled
    prefs?.edit()?.putBoolean(PREF_WRITE_SYNC_ENABLED, enabled)?.apply()
  }

  fun getLinkedAccountLabel(): String =
    memoryAccountLabel
      ?: prefs?.getString(PREF_YT_ACCOUNT_LABEL, null)
      ?: if (isAccountLinked()) "YouTube Account Connected" else ""

  fun getCookieHeaderSync(): String? {
    memoryCookieHeader
      ?.takeIf { it.isNotBlank() }
      ?.let {
        return it
      }
    val enc = prefs?.getString(PREF_COOKIE_ENC, null)?.takeIf { it.isNotBlank() } ?: return null
    val decrypted = decryptSecret(enc)?.takeIf { it.isNotBlank() }
    if (decrypted != null) {
      memoryCookieHeader = decrypted
    }
    return decrypted
  }

  fun saveLinkedAccountCookies(cookieHeader: String, accountLabel: String = "YouTube Account") {
    val cleanCookie = cookieHeader.trim()
    if (extractSapisidFromCookies(cleanCookie).isNullOrBlank()) return
    memoryCookieHeader = cleanCookie
    memoryAccountLabel = accountLabel.ifBlank { "YouTube Account" }
    val encrypted = encryptSecret(cleanCookie) ?: return
    prefs
      ?.edit()
      ?.putString(PREF_COOKIE_ENC, encrypted)
      ?.putString(PREF_YT_ACCOUNT_LABEL, memoryAccountLabel)
      ?.apply()
  }

  fun disconnectAccountAndWipeCookies() {
    memoryCookieHeader = null
    memoryAccountLabel = null
    memoryReadSyncEnabled = true
    memoryWriteSyncEnabled = false
    prefs
      ?.edit()
      ?.remove(PREF_COOKIE_ENC)
      ?.remove(PREF_YT_ACCOUNT_LABEL)
      ?.putBoolean(PREF_WRITE_SYNC_ENABLED, false)
      ?.apply()
    val ctx = appContext
    if (ctx != null) {
      Handler(Looper.getMainLooper()).post {
        runCatching {
          val cm = CookieManager.getInstance()
          val cookieNames =
            listOf(
              "SAPISID",
              "__Secure-3PAPISID",
              "__Secure-1PAPISID",
              "SID",
              "HSID",
              "SSID",
              "APISID",
              "LOGIN_INFO",
              "__Secure-3PSID",
              "__Secure-1PSID",
            )
          for (origin in YOUTUBE_COOKIE_SCOPES) {
            val existing = cm.getCookie(origin).orEmpty()
            existing
              .split(';')
              .mapNotNull { part -> part.substringBefore('=').trim().takeIf { it.isNotBlank() } }
              .forEach { name ->
                cm.setCookie(origin, "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/")
              }
            for (name in cookieNames) {
              cm.setCookie(origin, "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/")
            }
          }
          cm.flush()
        }
      }
    }
  }

  /**
   * Builds optional auth headers strictly when [useAuthCookies] is explicitly requested by the
   * caller (never on anonymous bulk discovery/search/CDN paths).
   */
  fun buildAuthHeaders(
    origin: String = "https://www.youtube.com",
    useAuthCookies: Boolean,
  ): Map<String, String> {
    if (!useAuthCookies) return emptyMap()
    val cookie = getCookieHeaderSync() ?: return emptyMap()
    val sapisid = extractSapisidFromCookies(cookie) ?: return emptyMap()
    val hash = computeSapisidHash(sapisid, origin)
    if (hash.isBlank()) return emptyMap()
    return mapOf(
      "Cookie" to cookie,
      "Authorization" to hash,
      "X-Origin" to origin,
      "X-Goog-AuthUser" to "0",
    )
  }

  // -------------------------------------------------------------------------
  // Headless BotGuard PoToken Provider (via Android System WebView)
  // -------------------------------------------------------------------------

  fun getCachedPoToken(videoId: String? = null): String? {
    val now = System.currentTimeMillis()
    if (!videoId.isNullOrBlank()) {
      perVideoPoTokens[videoId]?.let { (tok, at) ->
        if (now - at < PO_TOKEN_TTL_MS && tok.isNotBlank()) return tok
      }
    }
    val activeVisitor = getCachedVisitorData().orEmpty()
    val memTok = memoryPoToken
    if (
      !memTok.isNullOrBlank() &&
        now - memoryPoTokenAt < PO_TOKEN_TTL_MS &&
        (activeVisitor.isBlank() || memoryPoTokenVisitor == activeVisitor)
    ) {
      return memTok
    }
    val storedTok = prefs?.getString(PREF_PO_TOKEN_VALUE, null)?.takeIf { it.isNotBlank() }
    val storedVis = prefs?.getString(PREF_PO_TOKEN_VISITOR, null).orEmpty()
    val storedAt = prefs?.getLong(PREF_PO_TOKEN_AT, 0L) ?: 0L
    if (
      !storedTok.isNullOrBlank() &&
        now - storedAt < PO_TOKEN_TTL_MS &&
        (activeVisitor.isBlank() || storedVis == activeVisitor)
    ) {
      memoryPoToken = storedTok
      memoryPoTokenVisitor = storedVis
      memoryPoTokenAt = storedAt
      return storedTok
    }
    return null
  }

  fun storePoToken(token: String, videoId: String? = null) {
    val clean = token.trim()
    if (clean.length < 16) return
    val now = System.currentTimeMillis()
    val vis = getCachedVisitorData().orEmpty()
    if (!videoId.isNullOrBlank()) {
      if (
        perVideoPoTokens.size >= MAX_PER_VIDEO_PO_TOKENS && !perVideoPoTokens.containsKey(videoId)
      ) {
        perVideoPoTokens.entries
          .minByOrNull { it.value.second }
          ?.key
          ?.let { perVideoPoTokens.remove(it) }
      }
      perVideoPoTokens[videoId] = clean to now
    }
    poTokenCooldownUntilMs = 0L
    memoryPoToken = clean
    memoryPoTokenVisitor = vis
    memoryPoTokenAt = now
    prefs
      ?.edit()
      ?.putString(PREF_PO_TOKEN_VALUE, clean)
      ?.putString(PREF_PO_TOKEN_VISITOR, vis)
      ?.putLong(PREF_PO_TOKEN_AT, now)
      ?.apply()
  }

  fun warmPoTokenInBackground(videoId: String? = null, allowPoTokenMint: Boolean = true) {
    if (!allowPoTokenMint) return
    if (appContext == null) return
    if (videoId.isNullOrBlank() || videoId.length < 6) return
    if (getCachedPoToken(videoId) != null) return
    if (System.currentTimeMillis() < poTokenCooldownUntilMs) return
    backgroundScope.launch { getOrMintPoToken(videoId, allowPoTokenMint = true) }
  }

  /**
   * Mints a BotGuard Proof-of-Origin (`poToken`) via a lightweight non-autoplay WebView that hooks
   * `/youtubei/v1/player` JSON payloads while blocking all `googlevideo.com`/image bytes so
   * MediaCodec video hardware and audio threads experience zero contention.
   */
  suspend fun getOrMintPoToken(videoId: String? = null, allowPoTokenMint: Boolean = true): String? {
    getCachedPoToken(videoId)?.let {
      return it
    }
    if (!allowPoTokenMint) return null
    val ctx = appContext ?: return null
    val now = System.currentTimeMillis()
    if (now < poTokenCooldownUntilMs) return null
    val safeVid = videoId?.takeIf { it.length >= 6 } ?: return null
    return poTokenMutex.withLock {
      getCachedPoToken(videoId)?.let {
        return@withLock it
      }
      if (System.currentTimeMillis() < poTokenCooldownUntilMs) {
        return@withLock null
      }
      val result = CompletableDeferred<String?>()
      val handler = Handler(Looper.getMainLooper())
      var webViewRef: WebView? = null
      val hookJs =
        """
                (function() {
                  if (window.__cadencePotHooked) return;
                  window.__cadencePotHooked = true;
                  function inspect(body) {
                    try {
                      var bodyText = null;
                      if (typeof body === 'string') {
                        bodyText = body;
                      } else if (body && body.byteLength) {
                        bodyText = new TextDecoder().decode(body);
                      }
                      if (!bodyText || bodyText.indexOf('poToken') === -1) return;
                      var obj = JSON.parse(bodyText);
                      var tok = obj && obj.serviceIntegrityDimensions && obj.serviceIntegrityDimensions.poToken;
                      if (tok && tok.length > 15 && window.CadencePotBridge) {
                        window.CadencePotBridge.onPoToken(tok);
                      }
                    } catch (e) {}
                  }
                  var origFetch = window.fetch;
                  if (origFetch) {
                    window.fetch = function(input, init) {
                      try {
                        if (init && init.body) {
                          inspect(init.body);
                        } else if (input && typeof input.clone === 'function') {
                          input.clone().text().then(inspect).catch(function(){});
                        }
                      } catch (e) {}
                      return origFetch.apply(this, arguments);
                    };
                  }
                  var origSend = XMLHttpRequest.prototype.send;
                  XMLHttpRequest.prototype.send = function(body) {
                    try { inspect(body); } catch (e) {}
                    return origSend.apply(this, arguments);
                  };
                })();
            """
          .trimIndent()
      handler.post {
        runCatching {
            val wv =
              WebView(ctx.applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.loadsImagesAutomatically = false
                settings.blockNetworkImage = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.userAgentString = DEFAULT_WEB_USER_AGENT
                addJavascriptInterface(
                  object {
                    @JavascriptInterface
                    fun onPoToken(token: String) {
                      storePoToken(token, videoId)
                      result.complete(token)
                    }
                  },
                  "CadencePotBridge",
                )
                webViewClient =
                  object : WebViewClient() {
                    override fun onPageStarted(
                      view: WebView?,
                      url: String?,
                      favicon: android.graphics.Bitmap?,
                    ) {
                      view?.evaluateJavascript(hookJs, null)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                      view?.evaluateJavascript(hookJs, null)
                    }

                    override fun onRenderProcessGone(
                      view: WebView?,
                      detail: RenderProcessGoneDetail?,
                    ): Boolean {
                      poTokenCooldownUntilMs =
                        System.currentTimeMillis() + PO_TOKEN_FAILURE_COOLDOWN_MS
                      result.complete(null)
                      runCatching { view?.destroy() }
                      return true
                    }

                    override fun shouldInterceptRequest(
                      view: WebView?,
                      request: WebResourceRequest?,
                    ): WebResourceResponse? {
                      val u = request?.url?.toString()?.lowercase().orEmpty()
                      val blockAsset =
                        u.contains("googlevideo.com") ||
                          u.contains("ytimg.com") ||
                          u.endsWith(".jpg") ||
                          u.endsWith(".png") ||
                          u.endsWith(".webp") ||
                          u.endsWith(".woff2")
                      return if (blockAsset) {
                        WebResourceResponse(
                          "text/plain",
                          "utf-8",
                          ByteArrayInputStream(ByteArray(0)),
                        )
                      } else null
                    }
                  }
              }
            webViewRef = wv
            wv.loadUrl("https://www.youtube.com/embed/$safeVid?autoplay=1&mute=1")
          }
          .onFailure {
            poTokenCooldownUntilMs = System.currentTimeMillis() + PO_TOKEN_FAILURE_COOLDOWN_MS
            result.complete(null)
          }
      }
      val minted = withTimeoutOrNull(PO_TOKEN_MINT_TIMEOUT_MS) { result.await() }
      if (minted == null) {
        poTokenCooldownUntilMs = System.currentTimeMillis() + PO_TOKEN_FAILURE_COOLDOWN_MS
      }
      handler.post {
        runCatching {
          webViewRef?.stopLoading()
          webViewRef?.removeJavascriptInterface("CadencePotBridge")
          webViewRef?.destroy()
        }
      }
      minted ?: getCachedPoToken(videoId)
    }
  }

  // -------------------------------------------------------------------------
  // Android Keystore AES/GCM Cookie Encryption (Zero external dependencies)
  // -------------------------------------------------------------------------

  private fun getOrCreateKey(): SecretKey? =
    runCatching {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey)
          ?: run {
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            gen.init(
              KeyGenParameterSpec.Builder(
                  KEYSTORE_ALIAS,
                  KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            )
            gen.generateKey()
          }
      }
      .getOrNull()

  private fun encryptSecret(plain: String): String? =
    runCatching {
        val key = getOrCreateKey() ?: return@runCatching null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        "gcm:$ivB64:$dataB64"
      }
      .getOrNull()

  private fun decryptSecret(stored: String): String? =
    runCatching {
        if (!stored.startsWith("gcm:")) {
          return@runCatching null
        }
        val parts = stored.split(':')
        if (parts.size != 3) return@runCatching null
        val key = getOrCreateKey() ?: return@runCatching null
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val data = Base64.decode(parts[2], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        String(cipher.doFinal(data), Charsets.UTF_8)
      }
      .getOrNull()
}
