package com.questtube.screen

/**
 * How much of the 16:9 screen box a video fills, as X and Y scale factors. The whole picture is shown:
 * wider than 16:9 keeps the full width, narrower keeps the full height. Nothing is cropped and the
 * quad has the video's own shape, so there are no bars. Pure, so it is tested on the PC.
 */
object VideoFit {
    const val BOX_ASPECT = ScreenPlacement.WIDTH_METERS / ScreenPlacement.HEIGHT_METERS

    data class Fit(val x: Float, val y: Float)

    fun fit(width: Int, height: Int, pixelRatio: Float = 1f): Fit {
        if (width <= 0 || height <= 0) return Fit(1f, 1f)
        val aspect = width * (if (pixelRatio > 0f) pixelRatio else 1f) / height
        // Within half a percent of 16:9 is 16:9: no point rescaling by a fraction of a pixel.
        if (kotlin.math.abs(aspect / BOX_ASPECT - 1f) < 0.005f) return Fit(1f, 1f)
        return if (aspect >= BOX_ASPECT) Fit(1f, BOX_ASPECT / aspect) else Fit(aspect / BOX_ASPECT, 1f)
    }
}
