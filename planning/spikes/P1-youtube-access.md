# Spike P1: YouTube access

The Phase 1 spike report. P1-6 (stream resolvers) is below; P1-7 to P1-10 add their sections when they run.

## P1-6 Stream resolvers

Run on 17 Dec 2026 from the owner's PC, with the bench's `resolve` command. All requests were sequential, with a 2 s gap between videos. Android VR: one signed-out `player` call per video. NewPipeExtractor v0.27.1: 45 HTTP requests for 10 videos. Raw outputs are in the git-ignored `captures/p1-6-*.txt`.

The PC's line speed, measured with a plain 25 MB download from Cloudflare's speed-test endpoint: **81 Mbit/s**.

### What each resolver returns

| Video | Kind | Android VR | NewPipe |
| --- | --- | --- | --- |
| `9bZkp7q19f0` | Plain 1080p (new pick) | 1080p24, AV1, VP9, H.264 | 1080p24, VP9, H.264 |
| `dQw4w9WgXcQ` | Was the 1080p row | 2160p25, AV1, VP9, H.264 | not run |
| `xeXV1KoX034` | 4K60 | 2160p60 AV1. 16 HDR formats too | 2160p60 VP9, no AV1, no HDR |
| `EJr3uAQwGek` | 8K | **4320p60 AV1**. 17 HDR formats. Highest SDR is 2160p | **2160p60 only** |
| `rFZHOHl-L8A` | Live | 1080p30 H.264, HLS and DASH manifests | 1080p30, HLS |
| `HtVdAasjOgU` | Age-restricted | LOGIN_REQUIRED "Sign in to confirm your age" | Same refusal |
| `XqZsoesa55w` | Made for kids | UNPLAYABLE "This video is not available" | Same refusal |
| `8jWaqCzucs8` | Not 16:9 | 3552×2160 (1.64:1), 2160p AV1 and VP9 | Same size |
| `L_LUpnjgPso` | Over 3 hours | 1080p25, 36 085 s | 1080p25 |
| `tR8ZtyhSDYw` | 360 | **7680×3840 AV1, projection `MESH`** (`RECTANGULAR` on low rungs) | 2160p, no projection |
| `Q7UwGaom0XA` | "Stereo 360" pick | 2160p25 AV1, projection `EQUIRECTANGULAR`, 16:9 frame, so probably mono | not run |
| `4SuahQ5YRhg` | VR180 | **7680×4096p60 AV1, projection `MESH`**, `vrConfig.partialSpherical: true` | 2160p60, no projection |
| `DVvpPhY-a5Y` | Solid colours | 1080p60 | not run |

- **URL solving.** Neither resolver needed any. Android VR gave direct URLs on every format: no `signatureCipher`, no `n` parameter. NewPipe solves internally and hands back finished URLs.
- **Projection.** Android VR names it on every format (`projectionType`), and an `xtags` field says `vproj=mesh`. It gives **no stereo layout**. That has to come from the file's own `st3d`/`sv3d` boxes in Phase 8. NewPipe gives no projection at all, as the architecture expected.
- **Bot check (R23).** No request in the run was refused with a bot check.
- **yt-dlp's warning,** that Android VR formats are all 403'd without a proof-of-origin token since Aug 2026, **did not reproduce.** Every Android VR URL downloaded.

### Download speed, 20 MB of the highest SDR video format

"x" is the download rate over the format's `bitrate` field, which is a peak, not an average.

| Video, format | Android VR, one request | Android VR, 2 MB chunks | NewPipe, 2 MB chunks |
| --- | --- | --- | --- |
| 1080p24 H.264, 4.5 Mbit/s | 6.6 Mbit/s, 1.5× | 27.0 Mbit/s, 6.0× | **89.2 Mbit/s, 19.9×** |
| 2160p60 VP9, 41.2 Mbit/s | 40.0 Mbit/s, 1.0× | 27.0 Mbit/s, **0.7×** | **85.3 Mbit/s, 2.1×** |
| VR180 4096p60 AV1, 31.0 Mbit/s | 31.1 Mbit/s, 1.0× | 26.6 Mbit/s, 0.9× | (2160p VP9: 65.2 Mbit/s, 2.5×) |
| 8K flat, highest SDR 2160p VP9, 26.6 Mbit/s | 40.0 Mbit/s, 1.5× | not run | not run |
| 360 3840p AV1, 26.6 Mbit/s | 33.1 Mbit/s, 1.2× | not run | not run |
| Not 16:9, 2160p VP9, 17.7 Mbit/s | 24.3 Mbit/s, 1.4× | not run | not run |
| 3 h+, 1080p H.264, 4.4 Mbit/s | 8.3 Mbit/s, 1.9× | not run | not run |

**Finding.** Android VR URLs are paced. A connection gets roughly 25 to 40 Mbit/s however it is fetched, around playback speed for 4K60 and 8K. NewPipe's URLs for the same format run at the line's full speed. The check asks for "well above playback speed". NewPipe passes it. Android VR does not at 2160p60 and above, which are the resolutions the project exists for.

This was measured on the PC's wired line. The headset on Wi-Fi is Phase 2's question.

### Test list changes this suggests

- The 1080p row becomes `9bZkp7q19f0`. `dQw4w9WgXcQ` is 2160p25.
- The 8K pick is 8K only in HDR, and the first version skips HDR. A flat 8K SDR video is still needed.
- The "stereo top-bottom 360" pick looks mono (a 16:9 equirectangular frame). A true top-bottom video is still needed.

### Not yet done in P1-6

- Taking the signed-in TV resolver far enough to see whether it opens the age-restricted and made-for-kids videos, and which solver it would need.
- Replacement picks for the 8K and stereo 360 rows.
