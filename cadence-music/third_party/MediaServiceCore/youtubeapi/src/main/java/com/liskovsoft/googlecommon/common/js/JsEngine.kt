package com.liskovsoft.googlecommon.common.js

/**
 * GPLv3-clean JS execution abstraction replacing EPL-1.0 J2V8 inside MediaServiceCore.
 * Cadence registers a QuickJS-KT (MIT) + Mozilla Rhino (MPL-2.0) fallback factory in App.onCreate().
 */
interface JsEngine {
    fun executeStringScript(source: String): String?
    fun executeVoidScript(source: String)
    fun registerVoidCallback(name: String, callback: (args: Array<Any?>) -> Unit)
    fun registerCallback(name: String, callback: (args: Array<Any?>) -> Any?)
    fun executeJsFunction(name: String, vararg args: Any?): Any?
    fun release()
}

open class JsScriptException @JvmOverloads constructor(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

object JsEngineProvider {
    @Volatile
    @JvmStatic
    var factory: (() -> JsEngine)? = null

    @JvmStatic
    fun create(): JsEngine {
        val f = factory ?: throw JsScriptException(
            "JsEngineProvider.factory not registered (call in Application.onCreate)",
        )
        return f()
    }
}
