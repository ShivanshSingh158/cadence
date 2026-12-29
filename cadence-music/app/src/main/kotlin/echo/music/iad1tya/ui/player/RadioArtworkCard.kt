package echo.music.iad1tya.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import echo.music.iad1tya.data.sources.radio.RadioRegistryEntry
import echo.music.iad1tya.data.sources.radio.extractStationFrequency
import echo.music.iad1tya.data.sources.radio.extractStationMonogram
import echo.music.iad1tya.data.sources.radio.formatMixDuration
import echo.music.iad1tya.ui.theme.CadenceTokens
import kotlin.math.abs

private val RADIO_GRADIENTS =
  listOf(
    listOf(Color(0xFF4C1D95), Color(0xFF1A103D)),
    listOf(Color(0xFF0F766E), Color(0xFF042625)),
    listOf(Color(0xFF9F1239), Color(0xFF280914)),
    listOf(Color(0xFF1D4ED8), Color(0xFF0B1226)),
    listOf(Color(0xFFB45309), Color(0xFF261205)),
    listOf(Color(0xFF15803D), Color(0xFF052914)),
    listOf(Color(0xFF6D28D9), Color(0xFF18102D)),
    listOf(Color(0xFFBE185D), Color(0xFF280918)),
  )

private fun stationGradient(seed: String): List<Color> =
  RADIO_GRADIENTS[abs(seed.hashCode()) % RADIO_GRADIENTS.size]

/**
 * Clean editorial artwork renderer for live radio stations:
 * 1. Primary HTTPS logo (`artworkUrl`) inside a softly framed dark tile (tames blinding white JPGs)
 * 2. Secondary high-res domain icon fallback (`fallbackArtworkUrl` via `icon.horse`)
 * 3. Deterministic dark-jewel gradient poster card with FM frequency (`92.7`) or bold monogram (`B90`, `CW`)
 *    — never drops to a flat gray box or generic purple app icon, and allocates ZERO infinite
 *    animations on compact list rows.
 */
@Composable
fun RadioArtworkCard(
  stationName: String,
  mediaId: String,
  primaryUrl: String?,
  fallbackUrl: String? = null,
  isPlaying: Boolean = false,
  compact: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val candidates =
    remember(primaryUrl, fallbackUrl) {
      listOfNotNull(
        primaryUrl?.trim()?.takeIf { it.startsWith("https://") },
        fallbackUrl?.trim()?.takeIf { it.startsWith("https://") },
      ).distinct()
    }
  var candidateIndex by remember(mediaId, candidates) { mutableIntStateOf(0) }
  val activeUrl = candidates.getOrNull(candidateIndex)
  val gradient = remember(mediaId, stationName) { stationGradient(mediaId.ifBlank { stationName }) }
  val frequency = remember(stationName) { extractStationFrequency(stationName) }
  val monogram = remember(stationName) { extractStationMonogram(stationName) }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .background(
          if (activeUrl == null) Brush.linearGradient(gradient)
          else Brush.linearGradient(listOf(Color(0xFF1C1C23), Color(0xFF141418))),
        )
        .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(if (compact) 8.dp else 16.dp)),
  ) {
    if (activeUrl == null) {
      RadioPosterFallback(
        stationName = stationName,
        frequency = frequency,
        monogram = monogram,
        isPlaying = isPlaying,
        compact = compact,
      )
    } else {
      val context = LocalContext.current
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.fillMaxSize()
            .padding(if (compact) 5.dp else 22.dp)
            .clip(RoundedCornerShape(if (compact) 5.dp else 12.dp)),
      ) {
        AsyncImage(
          model =
            ImageRequest.Builder(context)
              .data(activeUrl)
              .memoryCachePolicy(CachePolicy.ENABLED)
              .diskCachePolicy(CachePolicy.ENABLED)
              .networkCachePolicy(CachePolicy.ENABLED)
              .build(),
          contentDescription = stationName,
          contentScale = ContentScale.Fit,
          onError = { candidateIndex += 1 },
          modifier = Modifier.fillMaxSize(),
        )
      }
      // Subtle OLED-safe dark edge glaze so pure-white JPG station logos never glare harshly
      if (compact) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Color.Black.copy(alpha = 0.06f)),
        )
      }
    }
  }
}

@Composable
private fun FullRadioPulseCanvas(isPlaying: Boolean) {
  val budget = echo.music.iad1tya.ui.theme.LocalMotionBudget.current
  if (!isPlaying || !budget.animateInPlayer) return
  val infinite = rememberInfiniteTransition(label = "radio_pulse")
  val pulseState =
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
      label = "radio_wave_radius",
    )
  val density = androidx.compose.ui.platform.LocalDensity.current
  val stroke = remember(density) { Stroke(width = with(density) { 2.dp.toPx() }) }
  Canvas(modifier = Modifier.fillMaxSize()) {
    val pulse = pulseState.value
    val baseRadius = size.minDimension * 0.22f
    val maxExtra = size.minDimension * 0.24f
    for (ring in 0..2) {
      val phase = (pulse + ring / 3f) % 1f
      val radius = baseRadius + maxExtra * phase
      drawCircle(
        color = Color.White.copy(alpha = (1f - phase) * 0.22f),
        radius = radius,
        style = stroke,
      )
    }
  }
}

@Composable
private fun RadioPosterFallback(
  stationName: String,
  frequency: String?,
  monogram: String,
  isPlaying: Boolean,
  compact: Boolean,
) {
  Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
    if (!compact) {
      FullRadioPulseCanvas(isPlaying = isPlaying)
    }

    if (compact) {
      // Subtle editorial diagonal broadcast arc behind compact typography
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawCircle(
          color = Color.White.copy(alpha = 0.08f),
          radius = size.minDimension * 0.62f,
          center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 0.12f),
          style = Stroke(width = 1.4.dp.toPx()),
        )
        drawCircle(
          color = Color.White.copy(alpha = 0.05f),
          radius = size.minDimension * 0.92f,
          center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 0.12f),
          style = Stroke(width = 1.2.dp.toPx()),
        )
      }
      if (frequency != null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = frequency,
            color = Color.White,
            fontSize = 12.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.4).sp,
            maxLines = 1,
          )
          Text(
            text = "FM",
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 7.5.sp,
            lineHeight = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
          )
        }
      } else {
        Text(
          text = monogram,
          color = Color.White,
          fontSize = if (monogram.length >= 3) 13.sp else 16.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = 0.4.sp,
          maxLines = 1,
        )
      }
    } else {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 24.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)),
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(32.dp),
          )
        }
        Text(
          text = frequency ?: monogram,
          color = Color.White,
          fontSize = if (frequency != null) 52.sp else 44.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = (-1.5).sp,
          maxLines = 1,
        )
        Text(
          text = stationName,
          color = Color.White.copy(alpha = 0.92f),
          fontSize = 19.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Surface(
          color = Color(0xFFFF4D4F).copy(alpha = 0.22f),
          shape = RoundedCornerShape(999.dp),
          border = BorderStroke(1.dp, Color(0xFFFF4D4F).copy(alpha = 0.55f)),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF4D4F)))
            Text(
              text = "LIVE FM",
              color = Color.White,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.8.sp,
            )
          }
        }
      }
    }
  }
}

/**
 * Rich 156.dp Spotify-style DJ Set / Mix artwork card with bottom dark scrim, top-end duration pill,
 * bottom-start genre tag, live green playing equalizer overlay, and gradient fallback poster.
 */
@Composable
fun HearthisMixArtworkCard(
  title: String,
  artworkUrl: String?,
  genre: String,
  durationSec: Int,
  isActive: Boolean,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  var imageFailed by remember(artworkUrl) { androidx.compose.runtime.mutableStateOf(false) }
  val gradient = remember(title, genre) { stationGradient("$title|$genre") }
  val durationBadge = remember(durationSec) { formatMixDuration(durationSec) }
  val genreTag =
    remember(genre) {
      genre.trim().takeIf { it.isNotBlank() && it.length <= 18 }
    }

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(Brush.linearGradient(gradient))
        .border(
          width = if (isActive) 1.5.dp else 0.5.dp,
          color = if (isActive) CadenceTokens.positive.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f),
          shape = RoundedCornerShape(12.dp),
        ),
  ) {
    if (!artworkUrl.isNullOrBlank() && !imageFailed) {
      AsyncImage(
        model = artworkUrl,
        contentDescription = title,
        contentScale = ContentScale.Crop,
        onError = { imageFailed = true },
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.52f),
          modifier = Modifier.size(44.dp),
        )
      }
    }

    // Bottom dark scrim for clean badge legibility on bright covers
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.0f to Color.Black.copy(alpha = 0.14f),
              0.45f to Color.Transparent,
              1.0f to Color.Black.copy(alpha = 0.72f),
            ),
          ),
    )

    // Top-end duration badge (e.g. "58m" / "1h 12m")
    if (durationBadge != null) {
      Surface(
        color = Color.Black.copy(alpha = 0.68f),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
      ) {
        Text(
          text = durationBadge,
          color = Color.White,
          fontSize = 10.5.sp,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }

    // Bottom-start genre / language pill
    if (genreTag != null) {
      Surface(
        color = Color.Black.copy(alpha = 0.62f),
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
      ) {
        Text(
          text = genreTag,
          color = Color.White.copy(alpha = 0.92f),
          fontSize = 10.sp,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
        )
      }
    }

    // Active green playing overlay
    if (isActive && isPlaying) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.36f)),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f)),
        ) {
          Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = "Playing",
            tint = CadenceTokens.positive,
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }
  }
}

@Composable
fun RadioStationQueueCard(
  stations: List<RadioRegistryEntry>,
  activeMediaId: String?,
  isPlaying: Boolean,
  onSelectStation: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (stations.size <= 1) return
  Surface(
    color = Color(0xFF18181D),
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Switch station",
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
      )
      stations.take(6).forEachIndexed { idx, station ->
        val isActive = station.mediaId == activeMediaId
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable { onSelectStation(idx) }
              .padding(vertical = 4.dp),
        ) {
          RadioArtworkCard(
            stationName = station.title,
            mediaId = station.mediaId,
            primaryUrl = station.artworkUrl,
            fallbackUrl = station.fallbackArtworkUrl,
            isPlaying = isActive && isPlaying,
            compact = true,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
          )
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = station.title,
              color = if (isActive) CadenceTokens.positive else Color.White,
              fontSize = 14.5.sp,
              fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = station.subtitle,
              color = Color.White.copy(alpha = 0.6f),
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          if (isActive && isPlaying) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = "Playing",
              tint = CadenceTokens.positive,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RadioStationInfoCard(
  entry: RadioRegistryEntry?,
  stationName: String,
  modifier: Modifier = Modifier,
) {
  if (entry == null) return
  val tags =
    remember(entry.tags) {
      entry.tags
        .split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() && it.length <= 24 }
        .take(6)
    }
  val details =
    remember(entry) {
      buildList {
        if (entry.country.isNotBlank()) add("Region" to entry.country)
        if (entry.language.isNotBlank()) add("Language" to entry.language.replaceFirstChar { it.uppercase() })
        val quality =
          buildList {
            if (entry.codec.isNotBlank()) add(entry.codec.uppercase())
            if (entry.bitrateKbps > 0) add("${entry.bitrateKbps} kbps")
          }.joinToString(" • ")
        if (quality.isNotBlank()) add("Audio" to quality)
      }
    }
  if (details.isEmpty() && tags.isEmpty()) return

  Surface(
    color = Color(0xFF18181D),
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.08f)),
    modifier = modifier.fillMaxWidth().padding(horizontal = 14.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "About $stationName",
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
      )
      details.forEach { (label, value) ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text(label, color = Color.White.copy(alpha = 0.58f), fontSize = 13.5.sp)
          Text(value, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        }
      }
      if (tags.isNotEmpty()) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          tags.forEach { tag ->
            Surface(
              color = Color.White.copy(alpha = 0.09f),
              shape = RoundedCornerShape(999.dp),
            ) {
              Text(
                text = tag,
                color = Color.White.copy(alpha = 0.86f),
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }
        }
      }
    }
  }
}
