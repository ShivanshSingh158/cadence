package echo.music.iad1tya.viewmodels

import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import echo.music.iad1tya.App
import echo.music.iad1tya.constants.AccountChannelHandleKey
import echo.music.iad1tya.constants.AccountEmailKey
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.constants.DataSyncIdKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.VisitorDataKey
import echo.music.iad1tya.utils.SyncUtils
import echo.music.iad1tya.utils.dataStore
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class AccountSettingsViewModel
@Inject
constructor(
  private val syncUtils: SyncUtils,
) : ViewModel() {

  fun logoutAndClearSyncedContent(context: Context, onCookieChange: (String) -> Unit) {
    viewModelScope.launch(Dispatchers.IO) {
      // Await synced-data wipe BEFORE clearing account state and notifying Compose on Main.
      syncUtils.clearAllSyncedContentSuspend()
      App.forgetAccount(context)
      withContext(Dispatchers.Main) { onCookieChange("") }
    }
  }

  fun logoutKeepData(context: Context, onCookieChange: (String) -> Unit) {
    viewModelScope.launch(Dispatchers.IO) {
      App.forgetAccount(context)
      withContext(Dispatchers.Main) { onCookieChange("") }
    }
  }

  fun saveTokenAndRestart(
    context: Context,
    cookie: String,
    visitorData: String,
    dataSyncId: String,
    accountName: String,
    accountEmail: String,
    accountChannelHandle: String,
  ) {
    viewModelScope.launch(Dispatchers.IO) {
      // Clear Account A in-RAM caches, premium state & pending offline mutations before switching
      // because FLAG_ACTIVITY_CLEAR_TASK reuses the same OS process.
      echo.music.iad1tya.utils.YTPlayerUtils.resetPremiumCheck(clearActiveFlag = true)
      echo.music.iad1tya.utils.InnerTubeXResolver.onSessionChanged()
      echo.music.iad1tya.ui.screens.home.HomeSnapshotCache.clearAccountKey(context)
      echo.music.iad1tya.playback.AutoHomeSnapshotStore.clearAll(context)
      echo.music.iad1tya.spotify.LibrarySyncQueue.clearAllStatic(context)
      syncUtils.cancelAllSyncs()
      syncUtils.clearAllSyncedContentSuspend()
      runCatching { echo.music.iad1tya.playback.MusicService.currentInstance()?.clearSongUrlCache() }
      com.music.innertube.YouTube.cookie = cookie
      com.music.innertube.YouTube.visitorData = visitorData.takeIf { it.isNotBlank() }
      com.music.innertube.YouTube.dataSyncId = dataSyncId.takeIf { it.isNotBlank() }
      context.dataStore.edit { settings ->
        settings[InnerTubeCookieKey] = cookie
        settings[VisitorDataKey] = visitorData
        settings[DataSyncIdKey] = dataSyncId
        settings[AccountNameKey] = accountName
        settings[AccountEmailKey] = accountEmail
        settings[AccountChannelHandleKey] = accountChannelHandle
        settings.remove(echo.music.iad1tya.constants.LastFullSyncKey)
      }
      withContext(Dispatchers.Main) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
      }
    }
  }
}
