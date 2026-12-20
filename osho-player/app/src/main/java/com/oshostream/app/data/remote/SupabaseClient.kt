package com.oshostream.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Serializable
data class SupabaseAuthSession(
  @SerialName("access_token") val accessToken: String = "",
  @SerialName("refresh_token") val refreshToken: String = "",
  @SerialName("expires_in") val expiresInSec: Long = 3600L,
  @SerialName("expires_at") val expiresAtEpochSec: Long = 0L,
  val user: SupabaseUserDto? = null,
)

@Serializable
data class SupabaseUserDto(
  val id: String = "",
  val email: String? = null,
  @SerialName("user_metadata") val userMetadata: JsonObject? = null,
)

sealed interface SupabaseAuthOutcome {
  data class Authenticated(
    val session: SupabaseAuthSession,
    val emailConfirmationRequired: Boolean = false,
    val isRecovery: Boolean = false,
  ) : SupabaseAuthOutcome

  data class VerificationSent(val message: String) : SupabaseAuthOutcome

  data class Error(val message: String, val code: Int = 0) : SupabaseAuthOutcome
}

sealed interface SupabaseSimpleOutcome {
  data class Success(val message: String = "") : SupabaseSimpleOutcome

  data class Error(val message: String, val code: Int = 0) : SupabaseSimpleOutcome
}

/**
 * Lightweight OkHttp + kotlinx.serialization client for Supabase GoTrue Auth & PostgREST. Works
 * cleanly across every Android build without Google Play Services dependencies.
 */
class SupabaseClient(
  private val httpClient: OkHttpClient,
  private val urlProvider: () -> String,
  private val anonKeyProvider: () -> String,
) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
  }

  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  val isConfigured: Boolean
    get() = baseUrl().isNotBlank() && anonKey().isNotBlank()

  private fun baseUrl(): String = urlProvider().trim().trimEnd('/')

  private fun anonKey(): String = anonKeyProvider().trim()

  suspend fun signUpWithPassword(
    email: String,
    password: String,
    displayName: String,
  ): SupabaseAuthOutcome =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext notConfiguredAuthError()
      val cleanEmail = email.trim()
      val bodyObj = buildJsonObject {
        put("email", cleanEmail)
        put("password", password)
        put(
          "data",
          buildJsonObject {
            put("display_name", displayName.trim().ifBlank { cleanEmail.substringBefore('@') })
          },
        )
      }
      val req =
        Request.Builder()
          .url("${baseUrl()}/auth/v1/signup?redirect_to=$AUTH_CALLBACK_URI")
          .header("apikey", anonKey())
          .header("Content-Type", "application/json")
          .post(bodyObj.toString().toRequestBody(jsonMediaType))
          .build()
      executeAuthRequest(req, allowEmptySessionConfirm = true)
    }

  suspend fun signInWithPassword(email: String, password: String): SupabaseAuthOutcome =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext notConfiguredAuthError()
      val bodyObj = buildJsonObject {
        put("email", email.trim())
        put("password", password)
      }
      val req =
        Request.Builder()
          .url("${baseUrl()}/auth/v1/token?grant_type=password")
          .header("apikey", anonKey())
          .header("Content-Type", "application/json")
          .post(bodyObj.toString().toRequestBody(jsonMediaType))
          .build()
      executeAuthRequest(req)
    }

  suspend fun sendEmailOtp(email: String, createUser: Boolean = true): SupabaseSimpleOutcome =
    withContext(Dispatchers.IO) {
      if (!isConfigured)
        return@withContext SupabaseSimpleOutcome.Error("Supabase URL/Key not configured yet")
      val bodyObj = buildJsonObject {
        put("email", email.trim())
        put("create_user", createUser)
        put("email_redirect_to", AUTH_CALLBACK_URI)
      }
      val req =
        Request.Builder()
          .url("${baseUrl()}/auth/v1/otp?redirect_to=$AUTH_CALLBACK_URI")
          .header("apikey", anonKey())
          .header("Content-Type", "application/json")
          .post(bodyObj.toString().toRequestBody(jsonMediaType))
          .build()
      executeSimpleRequest(
        req,
        "Email sent! Enter your 6-digit code or paste the Sign in link below.",
      )
    }

  suspend fun verifyEmailOtp(
    email: String,
    code: String,
    preferSignupType: Boolean = false,
  ): SupabaseAuthOutcome =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext notConfiguredAuthError()
      val typesToTry =
        if (preferSignupType) listOf("signup", "email", "magiclink")
        else listOf("email", "magiclink", "signup")
      var lastError: SupabaseAuthOutcome = SupabaseAuthOutcome.Error("Invalid verification code")
      for (otpType in typesToTry) {
        val bodyObj = buildJsonObject {
          put("email", email.trim())
          put("token", code.trim())
          put("type", otpType)
        }
        val req =
          Request.Builder()
            .url("${baseUrl()}/auth/v1/verify")
            .header("apikey", anonKey())
            .header("Content-Type", "application/json")
            .post(bodyObj.toString().toRequestBody(jsonMediaType))
            .build()
        val outcome = executeAuthRequest(req)
        if (outcome is SupabaseAuthOutcome.Authenticated) return@withContext outcome
        lastError = outcome
      }
      lastError
    }

  suspend fun completeAuthFromUrlOrLink(rawInput: String): SupabaseAuthOutcome =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext notConfiguredAuthError()
      val cleaned = rawInput.trim()
      if (cleaned.isBlank()) return@withContext SupabaseAuthOutcome.Error("Empty link")

      // 1. Direct callback URI fragment/query already containing access_token
      parseCallbackResult(cleaned)?.let { (partial, isRecovery) ->
        val user = fetchCurrentUser(partial.accessToken)
        return@withContext SupabaseAuthOutcome.Authenticated(
          session = partial.copy(user = user ?: partial.user),
          isRecovery = isRecovery,
        )
      }

      // 2. Full Supabase verify URL (e.g. pasted "Sign in" or "Confirm email" button URL from
      // Gmail)
      if (cleaned.startsWith("https://", true) && cleaned.contains("/auth/v1/verify")) {
        val noRedirectClient =
          httpClient.newBuilder().followRedirects(false).followSslRedirects(false).build()
        val outcome =
          runCatching {
              val req = Request.Builder().url(cleaned).header("apikey", anonKey()).get().build()
              noRedirectClient.newCall(req).execute().use { resp ->
                val location = resp.header("Location").orEmpty()
                if (location.isNotBlank()) {
                  parseCallbackResult(location)?.let { (partial, isRecovery) ->
                    val user = fetchCurrentUser(partial.accessToken)
                    return@runCatching SupabaseAuthOutcome.Authenticated(
                      session = partial.copy(user = user ?: partial.user),
                      isRecovery = isRecovery,
                    )
                  }
                }
                val body = resp.body?.string().orEmpty()
                SupabaseAuthOutcome.Error(
                  extractErrorMessage(body, "Link may be expired or already used (${resp.code})")
                )
              }
            }
            .getOrElse { err -> SupabaseAuthOutcome.Error(err.message ?: "Failed to verify link") }
        return@withContext outcome
      }

      SupabaseAuthOutcome.Error("Unrecognized verification link")
    }

  private fun parseCallbackResult(uriOrFragment: String): Pair<SupabaseAuthSession, Boolean>? {
    val part = uriOrFragment.substringAfter('#', uriOrFragment.substringAfter('?', ""))
    if (part.isBlank() || !part.contains("access_token=")) return null
    val params =
      part
        .split('&')
        .mapNotNull { kv ->
          val idx = kv.indexOf('=')
          if (idx <= 0) null
          else kv.substring(0, idx) to android.net.Uri.decode(kv.substring(idx + 1))
        }
        .toMap()
    val accessToken = params["access_token"].orEmpty()
    val refreshToken = params["refresh_token"].orEmpty()
    val expiresIn = params["expires_in"]?.toLongOrNull() ?: 3600L
    val isRecovery = params["type"].equals("recovery", ignoreCase = true)
    if (accessToken.isBlank()) return null
    return SupabaseAuthSession(
      accessToken = accessToken,
      refreshToken = refreshToken,
      expiresInSec = expiresIn,
      expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + expiresIn,
    ) to isRecovery
  }

  private fun fetchCurrentUser(accessToken: String): SupabaseUserDto? {
    if (accessToken.isBlank()) return null
    return runCatching {
        val req =
          Request.Builder()
            .url("${baseUrl()}/auth/v1/user")
            .header("apikey", anonKey())
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@runCatching null
          val raw = resp.body?.string().orEmpty()
          json.decodeFromString<SupabaseUserDto>(raw)
        }
      }
      .getOrNull()
  }

  companion object {
    const val AUTH_CALLBACK_URI = "oshostream://auth-callback"
  }

  suspend fun sendPasswordReset(email: String): SupabaseSimpleOutcome =
    withContext(Dispatchers.IO) {
      if (!isConfigured)
        return@withContext SupabaseSimpleOutcome.Error("Supabase URL/Key not configured yet")
      val bodyObj = buildJsonObject { put("email", email.trim()) }
      val req =
        Request.Builder()
          .url("${baseUrl()}/auth/v1/recover?redirect_to=$AUTH_CALLBACK_URI")
          .header("apikey", anonKey())
          .header("Content-Type", "application/json")
          .post(bodyObj.toString().toRequestBody(jsonMediaType))
          .build()
      executeSimpleRequest(req, "Password reset instructions sent to ${email.trim()}")
    }

  suspend fun updatePassword(accessToken: String, newPassword: String): SupabaseSimpleOutcome =
    withContext(Dispatchers.IO) {
      if (!isConfigured)
        return@withContext SupabaseSimpleOutcome.Error("Supabase URL/Key not configured yet")
      if (accessToken.isBlank())
        return@withContext SupabaseSimpleOutcome.Error("Session expired — request a new reset link")
      if (newPassword.length < 6)
        return@withContext SupabaseSimpleOutcome.Error("Password must be at least 6 characters")
      val bodyObj = buildJsonObject { put("password", newPassword) }
      val req =
        Request.Builder()
          .url("${baseUrl()}/auth/v1/user")
          .header("apikey", anonKey())
          .header("Authorization", "Bearer $accessToken")
          .header("Content-Type", "application/json")
          .put(bodyObj.toString().toRequestBody(jsonMediaType))
          .build()
      executeSimpleRequest(req, "Password updated successfully")
    }

  suspend fun refreshSession(refreshToken: String): SupabaseAuthOutcome =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext notConfiguredAuthError()
      val bodyObj = buildJsonObject { put("refresh_token", refreshToken.trim()) }
      val req =
        Request.Builder()
          .url("${baseUrl()}/auth/v1/token?grant_type=refresh_token")
          .header("apikey", anonKey())
          .header("Content-Type", "application/json")
          .post(bodyObj.toString().toRequestBody(jsonMediaType))
          .build()
      executeAuthRequest(req)
    }

  suspend fun signOutRemote(accessToken: String): Boolean =
    withContext(Dispatchers.IO) {
      if (!isConfigured || accessToken.isBlank()) return@withContext true
      runCatching {
          val req =
            Request.Builder()
              .url("${baseUrl()}/auth/v1/logout")
              .header("apikey", anonKey())
              .header("Authorization", "Bearer $accessToken")
              .post("{}".toRequestBody(jsonMediaType))
              .build()
          httpClient.newCall(req).execute().use { it.isSuccessful }
        }
        .getOrDefault(false)
    }

  suspend fun upsertRows(
    accessToken: String,
    table: String,
    rows: JsonArray,
    onConflict: String? = null,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isConfigured || accessToken.isBlank())
        return@withContext Result.failure(IllegalStateException("Not authenticated"))
      if (rows.isEmpty()) return@withContext Result.success(Unit)
      val conflictParam = if (!onConflict.isNullOrBlank()) "?on_conflict=$onConflict" else ""
      runCatching {
        val req =
          Request.Builder()
            .url("${baseUrl()}/rest/v1/$table$conflictParam")
            .header("apikey", anonKey())
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(rows.toString().toRequestBody(jsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) {
            val err = resp.body?.string().orEmpty()
            throw IllegalStateException("Supabase UPSERT $table failed (${resp.code}): $err")
          }
        }
      }
    }

  suspend fun selectPublicRows(table: String, queryParams: String): Result<JsonArray> =
    withContext(Dispatchers.IO) {
      if (!isConfigured)
        return@withContext Result.failure(IllegalStateException("Supabase not configured"))
      runCatching {
        val key = anonKey()
        val suffix = if (queryParams.isBlank()) "" else "?$queryParams"
        val req =
          Request.Builder()
            .url("${baseUrl()}/rest/v1/$table$suffix")
            .header("apikey", key)
            .header("Authorization", "Bearer $key")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
          val body = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            throw IllegalStateException("Supabase SELECT $table failed (${resp.code}): $body")
          }
          val parsed: JsonElement =
            if (body.isBlank()) JsonArray(emptyList()) else json.parseToJsonElement(body)
          if (parsed is JsonArray) parsed else JsonArray(emptyList())
        }
      }
    }

  suspend fun selectRows(
    accessToken: String,
    table: String,
    queryParams: String,
  ): Result<JsonArray> =
    withContext(Dispatchers.IO) {
      if (!isConfigured || accessToken.isBlank())
        return@withContext Result.failure(IllegalStateException("Not authenticated"))
      runCatching {
        val suffix = if (queryParams.isBlank()) "" else "?$queryParams"
        val req =
          Request.Builder()
            .url("${baseUrl()}/rest/v1/$table$suffix")
            .header("apikey", anonKey())
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        httpClient.newCall(req).execute().use { resp ->
          val body = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            throw IllegalStateException("Supabase SELECT $table failed (${resp.code}): $body")
          }
          val parsed: JsonElement =
            if (body.isBlank()) JsonArray(emptyList()) else json.parseToJsonElement(body)
          if (parsed is JsonArray) parsed else JsonArray(emptyList())
        }
      }
    }

  private fun executeAuthRequest(
    req: Request,
    allowEmptySessionConfirm: Boolean = false,
  ): SupabaseAuthOutcome {
    return runCatching {
        httpClient.newCall(req).execute().use { resp ->
          val raw = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            val msg = extractErrorMessage(raw, "Authentication failed (${resp.code})")
            return@runCatching SupabaseAuthOutcome.Error(msg, resp.code)
          }
          val parsedObj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
          val session = runCatching { json.decodeFromString<SupabaseAuthSession>(raw) }.getOrNull()
          if (session != null && session.accessToken.isNotBlank()) {
            val expAt =
              if (session.expiresAtEpochSec > 0L) {
                session.expiresAtEpochSec
              } else {
                (System.currentTimeMillis() / 1000L) + session.expiresInSec
              }
            return@runCatching SupabaseAuthOutcome.Authenticated(
              session.copy(expiresAtEpochSec = expAt)
            )
          }
          // GoTrue signup returns user without access_token if email confirmation is enabled.
          // Note: if `identities` is an empty array, Supabase suppressed the email because the
          // account already exists!
          if (allowEmptySessionConfirm && parsedObj != null && parsedObj["id"] != null) {
            val identitiesEmpty = (parsedObj["identities"] as? JsonArray)?.isEmpty() == true
            if (identitiesEmpty) {
              return@runCatching SupabaseAuthOutcome.Error(
                "An account with this email already exists — no new email was sent. Tap Sign in (or click your earlier confirmation email)."
              )
            }
            return@runCatching SupabaseAuthOutcome.VerificationSent(
              "Account created! Check your inbox for the confirmation link."
            )
          }
          SupabaseAuthOutcome.Error("Unexpected authentication response", resp.code)
        }
      }
      .getOrElse { err -> SupabaseAuthOutcome.Error(err.message ?: "Network error during sign-in") }
  }

  private fun executeSimpleRequest(req: Request, successMsg: String): SupabaseSimpleOutcome {
    return runCatching {
        httpClient.newCall(req).execute().use { resp ->
          val raw = resp.body?.string().orEmpty()
          if (!resp.isSuccessful) {
            val msg = extractErrorMessage(raw, "Request failed (${resp.code})")
            return@runCatching SupabaseSimpleOutcome.Error(msg, resp.code)
          }
          SupabaseSimpleOutcome.Success(successMsg)
        }
      }
      .getOrElse { err -> SupabaseSimpleOutcome.Error(err.message ?: "Network error") }
  }

  private fun extractErrorMessage(raw: String, fallback: String): String {
    val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return fallback
    return obj["msg"]?.jsonPrimitive?.contentOrNull
      ?: obj["error_description"]?.jsonPrimitive?.contentOrNull
      ?: obj["message"]?.jsonPrimitive?.contentOrNull
      ?: obj["error"]?.jsonPrimitive?.contentOrNull
      ?: fallback
  }

  private fun notConfiguredAuthError() =
    SupabaseAuthOutcome.Error(
      "Cloud backend is not linked yet. Add SUPABASE_URL & SUPABASE_ANON_KEY in Cloud Setup or local.properties."
    )
}
