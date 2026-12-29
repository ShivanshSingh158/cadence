package echo.music.iad1tya.utils

import android.content.Context
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import echo.music.iad1tya.playback.OfflineArtworkStore
import echo.music.iad1tya.podcast.PodcastEnrichmentBundle
import echo.music.iad1tya.ui.player.podcast.PodcastChapterItem
import echo.music.iad1tya.ui.player.podcast.PodcastTranscriptLine
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Capped LRU JSON cache (`filesDir/podcast_cache/`, 100 MB max) for podcast episode metadata,
 * descriptions, chapters, transcripts, and show artwork so loaded episodes work seamlessly offline.
 * Episode audio streams live inside the unified `media_store` cache (zero duplication).
 */
object PodcastOfflineCache {
  private const val DIR_NAME = "podcast_cache"
  private const val MAX_BYTES = 100L * 1024L * 1024L
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private fun dir(context: Context): File =
    File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

  private fun fileFor(context: Context, videoId: String): File {
    val safe = videoId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    return File(dir(context), "$safe.json")
  }

  fun read(context: Context, videoId: String): PodcastEnrichmentBundle? =
    runCatching {
      val f = fileFor(context, videoId)
      if (!f.isFile || f.length() == 0L) return null
      f.setLastModified(System.currentTimeMillis())
      val obj = JSONObject(f.readText())
      val transcript =
        buildList {
          val arr = obj.optJSONArray("transcript")
          if (arr != null) {
            for (i in 0 until arr.length()) {
              val t = arr.optJSONObject(i) ?: continue
              add(
                PodcastTranscriptLine(
                  startMs = t.optLong("s"),
                  endMs = t.optLong("e"),
                  text = t.optString("tx"),
                  speaker = t.optString("sp").takeIf { it.isNotBlank() },
                ),
              )
            }
          }
        }
      val chapters =
        buildList {
          val arr = obj.optJSONArray("chapters")
          if (arr != null) {
            for (i in 0 until arr.length()) {
              val c = arr.optJSONObject(i) ?: continue
              add(
                PodcastChapterItem(
                  title = c.optString("t"),
                  startMs = c.optLong("s"),
                  durationMs = c.optLong("d"),
                  thumbnailUrl = c.optString("th").takeIf { it.isNotBlank() },
                ),
              )
            }
          }
        }
      val related = decodeSimpleSongs(obj.optJSONArray("related"))
      PodcastEnrichmentBundle(
        videoId = obj.optString("id").ifBlank { videoId },
        description = obj.optString("desc"),
        uploadDate = obj.optString("date").takeIf { it.isNotBlank() },
        showName = obj.optString("show").takeIf { it.isNotBlank() },
        showAvatarUrl = obj.optString("avatar").takeIf { it.isNotBlank() },
        channelId = obj.optString("cid").takeIf { it.isNotBlank() },
        channelUrl = obj.optString("curl").takeIf { it.isNotBlank() },
        subtitleLanguage = obj.optString("lang").takeIf { it.isNotBlank() },
        transcriptLines = transcript,
        chapters = chapters,
        creatorEpisodes = emptyList(),
        relatedVideos = related,
      )
    }.getOrNull()

  fun write(context: Context, bundle: PodcastEnrichmentBundle) {
    scope.launch {
      runCatching {
        val obj =
          JSONObject()
            .put("id", bundle.videoId)
            .put("desc", bundle.description)
            .put("date", bundle.uploadDate ?: "")
            .put("show", bundle.showName ?: "")
            .put("avatar", bundle.showAvatarUrl ?: "")
            .put("cid", bundle.channelId ?: "")
            .put("curl", bundle.channelUrl ?: "")
            .put("lang", bundle.subtitleLanguage ?: "")
            .put(
              "transcript",
              JSONArray().apply {
                bundle.transcriptLines.forEach { t ->
                  put(
                    JSONObject()
                      .put("s", t.startMs)
                      .put("e", t.endMs)
                      .put("tx", t.text)
                      .put("sp", t.speaker ?: ""),
                  )
                }
              },
            )
            .put(
              "chapters",
              JSONArray().apply {
                bundle.chapters.forEach { c ->
                  put(
                    JSONObject()
                      .put("t", c.title)
                      .put("s", c.startMs)
                      .put("d", c.durationMs)
                      .put("th", c.thumbnailUrl ?: ""),
                  )
                }
              },
            )
            .put(
              "related",
              JSONArray().apply {
                bundle.relatedVideos.take(12).forEach { s ->
                  put(
                    JSONObject()
                      .put("id", s.id)
                      .put("t", s.title)
                      .put("th", s.thumbnail)
                      .put("d", s.duration ?: -1)
                      .put("ar", s.artists.firstOrNull()?.name ?: ""),
                  )
                }
              },
            )

        val target = fileFor(context, bundle.videoId)
        echo.music.iad1tya.utils.AtomicFileWriter.writeText(target, obj.toString())

        bundle.showAvatarUrl?.takeIf { it.isNotBlank() }?.let { url ->
          OfflineArtworkStore.pin(context, "podcast:${bundle.videoId}", url)
        }
        trimIfNeeded(context)
      }
    }
  }

  fun totalBytes(context: Context): Long =
    runCatching {
      dir(context).listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
    }.getOrDefault(0L)

  fun clear(context: Context) {
    runCatching {
      dir(context).listFiles()?.filter { it.isFile }?.forEach { f ->
        val videoId = f.name.removeSuffix(".json")
        if (f.delete()) {
          OfflineArtworkStore.unpin(context, "podcast:$videoId")
        }
      }
    }
  }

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
      val videoId = f.name.removeSuffix(".json")
      if (f.delete()) {
        total -= len
        OfflineArtworkStore.unpin(context, "podcast:$videoId")
      }
    }
  }

  private fun decodeSimpleSongs(arr: JSONArray?): List<SongItem> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
        val t = o.optString("t").takeIf { it.isNotBlank() } ?: continue
        val arName = o.optString("ar")
        add(
          SongItem(
            id = id,
            title = t,
            artists = if (arName.isNotBlank()) listOf(Artist(name = arName, id = null)) else emptyList(),
            album = null,
            duration = o.optInt("d", -1).takeIf { it > 0 },
            thumbnail = o.optString("th"),
          ),
        )
      }
    }
  }
}
