package com.questtube

import android.util.Log
import androidx.compose.ui.platform.ComposeView
import com.meta.spatial.castinputforward.CastInputForwardFeature
import com.meta.spatial.compose.ComposeFeature
import com.meta.spatial.compose.ComposeViewPanelRegistration
import com.meta.spatial.core.Entity
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.Vector3
import com.meta.spatial.datamodelinspector.DataModelInspectorFeature
import com.meta.spatial.debugtools.HotReloadFeature
import com.meta.spatial.runtime.ReferenceSpace
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.meta.spatial.toolkit.createPanelEntity
import com.meta.spatial.vr.LocomotionSystem
import com.meta.spatial.vr.VRFeature
import com.questtube.scene.spawnFloor
import com.questtube.screen.ScreenPlacement
import com.questtube.ui.PlaceholderScreen

/**
 * Dark room with a floor and a blank screen. The screen is spawned in code.
 * There is no Spatial Editor scene.
 */
class QuestTubeActivity : AppSystemActivity() {
    private var sceneConfigured = false

    override fun registerFeatures(): List<SpatialFeature> {
        val features = mutableListOf<SpatialFeature>(VRFeature(this), ComposeFeature())
        if (BuildConfig.DEBUG) {
            features.add(CastInputForwardFeature(this))
            features.add(HotReloadFeature(this))
            features.add(DataModelInspectorFeature(spatial, componentManager))
        }
        return features
    }

    override fun registerPanels(): List<PanelRegistration> {
        return listOf(screenRegistration())
    }

    override fun onSceneReady() {
        super.onSceneReady()
        if (sceneConfigured) return
        sceneConfigured = true

        scene.setReferenceSpace(ReferenceSpace.LOCAL_FLOOR)
        scene.enablePassthrough(false)
        scene.setLightingEnvironment(
            ambientColor = Vector3(0.03f, 0.03f, 0.035f),
            sunColor = Vector3(2.0f, 2.0f, 2.1f),
            sunDirection = -Vector3(1.0f, 3.0f, -2.0f),
            environmentIntensity = 0.05f,
        )

        // Thumbsticks stay free for later seek and screen distance.
        if (systemManager.tryFindSystem<LocomotionSystem>() != null) {
            systemManager.unregisterSystem<LocomotionSystem>()
        }

        spawnFloor()
        Entity.createPanelEntity(
            R.id.screen_panel,
            ScreenPlacement.facingUser(),
        )

        Log.i(QuestLog.tag("Scene"), "Dark room ready")
    }

    private fun screenRegistration(): ComposeViewPanelRegistration {
        return ComposeViewPanelRegistration(
            registrationId = R.id.screen_panel,
            composeViewCreator = { _, context ->
                ComposeView(context).apply { setContent { PlaceholderScreen() } }
            },
            settingsCreator = {
                UIPanelSettings(
                    shape = QuadShapeOptions(
                        width = ScreenPlacement.WIDTH_METERS,
                        height = ScreenPlacement.HEIGHT_METERS,
                    ),
                    display = DpPerMeterDisplayOptions(),
                    style = PanelStyleOptions(themeResourceId = R.style.PanelAppTheme),
                )
            },
        )
    }
}
