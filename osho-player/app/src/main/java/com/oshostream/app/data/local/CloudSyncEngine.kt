package com.oshostream.app.data.local

import android.content.Context
import android.os.Build
import androidx.room.withTransaction
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.remote.SupabaseClient
import com.oshostream.app.player.ClarityPreset
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class CloudSyncResult(
  val success: Boolean,
  val pushedCount: Int = 0,
  val pulledCount: Int = 0,
  val error: String? = null,
)

@Serializable
private data class SyncedSettingsPayload(
  val smartRewindEnabled: Boolean = true,
  val shakeToExtendSleepEnabled: Boolean = true,
  val centeredMonoEnabled: Boolean = false,
  val outputAwareClarityEnabled: Boolean = false,
  val lastClarityPreset: String = "OFF",
  val wifiAutoDownloadNext2: Boolean = false,
  val autoCleanupCompletedDownloads: Boolean = false,
  val sleepChimeEnabled: Boolean = true,
  val defaultPlaybackSpeed: Float = 1.0f,
  val podcastDefaultSpeed: Float = 1.0f,
  val oshoDefaultSpeed: Float = 1.0f,
  val headsetSeekInsteadOfNext: Boolean = false,
  val streamQualityMode: String = "auto",
  val continuousPlayEnabled: Boolean = true,
  val skipBackSec: Int = 10,
  val skipForwardSec: Int = 30,
  val libraryTabKey: String = "all",
  val libraryGridView: Boolean = false,
  val librarySortKey: String = "recent",
  val loudnessMode: String = "off",
  val eqPresetName: String = "Flat",
  val eqBandsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
  val eqBandsDb10: List<Float> = List(10) { 0f },
  val autoEqDeviceName: String = "",
  val trimSilenceMode: String = "OFF",
  val sponsorBlockEnabled: Boolean = true,
  val sponsorBlockCategories: String = "sponsor,selfpromo,interaction",
  val deArrowEnabled: Boolean = false,
  val subtitleTextSizeSp: Float = 16f,
  val subtitleBgAlpha: Float = 0.72f,
  val waveformScrubberEnabled: Boolean = true,
  val videoSubtitlesEnabled: Boolean = false,
  val largerMiniPlayerVideo: Boolean = false,
  val pipEnabled: Boolean = true,
  val liveCapsuleEnabled: Boolean = false,
  val preferVideoMode: Boolean = false,
  val autoNormalizeSources: Boolean = true,
  val crossfadeSeconds: Int = 0,
  val sleepFadeOutSeconds: Int = 15,
  val rememberPerSeriesSpeed: Boolean = true,
  val downloadQualityMode: String = "standard",
  val pinnedSearchQueries: List<String> = emptyList(),
  val hasCompletedOnboarding: Boolean = false,
  val onboardingLanguage: String = "all",
  val onboardingThemesCsv: String = "",
  val onboardingAttentionMs: Long = 1_800_000L,
  val onboardingFormatsCsv: String = "audio,video",
  val explorationRatioMode: String = "balanced",
  val wifiGenreSweepsEnabled: Boolean = true,
  val hiddenHomeShelvesCsv: String = "",
  val updatedAt: Long = 0L,
)

@Serializable
private data class SyncedPlayerSnapshotPayload(
  val queue: List<DiscourseEpisode> = emptyList(),
  val manualQueueSlugsCsv: String = "",
  val repeatMode: String = "OFF",
  val lastSourcePlaylistSlug: String = "",
  val lastSourcePlaylistTitle: String = "",
  val updatedAt: Long = 0L,
)

@Serializable
private data class SyncedProgressPayload(
  val episodeSlug: String,
  val seriesSlug: String,
  val seriesTitle: String,
  val episodeTitle: String,
  val imageUrl: String? = null,
  val audioUrl: String,
  val positionMs: Long,
  val durationMs: Long,
  val playbackSpeed: Float = 1.0f,
  val lastPlayedAt: Long = 0L,
  val isCompleted: Boolean = false,
  val sourcePlaylistSlug: String = "",
  val sourcePlaylistTitle: String = "",
  val lastHourBucket: Int = -1,
)

@Serializable
private data class SyncedSavedSeriesPayload(
  val seriesSlug: String,
  val title: String,
  val language: String,
  val episodeCount: Int,
  val imageUrl: String? = null,
  val savedAt: Long = 0L,
)

@Serializable
private data class SyncedFollowedChannelPayload(
  val channelId: String,
  val channelName: String,
  val channelUrl: String,
  val avatarUrl: String? = null,
  val followedAt: Long = 0L,
)

@Serializable
private data class SyncedBookmarkPayload(
  val episodeSlug: String,
  val episodeTitle: String,
  val seriesTitle: String,
  val timestampMs: Long,
  val note: String,
  val createdAt: Long = 0L,
)

@Serializable
private data class SyncedSeriesPrefsPayload(
  val seriesSlug: String,
  val customSpeed: Float? = null,
  val introSkipSec: Int = 0,
  val outroSkipSec: Int = 0,
  val autoDownloadNext: Boolean = false,
  val autoDeleteCompleted: Boolean = false,
  val notifyNewEpisodes: Boolean = false,
)

@Serializable
private data class SyncedGenreWeightPayload(
  val genreId: String,
  val preferenceMode: String = "NORMAL",
  val explicitWeight: Float = 1.0f,
  val updatedAt: Long = 0L,
)

@Serializable
private data class SyncedDislikedPayload(
  val targetKey: String,
  val kind: String = "series",
  val dismissedAt: Long = 0L,
)

@Serializable
private data class SyncedDownloadMetaPayload(
  val episodeSlug: String,
  val seriesSlug: String,
  val seriesTitle: String,
  val episodeTitle: String,
  val audioUrl: String,
  val durationMs: Long,
  val imageUrl: String? = null,
  val downloadedAt: Long = 0L,
  val deviceName: String = "",
)

@Serializable
private data class SyncedPlaylistTrackPayload(
  val episodeSlug: String,
  val seriesSlug: String,
  val seriesTitle: String,
  val episodeTitle: String,
  val durationText: String = "",
  val durationMs: Long = 0L,
  val audioUrl: String = "",
  val imageUrl: String? = null,
  val language: String = "hindi",
  val sourceType: String = "OSHO_WORLD",
  val creatorName: String = "",
  val positionOrder: Int = 0,
)

@Serializable
private data class SyncedPlaylistPayload(
  val playlistId: String,
  val name: String,
  val description: String = "",
  val coverImageUrl: String? = null,
  val sortOrderMode: String = "custom",
  val lastPlayedAt: Long = 0L,
  val isRoutineGenerated: Boolean = false,
  val createdAt: Long = 0L,
  val updatedAt: Long = 0L,
  val tracks: List<SyncedPlaylistTrackPayload> = emptyList(),
)

@Serializable
private data class SyncedListeningEventPayload(
  val episodeSlug: String,
  val seriesSlug: String,
  val language: String,
  val hourOfDay: Int,
  val durationMs: Long,
  val listenedMs: Long,
  val completed: Boolean,
  val recordedAt: Long,
  val signalType: String = "PLAY",
  val playbackSpeed: Float = 1.0f,
  val isVideoMode: Boolean = false,
  val outputRoute: String = "speaker",
  val rewindCount: Int = 0,
  val forwardJumpCount: Int = 0,
  val creatorKey: String = "",
)

/** Full two-way cloud sync engine backed by Supabase PostgreSQL + offline Room `sync_outbox`. */
class CloudSyncEngine(
  private val context: Context,
  private val dao: OshoDao,
  private val prefs: OshoPreferences,
  private val profileManager: ProfileManager,
  private val authSessionManager: AuthSessionManager,
  private val database: OshoDatabase? = null,
) {
  private val syncMutex = Mutex()
  private val supabase: SupabaseClient
    get() = authSessionManager.supabaseClient

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
  }

  @Volatile private var lastUploadedSyncStateAtMs: Long = 0L
  @Volatile private var lastProgressWorkerEnqueueAtMs: Long = 0L

  private val _syncEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
  val syncEvents: SharedFlow<Boolean> = _syncEvents.asSharedFlow()

  private val deviceLabel: String
    get() =
      listOf(Build.MANUFACTURER, Build.MODEL)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { "Android Device" }

  suspend fun enqueueMutation(
    entityType: String,
    entityKey: String,
    isDeleted: Boolean = false,
    forceImmediateWorker: Boolean = false,
  ) =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      dao.upsertOutbox(
        SyncOutboxEntity(
          outboxKey = "${entityType}::${entityKey}",
          entityType = entityType,
          entityKey = entityKey,
          isDeleted = isDeleted,
          updatedAt = now,
        )
      )
      runCatching {
        val count = dao.getPendingOutbox().size
        authSessionManager.updatePendingCount(count)
      }
      val state = authSessionManager.authState.value
      if (state.status == AuthStatus.SIGNED_IN && state.isConfigured) {
        val shouldEnqueue =
          shouldEnqueueSyncWorkerForMutation(
            entityType = entityType,
            forceImmediate = forceImmediateWorker,
            nowMs = now,
            lastProgressEnqueueMs = lastProgressWorkerEnqueueAtMs,
          )
        if (shouldEnqueue) {
          if (entityType == TYPE_PROGRESS) {
            lastProgressWorkerEnqueueAtMs = now
          }
          CloudSyncWorker.enqueueOneShot(context)
        }
      }
    }

  /** Explicitly flushes any debounced progress outbox entries immediately (e.g., pause / ON_STOP). */
  fun flushPendingProgressIfSignedIn() {
    val state = authSessionManager.authState.value
    if (state.status == AuthStatus.SIGNED_IN && state.isConfigured) {
      lastProgressWorkerEnqueueAtMs = System.currentTimeMillis()
      CloudSyncWorker.enqueueOneShot(context)
    }
  }

  suspend fun enqueueFullLocalSnapshot() =
    withContext(Dispatchers.IO) {
      val outbox = mutableListOf<SyncOutboxEntity>()
      val now = System.currentTimeMillis()

      dao.getAllProgressList().forEach {
        outbox +=
          SyncOutboxEntity(
            "${TYPE_PROGRESS}::${it.episodeSlug}",
            TYPE_PROGRESS,
            it.episodeSlug,
            false,
            now,
          )
      }
      dao.getSavedSeriesList().forEach {
        outbox +=
          SyncOutboxEntity(
            "${TYPE_SAVED_SERIES}::${it.seriesSlug}",
            TYPE_SAVED_SERIES,
            it.seriesSlug,
            false,
            now,
          )
      }
      dao.getFollowedChannelsList().forEach {
        outbox +=
          SyncOutboxEntity(
            "${TYPE_FOLLOWED_CHANNEL}::${it.channelId}",
            TYPE_FOLLOWED_CHANNEL,
            it.channelId,
            false,
            now,
          )
      }
      dao.getAllBookmarksList().forEach {
        val key = bookmarkKey(it.episodeSlug, it.timestampMs)
        outbox += SyncOutboxEntity("${TYPE_BOOKMARK}::$key", TYPE_BOOKMARK, key, false, now)
      }
      dao.getPinnedItemsList().forEach {
        outbox += SyncOutboxEntity("${TYPE_PIN}::${it.itemKey}", TYPE_PIN, it.itemKey, false, now)
      }
      dao.getAllSeriesPlaybackPrefsList().forEach {
        outbox +=
          SyncOutboxEntity(
            "${TYPE_SERIES_PREFS}::${it.seriesSlug}",
            TYPE_SERIES_PREFS,
            it.seriesSlug,
            false,
            now,
          )
      }
      dao.getUserGenreWeightsList().forEach {
        outbox +=
          SyncOutboxEntity(
            "${TYPE_GENRE_WEIGHT}::${it.genreId}",
            TYPE_GENRE_WEIGHT,
            it.genreId,
            false,
            now,
          )
      }
      dao.getDislikedEntitiesList().forEach {
        outbox +=
          SyncOutboxEntity(
            "${TYPE_DISLIKED}::${it.targetKey}",
            TYPE_DISLIKED,
            it.targetKey,
            false,
            now,
          )
      }
      dao.getSearchHistoryList().take(60).forEach {
        outbox +=
          SyncOutboxEntity(
            "${TYPE_SEARCH_HISTORY}::${it.queryText}",
            TYPE_SEARCH_HISTORY,
            it.queryText,
            false,
            now,
          )
      }
      dao.getAllDownloadsList().forEach {
        outbox +=
          SyncOutboxEntity(
            "${TYPE_DOWNLOAD_META}::${it.episodeSlug}",
            TYPE_DOWNLOAD_META,
            it.episodeSlug,
            false,
            now,
          )
      }
      dao.getAllPlaylistsList().forEach {
        outbox +=
          SyncOutboxEntity(
            "${TYPE_PLAYLIST}::${it.playlistId}",
            TYPE_PLAYLIST,
            it.playlistId,
            false,
            now,
          )
      }
      val cutoff90d = now - TimeUnit.DAYS.toMillis(90L)
      dao
        .getListeningEventsExpanded(limit = 1000)
        .filter { it.recordedAt >= cutoff90d }
        .distinctBy { eventUid(it.recordedAt, it.episodeSlug) }
        .take(500)
        .forEach { ev ->
          val uid = eventUid(ev.recordedAt, ev.episodeSlug)
          outbox += SyncOutboxEntity("${TYPE_EVENT}::$uid", TYPE_EVENT, uid, false, now)
        }
      outbox += SyncOutboxEntity("${TYPE_SETTINGS}::global", TYPE_SETTINGS, "global", false, now)
      outbox +=
        SyncOutboxEntity(
          "${TYPE_PLAYER_SNAPSHOT}::global",
          TYPE_PLAYER_SNAPSHOT,
          "global",
          false,
          now,
        )
      outbox += SyncOutboxEntity("${TYPE_PROFILE}::global", TYPE_PROFILE, "global", false, now)

      if (outbox.isNotEmpty()) {
        outbox.chunked(200).forEach { dao.upsertOutboxList(it) }
        authSessionManager.updatePendingCount(dao.getPendingOutbox().size)
      }
    }

  suspend fun hasSubstantialLocalGuestData(): Boolean =
    withContext(Dispatchers.IO) {
      if (dao.getSavedSeriesList().isNotEmpty()) return@withContext true
      if (dao.getFollowedChannelsList().isNotEmpty()) return@withContext true
      if (dao.getAllPlaylistsList().isNotEmpty()) return@withContext true
      if (dao.getAllBookmarksList().isNotEmpty()) return@withContext true
      val prog = dao.getAllProgressList()
      if (prog.size >= 2) return@withContext true
      if (prog.any { it.positionMs >= 15_000L || it.isCompleted }) return@withContext true
      false
    }

  suspend fun verifyCloudReadableForReplace(): CloudSyncResult =
    withContext(Dispatchers.IO) {
      val state = authSessionManager.authState.value
      if (state.status != AuthStatus.SIGNED_IN || !state.isConfigured || state.userId.isBlank()) {
        return@withContext CloudSyncResult(
          success = false,
          error = "Sign in before replacing local data",
        )
      }
      val token =
        authSessionManager.ensureValidAccessToken()
          ?: return@withContext CloudSyncResult(
            success = false,
            error = "Session expired — sign in again before replacing local data",
          )
      runCatching {
          supabase
            .selectRows(token, "user_sync_state", "user_id=eq.${state.userId}&limit=1")
            .getOrThrow()
          CloudSyncResult(success = true)
        }
        .getOrElse { err ->
          CloudSyncResult(
            success = false,
            error =
              if (err.isConnectivityFailure()) {
                "Cloud unreachable right now — local library was kept safely"
              } else {
                err.message ?: "Could not reach cloud account"
              },
          )
        }
    }

  suspend fun wipeLocalAccountDataForReplace() =
    withContext(Dispatchers.IO) {
      dao.wipeLocalUserLibrary()
      prefs.savedQueueJson = ""
      prefs.savedManualQueueSlugsCsv = ""
      authSessionManager.lastSyncWatermarkMs = 0L
      authSessionManager.updatePendingCount(0)
    }

  suspend fun syncNow(
    forceFullPull: Boolean = false,
    preferCloudOverLocal: Boolean = false,
    enqueueWorkerOnFailure: Boolean = true,
  ): CloudSyncResult =
    syncMutex.withLock {
      val state = authSessionManager.authState.value
      if (state.status != AuthStatus.SIGNED_IN || !state.isConfigured) {
        return@withLock CloudSyncResult(success = false, error = "Sign in to sync across devices")
      }
      val token =
        authSessionManager.ensureValidAccessToken()
          ?: return@withLock CloudSyncResult(
            success = false,
            error = "Session expired — please sign in again",
          )
      val userId = state.userId
      if (userId.isBlank()) {
        return@withLock CloudSyncResult(success = false, error = "Missing account id")
      }

      authSessionManager.updateSyncState(SyncStatus.SYNCING, error = null)
      return@withLock withContext(Dispatchers.IO) {
        runCatching {
            var pushed = 0
            val initialOutbox = dao.getPendingOutbox()
            if (initialOutbox.isNotEmpty()) {
              pushed += pushOutboxItems(token, userId, initialOutbox)
            } else if (authSessionManager.lastSyncWatermarkMs == 0L && !preferCloudOverLocal) {
              enqueueFullLocalSnapshot()
              val seeded = dao.getPendingOutbox()
              if (seeded.isNotEmpty()) {
                pushed += pushOutboxItems(token, userId, seeded)
              }
            }

            // Drain any mutations queued while initial push was in flight
            val stragglers = dao.getPendingOutbox()
            if (stragglers.isNotEmpty()) {
              pushed += pushOutboxItems(token, userId, stragglers)
            }

            val watermark =
              if (forceFullPull || authSessionManager.lastSyncWatermarkMs == 0L) 0L
              else (authSessionManager.lastSyncWatermarkMs - WATERMARK_OVERLAP_MS).coerceAtLeast(0L)

            val pullOutcome =
              pullRemoteUpdates(
                accessToken = token,
                userId = userId,
                sinceMs = watermark,
                preferCloudOverLocal = preferCloudOverLocal,
              )

            val remaining = dao.getPendingOutbox().size
            authSessionManager.lastSyncWatermarkMs = System.currentTimeMillis()
            authSessionManager.updateSyncState(
              status = SyncStatus.SYNCED,
              error = null,
              pendingOutboxCount = remaining,
            )
            if (pullOutcome.pulledCount > 0 || pullOutcome.recommendationsChanged) {
              _syncEvents.tryEmit(pullOutcome.recommendationsChanged)
            }
            CloudSyncResult(
              success = true,
              pushedCount = pushed,
              pulledCount = pullOutcome.pulledCount,
            )
          }
          .getOrElse { err ->
            val remaining = runCatching { dao.getPendingOutbox().size }.getOrDefault(0)
            val offlineLike = err.isConnectivityFailure()
            val friendlyMessage =
              if (offlineLike) {
                if (remaining > 0) {
                  "Cloud unreachable — $remaining change${if (remaining == 1) "" else "s"} safely queued on device"
                } else {
                  "Waiting for cloud connection"
                }
              } else {
                err.message ?: "Sync failed"
              }
            authSessionManager.updateSyncState(
              status = if (offlineLike) SyncStatus.OFFLINE_QUEUED else SyncStatus.ERROR,
              error = friendlyMessage,
              pendingOutboxCount = remaining,
            )
            if (enqueueWorkerOnFailure && (remaining > 0 || offlineLike)) {
              CloudSyncWorker.enqueueOneShot(context)
            }
            CloudSyncResult(success = false, error = friendlyMessage)
          }
      }
    }

  private fun Throwable.isConnectivityFailure(): Boolean {
    var cur: Throwable? = this
    var depth = 0
    while (cur != null && depth < 8) {
      if (
        cur is UnknownHostException ||
          cur is ConnectException ||
          cur is SocketTimeoutException ||
          cur is NoRouteToHostException ||
          cur is SocketException
      ) {
        return true
      }
      val msg = cur.message.orEmpty()
      if (
        msg.contains("Unable to resolve host", ignoreCase = true) ||
          msg.contains("No address associated with hostname", ignoreCase = true) ||
          msg.contains("timeout", ignoreCase = true) ||
          msg.contains("Failed to connect", ignoreCase = true) ||
          msg.contains("ConnectException", ignoreCase = true)
      ) {
        return true
      }
      cur = cur.cause
      depth++
    }
    return false
  }

  private suspend fun pushOutboxItems(
    accessToken: String,
    userId: String,
    outbox: List<SyncOutboxEntity>,
  ): Int {
    var count = 0
    val byType = outbox.groupBy { it.entityType }

    suspend fun clearOutboxBatch(keys: List<String>) {
      if (keys.isEmpty()) return
      dao.deleteOutboxKeys(keys)
      runCatching { authSessionManager.updatePendingCount(dao.getPendingOutbox().size) }
    }

    // 1. Profile metadata
    byType[TYPE_PROFILE]?.let { profileMuts ->
      val row = buildJsonObject {
        put("user_id", userId)
        put("email", authSessionManager.authState.value.email)
        put("display_name", authSessionManager.authState.value.displayName)
        put(
          "sub_profiles_json",
          JsonArray(
            profileManager.getProfiles().map { prof ->
              buildJsonObject {
                put("id", prof.id)
                put("name", prof.name)
                put("initials", prof.initials)
                put("createdAt", prof.createdAtMs)
                put("isDefault", prof.isDefault)
              }
            }
          ),
        )
        put("updated_at", System.currentTimeMillis())
      }
      supabase
        .upsertRows(accessToken, "user_profiles", JsonArray(listOf(row)), "user_id")
        .getOrThrow()
      clearOutboxBatch(profileMuts.map { it.outboxKey })
      count++
    }

    // 2. Playback Progress
    byType[TYPE_PROGRESS]?.let { items ->
      val progMap = dao.getAllProgressList().associateBy { it.episodeSlug }
      val pairs = mutableListOf<Pair<JsonElement, String>>()
      val orphanKeys = mutableListOf<String>()
      items
        .distinctBy { it.entityKey }
        .forEach { mut ->
          val p = progMap[mut.entityKey]
          if (p == null) {
            orphanKeys += mut.outboxKey
            return@forEach
          }
          val payload =
            SyncedProgressPayload(
              episodeSlug = p.episodeSlug,
              seriesSlug = p.seriesSlug,
              seriesTitle = p.seriesTitle,
              episodeTitle = p.episodeTitle,
              imageUrl = p.imageUrl,
              audioUrl = p.audioUrl,
              positionMs = p.positionMs,
              durationMs = p.durationMs,
              playbackSpeed = p.playbackSpeed,
              lastPlayedAt = p.lastPlayedAt,
              isCompleted = p.isCompleted,
              sourcePlaylistSlug = p.sourcePlaylistSlug,
              sourcePlaylistTitle = p.sourcePlaylistTitle,
              lastHourBucket = p.lastHourBucket,
            )
          pairs +=
            buildJsonObject {
              put("user_id", userId)
              put("episode_slug", p.episodeSlug)
              put("payload", json.encodeToJsonElement(SyncedProgressPayload.serializer(), payload))
              put("updated_at", p.lastPlayedAt.coerceAtLeast(System.currentTimeMillis()))
            } to mut.outboxKey
        }
      pairs.chunked(80).forEach { chunk ->
        supabase
          .upsertRows(
            accessToken,
            "user_playback_progress",
            JsonArray(chunk.map { it.first }),
            "user_id,episode_slug",
          )
          .getOrThrow()
        clearOutboxBatch(chunk.map { it.second })
      }
      clearOutboxBatch(orphanKeys)
      count += pairs.size
    }

    // 3. Unified Library & Settings Items (query ONLY tables with pending outbox mutations)
    val libraryPairs = mutableListOf<Pair<JsonElement, String>>()
    val seenLibKeys = HashSet<Pair<String, String>>()
    val pendingTypes = byType.keys
    val savedMap =
      if (TYPE_SAVED_SERIES in pendingTypes) dao.getSavedSeriesList().associateBy { it.seriesSlug }
      else emptyMap()
    val channelMap =
      if (TYPE_FOLLOWED_CHANNEL in pendingTypes)
        dao.getFollowedChannelsList().associateBy { it.channelId }
      else emptyMap()
    val bookmarkMap =
      if (TYPE_BOOKMARK in pendingTypes)
        dao.getAllBookmarksList().associateBy { bookmarkKey(it.episodeSlug, it.timestampMs) }
      else emptyMap()
    val pinMap =
      if (TYPE_PIN in pendingTypes) dao.getPinnedItemsList().associateBy { it.itemKey }
      else emptyMap()
    val seriesPrefsMap =
      if (TYPE_SERIES_PREFS in pendingTypes)
        dao.getAllSeriesPlaybackPrefsList().associateBy { it.seriesSlug }
      else emptyMap()
    val dislikedMap =
      if (TYPE_DISLIKED in pendingTypes) dao.getDislikedEntitiesList().associateBy { it.targetKey }
      else emptyMap()
    val genreWeightMap =
      if (TYPE_GENRE_WEIGHT in pendingTypes)
        dao.getUserGenreWeightsList().associateBy { it.genreId }
      else emptyMap()
    val searchMap =
      if (TYPE_SEARCH_HISTORY in pendingTypes)
        dao.getSearchHistoryList().associateBy { it.queryText }
      else emptyMap()
    val downloadMap =
      if (TYPE_DOWNLOAD_META in pendingTypes)
        dao.getAllDownloadsList().associateBy { it.episodeSlug }
      else emptyMap()

    fun addLibraryRow(
      itemType: String,
      itemKey: String,
      outboxKey: String,
      deleted: Boolean,
      updatedAt: Long,
      payload: JsonElement,
    ) {
      if (!seenLibKeys.add(itemType to itemKey)) return
      libraryPairs +=
        buildJsonObject {
          put("user_id", userId)
          put("item_type", itemType)
          put("item_key", itemKey)
          put("payload", payload)
          put("deleted", deleted)
          put("updated_at", updatedAt)
        } to outboxKey
    }

    byType[TYPE_SAVED_SERIES]
      ?.distinctBy { it.entityKey }
      ?.forEach { mut ->
        val entity = savedMap[mut.entityKey]
        val deleted = mut.isDeleted || entity == null
        val payload =
          if (entity != null && !deleted) {
            json.encodeToJsonElement(
              SyncedSavedSeriesPayload.serializer(),
              SyncedSavedSeriesPayload(
                entity.seriesSlug,
                entity.title,
                entity.language,
                entity.episodeCount,
                entity.imageUrl,
                entity.savedAt,
              ),
            )
          } else JsonObject(emptyMap())
        addLibraryRow(
          TYPE_SAVED_SERIES,
          mut.entityKey,
          mut.outboxKey,
          deleted,
          mut.updatedAt,
          payload,
        )
      }

    byType[TYPE_FOLLOWED_CHANNEL]
      ?.distinctBy { it.entityKey }
      ?.forEach { mut ->
        val entity = channelMap[mut.entityKey]
        val deleted = mut.isDeleted || entity == null
        val payload =
          if (entity != null && !deleted) {
            json.encodeToJsonElement(
              SyncedFollowedChannelPayload.serializer(),
              SyncedFollowedChannelPayload(
                entity.channelId,
                entity.channelName,
                entity.channelUrl,
                entity.avatarUrl,
                entity.followedAt,
              ),
            )
          } else JsonObject(emptyMap())
        addLibraryRow(
          TYPE_FOLLOWED_CHANNEL,
          mut.entityKey,
          mut.outboxKey,
          deleted,
          mut.updatedAt,
          payload,
        )
      }

    byType[TYPE_BOOKMARK]
      ?.distinctBy { it.entityKey }
      ?.forEach { mut ->
        val entity = bookmarkMap[mut.entityKey]
        val deleted = mut.isDeleted || entity == null
        val payload =
          if (entity != null && !deleted) {
            json.encodeToJsonElement(
              SyncedBookmarkPayload.serializer(),
              SyncedBookmarkPayload(
                entity.episodeSlug,
                entity.episodeTitle,
                entity.seriesTitle,
                entity.timestampMs,
                entity.note,
                entity.createdAt,
              ),
            )
          } else JsonObject(emptyMap())
        addLibraryRow(TYPE_BOOKMARK, mut.entityKey, mut.outboxKey, deleted, mut.updatedAt, payload)
      }

    byType[TYPE_PIN]
      ?.distinctBy { it.entityKey }
      ?.forEach { mut ->
        val entity = pinMap[mut.entityKey]
        val deleted = mut.isDeleted || entity == null
        val payload =
          if (entity != null && !deleted) {
            buildJsonObject {
              put("itemKey", entity.itemKey)
              put("itemType", entity.itemType)
              put("pinnedAt", entity.pinnedAt)
            }
          } else JsonObject(emptyMap())
        addLibraryRow(TYPE_PIN, mut.entityKey, mut.outboxKey, deleted, mut.updatedAt, payload)
      }

    byType[TYPE_SERIES_PREFS]
      ?.distinctBy { it.entityKey }
      ?.forEach { mut ->
        val entity = seriesPrefsMap[mut.entityKey]
        val deleted = mut.isDeleted || entity == null
        val payload =
          if (entity != null && !deleted) {
            json.encodeToJsonElement(
              SyncedSeriesPrefsPayload.serializer(),
              SyncedSeriesPrefsPayload(
                entity.seriesSlug,
                entity.customSpeed,
                entity.introSkipSec,
                entity.outroSkipSec,
                entity.autoDownloadNext,
                entity.autoDeleteCompleted,
                entity.notifyNewEpisodes,
              ),
            )
          } else JsonObject(emptyMap())
        addLibraryRow(
          TYPE_SERIES_PREFS,
          mut.entityKey,
          mut.outboxKey,
          deleted,
          mut.updatedAt,
          payload,
        )
      }

    byType[TYPE_DISLIKED]
      ?.distinctBy { it.entityKey }
      ?.forEach { mut ->
        val entity = dislikedMap[mut.entityKey]
        val deleted = mut.isDeleted || entity == null
        val payload =
          if (entity != null && !deleted) {
            json.encodeToJsonElement(
              SyncedDislikedPayload.serializer(),
              SyncedDislikedPayload(entity.targetKey, entity.kind, entity.dismissedAt),
            )
          } else JsonObject(emptyMap())
        addLibraryRow(TYPE_DISLIKED, mut.entityKey, mut.outboxKey, deleted, mut.updatedAt, payload)
      }

    byType[TYPE_GENRE_WEIGHT]
      ?.distinctBy { it.entityKey }
      ?.forEach { mut ->
        val entity = genreWeightMap[mut.entityKey]
        val deleted = mut.isDeleted || entity == null
        val payload =
          if (entity != null && !deleted) {
            json.encodeToJsonElement(
              SyncedGenreWeightPayload.serializer(),
              SyncedGenreWeightPayload(
                entity.genreId,
                entity.preferenceMode,
                entity.explicitWeight,
                entity.updatedAt,
              ),
            )
          } else JsonObject(emptyMap())
        addLibraryRow(
          TYPE_GENRE_WEIGHT,
          mut.entityKey,
          mut.outboxKey,
          deleted,
          mut.updatedAt,
          payload,
        )
      }

    byType[TYPE_SEARCH_HISTORY]
      ?.distinctBy { it.entityKey }
      ?.forEach { mut ->
        val entity = searchMap[mut.entityKey]
        val deleted = mut.isDeleted || entity == null
        val payload =
          if (entity != null && !deleted) {
            buildJsonObject {
              put("queryText", entity.queryText)
              put("searchedAt", entity.searchedAt)
            }
          } else JsonObject(emptyMap())
        addLibraryRow(
          TYPE_SEARCH_HISTORY,
          mut.entityKey,
          mut.outboxKey,
          deleted,
          mut.updatedAt,
          payload,
        )
      }

    byType[TYPE_DOWNLOAD_META]
      ?.distinctBy { it.entityKey }
      ?.forEach { mut ->
        val entity = downloadMap[mut.entityKey]
        val deleted = mut.isDeleted || entity == null
        val payload =
          if (entity != null && !deleted) {
            json.encodeToJsonElement(
              SyncedDownloadMetaPayload.serializer(),
              SyncedDownloadMetaPayload(
                entity.episodeSlug,
                entity.seriesSlug,
                entity.seriesTitle,
                entity.episodeTitle,
                entity.audioUrl,
                entity.durationMs,
                entity.imageUrl,
                entity.downloadedAt,
                deviceLabel,
              ),
            )
          } else JsonObject(emptyMap())
        addLibraryRow(
          TYPE_DOWNLOAD_META,
          mut.entityKey,
          mut.outboxKey,
          deleted,
          mut.updatedAt,
          payload,
        )
      }

    libraryPairs.chunked(80).forEach { chunk ->
      supabase
        .upsertRows(
          accessToken,
          "user_library_items",
          JsonArray(chunk.map { it.first }),
          "user_id,item_type,item_key",
        )
        .getOrThrow()
      clearOutboxBatch(chunk.map { it.second })
    }
    count += libraryPairs.size

    // 4. Custom Playlists & Ordered Tracks
    byType[TYPE_PLAYLIST]
      ?.distinctBy { it.entityKey }
      ?.let { plMuts ->
        val playlistsById = dao.getAllPlaylistsList().associateBy { it.playlistId }
        val plPairs = mutableListOf<Pair<JsonElement, String>>()
        plMuts.forEach { mut ->
          val pl = playlistsById[mut.entityKey]
          val deleted = mut.isDeleted || pl == null
          val payload =
            if (pl != null && !deleted) {
              val tracks =
                dao.getTracksForPlaylist(pl.playlistId).map { t ->
                  SyncedPlaylistTrackPayload(
                    episodeSlug = t.episodeSlug,
                    seriesSlug = t.seriesSlug,
                    seriesTitle = t.seriesTitle,
                    episodeTitle = t.episodeTitle,
                    durationText = t.durationText,
                    durationMs = t.durationMs,
                    audioUrl = t.audioUrl,
                    imageUrl = t.imageUrl,
                    language = t.language,
                    sourceType = t.sourceType,
                    creatorName = t.creatorName,
                    positionOrder = t.positionOrder,
                  )
                }
              json.encodeToJsonElement(
                SyncedPlaylistPayload.serializer(),
                SyncedPlaylistPayload(
                  playlistId = pl.playlistId,
                  name = pl.name,
                  description = pl.description,
                  coverImageUrl = pl.coverImageUrl,
                  sortOrderMode = pl.sortOrderMode,
                  lastPlayedAt = pl.lastPlayedAt,
                  isRoutineGenerated = pl.isRoutineGenerated,
                  createdAt = pl.createdAt,
                  updatedAt = pl.updatedAt,
                  tracks = tracks,
                ),
              )
            } else JsonObject(emptyMap())
          plPairs +=
            buildJsonObject {
              put("user_id", userId)
              put("playlist_id", mut.entityKey)
              put("payload", payload)
              put("deleted", deleted)
              put("updated_at", mut.updatedAt)
            } to mut.outboxKey
        }
        plPairs.chunked(40).forEach { chunk ->
          supabase
            .upsertRows(
              accessToken,
              "user_playlists",
              JsonArray(chunk.map { it.first }),
              "user_id,playlist_id",
            )
            .getOrThrow()
          clearOutboxBatch(chunk.map { it.second })
        }
        count += plPairs.size
      }

    // 5. Listening Events (last 90 days) — strictly deduplicated per (user_id, event_uid)
    byType[TYPE_EVENT]
      ?.distinctBy { it.entityKey }
      ?.let { evtMuts ->
        val outboxByUid = evtMuts.associate { it.entityKey to it.outboxKey }
        val allEvents = dao.getListeningEventsExpanded(limit = 1000)
        val dedupedEvents = deduplicateListeningEventsForUpsert(allEvents, outboxByUid.keys)
        val matchedUids = HashSet<String>(dedupedEvents.size)
        val pairs =
          dedupedEvents.map { ev ->
            val uid = eventUid(ev.recordedAt, ev.episodeSlug)
            matchedUids += uid
            val payload =
              SyncedListeningEventPayload(
                episodeSlug = ev.episodeSlug,
                seriesSlug = ev.seriesSlug,
                language = ev.language,
                hourOfDay = ev.hourOfDay,
                durationMs = ev.durationMs,
                listenedMs = ev.listenedMs,
                completed = ev.completed,
                recordedAt = ev.recordedAt,
                signalType = ev.signalType,
                playbackSpeed = ev.playbackSpeed,
                isVideoMode = ev.isVideoMode,
                outputRoute = ev.outputRoute,
                rewindCount = ev.rewindCount,
                forwardJumpCount = ev.forwardJumpCount,
                creatorKey = ev.creatorKey,
              )
            buildJsonObject {
              put("user_id", userId)
              put("event_uid", uid)
              put(
                "payload",
                json.encodeToJsonElement(SyncedListeningEventPayload.serializer(), payload),
              )
              put("recorded_at", ev.recordedAt)
            } to (outboxByUid[uid] ?: "${TYPE_EVENT}::$uid")
          }
        pairs.chunked(100).forEach { chunk ->
          supabase
            .upsertRows(
              accessToken,
              "user_listening_events",
              JsonArray(chunk.map { it.first }),
              "user_id,event_uid",
            )
            .getOrThrow()
          clearOutboxBatch(chunk.map { it.second })
        }
        val orphanEventKeys = evtMuts.filter { it.entityKey !in matchedUids }.map { it.outboxKey }
        clearOutboxBatch(orphanEventKeys)
        count += pairs.size
      }

    // 6. Global App Settings + Active Player Queue Snapshot
    if (byType.containsKey(TYPE_SETTINGS) || byType.containsKey(TYPE_PLAYER_SNAPSHOT)) {
      val homePrefs = context.getSharedPreferences(prefs.prefsName, Context.MODE_PRIVATE)
      val now = System.currentTimeMillis()
      val settingsPayload =
        SyncedSettingsPayload(
          smartRewindEnabled = prefs.smartRewindEnabled,
          shakeToExtendSleepEnabled = prefs.shakeToExtendSleepEnabled,
          centeredMonoEnabled = prefs.centeredMonoEnabled,
          outputAwareClarityEnabled = prefs.outputAwareClarityEnabled,
          lastClarityPreset = prefs.lastClarityPreset.name,
          wifiAutoDownloadNext2 = prefs.wifiAutoDownloadNext2,
          autoCleanupCompletedDownloads = prefs.autoCleanupCompletedDownloads,
          sleepChimeEnabled = prefs.sleepChimeEnabled,
          defaultPlaybackSpeed = prefs.defaultPlaybackSpeed,
          podcastDefaultSpeed = prefs.podcastDefaultSpeed,
          oshoDefaultSpeed = prefs.oshoDefaultSpeed,
          headsetSeekInsteadOfNext = prefs.headsetSeekInsteadOfNext,
          streamQualityMode = prefs.streamQualityMode,
          continuousPlayEnabled = prefs.continuousPlayEnabled,
          skipBackSec = prefs.skipBackSec,
          skipForwardSec = prefs.skipForwardSec,
          libraryTabKey = prefs.libraryTabKey,
          libraryGridView = prefs.libraryGridView,
          librarySortKey = prefs.librarySortKey,
          loudnessMode = prefs.loudnessMode,
          eqPresetName = prefs.eqPresetName,
          eqBandsDb = prefs.eqBandsDb,
          eqBandsDb10 = prefs.eqBandsDb10,
          autoEqDeviceName = prefs.autoEqDeviceName.orEmpty(),
          trimSilenceMode = prefs.trimSilenceMode,
          sponsorBlockEnabled = prefs.sponsorBlockEnabled,
          sponsorBlockCategories = prefs.sponsorBlockCategories.joinToString(","),
          deArrowEnabled = prefs.deArrowEnabled,
          subtitleTextSizeSp = prefs.subtitleTextSizeSp,
          subtitleBgAlpha = prefs.subtitleBgAlpha,
          waveformScrubberEnabled = prefs.waveformScrubberEnabled,
          videoSubtitlesEnabled = prefs.videoSubtitlesEnabled,
          largerMiniPlayerVideo = prefs.largerMiniPlayerVideo,
          pipEnabled = prefs.pipEnabled,
          liveCapsuleEnabled = prefs.liveCapsuleEnabled,
          preferVideoMode = prefs.preferVideoMode,
          autoNormalizeSources = prefs.autoNormalizeSources,
          crossfadeSeconds = prefs.crossfadeSeconds,
          sleepFadeOutSeconds = prefs.sleepFadeOutSeconds,
          rememberPerSeriesSpeed = prefs.rememberPerSeriesSpeed,
          downloadQualityMode = prefs.downloadQualityMode,
          pinnedSearchQueries = prefs.pinnedSearchQueries,
          hasCompletedOnboarding = prefs.hasCompletedOnboarding,
          onboardingLanguage = prefs.onboardingLanguage,
          onboardingThemesCsv = prefs.onboardingThemesCsv,
          onboardingAttentionMs = prefs.onboardingAttentionMs,
          onboardingFormatsCsv = prefs.onboardingFormatsCsv,
          explorationRatioMode = prefs.explorationRatioMode,
          wifiGenreSweepsEnabled = prefs.wifiGenreSweepsEnabled,
          hiddenHomeShelvesCsv = homePrefs.getString("hidden_home_shelves", "") ?: "",
          updatedAt = now,
        )
      val savedQueue =
        runCatching {
            val raw = prefs.savedQueueJson
            if (raw.isBlank()) emptyList() else json.decodeFromString<List<DiscourseEpisode>>(raw)
          }
          .getOrDefault(emptyList())
      val snapshotPayload =
        SyncedPlayerSnapshotPayload(
          queue = savedQueue.take(15),
          manualQueueSlugsCsv = prefs.savedManualQueueSlugsCsv,
          repeatMode = prefs.savedRepeatMode,
          lastSourcePlaylistSlug = prefs.lastActiveSourcePlaylistSlug,
          lastSourcePlaylistTitle = prefs.lastActiveSourcePlaylistTitle,
          updatedAt = now,
        )
      val row = buildJsonObject {
        put("user_id", userId)
        put(
          "settings_json",
          json.encodeToJsonElement(SyncedSettingsPayload.serializer(), settingsPayload),
        )
        put(
          "player_snapshot_json",
          json.encodeToJsonElement(SyncedPlayerSnapshotPayload.serializer(), snapshotPayload),
        )
        put("last_device_name", deviceLabel)
        put("updated_at", now)
      }
      supabase
        .upsertRows(accessToken, "user_sync_state", JsonArray(listOf(row)), "user_id")
        .getOrThrow()
      lastUploadedSyncStateAtMs = now
      val stateOutboxKeys =
        (byType[TYPE_SETTINGS].orEmpty() + byType[TYPE_PLAYER_SNAPSHOT].orEmpty()).map {
          it.outboxKey
        }
      clearOutboxBatch(stateOutboxKeys)
      count++
    }

    return count
  }

  private data class PullOutcome(val pulledCount: Int, val recommendationsChanged: Boolean)

  private suspend fun <T> runInDbTransaction(block: suspend () -> T): T =
    if (database != null) database.withTransaction { block() } else block()

  private suspend fun pullRemoteUpdates(
    accessToken: String,
    userId: String,
    sinceMs: Long,
    preferCloudOverLocal: Boolean,
  ): PullOutcome {
    var totalPulled = 0
    var recChanged = false

    // Fetch all remote pages BEFORE opening the Room transaction so network I/O never holds a
    // SQLite write lock.
    val progFilter =
      if (sinceMs > 0L) "user_id=eq.$userId&updated_at=gt.$sinceMs&limit=1000"
      else "user_id=eq.$userId&limit=1000"
    val libFilter =
      if (sinceMs > 0L) "user_id=eq.$userId&updated_at=gt.$sinceMs&limit=1500"
      else "user_id=eq.$userId&limit=1500"
    val plFilter =
      if (sinceMs > 0L) "user_id=eq.$userId&updated_at=gt.$sinceMs&limit=200"
      else "user_id=eq.$userId&limit=200"
    val cutoff90d = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(90L)
    val evFilter =
      if (sinceMs > 0L) "user_id=eq.$userId&recorded_at=gt.$sinceMs&limit=500"
      else "user_id=eq.$userId&recorded_at=gt.$cutoff90d&limit=500"

    val progRows =
      supabase.selectRows(accessToken, "user_playback_progress", progFilter).getOrThrow()
    val libRows = supabase.selectRows(accessToken, "user_library_items", libFilter).getOrThrow()
    val plRows = supabase.selectRows(accessToken, "user_playlists", plFilter).getOrThrow()
    val evRows = supabase.selectRows(accessToken, "user_listening_events", evFilter).getOrThrow()
    val stateRows =
      supabase.selectRows(accessToken, "user_sync_state", "user_id=eq.$userId&limit=1").getOrThrow()

    runInDbTransaction {
    // 1. Pull Playback Progress
    if (progRows.isNotEmpty()) {
      val existingBySlug = dao.getAllProgressList().associateBy { it.episodeSlug }
      val toUpsert = mutableListOf<PlaybackProgressEntity>()
      progRows.forEach { el ->
        val obj = el.jsonObject
        val payloadEl = obj["payload"] ?: return@forEach
        val remote =
          runCatching { json.decodeFromJsonElement(SyncedProgressPayload.serializer(), payloadEl) }
            .getOrNull() ?: return@forEach
        val local = existingBySlug[remote.episodeSlug]
        if (preferCloudOverLocal || local == null || remote.lastPlayedAt > local.lastPlayedAt) {
          toUpsert +=
            PlaybackProgressEntity(
              episodeSlug = remote.episodeSlug,
              seriesSlug = remote.seriesSlug,
              seriesTitle = remote.seriesTitle,
              episodeTitle = remote.episodeTitle,
              imageUrl = remote.imageUrl,
              audioUrl = remote.audioUrl,
              positionMs = remote.positionMs,
              durationMs = remote.durationMs,
              playbackSpeed = remote.playbackSpeed,
              lastPlayedAt = remote.lastPlayedAt,
              isCompleted = remote.isCompleted,
              sourcePlaylistSlug = remote.sourcePlaylistSlug,
              sourcePlaylistTitle = remote.sourcePlaylistTitle,
              lastHourBucket = remote.lastHourBucket,
            )
        }
      }
      if (toUpsert.isNotEmpty()) {
        dao.upsertProgressList(toUpsert)
        totalPulled += toUpsert.size
        // Do NOT set recChanged = true on routine playback progress pulls — doing so wipes
        // homeRecCache + Room home feed cache and forces a full Home reload every sync cycle.
      }
    }

    // 2. Pull Unified Library Items (and apply Tombstones)
    if (libRows.isNotEmpty()) {
      val savedToInsert = mutableListOf<SavedSeriesEntity>()
      val channelsToInsert = mutableListOf<FollowedChannelEntity>()
      val existingBookmarks =
        dao.getAllBookmarksList().associateBy { bookmarkKey(it.episodeSlug, it.timestampMs) }
      val bookmarksToInsert = mutableListOf<BookmarkEntity>()
      val pinsToInsert = mutableListOf<PinnedLibraryItemEntity>()
      val prefsToInsert = mutableListOf<SeriesPlaybackPrefsEntity>()
      val genreWeightsToInsert = mutableListOf<UserGenreWeightEntity>()
      val dislikedToInsert = mutableListOf<DislikedRecommendationEntity>()
      val searchesToInsert = mutableListOf<SearchHistoryEntity>()

      libRows.forEach { el ->
        val obj = el.jsonObject
        val itemType = obj["item_type"]?.jsonPrimitive?.content ?: return@forEach
        val itemKey = obj["item_key"]?.jsonPrimitive?.content ?: return@forEach
        val deleted = obj["deleted"]?.jsonPrimitive?.booleanOrNull == true
        val payloadEl = obj["payload"] ?: JsonObject(emptyMap())
        totalPulled++

        when (itemType) {
          TYPE_SAVED_SERIES -> {
            if (deleted) dao.unsaveSeries(itemKey)
            else
              runCatching {
                  json.decodeFromJsonElement(SyncedSavedSeriesPayload.serializer(), payloadEl)
                }
                .getOrNull()
                ?.let { s ->
                  savedToInsert +=
                    SavedSeriesEntity(
                      s.seriesSlug,
                      s.title,
                      s.language,
                      s.episodeCount,
                      s.imageUrl,
                      s.savedAt,
                    )
                }
            recChanged = true
          }
          TYPE_FOLLOWED_CHANNEL -> {
            if (deleted) dao.unfollowChannel(itemKey)
            else
              runCatching {
                  json.decodeFromJsonElement(SyncedFollowedChannelPayload.serializer(), payloadEl)
                }
                .getOrNull()
                ?.let { c ->
                  channelsToInsert +=
                    FollowedChannelEntity(
                      c.channelId,
                      c.channelName,
                      c.channelUrl,
                      c.avatarUrl,
                      c.followedAt,
                    )
                }
            recChanged = true
          }
          TYPE_BOOKMARK -> {
            val cur = existingBookmarks[itemKey]
            if (deleted) {
              if (cur != null) dao.deleteBookmark(cur.id)
            } else {
              runCatching {
                  json.decodeFromJsonElement(SyncedBookmarkPayload.serializer(), payloadEl)
                }
                .getOrNull()
                ?.let { b ->
                  if (cur != null) {
                    if (cur.note != b.note) dao.updateBookmarkNote(cur.id, b.note)
                  } else {
                    bookmarksToInsert +=
                      BookmarkEntity(
                        episodeSlug = b.episodeSlug,
                        episodeTitle = b.episodeTitle,
                        seriesTitle = b.seriesTitle,
                        timestampMs = b.timestampMs,
                        note = b.note,
                        createdAt = b.createdAt,
                      )
                  }
                }
            }
          }
          TYPE_PIN -> {
            if (deleted) dao.unpinItem(itemKey)
            else
              runCatching {
                val po = payloadEl.jsonObject
                val t = po["itemType"]?.jsonPrimitive?.content ?: "series"
                val pa = po["pinnedAt"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()
                pinsToInsert += PinnedLibraryItemEntity(itemKey, t, pa)
              }
          }
          TYPE_SERIES_PREFS -> {
            if (!deleted) {
              runCatching {
                  json.decodeFromJsonElement(SyncedSeriesPrefsPayload.serializer(), payloadEl)
                }
                .getOrNull()
                ?.let { sp ->
                  prefsToInsert +=
                    SeriesPlaybackPrefsEntity(
                      sp.seriesSlug,
                      sp.customSpeed,
                      sp.introSkipSec,
                      sp.outroSkipSec,
                      sp.autoDownloadNext,
                      sp.autoDeleteCompleted,
                      sp.notifyNewEpisodes,
                    )
                }
            }
          }
          TYPE_GENRE_WEIGHT -> {
            if (deleted) dao.deleteUserGenreWeight(itemKey)
            else
              runCatching {
                  json.decodeFromJsonElement(SyncedGenreWeightPayload.serializer(), payloadEl)
                }
                .getOrNull()
                ?.let { gw ->
                  genreWeightsToInsert +=
                    UserGenreWeightEntity(
                      gw.genreId,
                      gw.preferenceMode,
                      gw.explicitWeight,
                      gw.updatedAt,
                    )
                }
            recChanged = true
          }
          TYPE_DISLIKED -> {
            if (deleted) dao.restoreRecommendation(itemKey)
            else
              runCatching {
                  json.decodeFromJsonElement(SyncedDislikedPayload.serializer(), payloadEl)
                }
                .getOrNull()
                ?.let { d ->
                  dislikedToInsert +=
                    DislikedRecommendationEntity(d.targetKey, d.kind, d.dismissedAt)
                }
            recChanged = true
          }
          TYPE_SEARCH_HISTORY -> {
            if (deleted) dao.deleteSearchHistory(itemKey)
            else
              runCatching {
                val so = payloadEl.jsonObject
                val q = so["queryText"]?.jsonPrimitive?.content ?: itemKey
                val ts = so["searchedAt"]?.jsonPrimitive?.longOrNull ?: System.currentTimeMillis()
                searchesToInsert += SearchHistoryEntity(q, ts)
              }
          }
        }
      }
      if (savedToInsert.isNotEmpty()) dao.saveSeriesList(savedToInsert)
      if (channelsToInsert.isNotEmpty()) dao.followChannelList(channelsToInsert)
      if (bookmarksToInsert.isNotEmpty()) dao.insertBookmarks(bookmarksToInsert)
      if (pinsToInsert.isNotEmpty()) dao.pinItems(pinsToInsert)
      if (prefsToInsert.isNotEmpty()) dao.upsertSeriesPlaybackPrefsList(prefsToInsert)
      if (genreWeightsToInsert.isNotEmpty()) dao.upsertUserGenreWeights(genreWeightsToInsert)
      if (dislikedToInsert.isNotEmpty()) dao.dismissRecommendationList(dislikedToInsert)
      if (searchesToInsert.isNotEmpty()) dao.upsertSearchHistoryList(searchesToInsert)
    }

    // 3. Pull Custom Playlists & Ordered Tracks
    if (plRows.isNotEmpty()) {
      val localPlaylists = dao.getAllPlaylistsList().associateBy { it.playlistId }
      val plToUpsert = mutableListOf<CustomPlaylistEntity>()
      plRows.forEach { el ->
        val obj = el.jsonObject
        val pid = obj["playlist_id"]?.jsonPrimitive?.content ?: return@forEach
        val deleted = obj["deleted"]?.jsonPrimitive?.booleanOrNull == true
        if (deleted) {
          dao.deletePlaylistWithTracks(pid)
          totalPulled++
        } else {
          val payloadEl = obj["payload"] ?: return@forEach
          val remote =
            runCatching {
                json.decodeFromJsonElement(SyncedPlaylistPayload.serializer(), payloadEl)
              }
              .getOrNull() ?: return@forEach
          val local = localPlaylists[pid]
          if (preferCloudOverLocal || local == null || remote.updatedAt > local.updatedAt) {
            plToUpsert +=
              CustomPlaylistEntity(
                playlistId = remote.playlistId,
                name = remote.name,
                description = remote.description,
                coverImageUrl = remote.coverImageUrl,
                sortOrderMode = remote.sortOrderMode,
                lastPlayedAt = remote.lastPlayedAt,
                isRoutineGenerated = remote.isRoutineGenerated,
                createdAt = remote.createdAt,
                updatedAt = remote.updatedAt,
              )
            val newTracks =
              remote.tracks.map { t ->
                PlaylistTrackEntity(
                  playlistId = remote.playlistId,
                  episodeSlug = t.episodeSlug,
                  seriesSlug = t.seriesSlug,
                  seriesTitle = t.seriesTitle,
                  episodeTitle = t.episodeTitle,
                  durationText = t.durationText,
                  durationMs = t.durationMs,
                  audioUrl = t.audioUrl,
                  imageUrl = t.imageUrl,
                  language = t.language,
                  sourceType = t.sourceType,
                  creatorName = t.creatorName,
                  positionOrder = t.positionOrder,
                )
              }
            dao.replacePlaylistTracks(pid, newTracks)
            totalPulled++
          }
        }
      }
      if (plToUpsert.isNotEmpty()) dao.upsertPlaylists(plToUpsert)
    }

    // 4. Pull 90-day Listening Events (merge missing timestamps cleanly)
    if (evRows.isNotEmpty()) {
      val existingUids =
        dao
          .getListeningEventsExpanded(limit = 5000)
          .map { eventUid(it.recordedAt, it.episodeSlug) }
          .toHashSet()
      val toInsert = mutableListOf<ListeningEventEntity>()
      evRows.forEach { el ->
        val obj = el.jsonObject
        val uid = obj["event_uid"]?.jsonPrimitive?.content ?: return@forEach
        if (!existingUids.add(uid)) return@forEach
        val payloadEl = obj["payload"] ?: return@forEach
        val remote =
          runCatching {
              json.decodeFromJsonElement(SyncedListeningEventPayload.serializer(), payloadEl)
            }
            .getOrNull() ?: return@forEach
        toInsert +=
          ListeningEventEntity(
            episodeSlug = remote.episodeSlug,
            seriesSlug = remote.seriesSlug,
            language = remote.language,
            hourOfDay = remote.hourOfDay,
            durationMs = remote.durationMs,
            listenedMs = remote.listenedMs,
            completed = remote.completed,
            recordedAt = remote.recordedAt,
            signalType = remote.signalType,
            playbackSpeed = remote.playbackSpeed,
            isVideoMode = remote.isVideoMode,
            outputRoute = remote.outputRoute,
            rewindCount = remote.rewindCount,
            forwardJumpCount = remote.forwardJumpCount,
            creatorKey = remote.creatorKey,
          )
      }
      if (toInsert.isNotEmpty()) {
        dao.insertListeningEvents(toInsert)
        totalPulled += toInsert.size
        recChanged = true
      }
    }

    } // end runInDbTransaction

    // 5. Pull App Settings & Active Queue Snapshot
    if (stateRows.isNotEmpty()) {
      val rowObj = stateRows.first().jsonObject
      val remoteUpdatedAt = rowObj["updated_at"]?.jsonPrimitive?.longOrNull ?: 0L
      val remoteDevice = rowObj["last_device_name"]?.jsonPrimitive?.content.orEmpty()
      val isOwnRecentEcho =
        !preferCloudOverLocal &&
          sinceMs > 0L &&
          remoteDevice == deviceLabel &&
          lastUploadedSyncStateAtMs > 0L &&
          kotlin.math.abs(remoteUpdatedAt - lastUploadedSyncStateAtMs) <= 5_000L
      if (
        !isOwnRecentEcho && (preferCloudOverLocal || sinceMs == 0L || remoteUpdatedAt > sinceMs)
      ) {
        rowObj["settings_json"]?.let { sEl ->
          runCatching { json.decodeFromJsonElement(SyncedSettingsPayload.serializer(), sEl) }
            .getOrNull()
            ?.let { s ->
              if (s.updatedAt > 0L) {
                applyRemoteSettings(s)
                totalPulled++
                recChanged = true
              }
            }
        }
        rowObj["player_snapshot_json"]?.let { pEl ->
          runCatching { json.decodeFromJsonElement(SyncedPlayerSnapshotPayload.serializer(), pEl) }
            .getOrNull()
            ?.let { snap ->
              if (
                snap.queue.isNotEmpty() &&
                  (preferCloudOverLocal ||
                    prefs.savedQueueJson.isBlank() ||
                    snap.updatedAt > sinceMs)
              ) {
                prefs.savedQueueJson = json.encodeToString(snap.queue)
                prefs.savedManualQueueSlugsCsv = snap.manualQueueSlugsCsv
                prefs.savedRepeatMode = snap.repeatMode
                if (snap.lastSourcePlaylistSlug.isNotBlank())
                  prefs.lastActiveSourcePlaylistSlug = snap.lastSourcePlaylistSlug
                if (snap.lastSourcePlaylistTitle.isNotBlank())
                  prefs.lastActiveSourcePlaylistTitle = snap.lastSourcePlaylistTitle
                totalPulled++
              }
            }
        }
      }
    }

    if (recChanged) {
      prefs.markRecommendationsDirty()
    }
    return PullOutcome(totalPulled, recChanged)
  }

  private fun applyRemoteSettings(s: SyncedSettingsPayload) {
    prefs.editBatch {
      putBoolean("smart_rewind", s.smartRewindEnabled)
      putBoolean("shake_sleep", s.shakeToExtendSleepEnabled)
      putBoolean("centered_mono", s.centeredMonoEnabled)
      putBoolean("output_aware_clarity", s.outputAwareClarityEnabled)
      val preset =
        runCatching { ClarityPreset.valueOf(s.lastClarityPreset) }.getOrDefault(ClarityPreset.OFF)
      putString("last_clarity_preset", preset.name)
      putBoolean("wifi_auto_dl_next2", s.wifiAutoDownloadNext2)
      putBoolean("auto_cleanup_dl", s.autoCleanupCompletedDownloads)
      putBoolean("sleep_chime", s.sleepChimeEnabled)
      putFloat("default_speed", s.defaultPlaybackSpeed)
      putFloat("podcast_default_speed", s.podcastDefaultSpeed)
      putFloat("osho_default_speed", s.oshoDefaultSpeed)
      putBoolean("headset_seek_instead_of_next", s.headsetSeekInsteadOfNext)
      putString("stream_quality", s.streamQualityMode)
      putBoolean("continuous_play", s.continuousPlayEnabled)
      putInt("skip_back_sec", s.skipBackSec)
      putInt("skip_forward_sec", s.skipForwardSec)
      putString("library_tab_key", s.libraryTabKey)
      putBoolean("library_grid_view", s.libraryGridView)
      putString("library_sort_key", s.librarySortKey)
      putString("loudness_mode", s.loudnessMode)
      putString("eq_preset_name", s.eqPresetName)
      if (s.eqBandsDb.size == 5) {
        putString(
          "eq_bands_csv",
          s.eqBandsDb.map { it.coerceIn(-12f, 12f) }.joinToString(","),
        )
      }
      if (s.eqBandsDb10.size == 10) {
        val padded = s.eqBandsDb10.map { it.coerceIn(-12f, 12f) }
        putString("eq_bands_10_csv", padded.joinToString(","))
        putString(
          "eq_bands_csv",
          listOf(padded[1], padded[3], padded[5], padded[7], padded[9]).joinToString(","),
        )
      }
      if (s.autoEqDeviceName.isBlank()) remove("autoeq_device_name")
      else putString("autoeq_device_name", s.autoEqDeviceName)
      putString("trim_silence_mode", s.trimSilenceMode)
      putBoolean("sponsor_block_enabled", s.sponsorBlockEnabled)
      putString(
        "sponsor_block_categories",
        s.sponsorBlockCategories
          .split(",")
          .map { it.trim() }
          .filter { it.isNotBlank() }
          .toSet()
          .joinToString(","),
      )
      putBoolean("dearrow_enabled", s.deArrowEnabled)
      putFloat("subtitle_text_size_sp", s.subtitleTextSizeSp.coerceIn(12f, 28f))
      putFloat("subtitle_bg_alpha", s.subtitleBgAlpha.coerceIn(0f, 0.95f))
      putBoolean("waveform_scrubber_enabled", s.waveformScrubberEnabled)
      putBoolean("video_subtitles_enabled", s.videoSubtitlesEnabled)
      putBoolean("larger_mini_player_video", s.largerMiniPlayerVideo)
      putBoolean("pip_enabled", s.pipEnabled)
      putBoolean("live_capsule_enabled", s.liveCapsuleEnabled)
      putBoolean("prefer_video_mode", s.preferVideoMode)
      putBoolean("auto_normalize_sources", s.autoNormalizeSources)
      putInt("crossfade_sec", s.crossfadeSeconds.coerceIn(0, 8))
      putInt("sleep_fade_out_sec", s.sleepFadeOutSeconds.coerceIn(0, 30))
      putBoolean("remember_per_series_speed", s.rememberPerSeriesSpeed)
      putString("download_quality_mode", s.downloadQualityMode)
      putString(
        "pinned_search_queries_v2",
        s.pinnedSearchQueries.distinct().joinToString("\u001F"),
      )
      if (s.hasCompletedOnboarding) {
        putBoolean("has_completed_onboarding", true)
      }
      putString("onboarding_language", s.onboardingLanguage)
      putString("onboarding_themes_csv", s.onboardingThemesCsv)
      putLong("onboarding_attention_ms", s.onboardingAttentionMs)
      putString("onboarding_formats_csv", s.onboardingFormatsCsv)
      putString("rec_exploration_mode", s.explorationRatioMode)
      putBoolean("wifi_genre_sweeps_enabled", s.wifiGenreSweepsEnabled)
      if (s.hiddenHomeShelvesCsv.isNotBlank()) {
        putString("hidden_home_shelves", s.hiddenHomeShelvesCsv)
      }
    }
  }

  companion object {
    const val TYPE_PROGRESS = "progress"
    const val TYPE_SAVED_SERIES = "saved_series"
    const val TYPE_FOLLOWED_CHANNEL = "followed_channel"
    const val TYPE_BOOKMARK = "bookmark"
    const val TYPE_PIN = "pin"
    const val TYPE_SERIES_PREFS = "series_prefs"
    const val TYPE_GENRE_WEIGHT = "genre_weight"
    const val TYPE_DISLIKED = "disliked"
    const val TYPE_SEARCH_HISTORY = "search_history"
    const val TYPE_DOWNLOAD_META = "download_meta"
    const val TYPE_PLAYLIST = "playlist"
    const val TYPE_EVENT = "listening_event"
    const val TYPE_SETTINGS = "settings"
    const val TYPE_PLAYER_SNAPSHOT = "player_snapshot"
    const val TYPE_PROFILE = "profile"

    const val PROGRESS_PUSH_DEBOUNCE_MS = 120_000L
    private const val WATERMARK_OVERLAP_MS = 300_000L

    /**
     * Determines whether a queued outbox mutation should trigger an immediate [CloudSyncWorker]
     * run. Routine [TYPE_PROGRESS] writes are debounced to [PROGRESS_PUSH_DEBOUNCE_MS] (2 min)
     * unless [forceImmediate] is set (e.g., pause, seek, track change, `ON_STOP`).
     */
    internal fun shouldEnqueueSyncWorkerForMutation(
      entityType: String,
      forceImmediate: Boolean,
      nowMs: Long,
      lastProgressEnqueueMs: Long,
    ): Boolean {
      if (forceImmediate || entityType != TYPE_PROGRESS) return true
      return lastProgressEnqueueMs <= 0L || (nowMs - lastProgressEnqueueMs) >= PROGRESS_PUSH_DEBOUNCE_MS
    }

    /**
     * Returns true if a remote pull should invalidate the Home recommendation cache. Routine
     * playback progress updates should NOT trigger a Home wipe/reload.
     */
    internal fun requiredOutboxTableKeys(pendingTypes: Set<String>): Set<String> =
      pendingTypes.intersect(
        setOf(
          TYPE_SAVED_SERIES,
          TYPE_FOLLOWED_CHANNEL,
          TYPE_BOOKMARK,
          TYPE_PIN,
          TYPE_SERIES_PREFS,
          TYPE_DISLIKED,
          TYPE_GENRE_WEIGHT,
          TYPE_SEARCH_HISTORY,
          TYPE_DOWNLOAD_META,
        )
      )

    fun bookmarkKey(episodeSlug: String, timestampMs: Long): String =
      "${episodeSlug}::${timestampMs}"

    fun eventUid(recordedAt: Long, episodeSlug: String): String {
      val digest =
        java.security.MessageDigest.getInstance("SHA-256")
          .digest(episodeSlug.toByteArray(Charsets.UTF_8))
      val hexPrefix =
        buildString(16) {
          for (i in 0 until 8) {
            val b = digest[i].toInt() and 0xFF
            append("0123456789abcdef"[b ushr 4])
            append("0123456789abcdef"[b and 0x0F])
          }
        }
      return "${recordedAt}_$hexPrefix"
    }

    internal fun deduplicateListeningEventsForUpsert(
      events: List<ListeningEventEntity>,
      allowedUids: Set<String>,
    ): List<ListeningEventEntity> {
      val seenUids = HashSet<String>(minOf(events.size, allowedUids.size.coerceAtLeast(16)))
      return events.filter { ev ->
        val uid = eventUid(ev.recordedAt, ev.episodeSlug)
        uid in allowedUids && seenUids.add(uid)
      }
    }
  }
}
