import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

val localProps = Properties().apply {
    val lpFile = rootProject.file("local.properties")
    if (lpFile.exists()) lpFile.inputStream().use { load(it) }
}
val supaUrl = (localProps.getProperty("SUPABASE_URL") ?: System.getenv("SUPABASE_URL") ?: "").trim()
val supaAnonKey = (localProps.getProperty("SUPABASE_ANON_KEY") ?: System.getenv("SUPABASE_ANON_KEY") ?: "").trim()
val shareHost = (localProps.getProperty("SHARE_HOST") ?: System.getenv("SHARE_HOST") ?: "cadence-share.vercel.app")
    .trim()
    .removePrefix("https://")
    .removePrefix("http://")
    .trimEnd('/')
val shareBaseUrl = (localProps.getProperty("SHARE_BASE_URL") ?: System.getenv("SHARE_BASE_URL") ?: "https://$shareHost")
    .trim()
    .trimEnd('/')

android {
    namespace = "com.oshostream.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.oshostream.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        buildConfigField("String", "SUPABASE_URL", "\"$supaUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supaAnonKey\"")
        buildConfigField("String", "SHARE_HOST", "\"$shareHost\"")
        buildConfigField("String", "SHARE_BASE_URL", "\"$shareBaseUrl\"")
        manifestPlaceholders["shareHost"] = shareHost
    }

    signingConfigs {
        create("release") {
            storeFile = file("oshostream-release.jks")
            storePassword = System.getenv("OSHOSTREAM_STORE_PASS") ?: "oshostream2026"
            keyAlias = System.getenv("OSHOSTREAM_KEY_ALIAS") ?: "oshostream"
            keyPassword = System.getenv("OSHOSTREAM_KEY_PASS") ?: "oshostream2026"
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    // Media3 ExoPlayer, Background Session & Cast
    val media3Version = "1.8.0"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-exoplayer-dash:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")
    implementation("androidx.media3:media3-datasource-okhttp:$media3Version")
    implementation("androidx.media3:media3-database:$media3Version")
    implementation("androidx.media3:media3-cast:$media3Version")

    // Frosted Glass Blur, Expressive Wavy Seekbar, Real Waveforms & Tonal Color
    implementation("dev.chrisbanes.haze:haze:1.5.0")
    implementation("dev.chrisbanes.haze:haze-materials:1.5.0")
    implementation("ir.mahozad.multiplatform:wavy-slider:2.0.0")
    implementation("com.materialkolor:material-kolor:2.1.0")
    implementation("com.github.lincollincol:compose-audiowaveform:1.1.1")

    // Room for progress, bookmarks, offline downloads & catalog cache
    val roomVersion = "2.7.2"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // Networking & JSON & Images
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.9.0")

    // Dynamic Palette Extraction
    implementation("androidx.palette:palette-ktx:1.0.0")

    // Home-Screen Widget (Glance) & Wi-Fi Background Downloads (WorkManager)
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    // YouTube Spoken & Audiobooks Extractor (on-device InnerTube + cipher + chapters)
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.1")

    testImplementation("junit:junit:4.13.2")
}
