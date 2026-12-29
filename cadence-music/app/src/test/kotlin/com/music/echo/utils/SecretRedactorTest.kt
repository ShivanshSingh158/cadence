package echo.music.iad1tya.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretRedactorTest {

  @Test
  fun redactsAllSensitiveTokensHeadersPathsAndUrls() {
    val raw =
      """
      Cookie: sp_dc=SUPER_SECRET_SPDC; SAPISID=ABC123
      Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig
      openrouter=sk-or-v1-9999999999
      deepl=deepl-secret-key-xyz
      listenbrainz=lb-token-123456
      discord_token=disc-token-987654
      user=alice@example.com
      file=/storage/emulated/0/Music/personal_track.mp3
      url=https://rr2---sn.googlevideo.com/videoplayback?expire=999&sig=SIGVAL&pot=POTVAL
      """.trimIndent()

    val redacted = SecretRedactor.redact(raw)

    listOf(
      "SUPER_SECRET_SPDC",
      "ABC123",
      "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9",
      "sk-or-v1-9999999999",
      "deepl-secret-key-xyz",
      "lb-token-123456",
      "disc-token-987654",
      "alice@example.com",
      "personal_track.mp3",
      "SIGVAL",
      "POTVAL",
    ).forEach { secret ->
      assertFalse("Expected secret to be redacted: $secret\nOutput:\n$redacted", redacted.contains(secret))
    }

    assertTrue("Expected failing host to remain visible", redacted.contains("googlevideo.com"))
    assertTrue("Expected [EXT_STORAGE] placeholder", redacted.contains("[EXT_STORAGE]"))
  }
}
