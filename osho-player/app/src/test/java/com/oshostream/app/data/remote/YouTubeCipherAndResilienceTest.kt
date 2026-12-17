package com.oshostream.app.data.remote

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeCipherAndResilienceTest {

  private val json = Json { ignoreUnknownKeys = true }

  private val syntheticPlayerJs =
    """
    var _yt_player = {};
    var ab={
      X1:function(a){a.reverse()},
      X2:function(a,b){a.splice(0,b)},
      X3:function(a,b){var c=a[0];a[0]=a[b%a.length];a[b%a.length]=c}
    };
    var decodeSig = function(a){
      a=a.split("");
      ab.X3(a,2);
      ab.X1(a);
      ab.X2(a,1);
      return a.join("");
    };
    var c = true;
    var d = { set: function(k, v) {} };
    c&&d.set("sig",encodeURIComponent(decodeSig("abc")));
    var signatureTimestamp = {signatureTimestamp:20488};
    var transformN = function(a){
      var b=a.split("");
      b.reverse();
      return "n_"+b.join("");
    };
    var nArr=[transformN];
    var _unused=function(q,b){if((q.get("n"))&&(b=nArr[0](b))){return b;}};
    """
      .trimIndent()

  @Test
  fun cipherEngine_fetchesIframeApiExtractsStsAndDecodesSignatureAndNParam() = runTest {
    val server = MockWebServer()
    server.start()
    try {
      val hash = "a1b2c3d4"
      server.enqueue(
        MockResponse()
          .setResponseCode(200)
          .setBody(
            """var scriptUrl='https:\/\/www.youtube.com\/s\/player\/$hash\/player_ias.vflset\/en_US\/base.js';"""
          )
      )
      server.enqueue(MockResponse().setResponseCode(200).setBody(syntheticPlayerJs))

      val httpClient = OkHttpClient()
      val engine =
        YouTubeCipherEngine(
          httpClient = httpClient,
          iframeApiUrl = server.url("/iframe_api").toString(),
          playerBaseUrlPrefix = server.url("").toString().trimEnd('/'),
        )

      val sts = engine.getSignatureTimestamp()
      assertEquals(20488, sts)

      // Decode signatureCipher: input "ABCDE"
      // X3(a,2) -> "CBADE"; X1(a) -> "EDABC"; X2(a,1) -> "DABC"
      // transformN("orig12") -> "n_21giro"
      val decodedUrl =
        engine.decodeSignatureCipher(
          "s=ABCDE&sp=sig&url=https%3A%2F%2Frr1.googlevideo.com%2Fvideoplayback%3Fitag%3D251%26n%3Dorig12"
        )
      assertNotNull(decodedUrl)
      assertTrue(decodedUrl!!.contains("sig=DABC"))
      assertTrue(decodedUrl.contains("n=n_21giro"))
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun innerTubeClient_parsePlayerJsonDecodesSignatureCipherStreamsInsteadOfDropping() {
    val httpClient = OkHttpClient()
    val session = InnerTubeSessionManager(httpClient)
    val cipher = YouTubeCipherEngine(httpClient)
    val nRegexSample =
      """
      var ab={X1:function(a){a.reverse()}};
      var decodeSig=function(a){a=a.split("");ab.X1(a);return a.join("")};
      var c=true;c&&d.set("sig",encodeURIComponent(decodeSig("x")));
      var transformN=function(a){var b=a.split("");return b.reverse().join("")};
      var s=q.get("n"))&&(b=transformN(b));
      var signatureTimestamp:20555;
      """
        .trimIndent()
    cipher.installPlayerScriptForTesting("testhash1", nRegexSample)
    val client = InnerTubeClient(httpClient, session, cipherEngine = cipher)

    val playerJson =
      json
        .parseToJsonElement(
          """
          {
            "playabilityStatus": {"status": "OK"},
            "videoDetails": {"videoId": "vidCipher1", "title": "Osho Talk", "lengthSeconds": "1200"},
            "streamingData": {
              "adaptiveFormats": [
                {
                  "itag": 251,
                  "mimeType": "audio/webm; codecs=\"opus\"",
                  "bitrate": 132000,
                  "signatureCipher": "s=XYZ&sp=sig&url=https%3A%2F%2Frr2.googlevideo.com%2Fvideoplayback%3Fitag%3D251%26n%3Dabcd"
                }
              ]
            }
          }
          """
            .trimIndent()
        )
        .jsonObject

    val parsed =
      client.parsePlayerJson(playerJson, fallbackVideoId = "vidCipher1", clientName = "WEB")
    assertNotNull(parsed)
    assertEquals(1, parsed!!.audioTracks.size)
    val resolvedUrl = parsed.audioTracks.first().streamUrl
    assertTrue("Expected reversed sig=ZYX in $resolvedUrl", resolvedUrl.contains("sig=ZYX"))
    assertTrue("Expected transformed n=dcba in $resolvedUrl", resolvedUrl.contains("n=dcba"))
  }

  @Test
  fun innerTubeClient_tracksClientHealthCooldownAndDegradesCleanly() = runTest {
    val httpClient = OkHttpClient()
    val session = InnerTubeSessionManager(httpClient)
    val client = InnerTubeClient(httpClient, session)

    assertFalse(client.isClientInCooldown(InnerTubeClientProfile.WEB, false))
    client.recordClientFailure(InnerTubeClientProfile.WEB, useAuth = false, severe = true)
    assertFalse(client.isClientInCooldown(InnerTubeClientProfile.WEB, false))
    client.recordClientFailure(InnerTubeClientProfile.WEB, useAuth = false, severe = true)
    assertTrue(client.isClientInCooldown(InnerTubeClientProfile.WEB, false))
    client.resetClientHealthForTesting()
    assertFalse(client.isClientInCooldown(InnerTubeClientProfile.WEB, false))
  }

  @Test
  fun streamResolver_detectsPoTokenGatedUrlsWithoutBlockingVisionOsOrPotUrls() {
    assertTrue(
      YouTubeStreamResolver.isPoTokenGatedClientUrl(
        "https://rr1.googlevideo.com/videoplayback?itag=251&c=IOS&clen=72245541"
      )
    )
    assertTrue(
      YouTubeStreamResolver.isPoTokenGatedClientUrl(
        "https://rr1.googlevideo.com/videoplayback?itag=244&c=ANDROID_VR&clen=185699182"
      )
    )
    assertFalse(
      YouTubeStreamResolver.isPoTokenGatedClientUrl(
        "https://rr1.googlevideo.com/videoplayback?itag=251&c=IOS&pot=minted_token_123"
      )
    )
    assertFalse(
      YouTubeStreamResolver.isPoTokenGatedClientUrl(
        "https://rr1.googlevideo.com/videoplayback?itag=248&c=VISIONOS&clen=699850950"
      )
    )
    assertFalse(
      YouTubeStreamResolver.isPoTokenGatedClientUrl(
        "https://rr1.googlevideo.com/videoplayback?itag=251&c=WEB&sig=abc"
      )
    )
  }
}
