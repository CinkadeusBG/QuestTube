# Spike P2: Playback

The Phase 2 spike report. Each task adds its section when it runs.

## P2-1 Direct-to-surface video panel

Run on 17 Dec 2026 on the Quest 3 (Horizon OS, Android 14), debug build.

- **Setup.** Media3 ExoPlayer 1.11.1 draws onto the surface that `VideoSurfacePanelRegistration` hands over. The panel is a 3.2 × 1.8 m quad at the screen's place, with `MediaPanelRenderOptions(zIndex = 0)`. The test stream is Media3's public `frame-counter-one-hour.mp4`, from the Media3 demo app's sample list.
- **Layer order.** In 0.15.0, UI panels set their layer order through `LayerConfig.zIndex`, which defaults to 0. So the video stays at 0, and UI panels go to 1 from Phase 3, when the first UI panel sits in front of the video.
- **Build.** Media3 1.11 needs `compileSdk` 36. With your approval, Android SDK Platform 36 was installed and `compileSdk` raised to 36. `minSdk` and `targetSdk` stay 34. Media3 1.4.1 is the newest version that builds against 34.

**Result.**

- Log: `video decoder c2.qti.avc.decoder (hardware), started in 31 ms`.
- The debug `stats` command 27 s in: `video 1280x720, rendered 689, dropped 0 (0.00%)`.
- **The screenshot includes the video layer.** Meta Cam's capture showed the frame counter at 00:00:28 on the screen quad. So screenshots can show the picture as well as the UI. The playback log line stays the evidence for frame counts.

Still to check in the headset (Phase 2 list): whether the controller and its pointer draw in front of the video (risk R24).

## P2-2 Codec capability probe

Run on 17 Dec 2026 on the headset. At startup the app logs each hardware decoder's limits under `QuestTube/Codec`. The debug command `probe` resolves each test video once with Android VR, one at a time with a 2 s pause. For every distinct video format, it asks the decoder whether it accepts that exact size and frame rate (`areSizeAndRateSupported`).

| Codec | Hardware decoder | Sizes | 7680×4320 | 3840×2160 |
| --- | --- | --- | --- | --- |
| AV1 | `c2.qti.av1.decoder` | up to 8192 × 8192 | up to 60 fps | up to 240 fps |
| VP9 | `c2.qti.vp9.decoder` | up to 7680 × 7680 | up to 35 fps | up to 120 fps |
| H.264 | `c2.qti.avc.decoder` | up to 8192 × 8192 | up to 60 fps | up to 240 fps |

**Every format on the test list was accepted**, none refused, including:

- 8K60 AV1 (7680×4320).
- 360 at 7680×3840 and 7680×4320.
- VR180 at 7680×4096p60.
- The 3552×2160 non-16:9 video.
- 4K60 VP9.
- The HDR rungs. HDR is still skipped in v1.

YouTube offers no VP9 above 2160p on these videos, so VP9's 35 fps limit at 8K does not matter. These are the decoder's claims; P2-3 checks them against frames actually dropped.

**Finding: a fresh install's first request meets a bot check.**

- The first Android VR `player` call after the app started, with no visitor ID yet, was refused with "not a bot" (`BOT_CHECK`).
- Every call after it in the same process worked, because the refusal itself hands out a visitor ID, which the transport keeps.
- Repeated in a new process, probing the same video twice: the first call was refused, the second accepted 6 s later. Two requests in all.

So the app must keep the visitor ID across launches. The resolver chain must also not count a refusal of a request sent without a visitor ID as "this resolver is blocked" (R23). P2-3 does both.

