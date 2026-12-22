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
| 1 | Sign-in, feeds and stream URLs working from a PC command line | L | No | ACC-1, groundwork for BRW and PLY |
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

The work is not tied to one coding tool (Q16). Any agent starts a session by reading `AGENTS.md` and `planning/STATUS.md`, and the work can change hands at any task boundary. `STATUS.md` is the whole handover, so nothing the next session needs may live only in a tool's memory or a chat.

Everything through Phase 7's agent checks runs on the test account. Where a headset checklist says "your" feed or "your" playlists before then, it means the test account's, compared with the same account on your phone.

---

## Phase 0 — Foundations

**Goal:** a clean base the agent can build, deploy and inspect on its own.

| Task | Work |
| --- | --- |
| P0-1 | Install the Meta VR CLI (`metavr`) and connect it to whichever coding agent is in use. Ask the owner before installing. `metavr init`, or `metavr mcp install <tool>`, registers its MCP server and skills with the common agents. `metavr mcp server` is the stdio server for any other MCP client. An agent with no MCP support runs the `metavr` commands directly. Take exact commands from the CLI's own help, since Meta's pages disagree on some of them (`06-research.md`). Confirm with `metavr doctor`, and confirm `metavr device list` shows the headset. |
| P0-2 | Split the Gradle build into `:app`, `:youtube`, `:youtube-cli`. The last two are plain Kotlin/JVM modules. Add the Compose and serialization compiler plugins. Re-check every version in `libs.versions.toml` against the current Spatial SDK samples. |
| P0-3 | Remove the IFrame path: `player.html`, `YouTubePlayerBridge`, `YouTubeWebViewSetup`, `youtube_screen.xml`. Remove the `IsdkGrabbable` and `IsdkPanelResize` components from the screen (Q9, Q15) and the hand-tracking entries from the manifest (Q6). |
| P0-4 | Scene: void, floor plane, a placeholder Compose panel where the screen will be. Floor reference space, no locomotion. |
| P0-5 | Debug command receiver (debug builds only) with a `ping` command. Logging convention: one tag per subsystem under `QuestTube/`. |
| P0-6 | `.gitignore`: captured responses (`captures/`), tokens, local scratch. A unit test in `:youtube` that fails if a committed fixture holds anything shaped like an OAuth token or an email address. |
| P0-7 | Rewrite `README.md` and `SETUP.md` for the new shape. No step in either may assume a particular coding tool. |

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

Use a secondary Google account for this phase: the test account. A brand-new account has an empty history, no playlists and a generic home page, so there is nothing to test against. Before the phase starts, use the account for ten minutes in a browser or on your phone: subscribe to five or more channels, watch a few videos, like two, save two to Watch Later, and make one playlist with three videos in it. Then give the agent the account's channel handle. It goes in the bench's local config and guards the write commands.

| Task | Work | Check |
| --- | --- | --- |
| P1-1 | Device-code sign-in, token refresh, token stored outside the repo in `.questtube/` under the home folder. CLI `signin`. The bench reads back which account signed in and compares it with the named test account. | After approval, a second run needs no code. A forced refresh succeeds. `signin` prints whether this is the test account. |
| P1-2 | InnerTube transport and `ClientProfiles.kt`, values taken from current reference source. Every request asks YouTube for English. | A raw `browse` call returns HTTP 200 for each profile. Labels in the response are in English. |
| P1-3 | Feeds: home, subscriptions, history, Watch Later, liked, with paging. Playlists: the list of playlists you created and saved, and the videos in any one of them. | Home and subscriptions each print at least 20 items with title, channel, duration and thumbnail URL, and page two differs from page one. History, Watch Later and liked print what the test account was seeded with. The seeded playlist is listed, and its videos print in order. |
| P1-4 | Watch data: details, related videos, comments. | For the 1080p test video: title and channel match, at least 10 related items, at least 10 comments or a clear "comments off". |
| P1-5 | Channel page and search with suggestions. | A known channel lists its recent uploads. A fixed query returns results. |
| P1-6 | Stream resolvers. Run the Android VR resolver and the NewPipeExtractor resolver against the full test list. Record per video: highest resolution, codecs offered, projection metadata, whether the URLs need any solving, whether 20 MB downloads at well above playback speed, and whether any request was refused with a bot check (R23). Take the signed-in TV resolver only far enough to learn which videos need it and which solver would work. | Table of results in the spike report. |
| P1-7 | Live: resolve the live test video to a manifest. | The manifest downloads and lists variants. |
| P1-8 | Actions on the test account: like then remove, subscribe then unsubscribe, save then remove. Each is undone in the same run. The write commands refuse any account but the named test account. | A read-back after each step shows the expected state. Signed in to no account, or with the test account's name changed in the config, each write command refuses and sends nothing. |
| P1-9 | History reporting, under the same guard. The history entry is the one test write that is not undone. It only ever lands on the test account. | After a simulated 30-second play, the video is first in `history`. |
| P1-10 | `doctor` command, read-only. `doctor --writes` adds the P1-8 and P1-9 round-trips. Spike report in `planning/spikes/P1-youtube-access.md`. | `doctor` and `doctor --writes` pass every line. |

**You do**

- Seed the test account and give its channel handle, as described above.
- Approve the sign-in code on your phone, choosing the test account.
- Compare the `home` output with YouTube on your phone, signed in to the test account. Is it recognisably the same feed?

**Decisions closed:** D1 (resolver order, whether a solver is needed now), D2 (is the TV home feed good enough).

**If this phase fails:** see risks R1 to R3 and R5 for the fallbacks. Stop and discuss before going on.

---

## Phase 2 — Playback spike

**Goal:** prove 4K and higher on the headset, with seeking.

| Task | Work | Check |
| --- | --- | --- |
| P2-1 | Media3 into a direct-to-surface video panel, with a `zIndex` that puts the layer behind UI panels. Play any public HTTP test stream first. | Picture in a screenshot. Log shows a hardware decoder. If the capture leaves the video layer out, say so in the spike report. From then on the playback log line is the evidence for the picture, and screenshots cover the UI. |
| P2-2 | Codec capability probe. | Log lists the hardware decoder for each of AV1, VP9 and H.264 and, for every format on the test list, whether that decoder accepts its exact size and frame rate. |
| P2-3 | Resolver to format selection to DASH source. Play the test list at 1080p, 1440p, 2160p60 and 4320p. Then play each video with no level chosen. | Per video: decoded size equals the chosen format, dropped frames under 1% across 60 seconds. With no level chosen, each video starts at its highest decodable resolution. |
| P2-4 | Controller input system, right controller. Thumbstick left and right seek 10 s, one step per flick, repeat on hold. A push counts for one axis only. The forward and back axis is recognised here so that it cannot leak into a seek, and it gets its job in Phase 3. A is play/pause. Debug commands `play` and `seek`. | After `seek +10`, position is within half a second of the target. Ten rapid commands land 100 s on. A unit test feeds the input logic a diagonal push and gets one axis. |
| P2-5 | Aspect-fit quad for non-16:9 video. | Screenshot of the non-16:9 test video shows no bars and no cropping. |
| P2-6 | Per-session playback log line. Spike report in `planning/spikes/P2-playback.md`. | Report holds the results table. |

**You check in the headset**

- 4K is visibly sharper than 1080p with the screen at its default distance.
- Motion is smooth and sound is in sync.
- One sideways flick of the right thumbstick moves exactly 10 seconds. Holding repeats.
- Hold the controller up between your eyes and the picture. The controller and its pointer are drawn in front of the video, not hidden behind it.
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
| P3-6 | Screen distance on the thumbstick's forward and back axis: back brings the screen closer, forward sends it away. Smooth movement between limits, at a fixed speed that eases in, because the stick is digital. Saved between sessions. Reset in settings. |
| P3-7 | Browsing input, right controller only: B goes back. Lists scroll by thumbstick and by trigger-drag, following the default for D6. First find out whether the SDK already scrolls a panel under the pointer when the stick moves, and how to turn that off. D6's rule needs the app to decide. |
| P3-8 | Curved screen setting: both screen panels switch between the quad and cylinder shapes. Page state and playback position survive the switch. |
| P3-9 | Grab and drag: with the pointer on the screen, holding the grip trigger makes the screen follow the controller left, right, up and down. It keeps its distance and keeps facing you. A dead zone guards against accidental grabs. While grabbed, the thumbstick's forward and back axis moves it closer or farther. Saved between sessions and covered by the reset. Debug command `drag`. |
| P3-10 | Debug command `doctor`: the bench's read-only checks, run inside the app on the headset, one log line each. |

**Agent checks**

- Reducer tests pass.
- `doctor` passes on the headset, signed in to the test account.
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

**Goal:** BRW-1 to BRW-4, EXT-1 and LNG-1.

| Task | Work |
| --- | --- |
| P4-1 | Home grid: thumbnail, title, channel, views and age, duration badge, live badge. Loads more as you scroll. Shorts shelves and non-video items are left out. |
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

- Home matches what the test account shows on your phone. The final word on D2 comes in Phase 7, on your own account.
- Thumbnails are sharp and titles are readable.
- Scrolling with the thumbstick is comfortable.
- The keyboard appears for search, and its voice input works.
- Subscriptions, Watch Later and History show what the test account holds.
- The test account's playlists are all there and open.

---

## Phase 5 — Watching

**Goal:** PLY-1, PLY-3 to PLY-8, EXT-2 and EXT-3.

| Task | Work |
| --- | --- |
| P5-1 | Selecting a video enters `Watching`. The picture replaces the page and starts playing at its highest resolution. Back returns to the page you left, following the default for D7. |
| P5-2 | B toggles the menus, acting on release. Transport panel: seek bar you can point at and drag, elapsed and total time. No buttons (owner, 17 Dec 2026: the controller does these). A brief seek readout when menus are hidden, and the bar stays up while paused. With the menus hidden, the trigger shows or hides the bar alone without pausing (owner, 17 Dec 2026). |
| P5-3 | Left panel: title, counts, channel row that opens the channel page, expandable description, comments with paging. |
| P5-4 | Right panel: suggested videos with paging. Selecting one plays it. Autoplay toggle. A video started from a playlist is followed by the rest of that playlist, and next and previous step through it. |
| P5-5 | Settings menu, drawn inside the transport panel and not as a Compose `Popup` or `Dialog`: quality list built from the video's real formats with the highest selected, speed, curved screen. Changing quality keeps the position. |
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
- Suggested videos are the kind YouTube shows beside the same video on your phone.
- Leaving a video is easy with one hand.
- The controls feel right. Note anything you reach for that is not there.

**Decision closed:** D7.

---

## Phase 6 — Floor glow

**Goal:** ENV-3.

| Task | Work |
| --- | --- |
| P6-1 | Tune the floor material so it catches light without mirroring. |
| P6-2 | Spike: colour source G1 against G2 at 1080p, 2160p and 4320p. G1's copy is decoded in software. Compare dropped frames and artefacts with the Phase 2 baseline. Report in `planning/spikes/P6-glow.md`. |
| P6-3 | The floor shader (section 9): the picture on the readable path (G2), the floor drawn with the hero lighting shader, the system that feeds it the screen's pose, size and texture. A setting for off, low and normal. Off draws the plain dark floor. Needs the Android NDK. *Done 18 Dec 2026 with two sliders (light pool, reflection) in the player menu instead of three steps, your request; 0 on both is the plain floor.* |
| P6-4 | Glow from the page while browsing, if the shader can read the Screen UI panel's texture. If it cannot, the plain dark floor. |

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
| P7-0 | Account switching (ACC-2, your request of 18 Dec 2026): several signed-in accounts, a button for each in Settings, add another account, sign-out falls back to a saved one. Check: switch both ways and see each account's Home feed and handle; sign one out and the other stays; a write on the main account is still refused. |
| P7-1 | Match the display refresh rate to the video's frame rate. *Done 18 Dec 2026: the lowest whole multiple among 72, 80, 90, 96, 100 and 120 Hz.* |
| P7-2 | Resolver chain health: remember the last working resolver, fall through on failure, show which one is in use on a diagnostics page that runs the same checks as the `doctor` debug command from P3-10. *Done 18 Dec 2026: a resolver that errs is moved to the back for 10 minutes only when a later one plays the same video; Settings → Help → Diagnostics.* |
| P7-3 | Performance pass with menus open and while scrolling. If UI work stalls rendering, move the panels to their own process. *Done 18 Dec 2026: no stalls from UI work; the only cost found is the page glow's mip chain while Home scrolls (STATUS).* |
| P7-4 | Headset off mid-video pauses. Headset on resumes at the same place. *Done 18 Dec 2026: `onHMDUnmounted` / `onHMDMounted`; a video you paused stays paused.* |
| P7-5 | Release build: signed with a personal key, shrinker rules for serialization and NewPipeExtractor, debug features gone. *Done 18 Dec 2026: R8 off (it broke the Spatial SDK); soak and your walk-through passed.* |
| P7-6 | `README.md` section: what to do when YouTube breaks playback. *Done 18 Dec 2026.* |
| P7-7 | You sign the Premium account in. This comes last, after the agent checks below. From here on the agent sends the app no command that writes to the account without asking. *Done 18 Dec 2026: the release build writes on your account; the debug build stays on the test account.* |

**Agent checks**

Run on the test account, before P7-7.

- A 30-minute playback soak with no errors in the log.
- The release build installs and passes the Phase 5 walk-through.

After P7-7, with your go-ahead: the diagnostics page passes on your account. It is read-only.

**You check**

- With your own account signed in: home, subscriptions, history, Watch Later and your playlists are yours. This is the final word on D2.
- A video that played on the test account plays the same on yours.
- A week of normal use. Keep a list of annoyances; they become the next tasks.

---

## Phase 8 — VR180 and 360 (optional)

**Goal:** PLY-10.

| Task | Work |
| --- | --- |
| P8-1 | Read projection and stereo layout from the resolver. Badge immersive videos in lists. *Done 18 Dec 2026: from the signed-in TV `player` answer, which history reporting reuses.* |
| P8-2 | 360 equirectangular, mono and top-bottom stereo. Immersive mode hides the screen, floor and glow. Controls float in front. B still toggles the menus. Back returns to the flat screen. *18 Dec 2026: 360 plays flat for the MVP, your choice; YouTube's 360 formats are cubemaps. The immersive mode described here is built for VR180 (P8-3).* |
| P8-3 | VR180 spike: parse the per-eye mesh, render it with the video as texture. If that is not feasible, measure how wrong the SDK's 180 shape looks and decide. Report in `planning/spikes/P8-vr180.md`. *Done 18 Dec 2026: the SDK's 180 shape draws YouTube's VR180 formats correctly; now the default for VR180.* |
| P8-4 | Cubemap-layout 360, only if test videos turn out to need it. *They do; deferred past the MVP, your choice of 18 Dec 2026.* |

This phase leans on you more than any other. The agent cannot turn its head.

**Decision closed:** D5.

---

## Phase 9 — Environments, step 1 (backdrops)

**Goal:** ENV-4. Approved 19 Dec 2026 from `07-environments.md`, which holds the design and the reasons. Built on the branch `environments`, debug build only.

| Task | Work | Check |
| --- | --- | --- |
| P9-0 | Spike, debug build, report in `planning/spikes/P9-environments.md`: a sky behind the flat and curved screen; 4096×2048 against 8192×4096; frame cost; our own sky shader; the floor against a backdrop. *Done 19 Dec 2026. At 120 Hz the sky costs about 8 points of GPU use with no menus and nothing at the peak (Up next scrolling).* | The report answers each point with numbers or screenshots. Stop and ask if drawing order or frame cost fails. |
| P9-1 | Framework: catalogue, controller, system, the two settings, debug commands. *Done 19 Dec 2026.* | Unit tests on the catalogue. With `env void`, nothing extra is drawn. |
| P9-2 | Assets: the recipe, an asset list with source and licence, and the starting set. *19 Dec 2026: Stars and three skies, all kept (D11). Stars' stars were then redrawn as points of light at the owner's word; that waits for a look on the headset.* | A headset screenshot of each. APK size before and after. |
| P9-3 | Picker: an icon in the top bar before the cog (D10, your word) and an Environment card in Settings. *Done 19 Dec 2026.* | Layout tests. Screenshots. Twenty switches in a row: no crash, memory steady. |
| P9-4 | Behaviour: fade on switch, dim while playing, hidden in VR180, front behind a recentred screen, remembered across a restart. *Done 19 Dec 2026. Soak: 108,944 frames, 0 dropped, as the void.* | Driven by debug commands, each seen in the log or a screenshot. A 30-minute soak on a backdrop: 0 dropped frames, as the void. |
| P9-5 | Version raised by one. `STATUS.md` and the planning files updated. *Done 19 Dec 2026: version 2.* | The debug build installs and starts. The release build is yours to ask for. |

**You check in the headset**

- The picture still looks as good as it does in the void. Contrast, glow and reflection.
- Each backdrop: sharp enough, horizon level, no shimmer or banding. Which ones stay (D11).
- Where the floor meets the sky: no visible line.
- The dim level while a video plays. Pick the default.
- The switch: is the fade through black comfortable? Is one press per environment on the top bar the right control?
- Lying down, with the floor raised and tilted.
- Leaning and looking around for a minute: any discomfort?

Steps 2 to 4 (your room, places, rooms) are in `07-environments.md` and are not planned.

---

## Phase 10 — Local network media (DLNA)

**Goal:** find media servers on the home network, browse their folders, play their video files. Video only. The design and the reasons are in `08-dlna.md`. The owner approved the proposal and the spike on 21 Dec 2026, and the feature the same day (D14 to D17: "Logged in. D14-17 Go with your best decision. No need for DTS/TrueHD at this time nor a JellyfinAPI, just browsing sources and playing files from them."). **P10-1 to P10-7 are done; the evidence is in `STATUS.md`, 21 Dec 2026. Version 6.** Branch `dlna`.

| Task | Work | Check |
| --- | --- | --- |
| P10-0 | Spike, report in `planning/spikes/P10-dlna.md`: the `:dlna` module (search, description, browse), bench commands, and in the debug build the permission, the network rule and `lan` debug commands; which codecs the headset decodes; a few files played. *Done 21 Dec 2026. The headset found two servers and played six files with working seeks. The owner's Jellyfin has no DLNA plugin loaded and could not be browsed.* | Discovery and browsing work on the PC and the headset. H.264 files play with no dropped frames and seek. YouTube playback unchanged. The report lists what cannot play. |
| P10-1 | State: `Page.Network`, `Page.NetworkFolder`, and `Watching` holding either a YouTube video or a LAN file. `:dlna` and the manifest entries move from the debug build to all builds. *Done 21 Dec 2026: the app's count of requests to YouTube did not move across six file sessions on the headset.* | Reducer tests on the PC. Every existing `:app` test still passes. With a LAN file in `Watching`, no request goes to YouTube (seen in the log). |
| P10-2 | The Network page: a left-menu row, servers found, Scan again, Add by address, servers remembered between runs. *Done 21 Dec 2026.* | Layout tests. On the headset: the page lists the servers the spike found; a remembered server that is off shows greyed. A scan sends three messages and stops. |
| P10-3 | Folder pages: folder and video tiles on the existing grid and pager, tiles that look right without a thumbnail, Back through the folders. *Done 21 Dec 2026: a 3,240-entry folder loaded in 65 pages at about 100 ms each.* | Layout tests. On the headset: a folder of several thousand entries pages without a stall; Back returns to the same scroll position. |
| P10-4 | Playing: plain http with no YouTube headers; the picture's shape read before the surface is attached (R42); display rate matched; none of the YouTube paths (details, comments, history, 403 recovery). *Done 21 Dec 2026. Added: the frame rate is measured for files that state none (Matroska), and a file's server gets 4 s to connect.* | One session line per file. The spike's file kinds play again with 0 dropped frames at 4K and below. A file that is not 16:9, from a server that gives no resolution, starts on the curved screen with no surface rebuild in the log. |
| P10-5 | Side panels while watching: the file's details on the left, the folder's other videos on the right as the queue (Next, Previous, Autoplay). *Done 21 Dec 2026.* | Layout tests. `skip 1` and `skip -1` move through the folder. |
| P10-6 | Failures: "This file can't play here" with the reason (picture codec, sound codec, server not answering). *Done 21 Dec 2026. Sound alone not decodable stops once and offers "Play without sound".* | A file with no decodable video, one with no decodable sound, and a server switched off each give their own message; none crashes or hangs on the spinner. |
| P10-7 | Version raised by one. Requirements, architecture, `AGENTS.md` opening line and `STATUS.md` updated. *Done 21 Dec 2026: version 6.* | The debug build installs and starts. The release build is yours to ask for. |

**You check in the headset**

- Sound: present, in sync, and coming from the right place. The agent cannot hear.
- A film of yours with Dolby sound (AC-3 or E-AC-3), and one with DTS or TrueHD if you have any: what happens (D15).
- A 4K HDR film: does it look washed out (R39)?
- A wide film (2.39:1) on the curved screen: the shape, and the start.
- The Network page and folder tiles: readable from your seat, sensible without pictures.
- Typing a server's address with the headset's keyboard.
- Posters, on a server that sends them.
- Jellyfin, once its DLNA plugin is on (R44).
- Your Jellyfin, once its DLNA plugin is on: found by the scan, or only by address?

Subtitles, resume positions, 3D and VR180 files, Network without a YouTube sign-in, and a Jellyfin-API source are in `08-dlna.md` section 6 and are not planned.

---

## Requirement coverage

| Requirement | Phase | Where in the design |
| --- | --- | --- |
| ENV-1 native app | 0 | Spatial SDK activity |
| ENV-2 dark void by default | 0, 9 | Scene, §6.1 |
| ENV-3 floor glow | 6 | Architecture §9 |
| ENV-4 choose and switch surroundings | 9 | §6.1, `07-environments.md` |
| SCR-1 resizable screen, thumbstick forward and back | 3 | Screen rig, §6.4 |
| SCR-2 curved screen setting | 3 | §6.5 |
| SCR-3 grab and drag with grip | 3 | §6.4, P3-9 |
| BRW-1 home feed | 1, 4, 7 | `YouTubeFeeds`, Screen UI. Judged on your own account in Phase 7. |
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
