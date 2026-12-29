package echo.music.iad1tya.podcast

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import echo.music.iad1tya.utils.AppContextHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Persistent bidirectional link map between podcast show playlists (`PL...` / stripped `MPSP`/`VL`)
 * and their owning creator YouTube channels (`UC...`).
 *
 * Populated automatically whenever any authoritative surface learns a pairing:
 * - [PodcastChannelScreen] (`Shows` tab playlists -> parent `UC...`)
 * - [OnlinePlaylistViewModel] (`playlist.author?.id` when `UC...`)
 * - [PodcastContentRepository] / [VerifiedChannelResolver]
 * - [PodcastFollowRepository]
 *
 * Guarantees that following/unfollowing either a Creator (`UC...`) or their primary Show
 * (`PL/MPSP`) updates BOTH in sync across every screen in 0 ms and prevents duplicate entries
 * in `ManageFollowingScreen` and `ChoosePodcastsScreen`.
 */
object ShowChannelLinkStore {
  const val PREFS_NAME = "show_channel_links"
  private const val KEY_MAP_JSON = "show_to_channel_json"
  private const val MAX_LINKS = 1000

  private val lock = Any()
  private val _showToChannel = MutableStateFlow<Map<String, String>>(emptyMap())
  val showToChannel: StateFlow<Map<String, String>> = _showToChannel.asStateFlow()

  @Volatile private var initialized = false
  private var listenerRef: SharedPreferences.OnSharedPreferenceChangeListener? = null

  private fun prefsOrNull(context: Context? = null): SharedPreferences? {
    val ctx = context?.applicationContext ?: runCatching { AppContextHolder.appContext }.getOrNull()
    return ctx?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  fun ensureLoaded(context: Context? = null) {
    if (initialized) return
    synchronized(lock) {
      if (initialized) return
      val prefs = prefsOrNull(context) ?: return
      initialized = true
      _showToChannel.value = readMap(prefs)
      val listener =
        SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
          if (key == KEY_MAP_JSON || key == null) {
            _showToChannel.value = readMap(sp)
          }
        }
      listenerRef = listener
      prefs.registerOnSharedPreferenceChangeListener(listener)
    }
  }

  /** Links a show playlist ID (`MPSP...`/`VL...`/`PL...`) to an authoritative `UC...` channel ID. */
  fun link(
    showId: String?,
    channelId: String?,
    context: Context? = null,
  ) {
    val showKey = PodcastIdNormalizer.canonicalKey(showId)
    val chanKey = PodcastIdNormalizer.canonicalKey(channelId)
    if (showKey.isBlank() || chanKey.isBlank()) return
    if (!PodcastIdNormalizer.isChannelId(chanKey)) return
    if (PodcastIdNormalizer.isChannelId(showKey) || PodcastIdNormalizer.isHandle(showKey)) return
    if (PodcastIdNormalizer.isSystemOrLocalPlaylistId(showKey) || PodcastIdNormalizer.isRandomLocalDbId(showKey)) return

    ensureLoaded(context)
    synchronized(lock) {
      val current = _showToChannel.value
      if (current[showKey] == chanKey) return
      val next = LinkedHashMap<String, String>(current.size + 1)
      current.forEach { (k, v) -> if (k != showKey) next[k] = v }
      next[showKey] = chanKey
      while (next.size > MAX_LINKS) {
        val oldestKey = next.keys.firstOrNull() ?: break
        next.remove(oldestKey)
      }
      _showToChannel.value = next.toMap()
      persist(next, context)
    }
  }

  /** Batch-links multiple show playlists to one creator `UC...` channel in a single disk write. */
  fun linkAll(
    showIds: Collection<String>,
    channelId: String?,
    context: Context? = null,
  ) {
    val chanKey = PodcastIdNormalizer.canonicalKey(channelId)
    if (!PodcastIdNormalizer.isChannelId(chanKey) || showIds.isEmpty()) return

    ensureLoaded(context)
    synchronized(lock) {
      val current = _showToChannel.value
      var dirty = false
      val next = LinkedHashMap<String, String>(current)
      for (raw in showIds) {
        val showKey = PodcastIdNormalizer.canonicalKey(raw)
        if (
          showKey.isBlank() ||
            PodcastIdNormalizer.isChannelId(showKey) ||
            PodcastIdNormalizer.isHandle(showKey) ||
            PodcastIdNormalizer.isSystemOrLocalPlaylistId(showKey) ||
            PodcastIdNormalizer.isRandomLocalDbId(showKey)
        ) {
          continue
        }
        if (next[showKey] != chanKey) {
          next.remove(showKey)
          next[showKey] = chanKey
          dirty = true
        }
      }
      if (!dirty) return
      while (next.size > MAX_LINKS) {
        val oldestKey = next.keys.firstOrNull() ?: break
        next.remove(oldestKey)
      }
      _showToChannel.value = next.toMap()
      persist(next, context)
    }
  }

  /** Returns the linked `UC...` channel ID for a show playlist ID, or `null` if unknown. */
  fun linkedChannelFor(
    rawId: String?,
    snapshot: Map<String, String> = _showToChannel.value,
  ): String? {
    ensureLoaded()
    val key = PodcastIdNormalizer.canonicalKey(rawId)
    if (key.isBlank()) return null
    if (PodcastIdNormalizer.isChannelId(key)) return key
    return snapshot[key]?.takeIf { PodcastIdNormalizer.isChannelId(it) }
  }

  /** Returns all show keys linked to the given `UC...` channel ID. */
  fun linkedShowsFor(
    channelId: String?,
    snapshot: Map<String, String> = _showToChannel.value,
  ): Set<String> {
    ensureLoaded()
    val chanKey = PodcastIdNormalizer.canonicalKey(channelId)
    if (!PodcastIdNormalizer.isChannelId(chanKey)) return emptySet()
    return snapshot.entries
      .asSequence()
      .filter { it.value == chanKey }
      .map { it.key }
      .toSet()
  }

  /**
   * Returns the complete equivalence set of canonical keys for [rawId] (the entity itself,
   * its linked `UC...` creator if known, and all shows linked to that creator).
   */
  fun relatedKeys(
    rawId: String?,
    explicitChannelId: String? = null,
    snapshot: Map<String, String> = _showToChannel.value,
  ): Set<String> {
    val key = PodcastIdNormalizer.canonicalKey(rawId)
    val explicitChan = PodcastIdNormalizer.canonicalKey(explicitChannelId)
    val out = LinkedHashSet<String>()
    if (key.isNotBlank()) out.add(key)
    if (PodcastIdNormalizer.isChannelId(explicitChan)) out.add(explicitChan)

    val resolvedChannel =
      when {
        PodcastIdNormalizer.isChannelId(key) -> key
        PodcastIdNormalizer.isChannelId(explicitChan) -> explicitChan
        else -> snapshot[key]
      }
    if (!resolvedChannel.isNullOrBlank() && PodcastIdNormalizer.isChannelId(resolvedChannel)) {
      out.add(resolvedChannel)
      snapshot.forEach { (show, chan) ->
        if (chan == resolvedChannel) out.add(show)
      }
    }
    return out
  }

  /** Test-only reset helper (in-memory only, optionally seeds links). */
  internal fun resetForTest(seed: Map<String, String> = emptyMap()) {
    synchronized(lock) {
      initialized = true
      _showToChannel.value = seed.toMap()
    }
  }

  private fun readMap(prefs: SharedPreferences): Map<String, String> {
    val raw = prefs.getString(KEY_MAP_JSON, null) ?: return emptyMap()
    return runCatching {
      val obj = JSONObject(raw)
      buildMap {
        obj.keys().forEach { k ->
          val v = obj.optString(k).trim()
          val cleanK = PodcastIdNormalizer.canonicalKey(k)
          if (cleanK.isNotBlank() && PodcastIdNormalizer.isChannelId(v)) {
            put(cleanK, v)
          }
        }
      }
    }.getOrDefault(emptyMap())
  }

  private fun persist(map: Map<String, String>, context: Context? = null) {
    val prefs = prefsOrNull(context) ?: return
    val obj = JSONObject()
    map.forEach { (k, v) -> obj.put(k, v) }
    prefs.edit { putString(KEY_MAP_JSON, obj.toString()) }
  }
}
