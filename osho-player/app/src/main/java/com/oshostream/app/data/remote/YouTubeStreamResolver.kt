package com.oshostream.app.data.remote

/**
 * Pure stream/track selection helpers extracted cleanly from YouTubeSpokenClient
 * so playback media track arbitration stays decoupled from catalog & UULF RSS discovery.
 */
object YouTubeStreamResolver {

    fun prioritizeOriginalAudioTracks(tracks: List<AudioTrackOption>): List<AudioTrackOption> {
        if (tracks.size <= 1) return tracks
        return tracks.sortedWith(
            compareByDescending<AudioTrackOption> { it.isOriginal && !it.isAutoDubbed }
                .thenBy { it.isAutoDubbed }
                .thenByDescending { it.bitrateBps }
        )
    }

    fun selectBestVideoTracks(tracks: List<VideoTrackOption>, maxHeight: Int = 1080): List<VideoTrackOption> {
        if (tracks.isEmpty()) return emptyList()
        return tracks
            .filter { it.height in 144..maxHeight }
            .distinctBy { it.resolutionLabel }
            .sortedByDescending { it.height }
    }
}
