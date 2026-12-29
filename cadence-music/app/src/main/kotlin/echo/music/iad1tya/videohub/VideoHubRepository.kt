package echo.music.iad1tya.videohub

import android.content.Context
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

/**
 * Process-wide Video & Podcast Hub repository (SSOT for OAuth, exact YT Home minus Shorts,
 * topic chips, Subscriptions, Watch Later, stream resolution circuit breaker, and dual history).
 */
object VideoHubRepository {
  private const val TAG = "VideoHubRepo"
  private const val SNAPSHOT_FRESH_MS = 30L * 60_000L
  private const val SNAPSHOT_MAX_STALE_MS = 7L * 24L * 3_600_000L
  private const val SNAPSHOT_PREFIX = "video_hub_home_v1_"

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val refreshMutex = Mutex()

  @Volatile private var appContext: Context? = null
  @Volatile private var authStore: VideoHubAuthStore? = null
  @Volatile private var historyReporter: DualWatchHistoryReporter? = null
  @Volatile private var pairingJob: Job? = null

  val circuitBreaker = StreamCircuitBreaker()

  private val _authState = MutableStateFlow<VideoHubAuthState>(VideoHubAuthState.SignedOut)
  val authState: StateFlow<VideoHubAuthState> = _authState.asStateFlow()

  private val _homeFeed = MutableStateFlow<VideoHubFeedPage?>(null)
  val homeFeed: StateFlow<VideoHubFeedPage?> = _homeFeed.asStateFlow()

  private val _isLoadingMore = MutableStateFlow(false)
  val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  fun init(
    context: Context,
    sharedOkHttpClient: okhttp3.OkHttpClient? = null,
    onPreconnectHost: (String) -> Unit,
  ) {
    if (appContext != null) return
    synchronized(this) {
      if (appContext != null) return
      val appCtx = context.applicationContext
      appContext = appCtx
      val store = VideoHubAuthStore(appCtx)
      authStore = store
      historyReporter = DualWatchHistoryReporter(appCtx)
      MediaServiceCoreAdapter.init(appCtx, sharedOkHttpClient, onPreconnectHost)

      val access = store.currentAccessToken
      if (store.isSignedIn && !access.isNullOrBlank()) {
        MediaServiceCoreAdapter.applyAuth(access, store.selectedAccount?.pageId)
      }
      _authState.value = store.authState.value

      scope.launch {
        store.authState.collect { st -> _authState.value = st }
      }

      readSnapshot(appCtx, store.accountPartitionHash)?.let { snap ->
        lastLoadedPartitionHash = store.accountPartitionHash
        _homeFeed.value = snap
      }
    }
  }

  val isSignedIn: Boolean
    get() = authStore?.isSignedIn == true

  val selectedAccount: VideoHubAccount?
    get() = authStore?.selectedAccount

  val reporter: DualWatchHistoryReporter
    get() = historyReporter ?: DualWatchHistoryReporter().also { historyReporter = it }

  fun cancelPairing() {
    pairingJob?.cancel()
    pairingJob = null
    val store = authStore ?: return
    if (store.authState.value is VideoHubAuthState.Pairing) {
      if (store.isSignedIn) {
        val acc = store.selectedAccount!!
        _authState.value = VideoHubAuthState.SignedIn(listOf(acc), acc)
      } else {
        store.signOut()
      }
    }
  }

  fun startDeviceCodeSignIn() {
    val store = authStore ?: return
    pairingJob?.cancel()
    pairingJob =
      scope.launch {
        val code = MediaServiceCoreAdapter.requestDeviceCode()
        if (code == null) {
          _statusBanner.value = "Couldn't reach YouTube sign-in. Check connection and try again."
          return@launch
        }
        val expiresAt = System.currentTimeMillis() + code.expiresInSec * 1000L
        var intervalMs = code.intervalSec.coerceAtLeast(3) * 1000L
        store.setPairing(code.userCode, code.verificationUrl, expiresAt, code.expiresInSec)

        while (System.currentTimeMillis() < expiresAt) {
          val remaining = ((expiresAt - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
          store.setPairing(code.userCode, code.verificationUrl, expiresAt, remaining)
          delay(intervalMs)
          val token = MediaServiceCoreAdapter.pollDeviceToken(code.deviceCode)
          when {
            !token.refreshToken.isNullOrBlank() && !token.accessToken.isNullOrBlank() -> {
              MediaServiceCoreAdapter.applyAuth(token.accessToken, null)
              val accounts = MediaServiceCoreAdapter.fetchAccounts()
              val chosen = accounts.firstOrNull()
              if (chosen?.pageId != null) {
                MediaServiceCoreAdapter.applyAuth(token.accessToken, chosen.pageId)
              }
              store.saveTokens(
                accessToken = token.accessToken,
                refreshToken = token.refreshToken,
                expiresInSec = token.expiresInSec,
                accounts = accounts,
                selectedAccountId = chosen?.id,
              )
              _statusBanner.value = null
              clearTransientStateOnAccountSwitch()
              loadHomeFeed(forceRefresh = true)
              return@launch
            }
            token.error == "slow_down" -> intervalMs = (intervalMs + 2_000L).coerceAtMost(15_000L)
            token.error == "expired_token" || token.error == "access_denied" -> {
              store.signOut()
              _statusBanner.value = "Sign-in code expired or was declined."
              return@launch
            }
          }
        }
        store.signOut()
        _statusBanner.value = "Sign-in code expired. Try again."
      }
  }

  suspend fun ensureValidAccessToken(): Boolean =
    refreshMutex.withLock {
      val store = authStore ?: return@withLock false
      if (!store.isSignedIn) return@withLock false
      val existing = store.currentAccessToken
      if (!existing.isNullOrBlank()) {
        MediaServiceCoreAdapter.applyAuth(existing, store.selectedAccount?.pageId)
        return@withLock true
      }
      val refresh = store.currentRefreshToken ?: return@withLock false
      return@withLock try {
        val tok = MediaServiceCoreAdapter.refreshAccessToken(refresh)
        if (!tok.accessToken.isNullOrBlank()) {
          store.saveTokens(
            accessToken = tok.accessToken,
            refreshToken = tok.refreshToken ?: refresh,
            expiresInSec = tok.expiresInSec,
          )
          MediaServiceCoreAdapter.applyAuth(tok.accessToken, store.selectedAccount?.pageId)
          true
        } else {
          if (tok.error == "invalid_grant" || tok.error == "unauthorized_client") {
            store.markTokenExpired("Your YouTube Video Hub session expired. Reconnect to restore your feed.")
            MediaServiceCoreAdapter.clearAuth()
          }
          false
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        val msg = e.message.orEmpty()
        if (msg.contains("invalid_grant", ignoreCase = true) || msg.contains("401")) {
          store.markTokenExpired("Your YouTube Video Hub session expired.")
          MediaServiceCoreAdapter.clearAuth()
        }
        Timber.tag(TAG).w(e, "Token refresh failed")
        false
      }
    }

  suspend fun selectAccount(accountId: String) {
    val store = authStore ?: return
    val chosen = store.selectAccount(accountId) ?: return
    val access = store.currentAccessToken
    MediaServiceCoreAdapter.applyAuth(access, chosen.pageId)
    clearTransientStateOnAccountSwitch()
    loadHomeFeed(forceRefresh = true)
  }

  fun signOut() {
    pairingJob?.cancel()
    MediaServiceCoreAdapter.clearAuth()
    authStore?.signOut()
    clearTransientStateOnAccountSwitch()
    _homeFeed.value = null
    _statusBanner.value = null
  }

  private fun clearTransientStateOnAccountSwitch() {
    circuitBreaker.resetAll()
    historyReporter?.clearAllSessions()
    echo.music.iad1tya.podcast.VideoStreamCache.clearFormatBundleCache()
  }

  private fun hasMusicCookieSession(): Boolean =
    !com.music.innertube.YouTube.cookie.isNullOrBlank() &&
      com.music.innertube.YouTube.cookie!!.contains("SAPISID")

  private fun currentActivePartitionHash(): String {
    val cookie = com.music.innertube.YouTube.cookie
    if (!cookie.isNullOrBlank() && cookie.contains("SAPISID")) {
      val seed = "${com.music.innertube.YouTube.dataSyncId.orEmpty()}|${cookie.take(64)}"
      return "web_${seed.hashCode().toUInt().toString(16)}"
    }
    return authStore?.accountPartitionHash ?: "signed_out"
  }

  private fun mapCookieHomeResult(res: com.music.innertube.YouTube.WebHomeFeedResult): VideoHubFeedPage =
    VideoHubFeedPage(
      chips =
        res.chips.map { c ->
          VideoHubTopicChip(
            id = c.id,
            title = c.title,
            continuationToken = c.continuationToken,
            params = c.params,
            isSelected = c.isSelected,
          )
        },
      items =
        res.items.map { v ->
          VideoHubItem(
            videoId = v.videoId,
            title = v.title,
            channelName = v.channelName,
            channelId = v.channelId,
            channelAvatarUrl = v.channelAvatarUrl,
            thumbnailUrl = v.thumbnailUrl,
            durationMs = (v.durationSec ?: 0) * 1000L,
            publishedLabel = v.publishedLabel,
            viewCountLabel = v.viewCountLabel,
            percentWatched = v.percentWatched,
            isLive = v.isLive,
            isUpcoming = v.isUpcoming,
            isVerified = v.isVerified,
            isPodcastCandidate = (v.durationSec ?: 0) >= 900,
          )
        },
      nextPageKey = res.continuationToken,
      source = VideoHubFeedSource.WEB_HOME,
    )

  @Volatile private var lastLoadedPartitionHash: String? = null

  suspend fun loadHomeFeed(forceRefresh: Boolean = false): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val ctx = appContext ?: return@withContext null
      val hash = currentActivePartitionHash()
      val accountChanged = lastLoadedPartitionHash != null && lastLoadedPartitionHash != hash

      if (!forceRefresh && !accountChanged) {
        val cached =
          if (lastLoadedPartitionHash == hash) _homeFeed.value ?: readSnapshot(ctx, hash)
          else readSnapshot(ctx, hash)
        if (cached != null && System.currentTimeMillis() - cached.fetchedAtMs < SNAPSHOT_FRESH_MS) {
          lastLoadedPartitionHash = hash
          _homeFeed.value = cached
          return@withContext cached
        }
      }

      // PRIMARY (locked A1/A4): Reuse the exact same Google SAPISID cookie as top-left Music avatar
      // to fetch real m.youtube.com / WEB FEwhat_to_watch Home (avatars, views, dates, topic chips, 0 Shorts, 0 posts).
      if (hasMusicCookieSession()) {
        val first = com.music.innertube.YouTube.homeFeed().getOrNull()
        if (first != null && first.authState != com.music.innertube.YouTube.YouTubeAuthState.SESSION_EXPIRED) {
          var page = mapCookieHomeResult(first)
          val seen = page.items.mapTo(HashSet()) { it.videoId }
          var topUps = 0
          while (page.items.size < 8 && !page.nextPageKey.isNullOrBlank() && topUps < 2) {
            topUps++
            val extra = com.music.innertube.YouTube.homeFeed(continuationToken = page.nextPageKey).getOrNull() ?: break
            val mapped = mapCookieHomeResult(extra)
            page =
              page.copy(
                items = page.items + mapped.items.filter { seen.add(it.videoId) },
                nextPageKey = mapped.nextPageKey.takeIf { it != page.nextPageKey },
              )
          }
          if (page.items.isNotEmpty()) {
            lastLoadedPartitionHash = hash
            _homeFeed.value = page
            _statusBanner.value = null
            writeSnapshot(ctx, hash, page)
            return@withContext page
          }
        }
      }

      // FALLBACK: TV OAuth (now patched to bypass YouTubeSignInService.isSigned() and never serve FEtopics_music!)
      val hasAuth = ensureValidAccessToken()
      if (!hasAuth && authStore?.isSignedIn != true) {
        return@withContext null
      }

      val page = MediaServiceCoreAdapter.fetchHomePage(hasAuth = hasAuth)
      if (page != null) {
        lastLoadedPartitionHash = hash
        _homeFeed.value = page
        _statusBanner.value = null
        writeSnapshot(ctx, hash, page)
      } else if (_homeFeed.value == null) {
        _statusBanner.value = "YouTube is slowing requests — showing cached feed."
      }
      page
    }

  suspend fun selectTopicChip(chip: VideoHubTopicChip): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val currentChips = _homeFeed.value?.chips.orEmpty()
      val updatedChips = currentChips.map { it.copy(isSelected = it.id == chip.id) }
      if (chip.continuationToken.isNullOrBlank()) {
        return@withContext loadHomeFeed(forceRefresh = true)
      }
      if (hasMusicCookieSession()) {
        val raw = com.music.innertube.YouTube.homeFeed(continuationToken = chip.continuationToken).getOrNull()
        if (raw != null && raw.items.isNotEmpty()) {
          val merged = mapCookieHomeResult(raw).copy(chips = updatedChips)
          _homeFeed.value = merged
          return@withContext merged
        }
      }
      ensureValidAccessToken()
      val page = MediaServiceCoreAdapter.fetchTopicChipFeed(chip.continuationToken) ?: return@withContext null
      val merged = page.copy(chips = updatedChips)
      _homeFeed.value = merged
      merged
    }

  /** True endless-scroll continuation with deduplication and Shorts/posts top-up. */
  suspend fun loadMoreHome(): VideoHubFeedPage? =
    withContext(Dispatchers.IO) {
      val current = _homeFeed.value ?: return@withContext null
      var cursor = current.nextPageKey ?: return@withContext null
      if (_isLoadingMore.value) return@withContext null
      _isLoadingMore.value = true
      try {
        val seenIds = current.items.mapTo(HashSet()) { it.videoId }
        if (hasMusicCookieSession() && current.source == VideoHubFeedSource.WEB_HOME) {
          val appended = mutableListOf<VideoHubItem>()
          var topUps = 0
          var nextCursor: String? = cursor
          while (!nextCursor.isNullOrBlank() && topUps <= 2 && appended.size < 8) {
            topUps++
            val raw = com.music.innertube.YouTube.homeFeed(continuationToken = nextCursor).getOrNull() ?: break
            val mapped = mapCookieHomeResult(raw)
            mapped.items.forEach { if (seenIds.add(it.videoId)) appended.add(it) }
            nextCursor = mapped.nextPageKey.takeIf { it != nextCursor }
          }
          if (appended.isEmpty() && nextCursor == current.nextPageKey) return@withContext null
          val merged = current.copy(items = current.items + appended, nextPageKey = nextCursor)
          _homeFeed.value = merged
          return@withContext merged
        }

        ensureValidAccessToken()
        val next =
          MediaServiceCoreAdapter.continueHomePage(
            nextPageKey = cursor,
            useWeb = current.source == VideoHubFeedSource.WEB_HOME,
            alreadySeenIds = seenIds,
          ) ?: return@withContext null
        val merged =
          current.copy(
            items = current.items + next.items,
            shelves = current.shelves + next.shelves,
            nextPageKey = next.nextPageKey,
          )
        _homeFeed.value = merged
        merged
      } finally {
        _isLoadingMore.value = false
      }
    }

  suspend fun fetchSubscriptions(): VideoHubFeedPage? {
    if (hasMusicCookieSession()) {
      val res = com.music.innertube.YouTube.subscriptionFeed(maxItems = 35, maxPages = 2, minDurationSec = 0).getOrNull()
      if (res != null && res.items.isNotEmpty()) {
        return VideoHubFeedPage(
          items =
            res.items.map { s ->
              VideoHubItem(
                videoId = s.id,
                title = s.title,
                channelName = s.artists.firstOrNull()?.name.orEmpty(),
                channelId = s.artists.firstOrNull()?.id,
                thumbnailUrl = s.thumbnail,
                durationMs = (s.duration ?: 0) * 1000L,
                publishedLabel = s.publishedText,
              )
            },
          nextPageKey = res.continuationToken,
          source = VideoHubFeedSource.SUBSCRIPTIONS,
        )
      }
    }
    ensureValidAccessToken()
    return MediaServiceCoreAdapter.fetchSubscriptionsPage()
  }

  suspend fun continueSubscriptions(seenIds: Set<String>): VideoHubFeedPage? {
    ensureValidAccessToken()
    return MediaServiceCoreAdapter.continueSubscriptionsPage(seenIds)
  }

  suspend fun fetchWatchLater(): VideoHubFeedPage? {
    if (hasMusicCookieSession()) {
      val res = com.music.innertube.YouTube.watchLaterVideos(maxItems = 150, minDurationSec = 0).getOrNull()
      if (res != null && res.items.isNotEmpty()) {
        return VideoHubFeedPage(
          items =
            res.items.map { s ->
              VideoHubItem(
                videoId = s.id,
                title = s.title,
                channelName = s.artists.firstOrNull()?.name.orEmpty(),
                channelId = s.artists.firstOrNull()?.id,
                thumbnailUrl = s.thumbnail,
                durationMs = (s.duration ?: 0) * 1000L,
                publishedLabel = s.publishedText,
              )
            },
          nextPageKey = res.continuationToken,
          source = VideoHubFeedSource.WATCH_LATER,
        )
      }
    }
    ensureValidAccessToken()
    return MediaServiceCoreAdapter.fetchWatchLaterPage()
  }

  suspend fun continueWatchLater(seenIds: Set<String>): VideoHubFeedPage? {
    ensureValidAccessToken()
    return MediaServiceCoreAdapter.continueWatchLaterPage(seenIds)
  }

  suspend fun resolveStreamBundle(
    videoId: String,
    forceRefresh: Boolean = false,
    secondaryResolver: suspend () -> VideoFormatBundle? = { null },
    newPipeResolver: suspend () -> VideoFormatBundle? = { null },
  ): VideoFormatBundle? {
    val cached =
      if (!forceRefresh) echo.music.iad1tya.podcast.VideoStreamCache.getFormatBundle(videoId) else null
    if (cached != null) {
      reporter.attachTrackingBundle(cached)
      return cached
    }
    return circuitBreaker.resolveSingleFlight(
      videoId = videoId,
      forceRefresh = forceRefresh,
      primaryResolver = {
        if (isSignedIn) ensureValidAccessToken()
        MediaServiceCoreAdapter.resolveFormatBundle(videoId, forceRefresh = forceRefresh)
      },
      secondaryResolver = secondaryResolver,
      newPipeResolver = newPipeResolver,
    )?.also { bundle ->
      echo.music.iad1tya.podcast.VideoStreamCache.putFormatBundle(bundle)
      reporter.attachTrackingBundle(bundle)
    }
  }

  private fun snapshotFile(context: Context, hash: String): File =
    File(context.cacheDir, "$SNAPSHOT_PREFIX$hash.json")

  private fun writeSnapshot(context: Context, hash: String, page: VideoHubFeedPage) {
    runCatching {
      val root =
        JSONObject()
          .put("source", page.source.name)
          .put("fetchedAtMs", page.fetchedAtMs)
          .put("nextPageKey", page.nextPageKey ?: "")
      val chipsArr = JSONArray()
      page.chips.take(20).forEach { c ->
        chipsArr.put(
          JSONObject()
            .put("id", c.id)
            .put("title", c.title)
            .put("cont", c.continuationToken ?: "")
            .put("params", c.params ?: "")
            .put("sel", c.isSelected),
        )
      }
      val itemsArr = JSONArray()
      page.items.take(40).forEach { item ->
        itemsArr.put(
          JSONObject()
            .put("id", item.videoId)
            .put("t", item.title)
            .put("c", item.channelName)
            .put("cid", item.channelId ?: "")
            .put("ca", item.channelAvatarUrl ?: "")
            .put("th", item.thumbnailUrl)
            .put("d", item.durationMs)
            .put("p", item.publishedLabel ?: "")
            .put("vc", item.viewCountLabel ?: "")
            .put("pw", item.percentWatched)
            .put("lv", item.isLive)
            .put("vf", item.isVerified),
        )
      }
      root.put("chips", chipsArr).put("items", itemsArr)
      snapshotFile(context, hash).writeText(root.toString())
    }
  }

  private fun readSnapshot(context: Context, hash: String): VideoHubFeedPage? {
    val file = snapshotFile(context, hash)
    if (!file.exists()) return null
    return runCatching {
      val root = JSONObject(file.readText())
      val fetchedAt = root.optLong("fetchedAtMs", 0L)
      if (System.currentTimeMillis() - fetchedAt > SNAPSHOT_MAX_STALE_MS) return null
      val chips =
        root.optJSONArray("chips")?.let { arr ->
          buildList {
            for (i in 0 until arr.length()) {
              val o = arr.optJSONObject(i) ?: continue
              add(
                VideoHubTopicChip(
                  id = o.optString("id"),
                  title = o.optString("title"),
                  continuationToken = o.optString("cont").takeIf { it.isNotBlank() },
                  params = o.optString("params").takeIf { it.isNotBlank() },
                  isSelected = o.optBoolean("sel", false),
                ),
              )
            }
          }
        }.orEmpty()
      val items =
        root.optJSONArray("items")?.let { arr ->
          buildList {
            for (i in 0 until arr.length()) {
              val o = arr.optJSONObject(i) ?: continue
              val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
              add(
                VideoHubItem(
                  videoId = id,
                  title = o.optString("t"),
                  channelName = o.optString("c"),
                  channelId = o.optString("cid").takeIf { it.isNotBlank() },
                  channelAvatarUrl = o.optString("ca").takeIf { it.isNotBlank() },
                  thumbnailUrl = o.optString("th"),
                  durationMs = o.optLong("d", 0L),
                  publishedLabel = o.optString("p").takeIf { it.isNotBlank() },
                  viewCountLabel = o.optString("vc").takeIf { it.isNotBlank() },
                  percentWatched = o.optInt("pw", 0),
                  isLive = o.optBoolean("lv", false),
                  isVerified = o.optBoolean("vf", false),
                ),
              )
            }
          }
        }.orEmpty()
      if (items.isEmpty()) return null
      VideoHubFeedPage(
        chips = chips,
        items = items,
        nextPageKey = root.optString("nextPageKey").takeIf { it.isNotBlank() },
        source = VideoHubFeedSource.CACHED_SNAPSHOT,
        fetchedAtMs = fetchedAt,
      )
    }.getOrNull()
  }
}
