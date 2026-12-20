# Spike P9: a sky behind the screen

The Phase 9 spike report (P9-0): can a backdrop be drawn around the floor and behind the screen with Spatial SDK 0.15.0, and what does it cost? The plan is `planning/07-environments.md`.

## Summary (19 Dec 2026)

- **Yes.** A large dome with our own shader draws behind the video (flat and curved screen), behind the UI page and behind the floor. Nothing in front of it changed.
- **A 4096×2048 picture is the size to ship.** It decodes in 68 to 101 ms off the main thread and goes to the GPU in 33 to 38 ms on it. An 8192×4096 picture takes 252 ms on the main thread, which is a visible hitch, and 171 MiB more GPU memory.
- **The cost in frame time depends on how much sky is in view.** At 120 Hz with a 4K60 video and no menus, looking up so the sky fills most of the view, Stars costs about 8 points of GPU use over the dark room (62% to 70%). With the menus up it costs 1 to 2 points, and while Up next scrolls, the heaviest case, nothing measurable (77 to 80% either way). The display held 120 frames a second throughout and the video dropped no frames.
- **An earlier figure of 1.5 points was too kind.** It was taken at 90 Hz with the headset looking mostly at the floor.
- **VR180 hides the sky**, and it comes back afterwards.
- **Measured on the charger**, not on battery, as the P7-3 baseline was. The cable stayed in. Plugged-in clocks can run higher than in normal use, so the absolute figures may flatter; the void-against-sky differences were taken minutes apart in the same state.

## Setup

- Debug build on the Quest 3, on the desk (not worn), on its charger: AC powered, battery 74 to 75%.
- Video: the bench's direct playback (`play <id> 2160`), which needs no sign-in. 4K60 VP9. Direct playback does not move the display to 120 Hz, so every frame figure here is at **90 Hz**. The P7-3 baseline was at 120 Hz: 63% GPU with no menus, 80% scrolling Up next.
- Frame figures from the `VrApi` log line, one a second, averaged over a window. The raw lines are in the git-ignored `captures/perf-p9-0/`.
- Pictures: a test grid with FRONT, RIGHT, LEFT, BACK and UP written on it (debug build only), an 8192×4096 version of it, and the Stars backdrop.
- The owner's debug app has the floor raised 0.60 m and tilted 20° (the lying-down setup). It was left that way.

## Results, by the plan's points

### (a) Does everything still draw in front of it?

| What | Result | Evidence |
| --- | --- | --- |
| UI page (sign-in page) over the sky | Draws in front, edges clean | Seen in screenshots, not kept: they show a sign-in code |
| Video on the curved screen | Draws in front | `img/P9-test-grid-video.jpg`, `img/P9-stars-video-dimmed.jpg` |
| Video on the flat screen | Draws in front | `img/P9-test-grid-video-flat.jpg` |
| The floor | Draws in front of the sky | Same images |
| Menus, top bar and Settings over a sky | Draw in front | `img/P9-menus-over-stars.jpg`, `img/P9-settings-top-bar.jpg` |
| VR180 hides the sky | Yes. `env` reports `hidden true` while it plays and `hidden false`, brightness 1.0, after leaving. The corner of the view outside the half sphere is black, with no stars. | `img/P9-vr180-no-sky.jpg` |

### (b) 4096×2048 against 8192×4096

| Picture | Decode (off the main thread) | Upload (main thread) | GPU memory |
| --- | --- | --- | --- |
| 4096×2048 | 68 to 101 ms | 33 to 38 ms | about 32 MiB |
| 8192×4096 | 160 ms | 252 ms | +171 MiB over the void |

- The GPU use per frame was the same for the 8K picture as for the 4K one. The difference is memory and the hitch on loading.
- No dropped video frames were seen in the playback log while a 4K picture loaded during 4K60 playback.

### (c) Frame cost

**At 120 Hz**, the test account signed in, the 4K60 test video on the normal watch path (VP9 3840×2160, hardware), on the charger at 72%. Twenty-second windows, the dark room and Stars in turn within one playback. The headset lay looking up and left of the screen, so the sky filled most of the view: close to the worst case. Sky at the owner's 50% while playing.

| Step | Dark room | Stars | P7-3 baseline (dark room) |
| --- | --- | --- | --- |
| No menus | 59.0, 62.7, 64.4, 59.7% | 73.7, 65.9, 70.5, 69.1% | 63% |
| Menus up | 68.4, 68.0% | 70.5, 69.1% | 65% |
| Up next scrolling | 78.6, 77.0% | 80.2, 76.5% | 80% |
| App frame time, no menus | 3.7 to 3.9 ms | 4.1 to 4.6 ms | |

- Display rate 120 of 120 in every window (one reading of 119 in each of two dark-room windows).
- Stale frames over all windows: dark room 23 in 8 windows (18 of them in one), Stars 3 in 8. The sky adds none.
- The video: 25,826 frames rendered, 0 dropped, 0 stalls over those 430 s.
- GPU clock 492 to 640 MHz, well under its ceiling. Use is a share of the current clock, so a window where the clock stepped down reads higher. That is part of the spread.
- **Reading:** the sky's cost is fill: about 8 points when it fills the view, less as panels cover it, nothing where the load peaks. The peak is where frames would drop, and it did not move. Not a failure of the plan's stop-and-ask point. If it ever matters: do not draw the sky when "Sky while a video plays" is Off (it is drawn black today), or hide it while a video plays.

**At 90 Hz**, signed out, the bench's direct playback, earlier the same day. The headset then looked down and right of the screen, mostly at the floor, so these understate the cost. They do show what the two changes to the shader bought. GPU use as `VrApi` reports it.

| Version | Void | Stars | Difference |
| --- | --- | --- | --- |
| First: whole sphere, picture coordinates worked out per pixel. Paused | 26.7 to 29.6% | 32.4 to 35.0% | about +5 to 6 points |
| First. Playing | 59.2% | 61.9% | about +3 points |
| Final: dome from 12° under the horizon, coordinates on the vertices. Paused | 29.8 to 30.5% | 30.5 to 31.9% | about +1.5 points; app frame time +0.2 ms |
| Final. Playing | 57.0 to 58.8% | 57.2% | within noise |

- Stale frames were few and appeared in void and sky windows alike.

### (d) Our own shader

- `SceneMaterial.custom("questtube_sky", …)` with one texture and two vec4 values works. The brightness value dims the sky, and the picture is changed without rebuilding the entity or the mesh.
- Twenty environment changes in a row (ten loads of Stars): no crash. GPU memory flat at 275.6 MB, process memory flat at about 871.7 MB after the first cycle.
- The saved environment comes back after the app restarts.

### (e) The floor against a backdrop

- The sky fades to black toward the horizon, so the floor's own fade to black meets it with no line in the screenshots. The floor shader is unchanged.
- The sky tilts with the floor (issue #19's height and tilt), so the horizon stays on the floor's edge when lying down.
- Fading the floor to transparent (for step 3, "Places") was **not tried**. Step 3 is not in scope.

### (f) Passthrough

Skipped. D13 is not decided.

## Findings worth keeping

These are facts about Spatial SDK 0.15.0 found by trying, not from the docs.

1. **`setStereoMode` on a custom material crashes at start** unless the shader declares a `stereoParams` uniform (`SceneMaterialSetStereoParams: setConstant(stereoParams) failed`, a native assert). Do not call it.
2. **Mesh vertices are in the app's axes** (+Z in front, +X to the right). The renderer flips Z on the way to the shader. A dome built with the picture's centre at +Z and its right half toward +X shows FRONT over the screen, unmirrored.
3. **Colours pass through unchanged.** A patch of sRGB (20, 24, 34) in the picture reads (20, 24, 35) in the screenshot. The shader needs no gamma step.
4. **Values that do not change can be stale on the GPU** after a new texture goes in: the test grid drew with the previous picture's horizon fade. Each vec4 now carries an unread fourth number that flips every frame, so the values are always sent again.
5. **`SceneTexture.destroy()` does not give the memory back** until another texture is made. Two 8K textures were held at once (565 MB). The sky now makes one texture and refills it with `texture.update(buffer, width, height, rowBytes)`.
6. **Working out the picture's coordinates per pixel is expensive** (`atan`, `acos` over the whole view). On the vertices, with 64 by 32 segments, there is no visible bend in the test grid's lines.

## Later the same day: stars as points of light

The owner asked for a higher quality starfield. The stars you can pick out were taken out of the picture and are drawn by the app as points (`StarPoints.kt`, shader `questtube_stars`, added light). This is **not part of the spike's measurements and has not been seen on the headset**: it was in a dark room and could not find its position. What is owed there: that added light draws over the dome and behind the screen and floor, that colour and size reach the shader as packed, the turn direction, and the frame cost of 30,514 small squares. The debug Test grid carries 26 test stars on its grid crossings for that check.

## Not checked, and why

The debug app was signed in at its second launch of the session (15:55, Home feed on screen) and signed out at its third (about 15:57): "Sign in to YouTube" with a device code, `accounts` reporting none saved. The agent sent no sign-out command. The log line that would say why was lost: a helper script of the agent's cleared the log before each command. The app deletes its saved sign-in only on a sign-out or when Google refuses the saved token at launch. Which of those happened is not known.

The owner signed the debug app back in on the test account later the same day, and the checks that had waited on it were run: the top bar and Settings over a sky, VR180, the frame cost at 120 Hz, and the soak (in `STATUS.md`).

Still not checked: battery figures (the cable stayed in), and the three Poly Haven skies' frame cost one by one (all four pictures are the same size and go through the same shader; only Stars was measured).

## Requests sent to YouTube

Signed out: five anonymous video lookups for the bench's direct playback (a 1080p video twice, a 4K60 video twice, the VR180 test video once), and a device-code request to Google at each launch of the signed-out app. One 4K60 playback stopped by itself after about a minute; it was not retried.

Signed in to the test account: the VR180 test video (23 s) and the 4K60 test video (once, to its end) through the normal watch path, which also loads details, comments and Up next, and reports the watch to the test account's history as every watch in the debug build does. Scrolling Up next loaded more of it. No like, subscribe or save.
