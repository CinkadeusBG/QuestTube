package com.questtube.scene

import android.view.Gravity
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.LinearLayout
import com.meta.spatial.core.Entity
import com.meta.spatial.core.SpatialContext
import com.meta.spatial.runtime.PanelConfigOptions
import com.meta.spatial.runtime.PanelSceneObject
import com.meta.spatial.runtime.Scene
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.ReadableMediaPanelSettings

/**
 * The readable video panel, same surface path as the SDK's `ReadableVideoSurfacePanelRegistration`
 * (read from 0.15.0, 1 Jan 2027). That class builds the panel from [ReadableMediaPanelSettings] alone
 * and never runs `config { }`, so Blend Mode's effect shader would never reach the panel. This
 * registration applies [configure] to the `PanelConfigOptions` before the panel is built.
 */
class ReadableVideoPanelRegistration(
    registrationId: Int,
    private val surfaceConsumer: (Entity, Surface) -> Unit,
    private val settingsCreator: (Entity) -> ReadableMediaPanelSettings,
    private val configure: PanelConfigOptions.() -> Unit = {},
) : PanelRegistration(registrationId, { _: Entity -> }) {
    override fun panelCreator(scene: Scene, spatialContext: SpatialContext): (Entity) -> PanelSceneObject =
        { entity ->
            val options = settingsCreator(entity).toPanelConfigOptions().apply(configure)
            val panel = PanelSceneObject(
                scene,
                spatialContext,
                entity,
                options,
                { context ->
                    LinearLayout(context).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        addView(
                            SurfaceView(context).apply {
                                layoutParams = LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                ).apply { gravity = Gravity.CENTER }
                            },
                        )
                    }
                },
            )
            val root = panel.rootView as LinearLayout
            val surfaceView = root.getChildAt(0) as SurfaceView
            surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
                override fun surfaceCreated(holder: SurfaceHolder) {
                    surfaceConsumer(entity, holder.surface)
                }
                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}
                override fun surfaceDestroyed(holder: SurfaceHolder) {}
            })
            panel
        }
}
