package echo.music.usbaudio

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbManager
import android.os.Build
import echo.music.usbaudio.model.DacCapabilities
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class DacDeviceState {
  object Disconnected : DacDeviceState()

  data class PermissionRequired(val device: UsbDevice) : DacDeviceState()

  data class Connected(
    val device: UsbDevice,
    val connection: UsbDeviceConnection,
    val capabilities: DacCapabilities,
    val fileDescriptor: Int,
  ) : DacDeviceState()

  data class Error(val message: String) : DacDeviceState()
}

/**
 * Manages USB host device lifecycle, permission negotiation, and dynamic attach/detach broadcasts.
 */
class UsbDacManager(
  private val context: Context,
  private val driver: UsbAudioDriver = UsbAudioDriver(),
  private val detector: UsbDeviceDetector = UsbDeviceDetector(),
) {
  companion object {
    const val ACTION_USB_PERMISSION = "echo.music.usbaudio.USB_PERMISSION"
  }

  private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
  private val _activeDacFlow = MutableStateFlow<DacDeviceState>(DacDeviceState.Disconnected)
  val activeDacFlow: StateFlow<DacDeviceState> = _activeDacFlow.asStateFlow()

  @Volatile private var isRegistered = false
  private val stateLock = Any()
  @Volatile private var generation = 0
  private val ioExecutor =
    Executors.newSingleThreadExecutor { runnable ->
      Thread(runnable, "UsbDacManager").apply { isDaemon = true }
    }

  var onDeviceDetachedCallback: (() -> Unit)? = null

  private val usbReceiver =
    object : BroadcastReceiver() {
      override fun onReceive(context: Context?, intent: Intent?) {
        if (!isRegistered) return
        when (intent?.action) {
          UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
            val device: UsbDevice? =
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
              } else {
                @Suppress("DEPRECATION") intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
              }
            device?.let { handleDeviceAttached(it) }
          }
          UsbManager.ACTION_USB_DEVICE_DETACHED -> {
            val device: UsbDevice? =
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
              } else {
                @Suppress("DEPRECATION") intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
              }
            device?.let { handleDeviceDetached(it) }
          }
          ACTION_USB_PERMISSION -> {
            val device: UsbDevice? =
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
              } else {
                @Suppress("DEPRECATION") intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
              }
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            if (device != null && granted) {
              connectDevice(device)
            } else {
              _activeDacFlow.value = DacDeviceState.Error("USB permission denied")
            }
          }
        }
      }
    }

  fun register() {
    if (isRegistered) return
    isRegistered = true
    val filter =
      IntentFilter().apply {
        addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        addAction(ACTION_USB_PERMISSION)
      }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
      context.registerReceiver(usbReceiver, filter)
    }
    scanExistingDevices()
  }

  fun unregister() {
    if (isRegistered) {
      isRegistered = false
      try {
        context.unregisterReceiver(usbReceiver)
      } catch (_: Exception) {}
    }
    synchronized(stateLock) { generation++ }
    ioExecutor.execute { disconnectCurrent() }
  }

  fun scanExistingDevices() {
    val manager = usbManager ?: return
    for (device in manager.deviceList.values) {
      if (detector.isUsbAudioDevice(device)) {
        handleDeviceAttached(device)
        break
      }
    }
  }

  fun requestPermission(device: UsbDevice) {
    val manager = usbManager ?: return
    val flags =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
      } else {
        PendingIntent.FLAG_UPDATE_CURRENT
      }
    val permissionIntent =
      PendingIntent.getBroadcast(
        context,
        0,
        Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
        flags,
      )
    manager.requestPermission(device, permissionIntent)
  }

  private fun handleDeviceAttached(device: UsbDevice) {
    if (!isRegistered || !detector.isUsbAudioDevice(device)) return
    val current = _activeDacFlow.value
    if (current is DacDeviceState.Connected && current.device.deviceId == device.deviceId) {
      return
    }
    if (
      current is DacDeviceState.PermissionRequired && current.device.deviceId == device.deviceId
    ) {
      return
    }
    val manager = usbManager ?: return
    if (manager.hasPermission(device)) {
      connectDevice(device)
    } else {
      _activeDacFlow.value = DacDeviceState.PermissionRequired(device)
      requestPermission(device)
    }
  }

  private fun handleDeviceDetached(device: UsbDevice) {
    val shouldNotify =
      synchronized(stateLock) {
        val current = _activeDacFlow.value
        when {
          current is DacDeviceState.Connected && current.device.deviceId == device.deviceId -> {
            generation++
            true
          }
          current is DacDeviceState.PermissionRequired && current.device.deviceId == device.deviceId -> {
            generation++
            _activeDacFlow.value = DacDeviceState.Disconnected
            false
          }
          current is DacDeviceState.Error -> {
            generation++
            _activeDacFlow.value = DacDeviceState.Disconnected
            false
          }
          else -> false
        }
      }
    if (shouldNotify) {
      ioExecutor.execute {
        disconnectCurrent()
        onDeviceDetachedCallback?.invoke()
      }
    }
  }

  private fun connectDevice(device: UsbDevice) {
    val gen =
      synchronized(stateLock) {
        val current = _activeDacFlow.value
        if (current is DacDeviceState.Connected && current.device.deviceId == device.deviceId) {
          return
        }
        ++generation
      }
    val manager = usbManager ?: return
    // Run blocking openDevice + descriptor parsing off the Main thread.
    ioExecutor.execute {
      if (!isRegistered || gen != generation) return@execute
      disconnectCurrent()
      val connection =
        try {
          manager.openDevice(device)
        } catch (_: Exception) {
          null
        }
      if (connection == null) {
        synchronized(stateLock) {
          if (isRegistered && gen == generation) {
            _activeDacFlow.value = DacDeviceState.Error("Failed to open UsbDeviceConnection")
          }
        }
        return@execute
      }
      if (!isRegistered || gen != generation) {
        try {
          connection.close()
        } catch (_: Exception) {}
        return@execute
      }

      val rawDescriptors = connection.rawDescriptors ?: ByteArray(0)
      val caps = driver.parseDescriptors(rawDescriptors)
      val fd = connection.fileDescriptor

      val stale =
        synchronized(stateLock) {
          if (!isRegistered || gen != generation) {
            true
          } else {
            _activeDacFlow.value =
              DacDeviceState.Connected(
                device = device,
                connection = connection,
                capabilities = caps,
                fileDescriptor = fd,
              )
            false
          }
        }
      if (stale) {
        try {
          connection.close()
        } catch (_: Exception) {}
      }
    }
  }

  private fun disconnectCurrent() {
    val toClose =
      synchronized(stateLock) {
        val current = _activeDacFlow.value
        _activeDacFlow.value = DacDeviceState.Disconnected
        current as? DacDeviceState.Connected
      }
    if (toClose != null) {
      try {
        driver.stopStream()
      } catch (_: Exception) {}
      try {
        toClose.connection.close()
      } catch (_: Exception) {}
    }
  }
}
