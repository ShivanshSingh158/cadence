package echo.music.iad1tya.ai

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import timber.log.Timber

class AiRecommendationWorker(appContext: Context, workerParams: WorkerParameters) :
  CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    return try {
      AiRecommendationHelper.generateRecommendations(applicationContext)
      Result.success()
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: Exception) {
      Timber.tag("AiRecWorker").w(e, "AI recommendation refresh failed (attempt=$runAttemptCount)")
      if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()
    }
  }

  companion object {
    private const val MAX_RETRY_ATTEMPTS = 3
  }
}
