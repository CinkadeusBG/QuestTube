package com.questtube.scene

import android.graphics.Color
import android.net.Uri
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.SystemBase
import com.meta.spatial.core.Vector3
import com.meta.spatial.core.Vector4
import com.meta.spatial.runtime.BlendMode
import com.meta.spatial.runtime.PanelSceneObject
import com.meta.spatial.runtime.SceneMaterial
import com.meta.spatial.runtime.SceneMaterialAttribute
import com.meta.spatial.runtime.SceneMaterialDataType
import com.meta.spatial.runtime.SceneMesh
import com.meta.spatial.runtime.SceneTexture
import com.meta.spatial.runtime.StereoMode
import com.meta.spatial.runtime.TriangleMesh
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.SceneObjectSystem
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.getAbsoluteTransform
import com.questtube.screen.ScreenPlacement

/**
 * The floor (03-architecture.md section 9): a large quad drawn with our shader `questtube_floor`, a dark
 * base colour plus the screen's glow and a faint blurred reflection, from Meta's hero lighting.
 * [GlowFloorSystem] tells it where the screen is and gives it the picture.
 */
class GlowFloor(activity: AppSystemActivity) {
    val material: SceneMaterial = SceneMaterial.custom(
        SHADER,
        // The order fixes the shader bindings (floorBinding*.glsl): textures from binding 1, vec4s in binding 0.
        arrayOf(
            SceneMaterialAttribute("emissive", SceneMaterialDataType.Texture2D),
            SceneMaterialAttribute("emissiveFactor", SceneMaterialDataType.Vector4),
            SceneMaterialAttribute("albedoFactor", SceneMaterialDataType.Vector4),
            SceneMaterialAttribute("matParams", SceneMaterialDataType.Vector4),
            SceneMaterialAttribute("stereoParams", SceneMaterialDataType.Vector4),
            SceneMaterialAttribute("floorParams", SceneMaterialDataType.Vector4),
            SceneMaterialAttribute("screenUp", SceneMaterialDataType.Vector4),
            SceneMaterialAttribute("viewer", SceneMaterialDataType.Vector4),
            SceneMaterialAttribute("floorFade", SceneMaterialDataType.Vector4),
        ),
    ).apply {
        setTexture("emissive", SceneTexture(Color.valueOf(0f, 0f, 0f, 1f)))
        setAttribute("emissiveFactor", Vector4(0f, 1.5f, 3.5f, ScreenPlacement.WIDTH_METERS))
        setAttribute("albedoFactor", Vector4(1f, 0f, 0f, ScreenPlacement.HEIGHT_METERS))
        setAttribute("screenUp", Vector4(0f, 1f, 0f, 0f))
        setAttribute("viewer", Vector4(0f, 1.6f, 0f, 0f))
        setAttribute("floorFade", Vector4(FADE_START_METERS, FADE_END_METERS, 0f, 0f))
        setAttribute("matParams", Vector4(0f, 0f, 0f, 0f))
        setAttribute("stereoParams", Vector4(0f, 0f, 1f, 1f))
        setBlendMode(BlendMode.OPAQUE)
        setStereoMode(StereoMode.None)
    }

    /** The floor's own colour, linear grey. */
    var base: Float = BASE
        set(value) { field = value; applyFloorParams() }

    /** How strongly the glow shows: hero lighting's strength (its falloff and brightness). 0 = none. */
    var strength: Float = STRENGTH
        set(value) { field = value; applyMatParams() }

    /** The light pool under the screen, as a share of hero lighting's own; the reflection is not affected. */
    var light: Float = LIGHT
        set(value) { field = value; applyMatParams() }

    /** The reflection, as a share of hero lighting's own. */
    var reflection: Float = REFLECTION
        set(value) { field = value; applyMatParams() }

    /** A multiplier on the glow's final colour. */
    var gain: Float = GAIN
        set(value) { field = value; applyFloorParams() }

    /** Debug: the shader paints where it puts the screen and the viewer (questtube_floor.frag). */
    var debugView: Boolean = false
        set(value) { field = value; applyMatParams() }

    /**
     * False while browsing (issue #9): the page scrolling in the floor's reflection made you feel sick, so
     * only the picture of a playing video is reflected. The light pool stays.
     */
    var reflecting: Boolean = true
        set(value) { if (field != value) { field = value; applyMatParams() } }

    /** False while there is no picture to glow from: the plain floor. */
    var lit: Boolean = false
        set(value) { if (field != value) { field = value; applyMatParams() } }

    private val entity: Entity

    init {
        activity.registerMeshCreator(MESH_URI) { _ -> SceneMesh.fromTriangleMesh(floorMesh(SIZE_METERS, material), false) }
        entity = Entity.create(listOf(Mesh(Uri.parse(MESH_URI)), Transform(Pose(Vector3(0f, 0f, 0f)))))
        applyFloorParams()
        applyMatParams()
    }

    /** False while a 360 video surrounds the viewer (P8-2): no floor in the picture. */
    var visible: Boolean = true
        set(value) { if (field != value) { field = value; applyVisible() } }

    /**
     * True while the screen reaches down through the floor (issue #10). The floor is drawn over the video's
     * layer, so it would cut the bottom off the picture; it goes until the screen is back above it.
     */
    var screenThrough: Boolean = false
        set(value) { if (field != value) { field = value; applyVisible() } }

    private fun applyVisible() = entity.setComponent(com.meta.spatial.toolkit.Visible(visible && !screenThrough))

    fun setPicture(texture: SceneTexture) = material.setTexture("emissive", texture)

    /**
     * Your floor height and tilt (issue #19). The floor entity is moved and turned to match, and everything
     * the shader is given is put in the floor's own space, so the glow and reflection stay where they were
     * relative to the screen.
     */
    var adjust: FloorAdjust = FloorAdjust()
        set(value) { field = value.clamped(); place() }

    /** Where the floor is now, in the app's world. */
    var frame: FloorFrame = FloorFrame.of(V3(0f, 0f, 1f), FloorAdjust())
        private set

    /**
     * The screen's centre (the face of the screen) and its right and up vectors in the app's world, and its
     * size in metres. The shader works in the floor mesh's own space, which runs the opposite way to the
     * app's world along Z (as Meta's sample notes, "change in handedness"; seen with the debug view on
     * 18 Dec 2026), so Z is flipped here before the values go in. A moved floor (issue #19) is undone first:
     * the values are taken into the floor's own axes, then flipped.
     */
    fun setScreen(pose: Pose, width: Float, height: Float) {
        lastScreen = pose
        lastSize = width to height
        place()
    }

    /** Moves the floor to [adjust] for the screen where it is, and gives the shader the screen in floor space. */
    private fun place() {
        val pose = lastScreen
        frame = FloorFrame.of(pose?.t?.let(::v3) ?: V3(0f, 0f, 1f), adjust)
        val q = frame.quaternion()
        entity.setComponent(Transform(Pose(Vector3(frame.origin.x, frame.origin.y, frame.origin.z), Quaternion(q[0], q[1], q[2], q[3]))))
        if (pose != null) {
            val (width, height) = lastSize
            val c = frame.toLocal(v3(pose.t))
            val right = frame.unrotate(v3(pose.q.times(Vector3(1f, 0f, 0f))))
            val up = frame.unrotate(v3(pose.q.times(Vector3(0f, 1f, 0f))))
            material.setAttribute("emissiveFactor", Vector4(c.x, c.y, -c.z, width))
            material.setAttribute("albedoFactor", Vector4(right.x, right.y, -right.z, height))
            material.setAttribute("screenUp", Vector4(up.x, up.y, -up.z, 0f))
        }
        lastViewer?.let(::setViewer)
    }

    /** The viewer's head centre in the app's world, taken into floor space as in [setScreen]: the reflection's eye. */
    fun setViewer(head: Vector3) {
        lastViewer = head
        val h = frame.toLocal(v3(head))
        material.setAttribute("viewer", Vector4(h.x, h.y, -h.z, 0f))
    }

    /** How far above this floor the lowest point of the screen is (issue #10), for a screen at [pose]. */
    fun screenLowestAbove(pose: Pose, width: Float, height: Float): Float = with(FloorFrame) {
        frame.lowestAbove(v3(pose.t), v3(pose.q.times(Vector3(1f, 0f, 0f))), v3(pose.q.times(Vector3(0f, 1f, 0f))), width, height)
    }

    private var lastScreen: Pose? = null
    private var lastSize = ScreenPlacement.WIDTH_METERS to ScreenPlacement.HEIGHT_METERS
    private var lastViewer: Vector3? = null

    private fun v3(v: Vector3) = V3(v.x, v.y, v.z)

    fun describe() = "floor ${if (visible && !screenThrough) "shown" else if (screenThrough) "hidden, screen through it" else "hidden"}, height ${adjust.heightLabel}, tilt ${adjust.tiltLabel}, floor origin ${frame.origin}, floor up ${frame.up}, reflecting $reflecting, base ${"%.3f".format(base)}, glow strength ${"%.2f".format(strength)}, light ${"%.2f".format(light)}, reflection ${"%.2f".format(reflection)}, gain ${"%.2f".format(gain)}, lit $lit, screen at ${lastScreen?.t}, right ${lastScreen?.q?.times(Vector3(1f, 0f, 0f))}, viewer at $lastViewer"

    private fun applyFloorParams() =
        // A hint of blue keeps the dark grey from reading as brown.
        material.setAttribute("floorParams", Vector4(base, base, base * 1.08f, gain))

    private fun applyMatParams() = material.setAttribute("matParams", Vector4(if (lit) strength else 0f, if (debugView) 1f else 0f, light, if (reflecting) reflection else 0f))

    companion object {
        const val SHADER = "questtube_floor"
        private const val MESH_URI = "mesh://questtube_floor"
        /** Big enough that the fade below is complete well before the edge, wherever the viewer stands. */
        private const val SIZE_METERS = 60f
        /**
         * The floor fades to black between these distances from the viewer, so it reads as going on into
         * the dark rather than ending (you, 18 Dec 2026). It starts past the farthest screen (8 m).
         */
        const val FADE_START_METERS = 6f
        const val FADE_END_METERS = 16f
        /** Linear grey. About what the old floor showed at grey 0.06 under its dim sun (you, 18 Dec 2026). */
        const val BASE = 0.008f
        const val STRENGTH = 1f
        const val GAIN = 1f
        /** Hero lighting's full light pool read far too bright under the screen; 0.05 is where you started (18 Dec 2026). */
        const val LIGHT = 0.05f
        /** The reflection, 15% down from hero lighting's (you, 18 Dec 2026). */
        const val REFLECTION = 0.85f
        /** The floor goes when the screen's lowest edge is below this height, and comes back above [SHOW_ABOVE_METERS]. */
        const val HIDE_BELOW_METERS = 0f
        const val SHOW_ABOVE_METERS = 0.05f

        /**
         * A flat square on the floor, facing up, centred on the origin. Built as Meta's sample builds its
         * quad (XY, facing +Z) turned flat: (x, y) becomes (x, 0, -y), which keeps the winding.
         */
        private fun floorMesh(size: Float, material: SceneMaterial): TriangleMesh {
            val h = size / 2
            val mesh = TriangleMesh(4, 6, intArrayOf(0, 6), arrayOf(material))
            // Corners: bottom-left, bottom-right, top-left, top-right of the XY quad.
            val xy = floatArrayOf(-h, -h, h, -h, -h, h, h, h)
            val vertices = FloatArray(12)
            val normals = FloatArray(12)
            val uvs = FloatArray(8)
            for (i in 0 until 4) {
                vertices[i * 3] = xy[i * 2]
                vertices[i * 3 + 2] = -xy[i * 2 + 1]
                normals[i * 3 + 1] = 1f
                uvs[i * 2] = if (xy[i * 2] > 0) 1f else 0f
                uvs[i * 2 + 1] = if (xy[i * 2 + 1] > 0) 0f else 1f
            }
            mesh.updateGeometry(0, vertices, normals, uvs, IntArray(4) { Color.WHITE })
            // As the sample: (bottomLeft, topLeft, bottomRight), (bottomRight, topLeft, topRight).
            mesh.updatePrimitives(0, intArrayOf(0, 2, 1, 1, 2, 3))
            return mesh
        }
    }
}

/** What the floor glows from: the video's picture, or the page on the screen while browsing (P6-4). */
enum class GlowSource { VIDEO, PAGE }

/**
 * Feeds [floor] each frame: the screen's place ([screen], the rig) and size whenever they change, where the
 * viewer's head is ([viewer]), and the picture to glow from: the video panel's or the page panel's texture,
 * whichever [source] names, or none.
 */
class GlowFloorSystem(
    private val floor: GlowFloor,
    /**
     * The panels are asked for each frame, not held: the curved setting destroys and rebuilds both, and a
     * texture taken from a destroyed panel crashes the shader's `setTexture` (seen 18 Dec 2026).
     */
    private val video: () -> Entity,
    private val page: () -> Entity,
    private val screen: Entity,
    /** The picture's shape in the screen box (`ScreenRig.videoFit`). */
    private val fit: () -> com.questtube.screen.VideoFit.Fit,
    private val viewer: () -> Pose,
    private val source: () -> GlowSource?,
) : SystemBase() {
    private val textures = mutableMapOf<GlowSource, SceneTexture>()
    private val asked = mutableSetOf<GlowSource>()
    /** The entity each texture was taken from; a different one means the panel was rebuilt. */
    private val taken = mutableMapOf<GlowSource, Entity>()
    private var shown: GlowSource? = null
    private var last: Triple<Pose, Float, Float>? = null
    private var lastAdjust: FloorAdjust? = null

    private fun ask(which: GlowSource, entity: Entity) {
        if (taken[which] != entity) {
            // The panel was rebuilt: its old texture went with it. Glow from nothing until the new one arrives.
            taken[which] = entity
            textures.remove(which)
            asked -= which
            if (shown == which) shown = null
        }
        if (which in asked) return
        systemManager.findSystem<SceneObjectSystem>().getSceneObject(entity)?.let { future ->
            asked += which
            future.thenAccept { so ->
                (so as? PanelSceneObject)?.texture?.let { if (taken[which] == entity) { textures[which] = it; shown = null } }
            }
        }
    }

    override fun execute() {
        ask(GlowSource.VIDEO, video())
        ask(GlowSource.PAGE, page())
        // The screen's face is the rig's pose: a curved panel's own entity sits at the curve's centre.
        val pose = getAbsoluteTransform(screen)
        val shape = fit()
        val now = Triple(pose, ScreenPlacement.WIDTH_METERS * shape.x, ScreenPlacement.HEIGHT_METERS * shape.y)
        // A new floor height or tilt (issue #19) moves the floor against the same screen: check it again too.
        if (now != last || floor.adjust != lastAdjust) {
            last = now
            lastAdjust = floor.adjust
            floor.setScreen(pose, now.second, now.third)
            val low = floor.screenLowestAbove(pose, now.second, now.third)
            floor.screenThrough = if (floor.screenThrough) low < GlowFloor.SHOW_ABOVE_METERS else low < GlowFloor.HIDE_BELOW_METERS
        }
        floor.setViewer(viewer().t)
        val want = source()?.takeIf { it in textures }
        if (want != null && want != shown) {
            floor.setPicture(textures.getValue(want))
            shown = want
        }
        floor.lit = want != null
        floor.reflecting = want == GlowSource.VIDEO
    }
}
