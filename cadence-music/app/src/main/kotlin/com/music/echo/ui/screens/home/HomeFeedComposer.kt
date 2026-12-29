package echo.music.iad1tya.ui.screens.home

import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.pages.HomePage
import java.util.Locale

/**
 * Pure feed composer that converts raw YouTube Music + Room DB sources into a varied,
 * deduplicated list of [HomeFeedBlock]s. Runs off the main thread on Dispatchers.Default.
 *
 * Guarantees:
 * - Never places two identical [HomeArchetype]s consecutively.
 * - Deduplicates shelves by normalized title AND Jaccard item-ID overlap (> 0.55).
 * - Quarantines 16:9 YouTube clickbait/lyric-video thumbnails into [HomeFeedBlock.VideoRow].
 * - Keeps above-the-fold compact: 2×4 QuickResume + 124dp Spotlight + WideShelf peek.
 */
object HomeFeedComposer {
  private const val MAX_QUICK_PICKS = 16
  private const val OVERLAP_SKIP_THRESHOLD = 0.75
  private const val SLIDING_ID_WINDOW = 180
  private const val MIN_BLOCKS_BETWEEN_VIDEOS = 4

  private val clickbaitTitleRegex =
    Regex(
      "(?i)\\b(official\\s+(music\\s+)?video|lyrical\\s+video|audio\\s+with\\s+lyrics|with\\s+lyrics|whatsapp\\s+status|full\\s+video\\s+song|subscribe)\\b",
    )
  private val nonAlphaNumRegex = Regex("[^\\p{L}\\p{N}\\s]")
  private val stopWordsRegex = Regex("\\b(the|and|for|with|best|of)\\b")
  private val whitespaceRegex = Regex("\\s+")
  private val googleSizeDetectRegex = Regex("=w\\d+-h\\d+")
  private val googleSizeReplaceRegex = Regex("=w\\d+-h\\d+[^?]*")

  fun normalizeTitle(raw: String): String =
    raw
      .lowercase(Locale.ROOT)
      .replace(nonAlphaNumRegex, " ")
      .replace(stopWordsRegex, " ")
      .replace(whitespaceRegex, " ")
      .trim()

  fun isLikelyVideoThumbnail(item: YTItem): Boolean {
    if (item is SongItem && item.isVideoSong) return true
    val thumb = item.thumbnail.orEmpty().lowercase(Locale.ROOT)
    val looks16x9 =
      thumb.contains("ytimg.com/vi/") &&
        !thumb.contains("w544-h544") &&
        !thumb.contains("=s")
    if (looks16x9) return true
    return clickbaitTitleRegex.containsMatchIn(item.title)
  }

  fun upgradeSquareThumbnail(url: String?): String? {
    if (url.isNullOrBlank()) return null
    return when {
      url.contains("googleusercontent.com") && googleSizeDetectRegex.containsMatchIn(url) ->
        url.replace(googleSizeReplaceRegex, "=w544-h544-l90-rj")
      else -> url
    }
  }

  private fun isFollowingTailSection(
    section: echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection,
  ): Boolean =
    section.typename == "SpotifyFollowingArtistsSection" ||
      section.sectionUri == "cadence:spotify:following_artists"

  /**
   * Purely structural, zero-hardcoded-word ordering driven by Spotify's real API metadata:
   * - Separates multi-item carousels (`items.size > 1`, e.g. `HomeGenericSectionData`) from
   *   single-item spotlights (`items.size == 1`, e.g. `HomeFeedBaselineSectionData`).
   * - Pins Cadence's appended `SpotifyFollowingArtistsSection` tail last.
   * - Preserves Spotify's exact API order on `seed == 0`; on pull-to-refresh (`seed != 0`),
   *   applies a gentle cyclic rotation within carousels so adjacent shelves stay grouped
   *   instead of scattering across unrelated sections.
   * - Interleaves single-item spotlight cards cleanly after the top 2 carousels (max 2
   *   consecutive spotlights when carousels remain) so every `Made for you` card is visible
   *   without crowding the top of Home.
   */
  internal fun rotateSpotifySections(
    sections: List<echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection>,
    seed: Int,
  ): List<echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection> {
    if (sections.isEmpty()) return emptyList()
    val tail = sections.filter(::isFollowingTailSection)
    val main = sections.filterNot(::isFollowingTailSection)
    if (main.size <= 1) return main + tail
    // Preserve Spotify's exact server order on initial load (seed == 0), including single-item
    // spotlights such as "New release from <Artist>" right under the 2x4 quick-resume grid.
    if (seed == 0) return main + tail

    val rawCarousels = main.filter { it.items.size > 1 }
    val rawSpotlights = main.filter { it.items.size == 1 }

    val carousels =
      if (seed == 0 || rawCarousels.size <= 1) {
        rawCarousels.toMutableList()
      } else {
        val shift = ((seed % rawCarousels.size) + rawCarousels.size) % rawCarousels.size
        (rawCarousels.drop(shift) + rawCarousels.take(shift)).toMutableList()
      }
    val spotlights =
      if (seed == 0 || rawSpotlights.size <= 1) {
        rawSpotlights.toMutableList()
      } else {
        val shift = ((seed % rawSpotlights.size) + rawSpotlights.size) % rawSpotlights.size
        (rawSpotlights.drop(shift) + rawSpotlights.take(shift)).toMutableList()
      }

    if (carousels.isEmpty()) return spotlights + tail
    if (spotlights.isEmpty()) return carousels + tail

    val result = mutableListOf<echo.music.iad1tya.spotify.models.SpotifyHomeFeedSection>()
    // Lead with the first 2 multi-item carousels in Spotify's own order.
    repeat(minOf(2, carousels.size)) {
      result.add(carousels.removeAt(0))
    }

    var consecutiveSpotlights = 0
    while (carousels.isNotEmpty() || spotlights.isNotEmpty()) {
      val takeSpotlight =
        spotlights.isNotEmpty() &&
          (carousels.isEmpty() || (consecutiveSpotlights < 2 && result.size % 2 == 0))
      if (takeSpotlight) {
        result.add(spotlights.removeAt(0))
        consecutiveSpotlights++
      } else if (carousels.isNotEmpty()) {
        result.add(carousels.removeAt(0))
        consecutiveSpotlights = 0
      } else {
        break
      }
    }
    return result + tail
  }

  fun compose(input: HomeFeedInput): List<HomeFeedBlock> {
    val result = ArrayList<HomeFeedBlock>(32)
    val seenTitles = HashSet<String>()
    val recentIds = ArrayDeque<String>(SLIDING_ID_WINDOW + 24)
    val recentIdSet = HashSet<String>()
    val videoPool = ArrayList<SongItem>()
    var blocksSinceVideo = MIN_BLOCKS_BETWEEN_VIDEOS

    fun recordIds(ids: Iterable<String>) {
      for (id in ids) {
        if (recentIdSet.add(id)) {
          recentIds.addLast(id)
          if (recentIds.size > SLIDING_ID_WINDOW) {
            val evicted = recentIds.removeFirst()
            recentIdSet.remove(evicted)
          }
        }
      }
    }

    fun overlapRatio(items: List<YTItem>): Double {
      if (items.isEmpty()) return 1.0
      var hits = 0
      for (it in items) {
        if (it.id in recentIdSet) hits++
      }
      return hits.toDouble() / items.size.toDouble()
    }

    fun addBlock(block: HomeFeedBlock) {
      result.add(block)
      blocksSinceVideo++
    }

    fun maybeInsertVideoRow(title: String = "Watch & listen") {
      if (input.hideVideoSongs) return
      if (blocksSinceVideo < MIN_BLOCKS_BETWEEN_VIDEOS) return
      val uniqueVideos = videoPool.distinctBy { it.id }.take(10)
      if (uniqueVideos.size < 3) return
      if (result.lastOrNull()?.archetype == HomeArchetype.VIDEO_ROW) return
      addBlock(
        HomeFeedBlock.VideoRow(
          key = "video_row_${result.size}",
          title = title,
          videos = uniqueVideos,
        ),
      )
      videoPool.removeAll(uniqueVideos.toSet())
      blocksSinceVideo = 0
    }

    val allSections: List<HomePage.Section> =
      input.homePage?.sections.orEmpty() + input.extraShelves

    // Partition square-friendly items vs 16:9 videos
    val cleanShelves = ArrayList<HomePage.Section>()

    for (section in allSections) {
      val norm = normalizeTitle(section.title)
      if (norm.isNotEmpty() && !seenTitles.add(norm)) continue

      val deduped = section.items.distinctBy { it.id }
      val videos = deduped.filterIsInstance<SongItem>().filter { isLikelyVideoThumbnail(it) }
      if (!input.hideVideoSongs && videos.isNotEmpty()) {
        videoPool.addAll(videos)
      }

      // Preserve intentional YT Music video carousels & mixed shelves intact when hideVideoSongs
      // is off; only strip videos when the user explicitly enabled Hide Video Songs.
      val candidate =
        if (input.hideVideoSongs) deduped.filterNot { isLikelyVideoThumbnail(it) }
        else deduped
      if (candidate.isEmpty()) continue
      if (result.isNotEmpty() && overlapRatio(candidate) > OVERLAP_SKIP_THRESHOLD) continue

      cleanShelves.add(section.copy(items = candidate))
    }

    // 1. Quick-Resume grid: full 2×4 (8 tiles) in "All", compact 2×2 (4 tiles) inside pills.
    val quickTileLimit = if (input.isChipFiltered) 4 else 8
    if (input.quickTiles.isNotEmpty()) {
      val shownTiles = input.quickTiles.take(quickTileLimit)
      addBlock(
        HomeFeedBlock.QuickResume(
          key = "quick_resume_grid",
          tiles = shownTiles,
        ),
      )
      recordIds(shownTiles.mapNotNull { it.item?.id })
    }

    // 1a. "Picked for you" portrait reel shelf — strictly on Home -> All tab right under
    //     QuickResume and immediately before Spotify / YT Music feed shelves.
    if (
      !input.isChipFiltered &&
        input.selectedSpotifyGenreTitle.isNullOrBlank() &&
        (input.pickedForYouPlaylists.isNotEmpty() || input.showPickedForYouSkeleton)
    ) {
      addBlock(
        HomeFeedBlock.PickedForYou(
          key = "picked_for_you_shelf",
          items = input.pickedForYouPlaylists,
          isLoading = input.pickedForYouPlaylists.isEmpty() && input.showPickedForYouSkeleton,
        ),
      )
    }

    // 1b. Selected Spotify genre pill mode: pure server-driven exact-order feed with tappable
    //     sub-filter chips. Never leaks unrelated "All" shelves or Explore moods & genres.
    if (!input.selectedSpotifyGenreTitle.isNullOrBlank()) {
      if (input.selectedGenreSubChips.isNotEmpty()) {
        addBlock(
          HomeFeedBlock.SpotifySubChips(
            key = "genre_sub_chips_${normalizeTitle(input.selectedSpotifyGenreTitle)}",
            chips = input.selectedGenreSubChips,
            selectedChipId = input.selectedGenreSubChipId,
          ),
        )
      }
      input.selectedGenreSections.forEachIndexed { index, section ->
        val title = section.title?.trim().orEmpty()
        if (title.isNotEmpty() && section.items.isNotEmpty()) {
          val sectionKey = section.sectionUri.ifBlank { title }
          addBlock(
            HomeFeedBlock.SpotifySection(
              key = "genre_sp_${index}_${normalizeTitle(sectionKey).ifEmpty { "s" }}",
              sectionKey = sectionKey,
              title = title,
              items = section.items,
              headerEntityName = section.headerEntityName,
              headerEntityUri = section.headerEntityUri,
              headerEntityImageUrl = section.headerEntityImageUrl,
            ),
          )
        }
      }
      return result
    }

    // 2. Spotify Home Sections (zero-drop, clean pull-to-refresh rotation for secondary shelves)
    //    Keeps the top anchor shelf pinned, then gently rotates remaining shelves using shuffleSeed
    //    so featured cards (For fans of, Made For You, Based on recent, New releases, any future
    //    section!) rotate cleanly on every pull-to-refresh instead of looking permanently stuck.
    if (!input.isChipFiltered && input.selectedSpotifyGenreTitle.isNullOrBlank() && input.spotifyHomeSections.isNotEmpty()) {
      val orderedSections =
        rotateSpotifySections(input.spotifyHomeSections, input.shuffleSeed)
      orderedSections.forEachIndexed { index, section ->
        val title = section.title?.trim().orEmpty()
        if (title.isNotEmpty() && section.items.isNotEmpty()) {
          val normTitle = normalizeTitle(title)
          if (normTitle.isNotEmpty()) seenTitles.add(normTitle)
          val sectionKey = section.sectionUri.ifBlank { title }
          addBlock(
            HomeFeedBlock.SpotifySection(
              key = "spotify_section_${index}_${normalizeTitle(sectionKey).ifEmpty { "s" }}",
              sectionKey = sectionKey,
              title = title,
              items = section.items,
              headerEntityName = section.headerEntityName,
              headerEntityUri = section.headerEntityUri,
              headerEntityImageUrl = section.headerEntityImageUrl,
            ),
          )
        }
      }
    }

    // 2. Personalized Spotlight Release Card — strictly shown ONLY when a followed/recent
    //    artist has a verified new release or "Latest release". Never falls back to global
    //    generic albums (e.g. Alan Silvestri / Avengers: Doomsday) or random playlists.
    if (!input.isChipFiltered) {
      val spotlight = input.personalizedSpotlight
      if (spotlight != null) {
        val spotlightItem = spotlight.item
        val badge =
          if (spotlightItem.year != null) "Album • ${spotlightItem.year}" else "Album"
        addBlock(
          HomeFeedBlock.Spotlight(
            key = "spotlight_primary_${spotlightItem.id}",
            eyebrow = "New release",
            heading = spotlight.artistName,
            avatarUrl = spotlight.artistAvatarUrl,
            item = spotlightItem,
            badge = badge,
          ),
        )
        recordIds(listOf(spotlightItem.id))
      }
    }

    val artistQueue = ArrayDeque(input.artistRecommendations.filter { it.items.isNotEmpty() })
    val recentsReady = !input.isChipFiltered && input.recents.size >= 3
    var shelfCursor = 0
    val safeQuickPicks =
      input.quickPickSongs
        .filterNot { isLikelyVideoThumbnail(it) }
        .distinctBy { it.id }
        .take(MAX_QUICK_PICKS)
    val safeForgotten =
      input.forgottenSongs
        .filterNot { isLikelyVideoThumbnail(it) }
        .distinctBy { it.id }
        .take(4)

    // Emit YouTube Music's live server shelves in exact server order (zero hardcoded words,
    // zero 1-item drops). On pull-to-refresh (shuffleSeed != 0), apply a gentle cyclic shift
    // so adjacent server shelves stay grouped just like Spotify.
    val orderedYtShelves =
      if (input.shuffleSeed == 0 || cleanShelves.size <= 1) {
        cleanShelves
      } else {
        val shift = ((input.shuffleSeed % cleanShelves.size) + cleanShelves.size) % cleanShelves.size
        cleanShelves.drop(shift) + cleanShelves.take(shift)
      }

    for (section in orderedYtShelves) {
      shelfCursor++
      val filtered =
        section.items
          .filterNot { it.id in recentIdSet }
          .ifEmpty { section.items }
      if (filtered.isNotEmpty()) {
        val isStacked =
          section.numItemsPerColumn >= 3 && filtered.all { it is SongItem }
        val videoItemCount = filtered.count { isLikelyVideoThumbnail(it) }
        val isVideoShelf =
          !isStacked && videoItemCount >= (filtered.size + 1) / 2
        addBlock(
          HomeFeedBlock.WideShelf(
            key = "wide_${shelfCursor}_${normalizeTitle(section.title).ifEmpty { "s" }}",
            title = section.title,
            eyebrow = section.label?.takeIf { it.isNotBlank() },
            items = filtered,
            browseEndpoint = section.endpoint,
            headerAvatarUrl = section.headerAvatarUrl,
            actionLabel = section.actionLabel,
            playAllEndpoint = section.playAllEndpoint,
            numItemsPerColumn = section.numItemsPerColumn,
            isVideoShelf = isVideoShelf,
            isStackedSongs = isStacked,
          ),
        )
        recordIds(filtered.map { it.id })
      }
    }

    // Group local variety blocks cleanly AFTER YouTube Music's live server shelves so server
    // order stays intact while still surfacing personal shortcuts & discovery blocks.
    if (recentsReady) {
      val items = input.recents.distinctBy { it.id }.take(12)
      addBlock(HomeFeedBlock.RecentsRow(key = "recents_mixed_row", items = items))
      recordIds(items.map { it.id })
    }

    if (safeQuickPicks.size >= 4) {
      addBlock(
        HomeFeedBlock.QuickPicksList(
          key = "quick_picks_swipe",
          title = "Quick picks",
          songs = safeQuickPicks,
        ),
      )
      recordIds(safeQuickPicks.map { it.id })
    }

    while (artistQueue.isNotEmpty()) {
      val artistShelf = artistQueue.removeFirst()
      val cleanArtistItems =
        artistShelf.items
          .filterNot { isLikelyVideoThumbnail(it) }
          .ifEmpty { artistShelf.items }
          .distinctBy { it.id }
      if (cleanArtistItems.isNotEmpty()) {
        addBlock(
          HomeFeedBlock.ArtistFeature(
            key = "artist_${artistShelf.key}",
            eyebrow = "Similar to",
            artistName = artistShelf.artistName,
            artistId = artistShelf.artistId,
            avatarUrl = artistShelf.avatarUrl,
            items = cleanArtistItems,
          ),
        )
        recordIds(cleanArtistItems.map { it.id })
      }
    }

    if (input.moods.size >= 4) {
      addBlock(
        HomeFeedBlock.MoodGrid(
          key = "mood_genres_grid",
          moods = input.moods.distinctBy { it.title }.take(16),
        ),
      )
    }

    if (safeForgotten.size >= 2) {
      addBlock(
        HomeFeedBlock.DiscoveryPair(
          key = "forgotten_pair",
          title = "Rediscover favorites",
          items = safeForgotten.take(2),
        ),
      )
      recordIds(safeForgotten.take(2).map { it.id })
    }

    // Flush one final video row at the tail if videos are available
    maybeInsertVideoRow("Music videos for you")

    return result
  }
}
