package echo.music.iad1tya.videohub

import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.binding.FunctionBinding
import com.dokar.quickjs.binding.define
import com.liskovsoft.googlecommon.common.js.JsEngine
import com.liskovsoft.googlecommon.common.js.JsEngineProvider
import com.liskovsoft.googlecommon.common.js.JsScriptException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.mozilla.javascript.Context as RhinoContext
import timber.log.Timber

/**
 * GPLv3-clean JS runtime bridging MediaServiceCore's nsig/sig/cpn/poToken solvers onto
 * QuickJS-KT (MIT, bundled) with silent fallback to Mozilla Rhino (MPL-2.0, bundled).
 * Zero EPL-1.0 J2V8 native library shipped.
 */
object QuickJsEngineProvider {
  private const val TAG = "QuickJsEngineProvider"
  private const val EVAL_TIMEOUT_MS = 4_000L
  private const val QUICKJS_STACK_BYTES = 1024L * 1024L

  @Volatile private var installed = false

  fun install() {
    if (installed) return
    synchronized(this) {
      if (installed) return
      JsEngineProvider.factory = { QuickJsEngineImpl() }
      installed = true
    }
  }

  private class QuickJsEngineImpl : JsEngine {
    private val executor =
      Executors.newSingleThreadExecutor { r ->
        Thread(r, "msc-qjs").apply { isDaemon = true }
      }
    private val dispatcher = executor.asCoroutineDispatcher()
    private val callbacks = ConcurrentHashMap<String, (Array<Any?>) -> Any?>()
    @Volatile private var qjs: QuickJs? = null
    @Volatile private var released = false
    private val boundNames = LinkedHashSet<String>()

    private fun ensureQuickJs(): QuickJs {
      qjs?.let { return it }
      val created =
        runBlocking(dispatcher) {
          val engine = QuickJs.create(dispatcher)
          engine.maxStackSize = QUICKJS_STACK_BYTES
          // Minimal compatibility globals for yt-dlp/ejs/polyfill scripts
          runCatching {
            engine.evaluate<Any?>(
              """
              if (typeof globalThis === 'undefined') { var globalThis = this; }
              if (typeof console === 'undefined') {
                globalThis.console = { log: function(){}, warn: function(){}, error: function(){}, info: function(){} };
              }
              """.trimIndent(),
            )
          }
          engine
        }
      qjs = created
      if (boundNames.isNotEmpty()) {
        syncBindingsToQuickJs(created, boundNames.toList())
      }
      return created
    }

    private fun syncBindingsToQuickJs(engine: QuickJs, names: List<String>) {
      if (names.isEmpty()) return
      runBlocking(dispatcher) {
        engine.define("__cadence_msc") {
          for (name in names) {
            function(
              name,
              object : FunctionBinding<Any?> {
                override fun invoke(args: Array<Any?>): Any? =
                  callbacks[name]?.invoke(args)
              },
            )
          }
        }
        val shims =
          names.joinToString("\n") { n ->
            "globalThis['$n'] = function() { return globalThis.__cadence_msc['$n'].apply(globalThis.__cadence_msc, arguments); };"
          }
        engine.evaluate<Any?>(shims)
      }
    }

    override fun executeStringScript(source: String): String? {
      if (released) throw JsScriptException("JsEngine already released")
      return try {
        val engine = ensureQuickJs()
        runBlocking(dispatcher) {
          withTimeout(EVAL_TIMEOUT_MS) {
            val result = engine.evaluate<Any?>(source)
            when (result) {
              null -> null
              is String -> result
              else -> result.toString()
            }
          }
        }
      } catch (qjsErr: Throwable) {
        Timber.tag(TAG).w(qjsErr, "QuickJS eval failed; falling back to Rhino")
        evalWithRhino(source, qjsErr)
      }
    }

    override fun executeVoidScript(source: String) {
      if (released) throw JsScriptException("JsEngine already released")
      try {
        val engine = ensureQuickJs()
        runBlocking(dispatcher) {
          withTimeout(EVAL_TIMEOUT_MS) {
            engine.evaluate<Any?>(source)
          }
        }
      } catch (qjsErr: Throwable) {
        val msg = qjsErr.message.orEmpty()
        if (msg.contains("undefined", ignoreCase = true) && qjsErr !is kotlinx.coroutines.TimeoutCancellationException) {
          return
        }
        Timber.tag(TAG).w(qjsErr, "QuickJS void eval failed; falling back to Rhino")
        evalWithRhino(source, qjsErr)
      }
    }

    override fun registerVoidCallback(name: String, callback: (args: Array<Any?>) -> Unit) {
      callbacks[name] = { args ->
        callback(args)
        null
      }
      synchronized(boundNames) { boundNames.add(name) }
      qjs?.let { syncBindingsToQuickJs(it, listOf(name)) }
    }

    override fun registerCallback(name: String, callback: (args: Array<Any?>) -> Any?) {
      callbacks[name] = callback
      synchronized(boundNames) { boundNames.add(name) }
      qjs?.let { syncBindingsToQuickJs(it, listOf(name)) }
    }

    override fun executeJsFunction(name: String, vararg args: Any?): Any? {
      if (released) throw JsScriptException("JsEngine already released")
      val encodedArgs =
        args.joinToString(",") { arg ->
          when (arg) {
            null -> "null"
            is Number, is Boolean -> arg.toString()
            else -> org.json.JSONObject.quote(arg.toString())
          }
        }
      return executeStringScript("typeof $name === 'function' ? $name($encodedArgs) : null")
    }

    override fun release() {
      if (released) return
      released = true
      val old = qjs
      qjs = null
      callbacks.clear()
      runCatching {
        if (old != null) {
          runBlocking(dispatcher) { old.close() }
        }
      }
      runCatching { executor.shutdownNow() }
    }

    private fun evalWithRhino(source: String, primaryError: Throwable): String? {
      val rhino = RhinoContext.enter()
      return try {
        rhino.optimizationLevel = -1
        rhino.languageVersion = RhinoContext.VERSION_ES6
        val scope = rhino.initStandardObjects()
        val result = rhino.evaluateString(scope, source, "msc_fallback", 1, null)
        when {
          result == null || result === RhinoContext.getUndefinedValue() -> null
          else -> RhinoContext.toString(result)
        }
      } catch (rhinoErr: Throwable) {
        val message = rhinoErr.message ?: primaryError.message ?: "JS execution failed"
        throw JsScriptException(message, rhinoErr)
      } finally {
        RhinoContext.exit()
      }
    }
  }
}
