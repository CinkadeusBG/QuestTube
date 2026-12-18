package com.questtube.display

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * P7-1: the display refresh rate for a video's frame rate. A rate that is a whole multiple of the frame
 * rate shows every frame for the same number of refreshes, so motion has no judder. The lowest such rate
 * wins, to keep the frame budget as large as possible.
 *
 * Quest 3's rates are 72, 80, 90, 96, 100 and 120 Hz ("Set Display Refresh Rates", Meta docs, updated
 * 2026-11-08). 96 and 100 Hz may be missing from the list an app sees, so they are asked for exactly
 * ([exact]) and can be refused.
 */
object DisplayRate {
    /** The rates the headset advertises; `Scene.setPreferredDisplayRate` snaps to these. */
    val ADVERTISED = listOf(72f, 80f, 90f, 120f)
    /** Rates Quest 3 has but may not advertise; `Scene.requestExactDisplayRate` may refuse them. */
    val EXACT = listOf(96f, 100f)

    /** The rate wanted for [fps]: the lowest whole multiple, or null when no rate fits (or [fps] is unknown). */
    fun forFrameRate(fps: Float?): Float? {
        if (fps == null || fps < 10f || fps > 120.5f) return null
        return (ADVERTISED + EXACT).sorted().firstOrNull { rate -> isMultiple(rate, fps) }
    }

    /** The rate wanted for [fps] among [ADVERTISED] alone, for when an exact request was refused. */
    fun fallbackFor(fps: Float?): Float? {
        if (fps == null || fps < 10f || fps > 120.5f) return null
        return ADVERTISED.firstOrNull { rate -> isMultiple(rate, fps) }
    }

    fun exact(rate: Float) = rate in EXACT

    /** Within 0.2%, so 23.976 counts as 24 and 59.94 as 60: the drift is one repeated frame every ~40 s. */
    private fun isMultiple(rate: Float, fps: Float): Boolean {
        val n = (rate / fps).roundToInt()
        return n >= 1 && abs(rate - n * fps) / rate < 0.002f
    }
}
