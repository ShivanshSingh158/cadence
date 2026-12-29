package echo.music.iad1tya.podcast

import android.net.Uri
import androidx.navigation.NavController
import com.music.innertube.models.PlaylistItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Single canonical router for opening any podcast creator channel (`UC...` / `@handle`) or
 * podcast show playlist (`PL...` / `MPSP...`).
 *
 * Guarantees:
 * - Always prefers unified `PodcastChannelScreen` (`podcast_channel/{UC...}`) whenever a valid
 *   `UC...` channel is known directly, via [ShowChannelLinkStore], or via [VerifiedChannelResolver].
 * - Never sends an `MPSP`/`PL` ID into `podcast_channel/`.
 * - Never sends a `UC...`/`@handle` ID into `online_playlist/`.
 * - Never sends random local Room `LPxxxx` IDs into YouTube routes.
 * - URI-encodes every route segment cleanly.
 * - Optionally seeds [PodcastShowDiskCache] in memory so opening a show playlist renders its
 *   header instantaneously with zero blank skeleton flash.
 */
object PodcastNavigation {

  /**
   * Navigates immediately to the safest canonical creator/show route.
   * Returns `true` if navigation fired, `false` if [rawId] was invalid/unroutable.
   */
  fun navigateToCreatorOrShow(
    navController: NavController,
    rawId: String?,
    linkedChannelId: String? = null,
    preferSpecificShowPlaylist: Boolean = true,
    preferPrimaryShowForChannel: Boolean = false,
    seedShow: PlaylistItem? = null,
    launchSingleTop: Boolean = true,
  ): Boolean {
    if (seedShow != null && !PodcastIdNormalizer.isChannelOrHandle(seedShow.id)) {
      PodcastShowDiskCache.seedHeaderInMemory(seedShow)
    }

    // Record show <-> channel mapping whenever both are known, while keeping navigation on the Show.
    val cleanRaw = rawId?.trim().orEmpty()
    if (
      cleanRaw.isNotEmpty() &&
        !PodcastIdNormalizer.isChannelOrHandle(cleanRaw) &&
        !linkedChannelId.isNullOrBlank() &&
        PodcastIdNormalizer.isChannelId(linkedChannelId)
    ) {
      ShowChannelLinkStore.link(cleanRaw, linkedChannelId)
    }

    // Optional: on the Following avatar strip, open a creator's primary Show if mapped.
    val effectiveRawId =
      if (preferPrimaryShowForChannel && PodcastIdNormalizer.isChannelId(cleanRaw)) {
        ShowChannelLinkStore.linkedShowsFor(cleanRaw).firstOrNull() ?: rawId
      } else {
        rawId
      }

    val effectiveLinkedUc =
      if (preferSpecificShowPlaylist && !effectiveRawId.isNullOrBlank() && !PodcastIdNormalizer.isChannelOrHandle(effectiveRawId)) {
        null
      } else {
        linkedChannelId?.takeIf { PodcastIdNormalizer.isChannelOrHandle(it) }
          ?: ShowChannelLinkStore.linkedChannelFor(effectiveRawId)
      }

    val route =
      PodcastIdNormalizer.resolveSafeRoute(
        rawId = effectiveRawId,
        linkedChannelId = effectiveLinkedUc,
        encode = { Uri.encode(it) },
      ) ?: return false

    navController.navigate(route) {
      this.launchSingleTop = launchSingleTop
    }
    return true
  }

  /**
   * Resolves a creator's canonical `UC...` channel for a `videoId` before navigating:
   * - Instant `0 ms` when [knownChannelId] or [VerifiedChannelResolver.getCached] or
   *   [ShowChannelLinkStore.linkedChannelFor] hits.
   * - Otherwise resolves asynchronously via [VerifiedChannelResolver.resolve] (never fuzzy search!).
   * - Falls back cleanly to [fallbackShowId] via `online_playlist/` only for real playlist IDs.
   */
  fun openVerifiedCreatorForEpisode(
    navController: NavController,
    scope: CoroutineScope,
    videoId: String?,
    knownChannelId: String? = null,
    fallbackShowId: String? = null,
    onBeforeNavigate: (() -> Unit)? = null,
    onResolved: ((VerifiedChannel) -> Unit)? = null,
    onFailure: (() -> Unit)? = null,
  ) {
    val cached = videoId?.takeIf(String::isNotBlank)?.let { VerifiedChannelResolver.getCached(it) }
    val directUc =
      knownChannelId?.takeIf { PodcastIdNormalizer.isChannelOrHandle(it) }
        ?: cached?.channelId?.takeIf { PodcastIdNormalizer.isChannelId(it) }
        ?: ShowChannelLinkStore.linkedChannelFor(fallbackShowId)

    if (!directUc.isNullOrBlank()) {
      if (!fallbackShowId.isNullOrBlank() && PodcastIdNormalizer.isChannelId(directUc)) {
        ShowChannelLinkStore.link(fallbackShowId, directUc)
      }
      onBeforeNavigate?.invoke()
      navigateToCreatorOrShow(navController, directUc)
      return
    }

    if (videoId.isNullOrBlank()) {
      if (navigateToCreatorOrShow(navController, fallbackShowId)) {
        onBeforeNavigate?.invoke()
      } else {
        onFailure?.invoke()
      }
      return
    }

    scope.launch {
      val resolved = VerifiedChannelResolver.resolve(videoId = videoId)
      if (resolved != null && PodcastIdNormalizer.isChannelId(resolved.channelId)) {
        if (!fallbackShowId.isNullOrBlank()) {
          ShowChannelLinkStore.link(fallbackShowId, resolved.channelId)
        }
        onResolved?.invoke(resolved)
        onBeforeNavigate?.invoke()
        navigateToCreatorOrShow(navController, resolved.channelId)
      } else if (navigateToCreatorOrShow(navController, fallbackShowId)) {
        onBeforeNavigate?.invoke()
      } else {
        onFailure?.invoke()
      }
    }
  }
}
