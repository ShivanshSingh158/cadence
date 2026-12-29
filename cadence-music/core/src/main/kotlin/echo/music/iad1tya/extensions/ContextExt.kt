package echo.music.iad1tya.extensions

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.music.innertube.utils.parseCookieString
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.YtmSyncKey
import echo.music.iad1tya.utils.cachedSettingsPreferences
import echo.music.iad1tya.utils.dataStore
import echo.music.iad1tya.utils.getAsync
import echo.music.iad1tya.utils.isMainThread
import echo.music.iad1tya.utils.warmSettingsCacheAsync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

suspend fun Context.isSyncEnabledSuspend(): Boolean =
  dataStore.getAsync(YtmSyncKey, true) && isUserLoggedInSuspend()

suspend fun Context.isUserLoggedInSuspend(): Boolean {
  val cookie = dataStore.getAsync(InnerTubeCookieKey) ?: ""
  return "SAPISID" in parseCookieString(cookie) && isInternetConnected()
}

fun Context.isSyncEnabled(): Boolean {
  val cached = cachedSettingsPreferences
  if (cached != null) {
    val syncEnabled = runCatching { cached[YtmSyncKey] }.getOrNull() ?: true
    if (!syncEnabled) return false
    val cookie = runCatching { cached[InnerTubeCookieKey] }.getOrNull() ?: ""
    return "SAPISID" in parseCookieString(cookie) && isInternetConnected()
  }
  if (isMainThread()) {
    dataStore.warmSettingsCacheAsync()
    return false
  }
  return runBlocking(Dispatchers.IO) { isSyncEnabledSuspend() }
}

fun Context.isUserLoggedIn(): Boolean {
  val cached = cachedSettingsPreferences
  if (cached != null) {
    val cookie = runCatching { cached[InnerTubeCookieKey] }.getOrNull() ?: ""
    return "SAPISID" in parseCookieString(cookie) && isInternetConnected()
  }
  if (isMainThread()) {
    dataStore.warmSettingsCacheAsync()
    return false
  }
  return runBlocking(Dispatchers.IO) { isUserLoggedInSuspend() }
}

fun Context.isInternetConnected(): Boolean {
  val connectivityManager =
    getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
  val networkCapabilities =
    connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
  return networkCapabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: false
}
