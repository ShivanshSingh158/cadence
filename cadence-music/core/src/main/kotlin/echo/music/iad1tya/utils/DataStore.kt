package echo.music.iad1tya.utils

import android.content.Context
import android.os.Looper
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import echo.music.iad1tya.extensions.toEnum
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.properties.ReadOnlyProperty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import timber.log.Timber

val Context.dataStore: DataStore<Preferences> by
  preferencesDataStore(
    name = "settings",
    corruptionHandler =
      ReplaceFileCorruptionHandler { ex ->
        Timber.tag("DataStore").e(ex, "Settings DataStore corrupted; resetting to empty preferences")
        emptyPreferences()
      },
  )

@Volatile var cachedSettingsPreferences: Preferences? = null

private val settingsWarmInFlight = AtomicBoolean(false)

internal fun isMainThread(): Boolean =
  try {
    Looper.getMainLooper()?.thread === Thread.currentThread()
  } catch (_: Throwable) {
    false
  }

/**
 * Pre-warms [cachedSettingsPreferences] off the main thread so subsequent synchronous reads never
 * block on disk I/O. Safe to call repeatedly from `App.onCreate()` or background workers.
 */
suspend fun DataStore<Preferences>.warmSettingsCache(): Preferences? {
  cachedSettingsPreferences?.let { return it }
  return try {
    data.first().also { cachedSettingsPreferences = it }
  } catch (ce: kotlinx.coroutines.CancellationException) {
    throw ce
  } catch (e: Exception) {
    Timber.tag("DataStore").w(e, "Failed pre-warming settings DataStore cache")
    null
  }
}

/**
 * Fires a single guarded background pre-warm of [cachedSettingsPreferences] without blocking the
 * caller thread. Retries automatically on the next call if a previous attempt failed transiently.
 */
fun DataStore<Preferences>.warmSettingsCacheAsync() {
  if (cachedSettingsPreferences != null) return
  if (!settingsWarmInFlight.compareAndSet(false, true)) return
  CadenceBackgroundScope.io.launch {
    try {
      warmSettingsCache()
    } finally {
      settingsWarmInFlight.set(false)
    }
  }
}

/** Non-blocking read from the in-memory snapshot only; triggers async pre-warm if cold. */
fun <T> DataStore<Preferences>.getCached(key: Preferences.Key<T>): T? {
  val cached = cachedSettingsPreferences
  if (cached == null) {
    warmSettingsCacheAsync()
    return null
  }
  return try {
    cached[key]
  } catch (e: Exception) {
    Timber.tag("DataStore").w(e, "Failed reading cached key=${key.name}")
    null
  }
}

/** Non-blocking read from the in-memory snapshot with fallback; triggers async pre-warm if cold. */
fun <T> DataStore<Preferences>.getCached(
  key: Preferences.Key<T>,
  defaultValue: T,
): T = getCached(key) ?: defaultValue

/** Non-blocking suspend read that populates [cachedSettingsPreferences] if needed. */
suspend fun <T> DataStore<Preferences>.getAsync(key: Preferences.Key<T>): T? {
  val prefs = cachedSettingsPreferences ?: warmSettingsCache() ?: return null
  return try {
    prefs[key]
  } catch (e: Exception) {
    Timber.tag("DataStore").w(e, "Failed reading async key=${key.name}")
    null
  }
}

/** Non-blocking suspend read with default fallback. */
suspend fun <T> DataStore<Preferences>.getAsync(
  key: Preferences.Key<T>,
  defaultValue: T,
): T = getAsync(key) ?: defaultValue

operator fun <T> DataStore<Preferences>.get(key: Preferences.Key<T>): T? {
  cachedSettingsPreferences?.let { cached ->
    return try {
      cached[key]
    } catch (e: Exception) {
      Timber.tag("DataStore").w(e, "Failed reading cached key=${key.name}")
      null
    }
  }
  // Never block the main thread on cold start; warm asynchronously and return null.
  if (isMainThread()) {
    warmSettingsCacheAsync()
    return null
  }
  return runBlocking(Dispatchers.IO) {
    try {
      data.first().also { cachedSettingsPreferences = it }[key]
    } catch (e: Exception) {
      Timber.tag("DataStore").w(e, "Failed reading key=${key.name}")
      null
    }
  }
}

fun <T> DataStore<Preferences>.get(
  key: Preferences.Key<T>,
  defaultValue: T,
): T {
  cachedSettingsPreferences?.let { cached ->
    return try {
      cached[key] ?: defaultValue
    } catch (e: Exception) {
      Timber.tag("DataStore").w(e, "Failed reading cached key=${key.name}; using default")
      defaultValue
    }
  }
  // Never block the main thread on cold start; warm asynchronously and fall back safely.
  if (isMainThread()) {
    warmSettingsCacheAsync()
    return defaultValue
  }
  return runBlocking(Dispatchers.IO) {
    (try {
      data.first().also { cachedSettingsPreferences = it }[key]
    } catch (e: Exception) {
      Timber.tag("DataStore").w(e, "Failed reading key=${key.name}; using default")
      null
    }) ?: defaultValue
  }
}

fun <T> preference(
  context: Context,
  key: Preferences.Key<T>,
  defaultValue: T,
) =
  ReadOnlyProperty<Any?, T> { _, _ ->
    (try {
      context.dataStore[key]
    } catch (e: Exception) {
      Timber.tag("DataStore").w(e, "Failed reading preference key=${key.name}")
      null
    }) ?: defaultValue
  }

inline fun <reified T : Enum<T>> enumPreference(
  context: Context,
  key: Preferences.Key<String>,
  defaultValue: T,
) =
  ReadOnlyProperty<Any?, T> { _, _ ->
    (try {
        context.dataStore[key]
      } catch (e: Exception) {
        Timber.tag("DataStore").w(e, "Failed reading enum preference key=${key.name}")
        null
      })
      .toEnum(defaultValue)
  }
