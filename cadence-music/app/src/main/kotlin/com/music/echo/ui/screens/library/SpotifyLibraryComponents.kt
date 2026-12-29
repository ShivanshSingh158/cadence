package echo.music.iad1tya.ui.screens.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import echo.music.iad1tya.R
import echo.music.iad1tya.constants.LibraryFilter
import echo.music.iad1tya.constants.LibraryViewType
import echo.music.iad1tya.constants.MixSortType

@Composable
fun SpotifyLibraryHeader(
  isSearchActive: Boolean,
  searchQuery: String,
  onSearchQueryChange: (String) -> Unit,
  onSearchToggle: (Boolean) -> Unit,
  onAvatarClick: () -> Unit,
  onCreateClick: () -> Unit,
  isSpotifyTabSelected: Boolean = false,
  onSpotifyClick: () -> Unit = {},
  accountImageUrl: String? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val (accountName, _) =
    echo.music.iad1tya.utils.rememberPreference(
      key = echo.music.iad1tya.constants.AccountNameKey,
      defaultValue = "",
    )
  val focusRequester = remember { FocusRequester() }
  LaunchedEffect(isSearchActive) {
    if (isSearchActive) {
      focusRequester.requestFocus()
    }
  }

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .background(echo.music.iad1tya.ui.theme.CadenceTokens.canvas)
        .statusBarsPadding()
        .padding(top = 8.dp, bottom = 6.dp),
  ) {
    if (isSearchActive) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .padding(horizontal = 4.dp),
      ) {
        IconButton(
          onClick = {
            onSearchQueryChange("")
            onSearchToggle(false)
          },
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.arrow_back),
            contentDescription = "Back",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
          )
        }

        Box(modifier = Modifier.weight(1f)) {
          if (searchQuery.isEmpty()) {
            Text(
              text = "Search in Library",
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 15.sp,
              maxLines = 1,
            )
          }
          BasicTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {}),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
          )
        }

        if (searchQuery.isNotEmpty()) {
          IconButton(
            onClick = { onSearchQueryChange("") },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.close),
              contentDescription = "Clear",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().height(50.dp).padding(start = 16.dp, end = 6.dp),
      ) {
        // Unified AccountAvatar (identical to Home, Search, and Podcasts)
        Box(
          modifier = Modifier.clip(CircleShape).clickable(onClick = onAvatarClick),
        ) {
          echo.music.iad1tya.ui.screens.home.AccountAvatar(
            name = accountName.ifBlank { "Guest" },
            imageUrl = accountImageUrl,
            size = 32.dp,
          )
        }

        Spacer(Modifier.width(12.dp))

        Text(
          text = "Your Library",
          color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
          fontSize = 21.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.4).sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )

        // Clean thin-stroke bare top-bar action icons: [Spotify] [Search] [+]
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(0.dp),
        ) {
          IconButton(
            onClick = onSpotifyClick,
            modifier = Modifier.size(48.dp),
          ) {
            Icon(
              painter = painterResource(R.drawable.ic_spotify),
              contentDescription = "Spotify",
              tint =
                if (isSpotifyTabSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
              modifier = Modifier.size(24.dp),
            )
          }

          IconButton(
            onClick = { onSearchToggle(true) },
            modifier = Modifier.size(48.dp),
          ) {
            val iconTint = MaterialTheme.colorScheme.onSurface
            Canvas(modifier = Modifier.size(23.dp)) {
              val stroke = 2.dp.toPx()
              val radius = size.minDimension * 0.36f
              val center = Offset(size.width * 0.43f, size.height * 0.43f)
              drawCircle(
                color = iconTint,
                radius = radius,
                center = center,
                style = Stroke(width = stroke),
              )
              val start = Offset(
                center.x + radius * 0.72f,
                center.y + radius * 0.72f,
              )
              val end = Offset(size.width * 0.92f, size.height * 0.92f)
              drawLine(
                color = iconTint,
                start = start,
                end = end,
                strokeWidth = stroke,
                cap = StrokeCap.Round,
              )
            }
          }

          IconButton(
            onClick = onCreateClick,
            modifier = Modifier.size(48.dp),
          ) {
            val iconTint = MaterialTheme.colorScheme.onSurface
            Canvas(modifier = Modifier.size(24.dp)) {
              val stroke = 2.dp.toPx()
              val midX = size.width / 2f
              val midY = size.height / 2f
              val pad = size.minDimension * 0.08f
              drawLine(
                color = iconTint,
                start = Offset(midX, pad),
                end = Offset(midX, size.height - pad),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
              )
              drawLine(
                color = iconTint,
                start = Offset(pad, midY),
                end = Offset(size.width - pad, midY),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun SpotifyLibraryFilterRow(
  activeFilter: LibraryFilter,
  isSpotifyTabSelected: Boolean,
  showLocalChip: Boolean = true,
  onSelectFilter: (LibraryFilter) -> Unit,
  onSelectSpotify: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val filters =
    remember(showLocalChip) {
      buildList {
        add(LibraryFilter.PLAYLISTS to "Playlists")
        add(LibraryFilter.PODCASTS to "Podcasts")
        add(LibraryFilter.DOWNLOADED to "Downloaded")
        add(LibraryFilter.SONGS to "Songs")
        add(LibraryFilter.ALBUMS to "Albums")
        add(LibraryFilter.ARTISTS to "Artists")
        if (showLocalChip) add(LibraryFilter.LOCAL to "Local")
      }
    }

  LazyRow(
    modifier =
      modifier
        .fillMaxWidth()
        .background(echo.music.iad1tya.ui.theme.CadenceTokens.canvas)
        .padding(vertical = 2.dp),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    items(filters, key = { it.first.name }) { (filter, label) ->
      val selected = !isSpotifyTabSelected && activeFilter == filter
      echo.music.iad1tya.ui.component.CadenceFilterChip(
        label = label,
        selected = selected,
        onClick = { onSelectFilter(filter) },
      )
    }
  }
}

@Composable
fun <T : Enum<T>> SpotifyMinimalSortHeader(
  sortType: T,
  sortDescending: Boolean,
  onSortTypeChange: (T) -> Unit,
  onSortDescendingChange: (Boolean) -> Unit,
  sortTypeText: (T) -> Int,
  trailingText: String? = null,
  viewType: LibraryViewType? = null,
  onToggleViewType: (() -> Unit)? = null,
  extraActions: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var showSortSheet by remember { mutableStateOf(false) }
  val values = sortType.declaringJavaClass.enumConstants?.toList().orEmpty()

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier =
        Modifier.clip(RoundedCornerShape(8.dp))
          .clickable { showSortSheet = true }
          .padding(vertical = 10.dp, horizontal = 4.dp),
    ) {
      Icon(
        painter =
          painterResource(
            if (sortDescending) R.drawable.arrow_downward else R.drawable.arrow_upward,
          ),
        contentDescription = "Sort order",
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = androidx.compose.ui.res.stringResource(sortTypeText(sortType)),
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.SemiBold,
      )
    }

    if (showSortSheet) {
      val optionLabels = values.map { option ->
        androidx.compose.ui.res.stringResource(sortTypeText(option)) to (option == sortType)
      }
      LibrarySortBySheet(
        options = optionLabels,
        onSelect = { idx ->
          val chosen = values.getOrNull(idx)
          if (chosen != null) {
            if (chosen == sortType) onSortDescendingChange(!sortDescending)
            else onSortTypeChange(chosen)
          }
          showSortSheet = false
        },
        onDismiss = { showSortSheet = false },
      )
    }

    Spacer(Modifier.weight(1f))

    if (!trailingText.isNullOrBlank()) {
      Text(
        text = trailingText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (extraActions != null) {
      Spacer(Modifier.width(4.dp))
      extraActions()
    }

    if (viewType != null && onToggleViewType != null) {
      IconButton(
        onClick = onToggleViewType,
        modifier = Modifier.size(48.dp),
      ) {
        Icon(
          painter =
            painterResource(
              if (viewType == LibraryViewType.LIST) R.drawable.grid_view else R.drawable.list,
            ),
          contentDescription = "Toggle view",
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyLibrarySortBar(
  sortType: MixSortType,
  sortDescending: Boolean,
  viewType: LibraryViewType,
  onSortTypeChange: (MixSortType) -> Unit,
  onSortDescendingChange: (Boolean) -> Unit,
  onToggleViewType: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showSortSheet by remember { mutableStateOf(false) }
  val sortLabel =
    when (sortType) {
      MixSortType.LAST_UPDATED -> "Recents"
      MixSortType.CREATE_DATE -> "Recently added"
      MixSortType.NAME -> "Alphabetical"
    }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier =
        Modifier.heightIn(min = 48.dp)
          .clip(RoundedCornerShape(8.dp))
          .clickable { showSortSheet = true }
          .padding(horizontal = 4.dp),
    ) {
      Icon(
        painter =
          painterResource(
            if (sortDescending) R.drawable.arrow_downward else R.drawable.arrow_upward,
          ),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = sortLabel,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
      )
    }

    IconButton(onClick = onToggleViewType) {
      Icon(
        painter =
          painterResource(
            if (viewType == LibraryViewType.LIST) R.drawable.grid_view else R.drawable.list,
          ),
        contentDescription = "Toggle View",
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
        modifier = Modifier.size(22.dp),
      )
    }
  }

  if (showSortSheet) {
    LibrarySortBySheet(
      options =
        listOf(
          "Recents" to (sortType == MixSortType.LAST_UPDATED),
          "Recently added" to (sortType == MixSortType.CREATE_DATE),
          "Alphabetical" to (sortType == MixSortType.NAME),
        ),
      onSelect = { idx ->
        val chosen =
          when (idx) {
            0 -> MixSortType.LAST_UPDATED
            1 -> MixSortType.CREATE_DATE
            else -> MixSortType.NAME
          }
        if (sortType == chosen) {
          onSortDescendingChange(!sortDescending)
        } else {
          onSortTypeChange(chosen)
          onSortDescendingChange(chosen != MixSortType.NAME)
        }
        showSortSheet = false
      },
      onDismiss = { showSortSheet = false },
    )
  }
}

/** Spotify-exact "Sort by" bottom sheet with primary-accent checkmark on active option. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySortBySheet(
  options: List<Pair<String, Boolean>>,
  onSelect: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetBg =
    if (MaterialTheme.colorScheme.background == Color.White) MaterialTheme.colorScheme.surfaceContainerLow
    else echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetBg,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp),
      ) {
        Text(
          text = "Sort by",
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
        )
      }
      options.forEachIndexed { index, (label, isSelected) ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier =
            Modifier.fillMaxWidth()
              .clickable { onSelect(index) }
              .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
          Text(
            text = label,
            color =
              if (isSelected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
          )
          if (isSelected) {
            Icon(
              painter = painterResource(R.drawable.check),
              contentDescription = "Selected",
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
    }
  }
}

/** Unified Spotify-style long-press sheet for followed podcasts ("Stop Following" + "Pin podcast"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryPodcastActionSheet(
  title: String,
  subtitle: String,
  thumbnailUrl: String?,
  isPinned: Boolean,
  onStopFollowing: () -> Unit,
  onTogglePin: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetBg =
    if (MaterialTheme.colorScheme.background == Color.White) MaterialTheme.colorScheme.surfaceContainerLow
    else echo.music.iad1tya.ui.theme.CadenceTokens.surfaceSheet
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetBg,
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      ) {
        coil3.compose.AsyncImage(
          model = thumbnailUrl,
          contentDescription = title,
          contentScale = androidx.compose.ui.layout.ContentScale.Crop,
          modifier =
            Modifier.size(48.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (subtitle.isNotBlank()) {
            Text(
              text = subtitle,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              fontSize = 13.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      androidx.compose.material3.HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        thickness = 0.6.dp,
        modifier = Modifier.padding(vertical = 6.dp),
      )

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .clickable {
              onStopFollowing()
              onDismiss()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.close),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(18.dp))
        Text(
          text = "Stop Following",
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 16.sp,
          fontWeight = FontWeight.Medium,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .clickable {
              onTogglePin()
              onDismiss()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_push_pin),
          contentDescription = null,
          tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(18.dp))
        Text(
          text = if (isPinned) "Unpin podcast" else "Pin podcast",
          color = MaterialTheme.colorScheme.onSurface,
          fontSize = 16.sp,
          fontWeight = FontWeight.Medium,
        )
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpotifySmartCollectionRow(
  title: String,
  subtitle: String,
  iconRes: Int,
  gradientColors: List<Color>,
  iconTint: Color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
  isPinned: Boolean = false,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .fillMaxWidth()
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)
        .padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.size(56.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Brush.linearGradient(gradientColors)),
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(24.dp),
      )
    }

    Spacer(Modifier.width(14.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (isPinned) {
          Icon(
            painter = painterResource(R.drawable.ic_push_pin),
            contentDescription = "Pinned",
            tint = echo.music.iad1tya.ui.theme.CadenceTokens.accent,
            modifier = Modifier.size(12.dp),
          )
        }
        Text(
          text = subtitle,
          color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
          fontSize = 12.5.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun SpotifySmartCollectionGridTile(
  title: String,
  subtitle: String,
  iconRes: Int,
  gradientColors: List<Color>,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(6.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.fillMaxWidth()
          .heightIn(min = 112.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(Brush.linearGradient(gradientColors)),
    ) {
      Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(40.dp),
      )
    }
    Spacer(Modifier.height(8.dp))
    Text(
      text = title,
      color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
      fontSize = 14.sp,
      fontWeight = FontWeight.SemiBold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = subtitle,
      color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
      fontSize = 12.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyCreateSheet(
  onCreatePlaylist: () -> Unit,
  onCreateAiPlaylist: () -> Unit,
  onCreateFromTaste: () -> Unit,
  onImportFromSpotify: () -> Unit,
  onImportFromYouTube: () -> Unit,
  showAiPlaylist: Boolean = false,
  onScanLocalFiles: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      SpotifyCreateSheetRow(
        title = "Playlist",
        subtitle = "Create a playlist with your favorite songs",
        icon = painterResource(R.drawable.music_note),
        onClick = {
          onDismiss()
          onCreatePlaylist()
        },
      )
      if (showAiPlaylist) {
        SpotifyCreateSheetRow(
          title = "AI Playlist",
          subtitle = "Generate a playlist from any mood or prompt",
          customIcon = {
            Image(
              painter = painterResource(R.drawable.ai_pfp),
              contentDescription = null,
              modifier = Modifier.size(26.dp).clip(CircleShape),
            )
          },
          onClick = {
            onDismiss()
            onCreateAiPlaylist()
          },
        )
      }
      SpotifyCreateSheetRow(
        title = "Create from Taste",
        subtitle = "Build a personalized mix from your history",
        icon = painterResource(R.drawable.tast),
        tintIcon = false,
        onClick = {
          onDismiss()
          onCreateFromTaste()
        },
      )
      SpotifyCreateSheetRow(
        title = "Import from Spotify",
        subtitle = "Bring over your playlists and liked songs",
        icon = painterResource(R.drawable.ic_spotify),
        iconTint = echo.music.iad1tya.ui.theme.CadenceTokens.spotifyBrand,
        onClick = {
          onDismiss()
          onImportFromSpotify()
        },
      )
      SpotifyCreateSheetRow(
        title = "Import from YouTube Music",
        subtitle = "Paste a YouTube Music playlist link",
        icon = painterResource(R.drawable.link),
        onClick = {
          onDismiss()
          onImportFromYouTube()
        },
      )
      if (onScanLocalFiles != null) {
        SpotifyCreateSheetRow(
          title = "Scan local files",
          subtitle = "Find MP3, FLAC, and audio files on this device",
          icon = painterResource(R.drawable.library_music),
          onClick = {
            onDismiss()
            onScanLocalFiles()
          },
        )
      }
    }
  }
}

/**
 * Subtle Spotify-style swipe-right container to Pin/Unpin Library rows.
 * Only enables StartToEnd (never conflicts with Android system back edge gesture on EndToStart).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySwipeToPinRow(
  isPinned: Boolean,
  onTogglePin: () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val haptics = com.music.echo.utils.LocalHapticHelper.current
  val pinDensity = androidx.compose.ui.platform.LocalDensity.current
  val pinEdgePx = remember(pinDensity) { with(pinDensity) { echo.music.iad1tya.ui.player.SwipeGesturePolicy.DOCK_EDGE_EXCLUSION_DP.dp.toPx() } }
  var pinStartedInEdge by remember { mutableStateOf(false) }
  val dismissState =
    androidx.compose.material3.rememberSwipeToDismissBoxState(
      confirmValueChange = { value ->
        if (!pinStartedInEdge && value == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd) {
          haptics.performHaptic(com.music.echo.utils.HapticType.CLICK)
          onTogglePin()
        }
        false // Snap smoothly back — never removes the row
      },
      positionalThreshold = { it * 0.28f },
    )
  androidx.compose.material3.SwipeToDismissBox(
    state = dismissState,
    enableDismissFromStartToEnd = true,
    enableDismissFromEndToStart = false,
    modifier =
      modifier.pointerInput(pinEdgePx) {
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            val down = event.changes.firstOrNull { it.pressed && !it.previousPressed }
            if (down != null) {
              pinStartedInEdge = down.position.x < pinEdgePx
            }
          }
        }
      },
    backgroundContent = {
      val active = dismissState.targetValue == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd
      Box(
        contentAlignment = Alignment.CenterStart,
        modifier =
          Modifier.fillMaxSize()
            .background(
              if (active) echo.music.iad1tya.ui.theme.CadenceTokens.accent.copy(alpha = 0.22f)
              else Color.Transparent,
            )
            .padding(start = 24.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_push_pin),
          contentDescription = if (isPinned) "Unpin" else "Pin",
          tint =
            if (active) echo.music.iad1tya.ui.theme.CadenceTokens.accent
            else echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
          modifier = Modifier.size(20.dp),
        )
      }
    },
    content = { content() },
  )
}

@Composable
private fun SpotifyCreateSheetRow(
  title: String,
  subtitle: String,
  icon: Painter? = null,
  iconTint: Color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
  tintIcon: Boolean = true,
  customIcon: (@Composable () -> Unit)? = null,
  onClick: () -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 10.dp, horizontal = 4.dp),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
      if (customIcon != null) {
        customIcon()
      } else if (icon != null) {
        Icon(
          painter = icon,
          contentDescription = null,
          tint = if (tintIcon) iconTint else Color.Unspecified,
          modifier = Modifier.size(22.dp),
        )
      }
    }

    Spacer(Modifier.width(14.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = subtitle,
        color = echo.music.iad1tya.ui.theme.CadenceTokens.textSecondary,
        fontSize = 13.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyProfileQuickSheet(
  onOpenHistory: () -> Unit,
  onOpenStats: () -> Unit,
  onOpenSettings: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  echo.music.iad1tya.ui.component.CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "Cadence Music",
        color = echo.music.iad1tya.ui.theme.CadenceTokens.textPrimary,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 8.dp, start = 4.dp),
      )
      SpotifyCreateSheetRow(
        title = "Listening History",
        subtitle = "Recently played songs and sessions",
        icon = painterResource(R.drawable.music_history),
        onClick = {
          onDismiss()
          onOpenHistory()
        },
      )
      SpotifyCreateSheetRow(
        title = "Stats",
        subtitle = "Your top artists, songs and listening time",
        icon = painterResource(R.drawable.stats),
        onClick = {
          onDismiss()
          onOpenStats()
        },
      )
      SpotifyCreateSheetRow(
        title = "Settings",
        subtitle = "Audio, appearance, downloads and backup",
        icon = painterResource(R.drawable.settings),
        onClick = {
          onDismiss()
          onOpenSettings()
        },
      )
    }
  }
}
