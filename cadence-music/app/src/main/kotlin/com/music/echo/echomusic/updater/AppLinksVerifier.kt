package echo.music.iad1tya.echomusic.updater

import android.content.Context
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.net.Uri
import android.os.Build
import android.provider.Settings

enum class AppLinksStatus {
  VERIFIED,
  SELECTED,
  NOT_VERIFIED,
  UNSUPPORTED_OS,
}

object AppLinksVerifier {
  const val PRIMARY_HOST = "cadenceplay.vercel.app"

  fun checkStatus(context: Context): AppLinksStatus {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
      return AppLinksStatus.UNSUPPORTED_OS
    }
    return runCatching {
      val manager = context.getSystemService(DomainVerificationManager::class.java)
        ?: return AppLinksStatus.UNSUPPORTED_OS
      val userState = manager.getDomainVerificationUserState(context.packageName)
        ?: return AppLinksStatus.NOT_VERIFIED
      when (userState.hostToStateMap[PRIMARY_HOST]) {
        DomainVerificationUserState.DOMAIN_STATE_VERIFIED -> AppLinksStatus.VERIFIED
        DomainVerificationUserState.DOMAIN_STATE_SELECTED -> AppLinksStatus.SELECTED
        else -> AppLinksStatus.NOT_VERIFIED
      }
    }.getOrDefault(AppLinksStatus.NOT_VERIFIED)
  }

  fun statusSubtitle(status: AppLinksStatus): String =
    when (status) {
      AppLinksStatus.VERIFIED -> "Verified · links open straight in app"
      AppLinksStatus.SELECTED -> "Enabled · links open in app"
      AppLinksStatus.NOT_VERIFIED -> "Tap to enable opening links in app"
      AppLinksStatus.UNSUPPORTED_OS -> "cadenceplay.vercel.app/verify"
    }

  fun openAppLinksSettings(context: Context) {
    val pkgUri = Uri.parse("package:${context.packageName}")
    val intent =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, pkgUri)
      } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
      }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    runCatching { context.startActivity(intent) }.onFailure {
      runCatching {
        context.startActivity(
          Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          },
        )
      }
    }
  }
}
