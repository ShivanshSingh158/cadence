package echo.music.iad1tya.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class NetworkConnectivityObserver(context: Context) {
  private val connectivityManager =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

  private val _networkStatus = Channel<Boolean>(Channel.CONFLATED)
  val networkStatus = _networkStatus.receiveAsFlow()

  @Volatile private var isCallbackRegistered = false

  private val networkCallback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        _networkStatus.trySend(true)
      }

      override fun onLost(network: Network) {
        _networkStatus.trySend(false)
      }
    }

  init {
    val request =
      NetworkRequest.Builder()
        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
        .build()

    try {
      connectivityManager.registerNetworkCallback(request, networkCallback)
      isCallbackRegistered = true
    } catch (e: Exception) {
      isCallbackRegistered = false
      _networkStatus.trySend(true)
    }

    val isInitiallyConnected = isCurrentlyConnected()
    _networkStatus.trySend(isInitiallyConnected)
  }

  fun unregister() {
    if (!isCallbackRegistered) return
    isCallbackRegistered = false
    runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
  }

  fun isCurrentlyConnected(): Boolean {
    return try {
      val activeNetwork = connectivityManager.activeNetwork
      val networkCapabilities = connectivityManager.getNetworkCapabilities(activeNetwork)

      val hasInternet =
        networkCapabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

      val isUsable =
        networkCapabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true ||
          networkCapabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true ||
          networkCapabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
          networkCapabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true ||
          networkCapabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true

      hasInternet && isUsable
    } catch (e: Exception) {
      false
    }
  }
}
