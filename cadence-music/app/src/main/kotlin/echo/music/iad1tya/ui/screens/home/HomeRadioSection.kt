package echo.music.iad1tya.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import echo.music.iad1tya.data.sources.radio.HearthisClient
import echo.music.iad1tya.data.sources.radio.HearthisMix
import echo.music.iad1tya.data.sources.radio.RadioBrowserClient
import echo.music.iad1tya.data.sources.radio.RadioCategory
import echo.music.iad1tya.data.sources.radio.RadioRegistryEntry
import echo.music.iad1tya.data.sources.radio.RadioStation
import echo.music.iad1tya.data.sources.radio.RadioStreamRegistry
import echo.music.iad1tya.data.sources.radio.formatStationDisplayName
import echo.music.iad1tya.playback.queues.ListQueue
import echo.music.iad1tya.ui.player.HearthisMixArtworkCard
import echo.music.iad1tya.ui.player.RadioArtworkCard
import echo.music.iad1tya.ui.theme.CadenceTokens
import kotlinx.coroutines.launch

/**
 * Lazy-loaded Live Radio (Radio Browser) & language-matched DJ Mixes (Hearthis.at) feed rendered
 * inline under the Home "Radio" chip. Fires zero network requests until opened and degrades
 * gracefully when offline or when a source is disabled remotely via `remote_v1.json`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeRadioSection(
  enableLiveRadio: Boolean,
  enableHearthisMixes: Boolean,
  activeMediaId: String?,
  isPlaying: Boolean,
  onPlayQueue: (ListQueue) -> Unit,
  onTogglePlayPause: () -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val focusManager = LocalFocusManager.current

  var selectedCategory by rememberSaveable { mutableStateOf(RadioCategory.TOP) }
  var searchDraft by rememberSaveable { mutableStateOf("") }
  var activeQuery by rememberSaveable { mutableStateOf("") }
  var retryToken by remember { mutableIntStateOf(0) }

  var stations by remember { mutableStateOf<List<RadioStation>>(emptyList()) }
  var stationsStale by remember { mutableStateOf(false) }
  var stationsLoading by remember { mutableStateOf(false) }

  var mixes by remember { mutableStateOf<List<HearthisMix>>(emptyList()) }
  var mixesStale by remember { mutableStateOf(false) }
  var mixesLoading by remember { mutableStateOf(false) }

  val favorites by RadioStreamRegistry.favorites.collectAsStateWithLifecycle()
  val favoriteIds = remember(favorites) { favorites.mapTo(HashSet()) { it.mediaId } }

  LaunchedEffect(enableLiveRadio, selectedCategory, activeQuery, retryToken) {
    if (!enableLiveRadio) {
      stations = emptyList()
      stationsLoading = false
      return@LaunchedEffect
    }
    stationsLoading = true
    stations = emptyList()
    val res = RadioBrowserClient.fetchStations(category = selectedCategory, query = activeQuery)
    stations = res.items
    stationsStale = res.fromStaleCache
    stationsLoading = false
  }

  LaunchedEffect(enableHearthisMixes, selectedCategory, activeQuery, retryToken) {
    if (!enableHearthisMixes) {
      mixes = emptyList()
      mixesLoading = false
      return@LaunchedEffect
    }
    mixesLoading = true
    mixes = emptyList()
    val res =
      if (activeQuery.isNotBlank()) HearthisClient.searchMixes(activeQuery)
      else HearthisClient.fetchMixesForCategory(selectedCategory)
    mixes = res.items
    mixesStale = res.fromStaleCache
    mixesLoading = false
  }

  val onSurface = MaterialTheme.colorScheme.onSurface
  val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
  val chipSurface = MaterialTheme.colorScheme.surfaceContainerHigh
  val green = CadenceTokens.positive
  val mixesSectionTitle =
    if (activeQuery.isNotBlank()) "DJ Sets & Mixes" else selectedCategory.mixSectionTitle

  LazyColumn(
    contentPadding = contentPadding,
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = modifier,
  ) {
    // Compact pill search + horizontal language/mood chips
    item(key = "radio_search") {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(42.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(chipSurface)
            .padding(horizontal = 14.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = null,
          tint = onSurfaceVariant,
          modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
          if (searchDraft.isEmpty()) {
            Text(
              text = "Search stations or DJ mixes",
              color = onSurfaceVariant.copy(alpha = 0.72f),
              fontSize = 13.5.sp,
            )
          }
          BasicTextField(
            value = searchDraft,
            onValueChange = { searchDraft = it },
            singleLine = true,
            textStyle = TextStyle(color = onSurface, fontSize = 13.5.sp),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions =
              KeyboardActions(
                onSearch = {
                  activeQuery = searchDraft.trim()
                  focusManager.clearFocus()
                },
              ),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        if (searchDraft.isNotEmpty() || activeQuery.isNotEmpty()) {
          IconButton(
            onClick = {
              searchDraft = ""
              activeQuery = ""
              focusManager.clearFocus()
            },
            modifier = Modifier.size(28.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Clear",
              tint = onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    if (enableLiveRadio || enableHearthisMixes) {
      item(key = "radio_categories") {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(
            items = RadioCategory.entries,
            key = { it.name },
            contentType = { "radio_category" },
          ) { cat ->
            val selected = activeQuery.isBlank() && selectedCategory == cat
            Surface(
              color = if (selected) green else chipSurface,
              shape = CircleShape,
              modifier =
                Modifier.height(31.dp)
                  .clip(CircleShape)
                  .clickable {
                    activeQuery = ""
                    searchDraft = ""
                    selectedCategory = cat
                  },
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp),
              ) {
                Text(
                  text = cat.label,
                  color = if (selected) Color.Black else onSurface.copy(alpha = 0.9f),
                  fontSize = 12.5.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }

    // Saved Favorite Stations rail (reusing existing RadioStreamRegistry.favorites)
    if (enableLiveRadio && favorites.isNotEmpty() && activeQuery.isBlank()) {
      item(key = "favorite_stations_header") {
        Text(
          text = "Your Stations",
          color = onSurface,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
        )
      }
      item(key = "favorite_stations_row") {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          itemsIndexed(
            items = favorites,
            key = { _, entry -> "fav_${entry.mediaId}" },
            contentType = { _, _ -> "radio_favorite" },
          ) { idx, entry ->
            val isActive = activeMediaId == entry.mediaId
            val displayName = remember(entry.title) { formatStationDisplayName(entry.title) }
            Column(
              modifier =
                Modifier.width(96.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .combinedClickable(
                    onClick = {
                      if (isActive) {
                        onTogglePlayPause()
                      } else {
                        favorites.forEach { RadioStreamRegistry.putEntry(it) }
                        onPlayQueue(
                          ListQueue(
                            title = "Your Stations",
                            items = favorites.map { it.toMediaItem() },
                            startIndex = idx,
                          ),
                        )
                      }
                    },
                    onLongClick = { RadioStreamRegistry.toggleFavorite(entry) },
                  ),
            ) {
              RadioArtworkCard(
                stationName = displayName,
                mediaId = entry.mediaId,
                primaryUrl = entry.artworkUrl,
                fallbackUrl = entry.fallbackArtworkUrl,
                isPlaying = isActive && isPlaying,
                compact = true,
                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(10.dp)),
              )
              Spacer(Modifier.height(5.dp))
              Text(
                text = displayName,
                color = if (isActive) green else onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    // DJ Mixes horizontal shelf (language/mood matched — shimmer while loading, hidden if empty!)
    if (enableHearthisMixes && (mixes.isNotEmpty() || (mixesLoading && (activeQuery.isNotBlank() || selectedCategory == RadioCategory.TOP || selectedCategory.mixQueries.isNotEmpty())))) {
      item(key = "hearthis_header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp),
        ) {
          Text(
            text = mixesSectionTitle.ifBlank { "DJ Sets & Mixes" },
            color = onSurface,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
          )
          if (mixesStale && mixes.isNotEmpty()) {
            Text(
              text = "Offline cache",
              color = onSurfaceVariant,
              fontSize = 11.sp,
            )
          }
        }
      }

      if (mixesLoading && mixes.isEmpty()) {
        item(key = "hearthis_shimmer") {
          MixShelfShimmer(chipSurface = chipSurface)
        }
      } else {
        item(key = "hearthis_row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            itemsIndexed(
              items = mixes,
              key = { _, m -> m.mediaId },
              contentType = { _, _ -> "hearthis_mix" },
            ) { idx, mix ->
              val isActive = activeMediaId == mix.mediaId
              Column(
                modifier =
                  Modifier.width(156.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      if (isActive) {
                        onTogglePlayPause()
                      } else {
                        mixes.forEach { RadioStreamRegistry.registerMix(it) }
                        onPlayQueue(
                          ListQueue(
                            title = mixesSectionTitle.ifBlank { "DJ Sets & Mixes" },
                            items = mixes.map { it.toMediaItem() },
                            startIndex = idx,
                          ),
                        )
                      }
                    },
              ) {
                HearthisMixArtworkCard(
                  title = mix.title,
                  artworkUrl = mix.artworkUrl,
                  genre = mix.genre,
                  durationSec = mix.durationSec,
                  isActive = isActive,
                  isPlaying = isPlaying,
                  modifier = Modifier.size(156.dp),
                )
                Spacer(Modifier.height(7.dp))
                Text(
                  text = mix.title,
                  color = if (isActive) green else onSurface,
                  fontSize = 13.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = mix.subtitle,
                  color = onSurfaceVariant,
                  fontSize = 11.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }

    // Live Radio stations header & shimmer / rows
    if (enableLiveRadio && (stations.isNotEmpty() || stationsLoading)) {
      item(key = "radio_header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
        ) {
          Text(
            text = "Live Radio",
            color = onSurface,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
          )
          if (stationsStale && stations.isNotEmpty()) {
            Text(
              text = "Offline cache",
              color = onSurfaceVariant,
              fontSize = 11.sp,
            )
          }
        }
      }

      if (stationsLoading && stations.isEmpty()) {
        items(
          count = 6,
          key = { "radio_skel_$it" },
          contentType = { "radio_skeleton" },
        ) {
          RadioStationRowShimmer(chipSurface = chipSurface)
        }
      } else {
        itemsIndexed(
          items = stations,
          key = { _, s -> s.mediaId },
          contentType = { _, _ -> "radio_station" },
        ) { idx, station ->
          val isActive = activeMediaId == station.mediaId
          val isFav = station.mediaId in favoriteIds
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier.fillMaxWidth()
                .clickable {
                  if (isActive) {
                    onTogglePlayPause()
                  } else {
                    stations.forEach { RadioStreamRegistry.registerStation(it) }
                    scope.launch { RadioBrowserClient.pingStationClick(station.uuid) }
                    onPlayQueue(
                      ListQueue(
                        title = "Live Radio",
                        items = stations.map { it.toMediaItem() },
                        startIndex = idx,
                      ),
                    )
                  }
                }
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
          ) {
            RadioArtworkCard(
              stationName = station.displayName,
              mediaId = station.mediaId,
              primaryUrl = station.bestArtworkUrl,
              fallbackUrl = station.fallbackArtworkUrl,
              isPlaying = isActive && isPlaying,
              compact = true,
              modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = station.displayName,
                color = if (isActive) green else onSurface,
                fontSize = 15.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(3.dp))
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                // Sleek LIVE dot badge
                Surface(
                  color = Color(0xFFFF4D4F).copy(alpha = 0.16f),
                  shape = RoundedCornerShape(4.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                  ) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFFFF4D4F)))
                    Text(
                      text = "LIVE",
                      color = Color(0xFFFF7A7C),
                      fontSize = 9.5.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 0.4.sp,
                    )
                  }
                }
                if (station.bitrateKbps > 0) {
                  Surface(
                    color = if (station.isHd) green.copy(alpha = 0.14f) else chipSurface,
                    border =
                      if (station.isHd) BorderStroke(0.5.dp, green.copy(alpha = 0.35f)) else null,
                    shape = RoundedCornerShape(4.dp),
                  ) {
                    Text(
                      text = if (station.isHd) "HD ${station.bitrateKbps}k" else "${station.bitrateKbps}k",
                      color = if (station.isHd) green else onSurfaceVariant,
                      fontSize = 9.5.sp,
                      fontWeight = FontWeight.SemiBold,
                      modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                    )
                  }
                }
                if (station.country.isNotBlank()) {
                  Text(
                    text = station.country,
                    color = onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
            if (isActive && isPlaying) {
              Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = "Playing",
                tint = green,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(2.dp))
            }
            IconButton(
              onClick = {
                RadioStreamRegistry.registerStation(station)
                RadioStreamRegistry.toggleFavoriteById(station.mediaId)
              },
              modifier = Modifier.size(40.dp),
            ) {
              Icon(
                imageVector = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFav) "Remove favorite" else "Save station",
                tint = if (isFav) green else onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp),
              )
            }
          }
        }
      }
    }

    // Clean empty / offline retry state
    if (!stationsLoading && !mixesLoading && stations.isEmpty() && mixes.isEmpty()) {
      item(key = "radio_empty") {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 56.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Radio,
            contentDescription = null,
            tint = onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(40.dp),
          )
          Spacer(Modifier.height(12.dp))
          Text(
            text =
              if (activeQuery.isNotBlank()) "No stations or mixes matched \"$activeQuery\""
              else "Couldn't load live radio right now",
            color = onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text = "Check your connection or try again in a moment.",
            color = onSurfaceVariant,
            fontSize = 13.sp,
          )
          Spacer(Modifier.height(14.dp))
          TextButton(onClick = { retryToken += 1 }) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Retry")
          }
        }
      }
    }
  }
}

private fun RadioRegistryEntry.toMediaItem(): MediaItem {
  val art = artworkUrl ?: fallbackArtworkUrl
  val metadata =
    MediaMetadata.Builder()
      .setTitle(formatStationDisplayName(title))
      .setArtist(subtitle.ifBlank { "Live Radio" })
      .setArtworkUri(art?.toUri())
      .setIsPlayable(true)
      .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
      .build()
  return MediaItem.Builder()
    .setMediaId(mediaId)
    .setUri(streamUrl)
    .setCustomCacheKey(mediaId)
    .setMediaMetadata(metadata)
    .build()
}

@Composable
private fun MixShelfShimmer(chipSurface: Color) {
  val pulse = echo.music.iad1tya.ui.component.rememberCadenceSkeletonPulse()
  LazyRow(
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.graphicsLayer { alpha = pulse.value },
  ) {
    items(
      count = 3,
      key = { "mix_skel_$it" },
      contentType = { "mix_skeleton" },
    ) {
      Column(modifier = Modifier.width(156.dp)) {
        Box(
          modifier =
            Modifier.size(156.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(chipSurface),
        )
        Spacer(Modifier.height(7.dp))
        Box(
          modifier =
            Modifier.fillMaxWidth(0.82f)
              .height(13.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(chipSurface),
        )
        Spacer(Modifier.height(5.dp))
        Box(
          modifier =
            Modifier.fillMaxWidth(0.55f)
              .height(11.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(chipSurface),
        )
      }
    }
  }
}

@Composable
private fun RadioStationRowShimmer(chipSurface: Color) {
  val pulse = echo.music.iad1tya.ui.component.rememberCadenceSkeletonPulse()
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier.fillMaxWidth()
        .graphicsLayer { alpha = pulse.value }
        .padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Box(
      modifier =
        Modifier.size(52.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(chipSurface),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
      Box(
        modifier =
          Modifier.fillMaxWidth(0.58f)
            .height(14.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(chipSurface),
      )
      Box(
        modifier =
          Modifier.fillMaxWidth(0.36f)
            .height(11.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(chipSurface),
      )
    }
  }
}
