package com.oshostream.app.data.remote

import android.content.Context
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.mozilla.javascript.Context as RhinoContext
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.Function as RhinoFunction
import org.mozilla.javascript.Scriptable

/**
 * Echo-parity YouTube `player.js` cipher & EJS `n`-parameter deobfuscator.
 *
 * Responsibilities:
 * 1. Maintains active `playerHash` + `signatureTimestamp` (`sts`) lockstep for
 *    `/youtubei/v1/player`.
 * 2. Extracts the signature cipher helper object/function and `n`-parameter solver from `player.js`
 *    via balanced-brace AST scanning, compiling ONLY the tiny extracted JS snippet rather than the
 *    full 2 MB browser bundle.
 * 3. Decodes `signatureCipher` / `cipher` adaptive & muxed formats (`s` + `sp` + `url`) and
 *    transforms `&n=` throttling query tokens using Mozilla Rhino in safe interpreter mode
 *    (`optimizationLevel = -1`) with bounded instruction guards and LRU caching.
 */
class YouTubeCipherEngine(
  private val httpClient: OkHttpClient,
  appContext: Context? = null,
  private val prefsName: String = "cadence_yt_cipher_v1",
  private val iframeApiUrl: String = DEFAULT_IFRAME_API_URL,
  private val playerBaseUrlPrefix: String = DEFAULT_PLAYER_BASE_URL,
) {
  companion object {
    const val DEFAULT_SIGNATURE_TIMESTAMP = 20210
    private const val DEFAULT_IFRAME_API_URL = "https://www.youtube.com/iframe_api"
    private const val DEFAULT_PLAYER_BASE_URL = "https://www.youtube.com"
    private const val CACHE_TTL_MS = 6L * 3_600_000L
    private const val FAILURE_BACKOFF_MS = 60_000L
    private const val PREF_PLAYER_HASH = "player_hash"
    private const val PREF_PLAYER_STS = "player_sts"
    private const val PREF_PLAYER_SIG_JS = "player_sig_js"
    private const val PREF_PLAYER_N_JS = "player_n_js"
    private const val PREF_PLAYER_AT = "player_at"

    private val IFRAME_PLAYER_HASH_REGEX = Regex("""player\\?/([a-zA-Z0-9_-]{6,16})\\?/""")
    private val STS_REGEX = Regex("""signatureTimestamp\s*:\s*(\d{4,6})""")
    private val SIG_FUNC_REGEX_LIST =
      listOf(
        Regex("""\b[cs]\s*&&\s*[adf]\.set\([^,]+\s*,\s*encodeURIComponent\(([a-zA-Z0-9$]+)\("""),
        Regex(
          """\b[a-zA-Z0-9$]+\s*&&\s*[a-zA-Z0-9$]+\.set\([^,]+\s*,\s*encodeURIComponent\(([a-zA-Z0-9$]+)\("""
        ),
        Regex(
          """\b([a-zA-Z0-9$]{2,})\s*=\s*function\(\s*a\s*\)\s*\{\s*a\s*=\s*a\.split\(\s*""\s*\)"""
        ),
      )
    private val HELPER_CALL_REGEX = Regex("""\b([\w$]{2,})\.[\w$]+\(\s*a(?:\s*,|\s*\))""")
    private val N_FUNC_ARRAY_REGEX =
      Regex("""\.get\("n"\)\)\s*&&\s*\([\w$]+\s*=\s*([\w$]+)(?:\[(\d+)\])?\([\w$]+\)""")
    private val N_FUNC_INLINE_REGEX =
      Regex(
        """(?:var\s+)?([\w$]{2,})\s*=\s*function\(\s*([\w$]+)\s*\)\s*\{\s*var\s+[\w$]+\s*=\s*\2\.split\(""\)[^}]{0,240}enhanced_except_"""
      )
    private val N_QUERY_REGEX = Regex("""([?&])n=([^&#]+)""")

    private val boundedContextFactory =
      object : ContextFactory() {
        override fun makeContext(): RhinoContext {
          val cx = super.makeContext()
          cx.optimizationLevel = -1
          cx.instructionObserverThreshold = 150_000
          return cx
        }

        override fun observeInstructionCount(cx: RhinoContext?, instructionCount: Int) {
          if (instructionCount > 2_000_000) {
            throw SecurityException("YouTube cipher JS exceeded instruction budget")
          }
        }
      }
  }

  internal data class SolverBundle(
    val playerHash: String,
    val signatureTimestamp: Int,
    val sigSnippet: String?,
    val nSnippet: String?,
    val fetchedAtMs: Long,
  )

  private val prefs by lazy {
    appContext?.applicationContext?.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
  }
  private val loadMutex = Mutex()
  private val nParamCacheLock = Any()
  private val nParamCache =
    object : LinkedHashMap<String, String>(128, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
        size > 512
    }
  private val sigCache = ConcurrentHashMap<String, String>()
  private val rhinoLock = Any()
  private val compiledScripts = HashMap<String, org.mozilla.javascript.Script>(4)

  @Volatile private var cachedBundle: SolverBundle? = loadFromPrefs()
  @Volatile private var lastFetchFailureMs: Long = 0L

  private fun clearCompiledCaches() {
    synchronized(nParamCacheLock) { nParamCache.clear() }
    sigCache.clear()
    synchronized(rhinoLock) { compiledScripts.clear() }
  }

  private fun loadFromPrefs(): SolverBundle? {
    val hash = prefs?.getString(PREF_PLAYER_HASH, null)?.takeIf { it.isNotBlank() } ?: return null
    val sts =
      prefs?.getInt(PREF_PLAYER_STS, DEFAULT_SIGNATURE_TIMESTAMP) ?: DEFAULT_SIGNATURE_TIMESTAMP
    val fetchedAt = prefs?.getLong(PREF_PLAYER_AT, 0L) ?: 0L
    if (fetchedAt <= 0L || System.currentTimeMillis() - fetchedAt >= CACHE_TTL_MS) return null
    val sigJs = prefs?.getString(PREF_PLAYER_SIG_JS, null)?.takeIf { it.isNotBlank() }
    val nJs = prefs?.getString(PREF_PLAYER_N_JS, null)?.takeIf { it.isNotBlank() }
    return SolverBundle(hash, sts, sigJs, nJs, fetchedAt)
  }

  private fun persistBundle(bundle: SolverBundle) {
    prefs
      ?.edit()
      ?.putString(PREF_PLAYER_HASH, bundle.playerHash)
      ?.putInt(PREF_PLAYER_STS, bundle.signatureTimestamp)
      ?.putString(PREF_PLAYER_SIG_JS, bundle.sigSnippet.orEmpty())
      ?.putString(PREF_PLAYER_N_JS, bundle.nSnippet.orEmpty())
      ?.putLong(PREF_PLAYER_AT, bundle.fetchedAtMs)
      ?.apply()
  }

  internal fun installPlayerScriptForTesting(playerHash: String, playerJsSource: String) {
    val bundle = compileBundle(playerHash, playerJsSource)
    cachedBundle = bundle
    lastFetchFailureMs = 0L
    clearCompiledCaches()
  }

  suspend fun getSignatureTimestamp(): Int {
    val bundle = ensureSolverBundle()
    return bundle?.signatureTimestamp ?: DEFAULT_SIGNATURE_TIMESTAMP
  }

  /** Non-blocking cached/default STS lookup for tap-to-play hot path (never fetches `base.js`). */
  fun getCachedOrDefaultSignatureTimestamp(): Int =
    cachedBundle?.signatureTimestamp ?: DEFAULT_SIGNATURE_TIMESTAMP

  suspend fun warmPlayerConfig() {
    ensureSolverBundle()
  }

  internal suspend fun ensureSolverBundle(forceRefresh: Boolean = false): SolverBundle? {
    val now = System.currentTimeMillis()
    val existing = cachedBundle
    if (!forceRefresh && existing != null && now - existing.fetchedAtMs < CACHE_TTL_MS) {
      return existing
    }
    if (!forceRefresh && now - lastFetchFailureMs < FAILURE_BACKOFF_MS) {
      return existing
    }
    return loadMutex.withLock {
      val recheckNow = System.currentTimeMillis()
      val current = cachedBundle
      if (!forceRefresh && current != null && recheckNow - current.fetchedAtMs < CACHE_TTL_MS) {
        return@withLock current
      }
      if (!forceRefresh && recheckNow - lastFetchFailureMs < FAILURE_BACKOFF_MS) {
        return@withLock current
      }
      val fetched = withContext(Dispatchers.IO) { fetchAndCompilePlayerBundle() }
      if (fetched != null) {
        cachedBundle = fetched
        persistBundle(fetched)
        clearCompiledCaches()
        lastFetchFailureMs = 0L
        fetched
      } else {
        lastFetchFailureMs = System.currentTimeMillis()
        current
      }
    }
  }

  private fun fetchAndCompilePlayerBundle(): SolverBundle? {
    val hash = fetchCurrentPlayerHash() ?: return null
    val candidateUrls =
      listOf(
        "$playerBaseUrlPrefix/s/player/$hash/player_ias.vflset/en_US/base.js",
        "$playerBaseUrlPrefix/s/player/$hash/base.js",
      )
    for (jsUrl in candidateUrls) {
      val body =
        runCatching {
            val req =
              Request.Builder()
                .url(jsUrl)
                .header("User-Agent", InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT)
                .build()
            httpClient.newCall(req).execute().use { resp ->
              if (!resp.isSuccessful) null else resp.body?.string()
            }
          }
          .getOrNull()
      if (!body.isNullOrBlank()) {
        return compileBundle(hash, body)
      }
    }
    return null
  }

  private fun fetchCurrentPlayerHash(): String? =
    runCatching {
        val req =
          Request.Builder()
            .url(iframeApiUrl)
            .header("User-Agent", InnerTubeSessionManager.DEFAULT_WEB_USER_AGENT)
            .build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@use null
          val raw = resp.body?.string().orEmpty()
          IFRAME_PLAYER_HASH_REGEX.find(raw)?.groupValues?.getOrNull(1)
        }
      }
      .getOrNull()

  internal fun compileBundle(playerHash: String, js: String): SolverBundle {
    val sts =
      STS_REGEX.find(js)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: DEFAULT_SIGNATURE_TIMESTAMP
    val sigSnippet = extractSigSnippet(js)
    val nSnippet = extractNSnippet(js)
    return SolverBundle(
      playerHash = playerHash,
      signatureTimestamp = sts,
      sigSnippet = sigSnippet,
      nSnippet = nSnippet,
      fetchedAtMs = System.currentTimeMillis(),
    )
  }

  fun decodeSignatureCipher(signatureCipher: String): String? {
    if (signatureCipher.isBlank()) return null
    val params = parseQueryString(signatureCipher)
    val rawUrl = params["url"]?.takeIf { it.startsWith("http") } ?: return null
    val s = params["s"].orEmpty()
    val sp = params["sp"]?.ifBlank { "sig" } ?: "sig"
    val withSig =
      if (s.isNotBlank()) {
        val decodedSig = deobfuscateSignature(s) ?: return null
        val sep = if ('?' in rawUrl) '&' else '?'
        "$rawUrl$sep$sp=${URLEncoder.encode(decodedSig, "UTF-8")}"
      } else {
        rawUrl
      }
    return transformNParameterInUrl(withSig)
  }

  fun transformNParameterInUrl(url: String): String {
    if (url.isBlank()) return url
    val match = N_QUERY_REGEX.find(url) ?: return url
    val encodedN = match.groupValues[2]
    val rawN = runCatching { URLDecoder.decode(encodedN, "UTF-8") }.getOrDefault(encodedN)
    if (rawN.isBlank()) return url
    val transformed = transformNParam(rawN) ?: return url
    if (transformed == rawN) return url
    val replacement = "${match.groupValues[1]}n=${URLEncoder.encode(transformed, "UTF-8")}"
    return url.replaceRange(match.range, replacement)
  }

  internal fun deobfuscateSignature(sig: String): String? {
    val bundle = cachedBundle ?: return null
    val snippet = bundle.sigSnippet ?: return null
    val cacheKey = "${bundle.playerHash}:$sig"
    sigCache[cacheKey]?.let {
      return it
    }
    val evaluated = evaluateJsEntrypoint(bundle.playerHash, snippet, "__cadenceSig", sig) ?: return null
    if (sigCache.size >= 256) sigCache.clear()
    sigCache[cacheKey] = evaluated
    return evaluated
  }

  internal fun transformNParam(nToken: String): String? {
    val bundle = cachedBundle ?: return null
    val snippet = bundle.nSnippet ?: return null
    val cacheKey = "${bundle.playerHash}:$nToken"
    synchronized(nParamCacheLock) { nParamCache[cacheKey] }
      ?.let {
        return it
      }
    val evaluated = evaluateJsEntrypoint(bundle.playerHash, snippet, "__cadenceN", nToken) ?: return null
    synchronized(nParamCacheLock) { nParamCache[cacheKey] = evaluated }
    return evaluated
  }

  private fun evaluateJsEntrypoint(
    playerHash: String,
    script: String,
    fnName: String,
    arg: String,
  ): String? =
    synchronized(rhinoLock) {
      runCatching {
          val cx = boundedContextFactory.enterContext()
          try {
            val entryKey = "$playerHash:$fnName:${script.hashCode()}"
            val compiled =
              compiledScripts[entryKey]
                ?: cx.compileString(script, fnName, 1, null).also {
                  if (compiledScripts.size >= 8) compiledScripts.clear()
                  compiledScripts[entryKey] = it
                }
            val scope: Scriptable = cx.initSafeStandardObjects()
            compiled.exec(cx, scope)
            val fnObj = scope.get(fnName, scope) as? RhinoFunction ?: return null
            val result = fnObj.call(cx, scope, scope, arrayOf(arg))
            val str = RhinoContext.toString(result)
            str.takeIf { it.isNotBlank() && it != "undefined" && it != "null" }
          } finally {
            RhinoContext.exit()
          }
        }
        .getOrNull()
    }

  private fun extractSigSnippet(js: String): String? {
    val fnName =
      SIG_FUNC_REGEX_LIST.firstNotNullOfOrNull { rx ->
        rx.find(js)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
      } ?: return null
    val fnDecl = extractFunctionDeclaration(js, fnName) ?: return null
    val helperName = HELPER_CALL_REGEX.find(fnDecl)?.groupValues?.getOrNull(1)
    val helperDecl = helperName?.let { extractObjectVarDeclaration(js, it) }.orEmpty()
    return buildString {
      if (helperDecl.isNotBlank()) append(helperDecl).append('\n')
      append(fnDecl).append('\n')
      append("function __cadenceSig(s) { return ").append(fnName).append("(s); }")
    }
  }

  private fun extractNSnippet(js: String): String? {
    var fnName: String? = null
    val arrMatch = N_FUNC_ARRAY_REGEX.find(js)
    if (arrMatch != null) {
      val symbol = arrMatch.groupValues[1]
      val arrIndex = arrMatch.groupValues.getOrNull(2)?.toIntOrNull()
      fnName =
        if (arrIndex != null) {
          extractArrayElementSymbol(js, symbol, arrIndex) ?: symbol
        } else {
          symbol
        }
    }
    if (fnName.isNullOrBlank()) {
      fnName = N_FUNC_INLINE_REGEX.find(js)?.groupValues?.getOrNull(1)
    }
    val resolvedFn = fnName?.takeIf { it.isNotBlank() } ?: return null
    val fnDecl = extractFunctionDeclaration(js, resolvedFn) ?: return null
    return buildString {
      append(fnDecl).append('\n')
      append("function __cadenceN(n) { return ").append(resolvedFn).append("(n); }")
    }
  }

  private fun extractArrayElementSymbol(js: String, arrName: String, index: Int): String? {
    val escaped = Regex.escape(arrName)
    val m = Regex("""\bvar\s+$escaped\s*=\s*\[([^\]]+)]""").find(js) ?: return null
    val items = m.groupValues[1].split(',').map { it.trim() }
    return items.getOrNull(index)?.takeIf { it.isNotBlank() }
  }

  private fun extractFunctionDeclaration(js: String, fnName: String): String? {
    val escaped = Regex.escape(fnName)
    val patterns =
      listOf(
        Regex("""(?:var|let|const)\s+$escaped\s*=\s*function\s*\([^)]*\)\s*\{"""),
        Regex("""\bfunction\s+$escaped\s*\([^)]*\)\s*\{"""),
        Regex("""(?:^|[;,\n])\s*$escaped\s*=\s*function\s*\([^)]*\)\s*\{"""),
      )
    val match = patterns.firstNotNullOfOrNull { it.find(js) } ?: return null
    val openBraceIdx = js.indexOf('{', match.range.first)
    if (openBraceIdx < 0) return null
    val closeBraceIdx = findMatchingDelimiter(js, openBraceIdx, '{', '}') ?: return null
    val raw = js.substring(match.range.first, closeBraceIdx + 1).trimStart(';', ',', '\n', ' ')
    val normalized =
      if (
        raw.startsWith("function ") ||
          raw.startsWith("var ") ||
          raw.startsWith("let ") ||
          raw.startsWith("const ")
      ) {
        raw
      } else {
        "var $raw"
      }
    return "$normalized;"
  }

  private fun extractObjectVarDeclaration(js: String, objName: String): String? {
    val escaped = Regex.escape(objName)
    val m = Regex("""(?:var|let|const)\s+$escaped\s*=\s*\{""").find(js) ?: return null
    val openIdx = js.indexOf('{', m.range.first)
    if (openIdx < 0) return null
    val closeIdx = findMatchingDelimiter(js, openIdx, '{', '}') ?: return null
    return js.substring(m.range.first, closeIdx + 1) + ";"
  }

  private fun findMatchingDelimiter(
    src: String,
    openIdx: Int,
    openChar: Char,
    closeChar: Char,
  ): Int? {
    var depth = 0
    var inSingleQuote = false
    var inDoubleQuote = false
    var escaped = false
    var i = openIdx
    while (i < src.length) {
      val ch = src[i]
      if (escaped) {
        escaped = false
        i++
        continue
      }
      if (ch == '\\' && (inSingleQuote || inDoubleQuote)) {
        escaped = true
        i++
        continue
      }
      if (!inDoubleQuote && ch == '\'') {
        inSingleQuote = !inSingleQuote
      } else if (!inSingleQuote && ch == '"') {
        inDoubleQuote = !inDoubleQuote
      } else if (!inSingleQuote && !inDoubleQuote) {
        if (ch == openChar) depth++
        else if (ch == closeChar) {
          depth--
          if (depth == 0) return i
        }
      }
      i++
    }
    return null
  }

  private fun parseQueryString(qs: String): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    for (part in qs.split('&')) {
      val eq = part.indexOf('=')
      if (eq <= 0) continue
      val key =
        runCatching { URLDecoder.decode(part.substring(0, eq), "UTF-8") }
          .getOrDefault(part.substring(0, eq))
      val valDecoded =
        runCatching { URLDecoder.decode(part.substring(eq + 1), "UTF-8") }
          .getOrDefault(part.substring(eq + 1))
      out[key] = valDecoded
    }
    return out
  }
}
