package echo.music.iad1tya.ui.screens

import android.app.Activity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.navArgument
import com.music.innertube.pages.PodcastPage
import echo.music.iad1tya.constants.DarkModeKey
import echo.music.iad1tya.constants.IsNothingThemeKey
import echo.music.iad1tya.constants.PureBlackKey
import echo.music.iad1tya.ui.screens.ambient.AmbientModeScreen
import echo.music.iad1tya.ui.screens.artist.ArtistAlbumsScreen
import echo.music.iad1tya.ui.screens.artist.ArtistItemsScreen
import echo.music.iad1tya.ui.screens.artist.ArtistScreen
import echo.music.iad1tya.ui.screens.artist.ArtistSongsScreen
import echo.music.iad1tya.ui.screens.equalizer.EqScreen
import echo.music.iad1tya.ui.screens.equalizer.axion.AxionEqScreen
import echo.music.iad1tya.ui.screens.generate.GenerateScreen
import echo.music.iad1tya.ui.screens.library.LibraryScreen
import echo.music.iad1tya.ui.screens.library.LocalSongScreen
import echo.music.iad1tya.ui.screens.musicflow.MusicFlowScreen
import echo.music.iad1tya.ui.screens.playlist.AutoPlaylistScreen
import echo.music.iad1tya.ui.screens.playlist.BottomPlaylistScreen
import echo.music.iad1tya.ui.screens.playlist.CachePlaylistScreen
import echo.music.iad1tya.ui.screens.playlist.LocalPlaylistScreen
import echo.music.iad1tya.ui.screens.playlist.OnlinePlaylistScreen
import echo.music.iad1tya.ui.screens.playlist.SpotifyPlaylistDetailScreen
import echo.music.iad1tya.ui.screens.playlist.TopPlaylistScreen
import echo.music.iad1tya.ui.screens.search.OnlineSearchResult
import echo.music.iad1tya.ui.screens.search.SearchScreen
import echo.music.iad1tya.ui.screens.settings.AboutScreen
import echo.music.iad1tya.ui.screens.settings.AccountSettingsScreen
import echo.music.iad1tya.ui.screens.settings.AiSettings
import echo.music.iad1tya.ui.screens.settings.BackupAndRestore
import echo.music.iad1tya.ui.screens.settings.BlockedArtistsScreen
import echo.music.iad1tya.ui.screens.settings.DarkMode
import echo.music.iad1tya.ui.screens.settings.DislikedSongsScreen
import echo.music.iad1tya.ui.screens.settings.MusicFlowSettings
import echo.music.iad1tya.ui.screens.settings.PlayerSettings
import echo.music.iad1tya.ui.screens.settings.SettingsScreen
import echo.music.iad1tya.ui.screens.settings.StorageSettings
import echo.music.iad1tya.ui.screens.settings.ThemeScreen
import echo.music.iad1tya.ui.screens.settings.UpdateSettings
import echo.music.iad1tya.ui.screens.settings.UptimeScreen
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
interface SpotifyAuthEntryPoint {
  fun spotifyImportRepository(): echo.music.iad1tya.spotifyimport.SpotifyImportRepository
}

@OptIn(ExperimentalMaterial3Api::class)
fun NavGraphBuilder.navigationBuilder(
  navController: NavHostController,
  scrollBehavior: TopAppBarScrollBehavior,
  activity: Activity,
  snackbarHostState: SnackbarHostState,
) {
  composable(Screens.Home.route) {
    HomeScreen(navController = navController, snackbarHostState = snackbarHostState)
  }

  composable(Screens.Podcast.route) {
    echo.music.iad1tya.ui.screens.podcast.PodcastsScreen(navController = navController)
  }

  composable(Screens.Search.route) {
    val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = true)
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val isNothingTheme by rememberPreference(IsNothingThemeKey, defaultValue = false)
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val useDarkTheme =
      remember(darkTheme, isSystemInDarkTheme) {
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
      }
    val pureBlack =
      remember(pureBlackEnabled, useDarkTheme, isNothingTheme) {
        !isNothingTheme && pureBlackEnabled && useDarkTheme
      }
    SearchScreen(navController = navController, pureBlack = pureBlack)
  }

  composable(Screens.Library.route) { LibraryScreen(navController) }

  composable(Screens.ListenTogether.route) {
    ListenTogetherScreen(navController, showTopBar = false)
  }

  composable(route = "listen_together_from_topbar") {
    ListenTogetherScreen(navController, showTopBar = true)
  }

  composable("listen_together/chat") { CommentTogetherScreen(navController) }

  composable(route = "history") { HistoryScreen(navController) }

  composable("ambient_mode") { AmbientModeScreen(navController) }

  composable("music_flow") { MusicFlowScreen(navController) }

  composable("your_episodes") {
    echo.music.iad1tya.ui.screens.podcast.YourEpisodesScreen(navController)
  }

  composable(
    route = "podcast_channel/{channelId}",
    arguments = listOf(navArgument("channelId") { type = NavType.StringType }),
  ) { backStackEntry ->
    val chId = backStackEntry.arguments?.getString("channelId").orEmpty()
    echo.music.iad1tya.ui.screens.podcast.PodcastChannelScreen(
      navController = navController,
      channelId = android.net.Uri.decode(chId),
    )
  }

  composable(
    route = "podcast_video",
    enterTransition = { echo.music.iad1tya.ui.theme.CadenceMotion.modalSlideEnter() },
    exitTransition = { androidx.compose.animation.ExitTransition.None },
    popEnterTransition = { echo.music.iad1tya.ui.theme.CadenceMotion.modalPopEnter() },
    popExitTransition = { echo.music.iad1tya.ui.theme.CadenceMotion.modalSlideExit() },
  ) {
    echo.music.iad1tya.ui.screens.podcast.PodcastVideoScreen(navController)
  }

  composable(
    route = "choose_podcasts",
    enterTransition = { echo.music.iad1tya.ui.theme.CadenceMotion.modalSlideEnter() },
    exitTransition = { androidx.compose.animation.ExitTransition.None },
    popEnterTransition = { echo.music.iad1tya.ui.theme.CadenceMotion.modalPopEnter() },
    popExitTransition = { echo.music.iad1tya.ui.theme.CadenceMotion.modalSlideExit() },
  ) {
    echo.music.iad1tya.ui.screens.podcast.ChoosePodcastsScreen(navController)
  }

  composable(
    route = "manage_following",
    enterTransition = { echo.music.iad1tya.ui.theme.CadenceMotion.modalSlideEnter() },
    exitTransition = { androidx.compose.animation.ExitTransition.None },
    popEnterTransition = { echo.music.iad1tya.ui.theme.CadenceMotion.modalPopEnter() },
    popExitTransition = { echo.music.iad1tya.ui.theme.CadenceMotion.modalSlideExit() },
  ) {
    echo.music.iad1tya.ui.screens.podcast.ManageFollowingScreen(navController)
  }

  composable("local_songs") { LocalSongScreen(navController) }
  composable(
    route = "downloaded_hub?filter={filter}",
    arguments =
      listOf(
        navArgument("filter") {
          type = NavType.StringType
          nullable = true
          defaultValue = null
        },
      ),
  ) { backStackEntry ->
    StandaloneDownloadedHubScreen(
      navController = navController,
      initialFilter = backStackEntry.arguments?.getString("filter"),
    )
  }
  composable("downloaded_hub") {
    StandaloneDownloadedHubScreen(navController = navController)
  }

  composable(route = "stats") { StatsScreen(navController) }

  composable(route = "stats/top_artists") { backStackEntry ->
    val parentEntry = remember(backStackEntry) {
      try {
        navController.getBackStackEntry("stats")
      } catch (_: IllegalArgumentException) {
        backStackEntry
      }
    }
    val sharedStatsViewModel: echo.music.iad1tya.viewmodels.StatsViewModel =
      androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(parentEntry)
    TopArtistsDetailScreen(navController, sharedStatsViewModel)
  }

  composable(route = "stats/top_songs") { backStackEntry ->
    val parentEntry = remember(backStackEntry) {
      try {
        navController.getBackStackEntry("stats")
      } catch (_: IllegalArgumentException) {
        backStackEntry
      }
    }
    val sharedStatsViewModel: echo.music.iad1tya.viewmodels.StatsViewModel =
      androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel(parentEntry)
    TopSongsDetailScreen(navController, sharedStatsViewModel)
  }

  composable("mood_and_genres") { MoodAndGenresScreen(navController, scrollBehavior) }

  composable("account") { AccountScreen(navController, scrollBehavior) }

  composable("new_release") { NewReleaseScreen(navController, scrollBehavior) }

  composable("charts_screen") { ChartsScreen(navController) }

  composable(
    route = "browse/{browseId}",
    arguments = listOf(navArgument("browseId") { type = NavType.StringType }),
  ) {
    BrowseScreen(navController, scrollBehavior, it.arguments?.getString("browseId"))
  }

  composable(
    route = "search/{query}?mode={mode}",
    arguments =
      listOf(
        navArgument("query") { type = NavType.StringType },
        navArgument("mode") {
          type = NavType.StringType
          defaultValue = "music"
        },
      ),
  ) { backStackEntry ->
    val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = true)
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val isNothingTheme by rememberPreference(IsNothingThemeKey, defaultValue = false)
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val useDarkTheme =
      remember(darkTheme, isSystemInDarkTheme) {
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
      }
    val pureBlack =
      remember(pureBlackEnabled, useDarkTheme, isNothingTheme) {
        !isNothingTheme && pureBlackEnabled && useDarkTheme
      }
    val rawQuery = backStackEntry.arguments?.getString("query").orEmpty()
    val isPodcastMode = backStackEntry.arguments?.getString("mode") == "podcast"
    SearchScreen(
      navController = navController,
      pureBlack = pureBlack,
      initialQuery = rawQuery,
      initialTab =
        if (isPodcastMode) echo.music.iad1tya.viewmodels.UnifiedSearchTab.PODCASTS
        else echo.music.iad1tya.viewmodels.UnifiedSearchTab.ALL,
    )
  }

  composable(
    route = "album/{albumId}",
    arguments = listOf(navArgument("albumId") { type = NavType.StringType }),
  ) {
    AlbumScreen(navController, scrollBehavior)
  }

  composable(
    route = "artist/{artistId}",
    arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
  ) { backStackEntry ->
    // A podcast episode's "artist" is its show (an MPSP browse id), which is a playlist.
    val artistId = backStackEntry.arguments?.getString("artistId")
    if (PodcastPage.isShowBrowseId(artistId)) {
      LaunchedEffect(artistId) {
        val stripped = PodcastPage.showId(artistId!!)
        val linkedUc = echo.music.iad1tya.podcast.ShowChannelLinkStore.linkedChannelFor(stripped)
        val target =
          echo.music.iad1tya.podcast.PodcastIdNormalizer.resolveSafeRoute(
            rawId = stripped,
            linkedChannelId = linkedUc,
            encode = { android.net.Uri.encode(it) },
          ) ?: "online_playlist/$stripped"
        navController.navigate(target) {
          popUpTo(backStackEntry.destination.id) { inclusive = true }
        }
      }
    } else {
      ArtistScreen(navController, scrollBehavior)
    }
  }

  composable(
    route = "artist/{artistId}/songs",
    arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
  ) {
    ArtistSongsScreen(navController, scrollBehavior)
  }

  composable(
    route = "artist/{artistId}/albums",
    arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
  ) {
    ArtistAlbumsScreen(navController, scrollBehavior)
  }

  composable(
    route = "artist/{artistId}/items?browseId={browseId}&params={params}",
    arguments =
      listOf(
        navArgument("artistId") { type = NavType.StringType },
        navArgument("browseId") {
          type = NavType.StringType
          nullable = true
        },
        navArgument("params") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) {
    ArtistItemsScreen(navController, scrollBehavior)
  }

  composable(
    route = "online_playlist/{playlistId}",
    arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
  ) {
    OnlinePlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "spotify_playlist/{playlistId}?title={title}&cover={cover}",
    arguments =
      listOf(
        navArgument("playlistId") { type = NavType.StringType },
        navArgument("title") {
          type = NavType.StringType
          defaultValue = "Playlist"
        },
        navArgument("cover") {
          type = NavType.StringType
          defaultValue = ""
        },
      ),
  ) { backStackEntry ->
    val playlistId = backStackEntry.arguments?.getString("playlistId") ?: return@composable
    val title = backStackEntry.arguments?.getString("title") ?: "Playlist"
    val cover = backStackEntry.arguments?.getString("cover") ?: ""
    SpotifyPlaylistDetailScreen(
      navController = navController,
      scrollBehavior = scrollBehavior,
      playlistId = playlistId,
      playlistTitle = title,
      playlistCover = cover,
    )
  }

  composable(
    route = "spotify_home_section/{sectionKey}",
    arguments =
      listOf(
        navArgument("sectionKey") { type = NavType.StringType },
      ),
  ) { backStackEntry ->
    val sectionKey =
      android.net.Uri.decode(backStackEntry.arguments?.getString("sectionKey") ?: return@composable)
    SpotifyHomeSectionScreen(
      navController = navController,
      sectionKey = sectionKey,
    )
  }

  composable(
    route = "spotify_mood/{mood}?uri={uri}&color={color}&image={image}",
    arguments =
      listOf(
        navArgument("mood") { type = NavType.StringType },
        navArgument("uri") {
          type = NavType.StringType
          defaultValue = ""
        },
        navArgument("color") {
          type = NavType.StringType
          defaultValue = ""
        },
        navArgument("image") {
          type = NavType.StringType
          defaultValue = ""
        },
      ),
  ) { backStackEntry ->
    val mood =
      android.net.Uri.decode(backStackEntry.arguments?.getString("mood") ?: return@composable)
    val uri =
      android.net.Uri.decode(backStackEntry.arguments?.getString("uri").orEmpty())
        .takeIf { it.isNotBlank() }
    val colorHex =
      android.net.Uri.decode(backStackEntry.arguments?.getString("color").orEmpty())
        .takeIf { it.isNotBlank() }
    val imageUrl =
      android.net.Uri.decode(backStackEntry.arguments?.getString("image").orEmpty())
        .takeIf { it.isNotBlank() }
    SpotifyMoodScreen(
      navController = navController,
      mood = mood,
      uri = uri,
      initialColorHex = colorHex,
      initialImageUrl = imageUrl,
    )
  }

  composable(
    route = "watch_playlist/{playlistId}?title={title}&cover={cover}",
    arguments =
      listOf(
        navArgument("playlistId") { type = NavType.StringType },
        navArgument("title") {
          type = NavType.StringType
          defaultValue = ""
        },
        navArgument("cover") {
          type = NavType.StringType
          defaultValue = ""
        },
      ),
  ) { backStackEntry ->
    val playlistId =
      android.net.Uri.decode(backStackEntry.arguments?.getString("playlistId") ?: return@composable)
    val title =
      android.net.Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())
    val cover =
      android.net.Uri.decode(backStackEntry.arguments?.getString("cover").orEmpty())
        .takeIf { it.isNotBlank() }
    echo.music.iad1tya.ui.screens.search.WatchPlaylistStoryScreen(
      navController = navController,
      playlistId = playlistId,
      initialTitle = title,
      initialCoverUrl = cover,
    )
  }

  composable(
    route = "spotify_browse_section/{sectionId}",
    arguments =
      listOf(
        navArgument("sectionId") { type = NavType.StringType },
      ),
  ) { backStackEntry ->
    val sectionId =
      android.net.Uri.decode(backStackEntry.arguments?.getString("sectionId") ?: return@composable)
    echo.music.iad1tya.ui.screens.search.SpotifyBrowseSectionScreen(
      navController = navController,
      sectionId = sectionId,
    )
  }

  composable(
    route = "spotify_album/{albumId}?title={title}&cover={cover}",
    arguments =
      listOf(
        navArgument("albumId") { type = NavType.StringType },
        navArgument("title") {
          type = NavType.StringType
          defaultValue = "Album"
        },
        navArgument("cover") {
          type = NavType.StringType
          defaultValue = ""
        },
      ),
  ) { backStackEntry ->
    val albumId = backStackEntry.arguments?.getString("albumId") ?: return@composable
    val title = backStackEntry.arguments?.getString("title") ?: "Album"
    val cover = backStackEntry.arguments?.getString("cover") ?: ""
    SpotifyAlbumScreen(
      navController = navController,
      albumId = albumId,
      initialTitle = title,
      initialCover = cover,
    )
  }

  composable(
    route = "local_playlist/{playlistId}",
    arguments = listOf(navArgument("playlistId") { type = NavType.StringType }),
  ) {
    LocalPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "auto_playlist/{playlist}",
    arguments = listOf(navArgument("playlist") { type = NavType.StringType }),
  ) {
    AutoPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "cache_playlist/{playlist}",
    arguments = listOf(navArgument("playlist") { type = NavType.StringType }),
  ) {
    CachePlaylistScreen(navController, scrollBehavior)
  }

  composable(route = "offline_backup") {
    echo.music.iad1tya.ui.screens.playlist.OfflineBackupScreen(navController = navController)
  }

  composable(
    route = "artist/{artistId}/offline",
    arguments = listOf(navArgument("artistId") { type = NavType.StringType }),
  ) { backStackEntry ->
    val artistId = backStackEntry.arguments?.getString("artistId")
    echo.music.iad1tya.ui.screens.playlist.OfflineBackupScreen(
      navController = navController,
      artistIdFilter = artistId,
    )
  }

  composable(
    route = "top_playlist/{top}",
    arguments = listOf(navArgument("top") { type = NavType.StringType }),
  ) {
    TopPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "bottom_playlist/{bottom}",
    arguments = listOf(navArgument("bottom") { type = NavType.StringType }),
  ) {
    BottomPlaylistScreen(navController, scrollBehavior)
  }

  composable(
    route = "youtube_browse/{browseId}?params={params}",
    arguments =
      listOf(
        navArgument("browseId") {
          type = NavType.StringType
          nullable = true
        },
        navArgument("params") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) {
    YouTubeBrowseScreen(navController)
  }

  composable("settings") { SettingsScreen(navController, scrollBehavior) }
  composable("settings/media_quality") {
    echo.music.iad1tya.ui.screens.settings.MediaQualitySettings(navController)
  }
  composable("blocked_artists") { BlockedArtistsScreen(navController) }
  composable("disliked_songs") { DislikedSongsScreen(navController) }

  composable(
    route = "settings/update?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    UpdateSettings(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  // EchoConnect (LAN HTTP server) route retired for security (zero LAN auth).
  composable(route = "settings/echo_connect") {
    LaunchedEffect(Unit) { navController.navigate("settings") { popUpTo("settings/echo_connect") { inclusive = true } } }
  }

  composable(
    route = "settings/audio_lab",
  ) {
    com.music.echo.ui.screens.settings.AudioLabScreen(navController, scrollBehavior)
  }

  composable(
    route = "settings/account?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    AccountSettingsScreen(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(
    route = "settings/integrations?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    AccountSettingsScreen(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey") ?: "Integrations",
    )
  }

  composable("settings/troubleshoot") {
    echo.music.iad1tya.ui.screens.settings.TroubleshootScreen(navController, scrollBehavior)
  }

  composable(
    route = "settings/appearance?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    echo.music.iad1tya.ui.screens.settings.DisplayAndLyricsSettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(
    route = "settings/appearance/section/{section}?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("section") { type = NavType.StringType },
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    echo.music.iad1tya.ui.screens.settings.DisplayAndLyricsSettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable("settings/appearance/theme") { ThemeScreen(navController) }
  composable("settings/widget") {
    echo.music.iad1tya.ui.screens.settings.WidgetSettingsScreen(navController)
  }
  composable(
    route = "settings/music_flow?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    MusicFlowSettings(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }
  composable(
    route = "settings/appearance/haptics?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    echo.music.iad1tya.ui.screens.settings.HapticsSettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      activity = activity,
      snackbarHostState = snackbarHostState,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable("settings/listening_summary") {
    com.music.echo.ui.screens.ListeningSummaryScreen(navController)
  }

  composable(
    route = "detailed_listening_history/{startTimestamp}",
    arguments = listOf(navArgument("startTimestamp") { type = NavType.StringType }),
  ) {
    echo.music.iad1tya.ui.screens.DetailedListeningHistoryScreen(navController)
  }

  composable(
    route = "settings/content?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    echo.music.iad1tya.ui.screens.settings.ContentAndPrivacySettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable("uptime") { UptimeScreen(navController, scrollBehavior) }

  composable(
    route = "settings/ai?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    AiSettings(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(
    route = "settings/player?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    PlayerSettings(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  // Redirect retired transitions route to unified Playback & audio screen
  composable("settings/player/transitions") {
    LaunchedEffect(Unit) {
      navController.navigate("settings/player?highlightKey=Crossfade") {
        popUpTo("settings/player/transitions") { inclusive = true }
      }
    }
  }

  composable(
    route =
      "settings/storage?autoOpenExportPicker={autoOpenExportPicker}&highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("autoOpenExportPicker") {
          type = NavType.BoolType
          defaultValue = false
        },
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    val autoOpenExportPicker = backStackEntry.arguments?.getBoolean("autoOpenExportPicker") ?: false
    StorageSettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      autoOpenExportPicker = autoOpenExportPicker,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable("settings/equalizer") { AxionEqScreen(onBackClick = { navController.navigateUp() }) }

  composable(
    route = "settings/privacy?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    echo.music.iad1tya.ui.screens.settings.ContentAndPrivacySettings(
      navController = navController,
      scrollBehavior = scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(
    route = "settings/backup_restore?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    BackupAndRestore(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  // Redirect retired Advanced hub to Account (Connected apps live inside Account)
  composable(
    route = "settings/advanced?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { _ ->
    LaunchedEffect(Unit) {
      navController.navigate("settings/account") {
        popUpTo("settings/advanced") { inclusive = true }
      }
    }
  }

  composable("settings/extensions") {
    com.music.echo.ui.screens.settings.ExtensionSettingsScreen(
      navController = navController,
      scrollBehavior = scrollBehavior,
    )
  }

  composable("settings/audio_sources") {
    com.music.echo.ui.screens.settings.AudioSourcesHubScreen(
      navController = navController,
      scrollBehavior = scrollBehavior,
    )
  }
  composable("settings/discord") {
    echo.music.iad1tya.ui.screens.settings.DiscordSettings(navController, scrollBehavior)
  }

  composable("settings/lastfm") {
    echo.music.iad1tya.ui.screens.settings.LastFMSettingsScreen(navController)
  }

  composable("settings/discord/experimental") {
    echo.music.iad1tya.ui.screens.settings.DiscordExperimental(navController)
  }

  composable(
    route = "${echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_ROUTE}?mode={mode}",
    arguments =
      listOf(
        navArgument("mode") {
          type = NavType.StringType
          defaultValue = echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_MODE_DUAL
        },
      ),
  ) { backStackEntry ->
    val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = true)
    val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val isNothingTheme by rememberPreference(IsNothingThemeKey, defaultValue = false)
    val isSystemInDarkTheme = isSystemInDarkTheme()
    val useDarkTheme =
      remember(darkTheme, isSystemInDarkTheme) {
        if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
      }
    val pureBlack =
      remember(pureBlackEnabled, useDarkTheme, isNothingTheme) {
        !isNothingTheme && pureBlackEnabled && useDarkTheme
      }
    val mode =
      backStackEntry.arguments?.getString("mode")
        ?: echo.music.iad1tya.ui.screens.auth.CONNECT_ACCOUNTS_MODE_DUAL
    ConnectAccountsScreen(
      navController = navController,
      mode = mode,
      pureBlack = pureBlack,
      onContinueToHome = {
        navController.navigate(Screens.Home.route) {
          popUpTo(0) { inclusive = true }
          launchSingleTop = true
        }
      },
      onSkip = {
        navController.navigate(Screens.Home.route) {
          popUpTo(0) { inclusive = true }
          launchSingleTop = true
        }
      },
    )
  }

  composable("settings/spotify_import") { SpotifyImportScreen(navController) }

  composable("settings/spotify_login") { backStackEntry ->
    val context = androidx.compose.ui.platform.LocalContext.current
    val parentEntry =
      remember(backStackEntry) {
        runCatching { navController.getBackStackEntry("settings/spotify_import") }.getOrNull()
      }
    val viewModel: echo.music.iad1tya.spotifyimport.SpotifyImportViewModel? =
      if (parentEntry != null) {
        androidx.hilt.navigation.compose.hiltViewModel(parentEntry)
      } else {
        null
      }
    SpotifyLoginScreen(
      navController = navController,
      onCookiesCaptured = { spDc, spKey ->
        if (viewModel != null) {
          viewModel.connectWithCookies(spDc = spDc, spKey = spKey)
        } else {
          // Persist via application-scoped coroutine + singleton repository so popping
          // settings/spotify_login immediately never cancels connectWithCookies().
          val entryPoint =
            dagger.hilt.android.EntryPointAccessors.fromApplication(
              context.applicationContext,
              SpotifyAuthEntryPoint::class.java,
            )
          val repo = entryPoint.spotifyImportRepository()
          echo.music.iad1tya.utils.CadenceBackgroundScope.io.launch {
            echo.music.iad1tya.utils.runSuspendCatching {
              repo.connectWithCookies(spDc = spDc, spKey = spKey)
            }.onFailure {
              echo.music.iad1tya.utils.reportException(it)
              kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                android.widget.Toast.makeText(
                    context,
                    "Spotify sign-in couldn't be verified. Please try again.",
                    android.widget.Toast.LENGTH_LONG,
                  )
                  .show()
              }
            }
          }
        }
      },
    )
  }

  // Retired incomplete ListenTogetherSettings UI — redirect cleanly until rebuilt
  composable(route = "settings/integrations/listen_together") {
    LaunchedEffect(Unit) {
      navController.navigate("settings/account") {
        popUpTo("settings/integrations/listen_together") { inclusive = true }
      }
    }
  }

  composable(
    route = "settings/about?highlightKey={highlightKey}",
    arguments =
      listOf(
        navArgument("highlightKey") {
          type = NavType.StringType
          nullable = true
        },
      ),
  ) { backStackEntry ->
    AboutScreen(
      navController,
      scrollBehavior,
      highlightKey = backStackEntry.arguments?.getString("highlightKey"),
    )
  }

  composable(route = "settings/licenses") {
    echo.music.iad1tya.ui.screens.settings.OpenSourceLicensesScreen(navController, scrollBehavior)
  }

  composable("update") {
    echo.music.iad1tya.ui.screens.settings.UpdateSettings(navController, scrollBehavior)
  }

  composable("login") { LoginScreen(navController) }

  dialog("equalizer") { EqScreen(navController = navController) }

  composable("generate") { GenerateScreen(navController) }

  // Temporarily gated until encrypted credential storage ships (no plaintext SharedPreferences).
  composable("settings/navidrome_login") {
    LaunchedEffect(Unit) {
      navController.navigate("settings/audio_sources") {
        popUpTo("settings/navidrome_login") { inclusive = true }
      }
    }
  }

  composable("settings/navidrome_dashboard") {
    LaunchedEffect(Unit) {
      navController.navigate("settings/audio_sources") {
        popUpTo("settings/navidrome_dashboard") { inclusive = true }
      }
    }
  }

  composable("settings/jellyfin_login") {
    LaunchedEffect(Unit) {
      navController.navigate("settings/audio_sources") {
        popUpTo("settings/jellyfin_login") { inclusive = true }
      }
    }
  }

  composable("settings/jellyfin_dashboard") {
    LaunchedEffect(Unit) {
      navController.navigate("settings/audio_sources") {
        popUpTo("settings/jellyfin_dashboard") { inclusive = true }
      }
    }
  }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@androidx.compose.runtime.Composable
private fun StandaloneDownloadedHubScreen(
  navController: NavHostController,
  initialFilter: String? = null,
) {
  androidx.compose.foundation.layout.Column(
    modifier = androidx.compose.ui.Modifier.fillMaxSize(),
  ) {
    androidx.compose.material3.TopAppBar(
      title = { androidx.compose.material3.Text("Downloaded") },
      navigationIcon = {
        androidx.compose.material3.IconButton(onClick = { navController.navigateUp() }) {
          androidx.compose.material3.Icon(
            painter = androidx.compose.ui.res.painterResource(echo.music.iad1tya.R.drawable.arrow_back),
            contentDescription = "Back",
          )
        }
      },
    )
    echo.music.iad1tya.ui.screens.library.LibraryDownloadedScreen(
      navController = navController,
      initialFilter = initialFilter,
    )
  }
}
