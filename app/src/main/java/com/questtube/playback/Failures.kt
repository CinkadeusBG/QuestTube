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

    /** Phase 10: a media server on the local network stopped answering, and the tries are used up. */
    const val SERVER_SILENT = "The media server isn't answering."

    /**
     * Phase 10: why a file from a media server stopped, in words for the screen. [httpCode] is the server's
     * refusal when there was one; [codeName] is the player's name for anything else.
     */
    fun file(httpCode: Int?, codeName: String): String = when {
        httpCode != null -> "The media server didn't send this file (HTTP $httpCode)."
        codeName.startsWith("ERROR_CODE_PARSING_") -> "This file can't play here: the player can't read this kind of file."
        codeName.startsWith("ERROR_CODE_DECOD") -> "This file can't play here: the headset couldn't decode it."
        else -> "This file can't play here."
    }

    /** Waits before each new try after the connection drops; after the last, the screen offers Try again. */
    val NETWORK_RETRY_DELAYS_MS = listOf(2_000L, 5_000L, 10_000L)

    /** The wait before try [attempt] (from 0), or null when the tries are used up. */
    fun networkRetryDelay(attempt: Int): Long? = NETWORK_RETRY_DELAYS_MS.getOrNull(attempt)
}
