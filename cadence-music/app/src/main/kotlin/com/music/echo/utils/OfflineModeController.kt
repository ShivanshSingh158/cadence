package echo.music.iad1tya.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.runtime.staticCompositionLocalOf
import echo.music.iad1tya.constants.OfflineModeKey
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ConnectivityState {
  ONLINE,
  SLOW_CONNECTION,
  OFFLINE,
}

data class OfflineUiState(
  val connectivity: ConnectivityState = ConnectivityState.ONLINE,
  val manualOfflineMode: Boolean = false,
  val isEffectivelyOffline: Boolean = false,
  val isWifi: Boolean = true,
)

val LocalOfflineState = staticCompositionLocalOf { OfflineUiState() }

/**
 * App-wide reactive connectivity & manual Offline Mode controller.
 *
 * Powers:
 * - Spotify-style slim `Slow connection` / `You're offline` bottom strip
 * - Manual `Offline Mode` switch in Settings / Drawer
 * - Offline playback short-circuiting inside `MusicService`
 * - Download pause/resume gating inside `DownloadUtil` & `DownloadCoordinator`
 */
object OfflineModeController {
  private const val SLOW_BANDWIDTH_KBPS = 250
  private const val SLOW_LATENCY_MS = 2_800L
  private const val ONLINE_RECOVERY_DEBOUNCE_MS = 1_500L

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  @Volatile private var initialized = false

  private val _hasNetwork = MutableStateFlow(true)
  private val _isWifi = MutableStateFlow(true)
  private val _isSlowBandwidth = MutableStateFlow(false)
  private val _manualOfflineMode = MutableStateFlow(false)
  private val _recentSlowAtMs = AtomicLong(0L)
  private val _isSlowRecent = MutableStateFlow(false)

  private val _state = MutableStateFlow(OfflineUiState())
  val state: StateFlow<OfflineUiState> = _state.asStateFlow()

  val isEffectivelyOffline: StateFlow<Boolean> =
    _state
      .map { it.isEffectivelyOffline }
      .distinctUntilChanged()
      .stateIn(scope, SharingStarted.Eagerly, false)

  val isWifi: StateFlow<Boolean> = _isWifi.asStateFlow()

  fun init(context: Context) {
    if (initialized) return
    synchronized(this) {
      if (initialized) return
      initialized = true
      val appCtx = context.applicationContext
      val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      if (cm != null) {
        updateFromActiveNetwork(cm)
        runCatching {
          val req =
            NetworkRequest.Builder()
              .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
              .build()
          cm.registerNetworkCallback(
            req,
            object : ConnectivityManager.NetworkCallback() {
              override fun onAvailable(network: Network) = updateFromActiveNetwork(cm)
              override fun onLost(network: Network) = updateFromActiveNetwork(cm)
              override fun onCapabilitiesChanged(
                network: Network,
                caps: NetworkCapabilities,
              ) = updateFromActiveNetwork(cm)
            },
          )
        }
      }

      scope.launch {
        appCtx.dataStore.data
          .map { it[OfflineModeKey] ?: false }
          .distinctUntilChanged()
          .collect { manual -> _manualOfflineMode.value = manual }
      }

      scope.launch {
        combine(_hasNetwork, _isWifi, _isSlowBandwidth, _manualOfflineMode, _isSlowRecent) {
            hasNet,
            wifi,
            slowBw,
            manual,
            slowRecent ->
          val effectivelyOffline = manual || !hasNet
          val connectivity =
            when {
              effectivelyOffline -> ConnectivityState.OFFLINE
              slowBw || slowRecent -> ConnectivityState.SLOW_CONNECTION
              else -> ConnectivityState.ONLINE
            }
          OfflineUiState(
            connectivity = connectivity,
            manualOfflineMode = manual,
            isEffectivelyOffline = effectivelyOffline,
            isWifi = wifi,
          )
        }
          .distinctUntilChanged()
          .collect { next -> _state.value = next }
      }
    }
  }

  /** Reports an observed HTTP request latency so the UI shows `Slow connection` accurately. */
  fun reportRequestLatency(latencyMs: Long, succeeded: Boolean) {
    if (!_hasNetwork.value || _manualOfflineMode.value) return
    if (!succeeded || latencyMs >= SLOW_LATENCY_MS) {
      val now = android.os.SystemClock.elapsedRealtime()
      _recentSlowAtMs.set(now)
      _isSlowRecent.value = true
      scope.launch {
        delay(8_000L)
        if (android.os.SystemClock.elapsedRealtime() - _recentSlowAtMs.get() >= 7_500L) {
          _isSlowRecent.value = false
        }
      }
    } else if (latencyMs < 900L && _isSlowRecent.value) {
      scope.launch {
        delay(ONLINE_RECOVERY_DEBOUNCE_MS)
        if (android.os.SystemClock.elapsedRealtime() - _recentSlowAtMs.get() >= ONLINE_RECOVERY_DEBOUNCE_MS) {
          _isSlowRecent.value = false
        }
      }
    }
  }

  private fun updateFromActiveNetwork(cm: ConnectivityManager) {
    val active = cm.activeNetwork
    val caps = active?.let { cm.getNetworkCapabilities(it) }
    val hasInternet =
      caps != null &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
          caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
          caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
          caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
          caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    _hasNetwork.value = hasInternet
    _isWifi.value =
      caps != null &&
        (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
          caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    val bw = caps?.linkDownstreamBandwidthKbps ?: 0
    _isSlowBandwidth.value = hasInternet && bw in 1 until SLOW_BANDWIDTH_KBPS
    if (!hasInternet) {
      _isSlowRecent.value = false
    }
  }
}
