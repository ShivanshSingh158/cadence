package com.oshostream.app.data.remote

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertNull
import org.junit.Test

class PoTokenGateTest {

  @Test
  fun getOrMintPoTokenReturnsNullWhenMintingDisallowed() = runBlocking {
    val session = InnerTubeSessionManager(OkHttpClient(), appContext = null)
    val token = session.getOrMintPoToken("abc123def45", allowPoTokenMint = false)
    assertNull(token)
  }

  @Test
  fun getOrMintPoTokenRejectsBlankOrShortVideoIdWithoutHardcodedFallback() = runBlocking {
    val session = InnerTubeSessionManager(OkHttpClient(), appContext = null)
    assertNull(session.getOrMintPoToken(null, allowPoTokenMint = true))
    assertNull(session.getOrMintPoToken("", allowPoTokenMint = true))
    assertNull(session.getOrMintPoToken("123", allowPoTokenMint = true))
  }

  @Test
  fun warmPoTokenInBackgroundIsNoOpWhenDisallowed() {
    val session = InnerTubeSessionManager(OkHttpClient(), appContext = null)
    session.warmPoTokenInBackground("abc123def45", allowPoTokenMint = false)
  }
}
