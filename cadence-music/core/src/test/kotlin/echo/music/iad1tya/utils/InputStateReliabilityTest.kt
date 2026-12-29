package echo.music.iad1tya.utils

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputStateReliabilityTest {

  @Test
  fun unknownErrorDoesNotLeakClassNameInUserMessage() {
    val err = AppError.from(IllegalStateException("boom"))
    assertTrue(err is AppError.Unknown)
    assertFalse(err.userMessage.contains("IllegalStateException"))
    assertFalse(err.userMessage.contains("boom"))
    assertTrue(err.diagnosticCode.contains("ILLEGALSTATEEXCEPTION"))
    assertTrue(err.toShortDiagnostic().contains("ERR_"))
  }

  @Test
  fun runSuspendCatchingRethrowsCancellationException() = runTest {
    var caught = false
    try {
      runSuspendCatching { throw CancellationException("cancelled") }
    } catch (ce: CancellationException) {
      caught = true
    }
    assertTrue(caught)
  }

  @Test
  fun runSuspendCatchingWrapsNormalFailures() {
    val res = runSuspendCatching { error("bad state") }
    assertTrue(res.isFailure)
    assertEquals("bad state", res.exceptionOrNull()?.message)
  }

  @Test
  fun uiStateDistinguishesLoadingEmptyContentAndError() {
    val loading: UiState<List<String>> = UiState.Loading
    val empty: UiState<List<String>> = UiState.Empty("none")
    val content: UiState<List<String>> = UiState.Content(listOf("track-1"))
    val error: UiState<List<String>> = UiState.Error(AppError.NoInternet())

    assertTrue(loading is UiState.Loading)
    assertTrue(empty is UiState.Empty)
    assertTrue(content is UiState.Content && content.data.size == 1)
    assertTrue(error is UiState.Error && error.error.isRetryable)
  }
}
