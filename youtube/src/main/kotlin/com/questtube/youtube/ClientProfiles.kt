package com.questtube.youtube

/**
 * One of YouTube's own apps, as QuestTube presents itself to InnerTube.
 *
 * [nameId] is the numeric client name sent as `X-YouTube-Client-Name`.
 * [contextExtras] are added verbatim to `context.client` (device fields for the Android clients).
 * [signedIn] says whether requests carry the device-code token. Only TV does: that token
 * works with the TV client and no other (YouTube.js authentication guide, `06-research.md`).
 */
data class ClientProfile(
    val key: String,
    val name: String,
    val nameId: Int,
    val version: String,
    val userAgent: String,
    val signedIn: Boolean,
    val contextExtras: Map<String, Any> = emptyMap(),
)

/**
 * The only place client names, versions and user agents live.
 *
 * Sources, read 2026-12-17:
 * - yt-dlp `yt_dlp/extractor/youtube/_base.py`, INNERTUBE_CLIENTS (file last changed 2026-12-12).
 * - YouTube.js `src/utils/Constants.ts`, CLIENTS and CLIENT_NAME_IDS.
 * - yt-dlp `yt_dlp/utils/networking.py`, random_user_agent (the WEB client sets no user agent of its own).
 * Re-check against both when a call starts failing (architecture §4.8).
 */
object ClientProfiles {
    /** Signed in with the device-code token. yt-dlp `tv`. */
    val TV = ClientProfile(
        key = "tv",
        name = "TVHTML5",
        nameId = 7,
        version = "7.20260707.07.00",
        userAgent = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/25.lts.30.1034943-gold (unlike Gecko), Unknown_TV_Unknown_0/Unknown (Unknown, Unknown)",
        signedIn = true,
    )

    /**
     * Signed out. yt-dlp `android_vr`, same values in YouTube.js.
     * yt-dlp notes: a clientVersion above 1.65 may get SABR-only streams, and since 2026-08-17
     * all formats are 403'd at 1.65.10 without a proof-of-origin token. P1-6 measures this.
     */
    val ANDROID_VR = ClientProfile(
        key = "android_vr",
        name = "ANDROID_VR",
        nameId = 28,
        version = "1.65.10",
        userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
        signedIn = false,
        contextExtras = mapOf(
            "deviceMake" to "Oculus",
            "deviceModel" to "Quest 3",
            "androidSdkVersion" to 32,
            "osName" to "Android",
            "osVersion" to "12L",
        ),
    )

    /** Signed out. yt-dlp `web`. */
    val WEB = ClientProfile(
        key = "web",
        name = "WEB",
        nameId = 1,
        version = "2.20260708.00.00",
        userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36",
        signedIn = false,
    )

    /**
     * User agent for fetching the TV page and its script, where the sign-in client identity is read.
     * YouTube.js `CLIENTS.TV.USER_AGENT`. The longer Cobalt agent in [TV] is served a page without
     * the `base-js` script (seen 2026-12-17), so sign-in keeps this one.
     */
    const val TV_SIGN_IN_PAGE_USER_AGENT = "Mozilla/5.0 (ChromiumStylePlatform) Cobalt/Version"

    /**
     * The user agent to fetch a stream URL's bytes with, when the URL was signed for a client whose app
     * must be the one asking: NewPipe's `VISIONOS` URLs (`c=VISIONOS`). Null for any other URL.
     * Taken from NewPipeExtractor itself, so it follows the extractor's visionOS client version, as
     * NewPipe's own player does (`YoutubeHttpDataSource`, TeamNewPipe/NewPipe dev, read 2026-12-18).
     */
    fun streamUserAgent(url: String): String? =
        if (org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.isVisionOsStreamingUrl(url))
            org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper.getVisionOsUserAgent(null)
        else null

    val all = listOf(TV, ANDROID_VR, WEB)

    fun byKey(key: String): ClientProfile? = all.firstOrNull { it.key.equals(key, ignoreCase = true) }

    /** LNG-1: every profile asks for English. No setting. */
    const val LANGUAGE = "en"
    const val REGION = "US"
}
