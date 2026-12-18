# QuestTube: summary report

18 December 2026. Branch `phase-7`, not yet merged to `main`.

QuestTube is a native Meta Quest 3 app for watching YouTube on one person's headset. You sit in a dark room in front of a large screen, signed in to your own YouTube account. A soft glow from the picture falls on the floor. While a video plays, nothing else is on screen.

It is built in Kotlin on the Meta Spatial SDK 0.15.0, with Media3 ExoPlayer for playback. A YouTube client of our own talks to YouTube's internal API (InnerTube).

---

## Where it stands

| Phase | What it delivered | State |
| --- | --- | --- |
| 0. Foundations | The room: a dark void, a floor, and a screen at a comfortable height | Closed 17 Dec |
| 1. YouTube access | Sign-in, feeds, search, stream lookup, and a PC test bench | Closed 17 Dec |
| 2. Playback | Video decoded on the headset, up to 2160p60 | Closed 17 Dec |
| 3. App shell and sign-in | TV-style code sign-in, top bar, side navigation, settings | Closed 17 Dec |
| 4. Browsing | Home, Subscriptions, Watch Later, History, Liked, Playlists, channels, search | Closed 17 Dec |
| 5. Watching | Full-screen playback, controls, details and comments, Up next, likes, live | Closed 17 Dec |
| 6. Floor glow | The floor lit and reflecting from the screen | Closed 18 Dec |
| 7. Hardening | Accounts, refresh rate, diagnostics, performance, headset off, release build | P7-0 to P7-4 done. P7-5 built and installed, walk-through paused. P7-6 and P7-7 not started |
| 8. VR180 and 360 | Optional | Not started |

All of Phases 0 to 6 were closed after your headset checks.

---

## What it does

### The room and the screen
- A dark void with a floor. Passthrough is off.
- **Floor glow (ENV-3):** the floor picks up a soft pool of light in the picture's colours and a faint reflection of the screen. It uses a custom floor shader built from Meta's MIT-licensed "hero lighting" shader. It works while browsing too: the page glows.
  - Two sliders in the player's settings menu set the glow and the reflection, and you see the change live.
  - The floor's edges fade into the dark, so there is no visible platform.
- **The screen (SCR-1 to SCR-3):**
  - Pull the stick back to bring the screen closer and larger; push forward to send it away.
  - Hold grip on the screen to drag it around you.
  - A curved screen is an option in Settings.
  - Size and position are remembered.
- **Refresh rate:** while a video plays, the display runs at a whole multiple of its frame rate:
  - 24 fps → 72 Hz
  - 25 and 50 fps → 100 Hz
  - 30 fps → 90 Hz
  - 60 fps → 120 Hz

  Browsing runs at 90 Hz.

### YouTube
- **Sign-in (ACC-1):** a code you approve at google.com/device. Nothing is typed in the headset.
- **Several accounts (ACC-2):** Settings has a "Switch to …" button for each saved account, plus "Add another account". Switching is instant and sends nothing to Google.
- **Browsing (BRW-1 to BRW-4):**
  - Your home feed, Subscriptions, Watch Later, History, Liked and Playlists, from a side navigation.
  - Channel pages.
  - Search with suggestions (EXT-1).
  - Lists scroll with the stick while the pointer is on them.
- **Watching (PLY-1 to PLY-9):**
  - A video plays full screen at the highest resolution available, 2160p included, with AV1, VP9 and H.264 all decoded in hardware.
  - B brings up the controls with the details panel on the left and Up next on the right, each with a clock and battery level. B again clears everything.
  - The stick seeks 10 s at a time, and the progress bar can be dragged.
  - The player's settings menu has quality, speed, curved screen and the floor sliders.
  - Selecting the channel name opens the channel.
  - Autoplay, and next and previous within a playlist.
- **Writes (EXT-2):** like and dislike, subscribe, Save to Watch Later. The UI updates at once and rolls back if YouTube refuses.
- **Live streams (EXT-3):** a live badge, seeking within the DVR window, and a jump back to live.
- **History reporting:** watching a video adds it to your YouTube history.
- **Headset off:** taking the headset off pauses the video, and putting it back on resumes it. A video you paused yourself stays paused.
- **Diagnostics:** Settings → Help → "Diagnostics: is YouTube working?". It shows which stream source supplied the last video, and runs every read-only check once.
- **Controls (INP-1):** everything works with the right controller alone.

---

## How it is built

| Module | What it is |
| --- | --- |
| `:app` | The Quest app: scene, panels, input, playback. It never builds an InnerTube request itself. |
| `:youtube` | Pure Kotlin YouTube client: sign-in, feeds, actions, stream lookup. No Android code. |
| `:youtube-cli` | PC test bench. Every `:youtube` capability has a command; `doctor` runs all the read-only checks. |

The main design points:
- **One state machine** drives the app: signed out, browsing, watching. Controller input, the panels and the debug commands all feed the same reducer.
- **Two stream sources, in order:** NewPipeExtractor first, then YouTube's Android VR client. A source that fails is moved to the back for 10 minutes, but only when the other one plays the same video. A bot check pauses that source.
- **The video panel is a compositor layer.** Decoded frames go straight to the surface, behind the UI panels.
- **Tokens stay out of the repo.** They are encrypted with an Android Keystore key on the headset, and kept under `.questtube` in your home folder on the PC.
- **A guard on writes:** until P7-7, the app sends likes, subscribes, saves and history reports only on the named test account. It refuses them before sending on any other account.

---

## Evidence

- **179 unit tests**: the reducer, account shelf, display rate, resolver chain, feed parsing and more. All pass.
- **Doctor checks:** all 17 lines pass on the test account, run from the diagnostics page on the headset.
- **Playback:**
  - 0 dropped frames at 1080p and at 2160p60, both checked twice.
  - 2160p60 held 120 Hz with the menus open and while scrolling: 7,599 frames, 0 dropped.
- **Performance (P7-3):**
  - Frame time is about 4 to 5 ms, against a budget of 8.3 to 11.1 ms.
  - Scrolling Home reuses about 0.2% of frames, one at a time. The cost is the floor glow rebuilding its blurred copy of the page, measured with a test build that turned it off.
  - These numbers were taken with the cable in.
- **Release build:**
  - Signed with your own key.
  - Installs beside the debug build, which is now a separate app, "QuestTube debug".
  - The SDK's debug tools are left out of it.
- Each task's evidence is in `planning/STATUS.md`.

---

## Known limits and open items

1. **R29: YouTube sometimes refuses a stream about a minute in.** It is caused by fast forward seeks in a video's first minute.
   - **Reduced:** the app now fetches streams the way NewPipe's own player does, in requests of 10 MiB or less. 6 of 8 test runs then played on, against 7 of 10 failing before.
   - **When it happens:** the screen shows a countdown ("Resuming at 1:12 in 23 s"), and you can still move the resume point. Sometimes YouTube keeps refusing that video on the headset for a few minutes, and the app ends on "Couldn't continue this video." with Try again and Play next.
   - **An untried idea:** switch to another format of the same video instead of giving up.
2. **Your main account cannot write yet.** It is saved in the release app. Likes, subscribes, saves and history reports are refused on it until P7-7 lifts the test-account guard.
3. **The Android VR stream source is weak.** yt-dlp reports that YouTube has refused these streams since August 2026, which matches the 403s we saw at about a minute. NewPipe carries almost all playback.
4. **R8 shrinking is off.** The Spatial SDK crashed under it, and none of Meta's own samples use it. The release APK is 92 MB, mostly the SDK's native libraries.
5. **Not done in Phase 7:**
   - The release walk-through (P7-5's check).
   - The README section "When YouTube breaks playback" (P7-6). The README still describes Phase 0.
   - Signing in the Premium account with writes allowed (P7-7).
   - The 30-minute soak test.
6. **Polish list:**
   - The search box's height.
   - History tiles show no age.
7. **Phase 8** (VR180 and 360) is not started.

---

## Using it

- **Two apps on the headset:**
  - **QuestTube** is the release build, for everyday use.
  - **QuestTube debug** is for testing on the test account; it takes debug commands.
- **Back up** `release.jks` and `signing.properties` from `.questtube` in your home folder. Without them, an update means uninstalling the app and signing in again.
- **Build and install:** `gradlew.bat :app:assembleRelease`, then install `app\build\outputs\apk\release\app-release.apk`. `SETUP.md` covers both builds.
- **If playback breaks:**
  - Open Diagnostics on the headset, or run `gradlew :youtube-cli:run --args="doctor"` on the PC.
  - The stream lookup depends on NewPipeExtractor, pinned at v0.27.1. When YouTube changes, a newer release is usually the fix.

## Where things are

| What | Where |
| --- | --- |
| The plan, decisions and risks | `planning/` |
| Each task's evidence, and what is waiting on you | `planning/STATUS.md` |
| Rules for anyone changing the code | `AGENTS.md` |
| First-run setup, build and install | `SETUP.md` |
