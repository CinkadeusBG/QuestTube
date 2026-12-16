package com.questtube.youtube

import android.annotation.SuppressLint
import android.app.Activity
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.questtube.BuildConfig

/**
 * Prepares the theater [WebView] for a later YouTube IFrame Player session.
 *
 * Cookies are accepted so a future sign-in in this same WebView can be reused
 * by the embed. QuestTube assumes a YouTube Premium account, so a normal embed
 * plus that logged-in cookie jar is the intended playback path.
 */
object YouTubeWebViewSetup {
    private const val YOUTUBE_ORIGIN = "https://www.youtube.com"

    @SuppressLint("SetJavaScriptEnabled")
    fun configure(activity: Activity, webView: WebView, bridge: YouTubePlayerBridge) {
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)

        val cookies = CookieManager.getInstance()
        cookies.setAcceptCookie(true)
        cookies.setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = WebViewClient()
        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadsImagesAutomatically = true
        }

        bridge.attach(webView)

        val html = activity.assets.open("youtube/player.html").bufferedReader().use { it.readText() }
        webView.loadDataWithBaseURL(YOUTUBE_ORIGIN, html, "text/html", Charsets.UTF_8.name(), null)
    }
}
