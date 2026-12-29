package echo.music.iad1tya.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

@Immutable
data class MoodVibeCardSpec(
  val title: String,
  val subtitle: String,
  val gradientStart: Color,
  val gradientEnd: Color,
  val glowColor: Color,
  val glowAlpha: Float,
  val icon: ImageVector,
)

val defaultMoodVibeCards: List<MoodVibeCardSpec> =
  listOf(
    MoodVibeCardSpec(
      title = "Bollywood",
      subtitle = "Hits • Classics",
      gradientStart = Color(0xFF3B1228),
      gradientEnd = Color(0xFF1C0A15),
      glowColor = Color(0xFFE11D62),
      glowAlpha = 0.28f,
      icon = Icons.Rounded.MovieFilter,
    ),
    MoodVibeCardSpec(
      title = "Punjabi",
      subtitle = "Energy • Beats",
      gradientStart = Color(0xFF3D210B),
      gradientEnd = Color(0xFF1C1007),
      glowColor = Color(0xFFF59E0B),
      glowAlpha = 0.28f,
      icon = Icons.Rounded.Whatshot,
    ),
    MoodVibeCardSpec(
      title = "Indie",
      subtitle = "Acoustic • Alt",
      gradientStart = Color(0xFF0F2F2C),
      gradientEnd = Color(0xFF081817),
      glowColor = Color(0xFF14B8A6),
      glowAlpha = 0.26f,
      icon = Icons.Rounded.GraphicEq,
    ),
    MoodVibeCardSpec(
      title = "Chill",
      subtitle = "Slow • Unwind",
      gradientStart = Color(0xFF12263F),
      gradientEnd = Color(0xFF09131F),
      glowColor = Color(0xFF38BDF8),
      glowAlpha = 0.26f,
      icon = Icons.Rounded.NightlightRound,
    ),
    MoodVibeCardSpec(
      title = "Workout",
      subtitle = "Cardio • Pump",
      gradientStart = Color(0xFF3A1515),
      gradientEnd = Color(0xFF1A0909),
      glowColor = Color(0xFFEF4444),
      glowAlpha = 0.28f,
      icon = Icons.Rounded.FitnessCenter,
    ),
    MoodVibeCardSpec(
      title = "Focus",
      subtitle = "Deep • Study",
      gradientStart = Color(0xFF1C2541),
      gradientEnd = Color(0xFF0B1020),
      glowColor = Color(0xFF818CF8),
      glowAlpha = 0.26f,
      icon = Icons.Rounded.CenterFocusStrong,
    ),
    MoodVibeCardSpec(
      title = "Hip-Hop",
      subtitle = "Bars • Bass",
      gradientStart = Color(0xFF2B1B3E),
      gradientEnd = Color(0xFF120B1C),
      glowColor = Color(0xFFA855F7),
      glowAlpha = 0.27f,
      icon = Icons.Rounded.Album,
    ),
    MoodVibeCardSpec(
      title = "Pop",
      subtitle = "Chart • Fresh",
      gradientStart = Color(0xFF152E38),
      gradientEnd = Color(0xFF0A171C),
      glowColor = Color(0xFF2DD4BF),
      glowAlpha = 0.26f,
      icon = Icons.Rounded.AutoAwesome,
    ),
    MoodVibeCardSpec(
      title = "Lo-Fi",
      subtitle = "Late night • Warm",
      gradientStart = Color(0xFF2B2038),
      gradientEnd = Color(0xFF130E1A),
      glowColor = Color(0xFFC084FC),
      glowAlpha = 0.24f,
      icon = Icons.Rounded.Headphones,
    ),
    MoodVibeCardSpec(
      title = "Romance",
      subtitle = "Soft • Feels",
      gradientStart = Color(0xFF3A162C),
      gradientEnd = Color(0xFF180A14),
      glowColor = Color(0xFFFB7185),
      glowAlpha = 0.27f,
      icon = Icons.Rounded.Favorite,
    ),
  )

@Composable
fun ExploreMoodsEditorialRow(
  onMoodClick: (String) -> Unit,
  coverUrlsByMood: Map<String, String> = emptyMap(),
  cards: List<MoodVibeCardSpec> = defaultMoodVibeCards,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
  ) {
    Text(
      text = "Explore moods & genres",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(cards, key = { it.title }) { card ->
        MoodVibeCard(
          spec = card,
          coverUrl = coverUrlsByMood[card.title],
          onClick = { onMoodClick(card.title) },
        )
      }
    }
  }
}

@Composable
private fun MoodVibeCard(
  spec: MoodVibeCardSpec,
  coverUrl: String?,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.955f else 1f,
    animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
    label = "moodCardScale",
  )
  val cardShape = remember { RoundedCornerShape(6.dp) }

  Box(
    modifier =
      Modifier
        .width(156.dp)
        .height(88.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(cardShape)
        .background(
          Brush.linearGradient(
            colors = listOf(spec.gradientStart, spec.gradientEnd),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
          ),
        )
        .drawBehind {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(spec.glowColor.copy(alpha = spec.glowAlpha), Color.Transparent),
                center = Offset(size.width * 0.88f, size.height * 0.82f),
                radius = size.width * 0.68f,
              ),
          )
        }
        .border(
          width = 0.75.dp,
          color = Color.White.copy(alpha = 0.09f),
          shape = cardShape,
        )
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = onClick,
        ),
  ) {
    // Bottom-right visual: tilted real cover thumbnail if matched from feed, else crisp mood icon.
    if (!coverUrl.isNullOrBlank()) {
      AsyncImage(
        model = coverUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .offset(x = 8.dp, y = 8.dp)
            .size(52.dp)
            .graphicsLayer { rotationZ = -12f }
            .shadow(6.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(4.dp)),
      )
    } else {
      Icon(
        imageVector = spec.icon,
        contentDescription = null,
        tint = spec.glowColor.copy(alpha = 0.42f),
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .offset(x = 6.dp, y = 6.dp)
            .size(44.dp)
            .graphicsLayer { rotationZ = -12f },
      )
    }

    // Editorial title & subtitle on the left, protected from visual overlap.
    Column(
      verticalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier
          .fillMaxSize()
          .padding(start = 13.dp, top = 12.dp, bottom = 12.dp, end = 48.dp),
    ) {
      Text(
        text = spec.title,
        style = MaterialTheme.typography.titleSmall.copy(
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = (-0.2).sp,
        ),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = spec.subtitle,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 11.sp,
          fontWeight = FontWeight.Medium,
        ),
        color = Color.White.copy(alpha = 0.72f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
