package com.liskovsoft.youtubeapi.app.potokennp2.misc

import com.liskovsoft.googlecommon.common.js.JsEngine
import com.liskovsoft.googlecommon.common.js.JsEngineProvider
import com.liskovsoft.googlecommon.common.js.JsScriptException
import com.liskovsoft.youtubeapi.app.nsigsolver.common.withLock
import com.liskovsoft.youtubeapi.app.potokennp2.core.V8WrapperException

/**
 * Cadence GPLv3-clean JS wrapper replacing J2V8 in PoTokenV8.
 */
internal class V8Wrapper {
    private var engine: JsEngine? = null
    private val lock = Any()

    fun executeStringScript(stdin: String): String {
        synchronized(lock) {
            return executeInternal {
                it.executeStringScript(stdin) ?: throw V8WrapperException("JS runtime error: empty response")
            }
        }
    }

    fun executeVoidScript(stdin: String) {
        synchronized(lock) {
            executeInternal { it.executeVoidScript(stdin) }
        }
    }

    private fun <T> executeInternal(block: (JsEngine) -> T): T {
        initRuntime()
        val rt = engine ?: throw V8WrapperException("JS runtime not initialized yet")
        return try {
            rt.withLock { block(it) }
        } catch (e: JsScriptException) {
            throw V8WrapperException("JS runtime error: ${e.message}", e)
        }
    }

    private fun initRuntime() {
        if (engine == null) {
            engine = JsEngineProvider.create()
        }
    }

    fun shutdownRuntime() {
        synchronized(lock) {
            val rt = engine ?: return
            rt.withLock { it.release() }
            engine = null
        }
    }

    fun registerVoidCallback(jsFunctionName: String, callback: (args: Array<Any?>) -> Unit) {
        synchronized(lock) {
            initRuntime()
            engine?.registerVoidCallback(jsFunctionName, callback)
        }
    }

    fun registerCallback(jsFunctionName: String, callback: (args: Array<Any?>) -> Any?) {
        synchronized(lock) {
            initRuntime()
            engine?.registerCallback(jsFunctionName, callback)
        }
    }

    fun executeJsFunction(fnName: String): Any? {
        synchronized(lock) {
            initRuntime()
            return engine?.executeJsFunction(fnName)
        }
    }
}
