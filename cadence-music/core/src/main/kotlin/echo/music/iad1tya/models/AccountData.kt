package echo.music.iad1tya.models

import kotlinx.serialization.Serializable

@Serializable
data class AccountData(
  val name: String,
  val email: String,
  val channelHandle: String,
  val cookie: String,
  val visitorData: String,
  val dataSyncId: String,
  val avatarUrl: String = "",
)

/**
 * Stable identity key for deduplicating saved accounts across cookie rotations.
 * Prefers dataSyncId, then lowercase email, then cookie hash.
 */
fun AccountData.stableKey(): String =
  when {
    dataSyncId.isNotBlank() -> "id:${dataSyncId.trim()}"
    email.isNotBlank() -> "email:${email.trim().lowercase()}"
    else -> "cookie:${cookie.hashCode()}"
  }

fun AccountData.isSameAccount(
  activeDataSyncId: String,
  activeEmail: String,
  activeCookie: String,
): Boolean =
  when {
    dataSyncId.isNotBlank() && activeDataSyncId.isNotBlank() ->
      dataSyncId.trim() == activeDataSyncId.trim()
    email.isNotBlank() && activeEmail.isNotBlank() ->
      email.trim().equals(activeEmail.trim(), ignoreCase = true)
    else -> cookie.isNotBlank() && cookie == activeCookie
  }

fun AccountData.isSameAccount(other: AccountData): Boolean =
  isSameAccount(other.dataSyncId, other.email, other.cookie)
