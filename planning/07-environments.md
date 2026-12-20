# Environments: proposal, and what was built

**Status:** approved by the product owner on 19 Dec 2026: "Plan approved. go with reccomendations for now, branch off Main, do not replace release build, just debug build. Use an environment icon on the topnav to move between environments. put it before settings cog in the order." Step 1 (backdrops) is built on the branch `environments`, in the debug build only. Steps 2 to 4 are not started. Where the build differs from the proposal below, the next section says so and wins.

## 0. As built (19 Dec 2026)

Evidence and numbers are in `spikes/P9-environments.md` and `STATUS.md`.

| Proposal | As built | Why |
| --- | --- | --- |
| Control: a Settings card and a row in the player menu (5.3, D10) | An icon in the **top bar, just before the cog**. Each press moves to the next environment. Also an Environment card in Settings, to pick one by name. No player-menu row. | The owner's word. The top bar can be brought up over a video, so the player-menu row would repeat it. |
| The SDK's skybox mesh (`SceneMesh.skybox`) with our shader | Our own dome: 500 m out, from 12° under the horizon to the zenith, picture coordinates on the vertices | The floor hides everything lower, and working the coordinates out per pixel cost 5 to 6 points of GPU use against about 1.5 |
| 8192×4096 pictures if the spike allowed | 4096×2048 | 8K takes 252 ms on the main thread to load and 171 MiB more memory |
| The floor gains a per-environment fade colour (5.2, 5.4) | The floor is unchanged. Each sky fades to black above the horizon instead. | Simpler, and the glow keeps the black it was tuned against |
| "Dim while a video plays" slider | "Sky while a video plays": Dimmer / Brighter in 10% steps, from Off to 100%. Default 40%. | Matches the Floor card's controls; a slider did not fit the card |
| Preview tiles in the Settings card | Named buttons, two to a row | The top-bar icon shows the real thing in one press |
| The backdrop turns on Recenter (5.3) | Nothing to turn: a sky's front is straight ahead, which is where Recenter puts the screen | |
| Not in the proposal | The sky tilts with the floor (issue #19) | Otherwise the horizon leaves the floor's edge when lying down |
| Starting set (D11) | Dark room (the void), Stars (ours, made by `tools/environments/make_stars.py`), and three from Poly Haven (CC0): Desert night, Moonrise, Night clouds | The owner, 19 Dec 2026: "all can stay" |
| A backdrop is one picture | Stars is a picture plus a star file: the stars you can pick out are drawn by the app as points of light (`StarPoints.kt`, shader `questtube_stars`) | The owner asked for a higher quality starfield. A 4096-wide picture has half the headset's pixels to a degree, so stars in it are soft. **Not yet seen on the headset.** |
| Spike on battery, at 120 Hz with menus | At 120 Hz with menus, on the charger | The cable stayed in, as it did for the P7-3 baseline |

The owner tried it in the debug build on 19 Dec 2026: "WOrking as intended." Step 1's checks are done. Open: the owner's look at the new Stars, and the commit, pull request and release build, which wait for the owner's word.

**The request:** let the user choose the surroundings the screen sits in, and switch between them inside the app.

## 1. Summary

**Recommendation:** build environments in four steps, each shippable on its own, and stop after any of them.

| Step | What the user gets | Size | Recommended |
| --- | --- | --- | --- |
| 1. Backdrops | A sky around today's dark floor: stars, a night sky, a dusk. The dark void stays the default. A picker in Settings and in the player menu. The surroundings dim when a video starts. | M | Yes, first |
| 2. Your room | Passthrough: the screen floats in the real room, dimmed while a video plays. | S to M | Yes, if you accept the limits in 5.5 |
| 3. Places | Full 360° photo locations with visible ground, the screen on a small dark stage. | M | After step 1 has been lived with |
| 4. Rooms | A modelled 3D space (a cinema, a lounge) whose walls catch the screen's light. | L, plus 3D art | Not yet. One spike first. |

**Why this order.** Step 1 reuses what the app already does well (the dark floor, the glow, the fades) and adds one mesh and one texture. Step 4 is the most impressive and by far the most expensive: the cost is 3D art, and the moving, resizable screen fights with walls.

**A spike comes first** (section 7, P9-0). Three things cannot be settled from documentation: whether the floor blends cleanly into a backdrop, what an 8K backdrop costs in memory and frame time during 4K60 playback, and how the video layer behaves with scenery behind it.

**Decisions needed from you** are in section 9. The two that shape everything: which steps are in scope (D8), and whether passthrough is now wanted (D13). Passthrough is currently ruled out by a working assumption in `02-open-questions.md`.

## 2. Where we are today

- Requirement ENV-2 says "The environment is a dark void". The scene has no skybox, passthrough is off, and the ambient light is near black (`QuestTubeActivity.onSceneReady`, architecture §6.1).
- The only scenery is the floor (`scene/GlowFloor.kt`): a 60 m quad drawn with our own shader, which catches the screen's glow and a faint reflection. It fades to black between 6 and 16 m from the viewer.
- The reference image for the later YouTube VR player shows "an environment control" in its status row (`00-requirements.md`, "What the reference images show"). We left it out of version 1.
- "Passthrough mode" is in the roadmap's backlog. "VR void only. No passthrough mode" is a working assumption.

## 3. What "environment" can mean

Four different things, with very different costs.

| Kind | What it is | Looks like | Cost to build | Cost per frame | Main limit |
| --- | --- | --- | --- | --- | --- |
| **Backdrop** | One 360° image on a huge sphere, shown above the horizon. Our floor stays. | Today's dark room, under a sky | Low | Low: one extra full-screen texture read | Flat: no depth, so only distant things (sky, stars, far hills) look right |
| **Your room** | Passthrough: the headset's cameras show the real room behind the screen | A floating TV in your room | Low for the basics | Set by the system | Our floor glow does not carry over (5.5) |
| **Place** | A full 360° photo, ground included, with the screen on a small stage that fades out | Sitting on a platform at a location | Medium: the floor shader must fade to transparent | Low | Still flat. Leaning or standing shows it is a painted sphere |
| **Room** | A real 3D model with lighting | A private cinema | High: 3D art, lighting, shader work, rules for the moving screen | Medium to high | Art. Also walls against a screen that moves from 1.5 to 8 m |

Not proposed: animated or video backdrops, environment sound, and downloadable environment packs. Reasons are in section 10.

## 4. Research

Looked up on 19 Dec 2026. Spatial SDK facts are from Meta's current developer docs and the 0.15.0 API reference, our pinned version. Sources are listed in section 11.

### 4.1 What Spatial SDK 0.15.0 offers

| Need | What the SDK has | Source |
| --- | --- | --- |
| A backdrop | A built-in skybox mesh, `Mesh(Uri.parse("mesh://skybox"))` (also `Mesh.SKYBOX_URI`), radius about 1 km. Give it a `Material` with an equirectangular image (`baseTextureAndroidResourceId`) and `unlit = true`. "Without a skybox, the background of an app would appear black and empty", which is our void. | "Create an environment"; `Mesh` reference |
| A backdrop with our own shader | `SceneMesh.skybox(radius, material)` takes any `SceneMaterial`. That is the same route the floor uses today (`registerMeshCreator` plus `SceneMaterial.custom`). | `SceneMesh` reference |
| Textures not in `res/drawable` | `Material.registerSceneTexture(key, texture)` registers a `SceneTexture` built from a `Bitmap`. So an image can come from `assets/` or a file on the headset. | `Material` reference |
| Lighting that matches a backdrop | Image-based lighting: `scene.updateIBLEnvironment("file.env")`, plus `setLightingEnvironment(..., environmentIntensity)`. The `.env` file is made from an HDR image with the Babylon.js IBL tool. | "Create an environment" |
| A 3D room | `Mesh(Uri.parse("environment.glb"))` loads a glTF from the app's assets, a file, or the network. `defaultShaderOverride` swaps the shader for every material in it. `MeshCreationSystem.preloadMesh` loads one ahead of use. | `Mesh`, `MeshCreationSystem` reference |
| One control for many materials | `Scene.setGlobalAttribute(name, Vector4)` sends one value to every material that declares that name. Good for a dimmer. | "Custom shaders" |
| Passthrough | `scene.enablePassthrough(true)`. "Passthrough won't work if your skybox is visible", so the skybox entity must be hidden. `scene.setPassthroughLUT(lut)` recolours the camera view. Meta's own example use is "dimming lights when a movie starts". | Spatial SDK "Passthrough" |
| Passthrough permission | Standard passthrough "does not require special permissions, as your app never receives raw camera data". | "Passthrough" (essentials) |

### 4.2 What Meta's own media samples do

- **Premium Media sample.** The source of our floor shader. It casts the screen's light onto walls, floor and ceiling, with "passthrough and lighting sliders, and Cinema/TV mode buttons". Its surfaces come from the user's scanned room (MRUK), which needs the Scene permission.
- **Media Player sample.** A modelled room (`MediaRoom`, a glTF composition) with the video's texture applied to the room's materials as emissive light. Its passthrough switch hides the room and the skybox. This is the closest published example of step 4.

### 4.3 Assets

- **Poly Haven** HDRIs are CC0, redistribution included. Meta's environment guide recommends it as a source. Each comes as an HDR, which gives both the backdrop image and the `.env` lighting file.
- **NASA SVS "Deep Star Maps 2020"**: equirectangular star maps from 4096×2048 up to 65536×32768. The page asks for credit. My search did not confirm the exact licence terms. **Unverified: check before use.**
- Documented texture formats are PNG and JPEG. I found no statement that compressed GPU textures (KTX2, ASTC) load through the `Material` path. **Assume uncompressed in memory until the spike says otherwise.**

### 4.4 Numbers that bound the design

- **Memory.** Uncompressed, a 4096×2048 backdrop is 32 MiB (43 MiB with mips). An 8192×4096 one is 128 MiB (171 MiB with mips). Arithmetic, not a measurement.
- **Sharpness.** A 4096-wide image spread over 360° is about 11 pixels per degree, and 8192-wide is about 23. Quest 3's display is commonly quoted at about 25 pixels per degree (from memory, unverified). So 4K backdrops will look soft and 8K close to native. Dark, low-detail skies hide softness well, which is another reason to start there.
- **Frame time.** Our measured baseline (P7-3): 4K60 at 120 Hz uses 63% of the GPU with no menus and 80% while Up next scrolls. That was measured on the charger, which raises the clock limits, so the real margin on battery is smaller. Home scrolling already produces a few late frames.
- **APK size.** The release APK is 92 MB today.

### 4.5 What our own findings already tell us

- The video is a compositor layer behind the scene (`zIndex` −1), seen through a hole its panel cuts in the rendered scene. The floor already extends behind the screen and the picture shows, so scenery **behind** the screen should not hide it. To confirm with a skybox in the spike.
- Scenery **in front of** the screen does hide the picture: that is issue #10 (the floor cutting the screen off). UI panels are layers above the scene (`zIndex` 2), so they would draw over scenery that hides the video. An environment must keep the space between viewer and screen clear.
- VR180 playback hides the screen, floor and glow (architecture §10). An environment hides with them.

## 5. Proposed design

### 5.1 Rules every environment must follow

1. **The void is still an environment, and still the default.** Choosing it draws exactly what the app draws today, with no extra mesh or texture.
2. **Dark first.** The glow and reflection were tuned against black. A bright backdrop lowers the picture's apparent contrast and adds lens glare. The first set is night and dusk scenes, and every environment dims while a video plays.
3. **Nothing moves.** A page scrolling in the floor's reflection made the owner feel sick (issue #9). Backdrops are still images.
4. **Open space.** The screen moves between 1.5 and 8 m, is dragged anywhere on a sphere around the head, and is used lying down. No scenery closer than the farthest screen, other than the floor.
5. **The picture's frame rate comes first.** An environment that costs dropped frames at 4K60 is cut down or cut.
6. **Assets we may publish.** The repo has a GitHub remote. Every asset is CC0 or public domain, or made by us, with its source and licence recorded.

### 5.2 Parts

All in `:app`. Nothing touches `:youtube`. No new dependency, no Spatial SDK upgrade, no Spatial Editor scene.

| Part | Job |
| --- | --- |
| `scene/EnvironmentCatalog.kt` | Pure Kotlin list of environments: id, name, kind, backdrop asset, which way its "front" faces, floor look, lighting values, default dim. Unit-tested on the PC. |
| `scene/EnvironmentController.kt` | Owns the backdrop entity. Applies an environment: texture, lighting, floor look, passthrough on or off. Runs the switch. |
| `EnvironmentSystem` | Each frame: eases the dim level toward its target, hides the backdrop during VR180. Same pattern as `GlowFloorSystem`. |
| `questtube_sky` shader | Our own backdrop shader: the image times a dim value, blended into the floor's colour near the horizon. Our own shader, not the built-in material, because the dimmer and the horizon blend need it. |
| `GlowFloor` | Gains a per-environment look: base colour and the colour it fades to, so the far floor meets the backdrop's horizon. |
| Settings | `environment` (id) and `environment_dim` in the existing `settings` preferences. Global, not per account, like every other setting. |

### 5.3 Switching

- **Where.** A new **Environment** card on the Settings page: one tile per environment with a small preview and its name, and a "Dim while a video plays" slider. The same choice as a compact row in the player's Settings menu, so it can be changed mid-video. This mirrors what was done for the floor controls on 19 Dec 2026. A top-bar icon, as in the reference image, is option D10.
- **How it looks.** Fade the surroundings to black, swap, fade up. The screen, panels and video are untouched and playback does not pause. Timing follows the panel fades (240 ms in, 200 ms out) and lives in one place.
- **Which way it faces.** Each backdrop has a "front". On **Recenter screen** the backdrop turns so its front sits behind the screen. It does not turn while the screen is being dragged: a world that rotates with the hand is a comfort risk.
- **Dimming.** Full brightness while browsing. When a video starts the surroundings ease down to the dim level, like house lights, and come back on leaving the video. Default level to be picked on the headset.
- **Remembered** between sessions. An unknown or missing id falls back to the void.
- **Debug commands** (debug build only): `env` (report), `env <id>`, `env-dim <0..1>`, `env-yaw <degrees>`. Log one line per switch under `QuestTube/Environment`: id, load time, texture size.

### 5.4 Step 1 in detail: backdrops

- The floor stays the stage. From head height the 60 m floor fills everything lower than about 3° under the horizon, so a backdrop only ever shows from the horizon up. Backdrops are therefore authored as skies. The floor's fade colour is matched to the backdrop's horizon so there is no hard black line.
- Starting set, to be confirmed (D11): **Void** (today), **Stars**, and one or two dark Poly Haven night or dusk skies.
- Glow and reflection work unchanged.
- Asset recipe, written down once and repeatable: source file, licence note, tone-map, resize, darken the lower half, export. Final files are committed at delivery size. Source HDRs stay out of the repo.

### 5.5 Step 2 in detail: your room (passthrough)

- Selecting it hides the backdrop and calls `enablePassthrough(true)`. A colour lookup table dims the room while a video plays.
- **The limit:** our floor is an opaque dark plane, which would cover the real floor. In this environment the floor is hidden, so there is **no glow and no reflection**. Getting them back means lighting the real room's surfaces as the Premium Media sample does, which needs the Scene permission and a room scan. That would be its own later task.
- **Unverified:** whether the manifest needs a passthrough feature entry. The Spatial SDK passthrough page lists none. Meta's native docs show `com.oculus.feature.PASSTHROUGH`. The spike settles it.
- This reverses the "VR void only" working assumption, so it needs your yes (D13).

### 5.6 Steps 3 and 4 in outline

- **Places.** The floor shrinks to a stage a few metres across and fades to transparent, revealing the photo's own ground. Depends on the spike showing a see-through floor edge still draws correctly against the video layer.
- **Rooms.** One modelled room as a spike before any commitment. The shader work is modest: our floor shader comes from code that already lights walls. The open problems are the art (who makes or licenses the model), limiting screen travel so it cannot pass through a wall, and what floor height and tilt mean inside a room.

## 6. Risks

Numbered to follow `05-risks.md` (last is R29). To be added there if this is approved.

| # | Risk | How we would notice | Fallback |
| --- | --- | --- | --- |
| R30 | A backdrop costs frames during 4K60 at 120 Hz | Spike: dropped and stale frames against the P7-3 baseline, measured on battery | Smaller texture, then drop mips, then hide the backdrop while a video plays |
| R31 | An 8K image is too heavy to load: memory, or a visible hitch on switching | Spike: memory snapshot and load time | Ship 4K backdrops and keep to low-detail skies; block switching until the load finishes |
| R32 | The floor's edge shows as a line against the backdrop | Spike screenshots, then your eyes | Match the fade colour per environment; lengthen the fade |
| R33 | A bright surround makes the picture look washed out or adds glare | Your headset check | Dark-only catalogue; stronger default dim |
| R34 | Discomfort: a flat sphere with no depth, or a horizon at the wrong height | Your headset check, seated and lying down | Skies only (no near objects); the void is one click away |
| R35 | Asset licence trouble in a public repo | Review before commit | CC0 and public domain only, with a recorded source; procedural skies need no asset |
| R36 | Scope creep into 3D rooms | The plan | Step 4 stays a spike until you say otherwise |
| R37 | Passthrough needs a permission, manifest entry or behaves differently on Quest 3S | Spike | Leave step 2 out |

## 7. Roadmap

Written as Phase 9 in the style of `04-roadmap.md`. Each task is finished when its check passes and the evidence is in `STATUS.md`.

### Phase 9 — Environments, step 1 (backdrops)

**Goal:** ENV-4 (new): the user can choose and switch the surroundings. ENV-2 becomes "the default environment is a dark void".

| Task | Work | Check |
| --- | --- | --- |
| P9-0 | **Spike**, debug build, report in `planning/spikes/P9-environments.md`. (a) A skybox behind the flat and curved screen: video, UI panels and VR180 still draw correctly. (b) 4096×2048 against 8192×4096: load time, memory, any hitch during playback. (c) Frame cost at 4K60 and 120 Hz with menus up and Up next scrolling, on battery over Wi-Fi ADB. (d) Our own sky shader on `SceneMesh.skybox`: the dim value works and the texture can be swapped without rebuilding the entity. (e) The floor against a backdrop: fade to a colour, and fade to transparent. (f) Passthrough, only if D13 is yes. | The report answers each point with numbers or screenshots. Stop and ask if (a) or (c) fails. |
| P9-1 | Framework: catalogue, controller, system, the two settings, debug commands. Void only. | Unit tests on the catalogue. With `env void`, a screenshot and the playback log line match today's. |
| P9-2 | Assets: the recipe, an asset list with source and licence, and the starting set. | A headset screenshot of each. APK size before and after. Frame check against baseline for each. |
| P9-3 | Picker: an icon in the top bar before the cog (D10, as decided) and the Environment card in Settings. *Was: the card and a row in the player menu.* | Layout tests in the style of `PlayerMenuFloorTest`. Screenshots. Twenty switches in a row: no crash, memory steady. |
| P9-4 | Behaviour: fade on switch, dim while playing, hidden in VR180, turns on Recenter, remembered across a restart. | Driven by debug commands, each seen in the log or a screenshot. A 30-minute soak on a backdrop: 0 dropped frames, as the void. |
| P9-5 | Version raised by one. `STATUS.md`, architecture §6.1 and §9, requirements and the working assumption updated. | Release build installs and starts. |

**You check in the headset**

- The picture still looks as good as it does in the void. Contrast, glow and reflection.
- Each backdrop: sharp enough, horizon level and at eye height, no shimmer.
- Where the floor meets the sky: no visible line.
- The dim level while a video plays. Pick the default.
- The switch: is the fade through black comfortable?
- Lying down, with the floor raised and tilted.
- Leaning and looking around for a minute: any discomfort?

### Later steps, each its own phase if approved

| Step | First task | Depends on |
| --- | --- | --- |
| 2. Your room | Passthrough environment with a dimmer, floor hidden | D13, and spike point (f) |
| 3. Places | Stage floor that fades to transparent | Spike point (e) |
| 4. Rooms | Spike: one room model, walls lit by the screen, screen travel limited | D8, and a source for the model |
| Extra | Your own 360° photo, read from a folder on the headset | Step 1 |

## 8. Changes to other planning files

Made on 19 Dec 2026, except that passthrough stays in the backlog (D13 is not decided).

- `00-requirements.md`: reword ENV-2, add ENV-4.
- `02-open-questions.md`: record D8 to D13; drop or reword "VR void only".
- `03-architecture.md`: §6.1 (scene) and §9 (floor) gain the environment parts.
- `04-roadmap.md`: add Phase 9; remove "passthrough mode" from the backlog if step 2 is in.
- `05-risks.md`: add R30 to R37.

## 9. Decisions for the product owner

The answers are the agent's reading of "go with recommendations for now", except D10, which is the owner's own words. Say if any is wrong.

| # | Question | Recommendation | Answer, 19 Dec 2026 |
| --- | --- | --- | --- |
| D8 | Which steps are in scope? | Step 1 now. Step 2 next if D13 is yes. Step 3 after step 1 has had a week of use. Step 4 as a spike only. | Step 1 now. The rest not started. |
| D9 | Does the void stay the default? | Yes. Nobody's app changes until they pick something. | Yes. |
| D10 | Where is the control? | Settings card plus a row in the player menu. No top-bar icon: the bar was just reduced to icons (issue #23). | **Overridden by the owner:** an icon in the top bar, before the cog, that moves between environments. The Settings card is kept as well. |
| D11 | Which backdrops first? | Void, Stars, and two dark skies you choose from a shortlist with previews. | Stars and all three candidates stay (the owner, 19 Dec 2026: "all can stay"). |
| D12 | Asset policy? | CC0, public domain or our own only. Committed at final size with a recorded source. | Yes. |
| D13 | Is passthrough ("Your room") now wanted, knowing it has no floor glow at first? | Your call. It is the cheapest step and the one people ask for most, but it reverses an earlier decision. | **Not decided.** Nothing built. |

Also for you: who would make or choose a 3D room, if step 4 ever goes ahead? That, more than code, sets its cost.

## 10. Out of scope

- **Animated or video backdrops.** Motion near the picture is a comfort risk here (issue #9), and a second moving texture competes with 4K60 decoding.
- **Environment sound.** It would compete with the video's audio.
- **Downloadable packs or an environment store.** One headset, sideloaded. Assets ship in the APK.
- **Spatial Editor scenes.** They add a build step that fails without the editor installed (`AGENTS.md`).
- **A Spatial SDK upgrade.** Everything above exists in 0.15.0.

## 11. Sources

Meta developer docs, read 19 Dec 2026 through the Meta VR docs search:

- [Create an environment](https://developers.meta.com/vr/documentation/android-apps/spatial-sdk/spatial-sdk-environment/) (updated 2025-05-13): skybox, image-based lighting, Poly Haven
- [Passthrough, Spatial SDK](https://developers.meta.com/vr/documentation/android-apps/spatial-sdk/spatial-sdk-passthrough/) (2025-10-06): `enablePassthrough`, skybox must be hidden, LUTs
- [Passthrough, essentials](https://developers.meta.com/vr/essentials/horizon-os-passthrough/) (2026-09-15): no special permission for standard passthrough
- [Custom shaders](https://developers.meta.com/vr/documentation/android-apps/spatial-sdk/spatial-sdk-custom-shaders/) (2026-06-25): shader overrides, scene-global attributes
- [Layer and mesh rendering modes](https://developers.meta.com/vr/documentation/android-apps/spatial-sdk/spatial-sdk-2dpanel-layers/) (2026-11-20)
- [File formats and compatibility](https://developers.meta.com/vr/documentation/android-apps/spatial-sdk/spatial-editor-file-compatibility/) (2025-05-15): glTF, PNG and JPEG
- [Premium Media sample overview](https://developers.meta.com/vr/documentation/android-apps/spatial-sdk/spatial-sdk-sample-premiummedia/) and [Media Player sample overview](https://developers.meta.com/vr/documentation/android-apps/spatial-sdk/spatial-sdk-sample-mediaplayer/) (both 2026-05-07)
- 0.15.0 API reference: [`Scene`](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_runtime_scene/), [`SceneMesh`](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_runtime_scenemesh/), [`Mesh`](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_toolkit_mesh/), [`Material`](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_toolkit_material/)

Assets:

- [Poly Haven licence](https://polyhaven.com/license): CC0
- [NASA SVS, Deep Star Maps 2020](https://svs.gsfc.nasa.gov/4851): licence terms not confirmed

Ours: `STATUS.md` (P7-3 performance baseline, issue #9, issue #10, issue #19), `spikes/P6-glow.md`, `spikes/P8-vr180.md`, architecture §6, §9 and §10.
