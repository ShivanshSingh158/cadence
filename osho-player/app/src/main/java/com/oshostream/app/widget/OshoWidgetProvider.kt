package com.oshostream.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.oshostream.app.MainActivity
import com.oshostream.app.OshoStreamApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val WidgetCanvas = Color(0xFF0B0B0D)
private val WidgetTextPrimary = Color(0xFFFFFFFF)
private val WidgetTextSecondary = Color(0xFF8E8E98)
private val WidgetTrack = Color(0xFF232329)
private val WidgetButton = Color(0xFF16161A)

class OshoGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as OshoStreamApp
        val signedOut = app.authSessionManager.authState.value.status == com.oshostream.app.data.local.AuthStatus.SIGNED_OUT
        val state = app.playerController.uiState.value
        val ticks = app.playerController.playbackTicks.value
        val ep = if (signedOut) null else state.currentEpisode
        val hasTrack = ep != null
        val title = ep?.title ?: "Cadence"
        val subtitle = when {
            signedOut -> "Sign in or continue as guest to listen"
            ep != null -> ep.seriesTitle
            else -> "Open Cadence to pick a talk"
        }
        val isPlaying = !signedOut && state.isPlaying
        val durMs = ticks.durationMs.coerceAtLeast(state.durationMs)
        val posMs = ticks.positionMs.coerceAtLeast(state.positionMs)
        val progress = if (hasTrack && durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f

        val artworkBitmap: Bitmap? = ep?.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val loader = Coil.imageLoader(context)
                    val req = ImageRequest.Builder(context)
                        .data(url)
                        .size(160)
                        .allowHardware(false)
                        .build()
                    val res = loader.execute(req)
                    (res as? SuccessResult)?.drawable?.toBitmap(width = 160, height = 160)
                }.getOrNull()
            }
        }

        provideContent {
            WidgetContent(
                title = title,
                subtitle = subtitle,
                hasTrack = hasTrack,
                isPlaying = isPlaying,
                progress = progress,
                artwork = artworkBitmap,
                skipBackSec = app.preferences.skipBackSec,
                skipFwdSec = app.preferences.skipForwardSec
            )
        }
    }

    @Composable
    private fun WidgetContent(
        title: String,
        subtitle: String,
        hasTrack: Boolean,
        isPlaying: Boolean,
        progress: Float,
        artwork: Bitmap?,
        skipBackSec: Int,
        skipFwdSec: Int
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(WidgetCanvas))
                .cornerRadius(16.dp)
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (artwork != null) {
                    Image(
                        provider = ImageProvider(artwork),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier
                            .size(46.dp)
                            .cornerRadius(8.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                }
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = title,
                        style = TextStyle(
                            color = ColorProvider(WidgetTextPrimary),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = TextStyle(
                            color = ColorProvider(WidgetTextSecondary),
                            fontSize = 12.sp
                        ),
                        maxLines = 1
                    )
                }
            }

            if (progress > 0f) {
                Spacer(modifier = GlanceModifier.height(8.dp))
                LinearProgressIndicator(
                    progress = progress,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = ColorProvider(WidgetTextPrimary),
                    backgroundColor = ColorProvider(WidgetTrack)
                )
            }

            Spacer(modifier = GlanceModifier.height(10.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasTrack) {
                    WidgetBtn("-${skipBackSec}s", actionRunCallback<RewindWidgetAction>())
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    WidgetBtn(
                        if (isPlaying) "Pause" else "Play",
                        actionRunCallback<TogglePlayWidgetAction>(),
                        highlight = true
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    WidgetBtn("+${skipFwdSec}s", actionRunCallback<ForwardWidgetAction>())
                } else {
                    WidgetBtn(
                        "Open Cadence",
                        actionStartActivity<MainActivity>(),
                        highlight = true
                    )
                }
            }
        }
    }

    @Composable
    private fun WidgetBtn(label: String, action: androidx.glance.action.Action, highlight: Boolean = false) {
        val bg = if (highlight) WidgetTextPrimary else WidgetButton
        val fg = if (highlight) WidgetCanvas else WidgetTextPrimary
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(fg),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            ),
            modifier = GlanceModifier
                .background(ColorProvider(bg))
                .cornerRadius(16.dp)
                .padding(horizontal = 14.dp, vertical = 7.dp)
                .clickable(action)
        )
    }
}

class TogglePlayWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as OshoStreamApp
        if (app.authSessionManager.authState.value.status == com.oshostream.app.data.local.AuthStatus.SIGNED_OUT) return
        if (app.playerController.uiState.value.currentEpisode == null) return
        app.playerController.togglePlayPause()
        OshoWidgetProvider.requestUpdate(context)
    }
}

class RewindWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as OshoStreamApp
        if (app.authSessionManager.authState.value.status == com.oshostream.app.data.local.AuthStatus.SIGNED_OUT) return
        if (app.playerController.uiState.value.currentEpisode == null) return
        app.playerController.skipBackward()
        OshoWidgetProvider.requestUpdate(context)
    }
}

class ForwardWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as OshoStreamApp
        if (app.authSessionManager.authState.value.status == com.oshostream.app.data.local.AuthStatus.SIGNED_OUT) return
        if (app.playerController.uiState.value.currentEpisode == null) return
        app.playerController.skipForward()
        OshoWidgetProvider.requestUpdate(context)
    }
}

class OshoWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = OshoGlanceWidget()

    companion object {
        fun requestUpdate(context: Context) {
            MainScope().launch {
                runCatching {
                    val manager = GlanceAppWidgetManager(context)
                    val ids = manager.getGlanceIds(OshoGlanceWidget::class.java)
                    val widget = OshoGlanceWidget()
                    ids.forEach { widget.update(context, it) }
                }
            }
        }
    }
}
