package com.oshostream.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import com.oshostream.app.BuildConfig
import com.oshostream.app.data.remote.SupabaseAuthOutcome
import com.oshostream.app.data.remote.SupabaseAuthSession
import com.oshostream.app.data.remote.SupabaseClient
import com.oshostream.app.data.remote.SupabaseSimpleOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient

enum class AuthStatus {
    SIGNED_OUT,
    GUEST,
    SIGNED_IN
}

enum class SyncStatus {
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE_QUEUED,
    ERROR
}

@Immutable
data class AuthUiState(
    val status: AuthStatus = AuthStatus.SIGNED_OUT,
    val userId: String = "",
    val email: String = "",
    val displayName: String = "Personal",
    val isConfigured: Boolean = false,
    val configuredUrl: String = "",
    val syncStatus: SyncStatus = SyncStatus.IDLE,
    val lastSyncAtMs: Long = 0L,
    val syncError: String? = null,
    val pendingOutboxCount: Int = 0
)

/**
 * Manages authenticated Supabase sessions, single-flight JWT refresh, Guest continuation,
 * and runtime cloud configuration cleanly across launches.
 */
class AuthSessionManager(
    context: Context,
    httpClient: OkHttpClient
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val refreshMutex = Mutex()

    val supabaseClient: SupabaseClient = SupabaseClient(
        httpClient = httpClient,
        urlProvider = { resolvedSupabaseUrl() },
        anonKeyProvider = { resolvedSupabaseAnonKey() }
    )

    private val _authState = MutableStateFlow(readStateFromPrefs())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    fun resolvedSupabaseUrl(): String {
        val buildVal = BuildConfig.SUPABASE_URL.trim()
        if (buildVal.isNotBlank()) return buildVal
        return prefs.getString(KEY_CUSTOM_URL, "")?.trim().orEmpty()
    }

    fun resolvedSupabaseAnonKey(): String {
        val buildVal = BuildConfig.SUPABASE_ANON_KEY.trim()
        if (buildVal.isNotBlank()) return buildVal
        return prefs.getString(KEY_CUSTOM_KEY, "")?.trim().orEmpty()
    }

    fun setRuntimeSupabaseConfig(url: String, anonKey: String) {
        prefs.edit()
            .putString(KEY_CUSTOM_URL, url.trim().trimEnd('/'))
            .putString(KEY_CUSTOM_KEY, anonKey.trim())
            .commit()
        publishState()
    }

    var lastSyncWatermarkMs: Long
        get() = prefs.getLong(KEY_LAST_WATERMARK_MS, 0L)
        set(v) {
            prefs.edit().putLong(KEY_LAST_WATERMARK_MS, v.coerceAtLeast(0L)).apply()
            publishState()
        }

    fun getCurrentAccessToken(): String = prefs.getString(KEY_ACCESS_TOKEN, "").orEmpty()
    fun getCurrentUserId(): String = prefs.getString(KEY_USER_ID, "").orEmpty()

    suspend fun ensureValidAccessToken(): String? = refreshMutex.withLock {
        val token = prefs.getString(KEY_ACCESS_TOKEN, "").orEmpty()
        val refresh = prefs.getString(KEY_REFRESH_TOKEN, "").orEmpty()
        val expSec = prefs.getLong(KEY_EXPIRES_AT_SEC, 0L)
        if (token.isBlank()) return@withLock null
        val nowSec = System.currentTimeMillis() / 1000L
        if (expSec > nowSec + 120L || refresh.isBlank()) {
            return@withLock token
        }
        return@withLock when (val outcome = supabaseClient.refreshSession(refresh)) {
            is SupabaseAuthOutcome.Authenticated -> {
                saveSession(outcome.session)
                outcome.session.accessToken
            }
            else -> if (expSec > nowSec) token else null
        }
    }

    suspend fun signUpWithPassword(
        email: String,
        password: String,
        displayName: String
    ): SupabaseAuthOutcome {
        val outcome = supabaseClient.signUpWithPassword(email, password, displayName)
        if (outcome is SupabaseAuthOutcome.Authenticated) {
            saveSession(outcome.session, explicitDisplayName = displayName)
        }
        return outcome
    }

    suspend fun signInWithPassword(email: String, password: String): SupabaseAuthOutcome {
        val outcome = supabaseClient.signInWithPassword(email, password)
        if (outcome is SupabaseAuthOutcome.Authenticated) {
            saveSession(outcome.session)
        }
        return outcome
    }

    suspend fun sendEmailOtp(email: String): SupabaseSimpleOutcome =
        supabaseClient.sendEmailOtp(email, createUser = true)

    suspend fun verifyEmailOtp(email: String, code: String, preferSignupType: Boolean = false): SupabaseAuthOutcome {
        val outcome = supabaseClient.verifyEmailOtp(email, code, preferSignupType)
        if (outcome is SupabaseAuthOutcome.Authenticated) {
            saveSession(outcome.session)
        }
        return outcome
    }

    suspend fun completeAuthFromUrlOrLink(rawInput: String): SupabaseAuthOutcome {
        val outcome = supabaseClient.completeAuthFromUrlOrLink(rawInput)
        if (outcome is SupabaseAuthOutcome.Authenticated) {
            saveSession(outcome.session)
        }
        return outcome
    }

    suspend fun sendPasswordReset(email: String): SupabaseSimpleOutcome =
        supabaseClient.sendPasswordReset(email)

    fun continueAsGuest() {
        prefs.edit()
            .putBoolean(KEY_GUEST_ACTIVE, true)
            .commit()
        publishState()
    }

    fun requestShowSignInScreen() {
        prefs.edit()
            .putBoolean(KEY_GUEST_ACTIVE, false)
            .commit()
        publishState()
    }

    suspend fun signOut() {
        val token = getCurrentAccessToken()
        runCatching { supabaseClient.signOutRemote(token) }
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_EXPIRES_AT_SEC)
            .remove(KEY_USER_ID)
            .remove(KEY_EMAIL)
            .putLong(KEY_LAST_WATERMARK_MS, 0L)
            .putBoolean(KEY_GUEST_ACTIVE, false)
            .commit()
        updateSyncState(SyncStatus.IDLE, null, 0)
        publishState()
    }

    fun updateSyncState(
        status: SyncStatus,
        error: String? = null,
        pendingOutboxCount: Int? = null
    ) {
        val cur = _authState.value
        _authState.value = cur.copy(
            syncStatus = status,
            syncError = error,
            lastSyncAtMs = if (status == SyncStatus.SYNCED) System.currentTimeMillis() else cur.lastSyncAtMs,
            pendingOutboxCount = pendingOutboxCount ?: cur.pendingOutboxCount
        )
    }

    fun updatePendingCount(count: Int) {
        val cur = _authState.value
        if (cur.pendingOutboxCount != count) {
            _authState.value = cur.copy(
                pendingOutboxCount = count,
                syncStatus = if (count > 0 && cur.syncStatus == SyncStatus.IDLE) SyncStatus.OFFLINE_QUEUED else cur.syncStatus
            )
        }
    }

    private fun saveSession(session: SupabaseAuthSession, explicitDisplayName: String? = null) {
        val email = session.user?.email.orEmpty()
        val metaName = session.user?.userMetadata?.get("display_name")?.jsonPrimitive?.contentOrNull
        val existingName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty()
        val resolvedName = explicitDisplayName?.trim()?.takeIf { it.isNotBlank() }
            ?: metaName?.trim()?.takeIf { it.isNotBlank() }
            ?: existingName.takeIf { it.isNotBlank() && it != "Personal" }
            ?: email.substringBefore('@').ifBlank { "Personal" }
        val userId = session.user?.id.orEmpty()
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, session.accessToken)
            .putString(KEY_REFRESH_TOKEN, session.refreshToken)
            .putLong(KEY_EXPIRES_AT_SEC, session.expiresAtEpochSec)
            .putString(KEY_USER_ID, userId)
            .putString(KEY_EMAIL, email)
            .putString(KEY_DISPLAY_NAME, resolvedName)
            .putBoolean(KEY_GUEST_ACTIVE, false)
            .commit()
        publishState()
    }

    private fun publishState() {
        val next = readStateFromPrefs()
        val prev = _authState.value
        _authState.value = next.copy(
            syncStatus = prev.syncStatus,
            syncError = prev.syncError,
            pendingOutboxCount = prev.pendingOutboxCount
        )
    }

    private fun readStateFromPrefs(): AuthUiState {
        val token = prefs.getString(KEY_ACCESS_TOKEN, "").orEmpty()
        val userId = prefs.getString(KEY_USER_ID, "").orEmpty()
        val email = prefs.getString(KEY_EMAIL, "").orEmpty()
        val name = prefs.getString(KEY_DISPLAY_NAME, "Personal").orEmpty().ifBlank { "Personal" }
        val isGuest = prefs.getBoolean(KEY_GUEST_ACTIVE, false)
        val status = when {
            token.isNotBlank() && userId.isNotBlank() -> AuthStatus.SIGNED_IN
            isGuest -> AuthStatus.GUEST
            else -> AuthStatus.SIGNED_OUT
        }
        return AuthUiState(
            status = status,
            userId = userId,
            email = email,
            displayName = name,
            isConfigured = supabaseClient.isConfigured,
            configuredUrl = resolvedSupabaseUrl(),
            lastSyncAtMs = prefs.getLong(KEY_LAST_WATERMARK_MS, 0L)
        )
    }

    companion object {
        private const val PREFS_NAME = "osho_cloud_auth"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_EXPIRES_AT_SEC = "expires_at_sec"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_EMAIL = "email"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_GUEST_ACTIVE = "guest_active"
        private const val KEY_LAST_WATERMARK_MS = "last_watermark_ms"
        private const val KEY_CUSTOM_URL = "custom_supabase_url"
        private const val KEY_CUSTOM_KEY = "custom_supabase_key"
    }
}
