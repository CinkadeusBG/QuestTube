# Research notes

What was checked on 16 Dec 2026 and where it came from. YouTube's internals and the Spatial SDK both move fast, so every fact here carries its source and should be re-checked when the phase that depends on it starts.

Items marked **(unverified)** come from general knowledge of how these systems work, not from a source read during this research. Treat them as leads.

## YouTube access

| Finding | Source |
| --- | --- |
| The official Data API cannot retrieve Watch Later or History (empty lists since 15 Sep 2016). Its related-videos search parameter was removed on 7 Aug 2023. It has no home-feed endpoint. | [Data API revision history](https://developers.google.com/youtube/v3/revision_history) |
| Google blocks OAuth sign-in from embedded webviews, enforced since 30 Sep 2021. | [Google Developers Blog](https://developers.googleblog.com/2021/06/upcoming-security-changes-to-googles-oauth-2.0-authorization-endpoint.html) |
| YouTube's own TV sign-in is a device code: the device shows a code, the user enters it at yt.be/activate on a phone or computer. | [YouTube Help](https://support.google.com/youtube/answer/3015415) |
| YouTube.js implements that flow using the TV app's client ID and secret. The resulting token "only works with the TV Innertube client". Other client types need cookies. | [YouTube.js authentication guide](https://ytjs.dev/guide/authentication) |
| Around Sep 2025 Google changed OAuth scopes and signed-in use of several clients stopped working, including the signed-in Android VR client. TV and TV Simply still support sign-in, and both need the JavaScript player. | [ReVanced Extended issue 3235](https://github.com/inotia00/ReVanced_Extended/issues/3235) |
| yt-dlp's client table, last edited 12 Jul 2026: `android_vr` needs no proof-of-origin token, but cannot play "made for kids" videos. `tv` needs no token, but without a signed-in session its formats are DRM-protected and sometimes only SABR formats are offered. `web` offers only SABR formats. `web_embedded` plays only embeddable videos. HLS live streams need no token except on `ios`. | [yt-dlp PO Token Guide](https://github.com/yt-dlp/yt-dlp/wiki/PO-Token-Guide) |
| The same guide warns that requests missing an expected token can fail with HTTP 403 or lead to an account or IP address block. It also notes that Premium subscribers are exempt from the streaming-token requirement. | [yt-dlp PO Token Guide](https://github.com/yt-dlp/yt-dlp/wiki/PO-Token-Guide) |
| Since Nov 2025 yt-dlp needs an external JavaScript runtime plus its `yt-dlp-ejs` solver scripts for full YouTube support. Extraction without one is deprecated and expected to lose formats over time. | [yt-dlp announcement, issue 15012](https://github.com/yt-dlp/yt-dlp/issues/15012) |
| NewPipeExtractor is maintained: 0.27.1 on 10 Nov 2026, Java 17 or later. It worked around SABR enforcement by switching player clients and dropped its Android and iOS client paths because tokens for them can no longer be generated. It has no account sign-in. | [NewPipeExtractor releases](https://github.com/TeamNewPipe/NewPipeExtractor/releases), [0.27.0 summary](https://freedom.tech/posts/2026-11-07-newpipe-extractor-0-27-0/) |
| SmartTube, an Android TV client using the TV code sign-in, is still shipping builds (21.84 beta). Its announcement says a code grant has limited permissions and can be revoked in the Google Account under third-party connections, where it is listed as YouTube TV. | [SmartTube releases](https://www.github.com/yuliskov/SmartTube/releases), [announcement mirrored on APKMirror](https://www.apkmirror.com/?p=12871920) |
| A full SABR client has been reverse-engineered by others (token minted in a WebView, custom ExoPlayer source). Useful only if YouTube forces SABR on every client. | [PipePipeExtractor issue 66](https://github.com/InfinityLoop1308/PipePipeExtractor/issues/66) |
| yt-dlp's client table, file last changed 12 Dec 2026, read 17 Dec 2026, says of `android_vr` 1.65.10: "Since 2026.08.17, ALL formats (including live HLS and itag 18) are 403'd", and its proof-of-origin policy for it is now `required=True` for HTTPS and DASH, unless a player token is sent. A `clientVersion` above 1.65 "may return SABR streams only". This undercuts the default first resolver (D1). P1-6 measures it. | [yt-dlp `_base.py`](https://github.com/yt-dlp/yt-dlp/blob/master/yt_dlp/extractor/youtube/_base.py) |
| Seen in P1-9, 17 Dec 2026: the signed-in TV `player` response's `playbackTracking` URLs (`s.youtube.com/api/stats/playback` and `/watchtime`), called with the TV OAuth token as a Bearer header and yt-dlp's `_mark_watched` parameters, put the video first in the account's history. No cookies needed. | `spikes/P1-youtube-access.md` |
| Seen in P1-6, 17 Dec 2026: the signed-in TV `player` call needs `playbackContext.contentPlaybackContext.signatureTimestamp`, the 8-digit `sts` from `/s/player/{id}/tv-player-ias-tcl.vflset/tv-player-ias-tcl.js`. Without it the answer is "The page needs to be reloaded". With it, the age-restricted and made-for-kids test videos answer `OK`, but every adaptive format is SABR-only (`serverAbrStreamingUrl`, no `url` or `signatureCipher`). Only itag 18 has a URL, with an `n` parameter that NewPipeExtractor 0.27.1's solver cannot solve. Android VR names stereo 360 in `projectionType` (`EQUIRECTANGULAR_THREED_TOP_BOTTOM`) and flat 3D in `stereoLayout`. | `spikes/P1-youtube-access.md` |
| Seen in P1-2, 17 Dec 2026: `browse` with `hl=en` returns HTTP 200 for TV signed in (home, `FEwhat_to_watch`), and for Android VR and Web signed out (a public channel). Labels are English. The TV home response opens with ad items ("Sponsored", "Ad options"), which the home parser must skip. Fetching the TV sign-in page with yt-dlp's long Cobalt user agent returns a page without the `base-js` script, so sign-in keeps YouTube.js's short `Cobalt/Version` agent. | `STATUS.md`, P1-2 |
| Seen in P1-3, 17 Dec 2026, TV profile signed in: `FEsubscriptions`, `FEhistory`, `VLWL`, `VLLL` and `FEplaylist_aggregation` all answer HTTP 200. Every item is a `tileRenderer` with a `contentType` (VIDEO, PLAYLIST, CHANNEL, SHORTS); ads have none. Home and subscriptions are shelves in a `sectionListRenderer`. Subscriptions has one tab per channel with "All" first. History and the playlists page are a `gridRenderer`. A playlist is a `twoColumnRenderer` with a `playlistVideoListRenderer`. Page two comes from `browse` with `continuation` and arrives as `continuationContents.sectionListContinuation`. YouTube.js has dropped its TV client, so there is no reference source for these shapes. | `STATUS.md`, P1-3 |
| Seen in P1-4, 17 Dec 2026, TV `next` signed in: details in `singleColumnWatchNextResults.results…videoMetadataRenderer`. Related videos in `singleColumnWatchNextResults.pivot.sectionListRenderer`, shelves of `tileRenderer` with a continuation. The description and like count are in the `structuredDescriptionContentRenderer` engagement panel. The `comment-item-section` panel holds a `reloadContinuationData` token. `next` with that token returns `itemSectionContinuation` with 20 `commentThreadRenderer`s and a further token. So TV serves comments itself. | `STATUS.md`, P1-4 |
| Seen in P1-5, 17 Dec 2026: a TV channel `browse` returns a `channelHeaderRenderer` and titled shelves. Browsing a shelf's endpoint with its `params` returns the same page again, so TV pages a shelf by its own continuation, answered as `horizontalListContinuation`. TV `search` items are `lockupViewModel` (`contentType` LOCKUP_CONTENT_TYPE_VIDEO, MUSIC, CHANNEL, PLAYLIST, SHORT). The results are the first shelf and page by that shelf's continuation. "rick astley" gave 20 + 17 results and then no more. | `STATUS.md`, P1-5 |

**(unverified)** leads for Phase 1:

- The `android_vr` client returns direct stream URLs that need no signature or `n` solving. This is the reason it is the default first resolver, so it is the first thing Phase 1 tests.
- InnerTube endpoint names: `browse`, `next`, `player`, `search`, `like/like`, `like/dislike`, `like/removelike`, `subscription/subscribe`, `subscription/unsubscribe`, `browse/edit_playlist`.
- Browse IDs: `FEsubscriptions`, `FEhistory`, `FElibrary`, Watch Later as playlist `WL`, Liked as playlist `LL`. The home feed's ID differs by client.
- Watch history is recorded by calling the tracking URLs in a signed-in `player` response (`playbackTracking`).
- Device-code endpoints live under `https://www.youtube.com/o/oauth2/`.
- Signed-out clients send a visitor ID that they obtain on first contact and then reuse. The reference clients show how. Requests without one are more likely to be challenged.
- A signed-out request can be refused with "Sign in to confirm you're not a bot". The refusal follows the network address, not the video (risk R23).
- An account call on the TV client returns the signed-in account's name and channel. The test bench's write guard needs one stable identifier from it.

Take exact values from current reference source at build time, never from memory: yt-dlp's client table, YouTube.js (MIT licence), NewPipeExtractor (GPL-3.0). SmartTube is worth reading for behaviour but check its licence before copying anything.

## Video on Quest 3

| Finding | Source |
| --- | --- |
| Supported 2D codecs: AV1 (Quest 3 and later only), HEVC, VP9, AVC. Hardware decode limit is 8192×4096 at 60 fps. Meta says to query `MediaCodecInfo.CodecCapabilities` per device. | [Meta media requirements](https://developers.meta.com/vr/documentation/android-apps/media-requirements) |
| Meta's browser supports 4K for all formats and 8K only on H.265 and AV1. | [Browser video support](https://developers.meta.com/vr/documentation/web/browser-video/) |
| The official YouTube VR app plays 8K60 on Quest 3 from version 1.54. HDR tops out at 4K. | [Mixed News](https://mixed-news.com/en/youtube-vr-8k-playback-quest-3/), [Yahoo Tech](https://www.yahoo.com/tech/google-just-updated-youtube-vr-212243093.html) |
| For flat video, 8K is likely wasted on the Quest 3's 2064×2208 per-eye displays. | [TechRadar](https://www.techradar.com/computing/virtual-reality-augmented-reality/youtube-can-stream-8k-videos-to-your-meta-quest-3-even-though-its-displays-arent-8k) |
| User reports of VP9 above 4K failing on Quest 3. Unconfirmed, but a reason to prefer AV1 above 2160p. | [itch.io thread](https://itch.io/post/8977312) |
| Meta's stated limit of 8192×4096 is shorter than YouTube's 8K frame of 7680×4320, though it holds more pixels. The official app plays 8K, so the decoder accepts it. A probe has to ask the decoder about the exact size and not compare against a maximum. | Follows from the first and third rows above |

## Spatial SDK

| Finding | Source |
| --- | --- |
| Latest release is 0.15.0, 28 Oct 2026. The repo is already on it. | [Spatial SDK release notes](https://developers.meta.com/horizon/release-notes/spatial-sdk/) |
| `VideoSurfacePanelRegistration` renders straight to the panel surface. Meta recommends it for high-resolution, DRM and 360 video. It cannot take custom shaders. `ReadableVideoSurfacePanelRegistration` exposes the texture for effects at lower performance. | [Media playback](https://developers.meta.com/horizon/documentation/spatial-sdk/spatial-sdk-media-playback) |
| Shapes: `QuadShapeOptions`, `Equirect180ShapeOptions`, `Equirect360ShapeOptions`. Stereo modes: `None`, `MonoLeft`, `MonoUp`, `LeftRight`, `UpDown`. | same |
| Large panels, 4K in particular, can show cropping or black pixels. Direct-to-surface is the stated workaround for video. | same |
| Direct-to-surface panels get no Android input. Use `SceneObject` input listeners. | same |
| Meta's Premium Media sample lights the floor from the screen: it reads the video panel's texture at high mip levels and feeds a custom shader (`HeroLightingSystem.kt`, `heroLighting.glsl`). It uses readable rendering for flat non-DRM video and direct-to-surface for everything else. Its Compose panels run in separate processes and talk over IPC. | [Premium Media sample](https://developers.meta.com/vr/documentation/spatial-sdk/spatial-sdk-sample-premiummedia) |
| `ProjectionLight` (0.13.0) is a component that derives a point or spot light's colour from the average colour of a panel's rendered content, with smoothing. `sourcePanel` can point at a different entity. | [ProjectionLight reference](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_toolkit_projectionlight) |
| 0.13.2 added `Scene.requestExactDisplayRate()` and experimental in-place panel resize. 0.13.1 added `VisibilityState`. | [0.13.2 notes](https://developers.meta.com/vr/downloads/package/meta-spatial-sdk/0.13.2/), [0.13.1 notes](https://developers.meta.com/vr/downloads/package/meta-spatial-sdk/0.13.1/) |
| Compose panels: add `meta-spatial-sdk-compose`, register `ComposeFeature`, use `ComposeViewPanelRegistration`. View-based panels are the lighter option and can share a view model with the immersive activity. | [Jetpack Compose in panels](https://developers.meta.com/horizon/documentation/spatial-sdk/spatial-sdk-2dpanel-compose/) |
| Text entry: the UI Set's `SpatialTextField` and `SpatialSearchBar` bring up the system keyboard when focused in a panel. A plain `EditText` has been reported as unreliable. | [UI Set input](https://developers.meta.com/horizon/documentation/spatial-sdk/spatial-sdk-ui-input/), [forum thread](https://communityforums.atmeta.com/discussions/Questions_Discussions/spatial-sdk-virtual-keyboard-is-not-shown-/1319590) |
| `CylinderShapeOptions(radius, width, height)` makes a curved panel. A smaller radius curves more. Width is arc length. Its declaration lists both the UI-panel and the media-panel shape interfaces. The media playback guide itself shows only quad and equirectangular shapes, and does not say whether a shape can change after creation. | [CylinderShapeOptions, 0.15.0](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_toolkit_cylindershapeoptions), [declaration as shown for 0.12.0](https://developers.meta.com/horizon/reference/spatial-sdk/v0.12.0/com_meta_spatial_toolkit_cylindershapeoptions) |
| Raw input: the `Controller` component exposes `buttonState` and `changedButtons` against `ButtonBits` (`ButtonA`, `ButtonB`, `ButtonX`, `ButtonY`, thumbstick directions and so on), with `isDown`, `isPressed` and `isReleased`. | [Inputs and controllers](https://developers.meta.com/vr/documentation/spatial-sdk/spatial-sdk-inputs-controllers/) |
| Thumbsticks appear only as digital direction bits: `ButtonThumbRU`, `RD`, `RL`, `RR` and the matching left-hand set. No analog stick, trigger or grip value is documented for 0.15.0. Grip is `ButtonSqueezeL` and `ButtonSqueezeR`. The index trigger is `ButtonTriggerL` and `ButtonTriggerR`. A panel's `clickButtons` chooses which buttons click it. | [Controller reference, 0.15.0](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_toolkit_controller), [ButtonBits reference, 0.15.0](https://developers.meta.com/vr/reference/spatial-sdk/v0.15.0/com_meta_spatial_runtime_buttonbits) |
| Compositor layers are ordered with `zIndex`: `LayerConfig(zIndex = …)` on a UI panel and `MediaPanelRenderOptions(zIndex = -1)` on a media panel. The media guide uses `-1` to put video behind UI panels. | [Panel layers](https://developers.meta.com/horizon/documentation/spatial-sdk/spatial-sdk-2dpanel-layers/), [Media playback](https://developers.meta.com/horizon/documentation/spatial-sdk/spatial-sdk-media-playback) |

**(unverified)** for Phases 2, 3 and 6. None of these is answered on the pages read:

- Whether the SDK scrolls a panel under the pointer by itself when the thumbstick moves. The panel input page could not be found on 16 Dec 2026.
- How controller models and the pointer are ordered against a compositor layer. The layers page covers one panel against another only.
- Whether a screenshot taken through the CLI or `adb` includes a direct-to-surface video layer.
- Whether a Compose `Popup` or `Dialog` opened inside a panel appears in the scene.
- Whether a `ProjectionLight` can read a UI panel that is drawn as a compositor layer.

## VR180 and 360

| Finding | Source |
| --- | --- |
| YouTube marks formats with a projection type. `EQUIRECTANGULAR` and `MESH` both occur. | [Invidious commit](https://git.linux.ucla.edu/lug/invidious/commit/50c8afb525429dcdb5a9b9bb4cf798ee9f62da2a) |
| VR180 uses a mesh projection: the file carries two meshes, one per eye, so it suits fisheye lenses. It is not plain 180° equirectangular. | [Google spatial-media VR180 spec](https://github.com/google/spatial-media/blob/master/docs/vr180.md) |
| A WebXR project gets unencrypted MESH and EQUIRECTANGULAR streams up to 4320p from a VR-capable client and parses the mesh boxes itself. Good reference for Phase 8. | [youtubeWebXr](https://github.com/mmis1000/youtubeWebXr) |

**(unverified)**: Media3 ships a parser for the mesh box (`androidx.media3.exoplayer.video.spherical.ProjectionDecoder`). Some 360 videos are served in an equi-angular cubemap layout, which neither SDK shape handles.

## Tooling for an agent-built Quest app

| Finding | Source |
| --- | --- |
| Meta VR CLI (`metavr`, 1.8.0) installs toolchains, manages devices, deploys and launches builds, captures screenshots and searches live developer docs. It runs an MCP server so an agent can call the same things. | [AI tools overview](https://developers.meta.com/vr/discover/ai-tools/), [Meta VR CLI](https://developers.meta.com/vr/downloads/package/meta-vr-cli/) |
| The MCP server starts with `metavr mcp server` and speaks stdio, so any MCP client can use it. `metavr mcp install <tool>` writes the config for a named tool: Claude Code, Cursor, VS Code, Windsurf, Zed, Gemini CLI, Codex, Android Studio and others. `metavr mcp install project` writes a generic project-local config. `metavr init` sets up skills and the MCP server together. | [Install Meta VR CLI](https://developers.meta.com/vr/essentials/metavr-install), [agentic-tools README](https://github.com/meta-quest/agentic-tools) |
| Without MCP the same jobs are plain commands: `metavr device list`, `metavr capture screenshot`, `metavr log` (a shortcut for `adb logcat`), `metavr docs search "<query>"`, `metavr doctor`, and the `metavr app` group for install and launch. `--device` picks the headset and `--json` gives machine-readable output. | same |
| On Windows the CLI installs with a PowerShell one-liner from Meta's install page, or with `npm install -g metavr`. It lands in `.metavr\bin` under the user's home folder. | [Install Meta VR CLI](https://developers.meta.com/vr/essentials/metavr-install) |
| The skills, including `hz-spatial-sdk` for Spatial SDK, live in `meta-quest/agentic-tools`. Each coding tool has its own plugin or skills route to them, and Meta's pages disagree with each other on some of those commands (the plugin name for Claude Code, the verb for Codex). Take the command from the tool's own help at install time. Doc retrieval covers Spatial SDK and Android. | [Meta VR CLI in other tools](https://developers.meta.com/vr/essentials/metavr-other-tools), [agentic-tools README](https://github.com/meta-quest/agentic-tools), [AI tooling overview](https://developers.meta.com/horizon/documentation/unreal/ts-ai-tooling-overview/) |
| `AGENTS.md` is the instructions file shared across coding agents: Codex, Cursor, Copilot's coding agent, Cline, Windsurf, Zed and many more read it, and the file nearest the edited code wins. Claude Code reads it directly when the repo has no `CLAUDE.md` (version 2.1.277 or later), and otherwise through an `@AGENTS.md` import in `CLAUDE.md`. Gemini CLI reads it once `context.fileName` in its settings names it. | [agents.md](https://agents.md/), [Claude Code memory docs](https://code.claude.com/docs/en/memory), [Cline rules](https://docs.cline.bot/features/cline-rules), [Gemini CLI context files](https://geminicli.com/docs/cli/gemini-md/), [Copilot repository instructions](https://docs.github.com/en/copilot/how-tos/configure-custom-instructions/add-repository-instructions) |
| Meta XR Operator lets an agent drive controllers and take screenshots in a running app, but it is documented for Unity and Unreal. Do not plan on it for a Spatial SDK app. | [Meta XR Operator](https://developers.meta.com/vr/documentation/unity/meta-xr-operator/) |

## Context

UploadVR reported a major redesign of the official YouTube app on Quest, found as hidden entry points in its builds: a smart-TV style browser that switches to a spatial player during playback. Before it, the app's design had barely changed since the 2018 Oculus Go version. That older design is what the reference images show and what QuestTube sets out to bring back. ([UploadVR](https://www.uploadvr.com/youtube-could-be-getting-a-major-redesign-on-quest-vr-glasses/))
