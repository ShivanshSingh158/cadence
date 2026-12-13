package com.oshostream.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oshostream.app.OshoStreamApp
import com.oshostream.app.data.local.ChannelFeedItemEntity
import com.oshostream.app.data.local.CrossSourceBridgePair
import com.oshostream.app.data.local.FollowedChannelEntity
import com.oshostream.app.data.local.HomeRecommendations
import com.oshostream.app.data.local.LecturePreviewCard
import com.oshostream.app.data.local.MadeForYouMix
import com.oshostream.app.data.local.OshoGenreClassifier
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.ProfileManager
import com.oshostream.app.data.local.RoutinePlaylistSuggestion
import com.oshostream.app.data.local.SavedSeriesEntity
import com.oshostream.app.data.local.AuthStatus
import com.oshostream.app.data.local.AuthUiState
import com.oshostream.app.data.local.SpokenContentPurityGate
import com.oshostream.app.data.local.SyncStatus
import com.oshostream.app.data.local.UserGenreWeightEntity
import com.oshostream.app.ui.util.ThumbnailPrefetcher
import com.oshostream.app.data.local.UserProfile
import com.oshostream.app.data.local.toDiscourseEpisode
import com.oshostream.app.ui.viewmodel.ProfileTasteSummary
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.model.inferSourceTypeFromSlug
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.ui.components.AnimatedEqualizerBars
import com.oshostream.app.ui.components.BlurredAuraMatteFrame
import com.oshostream.app.ui.components.CadenceEpisodeSpotlightCard
import com.oshostream.app.ui.components.CadenceExpandDiscoveryCard
import com.oshostream.app.ui.components.CadenceFilterChip
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceNewReleaseSpotlightCard
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.CadenceSkeletonHome
import com.oshostream.app.ui.components.CadenceSkeletonListeningJournal
import com.oshostream.app.ui.components.CadenceChannelCard
import com.oshostream.app.ui.components.CadenceShelfCard
import com.oshostream.app.ui.components.CadenceTintedHighlightCard
import com.oshostream.app.ui.components.CadenceUniformMediaCard
import com.oshostream.app.ui.components.rememberDelayedSkeletonVisible
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.rememberCadenceScreenGutter
import com.oshostream.app.ui.components.DiscourseArtwork
import com.oshostream.app.ui.components.ObsidianMixCoverTile
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoBottomSheet
import com.oshostream.app.ui.components.OshoCapsuleProgress
import com.oshostream.app.ui.components.OshoConfirmSheet
import com.oshostream.app.ui.components.OshoFilterChipRow
import com.oshostream.app.ui.components.OshoFollowPill
import com.oshostream.app.ui.components.OshoGroupedContainer
import com.oshostream.app.ui.components.OshoListBMixedRow
import com.oshostream.app.ui.components.OshoOfflineBanner
import com.oshostream.app.ui.components.OshoSegmentedPillSwitch
import com.oshostream.app.ui.components.OshoSeriesCoverCard
import com.oshostream.app.ui.components.OshoSheetOptionRow
import com.oshostream.app.ui.components.OshoSmartFrame
import com.oshostream.app.ui.components.OshoSmartGridCard
import com.oshostream.app.ui.components.OshoStickyTopScrim
import com.oshostream.app.ui.components.OshoSwipeToQueueBox
import com.oshostream.app.ui.components.OshoTrackRowSkeletonList
import com.oshostream.app.ui.components.OshoUnifiedMediaRow
import com.oshostream.app.ui.components.formatQuickJumpTitle
import com.oshostream.app.ui.components.isLandscapeVideoMedia
import com.oshostream.app.ui.components.rememberOshoShimmerBrush
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.theme.PlusJakartaDisplayFamily
import com.oshostream.app.ui.util.cleanEditorialTitle
import com.oshostream.app.ui.util.formatMediaDuration
import com.oshostream.app.ui.util.formatNonRepeatingSubtitle
import com.oshostream.app.ui.util.formatRemaining
import com.oshostream.app.ui.util.formatSmartEpisodeDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private sealed interface SpotlightEntry {
    val key: String
    val imageUrl: String?
    val sourceType: ContentSource
    val badge: String
    val title: String
    val subtitle: String

    data class MixEntry(val mix: MadeForYouMix) : SpotlightEntry {
        override val key: String = "mix_${mix.id}"
        override val imageUrl: String? = mix.imageUrl ?: mix.seriesList.firstOrNull()?.imageUrl
        override val sourceType: ContentSource = mix.seriesList.firstOrNull()?.sourceType ?: ContentSource.OSHO_WORLD
        override val badge: String = mix.badge.ifBlank { "CURATED MIX" }.uppercase()
        override val title: String = mix.title
        override val subtitle: String = mix.subtitle
    }

    data class PreviewEntry(val card: LecturePreviewCard) : SpotlightEntry {
        override val key: String = "prev_${card.episode.slug}"
        override val imageUrl: String? = card.episode.imageUrl
        override val sourceType: ContentSource = resolveEpisodeFrameSource(card.episode)
        override val badge: String = card.reasonTag.ifBlank { "45s PREVIEW" }.uppercase()
        override val title: String = card.episode.title
        override val subtitle: String = card.synopsis.ifBlank { card.episode.seriesTitle }
    }

    data class SeriesEntry(val series: DiscourseSeries) : SpotlightEntry {
        override val key: String = "ser_${series.slug}"
        override val imageUrl: String? = series.imageUrl
        override val sourceType: ContentSource = inferSourceTypeFromSlug(series.slug, series.sourceType)
        override val badge: String = when (sourceType) {
            ContentSource.YOUTUBE_VIDEO -> "VIDEO TALK"
            ContentSource.YOUTUBE_CHANNEL -> "CHANNEL"
            ContentSource.YOUTUBE_PLAYLIST -> "AUDIOBOOK"
            ContentSource.OSHO_WORLD -> "DISCOURSE SERIES"
        }
        override val title: String = series.title
        override val subtitle: String = formatSeriesMeta(series)
    }
}

private sealed interface HomeGridEntry {
    val key: String
    val title: String
    val subtitle: String
    val imageUrl: String?
    val sourceType: ContentSource
    val badgeText: String?

    data class SeriesCard(val series: DiscourseSeries, override val badgeText: String?) : HomeGridEntry {
        override val key: String = "grid_ser_${series.slug}"
        override val title: String = series.title
        override val subtitle: String = if (badgeText == "Book" || badgeText == "Real Book") {
            series.channelName?.takeIf { it.isNotBlank() } ?: "Unabridged Book"
        } else {
            formatSeriesMeta(series)
        }
        override val imageUrl: String? = series.imageUrl
        override val sourceType: ContentSource = inferSourceTypeFromSlug(series.slug, series.sourceType)
    }

    data class EpisodeCard(val episode: DiscourseEpisode, override val badgeText: String?) : HomeGridEntry {
        override val key: String = "grid_ep_${episode.slug}"
        override val title: String = cleanEditorialTitle(episode.title)
        override val subtitle: String = formatNonRepeatingSubtitle(
            title = episode.title,
            seriesTitle = episode.seriesTitle,
            fallbackCreator = "Talk",
            episode.durationText
        )
        override val imageUrl: String? = episode.imageUrl ?: episode.channelAvatarUrl
        override val sourceType: ContentSource = resolveEpisodeFrameSource(episode)
    }

    data class MixCard(val mix: MadeForYouMix) : HomeGridEntry {
        override val key: String = "grid_mix_${mix.id}"
        override val title: String = mix.title
        override val subtitle: String = mix.subtitle
        override val imageUrl: String? = mix.imageUrl ?: mix.seriesList.firstOrNull()?.imageUrl
        override val sourceType: ContentSource = mix.seriesList.firstOrNull()?.sourceType ?: ContentSource.OSHO_WORLD
        override val badgeText: String = "Mix"
    }
}

private sealed interface HomeFeedEntry {
    val key: String
    val title: String
    val subtitle: String
    val imageUrl: String?
    val sourceType: ContentSource

    data class EpisodeItem(val episode: DiscourseEpisode) : HomeFeedEntry {
        override val key: String = "feed_ep_${episode.slug}"
        override val title: String = cleanEditorialTitle(episode.title)
        override val subtitle: String = formatNonRepeatingSubtitle(
            title = episode.title,
            seriesTitle = episode.seriesTitle,
            fallbackCreator = "Channel",
            formatSmartEpisodeDate(episode.publishedDate),
            episode.durationText
        )
        override val imageUrl: String? = episode.imageUrl ?: episode.channelAvatarUrl
        override val sourceType: ContentSource = resolveEpisodeFrameSource(episode)
    }

    data class SeriesItem(val series: DiscourseSeries) : HomeFeedEntry {
        override val key: String = "feed_ser_${series.slug}"
        override val title: String = series.title
        override val subtitle: String = formatSeriesMeta(series)
        override val imageUrl: String? = series.imageUrl
        override val sourceType: ContentSource = inferSourceTypeFromSlug(series.slug, series.sourceType)
    }
}

private data class QuickJumpEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val sourceType: ContentSource,
    val progressFraction: Float?,
    val isCurrent: Boolean,
    val isPlaying: Boolean,
    val slug: String = "",
    val progress: PlaybackProgressEntity? = null,
    val series: DiscourseSeries? = null,
    val episode: DiscourseEpisode? = null,
    val mix: MadeForYouMix? = null
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    selectedLanguage: String,
    recommendations: HomeRecommendations,
    seriesList: List<DiscourseSeries>,
    fullCatalogList: List<DiscourseSeries> = seriesList,
    savedSeries: List<SavedSeriesEntity>,
    savedSlugs: Set<String>,
    continueListening: List<PlaybackProgressEntity>,
    followedChannels: List<FollowedChannelEntity> = emptyList(),
    followedChannelIds: Set<String> = emptySet(),
    channelFeedItems: List<ChannelFeedItemEntity> = emptyList(),
    unseenFeedCount: Int = 0,
    dislikedKeys: Set<String> = emptySet(),
    offlineMode: Boolean = false,
    isRefreshing: Boolean = false,
    selectedMood: String = "all",
    scrollToTopTick: Int = 0,
    openWhatsNewTick: Int = 0,
    previewEpisodeSlug: String?,
    isPreviewPlaying: Boolean,
    activeEpisodeSlug: String? = null,
    activeSeriesSlug: String? = null,
    isPlayerPlaying: Boolean = false,
    playbackTicks: StateFlow<PlaybackTickState> = remember { MutableStateFlow(PlaybackTickState()) },
    isLoading: Boolean,
    isLoadingMoreFeed: Boolean = false,
    error: String?,
    onSelectLanguage: (String) -> Unit,
    onRetry: () -> Unit,
    onRefreshHome: () -> Unit = onRetry,
    onLoadMoreFeed: () -> Unit = {},
    onSelectMood: (String) -> Unit = {},
    onToggleOfflineMode: (Boolean) -> Unit = {},
    onMarkWhatsNewSeen: () -> Unit = {},
    onRefreshChannelFeed: () -> Unit = {},
    onDismissRecommendation: (String, String) -> Unit = { _, _ -> },
    onPlayMix: (MadeForYouMix) -> Unit = {},
    onOpenMixDetail: (MadeForYouMix) -> Unit = onPlayMix,
    onAddToQueueNext: (DiscourseEpisode) -> Unit = {},
    onOpenSeries: (DiscourseSeries) -> Unit,
    onPlaySeriesDirect: (DiscourseSeries) -> Unit,
    onPlayEpisodeDirect: (DiscourseEpisode) -> Unit,
    onTogglePlayPause: () -> Unit = {},
    onTogglePreview: (LecturePreviewCard) -> Unit,
    onToggleSaveSeries: (DiscourseSeries) -> Unit,
    onToggleFollowChannel: (String, String, String?) -> Unit = { _, _, _ -> },
    onResumeProgress: (PlaybackProgressEntity) -> Unit,
    onOpenSearchCategory: (String) -> Unit = {},
    onSelectMasterTheme: (String) -> Unit = {},
    onBrowseAllClick: () -> Unit,
    activeProfile: UserProfile = UserProfile(ProfileManager.DEFAULT_PROFILE_ID, "Personal", "P", 0L, isDefault = true),
    profiles: List<UserProfile> = listOf(activeProfile),
    tasteSummary: ProfileTasteSummary = ProfileTasteSummary(),
    onOpenProfileSheet: () -> Unit = {},
    onSwitchProfile: (String) -> Unit = {},
    onCreateProfile: (String) -> Unit = {},
    onDeleteProfile: (String) -> Unit = {},
    onTuneTasteSeeds: () -> Unit = {},
    onExportTasteSnapshot: () -> Unit = {},
    onImportTasteSnapshot: (String) -> Unit = {},
    onExplainPick: (title: String, creator: String, durationMs: Long, episodeCount: Int) -> String = { _, creator, _, _ ->
        if (creator.isNotBlank()) "Curated from $creator" else "Personalized for your taste"
    },
    onPrewarmEpisodes: (List<DiscourseEpisode>) -> Unit = {},
    selectedHomeGenre: String = "all",
    explorationMode: String = "balanced",
    genreExploreSeries: List<DiscourseSeries> = emptyList(),
    genreExploreEpisodes: List<DiscourseEpisode> = emptyList(),
    isLoadingGenreExplore: Boolean = false,
    userGenreWeights: List<UserGenreWeightEntity> = emptyList(),
    onSelectHomeGenre: (String) -> Unit = {},
    onSetGenrePreference: (String, String) -> Unit = { _, _ -> },
    onSetExplorationMode: (String) -> Unit = {},
    onResumeRoutinePlaylist: (RoutinePlaylistSuggestion) -> Unit = {},
    onSendFeedbackMoreLikeThis: (targetKey: String, label: String, positive: Boolean, genreId: String) -> Unit = { _, _, _, _ -> },
    onOpenAppSettings: () -> Unit = {},
    authState: AuthUiState = AuthUiState(),
    onTriggerManualSync: () -> Unit = {},
    onOpenSignIn: () -> Unit = {},
    onSignOutCloud: () -> Unit = {},
    onShareSeries: (DiscourseSeries) -> Unit = {},
    onShareEpisode: (DiscourseEpisode) -> Unit = {},
    onShareMix: (MadeForYouMix) -> Unit = {},
    onSaveCloudConfig: (String, String) -> Unit = { _, _ -> },
    onNotifyCloudSettingsChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val homePrefs = remember(activeProfile.id) {
        val prefsName = (context.applicationContext as? OshoStreamApp)?.preferences?.prefsName ?: "osho_stream_prefs"
        context.getSharedPreferences(prefsName, android.content.Context.MODE_PRIVATE)
    }
    val hiddenHomeShelves = remember {
        mutableStateListOf<String>().apply {
            val saved = homePrefs.getString("hidden_home_shelves", "") ?: ""
            addAll(saved.split(",").filter { it.isNotBlank() })
        }
    }
    fun toggleHideShelf(key: String) {
        if (hiddenHomeShelves.contains(key)) hiddenHomeShelves.remove(key) else hiddenHomeShelves.add(key)
        homePrefs.edit().putString("hidden_home_shelves", hiddenHomeShelves.joinToString(",")).apply()
        onNotifyCloudSettingsChanged()
    }

    // Format filter ("all", "osho", "channels", "books") + Language switch ("all", "hindi", "english")
    var formatFilter by rememberSaveable { mutableStateOf("all") }
    var langFilter by rememberSaveable { mutableStateOf(if (selectedLanguage in listOf("hindi", "english")) selectedLanguage else "all") }
    var feedSort by rememberSaveable { mutableStateOf("all") } // "all", "unplayed", "short"
    var showAllCatalogRows by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(selectedLanguage) {
        when (selectedLanguage) {
            "hindi", "english" -> {
                formatFilter = "all"
                langFilter = selectedLanguage
            }
            "audiobooks" -> {
                langFilter = "all"
                formatFilter = "books"
            }
            "channels" -> {
                langFilter = "all"
                formatFilter = "channels"
            }
            "browse" -> {
                formatFilter = "all"
                langFilter = "all"
                feedSort = "all"
                showAllCatalogRows = true
                onSelectHomeGenre("all")
                onSelectLanguage("all")
            }
            "all" -> {
                if (formatFilter == "books" || formatFilter == "channels") formatFilter = "all"
                langFilter = "all"
            }
        }
    }

    var showWhatsNewSheet by remember { mutableStateOf(false) }
    var showCustomizeHomeSheet by remember { mutableStateOf(false) }
    var showTopicsSheet by remember { mutableStateOf(false) }
    var showGenreTunerSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showCloudConfigDialog by remember { mutableStateOf(false) }
    var quickActionSeries by remember { mutableStateOf<DiscourseSeries?>(null) }
    var quickActionEpisode by remember { mutableStateOf<DiscourseEpisode?>(null) }
    var dismissCandidate by remember { mutableStateOf<DiscourseSeries?>(null) }

    fun matchesHomeGenreSeries(s: DiscourseSeries): Boolean {
        if (selectedHomeGenre == "all") return true
        val normSelected = OshoGenreTaxonomy.normalizeGenreId(selectedHomeGenre)
        if (s.primaryGenreId == normSelected || s.primaryGenreId == selectedHomeGenre) return true
        if (s.subGenres.any { it == normSelected || it == selectedHomeGenre }) return true
        val isOshoSrc = inferSourceTypeFromSlug(s.slug, s.sourceType) == ContentSource.OSHO_WORLD
        val classified = OshoGenreClassifier.classify(
            title = s.title,
            description = s.language,
            tags = s.tags,
            isOshoSource = isOshoSrc
        )
        return classified.primaryL2Id == normSelected ||
            classified.primaryL1Id == normSelected ||
            normSelected in classified.orderedSubGenres
    }

    fun matchesHomeGenreEpisode(ep: DiscourseEpisode): Boolean {
        if (selectedHomeGenre == "all") return true
        val normSelected = OshoGenreTaxonomy.normalizeGenreId(selectedHomeGenre)
        if (ep.primaryGenreId == normSelected || ep.primaryGenreId == selectedHomeGenre) return true
        if (ep.subGenres.any { it == normSelected || it == selectedHomeGenre }) return true
        val classified = OshoGenreClassifier.classify(
            title = ep.title,
            description = "${ep.seriesTitle} ${ep.description}",
            tags = ep.tags,
            youtubeCategory = ep.youtubeCategory,
            isOshoSource = ep.sourceType == ContentSource.OSHO_WORLD && !ep.slug.startsWith("yt")
        )
        return classified.primaryL2Id == normSelected ||
            classified.primaryL1Id == normSelected ||
            normSelected in classified.orderedSubGenres
    }

    LaunchedEffect(openWhatsNewTick) {
        if (openWhatsNewTick > 0) {
            showWhatsNewSheet = true
            onMarkWhatsNewSeen()
        }
    }

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val gridColumns = when {
        screenWidthDp >= 840 -> 4
        screenWidthDp >= 600 -> 3
        else -> 2
    }
    val screenMargin = if (screenWidthDp >= 600) OshoSpacing.Space24 else OshoSpacing.Space16

    val unseenCountByChannel = remember(channelFeedItems) {
        channelFeedItems.filter { !it.isSeen }.groupingBy { it.channelId }.eachCount()
    }
    val fullCatalogSource = remember(fullCatalogList, seriesList) { fullCatalogList.ifEmpty { seriesList } }
    val seriesLookup = remember(fullCatalogSource) { fullCatalogSource.associateBy { it.slug } }
    val progressByEpisode = remember(continueListening) { continueListening.associateBy { it.episodeSlug } }
    val curatedLangById = remember { YouTubeSpokenClient.CURATED_CHANNELS.associate { it.channelHandleOrId to it.language.lowercase() } }

    fun matchesLangSeries(s: DiscourseSeries): Boolean {
        if (langFilter == "all") return true
        val chId = s.channelId ?: s.slug.removePrefix("ytch:")
        val hasDev = s.title.any { it in '\u0900'..'\u097F' }
        val hint = YouTubeSpokenClient.detectSpokenLanguageHint("${s.title} ${s.language}")
        val curLang = curatedLangById[chId]
        return when (langFilter) {
            "hindi" -> curLang == "hindi" || s.language.contains("hindi", true) || s.slug.startsWith("yts:hindi:") || hasDev || hint == "hindi"
            "english" -> curLang == "english" || s.language.contains("english", true) || s.slug.startsWith("yts:english:") || (!hasDev && hint != "hindi")
            else -> true
        }
    }

    fun matchesLangEpisode(ep: DiscourseEpisode): Boolean {
        if (langFilter == "all") return true
        val chId = ep.seriesSlug.removePrefix("ytch:")
        val hasDev = ep.title.any { it in '\u0900'..'\u097F' }
        val hint = YouTubeSpokenClient.detectSpokenLanguageHint("${ep.title} ${ep.seriesTitle}")
        val curLang = curatedLangById[chId]
        return when (langFilter) {
            "hindi" -> curLang == "hindi" || hasDev || hint == "hindi"
            "english" -> curLang != "hindi" && !hasDev && hint != "hindi"
            else -> true
        }
    }

    fun matchesFormatSource(src: ContentSource, slug: String = ""): Boolean {
        val role = YouTubeSpokenClient.channelRoleForHandle(slug)
        return when (formatFilter) {
            "osho" -> (src == ContentSource.OSHO_WORLD && !slug.startsWith("yts:")) ||
                role == com.oshostream.app.data.local.ChannelRole.DISCOURSE ||
                recommendations.youtubeDiscourses.any { it.slug == slug || it.seriesSlug == slug }
            "channels" -> (src == ContentSource.YOUTUBE_CHANNEL || src == ContentSource.YOUTUBE_VIDEO || slug.startsWith("ytch:")) &&
                role != com.oshostream.app.data.local.ChannelRole.AUDIOBOOK &&
                role != com.oshostream.app.data.local.ChannelRole.DISCOURSE
            "books" -> (src == ContentSource.YOUTUBE_PLAYLIST || slug.startsWith("yts:") ||
                (src == ContentSource.YOUTUBE_VIDEO && slug.startsWith("yt:")) ||
                (slug.startsWith("rss:") && !slug.startsWith("rss_ep:")) ||
                role == com.oshostream.app.data.local.ChannelRole.AUDIOBOOK) &&
                src != ContentSource.OSHO_WORLD
            else -> true
        }
    }

    val cleanAudiobookPool = remember(recommendations.audiobookPicks, recommendations.hindiAudiobooks, recommendations.englishAudiobooks, dislikedKeys, langFilter) {
        val filtered = (recommendations.audiobookPicks + recommendations.hindiAudiobooks + recommendations.englishAudiobooks)
            .distinctBy { it.slug }
            .filter {
                val role = YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug)
                !dislikedKeys.contains(it.slug) &&
                    matchesLangSeries(it) &&
                    SpokenContentPurityGate.isStrictAudiobookSeries(it, role)
            }
        // Preserve preference rank order within illustrated vs unillustrated items
        filtered.filter { !it.imageUrl.isNullOrBlank() } + filtered.filter { it.imageUrl.isNullOrBlank() }
    }
    val hasOshoEngagement = remember(continueListening, savedSeries, tasteSummary) {
        continueListening.any { inferSourceTypeFromSlug(it.seriesSlug) == ContentSource.OSHO_WORLD && it.positionMs >= 120_000L } ||
            savedSeries.any { inferSourceTypeFromSlug(it.seriesSlug) == ContentSource.OSHO_WORLD } ||
            tasteSummary.topThemes.any { it == "meditation_zen" || it == "advaita_vedanta" || it == "buddha_dharma" }
    }

    val liveChannelPicks = remember(recommendations.channelPicks, followedChannels, followedChannelIds, langFilter) {
        val curatedById = YouTubeSpokenClient.CURATED_CHANNELS.associateBy { it.channelHandleOrId }
        val map = LinkedHashMap<String, DiscourseSeries>()
        followedChannels.forEach { fc ->
            val role = YouTubeSpokenClient.channelRoleForHandle(fc.channelId)
            if (role == com.oshostream.app.data.local.ChannelRole.AUDIOBOOK ||
                role == com.oshostream.app.data.local.ChannelRole.DISCOURSE
            ) return@forEach
            val existing = recommendations.channelPicks.firstOrNull { (it.channelId ?: it.slug.removePrefix("ytch:")) == fc.channelId }
            val cur = curatedById[fc.channelId]
            val candidate = existing ?: DiscourseSeries(
                slug = "ytch:${fc.channelId}",
                title = fc.channelName,
                language = cur?.language ?: "Channel",
                episodeCount = 0,
                imageUrl = fc.avatarUrl,
                sourceType = ContentSource.YOUTUBE_CHANNEL,
                channelId = fc.channelId,
                channelName = fc.channelName
            )
            if (matchesLangSeries(candidate) && SpokenContentPurityGate.isStrictPodcastChannel(candidate, role)) {
                map[fc.channelId] = candidate
            }
        }
        recommendations.channelPicks.forEach { ch ->
            val chId = ch.channelId ?: ch.slug.removePrefix("ytch:")
            val role = YouTubeSpokenClient.channelRoleForHandle(chId)
            if (!map.containsKey(chId) &&
                matchesLangSeries(ch) &&
                SpokenContentPurityGate.isStrictPodcastChannel(ch, role)
            ) {
                map[chId] = ch
            }
        }
        map.values.toList()
    }

    // ZONE 1: Balanced 8-Role Quick-Jump Tiles (4 -> 6 -> 8 dynamic slots; max 1 per series/channel)
    val quickJumpItems = remember(
        continueListening, fullCatalogSource, liveChannelPicks, recommendations, savedSeries,
        cleanAudiobookPool, formatFilter, langFilter, activeEpisodeSlug, activeSeriesSlug, isPlayerPlaying
    ) {
        val list = mutableListOf<QuickJumpEntry>()
        val usedKeys = HashSet<String>()

        fun addProgressSlot(p: PlaybackProgressEntity): Boolean {
            val dedupeKey = p.seriesSlug.ifBlank { p.episodeSlug }
            val src = inferSourceTypeFromSlug(dedupeKey, ContentSource.OSHO_WORLD)
            if (!matchesFormatSource(src, p.seriesSlug) && !matchesFormatSource(src, p.episodeSlug)) return false
            if (!usedKeys.add(dedupeKey)) return false
            val matched = seriesLookup[p.seriesSlug]
                ?: liveChannelPicks.firstOrNull { it.slug == p.seriesSlug }
                ?: cleanAudiobookPool.firstOrNull { it.slug == p.seriesSlug }
            val frac = if (p.durationMs > 0L && !p.isCompleted) {
                (p.positionMs.toFloat() / p.durationMs).coerceIn(0.03f, 1f)
            } else null
            val cur = p.episodeSlug == activeEpisodeSlug || p.seriesSlug == activeSeriesSlug
            list += QuickJumpEntry(
                key = "qj_p_${p.episodeSlug}",
                title = formatQuickJumpTitle(p.episodeTitle.ifBlank { p.seriesTitle }),
                subtitle = if (p.durationMs > p.positionMs) formatRemaining(p.positionMs, p.durationMs) else "Resume",
                imageUrl = p.imageUrl ?: matched?.imageUrl,
                sourceType = matched?.let { inferSourceTypeFromSlug(it.slug, it.sourceType) } ?: src,
                progressFraction = frac,
                isCurrent = cur,
                isPlaying = cur && isPlayerPlaying,
                slug = p.episodeSlug,
                progress = p,
                series = matched
            )
            return true
        }

        fun addSeriesSlot(raw: DiscourseSeries): Boolean {
            val normSrc = inferSourceTypeFromSlug(raw.slug, raw.sourceType)
            if (!matchesFormatSource(normSrc, raw.slug) || !matchesLangSeries(raw) || !usedKeys.add(raw.slug)) return false
            val cur = isSeriesMatchActive(raw, activeEpisodeSlug, activeSeriesSlug)
            list += QuickJumpEntry(
                key = "qj_s_${raw.slug}",
                title = formatQuickJumpTitle(raw.title),
                subtitle = formatSeriesMeta(raw),
                imageUrl = raw.imageUrl,
                sourceType = normSrc,
                progressFraction = null,
                isCurrent = cur,
                isPlaying = cur && isPlayerPlaying,
                slug = raw.slug,
                series = raw.copy(sourceType = normSrc)
            )
            return true
        }

        fun isEpisodeTrustedForDiscovery(raw: DiscourseEpisode): Boolean {
            if (raw.sourceType == ContentSource.OSHO_WORLD || raw.slug.startsWith("rss:") || raw.seriesSlug.startsWith("rss:")) {
                return true
            }
            val chId = raw.seriesSlug.removePrefix("ytch:").ifBlank { raw.language }
            val tier0 = followedChannelIds.contains(chId) || YouTubeSpokenClient.isCuratedHandle(chId)
            val ev = SpokenContentPurityGate.evaluateTrack(
                title = raw.title,
                uploader = raw.seriesTitle,
                description = raw.description,
                tags = raw.tags + raw.subGenres,
                youtubeCategory = raw.youtubeCategory,
                durationMs = raw.durationMs,
                isTrustedTier0 = tier0
            )
            return ev.isClean && (tier0 || ev.spokenQualityScore >= SpokenContentPurityGate.MIN_TALK_QUALITY_SCORE)
        }

        fun addEpisodeSlot(raw: DiscourseEpisode): Boolean {
            if (!isEpisodeTrustedForDiscovery(raw)) return false
            val dedupeKey = raw.seriesSlug.ifBlank { raw.slug }
            val src = resolveEpisodeFrameSource(raw)
            if (!matchesFormatSource(src, raw.seriesSlug) && !matchesFormatSource(src, raw.slug)) return false
            if (!matchesLangEpisode(raw) || !usedKeys.add(dedupeKey)) return false
            val cur = raw.slug == activeEpisodeSlug
            list += QuickJumpEntry(
                key = "qj_e_${raw.slug}",
                title = formatQuickJumpTitle(raw.title),
                subtitle = raw.durationText.ifBlank { cleanEditorialTitle(raw.seriesTitle) },
                imageUrl = raw.imageUrl ?: raw.channelAvatarUrl,
                sourceType = src,
                progressFraction = null,
                isCurrent = cur,
                isPlaying = cur && isPlayerPlaying,
                slug = raw.slug,
                episode = raw
            )
            return true
        }

        fun addMixSlot(mix: MadeForYouMix): Boolean {
            if (formatFilter == "books" || formatFilter == "channels") return false
            val mixKey = "mix_${mix.id}"
            if (!usedKeys.add(mixKey)) return false
            val cur = mix.seriesList.any { it.slug == activeSeriesSlug }
            val lead = mix.seriesList.firstOrNull { !it.imageUrl.isNullOrBlank() } ?: mix.seriesList.firstOrNull()
            list += QuickJumpEntry(
                key = "qj_m_${mix.id}",
                title = mix.title,
                subtitle = mix.badge,
                imageUrl = mix.imageUrl ?: lead?.imageUrl,
                sourceType = lead?.let { inferSourceTypeFromSlug(it.slug, it.sourceType) } ?: ContentSource.OSHO_WORLD,
                progressFraction = null,
                isCurrent = cur,
                isPlaying = cur && isPlayerPlaying,
                slug = lead?.slug.orEmpty(),
                mix = mix
            )
            return true
        }

        val activeResumes = continueListening
            .filter { !it.isCompleted && (it.durationMs <= 0L || it.positionMs.toFloat() / it.durationMs < 0.93f) }
            .sortedByDescending { it.lastPlayedAt }

        val engagedSignals = activeResumes.size + savedSeries.size + followedChannels.size
        val targetCount = when {
            engagedSignals <= 1 -> 4
            engagedSignals <= 4 -> 6
            else -> 8
        }

        // Slot 1: Active Resume #1
        activeResumes.firstOrNull { addProgressSlot(it) }
        // Slot 2: Top Saved Anchor (or Resume #2)
        savedSeries.firstOrNull { sv ->
            val src = inferSourceTypeFromSlug(sv.seriesSlug)
            addSeriesSlot(
                DiscourseSeries(
                    slug = sv.seriesSlug,
                    title = sv.title,
                    language = sv.language,
                    episodeCount = sv.episodeCount,
                    imageUrl = sv.imageUrl,
                    sourceType = src
                )
            )
        } ?: activeResumes.drop(1).firstOrNull { addProgressSlot(it) }
        // Slot 3: Current Time-of-Day Routine Match
        recommendations.routinePlaylists.firstOrNull()?.let { r ->
            val src = inferSourceTypeFromSlug(r.sourceSlug, r.resumeEpisode.sourceType)
            if (matchesFormatSource(src, r.sourceSlug) && usedKeys.add(r.sourceSlug)) {
                val cur = r.resumeEpisode.slug == activeEpisodeSlug || r.sourceSlug == activeSeriesSlug
                val frac = if (r.resumeEpisode.durationMs > 0L) (r.resumePositionMs.toFloat() / r.resumeEpisode.durationMs).coerceIn(0.03f, 1f) else null
                list += QuickJumpEntry(
                    key = "qj_rt_${r.id}",
                    title = formatQuickJumpTitle(r.title),
                    subtitle = r.leftOffLabel,
                    imageUrl = r.imageUrl ?: r.resumeEpisode.imageUrl,
                    sourceType = src,
                    progressFraction = frac,
                    isCurrent = cur,
                    isPlaying = cur && isPlayerPlaying,
                    slug = r.resumeEpisode.slug,
                    progress = PlaybackProgressEntity(
                        episodeSlug = r.resumeEpisode.slug,
                        seriesSlug = r.sourceSlug,
                        seriesTitle = r.sourceTitle,
                        episodeTitle = r.resumeEpisode.title,
                        positionMs = r.resumePositionMs,
                        durationMs = r.resumeEpisode.durationMs,
                        audioUrl = r.resumeEpisode.audioUrl,
                        imageUrl = r.imageUrl ?: r.resumeEpisode.imageUrl,
                        lastPlayedAt = System.currentTimeMillis()
                    ),
                    series = seriesLookup[r.sourceSlug]
                )
            }
        }
        // Slot 4: Active Resume #2
        activeResumes.firstOrNull { p -> addProgressSlot(p) }
        // Slot 5: Fresh Unseen Upload from Followed Channel
        if (list.size < targetCount) {
            recommendations.channelEpisodes.firstOrNull { ep ->
                SpokenContentPurityGate.evaluateEpisode(ep).isClean && addEpisodeSlot(ep)
            }
        }
        // Slot 6: Personal Top Mix
        if (list.size < targetCount) {
            recommendations.madeForYouMixes.firstOrNull { addMixSlot(it) }
        }
        // Slot 7: Classic Verified Book
        if (list.size < targetCount) {
            cleanAudiobookPool.firstOrNull { !it.imageUrl.isNullOrBlank() && addSeriesSlot(it) }
        }
        // Slot 8: Discovery Wildcard (Adjacent Explore or Top Trending)
        if (list.size < targetCount) {
            (recommendations.exploreAdjacentItems + recommendations.trendingPodcasts)
                .firstOrNull { SpokenContentPurityGate.evaluateEpisode(it).isClean && addEpisodeSlot(it) }
        }

        // Fill any remaining budget cleanly within active format tab
        val fillers: List<Any> = when (formatFilter) {
            "channels" -> liveChannelPicks + recommendations.trendingPodcasts + recommendations.channelEpisodes
            "books" -> cleanAudiobookPool.filter { !it.imageUrl.isNullOrBlank() } + cleanAudiobookPool
            "osho" -> recommendations.bestOshoCollections + fullCatalogSource.take(8)
            else -> activeResumes + liveChannelPicks.take(2) + cleanAudiobookPool.take(2) + recommendations.bestOshoCollections + fullCatalogSource.take(8)
        }
        fillers.forEach { raw ->
            if (list.size >= targetCount) return@forEach
            when (raw) {
                is PlaybackProgressEntity -> addProgressSlot(raw)
                is DiscourseSeries -> addSeriesSlot(raw)
                is DiscourseEpisode -> addEpisodeSlot(raw)
            }
        }
        list.take(targetCount)
    }

    val dedupeSeriesSlugs = remember(quickJumpItems) {
        quickJumpItems.mapNotNull { it.series?.slug ?: it.progress?.seriesSlug }.toHashSet()
    }
    val dedupeEpisodeSlugs = remember(quickJumpItems) {
        quickJumpItems.mapNotNull { it.progress?.episodeSlug ?: it.episode?.slug }.toHashSet()
    }
    val dedupeTitleKeys = remember(quickJumpItems) {
        quickJumpItems.flatMap { entry ->
            listOfNotNull(
                com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(entry.title).takeIf { it.isNotBlank() },
                entry.episode?.title?.let { com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(it) }?.takeIf { it.isNotBlank() },
                entry.series?.title?.let { com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(it) }?.takeIf { it.isNotBlank() },
                entry.progress?.episodeTitle?.let { com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(it) }?.takeIf { it.isNotBlank() }
            )
        }.toHashSet()
    }

    // ZONE 2: Swipeable Spotlight Deck (combines Mixes + 45s Preview + Hero Series into 1 card)
    val spotlightItems = remember(recommendations, fullCatalogSource, formatFilter, langFilter, dedupeSeriesSlugs, dedupeEpisodeSlugs) {
        buildList<SpotlightEntry> {
            if (formatFilter == "all" || formatFilter == "osho") {
                recommendations.madeForYouMixes.take(2).forEach { add(SpotlightEntry.MixEntry(it)) }
                recommendations.previewCards.firstOrNull {
                    it.episode.slug !in dedupeEpisodeSlugs && matchesLangEpisode(it.episode)
                }?.let { add(SpotlightEntry.PreviewEntry(it)) }
            }
            val heroSeriesPool = when (formatFilter) {
                "books" -> recommendations.audiobookPicks
                "channels" -> liveChannelPicks
                "osho" -> recommendations.bestOshoCollections.ifEmpty { fullCatalogSource }
                else -> recommendations.audiobookPicks.take(2) + recommendations.bestOshoCollections.take(2) + fullCatalogSource
            }
            heroSeriesPool.filter {
                it.slug !in dedupeSeriesSlugs &&
                    !dislikedKeys.contains(it.slug) &&
                    matchesLangSeries(it) &&
                    matchesFormatSource(inferSourceTypeFromSlug(it.slug, it.sourceType), it.slug) &&
                    SpokenContentPurityGate.evaluateSeries(
                        it,
                        isAudiobookContext = formatFilter == "books" || it.slug.startsWith("yts:")
                    ).isClean
            }.take(2).forEach { add(SpotlightEntry.SeriesEntry(it)) }
        }.distinctBy { it.key }.take(4)
    }

    val spotlightUsedSlugs = remember(dedupeSeriesSlugs, spotlightItems) {
        HashSet(dedupeSeriesSlugs).apply {
            spotlightItems.forEach {
                if (it is SpotlightEntry.SeriesEntry) add(it.series.slug)
            }
        }
    }

    // ZONE 3B: Combined 2-Column Smart Grid (Balanced 10-16 mixed cards, strict purity & diversity!)
    val mixedGridItems = remember(
        recommendations, fullCatalogSource, liveChannelPicks, cleanAudiobookPool, hasOshoEngagement,
        formatFilter, langFilter, selectedHomeGenre, showAllCatalogRows,
        genreExploreSeries, genreExploreEpisodes, spotlightUsedSlugs, dedupeEpisodeSlugs, dislikedKeys
    ) {
        val pool = mutableListOf<HomeGridEntry>()
        val used = HashSet<String>(spotlightUsedSlugs)
        val usedEps = HashSet<String>(dedupeEpisodeSlugs)

        val genreSeriesInjection = if (selectedHomeGenre != "all") genreExploreSeries else emptyList()
        val genreEpInjection = if (selectedHomeGenre != "all") genreExploreEpisodes else emptyList()

        val oshoPool = (recommendations.bestOshoCollections + recommendations.deepDives + fullCatalogSource + genreSeriesInjection)
            .filter {
                val src = inferSourceTypeFromSlug(it.slug, it.sourceType)
                src == ContentSource.OSHO_WORLD &&
                    it.slug !in used &&
                    !dislikedKeys.contains(it.slug) &&
                    matchesLangSeries(it) &&
                    matchesHomeGenreSeries(it)
            }
        val ytTalkPool = (genreEpInjection + if (formatFilter == "osho") recommendations.youtubeDiscourses else recommendations.trendingPodcasts)
            .distinctBy { it.slug }
            .filter { ep ->
                val role = YouTubeSpokenClient.channelRoleForHandle(ep.creatorHandle.ifBlank { ep.seriesSlug })
                val domainClean = if (formatFilter == "osho") {
                    SpokenContentPurityGate.isCleanDiscourseEpisode(ep, role)
                } else {
                    SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)
                }
                ep.slug !in usedEps &&
                    !dislikedKeys.contains(ep.slug) &&
                    matchesLangEpisode(ep) &&
                    matchesHomeGenreEpisode(ep) &&
                    domainClean
            }
        val rawBooks = (cleanAudiobookPool + genreSeriesInjection.filter { it.slug.startsWith("yts:") })
            .distinctBy { it.slug }
            .filter {
                it.slug !in used &&
                    !dislikedKeys.contains(it.slug) &&
                    matchesLangSeries(it) &&
                    matchesHomeGenreSeries(it) &&
                    SpokenContentPurityGate.isStrictAudiobookSeries(it, YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug))
            }
        val bookPool = rawBooks.filter { !it.imageUrl.isNullOrBlank() } + rawBooks.filter { it.imageUrl.isNullOrBlank() }
        val channelPool = (liveChannelPicks + genreSeriesInjection.filter { it.slug.startsWith("ytch:") })
            .distinctBy { it.slug }
            .filter {
                val role = YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug)
                it.slug !in used &&
                    !dislikedKeys.contains(it.slug) &&
                    matchesLangSeries(it) &&
                    matchesHomeGenreSeries(it) &&
                    SpokenContentPurityGate.isStrictPodcastChannel(it, role)
            }

        val targetGridMax = when {
            showAllCatalogRows -> gridColumns * 8
            formatFilter == "all" -> gridColumns * 5
            else -> gridColumns * 4
        }

        when (formatFilter) {
            "osho" -> {
                oshoPool.take(targetGridMax - 4.coerceAtMost(ytTalkPool.size)).forEach {
                    if (used.add(it.slug)) pool += HomeGridEntry.SeriesCard(it, if (it.episodeCount > 0) "${it.episodeCount}pt" else null)
                }
                ytTalkPool.forEach {
                    if (pool.size < targetGridMax && usedEps.add(it.slug)) {
                        pool += HomeGridEntry.EpisodeCard(it, it.durationText.takeIf { d -> d.isNotBlank() } ?: "Discourse")
                    }
                }
            }
            "channels" -> {
                val chCap = if (ytTalkPool.size < 2) targetGridMax else (targetGridMax / 2).coerceAtLeast(4)
                channelPool.take(chCap).forEach {
                    if (used.add(it.slug)) pool += HomeGridEntry.SeriesCard(it, "Podcast")
                }
                ytTalkPool.forEach {
                    if (pool.size < targetGridMax && usedEps.add(it.slug)) {
                        pool += HomeGridEntry.EpisodeCard(it, it.durationText.takeIf { d -> d.isNotBlank() } ?: "Episode")
                    }
                }
                channelPool.forEach {
                    if (pool.size < targetGridMax && used.add(it.slug)) {
                        pool += HomeGridEntry.SeriesCard(it, "Podcast")
                    }
                }
            }
            "books" -> bookPool.take(targetGridMax).forEach {
                if (used.add(it.slug)) pool += HomeGridEntry.SeriesCard(it, "Book")
            }
            else -> {
                // High-signal purity balance: Real Books + Deep Talks + Clean Thinker Channels + strictly capped Philosophy
                val maxOshoCards = if (hasOshoEngagement) 2 else 1
                var oshoAdded = 0
                val rounds = (targetGridMax / 2).coerceAtLeast(4)
                for (r in 0 until rounds) {
                    if (pool.size >= targetGridMax) break
                    bookPool.getOrNull(r)?.let {
                        if (pool.size < targetGridMax && used.add(it.slug)) {
                            pool += HomeGridEntry.SeriesCard(it, "Book")
                        }
                    }
                    ytTalkPool.getOrNull(r)?.let {
                        if (pool.size < targetGridMax && usedEps.add(it.slug)) {
                            pool += HomeGridEntry.EpisodeCard(it, it.durationText.takeIf { d -> d.isNotBlank() } ?: "Talk")
                        }
                    }
                    if (r % 2 == 0) {
                        channelPool.getOrNull(r / 2)?.let {
                            if (pool.size < targetGridMax && used.add(it.slug)) {
                                pool += HomeGridEntry.SeriesCard(it, "Channel")
                            }
                        }
                    } else if (oshoAdded < maxOshoCards) {
                        oshoPool.getOrNull(oshoAdded)?.let {
                            if (pool.size < targetGridMax && used.add(it.slug)) {
                                pool += HomeGridEntry.SeriesCard(it, if (it.episodeCount > 0) "${it.episodeCount}pt" else "Series")
                                oshoAdded++
                            }
                        }
                    }
                }
                if (pool.size < targetGridMax) {
                    recommendations.madeForYouMixes.drop(2).firstOrNull()?.let {
                        pool += HomeGridEntry.MixCard(it)
                    }
                }
                ytTalkPool.forEach {
                    if (pool.size < targetGridMax && usedEps.add(it.slug)) {
                        pool += HomeGridEntry.EpisodeCard(it, it.durationText.takeIf { d -> d.isNotBlank() } ?: "Talk")
                    }
                }
                bookPool.forEach {
                    if (pool.size < targetGridMax && used.add(it.slug)) {
                        pool += HomeGridEntry.SeriesCard(it, "Book")
                    }
                }
            }
        }
        pool.take(targetGridMax)
    }

    // ZONE 4: Combined Vertical List-B Feed (Fresh Channels + Quick Listens + Rest of Catalog)
    val gridUsedSeries = remember(spotlightUsedSlugs, mixedGridItems) {
        HashSet(spotlightUsedSlugs).apply {
            mixedGridItems.filterIsInstance<HomeGridEntry.SeriesCard>().forEach { add(it.series.slug) }
        }
    }
    val gridUsedEps = remember(dedupeEpisodeSlugs, mixedGridItems) {
        HashSet(dedupeEpisodeSlugs).apply {
            mixedGridItems.filterIsInstance<HomeGridEntry.EpisodeCard>().forEach { add(it.episode.slug) }
        }
    }

    val combinedFeedEntries = remember(
        recommendations, fullCatalogSource, liveChannelPicks, channelFeedItems, formatFilter, langFilter,
        selectedHomeGenre, genreExploreSeries, genreExploreEpisodes, feedSort,
        showAllCatalogRows, gridUsedSeries, gridUsedEps, progressByEpisode
    ) {
        val raw = mutableListOf<HomeFeedEntry>()
        val usedS = HashSet<String>(gridUsedSeries)
        val usedE = HashSet<String>(gridUsedEps)

        val feedFromDb = if (formatFilter == "channels" || formatFilter == "all") {
            channelFeedItems.map { it.toDiscourseEpisode() }
        } else emptyList()

        val genreEpInject = if (selectedHomeGenre != "all") genreExploreEpisodes else emptyList()
        val genreSeriesInject = if (selectedHomeGenre != "all") genreExploreSeries else emptyList()

        val eps = (genreEpInject + feedFromDb + recommendations.standoutOshoEpisodes + recommendations.channelEpisodes + recommendations.trendingPodcasts)
            .distinctBy { it.slug }
            .filter {
                it.slug !in usedE &&
                    matchesFormatSource(it.sourceType, it.seriesSlug) &&
                    matchesLangEpisode(it) &&
                    matchesHomeGenreEpisode(it) &&
                    SpokenContentPurityGate.evaluateEpisode(it, isAudiobookContext = formatFilter == "books").isClean
            }
        val seriesSourcePool = when (formatFilter) {
            "channels" -> liveChannelPicks + genreSeriesInject
            "books" -> (cleanAudiobookPool + recommendations.audiobookPlaylists + genreSeriesInject)
            "osho" -> (recommendations.quickListens + fullCatalogSource + genreSeriesInject)
            else -> (genreSeriesInject + cleanAudiobookPool + liveChannelPicks + recommendations.quickListens + fullCatalogSource)
        }
        val quickAndCatalog = seriesSourcePool
            .distinctBy { it.slug }
            .filter {
                val src = inferSourceTypeFromSlug(it.slug, it.sourceType)
                it.slug !in usedS &&
                    matchesFormatSource(src, it.slug) &&
                    matchesLangSeries(it) &&
                    matchesHomeGenreSeries(it) &&
                    SpokenContentPurityGate.evaluateSeries(it, isAudiobookContext = formatFilter == "books" || it.slug.startsWith("yts:")).isClean
            }
            .sortedByDescending { if (!it.imageUrl.isNullOrBlank()) 1 else 0 }

        // Interleave fresh channel episodes, standout middle Osho talks, and series endlessly
        val epSlice = eps
        val serLimit = if (showAllCatalogRows || formatFilter == "channels" || formatFilter == "books" || selectedHomeGenre != "all") quickAndCatalog.size else 14
        val serSlice = quickAndCatalog.take(serLimit)
        val maxLen = maxOf(epSlice.size, serSlice.size)
        for (i in 0 until maxLen) {
            epSlice.getOrNull(i)?.let { if (usedE.add(it.slug)) raw += HomeFeedEntry.EpisodeItem(it) }
            serSlice.getOrNull(i)?.let { if (usedS.add(it.slug)) raw += HomeFeedEntry.SeriesItem(it) }
        }

        when (feedSort) {
            "unplayed" -> raw.filter { item ->
                when (item) {
                    is HomeFeedEntry.EpisodeItem ->
                        com.oshostream.app.ui.util.SearchAndHomePolicies.isEpisodeUnplayed(progressByEpisode[item.episode.slug])
                    is HomeFeedEntry.SeriesItem ->
                        com.oshostream.app.ui.util.SearchAndHomePolicies.isSeriesUnplayed(item.series.slug, progressByEpisode)
                }
            }
            "short" -> raw.filter { item ->
                when (item) {
                    is HomeFeedEntry.EpisodeItem ->
                        com.oshostream.app.ui.util.SearchAndHomePolicies.isShortRuntime(item.episode.durationMs)
                    is HomeFeedEntry.SeriesItem -> false
                }
            }
            "deep" -> raw.filter { item ->
                when (item) {
                    is HomeFeedEntry.EpisodeItem ->
                        com.oshostream.app.ui.util.SearchAndHomePolicies.isDeepRuntime(item.episode.durationMs)
                    is HomeFeedEntry.SeriesItem -> false
                }
            }
            else -> raw
        }
    }

    fun isHeroEligibleEpisode(ep: DiscourseEpisode): Boolean {
        if (ep.sourceType == ContentSource.OSHO_WORLD || ep.slug.startsWith("rss:") || ep.seriesSlug.startsWith("rss:")) {
            return true
        }
        val chId = ep.seriesSlug.removePrefix("ytch:").ifBlank { ep.language }
        val isTier0 = followedChannelIds.contains(chId) || YouTubeSpokenClient.isCuratedHandle(chId)
        val ev = SpokenContentPurityGate.evaluateTrack(
            title = ep.title,
            uploader = ep.seriesTitle,
            description = ep.description,
            tags = ep.tags + ep.subGenres,
            youtubeCategory = ep.youtubeCategory,
            durationMs = ep.durationMs,
            isAudiobookContext = formatFilter == "books",
            isTrustedTier0 = isTier0
        )
        return ev.isClean && (isTier0 || (ev.isHeroEligible && (ep.durationMs == 0L || ep.durationMs >= 1_080_000L)))
    }

    val heroPick = remember(recommendations, formatFilter, langFilter, dislikedKeys, cleanAudiobookPool, selectedHomeGenre, dedupeEpisodeSlugs, dedupeSeriesSlugs, followedChannelIds) {
        val podcastEpPool = (recommendations.channelEpisodes + recommendations.trendingPodcasts)
            .filter { ep ->
                val role = YouTubeSpokenClient.channelRoleForHandle(ep.creatorHandle.ifBlank { ep.seriesSlug })
                !dislikedKeys.contains(ep.slug) &&
                    ep.slug !in dedupeEpisodeSlugs &&
                    ep.seriesSlug !in dedupeSeriesSlugs &&
                    matchesLangEpisode(ep) &&
                    matchesHomeGenreEpisode(ep) &&
                    SpokenContentPurityGate.isStrictPodcastEpisode(ep, role) &&
                    isHeroEligibleEpisode(ep)
            }
            .sortedByDescending { SpokenContentPurityGate.computeRecencyScore(it.publishedDate) }
        val ytDiscoursePool = recommendations.youtubeDiscourses
            .filter { ep ->
                !dislikedKeys.contains(ep.slug) &&
                    ep.slug !in dedupeEpisodeSlugs &&
                    matchesLangEpisode(ep) &&
                    matchesHomeGenreEpisode(ep) &&
                    SpokenContentPurityGate.isCleanDiscourseEpisode(
                        ep,
                        YouTubeSpokenClient.channelRoleForHandle(ep.creatorHandle.ifBlank { ep.seriesSlug })
                    )
            }
        when (formatFilter) {
            "books" -> cleanAudiobookPool.firstOrNull { !it.imageUrl.isNullOrBlank() && it.slug !in dedupeSeriesSlugs }?.let { SpotlightEntry.SeriesEntry(it) }
            "osho" -> recommendations.previewCards.firstOrNull {
                matchesLangEpisode(it.episode) && it.episode.slug !in dedupeEpisodeSlugs
            }?.let { SpotlightEntry.PreviewEntry(it) }
                ?: ytDiscoursePool.firstOrNull()?.let { ep ->
                    SpotlightEntry.PreviewEntry(
                        LecturePreviewCard(
                            episode = ep,
                            synopsis = ep.recommendationReason.ifBlank { ep.seriesTitle },
                            previewStartMs = 0L,
                            reasonTag = "Discourse pick"
                        )
                    )
                }
            "channels" -> podcastEpPool.firstOrNull()?.let { ep ->
                val freshness = SpokenContentPurityGate.formatRelativeFreshness(ep.publishedDate)
                SpotlightEntry.PreviewEntry(
                    LecturePreviewCard(
                        episode = ep,
                        synopsis = ep.recommendationReason.ifBlank { ep.seriesTitle },
                        previewStartMs = 0L,
                        reasonTag = freshness ?: "Recent episode"
                    )
                )
            }
            else -> podcastEpPool.firstOrNull()?.let { ep ->
                SpotlightEntry.PreviewEntry(
                    LecturePreviewCard(
                        episode = ep,
                        synopsis = ep.recommendationReason.ifBlank { ep.seriesTitle },
                        previewStartMs = 0L,
                        reasonTag = SpokenContentPurityGate.formatRelativeFreshness(ep.publishedDate) ?: "Recent episode"
                    )
                )
            } ?: recommendations.previewCards.firstOrNull { it.episode.slug !in dedupeEpisodeSlugs }?.let { SpotlightEntry.PreviewEntry(it) }
        }
    }

    val spotlightEpisodes = remember(recommendations, channelFeedItems, formatFilter, langFilter, selectedHomeGenre, genreExploreEpisodes, dislikedKeys, followedChannelIds, dedupeEpisodeSlugs, dedupeSeriesSlugs, dedupeTitleKeys) {
        val feedEps = if (formatFilter == "channels" || formatFilter == "all") {
            channelFeedItems.map { it.toDiscourseEpisode() }
        } else emptyList()
        val pool = (if (selectedHomeGenre != "all") genreExploreEpisodes else emptyList()) +
            recommendations.trendingPodcasts + feedEps + recommendations.standoutOshoEpisodes
        pool.distinctBy { it.slug }
            .filter {
                !dislikedKeys.contains(it.slug) &&
                    it.slug !in dedupeEpisodeSlugs &&
                    it.seriesSlug !in dedupeSeriesSlugs &&
                    com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(it.title) !in dedupeTitleKeys &&
                    !it.imageUrl.isNullOrBlank() &&
                    matchesFormatSource(resolveEpisodeFrameSource(it), it.seriesSlug) &&
                    matchesLangEpisode(it) &&
                    matchesHomeGenreEpisode(it) &&
                    isHeroEligibleEpisode(it)
            }
            .take(4)
    }

    val listState = rememberLazyListState()
    LaunchedEffect(recommendations, quickJumpItems, cleanAudiobookPool) {
        val urls280 = buildList {
            quickJumpItems.take(8).forEach { add(it.imageUrl) }
            mixedGridItems.take(12).forEach { add(it.imageUrl) }
            cleanAudiobookPool.take(10).forEach { add(it.imageUrl) }
            recommendations.trendingPodcasts.take(10).forEach { add(it.imageUrl) }
            recommendations.exploreAdjacentItems.take(8).forEach { add(it.imageUrl) }
        }
        ThumbnailPrefetcher.prefetch(context, urls280, targetSizePx = 280, maxCount = 24)
    }
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick > 0) runCatching { listState.animateScrollToItem(0) }
    }
    LaunchedEffect(listState.isScrollInProgress, combinedFeedEntries.size) {
        if (!listState.isScrollInProgress && combinedFeedEntries.isNotEmpty()) {
            val aheadUrls = combinedFeedEntries
                .drop((listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0).coerceAtLeast(0))
                .take(12)
                .map { it.imageUrl }
            ThumbnailPrefetcher.prefetch(context, aheadUrls, targetSizePx = 160, maxCount = 12)
            kotlinx.coroutines.delay(350L)
            val epByKey = combinedFeedEntries.filterIsInstance<HomeFeedEntry.EpisodeItem>().associateBy { it.key }
            val visibleEps = listState.layoutInfo.visibleItemsInfo
                .mapNotNull { info -> epByKey[info.key]?.episode }
                .take(3)
            if (visibleEps.isNotEmpty()) {
                onPrewarmEpisodes(visibleEps)
            }
        }
    }
    LaunchedEffect(listState, combinedFeedEntries.size, recommendations.hasMoreFeed, isLoadingMoreFeed) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to info.totalItemsCount
        }.collect { (lastVisible, totalCount) ->
            if (totalCount > 2 && lastVisible >= totalCount - 2 && recommendations.hasMoreFeed && !isLoadingMoreFeed && !isLoading) {
                onLoadMoreFeed()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OshoColors.CanvasObsidian)
            .statusBarsPadding()
    ) {
        if (offlineMode) {
            OshoOfflineBanner(
                subtitle = "Offline Mode ON • Showing cached & downloaded talks",
                onRetry = { onToggleOfflineMode(false) }
            )
        }

        // Compact journal header: identity and utilities stay fixed; content modes remain one row.
        val avatarLetter = when {
            authState.status == AuthStatus.SIGNED_IN && authState.displayName.isNotBlank() ->
                authState.displayName.trim().first().uppercase()
            authState.status == AuthStatus.SIGNED_IN && authState.email.isNotBlank() ->
                authState.email.trim().first().uppercase()
            else -> activeProfile.initials.take(1).uppercase().ifBlank { "P" }
        }
        val topicsLabel = when {
            selectedHomeGenre != "all" && langFilter != "all" ->
                "${OshoGenreTaxonomy.shortLabelForGenreId(selectedHomeGenre)} · ${langFilter.replaceFirstChar { it.uppercase() }}"
            selectedHomeGenre != "all" -> OshoGenreTaxonomy.shortLabelForGenreId(selectedHomeGenre)
            langFilter == "hindi" -> "Hindi"
            langFilter == "english" -> "English"
            else -> "Topics"
        }
        val topicsActive = selectedHomeGenre != "all" || langFilter != "all"

        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = screenMargin),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cadence",
                    style = OshoTypography.pageTitle,
                    color = CadenceTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                CadenceIconButton(
                    icon = Icons.Default.Tune,
                    contentDescription = "Customize Home sections",
                    onClick = { showCustomizeHomeSheet = true }
                )
                Box {
                    CadenceIconButton(
                        icon = Icons.Default.Notifications,
                        contentDescription = "What's New",
                        onClick = {
                            showWhatsNewSheet = true
                            onMarkWhatsNewSeen()
                        }
                    )
                    if (unseenFeedCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 10.dp, end = 10.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(CadenceTheme.colors.accent)
                        )
                    }
                }
                Box(modifier = Modifier.padding(start = 2.dp)) {
                    HeaderInitialsButton(
                        initials = avatarLetter,
                        isSignedIn = authState.status == AuthStatus.SIGNED_IN,
                        contentDescription = "Account, Sync & Profile",
                        onClick = {
                            onOpenProfileSheet()
                            showProfileSheet = true
                        }
                    )
                    if (authState.status == AuthStatus.SIGNED_IN) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(OshoColors.CanvasObsidian)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    when (authState.syncStatus) {
                                        SyncStatus.SYNCING -> CadenceTheme.colors.textPrimary
                                        SyncStatus.OFFLINE_QUEUED -> CadenceTheme.colors.warning
                                        SyncStatus.ERROR -> CadenceTheme.colors.error
                                        else -> CadenceTheme.colors.success
                                    }
                                )
                        )
                    }
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = screenMargin),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "hdr_for_you") {
                    CadenceFilterChip(
                        label = "For you",
                        selected = formatFilter == "all",
                        onClick = {
                            langFilter = "all"
                            formatFilter = "all"
                            onSelectHomeGenre("all")
                            onSelectLanguage("all")
                        }
                    )
                }
                items(
                    listOf(
                        "osho" to "Discourses",
                        "channels" to "Podcasts",
                        "books" to "Books"
                    ),
                    key = { "hdr_${it.first}" }
                ) { (key, label) ->
                    CadenceFilterChip(
                        label = label,
                        selected = formatFilter == key,
                        onClick = {
                            formatFilter = if (formatFilter == key) "all" else key
                            when (formatFilter) {
                                "books" -> onSelectLanguage("audiobooks")
                                "channels" -> onSelectLanguage(if (langFilter == "hindi" || langFilter == "english") langFilter else "channels")
                                "osho" -> onSelectLanguage(if (langFilter == "hindi" || langFilter == "english") langFilter else "osho")
                                else -> onSelectLanguage(langFilter)
                            }
                        }
                    )
                }
                item(key = "hdr_topics") {
                    CadenceFilterChip(
                        label = if (topicsActive) topicsLabel else "Topics",
                        selected = topicsActive,
                        onClick = { showTopicsSheet = true }
                    )
                }
            }
        }
        if (selectedHomeGenre != "all" && isLoadingGenreExplore) {
            Text(
                text = "Refreshing ${OshoGenreTaxonomy.titleForGenreId(selectedHomeGenre)} talks...",
                color = OshoColors.TextTertiary,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = screenMargin, vertical = 2.dp)
            )
        }

        val dockPad = LocalBottomDockInset.current + CadenceTheme.spacing.bottomBreathingRoom
        val useListeningJournalHome = remember(homePrefs) {
            homePrefs.getBoolean("home_listening_journal_enabled", true)
        }

        Box(modifier = Modifier.weight(1f)) {
            if (useListeningJournalHome) {
                val journalContinue = remember(continueListening, formatFilter, activeEpisodeSlug, activeSeriesSlug, isPlayerPlaying) {
                    continueListening
                        .filter { !it.isCompleted && (it.durationMs <= 0L || it.positionMs.toFloat() / it.durationMs < 0.96f) }
                        .filter {
                            val sourceSlug = it.seriesSlug.ifBlank { it.episodeSlug }
                            val sourceType = inferSourceTypeFromSlug(sourceSlug)
                            matchesFormatSource(sourceType, sourceSlug) || matchesFormatSource(sourceType, it.episodeSlug)
                        }
                        .sortedByDescending { it.lastPlayedAt }
                        .distinctBy { it.seriesSlug.ifBlank { it.episodeSlug } }
                        .take(2)
                }
                val continueSeriesSlugs = remember(journalContinue) {
                    journalContinue.map { it.seriesSlug }.filter { it.isNotBlank() }.toSet()
                }
                val journalHeroPick = remember(
                    heroPick,
                    journalContinue,
                    spotlightEpisodes,
                    recommendations.bestOshoCollections,
                    cleanAudiobookPool,
                    liveChannelPicks,
                    formatFilter
                ) {
                    fun SpotlightEntry.isAlreadyContinued(): Boolean = when (this) {
                        is SpotlightEntry.PreviewEntry -> journalContinue.any {
                            it.episodeSlug == card.episode.slug || it.seriesSlug == card.episode.seriesSlug
                        }
                        is SpotlightEntry.SeriesEntry -> journalContinue.any { it.seriesSlug == series.slug }
                        is SpotlightEntry.MixEntry -> true
                    }

                    heroPick?.takeUnless { it.isAlreadyContinued() }
                        ?: spotlightEpisodes.firstOrNull { episode ->
                            !episode.imageUrl.isNullOrBlank() && journalContinue.none {
                                it.episodeSlug == episode.slug || it.seriesSlug == episode.seriesSlug
                            }
                        }?.let { episode ->
                            SpotlightEntry.PreviewEntry(
                                LecturePreviewCard(
                                    episode = episode,
                                    synopsis = episode.recommendationReason.ifBlank { episode.seriesTitle },
                                    previewStartMs = 0L,
                                    reasonTag = "Featured today"
                                )
                            )
                        }
                        ?: when (formatFilter) {
                            "books" -> cleanAudiobookPool
                            "channels" -> liveChannelPicks
                            "osho" -> recommendations.bestOshoCollections
                            else -> recommendations.bestOshoCollections + cleanAudiobookPool + liveChannelPicks
                        }.firstOrNull { series ->
                            !series.imageUrl.isNullOrBlank() && journalContinue.none { it.seriesSlug == series.slug }
                        }?.let { SpotlightEntry.SeriesEntry(it) }
                }
                val journalHeroEpisode = (journalHeroPick as? SpotlightEntry.PreviewEntry)?.card?.episode
                val journalHeroSeries = (journalHeroPick as? SpotlightEntry.SeriesEntry)?.series
                val journalUpdates = remember(channelFeedItems, formatFilter, journalHeroEpisode?.slug) {
                    if (formatFilter != "all" && formatFilter != "channels") emptyList()
                    else channelFeedItems
                        .filter { item ->
                            val ep = item.toDiscourseEpisode()
                            val role = YouTubeSpokenClient.channelRoleForHandle(item.channelId)
                            SpokenContentPurityGate.isStrictPodcastEpisode(ep, role) &&
                                matchesLangEpisode(ep) &&
                                matchesHomeGenreEpisode(ep)
                        }
                        .sortedWith(
                            compareByDescending<com.oshostream.app.data.local.ChannelFeedItemEntity> {
                                SpokenContentPurityGate.computeRecencyScore(it.publishedLabel)
                            }
                                .thenByDescending { !(it.thumbnailUrl ?: it.channelAvatarUrl).isNullOrBlank() }
                                .thenByDescending { it.discoveredAt }
                        )
                        .filter { it.toDiscourseEpisode().slug != journalHeroEpisode?.slug }
                        .distinctBy { it.videoId }
                        .take(if (formatFilter == "channels") 6 else 4)
                }
                val journalUpdateSlugs = remember(journalUpdates) {
                    journalUpdates.map { it.toDiscourseEpisode().slug }.toSet()
                }
                val journalPodcastDrops = remember(
                    channelFeedItems,
                    recommendations.channelEpisodes,
                    recommendations.trendingPodcasts,
                    formatFilter,
                    langFilter,
                    selectedHomeGenre,
                    dislikedKeys,
                    continueListening
                ) {
                    if (formatFilter != "channels") emptyList()
                    else {
                        val continued = continueListening.map { it.episodeSlug }.toSet()
                        val rawDrops = (
                            channelFeedItems.map { it.toDiscourseEpisode() } +
                                recommendations.channelEpisodes +
                                recommendations.trendingPodcasts
                            )
                            .distinctBy { it.slug }
                            .filter { ep ->
                                val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                                val role = YouTubeSpokenClient.channelRoleForHandle(cid)
                                !dislikedKeys.contains(ep.slug) &&
                                    !dislikedKeys.contains(ep.seriesSlug) &&
                                    ep.slug !in continued &&
                                    SpokenContentPurityGate.isStrictPodcastEpisode(ep, role) &&
                                    matchesLangEpisode(ep) &&
                                    matchesHomeGenreEpisode(ep)
                            }
                        rawDrops
                            .sortedWith(
                                compareByDescending<DiscourseEpisode> {
                                    SpokenContentPurityGate.computeRecencyScore(it.publishedDate)
                                }.thenByDescending { !it.imageUrl.isNullOrBlank() }
                            )
                            .take(12)
                    }
                }
                val journalPodcastDropSlugs = remember(journalPodcastDrops) {
                    journalPodcastDrops.map { it.slug }.toSet()
                }
                val journalYouTubeDiscourses = remember(
                    recommendations.youtubeDiscourses,
                    recommendations.standoutOshoEpisodes,
                    formatFilter,
                    langFilter,
                    selectedHomeGenre,
                    dislikedKeys,
                    continueListening,
                    journalHeroEpisode?.slug
                ) {
                    if (formatFilter != "osho" && formatFilter != "all") emptyList()
                    else {
                        val continued = continueListening.map { it.episodeSlug }.toSet()
                        recommendations.youtubeDiscourses
                            .distinctBy { it.slug }
                            .filter { ep ->
                                val role = YouTubeSpokenClient.channelRoleForHandle(ep.creatorHandle.ifBlank { ep.seriesSlug })
                                !dislikedKeys.contains(ep.slug) &&
                                    ep.slug !in continued &&
                                    ep.slug != journalHeroEpisode?.slug &&
                                    SpokenContentPurityGate.isCleanDiscourseEpisode(ep, role) &&
                                    matchesLangEpisode(ep) &&
                                    matchesHomeGenreEpisode(ep)
                            }
                            .take(if (formatFilter == "osho") 12 else 6)
                    }
                }
                val journalSeries = remember(
                    recommendations.bestOshoCollections,
                    recommendations.deepDives,
                    recommendations.quickListens,
                    genreExploreSeries,
                    formatFilter,
                    langFilter,
                    selectedHomeGenre,
                    dislikedKeys,
                    continueSeriesSlugs,
                    journalHeroSeries?.slug,
                    journalHeroEpisode?.seriesSlug
                ) {
                    if (formatFilter != "osho" && formatFilter != "all") emptyList()
                    else (genreExploreSeries + recommendations.bestOshoCollections + recommendations.deepDives + recommendations.quickListens)
                        .distinctBy { it.slug }
                        .filter {
                            it.slug !in continueSeriesSlugs &&
                                it.slug != journalHeroSeries?.slug &&
                                it.slug != journalHeroEpisode?.seriesSlug &&
                                !dislikedKeys.contains(it.slug) &&
                                inferSourceTypeFromSlug(it.slug, it.sourceType) == ContentSource.OSHO_WORLD &&
                                matchesLangSeries(it) &&
                                matchesHomeGenreSeries(it)
                        }
                        .let { list -> list.filter { !it.imageUrl.isNullOrBlank() } + list.filter { it.imageUrl.isNullOrBlank() } }
                        .take(if (formatFilter == "osho") 14 else 8)
                }
                val journalBooks = remember(cleanAudiobookPool, continueSeriesSlugs, formatFilter, selectedHomeGenre) {
                    if (formatFilter != "all" && formatFilter != "books") emptyList()
                    else cleanAudiobookPool
                        .filter {
                            it.slug !in continueSeriesSlugs &&
                                matchesHomeGenreSeries(it)
                        }
                        .take(if (formatFilter == "books") 14 else 6)
                }
                val journalHindiBooks = remember(recommendations.hindiAudiobooks, cleanAudiobookPool, formatFilter, langFilter, selectedHomeGenre, dislikedKeys) {
                    if (formatFilter != "books" || langFilter == "english") emptyList()
                    else (recommendations.hindiAudiobooks + cleanAudiobookPool)
                        .distinctBy { it.slug }
                        .filter {
                            val isHindi = it.language.contains("hindi", true) ||
                                it.slug.startsWith("yts:hindi:") ||
                                it.title.any { c -> c in '\u0900'..'\u097F' }
                            isHindi &&
                                !dislikedKeys.contains(it.slug) &&
                                matchesHomeGenreSeries(it) &&
                                SpokenContentPurityGate.isStrictAudiobookSeries(
                                    it,
                                    YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug)
                                )
                        }
                        .take(10)
                }
                val journalEnglishBooks = remember(recommendations.englishAudiobooks, cleanAudiobookPool, formatFilter, langFilter, selectedHomeGenre, dislikedKeys) {
                    if (formatFilter != "books" || langFilter == "hindi") emptyList()
                    else (recommendations.englishAudiobooks + cleanAudiobookPool)
                        .distinctBy { it.slug }
                        .filter {
                            val isHindi = it.language.contains("hindi", true) ||
                                it.slug.startsWith("yts:hindi:") ||
                                it.title.any { c -> c in '\u0900'..'\u097F' }
                            !isHindi &&
                                !dislikedKeys.contains(it.slug) &&
                                matchesHomeGenreSeries(it) &&
                                SpokenContentPurityGate.isStrictAudiobookSeries(
                                    it,
                                    YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug)
                                )
                        }
                        .take(10)
                }
                val journalBookPlaylists = remember(recommendations.audiobookPlaylists, formatFilter, langFilter, selectedHomeGenre, dislikedKeys) {
                    if (formatFilter != "books") emptyList()
                    else recommendations.audiobookPlaylists
                        .distinctBy { it.slug }
                        .filter {
                            !dislikedKeys.contains(it.slug) &&
                                matchesLangSeries(it) &&
                                matchesHomeGenreSeries(it) &&
                                SpokenContentPurityGate.isStrictAudiobookSeries(
                                    it,
                                    YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug)
                                )
                        }
                        .take(10)
                }
                val journalPaths = remember(recommendations.madeForYouMixes, formatFilter) {
                    when (formatFilter) {
                        "books", "channels" -> emptyList()
                        "osho" -> recommendations.madeForYouMixes.filter { mix ->
                            mix.seriesList.any { inferSourceTypeFromSlug(it.slug, it.sourceType) == ContentSource.OSHO_WORLD }
                        }.take(6)
                        else -> recommendations.madeForYouMixes.take(6)
                    }
                }
                val journalBridge = remember(recommendations.crossSourceBridgePairs, formatFilter) {
                    if (formatFilter == "all") recommendations.crossSourceBridgePairs.firstOrNull() else null
                }
                val journalVideos = remember(
                    spotlightEpisodes,
                    recommendations.trendingPodcasts,
                    formatFilter,
                    langFilter,
                    selectedHomeGenre,
                    journalHeroEpisode?.slug,
                    journalUpdateSlugs
                ) {
                    if (formatFilter != "all") emptyList()
                    else (spotlightEpisodes + recommendations.trendingPodcasts)
                        .distinctBy { it.slug }
                        .filter { ep ->
                            val role = YouTubeSpokenClient.channelRoleForHandle(ep.creatorHandle.ifBlank { ep.seriesSlug })
                            isLandscapeVideoMedia(resolveEpisodeFrameSource(ep), ep.slug, ep.imageUrl) &&
                                ep.slug != journalHeroEpisode?.slug &&
                                ep.slug !in journalUpdateSlugs &&
                                SpokenContentPurityGate.isStrictPodcastEpisode(ep, role) &&
                                matchesLangEpisode(ep) &&
                                matchesHomeGenreEpisode(ep)
                        }.take(4)
                }
                val journalPaceEpisodes = remember(
                    combinedFeedEntries,
                    recommendations.trendingPodcasts,
                    recommendations.channelEpisodes,
                    recommendations.standoutOshoEpisodes,
                    spotlightEpisodes,
                    feedSort,
                    journalContinue,
                    journalHeroEpisode?.slug,
                    journalUpdateSlugs,
                    journalPodcastDropSlugs,
                    formatFilter,
                    langFilter,
                    selectedHomeGenre,
                    dislikedKeys
                ) {
                    if (formatFilter == "books") emptyList()
                    else {
                        val continuedEpisodes = journalContinue.map { it.episodeSlug }.toSet()
                        val candidateEps = when (formatFilter) {
                            "channels" -> (recommendations.channelEpisodes + recommendations.trendingPodcasts)
                            "osho" -> emptyList()
                            else -> (combinedFeedEntries.filterIsInstance<HomeFeedEntry.EpisodeItem>().map { it.episode } +
                                recommendations.trendingPodcasts + spotlightEpisodes)
                        }
                        val filtered = candidateEps
                            .distinctBy { it.slug }
                            .filter { ep ->
                                val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                                val role = YouTubeSpokenClient.channelRoleForHandle(cid)
                                val domainOk = when (formatFilter) {
                                    "channels" -> SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)
                                    else -> SpokenContentPurityGate.evaluateEpisode(ep, isAudiobookContext = false).isClean
                                }
                                ep.slug !in continuedEpisodes &&
                                    ep.slug != journalHeroEpisode?.slug &&
                                    ep.slug !in journalUpdateSlugs &&
                                    (formatFilter != "channels" || ep.slug !in journalPodcastDropSlugs || candidateEps.size > journalPodcastDropSlugs.size) &&
                                    !dislikedKeys.contains(ep.seriesSlug) &&
                                    !dislikedKeys.contains(ep.slug) &&
                                    domainOk &&
                                    matchesLangEpisode(ep) &&
                                    matchesHomeGenreEpisode(ep)
                            }
                        when (feedSort) {
                            "short" -> filtered.filter { com.oshostream.app.ui.util.SearchAndHomePolicies.isShortRuntime(it.durationMs) }
                            "deep" -> filtered.filter { com.oshostream.app.ui.util.SearchAndHomePolicies.isDeepRuntime(it.durationMs) }
                            else -> filtered
                        }
                            .sortedWith(
                                compareByDescending<DiscourseEpisode> {
                                    if (formatFilter == "channels") SpokenContentPurityGate.computeRecencyScore(it.publishedDate)
                                    else 0f
                                }.thenByDescending { !it.imageUrl.isNullOrBlank() }
                            )
                            .take(if (formatFilter == "channels") 8 else 5)
                    }
                }
                val journalChannels = remember(liveChannelPicks, formatFilter) {
                    if (formatFilter == "channels" || formatFilter == "all") {
                        val list = liveChannelPicks
                        (list.filter { !it.imageUrl.isNullOrBlank() } + list.filter { it.imageUrl.isNullOrBlank() })
                            .take(if (formatFilter == "channels") 14 else 8)
                    } else emptyList()
                }
                val journalHasContent = journalContinue.isNotEmpty() || journalHeroPick != null || journalUpdates.isNotEmpty() ||
                    journalPodcastDrops.isNotEmpty() || journalYouTubeDiscourses.isNotEmpty() ||
                    journalPaceEpisodes.isNotEmpty() || journalBooks.isNotEmpty() || journalHindiBooks.isNotEmpty() ||
                    journalEnglishBooks.isNotEmpty() || journalBookPlaylists.isNotEmpty() ||
                    journalSeries.isNotEmpty() || journalPaths.isNotEmpty() || journalVideos.isNotEmpty() ||
                    journalChannels.isNotEmpty() || journalBridge != null

                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefreshHome,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = dockPad)
                    ) {
                        if (selectedHomeGenre != "all" || langFilter != "all") {
                            val modeTitle = when (formatFilter) {
                                "osho" -> "Discourses"
                                "channels" -> "Podcasts"
                                "books" -> "Books"
                                else -> "For you"
                            }
                            val activeDetails = buildList {
                                if (selectedHomeGenre != "all") {
                                    add(OshoGenreTaxonomy.shortLabelForGenreId(selectedHomeGenre))
                                }
                                if (langFilter != "all") {
                                    add(langFilter.replaceFirstChar { it.uppercase() })
                                }
                            }.joinToString("  ·  ")
                            item(key = "journal_context_strip", contentType = "context_strip") {
                                HomeModeContextStrip(
                                    modeLabel = modeTitle,
                                    activeDetailLabel = activeDetails,
                                    onResetFilters = {
                                        langFilter = "all"
                                        onSelectHomeGenre("all")
                                        when (formatFilter) {
                                            "books" -> onSelectLanguage("audiobooks")
                                            "channels" -> onSelectLanguage("channels")
                                            "osho" -> onSelectLanguage("osho")
                                            else -> onSelectLanguage("all")
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = screenMargin)
                                )
                            }
                        }

                        if (journalContinue.isNotEmpty()) {
                            item(key = "journal_continue", contentType = "continue_listening") {
                                Column(
                                    modifier = Modifier.padding(horizontal = screenMargin),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HomeJournalSectionHeader(title = "Continue listening")
                                    journalContinue.forEach { progress ->
                                        val isCurrent = progress.episodeSlug == activeEpisodeSlug || progress.seriesSlug == activeSeriesSlug
                                        val isPlaying = isCurrent && isPlayerPlaying
                                        val progressFraction = if (progress.durationMs > 0L) {
                                            (progress.positionMs.toFloat() / progress.durationMs).coerceIn(0f, 1f)
                                        } else null
                                        val remaining = if (progress.durationMs > progress.positionMs) {
                                            formatCompactRemaining(progress.positionMs, progress.durationMs)
                                        } else progress.seriesTitle
                                        OshoUnifiedMediaRow(
                                            title = progress.episodeTitle.ifBlank { progress.seriesTitle },
                                            subtitle = listOf(progress.seriesTitle, remaining)
                                                .filter { it.isNotBlank() }
                                                .distinct()
                                                .joinToString("  ·  "),
                                            imageUrl = progress.imageUrl,
                                            sourceType = inferSourceTypeFromSlug(progress.seriesSlug, ContentSource.OSHO_WORLD),
                                            isCurrent = isCurrent,
                                            isPlaying = isPlaying,
                                            progressFraction = progressFraction,
                                            badgeLabel = if (isCurrent) "Current" else null,
                                            preserveArtworkAspect = true,
                                            uniformSurface = true,
                                            compactRow = true,
                                            titleMaxLines = 1,
                                            artworkSlug = progress.episodeSlug,
                                            onClick = { onResumeProgress(progress) },
                                            trailingContent = {
                                                CadenceIconButton(
                                                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = if (isPlaying) "Pause ${progress.episodeTitle}" else "Resume ${progress.episodeTitle}",
                                                    onClick = {
                                                        if (isCurrent) onTogglePlayPause() else onResumeProgress(progress)
                                                    }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (journalPodcastDrops.isNotEmpty() && formatFilter == "channels") {
                            item(key = "journal_podcast_drops", contentType = "podcast_drops") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "New drops & recent videos",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "Inbox",
                                        onActionClick = {
                                            showWhatsNewSheet = true
                                            onMarkWhatsNewSeen()
                                        }
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(journalPodcastDrops, key = { "journal_pod_drop_${it.slug}" }) { ep ->
                                            val isCurrent = ep.slug == activeEpisodeSlug
                                            HomePodcastDropCard(
                                                episode = ep,
                                                isCurrent = isCurrent,
                                                isPlaying = isCurrent && isPlayerPlaying,
                                                onPlay = {
                                                    if (isCurrent && isPlayerPlaying) onTogglePlayPause() else onPlayEpisodeDirect(ep)
                                                },
                                                onMoreClick = { quickActionEpisode = ep },
                                                isTrending = ep.viewCount >= 1_000L
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        journalHeroPick?.let { entry ->
                            item(key = "journal_editorial_${entry.key}", contentType = "editorial") {
                                val episode = (entry as? SpotlightEntry.PreviewEntry)?.card?.episode
                                val series = (entry as? SpotlightEntry.SeriesEntry)?.series
                                val heroIsPlaying = when {
                                    episode != null -> episode.slug == activeEpisodeSlug && isPlayerPlaying
                                    series != null -> isSeriesMatchActive(series, activeEpisodeSlug, activeSeriesSlug) && isPlayerPlaying
                                    else -> false
                                }
                                val heroIsSaved = episode?.seriesSlug?.let { savedSlugs.contains(it) }
                                    ?: series?.let { savedSlugs.contains(it.slug) }
                                    ?: false
                                val heroDate = episode?.publishedDate?.let(::formatSmartEpisodeDate).orEmpty()
                                val publisher = episode?.seriesTitle?.takeIf { it.isNotBlank() }
                                    ?: series?.channelName?.takeIf { it.isNotBlank() }
                                    ?: "Cadence editorial"
                                val dateIsAlreadyBadged = heroDate.isNotBlank() && entry.badge.contains(heroDate, ignoreCase = true)
                                val creator = listOf(heroDate.takeUnless { dateIsAlreadyBadged }.orEmpty(), cleanEditorialTitle(publisher))
                                    .filter { it.isNotBlank() }
                                    .joinToString("  ·  ")
                                val metadata = episode?.let {
                                    listOf(
                                        formatMediaDuration(it.durationText, it.durationMs)
                                            .ifBlank { "Duration unavailable" },
                                        "Audio"
                                    )
                                        .filter(String::isNotBlank)
                                        .joinToString("  ·  ")
                                } ?: series?.let { formatSeriesMeta(it) } ?: entry.subtitle
                                Column(modifier = Modifier.padding(horizontal = screenMargin)) {
                                    HomeJournalSectionHeader(
                                        title = when {
                                            formatFilter == "books" -> "Featured audiobook"
                                            formatFilter == "channels" -> "Featured conversation"
                                            entry.sourceType == ContentSource.OSHO_WORLD -> "Today's inquiry"
                                            else -> "Featured today"
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    HomeJournalEditorialFeature(
                                        badge = entry.badge,
                                        title = entry.title,
                                        creator = creator,
                                        metadata = metadata,
                                        imageUrl = entry.imageUrl,
                                        sourceType = entry.sourceType,
                                        slug = episode?.slug ?: series?.slug ?: entry.key,
                                        isPlaying = heroIsPlaying,
                                        isSaved = heroIsSaved,
                                        onOpen = {
                                            if (episode != null) onPlayEpisodeDirect(episode)
                                            else if (series != null) onOpenSeries(series)
                                        },
                                        onPlay = {
                                            when {
                                                heroIsPlaying -> onTogglePlayPause()
                                                episode != null -> onPlayEpisodeDirect(episode)
                                                series != null -> onPlaySeriesDirect(series)
                                            }
                                        },
                                        onSave = {
                                            when {
                                                series != null -> onToggleSaveSeries(series)
                                                episode != null && episode.seriesSlug.isNotBlank() -> onToggleSaveSeries(
                                                    DiscourseSeries(
                                                        slug = episode.seriesSlug,
                                                        title = episode.seriesTitle.ifBlank { episode.title },
                                                        language = episode.language,
                                                        episodeCount = 1,
                                                        imageUrl = episode.imageUrl ?: episode.channelAvatarUrl,
                                                        sourceType = episode.sourceType
                                                    )
                                                )
                                            }
                                        },
                                        onMore = {
                                            if (episode != null) quickActionEpisode = episode
                                            else if (series != null) quickActionSeries = series
                                        }
                                    )
                                }
                            }
                        }

                        if (journalUpdates.isNotEmpty() && formatFilter == "all") {
                            item(key = "journal_updates", contentType = "followed_updates") {
                                Column(
                                    modifier = Modifier.padding(horizontal = screenMargin),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HomeJournalSectionHeader(
                                        title = "New from voices you follow",
                                        actionLabel = "See all",
                                        onActionClick = {
                                            showWhatsNewSheet = true
                                            onMarkWhatsNewSeen()
                                        }
                                    )
                                    journalUpdates.forEach { item ->
                                        val episode = item.toDiscourseEpisode()
                                        val isCurrent = episode.slug == activeEpisodeSlug
                                        val isPlaying = isCurrent && isPlayerPlaying
                                        OshoUnifiedMediaRow(
                                            title = episode.title,
                                            subtitle = listOf(item.channelName, item.publishedLabel, item.durationText)
                                                .filter { it.isNotBlank() }
                                                .joinToString("  ·  "),
                                            imageUrl = item.thumbnailUrl ?: item.channelAvatarUrl,
                                            sourceType = episode.sourceType,
                                            isCurrent = isCurrent,
                                            isPlaying = isPlaying,
                                            badgeLabel = if (!item.isSeen) "New" else null,
                                            onClick = { onPlayEpisodeDirect(episode) },
                                            trailingContent = {
                                                CadenceIconButton(
                                                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = if (isPlaying) "Pause ${episode.title}" else "Play ${episode.title}",
                                                    onClick = {
                                                        if (isCurrent) onTogglePlayPause() else onPlayEpisodeDirect(episode)
                                                    }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (journalPaceEpisodes.isNotEmpty() && (formatFilter == "all" || formatFilter == "channels")) {
                            item(key = "journal_pace", contentType = "pace_list") {
                                Column(
                                    modifier = Modifier.padding(horizontal = screenMargin),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (formatFilter == "channels") "More podcast episodes" else "For your pace",
                                            style = OshoTypography.sectionHeader,
                                            color = CadenceTheme.colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        OshoSegmentedPillSwitch(
                                            items = listOf(
                                                "all" to "Any",
                                                "short" to "<25m",
                                                "deep" to "Deep"
                                            ),
                                            selectedKey = feedSort,
                                            onSelect = { feedSort = it }
                                        )
                                    }
                                    journalPaceEpisodes.forEach { episode ->
                                        val isCurrent = episode.slug == activeEpisodeSlug
                                        val isPlaying = isCurrent && isPlayerPlaying
                                        OshoUnifiedMediaRow(
                                            title = episode.title,
                                            subtitle = formatHomeEpisodeMetadata(episode),
                                            imageUrl = episode.imageUrl ?: episode.channelAvatarUrl,
                                            sourceType = resolveEpisodeFrameSource(episode),
                                            isCurrent = isCurrent,
                                            isPlaying = isPlaying,
                                            preserveArtworkAspect = true,
                                            compactRow = true,
                                            titleMaxLines = 1,
                                            artworkSlug = episode.slug,
                                            progressFraction = progressByEpisode[episode.slug]?.let { progress ->
                                                if (progress.durationMs > 0L) {
                                                    (progress.positionMs.toFloat() / progress.durationMs).coerceIn(0f, 1f)
                                                } else null
                                            },
                                            onClick = { onPlayEpisodeDirect(episode) },
                                            trailingContent = {
                                                CadenceIconButton(
                                                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = if (isPlaying) "Pause ${episode.title}" else "Play ${episode.title}",
                                                    onClick = {
                                                        if (isCurrent) onTogglePlayPause() else onPlayEpisodeDirect(episode)
                                                    }
                                                )
                                                CadenceOverflowButton(
                                                    itemTitle = episode.title,
                                                    onClick = { quickActionEpisode = episode }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if ((formatFilter == "all" || formatFilter == "osho") && journalSeries.isNotEmpty()) {
                            item(key = "journal_discourse_series", contentType = "discourse_series") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = if (formatFilter == "osho") "Osho discourse series" else "Discourse series",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "Explore",
                                        onActionClick = onBrowseAllClick
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(journalSeries, key = { "journal_series_${it.slug}" }) { series ->
                                            val isCurrent = isSeriesMatchActive(series, activeEpisodeSlug, activeSeriesSlug)
                                            CadenceShelfCard(
                                                title = series.title,
                                                metadata = formatSeriesMeta(series),
                                                imageUrl = series.imageUrl,
                                                sourceType = inferSourceTypeFromSlug(series.slug, series.sourceType),
                                                width = 184.dp,
                                                aspectRatio = 1f,
                                                isCurrent = isCurrent,
                                                isPlaying = isCurrent && isPlayerPlaying,
                                                preserveArtworkAspect = true,
                                                artworkSlug = series.slug,
                                                onClick = { onOpenSeries(series) },
                                                onMoreClick = { quickActionSeries = series }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalYouTubeDiscourses.isNotEmpty() && (formatFilter == "osho" || (formatFilter == "all" && hasOshoEngagement))) {
                            item(key = "journal_yt_discourses", contentType = "youtube_discourses") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "Osho & spiritual talks on YouTube",
                                        modifier = Modifier.padding(horizontal = screenMargin)
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(journalYouTubeDiscourses, key = { "journal_yt_disc_${it.slug}" }) { episode ->
                                            val isCurrent = episode.slug == activeEpisodeSlug
                                            HomeDiscourseTalkCard(
                                                episode = episode,
                                                isCurrent = isCurrent,
                                                isPlaying = isCurrent && isPlayerPlaying,
                                                onPlay = {
                                                    if (isCurrent && isPlayerPlaying) onTogglePlayPause() else onPlayEpisodeDirect(episode)
                                                },
                                                onMoreClick = { quickActionEpisode = episode }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalPaths.isNotEmpty() && formatFilter != "books") {
                            item(key = "journal_paths", contentType = "listening_paths") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "Listening paths",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = onBrowseAllClick
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(journalPaths, key = { "journal_path_${it.id}" }) { mix ->
                                            val lead = mix.seriesList.firstOrNull { !it.imageUrl.isNullOrBlank() } ?: mix.seriesList.firstOrNull()
                                            HomeJournalPathCard(
                                                title = mix.title,
                                                subtitle = mix.subtitle.ifBlank { "${mix.seriesList.size} curated listens" },
                                                badge = mix.badge.ifBlank { "Curated path" },
                                                imageUrl = mix.imageUrl ?: lead?.imageUrl,
                                                sourceType = lead?.let { inferSourceTypeFromSlug(it.slug, it.sourceType) } ?: ContentSource.OSHO_WORLD,
                                                onClick = { onOpenMixDetail(mix) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalBooks.isNotEmpty() && (formatFilter == "all" || formatFilter == "books")) {
                            item(key = "journal_books", contentType = "bookshelf") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = if (formatFilter == "books") "Picked for your taste" else "Bookshelf",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = if (formatFilter == "books") null else "See all",
                                        onActionClick = if (formatFilter == "books") null else {
                                            {
                                                formatFilter = "books"
                                                onSelectLanguage("audiobooks")
                                            }
                                        }
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(journalBooks, key = { "journal_book_${it.slug}" }) { book ->
                                            val isCurrent = isSeriesMatchActive(book, activeEpisodeSlug, activeSeriesSlug)
                                            HomeBookCoverCard(
                                                book = book,
                                                isCurrent = isCurrent,
                                                isPlaying = isCurrent && isPlayerPlaying,
                                                onOpen = { onOpenSeries(book) },
                                                onMoreClick = { quickActionSeries = book }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalHindiBooks.isNotEmpty() && formatFilter == "books") {
                            item(key = "journal_hindi_books", contentType = "hindi_bookshelf") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "Hindi audiobooks",
                                        modifier = Modifier.padding(horizontal = screenMargin)
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(journalHindiBooks, key = { "journal_hi_book_${it.slug}" }) { book ->
                                            val isCurrent = isSeriesMatchActive(book, activeEpisodeSlug, activeSeriesSlug)
                                            HomeBookCoverCard(
                                                book = book,
                                                isCurrent = isCurrent,
                                                isPlaying = isCurrent && isPlayerPlaying,
                                                onOpen = { onOpenSeries(book) },
                                                onMoreClick = { quickActionSeries = book }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalEnglishBooks.isNotEmpty() && formatFilter == "books") {
                            item(key = "journal_english_books", contentType = "english_bookshelf") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "English audiobooks",
                                        modifier = Modifier.padding(horizontal = screenMargin)
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(journalEnglishBooks, key = { "journal_en_book_${it.slug}" }) { book ->
                                            val isCurrent = isSeriesMatchActive(book, activeEpisodeSlug, activeSeriesSlug)
                                            HomeBookCoverCard(
                                                book = book,
                                                isCurrent = isCurrent,
                                                isPlaying = isCurrent && isPlayerPlaying,
                                                onOpen = { onOpenSeries(book) },
                                                onMoreClick = { quickActionSeries = book }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalBookPlaylists.isNotEmpty() && formatFilter == "books") {
                            item(key = "journal_book_playlists", contentType = "book_playlists") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "Complete book series",
                                        modifier = Modifier.padding(horizontal = screenMargin)
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(journalBookPlaylists, key = { "journal_pl_book_${it.slug}" }) { book ->
                                            val isCurrent = isSeriesMatchActive(book, activeEpisodeSlug, activeSeriesSlug)
                                            HomeBookCoverCard(
                                                book = book,
                                                isCurrent = isCurrent,
                                                isPlaying = isCurrent && isPlayerPlaying,
                                                onOpen = { onOpenSeries(book) },
                                                onMoreClick = { quickActionSeries = book }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalVideos.isNotEmpty()) {
                            item(key = "journal_watch_listen", contentType = "video_rail") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "Watch and listen",
                                        modifier = Modifier.padding(horizontal = screenMargin)
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(journalVideos, key = { "journal_video_${it.slug}" }) { episode ->
                                            val isCurrent = episode.slug == activeEpisodeSlug
                                            HomeJournalVideoCard(
                                                title = episode.title,
                                                subtitle = formatHomeEpisodeMetadata(episode),
                                                imageUrl = episode.imageUrl,
                                                sourceType = resolveEpisodeFrameSource(episode),
                                                isPlaying = isCurrent && isPlayerPlaying,
                                                onClick = {
                                                    if (isCurrent && isPlayerPlaying) onTogglePlayPause() else onPlayEpisodeDirect(episode)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalChannels.isNotEmpty() && (formatFilter == "channels" || formatFilter == "all")) {
                            item(key = "journal_channels", contentType = "channel_rail") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = if (formatFilter == "channels") "Podcasters for you" else "Thinkers and channels",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = if (formatFilter == "channels") null else "Discover",
                                        onActionClick = if (formatFilter == "channels") null else {
                                            {
                                                formatFilter = "channels"
                                                onSelectLanguage("channels")
                                            }
                                        }
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(journalChannels, key = { "journal_channel_${it.slug}" }) { channel ->
                                            val channelId = channel.channelId ?: channel.slug.removePrefix("ytch:")
                                            CadenceChannelCard(
                                                name = channel.title,
                                                metadata = formatChannelDisplayMetadata(channel),
                                                avatarUrl = channel.imageUrl,
                                                isFollowed = followedChannelIds.contains(channelId),
                                                onOpen = { onOpenSeries(channel) },
                                                onToggleFollow = { onToggleFollowChannel(channelId, channel.title, channel.imageUrl) },
                                                verticalLayout = true,
                                                modifier = Modifier.width(184.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        journalBridge?.let { bridge ->
                            item(key = "journal_bridge_${bridge.id}", contentType = "concept_bridge") {
                                Column(
                                    modifier = Modifier.padding(horizontal = screenMargin),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HomeJournalSectionHeader(title = "Two ways to see one question")
                                    Text(
                                        text = bridge.conceptLabel,
                                        style = CadenceTheme.typography.metadata,
                                        color = CadenceTheme.colors.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    HomeJournalConceptBridgeCard {
                                        val discourseEpisode = bridge.oshoEpisode
                                        val discourseTitle = discourseEpisode?.title ?: bridge.oshoSeries.title
                                        HomeJournalBridgeRow(
                                            title = discourseTitle,
                                            badge = "Discourse",
                                            metadata = discourseEpisode?.let(::formatHomeEpisodeMetadata)
                                                ?: formatSeriesMeta(bridge.oshoSeries),
                                            imageUrl = discourseEpisode?.imageUrl ?: bridge.oshoSeries.imageUrl,
                                            sourceType = ContentSource.OSHO_WORLD,
                                            slug = discourseEpisode?.slug ?: bridge.oshoSeries.slug,
                                            isCurrent = discourseEpisode?.slug == activeEpisodeSlug,
                                            isPlaying = discourseEpisode?.slug == activeEpisodeSlug && isPlayerPlaying,
                                            onClick = {
                                                if (discourseEpisode != null) onPlayEpisodeDirect(discourseEpisode)
                                                else onOpenSeries(bridge.oshoSeries)
                                            },
                                            onPlay = {
                                                if (discourseEpisode != null) onPlayEpisodeDirect(discourseEpisode)
                                                else onPlaySeriesDirect(bridge.oshoSeries)
                                            }
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            color = CadenceTheme.colors.divider
                                        )
                                        val youtubeEpisode = bridge.youtubeEpisode
                                        HomeJournalBridgeRow(
                                            title = youtubeEpisode.title,
                                            badge = "Podcast",
                                            metadata = formatHomeEpisodeMetadata(youtubeEpisode),
                                            imageUrl = youtubeEpisode.imageUrl ?: youtubeEpisode.channelAvatarUrl,
                                            sourceType = resolveEpisodeFrameSource(youtubeEpisode),
                                            slug = youtubeEpisode.slug,
                                            isCurrent = youtubeEpisode.slug == activeEpisodeSlug,
                                            isPlaying = youtubeEpisode.slug == activeEpisodeSlug && isPlayerPlaying,
                                            onClick = { onPlayEpisodeDirect(youtubeEpisode) },
                                            onPlay = { onPlayEpisodeDirect(youtubeEpisode) }
                                        )
                                    }
                                }
                            }
                        }

                        if (journalHasContent) {
                            item(key = "journal_browse_all", contentType = "browse_all") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = screenMargin, top = 12.dp, end = screenMargin, bottom = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    OshoActionPill(
                                        label = "Browse the full archive",
                                        icon = Icons.Default.Explore,
                                        filled = false,
                                        onClick = onBrowseAllClick
                                    )
                                }
                            }
                        }

                        if (isLoading && !journalHasContent) {
                            item(key = "journal_loading") {
                                if (rememberDelayedSkeletonVisible(pending = true)) {
                                    CadenceSkeletonListeningJournal()
                                }
                            }
                        } else if (error != null && !error.contains("cancel", ignoreCase = true) && !journalHasContent) {
                            item(key = "journal_error") {
                                OshoGroupedContainer(modifier = Modifier.padding(horizontal = screenMargin)) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Default.WifiOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                        Text(error, style = OshoTypography.body, color = OshoColors.TextSecondary, textAlign = TextAlign.Center)
                                        OshoActionPill(label = "Retry", icon = Icons.Default.Refresh, onClick = onRetry)
                                    }
                                }
                            }
                        } else if (!journalHasContent) {
                            item(key = "journal_empty") {
                                OshoGroupedContainer(modifier = Modifier.padding(horizontal = screenMargin)) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Nothing fits this view yet.",
                                            style = OshoTypography.body,
                                            color = OshoColors.TextSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                        OshoActionPill(
                                            label = "Browse the archive",
                                            icon = Icons.Default.Explore,
                                            onClick = onBrowseAllClick
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefreshHome,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Top,
                    contentPadding = PaddingValues(top = 6.dp, bottom = dockPad)
                ) {
                    // Collapsing Greeting + What's New Bell (Scrolls cleanly out of the way!)
                    item(key = "header_greeting", contentType = "greeting") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = screenMargin, end = screenMargin, top = 4.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = recommendations.timeGreeting.ifBlank { "Listen Now" },
                                style = OshoTypography.pageTitle,
                                fontSize = 21.sp,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CadenceIconButton(
                                    icon = Icons.Default.Tune,
                                    contentDescription = "Customize Home sections",
                                    onClick = { showCustomizeHomeSheet = true }
                                )
                                Box {
                                    CadenceIconButton(
                                        icon = Icons.Default.Notifications,
                                        contentDescription = "What's New",
                                        onClick = {
                                            showWhatsNewSheet = true
                                            onMarkWhatsNewSeen()
                                        }
                                    )
                                    if (unseenFeedCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 10.dp, end = 10.dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(CadenceTheme.colors.accent)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 1: Balanced 4 / 6 / 8 Quick-Jump Mixed Tiles
                    if (!hiddenHomeShelves.contains("quick_grid") && quickJumpItems.isNotEmpty()) {
                        item(key = "zone1_quick_jump", contentType = "quick_jump") {
                            Column(
                                modifier = Modifier.padding(start = screenMargin, end = screenMargin, bottom = 22.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                quickJumpItems.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { entry ->
                                            QuickJumpTile(
                                                entry = entry,
                                                onClick = {
                                                    when {
                                                        entry.mix != null -> onOpenMixDetail(entry.mix)
                                                        entry.progress != null && entry.progress.episodeSlug == activeEpisodeSlug -> onTogglePlayPause()
                                                        entry.progress != null -> onResumeProgress(entry.progress)
                                                        entry.episode != null -> onPlayEpisodeDirect(entry.episode)
                                                        entry.series != null -> onOpenSeries(entry.series)
                                                    }
                                                },
                                                onLongClick = { entry.series?.let { quickActionSeries = it } },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 2: Dynamic Artwork-Tinted Creator / Talk Spotlight Card ("Fresh pick from [Creator]")
                    if (!hiddenHomeShelves.contains("mixes") && heroPick != null) {
                        item(key = "zone2_fresh_pick", contentType = "fresh_pick") {
                            val epOrNull = (heroPick as? SpotlightEntry.PreviewEntry)?.card?.episode
                            val serOrNull = (heroPick as? SpotlightEntry.SeriesEntry)?.series
                            val isHeroPlaying = when {
                                epOrNull != null -> epOrNull.slug == activeEpisodeSlug && isPlayerPlaying
                                serOrNull != null -> isSeriesMatchActive(serOrNull, activeEpisodeSlug, activeSeriesSlug) && isPlayerPlaying
                                else -> false
                            }
                            val isHeroSaved = serOrNull?.let { savedSlugs.contains(it.slug) }
                                ?: epOrNull?.let { savedSlugs.contains(it.seriesSlug) }
                                ?: false
                            CadenceNewReleaseSpotlightCard(
                                overline = if (serOrNull != null) "Featured book" else "Fresh pick from",
                                creatorName = epOrNull?.seriesTitle?.ifBlank { "Cadence Curated" } ?: serOrNull?.channelName ?: "Classic Edition",
                                creatorAvatarUrl = epOrNull?.channelAvatarUrl,
                                artworkUrl = heroPick.imageUrl,
                                sourceType = heroPick.sourceType,
                                slug = epOrNull?.slug ?: serOrNull?.slug.orEmpty(),
                                metaLabel = epOrNull?.let { listOfNotNull(it.durationText.takeIf { d -> d.isNotBlank() }, it.publishedDate.takeIf { d -> d.isNotBlank() }).joinToString(" • ").ifBlank { "Spoken Talk" } }
                                    ?: formatSeriesMeta(serOrNull!!),
                                title = heroPick.title,
                                subtitle = epOrNull?.recommendationReason?.ifBlank { "" } ?: serOrNull?.language.orEmpty(),
                                isPlaying = isHeroPlaying,
                                isSaved = isHeroSaved,
                                onOpen = {
                                    if (epOrNull != null) onPlayEpisodeDirect(epOrNull)
                                    else if (serOrNull != null) onOpenSeries(serOrNull)
                                },
                                onPlayClick = {
                                    when {
                                        isHeroPlaying -> onTogglePlayPause()
                                        epOrNull != null -> onPlayEpisodeDirect(epOrNull)
                                        serOrNull != null -> onPlaySeriesDirect(serOrNull)
                                    }
                                },
                                onSaveClick = {
                                    if (serOrNull != null) onToggleSaveSeries(serOrNull)
                                    else if (epOrNull != null && epOrNull.seriesSlug.isNotBlank()) {
                                        onToggleSaveSeries(
                                            DiscourseSeries(
                                                slug = epOrNull.seriesSlug,
                                                title = epOrNull.seriesTitle.ifBlank { epOrNull.title },
                                                language = epOrNull.language,
                                                episodeCount = 1,
                                                imageUrl = epOrNull.imageUrl,
                                                sourceType = epOrNull.sourceType
                                            )
                                        )
                                    }
                                },
                                onMoreClick = {
                                    if (epOrNull != null) quickActionEpisode = epOrNull
                                    else if (serOrNull != null) quickActionSeries = serOrNull
                                },
                                modifier = Modifier.padding(start = screenMargin, end = screenMargin, bottom = 24.dp)
                            )
                        }
                    }

                    // ZONE 3: Your Top Mixes (Architectural 1:1 ObsidianMixCoverTiles)
                    val visibleTopMixes = recommendations.madeForYouMixes.take(4)
                    if (!hiddenHomeShelves.contains("mixes") && formatFilter != "books" && formatFilter != "channels" && visibleTopMixes.isNotEmpty()) {
                        item(key = "zone3_top_mixes", contentType = "top_mixes") {
                            Column(
                                modifier = Modifier.padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Your top mixes",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = screenMargin)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(visibleTopMixes, key = { "tmix_${it.id}" }) { mix ->
                                        ObsidianMixCoverTile(
                                            mix = mix,
                                            isCurrent = mix.seriesList.any { it.slug == activeSeriesSlug },
                                            onClick = { onOpenMixDetail(mix) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 4: Tinted Featured Highlight ("More like [Seed]" — never repeats Mix #1 or visible mixes!)
                    val visibleTopMixIds = visibleTopMixes.map { it.id }.toSet()
                    val likeMix = recommendations.featuredLikeMix?.takeIf { it.id !in visibleTopMixIds }
                        ?: recommendations.madeForYouMixes.firstOrNull { it.id !in visibleTopMixIds }
                    if (!hiddenHomeShelves.contains("mixes") && likeMix != null && formatFilter != "books") {
                        item(key = "zone4_more_like_highlight", contentType = "more_like_highlight") {
                            val likeSeed = recommendations.featuredLikeSeedTitle.ifBlank { likeMix.title }
                            val likeLeadEp = recommendations.standoutOshoEpisodes.firstOrNull {
                                it.seriesSlug == likeMix.seriesList.firstOrNull()?.slug
                            } ?: recommendations.previewCards.firstOrNull()?.episode
                            val isPreviewOn = likeLeadEp != null && previewEpisodeSlug == likeLeadEp.slug && isPreviewPlaying
                            val isMixPlaying = isPlayerPlaying && likeMix.seriesList.any { it.slug == activeSeriesSlug }
                            val isMixSaved = likeMix.seriesList.firstOrNull()?.let { savedSlugs.contains(it.slug) } == true
                            CadenceTintedHighlightCard(
                                seedTitle = likeSeed,
                                mix = likeMix,
                                isPlaying = isMixPlaying,
                                isPreviewActive = isPreviewOn,
                                isSaved = isMixSaved,
                                onOpen = { onOpenMixDetail(likeMix) },
                                onPreviewClick = {
                                    val previewEp = likeLeadEp ?: recommendations.previewCards.firstOrNull()?.episode
                                    if (previewEp != null) {
                                        onTogglePreview(
                                            LecturePreviewCard(
                                                episode = previewEp,
                                                synopsis = likeMix.subtitle,
                                                previewStartMs = 0L,
                                                reasonTag = "Mix Preview"
                                            )
                                        )
                                    } else onPlayMix(likeMix)
                                },
                                onSaveClick = { likeMix.seriesList.firstOrNull()?.let { onToggleSaveSeries(it) } },
                                onPlayClick = { onPlayMix(likeMix) },
                                onMoreClick = { likeMix.seriesList.firstOrNull()?.let { quickActionSeries = it } },
                                modifier = Modifier.padding(start = screenMargin, end = screenMargin, bottom = 24.dp)
                            )
                        }
                    }

                    // ZONE 1B: Your Routines & Where You Left Off (avoid duplicating Slot 1 / currently playing track)
                    val visibleRoutines = recommendations.routinePlaylists.filter { r ->
                        r.resumeEpisode.slug != activeEpisodeSlug &&
                            r.resumeEpisode.slug !in dedupeEpisodeSlugs
                    }
                    if (!hiddenHomeShelves.contains("routine") && visibleRoutines.isNotEmpty()) {
                        item(key = "zone1b_routine_resume", contentType = "routine_resume") {
                            Column(
                                modifier = Modifier.padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Your routines & where you left off",
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = OshoColors.TextTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(visibleRoutines, key = { it.id }) { routine ->
                                        val isCurRoutine = activeEpisodeSlug == routine.resumeEpisode.slug
                                        val isRoutinePlaying = isCurRoutine && isPlayerPlaying
                                        val progFrac = if (routine.resumeEpisode.durationMs > 0L) {
                                            (routine.resumePositionMs.toFloat() / routine.resumeEpisode.durationMs).coerceIn(0f, 1f)
                                        } else 0.08f
                                        val cardShape = RoundedCornerShape(14.dp)
                                        Surface(
                                            color = if (isCurRoutine) CadenceTheme.colors.surface2 else CadenceTheme.colors.surface1,
                                            shape = cardShape,
                                            border = androidx.compose.foundation.BorderStroke(
                                                0.75.dp,
                                                if (isCurRoutine) CadenceTheme.colors.accent else CadenceTheme.colors.divider
                                            ),
                                            modifier = Modifier
                                                .width(272.dp)
                                                .clip(cardShape)
                                                .clickable {
                                                    if (isCurRoutine) onTogglePlayPause() else onResumeRoutinePlaylist(routine)
                                                }
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    BlurredAuraMatteFrame(
                                                        imageUrl = routine.imageUrl ?: routine.resumeEpisode.imageUrl,
                                                        sourceType = routine.resumeEpisode.sourceType,
                                                        fallbackTitle = routine.title,
                                                        slug = routine.resumeEpisode.slug,
                                                        isContainerLandscape = false,
                                                        cornerRadius = 8.dp,
                                                        isCurrent = isCurRoutine,
                                                        isPlaying = isRoutinePlaying,
                                                        modifier = Modifier.size(54.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = routine.badge.lowercase().replaceFirstChar { it.uppercase() },
                                                            color = CadenceTheme.colors.accent,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1
                                                        )
                                                        Text(
                                                            text = cleanEditorialTitle(routine.title),
                                                            color = Color.White,
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = routine.leftOffLabel.ifBlank { routine.subtitle },
                                                            color = OshoColors.TextSecondary,
                                                            fontSize = 11.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            style = OshoTypography.tabular
                                                        )
                                                    }
                                                    Surface(
                                                        color = Color.White,
                                                        shape = CircleShape,
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = if (isRoutinePlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                                contentDescription = "Resume routine",
                                                                tint = OshoColors.CanvasObsidian,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                OshoCapsuleProgress(
                                                    progress = progFrac,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(2.5.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 5A: Full-Width 16:9 Editorial Video/Talk Spotlight #1
                    val firstSpotlightEp = spotlightEpisodes.firstOrNull()
                    if (firstSpotlightEp != null) {
                        item(key = "zone5_spotlight_1_${firstSpotlightEp.slug}", contentType = "video_spotlight") {
                            val epSaved = savedSlugs.contains(firstSpotlightEp.seriesSlug)
                            val epCur = firstSpotlightEp.slug == activeEpisodeSlug && isPlayerPlaying
                            val epPrev = previewEpisodeSlug == firstSpotlightEp.slug && isPreviewPlaying
                            CadenceEpisodeSpotlightCard(
                                episode = firstSpotlightEp,
                                isPlaying = epCur,
                                isPreviewActive = epPrev,
                                isSaved = epSaved,
                                onPlayClick = { if (epCur) onTogglePlayPause() else onPlayEpisodeDirect(firstSpotlightEp) },
                                onPreviewToggle = {
                                    onTogglePreview(
                                        LecturePreviewCard(
                                            episode = firstSpotlightEp,
                                            synopsis = firstSpotlightEp.seriesTitle,
                                            previewStartMs = 0L,
                                            reasonTag = "Sample"
                                        )
                                    )
                                },
                                onSaveClick = {
                                    if (firstSpotlightEp.seriesSlug.isNotBlank()) {
                                        onToggleSaveSeries(
                                            DiscourseSeries(
                                                slug = firstSpotlightEp.seriesSlug,
                                                title = firstSpotlightEp.seriesTitle.ifBlank { firstSpotlightEp.title },
                                                language = firstSpotlightEp.language,
                                                episodeCount = 1,
                                                imageUrl = firstSpotlightEp.imageUrl,
                                                sourceType = firstSpotlightEp.sourceType
                                            )
                                        )
                                    }
                                },
                                onMoreClick = { quickActionEpisode = firstSpotlightEp },
                                modifier = Modifier.padding(start = screenMargin, end = screenMargin, bottom = 24.dp)
                            )
                        }
                    }

                    // ZONE 6: "On [Thinker / Text]" Uniform Geometry Shelf
                    val entityEpsClean = recommendations.featuredEntityEpisodes.filter {
                        !dislikedKeys.contains(it.slug) &&
                            it.slug !in dedupeEpisodeSlugs &&
                            com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(it.title) !in dedupeTitleKeys &&
                            matchesLangEpisode(it) &&
                            matchesHomeGenreEpisode(it)
                    }
                    if (!hiddenHomeShelves.contains("trending") &&
                        recommendations.featuredEntityName.isNotBlank() &&
                        !com.oshostream.app.ui.util.SearchAndHomePolicies.isGenericFormatEntity(recommendations.featuredEntityName) &&
                        entityEpsClean.isNotEmpty()
                    ) {
                        item(key = "zone6_entity_carousel", contentType = "entity_carousel") {
                            val isEntityShelfLandscape = remember(entityEpsClean) {
                                entityEpsClean.count {
                                    isLandscapeVideoMedia(resolveEpisodeFrameSource(it), it.slug, it.imageUrl)
                                } > entityEpsClean.size / 2
                            }
                            Column(
                                modifier = Modifier.padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = screenMargin)) {
                                    Text(
                                        text = "Explore on Cadence",
                                        color = OshoColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = recommendations.featuredEntityName,
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(entityEpsClean, key = { "ent_${it.slug}" }) { ep ->
                                        val isCur = ep.slug == activeEpisodeSlug
                                        CadenceUniformMediaCard(
                                            title = ep.title,
                                            subtitle = ep.seriesTitle.ifBlank { ep.durationText },
                                            imageUrl = ep.imageUrl ?: ep.channelAvatarUrl,
                                            sourceType = resolveEpisodeFrameSource(ep),
                                            slug = ep.slug,
                                            isShelfLandscape = isEntityShelfLandscape,
                                            isCurrent = isCur,
                                            isPlaying = isCur && isPlayerPlaying,
                                            onClick = { onPlayEpisodeDirect(ep) },
                                            onLongClick = { quickActionEpisode = ep }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 7: Because You Listened To [X] (Uniform-Height BlurredAuraMatteFrame)
                    val becauseFiltered = recommendations.becauseSeries.filter {
                        !dislikedKeys.contains(it.slug) && matchesHomeGenreSeries(it)
                    }
                    if (!hiddenHomeShelves.contains("because") &&
                        recommendations.becauseSeriesTitle?.isNotBlank() == true &&
                        becauseFiltered.isNotEmpty()
                    ) {
                        item(key = "zone3c_because_listening", contentType = "because_row") {
                            val isBecauseLandscape = remember(becauseFiltered) {
                                becauseFiltered.count {
                                    isLandscapeVideoMedia(inferSourceTypeFromSlug(it.slug, it.sourceType), it.slug, it.imageUrl)
                                } > becauseFiltered.size / 2
                            }
                            Column(
                                modifier = Modifier.padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = screenMargin)) {
                                    Text(
                                        text = "Because you listened to ${cleanEditorialTitle(recommendations.becauseSeriesTitle)}",
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (recommendations.becauseReasonLabel.isNotBlank()) {
                                        Text(
                                            text = recommendations.becauseReasonLabel,
                                            color = OshoColors.TextSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(becauseFiltered, key = { "bec_${it.slug}" }) { ser ->
                                        val isCur = isSeriesMatchActive(ser, activeEpisodeSlug, activeSeriesSlug)
                                        CadenceUniformMediaCard(
                                            title = ser.title,
                                            subtitle = ser.recommendationReason.ifBlank {
                                                OshoGenreTaxonomy.shortLabelForGenreId(ser.primaryGenreId).ifBlank { ser.language }
                                            },
                                            imageUrl = ser.imageUrl,
                                            sourceType = inferSourceTypeFromSlug(ser.slug, ser.sourceType),
                                            slug = ser.slug,
                                            isShelfLandscape = isBecauseLandscape,
                                            isCurrent = isCur,
                                            isPlaying = isCur && isPlayerPlaying,
                                            onClick = { onOpenSeries(ser) },
                                            onLongClick = { quickActionSeries = ser }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 8: Real Books & Unabridged Classics (Deduplicated by edition + matching cover aspect ratio)
                    val matchingBooks = cleanAudiobookPool
                        .filter {
                            it.slug !in dedupeSeriesSlugs &&
                                matchesHomeGenreSeries(it) &&
                                com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(it.title) !in dedupeTitleKeys
                        }
                        .distinctBy {
                            com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(it.title)
                                .ifBlank { it.slug }
                        }
                    val shelfBooks = matchingBooks.take(10)
                    if (!hiddenHomeShelves.contains("real_books") && formatFilter != "osho" && formatFilter != "channels" && (shelfBooks.isNotEmpty() || selectedHomeGenre != "all")) {
                        item(key = "zone3_real_books_showcase", contentType = "real_books_row") {
                            val areBooksLandscape = remember(shelfBooks) {
                                shelfBooks.count {
                                    isLandscapeVideoMedia(inferSourceTypeFromSlug(it.slug, it.sourceType), it.slug, it.imageUrl)
                                } > shelfBooks.size / 2
                            }
                            Column(
                                modifier = Modifier.padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Real books & classics",
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (selectedHomeGenre != "all" && shelfBooks.isEmpty()) "Browse all books" else "See all",
                                        color = OshoColors.TextSecondary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (selectedHomeGenre != "all" && shelfBooks.isEmpty()) {
                                                    onSelectHomeGenre("all")
                                                } else {
                                                    formatFilter = "books"
                                                    onSelectLanguage("audiobooks")
                                                }
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (shelfBooks.isEmpty()) {
                                    Text(
                                        text = "No ${OshoGenreTaxonomy.shortLabelForGenreId(selectedHomeGenre)} audiobooks matched yet.",
                                        color = OshoColors.TextSecondary,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(horizontal = screenMargin)
                                    )
                                } else LazyRow(
                                    contentPadding = PaddingValues(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(shelfBooks, key = { "rb_${it.slug}" }) { book ->
                                        val isCur = isSeriesMatchActive(book, activeEpisodeSlug, activeSeriesSlug)
                                        CadenceUniformMediaCard(
                                            title = book.title,
                                            subtitle = book.channelName?.takeIf { it.isNotBlank() } ?: "Unabridged Book",
                                            imageUrl = book.imageUrl,
                                            sourceType = inferSourceTypeFromSlug(book.slug, book.sourceType),
                                            slug = book.slug,
                                            isShelfLandscape = areBooksLandscape,
                                            isCurrent = isCur,
                                            isPlaying = isCur && isPlayerPlaying,
                                            onClick = { onOpenSeries(book) },
                                            onLongClick = { quickActionSeries = book }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 3A: Creators You Follow (Strictly Circular Avatars — deduplicated by normalized speaker name)
                    val channelStrip = (liveChannelPicks + followedChannels.map { fc ->
                        DiscourseSeries(
                            slug = "ytch:${fc.channelId}",
                            title = fc.channelName,
                            language = "channel",
                            episodeCount = 0,
                            imageUrl = fc.avatarUrl,
                            sourceType = ContentSource.YOUTUBE_CHANNEL,
                            channelId = fc.channelId,
                            channelName = fc.channelName
                        )
                    }).distinctBy { it.channelId ?: it.slug }
                        .distinctBy {
                            com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(it.title)
                                .ifBlank { it.slug }
                        }
                        .take(12)
                    if (!hiddenHomeShelves.contains("channels") && channelStrip.isNotEmpty() && formatFilter != "books" && formatFilter != "osho") {
                        item(key = "zone3a_followed_channels", contentType = "followed_channels") {
                            Column(
                                modifier = Modifier.padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Thinkers & channels",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = screenMargin)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(channelStrip, key = { "fc_${it.slug}" }) { chSeries ->
                                        val chId = chSeries.channelId ?: chSeries.slug.removePrefix("ytch:")
                                        val chActive = activeSeriesSlug == chSeries.slug || activeSeriesSlug == chId
                                        val unseen = unseenCountByChannel[chId] ?: 0
                                        Column(
                                            modifier = Modifier
                                                .width(82.dp)
                                                .clickable { onOpenSeries(chSeries) },
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(60.dp)
                                                        .clip(CircleShape)
                                                        .border(
                                                            width = if (chActive) 1.5.dp else 0.75.dp,
                                                            color = if (chActive) CadenceTheme.colors.accent else CadenceTheme.colors.divider,
                                                            shape = CircleShape
                                                        )
                                                ) {
                                                    DiscourseArtwork(
                                                        imageUrl = chSeries.imageUrl,
                                                        sourceType = ContentSource.YOUTUBE_CHANNEL,
                                                        fallbackTitle = chSeries.title,
                                                        cornerRadius = 999,
                                                        targetSizePx = 180,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                if (unseen > 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .size(11.dp)
                                                            .clip(CircleShape)
                                                            .background(CadenceTheme.colors.accent)
                                                            .border(1.5.dp, CadenceTheme.colors.canvas, CircleShape)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = chSeries.title,
                                                color = if (chActive) CadenceTheme.colors.accent else CadenceTheme.colors.textPrimary,
                                                fontSize = 11.5.sp,
                                                lineHeight = 14.5.sp,
                                                fontWeight = if (chActive) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 10A: Signature Cadence Concept Bridge (Osho <-> Modern Thought)
                    if (!hiddenHomeShelves.contains("bridges") && formatFilter == "all" && recommendations.crossSourceBridgePairs.isNotEmpty()) {
                        item(key = "zone6_cross_source_bridge", contentType = "concept_bridge") {
                            Column(
                                modifier = Modifier.padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Concept bridge • Classics & modern thought",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                                        contentDescription = null,
                                        tint = CadenceTheme.colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(recommendations.crossSourceBridgePairs, key = { it.id }) { bridge ->
                                        val bridgeShape = CadenceTheme.shapes.card
                                        Surface(
                                            color = CadenceTheme.colors.surface1,
                                            shape = bridgeShape,
                                            border = androidx.compose.foundation.BorderStroke(0.75.dp, CadenceTheme.colors.divider),
                                            modifier = Modifier.width(304.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = bridge.conceptLabel,
                                                        color = CadenceTheme.colors.accent,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        color = OshoColors.SurfaceElevatedL2,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clickable {
                                                                val ep = bridge.oshoEpisode
                                                                if (ep != null) onPlayEpisodeDirect(ep) else onOpenSeries(bridge.oshoSeries)
                                                            }
                                                    ) {
                                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                                    OshoSmartFrame(
                                                                        imageUrl = bridge.oshoEpisode?.imageUrl ?: bridge.oshoSeries.imageUrl,
                                                                        sourceType = ContentSource.OSHO_WORLD,
                                                                        fallbackTitle = bridge.oshoSeries.title,
                                                                        cornerRadius = 6.dp,
                                                                        modifier = Modifier.size(34.dp)
                                                                    )
                                                                    Text("Discourse", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                                                }
                                                                Icon(
                                                                    imageVector = Icons.Default.PlayArrow,
                                                                    contentDescription = null,
                                                                    tint = OshoColors.TextSecondary,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                            }
                                                            Text(
                                                                text = cleanEditorialTitle(bridge.oshoSeries.title),
                                                                color = Color.White,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    Surface(
                                                        color = OshoColors.SurfaceElevatedL2,
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .clickable { onPlayEpisodeDirect(bridge.youtubeEpisode) }
                                                    ) {
                                                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                                    OshoSmartFrame(
                                                                        imageUrl = bridge.youtubeEpisode.channelAvatarUrl ?: bridge.youtubeEpisode.imageUrl,
                                                                        sourceType = ContentSource.YOUTUBE_CHANNEL,
                                                                        fallbackTitle = bridge.youtubeEpisode.seriesTitle,
                                                                        cornerRadius = 6.dp,
                                                                        modifier = Modifier.size(34.dp)
                                                                    )
                                                                    Text("Podcast", color = OshoColors.TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                                                }
                                                                Icon(
                                                                    imageVector = Icons.Default.PlayArrow,
                                                                    contentDescription = null,
                                                                    tint = OshoColors.TextSecondary,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                            }
                                                            Text(
                                                                text = cleanEditorialTitle(bridge.youtubeEpisode.title),
                                                                color = Color.White,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 9: Expand Your Listening (Split-Backdrop Uncropped Discovery Cards, deduplicated vs QuickJump & Spotlight)
                    val cleanExploreAdjacent = recommendations.exploreAdjacentItems.filter { ep ->
                        !dislikedKeys.contains(ep.slug) &&
                            ep.slug !in dedupeEpisodeSlugs &&
                            ep.seriesSlug !in dedupeSeriesSlugs &&
                            com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(ep.title) !in dedupeTitleKeys &&
                            SpokenContentPurityGate.evaluateEpisode(ep).isClean &&
                            ep.primaryGenreId != "unclassified_low_confidence"
                    }
                    if (!hiddenHomeShelves.contains("explore") && cleanExploreAdjacent.size >= 2) {
                        item(key = "zone7_explore_adjacent", contentType = "explore_adjacent") {
                            val adjacentGenreLabel = recommendations.exploreAdjacentGenreTitle.ifBlank { "Adjacent Themes" }
                            Column(
                                modifier = Modifier.padding(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Expand your listening",
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = adjacentGenreLabel,
                                        color = CadenceTheme.colors.accent,
                                        style = CadenceTheme.typography.chipLabel,
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(CadenceTheme.shapes.control)
                                            .clickable { showTopicsSheet = true }
                                            .padding(horizontal = 8.dp, vertical = 14.dp)
                                    )
                                }
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = screenMargin),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(cleanExploreAdjacent, key = { "exp_${it.slug}" }) { ep ->
                                        CadenceExpandDiscoveryCard(
                                            label = cleanEditorialTitle(ep.title),
                                            subtitle = ep.seriesTitle.ifBlank { ep.durationText },
                                            imageUrl = ep.imageUrl,
                                            sourceType = resolveEpisodeFrameSource(ep),
                                            slug = ep.slug,
                                            onClick = { onPlayEpisodeDirect(ep) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // ZONE 5B: Second Full-Width 16:9 Spotlight Card (Lower feed visual peak)
                    val secondSpotlightEp = spotlightEpisodes.getOrNull(1)
                    if (secondSpotlightEp != null) {
                        item(key = "zone5_spotlight_2_${secondSpotlightEp.slug}", contentType = "video_spotlight") {
                            val epSaved = savedSlugs.contains(secondSpotlightEp.seriesSlug)
                            val epCur = secondSpotlightEp.slug == activeEpisodeSlug && isPlayerPlaying
                            val epPrev = previewEpisodeSlug == secondSpotlightEp.slug && isPreviewPlaying
                            CadenceEpisodeSpotlightCard(
                                episode = secondSpotlightEp,
                                isPlaying = epCur,
                                isPreviewActive = epPrev,
                                isSaved = epSaved,
                                onPlayClick = { if (epCur) onTogglePlayPause() else onPlayEpisodeDirect(secondSpotlightEp) },
                                onPreviewToggle = {
                                    onTogglePreview(
                                        LecturePreviewCard(
                                            episode = secondSpotlightEp,
                                            synopsis = secondSpotlightEp.seriesTitle,
                                            previewStartMs = 0L,
                                            reasonTag = "Sample"
                                        )
                                    )
                                },
                                onSaveClick = {
                                    if (secondSpotlightEp.seriesSlug.isNotBlank()) {
                                        onToggleSaveSeries(
                                            DiscourseSeries(
                                                slug = secondSpotlightEp.seriesSlug,
                                                title = secondSpotlightEp.seriesTitle.ifBlank { secondSpotlightEp.title },
                                                language = secondSpotlightEp.language,
                                                episodeCount = 1,
                                                imageUrl = secondSpotlightEp.imageUrl,
                                                sourceType = secondSpotlightEp.sourceType
                                            )
                                        )
                                    }
                                },
                                onMoreClick = { quickActionEpisode = secondSpotlightEp },
                                modifier = Modifier.padding(start = screenMargin, end = screenMargin, bottom = 24.dp)
                            )
                        }
                    }

                    // ZONE 10B: Compact Archive & Pacing Explorer (clean limited list by default; expandable!)
                    val visibleFeedSlice = if (showAllCatalogRows || selectedHomeGenre != "all") {
                        combinedFeedEntries
                    } else {
                        combinedFeedEntries.take(6)
                    }
                    if (visibleFeedSlice.isNotEmpty()) {
                        item(key = "zone4_feed_header", contentType = "section_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = screenMargin, end = screenMargin, bottom = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (selectedHomeGenre != "all") {
                                        "${OshoGenreTaxonomy.shortLabelForGenreId(selectedHomeGenre)} catalog"
                                    } else {
                                        "For your pace"
                                    },
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                OshoSegmentedPillSwitch(
                                    items = listOf("all" to "All", "unplayed" to "New", "short" to "<25m", "deep" to "Deep"),
                                    selectedKey = feedSort,
                                    onSelect = { feedSort = it }
                                )
                            }
                        }

                        itemsIndexed(
                            items = visibleFeedSlice,
                            key = { _, entry -> entry.key },
                            contentType = { _, entry ->
                                if (entry is HomeFeedEntry.EpisodeItem) "feed_ep" else "feed_ser"
                            }
                        ) { idx, entry ->
                            val isFirst = idx == 0
                            val isLast = idx == visibleFeedSlice.lastIndex
                            val edgeShape = remember(isFirst, isLast) {
                                when {
                                    isFirst && isLast -> RoundedCornerShape(OshoRadius.Card)
                                    isFirst -> RoundedCornerShape(topStart = OshoRadius.Card, topEnd = OshoRadius.Card)
                                    isLast -> RoundedCornerShape(bottomStart = OshoRadius.Card, bottomEnd = OshoRadius.Card)
                                    else -> RoundedCornerShape(0.dp)
                                }
                            }
                            val isCur = when (entry) {
                                is HomeFeedEntry.EpisodeItem -> entry.episode.slug == activeEpisodeSlug
                                is HomeFeedEntry.SeriesItem -> isSeriesMatchActive(entry.series, activeEpisodeSlug, activeSeriesSlug)
                            }
                            val epProg = if (entry is HomeFeedEntry.EpisodeItem) {
                                progressByEpisode[entry.episode.slug]?.let { p ->
                                    if (p.durationMs > 0L && !p.isCompleted) (p.positionMs.toFloat() / p.durationMs).coerceIn(0f, 1f) else null
                                }
                            } else null
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = screenMargin)
                                    .clip(edgeShape)
                                    .background(OshoColors.SurfaceCardL1)
                            ) {
                                val rowContent: @Composable () -> Unit = {
                                    OshoListBMixedRow(
                                        title = entry.title,
                                        subtitle = entry.subtitle,
                                        imageUrl = entry.imageUrl,
                                        sourceType = entry.sourceType,
                                        isCurrent = isCur,
                                        isPlaying = isCur && isPlayerPlaying,
                                        progressFraction = epProg,
                                        trailingIcon = if (isCur && isPlayerPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        onClick = {
                                            when (entry) {
                                                is HomeFeedEntry.EpisodeItem -> onPlayEpisodeDirect(entry.episode)
                                                is HomeFeedEntry.SeriesItem -> onOpenSeries(entry.series)
                                            }
                                        },
                                        onLongClick = {
                                            when (entry) {
                                                is HomeFeedEntry.EpisodeItem -> quickActionEpisode = entry.episode
                                                is HomeFeedEntry.SeriesItem -> quickActionSeries = entry.series
                                            }
                                        },
                                        onTrailingClick = {
                                            when (entry) {
                                                is HomeFeedEntry.EpisodeItem -> if (isCur) onTogglePlayPause() else onPlayEpisodeDirect(entry.episode)
                                                is HomeFeedEntry.SeriesItem -> if (isCur) onTogglePlayPause() else onPlaySeriesDirect(entry.series)
                                            }
                                        },
                                        onMoreClick = {
                                            when (entry) {
                                                is HomeFeedEntry.EpisodeItem -> quickActionEpisode = entry.episode
                                                is HomeFeedEntry.SeriesItem -> quickActionSeries = entry.series
                                            }
                                        }
                                    )
                                }
                                if (entry is HomeFeedEntry.EpisodeItem) {
                                    OshoSwipeToQueueBox(
                                        onAddToQueue = { onAddToQueueNext(entry.episode) },
                                        swipeContainerColor = OshoColors.SurfaceCardL1
                                    ) {
                                        rowContent()
                                    }
                                } else {
                                    rowContent()
                                }
                                if (!isLast) {
                                    HorizontalDivider(
                                        color = OshoColors.DividerHairline,
                                        thickness = 0.7.dp,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    )
                                }
                            }
                        }

                        if (isLoadingMoreFeed) {
                            item(key = "zone4_loading_more", contentType = "skeleton") {
                                OshoTrackRowSkeletonList(
                                    count = 2,
                                    modifier = Modifier.padding(start = screenMargin, end = screenMargin, top = 12.dp, bottom = 4.dp)
                                )
                            }
                        }
                        if (!showAllCatalogRows && combinedFeedEntries.size > 6 && !isLoadingMoreFeed) {
                            item(key = "zone4_show_full_catalog", contentType = "cta_button") {
                                Surface(
                                    color = OshoColors.SurfaceCardL1,
                                    shape = RoundedCornerShape(OshoRadius.Control),
                                    border = androidx.compose.foundation.BorderStroke(0.8.dp, OshoColors.DividerHairline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = screenMargin, end = screenMargin, top = 12.dp)
                                        .clip(RoundedCornerShape(OshoRadius.Control))
                                        .clickable { showAllCatalogRows = true }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Show Full Archive (${combinedFeedEntries.size} talks)",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isLoading && recommendations.audiobookPicks.isEmpty() && liveChannelPicks.isEmpty() && fullCatalogSource.isEmpty()) {
                        item(key = "home_loading") {
                            if (rememberDelayedSkeletonVisible(pending = true)) {
                                CadenceSkeletonHome()
                            }
                        }
                    } else if (error != null && !error.contains("cancel", ignoreCase = true) && seriesList.isEmpty()) {
                        item(key = "home_error") {
                            OshoGroupedContainer(modifier = Modifier.padding(horizontal = screenMargin)) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.WifiOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                    Text(error, style = OshoTypography.body, color = OshoColors.TextSecondary, textAlign = TextAlign.Center)
                                    OshoActionPill(label = "Retry", icon = Icons.Default.Refresh, onClick = onRetry)
                                }
                            }
                        }
                    }
                }
            }
                OshoStickyTopScrim(modifier = Modifier.align(Alignment.TopCenter))
            }
        }
    }

    if (showWhatsNewSheet) {
        val discoverFallbackEps = recommendations.channelEpisodes.ifEmpty { recommendations.trendingPodcasts }.take(10)
        OshoBottomSheet(
            title = "What's New",
            subtitle = when {
                channelFeedItems.isNotEmpty() -> "${channelFeedItems.size} recent channel uploads"
                discoverFallbackEps.isNotEmpty() -> "Recent spoken talks & podcasts"
                else -> "Follow channels to track new releases"
            },
            onDismiss = { showWhatsNewSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OshoActionPill(
                        label = "Sync Now",
                        filled = false,
                        icon = Icons.Default.Refresh,
                        onClick = onRefreshChannelFeed
                    )
                }
                if (channelFeedItems.isEmpty() && discoverFallbackEps.isEmpty()) {
                    OshoGroupedContainer {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Your channel feed is caught up", style = OshoTypography.rowTitle, color = Color.White)
                            Text("Follow any podcast or YouTube channel in Home or Search to see new uploads here.", style = OshoTypography.meta)
                        }
                    }
                } else if (channelFeedItems.isEmpty()) {
                    discoverFallbackEps.forEach { ep ->
                        val chId = ep.seriesSlug.removePrefix("ytch:").takeIf { it.isNotBlank() } ?: ep.language
                        val isFollowed = chId.isNotBlank() && followedChannelIds.contains(chId)
                        OshoUnifiedMediaRow(
                            title = ep.title,
                            subtitle = "${ep.seriesTitle} • ${ep.durationText}".trim(' ', '•'),
                            imageUrl = ep.imageUrl,
                            sourceType = ep.sourceType,
                            isCurrent = ep.slug == activeEpisodeSlug,
                            isPlaying = ep.slug == activeEpisodeSlug && isPlayerPlaying,
                            onClick = {
                                showWhatsNewSheet = false
                                onPlayEpisodeDirect(ep)
                            },
                            trailingContent = {
                                if (chId.isNotBlank()) {
                                    OshoFollowPill(
                                        isFollowed = isFollowed,
                                        onClick = { onToggleFollowChannel(chId, ep.seriesTitle, ep.channelAvatarUrl ?: ep.imageUrl) }
                                    )
                                }
                            }
                        )
                    }
                } else {
                    channelFeedItems.take(25).forEach { feedItem ->
                        val ep = feedItem.toDiscourseEpisode()
                        OshoUnifiedMediaRow(
                            title = feedItem.title,
                            subtitle = "${feedItem.channelName} • ${feedItem.durationText}".trim(' ', '•'),
                            imageUrl = feedItem.thumbnailUrl,
                            sourceType = ContentSource.YOUTUBE_CHANNEL,
                            isCurrent = ep.slug == activeEpisodeSlug,
                            isPlaying = ep.slug == activeEpisodeSlug && isPlayerPlaying,
                            onClick = {
                                showWhatsNewSheet = false
                                onPlayEpisodeDirect(ep)
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    quickActionSeries?.let { series ->
        val isCh = series.sourceType == ContentSource.YOUTUBE_CHANNEL
        val chId = series.channelId ?: series.slug.removePrefix("ytch:")
        val isSavedOrFollowed = if (isCh) followedChannelIds.contains(chId) else savedSlugs.contains(series.slug)
        OshoBottomSheet(
            title = series.title,
            subtitle = if (isCh) "Channel Options" else "Series Options",
            onDismiss = { quickActionSeries = null }
        ) {
            val pickWhy = remember(series.slug) {
                onExplainPick(series.title, series.channelName ?: series.title, 0L, series.episodeCount)
            }
            Text(
                text = "Why this pick: $pickWhy",
                color = OshoColors.TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
            )
            OshoSheetOptionRow(
                label = "Open ${if (isCh) "Channel" else "Series"}",
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                onClick = {
                    quickActionSeries = null
                    onOpenSeries(series)
                }
            )
            OshoSheetOptionRow(
                label = if (isCh) {
                    if (isSavedOrFollowed) "Unfollow Channel" else "Follow Channel"
                } else {
                    if (isSavedOrFollowed) "Remove from Library" else "Save to Library"
                },
                icon = if (isSavedOrFollowed) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
                onClick = {
                    if (isCh) onToggleFollowChannel(chId, series.title, series.imageUrl)
                    else onToggleSaveSeries(series)
                    quickActionSeries = null
                }
            )
            OshoSheetOptionRow(
                label = "More Like This",
                subtitle = OshoGenreTaxonomy.titleForGenreId(series.primaryGenreId).takeIf { series.primaryGenreId.isNotBlank() },
                icon = Icons.Default.ThumbUp,
                onClick = {
                    quickActionSeries = null
                    onSendFeedbackMoreLikeThis(series.slug, series.title, true, series.primaryGenreId)
                }
            )
            OshoSheetOptionRow(
                label = if (isCh) "Share Channel" else "Share Series",
                icon = Icons.Default.Share,
                onClick = {
                    quickActionSeries = null
                    onShareSeries(series)
                }
            )
            OshoSheetOptionRow(
                label = "Less like this",
                subtitle = "Show fewer talks on this topic",
                icon = Icons.AutoMirrored.Filled.VolumeOff,
                onClick = {
                    quickActionSeries = null
                    onSendFeedbackMoreLikeThis(series.slug, series.title, false, series.primaryGenreId)
                }
            )
            OshoSheetOptionRow(
                label = "Hide from Home",
                icon = Icons.Default.VisibilityOff,
                destructive = true,
                onClick = {
                    quickActionSeries = null
                    dismissCandidate = series
                }
            )
        }
    }

    quickActionEpisode?.let { ep ->
        OshoBottomSheet(
            title = ep.title,
            subtitle = ep.seriesTitle,
            onDismiss = { quickActionEpisode = null }
        ) {
            val sourceProvenance = remember(ep.slug) {
                val chId = ep.seriesSlug.removePrefix("ytch:")
                when {
                    ep.sourceType == ContentSource.OSHO_WORLD -> "Osho archive"
                    ep.slug.startsWith("rss:") || ep.seriesSlug.startsWith("rss:") -> "Podcast feed • ${ep.seriesTitle}"
                    followedChannelIds.contains(chId) -> "Because you follow ${ep.seriesTitle}"
                    YouTubeSpokenClient.isCuratedHandle(chId) -> "Curated channel • ${ep.seriesTitle}"
                    else -> "Recommended from ${ep.seriesTitle.ifBlank { "spoken catalog" }}"
                }
            }
            val pickWhy = remember(ep.slug) {
                onExplainPick(ep.title, ep.seriesTitle, ep.durationMs, 0)
            }
            Surface(
                color = CadenceTheme.colors.surface2,
                shape = CadenceTheme.shapes.control,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = sourceProvenance,
                        color = CadenceTheme.colors.accent,
                        style = CadenceTheme.typography.microLabel
                    )
                    Text(
                        text = "Why this pick: $pickWhy",
                        color = CadenceTheme.colors.textSecondary,
                        style = CadenceTheme.typography.metadata
                    )
                }
            }
            OshoSheetOptionRow(
                label = "Play Now",
                icon = Icons.Default.PlayArrow,
                onClick = {
                    quickActionEpisode = null
                    onPlayEpisodeDirect(ep)
                }
            )
            OshoSheetOptionRow(
                label = "Add to Queue Next",
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                onClick = {
                    onAddToQueueNext(ep)
                    quickActionEpisode = null
                }
            )
            OshoSheetOptionRow(
                label = "Share Talk",
                icon = Icons.Default.Share,
                onClick = {
                    quickActionEpisode = null
                    onShareEpisode(ep)
                }
            )
            OshoSheetOptionRow(
                label = "More Like This",
                subtitle = OshoGenreTaxonomy.titleForGenreId(ep.primaryGenreId).takeIf { ep.primaryGenreId.isNotBlank() },
                icon = Icons.Default.ThumbUp,
                onClick = {
                    quickActionEpisode = null
                    onSendFeedbackMoreLikeThis(ep.slug, ep.title, true, ep.primaryGenreId)
                }
            )
            OshoSheetOptionRow(
                label = "Less like this",
                subtitle = "Show fewer talks on this topic",
                icon = Icons.AutoMirrored.Filled.VolumeOff,
                onClick = {
                    quickActionEpisode = null
                    onSendFeedbackMoreLikeThis(ep.slug, ep.title, false, ep.primaryGenreId)
                }
            )
            if (ep.seriesSlug.startsWith("ytch:") || ep.seriesSlug.startsWith("rss:")) {
                OshoSheetOptionRow(
                    label = "Hide this channel from recommendations",
                    subtitle = "Hide talks from ${ep.seriesTitle} on Home",
                    icon = Icons.Default.VisibilityOff,
                    destructive = true,
                    onClick = {
                        quickActionEpisode = null
                        onDismissRecommendation(ep.seriesSlug, ep.seriesTitle)
                    }
                )
            }
            OshoSheetOptionRow(
                label = "Not Interested in This Talk",
                icon = Icons.Default.VisibilityOff,
                destructive = true,
                onClick = {
                    quickActionEpisode = null
                    onDismissRecommendation(ep.slug, ep.title)
                }
            )
        }
    }

    dismissCandidate?.let { target ->
        OshoConfirmSheet(
            title = "Hide Recommendation?",
            message = "Hide \"${target.title}\" from your Home feed?",
            confirmLabel = "Hide",
            onConfirm = { onDismissRecommendation(target.slug, target.title) },
            onDismiss = { dismissCandidate = null },
            destructive = false
        )
    }

    if (showCustomizeHomeSheet) {
        OshoBottomSheet(
            title = "Customize Home Feed",
            subtitle = "Choose which zones appear on Listen Now",
            onDismiss = { showCustomizeHomeSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "quick_grid" to "2×2 Quick-Jump Tiles",
                    "routine" to "Your Routines & Resume Cards",
                    "mixes" to "Today's Spotlight",
                    "channels" to "Following Channels Strip",
                    "because" to "Because You Listened Shelf",
                    "trending" to "Picked For You Smart Grid",
                    "real_books" to "Real Books & Unabridged Classics",
                    "bridges" to "Classic ↔ Modern Concept Bridges",
                    "explore" to "Outside Your Usual Carousel"
                ).forEach { (key, label) ->
                    val visible = !hiddenHomeShelves.contains(key)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { toggleHideShelf(key) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = visible,
                            onCheckedChange = { toggleHideShelf(key) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OshoColors.OnPrimaryTeal,
                                checkedTrackColor = OshoColors.AccentPrimary,
                                uncheckedThumbColor = OshoColors.TextSecondary,
                                uncheckedTrackColor = OshoColors.SurfaceControlTint,
                                uncheckedBorderColor = OshoColors.DividerHairline
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    if (showProfileSheet) {
        var newProfileName by remember { mutableStateOf("") }
        var showProfilesExpanded by remember { mutableStateOf(profiles.size > 1) }
        var showCreateField by remember { mutableStateOf(false) }
        val attentionMins = (tasteSummary.attentionMedianMs / 60_000L).coerceAtLeast(1L)
        val hasHistoryStats = tasteSummary.engagedPlaysCount > 0 || tasteSummary.totalHours > 0f
        val videoPct = (tasteSummary.videoRatio * 100f).toInt().coerceIn(0, 100)
        val isSignedIn = authState.status == AuthStatus.SIGNED_IN
        val rawName = if (isSignedIn && authState.displayName.isNotBlank()) authState.displayName.trim() else activeProfile.name
        val displayTitle = rawName.replaceFirstChar { it.uppercase() }
        val singleAvatarLetter = rawName.firstOrNull()?.uppercase() ?: "P"
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { showProfileSheet = false },
            sheetState = sheetState,
            containerColor = OshoColors.SurfaceSheetL3,
            contentColor = OshoColors.TextPrimary,
            shape = RoundedCornerShape(topStart = OshoRadius.SheetTop, topEnd = OshoRadius.SheetTop),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 6.dp)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f))
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Account Hero Card (Circular Avatar + Name + Email + Sync Status + Primary Actions)
                OshoGroupedContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = if (isSignedIn) Color.White else OshoColors.SurfaceControlTint,
                                shape = CircleShape,
                                border = if (isSignedIn) null else androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = singleAvatarLetter,
                                        color = if (isSignedIn) OshoColors.CanvasObsidian else Color.White,
                                        fontFamily = PlusJakartaDisplayFamily,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayTitle,
                                    color = Color.White,
                                    fontFamily = PlusJakartaDisplayFamily,
                                    fontSize = 17.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isSignedIn) {
                                        authState.email.ifBlank { "Cadence Cloud Account" }
                                    } else {
                                        "Guest Mode • Stored on this phone"
                                    },
                                    color = OshoColors.TextSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val (statusLabel, statusTint) = when {
                                !isSignedIn -> "LOCAL" to OshoColors.TextSecondary
                                authState.syncStatus == SyncStatus.SYNCING -> "SYNCING" to Color.White
                                authState.syncStatus == SyncStatus.OFFLINE_QUEUED -> "${authState.pendingOutboxCount} QUEUED" to OshoColors.OfflineAmber
                                authState.syncStatus == SyncStatus.ERROR -> "ISSUE" to OshoColors.DestructiveCoral
                                else -> "SYNCED" to Color(0xFF4ADE80)
                            }
                            Surface(
                                color = OshoColors.SurfaceElevatedL2,
                                shape = CircleShape,
                                border = androidx.compose.foundation.BorderStroke(0.7.dp, statusTint.copy(alpha = 0.38f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(statusTint)
                                    )
                                    Text(
                                        text = statusLabel,
                                        color = statusTint,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.7.sp
                                    )
                                }
                            }
                        }

                        if (!authState.syncError.isNullOrBlank() && isSignedIn) {
                            Text(
                                text = authState.syncError,
                                color = OshoColors.DestructiveCoral,
                                fontSize = 12.sp
                            )
                        }

                        if (isSignedIn) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OshoActionPill(
                                    label = if (authState.syncStatus == SyncStatus.SYNCING) "Syncing…" else "Sync Now",
                                    filled = true,
                                    icon = Icons.Default.Sync,
                                    onClick = onTriggerManualSync,
                                    modifier = Modifier.weight(1f)
                                )
                                OshoActionPill(
                                    label = "Log out",
                                    filled = false,
                                    icon = Icons.AutoMirrored.Filled.Logout,
                                    onClick = {
                                        showProfileSheet = false
                                        onSignOutCloud()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            OshoActionPill(
                                label = "Sign In or Create Free Account",
                                filled = true,
                                icon = Icons.Default.Email,
                                onClick = {
                                    showProfileSheet = false
                                    onOpenSignIn()
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 2. Listening Snapshot Bento Card
                OshoGroupedContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("LISTENING SNAPSHOT", style = OshoTypography.meta, color = OshoColors.TextTertiary)
                            Text(
                                text = if (hasHistoryStats) "${100 - videoPct}% audio • ${videoPct}% video" else "No listening history yet",
                                style = OshoTypography.meta,
                                color = OshoColors.TextSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProfileStatTile(
                                value = "%.1fh".format(tasteSummary.totalHours),
                                label = "Listened",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatTile(
                                value = "${attentionMins}m",
                                label = "Avg Focus",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatTile(
                                value = if (tasteSummary.trimmedSilenceMin > 0L) "${tasteSummary.trimmedSilenceMin}m" else "${tasteSummary.engagedPlaysCount}",
                                label = if (tasteSummary.trimmedSilenceMin > 0L) "Silence Cut" else "Talks",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (tasteSummary.topThemes.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                tasteSummary.topThemes.take(4).forEach { themeId ->
                                    Surface(
                                        color = OshoColors.SurfaceControlTint,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = onboardingThemeLabel(themeId),
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Clean Structured Account Menu (Interests, Settings, Switcher)
                OshoGroupedContainer {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Tune Topics & Interests
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showProfileSheet = false
                                    onTuneTasteSeeds()
                                }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(OshoColors.SurfaceControlTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Tune Topics & Recommendations", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Adjust preferred themes, language & mix", color = OshoColors.TextSecondary, fontSize = 12.sp)
                            }
                            Text("→", color = OshoColors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = OshoColors.DividerHairline, thickness = 0.6.dp)

                        // Customize Home Feed
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showProfileSheet = false
                                    showCustomizeHomeSheet = true
                                }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(OshoColors.SurfaceControlTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Customize Home Feed", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Show or hide sections on Listen Now", color = OshoColors.TextSecondary, fontSize = 12.sp)
                            }
                            Text("→", color = OshoColors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = OshoColors.DividerHairline, thickness = 0.6.dp)

                        // App Settings & Offline Storage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showProfileSheet = false
                                    onOpenAppSettings()
                                }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(OshoColors.SurfaceControlTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("App Settings & Offline Storage", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (offlineMode) "Offline Mode ON • Playback, clarity & backup" else "Playback speed, clarity, cache & backup",
                                    color = OshoColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            Text("→", color = OshoColors.TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = OshoColors.DividerHairline, thickness = 0.6.dp)

                        // Collapsible Listener Profile Switcher
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showProfilesExpanded = !showProfilesExpanded }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = OshoColors.SurfaceControlTint,
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = activeProfile.initials.take(1).uppercase().ifBlank { "P" },
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Listener Feeds (${profiles.size})", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("Active: ${activeProfile.name}", color = OshoColors.TextSecondary, fontSize = 12.sp)
                            }
                            Icon(
                                imageVector = if (showProfilesExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle profiles",
                                tint = OshoColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (showProfilesExpanded) {
                            profiles.forEach { p ->
                                val isActive = p.id == activeProfile.id
                                HorizontalDivider(color = OshoColors.DividerHairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 14.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!isActive) {
                                                showProfileSheet = false
                                                onSwitchProfile(p.id)
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = if (isActive) Color.White else OshoColors.SurfaceControlTint,
                                        shape = CircleShape,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = p.initials.take(1).uppercase().ifBlank { "P" },
                                                color = if (isActive) OshoColors.CanvasObsidian else Color.White,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Text(
                                        text = p.name,
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isActive) {
                                        Icon(Icons.Default.Check, contentDescription = "Active", tint = Color.White, modifier = Modifier.size(16.dp))
                                    } else if (!p.isDefault) {
                                        IconButton(onClick = { onDeleteProfile(p.id) }, modifier = Modifier.size(28.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete profile", tint = OshoColors.TextTertiary, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = OshoColors.DividerHairline, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 14.dp))
                            if (!showCreateField) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showCreateField = true }
                                        .padding(horizontal = 16.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("Create New Listener Feed", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = newProfileName,
                                        onValueChange = { newProfileName = it.take(28) },
                                        placeholder = { Text("Listener name (e.g. Aarav)", color = OshoColors.TextTertiary) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = Color.White,
                                            unfocusedBorderColor = OshoColors.DividerHairline,
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            cursorColor = Color.White
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OshoActionPill(
                                            label = "Create",
                                            filled = true,
                                            icon = Icons.Default.Check,
                                            onClick = {
                                                val trimmed = newProfileName.trim()
                                                if (trimmed.isNotEmpty()) {
                                                    showProfileSheet = false
                                                    onCreateProfile(trimmed)
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        OshoActionPill(
                                            label = "Cancel",
                                            filled = false,
                                            onClick = { showCreateField = false }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCloudConfigDialog) {
        CloudBackendConfigSheet(
            initialUrl = authState.configuredUrl,
            onSave = { url, key ->
                onSaveCloudConfig(url, key)
                showCloudConfigDialog = false
            },
            onDismiss = { showCloudConfigDialog = false }
        )
    }

    if (showTopicsSheet) {
        val topicChips = remember(recommendations.activeUserGenres, selectedHomeGenre) {
            val base = recommendations.activeUserGenres.toMutableList()
            if (selectedHomeGenre != "all" && base.none { it.genreId == selectedHomeGenre }) {
                base.add(
                    0,
                    com.oshostream.app.data.local.GenreChipUi(
                        genreId = selectedHomeGenre,
                        label = OshoGenreTaxonomy.shortLabelForGenreId(selectedHomeGenre)
                    )
                )
            }
            base
        }
        OshoBottomSheet(
            title = "Topics & Language",
            subtitle = "Focus Cadence by philosophy theme or spoken language",
            onDismiss = { showTopicsSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("SPOKEN LANGUAGE", style = OshoTypography.meta, color = OshoColors.TextTertiary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("all" to "All Languages", "hindi" to "Hindi", "english" to "English").forEach { (key, label) ->
                        val active = langFilter == key
                        Surface(
                            color = if (active) Color(0xFFE6ECF5) else OshoColors.SurfaceCardL1,
                            shape = CircleShape,
                            border = if (active) null else androidx.compose.foundation.BorderStroke(0.75.dp, OshoColors.DividerHairline),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable {
                                    langFilter = key
                                    val targetFetchLang = when {
                                        key != "all" -> key
                                        formatFilter == "books" -> "audiobooks"
                                        formatFilter == "channels" -> "channels"
                                        formatFilter == "osho" -> "osho"
                                        else -> "all"
                                    }
                                    onSelectLanguage(targetFetchLang)
                                }
                        ) {
                            Text(
                                text = label,
                                color = if (active) OshoColors.CanvasObsidian else Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }
                Text("PHILOSOPHY & TOPICS", style = OshoTypography.meta, color = OshoColors.TextTertiary)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val allTopicSel = selectedHomeGenre == "all"
                    CadenceFilterChip(
                        label = "All Topics",
                        selected = allTopicSel,
                        onClick = {
                            onSelectHomeGenre("all")
                            showTopicsSheet = false
                        }
                    )
                    topicChips.forEach { chip ->
                        val sel = selectedHomeGenre == chip.genreId
                        CadenceFilterChip(
                            label = chip.label,
                            selected = sel,
                            onClick = {
                                onSelectHomeGenre(if (sel) "all" else chip.genreId)
                                showTopicsSheet = false
                            }
                        )
                    }
                }
                HorizontalDivider(color = OshoColors.DividerHairline)
                OshoSheetOptionRow(
                    icon = Icons.Default.Tune,
                    label = "Tune Genre Weights & Exploration Mode",
                    subtitle = "Boost favorite thinkers, mute unwanted categories, adjust novelty",
                    onClick = {
                        showTopicsSheet = false
                        showGenreTunerSheet = true
                    }
                )
            }
        }
    }

    if (showGenreTunerSheet) {
        val weightsById = remember(userGenreWeights) { userGenreWeights.associateBy { it.genreId } }
        OshoBottomSheet(
            title = "Tune Spoken Genres & Exploration",
            subtitle = "Boost favorites, mute unwanted topics, or dial discovery",
            onDismiss = { showGenreTunerSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("DISCOVERY EXPLORATION RATIO", style = OshoTypography.meta, color = OshoColors.TextTertiary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("familiar" to "Familiar", "balanced" to "Balanced", "adventurous" to "Adventurous").forEach { (modeKey, modeLabel) ->
                        val active = explorationMode == modeKey
                        Surface(
                            color = if (active) Color.White else OshoColors.SurfaceCardL1,
                            shape = CircleShape,
                            border = if (active) null else androidx.compose.foundation.BorderStroke(0.7.dp, OshoColors.DividerHairline),
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .clickable { onSetExplorationMode(modeKey) }
                        ) {
                            Text(
                                text = modeLabel,
                                color = if (active) OshoColors.CanvasObsidian else Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 7.dp)
                            )
                        }
                    }
                }
                Text("SPOKEN GENRES (TAP TO FILTER • BOOST OR MUTE)", style = OshoTypography.meta, color = OshoColors.TextTertiary)
                OshoGenreTaxonomy.ALL_L1_GENRES.forEach { l1 ->
                    Text(
                        text = l1.title.uppercase(),
                        color = OshoColors.IceCyanTint,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    OshoGenreTaxonomy.L2_BY_L1[l1.id].orEmpty().forEach { g ->
                        val mode = weightsById[g.id]?.preferenceMode ?: "NORMAL"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(OshoColors.SurfaceCardL1)
                                .clickable {
                                    showGenreTunerSheet = false
                                    onSelectHomeGenre(g.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(g.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(g.searchSeedEn, color = OshoColors.TextTertiary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Surface(
                                color = if (mode == "BOOST") Color.White else OshoColors.SurfaceElevatedL2,
                                shape = CircleShape,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onSetGenrePreference(g.id, if (mode == "BOOST") "NORMAL" else "BOOST") }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Default.ThumbUp, contentDescription = "Boost", tint = if (mode == "BOOST") OshoColors.CanvasObsidian else OshoColors.TextSecondary, modifier = Modifier.size(12.dp))
                                    Text("Boost", color = if (mode == "BOOST") OshoColors.CanvasObsidian else OshoColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Surface(
                                color = if (mode == "MUTE") OshoColors.DestructiveCoral else OshoColors.SurfaceElevatedL2,
                                shape = CircleShape,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onSetGenrePreference(g.id, if (mode == "MUTE") "NORMAL" else "MUTE") }
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "Mute", tint = if (mode == "MUTE") Color.White else OshoColors.TextSecondary, modifier = Modifier.size(12.dp))
                                    Text("Mute", color = if (mode == "MUTE") Color.White else OshoColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ProfileStatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = OshoColors.SurfaceElevatedL2,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(0.6.dp, OshoColors.DividerHairline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                color = Color.White,
                fontFamily = PlusJakartaDisplayFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                color = OshoColors.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HeaderInitialsButton(
    initials: String,
    contentDescription: String,
    onClick: () -> Unit,
    isSignedIn: Boolean = false
) {
    Surface(
        color = if (isSignedIn) Color(0xFF1F1F26) else OshoColors.SurfaceCardL1,
        shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (isSignedIn) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f)
        ),
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initials.take(1).uppercase().ifBlank { "P" },
                color = Color.White,
                fontFamily = PlusJakartaDisplayFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HeaderSquircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) Color.White else OshoColors.SurfaceCardL1,
        shape = CircleShape,
        border = androidx.compose.foundation.BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) OshoColors.CanvasObsidian else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickJumpTile(
    entry: QuickJumpEntry,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = CadenceTheme.shapes.control
    Surface(
        color = if (entry.isCurrent) CadenceTheme.colors.surface2 else CadenceTheme.colors.surface1,
        shape = shape,
        border = androidx.compose.foundation.BorderStroke(
            width = if (entry.isCurrent) 1.dp else 0.75.dp,
            color = if (entry.isCurrent) CadenceTheme.colors.accent else CadenceTheme.colors.divider
        ),
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BlurredAuraMatteFrame(
                imageUrl = entry.imageUrl,
                sourceType = entry.sourceType,
                fallbackTitle = entry.title,
                slug = entry.slug,
                isContainerLandscape = false,
                cornerRadius = 0.dp,
                isCurrent = false,
                isPlaying = false,
                showHairline = false,
                modifier = Modifier.size(58.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.title,
                        color = if (entry.isCurrent) CadenceTheme.colors.accent else CadenceTheme.colors.textPrimary,
                        style = CadenceTheme.typography.chipLabel,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (entry.isCurrent) {
                        AnimatedEqualizerBars(
                            isPlaying = entry.isPlaying,
                            color = CadenceTheme.colors.accent,
                            modifier = Modifier.width(14.dp)
                        )
                    }
                }
                if (entry.progressFraction != null && entry.progressFraction > 0.02f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(CadenceTheme.colors.divider)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(entry.progressFraction.coerceIn(0.03f, 1f))
                                .background(CadenceTheme.colors.accent)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightSplitCard(
    entry: SpotlightEntry,
    isPlaying: Boolean,
    isSaved: Boolean,
    onOpen: () -> Unit,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit
) {
    val shape = RoundedCornerShape(OshoRadius.Card)
    Surface(
        color = OshoColors.SurfaceCardL1,
        shape = shape,
        border = androidx.compose.foundation.BorderStroke(0.8.dp, OshoColors.DividerHairline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OshoSmartFrame(
                imageUrl = entry.imageUrl,
                sourceType = entry.sourceType,
                fallbackTitle = entry.title,
                cornerRadius = 10.dp,
                isCurrent = isPlaying,
                isPlaying = isPlaying,
                modifier = Modifier.size(86.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.badge,
                    color = OshoColors.TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = cleanEditorialTitle(entry.title),
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = cleanEditorialTitle(entry.subtitle),
                    color = OshoColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = Color.White,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onPrimaryClick)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = OshoColors.CanvasObsidian,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when {
                                    isPlaying -> "Pause"
                                    entry is SpotlightEntry.PreviewEntry -> "45s Clip"
                                    else -> "Play"
                                },
                                color = OshoColors.CanvasObsidian,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = OshoColors.SurfaceControlTint,
                        shape = CircleShape,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onSecondaryClick)
                    ) {
                        Text(
                            text = when (entry) {
                                is SpotlightEntry.SeriesEntry -> if (isSaved) "Saved" else "Save"
                                is SpotlightEntry.PreviewEntry -> "Full Talk"
                                is SpotlightEntry.MixEntry -> "Open"
                            },
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLoadingSkeleton() {
    CadenceSkeletonHome()
}

private fun resolveEpisodeFrameSource(ep: DiscourseEpisode): ContentSource {
    val hasThumb = !ep.imageUrl.isNullOrBlank() && ep.imageUrl != ep.channelAvatarUrl
    return when {
        ep.sourceType == ContentSource.YOUTUBE_CHANNEL && hasThumb -> ContentSource.YOUTUBE_VIDEO
        ep.sourceType == ContentSource.OSHO_WORLD && (ep.slug.startsWith("yt") || ep.audioUrl.startsWith("ytv:")) ->
            if (hasThumb) ContentSource.YOUTUBE_VIDEO else ContentSource.YOUTUBE_CHANNEL
        else -> ep.sourceType
    }
}

private fun isSeriesMatchActive(
    series: DiscourseSeries,
    activeEpisodeSlug: String?,
    activeSeriesSlug: String?
): Boolean {
    if (activeSeriesSlug != null && series.slug == activeSeriesSlug) return true
    if (activeEpisodeSlug != null && series.slug == activeEpisodeSlug) return true
    val chId = series.channelId
    if (!chId.isNullOrBlank() && activeSeriesSlug == "ytch:$chId") return true
    return false
}

private fun formatCompactRemaining(positionMs: Long, durationMs: Long): String {
    val compact = formatMediaDuration(durationMs = (durationMs - positionMs).coerceAtLeast(0L))
    return compact.takeIf { it.isNotBlank() }?.let { "$it left" }.orEmpty()
}

private fun formatHomeEpisodeMetadata(episode: DiscourseEpisode): String {
    val cleanSeries = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(episode.seriesTitle)
    val resolvedSource = resolveEpisodeFrameSource(episode)
    val seriesRepeatsTitle = subtitleKey(episode.title).let { titleKey ->
        val seriesKey = subtitleKey(cleanSeries)
        seriesKey.isNotBlank() && titleKey.isNotBlank() &&
            (titleKey == seriesKey || titleKey.contains(seriesKey) || seriesKey.contains(titleKey))
    }
    val identity = when {
        cleanSeries.isNotBlank() && !seriesRepeatsTitle -> cleanSeries
        resolvedSource == ContentSource.OSHO_WORLD -> "Osho"
        resolvedSource == ContentSource.YOUTUBE_PLAYLIST -> "Audiobook"
        resolvedSource == ContentSource.YOUTUBE_VIDEO ||
            resolvedSource == ContentSource.YOUTUBE_CHANNEL -> "Podcast"
        else -> ""
    }
    return when {
        resolvedSource == ContentSource.OSHO_WORLD ->
            com.oshostream.app.ui.util.DisplayMetaFormatter.formatDiscourseMeta(
                speaker = identity.ifBlank { "Osho" },
                durationText = episode.durationText,
                durationMs = episode.durationMs,
                isSeries = false
            )
        resolvedSource == ContentSource.YOUTUBE_PLAYLIST || episode.seriesSlug.startsWith("yts:") ->
            com.oshostream.app.ui.util.DisplayMetaFormatter.formatBookMeta(
                author = identity.ifBlank { "Audiobook" },
                durationText = episode.durationText,
                durationMs = episode.durationMs
            )
        else -> com.oshostream.app.ui.util.DisplayMetaFormatter.formatPodcastMeta(
            creator = identity.ifBlank { "Podcast" },
            publishedDate = episode.publishedDate,
            durationText = episode.durationText,
            durationMs = episode.durationMs,
            viewCount = episode.viewCount,
            isTrending = false
        )
    }
}

private fun formatChannelDisplayMetadata(channel: DiscourseSeries): String =
    com.oshostream.app.ui.util.DisplayMetaFormatter.formatChannelMeta(channel.language)

private fun formatLanguageLabel(raw: String): String {
    val value = com.oshostream.app.ui.util.DisplayMetaFormatter.stripInternalJargon(
        raw.substringBefore('•').substringBefore('|').trim()
    )
    if (value.isBlank() || value.equals("all", true) || value.equals("channel", true) ||
        value.equals("unknown", true) || value.equals("n/a", true)
    ) {
        return ""
    }
    return value
        .split(Regex("""\s*[,/]\s*"""))
        .joinToString(", ") { part -> part.replaceFirstChar { it.titlecase() } }
}

private fun subtitleKey(raw: String): String = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(raw)
    .lowercase()
    .replace(Regex("""\b(?:part|pt|episode|ep)?\s*\d+\s*$"""), "")
    .replace(Regex("""[^a-z0-9]+"""), "")

private fun formatSeriesMeta(series: DiscourseSeries): String = when (series.sourceType) {
    ContentSource.YOUTUBE_CHANNEL -> com.oshostream.app.ui.util.DisplayMetaFormatter.formatChannelMeta(series.language)
    ContentSource.YOUTUBE_VIDEO -> com.oshostream.app.ui.util.DisplayMetaFormatter.formatBookMeta(
        author = series.channelName?.takeIf { it.isNotBlank() } ?: "Audiobook",
        language = series.language
    )
    ContentSource.YOUTUBE_PLAYLIST -> com.oshostream.app.ui.util.DisplayMetaFormatter.formatBookMeta(
        author = series.channelName?.takeIf { it.isNotBlank() } ?: "Audiobook",
        episodeCount = series.episodeCount,
        language = series.language
    )
    ContentSource.OSHO_WORLD -> com.oshostream.app.ui.util.DisplayMetaFormatter.formatDiscourseMeta(
        speaker = "Osho",
        episodeCount = series.episodeCount,
        language = series.language,
        isSeries = true
    )
}

@Composable
fun SeriesCatalogRow(
    series: DiscourseSeries,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    onOpen: () -> Unit,
    onPlayDirect: () -> Unit
) {
    val active = isCurrent || isPlaying
    OshoListBMixedRow(
        title = series.title,
        subtitle = formatSeriesMeta(series),
        imageUrl = series.imageUrl,
        sourceType = inferSourceTypeFromSlug(series.slug, series.sourceType),
        isCurrent = active,
        isPlaying = isPlaying,
        trailingIcon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
        onClick = onOpen,
        onTrailingClick = onPlayDirect
    )
}
