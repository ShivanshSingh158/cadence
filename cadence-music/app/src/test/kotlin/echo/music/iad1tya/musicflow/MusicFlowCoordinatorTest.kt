package echo.music.iad1tya.musicflow

import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeFeedSource(private val songs: List<SongItem>) : MusicFlowFeedSource {
  override suspend fun signals(): MusicFlowSignals =
    MusicFlowSignals(MusicFlowCandidateFilter(), emptySet())

  override fun open(nowPlaying: SongItem?, seed: MusicFlowSeed): MusicFlowCursor =
    object : MusicFlowCursor {
      private var delivered = false
      override val hasMore: Boolean
        get() = !delivered

      override suspend fun next(): List<MusicFlowItem> {
        delivered = true
        return songs.map { MusicFlowItem(it, MusicFlowSource.CATALOG) }
      }
    }

  override suspend fun offlineCandidates(): List<MusicFlowItem> = emptyList()
}

private class FakeFlowPlayer(
  var activeId: String? = null,
  var blockReason: TakeoverBlock? = null,
) : MusicFlowPlayer {
  var activeHandle: Any? = null
  var queueIds: MutableList<String> = mutableListOf()
  var startCalls = 0
  var seekCalls = 0
  var restored = false
  var pauseAtEndCleared = false
  var snapshotValue: Any = "prev_queue_snapshot"

  override fun currentMediaId(): String? = activeId

  override fun queueMediaIds(): List<String> = queueIds.toList()

  override fun ownsQueue(handle: Any): Boolean = activeHandle === handle

  override fun isAnyFlowQueueActive(): Boolean = activeHandle != null

  override fun takeoverBlock(): TakeoverBlock? = blockReason

  override fun seekTo(queueIndex: Int, playWhenReady: Boolean) {
    seekCalls++
    activeId = queueIds.getOrNull(queueIndex)
  }

  override fun startQueue(
    items: List<MusicFlowItem>,
    startIndex: Int,
    playWhenReady: Boolean,
  ): Any {
    startCalls++
    val handle = Any()
    activeHandle = handle
    queueIds = items.map { it.songId }.toMutableList()
    activeId = items.getOrNull(startIndex)?.songId
    return handle
  }

  override fun append(handle: Any, items: List<MusicFlowItem>) {
    if (ownsQueue(handle)) queueIds.addAll(items.map { it.songId })
  }

  override fun setPauseAtEnd(handle: Any, pause: Boolean) {}

  override fun clearPauseAtEnd() {
    pauseAtEndCleared = true
  }

  override fun snapshot(): Any? = snapshotValue

  override fun restore(snapshot: Any, playWhenReady: Boolean) {
    restored = true
    activeHandle = null
  }

  override fun isPlaying(): Boolean = true
}

class MusicFlowCoordinatorTest {
  private fun song(id: String, title: String = "Track $id") =
    SongItem(
      id = id,
      title = title,
      artists = listOf(Artist(name = "Artist $id", id = "ar_$id")),
      album = null,
      duration = 180,
      thumbnail = "",
    )

  @Test
  fun claimOwnershipTakesOverEvenWhenSameSongIsPlayingFromAnotherQueue() = runTest {
    val s1 = song("s1")
    val s2 = song("s2")
    val session = MusicFlowSession(FakeFeedSource(listOf(s2)))
    session.reset(nowPlaying = MusicFlowItem(s1, MusicFlowSource.NOW_PLAYING))

    val fakePlayer = FakeFlowPlayer(activeId = "s1")
    val coordinator = MusicFlowCoordinator(session, fakePlayer)

    assertFalse(coordinator.ownsPlayback())
    val status = coordinator.claimOwnership("s1", playWhenReady = true, autoNext = true)

    assertEquals(MusicFlowPlaybackStatus.Synced, status)
    assertTrue(coordinator.ownsPlayback())
    assertEquals(1, fakePlayer.startCalls)
    assertNotNull(session.queueSnapshot)
    assertTrue(coordinator.canRestorePreviousQueue())
  }

  @Test
  fun claimOwnershipRespectsGenuineTakeoverBlocks() = runTest {
    val s1 = song("s1")
    val session = MusicFlowSession(FakeFeedSource(listOf(s1)))
    session.reset(nowPlaying = null)

    val fakePlayer = FakeFlowPlayer(activeId = "s1", blockReason = TakeoverBlock.CASTING)
    val coordinator = MusicFlowCoordinator(session, fakePlayer)

    val status = coordinator.claimOwnership("s1", playWhenReady = true, autoNext = true)
    assertEquals(MusicFlowPlaybackStatus.Blocked(TakeoverBlock.CASTING), status)
    assertFalse(coordinator.ownsPlayback())
    assertEquals(0, fakePlayer.startCalls)
  }

  @Test
  fun selectDoesNotReportSyncedIfAnotherQueueOwnsSameSong() = runTest {
    val s1 = song("s1")
    val session = MusicFlowSession(FakeFeedSource(listOf(s1)))
    session.reset(nowPlaying = null)

    val fakePlayer = FakeFlowPlayer(activeId = "s1")
    val coordinator = MusicFlowCoordinator(session, fakePlayer)

    val status =
      coordinator.select(
        requestId = coordinator.nextRequestId(),
        songId = "s1",
        playWhenReady = true,
        autoNext = true,
      )

    assertEquals(MusicFlowPlaybackStatus.Synced, status)
    assertTrue(coordinator.ownsPlayback())
    assertEquals(1, fakePlayer.startCalls)
  }

  @Test
  fun reopenWithDifferentExternalSongResetsFeedToNewSongAtIndexZero() = runTest {
    val s1 = song("s1")
    val s2 = song("s2")
    val s3 = song("s3")
    val session = MusicFlowSession(FakeFeedSource(listOf(s2)))
    session.start(nowPlaying = MusicFlowItem(s1, MusicFlowSource.NOW_PLAYING))
    assertEquals("s1", session.state.value.items.first().songId)

    // User left For You (queueHandle cleared) and played s3 elsewhere.
    session.queueHandle = null
    session.start(nowPlaying = MusicFlowItem(s3, MusicFlowSource.NOW_PLAYING))
    assertEquals("s3", session.state.value.items.first().songId)
  }

  @Test
  fun reopenWithSameSongPreservesExistingFeed() = runTest {
    val s1 = song("s1")
    val s2 = song("s2")
    val session = MusicFlowSession(FakeFeedSource(listOf(s2)))
    session.start(nowPlaying = MusicFlowItem(s1, MusicFlowSource.NOW_PLAYING))
    val initialGen = session.generation

    session.start(nowPlaying = MusicFlowItem(s1, MusicFlowSource.NOW_PLAYING))
    assertEquals(initialGen, session.generation)
    assertEquals("s1", session.state.value.items.first().songId)
  }

  @Test
  fun resolveEffectiveTargetVolumeNeverDriftsBelowBaseline() {
    assertEquals(1.0f, resolveEffectiveTargetVolume(1.0f, isMuted = false), 0.001f)
    assertEquals(0.0f, resolveEffectiveTargetVolume(1.0f, isMuted = true), 0.001f)
    assertEquals(0.8f, resolveEffectiveTargetVolume(0.8f, isMuted = false), 0.001f)
    assertEquals(0.2f, resolveEffectiveTargetVolume(0.0f, isMuted = false), 0.001f)
  }

  @Test
  fun staleSwipeRequestIsDroppedByLatestRequestId() = runTest {
    val s1 = song("s1")
    val s2 = song("s2")
    val s3 = song("s3")
    val session = MusicFlowSession(FakeFeedSource(listOf(s2, s3)))
    session.reset(nowPlaying = MusicFlowItem(s1, MusicFlowSource.NOW_PLAYING))

    val fakePlayer = FakeFlowPlayer(activeId = "s1")
    val coordinator = MusicFlowCoordinator(session, fakePlayer)
    coordinator.claimOwnership("s1", playWhenReady = true, autoNext = true)

    val staleId = coordinator.nextRequestId()
    val latestId = coordinator.nextRequestId()
    assertEquals(MusicFlowPlaybackStatus.Switching, coordinator.select(staleId, "s2", true, true))
    assertEquals(0, fakePlayer.seekCalls)

    coordinator.select(latestId, "s3", true, true)
    assertEquals(1, fakePlayer.seekCalls)
    assertEquals("s3", fakePlayer.activeId)
  }

  @Test
  fun restorePreviousQueueRevertsFlowAndClearPauseAtEndPropagates() = runTest {
    val s1 = song("s1")
    val session = MusicFlowSession(FakeFeedSource(listOf(s1)))
    session.reset(nowPlaying = null)

    val fakePlayer = FakeFlowPlayer(activeId = "prev")
    val coordinator = MusicFlowCoordinator(session, fakePlayer)
    coordinator.claimOwnership("s1", playWhenReady = true, autoNext = false)

    coordinator.clearPauseAtEnd()
    assertTrue(fakePlayer.pauseAtEndCleared)

    assertTrue(coordinator.restorePreviousQueue())
    assertTrue(fakePlayer.restored)
    assertFalse(coordinator.ownsPlayback())
  }
}
