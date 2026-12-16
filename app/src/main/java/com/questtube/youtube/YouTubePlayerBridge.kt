package com.questtube.youtube

import android.webkit.JavascriptInterface
import android.webkit.WebView

/**
 * Kotlin side of the YouTube IFrame Player API bridge.
 *
 * [seekTo], [playVideo], and [pauseVideo] call `window.QuestTube.*` in
 * `assets/youtube/player.html`. Those functions forward to `YT.Player` once a
 * player exists. This class does not choose a video or track playback time.
 */
class YouTubePlayerBridge {
    private var webView: WebView? = null

    fun attach(webView: WebView) {
        this.webView = webView
        webView.addJavascriptInterface(this, JS_INTERFACE_NAME)
    }

    /** Seek to [seconds] from the start of the current video. */
    fun seekTo(seconds: Double) {
        val safeSeconds = seconds.coerceAtLeast(0.0)
        evaluate("window.QuestTube && window.QuestTube.seekTo($safeSeconds);")
    }

    fun playVideo() {
        evaluate("window.QuestTube && window.QuestTube.playVideo();")
    }

    fun pauseVideo() {
        evaluate("window.QuestTube && window.QuestTube.pauseVideo();")
    }

    /**
     * Called from the page when `onYouTubeIframeAPIReady` runs.
     * Playback state is still unwired: there is no `YT.Player` yet.
     */
    @JavascriptInterface
    fun onApiReady() {
        // TODO: record that the IFrame API loaded, then create YT.Player for a video id.
    }

    private fun evaluate(script: String) {
        val view = webView ?: return
        view.post { view.evaluateJavascript(script, null) }
    }

    companion object {
        const val JS_INTERFACE_NAME = "QuestTubeBridge"
    }
}
