package echo.music.iad1tya.extensions

import echo.music.iad1tya.utils.AppError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber

fun <T> Flow<T>.collect(
  scope: CoroutineScope,
  action: suspend (value: T) -> Unit,
) {
  scope.launch { collect(action) }
}

fun <T> Flow<T>.collectLatest(
  scope: CoroutineScope,
  action: suspend (value: T) -> Unit,
) {
  scope.launch { collectLatest(action) }
}

fun loggingHandler(tag: String): CoroutineExceptionHandler =
  CoroutineExceptionHandler { _, throwable ->
    if (throwable is CancellationException) return@CoroutineExceptionHandler
    val err = AppError.from(throwable)
    Timber.tag(tag).w(throwable, "Uncaught coroutine error [%s]", err.diagnosticCode)
  }

/**
 * Legacy handler name retained for compatibility; logs non-cancellation failures instead of
 * swallowing them silently.
 */
val SilentHandler = loggingHandler("Coroutine")
