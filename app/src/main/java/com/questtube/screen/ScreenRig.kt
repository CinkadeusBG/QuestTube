package com.questtube.screen

import com.meta.spatial.core.Entity
import com.meta.spatial.core.Pose
import com.meta.spatial.core.Quaternion
import com.meta.spatial.core.Vector3
import com.meta.spatial.toolkit.Scale
import com.meta.spatial.toolkit.Transform
import com.meta.spatial.toolkit.TransformParent
import com.meta.spatial.toolkit.Visible
import com.meta.spatial.toolkit.createPanelEntity
import com.questtube.R

/**
 * The screen rig (`03-architecture.md` 6.1): one parent entity at the screen's centre, with the six
 * panels hanging from it. Moving the rig moves everything. Poses come from [ScreenLayout].
 */
class ScreenRig private constructor(val rig: Entity, val panels: Map<PanelId, Entity>) {

    /** Gives the picture the video's shape inside the 16:9 box. Only the video panel is scaled. */
    fun fitVideo(fit: VideoFit.Fit) {
        panels.getValue(PanelId.SCREEN_VIDEO).setComponent(Scale(Vector3(fit.x, fit.y, 1f)))
    }

    fun applyLayout() {
        for ((id, entity) in panels) entity.setComponent(localTransform(ScreenLayout.pose(id)))
    }

    fun applyVisibility(visible: Set<PanelId>) {
        for ((id, entity) in panels) entity.setComponent(Visible(id in visible))
    }

    companion object {
        /**
         * The SDK's yaw sign against [LocalPose]'s (positive turns the right edge toward the viewer).
         * Checked on the headset by screenshot in P3-2.
         */
        const val YAW_SIGN = 1f

        fun registrationId(id: PanelId): Int = when (id) {
            PanelId.SCREEN_UI -> R.id.screen_panel
            PanelId.SCREEN_VIDEO -> R.id.video_panel
            PanelId.LEFT -> R.id.left_panel
            PanelId.RIGHT -> R.id.right_panel
            PanelId.TOP -> R.id.top_panel
            PanelId.TRANSPORT -> R.id.transport_panel
        }

        fun create(): ScreenRig {
            val rig = Entity.create(listOf(ScreenPlacement.facingUser()))
            val panels = PanelId.entries.associateWith { id ->
                Entity.createPanelEntity(
                    registrationId(id),
                    localTransform(ScreenLayout.pose(id)),
                    TransformParent(rig),
                    Visible(false),
                )
            }
            return ScreenRig(rig, panels)
        }

        private fun localTransform(p: LocalPose) = Transform(
            Pose(Vector3(p.x, p.y, p.z), Quaternion(pitch = 0f, yaw = YAW_SIGN * p.yawDegrees, roll = 0f)),
        )
    }
}
