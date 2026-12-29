@file:OptIn(ExperimentalMaterial3Api::class)

package echo.music.iad1tya.ui.screens.podcast

import android.net.Uri
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import echo.music.iad1tya.ui.component.CadenceFilterChip
import echo.music.iad1tya.ui.component.showCadenceFeedback
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.utils.PodcastShowStore
import echo.music.iad1tya.utils.PodcastSyncState
import echo.music.iad1tya.viewmodels.ManageFollowingTab
import echo.music.iad1tya.viewmodels.ManageFollowingUiState
import echo.music.iad1tya.viewmodels.ManageFollowingViewModel
import echo.music.iad1tya.viewmodels.ManagedFollowItem

@Composable
fun ManageFollowingScreen(
  navController: NavController,
  viewModel: ManageFollowingViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val context = LocalContext.current
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  val navAwareBottom =
    echo.music.iad1tya.LocalPlayerAwareWindowInsets.current
      .only(WindowInsetsSides.Bottom)
      .asPaddingValues()
      .calculateBottomPadding()

  androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
    val observer =
      androidx.lifecycle.LifecycleEventObserver { _, event ->
        if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
          viewModel.refreshAuthState()
        }
      }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val bg =
    if (MaterialTheme.colorScheme.background == Color.White) MaterialTheme.colorScheme.background
    else CadenceTokens.canvas

  Scaffold(
    containerColor = bg,
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.padding(bottom = navAwareBottom),
      )
    },
    bottomBar = {
      when {
        uiState.activeTab == ManageFollowingTab.FOLLOWING && uiState.selectionMode && uiState.selectedIds.isNotEmpty() -> {
          Surface(
            color = CadenceTokens.surfaceSheet,
            modifier = Modifier.fillMaxWidth().padding(bottom = navAwareBottom),
          ) {
            Button(
              onClick = {
                val removed = viewModel.bulkUnfollowSelected()
                if (removed.isNotEmpty()) {
                  showCadenceFeedback(
                    message = "Unfollowed ${removed.size} show(s)",
                    snackbarHostState = snackbarHostState,
                    scope = scope,
                    context = context,
                    actionLabel = "Undo",
                    onAction = { viewModel.undoUnfollow(removed) },
                  )
                }
              },
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(48.dp),
            ) {
              Text("Unfollow (${uiState.selectedIds.size})", fontWeight = FontWeight.SemiBold)
            }
          }
        }
        uiState.activeTab == ManageFollowingTab.YOUTUBE_SYNC && uiState.checkedCandidateIds.isNotEmpty() -> {
          Surface(
            color = CadenceTokens.surfaceSheet,
            modifier = Modifier.fillMaxWidth().padding(bottom = navAwareBottom),
          ) {
            Button(
              onClick = viewModel::importCheckedCandidates,
              enabled = !uiState.isImportingCandidates,
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(48.dp),
            ) {
              if (uiState.isImportingCandidates) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(18.dp),
                )
              } else {
                Text(
                  "Import ${uiState.checkedCandidateIds.size} channel(s)",
                  fontWeight = FontWeight.SemiBold,
                  color = MaterialTheme.colorScheme.onPrimary,
                )
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .background(bg)
          .statusBarsPadding()
          .padding(bottom = innerPadding.calculateBottomPadding()),
    ) {
      // Top bar
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
      ) {
        IconButton(onClick = { navController.navigateUp() }) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
        Text(
          text = "Following (${uiState.followedItems.size})",
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (uiState.activeTab == ManageFollowingTab.FOLLOWING && uiState.followedItems.isNotEmpty()) {
          TextButton(onClick = viewModel::toggleSelectionMode) {
            Text(
              text = if (uiState.selectionMode) "Done" else "Select",
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        IconButton(onClick = { navController.navigate("choose_podcasts") }) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Add shows",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      // 3 Mode pills
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(
          items = ManageFollowingTab.entries,
          key = { it.name },
          contentType = { "tab_chip" },
        ) { tab ->
          CadenceFilterChip(
            label = tab.label,
            selected = uiState.activeTab == tab,
            onClick = { viewModel.selectTab(tab) },
          )
        }
      }

      when (uiState.activeTab) {
        ManageFollowingTab.FOLLOWING ->
          FollowingTabContent(
            uiState = uiState,
            navController = navController,
            onSearchChange = viewModel::updateSearchQuery,
            onToggleSelect = viewModel::toggleItemSelection,
            onToggleNotify = viewModel::toggleNotify,
            onTogglePlayNext = viewModel::toggleDefaultPlayNext,
            onRetrySync = viewModel::retryPendingSync,
            onUnfollow = { item ->
              viewModel.unfollowWithUndo(item)
              showCadenceFeedback(
                message = "Unfollowed ${item.name}",
                snackbarHostState = snackbarHostState,
                scope = scope,
                context = context,
                actionLabel = "Undo",
                onAction = { viewModel.undoUnfollow(listOf(item)) },
              )
            },
          )
        ManageFollowingTab.CHOICES ->
          ChoicesAndHiddenTabContent(
            uiState = uiState,
            navController = navController,
            onLanguageChange = viewModel::setPreferredLanguage,
            onRegionChange = viewModel::setPodcastRegionOverride,
            onAddBlockedTopic = viewModel::addBlockedTopic,
            onRemoveBlockedTopic = viewModel::removeBlockedTopic,
            onResetBlockedTopics = viewModel::resetBlockedTopics,
            onUnhide = viewModel::unhideChannel,
            onUnhideAll = viewModel::unhideAllChannels,
          )
        ManageFollowingTab.YOUTUBE_SYNC ->
          YouTubeSyncTabContent(
            uiState = uiState,
            navController = navController,
            onToggleSyncUnfollows = viewModel::toggleSyncUnfollows,
            onSyncNow = viewModel::syncWithYouTube,
            onToggleCandidate = viewModel::toggleCandidate,
            onSelectAll = viewModel::selectAllCandidates,
          )
      }
    }
  }
}

@Composable
private fun FollowingTabContent(
  uiState: ManageFollowingUiState,
  navController: NavController,
  onSearchChange: (String) -> Unit,
  onToggleSelect: (String) -> Unit,
  onToggleNotify: (String) -> Unit,
  onTogglePlayNext: (String) -> Unit,
  onRetrySync: () -> Unit,
  onUnfollow: (ManagedFollowItem) -> Unit,
) {
  val filtered =
    remember(uiState.followedItems, uiState.searchQuery) {
      val q = uiState.searchQuery.trim()
      if (q.isEmpty()) uiState.followedItems
      else uiState.followedItems.filter { it.name.contains(q, ignoreCase = true) }
    }
  val creators = remember(filtered) { filtered.filter { it.isChannel } }
  val shows = remember(filtered) { filtered.filter { !it.isChannel } }

  Column(modifier = Modifier.fillMaxSize()) {
    // Compact search field
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 8.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(CadenceTokens.surfaceSheet)
          .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Search,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(8.dp))
      Box(modifier = Modifier.weight(1f)) {
        if (uiState.searchQuery.isEmpty()) {
          Text(
            text = "Filter followed shows & creators",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
          )
        }
        BasicTextField(
          value = uiState.searchQuery,
          onValueChange = onSearchChange,
          singleLine = true,
          textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
          cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (uiState.searchQuery.isNotEmpty()) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Clear",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp).clickable { onSearchChange("") },
        )
      }
    }

    if (filtered.isEmpty()) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(32.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = if (uiState.followedItems.isEmpty()) "No followed shows or creators yet" else "No matches",
            fontSize = 15.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (uiState.followedItems.isEmpty()) {
            Button(onClick = { navController.navigate("choose_podcasts") }, shape = CircleShape) {
              Text("Browse podcasts", fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
      return
    }

    LazyColumn(
      contentPadding =
        PaddingValues(
          bottom =
            echo.music.iad1tya.LocalPlayerAwareWindowInsets.current
              .only(WindowInsetsSides.Bottom)
              .asPaddingValues()
              .calculateBottomPadding() + 32.dp,
        ),
      modifier = Modifier.fillMaxWidth().weight(1f),
    ) {
      if (creators.isNotEmpty()) {
        item(key = "hdr_creators", contentType = "section_header") {
          SectionLabel("Creators (${creators.size})")
        }
        items(
          items = creators,
          key = { "c_${it.targetId}" },
          contentType = { "followed_creator" },
        ) { item ->
          ManagedFollowRow(
            item = item,
            selectionMode = uiState.selectionMode,
            checked = item.targetId in uiState.selectedIds,
            onOpen = {
              echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                navController = navController,
                rawId = item.targetId,
              )
            },
            onToggleSelect = { onToggleSelect(item.targetId) },
            onToggleNotify = { onToggleNotify(item.targetId) },
            onTogglePlayNext = { onTogglePlayNext(item.targetId) },
            onRetrySync = onRetrySync,
            onUnfollow = { onUnfollow(item) },
          )
        }
      }
      if (shows.isNotEmpty()) {
        item(key = "hdr_shows", contentType = "section_header") {
          SectionLabel("Shows (${shows.size})")
        }
        items(
          items = shows,
          key = { "s_${it.targetId}" },
          contentType = { "followed_show" },
        ) { item ->
          ManagedFollowRow(
            item = item,
            selectionMode = uiState.selectionMode,
            checked = item.targetId in uiState.selectedIds,
            onOpen = {
              echo.music.iad1tya.podcast.PodcastNavigation.navigateToCreatorOrShow(
                navController = navController,
                rawId = item.targetId,
              )
            },
            onToggleSelect = { onToggleSelect(item.targetId) },
            onToggleNotify = { onToggleNotify(item.targetId) },
            onTogglePlayNext = { onTogglePlayNext(item.targetId) },
            onRetrySync = onRetrySync,
            onUnfollow = { onUnfollow(item) },
          )
        }
      }
    }
  }
}

@Composable
private fun ManagedFollowRow(
  item: ManagedFollowItem,
  selectionMode: Boolean,
  checked: Boolean,
  onOpen: () -> Unit,
  onToggleSelect: () -> Unit,
  onToggleNotify: () -> Unit,
  onTogglePlayNext: () -> Unit,
  onRetrySync: () -> Unit,
  onUnfollow: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val syncLabel =
    when (item.syncState) {
      PodcastSyncState.SYNCED -> "Synced"
      PodcastSyncState.SYNCING -> "Syncing…"
      PodcastSyncState.PENDING_RETRY -> "Retry sync"
      PodcastSyncState.FAILED -> "Failed — retry"
      PodcastSyncState.LOCAL_SIGNED_OUT -> "Local only (signed out)"
    }
  val syncColor =
    when (item.syncState) {
      PodcastSyncState.SYNCED -> CadenceTokens.positive
      PodcastSyncState.SYNCING -> MaterialTheme.colorScheme.onSurfaceVariant
      PodcastSyncState.PENDING_RETRY -> Color(0xFFF59E0B)
      PodcastSyncState.FAILED -> MaterialTheme.colorScheme.error
      PodcastSyncState.LOCAL_SIGNED_OUT -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = if (selectionMode) onToggleSelect else onOpen)
        .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    if (selectionMode) {
      Checkbox(checked = checked, onCheckedChange = { onToggleSelect() })
      Spacer(Modifier.width(4.dp))
    }
    val thumbCtx = androidx.compose.ui.platform.LocalContext.current
    val thumbDensity = androidx.compose.ui.platform.LocalDensity.current
    val thumbPx = remember(thumbDensity) { with(thumbDensity) { 44.dp.roundToPx() } }
    val thumbReq =
      remember(item.thumbnailUrl, thumbPx, thumbCtx) {
        echo.music.iad1tya.utils.ArtworkCacheKey.request(
          context = thumbCtx,
          rawUrl = item.thumbnailUrl,
          sizePx = thumbPx,
        )
      }
    AsyncImage(
      model = thumbReq,
      contentDescription = item.name,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.size(44.dp)
          .clip(if (item.isChannel) CircleShape else RoundedCornerShape(8.dp))
          .background(CadenceTokens.surfaceCard),
    )
    Spacer(Modifier.width(10.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = item.name,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          text = if (item.isChannel) "Creator" else "Show",
          fontSize = 11.5.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(syncColor))
        val canRetry =
          item.syncState == PodcastSyncState.PENDING_RETRY || item.syncState == PodcastSyncState.FAILED
        Text(
          text = syncLabel,
          fontSize = 11.5.sp,
          color = syncColor,
          fontWeight = FontWeight.Medium,
          modifier =
            if (canRetry) Modifier.clickable(onClick = onRetrySync)
            else Modifier,
        )
        if (!item.isNotifyEnabled) {
          Icon(
            imageVector = Icons.Rounded.NotificationsOff,
            contentDescription = "Muted",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(12.dp),
          )
        }
      }
    }
    if (!selectionMode) {
      Spacer(Modifier.width(6.dp))
      Surface(
        shape = CircleShape,
        color = CadenceTokens.surfaceSheet,
        modifier = Modifier.clip(CircleShape).clickable(onClick = onUnfollow),
      ) {
        Text(
          text = "Following",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }
      Box {
        IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
          Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = "More options",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
          )
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
          DropdownMenuItem(
            text = {
              Text(if (item.isNotifyEnabled) "Mute notifications" else "Enable notifications")
            },
            onClick = {
              menuExpanded = false
              onToggleNotify()
            },
          )
          DropdownMenuItem(
            text = {
              Text(
                if (item.defaultPlayNext) "Play next by default (on)"
                else "Play next by default (off)",
              )
            },
            onClick = {
              menuExpanded = false
              onTogglePlayNext()
            },
          )
          DropdownMenuItem(
            text = { Text(if (item.isChannel) "Open channel" else "Open show") },
            onClick = {
              menuExpanded = false
              onOpen()
            },
          )
          DropdownMenuItem(
            text = { Text("Unfollow", color = MaterialTheme.colorScheme.error) },
            onClick = {
              menuExpanded = false
              onUnfollow()
            },
          )
        }
      }
    }
  }
}

@Composable
private fun ChoicesAndHiddenTabContent(
  uiState: ManageFollowingUiState,
  navController: NavController,
  onLanguageChange: (String) -> Unit,
  onRegionChange: (String) -> Unit,
  onAddBlockedTopic: (String) -> Unit,
  onRemoveBlockedTopic: (String) -> Unit,
  onResetBlockedTopics: () -> Unit,
  onUnhide: (String) -> Unit,
  onUnhideAll: () -> Unit,
) {
  val languages = listOf("both" to "All languages", "english" to "English", "hindi" to "Hindi")
  val regions = listOf(PodcastShowStore.REGION_AUTO to "Auto (SIM/Locale)", "IN" to "India", "GLOBAL" to "Global")
  var newTopicText by remember { mutableStateOf("") }
  LazyColumn(
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 12.dp,
        bottom =
          echo.music.iad1tya.LocalPlayerAwareWindowInsets.current
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues()
            .calculateBottomPadding() + 32.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item(key = "lang_block") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Preferred podcast language",
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          languages.forEach { (code, label) ->
            CadenceFilterChip(
              label = label,
              selected = uiState.preferredLanguage.equals(code, ignoreCase = true),
              onClick = { onLanguageChange(code) },
            )
          }
        }
      }
    }

    item(key = "region_block") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Discovery region",
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(
            items = regions,
            key = { (code, _) -> "region_$code" },
            contentType = { "region_chip" },
          ) { (code, label) ->
            CadenceFilterChip(
              label = label,
              selected = uiState.podcastRegionOverride.equals(code, ignoreCase = true),
              onClick = { onRegionChange(code) },
            )
          }
        }
      }
    }

    item(key = "blocked_topics_block") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Blocked discovery topics (${uiState.blockedTopics.size})",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          TextButton(onClick = onResetBlockedTopics) {
            Text("Reset", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
          }
        }
        Text(
          text = "Never hides creators you explicitly follow.",
          fontSize = 12.5.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(
            items = uiState.blockedTopics.sorted(),
            key = { "bt_$it" },
            contentType = { "blocked_topic" },
          ) { topic ->
            CadenceFilterChip(
              label = "$topic ×",
              selected = true,
              onClick = { onRemoveBlockedTopic(topic) },
            )
          }
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = CadenceTokens.surfaceSheet,
            modifier = Modifier.weight(1f).height(44.dp),
          ) {
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) {
              if (newTopicText.isBlank()) {
                Text(
                  text = "Add topic keyword (e.g. crypto)",
                  fontSize = 13.5.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              BasicTextField(
                value = newTopicText,
                onValueChange = { newTopicText = it },
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
          TextButton(
            onClick = {
              val clean = newTopicText.trim()
              if (clean.isNotEmpty()) {
                onAddBlockedTopic(clean)
                newTopicText = ""
              }
            },
          ) {
            Text("Block", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }

    item(key = "discover_card") {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = CadenceTokens.surfaceSheet,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
          navController.navigate("choose_podcasts")
        },
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Add more shows",
              fontSize = 15.sp,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Browse categories & search podcasts to follow",
              fontSize = 12.5.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    item(key = "hidden_hdr") {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Hidden channels (${uiState.hiddenChannels.size})",
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (uiState.hiddenChannels.isNotEmpty()) {
          TextButton(onClick = onUnhideAll) {
            Text("Unhide all", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }

    if (uiState.hiddenChannels.isEmpty()) {
      item(key = "hidden_empty") {
        Text(
          text = "No hidden channels. Channels you mark \"Not interested\" appear here so you can restore them anytime.",
          fontSize = 13.5.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(
        items = uiState.hiddenChannels,
        key = { "hid_${it.channelKey}" },
        contentType = { "hidden_channel" },
      ) { ch ->
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = CadenceTokens.surfaceSheet,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          ) {
            Text(
              text = ch.channelName.ifBlank { ch.channelKey },
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { onUnhide(ch.channelKey) }) {
              Text("Unhide", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun YouTubeSyncTabContent(
  uiState: ManageFollowingUiState,
  navController: NavController,
  onToggleSyncUnfollows: (Boolean) -> Unit,
  onSyncNow: () -> Unit,
  onToggleCandidate: (String) -> Unit,
  onSelectAll: (Boolean) -> Unit,
) {
  LazyColumn(
    contentPadding =
      PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = 12.dp,
        bottom =
          echo.music.iad1tya.LocalPlayerAwareWindowInsets.current
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues()
            .calculateBottomPadding() + 32.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.fillMaxSize(),
  ) {
    item(key = "yt_status_card") {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = CadenceTokens.surfaceSheet,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(16.dp)) {
          if (!uiState.isSignedIn) {
            Text(
              text = "YouTube not connected",
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Sign in to YouTube to keep your followed shows and channels synced in real time.",
              fontSize = 13.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { navController.navigate("login") }, shape = CircleShape) {
              Text("Sign in to YouTube", fontWeight = FontWeight.SemiBold)
            }
          } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = CadenceTokens.positive,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = "Connected to YouTube",
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            val lastSyncText =
              if (uiState.lastYtSyncMs > 0L) {
                "Last synced ${DateUtils.getRelativeTimeSpanString(uiState.lastYtSyncMs)}"
              } else {
                "Not synced yet"
              }
            Text(
              text =
                if (uiState.pendingSyncCount > 0) "$lastSyncText · ${uiState.pendingSyncCount} pending"
                else lastSyncText,
              fontSize = 12.5.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Sync unfollows to YouTube",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Unsubscribes on YouTube after the 4s Undo window",
                  fontSize = 12.sp,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(checked = uiState.syncUnfollowsToYouTube, onCheckedChange = onToggleSyncUnfollows)
            }
            Button(
              onClick = onSyncNow,
              enabled = !uiState.isSyncing,
              shape = CircleShape,
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (uiState.isSyncing) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Syncing...")
              } else {
                Icon(imageVector = Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sync now", fontWeight = FontWeight.SemiBold)
              }
            }
            uiState.syncMessage?.let { msg ->
              Text(text = msg, fontSize = 12.5.sp, color = CadenceTokens.positive, fontWeight = FontWeight.Medium)
            }
          }
        }
      }
    }

    if (uiState.isSignedIn && uiState.ytCandidates.isNotEmpty()) {
      item(key = "yt_cand_hdr") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Import YouTube subscriptions (${uiState.ytCandidates.size})",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          val allSelected = uiState.checkedCandidateIds.size == uiState.ytCandidates.size
          TextButton(onClick = { onSelectAll(!allSelected) }) {
            Text(if (allSelected) "Clear" else "Select all", fontWeight = FontWeight.SemiBold)
          }
        }
      }
      items(
        items = uiState.ytCandidates,
        key = { "cand_${it.channelId}" },
        contentType = { "yt_candidate" },
      ) { candidate ->
        val checked = candidate.channelId in uiState.checkedCandidateIds
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable { onToggleCandidate(candidate.channelId) }
              .padding(vertical = 6.dp),
        ) {
          Checkbox(checked = checked, onCheckedChange = { onToggleCandidate(candidate.channelId) })
          val candCtx = androidx.compose.ui.platform.LocalContext.current
          val candDensity = androidx.compose.ui.platform.LocalDensity.current
          val candPx = remember(candDensity) { with(candDensity) { 40.dp.roundToPx() } }
          val candReq =
            remember(candidate.thumbnailUrl, candPx, candCtx) {
              echo.music.iad1tya.utils.ArtworkCacheKey.request(
                context = candCtx,
                rawUrl = candidate.thumbnailUrl,
                sizePx = candPx,
              )
            }
          AsyncImage(
            model = candReq,
            contentDescription = candidate.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(40.dp).clip(CircleShape).background(CadenceTokens.surfaceCard),
          )
          Spacer(Modifier.width(10.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = candidate.name,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (candidate.isLikelyPodcast) {
              Text(
                text = "Likely podcast / talk channel",
                fontSize = 11.5.sp,
                color = CadenceTokens.positive,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SectionLabel(text: String) {
  Text(
    text = text,
    fontSize = 13.sp,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
  )
}
