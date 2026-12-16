package com.questtube

import android.os.Bundle
import android.util.Log
import android.view.View
import android.webkit.WebView
import com.meta.spatial.castinputforward.CastInputForwardFeature
import com.meta.spatial.core.Entity
import com.meta.spatial.core.SpatialFeature
import com.meta.spatial.core.Vector2
import com.meta.spatial.core.Vector3
import com.meta.spatial.datamodelinspector.DataModelInspectorFeature
import com.meta.spatial.debugtools.HotReloadFeature
import com.meta.spatial.isdk.IsdkGrabbable
import com.meta.spatial.isdk.IsdkPanelResize
import com.meta.spatial.isdk.ResizeMode
import com.meta.spatial.runtime.ReferenceSpace
import com.meta.spatial.toolkit.AppSystemActivity
import com.meta.spatial.toolkit.DpPerMeterDisplayOptions
import com.meta.spatial.toolkit.LayoutXMLPanelRegistration
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.PlayerBodyAttachmentSystem
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.meta.spatial.toolkit.createPanelEntity
import com.meta.spatial.vr.LocomotionSystem
import com.meta.spatial.vr.VRFeature
import com.questtube.input.ThumbstickScrubSystem
import com.questtube.screen.ScreenPlacement
import com.questtube.youtube.YouTubePlayerBridge
import com.questtube.youtube.YouTubeWebViewSetup

/**
 * Seated theater shell for QuestTube.
 *
 * The screen is a layout-XML panel with a WebView, spawned in code so the
 * project builds before a Spatial Editor scene exists. Patterns follow
 * StarterSample (activity, features, panel registration) and MediaPlayerSample
 * (WebView panel for flat YouTube).
 */
class QuestTubeActivity : AppSystemActivity() {
    private val playerBridge = YouTubePlayerBridge()
    private var screenPlacement: ScreenPlacement? = null
    private var sceneConfigured = false

    override fun registerFeatures(): List<SpatialFeature> {
        val features = mutableListOf<SpatialFeature>(VRFeature(this))
        if (BuildConfig.DEBUG) {
            features.add(CastInputForwardFeature(this))
            features.add(HotReloadFeature(this))
            features.add(DataModelInspectorFeature(spatial, componentManager))
        }
        return features
    }

    override fun registerPanels(): List<PanelRegistration> {
        return listOf(youtubeScreenRegistration())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onSceneReady() {
        super.onSceneReady()
        if (sceneConfigured) return
        sceneConfigured = true

        scene.setReferenceSpace(ReferenceSpace.LOCAL_FLOOR)
        scene.enablePassthrough(false)
        scene.setLightingEnvironment(
            ambientColor = Vector3(0.02f, 0.02f, 0.02f),
            sunColor = Vector3(0f, 0f, 0f),
            sunDirection = Vector3(0f, -1f, 0f),
            environmentIntensity = 0.05f,
        )

        // Seated theater. Thumbsticks are reserved for scrubbing.
        if (systemManager.tryFindSystem<LocomotionSystem>() != null) {
            systemManager.unregisterSystem<LocomotionSystem>()
        }

        val screen = Entity.createPanelEntity(
            R.id.youtube_screen,
            ScreenPlacement.facingUser(),
            IsdkGrabbable(enabled = true),
            IsdkPanelResize(
                enabled = true,
                resizeMode = ResizeMode.Relayout,
                minDimensions = Vector2(1.28f, 0.72f),
                maxDimensions = Vector2(6f, 3.4f),
                preserveAspectRatio = true,
            ),
        )
        screenPlacement = ScreenPlacement(screen)
        screenPlacement?.setDistanceMeters(ScreenPlacement.DISTANCE_METERS)
        registerScrubSystem()

        Log.i(TAG, "Theater screen ready at ${ScreenPlacement.DISTANCE_METERS} m")
    }

    private fun youtubeScreenRegistration(): LayoutXMLPanelRegistration {
        return LayoutXMLPanelRegistration(
            registrationId = R.id.youtube_screen,
            layoutIdCreator = { R.layout.youtube_screen },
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
            panelSetupWithRootView = { rootView: View, _, _ ->
                val webView = rootView.findViewById<WebView>(R.id.youtube_webview)
                    ?: error("youtube_webview is missing from the youtube_screen layout")
                YouTubeWebViewSetup.configure(this, webView, playerBridge)
            },
        )
    }

    private fun registerScrubSystem() {
        val playerBody = systemManager.tryFindSystem<PlayerBodyAttachmentSystem>() ?: run {
            Log.w(TAG, "PlayerBodyAttachmentSystem missing; thumbstick scrub is idle")
            return
        }
        systemManager.registerSystem(
            ThumbstickScrubSystem(playerBody) { _ ->
                // TODO: turn direction and frame time into a media time, then
                // playerBridge.seekTo(seconds). playVideo() and pauseVideo() are
                // on the same bridge for a later transport control.
            },
        )
    }

    companion object {
        private const val TAG = "QuestTube"
    }
}
