package echo.music.iad1tya.ui.screens.library

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class LibraryActivitySnapshot(
  val lastActivityByKey: Map<String, Long> = emptyMap(),
  val pinnedOrder: List<String> = emptyList(),
) {
  fun isPinned(key: String): Boolean = key in pinnedOrder
  fun pinIndex(key: String): Int = pinnedOrder.indexOf(key)
  fun lastActivity(key: String): Long = lastActivityByKey[key] ?: 0L
}

/**
 * Lightweight, migration-free store for Library recency ("last opened / last played")
 * and Spotify-style user pins (max 4, ordered).
 */
@Singleton
class LibraryActivityStore
@Inject
constructor(
  @ApplicationContext context: Context,
) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  @Volatile private var lastWrittenActivityJson: String? = null
  @Volatile private var lastWrittenPinnedJson: String? = null

  private val prefsListener =
    android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
      when (key) {
        KEY_ACTIVITY_JSON -> {
          val raw = sp.getString(KEY_ACTIVITY_JSON, null)
          if (raw == lastWrittenActivityJson) return@OnSharedPreferenceChangeListener
          lastWrittenActivityJson = raw
          _snapshot.value = loadSnapshot()
        }
        KEY_PINNED_JSON -> {
          val raw = sp.getString(KEY_PINNED_JSON, null)
          if (raw == lastWrittenPinnedJson) return@OnSharedPreferenceChangeListener
          lastWrittenPinnedJson = raw
          _snapshot.value = loadSnapshot()
        }
        null -> {
          lastWrittenActivityJson = sp.getString(KEY_ACTIVITY_JSON, null)
          lastWrittenPinnedJson = sp.getString(KEY_PINNED_JSON, null)
          _snapshot.value = loadSnapshot()
        }
      }
    }

  private val _snapshot = MutableStateFlow(loadSnapshot())
  val snapshot: StateFlow<LibraryActivitySnapshot> = _snapshot.asStateFlow()

  init {
    lastWrittenActivityJson = prefs.getString(KEY_ACTIVITY_JSON, null)
    lastWrittenPinnedJson = prefs.getString(KEY_PINNED_JSON, null)
    prefs.registerOnSharedPreferenceChangeListener(prefsListener)
  }

  @Synchronized
  fun markOpened(key: String) {
    if (key.isBlank()) return
    val current = _snapshot.value
    val now = System.currentTimeMillis()
    val updatedMap = current.lastActivityByKey.toMutableMap().apply { put(key, now) }
    // Bound map size to keep prefs compact
    val trimmedMap =
      if (updatedMap.size > MAX_TRACKED_ITEMS) {
        updatedMap.entries
          .sortedByDescending { it.value }
          .take(MAX_TRACKED_ITEMS)
          .associate { it.key to it.value }
      } else {
        updatedMap
      }
    val next = current.copy(lastActivityByKey = trimmedMap)
    _snapshot.value = next
    persist(next)
  }

  @Synchronized
  fun markPlayed(key: String) = markOpened(key)

  @Synchronized
  fun togglePinWithResult(key: String): PinToggleResult {
    if (key.isBlank()) return PinToggleResult.Unpinned
    val current = _snapshot.value
    val list = current.pinnedOrder.toMutableList()
    val result: PinToggleResult
    if (key in list) {
      list.remove(key)
      result = PinToggleResult.Unpinned
    } else {
      if (list.size >= MAX_PINS) {
        return PinToggleResult.CapReached(MAX_PINS)
      }
      list.add(key)
      result = PinToggleResult.Pinned
    }
    val next = current.copy(pinnedOrder = list)
    _snapshot.value = next
    persist(next)
    return result
  }

  /**
   * Toggles pin state for [key]. Returns true if pinned, false if unpinned or rejected due to cap.
   */
  @Synchronized
  fun togglePin(key: String): Boolean = togglePinWithResult(key) == PinToggleResult.Pinned

  /** Replaces the ordered pinned list (used by drag-and-drop reorder in the 2×4 Pinned Grid). */
  @Synchronized
  fun setPinnedOrder(keys: List<String>) {
    val clean = keys.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_PINS)
    val current = _snapshot.value
    if (clean == current.pinnedOrder) return
    val next = current.copy(pinnedOrder = clean)
    _snapshot.value = next
    persist(next)
  }

  /**
   * Seeds default smart pins ONCE on first upgrade/install (`Liked Songs`, `Your Episodes` if >0,
   * `Downloaded` if >0). Never re-adds defaults if the user later unpins them!
   */
  @Synchronized
  fun seedDefaultPinsOnce(candidates: List<String>) {
    if (prefs.getBoolean(KEY_SEEDED_DEFAULT_PINS, false)) return
    prefs.edit().putBoolean(KEY_SEEDED_DEFAULT_PINS, true).apply()
    val current = _snapshot.value
    val merged = current.pinnedOrder.toMutableList()
    candidates.forEach { key ->
      if (merged.size < MAX_PINS && key.isNotBlank() && key !in merged) {
        merged.add(key)
      }
    }
    if (merged != current.pinnedOrder) {
      val next = current.copy(pinnedOrder = merged)
      _snapshot.value = next
      persist(next)
    }
  }

  @Synchronized
  fun movePin(key: String, delta: Int) {
    val current = _snapshot.value
    val list = current.pinnedOrder.toMutableList()
    val index = list.indexOf(key)
    if (index == -1) return
    val target = (index + delta).coerceIn(0, list.lastIndex)
    if (target == index) return
    list.removeAt(index)
    list.add(target, key)
    val next = current.copy(pinnedOrder = list)
    _snapshot.value = next
    persist(next)
  }

  private fun loadSnapshot(): LibraryActivitySnapshot {
    val activityMap = mutableMapOf<String, Long>()
    val pinnedList = mutableListOf<String>()

    prefs.getString(KEY_ACTIVITY_JSON, null)?.let { raw ->
      try {
        val obj = JSONObject(raw)
        val keys = obj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          activityMap[k] = obj.optLong(k, 0L)
        }
      } catch (_: Exception) {
      }
    }

    prefs.getString(KEY_PINNED_JSON, null)?.let { raw ->
      try {
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
          val item = arr.optString(i).trim()
          if (item.isNotEmpty() && item !in pinnedList) pinnedList.add(item)
        }
      } catch (_: Exception) {
      }
    }

    return LibraryActivitySnapshot(
      lastActivityByKey = activityMap,
      pinnedOrder = pinnedList.take(MAX_PINS),
    )
  }

  @Synchronized
  fun remove(key: String) {
    if (key.isBlank()) return
    val current = _snapshot.value
    val updatedMap = current.lastActivityByKey.toMutableMap().apply { remove(key) }
    val updatedPins = current.pinnedOrder.filterNot { it == key }
    val next = current.copy(lastActivityByKey = updatedMap, pinnedOrder = updatedPins)
    _snapshot.value = next
    persist(next)
  }

  /** One-time migration from legacy Room `playlist.isPinned` into the single pin SSOT (max 4). */
  @Synchronized
  fun migrateLegacyPinnedKeys(keys: List<String>) {
    if (prefs.getBoolean(KEY_MIGRATED_ROOM_PINS, false)) return
    val current = _snapshot.value
    val merged = current.pinnedOrder.toMutableList()
    for (k in keys) {
      if (merged.size >= MAX_PINS) break
      if (k.isNotBlank() && k !in merged) merged.add(k)
    }
    prefs.edit().putBoolean(KEY_MIGRATED_ROOM_PINS, true).apply()
    if (merged != current.pinnedOrder) {
      val next = current.copy(pinnedOrder = merged)
      _snapshot.value = next
      persist(next)
    }
  }

  /** Prunes stale pins/activity keys for removed synced items (keeps `smart:*` intact). */
  @Synchronized
  fun pruneMissingKeys(validKeys: Set<String>) {
    val current = _snapshot.value
    val nextPins = current.pinnedOrder.filter { it.startsWith("smart:") || it in validKeys }
    if (nextPins != current.pinnedOrder) {
      val next = current.copy(pinnedOrder = nextPins)
      _snapshot.value = next
      persist(next)
    }
  }

  private fun persist(snapshot: LibraryActivitySnapshot) {
    val activityObj = JSONObject()
    snapshot.lastActivityByKey.forEach { (k, v) -> activityObj.put(k, v) }
    val pinnedArr = JSONArray()
    snapshot.pinnedOrder.forEach { pinnedArr.put(it) }

    val activityJson = activityObj.toString()
    val pinnedJson = pinnedArr.toString()
    lastWrittenActivityJson = activityJson
    lastWrittenPinnedJson = pinnedJson

    prefs.edit()
      .putString(KEY_ACTIVITY_JSON, activityJson)
      .putString(KEY_PINNED_JSON, pinnedJson)
      .apply()
  }

  sealed interface PinToggleResult {
    data object Pinned : PinToggleResult
    data object Unpinned : PinToggleResult
    data class CapReached(val maxPins: Int) : PinToggleResult
  }

  companion object {
    private const val PREFS_NAME = "cadence_library_activity"
    private const val KEY_ACTIVITY_JSON = "last_activity_map"
    private const val KEY_PINNED_JSON = "pinned_order"
    private const val KEY_MIGRATED_ROOM_PINS = "migrated_room_pins_v1"
    private const val KEY_SEEDED_DEFAULT_PINS = "seeded_default_pins_v1"
    private const val MAX_TRACKED_ITEMS = 300
    const val MAX_PINS = 8

    fun isPinnedStatic(context: Context, key: String): Boolean {
      if (key.isBlank()) return false
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val arr = runCatching { JSONArray(prefs.getString(KEY_PINNED_JSON, null) ?: "[]") }.getOrDefault(JSONArray())
      for (i in 0 until arr.length()) {
        if (arr.optString(i) == key) return true
      }
      return false
    }

    fun togglePinStatic(context: Context, key: String): Boolean {
      if (key.isBlank()) return false
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val arr = runCatching { JSONArray(prefs.getString(KEY_PINNED_JSON, null) ?: "[]") }.getOrDefault(JSONArray())
      val list = mutableListOf<String>()
      for (i in 0 until arr.length()) {
        val item = arr.optString(i).trim()
        if (item.isNotEmpty() && item !in list) list.add(item)
      }
      val nowPinned =
        if (key in list) {
          list.remove(key)
          false
        } else {
          if (list.size >= MAX_PINS) return false
          list.add(key)
          true
        }
      val nextArr = JSONArray()
      list.forEach { nextArr.put(it) }
      prefs.edit().putString(KEY_PINNED_JSON, nextArr.toString()).apply()
      return nowPinned
    }

    /** Lightweight recency bump for screens without injected [LibraryActivityStore]. */
    fun markOpenedStatic(context: Context, key: String) {
      if (key.isBlank()) return
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val obj =
        runCatching { JSONObject(prefs.getString(KEY_ACTIVITY_JSON, null) ?: "{}") }
          .getOrDefault(JSONObject())
      obj.put(key, System.currentTimeMillis())
      val finalObj =
        if (obj.length() > MAX_TRACKED_ITEMS) {
          val entries = buildList {
            val keys = obj.keys()
            while (keys.hasNext()) {
              val k = keys.next()
              add(k to obj.optLong(k, 0L))
            }
          }
          JSONObject().apply {
            entries
              .sortedByDescending { it.second }
              .take(MAX_TRACKED_ITEMS)
              .forEach { (k, v) -> put(k, v) }
          }
        } else {
          obj
        }
      prefs.edit().putString(KEY_ACTIVITY_JSON, finalObj.toString()).apply()
    }

    /** Lightweight pin/recency cleanup when an item is deleted/unfollowed. */
    fun removeStatic(context: Context, key: String) {
      if (key.isBlank()) return
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val obj =
        runCatching { JSONObject(prefs.getString(KEY_ACTIVITY_JSON, null) ?: "{}") }
          .getOrDefault(JSONObject())
      obj.remove(key)
      val arr =
        runCatching { JSONArray(prefs.getString(KEY_PINNED_JSON, null) ?: "[]") }
          .getOrDefault(JSONArray())
      val nextArr = JSONArray()
      for (i in 0 until arr.length()) {
        val item = arr.optString(i)
        if (item.isNotBlank() && item != key) nextArr.put(item)
      }
      prefs.edit()
        .putString(KEY_ACTIVITY_JSON, obj.toString())
        .putString(KEY_PINNED_JSON, nextArr.toString())
        .apply()
    }
  }
}
