package echo.music.iad1tya.utils

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import echo.music.iad1tya.R
import timber.log.Timber

enum class AppIconType(val value: Int, val label: String) {
  DEFAULT(0, "Cadence");

  companion object {
    /** Maps any legacy persisted ordinal (including removed third-party aliases) safely to DEFAULT. */
    fun fromValue(value: Int): AppIconType =
      entries.firstOrNull { it.value == value } ?: DEFAULT
  }
}

enum class AppLauncherName(val value: Int, val label: String) {
  CADENCE(0, "Cadence");

  companion object {
    /** Maps any legacy persisted ordinal (including removed third-party aliases) safely to CADENCE. */
    fun fromValue(value: Int): AppLauncherName =
      entries.firstOrNull { it.value == value } ?: CADENCE
  }
}

/**
 * Provides Cadence Music branding resources and performs safe PackageManager migration from
 * removed legacy launcher aliases back to [PRIMARY_ALIAS] so existing users never lose their
 * home-screen icon on upgrade.
 */
object IconUtils {
  const val PRIMARY_ALIAS = "echo.music.iad1tya.MainActivityAlias"

  /**
   * Legacy alias class names temporarily retained in AndroidManifest.xml (re-pointed to Cadence
   * icon & name) purely so upgrades migrate PackageManager cleanly in v1.4.44. Delete in v1.4.45+.
   */
  val LEGACY_MIGRATION_ALIASES =
    listOf(
      "echo.music.iad1tya.MainActivityCadenceSpotifyName",
      "echo.music.iad1tya.MainActivitySpotifyCadenceName",
      "echo.music.iad1tya.MainActivitySpotifySpotifyName",
    )

  private const val PREFS_NAME = "cadence_launcher_brand"
  private const val KEY_ICON = "icon_type"
  private const val KEY_NAME = "launcher_name"
  private const val KEY_MIGRATED_CADENCE_ONLY = "migrated_cadence_only_v1"

  @Volatile private var migratedInProcess = false
  private var taskDescriptionBitmap: Bitmap? = null

  fun getActiveIconType(context: Context): AppIconType = AppIconType.DEFAULT

  fun getActiveLauncherName(context: Context): AppLauncherName = AppLauncherName.CADENCE

  fun getActiveAppName(context: Context): String = "Cadence Music"

  fun getActiveBrandShortName(context: Context): String = "Cadence"

  /** Clean logo-only foreground mark (no dark adaptive backdrop disc) for splash & brand cards. */
  fun getActiveLogoForegroundRes(context: Context): Int = R.drawable.ic_launcher_foreground

  /** Monochrome/tintable silhouette mark for artwork placeholders & inline badges. */
  fun getActiveLogoMarkRes(context: Context): Int = R.drawable.ic_cadence_notification

  fun getActiveNotificationIconRes(context: Context): Int = R.drawable.ic_cadence_notification

  fun getActiveWidgetLogoRes(context: Context): Int = R.drawable.ic_widget_soundwave_logo

  /**
   * One-time safe migration for users upgrading from builds that offered alternate third-party
   * launcher aliases. Always enables [PRIMARY_ALIAS] FIRST before disabling legacy aliases so
   * Android's launcher never transiently observes zero enabled entry points.
   */
  fun migrateToCadenceAliasIfNeeded(context: Context) {
    if (migratedInProcess) return
    val appCtx = context.applicationContext ?: context
    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val pm = appCtx.packageManager
    val primary = ComponentName(appCtx, PRIMARY_ALIAS)
    val primaryState = runCatching { pm.getComponentEnabledSetting(primary) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
    val anyLegacyEnabled =
      LEGACY_MIGRATION_ALIASES.any { aliasClass ->
        runCatching { pm.getComponentEnabledSetting(ComponentName(appCtx, aliasClass)) }
          .getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DISABLED) ==
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED
      }

    if (prefs.getBoolean(KEY_MIGRATED_CADENCE_ONLY, false) &&
      primaryState != PackageManager.COMPONENT_ENABLED_STATE_DISABLED &&
      !anyLegacyEnabled
    ) {
      migratedInProcess = true
      return
    }

    runCatching {
      // Step 1: Enable primary Cadence alias FIRST so launcher icon never vanishes.
      pm.setComponentEnabledSetting(
        primary,
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
        PackageManager.DONT_KILL_APP,
      )
    }.onFailure {
      Timber.e(it, "Failed to enable primary launcher alias %s", PRIMARY_ALIAS)
      return
    }

    // Step 2: Disable all legacy migration shim aliases.
    LEGACY_MIGRATION_ALIASES.forEach { aliasClass ->
      runCatching {
        val comp = ComponentName(appCtx, aliasClass)
        if (pm.getComponentEnabledSetting(comp) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
          pm.setComponentEnabledSetting(
            comp,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
          )
        }
      }
    }

    prefs.edit()
      .putInt(KEY_ICON, AppIconType.DEFAULT.value)
      .putInt(KEY_NAME, AppLauncherName.CADENCE.value)
      .putBoolean(KEY_MIGRATED_CADENCE_ONLY, true)
      .apply()
    migratedInProcess = true
  }

  /**
   * Updates the Android Recent Apps (Overview) card title and icon to match Cadence Music.
   * Supplies a rendered ARGB_8888 Bitmap because Android 13+ / OEM Recents ignore adaptive XML IDs.
   */
  fun applyTaskDescription(
    activity: Activity,
    iconType: AppIconType = AppIconType.DEFAULT,
    launcherName: AppLauncherName = AppLauncherName.CADENCE,
  ) {
    runCatching {
      val bmp = getOrRenderTaskDescriptionBitmap(activity, R.mipmap.ic_launcher)
      @Suppress("DEPRECATION")
      val desc = ActivityManager.TaskDescription("Cadence Music", bmp)
      activity.setTaskDescription(desc)
    }.onFailure {
      Timber.w(it, "Failed to update TaskDescription")
    }
  }

  @Synchronized
  private fun getOrRenderTaskDescriptionBitmap(context: Context, resId: Int): Bitmap? {
    val cached = taskDescriptionBitmap
    if (cached != null && !cached.isRecycled) return cached
    val rendered = drawableToBitmap(context, resId) ?: return null
    taskDescriptionBitmap = rendered
    return rendered
  }

  private fun drawableToBitmap(context: Context, resId: Int): Bitmap? {
    val drawable = ContextCompat.getDrawable(context, resId) ?: return null
    val size = 192
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap
  }

  private fun findActivity(context: Context): Activity? {
    var ctx = context
    while (ctx is android.content.ContextWrapper) {
      if (ctx is Activity) return ctx
      ctx = ctx.baseContext
    }
    return null
  }

  fun setLauncher(
    context: Context,
    iconType: AppIconType,
    launcherName: AppLauncherName,
  ) {
    migratedInProcess = false
    migrateToCadenceAliasIfNeeded(context)
    findActivity(context)?.let { activity -> applyTaskDescription(activity) }
  }

  fun setIcon(context: Context, iconType: AppIconType) {
    setLauncher(context, iconType, AppLauncherName.CADENCE)
  }
}
