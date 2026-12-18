package com.questtube.scene

import com.meta.spatial.core.Color4
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Vector3
import com.meta.spatial.runtime.SceneLight
import com.meta.spatial.toolkit.Material
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.Plane
import com.meta.spatial.toolkit.Transform

/**
 * How the floor's material reads: dark, with a slight sheen. Tuned in P6-1 against a point light at the
 * screen's lower edge: at metallic 0.25 and roughness 0.28 (the Phase 0 floor) the light was a sharp
 * streak, a reflection; any metallic, or roughness 0.5, still streaked. Roughness 0.7 gives a soft pool;
 * 0.9 loses the sheen.
 */
data class FloorLook(
    val grey: Float = 0.16f,
    val metallic: Float = 0f,
    val roughness: Float = 0.7f,
) {
    fun describe() = "floor grey ${"%.2f".format(grey)}, metallic ${"%.2f".format(metallic)}, roughness ${"%.2f".format(roughness)}"
}

/** A large dark floor on the local-floor origin. */
class Floor(look: FloorLook = FloorLook()) {
    var look: FloorLook = look
        private set

    private val entity: Entity = Entity.create(
        listOf(
            Mesh(Plane.URI),
            Plane(FLOOR_WIDTH_METERS, FLOOR_DEPTH_METERS),
            material(look),
            Transform(Pose(Vector3(0f, 0f, 0f))),
        ),
    )

    fun setLook(look: FloorLook) {
        this.look = look
        entity.setComponent(material(look))
    }

    private fun material(look: FloorLook) = Material().apply {
        // A hint of blue keeps the dark grey from reading as brown.
        baseColor = Color4(red = look.grey, green = look.grey, blue = look.grey * 1.06f, alpha = 1f)
        metallic = look.metallic
        roughness = look.roughness
    }
}

/**
 * Debug only (P6-1): a plain point light where the glow will sit, at the screen's lower edge and a little
 * toward the viewer, so the floor can be tuned before the glow exists. [color] is linear RGB.
 */
class TestLight {
    private var light: SceneLight? = null

    fun show(position: Vector3, color: Vector3, intensity: Float, range: Float): Boolean {
        val l = light
        if (l != null && l.isValid()) return l.update(position = position, range = range, color = color, intensity = intensity)
        light = SceneLight.createPointLight(position = position, range = range, color = color, intensity = intensity)
        return light != null
    }

    fun hide() {
        light?.destroy()
        light = null
    }
}

private const val FLOOR_WIDTH_METERS = 16f
private const val FLOOR_DEPTH_METERS = 16f
