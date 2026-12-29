package echo.music.iad1tya.constants

import androidx.datastore.preferences.core.booleanPreferencesKey

/**
 * Diagnostics & automatic crash-reporting preferences.
 * Strictly OPT-IN (default OFF) for FOSS privacy trust. Users are prompted once with an
 * equal-weight consent dialog and can change their choice anytime in Settings → Content & privacy.
 * Crash-only: no daily background health ping heartbeat is sent.
 */
val ShareAnonymousReportsKey = booleanPreferencesKey("share_anonymous_reports")
val DiagnosticsConsentPromptedKey = booleanPreferencesKey("diagnostics_consent_prompted_v1")
const val SHARE_ANONYMOUS_REPORTS_DEFAULT = false
