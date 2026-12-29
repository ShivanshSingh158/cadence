package echo.music.iad1tya.utils

import android.content.Context
import com.music.innertube.models.Album
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.pages.ArtistPage
import com.music.innertube.pages.ArtistSection
import echo.music.iad1tya.playback.OfflineArtworkStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Capped LRU JSON cache (`filesDir/artist_cache/`, 50 MB max ≈ 200+ artist profiles) so opening
 * visited, followed, or downloaded artists (like Hamza Malik or Zain Zohaib) works 100% offline
 * with banner artwork, monthly listeners, bio, popular tracks, and releases.
 */
object ArtistProfileCache {
  private const val DIR_NAME = "artist_cache"
  private const val MAX_BYTES = 50L * 1024L * 1024L
  private const val MAX_SECTIONS = 8
  private const val MAX_ITEMS_PER_SECTION = 15

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private fun dir(context: Context): File =
    File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

  private fun fileFor(context: Context, artistId: String): File {
    val safe = artistId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    return File(dir(context), "$safe.json")
  }

  fun read(context: Context, artistId: String): ArtistPage? =
    runCatching {
      val f = fileFor(context, artistId)
      if (!f.isFile || f.length() == 0L) return null
      f.setLastModified(System.currentTimeMillis())
      val root = JSONObject(f.readText())
      val artistObj = root.optJSONObject("artist") ?: return null
      val artistItem =
        ArtistItem(
          id = artistObj.optString("id").ifBlank { artistId },
          title = artistObj.optString("title").takeIf { it.isNotBlank() } ?: return null,
          thumbnail = artistObj.optString("thumb").takeIf { it.isNotBlank() },
          channelId = artistObj.optString("channelId").takeIf { it.isNotBlank() },
          shuffleEndpoint = null,
          radioEndpoint = null,
        )
      val sectionsArr = root.optJSONArray("sections")
      val sections =
        buildList {
          if (sectionsArr != null) {
            for (i in 0 until sectionsArr.length()) {
              val s = sectionsArr.optJSONObject(i) ?: continue
              val title = s.optString("title")
              val itemsArr = s.optJSONArray("items") ?: continue
              val items =
                buildList {
                  for (j in 0 until itemsArr.length()) {
                    decodeItem(itemsArr.optJSONObject(j))?.let(::add)
                  }
                }
              if (items.isNotEmpty()) {
                val bid = s.optString("moreBid").takeIf { it.isNotBlank() }
                val params = s.optString("moreParams").takeIf { it.isNotBlank() }
                add(
                  ArtistSection(
                    title = title,
                    items = items,
                    moreEndpoint = bid?.let { BrowseEndpoint(browseId = it, params = params) },
                  ),
                )
              }
            }
          }
        }
      ArtistPage(
        artist = artistItem,
        sections = sections,
        description = root.optString("desc").takeIf { it.isNotBlank() },
        subscriberCountText = root.optString("subs").takeIf { it.isNotBlank() },
        monthlyListenerCount = root.optString("monthly").takeIf { it.isNotBlank() },
        descriptionRuns = null,
      )
    }.getOrNull()

  fun write(context: Context, page: ArtistPage) {
    scope.launch {
      runCatching {
        val root =
          JSONObject()
            .put("savedAtMs", System.currentTimeMillis())
            .put(
              "artist",
              JSONObject()
                .put("id", page.artist.id)
                .put("title", page.artist.title)
                .put("thumb", page.artist.thumbnail ?: "")
                .put("channelId", page.artist.channelId ?: "")
                .put("shareLink", page.artist.shareLink ?: ""),
            )
            .put("desc", page.description ?: "")
            .put("subs", page.subscriberCountText ?: "")
            .put("monthly", page.monthlyListenerCount ?: "")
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
                .put("moreBid", section.moreEndpoint?.browseId ?: "")
                .put("moreParams", section.moreEndpoint?.params ?: "")
                .put("items", itemsArr),
            )
          }
        }
        root.put("sections", secArr)

        val target = fileFor(context, page.artist.id)
        echo.music.iad1tya.utils.AtomicFileWriter.writeText(target, root.toString())

        // Pin artist avatar/banner so offline profile always renders crisply
        page.artist.thumbnail?.takeIf { it.isNotBlank() }?.let { thumb ->
          OfflineArtworkStore.pin(context, "artist:${page.artist.id}", thumb)
        }
        trimIfNeeded(context)
      }
    }
  }

  fun totalBytes(context: Context): Long =
    runCatching {
      dir(context).listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
    }.getOrDefault(0L)

  private fun trimIfNeeded(context: Context) {
    val files =
      dir(context)
        .listFiles()
        ?.filter { it.isFile && it.name.endsWith(".json") }
        ?.sortedBy { it.lastModified() }
        ?: return
    var total = files.sumOf { it.length() }
    for (f in files) {
      if (total <= MAX_BYTES) break
      val len = f.length()
      val artistId = f.name.removeSuffix(".json")
      if (f.delete()) {
        total -= len
        OfflineArtworkStore.unpin(context, "artist:$artistId")
      }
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
