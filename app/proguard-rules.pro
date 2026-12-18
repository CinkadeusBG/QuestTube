# R8 rules. NOT IN USE: the release build has R8 off (app/build.gradle.kts, P7-5), because the Spatial
# SDK breaks under it and Meta's samples ship without it. If R8 is ever turned on, these rules cover
# NewPipeExtractor and Rhino, but the Spatial SDK and our systems would need keep rules too.
# https://developer.android.com/build/shrink-code
#
# The NewPipeExtractor, Rhino, OkHttp and Serializable rules are taken from NewPipe's own
# app/proguard-rules.pro (TeamNewPipe/NewPipe, branch dev, read 18 Dec 2026). Their rules for
# ExoPlayer 2, protobuf and their own settings screens do not apply here and are left out.

## Names stay readable, so a crash in the log points at real classes. One user; size is not a concern.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

## NewPipeExtractor: loads its time-ago patterns by name.
-keep class org.schabi.newpipe.extractor.timeago.patterns.** { *; }

## Rhino, which NewPipeExtractor uses to run YouTube's player script.
-keep class org.mozilla.javascript.* { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.javascript.engine.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.JavaToJSONConverters
-dontwarn org.mozilla.javascript.tools.**
-keep class javax.script.** { *; }
-dontwarn javax.script.**
-keep class jdk.dynalink.** { *; }
-dontwarn jdk.dynalink.**
-dontwarn java.beans.**

## OkHttp.
-dontwarn okhttp3.**
-dontwarn okio.**

## Serializable classes keep their serialisation members (NewPipe PR 1441).
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    !static !transient <fields>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
}
