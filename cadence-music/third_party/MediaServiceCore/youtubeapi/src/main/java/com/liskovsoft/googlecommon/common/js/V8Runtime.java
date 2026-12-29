package com.liskovsoft.googlecommon.common.js;

import androidx.annotation.Nullable;
import com.liskovsoft.sharedutils.mylogger.Log;
import java.util.List;

/**
 * Cadence GPLv3-clean replacement for upstream V8Runtime: delegates to JsEngineProvider
 * (QuickJS-KT MIT primary + Mozilla Rhino MPL-2.0 fallback). Zero EPL-1.0 J2V8 dependency.
 */
public final class V8Runtime {
    private static final String TAG = V8Runtime.class.getSimpleName();
    private static V8Runtime sInstance;

    private V8Runtime() {}

    public static synchronized V8Runtime instance() {
        if (sInstance == null) {
            sInstance = new V8Runtime();
        }
        return sInstance;
    }

    public static synchronized void unhold() {
        sInstance = null;
    }

    @Nullable
    public String evaluate(final String source) {
        try {
            return evaluateSafe(source);
        } catch (JsScriptException e) {
            Log.e(TAG, e.getMessage());
            return null;
        }
    }

    @Nullable
    public String evaluateWithErrors(final String source) throws JsScriptException {
        return evaluateSafe(source);
    }

    @Nullable
    public String evaluate(final List<String> sources) {
        try {
            return evaluateSafe(sources);
        } catch (JsScriptException e) {
            Log.e(TAG, e.getMessage());
            return null;
        }
    }

    @Nullable
    public String evaluateWithErrors(final List<String> sources) throws JsScriptException {
        return evaluateSafe(sources);
    }

    private String evaluateSafe(final String source) throws JsScriptException {
        JsEngine runtime = null;
        try {
            runtime = JsEngineProvider.create();
            return runtime.executeStringScript(source);
        } finally {
            if (runtime != null) {
                runtime.release();
            }
        }
    }

    private String evaluateSafe(final List<String> sources) throws JsScriptException {
        JsEngine runtime = null;
        String result = null;
        try {
            runtime = JsEngineProvider.create();
            for (String source : sources) {
                try {
                    result = runtime.executeStringScript(source);
                } catch (JsScriptException e) {
                    // Continue sequential scripts matching V8ResultUndefined behavior
                    if (e.getMessage() == null || !e.getMessage().contains("undefined")) {
                        throw e;
                    }
                }
            }
        } finally {
            if (runtime != null) {
                runtime.release();
            }
        }
        return result;
    }
}
