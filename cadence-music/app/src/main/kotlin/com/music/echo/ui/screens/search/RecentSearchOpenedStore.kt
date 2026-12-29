package echo.music.iad1tya.ui.screens.search

import android.content.Context
import com.music.innertube.models.Album
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight persisted store of ACTUAL Songs, Artists, Albums & Playlists the user
 * opened/played from Search (Spotify-style "Recents"), plus dismissed item IDs so
 * tapping "×" cleanly hides items even if they also exist in Room playback events.
 */
object RecentSearchOpenedStore {
  private const val PREFS_NAME = "recent_search_opened_prefs"
  private const val KEY_ENTRIES = "entries_json"
  private const val KEY_DISMISSED = "dismissed_ids"
  private const val KEY_MIGRATED_MANUAL_ONLY = "migrated_manual_only_v1"
  private const val MAX_ENTRIES = 40
  private const val MAX_DISMISSED = 200

  @Volatile private var loaded = false

  private val _entries = MutableStateFlow<List<YTItem>>(emptyList())
  val entriesFlow: StateFlow<List<YTItem>> = _entries.asStateFlow()

  private val _dismissedIds = MutableStateFlow<Set<String>>(emptySet())
  val dismissedIdsFlow: StateFlow<Set<String>> = _dismissedIds.asStateFlow()

  fun ensureLoaded(context: Context) {
    if (loaded) return
    synchronized(this) {
      if (loaded) return
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      if (!prefs.getBoolean(KEY_MIGRATED_MANUAL_ONLY, false)) {
        // One-time reset so users start fresh with strictly manual search-opened items only.
        _entries.value = emptyList()
        _dismissedIds.value = emptySet()
        prefs.edit()
          .remove(KEY_ENTRIES)
          .remove(KEY_DISMISSED)
          .putBoolean(KEY_MIGRATED_MANUAL_ONLY, true)
          .apply()
        loaded = true
        return
      }
      val rawEntries = prefs.getString(KEY_ENTRIES, null)
      val parsed = ArrayList<YTItem>()
      if (!rawEntries.isNullOrBlank()) {
        runCatching {
          val arr = JSONArray(rawEntries)
          for (i in 0 until arr.length()) {
            deserializeItem(arr.optJSONObject(i))?.let { parsed.add(it) }
          }
        }
      }
      _entries.value = parsed
      _dismissedIds.value = prefs.getStringSet(KEY_DISMISSED, emptySet()).orEmpty().toSet()
      loaded = true
    }
  }

  fun record(context: Context, item: YTItem) {
    ensureLoaded(context)
    val appCtx = context.applicationContext
    synchronized(this) {
      val updated = ArrayList<YTItem>(MAX_ENTRIES)
      updated.add(item)
      for (existing in _entries.value) {
        if (existing.id != item.id && updated.size < MAX_ENTRIES) {
          updated.add(existing)
        }
      }
      _entries.value = updated

      if (item.id in _dismissedIds.value) {
        val nextDismissed = _dismissedIds.value - item.id
        _dismissedIds.value = nextDismissed
        save(appCtx, updated, nextDismissed)
      } else {
        save(appCtx, updated, null)
      }
    }
  }

  fun dismiss(context: Context, itemId: String) {
    ensureLoaded(context)
    val appCtx = context.applicationContext
    synchronized(this) {
      val nextEntries = _entries.value.filterNot { it.id == itemId }
      val nextDismissed = LinkedHashSet<String>(_dismissedIds.value)
      nextDismissed.remove(itemId)
      nextDismissed.add(itemId)
      while (nextDismissed.size > MAX_DISMISSED) {
        val first = nextDismissed.firstOrNull() ?: break
        nextDismissed.remove(first)
      }
      _entries.value = nextEntries
      _dismissedIds.value = nextDismissed
      save(appCtx, nextEntries, nextDismissed)
    }
  }

  fun clearAll(context: Context) {
    ensureLoaded(context)
    val appCtx = context.applicationContext
    synchronized(this) {
      _entries.value = emptyList()
      _dismissedIds.value = emptySet()
      appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .remove(KEY_ENTRIES)
        .remove(KEY_DISMISSED)
        .putBoolean(KEY_MIGRATED_MANUAL_ONLY, true)
        .apply()
    }
  }

  private fun save(context: Context, entries: List<YTItem>, dismissed: Set<String>?) {
    val arr = JSONArray()
    entries.forEach { serializeItem(it)?.let(arr::put) }
    val editor =
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ENTRIES, arr.toString())
    if (dismissed != null) {
      editor.putStringSet(KEY_DISMISSED, dismissed)
    }
    editor.apply()
  }

  private fun serializeItem(item: YTItem): JSONObject? =
    when (item) {
      is SongItem ->
        JSONObject()
          .put("type", "song")
          .put("id", item.id)
          .put("title", item.title)
          .put("thumbnail", item.thumbnail)
          .put("explicit", item.explicit)
          .put("duration", item.duration ?: -1)
          .put("musicVideoType", item.musicVideoType ?: "")
          .put("publishedText", item.publishedText ?: "")
          .put("playedPercent", item.playedPercent ?: -1)
          .put("description", item.description ?: "")
          .put(
            "artists",
            JSONArray().apply {
              item.artists.forEach { a ->
                put(JSONObject().put("name", a.name).put("id", a.id ?: ""))
              }
            },
          )
          .put(
            "album",
            item.album?.let {
              JSONObject().put("name", it.name).put("id", it.id)
            } ?: JSONObject.NULL,
          )
      is ArtistItem ->
        JSONObject()
          .put("type", "artist")
          .put("id", item.id)
          .put("title", item.title)
          .put("thumbnail", item.thumbnail ?: "")
          .put("channelId", item.channelId ?: "")
      is AlbumItem ->
        JSONObject()
          .put("type", "album")
          .put("browseId", item.browseId)
          .put("playlistId", item.playlistId)
          .put("id", item.id)
          .put("title", item.title)
          .put("thumbnail", item.thumbnail)
          .put("year", item.year ?: -1)
          .put("explicit", item.explicit)
          .put(
            "artists",
            JSONArray().apply {
              item.artists.orEmpty().forEach { a ->
                put(JSONObject().put("name", a.name).put("id", a.id ?: ""))
              }
            },
          )
      is PlaylistItem ->
        JSONObject()
          .put("type", "playlist")
          .put("id", item.id)
          .put("title", item.title)
          .put("thumbnail", item.thumbnail ?: "")
          .put("authorName", item.author?.name ?: "")
          .put("authorId", item.author?.id ?: "")
          .put("songCountText", item.songCountText ?: "")
          .put("isPodcast", item.isPodcast)
    }

  private fun deserializeItem(obj: JSONObject?): YTItem? {
    if (obj == null) return null
    val type = obj.optString("type")
    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
    val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return null
    return when (type) {
      "song" -> {
        val artistsArr = obj.optJSONArray("artists")
        val artists =
          buildList {
            if (artistsArr != null) {
              for (i in 0 until artistsArr.length()) {
                val a = artistsArr.optJSONObject(i) ?: continue
                val name = a.optString("name").takeIf { it.isNotBlank() } ?: continue
                add(Artist(name = name, id = a.optString("id").takeIf { it.isNotBlank() }))
              }
            }
          }
        val albumObj = obj.optJSONObject("album")
        val album =
          if (albumObj != null && albumObj.optString("id").isNotBlank()) {
            Album(name = albumObj.optString("name"), id = albumObj.optString("id"))
          } else null
        SongItem(
          id = id,
          title = title,
          artists = artists,
          album = album,
          duration = obj.optInt("duration", -1).takeIf { it > 0 },
          musicVideoType = obj.optString("musicVideoType").takeIf { it.isNotBlank() },
          thumbnail = obj.optString("thumbnail"),
          explicit = obj.optBoolean("explicit", false),
          publishedText = obj.optString("publishedText").takeIf { it.isNotBlank() },
          playedPercent = obj.optInt("playedPercent", -1).takeIf { it >= 0 },
          description = obj.optString("description").takeIf { it.isNotBlank() },
        )
      }
      "artist" ->
        ArtistItem(
          id = id,
          title = title,
          thumbnail = obj.optString("thumbnail").takeIf { it.isNotBlank() },
          channelId = obj.optString("channelId").takeIf { it.isNotBlank() },
          shuffleEndpoint = null,
          radioEndpoint = null,
        )
      "album" -> {
        val artistsArr = obj.optJSONArray("artists")
        val artists =
          buildList {
            if (artistsArr != null) {
              for (i in 0 until artistsArr.length()) {
                val a = artistsArr.optJSONObject(i) ?: continue
                val name = a.optString("name").takeIf { it.isNotBlank() } ?: continue
                add(Artist(name = name, id = a.optString("id").takeIf { it.isNotBlank() }))
              }
            }
          }
        AlbumItem(
          browseId = obj.optString("browseId").ifBlank { id },
          playlistId = obj.optString("playlistId"),
          id = id,
          title = title,
          artists = artists.ifEmpty { null },
          year = obj.optInt("year", -1).takeIf { it > 0 },
          thumbnail = obj.optString("thumbnail"),
          explicit = obj.optBoolean("explicit", false),
        )
      }
      "playlist" -> {
        val authorName = obj.optString("authorName").takeIf { it.isNotBlank() }
        PlaylistItem(
          id = id,
          title = title,
          author =
            authorName?.let {
              Artist(name = it, id = obj.optString("authorId").takeIf { s -> s.isNotBlank() })
            },
          songCountText = obj.optString("songCountText").takeIf { it.isNotBlank() },
          thumbnail = obj.optString("thumbnail").takeIf { it.isNotBlank() },
          playEndpoint = null,
          shuffleEndpoint = null,
          radioEndpoint = null,
          isPodcast = obj.optBoolean("isPodcast", false),
        )
      }
      else -> null
    }
  }
}
