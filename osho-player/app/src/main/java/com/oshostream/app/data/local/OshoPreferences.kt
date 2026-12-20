package com.oshostream.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.oshostream.app.player.ClarityPreset

class OshoPreferences(context: Context, val prefsName: String = "osho_stream_prefs") {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

  @Volatile private var cachedEqBandsDb: List<Float>? = null
  @Volatile private var cachedEqBandsDb10: List<Float>? = null
  @Volatile private var cachedSponsorBlockCategories: Set<String>? = null
  @Volatile private var cachedPinnedSearchQueries: List<String>? = null
  @Volatile private var cachedOnboardingThemes: Set<String>? = null
  @Volatile private var cachedOnboardingFormats: Set<String>? = null
  @Volatile private var cachedIgnoredSponsors: Map<String, Set<String>>? = null

  /**
   * Executes multiple preference mutations in a single [SharedPreferences.Editor.apply] call and
   * invalidates derived in-memory caches so subsequent reads observe updated values immediately.
   */
  fun editBatch(block: SharedPreferences.Editor.() -> Unit) {
    val editor = prefs.edit()
    editor.block()
    editor.apply()
    invalidateParsedCaches()
  }

  private fun invalidateParsedCaches() {
    cachedEqBandsDb = null
    cachedEqBandsDb10 = null
    cachedSponsorBlockCategories = null
    cachedPinnedSearchQueries = null
    cachedOnboardingThemes = null
    cachedOnboardingFormats = null
    cachedIgnoredSponsors = null
  }

  var smartRewindEnabled: Boolean
    get() = prefs.getBoolean("smart_rewind", true)
    set(v) = prefs.edit().putBoolean("smart_rewind", v).apply()

  var shakeToExtendSleepEnabled: Boolean
    get() = prefs.getBoolean("shake_sleep", true)
    set(v) = prefs.edit().putBoolean("shake_sleep", v).apply()

  var centeredMonoEnabled: Boolean
    get() = prefs.getBoolean("centered_mono", false)
    set(v) = prefs.edit().putBoolean("centered_mono", v).apply()

  var outputAwareClarityEnabled: Boolean
    get() = prefs.getBoolean("output_aware_clarity", false)
    set(v) = prefs.edit().putBoolean("output_aware_clarity", v).apply()

  var lastClarityPreset: ClarityPreset
    get() {
      val saved =
        prefs.getString("last_clarity_preset", ClarityPreset.OFF.name) ?: ClarityPreset.OFF.name
      return runCatching { ClarityPreset.valueOf(saved) }.getOrDefault(ClarityPreset.OFF)
    }
    set(v) = prefs.edit().putString("last_clarity_preset", v.name).apply()

  var wifiAutoDownloadNext2: Boolean
    get() = prefs.getBoolean("wifi_auto_dl_next2", false)
    set(v) = prefs.edit().putBoolean("wifi_auto_dl_next2", v).apply()

  var autoCleanupCompletedDownloads: Boolean
    get() = prefs.getBoolean("auto_cleanup_dl", false)
    set(v) = prefs.edit().putBoolean("auto_cleanup_dl", v).apply()

  var sleepChimeEnabled: Boolean
    get() = prefs.getBoolean("sleep_chime", true)
    set(v) = prefs.edit().putBoolean("sleep_chime", v).apply()

  var defaultPlaybackSpeed: Float
    get() = prefs.getFloat("default_speed", 1.0f)
    set(v) = prefs.edit().putFloat("default_speed", v).apply()

  var podcastDefaultSpeed: Float
    get() = prefs.getFloat("podcast_default_speed", 1.0f)
    set(v) = prefs.edit().putFloat("podcast_default_speed", v).apply()

  var oshoDefaultSpeed: Float
    get() = prefs.getFloat("osho_default_speed", 1.0f)
    set(v) = prefs.edit().putFloat("osho_default_speed", v).apply()

  var headsetSeekInsteadOfNext: Boolean
    get() = prefs.getBoolean("headset_seek_instead_of_next", false)
    set(v) = prefs.edit().putBoolean("headset_seek_instead_of_next", v).apply()

  var streamQualityMode: String
    get() = prefs.getString("stream_quality", "auto") ?: "auto"
    set(v) = prefs.edit().putString("stream_quality", v).apply()

  var lastWifiBandwidthBps: Long
    get() = prefs.getLong("abr_ema_wifi_bps", 0L)
    set(v) = prefs.edit().putLong("abr_ema_wifi_bps", v).apply()

  var lastCellularBandwidthBps: Long
    get() = prefs.getLong("abr_ema_cell_bps", 0L)
    set(v) = prefs.edit().putLong("abr_ema_cell_bps", v).apply()

  var continuousPlayEnabled: Boolean
    get() = prefs.getBoolean("continuous_play", true)
    set(v) = prefs.edit().putBoolean("continuous_play", v).apply()

  var skipBackSec: Int
    get() = prefs.getInt("skip_back_sec", 10)
    set(v) = prefs.edit().putInt("skip_back_sec", v).apply()

  var skipForwardSec: Int
    get() = prefs.getInt("skip_forward_sec", 30)
    set(v) = prefs.edit().putInt("skip_forward_sec", v).apply()

  var libraryTabKey: String
    get() = prefs.getString("library_tab_key", "all") ?: "all"
    set(v) = prefs.edit().putString("library_tab_key", v).apply()

  var libraryGridView: Boolean
    get() = prefs.getBoolean("library_grid_view", false)
    set(v) = prefs.edit().putBoolean("library_grid_view", v).apply()

  var librarySortKey: String
    get() = prefs.getString("library_sort_key", "recent") ?: "recent"
    set(v) = prefs.edit().putString("library_sort_key", v).apply()

  var offlineModeEnabled: Boolean
    get() = prefs.getBoolean("offline_mode", false)
    set(v) = prefs.edit().putBoolean("offline_mode", v).apply()

  var loudnessMode: String
    get() = prefs.getString("loudness_mode", "off") ?: "off"
    set(v) = prefs.edit().putString("loudness_mode", v).apply()

  var eqPresetName: String
    get() = prefs.getString("eq_preset_name", "Flat") ?: "Flat"
    set(v) = prefs.edit().putString("eq_preset_name", v).apply()

  var eqBandsDb: List<Float>
    get() {
      cachedEqBandsDb?.let { return it }
      val raw = prefs.getString("eq_bands_csv", "0,0,0,0,0") ?: "0,0,0,0,0"
      val parsed = raw.split(",").mapNotNull { it.trim().toFloatOrNull()?.coerceIn(-12f, 12f) }
      return (if (parsed.size == 5) parsed else listOf(0f, 0f, 0f, 0f, 0f)).also {
        cachedEqBandsDb = it
      }
    }
    set(v) {
      val normalized = (v + listOf(0f, 0f, 0f, 0f, 0f)).take(5).map { it.coerceIn(-12f, 12f) }
      cachedEqBandsDb = normalized
      prefs.edit().putString("eq_bands_csv", normalized.joinToString(",")).apply()
    }

  var eqBandsDb10: List<Float>
    get() {
      cachedEqBandsDb10?.let { return it }
      val raw10 = prefs.getString("eq_bands_10_csv", null)
      val resolved =
        if (!raw10.isNullOrBlank()) {
          val parsed = raw10.split(",").mapNotNull { it.trim().toFloatOrNull()?.coerceIn(-12f, 12f) }
          if (parsed.size == 10) parsed else interpolate5To10Bands(eqBandsDb)
        } else {
          interpolate5To10Bands(eqBandsDb)
        }
      return resolved.also { cachedEqBandsDb10 = it }
    }
    set(v) {
      val padded = (v + List(10) { 0f }).take(10).map { it.coerceIn(-12f, 12f) }
      val mirror5 = listOf(padded[1], padded[3], padded[5], padded[7], padded[9])
      cachedEqBandsDb10 = padded
      cachedEqBandsDb = mirror5
      prefs
        .edit()
        .putString("eq_bands_10_csv", padded.joinToString(","))
        .putString("eq_bands_csv", mirror5.joinToString(","))
        .apply()
    }

  var autoEqDeviceName: String?
    get() = prefs.getString("autoeq_device_name", null)?.takeIf { it.isNotBlank() }
    set(v) {
      if (v.isNullOrBlank()) prefs.edit().remove("autoeq_device_name").apply()
      else prefs.edit().putString("autoeq_device_name", v).apply()
    }

  var trimSilenceMode: String
    get() = prefs.getString("trim_silence_mode", "off") ?: "off"
    set(v) = prefs.edit().putString("trim_silence_mode", v).apply()

  var totalTrimmedSilenceMs: Long
    get() = prefs.getLong("total_trimmed_silence_ms", 0L).coerceAtLeast(0L)
    set(v) = prefs.edit().putLong("total_trimmed_silence_ms", v.coerceAtLeast(0L)).apply()

  var sponsorBlockEnabled: Boolean
    get() = prefs.getBoolean("sponsor_block_enabled", true)
    set(v) = prefs.edit().putBoolean("sponsor_block_enabled", v).apply()

  var sponsorBlockCategories: Set<String>
    get() {
      cachedSponsorBlockCategories?.let { return it }
      val raw =
        prefs.getString("sponsor_block_categories", "sponsor,selfpromo") ?: "sponsor,selfpromo"
      return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet().also {
        cachedSponsorBlockCategories = it
      }
    }
    set(v) {
      cachedSponsorBlockCategories = v
      prefs.edit().putString("sponsor_block_categories", v.joinToString(",")).apply()
    }

  var deArrowEnabled: Boolean
    get() = prefs.getBoolean("dearrow_enabled", false)
    set(v) = prefs.edit().putBoolean("dearrow_enabled", v).apply()

  var subtitleTextSizeSp: Float
    get() = prefs.getFloat("subtitle_text_size_sp", 16f).coerceIn(12f, 28f)
    set(v) = prefs.edit().putFloat("subtitle_text_size_sp", v.coerceIn(12f, 28f)).apply()

  var subtitleBgAlpha: Float
    get() = prefs.getFloat("subtitle_bg_alpha", 0.64f).coerceIn(0f, 0.95f)
    set(v) = prefs.edit().putFloat("subtitle_bg_alpha", v.coerceIn(0f, 0.95f)).apply()

  var waveformScrubberEnabled: Boolean
    get() = prefs.getBoolean("waveform_scrubber_enabled", true)
    set(v) = prefs.edit().putBoolean("waveform_scrubber_enabled", v).apply()

  var videoSubtitlesEnabled: Boolean
    get() = prefs.getBoolean("video_subtitles_enabled", false)
    set(v) = prefs.edit().putBoolean("video_subtitles_enabled", v).apply()

  var largerMiniPlayerVideo: Boolean
    get() = prefs.getBoolean("larger_mini_player_video", false)
    set(v) = prefs.edit().putBoolean("larger_mini_player_video", v).apply()

  var pipEnabled: Boolean
    get() = prefs.getBoolean("pip_enabled", true)
    set(v) = prefs.edit().putBoolean("pip_enabled", v).apply()

  var liveCapsuleEnabled: Boolean
    get() = prefs.getBoolean("live_capsule_enabled", false)
    set(v) = prefs.edit().putBoolean("live_capsule_enabled", v).apply()

  var preferVideoMode: Boolean
    get() = prefs.getBoolean("prefer_video_mode", false)
    set(v) = prefs.edit().putBoolean("prefer_video_mode", v).apply()

  var autoNormalizeSources: Boolean
    get() = prefs.getBoolean("auto_normalize_sources", true)
    set(v) = prefs.edit().putBoolean("auto_normalize_sources", v).apply()

  companion object {
    fun interpolate5To10Bands(bands5: List<Float>): List<Float> {
      val b = (bands5 + listOf(0f, 0f, 0f, 0f, 0f)).take(5)
      return listOf(
        b[0],
        b[0],
        (b[0] + b[1]) * 0.5f,
        b[1],
        (b[1] + b[2]) * 0.5f,
        b[2],
        (b[2] + b[3]) * 0.5f,
        b[3],
        (b[3] + b[4]) * 0.5f,
        b[4],
      )
    }
  }

  var crossfadeSeconds: Int
    get() = prefs.getInt("crossfade_sec", 0).coerceIn(0, 8)
    set(v) = prefs.edit().putInt("crossfade_sec", v.coerceIn(0, 8)).apply()

  var sleepFadeOutSeconds: Int
    get() = prefs.getInt("sleep_fade_out_sec", 15).coerceIn(0, 30)
    set(v) = prefs.edit().putInt("sleep_fade_out_sec", v.coerceIn(0, 30)).apply()

  var rememberPerSeriesSpeed: Boolean
    get() = prefs.getBoolean("remember_per_series_speed", true)
    set(v) = prefs.edit().putBoolean("remember_per_series_speed", v).apply()

  var downloadQualityMode: String
    get() = prefs.getString("download_quality_mode", "standard") ?: "standard"
    set(v) = prefs.edit().putString("download_quality_mode", v).apply()

  var pinnedSearchQueries: List<String>
    get() {
      cachedPinnedSearchQueries?.let { return it }
      val raw = prefs.getString("pinned_search_queries_v2", "") ?: ""
      return raw.split("\u001F").map { it.trim() }.filter { it.isNotBlank() }.also {
        cachedPinnedSearchQueries = it
      }
    }
    set(v) {
      val distinct = v.distinct()
      cachedPinnedSearchQueries = distinct
      prefs
        .edit()
        .putString("pinned_search_queries_v2", distinct.joinToString("\u001F"))
        .apply()
    }

  var recentSearchEntitiesJson: String
    get() = prefs.getString("recent_search_entities_v1", "") ?: ""
    set(v) = prefs.edit().putString("recent_search_entities_v1", v).apply()

  fun getPresetForRoute(routeKey: String): ClarityPreset {
    val def = ClarityPreset.OFF.name
    val saved = prefs.getString("clarity_route_$routeKey", def) ?: def
    return runCatching { ClarityPreset.valueOf(saved) }.getOrDefault(ClarityPreset.OFF)
  }

  fun setPresetForRoute(routeKey: String, preset: ClarityPreset) {
    prefs.edit().putString("clarity_route_$routeKey", preset.name).apply()
  }

  fun getCachedChannelAvatar(channelId: String): String? =
    prefs.getString("avatar_$channelId", null)?.takeIf { it.isNotBlank() }

  fun setCachedChannelAvatar(channelId: String, avatarUrl: String?) {
    if (!avatarUrl.isNullOrBlank()) {
      prefs.edit().putString("avatar_$channelId", avatarUrl).apply()
    }
  }

  fun getCachedChannelUcId(handleOrId: String): String? =
    if (handleOrId.startsWith("UC") && handleOrId.length >= 20) handleOrId
    else prefs.getString("ucid_$handleOrId", null)?.takeIf { it.startsWith("UC") }

  fun setCachedChannelUcId(handleOrId: String, ucId: String?) {
    if (!ucId.isNullOrBlank() && ucId.startsWith("UC")) {
      prefs.edit().putString("ucid_$handleOrId", ucId).apply()
    }
  }

  var recommendationSessionEpoch: Int
    get() = prefs.getInt("rec_session_epoch", 1).coerceAtLeast(1)
    set(v) = prefs.edit().putInt("rec_session_epoch", v.coerceAtLeast(1)).apply()

  var lastRecommendationSessionAtMs: Long
    get() = prefs.getLong("rec_last_session_ms", 0L)
    set(v) = prefs.edit().putLong("rec_last_session_ms", v).apply()

  var recommendationRefreshNonce: Int
    get() = prefs.getInt("rec_refresh_nonce", 0)
    set(v) = prefs.edit().putInt("rec_refresh_nonce", v).apply()

  var lastRecommendationDirtyAt: Long
    get() = prefs.getLong("rec_dirty_at_ms", 0L)
    set(v) = prefs.edit().putLong("rec_dirty_at_ms", v).apply()

  fun markRecommendationsDirty(nowMs: Long = System.currentTimeMillis()) {
    lastRecommendationDirtyAt = nowMs
  }

  /**
   * Advances the Sticky Impression session epoch once per real visit window (default >= 5 minutes)
   * or explicit pull-to-refresh, preventing tab switching from burning impression counts.
   */
  fun advanceSessionEpochIfNeeded(
    nowMs: Long = System.currentTimeMillis(),
    forceAdvance: Boolean = false,
    sessionGapMs: Long = 5L * 60_000L,
  ): Int {
    val lastAt = lastRecommendationSessionAtMs
    val current = recommendationSessionEpoch
    if (forceAdvance || lastAt <= 0L || (nowMs - lastAt) >= sessionGapMs) {
      val next = if (lastAt <= 0L && !forceAdvance) 1 else current + 1
      prefs.edit().putInt("rec_session_epoch", next).putLong("rec_last_session_ms", nowMs).apply()
      return next
    }
    return current
  }

  var hasCompletedOnboarding: Boolean
    get() = prefs.getBoolean("has_completed_onboarding", false)
    set(v) = prefs.edit().putBoolean("has_completed_onboarding", v).apply()

  var onboardingLanguage: String
    get() = prefs.getString("onboarding_language", "all") ?: "all"
    set(v) = prefs.edit().putString("onboarding_language", v).apply()

  var onboardingThemesCsv: String
    get() = prefs.getString("onboarding_themes_csv", "") ?: ""
    set(v) {
      cachedOnboardingThemes = null
      prefs.edit().putString("onboarding_themes_csv", v).apply()
    }

  var onboardingAttentionMs: Long
    get() = prefs.getLong("onboarding_attention_ms", 0L)
    set(v) = prefs.edit().putLong("onboarding_attention_ms", v).apply()

  var onboardingFormatsCsv: String
    get() = prefs.getString("onboarding_formats_csv", "") ?: ""
    set(v) {
      cachedOnboardingFormats = null
      prefs.edit().putString("onboarding_formats_csv", v).apply()
    }

  fun getOnboardingThemes(): Set<String> {
    cachedOnboardingThemes?.let { return it }
    return onboardingThemesCsv.split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet().also {
      cachedOnboardingThemes = it
    }
  }

  fun setOnboardingThemes(themes: Set<String>) {
    val clean = themes.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    cachedOnboardingThemes = clean
    prefs.edit().putString("onboarding_themes_csv", clean.joinToString(",")).apply()
  }

  fun getOnboardingFormats(): Set<String> {
    cachedOnboardingFormats?.let { return it }
    return onboardingFormatsCsv.split(',').map { it.trim() }.filter { it.isNotBlank() }.toSet().also {
      cachedOnboardingFormats = it
    }
  }

  fun setOnboardingFormats(formats: Set<String>) {
    val clean = formats.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    cachedOnboardingFormats = clean
    prefs.edit().putString("onboarding_formats_csv", clean.joinToString(",")).apply()
  }

  var savedQueueJson: String
    get() = prefs.getString("saved_queue_json", "") ?: ""
    set(v) = prefs.edit().putString("saved_queue_json", v).apply()

  var savedManualQueueSlugsCsv: String
    get() = prefs.getString("saved_manual_queue_slugs_csv", "") ?: ""
    set(v) = prefs.edit().putString("saved_manual_queue_slugs_csv", v).apply()

  var savedRepeatMode: String
    get() = prefs.getString("saved_repeat_mode", "OFF") ?: "OFF"
    set(v) = prefs.edit().putString("saved_repeat_mode", v).apply()

  var explorationRatioMode: String
    get() =
      prefs.getString("rec_exploration_mode", "balanced")
        ?: "balanced" // "familiar" | "balanced" | "adventurous"
    set(v) = prefs.edit().putString("rec_exploration_mode", v).apply()

  var wifiGenreSweepsEnabled: Boolean
    get() = prefs.getBoolean("wifi_genre_sweeps_enabled", true)
    set(v) = prefs.edit().putBoolean("wifi_genre_sweeps_enabled", v).apply()

  var lastActiveSourcePlaylistSlug: String
    get() = prefs.getString("last_active_source_playlist_slug", "") ?: ""
    set(v) = prefs.edit().putString("last_active_source_playlist_slug", v).apply()

  var lastActiveSourcePlaylistTitle: String
    get() = prefs.getString("last_active_source_playlist_title", "") ?: ""
    set(v) = prefs.edit().putString("last_active_source_playlist_title", v).apply()

  // "always" | "video_only" | "mini_bar"
  var autoOpenPlayerBehavior: String
    get() = prefs.getString("auto_open_player_behavior", "always") ?: "always"
    set(v) = prefs.edit().putString("auto_open_player_behavior", v).apply()

  fun getIgnoredSponsorUuids(episodeSlug: String): Set<String> {
    val map =
      cachedIgnoredSponsors
        ?: run {
          val raw = prefs.getString("ignored_sponsor_uuids_v1", "") ?: ""
          val built = mutableMapOf<String, MutableSet<String>>()
          if (raw.isNotBlank()) {
            raw.split('\n').forEach { line ->
              val sep = line.indexOf('|')
              if (sep > 0 && sep < line.length - 1) {
                val slug = line.substring(0, sep)
                val uuid = line.substring(sep + 1)
                if (uuid.isNotBlank()) {
                  built.getOrPut(slug) { mutableSetOf() }.add(uuid)
                }
              }
            }
          }
          built.also { cachedIgnoredSponsors = it }
        }
    return map[episodeSlug].orEmpty()
  }

  fun addIgnoredSponsorUuid(episodeSlug: String, uuid: String) {
    if (episodeSlug.isBlank() || uuid.isBlank()) return
    val entry = "$episodeSlug|$uuid"
    val current =
      (prefs.getString("ignored_sponsor_uuids_v1", "") ?: "")
        .split('\n')
        .filter { it.isNotBlank() && it != entry }
        .takeLast(119)
    cachedIgnoredSponsors = null
    prefs.edit().putString("ignored_sponsor_uuids_v1", (current + entry).joinToString("\n")).apply()
  }

  var youtubeSyncReadEnabled: Boolean
    get() = prefs.getBoolean("yt_sync_read_enabled", true)
    set(v) = prefs.edit().putBoolean("yt_sync_read_enabled", v).apply()

  var youtubeSyncWriteEnabled: Boolean
    get() = prefs.getBoolean("yt_sync_write_enabled", false)
    set(v) = prefs.edit().putBoolean("yt_sync_write_enabled", v).apply()

  var youtubeLastSyncAtMs: Long
    get() = prefs.getLong("yt_last_sync_at_ms", 0L)
    set(v) = prefs.edit().putLong("yt_last_sync_at_ms", v).apply()
}
