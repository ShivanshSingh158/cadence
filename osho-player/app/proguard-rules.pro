# Keep Room entities/FTS4, WorkManager workers, kotlinx.serialization, & NewPipeExtractor reflection targets intact under R8
-keep,allowoptimization class kotlinx.serialization.** { public protected *; }
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.oshostream.app.data.local.*Entity { *; }
-keep class com.oshostream.app.data.local.*Fts { *; }
-keep class com.oshostream.app.data.local.DownloadWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.oshostream.app.data.local.ChannelSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.oshostream.app.data.local.CloudSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.oshostream.app.widget.** { *; }
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn com.k2fsa.sherpa.onnx.**
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface,Signature,InnerClasses,EnclosingMethod,Exceptions

# NewPipeExtractor / Rhino / NanoJson rules
-dontwarn org.schabi.newpipe.**
-dontwarn org.mozilla.javascript.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-keep class org.schabi.newpipe.** { *; }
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
