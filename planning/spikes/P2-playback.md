# Spike P2: Playback

The Phase 2 spike report. Each task adds its section when it runs.

## Summary (17 Dec 2026)

- **Source:** NewPipe first, Android VR as fallback (D1). Android VR URLs are refused past about a minute of media, signed in or not.
- **D3 answer:** 2160p60 is the highest that plays, and it plays cleanly: 0 dropped frames in every run, AV1 and VP9 alike. Codec preference at any height: AV1, then VP9, then AVC. 8K never reaches the player: NewPipe offers no 4320p, and 4K60 is the target.
- **Results table:** "P2-3 part two" below. 14 of 14 test-list runs pass (one stereo 360 needed a solo rerun).
- **Controls:** a sideways flick of the right stick is 10 s, a hold repeats, A is play/pause. Debug `seek` landed exactly on target (P2-4).
- **Shape:** the quad takes each video's aspect through `Scale` (P2-5).
- **Log:** one `QuestTube/Playback` line per session (decoder, size, frames rendered and dropped, stalls, position, why it ended), P2-6.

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

## P2-3 Resolver to DASH source (part one, stopped for D1)

Built: `ResolverChain` (Android VR, then NewPipe), `FormatSelector` and `DashManifest` in `:youtube`, with unit tests. In `:app`: `YouTubePlayback`, a DASH source from the generated manifest, an HLS source for live, a stall counter, the visitor ID kept in the app's files, and debug commands `play ID [height] [vr|np]` and `run-tests`. The test runner writes its results to `files/playback-tests.txt` on the headset, because the headset's log buffer turns over in minutes.

First full run, 17 Dec 2026:

| Run | Resolver, chosen | Result |
| --- | --- | --- |
| 1080p video, auto | Android VR, AV1 1080p24 | PASS: 1441 frames, 0 dropped |
| 4K60 video, auto | Android VR, VP9 2160p60 | PASS: 3606 frames, 0 dropped |
| 8K video at 1080p, 1440p, 2160p, 4320p, auto | Android VR, AV1 | FAIL: picture lost before 60 s |
| Live, not 16:9 | Android VR | FAIL: picture lost before 60 s |

**Finding: Android VR's URLs are refused after about one minute of video.**

- Played alone, the 8K video at 1080p through Android VR got `HTTP 403 on itag 399 at byte 18434268, media time 54 s`, and the player stopped.
- At 2160p the 403 came at 57 s, about 140 MB in. So the cut-off is by time, not by bytes.
- The same video through NewPipe at 2160p60 AV1 played 90 s: 5415 frames, 0 dropped, 0 stalls.
- The two passes above ended their 60 s window just before the cut-off.

This matches the yt-dlp note in `06-research.md`: since Aug 2026, Android VR formats need a proof-of-origin token, and without one they are refused. Without a token, YouTube serves only about the first minute. P1-6's 20 MB download test never got that far.

What the hardware showed while it played: every run that played had 0 dropped frames, up to 2160p60, before the cut-off. 4320p60 AV1 was never tested for a full minute.


## P2-3 part two: NewPipe first (17 Dec 2026)

Premium test (owner account, separate token folder, reads only):

- One mid-file 1 MB range on the PC: Android VR signed out HTTP 403, NewPipe HTTP 200. The cut-off comes with the URL and does not build up during playback.
- Owner's TV `player`: 20 video formats and 6 audio, 0 direct URLs, 1 cipher (low muxed). The test account gets 19 and 4. Premium adds formats, but its HD is SABR-only too.

D1: NewPipe first, Android VR as fallback. Second full run on the headset:

| Run | Chosen (all NewPipe, hardware decoder) | Result |
| --- | --- | --- |
| 8K video at 1080p | AV1 1080p60 | PASS: 3614 frames, 0 dropped |
| 8K video at 1440p | AV1 1440p60 | PASS: 3608, 0 |
| 8K video at 2160p | AV1 2160p60 | PASS: 3617, 0 |
| 8K video at 4320p | AV1 2160p60 (no 4320p from NewPipe) | PASS: 3609, 0 |
| 1080p, auto | VP9 1080p24 | PASS: 1446, 0 |
| 4K60, auto | VP9 2160p60 | PASS: 3605, 0 |
| 8K, auto | AV1 2160p60 | PASS: 3612, 0 |
| Live, auto | HLS, AVC 1080p | PASS: 1806, 0 |
| Not 16:9, auto | AV1 3552x2160p24 | PASS: 1446, 0 |
| Over 3 hours, auto | VP9 1080p25 | PASS: 1503, 0 |
| 360 mono, auto | AV1 2160p30 | PASS: 1807, 0 |
| 360 stereo, auto | AV1 2160p30 | FAIL in the run (no picture, 1 stall). Played alone after: 1218 frames in 40 s, 0 dropped |
| VR180, auto | AV1 2160p60 | PASS: 3607, 0 |
| Solid colours, auto | AV1 1080p60 | PASS: 3119, 0 |

What NewPipe first leaves out (neither is required; 4K60 is the target):

- 8K. NewPipe's top for 2y2Z06hVmWE is 2160p60. Android VR lists 4320p60 AV1 but cuts off after a minute.
- Projection metadata, which matters only for the optional Phase 8 (360/VR180).

## P2-4 Controller input and seek

- `StickInterpreter` (pure): the first axis owns the stick until it centres; a diagonal arriving in one frame goes to sideways. One step per flick, repeating every 250 ms after 500 ms. 4 unit tests.
- `ControllerInputSystem` reads the `right_controller` attachment's `Controller` each frame. Stick steps and A go to the same `dispatch` that the debug `seek` and `pause` commands use.
- Headset, paused: `seek +10` went 14 762 → 24 762 ms. Ten in one adb call went 24 762 → 124 762 ms. Exact both times.
- Not measured: the physical stick (controllers asleep on the desk). On the owner's list.

## P2-5 Aspect fit

- A non-uniform `Scale` on the video panel entity reshapes the compositor layer, so no rebuild is needed. `VideoFit` keeps the whole picture inside the 16:9 box. 4 unit tests.
- Not-16:9 video (3552x2160): scale 0.925 x 1; screenshot aspect 1.64 against 1.644. Screenshots in `img/`.

## P2-6 Session log line

One line per session, logged on whichever comes first: end, error, replace, stop or release. Checked on the headset:

```
session DVvpPhY-a5Y auto chain: decoder c2.qti.av1.decoder (hardware), video 1920x1080, rendered 3120, dropped 0 (0.00%), stalls 0, position 52 s, ended: ended
session 9bZkp7q19f0 auto chain: decoder c2.qti.vp9.decoder (hardware), video 1920x1080, rendered 376, dropped 0 (0.00%), stalls 0, position 15 s, ended: stopped
```

The `stop` sent after the first video ended added no second line.
