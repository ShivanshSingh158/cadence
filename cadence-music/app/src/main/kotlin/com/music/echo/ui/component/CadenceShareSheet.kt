package echo.music.iad1tya.ui.component

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import echo.music.iad1tya.echomusic.updater.CadenceBrandPalette
import echo.music.iad1tya.utils.SongCardData
import echo.music.iad1tya.utils.SongCardExporter
import echo.music.iad1tya.utils.SongCardRenderer
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val CADENCE_SHARE_BASE_URL = "https://cadenceplay.vercel.app"

/** Preview track row displayed on Spotify-style Playlist & Album share cards. */
data class SharePreviewTrack(
  val title: String,
  val artist: String,
  val thumbnailUrl: String? = null,
)

enum class CadenceShareCardTheme {
  VIBRANT,
  DARK_GRADIENT,
  OBSIDIAN,
}

private enum class ShareCardPage {
  SONG_COVER,
  SONG_QUOTE,
  ARTIST_CIRCLE,
  COLLECTION_TRACKLIST,
  COLLECTION_COVER,
  PODCAST_SHOW,
  EPISODE_COVER,
  EPISODE_QUOTE,
}

sealed interface CadenceShareTarget {
  val id: String
  val title: String
  val subtitle: String
  val thumbnailUrl: String?
  val kindLabel: String
  val baseUrl: String

  data class Song(
    override val id: String,
    override val title: String,
    override val subtitle: String,
    override val thumbnailUrl: String?,
    val positionMs: Long = 0L,
    val quoteSnippet: String = "",
    val durationMs: Long = 0L,
    val openInQuoteMode: Boolean = false,
  ) : CadenceShareTarget {
    override val kindLabel: String = "SONG"
    override val baseUrl: String
      get() = "$CADENCE_SHARE_BASE_URL/watch?v=${urlEncode(id)}"
  }

  data class Episode(
    override val id: String,
    override val title: String,
    override val subtitle: String,
    override val thumbnailUrl: String?,
    val positionMs: Long = 0L,
    val quoteSnippet: String = "",
    val durationMs: Long = 0L,
    val openInQuoteMode: Boolean = false,
  ) : CadenceShareTarget {
    override val kindLabel: String = "EPISODE"
    override val baseUrl: String
      get() = "$CADENCE_SHARE_BASE_URL/e/v/${urlEncode(id)}"
  }

  data class Album(
    override val id: String,
    override val title: String,
    override val subtitle: String,
    override val thumbnailUrl: String?,
    val spotifyId: String? = null,
    val fallbackUrl: String? = null,
    val previewTracks: List<SharePreviewTrack> = emptyList(),
  ) : CadenceShareTarget {
    override val kindLabel: String = "ALBUM"
    override val baseUrl: String
      get() =
        fallbackUrl?.takeIf { it.isNotBlank() }
          ?: "$CADENCE_SHARE_BASE_URL/album/${urlEncode(spotifyId ?: id)}"
  }

  data class Playlist(
    override val id: String,
    override val title: String,
    override val subtitle: String,
    override val thumbnailUrl: String?,
    val fallbackUrl: String? = null,
    val previewTracks: List<SharePreviewTrack> = emptyList(),
  ) : CadenceShareTarget {
    override val kindLabel: String = "PLAYLIST"
    override val baseUrl: String
      get() =
        fallbackUrl?.takeIf { it.isNotBlank() }
          ?: "$CADENCE_SHARE_BASE_URL/playlist?list=${urlEncode(id)}"
  }

  data class Artist(
    override val id: String,
    override val title: String,
    override val subtitle: String = "Artist on Cadence Music",
    override val thumbnailUrl: String?,
    val fallbackUrl: String? = null,
  ) : CadenceShareTarget {
    override val kindLabel: String = "ARTIST"
    override val baseUrl: String
      get() =
        fallbackUrl?.takeIf { it.isNotBlank() }
          ?: "$CADENCE_SHARE_BASE_URL/artist/${urlEncode(id)}"
  }

  data class PodcastShow(
    override val id: String,
    override val title: String,
    override val subtitle: String = "Podcast on Cadence Music",
    override val thumbnailUrl: String?,
    val fallbackUrl: String? = null,
  ) : CadenceShareTarget {
    override val kindLabel: String = "PODCAST"
    override val baseUrl: String
      get() =
        fallbackUrl?.takeIf { it.isNotBlank() }
          ?: if (id.startsWith("UC")) {
            "$CADENCE_SHARE_BASE_URL/s/ch/${urlEncode(id)}"
          } else {
            "$CADENCE_SHARE_BASE_URL/playlist?list=${urlEncode(id)}"
          }
  }
}

private data class CardColorScheme(
  val frameColor: Color,
  val innerTop: Color,
  val innerBottom: Color,
  val accent: Color,
)

private fun buildCardScheme(
  dominantRgb: Int,
  darkRgb: Int,
  theme: CadenceShareCardTheme,
): CardColorScheme {
  val dom = Color(dominantRgb)
  val dark = Color(darkRgb)
  return when (theme) {
    CadenceShareCardTheme.VIBRANT ->
      CardColorScheme(
        frameColor = dom,
        innerTop = darkenColor(dominantRgb, 0.36f),
        innerBottom = darkenColor(darkRgb, 0.16f),
        accent = CadenceBrandPalette.Mint,
      )
    CadenceShareCardTheme.DARK_GRADIENT ->
      CardColorScheme(
        frameColor = darkenColor(dominantRgb, 0.42f),
        innerTop = darkenColor(dominantRgb, 0.28f),
        innerBottom = CadenceBrandPalette.ObsidianBase,
        accent = CadenceBrandPalette.Mint,
      )
    CadenceShareCardTheme.OBSIDIAN ->
      CardColorScheme(
        frameColor = CadenceBrandPalette.ObsidianBase,
        innerTop = CadenceBrandPalette.SurfaceElevated,
        innerBottom = CadenceBrandPalette.ObsidianBase,
        accent = CadenceBrandPalette.Mint,
      )
  }
}

private fun darkenColor(rgb: Int, factor: Float): Color {
  val hsv = FloatArray(3)
  AndroidColor.colorToHSV(rgb, hsv)
  hsv[2] = (hsv[2] * factor).coerceIn(0.06f, 0.85f)
  hsv[1] = (hsv[1] * 0.92f).coerceIn(0f, 1f)
  return Color(AndroidColor.HSVToColor(hsv))
}

private fun urlEncode(value: String): String =
  runCatching { URLEncoder.encode(value, "UTF-8") }.getOrDefault(value)

private fun formatShareDuration(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val h = totalSec / 3600L
  val m = (totalSec % 3600L) / 60L
  val s = totalSec % 60L
  return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun formatTimestampQuery(positionMs: Long, include: Boolean): String {
  if (!include || positionMs < 5_000L) return ""
  val totalSec = positionMs / 1000L
  val h = totalSec / 3600L
  val m = (totalSec % 3600L) / 60L
  val s = totalSec % 60L
  val token =
    buildString {
      if (h > 0L) append("${h}h")
      if (m > 0L) append("${m}m")
      if (s > 0L || (h == 0L && m == 0L)) append("${s}s")
    }
  return "at=$token"
}

private fun withShareTimestamp(baseUrl: String, positionMs: Long, include: Boolean): String {
  val query = formatTimestampQuery(positionMs, include)
  if (query.isEmpty()) return baseUrl
  val sep = if ('?' in baseUrl) "&" else "?"
  return "$baseUrl$sep$query"
}

/** Root composition local so every screen, player, or 3-dot menu opens the unified Share sheet. */
val LocalShareSheet = compositionLocalOf<((CadenceShareTarget) -> Unit)?> { null }

/**
 * Unified Spotify-style Share Sheet branded for **Cadence Music**.
 * Features swipeable type-specific cards:
 * - Song: glowing 9:16 [SongCardRenderer] card ↔ serif Quote/Lyrics card (+ optional GIF export)
 * - Artist: bold framed card with circular artist photo
 * - Playlist / Album: Top-4 tracklist card ↔ bold framed cover card
 * - Podcast Show / Episode: framed card ↔ serif transcript Quote card (+ timestamp switch)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceShareSheet(
  target: CadenceShareTarget,
  onDismiss: () -> Unit,
  onFeedback: (String) -> Unit = {},
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  val pages =
    remember(target) {
      when (target) {
        is CadenceShareTarget.Song -> listOf(ShareCardPage.SONG_COVER, ShareCardPage.SONG_QUOTE)
        is CadenceShareTarget.Artist -> listOf(ShareCardPage.ARTIST_CIRCLE)
        is CadenceShareTarget.Playlist ->
          if (target.previewTracks.isNotEmpty()) {
            listOf(ShareCardPage.COLLECTION_TRACKLIST, ShareCardPage.COLLECTION_COVER)
          } else {
            listOf(ShareCardPage.COLLECTION_COVER)
          }
        is CadenceShareTarget.Album ->
          if (target.previewTracks.isNotEmpty()) {
            listOf(ShareCardPage.COLLECTION_TRACKLIST, ShareCardPage.COLLECTION_COVER)
          } else {
            listOf(ShareCardPage.COLLECTION_COVER)
          }
        is CadenceShareTarget.PodcastShow -> listOf(ShareCardPage.PODCAST_SHOW)
        is CadenceShareTarget.Episode -> listOf(ShareCardPage.EPISODE_COVER, ShareCardPage.EPISODE_QUOTE)
      }
    }

  val initialPage =
    remember(target, pages) {
      val wantsQuote =
        (target is CadenceShareTarget.Song && target.openInQuoteMode && target.quoteSnippet.isNotBlank()) ||
          (target is CadenceShareTarget.Episode && target.openInQuoteMode && target.quoteSnippet.isNotBlank())
      if (wantsQuote && pages.size > 1) 1 else 0
    }
  val pagerState = rememberPagerState(initialPage = initialPage) { pages.size }

  val positionMs =
    when (target) {
      is CadenceShareTarget.Song -> target.positionMs
      is CadenceShareTarget.Episode -> target.positionMs
      else -> 0L
    }
  val quoteSnippet =
    when (target) {
      is CadenceShareTarget.Song -> target.quoteSnippet.trim()
      is CadenceShareTarget.Episode -> target.quoteSnippet.trim()
      else -> ""
    }
  val canTimestamp =
    (target is CadenceShareTarget.Song || target is CadenceShareTarget.Episode) &&
      positionMs >= 5_000L

  var cardTheme by remember(target) { mutableStateOf(CadenceShareCardTheme.VIBRANT) }
  var includeTimestamp by remember(target) { mutableStateOf(false) }
  var isExporting by remember { mutableStateOf(false) }
  var gifProgress by remember { mutableFloatStateOf(0f) }

  // Extract artwork palette asynchronously for authentic Spotify-like color framing
  var dominantRgb by remember(target.thumbnailUrl) { mutableStateOf(0xFF2860B8.toInt()) }
  var darkRgb by remember(target.thumbnailUrl) { mutableStateOf(0xFF101C34.toInt()) }
  var coverBitmap by remember(target.thumbnailUrl) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(target.thumbnailUrl) {
    val bmp = loadShareBitmap(context, target.thumbnailUrl)
    coverBitmap = bmp
    if (bmp != null) {
      withContext(Dispatchers.Default) {
        runCatching {
          val palette = Palette.from(bmp).maximumColorCount(24).generate()
          dominantRgb =
            palette.vibrantSwatch?.rgb
              ?: palette.dominantSwatch?.rgb
              ?: palette.mutedSwatch?.rgb
              ?: 0xFF2860B8.toInt()
          darkRgb =
            palette.darkVibrantSwatch?.rgb
              ?: palette.darkMutedSwatch?.rgb
              ?: 0xFF101C34.toInt()
        }
      }
    }
  }

  // Reuse Cadence Music's glowing 9:16 SongCardRenderer for Song Cover cards
  val songCardData =
    remember(target) {
      SongCardData(
        id = target.id.ifBlank { "card" },
        title = target.title.ifBlank { "Cadence Music" },
        artist = target.subtitle.ifBlank { target.kindLabel },
        thumbnailUrl = target.thumbnailUrl,
      )
    }
  var cardRenderer by remember(songCardData) { mutableStateOf<SongCardRenderer?>(null) }
  LaunchedEffect(songCardData) {
    if (target is CadenceShareTarget.Song) {
      cardRenderer = runCatching { SongCardExporter.createRenderer(context, songCardData) }.getOrNull()
    }
  }

  val activePage = pages.getOrElse(pagerState.currentPage) { pages.first() }
  val songCoverPreview by
    produceState<ImageBitmap?>(null, cardRenderer, activePage, isExporting) {
      val renderer = cardRenderer ?: return@produceState
      if (activePage != ShareCardPage.SONG_COVER) return@produceState
      val start = System.nanoTime()
      while (isActive && !isExporting && activePage == ShareCardPage.SONG_COVER) {
        val elapsedMs = (System.nanoTime() - start) / 1_000_000L
        val t = (elapsedMs % SongCardExporter.GIF_LOOP_MS) / SongCardExporter.GIF_LOOP_MS.toFloat()
        value = withContext(Dispatchers.Default) { renderer.render(420, t).asImageBitmap() }
        delay(40L)
      }
    }

  val scheme = remember(dominantRgb, darkRgb, cardTheme) { buildCardScheme(dominantRgb, darkRgb, cardTheme) }
  val animFrame by animateColorAsState(scheme.frameColor, tween(220), label = "shareFrame")
  val animInnerTop by animateColorAsState(scheme.innerTop, tween(220), label = "shareInnerTop")
  val animInnerBot by animateColorAsState(scheme.innerBottom, tween(220), label = "shareInnerBot")

  val activeUrl =
    remember(target, positionMs, includeTimestamp) {
      withShareTimestamp(target.baseUrl, positionMs, includeTimestamp)
    }
  val displayShortUrl =
    remember(activeUrl) { activeUrl.removePrefix("https://").removePrefix("http://") }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  CadenceModalSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(bottom = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Compact Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Share",
          color = Color.White,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
        )
        if (target is CadenceShareTarget.Song && activePage == ShareCardPage.SONG_COVER) {
          Box(
            modifier =
              Modifier.clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .clickable(enabled = !isExporting) {
                  val r = cardRenderer ?: return@clickable
                  isExporting = true
                  gifProgress = 0f
                  scope.launch {
                    val uri =
                      runCatching {
                        SongCardExporter.saveGif(context, r, target.id) { p -> gifProgress = p }
                      }.getOrNull()
                    isExporting = false
                    if (uri != null) {
                      SongCardExporter.share(context, uri, SongCardExporter.MIME_GIF, activeUrl)
                      onDismiss()
                    } else {
                      onFeedback("Couldn't create GIF")
                    }
                  }
                }
                .padding(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Text(
              text = if (isExporting && gifProgress > 0f) "GIF ${(gifProgress * 100).toInt()}%" else "Share GIF",
              color = Color.White,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }

      // Swipeable Spotify-Style Card Pager
      HorizontalPager(
        state = pagerState,
        contentPadding = PaddingValues(horizontal = if (pages.size > 1) 44.dp else 56.dp),
        pageSpacing = 12.dp,
        modifier = Modifier.fillMaxWidth(),
      ) { idx ->
        val page = pages[idx]
        when (page) {
          ShareCardPage.SONG_COVER ->
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .aspectRatio(9f / 16f)
                  .height(340.dp)
                  .clip(RoundedCornerShape(20.dp))
                  .background(Color(0xFF121214))
                  .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp)),
              contentAlignment = Alignment.Center,
            ) {
              val bmp = songCoverPreview
              if (bmp != null) {
                Image(
                  bitmap = bmp,
                  contentDescription = target.title,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                CircularProgressIndicator(
                  color = CadenceBrandPalette.Mint,
                  strokeWidth = 2.5.dp,
                  modifier = Modifier.size(28.dp),
                )
              }
              if (canTimestamp && includeTimestamp) {
                TimestampBadge(
                  text = "At ${formatShareDuration(positionMs)}",
                  modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                )
              }
            }

          ShareCardPage.SONG_QUOTE,
          ShareCardPage.EPISODE_QUOTE ->
            FramedQuoteCard(
              quote = quoteSnippet.ifBlank { target.title }.take(220),
              title = target.title,
              subtitle = target.subtitle,
              thumbnailUrl = target.thumbnailUrl,
              frameColor = animFrame,
              innerTop = animInnerTop,
              innerBot = animInnerBot,
            )

          ShareCardPage.ARTIST_CIRCLE ->
            FramedArtistCard(
              name = target.title,
              subtitle = "Artist on ${echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)}",
              thumbnailUrl = target.thumbnailUrl,
              frameColor = animFrame,
              innerTop = animInnerTop,
              innerBot = animInnerBot,
            )

          ShareCardPage.COLLECTION_TRACKLIST -> {
            val tracks =
              when (target) {
                is CadenceShareTarget.Playlist -> target.previewTracks.take(4)
                is CadenceShareTarget.Album -> target.previewTracks.take(4)
                else -> emptyList()
              }
            val activeAppName = echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)
            val typeSub =
              if (target is CadenceShareTarget.Album) "Album on $activeAppName"
              else "Playlist on $activeAppName"
            FramedTracklistCard(
              title = target.title,
              subtitle = typeSub,
              coverUrl = target.thumbnailUrl,
              tracks = tracks,
              frameColor = animFrame,
              innerTop = animInnerTop,
              innerBot = animInnerBot,
            )
          }

          ShareCardPage.COLLECTION_COVER,
          ShareCardPage.PODCAST_SHOW -> {
            val activeAppName = echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)
            val typeSub =
              when (target) {
                is CadenceShareTarget.Album -> "Album on $activeAppName"
                is CadenceShareTarget.PodcastShow -> "Podcast on $activeAppName"
                else -> "Playlist on $activeAppName"
              }
            FramedCoverCard(
              title = target.title,
              subtitle = typeSub,
              coverUrl = target.thumbnailUrl,
              frameColor = animFrame,
              innerTop = animInnerTop,
              innerBot = animInnerBot,
            )
          }

          ShareCardPage.EPISODE_COVER ->
            FramedEpisodeCard(
              title = target.title,
              subtitle = target.subtitle,
              coverUrl = target.thumbnailUrl,
              timestampText = if (canTimestamp && includeTimestamp) "Starts at ${formatShareDuration(positionMs)}" else null,
              frameColor = animFrame,
              innerTop = animInnerTop,
              innerBot = animInnerBot,
            )
        }
      }

      if (isExporting && gifProgress > 0f) {
        LinearProgressIndicator(
          progress = { gifProgress.coerceIn(0f, 1f) },
          color = CadenceBrandPalette.Mint,
          trackColor = Color.White.copy(alpha = 0.14f),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        )
      }

      // Page Indicator Dots (when swipeable)
      if (pages.size > 1) {
        Row(
          modifier = Modifier.align(Alignment.CenterHorizontally),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          repeat(pages.size) { i ->
            val selected = pagerState.currentPage == i
            Box(
              modifier =
                Modifier.size(if (selected) 7.dp else 6.dp)
                  .clip(CircleShape)
                  .background(if (selected) Color.White else Color.White.copy(alpha = 0.28f)),
            )
          }
        }
      }

      // Theme Swatch Dots + Timestamp Toggle (matches Spotify screenshots)
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement =
          if (canTimestamp) Arrangement.SpaceBetween else Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CadenceShareCardTheme.entries.forEach { option ->
            val dotScheme = buildCardScheme(dominantRgb, darkRgb, option)
            val selected = option == cardTheme
            Box(
              modifier =
                Modifier.size(30.dp)
                  .clip(CircleShape)
                  .background(
                    Brush.linearGradient(listOf(dotScheme.frameColor, dotScheme.innerBottom)),
                  )
                  .then(
                    if (selected) Modifier.border(2.2.dp, Color.White, CircleShape)
                    else Modifier.border(1.dp, Color.White.copy(alpha = 0.26f), CircleShape),
                  )
                  .clickable { cardTheme = option },
            )
          }
        }

        AnimatedVisibility(
          visible = canTimestamp,
          enter = fadeIn(tween(150)) + expandHorizontally(),
          exit = fadeOut(tween(120)) + shrinkHorizontally(),
        ) {
          Row(
            modifier =
              Modifier.clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .toggleable(
                  value = includeTimestamp,
                  role = Role.Switch,
                  onValueChange = { includeTimestamp = it },
                )
                .padding(start = 11.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "At ${formatShareDuration(positionMs)}",
              color = if (includeTimestamp) Color.White else Color(0xFFB3B3B3),
              fontSize = 12.sp,
              fontWeight = FontWeight.Medium,
            )
            echo.music.iad1tya.ui.component.EchoSwitch(
              checked = includeTimestamp,
              onCheckedChange = null,
            )
          }
        }
      }

      // Compact Link Capsule
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              clipboard.setText(AnnotatedString(activeUrl))
              onFeedback("Link copied")
            }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Link,
          contentDescription = null,
          tint = Color(0xFF60A5FA),
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = displayShortUrl,
          color = Color.White,
          fontSize = 12.sp,
          fontFamily = FontFamily.Monospace,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Icon(
          imageVector = Icons.Default.ContentCopy,
          contentDescription = "Copy link",
          tint = Color(0xFF9CA3AF),
          modifier = Modifier.size(15.dp),
        )
      }

      // Spotify-Style 5-Button Circular Action Rail
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        ShareActionCircle(
          label = "Copy link",
          circleColor = Color.White.copy(alpha = 0.12f),
          iconColor = Color.White,
          icon = Icons.Default.Link,
          enabled = !isExporting,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            scope.launch {
              val tsQuery = formatTimestampQuery(positionMs, includeTimestamp)
              val finalUrl = CadenceShortLinks.shortenIfSupported(target, activeUrl, tsQuery)
              clipboard.setText(AnnotatedString(finalUrl))
              onFeedback("Link copied")
              onDismiss()
            }
          },
          modifier = Modifier.weight(1f),
        )
        ShareBrandCircle(
          label = "WhatsApp",
          brush = Brush.linearGradient(listOf(Color(0xFF25D366), Color(0xFF1EBE5D))),
          enabled = !isExporting,
          onClick = {
            scope.launch {
              val tsQuery = formatTimestampQuery(positionMs, includeTimestamp)
              val finalUrl = CadenceShortLinks.shortenIfSupported(target, activeUrl, tsQuery)
              val message = buildShareMessage(target, finalUrl, includeTimestamp, positionMs)
              shareToWhatsApp(context, message)
              onDismiss()
            }
          },
          modifier = Modifier.weight(1f),
        ) {
          WhatsAppIconVector(modifier = Modifier.size(26.dp))
        }
        ShareBrandCircle(
          label = "Stories",
          brush =
            Brush.linearGradient(
              listOf(Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF), Color(0xFF515BD4)),
            ),
          enabled = !isExporting,
          onClick = {
            isExporting = true
            scope.launch {
              val uri =
                exportCurrentCardUri(
                  context = context,
                  target = target,
                  page = activePage,
                  scheme = scheme,
                  coverBitmap = coverBitmap,
                  quoteSnippet = quoteSnippet,
                  renderer = cardRenderer,
                )
              isExporting = false
              if (uri != null) {
                shareCardToInstagramStories(context, uri, activeUrl)
              } else {
                onFeedback("Couldn't create share card")
              }
              onDismiss()
            }
          },
          modifier = Modifier.weight(1f),
        ) {
          InstagramIconVector(modifier = Modifier.size(24.dp))
        }
        ShareActionCircle(
          label = "Save card",
          circleColor = Color.White.copy(alpha = 0.12f),
          iconColor = Color.White,
          icon = Icons.Default.Download,
          enabled = !isExporting,
          onClick = {
            isExporting = true
            scope.launch {
              val saved =
                saveCurrentCardToGallery(
                  context = context,
                  target = target,
                  page = activePage,
                  scheme = scheme,
                  coverBitmap = coverBitmap,
                  quoteSnippet = quoteSnippet,
                  renderer = cardRenderer,
                )
              isExporting = false
              onFeedback(if (saved) "Saved card to Gallery" else "Couldn't save card")
              if (saved) onDismiss()
            }
          },
          modifier = Modifier.weight(1f),
        )
        ShareActionCircle(
          label = "More",
          circleColor = Color.White.copy(alpha = 0.12f),
          iconColor = Color.White,
          icon = Icons.Default.Share,
          enabled = !isExporting,
          onClick = {
            scope.launch {
              val tsQuery = formatTimestampQuery(positionMs, includeTimestamp)
              val finalUrl = CadenceShortLinks.shortenIfSupported(target, activeUrl, tsQuery)
              val message = buildShareMessage(target, finalUrl, includeTimestamp, positionMs)
              val sendIntent =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, message)
                }
              context.startActivity(Intent.createChooser(sendIntent, null))
              onDismiss()
            }
          },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun FramedArtistCard(
  name: String,
  subtitle: String,
  thumbnailUrl: String?,
  frameColor: Color,
  innerTop: Color,
  innerBot: Color,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(340.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(frameColor)
        .padding(horizontal = 20.dp, vertical = 28.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .clip(RoundedCornerShape(14.dp))
          .background(Brush.verticalGradient(listOf(innerTop, innerBot)))
          .padding(18.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      AsyncImage(
        model = thumbnailUrl,
        contentDescription = name,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.align(Alignment.CenterHorizontally)
            .size(168.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f)),
      )
      Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = name,
          color = Color.White,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          color = Color.White.copy(alpha = 0.72f),
          fontSize = 12.5.sp,
          maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        CadenceMiniBrand(color = Color.White)
      }
    }
  }
}

@Composable
private fun FramedTracklistCard(
  title: String,
  subtitle: String,
  coverUrl: String?,
  tracks: List<SharePreviewTrack>,
  frameColor: Color,
  innerTop: Color,
  innerBot: Color,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(340.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(frameColor)
        .padding(16.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .clip(RoundedCornerShape(14.dp))
          .background(Brush.verticalGradient(listOf(innerTop, innerBot)))
          .padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Header row: mini cover + title + "Playlist on Cadence Music"
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        val shareCtx = LocalContext.current
        val shareDensity = androidx.compose.ui.platform.LocalDensity.current
        val headerCoverPx = with(shareDensity) { 64.dp.roundToPx() }
        val headerCoverReq =
          remember(coverUrl, headerCoverPx) {
            coverUrl?.let { ImageRequest.Builder(shareCtx).data(it).size(headerCoverPx).build() }
          }
        AsyncImage(
          model = headerCoverReq,
          contentDescription = title,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(64.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(Color.White.copy(alpha = 0.1f)),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text = subtitle,
            color = Color.White.copy(alpha = 0.76f),
            fontSize = 11.5.sp,
            maxLines = 1,
          )
        }
      }

      // Top 4 tracks list
      val trackCtx = LocalContext.current
      val trackThumbPx = with(androidx.compose.ui.platform.LocalDensity.current) { 38.dp.roundToPx() }
      Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        tracks.take(4).forEach { tr ->
          val trackUrl = tr.thumbnailUrl ?: coverUrl
          val trackReq =
            remember(trackUrl, trackThumbPx) {
              trackUrl?.let { ImageRequest.Builder(trackCtx).data(it).size(trackThumbPx).build() }
            }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            AsyncImage(
              model = trackReq,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier =
                Modifier.size(38.dp)
                  .clip(RoundedCornerShape(5.dp))
                  .background(Color.White.copy(alpha = 0.08f)),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = tr.title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = tr.artist,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        CadenceMiniBrand(color = Color.White)
      }
    }
  }
}

@Composable
private fun FramedCoverCard(
  title: String,
  subtitle: String,
  coverUrl: String?,
  frameColor: Color,
  innerTop: Color,
  innerBot: Color,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(340.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(frameColor)
        .padding(horizontal = 24.dp, vertical = 28.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .clip(RoundedCornerShape(14.dp))
          .background(Brush.verticalGradient(listOf(innerTop, innerBot)))
          .padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      val coverCtx = LocalContext.current
      val coverSizePx = with(androidx.compose.ui.platform.LocalDensity.current) { 260.dp.roundToPx() }
      val coverReq =
        remember(coverUrl, coverSizePx) {
          coverUrl?.let { ImageRequest.Builder(coverCtx).data(it).size(coverSizePx).build() }
        }
      AsyncImage(
        model = coverReq,
        contentDescription = title,
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f)),
      )
      Spacer(Modifier.height(12.dp))
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          color = Color.White,
          fontSize = 16.5.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          color = Color.White.copy(alpha = 0.72f),
          fontSize = 12.sp,
          maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        CadenceMiniBrand(color = Color.White)
      }
    }
  }
}

@Composable
private fun FramedEpisodeCard(
  title: String,
  subtitle: String,
  coverUrl: String?,
  timestampText: String?,
  frameColor: Color,
  innerTop: Color,
  innerBot: Color,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(340.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(frameColor)
        .padding(20.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .clip(RoundedCornerShape(14.dp))
          .background(Brush.verticalGradient(listOf(innerTop, innerBot)))
          .padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CadenceMiniBrand(color = CadenceBrandPalette.Mint)
        if (timestampText != null) TimestampBadge(text = timestampText)
      }
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
      ) {
        val epCtx = LocalContext.current
        val epDensity = androidx.compose.ui.platform.LocalDensity.current
        val epWidthPx = with(epDensity) { 280.dp.roundToPx() }
        val epHeightPx = with(epDensity) { 158.dp.roundToPx() }
        val epReq =
          remember(coverUrl, epWidthPx, epHeightPx) {
            coverUrl?.let {
              ImageRequest.Builder(epCtx).data(it).size(epWidthPx, epHeightPx).build()
            }
          }
        AsyncImage(
          model = epReq,
          contentDescription = title,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.fillMaxWidth()
              .aspectRatio(16f / 9f)
              .clip(RoundedCornerShape(12.dp))
              .background(Color.White.copy(alpha = 0.08f)),
        )
        Spacer(Modifier.height(14.dp))
        Text(
          text = title,
          color = Color.White,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = subtitle,
          color = Color.White.copy(alpha = 0.72f),
          fontSize = 12.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(Modifier.height(2.dp))
    }
  }
}

@Composable
private fun FramedQuoteCard(
  quote: String,
  title: String,
  subtitle: String,
  thumbnailUrl: String?,
  frameColor: Color,
  innerTop: Color,
  innerBot: Color,
) {
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .height(340.dp)
        .clip(RoundedCornerShape(20.dp))
        .background(frameColor)
        .padding(18.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .clip(RoundedCornerShape(14.dp))
          .background(Brush.verticalGradient(listOf(innerTop, innerBot)))
          .padding(18.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      CadenceMiniBrand(color = CadenceBrandPalette.Mint)
      Text(
        text = "“$quote”",
        color = Color.White,
        fontSize = if (quote.length > 130) 15.sp else 18.sp,
        lineHeight = if (quote.length > 130) 21.sp else 25.sp,
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        maxLines = 7,
        overflow = TextOverflow.Ellipsis,
      )
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(color = Color.White.copy(alpha = 0.14f), thickness = 0.8.dp)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AsyncImage(
            model = thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.size(40.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.08f)),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = title,
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = subtitle,
              color = Color.White.copy(alpha = 0.72f),
              fontSize = 11.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CadenceMiniBrand(color: Color) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
      listOf(6.dp, 11.dp, 8.dp, 12.dp).forEach { h ->
        Box(Modifier.width(2.2.dp).height(h).clip(CircleShape).background(color))
      }
    }
    val activeAppName = echo.music.iad1tya.utils.IconUtils.getActiveAppName(LocalContext.current)
    Text(
      text = activeAppName,
      color = color,
      fontSize = 11.5.sp,
      fontWeight = FontWeight.Bold,
      letterSpacing = 0.2.sp,
    )
  }
}

@Composable
private fun TimestampBadge(text: String, modifier: Modifier = Modifier) {
  Box(
    modifier =
      modifier
        .clip(CircleShape)
        .background(Color.Black.copy(alpha = 0.56f))
        .padding(horizontal = 9.dp, vertical = 4.dp),
  ) {
    Text(text = text, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
  }
}

@Composable
private fun ShareActionCircle(
  label: String,
  circleColor: Color,
  iconColor: Color,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  Column(
    modifier = modifier.clickable(enabled = enabled, onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Box(
      modifier =
        Modifier.size(54.dp)
          .clip(CircleShape)
          .background(if (enabled) circleColor else circleColor.copy(alpha = 0.45f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = iconColor,
        modifier = Modifier.size(22.dp),
      )
    }
    Text(
      text = label,
      color = Color(0xFFB3B3B3),
      fontSize = 11.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun ShareBrandCircle(
  label: String,
  brush: Brush,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  iconContent: @Composable () -> Unit,
) {
  Column(
    modifier = modifier.clickable(enabled = enabled, onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(7.dp),
  ) {
    Box(
      modifier = Modifier.size(54.dp).clip(CircleShape).background(brush),
      contentAlignment = Alignment.Center,
    ) {
      iconContent()
    }
    Text(
      text = label,
      color = Color(0xFFB3B3B3),
      fontSize = 11.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun WhatsAppIconVector(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    drawCircle(
      color = Color.White,
      radius = w * 0.40f,
      center = Offset(w * 0.50f, h * 0.47f),
      style = Stroke(width = w * 0.085f),
    )
    val tail =
      Path().apply {
        moveTo(w * 0.24f, h * 0.72f)
        lineTo(w * 0.16f, h * 0.90f)
        lineTo(w * 0.36f, h * 0.82f)
        close()
      }
    drawPath(tail, color = Color.White)
    val phone =
      Path().apply {
        moveTo(w * 0.37f, h * 0.35f)
        cubicTo(w * 0.33f, h * 0.43f, w * 0.43f, h * 0.60f, w * 0.57f, h * 0.63f)
        lineTo(w * 0.64f, h * 0.58f)
      }
    drawPath(
      phone,
      color = Color.White,
      style = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
  }
}

@Composable
private fun InstagramIconVector(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    drawRoundRect(
      color = Color.White,
      topLeft = Offset(w * 0.14f, h * 0.14f),
      size = Size(w * 0.72f, h * 0.72f),
      cornerRadius = CornerRadius(w * 0.20f, w * 0.20f),
      style = Stroke(width = w * 0.085f),
    )
    drawCircle(
      color = Color.White,
      radius = w * 0.17f,
      center = Offset(w * 0.5f, h * 0.5f),
      style = Stroke(width = w * 0.085f),
    )
    drawCircle(color = Color.White, radius = w * 0.055f, center = Offset(w * 0.72f, h * 0.29f))
  }
}

private suspend fun loadShareBitmap(context: Context, url: String?): Bitmap? {
  if (url.isNullOrBlank()) return null
  return withContext(Dispatchers.IO) {
    runCatching {
      val req = ImageRequest.Builder(context).data(url).allowHardware(false).build()
      (SingletonImageLoader.get(context).execute(req) as? SuccessResult)?.image?.toBitmap()
    }.getOrNull()
  }
}

private fun buildShareMessage(
  target: CadenceShareTarget,
  url: String,
  includeTimestamp: Boolean,
  positionMs: Long,
): String =
  buildString {
    append(target.title)
    if (target.subtitle.isNotBlank()) {
      append(" — ")
      append(target.subtitle)
    }
    if (includeTimestamp && positionMs >= 5_000L) {
      append(" (at ")
      append(formatShareDuration(positionMs))
      append(")")
    }
    append("\n")
    append(url)
  }

private fun shareToWhatsApp(context: Context, message: String) {
  val waIntent =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      setPackage("com.whatsapp")
      putExtra(Intent.EXTRA_TEXT, message)
    }
  try {
    context.startActivity(waIntent)
  } catch (_: ActivityNotFoundException) {
    context.startActivity(
      Intent.createChooser(
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, message)
        },
        null,
      ),
    )
  }
}

private fun shareCardToInstagramStories(context: Context, imageUri: Uri, linkUrl: String) {
  val storyIntent =
    Intent("com.instagram.share.ADD_TO_STORY").apply {
      setDataAndType(imageUri, "image/png")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      putExtra("content_url", linkUrl)
    }
  try {
    context.grantUriPermission(
      "com.instagram.android",
      imageUri,
      Intent.FLAG_GRANT_READ_URI_PERMISSION,
    )
    context.startActivity(storyIntent)
  } catch (_: Exception) {
    SongCardExporter.share(context, imageUri, SongCardExporter.MIME_PNG, linkUrl)
  }
}

private suspend fun renderCardBitmap(
  context: Context,
  target: CadenceShareTarget,
  page: ShareCardPage,
  scheme: CardColorScheme,
  coverBitmap: Bitmap?,
  quoteSnippet: String,
  renderer: SongCardRenderer?,
): Bitmap? =
  withContext(Dispatchers.Default) {
    if (page == ShareCardPage.SONG_COVER) {
      val baseRenderer =
        renderer
          ?: runCatching {
            SongCardExporter.createRenderer(
              context,
              SongCardData(target.id.ifBlank { "card" }, target.title, target.subtitle, target.thumbnailUrl),
            )
          }.getOrNull()
          ?: return@withContext null
      return@withContext baseRenderer.render(SongCardExporter.IMAGE_WIDTH, SongCardRenderer.STILL_POSITION)
    }

    val width = 1080
    val height = 1920
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.drawColor(scheme.frameColor.toArgb())

    // Inner rounded container (exact match to Spotify preview frame)
    val innerRect = RectF(84f, 240f, width - 84f, height - 240f)
    val innerPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            0f,
            innerRect.top,
            0f,
            innerRect.bottom,
            scheme.innerTop.toArgb(),
            scheme.innerBottom.toArgb(),
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawRoundRect(innerRect, 54f, 54f, innerPaint)

    val titlePaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 68f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
    val subPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCCFFFFFF.toInt()
        textSize = 42f
      }
    val brandPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 38f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }

    when (page) {
      ShareCardPage.ARTIST_CIRCLE -> {
        val diameter = 620f
        val cx = width / 2f
        val cy = innerRect.top + 430f
        drawCircularBitmap(canvas, coverBitmap, cx, cy, diameter / 2f)
        drawStaticText(canvas, target.title, titlePaint, innerRect.left + 72f, innerRect.bottom - 360f, innerRect.width() - 144f, 2)
        val activeAppName = echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)
        canvas.drawText("Artist on $activeAppName", innerRect.left + 72f, innerRect.bottom - 180f, subPaint)
        canvas.drawText(activeAppName, innerRect.left + 72f, innerRect.bottom - 90f, brandPaint)
      }

      ShareCardPage.COLLECTION_TRACKLIST -> {
        val tracks =
          when (target) {
            is CadenceShareTarget.Playlist -> target.previewTracks.take(4)
            is CadenceShareTarget.Album -> target.previewTracks.take(4)
            else -> emptyList()
          }
        val headerSize = 200f
        drawRoundedBitmap(canvas, coverBitmap, RectF(innerRect.left + 64f, innerRect.top + 80f, innerRect.left + 64f + headerSize, innerRect.top + 80f + headerSize), 24f)
        drawStaticText(canvas, target.title, titlePaint, innerRect.left + 300f, innerRect.top + 96f, innerRect.width() - 364f, 2)
        val activeAppName = echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)
        val kindSub = if (target is CadenceShareTarget.Album) "Album on $activeAppName" else "Playlist on $activeAppName"
        canvas.drawText(kindSub, innerRect.left + 300f, innerRect.top + 258f, subPaint)

        var y = innerRect.top + 380f
        val rowCover = 128f
        val trTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE; textSize = 44f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val trSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3FFFFFF.toInt(); textSize = 36f }
        tracks.forEach { tr ->
          val trBmp = loadShareBitmap(context, tr.thumbnailUrl) ?: coverBitmap
          drawRoundedBitmap(canvas, trBmp, RectF(innerRect.left + 64f, y, innerRect.left + 64f + rowCover, y + rowCover), 16f)
          drawStaticText(canvas, tr.title, trTitlePaint, innerRect.left + 224f, y + 18f, innerRect.width() - 288f, 1)
          drawStaticText(canvas, tr.artist, trSubPaint, innerRect.left + 224f, y + 76f, innerRect.width() - 288f, 1)
          y += 190f
        }
        canvas.drawText(echo.music.iad1tya.utils.IconUtils.getActiveAppName(context), innerRect.right - 340f, innerRect.bottom - 80f, brandPaint)
      }

      ShareCardPage.SONG_QUOTE,
      ShareCardPage.EPISODE_QUOTE -> {
        val quote = "“${quoteSnippet.ifBlank { target.title }.take(240)}”"
        val qPaint =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textSize = if (quote.length > 140) 54f else 66f
            typeface = Typeface.SERIF
          }
        canvas.drawText(echo.music.iad1tya.utils.IconUtils.getActiveAppName(context).uppercase(), innerRect.left + 72f, innerRect.top + 120f, brandPaint)
        drawStaticText(canvas, quote, qPaint, innerRect.left + 72f, innerRect.top + 260f, innerRect.width() - 144f, 8)
        drawStaticText(canvas, target.title, TextPaint(titlePaint).apply { textSize = 48f }, innerRect.left + 72f, innerRect.bottom - 240f, innerRect.width() - 144f, 2)
        canvas.drawText(target.subtitle.take(48), innerRect.left + 72f, innerRect.bottom - 100f, subPaint)
      }

      else -> {
        val coverRect = RectF(innerRect.left + 68f, innerRect.top + 72f, innerRect.right - 68f, innerRect.top + 72f + (innerRect.width() - 136f))
        drawRoundedBitmap(canvas, coverBitmap, coverRect, 30f)
        drawStaticText(canvas, target.title, titlePaint, innerRect.left + 72f, coverRect.bottom + 72f, innerRect.width() - 144f, 2)
        val activeAppName = echo.music.iad1tya.utils.IconUtils.getActiveAppName(context)
        val kindSub =
          when (target) {
            is CadenceShareTarget.Album -> "Album on $activeAppName"
            is CadenceShareTarget.PodcastShow -> "Podcast on $activeAppName"
            is CadenceShareTarget.Episode -> target.subtitle
            else -> "Playlist on $activeAppName"
          }
        canvas.drawText(kindSub, innerRect.left + 72f, innerRect.bottom - 180f, subPaint)
        canvas.drawText(activeAppName, innerRect.left + 72f, innerRect.bottom - 90f, brandPaint)
      }
    }

    bmp
  }

private fun drawCircularBitmap(canvas: AndroidCanvas, bmp: Bitmap?, cx: Float, cy: Float, radius: Float) {
  if (bmp == null) {
    canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF })
    return
  }
  val side = min(bmp.width, bmp.height).toFloat()
  val scale = (radius * 2f) / side
  val matrix = Matrix().apply {
    setScale(scale, scale)
    postTranslate(cx - bmp.width * scale / 2f, cy - bmp.height * scale / 2f)
  }
  val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
  canvas.drawCircle(cx, cy, radius, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader })
}

private fun drawRoundedBitmap(canvas: AndroidCanvas, bmp: Bitmap?, rect: RectF, radius: Float) {
  if (bmp == null) {
    canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26FFFFFF })
    return
  }
  val side = min(bmp.width, bmp.height).toFloat()
  val scale = maxOf(rect.width() / side, rect.height() / side)
  val matrix = Matrix().apply {
    setScale(scale, scale)
    postTranslate(rect.centerX() - bmp.width * scale / 2f, rect.centerY() - bmp.height * scale / 2f)
  }
  val shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(matrix) }
  canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader })
}

private fun drawStaticText(
  canvas: AndroidCanvas,
  text: String,
  paint: TextPaint,
  x: Float,
  y: Float,
  maxWidth: Float,
  maxLines: Int,
) {
  val layout =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth.toInt().coerceAtLeast(10))
      .setAlignment(Layout.Alignment.ALIGN_NORMAL)
      .setMaxLines(maxLines)
      .setEllipsize(TextUtils.TruncateAt.END)
      .build()
  canvas.save()
  canvas.translate(x, y)
  layout.draw(canvas)
  canvas.restore()
}

private suspend fun exportCurrentCardUri(
  context: Context,
  target: CadenceShareTarget,
  page: ShareCardPage,
  scheme: CardColorScheme,
  coverBitmap: Bitmap?,
  quoteSnippet: String,
  renderer: SongCardRenderer?,
): Uri? {
  val bmp =
    withContext(Dispatchers.Default) {
      renderCardBitmap(context, target, page, scheme, coverBitmap, quoteSnippet, renderer)
    } ?: return null
  return try {
    withContext(Dispatchers.IO) {
      val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
      val cutoffMs = System.currentTimeMillis() - 60L * 60L * 1000L
      val existing = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
      existing.forEachIndexed { idx, old ->
        if (idx >= 4 || old.lastModified() < cutoffMs) {
          runCatching { old.delete() }
        }
      }
      val file = File(dir, "cadence-card-${System.currentTimeMillis()}.png")
      FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
      FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
    }
  } catch (_: Exception) {
    null
  } finally {
    bmp.recycle()
  }
}

private suspend fun saveCurrentCardToGallery(
  context: Context,
  target: CadenceShareTarget,
  page: ShareCardPage,
  scheme: CardColorScheme,
  coverBitmap: Bitmap?,
  quoteSnippet: String,
  renderer: SongCardRenderer?,
): Boolean =
  withContext(Dispatchers.IO) {
    val bmp = renderCardBitmap(context, target, page, scheme, coverBitmap, quoteSnippet, renderer) ?: return@withContext false
    try {
      val values =
        ContentValues().apply {
          put(MediaStore.Images.Media.DISPLAY_NAME, "cadence_card_${System.currentTimeMillis()}.png")
          put(MediaStore.Images.Media.MIME_TYPE, "image/png")
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Cadence")
            put(MediaStore.Images.Media.IS_PENDING, 1)
          }
        }
      val resolver = context.contentResolver
      val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext false
      resolver.openOutputStream(uri)?.use { out ->
        if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) return@withContext false
      } ?: return@withContext false
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
      }
      true
    } catch (_: Exception) {
      false
    } finally {
      bmp.recycle()
    }
  }
