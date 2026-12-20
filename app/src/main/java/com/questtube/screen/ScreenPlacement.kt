package com.questtube.screen

import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.Transform

/**
 * Distance and scale for the theater screen.
 *
 * With floor reference space and an unrotated view origin, positive Z is in
 * front of the viewer and a panel at identity rotation faces them. The old
 * skeleton's 180 degree yaw was never checked on a headset.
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

    private var uniform = 1f
    private var fit = VideoFit.Fit(1f, 1f)

    fun setUniformScale(scale: Float) {
        uniform = scale.coerceIn(MIN_SCALE, MAX_SCALE)
        applyScale()
    }

    /** Gives the quad the video's shape inside the 16:9 box (P2-5). */
    fun setFit(fit: VideoFit.Fit) {
        this.fit = fit
        applyScale()
    }

    private fun applyScale() {
        screen.setComponent(Scale(Vector3(uniform * fit.x, uniform * fit.y, 1f)))
    }

    companion object {
        const val WIDTH_METERS = 3.2f
        const val HEIGHT_METERS = 1.8f
        const val DISTANCE_METERS = 3.5f
        const val CENTER_HEIGHT_METERS = 1.5f
        const val MIN_DISTANCE_METERS = 1.5f
        const val MAX_DISTANCE_METERS = 8f
        /**
         * How far the controller's pointer reaches (issue #31). The SDK's own is 5 m (`IsdkSystem`'s scene pointer
         * distance, read from the 0.15.0 class and its reference page), short of a screen pushed out to [MAX_DISTANCE_METERS]: past about 5 m
         * nothing on any panel could be pointed at or clicked. This covers every panel's far corner at the
         * farthest distance with room to spare for an arm held back or a step away (`ScreenLayoutTest`).
         */
        const val POINTER_REACH_METERS = 12f
        const val MIN_SCALE = 0.6f
        const val MAX_SCALE = 2.5f

        fun facingUser(distanceMeters: Float = DISTANCE_METERS): Transform {
            return Transform(
                Pose(
                    Vector3(0f, CENTER_HEIGHT_METERS, distanceMeters),
                    Quaternion(pitch = 0f, yaw = 0f, roll = 0f),
                ),
            )
        }
    }
}
