plugins {
  id("com.android.test")
  // AGP 9.0.0 uses built-in Kotlin by default — do NOT apply org.jetbrains.kotlin.android.
  // Enable androidx.baselineprofile 1.6.0-alpha04+ (AGP 9.0 DSL support) once added to
  // settings.gradle.kts pluginManagement and app/build.gradle.kts.
  id("androidx.baselineprofile") version "1.6.0-alpha04"
}

android {
  namespace = "echo.music.iad1tya.baselineprofile"
  compileSdk = 37
  compileSdkMinor = 0

  defaultConfig {
    // Baseline Profile / Macrobenchmark collection requires API 28+ (profileinstaller + ART dump).
    minSdk = 28
    targetSdk = 36
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }

  targetProjectPath = ":app"

  // Mirror :app flavor dimensions so variant selection matches arm64Foss / universalFoss cleanly.
  flavorDimensions += listOf("abi", "variant")
  productFlavors {
    create("foss") { dimension = "variant" }
    create("gms") { dimension = "variant" }
    create("universal") { dimension = "abi" }
    create("arm64") { dimension = "abi" }
  }

  experimentalProperties["android.experimental.self-instrumenting"] = true
}

kotlin { jvmToolchain(21) }

baselineProfile {
  useConnectedDevices = true
  // Prefer physical arm64-v8a device for real startup & frame-timing fidelity.
  enableEmulatorDisplay = false
}

dependencies {
  implementation("androidx.test.ext:junit:1.2.1")
  implementation("androidx.test.espresso:espresso-core:3.6.1")
  implementation("androidx.test.uiautomator:uiautomator:2.3.0")
  implementation("androidx.benchmark:benchmark-macro-junit4:1.6.0-alpha04")
}
