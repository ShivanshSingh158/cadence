package echo.music.iad1tya.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.music.innertube.pages.HomePage
import echo.music.iad1tya.ui.theme.cadencePressScale

@Composable
fun HomeStickyHeader(
  showBackToTop: Boolean,
  accountImageUrl: String?,
  chips: List<HomePage.Chip>,
  selectedChip: HomePage.Chip?,
  onAvatarClick: () -> Unit,
  onAllClick: () -> Unit,
  onChipClick: (HomePage.Chip) -> Unit,
  onBackToTopClick: () -> Unit,
  modifier: Modifier = Modifier,
  showRadioChip: Boolean = false,
  isRadioSelected: Boolean = false,
  onRadioClick: () -> Unit = {},
  filterChips: List<HomeFilterChip> = emptyList(),
  selectedFilterChipId: String? = null,
  onFilterChipClick: (HomeFilterChip) -> Unit = {},
  scrimAlphaProvider: () -> Float = { 1f },
) {
  val context = LocalContext.current
  val unifiedChips =
    remember(filterChips, chips) {
      val base =
        if (filterChips.isNotEmpty()) {
          filterChips
        } else {
          chips.map { yt ->
            HomeFilterChip(
              id = "yt_${yt.title.lowercase()}",
              title = yt.title,
              source = HomeFilterChipSource.YOUTUBE_CHIP,
              ytChip = yt,
            )
          }
        }
      base.filterNot {
        it.title.equals("Podcasts", ignoreCase = true) ||
          it.title.equals("Podcast", ignoreCase = true) ||
          it.title.equals("All", ignoreCase = true) ||
          (it.title.equals("Radio", ignoreCase = true) && it.source != HomeFilterChipSource.RADIO)
      }
    }
  val hasActiveFilter =
    isRadioSelected || selectedFilterChipId != null || selectedChip != null
  val haptic = LocalHapticFeedback.current
  val bg = MaterialTheme.colorScheme.background
  val primary = MaterialTheme.colorScheme.primary
  val onPrimary = MaterialTheme.colorScheme.onPrimary
  val chipSurface = MaterialTheme.colorScheme.surfaceContainerHigh
  val onSurface = MaterialTheme.colorScheme.onSurface

  val avatarModel =
    remember(accountImageUrl) {
      accountImageUrl?.takeIf { it.isNotBlank() }?.let {
        ImageRequest.Builder(context).data(it).size(120).build()
      }
    }

  // Opaque-to-transparent vertical scrim (zero GPU blur, zero peeking cover text behind pills)
  val stickyScrimBrush =
    remember(bg) {
      Brush.verticalGradient(
        0.0f to bg,
        0.80f to bg.copy(alpha = 0.96f),
        1.0f to Color.Transparent,
      )
    }
  val startEdgeFadeBrush =
    remember(bg) {
      Brush.horizontalGradient(
        0.0f to bg,
        1.0f to Color.Transparent,
      )
    }

  val chipRowState = rememberLazyListState()
  val showStartFade by remember {
    derivedStateOf {
      chipRowState.firstVisibleItemIndex > 0 || chipRowState.firstVisibleItemScrollOffset > 0
    }
  }

  Box(modifier = modifier.fillMaxWidth()) {
    // Scroll-phase-only sticky scrim: lets dynamic artwork tint gleam at scroll 0 with zero slab cutoff
    Box(
      modifier =
        Modifier.matchParentSize()
          .graphicsLayer { alpha = scrimAlphaProvider().coerceIn(0f, 1f) }
          .background(stickyScrimBrush),
    )
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .statusBarsPadding()
          .padding(top = 4.dp, bottom = 4.dp),
    ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
    ) {
      val avatarInteraction = remember { MutableInteractionSource() }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(48.dp)
            .cadencePressScale(avatarInteraction, pressedScale = 0.92f)
            .clickable(
              interactionSource = avatarInteraction,
              indication = null,
              onClick = onAvatarClick,
            ),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(32.dp)
              .clip(CircleShape)
              .background(chipSurface),
        ) {
          if (avatarModel != null) {
            AsyncImage(
              model = avatarModel,
              contentDescription = "Account",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.Person,
              contentDescription = "Account",
              tint = onSurface.copy(alpha = 0.88f),
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      Box(modifier = Modifier.weight(1f)) {
        LazyRow(
          state = chipRowState,
          contentPadding = PaddingValues(start = 0.dp, end = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
      item(key = "hdr_all") {
        val isAll = !hasActiveFilter
        echo.music.iad1tya.ui.component.CadenceFilterChip(
          label = "All",
          selected = isAll,
          onClick = {
            if (hasActiveFilter) {
              onAllClick()
            }
          },
          hapticOnTap = hasActiveFilter,
          modifier = Modifier.animateItem(),
        )
      }

      // Render pinned Radio chip only if Radio is NOT already inside the shuffled filterChips list.
      val radioInPool = unifiedChips.any { it.source == HomeFilterChipSource.RADIO }
      if (showRadioChip && !radioInPool) {
        item(key = "hdr_radio") {
          echo.music.iad1tya.ui.component.CadenceFilterChip(
            label = "Radio",
            selected = isRadioSelected,
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Radio,
                contentDescription = null,
                tint = if (isRadioSelected) onPrimary else onSurface.copy(alpha = 0.88f),
                modifier = Modifier.size(14.dp),
              )
            },
            onClick = onRadioClick,
            modifier = Modifier.animateItem(),
          )
        }
      }

      if (showBackToTop) {
        item(key = "hdr_back_to_top") {
          echo.music.iad1tya.ui.component.CadenceFilterChip(
            label = "Top",
            selected = false,
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
            contentColor = primary,
            border = BorderStroke(0.75.dp, primary.copy(alpha = 0.45f)),
            leadingIcon = {
              Icon(
                imageVector = Icons.Filled.ArrowUpward,
                contentDescription = "Back to top",
                tint = primary,
                modifier = Modifier.size(14.dp),
              )
            },
            onClick = onBackToTopClick,
            modifier = Modifier.animateItem(),
          )
        }
      }

      items(items = unifiedChips, key = { "chip_${it.id}" }) { chip ->
        val isRadioChip = chip.source == HomeFilterChipSource.RADIO
        if (isRadioChip && !showRadioChip) return@items
        val selected =
          if (isRadioChip) {
            isRadioSelected
          } else {
            !isRadioSelected && (
              (selectedFilterChipId != null && chip.id == selectedFilterChipId) ||
                (selectedFilterChipId == null &&
                  selectedChip?.title?.equals(chip.title, ignoreCase = true) == true)
            )
          }
        echo.music.iad1tya.ui.component.CadenceFilterChip(
          label = chip.title,
          selected = selected,
          leadingIcon =
            if (isRadioChip) {
              {
                Icon(
                  imageVector = Icons.Rounded.Radio,
                  contentDescription = null,
                  tint = if (selected) onPrimary else onSurface.copy(alpha = 0.88f),
                  modifier = Modifier.size(14.dp),
                )
              }
            } else null,
          onClick = {
            if (isRadioChip) {
              onRadioClick()
            } else if (filterChips.isNotEmpty()) {
              onFilterChipClick(chip)
            } else {
              chip.ytChip?.let(onChipClick)
            }
          },
          modifier = Modifier.animateItem(),
        )
      }
        }

        if (showStartFade) {
          Box(
            modifier =
              Modifier.align(Alignment.CenterStart)
                .width(10.dp)
                .height(48.dp)
                .background(startEdgeFadeBrush),
          )
        }
      }
    }
    }
  }
}
