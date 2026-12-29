package echo.music.iad1tya.utils

import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Cooperatively cancellable OkHttp execution: cancelling the caller coroutine immediately cancels
 * the underlying [Call] instead of leaking a blocked thread until socket timeout.
 */
suspend fun OkHttpClient.executeCancellable(request: Request): Response =
  suspendCancellableCoroutine { cont ->
    val call = newCall(request)
    cont.invokeOnCancellation { call.cancel() }
    call.enqueue(
      object : Callback {
        override fun onFailure(call: Call, e: IOException) {
          if (!cont.isCancelled) {
            cont.resumeWithException(e)
          }
        }

        override fun onResponse(call: Call, response: Response) {
          if (cont.isCancelled) {
            response.close()
            return
          }
          cont.resume(response) { _, value, _ ->
            value.close()
          }
        }
      },
    )
  }
