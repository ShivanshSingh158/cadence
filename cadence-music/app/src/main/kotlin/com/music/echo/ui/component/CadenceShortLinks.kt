package echo.music.iad1tya.ui.component

import echo.music.iad1tya.net.CadenceHttpClient
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Lightweight client for https://cadenceplay.vercel.app/api/shorten with strict 1.8s timeout
 * and instant fallback to the full stateless share URL when offline or unavailable.
 */
object CadenceShortLinks {
  private const val SHORTEN_ENDPOINT = "$CADENCE_SHARE_BASE_URL/api/shorten"
  private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

  private val client: OkHttpClient by lazy {
    CadenceHttpClient.base
      .newBuilder()
      .connectTimeout(1200, TimeUnit.MILLISECONDS)
      .readTimeout(1600, TimeUnit.MILLISECONDS)
      .callTimeout(1800, TimeUnit.MILLISECONDS)
      .build()
  }

  suspend fun shortenIfSupported(
    target: CadenceShareTarget,
    fullUrl: String,
    timestampQuery: String = "",
  ): String {
    val kind =
      when (target) {
        is CadenceShareTarget.Playlist -> "p"
        is CadenceShareTarget.Episode -> "e"
        is CadenceShareTarget.PodcastShow -> "s"
        else -> return fullUrl
      }
    val slug =
      when (target) {
        is CadenceShareTarget.Episode -> "ytv:${target.id}"
        is CadenceShareTarget.PodcastShow ->
          if (target.id.startsWith("UC")) "ytch:${target.id}" else target.id
        else -> target.id
      }.trim()
    if (slug.isBlank()) return fullUrl

    return withContext(Dispatchers.IO) {
      runCatching {
        val bodyJson =
          JSONObject().apply {
            put("kind", kind)
            put("slug", slug)
            put("title", target.title.take(140))
            put("creator", target.subtitle.take(90))
            if (!target.thumbnailUrl.isNullOrBlank()) {
              put("imageUrl", target.thumbnailUrl)
            }
          }
        val req =
          Request.Builder()
            .url(SHORTEN_ENDPOINT)
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
          if (!resp.isSuccessful) return@withContext fullUrl
          val raw = resp.body.string()
          val shortUrl = JSONObject(raw).optString("url").trim()
          if (!shortUrl.startsWith("https://", ignoreCase = true)) {
            fullUrl
          } else if (timestampQuery.isNotBlank()) {
            val sep = if ('?' in shortUrl) "&" else "?"
            "$shortUrl$sep$timestampQuery"
          } else {
            shortUrl
          }
        }
      }.getOrDefault(fullUrl)
    }
  }
}
