package com.oshostream.app.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import androidx.media3.common.util.UnstableApi
import com.oshostream.app.OshoStreamApp
import com.oshostream.app.data.local.AuthSessionManager
import com.oshostream.app.data.local.AuthStatus
import com.oshostream.app.data.local.AuthUiState
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.ChannelFeedItemEntity
import com.oshostream.app.data.local.CloudSyncEngine
import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.DiscoveredChannelEntity
import com.oshostream.app.data.local.DiscoveredShowEntity
import com.oshostream.app.data.local.DislikedRecommendationEntity
import com.oshostream.app.data.local.DownloadEntity
import com.oshostream.app.data.local.FollowedChannelEntity
import com.oshostream.app.data.local.HomeRecommendations
import com.oshostream.app.data.local.HomeScoringRanker
import com.oshostream.app.data.local.LISTEN_LATER_PLAYLIST_ID
import com.oshostream.app.data.local.ListeningEventEntity
import com.oshostream.app.data.local.MadeForYouMix
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.local.PinnedLibraryItemEntity
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.PlaylistTrackEntity
import com.oshostream.app.data.local.ProfileManager
import com.oshostream.app.data.local.SavedSeriesEntity
import com.oshostream.app.data.local.SearchHistoryEntity
import com.oshostream.app.data.local.SeriesPlaybackPrefsEntity
import com.oshostream.app.data.local.SpokenContentPurityGate
import com.oshostream.app.data.local.SyncStatus
import com.oshostream.app.data.local.UnifiedInterestProfile
import com.oshostream.app.data.local.UserGenreWeightEntity
import com.oshostream.app.data.local.UserPersonalizationContext
import com.oshostream.app.data.local.UserProfile
import com.oshostream.app.data.local.toDiscourseEpisode
import com.oshostream.app.data.local.toDiscourseSeries
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.SeriesDetailResult
import com.oshostream.app.data.model.SyncLine
import com.oshostream.app.data.model.SyncedTranscript
import com.oshostream.app.data.model.YouTubePodcastCategoryChip
import com.oshostream.app.data.model.YouTubePodcastHubResult
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.data.remote.CuratedSpokenChannel
import com.oshostream.app.data.remote.InnerTubeSearchItem
import com.oshostream.app.data.remote.PodcastRssParser
import com.oshostream.app.data.remote.SearchSpellCorrection
import com.oshostream.app.data.remote.ShareShortenerRepository
import com.oshostream.app.data.remote.SharedPlaylistPreview
import com.oshostream.app.data.remote.SharedPlaylistRepository
import com.oshostream.app.data.remote.SupabaseAuthOutcome
import com.oshostream.app.data.remote.SupabaseSimpleOutcome
import com.oshostream.app.data.remote.YouTubeFilterMode
import com.oshostream.app.data.remote.YouTubeSearchOptions
import com.oshostream.app.data.remote.YouTubeSearchPageResult
import com.oshostream.app.data.remote.YouTubeSearchType
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.player.ExoCacheProvider
import com.oshostream.app.player.LoudnessMode
import com.oshostream.app.ui.util.CadenceDeepLink
import com.oshostream.app.ui.util.ShareCardMode
import com.oshostream.app.ui.util.ShareLinkBuilder
import com.oshostream.app.ui.util.ShareTarget
import com.oshostream.app.ui.util.formatDuration
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

@Immutable
data class QuoteSearchHit(
  val episodeSlug: String,
  val episodeTitle: String,
  val seriesSlug: String,
  val seriesTitle: String,
  val quoteText: String,
  val timestampMs: Long,
  val sourceOrigin: String = "GENERATED_NOTES",
)

@Immutable
data class EpisodeAboutState(
  val episodeSlug: String = "",
  val isLoading: Boolean = false,
  val episodeDescription: String = "",
  val publishedOrMeta: String = "",
  val creatorName: String = "",
  val creatorId: String? = null,
  val creatorSeriesSlug: String = "",
  val creatorAvatarUrl: String? = null,
  val creatorBio: String = "",
  val isChannelSource: Boolean = false,
)

@Immutable
data class MixDetailState(
  val mix: MadeForYouMix,
  val tracks: List<DiscourseEpisode> = emptyList(),
  val isLoading: Boolean = false,
)

@Immutable
data class UiSnackbarMessage(
  val id: Long = System.currentTimeMillis(),
  val message: String,
  val actionLabel: String? = null,
  val onAction: (() -> Unit)? = null,
)

sealed interface ExternalNavTarget {
  data object OpenSearch : ExternalNavTarget

  data object OpenDownloads : ExternalNavTarget

  data object OpenWhatsNew : ExternalNavTarget

  data object OpenNowPlaying : ExternalNavTarget

  data object OpenSharedPlaylist : ExternalNavTarget

  data object OpenMix : ExternalNavTarget

  data class OpenSeries(val series: DiscourseSeries) : ExternalNavTarget
}

@Immutable
data class ShareUiState(
  val target: ShareTarget,
  val resolvedUrl: String,
  val isPreparingLink: Boolean = false,
  val initialMode: ShareCardMode = ShareCardMode.COVER,
)

@Immutable
data class AppSettingsState(
  val smartRewind: Boolean = true,
  val shakeSleep: Boolean = true,
  val outputAwareClarity: Boolean = false,
  val wifiAutoDlNext2: Boolean = false,
  val autoCleanupCompleted: Boolean = false,
  val sleepChime: Boolean = true,
  val defaultSpeed: Float = 1.0f,
  val streamQualityMode: String = "auto",
  val continuousPlay: Boolean = true,
  val skipBackSec: Int = 10,
  val skipForwardSec: Int = 30,
  val offlineMode: Boolean = false,
  val rememberPerSeriesSpeed: Boolean = true,
  val downloadQualityMode: String = "standard",
  val loudnessMode: String = "off",
  val crossfadeSeconds: Int = 0,
  val sleepFadeOutSeconds: Int = 15,
  val sponsorBlockEnabled: Boolean = true,
  val deArrowEnabled: Boolean = false,
  val waveformScrubberEnabled: Boolean = true,
  val videoSubtitlesEnabled: Boolean = false,
  val subtitleTextSizeSp: Float = 16f,
  val largerMiniPlayerVideo: Boolean = false,
  val pipEnabled: Boolean = true,
  val liveCapsuleEnabled: Boolean = false,
  val autoOpenPlayerBehavior: String = "always",
  val wifiGenreSweepsEnabled: Boolean = true,
  val youtubeAccountLinked: Boolean = false,
  val youtubeAccountLabel: String = "",
  val youtubeSyncReadEnabled: Boolean = true,
  val youtubeSyncWriteEnabled: Boolean = false,
  val youtubeLastSyncAtMs: Long = 0L,
)

@Immutable
data class ProfileTasteSummary(
  val attentionMedianMs: Long = 1_800_000L,
  val videoRatio: Float = 0.30f,
  val topThemes: List<String> = emptyList(),
  val topSpeakers: List<String> = emptyList(),
  val engagedPlaysCount: Int = 0,
  val totalHours: Float = 0f,
  val trimmedSilenceMin: Long = 0L,
  val language: String = "all",
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as OshoStreamApp
  private val client = app.oshoClient
  private val youtubeClient = app.youtubeClient
  private val transcriptRepo = app.transcriptRepository
  private val recommendationEngine = app.recommendationEngine
  private val sharedPlaylistRepository = SharedPlaylistRepository(app.authSessionManager)
  private val shareShortenerRepository =
    ShareShortenerRepository(app.authSessionManager, client.httpClient)
  private val dao = app.database.oshoDao()
  private val prefs = app.preferences
  private var pendingExternalIntent: Intent? = null
  private val quoteJson = Json { ignoreUnknownKeys = true }

  val playerController = app.playerController
  val downloadHelper = app.downloadHelper
  val authSessionManager: AuthSessionManager = app.authSessionManager
  val cloudSyncEngine: CloudSyncEngine = app.cloudSyncEngine
  val authState: StateFlow<AuthUiState> = authSessionManager.authState

  private val _showMergeLocalDataPrompt = MutableStateFlow(false)
  val showMergeLocalDataPrompt: StateFlow<Boolean> = _showMergeLocalDataPrompt.asStateFlow()

  private val _showPasswordResetDialog = MutableStateFlow(false)
  val showPasswordResetDialog: StateFlow<Boolean> = _showPasswordResetDialog.asStateFlow()

  private val _mergeLocalDataPending = MutableStateFlow(false)
  val mergeLocalDataPending: StateFlow<Boolean> = _mergeLocalDataPending.asStateFlow()

  fun cachedChannelAvatar(handleOrId: String): String? =
    youtubeClient.getCachedChannelAvatar(handleOrId)

  private val _selectedLanguage = MutableStateFlow("all")
  val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

  private val _searchLanguage = MutableStateFlow("all")
  val searchLanguage: StateFlow<String> = _searchLanguage.asStateFlow()

  private val _ytFilterMode = MutableStateFlow(YouTubeFilterMode.SPOKEN)
  val ytFilterMode: StateFlow<YouTubeFilterMode> = _ytFilterMode.asStateFlow()

  private val _seriesList = MutableStateFlow<List<DiscourseSeries>>(emptyList())
  val seriesList: StateFlow<List<DiscourseSeries>> = _seriesList.asStateFlow()

  private val _fullSeriesList = MutableStateFlow<List<DiscourseSeries>>(emptyList())
  val fullSeriesList: StateFlow<List<DiscourseSeries>> = _fullSeriesList.asStateFlow()

  private val catalogByLangCache = ConcurrentHashMap<String, List<DiscourseSeries>>()

  private val _recommendations = MutableStateFlow(HomeRecommendations())
  val recommendations: StateFlow<HomeRecommendations> = _recommendations.asStateFlow()

  private val _isLoadingHome = MutableStateFlow(false)
  val isLoadingHome: StateFlow<Boolean> = _isLoadingHome.asStateFlow()

  private val _homeError = MutableStateFlow<String?>(null)
  val homeError: StateFlow<String?> = _homeError.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _searchSuggestions = MutableStateFlow<List<String>>(emptyList())
  val searchSuggestions: StateFlow<List<String>> = _searchSuggestions.asStateFlow()

  private val _searchResults = MutableStateFlow<List<DiscourseSeries>>(emptyList())
  val searchResults: StateFlow<List<DiscourseSeries>> = _searchResults.asStateFlow()

  private val _youtubeSearchItems = MutableStateFlow<List<InnerTubeSearchItem>>(emptyList())
  val youtubeSearchItems: StateFlow<List<InnerTubeSearchItem>> = _youtubeSearchItems.asStateFlow()

  private val _cadenceLibraryMatches = MutableStateFlow<List<DiscourseSeries>>(emptyList())
  val cadenceLibraryMatches: StateFlow<List<DiscourseSeries>> = _cadenceLibraryMatches.asStateFlow()

  private val _searchOptions = MutableStateFlow(YouTubeSearchOptions())
  val searchOptions: StateFlow<YouTubeSearchOptions> = _searchOptions.asStateFlow()

  private val _searchSpokenOnly = MutableStateFlow(false)
  val searchSpokenOnly: StateFlow<Boolean> = _searchSpokenOnly.asStateFlow()

  private val _searchSpellCorrection = MutableStateFlow<SearchSpellCorrection?>(null)
  val searchSpellCorrection: StateFlow<SearchSpellCorrection?> = _searchSpellCorrection.asStateFlow()

  private val _isLoadingMoreSearch = MutableStateFlow(false)
  val isLoadingMoreSearch: StateFlow<Boolean> = _isLoadingMoreSearch.asStateFlow()

  private val _hasMoreSearchResults = MutableStateFlow(false)
  val hasMoreSearchResults: StateFlow<Boolean> = _hasMoreSearchResults.asStateFlow()

  @Volatile private var searchContinuationToken: String? = null
  private var loadMoreSearchJob: Job? = null

  private val _quoteResults = MutableStateFlow<List<QuoteSearchHit>>(emptyList())
  val quoteResults: StateFlow<List<QuoteSearchHit>> = _quoteResults.asStateFlow()

  private val searchRssClient
    get() = app.podcastRssClient

  private val _recentSearchEntities = MutableStateFlow<List<DiscourseSeries>>(emptyList())
  val recentSearchEntities: StateFlow<List<DiscourseSeries>> = _recentSearchEntities.asStateFlow()

  private val _isSearching = MutableStateFlow(false)
  val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

  private val _searchError = MutableStateFlow<String?>(null)
  val searchError: StateFlow<String?> = _searchError.asStateFlow()

  private val _rawSearchResults = MutableStateFlow<List<DiscourseSeries>>(emptyList())

  private val _seriesDetail = MutableStateFlow<SeriesDetailResult?>(null)
  val seriesDetail: StateFlow<SeriesDetailResult?> = _seriesDetail.asStateFlow()

  private val _seededSeries = MutableStateFlow<DiscourseSeries?>(null)
  val seededSeries: StateFlow<DiscourseSeries?> = _seededSeries.asStateFlow()

  private val seriesDetailCache: MutableMap<String, SeriesDetailResult> =
    java.util.Collections.synchronizedMap(
      object : LinkedHashMap<String, SeriesDetailResult>(12, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SeriesDetailResult>?) =
          size > 12
      }
    )

  private val _isLoadingSeries = MutableStateFlow(false)
  val isLoadingSeries: StateFlow<Boolean> = _isLoadingSeries.asStateFlow()

  private val _isSyncingSeriesDelta = MutableStateFlow(false)
  val isSyncingSeriesDelta: StateFlow<Boolean> = _isSyncingSeriesDelta.asStateFlow()

  private val _isLoadingMoreEpisodes = MutableStateFlow(false)
  val isLoadingMoreEpisodes: StateFlow<Boolean> = _isLoadingMoreEpisodes.asStateFlow()

  private val _channelSearchResults = MutableStateFlow<List<DiscourseEpisode>>(emptyList())
  val channelSearchResults: StateFlow<List<DiscourseEpisode>> = _channelSearchResults.asStateFlow()

  private val _isSearchingChannel = MutableStateFlow(false)
  val isSearchingChannel: StateFlow<Boolean> = _isSearchingChannel.asStateFlow()

  private val _seriesError = MutableStateFlow<String?>(null)
  val seriesError: StateFlow<String?> = _seriesError.asStateFlow()

  private val _currentTranscript = MutableStateFlow<SyncedTranscript?>(null)
  val currentTranscript: StateFlow<SyncedTranscript?> = _currentTranscript.asStateFlow()

  private val _isLoadingTranscript = MutableStateFlow(false)
  val isLoadingTranscript: StateFlow<Boolean> = _isLoadingTranscript.asStateFlow()

  private val _transcriptError = MutableStateFlow<String?>(null)
  val transcriptError: StateFlow<String?> = _transcriptError.asStateFlow()

  private val _openTranscriptStageEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val openTranscriptStageEvents: SharedFlow<String> = _openTranscriptStageEvents.asSharedFlow()

  private val _episodeAbout = MutableStateFlow<EpisodeAboutState?>(null)
  val episodeAbout: StateFlow<EpisodeAboutState?> = _episodeAbout.asStateFlow()

  private val _mixDetailState = MutableStateFlow<MixDetailState?>(null)
  val mixDetailState: StateFlow<MixDetailState?> = _mixDetailState.asStateFlow()

  private val _activePlaylistDetailId = MutableStateFlow<String?>(null)
  val activePlaylistDetailId: StateFlow<String?> = _activePlaylistDetailId.asStateFlow()

  private val _sharedPlaylistPreview = MutableStateFlow<SharedPlaylistPreview?>(null)
  val sharedPlaylistPreview: StateFlow<SharedPlaylistPreview?> =
    _sharedPlaylistPreview.asStateFlow()

  private val _shareState = MutableStateFlow<ShareUiState?>(null)
  val shareState: StateFlow<ShareUiState?> = _shareState.asStateFlow()

  private val _streamCacheBytes = MutableStateFlow(0L)
  val streamCacheBytes: StateFlow<Long> = _streamCacheBytes.asStateFlow()

  private val _libraryTabKey = MutableStateFlow(prefs.libraryTabKey)
  val libraryTabKey: StateFlow<String> = _libraryTabKey.asStateFlow()

  private val _libraryGridView = MutableStateFlow(prefs.libraryGridView)
  val libraryGridView: StateFlow<Boolean> = _libraryGridView.asStateFlow()

  private val _librarySortKey = MutableStateFlow(prefs.librarySortKey)
  val librarySortKey: StateFlow<String> = _librarySortKey.asStateFlow()

  private val _offlineMode = MutableStateFlow(prefs.offlineModeEnabled)
  val offlineMode: StateFlow<Boolean> = _offlineMode.asStateFlow()

  private val _selectedHomeMood = MutableStateFlow("all")
  val selectedHomeMood: StateFlow<String> = _selectedHomeMood.asStateFlow()

  private val _selectedHomeGenre = MutableStateFlow("all")
  val selectedHomeGenre: StateFlow<String> = _selectedHomeGenre.asStateFlow()

  private val _explorationMode = MutableStateFlow(prefs.explorationRatioMode)
  val explorationMode: StateFlow<String> = _explorationMode.asStateFlow()

  private val _genreExploreSeries = MutableStateFlow<List<DiscourseSeries>>(emptyList())
  val genreExploreSeries: StateFlow<List<DiscourseSeries>> = _genreExploreSeries.asStateFlow()

  private val _genreExploreEpisodes = MutableStateFlow<List<DiscourseEpisode>>(emptyList())
  val genreExploreEpisodes: StateFlow<List<DiscourseEpisode>> = _genreExploreEpisodes.asStateFlow()

  private val _isLoadingGenreExplore = MutableStateFlow(false)
  val isLoadingGenreExplore: StateFlow<Boolean> = _isLoadingGenreExplore.asStateFlow()

  private val _selectedPodcastCategory = MutableStateFlow<YouTubePodcastCategoryChip?>(null)
  val selectedPodcastCategory: StateFlow<YouTubePodcastCategoryChip?> =
    _selectedPodcastCategory.asStateFlow()

  private val _podcastCategoryResult = MutableStateFlow<YouTubePodcastHubResult?>(null)
  val podcastCategoryResult: StateFlow<YouTubePodcastHubResult?> =
    _podcastCategoryResult.asStateFlow()

  private val _isLoadingPodcastCategory = MutableStateFlow(false)
  val isLoadingPodcastCategory: StateFlow<Boolean> = _isLoadingPodcastCategory.asStateFlow()

  private val _isRefreshingHome = MutableStateFlow(false)
  val isRefreshingHome: StateFlow<Boolean> = _isRefreshingHome.asStateFlow()

  private val _isLoadingMoreHome = MutableStateFlow(false)
  val isLoadingMoreHome: StateFlow<Boolean> = _isLoadingMoreHome.asStateFlow()

  val activeProfile: StateFlow<UserProfile> = app.activeProfile

  private val _profiles = MutableStateFlow(app.profileManager.getProfiles())
  val profiles: StateFlow<List<UserProfile>> = _profiles.asStateFlow()

  private val _showOnboarding = MutableStateFlow(false)
  val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

  private val _profileTasteSummary = MutableStateFlow(ProfileTasteSummary())
  val profileTasteSummary: StateFlow<ProfileTasteSummary> = _profileTasteSummary.asStateFlow()

  private val _searchDownloadedOnly = MutableStateFlow(false)
  val searchDownloadedOnly: StateFlow<Boolean> = _searchDownloadedOnly.asStateFlow()

  private val _searchLengthFilter = MutableStateFlow("all")
  val searchLengthFilter: StateFlow<String> = _searchLengthFilter.asStateFlow()

  private val _pinnedSearches = MutableStateFlow(prefs.pinnedSearchQueries)
  val pinnedSearches: StateFlow<List<String>> = _pinnedSearches.asStateFlow()

  private val _pastedLinkTarget = MutableStateFlow<DiscourseSeries?>(null)
  val pastedLinkTarget: StateFlow<DiscourseSeries?> = _pastedLinkTarget.asStateFlow()

  private val _snackbarEvents = MutableSharedFlow<UiSnackbarMessage>(extraBufferCapacity = 8)
  val snackbarEvents: SharedFlow<UiSnackbarMessage> = _snackbarEvents.asSharedFlow()

  private val _externalNavEvents = Channel<ExternalNavTarget>(Channel.BUFFERED)
  val externalNavEvents: Flow<ExternalNavTarget> = _externalNavEvents.receiveAsFlow()

  private val _settings =
    MutableStateFlow(
      AppSettingsState(
        smartRewind = prefs.smartRewindEnabled,
        shakeSleep = prefs.shakeToExtendSleepEnabled,
        outputAwareClarity = prefs.outputAwareClarityEnabled,
        wifiAutoDlNext2 = prefs.wifiAutoDownloadNext2,
        autoCleanupCompleted = prefs.autoCleanupCompletedDownloads,
        sleepChime = prefs.sleepChimeEnabled,
        defaultSpeed = prefs.defaultPlaybackSpeed,
        streamQualityMode = prefs.streamQualityMode,
        continuousPlay = prefs.continuousPlayEnabled,
        skipBackSec = prefs.skipBackSec,
        skipForwardSec = prefs.skipForwardSec,
        offlineMode = prefs.offlineModeEnabled,
        rememberPerSeriesSpeed = prefs.rememberPerSeriesSpeed,
        downloadQualityMode = prefs.downloadQualityMode,
        loudnessMode = prefs.loudnessMode,
        crossfadeSeconds = prefs.crossfadeSeconds,
        sleepFadeOutSeconds = prefs.sleepFadeOutSeconds,
        sponsorBlockEnabled = prefs.sponsorBlockEnabled,
        deArrowEnabled = prefs.deArrowEnabled,
        waveformScrubberEnabled = prefs.waveformScrubberEnabled,
        videoSubtitlesEnabled = prefs.videoSubtitlesEnabled,
        subtitleTextSizeSp = prefs.subtitleTextSizeSp,
        largerMiniPlayerVideo = prefs.largerMiniPlayerVideo,
        pipEnabled = prefs.pipEnabled,
        liveCapsuleEnabled = prefs.liveCapsuleEnabled,
        autoOpenPlayerBehavior = prefs.autoOpenPlayerBehavior,
        wifiGenreSweepsEnabled = prefs.wifiGenreSweepsEnabled,
        youtubeAccountLinked = false,
        youtubeAccountLabel = "",
        youtubeSyncReadEnabled = prefs.youtubeSyncReadEnabled,
        youtubeSyncWriteEnabled = prefs.youtubeSyncWriteEnabled,
        youtubeLastSyncAtMs = prefs.youtubeLastSyncAtMs,
      )
    )
  val settings: StateFlow<AppSettingsState> = _settings.asStateFlow()

  val continueListening: StateFlow<List<PlaybackProgressEntity>> =
    dao
      .observeContinueListening()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val allProgressMap: StateFlow<Map<String, PlaybackProgressEntity>> =
    dao
      .observeAllProgress()
      .map { list -> list.associateBy { it.episodeSlug } }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val allDownloads: StateFlow<List<DownloadEntity>> =
    dao.observeAllDownloads().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val downloadsMap: StateFlow<Map<String, DownloadEntity>> =
    allDownloads
      .map { list -> list.associateBy { it.episodeSlug } }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val allBookmarks: StateFlow<List<BookmarkEntity>> =
    dao.observeAllBookmarks().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val savedSeries: StateFlow<List<SavedSeriesEntity>> =
    dao
      .observeSavedSeries()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val savedSeriesSlugs: StateFlow<Set<String>> =
    savedSeries
      .map { list -> list.map { it.seriesSlug }.toSet() }
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

  val searchHistory: StateFlow<List<SearchHistoryEntity>> =
    dao.observeSearchHistory().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val listeningEvents: StateFlow<List<ListeningEventEntity>> =
    dao.observeListeningEvents().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val followedChannels: StateFlow<List<FollowedChannelEntity>> =
    dao
      .observeFollowedChannels()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val followedChannelIds: StateFlow<Set<String>> =
    followedChannels
      .map { list -> list.map { it.channelId }.toSet() }
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

  val customPlaylists: StateFlow<List<CustomPlaylistEntity>> =
    dao.observePlaylists().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val allPlaylistTracks: StateFlow<List<PlaylistTrackEntity>> =
    dao.observeAllPlaylistTracks().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val listenLaterTracks: StateFlow<List<PlaylistTrackEntity>> =
    dao
      .observeTracksForPlaylist(LISTEN_LATER_PLAYLIST_ID)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val listenLaterSlugs: StateFlow<Set<String>> =
    listenLaterTracks
      .map { list -> list.map { it.episodeSlug }.toSet() }
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

  val pinnedLibraryItems: StateFlow<List<PinnedLibraryItemEntity>> =
    dao.observePinnedItems().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val pinnedItemKeys: StateFlow<Set<String>> =
    pinnedLibraryItems
      .map { list -> list.map { it.itemKey }.toSet() }
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

  val seriesPlaybackPrefsMap: StateFlow<Map<String, SeriesPlaybackPrefsEntity>> =
    dao
      .observeAllSeriesPlaybackPrefs()
      .map { list -> list.associateBy { it.seriesSlug } }
      .distinctUntilChanged()
      .flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

  val channelFeedItems: StateFlow<List<ChannelFeedItemEntity>> =
    dao.observeChannelFeedItems().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val unseenFeedCount: StateFlow<Int> =
    dao.observeUnseenFeedCount().stateIn(viewModelScope, SharingStarted.Lazily, 0)

  val dislikedKeys: StateFlow<Set<String>> =
    dao
      .observeDislikedRecommendations()
      .map { list -> list.map { it.targetKey }.toSet() }
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.Lazily, emptySet())

  val userGenreWeights: StateFlow<List<UserGenreWeightEntity>> =
    dao.observeUserGenreWeights().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun showMessage(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    _snackbarEvents.tryEmit(
      UiSnackbarMessage(message = message, actionLabel = actionLabel, onAction = onAction)
    )
  }

  @Volatile private var lastAutoSyncAttemptMs: Long = 0L

  private fun enqueueCloudSyncMutation(
    entityType: String,
    entityKey: String,
    isDeleted: Boolean = false,
  ) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { cloudSyncEngine.enqueueMutation(entityType, entityKey, isDeleted) }
    }
  }

  suspend fun signUpWithPassword(
    email: String,
    password: String,
    displayName: String,
  ): SupabaseAuthOutcome {
    val outcome = authSessionManager.signUpWithPassword(email, password, displayName)
    if (outcome is SupabaseAuthOutcome.Authenticated) {
      onPostAuthEstablished(isNewAccount = true)
    }
    return outcome
  }

  suspend fun signInWithPassword(email: String, password: String): SupabaseAuthOutcome {
    val outcome = authSessionManager.signInWithPassword(email, password)
    if (outcome is SupabaseAuthOutcome.Authenticated) {
      onPostAuthEstablished(isNewAccount = false)
    }
    return outcome
  }

  suspend fun sendEmailOtp(email: String): SupabaseSimpleOutcome =
    authSessionManager.sendEmailOtp(email)

  suspend fun verifyEmailOtp(
    email: String,
    code: String,
    preferSignupType: Boolean = false,
  ): SupabaseAuthOutcome {
    val outcome = authSessionManager.verifyEmailOtp(email, code, preferSignupType)
    if (outcome is SupabaseAuthOutcome.Authenticated) {
      onPostAuthEstablished(isNewAccount = preferSignupType)
    }
    return outcome
  }

  suspend fun verifyAuthLink(linkOrUri: String): SupabaseAuthOutcome {
    val outcome = authSessionManager.completeAuthFromUrlOrLink(linkOrUri)
    if (outcome is SupabaseAuthOutcome.Authenticated) {
      onPostAuthEstablished(isNewAccount = false)
    }
    return outcome
  }

  suspend fun sendPasswordReset(email: String): SupabaseSimpleOutcome =
    authSessionManager.sendPasswordReset(email)

  suspend fun updatePassword(newPassword: String): SupabaseSimpleOutcome {
    val outcome = authSessionManager.updatePassword(newPassword)
    if (outcome is SupabaseSimpleOutcome.Success) {
      _showPasswordResetDialog.value = false
      showMessage("Password updated")
    }
    return outcome
  }

  fun dismissPasswordResetDialog() {
    _showPasswordResetDialog.value = false
  }

  fun continueAsGuest() {
    authSessionManager.continueAsGuest()
    if (!prefs.hasCompletedOnboarding) {
      viewModelScope.launch {
        val hasHistory =
          withContext(Dispatchers.IO) {
            dao.getListeningEvents().isNotEmpty() || dao.getAllProgressList().isNotEmpty()
          }
        if (!hasHistory) {
          _showOnboarding.value = true
        }
      }
    }
    pendingExternalIntent?.let { deferred ->
      pendingExternalIntent = null
      handleExternalIntent(deferred)
    }
  }

  fun openSignInFromGuest() {
    authSessionManager.requestShowSignInScreen()
  }

  fun setCloudBackendConfig(url: String, anonKey: String) {
    authSessionManager.setRuntimeSupabaseConfig(url, anonKey)
    if (authState.value.status == AuthStatus.SIGNED_IN && authState.value.isConfigured) {
      triggerManualSync()
    }
    showMessage("Cloud backend settings updated")
  }

  private suspend fun onPostAuthEstablished(isNewAccount: Boolean = false) {
    pendingExternalIntent?.let { deferred ->
      pendingExternalIntent = null
      handleExternalIntent(deferred)
    }
    val hasLocalData =
      runCatching { cloudSyncEngine.hasSubstantialLocalGuestData() }.getOrDefault(false)
    if (isNewAccount) {
      if (hasLocalData) {
        cloudSyncEngine.enqueueFullLocalSnapshot()
      }
      val res = cloudSyncEngine.syncNow(forceFullPull = true, preferCloudOverLocal = false)
      if (res.success && hasLocalData) {
        showMessage("Account ready — saved your listening library to cloud")
      } else if (!res.success && res.error != null) {
        showMessage(res.error)
      }
      return
    }
    if (hasLocalData && authSessionManager.lastSyncWatermarkMs == 0L) {
      _showMergeLocalDataPrompt.value = true
    } else {
      val res = cloudSyncEngine.syncNow(forceFullPull = true, preferCloudOverLocal = false)
      if (!res.success && res.error != null) {
        showMessage(res.error)
      }
    }
  }

  fun deferPostSignInMergeChoice() {
    _showMergeLocalDataPrompt.value = false
  }

  fun resolvePostSignInMergeChoice(mergeLocalIntoCloud: Boolean) {
    if (_mergeLocalDataPending.value) return
    _mergeLocalDataPending.value = true
    viewModelScope.launch {
      try {
        if (!mergeLocalIntoCloud) {
          val verified = cloudSyncEngine.verifyCloudReadableForReplace()
          if (!verified.success) {
            showMessage(
              verified.error ?: "Could not reach cloud backup — local library was kept safely"
            )
            return@launch
          }
          cloudSyncEngine.wipeLocalAccountDataForReplace()
          val res = cloudSyncEngine.syncNow(forceFullPull = true, preferCloudOverLocal = true)
          if (res.success) {
            _showMergeLocalDataPrompt.value = false
            showMessage("Synced cloud library to this device")
          } else if (res.error != null) {
            showMessage(res.error)
          }
        } else {
          cloudSyncEngine.enqueueFullLocalSnapshot()
          val res = cloudSyncEngine.syncNow(forceFullPull = true, preferCloudOverLocal = false)
          if (res.success) {
            _showMergeLocalDataPrompt.value = false
            showMessage("Merged local & cloud data")
          } else if (res.error != null) {
            showMessage(res.error)
          }
        }
      } finally {
        _mergeLocalDataPending.value = false
      }
    }
  }

  fun syncOnForegroundResume(minIntervalMs: Long = 90_000L) {
    val st = authState.value
    if (st.status != com.oshostream.app.data.local.AuthStatus.SIGNED_IN || !st.isConfigured) return
    val now = System.currentTimeMillis()
    val needsRecovery =
      st.pendingOutboxCount > 0 ||
        st.syncStatus == com.oshostream.app.data.local.SyncStatus.ERROR ||
        st.syncStatus == com.oshostream.app.data.local.SyncStatus.OFFLINE_QUEUED
    if (!needsRecovery && (now - lastAutoSyncAttemptMs) < minIntervalMs) return
    lastAutoSyncAttemptMs = now
    viewModelScope.launch { cloudSyncEngine.syncNow(forceFullPull = false) }
  }

  fun triggerManualSync() {
    viewModelScope.launch {
      val res = cloudSyncEngine.syncNow(forceFullPull = true, preferCloudOverLocal = false)
      if (res.success) {
        showMessage("Synced cleanly across devices")
      } else if (res.error != null) {
        showMessage(res.error)
      }
    }
  }

  fun signOutFromCloud() {
    viewModelScope.launch {
      val st = authState.value
      if (st.status == AuthStatus.SIGNED_IN && st.isConfigured) {
        runCatching { cloudSyncEngine.syncNow(forceFullPull = false) }
      }
      authSessionManager.signOut()
      showMessage("Signed out")
    }
  }

  fun notifySettingsChanged() {
    enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SETTINGS, "global", false)
  }

  private fun reloadPreferencesIntoState() {
    _offlineMode.value = prefs.offlineModeEnabled
    _explorationMode.value = prefs.explorationRatioMode
    _pinnedSearches.value = prefs.pinnedSearchQueries
    if (prefs.hasCompletedOnboarding) {
      _showOnboarding.value = false
    }
    _settings.value =
      AppSettingsState(
        smartRewind = prefs.smartRewindEnabled,
        shakeSleep = prefs.shakeToExtendSleepEnabled,
        outputAwareClarity = prefs.outputAwareClarityEnabled,
        wifiAutoDlNext2 = prefs.wifiAutoDownloadNext2,
        autoCleanupCompleted = prefs.autoCleanupCompletedDownloads,
        sleepChime = prefs.sleepChimeEnabled,
        defaultSpeed = prefs.defaultPlaybackSpeed,
        streamQualityMode = prefs.streamQualityMode,
        continuousPlay = prefs.continuousPlayEnabled,
        skipBackSec = prefs.skipBackSec,
        skipForwardSec = prefs.skipForwardSec,
        offlineMode = prefs.offlineModeEnabled,
        rememberPerSeriesSpeed = prefs.rememberPerSeriesSpeed,
        downloadQualityMode = prefs.downloadQualityMode,
        loudnessMode = prefs.loudnessMode,
        crossfadeSeconds = prefs.crossfadeSeconds,
        sleepFadeOutSeconds = prefs.sleepFadeOutSeconds,
        sponsorBlockEnabled = prefs.sponsorBlockEnabled,
        deArrowEnabled = prefs.deArrowEnabled,
        waveformScrubberEnabled = prefs.waveformScrubberEnabled,
        videoSubtitlesEnabled = prefs.videoSubtitlesEnabled,
        subtitleTextSizeSp = prefs.subtitleTextSizeSp,
        largerMiniPlayerVideo = prefs.largerMiniPlayerVideo,
        pipEnabled = prefs.pipEnabled,
        liveCapsuleEnabled = prefs.liveCapsuleEnabled,
        autoOpenPlayerBehavior = prefs.autoOpenPlayerBehavior,
        wifiGenreSweepsEnabled = prefs.wifiGenreSweepsEnabled,
        youtubeAccountLinked = _settings.value.youtubeAccountLinked,
        youtubeAccountLabel = _settings.value.youtubeAccountLabel,
        youtubeSyncReadEnabled = prefs.youtubeSyncReadEnabled,
        youtubeSyncWriteEnabled = prefs.youtubeSyncWriteEnabled,
        youtubeLastSyncAtMs = prefs.youtubeLastSyncAtMs,
      )
    viewModelScope.launch(Dispatchers.IO) {
      val linked = youtubeClient.sessionManager.isAccountLinked()
      val label = if (linked) youtubeClient.sessionManager.getLinkedAccountLabel() else ""
      _settings.update {
        it.copy(youtubeAccountLinked = linked, youtubeAccountLabel = label)
      }
    }
  }

  private var searchJob: Job? = null
  private var instantSearchJob: Job? = null
  private var quoteDebounceJob: Job? = null
  private var activeSearchGeneration: Long = 0L
  private var recRecomputeJob: Job? = null
  @Volatile
  private var cachedInterestProfile: com.oshostream.app.data.local.UnifiedInterestProfile? = null

  private data class LocalSearchIndexEntry(
    val series: DiscourseSeries,
    val bucket: String,
    val langLower: String,
    val searchLower: String,
    val searchPhonetic: String,
    val wordsLower: List<String>,
  )

  private val dupAlphaRegex = Regex("([a-z])\\1+")
  private val nonPhoneticRegex = Regex("[^a-z0-9\\u0900-\\u097F]")
  private val whitespaceSplitRegex = Regex("\\s+")
  private val nonAlphaNumFtsRegex = Regex("[^\\p{L}\\p{N}]")
  private val ftsSearchCleanRegex = Regex("[^a-z0-9\\u0900-\\u097f\\s]")
  private val emailRegex = Regex("""\S+@\S+\.\S+""")
  private val urlRegex = Regex("""https?://\S+|www\.\S+""")
  private val multiSpaceRegex = Regex("""\s{2,}""")
  private val multiNewlineRegex = Regex("""\n{2,}""")

  @Volatile private var cachedLocalSearchIndex: Pair<String, List<LocalSearchIndexEntry>>? = null

  private fun scheduleRecommendationRecompute(delayMs: Long = 900L, forceRefresh: Boolean = false) {
    prefs.markRecommendationsDirty()
    recRecomputeJob?.cancel()
    recRecomputeJob =
      viewModelScope.launch {
        delay(delayMs)
        val lang = _selectedLanguage.value
        if (forceRefresh) {
          homeRecCache.remove(lang)
          withContext(Dispatchers.IO) { runCatching { dao.clearHomeFeedCache() } }
        }
        val updated =
          runCatching {
              recommendationEngine.computeHomeRecommendations(
                languageFilter = lang,
                forceRefresh = forceRefresh,
                onPartialUpdate = { partial ->
                  homeRecCache[lang] = partial to System.currentTimeMillis()
                  _recommendations.value = partial
                },
              )
            }
            .getOrNull() ?: return@launch
        homeRecCache[lang] = updated to System.currentTimeMillis()
        _recommendations.value = updated
      }
  }

  private fun patchHomeRecommendationsForFollow(
    addedEpisodes: List<DiscourseEpisode> = emptyList(),
    addedShow: DiscourseSeries? = null,
    addedChannel: DiscourseSeries? = null,
  ) {
    if (addedEpisodes.isEmpty() && addedShow == null && addedChannel == null) return
    _recommendations.update { cur ->
      val nextChannelEps =
        if (addedEpisodes.isEmpty()) cur.channelEpisodes
        else (addedEpisodes + cur.channelEpisodes).distinctBy { it.slug }.take(36)
      val nextPersonalFeed =
        if (addedEpisodes.isEmpty()) cur.personalYouTubeFeed
        else (addedEpisodes + cur.personalYouTubeFeed).distinctBy { it.slug }.take(32)
      val nextShows =
        if (addedShow == null || !addedShow.slug.startsWith("ytp:")) cur.discoveredShows
        else (listOf(addedShow.copy(recommendationReason = "Following")) + cur.discoveredShows)
          .distinctBy { it.slug }
          .take(18)
      val nextChannels =
        if (addedChannel == null) cur.channelPicks
        else (listOf(addedChannel) + cur.channelPicks).distinctBy { it.channelId ?: it.slug }
      cur.copy(
        channelEpisodes = nextChannelEps,
        personalYouTubeFeed = nextPersonalFeed,
        discoveredShows = nextShows,
        channelPicks = nextChannels,
      )
    }
    homeRecCache.clear()
  }

  private fun patchHomeRecommendationsForUnfollow(keyOrChannelId: String) {
    val cleanId = keyOrChannelId.removePrefix("ytch:")
    val channelSlug = if (keyOrChannelId.startsWith("yt")) keyOrChannelId else "ytch:$cleanId"
    _recommendations.update { cur ->
      cur.copy(
        channelEpisodes =
          cur.channelEpisodes.filterNot {
            it.seriesSlug == keyOrChannelId ||
              it.seriesSlug == channelSlug ||
              it.creatorHandle.equals(cleanId, ignoreCase = true)
          },
        personalYouTubeFeed =
          cur.personalYouTubeFeed.filterNot {
            it.seriesSlug == keyOrChannelId ||
              it.seriesSlug == channelSlug ||
              it.creatorHandle.equals(cleanId, ignoreCase = true)
          },
        discoveredShows =
          cur.discoveredShows.filterNot {
            it.slug == keyOrChannelId ||
              it.channelId.equals(cleanId, ignoreCase = true)
          },
      )
    }
    homeRecCache.clear()
  }

  private val homeRecCache = ConcurrentHashMap<String, Pair<HomeRecommendations, Long>>()
  private var lastLoadedHomeLang: String = "all"
  private var lastRecordedHomeImpressionKey: String = ""
  private var homeJob: Job? = null
  private var seriesJob: Job? = null
  private var autoPaginateDetailJob: Job? = null
  private var channelDeltaJob: Job? = null
  private var channelSearchJob: Job? = null
  private var aboutJob: Job? = null
  private var mixJob: Job? = null
  private var transcriptJob: Job? = null

  init {
    loadHome("all")
    youtubeClient.warmupInBackground()
    refreshCacheSize()
    viewModelScope.launch(Dispatchers.IO) {
      // Load Keystore-backed session status and recent search JSON off the Main thread.
      val linked = youtubeClient.sessionManager.isAccountLinked()
      val label = if (linked) youtubeClient.sessionManager.getLinkedAccountLabel() else ""
      _settings.update {
        it.copy(youtubeAccountLinked = linked, youtubeAccountLabel = label)
      }
      val recentDecoded =
        runCatching {
            val raw = prefs.recentSearchEntitiesJson
            if (raw.isBlank()) emptyList()
            else quoteJson.decodeFromString<List<DiscourseSeries>>(raw)
          }
          .getOrDefault(emptyList())
      if (recentDecoded.isNotEmpty()) {
        _recentSearchEntities.value = recentDecoded
      }
      runCatching { dao.pruneShortSearchHistory() }
      if (
        !prefs.offlineModeEnabled &&
          linked &&
          prefs.youtubeSyncReadEnabled &&
          (System.currentTimeMillis() - prefs.youtubeLastSyncAtMs > 30L * 60_000L)
      ) {
        delay(4_500L)
        if (!playerController.isPlaybackStartingOrPlaying) {
          syncYouTubeLibraryNow(silent = true)
        }
      }
      delay(6_000L)
      youtubeClient.cleanupStaleChannelCaches()
      if (
        !prefs.offlineModeEnabled &&
          app.isUnmetered &&
          !playerController.isPlaybackStartingOrPlaying
      ) {
        val activeSlug = playerController.uiState.value.currentEpisode?.slug
        val topResume =
          dao
            .getRecentProgress(6)
            .filter { !it.isCompleted && it.positionMs > 0L && it.episodeSlug != activeSlug }
            .take(2)
            .map { p ->
              DiscourseEpisode(
                slug = p.episodeSlug,
                seriesSlug = p.seriesSlug,
                seriesTitle = p.seriesTitle,
                title = p.episodeTitle,
                index = 1,
                durationText = "",
                durationMs = p.durationMs,
                audioUrl = p.audioUrl,
                imageUrl = p.imageUrl,
                sourceType = inferSourceTypeFromSlug(p.episodeSlug),
                startPositionMs = p.positionMs,
              )
            }
        if (topResume.isNotEmpty() && !playerController.isPlaybackStartingOrPlaying) {
          playerController.prewarmEpisodesBatch(topResume, maxCount = 2)
        }
      }
    }
    viewModelScope.launch {
      if (!prefs.hasCompletedOnboarding) {
        val hasExistingHistory =
          withContext(Dispatchers.IO) {
            dao.hasAnyListeningEvent() || dao.hasAnyProgress()
          }
        if (hasExistingHistory) {
          prefs.hasCompletedOnboarding = true
        } else {
          _showOnboarding.value = true
        }
      }
      refreshProfileTasteSummary()
    }
    // Eager getSitemapSlugs() removed from cold start; fetched lazily on first Osho search/browse.
    playerController.attachCloudMutationHook(
      onMutation = { entityType, entityKey, isDeleted ->
        enqueueCloudSyncMutation(entityType, entityKey, isDeleted)
      },
      onFlushPendingProgress = {
        runCatching { cloudSyncEngine.flushPendingProgressIfSignedIn() }
      },
    )
    viewModelScope.launch {
      cloudSyncEngine.syncEvents.collect { recChanged ->
        reloadPreferencesIntoState()
        playerController.refreshRestoredStateFromPrefs()
        refreshProfileTasteSummary()
        if (recChanged) {
          homeRecCache.clear()
          withContext(Dispatchers.IO) { dao.clearHomeFeedCache() }
          loadHome(_selectedLanguage.value, forceRefresh = true)
        }
      }
    }
    if (authState.value.status == AuthStatus.SIGNED_IN && authState.value.isConfigured) {
      lastAutoSyncAttemptMs = System.currentTimeMillis()
      viewModelScope.launch {
        delay(1_200L)
        lastAutoSyncAttemptMs = System.currentTimeMillis()
        cloudSyncEngine.syncNow(forceFullPull = false)
      }
    }
    playerController.attachAutomationHooks(
      onWifiAutoDownload = { current, queue ->
        val idx = queue.indexOfFirst { it.slug == current.slug }
        if (idx >= 0) {
          val next2 = queue.drop(idx + 1).take(2)
          val dlMap = downloadsMap.value
          next2.filter { !dlMap.containsKey(it.slug) }.forEach { downloadHelper.startDownload(it) }
        }
      },
      onCleanupCompleted = { completedSlug -> downloadHelper.deleteDownload(completedSlug) },
      onContinuousRadio = { finishedEp ->
        viewModelScope.launch {
          val rec = _recommendations.value
          val fallbackPool =
            (rec.previewCards.map { it.episode } +
                rec.exploreAdjacentItems +
                rec.crossSourceBridgePairs.map { it.youtubeEpisode } +
                rec.channelEpisodes +
                rec.trendingPodcasts +
                rec.standoutOshoEpisodes)
              .distinctBy { it.slug }
          val (ranked, _) =
            runCatching {
                recommendationEngine.buildSmartUpNextQueue(
                  currentEpisode = finishedEp,
                  excludeSlugs = setOf(finishedEp.slug),
                  vibeFilter = playerController.uiState.value.queueVibeFilter,
                  homeFallbackPool = fallbackPool,
                  limit = 14,
                )
              }
              .getOrDefault(emptyList<DiscourseEpisode>() to "")
          val nextUp =
            ranked.firstOrNull() ?: fallbackPool.firstOrNull { it.slug != finishedEp.slug }
          if (nextUp != null) {
            playerController.playEpisode(
              nextUp,
              listOf(nextUp),
              sourceSlug = null,
              hasMoreInSource = false,
              isExplicitPlay = false,
            )
          }
        }
      },
      onLoadRecommendedFastSeed = { currentEp, excludeSlugs, vibeFilter ->
        recommendationEngine.buildInstantUpNextSeed(
          currentEpisode = currentEp,
          excludeSlugs = excludeSlugs,
          vibeFilter = vibeFilter,
          homeFallbackPool = buildQueueFallbackPool(),
          limit = 14,
        )
      },
      onLoadRecommendedQueue = { currentEp, excludeSlugs, vibeFilter, refreshNonce, isLoadMore ->
        recommendationEngine.buildSmartUpNextQueue(
          currentEpisode = currentEp,
          excludeSlugs = excludeSlugs,
          vibeFilter = vibeFilter,
          homeFallbackPool = buildQueueFallbackPool(),
          limit = 14,
          refreshNonce = refreshNonce,
          isLoadMore = isLoadMore,
        )
      },
      onDismissRecommended = { dismissedEp ->
        viewModelScope.launch(Dispatchers.IO) {
          val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
          val recordedAtMs = System.currentTimeMillis()
          dao.insertListeningEvent(
            ListeningEventEntity(
              episodeSlug = dismissedEp.slug,
              seriesSlug = dismissedEp.seriesSlug,
              language = dismissedEp.language,
              hourOfDay = hour,
              durationMs = dismissedEp.durationMs,
              listenedMs = 3_000L,
              completed = false,
              recordedAt = recordedAtMs,
              signalType = "SKIP_INSTANT",
              creatorKey =
                dismissedEp.seriesSlug.removePrefix("ytch:").ifBlank { dismissedEp.seriesTitle },
            )
          )
          enqueueCloudSyncMutation(
            CloudSyncEngine.TYPE_EVENT,
            CloudSyncEngine.eventUid(recordedAtMs, dismissedEp.slug),
            false,
          )
          prefs.markRecommendationsDirty()
        }
      },
      onNeedMoreQueue = { sourceSlug ->
        if (sourceSlug.startsWith("ytch:") || sourceSlug.startsWith("ytp:")) {
          val (newEpisodes, hasMore) = youtubeClient.loadMoreDetailEpisodes(sourceSlug)
          val current = _seriesDetail.value
          if (current != null && current.series.slug == sourceSlug && newEpisodes.isNotEmpty()) {
            val existingSlugs = current.episodes.map { it.slug }.toHashSet()
            val appended = newEpisodes.filter { existingSlugs.add(it.slug) }
            val merged = current.episodes + appended
            val updatedDetail =
              current.copy(
                series = current.series.copy(episodeCount = merged.size),
                episodes = merged,
                hasMoreEpisodes = hasMore,
              )
            seriesDetailCache[sourceSlug] = updatedDetail
            _seriesDetail.value = updatedDetail
          }
          newEpisodes to hasMore
        } else {
          emptyList<DiscourseEpisode>() to false
        }
      },
    )
  }

  private fun buildQueueFallbackPool(): List<DiscourseEpisode> {
    val rec = _recommendations.value
    return (rec.previewCards.map { it.episode } +
        rec.exploreAdjacentItems +
        rec.crossSourceBridgePairs.map { it.youtubeEpisode } +
        rec.channelEpisodes +
        rec.trendingPodcasts +
        rec.standoutOshoEpisodes)
      .distinctBy { it.slug }
  }

  fun selectLanguage(lang: String) {
    val normalized =
      when (lang.lowercase()) {
        "hindi" -> "hindi"
        "english" -> "english"
        "browse" -> {
          _selectedLanguage.value = "browse"
          if (homeRecCache.containsKey("all")) return
          "all"
        }
        else -> "all"
      }
    val prev =
      when (_selectedLanguage.value.lowercase()) {
        "hindi" -> "hindi"
        "english" -> "english"
        else -> "all"
      }
    _selectedLanguage.value = normalized
    if (normalized == prev && homeRecCache.containsKey(normalized)) {
      return
    }
    loadHome(normalized)
  }

  fun selectSearchLanguage(lang: String) {
    _searchLanguage.value = lang
    when (lang) {
      "audiobooks" -> {
        _ytFilterMode.value = YouTubeFilterMode.AUDIOBOOKS
        _searchSpokenOnly.value = true
      }
      "channels" -> {
        _ytFilterMode.value = YouTubeFilterMode.CHANNELS
        _searchOptions.value = _searchOptions.value.copy(type = YouTubeSearchType.CHANNEL)
      }
      else -> {
        _ytFilterMode.value = YouTubeFilterMode.FULL_YOUTUBE
      }
    }
    if (_searchQuery.value.isNotBlank()) {
      submitSearch(saveHistory = false)
    } else {
      _searchResults.value = emptyList()
      _youtubeSearchItems.value = emptyList()
      _cadenceLibraryMatches.value = emptyList()
      _quoteResults.value = emptyList()
      _searchSpellCorrection.value = null
      searchContinuationToken = null
      _hasMoreSearchResults.value = false
    }
  }

  fun selectYtFilterMode(mode: YouTubeFilterMode) {
    _ytFilterMode.value = mode
    _searchSpokenOnly.value = (mode == YouTubeFilterMode.SPOKEN || mode == YouTubeFilterMode.AUDIOBOOKS)
    if (_searchQuery.value.isNotBlank()) {
      submitSearch(saveHistory = false)
    }
  }

  fun updateSearchOptions(transform: (YouTubeSearchOptions) -> YouTubeSearchOptions) {
    _searchOptions.value = transform(_searchOptions.value)
    if (_searchQuery.value.isNotBlank()) {
      submitSearch(saveHistory = false)
    }
  }

  fun toggleSearchSpokenOnly(enabled: Boolean = !_searchSpokenOnly.value) {
    _searchSpokenOnly.value = enabled
    _ytFilterMode.value = if (enabled) YouTubeFilterMode.SPOKEN else YouTubeFilterMode.FULL_YOUTUBE
    if (_searchQuery.value.isNotBlank()) {
      submitSearch(saveHistory = false)
    }
  }

  fun resetYouTubeSearchFilters() {
    _searchOptions.value = YouTubeSearchOptions()
    _searchSpokenOnly.value = false
    _ytFilterMode.value = YouTubeFilterMode.FULL_YOUTUBE
    _searchLengthFilter.value = "all"
    _searchLanguage.value = "all"
    _searchDownloadedOnly.value = false
    if (_searchQuery.value.isNotBlank()) {
      submitSearch(saveHistory = false)
    }
  }

  fun replaceSearchQueryAndSuggest(queryText: String) {
    updateSearchQuery(queryText)
  }

  fun applySearchQueryAndSubmit(queryText: String) {
    _searchQuery.value = queryText
    submitSearch(saveHistory = true)
  }

  fun playSearchEpisode(ep: DiscourseEpisode, openVideoMode: Boolean = false) {
    val curEp = playerController.uiState.value.currentEpisode
    if (curEp?.slug == ep.slug) {
      if (openVideoMode) {
        playerController.setVideoModeEnabled(true)
      } else {
        playerController.togglePlayPause()
      }
      return
    }
    playerController.playEpisode(
      ep,
      listOf(ep),
      sourceSlug = ep.seriesSlug,
      hasMoreInSource = true,
    )
    if (openVideoMode) {
      playerController.setVideoModeEnabled(true)
    }
  }

  fun loadMoreSearchResults() {
    val tok = searchContinuationToken?.takeIf { it.isNotBlank() } ?: return
    if (_isLoadingMoreSearch.value || _isSearching.value) return
    val q = _searchQuery.value.trim()
    if (q.isBlank()) return
    val gen = activeSearchGeneration
    _isLoadingMoreSearch.value = true
    loadMoreSearchJob?.cancel()
    loadMoreSearchJob =
      viewModelScope.launch {
        try {
          val lang = _searchLanguage.value
          val effectiveQ =
            if (lang == "hindi" && !q.contains("hindi", true) && q.none { it in '\u0900'..'\u097F' }) {
              "$q hindi"
            } else {
              q
            }
          val page =
            youtubeClient.searchYouTubePage(
              query = effectiveQ,
              options = _searchOptions.value,
              continuation = tok,
              spokenOnly = _searchSpokenOnly.value,
            )
          if (gen == activeSearchGeneration) {
            val existingKeys = _youtubeSearchItems.value.map { it.stableKey }.toHashSet()
            val appended = page.orderedItems.filter { existingKeys.add(it.stableKey) }
            if (appended.isNotEmpty()) {
              _youtubeSearchItems.value = _youtubeSearchItems.value + appended
            }
            searchContinuationToken = page.continuationToken
            _hasMoreSearchResults.value = !page.continuationToken.isNullOrBlank()
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (_: Exception) {
          if (gen == activeSearchGeneration) {
            _hasMoreSearchResults.value = false
          }
        } finally {
          if (gen == activeSearchGeneration) {
            _isLoadingMoreSearch.value = false
          }
        }
      }
  }

  private fun recordImpressionsOncePerSnapshot(rec: HomeRecommendations) {
    val signature = buildString {
      append(rec.trendingPodcasts.firstOrNull()?.slug.orEmpty()).append('|')
      append(rec.audiobookPicks.firstOrNull()?.slug.orEmpty()).append('|')
      append(rec.bestOshoCollections.firstOrNull()?.slug.orEmpty()).append('|')
      append(rec.windowEpoch12h)
    }
    if (signature != lastRecordedHomeImpressionKey) {
      lastRecordedHomeImpressionKey = signature
      viewModelScope.launch { recommendationEngine.recordShelfImpressions(rec) }
    }
  }

  fun loadHome(language: String = _selectedLanguage.value, forceRefresh: Boolean = false): Job {
    val normalizedLang =
      when (language.lowercase()) {
        "hindi" -> "hindi"
        "english" -> "english"
        else -> "all"
      }
    homeJob?.cancel()
    val now = System.currentTimeMillis()
    val dirtyAt = prefs.lastRecommendationDirtyAt
    val cachedEntry = if (!forceRefresh) homeRecCache[normalizedLang] else null
    val cachedHome =
      cachedEntry?.takeIf { now - it.second < 5 * 60_000L && it.second >= dirtyAt }?.first
    lateinit var currentJob: Job
    currentJob =
      viewModelScope.launch {
        val tLoadStart = System.currentTimeMillis()
        _homeError.value = null
        val catalogLang = normalizedLang
        if (cachedHome != null) {
          if (_recommendations.value != cachedHome) {
            _recommendations.value = cachedHome
          }
          lastLoadedHomeLang = normalizedLang
          catalogByLangCache[catalogLang]?.let { _seriesList.value = it }
          _isLoadingHome.value = false
          if (catalogByLangCache.containsKey(catalogLang)) return@launch
        }
        val diskPair =
          if (cachedHome == null && !forceRefresh)
            recommendationEngine.loadCachedHome(normalizedLang)
          else null
        val diskHome = diskPair?.first
        val diskFresh =
          diskPair != null &&
            (diskHome?.cacheSchemaVersion ?: 0) >=
              com.oshostream.app.data.local.RecommendationEngine.CURRENT_CACHE_SCHEMA_VERSION &&
            (System.currentTimeMillis() - diskPair.second) <
              com.oshostream.app.data.local.RecommendationEngine.poolTtlMs(normalizedLang) &&
            diskPair.second >= dirtyAt

        val seedCatalog =
          catalogByLangCache[catalogLang]
            ?: _fullSeriesList.value
              .let { full ->
                if (catalogLang == "all") full
                else full.filter { it.language.equals(catalogLang, true) }
              }
              .ifEmpty {
                withContext(Dispatchers.IO) {
                    runCatching { client.fetchCatalogSeries(catalogLang) }.getOrDefault(emptyList())
                  }
                  .also { loaded ->
                    if (loaded.isNotEmpty()) {
                      catalogByLangCache[catalogLang] = loaded
                      if (catalogLang == "all") _fullSeriesList.value = loaded
                    }
                  }
              }
        if (seedCatalog.isNotEmpty()) _seriesList.value = seedCatalog
        val tAfterSeed = System.currentTimeMillis()

        val prevRecs = _recommendations.value
        val hasPopulatedLiveUi =
          prevRecs.audiobookPicks.isNotEmpty() ||
            prevRecs.trendingPodcasts.isNotEmpty() ||
            prevRecs.bestOshoCollections.isNotEmpty()
        val keepExistingSnapshot =
          hasPopulatedLiveUi && (forceRefresh || lastLoadedHomeLang == normalizedLang)
        val rawInitial =
          when {
            cachedHome != null -> cachedHome
            diskHome != null -> diskHome
            keepExistingSnapshot -> prevRecs
            else -> recommendationEngine.computeInstantRecommendations(normalizedLang, seedCatalog)
          }
        val initialHome =
          rawInitial.copy(
            trendingPodcasts = rawInitial.trendingPodcasts.ifEmpty { prevRecs.trendingPodcasts },
            channelEpisodes = rawInitial.channelEpisodes.ifEmpty { prevRecs.channelEpisodes },
            youtubeDiscourses = rawInitial.youtubeDiscourses.ifEmpty { prevRecs.youtubeDiscourses },
            discoveredShows = rawInitial.discoveredShows.ifEmpty { prevRecs.discoveredShows },
            audiobookPicks = rawInitial.audiobookPicks.ifEmpty { prevRecs.audiobookPicks },
            hindiAudiobooks =
              if (rawInitial.hindiAudiobooks.size > 1) rawInitial.hindiAudiobooks
              else prevRecs.hindiAudiobooks.ifEmpty { rawInitial.hindiAudiobooks },
            englishAudiobooks =
              if (rawInitial.englishAudiobooks.size > 1) rawInitial.englishAudiobooks
              else prevRecs.englishAudiobooks.ifEmpty { rawInitial.englishAudiobooks },
            audiobookPlaylists =
              rawInitial.audiobookPlaylists.ifEmpty { prevRecs.audiobookPlaylists },
            previewCards = rawInitial.previewCards.ifEmpty { prevRecs.previewCards },
            crossSourceBridgePairs =
              rawInitial.crossSourceBridgePairs.ifEmpty { prevRecs.crossSourceBridgePairs },
          )
        if (!keepExistingSnapshot && cachedHome == null) {
          _recommendations.value = initialHome
          lastLoadedHomeLang = normalizedLang
        }
        // Stale-While-Revalidate: emit Room/bundled snapshot immediately (<150ms) and refresh
        // progressively within a strict foreground budget
        _isLoadingHome.value =
          !keepExistingSnapshot &&
            diskHome == null &&
            initialHome.audiobookPicks.isEmpty() &&
            initialHome.bestOshoCollections.isEmpty() &&
            initialHome.channelPicks.isEmpty() &&
            _seriesList.value.isEmpty()
        try {
          val catalog = seedCatalog.ifEmpty { client.fetchCatalogSeries(catalogLang) }
          catalogByLangCache[catalogLang] = catalog
          if (catalogLang == "all") {
            _fullSeriesList.value = catalog
          } else if (_fullSeriesList.value.isEmpty()) {
            viewModelScope.launch {
              runCatching { client.fetchCatalogSeries("all") }
                .getOrNull()
                ?.let { allCat ->
                  catalogByLangCache["all"] = allCat
                  _fullSeriesList.value = allCat
                }
            }
          }
          _seriesList.value = catalog
          if (diskFresh && diskHome != null) {
            homeRecCache[normalizedLang] = diskHome to diskPair.second
            if (!keepExistingSnapshot || _recommendations.value != diskHome) {
              _recommendations.value = diskHome
            }
            lastLoadedHomeLang = normalizedLang
            prewarmHomeTopPicks(diskHome)
            recordImpressionsOncePerSnapshot(diskHome)
            return@launch
          }
          val deprioritizeOnRefresh =
            if (forceRefresh) {
              (prevRecs.trendingPodcasts.take(6).map { it.slug } +
                  prevRecs.personalYouTubeFeed.take(6).map { it.slug } +
                  prevRecs.audiobookPicks.take(6).map { it.slug } +
                  prevRecs.bestOshoCollections.take(4).map { it.slug })
                .toSet()
            } else emptySet()
          val shouldStreamPartial = forceRefresh || diskHome == null || !diskFresh
          val updatedHome =
            recommendationEngine.computeHomeRecommendations(
              languageFilter = normalizedLang,
              forceRefresh = forceRefresh,
              deprioritizeSlugs = deprioritizeOnRefresh,
              fastBudgetMs = if (forceRefresh) 1_600L else 1_800L,
            ) { partial ->
              if (homeJob == currentJob && shouldStreamPartial) {
                _recommendations.value = partial
                _isLoadingHome.value = false
              }
            }
          homeRecCache[normalizedLang] = updatedHome to System.currentTimeMillis()
          if (homeJob == currentJob) {
            _recommendations.value = updatedHome
            lastLoadedHomeLang = normalizedLang
            android.util.Log.i(
              "CadenceHomePerf",
              "loadHome lang=$normalizedLang force=$forceRefresh totalMs=${System.currentTimeMillis() - tLoadStart} trending=${updatedHome.trendingPodcasts.size} shows=${updatedHome.discoveredShows.size} books=${updatedHome.audiobookPicks.size}",
            )
            prewarmHomeTopPicks(updatedHome)
            recordImpressionsOncePerSnapshot(updatedHome)
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          if (
            e.cause is kotlinx.coroutines.CancellationException ||
              e.message?.contains("cancel", ignoreCase = true) == true
          ) {
            return@launch
          }
          if (_seriesList.value.isEmpty()) {
            _homeError.value = e.message ?: "Failed to load catalog"
          }
        } finally {
          if (homeJob == currentJob) {
            _isLoadingHome.value = false
          }
        }
      }
    homeJob = currentJob
    return currentJob
  }

  fun clearSearch() {
    activeSearchGeneration++
    searchJob?.cancel()
    loadMoreSearchJob?.cancel()
    _searchQuery.value = ""
    _searchResults.value = emptyList()
    _youtubeSearchItems.value = emptyList()
    _cadenceLibraryMatches.value = emptyList()
    _quoteResults.value = emptyList()
    _searchSuggestions.value = emptyList()
    _searchSpellCorrection.value = null
    searchContinuationToken = null
    _hasMoreSearchResults.value = false
    _isLoadingMoreSearch.value = false
    _searchError.value = null
    _isSearching.value = false
    if (_searchLanguage.value in setOf("audiobooks", "channels", "quotes")) {
      _searchLanguage.value = "all"
    }
  }

  fun browseCategorySearch(categoryLang: String, queryText: String) {
    _searchLanguage.value = categoryLang
    when (categoryLang) {
      "audiobooks" -> _ytFilterMode.value = YouTubeFilterMode.AUDIOBOOKS
      "channels" -> _ytFilterMode.value = YouTubeFilterMode.CHANNELS
      else -> _ytFilterMode.value = YouTubeFilterMode.SPOKEN
    }
    _searchQuery.value = queryText
    searchJob?.cancel()
    val gen = ++activeSearchGeneration
    _isSearching.value = true
    val instant = computeInstantLocalResults(queryText, categoryLang)
    if (instant.isNotEmpty() && categoryLang != "quotes") {
      _searchResults.value = instant
    } else if (categoryLang == "quotes") {
      _searchResults.value = emptyList()
    }
    searchJob =
      viewModelScope.launch { executeSearch(queryText, saveHistory = false, generation = gen) }
  }

  fun selectHomeMood(mood: String) {
    _selectedHomeMood.value = mood
  }

  fun selectHomeGenre(genreId: String) {
    _selectedHomeGenre.value = genreId
    if (genreId != "all") {
      loadGenreExploreItems(genreId)
    }
  }

  fun loadGenreExploreItems(genreId: String) {
    if (genreId.isBlank() || genreId == "all") {
      _genreExploreSeries.value = emptyList()
      _genreExploreEpisodes.value = emptyList()
      return
    }
    viewModelScope.launch {
      _isLoadingGenreExplore.value = true
      try {
        val (seriesHits, epHits) =
          recommendationEngine.loadGenreExploreBatch(genreId, _selectedLanguage.value)
        _genreExploreSeries.value = seriesHits
        _genreExploreEpisodes.value = epHits
      } finally {
        _isLoadingGenreExplore.value = false
      }
    }
  }

  private val _isLoadingYouTubeHomeChip = MutableStateFlow(false)
  val isLoadingYouTubeHomeChip: StateFlow<Boolean> = _isLoadingYouTubeHomeChip.asStateFlow()

  fun selectYouTubeHomeChip(chip: com.oshostream.app.data.model.YouTubeHomeChip) {
    if (!youtubeClient.isPersonalYouTubeAuthActive()) return
    val currentId = _recommendations.value.activeYouTubeHomeChipId
    if (currentId == chip.id && chip.id != "all") return
    _recommendations.update { it.copy(activeYouTubeHomeChipId = chip.id) }
    _isLoadingYouTubeHomeChip.value = true
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val followedIds = dao.getFollowedChannelsList().map { it.channelId }
        val savedSlugs = dao.getSavedSeriesList().map { it.seriesSlug }
        val seeds =
          _recommendations.value.personalYouTubeFeed
            .filter { it.slug.startsWith("ytv:") }
            .take(3)
            .map { it.slug }
        val res =
          youtubeClient.fetchPersonalizedHomeFeedForChip(
            chip = chip,
            followedChannelIds = followedIds,
            followedSeriesSlugs = savedSlugs,
            seedVideoIds = seeds,
          )
        if (res.episodes.isNotEmpty()) {
          _recommendations.update { cur ->
            cur.copy(
              personalYouTubeFeed = res.episodes,
              personalYouTubeChips = res.chips.ifEmpty { cur.personalYouTubeChips },
              activeYouTubeHomeChipId = chip.id,
              isPersonalYouTubeFeedActive = res.isFromAuthenticatedYouTube,
            )
          }
        }
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (_: Throwable) {} finally {
        _isLoadingYouTubeHomeChip.value = false
      }
    }
  }

  fun selectPodcastCategory(chip: YouTubePodcastCategoryChip?) {
    val current = _selectedPodcastCategory.value
    val target = if (chip == null || current?.id == chip.id) null else chip
    _selectedPodcastCategory.value = target
    if (target == null) {
      _podcastCategoryResult.value = null
      _isLoadingPodcastCategory.value = false
      return
    }
    viewModelScope.launch {
      _isLoadingPodcastCategory.value = true
      try {
        val pCtx = buildCurrentPersonalizationContext()
        val isVirtualShelfChip = target.params.startsWith("shelf:")
        val rawHub =
          runCatching {
              youtubeClient.fetchYouTubeMusicPodcastsHub(
                browseId = target.browseId,
                params = if (isVirtualShelfChip) null else target.params.ifBlank { null },
                forceRefresh = false,
              )
            }
            .getOrNull()
        val labelTokens = target.label.lowercase().split(whitespaceSplitRegex).filter { it.length >= 2 }
        val recSnapshot = _recommendations.value
        val rawShows =
          (rawHub?.shows.orEmpty() + recSnapshot.ytmPodcastShows + recSnapshot.discoveredShows)
            .distinctBy { it.slug }
            .let { pool ->
              if (!isVirtualShelfChip && rawHub?.shows.orEmpty().isNotEmpty()) {
                rawHub!!.shows
              } else {
                val shelfMatched =
                  pool.filter { s ->
                    val hay = "${s.title} ${s.channelName.orEmpty()} ${s.language}".lowercase()
                    labelTokens.any { hay.contains(it) }
                  }
                shelfMatched.ifEmpty { rawHub?.shows.orEmpty().ifEmpty { pool } }
              }
            }
        val cleanShows =
          rawShows
            .filter { show ->
              SpokenContentPurityGate.isStrictSpokenShowPlaylist(show) &&
                !HomeScoringRanker.isSeriesExcluded(show, pCtx)
            }
            .sortedByDescending { show ->
              HomeScoringRanker.computePersonalizationBoost(
                title = show.title,
                creator = show.channelName.orEmpty(),
                language = show.language,
                creatorId = show.channelId.orEmpty(),
                ctx = pCtx,
              )
            }
        val rawHubEps = rawHub?.episodes.orEmpty()
        val rawEps =
          if (isVirtualShelfChip) {
              val tagged =
                rawHubEps.filter { ep ->
                  ep.tags.any { it.equals(target.label, ignoreCase = true) }
                }
              tagged.ifEmpty { rawHubEps }
            } else {
              rawHubEps
            }
            .ifEmpty {
              (recSnapshot.trendingPodcasts + recSnapshot.personalYouTubeFeed).filter { ep ->
                val hay =
                  "${ep.title} ${ep.seriesTitle} ${ep.primaryGenreId} ${ep.tags.joinToString(" ")}"
                    .lowercase()
                labelTokens.any { hay.contains(it) }
              }
            }
        val cleanEps =
          rawEps
            .distinctBy { it.slug }
            .filter { ep ->
              SpokenContentPurityGate.evaluateEpisode(ep).isClean &&
                !HomeScoringRanker.isEpisodeExcluded(ep, pCtx)
            }
            .sortedByDescending { ep ->
              HomeScoringRanker.computePersonalizationBoost(
                title = ep.title,
                creator = ep.seriesTitle,
                language = ep.language,
                genres = listOf(ep.primaryGenreId) + ep.subGenres,
                creatorId = ep.creatorHandle,
                ctx = pCtx,
              )
            }
        if (_selectedPodcastCategory.value?.id == target.id) {
          _podcastCategoryResult.value =
            YouTubePodcastHubResult(
              shows = cleanShows,
              episodes = cleanEps,
              categories = rawHub?.categories.orEmpty().ifEmpty { recSnapshot.podcastCategories },
              shelves = rawHub?.shelves.orEmpty(),
            )
        }
      } finally {
        _isLoadingPodcastCategory.value = false
      }
    }
  }

  fun buildCurrentPersonalizationContext(): UserPersonalizationContext {
    val summary = _profileTasteSummary.value
    val genreModes =
      userGenreWeights.value.associate {
        OshoGenreTaxonomy.normalizeGenreId(it.genreId) to it.preferenceMode
      }
    val baseProfile =
      cachedInterestProfile?.copy(
        genrePreferenceModes = cachedInterestProfile!!.genrePreferenceModes + genreModes
      )
        ?: UnifiedInterestProfile(
          themeScores = emptyMap(),
          normalizedThemes = emptyMap(),
          topThemes = summary.topThemes,
          hindiRatio =
            when {
              summary.language.equals("hindi", ignoreCase = true) -> 0.80f
              summary.language.equals("english", ignoreCase = true) -> 0.20f
              else -> 0.50f
            },
          recentSearchQueries = emptyList(),
          dislikedCreators = emptySet(),
          preferredSeriesLength = 20.0,
          timeBucket = 1,
          genrePreferenceModes = genreModes,
        )
    return HomeScoringRanker.buildPersonalizationContext(
      profile = baseProfile,
      progressList = allProgressMap.value.values.toList(),
      dislikedKeys = dislikedKeys.value,
      seriesCatalogBySlug = _seriesList.value.associateBy { it.slug },
      followedChannelIds = followedChannelIds.value,
    )
  }

  fun setGenrePreference(genreId: String, mode: String) {
    val norm = com.oshostream.app.data.local.OshoGenreTaxonomy.normalizeGenreId(genreId)
    viewModelScope.launch(Dispatchers.IO) {
      if (mode == "NORMAL") {
        dao.deleteUserGenreWeight(norm)
      } else {
        val w = if (mode == "BOOST") 1.65f else 0f
        dao.upsertUserGenreWeight(
          UserGenreWeightEntity(genreId = norm, preferenceMode = mode, explicitWeight = w)
        )
      }
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_GENRE_WEIGHT, norm, mode == "NORMAL")
      prefs.markRecommendationsDirty()
      homeRecCache.clear()
      dao.clearHomeFeedCache()
      withContext(Dispatchers.Main) { loadHome(_selectedLanguage.value, forceRefresh = false) }
    }
  }

  fun setExplorationMode(mode: String) {
    val clean = if (mode in setOf("familiar", "balanced", "adventurous")) mode else "balanced"
    prefs.explorationRatioMode = clean
    _explorationMode.value = clean
    enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SETTINGS, "global", false)
    viewModelScope.launch(Dispatchers.IO) {
      prefs.markRecommendationsDirty()
      homeRecCache.clear()
      dao.clearHomeFeedCache()
      withContext(Dispatchers.Main) { loadHome(_selectedLanguage.value, forceRefresh = false) }
    }
  }

  fun sendRecommendationFeedback(
    targetKey: String,
    label: String,
    positive: Boolean,
    genreId: String = "",
  ) {
    if (!positive) {
      dismissRecommendation(targetKey, label)
      return
    }
    viewModelScope.launch(Dispatchers.IO) {
      dao.markImpressionEngaged(targetKey)
      com.oshostream.app.data.local.SelfLearningBanditEngine.applyCreatorBoostSignal(
        dao = dao,
        creatorKey = targetKey.removePrefix("ytch:"),
        alphaDelta = 2.0f,
      )
      if (genreId.isNotBlank()) {
        val norm = com.oshostream.app.data.local.OshoGenreTaxonomy.normalizeGenreId(genreId)
        dao.upsertUserGenreWeight(
          UserGenreWeightEntity(genreId = norm, preferenceMode = "BOOST", explicitWeight = 1.5f)
        )
      }
      prefs.markRecommendationsDirty()
      homeRecCache.clear()
      showMessage("More like \"$label\" boosted")
      withContext(Dispatchers.Main) { loadHome(_selectedLanguage.value, forceRefresh = false) }
    }
  }

  fun resumeRoutinePlaylist(routine: com.oshostream.app.data.local.RoutinePlaylistSuggestion) {
    viewModelScope.launch {
      val baseQueue =
        if (routine.queue.size > 1) {
          routine.queue
        } else if (!routine.sourceSlug.startsWith("playlist:") && routine.sourceSlug.isNotBlank()) {
          val detail =
            when {
              routine.sourceSlug.startsWith("rss:") -> null
              YouTubeSpokenClient.isYouTubeSlug(routine.sourceSlug) ->
                runCatching { youtubeClient.fetchDetail(routine.sourceSlug) }.getOrNull()
              else -> runCatching { client.fetchSeriesDetail(routine.sourceSlug) }.getOrNull()
            }
          detail?.episodes?.takeIf { it.isNotEmpty() }
            ?: routine.queue.ifEmpty { listOf(routine.resumeEpisode) }
        } else {
          listOf(routine.resumeEpisode)
        }
      val startEp = routine.resumeEpisode
      val matchedQueue =
        if (baseQueue.any { it.slug == startEp.slug }) baseQueue else listOf(startEp) + baseQueue
      playerController.playEpisode(
        episode = startEp,
        queue = matchedQueue,
        sourceSlug = routine.sourceSlug,
        sourceTitle = routine.sourceTitle,
      )
    }
  }

  fun refreshHome() {
    val lang = _selectedLanguage.value
    homeRecCache.clear()
    prefs.recommendationRefreshNonce = prefs.recommendationRefreshNonce + 1
    prefs.advanceSessionEpochIfNeeded(forceAdvance = true)
    prefs.markRecommendationsDirty()
    youtubeClient.prepareForQuickRefresh()
    // Sync followed channel/show feeds asynchronously without blocking the pull-to-refresh spinner
    viewModelScope.launch(Dispatchers.IO) {
      syncFollowedChannelFeedSuspend(silent = true, forceRefresh = true)
    }
    viewModelScope.launch {
      val tRefreshStart = System.currentTimeMillis()
      _isRefreshingHome.value = true
      try {
        val homeRefreshJob = loadHome(lang, forceRefresh = true)
        kotlinx.coroutines.withTimeoutOrNull(2_500L) { homeRefreshJob.join() }
      } finally {
        _isRefreshingHome.value = false
        android.util.Log.i(
          "CadenceHomePerf",
          "refreshHome settled lang=$lang totalMs=${System.currentTimeMillis() - tRefreshStart}",
        )
      }
    }
  }

  fun loadMoreHomeFeed() {
    if (_isLoadingMoreHome.value || _isLoadingHome.value) return
    val curRec = _recommendations.value
    if (!curRec.hasMoreFeed) return
    _isLoadingMoreHome.value = true
    val lang = _selectedLanguage.value
    viewModelScope.launch {
      try {
        val updated = recommendationEngine.loadMoreHomeRecommendations(lang, curRec)
        homeRecCache[lang] = updated to System.currentTimeMillis()
        _recommendations.value = updated
      } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
      } catch (_: Exception) {} finally {
        _isLoadingMoreHome.value = false
      }
    }
  }

  fun refreshChannelFeed(silent: Boolean = false) {
    if (prefs.offlineModeEnabled) {
      if (!silent) showMessage("Offline Mode is active")
      return
    }
    viewModelScope.launch { syncFollowedChannelFeedSuspend(silent = silent) }
  }

  private suspend fun syncFollowedChannelFeedSuspend(
    silent: Boolean,
    forceRefresh: Boolean = false,
  ) =
    withContext(Dispatchers.IO) {
      if (prefs.offlineModeEnabled) return@withContext
      val followed = dao.getFollowedChannelsList()
      val followedShows = dao.getSavedSeriesList().filter { it.seriesSlug.startsWith("ytp:") }
      if (followed.isEmpty() && followedShows.isEmpty()) return@withContext
      val topChannels = followed.take(6)
      val rssItems =
        if (topChannels.isNotEmpty()) {
          runCatching {
              kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                youtubeClient.fetchChannelFeedViaRss(
                  topChannels.map { it.channelId },
                  perChannel = 5,
                )
              }
            }
            .getOrNull()
            .orEmpty()
        } else {
          emptyList()
        }
      val channelById = topChannels.associateBy { it.channelId }
      val channelByNormName = topChannels.associateBy { it.channelName.lowercase().trim() }
      val rssFeedEntities =
        rssItems.mapNotNull { ep ->
          val ch =
            channelById[ep.creatorHandle]
              ?: channelByNormName[ep.seriesTitle.lowercase().trim()]
              ?: topChannels.firstOrNull {
                ep.creatorHandle.isNotBlank() &&
                  it.channelId.equals(ep.creatorHandle, ignoreCase = true)
              }
          val chId = ch?.channelId ?: ep.creatorHandle.ifBlank { return@mapNotNull null }
          val chName = ch?.channelName ?: ep.seriesTitle.ifBlank { chId }
          val rawVid = ep.slug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
          if (rawVid.isBlank()) null
          else
            ChannelFeedItemEntity(
              videoId = rawVid,
              channelId = chId,
              channelName = chName,
              channelAvatarUrl = ch?.avatarUrl ?: ep.channelAvatarUrl ?: ep.imageUrl,
              title = ep.title,
              durationText = ep.durationText,
              durationMs = ep.durationMs,
              thumbnailUrl = ep.imageUrl,
              publishedLabel = ep.publishedDate,
            )
        }
      val coveredChannelIds = rssFeedEntities.map { it.channelId }.toHashSet()
      val missingChannels = topChannels.filter { it.channelId !in coveredChannelIds }
      val gate = kotlinx.coroutines.sync.Semaphore(3)
      val fallbackItems =
        if (!forceRefresh || missingChannels.isNotEmpty() || followedShows.isNotEmpty()) {
          coroutineScope {
            val channelJobs =
              missingChannels.map { ch ->
                async {
                  gate.withPermit {
                    val eps =
                      runCatching {
                          kotlinx.coroutines.withTimeoutOrNull(2_500L) {
                            youtubeClient
                              .fetchDetail("ytch:${ch.channelId}", forceRefresh = false)
                              .episodes
                          }
                        }
                        .getOrNull()
                        .orEmpty()
                    mapEpisodesToFeedEntities(eps, ch.channelId, ch.channelName, ch.avatarUrl)
                  }
                }
              }
            val showJobs =
              (if (forceRefresh) emptyList() else followedShows.take(6)).map { show ->
                async {
                  gate.withPermit {
                    val eps =
                      runCatching {
                          kotlinx.coroutines.withTimeoutOrNull(2_500L) {
                            youtubeClient
                              .fetchDetail(show.seriesSlug, forceRefresh = false)
                              .episodes
                          }
                        }
                        .getOrNull()
                        .orEmpty()
                    mapEpisodesToFeedEntities(eps, show.seriesSlug, show.title, show.imageUrl)
                  }
                }
              }
            channelJobs.awaitAll().flatten() + showJobs.awaitAll().flatten()
          }
        } else {
          emptyList()
        }
      val items = (rssFeedEntities + fallbackItems).distinctBy { it.videoId }
      if (items.isNotEmpty()) {
        dao.insertChannelFeedItems(items)
      }
      if (!silent) {
        showMessage("Feed synced for ${topChannels.size + followedShows.size} channels & shows")
      }
    }

  private fun mapEpisodesToFeedEntities(
    eps: List<DiscourseEpisode>,
    channelId: String,
    channelName: String,
    fallbackAvatarUrl: String?,
    maxCount: Int = 5,
  ): List<ChannelFeedItemEntity> =
    eps.take(maxCount).mapNotNull { ep ->
      val rawVid = ep.slug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
      if (rawVid.isBlank()) null
      else
        ChannelFeedItemEntity(
          videoId = rawVid,
          channelId = channelId,
          channelName = channelName,
          channelAvatarUrl = fallbackAvatarUrl ?: ep.channelAvatarUrl ?: ep.imageUrl,
          title = ep.title,
          durationText = ep.durationText,
          durationMs = ep.durationMs,
          thumbnailUrl = ep.imageUrl,
          publishedLabel = ep.publishedDate,
        )
    }

  fun markWhatsNewSeen() {
    viewModelScope.launch(Dispatchers.IO) { dao.markAllFeedItemsSeen() }
  }

  fun dismissRecommendation(targetKey: String, label: String, kind: String = "series") {
    viewModelScope.launch(Dispatchers.IO) {
      dao.dismissRecommendation(DislikedRecommendationEntity(targetKey = targetKey, kind = kind))
      val nowMs = System.currentTimeMillis()
      val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
      val normCreator =
        com.oshostream.app.data.local.RecommendationScoringBrain.normalizeCreatorId(
          if (targetKey.startsWith("ytch:")) targetKey.removePrefix("ytch:")
          else label.ifBlank { targetKey }
        )
      val dismissedEpSlug = if (kind == "episode") targetKey else "dismiss:$targetKey"
      dao.insertListeningEvent(
        ListeningEventEntity(
          episodeSlug = dismissedEpSlug,
          seriesSlug = targetKey,
          language = _selectedLanguage.value,
          hourOfDay = hour,
          durationMs = 0L,
          listenedMs = 0L,
          completed = false,
          recordedAt = nowMs,
          signalType = "SKIP_INSTANT",
          creatorKey = normCreator,
        )
      )
      enqueueCloudSyncMutation(
        CloudSyncEngine.TYPE_EVENT,
        CloudSyncEngine.eventUid(nowMs, dismissedEpSlug),
        false,
      )
      com.oshostream.app.data.local.SelfLearningBanditEngine.applyCreatorBoostSignal(
        dao = dao,
        creatorKey = normCreator,
        alphaDelta = 0f,
        betaDelta = 2.2f,
        nowMs = nowMs,
      )
      if (targetKey.startsWith("ytch:")) {
        val handle = targetKey.removePrefix("ytch:")
        val existing = dao.getDiscoveredChannelByHandle(handle)
        dao.upsertDiscoveredChannel(
          (existing
              ?: DiscoveredChannelEntity(
                channelHandle = handle,
                channelName = label.ifBlank { handle },
                subscriberCount = 0L,
                medianDurationMs = 0L,
                slopScore = 1.0f,
                language = "all",
              ))
            .copy(slopScore = 1.0f, lastCheckedAt = System.currentTimeMillis())
        )
      }
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_DISLIKED, targetKey, false)
      // Also propagate YouTube /feedback ("Not interested") + optional Dislike signal if present
      val matchingToken =
        (_recommendations.value.personalYouTubeFeed +
            _recommendations.value.trendingPodcasts +
            _recommendations.value.youtubeDiscourses +
            playerController.uiState.value.recommendedQueue)
          .firstOrNull { it.slug == targetKey || it.seriesSlug == targetKey }
          ?.feedbackToken
          ?.takeIf { it.isNotBlank() }
      if (!matchingToken.isNullOrBlank()) {
        youtubeClient.enqueueAndFlushTier4Action("FEEDBACK", targetKey, matchingToken)
      }
      if (kind == "episode" && YouTubeSpokenClient.isYouTubeSlug(targetKey)) {
        val vid = targetKey.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
        if (vid.length >= 6) {
          youtubeClient.enqueueAndFlushTier4Action("DISLIKE", vid, "dislike")
        }
      }
      // Patch live Home shelves in place instead of wiping Room cache & forcing a full reload
      // Immediately remove from live UI shelves before reloading replacement candidates
      _recommendations.update { cur ->
        cur.copy(
          personalYouTubeFeed =
            cur.personalYouTubeFeed.filterNot {
              it.slug == targetKey || it.seriesSlug == targetKey
            },
          discoveredShows =
            cur.discoveredShows.filterNot {
              it.slug == targetKey || it.channelId == targetKey.removePrefix("ytch:")
            },
          audiobookPicks =
            cur.audiobookPicks.filterNot {
              it.slug == targetKey || it.channelId == targetKey.removePrefix("ytch:")
            },
          channelPicks =
            cur.channelPicks.filterNot {
              it.slug == targetKey || it.channelId == targetKey.removePrefix("ytch:")
            },
          channelEpisodes =
            cur.channelEpisodes.filterNot { it.slug == targetKey || it.seriesSlug == targetKey },
          trendingPodcasts =
            cur.trendingPodcasts.filterNot { it.slug == targetKey || it.seriesSlug == targetKey },
          bestOshoCollections = cur.bestOshoCollections.filterNot { it.slug == targetKey },
          becauseSeries = cur.becauseSeries.filterNot { it.slug == targetKey },
          quickListens = cur.quickListens.filterNot { it.slug == targetKey },
          deepDives = cur.deepDives.filterNot { it.slug == targetKey },
          exploreAdjacentItems =
            cur.exploreAdjacentItems.filterNot {
              it.slug == targetKey || it.seriesSlug == targetKey
            },
          featuredEntityEpisodes =
            cur.featuredEntityEpisodes.filterNot {
              it.slug == targetKey || it.seriesSlug == targetKey
            },
        )
      }
      withContext(Dispatchers.Main) { loadHome(_selectedLanguage.value, forceRefresh = true) }
      showMessage(
        message = "Hidden \"$label\"",
        actionLabel = "UNDO",
        onAction = {
          viewModelScope.launch(Dispatchers.IO) {
            dao.restoreRecommendation(targetKey)
            enqueueCloudSyncMutation(CloudSyncEngine.TYPE_DISLIKED, targetKey, true)
            prefs.markRecommendationsDirty()
            homeRecCache.clear()
            withContext(Dispatchers.Main) { loadHome(_selectedLanguage.value, forceRefresh = true) }
          }
        },
      )
    }
  }

  fun playMadeForYouMix(mix: MadeForYouMix) {
    mixJob?.cancel()
    mixJob =
      viewModelScope.launch {
        val tracks = buildMixTrackList(mix)
        val first = tracks.firstOrNull()
        if (first != null) {
          playerController.playEpisode(
            episode = first,
            queue = tracks,
            sourceSlug = "mix:${mix.id}",
          )
          showMessage("Playing ${mix.title}")
        } else {
          val fallback = mix.seriesList.firstOrNull() ?: return@launch
          playSeriesDirect(fallback)
          showMessage("Playing ${mix.title}")
        }
      }
  }

  fun openMixDetail(mix: MadeForYouMix) {
    mixJob?.cancel()
    _mixDetailState.value = MixDetailState(mix = mix, tracks = emptyList(), isLoading = true)
    lateinit var currentJob: Job
    currentJob =
      viewModelScope.launch {
        try {
          val tracks = buildMixTrackList(mix)
          if (mixJob == currentJob) {
            _mixDetailState.value = MixDetailState(mix = mix, tracks = tracks, isLoading = false)
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (_: Exception) {
          if (mixJob == currentJob) {
            _mixDetailState.value =
              MixDetailState(mix = mix, tracks = emptyList(), isLoading = false)
          }
        }
      }
    mixJob = currentJob
  }

  fun closeMixDetail() {
    mixJob?.cancel()
    _mixDetailState.value = null
  }

  fun playMixTracks(
    tracks: List<DiscourseEpisode>,
    startIndex: Int = 0,
    shuffle: Boolean = false,
    mixId: String = "mix",
  ) {
    if (tracks.isEmpty()) return
    val ordered = if (shuffle) tracks.shuffled() else tracks
    val idx = if (shuffle) 0 else startIndex.coerceIn(0, ordered.lastIndex)
    val target = ordered[idx]
    playerController.playEpisode(episode = target, queue = ordered, sourceSlug = "mix:$mixId")
  }

  fun saveMixAsCustomPlaylist(mix: MadeForYouMix, tracks: List<DiscourseEpisode>) {
    if (tracks.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
      val pid = "pl_mix_${System.currentTimeMillis()}"
      val now = System.currentTimeMillis()
      dao.upsertPlaylist(
        CustomPlaylistEntity(
          playlistId = pid,
          name = mix.title,
          description = mix.subtitle,
          coverImageUrl = mix.imageUrl ?: tracks.firstOrNull()?.imageUrl,
          sortOrderMode = "custom",
          lastPlayedAt = 0L,
          isRoutineGenerated = true,
          createdAt = now,
          updatedAt = now,
        )
      )
      tracks.forEachIndexed { idx, ep ->
        dao.insertPlaylistTrack(
          PlaylistTrackEntity(
            playlistId = pid,
            episodeSlug = ep.slug,
            seriesSlug = ep.seriesSlug,
            seriesTitle = ep.seriesTitle,
            episodeTitle = ep.title,
            durationText = ep.durationText,
            durationMs = ep.durationMs,
            audioUrl = ep.audioUrl,
            imageUrl = ep.imageUrl,
            language = ep.language,
            sourceType = ep.sourceType.name,
            creatorName = ep.seriesTitle,
            positionOrder = idx,
          )
        )
      }
      showMessage(
        message = "Saved \"${mix.title}\" to Playlists",
        actionLabel = "Open",
        onAction = { openPlaylistDetail(pid) },
      )
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, pid, false)
    }
  }

  private suspend fun buildMixTrackList(mix: MadeForYouMix): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val progressBySlug = allProgressMap.value
      val perSeriesLists = coroutineScope {
        mix.seriesList
          .take(6)
          .map { series ->
            async {
              try {
                val detail =
                  seriesDetailCache[series.slug]
                    ?: if (prefs.offlineModeEnabled) {
                      buildOfflineSeriesDetail(series.slug, series)
                    } else
                      if (
                          YouTubeSpokenClient.isYouTubeSlug(series.slug) ||
                            inferSourceTypeFromSlug(series.slug, series.sourceType) !=
                              ContentSource.OSHO_WORLD
                        ) {
                          youtubeClient.fetchDetail(series.slug)
                        } else {
                          client.fetchSeriesDetail(series.slug)
                        }
                        ?.also { fetched ->
                          if (fetched.episodes.isNotEmpty())
                            seriesDetailCache[series.slug] = fetched
                        }
                val eps = detail?.episodes.orEmpty()
                if (eps.isEmpty()) emptyList()
                else {
                  val resumeEp =
                    eps
                      .filter { ep ->
                        val p = progressBySlug[ep.slug]
                        p != null && !p.isCompleted && p.positionMs > 0L
                      }
                      .maxByOrNull { progressBySlug[it.slug]?.lastPlayedAt ?: 0L }
                  val unplayed =
                    eps.filter { ep ->
                      ep.slug != resumeEp?.slug && progressBySlug[ep.slug]?.isCompleted != true
                    }
                  buildList {
                      if (resumeEp != null) add(resumeEp)
                      addAll(unplayed.take(if (resumeEp != null) 2 else 3))
                      if (isEmpty()) addAll(eps.take(3))
                    }
                    .distinctBy { it.slug }
                    .take(3)
                }
              } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
              } catch (_: Exception) {
                emptyList()
              }
            }
          }
          .map { it.await() }
      }
      // Interleave round-robin across series for a true mix feel (up to 15 tracks).
      val interleaved = mutableListOf<DiscourseEpisode>()
      val seenEpSlugs = HashSet<String>()
      for (round in 0 until 3) {
        for (bucket in perSeriesLists) {
          val ep = bucket.getOrNull(round) ?: continue
          if (seenEpSlugs.add(ep.slug)) {
            interleaved.add(ep)
            if (interleaved.size >= 15) return@withContext interleaved
          }
        }
      }
      interleaved
    }

  fun updateSearchQuery(q: String) {
    _searchQuery.value = q
    searchJob?.cancel()
    instantSearchJob?.cancel()
    quoteDebounceJob?.cancel()
    loadMoreSearchJob?.cancel()
    val gen = ++activeSearchGeneration
    val trimmed = q.trim()
    if (trimmed.contains(':') || trimmed.contains('.') || trimmed.contains('/') || trimmed.startsWith("@")) {
      viewModelScope.launch {
        val parsed = withContext(Dispatchers.Default) { youtubeClient.parseExternalTarget(trimmed) }
        if (gen == activeSearchGeneration) _pastedLinkTarget.value = parsed
      }
    } else {
      _pastedLinkTarget.value = null
    }
    _isLoadingMoreSearch.value = false
    if (trimmed.isBlank()) {
      _searchResults.value = emptyList()
      _youtubeSearchItems.value = emptyList()
      _cadenceLibraryMatches.value = emptyList()
      _quoteResults.value = emptyList()
      _searchSuggestions.value = emptyList()
      _searchSpellCorrection.value = null
      searchContinuationToken = null
      _hasMoreSearchResults.value = false
      _searchError.value = null
      _isSearching.value = false
      return
    }
    if (_searchLanguage.value != "quotes") {
      instantSearchJob =
        viewModelScope.launch {
          val instant =
            withContext(Dispatchers.Default) {
              computeInstantLocalResults(trimmed, _searchLanguage.value)
            }
          val ftsSeries =
            if (trimmed.length >= 2) {
              withContext(Dispatchers.IO) {
                val ftsTokens =
                  trimmed
                    .split(whitespaceSplitRegex)
                    .map { it.replace(nonAlphaNumFtsRegex, "") }
                    .filter { it.isNotBlank() }
                if (ftsTokens.isEmpty()) emptyList()
                else {
                  val ftsQuery = ftsTokens.joinToString(" ") { "${it}*" }
                  runCatching { dao.searchAllCachedEpisodesFts(ftsQuery, limit = 16) }
                    .getOrDefault(emptyList())
                    .map { ep ->
                      DiscourseSeries(
                        slug = ep.slug,
                        title = ep.title,
                        language = ep.language.ifBlank { ep.seriesTitle },
                        episodeCount = 1,
                        imageUrl = ep.imageUrl,
                        sourceType =
                          runCatching { ContentSource.valueOf(ep.sourceType) }
                            .getOrDefault(
                              if (YouTubeSpokenClient.isYouTubeSlug(ep.slug))
                                ContentSource.YOUTUBE_VIDEO
                              else ContentSource.OSHO_WORLD
                            ),
                        channelId =
                          ep.seriesSlug.removePrefix("ytch:").takeIf {
                            ep.seriesSlug.startsWith("ytch:")
                          },
                        channelName = ep.seriesTitle,
                      )
                    }
                }
              }
            } else emptyList()
          if (gen == activeSearchGeneration) {
            val combinedLocal =
              if (ftsSeries.isEmpty()) instant
              else mergeSearchResultsPreferArtwork(instant, ftsSeries)
            _cadenceLibraryMatches.value =
              combinedLocal.filter { matchesStrongCadenceHit(trimmed, it) }.take(8)
            if (prefs.offlineModeEnabled || _searchDownloadedOnly.value) {
              _searchResults.value = combinedLocal
            }
          }
        }
    }
    // Fast unfiltered YouTube autocomplete suggestions (quote transcript search deferred until submit/chip tap)
    if (trimmed.length >= 2) {
      quoteDebounceJob =
        viewModelScope.launch {
          delay(130L)
          val suggestDeferred =
            async(Dispatchers.IO) {
              if (
                !prefs.offlineModeEnabled &&
                  !_searchDownloadedOnly.value &&
                  _searchLanguage.value != "quotes"
              ) {
                runCatching {
                    youtubeClient.fetchSearchSuggestions(trimmed, spokenOnly = _searchSpokenOnly.value)
                  }
                  .getOrDefault(emptyList())
              } else emptyList()
            }
          val suggestions = suggestDeferred.await()
          if (gen == activeSearchGeneration) {
            _searchSuggestions.value = suggestions
          }
        }
    } else {
      _searchSuggestions.value = emptyList()
    }
    _isSearching.value = false
  }

  private fun matchesStrongCadenceHit(query: String, item: DiscourseSeries): Boolean {
    val tokens =
      query
        .lowercase()
        .split(whitespaceSplitRegex)
        .map { it.trim() }
        .filter { it.length >= 2 }
    if (tokens.isEmpty()) return false
    val hay = "${item.title} ${item.channelName.orEmpty()}".lowercase()
    return item.title.contains(query, ignoreCase = true) ||
      tokens.all { tok -> hay.contains(tok) }
  }

  fun setSearchDownloadedOnly(enabled: Boolean) {
    _searchDownloadedOnly.value = enabled
    val q = _searchQuery.value.trim()
    val lang = _searchLanguage.value
    if (q.isNotBlank()) {
      viewModelScope.launch {
        val computed = withContext(Dispatchers.Default) { computeInstantLocalResults(q, lang) }
        if (_searchQuery.value.trim() == q && _searchDownloadedOnly.value == enabled) {
          _searchResults.value = computed
        }
      }
    }
  }

  fun setSearchLengthFilter(filter: String) {
    _searchLengthFilter.value = filter
    val q = _searchQuery.value.trim()
    val lang = _searchLanguage.value
    val raw = _rawSearchResults.value
    if (q.isNotBlank()) {
      viewModelScope.launch {
        val computed =
          withContext(Dispatchers.Default) {
            if (raw.isNotEmpty() && !prefs.offlineModeEnabled && !_searchDownloadedOnly.value) {
              rankSearchResults(q, raw.filter { matchesSearchLengthFilter(it.episodeCount, filter) })
            } else {
              computeInstantLocalResults(q, lang)
            }
          }
        if (_searchQuery.value.trim() == q && _searchLengthFilter.value == filter) {
          _searchResults.value = computed
        }
      }
    }
  }

  private fun matchesSearchLengthFilter(episodeCount: Int, filter: String): Boolean =
    com.oshostream.app.ui.util.SearchAndHomePolicies.matchesSeriesLength(episodeCount, filter)

  fun togglePinSearchQuery(queryText: String) {
    val clean = queryText.trim()
    if (clean.isBlank()) return
    val cur = _pinnedSearches.value.toMutableList()
    if (cur.any { it.equals(clean, ignoreCase = true) }) {
      cur.removeAll { it.equals(clean, ignoreCase = true) }
      showMessage("Unpinned \"$clean\"")
    } else {
      cur.add(0, clean)
      showMessage("Pinned \"$clean\"")
    }
    val capped = cur.distinct().take(6)
    _pinnedSearches.value = capped
    prefs.pinnedSearchQueries = capped
  }

  fun submitSearch(saveHistory: Boolean = true) {
    val q = _searchQuery.value.trim()
    searchJob?.cancel()
    quoteDebounceJob?.cancel()
    _searchSuggestions.value = emptyList()
    val gen = ++activeSearchGeneration
    if (q.isBlank()) {
      _isSearching.value = false
      return
    }
    if (_searchLanguage.value != "quotes") {
      instantSearchJob?.cancel()
      instantSearchJob =
        viewModelScope.launch {
          val instant =
            withContext(Dispatchers.Default) {
              computeInstantLocalResults(q, _searchLanguage.value)
            }
          if (gen == activeSearchGeneration && instant.isNotEmpty()) {
            _searchResults.value = mergeSearchResultsPreferArtwork(instant, _searchResults.value)
          }
        }
    }
    if (prefs.offlineModeEnabled || _searchDownloadedOnly.value) {
      if (saveHistory && q.length >= 2) {
        viewModelScope.launch(Dispatchers.IO) {
          dao.upsertSearchHistory(SearchHistoryEntity(q))
          enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SEARCH_HISTORY, q, false)
        }
      }
      _isSearching.value = false
      return
    }
    _isSearching.value = true
    searchJob =
      viewModelScope.launch { executeSearch(q, saveHistory = saveHistory, generation = gen) }
  }

  fun recordSearchEngagement() {
    val clean = _searchQuery.value.trim()
    if (clean.length >= 3) {
      viewModelScope.launch(Dispatchers.IO) {
        runCatching {
          dao.upsertSearchHistory(SearchHistoryEntity(clean))
          enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SEARCH_HISTORY, clean, false)
        }
      }
    }
  }

  fun recordSearchEntityHit(item: DiscourseSeries, isDirectPlay: Boolean = false) {
    val updated =
      (listOf(item) + _recentSearchEntities.value.filterNot { it.slug == item.slug }).take(12)
    _recentSearchEntities.value = updated
    val cleanQ = _searchQuery.value.trim()
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        prefs.recentSearchEntitiesJson =
          quoteJson.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(DiscourseSeries.serializer()),
            updated,
          )
      }
      runCatching {
        if (cleanQ.length >= 3) {
          dao.upsertSearchHistory(SearchHistoryEntity(cleanQ))
          enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SEARCH_HISTORY, cleanQ, false)
        }
        if (isDirectPlay) {
          val cal = java.util.Calendar.getInstance()
          val nowMs = System.currentTimeMillis()
          dao.insertListeningEvent(
            ListeningEventEntity(
              episodeSlug = item.slug,
              seriesSlug =
                item.channelId?.takeIf { it.isNotBlank() }?.let { "ytch:$it" } ?: item.slug,
              language = item.language,
              hourOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY),
              durationMs = 1_800_000L,
              listenedMs = 90_000L,
              completed = false,
              recordedAt = nowMs,
              signalType = "search_engaged",
              creatorKey = item.channelName ?: item.title,
            )
          )
          enqueueCloudSyncMutation(
            CloudSyncEngine.TYPE_EVENT,
            CloudSyncEngine.eventUid(nowMs, item.slug),
            false,
          )
          scheduleRecommendationRecompute(delayMs = 1500L)
        }
      }
    }
  }

  fun removeRecentSearchEntity(slug: String) {
    val updated = _recentSearchEntities.value.filterNot { it.slug == slug }
    _recentSearchEntities.value = updated
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        prefs.recentSearchEntitiesJson =
          quoteJson.encodeToString(
            kotlinx.serialization.builtins.ListSerializer(DiscourseSeries.serializer()),
            updated,
          )
      }
    }
  }

  fun explainSearchMatch(item: DiscourseSeries): String {
    val q = _searchQuery.value.trim()
    val chId = item.channelId ?: item.slug.removePrefix("ytch:")
    val sourceLabel =
      when {
        item.sourceType == ContentSource.OSHO_WORLD -> "Osho archive"
        followedChannelIds.value.contains(chId) -> "From a channel you follow"
        item.slug.startsWith("rss:") -> "Podcast feed"
        else -> "Spoken catalog"
      }
    val exactMatch =
      if (q.isNotBlank() && item.title.contains(q, true)) "Title matches \"$q\""
      else "Related topic"
    return "$sourceLabel • $exactMatch"
  }

  fun toggleSearchPreviewClip(ep: DiscourseEpisode) {
    playerController.togglePreviewClip(
      com.oshostream.app.data.local.LecturePreviewCard(
        episode = ep,
        synopsis = ep.seriesTitle,
        previewStartMs = 0L,
        previewDurationMs = 30_000L,
        reasonTag = "Preview",
      )
    )
  }

  private fun normalizePhonetic(raw: String): String {
    return raw
      .lowercase()
      .replace("geeta", "gita")
      .replace("mahageeta", "mahagita")
      .replace("ashtavakra", "astavakra")
      .replace("astawakra", "astavakra")
      .replace("sarvapriyanand", "sarvapriyananda")
      .replace("vivekanand", "vivekananda")
      .replace("chanakya", "chankya")
      .replace("dostoyevsky", "dostoevsky")
      .replace("shopenhauer", "schopenhauer")
      .replace("neitzsche", "nietzsche")
      .replace("carl young", "carljung")
      .replace("dhyan", "meditation")
      .replace("krishn", "krishna")
      .replace("buddh", "buddha")
      .replace("sannyas", "sanyas")
      .replace("shanti", "peace")
      .replace("darshan", "philosophy")
      .replace("ee", "i")
      .replace("oo", "u")
      .replace("aa", "a")
      .replace("dh", "d")
      .replace("bh", "b")
      .replace("th", "t")
      .replace("sh", "s")
      .replace("ph", "f")
      .replace(dupAlphaRegex, "$1")
      .replace(nonPhoneticRegex, "")
  }

  private fun fuzzyMatches(text: String, query: String): Boolean {
    val low = text.lowercase()
    val qLow = query.lowercase()
    if (low.contains(qLow)) return true
    val normText = normalizePhonetic(low)
    val normQuery = normalizePhonetic(qLow)
    if (normQuery.length >= 3 && normText.contains(normQuery)) return true
    if (qLow.length >= 4) {
      val words = low.split(whitespaceSplitRegex).filter { it.length >= 4 }
      val allowedDiffs = if (qLow.length >= 6) 2 else 1
      for (w in words) {
        if (kotlin.math.abs(w.length - qLow.length) <= allowedDiffs) {
          var diffs = 0
          val minLen = minOf(w.length, qLow.length)
          for (i in 0 until minLen) {
            if (w[i] != qLow[i]) diffs++
            if (diffs > allowedDiffs) break
          }
          diffs += kotlin.math.abs(w.length - qLow.length)
          if (diffs <= allowedDiffs) return true
        }
      }
    }
    return false
  }

  private fun matchesPreindexedEntry(
    entry: LocalSearchIndexEntry,
    qLow: String,
    normQuery: String,
  ): Boolean {
    if (entry.searchLower.contains(qLow)) return true
    if (normQuery.length >= 3 && entry.searchPhonetic.contains(normQuery)) return true
    if (qLow.length >= 4) {
      val allowedDiffs = if (qLow.length >= 6) 2 else 1
      for (w in entry.wordsLower) {
        if (kotlin.math.abs(w.length - qLow.length) <= allowedDiffs) {
          var diffs = 0
          val minLen = minOf(w.length, qLow.length)
          for (i in 0 until minLen) {
            if (w[i] != qLow[i]) diffs++
            if (diffs > allowedDiffs) break
          }
          diffs += kotlin.math.abs(w.length - qLow.length)
          if (diffs <= allowedDiffs) return true
        }
      }
    }
    return false
  }

  private fun getOrBuildLocalSearchIndex(): List<LocalSearchIndexEntry> {
    val catalogPool = _fullSeriesList.value.ifEmpty { _seriesList.value }
    val recs = _recommendations.value
    val followed = followedChannels.value
    val sig =
      "${catalogPool.size}:${recs.audiobookPicks.size}:${recs.discoveredShows.size}:${recs.ytmPodcastShows.size}:${recs.personalYouTubeFeed.size}:${recs.channelPicks.size}:${followed.size}"
    cachedLocalSearchIndex
      ?.takeIf { it.first == sig }
      ?.let {
        return it.second
      }

    fun toEntry(
      s: DiscourseSeries,
      bucket: String,
      langOverride: String = s.language,
    ): LocalSearchIndexEntry {
      val combined = buildString {
        append(s.title).append(' ')
        append(s.language).append(' ')
        if (!s.channelName.isNullOrBlank()) append(s.channelName).append(' ')
        if (s.tags.isNotEmpty()) append(s.tags.joinToString(" "))
      }
      val lower = combined.lowercase()
      val words = lower.split(whitespaceSplitRegex).filter { it.length >= 4 }
      return LocalSearchIndexEntry(
        series = s,
        bucket = bucket,
        langLower = langOverride.lowercase(),
        searchLower = lower,
        searchPhonetic = normalizePhonetic(lower),
        wordsLower = words,
      )
    }

    val entries = ArrayList<LocalSearchIndexEntry>(catalogPool.size + 120)
    followed.forEach { fl ->
      entries +=
        toEntry(
          DiscourseSeries(
            slug = "ytch:${fl.channelId}",
            title = fl.channelName,
            language = "Following • Podcast & Channel",
            episodeCount = 0,
            imageUrl =
              fl.avatarUrl?.takeIf { it.isNotBlank() }
                ?: youtubeClient.getCachedChannelAvatar(fl.channelId),
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            channelId = fl.channelId,
            channelName = fl.channelName,
          ),
          bucket = "channel",
        )
    }
    recs.channelPicks.forEach { entries += toEntry(it, "channel") }
    YouTubeSpokenClient.CURATED_CHANNELS.forEach { cur ->
      entries +=
        toEntry(
          DiscourseSeries(
            slug = "ytch:${cur.channelHandleOrId}",
            title = cur.title,
            language = "${cur.language.replaceFirstChar { it.uppercase() }} • ${cur.subtitle}",
            episodeCount = 0,
            imageUrl = youtubeClient.getCachedChannelAvatar(cur.channelHandleOrId),
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            channelId = cur.channelHandleOrId,
            channelName = cur.title,
          ),
          bucket = "channel",
          langOverride = cur.language,
        )
    }
    recs.discoveredShows.forEach { entries += toEntry(it, "show") }
    recs.ytmPodcastShows.forEach { entries += toEntry(it, "show") }
    recs.personalYouTubeFeed.forEach { ep ->
      entries +=
        toEntry(
          DiscourseSeries(
            slug = ep.slug,
            title = ep.title,
            language = ep.durationText.ifBlank { ep.language },
            episodeCount = 1,
            imageUrl = ep.imageUrl,
            sourceType = ContentSource.YOUTUBE_VIDEO,
            channelId = ep.creatorHandle.ifBlank { null },
            channelName = ep.seriesTitle,
          ),
          bucket = "episode",
        )
    }
    recs.audiobookPicks.forEach { entries += toEntry(it, "book") }
    YouTubeSpokenClient.curatedAudiobooksForLanguage("all").forEach {
      entries += toEntry(it, "book")
    }
    catalogPool.forEach { entries += toEntry(it, "osho") }

    val deduped = entries.distinctBy { it.series.slug }
    cachedLocalSearchIndex = sig to deduped
    return deduped
  }

  private fun computeInstantLocalResults(query: String, langFilter: String): List<DiscourseSeries> {
    val q = query.trim().lowercase()
    if (q.isBlank() || langFilter == "quotes") return emptyList()
    if (_searchDownloadedOnly.value || prefs.offlineModeEnabled) {
      val downloaded = allDownloads.value
      val matchingSeries =
        downloaded
          .filter { fuzzyMatches("${it.episodeTitle} ${it.seriesTitle}", q) }
          .groupBy { it.seriesSlug }
          .map { (sSlug, eps) ->
            val firstDl = eps.first()
            DiscourseSeries(
              slug = sSlug,
              title = firstDl.seriesTitle,
              language =
                if (eps.size == 1) "1 episode downloaded" else "${eps.size} episodes downloaded",
              episodeCount = eps.size,
              imageUrl = eps.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl,
              sourceType = inferSourceTypeFromSlug(sSlug),
            )
          }
      return matchingSeries.take(24)
    }
    val qNorm = normalizePhonetic(q)
    val lengthFilter = _searchLengthFilter.value
    val indexEntries = getOrBuildLocalSearchIndex()
    val matchedFromIndex =
      indexEntries
        .asSequence()
        .filter { entry ->
          when (langFilter) {
            "audiobooks" -> entry.bucket == "book"
            "channels" -> entry.bucket == "channel" || entry.bucket == "show"
            "hindi",
            "english" ->
              when (entry.bucket) {
                "channel" ->
                  entry.langLower.contains(langFilter) ||
                    !entry.series.language.startsWith("Hindi", true) &&
                      !entry.series.language.startsWith("English", true)
                "book" -> entry.langLower.contains(langFilter) || entry.langLower == "audiobook"
                "osho" -> entry.langLower == langFilter
                else -> true
              }
            else -> true
          }
        }
        .filter { matchesSearchLengthFilter(it.series.episodeCount, lengthFilter) }
        .filter { matchesPreindexedEntry(it, q, qNorm) }
        .map { it.series }
        .toList()
    val instantRss =
      searchRssClient
        .searchCachedRssContent(q)
        .let { rss ->
          when (langFilter) {
            "audiobooks" -> rss.filter { it.sourceType == ContentSource.YOUTUBE_PLAYLIST }
            "channels" -> rss.filter { it.sourceType == ContentSource.YOUTUBE_CHANNEL }
            else -> rss
          }
        }
        .filter { matchesSearchLengthFilter(it.episodeCount, lengthFilter) }
    val combined = (matchedFromIndex + instantRss).distinctBy { it.slug }
    return rankSearchResults(q, combined).take(24)
  }

  private fun rankSearchResults(
    query: String,
    items: List<DiscourseSeries>,
  ): List<DiscourseSeries> {
    if (items.isEmpty()) return emptyList()
    val qLow = query.trim().lowercase()
    val qTokens = qLow.split(whitespaceSplitRegex).filter { it.length >= 2 }
    val followedIds = followedChannelIds.value
    val savedSet = savedSeriesSlugs.value
    val pCtx = buildCurrentPersonalizationContext()
    return items
      .filterNot {
        HomeScoringRanker.isSeriesExcluded(it, pCtx, allowCompletedBooksFallback = true)
      }
      .sortedByDescending { item ->
        val titleLow = item.title.lowercase()
        val chLow = item.channelName?.lowercase().orEmpty()
        val chId = item.channelId ?: item.slug.removePrefix("ytch:")
        var score = 0f
        if (titleLow == qLow) score += 55f
        else if (titleLow.startsWith(qLow)) score += 32f
        else if (titleLow.contains(qLow)) score += 20f
        if (chLow == qLow) score += 45f else if (chLow.startsWith(qLow)) score += 24f
        if (qTokens.isNotEmpty()) {
          val hay = "$titleLow $chLow ${item.language.lowercase()}"
          val hits = qTokens.count { hay.contains(it) }
          score += (hits.toFloat() / qTokens.size.toFloat()) * 26f
          if (hits == qTokens.size) {
            score += if (item.sourceType == ContentSource.YOUTUBE_PLAYLIST) 22f else 12f
          }
        }
        val isTier0 =
          item.sourceType == ContentSource.OSHO_WORLD ||
            item.slug.startsWith("rss:") ||
            followedIds.contains(chId) ||
            YouTubeSpokenClient.isCuratedHandle(chId)
        if (isTier0) score += 18f
        if (
          item.sourceType == ContentSource.YOUTUBE_PLAYLIST &&
            com.oshostream.app.data.local.SpokenContentPurityGate.isSuspectedFanCompilationPlaylist(
              item.title,
              item.channelName.orEmpty(),
            )
        ) {
          score -= 18f
        }
        if (item.slug in savedSet || followedIds.contains(chId)) score += 12f
        if (item.sourceType == ContentSource.YOUTUBE_CHANNEL && qTokens.size <= 2) score += 6f
        val eval =
          com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
            title = item.title,
            uploader = item.channelName.orEmpty(),
            episodeCount =
              item.episodeCount.coerceAtLeast(
                if (item.sourceType == ContentSource.YOUTUBE_CHANNEL) 4 else 1
              ),
            isTrustedTier0 = isTier0,
          )
        score += eval.spokenQualityScore * 14f
        if (!eval.isClean && !isTier0) score -= 25f
        val personalBoost =
          HomeScoringRanker.computePersonalizationBoost(
            title = item.title,
            creator = item.channelName.orEmpty(),
            language = item.language,
            creatorId = chId,
            ctx = pCtx,
          )
        score += personalBoost * 16f
        if (HomeScoringRanker.isSeriesExcluded(item, pCtx, allowCompletedBooksFallback = false)) {
          score -= 22f
        }
        score
      }
  }

  private fun mergeSearchResultsPreferArtwork(
    vararg lists: List<DiscourseSeries>
  ): List<DiscourseSeries> {
    val merged = LinkedHashMap<String, DiscourseSeries>()
    for (list in lists) {
      for (item in list) {
        val existing = merged[item.slug]
        if (existing == null) {
          merged[item.slug] = item
        } else if (existing.imageUrl.isNullOrBlank() && !item.imageUrl.isNullOrBlank()) {
          merged[item.slug] = existing.copy(imageUrl = item.imageUrl)
        }
      }
    }
    return merged.values.toList()
  }

  private suspend fun executeSearch(
    q: String,
    saveHistory: Boolean = true,
    generation: Long = activeSearchGeneration,
  ) {
    val trimmed = q.trim()
    if (trimmed.isBlank()) {
      if (generation == activeSearchGeneration) _isSearching.value = false
      return
    }
    _isSearching.value = true
    _searchError.value = null
    loadMoreSearchJob?.cancel()
    _isLoadingMoreSearch.value = false
    searchContinuationToken = null
    _hasMoreSearchResults.value = false
    _searchSpellCorrection.value = null
    try {
      if (saveHistory && trimmed.length >= 3) {
        dao.upsertSearchHistory(SearchHistoryEntity(trimmed))
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SEARCH_HISTORY, trimmed, false)
        scheduleRecommendationRecompute(delayMs = 1500L)
      }
      val lang = _searchLanguage.value
      val lenFilter = _searchLengthFilter.value
      val qTokens = trimmed.lowercase().split(whitespaceSplitRegex).filter { it.length >= 2 }
      val dbShows =
        runCatching {
            val exactDb = dao.searchDiscoveredShows(trimmed, 12)
            val tokenDb =
              if (qTokens.size >= 2) {
                dao.getDiscoveredShows(200).filter { ent ->
                  val hay = "${ent.title} ${ent.parentChannelName} ${ent.topicTagsCsv}".lowercase()
                  qTokens.all { tok -> hay.contains(tok) }
                }
              } else emptyList()
            (exactDb + tokenDb).distinctBy { it.playlistSlug }.map { it.toDiscourseSeries() }
          }
          .getOrDefault(emptyList())
      val instantLocal =
        mergeSearchResultsPreferArtwork(computeInstantLocalResults(trimmed, lang), dbShows)
      if (generation == activeSearchGeneration) {
        _cadenceLibraryMatches.value =
          instantLocal.filter { matchesStrongCadenceHit(trimmed, it) }.take(8)
        if (instantLocal.isNotEmpty()) {
          val quickLocal =
            rankSearchResults(
              trimmed,
              instantLocal.filter { matchesSearchLengthFilter(it.episodeCount, lenFilter) },
            )
          _rawSearchResults.value = instantLocal
          _searchResults.value = quickLocal
        }
      }
      when (lang) {
        "quotes" -> {
          val quotes = searchQuotesInTranscripts(trimmed)
          if (generation == activeSearchGeneration) {
            _quoteResults.value = quotes
            _rawSearchResults.value = emptyList()
            _searchResults.value = emptyList()
            _youtubeSearchItems.value = emptyList()
          }
        }
        "audiobooks" -> {
          coroutineScope {
            var remoteFailed = 0
            val emitLock = kotlinx.coroutines.sync.Mutex()
            var libAccum = emptyList<DiscourseSeries>()
            var ytAccum = emptyList<DiscourseSeries>()
            suspend fun emitProgressive() {
              emitLock.withLock {
                if (generation != activeSearchGeneration) return@withLock
                val rawMerged = mergeSearchResultsPreferArtwork(instantLocal, libAccum, ytAccum)
                val filtered =
                  rawMerged.filter { matchesSearchLengthFilter(it.episodeCount, lenFilter) }
                val merged = rankSearchResults(trimmed, filtered)
                _rawSearchResults.value = rawMerged
                _searchResults.value = merged
                _quoteResults.value = emptyList()
              }
            }
            val ytJob = launch {
              ytAccum =
                try {
                  youtubeClient.search(trimmed, YouTubeFilterMode.AUDIOBOOKS, "all")
                } catch (e: kotlinx.coroutines.CancellationException) {
                  throw e
                } catch (_: Exception) {
                  remoteFailed++
                  emptyList()
                }
              emitProgressive()
            }
            val libJob = launch {
              libAccum =
                try {
                  searchRssClient.searchLibriVoxBooks(trimmed, limit = 6)
                } catch (e: kotlinx.coroutines.CancellationException) {
                  throw e
                } catch (_: Exception) {
                  remoteFailed++
                  emptyList()
                }
              emitProgressive()
            }
            ytJob.join()
            libJob.join()
            if (generation == activeSearchGeneration) {
              val current = _searchResults.value
              if (remoteFailed >= 2 && current.isEmpty()) {
                _searchError.value = "Could not load online audiobooks right now."
              } else if (remoteFailed > 0) {
                _searchError.value = "Some audiobook sources couldn't refresh."
              }
              prewarmTopSearchResults(current)
            }
          }
        }
        "channels" -> {
          var failed = false
          val remote =
            try {
              youtubeClient.search(trimmed, YouTubeFilterMode.CHANNELS, "all")
            } catch (e: kotlinx.coroutines.CancellationException) {
              throw e
            } catch (_: Exception) {
              failed = true
              emptyList()
            }
          if (generation == activeSearchGeneration) {
            val rawMerged = mergeSearchResultsPreferArtwork(instantLocal, remote)
            val merged =
              rankSearchResults(
                trimmed,
                rawMerged.filter { matchesSearchLengthFilter(it.episodeCount, lenFilter) },
              )
            _rawSearchResults.value = rawMerged
            _searchResults.value = merged
            _quoteResults.value = emptyList()
            if (failed) {
              _searchError.value =
                if (merged.isEmpty()) {
                  "Could not search online channels right now."
                } else {
                  "Online channel search couldn't refresh."
                }
            }
            prewarmTopSearchResults(merged)
          }
        }
        else -> {
          coroutineScope {
            val spokenOnly = _searchSpokenOnly.value
            val options = _searchOptions.value
            val effectiveYtQuery =
              if (
                lang == "hindi" &&
                  !trimmed.contains("hindi", ignoreCase = true) &&
                  trimmed.none { it in '\u0900'..'\u097F' }
              ) {
                "$trimmed hindi"
              } else {
                trimmed
              }
            var ytPage = YouTubeSearchPageResult()
            var ytFailed = false
            val ytJob = launch {
              try {
                ytPage =
                  youtubeClient.searchYouTubePage(
                    query = effectiveYtQuery,
                    options = options,
                    continuation = null,
                    spokenOnly = spokenOnly,
                  )
              } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
              } catch (_: Exception) {
                ytFailed = true
              }
              if (generation == activeSearchGeneration) {
                _youtubeSearchItems.value = ytPage.orderedItems
                _searchSpellCorrection.value = ytPage.spellCorrection
                searchContinuationToken = ytPage.continuationToken
                _hasMoreSearchResults.value = !ytPage.continuationToken.isNullOrBlank()
                val ytLegacy = ytPage.toLegacySeriesList()
                val combinedLegacy =
                  if (ytLegacy.isNotEmpty()) ytLegacy else instantLocal
                _rawSearchResults.value = combinedLegacy
                _searchResults.value =
                  if (ytLegacy.isNotEmpty()) ytLegacy else rankSearchResults(trimmed, instantLocal)
              }
            }
            val cadenceJob = launch {
              val oshoAccum =
                runCatching {
                    val catalog = client.searchCatalog(trimmed, lang)
                    when (lang) {
                      "hindi",
                      "english" -> catalog.filter { it.language.equals(lang, ignoreCase = true) }
                      else -> catalog
                    }
                  }
                  .getOrDefault(emptyList())
              val libAccum =
                runCatching { searchRssClient.searchLibriVoxBooks(trimmed, limit = 4) }
                  .getOrDefault(emptyList())
              if (generation == activeSearchGeneration) {
                val strongHits =
                  mergeSearchResultsPreferArtwork(instantLocal, oshoAccum, libAccum)
                    .filter { matchesStrongCadenceHit(trimmed, it) }
                    .take(10)
                _cadenceLibraryMatches.value = strongHits
              }
            }
            val quotesJob = launch {
              val quoteHits =
                try {
                  searchQuotesInTranscripts(trimmed).take(6)
                } catch (e: kotlinx.coroutines.CancellationException) {
                  throw e
                } catch (_: Exception) {
                  emptyList()
                }
              if (generation == activeSearchGeneration) {
                _quoteResults.value = quoteHits
              }
            }
            ytJob.join()
            cadenceJob.join()
            quotesJob.join()
            if (generation == activeSearchGeneration) {
              if (ytFailed && _youtubeSearchItems.value.isEmpty() && _cadenceLibraryMatches.value.isEmpty()) {
                _searchError.value =
                  "Could not load search results right now. Check connection and retry."
              }
              prewarmTopSearchResults(_searchResults.value)
            }
          }
        }
      }
    } catch (e: kotlinx.coroutines.CancellationException) {
      throw e
    } catch (_: Exception) {
      if (generation == activeSearchGeneration) {
        _searchError.value = "Search failed. Please retry."
        if (_searchResults.value.isEmpty()) {
          _quoteResults.value = emptyList()
        }
      }
    } finally {
      if (generation == activeSearchGeneration) {
        _isSearching.value = false
      }
    }
  }

  private suspend fun searchQuotesInTranscripts(keyword: String): List<QuoteSearchHit> {
    val ftsTokens =
      keyword
        .split(whitespaceSplitRegex)
        .map { it.replace(nonAlphaNumFtsRegex, "") }
        .filter { it.isNotBlank() }
    val rows =
      if (ftsTokens.isNotEmpty()) {
        val ftsQuery = ftsTokens.joinToString(" ") { "${it}*" }
        runCatching { dao.searchTranscriptQuotesFts(ftsQuery) }
          .getOrElse { dao.searchTranscriptQuotes(keyword) }
      } else {
        dao.searchTranscriptQuotes(keyword)
      }
    val hits = mutableListOf<QuoteSearchHit>()
    for (row in rows) {
      val origin =
        row.sourceOrigin.ifBlank {
          when {
            row.isWordAligned -> "WORD_ALIGNED"
            YouTubeSpokenClient.isYouTubeSlug(row.episodeSlug) -> "OFFICIAL_CAPTIONS"
            else -> "GENERATED_NOTES"
          }
        }
      if (origin == "GENERATED_NOTES") continue
      val lines: List<SyncLine> =
        runCatching { quoteJson.decodeFromString<List<SyncLine>>(row.linesJson) }
          .getOrDefault(emptyList())
      val match = lines.firstOrNull { it.text.contains(keyword, ignoreCase = true) }
      if (match != null) {
        hits.add(
          QuoteSearchHit(
            episodeSlug = row.episodeSlug,
            episodeTitle = row.episodeTitle,
            seriesSlug = row.seriesSlug,
            seriesTitle = row.seriesTitle,
            quoteText = match.text,
            timestampMs = match.startMs,
            sourceOrigin = origin,
          )
        )
      }
    }
    return hits
  }

  fun deleteSearchHistory(q: String) {
    viewModelScope.launch(Dispatchers.IO) {
      dao.deleteSearchHistory(q)
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SEARCH_HISTORY, q, true)
    }
  }

  fun clearAllSearchHistory() {
    _recentSearchEntities.value = emptyList()
    prefs.recentSearchEntitiesJson = ""
    viewModelScope.launch(Dispatchers.IO) {
      dao.clearSearchHistory()
      _pinnedSearches.value.forEach { pinned ->
        dao.upsertSearchHistory(SearchHistoryEntity(pinned))
      }
    }
  }

  fun toggleSaveSeries(series: DiscourseSeries) {
    viewModelScope.launch(Dispatchers.IO) {
      val existing = dao.getSavedSeries(series.slug)
      if (existing != null) {
        dao.unsaveSeries(series.slug)
        dao.deleteFeedForChannel(series.slug)
        if (series.slug.startsWith("ytp:")) {
          dao.upsertDiscoveredShows(
            listOf(
              DiscoveredShowEntity(
                playlistSlug = series.slug,
                parentChannelSlug = series.channelId?.let { "ytch:$it" } ?: series.slug,
                parentChannelName = series.channelName.orEmpty(),
                title = series.title,
                language =
                  com.oshostream.app.data.remote.YouTubeSpokenClient.detectSpokenLanguageHint(
                    "${series.title} ${series.channelName.orEmpty()}"
                  ),
                episodeCount = series.episodeCount,
                imageUrl = series.imageUrl,
                topicTagsCsv = (series.tags + series.subGenres).distinct().joinToString(","),
                affinityScore = 0.40f,
              )
            )
          )
        }
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SAVED_SERIES, series.slug, true)
        dao.clearHomeFeedCache()
        patchHomeRecommendationsForUnfollow(series.slug)
        scheduleRecommendationRecompute(delayMs = 150L, forceRefresh = true)
        showMessage(
          message = "Unfollowed \"${series.title}\"",
          actionLabel = "UNDO",
          onAction = {
            viewModelScope.launch(Dispatchers.IO) {
              dao.saveSeries(existing)
              enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SAVED_SERIES, series.slug, false)
              dao.clearHomeFeedCache()
              scheduleRecommendationRecompute(delayMs = 150L, forceRefresh = true)
            }
          },
        )
      } else {
        dao.saveSeries(
          SavedSeriesEntity(
            seriesSlug = series.slug,
            title = series.title,
            language = series.language,
            episodeCount = series.episodeCount,
            imageUrl = series.imageUrl,
          )
        )
        if (series.slug.startsWith("ytp:")) {
          dao.upsertDiscoveredShows(
            listOf(
              DiscoveredShowEntity(
                playlistSlug = series.slug,
                parentChannelSlug = series.channelId?.let { "ytch:$it" } ?: series.slug,
                parentChannelName = series.channelName.orEmpty(),
                title = series.title,
                language =
                  com.oshostream.app.data.remote.YouTubeSpokenClient.detectSpokenLanguageHint(
                    "${series.title} ${series.channelName.orEmpty()}"
                  ),
                episodeCount = series.episodeCount,
                imageUrl = series.imageUrl,
                topicTagsCsv = (series.tags + series.subGenres).distinct().joinToString(","),
                affinityScore = 1.0f,
              )
            )
          )
        }
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SAVED_SERIES, series.slug, false)
        dao.markImpressionEngaged(series.slug)
        // Immediately sync latest episodes from this followed series to Home ("New from voices & series you follow")
        val initialEps =
          _seriesDetail.value?.takeIf { it.series.slug == series.slug }?.episodes.orEmpty()
        val syncEps =
          initialEps.ifEmpty {
            runCatching {
                kotlinx.coroutines.withTimeoutOrNull(3_500L) {
                  if (YouTubeSpokenClient.isYouTubeSlug(series.slug)) {
                    youtubeClient.fetchDetail(series.slug).episodes
                  } else {
                    client.fetchSeriesDetail(series.slug).episodes
                  }
                }
              }
              .getOrNull()
              .orEmpty()
          }
        val taggedSyncEps =
          syncEps.take(8).map { ep ->
            ep.copy(
              seriesSlug = series.slug,
              recommendationReason = "From followed series ${series.title}",
            )
          }
        if (taggedSyncEps.isNotEmpty()) {
          val feedEntities =
            mapEpisodesToFeedEntities(
              eps = taggedSyncEps,
              channelId = series.slug,
              channelName = series.title,
              fallbackAvatarUrl = series.imageUrl,
              maxCount = 8,
            )
          if (feedEntities.isNotEmpty()) dao.insertChannelFeedItems(feedEntities)
        }
        dao.clearHomeFeedCache()
        patchHomeRecommendationsForFollow(
          addedEpisodes = taggedSyncEps,
          addedShow = series,
        )
        scheduleRecommendationRecompute(delayMs = 150L, forceRefresh = true)
        showMessage("Following \"${series.title}\" — Home sections updated")
      }
    }
  }

  fun playOrToggleEpisodeDirect(
    episode: DiscourseEpisode,
    queue: List<DiscourseEpisode> = emptyList(),
    openVideoMode: Boolean = false,
  ) {
    val cur = playerController.uiState.value.currentEpisode
    if (cur?.slug == episode.slug) {
      if (openVideoMode) {
        playerController.setVideoModeEnabled(true)
      } else {
        playerController.togglePlayPause()
      }
    } else {
      playerController.playEpisode(episode, queue)
      if (openVideoMode) {
        playerController.setVideoModeEnabled(true)
      }
    }
  }

  fun playSeriesDirect(series: DiscourseSeries) {
    val curEp = playerController.uiState.value.currentEpisode
    val matchesActiveSeries =
      curEp != null &&
        (curEp.seriesSlug == series.slug ||
          (!series.channelId.isNullOrBlank() && curEp.seriesSlug == "ytch:${series.channelId}"))
    if (matchesActiveSeries) {
      playerController.togglePlayPause()
      return
    }
    if (series.slug.startsWith("rss_ep:")) {
      val cachedRssEp =
        com.oshostream.app.data.remote.PodcastRssParser.resolveCachedEpisode(series.slug)
      if (cachedRssEp != null) {
        playerController.playEpisode(
          cachedRssEp,
          listOf(cachedRssEp),
          sourceSlug = cachedRssEp.seriesSlug,
          hasMoreInSource = false,
        )
        return
      }
    }
    val cachedDetail = seriesDetailCache[series.slug]
    if (cachedDetail == null && series.slug.startsWith("ytv:")) {
      val directEp =
        DiscourseEpisode(
          slug = series.slug,
          seriesSlug =
            series.channelId?.takeIf { it.isNotBlank() }?.let { "ytch:$it" } ?: series.slug,
          seriesTitle = series.channelName?.takeIf { it.isNotBlank() } ?: series.title,
          title = series.title,
          index = 1,
          durationText = "",
          durationMs = 0L,
          audioUrl = series.slug,
          imageUrl = series.imageUrl,
          sourceType = inferSourceTypeFromSlug(series.slug, series.sourceType),
          creatorHandle = series.channelId.orEmpty(),
        )
      playerController.playEpisode(
        directEp,
        listOf(directEp),
        sourceSlug = series.slug,
        hasMoreInSource = false,
      )
      return
    }
    viewModelScope.launch {
      try {
        val effectiveSource = inferSourceTypeFromSlug(series.slug, series.sourceType)
        val detail =
          cachedDetail
            ?: when {
              series.slug.startsWith("rss:") -> {
                val feedUrl =
                  withContext(Dispatchers.IO) { dao.getFollowedChannel(series.slug)?.channelUrl }
                    ?.takeIf { it.isNotBlank() }
                    ?: series.channelId?.takeIf { it.startsWith("http", true) }
                    ?: com.oshostream.app.data.remote.PodcastRssParser.resolveFeedUrl(series.slug)
                    ?: ""
                app.podcastRssClient
                  .fetchPodcastFeed(feedUrl)
              }
              YouTubeSpokenClient.isYouTubeSlug(series.slug) ||
                effectiveSource != ContentSource.OSHO_WORLD -> {
                youtubeClient.fetchDetail(series.slug)
              }
              else -> {
                client.fetchSeriesDetail(series.slug)
              }
            }.also { fetched ->
              if (fetched.episodes.isNotEmpty()) seriesDetailCache[series.slug] = fetched
            }
        val progressBySlug = allProgressMap.value
        val resumeEp =
          selectLatestResumeTarget(
            seriesSlug = series.slug,
            episodes = detail.episodes,
            progressBySlug = progressBySlug,
            channelId = series.channelId,
          )
        if (resumeEp != null) {
          val isYoutubeChannel =
            series.slug.startsWith("ytch:") || effectiveSource == ContentSource.YOUTUBE_CHANNEL
          val queue =
            if (isYoutubeChannel) {
              listOf(resumeEp)
            } else if (detail.episodes.any { it.slug == resumeEp.slug }) {
              detail.episodes
            } else {
              listOf(resumeEp) + detail.episodes
            }
          playerController.playEpisode(
            episode = resumeEp,
            queue = queue,
            sourceSlug = if (isYoutubeChannel) null else detail.series.slug,
            hasMoreInSource = if (isYoutubeChannel) false else detail.hasMoreEpisodes,
          )
        }
      } catch (_: Exception) {}
    }
  }

  private fun resolveSeedSeries(
    seriesSlug: String,
    explicitSeed: DiscourseSeries?,
  ): DiscourseSeries? {
    if (explicitSeed != null) return explicitSeed
    val rec = _recommendations.value
    val match =
      _fullSeriesList.value.firstOrNull { it.slug == seriesSlug }
        ?: _seriesList.value.firstOrNull { it.slug == seriesSlug }
        ?: rec.audiobookPicks.firstOrNull { it.slug == seriesSlug }
        ?: rec.hindiAudiobooks.firstOrNull { it.slug == seriesSlug }
        ?: rec.englishAudiobooks.firstOrNull { it.slug == seriesSlug }
        ?: rec.audiobookPlaylists.firstOrNull { it.slug == seriesSlug }
        ?: rec.channelPicks.firstOrNull { it.slug == seriesSlug }
        ?: rec.bestOshoCollections.firstOrNull { it.slug == seriesSlug }
        ?: rec.quickListens.firstOrNull { it.slug == seriesSlug }
        ?: rec.deepDives.firstOrNull { it.slug == seriesSlug }
        ?: rec.becauseSeries.firstOrNull { it.slug == seriesSlug }
        ?: _searchResults.value.firstOrNull { it.slug == seriesSlug }
        ?: _cadenceLibraryMatches.value.firstOrNull { it.slug == seriesSlug }
        ?: _youtubeSearchItems.value.firstNotNullOfOrNull { item ->
          when (item) {
            is InnerTubeSearchItem.Channel -> item.series.takeIf { it.slug == seriesSlug }
            is InnerTubeSearchItem.Playlist -> item.series.takeIf { it.slug == seriesSlug }
            is InnerTubeSearchItem.Video -> null
          }
        }
    if (match != null) return match
    savedSeries.value
      .firstOrNull { it.seriesSlug == seriesSlug }
      ?.let { s ->
        return DiscourseSeries(
          slug = s.seriesSlug,
          title = s.title,
          language = s.language,
          episodeCount = s.episodeCount,
          imageUrl = s.imageUrl,
          sourceType = inferSourceTypeFromSlug(s.seriesSlug),
        )
      }
    val chId = seriesSlug.removePrefix("ytch:")
    followedChannels.value
      .firstOrNull { it.channelId == chId }
      ?.let { fc ->
        return DiscourseSeries(
          slug = seriesSlug,
          title = fc.channelName,
          language = "channel",
          episodeCount = 0,
          imageUrl = fc.avatarUrl,
          sourceType = ContentSource.YOUTUBE_CHANNEL,
          channelId = fc.channelId,
          channelName = fc.channelName,
        )
      }
    return null
  }

  fun openSeries(seriesSlug: String, seedSeries: DiscourseSeries? = null) {
    seriesJob?.cancel()
    autoPaginateDetailJob?.cancel()
    channelDeltaJob?.cancel()
    channelSearchJob?.cancel()
    _channelSearchResults.value = emptyList()
    _isSearchingChannel.value = false
    _isSyncingSeriesDelta.value = false
    val resolvedSeed = resolveSeedSeries(seriesSlug, seedSeries)
    _seededSeries.value = resolvedSeed
    val cached = seriesDetailCache[seriesSlug]?.let { mergeSeedSeriesMetadata(it, resolvedSeed) }
    if (cached != null && cached.episodes.isNotEmpty()) {
      _seriesError.value = null
      seriesDetailCache[seriesSlug] = cached
      _seriesDetail.value = cached
      _isLoadingSeries.value = false
      viewModelScope.launch {
        kotlinx.coroutines.delay(180L)
        if (_seriesDetail.value?.series?.slug != seriesSlug) return@launch
        val resumeEp =
          withContext(Dispatchers.Default) {
            selectLatestResumeTarget(
              seriesSlug = seriesSlug,
              episodes = cached.episodes,
              progressBySlug = allProgressMap.value,
              channelId = resolvedSeed?.channelId,
            )
          }
        if (resumeEp != null) {
          val toWarm =
            listOf(resumeEp) + cached.episodes.filter { it.slug != resumeEp.slug }.take(2)
          playerController.prewarmEpisodesBatch(toWarm, maxCount = 3)
        }
      }
      if (YouTubeSpokenClient.isYouTubeSlug(seriesSlug) && !prefs.offlineModeEnabled) {
        launchChannelDeltaSync(seriesSlug)
        launchAutoPaginateDetailIfNeeded(seriesSlug, cached)
      } else if (
        !YouTubeSpokenClient.isYouTubeSlug(seriesSlug) &&
          cached.episodes.any { it.audioUrl.isBlank() }
      ) {
        viewModelScope.launch {
          client.hydrateSeriesEpisodesBackground(seriesSlug, cached.episodes) { updatedEps ->
            val refreshed = cached.copy(episodes = updatedEps)
            seriesDetailCache[seriesSlug] = refreshed
            if (_seriesDetail.value?.series?.slug == seriesSlug) {
              _seriesDetail.value = refreshed
            }
          }
        }
      }
      return
    }
    lateinit var currentJob: Job
    currentJob =
      viewModelScope.launch {
        _isLoadingSeries.value = true
        _seriesError.value = null
        _seriesDetail.value = null
        try {
          if (prefs.offlineModeEnabled) {
            val offlineDetail = buildOfflineSeriesDetail(seriesSlug, resolvedSeed)
            if (offlineDetail != null && offlineDetail.episodes.isNotEmpty()) {
              _seriesDetail.value = offlineDetail
              return@launch
            } else {
              _seriesError.value = "Offline Mode is on — no downloaded tracks found for this series"
              return@launch
            }
          }
          if (YouTubeSpokenClient.isYouTubeSlug(seriesSlug)) {
            val roomHit =
              withContext(Dispatchers.IO) {
                youtubeClient.readCachedSeriesDetailFromRoom(seriesSlug)
              }?.let { mergeSeedSeriesMetadata(it, resolvedSeed) }
            if (roomHit != null && roomHit.episodes.isNotEmpty()) {
              seriesDetailCache[seriesSlug] = roomHit
              _seriesDetail.value = roomHit
              _isLoadingSeries.value = false
              viewModelScope.launch {
                kotlinx.coroutines.delay(160L)
                if (_seriesDetail.value?.series?.slug != seriesSlug) return@launch
                val resumeEp =
                  withContext(Dispatchers.Default) {
                    selectLatestResumeTarget(
                      seriesSlug = seriesSlug,
                      episodes = roomHit.episodes,
                      progressBySlug = allProgressMap.value,
                      channelId = resolvedSeed?.channelId,
                    )
                  }
                if (resumeEp != null) {
                  val toWarm =
                    listOf(resumeEp) + roomHit.episodes.filter { it.slug != resumeEp.slug }.take(2)
                  playerController.prewarmEpisodesBatch(toWarm, maxCount = 3)
                }
              }
              launchChannelDeltaSync(seriesSlug)
              return@launch
            }
          }
          val rawDetail =
            when {
              seriesSlug.startsWith("rss:") -> {
                val feedUrl =
                  withContext(Dispatchers.IO) { dao.getFollowedChannel(seriesSlug)?.channelUrl }
                    ?.takeIf { it.isNotBlank() }
                    ?: resolvedSeed?.channelId?.takeIf { it.startsWith("http", true) }
                    ?: com.oshostream.app.data.remote.PodcastRssParser.resolveFeedUrl(seriesSlug)
                    ?: ""
                app.podcastRssClient
                  .fetchPodcastFeed(feedUrl)
              }
              YouTubeSpokenClient.isYouTubeSlug(seriesSlug) -> youtubeClient.fetchDetail(seriesSlug)
              else -> client.fetchSeriesDetail(seriesSlug)
            }
          val detail = mergeSeedSeriesMetadata(rawDetail, resolvedSeed)
          if (detail.episodes.isNotEmpty()) {
            seriesDetailCache[seriesSlug] = detail
          }
          _seriesDetail.value = detail
          if (YouTubeSpokenClient.isYouTubeSlug(seriesSlug) && !prefs.offlineModeEnabled) {
            launchAutoPaginateDetailIfNeeded(seriesSlug, detail)
          }
          val resumeEp =
            selectLatestResumeTarget(
              seriesSlug = seriesSlug,
              episodes = detail.episodes,
              progressBySlug = allProgressMap.value,
              channelId = resolvedSeed?.channelId,
            )
          if (resumeEp != null) {
            val toWarm =
              listOf(resumeEp) + detail.episodes.filter { it.slug != resumeEp.slug }.take(2)
            playerController.prewarmEpisodesBatch(toWarm, maxCount = 3)
          }
          if (
            !YouTubeSpokenClient.isYouTubeSlug(seriesSlug) &&
              detail.episodes.any { it.audioUrl.isBlank() }
          ) {
            viewModelScope.launch {
              client.hydrateSeriesEpisodesBackground(seriesSlug, detail.episodes) { updatedEps ->
                val refreshed = detail.copy(episodes = updatedEps)
                seriesDetailCache[seriesSlug] = refreshed
                if (_seriesDetail.value?.series?.slug == seriesSlug) {
                  _seriesDetail.value = refreshed
                }
              }
            }
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          if (
            e.cause is kotlinx.coroutines.CancellationException ||
              e.message?.contains("cancel", ignoreCase = true) == true
          ) {
            return@launch
          }
          val fallback = buildOfflineSeriesDetail(seriesSlug, resolvedSeed)
          if (fallback != null && fallback.episodes.isNotEmpty()) {
            _seriesDetail.value = fallback
          } else {
            _seriesError.value = e.message ?: "Could not load discourse series"
          }
        } finally {
          if (seriesJob == currentJob) {
            _isLoadingSeries.value = false
          }
        }
      }
    seriesJob = currentJob
  }

  private fun prewarmHomeTopPicks(rec: HomeRecommendations) {
    if (prefs.offlineModeEnabled) return
    val picks =
      (rec.trendingPodcasts.take(1) +
          rec.channelEpisodes.take(1) +
          rec.standoutOshoEpisodes.take(1))
        .distinctBy { it.slug }
    if (picks.isNotEmpty()) {
      playerController.prewarmEpisodesBatch(picks, maxCount = 3)
    }
  }

  private fun prewarmTopSearchResults(results: List<DiscourseSeries>) {
    if (prefs.offlineModeEnabled) return
    val playableEps =
      results
        .filter { it.slug.startsWith("ytv:") }
        .take(3)
        .map { s ->
          DiscourseEpisode(
            slug = s.slug,
            seriesSlug = s.channelId?.takeIf { it.isNotBlank() }?.let { "ytch:$it" } ?: s.slug,
            seriesTitle = s.channelName?.takeIf { it.isNotBlank() } ?: s.title,
            title = s.title,
            index = 1,
            durationText = "",
            durationMs = 0L,
            audioUrl = s.slug,
            imageUrl = s.imageUrl,
            sourceType = inferSourceTypeFromSlug(s.slug, s.sourceType),
          )
        }
    if (playableEps.isNotEmpty()) {
      playerController.prewarmEpisodesBatch(playableEps, maxCount = 3)
    }
    val topChannelOrPlaylist =
      results.firstOrNull { it.slug.startsWith("ytch:") || it.slug.startsWith("ytp:") }
    if (topChannelOrPlaylist != null) {
      viewModelScope.launch(Dispatchers.IO) {
        runCatching {
          val detail =
            seriesDetailCache[topChannelOrPlaylist.slug]
              ?: youtubeClient.fetchDetail(topChannelOrPlaylist.slug).also {
                if (it.episodes.isNotEmpty()) seriesDetailCache[topChannelOrPlaylist.slug] = it
              }
          detail.episodes.firstOrNull()?.let { firstEp ->
            playerController.prewarmEpisodesBatch(listOf(firstEp), maxCount = 1)
          }
        }
      }
    }
  }

  private fun launchChannelDeltaSync(seriesSlug: String) {
    channelDeltaJob?.cancel()
    channelDeltaJob =
      viewModelScope.launch {
        _isSyncingSeriesDelta.value = true
        try {
          val synced =
            withContext(Dispatchers.IO) {
              runCatching { youtubeClient.deltaSyncChannelDetail(seriesSlug) }.getOrNull()
            }
          if (synced != null && synced.episodes.isNotEmpty()) {
            val mergedSynced = mergeSeedSeriesMetadata(synced, _seededSeries.value)
            seriesDetailCache[seriesSlug] = mergedSynced
            if (_seriesDetail.value?.series?.slug == seriesSlug) {
              _seriesDetail.value = mergedSynced
            }
            launchAutoPaginateDetailIfNeeded(seriesSlug, mergedSynced)
          }
        } finally {
          _isSyncingSeriesDelta.value = false
        }
      }
  }

  fun searchActiveChannel(query: String) {
    val detail = _seriesDetail.value ?: return
    val seriesSlug = detail.series.slug
    channelSearchJob?.cancel()
    val clean = query.trim()
    if (clean.length < 2) {
      _channelSearchResults.value = emptyList()
      _isSearchingChannel.value = false
      return
    }
    channelSearchJob =
      viewModelScope.launch {
        // Phase 1: Instant SQLite FTS4 query across persisted channel episodes (<5ms)
        val ftsTokens =
          clean
            .split(whitespaceSplitRegex)
            .map { it.replace(nonAlphaNumFtsRegex, "") }
            .filter { it.isNotBlank() }
        if (ftsTokens.isNotEmpty()) {
          val ftsQuery = ftsTokens.joinToString(" ") { "${it}*" }
          val ftsRows =
            withContext(Dispatchers.IO) {
              runCatching { dao.searchEpisodesInSeriesFts(seriesSlug, ftsQuery, 80) }
                .getOrDefault(emptyList())
            }
          if (ftsRows.isNotEmpty()) {
            _channelSearchResults.value =
              ftsRows.map { row ->
                DiscourseEpisode(
                  slug = row.slug,
                  seriesSlug = row.seriesSlug,
                  seriesTitle = row.seriesTitle,
                  title = row.title,
                  index = row.episodeIndex,
                  durationText = row.durationText,
                  durationMs = row.durationMs,
                  audioUrl = row.audioUrl,
                  imageUrl = row.imageUrl,
                  description = row.description,
                  language = row.language,
                  sourceType =
                    runCatching { ContentSource.valueOf(row.sourceType) }
                      .getOrDefault(detail.series.sourceType),
                  publishedDate = row.publishedDate,
                  channelAvatarUrl = row.channelAvatarUrl,
                )
              }
          }
        }

        if (
          prefs.offlineModeEnabled || !seriesSlug.startsWith("ytch:") || !detail.hasMoreEpisodes
        ) {
          _isSearchingChannel.value = false
          return@launch
        }
        // Phase 2: Server-side InnerTube / Scoped channel search across full upload history
        _isSearchingChannel.value = true
        delay(300L)
        try {
          val remoteHits =
            withContext(Dispatchers.IO) {
              youtubeClient.searchWithinChannel(
                seriesSlug = seriesSlug,
                query = clean,
                channelNameHint = detail.series.title,
              )
            }
          if (_seriesDetail.value?.series?.slug == seriesSlug && remoteHits.isNotEmpty()) {
            val localCurrent = _channelSearchResults.value
            val seen = localCurrent.map { it.slug }.toHashSet()
            _channelSearchResults.value = localCurrent + remoteHits.filter { seen.add(it.slug) }
          }
        } finally {
          _isSearchingChannel.value = false
        }
      }
  }

  fun prewarmEpisodeOnPressDown(episode: DiscourseEpisode) {
    if (
      prefs.offlineModeEnabled ||
        !app.isUnmetered ||
        !playerController.canRunSpeculativePrewarm()
    ) {
      return
    }
    playerController.prewarmEpisodesBatch(listOf(episode), maxCount = 1)
  }

  /**
   * Aggressive 3-card feed scroll prewarming is disabled per performance policy.
   * Prewarming is restricted to press-down, active resume, and queue-next (Wi-Fi only).
   */
  @Suppress("UNUSED_PARAMETER")
  fun prewarmVisibleEpisodes(episodes: List<DiscourseEpisode>) {
    // Intentionally no-op.
  }

  @Suppress("UNUSED_PARAMETER")
  fun prewarmSearchSeries(results: List<DiscourseSeries>) {
    // Intentionally no-op; tap/press-down triggers targeted prewarm on Wi-Fi.
  }

  private suspend fun buildOfflineSeriesDetail(
    seriesSlug: String,
    seedSeries: DiscourseSeries?,
  ): SeriesDetailResult? {
    val dls = allDownloads.value.filter { it.seriesSlug == seriesSlug }
    val cached =
      kotlinx.coroutines.withContext(Dispatchers.IO) { dao.getEpisodesForSeries(seriesSlug) }
    val eps =
      if (dls.isNotEmpty()) {
        dls.mapIndexed { idx, dl ->
          DiscourseEpisode(
            slug = dl.episodeSlug,
            seriesSlug = dl.seriesSlug,
            seriesTitle = dl.seriesTitle,
            title = dl.episodeTitle,
            index = idx + 1,
            durationText = "",
            durationMs = dl.durationMs,
            audioUrl = dl.audioUrl,
            imageUrl = dl.imageUrl,
            sourceType =
              if (YouTubeSpokenClient.isYouTubeSlug(dl.episodeSlug)) ContentSource.YOUTUBE_VIDEO
              else ContentSource.OSHO_WORLD,
          )
        }
      } else {
        cached.map { c ->
          DiscourseEpisode(
            slug = c.slug,
            seriesSlug = c.seriesSlug,
            seriesTitle = c.seriesTitle,
            title = c.title,
            index = c.episodeIndex,
            durationText = c.durationText,
            durationMs = c.durationMs,
            audioUrl = c.audioUrl,
            imageUrl = c.imageUrl,
            description = c.description,
            language = c.language,
            sourceType =
              if (YouTubeSpokenClient.isYouTubeSlug(c.slug)) ContentSource.YOUTUBE_VIDEO
              else ContentSource.OSHO_WORLD,
          )
        }
      }
    if (eps.isEmpty()) return null
    val s =
      seedSeries
        ?: DiscourseSeries(
          slug = seriesSlug,
          title = eps.first().seriesTitle,
          language = "Offline",
          episodeCount = eps.size,
          imageUrl = eps.first().imageUrl,
        )
    return SeriesDetailResult(series = s, episodes = eps, hasMoreEpisodes = false)
  }

  fun cancelAllDownloads() {
    downloadHelper.cancelAllDownloads()
    showMessage("Cancelled active downloads")
  }

  fun subscribePodcastRssOrOpml(
    rawInput: String,
    onResult: (Boolean, String?) -> Unit = { _, _ -> },
  ) {
    val clean = rawInput.trim()
    if (clean.isBlank()) {
      onResult(false, "Enter a Podcast RSS URL or OPML XML")
      return
    }
    viewModelScope.launch {
      val rssClient = app.podcastRssClient
      if (
        clean.contains("<opml", ignoreCase = true) || clean.contains("<outline", ignoreCase = true)
      ) {
        val feeds =
          runCatching { com.oshostream.app.data.remote.PodcastRssParser.parseOpmlFeeds(clean) }
            .getOrDefault(emptyList())
        if (feeds.isEmpty()) {
          onResult(false, "No valid RSS feed URLs found inside this OPML")
          return@launch
        }
        var addedCount = 0
        feeds.take(12).forEach { (titleHint, url) ->
          val slug = com.oshostream.app.data.remote.PodcastRssParser.seriesSlugForFeedUrl(url)
          val feedRes = runCatching { rssClient.fetchPodcastFeed(url) }.getOrNull()
          val chTitle = feedRes?.series?.title ?: titleHint
          val chArt = feedRes?.series?.imageUrl
          withContext(Dispatchers.IO) {
            dao.followChannel(
              FollowedChannelEntity(
                channelId = slug,
                channelName = chTitle,
                channelUrl = url,
                avatarUrl = chArt,
              )
            )
            enqueueCloudSyncMutation(CloudSyncEngine.TYPE_FOLLOWED_CHANNEL, slug, false)
          }
          addedCount++
        }
        val skipped = (feeds.size - addedCount).coerceAtLeast(0)
        val msg =
          if (skipped > 0) "Subscribed to $addedCount feeds ($skipped skipped)"
          else "Subscribed to $addedCount podcast feeds"
        showMessage(msg)
        onResult(true, null)
      } else {
        val normalizedUrl =
          if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) clean
          else "https://$clean"
        val parsedUri = runCatching { android.net.Uri.parse(normalizedUrl) }.getOrNull()
        if (parsedUri?.host.isNullOrBlank()) {
          onResult(false, "Enter a valid http(s) RSS URL or OPML snippet")
          return@launch
        }
        val result = runCatching { rssClient.fetchPodcastFeed(normalizedUrl) }
        result
          .onSuccess { detail ->
            withContext(Dispatchers.IO) {
              dao.followChannel(
                FollowedChannelEntity(
                  channelId = detail.series.slug,
                  channelName = detail.series.title,
                  channelUrl = normalizedUrl,
                  avatarUrl = detail.series.imageUrl,
                )
              )
              enqueueCloudSyncMutation(
                CloudSyncEngine.TYPE_FOLLOWED_CHANNEL,
                detail.series.slug,
                false,
              )
            }
            seriesDetailCache[detail.series.slug] = detail
            openSeries(detail.series.slug, detail.series)
            showMessage("Subscribed: ${detail.series.title}")
            onResult(true, null)
          }
          .onFailure { err ->
            onResult(false, "Could not load RSS feed (${err.message ?: "invalid XML or offline"})")
          }
      }
    }
  }

  private fun mergeSeedSeriesMetadata(
    detail: SeriesDetailResult,
    seed: DiscourseSeries?,
  ): SeriesDetailResult {
    if (seed == null) return detail
    val s = detail.series
    val genericTitles = setOf("", "podcast & series", "audiobook series", "series")
    val resolvedTitle =
      if (s.title.trim().lowercase() in genericTitles && seed.title.isNotBlank()) seed.title
      else s.title
    val resolvedChannelName =
      if (
        (s.channelName.isNullOrBlank() || s.channelName.trim().lowercase() in genericTitles) &&
          !seed.channelName.isNullOrBlank()
      ) {
        seed.channelName
      } else {
        s.channelName
      }
    val resolvedTotal =
      maxOf(s.totalCatalogCount, s.episodeCount, seed.totalCatalogCount, seed.episodeCount, detail.episodes.size)
    return detail.copy(
      series =
        s.copy(
          title = resolvedTitle,
          channelName = resolvedChannelName,
          channelId = s.channelId ?: seed.channelId,
          imageUrl = s.imageUrl?.takeIf { it.isNotBlank() } ?: seed.imageUrl,
          episodeCount = resolvedTotal,
          totalCatalogCount = resolvedTotal,
        ),
      hasMoreEpisodes =
        detail.hasMoreEpisodes || (resolvedTotal > detail.episodes.size && s.slug.startsWith("ytp:")),
    )
  }

  fun toggleFollowChannel(channelId: String, channelName: String, avatarUrl: String?) {
    viewModelScope.launch(Dispatchers.IO) {
      val existing = dao.getFollowedChannel(channelId)
      if (existing != null) {
        dao.unfollowChannel(channelId)
        dao.deleteFeedForChannel(channelId)
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_FOLLOWED_CHANNEL, channelId, true)
        youtubeClient.enqueueAndFlushTier4Action("SUBSCRIBE", channelId, "false")
        patchHomeRecommendationsForUnfollow(channelId)
        showMessage(
          message = "Unfollowed \"$channelName\"",
          actionLabel = "UNDO",
          onAction = {
            viewModelScope.launch(Dispatchers.IO) {
              dao.followChannel(existing)
              enqueueCloudSyncMutation(CloudSyncEngine.TYPE_FOLLOWED_CHANNEL, channelId, false)
              youtubeClient.enqueueAndFlushTier4Action("SUBSCRIBE", channelId, "true")
              scheduleRecommendationRecompute(delayMs = 500L, forceRefresh = false)
            }
          },
        )
      } else {
        val url =
          if (channelId.startsWith("@")) "https://www.youtube.com/$channelId"
          else "https://www.youtube.com/channel/$channelId"
        dao.followChannel(
          FollowedChannelEntity(
            channelId = channelId,
            channelName = channelName,
            channelUrl = url,
            avatarUrl = avatarUrl,
          )
        )
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_FOLLOWED_CHANNEL, channelId, false)
        youtubeClient.enqueueAndFlushTier4Action("SUBSCRIBE", channelId, "true")
        dao.markImpressionEngaged("ytch:$channelId")
        val initialEps =
          _seriesDetail.value?.takeIf {
            it.series.slug == "ytch:$channelId" || it.series.channelId == channelId
          }?.episodes.orEmpty()
        val syncEps =
          initialEps.ifEmpty {
            runCatching {
                kotlinx.coroutines.withTimeoutOrNull(3_500L) {
                  youtubeClient.fetchDetail("ytch:$channelId").episodes
                }
              }
              .getOrNull()
              .orEmpty()
          }
        val taggedSyncEps =
          syncEps.take(8).map { ep ->
            ep.copy(
              creatorHandle = ep.creatorHandle.ifBlank { channelId },
              recommendationReason = "From $channelName you follow",
            )
          }
        if (taggedSyncEps.isNotEmpty()) {
          val feedEntities =
            mapEpisodesToFeedEntities(
              taggedSyncEps,
              channelId,
              channelName,
              avatarUrl,
              maxCount = 8,
            )
          if (feedEntities.isNotEmpty()) dao.insertChannelFeedItems(feedEntities)
        }
        com.oshostream.app.data.local.SelfLearningBanditEngine.applyCreatorBoostSignal(
          dao = dao,
          creatorKey = channelId,
          alphaDelta = 3.0f,
        )
        val followedChannelSeries =
          DiscourseSeries(
            slug = if (channelId.startsWith("yt")) channelId else "ytch:$channelId",
            title = channelName,
            language = "Following · YouTube",
            episodeCount = taggedSyncEps.size,
            imageUrl = avatarUrl ?: taggedSyncEps.firstOrNull()?.channelAvatarUrl,
            sourceType = ContentSource.YOUTUBE_CHANNEL,
            channelId = channelId,
            channelName = channelName,
            recommendationReason = "Following",
          )
        patchHomeRecommendationsForFollow(
          addedEpisodes = taggedSyncEps,
          addedChannel = followedChannelSeries,
        )
        showMessage("Following \"$channelName\" — Home sections updated")
      }
    }
  }

  fun followCuratedChannel(ch: CuratedSpokenChannel) {
    toggleFollowChannel(ch.channelHandleOrId, ch.title, null)
  }

  fun resumeFromProgress(progress: PlaybackProgressEntity) {
    val isYt =
      YouTubeSpokenClient.isYouTubeSlug(progress.episodeSlug) ||
        YouTubeSpokenClient.isYouTubeSlug(progress.audioUrl)
    val ep =
      DiscourseEpisode(
        slug = progress.episodeSlug,
        seriesSlug = progress.seriesSlug,
        seriesTitle = progress.seriesTitle,
        title = progress.episodeTitle,
        index = 1,
        durationText = "",
        durationMs = progress.durationMs,
        audioUrl = progress.audioUrl,
        imageUrl = progress.imageUrl,
        sourceType = if (isYt) ContentSource.YOUTUBE_VIDEO else ContentSource.OSHO_WORLD,
      )
    playerController.playEpisode(ep)
  }

  private suspend fun resolvePlayableEpisode(
    episodeSlug: String,
    seriesSlugHint: String,
    titleHint: String,
    seriesTitleHint: String,
  ): DiscourseEpisode {
    val cached = withContext(Dispatchers.IO) { dao.getEpisodeCache(episodeSlug) }
    val effectiveSeriesSlug = cached?.seriesSlug?.takeIf { it.isNotBlank() } ?: seriesSlugHint
    return when {
      cached != null &&
        (cached.audioUrl.isNotBlank() || YouTubeSpokenClient.isYouTubeSlug(cached.slug)) ->
        DiscourseEpisode(
          slug = cached.slug,
          seriesSlug = effectiveSeriesSlug.ifBlank { cached.slug },
          seriesTitle = cached.seriesTitle.ifBlank { seriesTitleHint },
          title = cached.title.ifBlank { titleHint },
          index = cached.episodeIndex,
          durationText = cached.durationText,
          durationMs = cached.durationMs,
          audioUrl = cached.audioUrl.ifBlank { cached.slug },
          imageUrl = cached.imageUrl,
          sourceType = inferSourceTypeFromSlug(cached.slug),
        )
      YouTubeSpokenClient.isYouTubeSlug(episodeSlug) -> {
        val vid = episodeSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
        DiscourseEpisode(
          slug = episodeSlug,
          seriesSlug = effectiveSeriesSlug.ifBlank { "ytv:$vid" },
          seriesTitle = seriesTitleHint,
          title = titleHint,
          index = 1,
          durationText = "",
          durationMs = 0L,
          audioUrl = "ytv:$vid",
          imageUrl = null,
          sourceType = ContentSource.YOUTUBE_VIDEO,
        )
      }
      else -> {
        client.fetchEpisodeDetail(
          episodeSlug = episodeSlug,
          seriesSlug = effectiveSeriesSlug,
          seriesTitle = seriesTitleHint,
        )
      }
    }
  }

  fun playFromBookmark(bookmark: BookmarkEntity, seriesSlugHint: String = "") {
    viewModelScope.launch {
      try {
        val ep =
          resolvePlayableEpisode(
            episodeSlug = bookmark.episodeSlug,
            seriesSlugHint = seriesSlugHint,
            titleHint = bookmark.episodeTitle,
            seriesTitleHint = bookmark.seriesTitle,
          )
        playerController.playEpisode(
          episode = ep.copy(startPositionMs = bookmark.timestampMs),
          forceStartPosition = true,
        )
      } catch (_: Exception) {
        showMessage("Could not open bookmarked talk right now")
      }
    }
  }

  fun playFromQuoteHit(hit: QuoteSearchHit) {
    viewModelScope.launch {
      try {
        val ep =
          resolvePlayableEpisode(
            episodeSlug = hit.episodeSlug,
            seriesSlugHint = hit.seriesSlug,
            titleHint = hit.episodeTitle,
            seriesTitleHint = hit.seriesTitle,
          )
        playerController.playEpisode(
          episode = ep.copy(startPositionMs = hit.timestampMs),
          forceStartPosition = true,
        )
        loadTranscriptForEpisode(
          ep,
          ep.durationMs,
          forceRefresh = false,
          userInitiated = false,
        )
        _openTranscriptStageEvents.tryEmit(ep.slug)
        playerController.triggerAutoOpenPlayer(isVideo = false)
      } catch (_: Exception) {
        showMessage("Could not open transcript at this quote")
      }
    }
  }

  fun removeProgress(episodeSlug: String) {
    viewModelScope.launch(Dispatchers.IO) {
      val existing = dao.getProgress(episodeSlug)
      dao.deleteProgress(episodeSlug)
      if (existing != null) {
        showMessage(
          message = "Removed \"${existing.episodeTitle}\"",
          actionLabel = "UNDO",
          onAction = { viewModelScope.launch(Dispatchers.IO) { dao.upsertProgress(existing) } },
        )
      }
    }
  }

  fun deleteBookmarkByIdWithUndo(bookmarkId: Long) {
    viewModelScope.launch(Dispatchers.IO) {
      val target = dao.getAllBookmarksList().firstOrNull { it.id == bookmarkId }
      if (target != null) {
        deleteBookmarkWithUndo(target)
      } else {
        playerController.deleteBookmark(bookmarkId)
      }
    }
  }

  fun deleteBookmarkWithUndo(bookmark: BookmarkEntity) {
    viewModelScope.launch(Dispatchers.IO) {
      dao.deleteBookmark(bookmark.id)
      val bKey = CloudSyncEngine.bookmarkKey(bookmark.episodeSlug, bookmark.timestampMs)
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_BOOKMARK, bKey, true)
      showMessage(
        message = "Bookmark deleted",
        actionLabel = "UNDO",
        onAction = {
          viewModelScope.launch(Dispatchers.IO) {
            dao.insertBookmark(bookmark.copy(id = 0))
            enqueueCloudSyncMutation(CloudSyncEngine.TYPE_BOOKMARK, bKey, false)
          }
        },
      )
    }
  }

  fun addToQueueNextWithToast(ep: DiscourseEpisode) {
    playerController.addToQueueNext(ep)
    showMessage(
      message = "Added to queue",
      actionLabel = "UNDO",
      onAction = { playerController.removeFromQueue(ep.slug) },
    )
  }

  fun addSearchSeriesToQueueNext(series: DiscourseSeries) {
    if (series.slug.startsWith("rss_ep:")) {
      com.oshostream.app.data.remote.PodcastRssParser.resolveCachedEpisode(series.slug)?.let { ep ->
        addToQueueNextWithToast(ep)
        return
      }
    }
    if (series.slug.startsWith("ytv:")) {
      addToQueueNextWithToast(
        DiscourseEpisode(
          slug = series.slug,
          seriesSlug =
            series.channelId?.takeIf { it.isNotBlank() }?.let { "ytch:$it" } ?: series.slug,
          seriesTitle = series.channelName?.takeIf { it.isNotBlank() } ?: series.title,
          title = series.title,
          index = 1,
          durationText = "",
          durationMs = 0L,
          audioUrl = series.slug,
          imageUrl = series.imageUrl,
          sourceType = inferSourceTypeFromSlug(series.slug, series.sourceType),
        )
      )
      return
    }
    viewModelScope.launch {
      runCatching {
        val cachedDetail = seriesDetailCache[series.slug]
        val detail =
          cachedDetail
            ?: when {
              series.slug.startsWith("rss:") -> {
                val feedUrl =
                  withContext(Dispatchers.IO) { dao.getFollowedChannel(series.slug)?.channelUrl }
                    ?.takeIf { it.isNotBlank() }
                    ?: series.channelId?.takeIf { it.startsWith("http", true) }
                    ?: com.oshostream.app.data.remote.PodcastRssParser.resolveFeedUrl(series.slug)
                    ?: ""
                searchRssClient.fetchPodcastFeed(feedUrl)
              }
              YouTubeSpokenClient.isYouTubeSlug(series.slug) ->
                youtubeClient.fetchDetail(series.slug)
              else -> client.fetchSeriesDetail(series.slug)
            }
        detail.episodes.firstOrNull()?.let { ep -> addToQueueNextWithToast(ep) }
      }
    }
  }

  fun markEpisodesPlayedBulk(episodes: List<DiscourseEpisode>, completed: Boolean) {
    if (episodes.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
      episodes.forEach { ep ->
        if (!completed) {
          dao.deleteProgress(ep.slug)
        } else {
          dao.upsertProgress(
            PlaybackProgressEntity(
              episodeSlug = ep.slug,
              seriesSlug = ep.seriesSlug,
              seriesTitle = ep.seriesTitle,
              episodeTitle = ep.title,
              imageUrl = ep.imageUrl,
              audioUrl = ep.audioUrl,
              positionMs = ep.durationMs,
              durationMs = ep.durationMs,
              isCompleted = true,
            )
          )
          enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PROGRESS, ep.slug, false)
        }
      }
      showMessage("Marked ${episodes.size} talks as ${if (completed) "played" else "unplayed"}")
    }
  }

  fun setOfflineMode(enabled: Boolean) {
    _offlineMode.value = enabled
    prefs.offlineModeEnabled = enabled
    _settings.value = _settings.value.copy(offlineMode = enabled)
    showMessage(if (enabled) "Offline Mode ON — playing downloads only" else "Offline Mode OFF")
  }

  // Custom Playlists & Universal Sharing
  fun openPlaylistDetail(playlistId: String) {
    _sharedPlaylistPreview.value = null
    _activePlaylistDetailId.value = playlistId
  }

  fun closePlaylistDetail() {
    _activePlaylistDetailId.value = null
  }

  fun openShareSeries(series: DiscourseSeries) {
    val rssFeed =
      if (series.slug.startsWith("rss:")) {
        series.channelId?.takeIf { it.startsWith("http", true) }
          ?: PodcastRssParser.resolveFeedUrl(series.slug)
      } else null
    val creator =
      series.channelName?.takeIf { it.isNotBlank() }
        ?: if (inferSourceTypeFromSlug(series.slug, series.sourceType) == ContentSource.OSHO_WORLD)
          "Osho"
        else ""
    val target =
      ShareTarget.SeriesTarget(
        seriesSlug = series.slug,
        title = series.title,
        creator = creator,
        imageUrl = series.imageUrl,
        sourceType = inferSourceTypeFromSlug(series.slug, series.sourceType),
        rssFeedUrl = rssFeed,
      )
    launchShareSheetWithShortener(
      target = target,
      fallbackUrl = ShareLinkBuilder.buildSeriesShareUrl(target),
    )
  }

  fun openShareEpisode(
    episode: DiscourseEpisode,
    positionMs: Long = 0L,
    quoteSnippet: String = "",
    initialMode: ShareCardMode =
      if (quoteSnippet.isNotBlank()) ShareCardMode.QUOTE else ShareCardMode.COVER,
  ) {
    val effectivePos =
      if (positionMs > 0L) positionMs
      else if (playerController.uiState.value.currentEpisode?.slug == episode.slug) {
        playerController.uiState.value.positionMs
      } else 0L
    val creator =
      episode.seriesTitle.takeIf { it.isNotBlank() }
        ?: if (
          inferSourceTypeFromSlug(episode.slug, episode.sourceType) == ContentSource.OSHO_WORLD
        )
          "Osho"
        else "Cadence"
    val target =
      ShareTarget.EpisodeTarget(
        episodeSlug = episode.slug,
        seriesSlug = episode.seriesSlug,
        title = episode.title,
        creator = creator,
        imageUrl = episode.imageUrl ?: episode.channelAvatarUrl,
        sourceType = inferSourceTypeFromSlug(episode.slug, episode.sourceType),
        currentPositionMs = effectivePos,
        audioUrl = episode.audioUrl,
        initialQuoteSnippet = quoteSnippet,
        durationMs = episode.durationMs,
      )
    launchShareSheetWithShortener(
      target = target,
      fallbackUrl = ShareLinkBuilder.buildEpisodeShareUrl(target, includeTimestamp = false),
      initialMode = initialMode,
    )
  }

  fun openShareQuote(
    quote: String,
    episodeSlug: String = "",
    episodeTitle: String,
    seriesTitle: String,
    timestampMs: Long = 0L,
  ) {
    val activeEp = playerController.uiState.value.currentEpisode
    if (
      episodeSlug.isBlank() &&
        activeEp != null &&
        activeEp.title.equals(episodeTitle, ignoreCase = true)
    ) {
      openShareEpisode(
        episode = activeEp,
        positionMs =
          if (timestampMs > 0L) timestampMs else playerController.uiState.value.positionMs,
        quoteSnippet = quote,
        initialMode = ShareCardMode.QUOTE,
      )
      return
    }
    viewModelScope.launch {
      val cached =
        if (episodeSlug.isNotBlank()) {
          withContext(Dispatchers.IO) { dao.getEpisodeCache(episodeSlug) }
        } else null
      val resolvedEp =
        cached?.let { c ->
          DiscourseEpisode(
            slug = c.slug,
            seriesSlug = c.seriesSlug,
            seriesTitle = c.seriesTitle.ifBlank { seriesTitle },
            title = c.title.ifBlank { episodeTitle },
            index = c.episodeIndex,
            durationText = c.durationText,
            durationMs = c.durationMs,
            audioUrl = c.audioUrl,
            imageUrl = c.imageUrl,
            description = c.description,
            language = c.language,
            sourceType = inferSourceTypeFromSlug(c.slug),
          )
        }
          ?: if (activeEp != null && activeEp.slug == episodeSlug) {
            activeEp
          } else {
            DiscourseEpisode(
              slug = episodeSlug.ifBlank { "quote" },
              seriesSlug = cached?.seriesSlug ?: "",
              seriesTitle = seriesTitle,
              title = episodeTitle,
              index = 1,
              durationText = "",
              durationMs = 0L,
              audioUrl = cached?.audioUrl.orEmpty(),
              imageUrl = cached?.imageUrl,
            )
          }
      openShareEpisode(
        episode = resolvedEp,
        positionMs = timestampMs,
        quoteSnippet = quote,
        initialMode = ShareCardMode.QUOTE,
      )
    }
  }

  fun openSharePlaylist(playlist: CustomPlaylistEntity, tracks: List<DiscourseEpisode>) {
    // Never leak the listener's personal display name into public playlist share links by default.
    val creator = ""
    val target =
      ShareTarget.PlaylistTarget(
        playlistId = playlist.playlistId,
        title = playlist.name,
        description = playlist.description,
        creator = creator,
        coverUrl = playlist.coverImageUrl,
        tracks = tracks,
      )
    val fallbackUrl =
      ShareLinkBuilder.buildPlaylistShareUrl(
        shareCode =
          ShareLinkBuilder.deterministicShareCode(playlist.playlistId, authState.value.userId),
        target = target,
        includeCompactFallback = true,
      )
    _shareState.value =
      ShareUiState(target = target, resolvedUrl = fallbackUrl, isPreparingLink = true)
    viewModelScope.launch {
      val url =
        runCatching { sharedPlaylistRepository.preparePlaylistShareUrl(target) }
          .getOrDefault(fallbackUrl)
      _shareState.value?.let { cur ->
        if ((cur.target as? ShareTarget.PlaylistTarget)?.playlistId == playlist.playlistId) {
          _shareState.value = cur.copy(resolvedUrl = url, isPreparingLink = false)
        }
      }
    }
  }

  fun openShareMix(mix: MadeForYouMix) {
    val target =
      ShareTarget.MixTarget(
        mixId = mix.id,
        title = mix.title,
        creator = "Cadence Mix",
        coverUrl =
          mix.imageUrl ?: mix.seriesList.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl,
        artworkUrls = mix.seriesList.map { it.imageUrl },
        seedSlugs = mix.seriesList.map { it.slug }.distinct().take(8),
      )
    launchShareSheetWithShortener(
      target = target,
      fallbackUrl = ShareLinkBuilder.buildMixShareUrl(target),
    )
  }

  private fun launchShareSheetWithShortener(
    target: ShareTarget,
    fallbackUrl: String,
    initialMode: ShareCardMode = ShareCardMode.COVER,
  ) {
    _shareState.value =
      ShareUiState(
        target = target,
        resolvedUrl = fallbackUrl,
        isPreparingLink = true,
        initialMode = initialMode,
      )
    viewModelScope.launch {
      val shortUrl =
        runCatching { shareShortenerRepository.shortenOrFallback(target) }.getOrDefault(fallbackUrl)
      _shareState.value?.let { cur ->
        if (cur.target == target) {
          _shareState.value = cur.copy(resolvedUrl = shortUrl, isPreparingLink = false)
        }
      }
    }
  }

  fun dismissShareSheet() {
    _shareState.value = null
  }

  fun dismissSharedPlaylistPreview() {
    _sharedPlaylistPreview.value = null
  }

  fun playSharedPlaylist(shuffle: Boolean = false, startIndex: Int = 0) {
    val preview = _sharedPlaylistPreview.value ?: return
    val tracks = preview.tracks
    if (tracks.isEmpty()) return
    val ordered = if (shuffle) tracks.shuffled() else tracks
    val safeIdx = if (shuffle) 0 else startIndex.coerceIn(0, ordered.lastIndex)
    playerController.playEpisode(
      episode = ordered[safeIdx],
      queue = ordered,
      sourceSlug = "playlist:shared_${preview.shareCode}",
      sourceTitle = preview.title,
      hasMoreInSource = false,
    )
  }

  fun saveSharedPlaylistToLibrary() {
    val preview = _sharedPlaylistPreview.value ?: return
    viewModelScope.launch(Dispatchers.IO) {
      val pid = "pl_${System.currentTimeMillis()}"
      val now = System.currentTimeMillis()
      dao.upsertPlaylist(
        CustomPlaylistEntity(
          playlistId = pid,
          name = preview.title,
          description = preview.description.ifBlank { "Curated by ${preview.creatorLabel}" },
          coverImageUrl =
            preview.coverUrl
              ?: preview.tracks.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl,
          sortOrderMode = "custom",
          lastPlayedAt = 0L,
          isRoutineGenerated = false,
          createdAt = now,
          updatedAt = now,
        )
      )
      val tracksToInsert =
        preview.tracks.mapIndexed { idx, ep ->
          PlaylistTrackEntity(
            playlistId = pid,
            episodeSlug = ep.slug,
            seriesSlug = ep.seriesSlug,
            seriesTitle = ep.seriesTitle,
            episodeTitle = ep.title,
            durationText =
              ep.durationText.ifBlank {
                if (ep.durationMs > 0L) formatDuration(ep.durationMs) else ""
              },
            durationMs = ep.durationMs,
            audioUrl = ep.audioUrl,
            imageUrl = ep.imageUrl,
            language = ep.language,
            sourceType = ep.sourceType.name,
            creatorName = ep.seriesTitle,
            positionOrder = idx,
          )
        }
      if (tracksToInsert.isNotEmpty()) {
        dao.insertPlaylistTracks(tracksToInsert)
      }
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, pid, false)
      withContext(Dispatchers.Main) {
        _sharedPlaylistPreview.value = null
        _activePlaylistDetailId.value = pid
        showMessage("Saved \"${preview.title}\" to Your Library")
      }
    }
  }

  fun createCustomPlaylist(
    name: String,
    description: String = "",
    initialEpisode: DiscourseEpisode? = null,
    openAfterCreate: Boolean = false,
    starterMode: String = "empty",
  ) {
    val clean = name.trim()
    if (clean.isBlank()) return
    viewModelScope.launch(Dispatchers.IO) {
      val pid = "pl_${System.currentTimeMillis()}"
      val now = System.currentTimeMillis()
      val seedEpisodes: List<DiscourseEpisode> =
        when {
          initialEpisode != null -> listOf(initialEpisode)
          starterMode == "recent" ->
            continueListening.value
              .sortedByDescending { it.lastPlayedAt }
              .take(5)
              .map { p ->
                val src =
                  when {
                    p.episodeSlug.startsWith("rss_ep:") || p.seriesSlug.startsWith("rss:") ->
                      ContentSource.YOUTUBE_CHANNEL
                    YouTubeSpokenClient.isYouTubeSlug(p.episodeSlug) ||
                      p.audioUrl.startsWith("ytv:") -> ContentSource.YOUTUBE_VIDEO
                    else -> ContentSource.OSHO_WORLD
                  }
                DiscourseEpisode(
                  slug = p.episodeSlug,
                  seriesSlug = p.seriesSlug,
                  seriesTitle = p.seriesTitle,
                  title = p.episodeTitle,
                  index = 1,
                  durationText = "",
                  durationMs = p.durationMs,
                  audioUrl = p.audioUrl,
                  imageUrl = p.imageUrl,
                  sourceType = src,
                )
              }
          starterMode == "saved" ->
            (_recommendations.value.channelEpisodes + _recommendations.value.standoutOshoEpisodes)
              .distinctBy { it.slug }
              .take(5)
          else -> emptyList()
        }
      dao.upsertPlaylist(
        CustomPlaylistEntity(
          playlistId = pid,
          name = clean,
          description = description.trim(),
          coverImageUrl = seedEpisodes.firstOrNull { !it.imageUrl.isNullOrBlank() }?.imageUrl,
          sortOrderMode = "custom",
          lastPlayedAt = 0L,
          isRoutineGenerated = false,
          createdAt = now,
          updatedAt = now,
        )
      )
      if (seedEpisodes.isNotEmpty()) {
        dao.insertPlaylistTracks(
          seedEpisodes.mapIndexed { idx, ep ->
            PlaylistTrackEntity(
              playlistId = pid,
              episodeSlug = ep.slug,
              seriesSlug = ep.seriesSlug,
              seriesTitle = ep.seriesTitle,
              episodeTitle = ep.title,
              durationText = ep.durationText,
              durationMs = ep.durationMs,
              audioUrl = ep.audioUrl,
              imageUrl = ep.imageUrl,
              language = ep.language,
              sourceType = ep.sourceType.name,
              creatorName = ep.seriesTitle,
              positionOrder = idx,
            )
          }
        )
      }
      if (openAfterCreate) {
        withContext(Dispatchers.Main) { _activePlaylistDetailId.value = pid }
      } else {
        showMessage(
          message = "Created \"$clean\"",
          actionLabel = "Open",
          onAction = { openPlaylistDetail(pid) },
        )
      }
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, pid, false)
    }
  }

  fun renameCustomPlaylist(playlistId: String, newName: String) {
    val clean = newName.trim()
    if (clean.isBlank()) return
    viewModelScope.launch(Dispatchers.IO) {
      val existing = dao.getPlaylistById(playlistId) ?: return@launch
      dao.upsertPlaylist(existing.copy(name = clean, updatedAt = System.currentTimeMillis()))
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, playlistId, false)
      showMessage("Renamed playlist to \"$clean\"")
    }
  }

  fun updatePlaylistDetails(playlistId: String, newName: String, newDescription: String) {
    val cleanName = newName.trim()
    if (cleanName.isBlank()) return
    val cleanDesc = newDescription.trim()
    viewModelScope.launch(Dispatchers.IO) {
      val existing = dao.getPlaylistById(playlistId) ?: return@launch
      dao.upsertPlaylist(
        existing.copy(
          name = cleanName,
          description = cleanDesc,
          updatedAt = System.currentTimeMillis(),
        )
      )
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, playlistId, false)
      showMessage("Updated \"$cleanName\"")
    }
  }

  fun setPlaylistSortMode(playlistId: String, mode: String) {
    viewModelScope.launch(Dispatchers.IO) {
      dao.updatePlaylistSortMode(playlistId, mode)
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, playlistId, false)
    }
  }

  fun duplicatePlaylist(playlistId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      val source = dao.getPlaylistById(playlistId) ?: return@launch
      val sourceTracks = dao.getTracksForPlaylist(playlistId)
      val newId = "pl_${System.currentTimeMillis()}"
      val now = System.currentTimeMillis()
      val copyName = "${source.name} (Copy)"
      dao.upsertPlaylist(
        CustomPlaylistEntity(
          playlistId = newId,
          name = copyName,
          description = source.description,
          coverImageUrl = source.coverImageUrl,
          sortOrderMode = source.sortOrderMode,
          lastPlayedAt = 0L,
          isRoutineGenerated = false,
          createdAt = now,
          updatedAt = now,
        )
      )
      if (sourceTracks.isNotEmpty()) {
        dao.insertPlaylistTracks(
          sourceTracks.mapIndexed { idx, t ->
            t.copy(id = 0L, playlistId = newId, positionOrder = idx, addedAt = now)
          }
        )
      }
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, newId, false)
      showMessage(
        message = "Duplicated as \"$copyName\"",
        actionLabel = "Open",
        onAction = { openPlaylistDetail(newId) },
      )
    }
  }

  fun deleteCustomPlaylist(playlistId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      val existing = dao.getPlaylistById(playlistId)
      val tracks = dao.getTracksForPlaylist(playlistId)
      dao.deletePlaylistTracks(playlistId)
      dao.deletePlaylist(playlistId)
      dao.unpinItem("pl:$playlistId")
      withContext(Dispatchers.Main) {
        if (_activePlaylistDetailId.value == playlistId) {
          _activePlaylistDetailId.value = null
        }
      }
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, playlistId, true)
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PIN, "pl:$playlistId", true)
      if (existing != null) {
        showMessage(
          message = "Deleted playlist \"${existing.name}\"",
          actionLabel = "UNDO",
          onAction = {
            viewModelScope.launch(Dispatchers.IO) {
              dao.upsertPlaylist(existing)
              dao.insertPlaylistTracks(tracks)
              enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, playlistId, false)
            }
          },
        )
      }
    }
  }

  fun toggleListenLater(ep: DiscourseEpisode) {
    viewModelScope.launch(Dispatchers.IO) {
      val existingPlaylist = dao.getPlaylistById(LISTEN_LATER_PLAYLIST_ID)
      if (existingPlaylist == null) {
        dao.upsertPlaylist(
          CustomPlaylistEntity(
            playlistId = LISTEN_LATER_PLAYLIST_ID,
            name = "Listen Later",
            description = "Saved episodes to remember & hear later",
            coverImageUrl = ep.imageUrl,
            sortOrderMode = "recent",
          )
        )
      }
      val existing = dao.getTracksForPlaylist(LISTEN_LATER_PLAYLIST_ID)
      val found = existing.firstOrNull { it.episodeSlug == ep.slug }
      if (found != null) {
        dao.deleteTrackFromPlaylistBySlug(LISTEN_LATER_PLAYLIST_ID, ep.slug)
        dao.touchPlaylistUpdatedAt(LISTEN_LATER_PLAYLIST_ID)
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, LISTEN_LATER_PLAYLIST_ID, false)
        showMessage("Removed from Listen Later")
      } else {
        val nextOrder = (existing.maxOfOrNull { it.positionOrder } ?: -1) + 1
        dao.insertPlaylistTrack(
          PlaylistTrackEntity(
            playlistId = LISTEN_LATER_PLAYLIST_ID,
            episodeSlug = ep.slug,
            seriesSlug = ep.seriesSlug,
            seriesTitle = ep.seriesTitle,
            episodeTitle = ep.title,
            durationText = ep.durationText,
            durationMs = ep.durationMs,
            audioUrl = ep.audioUrl,
            imageUrl = ep.imageUrl,
            language = ep.language,
            sourceType = ep.sourceType.name,
            creatorName = ep.seriesTitle,
            positionOrder = nextOrder,
          )
        )
        dao.touchPlaylistUpdatedAt(LISTEN_LATER_PLAYLIST_ID)
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, LISTEN_LATER_PLAYLIST_ID, false)
        if (YouTubeSpokenClient.isYouTubeSlug(ep.slug)) {
          val vid = ep.slug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
          youtubeClient.enqueueAndFlushTier4Action("PLAYLIST_ADD", vid, "WL")
        }
        prefs.markRecommendationsDirty()
        showMessage("Saved to Listen Later")
      }
    }
  }

  fun toggleEpisodeInPlaylist(playlistId: String, ep: DiscourseEpisode) {
    viewModelScope.launch(Dispatchers.IO) {
      val existing = dao.getTracksForPlaylist(playlistId)
      val found = existing.firstOrNull { it.episodeSlug == ep.slug }
      if (found != null) {
        dao.deleteTrackFromPlaylistBySlug(playlistId, ep.slug)
        dao.touchPlaylistUpdatedAt(playlistId)
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, playlistId, false)
        showMessage("Removed from playlist")
      } else {
        addEpisodesToPlaylist(playlistId, listOf(ep))
      }
    }
  }

  fun addEpisodeToPlaylist(playlistId: String, ep: DiscourseEpisode) {
    addEpisodesToPlaylist(playlistId, listOf(ep))
  }

  fun addEpisodesToPlaylist(playlistId: String, eps: List<DiscourseEpisode>) {
    if (eps.isEmpty()) return
    viewModelScope.launch(Dispatchers.IO) {
      val existing = dao.getTracksForPlaylist(playlistId)
      val existingSlugs = existing.map { it.episodeSlug }.toHashSet()
      val startIdx = (existing.maxOfOrNull { it.positionOrder } ?: -1) + 1
      val toInsert =
        eps
          .filter { existingSlugs.add(it.slug) }
          .mapIndexed { idx, ep ->
            PlaylistTrackEntity(
              playlistId = playlistId,
              episodeSlug = ep.slug,
              seriesSlug = ep.seriesSlug,
              seriesTitle = ep.seriesTitle,
              episodeTitle = ep.title,
              durationText = ep.durationText,
              durationMs = ep.durationMs,
              audioUrl = ep.audioUrl,
              imageUrl = ep.imageUrl,
              language = ep.language,
              sourceType = ep.sourceType.name,
              creatorName = ep.seriesTitle,
              positionOrder = startIdx + idx,
            )
          }
      if (toInsert.isNotEmpty()) {
        dao.insertPlaylistTracks(toInsert)
        dao.touchPlaylistUpdatedAt(playlistId)
        val pl = dao.getPlaylistById(playlistId)
        if (pl != null && pl.coverImageUrl.isNullOrBlank()) {
          toInsert
            .firstOrNull { !it.imageUrl.isNullOrBlank() }
            ?.imageUrl
            ?.let { cover ->
              dao.upsertPlaylist(
                pl.copy(coverImageUrl = cover, updatedAt = System.currentTimeMillis())
              )
            }
        }
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, playlistId, false)
        showMessage("Added ${toInsert.size} track(s) to playlist")
      } else {
        showMessage("Already in playlist")
      }
    }
  }

  fun removeTrackFromPlaylist(trackId: Long) {
    viewModelScope.launch(Dispatchers.IO) {
      val track = dao.getAllPlaylistTracksList().firstOrNull { it.id == trackId }
      dao.deletePlaylistTrackById(trackId)
      if (track != null) {
        dao.touchPlaylistUpdatedAt(track.playlistId)
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, track.playlistId, false)
      }
    }
  }

  fun movePlaylistTrackByIds(playlistId: String, fromTrackId: Long, toTrackId: Long) {
    viewModelScope.launch(Dispatchers.IO) {
      val list = dao.getTracksForPlaylist(playlistId).toMutableList()
      val fromIndex = list.indexOfFirst { it.id == fromTrackId }
      val toIndex = list.indexOfFirst { it.id == toTrackId }
      if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex)
        return@launch
      val item = list.removeAt(fromIndex)
      list.add(toIndex, item)
      list.forEachIndexed { idx, t -> dao.updatePlaylistTrackOrder(t.id, idx) }
      dao.updatePlaylistSortMode(playlistId, "custom")
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, playlistId, false)
    }
  }

  fun movePlaylistTrack(playlistId: String, fromIndex: Int, toIndex: Int) {
    viewModelScope.launch(Dispatchers.IO) {
      val list = dao.getTracksForPlaylist(playlistId).toMutableList()
      if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex)
        return@launch
      val item = list.removeAt(fromIndex)
      list.add(toIndex, item)
      list.forEachIndexed { idx, t -> dao.updatePlaylistTrackOrder(t.id, idx) }
      dao.updatePlaylistSortMode(playlistId, "custom")
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PLAYLIST, playlistId, false)
    }
  }

  fun sortPlaylistTracks(
    tracks: List<PlaylistTrackEntity>,
    mode: String,
  ): List<PlaylistTrackEntity> {
    val progress = allProgressMap.value
    return when (mode) {
      "title" -> tracks.sortedBy { it.episodeTitle.lowercase() }
      "duration" -> tracks.sortedBy { it.durationMs.takeIf { d -> d > 0L } ?: Long.MAX_VALUE }
      "added_desc" -> tracks.sortedByDescending { it.addedAt }
      "unplayed_first" ->
        tracks.sortedWith(
          compareBy<PlaylistTrackEntity> { progress[it.episodeSlug]?.isCompleted == true }
            .thenBy { it.positionOrder }
        )
      else ->
        tracks.sortedWith(compareBy<PlaylistTrackEntity> { it.positionOrder }.thenBy { it.addedAt })
    }
  }

  fun playCustomPlaylist(
    playlistId: String,
    shuffled: Boolean = false,
    startIndex: Int = 0,
    startEpisodeSlug: String? = null,
  ) {
    viewModelScope.launch(Dispatchers.IO) {
      val pl = dao.getPlaylistById(playlistId)
      val rawTracks = dao.getTracksForPlaylist(playlistId)
      val sortedTracks =
        sortPlaylistTracks(rawTracks, pl?.sortOrderMode ?: "custom").map { it.toDiscourseEpisode() }
      if (sortedTracks.isEmpty()) {
        showMessage("Playlist is empty — tap + Add talks to get started")
        return@launch
      }
      dao.updatePlaylistLastPlayed(playlistId)
      val queue = if (shuffled) sortedTracks.shuffled() else sortedTracks
      val matchedSlugIdx =
        if (!startEpisodeSlug.isNullOrBlank()) {
          queue.indexOfFirst { it.slug == startEpisodeSlug }
        } else -1
      val idx =
        if (shuffled) 0
        else if (matchedSlugIdx >= 0) matchedSlugIdx else startIndex.coerceIn(0, queue.lastIndex)
      val target = queue[idx]
      withContext(Dispatchers.Main) {
        playerController.playEpisode(
          episode = target,
          queue = queue,
          sourceSlug = "playlist:$playlistId",
          sourceTitle = pl?.name ?: "Playlist",
        )
      }
    }
  }

  fun downloadAllInPlaylist(playlistId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      val tracks = dao.getTracksForPlaylist(playlistId).map { it.toDiscourseEpisode() }
      val existingDl = downloadsMap.value
      val pending = tracks.filter { !existingDl.containsKey(it.slug) }
      if (pending.isEmpty()) {
        showMessage("All playlist tracks are already downloaded")
        return@launch
      }
      withContext(Dispatchers.Main) { pending.forEach { downloadHelper.startDownload(it) } }
      showMessage("Downloading ${pending.size} track(s) for offline playback")
    }
  }

  fun recommendTracksForPlaylist(tracks: List<PlaylistTrackEntity>): List<DiscourseEpisode> {
    val existingSlugs = tracks.map { it.episodeSlug }.toHashSet()
    val seedCreators =
      tracks
        .mapNotNull { it.creatorName.ifBlank { it.seriesTitle }.takeIf(String::isNotBlank) }
        .map { it.lowercase() }
        .toSet()
    val rec = _recommendations.value
    val candidates =
      (rec.previewCards.map { it.episode } +
          rec.exploreAdjacentItems +
          rec.channelEpisodes +
          rec.trendingPodcasts +
          rec.standoutOshoEpisodes)
        .distinctBy { it.slug }
        .filter { ep ->
          ep.slug !in existingSlugs &&
            (ep.sourceType == ContentSource.OSHO_WORLD ||
              com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                  title = ep.title,
                  uploader = ep.seriesTitle,
                  durationMs = ep.durationMs,
                  isTrustedTier0 =
                    ep.slug.startsWith("rss_ep:") ||
                      YouTubeSpokenClient.isCuratedHandle(ep.seriesSlug.removePrefix("ytch:")),
                )
                .isClean)
        }
    return if (seedCreators.isEmpty()) {
      candidates.take(8)
    } else {
      val matchingCreator =
        candidates.filter { ep ->
          val cr = ep.seriesTitle.lowercase()
          seedCreators.any { sc -> cr.contains(sc) || sc.contains(cr) }
        }
      val matchingSlugs = matchingCreator.mapTo(HashSet(matchingCreator.size)) { it.slug }
      val rest = candidates.filterNot { it.slug in matchingSlugs }
      (matchingCreator.take(4) + rest).distinctBy { it.slug }.take(8)
    }
  }

  fun archiveStaleUnfinishedProgress(maxAgeDays: Int = 21) {
    val cutoffMs =
      System.currentTimeMillis() - java.util.concurrent.TimeUnit.DAYS.toMillis(maxAgeDays.toLong())
    viewModelScope.launch(Dispatchers.IO) {
      val stale = dao.getAllProgressList().filter { !it.isCompleted && it.lastPlayedAt < cutoffMs }
      stale.forEach {
        dao.deleteProgress(it.episodeSlug)
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PROGRESS, it.episodeSlug, true)
      }
      if (stale.isNotEmpty()) {
        showMessage("Cleaned ${stale.size} older unfinished talk(s)")
      }
    }
  }

  suspend fun searchTracksForPlaylistPicker(rawQuery: String): List<DiscourseEpisode> =
    withContext(Dispatchers.IO) {
      val clean = rawQuery.trim()
      if (clean.length < 2) return@withContext emptyList()
      val ftsTokens =
        clean
          .lowercase()
          .replace(ftsSearchCleanRegex, " ")
          .trim()
          .split(whitespaceSplitRegex)
          .filter { it.length >= 2 }
          .joinToString(" ") { "$it*" }

      val localCached =
        if (ftsTokens.isNotBlank()) {
          runCatching { dao.searchAllCachedEpisodesFts(ftsTokens, limit = 24) }
            .getOrDefault(emptyList())
            .map { e ->
              val parsedSrc =
                runCatching { ContentSource.valueOf(e.sourceType) }
                  .getOrDefault(ContentSource.OSHO_WORLD)
              DiscourseEpisode(
                slug = e.slug,
                seriesSlug = e.seriesSlug,
                seriesTitle = e.seriesTitle,
                title = e.title,
                index = e.episodeIndex,
                durationText = e.durationText,
                durationMs = e.durationMs,
                audioUrl = e.audioUrl,
                imageUrl = e.imageUrl,
                publishedDate = e.publishedDate,
                channelAvatarUrl = e.channelAvatarUrl,
                language = e.language,
                sourceType = parsedSrc,
              )
            }
        } else emptyList()

      val ytResults =
        if (!prefs.offlineModeEnabled) {
          runCatching { youtubeClient.search(clean, mode = YouTubeFilterMode.SPOKEN) }
            .getOrDefault(emptyList())
            .filter { it.slug.startsWith("ytv:") }
            .take(16)
            .map { s ->
              val vid = s.slug.removePrefix("ytv:")
              DiscourseEpisode(
                slug = s.slug,
                seriesSlug = s.channelId?.takeIf { it.isNotBlank() }?.let { "ytch:$it" } ?: s.slug,
                seriesTitle = s.channelName?.takeIf { it.isNotBlank() } ?: s.title,
                title = s.title,
                index = 1,
                durationText = s.language.substringAfter("•", "").trim(),
                durationMs = 0L,
                audioUrl = "ytv:$vid",
                imageUrl = s.imageUrl,
                language = "all",
                sourceType = ContentSource.YOUTUBE_VIDEO,
              )
            }
        } else emptyList()

      (localCached + ytResults)
        .distinctBy { it.slug }
        .filter { ep ->
          ep.sourceType == ContentSource.OSHO_WORLD ||
            com.oshostream.app.data.local.SpokenContentPurityGate.evaluateTrack(
                title = ep.title,
                uploader = ep.seriesTitle,
                durationMs = ep.durationMs,
                isTrustedTier0 =
                  ep.slug.startsWith("rss_ep:") ||
                    YouTubeSpokenClient.isCuratedHandle(ep.seriesSlug.removePrefix("ytch:")),
              )
              .isClean
        }
        .take(28)
    }

  fun togglePinLibraryItem(itemKey: String, itemType: String) {
    viewModelScope.launch(Dispatchers.IO) {
      val existing = dao.getPinnedItemsList()
      if (existing.any { it.itemKey == itemKey }) {
        dao.unpinItem(itemKey)
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PIN, itemKey, true)
        showMessage("Unpinned")
      } else if (existing.size >= 4) {
        showMessage("Max 4 items can be pinned — unpin one first")
      } else {
        dao.pinItem(PinnedLibraryItemEntity(itemKey = itemKey, itemType = itemType))
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PIN, itemKey, false)
        showMessage("Pinned to top of Library")
      }
    }
  }

  fun updateSeriesPlaybackPrefs(
    seriesSlug: String,
    transform: (SeriesPlaybackPrefsEntity) -> SeriesPlaybackPrefsEntity,
  ) {
    viewModelScope.launch(Dispatchers.IO) {
      val cur =
        dao.getSeriesPlaybackPrefs(seriesSlug) ?: SeriesPlaybackPrefsEntity(seriesSlug = seriesSlug)
      dao.upsertSeriesPlaybackPrefs(transform(cur))
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SERIES_PREFS, seriesSlug, false)
    }
  }

  fun loadRelatedForSeries(series: DiscourseSeries): List<DiscourseSeries> {
    val candidatePools = buildList {
      addAll(_fullSeriesList.value.ifEmpty { _seriesList.value })
      addAll(_recommendations.value.bestOshoCollections)
      addAll(_recommendations.value.discourseChannels)
      addAll(_recommendations.value.audiobookPicks)
      addAll(_recommendations.value.hindiAudiobooks)
      addAll(_recommendations.value.englishAudiobooks)
      addAll(_recommendations.value.audiobookPlaylists)
      addAll(_recommendations.value.channelPicks)
    }
    val precomputedSlugs = recommendationEngine.similarSlugsForSeries(series.slug)
    return com.oshostream.app.data.local.HomeScoringRanker.resolveRelatedSeries(
      seed = series,
      precomputedSlugs = precomputedSlugs,
      candidatePools = candidatePools,
      limit = 10,
    )
  }

  fun handleExternalIntent(intent: Intent?) {
    if (intent == null) return
    if (intent.getBooleanExtra("open_whats_new", false)) {
      _externalNavEvents.trySend(ExternalNavTarget.OpenWhatsNew)
      return
    }
    val uriStr = intent.dataString
    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
    val parsedDeepLink =
      ShareLinkBuilder.parseIncomingUri(uriStr) ?: ShareLinkBuilder.parseIncomingUri(sharedText)
    if (
      authState.value.status == AuthStatus.SIGNED_OUT &&
        !(uriStr != null &&
          (uriStr.startsWith("oshostream://auth-callback") || uriStr.contains("access_token=")))
    ) {
      pendingExternalIntent = intent
      return
    }
    when {
      uriStr == "oshostream://nowplaying" -> {
        if (playerController.uiState.value.currentEpisode != null) {
          _externalNavEvents.trySend(ExternalNavTarget.OpenNowPlaying)
        }
      }
      uriStr == "oshostream://resume" -> {
        val cur = playerController.uiState.value.currentEpisode
        if (cur != null && !playerController.uiState.value.isPlaying) {
          playerController.togglePlayPause()
        }
        _externalNavEvents.trySend(ExternalNavTarget.OpenNowPlaying)
      }
      uriStr == "oshostream://downloads" ->
        _externalNavEvents.trySend(ExternalNavTarget.OpenDownloads)
      uriStr == "oshostream://search" -> _externalNavEvents.trySend(ExternalNavTarget.OpenSearch)
      uriStr != null &&
        (uriStr.startsWith("oshostream://auth-callback") || uriStr.contains("access_token=")) -> {
        viewModelScope.launch {
          when (val outcome = verifyAuthLink(uriStr)) {
            is SupabaseAuthOutcome.Authenticated -> {
              if (outcome.isRecovery) {
                _showPasswordResetDialog.value = true
                showMessage("Link verified — set your new password")
              } else {
                showMessage("Signed in & syncing across devices")
              }
            }
            is SupabaseAuthOutcome.Error -> showMessage(outcome.message)
            is SupabaseAuthOutcome.VerificationSent -> showMessage(outcome.message)
          }
        }
      }
      parsedDeepLink != null -> {
        handleCadenceDeepLink(parsedDeepLink)
      }
      !uriStr.isNullOrBlank() || !sharedText.isNullOrBlank() -> {
        val target = youtubeClient.parseExternalTarget(uriStr ?: sharedText.orEmpty())
        if (target != null) {
          _externalNavEvents.trySend(ExternalNavTarget.OpenSeries(target))
        } else if (!sharedText.isNullOrBlank()) {
          updateSearchQuery(sharedText.take(60))
          _externalNavEvents.trySend(ExternalNavTarget.OpenSearch)
        }
      }
    }
  }

  private fun handleCadenceDeepLink(link: CadenceDeepLink) {
    when (link) {
      is CadenceDeepLink.ResolveShortCode -> {
        viewModelScope.launch {
          val resolved = shareShortenerRepository.resolveShortCode(link)
          if (resolved != null) {
            handleCadenceDeepLink(resolved)
          } else {
            showMessage("Could not open shared link offline")
          }
        }
        return
      }
      is CadenceDeepLink.OpenSeries -> {
        val rssSlug = link.feedUrl?.let { PodcastRssParser.registerKnownFeedUrl(it) }
        val effectiveSlug =
          if (link.slug.startsWith("rss:") && rssSlug != null) rssSlug else link.slug
        val seed =
          DiscourseSeries(
            slug = effectiveSlug,
            title = link.titleHint.ifBlank { effectiveSlug },
            language = link.creatorHint.ifBlank { "all" },
            episodeCount = 0,
            imageUrl = null,
            sourceType = inferSourceTypeFromSlug(effectiveSlug),
            channelId =
              link.feedUrl
                ?: effectiveSlug.removePrefix("ytch:").takeIf { effectiveSlug.startsWith("ytch:") },
            channelName = link.creatorHint.takeIf { it.isNotBlank() },
          )
        _externalNavEvents.trySend(ExternalNavTarget.OpenSeries(seed))
      }
      is CadenceDeepLink.OpenEpisode -> {
        if (playerController.uiState.value.currentEpisode?.slug == link.episodeSlug) {
          if (link.timestampMs > 0L) playerController.seekTo(link.timestampMs)
          if (!playerController.uiState.value.isPlaying) playerController.togglePlayPause()
          _externalNavEvents.trySend(ExternalNavTarget.OpenNowPlaying)
          return
        }
        viewModelScope.launch {
          val cached = withContext(Dispatchers.IO) { dao.getEpisodeCache(link.episodeSlug) }
          val isYt = YouTubeSpokenClient.isYouTubeSlug(link.episodeSlug)
          val vid =
            link.episodeSlug.removePrefix("ytv:").removePrefix("ytc_ep:").substringBefore(":")
          val art =
            cached?.imageUrl
              ?: link.imageUrlHint
              ?: if (isYt && vid.length >= 6) "https://i.ytimg.com/vi/$vid/hqdefault.jpg" else null
          var ep =
            if (cached != null) {
              DiscourseEpisode(
                slug = cached.slug,
                seriesSlug = cached.seriesSlug,
                seriesTitle = cached.seriesTitle.ifBlank { link.creatorHint },
                title = cached.title.ifBlank { link.titleHint },
                index = cached.episodeIndex,
                durationText = cached.durationText,
                durationMs = cached.durationMs,
                audioUrl = cached.audioUrl,
                imageUrl = art,
                description = cached.description,
                language = cached.language,
                sourceType = inferSourceTypeFromSlug(cached.slug),
                startPositionMs = link.timestampMs,
              )
            } else {
              DiscourseEpisode(
                slug = link.episodeSlug,
                seriesSlug = link.seriesSlugHint.ifBlank { link.episodeSlug },
                seriesTitle = link.creatorHint.ifBlank { "Cadence" },
                title = link.titleHint.ifBlank { "Shared Talk" },
                index = 1,
                durationText = "",
                durationMs = 0L,
                audioUrl = if (isYt) link.episodeSlug else "",
                imageUrl = art,
                sourceType = inferSourceTypeFromSlug(link.episodeSlug),
                startPositionMs = link.timestampMs,
              )
            }
          // For Osho or uncached non-YouTube episodes without an audioUrl yet, fetch detail quickly
          // if online
          if (ep.audioUrl.isBlank() && !isYt && ep.seriesSlug.isNotBlank()) {
            runCatching {
                client.fetchEpisodeDetail(ep.slug, ep.seriesSlug, ep.seriesTitle, ep.index)
              }
              .getOrNull()
              ?.let { fetched -> ep = fetched.copy(startPositionMs = link.timestampMs) }
          }
          playerController.playEpisode(
            episode = ep,
            queue = listOf(ep),
            sourceSlug = null,
            hasMoreInSource = false,
            isExplicitPlay = true,
            forceStartPosition = link.timestampMs > 0L,
          )
          _externalNavEvents.trySend(ExternalNavTarget.OpenNowPlaying)
        }
      }
      is CadenceDeepLink.OpenSharedPlaylist -> {
        viewModelScope.launch {
          showMessage("Opening shared playlist...")
          val preview =
            sharedPlaylistRepository.fetchSharedPlaylist(link.shareCode, link.fallbackPayload)
          if (preview != null) {
            _activePlaylistDetailId.value = null
            _sharedPlaylistPreview.value = preview
            _externalNavEvents.trySend(ExternalNavTarget.OpenSharedPlaylist)
          } else {
            showMessage("Shared playlist link could not be loaded")
          }
        }
      }
      is CadenceDeepLink.OpenMix -> {
        val catalog = _fullSeriesList.value.ifEmpty { _seriesList.value }
        val rec = _recommendations.value
        val knownBySlug =
          (catalog + rec.audiobookPicks + rec.channelPicks + rec.bestOshoCollections).associateBy {
            it.slug
          }
        val matchedKnownMix = rec.madeForYouMixes.firstOrNull { it.id == link.mixId }
        val resolvedMix =
          matchedKnownMix
            ?: MadeForYouMix(
              id = link.mixId,
              title = link.titleHint.ifBlank { "Shared Curated Mix" },
              subtitle = link.seedSlugs.joinToString(", ") { s -> knownBySlug[s]?.title ?: s },
              badge = "SHARED MIX",
              seriesList =
                link.seedSlugs.map { sSlug ->
                  knownBySlug[sSlug]
                    ?: DiscourseSeries(
                      slug = sSlug,
                      title = sSlug,
                      language = "all",
                      episodeCount = 0,
                      imageUrl = null,
                      sourceType = inferSourceTypeFromSlug(sSlug),
                    )
                },
            )
        openMixDetail(resolvedMix)
        _externalNavEvents.trySend(ExternalNavTarget.OpenMix)
      }
    }
  }

  fun markProgressCompleted(prog: PlaybackProgressEntity) {
    viewModelScope.launch(Dispatchers.IO) {
      dao.upsertProgress(
        prog.copy(
          positionMs = prog.durationMs,
          isCompleted = true,
          lastPlayedAt = System.currentTimeMillis(),
        )
      )
      enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PROGRESS, prog.episodeSlug, false)
    }
  }

  fun deleteSeriesDownloads(slugs: List<String>) {
    slugs.forEach { downloadHelper.deleteDownload(it) }
  }

  fun setLibraryTab(tabKey: String) {
    _libraryTabKey.value = tabKey
    prefs.libraryTabKey = tabKey
  }

  fun toggleLibraryGridView() {
    val next = !_libraryGridView.value
    _libraryGridView.value = next
    prefs.libraryGridView = next
  }

  fun setLibrarySortMode(sortKey: String) {
    _librarySortKey.value = sortKey
    prefs.librarySortKey = sortKey
  }

  fun playOfflineDownloads(shuffled: Boolean = false) {
    val items = allDownloads.value
    if (items.isEmpty()) return
    val episodes =
      items.map { dl ->
        val src =
          when {
            dl.seriesSlug.startsWith("ytch:") -> ContentSource.YOUTUBE_CHANNEL
            dl.seriesSlug.startsWith("ytp:") || dl.seriesSlug.startsWith("yts:") ->
              ContentSource.YOUTUBE_PLAYLIST
            YouTubeSpokenClient.isYouTubeSlug(dl.episodeSlug) || dl.audioUrl.startsWith("ytv:") ->
              ContentSource.YOUTUBE_VIDEO
            else -> ContentSource.OSHO_WORLD
          }
        DiscourseEpisode(
          slug = dl.episodeSlug,
          seriesSlug = dl.seriesSlug,
          seriesTitle = dl.seriesTitle,
          title = dl.episodeTitle,
          index = 1,
          durationText = "",
          durationMs = dl.durationMs,
          audioUrl = dl.audioUrl,
          imageUrl = dl.imageUrl,
          sourceType = src,
        )
      }
    val queue = (if (shuffled) episodes.shuffled() else episodes).take(15)
    playerController.playEpisode(
      queue.first(),
      queue,
      sourceSlug = "downloads:all",
      hasMoreInSource = false,
    )
  }

  fun cleanupCompletedDownloads() {
    val progMap = allProgressMap.value
    val finishedSlugs =
      allDownloads.value
        .filter { dl -> progMap[dl.episodeSlug]?.isCompleted == true }
        .map { it.episodeSlug }
    finishedSlugs.forEach { downloadHelper.deleteDownload(it) }
  }

  fun editBookmarkNote(bookmarkId: Long, newNote: String) {
    val clean = newNote.trim()
    if (clean.isBlank()) return
    viewModelScope.launch(Dispatchers.IO) {
      val target = dao.getAllBookmarksList().firstOrNull { it.id == bookmarkId }
      dao.updateBookmarkNote(bookmarkId, clean)
      if (target != null) {
        enqueueCloudSyncMutation(
          CloudSyncEngine.TYPE_BOOKMARK,
          CloudSyncEngine.bookmarkKey(target.episodeSlug, target.timestampMs),
          false,
        )
      }
    }
  }

  fun downloadNextForSeries(series: DiscourseSeries, count: Int = 5) {
    viewModelScope.launch {
      try {
        val detail =
          seriesDetailCache[series.slug]
            ?: if (
                YouTubeSpokenClient.isYouTubeSlug(series.slug) ||
                  series.sourceType != ContentSource.OSHO_WORLD
              ) {
                youtubeClient.fetchDetail(series.slug)
              } else {
                client.fetchSeriesDetail(series.slug)
              }
              .also { fetched ->
                if (fetched.episodes.isNotEmpty()) seriesDetailCache[series.slug] = fetched
              }
        downloadNextBatch(detail.episodes, count)
      } catch (_: Exception) {}
    }
  }

  fun markEpisodePlayed(ep: DiscourseEpisode, completed: Boolean) {
    viewModelScope.launch(Dispatchers.IO) {
      if (!completed) {
        dao.deleteProgress(ep.slug)
      } else {
        dao.upsertProgress(
          PlaybackProgressEntity(
            episodeSlug = ep.slug,
            seriesSlug = ep.seriesSlug,
            seriesTitle = ep.seriesTitle,
            episodeTitle = ep.title,
            imageUrl = ep.imageUrl,
            audioUrl = ep.audioUrl,
            positionMs = ep.durationMs,
            durationMs = ep.durationMs,
            isCompleted = true,
          )
        )
        enqueueCloudSyncMutation(CloudSyncEngine.TYPE_PROGRESS, ep.slug, false)
      }
    }
  }

  fun loadMoreSeriesEpisodes() {
    val current = _seriesDetail.value ?: return
    if (_isLoadingMoreEpisodes.value || !current.hasMoreEpisodes) return
    viewModelScope.launch {
      _isLoadingMoreEpisodes.value = true
      try {
        val (newEpisodes, hasMore) = youtubeClient.loadMoreDetailEpisodes(current.series.slug)
        val existingSlugs = current.episodes.map { it.slug }.toHashSet()
        val appended = newEpisodes.filter { existingSlugs.add(it.slug) }
        val merged = current.episodes + appended
        val keptTotal =
          maxOf(current.series.totalCatalogCount, current.series.episodeCount, merged.size)
        val updated =
          current.copy(
            series = current.series.copy(episodeCount = keptTotal, totalCatalogCount = keptTotal),
            episodes = merged,
            hasMoreEpisodes = hasMore,
          )
        seriesDetailCache[current.series.slug] = updated
        if (_seriesDetail.value?.series?.slug == current.series.slug) {
          _seriesDetail.value = updated
        }
      } catch (_: Exception) {} finally {
        _isLoadingMoreEpisodes.value = false
      }
    }
  }

  @Suppress("UNUSED_PARAMETER")
  private fun launchAutoPaginateDetailIfNeeded(
    seriesSlug: String,
    initialDetail: SeriesDetailResult,
  ) {
    // Auto-pagination loop (180–1,000 eps) on channel open is disabled.
    // Episodes paginate strictly on user scroll, channel search, or explicit load-all action.
  }

  fun loadAllSeriesEpisodes(maxTotal: Int = 1000) {
    val current = _seriesDetail.value ?: return
    if (_isLoadingMoreEpisodes.value || !current.hasMoreEpisodes) return
    viewModelScope.launch {
      _isLoadingMoreEpisodes.value = true
      try {
        var detail = _seriesDetail.value ?: return@launch
        val initialSlug = detail.series.slug
        while (detail.hasMoreEpisodes && detail.episodes.size < maxTotal) {
          if (_seriesDetail.value?.series?.slug != initialSlug) break
          val (newEpisodes, hasMore) = youtubeClient.loadMoreDetailEpisodes(detail.series.slug)
          val existingSlugs = detail.episodes.map { it.slug }.toHashSet()
          val appended = newEpisodes.filter { existingSlugs.add(it.slug) }
          if (appended.isEmpty()) {
            detail = detail.copy(hasMoreEpisodes = false)
            seriesDetailCache[detail.series.slug] = detail
            if (_seriesDetail.value?.series?.slug == initialSlug) {
              _seriesDetail.value = detail
            }
            break
          }
          val merged = detail.episodes + appended
          val keptTotal =
            maxOf(detail.series.totalCatalogCount, detail.series.episodeCount, merged.size)
          detail =
            detail.copy(
              series = detail.series.copy(episodeCount = keptTotal, totalCatalogCount = keptTotal),
              episodes = merged,
              hasMoreEpisodes = hasMore,
            )
          seriesDetailCache[detail.series.slug] = detail
          if (_seriesDetail.value?.series?.slug == initialSlug) {
            _seriesDetail.value = detail
          }
          if (!hasMore) break
        }
      } catch (_: Exception) {} finally {
        _isLoadingMoreEpisodes.value = false
      }
    }
  }

  fun resolveCreatorSlug(
    episode: DiscourseEpisode,
    hintSlug: String?,
    onResolved: (String) -> Unit,
  ) {
    if (!hintSlug.isNullOrBlank() && !hintSlug.startsWith("ytv:")) {
      onResolved(hintSlug)
      return
    }
    val isYt =
      YouTubeSpokenClient.isYouTubeSlug(episode.slug) ||
        episode.audioUrl.startsWith("ytv:") ||
        episode.sourceType != ContentSource.OSHO_WORLD
    if (!isYt) {
      if (episode.seriesSlug.isNotBlank()) onResolved(episode.seriesSlug)
      return
    }
    viewModelScope.launch {
      val ytRef = episode.slug.takeIf { it.startsWith("ytv:") } ?: episode.audioUrl
      val resolved =
        youtubeClient.resolveChannelSlugForVideo(ytRef)
          ?: hintSlug?.takeIf { it.isNotBlank() }
          ?: episode.seriesSlug.takeIf { it.isNotBlank() }
          ?: episode.slug
      onResolved(resolved)
    }
  }

  fun downloadNextBatch(episodes: List<DiscourseEpisode>, count: Int = 5) {
    val dlMap = downloadsMap.value
    val progMap = allProgressMap.value
    episodes
      .filter { ep -> !dlMap.containsKey(ep.slug) && progMap[ep.slug]?.isCompleted != true }
      .take(count)
      .forEach { ep -> downloadHelper.startDownload(ep) }
  }

  fun observeBookmarksForEpisode(slug: String) = dao.observeBookmarksForEpisode(slug)

  fun loadAboutForEpisode(episode: DiscourseEpisode, userInitiated: Boolean = true) {
    if (userInitiated) {
      playerController.bypassAboutPriorityGate(episode.slug)
    }
    if (
      !userInitiated &&
        aboutJob?.isActive == true &&
        _episodeAbout.value?.episodeSlug == episode.slug
    ) {
      return
    }
    if (_episodeAbout.value?.episodeSlug == episode.slug && !_episodeAbout.value!!.isLoading) return
    val isYt =
      YouTubeSpokenClient.isYouTubeSlug(episode.slug) ||
        YouTubeSpokenClient.isYouTubeSlug(episode.seriesSlug) ||
        episode.audioUrl.startsWith("ytv:") ||
        episode.sourceType != ContentSource.OSHO_WORLD

    val initialCreator = episode.seriesTitle.ifBlank { episode.language }.ifBlank { "Speaker" }
    _episodeAbout.value =
      EpisodeAboutState(
        episodeSlug = episode.slug,
        isLoading = true,
        episodeDescription = episode.description.takeIf { it.isNotBlank() } ?: "",
        publishedOrMeta = episode.durationText,
        creatorName = initialCreator,
        creatorId =
          episode.seriesSlug.removePrefix("ytch:").takeIf {
            episode.seriesSlug.startsWith("ytch:")
          },
        creatorSeriesSlug = episode.seriesSlug.ifBlank { if (isYt) episode.slug else "" },
        creatorAvatarUrl = episode.imageUrl,
        creatorBio = if (!isYt) "Discourse series: ${episode.seriesTitle}" else "",
        isChannelSource = isYt,
      )

    aboutJob?.cancel()
    aboutJob =
      viewModelScope.launch {
        try {
          if (!userInitiated) {
            // Defer passive About metadata (which can trigger a NewPipe watch-page scrape)
            // strictly until STEADY_B so startup audio/video bandwidth stays 100% uncontended.
            val proceed =
              playerController.awaitWaveBOrBypass(
                episode.slug,
                com.oshostream.app.player.PlaybackPriorityGate.FEATURE_ABOUT,
              )
            if (!proceed) return@launch
          }
          if (isYt) {
            val ytId =
              when {
                episode.slug.startsWith("ytv:") || episode.slug.startsWith("ytc_ep:") ->
                  episode.slug
                episode.audioUrl.startsWith("ytv:") || episode.audioUrl.startsWith("ytc_ep:") ->
                  episode.audioUrl
                else -> episode.slug
              }
            val meta = youtubeClient.fetchVideoAboutMetadata(ytId)
            val chaps = youtubeClient.getCachedChapters(ytId)
            if (chaps.size >= 2) {
              playerController.updateChaptersForEpisode(episode.slug, chaps)
            }
            val rawDesc = meta.description.ifBlank { episode.description }
            val cleanDesc = sanitizeEpisodeDescription(rawDesc)
            val cleanBio =
              sanitizeCreatorBio(meta.channelBio).ifBlank {
                "${meta.channelName} • Spoken commentary & talks."
              }
            val chSlug =
              if (!meta.channelId.isNullOrBlank()) "ytch:${meta.channelId}"
              else episode.seriesSlug.ifBlank { episode.slug }
            _episodeAbout.value =
              EpisodeAboutState(
                episodeSlug = episode.slug,
                isLoading = false,
                episodeDescription = cleanDesc,
                publishedOrMeta = meta.uploadDate.ifBlank { episode.durationText },
                creatorName = meta.channelName,
                creatorId = meta.channelId,
                creatorSeriesSlug = chSlug,
                creatorAvatarUrl = meta.channelAvatarUrl ?: episode.imageUrl,
                creatorBio = cleanBio,
                isChannelSource = true,
              )
          } else {
            val fullEp =
              if (episode.description.isBlank()) {
                try {
                  client.fetchEpisodeDetail(
                    episode.slug,
                    episode.seriesSlug,
                    episode.seriesTitle,
                    episode.index,
                  )
                } catch (e: kotlinx.coroutines.CancellationException) {
                  throw e
                } catch (_: Exception) {
                  episode
                }
              } else episode

            val detail =
              try {
                client.fetchSeriesDetail(episode.seriesSlug)
              } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
              } catch (_: Exception) {
                null
              }
            val localCatalogMatch =
              if (detail == null) {
                try {
                  client.fetchCatalogSeries("all").firstOrNull { it.slug == episode.seriesSlug }
                } catch (e: kotlinx.coroutines.CancellationException) {
                  throw e
                } catch (_: Exception) {
                  null
                }
              } else null
            val epCount = detail?.series?.episodeCount ?: localCatalogMatch?.episodeCount ?: 0
            val lang =
              (detail?.series?.language ?: localCatalogMatch?.language ?: episode.language)
                .replaceFirstChar { it.uppercase() }
            val seriesBio = buildString {
              append("Discourse Archive • $lang Series")
              if (epCount > 0) append(" • $epCount talks")
            }
            val cleanEpDesc =
              sanitizeEpisodeDescription(
                fullEp.description.ifBlank {
                  "Discourse #${fullEp.index} from ${fullEp.seriesTitle}."
                }
              )
            _episodeAbout.value =
              EpisodeAboutState(
                episodeSlug = episode.slug,
                isLoading = false,
                episodeDescription = cleanEpDesc,
                publishedOrMeta = fullEp.durationText.ifBlank { "$lang Discourse" },
                creatorName = episode.seriesTitle.ifBlank { "Speaker" },
                creatorId = null,
                creatorSeriesSlug = episode.seriesSlug,
                creatorAvatarUrl = detail?.series?.imageUrl ?: episode.imageUrl,
                creatorBio = seriesBio,
                isChannelSource = false,
              )
          }
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (e: Exception) {
          android.util.Log.w("EpisodeAbout", "Failed loading about for ${episode.slug}", e)
          _episodeAbout.value = _episodeAbout.value?.copy(isLoading = false)
        }
      }
  }

  private fun sanitizeCreatorBio(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val lines =
      raw
        .replace("\r\n", "\n")
        .split('\n')
        .flatMap { it.split('|') }
        .map { it.trim() }
        .filter { segment ->
          if (segment.isBlank()) return@filter false
          val low = segment.lowercase()
          val isSpam =
            low.contains("brand enquiry") ||
              low.contains("business enquiry") ||
              low.contains("business inquiry") ||
              low.contains("sponsorship") ||
              low.contains("collaboration") ||
              low.contains("collab@") ||
              low.contains("follow us on") ||
              low.contains("subscribe to") ||
              low.contains("join our telegram") ||
              emailRegex.containsMatchIn(segment) ||
              urlRegex.containsMatchIn(segment)
          !isSpam
        }
    return lines
      .joinToString(" • ")
      .replace(multiSpaceRegex, " ")
      .trim(' ', '•', '-', '|')
      .takeIf { it.length >= 8 }
      .orEmpty()
  }

  private fun sanitizeEpisodeDescription(raw: String): String {
    if (raw.isBlank()) return ""
    return raw
      .replace("\r\n", "\n")
      .split('\n')
      .map { it.trimEnd() }
      .filterNot { line ->
        val low = line.trim().lowercase()
        low.startsWith("for brand enquiry") ||
          low.startsWith("business enquiry") ||
          low.startsWith("business inquiry") ||
          low.startsWith("follow me on") ||
          low.startsWith("follow us on")
      }
      .joinToString("\n")
      .replace(multiNewlineRegex, "\n")
      .trim()
  }

  fun loadTranscriptForEpisode(
    episode: DiscourseEpisode,
    durationMs: Long,
    forceRefresh: Boolean = false,
    userInitiated: Boolean = true,
  ) {
    if (userInitiated) {
      playerController.bypassTranscriptPriorityGate(episode.slug)
    }
    if (
      !forceRefresh &&
        _currentTranscript.value?.episodeSlug == episode.slug &&
        !_isLoadingTranscript.value
    )
      return
    if (
      !userInitiated &&
        !forceRefresh &&
        transcriptJob?.isActive == true &&
        _currentTranscript.value?.episodeSlug != episode.slug
    ) {
      return
    }
    transcriptJob?.cancel()
    lateinit var currentJob: Job
    currentJob =
      viewModelScope.launch {
        _isLoadingTranscript.value = true
        _transcriptError.value = null
        if (!forceRefresh) _currentTranscript.value = null
        try {
          if (!userInitiated) {
            val proceed =
              playerController.awaitWaveBOrBypass(
                episode.slug,
                com.oshostream.app.player.PlaybackPriorityGate.FEATURE_TRANSCRIPT,
              )
            if (!proceed) return@launch
          }
          _currentTranscript.value = transcriptRepo.getTranscript(episode, durationMs)
        } catch (e: kotlinx.coroutines.CancellationException) {
          throw e
        } catch (_: Exception) {
          _currentTranscript.value = null
          _transcriptError.value = "Could not load transcript right now"
        } finally {
          if (transcriptJob == currentJob) {
            _isLoadingTranscript.value = false
          }
        }
      }
    transcriptJob = currentJob
  }

  fun calibrateTranscriptAtLine(lineIndex: Int) {
    val t = _currentTranscript.value ?: return
    _currentTranscript.value =
      transcriptRepo.recalibrateFromLine(
        transcript = t,
        lineIndex = lineIndex,
        currentPosMs = playerController.currentPositionMs,
        totalDurationMs = playerController.currentDurationMs,
      )
  }

  fun generateOfflineAiTranscript(episode: DiscourseEpisode) {
    transcriptJob?.cancel()
    val currentJob =
      viewModelScope.launch {
        _isLoadingTranscript.value = true
        try {
          val existingDl = withContext(Dispatchers.IO) { dao.getDownload(episode.slug) }
          val localFile =
            if (existingDl != null && File(existingDl.localPath).exists()) {
              File(existingDl.localPath)
            } else {
              val res = downloadHelper.performDownloadSync(episode)
              if (res == com.oshostream.app.data.local.DownloadHelper.DownloadOutcome.SUCCESS) {
                withContext(Dispatchers.IO) {
                  dao.getDownload(episode.slug)?.localPath?.let { File(it) }
                }
              } else null
            }
          if (localFile != null && localFile.exists()) {
            val result =
              com.oshostream.app.data.local.MediaProcessingUtils.generateOfflineTranscript(
                context = app,
                episodeSlug = episode.slug,
                episodeTitle = episode.title,
                localAudioFile = localFile,
                dao = dao,
              )
            if (result.transcript != null) {
              _currentTranscript.value = result.transcript
            }
          }
        } finally {
          _isLoadingTranscript.value = false
        }
      }
    transcriptJob = currentJob
  }

  fun startOfflineVideoDownload(episode: DiscourseEpisode) {
    viewModelScope.launch { downloadHelper.downloadVideoForOffline(episode) }
  }

  @OptIn(UnstableApi::class)
  fun refreshCacheSize() {
    viewModelScope.launch(Dispatchers.IO) {
      val playerCacheDir = File(app.filesDir, "player_cache")
      val videoHeadCacheDir = File(app.cacheDir, "video_head_cache")
      val playerBytes =
        if (playerCacheDir.exists()) {
          playerCacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else 0L
      val videoHeadBytes =
        if (videoHeadCacheDir.exists()) {
          videoHeadCacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else 0L
      _streamCacheBytes.value = playerBytes + videoHeadBytes
    }
  }

  @OptIn(UnstableApi::class)
  fun clearStreamCache() {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        val cache = ExoCacheProvider.getCache(app)
        cache.keys.toList().forEach { key -> cache.removeResource(key) }
      }
      runCatching {
        File(app.cacheDir, "video_head_cache").deleteRecursively()
      }
      refreshCacheSize()
    }
  }

  fun updateSetting(transform: (AppSettingsState) -> AppSettingsState) {
    val prev = _settings.value
    val next = transform(prev)
    _settings.value = next
    val offlineChanged = next.offlineMode != _offlineMode.value
    val loudnessChanged = next.loudnessMode != prev.loudnessMode
    val crossfadeChanged = next.crossfadeSeconds != prev.crossfadeSeconds
    val sleepFadeChanged = next.sleepFadeOutSeconds != prev.sleepFadeOutSeconds
    val speedChanged = next.defaultSpeed != prev.defaultSpeed
    prefs.editBatch {
      putBoolean("smart_rewind", next.smartRewind)
      putBoolean("shake_sleep", next.shakeSleep)
      putBoolean("output_aware_clarity", next.outputAwareClarity)
      putBoolean("wifi_auto_dl_next2", next.wifiAutoDlNext2)
      putBoolean("auto_cleanup_dl", next.autoCleanupCompleted)
      putBoolean("sleep_chime", next.sleepChime)
      putString("stream_quality", next.streamQualityMode)
      putBoolean("continuous_play", next.continuousPlay)
      putInt("skip_back_sec", next.skipBackSec)
      putInt("skip_forward_sec", next.skipForwardSec)
      putBoolean("remember_per_series_speed", next.rememberPerSeriesSpeed)
      putString("download_quality_mode", next.downloadQualityMode)
      putBoolean("sponsor_block_enabled", next.sponsorBlockEnabled)
      putBoolean("dearrow_enabled", next.deArrowEnabled)
      putBoolean("waveform_scrubber_enabled", next.waveformScrubberEnabled)
      putBoolean("video_subtitles_enabled", next.videoSubtitlesEnabled)
      putFloat("subtitle_text_size_sp", next.subtitleTextSizeSp.coerceIn(12f, 28f))
      putBoolean("larger_mini_player_video", next.largerMiniPlayerVideo)
      putBoolean("pip_enabled", next.pipEnabled)
      putBoolean("live_capsule_enabled", next.liveCapsuleEnabled)
      putString("auto_open_player_behavior", next.autoOpenPlayerBehavior)
      putBoolean("wifi_genre_sweeps_enabled", next.wifiGenreSweepsEnabled)
      putBoolean("yt_sync_read_enabled", next.youtubeSyncReadEnabled)
      putBoolean("yt_sync_write_enabled", next.youtubeSyncWriteEnabled)
      if (offlineChanged) putBoolean("offline_mode", next.offlineMode)
      if (loudnessChanged) putString("loudness_mode", next.loudnessMode)
      if (crossfadeChanged) putInt("crossfade_sec", next.crossfadeSeconds.coerceIn(0, 8))
      if (sleepFadeChanged) putInt("sleep_fade_out_sec", next.sleepFadeOutSeconds.coerceIn(0, 30))
      if (speedChanged) putFloat("default_speed", next.defaultSpeed)
    }
    playerController.syncSkipIntervals(next.skipBackSec, next.skipForwardSec)
    com.oshostream.app.player.LiveCapsuleBridge.setSettingEnabled(next.liveCapsuleEnabled)
    youtubeClient.sessionManager.setReadSyncEnabled(next.youtubeSyncReadEnabled)
    youtubeClient.sessionManager.setWriteSyncEnabled(next.youtubeSyncWriteEnabled)
    if (offlineChanged) {
      _offlineMode.value = next.offlineMode
    }
    if (loudnessChanged) {
      val mode =
        runCatching { LoudnessMode.valueOf(next.loudnessMode.uppercase()) }
          .getOrDefault(LoudnessMode.OFF)
      playerController.setLoudnessMode(mode)
    }
    if (crossfadeChanged) {
      playerController.setCrossfadeSeconds(next.crossfadeSeconds)
    }
    if (sleepFadeChanged) {
      playerController.setSleepFadeOutSeconds(next.sleepFadeOutSeconds)
    }
    if (speedChanged) {
      playerController.setPlaybackSpeed(next.defaultSpeed)
    }
    enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SETTINGS, "global", false)
  }

  fun linkYouTubeAccount(cookieHeader: String, accountLabel: String = "YouTube Account") {
    youtubeClient.sessionManager.saveLinkedAccountCookies(cookieHeader, accountLabel)
    _settings.update {
      it.copy(
        youtubeAccountLinked = false,
        youtubeAccountLabel = "",
      )
    }
    if (youtubeClient.sessionManager.isAccountLinked()) {
      _settings.update {
        it.copy(
          youtubeAccountLinked = true,
          youtubeAccountLabel = accountLabel.ifBlank { "YouTube Account" },
        )
      }
      prefs.markRecommendationsDirty()
      homeRecCache.clear()
      refreshHome()
      syncYouTubeLibraryNow()
      showMessage("YouTube account connected")
    } else {
      showMessage("Could not verify YouTube session cookies — try signing in again")
    }
  }

  fun disconnectYouTubeAccount() {
    youtubeClient.sessionManager.disconnectAccountAndWipeCookies()
    prefs.youtubeSyncWriteEnabled = false
    _settings.update {
      it.copy(
        youtubeAccountLinked = false,
        youtubeAccountLabel = "",
        youtubeSyncWriteEnabled = false,
        youtubeLastSyncAtMs = 0L,
      )
    }
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { dao.clearYouTubeFeedbackQueue() }
      homeRecCache.clear()
      youtubeClient.clearRecommendationCaches()
      _recommendations.update { cur ->
        cur.copy(
          personalYouTubeChips = emptyList(),
          activeYouTubeHomeChipId = "all",
          isPersonalYouTubeFeedActive = false,
          personalYouTubeFeed = emptyList(),
        )
      }
      refreshHome()
    }
    showMessage("YouTube account disconnected & cookies wiped")
  }

  private val isSyncingYouTubeLibrary = java.util.concurrent.atomic.AtomicBoolean(false)

  fun syncYouTubeLibraryNow(silent: Boolean = false) {
    if (!isSyncingYouTubeLibrary.compareAndSet(false, true)) return
    viewModelScope.launch(Dispatchers.IO) {
      try {
        if (!youtubeClient.sessionManager.isAccountLinked()) return@launch
        val (subs, historyEps, playlists) = youtubeClient.fetchPersonalizedLibrarySnapshot()
        var importedCount = 0
        app.database.withTransaction {
          subs.forEach { ch ->
            val cid = ch.channelId ?: ch.slug.removePrefix("ytch:")
            if (cid.isNotBlank() && dao.getFollowedChannel(cid) == null) {
              dao.followChannel(
                FollowedChannelEntity(
                  channelId = cid,
                  channelName = ch.title,
                  channelUrl = "https://www.youtube.com/channel/$cid",
                  avatarUrl = ch.imageUrl,
                )
              )
              importedCount++
            }
          }
          historyEps.take(60).forEach { ep ->
            if (dao.getProgress(ep.slug) == null) {
              dao.upsertProgress(
                PlaybackProgressEntity(
                  episodeSlug = ep.slug,
                  seriesSlug = ep.seriesSlug,
                  seriesTitle = ep.seriesTitle,
                  episodeTitle = ep.title,
                  imageUrl = ep.imageUrl,
                  audioUrl = ep.audioUrl,
                  positionMs = ep.durationMs,
                  durationMs = ep.durationMs,
                  isCompleted = true,
                )
              )
              importedCount++
            }
          }
          playlists.take(20).forEach { pl ->
            dao.saveSeries(
              SavedSeriesEntity(
                seriesSlug = pl.slug,
                title = pl.title,
                language = pl.language,
                episodeCount = pl.episodeCount,
                imageUrl = pl.imageUrl,
              )
            )
          }
        }
        val nowMs = System.currentTimeMillis()
        prefs.youtubeLastSyncAtMs = nowMs
        _settings.update { it.copy(youtubeLastSyncAtMs = nowMs) }
        youtubeClient.flushPendingFeedbackQueue()
        if (!silent || importedCount > 0) {
          prefs.markRecommendationsDirty()
          homeRecCache.clear()
          refreshHome()
        }
        if (!silent) {
          showMessage(
            if (importedCount > 0) "Synced $importedCount items from YouTube"
            else "YouTube library up to date"
          )
        }
      } finally {
        isSyncingYouTubeLibrary.set(false)
      }
    }
  }

  fun exportBookmarksAndProgress() {
    viewModelScope.launch {
      runCatching {
        val (md, uri) =
          withContext(Dispatchers.IO) {
            val bookmarks = dao.getAllBookmarksList()
            val progress = dao.getAllProgressList()
            val text = buildString {
              appendLine("# Cadence Notes & Progress Backup")
              appendLine()
              appendLine("## Bookmarks (${bookmarks.size})")
              bookmarks.forEach { b ->
                val min = b.timestampMs / 60_000L
                val sec = (b.timestampMs / 1000L) % 60L
                appendLine("- **${b.episodeTitle}** (${min}:%02d) — ${b.note}".format(sec))
              }
              appendLine()
              appendLine("## Listening Progress (${progress.size})")
              progress.forEach { p ->
                val pct = if (p.durationMs > 0) (p.positionMs * 100 / p.durationMs) else 0
                appendLine("- **${p.episodeTitle}** (${p.seriesTitle}): $pct%")
              }
            }
            val dir = File(app.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "cadence_notes.md")
            file.writeText(text)
            text to FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
          }
        val intent =
          Intent(Intent.ACTION_SEND).apply {
            type = "text/markdown"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, md)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        val chooser =
          Intent.createChooser(intent, "Export Cadence Notes").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        app.startActivity(chooser)
      }.onFailure { err ->
        showMessage("Export failed: ${err.message ?: "error"}")
      }
    }
  }

  fun currentOnboardingLanguage(): String = prefs.onboardingLanguage

  fun currentOnboardingThemes(): Set<String> = prefs.getOnboardingThemes()

  fun currentOnboardingAttentionMs(): Long = prefs.onboardingAttentionMs

  fun openOnboardingManually() {
    _showOnboarding.value = true
  }

  fun skipOnboarding() {
    prefs.hasCompletedOnboarding = true
    _showOnboarding.value = false
    enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SETTINGS, "global", false)
  }

  fun completeOnboarding(language: String, themes: Set<String>, attentionMs: Long) {
    prefs.onboardingLanguage = language
    prefs.setOnboardingThemes(themes)
    prefs.onboardingAttentionMs = attentionMs
    prefs.hasCompletedOnboarding = true
    _showOnboarding.value = false
    homeRecCache.clear()
    enqueueCloudSyncMutation(CloudSyncEngine.TYPE_SETTINGS, "global", false)
    viewModelScope.launch {
      withContext(Dispatchers.IO) { dao.clearHomeFeedCache() }
      refreshHome()
      refreshProfileTasteSummary()
    }
  }

  fun refreshProfileTasteSummary() {
    viewModelScope.launch {
      val profile =
        runCatching { recommendationEngine.buildCurrentInterestProfile() }.getOrNull()
          ?: return@launch
      cachedInterestProfile = profile
      val totalMinutes = _recommendations.value.stats.totalMinutes
      val topSpeakers =
        profile.creatorScores.entries
          .filter { it.value > 0.1f }
          .sortedByDescending { it.value }
          .take(4)
          .map { it.key.replaceFirstChar { ch -> ch.uppercase() } }
      _profileTasteSummary.value =
        ProfileTasteSummary(
          attentionMedianMs = profile.attentionProfile.globalAttentionMedianMs,
          videoRatio = profile.attentionProfile.videoPreferenceRatio,
          topThemes = profile.topThemes.take(4),
          topSpeakers = topSpeakers,
          engagedPlaysCount = profile.engagedPlaysCount,
          totalHours = (totalMinutes / 60f),
          trimmedSilenceMin = prefs.totalTrimmedSilenceMs / 60_000L,
          language = prefs.onboardingLanguage,
        )
    }
  }

  fun explainPick(
    title: String,
    creator: String,
    durationMs: Long = 0L,
    episodeCount: Int = 0,
  ): String {
    val prof =
      cachedInterestProfile
        ?: return if (creator.isNotBlank()) "Curated speaker: $creator"
        else "Personalized for your taste"
    return com.oshostream.app.data.local.RecommendationScoringBrain.explainPickReason(
      title = title,
      creator = creator,
      durationMs = durationMs,
      profile = prof,
      episodeCount = episodeCount,
    )
  }

  fun sortQueueUpcoming(mode: String) {
    playerController.sortUpcomingQueue(mode)
  }

  fun seedRadioFromEpisode(episode: DiscourseEpisode) {
    playerController.seedRadioFromEpisode(episode)
    showMessage("Radio seeded from ${episode.title.take(28)}")
  }

  fun importTasteSnapshot(rawJson: String) {
    viewModelScope.launch {
      val result = recommendationEngine.importUserTasteSnapshotJson(rawJson)
      result
        .onSuccess { snap ->
          _showOnboarding.value = !prefs.hasCompletedOnboarding
          homeRecCache.clear()
          youtubeClient.clearRecommendationCaches()
          loadHome(_selectedLanguage.value, forceRefresh = true)
          refreshProfileTasteSummary()
          showMessage("Imported taste profile (${snap.onboardingThemes.size} themes)")
        }
        .onFailure { showMessage("Invalid taste snapshot JSON") }
    }
  }

  fun switchProfile(profileId: String, onAfterSwitch: () -> Unit) {
    if (profileId == activeProfile.value.id) return
    app.switchProfile(profileId)
    _profiles.value = app.profileManager.getProfiles()
    onAfterSwitch()
  }

  fun createProfileAndSwitch(rawName: String, onAfterSwitch: () -> Unit) {
    val cleanName = rawName.trim()
    if (cleanName.isBlank()) {
      showMessage("Enter a profile name first")
      return
    }
    app.createAndSwitchProfile(cleanName)
    _profiles.value = app.profileManager.getProfiles()
    onAfterSwitch()
  }

  fun deleteProfile(profileId: String, onAfterSwitch: () -> Unit) {
    if (profileId == ProfileManager.DEFAULT_PROFILE_ID) {
      showMessage("Personal default profile cannot be deleted")
      return
    }
    val wasActive = profileId == activeProfile.value.id
    if (wasActive) {
      app.switchProfile(ProfileManager.DEFAULT_PROFILE_ID)
    }
    app.profileManager.deleteProfile(profileId, app)
    _profiles.value = app.profileManager.getProfiles()
    showMessage("Profile removed")
    if (wasActive) onAfterSwitch()
  }

  fun exportTasteSnapshot() {
    val profile = activeProfile.value
    viewModelScope.launch {
      runCatching {
        val (snapshotJson, uri) =
          withContext(Dispatchers.IO) {
            val json = recommendationEngine.buildUserTasteSnapshotJson(profile.id, profile.name)
            val dir = File(app.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "cadence_taste_${profile.id}.json")
            file.writeText(json)
            json to FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
          }
        val intent =
          Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, snapshotJson)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        val chooser =
          Intent.createChooser(intent, "Export Taste Snapshot").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        app.startActivity(chooser)
      }.onFailure { err ->
        showMessage("Export failed: ${err.message ?: "error"}")
      }
    }
  }

  fun exportFullBackupToUri(uri: android.net.Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
          val payload =
            OshoFullBackupDto(
              version = 1,
              exportedAtMs = System.currentTimeMillis(),
              progress =
                dao.getAllProgressList().map {
                  BackupProgressDto(
                    episodeSlug = it.episodeSlug,
                    seriesSlug = it.seriesSlug,
                    seriesTitle = it.seriesTitle,
                    episodeTitle = it.episodeTitle,
                    imageUrl = it.imageUrl,
                    audioUrl = it.audioUrl,
                    positionMs = it.positionMs,
                    durationMs = it.durationMs,
                    playbackSpeed = it.playbackSpeed,
                    lastPlayedAt = it.lastPlayedAt,
                    isCompleted = it.isCompleted,
                  )
                },
              bookmarks =
                dao.getAllBookmarksList().map {
                  BackupBookmarkDto(
                    episodeSlug = it.episodeSlug,
                    episodeTitle = it.episodeTitle,
                    seriesTitle = it.seriesTitle,
                    timestampMs = it.timestampMs,
                    note = it.note,
                    createdAt = it.createdAt,
                  )
                },
              savedSeries =
                dao.getSavedSeriesList().map {
                  BackupSavedSeriesDto(
                    it.seriesSlug,
                    it.title,
                    it.language,
                    it.episodeCount,
                    it.imageUrl,
                    it.savedAt,
                  )
                },
              followedChannels =
                dao.getFollowedChannelsList().map {
                  BackupFollowedChannelDto(
                    it.channelId,
                    it.channelName,
                    it.channelUrl,
                    it.avatarUrl,
                    it.followedAt,
                  )
                },
              playlists =
                dao.getAllPlaylistsList().map { pl ->
                  BackupPlaylistDto(
                    playlistId = pl.playlistId,
                    name = pl.name,
                    description = pl.description,
                    coverImageUrl = pl.coverImageUrl,
                    tracks =
                      dao.getTracksForPlaylist(pl.playlistId).map { t ->
                        BackupPlaylistTrackDto(
                          episodeSlug = t.episodeSlug,
                          seriesSlug = t.seriesSlug,
                          seriesTitle = t.seriesTitle,
                          title = t.episodeTitle,
                          durationMs = t.durationMs,
                          audioUrl = t.audioUrl,
                          imageUrl = t.imageUrl,
                          language = t.language,
                          sourceType = t.sourceType,
                          positionOrder = t.positionOrder,
                        )
                      },
                  )
                },
            )
          val encoded = quoteJson.encodeToString(OshoFullBackupDto.serializer(), payload)
          app.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
            writer.write(encoded)
          }
        }
        .onSuccess { showMessage("Full Library backup saved") }
        .onFailure { err -> showMessage("Backup failed: ${err.message ?: "error"}") }
    }
  }

  fun importBackupOrOpmlFromUri(uri: android.net.Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
          val raw =
            app.contentResolver
              .openInputStream(uri)
              ?.bufferedReader()
              ?.use { it.readText() }
              .orEmpty()
              .trim()
          if (raw.isBlank()) throw IllegalArgumentException("Empty file")
          if (
            raw.contains("<opml", ignoreCase = true) || raw.contains("<outline", ignoreCase = true)
          ) {
            withContext(Dispatchers.Main) { subscribePodcastRssOrOpml(raw) }
            return@runCatching 0
          }
          val backup = quoteJson.decodeFromString(OshoFullBackupDto.serializer(), raw)
          app.database.withTransaction {
            backup.progress.forEach { p ->
              dao.upsertProgress(
                PlaybackProgressEntity(
                  episodeSlug = p.episodeSlug,
                  seriesSlug = p.seriesSlug,
                  seriesTitle = p.seriesTitle,
                  episodeTitle = p.episodeTitle,
                  imageUrl = p.imageUrl,
                  audioUrl = p.audioUrl,
                  positionMs = p.positionMs,
                  durationMs = p.durationMs,
                  playbackSpeed = p.playbackSpeed,
                  lastPlayedAt = p.lastPlayedAt,
                  isCompleted = p.isCompleted,
                )
              )
            }
            backup.bookmarks.forEach { b ->
              dao.insertBookmark(
                BookmarkEntity(
                  episodeSlug = b.episodeSlug,
                  episodeTitle = b.episodeTitle,
                  seriesTitle = b.seriesTitle,
                  timestampMs = b.timestampMs,
                  note = b.note,
                  createdAt = b.createdAt,
                )
              )
            }
            backup.savedSeries.forEach { s ->
              dao.saveSeries(
                SavedSeriesEntity(
                  s.seriesSlug,
                  s.title,
                  s.language,
                  s.episodeCount,
                  s.imageUrl,
                  s.savedAt,
                )
              )
            }
            backup.followedChannels.forEach { c ->
              dao.followChannel(
                FollowedChannelEntity(
                  c.channelId,
                  c.channelName,
                  c.channelUrl,
                  c.avatarUrl,
                  c.followedAt,
                )
              )
            }
            backup.playlists.forEach { pl ->
              dao.upsertPlaylist(
                CustomPlaylistEntity(pl.playlistId, pl.name, pl.description, pl.coverImageUrl)
              )
              dao.insertPlaylistTracks(
                pl.tracks.map { t ->
                  PlaylistTrackEntity(
                    playlistId = pl.playlistId,
                    episodeSlug = t.episodeSlug,
                    seriesSlug = t.seriesSlug,
                    seriesTitle = t.seriesTitle,
                    episodeTitle = t.title,
                    durationText = "",
                    durationMs = t.durationMs,
                    audioUrl = t.audioUrl,
                    imageUrl = t.imageUrl,
                    language = t.language,
                    sourceType = t.sourceType,
                    positionOrder = t.positionOrder,
                  )
                }
              )
            }
          }
          backup.progress.size +
            backup.bookmarks.size +
            backup.savedSeries.size +
            backup.followedChannels.size +
            backup.playlists.size
        }
        .onSuccess { importedCount ->
          if (importedCount > 0) {
            prefs.markRecommendationsDirty()
            showMessage("Restored $importedCount Library items")
          }
        }
        .onFailure { showMessage("Unsupported backup or OPML file") }
    }
  }
}

@kotlinx.serialization.Serializable
private data class OshoFullBackupDto(
  val version: Int = 1,
  val exportedAtMs: Long = 0L,
  val progress: List<BackupProgressDto> = emptyList(),
  val bookmarks: List<BackupBookmarkDto> = emptyList(),
  val savedSeries: List<BackupSavedSeriesDto> = emptyList(),
  val followedChannels: List<BackupFollowedChannelDto> = emptyList(),
  val playlists: List<BackupPlaylistDto> = emptyList(),
)

@kotlinx.serialization.Serializable
private data class BackupProgressDto(
  val episodeSlug: String,
  val seriesSlug: String,
  val seriesTitle: String,
  val episodeTitle: String,
  val imageUrl: String? = null,
  val audioUrl: String,
  val positionMs: Long,
  val durationMs: Long,
  val playbackSpeed: Float = 1.0f,
  val lastPlayedAt: Long = 0L,
  val isCompleted: Boolean = false,
)

@kotlinx.serialization.Serializable
private data class BackupBookmarkDto(
  val episodeSlug: String,
  val episodeTitle: String,
  val seriesTitle: String,
  val timestampMs: Long,
  val note: String,
  val createdAt: Long = 0L,
)

@kotlinx.serialization.Serializable
private data class BackupSavedSeriesDto(
  val seriesSlug: String,
  val title: String,
  val language: String,
  val episodeCount: Int,
  val imageUrl: String? = null,
  val savedAt: Long = 0L,
)

@kotlinx.serialization.Serializable
private data class BackupFollowedChannelDto(
  val channelId: String,
  val channelName: String,
  val channelUrl: String,
  val avatarUrl: String? = null,
  val followedAt: Long = 0L,
)

@kotlinx.serialization.Serializable
private data class BackupPlaylistDto(
  val playlistId: String,
  val name: String,
  val description: String = "",
  val coverImageUrl: String? = null,
  val tracks: List<BackupPlaylistTrackDto> = emptyList(),
)

@kotlinx.serialization.Serializable
private data class BackupPlaylistTrackDto(
  val episodeSlug: String,
  val seriesSlug: String,
  val seriesTitle: String,
  val title: String,
  val durationMs: Long,
  val audioUrl: String,
  val imageUrl: String? = null,
  val language: String = "hindi",
  val sourceType: String = "OSHO_WORLD",
  val positionOrder: Int = 0,
)

internal fun selectLatestResumeTarget(
  seriesSlug: String,
  episodes: List<DiscourseEpisode>,
  progressBySlug: Map<String, PlaybackProgressEntity>,
  channelId: String? = null,
): DiscourseEpisode? {
  val episodeSlugs = episodes.map { it.slug }.toHashSet()
  val channelSeriesSlug = channelId?.takeIf { it.isNotBlank() }?.let { "ytch:$it" }
  val latestProg =
    progressBySlug.values
      .filter { p ->
        !p.isCompleted &&
          p.positionMs > 0L &&
          (p.seriesSlug == seriesSlug ||
            (channelSeriesSlug != null && p.seriesSlug == channelSeriesSlug) ||
            p.episodeSlug in episodeSlugs)
      }
      .maxByOrNull { it.lastPlayedAt }

  if (latestProg != null) {
    val matched = episodes.firstOrNull { it.slug == latestProg.episodeSlug }
    if (matched != null) return matched
    if (
      latestProg.audioUrl.isNotBlank() || YouTubeSpokenClient.isYouTubeSlug(latestProg.episodeSlug)
    ) {
      return DiscourseEpisode(
        slug = latestProg.episodeSlug,
        seriesSlug = latestProg.seriesSlug,
        seriesTitle = latestProg.seriesTitle,
        title = latestProg.episodeTitle,
        index = 1,
        durationText = "",
        durationMs = latestProg.durationMs,
        audioUrl = latestProg.audioUrl,
        imageUrl = latestProg.imageUrl,
        sourceType = inferSourceTypeFromSlug(latestProg.episodeSlug),
        startPositionMs = latestProg.positionMs,
      )
    }
  }
  return episodes.firstOrNull()
}
