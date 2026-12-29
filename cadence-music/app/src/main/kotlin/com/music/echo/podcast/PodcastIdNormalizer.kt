package echo.music.iad1tya.podcast

/**
 * Pure canonical identity normalizer for podcast channels (`UC...`), `@handles`, and podcast
 * show playlists (`PL...`, `VLPL...`, `MPSP...`, `MPED...`).
 *
 * Design invariants:
 * - Channel IDs (`UC...`, length >= 16) are preserved verbatim.
 * - Handles (`@...`) are preserved verbatim (trimmed).
 * - Playlist / show IDs strip leading `MPSP` and `VL` prefixes so `PL123`, `VLPL123`, and
 *   `MPSPPL123` collapse to ONE canonical follow/cache key (`PL123`).
 * - Original `browseId` values are only stripped for canonical keying; callers still use
 *   [isChannelId] / [isHandle] when deciding navigation routes and YouTube API endpoints.
 */
object PodcastIdNormalizer {
  private const val MIN_UC_ID_LENGTH = 16

  fun isChannelId(rawId: String?): Boolean {
    val clean = rawId?.trim().orEmpty()
    return clean.startsWith("UC") && clean.length >= MIN_UC_ID_LENGTH
  }

  fun isHandle(rawId: String?): Boolean {
    val clean = rawId?.trim().orEmpty()
    return clean.startsWith("@") && clean.length >= 2
  }

  fun isChannelOrHandle(rawId: String?): Boolean = isChannelId(rawId) || isHandle(rawId)

  fun isShowBrowsePrefix(rawId: String?): Boolean {
    val clean = rawId?.trim().orEmpty()
    return clean.startsWith("MPSP") || clean.startsWith("MPED")
  }

  fun stripPlaylistPrefix(rawId: String?): String {
    var cur = rawId?.trim().orEmpty()
    while (cur.startsWith("MPSP") || cur.startsWith("VL")) {
      cur = cur.removePrefix("MPSP").removePrefix("VL").trim()
    }
    return cur
  }

  /**
   * Returns the single canonical key used for follow state, alias lookup, notifications,
   * disk caching, and deduplication across all screens.
   */
  fun canonicalKey(rawId: String?): String {
    val clean = rawId?.trim().orEmpty()
    if (clean.isEmpty()) return ""
    if (isChannelId(clean) || isHandle(clean)) return clean
    return stripPlaylistPrefix(clean).ifBlank { clean }
  }

  /** Returns true if [rawId] looks like a playlist/show ID rather than a `UC...` channel or local PK. */
  fun isRemotePlaylistId(rawId: String?): Boolean {
    val key = canonicalKey(rawId)
    if (key.isBlank() || isChannelOrHandle(key)) return false
    return key.startsWith("PL") ||
      key.startsWith("UU") ||
      key.startsWith("RD") ||
      key.startsWith("OLAK") ||
      key.startsWith("FL") ||
      rawId?.trim()?.startsWith("MPSP") == true ||
      rawId?.trim()?.startsWith("VL") == true ||
      rawId?.trim()?.startsWith("MPED") == true
  }

  /** True for non-followable system/local pseudo-IDs that must never be sent to YouTube routes. */
  fun isSystemOrLocalPlaylistId(rawId: String?): Boolean {
    val clean = rawId?.trim().orEmpty()
    if (clean.isEmpty()) return true
    return clean == "SE" ||
      clean == "RDPN" ||
      clean == "LP_LIKED" ||
      clean == "LP_DOWNLOADED" ||
      clean == "LP_YOUR_EPISODES" ||
      clean.startsWith("SP_") ||
      clean.startsWith("sp_pl_")
  }

  /** True for generated random local Room playlist IDs (`LP` + 8 letters). */
  fun isRandomLocalDbId(rawId: String?): Boolean {
    val clean = rawId?.trim().orEmpty()
    return clean.length == 10 && clean.startsWith("LP") && clean.drop(2).all { it.isLetter() }
  }

  /**
   * Resolves the safest route target for a creator/show ID:
   * - Show / playlist IDs (`MPSP...`, `VL...`, `PL...`) ALWAYS open `online_playlist/{encoded}`
   *   (`PodcastShowScreen`) directly so tapping a specific show never dumps the user onto a huge
   *   multi-thousand-video creator channel.
   * - Creator channel IDs (`UC...`) and `@handle`s open `podcast_channel/{encoded}`.
   * - Falls back to [linkedChannelId] only when [rawId] itself is empty or unroutable.
   */
  fun resolveSafeRoute(
    rawId: String?,
    linkedChannelId: String? = null,
    encode: (String) -> String = { it },
  ): String? {
    val clean = rawId?.trim().orEmpty()
    if (clean.isNotEmpty()) {
      if (isChannelOrHandle(clean)) {
        return "podcast_channel/${encode(clean)}"
      }
      val stripped = stripPlaylistPrefix(clean)
      if (stripped.isNotEmpty() && !isRandomLocalDbId(stripped)) {
        return if (isChannelOrHandle(stripped)) {
          "podcast_channel/${encode(stripped)}"
        } else {
          "online_playlist/${encode(stripped)}"
        }
      }
    }
    val fallbackUc = linkedChannelId?.trim()?.takeIf { isChannelId(it) || isHandle(it) }
    if (fallbackUc != null) {
      return "podcast_channel/${encode(fallbackUc)}"
    }
    return null
  }
}
