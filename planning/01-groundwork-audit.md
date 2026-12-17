# Groundwork audit

What is in the repo as of 16 Dec 2026, and what should survive the rebuild.

## What exists

A Meta Spatial SDK 0.15.0 skeleton in Kotlin (`com.questtube`), one `AppSystemActivity`.

- **Scene:** floor-origin reference space, passthrough off, near-black lighting, locomotion unregistered so the thumbsticks are free.
- **Screen:** one layout-XML panel, 3.2 m × 1.8 m, 3.5 m away, grabbable, resizable from 1.28 m to 6 m wide with aspect locked.
- **Content:** a `WebView` that loads a local `player.html`, which pulls in the YouTube IFrame Player API script. No player is constructed. No video plays.
- **Input:** `ThumbstickScrubSystem` reads the digital thumbstick directions every frame and calls a stub.
- **Docs:** `README.md` and `SETUP.md`, written around the IFrame plan. A `.clinerules` file written the same way was removed on 16 Dec 2026, when the agent rules moved to `AGENTS.md`.

The app builds to a black screen with a status line. Nothing in the brief works yet.

## Verdict

The framework choice is right. The content path is a dead end. Keep the shell, replace everything under `youtube/`.

| Piece | Verdict | Why |
| --- | --- | --- |
| Meta Spatial SDK as the framework | Keep | Panels are ordinary Android UI, which suits a UI-heavy app. It has media panels that render video straight to the compositor, with flat, 180 and 360 shapes and stereo modes ([media playback docs](https://developers.meta.com/horizon/documentation/spatial-sdk/spatial-sdk-media-playback)). Meta's Premium Media sample already shows a screen casting light onto the floor ([sample overview](https://developers.meta.com/vr/documentation/spatial-sdk/spatial-sdk-sample-premiummedia)). |
| Gradle setup, version catalog, manifest | Keep | Matches Meta's samples. Spatial SDK 0.15.0 is the latest release (28 Oct 2026), so the repo is current. |
| Scene setup (floor origin, no passthrough, no locomotion) | Keep | Matches ENV-2 and PLY-2. |
| `ScreenPlacement` | Fold into the screen rig | Its default size, distance and limits carry over. It moves one panel along +Z, and the rig has to move a screen with its panels over a sphere. Its +Z and 180° yaw assumptions were never tested on a headset. |
| Grab and resize on the screen (`IsdkGrabbable`, `IsdkPanelResize`) | Replace | Q9 and Q15 chose thumbstick distance and a grip drag of the whole rig. The per-panel grab and the corner resize handle go in P0-3. |
| `ThumbstickScrubSystem` | Rework | It fires every frame the stick is held and was designed for a continuous scrub rate. PLY-2 asks for 10-second steps, so it needs edge detection: one flick, one step. It also treats up and down as seek directions, and Q9 gives that axis to screen distance. |
| `player.html`, `YouTubePlayerBridge`, `YouTubeWebViewSetup` | Replace | See below. |
| `.clinerules` | Removed | It told the coding agent not to add an ExoPlayer, VR180 or 3D path and to stay on a quad UI panel. Those rules contradicted PLY-9 and PLY-10. `AGENTS.md` replaces it for every tool (Q16). |
| `README.md`, `SETUP.md` | Keep the tool setup, rewrite the rest | The install and deploy steps are still good. |

## Why the IFrame player path cannot meet the brief

1. **It is only a player.** The IFrame API plays a video ID it is handed. It has no home feed, subscriptions, Watch Later or History, so BRW-1 and BRW-2 have nothing to stand on.
2. **The official Data API does not fill the gap.** It has no endpoint for the personalised home feed. Watch Later and History have returned empty lists since September 2016, and the related-videos search parameter was removed in August 2023 ([Data API revision history](https://developers.google.com/youtube/v3/revision_history)). That rules out BRW-2 and PLY-6 through official APIs.
3. **Sign-in inside the WebView is on the wrong side of Google's policy.** Google has blocked OAuth sign-in from embedded webviews since 30 September 2021 ([Google Developers Blog](https://developers.googleblog.com/2021/06/upcoming-security-changes-to-googles-oauth-2.0-authorization-endpoint.html)). The skeleton's plan of "sign in in this same WebView" would need a workaround that Google can close at any time.
4. **Picture quality is capped.** The video is drawn inside a web page, which is drawn into the panel's texture. The panel's pixel size becomes the ceiling and the picture takes an extra resampling step. PLY-9 needs the direct-to-compositor media panel instead.
5. **No route to VR180 or 360** (PLY-10).
6. **Embedding can be turned off per video** by the uploader, so some videos would not play at all.

## Things noticed along the way

- `README.md` lists Kotlin 2.1.0. Spatial SDK 0.13.2 moved Meta's Gradle plugin toolchain to Kotlin 2.2 ([0.13.2 release notes](https://developers.meta.com/vr/downloads/package/meta-spatial-sdk/0.13.2/)). Worth aligning when the build is first touched.
- Spatial SDK 0.13.0 added `ProjectionLight`, which derives a light's colour from a panel's content, and `SceneTexture.readAverageColor()` ([0.13.0 release notes](https://developers.meta.com/vr/downloads/package/meta-spatial-sdk/0.13.0/)). Both are candidates for ENV-3.
- The manifest already targets `quest3|quest3s`.
- The manifest also asks for hand tracking (`oculus.software.handtracking` and the `HAND_TRACKING` permission). Q6 chose controllers only, so both entries go in P0-3.
- The skeleton's own notes say the `Controller` component gives thumbsticks as digital directions only. The 0.15.0 reference agrees (`06-research.md`). The design assumes digital sticks.
- The remote is `github.com/CinkadeusBG/QuestTube`. The app is for personal use only (Q2), but because the code lives on GitHub, tokens and captured account data must never be committed.
