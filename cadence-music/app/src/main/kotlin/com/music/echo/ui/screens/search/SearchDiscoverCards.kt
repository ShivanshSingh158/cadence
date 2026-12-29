package echo.music.iad1tya.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.NothingTextStyles
import echo.music.iad1tya.ui.theme.cadencePressScale
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing

internal data class StartBrowseItem(
  val title: String,
  val route: String,
  val startColor: Color,
  val endColor: Color,
  val iconRes: Int,
)

internal val START_BROWSE_ITEMS =
  listOf(
    StartBrowseItem(
      title = "Music",
      route = "mood_and_genres",
      startColor = Color(0xFF9D174D),
      endColor = Color(0xFFBE185D),
      iconRes = R.drawable.music_note,
    ),
    StartBrowseItem(
      title = "Podcasts",
      route = "podcasts",
      startColor = Color(0xFF0F766E),
      endColor = Color(0xFF0D9488),
      iconRes = R.drawable.radio,
    ),
    StartBrowseItem(
      title = "Charts",
      route = "charts_screen",
      startColor = Color(0xFF4338CA),
      endColor = Color(0xFF6D28D9),
      iconRes = R.drawable.trending_up,
    ),
    StartBrowseItem(
      title = "New Releases",
      route = "new_release",
      startColor = Color(0xFF3F6212),
      endColor = Color(0xFF65A30D),
      iconRes = R.drawable.album,
    ),
    StartBrowseItem(
      title = "Music Flow",
      route = "music_flow",
      startColor = Color(0xFF9A3412),
      endColor = Color(0xFFC2410C),
      iconRes = R.drawable.swipe_vertical,
    ),
    StartBrowseItem(
      title = "Made For You",
      route = "generate",
      startColor = Color(0xFF334155),
      endColor = Color(0xFF475569),
      iconRes = R.drawable.sparks,
    ),
  )

/**
 * Compact Spotify-style category tile with tilted corner artwork tucked cleanly bottom-right
 * so baked-in playlist text NEVER collides behind the category title.
 */
@Composable
fun TiltedDiscoverCategoryCard(
  category: DiscoverCategory,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  imageUrl: String? = category.imageUrl,
  height: Dp = 88.dp,
  isWideSpan: Boolean = false,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val context = LocalContext.current

  if (isNothing) {
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .heightIn(min = height)
          .clip(RoundedCornerShape(12.dp))
          .background(tokens.surface1)
          .border(1.dp, tokens.border, RoundedCornerShape(12.dp))
          .clickable(onClick = onClick)
          .padding(14.dp),
    ) {
      Box(
        modifier =
          Modifier.align(Alignment.TopEnd)
            .size(6.dp)
            .clip(CircleShape)
            .background(tokens.textMuted),
      )
      Text(
        text = category.title.uppercase(),
        style = NothingTextStyles.sectionHeader.copy(fontSize = 14.sp),
        color = tokens.textPrimary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.align(Alignment.BottomStart),
      )
    }
    return
  }

  val shape = RoundedCornerShape(12.dp)
  val artSize = if (isWideSpan) 80.dp else 56.dp
  val artPx = if (isWideSpan) 240 else 168
  val thumbModel =
    remember(imageUrl, artPx) {
      imageUrl?.let {
        ImageRequest.Builder(context)
          .data(it)
          .size(artPx)
          .crossfade(true)
          .build()
      }
    }

  val cardBrush =
    remember(category.startColor, category.endColor) {
      Brush.linearGradient(colors = listOf(category.startColor, category.endColor))
    }
  val titleScrimBrush =
    remember {
      Brush.horizontalGradient(
        0.0f to Color.Black.copy(alpha = 0.24f),
        0.65f to Color.Black.copy(alpha = 0.08f),
        1.0f to Color.Transparent,
      )
    }
  val thumbShape = remember { RoundedCornerShape(6.dp) }
  val interactionSource = remember { MutableInteractionSource() }
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = height)
        .cadencePressScale(interactionSource, pressedScale = 0.97f)
        .clip(shape)
        .background(cardBrush)
        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = onClick,
        ),
  ) {
    // Clean tilted artwork anchored bottom-right (zero shadow on rotated grid tile!)
    if (thumbModel != null) {
      AsyncImage(
        model = thumbModel,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .offset(x = 14.dp, y = 14.dp)
            .size(artSize)
            .rotate(22f)
            .clip(thumbShape)
            .border(0.5.dp, Color.Black.copy(alpha = 0.22f), thumbShape)
            .background(Color.Black.copy(alpha = 0.18f)),
      )
    }

    // Soft scrim ensures crisp white text legibility across vibrant tile gradients
    Box(modifier = Modifier.matchParentSize().background(titleScrimBrush))

    if (isWideSpan) {
      Column(
        modifier =
          Modifier.align(Alignment.CenterStart)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 100.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = category.title,
          color = Color.White,
          fontSize = 16.5.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "Explore playlists, albums & mixes",
          color = Color.White.copy(alpha = 0.80f),
          fontSize = 12.5.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    } else {
      Text(
        text = category.title,
        color = Color.White,
        style =
          TextStyle(
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 16.5.sp,
            hyphens = Hyphens.None,
            lineBreak = LineBreak.Simple,
          ),
        maxLines = 2,
        softWrap = true,
        overflow = TextOverflow.Ellipsis,
        modifier =
          Modifier.align(Alignment.TopStart)
            .padding(start = 12.dp, top = 12.dp, bottom = 18.dp, end = 34.dp),
      )
    }
  }
}

@Composable
internal fun StartBrowseTile(
  item: StartBrowseItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isNothing = MaterialTheme.isNothingTheme
  val tokens = MaterialTheme.nothing
  val shape = RoundedCornerShape(10.dp)

  val interactionSource = remember { MutableInteractionSource() }
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 64.dp)
        .cadencePressScale(interactionSource, pressedScale = 0.97f)
        .clip(shape)
        .background(
          brush =
            if (isNothing) androidx.compose.ui.graphics.SolidColor(tokens.surface1)
            else Brush.linearGradient(listOf(item.startColor, item.endColor)),
        )
        .border(
          width = if (isNothing) 1.dp else 0.5.dp,
          color = if (isNothing) tokens.border else Color.White.copy(alpha = 0.10f),
          shape = shape,
        )
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = onClick,
        ),
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .offset(x = 12.dp, y = 12.dp)
          .size(52.dp)
          .rotate(22f)
          .clip(RoundedCornerShape(8.dp))
          .background(Color.White.copy(alpha = if (isNothing) 0.08f else 0.20f)),
    ) {
      Icon(
        painter = painterResource(item.iconRes),
        contentDescription = null,
        tint = if (isNothing) tokens.textPrimary else Color.White,
        modifier = Modifier.size(26.dp).rotate(-22f),
      )
    }

    Text(
      text = if (isNothing) item.title.replace("\n", " ").uppercase() else item.title,
      color = if (isNothing) tokens.textPrimary else Color.White,
      style =
        TextStyle(
          fontSize = if (isNothing) 12.sp else 13.5.sp,
          fontWeight = FontWeight.Bold,
          lineHeight = 16.5.sp,
          hyphens = Hyphens.None,
          lineBreak = LineBreak.Simple,
        ),
      maxLines = 2,
      softWrap = true,
      overflow = TextOverflow.Ellipsis,
      modifier =
        Modifier.align(Alignment.TopStart)
          .padding(start = 12.dp, top = 11.dp, bottom = 11.dp, end = 42.dp),
    )
  }
}

/**
 * Vertical 9:16 preview card ("Playlists you can watch") for music video & mood discovery.
 */
@Composable
internal fun VisualDiscoverCard(
  title: String,
  subtitle: String?,
  thumbnailUrl: String?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val shape = RoundedCornerShape(12.dp)
  val thumbModel =
    remember(thumbnailUrl) {
      thumbnailUrl?.let {
        ImageRequest.Builder(context)
          .data(it)
          .size(372, 576)
          .build()
      }
    }

  Box(
    modifier =
      modifier
        .width(124.dp)
        .height(192.dp)
        .clip(shape)
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape)
        .clickable(onClick = onClick),
  ) {
    if (thumbModel != null) {
      AsyncImage(
        model = thumbModel,
        contentDescription = title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
    }

    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.0f to Color.Black.copy(alpha = 0.04f),
              0.55f to Color.Transparent,
              0.78f to Color.Black.copy(alpha = 0.52f),
              1.0f to Color.Black.copy(alpha = 0.88f),
            ),
          ),
    )

    Column(
      modifier =
        Modifier.align(Alignment.BottomStart)
          .padding(horizontal = 10.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
      Text(
        text = title,
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 16.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          color = Color.White.copy(alpha = 0.72f),
          fontSize = 10.5.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
