package com.music.echo.spotify

import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import echo.music.iad1tya.models.SimilarRecommendation

/**
 * Unified post-processor for all recommendation tiers:
 * - Hard-filters blocked artists (`artistId||Artist Name` entries from `BlockedArtistsKey`)
 * - Hard-filters explicit & video-only songs when enabled
 * - Cross-shelf deduplication (soft fallback so shelves don't collapse empty)
 * - Artist diversity cap (max 2 items per artist in a single shelf)
 */
object RecommendationRanker {

  fun parseBlockedArtists(raw: Set<String>): Pair<Set<String>, Set<String>> {
    val ids = mutableSetOf<String>()
    val names = mutableSetOf<String>()
    for (entry in raw) {
      if (entry.isBlank()) continue
      val parts = entry.split("||", limit = 2)
      ids.add(parts[0].trim())
      if (parts.size > 1 && parts[1].isNotBlank()) {
        names.add(parts[1].trim().lowercase())
      }
    }
    return ids to names
  }

  fun isBlocked(item: YTItem, blockedIds: Set<String>, blockedNames: Set<String>): Boolean {
    if (blockedIds.isEmpty() && blockedNames.isEmpty()) return false
    return when (item) {
      is SongItem ->
        item.artists.any { a ->
          (a.id != null && a.id in blockedIds) || a.name.trim().lowercase() in blockedNames
        }
      is AlbumItem ->
        item.artists.orEmpty().any { a ->
          (a.id != null && a.id in blockedIds) || a.name.trim().lowercase() in blockedNames
        }
      is ArtistItem ->
        item.id in blockedIds || item.title.trim().lowercase() in blockedNames
      else -> false
    }
  }

  fun rankAndFilter(
    shelves: List<SimilarRecommendation>,
    blockedArtistsRaw: Set<String>,
    hideExplicit: Boolean,
    hideVideoSongs: Boolean,
    maxItemsPerShelf: Int = 12,
    maxPerArtistPerShelf: Int = 2,
  ): List<SimilarRecommendation> {
    val (blockedIds, blockedNames) = parseBlockedArtists(blockedArtistsRaw)
    val globalSeenIds = mutableSetOf<String>()
    val output = mutableListOf<SimilarRecommendation>()

    for (shelf in shelves) {
      // 1. Hard filter
      val eligible =
        shelf.items
          .distinctBy { it.id }
          .filter { item ->
            if (isBlocked(item, blockedIds, blockedNames)) return@filter false
            if (hideExplicit && item.explicit) return@filter false
            if (hideVideoSongs && item is SongItem && item.isVideoSong) return@filter false
            true
          }

      if (eligible.isEmpty()) continue

      val shelfArtistKey = shelf.title.title.trim().lowercase()

      // 2. Prefer items not already shown in earlier shelves, applying artist diversity cap
      val artistCounts = mutableMapOf<String, Int>()
      val chosen = mutableListOf<YTItem>()
      val deferred = mutableListOf<YTItem>()

      for (item in eligible) {
        if (item.id in globalSeenIds) {
          deferred.add(item)
          continue
        }
        val primaryArtist =
          when (item) {
            is SongItem -> item.artists.firstOrNull()?.name?.trim()?.lowercase()
            is AlbumItem -> item.artists?.firstOrNull()?.name?.trim()?.lowercase()
            else -> null
          }
        if (
          primaryArtist != null &&
            primaryArtist != shelfArtistKey &&
            (artistCounts[primaryArtist] ?: 0) >= maxPerArtistPerShelf
        ) {
          deferred.add(item)
          continue
        }
        chosen.add(item)
        if (primaryArtist != null) {
          artistCounts[primaryArtist] = (artistCounts[primaryArtist] ?: 0) + 1
        }
        if (chosen.size >= maxItemsPerShelf) break
      }

      // 3. Soft backfill if shelf is thin (< 4 items)
      if (chosen.size < 4 && deferred.isNotEmpty()) {
        for (item in deferred) {
          chosen.add(item)
          if (chosen.size >= maxItemsPerShelf) break
        }
      }

      if (chosen.isNotEmpty()) {
        globalSeenIds.addAll(chosen.map { it.id })
        output.add(shelf.copy(items = chosen))
      }
    }

    return output
  }
}
