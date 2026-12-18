# Spike P6: Floor glow

The Phase 6 spike report (P6-2): where the glow's colour comes from (decision D4).

## Summary (18 Dec 2026)

- **G1 as planned cannot run.** Horizon OS has no software decoder for AVC, VP9 or AV1. The headset's codec lists hold software decoders only for VP8 and MPEG-4 video (`c2.android.vp8.decoder`, `c2.android.mpeg4.decoder`), and YouTube serves neither as a separate stream. A software copy would need a decoder we ship ourselves (Media3's libgav1 or FFmpeg extension, built with the NDK).
- **G2 and G1 on the hardware decoder (G1H) both work, with no cost seen.** 0 dropped frames at 1080p and 2160p60 in every run, the same as the Phase 2 baseline and the glow-off runs today. Both light the floor in the picture's colour.
- **4320p was not tested.** No resolver gives it: NewPipe tops out at 2160p, and Android VR's URLs stop after about a minute (P2-3). The same applies to the baseline.
- **Not yet judged:** whether G2's readable 4K panel shows the artefacts Meta warns of. That needs your eyes (see "For you").

## Setup

- Debug-only spike code. The mode is stored with `glow-mode <off|g1|g1h|g2>` and used from the next start, because panel registrations are fixed at startup. `glow` reports the mode and the copy's state.
- **Light** (`scene/Glow.kt`): a `ProjectionLight` (point, intensity 3, range 4) on an entity hanging from the screen rig, 0.9 m below its centre (the lower edge) and 0.3 m toward you. It samples:
  - **G2:** the main video panel, registered with `ReadableVideoSurfacePanelRegistration` at 3840×2160 panel pixels and 12 mips, so 2160p is not scaled down.
  - **G1 / G1H:** a 256×144 readable panel (8 mips) 0.3 m behind the screen, fed by a second ExoPlayer (`playback/GlowCopy.kt`). The copy plays the lowest stream at 144p, video only (audio disabled in the track selector, so none is fetched), muted. Every 500 ms it matches the main player's play state and speed. When it has drifted more than 150 ms, it seeks to the main position plus 50 ms. On any error it stops and never asks YouTube again by itself.
- **Videos:** the test list's 1080p (`9bZkp7q19f0`, VP9 1920×1080) and 4K60 (`xeXV1KoX034`, VP9 3840×2160@60). Both play through the normal watch path (`select`) on the test account.
- **Window:** the 4K60 baseline run hit YouTube's one-minute 403 at 61 s, so the G2 and G1H runs read their counters at about 48 s.
- **Power:** the headset was on AC power throughout, which can raise clock ceilings (Meta's guidance). The numbers compare like with like, but say nothing about running on battery.

## Results

| Mode | 1080p main picture | 2160p60 main picture | Copy | Floor under the screen (mean RGB, 0–255) |
| --- | --- | --- | --- | --- |
| Off (baseline) | 1641 frames, 0 dropped | 4153, 0 | none | 40, 33, 28 (both videos) |
| G1 (software) | 1642, 0 | 1 frame after the 403 resume (see R29) | **did not start:** "no stream with a software decoder" | 40, 33, 28: no light |
| G2 | 1157, 0 | 2941, 0 | none | 45, 38, 31 / 48, 38, 30 |
| G1H | 1166, 0 | 2945, 0 | `c2.qti.vp9.decoder`, VP9 256×144: 1207 frames / 1517 frames, 0 dropped, drift −75 / −62 ms, 1 correction each | 46, 39, 32 / 49, 40, 30 |

- The main decoder was `c2.qti.vp9.decoder` (hardware) in every run, at the chosen size.
- In G1H the main picture and the copy share the hardware VP9 decoder block as two sessions. Neither dropped a frame.
- The copy's one correction per video is the start: it begins from the main player's position at that moment, and the seek to catch up lands within the 150 ms window.
- Screenshots (4K60, owl): `img/P6-2-off-4k60.jpg`, `img/P6-2-g2-4k60.jpg`, `img/P6-2-g1h-4k60.jpg`. The glow is faint, a warm patch under the picture, at the Phase 6-1 light settings. P6-3 tunes strength and placement.

## R29, seen working

The 4K60 run in G1 mode, 14:01:44: `HTTP 403 on itag 315 (url client VISIONOS) ... media time 61 s`, then `403 at 61 s: resolving once more in 1 s and resuming there`. NewPipe resolved again and the video resumed at 61 s, first frame 3.8 s later, 0 dropped. This is the first time the delayed recovery has been seen working on the headset.

## Options for D4 now

| | What | For | Against |
| --- | --- | --- | --- |
| G2 | The main picture on the readable path. | One player, one stream from YouTube. Measured: no dropped frames up to 2160p60. | Meta warns of artefacts on 4K readable panels. Not yet looked at. The picture leaves the direct-to-surface path that Phase 2 chose for quality. |
| G1H | The 144p copy on the hardware decoder. | The main picture stays direct-to-surface. Measured: no dropped frames, drift under 100 ms. | Two players and a second stream from YouTube, as G1 had. Two hardware sessions: untested at 8K and with AV1. |
| G1 with our own decoder | Media3's libgav1 or FFmpeg extension, built with the NDK. | As G1 was planned. | Needs the NDK installed and native code built. More work, for a gain the measurements do not show. |
| G3 | Storyboard colours. | No second decode. | Changes every few seconds at best. |

**Recommendation:** G2, if you see no artefacts on a 4K video. It is the simplest, and the measurements show no cost. Otherwise G1H.

## Outcome (18 Dec 2026)

You compared G2 and G1H in the headset. Both worked, but a point light puts a single spot on the floor, not the soft glow of a television in a dark room. Decision (D4): G2 as the picture source, feeding a floor shader adapted from Meta's Premium Media sample (`03-architecture.md` section 9). That sample targets Spatial SDK 0.15.0, our version. Its shader needs the Android NDK's `glslc` at build time.
