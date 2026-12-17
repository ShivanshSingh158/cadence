package com.oshostream.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncEngineDeduplicationTest {

    @Test
    fun deduplicateListeningEventsForUpsert_dropsDuplicateEventUidsInSameBatch() {
        val ts = 1_797_406_000_000L
        val slug = "yt:abc123"
        val uid1 = CloudSyncEngine.eventUid(ts, slug)
        val uid2 = CloudSyncEngine.eventUid(ts + 5000L, "yt:def456")

        // Simulate duplicate rows in Room `listening_events` sharing the same (recordedAt, episodeSlug)
        val events = listOf(
            ListeningEventEntity(
                id = 1L,
                episodeSlug = slug,
                seriesSlug = "ytch:test",
                language = "english",
                hourOfDay = 12,
                durationMs = 1_800_000L,
                listenedMs = 60_000L,
                completed = false,
                recordedAt = ts
            ),
            ListeningEventEntity(
                id = 2L,
                episodeSlug = slug,
                seriesSlug = "ytch:test",
                language = "english",
                hourOfDay = 12,
                durationMs = 1_800_000L,
                listenedMs = 60_000L,
                completed = false,
                recordedAt = ts
            ),
            ListeningEventEntity(
                id = 3L,
                episodeSlug = "yt:def456",
                seriesSlug = "ytch:test",
                language = "english",
                hourOfDay = 12,
                durationMs = 1_200_000L,
                listenedMs = 120_000L,
                completed = false,
                recordedAt = ts + 5000L
            ),
            ListeningEventEntity(
                id = 4L,
                episodeSlug = "yt:not-in-outbox",
                seriesSlug = "ytch:test",
                language = "english",
                hourOfDay = 12,
                durationMs = 900_000L,
                listenedMs = 30_000L,
                completed = false,
                recordedAt = ts + 9000L
            )
        )

        val result = CloudSyncEngine.deduplicateListeningEventsForUpsert(
            events = events,
            allowedUids = setOf(uid1, uid2, "missing_orphan_uid")
        )

        assertEquals(2, result.size)
        val resultUids = result.map { CloudSyncEngine.eventUid(it.recordedAt, it.episodeSlug) }
        assertEquals(listOf(uid1, uid2), resultUids)
        assertTrue(resultUids.distinct().size == resultUids.size)
    }
}
