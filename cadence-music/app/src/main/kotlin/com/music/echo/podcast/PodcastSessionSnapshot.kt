package echo.music.iad1tya.podcast

import android.content.Context
import echo.music.iad1tya.ui.player.podcast.PodcastMediaMode
import echo.music.iad1tya.utils.AtomicFileWriter
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber

/**
 * Crash-safe persistent resume snapshot for the active podcast/video player session
 * (`filesDir/podcast_session_snapshot.json`), complementing `MusicService`'s `PersistQueue`.
 *
 * Preserves exact `AUDIO`/`VIDEO` mode, playback position, speed, active chapter index,
 * transcript cache availability, and live Up-Next related episode IDs across process kills.
 */
@Serializable
data class PodcastSessionSnapshotData(
  val videoId: String,
  val title: String = "",
  val showTitle: String = "",
  val showBrowseId: String = "",
  val thumbnailUrl: String = "",
  val mediaMode: String = "AUDIO",
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val activeChapterIndex: Int = -1,
  val transcriptCached: Boolean = false,
  val upNextRelatedIds: List<String> = emptyList(),
  val savedAtMs: Long = 0L,
  val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
) {
  val modeEnum: PodcastMediaMode
    get() =
      if (mediaMode.equals("VIDEO", ignoreCase = true)) PodcastMediaMode.VIDEO
      else PodcastMediaMode.AUDIO

  companion object {
    const val CURRENT_SCHEMA_VERSION = 1
    const val MAX_UP_NEXT_IDS = 30
  }
}

object PodcastSessionSnapshot {
  private const val TAG = "PodcastSessionSnap"
  private const val FILE_NAME = "podcast_session_snapshot.json"
  private const val MIN_WRITE_INTERVAL_MS = 5_000L

  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
  private val lock = Any()
  private val writeExecutor =
    java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
      Thread(runnable, "PodcastSessionSnapWriter").apply { isDaemon = true }
    }

  @Volatile private var cached: PodcastSessionSnapshotData? = null
  @Volatile private var lastWriteAtMs: Long = 0L
  private var overrideFileForTest: File? = null

  internal fun setFileForTest(file: File?) {
    synchronized(lock) {
      overrideFileForTest = file
      cached = null
      lastWriteAtMs = 0L
    }
  }

  private fun targetFile(context: Context?): File? {
    overrideFileForTest?.let { return it }
    val ctx = context?.applicationContext ?: return null
    return File(ctx.filesDir, FILE_NAME)
  }

  /** Non-blocking memory-only snapshot lookup safe to call directly on the Main thread. */
  fun readCached(): PodcastSessionSnapshotData? = cached

  fun read(context: Context?): PodcastSessionSnapshotData? {
    cached?.let { return it }
    val file = targetFile(context) ?: return null
    return synchronized(lock) {
      cached?.let { return@synchronized it }
      if (!file.isFile || file.length() == 0L || file.length() > 128_000L) return@synchronized null
      try {
        val parsed =
          json.decodeFromString(
            PodcastSessionSnapshotData.serializer(),
            file.readText(Charsets.UTF_8),
          )
        if (parsed.schemaVersion != PodcastSessionSnapshotData.CURRENT_SCHEMA_VERSION || parsed.videoId.isBlank()) {
          return@synchronized null
        }
        cached = parsed
        parsed
      } catch (e: Exception) {
        Timber.tag(TAG).w(e, "Corrupt podcast session snapshot; quarantining")
        AtomicFileWriter.quarantineCorrupt(file)
        null
      }
    }
  }

  /**
   * Persists the active podcast session snapshot atomically.
   * When [async] is true (default), disk IO runs off the calling thread on a single-thread
   * serializer so Main-thread transitions never stall on `fsync`.
   */
  fun write(
    context: Context?,
    data: PodcastSessionSnapshotData,
    force: Boolean = false,
    async: Boolean = false,
  ) {
    if (data.videoId.isBlank()) return
    val now = System.currentTimeMillis()
    val sanitized =
      data.copy(
        positionMs = data.positionMs.coerceAtLeast(0L),
        durationMs = data.durationMs.coerceAtLeast(0L),
        playbackSpeed = data.playbackSpeed.coerceIn(0.5f, 3.0f),
        upNextRelatedIds =
          data.upNextRelatedIds
            .filter { it.isNotBlank() }
            .distinct()
            .take(PodcastSessionSnapshotData.MAX_UP_NEXT_IDS),
        savedAtMs = if (data.savedAtMs > 0L) data.savedAtMs else now,
        schemaVersion = PodcastSessionSnapshotData.CURRENT_SCHEMA_VERSION,
      )
    val shouldSkip =
      synchronized(lock) {
        val prev = cached
        !force &&
          prev?.videoId == sanitized.videoId &&
          prev.mediaMode == sanitized.mediaMode &&
          prev.playbackSpeed == sanitized.playbackSpeed &&
          prev.activeChapterIndex == sanitized.activeChapterIndex &&
          now >= lastWriteAtMs &&
          (now - lastWriteAtMs) < MIN_WRITE_INTERVAL_MS
      }
    if (shouldSkip) return
    val file = targetFile(context) ?: return
    val writeTask = Runnable {
      synchronized(lock) {
        val encoded = json.encodeToString(PodcastSessionSnapshotData.serializer(), sanitized)
        if (AtomicFileWriter.writeText(file, encoded)) {
          cached = sanitized
          lastWriteAtMs = now
        }
      }
    }
    if (async) {
      runCatching { writeExecutor.execute(writeTask) }
    } else {
      writeTask.run()
    }
  }

  fun totalBytes(context: Context?): Long =
    targetFile(context)?.takeIf { it.isFile }?.length() ?: 0L

  fun clear(context: Context?) {
    synchronized(lock) {
      cached = null
      lastWriteAtMs = 0L
      targetFile(context)?.let { runCatching { it.delete() } }
    }
  }
}
