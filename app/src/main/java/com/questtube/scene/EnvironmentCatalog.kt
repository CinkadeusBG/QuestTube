package com.questtube.scene

/**
 * One place to watch from (`planning/07-environments.md`). The void is the dark room as it has always
 * been; every other environment is a backdrop: a picture of the sky behind the screen.
 */
data class EnvironmentSpec(
    val id: String,
    /** What the picker calls it. */
    val name: String,
    /** The equirectangular picture under `assets/`, or null for the void. */
    val asset: String? = null,
    /** How bright the picture is drawn, as a share of its own values. */
    val brightness: Float = 1f,
    /** Turns the picture so its best part is behind the screen's home position, degrees. */
    val frontYawDegrees: Float = 0f,
    /**
     * The sky fades to black between these heights, as the sine of the angle above the horizon, so it
     * meets the dark floor without an edge.
     */
    val horizonFrom: Float = 0.02f,
    val horizonTo: Float = 0.16f,
    /**
     * A star file under `assets/` ([StarPoints]), or null. Its stars are drawn as sharp points of light
     * over the picture, which then holds only what is soft: the glow of the band and the faintest dust.
     */
    val stars: String? = null,
    /** Only in debug builds: test pictures for the bench. */
    val debugOnly: Boolean = false,
)

/** The environments the app knows, in the order the top bar's icon steps through them. */
object EnvironmentCatalog {
    const val VOID = "void"

    val void = EnvironmentSpec(VOID, "Dark room")

    val all: List<EnvironmentSpec> = listOf(
        void,
        // Our own picture (tools/environments/make_stars.py).
        EnvironmentSpec("stars", "Stars", "environments/stars.jpg", horizonFrom = 0.0f, horizonTo = 0.22f, stars = "environments/stars.bin"),
        // The shortlist for the owner to choose from (D11): CC0 skies from Poly Haven, darkened. Sources and
        // what was done to each are in tools/environments/README.md. Each is turned so its best part is
        // over the screen or beside it, not hidden behind it.
        EnvironmentSpec("desert_night", "Desert night", "environments/desert_night.jpg", brightness = 0.85f, frontYawDegrees = 65f, horizonFrom = 0.0f, horizonTo = 0.14f),
        EnvironmentSpec("moonrise", "Moonrise", "environments/moonrise.jpg", brightness = 0.9f, frontYawDegrees = -24f, horizonFrom = 0.0f, horizonTo = 0.18f),
        EnvironmentSpec("night_clouds", "Night clouds", "environments/night_clouds.jpg", brightness = 0.7f, horizonFrom = 0.0f, horizonTo = 0.2f),
        EnvironmentSpec("test", "Test grid", "environments/test.png", horizonFrom = -1f, horizonTo = -0.99f, stars = "environments/test_stars.bin", debugOnly = true),
        EnvironmentSpec("test8k", "Test grid 8K", "environments/test8k.jpg", horizonFrom = -1f, horizonTo = -0.99f, debugOnly = true),
    )

    /** The environments this build offers. */
    fun offered(debug: Boolean): List<EnvironmentSpec> = all.filter { debug || !it.debugOnly }

    /** The environment saved as [id]. One that no longer exists, or was never set, is the void. */
    fun byId(id: String?, debug: Boolean = true): EnvironmentSpec = offered(debug).firstOrNull { it.id == id } ?: void

    /** The one after [id] in the picker's order, going round. Test pictures are stepped over. */
    fun next(id: String?, debug: Boolean = true): EnvironmentSpec {
        val ring = all.filter { !it.debugOnly }
        val at = ring.indexOfFirst { it.id == byId(id, debug).id }
        return ring[(at + 1) % ring.size]
    }
}

/**
 * The room flashing while the sleep timer goes off (issue #29). It is there to wake someone, so it is harsh
 * by the owner's word: the whole dome, the dark room's included, is full red or as it was, with nothing in
 * between. It starts lit the instant the alarm does, and is lit for the first half of every [PERIOD_MS].
 *
 * Two flashes a second. Do not shorten [PERIOD_MS] below 334 ms: more than three flashes a second of a full
 * field, and of saturated red above all, is the range that can set off a seizure in a photosensitive person.
 */
object AlarmFlash {
    const val PERIOD_MS = 500L
    /** How much of the sky the red takes while lit: all of it. */
    const val PEAK = 1f

    /** The light [sinceMs] after the alarm began: [PEAK] or 0, never between. */
    fun level(sinceMs: Long): Float =
        if (sinceMs.coerceAtLeast(0) % PERIOD_MS < PERIOD_MS / 2) PEAK else 0f
}

/**
 * When the sky changes and how bright it is, apart from the SDK so it can be tested. A switch fades the
 * old sky to black, changes the picture while nothing shows, and fades the new one up; the void has no
 * picture. A playing video dims the sky by the owner's setting.
 *
 * Call [step] once a frame. When it returns an id, the sky is dark and that environment's picture is
 * wanted: load it, then call [swapped].
 */
class EnvironmentFader(
    private val outMs: Float = 200f,
    private val inMs: Float = 240f,
    private val dimMs: Float = 600f,
) {
    /** The environment asked for. */
    var wanted: String = EnvironmentCatalog.VOID
        private set

    /** The environment whose picture is in the sky now. */
    var shown: String = EnvironmentCatalog.VOID
        private set

    /** The switch's fade: 0 is black, 1 is the picture at its full brightness. */
    var level: Float = 0f
        private set

    /** How far the dimming for a playing video has come in, 0..1. */
    var playingLevel: Float = 0f
        private set

    fun want(id: String) { wanted = id }

    fun step(dtMs: Float, playing: Boolean): String? {
        val dt = dtMs.coerceIn(0f, MAX_STEP_MS)
        playingLevel = approach(playingLevel, if (playing) 1f else 0f, dt / dimMs)
        if (shown != wanted) {
            level = approach(level, 0f, dt / outMs)
            return if (level == 0f) wanted else null
        }
        if (shown != EnvironmentCatalog.VOID) level = approach(level, 1f, dt / inMs)
        return null
    }

    /** The picture for [id] is in place (or, for the void, gone). It rises from black. */
    fun swapped(id: String) {
        shown = id
        level = 0f
    }

    /** True while there is a sky to draw. */
    val visible: Boolean get() = shown != EnvironmentCatalog.VOID

    /** What the shader multiplies the picture by. [dim] is the setting: 0 leaves the sky alone, 1 turns it off. */
    fun brightness(spec: EnvironmentSpec, dim: Float): Float =
        spec.brightness * smooth(level) * (1f - dim.coerceIn(0f, 1f) * smooth(playingLevel))

    private fun approach(from: Float, to: Float, by: Float): Float =
        if (from < to) minOf(to, from + by) else maxOf(to, from - by)

    private fun smooth(x: Float): Float = x * x * (3f - 2f * x)

    companion object {
        /** A long frame (a picture loading) must not finish a fade in one step. */
        const val MAX_STEP_MS = 50f
    }
}
