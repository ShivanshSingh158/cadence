package com.liskovsoft.youtubeapi.service

import android.content.Context
import com.liskovsoft.googlecommon.common.helpers.RetrofitHelper
import com.liskovsoft.googlecommon.common.helpers.RetrofitOkHttpHelper
import com.liskovsoft.googlecommon.common.models.auth.AccessToken
import com.liskovsoft.googlecommon.common.models.auth.UserCode
import com.liskovsoft.googlecommon.common.models.auth.info.AccountInt
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo
import com.liskovsoft.sharedutils.prefs.GlobalPreferences
import com.liskovsoft.youtubeapi.app.AppService
import com.liskovsoft.youtubeapi.auth.V2.AuthService
import com.liskovsoft.youtubeapi.browse.v2.BrowseService2
import com.liskovsoft.youtubeapi.common.helpers.MediaHostPreconnect
import com.liskovsoft.youtubeapi.track.TrackingApi

/**
 * Clean public facade bridging Cadence's `videohub` layer into MediaServiceCore internals
 * without leaking Retrofit/RxJava/TV-specific classes across app modules.
 */
object CadenceVideoHubBridge {
    data class WebHomePayload(
        val items: List<MediaItem>,
        val topicChips: List<TopicChip>,
        val shelves: List<Shelf>,
        val nextPageKey: String?,
        val source: String, // "WEB_HOME" or "TV_HOME_FALLBACK"
    )

    data class TopicChip(
        val title: String,
        val nextPageKey: String?,
        val params: String?,
    )

    data class Shelf(
        val title: String?,
        val items: List<MediaItem>,
        val nextPageKey: String?,
    )

    data class DeviceAuthCode(
        val userCode: String,
        val deviceCode: String,
        val verificationUrl: String,
        val expiresInSec: Int,
        val intervalSec: Int,
    )

    data class TokenResult(
        val accessToken: String?,
        val refreshToken: String?,
        val expiresInSec: Int,
        val error: String?,
    )

    data class AccountEntry(
        val id: String,
        val name: String,
        val email: String?,
        val avatarUrl: String?,
        val channelName: String?,
        val pageId: String?,
        val isBrand: Boolean,
    )

    private val browseService by lazy { BrowseService2() }
    private val trackingApi by lazy { RetrofitHelper.create(TrackingApi::class.java) }

    fun init(
        context: Context,
        sharedOkHttpClient: okhttp3.OkHttpClient? = null,
        onPreconnectHost: (String) -> Unit,
    ) {
        val appCtx = context.applicationContext
        if (sharedOkHttpClient != null) {
            com.liskovsoft.sharedutils.okhttp.OkHttpManager.externalClientProvider =
                com.liskovsoft.sharedutils.okhttp.OkHttpManager.ExternalClientProvider { sharedOkHttpClient }
        }
        GlobalPreferences.instance(appCtx)
        MediaHostPreconnect.setRouteAdvisor { host ->
            runCatching { onPreconnectHost(host) }
            false // never run Cronet
        }
        MediaHostPreconnect.setEnabled(true)
    }

    /** Sets isolated OAuth Bearer headers strictly on MediaServiceCore (never touches Music cookies). */
    fun applyAuthHeaders(accessToken: String?, pageId: String?) {
        RetrofitOkHttpHelper.authHeaders.clear()
        if (!accessToken.isNullOrBlank()) {
            RetrofitOkHttpHelper.authHeaders["Authorization"] = "Bearer $accessToken"
            if (!pageId.isNullOrBlank()) {
                RetrofitOkHttpHelper.authHeaders["X-Goog-Pageid"] = pageId
            }
        }
    }

    fun clearAuthHeaders() {
        RetrofitOkHttpHelper.authHeaders.clear()
    }

    fun requestDeviceCode(): DeviceAuthCode? {
        val code: UserCode = AuthService.instance().getUserCode() ?: return null
        val userCode = code.userCode ?: return null
        val deviceCode = code.deviceCode ?: return null
        return DeviceAuthCode(
            userCode = userCode,
            deviceCode = deviceCode,
            verificationUrl = code.verificationUrl ?: "https://youtube.com/activate",
            expiresInSec = code.expiresIn.takeIf { it > 0 } ?: 1800,
            intervalSec = code.interval.takeIf { it > 0 } ?: 5,
        )
    }

    fun pollDeviceToken(deviceCode: String): TokenResult {
        val tok: AccessToken? = runCatching { AuthService.instance().getAccessToken(deviceCode) }.getOrNull()
        return TokenResult(
            accessToken = tok?.accessToken,
            refreshToken = tok?.refreshToken,
            expiresInSec = tok?.expiresIn?.toInt() ?: 3600,
            error = tok?.error,
        )
    }

    fun refreshAccessToken(refreshToken: String): TokenResult {
        val tok: AccessToken? = AuthService.instance().updateAccessToken(refreshToken)
        return TokenResult(
            accessToken = tok?.accessToken,
            refreshToken = tok?.refreshToken ?: refreshToken,
            expiresInSec = tok?.expiresIn?.toInt() ?: 3600,
            error = tok?.error,
        )
    }

    fun fetchAccounts(): List<AccountEntry> {
        val list: List<AccountInt> = AuthService.instance().getAccounts() ?: return emptyList()
        return list.mapNotNull { acc ->
            val pageId = acc.pageIdToken
            val id = pageId ?: acc.channelName ?: acc.email ?: acc.name ?: return@mapNotNull null
            AccountEntry(
                id = id,
                name = acc.name ?: acc.channelName ?: "YouTube Account",
                email = acc.email,
                avatarUrl = acc.thumbnails?.lastOrNull()?.url,
                channelName = acc.channelName,
                pageId = pageId,
                isBrand = !pageId.isNullOrBlank(),
            )
        }
    }

    /**
     * Loads exact WEB FEwhat_to_watch Home (with server-driven topic chips), silently falling back
     * to TVHTML5 "default" Home if WEB returns empty/rejected for TV OAuth Bearer tokens.
     */
    fun fetchHomeWithFallback(hasAuth: Boolean): WebHomePayload? {
        val webGroups =
            if (hasAuth) {
                runCatching { browseService.getHomeWebWithChips(auth = true) }.getOrNull()
            } else {
                null
            }
        val parsedWeb = parseWebGroups(webGroups)
        if (parsedWeb != null && (parsedWeb.items.isNotEmpty() || parsedWeb.shelves.isNotEmpty())) {
            return parsedWeb
        }

        // Bypass getHome()'s YouTubeSignInService.isSigned() check when we hold an external OAuth Bearer token,
        // otherwise MediaServiceCore falls into AnonymousHome (FEtopics_music random songs!).
        val tvPair =
            if (hasAuth) {
                runCatching { browseService.getHomeTvDirect() }.getOrNull()
            } else {
                null
            } ?: runCatching { browseService.getHome() }.getOrNull()
            ?: return null
        val tvGroups = tvPair.first.orEmpty().filterNotNull()
        val shelves =
            tvGroups.map { g ->
                Shelf(
                    title = g.title,
                    items = g.mediaItems.orEmpty().filterNotNull(),
                    nextPageKey = g.nextPageKey,
                )
            }
        val flatItems = shelves.flatMap { it.items }
        if (flatItems.isEmpty() && shelves.isEmpty()) return null
        return WebHomePayload(
            items = flatItems,
            topicChips = emptyList(),
            shelves = shelves,
            nextPageKey = tvPair.second ?: tvGroups.firstOrNull { !it.nextPageKey.isNullOrBlank() }?.nextPageKey,
            source = "TV_HOME_FALLBACK",
        )
    }

    fun continueHome(
        nextPageKey: String,
        useWeb: Boolean,
    ): WebHomePayload? {
        if (useWeb) {
            val groups = runCatching { browseService.continueWebChipOrGroup(nextPageKey, MediaGroup.TYPE_HOME, auth = true) }.getOrNull()
            val parsed = parseWebGroups(groups)
            if (parsed != null && (parsed.items.isNotEmpty() || parsed.shelves.isNotEmpty())) {
                return parsed
            }
        }
        val tvPair = runCatching { browseService.continueSectionList(nextPageKey, MediaGroup.TYPE_HOME) }.getOrNull() ?: return null
        val groups = tvPair.first.orEmpty().filterNotNull()
        val shelves =
            groups.map { g ->
                Shelf(title = g.title, items = g.mediaItems.orEmpty().filterNotNull(), nextPageKey = g.nextPageKey)
            }
        val flatItems = shelves.flatMap { it.items }
        return WebHomePayload(
            items = flatItems,
            topicChips = emptyList(),
            shelves = shelves,
            nextPageKey = tvPair.second ?: groups.firstOrNull { !it.nextPageKey.isNullOrBlank() }?.nextPageKey,
            source = if (useWeb) "WEB_HOME" else "TV_HOME_FALLBACK",
        )
    }

    fun fetchTopicChipFeed(continuationKey: String): WebHomePayload? {
        val groups = runCatching { browseService.continueWebChipOrGroup(continuationKey, MediaGroup.TYPE_HOME, auth = true) }.getOrNull()
        return parseWebGroups(groups)
    }

    fun fetchSubscriptions(): MediaGroup? = runCatching { browseService.getSubscriptions() }.getOrNull()

    fun fetchWatchLater(): MediaGroup? = runCatching { browseService.getWatchLater() }.getOrNull()

    fun continueMediaGroup(group: MediaGroup): MediaGroup? = runCatching { browseService.continueGroup(group) }.getOrNull()

    fun fetchFormatInfo(videoId: String): MediaItemFormatInfo? =
        runCatching { YouTubeServiceManager.instance().mediaItemService.getFormatInfo(videoId) }.getOrNull()

    fun invalidateFormatCache() {
        runCatching { YouTubeServiceManager.instance().invalidateCache() }
    }

    fun getCurrentClientPlaybackNonce(): String =
        runCatching { AppService.instance().clientPlaybackNonce }.getOrNull().orEmpty()

    /** Direct watch-record ping using cached /player tracking fields (zero extra /player fetch!). */
    fun sendCreateWatchRecord(
        videoId: String,
        lengthSec: Float,
        watchStartSec: Float,
        cpn: String,
        eventId: String,
        vm: String,
        ofParam: String,
        markShortFullyWatched: Boolean = false,
    ): Boolean {
        val call =
            if (markShortFullyWatched) {
                trackingApi.createWatchRecordShort(videoId, cpn, eventId, vm, ofParam)
            } else {
                trackingApi.createWatchRecord(videoId, lengthSec, watchStartSec, cpn, eventId, vm, ofParam)
            }
        val resp = runCatching { call.execute() }.getOrNull() ?: return false
        return resp.isSuccessful
    }

    /** Direct watchtime ping with mandatory `final=1` so YouTube persists exact resume timestamps. */
    fun sendUpdateWatchTimeFinal(
        videoId: String,
        lengthSec: Float,
        startSec: Float,
        endSec: Float,
        cpn: String,
        eventId: String,
        vm: String,
        ofParam: String,
        markShortFullyWatched: Boolean = false,
    ): Boolean {
        val call =
            if (markShortFullyWatched) {
                trackingApi.updateWatchTimeShort(videoId, startSec, endSec, cpn, eventId, vm, ofParam)
            } else {
                trackingApi.updateWatchTime(videoId, lengthSec, startSec, endSec, endSec, cpn, eventId, vm, ofParam)
            }
        val resp = runCatching { call.execute() }.getOrNull() ?: return false
        return resp.isSuccessful
    }

    private fun parseWebGroups(groups: List<MediaGroup?>?): WebHomePayload? {
        if (groups.isNullOrEmpty()) return null
        val nonNull = groups.filterNotNull()
        val chips = mutableListOf<TopicChip>()
        val shelves = mutableListOf<Shelf>()
        val rootItems = mutableListOf<MediaItem>()
        var nextKey: String? = null

        for (g in nonNull) {
            val simpleName = g.javaClass.simpleName
            if (simpleName.contains("Chip", ignoreCase = true)) {
                val title = g.title?.takeIf { it.isNotBlank() } ?: continue
                chips.add(TopicChip(title = title, nextPageKey = g.nextPageKey, params = g.params))
            } else if (simpleName.contains("Section", ignoreCase = true) || (!g.title.isNullOrBlank() && g.mediaItems?.isNotEmpty() == true)) {
                shelves.add(
                    Shelf(
                        title = g.title,
                        items = g.mediaItems.orEmpty().filterNotNull(),
                        nextPageKey = g.nextPageKey,
                    ),
                )
            } else {
                rootItems.addAll(g.mediaItems.orEmpty().filterNotNull())
                if (nextKey == null && !g.nextPageKey.isNullOrBlank()) {
                    nextKey = g.nextPageKey
                }
            }
        }
        val allItems = (rootItems + shelves.flatMap { it.items })
        return WebHomePayload(
            items = allItems,
            topicChips = chips,
            shelves = shelves,
            nextPageKey = nextKey ?: shelves.firstOrNull { !it.nextPageKey.isNullOrBlank() }?.nextPageKey,
            source = "WEB_HOME",
        )
    }
}
