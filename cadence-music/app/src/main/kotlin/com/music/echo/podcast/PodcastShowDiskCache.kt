package echo.music.iad1tya.podcast

import android.content.Context
import com.music.innertube.models.Artist
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import echo.music.iad1tya.utils.AppContextHolder
import echo.music.iad1tya.utils.AtomicFileWriter
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber

@Serializable
data class CachedShowEpisode(
  val id: String,
  val title: String,
  val thumbnail: String = "",
  val durationSec: Int? = null,
  val publishedText: String? = null,
  val description: String? = null,
  val artistName: String? = null,
  val artistId: String? = null,
)

@Serializable
data class CachedPodcastShowSnapshot(
  val showKey: String,
  val rawId: String,
  val title: String,
  val authorName: String? = null,
  val authorId: String? = null,
  val thumbnail: String? = null,
  val songCountText: String? = null,
  val isPodcast: Boolean = true,
  val syncedAtMs: Long = 0L,
  val lastOpenedAtMs: Long = 0L,
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
  val episodes: List<CachedShowEpisode> = emptyList(),
) {
  fun toPlaylistItem(): PlaylistItem =
    PlaylistItem(
      id = rawId.ifBlank { showKey },
      title = title,
      author =
        authorName?.takeIf(String::isNotBlank)?.let {
          Artist(name = it, id = authorId?.takeIf(String::isNotBlank))
        },
      songCountText = songCountText,
      thumbnail = thumbnail,
      playEndpoint = null,
      shuffleEndpoint = null,
      radioEndpoint = null,
      isPodcast = isPodcast,
    )

  fun toSongItems(): List<SongItem> =
    episodes.map { ep ->
      SongItem(
        id = ep.id,
        title = ep.title,
        artists =
          listOfNotNull(
            ep.artistName?.takeIf(String::isNotBlank)?.let {
              Artist(name = it, id = ep.artistId?.takeIf(String::isNotBlank))
            } ?: authorName?.takeIf(String::isNotBlank)?.let {
              Artist(name = it, id = authorId?.takeIf(String::isNotBlank))
            },
          ),
        duration = ep.durationSec,
        thumbnail = ep.thumbnail,
        publishedText = ep.publishedText,
        description = ep.description,
        musicVideoType = if (isPodcast) MUSIC_VIDEO_TYPE_PODCAST_EPISODE else null,
      )
    }

  companion object {
    const val CURRENT_SCHEMA_VERSION = 1
    const val MAX_CACHED_EPISODES = 80

    fun fromShow(
      rawId: String,
      playlist: PlaylistItem,
      songs: List<SongItem>,
      syncedAtMs: Long = System.currentTimeMillis(),
    ): CachedPodcastShowSnapshot {
      val key = PodcastIdNormalizer.canonicalKey(rawId.ifBlank { playlist.id })
      return CachedPodcastShowSnapshot(
        showKey = key,
        rawId = rawId.ifBlank { playlist.id },
        title = playlist.title,
        authorName = playlist.author?.name,
        authorId = playlist.author?.id,
        thumbnail = playlist.thumbnail,
        songCountText = playlist.songCountText,
        isPodcast = playlist.isPodcast,
        syncedAtMs = syncedAtMs,
        lastOpenedAtMs = syncedAtMs,
        schemaVersion = CURRENT_SCHEMA_VERSION,
        episodes =
          songs.take(MAX_CACHED_EPISODES).map { ep ->
            CachedShowEpisode(
              id = ep.id,
              title = ep.title,
              thumbnail = ep.thumbnail,
              durationSec = ep.duration,
              publishedText = ep.publishedText,
              description = ep.description,
              artistName = ep.artists.firstOrNull()?.name,
              artistId = ep.artists.firstOrNull()?.id,
            )
          },
      )
    }
  }
}

/**
 * Crash-safe 0 ms memory + atomic JSON disk cache for podcast show playlists (`PL...` / `MPSP...`),
 * mirroring [PodcastChannelDiskCache] so opening any podcast show renders instantaneously with
 * zero blank skeleton shimmer on repeat opens or header-seeded navigations.
 */
object PodcastShowDiskCache {
  private const val TAG = "ShowDiskCache"
  private const val DIR_NAME = "podcast_show_cache"
  private const val INDEX_FILE = "index.json"
  const val MAX_SHOWS = 40

  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val lock = Any()
  private val memoryCache = ConcurrentHashMap<String, CachedPodcastShowSnapshot>()
  private val headerSeeds = ConcurrentHashMap<String, PlaylistItem>()
  private val HEX_LUT = "0123456789abcdef".toCharArray()

  private var overrideRootDir: File? = null
  private var indexCache: MutableMap<String, Long>? = null

  internal fun setRootDirForTest(dir: File?) {
    synchronized(lock) {
      overrideRootDir = dir
      memoryCache.clear()
      headerSeeds.clear()
      indexCache = null
    }
  }

  private fun rootDir(context: Context? = null): File? {
    overrideRootDir?.let { return it }
    val ctx = context?.applicationContext ?: runCatching { AppContextHolder.appContext }.getOrNull()
    return ctx?.let { File(it.filesDir, DIR_NAME) }
  }

  /** Lightweight in-memory header seed passed before navigation so even first open skips blank shimmer. */
  fun seedHeaderInMemory(item: PlaylistItem) {
    val key = PodcastIdNormalizer.canonicalKey(item.id)
    if (key.isBlank()) return
    headerSeeds[key] = item
  }

  fun consumeHeaderSeed(rawId: String): PlaylistItem? {
    val key = PodcastIdNormalizer.canonicalKey(rawId)
    return if (key.isBlank()) null else headerSeeds.remove(key)
  }

  fun read(rawId: String, context: Context? = null): CachedPodcastShowSnapshot? {
    val key = PodcastIdNormalizer.canonicalKey(rawId)
    if (key.isBlank()) return null
    memoryCache[key]?.let { return it }
    val dir = rootDir(context) ?: return null
    return synchronized(lock) {
      val file = fileFor(dir, key)
      if (!file.exists()) return@synchronized null
      try {
        val snap = json.decodeFromString(CachedPodcastShowSnapshot.serializer(), file.readText(Charsets.UTF_8))
        if (snap.schemaVersion != CachedPodcastShowSnapshot.CURRENT_SCHEMA_VERSION) {
          runCatching { file.delete() }
          removeFromIndexLocked(dir, key)
          return@synchronized null
        }
        memoryCache[key] = snap
        snap
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Corrupted show cache for $key; quarantining")
        AtomicFileWriter.quarantineCorrupt(file)
        removeFromIndexLocked(dir, key)
        null
      }
    }
  }

  fun write(snapshot: CachedPodcastShowSnapshot, context: Context? = null) {
    val key = PodcastIdNormalizer.canonicalKey(snapshot.showKey.ifBlank { snapshot.rawId })
    if (key.isBlank()) return
    val normalized =
      snapshot.copy(
        showKey = key,
        schemaVersion = CachedPodcastShowSnapshot.CURRENT_SCHEMA_VERSION,
      )
    memoryCache[key] = normalized
    val dir = rootDir(context) ?: return
    synchronized(lock) {
      try {
        if (!dir.exists() && !dir.mkdirs()) return@synchronized
        val file = fileFor(dir, key)
        val encoded = json.encodeToString(CachedPodcastShowSnapshot.serializer(), normalized)
        if (!AtomicFileWriter.writeText(file, encoded)) return@synchronized
        val index = loadIndexLocked(dir)
        index[key] = normalized.lastOpenedAtMs.coerceAtLeast(normalized.syncedAtMs)
        saveIndexLocked(dir, index)
        pruneIfNeededLocked(dir, index)
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Failed writing show cache for $key")
      }
    }
  }

  private fun pruneIfNeededLocked(dir: File, index: MutableMap<String, Long>) {
    if (index.size <= MAX_SHOWS) return
    val removeCount = index.size - MAX_SHOWS
    val followed = PodcastFollowRepository.followedKeys.value
    val links = ShowChannelLinkStore.showToChannel.value
    val ranked =
      index.entries.sortedWith(
        compareBy<Map.Entry<String, Long>> { (k, _) ->
          PodcastFollowRepository.isFollowedIn(followed, links, k)
        }.thenBy { it.value },
      )
    var dirty = false
    for ((k, _) in ranked.take(removeCount)) {
      runCatching { fileFor(dir, k).delete() }
      memoryCache.remove(k)
      index.remove(k)
      dirty = true
    }
    if (dirty) saveIndexLocked(dir, index)
  }

  private fun loadIndexLocked(dir: File): MutableMap<String, Long> {
    indexCache?.let { return it }
    val idxFile = File(dir, INDEX_FILE)
    val loaded =
      runCatching {
        if (!idxFile.exists()) mutableMapOf()
        else json.decodeFromString<Map<String, Long>>(idxFile.readText(Charsets.UTF_8)).toMutableMap()
      }.getOrElse {
        runCatching { idxFile.delete() }
        mutableMapOf()
      }
    indexCache = loaded
    return loaded
  }

  private fun saveIndexLocked(dir: File, index: Map<String, Long>) {
    runCatching { AtomicFileWriter.writeText(File(dir, INDEX_FILE), json.encodeToString(index)) }
  }

  private fun removeFromIndexLocked(dir: File, key: String) {
    val index = loadIndexLocked(dir)
    if (index.remove(key) != null) saveIndexLocked(dir, index)
  }

  private fun fileFor(dir: File, canonicalKey: String): File {
    val digest = MessageDigest.getInstance("SHA-256").digest(canonicalKey.toByteArray(Charsets.UTF_8))
    val chars = CharArray(40)
    for (i in 0 until 20) {
      val b = digest[i].toInt() and 0xFF
      chars[i * 2] = HEX_LUT[b ushr 4]
      chars[i * 2 + 1] = HEX_LUT[b and 0x0F]
    }
    return File(dir, "${String(chars)}.json")
  }

  /** Safely clears disk files AND in-memory caches under lock (no StorageSettings race). */
  fun clear(context: Context? = null) {
    synchronized(lock) {
      memoryCache.clear()
      headerSeeds.clear()
      indexCache = mutableMapOf()
      rootDir(context)?.let { runCatching { it.deleteRecursively() } }
    }
  }
}
