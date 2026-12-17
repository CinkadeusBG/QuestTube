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
