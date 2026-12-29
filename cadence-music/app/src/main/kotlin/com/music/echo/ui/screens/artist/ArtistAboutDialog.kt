package echo.music.iad1tya.ui.screens.artist

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import echo.music.iad1tya.ui.theme.CadenceTokens
import echo.music.iad1tya.ui.theme.isNothingTheme
import echo.music.iad1tya.ui.theme.nothing
import echo.music.iad1tya.utils.ListenerFormatUtils

data class ArtistSocialLink(
  val label: String,
  val url: String,
  val icon: ImageVector = Icons.Rounded.Public,
)

/** Extracts clickable connected social / web links from bio runs, plain text URLs, and fallbacks. */
fun extractArtistSocialLinks(
  description: String?,
  runUrls: List<Pair<String, String>>,
  artistShareLink: String?,
  wikipediaUrl: String?,
): List<ArtistSocialLink> {
  val seen = mutableSetOf<String>()
  val result = mutableListOf<ArtistSocialLink>()

  fun addUrl(rawUrl: String, fallbackLabel: String? = null) {
    val url = rawUrl.trim()
    if (!url.startsWith("http://") && !url.startsWith("https://")) return
    val normalized = url.lowercase().trimEnd('/')
    if (!seen.add(normalized)) return

    val (label, icon) =
      when {
        normalized.contains("instagram.com") -> "Instagram" to Icons.Rounded.Public
        normalized.contains("twitter.com") || normalized.contains("x.com") -> "X (Twitter)" to Icons.Rounded.Public
        normalized.contains("facebook.com") -> "Facebook" to Icons.Rounded.Public
        normalized.contains("youtube.com") || normalized.contains("youtu.be") -> "YouTube" to Icons.Rounded.PlayCircleOutline
        normalized.contains("wikipedia.org") -> "Wikipedia" to Icons.Rounded.Language
        normalized.contains("open.spotify.com") -> "Spotify" to Icons.Rounded.PlayCircleOutline
        else -> (fallbackLabel?.takeIf { it.length in 2..28 } ?: "Website") to Icons.Rounded.Language
      }
    result.add(ArtistSocialLink(label = label, url = url, icon = icon))
  }

  runUrls.forEach { (text, url) -> addUrl(url, text) }

  if (!description.isNullOrBlank()) {
    Regex("""https?://[^\s)\]>]+""").findAll(description).forEach { match ->
      addUrl(match.value)
    }
  }

  if (!artistShareLink.isNullOrBlank()) {
    addUrl(artistShareLink, "YouTube Music")
  }
  if (!wikipediaUrl.isNullOrBlank()) {
    addUrl(wikipediaUrl, "Wikipedia")
  }

  return result.distinctBy { it.label.lowercase() }.take(8)
}

@Composable
fun ArtistAboutFullScreenDialog(
  artistName: String,
  artistThumbnail: String?,
  monthlyListenerRaw: String?,
  subscriberCountRaw: String?,
  bioText: String?,
  releaseCount: Int,
  earliestReleaseYear: Int?,
  socialLinks: List<ArtistSocialLink>,
  origin: String? = null,
  activeSinceYear: Int? = null,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val isNothing = MaterialTheme.isNothingTheme
  val nothingTokens = MaterialTheme.nothing
  val bgColor = if (isNothing) nothingTokens.canvas else echo.music.iad1tya.ui.theme.CadenceTokens.canvas.let {
    if (MaterialTheme.colorScheme.background == Color.White) MaterialTheme.colorScheme.background else it
  }
  val cardColor =
    if (isNothing) nothingTokens.surface1
    else MaterialTheme.colorScheme.surfaceContainerLow
  val textPrimary = if (isNothing) nothingTokens.textPrimary else MaterialTheme.colorScheme.onSurface
  val textSecondary =
    if (isNothing) nothingTokens.textSecondary else MaterialTheme.colorScheme.onSurfaceVariant
  val accentGreen = MaterialTheme.colorScheme.primary

  val normalizedListeners = ListenerFormatUtils.normalizeCount(monthlyListenerRaw)
  val normalizedSubscribers = ListenerFormatUtils.formatSubscribers(subscriberCountRaw)
  val bottomInset = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().background(bgColor),
    ) {
      // Top Bar
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier.fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 8.dp),
      ) {
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            tint = textPrimary,
          )
        }
        Spacer(Modifier.width(8.dp))
        Text(
          text = artistName,
          color = textPrimary,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
      }

      // Scrollable Content
      Column(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = bottomInset + 32.dp),
      ) {
        // Large bold listener count (Spotify style)
        if (normalizedListeners != null) {
          Text(
            text = normalizedListeners,
            color = textPrimary,
            fontSize = 36.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.8).sp,
          )
          Text(
            text = "monthly listeners",
            color = textSecondary,
            fontSize = 14.sp,
            modifier = Modifier.padding(top = 2.dp),
          )
          Spacer(Modifier.height(24.dp))
        } else if (normalizedSubscribers != null) {
          Text(
            text = normalizedSubscribers,
            color = textPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
          )
          Spacer(Modifier.height(20.dp))
        }

        // Full Artist Biography
        if (!bioText.isNullOrBlank()) {
          Text(
            text = bioText,
            color = textPrimary.copy(alpha = 0.92f),
            fontSize = 15.sp,
            lineHeight = 23.sp,
          )
          Spacer(Modifier.height(20.dp))
        }

        // Posted by <Artist>
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(vertical = 4.dp),
        ) {
          if (!artistThumbnail.isNullOrBlank()) {
            AsyncImage(
              model = artistThumbnail,
              contentDescription = artistName,
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(34.dp).clip(CircleShape),
            )
            Spacer(Modifier.width(12.dp))
          }
          Text(
            text = "Posted by $artistName",
            color = textPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
          )
        }

        Spacer(Modifier.height(24.dp))

        // Artist details Beta card (Spotify style)
        Surface(
          color = cardColor,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = "Artist details",
                color = textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
              )
              Spacer(Modifier.width(10.dp))
              Surface(
                color = accentGreen,
                shape = RoundedCornerShape(6.dp),
              ) {
                Text(
                  text = "Beta",
                  color = Color.Black,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }

            // Verification row
            Row(verticalAlignment = Alignment.Top) {
              Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = null,
                tint = CadenceTokens.accent,
                modifier = Modifier.size(18.dp).padding(top = 2.dp),
              )
              Spacer(Modifier.width(12.dp))
              Text(
                text =
                  "This artist has an active fanbase and meets profile authenticity criteria.",
                color = textSecondary,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
              )
            }

            // Discography summary row (real data!)
            if (releaseCount > 0 || earliestReleaseYear != null) {
              val discographyText =
                buildString {
                  if (earliestReleaseYear != null) {
                    append("Has released music since $earliestReleaseYear")
                    if (releaseCount > 0) append(", with $releaseCount albums, EPs, or singles available.")
                    else append(".")
                  } else {
                    append("Features $releaseCount albums, EPs, or singles in the catalog.")
                  }
                }
              Row(verticalAlignment = Alignment.Top) {
                Icon(
                  imageVector = Icons.Rounded.Album,
                  contentDescription = null,
                  tint = textSecondary,
                  modifier = Modifier.size(18.dp).padding(top = 2.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                  text = discographyText,
                  color = textSecondary,
                  fontSize = 13.5.sp,
                  lineHeight = 19.sp,
                )
              }
            }

            // Origin / active-since row from verified Wikidata entity (hidden when unavailable)
            if (!origin.isNullOrBlank() || activeSinceYear != null) {
              val factText =
                buildString {
                  if (!origin.isNullOrBlank()) append("From $origin")
                  if (activeSinceYear != null) {
                    if (isNotEmpty()) append(" • ")
                    append("Since $activeSinceYear")
                  }
                }
              Row(verticalAlignment = Alignment.Top) {
                Icon(
                  imageVector = Icons.Rounded.Public,
                  contentDescription = null,
                  tint = textSecondary,
                  modifier = Modifier.size(18.dp).padding(top = 2.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                  text = factText,
                  color = textSecondary,
                  fontSize = 13.5.sp,
                  lineHeight = 19.sp,
                )
              }
            }

            // Subscribers / community row
            if (normalizedSubscribers != null) {
              Row(verticalAlignment = Alignment.Top) {
                Icon(
                  imageVector = Icons.Rounded.Group,
                  contentDescription = null,
                  tint = textSecondary,
                  modifier = Modifier.size(18.dp).padding(top = 2.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                  text = "Followed by $normalizedSubscribers across YouTube Music.",
                  color = textSecondary,
                  fontSize = 13.5.sp,
                  lineHeight = 19.sp,
                )
              }
            }
          }
        }

        // Connected Social Links
        if (socialLinks.isNotEmpty()) {
          Spacer(Modifier.height(22.dp))
          socialLinks.forEach { link ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .clickable {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                    }
                  }
                  .padding(vertical = 14.dp, horizontal = 4.dp),
            ) {
              Icon(
                imageVector = link.icon,
                contentDescription = null,
                tint = textPrimary,
                modifier = Modifier.size(22.dp),
              )
              Spacer(Modifier.width(14.dp))
              Text(
                text = link.label,
                color = textPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
              )
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = textSecondary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}
