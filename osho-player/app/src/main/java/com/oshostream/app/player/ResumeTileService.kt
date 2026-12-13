package com.oshostream.app.player

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.oshostream.app.OshoStreamApp
import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import com.oshostream.app.data.remote.YouTubeSpokenClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.N)
class ResumeTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = application as? OshoStreamApp ?: return
        if (app.authSessionManager.authState.value.status == com.oshostream.app.data.local.AuthStatus.SIGNED_OUT) {
            openApp()
            return
        }
        val state = app.playerController.uiState.value
        if (state.currentEpisode != null) {
            app.playerController.togglePlayPause()
            refreshTile()
            return
        }
        scope.launch(Dispatchers.IO) {
            val recent = runCatching { app.database.oshoDao().getMostRecentProgress() }.getOrNull()
            if (recent != null) {
                val srcType = when {
                    recent.episodeSlug.startsWith("rss_ep:") || recent.seriesSlug.startsWith("rss:") ->
                        ContentSource.YOUTUBE_CHANNEL
                    YouTubeSpokenClient.isYouTubeSlug(recent.episodeSlug) || recent.audioUrl.startsWith("ytv:") ->
                        ContentSource.YOUTUBE_VIDEO
                    else -> ContentSource.OSHO_WORLD
                }
                val ep = DiscourseEpisode(
                    slug = recent.episodeSlug,
                    seriesSlug = recent.seriesSlug,
                    seriesTitle = recent.seriesTitle,
                    title = recent.episodeTitle,
                    index = 1,
                    durationText = "",
                    durationMs = recent.durationMs,
                    audioUrl = recent.audioUrl,
                    imageUrl = recent.imageUrl,
                    sourceType = srcType
                )
                launch(Dispatchers.Main) {
                    app.playerController.playEpisode(ep)
                    refreshTile()
                }
            } else {
                launch(Dispatchers.Main) {
                    openApp()
                }
            }
        }
    }

    // PendingIntent is only available on Android 14+; older tiles require the Intent overload.
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp() {
        val launch = Intent(this, com.oshostream.app.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launch)
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = application as? OshoStreamApp ?: return
        val signedOut = app.authSessionManager.authState.value.status == com.oshostream.app.data.local.AuthStatus.SIGNED_OUT
        val st = app.playerController.uiState.value
        val activeEp = if (signedOut) null else st.currentEpisode
        tile.label = when {
            signedOut -> "Cadence"
            activeEp != null && st.isPlaying -> "Playing"
            activeEp != null -> "Resume"
            else -> "Cadence"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                signedOut -> "Sign in to listen"
                activeEp != null -> activeEp.title.take(28)
                else -> "Resume last talk"
            }
        }
        tile.state = if (!signedOut && st.isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
