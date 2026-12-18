package com.oshostream.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oshostream.app.data.local.BookmarkEntity
import com.oshostream.app.data.local.CustomPlaylistEntity
import com.oshostream.app.data.local.DownloadEntity
import com.oshostream.app.data.local.FollowedChannelEntity
import com.oshostream.app.data.local.ListeningStats
import com.oshostream.app.data.local.OshoGenreTaxonomy
import com.oshostream.app.data.local.PlaybackProgressEntity
import com.oshostream.app.data.local.PlaylistTrackEntity
import com.oshostream.app.data.local.RoutinePlaylistSuggestion
import com.oshostream.app.data.local.SavedSeriesEntity
import com.oshostream.app.data.local.UserGenreWeightEntity
import com.oshostream.app.data.local.toDiscourseEpisode
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.model.DiscourseSeries
import com.oshostream.app.data.remote.YouTubeSpokenClient
import com.oshostream.app.player.PlaybackTickState
import com.oshostream.app.ui.components.AnimatedEqualizerBars
import com.oshostream.app.ui.components.CadenceDestructiveButton
import com.oshostream.app.ui.components.CadenceIconButton
import com.oshostream.app.ui.components.CadenceOverflowButton
import com.oshostream.app.ui.components.CadenceSecondaryButton
import com.oshostream.app.ui.components.DiscourseArtwork
import com.oshostream.app.ui.components.OshoActionPill
import com.oshostream.app.ui.components.OshoBottomSheet
import com.oshostream.app.ui.components.OshoCapsuleProgress
import com.oshostream.app.ui.components.OshoCollageArtwork
import com.oshostream.app.ui.components.OshoConfirmSheet
import com.oshostream.app.ui.components.OshoEmptyState
import com.oshostream.app.ui.components.OshoFilterChipRow
import com.oshostream.app.ui.components.OshoHeaderIconButton
import com.oshostream.app.ui.components.OshoInlineSearchField
import com.oshostream.app.ui.components.OshoOfflineBanner
import com.oshostream.app.ui.components.OshoPlayCircleButton
import com.oshostream.app.ui.components.OshoPodcastChannelCard
import com.oshostream.app.ui.components.OshoPrimaryButton
import com.oshostream.app.ui.components.OshoSectionHeader
import com.oshostream.app.ui.components.OshoSelectableChip
import com.oshostream.app.ui.components.OshoSheetOptionRow
import com.oshostream.app.ui.components.OshoStickyTopScrim
import com.oshostream.app.ui.components.OshoSurfaceCard
import com.oshostream.app.ui.components.OshoSwipeToQueueBox
import com.oshostream.app.ui.components.OshoTopTabHeader
import com.oshostream.app.ui.components.OshoUnifiedMediaRow
import com.oshostream.app.ui.components.oshoPressClickable
import com.oshostream.app.ui.components.oshoSwitchColors
import com.oshostream.app.ui.design.CadenceTheme
import com.oshostream.app.ui.design.LocalBottomDockInset
import com.oshostream.app.ui.design.cadenceBoundedWidth
import com.oshostream.app.ui.design.rememberCadenceScreenGutter
import com.oshostream.app.ui.design.rememberCadenceWindowMetrics
import com.oshostream.app.ui.theme.OshoColors
import com.oshostream.app.ui.theme.OshoMotion
import com.oshostream.app.ui.theme.OshoRadius
import com.oshostream.app.ui.theme.OshoSpacing
import com.oshostream.app.ui.theme.OshoTypography
import com.oshostream.app.ui.util.DisplayMetaFormatter
import com.oshostream.app.ui.util.QuoteCardSharer
import com.oshostream.app.ui.util.formatDuration
import com.oshostream.app.ui.util.formatRemaining
import com.oshostream.app.ui.util.formatSpokenItemSubtitle
import com.oshostream.app.ui.viewmodel.AppSettingsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext


@Composable
internal fun LibraryInsightsSheet(
  stats: ListeningStats,
  downloadsTotalMb: Float,
  streamCacheMb: Float,
  trimmedSilenceMinutes: Long,
  downloads: List<DownloadEntity>,
  genreDistribution: Map<String, Float>,
  userGenreWeights: List<UserGenreWeightEntity>,
  explorationMode: String,
  routinePlaylists: List<RoutinePlaylistSuggestion>,
  onSetExplorationMode: (String) -> Unit,
  onSetGenrePreference: (String, String) -> Unit,
  onResumeRoutinePlaylist: (RoutinePlaylistSuggestion) -> Unit,
  onClearStreamCache: () -> Unit,
  onExportNotes: () -> Unit,
  onOpenSettings: () -> Unit,
  onRequestDeleteSeriesDownloads: (title: String, slugs: List<String>) -> Unit,
  onDismiss: () -> Unit,
) {
    OshoBottomSheet(
      title = "Listening Insights & Storage",
      onDismiss = { onDismiss() },
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        SanctuaryInsightsCard(
          stats = stats,
          offlineMb = downloadsTotalMb,
          streamCacheMb = streamCacheMb,
          trimmedSilenceMinutes = trimmedSilenceMinutes,
          showManageButton = false,
          onManageStorage = {
            onDismiss()
            onOpenSettings()
          },
          onClearCache = onClearStreamCache,
        )
        // Taste & Genre DNA + Exploration Controls + Interactive Boost/Mute
        val dnaShape = RoundedCornerShape(OshoRadius.Card)
        val weightsById = remember(userGenreWeights) { userGenreWeights.associateBy { it.genreId } }
        val topDist =
          remember(genreDistribution) {
            genreDistribution.entries.sortedByDescending { it.value }.take(6)
          }
        val tunableGenres =
          remember(topDist, userGenreWeights) {
            val ids =
              (topDist.map { it.key } +
                  userGenreWeights.map { it.genreId } +
                  OshoGenreTaxonomy.ALL_L2_GENRES.take(8).map { it.id })
                .distinct()
                .take(10)
            ids.mapNotNull { id -> OshoGenreTaxonomy.L2_BY_ID[id] }
          }
        Surface(
          color = OshoColors.SurfaceCardL1,
          shape = dnaShape,
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = OshoSpacing.ScreenGutter)
              .border(0.7.dp, OshoColors.DividerHairline, dnaShape),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text("TASTE & GENRE DNA", style = OshoTypography.microBadge)
            if (topDist.isNotEmpty()) {
              topDist.forEach { (gId, frac) ->
                val pct = (frac * 100f).toInt().coerceIn(1, 100)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = OshoGenreTaxonomy.titleForGenreId(gId),
                      color = Color.White,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Medium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "$pct%",
                      color = OshoColors.TextSecondary,
                      fontSize = 11.5.sp,
                      style = OshoTypography.tabular,
                    )
                  }
                  OshoCapsuleProgress(
                    progress = frac.coerceIn(0.05f, 1f),
                    modifier = Modifier.fillMaxWidth().height(4.dp),
                  )
                }
              }
            } else {
              Text(
                text = "Listen across discourses & podcasts to map your top spoken genres.",
                color = OshoColors.TextSecondary,
                fontSize = 12.sp,
              )
            }
            Text("EXPLORATION RATIO", style = OshoTypography.microBadge)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              listOf(
                  "familiar" to "Familiar",
                  "balanced" to "Balanced",
                  "adventurous" to "Adventurous",
                )
                .forEach { (k, label) ->
                  val active = explorationMode == k
                  Surface(
                    color = if (active) Color.White else OshoColors.SurfaceElevatedL2,
                    shape = CircleShape,
                    modifier =
                      Modifier.weight(1f).clip(CircleShape).clickable { onSetExplorationMode(k) },
                  ) {
                    Text(
                      text = label,
                      color = if (active) OshoColors.CanvasObsidian else OshoColors.TextSecondary,
                      fontSize = 11.5.sp,
                      fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                      textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                      modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                      maxLines = 1,
                    )
                  }
                }
            }
            if (tunableGenres.isNotEmpty()) {
              Text("BOOST OR MUTE GENRES", style = OshoTypography.microBadge)
              tunableGenres.forEach { g ->
                val pref = weightsById[g.id]?.preferenceMode ?: "NORMAL"
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = g.shortLabel,
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  Surface(
                    color = if (pref == "BOOST") Color.White else OshoColors.SurfaceElevatedL2,
                    shape = CircleShape,
                    modifier =
                      Modifier.clip(CircleShape).clickable {
                        onSetGenrePreference(g.id, if (pref == "BOOST") "NORMAL" else "BOOST")
                      },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                      Icon(
                        Icons.Default.ThumbUp,
                        contentDescription = "Boost",
                        tint =
                          if (pref == "BOOST") OshoColors.CanvasObsidian
                          else OshoColors.TextSecondary,
                        modifier = Modifier.size(11.dp),
                      )
                      Text(
                        "Boost",
                        color =
                          if (pref == "BOOST") OshoColors.CanvasObsidian
                          else OshoColors.TextSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                  Surface(
                    color =
                      if (pref == "MUTE") OshoColors.DestructiveCoral
                      else OshoColors.SurfaceElevatedL2,
                    shape = CircleShape,
                    modifier =
                      Modifier.clip(CircleShape).clickable {
                        onSetGenrePreference(g.id, if (pref == "MUTE") "NORMAL" else "MUTE")
                      },
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                      Icon(
                        Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = "Mute",
                        tint = if (pref == "MUTE") Color.White else OshoColors.TextSecondary,
                        modifier = Modifier.size(11.dp),
                      )
                      Text(
                        "Mute",
                        color = if (pref == "MUTE") Color.White else OshoColors.TextSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                }
              }
            }
            if (routinePlaylists.isNotEmpty()) {
              Text("DETECTED ROUTINES", style = OshoTypography.microBadge)
              routinePlaylists.take(3).forEach { rt ->
                Row(
                  modifier =
                    Modifier.fillMaxWidth()
                      .clip(RoundedCornerShape(8.dp))
                      .background(OshoColors.SurfaceElevatedL2)
                      .clickable {
                        onDismiss()
                        onResumeRoutinePlaylist(rt)
                      }
                      .padding(horizontal = 10.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    Icons.Default.Schedule,
                    contentDescription = null,
                    tint = OshoColors.IceCyanTint,
                    modifier = Modifier.size(15.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      rt.title,
                      color = Color.White,
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      "${rt.badge} • ${rt.leftOffLabel}",
                      color = OshoColors.TextSecondary,
                      fontSize = 11.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "Resume",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }
        }
        if (downloads.isNotEmpty()) {
          val oshoAudioMb =
            remember(downloads) {
              downloads.filter { !it.episodeSlug.startsWith("yt") }.sumOf { it.fileSizeBytes } /
                (1024f * 1024f)
            }
          val ytAudioMb =
            remember(downloads) {
              downloads.filter { it.episodeSlug.startsWith("yt") }.sumOf { it.fileSizeBytes } /
                (1024f * 1024f)
            }
          val videoDownloadsCount =
            remember(downloads) { downloads.count { !it.localVideoPath.isNullOrBlank() } }
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text("STORAGE BY SOURCE", style = OshoTypography.microBadge)
            Text(
              text =
                "Discourses: %.1f MB  •  Podcasts & Books: %.1f MB  •  Offline Videos: %d"
                  .format(oshoAudioMb, ytAudioMb, videoDownloadsCount),
              color = OshoColors.TextSecondary,
              fontSize = 12.sp,
              style = OshoTypography.tabular,
            )
          }
          val perSeriesStats =
            downloads
              .groupBy { it.seriesSlug.ifBlank { it.seriesTitle } }
              .map { (_, list) ->
                Triple(
                  list.first().seriesTitle,
                  list.sumOf { it.fileSizeBytes } / (1024f * 1024f),
                  list.map { it.episodeSlug },
                )
              }
              .sortedByDescending { it.second }
              .take(8)
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = OshoSpacing.ScreenGutter),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text("OFFLINE STORAGE BY SERIES", style = OshoTypography.microBadge)
            perSeriesStats.forEach { (title, mb, slugs) ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "$title (${slugs.size})",
                  color = OshoColors.TextPrimary,
                  fontSize = 13.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = "%.1f MB".format(mb),
                  color = OshoColors.TextSecondary,
                  fontSize = 12.sp,
                  style = OshoTypography.tabular,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Clear",
                  color = OshoColors.DestructiveCoral,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier =
                    Modifier.clip(RoundedCornerShape(6.dp))
                      .clickable {
                        onDismiss()
                        onRequestDeleteSeriesDownloads(title, slugs)
                      }
                      .padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
        }
        OshoSheetOptionRow(
          label = "Export Notes & Progress Backup",
          subtitle = "Save bookmarks & listening history as Markdown",
          icon = Icons.Default.Share,
          onClick = {
            onDismiss()
            onExportNotes()
          },
        )
        OshoSheetOptionRow(
          label = "Audio & Playback Settings",
          icon = Icons.Default.Settings,
          onClick = {
            onDismiss()
            onOpenSettings()
          },
        )
      }
    }
}

@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OshoAppSettingsSheet(
  settings: AppSettingsState,
  streamCacheMb: Float,
  downloadsTotalMb: Float,
  explorationMode: String = "balanced",
  onUpdateSettings: ((AppSettingsState) -> AppSettingsState) -> Unit,
  onSetExplorationMode: (String) -> Unit = {},
  onClearStreamCache: () -> Unit,
  onExportNotes: () -> Unit,
  onRetakeOnboarding: () -> Unit = {},
  onExportBackupUri: (android.net.Uri) -> Unit = {},
  onRestoreBackupOrOpmlUri: (android.net.Uri) -> Unit = {},
  onOpenCloudConfig: (() -> Unit)? = null,
  onLinkYouTubeAccount: (cookieHeader: String, label: String) -> Unit = { _, _ -> },
  onDisconnectYouTubeAccount: () -> Unit = {},
  onSyncYouTubeLibrary: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val colors = CadenceTheme.colors
  var searchOpen by rememberSaveable { mutableStateOf(false) }
  var settingsQuery by remember { mutableStateOf("") }
  var expandedPicker by rememberSaveable { mutableStateOf<String?>(null) }
  var confirmResetDefaults by remember { mutableStateOf(false) }
  var confirmYouTubeDisconnect by remember { mutableStateOf(false) }
  var showYouTubeAuthSheet by remember { mutableStateOf(false) }
  val backupExportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
      uri ->
      uri?.let(onExportBackupUri)
    }
  val backupOrOpmlImportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri?.let(onRestoreBackupOrOpmlUri)
    }

  val sq = remember(settingsQuery) { settingsQuery.trim() }
  fun matches(vararg terms: String): Boolean =
    sq.isBlank() || terms.any { it.contains(sq, ignoreCase = true) }

  val listState = rememberLazyListState()
  val appContext = LocalContext.current
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  var canOverlay by remember { mutableStateOf(true) }
  LaunchedEffect(appContext) {
    canOverlay =
      withContext(Dispatchers.Default) {
        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M ||
          android.provider.Settings.canDrawOverlays(appContext)
      }
  }
  DisposableEffect(lifecycleOwner, appContext) {
    val obs =
      androidx.lifecycle.LifecycleEventObserver { _, ev ->
        if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
          val nextOverlay =
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M ||
              android.provider.Settings.canDrawOverlays(appContext)
          if (nextOverlay != canOverlay) canOverlay = nextOverlay
          com.oshostream.app.player.LiveCapsuleBridge.notifyPermissionChanged()
        }
      }
    lifecycleOwner.lifecycle.addObserver(obs)
    onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    BackHandler {
      when {
        searchOpen -> {
          searchOpen = false
          settingsQuery = ""
        }
        else -> onDismiss()
      }
    }

    Column(
      modifier =
        Modifier.fillMaxSize()
          .background(colors.canvas)
          .statusBarsPadding()
          .navigationBarsPadding()
          .imePadding()
    ) {
      // Minimalist top app bar (zero clipped tabs)
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = colors.textPrimary,
            )
          }
          Text(
            text = "Settings",
            color = colors.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
          )
        }
        IconButton(
          onClick = {
            searchOpen = !searchOpen
            if (!searchOpen) settingsQuery = ""
          }
        ) {
          Icon(
            imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
            contentDescription = if (searchOpen) "Close search" else "Search settings",
            tint = if (searchOpen) colors.accent else colors.textSecondary,
          )
        }
      }
      HorizontalDivider(color = colors.divider, thickness = 0.6.dp)

      AnimatedVisibility(
        visible = searchOpen,
        enter = expandVertically(tween(160)) + fadeIn(tween(140)),
        exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
      ) {
        Column(modifier = Modifier.fillMaxWidth().background(colors.canvas)) {
          OshoInlineSearchField(
            value = settingsQuery,
            onValueChange = { settingsQuery = it },
            placeholder = "Filter settings (speed, cache, youtube...)",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          )
          HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
        }
      }

      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        // 1. ACCOUNT
        val showAccount =
          matches("youtube", "account", "sign in", "subscriptions", "history", "sync", "likes")
        if (showAccount) {
          item(key = "sec_account", contentType = "settings_group") {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
              SettingsSectionLabel("ACCOUNT")
              SettingsGroupSurface {
                if (!settings.youtubeAccountLinked) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(
                      modifier = Modifier.weight(1f).padding(end = 12.dp),
                      verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      Text(
                        text = "YouTube Account",
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                      )
                      Text(
                        text = "Optional • Sync subscriptions & history ad-free",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                      )
                    }
                    Box(
                      modifier =
                        Modifier.clip(CircleShape)
                          .background(colors.accentMuted)
                          .border(
                            0.8.dp,
                            colors.accent.copy(alpha = 0.35f),
                            CircleShape,
                          )
                          .clickable { showYouTubeAuthSheet = true }
                    ) {
                      Text(
                        text = "Sign in",
                        color = colors.accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                      )
                    }
                  }
                } else {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(
                      modifier = Modifier.weight(1f).padding(end = 10.dp),
                      verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                      ) {
                        Text(
                          text = settings.youtubeAccountLabel.ifBlank { "YouTube Account" },
                          color = colors.textPrimary,
                          fontSize = 14.sp,
                          fontWeight = FontWeight.SemiBold,
                        )
                        Box(
                          modifier =
                            Modifier.clip(CircleShape)
                              .background(colors.success.copy(alpha = 0.14f))
                        ) {
                          Text(
                            text = "Connected",
                            color = colors.success,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                          )
                        }
                      }
                      Text(
                        text = "Ad-free direct streams • Encrypted on device",
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                      )
                    }
                    Text(
                      text = "Sync",
                      color = colors.accent,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.SemiBold,
                      modifier =
                        Modifier.clip(CircleShape)
                          .clickable(onClick = onSyncYouTubeLibrary)
                          .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                  }
                  HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  SettingsCleanSwitchRow(
                    title = "Import Subscriptions & History",
                    subtitle = "Hide talks already watched on YouTube",
                    checked = settings.youtubeSyncReadEnabled,
                  ) { v ->
                    onUpdateSettings { it.copy(youtubeSyncReadEnabled = v) }
                  }
                  HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  SettingsCleanSwitchRow(
                    title = "Sync Likes & Progress Back",
                    checked = settings.youtubeSyncWriteEnabled,
                  ) { v ->
                    onUpdateSettings { it.copy(youtubeSyncWriteEnabled = v) }
                  }
                  HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  Row(
                    modifier =
                      Modifier.fillMaxWidth()
                        .clickable {
                          if (!confirmYouTubeDisconnect) {
                            confirmYouTubeDisconnect = true
                          } else {
                            confirmYouTubeDisconnect = false
                            onDisconnectYouTubeAccount()
                          }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text =
                        if (confirmYouTubeDisconnect) "Tap again to confirm Disconnect"
                        else "Disconnect YouTube Account",
                      color = colors.error,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Medium,
                    )
                  }
                }
              }
            }
          }
        }

        // 2. PLAYBACK & VIDEO
        val showAutoPlay = matches("auto-play", "autoplay", "next talk", "continuous", "queue")
        val showSponsor = matches("skip", "intro", "sponsor", "ad")
        val showSmartRewind = matches("smart rewind", "rewind", "pause")
        val showSpeed = matches("speed", "default speed", "0.85x", "1.0x", "1.25x", "1.5x")
        val showSkipIntervals = matches("skip", "interval", "10s", "15s", "30s", "back", "forward")
        val showPip =
          matches("pip", "picture-in-picture", "picture in picture", "floating", "video")
        val showLiveCapsule =
          matches(
            "live capsule",
            "capsule",
            "dynamic island",
            "live alert",
            "island",
            "floating",
            "cutout",
          )
        val showCaptions = matches("captions", "subtitles", "video")
        val hasAnyPlaybackRow =
          showAutoPlay ||
            showSponsor ||
            showSmartRewind ||
            showSpeed ||
            showSkipIntervals ||
            showPip ||
            showLiveCapsule ||
            showCaptions
        if (hasAnyPlaybackRow) {
          item(key = "sec_playback", contentType = "settings_group") {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
              SettingsSectionLabel("PLAYBACK & VIDEO")
              SettingsGroupSurface {
                var needsDivider = false
                if (showAutoPlay) {
                  needsDivider = true
                  SettingsCleanSwitchRow(
                    title = "Auto-play next talk",
                    subtitle = "Continue with related talks after queue ends",
                    checked = settings.continuousPlay,
                  ) { v ->
                    onUpdateSettings { it.copy(continuousPlay = v) }
                  }
                }
                if (showSponsor) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  SettingsCleanSwitchRow(
                    title = "Skip intros & sponsors",
                    subtitle = "Auto-jump baked-in reads with Undo",
                    checked = settings.sponsorBlockEnabled,
                  ) { v ->
                    onUpdateSettings { it.copy(sponsorBlockEnabled = v) }
                  }
                }
                if (showSmartRewind) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  SettingsCleanSwitchRow(
                    title = "Smart Rewind",
                    subtitle = "Step back 7s when resuming after a pause",
                    checked = settings.smartRewind,
                  ) { v ->
                    onUpdateSettings { it.copy(smartRewind = v) }
                  }
                }
                if (showSpeed) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  val speedLabel =
                    if (settings.defaultSpeed % 1f == 0f) "${settings.defaultSpeed.toInt()}.0x"
                    else "${settings.defaultSpeed}x"
                  val speedChoices = remember { listOf(0.85f, 1.0f, 1.15f, 1.25f, 1.5f) }
                  SettingsExpandablePickerRow(
                    title = "Default Speed",
                    valueLabel = speedLabel,
                    expanded = expandedPicker == "speed",
                    onToggleExpand = {
                      expandedPicker = if (expandedPicker == "speed") null else "speed"
                    },
                  ) {
                    speedChoices.forEach { spd ->
                      val lbl = if (spd == 1.0f) "1.0x" else "${spd}x"
                      SettingsQuietChip(
                        label = lbl,
                        selected = kotlin.math.abs(settings.defaultSpeed - spd) < 0.01f,
                        onClick = {
                          onUpdateSettings { it.copy(defaultSpeed = spd) }
                          expandedPicker = null
                        },
                      )
                    }
                  }
                }
                if (showSkipIntervals) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  val skipChoices = remember { listOf(10 to 30, 15 to 30, 10 to 15, 15 to 15) }
                  SettingsExpandablePickerRow(
                    title = "Skip Intervals",
                    valueLabel = "-${settings.skipBackSec}s / +${settings.skipForwardSec}s",
                    expanded = expandedPicker == "skip",
                    onToggleExpand = {
                      expandedPicker = if (expandedPicker == "skip") null else "skip"
                    },
                  ) {
                    skipChoices.forEach { (b, f) ->
                      SettingsQuietChip(
                        label = "-${b}s / +${f}s",
                        selected = settings.skipBackSec == b && settings.skipForwardSec == f,
                        onClick = {
                          onUpdateSettings { it.copy(skipBackSec = b, skipForwardSec = f) }
                          expandedPicker = null
                        },
                      )
                    }
                  }
                }
                if (showPip) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  SettingsCleanSwitchRow(
                    title = "Picture-in-Picture",
                    subtitle = "Keep video floating when switching apps",
                    checked = settings.pipEnabled,
                  ) { v ->
                    onUpdateSettings { it.copy(pipEnabled = v) }
                  }
                }
                if (showLiveCapsule) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  SettingsLiveCapsuleRow(
                    enabled = settings.liveCapsuleEnabled,
                    canOverlay = canOverlay,
                    onToggle = { v ->
                      onUpdateSettings { it.copy(liveCapsuleEnabled = v) }
                      if (
                        v &&
                          !canOverlay &&
                          android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M
                      ) {
                        runCatching {
                          appContext.startActivity(
                            android.content
                              .Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${appContext.packageName}"),
                              )
                              .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                          )
                        }
                      }
                    },
                    onRequestOverlay = {
                      runCatching {
                        appContext.startActivity(
                          android.content
                            .Intent(
                              android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                              android.net.Uri.parse("package:${appContext.packageName}"),
                            )
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                      }
                    },
                  )
                }
                if (showCaptions) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  SettingsCleanSwitchRow(
                    title = "Show captions by default",
                    checked = settings.videoSubtitlesEnabled,
                  ) { v ->
                    onUpdateSettings { it.copy(videoSubtitlesEnabled = v) }
                  }
                }
              }
            }
          }
        }

        // 3. OFFLINE & STORAGE
        val showOffline = matches("offline", "downloaded")
        val showQuality =
          matches("quality", "audio quality", "streaming", "download", "saver", "high")
        val showAutoDl = matches("auto-download", "download next", "wifi", "wi-fi")
        val showCleanup = matches("remove", "finished", "downloads", "cleanup")
        val showCache = matches("cache", "temporary", "storage", "clear")
        if (showOffline || showQuality || showAutoDl || showCleanup || showCache) {
          item(key = "sec_storage", contentType = "settings_group") {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
              SettingsSectionLabel("OFFLINE & STORAGE")
              SettingsGroupSurface {
                var needsDivider = false
                if (showOffline) {
                  needsDivider = true
                  SettingsCleanSwitchRow(
                    title = "Offline Mode",
                    subtitle = "Play downloaded talks only",
                    checked = settings.offlineMode,
                  ) { v ->
                    onUpdateSettings { it.copy(offlineMode = v) }
                  }
                }
                if (showQuality) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  val qualityLabel =
                    when (settings.streamQualityMode) {
                      "saver" -> "Data Saver"
                      "high" -> "High"
                      else -> "Auto"
                    }
                  val qualityChoices = remember {
                    listOf("auto" to "Auto", "saver" to "Data Saver", "high" to "High")
                  }
                  SettingsExpandablePickerRow(
                    title = "Audio Quality",
                    valueLabel = qualityLabel,
                    expanded = expandedPicker == "quality",
                    onToggleExpand = {
                      expandedPicker = if (expandedPicker == "quality") null else "quality"
                    },
                  ) {
                    qualityChoices.forEach { (k, lbl) ->
                      SettingsQuietChip(
                        label = lbl,
                        selected = settings.streamQualityMode == k,
                        onClick = {
                          onUpdateSettings { it.copy(streamQualityMode = k) }
                          expandedPicker = null
                        },
                      )
                    }
                  }
                }
                if (showAutoDl) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  SettingsCleanSwitchRow(
                    title = "Auto-download next 2 on Wi-Fi",
                    checked = settings.wifiAutoDlNext2,
                  ) { v ->
                    onUpdateSettings { it.copy(wifiAutoDlNext2 = v) }
                  }
                }
                if (showCleanup) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  SettingsCleanSwitchRow(
                    title = "Remove finished downloads",
                    checked = settings.autoCleanupCompleted,
                  ) { v ->
                    onUpdateSettings { it.copy(autoCleanupCompleted = v) }
                  }
                }
                if (showCache) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(
                      modifier = Modifier.weight(1f).padding(end = 10.dp),
                      verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                      Text(
                        text = "Audio Cache",
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                      )
                      Text(
                        text =
                          "%.1f MB cached • %.1f MB downloaded"
                            .format(streamCacheMb, downloadsTotalMb),
                        color = colors.textSecondary,
                        fontSize = 11.5.sp,
                        style = OshoTypography.tabular,
                      )
                    }
                    Text(
                      text = "Clear",
                      color = colors.accent,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.SemiBold,
                      modifier =
                        Modifier.clip(CircleShape)
                          .clickable(onClick = onClearStreamCache)
                          .padding(horizontal = 8.dp, vertical = 5.dp),
                    )
                  }
                }
              }
            }
          }
        }

        // 4. DISCOVERY & DATA
        val showDiscoveryBalance = matches("discovery", "feed", "familiar", "balanced", "discover")
        val showInterests = matches("interests", "languages", "onboarding", "topics")
        val showSaveBackup = matches("save backup", "backup", "json")
        val showRestore = matches("restore", "import", "opml")
        val showExportNotes = matches("export", "notes", "bookmarks", "highlights", "progress")
        if (
          showDiscoveryBalance || showInterests || showSaveBackup || showRestore || showExportNotes
        ) {
          item(key = "sec_data", contentType = "settings_group") {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
              SettingsSectionLabel("DISCOVERY & DATA")
              SettingsGroupSurface {
                var needsDivider = false
                if (showDiscoveryBalance) {
                  needsDivider = true
                  val balanceLabel =
                    when (explorationMode) {
                      "familiar" -> "Familiar"
                      "adventurous" -> "Discover New"
                      else -> "Balanced"
                    }
                  val balanceChoices = remember {
                    listOf(
                      "familiar" to "Familiar",
                      "balanced" to "Balanced",
                      "adventurous" to "Discover New",
                    )
                  }
                  SettingsExpandablePickerRow(
                    title = "Discovery Balance",
                    valueLabel = balanceLabel,
                    expanded = expandedPicker == "discovery",
                    onToggleExpand = {
                      expandedPicker = if (expandedPicker == "discovery") null else "discovery"
                    },
                  ) {
                    balanceChoices.forEach { (k, lbl) ->
                      SettingsQuietChip(
                        label = lbl,
                        selected = explorationMode == k,
                        onClick = {
                          onSetExplorationMode(k)
                          expandedPicker = null
                        },
                      )
                    }
                  }
                }
                if (showInterests) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  SettingsChevronRow(
                    title = "Update Interests & Languages",
                    onClick = onRetakeOnboarding,
                  )
                }
                if (showSaveBackup) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  SettingsChevronRow(title = "Save Backup") {
                    backupExportLauncher.launch("cadence_backup.json")
                  }
                }
                if (showRestore) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  needsDivider = true
                  SettingsChevronRow(title = "Restore or Import OPML") {
                    backupOrOpmlImportLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                  }
                }
                if (showExportNotes) {
                  if (needsDivider) HorizontalDivider(color = colors.divider, thickness = 0.6.dp)
                  SettingsChevronRow(title = "Export Notes & Highlights", onClick = onExportNotes)
                }
              }
            }
          }
        }

        // 5. QUIET RESET FOOTER
        if (sq.isBlank() || matches("reset", "defaults")) {
          item(key = "sec_reset", contentType = "settings_reset") {
            if (!confirmResetDefaults) {
              Box(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Reset Playback & Audio Defaults",
                  color = colors.error.copy(alpha = 0.85f),
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                  modifier =
                    Modifier.clip(CircleShape)
                      .clickable { confirmResetDefaults = true }
                      .padding(horizontal = 14.dp, vertical = 8.dp),
                )
              }
            } else {
              val resetShape = RoundedCornerShape(14.dp)
              Column(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(resetShape)
                    .background(colors.surface1)
                    .border(0.7.dp, colors.error.copy(alpha = 0.35f), resetShape)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text =
                    "Reset playback speed, skip intervals, and toggles to defaults? Your library and downloads stay intact.",
                  color = colors.textSecondary,
                  fontSize = 12.sp,
                  lineHeight = 16.sp,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  CadenceSecondaryButton(
                    label = "Cancel",
                    onClick = { confirmResetDefaults = false },
                    modifier = Modifier.weight(1f),
                  )
                  CadenceDestructiveButton(
                    label = "Reset",
                    onClick = {
                      confirmResetDefaults = false
                      onUpdateSettings { cur ->
                        AppSettingsState(
                          youtubeAccountLinked = cur.youtubeAccountLinked,
                          youtubeAccountLabel = cur.youtubeAccountLabel,
                          youtubeSyncReadEnabled = cur.youtubeSyncReadEnabled,
                          youtubeSyncWriteEnabled = cur.youtubeSyncWriteEnabled,
                          youtubeLastSyncAtMs = cur.youtubeLastSyncAtMs,
                        )
                      }
                    },
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }
      }
    }

    if (showYouTubeAuthSheet) {
      com.oshostream.app.ui.components.YouTubeAuthSheet(
        onCookiesCaptured = onLinkYouTubeAccount,
        onDismiss = { showYouTubeAuthSheet = false },
      )
    }
  }
}

@Composable
private fun SettingsSectionLabel(title: String) {
  Text(
    text = title,
    color = CadenceTheme.colors.textMuted,
    fontSize = 11.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = 0.7.sp,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

@Composable
private fun SettingsLiveCapsuleRow(
  enabled: Boolean,
  canOverlay: Boolean,
  onToggle: (Boolean) -> Unit,
  onRequestOverlay: () -> Unit,
) {
  SettingsCleanSwitchRow(
    title = "Live Capsule (Dynamic Island)",
    subtitle =
      when {
        !enabled -> "Floating cutout pill & quick-switch card outside Cadence"
        !canOverlay -> "Permission required: tap 'Allow Display over other apps' below"
        else -> "Active outside Cadence • Swipe pill left/right to hide"
      },
    checked = enabled,
    onToggle = onToggle,
  )
  if (enabled) {
    val snap by com.oshostream.app.player.LiveCapsuleBridge.snapshot.collectAsStateWithLifecycle()
    val hasActive = snap.episode != null
    if ((!canOverlay && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) ||
      hasActive
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!canOverlay && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
          SettingsQuietChip(
            label = "Allow Display over other apps",
            selected = true,
            onClick = onRequestOverlay,
          )
        } else if (hasActive) {
          SettingsQuietChip(
            label = "Preview Live Capsule",
            selected = false,
            onClick = { com.oshostream.app.player.LiveCapsuleBridge.triggerPreviewWindow(15_000L) },
          )
        }
      }
    }
  }
}

@Composable
private fun SettingsGroupSurface(content: @Composable ColumnScope.() -> Unit) {
  val groupShape = RoundedCornerShape(15.dp)
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(groupShape)
        .background(CadenceTheme.colors.surface1)
        .border(0.6.dp, CadenceTheme.colors.divider, groupShape),
    content = content,
  )
}

@Composable
private fun SettingsCleanSwitchRow(
  title: String,
  subtitle: String? = null,
  checked: Boolean,
  onToggle: (Boolean) -> Unit,
) {
  val colors = CadenceTheme.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .toggleable(value = checked, role = Role.Switch, onValueChange = onToggle)
        .padding(horizontal = 14.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      modifier = Modifier.weight(1f).padding(end = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        color = colors.textPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(text = subtitle, color = colors.textSecondary, fontSize = 11.5.sp, lineHeight = 15.sp)
      }
    }
    Switch(checked = checked, onCheckedChange = null, colors = oshoSwitchColors())
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsExpandablePickerRow(
  title: String,
  valueLabel: String,
  expanded: Boolean,
  onToggleExpand: () -> Unit,
  chips: @Composable FlowRowScope.() -> Unit,
) {
  val colors = CadenceTheme.colors
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clickable(onClick = onToggleExpand)
          .padding(horizontal = 14.dp, vertical = 13.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = title,
        color = colors.textPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = valueLabel,
          color = colors.accent,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          style = OshoTypography.tabular,
        )
        Icon(
          imageVector =
            if (expanded) Icons.Default.ExpandMore
            else Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = null,
          tint = colors.textMuted,
          modifier = Modifier.size(16.dp),
        )
      }
    }
    AnimatedVisibility(
      visible = expanded,
      enter = expandVertically(tween(160)) + fadeIn(tween(140)),
      exit = shrinkVertically(tween(140)) + fadeOut(tween(120)),
    ) {
      FlowRow(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = chips,
      )
    }
  }
}

@Composable
private fun SettingsQuietChip(label: String, selected: Boolean, onClick: () -> Unit) {
  val colors = CadenceTheme.colors
  val chipShape = RoundedCornerShape(9.dp)
  Box(
    modifier =
      Modifier.clip(chipShape)
        .background(if (selected) colors.accentMuted else colors.surface2)
        .border(
          0.7.dp,
          if (selected) colors.accent.copy(alpha = 0.45f) else colors.divider,
          chipShape,
        )
        .clickable(onClick = onClick)
  ) {
    Text(
      text = label,
      color = if (selected) colors.accent else colors.textSecondary,
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
      style = OshoTypography.tabular,
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
    )
  }
}

@Composable
private fun SettingsChevronRow(title: String, onClick: () -> Unit) {
  val colors = CadenceTheme.colors
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp, vertical = 13.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(text = title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Icon(
      imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
      contentDescription = null,
      tint = colors.textMuted,
      modifier = Modifier.size(17.dp),
    )
  }
}

@Composable
private fun SanctuaryInsightsCard(
  stats: ListeningStats,
  offlineMb: Float,
  streamCacheMb: Float,
  trimmedSilenceMinutes: Long = 0L,
  showManageButton: Boolean,
  onManageStorage: () -> Unit,
  onClearCache: () -> Unit,
) {
  val totalMb = (offlineMb + streamCacheMb).coerceAtLeast(0f)
  val offlineRatio = (offlineMb / 512f).coerceIn(0f, 1f)
  val cacheRatio = ((offlineMb + streamCacheMb) / 512f).coerceIn(offlineRatio, 1f)
  val cardShape = RoundedCornerShape(OshoRadius.Card)

  Surface(
    color = Color.Transparent,
    shape = cardShape,
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = OshoSpacing.ScreenGutter)
        .clip(cardShape)
        .background(
          Brush.linearGradient(listOf(OshoColors.SurfaceElevatedL2, OshoColors.SurfaceCardL1))
        ),
  ) {
    Column(
      modifier = Modifier.padding(OshoSpacing.HeroPad),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        InsightStat("Listened", "%.1f hrs".format(stats.totalMinutes / 60f))
        InsightStat("Daily Streak", "${stats.streakDays}d")
        InsightStat("Completed", "${stats.completedTalks}")
        if (trimmedSilenceMinutes > 0L) {
          InsightStat("Silence Saved", "${trimmedSilenceMinutes}m")
        }
      }
      if (stats.dailyMinutes7d.size == 7) {
        val maxMin = (stats.dailyMinutes7d.maxOrNull() ?: 1).coerceAtLeast(15)
        val weekTotal = stats.dailyMinutes7d.sum()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Last 7 Days", style = OshoTypography.meta)
            Text(
              text = "${weekTotal}m",
              color = OshoColors.TextSecondary,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              style = OshoTypography.tabular,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth().height(26.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
          ) {
            stats.dailyMinutes7d.forEachIndexed { idx, mins ->
              val ratio = (mins.toFloat() / maxMin.toFloat()).coerceIn(0f, 1f)
              val barHeight = (4f + 22f * ratio).dp
              val isToday = idx == 6
              Box(
                modifier =
                  Modifier.weight(1f)
                    .height(barHeight)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                      when {
                        mins > 0 && isToday -> OshoColors.AccentGlow
                        mins > 0 -> OshoColors.AccentPrimary
                        else -> OshoColors.SurfaceControlTint
                      }
                    )
              )
            }
          }
        }
      }
      HorizontalDivider(color = OshoColors.DividerHairline)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Storage • %.0f MB offline + %.0f MB cached".format(offlineMb, streamCacheMb),
            style = OshoTypography.meta.merge(OshoTypography.tabular),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier =
              Modifier.defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { if (showManageButton) onManageStorage() else onClearCache() }
                .padding(horizontal = 6.dp),
          ) {
            Text(
              text = if (showManageButton) "Manage" else "Clear Cache",
              color = OshoColors.AccentGlow,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
            )
            if (showManageButton) {
              Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = OshoColors.AccentGlow,
                modifier = Modifier.size(16.dp),
              )
            }
          }
        }
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .height(6.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.08f))
        ) {
          val activeOfflineFrac = offlineRatio.coerceIn(0f, 1f)
          val cacheOnlyFrac =
            (cacheRatio - offlineRatio).coerceAtLeast(0f).coerceIn(0f, 1f - activeOfflineFrac)
          if (activeOfflineFrac > 0.005f) {
            Box(
              modifier =
                Modifier.fillMaxWidth(activeOfflineFrac)
                  .fillMaxHeight()
                  .background(OshoColors.AccentPrimary)
            )
          }
          if (cacheOnlyFrac > 0.005f) {
            Box(
              modifier =
                Modifier.fillMaxWidth(cacheOnlyFrac / (1f - activeOfflineFrac).coerceAtLeast(0.01f))
                  .fillMaxHeight()
                  .background(OshoColors.SuccessEmerald)
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(OshoColors.AccentPrimary))
            Text("Offline %.0f MB".format(offlineMb), style = OshoTypography.meta)
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(OshoColors.SuccessEmerald))
            Text("Cache %.0f MB".format(streamCacheMb), style = OshoTypography.meta)
          }
        }
        if (totalMb > 0f) {
          Text(
            text = "%.0f MB total local audio footprint".format(totalMb),
            color = OshoColors.TextTertiary,
            fontSize = 11.sp,
            style = OshoTypography.tabular,
          )
        }
      }
    }
  }
}

@Composable
private fun InsightStat(label: String, value: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(
      value,
      color = OshoColors.TextPrimary,
      fontSize = 17.sp,
      fontWeight = FontWeight.Bold,
      style = OshoTypography.tabular,
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(label, color = OshoColors.TextSecondary, fontSize = 11.5.sp)
  }
}