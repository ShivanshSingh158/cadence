package com.oshostream.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncDebounceAndIsolationTest {

  @Test
  fun progressMutationIsDebouncedWithinTwoMinuteWindow() {
    val t0 = 1_000_000L
    // First progress push fires immediately
    assertTrue(
      CloudSyncEngine.shouldEnqueueSyncWorkerForMutation(
        entityType = CloudSyncEngine.TYPE_PROGRESS,
        forceImmediate = false,
        nowMs = t0,
        lastProgressEnqueueMs = 0L,
      )
    )
    // 12s later -> coalesced (no worker spam)
    assertFalse(
      CloudSyncEngine.shouldEnqueueSyncWorkerForMutation(
        entityType = CloudSyncEngine.TYPE_PROGRESS,
        forceImmediate = false,
        nowMs = t0 + 12_000L,
        lastProgressEnqueueMs = t0,
      )
    )
    // 30s later -> still coalesced
    assertFalse(
      CloudSyncEngine.shouldEnqueueSyncWorkerForMutation(
        entityType = CloudSyncEngine.TYPE_PROGRESS,
        forceImmediate = false,
        nowMs = t0 + 30_000L,
        lastProgressEnqueueMs = t0,
      )
    )
    // 119.999s later -> still coalesced
    assertFalse(
      CloudSyncEngine.shouldEnqueueSyncWorkerForMutation(
        entityType = CloudSyncEngine.TYPE_PROGRESS,
        forceImmediate = false,
        nowMs = t0 + CloudSyncEngine.PROGRESS_PUSH_DEBOUNCE_MS - 1L,
        lastProgressEnqueueMs = t0,
      )
    )
    // 120s later -> allowed
    assertTrue(
      CloudSyncEngine.shouldEnqueueSyncWorkerForMutation(
        entityType = CloudSyncEngine.TYPE_PROGRESS,
        forceImmediate = false,
        nowMs = t0 + CloudSyncEngine.PROGRESS_PUSH_DEBOUNCE_MS,
        lastProgressEnqueueMs = t0,
      )
    )
  }

  @Test
  fun nonProgressAndForcedMutationsBypassDebounce() {
    val t0 = 1_000_000L
    assertTrue(
      CloudSyncEngine.shouldEnqueueSyncWorkerForMutation(
        entityType = CloudSyncEngine.TYPE_PROGRESS,
        forceImmediate = true,
        nowMs = t0 + 5_000L,
        lastProgressEnqueueMs = t0,
      )
    )
    assertTrue(
      CloudSyncEngine.shouldEnqueueSyncWorkerForMutation(
        entityType = CloudSyncEngine.TYPE_FOLLOWED_CHANNEL,
        forceImmediate = false,
        nowMs = t0 + 5_000L,
        lastProgressEnqueueMs = t0,
      )
    )
    assertTrue(
      CloudSyncEngine.shouldEnqueueSyncWorkerForMutation(
        entityType = CloudSyncEngine.TYPE_SAVED_SERIES,
        forceImmediate = false,
        nowMs = t0 + 5_000L,
        lastProgressEnqueueMs = t0,
      )
    )
  }

  @Test
  fun requiredOutboxTableKeysQueriesOnlyPendingLibraryTables() {
    assertTrue(
      CloudSyncEngine.requiredOutboxTableKeys(setOf(CloudSyncEngine.TYPE_PROGRESS)).isEmpty()
    )
    assertEquals(
      setOf(CloudSyncEngine.TYPE_BOOKMARK, CloudSyncEngine.TYPE_SAVED_SERIES),
      CloudSyncEngine.requiredOutboxTableKeys(
        setOf(
          CloudSyncEngine.TYPE_PROGRESS,
          CloudSyncEngine.TYPE_BOOKMARK,
          CloudSyncEngine.TYPE_SAVED_SERIES,
          CloudSyncEngine.TYPE_SETTINGS,
        )
      ),
    )
  }
}
