package echo.music.iad1tya.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Clean, zero-dead-route searchable Settings index.
 * Replaces the legacy 73 KB runtime-filtered list (437 specs / 110 dead routes / 20+ dupes)
 * with plain-English entries mapped strictly to live routes and real highlightKeys.
 */
data class SearchableSetting(
  val title: String,
  val description: String?,
  val category: String,
  val route: String,
  val highlightKey: String? = null,
  val aliases: List<String> = emptyList(),
  val titleLower: String = title.lowercase(),
  val descriptionLower: String = description?.lowercase().orEmpty(),
  val aliasesLower: List<String> = aliases.map { it.lowercase() },
)

internal val CLEAN_SEARCHABLE_SETTINGS: List<SearchableSetting> =
  listOf(
    // ---- Account & Connected Apps ----
    SearchableSetting("Account", "YouTube Music & Spotify sign-in", "Account", "settings/account", "Account", listOf("login", "logout", "google", "youtube", "spotify", "sign in", "switch")),
    SearchableSetting("Two-way Spotify sync", "Keep Spotify playlists synced", "Account", "settings/account", "Spotify", listOf("spotify", "sync", "mirror")),
    SearchableSetting("Auto sync with account", "Sync likes & playlists with YouTube Music", "Account", "settings/account", "Auto sync", listOf("ytm", "sync", "likes")),
    SearchableSetting("More content", "Use your account for personalized mixes", "Account", "settings/account", "More content", listOf("browse", "login")),
    SearchableSetting("Last.fm & ListenBrainz", "Scrobble plays and likes automatically", "Account", "settings/lastfm", null, listOf("lastfm", "scrobble", "listenbrainz", "token")),
    SearchableSetting("Discord Rich Presence", "Show listening status on Discord (unofficial)", "Account", "settings/discord", null, listOf("discord", "rpc", "status")),
    SearchableSetting("Listening stats", "Top songs, artists & history insights", "Account", "stats", null, listOf("stats", "wrapped", "summary")),

    // ---- Playback & Audio ----
    SearchableSetting("Playback & audio", "Quality, crossfade, equalizer & haptics", "Playback & audio", "settings/player", null, listOf("player", "sound", "audio")),
    SearchableSetting("Media quality", "Wi-Fi, mobile data, data saver & downloads", "Playback & audio", "settings/media_quality", null, listOf("bitrate", "lossless", "opus", "quality", "wifi", "cellular", "mobile data", "download quality")),
    SearchableSetting("Data saver", "Lock streaming to Low and pause visuals", "Playback & audio", "settings/media_quality", "Data saver", listOf("saver", "data", "low")),
    SearchableSetting("Download on Wi-Fi only", "Avoid mobile data for downloads", "Playback & audio", "settings/media_quality", "Download on Wi-Fi", listOf("wifi", "download")),
    SearchableSetting("Auto-download liked songs", "Save liked tracks for offline use", "Playback & audio", "settings/media_quality", "Auto-download", listOf("like", "download", "offline")),
    SearchableSetting("Embed song details in downloads", "Save title, artist, album & lyrics", "Playback & audio", "settings/media_quality", "Embed", listOf("metadata", "tags", "lyrics")),
    SearchableSetting("Extra audio sources", "JioSaavn fallback & custom servers", "Playback & audio", "settings/audio_sources", null, listOf("jiosaavn", "flac", "addon", "server", "source")),
    SearchableSetting("Manage custom audio servers", "Add or toggle custom HTTPS sources", "Playback & audio", "settings/extensions", null, listOf("extension", "addon", "server")),
    SearchableSetting("Gapless playback", "Remove silence between album tracks", "Playback & audio", "settings/player", "Gapless", listOf("gapless", "pause")),
    SearchableSetting("Crossfade", "Blend the end of one song into the next", "Playback & audio", "settings/player", "Crossfade", listOf("crossfade", "fade", "automix", "transition")),
    SearchableSetting("Autoplay similar music", "Keep playing related tracks after queue", "Playback & audio", "settings/player", "Autoplay", listOf("autoplay", "radio", "similar")),
    SearchableSetting("Match volume across tracks", "Audio loudness normalization", "Playback & audio", "settings/player", "volume", listOf("normalize", "loudness", "volume")),
    SearchableSetting("Headphone bass warmth", "Subtle warm low-end tuning", "Playback & audio", "settings/player", "bass", listOf("bass", "headphones")),
    SearchableSetting("Skip silence", "Jump over quiet gaps in tracks & podcasts", "Playback & audio", "settings/player", "Skip silence", listOf("silence", "skip")),
    SearchableSetting("Keep queue after restart", "Restore your queue when reopening", "Playback & audio", "settings/player", "queue", listOf("persistent", "queue")),
    SearchableSetting("Skip to next if track fails", "Auto-skip playback errors", "Playback & audio", "settings/player", "error", listOf("error", "skip")),
    SearchableSetting("Stop playback when app is closed", "Stop audio when swiped from Recents", "Playback & audio", "settings/player", "closed", listOf("task", "clear", "recents")),
    SearchableSetting("Pause when muted", "Pause audio when media volume is zero", "Playback & audio", "settings/player", "muted", listOf("mute", "volume")),
    SearchableSetting("Resume on Bluetooth connect", "Play automatically when headphones connect", "Playback & audio", "settings/player", "Bluetooth", listOf("bluetooth", "car", "auto")),
    SearchableSetting("Keep screen on in full player", "Prevent sleep on Now Playing", "Playback & audio", "settings/player", "screen on", listOf("awake", "screen")),
    SearchableSetting("Save battery with hardware decoding", "Audio offload (paused during crossfade)", "Playback & audio", "settings/player", "hardware", listOf("offload", "battery")),
    SearchableSetting("Haptics", "Vibration strength & feedback types", "Playback & audio", "settings/appearance/haptics", null, listOf("haptic", "vibrate", "vibration")),
    SearchableSetting("Equalizer", "Tune frequencies, bass & presets", "Playback & audio", "settings/equalizer", null, listOf("eq", "equalizer", "bass")),
    SearchableSetting("Sound effects & reverb", "Room reverb, stereo width & 8D orbit", "Playback & audio", "settings/audio_lab", null, listOf("reverb", "8d", "spatial", "stereo", "dsp")),

    // ---- Appearance & Display ----
    SearchableSetting("App theme", "Follow system, Light, Dark or Pure black OLED", "Appearance & display", "settings/appearance", "App theme", listOf("theme", "dark", "light", "oled", "amoled", "black")),
    SearchableSetting("More colors & styles", "Monochrome, Nothing & custom accent color", "Appearance & display", "settings/appearance/theme", null, listOf("color", "accent", "monochrome", "nothing", "palette")),
    SearchableSetting("Looping Canvas artwork", "Short looping visuals on Now Playing", "Appearance & display", "settings/appearance", "Looping Canvas", listOf("canvas", "video", "animation")),
    SearchableSetting("Home screen widget", "Theme style, tile labels & tap behavior", "Appearance & display", "settings/widget", null, listOf("widget", "home screen")),
    SearchableSetting("Swipe controls", "Swipe artwork, sensitivity & row swipes", "Appearance & display", "settings/appearance", "Swipe", listOf("swipe", "gesture", "sensitivity")),
    SearchableSetting("Auto-scroll synced lyrics", "Follow the current playing line", "Appearance & display", "settings/appearance", "Auto-scroll", listOf("lyrics", "scroll")),
    SearchableSetting("Tap lyric line to seek", "Jump playback to any tapped lyric", "Appearance & display", "settings/appearance", "Tap lyric", listOf("lyrics", "seek")),
    SearchableSetting("Auto-translate lyrics", "Translate synced lyrics automatically", "Appearance & display", "settings/appearance", "Auto-translate", listOf("translate", "lyrics")),
    SearchableSetting("Translation provider & API key", "OpenRouter, DeepL, Gemini & target language", "Appearance & display", "settings/ai", null, listOf("ai", "deepl", "openrouter", "gemini", "translation", "api key")),
    SearchableSetting("Romanization languages", "Hindi, Punjabi, Japanese, Korean & Chinese", "Appearance & display", "settings/appearance", "Romanize", listOf("romanize", "hindi", "punjabi", "japanese", "korean", "chinese", "transliterate")),

    // ---- Content & Privacy ----
    SearchableSetting("App language", "Choose interface language", "Content & privacy", "settings/content", "App language", listOf("language", "locale")),
    SearchableSetting("Content language", "Preferred language for music & search", "Content & privacy", "settings/content", "Content language", listOf("language", "music")),
    SearchableSetting("Content region", "Country for charts & recommendations", "Content & privacy", "settings/content", "Content region", listOf("country", "region", "charts")),
    SearchableSetting("Hide explicit tracks", "Filter explicit songs", "Content & privacy", "settings/content", "Hide explicit", listOf("explicit", "nsfw", "filter")),
    SearchableSetting("Hide music videos", "Prefer studio audio tracks", "Content & privacy", "settings/content", "Hide video", listOf("video", "audio only")),
    SearchableSetting("Hide YouTube Shorts", "Keep Shorts out of Home & search", "Content & privacy", "settings/content", "Hide YouTube Shorts", listOf("shorts", "filter")),
    SearchableSetting("Skip sponsors & intros", "SponsorBlock auto-skip in videos", "Content & privacy", "settings/content", "SponsorBlock", listOf("sponsor", "intro", "sponsorblock")),
    SearchableSetting("Pause listening history", "Stop recording plays & scrobbling", "Content & privacy", "settings/content", "Pause listen", listOf("history", "pause", "private")),
    SearchableSetting("Clear listening history", "Remove recently played songs", "Content & privacy", "settings/content", "Clear listen", listOf("clear", "history")),
    SearchableSetting("Pause search history", "Stop saving search queries", "Content & privacy", "settings/content", "Pause search", listOf("search", "history")),
    SearchableSetting("Clear search history", "Remove saved searches", "Content & privacy", "settings/content", "Clear search", listOf("clear", "search")),
    SearchableSetting("Block screenshots", "Disable screenshots & Recents preview", "Content & privacy", "settings/content", "screenshot", listOf("screenshot", "security", "flag secure")),
    SearchableSetting("Blocked artists", "Manage hidden artists", "Content & privacy", "blocked_artists", null, listOf("block", "artist", "hide")),
    SearchableSetting("Disliked songs", "Review & restore disliked songs", "Content & privacy", "disliked_songs", null, listOf("dislike", "thumbs down")),
    SearchableSetting("Share anonymous crash reports", "Opt-in crash logs only (OFF by default)", "Content & privacy", "settings/content", "crash", listOf("crash", "telemetry", "analytics", "privacy", "reports", "diagnostics")),

    // ---- Podcasts & Discovery ----
    SearchableSetting("Podcast video previews", "Wi-Fi only, Always, or Off", "Podcasts & discovery", "settings/music_flow", "preview", listOf("podcast", "video", "autoplay", "preview")),
    SearchableSetting("Hide played episodes", "Leave finished episodes out of show lists", "Podcasts & discovery", "settings/music_flow", "Hide played", listOf("podcast", "played", "episodes")),
    SearchableSetting("Auto-download saved episodes", "Download podcast episodes when saved", "Podcasts & discovery", "settings/music_flow", "Auto-download saved", listOf("podcast", "download")),
    SearchableSetting("Featured carousel", "Rotating hero section on Home", "Podcasts & discovery", "settings/music_flow", "carousel", listOf("home", "carousel", "hero")),
    SearchableSetting("Community playlists", "Show listener playlists on Home", "Podcasts & discovery", "settings/music_flow", "community", listOf("home", "community")),
    SearchableSetting("For You feed", "Discovery shortcut, autoplay & backgrounds", "Podcasts & discovery", "settings/music_flow", "For You", listOf("music flow", "for you", "discovery")),

    // ---- Storage, Downloads & Backup ----
    SearchableSetting("Downloaded songs", "View & manage offline songs", "Storage & backup", "downloaded_hub", null, listOf("download", "offline", "songs")),
    SearchableSetting("Offline mode", "Play only downloaded & cached audio", "Storage & backup", "settings/storage", null, listOf("offline", "airplane")),
    SearchableSetting("Export folder", "Choose folder for exported audio", "Storage & backup", "settings/storage", "Export folder", listOf("export", "folder", "mp3")),
    SearchableSetting("Played-song cache", "View usage, change limit & clear cache", "Storage & backup", "settings/storage", "Played-song cache", listOf("cache", "storage", "clear", "limit")),
    SearchableSetting("Canvas video cache", "Offline Canvas loops cache & Wi-Fi rule", "Storage & backup", "settings/storage", null, listOf("canvas", "cache")),
    SearchableSetting("Podcast cache", "Clear cached episode lists & previews", "Storage & backup", "settings/storage", null, listOf("podcast", "cache")),
    SearchableSetting("Artwork cache", "Clear cached thumbnails", "Storage & backup", "settings/storage", "Artwork cache", listOf("image", "thumbnail", "art", "cache")),
    SearchableSetting("Backup & restore", "Save or restore library, playlists & settings", "Storage & backup", "settings/backup_restore", null, listOf("backup", "restore", "m3u", "csv", "export")),
    SearchableSetting("Import from Spotify", "Mirror Spotify playlists into Cadence", "Storage & backup", "settings/spotify_import", null, listOf("spotify", "import", "playlist")),

    // ---- About & Updates ----
    SearchableSetting("Check for updates", "Download latest release & verify SHA-256", "About & updates", "settings/update", null, listOf("update", "version", "apk", "release", "checksum")),
    SearchableSetting("Troubleshoot playback", "Health checks, cache reset & sign-in fix", "About & updates", "settings/troubleshoot", null, listOf("troubleshoot", "fix", "broken", "reset", "debug")),
    SearchableSetting("Service status", "Live reachability checks for music & lyrics APIs", "About & updates", "uptime", null, listOf("uptime", "status", "outage", "down")),
    SearchableSetting("Open source licenses", "GPLv3 source, Echo Music & Metrolist credits", "About & updates", "settings/licenses", null, listOf("license", "gpl", "open source", "credits", "echo", "metrolist")),
  )

@Composable
fun getAllSearchableSettings(): List<SearchableSetting> = remember { CLEAN_SEARCHABLE_SETTINGS }
