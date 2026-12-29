package echo.music.iad1tya.utils

import android.content.Context
import androidx.core.content.edit
import com.music.innertube.YouTube
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.db.MusicDatabase
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class SavedEpisodeRecord(
  val id: String,
  val savedAtMs: Long,
  val title: String? = null,
  val showTitle: String? = null,
  val showBrowseId: String? = null,
  val thumbnailUrl: String? = null,
  val durationMs: Long = 0L,
  val source: String = "local",
  val setVideoId: String? = null,
) {
  val needsMetadata: Boolean
    get() =
      title.isNullOrBlank() ||
        title == id ||
        title.equals("Saved episode", ignoreCase = true) ||
        thumbnailUrl.isNullOrBlank()
}

/**
 * Shared reactive store for saved podcast episodes ("Save for later" / "Your Episodes").
 * Backed by SharedPreferences with timestamps & cached episode metadata so Recents can show
 * Spotify-style "Your Episodes • ✓ N episodes added" rows under the exact day saved.
 */
@Singleton
class SavedEpisodesStore @Inject constructor(@ApplicationContext private val appContext: Context) {
  private var activePrefsName: String = prefsNameForAccount(currentAccountHash())
  private var prefs = appContext.getSharedPreferences(activePrefsName, Context.MODE_PRIVATE)
  private val _records = MutableStateFlow(loadRecords())
  val records: StateFlow<Map<String, SavedEpisodeRecord>> = _records.asStateFlow()

  private val _ids = MutableStateFlow(_records.value.keys.toSet())
  val ids: StateFlow<Set<String>> = _ids.asStateFlow()

  @Volatile private var lastWrittenRecordsJson: String? = null
  @Volatile private var lastWrittenIds: Set<String>? = null

  private val prefsListener =
    android.content.SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
      when (key) {
        KEY_RECORDS_JSON -> {
          val raw = sp.getString(KEY_RECORDS_JSON, null)
          if (raw == lastWrittenRecordsJson) return@OnSharedPreferenceChangeListener
          lastWrittenRecordsJson = raw
          val fresh = loadRecords()
          lastWrittenIds = fresh.keys.toSet()
          _records.value = fresh
          _ids.value = lastWrittenIds!!
        }
        KEY_IDS -> {
          val rawIds = sp.getStringSet(KEY_IDS, null)
          val rawJson = sp.getString(KEY_RECORDS_JSON, null)
          if (rawIds == lastWrittenIds || rawJson == lastWrittenRecordsJson) {
            return@OnSharedPreferenceChangeListener
          }
          lastWrittenRecordsJson = rawJson
          val fresh = loadRecords()
          lastWrittenIds = fresh.keys.toSet()
          _records.value = fresh
          _ids.value = lastWrittenIds!!
        }
      }
    }

  init {
    migrateLegacyPrefsIfNeeded(appContext, activePrefsName)
    lastWrittenRecordsJson = prefs.getString(KEY_RECORDS_JSON, null)
    lastWrittenIds = _records.value.keys.toSet()
    prefs.registerOnSharedPreferenceChangeListener(prefsListener)
    activeInstance = this
  }

  /** Rebinds this singleton store when the signed-in Google/YouTube account changes (`A -> B` or logout). */
  @Synchronized
  fun switchAccount(accountHash: String) {
    val nextName = prefsNameForAccount(accountHash)
    if (nextName == activePrefsName) return
    runCatching { prefs.unregisterOnSharedPreferenceChangeListener(prefsListener) }
    activePrefsName = nextName
    migrateLegacyPrefsIfNeeded(appContext, nextName)
    prefs = appContext.getSharedPreferences(activePrefsName, Context.MODE_PRIVATE)
    val fresh = loadRecords()
    lastWrittenRecordsJson = prefs.getString(KEY_RECORDS_JSON, null)
    lastWrittenIds = fresh.keys.toSet()
    _records.value = fresh
    _ids.value = lastWrittenIds!!
    prefs.registerOnSharedPreferenceChangeListener(prefsListener)
  }

  @Synchronized
  fun toggle(
    episodeId: String,
    title: String? = null,
    showTitle: String? = null,
    showBrowseId: String? = null,
    thumbnailUrl: String? = null,
    durationMs: Long = 0L,
  ) {
    if (episodeId.isBlank()) return
    val updated = _records.value.toMutableMap()
    if (episodeId in updated) {
      updated.remove(episodeId)
    } else {
      val cleanTitle =
        title?.takeIf { it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true) }
      updated[episodeId] =
        SavedEpisodeRecord(
          id = episodeId,
          savedAtMs = System.currentTimeMillis(),
          title = cleanTitle,
          showTitle = showTitle?.takeIf { it.isNotBlank() },
          showBrowseId = showBrowseId?.takeIf { it.isNotBlank() },
          thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
          durationMs = durationMs.coerceAtLeast(0L),
        )
    }
    val capped = capRecords(updated)
    _records.value = capped
    _ids.value = capped.keys.toSet()
    persist(capped)
    if (episodeId in capped) {
      maybeAutoDownloadSavedEpisode(appContext, capped[episodeId]!!)
    }
  }

  /** Hydrates missing or placeholder title/show/thumbnail metadata from Room DB or YouTube. */
  suspend fun hydrateMissingMetadata(database: MusicDatabase) =
    withContext(Dispatchers.IO) {
      val current = _records.value
      val missing = current.values.filter { it.needsMetadata }
      if (missing.isEmpty()) return@withContext

      val updates = mutableMapOf<String, SavedEpisodeRecord>()
      val remainingIds = mutableListOf<String>()

      for (rec in missing) {
        val dbSong = database.song(rec.id).firstOrNull()
        val dbTitle =
          dbSong?.song?.title?.takeIf {
            it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true)
          }
        if (dbSong != null && dbTitle != null) {
          val resolved =
            rec.copy(
              title = dbTitle,
              showTitle =
                dbSong.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: rec.showTitle,
              showBrowseId =
                dbSong.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() } ?: rec.showBrowseId,
              thumbnailUrl =
                dbSong.song.thumbnailUrl?.takeIf { it.isNotBlank() } ?: rec.thumbnailUrl,
              durationMs =
                rec.durationMs.takeIf { it > 0L }
                  ?: dbSong.song.duration.takeIf { it > 0 }?.times(1000L)
                  ?: 0L,
            )
          updates[rec.id] = resolved
          if (resolved.needsMetadata) remainingIds += rec.id
        } else {
          remainingIds += rec.id
        }
      }

      if (remainingIds.isNotEmpty()) {
        remainingIds.distinct().chunked(25).forEach { chunk ->
          val fetched = YouTube.queue(videoIds = chunk).getOrNull().orEmpty()
          fetched.forEach { song ->
            val base = updates[song.id] ?: current[song.id] ?: return@forEach
            val cleanTitle =
              song.title.takeIf {
                it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true)
              }
            updates[song.id] =
              base.copy(
                title = cleanTitle ?: base.title,
                showTitle = song.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() } ?: base.showTitle,
                showBrowseId = song.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() } ?: base.showBrowseId,
                thumbnailUrl = song.thumbnail.takeIf { it.isNotBlank() } ?: base.thumbnailUrl,
                durationMs =
                  base.durationMs.takeIf { it > 0L }
                    ?: song.duration?.takeIf { it > 0 }?.times(1000L)
                    ?: 0L,
              )
          }
        }
      }

      if (updates.isNotEmpty()) {
        synchronized(this@SavedEpisodesStore) {
          val merged = _records.value.toMutableMap()
          updates.forEach { (id, rec) ->
            if (id in merged) merged[id] = rec
          }
          _records.value = merged
          _ids.value = merged.keys.toSet()
          persist(merged)
        }
      }
    }

  /**
   * Non-destructively merges YouTube Watch Later (`VLWL`) long-form items into [records].
   * Local-only saves and locally unsaved tombstones are never overwritten or resurrected.
   * Returns the number of newly added remote items.
   */
  @Synchronized
  fun mergeRemoteWatchLater(items: List<com.music.innertube.models.SongItem>): Int {
    if (items.isEmpty()) return 0
    val tombstones = loadTombstones(prefs)
    val updated = _records.value.toMutableMap()
    val now = System.currentTimeMillis()
    var added = 0
    var changed = false
    items.forEachIndexed { idx, item ->
      if (item.id.isBlank() || item.id in tombstones) return@forEachIndexed
      val existing = updated[item.id]
      val cleanTitle =
        item.title.takeIf { it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true) }
      val durMs = item.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L
      val incomingSetVid = item.setVideoId?.takeIf { it.isNotBlank() }
      if (existing == null) {
        updated[item.id] =
          SavedEpisodeRecord(
            id = item.id,
            savedAtMs = now - idx * 1_000L,
            title = cleanTitle,
            showTitle = item.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() },
            showBrowseId = item.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() },
            thumbnailUrl = item.thumbnail.takeIf { it.isNotBlank() },
            durationMs = durMs,
            source = "wl",
            setVideoId = incomingSetVid,
          )
        added++
        changed = true
      } else {
        val next =
          existing.copy(
            title = existing.title?.takeIf { it.isNotBlank() } ?: cleanTitle,
            showTitle = existing.showTitle?.takeIf { it.isNotBlank() }
              ?: item.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() },
            showBrowseId = existing.showBrowseId?.takeIf { it.isNotBlank() }
              ?: item.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() },
            thumbnailUrl = existing.thumbnailUrl?.takeIf { it.isNotBlank() }
              ?: item.thumbnail.takeIf { it.isNotBlank() },
            durationMs = if (existing.durationMs > 0L) existing.durationMs else durMs,
            source = if (existing.source == "wl") "wl" else existing.source,
            setVideoId = incomingSetVid ?: existing.setVideoId,
          )
        if (next != existing) {
          updated[item.id] = next
          changed = true
        }
      }
    }
    if (changed) {
      val capped = capRecords(updated)
      _records.value = capped
      _ids.value = capped.keys.toSet()
      persist(capped)
    }
    return added
  }

  private fun loadRecords(): Map<String, SavedEpisodeRecord> {
    val result = linkedMapOf<String, SavedEpisodeRecord>()
    val rawRecords = prefs.getString(KEY_RECORDS_JSON, null)
    if (!rawRecords.isNullOrBlank()) {
      runCatching {
        val obj = JSONObject(rawRecords)
        val keys = obj.keys()
        while (keys.hasNext()) {
          val id = keys.next()
          val entry = obj.optJSONObject(id) ?: continue
          val rawTitle = entry.optString("title")
          result[id] =
            SavedEpisodeRecord(
              id = id,
              savedAtMs = entry.optLong("savedAtMs", System.currentTimeMillis()),
              title =
                rawTitle.takeIf {
                  it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true)
                },
              showTitle = entry.optString("showTitle").takeIf { it.isNotBlank() },
              showBrowseId = entry.optString("showBrowseId").takeIf { it.isNotBlank() },
              thumbnailUrl = entry.optString("thumbnailUrl").takeIf { it.isNotBlank() },
              durationMs = entry.optLong("durationMs", 0L),
              source = entry.optString("source", "local").ifBlank { "local" },
              setVideoId = entry.optString("setVideoId").takeIf { it.isNotBlank() },
            )
        }
      }
    }
    // Migrate legacy string-set IDs cleanly so existing saved episodes are never lost
    val legacyIds = prefs.getStringSet(KEY_IDS, null).orEmpty()
    val now = System.currentTimeMillis()
    var migrated = false
    for (id in legacyIds) {
      if (id.isNotBlank() && id !in result) {
        result[id] = SavedEpisodeRecord(id = id, savedAtMs = now)
        migrated = true
      }
    }
    if (migrated) persist(result)
    return result
  }

  private fun persist(records: Map<String, SavedEpisodeRecord>) {
    val capped = capRecords(records)
    val obj = JSONObject()
    capped.forEach { (id, rec) ->
      obj.put(
        id,
        JSONObject().apply {
          put("savedAtMs", rec.savedAtMs)
          rec.title?.let { put("title", it) }
          rec.showTitle?.let { put("showTitle", it) }
          rec.showBrowseId?.let { put("showBrowseId", it) }
          rec.thumbnailUrl?.let { put("thumbnailUrl", it) }
          if (rec.durationMs > 0L) put("durationMs", rec.durationMs)
          if (rec.source.isNotBlank()) put("source", rec.source)
          rec.setVideoId?.let { put("setVideoId", it) }
        },
      )
    }
    val json = obj.toString()
    val idSet = capped.keys.toSet()
    lastWrittenRecordsJson = json
    lastWrittenIds = idSet
    prefs.edit {
      putStringSet(KEY_IDS, idSet)
      putString(KEY_RECORDS_JSON, json)
    }
  }

  companion object {
    const val PREFS_NAME = "saved_podcast_episodes"
    const val KEY_IDS = "ids"
    const val KEY_RECORDS_JSON = "records_json"
    const val MAX_TRACKED_ITEMS = 300
    private const val KEY_WL_TOMBSTONES = "wl_tombstones_json"
    private const val KEY_WL_PENDING_OPS = "wl_pending_ops_json"

    private fun capRecords(
      records: Map<String, SavedEpisodeRecord>,
    ): Map<String, SavedEpisodeRecord> =
      if (records.size <= MAX_TRACKED_ITEMS) {
        records
      } else {
        records.entries
          .sortedByDescending { it.value.savedAtMs }
          .take(MAX_TRACKED_ITEMS)
          .associateTo(linkedMapOf()) { it.key to it.value }
      }

    private fun trimRecordsJsonObject(obj: JSONObject, nextIds: MutableSet<String>) {
      if (obj.length() <= MAX_TRACKED_ITEMS) return
      val ranked = buildList {
        val keys = obj.keys()
        while (keys.hasNext()) {
          val id = keys.next()
          val ts = obj.optJSONObject(id)?.optLong("savedAtMs", 0L) ?: 0L
          add(id to ts)
        }
      }.sortedByDescending { it.second }
      ranked.drop(MAX_TRACKED_ITEMS).forEach { (id, _) ->
        obj.remove(id)
        nextIds.remove(id)
      }
    }

    @Volatile private var activeInstance: SavedEpisodesStore? = null
    @Volatile private var accountHashOverride: String? = null

    private fun currentAccountHash(): String =
      accountHashOverride ?: echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.currentAccountHash()

    internal fun prefsNameForAccount(accountHash: String): String {
      val clean = accountHash.trim().ifBlank { "signed_out" }
      return "${PREFS_NAME}_$clean"
    }

    internal fun activePrefs(context: Context): android.content.SharedPreferences {
      val name = prefsNameForAccount(currentAccountHash())
      migrateLegacyPrefsIfNeeded(context, name)
      return context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
    }

    /** Switches the active account hash partition without deleting other accounts' local saves. */
    fun setActiveAccountHash(context: Context, accountHash: String) {
      val clean = accountHash.trim().ifBlank { "signed_out" }
      accountHashOverride = clean
      val name = prefsNameForAccount(clean)
      migrateLegacyPrefsIfNeeded(context, name)
      activeInstance?.switchAccount(clean)
      activeAccountHashFlow.value = clean
    }

    private val activeAccountHashFlow =
      MutableStateFlow(
        runCatching { echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.currentAccountHash() }
          .getOrDefault("signed_out"),
      )

    private fun migrateLegacyPrefsIfNeeded(context: Context, targetPrefsName: String) {
      val appCtx = context.applicationContext
      val legacy = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      if (!legacy.contains(KEY_RECORDS_JSON) && !legacy.contains(KEY_IDS)) return
      val target = appCtx.getSharedPreferences(targetPrefsName, Context.MODE_PRIVATE)
      if (!target.contains(KEY_RECORDS_JSON) && !target.contains(KEY_IDS)) {
        target.edit {
          legacy.getString(KEY_RECORDS_JSON, null)?.let { putString(KEY_RECORDS_JSON, it) }
          legacy.getStringSet(KEY_IDS, null)?.let { putStringSet(KEY_IDS, it) }
        }
      }
      legacy.edit { clear() }
    }

    private fun loadTombstoneMap(prefs: android.content.SharedPreferences): MutableMap<String, Long> {
      val raw = prefs.getString(KEY_WL_TOMBSTONES, null) ?: return mutableMapOf()
      return runCatching {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) {
          val obj = JSONObject(trimmed)
          val out = mutableMapOf<String, Long>()
          val keys = obj.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            if (k.isNotBlank()) out[k] = obj.optLong(k, 0L)
          }
          out
        } else {
          // Backwards-compatible migration from legacy JSONArray format.
          val arr = org.json.JSONArray(trimmed)
          val out = mutableMapOf<String, Long>()
          for (i in 0 until arr.length()) {
            val id = arr.optString(i)
            if (id.isNotBlank()) out[id] = i.toLong()
          }
          out
        }
      }.getOrDefault(mutableMapOf())
    }

    private fun loadTombstones(prefs: android.content.SharedPreferences): MutableSet<String> =
      loadTombstoneMap(prefs).keys.toMutableSet()

    private fun saveTombstones(prefs: android.content.SharedPreferences, tombstones: Set<String>) {
      val existing = loadTombstoneMap(prefs)
      val now = System.currentTimeMillis()
      val merged = mutableMapOf<String, Long>()
      tombstones.forEach { id -> merged[id] = existing[id] ?: now }
      saveTombstoneMap(prefs, merged)
    }

    private fun saveTombstoneMap(prefs: android.content.SharedPreferences, tombstones: Map<String, Long>) {
      val obj = JSONObject()
      tombstones.entries
        .sortedByDescending { it.value }
        .take(500)
        .forEach { (id, ts) -> obj.put(id, ts) }
      prefs.edit { putString(KEY_WL_TOMBSTONES, obj.toString()) }
    }

    /** Enqueues a pending Watch Later add/remove mutation so offline changes survive reconnect. */
    fun enqueuePendingWatchLaterOp(
      context: Context,
      videoId: String,
      add: Boolean,
      setVideoId: String? = null,
    ) {
      if (videoId.isBlank()) return
      val prefs = activePrefs(context)
      val obj =
        runCatching { JSONObject(prefs.getString(KEY_WL_PENDING_OPS, null) ?: "{}") }
          .getOrDefault(JSONObject())
      obj.put(
        videoId,
        JSONObject()
          .put("op", if (add) "add" else "remove")
          .put("setVideoId", setVideoId.orEmpty())
          .put("ts", System.currentTimeMillis()),
      )
      prefs.edit { putString(KEY_WL_PENDING_OPS, obj.toString()) }
    }

    /** Flushes pending offline Watch Later add/remove mutations. Returns count of failed ops. */
    suspend fun flushPendingWatchLaterOps(context: Context): Int =
      withContext(Dispatchers.IO) {
        if (YouTube.cookie.isNullOrBlank()) return@withContext 0
        val prefs = activePrefs(context)
        val obj =
          runCatching { JSONObject(prefs.getString(KEY_WL_PENDING_OPS, null) ?: "{}") }
            .getOrDefault(JSONObject())
        if (obj.length() == 0) return@withContext 0
        val remaining = JSONObject()
        val keys = obj.keys().asSequence().toList()
        var failed = 0
        for (vid in keys) {
          val entry = obj.optJSONObject(vid) ?: continue
          val op = entry.optString("op")
          val setVid = entry.optString("setVideoId").takeIf { it.isNotBlank() }
          val res =
            if (op == "add") {
              YouTube.addToWatchLater(vid)
            } else {
              if (setVid.isNullOrBlank()) {
                // Keep tombstone so WL pull never resurrects it, even if old entry lacked setVideoId.
                Result.success(Unit)
              } else {
                YouTube.removeFromWatchLater(vid, setVid)
              }
            }
          if (res.isFailure) {
            remaining.put(vid, entry)
            failed++
          } else if (op == "remove") {
            val tombstones = loadTombstones(prefs)
            if (tombstones.remove(vid)) saveTombstones(prefs, tombstones)
          }
        }
        prefs.edit { putString(KEY_WL_PENDING_OPS, remaining.toString()) }
        failed
      }

    /** Removes a saved episode record without requiring an injected SavedEpisodesStore. */
    fun removeRecordStatic(context: Context, episodeId: String) {
      if (episodeId.isBlank()) return
      val prefs = activePrefs(context)
      val nextIds = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().toMutableSet().apply {
        remove(episodeId)
      }
      val obj =
        runCatching { JSONObject(prefs.getString(KEY_RECORDS_JSON, null) ?: "{}") }
          .getOrDefault(JSONObject())
      obj.remove(episodeId)
      val tombstones = loadTombstoneMap(prefs)
      tombstones[episodeId] = System.currentTimeMillis()
      prefs.edit {
        putStringSet(KEY_IDS, nextIds)
        putString(KEY_RECORDS_JSON, obj.toString())
      }
      saveTombstoneMap(prefs, tombstones)
    }

    /** Non-destructive static Watch Later merge honoring tombstones and persisting `setVideoId`. */
    fun mergeRemoteWatchLaterStatic(
      context: Context,
      items: List<com.music.innertube.models.SongItem>,
    ): Int {
      if (items.isEmpty()) return 0
      val prefs = activePrefs(context)
      val tombstones = loadTombstones(prefs)
      val nextIds = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().toMutableSet()
      val obj =
        runCatching { JSONObject(prefs.getString(KEY_RECORDS_JSON, null) ?: "{}") }
          .getOrDefault(JSONObject())
      val now = System.currentTimeMillis()
      var added = 0
      var mutated = false
      items.forEachIndexed { idx, item ->
        if (item.id.isBlank() || item.id in tombstones) return@forEachIndexed
        val cleanTitle =
          item.title.takeIf { it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true) }
        val durMs = item.duration?.takeIf { it > 0 }?.times(1000L) ?: 0L
        val incomingSetVid = item.setVideoId?.takeIf { it.isNotBlank() }
        if (!obj.has(item.id)) {
          obj.put(
            item.id,
            JSONObject().apply {
              put("savedAtMs", now - idx * 1_000L)
              cleanTitle?.let { put("title", it) }
              item.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let { put("showTitle", it) }
              item.artists.firstOrNull()?.id?.takeIf { it.isNotBlank() }?.let { put("showBrowseId", it) }
              item.thumbnail.takeIf { it.isNotBlank() }?.let { put("thumbnailUrl", it) }
              if (durMs > 0L) put("durationMs", durMs)
              put("source", "wl")
              incomingSetVid?.let { put("setVideoId", it) }
            },
          )
          nextIds.add(item.id)
          added++
          mutated = true
        } else {
          val entry = obj.optJSONObject(item.id) ?: JSONObject()
          var filled = false
          if (entry.optString("title").isBlank() && cleanTitle != null) {
            entry.put("title", cleanTitle)
            filled = true
          }
          if (entry.optString("showTitle").isBlank()) {
            item.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let {
              entry.put("showTitle", it)
              filled = true
            }
          }
          if (entry.optString("thumbnailUrl").isBlank()) {
            item.thumbnail.takeIf { it.isNotBlank() }?.let {
              entry.put("thumbnailUrl", it)
              filled = true
            }
          }
          if (entry.optLong("durationMs", 0L) <= 0L && durMs > 0L) {
            entry.put("durationMs", durMs)
            filled = true
          }
          if (entry.optString("setVideoId").isBlank() && incomingSetVid != null) {
            entry.put("setVideoId", incomingSetVid)
            filled = true
          }
          if (filled) {
            obj.put(item.id, entry)
            mutated = true
          }
        }
      }
      if (mutated) {
        trimRecordsJsonObject(obj, nextIds)
        prefs.edit {
          putStringSet(KEY_IDS, nextIds)
          putString(KEY_RECORDS_JSON, obj.toString())
        }
      }
      return added
    }

    /** Returns all saved records directly from the active account prefs (newest-saved first). */
    fun loadRecordsStatic(context: Context): List<SavedEpisodeRecord> {
      val prefs = activePrefs(context)
      val raw = prefs.getString(KEY_RECORDS_JSON, null) ?: return emptyList()
      return runCatching {
        val obj = JSONObject(raw)
        buildList {
          val keys = obj.keys()
          while (keys.hasNext()) {
            val id = keys.next()
            val entry = obj.optJSONObject(id) ?: continue
            val rawTitle = entry.optString("title")
            add(
              SavedEpisodeRecord(
                id = id,
                savedAtMs = entry.optLong("savedAtMs", 0L),
                title = rawTitle.takeIf {
                  it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true)
                },
                showTitle = entry.optString("showTitle").takeIf { it.isNotBlank() },
                showBrowseId = entry.optString("showBrowseId").takeIf { it.isNotBlank() },
                thumbnailUrl = entry.optString("thumbnailUrl").takeIf { it.isNotBlank() },
                durationMs = entry.optLong("durationMs", 0L),
                source = entry.optString("source", "local").ifBlank { "local" },
                setVideoId = entry.optString("setVideoId").takeIf { it.isNotBlank() },
              ),
            )
          }
        }.sortedByDescending { it.savedAtMs }
      }.getOrDefault(emptyList())
    }
    fun isSavedStatic(context: Context, episodeId: String): Boolean {
      if (episodeId.isBlank()) return false
      val prefs = activePrefs(context)
      return episodeId in prefs.getStringSet(KEY_IDS, emptySet()).orEmpty()
    }

    /**
     * Reactive Flow of saved episode IDs across any screen without injecting SavedEpisodesStore.
     * Automatically rebinds when the active Google/YouTube account switches!
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeIdsStatic(context: Context): Flow<Set<String>> =
      activeAccountHashFlow
        .flatMapLatest { hash ->
          callbackFlow {
            val prefsName = prefsNameForAccount(hash)
            migrateLegacyPrefsIfNeeded(context, prefsName)
            val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            val emitCurrent = {
              trySend(prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().toSet())
              Unit
            }
            val listener =
              android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == KEY_IDS || key == null) emitCurrent()
              }
            emitCurrent()
            prefs.registerOnSharedPreferenceChangeListener(listener)
            awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
          }
        }
        .distinctUntilChanged()

    /** Reloads records from SharedPreferences into the reactive Flow after static writes. */
    fun saveRecordStatic(
      context: Context,
      episodeId: String,
      title: String?,
      showTitle: String?,
      showBrowseId: String?,
      thumbnailUrl: String?,
      durationMs: Long = 0L,
      autoDownload: Boolean = true,
      source: String = "local",
      setVideoId: String? = null,
    ) {
      if (episodeId.isBlank()) return
      val prefs = activePrefs(context)
      val nextIds = prefs.getStringSet(KEY_IDS, emptySet()).orEmpty().toMutableSet().apply {
        add(episodeId)
      }
      val obj =
        runCatching { JSONObject(prefs.getString(KEY_RECORDS_JSON, null) ?: "{}") }
          .getOrDefault(JSONObject())
      val cleanTitle =
        title?.takeIf { it.isNotBlank() && !it.equals("Saved episode", ignoreCase = true) }
      val prevEntry = obj.optJSONObject(episodeId)
      obj.put(
        episodeId,
        JSONObject().apply {
          put("savedAtMs", System.currentTimeMillis())
          cleanTitle?.let { put("title", it) }
          showTitle?.takeIf { it.isNotBlank() }?.let { put("showTitle", it) }
          showBrowseId?.takeIf { it.isNotBlank() }?.let { put("showBrowseId", it) }
          thumbnailUrl?.takeIf { it.isNotBlank() }?.let { put("thumbnailUrl", it) }
          if (durationMs > 0L) put("durationMs", durationMs)
          val prevSource = prevEntry?.optString("source")?.takeIf { it.isNotBlank() }
          put("source", if (source == "wl") "wl" else (prevSource ?: source))
          (setVideoId ?: prevEntry?.optString("setVideoId"))?.takeIf { it.isNotBlank() }?.let {
            put("setVideoId", it)
          }
        },
      )
      trimRecordsJsonObject(obj, nextIds)
      val tombstones = loadTombstoneMap(prefs)
      tombstones.remove(episodeId)
      prefs.edit {
        putStringSet(KEY_IDS, nextIds)
        putString(KEY_RECORDS_JSON, obj.toString())
      }
      saveTombstoneMap(prefs, tombstones)
      if (autoDownload) {
        maybeAutoDownloadSavedEpisode(
          context = context,
          record =
            SavedEpisodeRecord(
              id = episodeId,
              savedAtMs = System.currentTimeMillis(),
              title = cleanTitle,
              showTitle = showTitle?.takeIf { it.isNotBlank() },
              showBrowseId = showBrowseId?.takeIf { it.isNotBlank() },
              thumbnailUrl = thumbnailUrl?.takeIf { it.isNotBlank() },
              durationMs = durationMs.coerceAtLeast(0L),
            ),
        )
      }
    }

    /**
     * Single source of truth for saving/unsaving a podcast episode across:
     * 1. Account-scoped `saved_podcast_episodes_<hash>` SharedPreferences
     * 2. Room `LP_YOUR_EPISODES` `PlaylistSongMap`
     * 3. Optional YouTube Watch Later (`WL`) mutation queue with offline tombstones.
     *
     * Returns `true` if remote Watch Later sync succeeded (or was skipped while signed out),
     * `false` if remote sync failed and was queued for retry.
     */
    suspend fun setSavedInRoomAndPrefs(
      context: Context,
      database: MusicDatabase,
      metadata: echo.music.iad1tya.models.MediaMetadata,
      saved: Boolean,
      showTitle: String? = null,
      showBrowseId: String? = null,
      autoDownload: Boolean = true,
      syncWatchLater: Boolean = true,
    ): Boolean = withContext(Dispatchers.IO) {
      if (metadata.id.isBlank()) return@withContext false
      val durationMs = metadata.duration.takeIf { it > 0 }?.times(1000L) ?: 0L
      val prevSetVid =
        loadRecordsStatic(context).firstOrNull { it.id == metadata.id }?.setVideoId
      if (saved) {
        saveRecordStatic(
          context = context,
          episodeId = metadata.id,
          title = metadata.title,
          showTitle = showTitle ?: metadata.artists.firstOrNull()?.name,
          showBrowseId = showBrowseId ?: metadata.artists.firstOrNull()?.id,
          thumbnailUrl = metadata.thumbnailUrl,
          durationMs = durationMs,
          autoDownload = autoDownload,
        )
      } else {
        removeRecordStatic(context, metadata.id)
      }
      runCatching {
        database.withTransaction {
          if (saved) {
            insert(metadata)
            val existing =
              getPlaylistByIdBlocking(
                echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID,
              )?.playlist
            val now = java.time.LocalDateTime.now()
            if (existing == null) {
              insert(
                echo.music.iad1tya.db.entities.PlaylistEntity(
                  id = echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID,
                  name = "Your Episodes",
                  isEditable = false,
                  isLocal = true,
                  bookmarkedAt = now,
                  lastUpdateTime = now,
                ),
              )
            } else if (existing.bookmarkedAt == null) {
              update(existing.copy(bookmarkedAt = now, lastUpdateTime = now))
            }
            val alreadyIn =
              playlistSongMaps(metadata.id).any {
                it.playlistId == echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID
              }
            if (!alreadyIn) {
              insert(
                echo.music.iad1tya.db.entities.PlaylistSongMap(
                  songId = metadata.id,
                  playlistId = echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID,
                  position = nextPlaylistPosition(
                    echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID,
                  ),
                ),
              )
            }
          } else {
            playlistSongMaps(metadata.id)
              .filter {
                it.playlistId == echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID
              }
              .forEach { delete(it) }
          }
        }
      }
      var remoteOk = true
      if (syncWatchLater && !YouTube.cookie.isNullOrBlank()) {
        if (saved) {
          val res = YouTube.addToWatchLater(metadata.id)
          if (res.isSuccess) {
            val capturedSetVideoId = res.getOrNull()
            if (!capturedSetVideoId.isNullOrBlank()) {
              updateSetVideoIdStatic(context, metadata.id, capturedSetVideoId)
            }
          } else {
            remoteOk = false
            enqueuePendingWatchLaterOp(context, metadata.id, add = true, setVideoId = prevSetVid)
          }
        } else {
          if (!prevSetVid.isNullOrBlank()) {
            val res = YouTube.removeFromWatchLater(metadata.id, prevSetVid)
            if (res.isFailure) {
              remoteOk = false
              enqueuePendingWatchLaterOp(context, metadata.id, add = false, setVideoId = prevSetVid)
            }
          } else {
            // Queue removal so if a future WL sync discovers setVideoId it can remove remotely.
            enqueuePendingWatchLaterOp(context, metadata.id, add = false, setVideoId = null)
          }
        }
      } else if (syncWatchLater && !saved) {
        enqueuePendingWatchLaterOp(context, metadata.id, add = false, setVideoId = prevSetVid)
      }
      remoteOk
    }

    private fun updateSetVideoIdStatic(context: Context, episodeId: String, setVideoId: String) {
      if (episodeId.isBlank() || setVideoId.isBlank()) return
      val prefs = activePrefs(context)
      val obj =
        runCatching { JSONObject(prefs.getString(KEY_RECORDS_JSON, null) ?: "{}") }
          .getOrDefault(JSONObject())
      val existing = obj.optJSONObject(episodeId) ?: return
      existing.put("setVideoId", setVideoId)
      obj.put(episodeId, existing)
      prefs.edit { putString(KEY_RECORDS_JSON, obj.toString()) }
    }

    /**
     * Rebuilds Room's derived `LP_YOUR_EPISODES` projection strictly from the active account's
     * `SavedEpisodesStore` partition (prevents Account A -> B leakage across switches!).
     */
    suspend fun rebuildRoomProjection(context: Context, database: MusicDatabase) =
      withContext(Dispatchers.IO) {
        val records = loadRecordsStatic(context).sortedBy { it.savedAtMs }
        runCatching {
          database.withTransaction {
            val plId = echo.music.iad1tya.db.entities.PlaylistEntity.YOUR_EPISODES_PLAYLIST_ID
            clearPlaylist(plId)
            val now = java.time.LocalDateTime.now()
            val existing = getPlaylistByIdBlocking(plId)?.playlist
            if (existing == null && records.isNotEmpty()) {
              insert(
                echo.music.iad1tya.db.entities.PlaylistEntity(
                  id = plId,
                  name = "Your Episodes",
                  isEditable = false,
                  isLocal = true,
                  bookmarkedAt = now,
                  lastUpdateTime = now,
                ),
              )
            }
            var pos = 0
            records.forEach { rec ->
              val songExists = song(rec.id).firstOrNull() != null
              if (!songExists) {
                insert(
                  echo.music.iad1tya.models.MediaMetadata(
                    id = rec.id,
                    title = rec.title ?: "Saved episode",
                    duration = (rec.durationMs / 1000L).toInt(),
                    thumbnailUrl = rec.thumbnailUrl,
                    artists =
                      if (!rec.showTitle.isNullOrBlank() || !rec.showBrowseId.isNullOrBlank()) {
                        listOf(
                          echo.music.iad1tya.models.MediaMetadata.Artist(
                            id = rec.showBrowseId,
                            name = rec.showTitle.orEmpty(),
                          ),
                        )
                      } else {
                        emptyList()
                      },
                  ),
                )
              }
              insert(
                echo.music.iad1tya.db.entities.PlaylistSongMap(
                  songId = rec.id,
                  playlistId = plId,
                  position = pos++,
                  setVideoId = rec.setVideoId,
                ),
              )
            }
          }
        }
      }

    /**
     * Auto-downloads newly saved episodes when `AutoDownloadSavedEpisodesKey` is enabled,
     * honoring `DownloadOnWifiOnlyKey` and checking available disk space (> 500 MB).
     */
    fun maybeAutoDownloadSavedEpisode(context: Context, record: SavedEpisodeRecord) {
      runCatching {
        val appCtx = context.applicationContext
        val enabled =
          appCtx.dataStore.get(
            echo.music.iad1tya.constants.AutoDownloadSavedEpisodesKey,
            false,
          )
        if (!enabled) return
        val wifiOnly =
          appCtx.dataStore.get(
            echo.music.iad1tya.constants.DownloadOnWifiOnlyKey,
            false,
          )
        if (wifiOnly && !echo.music.iad1tya.podcast.AdaptiveAbrPolicy.isOnWifiOrUnmetered(appCtx)) {
          return
        }
        val freeBytes =
          runCatching { android.os.StatFs(appCtx.filesDir.absolutePath).availableBytes }
            .getOrDefault(0L)
        if (freeBytes < 500L * 1024L * 1024L) return
        val title = record.title?.takeIf { it.isNotBlank() } ?: "Podcast episode"
        val req =
          androidx.media3.exoplayer.offline.DownloadRequest.Builder(
              record.id,
              android.net.Uri.parse(record.id),
            )
            .setCustomCacheKey(record.id)
            .setData(echo.music.iad1tya.playback.DownloadUtil.autoDownloadData(title))
            .build()
        androidx.media3.exoplayer.offline.DownloadService.sendAddDownload(
          appCtx,
          echo.music.iad1tya.playback.ExoDownloadService::class.java,
          req,
          false,
        )
      }
    }
  }
}
