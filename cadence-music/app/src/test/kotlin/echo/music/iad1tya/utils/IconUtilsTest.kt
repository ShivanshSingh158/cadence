package echo.music.iad1tya.utils

import android.content.ComponentName
import android.content.pm.PackageManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class IconUtilsTest {
  @Test
  fun legacyPersistedValuesSafelyFallBackToCadenceDefaults() {
    assertEquals(AppIconType.DEFAULT, AppIconType.fromValue(0))
    assertEquals(AppIconType.DEFAULT, AppIconType.fromValue(1))
    assertEquals(AppIconType.DEFAULT, AppIconType.fromValue(99))
    assertEquals(AppLauncherName.CADENCE, AppLauncherName.fromValue(0))
    assertEquals(AppLauncherName.CADENCE, AppLauncherName.fromValue(1))
  }

  @Test
  fun migrateToCadenceAliasEnablesPrimaryAndDisablesAllLegacyShims() {
    val context = RuntimeEnvironment.getApplication()
    val pm = context.packageManager

    val primary = ComponentName(context, IconUtils.PRIMARY_ALIAS)
    val legacySpotify = ComponentName(context, IconUtils.LEGACY_MIGRATION_ALIASES.first())

    // Simulate an existing user who previously switched to a removed alias
    pm.setComponentEnabledSetting(
      legacySpotify,
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      PackageManager.DONT_KILL_APP,
    )
    pm.setComponentEnabledSetting(
      primary,
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      PackageManager.DONT_KILL_APP,
    )

    IconUtils.migrateToCadenceAliasIfNeeded(context)

    assertEquals(
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      pm.getComponentEnabledSetting(primary),
    )
    IconUtils.LEGACY_MIGRATION_ALIASES.forEach { aliasClass ->
      assertEquals(
        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
        pm.getComponentEnabledSetting(ComponentName(context, aliasClass)),
      )
    }
  }
}
