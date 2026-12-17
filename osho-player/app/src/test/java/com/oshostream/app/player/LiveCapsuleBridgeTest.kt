package com.oshostream.app.player

import com.oshostream.app.data.model.ContentSource
import com.oshostream.app.data.model.DiscourseEpisode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LiveCapsuleBridgeTest {

    private fun sampleEpisode(slug: String, title: String = "Talk $slug"): DiscourseEpisode {
        return DiscourseEpisode(
            slug = slug,
            seriesSlug = "ser_1",
            seriesTitle = "Sample Show",
            title = title,
            index = 1,
            durationText = "30:00",
            durationMs = 1_800_000L,
            audioUrl = "https://example.com/$slug.mp3",
            imageUrl = null,
            sourceType = ContentSource.YOUTUBE_VIDEO
        )
    }

    @Before
    fun resetBefore() {
        LiveCapsuleBridge.setSettingEnabled(false)
        LiveCapsuleBridge.setAppForeground(isForeground = true, inPip = false)
        LiveCapsuleBridge.updateSnapshot(LiveCapsuleBridge.Snapshot())
    }

    @After
    fun resetAfter() {
        LiveCapsuleBridge.setSettingEnabled(false)
        LiveCapsuleBridge.setAppForeground(isForeground = true, inPip = false)
        LiveCapsuleBridge.updateSnapshot(LiveCapsuleBridge.Snapshot())
    }

    @Test
    fun capsuleShowsOnlyWhenEnabledBackgroundedNotPipAndNotDismissed() = runBlocking {
        val ep1 = sampleEpisode("ep_1")
        LiveCapsuleBridge.updateSnapshot(LiveCapsuleBridge.Snapshot(episode = ep1, title = ep1.title))

        // Disabled by default
        assertFalse(LiveCapsuleBridge.shouldShowFlow.first())

        // Enabled while app is in foreground -> still hidden
        LiveCapsuleBridge.setSettingEnabled(true)
        assertFalse(LiveCapsuleBridge.shouldShowFlow.first())

        // App leaves foreground -> capsule appears
        LiveCapsuleBridge.setAppForeground(isForeground = false, inPip = false)
        assertTrue(LiveCapsuleBridge.shouldShowFlow.first())

        // Entering PiP hides capsule so video PiP never collides
        LiveCapsuleBridge.setAppForeground(isForeground = false, inPip = true)
        assertFalse(LiveCapsuleBridge.shouldShowFlow.first())

        // Exiting PiP while backgrounded shows capsule again
        LiveCapsuleBridge.setAppForeground(isForeground = false, inPip = false)
        assertTrue(LiveCapsuleBridge.shouldShowFlow.first())

        // Swiping capsule away dismisses only the current episode
        LiveCapsuleBridge.dismissForCurrentEpisode()
        assertFalse(LiveCapsuleBridge.shouldShowFlow.first())

        // Switching to a new episode clears dismissal cleanly
        val ep2 = sampleEpisode("ep_2")
        LiveCapsuleBridge.updateSnapshot(LiveCapsuleBridge.Snapshot(episode = ep2, title = ep2.title))
        assertTrue(LiveCapsuleBridge.shouldShowFlow.first())
    }

    @Test
    fun previewWindowShowsWhileInForegroundAndStopsOnDismissOrDisable() = runBlocking {
        val ep = sampleEpisode("ep_prev")
        LiveCapsuleBridge.updateSnapshot(LiveCapsuleBridge.Snapshot(episode = ep, title = ep.title))
        LiveCapsuleBridge.setSettingEnabled(true)
        LiveCapsuleBridge.setAppForeground(isForeground = true, inPip = false)

        assertFalse(LiveCapsuleBridge.shouldShowFlow.first())
        LiveCapsuleBridge.triggerPreviewWindow(10_000L)
        assertTrue(LiveCapsuleBridge.shouldShowFlow.first())

        LiveCapsuleBridge.stopPreviewWindow()
        assertFalse(LiveCapsuleBridge.shouldShowFlow.first())
    }
}
