package com.questtube.display

import android.util.Log
import com.meta.spatial.core.SystemBase
import com.meta.spatial.runtime.Scene
import com.questtube.QuestLog

/**
 * P7-1: while a video plays, runs the display at a whole multiple of its frame rate ([DisplayRate]);
 * otherwise at the rate the app started with. [watching] says a video is on screen; [frameRate] is its frame
 * rate once known. While a video is starting the rate is held, so going from one video to the next does not
 * bounce through the browsing rate. A request is made only when the wanted rate changes. Logged under
 * QuestTube/Display.
 */
class DisplayRateSystem(
    private val scene: Scene,
    private val watching: () -> Boolean,
    private val frameRate: () -> Float?,
) : SystemBase() {
    private val tag = QuestLog.tag("Display")
    private var browseRate: Float? = null
    private var wanted: Float? = null

    /** What it is doing, for the `display` debug command. */
    fun describe() = "display ${"%.1f".format(scene.getConfirmedFrameRate())} Hz (browsing ${browseRate ?: "?"}, wanted ${wanted ?: "-"})"

    override fun execute() {
        val browse = browseRate ?: scene.getConfirmedFrameRate().takeIf { it > 0f }?.also {
            browseRate = it
            Log.i(tag, "browsing at $it Hz")
        } ?: return
        val isWatching = watching()
        val fps = if (isWatching) frameRate() ?: return else null
        val target = DisplayRate.forFrameRate(fps) ?: browse
        if (target == wanted) return
        wanted = target
        val exact = DisplayRate.exact(target)
        val ok = if (exact) scene.requestExactDisplayRate(target) else scene.setPreferredDisplayRate(target)
        if (ok) {
            Log.i(tag, "rate $target Hz for ${fps?.let { "%.3f fps".format(it) } ?: "browsing"}")
        } else {
            val fallback = (if (exact) DisplayRate.fallbackFor(fps) else null) ?: browse
            val fbOk = scene.setPreferredDisplayRate(fallback)
            Log.w(tag, "rate $target Hz refused for ${fps?.let { "%.3f fps".format(it) } ?: "browsing"}; $fallback Hz instead (${if (fbOk) "ok" else "refused too"})")
        }
    }
}
