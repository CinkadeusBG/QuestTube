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
class ScreenRig private constructor(val rig: Entity, private val entities: MutableMap<PanelId, Entity>) {
    val panels: Map<PanelId, Entity> get() = entities

    /** The curved screen setting (P3-8). Read by the two screen panels' registrations when they are built. */
    @Volatile var curved = false
        private set

    private var visible: Set<PanelId> = emptySet()
    private var fit = VideoFit.Fit(1f, 1f)

    /**
     * Switches the two screen panels between quad and cylinder. The docs do not say a panel's shape can
     * change after creation, so both are destroyed and built again; the video gets a new surface, and the
     * page's state lives in the store, so neither is lost. Side panels move with the curved edges.
     */
    fun setCurved(value: Boolean) {
        if (value == curved) return
        curved = value
        for (id in listOf(PanelId.SCREEN_UI, PanelId.SCREEN_VIDEO)) {
            entities.remove(id)?.destroy()
            entities[id] = build(id, rig, curved, id in visible)
        }
        fitVideo(fit)
        applyLayout()
    }

    /** Gives the picture the video's shape inside the 16:9 box. Only the video panel is scaled. */
    fun fitVideo(fit: VideoFit.Fit) {
        this.fit = fit
        panels.getValue(PanelId.SCREEN_VIDEO).setComponent(Scale(Vector3(fit.x, fit.y, 1f)))
    }

    fun applyLayout() {
        for ((id, entity) in panels) entity.setComponent(localTransform(ScreenLayout.pose(id, curved)))
    }

    fun applyVisibility(visible: Set<PanelId>) {
        this.visible = visible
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

        /** Set before [create] from the saved setting, so the first build already has the right shape. */
        @Volatile var startCurved = false

        /** What the screen panels' registrations read when they are built. */
        @Volatile var buildCurved = false
            private set

        fun create(): ScreenRig {
            val rig = Entity.create(listOf(ScreenPlacement.facingUser()))
            val curved = startCurved
            val panels = PanelId.entries.associateWith { id -> build(id, rig, curved, false) }.toMutableMap()
            return ScreenRig(rig, panels).also { it.curved = curved }
        }

        private fun build(id: PanelId, rig: Entity, curved: Boolean, visible: Boolean): Entity {
            buildCurved = curved
            return Entity.createPanelEntity(
                registrationId(id),
                localTransform(ScreenLayout.pose(id, curved)),
                TransformParent(rig),
                Visible(visible),
            )
        }

        private fun localTransform(p: LocalPose) = Transform(
            Pose(Vector3(p.x, p.y, p.z), Quaternion(pitch = 0f, yaw = YAW_SIGN * p.yawDegrees, roll = 0f)),
        )
    }
}
