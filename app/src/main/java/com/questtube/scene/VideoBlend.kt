package com.questtube.scene

/**
 * Blend Mode (issue #56): a switch and a slider that soften the video panel's edges so the room
 * shows through. Pure Kotlin, tested on the PC. The activity saves the choice and the panel's
 * effect shader reads [fadeWidth].
 */
object VideoBlend {
    /** Off until the owner turns it on, so the picture stays as it was. */
    const val DEFAULT_ON = false
    /** Slider position when Blend Mode is first turned on. */
    const val DEFAULT_AMOUNT = 0.4f
    /** UV width of the fade at slider 0: a thin soften, still visible. */
    const val MIN_FADE = 0.02f
    /** UV width of the fade at slider 1: a wide, cinema-like edge. */
    const val MAX_FADE = 0.22f
    const val PREF_ON = "blend_mode"
    const val PREF_AMOUNT = "blend_amount"
    /** View-uniform the effect shader reads (`questtube_blend.frag`). */
    const val SHADER_PARAM = "userParam0"
    const val SHADER = "questtube_blend.frag"

    fun clampAmount(amount: Float): Float = amount.coerceIn(0f, 1f)

    /** How far in from each edge the picture fades, in UV. 0 when Blend Mode is off. */
    fun fadeWidth(on: Boolean, amount: Float): Float {
        if (!on) return 0f
        val t = clampAmount(amount)
        return MIN_FADE + (MAX_FADE - MIN_FADE) * t
    }

    fun percentLabel(amount: Float): String = "${Math.round(clampAmount(amount) * 100f)}%"
}
