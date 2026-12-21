import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.android)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

val localProps =
  Properties().apply {
    val lpFile = rootProject.file("local.properties")
    if (lpFile.exists()) lpFile.inputStream().use { load(it) }
  }
val supaUrl = (localProps.getProperty("SUPABASE_URL") ?: System.getenv("SUPABASE_URL") ?: "").trim()
val supaAnonKey =
  (localProps.getProperty("SUPABASE_ANON_KEY") ?: System.getenv("SUPABASE_ANON_KEY") ?: "").trim()
val shareHost =
  (localProps.getProperty("SHARE_HOST")
      ?: System.getenv("SHARE_HOST")
      ?: "cadence-share.vercel.app")
    .trim()
    .removePrefix("https://")
    .removePrefix("http://")
    .trimEnd('/')
val shareBaseUrl =
  (localProps.getProperty("SHARE_BASE_URL")
      ?: System.getenv("SHARE_BASE_URL")
      ?: "https://$shareHost")
    .trim()
    .trimEnd('/')

val releaseStorePath =
  (localProps.getProperty("OSHOSTREAM_STORE_FILE")
      ?: System.getenv("OSHOSTREAM_STORE_FILE")
      ?: "oshostream-release.jks")
    .trim()
val releaseStoreFile = file(releaseStorePath)
val releaseStorePass =
  (localProps.getProperty("OSHOSTREAM_STORE_PASS") ?: System.getenv("OSHOSTREAM_STORE_PASS") ?: "")
    .trim()
val releaseKeyAlias =
  (localProps.getProperty("OSHOSTREAM_KEY_ALIAS") ?: System.getenv("OSHOSTREAM_KEY_ALIAS") ?: "")
    .trim()
val releaseKeyPass =
  (localProps.getProperty("OSHOSTREAM_KEY_PASS") ?: System.getenv("OSHOSTREAM_KEY_PASS") ?: "")
    .trim()
val hasReleaseSigning =
  releaseStoreFile.exists() &&
    releaseStorePass.isNotEmpty() &&
    releaseKeyAlias.isNotEmpty() &&
    releaseKeyPass.isNotEmpty()

android {
  namespace = "com.oshostream.app"
  compileSdk = 36

  defaultConfig {
    applicationId = "com.oshostream.app"
    minSdk = 26
    targetSdk = 36
    versionCode = 6
    versionName = "1.0.5"
    buildConfigField("String", "SUPABASE_URL", "\"$supaUrl\"")
    buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supaAnonKey\"")
    buildConfigField("String", "SHARE_HOST", "\"$shareHost\"")
    buildConfigField("String", "SHARE_BASE_URL", "\"$shareBaseUrl\"")
    manifestPlaceholders["shareHost"] = shareHost
  }

  signingConfigs {
    if (hasReleaseSigning) {
      create("release") {
        storeFile = releaseStoreFile
        storePassword = releaseStorePass
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPass
      }
    }
  }

  buildTypes {
    release {
      if (hasReleaseSigning) {
        signingConfig = signingConfigs.getByName("release")
      }
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }

  kotlinOptions { jvmTarget = "21" }

  buildFeatures {
    compose = true
    buildConfig = true
  }

  lint {
    lintConfig = rootProject.file("lint.xml")
    abortOnError = false
  }

  testOptions {
    unitTests.isIncludeAndroidResources = true
    unitTests.isReturnDefaultValues = true
  }

  sourceSets { getByName("test").resources.srcDir("$projectDir/schemas") }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.profileinstaller)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.navigation.compose)

  // Media3 ExoPlayer, Background Session & Cast
  implementation(libs.media3.exoplayer)
  implementation(libs.media3.exoplayer.dash)
  implementation(libs.media3.session)
  implementation(libs.media3.ui)
  implementation(libs.media3.datasource.okhttp)
  implementation(libs.media3.database)
  implementation(libs.media3.cast)

  // Real Waveforms & Tonal Color
  implementation(libs.material.kolor)
  implementation(libs.compose.audiowaveform)

  // Room for progress, bookmarks, offline downloads & catalog cache
  implementation(libs.room.runtime)
  implementation(libs.room.ktx)
  ksp(libs.room.compiler)

  // Networking, JSON & Images
  implementation(libs.okhttp)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.coil.compose)
  implementation(libs.kotlinx.coroutines.guava)

  // Home-Screen Widget (Glance) & Wi-Fi Background Downloads (WorkManager)
  implementation(libs.androidx.glance.appwidget)
  implementation(libs.androidx.glance.material3)
  implementation(libs.androidx.work.runtime.ktx)

  // YouTube Spoken & Audiobooks Extractor (on-device InnerTube + cipher + chapters)
  implementation(libs.newpipe.extractor)
  implementation(libs.rhino)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.room.testing)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.test.core.ktx)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}
