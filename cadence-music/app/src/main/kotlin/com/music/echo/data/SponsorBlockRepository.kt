package echo.music.iad1tya.data

import android.util.LruCache
import echo.music.iad1tya.models.SponsorBlockSegment
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import timber.log.Timber

@Singleton
class SponsorBlockRepository internal constructor(private val client: OkHttpClient) {
  @Inject constructor() : this(echo.music.iad1tya.net.CadenceHttpClient.fastMetadata)

  private val circuitBreaker =
    echo.music.iad1tya.net.ProviderCircuitBreaker(failureThreshold = 3, cooldownMs = 60_000L)

  private val cache = LruCache<String, List<SponsorBlockSegment>>(256)

  suspend fun getSkipSegments(videoId: String): List<SponsorBlockSegment> =
    withContext(Dispatchers.IO) {
      cache.get(videoId)?.let { return@withContext it }
      if (!circuitBreaker.isAllowed("sponsorblock")) {
        return@withContext emptyList()
      }

      try {
        val categories =
          listOf("sponsor", "intro", "outro", "interaction", "selfpromo", "music_offtopic")
        val categoriesParam =
          categories.joinToString(separator = "%22,%22", prefix = "[%22", postfix = "%22]")
        // Privacy-preserving SHA-256 4-hex prefix lookup (no raw videoID sent to third party)
        val prefix = sha256Prefix4(videoId)
        val url =
          "https://sponsor.ajay.app/api/skipSegments/$prefix?categories=$categoriesParam"

        val request = Request.Builder().url(url).build()

        val responseBody =
          client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
              if (response.code != 404) {
                circuitBreaker.recordFailure("sponsorblock")
                Timber.w("SponsorBlock API failed for video $videoId with code ${response.code}")
              } else {
                circuitBreaker.recordSuccess("sponsorblock")
              }
              return@withContext emptyList()
            }
            circuitBreaker.recordSuccess("sponsorblock")
            response.body?.string() ?: return@withContext emptyList()
          }
        val jsonArray = JSONArray(responseBody)

        val segments = mutableListOf<SponsorBlockSegment>()
        for (i in 0 until jsonArray.length()) {
          val obj = jsonArray.getJSONObject(i)
          val segmentEntries =
            if (obj.has("segments")) {
              if (obj.optString("videoID") != videoId) continue
              obj.optJSONArray("segments") ?: continue
            } else {
              JSONArray().put(obj)
            }
          for (j in 0 until segmentEntries.length()) {
            val segObj = segmentEntries.getJSONObject(j)
            val segmentArray = segObj.optJSONArray("segment") ?: continue
            if (segmentArray.length() == 2) {
              segments.add(
                SponsorBlockSegment(
                  segment =
                    listOf(
                      segmentArray.getDouble(0).toFloat(),
                      segmentArray.getDouble(1).toFloat(),
                    ),
                  UUID = segObj.optString("UUID"),
                  category = segObj.optString("category"),
                  actionType = segObj.optString("actionType"),
                  locked = segObj.optInt("locked", 0),
                  votes = segObj.optInt("votes", 0),
                  description = segObj.optString("description"),
                ),
              )
            }
          }
        }

        cache.put(videoId, segments)
        segments
      } catch (e: Exception) {
        circuitBreaker.recordFailure("sponsorblock")
        Timber.e(e, "Error fetching SponsorBlock segments for $videoId")
        emptyList()
      }
    }

  internal fun sha256Prefix4(videoId: String): String {
    val digest =
      java.security.MessageDigest.getInstance("SHA-256")
        .digest(videoId.toByteArray(Charsets.UTF_8))
    return buildString(4) {
      append(String.format("%02x", digest[0]))
      append(String.format("%02x", digest[1]))
    }
  }
}
