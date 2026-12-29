package com.liskovsoft.youtubeapi.common.helpers;

import android.net.Uri;
import com.liskovsoft.sharedutils.mylogger.Log;

/**
 * Cadence FOSS/slim replacement: delegates host preconnect hints to RouteAdvisor
 * (wired to VideoStreamCache.prewarmCdnHost on CadenceHttpClient HTTP/2 pool).
 * Zero Cronet native dependencies.
 */
public final class MediaHostPreconnect {
    private static final String TAG = MediaHostPreconnect.class.getSimpleName();
    private static volatile boolean sEnabled;
    private static volatile boolean sEarlyEnabled = true;
    private static volatile RouteAdvisor sRouteAdvisor;

    private MediaHostPreconnect() {}

    public interface RouteAdvisor {
        boolean warmThroughCronet(String host);
    }

    public static void setRouteAdvisor(RouteAdvisor advisor) {
        sRouteAdvisor = advisor;
    }

    public static synchronized void setEnabled(boolean enabled) {
        sEnabled = enabled;
    }

    public static void setEarlyEnabled(boolean enabled) {
        sEarlyEnabled = enabled;
    }

    public static void warmUrlEarly(String url) {
        if (sEarlyEnabled) {
            warmUrl(url);
        }
    }

    public static void warmUrl(String url) {
        if (!sEnabled || url == null) {
            return;
        }
        try {
            String host = Uri.parse(url).getHost();
            RouteAdvisor advisor = sRouteAdvisor;
            if (host != null && advisor != null) {
                advisor.warmThroughCronet(host);
            }
        } catch (Throwable e) {
            Log.d(TAG, "media host preconnect skipped: %s", e.getClass().getSimpleName());
        }
    }
}
