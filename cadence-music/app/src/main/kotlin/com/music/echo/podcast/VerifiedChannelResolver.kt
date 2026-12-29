package echo.music.iad1tya.podcast

import android.content.Context
import androidx.core.content.edit
import com.music.innertube.NewPipeExtractor
import echo.music.iad1tya.utils.AppContextHolder
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class VerifiedChannel(
  val videoId: String,
  val channelId: String,
  val cleanName: String,
  val avatarUrl: String?,
  val subscriberCount: Long? = null,
  val isVerified: Boolean = false,
  val resolvedAtMs: Long = System.currentTimeMillis(),
) {
  val isCanonicalChannelId: Boolean
    get() = channelId.startsWith("UC") && channelId.length >= 16
}

/**
 * Single authoritative `videoId -> VerifiedChannel (UC...)` resolver.
 *
 * Guarantees:
 * - Never guesses a channel by fuzzy-searching a playlist/series name (`"Stories"`,
 *   `"Economy & Your Finance"`, `"Indian Business Podcast"`).
 * - Deduplicates concurrent lookups (single-flight per `videoId`).
 * - Persists resolved identities on disk with a 7-day TTL (plus 10-min negative TTL so broken
 *   video IDs never stall scrolling or hit YouTube repeatedly).
 * - Sanitizes redundant `" | Podcast"` / series suffixes only when duplicated with the uploader.
 */
object VerifiedChannelResolver {
  private const val PREFS_NAME = "verified_channel_cache"
  private const val KEY_ENTRIES = "entries_json"
  private const val TTL_MS = 7L * 24L * 60L * 60L * 1000L
  private const val NEGATIVE_TTL_MS = 10L * 60L * 1000L
  private const val MAX_DISK_ENTRIES = 600

  private val memoryCache: MutableMap<String, VerifiedChannel> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, VerifiedChannel>(MAX_DISK_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, VerifiedChannel>?): Boolean =
          size > MAX_DISK_ENTRIES
      },
    )
  private val negativeCache: MutableMap<String, Long> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, Long>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
          size > 512
      },
    )
  private val inFlight = ConcurrentHashMap<String, CompletableDeferred<VerifiedChannel?>>()
  private val persistExecutor =
    java.util.concurrent.Executors.newSingleThreadExecutor { r ->
      Thread(r, "VerifiedChannelPersist").apply { isDaemon = true }
    }
  @Volatile private var diskLoaded = false

  /**
   * Strips redundant podcast/show prefixes or suffixes **only** when they duplicate/wrap a clean
   * uploader name (e.g. `"Pinch Podcast | News Pinch"` -> `"News Pinch"`).
   */
  fun sanitizeChannelName(rawName: String?, ownerChannelName: String? = null): String {
    val owner = ownerChannelName?.trim()?.takeIf { it.isNotBlank() }
    val source = owner ?: rawName?.trim().orEmpty()
    if (source.isBlank()) return ""

    // Handle "Series Name | Channel Name" cleanly when owner wasn't already isolated.
    val pipeParts = source.split("|", "—", "–").map { it.trim() }.filter { it.isNotBlank() }
    val candidate =
      if (pipeParts.size >= 2) {
        val last = pipeParts.last()
        val first = pipeParts.first()
        when {
          first.contains("podcast", ignoreCase = true) && !last.contains("podcast", ignoreCase = true) -> last
          last.contains("podcast", ignoreCase = true) && !first.contains("podcast", ignoreCase = true) -> first
          else -> source
        }
      } else {
        source
      }

    return candidate
      .replace(Regex("""\s*[|•·\-–—]\s*(official\s+)?podcast\s*$""", RegexOption.IGNORE_CASE), "")
      .replace(Regex("""^\s*podcast\s*[|•·\-–—]\s*""", RegexOption.IGNORE_CASE), "")
      .replace(Regex("""\s+"""), " ")
      .trim()
      .ifBlank { source }
  }

  /** Returns a fresh cached identity immediately (0 ms, no network). */
  fun getCached(videoId: String): VerifiedChannel? {
    if (videoId.isBlank()) return null
    ensureDiskLoaded()
    val hit = memoryCache[videoId] ?: return null
    val now = System.currentTimeMillis()
    return if (now >= hit.resolvedAtMs && now - hit.resolvedAtMs <= TTL_MS) hit else null
  }

  /**
   * Resolves a canonical `UC...` channel for [videoId].
   * Pass [knownChannelId] / [knownName] / [knownAvatar] to short-circuit when already authoritative.
   */
  suspend fun resolve(
    videoId: String,
    knownChannelId: String? = null,
    knownName: String? = null,
    knownAvatar: String? = null,
    forceRefresh: Boolean = false,
  ): VerifiedChannel? =
    withContext(Dispatchers.IO) {
      if (videoId.isBlank()) return@withContext null
      ensureDiskLoaded()

      if (!forceRefresh) {
        getCached(videoId)?.let { return@withContext it }
      }

      if (knownChannelId != null && knownChannelId.startsWith("UC") && knownChannelId.length >= 16 && !knownName.isNullOrBlank()) {
        val clean = sanitizeChannelName(knownName, knownName)
        val verified =
          VerifiedChannel(
            videoId = videoId,
            channelId = knownChannelId,
            cleanName = clean,
            avatarUrl = knownAvatar?.takeIf { it.isNotBlank() },
          )
        put(verified)
        return@withContext verified
      }

      val now = System.currentTimeMillis()
      val negAt = negativeCache[videoId]
      if (!forceRefresh && negAt != null && now >= negAt && now - negAt < NEGATIVE_TTL_MS) {
        return@withContext null
      }

      val mine = CompletableDeferred<VerifiedChannel?>()
      val existing = inFlight.putIfAbsent(videoId, mine)
      if (existing != null) {
        return@withContext existing.await()
      }

      try {
        val result = fetchAuthoritative(videoId)
        if (result != null) {
          put(result)
          negativeCache.remove(videoId)
        } else {
          negativeCache[videoId] = System.currentTimeMillis()
        }
        mine.complete(result)
        result
      } catch (ce: kotlinx.coroutines.CancellationException) {
        mine.cancel(ce)
        throw ce
      } catch (_: Exception) {
        negativeCache[videoId] = System.currentTimeMillis()
        mine.complete(null)
        null
      } finally {
        inFlight.remove(videoId, mine)
      }
    }

  /** Stores an authoritative identity resolved elsewhere (e.g. `loadEnrichment()`). */
  fun put(channel: VerifiedChannel) {
    if (channel.videoId.isBlank() || channel.cleanName.isBlank()) return
    ensureDiskLoaded()
    memoryCache[channel.videoId] = channel
    persistDiskAsync()
  }

  private fun fetchAuthoritative(videoId: String): VerifiedChannel? {
    val raw = runCatching { NewPipeExtractor.getPodcastEnrichment(videoId) }.getOrNull() ?: return null
    val rawChannelId = raw.uploaderChannelId?.trim().orEmpty()
    val uploaderName = sanitizeChannelName(raw.uploaderName, raw.uploaderName)
    if (rawChannelId.startsWith("UC") && rawChannelId.length >= 16 && uploaderName.isNotBlank()) {
      return VerifiedChannel(
        videoId = videoId,
        channelId = rawChannelId,
        cleanName = uploaderName,
        avatarUrl = raw.uploaderAvatarUrl?.takeIf { it.isNotBlank() },
      )
    }

    // Secondary authoritative lookup via channel URL if NewPipe returned a handle/@ URL instead of UC...
    val urlOrId = raw.uploaderUrl?.takeIf { it.isNotBlank() } ?: rawChannelId.takeIf { it.isNotBlank() }
    if (!urlOrId.isNullOrBlank()) {
      val chPage = runCatching { NewPipeExtractor.getChannelPage(urlOrId) }.getOrNull()
      if (chPage != null && chPage.channelId.startsWith("UC") && chPage.channelId.length >= 16) {
        return VerifiedChannel(
          videoId = videoId,
          channelId = chPage.channelId,
          cleanName = sanitizeChannelName(chPage.name, chPage.name),
          avatarUrl = chPage.avatarUrl?.takeIf { it.isNotBlank() } ?: raw.uploaderAvatarUrl,
          subscriberCount = chPage.subscriberCount,
          isVerified = chPage.isVerified,
        )
      }
    }
    return null
  }

  private fun ensureDiskLoaded() {
    if (diskLoaded) return
    synchronized(this) {
      if (diskLoaded) return
      diskLoaded = true
      val ctx = runCatching { AppContextHolder.appContext }.getOrNull() ?: return
      val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_ENTRIES, null)
        ?: return
      val now = System.currentTimeMillis()
      runCatching {
        val obj = JSONObject(raw)
        val keys = obj.keys()
        while (keys.hasNext()) {
          val vid = keys.next()
          val entry = obj.optJSONObject(vid) ?: continue
          val ts = entry.optLong("ts", 0L)
          if (now - ts > TTL_MS) continue
          val chId = entry.optString("cid")
          val name = entry.optString("name")
          if (chId.isBlank() || name.isBlank()) continue
          memoryCache[vid] =
            VerifiedChannel(
              videoId = vid,
              channelId = chId,
              cleanName = name,
              avatarUrl = entry.optString("avatar").takeIf { it.isNotBlank() },
              subscriberCount = entry.optLong("subs", -1L).takeIf { it >= 0L },
              isVerified = entry.optBoolean("ver", false),
              resolvedAtMs = ts,
            )
        }
      }
    }
  }

  @Volatile private var lastPersistMs = 0L

  private fun persistDiskAsync() {
    val now = System.currentTimeMillis()
    if (now >= lastPersistMs && now - lastPersistMs < 2_500L && memoryCache.size % 10 != 0) return
    lastPersistMs = now
    val ctx = runCatching { AppContextHolder.appContext }.getOrNull() ?: return
    val snapshot = synchronized(memoryCache) { memoryCache.values.toList() }
    runCatching {
      persistExecutor.execute {
        runCatching {
          val trimmed =
            snapshot
              .sortedByDescending { it.resolvedAtMs }
              .take(MAX_DISK_ENTRIES)
          val obj = JSONObject()
          trimmed.forEach { ch ->
            obj.put(
              ch.videoId,
              JSONObject()
                .put("cid", ch.channelId)
                .put("name", ch.cleanName)
                .put("avatar", ch.avatarUrl.orEmpty())
                .put("subs", ch.subscriberCount ?: -1L)
                .put("ver", ch.isVerified)
                .put("ts", ch.resolvedAtMs),
            )
          }
          ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putString(KEY_ENTRIES, obj.toString())
          }
        }
      }
    }
  }
}
