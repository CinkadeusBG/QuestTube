package com.questtube.screen

/**
 * Blend Mode (issue #56): the video's edges fade out, so the room shows through them. Off by default.
 * The slider is 0..1; [fadeUv] turns it into how far in from each edge the fade runs, in panel UV, and
 * [aspect] keeps that fade the same width on every side of a picture that is not square.
 *
 * Pure, so the fade is tested on the PC. The shader `questtube_video` does the same arithmetic.
 */
object VideoBlend {
    const val DEFAULT_AMOUNT = 0.4f
    /** A little softening as soon as the switch is on, so the slider at 0 is not the same as off. */
    const val MIN_FADE = 0.03f
    /** At full, a bit under a quarter of the short side: the middle of the picture stays solid. */
    const val MAX_FADE = 0.22f

    /** Set before the first panel build from the saved setting, so the first picture already has it. */
    @Volatile var startOn = false

    /** Read by the video panel's registration when it is built. */
    @Volatile var buildOn = false

    fun clampAmount(value: Float): Float = value.coerceIn(0f, 1f)

    /** How far the fade runs in from each edge, in UV of the short side. 0 when Blend Mode is off. */
    fun fadeUv(on: Boolean, amount: Float): Float =
        if (!on) 0f else MIN_FADE + clampAmount(amount) * (MAX_FADE - MIN_FADE)

    /** Width over height of the picture as it sits on the screen. */
    fun aspect(fit: VideoFit.Fit): Float {
        val w = ScreenPlacement.WIDTH_METERS * fit.x
        val h = ScreenPlacement.HEIGHT_METERS * fit.y
        return if (h <= 0f) 1f else w / h
    }

    /**
     * Alpha at panel UV [u], [v] (0..1). [fade] is [fadeUv]; [aspect] is width/height. 1 in the middle,
     * 0 on the rim, a smoothstep between.
     */
    fun alpha(u: Float, v: Float, fade: Float, aspect: Float): Float {
        if (fade <= 0f) return 1f
        val a = if (aspect <= 0f) 1f else aspect
        // Distance to the nearest edge, in units of the short side, so a wide picture fades equally.
        val dx = minOf(u, 1f - u) * a
        val dy = minOf(v, 1f - v)
        val edge = minOf(dx, dy)
        val t = (edge / fade).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
