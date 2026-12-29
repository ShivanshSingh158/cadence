package echo.music.iad1tya.api

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

object DeepLService {
  @Volatile var sharedOkHttpClient: OkHttpClient? = null
  @Volatile private var cachedClientPair: Pair<OkHttpClient?, OkHttpClient>? = null
  private val clientLock = Any()

  private val client: OkHttpClient
    get() {
      val base = sharedOkHttpClient
      cachedClientPair?.let { if (it.first === base) return it.second }
      return synchronized(clientLock) {
        cachedClientPair?.let { if (it.first === base) return@synchronized it.second }
        (base?.newBuilder() ?: OkHttpClient.Builder())
          .connectTimeout(30, TimeUnit.SECONDS)
          .readTimeout(90, TimeUnit.SECONDS)
          .writeTimeout(30, TimeUnit.SECONDS)
          .build()
          .also { cachedClientPair = base to it }
      }
    }
  private val JSON = "application/json; charset=utf-8".toMediaType()

  suspend fun translate(
    text: String,
    targetLanguage: String,
    apiKey: String,
    formality: String = "default",
    maxRetries: Int = 3,
    onLog: ((String) -> Unit)? = null,
    httpClient: OkHttpClient = client,
  ): Result<List<String>> =
    withContext(Dispatchers.IO) {
      onLog?.invoke("Starting DeepL translation...")
      var currentAttempt = 0

      if (text.isBlank()) {
        return@withContext Result.failure(Exception("Input text is empty"))
      }

      val lines = text.lines()
      val lineCount = lines.size

      val deeplLangCode =
        when (targetLanguage.lowercase()) {
          "zh",
          "zh-cn",
          "zh-hans" -> "ZH"
          "zh-tw",
          "zh-hant" -> "ZH"
          "en",
          "en-us" -> "EN-US"
          "en-gb" -> "EN-GB"
          "pt",
          "pt-pt" -> "PT-PT"
          "pt-br" -> "PT-BR"
          else -> targetLanguage.uppercase().take(2)
        }

      val baseUrl =
        if (apiKey.endsWith(":fx")) {
          "https://api-free.deepl.com/v2/translate"
        } else {
          "https://api.deepl.com/v2/translate"
        }

      while (currentAttempt < maxRetries) {
        try {
          val jsonBody =
            JSONObject().apply {
              put("text", JSONArray().apply { lines.forEach { put(it) } })
              put("target_lang", deeplLangCode)
              if (formality != "default") {
                put("formality", formality)
              }
              put("preserve_formatting", true)
            }

          val request =
            Request.Builder()
              .url(baseUrl)
              .addHeader("Authorization", "DeepL-Auth-Key ${apiKey.trim()}")
              .addHeader("Content-Type", "application/json")
              .post(jsonBody.toString().toRequestBody(JSON))
              .build()

          onLog?.invoke("Calling DeepL API (Attempt ${currentAttempt + 1})...")
          var isSuccessful = false
          var code = 0
          var message = ""
          val call = httpClient.newCall(request)
          val cancelHandle =
            currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
              if (cause != null) call.cancel()
            }
          val responseBody =
            try {
              call.execute().use { response ->
                isSuccessful = response.isSuccessful
                code = response.code
                message = response.message
                response.body?.string() ?: ""
              }
            } finally {
              cancelHandle?.dispose()
            }
          if (!isSuccessful) {

            if (code >= 500) {
              currentAttempt++
              kotlinx.coroutines.delay(1000L * currentAttempt)
              continue
            }

            val errorMsg =
              try {
                JSONObject(responseBody).optString("message").takeIf { it.isNotBlank() }
                  ?: "HTTP $code: $message"
              } catch (e: Exception) {
                "HTTP $code: $message"
              }
            return@withContext Result.failure(Exception("Translation failed: $errorMsg"))
          }

          if (responseBody.isBlank()) {
            currentAttempt++
            continue
          }

          val jsonResponse = JSONObject(responseBody)
          val translations = jsonResponse.optJSONArray("translations")
          if (translations != null && translations.length() > 0) {
            val translatedLines =
              (0 until translations.length()).map { i ->
                translations.getJSONObject(i).optString("text", "")
              }

            if (translatedLines.size == lineCount) {
              onLog?.invoke("Successfully parsed ${translatedLines.size} lines")
              return@withContext Result.success(translatedLines)
            } else if (translatedLines.size > lineCount) {
              return@withContext Result.success(translatedLines.take(lineCount))
            } else {
              val paddedLines = translatedLines.toMutableList()
              while (paddedLines.size < lineCount) {
                paddedLines.add("")
              }
              return@withContext Result.success(paddedLines)
            }
          }
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          if (currentAttempt == maxRetries - 1) {
            return@withContext Result.failure(e)
          }
        }
        currentAttempt++
        kotlinx.coroutines.delay(1000L * currentAttempt)
      }
      return@withContext Result.failure(Exception("Max retries exceeded"))
    }

  suspend fun testConnection(apiKey: String): Result<String> =
    withContext(Dispatchers.IO) {
      if (apiKey.isBlank()) {
        return@withContext Result.failure(Exception("DeepL API key is required"))
      }
      val res = translate(text = "Hello", targetLanguage = "EN", apiKey = apiKey)
      if (res.isSuccess) {
        Result.success("DeepL connection successful!")
      } else {
        Result.failure(res.exceptionOrNull() ?: Exception("DeepL translation failed"))
      }
    }
}
