package echo.music.iad1tya.videohub

import android.util.Base64
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Structural YouTube Shorts filter modeled directly on `aleixrodriala/newtube`'s `ShortsFilter`.
 *
 * Strips Shorts ONLY by structural YouTube signals (`isShorts` flag, reel renderer/endpoint,
 * `/shorts/` URL, Shorts badge, or base64 protobuf channel-tab params `110.2.14` TV / `110.1.19`
 * Web / field `2 == "shorts"`).
 *
 * NEVER guesses by duration (`<= 60s`), so legitimate short videos, teasers, and updates stay intact.
 */
object ShortsFilter {
  private val SHORTS_TAB_NAMES = setOf("shorts", "short videos", "kurzvideos", "cortos", "courts")

  data class Candidate(
    val videoId: String?,
    val playlistId: String?,
    val channelId: String?,
    val playlistParams: String?,
    val title: String?,
    val isMarkedShorts: Boolean,
    val badgeText: String?,
    val urlOrPath: String?,
    val hasNestedUploads: Boolean,
  )

  fun isShort(candidate: Candidate): Boolean {
    if (candidate.isMarkedShorts) return true
    if (candidate.urlOrPath?.contains("/shorts/", ignoreCase = true) == true) return true
    if (candidate.badgeText?.equals("SHORTS", ignoreCase = true) == true) return true
    return isShortsNavigationTile(candidate)
  }

  fun isShortsNavigationTile(candidate: Candidate): Boolean {
    // Real playable videos or playlists are never tab-link tiles.
    if (!candidate.videoId.isNullOrBlank() || !candidate.playlistId.isNullOrBlank()) return false
    if (isShortsTabParams(candidate.playlistParams)) return true
    val isTabLink = candidate.hasNestedUploads || (!candidate.channelId.isNullOrBlank() && !candidate.playlistParams.isNullOrBlank())
    return isTabLink && isShortsTitle(candidate.title)
  }

  private fun isShortsTitle(title: String?): Boolean {
    val clean = title?.trim()?.lowercase() ?: return false
    return clean in SHORTS_TAB_NAMES
  }

  /**
   * Decodes YouTube channel-tab protobuf `params` (URL-encoded base64):
   * - TV client: field `110` -> field `2` -> has field `14` (`8gYHEgVyAIABAg==`)
   * - Web client: field `110` -> field `1` -> has field `19` (`EgZzaG9ydHPyBgUKA5oBAA==`)
   * - Or field `2 == "shorts"`
   */
  fun isShortsTabParams(params: String?): Boolean {
    val bytes = decodeParams(params) ?: return false
    val tabField = ProtoReader.field(bytes, 110)
    if (tabField != null) {
      val tv = ProtoReader.field(tabField, 2)
      if (tv != null && ProtoReader.has(tv, 14)) return true
      val web = ProtoReader.field(tabField, 1)
      if (web != null && ProtoReader.has(web, 19)) return true
    }
    val nameBytes = ProtoReader.field(bytes, 2)
    return nameBytes != null && String(nameBytes, StandardCharsets.UTF_8).equals("shorts", ignoreCase = true)
  }

  /** Strips Shorts items and drops any shelf left empty, preserving exact relative ordering. */
  fun filterShelves(shelves: List<VideoHubShelf>, itemPredicate: (VideoHubItem) -> Boolean): List<VideoHubShelf> =
    shelves.mapNotNull { shelf ->
      val filtered = shelf.items.filter(itemPredicate)
      if (filtered.isEmpty()) null else shelf.copy(items = filtered)
    }

  private fun decodeParams(params: String?): ByteArray? {
    if (params.isNullOrBlank()) return null
    return runCatching {
      val decoded = URLDecoder.decode(params, "UTF-8").replace('-', '+').replace('_', '/')
      val padded =
        when (decoded.length % 4) {
          2 -> "$decoded=="
          3 -> "$decoded="
          else -> decoded
        }
      Base64.decode(padded, Base64.DEFAULT)
    }.getOrNull()
  }

  /** Minimal zero-dependency protobuf field scanner matching NewTube's `ProtoReader`. */
  internal object ProtoReader {
    fun field(data: ByteArray, targetNumber: Int): ByteArray? = scan(data, targetNumber, wantLengthDelimited = true)
    fun has(data: ByteArray, targetNumber: Int): Boolean = scan(data, targetNumber, wantLengthDelimited = false) != null

    private fun scan(data: ByteArray, targetNumber: Int, wantLengthDelimited: Boolean): ByteArray? {
      var pos = 0
      while (pos < data.size) {
        val (tag, nextPos) = readVarint(data, pos) ?: return null
        pos = nextPos
        val fieldNumber = (tag ushr 3).toInt()
        val wireType = (tag and 0x07L).toInt()
        if (fieldNumber <= 0) return null
        if (fieldNumber == targetNumber && !wantLengthDelimited) {
          return ByteArray(0)
        }
        when (wireType) {
          0 -> { // varint
            val (_, after) = readVarint(data, pos) ?: return null
            pos = after
          }
          1 -> { // 64-bit
            pos += 8
            if (pos > data.size) return null
          }
          2 -> { // length-delimited
            val (lenLong, afterLen) = readVarint(data, pos) ?: return null
            val len = lenLong.toInt()
            if (len < 0 || afterLen + len > data.size) return null
            if (fieldNumber == targetNumber) {
              return data.copyOfRange(afterLen, afterLen + len)
            }
            pos = afterLen + len
          }
          5 -> { // 32-bit
            pos += 4
            if (pos > data.size) return null
          }
          else -> return null
        }
      }
      return null
    }

    private fun readVarint(data: ByteArray, start: Int): Pair<Long, Int>? {
      var result = 0L
      var shift = 0
      var pos = start
      while (pos < data.size && shift < 64) {
        val b = data[pos++].toInt() and 0xFF
        result = result or ((b and 0x7F).toLong() shl shift)
        if ((b and 0x80) == 0) return result to pos
        shift += 7
      }
      return null
    }
  }
}
