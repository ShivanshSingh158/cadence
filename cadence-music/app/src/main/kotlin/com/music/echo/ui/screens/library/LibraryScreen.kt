package echo.music.iad1tya.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.ChipSortTypeKey
import echo.music.iad1tya.constants.LibraryFilter
import echo.music.iad1tya.ui.component.ChipsRow
import echo.music.iad1tya.ui.component.DefaultDialog
import echo.music.iad1tya.ui.component.Material3SettingsGroup
import echo.music.iad1tya.ui.component.Material3SettingsItem
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.onlinePlaylistIdFromUrl
import echo.music.iad1tya.utils.onlinePlaylistRoute
import echo.music.iad1tya.utils.rememberEnumPreference
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(navController: NavController) {
  var filterType by rememberEnumPreference(ChipSortTypeKey, LibraryFilter.LIBRARY)
  val coroutineScope = rememberCoroutineScope()
  val effectiveFilter =
    if (filterType == LibraryFilter.SPOTIFY) LibraryFilter.LIBRARY else filterType

  LaunchedEffect(filterType) {
    if (filterType == LibraryFilter.SPOTIFY) {
      filterType = LibraryFilter.LIBRARY
    }
  }

  var sourceFilterRaw by echo.music.iad1tya.utils.rememberPreference(
    echo.music.iad1tya.ui.screens.library.LibraryFilterPrefs.LibrarySourceFilterKey,
    defaultValue = LibrarySourceFilter.ALL.name,
  )
  val sourceFilter =
    remember(sourceFilterRaw) {
      runCatching { LibrarySourceFilter.valueOf(sourceFilterRaw) }
        .getOrDefault(LibrarySourceFilter.ALL)
    }
  var showSpotifyPlaylists by echo.music.iad1tya.utils.rememberPreference(
    echo.music.iad1tya.ui.screens.library.LibraryFilterPrefs.ShowSpotifyPlaylistsKey,
    defaultValue = true,
  )
  var showYouTubePlaylists by echo.music.iad1tya.utils.rememberPreference(
    echo.music.iad1tya.ui.screens.library.LibraryFilterPrefs.ShowYouTubePlaylistsKey,
    defaultValue = true,
  )
  var showSourceFilterSheet by remember { mutableStateOf(false) }

  var showSpotifySyncSheet by remember { mutableStateOf(false) }
  var showSpotifyStatsModal by remember { mutableStateOf(false) }
  var showFabMenu by remember { mutableStateOf(false) }
  var isSearchActive by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var showYoutubeImportDialog by remember { mutableStateOf(false) }
  var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var showTasteGenerationDialog by rememberSaveable { mutableStateOf(false) }
  var showAiPlaylistDialog by rememberSaveable { mutableStateOf(false) }
  val context = LocalContext.current
  val libDatabase = echo.music.iad1tya.LocalDatabase.current
  val hasLocalSongs by libDatabase.hasLocalSongs().collectAsStateWithLifecycle(initialValue = false)
  val showLocalChip = hasLocalSongs || effectiveFilter == LibraryFilter.LOCAL
  val openRouterApiKey by
    echo.music.iad1tya.utils.rememberPreference(
      echo.music.iad1tya.constants.OpenRouterApiKey,
      defaultValue = "",
    )
  val offlineState = echo.music.iad1tya.utils.LocalOfflineState.current
  val isOffline =
    offlineState.manualOfflineMode ||
      offlineState.connectivity == echo.music.iad1tya.utils.ConnectivityState.OFFLINE

  BackHandler(enabled = filterType != LibraryFilter.LIBRARY) {
    filterType = LibraryFilter.LIBRARY
  }

  val filterContent =
    @Composable {
        SpotifyLibraryFilterRow(
          activeFilter = filterType,
          isSpotifyTabSelected = false,
          showLocalChip = showLocalChip,
          onSelectFilter = { clicked ->
            filterType = if (filterType == clicked) LibraryFilter.LIBRARY else clicked
          },
          onSelectSpotify = {
            showSpotifySyncSheet = true
          },
        )
        if (effectiveFilter == LibraryFilter.LIBRARY) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            echo.music.iad1tya.ui.component.CadenceFilterChip(
              label = if (sourceFilter == LibrarySourceFilter.ALL) "All sources ▾" else "${sourceFilter.label} ▾",
              selected = sourceFilter != LibrarySourceFilter.ALL || !showSpotifyPlaylists || !showYouTubePlaylists,
              onClick = { showSourceFilterSheet = true },
            )
          }
        }
    }

  val overviewHeaderContent =
    @Composable {
      val libAccountDrawer = echo.music.iad1tya.ui.screens.home.LocalAccountDrawer.current
      val libAccountName by
        echo.music.iad1tya.utils.rememberPreference(
          echo.music.iad1tya.constants.AccountNameKey,
          defaultValue = "",
        )
      val libHomeViewModel: echo.music.iad1tya.viewmodels.HomeViewModel =
        echo.music.iad1tya.LocalHomeViewModel.current
          ?: androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
      val libAccountImageUrl by libHomeViewModel.accountImageUrl.collectAsStateWithLifecycle()
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .background(echo.music.iad1tya.ui.theme.CadenceTokens.canvas),
      ) {
        SpotifyLibraryHeader(
          isSearchActive = isSearchActive,
          searchQuery = searchQuery,
          onSearchQueryChange = { searchQuery = it },
          onSearchToggle = { active ->
            isSearchActive = active
            if (!active) searchQuery = ""
          },
          accountImageUrl = libAccountImageUrl,
          onAvatarClick = {
            libAccountDrawer.open(libAccountName.ifBlank { "Guest" }, libAccountImageUrl)
          },
          onCreateClick = { showFabMenu = true },
          isSpotifyTabSelected = false,
          onSpotifyClick = {
            showSpotifySyncSheet = true
          },
        )
        filterContent()
      }
    }

  val currentInsets = LocalPlayerAwareWindowInsets.current
  val density = LocalDensity.current
  val layoutDirection = LocalLayoutDirection.current
  val fabHeightPlusSpacing = 0.dp
  val newInsets =
    remember(currentInsets, density, layoutDirection) {
      object : WindowInsets {
        override fun getLeft(density: Density, layoutDirection: LayoutDirection) =
          currentInsets.getLeft(density, layoutDirection)

        override fun getTop(density: Density) = 0

        override fun getRight(density: Density, layoutDirection: LayoutDirection) =
          currentInsets.getRight(density, layoutDirection)

        override fun getBottom(density: Density) =
          currentInsets.getBottom(density)
      }
    }

  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  CompositionLocalProvider(LocalPlayerAwareWindowInsets provides newInsets) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .then(
            if (isNothing) Modifier.background(nothingTokens.canvas) else Modifier,
          ),
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Unified Spotify-style header + filter pills persist above ALL Library tabs
        // so no sub-screen ever clips under the status bar.
        overviewHeaderContent()

        if (isOffline && effectiveFilter != LibraryFilter.DOWNLOADED) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable { filterType = LibraryFilter.DOWNLOADED }
                .padding(horizontal = 14.dp, vertical = 10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                painter = painterResource(R.drawable.offline),
                contentDescription = null,
                tint = echo.music.iad1tya.ui.theme.CadenceTokens.positive,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (offlineState.manualOfflineMode) "Offline Mode" else "You're offline",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = "Show Downloaded",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = echo.music.iad1tya.ui.theme.CadenceTokens.accent,
            )
          }
        }

        val showSpotifyBanner =
          echo.music.iad1tya.ui.component.rememberShouldShowConnectSpotifyBanner()
        if (showSpotifyBanner) {
          echo.music.iad1tya.ui.component.ConnectSpotifyBanner(
            navController = navController,
            visible = true,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
          )
        }

        val libraryStateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          androidx.compose.animation.AnimatedContent(
            targetState = effectiveFilter,
            transitionSpec = {
              androidx.compose.animation.ContentTransform(
                targetContentEnter = echo.music.iad1tya.ui.theme.CadenceMotion.tabEnter(),
                initialContentExit = echo.music.iad1tya.ui.theme.CadenceMotion.tabExit(),
              )
            },
            label = "libraryFilterContent",
          ) { activeFilter ->
            libraryStateHolder.SaveableStateProvider(activeFilter) {
              when (activeFilter) {
                LibraryFilter.LIBRARY,
                LibraryFilter.SPOTIFY ->
                  LibraryMixScreen(
                    navController = navController,
                    filterContent = {},
                    searchQuery = searchQuery,
                    sourceFilter = sourceFilter,
                    showSpotifyPlaylists = showSpotifyPlaylists,
                    showYouTubePlaylists = showYouTubePlaylists,
                  )
                LibraryFilter.PLAYLISTS ->
                  LibraryPlaylistsScreen(
                    navController = navController,
                    filterContent = {},
                    searchQuery = searchQuery,
                  )
                LibraryFilter.SONGS ->
                  LibrarySongsScreen(
                    navController = navController,
                    onDeselect = { filterType = LibraryFilter.LIBRARY },
                    searchQuery = searchQuery,
                  )
                LibraryFilter.ALBUMS ->
                  LibraryAlbumsScreen(
                    navController = navController,
                    onDeselect = { filterType = LibraryFilter.LIBRARY },
                    searchQuery = searchQuery,
                  )
                LibraryFilter.ARTISTS ->
                  LibraryArtistsScreen(
                    navController = navController,
                    onDeselect = { filterType = LibraryFilter.LIBRARY },
                    searchQuery = searchQuery,
                  )
                LibraryFilter.LOCAL ->
                  LocalSongScreen(
                    navController = navController,
                    onBack = { filterType = LibraryFilter.LIBRARY },
                    isEmbedded = true,
                    filterContent = {},
                  )
                LibraryFilter.PODCASTS ->
                  LibraryPodcastsScreen(
                    navController = navController,
                    onDeselect = { filterType = LibraryFilter.LIBRARY },
                    searchQuery = searchQuery,
                  )
                LibraryFilter.DOWNLOADED ->
                  LibraryDownloadedScreen(
                    navController = navController,
                    searchQuery = searchQuery,
                  )
              }
            }
          }
        }
      }
    }
  }

  if (showSpotifySyncSheet) {
    val mixVm: echo.music.iad1tya.viewmodels.LibraryMixViewModel =
      androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel()
    val snackbarHost = echo.music.iad1tya.ui.component.LocalSnackbarHostState.current
    @kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    echo.music.iad1tya.ui.component.CadenceModalSheet(
      onDismissRequest = { showSpotifySyncSheet = false },
      sheetState =
        @kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
      ) {
        Text(
          text = "Spotify & Library Sync",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = androidx.compose.ui.graphics.Color.White,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
        androidx.compose.material3.HorizontalDivider(
          color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f),
          modifier = Modifier.padding(bottom = 6.dp),
        )
        val sheetRows =
          listOf(
            Triple(R.drawable.cached, "Sync Spotify & YT Music now", "Pull saved playlists, albums & likes into Your Library") to {
              showSpotifySyncSheet = false
              mixVm.refresh()
              echo.music.iad1tya.ui.component.showLibraryFeedback(
                message = "Syncing Your Library…",
                snackbarHostState = snackbarHost,
                scope = coroutineScope,
                context = context,
              )
            },
            Triple(R.drawable.trending_up, "Spotify top tracks & stats", "View your Spotify listening insights") to {
              showSpotifySyncSheet = false
              showSpotifyStatsModal = true
            },
            Triple(R.drawable.playlist_add, stringResource(R.string.import_from_spotify), "Connect or manage your Spotify session") to {
              showSpotifySyncSheet = false
              navController.navigate("settings/spotify_import")
            },
            Triple(R.drawable.storage, "Manage cached data", "Clear old Spotify feed refreshes & cache") to {
              showSpotifySyncSheet = false
              navController.navigate("settings/storage")
            },
          )
        sheetRows.forEachIndexed { idx, (meta, onClick) ->
          val (iconRes, titleText, subtitleText) = meta
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.size(44.dp)
                  .clip(CircleShape)
                  .background(
                    if (idx == 0) echo.music.iad1tya.ui.theme.CadenceTokens.accent.copy(alpha = 0.16f)
                    else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.09f),
                  ),
            ) {
              Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint =
                  if (idx == 0) echo.music.iad1tya.ui.theme.CadenceTokens.accent
                  else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(22.dp),
              )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = titleText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = androidx.compose.ui.graphics.Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }

  if (showSpotifyStatsModal) {
    @kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    echo.music.iad1tya.ui.component.CadenceModalSheet(
      onDismissRequest = { showSpotifyStatsModal = false },
      sheetState =
        @kotlin.OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Box(modifier = Modifier.fillMaxWidth().height(560.dp)) {
        SpotifyStatsSheetContent(
          navController = navController,
          onDismiss = { showSpotifyStatsModal = false },
        )
      }
    }
  }

  if (showFabMenu) {
    SpotifyCreateSheet(
      onCreatePlaylist = { showCreatePlaylistDialog = true },
      onCreateAiPlaylist = { showAiPlaylistDialog = true },
      onCreateFromTaste = { showTasteGenerationDialog = true },
      onImportFromSpotify = { navController.navigate("settings/spotify_import") },
      onImportFromYouTube = { showYoutubeImportDialog = true },
      showAiPlaylist = openRouterApiKey.isNotBlank(),
      onScanLocalFiles = { navController.navigate("local_songs") },
      onDismiss = { showFabMenu = false },
    )
  }

  if (showYoutubeImportDialog) {
    echo.music.iad1tya.ui.component.ImportYouTubePlaylistSheet(
      onDismiss = { showYoutubeImportDialog = false },
      onOpenOnline = { route ->
        showYoutubeImportDialog = false
        navController.navigate(route)
      },
      onImportedLocal = { playlistId ->
        showYoutubeImportDialog = false
        navController.navigate("local_playlist/$playlistId")
      },
    )
  }

  if (showCreatePlaylistDialog) {
    echo.music.iad1tya.ui.component.CreatePlaylistDialog(
      onDismiss = { showCreatePlaylistDialog = false },
      initialTextFieldValue = null,
      allowSyncing = true,
      onPlaylistCreated = { playlistId ->
        showCreatePlaylistDialog = false
        navController.navigate("local_playlist/$playlistId")
      },
    )
  }

  if (showAiPlaylistDialog) {
    echo.music.iad1tya.ui.component.CreateAiPlaylistDialog(
      onDismiss = { showAiPlaylistDialog = false },
      onPlaylistCreated = { playlistId ->
        showAiPlaylistDialog = false
        navController.navigate("local_playlist/$playlistId")
      },
    )
  }

  if (showTasteGenerationDialog) {
    echo.music.iad1tya.ui.component.CreateFromTasteDialog(
      onDismiss = { showTasteGenerationDialog = false },
      onPlaylistCreated = { playlistId ->
        showTasteGenerationDialog = false
        navController.navigate("local_playlist/$playlistId")
      },
    )
  }

  if (showSourceFilterSheet) {
    echo.music.iad1tya.ui.component.CadenceModalSheet(
      onDismissRequest = { showSourceFilterSheet = false },
      sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      ) {
        Text(
          text = "Filter by source",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
          modifier = Modifier.padding(bottom = 8.dp),
        )
        LibrarySourceFilter.entries.forEach { option ->
          val selected = sourceFilter == option
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                .clickable {
                  sourceFilterRaw = option.name
                  showSourceFilterSheet = false
                }
                .padding(horizontal = 8.dp, vertical = 12.dp),
          ) {
            Text(
              text = option.label,
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal,
              color = if (selected) echo.music.iad1tya.ui.theme.CadenceTokens.positive else echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
              modifier = Modifier.weight(1f),
            )
            if (selected) {
              Icon(
                painter = painterResource(R.drawable.check),
                contentDescription = "Selected",
                tint = echo.music.iad1tya.ui.theme.CadenceTokens.positive,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
        androidx.compose.material3.HorizontalDivider(
          modifier = Modifier.padding(vertical = 8.dp),
          color = echo.music.iad1tya.ui.theme.CadenceTokens.hairline,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Show Spotify playlists", style = MaterialTheme.typography.bodyLarge)
            Text(
              "Display synced Spotify playlists inside All",
              style = MaterialTheme.typography.bodySmall,
              color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            )
          }
          androidx.compose.material3.Switch(
            checked = showSpotifyPlaylists,
            onCheckedChange = { showSpotifyPlaylists = it },
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Show YouTube Music playlists", style = MaterialTheme.typography.bodyLarge)
            Text(
              "Display synced YouTube Music playlists inside All",
              style = MaterialTheme.typography.bodySmall,
              color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
            )
          }
          androidx.compose.material3.Switch(
            checked = showYouTubePlaylists,
            onCheckedChange = { showYouTubePlaylists = it },
          )
        }
        androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))
      }
    }
  }
}
