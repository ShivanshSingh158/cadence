package echo.music.iad1tya.ui.screens.home

import android.content.Context
import androidx.compose.runtime.Immutable
import com.music.echo.spotify.SpotifyHomeSectionsCache
import com.music.innertube.models.PlaylistItem
import com.music.innertube.pages.HomePage
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedItem
import echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection
import echo.music.iad1tya.utils.AtomicFileWriter
import java.io.File
import java.security.MessageDigest
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

@Serializable
enum class PickedForYouSource {
  SPOTIFY,
  YOUTUBE,
  LOCAL,
  AUTO_LIKED,
  AUTO_DOWNLOADED,
}

@Immutable
@Serializable
data class PickedForYouItem(
  val key: String,
  val source: PickedForYouSource,
  val playlistId: String,
  val title: String,
  val coverUrl: String? = null,
  val fallbackVideoId: String? = null,
)

@Immutable
@Serializable
data class LeadTrackRef(
  val mediaId: String? = null,
  val spotifyTrackId: String? = null,
  val title: String,
  val artist: String,
  val album: String = "",
  val albumArtUrl: String? = null,
  val canvasUrl: String? = null,
  val durationMs: Int = 0,
  val slotIndex: Long = 0L,
)

@Serializable
data class PickedForYouPersistedState(
  val accountKey: String,
  val poolWindowStartMs: Long,
  val lastAppliedSlotIndex: Long,
  val pool: List<PickedForYouItem>,
  val leadTracksByKey: Map<String, LeadTrackRef> = emptyMap(),
  val schemaVersion: Int = PickedForYouSelector.CURRENT_SCHEMA_VERSION,
)

sealed interface PickedForYouRotationAction {
  data object KEEP : PickedForYouRotationAction

  data class RESHUFFLE_SLOT(val slotIndex: Long) : PickedForYouRotationAction

  data object REBUILD_POOL : PickedForYouRotationAction
}

/**
 * Pure JVM-testable selection and dual-timer rotation engine for Home's "Picked for you" shelf:
 * - When Spotify is signed in: strictly REAL Spotify Home feed playlists (including archived
 *   previously seen mixes), prioritizing up to 5 warm playlists already cached in
 *   [com.music.echo.spotify.SpotifyPlaylistCache] + 5 fresh live playlists = 10 unique cards.
 * - ZERO local Room playlists (eliminates empty "Gajals" / "Heyy" cold-start lock).
 * - Falls back to real YT Music Home playlists ONLY when Spotify is signed out.
 * - Dual persisted timers: 3h pool refresh window + 20m deterministic shuffle slot (NTP skew safe).
 */
object PickedForYouSelector {
  const val CURRENT_SCHEMA_VERSION = 2
  const val MAX_POOL_SIZE = 10
  const val MAX_WARM_PLAYLISTS = 5
  const val POOL_WINDOW_MS = 10_800_000L // 3 hours
  const val SHUFFLE_SLOT_MS = 1_200_000L // 20 minutes
  private const val GOLDEN_SALT = -0x61C8_8646_80B5_83EBL

  fun currentSlotIndex(state: PickedForYouPersistedState, nowMs: Long): Long =
    ((nowMs - state.poolWindowStartMs).coerceAtLeast(0L)) / SHUFFLE_SLOT_MS

  fun evaluateRotation(
    state: PickedForYouPersistedState?,
    nowMs: Long,
    hasFreshCandidates: Boolean,
    spotifySignedIn: Boolean = false,
    hasSpotifyCandidates: Boolean = false,
  ): PickedForYouRotationAction {
    if (state == null || state.pool.isEmpty()) return PickedForYouRotationAction.REBUILD_POOL
    // Self-heal old v1 local-only snapshots immediately.
    if (state.schemaVersion < CURRENT_SCHEMA_VERSION) return PickedForYouRotationAction.REBUILD_POOL
    // Never keep stale non-Spotify/local playlists locked once real Spotify Home arrives.
    if (
      spotifySignedIn &&
        hasSpotifyCandidates &&
        state.pool.any { it.source != PickedForYouSource.SPOTIFY }
    ) {
      return PickedForYouRotationAction.REBUILD_POOL
    }
    // Backward NTP clock jump guard: never trap the pool in the future.
    if (nowMs < state.poolWindowStartMs) return PickedForYouRotationAction.REBUILD_POOL
    val elapsed = nowMs - state.poolWindowStartMs
    if (elapsed >= POOL_WINDOW_MS && hasFreshCandidates) {
      return PickedForYouRotationAction.REBUILD_POOL
    }
    val slot = elapsed / SHUFFLE_SLOT_MS
    return if (slot != state.lastAppliedSlotIndex) {
      PickedForYouRotationAction.RESHUFFLE_SLOT(slot)
    } else {
      PickedForYouRotationAction.KEEP
    }
  }

  fun orderedPool(
    state: PickedForYouPersistedState,
    slotIndex: Long = state.lastAppliedSlotIndex,
  ): List<PickedForYouItem> {
    if (state.pool.size <= 1) return state.pool
    val seed = state.poolWindowStartMs xor (slotIndex * GOLDEN_SALT)
    return state.pool.shuffled(Random(seed))
  }

  fun buildPool(
    spotifySections: List<SpotifyHomeFeedSection>,
    ytHomePage: HomePage?,
    archivedSpotifyMixes: List<SpotifyHomeSectionsCache.ArchivedMix> = emptyList(),
    warmPlaylistIds: Set<String> = emptySet(),
    excludedPlaylistIds: Set<String> = emptySet(),
    excludedNormalizedTitles: Set<String> = emptySet(),
    spotifySignedIn: Boolean = spotifySections.isNotEmpty() || archivedSpotifyMixes.isNotEmpty(),
    previousPool: List<PickedForYouItem> = emptyList(),
    maxSize: Int = MAX_POOL_SIZE,
    maxWarm: Int = MAX_WARM_PLAYLISTS,
  ): List<PickedForYouItem> {
    val result = ArrayList<PickedForYouItem>(maxSize)
    val seenKeys = HashSet<String>()
    val seenTitles = HashSet<String>()
    val blockedIds = excludedPlaylistIds.mapTo(HashSet()) { it.trim().lowercase() }
    val blockedTitles = excludedNormalizedTitles.mapTo(HashSet()) { HomeFeedComposer.normalizeTitle(it) }

    fun isBlockedByQuickResume(item: PickedForYouItem): Boolean {
      val idLower = item.playlistId.trim().lowercase()
      val norm = HomeFeedComposer.normalizeTitle(item.title)
      return (idLower.isNotEmpty() && idLower in blockedIds) ||
        (norm.isNotEmpty() && norm in blockedTitles)
    }

    fun tryAdd(item: PickedForYouItem): Boolean {
      if (result.size >= maxSize) return false
      val cleanTitle = item.title.trim()
      if (cleanTitle.isBlank() || item.playlistId.isBlank()) return false
      if (SpotifyHomeSectionsCache.isNonMusicSectionTitle(cleanTitle)) return false
      val normTitle = HomeFeedComposer.normalizeTitle(cleanTitle)
      if (normTitle.isBlank()) return false
      if (isBlockedByQuickResume(item.copy(title = cleanTitle))) return false
      if (item.key in seenKeys || normTitle in seenTitles) return false
      seenKeys.add(item.key)
      seenTitles.add(normTitle)
      result.add(item.copy(title = cleanTitle))
      return true
    }

    if (spotifySignedIn) {
      val liveSpotify =
        spotifySections
          .asSequence()
          .filter { section ->
            section.typename != "HomeShortsSectionData" &&
              !SpotifyHomeSectionsCache.isNonMusicSectionTitle(section.title)
          }
          .flatMap { it.items.asSequence() }
          .filterIsInstance<SpotifyHomeFeedItem.Playlist>()
          .filter { pl ->
            pl.id.isNotBlank() &&
              pl.name.isNotBlank() &&
              !pl.uri.contains(":episode:", ignoreCase = true) &&
              !pl.uri.contains(":show:", ignoreCase = true)
          }
          .map { pl ->
            PickedForYouItem(
              key = "sp:${pl.id}",
              source = PickedForYouSource.SPOTIFY,
              playlistId = pl.id,
              title = pl.name,
              coverUrl = pl.imageUrl,
            )
          }
          .toList()

      val archiveSpotify =
        archivedSpotifyMixes
          .asSequence()
          .filter { mix ->
            mix.id.isNotBlank() &&
              mix.name.isNotBlank() &&
              !mix.uri.contains(":episode:", ignoreCase = true) &&
              !mix.uri.contains(":show:", ignoreCase = true)
          }
          .map { mix ->
            PickedForYouItem(
              key = "sp:${mix.id}",
              source = PickedForYouSource.SPOTIFY,
              playlistId = mix.id,
              title = mix.name,
              coverUrl = mix.imageUrl,
            )
          }
          .toList()

      val allSpotify = (liveSpotify + archiveSpotify).distinctBy { it.key }
      if (allSpotify.isEmpty()) {
        // Keep previous Spotify-only pool if valid; NEVER fall back to local Room playlists.
        return previousPool
          .filter { it.source == PickedForYouSource.SPOTIFY && !isBlockedByQuickResume(it) }
          .take(maxSize)
      }

      val warm = allSpotify.filter { it.playlistId in warmPlaylistIds }
      val fresh = allSpotify.filterNot { it.playlistId in warmPlaylistIds }

      // Up to 5 warm (instant tracks/Canvas from SpotifyPlaylistCache) + 5 fresh Spotify Home.
      warm.take(maxWarm).forEach(::tryAdd)
      fresh.forEach { if (result.size < maxSize) tryAdd(it) }
      // Top up from remaining warm playlists if fresh had fewer than (maxSize - warmUsed).
      if (result.size < maxSize) {
        warm.drop(maxWarm).forEach { if (result.size < maxSize) tryAdd(it) }
      }
      return result
    }

    // Signed out of Spotify: real YT Music Home playlists only (zero local Room playlists).
    val ytCandidates =
      ytHomePage?.sections
        .orEmpty()
        .asSequence()
        .filter { section -> !SpotifyHomeSectionsCache.isNonMusicSectionTitle(section.title) }
        .flatMap { it.items.asSequence() }
        .filterIsInstance<PlaylistItem>()
        .filter { isPlayableYtPlaylist(it) }
        .map { pl ->
          val cleanId = pl.id.removePrefix("VL")
          PickedForYouItem(
            key = "yt:$cleanId",
            source = PickedForYouSource.YOUTUBE,
            playlistId = cleanId,
            title = pl.title,
            coverUrl = HomeFeedComposer.upgradeSquareThumbnail(pl.thumbnail),
            fallbackVideoId = pl.playEndpoint?.videoId,
          )
        }
        .distinctBy { it.key }
        .toList()

    ytCandidates.forEach { if (result.size < maxSize) tryAdd(it) }
    if (result.size < maxSize) {
      previousPool.filter { it.source == PickedForYouSource.YOUTUBE && !isBlockedByQuickResume(it) }.forEach {
        if (result.size < maxSize) tryAdd(it)
      }
    }
    return result
  }

  private fun isPlayableYtPlaylist(pl: PlaylistItem): Boolean {
    if (pl.isPodcast) return false
    val rawId = pl.id.removePrefix("VL").trim()
    if (rawId.isBlank()) return false
    if (rawId.startsWith("MPSP", ignoreCase = true)) return false
    if (
      rawId.equals("LM", ignoreCase = true) ||
        rawId.equals("SE", ignoreCase = true) ||
        rawId.equals("RDPN", ignoreCase = true)
    ) {
      return false
    }
    if (pl.title.isBlank()) return false
    return !SpotifyHomeSectionsCache.isNonMusicSectionTitle(pl.title)
  }
}

/**
 * Atomic, account-scoped JSON persistence store (`filesDir/picked_for_you_state.json`)
 * keeping the 10-playlist pool stable for 3h and deterministic shuffle slots across restarts.
 */
class PickedForYouStore(context: Context) {
  private val appContext = context.applicationContext
  private val file = File(appContext.filesDir, FILE_NAME)
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun accountKeyFor(spDc: String, ytCookie: String?): String {
    val raw = "${spDc.trim()}|${ytCookie.orEmpty().trim()}"
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }.take(16)
  }

  fun read(expectedAccountKey: String): PickedForYouPersistedState? =
    runCatching {
      if (!file.isFile || file.length() == 0L || file.length() > MAX_FILE_BYTES) return null
      val decoded = json.decodeFromString<PickedForYouPersistedState>(file.readText())
      if (decoded.accountKey != expectedAccountKey) null else decoded
    }.onFailure { Timber.tag(TAG).w("Failed reading PickedForYou cache: ${it.message}") }
      .getOrNull()

  fun write(state: PickedForYouPersistedState) {
    runCatching {
      AtomicFileWriter.writeText(file, json.encodeToString(state))
    }.onFailure { Timber.tag(TAG).w("Failed writing PickedForYou cache: ${it.message}") }
  }

  fun clear() {
    runCatching { file.delete() }
  }

  companion object {
    private const val TAG = "PickedForYouStore"
    private const val FILE_NAME = "picked_for_you_state.json"
    private const val MAX_FILE_BYTES = 256_000L
  }
}
