package com.questtube.scene

import com.meta.spatial.core.Color4
import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.Material
import com.meta.spatial.toolkit.Mesh
import com.meta.spatial.toolkit.Plane
import com.meta.spatial.toolkit.Transform

/**
 * A large dark floor on the local-floor origin. Slightly glossy so a dim sun
 * picks out the plane. Phase 6 replaces the sun with the screen's glow.
 */
fun spawnFloor() {
    Entity.create(
        listOf(
            Mesh(Plane.URI),
            Plane(FLOOR_WIDTH_METERS, FLOOR_DEPTH_METERS),
            Material().apply {
                baseColor = Color4(red = 0.16f, green = 0.16f, blue = 0.17f, alpha = 1f)
                metallic = 0.25f
                roughness = 0.28f
            },
            Transform(Pose(Vector3(0f, 0f, 0f))),
        ),
    )
}

private const val FLOOR_WIDTH_METERS = 16f
private const val FLOOR_DEPTH_METERS = 16f
