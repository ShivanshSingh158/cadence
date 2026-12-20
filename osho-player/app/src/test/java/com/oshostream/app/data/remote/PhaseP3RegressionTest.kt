package com.oshostream.app.data.remote

import com.oshostream.app.data.local.SpokenContentPurityGate
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseP3RegressionTest {

  private fun playerJsWithTransform(suffix: String): String =
    """
    var _yt_player = {};
    var ab={
      X1:function(a){a.reverse()},
      X2:function(a,b){a.splice(0,b)},
      X3:function(a,b){var c=a[0];a[0]=a[b%a.length];a[b%a.length]=c}
    };
    var decodeSig = function(a){
      a=a.split("");
      ab.X1(a);
      return a.join("") + "$suffix";
    };
    var c = true;
    var d = { set: function(k, v) {} };
    c&&d.set("sig",encodeURIComponent(decodeSig("abc")));
    var signatureTimestamp = {signatureTimestamp:20488};
    var transformN = function(a){
      var b=a.split("");
      b.reverse();
      return "n_${suffix}_"+b.join("");
    };
    var nArr=[transformN];
    var _unused=function(q,b){if((q.get("n"))&&(b=nArr[0](b))){return b;}};
    """
      .trimIndent()

  @Test
  fun cipherEngine_cachedScriptAndScope_areThreadSafeUnderConcurrency() {
    val engine = YouTubeCipherEngine(OkHttpClient())
    engine.installPlayerScriptForTesting("hashP3", playerJsWithTransform("v1"))

    val pool = Executors.newFixedThreadPool(6)
    try {
      val tasks =
        (0 until 60).map { i ->
          Callable {
            val sigInput = "sig$i"
            val nInput = "tok$i"
            val sig = engine.deobfuscateSignature(sigInput)
            val n = engine.transformNParam(nInput)
            Triple(sigInput, sig, n)
          }
        }
      val results = pool.invokeAll(tasks).map { it.get(15, TimeUnit.SECONDS) }
      for ((i, triple) in results.withIndex()) {
        val (sigInput, sig, n) = triple
        assertEquals(sigInput.reversed() + "v1", sig)
        assertEquals("n_v1_" + "tok$i".reversed(), n)
      }
    } finally {
      pool.shutdownNow()
    }
  }

  @Test
  fun cipherEngine_invalidatesCompiledCacheOnSameHashScriptSwap() {
    val engine = YouTubeCipherEngine(OkHttpClient())
    engine.installPlayerScriptForTesting("sameHash", playerJsWithTransform("A"))
    assertEquals("cbaA", engine.deobfuscateSignature("abc"))
    assertEquals("n_A_zyx", engine.transformNParam("xyz"))

    engine.installPlayerScriptForTesting("sameHash", playerJsWithTransform("B"))
    assertEquals("cbaB", engine.deobfuscateSignature("abc"))
    assertEquals("n_B_zyx", engine.transformNParam("xyz"))
  }

  @Test
  fun purityGate_cacheIsolatesMutatedTagsListAndSkipsOshoPollution() {
    val mutableTags = mutableListOf("philosophy", "podcast", "stoicism")
    val first =
      SpokenContentPurityGate.evaluateTrack(
        title = "Stoic Philosophy Deep Dive Podcast Episode 42",
        uploader = "Serious Archive",
        description = "An unabridged conversation exploring stoicism and philosophy.",
        tags = mutableTags,
        durationMs = 2_400_000L,
      )
    assertTrue("Expected clean evaluation before mutating tags", first.isClean)

    // Mutate the original list in place; cache key must have snapshotted tags.
    mutableTags.clear()
    mutableTags.add("dark psychology")
    mutableTags.add("sigma male")

    val second =
      SpokenContentPurityGate.evaluateTrack(
        title = "Stoic Philosophy Deep Dive Podcast Episode 42",
        uploader = "Serious Archive",
        description = "An unabridged conversation exploring stoicism and philosophy.",
        tags = mutableTags,
        durationMs = 2_400_000L,
      )
    assertFalse("Expected cache miss / reject after tags mutated to hustle slop", second.isClean)

    val osho =
      SpokenContentPurityGate.evaluateTrack(
        title = "Any Archive Discourse Title",
        isOshoSource = true,
      )
    assertTrue(osho.isClean)
  }
}
