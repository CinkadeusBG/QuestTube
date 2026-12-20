package com.questtube.scene

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.SystemBase
import com.meta.spatial.core.Vector3
import com.meta.spatial.core.Vector4
import com.meta.spatial.runtime.AddressMode
import com.meta.spatial.runtime.BlendMode
import com.meta.spatial.runtime.DepthWrite
import com.meta.spatial.runtime.Filter
import com.meta.spatial.runtime.MaterialSidedness
import com.meta.spatial.runtime.SamplerConfig
import com.meta.spatial.runtime.SceneMaterial
import com.meta.spatial.runtime.SceneMaterialAttribute
import com.meta.spatial.runtime.SceneMaterialDataType
import com.meta.spatial.runtime.SceneMesh
import com.meta.spatial.runtime.SceneTexture
import com.meta.spatial.runtime.SortOrder
import com.meta.spatial.runtime.TriangleMesh
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.Visible
import com.questtube.QuestLog
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The backdrop's dome (`planning/07-environments.md` 5.2): a big bowl over the room, drawn from the inside
 * with our shader `questtube_sky`, an equirectangular picture wrapped round it. Hidden for the void, so the
 * dark room draws exactly as it did before there were environments.
 */
class SkyDome(activity: AppSystemActivity) {
    private val blank = SceneTexture(Color.valueOf(0f, 0f, 0f, 1f))

    val material: SceneMaterial = SceneMaterial.custom(
        SHADER,
        // The order fixes the shader bindings (skyBinding*.glsl): textures from binding 1, vec4s in binding 0.
        arrayOf(
            SceneMaterialAttribute("sky", SceneMaterialDataType.Texture2D),
            SceneMaterialAttribute("skyParams", SceneMaterialDataType.Vector4),
            SceneMaterialAttribute("skyHorizon", SceneMaterialDataType.Vector4),
        ),
    ).apply {
        setTexture("sky", blank)
        setAttribute("skyParams", Vector4(0f, 0f, 0f, 0f))
        setAttribute("skyHorizon", Vector4(0f, 0.2f, 0f, 0f))
        setBlendMode(BlendMode.OPAQUE)
        // No setStereoMode: it writes a `stereoParams` uniform, and a material without one fails a native
        // assert at start (seen 19 Dec 2026). The sky is the same in both eyes.
        // Seen from the inside.
        setSidedness(MaterialSidedness.DOUBLE_SIDED)
    }

    private val entity: Entity
    private var picture: SceneTexture? = null
    private var pictureSize = 0 to 0

    init {
        activity.registerMeshCreator(MESH_URI) { _ -> SceneMesh.fromTriangleMesh(dome(RADIUS_METERS, material), false) }
        entity = Entity.create(listOf(Mesh(Uri.parse(MESH_URI)), Transform(Pose(Vector3(0f, 0f, 0f))), Visible(false)))
    }

    var visible: Boolean = false
        set(value) { if (field != value) { field = value; entity.setComponent(Visible(value)) } }

    /**
     * Turns the whole sky with the floor (issue #19's height and tilt, for watching lying down): the floor is
     * what reads as level, so the sky's horizon lies along it. [q] is w, x, y, z, as `FloorFrame.quaternion`.
     */
    fun setTilt(q: FloatArray) {
        if (tilt != null && q.contentEquals(tilt)) return
        tilt = q.copyOf()
        entity.setComponent(Transform(Pose(Vector3(0f, 0f, 0f), Quaternion(q[0], q[1], q[2], q[3]))))
    }

    private var tilt: FloatArray? = null

    /**
     * Fills the sky with a picture: [pixels] as `Bitmap.copyPixelsToBuffer` gives them. One texture is made
     * the first time and refilled after that, since a destroyed texture's memory is not given back until
     * another is made (measured 19 Dec 2026: two 8K pictures were held at once). A picture of another size
     * gets a new texture. No mips: the shader reads level 0 only.
     */
    fun setPicture(pixels: ByteBuffer, width: Int, height: Int, rowBytes: Int) {
        var texture = picture
        if (texture == null || pictureSize != (width to height)) {
            val old = texture
            texture = SceneTexture(width, height, 1, SAMPLER, Color.valueOf(0f, 0f, 0f, 1f))
            material.setTexture("sky", texture)
            old?.destroy()
            picture = texture
            pictureSize = width to height
        }
        texture.update(pixels, width, height, rowBytes)
    }

    /**
     * Sent every frame. [yawDegrees] turns the picture about the up axis; the sky fades to black between the
     * heights [from] and [to] (sines of the elevation).
     *
     * The last number of each vector is not read by the shader and changes every frame. Without that, a value
     * that stays the same is sent once, and what the GPU holds can then be stale: after a new picture went in,
     * the test grid drew with the horizon fade the material was made with, not the one sent since
     * (19 Dec 2026).
     */
    fun setLook(brightness: Float, yawDegrees: Float, from: Float, to: Float, dither: Float, flash: Float = 0f) {
        tick = if (tick == 0f) 1f else 0f
        val turns = yawDegrees / 360f
        // [flash]: the sleep timer's red (issue #29), 1 while it takes the whole sky's place.
        material.setAttribute("skyParams", Vector4(brightness, turns - kotlin.math.floor(turns), flash, tick))
        material.setAttribute("skyHorizon", Vector4(from, to, dither, tick))
    }

    private var tick = 0f

    companion object {
        const val SHADER = "questtube_sky"
        private const val MESH_URI = "mesh://questtube_sky"
        /** Far past everything in the room, and inside the SDK's own skybox distance (950 m). */
        private const val RADIUS_METERS = 500f
        private const val SEGMENTS = 64
        /** The picture wraps round the sky, so its left and right edges blend; top and bottom do not. */
        private val SAMPLER = SamplerConfig(Filter.LINEAR, Filter.LINEAR, Filter.LINEAR, AddressMode.REPEAT, AddressMode.CLAMP_TO_EDGE, 0f)
        private const val RINGS = 32
        /**
         * The dome stops this far below the horizon. Every backdrop has faded to black by the horizon and the
         * floor covers what is under it, so there is nothing to draw lower down, and less to fill.
         */
        const val LOWEST_DEGREES = -12.0

        /**
         * The sky from [LOWEST_DEGREES] to straight up, about the origin, each point knowing its place in an
         * equirectangular picture: the picture's centre column at the app's +Z (the screen's home), its right
         * half toward +X (the viewer's right), its top straight up. The vertices are given in the app's own
         * axes. The renderer turns Z over on the way to the shader (as the floor found), so a shader that
         * reads the mesh position sees -Z here; `questtube_sky` reads only its height.
         * Checked on the headset with the test grid, 19 Dec 2026: FRONT over the screen, writing the right
         * way round. With Z negated here the writing was backwards and BACK was in front.
         */
        private fun dome(radius: Float, material: SceneMaterial): TriangleMesh {
            val across = SEGMENTS + 1
            val count = across * (RINGS + 1)
            val indexCount = SEGMENTS * RINGS * 6
            val mesh = TriangleMesh(count, indexCount, intArrayOf(0, indexCount), arrayOf(material))
            val vertices = FloatArray(count * 3)
            val normals = FloatArray(count * 3)
            val uvs = FloatArray(count * 2)
            val lowest = Math.toRadians(LOWEST_DEGREES)
            for (r in 0..RINGS) {
                val lat = (PI / 2 - (PI / 2 - lowest) * r / RINGS).toFloat()
                for (s in 0..SEGMENTS) {
                    // Longitude in the picture: -180 at its left edge, 0 at its centre, 180 at its right.
                    val lon = (-PI + 2 * PI * s / SEGMENTS).toFloat()
                    val i = r * across + s
                    val x = cos(lat) * sin(lon)
                    val y = sin(lat)
                    val z = cos(lat) * cos(lon)
                    vertices[i * 3] = x * radius; vertices[i * 3 + 1] = y * radius; vertices[i * 3 + 2] = z * radius
                    normals[i * 3] = -x; normals[i * 3 + 1] = -y; normals[i * 3 + 2] = -z
                    uvs[i * 2] = s.toFloat() / SEGMENTS; uvs[i * 2 + 1] = (0.5 - lat / PI).toFloat()
                }
            }
            mesh.updateGeometry(0, vertices, normals, uvs, IntArray(count) { Color.WHITE })
            val indices = IntArray(indexCount)
            var n = 0
            for (r in 0 until RINGS) for (s in 0 until SEGMENTS) {
                val a = r * across + s
                val b = a + across
                indices[n++] = a; indices[n++] = b; indices[n++] = a + 1
                indices[n++] = a + 1; indices[n++] = b; indices[n++] = b + 1
            }
            mesh.updatePrimitives(0, indices)
            return mesh
        }
    }
}

/**
 * A sky's stars as points of light ([StarPoints]), drawn over the dome and added to it. Built the first
 * time an environment with a star file shows, and kept: showing it again is one switch.
 */
class StarField(private val activity: AppSystemActivity) {
    val material: SceneMaterial = SceneMaterial.custom(
        SHADER,
        // The order fixes the shader bindings (starBinding*.glsl).
        arrayOf(
            SceneMaterialAttribute("skyParams", SceneMaterialDataType.Vector4),
            SceneMaterialAttribute("skyHorizon", SceneMaterialDataType.Vector4),
        ),
    ).apply {
        setAttribute("skyParams", Vector4(0f, 0f, 0f, 0f))
        setAttribute("skyHorizon", Vector4(0f, 0.2f, 0f, 0f))
        // Light added to the sky behind: two stars close together both show, and a star's square leaves
        // the sky round it as it was. Drawn after everything solid and behind all of it; nothing is behind
        // a star, so it leaves no depth.
        setBlendMode(BlendMode.ADDITIVE)
        setSortOrder(SortOrder.TRANSLUCENT)
        setDepthWrite(DepthWrite.DISABLE)
        setSidedness(MaterialSidedness.DOUBLE_SIDED)
        // No setStereoMode, as SkyDome.
    }

    /** The star file showing, and each file's entities once built. */
    private var showing: String? = null
    private val built = HashMap<String, List<Entity>>()
    private var shown = false
    private var tilt: FloatArray? = null
    private var tick = 0f

    /** True once [asset]'s stars are in the scene, so they need not be read again. */
    fun has(asset: String): Boolean = built.containsKey(asset)

    /** Puts [asset]'s stars in the scene, hidden. [meshes] from `StarPoints.meshes`, made off the main thread. */
    fun build(asset: String, meshes: List<StarPoints.Quads>) {
        if (built.containsKey(asset)) return
        built[asset] = meshes.mapIndexed { i, quads ->
            val uri = "$MESH_URI/${built.size}/$i"
            activity.registerMeshCreator(uri) { _ ->
                val mesh = TriangleMesh(quads.vertices.size / 3, quads.indices.size, intArrayOf(0, quads.indices.size), arrayOf(material))
                mesh.updateGeometry(0, quads.vertices, quads.normals, quads.uvs, quads.colours)
                mesh.updatePrimitives(0, quads.indices)
                SceneMesh.fromTriangleMesh(mesh, false)
            }
            Entity.create(listOf(Mesh(Uri.parse(uri)), Transform(pose()), Visible(false)))
        }
    }

    /** Which star file shows, if any, and whether the sky is showing at all. */
    fun show(asset: String?, visible: Boolean) {
        val want = if (visible) asset?.takeIf { built.containsKey(it) } else null
        if (want == showing && shown == (want != null)) return
        showing?.let { old -> if (old != want) built[old]?.forEach { it.setComponent(Visible(false)) } }
        want?.let { built[it]?.forEach { e -> e.setComponent(Transform(pose())); e.setComponent(Visible(true)) } }
        showing = want
        shown = want != null
    }

    /** As `SkyDome.setTilt`: the stars turn with the floor. */
    fun setTilt(q: FloatArray) {
        if (tilt != null && q.contentEquals(tilt)) return
        tilt = q.copyOf()
        showing?.let { built[it]?.forEach { e -> e.setComponent(Transform(pose())) } }
    }

    private fun pose(): Pose = tilt?.let { Pose(Vector3(0f, 0f, 0f), Quaternion(it[0], it[1], it[2], it[3])) } ?: Pose(Vector3(0f, 0f, 0f))

    /** As `SkyDome.setLook`, every frame, with the same changing last number. */
    fun setLook(brightness: Float, yawDegrees: Float, from: Float, to: Float) {
        tick = if (tick == 0f) 1f else 0f
        val turns = yawDegrees / 360f
        material.setAttribute("skyParams", Vector4(brightness, turns - kotlin.math.floor(turns), 0f, tick))
        material.setAttribute("skyHorizon", Vector4(from, to, 0f, tick))
    }

    companion object {
        const val SHADER = "questtube_stars"
        private const val MESH_URI = "mesh://questtube_stars"
        /** Just inside the dome (500 m), so the stars are in front of it. */
        const val RADIUS_METERS = 480f
    }
}

/**
 * Which environment shows (`planning/07-environments.md` 5.2, 5.3). Holds the choice and the dimming, loads
 * a backdrop's picture off the main thread, and has [EnvironmentSystem] fade between skies. One picture is
 * in memory at a time.
 */
class EnvironmentController(private val activity: AppSystemActivity, private val debug: Boolean) {
    private val tag = QuestLog.tag("Environment")
    private val sky = SkyDome(activity)
    private val starField = StarField(activity)
    private val fader = EnvironmentFader()

    /** The environment chosen. Changing it starts the fade. */
    var current: EnvironmentSpec = EnvironmentCatalog.void
        private set

    /** How far a playing video dims the sky, 0..1. */
    @Volatile var dim: Float = DEFAULT_DIM

    /** True while a VR180 video surrounds the viewer: no sky in the picture. */
    @Volatile var hidden: Boolean = false

    /**
     * True while the sleep timer goes off (issue #29): the sky flashes ([AlarmFlash]). In the dark room the
     * dome, which is otherwise not drawn there, shows for as long: red, then black, twice a second.
     */
    @Volatile var alarm: Boolean = false
    private var alarmSinceMs = 0L

    // Debug tuning (`env-yaw`, `env-look`). Not saved.
    @Volatile var yawOffsetDegrees: Float = 0f
    @Volatile var dither: Float = DITHER
    @Volatile var horizonOverride: Pair<Float, Float>? = null

    /** A picture decoded off the main thread, waiting to go to the GPU. Null [pixels]: it did not load. */
    private class Loaded(
        val id: String, val pixels: ByteBuffer?, val width: Int, val height: Int, val rowBytes: Int, val decodeMs: Long,
        /** The star file's meshes, if the environment has one and it was not already in the scene. */
        val stars: List<StarPoints.Quads>? = null,
    )
    @Volatile private var loaded: Loaded? = null
    @Volatile private var loading: String? = null
    private var shownSpec: EnvironmentSpec = EnvironmentCatalog.void
    private var lastMs = 0L
    private var lastLoad = "none yet"

    fun select(id: String?): EnvironmentSpec {
        current = EnvironmentCatalog.byId(id, debug)
        fader.want(current.id)
        return current
    }

    /**
     * Once a frame, on the main thread. [playing] is true while a video's picture is on the screen;
     * [floorTurn] is the floor's turn from level (w, x, y, z), which the sky follows.
     */
    fun frame(playing: Boolean, floorTurn: FloatArray) {
        val now = SystemClock.uptimeMillis()
        val dt = if (lastMs == 0L) 0f else (now - lastMs).toFloat()
        lastMs = now

        val want = fader.step(dt, playing)
        if (want != null) swapTo(want)

        val flashing = alarm
        if (!flashing) alarmSinceMs = 0L else if (alarmSinceMs == 0L) alarmSinceMs = now
        val flash = if (flashing) AlarmFlash.level(now - alarmSinceMs) else 0f

        sky.visible = (fader.visible || flashing) && !hidden
        starField.show(shownSpec.stars, fader.visible && !hidden)
        if (fader.visible || flashing) {
            sky.setTilt(floorTurn)
            starField.setTilt(floorTurn)
            val h = horizonOverride ?: (shownSpec.horizonFrom to shownSpec.horizonTo)
            // The dark room has no picture: only the flash shows on its dome.
            val brightness = if (fader.visible) fader.brightness(shownSpec, dim) else 0f
            val yaw = shownSpec.frontYawDegrees + yawOffsetDegrees
            sky.setLook(brightness, yaw, h.first, h.second, dither, flash)
            starField.setLook(brightness, yaw, h.first, h.second)
        }
    }

    /** The sky is dark and [id]'s picture is wanted: start loading it, or take it if it has arrived. */
    private fun swapTo(id: String) {
        val spec = EnvironmentCatalog.byId(id, debug)
        val asset = spec.asset
        if (asset == null) {
            sky.visible = false
            shownSpec = spec
            fader.swapped(spec.id)
            Log.i(tag, "environment ${spec.id}: no sky")
            return
        }
        val ready = loaded
        if (ready != null) {
            loaded = null
            if (ready.id != id) return
            val pixels = ready.pixels
            if (pixels == null) {
                // The picture is missing or will not decode: the dark room, not a broken sky.
                Log.w(tag, "environment $id: picture $asset did not load, showing the dark room")
                select(EnvironmentCatalog.VOID)
                return
            }
            val t0 = SystemClock.uptimeMillis()
            sky.setPicture(pixels, ready.width, ready.height, ready.rowBytes)
            val starsAsset = spec.stars
            if (starsAsset != null && ready.stars != null) starField.build(starsAsset, ready.stars)
            val uploadMs = SystemClock.uptimeMillis() - t0
            lastLoad = "$id ${ready.width}x${ready.height}, decode ${ready.decodeMs} ms off the main thread, upload $uploadMs ms on it" +
                when {
                    starsAsset == null -> ""
                    ready.stars != null -> ", ${ready.stars.sumOf { it.stars }} stars built"
                    starField.has(starsAsset) -> ", stars kept"
                    else -> ", stars did not load"
                }
            shownSpec = spec
            fader.swapped(spec.id)
            Log.i(tag, "environment $lastLoad")
            return
        }
        if (loading == id) return
        loading = id
        val starsAsset = spec.stars?.takeUnless { starField.has(it) }
        Thread({
            val t0 = SystemClock.uptimeMillis()
            var result = Loaded(id, null, 0, 0, 0, 0)
            try {
                val bitmap = activity.assets.open(asset).use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 })
                }
                if (bitmap != null) {
                    // The copy for the GPU is made here too, so the main thread only hands it over.
                    val pixels = ByteBuffer.allocateDirect(bitmap.rowBytes * bitmap.height)
                    bitmap.copyPixelsToBuffer(pixels)
                    pixels.rewind()
                    val width = bitmap.width
                    val height = bitmap.height
                    val rowBytes = bitmap.rowBytes
                    bitmap.recycle()
                    // A sky without its points of light still shows: the picture has the band and the dust.
                    val stars = starsAsset?.let { file ->
                        val bytes = try { activity.assets.open(file).use { it.readBytes() } } catch (e: java.io.IOException) { null }
                        bytes?.let { StarPoints.parse(it) }?.let { StarPoints.meshes(it, StarField.RADIUS_METERS) }
                            ?: run { Log.w(tag, "environment $id: no stars from $file"); null }
                    }
                    result = Loaded(id, pixels, width, height, rowBytes, SystemClock.uptimeMillis() - t0, stars)
                }
            } catch (e: java.io.IOException) {
                Log.w(tag, "environment $id: ${e.javaClass.simpleName} reading $asset")
            } catch (e: OutOfMemoryError) {
                Log.w(tag, "environment $id: out of memory decoding $asset")
            }
            loaded = result
            loading = null
        }, "environment-load").start()
    }

    fun describe(): String =
        "environment ${current.id} (${current.name}), showing ${fader.shown}, fade ${"%.2f".format(fader.level)}, " +
            "playing ${"%.2f".format(fader.playingLevel)}, dim ${"%.2f".format(dim)}, brightness ${"%.3f".format(fader.brightness(shownSpec, dim))}, " +
            "yaw ${shownSpec.frontYawDegrees + yawOffsetDegrees}, dither $dither, " +
            "horizon ${horizonOverride ?: (shownSpec.horizonFrom to shownSpec.horizonTo)}, hidden $hidden, alarm $alarm, last load: $lastLoad; " +
            "offered: ${EnvironmentCatalog.offered(debug).joinToString(" ") { it.id }}"

    companion object {
        /** The sky at 40% while a video plays, until the owner sets it. */
        const val DEFAULT_DIM = 0.6f
        /** About one step of an 8-bit display from end to end: enough to break up bands in a dim, smooth sky. */
        const val DITHER = 0.004f
    }
}

/** Runs the environment each frame. [playing]: a video's picture is on the screen. [floorTurn]: `FloorFrame.quaternion`. */
class EnvironmentSystem(
    private val environment: EnvironmentController,
    private val floorTurn: () -> FloatArray,
    private val playing: () -> Boolean,
) : SystemBase() {
    override fun execute() = environment.frame(playing(), floorTurn())
}
