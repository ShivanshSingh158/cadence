package echo.music.iad1tya.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.podcast.PodcastIdNormalizer
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

enum class PodcastSyncState {
  LOCAL_SIGNED_OUT,
  SYNCING,
  PENDING_RETRY,
  FAILED,
  SYNCED;

  companion object {
    fun fromPersisted(raw: String?): PodcastSyncState =
      when (raw) {
        "SYNCED" -> SYNCED
        "SYNCING" -> SYNCING
        "PENDING", "PENDING_RETRY" -> PENDING_RETRY
        "FAILED" -> FAILED
        "LOCAL", "LOCAL_SIGNED_OUT" -> LOCAL_SIGNED_OUT
        else -> LOCAL_SIGNED_OUT
      }
  }
}

/**
 * Reactive store for podcast metadata & preferences.
 *
 * Key architecture guarantees (hardened against split-brain & stale StateFlow):
 * 1. [knownShowTypeIds] tracks *"is this `PL`/`MPSP` playlist a podcast show?"* (silently filled
 *    when opening a show page — NEVER means "user followed this show").
 * 2. [ids] tracks user-followed canonical keys (kept in sync via [OnSharedPreferenceChangeListener]
 *    so even static pref writes immediately propagate across every open screen!).
 * 3. [notifyMutedIds], [defaultPlayNextMap], [syncStates], [lastYtSyncMs], and
 *    [syncUnfollowsToYouTube] all react live across screens without manual `prefRevision` hacks.
 */
@Singleton
class PodcastShowStore @Inject constructor(@ApplicationContext private val context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private val _ids = MutableStateFlow(loadNormalizedSet(prefs, KEY_IDS))
  val ids: StateFlow<Set<String>> = _ids.asStateFlow()

  private val _knownShowTypeIds = MutableStateFlow(loadKnownShowTypeSet(prefs))
  /** Playlist IDs known to be podcast shows (type metadata only — opening never follows). */
  val knownShowTypeIds: StateFlow<Set<String>> = _knownShowTypeIds.asStateFlow()

  private val _notifyMutedIds = MutableStateFlow(loadNormalizedSet(prefs, KEY_NOTIFY_MUTED_IDS))
  val notifyMutedIds: StateFlow<Set<String>> = _notifyMutedIds.asStateFlow()

  private val _defaultPlayNextMap = MutableStateFlow(loadDefaultPlayNextMap(prefs))
  val defaultPlayNextMap: StateFlow<Map<String, Boolean>> = _defaultPlayNextMap.asStateFlow()

  private val _preferredLanguage =
    MutableStateFlow(prefs.getString(KEY_PREFERRED_LANG, "both") ?: "both")
  val preferredLanguage: StateFlow<String> = _preferredLanguage.asStateFlow()

  private val _syncUnfollowsToYouTube =
    MutableStateFlow(prefs.getBoolean(KEY_SYNC_UNFOLLOWS_YT, true))
  val syncUnfollowsToYouTube: StateFlow<Boolean> = _syncUnfollowsToYouTube.asStateFlow()

  private val _syncStates = MutableStateFlow(loadSyncStatesFromPrefs(context))
  val syncStates: StateFlow<Map<String, PodcastSyncState>> = _syncStates.asStateFlow()

  private val _lastYtSyncMs = MutableStateFlow(prefs.getLong(KEY_LAST_YT_SYNC_MS, 0L))
  val lastYtSyncMs: StateFlow<Long> = _lastYtSyncMs.asStateFlow()

  private val _pendingSyncCount =
    MutableStateFlow(echo.music.iad1tya.spotify.LibrarySyncQueue.countStatic(context))
  val pendingSyncCount: StateFlow<Int> = _pendingSyncCount.asStateFlow()

  private val _blockedTopics = MutableStateFlow(loadBlockedTopics(prefs))
  val blockedTopics: StateFlow<Set<String>> = _blockedTopics.asStateFlow()

  private val _podcastRegionOverride =
    MutableStateFlow(prefs.getString(KEY_PODCAST_REGION_OVERRIDE, REGION_AUTO) ?: REGION_AUTO)
  val podcastRegionOverride: StateFlow<String> = _podcastRegionOverride.asStateFlow()

  private val _dismissedEpisodeIds =
    MutableStateFlow(prefs.getStringSet(KEY_DISMISSED_EPISODES, null).orEmpty().toSet())
  val dismissedEpisodeIds: StateFlow<Set<String>> = _dismissedEpisodeIds.asStateFlow()

  private val prefsListener =
    SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
      when {
        key == null -> {
          _ids.value = loadNormalizedSet(sp, KEY_IDS)
          _knownShowTypeIds.value = loadKnownShowTypeSet(sp)
          _notifyMutedIds.value = loadNormalizedSet(sp, KEY_NOTIFY_MUTED_IDS)
          _defaultPlayNextMap.value = loadDefaultPlayNextMap(sp)
          _preferredLanguage.value = sp.getString(KEY_PREFERRED_LANG, "both") ?: "both"
          _syncUnfollowsToYouTube.value = sp.getBoolean(KEY_SYNC_UNFOLLOWS_YT, true)
          lastWrittenSyncMapJson = sp.getString(KEY_SYNC_STATUS_MAP, null)
          _syncStates.value = loadSyncStatesFromPrefs(context)
          _lastYtSyncMs.value = sp.getLong(KEY_LAST_YT_SYNC_MS, 0L)
          _blockedTopics.value = loadBlockedTopics(sp)
          _podcastRegionOverride.value = sp.getString(KEY_PODCAST_REGION_OVERRIDE, REGION_AUTO) ?: REGION_AUTO
        }
        key == KEY_IDS -> _ids.value = loadNormalizedSet(sp, KEY_IDS)
        key == KEY_KNOWN_SHOW_TYPE_IDS -> _knownShowTypeIds.value = loadKnownShowTypeSet(sp)
        key == KEY_NOTIFY_MUTED_IDS -> _notifyMutedIds.value = loadNormalizedSet(sp, KEY_NOTIFY_MUTED_IDS)
        key == KEY_PREFERRED_LANG -> _preferredLanguage.value = sp.getString(KEY_PREFERRED_LANG, "both") ?: "both"
        key == KEY_SYNC_UNFOLLOWS_YT -> _syncUnfollowsToYouTube.value = sp.getBoolean(KEY_SYNC_UNFOLLOWS_YT, true)
        key == KEY_SYNC_STATUS_MAP -> {
          val raw = sp.getString(KEY_SYNC_STATUS_MAP, null)
          if (raw == lastWrittenSyncMapJson) return@OnSharedPreferenceChangeListener
          lastWrittenSyncMapJson = raw
          _syncStates.value = loadSyncStatesFromPrefs(context)
        }
        key == KEY_LAST_YT_SYNC_MS -> _lastYtSyncMs.value = sp.getLong(KEY_LAST_YT_SYNC_MS, 0L)
        key == KEY_BLOCKED_TOPICS -> _blockedTopics.value = loadBlockedTopics(sp)
        key == KEY_PODCAST_REGION_OVERRIDE -> _podcastRegionOverride.value = sp.getString(KEY_PODCAST_REGION_OVERRIDE, REGION_AUTO) ?: REGION_AUTO
        key.startsWith(KEY_QUEUE_PREFIX) -> _defaultPlayNextMap.value = loadDefaultPlayNextMap(sp)
      }
    }

  init {
    lastWrittenSyncMapJson = prefs.getString(KEY_SYNC_STATUS_MAP, null)
    prefs.registerOnSharedPreferenceChangeListener(prefsListener)
    instance = this
  }

  /** Records a playlist/show ID as podcast type metadata (does NOT follow the show). */
  fun markKnownShowType(id: String) {
    val clean = PodcastIdNormalizer.canonicalKey(id)
    if (clean.isBlank() || PodcastIdNormalizer.isSystemOrLocalPlaylistId(clean)) return
    if (clean in _knownShowTypeIds.value) return
    val updated = _knownShowTypeIds.value + clean
    _knownShowTypeIds.value = updated
    prefs.edit { putStringSet(KEY_KNOWN_SHOW_TYPE_IDS, updated) }
  }

  fun removeKnownShowType(id: String) {
    val clean = PodcastIdNormalizer.canonicalKey(id)
    if (clean !in _knownShowTypeIds.value) return
    val updated = _knownShowTypeIds.value - clean
    _knownShowTypeIds.value = updated
    prefs.edit { putStringSet(KEY_KNOWN_SHOW_TYPE_IDS, updated) }
  }

  fun isKnownShowType(id: String): Boolean {
    val clean = PodcastIdNormalizer.canonicalKey(id)
    return clean.isNotBlank() && clean in _knownShowTypeIds.value
  }

  fun setSyncUnfollowsToYouTube(enabled: Boolean) {
    _syncUnfollowsToYouTube.value = enabled
    prefs.edit { putBoolean(KEY_SYNC_UNFOLLOWS_YT, enabled) }
  }

  fun setSyncState(targetId: String, state: PodcastSyncState) {
    val clean = PodcastIdNormalizer.canonicalKey(targetId)
    if (clean.isBlank()) return
    val next = LinkedHashMap(_syncStates.value)
    next.remove(clean)
    next[clean] = state
    while (next.size > MAX_TRACKED_ITEMS) {
      val oldestKey = next.keys.firstOrNull() ?: break
      next.remove(oldestKey)
    }
    _syncStates.value = next
    val json =
      JSONObject().apply {
        next.forEach { (k, v) -> put(k, v.name) }
      }.toString()
    lastWrittenSyncMapJson = json
    prefs.edit { putString(KEY_SYNC_STATUS_MAP, json) }
  }

  fun refreshSyncObservables() {
    _syncStates.value = loadSyncStatesFromPrefs(context)
    _pendingSyncCount.value = echo.music.iad1tya.spotify.LibrarySyncQueue.countStatic(context)
    _lastYtSyncMs.value = prefs.getLong(KEY_LAST_YT_SYNC_MS, 0L)
    _syncUnfollowsToYouTube.value = prefs.getBoolean(KEY_SYNC_UNFOLLOWS_YT, true)
  }

  fun recordYtSyncTimestamp(timestampMs: Long = System.currentTimeMillis()) {
    _lastYtSyncMs.value = timestampMs
    prefs.edit { putLong(KEY_LAST_YT_SYNC_MS, timestampMs) }
  }

  fun add(id: String) {
    val clean = PodcastIdNormalizer.canonicalKey(id)
    if (clean.isBlank()) return
    val updated = _ids.value + clean
    if (updated != _ids.value) {
      _ids.value = updated
      prefs.edit { putStringSet(KEY_IDS, updated) }
    }
  }

  fun remove(id: String) {
    val raw = id.trim()
    val clean = PodcastIdNormalizer.canonicalKey(raw)
    val updated = _ids.value - raw - clean
    if (updated != _ids.value) {
      _ids.value = updated
      prefs.edit { putStringSet(KEY_IDS, updated) }
    } else {
      removeFromPrefs(context, raw)
    }
  }

  fun replaceAll(nextIds: Set<String>) {
    val normalized = nextIds.mapNotNull { PodcastIdNormalizer.canonicalKey(it).takeIf(String::isNotBlank) }.toSet()
    _ids.value = normalized
    prefs.edit { putStringSet(KEY_IDS, normalized) }
  }

  fun isFollowed(id: String): Boolean {
    val clean = PodcastIdNormalizer.canonicalKey(id)
    return clean.isNotBlank() && (clean in _ids.value || id.trim() in _ids.value)
  }

  fun isNotifyEnabled(id: String): Boolean {
    val clean = PodcastIdNormalizer.canonicalKey(id)
    return clean !in _notifyMutedIds.value && id.trim() !in _notifyMutedIds.value
  }

  fun setNotifyEnabled(id: String, enabled: Boolean) {
    val clean = PodcastIdNormalizer.canonicalKey(id)
    if (clean.isBlank()) return
    val updated =
      if (enabled) _notifyMutedIds.value - clean - id.trim()
      else _notifyMutedIds.value + clean
    _notifyMutedIds.value = updated
    prefs.edit { putStringSet(KEY_NOTIFY_MUTED_IDS, updated) }
  }

  /** Per-show default queue action: true = Play next, false = Add to queue. */
  fun isDefaultPlayNext(id: String): Boolean {
    val clean = PodcastIdNormalizer.canonicalKey(id)
    return _defaultPlayNextMap.value[clean] ?: _defaultPlayNextMap.value[id.trim()] ?: true
  }

  fun setDefaultPlayNext(id: String, playNext: Boolean) {
    val clean = PodcastIdNormalizer.canonicalKey(id)
    if (clean.isBlank()) return
    _defaultPlayNextMap.value = _defaultPlayNextMap.value + (clean to playNext)
    prefs.edit { putBoolean(KEY_QUEUE_PREFIX + clean, playNext) }
  }

  fun setPreferredLanguage(lang: String) {
    val clean = lang.lowercase().takeIf { it in setOf("both", "hindi", "english") } ?: "both"
    _preferredLanguage.value = clean
    prefs.edit { putString(KEY_PREFERRED_LANG, clean) }
  }

  fun addBlockedTopic(topic: String) {
    val clean = topic.trim().lowercase()
    if (clean.isEmpty()) return
    val next = _blockedTopics.value + clean
    _blockedTopics.value = next
    prefs.edit { putStringSet(KEY_BLOCKED_TOPICS, next) }
  }

  fun removeBlockedTopic(topic: String) {
    val clean = topic.trim().lowercase()
    val next = _blockedTopics.value - clean
    _blockedTopics.value = next
    prefs.edit { putStringSet(KEY_BLOCKED_TOPICS, next) }
  }

  fun resetBlockedTopicsToDefault() {
    _blockedTopics.value = DEFAULT_BLOCKED_TOPICS
    prefs.edit { putStringSet(KEY_BLOCKED_TOPICS, DEFAULT_BLOCKED_TOPICS) }
  }

  fun setPodcastRegionOverride(region: String) {
    val clean = region.trim().uppercase().ifBlank { REGION_AUTO }
    _podcastRegionOverride.value = clean
    prefs.edit { putString(KEY_PODCAST_REGION_OVERRIDE, clean) }
  }

  fun dismissEpisode(episodeId: String) {
    val clean = episodeId.trim()
    if (clean.isEmpty()) return
    val next = _dismissedEpisodeIds.value + clean
    _dismissedEpisodeIds.value = next
    prefs.edit { putStringSet(KEY_DISMISSED_EPISODES, next) }
  }

  fun restoreDismissedEpisode(episodeId: String) {
    val clean = episodeId.trim()
    if (clean.isEmpty()) return
    val next = _dismissedEpisodeIds.value - clean
    _dismissedEpisodeIds.value = next
    prefs.edit { putStringSet(KEY_DISMISSED_EPISODES, next) }
  }

  companion object {
    const val PREFS_NAME = "podcast_shows"
    const val KEY_IDS = "ids"
    const val KEY_KNOWN_SHOW_TYPE_IDS = "known_show_type_ids"
    const val KEY_NOTIFY_MUTED_IDS = "notify_muted_ids"
    const val KEY_PREFERRED_LANG = "preferred_language"
    const val KEY_QUEUE_PREFIX = "default_play_next_"
    const val KEY_SYNC_UNFOLLOWS_YT = "sync_unfollows_to_youtube"
    const val KEY_SYNC_STATUS_MAP = "sync_status_map"
    const val KEY_LAST_YT_SYNC_MS = "last_yt_sync_ms"
    const val KEY_LAST_YT_SYNC_ATTEMPT_MS = "last_yt_sync_attempt_ms"
    const val KEY_LAST_YT_SYNC_FAILURE_COUNT = "last_yt_sync_failure_count"
    const val KEY_UNFOLLOWED_BY_USER = "unfollowed_by_user_ids"
    const val KEY_BLOCKED_TOPICS = "blocked_topics"
    const val KEY_DISMISSED_EPISODES = "dismissed_episode_ids"
    const val KEY_PODCAST_REGION_OVERRIDE = "podcast_region_override"
    const val KEY_LAST_FEED_SYNC_MS = "last_feed_sync_ms"
    const val KEY_CACHED_CHIP_BROWSE_ID = "cached_podcast_chip_browse_id"
    const val KEY_CACHED_CHIP_PARAMS = "cached_podcast_chip_params"
    const val REGION_AUTO = "AUTO"
    private const val MAX_TRACKED_ITEMS = 300
    @Volatile private var lastWrittenSyncMapJson: String? = null
    val DEFAULT_BLOCKED_TOPICS: Set<String> =
      setOf("politics", "us news", "breaking news", "ukraine war", "war news")

    private fun loadBlockedTopics(prefs: SharedPreferences): Set<String> =
      if (!prefs.contains(KEY_BLOCKED_TOPICS)) DEFAULT_BLOCKED_TOPICS
      else prefs.getStringSet(KEY_BLOCKED_TOPICS, null).orEmpty().map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()

    fun getBlockedTopicsFromPrefs(context: Context): Set<String> =
      loadBlockedTopics(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    fun getLastYtSyncAttemptMsFromPrefs(context: Context): Long =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getLong(KEY_LAST_YT_SYNC_ATTEMPT_MS, 0L)

    fun setLastYtSyncAttemptMsInPrefs(context: Context, ts: Long) {
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putLong(KEY_LAST_YT_SYNC_ATTEMPT_MS, ts) }
    }

    fun getLastYtSyncFailureCountFromPrefs(context: Context): Int =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(KEY_LAST_YT_SYNC_FAILURE_COUNT, 0)

    fun setLastYtSyncFailureCountInPrefs(context: Context, count: Int) {
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit { putInt(KEY_LAST_YT_SYNC_FAILURE_COUNT, count.coerceAtLeast(0)) }
    }

    fun getUserUnfollowedIds(context: Context): Set<String> =
      loadNormalizedSet(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), KEY_UNFOLLOWED_BY_USER)

    fun markUserUnfollowed(context: Context, id: String, unfollowed: Boolean) {
      val clean = PodcastIdNormalizer.canonicalKey(id)
      if (clean.isBlank()) return
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val next = loadNormalizedSet(prefs, KEY_UNFOLLOWED_BY_USER).toMutableSet()
      if (unfollowed) next.add(clean) else next.remove(clean)
      prefs.edit { putStringSet(KEY_UNFOLLOWED_BY_USER, next) }
    }

    fun getPodcastRegionOverrideFromPrefs(context: Context): String =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_PODCAST_REGION_OVERRIDE, REGION_AUTO) ?: REGION_AUTO

    @Volatile private var instance: PodcastShowStore? = null

    fun currentInstance(): PodcastShowStore? = instance

    private fun loadNormalizedSet(prefs: SharedPreferences, key: String): Set<String> =
      prefs.getStringSet(key, null)
        .orEmpty()
        .mapNotNull { PodcastIdNormalizer.canonicalKey(it).takeIf(String::isNotBlank) }
        .toSet()

    /**
     * Migrates legacy `ids` into `known_show_type_ids` (union) on first read so existing podcast
     * playlists keep their show classification even when separated from follow state.
     */
    private fun loadKnownShowTypeSet(prefs: SharedPreferences): Set<String> {
      val types = loadNormalizedSet(prefs, KEY_KNOWN_SHOW_TYPE_IDS)
      val legacyIds = loadNormalizedSet(prefs, KEY_IDS)
      val merged = types + legacyIds
      if (merged.size > types.size) {
        prefs.edit { putStringSet(KEY_KNOWN_SHOW_TYPE_IDS, merged) }
      }
      return merged
    }

    private fun loadDefaultPlayNextMap(prefs: SharedPreferences): Map<String, Boolean> =
      buildMap {
        prefs.all.forEach { (k, v) ->
          if (k.startsWith(KEY_QUEUE_PREFIX) && v is Boolean) {
            val id = PodcastIdNormalizer.canonicalKey(k.removePrefix(KEY_QUEUE_PREFIX))
            if (id.isNotBlank()) put(id, v)
          }
        }
      }

    fun isSyncUnfollowsEnabledInPrefs(context: Context): Boolean =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_SYNC_UNFOLLOWS_YT, true)

    fun setSyncUnfollowsEnabledInPrefs(context: Context, enabled: Boolean) {
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit { putBoolean(KEY_SYNC_UNFOLLOWS_YT, enabled) }
    }

    fun getLastYtSyncMsFromPrefs(context: Context): Long =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getLong(KEY_LAST_YT_SYNC_MS, 0L)

    fun setLastYtSyncMsInPrefs(context: Context, ts: Long) {
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit { putLong(KEY_LAST_YT_SYNC_MS, ts) }
    }

    fun getLastFeedSyncMsFromPrefs(context: Context): Long =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getLong(KEY_LAST_FEED_SYNC_MS, 0L)

    fun setLastFeedSyncMsInPrefs(context: Context, ts: Long) {
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit { putLong(KEY_LAST_FEED_SYNC_MS, ts) }
    }

    fun getCachedPodcastChipEndpoint(context: Context): Pair<String, String?>? {
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val browseId = prefs.getString(KEY_CACHED_CHIP_BROWSE_ID, null)?.takeIf { it.isNotBlank() } ?: return null
      val params = prefs.getString(KEY_CACHED_CHIP_PARAMS, null)?.takeIf { it.isNotBlank() }
      return browseId to params
    }

    fun saveCachedPodcastChipEndpoint(context: Context, browseId: String, params: String?) {
      if (browseId.isBlank()) return
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
        putString(KEY_CACHED_CHIP_BROWSE_ID, browseId)
        if (params.isNullOrBlank()) remove(KEY_CACHED_CHIP_PARAMS)
        else putString(KEY_CACHED_CHIP_PARAMS, params)
      }
    }

    fun loadSyncStatesFromPrefs(context: Context): Map<String, PodcastSyncState> {
      val raw =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          .getString(KEY_SYNC_STATUS_MAP, null) ?: return emptyMap()
      return runCatching {
        val obj = JSONObject(raw)
        buildMap {
          obj.keys().forEach { key ->
            val value = obj.optString(key)
            val state = PodcastSyncState.fromPersisted(value)
            val clean = PodcastIdNormalizer.canonicalKey(key)
            if (clean.isNotBlank()) put(clean, state)
          }
        }
      }.getOrDefault(emptyMap())
    }

    fun setSyncStateInPrefs(context: Context, targetId: String, state: PodcastSyncState) {
      val clean = PodcastIdNormalizer.canonicalKey(targetId)
      if (clean.isBlank()) return
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val obj =
        runCatching { JSONObject(prefs.getString(KEY_SYNC_STATUS_MAP, "{}").orEmpty()) }
          .getOrDefault(JSONObject())
      obj.remove(clean)
      obj.put(clean, state.name)
      if (obj.length() > MAX_TRACKED_ITEMS) {
        val excess = obj.length() - MAX_TRACKED_ITEMS
        val toDrop = obj.keys().asSequence().filter { it != clean }.take(excess).toList()
        toDrop.forEach { obj.remove(it) }
      }
      prefs.edit { putString(KEY_SYNC_STATUS_MAP, obj.toString()) }
    }

    fun isNotifyEnabledInPrefs(context: Context, id: String): Boolean {
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val muted = loadNormalizedSet(prefs, KEY_NOTIFY_MUTED_IDS)
      val clean = PodcastIdNormalizer.canonicalKey(id)
      return clean !in muted && id.trim() !in muted
    }

    fun setNotifyEnabledInPrefs(context: Context, id: String, enabled: Boolean) {
      val clean = PodcastIdNormalizer.canonicalKey(id)
      if (clean.isBlank()) return
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val current = loadNormalizedSet(prefs, KEY_NOTIFY_MUTED_IDS).toMutableSet()
      if (enabled) {
        current.remove(clean)
        current.remove(id.trim())
      } else {
        current.add(clean)
      }
      prefs.edit { putStringSet(KEY_NOTIFY_MUTED_IDS, current) }
    }

    fun isDefaultPlayNextInPrefs(context: Context, id: String): Boolean {
      val clean = PodcastIdNormalizer.canonicalKey(id)
      return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_QUEUE_PREFIX + clean, true)
    }

    fun setDefaultPlayNextInPrefs(context: Context, id: String, playNext: Boolean) {
      val clean = PodcastIdNormalizer.canonicalKey(id)
      if (clean.isBlank()) return
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit { putBoolean(KEY_QUEUE_PREFIX + clean, playNext) }
    }

    fun getPreferredLanguageFromPrefs(context: Context): String =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_PREFERRED_LANG, "both") ?: "both"

    fun setPreferredLanguageInPrefs(context: Context, lang: String) {
      val clean = lang.lowercase().takeIf { it in setOf("both", "hindi", "english") } ?: "both"
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit { putString(KEY_PREFERRED_LANG, clean) }
    }

    fun markKnownShowTypeInPrefs(context: Context, id: String) {
      val clean = PodcastIdNormalizer.canonicalKey(id)
      if (clean.isBlank() || PodcastIdNormalizer.isSystemOrLocalPlaylistId(clean)) return
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val current = loadKnownShowTypeSet(prefs).toMutableSet()
      if (current.add(clean)) {
        prefs.edit { putStringSet(KEY_KNOWN_SHOW_TYPE_IDS, current) }
      }
    }

    /** Static helper for screens without injected PodcastShowStore (listener keeps _ids synced!). */
    fun removeFromPrefs(context: Context, id: String) {
      val raw = id.trim()
      val clean = PodcastIdNormalizer.canonicalKey(raw)
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val current = prefs.getStringSet(KEY_IDS, null).orEmpty().toMutableSet()
      val changed = current.remove(raw) || (clean.isNotBlank() && current.remove(clean))
      if (changed) {
        prefs.edit { putStringSet(KEY_IDS, current) }
      }
    }

    fun addToPrefs(context: Context, id: String) {
      val clean = PodcastIdNormalizer.canonicalKey(id)
      if (clean.isBlank()) return
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val current = prefs.getStringSet(KEY_IDS, null).orEmpty().toMutableSet()
      if (current.add(clean)) {
        prefs.edit { putStringSet(KEY_IDS, current) }
      }
    }
  }
}
