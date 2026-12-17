package com.oshostream.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oshostream.app.OshoStreamApp
import com.oshostream.app.data.local.ChannelFeedItemEntity
import com.oshostream.app.data.local.CrossSourceBridgePair
import com.oshostream.app.data.local.PlaylistTrackEntity
import com.oshostream.app.data.local.toDiscourseEpisode
import com.oshostream.app.data.local.FollowedChannelEntity
import com.oshostream.app.data.local.HeroRankingContext
import com.oshostream.app.data.local.HomeRecommendations
import com.oshostream.app.data.local.HomeScoringRanker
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
import com.oshostream.app.ui.components.CadenceArtwork
import com.oshostream.app.ui.components.CadenceFilterChip
import com.oshostream.app.ui.components.CadenceFollowButton
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceBookGridSkeleton
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.CadenceShowGridSkeleton
import com.oshostream.app.ui.components.CadenceSkeletonHome
import com.oshostream.app.ui.components.CadenceSkeletonListeningJournal
import com.oshostream.app.ui.components.CadenceSkeletonMediaList
import com.oshostream.app.ui.components.SkeletonMediaVariant
import com.oshostream.app.ui.components.CadenceChannelCard
import com.oshostream.app.ui.components.CadenceShelfCard
import com.oshostream.app.ui.components.isLandscapeVideoMedia
import com.oshostream.app.ui.components.OshoEmptyState
import com.oshostream.app.ui.components.rememberDelayedSkeletonVisible
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.rememberCadenceScreenGutter
import com.oshostream.app.ui.components.DiscourseArtwork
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
import com.oshostream.app.ui.components.OshoStickyTopScrim
import com.oshostream.app.ui.components.OshoSwipeToQueueBox
import com.oshostream.app.ui.components.OshoTrackRowSkeletonList
import com.oshostream.app.ui.components.OshoUnifiedMediaRow
import com.oshostream.app.ui.components.isLandscapeVideoMedia
import com.oshostream.app.ui.components.rememberOshoShimmerBrush
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.theme.PlusJakartaDisplayFamily
import com.oshostream.app.ui.util.DisplayMetaFormatter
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

private sealed interface HomeFeedEntry {
    val key: String
    val title: String
    val subtitle: String
    val imageUrl: String?
    val sourceType: ContentSource

    data class EpisodeItem(val episode: DiscourseEpisode) : HomeFeedEntry {
        override val key: String = "feed_ep_${episode.slug}"
        override val title: String = DisplayMetaFormatter.sanitizeTitle(episode.title)
        override val subtitle: String = formatNonRepeatingSubtitle(
            title = episode.title,
            seriesTitle = episode.seriesTitle,
            fallbackCreator = "Channel",
            formatSmartEpisodeDate(episode.publishedDate),
            formatMediaDuration(episode.durationText, episode.durationMs)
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
    listenLaterTracks: List<PlaylistTrackEntity> = emptyList(),
    listenLaterSlugs: Set<String> = emptySet(),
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
    onToggleListenLater: (DiscourseEpisode) -> Unit = {},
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
    onNotifyCloudSettingsChanged: () -> Unit = {},
    selectedPodcastCategory: com.oshostream.app.data.model.YouTubePodcastCategoryChip? = null,
    isLoadingPodcastCategory: Boolean = false,
    onSelectPodcastCategory: (com.oshostream.app.data.model.YouTubePodcastCategoryChip?) -> Unit = {}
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
                langFilter = selectedLanguage
            }
            "audiobooks" -> {
                langFilter = "all"
                formatFilter = "books"
                onSelectLanguage("all")
            }
            "channels" -> {
                langFilter = "all"
                formatFilter = "channels"
                onSelectLanguage("all")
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
                langFilter = "all"
            }
        }
    }

    var showWhatsNewSheet by remember { mutableStateOf(false) }
    var sectionSheetKind by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()
    var showCustomizeHomeSheet by remember { mutableStateOf(false) }
    var showTopicsSheet by remember { mutableStateOf(false) }
    var showGenreTunerSheet by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showCloudConfigDialog by remember { mutableStateOf(false) }
    var quickActionSeries by remember { mutableStateOf<DiscourseSeries?>(null) }
    var quickActionEpisode by remember { mutableStateOf<DiscourseEpisode?>(null) }
    var dismissCandidate by remember { mutableStateOf<DiscourseSeries?>(null) }

    val mutedGenreIds = remember(userGenreWeights) {
        userGenreWeights
            .filter { it.preferenceMode.equals("MUTE", ignoreCase = true) }
            .map { OshoGenreTaxonomy.normalizeGenreId(it.genreId) }
            .toSet()
    }

    fun isGenreMuted(primaryGenreId: String, subGenres: List<String>, parentL1Id: String = ""): Boolean {
        if (mutedGenreIds.isEmpty()) return false
        val normPrimary = primaryGenreId.takeIf { it.isNotBlank() }?.let { OshoGenreTaxonomy.normalizeGenreId(it) }
        if (normPrimary != null) {
            if (normPrimary in mutedGenreIds) return true
            val resolvedL1 = parentL1Id.ifBlank { OshoGenreTaxonomy.L2_BY_ID[normPrimary]?.parentL1Id.orEmpty() }
            if (resolvedL1.isNotBlank() && resolvedL1 in mutedGenreIds) return true
        }
        return subGenres.any { OshoGenreTaxonomy.normalizeGenreId(it) in mutedGenreIds }
    }

    fun matchesHomeGenreSeries(s: DiscourseSeries): Boolean {
        val isOshoSrc = inferSourceTypeFromSlug(s.slug, s.sourceType) == ContentSource.OSHO_WORLD
        val classified = OshoGenreClassifier.classify(
            title = s.title,
            description = s.language,
            tags = s.tags,
            isOshoSource = isOshoSrc
        )
        if (selectedHomeGenre == "all") {
            return !isGenreMuted(
                primaryGenreId = s.primaryGenreId.ifBlank { classified.primaryL2Id },
                subGenres = s.subGenres + classified.orderedSubGenres,
                parentL1Id = classified.primaryL1Id
            )
        }
        val normSelected = OshoGenreTaxonomy.normalizeGenreId(selectedHomeGenre)
        if (s.primaryGenreId == normSelected || s.primaryGenreId == selectedHomeGenre) return true
        if (s.subGenres.any { it == normSelected || it == selectedHomeGenre }) return true
        return classified.primaryL2Id == normSelected ||
            classified.primaryL1Id == normSelected ||
            normSelected in classified.orderedSubGenres
    }

    fun matchesHomeGenreEpisode(ep: DiscourseEpisode): Boolean {
        val classified = OshoGenreClassifier.classify(
            title = ep.title,
            description = "${ep.seriesTitle} ${ep.description}",
            tags = ep.tags,
            youtubeCategory = ep.youtubeCategory,
            isOshoSource = ep.sourceType == ContentSource.OSHO_WORLD && !ep.slug.startsWith("yt")
        )
        if (selectedHomeGenre == "all") {
            return !isGenreMuted(
                primaryGenreId = ep.primaryGenreId.ifBlank { classified.primaryL2Id },
                subGenres = ep.subGenres + classified.orderedSubGenres,
                parentL1Id = classified.primaryL1Id
            )
        }
        val normSelected = OshoGenreTaxonomy.normalizeGenreId(selectedHomeGenre)
        if (ep.primaryGenreId == normSelected || ep.primaryGenreId == selectedHomeGenre) return true
        if (ep.subGenres.any { it == normSelected || it == selectedHomeGenre }) return true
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

    val completedBookSlugs = remember(continueListening) {
        continueListening
            .filter { p -> p.isCompleted || (p.durationMs > 0L && p.positionMs >= (p.durationMs * 0.88).toLong()) }
            .flatMap { p ->
                listOfNotNull(
                    p.seriesSlug,
                    DisplayMetaFormatter.canonicalBookKey(p.seriesTitle, p.seriesSlug).takeIf { it.isNotBlank() }
                )
            }
            .toSet()
    }

    var cleanAudiobookPool by remember { mutableStateOf<List<DiscourseSeries>>(emptyList()) }
    LaunchedEffect(
        recommendations.audiobookPicks,
        recommendations.hindiAudiobooks,
        recommendations.englishAudiobooks,
        dislikedKeys,
        mutedGenreIds,
        completedBookSlugs,
        langFilter,
        selectedHomeGenre
    ) {
        val computed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val baseClean = (recommendations.audiobookPicks + recommendations.hindiAudiobooks + recommendations.englishAudiobooks)
                .sortedByDescending { if (isTruePortraitBookCover(it)) 2 else if (!it.imageUrl.isNullOrBlank()) 1 else 0 }
                .distinctBy { com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug) }
                .filter { b ->
                    val role = YouTubeSpokenClient.channelRoleForHandle(b.channelId ?: b.slug)
                    val dislikedCreator = !b.channelId.isNullOrBlank() && "ytch:${b.channelId}" in dislikedKeys
                    !dislikedKeys.contains(b.slug) &&
                        !dislikedCreator &&
                        matchesLangSeries(b) &&
                        matchesHomeGenreSeries(b) &&
                        SpokenContentPurityGate.isStrictAudiobookSeries(b, role)
                }
            val uncompleted = baseClean.filterNot { b ->
                b.slug in completedBookSlugs ||
                    DisplayMetaFormatter.canonicalBookKey(b.title, b.slug) in completedBookSlugs
            }
            val filtered = uncompleted.ifEmpty { baseClean }
            filtered.filter { !it.imageUrl.isNullOrBlank() } + filtered.filter { it.imageUrl.isNullOrBlank() }
        }
        cleanAudiobookPool = computed
    }
    val hasOshoEngagement = remember(continueListening, savedSeries, tasteSummary) {
        continueListening.any { inferSourceTypeFromSlug(it.seriesSlug) == ContentSource.OSHO_WORLD && it.positionMs >= 120_000L } ||
            savedSeries.any { inferSourceTypeFromSlug(it.seriesSlug) == ContentSource.OSHO_WORLD } ||
            tasteSummary.topThemes.any { it == "meditation_zen" || it == "advaita_vedanta" || it == "buddha_dharma" }
    }

    val liveChannelPicks = remember(recommendations.channelPicks, followedChannels, followedChannelIds, langFilter) {
        val curatedByKey = HashMap<String, com.oshostream.app.data.remote.CuratedSpokenChannel>().apply {
            YouTubeSpokenClient.CURATED_CHANNELS.forEach { ch ->
                put(ch.channelHandleOrId.lowercase(), ch)
                if (ch.channelId.isNotBlank()) put(ch.channelId.lowercase(), ch)
            }
        }
        val map = LinkedHashMap<String, DiscourseSeries>()
        followedChannels.forEach { fc ->
            val role = YouTubeSpokenClient.channelRoleForHandle(fc.channelId)
            if (role == com.oshostream.app.data.local.ChannelRole.AUDIOBOOK ||
                role == com.oshostream.app.data.local.ChannelRole.DISCOURSE
            ) return@forEach
            val cKey = YouTubeSpokenClient.canonicalChannelKey(fc.channelId, fc.channelName)
            val existing = recommendations.channelPicks.firstOrNull {
                YouTubeSpokenClient.canonicalChannelKey(it.channelId ?: it.slug.removePrefix("ytch:"), it.title) == cKey
            }
            val cur = curatedByKey[fc.channelId.lowercase()]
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
                map[cKey] = candidate
            }
        }
        recommendations.channelPicks.forEach { ch ->
            val chId = ch.channelId ?: ch.slug.removePrefix("ytch:")
            val cKey = YouTubeSpokenClient.canonicalChannelKey(chId, ch.title)
            val role = YouTubeSpokenClient.channelRoleForHandle(chId)
            if (!map.containsKey(cKey) &&
                matchesLangSeries(ch) &&
                SpokenContentPurityGate.isStrictPodcastChannel(ch, role)
            ) {
                map[cKey] = ch
            }
        }
        map.values.toList()
    }

    val feedProgressGuard = if (feedSort == "unplayed") progressByEpisode else null
    var combinedFeedEntries by remember { mutableStateOf<List<HomeFeedEntry>>(emptyList()) }
    LaunchedEffect(
        recommendations, fullCatalogSource, liveChannelPicks, channelFeedItems, cleanAudiobookPool, formatFilter, langFilter,
        selectedHomeGenre, genreExploreSeries, genreExploreEpisodes, feedSort,
        showAllCatalogRows, feedProgressGuard
    ) {
        val computed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val raw = mutableListOf<HomeFeedEntry>()
            val usedS = HashSet<String>()
            val usedE = HashSet<String>()

            val feedFromDb = if (formatFilter == "channels" || formatFilter == "all") {
                channelFeedItems.map { it.toDiscourseEpisode() }
            } else emptyList()

            val genreEpInject = if (selectedHomeGenre != "all") genreExploreEpisodes else emptyList()
            val genreSeriesInject = if (selectedHomeGenre != "all") genreExploreSeries else emptyList()

            val eps = (genreEpInject + feedFromDb + recommendations.personalYouTubeFeed + recommendations.trendingPodcasts + recommendations.channelEpisodes + recommendations.youtubeDiscourses + recommendations.standoutOshoEpisodes)
                .distinctBy { it.slug }
                .filter {
                    it.slug !in usedE &&
                        matchesFormatSource(it.sourceType, it.seriesSlug) &&
                        matchesLangEpisode(it) &&
                        matchesHomeGenreEpisode(it) &&
                        SpokenContentPurityGate.evaluateEpisode(it, isAudiobookContext = formatFilter == "books").isClean
                }
            val seriesSourcePool = when (formatFilter) {
                "channels" -> recommendations.ytmPodcastShows + recommendations.discoveredShows + liveChannelPicks + genreSeriesInject
                "books" -> (cleanAudiobookPool + recommendations.audiobookPlaylists + genreSeriesInject)
                "osho" -> (recommendations.quickListens + fullCatalogSource + genreSeriesInject)
                else -> (genreSeriesInject + recommendations.ytmPodcastShows + cleanAudiobookPool + liveChannelPicks + recommendations.discoveredShows + recommendations.quickListens + fullCatalogSource)
            }
            val quickAndCatalog = seriesSourcePool
                .distinctBy { s ->
                    val isBookItem = formatFilter == "books" || s.slug.startsWith("yts:")
                    if (isBookItem) com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(s.title, s.slug)
                    else s.slug
                }
                .filter {
                    val src = inferSourceTypeFromSlug(it.slug, it.sourceType)
                    it.slug !in usedS &&
                        matchesFormatSource(src, it.slug) &&
                        matchesLangSeries(it) &&
                        matchesHomeGenreSeries(it) &&
                        SpokenContentPurityGate.evaluateSeries(it, isAudiobookContext = formatFilter == "books" || it.slug.startsWith("yts:")).isClean
                }
                .sortedByDescending { if (!it.imageUrl.isNullOrBlank()) 1 else 0 }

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
        combinedFeedEntries = computed
    }

    fun isHeroEligibleEpisode(ep: DiscourseEpisode): Boolean {
        if (ep.sourceType == ContentSource.OSHO_WORLD || ep.slug.startsWith("rss:") || ep.seriesSlug.startsWith("rss:")) {
            return true
        }
        val chId = ep.seriesSlug.removePrefix("ytch:").ifBlank { ep.language }
        val isMixedNews = SpokenContentPurityGate.isMixedNewsOutlet(chId)
        val isTier0 = !isMixedNews && (followedChannelIds.contains(chId) || YouTubeSpokenClient.isCuratedHandle(chId))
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
        val isVerifiedDur = !ep.slug.startsWith("ytv:") || ep.durationMs == 0L || ep.durationMs >= 900_000L
        return ev.isClean && isVerifiedDur && (isTier0 || (ev.isHeroEligible && (ep.durationMs == 0L || ep.durationMs >= 1_080_000L)))
    }

    val watchedOrStartedEpisodeSlugs = remember(continueListening, progressByEpisode, activeEpisodeSlug) {
        buildSet {
            activeEpisodeSlug?.takeIf { it.isNotBlank() }?.let { add(it) }
            continueListening.forEach { p ->
                if (p.isCompleted || p.positionMs >= 15_000L || (p.durationMs > 0L && p.positionMs.toFloat() / p.durationMs >= 0.05f)) {
                    add(p.episodeSlug)
                }
            }
            progressByEpisode.forEach { (slug, p) ->
                if (p.isCompleted || p.positionMs >= 15_000L || (p.durationMs > 0L && p.positionMs.toFloat() / p.durationMs >= 0.05f)) {
                    add(slug)
                }
            }
        }
    }

    val heroRankCtx = remember(
        recommendations.timeBucket,
        recommendations.attentionMedianMs,
        recommendations.hindiRatio,
        recommendations.preferredThemes,
        recommendations.bouncedCreatorKeys,
        recommendations.fatiguedHeroSlugs,
        recommendations.recentHeroSlugs,
        recommendations.windowEpoch12h,
        recommendations.watchVsListenRatio,
        recommendations.creatorBanditAlphaBeta,
        followedChannelIds,
        watchedOrStartedEpisodeSlugs,
        listenLaterSlugs,
        dislikedKeys
    ) {
        HeroRankingContext(
            timeBucket = recommendations.timeBucket,
            attentionMedianMs = recommendations.attentionMedianMs,
            hindiRatio = recommendations.hindiRatio,
            preferredThemes = recommendations.preferredThemes,
            followedChannelIds = followedChannelIds,
            watchedOrStartedSlugs = watchedOrStartedEpisodeSlugs,
            listenLaterSlugs = listenLaterSlugs,
            dislikedKeys = dislikedKeys,
            bouncedCreatorKeys = recommendations.bouncedCreatorKeys,
            fatiguedHeroSlugs = recommendations.fatiguedHeroSlugs,
            recentHeroSlugs = recommendations.recentHeroSlugs,
            windowEpoch12h = recommendations.windowEpoch12h,
            watchVsListenRatio = recommendations.watchVsListenRatio,
            creatorBanditAlphaBeta = recommendations.creatorBanditAlphaBeta
        )
    }

    val heroPick = remember(recommendations, formatFilter, langFilter, dislikedKeys, cleanAudiobookPool, selectedHomeGenre, heroRankCtx) {
        val podcastEpPool = (recommendations.trendingPodcasts + recommendations.channelEpisodes)
            .filter { ep ->
                val role = YouTubeSpokenClient.channelRoleForHandle(ep.creatorHandle.ifBlank { ep.seriesSlug })
                !dislikedKeys.contains(ep.slug) &&
                    ep.slug !in watchedOrStartedEpisodeSlugs &&
                    ep.slug !in listenLaterSlugs &&
                    matchesLangEpisode(ep) &&
                    matchesHomeGenreEpisode(ep) &&
                    SpokenContentPurityGate.isStrictPodcastEpisode(ep, role) &&
                    isHeroEligibleEpisode(ep)
            }
            .distinctBy { it.slug }
        val rankedPodcastHero = HomeScoringRanker.pickFeaturedTodayEpisode(podcastEpPool, heroRankCtx)

        fun featuredPodcastReason(ep: DiscourseEpisode): String {
            val freshness = SpokenContentPurityGate.formatRelativeFreshness(ep.publishedDate)
            return when {
                ep.surgeRatio >= 1.6f || ep.velocityScore >= 0.72 -> "Trending today"
                freshness != null && (freshness == "Today" || freshness == "Yesterday" || freshness.endsWith("d ago")) -> "New · $freshness"
                ep.durationMs >= 3_600_000L -> "Deep conversation"
                else -> "For your focus"
            }
        }

        val ytDiscoursePool = recommendations.youtubeDiscourses
            .filter { ep ->
                !dislikedKeys.contains(ep.slug) &&
                    ep.slug !in watchedOrStartedEpisodeSlugs &&
                    ep.slug !in listenLaterSlugs &&
                    matchesLangEpisode(ep) &&
                    matchesHomeGenreEpisode(ep) &&
                    SpokenContentPurityGate.isCleanDiscourseEpisode(
                        ep,
                        YouTubeSpokenClient.channelRoleForHandle(ep.creatorHandle.ifBlank { ep.seriesSlug })
                    )
            }
        when (formatFilter) {
            "books" -> cleanAudiobookPool
                .filter { !it.imageUrl.isNullOrBlank() }
                .maxByOrNull { HomeScoringRanker.computeBookRankScore(it, heroRankCtx) }
                ?.let { SpotlightEntry.SeriesEntry(it) }
            "osho" -> recommendations.previewCards.firstOrNull {
                matchesLangEpisode(it.episode) && it.episode.slug !in watchedOrStartedEpisodeSlugs && it.episode.slug !in listenLaterSlugs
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
            "channels" -> rankedPodcastHero?.let { ep ->
                SpotlightEntry.PreviewEntry(
                    LecturePreviewCard(
                        episode = ep,
                        synopsis = ep.recommendationReason.ifBlank { ep.seriesTitle },
                        previewStartMs = 0L,
                        reasonTag = featuredPodcastReason(ep)
                    )
                )
            }
            else -> rankedPodcastHero?.let { ep ->
                SpotlightEntry.PreviewEntry(
                    LecturePreviewCard(
                        episode = ep,
                        synopsis = ep.recommendationReason.ifBlank { ep.seriesTitle },
                        previewStartMs = 0L,
                        reasonTag = featuredPodcastReason(ep)
                    )
                )
            } ?: recommendations.previewCards.firstOrNull {
                it.episode.slug !in watchedOrStartedEpisodeSlugs && it.episode.slug !in listenLaterSlugs
            }?.let { SpotlightEntry.PreviewEntry(it) }
        }
    }

    val spotlightEpisodes = remember(recommendations, channelFeedItems, formatFilter, langFilter, selectedHomeGenre, genreExploreEpisodes, dislikedKeys, followedChannelIds, watchedOrStartedEpisodeSlugs) {
        val feedEps = if (formatFilter == "channels" || formatFilter == "all") {
            channelFeedItems.map { it.toDiscourseEpisode() }
        } else emptyList()
        val pool = (if (selectedHomeGenre != "all") genreExploreEpisodes else emptyList()) +
            recommendations.trendingPodcasts + feedEps + recommendations.standoutOshoEpisodes
        pool.distinctBy { it.slug }
            .filter {
                !dislikedKeys.contains(it.slug) &&
                    it.slug !in watchedOrStartedEpisodeSlugs &&
                    !it.imageUrl.isNullOrBlank() &&
                    matchesFormatSource(resolveEpisodeFrameSource(it), it.seriesSlug) &&
                    matchesLangEpisode(it) &&
                    matchesHomeGenreEpisode(it) &&
                    isHeroEligibleEpisode(it)
            }
            .take(4)
    }

    val listState = rememberLazyListState()
    var userHasScrolledHome by rememberSaveable {
        mutableStateOf(listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)
    }
    var didInitialTopAnchor by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        if (didInitialTopAnchor) return@LaunchedEffect
        val deadlineJob = launch {
            kotlinx.coroutines.delay(550L)
            didInitialTopAnchor = true
        }
        snapshotFlow {
            Triple(
                listState.isScrollInProgress,
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset
            )
        }.collect { (inProgress, index, offset) ->
            if (didInitialTopAnchor) return@collect
            if (inProgress) {
                userHasScrolledHome = index > 0 || offset > 0
                didInitialTopAnchor = true
            } else if (!userHasScrolledHome && (index > 0 || offset > 0)) {
                didInitialTopAnchor = true
                runCatching { listState.scrollToItem(0, 0) }
            }
        }
        deadlineJob.cancel()
    }
    LaunchedEffect(recommendations, cleanAudiobookPool) {
        val urls280 = buildList {
            cleanAudiobookPool.take(10).forEach { add(it.imageUrl) }
            recommendations.trendingPodcasts.take(10).forEach { add(it.imageUrl) }
            recommendations.exploreAdjacentItems.take(8).forEach { add(it.imageUrl) }
        }
        ThumbnailPrefetcher.prefetch(context, urls280, targetSizePx = 280, maxCount = 24)
    }
    LaunchedEffect(scrollToTopTick) {
        if (scrollToTopTick > 0) {
            userHasScrolledHome = false
            runCatching { listState.animateScrollToItem(0) }
        }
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
    LaunchedEffect(listState, combinedFeedEntries.size, recommendations.trendingPodcasts.size, recommendations.standoutOshoEpisodes.size, recommendations.hasMoreFeed, isLoadingMoreFeed) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible to info.totalItemsCount
        }.collect { (lastVisible, totalCount) ->
            if (totalCount > 2 && lastVisible >= totalCount - 5 && recommendations.hasMoreFeed && !isLoadingMoreFeed && !isLoading) {
                onLoadMoreFeed()
            }
        }
    }

    val windowMetrics = rememberCadenceWindowMetrics()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OshoColors.CanvasObsidian)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .cadenceBoundedWidth(windowMetrics.contentMaxWidth)
                .fillMaxHeight()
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
                            val needLangReset = langFilter != "all"
                            langFilter = "all"
                            formatFilter = "all"
                            if (selectedPodcastCategory != null) onSelectPodcastCategory(null)
                            userHasScrolledHome = false
                            coroutineScope.launch { runCatching { listState.scrollToItem(0, 0) } }
                            onSelectHomeGenre("all")
                            if (needLangReset) onSelectLanguage("all")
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
                            val nextFormat = if (formatFilter == key) "all" else key
                            formatFilter = nextFormat
                            if (nextFormat != "channels" && selectedPodcastCategory != null) {
                                onSelectPodcastCategory(null)
                            }
                            userHasScrolledHome = false
                            coroutineScope.launch { runCatching { listState.scrollToItem(0, 0) } }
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
        if (formatFilter == "channels" && recommendations.podcastCategories.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = screenMargin, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "ytm_cat_all") {
                    val allSelected = selectedPodcastCategory == null
                    Surface(
                        color = if (allSelected) OshoColors.TextPrimary else OshoColors.SurfaceCardL1,
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(
                            0.6.dp,
                            if (allSelected) OshoColors.TextPrimary else OshoColors.DividerHairline
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                onSelectPodcastCategory(null)
                                coroutineScope.launch { runCatching { listState.scrollToItem(0, 0) } }
                            }
                    ) {
                        Text(
                            text = "All",
                            color = if (allSelected) OshoColors.CanvasObsidian else OshoColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
                items(recommendations.podcastCategories.take(12), key = { "ytm_cat_${it.id}" }) { cat ->
                    val isSelected = selectedPodcastCategory?.id == cat.id
                    Surface(
                        color = if (isSelected) OshoColors.TextPrimary else OshoColors.SurfaceCardL1,
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(
                            0.6.dp,
                            if (isSelected) OshoColors.TextPrimary else OshoColors.DividerHairline
                        ),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                val target = if (isSelected) null else cat
                                onSelectPodcastCategory(target)
                                coroutineScope.launch { runCatching { listState.scrollToItem(0, 0) } }
                            }
                    ) {
                        Text(
                            text = cat.label,
                            color = if (isSelected) OshoColors.CanvasObsidian else OshoColors.TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            if (isLoadingPodcastCategory && selectedPodcastCategory != null) {
                Text(
                    text = "Loading ${selectedPodcastCategory.label} podcasts...",
                    color = OshoColors.TextTertiary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = screenMargin, vertical = 2.dp)
                )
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
        Box(modifier = Modifier.weight(1f)) {
                val journalContinue = remember(continueListening, formatFilter, activeEpisodeSlug, activeSeriesSlug, isPlayerPlaying) {
                    continueListening
                        .filter {
                            !it.isCompleted &&
                                it.episodeSlug != activeEpisodeSlug &&
                                it.positionMs >= 60_000L &&
                                (it.durationMs <= 0L || it.positionMs.toFloat() / it.durationMs < 0.90f)
                        }
                        .filter {
                            val sourceSlug = it.seriesSlug.ifBlank { it.episodeSlug }
                            val sourceType = inferSourceTypeFromSlug(sourceSlug)
                            matchesFormatSource(sourceType, sourceSlug) || matchesFormatSource(sourceType, it.episodeSlug)
                        }
                        .sortedByDescending { it.lastPlayedAt }
                        .distinctBy { it.seriesSlug.ifBlank { it.episodeSlug } }
                        .take(2)
                }
                val journalListenLaterEpisodes = remember(listenLaterTracks, watchedOrStartedEpisodeSlugs, journalContinue, formatFilter, selectedHomeGenre) {
                    if (formatFilter != "all" || selectedHomeGenre != "all") emptyList()
                    else {
                        val continuedIds = journalContinue.flatMap { p ->
                            listOfNotNull(
                                p.episodeSlug.takeIf { it.isNotBlank() },
                                p.episodeSlug.substringAfterLast(':').takeIf { it.isNotBlank() },
                                com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(p.episodeTitle).takeIf { it.isNotBlank() }
                            )
                        }.toSet()
                        val watchedIds = watchedOrStartedEpisodeSlugs.flatMap { slug ->
                            listOfNotNull(slug, slug.substringAfterLast(':').takeIf { it.isNotBlank() })
                        }.toSet()
                        listenLaterTracks
                            .filter { track ->
                                val rawId = track.episodeSlug.substringAfterLast(':')
                                val titleKey = com.oshostream.app.ui.util.SearchAndHomePolicies.normalizeHomeDedupKey(track.episodeTitle)
                                track.episodeSlug !in watchedIds &&
                                    rawId !in watchedIds &&
                                    track.episodeSlug !in continuedIds &&
                                    rawId !in continuedIds &&
                                    (titleKey.isBlank() || titleKey !in continuedIds)
                            }
                            .take(3)
                            .map { it.toDiscourseEpisode() }
                    }
                }
                val continueSeriesSlugs = remember(journalContinue) {
                    journalContinue.map { it.seriesSlug }.filter { it.isNotBlank() }.toSet()
                }
                val journalHeroPick = remember(
                    heroPick,
                    journalContinue,
                    watchedOrStartedEpisodeSlugs,
                    spotlightEpisodes,
                    recommendations.bestOshoCollections,
                    cleanAudiobookPool,
                    liveChannelPicks,
                    formatFilter
                ) {
                    fun SpotlightEntry.isAlreadyContinued(): Boolean = when (this) {
                        is SpotlightEntry.PreviewEntry -> card.episode.slug in watchedOrStartedEpisodeSlugs || journalContinue.any {
                            it.episodeSlug == card.episode.slug || it.seriesSlug == card.episode.seriesSlug
                        }
                        is SpotlightEntry.SeriesEntry -> journalContinue.any { it.seriesSlug == series.slug }
                        is SpotlightEntry.MixEntry -> true
                    }

                    fun SpotlightEntry.hasVisualArtwork(): Boolean = when (this) {
                        is SpotlightEntry.PreviewEntry -> !card.episode.imageUrl.isNullOrBlank()
                        is SpotlightEntry.SeriesEntry -> !series.imageUrl.isNullOrBlank()
                        is SpotlightEntry.MixEntry -> !mix.imageUrl.isNullOrBlank() || mix.seriesList.any { !it.imageUrl.isNullOrBlank() }
                    }

                    heroPick?.takeUnless { it.isAlreadyContinued() || !it.hasVisualArtwork() }
                        ?: spotlightEpisodes.firstOrNull { episode ->
                            !episode.imageUrl.isNullOrBlank() &&
                                episode.slug !in watchedOrStartedEpisodeSlugs &&
                                journalContinue.none {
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
                val journalUpdates = remember(channelFeedItems, formatFilter, journalHeroEpisode?.slug, watchedOrStartedEpisodeSlugs) {
                    if (formatFilter != "all" && formatFilter != "channels") emptyList()
                    else channelFeedItems
                        .filter { item ->
                            val ep = item.toDiscourseEpisode()
                            val role = YouTubeSpokenClient.channelRoleForHandle(item.channelId)
                            ep.slug !in watchedOrStartedEpisodeSlugs &&
                                (ep.durationMs == 0L || ep.durationMs >= 360_000L) &&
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
                        .let { sortedFeed ->
                            val limit = if (formatFilter == "channels") 6 else 4
                            val perChannelCap = HashMap<String, Int>()
                            val diverse = ArrayList<com.oshostream.app.data.local.ChannelFeedItemEntity>(limit)
                            val overflow = ArrayList<com.oshostream.app.data.local.ChannelFeedItemEntity>()
                            for (row in sortedFeed) {
                                val chKey = row.channelId.ifBlank { row.channelName }
                                val cnt = perChannelCap[chKey] ?: 0
                                if (cnt < 1) {
                                    perChannelCap[chKey] = cnt + 1
                                    diverse += row
                                    if (diverse.size >= limit) break
                                } else {
                                    overflow += row
                                }
                            }
                            if (diverse.size < limit) {
                                for (row in overflow) {
                                    if (diverse.size >= limit) break
                                    val chKey = row.channelId.ifBlank { row.channelName }
                                    val cnt = perChannelCap[chKey] ?: 0
                                    if (cnt < 2) {
                                        perChannelCap[chKey] = cnt + 1
                                        diverse += row
                                    }
                                }
                            }
                            (diverse + sortedFeed).distinctBy { it.videoId }.take(limit)
                        }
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
                                val isFollowedSeriesEp = savedSlugs.contains(ep.seriesSlug)
                                val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                                val role = YouTubeSpokenClient.channelRoleForHandle(cid)
                                !dislikedKeys.contains(ep.slug) &&
                                    !dislikedKeys.contains(ep.seriesSlug) &&
                                    ep.slug !in continued &&
                                    ep.slug !in watchedOrStartedEpisodeSlugs &&
                                    (ep.durationMs == 0L || ep.durationMs >= 360_000L) &&
                                    (isFollowedSeriesEp || SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)) &&
                                    (isFollowedSeriesEp || matchesLangEpisode(ep)) &&
                                    (isFollowedSeriesEp || matchesHomeGenreEpisode(ep))
                            }
                        rawDrops
                            .sortedWith(
                                compareByDescending<DiscourseEpisode> {
                                    savedSlugs.contains(it.seriesSlug)
                                }.thenByDescending {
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
                        (recommendations.youtubeDiscourses + recommendations.standoutOshoEpisodes)
                            .distinctBy { it.slug }
                            .filter { ep ->
                                val role = YouTubeSpokenClient.channelRoleForHandle(ep.creatorHandle.ifBlank { ep.seriesSlug })
                                !dislikedKeys.contains(ep.slug) &&
                                    ep.slug !in continued &&
                                    ep.slug !in watchedOrStartedEpisodeSlugs &&
                                    ep.slug != journalHeroEpisode?.slug &&
                                    (SpokenContentPurityGate.isCleanDiscourseEpisode(ep, role) ||
                                        inferSourceTypeFromSlug(ep.slug, ep.sourceType) == ContentSource.OSHO_WORLD) &&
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
                val bookShelves = remember(
                    cleanAudiobookPool,
                    recommendations.hindiAudiobooks,
                    recommendations.englishAudiobooks,
                    recommendations.audiobookPlaylists,
                    continueSeriesSlugs,
                    journalHeroSeries?.slug,
                    journalHeroSeries?.title,
                    formatFilter,
                    langFilter,
                    selectedHomeGenre,
                    dislikedKeys,
                    heroRankCtx
                ) {
                    if (formatFilter != "all" && formatFilter != "books") {
                        listOf(emptyList<DiscourseSeries>(), emptyList(), emptyList(), emptyList())
                    } else {
                        fun bookKey(s: DiscourseSeries): String =
                            com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(s.title, s.slug)
                        fun isHindiBook(s: DiscourseSeries): Boolean =
                            s.language.contains("hindi", true) ||
                                s.slug.startsWith("yts:hindi:") ||
                                s.title.any { c -> c in '\u0900'..'\u097F' }

                        val heroKeys = buildSet {
                            journalHeroSeries?.let { add(bookKey(it)) }
                        }
                        val tasteCandidates = cleanAudiobookPool
                            .filter {
                                it.slug !in continueSeriesSlugs &&
                                    bookKey(it) !in heroKeys &&
                                    matchesHomeGenreSeries(it)
                            }
                            .distinctBy(::bookKey)
                            .sortedByDescending { HomeScoringRanker.computeBookRankScore(it, heroRankCtx) }
                        val tastePortrait = tasteCandidates.filter(::isTruePortraitBookCover)
                        val pickedForTaste = (if (tastePortrait.size >= 4) tastePortrait else tasteCandidates)
                            .take(if (formatFilter == "books") 12 else 8)

                        if (formatFilter != "books") {
                            listOf(pickedForTaste, emptyList(), emptyList(), emptyList())
                        } else {
                            val claimed = HashSet<String>(heroKeys).apply {
                                pickedForTaste.forEach { add(bookKey(it)) }
                            }
                            val overflowLandscapeBooks = mutableListOf<DiscourseSeries>()

                            fun buildLangBooks(wantsHindi: Boolean, primaryPool: List<DiscourseSeries>): List<DiscourseSeries> {
                                val langAll = (primaryPool + cleanAudiobookPool)
                                    .sortedByDescending { if (isTruePortraitBookCover(it)) 2 else if (!it.imageUrl.isNullOrBlank()) 1 else 0 }
                                    .distinctBy(::bookKey)
                                    .filter {
                                        isHindiBook(it) == wantsHindi &&
                                            !dislikedKeys.contains(it.slug) &&
                                            matchesHomeGenreSeries(it) &&
                                            SpokenContentPurityGate.isStrictAudiobookSeries(
                                                it,
                                                YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug)
                                            )
                                    }
                                    .sortedByDescending { HomeScoringRanker.computeBookRankScore(it, heroRankCtx) }
                                val disjoint = langAll.filter { bookKey(it) !in claimed }
                                val effective = if (disjoint.size >= 2) disjoint else langAll.filter { bookKey(it) !in heroKeys }
                                val portrait = effective.filter(::isTruePortraitBookCover)
                                val landscape = effective.filterNot(::isTruePortraitBookCover)
                                return if (portrait.size >= 4) {
                                    overflowLandscapeBooks.addAll(landscape)
                                    portrait.take(16)
                                } else {
                                    (portrait + landscape).take(16)
                                }
                            }

                            val hindiRow = if (langFilter != "english") buildLangBooks(true, recommendations.hindiAudiobooks) else emptyList()
                            hindiRow.forEach { claimed.add(bookKey(it)) }

                            val englishRow = if (langFilter != "hindi") buildLangBooks(false, recommendations.englishAudiobooks) else emptyList()
                            englishRow.forEach { claimed.add(bookKey(it)) }

                            val seriesRow = (
                                recommendations.audiobookPlaylists +
                                    overflowLandscapeBooks +
                                    cleanAudiobookPool.filter { it.episodeCount >= 2 || !isTruePortraitBookCover(it) }
                                )
                                .distinctBy(::bookKey)
                                .filter {
                                    bookKey(it) !in claimed &&
                                        !dislikedKeys.contains(it.slug) &&
                                        matchesLangSeries(it) &&
                                        matchesHomeGenreSeries(it) &&
                                        SpokenContentPurityGate.isStrictAudiobookSeries(
                                            it,
                                            YouTubeSpokenClient.channelRoleForHandle(it.channelId ?: it.slug)
                                        )
                                }
                                .take(16)
                            listOf(pickedForTaste, hindiRow, englishRow, seriesRow)
                        }
                    }
                }
                val journalBooks = bookShelves[0]
                val journalHindiBooks = bookShelves[1]
                val journalEnglishBooks = bookShelves[2]
                val journalBookPlaylists = bookShelves[3]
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
                    recommendations.personalYouTubeFeed,
                    recommendations.trendingPodcasts,
                    recommendations.channelEpisodes,
                    recommendations.youtubeDiscourses,
                    formatFilter,
                    langFilter,
                    selectedHomeGenre,
                    journalHeroEpisode?.slug,
                    journalUpdateSlugs,
                    watchedOrStartedEpisodeSlugs
                ) {
                    if (formatFilter != "all" && formatFilter != "channels") emptyList()
                    else {
                        val personalOrFeed = recommendations.personalYouTubeFeed
                        val videoBase = (personalOrFeed + spotlightEpisodes + recommendations.trendingPodcasts + recommendations.channelEpisodes + recommendations.youtubeDiscourses)
                            .distinctBy { it.slug }
                            .filter { ep ->
                                val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                                val role = YouTubeSpokenClient.channelRoleForHandle(cid)
                                isLandscapeVideoMedia(resolveEpisodeFrameSource(ep), ep.slug, ep.imageUrl) &&
                                    (ep.durationMs == 0L || ep.durationMs >= 480_000L) &&
                                    !ep.title.contains("#short", ignoreCase = true) &&
                                    !SpokenContentPurityGate.isHardExcludedNewsOutlet(cid, ep.seriesTitle) &&
                                    !SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(ep.title, ep.description) &&
                                    ep.slug != journalHeroEpisode?.slug &&
                                    ep.slug !in journalUpdateSlugs &&
                                    ep.slug !in watchedOrStartedEpisodeSlugs &&
                                    (SpokenContentPurityGate.isStrictPodcastEpisode(ep, role) ||
                                        SpokenContentPurityGate.isCleanDiscourseEpisode(ep, role)) &&
                                    matchesLangEpisode(ep) &&
                                    matchesHomeGenreEpisode(ep)
                            }
                        val personalSlugs = personalOrFeed.map { it.slug }.toHashSet()
                        val sortedBase = videoBase.sortedWith(
                            compareByDescending<DiscourseEpisode> { it.slug in personalSlugs }
                                .thenByDescending { it.durationMs >= 480_000L }
                                .thenByDescending { HomeScoringRanker.computeWatchAndListenScore(it, heroRankCtx) }
                        )
                        // Enforce max 1 video per creator on the Home rail so varied channels surface cleanly
                        val usedCreators = HashSet<String>()
                        val diversePrimary = sortedBase.filter { ep ->
                            val ck = (ep.creatorHandle.ifBlank { ep.seriesTitle }.ifBlank { ep.seriesSlug }).lowercase()
                            usedCreators.add(ck)
                        }
                        val targetCount = if (formatFilter == "channels") 8 else 6
                        (diversePrimary + sortedBase).distinctBy { it.slug }.take(targetCount)
                    }
                }
                val journalPaceEpisodes = remember(
                    combinedFeedEntries,
                    recommendations.trendingPodcasts,
                    recommendations.channelEpisodes,
                    recommendations.standoutOshoEpisodes,
                    spotlightEpisodes,
                    heroRankCtx,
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
                                val isFollowedSeriesEp = savedSlugs.contains(ep.seriesSlug)
                                val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                                val role = YouTubeSpokenClient.channelRoleForHandle(cid)
                                val isHardBlockedTvOrNews = SpokenContentPurityGate.isHardExcludedNewsOutlet(cid, ep.seriesTitle) ||
                                    SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(ep.title, ep.description)
                                val domainOk = when {
                                    isHardBlockedTvOrNews -> false
                                    isFollowedSeriesEp -> true
                                    formatFilter == "channels" -> SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)
                                    else -> SpokenContentPurityGate.evaluateEpisode(ep, isAudiobookContext = false).isClean
                                }
                                val notShort = ep.durationMs == 0L || ep.durationMs >= 360_000L
                                ep.slug !in continuedEpisodes &&
                                    ep.slug !in watchedOrStartedEpisodeSlugs &&
                                    notShort &&
                                    !ep.title.contains("#short", ignoreCase = true) &&
                                    ep.slug != journalHeroEpisode?.slug &&
                                    ep.slug !in journalUpdateSlugs &&
                                    (formatFilter != "channels" || ep.slug !in journalPodcastDropSlugs || candidateEps.size > journalPodcastDropSlugs.size) &&
                                    !dislikedKeys.contains(ep.seriesSlug) &&
                                    !dislikedKeys.contains(ep.slug) &&
                                    domainOk &&
                                    (isFollowedSeriesEp || matchesLangEpisode(ep)) &&
                                    (isFollowedSeriesEp || matchesHomeGenreEpisode(ep))
                            }
                        val pacePool = when (feedSort) {
                            "short" -> filtered.filter { com.oshostream.app.ui.util.SearchAndHomePolicies.isShortRuntime(it.durationMs) }
                            "deep" -> filtered.filter { com.oshostream.app.ui.util.SearchAndHomePolicies.isDeepRuntime(it.durationMs) }
                            else -> filtered
                        }.let { basePool ->
                            val videoShelfTop = journalVideos.take(4).map { it.slug }.toSet()
                            val nonDupes = basePool.filterNot { it.slug in videoShelfTop }
                            if (nonDupes.size >= 4) nonDupes else basePool
                        }.sortedWith(
                            compareByDescending<DiscourseEpisode> { !it.imageUrl.isNullOrBlank() }
                                .thenByDescending { ep ->
                                    if (inferSourceTypeFromSlug(ep.slug, ep.sourceType) == ContentSource.OSHO_WORLD) {
                                        0.72f
                                    } else {
                                        HomeScoringRanker.computeWatchAndListenScore(ep, heroRankCtx)
                                    }
                                }
                        )
                        // Enforce max 1 per creator in initial rows and preserve balanced cross-format variety
                        val seenPaceCreators = HashSet<String>()
                        val creatorDiverse = pacePool.filter { ep ->
                            val ck = if (inferSourceTypeFromSlug(ep.slug, ep.sourceType) == ContentSource.OSHO_WORLD) {
                                ep.seriesSlug.ifBlank { ep.slug }.lowercase()
                            } else {
                                (ep.creatorHandle.ifBlank { ep.seriesTitle }.ifBlank { ep.seriesSlug }).lowercase()
                            }
                            seenPaceCreators.add(ck)
                        }
                        val primaryMix = if (feedSort == "all" && formatFilter == "all") {
                            val ytItems = creatorDiverse.filter { inferSourceTypeFromSlug(it.slug, it.sourceType) != ContentSource.OSHO_WORLD }
                            val oshoItems = creatorDiverse.filter { inferSourceTypeFromSlug(it.slug, it.sourceType) == ContentSource.OSHO_WORLD }
                            buildList {
                                val maxLen = maxOf(ytItems.size, oshoItems.size)
                                for (i in 0 until maxLen) {
                                    ytItems.getOrNull(i)?.let(::add)
                                    if (i % 2 == 0) oshoItems.getOrNull(i / 2)?.let(::add)
                                }
                            }
                        } else creatorDiverse
                        (primaryMix + pacePool).distinctBy { it.slug }.take(10)
                    }
                }
                val journalChannels = remember(liveChannelPicks, formatFilter) {
                    if (formatFilter == "channels" || formatFilter == "all") {
                        val list = liveChannelPicks
                        (list.filter { !it.imageUrl.isNullOrBlank() } + list.filter { it.imageUrl.isNullOrBlank() })
                            .take(if (formatFilter == "channels") 12 else 6)
                    } else emptyList()
                }
                val journalShows = remember(
                    recommendations.ytmPodcastShows,
                    recommendations.discoveredShows,
                    savedSlugs,
                    formatFilter,
                    langFilter,
                    selectedHomeGenre,
                    dislikedKeys
                ) {
                    if (formatFilter != "channels" && formatFilter != "all") emptyList()
                    else {
                        val filtered = (recommendations.ytmPodcastShows + recommendations.discoveredShows)
                            .distinctBy { it.slug }
                            .filter { show ->
                                val isFollowedShow = savedSlugs.contains(show.slug)
                                !dislikedKeys.contains(show.slug) &&
                                    (isFollowedShow || (matchesLangSeries(show) &&
                                        matchesHomeGenreSeries(show) &&
                                        SpokenContentPurityGate.isStrictSpokenShowPlaylist(show)))
                            }
                            .sortedByDescending { savedSlugs.contains(it.slug) }
                        val maxPerCreator = if (formatFilter == "channels") 2 else 1
                        val perCreatorCounts = HashMap<String, Int>()
                        buildList {
                            filtered.forEach { show ->
                                val key = (show.channelId?.takeIf { it.isNotBlank() }
                                    ?: show.channelName?.takeIf { it.isNotBlank() }
                                    ?: show.slug).lowercase()
                                val count = perCreatorCounts[key] ?: 0
                                if (count < maxPerCreator || savedSlugs.contains(show.slug)) {
                                    add(show)
                                    perCreatorCounts[key] = count + 1
                                }
                            }
                        }.take(if (formatFilter == "channels") 12 else 6)
                    }
                }
                val journalHasContent = journalContinue.isNotEmpty() || journalListenLaterEpisodes.isNotEmpty() ||
                    journalHeroPick != null || journalUpdates.isNotEmpty() ||
                    journalPodcastDrops.isNotEmpty() || journalYouTubeDiscourses.isNotEmpty() ||
                    journalPaceEpisodes.isNotEmpty() || journalBooks.isNotEmpty() || journalHindiBooks.isNotEmpty() ||
                    journalEnglishBooks.isNotEmpty() || journalBookPlaylists.isNotEmpty() ||
                    journalSeries.isNotEmpty() || journalPaths.isNotEmpty() || journalVideos.isNotEmpty() ||
                    journalChannels.isNotEmpty() || journalShows.isNotEmpty() || journalBridge != null

                // Strict deduplication set so the Endless Feed ("Keep exploring") ONLY shows NEW, unseen items!
                val shownTopEpisodeSlugs = remember(
                    journalContinue,
                    journalListenLaterEpisodes,
                    journalHeroEpisode?.slug,
                    journalUpdates,
                    journalPodcastDrops,
                    journalYouTubeDiscourses,
                    journalPaceEpisodes,
                    journalVideos,
                    journalBridge,
                    watchedOrStartedEpisodeSlugs
                ) {
                    buildSet {
                        addAll(watchedOrStartedEpisodeSlugs)
                        journalContinue.forEach { add(it.episodeSlug) }
                        journalListenLaterEpisodes.forEach { add(it.slug) }
                        journalHeroEpisode?.let { add(it.slug) }
                        journalUpdates.forEach { add(it.toDiscourseEpisode().slug) }
                        journalPodcastDrops.forEach { add(it.slug) }
                        journalYouTubeDiscourses.forEach { add(it.slug) }
                        journalPaceEpisodes.forEach { add(it.slug) }
                        journalVideos.forEach { add(it.slug) }
                        journalBridge?.oshoEpisode?.let { add(it.slug) }
                        journalBridge?.youtubeEpisode?.let { add(it.slug) }
                    }
                }

                val freshEndlessEpisodes = remember(
                    recommendations.trendingPodcasts,
                    recommendations.channelEpisodes,
                    recommendations.exploreAdjacentItems,
                    recommendations.standoutOshoEpisodes,
                    recommendations.youtubeDiscourses,
                    combinedFeedEntries,
                    shownTopEpisodeSlugs,
                    dislikedKeys,
                    formatFilter,
                    langFilter,
                    selectedHomeGenre
                ) {
                    // Prioritize newly paged tail discoveries + diverse unseen picks so scrolling deeper yields fresh items
                    val pagedTail = recommendations.trendingPodcasts.reversed()
                    val candidatePool = when (formatFilter) {
                        "osho" -> recommendations.standoutOshoEpisodes + recommendations.youtubeDiscourses
                        "channels" -> pagedTail + recommendations.channelEpisodes + recommendations.exploreAdjacentItems
                        "books" -> combinedFeedEntries.filterIsInstance<HomeFeedEntry.EpisodeItem>().map { it.episode }
                        else -> pagedTail + recommendations.exploreAdjacentItems + recommendations.channelEpisodes +
                            recommendations.standoutOshoEpisodes +
                            combinedFeedEntries.filterIsInstance<HomeFeedEntry.EpisodeItem>().map { it.episode }
                    }
                    val cleaned = candidatePool
                        .distinctBy { it.slug }
                        .filter { ep ->
                            val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                            val role = YouTubeSpokenClient.channelRoleForHandle(cid)
                            val notShownAbove = ep.slug !in shownTopEpisodeSlugs &&
                                !dislikedKeys.contains(ep.slug) &&
                                !dislikedKeys.contains(ep.seriesSlug)
                            val notShort = (ep.durationMs == 0L || ep.durationMs >= 360_000L) &&
                                !ep.title.contains("#short", ignoreCase = true)
                            val cleanGate = !SpokenContentPurityGate.isHardExcludedNewsOutlet(cid, ep.seriesTitle) &&
                                !SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(ep.title, ep.description) &&
                                (formatFilter != "channels" || SpokenContentPurityGate.isStrictPodcastEpisode(ep, role)) &&
                                SpokenContentPurityGate.evaluateEpisode(ep, isAudiobookContext = formatFilter == "books").isClean
                            notShownAbove &&
                                notShort &&
                                cleanGate &&
                                matchesFormatSource(ep.sourceType, ep.slug) &&
                                matchesLangEpisode(ep) &&
                                matchesHomeGenreEpisode(ep)
                        }
                    // Spread creators cleanly so back-to-back endless cards aren't from the exact same show
                    val balanced = mutableListOf<DiscourseEpisode>()
                    val overflow = mutableListOf<DiscourseEpisode>()
                    var lastCreator = ""
                    cleaned.forEach { ep ->
                        val creatorKey = (ep.creatorHandle.ifBlank { ep.seriesTitle }.ifBlank { ep.seriesSlug }).lowercase()
                        if (creatorKey.isNotBlank() && creatorKey == lastCreator) {
                            overflow.add(ep)
                        } else {
                            balanced.add(ep)
                            lastCreator = creatorKey
                        }
                    }
                    (balanced + overflow).distinctBy { it.slug }
                }

                // Fresh, unfollowed channel suggestions only for "Voices you might like"
                val freshUnfollowedChannels = remember(
                    liveChannelPicks,
                    recommendations.channelPicks,
                    followedChannelIds,
                    journalChannels,
                    dislikedKeys,
                    langFilter
                ) {
                    val topShownKeys = journalChannels.map {
                        YouTubeSpokenClient.canonicalChannelKey(it.channelId ?: it.slug.removePrefix("ytch:"), it.title)
                    }.toHashSet()
                    val pool = (recommendations.channelPicks + liveChannelPicks).distinctBy {
                        YouTubeSpokenClient.canonicalChannelKey(it.channelId ?: it.slug.removePrefix("ytch:"), it.title)
                    }
                    pool.filter { ch ->
                        val chId = ch.channelId ?: ch.slug.removePrefix("ytch:")
                        val cKey = YouTubeSpokenClient.canonicalChannelKey(chId, ch.title)
                        !followedChannelIds.contains(chId) &&
                            cKey !in topShownKeys &&
                            !dislikedKeys.contains(ch.slug) &&
                            matchesLangSeries(ch)
                    }.sortedByDescending { !it.imageUrl.isNullOrBlank() }
                }

                val freshShowsPool = remember(
                    recommendations.discoveredShows,
                    recommendations.quickListens,
                    journalShows,
                    journalSeries,
                    savedSlugs,
                    dislikedKeys,
                    langFilter,
                    selectedHomeGenre
                ) {
                    val topShowSlugs = (journalShows + journalSeries).map { it.slug }.toHashSet()
                    (recommendations.discoveredShows + recommendations.quickListens)
                        .distinctBy { it.slug }
                        .filter { s ->
                            s.slug !in topShowSlugs &&
                                !dislikedKeys.contains(s.slug) &&
                                !s.imageUrl.isNullOrBlank() &&
                                matchesLangSeries(s) &&
                                matchesHomeGenreSeries(s)
                        }
                }

                val showHomeBackToTop by remember {
                    derivedStateOf { listState.firstVisibleItemIndex >= 6 }
                }

                val pullState = rememberPullToRefreshState()
                val refreshTopClearance by animateDpAsState(
                    targetValue = if (isRefreshing) 54.dp else 12.dp,
                    animationSpec = tween(220),
                    label = "home_refresh_clearance"
                )
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefreshHome,
                    state = pullState,
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullState,
                            isRefreshing = isRefreshing,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 6.dp)
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        contentPadding = PaddingValues(top = refreshTopClearance, bottom = LocalBottomDockInset.current + 8.dp)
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
                                        val needLangReset = langFilter != "all"
                                        langFilter = "all"
                                        onSelectHomeGenre("all")
                                        if (needLangReset) onSelectLanguage("all")
                                    },
                                    modifier = Modifier.padding(horizontal = screenMargin)
                                )
                            }
                        }

                        if (journalContinue.isNotEmpty() && !hiddenHomeShelves.contains("continue")) {
                            item(key = "journal_continue", contentType = "continue_listening") {
                                Column(
                                    modifier = Modifier.padding(horizontal = screenMargin),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    HomeJournalSectionHeader(title = "Continue listening")
                                    journalContinue.forEachIndexed { idx, progress ->
                                        val isCurrent = progress.episodeSlug == activeEpisodeSlug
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
                                            badgeLabel = null,
                                            preserveArtworkAspect = true,
                                            uniformSurface = false,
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
                                        if (idx < journalContinue.lastIndex) {
                                            HorizontalDivider(color = CadenceTheme.colors.divider.copy(alpha = 0.45f))
                                        }
                                    }
                                }
                            }
                        }

                        if (journalListenLaterEpisodes.isNotEmpty() && !hiddenHomeShelves.contains("listen_later")) {
                            item(key = "journal_listen_later", contentType = "listen_later") {
                                Column(
                                    modifier = Modifier.padding(horizontal = screenMargin),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    HomeJournalSectionHeader(title = "Listen later")
                                    journalListenLaterEpisodes.forEachIndexed { idx, ep ->
                                        val isCurrent = ep.slug == activeEpisodeSlug
                                        val isPlaying = isCurrent && isPlayerPlaying
                                        OshoUnifiedMediaRow(
                                            title = ep.title,
                                            subtitle = formatHomeEpisodeMetadata(ep),
                                            imageUrl = ep.imageUrl ?: ep.channelAvatarUrl,
                                            sourceType = resolveEpisodeFrameSource(ep),
                                            isCurrent = isCurrent,
                                            isPlaying = isPlaying,
                                            preserveArtworkAspect = true,
                                            uniformSurface = false,
                                            compactRow = true,
                                            titleMaxLines = 1,
                                            artworkSlug = ep.slug,
                                            onClick = { onPlayEpisodeDirect(ep) },
                                            trailingContent = {
                                                CadenceIconButton(
                                                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = if (isPlaying) "Pause ${ep.title}" else "Play ${ep.title}",
                                                    onClick = {
                                                        if (isCurrent) onTogglePlayPause() else onPlayEpisodeDirect(ep)
                                                    }
                                                )
                                                CadenceOverflowButton(
                                                    itemTitle = ep.title,
                                                    onClick = { quickActionEpisode = ep }
                                                )
                                            }
                                        )
                                        if (idx < journalListenLaterEpisodes.lastIndex) {
                                            HorizontalDivider(color = CadenceTheme.colors.divider.copy(alpha = 0.45f))
                                        }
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

                        if (!hiddenHomeShelves.contains("hero")) journalHeroPick?.let { entry ->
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
                                val rawPub = episode?.seriesTitle?.trim().orEmpty()
                                val cleanPub = DisplayMetaFormatter.sanitizeTitle(rawPub)
                                val publisher = when {
                                    episode?.sourceType == ContentSource.OSHO_WORLD -> {
                                        val epPrefix = episode.title.lowercase().split(" ").firstOrNull { it.length >= 4 }.orEmpty()
                                        if (cleanPub.isNotBlank() && (epPrefix.isBlank() || cleanPub.lowercase().contains(epPrefix))) {
                                            "Osho · $cleanPub"
                                        } else {
                                            "Osho"
                                        }
                                    }
                                    cleanPub.isNotBlank() &&
                                        !cleanPub.equals("Videos", ignoreCase = true) &&
                                        !cleanPub.equals("Uploads", ignoreCase = true) -> cleanPub
                                    !series?.channelName.isNullOrBlank() -> series?.channelName.orEmpty()
                                    else -> "Cadence"
                                }
                                val cleanBadge = DisplayMetaFormatter.stripInternalJargon(entry.badge)
                                    .replace("Standout Middle Discourse", "Deep inquiry", ignoreCase = true)
                                    .ifBlank { if (entry.sourceType == ContentSource.OSHO_WORLD) "Today's inquiry" else "Featured today" }
                                val dateIsAlreadyBadged = heroDate.isNotBlank() && cleanBadge.contains(heroDate, ignoreCase = true)
                                val creator = listOf(heroDate.takeUnless { dateIsAlreadyBadged }.orEmpty(), publisher)
                                    .filter { it.isNotBlank() }
                                    .joinToString("  ·  ")
                                val durationFormatted = episode?.let { formatMediaDuration(it.durationText, it.durationMs) }.orEmpty()
                                val viewToken = episode?.takeIf { it.viewCount >= 1_000L }
                                    ?.let { DisplayMetaFormatter.formatViewCount(it.viewCount) }
                                    .orEmpty()
                                val metadata = episode?.let {
                                    listOf(durationFormatted, viewToken)
                                        .filter(String::isNotBlank)
                                        .joinToString("  ·  ")
                                } ?: series?.let { formatSeriesMeta(it) } ?: entry.subtitle
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    HomeJournalSectionHeader(
                                        title = when {
                                            formatFilter == "books" -> "Featured audiobook"
                                            formatFilter == "channels" -> "Featured conversation"
                                            entry.sourceType == ContentSource.OSHO_WORLD -> "Today's inquiry"
                                            else -> "Featured today"
                                        },
                                        modifier = Modifier.padding(horizontal = screenMargin)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    HomeJournalEditorialFeature(
                                        badge = cleanBadge,
                                        title = entry.title,
                                        creator = creator,
                                        metadata = metadata,
                                        imageUrl = entry.imageUrl,
                                        sourceType = entry.sourceType,
                                        slug = episode?.slug ?: series?.slug ?: entry.key,
                                        channelAvatarUrl = episode?.channelAvatarUrl ?: episode?.imageUrl,
                                        horizontalGutter = screenMargin,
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

                        if (formatFilter == "all" && !hiddenHomeShelves.contains("updates") && journalUpdates.size >= 2) {
                            item(key = "journal_updates", contentType = "followed_updates") {
                                Column(
                                    modifier = Modifier.padding(horizontal = screenMargin),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    HomeJournalSectionHeader(
                                        title = "New from voices you follow",
                                        actionLabel = "See all",
                                        onActionClick = {
                                            showWhatsNewSheet = true
                                            onMarkWhatsNewSeen()
                                        }
                                    )
                                    journalUpdates.forEachIndexed { idx, item ->
                                        val episode = item.toDiscourseEpisode()
                                        val isCurrent = episode.slug == activeEpisodeSlug
                                        val isPlaying = isCurrent && isPlayerPlaying
                                        OshoUnifiedMediaRow(
                                            title = episode.title,
                                            subtitle = listOf(
                                                item.channelName,
                                                formatSmartEpisodeDate(item.publishedLabel),
                                                formatMediaDuration(item.durationText, item.durationMs)
                                            )
                                                .filter { it.isNotBlank() }
                                                .joinToString("  ·  "),
                                            imageUrl = item.thumbnailUrl ?: item.channelAvatarUrl,
                                            sourceType = episode.sourceType,
                                            isCurrent = isCurrent,
                                            isPlaying = isPlaying,
                                            preserveArtworkAspect = true,
                                            uniformSurface = false,
                                            artworkSlug = episode.slug,
                                            badgeLabel = null,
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
                                        if (idx < journalUpdates.lastIndex) {
                                            HorizontalDivider(color = CadenceTheme.colors.divider.copy(alpha = 0.45f))
                                        }
                                    }
                                }
                            }
                        } else if (formatFilter == "all" && followedChannelIds.isEmpty() && journalChannels.isNotEmpty() && !hiddenHomeShelves.contains("updates")) {
                            item(key = "journal_updates_starter", contentType = "followed_updates_starter") {
                                Surface(
                                    color = CadenceTheme.colors.surface1,
                                    shape = CadenceTheme.shapes.card,
                                    border = BorderStroke(0.75.dp, CadenceTheme.colors.divider),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = screenMargin)
                                        .clip(CadenceTheme.shapes.card)
                                        .clickable { sectionSheetKind = "channels" }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Notifications,
                                            contentDescription = null,
                                            tint = CadenceTheme.colors.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "Follow voices to unlock fresh drops",
                                                style = CadenceTheme.typography.mediaTitle,
                                                color = CadenceTheme.colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Pick podcasters and thinkers for daily uploads here",
                                                style = CadenceTheme.typography.metadata,
                                                color = CadenceTheme.colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "Pick",
                                            style = CadenceTheme.typography.chipLabel,
                                            color = CadenceTheme.colors.accent
                                        )
                                    }
                                }
                            }
                        }

                        if ((journalPaceEpisodes.isNotEmpty() || (journalUpdates.size == 1 && formatFilter == "all")) &&
                            (formatFilter == "all" || formatFilter == "channels") &&
                            !hiddenHomeShelves.contains("pace")
                        ) {
                            item(key = "journal_pace", contentType = "pace_list") {
                                var paceExpanded by rememberSaveable(formatFilter, feedSort) { mutableStateOf(false) }
                                val hasInlineNew = journalUpdates.size == 1 && formatFilter == "all"
                                val defaultCap = if (hasInlineNew) 3 else 4
                                val shownPaceEpisodes = if (paceExpanded) {
                                    journalPaceEpisodes
                                } else {
                                    journalPaceEpisodes.take(defaultCap)
                                }
                                Column(
                                    modifier = Modifier
                                        .padding(horizontal = screenMargin)
                                        .animateContentSize(),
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
                                    if (hasInlineNew) {
                                        val singleUpdate = journalUpdates.first()
                                        val updateEp = singleUpdate.toDiscourseEpisode()
                                        val isCurUpdate = updateEp.slug == activeEpisodeSlug
                                        val isPlayingUpdate = isCurUpdate && isPlayerPlaying
                                        OshoUnifiedMediaRow(
                                            title = updateEp.title,
                                            subtitle = listOf(
                                                singleUpdate.channelName,
                                                formatSmartEpisodeDate(singleUpdate.publishedLabel),
                                                formatMediaDuration(singleUpdate.durationText, singleUpdate.durationMs)
                                            )
                                                .filter { it.isNotBlank() }
                                                .joinToString("  ·  "),
                                            imageUrl = singleUpdate.thumbnailUrl ?: singleUpdate.channelAvatarUrl,
                                            sourceType = updateEp.sourceType,
                                            isCurrent = isCurUpdate,
                                            isPlaying = isPlayingUpdate,
                                            preserveArtworkAspect = true,
                                            compactRow = true,
                                            titleMaxLines = 1,
                                            artworkSlug = updateEp.slug,
                                            badgeLabel = "NEW",
                                            onClick = { onPlayEpisodeDirect(updateEp) },
                                            trailingContent = {
                                                CadenceIconButton(
                                                    icon = if (isPlayingUpdate) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                    contentDescription = if (isPlayingUpdate) "Pause ${updateEp.title}" else "Play ${updateEp.title}",
                                                    onClick = {
                                                        if (isCurUpdate) onTogglePlayPause() else onPlayEpisodeDirect(updateEp)
                                                    }
                                                )
                                                CadenceOverflowButton(
                                                    itemTitle = updateEp.title,
                                                    onClick = { quickActionEpisode = updateEp }
                                                )
                                            }
                                        )
                                    }
                                    shownPaceEpisodes.forEach { episode ->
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
                                    if (journalPaceEpisodes.size > defaultCap) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                color = CadenceTheme.colors.surface1,
                                                shape = CadenceTheme.shapes.pill,
                                                border = androidx.compose.foundation.BorderStroke(0.75.dp, CadenceTheme.colors.divider),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 40.dp)
                                                    .clip(CadenceTheme.shapes.pill)
                                                    .clickable { paceExpanded = !paceExpanded }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = if (paceExpanded) "Show less" else "See more",
                                                        style = CadenceTheme.typography.chipLabel,
                                                        color = CadenceTheme.colors.textPrimary
                                                    )
                                                    Icon(
                                                        imageVector = if (paceExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                        contentDescription = null,
                                                        tint = CadenceTheme.colors.textSecondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (journalVideos.isNotEmpty() && (formatFilter == "channels" || formatFilter == "all") && !hiddenHomeShelves.contains("videos")) {
                            item(key = "journal_watch_listen", contentType = "video_rail") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = if (recommendations.personalYouTubeFeed.isNotEmpty()) "Watch and listen · From YouTube" else "Watch and listen",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "videos" }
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

                        if ((formatFilter == "osho" || (formatFilter == "all" && !hiddenHomeShelves.contains("discourses"))) && journalSeries.isNotEmpty()) {
                            item(key = "journal_discourse_series", contentType = "discourse_series") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = if (formatFilter == "osho") "Osho discourse series" else "Discourse series",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "series" }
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

                        if (journalYouTubeDiscourses.isNotEmpty() && formatFilter == "osho") {
                            item(key = "journal_yt_discourses", contentType = "youtube_discourses") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "Osho & spiritual talks on YouTube",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "yt_discourses" }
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

                        if (journalPaths.isNotEmpty() && formatFilter == "osho") {
                            item(key = "journal_paths", contentType = "listening_paths") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "Listening paths",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "paths" }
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

                        if (journalBooks.isNotEmpty() && (formatFilter == "all" || formatFilter == "books") && !hiddenHomeShelves.contains("real_books")) {
                            item(key = "journal_books", contentType = "bookshelf") {
                                val rowPortrait = remember(journalBooks) {
                                    journalBooks.all(::isTruePortraitBookCover)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = if (formatFilter == "books") "Picked for your taste" else "Bookshelf",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "books" }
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
                                                onMoreClick = { quickActionSeries = book },
                                                usePortraitRatio = rowPortrait
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalHindiBooks.isNotEmpty() && formatFilter == "books") {
                            item(key = "journal_hindi_books", contentType = "hindi_bookshelf") {
                                val rowPortrait = remember(journalHindiBooks) {
                                    journalHindiBooks.all(::isTruePortraitBookCover)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "Hindi audiobooks",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "hindi_books" }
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
                                                onMoreClick = { quickActionSeries = book },
                                                usePortraitRatio = rowPortrait
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalEnglishBooks.isNotEmpty() && formatFilter == "books") {
                            item(key = "journal_english_books", contentType = "english_bookshelf") {
                                val rowPortrait = remember(journalEnglishBooks) {
                                    journalEnglishBooks.all(::isTruePortraitBookCover)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "English audiobooks",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "english_books" }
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
                                                onMoreClick = { quickActionSeries = book },
                                                usePortraitRatio = rowPortrait
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalBookPlaylists.isNotEmpty() && formatFilter == "books") {
                            item(key = "journal_book_playlists", contentType = "book_playlists") {
                                val rowPortrait = remember(journalBookPlaylists) {
                                    journalBookPlaylists.all(::isTruePortraitBookCover)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = "Complete book series",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "book_series" }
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
                                                onMoreClick = { quickActionSeries = book },
                                                usePortraitRatio = rowPortrait
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalShows.isNotEmpty() && (formatFilter == "channels" || formatFilter == "all") && !hiddenHomeShelves.contains("shows")) {
                            item(key = "journal_discovered_shows", contentType = "discovered_shows") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = if (selectedHomeGenre != "all") "Shows & series for this topic" else "Series & curated shows",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "shows" }
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = screenMargin),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(journalShows, key = { "journal_show_${it.slug}" }) { show ->
                                            val isCurrent = isSeriesMatchActive(show, activeEpisodeSlug, activeSeriesSlug)
                                            val showMeta = listOfNotNull(
                                                show.channelName?.takeIf { it.isNotBlank() },
                                                if (show.episodeCount > 0) "${show.episodeCount} episodes" else null
                                            ).joinToString("  ·  ").ifBlank { "Series" }
                                            CadenceShelfCard(
                                                title = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(show.title),
                                                metadata = showMeta,
                                                imageUrl = show.imageUrl,
                                                sourceType = ContentSource.YOUTUBE_PLAYLIST,
                                                width = 220.dp,
                                                aspectRatio = 16f / 9f,
                                                isCurrent = isCurrent,
                                                isPlaying = isCurrent && isPlayerPlaying,
                                                preserveArtworkAspect = false,
                                                artworkSlug = show.slug,
                                                onClick = { onOpenSeries(show) },
                                                onMoreClick = { quickActionSeries = show }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (journalChannels.isNotEmpty() && (formatFilter == "channels" || formatFilter == "all") && !hiddenHomeShelves.contains("channels")) {
                            item(key = "journal_channels", contentType = "channel_rail") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HomeJournalSectionHeader(
                                        title = if (formatFilter == "channels") "Podcasters for you" else "Thinkers and channels",
                                        modifier = Modifier.padding(horizontal = screenMargin),
                                        actionLabel = "See all",
                                        onActionClick = { sectionSheetKind = "channels" }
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
                                                modifier = Modifier.width(168.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!hiddenHomeShelves.contains("bridges")) {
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
                        }

                        // =========================================================================
                        // NEVER-ENDING HOME DISCOVERY FEED ("Keep exploring")
                        // Shows strictly NEW, unseen episodes & unfollowed creators as you scroll!
                        // Audio talks NEVER render inside fake video boxes.
                        // =========================================================================
                        if (freshEndlessEpisodes.isNotEmpty()) {
                            item(key = "endless_feed_header", contentType = "endless_header") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = screenMargin),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    HorizontalDivider(color = CadenceTheme.colors.divider.copy(alpha = 0.65f))
                                    Spacer(modifier = Modifier.height(14.dp))
                                    HomeJournalSectionHeader(title = "Keep exploring")
                                    Text(
                                        text = "Fresh talks, videos & voices as you scroll",
                                        style = CadenceTheme.typography.metadata,
                                        color = CadenceTheme.colors.textSecondary
                                    )
                                }
                            }

                            val endlessChunks = freshEndlessEpisodes.chunked(3)
                            endlessChunks.forEachIndexed { chunkIdx, chunk ->
                                items(chunk, key = { "endless_ep_${chunkIdx}_${it.slug}" }, contentType = { "endless_ep" }) { ep ->
                                    val epSrc = resolveEpisodeFrameSource(ep)
                                    val hasRealVideo = inferSourceTypeFromSlug(ep.slug, ep.sourceType) != ContentSource.OSHO_WORLD &&
                                        (epSrc == ContentSource.YOUTUBE_VIDEO || epSrc == ContentSource.YOUTUBE_CHANNEL || ep.slug.startsWith("ytv:") || ep.slug.startsWith("ytc_ep:")) &&
                                        !ep.imageUrl.isNullOrBlank() &&
                                        formatFilter != "books"
                                    val isCur = ep.slug == activeEpisodeSlug
                                    val isPlayingCur = isCur && isPlayerPlaying
                                    val isSavedLater = listenLaterSlugs.contains(ep.slug)

                                    if (hasRealVideo) {
                                        val vidDur = formatMediaDuration(ep.durationText, ep.durationMs)
                                        val creatorName = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(ep.seriesTitle)
                                            .ifBlank { ep.creatorHandle }
                                            .ifBlank { "Video Podcast" }
                                        HomeEndlessVideoCard(
                                            title = ep.title,
                                            creator = creatorName,
                                            metadata = formatHomeEpisodeMetadata(ep),
                                            durationBadge = vidDur,
                                            description = ep.description,
                                            imageUrl = ep.imageUrl,
                                            avatarUrl = ep.channelAvatarUrl ?: ep.imageUrl,
                                            sourceType = epSrc,
                                            slug = ep.slug,
                                            horizontalGutter = screenMargin,
                                            isCurrent = isCur,
                                            isPlaying = isPlayingCur,
                                            isSaved = isSavedLater,
                                            onOpen = { onPlayEpisodeDirect(ep) },
                                            onPlay = {
                                                if (isCur) onTogglePlayPause() else onPlayEpisodeDirect(ep)
                                            },
                                            onSave = { onToggleListenLater(ep) },
                                            onMore = { quickActionEpisode = ep }
                                        )
                                    } else {
                                        HomeEndlessAudioRow(
                                            title = ep.title,
                                            metadata = formatHomeEpisodeMetadata(ep),
                                            description = ep.description,
                                            imageUrl = ep.imageUrl ?: ep.channelAvatarUrl,
                                            sourceType = epSrc,
                                            slug = ep.slug,
                                            horizontalGutter = screenMargin,
                                            isCurrent = isCur,
                                            isPlaying = isPlayingCur,
                                            isSaved = isSavedLater,
                                            onOpen = { onPlayEpisodeDirect(ep) },
                                            onPlay = {
                                                if (isCur) onTogglePlayPause() else onPlayEpisodeDirect(ep)
                                            },
                                            onSave = { onToggleListenLater(ep) },
                                            onQueue = { onAddToQueueNext(ep) },
                                            onMore = { quickActionEpisode = ep }
                                        )
                                    }
                                }

                                // Interleave fresh unfollowed channels or fresh shows cleanly after each batch
                                val voiceOffset = (chunkIdx / 2) * 2
                                if (chunkIdx % 2 == 0 && freshUnfollowedChannels.size > voiceOffset) {
                                    val pair = freshUnfollowedChannels.drop(voiceOffset).take(2)
                                    if (pair.isNotEmpty()) {
                                        item(key = "endless_voices_$chunkIdx", contentType = "endless_voices") {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = screenMargin),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                HomeJournalSectionHeader(
                                                    title = "Voices you might like",
                                                    actionLabel = "See all",
                                                    onActionClick = { sectionSheetKind = "channels" }
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    pair.forEach { ch ->
                                                        val chId = ch.channelId ?: ch.slug.removePrefix("ytch:")
                                                        CadenceChannelCard(
                                                            name = ch.title,
                                                            metadata = formatChannelDisplayMetadata(ch),
                                                            avatarUrl = ch.imageUrl,
                                                            isFollowed = followedChannelIds.contains(chId),
                                                            onOpen = { onOpenSeries(ch) },
                                                            onToggleFollow = { onToggleFollowChannel(chId, ch.title, ch.imageUrl) },
                                                            verticalLayout = true,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                } else if (chunkIdx % 2 == 1 && freshShowsPool.size > (chunkIdx / 2) * 2) {
                                    val showPair = freshShowsPool.drop((chunkIdx / 2) * 2).take(2)
                                    if (showPair.isNotEmpty()) {
                                        item(key = "endless_shows_$chunkIdx", contentType = "endless_shows") {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                HomeJournalSectionHeader(
                                                    title = "More shows to explore",
                                                    modifier = Modifier.padding(horizontal = screenMargin),
                                                    actionLabel = "See all",
                                                    onActionClick = { sectionSheetKind = "shows" }
                                                )
                                                LazyRow(
                                                    contentPadding = PaddingValues(horizontal = screenMargin),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    items(showPair, key = { "endless_show_${chunkIdx}_${it.slug}" }) { show ->
                                                        val isCur = isSeriesMatchActive(show, activeEpisodeSlug, activeSeriesSlug)
                                                        CadenceShelfCard(
                                                            title = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(show.title),
                                                            metadata = show.channelName?.takeIf { it.isNotBlank() } ?: formatSeriesMeta(show),
                                                            imageUrl = show.imageUrl,
                                                            sourceType = inferSourceTypeFromSlug(show.slug, show.sourceType),
                                                            width = 216.dp,
                                                            aspectRatio = 16f / 9f,
                                                            isCurrent = isCur,
                                                            isPlaying = isCur && isPlayerPlaying,
                                                            preserveArtworkAspect = false,
                                                            artworkSlug = show.slug,
                                                            onClick = { onOpenSeries(show) },
                                                            onMoreClick = { quickActionSeries = show }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (recommendations.hasMoreFeed || isLoadingMoreFeed) {
                                item(key = "endless_feed_loader", contentType = "endless_loader") {
                                    if (isLoadingMoreFeed) {
                                        CadenceSkeletonMediaList(
                                            count = 2,
                                            variant = SkeletonMediaVariant.VIDEO,
                                            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 18.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CircularProgressIndicator(
                                                color = CadenceTheme.colors.accent,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "Finding more talks & videos…",
                                                style = CadenceTheme.typography.metadata,
                                                color = CadenceTheme.colors.textSecondary
                                            )
                                        }
                                    }
                                }
                            } else {
                                item(key = "journal_browse_all", contentType = "browse_all") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = screenMargin, top = 4.dp, end = screenMargin, bottom = 8.dp),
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
                        } else if (journalHasContent) {
                            item(key = "journal_browse_all", contentType = "browse_all") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = screenMargin, top = 4.dp, end = screenMargin, bottom = 0.dp),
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

                        val isInitialHydrating = !journalHasContent && error == null && (
                            isLoading || (
                                fullCatalogSource.isEmpty() &&
                                    recommendations.bestOshoCollections.isEmpty() &&
                                    recommendations.trendingPodcasts.isEmpty() &&
                                    recommendations.audiobookPicks.isEmpty()
                                )
                            )
                        if (isInitialHydrating) {
                            item(key = "journal_loading") {
                                val showDelayed = com.oshostream.app.ui.components.rememberDelayedSkeletonVisible(
                                    pending = true,
                                    delayMs = 220L
                                )
                                if (showDelayed) {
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
                OshoStickyTopScrim(modifier = Modifier.align(Alignment.TopCenter))
                androidx.compose.animation.AnimatedVisibility(
                    visible = showHomeBackToTop && sectionSheetKind == null && !showWhatsNewSheet,
                    enter = slideInVertically(animationSpec = tween(220)) { it } + scaleIn(initialScale = 0.9f) + fadeIn(tween(180)),
                    exit = slideOutVertically(animationSpec = tween(180)) { it } + scaleOut(targetScale = 0.9f) + fadeOut(tween(150)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = LocalBottomDockInset.current + 10.dp)
                ) {
                    Surface(
                        color = Color(0xFF191B22).copy(alpha = 0.95f),
                        shape = CircleShape,
                        shadowElevation = 8.dp,
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                coroutineScope.launch { listState.animateScrollToItem(0) }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Back to top",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Top",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

    val activeFullScreenMode = when {
        sectionSheetKind != null -> "section:$sectionSheetKind"
        showWhatsNewSheet -> "whats_new"
        else -> null
    }
    BackHandler(enabled = activeFullScreenMode != null) {
        sectionSheetKind = null
        showWhatsNewSheet = false
    }

    AnimatedVisibility(
        visible = sectionSheetKind != null,
        modifier = Modifier.zIndex(10f),
        enter = slideInHorizontally(animationSpec = tween(240, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(180)),
        exit = slideOutHorizontally(animationSpec = tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(150))
    ) {
        val kind = sectionSheetKind ?: ""
        val sheetTitle = when (kind) {
            "videos" -> "Watch & Listen"
            "series" -> "Osho Discourse Series"
            "yt_discourses" -> "Osho & Spiritual Talks"
            "paths" -> "Listening Paths"
            "books" -> "Bookshelf"
            "hindi_books" -> "Hindi Audiobooks"
            "english_books" -> "English Audiobooks"
            "book_series" -> "Complete Book Series"
            "shows" -> "Series & Shows"
            "channels" -> "Thinkers & Channels"
            else -> "Explore"
        }
        val listBottomPad = LocalBottomDockInset.current + 24.dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CadenceTheme.colors.canvas)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .cadenceBoundedWidth(windowMetrics.contentMaxWidth)
                    .fillMaxHeight()
            ) {
                when (kind) {
                    "videos" -> {
                        var videoFilter by remember(kind) { mutableStateOf("all") }
                        var videoQuery by remember(kind) { mutableStateOf("") }
                        val rankedVideos = remember(spotlightEpisodes, recommendations.trendingPodcasts, recommendations.channelEpisodes, langFilter, selectedHomeGenre, heroRankCtx) {
                            (spotlightEpisodes + recommendations.trendingPodcasts + recommendations.channelEpisodes)
                                .distinctBy { it.slug }
                                .filter { ep ->
                                    val cid = ep.creatorHandle.ifBlank { ep.seriesSlug.removePrefix("ytch:") }
                                    val role = YouTubeSpokenClient.channelRoleForHandle(cid)
                                    (ep.durationMs == 0L || ep.durationMs >= 480_000L) &&
                                        !SpokenContentPurityGate.isHardExcludedNewsOutlet(cid, ep.seriesTitle) &&
                                        !SpokenContentPurityGate.isDailyNewsOrCelebrityNoise(ep.title, ep.description) &&
                                        (SpokenContentPurityGate.isStrictPodcastEpisode(ep, role) ||
                                            SpokenContentPurityGate.isCleanDiscourseEpisode(ep, role)) &&
                                        matchesLangEpisode(ep) &&
                                        matchesHomeGenreEpisode(ep)
                                }
                                .sortedWith(
                                    compareByDescending<DiscourseEpisode> { it.durationMs >= 480_000L }
                                        .thenByDescending { HomeScoringRanker.computeWatchAndListenScore(it, heroRankCtx) }
                                )
                        }
                        val sheetVideos = remember(rankedVideos, videoFilter, videoQuery) {
                            val byChip = when (videoFilter) {
                                "replayed" -> rankedVideos.sortedByDescending { (it.mostReplayedPeak * 0.6f) + (it.retentionScore * 0.4f) }
                                "trending" -> rankedVideos.sortedByDescending { (it.velocityScore * 0.55) + (it.surgeRatio * 0.45) }
                                "hindi" -> rankedVideos.filter { it.title.any { c -> c in '\u0900'..'\u097F' } || it.language.equals("hindi", true) }
                                "english" -> rankedVideos.filter { it.title.none { c -> c in '\u0900'..'\u097F' } && !it.language.equals("hindi", true) }
                                else -> rankedVideos
                            }
                            val q = videoQuery.trim().lowercase()
                            val matched = if (q.isBlank()) byChip else byChip.filter {
                                it.title.lowercase().contains(q) || it.seriesTitle.lowercase().contains(q)
                            }
                            matched.take(80)
                        }
                        SeeAllMinimalContainer(
                            title = sheetTitle,
                            kindKey = kind,
                            onBack = { sectionSheetKind = null },
                            searchQuery = videoQuery,
                            onSearchQueryChange = { videoQuery = it },
                            searchPlaceholder = "Search talks or creators...",
                            filters = listOf(
                                "all" to "All",
                                "trending" to "Trending",
                                "replayed" to "Replayed",
                                "hindi" to "Hindi",
                                "english" to "English"
                            ),
                            selectedFilter = videoFilter,
                            onSelectFilter = { videoFilter = it },
                            listBottomPad = listBottomPad,
                            listContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPad)
                        ) {
                            if (sheetVideos.isEmpty() && (isLoading || isRefreshing)) {
                                item(key = "vid_skel") { CadenceShowGridSkeleton(rows = 5) }
                            } else if (sheetVideos.isEmpty()) {
                                item(key = "vid_empty") {
                                    OshoEmptyState(
                                        icon = Icons.Default.Explore,
                                        title = "No matching video talks",
                                        subtitle = "Try another filter or pull to refresh Home."
                                    )
                                }
                            } else {
                                items(sheetVideos, key = { "sheet_vid_${it.slug}" }) { ep ->
                                    val isCur = ep.slug == activeEpisodeSlug
                                    val durBadge = formatMediaDuration(ep.durationText, ep.durationMs).ifBlank { null }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    sectionSheetKind = null
                                                    onPlayEpisodeDirect(ep)
                                                },
                                                onLongClick = { quickActionEpisode = ep }
                                            )
                                            .padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CadenceArtwork(
                                            imageUrl = ep.imageUrl ?: ep.channelAvatarUrl,
                                            sourceType = resolveEpisodeFrameSource(ep),
                                            fallbackTitle = ep.title,
                                            shape = RoundedCornerShape(6.dp),
                                            cornerRadius = 6.dp,
                                            isCurrent = isCur,
                                            isPlaying = isCur && isPlayerPlaying,
                                            badgeText = durBadge,
                                            showHairline = false,
                                            modifier = Modifier
                                                .width(116.dp)
                                                .height(65.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(ep.title),
                                                color = if (isCur) CadenceTheme.colors.accent else CadenceTheme.colors.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = 18.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatHomeEpisodeMetadata(ep),
                                                color = CadenceTheme.colors.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        CadenceOverflowButton(
                                            itemTitle = ep.title,
                                            onClick = { quickActionEpisode = ep }
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 128.dp),
                                        color = CadenceTheme.colors.divider.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                    "yt_discourses" -> {
                        var discLangFilter by remember(kind) { mutableStateOf("all") }
                        var discQuery by remember(kind) { mutableStateOf("") }
                        val discItems = remember(recommendations.youtubeDiscourses, discLangFilter, discQuery) {
                            val byLang = recommendations.youtubeDiscourses
                                .distinctBy { it.slug }
                                .filter { ep ->
                                    when (discLangFilter) {
                                        "hindi" -> ep.title.any { c -> c in '\u0900'..'\u097F' } || ep.language.equals("hindi", true)
                                        "english" -> ep.title.none { c -> c in '\u0900'..'\u097F' } && !ep.language.equals("hindi", true)
                                        else -> true
                                    }
                                }
                            val q = discQuery.trim().lowercase()
                            val matched = if (q.isBlank()) byLang else byLang.filter {
                                it.title.lowercase().contains(q) || it.seriesTitle.lowercase().contains(q)
                            }
                            matched.take(40)
                        }
                        SeeAllMinimalContainer(
                            title = sheetTitle,
                            kindKey = kind,
                            onBack = { sectionSheetKind = null },
                            searchQuery = discQuery,
                            onSearchQueryChange = { discQuery = it },
                            searchPlaceholder = "Search spoken talks...",
                            filters = listOf("all" to "All", "hindi" to "Hindi", "english" to "English"),
                            selectedFilter = discLangFilter,
                            onSelectFilter = { discLangFilter = it },
                            listBottomPad = listBottomPad,
                            listContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPad)
                        ) {
                            if (discItems.isEmpty() && (isLoading || isRefreshing)) {
                                item(key = "ytdisc_skel") {
                                    CadenceSkeletonMediaList(
                                        count = 5,
                                        variant = SkeletonMediaVariant.TALK
                                    )
                                }
                            } else {
                                items(discItems, key = { "sheet_ytdisc_${it.slug}" }) { ep ->
                                    val isCur = ep.slug == activeEpisodeSlug
                                    OshoUnifiedMediaRow(
                                        title = ep.title,
                                        subtitle = formatHomeEpisodeMetadata(ep),
                                        imageUrl = ep.imageUrl ?: ep.channelAvatarUrl,
                                        sourceType = resolveEpisodeFrameSource(ep),
                                        isCurrent = isCur,
                                        isPlaying = isCur && isPlayerPlaying,
                                        preserveArtworkAspect = true,
                                        uniformSurface = false,
                                        artworkSlug = ep.slug,
                                        onClick = {
                                            sectionSheetKind = null
                                            onPlayEpisodeDirect(ep)
                                        }
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 64.dp),
                                        color = CadenceTheme.colors.divider.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                    "series" -> {
                        var seriesFilter by remember(kind) { mutableStateOf("all") }
                        var seriesQuery by remember(kind) { mutableStateOf("") }
                        val allSeriesPool = remember(recommendations.bestOshoCollections, recommendations.deepDives, recommendations.quickListens) {
                            (recommendations.bestOshoCollections + recommendations.deepDives + recommendations.quickListens)
                                .distinctBy { it.slug }
                                .filter { s ->
                                    inferSourceTypeFromSlug(s.slug, s.sourceType) == ContentSource.OSHO_WORLD &&
                                        matchesLangSeries(s)
                                }
                        }
                        val sheetSeries = remember(allSeriesPool, seriesFilter, seriesQuery) {
                            val byChip = allSeriesPool.filter { s ->
                                when (seriesFilter) {
                                    "hindi" -> s.language.contains("hindi", true)
                                    "english" -> s.language.contains("english", true)
                                    "short" -> s.episodeCount in 1..15
                                    "deep" -> s.episodeCount >= 25
                                    else -> true
                                }
                            }
                            val q = seriesQuery.trim().lowercase()
                            val matched = if (q.isBlank()) byChip else byChip.filter {
                                it.title.lowercase().contains(q) || it.language.lowercase().contains(q)
                            }
                            matched.take(80)
                        }
                        val seriesCols = windowMetrics.sheetGridColumns
                        val seriesRows = remember(sheetSeries, seriesCols) { sheetSeries.chunked(seriesCols) }
                        SeeAllMinimalContainer(
                            title = sheetTitle,
                            kindKey = kind,
                            onBack = { sectionSheetKind = null },
                            searchQuery = seriesQuery,
                            onSearchQueryChange = { seriesQuery = it },
                            searchPlaceholder = "Search discourse series...",
                            filters = listOf(
                                "all" to "All",
                                "hindi" to "Hindi",
                                "english" to "English",
                                "short" to "Quick",
                                "deep" to "Deep"
                            ),
                            selectedFilter = seriesFilter,
                            onSelectFilter = { seriesFilter = it },
                            listBottomPad = listBottomPad,
                            listContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = listBottomPad),
                            listVerticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (sheetSeries.isEmpty()) {
                                item(key = "ser_empty") {
                                    OshoEmptyState(
                                        icon = Icons.Default.Explore,
                                        title = "No matching discourse series",
                                        subtitle = "Try another filter or clear search."
                                    )
                                }
                            } else {
                                items(seriesRows, key = { row -> "ser_row_${row.first().slug}" }) { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        pair.forEach { s ->
                                            val isCur = isSeriesMatchActive(s, activeEpisodeSlug, activeSeriesSlug)
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .combinedClickable(
                                                        onClick = {
                                                            sectionSheetKind = null
                                                            onOpenSeries(s)
                                                        },
                                                        onLongClick = { quickActionSeries = s }
                                                    ),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                CadenceArtwork(
                                                    imageUrl = s.imageUrl,
                                                    sourceType = ContentSource.OSHO_WORLD,
                                                    fallbackTitle = s.title,
                                                    shape = RoundedCornerShape(8.dp),
                                                    cornerRadius = 8.dp,
                                                    isCurrent = isCur,
                                                    isPlaying = isCur && isPlayerPlaying,
                                                    badgeText = if (s.episodeCount > 0) "${s.episodeCount} talks" else null,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(1f)
                                                )
                                                Text(
                                                    text = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(s.title),
                                                    color = if (isCur) CadenceTheme.colors.accent else CadenceTheme.colors.textPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    minLines = 2,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    lineHeight = 17.sp
                                                )
                                                Text(
                                                    text = formatSeriesMeta(s),
                                                    color = CadenceTheme.colors.textSecondary,
                                                    fontSize = 11.5.sp,
                                                    minLines = 1,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        repeat(seriesCols - pair.size) { Spacer(modifier = Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                    "paths" -> {
                        SeeAllMinimalContainer(
                            title = sheetTitle,
                            kindKey = kind,
                            onBack = { sectionSheetKind = null },
                            listBottomPad = listBottomPad,
                            listContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = listBottomPad)
                        ) {
                            val uniqueMixes = recommendations.madeForYouMixes.distinctBy { it.id }.take(16)
                            items(uniqueMixes, key = { "sheet_path_${it.id}" }) { mix ->
                                val lead = mix.seriesList.firstOrNull { !it.imageUrl.isNullOrBlank() } ?: mix.seriesList.firstOrNull()
                                OshoUnifiedMediaRow(
                                    title = mix.title,
                                    subtitle = mix.subtitle.ifBlank { "${mix.seriesList.size} curated listens" },
                                    imageUrl = mix.imageUrl ?: lead?.imageUrl,
                                    sourceType = lead?.let { inferSourceTypeFromSlug(it.slug, it.sourceType) } ?: ContentSource.OSHO_WORLD,
                                    uniformSurface = false,
                                    onClick = {
                                        sectionSheetKind = null
                                        onOpenMixDetail(mix)
                                    }
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 64.dp),
                                    color = CadenceTheme.colors.divider.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                    "books", "hindi_books", "english_books", "book_series" -> {
                        val allBookLibraryPool = remember(cleanAudiobookPool, recommendations.audiobookPlaylists, kind) {
                            val base = when (kind) {
                                "hindi_books" -> (recommendations.hindiAudiobooks + cleanAudiobookPool).filter {
                                    it.language.contains("hindi", true) || it.slug.startsWith("yts:hindi:") || it.title.any { c -> c in '\u0900'..'\u097F' }
                                }
                                "english_books" -> (recommendations.englishAudiobooks + cleanAudiobookPool).filter {
                                    !it.language.contains("hindi", true) && !it.slug.startsWith("yts:hindi:") && it.title.none { c -> c in '\u0900'..'\u097F' }
                                }
                                "book_series" -> recommendations.audiobookPlaylists + cleanAudiobookPool.filter { it.episodeCount >= 2 }
                                else -> cleanAudiobookPool + recommendations.audiobookPlaylists
                            }
                            base.distinctBy { com.oshostream.app.ui.util.DisplayMetaFormatter.canonicalBookKey(it.title, it.slug) }
                        }
                        var bookSheetFilter by remember(kind) { mutableStateOf("all") }
                        var bookQuery by remember(kind) { mutableStateOf("") }
                        val filteredSheetBooks = remember(allBookLibraryPool, bookSheetFilter, bookQuery, savedSlugs) {
                            val byChip = when (bookSheetFilter) {
                                "hindi" -> allBookLibraryPool.filter { it.language.contains("hindi", true) || it.slug.startsWith("yts:hindi:") || it.title.any { c -> c in '\u0900'..'\u097F' } }
                                "english" -> allBookLibraryPool.filter { !it.language.contains("hindi", true) && !it.slug.startsWith("yts:hindi:") && it.title.none { c -> c in '\u0900'..'\u097F' } }
                                "short" -> allBookLibraryPool.filter { b ->
                                    val hrs = Regex("(\\d+)\\s*h").find(b.language)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 4
                                    hrs <= 4
                                }
                                "long", "deep" -> allBookLibraryPool.filter { b ->
                                    val hrs = Regex("(\\d+)\\s*h").find(b.language)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 4
                                    hrs >= 5 || b.episodeCount >= 12
                                }
                                "saved" -> allBookLibraryPool.filter { savedSlugs.contains(it.slug) }
                                else -> allBookLibraryPool
                            }
                            val q = bookQuery.trim().lowercase()
                            val matched = if (q.isBlank()) byChip else byChip.filter {
                                it.title.lowercase().contains(q) || (it.channelName ?: "").lowercase().contains(q)
                            }
                            matched.take(80)
                        }
                        val portraitBooks = remember(filteredSheetBooks) {
                            filteredSheetBooks.filter(::isTruePortraitBookCover)
                        }
                        val wideBookSeries = remember(filteredSheetBooks) {
                            filteredSheetBooks.filter { !isTruePortraitBookCover(it) }
                        }
                        val portraitCols = windowMetrics.bookGridColumns
                        val portraitRows = remember(portraitBooks, portraitCols) { portraitBooks.chunked(portraitCols) }
                        SeeAllMinimalContainer(
                            title = sheetTitle,
                            kindKey = kind,
                            onBack = { sectionSheetKind = null },
                            searchQuery = bookQuery,
                            onSearchQueryChange = { bookQuery = it },
                            searchPlaceholder = "Search books or authors...",
                            filters = buildList {
                                add("all" to "All")
                                if (kind == "books" || kind == "book_series") {
                                    add("hindi" to "Hindi")
                                    add("english" to "English")
                                }
                                add("short" to "Short")
                                add("long" to "Long")
                                add("saved" to "Saved")
                            },
                            selectedFilter = bookSheetFilter,
                            onSelectFilter = { bookSheetFilter = it },
                            listBottomPad = listBottomPad,
                            listContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = listBottomPad),
                            listVerticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (filteredSheetBooks.isEmpty() && (isLoading || isRefreshing)) {
                                item(key = "books_skel") {
                                    CadenceBookGridSkeleton(rows = 2, cols = portraitCols)
                                }
                            } else if (filteredSheetBooks.isEmpty()) {
                                item(key = "books_empty") {
                                    OshoEmptyState(
                                        icon = Icons.Default.Explore,
                                        title = if (bookSheetFilter == "saved") "No saved books yet" else "No matching books",
                                        subtitle = if (bookSheetFilter == "saved") "Bookmark any audiobook to keep it here." else "Try another filter or clear search."
                                    )
                                }
                            } else {
                                if (portraitBooks.isNotEmpty()) {
                                    item(key = "hdr_portrait_books") {
                                        Text(
                                            text = "CLASSIC AUDIOBOOKS",
                                            color = OshoColors.TextTertiary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                    }
                                    items(portraitRows, key = { r -> "pbook_row_${r.first().slug}" }) { rowBooks ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            rowBooks.forEach { book ->
                                                val isCur = isSeriesMatchActive(book, activeEpisodeSlug, activeSeriesSlug)
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .combinedClickable(
                                                            onClick = {
                                                                sectionSheetKind = null
                                                                onOpenSeries(book)
                                                            },
                                                            onLongClick = { quickActionSeries = book }
                                                        ),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    CadenceArtwork(
                                                        imageUrl = book.imageUrl,
                                                        sourceType = inferSourceTypeFromSlug(book.slug, book.sourceType),
                                                        fallbackTitle = book.title,
                                                        shape = RoundedCornerShape(6.dp),
                                                        cornerRadius = 6.dp,
                                                        isCurrent = isCur,
                                                        isPlaying = isCur && isPlayerPlaying,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .aspectRatio(2f / 3f)
                                                    )
                                                    Text(
                                                        text = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(book.title),
                                                        color = if (isCur) CadenceTheme.colors.accent else CadenceTheme.colors.textPrimary,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        minLines = 2,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        lineHeight = 16.sp
                                                    )
                                                    val author = book.channelName?.takeIf { it.isNotBlank() } ?: formatSeriesMeta(book)
                                                    Text(
                                                        text = author,
                                                        color = CadenceTheme.colors.textSecondary,
                                                        fontSize = 11.sp,
                                                        minLines = 1,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            repeat(portraitCols - rowBooks.size) { Spacer(modifier = Modifier.weight(1f)) }
                                        }
                                    }
                                }
                                if (wideBookSeries.isNotEmpty()) {
                                    if (portraitBooks.isNotEmpty()) {
                                        item(key = "hdr_wide_books") {
                                            Text(
                                                text = "MULTI-PART BOOK SERIES",
                                                color = OshoColors.TextTertiary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp,
                                                modifier = Modifier.padding(top = 6.dp)
                                            )
                                        }
                                    }
                                    items(wideBookSeries, key = { "wbook_${it.slug}" }) { book ->
                                        val isCur = isSeriesMatchActive(book, activeEpisodeSlug, activeSeriesSlug)
                                        val isSaved = savedSlugs.contains(book.slug)
                                        val meta = book.channelName?.takeIf { it.isNotBlank() } ?: formatSeriesMeta(book)
                                        Column {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .combinedClickable(
                                                        onClick = {
                                                            sectionSheetKind = null
                                                            onOpenSeries(book)
                                                        },
                                                        onLongClick = { quickActionSeries = book }
                                                    )
                                                    .padding(vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                CadenceArtwork(
                                                    imageUrl = book.imageUrl,
                                                    sourceType = inferSourceTypeFromSlug(book.slug, book.sourceType),
                                                    fallbackTitle = book.title,
                                                    shape = RoundedCornerShape(6.dp),
                                                    cornerRadius = 6.dp,
                                                    isCurrent = isCur,
                                                    isPlaying = isCur && isPlayerPlaying,
                                                    badgeText = if (book.episodeCount > 0) "${book.episodeCount} ch" else null,
                                                    showHairline = false,
                                                    modifier = Modifier
                                                        .width(108.dp)
                                                        .height(61.dp)
                                                )
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Text(
                                                        text = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(book.title),
                                                        color = if (isCur) CadenceTheme.colors.accent else CadenceTheme.colors.textPrimary,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        lineHeight = 18.sp,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = meta,
                                                        color = CadenceTheme.colors.textSecondary,
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { onToggleSaveSeries(book) },
                                                    modifier = Modifier.size(34.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                        contentDescription = if (isSaved) "Remove book" else "Save book",
                                                        tint = if (isSaved) CadenceTheme.colors.accent else CadenceTheme.colors.textSecondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                CadenceOverflowButton(
                                                    itemTitle = book.title,
                                                    onClick = { quickActionSeries = book }
                                                )
                                            }
                                            HorizontalDivider(
                                                modifier = Modifier.padding(start = 120.dp),
                                                color = CadenceTheme.colors.divider.copy(alpha = 0.45f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "shows" -> {
                        var showsSheetFilter by remember(kind) { mutableStateOf("all") }
                        var showsQuery by remember(kind) { mutableStateOf("") }
                        val allCleanShows = remember(recommendations.discoveredShows, dislikedKeys) {
                            recommendations.discoveredShows
                                .distinctBy { it.slug }
                                .filter { !dislikedKeys.contains(it.slug) }
                        }
                        val filteredSheetShows = remember(allCleanShows, showsSheetFilter, showsQuery, savedSlugs) {
                            val byChip = when (showsSheetFilter) {
                                "hindi" -> allCleanShows.filter { it.language.equals("hindi", true) || it.title.any { c -> c in '\u0900'..'\u097F' } }
                                "english" -> allCleanShows.filter { !it.language.equals("hindi", true) && it.title.none { c -> c in '\u0900'..'\u097F' } }
                                "saved" -> allCleanShows.filter { savedSlugs.contains(it.slug) }
                                else -> allCleanShows
                            }
                            val q = showsQuery.trim().lowercase()
                            val matched = if (q.isBlank()) byChip else byChip.filter {
                                it.title.lowercase().contains(q) || (it.channelName ?: "").lowercase().contains(q)
                            }
                            matched.take(100)
                        }
                        SeeAllMinimalContainer(
                            title = sheetTitle,
                            kindKey = kind,
                            onBack = { sectionSheetKind = null },
                            searchQuery = showsQuery,
                            onSearchQueryChange = { showsQuery = it },
                            searchPlaceholder = "Search shows or hosts...",
                            filters = listOf(
                                "all" to "All",
                                "hindi" to "Hindi",
                                "english" to "English",
                                "saved" to "Saved"
                            ),
                            selectedFilter = showsSheetFilter,
                            onSelectFilter = { showsSheetFilter = it },
                            listBottomPad = listBottomPad,
                            listContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPad)
                        ) {
                            if (filteredSheetShows.isEmpty() && (isLoading || isRefreshing)) {
                                item(key = "shows_skel") { CadenceShowGridSkeleton(rows = 5) }
                            } else if (filteredSheetShows.isEmpty()) {
                                item(key = "shows_empty") {
                                    OshoEmptyState(
                                        icon = Icons.Default.Explore,
                                        title = if (showsSheetFilter == "saved") "No saved shows yet" else "No matching shows yet",
                                        subtitle = if (showsSheetFilter == "saved") "Tap the bookmark icon on any curated show to keep it here." else "Pull to refresh Home to discover more spoken series."
                                    )
                                }
                            } else {
                                items(filteredSheetShows, key = { "sheet_show_${it.slug}" }) { show ->
                                    val isCur = isSeriesMatchActive(show, activeEpisodeSlug, activeSeriesSlug)
                                    val isSaved = savedSlugs.contains(show.slug)
                                    val creatorLabel = show.channelName?.takeIf { it.isNotBlank() } ?: "Audio Series"
                                    val showSub = buildString {
                                        append(creatorLabel)
                                        if (show.episodeCount > 0) append(" • ${show.episodeCount} episodes")
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    sectionSheetKind = null
                                                    onOpenSeries(show)
                                                },
                                                onLongClick = { quickActionSeries = show }
                                            )
                                            .padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CadenceArtwork(
                                            imageUrl = show.imageUrl,
                                            sourceType = ContentSource.YOUTUBE_PLAYLIST,
                                            fallbackTitle = show.title,
                                            shape = RoundedCornerShape(6.dp),
                                            cornerRadius = 6.dp,
                                            isCurrent = isCur,
                                            isPlaying = isCur && isPlayerPlaying,
                                            badgeText = if (show.episodeCount > 0) "${show.episodeCount} eps" else null,
                                            showHairline = false,
                                            modifier = Modifier
                                                .width(108.dp)
                                                .height(61.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(show.title),
                                                color = if (isCur) CadenceTheme.colors.accent else CadenceTheme.colors.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                lineHeight = 18.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = showSub,
                                                color = CadenceTheme.colors.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onToggleSaveSeries(show) },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                contentDescription = if (isSaved) "Remove show" else "Save show",
                                                tint = if (isSaved) CadenceTheme.colors.accent else CadenceTheme.colors.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        CadenceOverflowButton(
                                            itemTitle = show.title,
                                            onClick = { quickActionSeries = show }
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 120.dp),
                                        color = CadenceTheme.colors.divider.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                    "channels" -> {
                        var channelFilter by remember(kind) { mutableStateOf("all") }
                        var channelQuery by remember(kind) { mutableStateOf("") }
                        val allThinkerPool = remember(liveChannelPicks) {
                            val seenKeys = HashSet<String>()
                            val combined = ArrayList<DiscourseSeries>()
                            liveChannelPicks.forEach { ch ->
                                val cid = ch.channelId ?: ch.slug.removePrefix("ytch:")
                                val k = YouTubeSpokenClient.canonicalChannelKey(cid, ch.title)
                                if (seenKeys.add(k)) combined.add(ch)
                            }
                            YouTubeSpokenClient.CURATED_CHANNELS.forEach { cur ->
                                if (cur.role == com.oshostream.app.data.local.ChannelRole.AUDIOBOOK ||
                                    cur.role == com.oshostream.app.data.local.ChannelRole.DISCOURSE
                                ) return@forEach
                                val k = YouTubeSpokenClient.canonicalChannelKey(cur.channelHandleOrId, cur.title)
                                if (seenKeys.add(k)) {
                                    val candidate = DiscourseSeries(
                                        slug = "ytch:${cur.channelHandleOrId}",
                                        title = cur.title,
                                        language = cur.language,
                                        episodeCount = 0,
                                        imageUrl = null,
                                        sourceType = ContentSource.YOUTUBE_CHANNEL,
                                        channelId = cur.channelHandleOrId,
                                        channelName = cur.title
                                    )
                                    if (matchesLangSeries(candidate)) combined.add(candidate)
                                }
                            }
                            combined
                        }
                        val sheetChannels = remember(allThinkerPool, channelFilter, channelQuery, followedChannelIds) {
                            val byChip = when (channelFilter) {
                                "following" -> allThinkerPool.filter { followedChannelIds.contains(it.channelId ?: it.slug.removePrefix("ytch:")) }
                                "hindi" -> allThinkerPool.filter { it.language.contains("hindi", true) }
                                "english" -> allThinkerPool.filter { it.language.contains("english", true) }
                                else -> allThinkerPool
                            }
                            val q = channelQuery.trim().lowercase()
                            val matched = if (q.isBlank()) byChip else byChip.filter {
                                it.title.lowercase().contains(q) || it.language.lowercase().contains(q)
                            }
                            matched.take(100)
                        }
                        SeeAllMinimalContainer(
                            title = sheetTitle,
                            kindKey = kind,
                            onBack = { sectionSheetKind = null },
                            searchQuery = channelQuery,
                            onSearchQueryChange = { channelQuery = it },
                            searchPlaceholder = "Search thinkers or channels...",
                            filters = listOf(
                                "all" to "All",
                                "following" to "Following",
                                "hindi" to "Hindi",
                                "english" to "English"
                            ),
                            selectedFilter = channelFilter,
                            onSelectFilter = { channelFilter = it },
                            listBottomPad = listBottomPad,
                            listContentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = listBottomPad)
                        ) {
                            if (sheetChannels.isEmpty() && (isLoading || isRefreshing)) {
                                item(key = "ch_skel") {
                                    CadenceSkeletonMediaList(
                                        count = 6,
                                        variant = SkeletonMediaVariant.CHANNEL
                                    )
                                }
                            } else if (sheetChannels.isEmpty()) {
                                item(key = "ch_empty") {
                                    OshoEmptyState(
                                        icon = Icons.Default.Explore,
                                        title = if (channelFilter == "following") "Not following anyone yet" else "No matching thinkers",
                                        subtitle = if (channelFilter == "following") "Follow a thinker or podcast channel to track their new uploads." else "Try another filter or clear search."
                                    )
                                }
                            } else {
                                items(sheetChannels, key = { "sheet_ch_${it.slug}" }) { channel ->
                                    val channelId = channel.channelId ?: channel.slug.removePrefix("ytch:")
                                    val isFollowed = followedChannelIds.contains(channelId)
                                    val isCur = isSeriesMatchActive(channel, activeEpisodeSlug, activeSeriesSlug)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    sectionSheetKind = null
                                                    onOpenSeries(channel)
                                                },
                                                onLongClick = { quickActionSeries = channel }
                                            )
                                            .padding(vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CadenceArtwork(
                                            imageUrl = channel.imageUrl,
                                            sourceType = ContentSource.YOUTUBE_CHANNEL,
                                            fallbackTitle = channel.title,
                                            shape = CircleShape,
                                            cornerRadius = 26.dp,
                                            isCurrent = isCur,
                                            isPlaying = isCur && isPlayerPlaying,
                                            modifier = Modifier.size(52.dp)
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = channel.title,
                                                color = if (isCur) CadenceTheme.colors.accent else CadenceTheme.colors.textPrimary,
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatChannelDisplayMetadata(channel),
                                                color = CadenceTheme.colors.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        CadenceFollowButton(
                                            channelName = channel.title,
                                            isFollowed = isFollowed,
                                            onClick = { onToggleFollowChannel(channelId, channel.title, channel.imageUrl) }
                                        )
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 64.dp),
                                        color = CadenceTheme.colors.divider.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    AnimatedVisibility(
        visible = showWhatsNewSheet && sectionSheetKind == null,
        modifier = Modifier.zIndex(10f),
        enter = slideInHorizontally(animationSpec = tween(240, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(180)),
        exit = slideOutHorizontally(animationSpec = tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(150))
    ) {
        val discoverFallbackEps = recommendations.channelEpisodes.ifEmpty { recommendations.trendingPodcasts }.take(20)
        var syncSpinning by remember { mutableStateOf(false) }
        LaunchedEffect(syncSpinning) {
            if (syncSpinning) {
                kotlinx.coroutines.delay(1_200L)
                syncSpinning = false
            }
        }
        val spinDeg = if (syncSpinning) {
            val spinTransition = rememberInfiniteTransition(label = "whats_new_sync_spin")
            spinTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(700, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "whats_new_spin_deg"
            ).value
        } else 0f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CadenceTheme.colors.canvas)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .cadenceBoundedWidth(windowMetrics.contentMaxWidth)
                    .fillMaxHeight()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showWhatsNewSheet = false }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "New from Voices You Follow",
                            style = CadenceTheme.typography.sectionTitle,
                            color = CadenceTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                channelFeedItems.isNotEmpty() -> "${channelFeedItems.size} recent channel uploads"
                                discoverFallbackEps.isNotEmpty() -> "Recent spoken talks & podcasts"
                                else -> "Follow channels to track new releases"
                            },
                            style = CadenceTheme.typography.metadata,
                            color = CadenceTheme.colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = CadenceTheme.colors.divider.copy(alpha = 0.6f))
            var inboxFilter by remember { mutableStateOf("all") }
            val filteredInboxItems = remember(channelFeedItems, inboxFilter) {
                if (inboxFilter == "unread") channelFeedItems.filter { !it.isSeen } else channelFeedItems
            }
            val unreadCount = channelFeedItems.count { !it.isSeen }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .animateContentSize()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = LocalBottomDockInset.current + 24.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (channelFeedItems.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CadenceFilterChip(
                                label = "All (${channelFeedItems.size})",
                                selected = inboxFilter == "all",
                                onClick = { inboxFilter = "all" }
                            )
                            CadenceFilterChip(
                                label = "Unread ($unreadCount)",
                                selected = inboxFilter == "unread",
                                onClick = { inboxFilter = "unread" }
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }
                    Surface(
                        color = CadenceTheme.colors.surface2,
                        shape = CadenceTheme.shapes.pill,
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, CadenceTheme.colors.divider),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(CadenceTheme.shapes.pill)
                            .clickable {
                                syncSpinning = true
                                onRefreshChannelFeed()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sync Now",
                                tint = CadenceTheme.colors.accent,
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer { rotationZ = if (syncSpinning) spinDeg else 0f }
                            )
                            Text(
                                text = if (syncSpinning) "Syncing…" else "Sync",
                                style = CadenceTheme.typography.chipLabel,
                                color = CadenceTheme.colors.textPrimary
                            )
                        }
                    }
                }
                if (filteredInboxItems.isEmpty() && discoverFallbackEps.isEmpty()) {
                    OshoGroupedContainer {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Your channel feed is caught up", style = OshoTypography.rowTitle, color = Color.White)
                            Text("Follow any podcast, show, or YouTube channel in Home or Search to see new uploads here.", style = OshoTypography.meta)
                        }
                    }
                } else if (filteredInboxItems.isEmpty() && channelFeedItems.isEmpty()) {
                    OshoGroupedContainer {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            discoverFallbackEps.forEachIndexed { idx, ep ->
                                if (idx > 0) HorizontalDivider(color = CadenceTheme.colors.divider, modifier = Modifier.padding(horizontal = 14.dp))
                                val chId = ep.seriesSlug.removePrefix("ytch:").takeIf { it.isNotBlank() } ?: ep.language
                                val isFollowed = chId.isNotBlank() && followedChannelIds.contains(chId)
                                val cleanMeta = listOf(
                                    com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(ep.seriesTitle),
                                    formatSmartEpisodeDate(ep.publishedDate),
                                    formatMediaDuration(ep.durationText, ep.durationMs)
                                ).filter { it.isNotBlank() }.joinToString("  ·  ")
                                OshoUnifiedMediaRow(
                                    title = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(ep.title),
                                    subtitle = cleanMeta,
                                    imageUrl = ep.imageUrl,
                                    sourceType = ep.sourceType,
                                    isCurrent = ep.slug == activeEpisodeSlug,
                                    isPlaying = ep.slug == activeEpisodeSlug && isPlayerPlaying,
                                    preserveArtworkAspect = true,
                                    artworkSlug = ep.slug,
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
                        }
                    }
                } else if (filteredInboxItems.isEmpty()) {
                    OshoGroupedContainer {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("All caught up", style = OshoTypography.rowTitle, color = Color.White)
                            Text("Switch to All to revisit recent episodes from your followed channels and shows.", style = OshoTypography.meta)
                        }
                    }
                } else {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        filteredInboxItems.take(80).forEachIndexed { idx, feedItem ->
                                if (idx > 0) HorizontalDivider(color = CadenceTheme.colors.divider, modifier = Modifier.padding(horizontal = 14.dp))
                                val ep = feedItem.toDiscourseEpisode()
                                val isCur = ep.slug == activeEpisodeSlug
                                val isPlayingCur = isCur && isPlayerPlaying
                                val cleanMeta = listOf(
                                    com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(feedItem.channelName),
                                    formatSmartEpisodeDate(feedItem.publishedLabel),
                                    formatMediaDuration(feedItem.durationText, feedItem.durationMs)
                                ).filter { it.isNotBlank() }.joinToString("  ·  ")
                                OshoUnifiedMediaRow(
                                    title = com.oshostream.app.ui.util.DisplayMetaFormatter.sanitizeTitle(feedItem.title),
                                    subtitle = cleanMeta,
                                    imageUrl = feedItem.thumbnailUrl,
                                    sourceType = ContentSource.YOUTUBE_CHANNEL,
                                    isCurrent = isCur,
                                    isPlaying = isPlayingCur,
                                    preserveArtworkAspect = true,
                                    artworkSlug = ep.slug,
                                    badgeLabel = if (!feedItem.isSeen) "New" else null,
                                    onClick = {
                                        showWhatsNewSheet = false
                                        onPlayEpisodeDirect(ep)
                                    },
                                    trailingContent = {
                                        CadenceIconButton(
                                            icon = if (isPlayingCur) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = if (isPlayingCur) "Pause" else "Play",
                                            onClick = {
                                                if (isCur) onTogglePlayPause() else {
                                                    showWhatsNewSheet = false
                                                    onPlayEpisodeDirect(ep)
                                                }
                                            }
                                        )
                                    }
                                )
                            }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            }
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
                    if (isSavedOrFollowed) "Unfollow Show" else "Follow Show"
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
            val isSavedLater = ep.slug in listenLaterSlugs
            OshoSheetOptionRow(
                label = if (isSavedLater) "Remove from Listen Later" else "Save to Listen Later",
                icon = if (isSavedLater) Icons.Default.Bookmark else Icons.Default.BookmarkAdd,
                onClick = {
                    onToggleListenLater(ep)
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
            subtitle = "Choose which sections appear on For you",
            onDismiss = { showCustomizeHomeSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val homeSections = listOf(
                    Triple("continue", "Continue listening", "Resume talks and episodes in progress"),
                    Triple("listen_later", "Listen later", "Saved episodes waiting to play"),
                    Triple("hero", "Featured today", "Daily highlighted talk, book, or discourse"),
                    Triple("updates", "New from voices you follow", "Fresh uploads from followed creators"),
                    Triple("pace", "For your pace", "Quick <25m and Deep session picks"),
                    Triple("videos", "Watch and listen", "16:9 video conversations and talks"),
                    Triple("real_books", "Bookshelf", "Unabridged audiobooks & book series"),
                    Triple("discourses", "Discourse series", "Osho talks and contemplative collections"),
                    Triple("shows", "Series & curated shows", "Multi-part spoken shows and playlists"),
                    Triple("channels", "Thinkers and channels", "Podcast hosts and spoken creators"),
                    Triple("bridges", "Two ways to see one question", "Classic discourse paired with modern talk")
                )
                OshoGroupedContainer {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        homeSections.forEachIndexed { idx, (key, title, desc) ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = CadenceTheme.colors.divider,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                            val visible = !hiddenHomeShelves.contains(key)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { toggleHideShelf(key) }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = title,
                                        color = if (visible) CadenceTheme.colors.textPrimary else CadenceTheme.colors.textSecondary,
                                        style = CadenceTheme.typography.mediaTitle
                                    )
                                    Text(
                                        text = desc,
                                        color = CadenceTheme.colors.textSecondary,
                                        style = CadenceTheme.typography.metadata,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = visible,
                                    onCheckedChange = { toggleHideShelf(key) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = CadenceTheme.colors.onPrimaryCta,
                                        checkedTrackColor = CadenceTheme.colors.accent,
                                        uncheckedThumbColor = CadenceTheme.colors.textSecondary,
                                        uncheckedTrackColor = CadenceTheme.colors.surface2,
                                        uncheckedBorderColor = CadenceTheme.colors.divider
                                    )
                                )
                            }
                        }
                    }
                }
                if (hiddenHomeShelves.isNotEmpty()) {
                    OshoActionPill(
                        label = "Show all sections",
                        filled = false,
                        icon = Icons.Default.Refresh,
                        onClick = {
                            hiddenHomeShelves.clear()
                            homePrefs.edit().remove("hidden_home_shelves").apply()
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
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
                                color = if (authState.syncStatus == SyncStatus.OFFLINE_QUEUED) {
                                    CadenceTheme.colors.textSecondary
                                } else {
                                    OshoColors.DestructiveCoral
                                },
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
                        if (hasHistoryStats) {
                            val audioRatioAnim by animateFloatAsState(
                                targetValue = ((100 - videoPct) / 100f).coerceIn(0.05f, 0.95f),
                                animationSpec = tween(550, easing = FastOutSlowInEasing),
                                label = "profile_audio_ratio"
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CadenceTheme.shapes.pill)
                                    .background(CadenceTheme.colors.surface2)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(audioRatioAnim)
                                        .fillMaxHeight()
                                        .clip(CadenceTheme.shapes.pill)
                                        .background(CadenceTheme.colors.accent)
                                )
                            }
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
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CadenceTheme.colors.textSecondary, modifier = Modifier.size(18.dp))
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
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CadenceTheme.colors.textSecondary, modifier = Modifier.size(18.dp))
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
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CadenceTheme.colors.textSecondary, modifier = Modifier.size(18.dp))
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
                                        IconButton(onClick = { onDeleteProfile(p.id) }, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete profile", tint = OshoColors.TextTertiary, modifier = Modifier.size(16.dp))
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
                                    onSelectLanguage(key)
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
                speaker = "Osho",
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
private fun SeeAllMinimalContainer(
    title: String,
    kindKey: String,
    onBack: () -> Unit,
    searchQuery: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    searchPlaceholder: String = "",
    filters: List<Pair<String, String>> = emptyList(),
    selectedFilter: String = "all",
    onSelectFilter: (String) -> Unit = {},
    listBottomPad: Dp = 24.dp,
    listContentPadding: PaddingValues = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = listBottomPad),
    listVerticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyListScope.() -> Unit
) {
    var searchOpen by remember(kindKey) { mutableStateOf(false) }
    var filtersCollapsed by remember(kindKey) { mutableStateOf(false) }
    val sheetListState = remember(kindKey) { LazyListState() }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(searchOpen) {
        if (searchOpen) {
            filtersCollapsed = false
            runCatching { focusRequester.requestFocus() }
        }
    }

    LaunchedEffect(selectedFilter) {
        filtersCollapsed = false
        runCatching { sheetListState.scrollToItem(0, 0) }
    }

    BackHandler(enabled = searchOpen) {
        focusManager.clearFocus()
        searchOpen = false
        onSearchQueryChange?.invoke("")
    }

    val isScrolledPastTop by remember {
        derivedStateOf {
            sheetListState.firstVisibleItemIndex > 0 || sheetListState.firstVisibleItemScrollOffset > 12
        }
    }

    val collapseScrollConnection = remember(kindKey) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (!searchOpen && filters.isNotEmpty()) {
                    val atTop = sheetListState.firstVisibleItemIndex == 0 &&
                        sheetListState.firstVisibleItemScrollOffset < 24
                    if (atTop) {
                        if (filtersCollapsed) filtersCollapsed = false
                    } else if (dy < -10f && (sheetListState.firstVisibleItemIndex > 0 || sheetListState.firstVisibleItemScrollOffset > 64)) {
                        if (!filtersCollapsed) filtersCollapsed = true
                    } else if (dy > 14f) {
                        if (filtersCollapsed) filtersCollapsed = false
                    }
                }
                return Offset.Zero
            }
        }
    }

    val activeFilterLabel = filters.firstOrNull { it.first == selectedFilter }?.second
    val showCollapsedFilterPill = filtersCollapsed && selectedFilter != "all" && !activeFilterLabel.isNullOrBlank() && !searchOpen

    Column(modifier = Modifier.fillMaxSize()) {
        // Sleek single-line 48dp header — zero count numbers or stacked subtitles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (searchOpen && onSearchQueryChange != null) {
                IconButton(
                    onClick = {
                        focusManager.clearFocus()
                        searchOpen = false
                        onSearchQueryChange("")
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Close search",
                        tint = CadenceTheme.colors.textPrimary
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(CadenceTheme.colors.surface1)
                        .border(0.75.dp, CadenceTheme.colors.divider, CircleShape)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = CadenceTheme.colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = searchPlaceholder,
                                color = CadenceTheme.colors.textSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = CadenceTheme.colors.textPrimary,
                                fontSize = 13.sp
                            ),
                            cursorBrush = SolidColor(CadenceTheme.colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable { onSearchQueryChange("") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear filter",
                                tint = CadenceTheme.colors.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Cancel",
                    color = CadenceTheme.colors.textSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            focusManager.clearFocus()
                            searchOpen = false
                            onSearchQueryChange("")
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            } else {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Home",
                        tint = CadenceTheme.colors.textPrimary
                    )
                }
                Text(
                    text = title,
                    style = CadenceTheme.typography.sectionTitle,
                    color = CadenceTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (showCollapsedFilterPill) {
                    Surface(
                        color = CadenceTheme.colors.accent.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(CircleShape)
                            .clickable { filtersCollapsed = false }
                    ) {
                        Text(
                            text = activeFilterLabel!!,
                            color = CadenceTheme.colors.accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                if (onSearchQueryChange != null) {
                    IconButton(onClick = { searchOpen = true }) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search list",
                            tint = CadenceTheme.colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Minimalist typographic underline tabs — collapses cleanly on downward scroll
        if (filters.isNotEmpty()) {
            AnimatedVisibility(
                visible = !filtersCollapsed || searchOpen,
                enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(180, easing = FastOutSlowInEasing)) + fadeOut(tween(120))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    filters.forEach { (key, label) ->
                        val active = key == selectedFilter
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clickable { onSelectFilter(key) }
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) CadenceTheme.colors.textPrimary else CadenceTheme.colors.textSecondary,
                                fontSize = 13.5.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                            if (active) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .width(24.dp)
                                        .height(2.dp)
                                        .background(CadenceTheme.colors.textPrimary, RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(
            color = CadenceTheme.colors.divider.copy(
                alpha = if (isScrolledPastTop || filtersCollapsed) 0.55f else 0.35f
            )
        )

        LazyColumn(
            state = sheetListState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .nestedScroll(collapseScrollConnection),
            contentPadding = listContentPadding,
            verticalArrangement = listVerticalArrangement,
            content = content
        )
    }
}
