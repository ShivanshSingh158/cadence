package com.liskovsoft.sharedutils.cronet;

import android.content.Context;
import androidx.annotation.IntDef;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * Cadence FOSS/slim patch: stubbed CronetEngineWrapper (zero Cronet/GMS references).
 */
public final class CronetEngineWrapper {
    @Documented
    @Retention(RetentionPolicy.SOURCE)
    @IntDef({SOURCE_NATIVE, SOURCE_GMS, SOURCE_UNKNOWN, SOURCE_USER_PROVIDED, SOURCE_UNAVAILABLE})
    public @interface CronetEngineSource {}

    public static final int SOURCE_NATIVE = 0;
    public static final int SOURCE_GMS = 1;
    public static final int SOURCE_UNKNOWN = 2;
    public static final int SOURCE_USER_PROVIDED = 3;
    public static final int SOURCE_UNAVAILABLE = 4;

    public CronetEngineWrapper(Context context) {}
    public CronetEngineWrapper(Context context, boolean preferGMSCoreCronet) {}
    public CronetEngineWrapper(Object cronetEngine) {}

    public @CronetEngineSource int getCronetEngineSource() {
        return SOURCE_UNAVAILABLE;
    }

    public Object getCronetEngine() {
        return null;
    }
}
