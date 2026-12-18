package com.questtube.playback

import com.questtube.youtube.streams.StreamFailure

/** P5-9: what the screen says when a video can't play, and how a dropped connection is retried. Pure. */
object Failures {
    /** Why a lookup gave nothing playable, in words for the screen. [message] is YouTube's own reason. */
    fun reason(failure: StreamFailure, message: String?): String = when (failure) {
        StreamFailure.BOT_CHECK -> "YouTube wants to check this isn't a bot. Try again later."
        // Resolvers wrap YouTube's reason in their own text; only the quoted reason is for the screen.
        StreamFailure.UNPLAYABLE -> message?.let { Regex("\"([^\"]{3,200})\"").findAll(it).lastOrNull()?.groupValues?.get(1) }
            ?.let { if (it.endsWith(".")) it else "$it." } ?: "This video can't be played here."
        StreamFailure.ERROR -> "Couldn't load this video."
    }

    const val NO_FORMAT = "This headset can't decode any of this video's formats."
    const val CANT_PLAY = "This video can't play here."
    const val CONNECTION_LOST = "Connection lost. Trying again…"
    const val COULDNT_CONTINUE = "Couldn't continue this video."

    /** Waits before each new try after the connection drops; after the last, the screen offers Try again. */
    val NETWORK_RETRY_DELAYS_MS = listOf(2_000L, 5_000L, 10_000L)

    /** The wait before try [attempt] (from 0), or null when the tries are used up. */
    fun networkRetryDelay(attempt: Int): Long? = NETWORK_RETRY_DELAYS_MS.getOrNull(attempt)
}
