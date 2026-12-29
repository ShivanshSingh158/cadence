package com.liskovsoft.sharedutils.cronet

import android.content.Context

/**
 * Cadence FOSS/slim patch: Cronet native runtime is intentionally excluded in favor of
 * CadenceHttpClient's shared OkHttp HTTP/2 connection pool (zero Cronet .so, zero GMS refs).
 */
object CronetManager {
    @JvmStatic
    fun getEngine(@Suppress("UNUSED_PARAMETER") context: Context): Any? = null
}
