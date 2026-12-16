# YouTube IFrame bridge. Required if release minify is turned on later.
-keepclassmembers class com.questtube.youtube.YouTubePlayerBridge {
    @android.webkit.JavascriptInterface <methods>;
}

-keepattributes SourceFile,LineNumberTable
