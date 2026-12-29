# Cadence Music Baseline Profile & Macrobenchmark Module

This `com.android.test` module generates real ART Baseline & Startup Profiles and runs
Macrobenchmarks (`StartupTimingMetric` + `FrameTimingMetric`) for all 7 core Cadence journeys:

1. Cold start → Home render (`includeInStartupProfile = true`)
2. Home scroll fling
3. Podcasts tab open & scroll
4. Search open & type query
5. Library open & scroll
6. MiniPlayer expand → Player → Lyrics scroll → collapse
7. Song play click

> **Status:** Ready-to-enable skeleton. `include(":baselineprofile")` is intentionally left
> commented out in `settings.gradle.kts` until the Final Integrator wires the
> `androidx.baselineprofile` plugin into `app/build.gradle.kts` and ensures
> `androidx.baselineprofile:1.6.0-alpha04+` + `androidx.benchmark:benchmark-macro-junit4:1.6.0-alpha04+`
> + `androidx.test.uiautomator:uiautomator:2.3.0` can resolve from Google Maven (none of those
> three artifacts are currently in `D:\DevCache\.gradle`).

> **AGP 9.0.0 Note:** `androidx.baselineprofile` `<= 1.5.0` can fail on AGP 9.0.0 DSL types.
> Use **`1.6.0-alpha04` or newer**. Also note AGP 9.0.0 enables built-in Kotlin by default —
> do **not** apply `org.jetbrains.kotlin.android` in `baselineprofile/build.gradle.kts`.

---

## Final Integrator Handoff Snippet (10 lines)

### 1. `settings.gradle.kts` (enable Google Maven for plugins + include module)
```kotlin
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
// inside include(...)
":baselineprofile",
```

### 2. `app/build.gradle.kts` (plugin + `dexLayoutOptimization` + dep)
```kotlin
// plugins { ... }
id("androidx.baselineprofile") version "1.6.0-alpha04"

// android { ... }
baselineProfile {
  dexLayoutOptimization = true
  automaticGenerationDuringBuild = false
}

// dependencies { ... }
baselineProfile(project(":baselineprofile"))
// Optional (if switching DebugPerfTracing.kt from android.os.Trace to androidx.tracing.trace;
// work-runtime:2.12.0 currently declares tracing-ktx:1.2.0 as runtime-only):
// implementation("androidx.tracing:tracing-ktx:1.2.0")
```

*(Also ensure a non-debuggable `benchmark` buildType inheriting from `release` with debug signing exists, or let the `androidx.baselineprofile` plugin generate `benchmarkRelease` automatically.)*

### 3. `App.kt` (wire B1-3 `sharedOkHttpClient` + `DebugPerfTracing` hooks)
```kotlin
// In App.onCreate():
echo.music.iad1tya.utils.perfTrace(echo.music.iad1tya.utils.DebugPerfTracing.APP_ON_CREATE) {
  // existing init + Coil SingletonImageLoader factory using CadenceHttpClient.base
}
// In ImageLoader.Builder (shared OkHttpClient from B1-3 / CadenceHttpClient):
.components {
  add(coil3.network.okhttp.OkHttpNetworkFetcherFactory(callFactory = { echo.music.iad1tya.net.CadenceHttpClient.base }))
}
```

Additional `perfTrace(...)` call-site hookups (when Integrator wires `App.kt`, `MainActivity.kt`, `HomeScreen.kt`, `Player.kt`, `SearchScreen.kt`, `MusicService.kt`):
- `DebugPerfTracing.HOME_LOAD` — Home feed load / snapshot hydrate
- `DebugPerfTracing.TAB_SWITCH` — Bottom nav tab transition
- `DebugPerfTracing.MINI_PLAYER_DRAG` — MiniPlayer expand/collapse drag gesture
- `DebugPerfTracing.SEARCH_TYPE` — Search query debounce / dispatch
- `DebugPerfTracing.SONG_PLAY` — Track play tap -> `MediaController.prepare()/play()`

---

## Hand-Curated vs. Device-Generated Profiles

`app/src/main/baseline-prof.txt` and `app/src/main/startup-prof.txt` currently contain verified
class-level rules (`Lecho/music/iad1tya/...;`, Compose, Media3, Coil 3). Before shipping a
performance-critical release, **regenerate both files on a physical `arm64-v8a` device (API 28+)**
so exact method-level `H`/`S`/`P` rules (including Compose lambdas & R8/Kotlinc mangled names) are
captured accurately.

---

## Physical Device `adb` & Gradle Benchmark Pack

```powershell
# 1. Confirm connected arm64-v8a device (API 28+, unlocked, screen on)
adb devices -l
adb shell getprop ro.product.cpu.abi
adb shell getprop ro.build.version.sdk

# 2. Generate Baseline + Startup profiles directly into app/src/main/
.\gradlew :app:generateArm64FossBenchmarkReleaseBaselineProfile --max-workers=2

# 3. Run the full Macrobenchmark suite (StartupTimingMetric + FrameTimingMetric)
.\gradlew :baselineprofile:connectedArm64FossBenchmarkReleaseAndroidTest `
  -Pandroid.testInstrumentationRunnerArguments.class=echo.music.iad1tya.baselineprofile.CadenceMacrobenchmarks `
  --max-workers=2

# 4. Manual cold-start timing sanity check (before vs after ART profile compile)
$pkg = "com.oshostream.music"
adb shell cmd package compile -f -m verify $pkg
adb shell am force-stop $pkg
adb shell am start-activity -W "$pkg/echo.music.iad1tya.MainActivity"

adb shell cmd package compile -f -m speed-profile $pkg
adb shell am force-stop $pkg
adb shell am start-activity -W "$pkg/echo.music.iad1tya.MainActivity"

# 5. Inspect live Perfetto / frame-timing stats during manual scroll
adb shell dumpsys gfxinfo $pkg reset
# (scroll Home, Podcasts, Library, expand MiniPlayer)
adb shell dumpsys gfxinfo $pkg framestats
```

*(Note: verify the activity component with `adb shell cmd package resolve-activity --brief $pkg` if testing a `.debug` build or `-PvivoIslandPackage` override.)*
