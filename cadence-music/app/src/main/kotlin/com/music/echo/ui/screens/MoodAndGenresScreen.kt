package echo.music.iad1tya.ui.screens

import android.content.res.Configuration.ORIENTATION_LANDSCAPE
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import echo.music.iad1tya.LocalPlayerAwareWindowInsets
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.component.IconButton
import echo.music.iad1tya.ui.component.NavigationTitle
import echo.music.iad1tya.ui.component.shimmer.ListItemPlaceHolder
import echo.music.iad1tya.ui.utils.backToMain
import echo.music.iad1tya.viewmodels.MoodAndGenresViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodAndGenresScreen(
  navController: NavController,
  scrollBehavior: TopAppBarScrollBehavior,
  viewModel: MoodAndGenresViewModel = hiltViewModel(),
) {
  val paneW = echo.music.iad1tya.ui.adaptive.LocalCadencePaneWidthDp.current
  val itemsPerRow =
    when {
      paneW >= 1000.dp -> 5
      paneW >= 780.dp -> 4
      paneW >= 560.dp -> 3
      else -> 2
    }

  val moodAndGenresList by viewModel.moodAndGenres.collectAsStateWithLifecycle()
  val titleText = stringResource(R.string.mood_and_genres)
  val accentColor =
    androidx.compose.runtime.remember(titleText) {
      echo.music.iad1tya.ui.screens.discovery.resolveDiscoveryAccent("#7C3AED", titleText)
    }
  val listState = androidx.compose.foundation.lazy.rememberLazyListState()
  val collapsed by
    androidx.compose.runtime.remember {
      androidx.compose.runtime.derivedStateOf {
        listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 90
      }
    }
  val bottomInset = LocalPlayerAwareWindowInsets.current.asPaddingValues().calculateBottomPadding()

  Box(modifier = Modifier.fillMaxSize()) {
    echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryBackdrop(accentColor = accentColor)
    LazyColumn(
      state = listState,
      contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = bottomInset + 24.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      item(key = "mood_hero") {
        echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryHeroHeader(
          title = titleText,
          accentColor = accentColor,
        )
      }

      if (moodAndGenresList == null) {
        item(key = "mood_and_genres_shimmer") {
          echo.music.iad1tya.ui.component.CadenceMoodGridShimmer(
            rows = 6,
            modifier = Modifier.animateItem(),
          )
        }
      }

      moodAndGenresList?.forEachIndexed { index, moodAndGenres ->
        item(key = "mood_and_genres_section_$index") {
          Column(
            modifier = Modifier.animateItem().padding(horizontal = 10.dp),
          ) {
            NavigationTitle(
              title = moodAndGenres.title,
            )
            moodAndGenres.items.chunked(itemsPerRow).forEach { row ->
              Row {
                row.forEach {
                  MoodAndGenresButton(
                    title = it.title,
                    onClick = {
                      navController.navigate(
                        "youtube_browse/${it.endpoint.browseId}?params=${it.endpoint.params}",
                      )
                    },
                    modifier = Modifier.weight(1f).padding(6.dp),
                  )
                }

                repeat(itemsPerRow - row.size) { Spacer(Modifier.weight(1f)) }
              }
            }
          }
        }
      }
    }

    val onShare =
      echo.music.iad1tya.ui.screens.discovery.rememberDiscoveryShareAction(
        title = titleText,
        thumbnailUrl = null,
      )
    echo.music.iad1tya.ui.screens.discovery.CadenceDiscoveryTopBar(
      title = titleText,
      accentColor = accentColor,
      collapsed = collapsed,
      onBack = { navController.navigateUp() },
      onShare = onShare,
    )
  }
}

@Composable
fun MoodAndGenresButton(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cardAccent =
    androidx.compose.runtime.remember(title) {
      echo.music.iad1tya.ui.screens.discovery.resolveDiscoveryAccent(null, title)
    }
  Box(
    contentAlignment = Alignment.CenterStart,
    modifier =
      modifier
        .height(MoodAndGenresButtonHeight)
        .clip(RoundedCornerShape(10.dp))
        .background(
          androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(cardAccent.copy(alpha = 0.90f), cardAccent.copy(alpha = 0.62f)),
          ),
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 14.dp),
  ) {
    Text(
      text = title,
      color = androidx.compose.ui.graphics.Color.White,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

val MoodAndGenresButtonHeight = 64.dp
