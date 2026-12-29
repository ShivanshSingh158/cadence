package com.music.innertube

import com.music.echo.metadata.cleaner.ApiText
import com.music.innertube.models.AccountInfo
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.Artist
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.GridRenderer
import com.music.innertube.models.MediaInfo
import com.music.innertube.models.MusicCarouselShelfRenderer
import com.music.innertube.models.MusicResponsiveListItemRenderer
import com.music.innertube.models.MusicShelfRenderer
import com.music.innertube.models.MusicTwoRowItemRenderer
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.Run
import com.music.innertube.models.SearchSuggestions
import com.music.innertube.models.SectionListRenderer
import com.music.innertube.models.SongItem
import com.music.innertube.models.TasteSignals
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_ATV
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import com.music.innertube.models.YTItem
import com.music.innertube.models.YouTubeClient
import com.music.innertube.models.YouTubeClient.Companion.WEB
import com.music.innertube.models.YouTubeClient.Companion.WEB_REMIX
import com.music.innertube.models.YouTubeClient.Companion.WEB_YOUTUBE
import com.music.innertube.models.YouTubeLocale
import com.music.innertube.models.body.BrowseBody
import com.music.innertube.models.comment.CommentResponse
import com.music.innertube.models.comment.CommentThreadRenderer
import com.music.innertube.models.extractCountText
import com.music.innertube.models.filterBlockedArtists
import com.music.innertube.models.filterDislikedSongs
import com.music.innertube.models.getContinuation
import com.music.innertube.models.getItems
import com.music.innertube.models.oddElements
import com.music.innertube.models.response.AccountMenuResponse
import com.music.innertube.models.response.BrowseResponse
import com.music.innertube.models.response.CreatePlaylistResponse
import com.music.innertube.models.response.EditPlaylistResponse
import com.music.innertube.models.response.FeedbackResponse
import com.music.innertube.models.response.GetQueueResponse
import com.music.innertube.models.response.GetSearchSuggestionsResponse
import com.music.innertube.models.response.GetTranscriptResponse
import com.music.innertube.models.response.ImageUploadResponse
import com.music.innertube.models.response.NextResponse
import com.music.innertube.models.response.PlayerResponse
import com.music.innertube.models.response.SearchResponse
import com.music.innertube.pages.AlbumPage
import com.music.innertube.pages.ArtistItemsContinuationPage
import com.music.innertube.pages.ArtistItemsPage
import com.music.innertube.pages.ArtistPage
import com.music.innertube.pages.BrowseResult
import com.music.innertube.pages.ChartsPage
import com.music.innertube.pages.ExplorePage
import com.music.innertube.pages.HistoryPage
import com.music.innertube.pages.HomePage
import com.music.innertube.pages.LibraryContinuationPage
import com.music.innertube.pages.LibraryPage
import com.music.innertube.pages.MoodAndGenres
import com.music.innertube.pages.NewReleaseAlbumPage
import com.music.innertube.pages.NextPage
import com.music.innertube.pages.NextResult
import com.music.innertube.pages.PlaylistContinuationPage
import com.music.innertube.pages.PlaylistPage
import com.music.innertube.pages.PodcastPage
import com.music.innertube.pages.RelatedPage
import com.music.innertube.pages.SearchPage
import com.music.innertube.pages.SearchRanking
import com.music.innertube.pages.SearchResult
import com.music.innertube.pages.SearchSuggestionPage
import com.music.innertube.pages.SearchSummary
import com.music.innertube.pages.SearchSummaryPage
import com.music.innertube.utils.runSuspendCatching
import io.ktor.client.call.body
import io.ktor.client.statement.bodyAsText
import java.net.Proxy
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient

/**
 * Parse useful data with [InnerTube] sending requests. Modified from
 * [ViMusic](https://github.com/vfsfitvnm/ViMusic)
 */
object YouTube {
  @Volatile var blockedArtists: Set<String> = emptySet()
  @Volatile var dislikedSongs: Set<String> = emptySet()
  private val innerTube = InnerTube()
  private val lenientJson = Json { ignoreUnknownKeys = true }
  private val PUBLISHED_FA_REGEX = Regex("""\bfa\b""")
  private const val MAX_NEXT_DEPTH = 3

  private val MOOD_KEYWORD_PATTERNS: List<Pair<String, Regex>> =
    listOf(
        "chill", "relax", "relaxing", "workout", "fitness", "focus", "study", "party", "dance",
        "club", "sleep", "sad", "heartbreak", "happy", "feel good", "energetic", "energy",
        "romance", "romantic", "commute", "drive", "driving", "dark", "deep cuts", "familiar",
        "discover", "upbeat", "peaceful", "calm", "hype", "intense", "late night",
      )
      .map { it to Regex("\\b${Regex.escape(it)}\\b") }

  private val GENRE_KEYWORD_PATTERNS: List<Pair<String, Regex>> =
    listOf(
        "pop", "rock", "hip hop", "hip-hop", "rap", "r&b", "rnb", "soul", "indie", "alternative",
        "electronic", "edm", "metal", "punk", "jazz", "blues", "country", "folk", "classical",
        "latin", "reggae", "ambient", "acoustic", "lo-fi", "lofi", "k-pop", "kpop", "j-pop",
        "jpop", "soundtrack", "trap", "house", "techno", "funk", "disco", "synthwave",
        "afrobeats", "reggaeton", "heavy metal", "hard rock", "classic rock", "folk rock",
      )
      .map { it to Regex("\\b${Regex.escape(it)}\\b") }

  /** Optional shared base OkHttpClient forwarded to [InnerTube], NewPipe, and ChannelBrowseClient. */
  var sharedOkHttpClient: OkHttpClient?
    get() = InnerTube.sharedOkHttpClient
    set(value) {
      InnerTube.sharedOkHttpClient = value
    }

  var locale: YouTubeLocale
    get() = innerTube.locale
    set(value) {
      innerTube.locale = value
    }

  var visitorData: String?
    get() = innerTube.visitorData
    set(value) {
      innerTube.visitorData = value
    }

  var dataSyncId: String?
    get() = innerTube.dataSyncId
    set(value) {
      innerTube.dataSyncId = value
    }

  var cookie: String?
    get() = innerTube.cookie
    set(value) {
      innerTube.cookie = value
    }

  var proxy: Proxy?
    get() = innerTube.proxy
    set(value) {
      innerTube.proxy = value
    }

  var proxyAuth: String?
    get() = innerTube.proxyAuth
    set(value) {
      innerTube.proxyAuth = value
    }

  var useLoginForBrowse: Boolean
    get() = innerTube.useLoginForBrowse
    set(value) {
      innerTube.useLoginForBrowse = value
    }

  var ipVersion: com.music.innertube.models.IpVersion
    get() = innerTube.ipVersion
    set(value) {
      innerTube.ipVersion = value
    }

  suspend fun refreshVisitorData(): Result<String> = visitorData().onSuccess { visitorData = it }

  fun clearGuestSession() {
    visitorData = null
    dataSyncId = null
  }

  suspend fun searchSuggestions(query: String): Result<SearchSuggestions> = runSuspendCatching {
    val response =
      innerTube.getSearchSuggestions(WEB_REMIX, query).body<GetSearchSuggestionsResponse>()
    SearchSuggestions(
      queries =
        response.contents
          ?.getOrNull(0)
          ?.searchSuggestionsSectionRenderer
          ?.contents
          ?.mapNotNull { content ->
            content.searchSuggestionRenderer?.suggestion?.runs?.joinToString(separator = "") {
              it.text
            }
          }
          .orEmpty(),
      recommendedItems =
        response.contents
          ?.getOrNull(1)
          ?.searchSuggestionsSectionRenderer
          ?.contents
          ?.mapNotNull {
            it.musicResponsiveListItemRenderer?.let { renderer ->
              SearchSuggestionPage.fromMusicResponsiveListItemRenderer(renderer)
            }
          }
          .orEmpty()
          .filterBlockedArtists()
          .filterDislikedSongs(),
    )
  }

  suspend fun searchSummary(query: String): Result<SearchSummaryPage> = runSuspendCatching {
    val response = innerTube.search(WEB_REMIX, query).body<SearchResponse>()
    val contents =
      response.contents
        ?.tabbedSearchResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        .orEmpty()

    // The card on top is not a section of its own: what it holds leads the ranked list.
    val cardItems =
      contents
        .mapNotNull { it.musicCardShelfRenderer }
        .flatMap { card ->
          listOfNotNull(SearchSummaryPage.fromMusicCardShelfRenderer(card)) +
            card.contents
              ?.mapNotNull { it.musicResponsiveListItemRenderer }
              ?.mapNotNull(SearchSummaryPage.Companion::fromMusicResponsiveListItemRenderer)
              .orEmpty()
        }

    val shelfSummaries = contents.mapNotNull { content ->
      val shelf = content.musicShelfRenderer ?: return@mapNotNull null
      SearchSummary(
        title = shelf.title?.runs?.firstOrNull()?.text ?: YouTubeConstants.DEFAULT_OTHER_RESULTS,
        items =
          shelf.contents
            ?.getItems()
            ?.mapNotNull { SearchSummaryPage.fromMusicResponsiveListItemRenderer(it) }
            ?.distinctBy { it.id }
            ?.ifEmpty { null } ?: return@mapNotNull null,
      )
    }

    val flatItems =
      contents
        .mapNotNull { it.itemSectionRenderer }
        .flatMap { it.contents.orEmpty() }
        .mapNotNull { it.musicResponsiveListItemRenderer }
        .mapNotNull { SearchSummaryPage.fromMusicResponsiveListItemRenderer(it) }

    val inOrder = (cardItems + shelfSummaries.flatMap { it.items } + flatItems).distinctBy { it.id }
    val ranked = SearchRanking.bestFirst(query, tracksBeforeVideos(inOrder))

    // By kind, the kind the search is about first: looking for a playlist, its section is not the
    // last one. A shelf YouTube gives no name is not a section either.
    val namedShelves = shelfSummaries.filter { it.title != YouTubeConstants.DEFAULT_OTHER_RESULTS }
    val shelved = namedShelves.flatMap { it.items }.map { it.id }.toSet()
    val byKind =
      ranked
        .filter { it.id !in shelved }
        .groupBy { item ->
          when (item) {
            is SongItem ->
              if (item.isPodcastEpisode) "Episodes" else if (item.isVideoSong) "Videos" else "Songs"
            is AlbumItem -> "Albums"
            is ArtistItem -> "Artists"
            is PlaylistItem -> if (item.isPodcast) "Podcasts" else "Playlists"
          }
        }
        .map { (title, items) -> SearchSummary(title = title, items = items) }

    SearchSummaryPage(summaries = namedShelves + byKind, ranked = ranked)
      .filterBlockedArtists()
      .filterDislikedSongs()
  }

  private fun comparableText(text: String): String = SearchRanking.comparable(text)

  /** YouTube often ranks a song's video first: its album track, when there is one, comes first. */
  private fun tracksBeforeVideos(items: List<YTItem>): List<YTItem> {
    val nonVideoTracksByTitle = HashMap<String, ArrayList<IndexedValue<SongItem>>>()
    val artistKeysByTrackIndex = HashMap<Int, Set<String>>()
    for ((i, item) in items.withIndex()) {
      if (item is SongItem && !item.isVideoSong) {
        val titleKey = comparableText(SearchRanking.stripDecorations(item.title))
        nonVideoTracksByTitle.getOrPut(titleKey) { ArrayList() }.add(IndexedValue(i, item))
        artistKeysByTrackIndex[i] = item.artists.mapTo(HashSet()) { comparableText(it.name) }
      }
    }
    if (nonVideoTracksByTitle.isEmpty()) return items

    val moved = HashSet<Int>()
    val result = ArrayList<YTItem>(items.size)
    for ((i, item) in items.withIndex()) {
      if (i in moved) continue
      if (item is SongItem && item.isVideoSong && !item.isPodcastEpisode) {
        val titleKey = comparableText(SearchRanking.stripDecorations(item.title))
        val candidates = nonVideoTracksByTitle[titleKey]
        if (candidates != null) {
          val videoArtists = item.artists.mapTo(HashSet()) { comparableText(it.name) }
          val match =
            candidates.firstOrNull { (trackIdx, _) ->
              trackIdx > i &&
                trackIdx !in moved &&
                artistKeysByTrackIndex[trackIdx]?.any { it in videoArtists } == true
            }
          if (match != null) {
            moved.add(match.index)
            result.add(match.value)
          }
        }
      }
      result.add(item)
    }
    return result
  }

  suspend fun search(
    query: String,
    filter: SearchFilter,
    setLogin: Boolean? = null,
  ): Result<SearchResult> = runSuspendCatching {
    val response =
      innerTube.search(WEB_REMIX, query, filter.value, setLogin = setLogin).body<SearchResponse>()
    val musicShelfRenderer =
      response.contents
        ?.tabbedSearchResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.mapNotNull { it.musicShelfRenderer }
        ?.firstOrNull()
    SearchResult(
      items =
        musicShelfRenderer
          ?.contents
          ?.getItems()
          ?.mapNotNull { SearchPage.toYTItem(it) }
          .orEmpty()
          .filterBlockedArtists()
          .filterDislikedSongs(),
      continuation = musicShelfRenderer?.continuations?.getContinuation(),
    )
  }

  suspend fun searchContinuation(continuation: String): Result<SearchResult> = runSuspendCatching {
    val response = innerTube.search(WEB_REMIX, continuation = continuation).body<SearchResponse>()
    val items =
      response.continuationContents?.musicShelfContinuation?.contents?.mapNotNull {
        SearchPage.toYTItem(it.musicResponsiveListItemRenderer)
      } ?: emptyList()
    SearchResult(
      items = items.filterBlockedArtists().filterDislikedSongs(),
      continuation =
        if (items.isEmpty()) null
        else
          response.continuationContents?.musicShelfContinuation?.continuations?.getContinuation(),
    )
  }

  suspend fun album(browseId: String, withSongs: Boolean = true): Result<AlbumPage> = runSuspendCatching {
    val response = innerTube.browse(WEB_REMIX, browseId, setLogin = true).body<BrowseResponse>()

    fun mapRuns(runs: List<Run>?): List<Run>? = runs?.map { run ->
      Run(text = ApiText.clean(run.text), navigationEndpoint = run.navigationEndpoint)
    }

    val descriptionRuns = sequence {
      // Check all tabs in twoColumnBrowseResultsRenderer
      response.contents?.twoColumnBrowseResultsRenderer?.tabs?.forEach { tab ->
        tab?.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { content ->
          content.musicDescriptionShelfRenderer?.description?.runs?.let { yield(it) }
        }
      }
      // Check all tabs in singleColumnBrowseResultsRenderer
      response.contents?.singleColumnBrowseResultsRenderer?.tabs?.forEach { tab ->
        tab.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { content ->
          content.musicDescriptionShelfRenderer?.description?.runs?.let { yield(it) }
        }
      }
      // Check headers
      response.header?.musicDetailHeaderRenderer?.description?.runs?.let { yield(it) }
      response.header?.musicImmersiveHeaderRenderer?.description?.runs?.let { yield(it) }
      response.header
        ?.musicEditablePlaylistDetailHeaderRenderer
        ?.header
        ?.musicDetailHeaderRenderer
        ?.description
        ?.runs
        ?.let { yield(it) }
      response.header
        ?.musicEditablePlaylistDetailHeaderRenderer
        ?.header
        ?.musicResponsiveHeaderRenderer
        ?.description
        ?.runs
        ?.let { yield(it) }

      // Check musicResponsiveHeaderRenderer in contents
      response.contents?.twoColumnBrowseResultsRenderer?.tabs?.forEach { tab ->
        tab?.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { content ->
          content.musicResponsiveHeaderRenderer?.description?.runs?.let { yield(it) }
        }
      }
      response.contents?.singleColumnBrowseResultsRenderer?.tabs?.forEach { tab ->
        tab.tabRenderer?.content?.sectionListRenderer?.contents?.forEach { content ->
          content.musicResponsiveHeaderRenderer?.description?.runs?.let { yield(it) }
        }
      }
    }
      .firstOrNull()
      ?.let(::mapRuns)

    val description = descriptionRuns?.joinToString(separator = "") { it.text }

    if (browseId.contains("FEmusic_library_privately_owned_release_detail")) {
      val playlistId =
        response.header
          ?.musicDetailHeaderRenderer
          ?.menu
          ?.menuRenderer
          ?.topLevelButtons
          ?.firstOrNull()
          ?.buttonRenderer
          ?.navigationEndpoint
          ?.watchPlaylistEndpoint
          ?.playlistId!!
      val albumItem =
        AlbumItem(
          browseId = browseId,
          playlistId = playlistId,
          title =
            response.header.musicDetailHeaderRenderer.title.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean)!!,
          artists =
            response.header.musicDetailHeaderRenderer.subtitle.runs
              ?.filter { it.navigationEndpoint != null }
              ?.map {
                Artist(
                  name = ApiText.clean(it.text),
                  id = it.navigationEndpoint?.browseEndpoint?.browseId,
                )
              },
          year =
            response.header.musicDetailHeaderRenderer.subtitle.runs
              ?.lastOrNull()
              ?.text
              ?.toIntOrNull(),
          thumbnail =
            response.header.musicDetailHeaderRenderer.thumbnail.croppedSquareThumbnailRenderer
              ?.thumbnail
              ?.thumbnails
              ?.lastOrNull()!!
              .url,
          explicit = false, // TODO: Extract explicit badge for albums from YouTube response
          description = description,
        )
      return@runSuspendCatching AlbumPage(
        album = albumItem,
        songs =
          response.contents
            ?.singleColumnBrowseResultsRenderer
            ?.tabs
            ?.firstOrNull()
            ?.tabRenderer
            ?.content
            ?.sectionListRenderer
            ?.contents
            ?.firstOrNull()
            ?.musicShelfRenderer
            ?.contents
            ?.getItems()
            ?.mapNotNull { AlbumPage.getSong(it, albumItem) }!!
            .toMutableList(),
        otherVersions = emptyList(),
        description = description,
        descriptionRuns = descriptionRuns,
      )
    } else {
      val playlistId =
        response.microformat?.microformatDataRenderer?.urlCanonical?.substringAfterLast('=')!!
      val albumItem =
        AlbumItem(
          browseId = browseId,
          playlistId = playlistId,
          title =
            response.contents
              ?.twoColumnBrowseResultsRenderer
              ?.tabs
              ?.firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean)!!,
          artists =
            response.contents.twoColumnBrowseResultsRenderer.tabs
              .firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveHeaderRenderer
              ?.straplineTextOne
              ?.runs
              ?.oddElements()
              ?.map {
                Artist(
                  name = ApiText.clean(it.text),
                  id = it.navigationEndpoint?.browseEndpoint?.browseId,
                )
              }!!,
          year =
            response.contents.twoColumnBrowseResultsRenderer.tabs
              .firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveHeaderRenderer
              ?.subtitle
              ?.runs
              ?.lastOrNull()
              ?.text
              ?.toIntOrNull(),
          thumbnail =
            response.contents.twoColumnBrowseResultsRenderer.tabs
              .firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveHeaderRenderer
              ?.thumbnail
              ?.musicThumbnailRenderer
              ?.thumbnail
              ?.thumbnails
              ?.lastOrNull()
              ?.url!!,
          explicit = false, // TODO: Extract explicit badge for albums from YouTube response
          description = description,
        )
      return@runSuspendCatching AlbumPage(
        album = albumItem,
        songs = if (withSongs) albumSongs(playlistId, albumItem).getOrThrow() else emptyList(),
        otherVersions =
          response.contents.twoColumnBrowseResultsRenderer.secondaryContents
            ?.sectionListRenderer
            ?.contents
            ?.find {
              it.musicCarouselShelfRenderer
                ?.header
                ?.musicCarouselShelfBasicHeaderRenderer
                ?.title
                ?.runs
                ?.any { it.text.contains("versions", ignoreCase = true) } == true
            }
            ?.musicCarouselShelfRenderer
            ?.contents
            ?.mapNotNull { it.musicTwoRowItemRenderer }
            ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
            .orEmpty(),
        releasesForYou =
          response.contents.twoColumnBrowseResultsRenderer.secondaryContents
            ?.sectionListRenderer
            ?.contents
            ?.find {
              it.musicCarouselShelfRenderer
                ?.header
                ?.musicCarouselShelfBasicHeaderRenderer
                ?.title
                ?.runs
                ?.any {
                  it.text.contains("releases", ignoreCase = true) ||
                    it.text.contains("more from", ignoreCase = true)
                } == true
            }
            ?.musicCarouselShelfRenderer
            ?.contents
            ?.mapNotNull { it.musicTwoRowItemRenderer }
            ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
            .orEmpty(),
        description = description,
        descriptionRuns = descriptionRuns,
      )
    }
  }

  suspend fun albumSongs(playlistId: String, album: AlbumItem? = null): Result<List<SongItem>> =
    runSuspendCatching {
      var response = innerTube.browse(WEB_REMIX, "VL$playlistId").body<BrowseResponse>()
      val songs =
        response.contents
          ?.twoColumnBrowseResultsRenderer
          ?.secondaryContents
          ?.sectionListRenderer
          ?.contents
          ?.firstOrNull()
          ?.musicPlaylistShelfRenderer
          ?.contents
          ?.getItems()
          ?.mapNotNull { AlbumPage.getSong(it, album) }!!
          .toMutableList()
      var continuation =
        response.contents.twoColumnBrowseResultsRenderer.secondaryContents.sectionListRenderer
          .contents
          .firstOrNull()
          ?.musicPlaylistShelfRenderer
          ?.contents
          ?.getContinuation()
      val seenContinuations = mutableSetOf<String>()
      var requestCount = 0
      val maxRequests = 50 // Prevent excessive API calls

      while (continuation != null && requestCount < maxRequests) {
        // Prevent infinite loops by tracking seen continuations
        if (continuation in seenContinuations) {
          break
        }
        seenContinuations.add(continuation)
        requestCount++

        response =
          innerTube
            .browse(
              client = WEB_REMIX,
              continuation = continuation,
            )
            .body<BrowseResponse>()
        songs +=
          response.onResponseReceivedActions
            ?.firstOrNull()
            ?.appendContinuationItemsAction
            ?.continuationItems
            ?.getItems()
            ?.mapNotNull { AlbumPage.getSong(it, album) }
            .orEmpty()
        continuation =
          response.continuationContents
            ?.musicPlaylistShelfContinuation
            ?.continuations
            ?.getContinuation()
      }
      songs
    }

  suspend fun artist(browseId: String): Result<ArtistPage> = runSuspendCatching {
    val response = innerTube.browse(WEB_REMIX, browseId).body<BrowseResponse>()

    fun mapRuns(runs: List<Run>?): List<Run>? = runs?.map { run ->
      Run(text = ApiText.clean(run.text), navigationEndpoint = run.navigationEndpoint)
    }

    val descriptionRuns =
      response.contents
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull { it.musicDescriptionShelfRenderer != null }
        ?.musicDescriptionShelfRenderer
        ?.description
        ?.runs
        ?.let(::mapRuns)
        ?: response.header?.musicImmersiveHeaderRenderer?.description?.runs?.let(::mapRuns)

    ArtistPage(
      artist =
        ArtistItem(
          id = browseId,
          title =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean)
              ?: response.header
                ?.musicVisualHeaderRenderer
                ?.title
                ?.runs
                ?.firstOrNull()
                ?.text
                ?.let(ApiText::clean)
              ?: response.header
                ?.musicHeaderRenderer
                ?.title
                ?.runs
                ?.firstOrNull()
                ?.text
                ?.let(ApiText::clean)!!,
          thumbnail =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.thumbnail
              ?.musicThumbnailRenderer
              ?.getThumbnailUrl()
              ?: response.header
                ?.musicVisualHeaderRenderer
                ?.foregroundThumbnail
                ?.musicThumbnailRenderer
                ?.getThumbnailUrl()
              ?: response.header
                ?.musicDetailHeaderRenderer
                ?.thumbnail
                ?.musicThumbnailRenderer
                ?.getThumbnailUrl(),
          channelId =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.subscriptionButton
              ?.subscribeButtonRenderer
              ?.channelId,
          playEndpoint =
            response.contents
              ?.singleColumnBrowseResultsRenderer
              ?.tabs
              ?.firstOrNull()
              ?.tabRenderer
              ?.content
              ?.sectionListRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicShelfRenderer
              ?.contents
              ?.firstOrNull()
              ?.musicResponsiveListItemRenderer
              ?.overlay
              ?.musicItemThumbnailOverlayRenderer
              ?.content
              ?.musicPlayButtonRenderer
              ?.playNavigationEndpoint
              ?.watchEndpoint,
          shuffleEndpoint =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.playButton
              ?.buttonRenderer
              ?.navigationEndpoint
              ?.watchEndpoint
              ?: response.contents
                ?.singleColumnBrowseResultsRenderer
                ?.tabs
                ?.firstOrNull()
                ?.tabRenderer
                ?.content
                ?.sectionListRenderer
                ?.contents
                ?.firstOrNull()
                ?.musicShelfRenderer
                ?.contents
                ?.firstOrNull()
                ?.musicResponsiveListItemRenderer
                ?.navigationEndpoint
                ?.watchPlaylistEndpoint,
          radioEndpoint =
            response.header
              ?.musicImmersiveHeaderRenderer
              ?.startRadioButton
              ?.buttonRenderer
              ?.navigationEndpoint
              ?.watchEndpoint,
        ),
      sections =
        response.contents
          ?.singleColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.mapNotNull(ArtistPage::fromSectionListRendererContent)!!,
      description = descriptionRuns?.joinToString(separator = "") { it.text },
      subscriberCountText =
        response.header
          ?.musicImmersiveHeaderRenderer
          ?.subscriptionButton2
          ?.subscribeButtonRenderer
          ?.subscriberCountWithSubscribeText
          .extractCountText()
          ?: response.header
            ?.musicImmersiveHeaderRenderer
            ?.subscriptionButton
            ?.subscribeButtonRenderer
            ?.longSubscriberCountText
            .extractCountText()
          ?: response.header
            ?.musicImmersiveHeaderRenderer
            ?.subscriptionButton
            ?.subscribeButtonRenderer
            ?.shortSubscriberCountText
            .extractCountText(),
      monthlyListenerCount =
        response.header?.musicImmersiveHeaderRenderer?.monthlyListenerCount.extractCountText(),
      descriptionRuns = descriptionRuns,
    )
  }

  suspend fun artistItems(endpoint: BrowseEndpoint): Result<ArtistItemsPage> = runSuspendCatching {
    val response =
      innerTube.browse(WEB_REMIX, endpoint.browseId, endpoint.params).body<BrowseResponse>()
    val sectionContent =
      response.contents
        ?.singleColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()

    val gridRenderer = sectionContent?.gridRenderer
    val musicCarouselShelfRenderer = sectionContent?.musicCarouselShelfRenderer
    val musicPlaylistShelfRenderer = sectionContent?.musicPlaylistShelfRenderer
    val musicShelfRenderer = sectionContent?.musicShelfRenderer

    when {
      gridRenderer != null -> {
        ArtistItemsPage(
          title =
            gridRenderer.header?.gridHeaderRenderer?.title?.runs?.firstOrNull()?.text.orEmpty(),
          items =
            gridRenderer.items.mapNotNull {
              it.musicTwoRowItemRenderer?.let { renderer ->
                ArtistItemsPage.fromMusicTwoRowItemRenderer(renderer)
              }
            },
          continuation = gridRenderer.continuations?.getContinuation(),
        )
      }
      musicCarouselShelfRenderer != null -> {
        ArtistItemsPage(
          title =
            musicCarouselShelfRenderer.header
              ?.musicCarouselShelfBasicHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              .orEmpty(),
          items =
            musicCarouselShelfRenderer.contents.mapNotNull { content ->
              content.musicTwoRowItemRenderer?.let { renderer ->
                ArtistItemsPage.fromMusicTwoRowItemRenderer(renderer)
              }
                ?: content.musicResponsiveListItemRenderer?.let { renderer ->
                  ArtistItemsPage.fromMusicResponsiveListItemRenderer(renderer)
                }
            },
          continuation = null,
        )
      }
      musicShelfRenderer != null -> {
        ArtistItemsPage(
          title =
            musicShelfRenderer.title?.runs?.firstOrNull()?.text
              ?: response.header?.musicHeaderRenderer?.title?.runs?.firstOrNull()?.text
              ?: "",
          items =
            musicShelfRenderer.contents?.getItems()?.mapNotNull {
              ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
            } ?: emptyList(),
          continuation = musicShelfRenderer.continuations?.getContinuation(),
        )
      }
      else -> {
        ArtistItemsPage(
          title =
            response.header
              ?.musicHeaderRenderer
              ?.title
              ?.runs
              ?.firstOrNull()
              ?.text
              ?.let(ApiText::clean) ?: "",
          items =
            musicPlaylistShelfRenderer?.contents?.getItems()?.mapNotNull {
              ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
            } ?: emptyList(),
          continuation = musicPlaylistShelfRenderer?.contents?.getContinuation(),
        )
      }
    }
  }

  suspend fun artistItemsContinuation(continuation: String): Result<ArtistItemsContinuationPage> =
    runSuspendCatching {
      val response = innerTube.browse(WEB_REMIX, continuation = continuation).body<BrowseResponse>()

      when {
        response.continuationContents?.gridContinuation != null -> {
          val gridContinuation = response.continuationContents.gridContinuation
          val items =
            gridContinuation.items.mapNotNull {
              it.musicTwoRowItemRenderer?.let { renderer ->
                ArtistItemsPage.fromMusicTwoRowItemRenderer(renderer)
              }
            }
          ArtistItemsContinuationPage(
            items = items,
            continuation =
              if (items.isEmpty()) null else gridContinuation.continuations?.getContinuation(),
          )
        }
        response.continuationContents?.musicPlaylistShelfContinuation != null -> {
          val musicPlaylistShelfContinuation =
            response.continuationContents.musicPlaylistShelfContinuation
          val items =
            musicPlaylistShelfContinuation.contents.getItems().mapNotNull {
              ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
            }
          ArtistItemsContinuationPage(
            items = items,
            continuation =
              if (items.isEmpty()) null
              else musicPlaylistShelfContinuation.continuations?.getContinuation(),
          )
        }
        else -> {
          val continuationItems =
            response.onResponseReceivedActions
              ?.firstOrNull()
              ?.appendContinuationItemsAction
              ?.continuationItems
          val items =
            continuationItems?.getItems()?.mapNotNull {
              ArtistItemsPage.fromMusicResponsiveListItemRenderer(it)
            } ?: emptyList()
          ArtistItemsContinuationPage(
            items = items,
            continuation = if (items.isEmpty()) null else continuationItems?.getContinuation(),
          )
        }
      }
    }

  suspend fun playlist(playlistId: String): Result<PlaylistPage> = runSuspendCatching {
    val response =
      innerTube
        .browse(client = WEB_REMIX, browseId = "VL$playlistId", setLogin = true)
        .body<BrowseResponse>()
    val base =
      response.contents
        ?.twoColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
    val header =
      base?.musicResponsiveHeaderRenderer
        ?: base?.musicEditablePlaylistDetailHeaderRenderer?.header?.musicResponsiveHeaderRenderer

    // Podcast shows answer VL browses without a header, or as a plain playlist of every
    // upload (clips included, in upload-list order). Their own MPSP page has the show's
    // details and only its episodes, newest first.
    // Auto-playlists like RDPN ("New Episodes") and SE ("Episodes for Later") return
    // musicMultiRowListItemRenderer entries instead of musicResponsiveListItemRenderer.
    val isEpisodeAutoPlaylist = playlistId == "RDPN" || playlistId == "SE"
    val secondaryFirstSection =
      response.contents
        ?.twoColumnBrowseResultsRenderer
        ?.secondaryContents
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
    val rawShelfContents =
      secondaryFirstSection?.musicPlaylistShelfRenderer?.contents
        ?: secondaryFirstSection?.musicShelfRenderer?.contents
        ?: emptyList()
    val multiRowEpisodes =
      rawShelfContents.mapNotNull { content ->
        content.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it, null) }
      }
    val vlItems =
      secondaryFirstSection
        ?.let {
          it.musicPlaylistShelfRenderer?.contents?.getItems()
            ?: it.musicShelfRenderer?.contents?.getItems()
        }
        .orEmpty()
    // Unavailable uploads carry no type, so only typed items decide.
    val isPodcastPlaylist =
      !isEpisodeAutoPlaylist &&
        vlItems
          .mapNotNull { it.musicVideoType }
          .let { types ->
            types.isNotEmpty() && types.all { it == MUSIC_VIDEO_TYPE_PODCAST_EPISODE }
          }
    if (!isEpisodeAutoPlaylist && (header == null || isPodcastPlaylist)) {
      podcast(playlistId)
        .getOrNull()
        ?.takeIf { it.songs.isNotEmpty() }
        ?.let {
          return@runSuspendCatching it
        }
    }

    val editable = base?.musicEditablePlaylistDetailHeaderRenderer != null
    val secondarySectionList =
      response.contents?.twoColumnBrowseResultsRenderer?.secondaryContents?.sectionListRenderer

    var related = secondarySectionList?.contents?.let { parseRelatedItems(it.drop(1)) }

    if (related.isNullOrEmpty()) {
      secondarySectionList?.continuations?.getContinuation()?.let { continuationToken ->
        val continuationResponse =
          innerTube
            .browse(client = WEB_REMIX, continuation = continuationToken, setLogin = true)
            .body<BrowseResponse>()

        continuationResponse.continuationContents?.sectionListContinuation?.contents?.let {
          val parsed = parseRelatedItems(it)
          if (parsed.isNotEmpty()) {
            related = parsed
          }
        }
      }
    }

    val resolvedTitle =
      header?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean)?.takeIf { it.isNotBlank() }
        ?: when (playlistId) {
          "RDPN" -> "New Episodes"
          "SE" -> "Episodes for Later"
          else -> ""
        }
    val parsedSongs =
      vlItems
        .mapNotNull { PlaylistPage.fromMusicResponsiveListItemRenderer(it) }
        .ifEmpty { multiRowEpisodes }
    PlaylistPage(
      playlist =
        PlaylistItem(
          id = playlistId,
          title = resolvedTitle,
          author =
            header?.straplineTextOne?.runs?.firstOrNull()?.let {
              Artist(
                name = ApiText.clean(it.text),
                id = it.navigationEndpoint?.browseEndpoint?.browseId,
              )
            },
          songCountText = header?.secondSubtitle?.runs?.firstOrNull()?.text,
          thumbnail =
            header?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()?.url
              ?: "",
          playEndpoint = null,
          shuffleEndpoint =
            header
              ?.buttons
              ?.lastOrNull()
              ?.menuRenderer
              ?.items
              ?.firstOrNull()
              ?.menuNavigationItemRenderer
              ?.navigationEndpoint
              ?.watchPlaylistEndpoint,
          radioEndpoint =
            header
              ?.buttons
              ?.getOrNull(2)
              ?.menuRenderer
              ?.items
              ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
              ?.menuNavigationItemRenderer
              ?.navigationEndpoint
              ?.watchPlaylistEndpoint,
          isEditable = editable,
        ),
      songs = parsedSongs,
      songsContinuation =
        response.contents
          ?.twoColumnBrowseResultsRenderer
          ?.secondaryContents
          ?.sectionListRenderer
          ?.contents
          ?.firstOrNull()
          ?.let { content ->
            content.musicPlaylistShelfRenderer?.contents?.getContinuation()
              ?: content.musicPlaylistShelfRenderer?.continuations?.getContinuation()
              ?: content.musicShelfRenderer?.contents?.getContinuation()
              ?: content.musicShelfRenderer?.continuations?.getContinuation()
          },
      continuation =
        response.contents
          ?.twoColumnBrowseResultsRenderer
          ?.secondaryContents
          ?.sectionListRenderer
          ?.continuations
          ?.getContinuation(),
      related = related?.ifEmpty { null },
    )
  }

  /** A podcast show page; [showId] is the show's playlist id (without the `MPSP` prefix). */
  suspend fun podcast(showId: String): Result<PlaylistPage> = runSuspendCatching {
    val response =
      innerTube
        .browse(
          client = WEB_REMIX,
          browseId = PodcastPage.showBrowseId(showId),
          setLogin = true,
        )
        .body<BrowseResponse>()
    val header =
      response.contents
        ?.twoColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
        ?.musicResponsiveHeaderRenderer
    val shelf =
      response.contents
        ?.twoColumnBrowseResultsRenderer
        ?.secondaryContents
        ?.sectionListRenderer
        ?.contents
        ?.firstOrNull()
        ?.musicShelfRenderer
    val title = header?.title?.runs?.firstOrNull()?.text?.let(ApiText::clean) ?: ""
    val show = Artist(name = title, id = PodcastPage.showBrowseId(showId))
    PlaylistPage(
      playlist =
        PlaylistItem(
          id = showId,
          title = title,
          author =
            header?.straplineTextOne?.runs?.firstOrNull()?.let {
              Artist(
                name = ApiText.clean(it.text),
                id = it.navigationEndpoint?.browseEndpoint?.browseId,
              )
            },
          songCountText =
            header?.secondSubtitle?.runs
              ?.mapNotNull { it.text?.trim()?.takeIf(String::isNotEmpty) }
              ?.firstOrNull { text ->
                text.contains("episode", ignoreCase = true) ||
                  text.contains("video", ignoreCase = true) ||
                  text.contains("track", ignoreCase = true) ||
                  text.contains("song", ignoreCase = true)
              }
              ?: header?.secondSubtitle?.runs?.firstOrNull()?.text,
          thumbnail =
            header?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails?.lastOrNull()?.url,
          playEndpoint = null,
          shuffleEndpoint = null,
          radioEndpoint = null,
          isPodcast = true,
        ),
      songs =
        shelf?.contents.orEmpty().mapNotNull { content ->
          content.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it, show) }
        },
      songsContinuation = shelf?.continuations?.getContinuation(),
      continuation = null,
    )
  }

  private fun parseRelatedItems(contents: List<SectionListRenderer.Content>): List<YTItem> {
    return contents
      .mapNotNull { content ->
        content.musicCarouselShelfRenderer?.let { renderer ->
          renderer.contents
            .mapNotNull { it.musicTwoRowItemRenderer }
            .mapNotNull { RelatedPage.fromMusicTwoRowItemRenderer(it) }
        }
          ?: content.musicShelfRenderer?.let { renderer ->
            renderer.contents?.getItems()?.mapNotNull {
              SearchSummaryPage.fromMusicResponsiveListItemRenderer(it)
            }
          }
      }
      .flatten()
  }

  suspend fun playlistContinuation(continuation: String): Result<PlaylistContinuationPage> =
    runSuspendCatching {
      val response =
        innerTube
          .browse(client = WEB_REMIX, continuation = continuation, setLogin = true)
          .body<BrowseResponse>()

      val mainContents: List<MusicShelfRenderer.Content> = emptyList()

      val shelfContents: List<MusicShelfRenderer.Content> =
        response.continuationContents?.musicPlaylistShelfContinuation?.contents ?: emptyList()

      val appendedContents: List<MusicShelfRenderer.Content> =
        response.onResponseReceivedActions
          ?.firstOrNull()
          ?.appendContinuationItemsAction
          ?.continuationItems
          .orEmpty()

      // Podcast show pages continue with a plain shelf of episode rows.
      val episodeContents: List<MusicShelfRenderer.Content> =
        response.continuationContents?.musicShelfContinuation?.contents ?: emptyList()

      val allContents = mainContents + shelfContents + appendedContents + episodeContents

      val songs = allContents.mapNotNull { content: MusicShelfRenderer.Content ->
        content.musicResponsiveListItemRenderer?.let {
          PlaylistPage.fromMusicResponsiveListItemRenderer(it)
        } ?: content.musicMultiRowListItemRenderer?.let { PodcastPage.episode(it) }
      }

      val nextContinuation =
        if (songs.isEmpty()) null
        else {
          response.continuationContents
            ?.musicPlaylistShelfContinuation
            ?.continuations
            ?.getContinuation()
            ?: response.continuationContents
              ?.musicShelfContinuation
              ?.continuations
              ?.getContinuation()
            ?: response.onResponseReceivedActions
              ?.firstOrNull()
              ?.appendContinuationItemsAction
              ?.continuationItems
              ?.getContinuation()
        }

      PlaylistContinuationPage(songs = songs, continuation = nextContinuation)
    }

  suspend fun home(
    continuation: String? = null,
    browseId: String = "FEmusic_home",
    params: String? = null,
  ): Result<HomePage> = runSuspendCatching {
    if (continuation != null) {
      return@runSuspendCatching homeContinuation(continuation).getOrThrow()
    }

    val response =
      innerTube.browse(WEB_REMIX, browseId = browseId, params = params).body<BrowseResponse>()
    val continuation =
      response.contents
        ?.singleColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
        ?.continuations
        ?.getContinuation()
    val sectionListRender =
      response.contents
        ?.singleColumnBrowseResultsRenderer
        ?.tabs
        ?.firstOrNull()
        ?.tabRenderer
        ?.content
        ?.sectionListRenderer
    val sections =
      sectionListRender
        ?.contents
        .orEmpty()
        .mapNotNull { content ->
          content.musicCarouselShelfRenderer?.let {
            HomePage.Section.fromMusicCarouselShelfRenderer(it)
          } ?: content.musicCardShelfRenderer?.let {
            HomePage.Section.fromMusicCardShelfRenderer(it)
          } ?: content.musicShelfRenderer?.let {
            HomePage.Section.fromMusicShelfRenderer(it)
          } ?: content.gridRenderer?.let {
            HomePage.Section.fromGridRenderer(it)
          } ?: content.itemSectionRenderer?.let {
            HomePage.Section.fromItemSectionRenderer(it)
          }
        }
        .filterNot { it.isStationListenTogether }
        .filterNot { it.title.contains("concert", ignoreCase = true) }
        .toMutableList()
    val chips =
      sectionListRender?.header?.chipCloudRenderer?.chips?.mapNotNull {
        HomePage.Chip.fromChipCloudChipRenderer(it)
      }
    HomePage(chips, sections, continuation).filterBlockedArtists().filterDislikedSongs()
  }

  private suspend fun homeContinuation(continuation: String): Result<HomePage> = runSuspendCatching {
    val response = innerTube.browse(WEB_REMIX, continuation = continuation).body<BrowseResponse>()
    val continuation =
      response.continuationContents?.sectionListContinuation?.continuations?.getContinuation()
    HomePage(
      null,
      response.continuationContents
        ?.sectionListContinuation
        ?.contents
        ?.mapNotNull { content ->
          content.musicCarouselShelfRenderer?.let {
            HomePage.Section.fromMusicCarouselShelfRenderer(it)
          } ?: content.musicCardShelfRenderer?.let {
            HomePage.Section.fromMusicCardShelfRenderer(it)
          } ?: content.musicShelfRenderer?.let {
            HomePage.Section.fromMusicShelfRenderer(it)
          } ?: content.gridRenderer?.let {
            HomePage.Section.fromGridRenderer(it)
          } ?: content.itemSectionRenderer?.let {
            HomePage.Section.fromItemSectionRenderer(it)
          }
        }
        ?.filterNot { it.isStationListenTogether }
        ?.filterNot { it.title.contains("concert", ignoreCase = true) }
        .orEmpty(),
      continuation,
    )
  }

  suspend fun explore(): Result<ExplorePage> = runSuspendCatching {
    val response = innerTube.browse(WEB_REMIX, browseId = "FEmusic_explore").body<BrowseResponse>()
    ExplorePage(
      newReleaseAlbums =
        response.contents
          ?.singleColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.find {
            it.musicCarouselShelfRenderer
              ?.header
              ?.musicCarouselShelfBasicHeaderRenderer
              ?.moreContentButton
              ?.buttonRenderer
              ?.navigationEndpoint
              ?.browseEndpoint
              ?.browseId == "FEmusic_new_releases_albums"
          }
          ?.musicCarouselShelfRenderer
          ?.contents
          ?.mapNotNull { it.musicTwoRowItemRenderer }
          ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
          .orEmpty(),
      moodAndGenres =
        response.contents
          ?.singleColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.find {
            it.musicCarouselShelfRenderer
              ?.header
              ?.musicCarouselShelfBasicHeaderRenderer
              ?.moreContentButton
              ?.buttonRenderer
              ?.navigationEndpoint
              ?.browseEndpoint
              ?.browseId == "FEmusic_moods_and_genres"
          }
          ?.musicCarouselShelfRenderer
          ?.contents
          ?.mapNotNull { it.musicNavigationButtonRenderer }
          ?.mapNotNull(MoodAndGenres.Companion::fromMusicNavigationButtonRenderer)
          .orEmpty(),
    )
  }

  suspend fun newReleaseAlbums(): Result<List<AlbumItem>> = runSuspendCatching {
    val response =
      innerTube.browse(WEB_REMIX, browseId = "FEmusic_new_releases_albums").body<BrowseResponse>()
    response.contents
      ?.singleColumnBrowseResultsRenderer
      ?.tabs
      ?.firstOrNull()
      ?.tabRenderer
      ?.content
      ?.sectionListRenderer
      ?.contents
      ?.firstOrNull()
      ?.gridRenderer
      ?.items
      ?.mapNotNull { it.musicTwoRowItemRenderer }
      ?.mapNotNull(NewReleaseAlbumPage::fromMusicTwoRowItemRenderer)
      .orEmpty()
  }

  suspend fun moodAndGenres(): Result<List<MoodAndGenres>> = runSuspendCatching {
    val response =
      innerTube.browse(WEB_REMIX, browseId = "FEmusic_moods_and_genres").body<BrowseResponse>()
    response.contents
      ?.singleColumnBrowseResultsRenderer
      ?.tabs
      ?.firstOrNull()
      ?.tabRenderer
      ?.content
      ?.sectionListRenderer
      ?.contents!!
      .mapNotNull(MoodAndGenres.Companion::fromSectionListRendererContent)
  }

  suspend fun browse(browseId: String, params: String?): Result<BrowseResult> = runSuspendCatching {
    val requiresAuth =
      browseId == "RDPN" ||
        browseId == "SE" ||
        browseId.startsWith("VL") ||
        browseId.startsWith("MPSP") ||
        browseId.startsWith("FE")
    val response =
      innerTube
        .browse(WEB_REMIX, browseId = browseId, params = params, setLogin = requiresAuth)
        .body<BrowseResponse>()
    BrowseResult.fromBrowseResponse(response)
  }

  suspend fun library(browseId: String, tabIndex: Int = 0): Result<LibraryPage> {
    return runSuspendCatching {
      val response =
        innerTube
          .browse(client = WEB_REMIX, browseId = browseId, setLogin = true)
          .body<BrowseResponse>()

      val tabs = response.contents?.singleColumnBrowseResultsRenderer?.tabs
      val contents =
        if (tabs != null && tabIndex in tabs.indices) {
          tabs[tabIndex].tabRenderer.content?.sectionListRenderer?.contents?.firstOrNull()
        } else {
          null
        }

      when {
        contents?.gridRenderer != null -> {
          val gridItems = contents.gridRenderer.items
          val twoRowItems = gridItems.mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
          val parsedItems = twoRowItems.mapNotNull { LibraryPage.fromMusicTwoRowItemRenderer(it) }
          LibraryPage(
            items = parsedItems,
            continuation = contents.gridRenderer.continuations?.getContinuation(),
          )
        }
        else -> { // contents?.musicShelfRenderer != null
          val shelfContents = contents?.musicShelfRenderer?.contents
          if (shelfContents == null) {
            return@runSuspendCatching LibraryPage(items = emptyList(), continuation = null)
          }
          val listItemRenderers =
            shelfContents.mapNotNull(MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
          val parsedItems =
            listItemRenderers.mapNotNull { renderer ->
              LibraryPage.fromMusicResponsiveListItemRenderer(renderer)
            }
          LibraryPage(
            items = parsedItems,
            continuation = contents.musicShelfRenderer.continuations?.getContinuation(),
          )
        }
      }
    }
  }

  suspend fun libraryContinuation(continuation: String) = runSuspendCatching {
    val response =
      innerTube
        .browse(client = WEB_REMIX, continuation = continuation, setLogin = true)
        .body<BrowseResponse>()

    val contents = response.continuationContents

    when {
      contents?.gridContinuation != null -> {
        LibraryContinuationPage(
          items =
            contents.gridContinuation.items
              .mapNotNull(GridRenderer.Item::musicTwoRowItemRenderer)
              .mapNotNull { LibraryPage.fromMusicTwoRowItemRenderer(it) },
          continuation = contents.gridContinuation.continuations?.getContinuation(),
        )
      }
      else -> { // contents?.musicShelfContinuation != null
        LibraryContinuationPage(
          items =
            contents
              ?.musicShelfContinuation
              ?.contents!!
              .mapNotNull(MusicShelfRenderer.Content::musicResponsiveListItemRenderer)
              .mapNotNull { LibraryPage.fromMusicResponsiveListItemRenderer(it) },
          continuation = contents.musicShelfContinuation.continuations?.getContinuation(),
        )
      }
    }
  }

  suspend fun libraryRecentActivity(): Result<LibraryPage> = runSuspendCatching {
    val continuation = LibraryFilter.FILTER_RECENT_ACTIVITY.value

    val response =
      innerTube
        .browse(client = WEB_REMIX, continuation = continuation, setLogin = true)
        .body<BrowseResponse>()

    val gridItems =
      response.continuationContents
        ?.sectionListContinuation
        ?.contents
        ?.firstOrNull()
        ?.gridRenderer
        ?.items

    if (gridItems == null) {
      return@runSuspendCatching LibraryPage(items = emptyList(), continuation = null)
    }

    val items =
      gridItems
        .mapNotNull {
          it.musicTwoRowItemRenderer?.let { renderer ->
            LibraryPage.fromMusicTwoRowItemRenderer(renderer)
          }
        }
        .toMutableList()

    /*
     * We need to fetch the artist page when accessing the library because it allows to have
     * a proper playEndpoint, which is needed to correctly report the playing indicator in
     * the home page.
     *
     * Despite this, we need to use the old thumbnail because it's the proper format for a
     * square picture, which is what we need.
     */
    val artistIndices = items.indices.filter { items[it] is ArtistItem }
    if (artistIndices.isNotEmpty()) {
      val semaphore = Semaphore(4)
      val fetched = coroutineScope {
        artistIndices
          .map { idx ->
            val original = items[idx] as ArtistItem
            async {
              semaphore.withPermit {
                idx to artist(original.id).getOrNull()?.artist?.copy(thumbnail = original.thumbnail)
              }
            }
          }
          .awaitAll()
      }
      for ((idx, updated) in fetched) {
        if (updated != null) items[idx] = updated
      }
    }

    LibraryPage(items = items, continuation = null)
  }

  /**
   * YouTube Music charts. [country] is an ISO code such as "IT", or [ChartsPage.WORLDWIDE]; null
   * lets YouTube pick from the request locale.
   */
  suspend fun getChartsPage(
    country: String? = null,
    continuation: String? = null,
  ): Result<ChartsPage> = runSuspendCatching {
    val response =
      innerTube
        .browse(
          client = WEB_REMIX,
          browseId = "FEmusic_charts",
          continuation = continuation,
          formData =
            country
              ?.takeIf { continuation == null && it.isNotBlank() }
              ?.let { BrowseBody.FormData(listOf(it.uppercase())) },
        )
        .body<BrowseResponse>()
    ChartsPage.fromBrowseResponse(response)
  }

  suspend fun musicHistory() = runSuspendCatching {
    val response =
      innerTube
        .browse(client = WEB_REMIX, browseId = "FEmusic_history", setLogin = true)
        .body<BrowseResponse>()

    HistoryPage(
      sections =
        response.contents
          ?.singleColumnBrowseResultsRenderer
          ?.tabs
          ?.firstOrNull()
          ?.tabRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.mapNotNull {
            it.musicShelfRenderer?.let { musicShelfRenderer ->
              HistoryPage.fromMusicShelfRenderer(musicShelfRenderer)
            }
          },
    )
  }

  suspend fun likeVideo(videoId: String, like: Boolean) = runSuspendCatching {
    if (like) innerTube.likeVideo(WEB_REMIX, videoId) else innerTube.unlikeVideo(WEB_REMIX, videoId)
  }

  suspend fun likePlaylist(playlistId: String, like: Boolean) = runSuspendCatching {
    if (like) innerTube.likePlaylist(WEB_REMIX, playlistId)
    else innerTube.unlikePlaylist(WEB_REMIX, playlistId)
  }

  suspend fun subscribeChannel(channelId: String, subscribe: Boolean) = runSuspendCatching {
    try {
      if (subscribe) innerTube.subscribeChannel(WEB_YOUTUBE, channelId)
      else innerTube.unsubscribeChannel(WEB_YOUTUBE, channelId)
    } catch (e: io.ktor.client.plugins.ClientRequestException) {
      if (e.response.status.value == 400) {
        if (subscribe) innerTube.subscribeChannel(WEB_REMIX, channelId)
        else innerTube.unsubscribeChannel(WEB_REMIX, channelId)
      } else {
        throw e
      }
    }
  }

  /**
   * Fetches official podcast shows (`MPSP...` / `PL...`) saved to the signed-in YouTube Music
   * library (`FEmusic_library_podcasts` with fallback scan of `FEmusic_liked_playlists`).
   */
  suspend fun subscribedPodcastShows(): Result<List<PlaylistItem>> = runSuspendCatching {
    val collected = LinkedHashMap<String, PlaylistItem>()
    var authFailure: Exception? = null

    try {
      val resp =
        innerTube
          .browse(client = WEB_REMIX, browseId = "FEmusic_library_podcasts", setLogin = true)
      val raw = resp.bodyAsText()
      if (classifyAuthState(resp.status.value, raw, !cookie.isNullOrBlank()) == YouTubeAuthState.SESSION_EXPIRED) {
        throw IllegalStateException("SESSION_EXPIRED")
      }
      val response = lenientJson.decodeFromString(BrowseResponse.serializer(), raw)
      BrowseResult.fromBrowseResponse(response).items.flatMap { it.items }.forEach { item ->
        if (item is PlaylistItem && item.id.isNotBlank()) {
          val normalizedId = item.id.removePrefix("MPSP").removePrefix("VL")
          collected.putIfAbsent(normalizedId, item.copy(id = normalizedId, isPodcast = true))
        }
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: io.ktor.client.plugins.ClientRequestException) {
      if (e.response.status.value == 401 || e.response.status.value == 403) {
        throw e
      }
      authFailure = e
    } catch (e: CancellationException) {
      throw e
    } catch (e: IllegalStateException) {
      if (e.message == "SESSION_EXPIRED") throw e
      authFailure = e
    } catch (e: Exception) {
      authFailure = e
    }

    if (collected.isEmpty()) {
      val libPage = library("FEmusic_liked_playlists").getOrNull()
      libPage?.items.orEmpty().forEach { item ->
        if (item is PlaylistItem && item.isPodcast && item.id.isNotBlank()) {
          val normalizedId = item.id.removePrefix("MPSP").removePrefix("VL")
          collected.putIfAbsent(normalizedId, item.copy(id = normalizedId, isPodcast = true))
        }
      }
      if (collected.isEmpty() && libPage == null && authFailure != null) {
        throw authFailure!!
      }
    }

    collected.values.toList()
  }

  enum class YouTubeAuthState {
    OK,
    SIGNED_OUT,
    SESSION_EXPIRED,
    SYNC_DEGRADED,
  }

  data class SubscriptionFeedResult(
    val items: List<SongItem> = emptyList(),
    val authState: YouTubeAuthState = YouTubeAuthState.OK,
    val httpStatus: Int? = null,
    val pagesFetched: Int = 0,
    val continuationToken: String? = null,
  )

  data class ChannelsFeedResult(
    val channels: List<ArtistItem> = emptyList(),
    val authState: YouTubeAuthState = YouTubeAuthState.OK,
    val httpStatus: Int? = null,
    val continuationToken: String? = null,
  )

  fun classifyAuthState(
    httpStatus: Int?,
    bodySnippet: String? = null,
    cookiePresent: Boolean = !cookie.isNullOrBlank(),
  ): YouTubeAuthState {
    if (!cookiePresent) return YouTubeAuthState.SIGNED_OUT
    if (httpStatus == 401 || httpStatus == 403) return YouTubeAuthState.SESSION_EXPIRED
    val snippet = bodySnippet.orEmpty()
    if (
      snippet.contains("LOGIN_REQUIRED", ignoreCase = true) ||
      snippet.contains("\"status\":\"UNAUTHENTICATED\"", ignoreCase = true) ||
      snippet.contains("sign in to confirm", ignoreCase = true)
    ) {
      return YouTubeAuthState.SESSION_EXPIRED
    }
    if (httpStatus != null && httpStatus >= 400) return YouTubeAuthState.SYNC_DEGRADED
    return YouTubeAuthState.OK
  }

  private fun parseDurationTextSeconds(raw: String?): Int? {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty() || !clean.contains(":")) return null
    val parts = clean.split(":").map { it.trim().toIntOrNull() ?: return null }
    return when (parts.size) {
      2 -> parts[0] * 60 + parts[1]
      3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
      else -> null
    }
  }

  fun parseChannelsFeedJson(
    rawJson: String,
    maxChannels: Int = 200,
    existing: LinkedHashMap<String, ArtistItem> = LinkedHashMap(),
  ): Pair<List<ArtistItem>, String?> {
    fun kotlinx.serialization.json.JsonElement.asObj() = this as? kotlinx.serialization.json.JsonObject
    fun kotlinx.serialization.json.JsonElement.asArr() = this as? kotlinx.serialization.json.JsonArray
    fun kotlinx.serialization.json.JsonElement.str(): String? =
      (this as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
    fun readText(el: kotlinx.serialization.json.JsonElement?): String? {
      val obj = el?.asObj() ?: return el?.str()
      obj["simpleText"]?.str()?.takeIf { it.isNotBlank() }?.let { return it }
      obj["runs"]?.asArr()?.joinToString("") { run -> run.asObj()?.get("text")?.str().orEmpty() }
        ?.takeIf { it.isNotBlank() }?.let { return it }
      return null
    }
    fun normalizeThumb(url: String?): String? =
      url?.trim()?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("//")) "https:$it" else it }

    var nextContinuation: String? = null
    fun walk(node: kotlinx.serialization.json.JsonElement?) {
      if (node == null || existing.size >= maxChannels) return
      when (node) {
        is kotlinx.serialization.json.JsonArray -> node.forEach(::walk)
        is kotlinx.serialization.json.JsonObject -> {
          val ch = node["channelRenderer"]?.asObj()
          if (ch != null) {
            val cid = ch["channelId"]?.str()?.trim().orEmpty()
            val name = readText(ch["title"])?.trim().orEmpty()
            val thumb =
              ch["thumbnail"]?.asObj()?.get("thumbnails")?.asArr()
                ?.lastOrNull()?.asObj()?.get("url")?.str()
                ?.let(::normalizeThumb)
            if (cid.startsWith("UC") && name.isNotBlank() && !existing.containsKey(cid)) {
              existing[cid] =
                ArtistItem(
                  id = cid,
                  title = ApiText.clean(name),
                  thumbnail = thumb,
                  channelId = cid,
                  shuffleEndpoint = null,
                  radioEndpoint = null,
                )
            }
          }
          val contEndpoint = node["continuationCommand"]?.asObj()
          if (nextContinuation == null && contEndpoint != null) {
            contEndpoint["token"]?.str()?.takeIf { it.isNotBlank() }?.let { nextContinuation = it }
          }
          val nextCont = node["nextContinuationData"]?.asObj()
          if (nextContinuation == null && nextCont != null) {
            nextCont["continuation"]?.str()?.takeIf { it.isNotBlank() }?.let { nextContinuation = it }
          }
          node.values.forEach(::walk)
        }
        else -> Unit
      }
    }
    walk(lenientJson.parseToJsonElement(rawJson))
    return existing.values.toList() to nextContinuation
  }

  /**
   * Parses YouTube `FEsubscriptions` / `FEhistory` JSON (`videoRenderer`, `richItemRenderer`,
   * and modern `lockupViewModel`), excluding Shorts/live placeholders below [minDurationSec].
   */
  fun parseSubscriptionFeedJson(
    rawJson: String,
    minDurationSec: Int = 360,
    maxItems: Int = 40,
    existing: LinkedHashMap<String, SongItem> = LinkedHashMap(),
  ): Pair<List<SongItem>, String?> {
    fun kotlinx.serialization.json.JsonElement.asObj() = this as? kotlinx.serialization.json.JsonObject
    fun kotlinx.serialization.json.JsonElement.asArr() = this as? kotlinx.serialization.json.JsonArray
    fun kotlinx.serialization.json.JsonElement.str(): String? =
      (this as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content
    fun readText(el: kotlinx.serialization.json.JsonElement?): String? {
      val obj = el?.asObj() ?: return el?.str()
      obj["content"]?.str()?.takeIf { it.isNotBlank() }?.let { return it }
      obj["simpleText"]?.str()?.takeIf { it.isNotBlank() }?.let { return it }
      obj["runs"]?.asArr()?.joinToString("") { run -> run.asObj()?.get("text")?.str().orEmpty() }
        ?.takeIf { it.isNotBlank() }?.let { return it }
      return null
    }
    fun normalizeThumb(url: String?): String? =
      url?.trim()?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("//")) "https:$it" else it }

    var nextContinuation: String? = null
    fun addItem(
      videoId: String,
      title: String,
      channelName: String,
      channelId: String?,
      durationSec: Int?,
      publishedText: String?,
      thumbUrl: String?,
      setVideoId: String? = null,
    ) {
      val cleanId = videoId.trim()
      if (cleanId.length < 6 || existing.containsKey(cleanId) || existing.size >= maxItems) return
      if (durationSec != null && durationSec in 0 until minDurationSec) return
      if (title.isBlank()) return
      existing[cleanId] =
        SongItem(
          id = cleanId,
          title = ApiText.clean(title.trim()),
          artists =
            listOfNotNull(
              channelName.trim().takeIf { it.isNotBlank() }?.let {
                Artist(name = ApiText.clean(it), id = channelId?.takeIf { cid -> cid.startsWith("UC") })
              },
            ),
          thumbnail = thumbUrl?.takeIf { it.isNotBlank() } ?: "https://i.ytimg.com/vi/$cleanId/hqdefault.jpg",
          duration = durationSec?.takeIf { it > 0 },
          setVideoId = setVideoId?.takeIf { it.isNotBlank() },
          publishedText = publishedText?.takeIf { it.isNotBlank() },
          explicit = false,
          musicVideoType = MUSIC_VIDEO_TYPE_PODCAST_EPISODE,
        )
    }

    fun looksLikePublishedDate(text: String): Boolean {
      val low = text.lowercase()
      return low.contains("ago") ||
        low.contains("today") ||
        low.contains("yesterday") ||
        low.contains("पहले") ||
        low.contains("आज") ||
        low.contains("कल") ||
        PUBLISHED_FA_REGEX.containsMatchIn(low) ||
        low.contains("hace ") ||
        low.contains("il y a ") ||
        low.contains("vor ")
    }

    fun findChannelId(el: kotlinx.serialization.json.JsonElement?): String? {
      if (el == null) return null
      return when (el) {
        is kotlinx.serialization.json.JsonArray -> el.firstNotNullOfOrNull(::findChannelId)
        is kotlinx.serialization.json.JsonObject -> {
          val direct = el["browseEndpoint"]?.asObj()?.get("browseId")?.str()
          if (!direct.isNullOrBlank() && direct.startsWith("UC")) return direct
          el.values.firstNotNullOfOrNull(::findChannelId)
        }
        else -> null
      }
    }

    fun walk(node: kotlinx.serialization.json.JsonElement?) {
      if (node == null || (existing.size >= maxItems && nextContinuation != null)) return
      when (node) {
        is kotlinx.serialization.json.JsonArray -> node.forEach(::walk)
        is kotlinx.serialization.json.JsonObject -> {
          if (existing.size < maxItems) {
          val pvr = node["playlistVideoRenderer"]?.asObj()
          if (pvr != null) {
            val vid = pvr["videoId"]?.str().orEmpty()
            val setVid = pvr["setVideoId"]?.str()?.takeIf { it.isNotBlank() }
            val title = readText(pvr["title"]).orEmpty()
            val ownerRuns = pvr["shortBylineText"]?.asObj()?.get("runs")?.asArr()
            val firstOwner = ownerRuns?.firstOrNull()?.asObj()
            val channelName = firstOwner?.get("text")?.str().orEmpty()
            val channelId =
              firstOwner?.get("navigationEndpoint")?.asObj()
                ?.get("browseEndpoint")?.asObj()
                ?.get("browseId")?.str()
            val durText = readText(pvr["lengthText"])
            val durationSec =
              parseDurationTextSeconds(durText)
                ?: pvr["lengthSeconds"]?.str()?.toIntOrNull()?.takeIf { it > 0 }
            val published =
              pvr["videoInfo"]?.asObj()?.get("runs")?.asArr()
                ?.mapNotNull { it.asObj()?.get("text")?.str() }
                ?.firstOrNull { looksLikePublishedDate(it) }
            val thumb =
              pvr["thumbnail"]?.asObj()?.get("thumbnails")?.asArr()
                ?.lastOrNull()?.asObj()?.get("url")?.str()
                ?.let(::normalizeThumb)
            val isUpcomingOrLive =
              pvr["upcomingEventData"] != null ||
                durText.equals("LIVE", ignoreCase = true)
            if (!isUpcomingOrLive && durationSec != null && durationSec >= minDurationSec) {
              addItem(vid, title, channelName, channelId, durationSec, published, thumb, setVideoId = setVid)
            }
          }

          val vr = node["videoRenderer"]?.asObj()
          if (vr != null) {
            val vid = vr["videoId"]?.str().orEmpty()
            val title = readText(vr["title"]).orEmpty()
            val ownerRuns = vr["ownerText"]?.asObj()?.get("runs")?.asArr()
              ?: vr["longBylineText"]?.asObj()?.get("runs")?.asArr()
            val firstOwner = ownerRuns?.firstOrNull()?.asObj()
            val channelName = firstOwner?.get("text")?.str().orEmpty()
            val channelId =
              firstOwner?.get("navigationEndpoint")?.asObj()
                ?.get("browseEndpoint")?.asObj()
                ?.get("browseId")?.str()
            val durText = readText(vr["lengthText"])
            val durationSec = parseDurationTextSeconds(durText)
            val published = readText(vr["publishedTimeText"])
            val thumb =
              vr["thumbnail"]?.asObj()?.get("thumbnails")?.asArr()
                ?.lastOrNull()?.asObj()?.get("url")?.str()
                ?.let(::normalizeThumb)
            val isUpcomingOrLive =
              vr["upcomingEventData"] != null ||
                durText.equals("LIVE", ignoreCase = true)
            if (!isUpcomingOrLive && durationSec != null && durationSec >= minDurationSec) {
              addItem(vid, title, channelName, channelId, durationSec, published, thumb)
            }
          }

          val lockup = node["lockupViewModel"]?.asObj()
          if (lockup != null) {
            val cType = lockup["contentType"]?.str().orEmpty()
            val vid = lockup["contentId"]?.str().orEmpty()
            if ((cType.isEmpty() || cType.contains("VIDEO")) && vid.isNotBlank()) {
              val meta = lockup["metadata"]?.asObj()?.get("lockupMetadataViewModel")?.asObj()
              val title = readText(meta?.get("title")).orEmpty()
              val rows =
                meta?.get("metadata")?.asObj()?.get("contentMetadataViewModel")?.asObj()
                  ?.get("metadataRows")?.asArr().orEmpty()
              val firstRowParts = rows.firstOrNull()?.asObj()?.get("metadataParts")?.asArr().orEmpty()
              val channelName = readText(firstRowParts.firstOrNull()?.asObj()?.get("text")).orEmpty()
              val channelId =
                findChannelId(meta?.get("image"))
                  ?: findChannelId(rows.firstOrNull())
                  ?: findChannelId(lockup["metadata"])
              val secondRowParts = rows.getOrNull(1)?.asObj()?.get("metadataParts")?.asArr().orEmpty()
              val published =
                secondRowParts.mapNotNull { readText(it.asObj()?.get("text")) }
                  .firstOrNull { looksLikePublishedDate(it) }
              var durText: String? = null
              fun findDuration(el: kotlinx.serialization.json.JsonElement?) {
                if (durText != null || el == null) return
                when (el) {
                  is kotlinx.serialization.json.JsonArray -> el.forEach(::findDuration)
                  is kotlinx.serialization.json.JsonObject -> {
                    el["thumbnailBadgeViewModel"]?.asObj()?.get("text")?.str()?.takeIf { it.contains(":") }
                      ?.let { durText = it; return }
                    el.values.forEach(::findDuration)
                  }
                  else -> Unit
                }
              }
              findDuration(lockup["contentImage"])
              val durationSec = parseDurationTextSeconds(durText)
              val thumb =
                lockup["contentImage"]?.asObj()?.get("thumbnailViewModel")?.asObj()
                  ?.get("image")?.asObj()?.get("sources")?.asArr()
                  ?.lastOrNull()?.asObj()?.get("url")?.str()
                  ?.let(::normalizeThumb)
              if (durationSec != null && durationSec >= minDurationSec) {
                addItem(vid, title, channelName, channelId, durationSec, published, thumb)
              }
            }
          }

          val cvr = node["compactVideoRenderer"]?.asObj()
          if (cvr != null) {
            val vid = cvr["videoId"]?.str().orEmpty()
            val title = readText(cvr["title"]).orEmpty()
            val ownerRuns = cvr["shortBylineText"]?.asObj()?.get("runs")?.asArr()
              ?: cvr["longBylineText"]?.asObj()?.get("runs")?.asArr()
            val firstOwner = ownerRuns?.firstOrNull()?.asObj()
            val channelName = firstOwner?.get("text")?.str().orEmpty()
            val channelId =
              firstOwner?.get("navigationEndpoint")?.asObj()
                ?.get("browseEndpoint")?.asObj()
                ?.get("browseId")?.str()
                ?: findChannelId(cvr["shortBylineText"])
            val durText = readText(cvr["lengthText"])
            val durationSec = parseDurationTextSeconds(durText)
            val published = readText(cvr["publishedTimeText"])
            val thumb =
              cvr["thumbnail"]?.asObj()?.get("thumbnails")?.asArr()
                ?.lastOrNull()?.asObj()?.get("url")?.str()
                ?.let(::normalizeThumb)
            val isUpcomingOrLive =
              cvr["upcomingEventData"] != null ||
                durText.equals("LIVE", ignoreCase = true)
            if (!isUpcomingOrLive && durationSec != null && durationSec >= minDurationSec) {
              addItem(vid, title, channelName, channelId, durationSec, published, thumb)
            }
          }
          }

          val contEndpoint = node["continuationCommand"]?.asObj()
          if (nextContinuation == null && contEndpoint != null) {
            contEndpoint["token"]?.str()?.takeIf { it.isNotBlank() }?.let { nextContinuation = it }
          }
          node.values.forEach(::walk)
        }
        else -> Unit
      }
    }
    walk(lenientJson.parseToJsonElement(rawJson))
    return existing.values.toList() to nextContinuation
  }

  /**
   * Fetches real `UC...` channels the signed-in YouTube account is subscribed to via authenticated
   * `WEB_YOUTUBE` `FEchannels` (`https://www.youtube.com/youtubei/v1/browse`).
   */
  suspend fun subscribedChannels(maxChannels: Int = 200): Result<List<ArtistItem>> =
    subscribedChannelsWithAuth(maxChannels).map { it.channels }

  suspend fun subscribedChannelsWithAuth(maxChannels: Int = 200): Result<ChannelsFeedResult> = runSuspendCatching {
    if (cookie.isNullOrBlank()) {
      return@runSuspendCatching ChannelsFeedResult(authState = YouTubeAuthState.SIGNED_OUT)
    }
    val collected = LinkedHashMap<String, ArtistItem>()
    val firstResp =
      try {
        innerTube.browse(client = WEB_YOUTUBE, browseId = "FEchannels", setLogin = true)
      } catch (e: io.ktor.client.plugins.ClientRequestException) {
        val code = e.response.status.value
        val state = classifyAuthState(code, cookiePresent = true)
        return@runSuspendCatching ChannelsFeedResult(authState = state, httpStatus = code)
      }
    val firstRaw = firstResp.bodyAsText()
    val firstAuth = classifyAuthState(firstResp.status.value, firstRaw, cookiePresent = true)
    if (firstAuth == YouTubeAuthState.SESSION_EXPIRED) {
      return@runSuspendCatching ChannelsFeedResult(authState = firstAuth, httpStatus = firstResp.status.value)
    }
    var (_, nextContinuation) = parseChannelsFeedJson(firstRaw, maxChannels, collected)

    var pages = 0
    val seenTokens = HashSet<String>()
    while (nextContinuation != null && collected.size < maxChannels && pages < 4) {
      val token = nextContinuation ?: break
      if (!seenTokens.add(token)) break
      nextContinuation = null
      pages += 1
      val contResp =
        try {
          innerTube.browse(client = WEB_YOUTUBE, continuation = token, setLogin = true)
        } catch (e: io.ktor.client.plugins.ClientRequestException) {
          val code = e.response.status.value
          if (code == 401 || code == 403) {
            return@runSuspendCatching ChannelsFeedResult(
              channels = collected.values.toList(),
              authState = YouTubeAuthState.SESSION_EXPIRED,
              httpStatus = code,
            )
          }
          break
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          break
        }
      val raw = contResp.bodyAsText()
      if (classifyAuthState(contResp.status.value, raw, true) == YouTubeAuthState.SESSION_EXPIRED) {
        return@runSuspendCatching ChannelsFeedResult(
          channels = collected.values.toList(),
          authState = YouTubeAuthState.SESSION_EXPIRED,
          httpStatus = contResp.status.value,
        )
      }
      nextContinuation = parseChannelsFeedJson(raw, maxChannels, collected).second
    }

    ChannelsFeedResult(
      channels = collected.values.toList(),
      authState = YouTubeAuthState.OK,
      httpStatus = firstResp.status.value,
      continuationToken = nextContinuation,
    )
  }

  /**
   * Fetches chronological long-form uploads (`>= 6 min`) from the signed-in Gmail YouTube
   * `FEsubscriptions` feed via authenticated `WEB_YOUTUBE`.
   */
  suspend fun subscriptionFeed(
    maxItems: Int = 40,
    maxPages: Int = 3,
    minDurationSec: Int = 360,
  ): Result<SubscriptionFeedResult> = runSuspendCatching {
    if (cookie.isNullOrBlank()) {
      return@runSuspendCatching SubscriptionFeedResult(authState = YouTubeAuthState.SIGNED_OUT)
    }
    val collected = LinkedHashMap<String, SongItem>()
    val firstResp =
      try {
        innerTube.browse(client = WEB_YOUTUBE, browseId = "FEsubscriptions", setLogin = true)
      } catch (e: io.ktor.client.plugins.ClientRequestException) {
        val code = e.response.status.value
        val state = classifyAuthState(code, cookiePresent = true)
        return@runSuspendCatching SubscriptionFeedResult(authState = state, httpStatus = code)
      }
    val firstRaw = firstResp.bodyAsText()
    val firstAuth = classifyAuthState(firstResp.status.value, firstRaw, cookiePresent = true)
    if (firstAuth == YouTubeAuthState.SESSION_EXPIRED) {
      return@runSuspendCatching SubscriptionFeedResult(authState = firstAuth, httpStatus = firstResp.status.value)
    }
    var (_, nextContinuation) = parseSubscriptionFeedJson(firstRaw, minDurationSec, maxItems, collected)
    var pages = 1
    val seenTokens = HashSet<String>()
    while (nextContinuation != null && collected.size < maxItems && pages < maxPages) {
      val token = nextContinuation ?: break
      if (!seenTokens.add(token)) break
      nextContinuation = null
      val contResp =
        try {
          innerTube.browse(client = WEB_YOUTUBE, continuation = token, setLogin = true)
        } catch (e: io.ktor.client.plugins.ClientRequestException) {
          val code = e.response.status.value
          if (code == 401 || code == 403) {
            return@runSuspendCatching SubscriptionFeedResult(
              items = collected.values.toList(),
              authState = YouTubeAuthState.SESSION_EXPIRED,
              httpStatus = code,
              pagesFetched = pages,
            )
          }
          break
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          break
        }
      val raw = contResp.bodyAsText()
      if (classifyAuthState(contResp.status.value, raw, true) == YouTubeAuthState.SESSION_EXPIRED) {
        return@runSuspendCatching SubscriptionFeedResult(
          items = collected.values.toList(),
          authState = YouTubeAuthState.SESSION_EXPIRED,
          httpStatus = contResp.status.value,
          pagesFetched = pages,
        )
      }
      nextContinuation = parseSubscriptionFeedJson(raw, minDurationSec, maxItems, collected).second
      pages += 1
    }

    SubscriptionFeedResult(
      items = collected.values.toList(),
      authState = YouTubeAuthState.OK,
      httpStatus = firstResp.status.value,
      pagesFetched = pages,
      continuationToken = nextContinuation,
    )
  }

  /** Fetches ONE next page of `FEsubscriptions` using [continuationToken] for endless scroll. */
  suspend fun subscriptionFeedPage(
    continuationToken: String,
    maxItems: Int = 25,
    minDurationSec: Int = 360,
  ): Result<SubscriptionFeedResult> = runSuspendCatching {
    if (cookie.isNullOrBlank()) {
      return@runSuspendCatching SubscriptionFeedResult(authState = YouTubeAuthState.SIGNED_OUT)
    }
    val collected = LinkedHashMap<String, SongItem>()
    val resp =
      try {
        innerTube.browse(client = WEB_YOUTUBE, continuation = continuationToken, setLogin = true)
      } catch (e: io.ktor.client.plugins.ClientRequestException) {
        val code = e.response.status.value
        return@runSuspendCatching SubscriptionFeedResult(
          authState = classifyAuthState(code, cookiePresent = true),
          httpStatus = code,
        )
      }
    val raw = resp.bodyAsText()
    val auth = classifyAuthState(resp.status.value, raw, cookiePresent = true)
    if (auth == YouTubeAuthState.SESSION_EXPIRED) {
      return@runSuspendCatching SubscriptionFeedResult(authState = auth, httpStatus = resp.status.value)
    }
    val (_, nextCont) = parseSubscriptionFeedJson(raw, minDurationSec, maxItems, collected)
    SubscriptionFeedResult(
      items = collected.values.toList(),
      authState = YouTubeAuthState.OK,
      httpStatus = resp.status.value,
      pagesFetched = 1,
      continuationToken = nextCont,
    )
  }

  /**
   * Fetches lightweight related long-form videos via InnerTube `WEB_YOUTUBE` `/next`
   * (reuses warm HTTP/2 connection pool; avoids heavy watch-page HTML & player JS scrapes).
   */
  suspend fun relatedWatchVideos(
    videoId: String,
    maxItems: Int = 12,
    minDurationSec: Int = 300,
  ): Result<List<SongItem>> = runSuspendCatching {
    if (videoId.isBlank()) return@runSuspendCatching emptyList()
    val resp =
      innerTube.next(
        client = WEB_YOUTUBE,
        videoId = videoId,
        playlistId = null,
        playlistSetVideoId = null,
        index = null,
        params = null,
      )
    val raw = resp.bodyAsText()
    parseSubscriptionFeedJson(
      rawJson = raw,
      minDurationSec = minDurationSec,
      maxItems = maxItems + 1,
    ).first.filter { it.id != videoId }.take(maxItems)
  }

  /** Optional read-only long-form watch history seeds (`FEhistory`) via `WEB_YOUTUBE`. */
  suspend fun recentWatchSeeds(
    maxItems: Int = 10,
    minDurationSec: Int = 300,
  ): Result<List<SongItem>> = runSuspendCatching {
    if (cookie.isNullOrBlank()) return@runSuspendCatching emptyList()
    val resp = innerTube.browse(client = WEB_YOUTUBE, browseId = "FEhistory", setLogin = true)
    val raw = resp.bodyAsText()
    if (classifyAuthState(resp.status.value, raw, true) == YouTubeAuthState.SESSION_EXPIRED) {
      return@runSuspendCatching emptyList()
    }
    parseSubscriptionFeedJson(raw, minDurationSec = minDurationSec, maxItems = maxItems).first
  }

  /** Fetches the user's real YouTube Watch Later (`VLWL`) long-form items via `WEB_YOUTUBE` (paginated). */
  suspend fun watchLaterVideos(
    maxItems: Int = 150,
    maxPages: Int = 4,
    minDurationSec: Int = 360,
  ): Result<SubscriptionFeedResult> = runSuspendCatching {
    if (cookie.isNullOrBlank()) {
      return@runSuspendCatching SubscriptionFeedResult(authState = YouTubeAuthState.SIGNED_OUT)
    }
    val collected = LinkedHashMap<String, SongItem>()
    val firstResp =
      try {
        innerTube.browse(client = WEB_YOUTUBE, browseId = "VLWL", setLogin = true)
      } catch (e: io.ktor.client.plugins.ClientRequestException) {
        val code = e.response.status.value
        return@runSuspendCatching SubscriptionFeedResult(
          authState = classifyAuthState(code, cookiePresent = true),
          httpStatus = code,
        )
      }
    val firstRaw = firstResp.bodyAsText()
    val firstAuth = classifyAuthState(firstResp.status.value, firstRaw, cookiePresent = true)
    if (firstAuth == YouTubeAuthState.SESSION_EXPIRED) {
      return@runSuspendCatching SubscriptionFeedResult(authState = firstAuth, httpStatus = firstResp.status.value)
    }
    var (_, nextCont) = parseSubscriptionFeedJson(firstRaw, minDurationSec, maxItems, collected)
    var pages = 1
    val seenTokens = HashSet<String>()
    while (nextCont != null && collected.size < maxItems && pages < maxPages) {
      val token = nextCont ?: break
      if (!seenTokens.add(token)) break
      nextCont = null
      val contResp =
        try {
          innerTube.browse(client = WEB_YOUTUBE, continuation = token, setLogin = true)
        } catch (e: io.ktor.client.plugins.ClientRequestException) {
          val code = e.response.status.value
          if (code == 401 || code == 403) {
            return@runSuspendCatching SubscriptionFeedResult(
              items = collected.values.toList(),
              authState = YouTubeAuthState.SESSION_EXPIRED,
              httpStatus = code,
              pagesFetched = pages,
            )
          }
          break
        } catch (e: CancellationException) {
          throw e
        } catch (_: Exception) {
          break
        }
      val contRaw = contResp.bodyAsText()
      if (classifyAuthState(contResp.status.value, contRaw, true) == YouTubeAuthState.SESSION_EXPIRED) {
        return@runSuspendCatching SubscriptionFeedResult(
          items = collected.values.toList(),
          authState = YouTubeAuthState.SESSION_EXPIRED,
          httpStatus = contResp.status.value,
          pagesFetched = pages,
        )
      }
      nextCont = parseSubscriptionFeedJson(contRaw, minDurationSec, maxItems, collected).second
      pages += 1
    }
    SubscriptionFeedResult(
      items = collected.values.toList(),
      authState = YouTubeAuthState.OK,
      httpStatus = firstResp.status.value,
      pagesFetched = pages,
      continuationToken = nextCont,
    )
  }

  /**
   * Adds a video/episode to the signed-in user's YouTube Watch Later (`WL`) playlist.
   * Returns the server-assigned `setVideoId` when present so future removals can delete it reliably.
   */
  suspend fun addToWatchLater(videoId: String): Result<String?> = runSuspendCatching {
    require(!cookie.isNullOrBlank()) { "Signed out" }
    require(videoId.isNotBlank()) { "Blank videoId" }
    val resp = innerTube.addToPlaylist(WEB_YOUTUBE, playlistId = "WL", videoId = videoId)
    val raw = resp.bodyAsText()
    runCatching {
      val parsed =
        lenientJson.decodeFromString(
          com.music.innertube.models.response.AddItemYouTubePlaylistResponse.serializer(),
          raw,
        )
      parsed.playlistEditResults
        .firstOrNull { it.playlistEditVideoAddedResultData.videoId == videoId }
        ?.playlistEditVideoAddedResultData
        ?.setVideoId
        ?.takeIf { it.isNotBlank() }
    }.getOrNull()
  }

  /** Removes a video/episode from the signed-in user's YouTube Watch Later (`WL`) playlist. */
  suspend fun removeFromWatchLater(videoId: String, setVideoId: String?): Result<Unit> = runSuspendCatching {
    require(!cookie.isNullOrBlank()) { "Signed out" }
    require(videoId.isNotBlank()) { "Blank videoId" }
    require(!setVideoId.isNullOrBlank()) { "Missing setVideoId for Watch Later removal" }
    innerTube.removeFromPlaylist(WEB_YOUTUBE, playlistId = "WL", videoId = videoId, setVideoId = setVideoId)
  }

  suspend fun getChannelId(browseId: String): String {
    artist(browseId).onSuccess {
      return it.artist.channelId ?: ""
    }
    return ""
  }

  suspend fun addToPlaylist(playlistId: String, videoId: String) = runSuspendCatching {
    innerTube.addToPlaylist(WEB_REMIX, playlistId, videoId)
  }

  suspend fun addPlaylistToPlaylist(playlistId: String, addPlaylistId: String) = runSuspendCatching {
    innerTube.addPlaylistToPlaylist(WEB_REMIX, playlistId, addPlaylistId)
  }

  suspend fun removeFromPlaylist(playlistId: String, videoId: String, setVideoId: String) =
    runSuspendCatching {
      innerTube.removeFromPlaylist(WEB_REMIX, playlistId, videoId, setVideoId)
    }

  suspend fun moveSongPlaylist(
    playlistId: String,
    setVideoId: String,
    successorSetVideoId: String?,
  ) = runSuspendCatching {
    innerTube.moveSongPlaylist(WEB_REMIX, playlistId, setVideoId, successorSetVideoId)
  }

  suspend fun createPlaylistSuspend(title: String): String =
    innerTube.createPlaylist(WEB_REMIX, title).body<CreatePlaylistResponse>().playlistId

  @Deprecated(
    message = "Blocking call — prefer createPlaylistSuspend() from coroutines.",
    replaceWith = ReplaceWith("createPlaylistSuspend(title)"),
  )
  fun createPlaylist(title: String) = runBlocking {
    createPlaylistSuspend(title)
  }

  suspend fun renamePlaylist(playlistId: String, name: String) = runSuspendCatching {
    innerTube.renamePlaylist(WEB_REMIX, playlistId, name)
  }

  suspend fun uploadCustomThumbnailLink(playlistId: String, image: ByteArray) = runSuspendCatching {
    val uploadUrl =
      innerTube.getUploadCustomThumbnailLink(WEB_REMIX, image.size).headers["x-guploader-uploadid"]
    val blobReq = innerTube.uploadCustomThumbnail(WEB_REMIX, uploadUrl!!, image)
    val blobId =
      lenientJson.decodeFromString<ImageUploadResponse>(blobReq.bodyAsText()).encryptedBlobId
    innerTube
      .setThumbnailPlaylist(WEB_REMIX, playlistId, blobId)
      .body<EditPlaylistResponse>()
      .newHeader
      ?.musicEditablePlaylistDetailHeaderRenderer
      ?.header
      ?.musicResponsiveHeaderRenderer
      ?.thumbnail
      ?.musicThumbnailRenderer
      ?.getThumbnailUrl()
  }

  suspend fun removeThumbnailPlaylist(playlistId: String) = runSuspendCatching {
    innerTube
      .removeThumbnailPlaylist(WEB_REMIX, playlistId)
      .body<EditPlaylistResponse>()
      .newHeader
      ?.musicEditablePlaylistDetailHeaderRenderer
      ?.header
      ?.musicResponsiveHeaderRenderer
      ?.thumbnail
      ?.musicThumbnailRenderer
      ?.getThumbnailUrl()
  }

  suspend fun deletePlaylist(playlistId: String) = runSuspendCatching {
    innerTube.deletePlaylist(WEB_REMIX, playlistId)
  }

  suspend fun player(
    videoId: String,
    playlistId: String? = null,
    client: YouTubeClient,
    signatureTimestamp: Int? = null,
    poToken: String? = null,
  ): Result<PlayerResponse> = runSuspendCatching {
    innerTube
      .player(client, videoId, playlistId, signatureTimestamp, poToken)
      .body<PlayerResponse>()
  }

  /** A client playback nonce, which ties together the reports about one playback. */
  fun newPlaybackNonce(): String =
    (1..16)
      .map {
        "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-_"[
          Random.Default.nextInt(0, 64)]
      }
      .joinToString("")

  /** Tells YouTube how far a playback got, which is what it shows as an episode's progress. */
  suspend fun reportWatchtime(
    watchtimeUrl: String,
    cpn: String,
    startSeconds: Double,
    positionSeconds: Double,
    lengthSeconds: Double,
    elapsedSeconds: Double,
    paused: Boolean,
  ): Result<Int> = runSuspendCatching {
    innerTube
      .reportWatchtime(
        url = watchtimeUrl.replace("https://s.youtube.com", "https://music.youtube.com"),
        cpn = cpn,
        startSeconds = startSeconds,
        positionSeconds = positionSeconds,
        lengthSeconds = lengthSeconds,
        elapsedSeconds = elapsedSeconds,
        state = if (paused) "paused" else "playing",
      )
      .status
      .value
  }

  suspend fun registerPlayback(
    playlistId: String? = null,
    playbackTracking: String,
    cpn: String = newPlaybackNonce(),
  ) = runSuspendCatching {
    val playbackUrl =
      playbackTracking.replace(
        "https://s.youtube.com",
        "https://music.youtube.com",
      )

    innerTube.registerPlayback(url = playbackUrl, playlistId = playlistId, cpn = cpn)
  }

  suspend fun next(endpoint: WatchEndpoint, continuation: String? = null): Result<NextResult> =
    nextInternal(endpoint = endpoint, continuation = continuation, depth = 0, seen = emptySet())

  private suspend fun nextInternal(
    endpoint: WatchEndpoint,
    continuation: String? = null,
    depth: Int,
    seen: Set<String>,
  ): Result<NextResult> =
    runSuspendCatching {
      val endpointKey =
        "${endpoint.videoId}|${endpoint.playlistId}|${endpoint.params}|$continuation"
      val nextSeen = seen + endpointKey
      val response =
        innerTube
          .next(
            WEB_REMIX,
            endpoint.videoId,
            endpoint.playlistId,
            endpoint.playlistSetVideoId,
            endpoint.index,
            endpoint.params,
            continuation,
          )
          .body<NextResponse>()
      val playlistPanelRenderer =
        response.continuationContents?.playlistPanelContinuation
          ?: response.contents.singleColumnMusicWatchNextResultsRenderer
            ?.tabbedRenderer
            ?.watchNextTabbedResultsRenderer
            ?.tabs
            ?.get(0)
            ?.tabRenderer
            ?.content
            ?.musicQueueRenderer
            ?.content
            ?.playlistPanelRenderer!!
      val title =
        response.contents.singleColumnMusicWatchNextResultsRenderer
          ?.tabbedRenderer
          ?.watchNextTabbedResultsRenderer
          ?.tabs
          ?.get(0)
          ?.tabRenderer
          ?.content
          ?.musicQueueRenderer
          ?.header
          ?.musicQueueHeaderRenderer
          ?.subtitle
          ?.runs
          ?.firstOrNull()
          ?.text
      val items =
        playlistPanelRenderer.contents.mapNotNull { content ->
          content.playlistPanelVideoRenderer?.let(NextPage::fromPlaylistPanelVideoRenderer)?.let {
            it to content.playlistPanelVideoRenderer.selected
          }
        }
      val songs = items.map { it.first }
      val currentIndex = items.indexOfFirst { it.second }.takeIf { it != -1 }

      // load automix items with depth + cycle guard to prevent infinite recursion
      if (depth < MAX_NEXT_DEPTH) {
        playlistPanelRenderer.contents
          .lastOrNull()
          ?.automixPreviewVideoRenderer
          ?.content
          ?.automixPlaylistVideoRenderer
          ?.navigationEndpoint
          ?.watchPlaylistEndpoint
          ?.let { watchPlaylistEndpoint ->
            val automixKey =
              "${watchPlaylistEndpoint.videoId}|${watchPlaylistEndpoint.playlistId}|${watchPlaylistEndpoint.params}|null"
            if (automixKey !in nextSeen) {
              return@runSuspendCatching nextInternal(
                  endpoint = watchPlaylistEndpoint,
                  continuation = null,
                  depth = depth + 1,
                  seen = nextSeen,
                )
                .getOrThrow()
                .let { result ->
                  result.copy(
                    title = title,
                    items = (songs + result.items).filterBlockedArtists().filterDislikedSongs(),
                    lyricsEndpoint =
                      response.contents.singleColumnMusicWatchNextResultsRenderer
                        ?.tabbedRenderer
                        ?.watchNextTabbedResultsRenderer
                        ?.tabs
                        ?.getOrNull(1)
                        ?.tabRenderer
                        ?.endpoint
                        ?.browseEndpoint,
                    relatedEndpoint =
                      response.contents.singleColumnMusicWatchNextResultsRenderer
                        ?.tabbedRenderer
                        ?.watchNextTabbedResultsRenderer
                        ?.tabs
                        ?.getOrNull(2)
                        ?.tabRenderer
                        ?.endpoint
                        ?.browseEndpoint,
                    currentIndex = currentIndex,
                    endpoint = watchPlaylistEndpoint,
                  )
                }
            }
          }
      }
      NextResult(
        title = title,
        items = songs.filterBlockedArtists().filterDislikedSongs(),
        currentIndex = currentIndex,
        lyricsEndpoint =
          response.contents.singleColumnMusicWatchNextResultsRenderer
            ?.tabbedRenderer
            ?.watchNextTabbedResultsRenderer
            ?.tabs
            ?.getOrNull(1)
            ?.tabRenderer
            ?.endpoint
            ?.browseEndpoint,
        relatedEndpoint =
          response.contents.singleColumnMusicWatchNextResultsRenderer
            ?.tabbedRenderer
            ?.watchNextTabbedResultsRenderer
            ?.tabs
            ?.getOrNull(2)
            ?.tabRenderer
            ?.endpoint
            ?.browseEndpoint,
        continuation = playlistPanelRenderer.continuations?.getContinuation(),
        endpoint = endpoint,
      )
    }

  suspend fun fetchTasteSignals(videoId: String): Result<TasteSignals> = runSuspendCatching {
    val response =
      innerTube
        .next(
          WEB_REMIX,
          videoId = videoId,
          playlistId = null,
          playlistSetVideoId = null,
          index = null,
          params = null,
        )
        .body<NextResponse>()
    parseTasteSignals(videoId, response)
  }

  fun parseTasteSignals(videoId: String, response: NextResponse): TasteSignals {
    val extractedStrings = mutableListOf<String>()

    val tabs =
      response.contents.singleColumnMusicWatchNextResultsRenderer
        ?.tabbedRenderer
        ?.watchNextTabbedResultsRenderer
        ?.tabs
        .orEmpty()

    for (tab in tabs) {
      val content = tab.tabRenderer.content ?: continue

      // Chips from SectionListRenderer header
      content.sectionListRenderer?.header?.chipCloudRenderer?.chips?.forEach { chip ->
        chip.chipCloudChipRenderer.text?.runs?.forEach { run ->
          if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
        }
      }

      // Shelf titles and items
      content.sectionListRenderer?.contents?.forEach { c ->
        c.musicShelfRenderer?.title?.runs?.forEach { run ->
          if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
        }
        c.musicShelfRenderer?.contents?.forEach { shelfContent ->
          shelfContent.musicResponsiveListItemRenderer?.flexColumns?.forEach { flexCol ->
            flexCol.musicResponsiveListItemFlexColumnRenderer.text?.runs?.forEach { run ->
              if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
            }
          }
        }
        c.musicCarouselShelfRenderer
          ?.header
          ?.musicCarouselShelfBasicHeaderRenderer
          ?.title
          ?.runs
          ?.forEach { run ->
            if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
          }
      }

      // Subtitle runs from Queue header
      content.musicQueueRenderer?.header?.musicQueueHeaderRenderer?.subtitle?.runs?.forEach { run ->
        if (run.text.isNotBlank()) extractedStrings.add(run.text.trim())
      }
    }

    val genres = mutableListOf<String>()
    val moodTags = mutableListOf<String>()

    for (raw in extractedStrings) {
      val lower = raw.lowercase()
      var matched = false
      for ((genre, regex) in GENRE_KEYWORD_PATTERNS) {
        if (lower == genre || regex.containsMatchIn(lower)) {
          genres.add(genre)
          matched = true
        }
      }
      for ((mood, regex) in MOOD_KEYWORD_PATTERNS) {
        if (lower == mood || regex.containsMatchIn(lower)) {
          moodTags.add(mood)
          matched = true
        }
      }
      if (!matched && lower.length in 3..25 && !lower.contains("http")) {
        if (lower.contains("mix") || lower.contains("radio") || lower.contains("station")) {
          val cleaned = lower.replace("mix", "").replace("radio", "").replace("station", "").trim()
          if (cleaned.isNotBlank()) genres.add(cleaned)
        }
      }
    }

    return TasteSignals(
      videoId = videoId,
      genres = genres.distinct(),
      moodTags = moodTags.distinct(),
    )
  }

  suspend fun lyrics(endpoint: BrowseEndpoint): Result<String?> = runSuspendCatching {
    val response =
      innerTube.browse(WEB_REMIX, endpoint.browseId, endpoint.params).body<BrowseResponse>()
    response.contents
      ?.sectionListRenderer
      ?.contents
      ?.firstOrNull { it.musicDescriptionShelfRenderer != null }
      ?.musicDescriptionShelfRenderer
      ?.description
      ?.runs
      ?.joinToString(separator = "") { it.text }
  }

  suspend fun related(endpoint: BrowseEndpoint): Result<RelatedPage> = runSuspendCatching {
    val response = innerTube.browse(WEB_REMIX, endpoint.browseId).body<BrowseResponse>()
    val songs = mutableListOf<SongItem>()
    val albums = mutableListOf<AlbumItem>()
    val artists = mutableListOf<ArtistItem>()
    val playlists = mutableListOf<PlaylistItem>()

    fun addItem(item: YTItem, renderer: MusicResponsiveListItemRenderer?) {
      when (item) {
        is SongItem -> {
          val isAudioTrack =
            renderer
              ?.overlay
              ?.musicItemThumbnailOverlayRenderer
              ?.content
              ?.musicPlayButtonRenderer
              ?.playNavigationEndpoint
              ?.watchEndpoint
              ?.watchEndpointMusicSupportedConfigs
              ?.watchEndpointMusicConfig
              ?.musicVideoType == MUSIC_VIDEO_TYPE_ATV
          if (isAudioTrack) {
            songs.add(item)
          }
        }
        is AlbumItem -> albums.add(item)
        is ArtistItem -> artists.add(item)
        is PlaylistItem -> playlists.add(item)
      }
    }

    response.contents?.sectionListRenderer?.contents?.forEach { sectionContent ->
      // Music Carousel
      sectionContent.musicCarouselShelfRenderer?.contents?.forEach { content ->
        val item =
          content.musicResponsiveListItemRenderer?.let(
            RelatedPage.Companion::fromMusicResponsiveListItemRenderer,
          )
            ?: content.musicTwoRowItemRenderer?.let(
              RelatedPage.Companion::fromMusicTwoRowItemRenderer,
            )
        if (item != null) {
          addItem(item, content.musicResponsiveListItemRenderer)
        }
      }

      // Music Shelf
      sectionContent.musicShelfRenderer?.contents?.forEach { content ->
        val item =
          content.musicResponsiveListItemRenderer?.let(
            RelatedPage.Companion::fromMusicResponsiveListItemRenderer,
          )
        if (item != null) {
          addItem(item, content.musicResponsiveListItemRenderer)
        }
      }

      // Item Section
      sectionContent.itemSectionRenderer?.contents?.forEach { content ->
        val item =
          content.musicResponsiveListItemRenderer?.let(
            RelatedPage.Companion::fromMusicResponsiveListItemRenderer,
          )
        if (item != null) {
          addItem(item, content.musicResponsiveListItemRenderer)
        }
      }
    }
    RelatedPage(songs, albums, artists, playlists)
  }

  suspend fun queue(
    videoIds: List<String>? = null,
    playlistId: String? = null,
  ): Result<List<SongItem>> = runSuspendCatching {
    if (videoIds != null) {
      assert(videoIds.size <= MAX_GET_QUEUE_SIZE) // Max video limit
    }
    innerTube
      .getQueue(WEB_REMIX, videoIds, playlistId)
      .body<GetQueueResponse>()
      .queueDatas
      .mapNotNull {
        it.content.playlistPanelVideoRenderer?.let { renderer ->
          NextPage.fromPlaylistPanelVideoRenderer(renderer)
        }
      }
  }

  suspend fun transcript(videoId: String): Result<String> = runSuspendCatching {
    val response = innerTube.getTranscript(WEB, videoId).body<GetTranscriptResponse>()
    response.actions
      ?.firstOrNull()
      ?.updateEngagementPanelAction
      ?.content
      ?.transcriptRenderer
      ?.body
      ?.transcriptBodyRenderer
      ?.cueGroups
      ?.joinToString(separator = "\n") { group ->
        val time = group.transcriptCueGroupRenderer.cues[0].transcriptCueRenderer.startOffsetMs
        val text =
          group.transcriptCueGroupRenderer.cues[0]
            .transcriptCueRenderer
            .cue
            .simpleText
            .trim('♪')
            .trim(' ')
        "[%02d:%02d.%03d]$text".format(time / 60000, (time / 1000) % 60, time % 1000)
      }!!
  }

  suspend fun visitorData(): Result<String> = runSuspendCatching {
    val raw = innerTube.getSwJsData().bodyAsText().removePrefix(")]}'").trimStart()
    val root = lenientJson.parseToJsonElement(raw)
    val candidates =
      (root as? JsonArray)
        ?.getOrNull(0)
        ?.let { it as? JsonArray }
        ?.getOrNull(2)
        ?.let { it as? JsonArray }
        ?: throw IllegalStateException("Unexpected sw.js_data schema")
    candidates
      .firstNotNullOfOrNull { el ->
        (el as? JsonPrimitive)?.contentOrNull?.takeIf { VISITOR_DATA_REGEX.containsMatchIn(it) }
      }
      ?: throw IllegalStateException("visitorData token not found in sw.js_data")
  }

  suspend fun accountInfo(): Result<AccountInfo> = runSuspendCatching {
    innerTube
      .accountMenu(WEB_REMIX)
      .body<AccountMenuResponse>()
      .actions[0]
      .openPopupAction
      .popup
      .multiPageMenuRenderer
      .header
      ?.activeAccountHeaderRenderer
      ?.toAccountInfo()!!
  }

  /**
   * Checks the signed-in YouTube Music account menu directly for an active Music Premium /
   * YouTube Premium membership badge or paid membership entry.
   * Handles both minified and pretty-printed JSON (optional whitespace after `:`).
   */
  suspend fun hasMusicPremium(): Result<Boolean> = runSuspendCatching {
    val raw = innerTube.accountMenu(WEB_REMIX).bodyAsText()
    val hasPositiveMembership =
      PREMIUM_POSITIVE_REGEX.containsMatchIn(raw) ||
        raw.contains("SPunlimited", ignoreCase = true) ||
        raw.contains("MUSIC_PREMIUM", ignoreCase = true) ||
        raw.contains("YOUTUBE_PREMIUM", ignoreCase = true) ||
        raw.contains("PREMIUM_STANDALONE", ignoreCase = true) ||
        raw.contains("YOUTUBE_MUSIC_PREMIUM", ignoreCase = true)
    val isUpsellOnly =
      raw.contains("Get Music Premium", ignoreCase = true) ||
        raw.contains("Get YouTube Premium", ignoreCase = true) ||
        raw.contains("Try it free", ignoreCase = true) ||
        raw.contains("Upgrade to Music Premium", ignoreCase = true)
    hasPositiveMembership && !isUpsellOnly
  }

  private val PREMIUM_POSITIVE_REGEX =
    Regex(
      """(?i)"(text|label|title)"\s*:\s*"(music premium|youtube premium|paid memberships|your premium benefits|manage membership)"""",
    )

  suspend fun feedback(tokens: List<String>): Result<Boolean> = runSuspendCatching {
    innerTube.feedback(WEB_REMIX, tokens).body<FeedbackResponse>().feedbackResponses.all {
      it.isProcessed
    }
  }

  /**
   * Add a song to library by fetching fresh feedback tokens from the next endpoint This is more
   * reliable than using cached tokens which might be stale
   */
  suspend fun addSongToLibrary(videoId: String): Result<Boolean> = runSuspendCatching {
    // Get fresh song data with menu tokens using next endpoint
    val nextResult = next(WatchEndpoint(videoId = videoId)).getOrThrow()
    val song =
      nextResult.items.find { it.id == videoId }
        ?: throw Exception("Song not found in next response")

    val addToken = song.libraryAddToken ?: throw Exception("Add to library token not available")

    feedback(listOf(addToken)).getOrThrow()
  }

  /** Remove a song from library by fetching fresh feedback tokens from the next endpoint */
  suspend fun removeSongFromLibrary(videoId: String): Result<Boolean> = runSuspendCatching {
    // Get fresh song data with menu tokens using next endpoint
    val nextResult = next(WatchEndpoint(videoId = videoId)).getOrThrow()
    val song =
      nextResult.items.find { it.id == videoId }
        ?: throw Exception("Song not found in next response")

    val removeToken =
      song.libraryRemoveToken ?: throw Exception("Remove from library token not available")

    feedback(listOf(removeToken)).getOrThrow()
  }

  /**
   * Toggle song library status - adds if not in library, removes if in library Uses fresh tokens
   * fetched from the API for reliability
   */
  suspend fun toggleSongLibrary(videoId: String, addToLibrary: Boolean): Result<Boolean> =
    runSuspendCatching {
      if (addToLibrary) {
        addSongToLibrary(videoId).getOrThrow()
      } else {
        removeSongFromLibrary(videoId).getOrThrow()
      }
    }

  suspend fun getMediaInfo(videoId: String): Result<MediaInfo> = runSuspendCatching {
    return innerTube.getMediaInfo(videoId)
  }

  @JvmInline
  value class SearchFilter(val value: String) {
    companion object {
      val FILTER_SONG = SearchFilter("EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D")
      val FILTER_VIDEO = SearchFilter("EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D")
      val FILTER_ALBUM = SearchFilter("EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D")
      val FILTER_ARTIST = SearchFilter("EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D")
      val FILTER_FEATURED_PLAYLIST = SearchFilter("EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D")
      val FILTER_COMMUNITY_PLAYLIST = SearchFilter("EgeKAQQoAEABagoQAxAEEAoQCRAF")
      val FILTER_PODCAST = SearchFilter("EgWKAQJQAWoKEAkQBRAKEAMQBA%3D%3D")
      val FILTER_EPISODE = SearchFilter("EgWKAQJIAWoKEAkQBRAKEAMQBA%3D%3D")
    }
  }

  @JvmInline
  value class LibraryFilter(val value: String) {
    companion object {
      val FILTER_RECENT_ACTIVITY =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpYnJhcnlfbGFuZGluZxoQZ2dNR0tnUUlCaEFCb0FZQg%3D%3D")
      val FILTER_RECENTLY_PLAYED =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpYnJhcnlfbGFuZGluZxoQZ2dNR0tnUUlCUkFCb0FZQg%3D%3D")
      val FILTER_PLAYLISTS_ALPHABETICAL =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBUkFBb0FZQg%3D%3D")
      val FILTER_PLAYLISTS_RECENTLY_SAVED =
        LibraryFilter("4qmFsgIrEhdGRW11c2ljX2xpa2VkX3BsYXlsaXN0cxoQZ2dNR0tnUUlBQkFCb0FZQg%3D%3D")
    }
  }

  const val MAX_GET_QUEUE_SIZE = 1000

  private val VISITOR_DATA_REGEX = Regex("^Cg[t|s]")

  fun getNewPipeStreamUrls(videoId: String): List<Pair<Int, String>> {
    return NewPipeExtractor.newPipePlayer(videoId)
  }

  suspend fun newPipePlayer(
    videoId: String,
    tempRes: PlayerResponse,
  ): PlayerResponse? {
    if (tempRes.playabilityStatus.status != "OK") {
      return null
    }

    val streamsList = getNewPipeStreamUrls(videoId)
    if (streamsList.isEmpty()) return null

    val streamsByItag = HashMap<Int, String>(streamsList.size)
    for ((itag, url) in streamsList) {
      streamsByItag.putIfAbsent(itag, url)
    }

    val decodedSigResponse =
      tempRes.copy(
        streamingData =
          tempRes.streamingData?.copy(
            formats =
              tempRes.streamingData.formats?.map { format ->
                format.copy(
                  url = streamsByItag[format.itag] ?: format.url,
                )
              },
            adaptiveFormats =
              tempRes.streamingData.adaptiveFormats.map { adaptiveFormat ->
                adaptiveFormat.copy(
                  url = streamsByItag[adaptiveFormat.itag] ?: adaptiveFormat.url,
                )
              },
          ),
      )

    val urlList =
      (decodedSigResponse.streamingData?.adaptiveFormats?.mapNotNull { it.url }?.toMutableList()
          ?: mutableListOf())
        .apply {
          decodedSigResponse.streamingData?.formats?.mapNotNull { it.url }?.let { addAll(it) }
        }

    return if (urlList.isNotEmpty()) {
      decodedSigResponse
    } else {
      null
    }
  }

  suspend fun comments(videoId: String): Result<Pair<List<CommentThreadRenderer>, String?>> =
    runSuspendCatching {
      val response =
        innerTube
          .next(YouTubeClient.WEB, videoId, null, null, null, null, null)
          .body<NextResponse>()

      // Find comment continuation token from engagementPanels (Primary location for YouTube
      // Music/some WEB videos)
      val commentsPanel =
        response.engagementPanels?.firstOrNull {
          it.engagementPanelSectionListRenderer?.panelIdentifier ==
            "engagement-panel-comments-section"
        }
      val tokenFromEngagementPanels =
        commentsPanel
          ?.engagementPanelSectionListRenderer
          ?.content
          ?.sectionListRenderer
          ?.contents
          ?.mapNotNull { it.itemSectionRenderer }
          ?.flatMap { it.contents.orEmpty() }
          ?.mapNotNull { it?.continuationItemRenderer }
          ?.firstOrNull()
          ?.continuationEndpoint
          ?.continuationCommand
          ?.token

      val contentList = response.contents.twoColumnWatchNextResults?.results?.results?.content

      // We MUST prioritize the standard WEB comment section tokenizer to unlock nested replies!
      // Engagement panels are tailored for YouTube Music which natively disables nested replies.
      val token =
        // Path 1: direct continuationItemRenderer in the content list
        contentList
          ?.mapNotNull { it?.continuationItemRenderer }
          ?.firstOrNull()
          ?.continuationEndpoint
          ?.continuationCommand
          ?.token
          // Path 2: fallback — inside an itemSectionRenderer's contents
          ?: contentList
            ?.mapNotNull { it?.itemSectionRenderer }
            ?.flatMap { it.contents.orEmpty() }
            ?.mapNotNull { it?.continuationItemRenderer }
            ?.firstOrNull()
            ?.continuationEndpoint
            ?.continuationCommand
            ?.token
          // Path 3: Fallback strictly to engagement panels only if WEB fails
          ?: tokenFromEngagementPanels
          ?: throw Exception("No comment continuation token found for videoId=$videoId")

      commentContinuation(token).getOrThrow()
    }

  suspend fun commentContinuation(
    continuationToken: String,
  ): Result<Pair<List<CommentThreadRenderer>, String?>> = runSuspendCatching {
    val response =
      innerTube
        .next(YouTubeClient.WEB, null, null, null, null, null, continuationToken)
        .body<CommentResponse>()
    val endpoints = response.onResponseReceivedEndpoints.orEmpty()
    val continuationItems = endpoints.flatMap { endpoint ->
      endpoint.reloadContinuationItemsCommand?.continuationItems.orEmpty() +
        endpoint.appendContinuationItemsAction?.continuationItems.orEmpty()
    }

    // 1. Extract Legacy comments
    val legacyComments =
      continuationItems
        .mapNotNull { it.commentThreadRenderer }
        .filter {
          it.comment?.commentRenderer != null || it.commentViewModel?.commentViewModel != null
        }

    // Use a safe key extraction that prioritizes the renderer's ID, then the viewport ID, then
    // fallback to index
    val legacyCommentsMap = legacyComments.associateBy { thread ->
      thread.comment?.commentRenderer?.commentId
        ?: thread.commentViewModel?.commentViewModel?.commentId
        ?: "legacy-${thread.hashCode()}"
    }

    // 2. Extract Framework-based comments
    val mutations = response.frameworkUpdates?.entityBatchUpdate?.mutations.orEmpty()
    val toolbarMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarStateEntityPayload }
        .associateBy { it.key }
    val surfaceMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarSurfaceEntityPayload }
        .associateBy { it.key }

    val commentsFromFramework = mutations.mapNotNull { mutation ->
      mutation.payload?.commentEntityPayload?.let { payload ->
        val toolbarKey = payload.properties?.toolbarStateKey
        val surfaceKey = payload.properties?.toolbarSurfaceKey
        val toolbarState = toolbarMap[toolbarKey]
        val surface = surfaceMap[surfaceKey]
        val likeCount =
          payload.toolbar?.likeCountNotliked ?: surface?.toolbar?.likeCountNotliked ?: "0"
        val replyCount = payload.toolbar?.replyCount ?: surface?.toolbar?.replyCount ?: "0"

        val commentId = payload.properties?.commentId ?: "framework-${mutation.hashCode()}"
        val legacyMatch = legacyCommentsMap[commentId]

        CommentThreadRenderer(
          comment =
            CommentThreadRenderer.Comment(
              commentRenderer =
                com.music.innertube.models.comment.CommentRenderer(
                  authorText =
                    com.music.innertube.models.Runs(
                      runs =
                        listOf(
                          com.music.innertube.models.Run(
                            text = ApiText.clean(payload.author?.displayName ?: "Unknown"),
                            navigationEndpoint = null,
                          ),
                        ),
                    ),
                  authorThumbnail =
                    com.music.innertube.models.Thumbnails(
                      thumbnails =
                        listOf(
                          com.music.innertube.models.Thumbnail(
                            url = payload.author?.avatarThumbnailUrl ?: "",
                            width = 0,
                            height = 0,
                          ),
                        ),
                    ),
                  contentText =
                    com.music.innertube.models.Runs(
                      runs =
                        listOf(
                          com.music.innertube.models.Run(
                            text = ApiText.clean(payload.properties?.content?.content ?: ""),
                            navigationEndpoint = null,
                          ),
                        ),
                    ),
                  publishedTimeText =
                    com.music.innertube.models.Runs(
                      runs =
                        listOf(
                          com.music.innertube.models.Run(
                            text = payload.properties?.publishedTime ?: "",
                            navigationEndpoint = null,
                          ),
                        ),
                    ),
                  commentId = commentId,
                  voteCount =
                    com.music.innertube.models.Runs(
                      runs =
                        listOf(
                          com.music.innertube.models.Run(
                            text = likeCount,
                            navigationEndpoint = null,
                          ),
                        ),
                    ),
                  voteStatus =
                    when (toolbarState?.likeState) {
                      "TOOLBAR_LIKE_STATE_LIKE" -> "UPVOTE"
                      "TOOLBAR_LIKE_STATE_INDIFFERENT" -> "INDIFFERENT"
                      else -> "INDIFFERENT"
                    },
                  replyCount = replyCount.toIntOrNull() ?: 0,
                ),
            ),
          replies = legacyMatch?.replies,
        )
      }
    }

    // 3. Extract Next Token (Exhaustive Search)
    val nextToken =
      continuationItems
        .mapNotNull { item ->
          item.continuationItemRenderer?.let { renderer ->
            renderer.continuationEndpoint?.continuationCommand?.token
              ?: renderer.button?.buttonRenderer?.command?.let { null }
              ?: renderer.button?.buttonRenderer?.navigationEndpoint?.let { null }
          }
        }
        .firstOrNull()
        ?: endpoints
          .mapNotNull { endpoint ->
            endpoint.appendContinuationItemsAction?.continuationItems?.mapNotNull {
              it.continuationItemRenderer?.continuationEndpoint?.continuationCommand?.token
            }
          }
          .flatten()
          .firstOrNull()

    // Merge Legacy and Framework comments
    val frameworkCommentsMap = commentsFromFramework.associateBy {
      it.comment?.commentRenderer?.commentId
    }
    val allIds = (legacyCommentsMap.keys + frameworkCommentsMap.keys).filterNotNull().distinct()

    val comments =
      allIds
        .mapNotNull { id ->
          val legacy = legacyCommentsMap[id]
          val modern = frameworkCommentsMap[id]

          // Always prioritize the modern framework model because YouTube migrated text content
          // exclusively to it.
          // We've already injected `legacy.replies` into `modern` above.
          if (modern != null) {
            modern
          } else {
            legacy
          }
        }
        .distinctBy { it.comment?.commentRenderer?.commentId ?: it.hashCode() }

    Pair(comments, nextToken)
  }

  suspend fun commentReplies(
    replyToken: String,
  ): Result<Pair<List<com.music.innertube.models.comment.CommentRenderer>, String?>> = runSuspendCatching {
    val response =
      innerTube
        .next(YouTubeClient.WEB, null, null, null, null, null, replyToken)
        .body<CommentResponse>()

    val endpoints = response.onResponseReceivedEndpoints.orEmpty()
    val continuationItems = endpoints.flatMap { endpoint ->
      endpoint.reloadContinuationItemsCommand?.continuationItems.orEmpty() +
        endpoint.appendContinuationItemsAction?.continuationItems.orEmpty()
    }

    // 1. Extract Legacy replies
    val legacyReplies = continuationItems.mapNotNull {
      it.commentRenderer ?: it.commentThreadRenderer?.comment?.commentRenderer
    }

    // 2. Extract Framework-based replies
    val mutations = response.frameworkUpdates?.entityBatchUpdate?.mutations.orEmpty()

    val toolbarMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarStateEntityPayload }
        .associateBy { it.key }
    val surfaceMap =
      mutations
        .mapNotNull { it.payload?.engagementToolbarSurfaceEntityPayload }
        .associateBy { it.key }

    val frameworkReplies = mutations.mapNotNull { mutation ->
      mutation.payload?.commentEntityPayload?.let { payload ->
        val toolbarKey = payload.properties?.toolbarStateKey
        val surfaceKey = payload.properties?.toolbarSurfaceKey
        val toolbarState = toolbarMap[toolbarKey]
        val surface = surfaceMap[surfaceKey]
        val likeCount =
          payload.toolbar?.likeCountNotliked ?: surface?.toolbar?.likeCountNotliked ?: "0"

        com.music.innertube.models.comment.CommentRenderer(
          authorText =
            com.music.innertube.models.Runs(
              runs =
                listOf(
                  com.music.innertube.models.Run(
                    text = ApiText.clean(payload.author?.displayName ?: "Unknown"),
                    navigationEndpoint = null,
                  ),
                ),
            ),
          authorThumbnail =
            com.music.innertube.models.Thumbnails(
              thumbnails =
                listOf(
                  com.music.innertube.models.Thumbnail(
                    url = payload.author?.avatarThumbnailUrl ?: "",
                    width = 0,
                    height = 0,
                  ),
                ),
            ),
          contentText =
            com.music.innertube.models.Runs(
              runs =
                listOf(
                  com.music.innertube.models.Run(
                    text = ApiText.clean(payload.properties?.content?.content ?: ""),
                    navigationEndpoint = null,
                  ),
                ),
            ),
          publishedTimeText =
            com.music.innertube.models.Runs(
              runs =
                listOf(
                  com.music.innertube.models.Run(
                    text = payload.properties?.publishedTime ?: "",
                    navigationEndpoint = null,
                  ),
                ),
            ),
          commentId = payload.properties?.commentId ?: "reply-${mutation.hashCode()}",
          voteCount =
            com.music.innertube.models.Runs(
              runs =
                listOf(com.music.innertube.models.Run(text = likeCount, navigationEndpoint = null)),
            ),
          voteStatus =
            when (toolbarState?.likeState) {
              "TOOLBAR_LIKE_STATE_LIKE" -> "UPVOTE"
              "TOOLBAR_LIKE_STATE_INDIFFERENT" -> "INDIFFERENT"
              else -> "INDIFFERENT"
            },
        )
      }
    }

    val allRepliesMap = legacyReplies.associateBy { it.commentId }
    val allFrameworkRepliesMap = frameworkReplies.associateBy { it.commentId }
    val allIds = (allRepliesMap.keys + allFrameworkRepliesMap.keys).filterNotNull().distinct()

    val mergedReplies =
      allIds
        .mapNotNull { id ->
          val legacy = allRepliesMap[id]
          val modern = allFrameworkRepliesMap[id]

          if (legacy != null && modern != null) {
            legacy.copy(
              voteCount = modern.voteCount ?: legacy.voteCount,
              voteStatus = modern.voteStatus ?: legacy.voteStatus,
              replyCount = modern.replyCount ?: legacy.replyCount,
            )
          } else {
            modern ?: legacy
          }
        }
        .distinctBy { it.commentId ?: it.hashCode() }

    // 3. Extract Next Token (Exhaustive Search for Replies)
    val nextToken =
      continuationItems
        .mapNotNull { item ->
          item.continuationItemRenderer?.let { renderer ->
            renderer.continuationEndpoint?.continuationCommand?.token
              ?: renderer.button?.buttonRenderer?.command?.continuationCommand?.token
              ?: renderer.button?.buttonRenderer?.navigationEndpoint?.continuationCommand?.token
          }
        }
        .firstOrNull()
        ?: endpoints
          .mapNotNull { endpoint ->
            endpoint.appendContinuationItemsAction?.continuationItems?.mapNotNull {
              it.continuationItemRenderer?.continuationEndpoint?.continuationCommand?.token
            }
          }
          .flatten()
          .firstOrNull()

    Pair(mergedReplies, nextToken)
  }

  // --- Authenticated main-site YouTube Home Feed (FEwhat_to_watch via SAPISID cookie) ---

  data class WebHomeTopicChip(
    val id: String,
    val title: String,
    val continuationToken: String? = null,
    val params: String? = null,
    val isSelected: Boolean = false,
  )

  data class WebHomeVideoItem(
    val videoId: String,
    val title: String,
    val channelName: String,
    val channelId: String? = null,
    val channelAvatarUrl: String? = null,
    val thumbnailUrl: String = "",
    val durationSec: Int? = null,
    val viewCountLabel: String? = null,
    val publishedLabel: String? = null,
    val percentWatched: Int = 0,
    val isLive: Boolean = false,
    val isUpcoming: Boolean = false,
    val isVerified: Boolean = false,
  )

  data class WebHomeFeedResult(
    val items: List<WebHomeVideoItem> = emptyList(),
    val chips: List<WebHomeTopicChip> = emptyList(),
    val continuationToken: String? = null,
    val authState: YouTubeAuthState = YouTubeAuthState.OK,
    val httpStatus: Int? = null,
  )

  /**
   * Fetches the user's exact logged-in `www.youtube.com` Home feed (`FEwhat_to_watch`) using the
   * same `SAPISID` cookie + `dataSyncId` + `SAPISIDHASH` headers as YouTube Music so the feed
   * always matches the account shown in the top-left avatar.
   * Strips ALL Shorts shelves/items and non-video community posts/ads.
   */
  suspend fun homeFeed(
    continuationToken: String? = null,
    chipParams: String? = null,
  ): Result<WebHomeFeedResult> = runSuspendCatching {
    if (cookie.isNullOrBlank()) {
      return@runSuspendCatching WebHomeFeedResult(authState = YouTubeAuthState.SIGNED_OUT)
    }
    val response =
      try {
        if (!continuationToken.isNullOrBlank()) {
          innerTube.browse(client = WEB_YOUTUBE, continuation = continuationToken, setLogin = true)
        } else {
          innerTube.browse(
            client = WEB_YOUTUBE,
            browseId = "FEwhat_to_watch",
            params = chipParams,
            setLogin = true,
          )
        }
      } catch (e: io.ktor.client.plugins.ClientRequestException) {
        val code = e.response.status.value
        return@runSuspendCatching WebHomeFeedResult(
          authState = classifyAuthState(code, cookiePresent = true),
          httpStatus = code,
        )
      }
    val raw = response.bodyAsText()
    val authState = classifyAuthState(response.status.value, raw, cookiePresent = true)
    if (authState == YouTubeAuthState.SESSION_EXPIRED) {
      return@runSuspendCatching WebHomeFeedResult(
        authState = YouTubeAuthState.SESSION_EXPIRED,
        httpStatus = response.status.value,
      )
    }
    parseWebHomeFeedJson(raw).copy(authState = authState, httpStatus = response.status.value)
  }

  /** Pure JSON parser for `FEwhat_to_watch` (videoRenderer + lockupViewModel + chips + continuation). */
  fun parseWebHomeFeedJson(rawJson: String): WebHomeFeedResult {
    val root = runCatching { Json.parseToJsonElement(rawJson) }.getOrNull() ?: return WebHomeFeedResult()
    val chips = mutableListOf<WebHomeTopicChip>()
    val items = LinkedHashMap<String, WebHomeVideoItem>()
    var nextContinuation: String? = null

    fun JsonElement?.asObj(): kotlinx.serialization.json.JsonObject? =
      this as? kotlinx.serialization.json.JsonObject

    fun JsonElement?.asArr(): kotlinx.serialization.json.JsonArray? =
      this as? kotlinx.serialization.json.JsonArray

    fun JsonElement?.asStr(): String? =
      (this as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content

    fun textOf(el: JsonElement?): String? {
      if (el == null) return null
      el.asStr()?.let { return it.trim().takeIf(String::isNotEmpty) }
      val obj = el.asObj() ?: return null
      obj["simpleText"].asStr()?.let { return it.trim().takeIf(String::isNotEmpty) }
      obj["content"].asStr()?.let { return it.trim().takeIf(String::isNotEmpty) }
      obj["runs"].asArr()?.let { arr ->
        val joined = arr.mapNotNull { it.asObj()?.get("text").asStr() }.joinToString("").trim()
        if (joined.isNotEmpty()) return joined
      }
      return null
    }

    fun bestThumb(el: JsonElement?): String? {
      val list =
        el.asObj()?.get("thumbnails").asArr()
          ?: el.asObj()?.get("sources").asArr()
          ?: return null
      return list.mapNotNull { it.asObj()?.get("url").asStr() }
        .lastOrNull()
        ?.let { if (it.startsWith("//")) "https:$it" else it }
    }

    fun parseDurationSec(label: String?): Int? {
      if (label.isNullOrBlank()) return null
      val parts = label.trim().split(':').mapNotNull { it.toIntOrNull() }
      return when (parts.size) {
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> null
      }
    }

    fun hasShortsMarker(obj: kotlinx.serialization.json.JsonObject): Boolean {
      if (obj.containsKey("reelWatchEndpoint")) return true
      val url =
        obj["navigationEndpoint"].asObj()?.get("commandMetadata").asObj()
          ?.get("webCommandMetadata").asObj()?.get("url").asStr()
          ?: obj["rendererContext"].asObj()?.get("commandContext").asObj()
            ?.get("onTap").asObj()?.get("innertubeCommand").asObj()
            ?.get("commandMetadata").asObj()?.get("webCommandMetadata").asObj()?.get("url").asStr()
      if (url?.contains("/shorts/", ignoreCase = true) == true) return true
      obj["thumbnailOverlays"].asArr()?.forEach { ov ->
        val style = ov.asObj()?.get("thumbnailOverlayTimeStatusRenderer").asObj()?.get("style").asStr()
        if (style.equals("SHORTS", ignoreCase = true)) return true
      }
      return false
    }

    fun parseVideoRenderer(vr: kotlinx.serialization.json.JsonObject): WebHomeVideoItem? {
      if (hasShortsMarker(vr)) return null
      val videoId = vr["videoId"].asStr()?.takeIf { it.isNotBlank() } ?: return null
      val title = textOf(vr["title"]) ?: return null
      val ownerRuns = vr["ownerText"].asObj()?.get("runs").asArr()
        ?: vr["longBylineText"].asObj()?.get("runs").asArr()
        ?: vr["shortBylineText"].asObj()?.get("runs").asArr()
      val firstOwner = ownerRuns?.firstOrNull().asObj()
      val channelName =
        firstOwner?.get("text").asStr()
          ?: textOf(vr["ownerText"])
          ?: textOf(vr["shortBylineText"])
          ?: ""
      val channelId =
        firstOwner?.get("navigationEndpoint").asObj()?.get("browseEndpoint").asObj()?.get("browseId").asStr()
      val avatarUrl =
        bestThumb(
          vr["channelThumbnailSupportedRenderers"].asObj()
            ?.get("channelThumbnailWithLinkRenderer").asObj()
            ?.get("thumbnail"),
        ) ?: bestThumb(vr["channelThumbnail"])
      val thumb = bestThumb(vr["thumbnail"]) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
      val lengthLabel = textOf(vr["lengthText"])
      val isLive =
        vr["badges"].asArr()?.any {
          val b = it.asObj()?.get("metadataBadgeRenderer").asObj()
          val style = b?.get("style").asStr().orEmpty()
          val lbl = b?.get("label").asStr().orEmpty()
          style.contains("LIVE", ignoreCase = true) || lbl.equals("LIVE", ignoreCase = true)
        } == true ||
          vr["thumbnailOverlays"].asArr()?.any {
            it.asObj()?.get("thumbnailOverlayTimeStatusRenderer").asObj()?.get("style").asStr()
              .equals("LIVE", ignoreCase = true)
          } == true
      val isVerified =
        vr["ownerBadges"].asArr()?.any {
          val icon = it.asObj()?.get("metadataBadgeRenderer").asObj()?.get("icon").asObj()?.get("iconType").asStr().orEmpty()
          val style = it.asObj()?.get("metadataBadgeRenderer").asObj()?.get("style").asStr().orEmpty()
          icon.contains("CHECK", ignoreCase = true) || style.contains("VERIFIED", ignoreCase = true)
        } == true
      val isUpcoming = vr.containsKey("upcomingEventData")
      val views = textOf(vr["shortViewCountText"]) ?: textOf(vr["viewCountText"])
      val published = textOf(vr["publishedTimeText"])
      val percentWatched =
        vr["thumbnailOverlays"].asArr()?.firstNotNullOfOrNull {
          it.asObj()?.get("thumbnailOverlayResumePlaybackRenderer").asObj()?.get("percentDurationWatched")
            ?.let { p -> (p as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() }
        } ?: 0
      return WebHomeVideoItem(
        videoId = videoId,
        title = title,
        channelName = channelName,
        channelId = channelId,
        channelAvatarUrl = avatarUrl,
        thumbnailUrl = thumb,
        durationSec = if (isLive) null else parseDurationSec(lengthLabel),
        viewCountLabel = views,
        publishedLabel = published,
        percentWatched = percentWatched.coerceIn(0, 100),
        isLive = isLive,
        isUpcoming = isUpcoming,
        isVerified = isVerified,
      )
    }

    fun parseLockupViewModel(lvm: kotlinx.serialization.json.JsonObject): WebHomeVideoItem? {
      if (hasShortsMarker(lvm)) return null
      val contentType = lvm["contentType"].asStr().orEmpty()
      if (contentType.contains("PLAYLIST", ignoreCase = true) || contentType.contains("POST", ignoreCase = true)) {
        return null
      }
      val videoId = lvm["contentId"].asStr()?.takeIf { it.isNotBlank() } ?: return null
      val meta = lvm["metadata"].asObj()?.get("lockupMetadataViewModel").asObj() ?: return null
      val title = textOf(meta["title"]) ?: return null
      val avatarObj =
        meta["image"].asObj()?.get("decoratedAvatarViewModel").asObj()
          ?.get("avatar").asObj()?.get("avatarViewModel").asObj()
      val avatarUrl = bestThumb(avatarObj?.get("image"))
      val rows = meta["metadata"].asObj()?.get("contentMetadataViewModel").asObj()?.get("metadataRows").asArr()
      val row0Parts = rows?.getOrNull(0).asObj()?.get("metadataParts").asArr()
      val row1Parts = rows?.getOrNull(1).asObj()?.get("metadataParts").asArr()
      val channelName = row0Parts?.firstOrNull().asObj()?.get("text").asObj()?.get("content").asStr().orEmpty()
      val channelId =
        meta["image"].asObj()?.get("decoratedAvatarViewModel").asObj()
          ?.get("rendererContext").asObj()?.get("commandContext").asObj()
          ?.get("onTap").asObj()?.get("innertubeCommand").asObj()
          ?.get("browseEndpoint").asObj()?.get("browseId").asStr()
      val isVerified =
        row0Parts?.any {
          it.asObj()?.get("text").asObj()?.get("attachmentRuns").asArr()?.any { run ->
            run.asObj()?.get("element").asObj()?.get("type").asObj()
              ?.get("imageType").asObj()?.get("image").asObj()?.get("sources").asArr()
              ?.any { src -> src.asObj()?.get("clientResource").asObj()?.get("imageName").asStr()?.contains("CHECK", true) == true } == true
          } == true
        } == true
      val views = row1Parts?.getOrNull(0).asObj()?.get("text").asObj()?.get("content").asStr()
      val published = row1Parts?.getOrNull(1).asObj()?.get("text").asObj()?.get("content").asStr()
      val contentImg = lvm["contentImage"].asObj()?.get("thumbnailViewModel").asObj()
      val thumb = bestThumb(contentImg?.get("image")) ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
      var durationLabel: String? = null
      var isLive = false
      var percentWatched = 0
      contentImg?.get("overlays").asArr()?.forEach { ov ->
        val bottomOv = ov.asObj()?.get("thumbnailBottomOverlayViewModel").asObj()
        bottomOv?.get("badges").asArr()?.forEach { b ->
          val badge = b.asObj()?.get("thumbnailBadgeViewModel").asObj()
          val txt = badge?.get("text").asStr()
          val style = badge?.get("badgeStyle").asStr().orEmpty()
          if (style.contains("LIVE", true) || txt.equals("LIVE", true)) {
            isLive = true
          } else if (!txt.isNullOrBlank()) {
            durationLabel = txt
          }
        }
        bottomOv?.get("progressBar").asObj()
          ?.get("thumbnailOverlayProgressBarViewModel").asObj()
          ?.get("startPercent")
          ?.let { p -> (p as? JsonPrimitive)?.content?.toIntOrNull()?.let { percentWatched = it } }
      }
      return WebHomeVideoItem(
        videoId = videoId,
        title = title,
        channelName = channelName,
        channelId = channelId,
        channelAvatarUrl = avatarUrl,
        thumbnailUrl = thumb,
        durationSec = if (isLive) null else parseDurationSec(durationLabel),
        viewCountLabel = views,
        publishedLabel = published,
        percentWatched = percentWatched.coerceIn(0, 100),
        isLive = isLive,
        isVerified = isVerified,
      )
    }

    fun walk(el: JsonElement?) {
      when (el) {
        is kotlinx.serialization.json.JsonArray -> el.forEach(::walk)
        is kotlinx.serialization.json.JsonObject -> {
          // Drop Shorts shelves, community posts, nudges, and ads entirely
          if (
            el.containsKey("reelShelfRenderer") ||
            el.containsKey("shortsLockupViewModel") ||
            el.containsKey("reelItemRenderer") ||
            el.containsKey("backstagePostThreadRenderer") ||
            el.containsKey("backstagePostRenderer") ||
            el.containsKey("postRenderer") ||
            el.containsKey("postMultiImageRenderer") ||
            el.containsKey("pollRenderer") ||
            el.containsKey("sharedPostRenderer") ||
            el.containsKey("feedNudgeRenderer") ||
            el.containsKey("inFeedAdLayoutRenderer") ||
            el.containsKey("adSlotRenderer") ||
            el.containsKey("promotedVideoRenderer") ||
            el.containsKey("statementBannerRenderer")
          ) {
            return
          }
          el["richShelfRenderer"].asObj()?.let { shelf ->
            val shelfTitle = textOf(shelf["title"]).orEmpty()
            if (shelfTitle.contains("Shorts", ignoreCase = true) || shelfTitle.contains("Playables", ignoreCase = true)) {
              return
            }
          }
          el["chipCloudChipRenderer"].asObj()?.let { chip ->
            val title = textOf(chip["text"])
            val token = chip["navigationEndpoint"].asObj()?.get("continuationCommand").asObj()?.get("token").asStr()
            val selected = (chip["isSelected"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
            if (!title.isNullOrBlank() && chips.none { it.title == title }) {
              chips.add(
                WebHomeTopicChip(
                  id = token ?: "chip_${chips.size}_$title",
                  title = title,
                  continuationToken = token,
                  isSelected = selected,
                ),
              )
            }
            return
          }
          el["videoRenderer"].asObj()?.let { vr ->
            parseVideoRenderer(vr)?.let { v -> items.putIfAbsent(v.videoId, v) }
            return
          }
          el["lockupViewModel"].asObj()?.let { lvm ->
            parseLockupViewModel(lvm)?.let { v -> items.putIfAbsent(v.videoId, v) }
            return
          }
          el["continuationItemRenderer"].asObj()?.let { cont ->
            val token =
              cont["continuationEndpoint"].asObj()?.get("continuationCommand").asObj()?.get("token").asStr()
                ?: cont["button"].asObj()?.get("buttonRenderer").asObj()?.get("command").asObj()
                  ?.get("continuationCommand").asObj()?.get("token").asStr()
            if (!token.isNullOrBlank() && nextContinuation == null) {
              nextContinuation = token
            }
            return
          }
          el.values.forEach(::walk)
        }
        else -> Unit
      }
    }

    walk(root)
    return WebHomeFeedResult(
      items = items.values.toList(),
      chips = chips,
      continuationToken = nextContinuation,
    )
  }
}
