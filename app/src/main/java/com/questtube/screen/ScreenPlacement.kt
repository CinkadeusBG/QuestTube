package com.questtube.screen

import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.Transform

/**
 * Programmatic distance and scale for the theater screen.
 *
 * Grab handles and corner handles on the panel are the controls a person uses
 * in the headset. These methods are the API a later controller binding can call
 * (for example grip plus stick). [IsdkPanelResize] in Relayout mode changes
 * panel dimensions. [setUniformScale] writes the [Scale] component, which stacks
 * on top of those dimensions, so bind only one of those two size paths.
 *
 * The screen sits on +Z, which the Spatial SDK panel tutorial treats as in
 * front of the user at the floor origin. Yaw 180 turns the panel to face them.
 * Moving closer decreases Z.
 */
class ScreenPlacement(private val screen: Entity) {

    fun setDistanceMeters(meters: Float) {
        val distance = meters.coerceIn(MIN_DISTANCE_METERS, MAX_DISTANCE_METERS)
        val transform = screen.getComponent<Transform>()
        val position = transform.transform.t
        screen.setComponent(
            Transform(
                Pose(
                    Vector3(position.x, position.y, distance),
                    transform.transform.q,
                ),
            ),
        )
    }

    fun nudgeDistanceMeters(deltaMeters: Float) {
        val current = screen.getComponent<Transform>().transform.t.z
        setDistanceMeters(current + deltaMeters)
    }

    fun setUniformScale(scale: Float) {
        val clamped = scale.coerceIn(MIN_SCALE, MAX_SCALE)
        screen.setComponent(Scale(Vector3(clamped, clamped, 1f)))
    }

    companion object {
        const val WIDTH_METERS = 3.2f
        const val HEIGHT_METERS = 1.8f
        const val DISTANCE_METERS = 3.5f
        const val CENTER_HEIGHT_METERS = 1.5f
        const val MIN_DISTANCE_METERS = 1.5f
        const val MAX_DISTANCE_METERS = 8f
        const val MIN_SCALE = 0.6f
        const val MAX_SCALE = 2.5f

        fun facingUser(distanceMeters: Float = DISTANCE_METERS): Transform {
            return Transform(
                Pose(
                    Vector3(0f, CENTER_HEIGHT_METERS, distanceMeters),
                    Quaternion(pitch = 0f, yaw = 180f, roll = 0f),
                ),
            )
        }
    }
}
