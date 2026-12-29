package echo.music.iad1tya.utils

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import timber.log.Timber

/**
 * Like [runCatching], but ALWAYS rethrows [CancellationException] (including
 * `TimeoutCancellationException`) so structured coroutine cancellation is never swallowed.
 */
inline fun <T> runSuspendCatching(block: () -> T): Result<T> =
  try {
    Result.success(block())
  } catch (ce: CancellationException) {
    throw ce
  } catch (t: Throwable) {
    Result.failure(t)
  }

/**
 * Shared supervised IO scope for fire-and-forget remote sync calls triggered from DB entities or
 * navigation callbacks where no ViewModel/Service scope outlives the action.
 * Never swallows cancellation and prevents uncaught network exceptions from crashing the process.
 */
object CadenceBackgroundScope {
  private val handler = CoroutineExceptionHandler { _, throwable ->
    if (throwable !is CancellationException) {
      Timber.w(throwable, "Uncaught exception in CadenceBackgroundScope")
    }
  }

  val io: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + handler)
}
