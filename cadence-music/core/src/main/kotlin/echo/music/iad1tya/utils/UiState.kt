package echo.music.iad1tya.utils

/**
 * Unified UI state contract preventing blank voids, misleading empty states,
 * and 1-frame `EmptyPlaceholder` flashes before Room or network data arrives.
 */
sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Content<T>(
    val data: T,
    val staleError: AppError? = null,
  ) : UiState<T>

  data class Empty(
    val reason: String? = null,
  ) : UiState<Nothing>

  data class Error(
    val error: AppError,
  ) : UiState<Nothing>
}
