package com.music.echo.playback

import kotlin.random.Random

/**
 * Pure, deterministic-friendly smart shuffle ordering with greedy artist spacing.
 *
 * Guarantees an exact permutation of [indices] (zero lost or duplicate tracks) while
 * avoiding consecutive tracks from the same primary artist whenever alternatives exist.
 */
object SmartShuffleOrder {

  /**
   * Returns a shuffled permutation of [indices].
   *
   * @param indices Timeline indices to shuffle (exclude the already-pinned current / manual tracks).
   * @param artistKeyByIndex Normalized lowercase primary artist key per timeline index (blank = unknown).
   * @param seedArtists Artist keys already sitting immediately before the returned list (e.g., current song
   *   and any manually queued "Play Next" songs) so the first shuffled pick avoids matching them.
   * @param random Source of randomness (injectable for deterministic tests).
   */
  fun arrange(
    indices: List<Int>,
    artistKeyByIndex: Map<Int, String> = emptyMap(),
    seedArtists: List<String> = emptyList(),
    random: Random = Random.Default,
  ): List<Int> {
    if (indices.size <= 1) return indices.toList()

    val pool = indices.toMutableList()
    pool.shuffle(random)

    val result = ArrayList<Int>(pool.size)
    // Track up to 2 most recent non-blank artist keys to minimize tight repeats.
    val recentArtists = ArrayDeque<String>(2)
    seedArtists
      .map { it.trim().lowercase() }
      .filter { it.isNotEmpty() }
      .takeLast(2)
      .forEach { recentArtists.addLast(it) }

    while (pool.isNotEmpty()) {
      val lastArtist = recentArtists.lastOrNull()
      val prevArtist = if (recentArtists.size >= 2) recentArtists.first() else null

      // Prefer a track whose artist differs from both of the last 2 tracks.
      var pickIdx =
        pool.indexOfFirst { idx ->
          val key = artistKeyByIndex[idx].orEmpty().trim().lowercase()
          key.isEmpty() || (key != lastArtist && key != prevArtist)
        }
      // Fallback: differ from the immediately preceding track.
      if (pickIdx == -1 && lastArtist != null) {
        pickIdx =
          pool.indexOfFirst { idx ->
            val key = artistKeyByIndex[idx].orEmpty().trim().lowercase()
            key.isEmpty() || key != lastArtist
          }
      }
      // Final fallback: only the same artist remains, take the next shuffled candidate.
      if (pickIdx == -1) pickIdx = 0

      val chosen = pool.removeAt(pickIdx)
      result.add(chosen)

      val chosenArtist = artistKeyByIndex[chosen].orEmpty().trim().lowercase()
      if (chosenArtist.isNotEmpty()) {
        if (recentArtists.size >= 2) recentArtists.removeFirst()
        recentArtists.addLast(chosenArtist)
      }
    }

    return result
  }

  /**
   * Partitions [indices] into unplayed (not in [alreadyPlayedIndices]) and already-played tracks,
   * running artist-spaced shuffle on each bucket separately so unplayed songs ALWAYS come before
   * repeats (Spotify "never repeat" behavior).
   */
  fun arrangeUnplayedFirst(
    indices: List<Int>,
    alreadyPlayedIndices: Set<Int>,
    artistKeyByIndex: Map<Int, String> = emptyMap(),
    seedArtists: List<String> = emptyList(),
    random: Random = Random.Default,
  ): List<Int> {
    if (indices.isEmpty()) return emptyList()
    val unplayed = indices.filterNot { it in alreadyPlayedIndices }
    val played = indices.filter { it in alreadyPlayedIndices }
    if (unplayed.isEmpty() || played.isEmpty()) {
      return arrange(indices, artistKeyByIndex, seedArtists, random)
    }
    val first = arrange(unplayed, artistKeyByIndex, seedArtists, random)
    val nextSeeds =
      first.lastOrNull()?.let { artistKeyByIndex[it] }?.takeIf { it.isNotBlank() }?.let { listOf(it) }
        ?: seedArtists
    val second = arrange(played, artistKeyByIndex, nextSeeds, random)
    return first + second
  }

  /**
   * Weaves [recommendedIndices] into [baseOrder] like Spotify's Smart Shuffle:
   * - `baseOrder[0 until pinnedPrefixCount]` (current playing track + manual "Play Next" tracks)
   *   are never moved or displaced.
   * - Inserts 1 recommended track after every [interval] non-pinned queue tracks while
   *   recommendations remain, greedily preferring a recommendation whose artist differs from the
   *   preceding track.
   * - Guarantees an exact permutation of `baseOrder + recommendedIndices` (zero lost/duplicate).
   */
  fun interleaveRecommendations(
    baseOrder: List<Int>,
    recommendedIndices: List<Int>,
    interval: Int = 3,
    pinnedPrefixCount: Int = 1,
    artistKeyByIndex: Map<Int, String> = emptyMap(),
  ): List<Int> {
    if (recommendedIndices.isEmpty()) return baseOrder.toList()
    if (baseOrder.isEmpty()) return recommendedIndices.toList()

    val safeInterval = interval.coerceAtLeast(1)
    val safePrefix = pinnedPrefixCount.coerceIn(0, baseOrder.size)
    val result = ArrayList<Int>(baseOrder.size + recommendedIndices.size)
    val recPool = recommendedIndices.toMutableList()

    // 1. Copy pinned prefix untouched (current song + manual "Play Next" songs).
    for (i in 0 until safePrefix) {
      result.add(baseOrder[i])
    }

    // 2. Interleave 1 recommendation after every `safeInterval` regular queue tracks.
    var sinceLastRec = 0
    for (i in safePrefix until baseOrder.size) {
      val idx = baseOrder[i]
      result.add(idx)
      sinceLastRec++

      if (sinceLastRec >= safeInterval && recPool.isNotEmpty()) {
        val prevArtist = result.lastOrNull()?.let { artistKeyByIndex[it] }?.trim()?.lowercase().orEmpty()
        val nextArtist =
          if (i + 1 < baseOrder.size) artistKeyByIndex[baseOrder[i + 1]]?.trim()?.lowercase().orEmpty()
          else ""
        var pickIdx =
          recPool.indexOfFirst { r ->
            val key = artistKeyByIndex[r].orEmpty().trim().lowercase()
            key.isEmpty() || (key != prevArtist && (nextArtist.isEmpty() || key != nextArtist))
          }
        if (pickIdx == -1) {
          pickIdx =
            recPool.indexOfFirst { r ->
              val key = artistKeyByIndex[r].orEmpty().trim().lowercase()
              key.isEmpty() || key != prevArtist
            }
        }
        if (pickIdx == -1) pickIdx = 0
        result.add(recPool.removeAt(pickIdx))
        sinceLastRec = 0
      }
    }

    // 3. Append any leftover recommendations cleanly at the tail (never drop tracks).
    if (recPool.isNotEmpty()) {
      result.addAll(recPool)
    }

    return result
  }
}
