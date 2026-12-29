package echo.music.iad1tya.videohub

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * Isolated Android Keystore AES-256-GCM credential vault for YouTube Video Hub OAuth tokens.
 *
 * Strictly separate from YouTube Music's `InnerTubeCookieKey` (`SAPISID`):
 * - Never writes plaintext tokens to XML backups (`BackupRestoreViewModel` excludes this prefs file)
 * - Revoking/expiring OAuth never affects Music library or playback
 * - Supports owner + Brand Account switching with isolated cache partition hashes
 */
class VideoHubAuthStore(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _authState = MutableStateFlow<VideoHubAuthState>(VideoHubAuthState.SignedOut)
  val authState: StateFlow<VideoHubAuthState> = _authState.asStateFlow()

  @Volatile private var cachedAccessToken: String? = null
  @Volatile private var cachedAccessExpiresAtMs: Long = 0L
  @Volatile private var cachedRefreshToken: String? = null
  @Volatile private var cachedAccounts: List<VideoHubAccount> = emptyList()
  @Volatile private var cachedSelectedId: String? = null

  init {
    hydrate()
  }

  val isSignedIn: Boolean
    get() = !cachedRefreshToken.isNullOrBlank() && _authState.value is VideoHubAuthState.SignedIn

  val currentAccessToken: String?
    get() = cachedAccessToken?.takeIf { System.currentTimeMillis() < cachedAccessExpiresAtMs - TOKEN_REFRESH_MARGIN_MS }

  val currentRefreshToken: String?
    get() = cachedRefreshToken

  val selectedAccount: VideoHubAccount?
    get() = cachedAccounts.firstOrNull { it.id == cachedSelectedId } ?: cachedAccounts.firstOrNull()

  val accountPartitionHash: String
    get() {
      val seed = selectedAccount?.let { "${it.id}|${it.pageId.orEmpty()}" } ?: "signed_out"
      return runCatching {
        MessageDigest.getInstance("SHA-256")
          .digest(seed.toByteArray(Charsets.UTF_8))
          .take(6)
          .joinToString("") { "%02x".format(it) }
      }.getOrDefault("signed_out")
    }

  private fun hydrate() {
    val refresh = readEncrypted(KEY_REFRESH_TOKEN)
    val access = readEncrypted(KEY_ACCESS_TOKEN)
    val exp = prefs.getLong(KEY_ACCESS_EXPIRES_AT, 0L)
    val accountsJson = prefs.getString(KEY_ACCOUNTS_JSON, null)
    val selectedId = prefs.getString(KEY_SELECTED_ACCOUNT_ID, null)
    val expiredReason = prefs.getString(KEY_EXPIRED_REASON, null)

    cachedRefreshToken = refresh
    cachedAccessToken = access
    cachedAccessExpiresAtMs = exp
    cachedSelectedId = selectedId
    cachedAccounts = decodeAccounts(accountsJson, selectedId)

    _authState.value =
      when {
        !expiredReason.isNullOrBlank() ->
          VideoHubAuthState.TokenExpired(expiredReason, cachedAccounts.firstOrNull()?.name)
        !refresh.isNullOrBlank() -> {
          val selected =
            cachedAccounts.firstOrNull { it.id == selectedId }
              ?: cachedAccounts.firstOrNull()
              ?: VideoHubAccount(id = "default", name = "YouTube Account", isSelected = true)
          VideoHubAuthState.SignedIn(
            accounts = cachedAccounts.ifEmpty { listOf(selected) },
            selectedAccount = selected,
          )
        }
        else -> VideoHubAuthState.SignedOut
      }
  }

  fun setPairing(userCode: String, verificationUrl: String, expiresAtMs: Long, remainingSec: Int) {
    _authState.value = VideoHubAuthState.Pairing(userCode, verificationUrl, expiresAtMs, remainingSec)
  }

  fun saveTokens(
    accessToken: String?,
    refreshToken: String?,
    expiresInSec: Int,
    accounts: List<VideoHubAccount> = cachedAccounts,
    selectedAccountId: String? = cachedSelectedId,
  ) {
    val expMs = System.currentTimeMillis() + expiresInSec.coerceAtLeast(60).toLong() * 1000L
    if (!refreshToken.isNullOrBlank()) {
      cachedRefreshToken = refreshToken
      writeEncrypted(KEY_REFRESH_TOKEN, refreshToken)
    }
    if (!accessToken.isNullOrBlank()) {
      cachedAccessToken = accessToken
      cachedAccessExpiresAtMs = expMs
      writeEncrypted(KEY_ACCESS_TOKEN, accessToken)
    }
    val chosenId = selectedAccountId ?: accounts.firstOrNull()?.id
    val normalizedAccounts =
      accounts.map { it.copy(isSelected = it.id == chosenId) }
        .ifEmpty { listOf(VideoHubAccount(id = "default", name = "YouTube Account", isSelected = true)) }
    val selected = normalizedAccounts.firstOrNull { it.isSelected } ?: normalizedAccounts.first()
    cachedAccounts = normalizedAccounts
    cachedSelectedId = selected.id

    prefs.edit()
      .putLong(KEY_ACCESS_EXPIRES_AT, expMs)
      .putString(KEY_ACCOUNTS_JSON, encodeAccounts(normalizedAccounts))
      .putString(KEY_SELECTED_ACCOUNT_ID, selected.id)
      .remove(KEY_EXPIRED_REASON)
      .apply()

    _authState.value = VideoHubAuthState.SignedIn(normalizedAccounts, selected)
  }

  fun selectAccount(accountId: String): VideoHubAccount? {
    val target = cachedAccounts.firstOrNull { it.id == accountId } ?: return null
    val updated = cachedAccounts.map { it.copy(isSelected = it.id == accountId) }
    cachedAccounts = updated
    cachedSelectedId = accountId
    prefs.edit()
      .putString(KEY_SELECTED_ACCOUNT_ID, accountId)
      .putString(KEY_ACCOUNTS_JSON, encodeAccounts(updated))
      .apply()
    val sel = target.copy(isSelected = true)
    if (!cachedRefreshToken.isNullOrBlank()) {
      _authState.value = VideoHubAuthState.SignedIn(updated, sel)
    }
    return sel
  }

  fun markTokenExpired(reason: String) {
    val lastName = selectedAccount?.name
    cachedRefreshToken = null
    cachedAccessToken = null
    cachedAccessExpiresAtMs = 0L
    prefs.edit()
      .remove(KEY_REFRESH_TOKEN)
      .remove(KEY_ACCESS_TOKEN)
      .remove(KEY_ACCESS_EXPIRES_AT)
      .putString(KEY_EXPIRED_REASON, reason)
      .apply()
    _authState.value = VideoHubAuthState.TokenExpired(reason, lastName)
  }

  fun signOut() {
    cachedRefreshToken = null
    cachedAccessToken = null
    cachedAccessExpiresAtMs = 0L
    cachedAccounts = emptyList()
    cachedSelectedId = null
    prefs.edit().clear().apply()
    _authState.value = VideoHubAuthState.SignedOut
  }

  private fun writeEncrypted(key: String, value: String) {
    runCatching {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
      val iv = cipher.iv
      val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
      val blob =
        "${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ciphertext, Base64.NO_WRAP)}"
      prefs.edit().putString(key, blob).apply()
    }.onFailure { Timber.tag(TAG).e(it, "Failed encrypting OAuth secret") }
  }

  private fun readEncrypted(key: String): String? {
    val raw = prefs.getString(key, null) ?: return null
    val parts = raw.split(':', limit = 2)
    if (parts.size != 2) return null
    return runCatching {
      val iv = Base64.decode(parts[0], Base64.NO_WRAP)
      val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
      String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }.onFailure {
      Timber.tag(TAG).w(it, "Failed decrypting OAuth secret; clearing stale key")
      prefs.edit().remove(key).apply()
    }.getOrNull()
  }

  private fun getOrCreateSecretKey(): SecretKey {
    val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
    val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    gen.init(
      KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build(),
    )
    return gen.generateKey()
  }

  private fun encodeAccounts(accounts: List<VideoHubAccount>): String {
    val arr = JSONArray()
    accounts.forEach { acc ->
      arr.put(
        JSONObject()
          .put("id", acc.id)
          .put("name", acc.name)
          .put("email", acc.email ?: "")
          .put("avatarUrl", acc.avatarUrl ?: "")
          .put("channelName", acc.channelName ?: "")
          .put("pageId", acc.pageId ?: "")
          .put("isBrand", acc.isBrandAccount),
      )
    }
    return arr.toString()
  }

  private fun decodeAccounts(raw: String?, selectedId: String?): List<VideoHubAccount> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val o = arr.optJSONObject(i) ?: continue
          val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
          add(
            VideoHubAccount(
              id = id,
              name = o.optString("name").ifBlank { "YouTube Account" },
              email = o.optString("email").takeIf { it.isNotBlank() },
              avatarUrl = o.optString("avatarUrl").takeIf { it.isNotBlank() },
              channelName = o.optString("channelName").takeIf { it.isNotBlank() },
              pageId = o.optString("pageId").takeIf { it.isNotBlank() },
              isBrandAccount = o.optBoolean("isBrand", false),
              isSelected = id == selectedId,
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  companion object {
    private const val TAG = "VideoHubAuthStore"
    const val PREFS_NAME = "cadence_video_hub_auth_secure"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "cadence_video_hub_oauth_aes256"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TOKEN_REFRESH_MARGIN_MS = 5L * 60_000L

    private const val KEY_REFRESH_TOKEN = "enc_refresh"
    private const val KEY_ACCESS_TOKEN = "enc_access"
    private const val KEY_ACCESS_EXPIRES_AT = "access_expires_at"
    private const val KEY_ACCOUNTS_JSON = "accounts_json"
    private const val KEY_SELECTED_ACCOUNT_ID = "selected_account_id"
    private const val KEY_EXPIRED_REASON = "expired_reason"
  }
}
