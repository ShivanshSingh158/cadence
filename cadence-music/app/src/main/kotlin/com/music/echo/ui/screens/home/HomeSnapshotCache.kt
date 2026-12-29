package echo.music.iad1tya.ui.screens.home

import android.content.Context
import com.music.innertube.models.Album
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.pages.HomePage
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lightweight cold-start snapshot cache (`filesDir/home_snapshot.json`) so reopening
 * Cadence Music after long hours renders real Home shelves in < 30 ms instead of
 * waiting seconds on a skeleton / network fan-out storm.
 */
object HomeSnapshotCache {
  private const val FILE_NAME = "home_snapshot.json"
  private const val PREFS_NAME = "home_snapshot_meta"
  private const val KEY_ACCOUNT = "account_key"
  private const val MAX_SECTIONS = 8
  private const val MAX_ITEMS_PER_SECTION = 12
  private const val MAX_CHIPS = 14

  data class Snapshot(
    val homePage: HomePage,
    val savedAtMs: Long,
  )

  fun setAccountKey(context: Context, cookie: String?, dataSyncId: String?) {
    val key =
      when {
        !dataSyncId.isNullOrBlank() -> dataSyncId.hashCode().toString()
        !cookie.isNullOrBlank() -> cookie.hashCode().toString()
        else -> "guest"
      }
    runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ACCOUNT, key)
        .apply()
    }
  }

  fun clearAccountKey(context: Context) {
    runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .remove(KEY_ACCOUNT)
        .apply()
      File(context.applicationContext.filesDir, FILE_NAME).delete()
    }
  }

  private fun currentAccountKey(context: Context): String {
    val syncId = com.music.innertube.YouTube.dataSyncId.orEmpty()
    val cookie = com.music.innertube.YouTube.cookie.orEmpty()
    if (syncId.isNotBlank()) return syncId.hashCode().toString()
    if (cookie.isNotBlank()) return cookie.hashCode().toString()
    return runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_ACCOUNT, null)
    }.getOrNull() ?: "guest"
  }

  fun read(context: Context): Snapshot? =
    runCatching {
      val file = File(context.applicationContext.filesDir, FILE_NAME)
      if (!file.isFile || file.length() == 0L || file.length() > 512_000L) return null
      val root = JSONObject(file.readText())
      val savedAccountKey = root.optString("accountKey", "")
      val liveKey = currentAccountKey(context)
      if (savedAccountKey.isNotBlank() && savedAccountKey != liveKey) return null
      val savedAtMs = root.optLong("savedAtMs", 0L)
      val chipsArr = root.optJSONArray("chips")
      val chips =
        buildList {
          if (chipsArr != null) {
            for (i in 0 until chipsArr.length()) {
              val c = chipsArr.optJSONObject(i) ?: continue
              val title = c.optString("title").takeIf { it.isNotBlank() } ?: continue
              val browseId = c.optString("browseId").takeIf { it.isNotBlank() }
              val params = c.optString("params").takeIf { it.isNotBlank() }
              add(
                HomePage.Chip(
                  title = title,
                  endpoint = browseId?.let { BrowseEndpoint(browseId = it, params = params) },
                  deselectEndPoint = null,
                ),
              )
            }
          }
        }
      val secArr = root.optJSONArray("sections") ?: return null
      val sections =
        buildList {
          for (i in 0 until secArr.length()) {
            val s = secArr.optJSONObject(i) ?: continue
            val title = s.optString("title").takeIf { it.isNotBlank() } ?: continue
            val label = s.optString("label").takeIf { it.isNotBlank() }
            val itemsArr = s.optJSONArray("items") ?: continue
            val items =
              buildList {
                for (j in 0 until itemsArr.length()) {
                  decodeItem(itemsArr.optJSONObject(j))?.let(::add)
                }
              }
            if (items.isNotEmpty()) {
              add(
                HomePage.Section(
                  title = title,
                  label = label,
                  thumbnail = s.optString("thumbnail").takeIf { it.isNotBlank() },
                  endpoint = null,
                  items = items,
                ),
              )
            }
          }
        }
      if (sections.isEmpty()) return null
      Snapshot(
        homePage = HomePage(chips = chips.ifEmpty { null }, sections = sections, continuation = null),
        savedAtMs = savedAtMs,
      )
    }.getOrNull()

  fun write(context: Context, page: HomePage) {
    runCatching {
      val root =
        JSONObject()
          .put("savedAtMs", System.currentTimeMillis())
          .put("accountKey", currentAccountKey(context))
      val chipsArr = JSONArray()
      page.chips.orEmpty().take(MAX_CHIPS).forEach { chip ->
        chipsArr.put(
          JSONObject()
            .put("title", chip.title)
            .put("browseId", chip.endpoint?.browseId ?: "")
            .put("params", chip.endpoint?.params ?: ""),
        )
      }
      root.put("chips", chipsArr)

      val secArr = JSONArray()
      page.sections.take(MAX_SECTIONS).forEach { section ->
        val itemsArr = JSONArray()
        section.items.take(MAX_ITEMS_PER_SECTION).forEach { item ->
          encodeItem(item)?.let(itemsArr::put)
        }
        if (itemsArr.length() > 0) {
          secArr.put(
            JSONObject()
              .put("title", section.title)
              .put("label", section.label ?: "")
              .put("thumbnail", section.thumbnail ?: "")
              .put("items", itemsArr),
          )
        }
      }
      root.put("sections", secArr)

      val target = File(context.applicationContext.filesDir, FILE_NAME)
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(target, root.toString())
    }
  }

  private fun encodeItem(item: YTItem): JSONObject? =
    when (item) {
      is SongItem ->
        JSONObject()
          .put("t", "s")
          .put("id", item.id)
          .put("title", item.title)
          .put("thumb", item.thumbnail)
          .put("dur", item.duration ?: -1)
          .put("exp", item.explicit)
          .put(
            "ar",
            JSONArray().apply {
              item.artists.forEach { a ->
                put(JSONObject().put("n", a.name).put("i", a.id ?: ""))
              }
            },
          )
          .put(
            "al",
            item.album?.let { JSONObject().put("n", it.name).put("i", it.id) } ?: JSONObject.NULL,
          )
      is AlbumItem ->
        JSONObject()
          .put("t", "al")
          .put("id", item.id)
          .put("bid", item.browseId)
          .put("pid", item.playlistId)
          .put("title", item.title)
          .put("thumb", item.thumbnail)
          .put("yr", item.year ?: -1)
          .put("exp", item.explicit)
          .put(
            "ar",
            JSONArray().apply {
              item.artists.orEmpty().forEach { a ->
                put(JSONObject().put("n", a.name).put("i", a.id ?: ""))
              }
            },
          )
      is ArtistItem ->
        JSONObject()
          .put("t", "ar")
          .put("id", item.id)
          .put("title", item.title)
          .put("thumb", item.thumbnail ?: "")
      is PlaylistItem ->
        JSONObject()
          .put("t", "pl")
          .put("id", item.id)
          .put("title", item.title)
          .put("thumb", item.thumbnail ?: "")
          .put("an", item.author?.name ?: "")
          .put("ai", item.author?.id ?: "")
          .put("cnt", item.songCountText ?: "")
          .put("pod", item.isPodcast)
    }

  private fun decodeItem(obj: JSONObject?): YTItem? {
    if (obj == null) return null
    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
    val title = obj.optString("title").takeIf { it.isNotBlank() } ?: return null
    return when (obj.optString("t")) {
      "s" -> {
        val ar =
          buildList {
            val arr = obj.optJSONArray("ar")
            if (arr != null) {
              for (i in 0 until arr.length()) {
                val a = arr.optJSONObject(i) ?: continue
                val n = a.optString("n").takeIf { it.isNotBlank() } ?: continue
                add(Artist(name = n, id = a.optString("i").takeIf { it.isNotBlank() }))
              }
            }
          }
        val alObj = obj.optJSONObject("al")
        val al =
          if (alObj != null && alObj.optString("i").isNotBlank()) {
            Album(name = alObj.optString("n"), id = alObj.optString("i"))
          } else null
        SongItem(
          id = id,
          title = title,
          artists = ar,
          album = al,
          duration = obj.optInt("dur", -1).takeIf { it > 0 },
          thumbnail = obj.optString("thumb"),
          explicit = obj.optBoolean("exp", false),
        )
      }
      "al" -> {
        val ar =
          buildList {
            val arr = obj.optJSONArray("ar")
            if (arr != null) {
              for (i in 0 until arr.length()) {
                val a = arr.optJSONObject(i) ?: continue
                val n = a.optString("n").takeIf { it.isNotBlank() } ?: continue
                add(Artist(name = n, id = a.optString("i").takeIf { it.isNotBlank() }))
              }
            }
          }
        AlbumItem(
          browseId = obj.optString("bid").ifBlank { id },
          playlistId = obj.optString("pid"),
          id = id,
          title = title,
          artists = ar.ifEmpty { null },
          year = obj.optInt("yr", -1).takeIf { it > 0 },
          thumbnail = obj.optString("thumb"),
          explicit = obj.optBoolean("exp", false),
        )
      }
      "ar" ->
        ArtistItem(
          id = id,
          title = title,
          thumbnail = obj.optString("thumb").takeIf { it.isNotBlank() },
          shuffleEndpoint = null,
          radioEndpoint = null,
        )
      "pl" ->
        PlaylistItem(
          id = id,
          title = title,
          author =
            obj.optString("an").takeIf { it.isNotBlank() }?.let {
              Artist(name = it, id = obj.optString("ai").takeIf { s -> s.isNotBlank() })
            },
          songCountText = obj.optString("cnt").takeIf { it.isNotBlank() },
          thumbnail = obj.optString("thumb").takeIf { it.isNotBlank() },
          playEndpoint = null,
          shuffleEndpoint = null,
          radioEndpoint = null,
          isPodcast = obj.optBoolean("pod", false),
        )
      else -> null
    }
  }
}
