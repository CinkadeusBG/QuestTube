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
import com.meta.spatial.toolkit.MediaPanelRenderOptions
import com.meta.spatial.toolkit.MediaPanelSettings
import com.meta.spatial.toolkit.PixelDisplayOptions
import com.meta.spatial.toolkit.VideoSurfacePanelRegistration
import com.meta.spatial.toolkit.PanelRegistration
import com.meta.spatial.toolkit.PanelStyleOptions
import com.meta.spatial.toolkit.QuadShapeOptions
import com.meta.spatial.toolkit.UIPanelSettings
import com.meta.spatial.toolkit.createPanelEntity
import com.meta.spatial.vr.LocomotionSystem
import com.meta.spatial.vr.VRFeature
import com.questtube.input.ControllerInputSystem
import com.questtube.input.DebugCommands
import com.questtube.input.PlayerIntent
import com.questtube.playback.CodecProbe
import com.questtube.playback.PlaybackController
import com.questtube.playback.PlaybackTestRunner
import com.questtube.playback.TestVideos
import com.questtube.playback.YouTubePlayback
import com.questtube.youtube.innertube.FileVisitorStore
import com.questtube.youtube.streams.NewPipeResolver
import com.questtube.youtube.streams.ResolverChain
import com.questtube.youtube.innertube.InnerTube
import com.questtube.youtube.streams.AndroidVrResolver
import com.questtube.youtube.streams.StreamException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.questtube.scene.spawnFloor
import com.questtube.screen.ScreenPlacement
import com.questtube.screen.VideoFit
import com.questtube.ui.PlaceholderScreen

/**
 * Dark room with a floor and a blank screen. The screen is spawned in code.
 * There is no Spatial Editor scene.
 */
class QuestTubeActivity : AppSystemActivity() {
    private var sceneConfigured = false
    private val playback by lazy { PlaybackController(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    // The visitor ID outlives the process: a fresh install's first request is refused without one (P2-2).
    private val innerTube by lazy { InnerTube(visitor = FileVisitorStore(java.io.File(filesDir, "visitor.json"))) }
    // D1, 17 Dec 2026: NewPipe first. Android VR URLs are refused past about a minute of media (P2-3).
    private val resolver by lazy { ResolverChain(listOf(NewPipeResolver(), AndroidVrResolver(innerTube))) }
    private val youTubePlayback by lazy { YouTubePlayback(playback, resolver) }
    private var testJob: kotlinx.coroutines.Job? = null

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
        return listOf(screenRegistration(), videoRegistration())
    }

    override fun onResume() {
        super.onResume()
        if (BuildConfig.DEBUG) DebugCommands.handler = ::debugCommand
    }

    override fun onPause() {
        DebugCommands.handler = null
        super.onPause()
    }

    override fun onDestroy() {
        scope.cancel()
        playback.release()
        super.onDestroy()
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

        systemManager.registerSystem(ControllerInputSystem(::dispatch))

        CodecProbe.logDecoders()
        spawnFloor()
        // The screen is the video panel for now. The placeholder UI panel returns in Phase 3,
        // in front of the video by zIndex.
        val screen = ScreenPlacement(Entity.createPanelEntity(R.id.video_panel, ScreenPlacement.facingUser()))
        playback.onVideoSize = { size ->
            val fit = VideoFit.fit(size.width, size.height, size.pixelWidthHeightRatio)
            screen.setFit(fit)
            Log.i(QuestLog.tag("Screen"), "video ${size.width}x${size.height}: quad scale ${"%.3f".format(fit.x)} x ${"%.3f".format(fit.y)}")
        }

        Log.i(QuestLog.tag("Scene"), "Dark room ready")
    }

    /**
     * Direct-to-surface video. Its pixel size follows the video, so the display option is only a
     * placeholder. It is a compositor layer at [VIDEO_Z_INDEX]; UI panels go above it.
     */
    private fun videoRegistration(): VideoSurfacePanelRegistration {
        return VideoSurfacePanelRegistration(
            R.id.video_panel,
            surfaceConsumer = { _, surface -> playback.setSurface(surface) },
            settingsCreator = {
                MediaPanelSettings(
                    shape = QuadShapeOptions(
                        width = ScreenPlacement.WIDTH_METERS,
                        height = ScreenPlacement.HEIGHT_METERS,
                    ),
                    display = PixelDisplayOptions(width = 1920, height = 1080),
                    rendering = MediaPanelRenderOptions(zIndex = VIDEO_Z_INDEX),
                )
            },
        )
    }

    /** One place where controller and debug input act on the player. Becomes the store's reducer in Phase 3. */
    private fun dispatch(intent: PlayerIntent) {
        when (intent) {
            is PlayerIntent.Seek -> playback.seekSteps(intent.steps)
            PlayerIntent.TogglePause -> playback.togglePause()
        }
        Log.i(QuestLog.tag("Input"), "$intent -> position ${playback.positionMs} ms, playing ${playback.playWhenReady}")
    }

    private fun debugCommand(command: String): String? = when (command) {
        "stats" -> playback.sessionLine()
        "pause" -> { dispatch(PlayerIntent.TogglePause); "playing ${playback.playWhenReady}" }
        "pos" -> "position ${playback.positionMs} ms"
        "probe" -> { probeTestList(TestVideos.ALL); "probe started" }
        "run-tests" -> { runPlaybackTests(); "playback tests started" }
        "stop" -> { testJob?.cancel(); playback.stop(); "stopped" }
        else -> if (command.startsWith("seek ")) {
            // `seek +10` or `seek -30`: whole 10 s steps, as the stick sends them.
            val seconds = command.removePrefix("seek ").trim().removePrefix("+").toIntOrNull()
            if (seconds == null || seconds % 10 != 0) "seek takes a multiple of 10 seconds"
            else { dispatch(PlayerIntent.Seek(seconds / 10)); "position ${playback.positionMs} ms" }
        } else if (command.startsWith("play ")) {
            val args = command.removePrefix("play ").trim().split(' ')
            val id = args[0]
            val maxHeight = args.getOrNull(1)?.toIntOrNull()
            // A third word picks one resolver for the spike: `vr` or `np`.
            val target = when (args.getOrNull(2)) {
                "vr" -> YouTubePlayback(playback, AndroidVrResolver(innerTube))
                "np" -> YouTubePlayback(playback, NewPipeResolver())
                else -> youTubePlayback
            }
            testJob?.cancel()
            testJob = scope.launch { target.play(id, maxHeight, "$id ${maxHeight ?: "auto"} ${args.getOrNull(2) ?: "chain"}") }
            "play requested"
        } else if (command.startsWith("probe ")) {
            val ids = command.removePrefix("probe ").split(' ').filter { it.length == 11 }
            probeTestList(ids.map { it to it })
            "probe started"
        } else null
    }

    /** P2-3: the 8K video at each level, then every test video at its highest decodable level. */
    private fun runPlaybackTests() {
        testJob?.cancel()
        val eightK = TestVideos.ALL.first { it.second == "8K" }.first
        val runs = listOf(1080, 1440, 2160, 4320).map { Triple(eightK, "8K", it as Int?) } +
            TestVideos.ALL.map { (id, name) -> Triple(id, name, null as Int?) }
        val results = java.io.File(getExternalFilesDir(null), "playback-tests.txt")
        testJob = scope.launch { PlaybackTestRunner(playback, youTubePlayback, results).run(runs) }
    }

    /**
     * P2-2: resolves each test video once with Android VR, one after another with a pause between, and
     * logs whether the hardware decoder accepts each video format's exact size and frame rate.
     */
    private fun probeTestList(videos: List<Pair<String, String>>) = scope.launch(Dispatchers.IO) {
        val tag = QuestLog.tag("Codec")
        val resolver = AndroidVrResolver(innerTube)
        for ((id, label) in videos) {
            try {
                val streams = resolver.resolve(id)
                val formats = streams.video.distinctBy { listOf(it.codec, it.width, it.height, it.fps, it.isHdr) }
                if (formats.isEmpty()) Log.i(tag, "probe $label: no adaptive video formats (live uses its manifest)")
                for (f in formats.sortedWith(compareBy({ it.codec }, { it.height }, { it.fps }))) {
                    val codec = f.codec ?: continue
                    val fps = (f.fps ?: 30).toDouble()
                    val ok = CodecProbe.accepts(codec, f.width ?: 0, f.height ?: 0, fps)
                    Log.i(
                        tag,
                        "probe $label: $codec ${f.width}x${f.height}@${f.fps}${if (f.isHdr) " HDR" else ""} " +
                            "${if (ok) "accepted" else "REFUSED"} by ${CodecProbe.decoderFor(codec)?.name ?: "no hardware decoder"}",
                    )
                }
            } catch (e: StreamException) {
                Log.i(tag, "probe $label: ${e.failure}")
            }
            delay(2000)
        }
        Log.i(tag, "probe done")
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

    companion object {
        /** UI panels use a higher layer zIndex so they draw in front of the video. */
        const val VIDEO_Z_INDEX = 0

        /** Public Media3 test media, from the Media3 demo app's sample list. */
        const val TEST_STREAM = "https://storage.googleapis.com/exoplayer-test-media-1/mp4/frame-counter-one-hour.mp4"
    }
}
