# Roadmap

Nine phases. Each one ends with something that runs, a list of checks the agent performs itself, and a short list only you can do in the headset.

## Order, and why

The two things that could sink the project are proved before any real UI is built:

1. Can a signed-in client get your feeds and playable 4K stream URLs? (Phase 1, on the PC, no headset.)
2. Can the Quest play those streams at 4K and above on a compositor layer without dropping frames? (Phase 2.)

If either fails, the plan changes while the cost is still small.

| Phase | Outcome | Size | Headset needed | Requirements |
| --- | --- | --- | --- | --- |
| 0 | Clean project, agent tooling, dark room with a floor | S | Briefly | ENV-1, ENV-2 |
| 1 | Sign-in, feeds and stream URLs working from a PC command line | M | No | ACC-1, groundwork for BRW and PLY |
| 2 | 4K+ video playing on the headset, thumbstick seeks 10 s | M | Yes | PLY-2, PLY-9 |
| 3 | App shell: sign-in screen, screen rig, panels, clock and battery, resize, drag, curved screen | M | Yes | SCR-1, SCR-2, SCR-3, STA-1, ACC-1, INP-1 |
| 4 | Browsing: home, side nav, channels, playlists, search | L | Yes | BRW-1 to BRW-4, EXT-1, LNG-1 |
| 5 | Watching: full screen, B menus, details, comments, suggestions, actions, live | L | Yes | PLY-1, PLY-3 to PLY-8, EXT-2, EXT-3 |
| 6 | Floor glow | M | Yes | ENV-3 |
| 7 | Hardening, polish, release build | M | Yes | All |
| 8 | VR180 and 360 (optional) | L | Yes | PLY-10 |

Sizes are relative: S is a sitting, M a few, L several. No dates, because YouTube's behaviour decides how long Phase 1 takes.

## How a phase runs

1. The agent works the tasks in order on a branch named for the phase.
2. For each task it runs the listed check and records the evidence (command output, log line, screenshot path) in `planning/STATUS.md`.
3. Spikes write their findings to `planning/spikes/`. If a finding overturns a default in `02-open-questions.md`, the agent stops and asks.
4. When all agent checks pass, you do the headset checklist.
5. The branch merges when your checklist passes.

---

## Phase 0 — Foundations

**Goal:** a clean base the agent can build, deploy and inspect on its own.

| Task | Work |
| --- | --- |
| P0-1 | Install Meta's agent tooling for Claude Code (`/plugin marketplace add meta-quest/agentic-tools`, `/plugin install meta-vr@meta-quest`). Confirm with `/mcp`. Confirm the headset is listed as a device. |
| P0-2 | Split the Gradle build into `:app`, `:youtube`, `:youtube-cli`. Re-check every version in `libs.versions.toml` against the current Spatial SDK samples. |
| P0-3 | Remove the IFrame path: `player.html`, `YouTubePlayerBridge`, `YouTubeWebViewSetup`, `youtube_screen.xml`. Replace `.clinerules` with one line pointing to `CLAUDE.md`. |
| P0-4 | Scene: void, floor plane, a placeholder Compose panel where the screen will be. Floor reference space, no locomotion. |
| P0-5 | Debug command receiver (debug builds only) with a `ping` command. Logging convention: one tag per subsystem under `QuestTube/`. |
| P0-6 | `.gitignore`: captured responses, tokens, local scratch. |
| P0-7 | Rewrite `README.md` and `SETUP.md` for the new shape. |

**Agent checks**

- `gradlew build` passes for all three modules.
- App installs and launches. A screenshot shows the floor and the placeholder.
- `ping` over `adb` produces its log line.

**You check in the headset**

- You are standing in a dark space with a floor, and a blank screen sits in front of you at a comfortable height.
- Looking around is smooth.

---

## Phase 1 — YouTube access spike

**Goal:** prove the whole YouTube layer from a PC command line. No headset, no UI.

Before starting, fill in `planning/test-videos.md` with one video of each kind: ordinary 1080p, 4K at 60 fps, 8K, a live stream, age-restricted, made for kids, non-16:9, longer than three hours, 360, VR180. The agent can find candidates by search; you confirm the list.

Use a secondary Google account for this phase.

| Task | Work | Check |
| --- | --- | --- |
| P1-1 | Device-code sign-in, token refresh, token stored outside the repo. CLI `signin`. | After approval, a second run needs no code. A forced refresh succeeds. |
| P1-2 | InnerTube transport and `ClientProfiles.kt`, values taken from current reference source. Every request asks YouTube for English. | A raw `browse` call returns HTTP 200 for each profile. Labels in the response are in English. |
| P1-3 | Feeds: home, subscriptions, history, Watch Later, liked, with paging. Playlists: the list of playlists you created and saved, and the videos in any one of them. | Each feed command prints at least 20 items with title, channel, duration and thumbnail URL. Page two differs from page one. A playlist created on the test account is listed, and its videos print in order. |
| P1-4 | Watch data: details, related videos, comments. | For the 1080p test video: title and channel match, at least 10 related items, at least 10 comments or a clear "comments off". |
| P1-5 | Channel page and search with suggestions. | A known channel lists its recent uploads. A fixed query returns results. |
| P1-6 | Stream resolvers. Run the Android VR resolver and the NewPipeExtractor resolver against the full test list. Record per video: highest resolution, codecs offered, projection metadata, whether the URLs need any solving, and whether 20 MB downloads at well above playback speed. Take the signed-in TV resolver only far enough to learn which videos need it and which solver would work. | Table of results in the spike report. |
| P1-7 | Live: resolve the live test video to a manifest. | The manifest downloads and lists variants. |
| P1-8 | Actions on the secondary account: like then remove, subscribe then unsubscribe, save then remove. Each is undone in the same run. | A read-back after each step shows the expected state. |
| P1-9 | History reporting. | After a simulated 30-second play, the video is first in `history`. |
| P1-10 | `doctor` command. Spike report in `planning/spikes/P1-youtube-access.md`. | `doctor` passes every line. |

**You do**

- Approve the sign-in code on your phone.
- Compare the `home` output with YouTube on your phone, signed in to the same account. Is it recognisably the same feed?

**Decisions closed:** D1 (resolver order, whether a solver is needed now), D2 (is the TV home feed good enough).

**If this phase fails:** see risks R1 to R3 and R5 for the fallbacks. Stop and discuss before going on.

---

## Phase 2 — Playback spike

**Goal:** prove 4K and higher on the headset, with seeking.

| Task | Work | Check |
| --- | --- | --- |
| P2-1 | Media3 into a direct-to-surface video panel. Play any public HTTP test stream first. | Picture in a screenshot. Log shows a hardware decoder. |
| P2-2 | Codec capability probe. | Log lists maximum size and frame rate for AV1, VP9 and H.264. |
| P2-3 | Resolver to format selection to DASH source. Play the test list at 1080p, 1440p, 2160p60 and 4320p. Then play each video with no level chosen. | Per video: decoded size equals the chosen format, dropped frames under 1% across 60 seconds. With no level chosen, each video starts at its highest decodable resolution. |
| P2-4 | Controller input system, right controller. Thumbstick left and right seek 10 s, one step per flick, repeat on hold. A is play/pause. Debug commands `play` and `seek`. | After `seek +10`, position is within half a second of the target. Ten rapid commands land 100 s on. |
| P2-5 | Aspect-fit quad for non-16:9 video. | Screenshot of the non-16:9 test video shows no bars and no cropping. |
| P2-6 | Per-session playback log line. Spike report in `planning/spikes/P2-playback.md`. | Report holds the results table. |

**You check in the headset**

- 4K is visibly sharper than 1080p with the screen at its default distance.
- Motion is smooth and sound is in sync.
- One sideways flick of the right thumbstick moves exactly 10 seconds. Holding repeats.
- The 8K video plays, or the report explains why not.

**Decision closed:** D3 (the highest resolution that plays cleanly, codec preference).

---

## Phase 3 — App shell and sign-in

**Goal:** the frame everything else hangs in.

| Task | Work |
| --- | --- |
| P3-1 | `AppState`, intents, reducer, `AppStore`, with unit tests for every transition in the state diagram. |
| P3-2 | Screen rig and `ScreenLayoutSystem`. The six panel entities with placeholder content, shown and hidden by state. |
| P3-3 | Sign-in screen showing the address and code. Encrypted token store. Sign-out. |
| P3-4 | Top panel: clock and battery, plus back, search, home and account buttons. |
| P3-5 | Theme: dark, large type, large targets, clear hover state under the pointer. |
| P3-6 | Screen distance on the thumbstick's forward and back axis: back brings the screen closer, forward sends it away. Smooth movement between limits. Saved between sessions. Reset in settings. |
| P3-7 | Browsing input, right controller only: B goes back. Lists scroll by thumbstick and by trigger-drag, following the default for D6. |
| P3-8 | Curved screen setting: both screen panels switch between the quad and cylinder shapes. Page state and playback position survive the switch. |
| P3-9 | Grab and drag: with the pointer on the screen, holding the grip trigger makes the screen follow the controller left, right, up and down. It keeps its distance and keeps facing you. A dead zone guards against accidental grabs. While grabbed, the thumbstick's forward and back axis moves it closer or farther. Saved between sessions and covered by the reset. Debug command `drag`. |

**Agent checks**

- Reducer tests pass.
- Screenshots of each state, driven by debug commands: signed out, browsing, watching with menus hidden, watching with menus visible.
- Battery in the screenshot matches `adb shell dumpsys battery`. Clock matches device time.
- Screen distance, position and the curved setting survive an app restart.
- After a `drag` debug command, a screenshot shows the screen moved with its side panels still attached and still facing the viewer.
- Screenshots with the curved setting on and off, for a page and for a playing video.

**You check in the headset**

- Signing in with the code on your phone works first time.
- Side panels sit beside the screen and face you. Nothing overlaps the picture's sides.
- Text is readable with the screen at its farthest.
- Pulling the stick back brings the screen closer and pushing it sends the screen away, at a speed that feels right. Say whether the nearest and farthest limits suit you.
- Scrolling a list and moving the screen do not get in each other's way.
- Holding grip on the screen and moving your hand drags it left, right, up and down. It keeps facing you and stays put when you let go.
- Resting your fingers on the grip during a video does not nudge the screen.
- Curved looks right, and text stays sharp out to the edges.
- Everything so far works with the left controller put down.

**Decision closed:** D6.

---

## Phase 4 — Browsing

**Goal:** BRW-1 to BRW-3 and EXT-1.

| Task | Work |
| --- | --- |
| P4-1 | Home grid: thumbnail, title, channel, views and age, duration badge, live badge. Loads more as you scroll. |
| P4-2 | Left navigation: Home, Subscriptions, Watch Later, History, Liked, Playlists. Current page highlighted. |
| P4-3 | Playlists: a list of the playlists you created and the ones you saved. A playlist page lists its videos. Channel page with header, uploads and the channel's playlists. |
| P4-4 | Search: search bar using the system keyboard, suggestions, results. |
| P4-5 | Loading, empty and error states. A refresh button. |
| P4-6 | Back stack that restores scroll position. |
| P4-7 | Account menu: sign out. Settings: curved screen, autoplay, reset screen position. |

**Agent checks**

- A screenshot of every page with real data.
- Scrolling home triggers a second page (log line).
- A fixed search query returns results.
- Frame rate holds while scrolling (frame-time log).

**You check in the headset**

- Is this your home feed? This is the final word on D2.
- Thumbnails are sharp and titles are readable.
- Scrolling with the thumbstick is comfortable.
- The keyboard appears for search, and its voice input works.
- Subscriptions, Watch Later and History show what you expect.
- Your own playlists are all there and open.

---

## Phase 5 — Watching

**Goal:** PLY-1, PLY-3 to PLY-8, EXT-2 and EXT-3.

| Task | Work |
| --- | --- |
| P5-1 | Selecting a video enters `Watching`. The picture replaces the page and starts playing at its highest resolution. Back returns to the page you left, following the default for D7. |
| P5-2 | B toggles the menus. Transport panel: seek bar you can point at and drag, previous, back 10, play/pause, forward 10, next, elapsed and total time. A brief seek readout when menus are hidden. |
| P5-3 | Left panel: title, counts, channel row that opens the channel page, expandable description, comments with paging. |
| P5-4 | Right panel: suggested videos with paging. Selecting one plays it. Autoplay toggle. A video started from a playlist is followed by the rest of that playlist, and next and previous step through it. |
| P5-5 | Settings popup: quality list built from the video's real formats with the highest selected, speed, curved screen. Changing quality keeps the position. |
| P5-6 | Like, dislike and remove. Subscribe and unsubscribe. Save to Watch Later. The UI updates at once and rolls back on failure. |
| P5-7 | Live streams: play, live badge, seek inside the DVR window, jump to live. |
| P5-8 | History reporting during playback. |
| P5-9 | Failure handling: a video that cannot play shows why and offers the next. A dropped connection retries. |

**Agent checks**

- A scripted walk-through by debug command, with a screenshot at each step: select, play, menus on, menus off, seek, open channel, back.
- After a like in the app, the CLI reads the like back. Then it is removed.
- After 30 seconds of play, the CLI shows the video at the top of history.
- The live test video plays for 60 seconds.
- A quality switch resumes within a second of where it was.

**You check in the headset**

- While a video plays there is nothing on screen but the picture.
- B brings up controls, the left panel, the right panel, the clock and the battery. B again clears all of it.
- The channel name takes the screen to that channel.
- Suggested videos are the kind YouTube would suggest you.
- Leaving a video is easy with one hand.
- The controls feel right. Note anything you reach for that is not there.

**Decision closed:** D7.

---

## Phase 6 — Floor glow

**Goal:** ENV-3.

| Task | Work |
| --- | --- |
| P6-1 | Tune the floor material so it catches light without mirroring. |
| P6-2 | Spike: colour source G1 against G2 at 1080p, 2160p and 4320p. Compare dropped frames and artefacts with the Phase 2 baseline. Report in `planning/spikes/P6-glow.md`. |
| P6-3 | Build the chosen source and the projection light. Smoothing. A setting for off, low and normal. |
| P6-4 | Glow from the page while browsing. |

**Agent checks**

- Screenshots during solid red, green and blue test content show the floor tinted to match.
- Dropped frames are no worse than the Phase 2 baseline.

**You check in the headset**

- It reads as a television in a dark room.
- It does not flicker on fast cuts and does not pull your eye off the picture.
- Pick the default intensity.

**Decision closed:** D4.

---

## Phase 7 — Hardening and polish

**Goal:** something you use every day without thinking about it.

| Task | Work |
| --- | --- |
| P7-1 | Match the display refresh rate to the video's frame rate. |
| P7-2 | Resolver chain health: remember the last working resolver, fall through on failure, show which one is in use on a diagnostics page that runs the same checks as `doctor`. |
| P7-3 | Performance pass with menus open and while scrolling. If UI work stalls rendering, move the panels to their own process. |
| P7-4 | Headset off mid-video pauses. Headset on resumes at the same place. |
| P7-5 | Release build: signed with a personal key, shrinker rules for serialization and NewPipeExtractor, debug features gone. |
| P7-6 | `README.md` section: what to do when YouTube breaks playback. |
| P7-7 | Sign the Premium account in. |

**Agent checks**

- A 30-minute playback soak with no errors in the log.
- The release build installs and passes the Phase 5 walk-through.

**You check**

- A week of normal use. Keep a list of annoyances; they become the next tasks.

---

## Phase 8 — VR180 and 360 (optional)

**Goal:** PLY-10.

| Task | Work |
| --- | --- |
| P8-1 | Read projection and stereo layout from the resolver. Badge immersive videos in lists. |
| P8-2 | 360 equirectangular, mono and top-bottom stereo. Immersive mode hides the screen, floor and glow. Controls float in front. B still toggles the menus. Back returns to the flat screen. |
| P8-3 | VR180 spike: parse the per-eye mesh, render it with the video as texture. If that is not feasible, measure how wrong the SDK's 180 shape looks and decide. Report in `planning/spikes/P8-vr180.md`. |
| P8-4 | Cubemap-layout 360, only if test videos turn out to need it. |

This phase leans on you more than any other. The agent cannot turn its head.

**Decision closed:** D5.

---

## Requirement coverage

| Requirement | Phase | Where in the design |
| --- | --- | --- |
| ENV-1 native app | 0 | Spatial SDK activity |
| ENV-2 dark void | 0 | Scene |
| ENV-3 floor glow | 6 | Architecture §9 |
| SCR-1 resizable screen, thumbstick forward and back | 3 | Screen rig, §6.4 |
| SCR-2 curved screen setting | 3 | §6.5 |
| SCR-3 grab and drag with grip | 3 | §6.4, P3-9 |
| BRW-1 home feed | 1, 4 | `YouTubeFeeds`, Screen UI |
| BRW-2 side navigation | 4 | Left panel |
| BRW-3 channel pages | 4 | `YouTubeFeeds.channel` |
| BRW-4 playlists, including your own | 1, 4, 5 | `YouTubeFeeds`, P4-3, P5-4 |
| PLY-1 full-screen playback | 5 | `Watching` state |
| PLY-2 thumbstick ±10 s | 2 | Controller input, §7 |
| PLY-3 no cards while playing | 5 | Menus hidden by default |
| PLY-4 B toggles menus | 5 | §7 |
| PLY-5 panels beside the screen | 3 | `ScreenLayoutSystem` |
| PLY-6 suggested videos | 1, 5 | Right panel |
| PLY-7 details and comments | 1, 5 | Left panel |
| PLY-8 channel name opens channel | 5 | Left panel |
| PLY-9 4K and higher, highest by default | 1, 2 | Resolver chain, §5 |
| PLY-10 VR180 and 360 | 8 | §10 |
| ACC-1 sign-in | 1, 3 | §4.3 |
| STA-1 battery and time | 3 | Top panel |
| INP-1 right controller only | 2, 3, 5 | §7 |
| LNG-1 English only | 1, 4 | P1-2 |
| EXT-1 search | 1, 4 | P4-4 |
| EXT-2 like, subscribe, save | 1, 5 | P5-6 |
| EXT-3 live streams | 1, 5 | P5-7 |

## Done means

The first version is done when every Must requirement and EXT-1 to EXT-3 pass their headset checks on the release build, signed in to the Premium account. That is the end of Phase 7.

## Backlog

Not planned, not forgotten: captions, resume from last position, your subscribed channels listed in the left panel, HDR, spatial audio, passthrough mode, hand tracking, posting comments, more than one account.
