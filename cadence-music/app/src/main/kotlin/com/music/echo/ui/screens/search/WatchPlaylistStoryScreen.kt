package echo.music.iad1tya.ui.screens.search

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import echo.music.iad1tya.LocalDatabase
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.models.toMediaMetadata
import echo.music.iad1tya.playback.queues.YouTubeQueue
import echo.music.iad1tya.ui.theme.CadenceTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen swipeable vertical story viewer for "Playlists you can watch".
 *
 * Lets users swipe through real tracks from a playlist, open the full playlist, share, like/save
 * individual tracks, and tap any track card to play it immediately inside Cadence.
 */
@Composable
fun WatchPlaylistStoryScreen(
  navController: NavController,
  playlistId: String,
  initialTitle: String = "",
  initialCoverUrl: String? = null,
) {
  val context = LocalContext.current
  val scope = androidx.compose.runtime.rememberCoroutineScope()
  val playerConnection = LocalPlayerConnection.current
  val database = LocalDatabase.current

  var isLoading by remember(playlistId) { mutableStateOf(true) }
  var playlistTitle by remember(playlistId) { mutableStateOf(initialTitle) }
  var authorName by remember(playlistId) { mutableStateOf<String?>(null) }
  var coverUrl by remember(playlistId) { mutableStateOf(initialCoverUrl) }
  var songs by remember(playlistId) { mutableStateOf<List<SongItem>>(emptyList()) }
  var errorMsg by remember(playlistId) { mutableStateOf<String?>(null) }

  LaunchedEffect(playlistId) {
    isLoading = true
    errorMsg = null
    val res = withContext(Dispatchers.IO) { YouTube.playlist(playlistId) }
    res
      .onSuccess { page ->
        if (page.playlist.title.isNotBlank()) playlistTitle = page.playlist.title
        authorName = page.playlist.author?.name
        coverUrl = page.playlist.thumbnail ?: coverUrl
        songs = page.songs.distinctBy { it.id }
      }
      .onFailure { err ->
        errorMsg = err.message ?: "Couldn't load playlist"
      }
    isLoading = false
  }

  val likedIds by
    database.likedSongsByRowIdAsc()
      .collectAsStateWithLifecycle(initialValue = emptyList())
  val likedIdSet = remember(likedIds) { likedIds.mapTo(HashSet()) { it.song.id } }

  val onOpenPlaylist: () -> Unit = {
    navController.navigate("online_playlist/${Uri.encode(playlistId)}") {
      launchSingleTop = true
    }
  }

  val onShare: () -> Unit = {
    val text =
      buildString {
        append(playlistTitle.ifBlank { "Playlist" })
        append("\nhttps://music.youtube.com/playlist?list=$playlistId")
      }
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, playlistTitle)
        putExtra(Intent.EXTRA_TEXT, text)
      }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share playlist")) }
  }

  Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
    when {
      isLoading -> {
        val allowLiveBlur = echo.music.iad1tya.ui.theme.LocalMotionBudget.current.allowLiveBlur
        if (!coverUrl.isNullOrBlank()) {
          val ctx = androidx.compose.ui.platform.LocalContext.current
          val loadingBackdropModel =
            remember(coverUrl, allowLiveBlur) {
              coil3.request.ImageRequest.Builder(ctx)
                .data(coverUrl)
                .size(if (allowLiveBlur) 96 else 256)
                .build()
            }
          AsyncImage(
            model = loadingBackdropModel,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
              Modifier.fillMaxSize().then(if (allowLiveBlur) Modifier.blur(24.dp) else Modifier),
          )
        }
        Box(
          modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = CadenceTokens.positive)
        }
      }
      songs.isEmpty() -> {
        Column(
          modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Text(
            text = errorMsg ?: "No playable tracks found in this playlist.",
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
          )
          Spacer(Modifier.height(16.dp))
          Button(
            onClick = onOpenPlaylist,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = CadenceTokens.positive, contentColor = Color.Black),
          ) {
            Text("Open playlist", fontWeight = FontWeight.SemiBold)
          }
        }
      }
      else -> {
        val pagerState = rememberPagerState(pageCount = { songs.size })
        VerticalPager(
          state = pagerState,
          modifier = Modifier.fillMaxSize(),
        ) { pageIdx ->
          val song = songs[pageIdx]
          val artistText = song.artists.joinToString(", ") { it.name }.ifBlank { authorName.orEmpty() }
          val isLiked = song.id in likedIdSet
          val tagLabel =
            playlistTitle
              .lowercase()
              .replace(Regex("[^a-z0-9 ]"), "")
              .trim()
              .take(24)

          val storyLayout = echo.music.iad1tya.ui.adaptive.LocalCadenceWindowLayout.current
          Box(modifier = Modifier.fillMaxSize()) {
            // Crisp hero artwork frame — centered portrait card on wide tablets/landscape
            AsyncImage(
              model = song.thumbnail ?: coverUrl,
              contentDescription = song.title,
              contentScale = ContentScale.Crop,
              modifier =
                if (storyLayout.isCompactPhone) Modifier.fillMaxSize()
                else Modifier.fillMaxSize().graphicsLayer { alpha = 0.24f },
            )
            if (!storyLayout.isCompactPhone) {
              AsyncImage(
                model = song.thumbnail ?: coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                  Modifier.align(Alignment.Center)
                    .fillMaxHeight(0.92f)
                    .widthIn(max = 440.dp)
                    .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                    .clip(RoundedCornerShape(20.dp)),
              )
            }
            // Top & bottom contrast scrims
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      0.0f to Color.Black.copy(alpha = 0.62f),
                      0.24f to Color.Transparent,
                      0.56f to Color.Black.copy(alpha = 0.25f),
                      0.82f to Color.Black.copy(alpha = 0.82f),
                      1.0f to Color.Black.copy(alpha = 0.94f),
                    ),
                  ),
            )

            // Bottom overlay: playlist info, hashtags, and playable track card
            Column(
              modifier =
                Modifier.align(Alignment.BottomStart)
                  .fillMaxWidth()
                  .navigationBarsPadding()
                  .padding(horizontal = 16.dp, vertical = 20.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                AsyncImage(
                  model = coverUrl ?: song.thumbnail,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier =
                    Modifier.size(38.dp)
                      .clip(CircleShape)
                      .clickable(onClick = onOpenPlaylist),
                )
                Column(modifier = Modifier.weight(1f).clickable(onClick = onOpenPlaylist)) {
                  Text(
                    text = playlistTitle.ifBlank { artistText },
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${pageIdx + 1} / ${songs.size} tracks${if (!authorName.isNullOrBlank()) " · $authorName" else ""}",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.clip(CircleShape)
                      .border(1.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                      .clickable(onClick = onOpenPlaylist)
                      .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                  Text(
                    text = "Open",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
                IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
                  Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                  )
                }
              }

              // Hashtag metadata row
              val hashtags =
                buildList {
                  if (tagLabel.isNotBlank()) add("#$tagLabel")
                  song.artists.firstOrNull()?.name?.lowercase()?.replace(" ", "")?.take(18)?.let {
                    if (it.isNotBlank()) add("#$it")
                  }
                }
              if (hashtags.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  hashtags.forEach { tag ->
                    Text(
                      text = tag,
                      color = Color.White.copy(alpha = 0.88f),
                      fontSize = 12.5.sp,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }
              }

              // Floating playable track card (tap to play immediately in Cadence)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                    .clickable {
                      playerConnection?.playQueue(
                        YouTubeQueue(
                          endpoint = WatchEndpoint(videoId = song.id, playlistId = playlistId),
                          preloadItem = song.toMediaMetadata(),
                        ),
                      )
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                AsyncImage(
                  model = song.thumbnail ?: coverUrl,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = song.title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = artistText,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                IconButton(
                  onClick = {
                    val meta = song.toMediaMetadata()
                    scope.launch(Dispatchers.IO) {
                      val existing = database.song(song.id).firstOrNull()
                      database.query {
                        if (existing == null) {
                          insert(meta) { it.toggleLike() }
                        } else {
                          update(existing.song.toggleLike())
                        }
                      }
                    }
                  },
                  modifier = Modifier.size(36.dp),
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                      Modifier.size(28.dp)
                        .clip(CircleShape)
                        .border(
                          1.5.dp,
                          if (isLiked) CadenceTokens.positive else Color.White,
                          CircleShape,
                        ),
                  ) {
                    Icon(
                      imageVector = if (isLiked) Icons.Rounded.Check else Icons.Rounded.Add,
                      contentDescription = if (isLiked) "Liked" else "Save track",
                      tint = if (isLiked) CadenceTokens.positive else Color.White,
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
                Spacer(Modifier.width(2.dp))
                Box(
                  contentAlignment = Alignment.Center,
                  modifier =
                    Modifier.size(36.dp)
                      .clip(CircleShape)
                      .background(CadenceTokens.positive),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play ${song.title}",
                    tint = Color.Black,
                    modifier = Modifier.size(22.dp),
                  )
                }
              }
            }

            // Story progress bars along top edge
            Row(
              horizontalArrangement = Arrangement.spacedBy(3.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .statusBarsPadding()
                  .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
              val barCount = minOf(songs.size, 8)
              val activeBar = ((pageIdx.toFloat() / songs.size.coerceAtLeast(1)) * barCount).toInt().coerceIn(0, barCount - 1)
              for (b in 0 until barCount) {
                Box(
                  modifier =
                    Modifier.weight(1f)
                      .height(2.5.dp)
                      .clip(CircleShape)
                      .background(
                        if (b <= activeBar) Color.White
                        else Color.White.copy(alpha = 0.28f),
                      ),
                )
              }
            }
          }
        }
      }
    }

    // Persistent top back + hashtag overlay
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier.fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 6.dp, vertical = 14.dp),
    ) {
      IconButton(onClick = { navController.navigateUp() }) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = Color.White,
        )
      }
      if (playlistTitle.isNotBlank()) {
        Text(
          text = "#${playlistTitle.lowercase().replace(" ", "")}",
          color = Color.White,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(start = 4.dp),
        )
      }
    }
  }
}
