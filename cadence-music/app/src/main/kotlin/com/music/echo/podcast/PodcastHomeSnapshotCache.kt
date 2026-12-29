package echo.music.iad1tya.podcast

import android.content.Context
import com.music.innertube.models.Artist
import com.music.innertube.models.BrowseEndpoint
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_PODCAST_EPISODE
import com.music.innertube.models.YTItem
import com.music.innertube.pages.HomePage
import java.io.File
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/**
 * Account- and locale-scoped disk snapshot of Tier 3 (YouTube Music Podcast Home sections) so
 * cold starts render at 0 ms without ever leaking one Gmail account or region into another.
 */
object PodcastHomeSnapshotCache {
  private const val LEGACY_FILE_NAME = "podcast_home_tier3_v1.json"
  private const val FILE_PREFIX = "podcast_home_tier3_v2_"
  private const val FILE_SUFFIX = ".json"
  private const val MAX_SCOPED_FILES = 4
  private const val MAX_SECTIONS = 10
  private const val MAX_ITEMS_PER_SECTION = 12
  private const val UI_STATE_PREFIX = "podcast_feed_ui_state_v1_"
  private const val SYNC_STATE_PREFIX = "podcast_feed_sync_state_v1_"
  const val FRESH_TTL_MS = 30L * 60 * 1000L // 30 min fresh window (matches Home / Spotify)
  const val MAX_STALE_MS = 7L * 24 * 60 * 60 * 1000L // 7 days SWR window
  const val CONTINUATION_MAX_AGE_MS = 3L * 60 * 60 * 1000L // YouTube continuation tokens expire in hours

  /** Worker-owned sync cursor state, kept separate from UI scroll/filter/pin state. */
  data class FeedSyncState(
    val feSubsContinuationToken: String? = null,
    val feSubsHeadVideoId: String? = null,
    val lastDeltaCheckMs: Long = 0L,
  ) {
    fun hasFreshContinuation(nowMs: Long = System.currentTimeMillis()): Boolean =
      !feSubsContinuationToken.isNullOrBlank() &&
        lastDeltaCheckMs > 0L &&
        nowMs >= lastDeltaCheckMs &&
        (nowMs - lastDeltaCheckMs) < CONTINUATION_MAX_AGE_MS
  }

  data class FeedUiState(
    val savedAtMs: Long = 0L,
    val activeFilterName: String = "ALL",
    val savedScrollIndex: Int = 0,
    val savedScrollOffset: Int = 0,
    val feSubsContinuationToken: String? = null,
    val feSubsHeadVideoId: String? = null,
    val lastDeltaCheckMs: Long = 0L,
    val pinnedTopHeroVideoId: String? = null,
  ) {
    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
      savedAtMs > 0L && nowMs >= savedAtMs && (nowMs - savedAtMs) < FRESH_TTL_MS

    fun isWithinMaxStale(nowMs: Long = System.currentTimeMillis()): Boolean =
      savedAtMs > 0L && nowMs >= savedAtMs && (nowMs - savedAtMs) < MAX_STALE_MS
  }

  @Volatile private var activeAccountHash: String = "signed_out"
  @Volatile private var activeLocaleKey: String = "US_en"

  internal fun computeAccountHash(cookie: String?, dataSyncId: String?): String {
    val cleanCookie = cookie?.trim().orEmpty()
    if (cleanCookie.isEmpty()) return "signed_out"
    val parsed = com.music.innertube.utils.parseCookieString(cleanCookie)
    val identityToken =
      parsed["SAPISID"]
        ?: parsed["__Secure-3PAPISID"]
        ?: parsed["__Secure-1PAPISID"]
        ?: parsed["APISID"]
        ?: parsed["SID"]
        ?: cleanCookie.take(64)
    val seed = "${dataSyncId?.trim().orEmpty()}|$identityToken"
    val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(12)
  }

  fun currentAccountHash(): String = activeAccountHash

  internal fun scopedFileName(
    accountHash: String,
    gl: String,
    hl: String,
    langPref: String = "both",
  ): String {
    val raw = "${accountHash.ifBlank { "signed_out" }}|${gl.uppercase()}|${hl.lowercase()}|${langPref.lowercase()}"
    val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
    val shortHash = digest.joinToString("") { "%02x".format(it) }.take(12)
    return "$FILE_PREFIX$shortHash$FILE_SUFFIX"
  }

  fun setAccountAndLocale(
    context: Context,
    cookie: String?,
    dataSyncId: String?,
    gl: String,
    hl: String,
  ) {
    val nextAccount = computeAccountHash(cookie, dataSyncId)
    val prevAccount = activeAccountHash
    activeAccountHash = nextAccount
    activeLocaleKey = "${gl.uppercase()}_${hl.lowercase()}"
    // Remove legacy global unkeyed v1 file once migrated.
    runCatching { File(context.cacheDir, LEGACY_FILE_NAME).delete() }
    if (prevAccount != nextAccount) {
      // Clear previous account's scoped cache files whenever account changes or signs out.
      clearAll(context)
    }
  }

  fun activeAccountMatches(cookie: String?, dataSyncId: String?): Boolean =
    activeAccountHash == computeAccountHash(cookie, dataSyncId)

  fun clearAll(context: Context) {
    runCatching {
      File(context.cacheDir, LEGACY_FILE_NAME).delete()
      context.cacheDir.listFiles { f ->
        (f.name.startsWith(FILE_PREFIX) && f.name.endsWith(FILE_SUFFIX)) ||
          (f.name.startsWith(UI_STATE_PREFIX) && f.name.endsWith(FILE_SUFFIX)) ||
          (f.name.startsWith(SYNC_STATE_PREFIX) && f.name.endsWith(FILE_SUFFIX))
      }?.forEach { it.delete() }
    }
  }

  private fun resolveFile(
    context: Context,
    gl: String,
    hl: String,
    langPref: String,
    accountHashOverride: String? = null,
  ): File {
    val name =
      scopedFileName(
        accountHash = accountHashOverride ?: activeAccountHash,
        gl = gl,
        hl = hl,
        langPref = langPref,
      )
    return File(context.cacheDir, name)
  }

  private fun pruneOldFiles(context: Context) {
    runCatching {
      val files =
        context.cacheDir
          .listFiles { f -> f.name.startsWith(FILE_PREFIX) && f.name.endsWith(FILE_SUFFIX) }
          ?.sortedByDescending { it.lastModified() }
          .orEmpty()
      if (files.size > MAX_SCOPED_FILES) {
        files.drop(MAX_SCOPED_FILES).forEach { it.delete() }
      }
    }
  }

  fun read(
    context: Context,
    gl: String = activeLocaleKey.substringBefore("_", "US"),
    hl: String = activeLocaleKey.substringAfter("_", "en"),
    langPref: String = "both",
    accountHashOverride: String? = null,
  ): List<HomePage.Section> {
    return runCatching {
      val file = resolveFile(context, gl, hl, langPref, accountHashOverride)
      if (!file.exists()) return@runCatching emptyList()
      val arr = JSONArray(file.readText(Charsets.UTF_8))
      buildList {
        for (i in 0 until arr.length()) {
          val sObj = arr.optJSONObject(i) ?: continue
          val title = sObj.optString("title").takeIf { it.isNotBlank() } ?: continue
          val label = sObj.optString("label").takeIf { it.isNotBlank() }
          val browseId = sObj.optString("browseId").takeIf { it.isNotBlank() }
          val params = sObj.optString("params").takeIf { it.isNotBlank() }
          val itemsArr = sObj.optJSONArray("items") ?: continue
          val parsedItems =
            buildList<YTItem> {
              for (j in 0 until itemsArr.length()) {
                val itObj = itemsArr.optJSONObject(j) ?: continue
                val kind = itObj.optString("kind")
                val id = itObj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val itemTitle = itObj.optString("title").takeIf { it.isNotBlank() } ?: continue
                val thumb = itObj.optString("thumb")
                val artistName = itObj.optString("artist")
                val artistId = itObj.optString("artistId").takeIf { it.isNotBlank() }
                if (kind == "ep") {
                  add(
                    SongItem(
                      id = id,
                      title = itemTitle,
                      artists =
                        if (artistName.isNotBlank()) listOf(Artist(artistName, artistId))
                        else emptyList(),
                      duration = itObj.optInt("dur", -1).takeIf { it > 0 },
                      thumbnail = thumb,
                      publishedText = itObj.optString("pub").takeIf { it.isNotBlank() },
                      musicVideoType = MUSIC_VIDEO_TYPE_PODCAST_EPISODE,
                    ),
                  )
                } else if (kind == "pl") {
                  add(
                    PlaylistItem(
                      id = id,
                      title = itemTitle,
                      author = if (artistName.isNotBlank()) Artist(artistName, artistId) else null,
                      songCountText = itObj.optString("pub").takeIf { it.isNotBlank() },
                      thumbnail = thumb.takeIf { it.isNotBlank() },
                      playEndpoint = null,
                      shuffleEndpoint = null,
                      radioEndpoint = null,
                      isPodcast = itObj.optBoolean("isPod", true),
                    ),
                  )
                }
              }
            }
          if (parsedItems.isNotEmpty()) {
            add(
              HomePage.Section(
                title = title,
                label = label,
                thumbnail = parsedItems.firstOrNull()?.thumbnail,
                endpoint = browseId?.let { BrowseEndpoint(browseId = it, params = params) },
                items = parsedItems,
              ),
            )
          }
        }
      }
    }.getOrDefault(emptyList())
  }

  fun write(
    context: Context,
    sections: List<HomePage.Section>,
    gl: String = activeLocaleKey.substringBefore("_", "US"),
    hl: String = activeLocaleKey.substringAfter("_", "en"),
    langPref: String = "both",
    accountHashOverride: String? = null,
  ) {
    runCatching {
      val arr = JSONArray()
      sections.take(MAX_SECTIONS).forEach { section ->
        val itemsArr = JSONArray()
        section.items.take(MAX_ITEMS_PER_SECTION).forEach { item ->
          when (item) {
            is SongItem ->
              itemsArr.put(
                JSONObject()
                  .put("kind", "ep")
                  .put("id", item.id)
                  .put("title", item.title)
                  .put("thumb", item.thumbnail)
                  .put("artist", item.artists.firstOrNull()?.name.orEmpty())
                  .put("artistId", item.artists.firstOrNull()?.id.orEmpty())
                  .put("dur", item.duration ?: -1)
                  .put("pub", item.publishedText.orEmpty()),
              )
            is PlaylistItem ->
              itemsArr.put(
                JSONObject()
                  .put("kind", "pl")
                  .put("id", item.id)
                  .put("title", item.title)
                  .put("thumb", item.thumbnail.orEmpty())
                  .put("artist", item.author?.name.orEmpty())
                  .put("artistId", item.author?.id.orEmpty())
                  .put("pub", item.songCountText.orEmpty())
                  .put("isPod", item.isPodcast),
              )
            else -> Unit
          }
        }
        if (itemsArr.length() > 0) {
          arr.put(
            JSONObject()
              .put("title", section.title)
              .put("label", section.label.orEmpty())
              .put("browseId", section.endpoint?.browseId.orEmpty())
              .put("params", section.endpoint?.params.orEmpty())
              .put("items", itemsArr),
          )
        }
      }
      val file = resolveFile(context, gl, hl, langPref, accountHashOverride)
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(file, arr.toString())
      pruneOldFiles(context)
    }
  }

  private fun uiStateFile(
    context: Context,
    accountHashOverride: String? = null,
  ): File =
    File(context.cacheDir, "$UI_STATE_PREFIX${accountHashOverride ?: activeAccountHash}.json")

  fun readUiState(
    context: Context,
    accountHashOverride: String? = null,
  ): FeedUiState =
    runCatching {
      val file = uiStateFile(context, accountHashOverride)
      if (!file.isFile || file.length() == 0L) return@runCatching FeedUiState()
      val o = JSONObject(file.readText(Charsets.UTF_8))
      FeedUiState(
        savedAtMs = o.optLong("savedAtMs", 0L),
        activeFilterName = o.optString("activeFilter", "ALL").ifBlank { "ALL" },
        savedScrollIndex = o.optInt("scrollIdx", 0).coerceAtLeast(0),
        savedScrollOffset = o.optInt("scrollOff", 0).coerceAtLeast(0),
        feSubsContinuationToken = o.optString("feCont").takeIf { it.isNotBlank() },
        feSubsHeadVideoId = o.optString("feHead").takeIf { it.isNotBlank() },
        lastDeltaCheckMs = o.optLong("deltaMs", 0L),
        pinnedTopHeroVideoId = o.optString("pinHero").takeIf { it.isNotBlank() },
      )
    }.getOrDefault(FeedUiState())

  fun writeUiState(
    context: Context,
    state: FeedUiState,
    accountHashOverride: String? = null,
  ) {
    runCatching {
      val o =
        JSONObject()
          .put("savedAtMs", state.savedAtMs)
          .put("activeFilter", state.activeFilterName)
          .put("scrollIdx", state.savedScrollIndex.coerceAtLeast(0))
          .put("scrollOff", state.savedScrollOffset.coerceAtLeast(0))
          .put("feCont", state.feSubsContinuationToken.orEmpty())
          .put("feHead", state.feSubsHeadVideoId.orEmpty())
          .put("deltaMs", state.lastDeltaCheckMs)
          .put("pinHero", state.pinnedTopHeroVideoId.orEmpty())
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(
        uiStateFile(context, accountHashOverride),
        o.toString(),
      )
    }
  }

  private fun syncStateFile(
    context: Context,
    accountHashOverride: String? = null,
  ): File =
    File(context.cacheDir, "$SYNC_STATE_PREFIX${accountHashOverride ?: activeAccountHash}.json")

  fun readSyncState(
    context: Context,
    accountHashOverride: String? = null,
  ): FeedSyncState =
    runCatching {
      val file = syncStateFile(context, accountHashOverride)
      if (!file.isFile || file.length() == 0L) return@runCatching FeedSyncState()
      val o = JSONObject(file.readText(Charsets.UTF_8))
      FeedSyncState(
        feSubsContinuationToken = o.optString("feCont").takeIf { it.isNotBlank() },
        feSubsHeadVideoId = o.optString("feHead").takeIf { it.isNotBlank() },
        lastDeltaCheckMs = o.optLong("deltaMs", 0L),
      )
    }.getOrDefault(FeedSyncState())

  fun writeSyncState(
    context: Context,
    state: FeedSyncState,
    accountHashOverride: String? = null,
  ) {
    runCatching {
      val o =
        JSONObject()
          .put("feCont", state.feSubsContinuationToken.orEmpty())
          .put("feHead", state.feSubsHeadVideoId.orEmpty())
          .put("deltaMs", state.lastDeltaCheckMs)
      echo.music.iad1tya.utils.AtomicFileWriter.writeText(
        syncStateFile(context, accountHashOverride),
        o.toString(),
      )
    }
  }

  /** Total bytes occupied by scoped podcast feed snapshots and UI/sync state files. */
  fun totalBytes(context: Context): Long =
    runCatching {
      context.cacheDir
        .listFiles { f ->
          f.name == LEGACY_FILE_NAME ||
            (f.name.startsWith(FILE_PREFIX) && f.name.endsWith(FILE_SUFFIX)) ||
            (f.name.startsWith(UI_STATE_PREFIX) && f.name.endsWith(FILE_SUFFIX)) ||
            (f.name.startsWith(SYNC_STATE_PREFIX) && f.name.endsWith(FILE_SUFFIX))
        }
        ?.sumOf { it.length() } ?: 0L
    }.getOrDefault(0L)

  fun clearUiStates(context: Context) {
    runCatching {
      context.cacheDir
        .listFiles { f ->
          (f.name.startsWith(UI_STATE_PREFIX) || f.name.startsWith(SYNC_STATE_PREFIX)) &&
            f.name.endsWith(FILE_SUFFIX)
        }
        ?.forEach { it.delete() }
    }
  }
}
