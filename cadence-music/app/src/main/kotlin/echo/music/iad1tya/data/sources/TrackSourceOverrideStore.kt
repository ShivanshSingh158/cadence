package echo.music.iad1tya.data.sources

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class TrackSourceOverrideMode {
  AUTO,
  FORCE_YOUTUBE,
  PIN_JIOSAAVN,
}

@Serializable
data class TrackSourceOverride(
  val mediaId: String,
  val mode: TrackSourceOverrideMode,
  val pinnedProviderId: String? = null,
  val pinnedLabel: String? = null,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Thread-safe, zero-latency in-memory + SharedPreferences store for per-song audio source
 * overrides (e.g. "Use YouTube for Alfaaz" or pinning a specific JioSaavn track ID).
 *
 * Lets users permanently fix a single mismatched track without disabling JioSaavn AAC 320 kbps
 * for the rest of their library.
 */
object TrackSourceOverrideStore {
  private const val PREFS_NAME = "track_source_overrides"
  private const val KEY_PREFIX = "override_"
  private val json = Json { ignoreUnknownKeys = true }

  @Volatile private var prefs: SharedPreferences? = null
  private val cache = ConcurrentHashMap<String, TrackSourceOverride>()

  fun init(context: Context) {
    val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs = sp
    cache.clear()
    sp.all.forEach { (key, value) ->
      if (key.startsWith(KEY_PREFIX) && value is String) {
        runCatching { json.decodeFromString<TrackSourceOverride>(value) }
          .getOrNull()
          ?.let { cache[it.mediaId] = it }
      }
    }
  }

  fun get(mediaId: String): TrackSourceOverride? = cache[mediaId]

  fun isForceYouTube(mediaId: String): Boolean =
    cache[mediaId]?.mode == TrackSourceOverrideMode.FORCE_YOUTUBE

  fun getPinnedSaavnId(mediaId: String): String? {
    val ov = cache[mediaId] ?: return null
    return if (ov.mode == TrackSourceOverrideMode.PIN_JIOSAAVN) {
      ov.pinnedProviderId?.takeIf { it.isNotBlank() }
    } else null
  }

  fun set(override: TrackSourceOverride) {
    if (override.mode == TrackSourceOverrideMode.AUTO) {
      clear(override.mediaId)
      return
    }
    cache[override.mediaId] = override
    prefs?.edit()?.putString(KEY_PREFIX + override.mediaId, json.encodeToString(override))?.apply()
  }

  fun clear(mediaId: String) {
    cache.remove(mediaId)
    prefs?.edit()?.remove(KEY_PREFIX + mediaId)?.apply()
  }
}
