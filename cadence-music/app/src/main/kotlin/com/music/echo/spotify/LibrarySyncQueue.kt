package echo.music.iad1tya.spotify

import android.content.Context
import androidx.core.content.edit
import com.music.innertube.YouTube
import dagger.hilt.android.qualifiers.ApplicationContext
import echo.music.iad1tya.utils.reportException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline-safe, deduplicating pending mutation queue for remote Library actions
 * (YouTube Music playlist bookmarks, song likes, artist subscriptions, etc.).
 *
 * Latest intent wins per `(kind, targetId)` so toggling save/unsave offline collapses cleanly
 * into a single remote call when connectivity returns.
 */
@Singleton
class LibrarySyncQueue
@Inject
constructor(
  @ApplicationContext context: Context,
) {
  enum class Kind {
    YT_LIKE_PLAYLIST,
    YT_LIKE_SONG,
    YT_SUBSCRIBE_ARTIST,
  }

  data class PendingOp(
    val kind: Kind,
    val targetId: String,
    val desiredSaved: Boolean,
    val attempts: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
    val nextRetryAtMs: Long = 0L,
    val failed: Boolean = false,
    val accountKey: String? = null,
  )

  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  private val mutex = Mutex()

  private val prefsListener =
    android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
      if (key == KEY_OPS) {
        _pendingCount.value = loadOps().size
      }
    }

  private val _pendingCount = MutableStateFlow(loadOps().size)
  val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()

  init {
    prefs.registerOnSharedPreferenceChangeListener(prefsListener)
  }

  @Synchronized
  fun enqueue(kind: Kind, targetId: String, desiredSaved: Boolean, accountKey: String? = null) {
    enqueueStatic(appContext, kind, targetId, desiredSaved, accountKey)
    _pendingCount.value = countStatic(appContext)
  }

  suspend fun flush(forceRetryFailed: Boolean = false): Int =
    withContext(Dispatchers.IO) {
      flushStatic(appContext, forceRetryFailed = forceRetryFailed)
    }

  private val appContext: Context = context.applicationContext

  private fun loadOps(): List<PendingOp> =
    synchronized(queueLock) {
      val raw = prefs.getString(KEY_OPS, null) ?: return emptyList()
      return parseOps(raw)
    }

  private fun persist(ops: List<PendingOp>) =
    synchronized(queueLock) {
      prefs.edit { putString(KEY_OPS, serializeOps(ops)) }
      _pendingCount.value = ops.size
    }

  companion object {
    private const val PREFS_NAME = "library_sync_queue"
    private const val KEY_OPS = "pending_ops"
    private const val MAX_ATTEMPTS = 5
    private val staticMutex = Mutex()
    private val queueLock = Any()
    private val BACKOFF_MS = longArrayOf(30_000L, 120_000L, 600_000L, 1_800_000L, 7_200_000L)

    private fun parseOps(raw: String): List<PendingOp> =
      runCatching {
        val arr = JSONArray(raw)
        buildList(arr.length()) {
          for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val kind = runCatching { Kind.valueOf(obj.getString("kind")) }.getOrNull() ?: continue
            val id = obj.optString("targetId").takeIf { it.isNotBlank() } ?: continue
            add(
              PendingOp(
                kind = kind,
                targetId = id,
                desiredSaved = obj.optBoolean("desiredSaved", false),
                attempts = obj.optInt("attempts", 0),
                updatedAtMs = obj.optLong("updatedAtMs", 0L),
                nextRetryAtMs = obj.optLong("nextRetryAtMs", 0L),
                failed = obj.optBoolean("failed", false),
                accountKey = obj.optString("accountKey").takeIf { it.isNotBlank() },
              ),
            )
          }
        }
      }.getOrDefault(emptyList())

    private fun serializeOps(ops: List<PendingOp>): String {
      val out = JSONArray()
      ops.forEach { op ->
        out.put(
          JSONObject().apply {
            put("kind", op.kind.name)
            put("targetId", op.targetId)
            put("desiredSaved", op.desiredSaved)
            put("attempts", op.attempts)
            put("updatedAtMs", op.updatedAtMs)
            put("nextRetryAtMs", op.nextRetryAtMs)
            put("failed", op.failed)
            op.accountKey?.takeIf { it.isNotBlank() }?.let { put("accountKey", it) }
          },
        )
      }
      return out.toString()
    }

    private fun isPermanentHttpError(err: Throwable?): Boolean {
      val msg = err?.message.orEmpty()
      return msg.contains("HTTP 400") ||
        msg.contains("HTTP 403") ||
        msg.contains("HTTP 404") ||
        msg.contains("403 Forbidden", ignoreCase = true) ||
        msg.contains("404 Not Found", ignoreCase = true)
    }

    internal fun nextBackoffDelayMs(attemptsAfterFailure: Int): Long {
      val idx = (attemptsAfterFailure - 1).coerceIn(0, BACKOFF_MS.lastIndex)
      return BACKOFF_MS[idx]
    }

    /**
     * Thread-safe static helper for Compose screens / menus without injected [LibrarySyncQueue].
     * Deduplicates by `(kind, targetId)` so latest intent always wins.
     */
    fun enqueueStatic(
      context: Context,
      kind: Kind,
      targetId: String,
      desiredSaved: Boolean,
      accountKey: String? = null,
    ) {
      if (targetId.isBlank()) return
      synchronized(queueLock) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parseOps(prefs.getString(KEY_OPS, null) ?: "[]").toMutableList()
        current.removeAll { it.kind == kind && it.targetId == targetId }
        val resolvedAccount =
          accountKey
            ?: runCatching { echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.currentAccountHash() }
              .getOrNull()
              ?.takeIf { it.isNotBlank() && it != "signed_out" }
        current.add(
          PendingOp(
            kind = kind,
            targetId = targetId,
            desiredSaved = desiredSaved,
            attempts = 0,
            updatedAtMs = System.currentTimeMillis(),
            nextRetryAtMs = 0L,
            failed = false,
            accountKey = resolvedAccount,
          ),
        )
        prefs.edit { putString(KEY_OPS, serializeOps(current)) }
      }
    }

    fun removeStatic(context: Context, kind: Kind, targetId: String) {
      if (targetId.isBlank()) return
      synchronized(queueLock) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = parseOps(prefs.getString(KEY_OPS, null) ?: "[]")
        val filtered = current.filterNot { it.kind == kind && it.targetId == targetId }
        if (filtered.size != current.size) {
          prefs.edit { putString(KEY_OPS, serializeOps(filtered)) }
        }
      }
    }

    fun countStatic(context: Context): Int =
      synchronized(queueLock) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_OPS, null) ?: return 0
        parseOps(raw).size
      }

    fun failedCountStatic(context: Context): Int =
      synchronized(queueLock) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_OPS, null) ?: return 0
        parseOps(raw).count { it.failed }
      }

    /** Convenience entrypoint for Pull-to-Refresh & reconnect recovery (retries FAILED ops too). */
    suspend fun flushNow(context: Context, forceRetryFailed: Boolean = true): Int =
      flushStatic(context, forceRetryFailed = forceRetryFailed)

    /** Mutex-serialized flush with exponential backoff & account isolation — never drops new enqueues. */
    suspend fun flushStatic(
      context: Context,
      forceRetryFailed: Boolean = false,
      nowMs: Long = System.currentTimeMillis(),
      activeAccountKey: String? = null,
      executor: (suspend (PendingOp) -> Result<Unit>)? = null,
    ): Int =
      withContext(Dispatchers.IO) {
        staticMutex.withLock {
          val appCtx = context.applicationContext
          if (executor == null && YouTube.cookie.isNullOrBlank()) return@withLock 0
          val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          val opsSnapshot =
            synchronized(queueLock) {
              parseOps(prefs.getString(KEY_OPS, null) ?: "[]")
            }
          if (opsSnapshot.isEmpty()) return@withLock 0

          val resolvedActiveAccount =
            activeAccountKey
              ?: runCatching { echo.music.iad1tya.podcast.PodcastHomeSnapshotCache.currentAccountHash() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() && it != "signed_out" }

          var succeeded = 0
          val processedKeys = mutableSetOf<Pair<Kind, String>>()
          val updatedResults = mutableMapOf<Pair<Kind, String>, PendingOp>()

          for (op in opsSnapshot) {
            val opKey = op.kind to op.targetId
            // Drop cross-account ops so restored Account A queues never replay onto Account B.
            if (op.accountKey != null && resolvedActiveAccount != null && op.accountKey != resolvedActiveAccount) {
              processedKeys.add(opKey)
              continue
            }
            val due = forceRetryFailed || (!op.failed && nowMs >= op.nextRetryAtMs)
            if (!due) continue

            val result =
              if (executor != null) {
                executor(op)
              } else {
                runCatching {
                  when (op.kind) {
                    Kind.YT_LIKE_PLAYLIST ->
                      YouTube.likePlaylist(op.targetId, op.desiredSaved).getOrThrow()
                    Kind.YT_LIKE_SONG ->
                      YouTube.likeVideo(op.targetId, op.desiredSaved).getOrThrow()
                    Kind.YT_SUBSCRIBE_ARTIST ->
                      YouTube.subscribeChannel(op.targetId, op.desiredSaved).getOrThrow()
                  }
                  Unit
                }
              }
            processedKeys.add(opKey)
            if (result.isSuccess) {
              succeeded++
              if (op.kind == Kind.YT_SUBSCRIBE_ARTIST || op.kind == Kind.YT_LIKE_PLAYLIST) {
                echo.music.iad1tya.utils.PodcastShowStore.setSyncStateInPrefs(
                  appCtx,
                  op.targetId,
                  echo.music.iad1tya.utils.PodcastSyncState.SYNCED,
                )
              }
            } else {
              val err = result.exceptionOrNull()
              if (executor == null) {
                reportException(err ?: Exception("LibrarySyncQueue op failed"))
              }
              if (isPermanentHttpError(err)) {
                if (op.kind == Kind.YT_SUBSCRIBE_ARTIST || op.kind == Kind.YT_LIKE_PLAYLIST) {
                  echo.music.iad1tya.utils.PodcastShowStore.setSyncStateInPrefs(
                    appCtx,
                    op.targetId,
                    echo.music.iad1tya.utils.PodcastSyncState.FAILED,
                  )
                }
                // Permanent 400/403/404: drop from retry queue instead of parking forever.
                continue
              }
              val nextAttempts = op.attempts + 1
              val markFailed = nextAttempts >= MAX_ATTEMPTS
              val nextRetry = nowMs + nextBackoffDelayMs(nextAttempts)
              updatedResults[opKey] =
                op.copy(
                  attempts = nextAttempts,
                  nextRetryAtMs = nextRetry,
                  failed = markFailed,
                )
              if (op.kind == Kind.YT_SUBSCRIBE_ARTIST || op.kind == Kind.YT_LIKE_PLAYLIST) {
                echo.music.iad1tya.utils.PodcastShowStore.setSyncStateInPrefs(
                  appCtx,
                  op.targetId,
                  if (markFailed) echo.music.iad1tya.utils.PodcastSyncState.FAILED
                  else echo.music.iad1tya.utils.PodcastSyncState.PENDING_RETRY,
                )
              }
            }
          }

          // Merge back under queueLock so any concurrent enqueueStatic() during network flush is PRESERVED!
          synchronized(queueLock) {
            val latest = parseOps(prefs.getString(KEY_OPS, null) ?: "[]")
            val merged = mutableListOf<PendingOp>()
            for (op in latest) {
              val opKey = op.kind to op.targetId
              val snapOp = opsSnapshot.firstOrNull { it.kind == op.kind && it.targetId == op.targetId }
              if (opKey !in processedKeys || (snapOp != null && op.updatedAtMs > snapOp.updatedAtMs)) {
                // Untouched or superseded by a newer enqueue while flushing -> keep latest!
                merged.add(op)
              } else {
                updatedResults[opKey]?.let(merged::add)
              }
            }
            prefs.edit { putString(KEY_OPS, serializeOps(merged)) }
          }
          succeeded
        }
      }

    /** Clears pending YouTube Music offline mutations when signing out or switching accounts. */
    fun clearAllStatic(context: Context) {
      synchronized(queueLock) {
        runCatching {
          context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { clear() }
        }
      }
    }
  }
}
