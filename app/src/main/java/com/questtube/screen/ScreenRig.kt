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

    /** The video's shape in the 16:9 box, as last set by [fitVideo]. */
    val videoFit: VideoFit.Fit get() = fit

    /**
     * Switches the two screen panels between quad and cylinder. The docs do not say a panel's shape can
     * change after creation, so both are destroyed and built again; the video gets a new surface, and the
     * page's state lives in the store, so neither is lost. Side panels move with the curved edges.
     */
    fun setCurved(value: Boolean) {
        if (value == curved) return
        curved = value
        beforeVideoRebuild?.invoke()
        for (id in listOf(PanelId.SCREEN_UI, PanelId.SCREEN_VIDEO)) {
            entities.remove(id)?.destroy()
            entities[id] = build(id, rig, curved, id in visible, fit)
        }
        builtFit = if (curved) fit else VideoFit.Fit(1f, 1f)
        fitVideo(fit)
        applyLayout()
    }

    /** The shape the curved video panel was last built with. */
    private var builtFit = VideoFit.Fit(1f, 1f)

    /**
     * Called just before the video panel is destroyed, so the player can let go of its surface first: a
     * decoder still writing to a destroyed surface fails (seen 18 Dec 2026, "This video can't play here").
     */
    var beforeVideoRebuild: (() -> Unit)? = null

    /**
     * Gives the picture the video's shape inside the 16:9 box. Only the video panel changes. The surface is
     * always 16:9, so a narrower video is stretched across it and the panel is made narrower to match.
     * A quad takes the shape from the entity's scale (P2-5). A cylinder layer ignores the scale and the
     * panel-dimensions component (a Short on the curved screen showed as a wide, squashed picture, 18 Dec
     * 2026), so on the curved screen the video panel is built with the fitted width and height, and built
     * again only when a video's shape differs from the last one's.
     */
    fun fitVideo(fit: VideoFit.Fit) {
        this.fit = fit
        if (!curved) {
            panels.getValue(PanelId.SCREEN_VIDEO).setComponent(Scale(Vector3(fit.x, fit.y, 1f)))
        } else if (fit != builtFit) {
            beforeVideoRebuild?.invoke()
            entities.remove(PanelId.SCREEN_VIDEO)?.destroy()
            entities[PanelId.SCREEN_VIDEO] = build(PanelId.SCREEN_VIDEO, rig, true, PanelId.SCREEN_VIDEO in visible, fit)
            builtFit = fit
            applyLayout()
        }
    }

    /**
     * Builds the video panel again (issue #56: Blend Mode changes the panel's shader, which is fixed
     * at creation). The player lets go of the surface first, as for a curve or a new shape.
     */
    fun rebuildVideo() {
        beforeVideoRebuild?.invoke()
        val showing = PanelId.SCREEN_VIDEO in this.visible
        entities.remove(PanelId.SCREEN_VIDEO)?.destroy()
        entities[PanelId.SCREEN_VIDEO] = build(PanelId.SCREEN_VIDEO, rig, curved, showing, fit)
        applyLayout()
        if (!curved) panels.getValue(PanelId.SCREEN_VIDEO).setComponent(Scale(Vector3(fit.x, fit.y, 1f)))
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

        /** The video's shape, read by the curved video panel's registration when it is built. */
        @Volatile var buildFit = VideoFit.Fit(1f, 1f)
            private set

        /** Issue #56: Blend Mode, read by the video panel's registration when it is built. */
        @Volatile var startBlend = false
        @Volatile var buildBlend = false
            private set

        fun create(): ScreenRig {
            val rig = Entity.create(listOf(ScreenPlacement.facingUser()))
            val curved = startCurved
            val panels = PanelId.entries.associateWith { id -> build(id, rig, curved, false) }.toMutableMap()
            return ScreenRig(rig, panels).also { it.curved = curved }
        }

        private fun build(id: PanelId, rig: Entity, curved: Boolean, visible: Boolean, fit: VideoFit.Fit = VideoFit.Fit(1f, 1f)): Entity {
            buildCurved = curved
            buildFit = fit
            buildBlend = startBlend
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
