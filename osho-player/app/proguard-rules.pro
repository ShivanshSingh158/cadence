# Keep Room entities, WorkManager, kotlinx.serialization, & NewPipeExtractor reflection targets intact under R8
-keep,allowoptimization class kotlinx.serialization.** { public protected *; }
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.oshostream.app.data.local.*Entity { *; }
-keep class com.oshostream.app.data.local.DownloadWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.oshostream.app.data.local.ChannelSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.oshostream.app.widget.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod,Exceptions
-dontwarn org.schabi.newpipe.**
-dontwarn org.mozilla.javascript.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-keep class org.schabi.newpipe.** { *; }
-keep class org.mozilla.javascript.** { *; }
