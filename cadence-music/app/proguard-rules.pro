# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# WEB_REMIX Streaming & in-app WebView JavaScript interfaces
# Keep only @JavascriptInterface methods (including LoginScreen & DiscordTokenWebView bridges)
# instead of preserving entire utility packages or matching resume(...) on every class.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class echo.music.iad1tya.utils.sabr.EjsNTransformSolver$SolverWebView {
    @android.webkit.JavascriptInterface public *;
}
-keepclassmembers class echo.music.iad1tya.utils.cipher.CipherWebView {
    @android.webkit.JavascriptInterface public *;
}
-keepclassmembers class echo.music.iad1tya.utils.potoken.PoTokenWebView {
    @android.webkit.JavascriptInterface public *;
}
# Note: kotlinx.coroutines ships consumer rules for Continuation.resume/resumeWithException, so
# the former wildcard `-keepclassmembers class * { void resume(...); }` is intentionally removed.

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

## Kotlin Serialization
# Keep `Companion` object fields of serializable classes.
# This avoids serializer lookup through `getDeclaredClasses` as done for named companion objects.
-if @kotlinx.serialization.Serializable class **
-keepclasseswithmembers class <1> {
    static <1>$Companion Companion;
}

# Keep `serializer()` on companion objects (both default and named) of serializable classes.
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclasseswithmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep `INSTANCE.serializer()` of serializable objects.
-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclasseswithmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}

# @Serializable and @Polymorphic are used at runtime for polymorphic serialization.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault

-dontwarn javax.servlet.ServletContainerInitializer
-dontwarn org.bouncycastle.jsse.BCSSLParameters
-dontwarn org.bouncycastle.jsse.BCSSLSocket
-dontwarn org.bouncycastle.jsse.provider.BouncyCastleJsseProvider
-dontwarn org.conscrypt.Conscrypt$Version
-dontwarn org.conscrypt.Conscrypt
-dontwarn org.conscrypt.ConscryptHostnameVerifier
-dontwarn org.openjsse.javax.net.ssl.SSLParameters
-dontwarn org.openjsse.javax.net.ssl.SSLSocket
-dontwarn org.openjsse.net.ssl.OpenJSSE
-dontwarn org.slf4j.impl.StaticLoggerBinder

## Rules for NewPipeExtractor
-keep class org.schabi.newpipe.extractor.services.youtube.protos.** { *; }
-keep class org.schabi.newpipe.extractor.timeago.patterns.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.javascript.engine.** { *; }
-dontwarn org.mozilla.javascript.JavaToJSONConverters
-dontwarn org.mozilla.javascript.tools.**
-keep class javax.script.** { *; }
-dontwarn javax.script.**
-keep class jdk.dynalink.** { *; }
-dontwarn jdk.dynalink.**

## Logging (does not affect Timber)
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    ## Leave in release builds
    #public static int i(...);
    #public static int w(...);
    #public static int e(...);
}

# Generated automatically by the Android Gradle plugin.
-dontwarn java.beans.BeanDescriptor
-dontwarn java.beans.BeanInfo
-dontwarn java.beans.IntrospectionException
-dontwarn java.beans.Introspector
-dontwarn java.beans.PropertyDescriptor

# FlowNeuroengine API DTOs (Retrofit/Gson safety)
-keep class echo.music.iad1tya.api.** { *; }

## Queue Persistence Rules
# Keep queue-related classes to prevent serialization issues in release builds
-keep class echo.music.iad1tya.models.PersistQueue { *; }
-keep class echo.music.iad1tya.models.PersistPlayerState { *; }
-keep class echo.music.iad1tya.models.QueueData { *; }
-keep class echo.music.iad1tya.models.QueueType { *; }
-keep class echo.music.iad1tya.playback.queues.** { *; }

# Keep serialization methods for queue persistence
-keepclassmembers class * implements java.io.Serializable {
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
}

## UCrop Rules
-dontwarn com.yalantis.ucrop**
-keep class com.yalantis.ucrop** { *; }
-keep interface com.yalantis.ucrop** { *; }

## Google Cast Rules
-keep class echo.music.iad1tya.cast.** { *; }
-keep class com.google.android.gms.cast.** { *; }
-keep class androidx.mediarouter.** { *; }

## JSoup re2j optional dependency
-dontwarn com.google.re2j.**

# Vibra fingerprint library
-keep class echo.music.iad1tya.recognition.VibraSignature { *; }
-keepclassmembers class echo.music.iad1tya.recognition.VibraSignature {
    native <methods>;
}

# Kotlin Metadata retained for Hilt/Room/serialization reflection; kotlin.reflect is not kept
# globally because no caller uses kotlin-reflect APIs at runtime.
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.reflect.**

## Ktor Serialization / Engine
# Ktor 3 ships consumer rules; keep only ServiceLoader engine & kotlinx serialization entry points
# instead of pinning the entire io.ktor.** class hierarchy.
-keep class io.ktor.client.engine.okhttp.** { *; }
-keep class io.ktor.serialization.kotlinx.** { *; }
-dontwarn io.ktor.**

## Shazam Models
-keep class com.music.shazamkit.models.** { *; }

## MediaServiceCore (Video & Podcast Hub — Retrofit + Gson + JsonPath + JS bridge)
-keep class com.liskovsoft.mediaserviceinterfaces.** { *; }
-keep interface com.liskovsoft.mediaserviceinterfaces.** { *; }
-keep class com.liskovsoft.youtubeapi.service.** { *; }
-keep class com.liskovsoft.youtubeapi.**.*Api { *; }
-keep interface com.liskovsoft.youtubeapi.**.*Api { *; }
-keep @com.liskovsoft.googlecommon.common.converters.jsonpath.WithJsonPath interface * { *; }
-keep class com.liskovsoft.youtubeapi.**.models.** { *; }
-keep class com.liskovsoft.googlecommon.common.models.** { *; }
-keep class com.liskovsoft.googlecommon.common.js.** { *; }
-keep class com.liskovsoft.sharedutils.okhttp.OkHttpManager { *; }
-keep class com.liskovsoft.sharedutils.okhttp.OkHttpManager$* { *; }
-keep class com.jayway.jsonpath.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
    @com.liskovsoft.googlecommon.common.converters.jsonpath.JsonPath <fields>;
}
-dontwarn com.jayway.jsonpath.**
-dontwarn net.minidev.json.**
-dontwarn org.chromium.net.**
-dontwarn com.eclipsesource.**
-dontwarn com.google.net.cronet.**
-dontwarn javax.lang.model.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.slf4j.**
-dontwarn com.florianingerl.**
-dontwarn com.liskovsoft.sharedutils.cronet.**
-keepclassmembers class com.music.shazamkit.models.** {
    *;
}

## Kotlinx Serialization
-keepattributes *Annotation*
-keepclassmembers class com.music.shazamkit.models.** {
    *** Companion;
}
-keepclasseswithmembers class com.music.shazamkit.models.** {
    kotlinx.serialization.KSerializer serializer(...);
}

## Listen Together Serialization
-keep class echo.music.iad1tya.listentogether.** { *; }
-keepclassmembers class echo.music.iad1tya.listentogether.** {
    *;
}
-keepclassmembers class echo.music.iad1tya.listentogether.** {
    *** Companion;
}
-keepclasseswithmembers class echo.music.iad1tya.listentogether.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Rust metadata cleaner (rust/echo_metadata): NativeMetadataCleaner.nativeClean() builds
# CleanedMetadata, VersionInfo and reads VersionType's constants over JNI, so these classes
# must keep their exact names and constructor descriptors. Without this, R8 narrows
# CleanedMetadata's List parameters to ArrayList and renames VersionInfo, the JNI
# NewObject lookup misses with NoSuchMethodError, and every lyrics search crashes in
# release builds (#1119, #1128, #1140).
-keep class com.music.echo.metadata.models.** { *; }
