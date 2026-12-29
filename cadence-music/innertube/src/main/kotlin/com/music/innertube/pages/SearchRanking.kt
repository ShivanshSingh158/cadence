package com.music.innertube.pages

import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import java.text.Normalizer

/** Puts first what a search was for, and prevents generic mood playlists from burying exact entities. */
object SearchRanking {
  /** How deep in YouTube's order the result asked for is looked for: further down it is a namesake. */
  private const val LOOK_AT = 10

  private val COMBINING_MARKS_REGEX = Regex("\\p{M}+")
  private val NON_ALNUM_REGEX = Regex("[^\\p{L}\\p{N}]+")

  private val DECORATION_REGEX =
    Regex(
      "(?i)\\s*[\\(\\[]\\s*(?:feat\\.?|ft\\.?|featuring|official\\s+(?:video|audio|music\\s+video|lyric\\s+video)|audio|video|lyrics?|lyric\\s+video)\\b[^\\)\\]]*[\\)\\]]" +
        "|\\s*-\\s*(?:official\\s+(?:video|audio|music\\s+video|lyric\\s+video)|audio|video|lyric\\s+video)\\s*$",
    )

  private val PLAYLIST_INTENT_TOKENS =
    setOf("playlist", "playlists", "mix", "mixes", "hits", "vibes", "jukebox", "nonstop", "compilation", "soundtrack", "radio", "lofi", "mood")

  /** True when the user explicitly asked for a playlist/mix/vibe rather than a specific song/artist/show. */
  fun hasPlaylistIntent(query: String): Boolean {
    val tokens = comparable(query).split(' ').filter { it.isNotEmpty() }
    return tokens.any { it in PLAYLIST_INTENT_TOKENS }
  }

  /**
   * [items] in YouTube's order, with the result the query names moved to the top: the one whose
   * title is the query ("techno 2026"), else the one whose title (ignoring feat./official tags) is
   * the query, else the one whose title and artists are ("piove lazza"). YouTube sometimes ranks a
   * radio or a video above it. Nothing named: its order is kept.
   */
  fun bestFirst(query: String, items: List<YTItem>): List<YTItem> {
    val wanted = comparable(query)
    if (wanted.isEmpty()) return items
    val wantedTokens = wanted.split(' ').filter { it.isNotEmpty() }.toSet()
    val near = items.take(LOOK_AT)
    val best =
      near.firstOrNull { comparable(it.title) == wanted }
        ?: near.firstOrNull { comparable(stripDecorations(it.title)) == wanted }
        ?: near.firstOrNull { names(wantedTokens, it, stripTitle = false) }
        ?: near.firstOrNull { names(wantedTokens, it, stripTitle = true) }
        ?: return items
    return listOf(best) + items.filter { it !== best }
  }

  /**
   * Unifies typing suggestions and submitted `searchSummary` results into one ranked "All" list:
   * - Runs exact/decorated/artist+title promotion via [bestFirst].
   * - Keeps high-confidence non-playlist entities from [suggestedItems] visible near the top when
   *   YouTube's full search endpoint shifts to broad editorial mood playlists.
   * - Caps generic music playlists at [maxPlaylistsInAll] unless the user explicitly searched for
   *   a playlist/mix/vibe (podcast shows are never capped by this limit).
   */
  fun blendTopResults(
    query: String,
    suggestedItems: List<YTItem>,
    summary: SearchSummaryPage,
    maxPlaylistsInAll: Int = 3,
  ): List<YTItem> {
    val rawSummary =
      (summary.ranked + summary.summaries.flatMap { it.items }).distinctBy { it.id }
    val wantsPlaylist = hasPlaylistIntent(query)

    // Dedup safely: preserve distinct versions of the same song when they are separate IDs,
    // except drop exact duplicate album/song-card collisions only by ID.
    val summaryRanked = bestFirst(query, rawSummary)
    val merged = ArrayList<YTItem>(summaryRanked.size + suggestedItems.size)
    val seenIds = HashSet<String>()

    val firstSummary = summaryRanked.firstOrNull()
    val summaryTopIsGenericPlaylist =
      firstSummary is PlaylistItem &&
        !firstSummary.isPodcast &&
        !wantsPlaylist &&
        comparable(firstSummary.title) != comparable(query)

    // If full search led with a generic mood playlist (e.g. "Old school French vibes" for "old school"),
    // surface the top non-playlist exact/entity hits from typing suggestions first so Top Result matches!
    if (summaryTopIsGenericPlaylist && suggestedItems.isNotEmpty()) {
      val preferredSuggested =
        suggestedItems.filterNot { it is PlaylistItem && !it.isPodcast }.take(3)
      for (item in preferredSuggested) {
        if (seenIds.add(item.id)) merged.add(item)
      }
    }

    var playlistsKept = 0
    for (item in summaryRanked) {
      if (!seenIds.add(item.id)) continue
      if (item is PlaylistItem && !item.isPodcast && !wantsPlaylist) {
        if (playlistsKept >= maxPlaylistsInAll) continue
        playlistsKept++
      }
      merged.add(item)
    }

    // Finally append any remaining non-playlist typing hits that fell completely out of the summary.
    for (item in suggestedItems) {
      if (item is PlaylistItem && !item.isPodcast && !wantsPlaylist && playlistsKept >= maxPlaylistsInAll) {
        continue
      }
      if (seenIds.add(item.id)) {
        if (item is PlaylistItem && !item.isPodcast) playlistsKept++
        merged.add(item)
      }
    }

    // Promote exact/decorated/artist+title match, preferring non-playlist entities when tied.
    val nonPlaylistsFirst =
      if (!wantsPlaylist) {
        val exactMatch =
          merged.take(LOOK_AT).firstOrNull {
            !(it is PlaylistItem && !it.isPodcast) &&
              (comparable(it.title) == comparable(query) ||
                comparable(stripDecorations(it.title)) == comparable(query))
          }
        if (exactMatch != null) {
          listOf(exactMatch) + merged.filter { it !== exactMatch }
        } else {
          val promoted = bestFirst(query, merged)
          val top = promoted.firstOrNull()
          if (top is PlaylistItem && !top.isPodcast && merged.any { it !is PlaylistItem }) {
            val firstEntity = merged.firstOrNull { it !is PlaylistItem || it.isPodcast }
            if (firstEntity != null) listOf(firstEntity) + merged.filter { it !== firstEntity }
            else promoted
          } else {
            promoted
          }
        }
      } else {
        bestFirst(query, merged)
      }

    return nonPlaylistsFirst
  }

  /** Whether the query's words are the item's title and some of its artists' names. */
  private fun names(wanted: Set<String>, item: YTItem, stripTitle: Boolean): Boolean {
    val rawTitle = if (stripTitle) stripDecorations(item.title) else item.title
    val title = comparable(rawTitle).split(' ').filter { it.isNotEmpty() }.toSet()
    if (title.isEmpty() || !wanted.containsAll(title)) return false
    val artists =
      when (item) {
        is SongItem -> item.artists.map { it.name }
        is AlbumItem -> item.artists.orEmpty().map { it.name }
        is PlaylistItem -> listOfNotNull(item.author?.name)
        is ArtistItem -> emptyList()
      }
    val left = wanted - title
    return left.isNotEmpty() && artists.flatMap { comparable(it).split(' ') }.toSet().containsAll(left)
  }

  fun stripDecorations(title: String): String =
    title.replace(DECORATION_REGEX, "").trim()

  /** Letters and digits only, no accents, lower case. */
  fun comparable(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
      .replace(COMBINING_MARKS_REGEX, "")
      .lowercase()
      .replace(NON_ALNUM_REGEX, " ")
      .trim()
}
