@file:Suppress("UnstableApiUsage")

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)

    repositories {
        google()
        mavenCentral()
        maven { setUrl("https://jitpack.io") }
        maven { setUrl("https://maven.aliyun.com/repository/public") }
    }
}

// F-Droid doesn't support foojay-resolver plugin
// plugins {
//     id("org.gradle.toolchains.foojay-resolver-convention") version("1.0.0")
// }

rootProject.name = "echomusic"
include(
    ":app",
    ":innertube",
    ":paxsenixlyrics",
    ":kugou",
    ":betterlyrics",
    ":lrclib",
    ":simpmusic",
    ":youlyplus",
    ":shazamkit",
    ":artistvideo",
    ":canvas",
    ":echomusiccanvas",
    ":applecanvas",
    ":unison",
    ":core",
    ":lyrics",
    ":playback",
    ":usbaudio",
    ":metadata",
    ":dsp-core",
    ":audio-dsp",
    ":domain",
)

// MediaServiceCore + SharedModules (Cadence GPLv3-clean forks: QuickJS-KT replaces j2v8, Cronet excluded)
include(":sharedutils", ":mediaserviceinterfaces", ":youtubeapi")
project(":sharedutils").projectDir = file("third_party/SharedModules/sharedutils")
project(":mediaserviceinterfaces").projectDir = file("third_party/MediaServiceCore/mediaserviceinterfaces")
project(":youtubeapi").projectDir = file("third_party/MediaServiceCore/youtubeapi")
// Baseline Profile & Macrobenchmark module (AGP 9.0.0 ready-to-enable skeleton).
// Uncomment after adding pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
// and wiring androidx.baselineprofile 1.6.0-alpha04+ in app/build.gradle.kts (see baselineprofile/README.md).
// include(":baselineprofile")


// Use a local copy of BravePipe Extractor.
// We assume, that echomusic and BravePipe Extractor have the same parent directory.
// If this is not the case, please change the path in includeBuild().
//
// For this to work you also need to change the implementation in innertube/build.gradle.kts
// to one which does not specify a version.
// From:
//      implementation(libs.newpipe.extractor)
// To:
//      implementation("com.github.bravepipeproject:extractor")
// includeBuild("../BravePipeExtractor") {
//     dependencySubstitution {
//         substitute(module("com.github.bravepipeproject:extractor")).using(project(":extractor"))
//     }
// }
