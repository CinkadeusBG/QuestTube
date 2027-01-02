# Status

Kept up to date by the coding agent. Newest entry first. One entry per finished task: what was done, and the evidence for its check.

## Now

- **Issue #60, UX timeout (your GitHub issue, 1 Jan 2027: "If the progress bar and top-nav were opened via trigger, have them timeout if no activity for 8 seconds.").** Your word on the debug build, 1 Jan 2027: "worked perfect. push and PR it. Deploy release to headset." Branch `issue-60-ux-timeout`, from `blend-mode-rim-fade` after pull request #59 (merged). **This is version 15** (`appVersion` in `app/build.gradle.kts`). Committed (`3baa274`), pushed, pull request #61 (https://github.com/CinkadeusBG/QuestTube/pull/61); merging is yours. With the menus hidden, the trigger still shows the progress bar, and the top nav when that setting is on. Those bars now hide after 8 seconds with no click and no hover on them. A hover or a click restarts the wait. Pause still shows the bar on its own. B-opened menus stay until B hides them.
  - **Checked on the PC:** `gradlew :app:testDebugUnitTest :app:assembleDebug`: BUILD SUCCESSFUL; 420 app tests, 0 failed (was 414: `TransportIdleTest` 6). The debug APK reads versionCode 15, versionName "15". `:app:assembleRelease` succeeded; the release APK reads versionCode 15, versionName "15".
  - **Debug build version 15 installed on the headset** at your word ("install on debug"): `com.questtube.debug` reads versionCode 15, versionName "15", updated 1 Jan 2027 17:59:10 (was 13). Installed over the top, so the test-account sign-in and settings stay.
  - **Checked on the headset, debug build, test video `DVvpPhY-a5Y`, menus hidden, "Show top nav with progress bar" on:** trigger pinned the bars (`bar pinned true`, idle counting down); screenshot showed the progress bar and the top nav. Left alone, both hid at 8 s (`trigger bars hidden: left alone 8 s`; `bar pinned false`; screenshot: picture only). Pause kept the bar up past 8 s (`alone true`, not pinned). B-opened menus stayed after 8 s (`Watching(…, menus visible)`; screenshot: Up next and the bar still up). Session: 1920x1080, 3120 frames, 0 dropped. Left on Home. Your word on the headset: "worked perfect."
  - **Release build version 15 installed on the headset** at your word: `com.questtube` reads versionCode 15, versionName "15", updated 1 Jan 2027 18:07:53 (was 14). Installed over the top, so your sign-in and settings stay; the agent did not open it. The debug app stayed in front.
- **Blend Mode fades only the rim (version 14).** Your word on the headset, 1 Jan 2027: "works, push and PR it. deploy the release build." Branch `blend-mode-rim-fade`, from `main` after pull request #58 (merged). **This is version 14** (`appVersion` in `app/build.gradle.kts`). Committed (`dee800d`), pushed, pull request #59 (https://github.com/CinkadeusBG/QuestTube/pull/59) merged 1 Jan 2027. A compositor layer cannot run a pixel shader, so On draws the video as a mesh with the panel shader `questtube_blend`. The fade width is `emissiveFactor.x` on that material. Off, the sharp layer stays, and the app does not set that layer translucent. Turning the switch rebuilds the panel and seeks to the current position so the new surface draws. Checked on the headset in the debug build, test video `DVvpPhY-a5Y`: Off is a hard-edged rectangle; On at 100% keeps the interior solid and fades only the rim; On and Off during playback both bring the picture back. `:app:assembleDebug :app:assembleRelease :app:testDebugUnitTest`: BUILD SUCCESSFUL; 414 app tests, 0 failed. The debug and release APKs read versionCode 14, versionName "14", and hold `questtube_blend.frag.spv` and `questtube_blend.vert.spv`. **Release build version 14 installed on the headset** at your word: `com.questtube` reads versionCode 14, versionName "14", updated 1 Jan 2027 17:26:01 (was 13). Installed over the top, so your sign-in and settings stay; the agent did not open it.
- **Blend Mode was punching holes through the whole picture** (1 Jan 2027, your word on the headset: "its not right. Only the edges should blend."). Headset screenshot: stars showed through black squares across the video. Cause: Blend Mode turned on ALPHA_BLEND and the SDK feather shader, which follow the video texture's alpha; that channel is not a solid mask. The shader now writes alpha from the rim fade only, and feathering is off. `:app:assembleRelease` succeeded; installed over the top at 16:36:45, still version 13. The app reopened on Home. The playing-video look is yours.
- **Release build version 13 installed on the headset** (1 Jan 2027, your word: "pull main and deploy to the headset the release build."). Local `main` fast-forwarded to `98d22d3` (pull request #58 merged). `:app:assembleRelease` succeeded. `com.questtube` reads versionCode 13, versionName "13", updated 1 Jan 2027 16:29:49 (was 12). Installed over the top, so your sign-in and settings stay; the agent did not open it.
- **Issue #56, Blend Mode (your GitHub issue, 1 Jan 2027).** Branch `cursor/blend-mode-46a1`, from `main` after pull request #55 (merged). **This is version 13** (`appVersion` in `app/build.gradle.kts`). Committed (4faf50d), pushed, pull request #58 (https://github.com/CinkadeusBG/QuestTube/pull/58) merged 1 Jan 2027. Settings → Screen has a **Blend Mode** switch. Off, the picture is as it was. On, the edges of the video panel fade so the room shows through, and a slider **Edge fade** appears to set how far that fade reaches (40% when first turned on). The choice and the slider are saved. Debug: `blend on`, `blend off`, `blend 0.4` (or `blend 40`).
  - **How:** the picture stays on the readable path. The panel uses alpha blending and the effect shader `questtube_blend.frag`. The SDK's `ReadableVideoSurfacePanelRegistration` never runs `config { }` (read from 0.15.0), so the app builds that panel itself and writes the shader onto it. Turning the switch rebuilds the video panel; the slider only changes the fade width.
  - **Checked on the PC:** `gradlew :app:assembleDebug :app:testDebugUnitTest`: BUILD SUCCESSFUL; 414 app tests, 0 failed (was 408: `VideoBlendTest` 3, `SettingsBlendModeTest` 3). The debug APK reads versionCode 13, versionName "13", and holds `questtube_blend.frag.spv`.
  - **Not checked:** the headset. This machine has no headset. See "Waiting on you".
- **Issue #52, Mono as an icon button (your word on the issue, 31 Dec 2026: "This needs to be updated to be just an Icon button without the MONO text on it to reduce its size.").** Branch `cursor/github-issue-implementation-9d7e`, from `main` after pull request #54 (merged). **This is version 12** (`appVersion` in `app/build.gradle.kts`). Committed (766337c), pushed, pull request #55 (https://github.com/CinkadeusBG/QuestTube/pull/55) closes #52 when merged, which is yours to do. The labelled **Mono** button on the progress bar is now a round icon button, the same kind as play/pause: headphones outline while off, solid cups on a lifted background while on. A second press still turns it off. It stays before Settings. The mix, the per-video list and the rest of version 11 are unchanged.
  - **Checked on the PC:** `gradlew :app:assembleDebug :app:testDebugUnitTest`: BUILD SUCCESSFUL; 408 app tests, 0 failed. The Mono tests now check that the word "Mono" is not on the bar, that the button is square, that it is on when Mono is on, that a press turns it the other way, that it stays before Settings when Close appears, and that the live row still fits. The debug APK reads versionCode 12, versionName "12".
  - **Not checked:** the headset. This machine has no headset. See "Waiting on you".
- **Issue #52, Mono for one-sided sound (your GitHub issue, 30 Dec 2026): merged in pull request #54 (version 11).** Your decisions of 30 Dec 2026: one toggle, remembered per video in a list of keys; a button on the progress bar. Press it and both ears get `(L + R) / 2`. The video's key is saved in `mono-videos.txt` in the app's private files. A file from a media server is remembered by its `lan:` key. The button is hidden for a file whose sound is not stereo.
- **README, 29 Dec 2026.** Rewritten: app icon in `docs/icon.jpg`, the feature list, headset setup, and known issues (the 59-second 403 pause, 360 not supported yet). The banner was removed. The app itself is unchanged, so the version stays 10.
- **Issue #49, Home while on Home (your GitHub issue, 23 Dec 2026): done. Your word, 23 Dec 2026: "works as expected. Commit, push, and PR. Deploy release version to headset."** Branch `issue-49-home-again`, from `main` after pull request #48 (merged). **This is version 10** (`appVersion` in `app/build.gradle.kts`). Committed (d7ad773), pushed, pull request #50 (https://github.com/CinkadeusBG/QuestTube/pull/50) closes #49 when merged, which is yours to do. **Both apps on the headset are version 10:** `com.questtube` reads versionCode 10, versionName "10", updated 23 Dec 2026 20:15:21 (was 9), built from d7ad773 with a clean tree. It was running behind the debug app, so the install closed it; installed over the top, so your sign-in and settings stay; the agent did not open it.
  - **What you get:** with Home on show, pressing Home again, the left menu's row or the top bar's, scrolls Home to the top and refreshes it, as the grid's own Refresh does. Anywhere else, both buttons do what they did before (the top bar's Home still stops a playing video).
- **Issue #47, browsing while a video plays (your GitHub issue, 23 Dec 2026): done. Your word, 23 Dec 2026: "works perfectly. Commit, push, pr. Deploy release/debug compiled versions".** Committed (9f7bb7b) on branch `issue-47-browse-over-video`, from `main` after pull request #46 (merged). Pushed. Pull request #48 (https://github.com/CinkadeusBG/QuestTube/pull/48) closes #47 when merged, which is yours to do. **This is version 9** (`appVersion` in `app/build.gradle.kts`). **Both apps on the headset are version 9:** `com.questtube` was installed 12:19:56 (it was 8) and `com.questtube.debug` 12:20:05. Both were installed over the top, so sign-ins and settings stay; the debug app's `tokens.bin` is still there. Before installing, the headset was asleep, the release app was not running, and the debug app was paused. The agent opened neither app. Your choices before coding (23 Dec 2026): the pages are drawn over the video, not a mini player; holding B still stops the video.
  - **What you get:** while a video plays, the top bar's Back, Search, the left menu and a channel link open their page **over the video, which plays on** behind a dark veil. The left panel is the menu, as when browsing; Up next and the progress bar are hidden. Pick a tile and it plays; Back after it finds the page you picked it from. B steps back one page at a time and, from the first, returns to the video. A new icon after Back in the top bar, a screen with a play mark, returns to the video in one press. **Only the top bar's Home and holding B stop the video.** Autoplay and Up next carry on behind a page you are browsing.
  - **Changed for Settings and Account over a video (#30, #43):** their left panel is now the menu, not the video's card, and with any page over the video the stick's sideways push no longer seeks (A still plays and pauses).
  - **Read:** the log entry below; `03-architecture.md` sections 6.3, 7 and 8; D7 in `02-open-questions.md`.
- **Issues #42, #43 and #45 (your GitHub issues, 23 Dec 2026): done. Your word, 23 Dec 2026: "signed in. I tested and it looks good". Committed (baceb5e), pushed, pull request #46 (https://github.com/CinkadeusBG/QuestTube/pull/46); it closes #42, #43 and #45 when merged, which is yours to do. **Release build version 8 installed on the headset** at your word ("yes", 23 Dec 2026): `com.questtube` reads versionCode 8, versionName "8", updated 23 Dec 2026 10:56:42 (was 7). It was not running; installed over the top, so your sign-in and settings stay; the agent did not open it. The debug app (version 8, test account) is in front on Home.** Branch `issues-42-43-45`, from `main` after pull request #41 (merged). **This is version 8** (`appVersion` in `app/build.gradle.kts`). The debug app on the headset is version 8; the release app is still version 7.
  - **#42, no details or Up next after playing from search. Found on the headset: the app was losing its sign-in.** Every request asks for the access token. When it is in its last minute, the several requests a video's start sends all refreshed it at once, and each saved the token file at the same moment. Two saves racing made the file's swap fail, and the fallback then deleted the file: the account was gone halfway through, so the video's details failed ("Couldn't load the details."). The right card then spun for ever, since it took "no related list" to mean "loading". Seen at 10:15 on 23 Dec: the debug app started, its launch check and Home's first page refreshed together, and half a second later `tokens.bin` was gone and Search, Home's page 2 and every check of the in-app doctor said "not signed in". It is also, very likely, why the debug app "lost its sign-in" on 19 and 20 Dec. The bench loads the same search result's details and related list fine, so YouTube's side was never the problem.
    - **Fixed:** one refresh at a time (the rest wait and use the new token); the token file is replaced whole and never deleted on a failed save; Up next now says "Couldn't load what's related." with Try again when the details fail; a page that fails for a sign-in reason logs which ("not signed in", "refresh failed: …"; never a token).
  - **#43, Account over the video:** the account button in the top bar now opens Account over the playing video, as the cog does Settings: see-through round its cards, the video plays on, B or Back closes it, the button again closes it, and the cog and the account button swap one page for the other. Switch account, Add another account and Sign out still end the video (they must). "Is YouTube working?" leaves the video for the Diagnostics page, as before.
  - **#45, the controller and hand always showing:** they now go once left alone for 4 seconds (no button clicked or held, no controller moved more than 3 cm or turned more than 8°) and come back the moment one moves or a button is pressed. A thumb resting on the stick does not count. Settings has a new "Controllers" card with the switch "Hide controllers when not in use", on by default. Through the Spatial SDK's `AvatarSystem.setShowControllers` and `setShowHands` (0.15.0, read from Meta's reference). The pointer's ray is not touched.
  - **Read:** the log entry below.
- **Version 7 is committed, pushed and in pull request #41, and both builds are on the headset.** Your word, 22 Dec 2026: "Go ahead and commit, push, and PR. Deploy both the debut and release builds." Commit 9388d76 on `issue-40-playlists-while-watching`; https://github.com/CinkadeusBG/QuestTube/pull/41 closes #40 when merged. Not merged: that is yours to do. It carries issue #40, resume where the red bar ends, and "Try now" on the R29 wait. Where the bullets below say "not committed" or "not on the headset", this bullet is the newer word.
- **Issue #40, playlists while watching** (your GitHub issue, 22 Dec 2026): coded, tested on the PC, checked on the headset in the debug build on the test account. **Not committed; waiting on your look.** Branch `issue-40-playlists-while-watching`, from `main` after pull request #39 (merged). **This is version 7** (`appVersion` in `app/build.gradle.kts`). The debug app on the headset is version 7; the release app is still version 6.
  - **What you get:** a bookmark button beside "Save to Watch later" on the left card while a YouTube video plays. It opens the same "Save to…" list as a thumbnail's playlist button (Watch later and every playlist of the account, a tick box each), over the left card: the card is 562 dp wide, too narrow for the page's 820 dp dialog, so the list fills the card. Each tick is one write; a failed one goes back and says so. Close, B or Back closes the list and leaves the menus up. It closes by itself when the menus hide, Settings opens over the video, or the video changes; it stays open while the video plays on.
  - **Watch later stays in step:** ticking Watch later in the list turns the card's button to "Saved to Watch later" at once, and back. A file from a media server shows its own card, with no bookmark; the debug command refuses it too.
  - **Read:** the log entry below.
  - **Your word, 22 Dec 2026: "That works great."** Then, in chat: a video with a red line should "resume where the red line left off", not at 0:00. **Done on the same branch, still version 7, not committed; one question waits on you (R29, below).** A video now starts where its tile's red bar ends: at YouTube's own resume point when the tile has one; else worked out from the bar and the video's length (videos watched in this app get a bar from YouTube but no resume point); a video left earlier in the same run starts where it was left. A full bar, a bar of 10% or less without a point, the last 10 s, a live stream and a Short start at 0:00. Previous still goes back to 0:00.
- **Version 6 (local network media, DLNA, Phase 10) is committed, pushed and in pull request #39, and the release build is on the headset.** Your word, 21 Dec 2026, evening: "looks good. Commit, Push, and PR, deploy release version to headset". Commit bda5186 on `dlna`; https://github.com/CinkadeusBG/QuestTube/pull/39. Not merged: that is yours to do. The bullets below say what it is; where they or the log say "nothing committed" or "not installed", this bullet is the newer word. Your earlier word, 21 Dec 2026: "Logged in. D14-17 Go with your best decision. No need for DTS/TrueHD at this time nor a JellyfinAPI, just browsing sources and playing files from them." Taken as: build it (D14 yes), no bundled DTS/TrueHD decoder (D15 no), no Jellyfin API (D16 no), the release build may use plain http for media servers (D17 yes). Branch `dlna`.
  - **What you get:** a **Network** row at the foot of the left menu. Its page scans your network once when opened and lists the media servers that answer; "Scan again" scans once more; a server can also be added by its address. Servers are remembered and shown at once next time, greyed with a Forget button when they do not answer. A server opens as folders and video files on the usual grid. A file plays on the same screen with everything the screen already does (curve, move, resize, seek, speed, sleep timer, glow, environments, display rate). While it plays, the left panel shows the file's facts (kind, size, length, picture, sound) and the right panel shows its folder as Up next, so Next, Previous and Autoplay walk the folder.
  - **Nothing about a file goes to YouTube.** Counted on the headset: the app's requests to YouTube stood at 13 before and after two files were played and skipped; across the first four file sessions of a fresh start they stood at 2. A file is its own kind in the app's state and is refused by every YouTube path. The log names a file only by a made-up key, never by title or address, in the release build too.
  - **When a file cannot play, the screen says why.** No decoder for the picture (MPEG-2, VC-1): "This file can't play here: the headset has no decoder for its picture (MPEG-2)." Only the sound has none (DTS, TrueHD): it stops once and offers "Play without sound". A file with a Dolby or AAC track beside a DTS one just plays that track. A server that stops answering: "Connection lost. Trying again…" within 8 seconds, three more tries, then "The media server isn't answering." with Try again; the film resumes where it stopped once the server is back.
  - **Found and fixed on the headset:** an MKV does not state its frame rate, so the display stayed at 90 Hz for a 24-a-second film. The player now measures the rate from the first frames; the same film now gets 72 Hz about a second in.
  - **Your Jellyfin now answers as a media server** (your word, 21 Dec 2026, evening: "works great. I've fixed the DNLA of the jellyfin, it shows up now. The item counts in the DNLA folder browsing is incorrect."). Seen from the PC: it lists two libraries, each as a set of views (Continue Watching, Latest, the library itself, Collections, Favorites, Genres), series as folders of seasons, and it sends each film as the file itself, seekable.
  - **The counts are fixed, tested on the PC, and in the release build now on the headset; the agent has not seen them on the headset** (a film was playing in the debug app, so it drove nothing there). Two counts were wrong. (1) A folder tile's corner showed the count the server states, and Jellyfin states 0 for both Genres folders, which hold 18 and 25: the tile said "0 items". Subfolders that state 0 or nothing are now asked, so Genres says "18 items" and a folder that really is empty says "Empty". Of 158 Jellyfin folders compared, those two were the only wrong ones. (2) Up next said "3 of 50" in a folder of several hundred films, counting only the pages loaded so far; it now counts the whole folder. See "Waiting on you".
  - **Not in this version, by your word or by the plan:** subtitles, resume positions, music and photos, DTS/TrueHD sound, a Jellyfin login. Watched marks on file tiles last until the app closes. The Network page needs a YouTube sign-in to reach, since the left menu does.
  - **Read:** the log entry below; `planning/08-dlna.md`; roadmap Phase 10; risks R38 to R47.
- **Version 5 is committed, pushed and in pull request #38, and the release build is on the headset.** Your word, 21 Dec 2026: "approved. commit, push, PR, and deploy release". Commit cbe7bb9 on `issues-35-36`; https://github.com/CinkadeusBG/QuestTube/pull/38 closes #35, #36 and #37 and carries the paid-film filter and the title above the progress bar. Not merged: that is yours to do. The four bullets below say what each part is; where they say "not committed", this bullet is the newer word.
- **The video's title above the progress bar** (your word in chat, 21 Dec 2026: "above the progress bar, can we put the video title? So that when the progress bar is shown it shows the title without having to open the info card?"): coded on the same branch, tested on the PC, seen on the headset in the debug build. **Not committed; waiting on your look**, with the rest of version 5. No GitHub issue exists for it.
- **Paid films are never listed** (your word in chat, 21 Dec 2026: "Is it possible to filter out all purchasable content like movies and films you have to purchase? I never want to see any of that."): coded on the same branch, tested on the PC, in the debug build on the headset. **Not committed; waiting on your look**, with #35 to #37. Still version 5. No GitHub issue exists for it. Anything YouTube badges as "Buy or rent", "Buy" or "Try now" is dropped from every list by the two parsers in `:youtube`; films badged "Free with ads" stay.
- **Issue #37, watched marks on the tiles** (your GitHub issue, 21 Dec 2026): coded on the same branch, `issues-35-36`, tested on the PC and checked on the headset in the debug build. **Not committed; waiting on your look.** Still version 5: it goes in the same pull request as #35 and #36. A red bar along the foot of a video's thumbnail shows how much of it you have watched, and from 90% the thumbnail also says "Watched", bottom left. It is on every grid (Home, Subscriptions, History, playlists, channels, search) and on Up next. The figure is YouTube's own, sent with each tile, so it costs no request; a video you watch and come back from is marked at once, without reloading the page.
- **Issues #35 and #36** (your GitHub issues, 21 Dec 2026): **your word on the debug build, 21 Dec 2026: "works as expected."** Coded, tested on the PC and checked on the headset in the debug build. Not committed yet: it waits for #37 with it. Branch `issues-35-36`, from `main` after pull request #34 (merged). **This is version 5** (`appVersion` in `app/build.gradle.kts`). The debug build on the headset is version 5; the release app is still version 4. See "Waiting on you" and the log entry below.
  - **#35, Enter in the search box:** Enter now starts the search. The cause is in Meta's search bar, not the keyboard: the bar never tells the keyboard what Enter is for, so Enter typed a line break or sent a signal the bar ignores. The app now catches Enter all three ways a keyboard can send it.
  - **#36, search filters:** two rows under the search bar. Sort: Relevance, Popularity. Uploaded: Any time, Today, This week, This month, This year. Format: All, 2D, VR180, 360°, 3D, Live, 4K, HDR. One press picks; the choice in force wears the red bar. **YouTube no longer sorts by upload date or by rating** (it dropped both in early 2026, and its search ignores the old values: tried), so "Uploaded" is the way to newer videos. **2D is ours**: YouTube has no such filter, so the app leaves the VR180 and 360° results out by their badges.
- **Two faults you found in the release build (20 Dec 2026, not GitHub issues): done. Your word on the debug build, 20 Dec 2026: "looks great. commit push and PR".** (1) With Settings over a video the stick moved the screen instead of scrolling the page: fixed and checked on the headset. (2) The Screen tilt buttons took two presses, the first only lighting the button: fixed by putting the video a centimetre behind the page; the agent could not point a controller, and you tried it. Branch `settings-over-video-fixes`, from `main` after pull request #33 (merged). **This is version 4.** Committed (447cfa0), pushed, **pull request #34** to `main`, merged since (seen 21 Dec 2026). **Release build version 4 installed on the headset** at your word ("install release"): `com.questtube` reads versionCode 4, versionName "4", updated 20 Dec 2026 17:10:06 (was version 3). Installed over the top, so your sign-in and settings stay; the agent did not open it. Debug build version 4 is on the headset too, in front on Home, signed in to the test account. See the log entry below and "Waiting on you".
- **Issues #29 to #32** (your GitHub issues, 20 Dec 2026): coded, tested on the PC and checked on the headset in the debug build. **Your word, 20 Dec 2026, on the debug build with the red flash and the louder alarm: "works great. Commit push, pr and deploy release".** Branch `issues-29-32`, from `main` after pull request #28. **This is version 3** (`appVersion` in `app/build.gradle.kts`). Committed (03e1e9d), pushed, **pull request #33** to `main`, which closes the four issues when merged; merging is yours. **Release build version 3 installed on the headset** at your word: `com.questtube` reads versionCode 3, versionName "3", updated 20 Dec 2026 15:07:18 (was version 2). Installed over the top, so your sign-in and settings stay; the agent did not open it. Debug build version 3 is on the headset too, signed in to the test account, left in front on Home.
  - **#29, sleep timer:** a stopwatch icon in the top bar just before the environment icon. It opens a dialog: time in minutes, two buttons that move it by five, Start and Cancel. The video plays on behind the dialog. The time left counts down under the clock and the icon turns red. At zero the video pauses, the whole sky flashes full red twice a second with no fade (the owner's word after trying the first, softer flash), an alarm sounds and the icon pulses; a press on the icon stops the alarm, starts the same length again and resumes the video. A press while it counts down opens the dialog again, to start over with a new time or cancel.
  - **#30, Settings over a video:** the cog while watching opens Settings over the picture, which plays on behind it. B, Back or the cog closes it.
  - **#31, too far to click:** the cause was the pointer, not the sky. The SDK's pointer stopped 5 m out and the screen goes to 8 m. The pointer now reaches 12 m. **Clicking at 8 m with the real controller is not checked: yours.**
  - **#32, pitch lying down:** the screen now faces your head where it is when you grab it or press Recenter, not a fixed point 1.5 m up. Settings → Screen also has a "Screen tilt" (2° a press, 30° either way). The screen can now be dragged up to 80° overhead (was 60°).
- **Environments, step 1 (Phase 9): done. Your word, 19 Dec 2026, on the new Stars in the debug build: "runs great. push commit and pr. deploy release".** A sky behind the screen and floor, five environments (Dark room, Stars, Desert night, Moonrise, Night clouds), an icon in the top bar just before the cog that moves to the next one, an Environment card in Settings, a fade on switching, the sky dimming while a video plays. The dark room is still the default. **This is version 2** (`appVersion` in `app/build.gradle.kts`). Committed on `environments` (5a917db), pushed, **pull request #28** to `main`; merging is yours. **Release build version 2 installed on the headset** at your word: `com.questtube` reads versionCode 2, versionName "2", updated 19 Dec 2026 21:09:56. Installed over the top, so your sign-in and settings stay; the agent did not open it.
- **Stars redrawn as points of light, at your word (19 Dec 2026): "Higher quality starfield would be nice, but al lcan stay. performance was fine. carry on".** You then looked at it on the headset: "runs great". The agent itself has not seen it there (the headset was asleep in a dark room and could not find its position), so the agent's checks are the PC ones below and the look is on your word. The 30,514 stars you can pick out are now drawn by the app as sharp points over the sky's picture, which keeps only the soft band and dust. Checked on the PC only: tests, and a drawing made with the shader's arithmetic. See "Waiting on you" and the log.
- **Your word on environments, 19 Dec 2026, after trying the debug build: "WOrking as intended."** You had signed the debug app back in on the test account. The four checks that waited on that are done: the top bar and Settings card seen on the headset, VR180 hides the sky, the frame cost at 120 Hz (about +8 points of GPU use with no menus, nothing at the peak, no frames dropped), and the 30-minute video under Stars (0 dropped frames). **Phase 9's agent checks are all done.** Still nothing committed; the release app is still version 1. See the log entries below and `planning/spikes/P9-environments.md`.
- **Phases 0 to 8 closed.** Phase 7 and Phase 8 closed on 18 Dec 2026 at your word: "All items check out, works great". That covers the VR180 check (D5), the release walk-through (P7-5), your own account signed in (P7-7, the last word on D2), and the earlier headset items (P7-1 smoothness, P7-4 headset off, the key backup). Merged to `main` in pull request #4.
- **The first version is done**, by the roadmap's "Done means": every Must requirement and EXT-1 to EXT-3 checked on the release build, signed in to your Premium account. PLY-10 is in too: VR180 immersive, 360 flat (your choice).
- **Writes:** the release build now writes on whichever account is signed in (P7-7). The debug build, which the agent drives, still writes only to the test account, as the bench does. From here on the agent sends no command that writes to your account without asking.
- **Issues #23 to #26** (your GitHub issues, 19 Dec 2026): done, with Account and Settings split into two pages. Your word, 19 Dec 2026: "works great" (#23 to #26), then "working as desired. commit push pr and close issues". Committed on `issues-23-26` (3bff520), pushed, pull request #27 to `main`; issues #23 to #26 closed on GitHub with a pointer to it. Merging is yours. This is version 1 (issue #24). Release install at your word ("install release"): `app-release.apk` built from the committed branch (6647252, working tree clean), `adb install -r` Success; the package reads versionCode 1, versionName "1", updated 19 Dec 2026 14:18:12. Installed over the top, so your sign-in and settings stay; the app was not reopened. On your own account, Shorts' first page is two read requests each time you open it from the menu. See the log entries below.
- **Issues #19, #20, #21** (your GitHub issues, 19 Dec 2026): coded on the branch `issues-19-21` (from `main` after pull request #18), checked by tests, the bench and the headset (debug build). QA's tester passed all three on the headset ("it all works and works well"); the Settings page was then restyled to fit on one screen, a channel's Playlists row made to scroll sideways, and the floor's height and tilt copied into the video player's Settings menu (log below). Your word, 19 Dec 2026: "looks good. commit push and pr". Committed, pushed, pull request #22 to `main` (closes #19, #20, #21); merging is yours. #19: Settings → Floor, height and tilt. #20 and #21: a third button on video thumbnails, "Hide", with "Not interested" and "Don't recommend channel". See the log entry below.
- **Issue #17, "Playback Cannot be Scrubbed"** (your GitHub issue, 19 Dec 2026): done; pull request #18 merged. Your word, 19 Dec 2026, after trying it with the controller in the debug build: "Tested several long format vids. All scrubbing worked. well done. commit push and pr". On the branch `issue-17-scrub`, pushed, pull request to `main` (closes #17); merging is yours. The seek bar kept using the first video's length for every later video in the same run of the app, so a drop landed at that fraction of the first video. It is not caused by the 403 (R29), though a wrong landing in a video's first minute can set the 403 off. Checked by a new test that fails on the old code, and on the headset in the debug build with injected taps. The debug build on the headset has the fix, and so does the release app, installed at your word on 19 Dec 2026. See the log entry below. Issue #17 closes when the pull request merges.
- **Issue #12 is merged:** git shows pull request #16 (`issue-12-visual`) merged to `main`, and the release app on the headset was installed on 18 Dec 2026 at 21:52. The bullets below that call issue #12 unpushed or uncommitted were written before that and are out of date.
- **Issues #6 to #10** (your GitHub issues, 18 Dec 2026): done. Your word, 18 Dec 2026: "works as desired. All tasks can be closed and this can be PR'd". Issues closed; `phase-7` goes to `main` as a pull request.
- **Issues #13 and #14** (your GitHub issues, 18 Dec 2026): done. #13 adds a Channels page to the left nav, listing the channels you subscribe to. #14 shows each tile's age in the short form (5m, 3h, 1d, 1w, 3mo, 4y). Your word: "that all works". Pull request to `main`. History tiles still show no age: YouTube's History response has none.
- **Issue #12, "Visual Updates"** (your GitHub issue, 18 Dec 2026): all nine items are coded on the branch `issue-12-visual`, **committed there, not pushed**. Checked by tests, by drawing every changed panel on the PC, and on the headset through the debug build (screenshots and the debug commands). The debug build on the headset has every change. The release build is built, **not installed**.
- **Curved screen: Shorts and 4:3 videos fixed** (your report, 18 Dec 2026: "odd overlay issue with non 16:9 videos. Shorts distort the viewer as do 4:3 videos"). Coded on `issue-12-visual`, **not committed**; checked on the headset in the debug build. It is an old fault, not from issue #12: it happens only on the curved screen. See the log entry below. The release build you have installed still has it.
- **Shorts: Left / Right skip (your word, 18 Dec 2026: "For shorts, Left and Right should map to Prev/Next instead of scrubbing due to the rapid Nexting given with Shorts").** Coded on `issue-12-visual`, **not committed**. A video taller than wide counts as a Short; on one, a push of the thumbstick left skips to Previous and right to Next, once per push (holding does not repeat, to stay gentle with YouTube), with a 250 ms guard against a double push. Previous goes back along the trail of what was watched in the stay, else the playlist's previous, else restarts it; Next after a Previous comes forward along the trail, else Up next as usual. 16:9 and 4:3 videos still scrub. Checked: `:app` 130 tests pass (new: `WatchTrailTest` 5, one stick test for the repeat flag), debug and release build; on the headset, debug build, from a Short (x5HSlpWPAHc): `skip 1` went to Ux8xAuQBdkk, `skip -1` back to x5HSlpWPAHc via the trail, `skip 1` forward again via the trail; no errors in the log. **Your first try: "neither scrubs nor goes to next short".** The log showed the skips did fire, but the old Short kept playing for about 5 s while the next video resolved (the TV player lookup waits up to 5 s), so nothing seemed to happen, and a Short's related videos are ordinary 16:9 ones, which scrub again once they load. Fixed the first part: on any video-to-video change (skip, Up next, autoplay) the old video now stops at once and the spinner shows (checked: old session ends 3 ms after the skip; spinner on screen during the wait). Shorts are left out of every feed by the parsers, so Next from a Short cannot pick another Short; that is not changed. The real thumbstick path is yours to confirm. Release build not installed.
- **Fades (your word, 18 Dec 2026, after the first review: "add a slight fade in/out to the UX. It is violently fast and jarring"):** coded on `issue-12-visual`, **not committed**; on the headset in the debug build. See the log entry below. Judge the timing by eye: panels fade in over 240 ms and out over 200 ms (`PanelFade.IN_MS`, `OUT_MS`, one place to change).
- **Your word on issue #12, 18 Dec 2026:** the release build is installed "not until we're done and all is approved"; the commit and pull request wait: "not until reviewed". Later the same day: "commit for now", so the work is one local commit on `issue-12-visual`. No push, no pull request and no release install until you say so.
- **What is next:** your look at issue #12 on the headset (in the debug build, "QuestTube debug" in the library), then the roadmap's last check, a week of normal use. Annoyances you list become the next tasks. Not planned: 360 drawn correctly (cubemap shader, P8-4) and the backlog in `04-roadmap.md`.
- **Styling:** you asked on 17 Dec 2026 for visual polish to come last. The polish list is clear; add to it as you use the app.
- **Blocked on:** nothing.

## Waiting on you

- **Pull request #61 (version 15, issue #60): merging it is yours.** Your word on the debug build: "worked perfect." The release app on the headset is version 15.
- **Pull request #59 (version 14, Blend Mode) is merged.** Still worth a look on the release app:
  - Drag the slider: the fade grows and shrinks.
  - Close the app and come back: the switch and the slider are as you left them.
  - The curved screen, a 4:3 video, a Short, and a film from the media server: the fade follows the picture's own edges.
  - Settings over a playing video: turning Blend Mode on or off rebuilds the picture; say if that hitch is too much.
  - The floor glow still follows the picture.
- **Pull request #55 (version 12, issue #52)** is merged (seen 1 Jan 2027).
- **Issue #52, Mono (version 12).** The agent cannot hear. On the headset, in the debug build:
  - A known one-sided video: the headphones icon puts the sound in both ears, and again takes it back. Off is the outline; on is the solid cups on a lifted background.
  - Leave for another video and come back; close the app and come back: it is still mono, and the other video was not.
  - A quality change on a mono video keeps mono.
  - No click or gap on a press, lips still match, and the loudness in mono is comfortable. Try it at 1.5× as well.
  - The icon button's place and size on the progress bar, with and without Settings open, and on a live stream.
  - A file from the media server with 5.1 sound plays, and shows no Mono button.
- **Pull request #50 (version 10, issue #49): merging it is yours.** Your word, 23 Dec 2026: "works as expected".
- **Pull request #48 (version 9, issue #47): merging it is yours.** Your word, 23 Dec 2026: "works perfectly". The items below are left to your taste; none of them blocks anything.
- **Issue #47, version 9, now in both apps.** Play a video, press B, then the top bar's Back: the page you came from, over the playing video. Try History, Search and a channel from there, pick a tile, press B back to the video, and the new "Back to video" icon (after Back). Only you can judge:
  - **The veil.** Grids sit on black that darkens the video by 80% to the eye (`Qt.BROWSE_OVER_VIDEO_DIM`, one number). Are the titles readable over a bright picture? Is enough of the video left to follow it?
  - **B and "Back to video".** Do they feel right? Is the icon readable as "back to the video"?
  - **The left panel over Settings and Account** is now the menu instead of the video's card. Is that all right?
  - **The left menu's Home row** opens Home over the video and does not stop it. Only the top bar's Home stops. Say if those two should agree.
  - **Clicking tiles with the real controller** over a playing video. The agent picked them by debug command.
- **Version 8: your word, 23 Dec 2026: "signed in. I tested and it looks good."** Pull request #46 is merged (seen 23 Dec 2026, 11:14). The release app has version 8 (installed 10:56); its first launch is the first real test of the sign-in fix on your account. What follows is still open to your taste, not a blocker.
- **Version 8, in the debug app ("QuestTube debug", test account):**
  - **#42:** search, play a result: the left card fills in and Up next lists related videos. The fault needed the token to be in its last minute, so it came and went; the fix is proven by test (eight callers at once, one refresh) and on the headset only as far as the agent could take it (below).
  - **#43:** play a video, press B, press the account button in the top bar: Account over the video, which plays on. B closes it. Is it readable over a bright picture? It has the same shade as Settings over a video.
  - **#45:** lay the controller down while a video plays: it and the hand go after 4 seconds. Pick it up or press anything: they come back. Say whether 4 s, 3 cm and 8° feel right (one number each), whether they come back too readily while you hold the controller still on your lap, and whether the pointer's ray should go too (it does not now).
  - **The agent turned the headset's tracking on again** at 10:15 on 23 Dec, through the same "Can't Open App. Turn on tracking" dialog as on 21 Dec. Switch it off in quick settings if you had it off on purpose.
- **Issue #40, version 7, in the debug app ("QuestTube debug", test account):** play a video, press B for the menus, press the bookmark beside "Save to Watch later". Tick and untick a playlist with the controller; scroll the list with the stick if your account has many playlists (the test account has three, so the agent could not try a long list). Say whether the icon-only button reads as "playlists" to you, or whether it wants a label. Your word decides commit, push, PR and the release install.
- **Version 7 on the headset, both apps.** The release app ("QuestTube", your account) and the debug app (test account) read versionCode 7, installed 14:33 on 22 Dec 2026. The debug app was playing a video when it was installed over, at your word; it was reopened and is on Home, signed in. The release app was not running and was not opened. Pull request #41 is yours to merge.
- **"Try now" on the R29 waiting page: your word, 22 Dec 2026: "works perfectly."** Nothing more waits on you for version 7 but merging pull request #41. The rest of this bullet is the earlier note. To try it: a video with a red bar; if "YouTube needs a moment. Resuming at … in N s." shows, press "Try now". With the menus up, the progress bar's panel floats in front of the screen and may take the pointer from the button: say if it does.
- **DLNA (Phase 10), version 6: the release app ("QuestTube", your account) on the headset is version 6 since 18:15 on 21 Dec 2026, with the count fix. The debug app ("QuestTube debug") is the earlier version 6 build, without it.** Pull request #39 is yours to merge.
  - **The agent turned the headset's tracking back on.** At 15:33 the headset refused to start the app: "Can't Open App. Turn on tracking to use this app." Tracking was off (the agent does not know whether you or the headset switched it off). The agent pressed "Turn On Tracking" on that dialog through adb. If you had it off on purpose, switch it off again in the headset's quick settings.
  - **Try it:** left menu → Network. Your AirScreen should be listed (it must be running on the PC). Open it, walk the folders, play a film. Press B for the panels: the file's facts on the left, the folder on the right.
  - **Only you can judge:** sound (present, in sync: the agent cannot hear). A film with Dolby sound. A film with DTS or TrueHD if you have one: it should stop once and offer "Play without sound". A 4K HDR film: washed out or not (R39; nothing was built for HDR). A wide film on the curved screen: the shape, and the start. The Network page and the tiles from your seat: readable, sensible without pictures? Posters, if your server sends them: the agent saw only tiles without pictures.
  - **Typing an address with the headset's keyboard** into "Add a server by its address": the agent added servers by debug command and by test, not with the on-screen keyboard.
  - **The count fix is in the release app, and not in the debug app.** At 17:59 and 18:03 the debug app was playing a film, so the agent did not install over it; you then asked for the release. In the release app, look at: the Genres tiles in both Jellyfin libraries (they should say 18 and 25 items, not 0), Collections and Favorites ("Empty" while they hold nothing), and Up next while a film from the big Movies folder plays ("… of" the whole folder, not of 50).
  - **Were those the counts you meant?** They are the two the agent found wrong. Two others are right but may read oddly: a library's tile says "6 items" or "7 items" (its views, not its films), and a series says "2 items" for two seasons. Say if one of those is what you meant.
  - **Jellyfin's DLNA is on** (your word, 21 Dec 2026). It answers at 192.168.1.10 when asked directly; whether the headset's scan finds it by itself or needed "Add a server by its address" is yours to say.
  - **Choices the agent made; say if any is wrong:** (1) Network is the last row of the left menu; (2) a file whose picture cannot be decoded gets no "Try again", only "Play next" when its folder has one; (3) autoplay through a folder follows the same Autoplay switch as YouTube; (4) a file's tile shows its kind and size where a video shows channel and views; (5) the stand-in server was taken off the headset's list again, so only real servers are remembered.
  - **Know:** the first sound from a Dolby track takes one to two seconds to start (the decoder's start-up, measured 1.2 s and 2.1 s). An 8K file dropped frames in the spike; 4K and below dropped none.
  - **Committed, pushed, pull request #39, release build installed** (your word, above). Merging the pull request is yours.
- **The title above the progress bar (version 5, same branch).** Play anything and bring the bar up (pause, or seek, or the menus): the title is on one line above the red bar, cut short with "…" if it is long. Is its size right from your seat, and does it read over a bright picture? It has the same soft shadow as the times and no card behind it. It appears a moment after the bar on a video just opened, when the details arrive, as in the info card.
- **Sorry: the agent cut off a video you had playing.** At 09:52 the debug app was playing a video and the agent reinstalled the debug build over it without checking first. It then played a live stream from Home for about 40 seconds for the screenshot, and left the app on Home.
- **Paid films (version 5, same branch): two things only you can tell.**
  - **Where did you see them?** On the test account the agent could not find a page of the app that showed a film to buy or rent: search already left them out, and the test account's Home and Up next offer only films that are free with ads. So the filter is proven on YouTube's real responses for search, and by test on the shape Up next and Home use, and not seen working on a page where you saw one. If one still turns up on your account, say which page.
  - **Films do show in Up next on the test account, and every one seen is free with ads** (seven across four Up next lists, 21 Dec 2026: "Labyrinth", "Osmosis Jones" and the like). In the app their tile reads like any other, with "Family • 1986" where the channel goes, so nothing on it says whether it is free or paid. If these are what you meant, say so.
  - **Films that are free with ads are kept** (they play without paying). If what you meant is "no films from YouTube's Movies shelf at all", say so: it is a one-line change, since they carry the same badge.
- **Issue #37 (version 5), your look at the debug build ("QuestTube debug", test account), then your word to commit, push and open the pull request for #35, #36 and #37 together.**
  - Open History: every tile should have a red bar, and the ones watched to the end say "Watched". Then play something from Home for a while and come back: its tile should now carry a bar.
  - Is the bar thick enough to catch from your seat, and "Watched" easy to spot? Both are one number each. Should a watched thumbnail also be dimmed? It is not: the picture is left alone.
  - **Choices the agent made; say if any is wrong:** (1) "Watched" from 90%, so a video left during its credits counts; (2) under five seconds of a video leaves no mark; (3) a mark made by watching here lasts until the app closes, and after that it is YouTube's figure, which your release app feeds through history as before; (4) live streams get no mark; (5) the video playing now is not marked in Up next; (6) videos still start from the beginning: the mark shows where you got to, it does not resume there (not asked for; say if you want it).
  - **Your own account:** the marks there come from your real history. The agent saw them only on the test account.
- **Issues #35 and #36 (version 5): tried by you in the debug build, "works as expected" (21 Dec 2026).** What you were asked to try, kept for the record:
  - **#35:** type a search with the headset's own keyboard and press its Enter. The search should start and the keyboard go away. This is the one thing the agent could not do: it cannot press the headset's on-screen keyboard. It pressed Enter as a key sent from the PC, which worked, and the tests cover the two other ways a keyboard sends Enter. If the on-screen Enter still does nothing, say so: the log will show which way that keyboard sends it.
  - **#35, also:** the microphone, and picking a suggestion, should work as before.
  - **#36:** search, then try the filters. Are two rows of buttons the right size and place? They sit at the head of the results and scroll away with them, so scroll to the top to change one. Is "Popularity" what you meant by sort? It is the only order besides relevance that YouTube still offers.
  - **#36, choices the agent made; say if any is wrong:** (1) one format at a time (not VR180 and 4K together); (2) the filters you pick stay for your next searches until the app closes, and a fresh start searches everything again; (3) changing a filter does not add a step for Back: Back leaves the search; (4) "Uploaded" was not asked for, and is there because the order by date is gone; (5) 2D leaves out VR180 and 360° videos but keeps flat 3D ones (their tiles carry no badge to tell by); (6) no filters for length, or for channels and playlists only. Each is a small change.
  - **#36, one thing to know:** with 2D or Today, a page of results can come back nearly empty (the rest were Shorts or immersive), and the list then fetches the next page as it would on scrolling. It stops at the end of YouTube's results.
- **The two Settings-over-a-video faults (version 4): tried by you in the debug build, "looks great" (20 Dec 2026). Pull request #34 is yours to merge; the release build on the headset is version 4.** What you were asked to try: with a video playing, open Settings from the cog. (1) Push the stick forward and back: the page should scroll and the picture stay the size it was, wherever the pointer is. (2) Press "Face up" and "Face down" several times: each press should move the tilt by 2°, with no first press that only lights the button. Try a few other buttons there too, and the sleep timer's dialog over a video. The agent has no way to point a controller, so (2) is yours to confirm; if it still takes two presses, say whether it also does in Settings reached from the menus (no video), which tells the two possible causes apart.
- **Issues #29 to #32, your look at the debug build ("QuestTube debug", test account), then your word to commit, push and open the pull request.** What the agent could not judge or reach:
  - **#31:** push the screen all the way out (stick forward) and click a tile, a top-bar icon and a left-menu row with the real controller. This is the one fix not proven on the headset: no debug command points a controller. The log shows the reach set ("pointer reach 12.0 m (was 5.0 m), through IsdkSystem").
  - **#32:** lie down, grab the screen and move it: it should face you squarely from the first movement. Then Settings → Screen → "Face down" / "Face up" if you want it off square. Is 2° a press right? Recenter puts the screen back at its first place in the room (straight ahead of where the room's centre is, 1.5 m up) and faces it to you; say if Recenter should instead put it where you are looking.
  - **#30:** Settings over a playing video: is the video behind the cards dim enough, or too dim? (It is set to half.) The transport bar hides while Settings is open.
  - **#29:** the whole run with a real timer. **The louder alarm:** is it loud enough now? It is 1.5 times the first one's level and harsher, and still follows the headset's volume, starting at about a third of its level and rising over 12 seconds. The headset's volume stood at 2 of 15 when this was measured (20 Dec), and the alarm rides on that: if it is still too quiet, the choices are (a) the alarm rings at a set volume whatever the headset's is, and puts the volume back when stopped, or (b) it starts at full level with no rise. Neither is done; say which. **The new flash:** the whole sky full red, on for a quarter of a second and off for a quarter, from the instant the alarm starts. Is that violent enough, and is twice a second the right rate? It can go to three a second and no faster (above that a flash can set off a seizure in a photosensitive person). Whether the red pulsing icon is easy to hit half asleep. The countdown under the clock: big enough? (You tried the first version on 20 Dec: "nice interface", the alarm's sound "a good pick".)
  - **#29, choices the agent made, which you called "good decisions" on 20 Dec; kept here for the record:** (1) the icon press that stops the alarm also **resumes the video**, if the alarm was what paused it; (2) the time goes from 5 to 240 minutes, and starts at 30; the last time used is remembered; (3) only the icon stops the alarm, no other button does; (4) **a timer that runs out while the headset is off turns itself off without an alarm**, so putting the headset on the next day does not set it off; (5) the timer does not survive closing the app; (6) there is no timer on the sign-in page, and signing out cancels it.
- **The debug app lost its sign-in again** (20 Dec 2026), and you signed it back in at the agent's request. What was seen this time: at 12:13 it started with the stored test account; at 12:16, after a reinstall, its token file was gone and it asked for a code. Two later reinstalls kept the sign-in, so a reinstall is not the cause. The app deletes that file only when Google refuses the stored token or on sign-out. **Unverified lead:** signing the test account out anywhere (the release app, the bench) revokes it at Google, and that may end the same account's sign-in in every other install. The log line that would confirm it had already rolled out of the headset's log. Say if this is worth a task.
- **Left on the headset:** debug app in front (your release app was closed at your word, 20 Dec 2026, 12:13), on Home, timer off at 30 minutes, the screen recentred. One test video was played on the test account for about a minute and a half (it is in that account's history).
- **Environments in your release app (version 2):** it starts in the Dark room as before. The top bar's new icon (between Home and the cog) moves through the skies; Settings → Environment picks one by name. The agent did not open the release app, so the first look at it there is yours. Account → the Signed in card should read "v2".
- **Pull request #28** to `main` is yours to review and merge. The default dim level is 40% (you used 50%); say if the default should change. Passthrough (D13) is still not decided, and nothing was built for it.
- **Not measured by the agent:** the frame cost of the 30,514 star points, and the Test grid's test stars on the headset. Your word covers how it runs. Say "check the stars" with the headset awake somewhere lit if you want the numbers.
- **Issue #25 on the headset, debug build:** left menu → Shorts (second row). The first Short should start by itself. Push the stick left / right to skip. B, then Back, shows the run as a grid. The grid's tiles have **no titles** (YouTube's Shorts sequence carries none) and the tall thumbnails are cropped to the 16:9 tile. Say if you want tall tiles, or titles fetched for the grid. With Autoplay on, a Short that ends moves to the next (the test account has Autoplay off).
- **Account and Settings split (your word, 19 Dec 2026), debug build:** the top bar is Back | Search, Home, a cog (Settings), Account. Account: who is signed in, switching, adding, signing out, the version; Help beside it. Settings: Screen and Playback cards on the left, Floor on the right; the page scrolls if it runs long. Not seen by the agent (screenshots black).
- **Issues #23, #24, #26 on the headset, debug build:**
  - Top bar (#23): round icons in one capsule, no words. Pointing at one lifts and rings it. Readable from your seat?
  - Account page (#24): "v1 debug" small at the bottom right of the Signed in card (the release build reads "v1").
  - Settings → Playback card (#26): the switch "Show top nav with progress bar". With it on, pause a video or press the trigger with the menus hidden: the top bar shows with the progress bar. A trigger press on the top bar's icons is a click and leaves both bars up.
- **Issues #19 to #21 on the headset, debug build ("QuestTube debug", test account):**
  - Hide button: point at a Home thumbnail; a third round button (a circle with a line through it) shows beside the two others. It opens "Hide".
  - "Not interested": the video leaves Home at once. "Don't recommend channel" asks Confirm / Go back; Confirm takes every video from that channel off Home. Neither can be undone from the app (YouTube's TV menu has no undo).
  - Floor: Settings → Floor. Height Lower/Raise moves it 0.1 m a press; "Tilt down" / "Tilt up" 5° a press; "Put the floor back" levels it. The same controls are in the video player's Settings menu (Floor line: Height ↓ ↑, Tilt ↓ ↑, the circular arrow levels it). Does it help lying down? Is the tilt line (under the screen) the right pivot?
  - If the floor is raised into the screen's lower edge, it hides (the issue #10 rule). That is expected.
- **Issue #17, the pull request** #18: merged.
- **Issue #17 in the release app:** installed at your word (19 Dec 2026, 11:42). Scrub a second video there once, to confirm what you saw in the debug build; the agent did not open your release app to check it.
- **Issue #17 and R29 together:** after the fix, a far drop in a video's first half minute can still be refused by YouTube. You then see "YouTube needs a moment. Resuming at …" for up to about a minute, and the video carries on at the place you dropped. Say if that wait is worth the next task.
- **Issue #12, your review.** Look at it in the debug build on the headset. Then say what to change, or approve it. Only after your approval: the push, the pull request, and the release install (your order, 18 Dec 2026). The work is committed locally on `issue-12-visual`.
- **Issue #12, yours to judge on the headset** (the agent cannot):
  - Side cards: is a quarter wider right, and do the rounded corners look clean against the room?
  - Icons: do Like, Dislike, Watch later, Subscribe, the left menu and the top bar read at your normal distance? A solid icon means on (liked, subscribed).
  - Battery: the icon's level beside the percentage, and a bolt the moment the headset goes on its charger.
  - Spinner: wherever "Loading…" used to be. Smooth, not distracting?
  - Scrolling: 15% faster. Right, or too fast?
  - Shorts: on a Short, thumbstick left / right skips Previous / Next, one skip per push. On a normal video it still scrubs 10 s. Does it feel right, and is Previous going back to the Short you just left?
  - Thumbnail buttons: they fade in as the pointer arrives and fill in under it. Soft enough? They now sit side by side along the top.
  - Play/pause: left of the time whenever the bar shows. It shows what a press does (pause while playing, play while paused) and pressing it does that. Say if you wanted it to show the state instead.
  - The greys are now neutral, with no colour cast. Say if you preferred the old, slightly bluer ones.
  - Fades: menus up and down, a page change, a video starting (the loading page should fade off the picture), thumbnails arriving. Too slow or too quick? Say, and it is one constant.
  - Not seen by the agent at all, so look for faults here first: the thumbnail buttons under a real pointer (no debug command points at a tile), the bolt going away when the cable comes out (the headset stayed on its cable), and the scroll speed.
- **A week of normal use.** Keep a list of annoyances; they become the next tasks.
- **R29:** if a video drops to a lower quality by itself, or shows "Couldn't continue this video.", say so, and roughly when you had seeked.
- **Merging:** the pull request from `phase-7` (issues #6 to #10) to `main` is yours to review and merge.

## Log

### 2027-01-01 — Issue #60, UX timeout (version 15, branch `issue-60-ux-timeout`, commit 3baa274, pull request #61)

- **Code.** `TransportIdle` counts 8 s from the trigger opening the bars. A hover or a click on those bars restarts the wait. `tickTransportIdle` hides them and logs `trigger bars hidden: left alone 8 s`. Pause still shows the bar on its own. B-opened menus are unchanged. Debug command `bar` reports pin, peek, remaining idle and whether the bar is showing alone. `appVersion` 14 to 15.
- **PC checks.** `gradlew :app:testDebugUnitTest :app:assembleDebug`: BUILD SUCCESSFUL, 420 app tests, 0 failed (`TransportIdleTest` 6). Debug APK: versionCode 15, versionName "15". `:app:assembleRelease` succeeded; release APK versionCode 15.
- **Headset.** Debug APK version 15 installed over the top at 17:59:10 (was 13). Test video `DVvpPhY-a5Y` with menus hidden and top-with-bar on: trigger showed both bars; left alone they hid at 8 s; pause kept the bar past 8 s; B menus stayed after 8 s. Left on Home. Your word: "worked perfect." Release APK version 15 installed over the top at 18:07:53 (was 14); the agent did not open it.

### 2026-12-31 — Issue #52, Mono as an icon button (version 12, branch `cursor/github-issue-implementation-9d7e`, commit 766337c, pull request #55)

- **Code.** The progress bar's Mono control is a `QtIconButton` with the headphones icon, no "Mono" label (your word on the issue, 31 Dec 2026). `QtIconButton` gained `selected` and `iconOn`: on, it shows the solid cups on a lifted background and still takes a second press, so the same button turns Mono off. Place is unchanged: after the total time, before Settings. `appVersion` 11 to 12.
- **PC checks.** `gradlew :app:assembleDebug :app:testDebugUnitTest`: BUILD SUCCESSFUL, 408 app tests, 0 failed. `TransportBarMonoTest` now asserts the word "Mono" is absent and the button is square. Debug APK: `com.questtube.debug` versionCode 12, versionName "12".
- **Headset.** Not checked: this machine has no headset.

### 2026-12-23 — Issue #49, Home while on Home (version 10, branch `issue-49-home-again`)

- **Code.** `QuestTubeActivity`: new `homeAgain()`, which, when `pageOnShow()` is Home, logs "home again" under `QuestTube/Browse` and calls the existing `refresh(src)` (feed cache dropped, pager from the top, grid to item 0). `navigate()` calls it for Home before dispatching. New `goHome()` for the top bar's Home and the debug `home` command: while browsing it calls `homeAgain()`, then dispatches `GoHome` as before. No reducer change: Navigate to the page on show and GoHome on Home already left the state as it was.
- **Over a video,** the left menu's Home with Home already over the video refreshes it too (Home is on show); the top bar's Home still stops the video (issue #47).
- **PC checks.** `gradlew :app:assembleDebug :app:testDebugUnitTest`: BUILD SUCCESSFUL, 389 app tests, 0 failed. No new test: the change is in the activity, not the reducer.
- **Headset.** Debug APK version 10 installed (`adb install -r`, Success). The release app (`com.questtube`) was the resumed activity, so the agent did not bring the debug app forward or send it commands.

### 2026-12-23 — Issue #47, browse while a video plays (version 9, branch `issue-47-browse-over-video`, commit 9f7bb7b, pull request #48)

- **Plan agreed with you first** (your word: plan before code). Your answers: pages over the video, not a mini player; hold B still stops.
- **State.** `AppState.Watching.overlay: Page?` became `over: List<PageEntry>`, the pages over the video, with `overlay` now the one on show. New `Intent.ReturnToVideo`; `SelectVideo` and `SelectLan` carry `fromPage` (true only from `select()` and `selectLan()`, the tile path). `Reducer.watching`:
  - Back opens `stack` over the video. B and Back pop one page.
  - Navigate pushes. Settings and Account keep their toggle and swap.
  - Refine replaces a search page on show. SelectChannel pushes.
  - A `fromPage` pick plays and sets `stack = wayBack(state)`. Up next and autoplay keep `over`.
  - HoldB goes to `Browsing(wayBack)`. GoHome is unchanged.
- **Panels.** `PanelVisibility`: with a page over the video, plus LEFT, minus RIGHT and TRANSPORT. The left panel shows `LeftNav`. The top bar shows `TO_VIDEO` (`QtIcons.ToVideo`). The screen page is one composable for both states (`PageContent`). Page surfaces paint `LocalPageBackground`, which is clear over the video, over a black scrim of `Qt.overVideoAlpha(0.8)`.
- **Other code.** `pageOnShow()` replaces 15 reads of the browsing page (queue, Shorts autoplay, folder queue, debug commands). `PlaylistEdits.dialogStays` keeps a tile's dialog while its page is on show over the video. The controller's sideways seek and `onSkip` are ignored with a page over the video; A is not. New debug command: `to-video`.
- **PC checks.** `gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease`: BUILD SUCCESSFUL, 389 app tests, 0 failed. New tests:
  - 11 in `ReducerTest` for #47; the old "leaves the video" tests now assert the page over it.
  - `ScreenLayoutTest` covers Settings and History over the video.
  - `PlaylistDialogStaysTest` +1; `LanStateTest` covers Back and hold B on a file.
- **Headset (debug, version 9, test account, cable connected), 11:15 to 11:20.** The debug app was on Home before the install.
  1. `goto history`, `open 1` (a VR180 video, 4K VP9), `menus`, `back` gave `[Home > History] over it`. The position ran 1.9 s to 5.4 s in 3.5 s. Screenshot: History in front of the immersive picture, the menu on the left, the new icon after Back.
  2. `goto subscriptions`, then `b` three times: back to the video, still the same session, 803 frames, 0 dropped.
  3. `back`, `open 2`: `SelectVideo(4fV16nadbbo, fromPage=true)`, and `back` opened `[Home > History]`.
  4. Autoplay on (the app's own setting) with the 13 s video ending behind History: `--SelectVideo(hgFoT9LceeU, fromPage=false)--> … [Home > History] over it`. Autoplay was set back off.
  5. `goto search space station`, then `search-filter 4k` replaced the page (the search stayed one step deep). B and B returned to the video.
  6. Dropped frames, 1440p60 AV1: 30 s alone, 1,858 frames, 0 dropped; 27 s with Home over it while the grid was scrolled 8 times, 1,697 frames, 0 dropped. Measured on the cable, which raises the clocks, so the real margin may be smaller.
  7. `hold-b` over History gave `Browsing(Home > History)` and the session ended. `home` while watching gave `Browsing(Home)`.
  8. A Jellyfin file played, then the folders were browsed over it. Requests to YouTube stood at 42 and 21 before and after. 836 frames, 0 dropped.
  - No error lines from the app's process. Left on Home, signed in.
- **Not done:** no commit, no push, no release install. The release APK is built, not installed.

### 2026-12-23 — Issues #42, #43, #45 (version 8, branch `issues-42-43-45`, commit baceb5e, pull request #46)

- **#42 evidence.** Headset, debug app, 10:15: `SignedOut --CodeApproved--> Browsing(Home)` (stored account), `home page 1 loaded`, then 0.4 s later `home page 2 failed: AuthException`; `search … page 1 failed: AuthException`; the in-app `doctor`: every signed-in check "AuthException: not signed in"; `run-as … ls files`: no `tokens.bin`, no `.tmp`. The old `KeystoreTokenStore.save` wrote `tokens.bin.tmp` and renamed it, and on a failed rename ran `file.delete()` then renamed again: with two saves at once the second rename fails and the file is deleted. `YouTubeAuth.accessToken` had no lock, so concurrent requests with a token in its last minute all refreshed. Bench, test account: `search apollo 11 moon landing`, then `watch OCjhCL2iqlQ` (result 2): title, counts, comments on, 29 related. So the API is fine and the fault was the app's.
- **#42 change.** `YouTubeAuth`: a good token is returned without a lock; otherwise one caller refreshes inside a lock and the rest read the new token from the store. `KeystoreTokenStore`: a temp file of its own, `Files.move(REPLACE_EXISTING, ATOMIC_MOVE)`, never a delete of the live file; every store's reads and writes take turns. `UpNextPanel`: `detailsFailed` shows "Couldn't load what's related." and Try again (reloads the details). `FeedPager` and the details load log an `AuthException`'s message.
- **#43 change.** `Reducer.OVER_VIDEO = {Settings, Account}`: Navigate to either while watching sets or clears `overlay`; Sign out and Add account act only with Account up. The screen draws `AccountScreen(overVideo)` with Settings' shade; the stick scrolls it ("account") wherever the pointer is.
- **#45 change.** `input/ControllerIdle` (pure): hide after `IDLE_MS` 4000 with no click (`ButtonBits.AllButtonClickMask`) and no controller moved past 3 cm or 8° from where it came to rest; a controller first seen counts as movement. `ControllerInputSystem` feeds it every frame from every active controller and calls `AvatarSystem.setShowControllers` and `setShowHands` when the answer changes. Setting `hide_controllers` (default on), Settings card "Controllers". Debug: `controllers`, `hide-controllers on|off`.
- **On the headset after your sign-in (10:43 to 10:45).** Your own session in the log: `controllers hidden: left alone 4 s` and `controllers shown` in turn; `Navigate(page=Account)--> Watching(…, Account over it)` and B back to the video; details and 29 related loaded; no failed request; `tokens.bin` still there. The agent then: `goto search apollo 11 moon landing`, `open 2`: `details loaded: comments on, related 30`, `up next: … related 30 in 1 pages`; back to Home.
- **Checks.** `gradlew :youtube:test :app:testDebugUnitTest :app:assembleDebug`: pass, 377 app tests (new: `ControllerIdleTest` 10, seven reducer tests for #43, the "other pages leave" test now uses Network), `AuthTest` 8 (new: eight threads, one refresh; a good token is not refreshed). Headset: version 8 debug installed 10:24; with the controllers on the desk the log said `controllers hidden: left alone 4 s` four seconds after launch.
### 2026-12-22 — Version 7 committed, pull request #41, both builds installed on the headset

Your word: "Go ahead and commit, push, and PR. Deploy both the debut and release builds."

- **Commit** 9388d76 on `issue-40-playlists-while-watching`, 15 files: issue #40, resume where the red bar ends, "Try now" on the R29 wait; `appVersion` 6 to 7. Before staging, the change was searched for tokens, e-mail addresses, the account's handle and local addresses: none added. The bench's Home capture stays in the git-ignored `youtube-cli/captures/`.
- **Pushed**, and **pull request #41** opened to `main`, naming version 7 and closing #40. Not merged.
- **Builds:** `gradlew :app:assembleDebug :app:assembleRelease` from the committed tree (clean): BUILD SUCCESSFUL.
- **Installed:** checked first: the release app was not running; the debug app was playing a video (installed over at your word). `adb install -r` of both: Success. `com.questtube` and `com.questtube.debug` read versionCode 7, versionName "7", updated 14:33:14 and 14:33:23. The debug app was reopened: Home, signed in. The release app was not opened.
- **Not seen by the agent on the headset:** "Try now" pressed during a real R29 wait, and anything in the release app. **Your word afterwards, 22 Dec 2026: "works perfectly."**

### 2026-12-22 — R29: "Try now" on the waiting page (version 7, same branch, nothing committed, not on the headset)

Your word, answering the R29 question: "add a button to the timeout countdown page to initiate a retry immediately."

- **Built:** `PlaceholderScreen(onWaitNow)` puts a "Try now" button under "YouTube needs a moment. Resuming at … in N s." `QuestTubeActivity.resumeNow()` makes the wait's one fresh lookup at once, at the place it was to resume (seeks made during the wait still count), and cancels the timed one. Only a press does it; nothing asks again by itself, so the R29 rule stands: a second refusal falls back to a lower quality, then "Couldn't continue" with Try again. Debug command `try-now`.
- **PC:** `:app:testDebugUnitTest :app:assembleDebug`: BUILD SUCCESSFUL, 0 failed.
- **Headset: not installed.** The debug app was playing CrCnStd7wnM, position moving (398 s, then 404 s five seconds later); the agent had left it on Home. Not touched.

### 2026-12-22 — Resume where the red bar ends (version 7, same branch, nothing committed)

Your word in chat: "if I click on a video who has a red line indicating how far I've previously played in that video, clicking that video starts it from 0:00 not where the red line indicates we stopped. Id expect it to resume where the red line left off."

- **Cause:** every YouTube video started at 0 (`startVideo(nowVideo, 0, …)`); the parsers kept the bar's percent and dropped the start point.
- **What YouTube sends** (TV captures, numbers only read): a part-watched `tileRenderer` carries `onSelectCommand.watchEndpoint.startTimeSeconds`, a search `lockupViewModel` the same under `rendererContext.commandContext.onTap.innertubeCommand.watchEndpoint`. It matches the bar (42% of 596 s → 255 s; 64% of 1122 s → 724 s); a 100% bar comes with none. The bar is never under 10% (2 s of 336 s shows 10%). A fresh Home capture from the bench (test account, one read, kept in the git-ignored `youtube-cli/captures/`) showed a 42% bar with **no** start point on a video watched in this app, and the test video watched here earlier today the same: YouTube takes our history reports for the bar but keeps no resume point from them.
- **Built:** `:youtube`: `VideoItem.resumeSeconds`, read by `TvFeedParser` and `LockupParser` (`WatchedPercent.resumeSeconds`). `:app`: `WatchProgress.resumeMs` (where a video left in this run starts: 0 for under 5 s, the last 10 s, live, unknown length), `WatchProgress.tileResumeMs` (YouTube's point, else bar × length; 0 for a bar of 10% or less without a point, a full bar, an unreadable length), `clockMs`. `QuestTubeActivity.resumeFor` picks: this run's point, else the pressed tile's, else the same video on the queue, the related list or any loaded page; a Short always 0. The start and its reason are logged under `QuestTube/Watch`. The `watched` debug command shows each marked tile's start.
- **PC:** `:youtube:test` and `:app:testDebugUnitTest`: BUILD SUCCESSFUL, 0 failed; new tests in `WatchedPercentTest` (2) and `WatchProgressTest` (7).
- **Headset, debug build, test account.** Home: tile 2 (29% bar, YouTube's point 304 s) started at 304 s ("YouTube's resume point"); tile 1 (42% bar of 35:41, no point) started at 899 s ("the tile's 42% bar"). Left and opened again, it started "where this run left it".
- **R29 met:** two of the three starts at 899 s were refused at once with HTTP 403 on the first byte range (`at byte 299762291 … media time 899 s`), and the existing recovery waited 61 s. The third played, first frame 1145 ms after start. The agent's two seeks made during those waits did not reach the resume point (the player is stopped while it waits), so the "left at" stayed 899 s. Question under "Waiting on you".

### 2026-12-22 — Issue #40: add to or remove from a playlist while watching (version 7, branch `issue-40-playlists-while-watching`, nothing committed)

Your issue: "While viewing a video, there's no way to add/remove the playing video from a playlist. The card on the left should have a bookmark icon that opens the Add/Remove from playlist list of selectable playlists."

- **Built:** `QtIcons.Bookmark`; `DetailsActions.onPlaylists`; the Watch later row of `VideoDetailsPanel` now holds the toggle and a bookmark `QtIconButton`. `PlaylistDialogView(inPanel = true)` fills the left card. `QuestTubeActivity.openWatchPlaylists()` opens `PlaylistEdits`' dialog for the video playing (refused for a media-server file and when the menus are not up); the left panel draws the dialog over the card. The rule for when a dialog stays open moved to `PlaylistEdits.dialogStays(from, to)`: before, any state change while watching closed it, and the position changes every second. `playlistChanged` sets the card's Watch later state after a write from the list, and the card reads what the list learnt when it knew nothing. New debug command `watch-playlists` (what the bookmark does). `appVersion` 6 to 7.
- **PC:** `gradlew :app:testDebugUnitTest :app:assembleDebug`: BUILD SUCCESSFUL, 353 app tests, 0 failed, 8 of them new in `PlaylistDialogStaysTest` (video plays on: stays; menus hidden, Settings over it, next video, leaving, signing out: closes; browsing: same page only).
- **Headset, debug build version 7, test account.** Checked first: neither QuestTube app was in front. Installed, launched, signed in, Home. `open 1`, `pause`, `menus`, then `watch-playlists`: the list opened over the left card with the video's title, Watch later and the test account's two playlists, none ticked (screenshot seen). Writes, each undone in the same run: Watch later on (card's engagement read `saved true`), off (`saved false`); a test playlist on, then off. The log reads "added to WL", "removed from WL", "added to PL…", "removed from PL…". Then 6 s of playback with the list open: still open; `b`: list closed, menus still visible. Screenshot after: the bookmark sits right of "Save to Watch later". Left on Home.
- **Not checked by the agent:** pressing the bookmark and the ticks with the controller, the stick over a long list, how the button reads.
### 2026-12-21 — Version 6 committed, pull request #39, release build installed on the headset

Your word: "looks good.  Commit, Push, and PR, deploy release version to headset".

- **Commit** bda5186 on `dlna`, 55 files (26 changed, 29 new): Phase 10, P10-0 to P10-7, with the folder-count fix; `appVersion` 5 to 6. Before staging, all 55 files were searched for tokens, e-mail addresses, the PC's name, the Jellyfin server's id and folder ids, and the key of the film you had playing: none. Captures stay git-ignored.
- **Pushed**, and **pull request #39** opened to `main`, naming version 6. Not merged.
- **Release build:** `gradlew :app:assembleRelease` from the committed tree (clean): BUILD SUCCESSFUL, `com.questtube` versionCode 6. Checked first: the release app was not running; the headset was asleep with the debug app still open behind. `adb install -r`: Success. The headset reports `com.questtube` versionCode 6, versionName 6, updated 2026-12-21 18:15:12 (it was version 5 of that morning). It was not opened: it is your account, and its sign-in is untouched by an update in place.
- **Left on the headset:** the release app at version 6, not started. The debug app (test account) untouched and still open, on the earlier version 6 build without the count fix.
- **Not seen by the agent on the headset:** the count fix (Genres tiles, "Empty", Up next's "of"). It is tested on the PC and against Jellyfin from the bench. The release app's first scan will also be the first time the release build uses the network on your account's side: the Network page needs no account data and sends nothing to YouTube.
- **Still yours to judge**, under "Waiting on you": the counts on your Jellyfin, sound and sync, a Dolby film, a DTS or TrueHD film, 4K HDR, posters, typing an address with the headset's keyboard.

### 2026-12-21 — Folder counts on Jellyfin (version 6, branch `dlna`, nothing committed, not yet on the headset)

Your word: "works great. I've fixed the DNLA of the jellyfin, it shows up now. The item counts in the DNLA folder browsing is incorrect."

- **What the server sends, measured from the PC** (a throwaway script, counts only, no titles kept): each folder's stated `childCount` against the `TotalMatches` of browsing it. 158 folders three levels down, and twelve series down to their seasons: all agree except the two Genres folders, which state 0 and hold 18 and 25. Collections and Favorites state 0 and hold 0. Paging the largest folder end to end returned every entry once, all playable.
- **Fix 1, the tile's corner** (`lan/LanTiles.kt`, `lan/LanLibrary.kt`): a stated 0 is treated as "not counted", like a missing count. Such subfolders are asked for one entry each, whose answer carries the real total (checked on Jellyfin through the bench: `dlna browse … --count 1` says "of 18"; an empty folder says "of 0"). At most 8 a page; a page with more uncounted subfolders asks none and their tiles say "Folder". The corner reads "18 items", "1 item", "Empty" or "Folder". On Jellyfin this costs three small requests when a library opens.
- **Fix 2, Up next** (`ui/UpNextPanel.kt`, `QuestTubeActivity.kt`): "3 of 50" counted the files loaded so far. `LanLibrary.videoCount` now gives the folder's total less the entries seen that are not playable files (subfolders, music), until every page is in; then the list itself is the count. YouTube playlists are unchanged.
- **R44, seen at last:** Jellyfin offers a film as one resource, the file as it is (`video/x-matroska`), HTTP 206 with byte ranges. No converted copy was offered for the one film probed.
- **Checks:** `gradlew :dlna:test :app:testDebugUnitTest :app:assembleDebug :app:compileReleaseKotlin`: 28 and 345 tests, 0 failed (6 new: counts asked, a page full of uncounted folders, the file count before all pages, the corner's words, Up next's total). **Not checked on the headset:** the debug app was playing a film at 17:59 and 18:03, so the new build was not installed. Still version 6: nothing of version 6 is merged yet.

### 2026-12-21 — P10-1 to P10-7: local network media, the feature (version 6, branch `dlna`, nothing committed)

Your word: "Logged in. D14-17 Go with your best decision. No need for DTS/TrueHD at this time nor a JellyfinAPI, just browsing sources and playing files from them." D14 to D17 are closed in `02-open-questions.md` on that word.

**How it is built.** A folder's entries are mapped onto the feed's own tile types (a folder as a playlist tile, a file as a video tile), each under a made-up key, `lan:` plus 16 hex digits of a hash of the server's id and the entry's id. So the grid, the pager (the continuation is the start index, pages of 50), the per-page scroll memory, the play queue, Up next, autoplay, the skip trail and the watched marks are the existing ones. `Watching` holds the file beside that key (`lan: LanVideo?`), and the state refuses a file key without its file or a file under a YouTube id. `:app` reaches `:dlna` through `lan/LanLibrary.kt` (servers found and remembered, folders, what each key is); `lan/LanTiles.kt` and `playback/FileTracks.kt` are pure and tested.

**Checks on the PC.** `gradlew :dlna:test :youtube:test :app:testDebugUnitTest :app:assembleDebug :app:compileReleaseKotlin`: 28, 106 and 339 tests, all pass (the app had 274; 65 are new: `LanStateTest`, `LanLibraryTest`, `LanTilesTest`, `FileTracksTest`, `FrameRateMeterTest`, `NetworkPagesTest`). `youtube-cli doctor` after the network rule moved to all builds: all lines pass, 26 requests, 0 writes. Bench against the stand-in server: `dlna scan` finds it, `dlna browse` walks nested folders and a 3,240-entry folder by pages, `dlna probe` gets HTTP 206 with byte ranges.

**Checks on the headset** (debug build, 15:36 to 16:01, a stand-in server on the PC serving made-up test films, and AirScreen):

| Task | What was seen |
| --- | --- |
| P10-1 | No request to YouTube while files play: the app's count of requests to YouTube's API stood at 2 before and after four file sessions (play, menus, skip forward and back, autoplay to the folder's end, pause, leave), and at 13 before and after two more that followed a YouTube video. The YouTube video's own closing history report is the one request seen around them (12 to 13, on leaving the video). |
| P10-2 | The Network row is the ninth in the left menu and all nine fit (the last ends at 736 of 900 dp). Opening the page: "search sent 3 time(s) from 1 interface(s)", two servers listed by name. After a restart both showed at once ("2 remembered"). With the stand-in stopped, "Scan again" left it greyed, "Not answering", with Forget; Forget removed it. A wrong address: "No media server answered at that address." The right one: listed. |
| P10-3 | Folders and files as tiles with a folder or film icon where the picture would be; a folder's count on its corner. The 3,240-entry folder loaded in 65 pages at about 100 ms a page, and its last entry played. Scrolled to tile 121, played a file, came back: still there; left the folder and came back: still there. A folder that failed while the server was off loads by itself when opened again. |
| P10-4 | One session line per file. H.264 MP4 at 23.976 (72 Hz), 25 (100 Hz) and 30 a second (90 Hz), H.264 MKV 1920×816 (72 Hz, measured rate), HEVC MKV with Dolby 5.1 (100 Hz), an upright 1080×1920 file: all 0 frames dropped, first frame in 0.2 to 0.5 s (1.4 and 2.4 s with a Dolby track). The wide and the upright file, from a server that gives no size: "picture 1920x816 read from the file before the surface is attached", then one attach, then the first frame; the screen took the right shape (screenshots). A YouTube video after all this: resolved, played, details, related, history report, 72 Hz, 0 dropped. Plain http to youtube.com and google.com: refused before any request (`ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED`); to the PC: allowed. |
| P10-5 | Left panel: name, folder and server, File, Length, Picture, Sound (screenshots); the rate measured for an MKV shows there. Right panel: "Up next", the folder's name and "2 of 3", the playing one ringed, no Related. `skip 1` and `skip -1` moved through the folder; with Autoplay on, each file's end started the next and the last one's end started nothing. After a YouTube video, a file's panels show the file's facts and nothing of the video. |
| P10-6 | MPEG-2 picture: its message at once, nothing playing behind it (position stayed 0). DTS-only sound: stopped once with "It can play without sound."; "Play without sound" played it, 0 dropped. DTS with a Dolby track beside it: played the Dolby track with no message. Server stopped mid-film, then a seek past what was loaded: "Connection lost. Trying again…" after 8 s, tries at 2, 5 and 10 s, "The media server isn't answering." 49 s after the seek. Server started again during the tries: the film resumed at the same place. |
| P10-7 | `appVersion` 6; the debug build reports "version 6", installs and starts. |

**Found on the headset and fixed.**

- **Matroska states no frame rate**, so the display rate, which is chosen from it, stayed at 90 Hz for a 24-a-second MKV. `playback/FrameRateMeter.kt` now measures the rate from the times of the first 30 frames when the container gives none: "rate 72.0 Hz for 24.000 fps" 1.2 s after the start.
- **A server that is off took 35 s to show as that** on a seek past the buffer (Media3's defaults: 8 s to connect, four times over). Files now get 4 s to connect and one more try inside the player: 8 s.
- **A folder that failed to load said "Check the headset's connection"**: it now says "The media server didn't answer. Check that it is on, then try again."
- **"Try again" under a missing decoder** was pointless: removed for that message.

**Kept out of the log and off the disk.** A read of every log line the feature writes found three to tighten, all fixed before the last install (16:06): the player's trace file on the headset (`media-trace.txt`) named each request by the last part of its address, which for a file is its name, and now says "file"; two `:dlna` lines could carry an address inside another exception's message or the headset's own address, and now carry neither. A scan of the 55 changed and new files against the 500 titles in the captured listings, the PC's name and token-shaped text: no hits.

**The headset's tracking.** At 15:33, after the first install, the system would not start the app: "Can't Open App. Turn on tracking to use this app." The agent read the dialog with `uiautomator dump` and pressed "Turn On Tracking" with `adb shell input tap`. The app then started and tracked through the checks. Later launches needed nothing. This is in "Waiting on you".

**Not checked by the agent:** sound; HDR; posters from a server that sends them; typing with the headset's keyboard; the real controller on the new page; Jellyfin (its DLNA is not on); the release build (not built: yours to ask for).

**Left on the headset:** the debug build, version 6, on Home, signed in on the test account; Autoplay off as before; one server remembered (AirScreen). The stand-in server is stopped. Screenshots are in the git-ignored `captures/p10/`; the test films are in the session's temporary folder and not in the repo.

**Debug commands added:** `lan` (counts), `lan scan`, `lan add <address>`, `lan open <n>`, `lan forget <n>`, `lan tracks`, `lan url <address>`; `more` (the grid's next page); `grid <n>` (scroll to a tile); `requests` (how many requests have gone to YouTube). `tools/dlna/fake_server.py` now serves subfolders, and `--many N` adds a folder of N entries.

### 2026-12-21 — P10-0: DLNA proposal and spike (branch `dlna`, nothing committed)

Your word: "branch off of main and implement this plan. There is a DNLA server running on 192.168.1.10 I expect it to be able to browse." The plan is the one approved in plan mode: a proposal, then a spike, then stop. Full report: `planning/spikes/P10-dlna.md`.

- **Branch** `dlna` from `origin/main` at 22d2fd7 (pull request #38 merged). No upstream set. Nothing committed.
- **Proposal:** `planning/08-dlna.md`. Roadmap Phase 10 (P10-0 done, P10-1 to P10-7 not started). Decisions D14 to D17. Risks R38 to R47. Research notes in `06-research.md`. `AGENTS.md` and `README.md` name the new module.
- **`:dlna`** (new, pure Kotlin/JVM, OkHttp only): `Ssdp`, `DeviceDescription`, `ContentDirectory`, `Didl`, `DlnaClient`, `Xml`. `gradlew :dlna:test`: **28 tests, 0 failures** (7 of them against a media server the test starts on loopback, with real UDP and HTTP).
- **Bench:** `dlna scan [--host]`, `dlna browse`, `dlna probe`. Against a stand-in server (`tools/dlna/fake_server.py`, Python standard library, serving one public test video): found over multicast; listed; `probe` reads "HTTP 206, video/mp4, 53 MB, byte ranges honoured (seekable)"; a bad id reads "the server refused: 701 No such object".
- **Your Jellyfin (192.168.1.10): not browsable.** Jellyfin 10.11.11 answers on 8096. It does not answer the search. Seven DLNA addresses on it all return 404, while an open address returns 200 and a login-only one 401. The plugin is not loaded. Nothing was changed on it.
- **App, debug build only:** `CHANGE_WIFI_MULTICAST_STATE` and a network security rule in the debug manifest; `lan scan / find / browse / open / play / url` debug commands (`app/src/debug/.../lan/LanSpike.kt`, with an empty twin in the release source set); `PlaybackController.play` takes an optional size and logs each track and the audio decoder; `CodecProbe.logLocalMediaDecoders()`. The main manifest is unchanged.
- **Builds and tests:** `gradlew :dlna:test :youtube:test :app:testDebugUnitTest :app:assembleDebug :app:compileReleaseKotlin`: pass. `:youtube` 106 tests, `:app` 274 tests, 0 failures. `youtube-cli doctor`: all lines pass, 26 InnerTube requests, 0 writes.
- **Headset, discovery:** `lan scan` found two media servers in 3 s: the stand-in server and Skybox AirScreen on your PC. `lan scan nolock` found the same two, so the answers arrive without the multicast lock.
- **Headset, browsing:** AirScreen's root lists 11 entries; its "all videos" folder holds 3,240. It gives a MIME type and a size for each video and no length, resolution or thumbnail.
- **Headset, playback** (one session line each; file kinds only, no titles):

  | File | Video | Audio | First frame | Rendered / dropped | Seek to 5:00 |
  | --- | --- | --- | --- | --- | --- |
  | Public test MP4, 53 MB | H.264 1280×720, hardware | none | 633 ms | 3,078 / 0 | Seeks to 50:00 and 10:00 play on; the frame counter in a screenshot matched the position |
  | Your MKV, 1.64 GB | H.264 1920×1080, hardware | Opus | 419 ms | 428 / 0 | plays on |
  | Your WebM, 1.36 GB | AV1 7680×4320, hardware | Opus | 436 ms | 1,028 / **40** | plays on |
  | Your MP4, 5.13 GB | H.264 1920×728, hardware | AAC | 798 ms | 418 / 0 | plays on |
  | Your MKV, 4.52 GB | H.264 1920×1080, hardware | Opus | 375 ms | 534 / 0 | plays on |
  | Your WebM, 10.37 GB | VP9 3840×2160, hardware | Opus | 328 ms | 536 / 0 | plays on |

- **Decoders (Quest 3, from the decoder list):** hardware H.264, HEVC, AV1, VP9. Software MPEG-4 part 2 and VP8. **None for MPEG-2 or VC-1.** Sound: AAC, MP3, Opus, Vorbis, FLAC, Dolby Digital, Digital Plus and Atmos. **None for DTS, DTS-HD, TrueHD, AC-4.**
- **The network rule:** plain http to a Google host is refused (`ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED`); plain http to the LAN plays. YouTube after the change: `play 9bZkp7q19f0`, VP9 1920×1080 hardware, first frame 392 ms, 276 frames, 0 dropped.
- **Not checked:** your Jellyfin's listings; `findAt`'s Jellyfin path against a real Jellyfin; any Dolby, HEVC or HDR file actually playing (none was among the files tried); sound itself (the agent cannot hear); the display rate following a file (the spike plays outside `Watching`, where the match happens).
- **Found on the way:**
  - The debug app signed itself out. Signed in at the 14:58 start; token file gone and a sign-in code on screen at 15:00:20, after the second `adb install -r`. The app deletes the token only on `invalid_grant` or sign-out; the log before 15:00:19 had rolled, so the refusal was not seen. Cause unproven.
  - The wide file (1920×728) made the curved screen rebuild under the running decoder; it carried on this time (R42).
  - A grep the agent ran printed two of your library's titles into its own tool output. They are in no file in the repo, in no log entry here, and the raw listing is in git-ignored `captures/`.
- **Sent where:** YouTube: one signed-out lookup of the test video and about 11 s of its stream, plus `doctor`'s 26 reads on the bench account. Google: one device-code request at the signed-out start. Your network: about ten searches, about fifteen `Browse` requests to AirScreen, parts of five of its files, and read-only GETs to the Jellyfin machine (listed in the report). No writes anywhere.
- **Left on the headset:** the debug app (version 5 with the spike's code) in front on the sign-in page, signed out, nothing playing. The release app (version 5) not opened, not reinstalled. The stand-in server on the PC is stopped.
- **Stopped here**, as the plan says: no release build, no pull request, no version change.

### 2026-12-21 — Version 5 committed, pull request #38, release build installed on the headset

Your word: "approved. commit, push, PR, and deploy release".

- **Commit** cbe7bb9 on `issues-35-36`, 34 files: issues #35, #36 and #37, the paid-film filter, the title above the progress bar, `appVersion` 4 to 5. The diff was searched for tokens and account details before it was staged: none. The ID of the video you had playing was taken out of this file first. Captures stay git-ignored.
- **Pushed**, and **pull request #38** opened to `main`, naming version 5. Not merged.
- **Release build:** `gradlew :app:assembleRelease`: BUILD SUCCESSFUL, version 5. The release app was not running and not in front (checked first). `adb install -r`: Success. The headset reports `com.questtube` versionCode 5, versionName 5, updated 2026-12-21 09:57:47 (it was version 4 of 20 Dec). It was not opened: it is your account, and its sign-in is untouched by an update in place.
- **Left on the headset:** the release app at version 5, not started; the debug app (version 5, test account) in front, where it was.
- **Still yours to judge**, under "Waiting on you": the keyboard's own Enter key and the filter buttons under your pointer (you said "works as expected"), the watched bar's thickness, the title's size over a bright picture, and whether free-with-ads films should go too.

### 2026-12-21 — The video's title above the progress bar (version 5, same branch)

Your request: "above the progress bar, can we put the video title? So that when the progress bar is shown it shows the title without having to open the info card?" Nothing is committed.

- **Built.** `ui/TransportBar.kt`: a `title` line above the seek bar, in the type of the times (32 sp, soft shadow, no card), one line, cut with an ellipsis. Its 44 dp are kept while the title is not known, so the bar does not jump when it arrives. The title is the one the info card shows (`playingTitle()` in the activity, from the video's details), so it costs no request. The bar grew from 180 dp to 232 dp, and the transport panel from 1.52 m to 1.64 m (`ScreenLayout.TRANSPORT`) so the tallest settings menu still opens above it; the panel is see-through and anchored at its foot, so the bar's buttons stay where they were. `03-architecture.md` section 6's table says so. Debug: `bar-title` reports it.
- **Checks on the PC:** `gradlew :youtube:test :app:testDebugUnitTest :app:assembleDebug`: BUILD SUCCESSFUL. `:youtube` 106 tests, `:app` 274 (4 new, `TransportBarTitleTest`, in a box the size of the panel: the title sits just above the seek bar and starts at its left end; a very long title stays one line and ends inside the bar; the seek bar does not move when the title arrives; the four-row quality menu still fits above the title, inside the panel), 0 failed.
- **Headset, debug build, test account:** `open 3` on Home, menus up: `bar-title` answered with the stream's title and the screenshot shows it on one line above the red bar, over the picture (`captures/issues-35-36/bar-title-left.png`, git-ignored). That video was a live stream; a long title's "…" and the title with the settings menu open were not looked at on the headset.
- **A slip:** the debug app was playing a video (menus hidden) when the agent reinstalled the build; the state was printed and not read before the install. Told you above.
- **Sent to YouTube, test account, read-only apart from the usual history reports:** Home once at the relaunch, one Home live stream played about 40 seconds, and one bench `next` for that stream, fetched to read the film tiles seen in its Up next (all free with ads).
- **Left on the headset:** the debug build with all of version 5's work (installed about 09:52:50), on Home. Your release app is still version 4 and was not opened.

### 2026-12-21 — Paid films are left out of every list (version 5, same branch)

Your question after #37: "Is it possible to filter out all purchasable content like movies and films you have to purchase? I never want to see any of that." It is, and it is built. Nothing is committed.

- **How YouTube marks them** (`06-research.md`): every film or show from its shop carries a commerce badge, whose words say "Buy or rent", "Buy", "Try now" or "Free with ads". Found with two read-only requests on the test account: a TV `search` for a film's title and a TV `next` for a film's trailer; an older `next` capture already in `captures/` had the same badge.
- **What the app did before:** search already dropped them, half by accident (a film's search entry is a type the parser does not know, and a film's poster tile has its title where the parser does not look). An ordinary film tile, the shape Up next uses, was listed like any video.
- **Built** (`:youtube` only): `PaidContent.isPaid` in `feeds/FeedModels.kt`, asked by `TvFeedParser.tile` and `LockupParser.lockup`, so it covers Home, Subscriptions, History, playlists, channels, Up next and search. A commerce badge hides the item unless its words are "Free with ads" or "Free"; words not seen before count as paid. The badge's style decides, not its words alone, so a video is not hidden for being called "Buy or rent". No setting: you said never. `00-requirements.md` BRW-6.
- **Checks on the PC:** `gradlew :youtube:test :app:testDebugUnitTest :app:assembleDebug`: BUILD SUCCESSFUL. `:youtube` 106 tests (6 new, `PaidContentTest`), `:app` 270, 0 failed. Every saved capture run through the parsers once (a throwaway test, removed): the film search has 19 paid entries and none is listed; the three free-with-ads film tiles in the two Up next captures are still listed; no other capture has a commerce badge, and their counts are unchanged.
- **Not shown:** a paid film on a page of the app before the change, and gone after. The test account is not offered one outside search.
- **Headset:** debug build reinstalled (09:42:20), relaunched, on Home with 20 videos, signed in to the test account. Your release app is still version 4 and was not opened.
- **Sent to YouTube, test account, read-only:** the two bench requests above, and Home once at the relaunch.
- **A slip, put right:** while tidying the two new captures the agent moved twelve older files out of `youtube-cli/captures/` into `captures/`, then moved them back. Both folders are git-ignored; nothing was overwritten or lost.

### 2026-12-21 — Issue #37: watched marks on the video tiles (version 5, same branch)

Your issue: "Need indication on the video tiles of watch progress or at least 'has been watched'… something to indicate I've already seen this one." Your word on #35 and #36 came with it: "works as expected. One last issue has popped up. go ahead and fix it on this branch." So this is on `issues-35-36`, still version 5. Nothing is committed.

- **Where the figure comes from.** YouTube already sends it with every tile: the captures of 17 and 18 Dec hold it for History, Watch later, Subscriptions, related videos and search (`06-research.md`). The parsers did not read it. No new request is made for it.
- **Built.** `:youtube`: `VideoItem.watchedPercent`, read by `TvFeedParser` and `LockupParser` (`WatchedPercent`). The bench's lists print "watched N%". App: `state/WatchProgress.kt` (the rules), `WatchedMark` in `ui/FeedGrid.kt` (the bar and the word), on grid tiles and Up next's rows. The activity keeps the percent of each video left in this run (`watchedHere`), because a list on screen was loaded before the video was played; a tile shows the larger of that and YouTube's. Debug: `watched` reports the marks on the page showing. `00-requirements.md` BRW-5 and `03-architecture.md` section 8 say so.
- **Checks on the PC:** `gradlew :youtube:test :app:testDebugUnitTest :app:assembleDebug`: BUILD SUCCESSFUL. `:youtube` 100 tests (3 new, `WatchedPercentTest`: both shapes, no bar means no figure, never over 100). `:app` 270 tests (12 new: `WatchProgressTest` 6, `WatchedMarkTest` 6 on the grid's real tile at its real width: no mark on an unwatched video, a 40% bar is two fifths red and sits under the duration, a watched one says "Watched" left of the duration, a figure from this run shows on a list loaded before, the larger figure wins, a 1% bar is still wide enough to see), 0 failed.
- **Headset, debug build version 5, test account:**
  - History: `watched` answered "15 of 15 videos marked (15 by YouTube…)", from 10% to 100%. Screenshot: a red bar along the foot of each thumbnail, and "Watched" bottom left on the one at 100%, clear of its duration (`captures/issues-35-36/watched-history-left.png`, git-ignored).
  - Subscriptions: 5 of 15 marked by YouTube. Home: 0 of 20.
  - From this run: `open 1` on Home played its first video for about 21 seconds of 8:01, then Back: the log read "left at 4%, marked 4% watched" and `watched` "1 of 20 videos marked (0 by YouTube, 1 from this run)". Screenshot: that tile alone has the bar (`watched-here-left.png`). The red part at 4% was thin, so it is now never drawn narrower than 6% of the thumbnail; that last change is tested on the PC and installed, and not screenshotted again.
- **Not seen by the agent:** the marks on Up next's rows on the headset (the same drawing, with smaller type), a video watched to its end from here, and anything on your own account.
- **Sent to YouTube, test account, no writes beyond the usual history reports:** Home at each launch of the debug build, History and Subscriptions once each, and one Home video played for about 21 seconds, which is now in the test account's history.
- **Left on the headset:** the final debug build (installed 09:29:45) in front on Home. Your release app is still version 4 and was not opened.

### 2026-12-21 — Issues #35 and #36: Enter in the search box; search filters (version 5)

Two GitHub issues of 21 Dec 2026. Branch `issues-35-36`, from `main` (b19a0c7, pull request #34 merged). Nothing is committed.

- **#35, cause.** "You have to click on a search suggestion. Hitting Enter on the keyboard does not start the search." Read from the UI Set 0.15.0 class: the search bar is a text field of several lines, it names no action for the keyboard's Enter, and its only submit hangs on the "done" action. So a keyboard is told nothing (action 0) and its Enter either types a line break into the query or sends an action the bar does not listen for. The bar has no parameter for either. The debug `enter` command never went through the bar, which is why this was not caught in Phase 4.
- **#35, fix** (`ui/SearchPage.kt`), three ways in, one way out:
  - The field's connection to the keyboard is wrapped (`SubmitOnEnter`, Compose's `InterceptPlatformTextInput`): the keyboard is told this is a one-line search field, and any action it sends for Enter starts the search.
  - A line break arriving in the text is taken out and starts the search.
  - The Enter key itself is taken at the bar and acted on at its release.
  - The search starts and the keyboard goes away. An empty bar searches nothing. The bar stays the UI Set's.
- **#35, found on the headset and fixed.** The first version acted on the key's press. With the same words already searched, the bar gave up the focus and the key's release went to the first filter button, which was pressed: the log showed "search filters relevance/vr180/any" that nobody asked for. Acting on the release, with both halves of the press taken at the bar, ended it.
- **#36, what YouTube offers.** From YouTube.js's current source and tried on the bench (`06-research.md`): the TV search honours the filter. Order: relevance or popularity only. Upload date: today, week, month, year. Features: VR180, 360°, 3D, live, 4K, HDR, and others not shown (HD, subtitles, Creative Commons, location, purchased). The old order by upload date is ignored: the same request came back in relevance order.
- **#36, built.** `:youtube`: `SearchFilters` (sort, format, uploaded) builds the request's `params`; `search(query, continuation, filters)`; 2D is applied to each page there. Bench: `search QUERY --sort … --format … --uploaded …`, and `--params RAW` to try a hand-made filter once. `doctor` has a new line, "search filters". App: `Page.Search(query, filters)`, `Intent.Refine`, `ui/SearchFilterBar.kt`, the filters at the head of the results grid and under the bar before a search. Debug: `search-filter` reports, `search-filter popularity vr180 week` / `2d` / `anytime` / `none` sets. `03-architecture.md` section 8, `00-requirements.md` EXT-1 and `06-research.md` are updated.
- **Checks on the PC:** `gradlew :youtube:test :app:testDebugUnitTest :app:assembleDebug`: BUILD SUCCESSFUL. `:youtube` 97 tests (9 new, `SearchFiltersTest`: each filter is YouTube's own value, a plain search is the request it always was, a next page sends only its token, 2D asks for everything and makes no extra request). `:app` 258 tests (13 new: `SearchPageTest` 10, on the real UI Set bar at the page's real size, and 3 in `ReducerTest`), 0 failed.
  - **The three Enter tests fail on the old code** (run with the two fixed places put back, then restored): the keyboard was told action 0 where 3 (search) is expected, a typed line break searched nothing, and the Enter key searched nothing.
  - One test, `theEnterKeyPressesNothingElse`, passed before its fix too: the PC does not hand the focus on as the headset does. It guards the rule; the headset showed the fault and its end.
  - Every filter button is inside the page's margins at full size and no label is cut short, before a search and over the results.
- **Bench, test account, one request at a time, seconds apart, 0 writes:** "waterfall" with VR180: 20 of 20 badged VR180. 360°: 19 of 19. Live: 20 of 20 live. Popularity: 604M views downward. Today: videos 13 and 22 hours old. Popularity with VR180, two pages: 40 of 40 VR180. The old upload-date order (`--params CAI%3D`): relevance order, so not offered. Eight search requests. Then `doctor` once: all 22 lines pass, 26 requests, 0 writes; "search filters: VR180 filter: 19 of 19 results are VR180".
- **Headset, debug build version 5, test account.** The headset was awake on its charger at Home with no QuestTube app in front. Installed over version 4 (`adb install -r` Success, sign-in kept), started without a crash.
  - Filters: `goto search waterfall` loaded 20; `search-filter vr180` replaced the page (the stack stayed Home > Search) and loaded 20; `search-filter popularity` the same. Screenshot: both rows under the bar, Popularity and VR180 wearing the red bar, every tile badged VR180 (`captures/issues-35-36/filters-1-left.png`, git-ignored). `search-filter relevance 2d` on "waterfall vr": 5 videos over two pages, end of results. Back twice returned to Home. A fresh search page then showed the filters last used, before any search (`search-empty-left.png`).
  - Enter: a tap sent to the bar brought the keyboard up; " vr" typed from the PC made the bar "waterfall vr"; the Enter key started the search for it with the filters kept, and the keyboard went down. With the bar focused, the headset's own record of the field read `inputType=0x1 imeOptions=0x2000003`: one line, Enter is "search". A second Enter on the same words: keyboard up, then down, filters unchanged, nothing new asked of YouTube.
- **Not proven by the agent:** the Enter key of the headset's on-screen keyboard (the agent cannot press it), the filter buttons under a real pointer, and how the two rows look from your seat.
- **Sent to YouTube, all on the test account, no writes:** the bench's requests above; on the headset, Home at each of two launches, about ten searches, and a few suggestion requests while " vr" was being typed. No video was played. Nothing on your own account.
- **Left on the headset:** the debug app in front on Home, filters cleared. Your release app (version 4) was not opened; its process was already running in the background and was left alone.

### 2026-12-20 — Settings over a video: the stick scrolls the page, and the video sits a centimetre behind it (version 4)

The owner's report from the release build (version 3): "when the settings are being shown over a video, the thumb stick up/down needs to switch to scrolling from zooming" and "The tilt up/down buttons take 2 clicks (one to focus it, the second clicks it) and this should only take one click." Pull request #33 was merged by then, so this is a new branch, `settings-over-video-fixes`, from `main` (2ac3b75), and version 4.

- **Cause, as far as it can be read without a controller.** Screen UI and Screen video were two panels in exactly the same place. Until issue #30 only one of them was ever on show; with Settings (or the sleep timer's dialog) over a video both are, and the pointer has to pick one. The layers' order (UI 2, video -1) decides what is drawn in front, not what the pointer hits. A pointer that lands on the video panel gives the page no hover, so the stick finds no list under it and moves the screen, and a press there does not reach the button. Each tilt step moves the screen, which may hand the pointer back to the video: that would be why the tilt buttons took two presses every time and other buttons did not. That last step is the agent's reading, not a measurement.
- **Fix 1, the stick.** With Settings over a video the forward/back axis scrolls Settings wherever the pointer is and never moves the screen (`ListFocus.always`). A grab still moves the screen. While browsing, the rule is as it was: a list under the pointer scrolls, elsewhere the screen moves.
- **Fix 2, the pointer.** The video now sits one centimetre behind the page (`ScreenLayout.VIDEO_BEHIND`), so the page is the nearer panel wherever both show.
- **Tried first and thrown out:** `IsdkSystem.setPanelCollisionPriority`, which the 0.15.0 reference offers for panels "at the same depth". Called for the rig's six panels each time the panels on show changed, its first call passed and its second, a second after launch, aborted the app inside `libMetaSpatialSDKIsdk.so` (SIGABRT, no message; the crash put the owner's release app back in front). Not used; `03-architecture.md` 6.3 says so.
- **Checks:** `:app` 245 tests, 0 failed (5 new in `ListFocusTest`; `ScreenLayoutTest` now holds the video 5 to 20 mm behind the page, flat and curved). Debug build version 4 on the headset, test account, at the owner's word ("Yes, go ahead") over the release app: launched without a crash; test video playing, Settings over it: "the stick scrolls settings wherever the pointer is (0 of 869 px)"; `depth -1` held 1.2 s: "869 of 869 px", screen still 3.87 m; `depth +1`: back to "0 of 869 px", screen still 3.87 m; the position went from 5.3 s to 19.9 s meanwhile. Settings closed with Back: "the stick scrolls only a list under the pointer", and `depth +1` then moved the screen (3.87 m to 5.85 m, and back). Screenshot of Settings over the playing video on the curved screen: cards, top bar and the dimmed picture behind, as before the depth step (`captures/settings-over-video/`).
- **Not proven by the agent:** that a press on "Face up" or "Face down" lands first time; no debug command points a controller. The owner tried the debug build: "looks great".
- **Requests:** Home on the test account at one launch (the crashed launch may have sent it once more); test video `9bZkp7q19f0` opened once, about a minute, in the test account's history. Nothing written. The headset is left with the debug app in front on Home.
- **Then, the owner's word: "looks great. commit push and PR", and "install release".** One commit on `settings-over-video-fixes` (447cfa0, 8 files), pushed; pull request #34 to `main`, naming version 4. `gradlew :app:assembleRelease` from the committed tree (clean): `app-release.apk`, 97,225,009 bytes. `adb install -r` Success; `com.questtube` reads versionCode 4, versionName "4", updated 17:10:06 (was version 3, 15:07:18). The debug app was in front before and after; the release app was not opened.

### 2026-12-20 — Issues #29 to #32: sleep timer, Settings over a video, pointer reach, the screen faces your head (version 3)

Four GitHub issues of 20 Dec 2026. Branch `issues-29-32`. Nothing is committed.

**Later the same day, after the owner tried the debug build:** "Nice interface, good decisions. Need the flashing to be red, brighter, and with no fade, we want it to be violent to waken user. Sound for alarm was a good pick too." The flash was a warm light swelling to half of white once a second. It is now the whole dome full red (the shader puts red in the sky's place instead of adding light, and no longer eases it away at the horizon), all or nothing, lit from the first frame, 250 ms on and 250 ms off (`AlarmFlash`, `questtube_sky.frag`). Two flashes a second is the agent's choice; three is the ceiling, held by a test. The icon's own pulse and everything else are as they were. Checks: 239 app tests, 0 failed (the two flash tests rewritten); debug build installed over the last (sign-in kept), `sleep start 2` on the Moonrise sky, six screenshots at uneven intervals: four with the left eye's mean colour (165, 10, 9) and 58% of it pure red (the rest is the screen, the floor and the lens edge), two with the plain sky at (32, 42, 51). `captures/issues-29-32/flash-red-lit.png` and `flash-red-dark.png`. A first batch of eight screenshots, each taking a steady 5 s, all fell on the dark half; uneven gaps fixed that. The alarm went off twice on the headset for this, about 45 s and 25 s, while it was awake and being moved.

**Then:** "can we make the alarm louder? about 50% more volume?" The first alarm was a plain tone at 0.8 of full scale, so there was no room to turn it up by half. Each note is now pushed to 2.2 times the ceiling and flattened there, at 0.95 of full scale (`SleepAlarmTone.DRIVE`, `PEAK`): the level over a beep is 1.50 times the first alarm's, and the flattening adds overtones near 3 to 4 kHz, so it is harsher too. The beeps, their rhythm, the soft 8 ms edges and the 12-second rise are as they were. Checks: 240 app tests, 0 failed (a new one measures each beep at 1.47 to 1.53 times the first level; the peak and click tests moved to the new numbers); debug build installed, sign-in kept; `sleep start 2` logged "alarm sound started" at zero, `dumpsys audio` listed our player "usage=USAGE_ALARM … state:started", and the icon press logged "alarm sound stopped" 2.4 s later. How loud it is to the ear is the owner's to judge. Found on the way: `dumpsys audio` has the alarm's volume "aliased to: STREAM_MUSIC" with the speaker at 2 of 15, so the alarm is as quiet as the owner keeps videos; see "Waiting on you".

**Then, the owner's word: "works great. Commit push, pr and deploy release".** One commit on `issues-29-32` (03e1e9d: 31 files, the 25 changed and 6 new), pushed; pull request #33 to `main`, naming version 3. `gradlew :app:assembleRelease` from the committed tree (clean): `app-release.apk`, 97,225,009 bytes. `adb install -r` Success; `com.questtube` reads versionCode 3, versionName "3", updated 15:07:18 (was version 2, 19 Dec 21:09:56). The debug app was in front before and after and was left alone; the release app was not opened. Merging is the owner's.

- **Checks run, all on the final code:** `gradlew :app:testDebugUnitTest :app:assembleDebug :youtube:test`: BUILD SUCCESSFUL, 239 app tests and 88 `:youtube` tests, none failed. Shaders compiled. Debug APK 139,982,004 bytes, installed on the headset (`com.questtube.debug` reads versionCode 3).
- **New and grown tests:** `SleepTimerTest` (10), `SleepAlarmToneTest` (6), `SleepTimerControlsTest` (16, Robolectric, at the panels' real sizes), and additions to `RigPoseTest` (14), `GrabDragTest` (11), `ScreenLayoutTest` (18), `ReducerTest` (40), `EnvironmentCatalogTest` (19), `EnvironmentControlsTest` (12).
- **#31, cause.** Not the sky (500 m away). The app's input is the SDK's Interaction SDK system; its scene pointer distance defaults to 5.0 m (read from the 0.15.0 class, and the reference page for `IsdkSystem.setScenePointerDistance`: "the maximum distance for scene pointer interactions"). The screen's farthest distance is 8 m. Fix: `ScreenPlacement.POINTER_REACH_METERS = 12`, set at start. On the headset the app logged "pointer reach 12.0 m (was 5.0 m), through IsdkSystem". `ScreenLayoutTest` holds the reach a metre past the farthest corner of any panel at 8 m, flat and curved. **Not proven:** a click at 8 m. A made-up controller entity was tried for this and the SDK's input did not pick it up; that code was removed. The debug command `pointer <metres>` sets the reach, so `pointer 5` brings the fault back for comparison.
- **#32, cause and fix.** The screen rode a sphere about a fixed point 1.5 m up at the room's origin; the architecture already said "centred on your head". Now the centre is your head (`scene.getViewerPose()`) as a grab passes its dead zone, and at Recenter; the pose is re-described about it, so nothing jumps and the screen turns to face you. On the headset (it lay on a desk, its position tracked at 1.20 m up, 0.53 m forward): before, "facing off by 6.0°"; after a grab, "about -0.02, 1.20, 0.53, facing off by 0.0°", measured from the rig's real transform; a further drag of 20° and 15° kept 0.0°; tilt 6 read 6.0° off, tilt -4 read 4.0°; Recenter read 0.0°. Tilt is saved with the pose (`screen_tilt`, `screen_centre_x/y/z` in the screen's preferences).
- **#30.** `Watching.overlay`; the reducer keeps the video on `Navigate(Settings)`. On the headset: position 5.9 s, then 10.8 s and 14.8 s with "Settings over it"; B, Back and the cog each closed it and the state stayed `Watching`. Seen: the cards over the dimmed, moving picture, top bar above (`captures/issues-29-32/f-settings.png`, not committed).
- **#29.** On the headset: a 6-second timer (`sleep start 6`) rang 6.06 s later; `dumpsys audio` listed our player "usage=USAGE_ALARM … state:started", and none after the icon press; the sky dark with stars in one screenshot and lit warm in the next (the first flash, since replaced: see below); with a video playing, "video paused at 41742 ms", the position held, then "alarm stopped at the icon; timer started again for 6 s, video resumed" and the position moved on. The dialog over a playing video: position 29.9 s to 33.8 s with it open. Back closed the dialog and left the page. Seen: the dialog, the red icon and "24:53" under the clock while counting down, "Counting down: 24:53 left." and "Cancel timer" in the dialog, the pulsing red disc and red "0:00" while going off (`captures/issues-29-32/`).
- **A bug the tests caught before the headset:** the countdown's label called itself for ever (an instance method and a companion method of the same name); `SleepTimerTest` failed with a stack overflow and it was fixed.
- **Found on the headset and fixed:** a black scrim over the video dimmed it less than drawn. The headset blends layers in linear light: 60% black left 65% of the level on a paused frame (140 → 91, 207 → 136). `Qt.overVideoAlpha` corrects it; the same measurement then gave 0.40 (238 → 95, 225 → 89).
- **Sent to YouTube and Google:** one device-code request and its approval (yours); the Home feed on the test account at each of four launches; one test video (`9bZkp7q19f0`) opened twice on the test account and played about a minute and a half in all, so it is in that account's history. No likes, saves or subscriptions. Nothing on your own account.
- **Headset:** your release app was in front; closed at your word to run the debug app. Not measured on the charger for performance (no performance numbers were taken).

### 2026-12-19 — Environments approved: "runs great. push commit and pr. deploy release"
- Your word after looking at the new Stars in the debug build. It closes Phase 9's headset checks for step 1, the new star points included. The agent has still not seen the star points on the headset and has not measured their frame cost; that rests on your word.
- Last checks on this code: `:app` 184 tests and `:youtube` 88, 0 failed; debug build builds and is the one you looked at (installed 20:56).
- **Commit and pull request:** one commit on `environments` (5a917db, 50 files), pushed, pull request #28 to `main`, which says this is version 2. The first push was refused (HTTP 401 part-way through the upload); it went through with a larger send buffer for that one command (`git -c http.postBuffer=…`). No setting was changed. `.gitignore` gained `__pycache__/`.
- **Release:** `gradlew :app:assembleRelease` from the committed tree (clean): `app-release.apk`, 97,159,413 bytes, `com.questtube` versionCode 2. It carries the four skies and the star file and none of the test pictures. `adb install -r` Success; the package reads version 2, updated 21:09:56 (was version 1, 14:18:12). The debug app was in front at the time and was left alone; the release app was not opened.

### 2026-12-19 — Stars drawn as points of light (not yet seen on the headset by the agent)
- Your word: "Higher quality starfield would be nice, but al lcan stay. performance was fine. carry on". All five environments stay (D11 closed).
- **Why the old stars were soft:** they were part of the sky's 4096-wide picture, about 11 pixels to a degree. The headset shows about twice that, so every star was a blur a few pixels wide. An 8192-wide picture would fix it at the cost the spike measured (a quarter-second hitch on loading and about 100 MiB more).
- **What changed:** the stars you can pick out are no longer in the picture. `tools/environments/make_stars.py` now writes two files: `stars.jpg` (the band of faint light and a dust of 90,000 very faint stars, where being soft suits them) and `stars.bin` (30,514 stars above the horizon: direction, colour, size). The app draws each as a small square facing you (`scene/StarPoints.kt`, pure Kotlin) and the new shader `questtube_stars` works out a round point of light in it, so it is as sharp as the display. Brighter stars are wider and the brightest few dozen have a soft glow. The light is added to the sky behind (`BlendMode.ADDITIVE`, no depth written), so close stars both show. The stars take the sky's dimming, horizon fade, tilt and turn.
- `EnvironmentSpec.stars` names an environment's star file; only Stars and the debug Test grid have one. A missing or bad star file leaves the picture alone, with a warning. `StarField` in `scene/Environment.kt` builds the meshes once (two, of at most 16,000 stars) and keeps them.
- **Checked on the PC:** `:app` 184 tests, 0 failed (new `StarPointsTest`, 9: the file is read back and anything else refused; each star is a square of the size the shader expects, flat to the line of sight, also straight overhead; colour and size reach every corner; the shipped `stars.bin` and the test stars are sound). Debug build builds: 139,228,300 bytes. Assets: `stars.jpg` 662,985 bytes (was 1,344,147) plus `stars.bin` 854,400. `tools/environments/preview_stars.py` draws a view at the headset's 20 pixels to a degree with the shader's arithmetic written out a second time; new beside old, the new stars are points and the old ones blobs (looked at, not kept).
- **Not checked, because the headset could not be used:** at 20:50 it was asleep. One wake key press brought it up showing its own "Finding position in room" notice over passthrough (the room was dark). The debug build installed (`adb install -r` Success, version 2, 20:56) and the first start answered `env test` with "26 stars built" and no crash, but nothing of the app could be seen, and after the reinstall the app would not come to the front at all. So these are **unverified on the headset**: that added light draws as expected over the dome and behind the screen and floor; that colour and size arrive in the corners as packed (the shader reads the raw `color` input); the turn direction used by `env-yaw`; the frame cost of the 30,514 small squares (expected small: they cover little). The debug Test grid now carries 26 test stars on its grid crossings (`make_test_stars.py`) to check all of this in one screenshot.
- The screenshots of the tracking notice showed your room and were not kept.
- **Left on the headset:** asleep, as found. The debug app was stopped (the agent had started it), and its saved environment put back to Stars, which is what it was showing when the agent arrived (the agent's `env test` had changed it; edited in the app's own settings file, nothing else touched). Signed in to the test account still. The release app was not touched: version 1, 14:18:12.
- Nothing sent to YouTube in this entry beyond what the app does on starting signed in (its Home feed, once or twice).

### 2026-12-19 — Phase 9: the checks that waited on a sign-in; your word "Working as intended"
- You signed "QuestTube debug" in again (`accounts`: the test account, as `.questtube/config.json` names it) and tried the environments. Your word: "WOrking as intended." When the agent looked, you had Test grid 8K chosen from the Settings card and the sky at 50% while a video plays.
- **Top bar and Settings on the headset (P9-3):** `planning/spikes/img/P9-settings-top-bar.jpg` (the Environment card with all seven debug entries, the chosen one marked; the icon between Home and the cog) and `P9-menus-over-stars.jpg` (the top bar and the left panel over Stars with a video playing, sky dimmed).
- **VR180 hides the sky (P9-4):** `select 4SuahQ5YRhg` with Stars chosen → `projection VR180 LEFT_RIGHT, sphere true`, `env` … `hidden true`; AV1 3840×2160 in hardware, 0 dropped. `P9-vr180-no-sky.jpg`: the corner outside the half sphere is black, no stars. After leaving: `hidden false`, brightness 1.0.
- **Frame cost at 120 Hz (P9-0 c):** the 4K60 test video on the normal watch path, `display 120.0 Hz`, twenty-second windows, dark room and Stars in turn, on the charger (72%), the headset lying so the sky filled most of the view. GPU use, dark room against Stars: no menus 59.0 / 62.7 / 64.4 / 59.7% against 73.7 / 65.9 / 70.5 / 69.1%; menus up 68.4 / 68.0 against 70.5 / 69.1; Up next scrolling 78.6 / 77.0 against 80.2 / 76.5. 120 of 120 frames a second in every window. Stale frames: dark room 23 in 8 windows, Stars 3 in 8. The video dropped 0 of 25,826 frames. P7-3's dark-room baseline was 63 / 65 / 80%. **So: about +8 points with nothing but sky and picture in view, +1 to 2 with the menus up, nothing at the peak.** Not a stop: nothing dropped and the peak did not move. **The earlier "+1.5 points" was too kind** (90 Hz, the headset looking mostly at the floor); the spike report now says so. Raw lines: `captures/perf-p9-0/w120-*.log` (git-ignored).
- **Soak (P9-4):** the same playback left to run to its end, 30:18 of 2160p60 on the normal watch path at 120 Hz. The first 7.5 minutes were the measurements above (dark room and Stars in turn, menus up and down); the last 22.8 minutes were Stars alone, menus hidden, apart from one screenshot with the menus up. Session line: VP9 3840x2160 in hardware, **108,944 frames rendered, 0 dropped, 0 stalls**, played to the end (1818 s), 948 stream requests, no refusal. That is the dark-room soak of P7-5 to the frame. No warning or error line from QuestTube. Logs in the git-ignored `captures/p9-soak/`.
- **One thing seen in the soak that P7-5 did not measure:** the compositor reused 300 frames in those 25 minutes (0.16%; a reused frame is a head-movement hitch, not a video drop). 252 of them came in one two-minute burst (16:59 to 17:01), 31 in the first four minutes, 17 in one second later, and none in the other 18 minutes. GPU use stayed flat at about 70% through the burst, so it was not the sky's drawing cost. The system log for those two minutes shows the headset's own tracking service reconfiguring its cameras. That is the likely cause; it is not proven, and there is no dark-room run with the same figures to compare.
- **Sent to YouTube, all on the test account:** two videos opened the normal way (the VR180 one for 23 s, the 4K60 one to its end), with their details, comments and Up next, more of Up next while it scrolled, and the usual history reports. No like, subscribe or save.
- **Left on the headset:** debug app on the Settings page, signed in to the test account, Test grid 8K chosen and the sky at 50% as you had them, the floor at your +0.60 m / +20°. The release app was not touched.
- No code changed in this entry. `:app` 175 and `:youtube` 88 tests were last run on this code, 0 failed.

### 2026-12-19 — Phase 9: environments, step 1 (backdrops), debug build, version 2
Branch `environments` from `main` (90ac8ce). Not committed. Release build not built, not installed.
- **P9-0, spike.** Report: `planning/spikes/P9-environments.md`. A sky dome with our own shader draws behind the video (curved and flat screen), the UI page and the floor: `planning/spikes/img/P9-test-grid-video.jpg`, `P9-test-grid-video-flat.jpg`, `P9-stars-video-dimmed.jpg`. A 4096×2048 picture decodes in 68 to 101 ms off the main thread and uploads in 33 to 38 ms on it; 8192×4096 takes 252 ms on the main thread and 171 MiB more, so 4K it is. Frame cost at 90 Hz with 4K60 VP9, on the charger: about +1.5 points of GPU use paused (void 29.8 to 30.5%, Stars 30.5 to 31.9%), within noise playing (57.0 to 58.8% against 57.2%). Raw lines in the git-ignored `captures/perf-p9-0/`. **Open:** 120 Hz with menus up, and VR180 (needs a sign-in). **Measured on the charger**; the cable stayed in.
- **P9-1, framework.** `scene/EnvironmentCatalog.kt` (the list and the fade logic, pure Kotlin), `scene/Environment.kt` (`SkyDome`, `EnvironmentController`, `EnvironmentSystem`), shaders `questtube_sky.vert/.frag`. Settings `environment` and `environment_dim` in the `settings` preferences. Debug commands: `env` (report), `env <id>`, `env next`, `env-dim <0..1>`, `env-yaw <degrees>`, `env-look <dither> [from] [to]`. One log line per load under `QuestTube/Environment`. With `env void` no sky is drawn ("environment void: no sky").
- **P9-2, assets.** Stars is our own (`tools/environments/make_stars.py`, fixed seed). Three candidates from Poly Haven, all CC0: Desert night, Moonrise, Night clouds. Sources, authors, licences and the recipe: `tools/environments/README.md`. Four JPEGs, 4.86 MB together, in `app/src/main/assets/environments/`; the test grids are in the debug build only. Debug APK: 139,141,366 bytes. Each was seen on the headset behind the sign-in page; those screenshots are not kept (they show a sign-in code). Stars is also in `P9-stars-video-dimmed.jpg`.
- **P9-3, picker.** `QtIcons.Environment` (hills under a moon) in the top bar between Home and the cog: Back | Search, Home, Environment, Cog, Account. Each press moves to the next environment. Settings has an Environment card above Floor. Player-menu row dropped (the top bar reaches it mid-video). `EnvironmentControlsTest` (12, Robolectric): the order, the icon inside the panel and full size, a press calls only the environment action, the card lists every environment, the dim stepper's steps and ends, no label cut short, the card wholly on the first screen. Drawn on the PC and looked at. **Not seen on the headset** (signed out). Twenty `env next` in a row: no crash, GPU memory flat at 275.6 MB, process memory flat at about 871.7 MB.
- **P9-4, behaviour** (VR180 and the soak were checked later the same day; see the entry above). Fade out 200 ms, swap, fade in 240 ms (`EnvironmentFader`, 9 tests). The sky eases to the dim level while a video's picture shows: seen at 40% in `P9-stars-video-dimmed.jpg`. The choice survives a restart (seen). The sky tilts with the floor (seen with the floor at +20°). A sky's front is straight ahead, where Recenter puts the screen, so nothing turns. **Not checked:** hidden in VR180 (coded; the test video plays flat when signed out), the 30-minute soak.
- **P9-5, version 2.** `appVersion = 2`. `gradlew :app:assembleDebug :app:testDebugUnitTest :youtube:test`: `:app` 175 tests, `:youtube` 88, 0 failed. `adb install -r app-debug.apk` Success: `com.questtube.debug` reads versionCode 2, versionName "2". It starts, `settings` reports version 2, `env` reports the dark room, no crash in the log. `com.questtube` (your release app) still reads version 1, updated 14:18:12, as before the work.
- **Planning files:** `00-requirements.md` (ENV-2 reworded, ENV-4 added), `02-open-questions.md` (D8 to D13), `03-architecture.md` §6.1 and §9, `04-roadmap.md` (Phase 9), `05-risks.md` (R30 to R37), `07-environments.md` (approved; section 0 lists where the build differs from the proposal).
- **Found on the way, kept in the spike report:** `setStereoMode` on a custom material crashes the app at start; mesh vertices are in the app's axes; shader values can go stale after a texture change; a destroyed texture's memory is not returned promptly.
- **The debug app's sign-in was lost** during the spike, cause unknown; see "Waiting on you". No write was sent to any account.
- **Sent to YouTube and Google:** five anonymous video lookups for the bench's `play` (no sign-in), and one device-code request at each launch of the signed-out app (several). One 4K60 playback stopped after about a minute and was not retried.
- **Left on the headset:** debug app running, signed out, dark room chosen, curved screen on, the floor at your +0.60 m / +20°, sky dim 40%.

### 2026-12-19 — Environments: proposal written for the product owner
- Your request: "Propose a plan, do research and strategize a way to incorporate environment and switching environments… This is a plan only."
- Written: `planning/07-environments.md`. Four steps, each shippable alone: backdrops (a sky around today's floor), your room (passthrough), places (360° photos with a stage), rooms (3D models). Recommended: backdrops first, after a spike (P9-0).
- Looked up in Meta's current docs and the 0.15.0 reference: the skybox mesh, image-based lighting, glTF loading, scene-global shader attributes, passthrough and its colour lookup table, and what the Premium Media and Media Player samples do. Sources are in the file's section 11.
- **Not verified, and said so in the file:** whether passthrough needs a manifest entry in a Spatial SDK app, whether compressed textures load, Quest 3's pixels per degree, and the licence of NASA's star maps. The memory figures are arithmetic, not measurements.
- Not done: no code, no spike, no headset work, no change to requirements, architecture, roadmap or risks. Section 8 of the file lists what would change in each if it is approved.
- Not committed.

### 2026-12-19 — Account and Settings are two pages; a cog in the top bar
- Your word: "works great, but the account page is a jumbled mess. Lets separate out accounts and settings in to two separate cards. give a cog icon on the top nav just before the account icon. the settings page should be scrollable if needed."
- `Page.Account` is new. The top bar's Account icon opens it: a "Signed in" card (the handle large, other saved accounts to switch to, Add another account, Sign out…, the version at its foot) and a Help card. Coming to it never finds a half-finished sign-out, as before.
- The new cog (`QtIcons.Cog`, eight teeth round a hub, drawn from code in the icon grid) sits just before Account and opens Settings: Screen (curved, recenter) and Playback (autoplay, "Show top nav with progress bar") on the left, Floor on the right. Both pages share one layout (`ui/SettingsScreen.kt`) that scrolls by drag and by the stick ("settings", "account") when taller than the screen.
- Debug `goto account`. `:app` 146 tests pass. Headset, debug build: `goto account` → `Browsing(Home > Account)`, `goto settings` → Settings, no crash. Screenshots black again, so the look is not seen.

### 2026-12-19 — Issue #25: a Shorts page, on YouTube's Shorts sequence
- **Your choice:** probe the endless feed first. Two read-only requests on the bench's account (the TV client, signed in), one after the other: `reel/reel_item_watch` seedless → HTTP 200, `logged_in` 1, a first Short and a sequence token; `reel/reel_watch_sequence` with that token → HTTP 200, 11 Shorts and a next token. So the TV sign-in is accepted. The bench's `raw` now allows those two read-only endpoints and sends JSON-looking values as JSON.
- **`:youtube`:** `YouTubeFeeds.shorts(continuation)` (first page: the start plus the first batch, 2 requests; later pages 1 each; not cached). `ShortsParser` reads both answers. `ShortsParserTest` (4), on made-up IDs. A `shorts` line in `doctor`. Bench `shorts [--pages N]`: 2 pages, 27 Shorts, 0 repeated, 3 requests, 0 writes.
- **App:** `Page.Shorts`, second in the left menu, with a new icon (`QtIcons.Shorts`). Coming from the menu (or debug `goto shorts`) refreshes the run and plays its first Short as soon as it loads. The page is a play queue like a playlist, so the stick's skip, Up next, Autoplay and loading more near the end all work as they do for playlists. Back from a Short shows the run as a grid, which does not start playing again.
- **Headset, debug build, test account:** `goto shorts` → "shorts page 1 loaded: 14 new", first Short playing 0.2 s later (VP9 hardware, 1080x1920, first frame 593 ms after start); Up next "playlist 1 of 25". `skip 1` twice, `skip -1` → next, next, previous along the trail. `back` → `Browsing(Home > Shorts)`, 25 items, nothing auto-played. No crash in the log.
- `:app` 146 tests, `:youtube` 88 tests pass.
- **Not done:** grid tiles for Shorts have no titles and are 16:9 crops of tall thumbnails (see "Waiting on you").

### 2026-12-19 — Issues #23, #24, #26 coded; #25 researched
- **#24, versioning:** `appVersion = 1` in `app/build.gradle.kts` is both `versionCode` and `versionName` (was `0.1.0`). The Account card shows it small and dim at its foot: "v1", plus "debug" in the debug build. `AGENTS.md` has a new Versioning section: raise it by one in each pull request to `main` that changes the app. Debug `settings` now also prints the version.
- **#23, top bar:** Back, Search, Home and Account are now round icon targets (84 dp, 44 dp icons) in one rounded capsule with a hairline edge. A thin line separates Back from the other three. Pointing at an icon lifts a disc behind it, rings it and grows it 8%, eased over 120 ms like every other control. Back is faint when there is nothing to go back to. The clock and battery are unchanged.
- **#26, a setting:** Account card, "Show top nav with progress bar", off by default and saved (`settings` prefs, `top_with_transport`). With it on, whenever the progress bar shows with the menus hidden (paused, trigger, seek readout), the top bar shows too (`PanelVisibility.visible(…, topWithTransport)`). The top bar now reports when the pointer is over it, so a trigger press on its icons is a click and does not hide the bars. Debug: `top-with-bar on|off`. New test `ScreenLayoutTest.issue26TheTopBarComesWithTheProgressBarWhenAsked`.
- **Checks:** `:app` 146 tests pass, 0 failed. Debug build installed on the headset (`adb install -r`, Success). With your OK the debug app was brought to the front (the release app was not closed). Debug `settings` read "top with bar false, version 1". Both screenshot methods (Meta Cam and screencap) returned a black frame while the system reported the headset awake, so the new top bar and the Account card were **not seen**. Most likely the headset thought it was off your head; the proximity override in Developer Hub would let the agent see it.
- **#25, Shorts, read from current source only (nothing sent to YouTube):**
  - TV Home carries a Shorts shelf (`TILE_CONTENT_TYPE_SHORTS`, `reelWatchEndpoint` with `videoId`, `playerParams`). The parser drops it today, by the working assumption in `02-open-questions.md`.
  - YouTube.js `getShortsVideoInfo` and SmartTube's `getShortsWeb` both get the endless feed from `reel/reel_item_watch` and `reel/reel_watch_sequence` (`{sequenceParams}`; entries at `entries[].command.reelWatchEndpoint`; next page from `continuationEndpoint.continuationCommand.token`), and both send it on the **WEB** client. SmartTube sends it signed out.
  - SmartTube's TV-client Shorts come only from the Shorts row of `FEsubscriptions`. No project has an `FEshorts` browse id. yt-dlp and NewPipeExtractor have no Shorts feed.
  - Unverified: whether a TV sign-in token is accepted on the reel endpoints, and whether the feed is then personalised.

### 2026-12-19 — Floor height and tilt also in the player's Settings menu
- Asked for "for ease of use": the Floor controls of the Settings page copied to the Settings menu on the video player.
- The menu's Floor section: Glow and Reflection sliders at their full 320 dp, and under them a line of Height ↓ value ↑, Tilt ↓ value ↑, and a level-again button (greyed while level). Same setting, same steps (0.1 m, 5°), same save as the Settings page (`floorAdjustSetting`, `setFloorAdjust`), so the two always agree. The value sits between its buttons on one line (a first try wrapped "+0.90 m" under the name, seen on the headset and fixed). A second try put everything on one line with 220 dp sliders; your word: "put it on a separate line under the glow sliders… Sliders need room to breathe", so it is two lines now.
- New `PlayerMenuFloorTest` (2, Robolectric): with 8 qualities the Height, Tilt and reset controls sit inside the 1400 × 760 dp panel and above the seek bar; two Height-ups and a Tilt-down give +0.2 m, −5°, and reset levels it.
- `:app` 145 tests and `:youtube` 84 pass; debug build installed on the headset. Screenshot with a video playing and the menu open (two-line version, taken at an angle while the headset was in use): wide sliders, the Height/Tilt line under them, the menu clear of the seek bar. The buttons under a real pointer are yours to try.

### 2026-12-19 — A channel's Playlists row scrolls sideways
- QA's report: "On a Channel's Page, the Playlists section does not horizontally scroll and you cannot view but 3.7 tiles." Your word on the Settings restyle and #19 to #21: "it all worked".
- Cause: the row is a sideways list inside the page's grid. Only up/down lists were wired to the stick (D6), and the row had no state of its own to scroll.
- Fix: `ListFocus` has a second slot for sideways lists. While the pointer is on the playlists row, the stick's left/right scrolls it, held and eased like the other lists (`ScreenMotionSystem.sideways`), and forward/back still scrolls the page. Over the row, left/right seek or skip nothing (the row exists only while browsing). `stickScrollable(…, sideways = true)` marks a row. Debug: `hover playlists` (also reports the row's position), `side -1|0|+1`.
- Headset, debug build, Channels, `open 2` (a channel with playlists): `hover playlists` at item 0; `side 1` for 2 s → item 4; `side -1` for 1 s → item 2. No crash. The pointer path itself (a real pointer on the row) is yours to feel: the headset faced the floor, so no screenshot.
- `:app` tests pass.

### 2026-12-19 — Settings page restyled (QA's tester: "it does not scroll so some settings are being truncated")
- Your word: issues #19 to #21 "all works and works well"; the one problem was Settings running off the bottom. The page scrolled only by drag, which the thumbstick does not do.
- Now three cards side by side, each with an icon and heading: Account (who is signed in, switch, add, sign out) and Help on the left; Screen (curved, "Recenter screen", which was "Put the screen back in front of me") and Playback in the middle; Floor on the right, a little wider, with a one-line explanation, Height and Tilt each as name, value and two buttons, and "Put the floor back". Tilt's buttons read "Tilt down" / "Tilt up" ("Far side down/up" did not fit); the note says Tilt up raises the far side. New icons: `QtIcons.Floor`, `QtIcons.Help`.
- The page is also stick-scrollable ("settings"), so a long list of saved accounts can never hide anything again.
- Headset, debug build, `goto settings`: the whole page fits in the top half of the screen and no label is cut off (screenshots looked at, not kept: they show the test account's handle). Two earlier passes in the same check cut off "Put the screen in front of me" and the tilt buttons; fixed as above. `:app` tests pass. No crash in the log.
- Left on the headset: the debug app's floor is at +0.90 m, +10°, as the tester left it. That hides the floor behind the screen's lower edge (issue #10 rule); "Put the floor back" levels it.

### 2026-12-19 — Issues #19, #20, #21: floor height and tilt; Not interested; Don't recommend channel
Branch `issues-19-21` from `main` (after pull request #18).
- **#20, #21 in `:youtube`:** `VideoItem.feedback` (`TileFeedback`): the tile's own menu tokens (`showMenuCommand`, most feeds) or, on most Home tiles, the `PAcontext_menu` panel params. `FeedbackMenu` reads both menu shapes by item title. `YouTubeActions.feedbackTokens` (read-only `get_panel` with `panelId` and params, only when the tile needs it) and `sendFeedback` (`feedback`, body as YouTube.js `FeedbackEndpoint`; fails on `isProcessed: false`). Write guard as for every write. Parser tests: `FeedbackMenuTest` (6), shapes trimmed from the 17 Dec captures.
- **No undo:** the TV menu (inline and `get_panel`) carries no undo token, and the `feedback` answer has none (checked). So the app asks to confirm "Don't recommend channel", as YouTube's TV app does, and the bench's write is not undone.
- **Bench:** `feedback-menu` (read-only): Home 10 videos, 5 inline, 5 by `get_panel`; `get_panel` gave both tokens (3 requests, 0 writes). `not-interested` on the **test account**: 85xWJV5D-LA, processed, gone from Home page 1 on reading it again (5 requests, 1 write). **That one write stays on the test account** (as history reports do). `dont-recommend` exists but was not run.
- **App:** a third thumbnail button, Hide, on video tiles that offer it, opens a dialog: "Not interested", "Don't recommend channel" (then Confirm / Go back), Close. No request until a press. On success the video, or all of that channel's videos (matched by channel name), leave the page it came from, Home and search results without a reload, and stay counted as seen (`FeedPager.removeAll`, tested). Your own lists are left alone. B closes the dialog. Debug: `hide-tiles`, `hide <n>`, `hide-pick not-interested|channel|confirm|back`, `hide-dialog`.
- **#19:** Settings → Floor: height (0.1 m steps, ±2 m), tilt (5° steps, ±60°) about a level line under the screen, "Put the floor back". Saved. `scene/FloorFrame.kt` (pure; `FloorFrameTest` 8, including that the SDK's `Quaternion(w, x, y, z)` turns vectors the same way). `GlowFloor` moves its entity and gives the shader everything in the floor's own axes. Architecture §9 updated. Debug `floor-adjust [h t]`.
- **Checks:** `:app` 143 tests, `:youtube` 84, 0 failed; debug build. Headset, debug build: Home, `hide-tiles` → 43 of 43 offer Hide; `hide 1` opened the dialog (Markiplier tile), `b` closed it, nothing sent. `floor-adjust -0.2 15` with `floor-debug on`: the shader's screen-foot disc lies right under the screen's lower edge on the tilted floor, metre lines parallel to the screen (screenshot looked at, not kept). `0.6 20` hid the floor, the screen's edge being under it (issue #10 rule). Floor put back level, debug view off. No error in the log.
- **Not checked by the agent:** the Hide button under a real pointer, a Hide write from the app itself (the bench sent the only one), and how the floor settings feel lying down.

### 2026-12-19 — Issue #17: the seek bar dropped at a fraction of the first video's length
Your issue: "The progress bar cannot be used to scrub to times within the video… clicking anywhere sets it to some random time near the beginning of the video. You can't drag it to 3/4 or further and drop it and it go to that time." Your guess was that it belongs with the 403 after a minute of play (R29).
- **Cause:** the bar is the same piece of UI from one video to the next. Its pointer handler starts on the first pointer event and then keeps running. In this Compose version (UI 1.7.5, read from its bytecode: `SuspendingPointerInputModifierNodeImpl.update` resets the handler only when a key changes) a redraw with new callbacks does not restart it. The handler called its release callback directly, so it kept the one it started with, and that one held the first video's length. Every drop on a later video seeked to *fraction × the first video's length*. After a short first video, every drop on a long one lands near the start, which is what you saw. The first video of a run always worked, which is why your first try in the debug build passed ("It worked here").
- **Not the 403.** The two meet in one way: a wrong landing in a video's first minute is an early seek, and early seeks are what YouTube sometimes refuses. That happened in your reproduction (below).
- **Your reproduction, release app, 19 Dec:** first video 1690 s long (length confirmed with the bench's `resolve`), drops landed correctly. Then Home, History, a 3 h 08 min video (11,283 s): the first drop went to 673 s and YouTube answered HTTP 403; after reopening it, ten drops across the bar landed between 699 s and 1433 s. All are fractions (0.38 to 0.85) of 1690 s.
- **Reproduced by the agent, debug build with temporary logging:** first video xeXV1KoX034 (1818 s), tap at 50% → 909 s (right). Home, History, the 3 h 08 min video, tap at 50% → log `onRelease f=0.5 duration=1818000 now=11283000`, seek to 909 s (wrong; 5641 s was meant). The log also showed the bar redrawn with the new length while the handler started only once. The logging was taken out before the fix.
- **Fix** (`ui/TransportBar.kt`, `ui/TransportTime.kt`):
  - `SeekBar` reaches its hover, drag and release callbacks through `rememberUpdatedState`, so the running handler always calls the current ones.
  - The drop reads the length from the player at that moment (`TransportTime.at(fraction, read().durationMs)`), not from the last redraw. Unknown length: no seek.
  - The same kind of stale capture, fixed while there: the bar's two polling loops reach `read` through `rememberUpdatedState`, and `pointerOver` is keyed on its callback.
- **Tests:** `TransportBarSeekTest` (new) drives the real `TransportBar` in Compose on the PC: a drop at the middle on a 1818 s video, then the player's length changes to 11,283 s, then a drop at the middle must seek to about 5641 s; a second test drops before the bar's next poll. Both **fail on the old behaviour** (run with the two fixed lines put back as they were, then restored) and pass with the fix. Two more in `TransportTimeTest` for `TransportTime.at`. The UI test needs Robolectric 4.14.1 and Compose `ui-test-junit4`, added as **test-only** dependencies (`gradle/libs.versions.toml`, `app/build.gradle.kts`, with `unitTests.isIncludeAndroidResources`). Until now Robolectric was only ever added for a run and taken out; this time it stays, because the test is the guard. Nothing of it is in the APK. Say if you would rather not carry it.
- **Checks:** `gradlew :app:test :youtube:test :app:assembleDebug :app:assembleRelease` passes: `:app` 134 tests in each of debug and release (130 plus 4 new), `:youtube` 78.
- **On the headset, debug build with the fix, injected taps on the transport panel** (`adb shell input -d <display> tap`; the bar runs from x 57.6 to 2462.4 px on the 2520 px panel): xeXV1KoX034, tap at 50% → 909 s. Home, History, the 3 h 08 min video, tap at 50% → `SeekTo(5641500)`, playing at 1:34:05 (before the fix: 909 s). A 2 s drag from 14% to 75% → 8474 s, playing at 2:21:17. A third video, 9bZkp7q19f0 (252 s), tap at 75% → 189 s.
- **Ruled out on the way:** your controller's events (seen in the log: one pointer, sane positions, press, move, release); the 2 GB mark in a long file (`seekto 8460` on the 3-hour video played at 2:21:07).
- **R29 seen today** (not from this fix; the agent's were far drops 11 to 30 s after a video started, yours was soon after the start but not timed). Refused with HTTP 403: 909 s on xeXV1KoX034, 189 s on 9bZkp7q19f0, 909 s and (yours) 673 s on the 3-hour video. Not refused: 1363 s, 909 s twice, 5641 s, 8460 s. So a far jump early in a video can be refused too, which the R29 row had as safe; the row is corrected. The recovery worked the one time it was followed to the end: 9bZkp7q19f0 waited 53 s, looked the video up once more and resumed at 189 s (first frame in 364 ms).
- **A mistake to tell you about:** both apps can have a transport panel alive at once, and one injected tap went to the release app's panel, not the debug one. It seeked the video in your release app to 14:05. A seek only; nothing was written to your account. After that the panel was picked by its owning package. (That stray tap landed at 50% of 1690 s on the 3-hour video, the same fault.)
- **Left on the headset:** the debug app reinstalled with the final build (19 Dec, 11:35), not running. The release app was left untouched during the work (build of 18 Dec, 21:52) and replaced only by the install below. The test account's history gained the test videos and the 3-hour one, by the app's normal history reporting.
- **Your check, same day, real controller, debug build:** "Tested several long format vids. All scrubbing worked." Then, at your word, committed on `issue-17-scrub`, pushed, and a pull request opened to `main`.
- **Release install, at your word ("yes install release build on the headset"):** `app-release.apk` built from the committed code and installed over the release app with `adb install -r` (Success; the package's update time is 19 Dec 2026, 11:42:29). An install over the top keeps the app's data, so your sign-in stays. The app was closed by the install and not reopened.
- **Not checked:** the fix in the release build on the headset (same code as the debug build; the agent does not drive your release app).

### 2026-12-18 — Curved screen: non-16:9 videos, and a crash when the screen shape is switched
Your report: "I'm currently stuck in the app. There's an odd overlay issue with non 16:9 videos. Shorts distort the viewer as do 4:3 videos." Seen on the headset in the debug build: on the curved screen a Short was drawn as a wide, squashed 16:9 picture with a narrow black block under it. On the flat screen the same Short was correct (tall, no overlay). The fix is not in `ScreenRig` or `VideoFit` as the issue #12 work left them: it is older (P2-5 fitted by `Scale`, P3-8 added the cylinder).
- **Cause:** the video surface is always 16:9, so a narrower video is stretched across it, and the entity's `Scale` squashes it back on the flat quad. A cylinder layer ignores `Scale` (and a `PanelDimensions` set afterwards: tried, no effect), so the stretched picture showed; the scaled part, which is the readable copy the floor reads, was the black block.
- **Fix:** on the curved screen the video panel is now built with the video's own width and height (`ScreenRig.fitVideo`, `cylinder(fit)`), and again only when a video's shape differs from the last one's. The flat screen still scales. `03-architecture.md` 6.5 says so.
- **Two things that had to go with it:**
  - Rebuilding the panel under a running decoder failed the playback ("This video can't play here"; the surface's buffers were abandoned; seen on the first attempt). So the player takes the shape from the chosen stream before the decoder starts (`onChosenSize`), and lets go of its surface before any rebuild of the video panel (`detachSurface`).
  - **A crash I found on the way, also old:** switching the screen between curved and flat (the player menu's Screen choices, or Settings) and then playing a video crashed the app ("TextureInstance handle is null" from `GlowFloor.setPicture`). The floor's system kept the first panels' textures and entities and used the dead texture after the rebuild. It now asks for the panels each frame and drops a texture when its panel is replaced. Before the fix, switching during playback killed the app twice in the agent's own check; after it, no.
- **Seen on the headset, debug build, curved screen:** a 720x1280 Short (tall, undistorted, the floor's reflection the same shape); a 16:9 video after it (full size again, plays); a 320x240 4:3 video (right shape); then curved to flat to curved while a video played (no crash; the flat screen showed the 4:3 video correctly). No fatal exception in the session's log after the fix. Screen pose put back as found (4.66 m, yaw -3.8, pitch 1.9) and the app left at Home with the curved setting on.
- **Checks:** `:app` tests 124 pass, `:youtube` 78 pass; debug and release build. No new unit test: the rig and the floor need the SDK's scene, which only the headset has.
- **Yours to look at:** a Short, a 4:3 video and a 16:9 one in a row on the curved screen, and the Screen choice in the player menu while one plays. Starting a video of a new shape rebuilds the panel behind the loading page; if you see a flash or a late picture there, say so.
- **Not done:** no commit, no push, no release install (your order stands). The release app you have installed still has both faults.

### 2026-12-18 — Issue #12 follow-up: fades in place of cuts
Your word: "add a slight fade in/out to the UX. It is violently fast and jarring." What was a cut, and what it is now:
- **Panels showing and hiding** (menus up or down with B or the trigger, a seek's transport peek, going between browsing and watching): the scene switched `Visible` on the entity, so left, right, top and transport panels popped. Now `screen/PanelFade.kt`: each panel animates its own alpha (240 ms in, 200 ms out, an ease that settles), and `ScreenLayoutSystem` keeps an entity visible until its fade-out has run (`PanelFadeClock`, tested: 5 tests). The right panel keeps the last video's list on show while it fades out.
- **The screen page over the video:** the page's panel was opaque black, so it could not fade. It is now on the SDK's transparent theme and paints `Qt.Background` inside its fading layer, so when the first frame shows, the loading page fades off the picture instead of cutting to it. The video surface itself is a compositor layer with no alpha of ours: it still switches at once.
- **Page changes** (Home to Settings, a new search, the left menu's list to a video's details): the new page rises from the background over 240 ms (`FadeInOnChange`). Nothing is composed twice, so scroll focus and the dialog state, which are singletons, cannot fight.
- **Content arriving:** the details panel crossfades from its spinner to the details; tiles in the grid and rows in Up next fade in as they arrive and ease into place when others are removed (`animateItem`); thumbnails fade in as they download (Coil's crossfade, set once in `registerPanels`; Coil skips it for images already in memory, so scrolling back does not re-fade).
- **Evidence:** `:app` tests 124 pass (119 plus the 5 new); debug and release build. On the headset a temporary build stretched the fade to 8 s so a screenshot could land inside it (a screenshot takes 2.5 s, so a real 200 ms fade cannot be caught). The Up next card's brightness over successive frames: 0, 36, 49, 51 (settled) coming in; 50, 13, 1.5, 0 (hidden) going out. So the panels do go translucent on the device and the entity hides after the fade. The stretched build was then reverted and the real timing built and installed (debug only); Home, Settings and back were driven afterwards with no error in the log, and Home looks as before on the curved screen, floor glow included.
- **Not seen by the agent at real speed:** the feel. Whether 240/200 ms is "slight" enough, or too slow, is yours to say.
- **Not done:** no commit, no push, no release install.

### 2026-12-18 — Main merged into issue-12-visual (pull request #15: Channels, short tile age)
- `main` gained issues #13 and #14 while this branch waited. Merged into `issue-12-visual`. Two conflicts, both resolved by keeping both sides: `LeftNav.kt` (the icon rows plus the new Channels row) and this file.
- **Channels icon:** the #13 pull request had no icon for its button, as its log says. Added `QtIcons.Channels`, two people in the set's style (the Account icon is one), drawn and looked at before use.
- The tile-age change (`ui/TileText.kt`) merged into the restyled tiles without edits.

### 2026-12-18 — Issue #12: checked on the headset through the debug build; your review is next
You closed the release app and gave the go-ahead for the agent's check. After the check you said "commit for now": one local commit on `issue-12-visual`, not pushed. The push, the pull request and the release install wait for your approval (see "Now").
- **Seen in headset screenshots** (kept in `captures/screens/issue-12/headset-*`, git-ignored):
  - Top bar: icons on Back, Search, Home, Account; the clock; the battery outline with the bolt and "73%". The system reported level 73, on AC, at that moment.
  - Left menu: rounded card, an icon on each of the six pages, the rounded red marker on Home, no fill on the other rows.
  - Home grid: rounded thumbnails, Refresh with its icon.
  - "Save to…": rounded card over the dimmed grid, round close button, tick-box rows (opened with the read-only `playlists` command; nothing was saved).
  - Watching: both side cards rounded and wider; Like with its count, Dislike, Save to Watch later, Subscribe, each with its icon; Up next with the Autoplay switch.
  - Transport bar: the play button left of the time while paused, the pause button while playing.
  - Player menu open (six qualities): the menu sits above the seek bar, and the time, the length, Settings and Close are all in the panel.
  - Starting a video: the spinner alone on the dark screen, no "Loading" text; gone once the picture shows.
  - Settings: two columns, both switches, nothing cut off.
- **Found on the headset and fixed:** a small red dot sat under each floor level's percentage in the player menu. It is the end mark Material's slider draws on its track, and it was there before this branch. Removed (`TransportBar.Level`); the second player-menu screenshot shows it gone.
- **Log:** no crash, no error and no warning under any `QuestTube/` tag in the session. The playback session line: hardware vp9 decoder, 1920x1080, 693 frames rendered, 0 dropped, 0 stalls.
- **After the fix:** `:app` tests 115 pass, 0 fail; debug and release builds succeed; the debug build on the headset is the fixed one.
- **Left as found:** the agent tilted and turned the debug app's screen to get the panels into the camera's view, then put it back (3.50 m, yaw -3.2, pitch 0.0, as before). The debug app is on Home. The release app is closed, as you left it, and still the old build.
- **Not checked by the agent:** thumbnail buttons under a pointer, the bolt disappearing off the charger, scroll speed by feel, and everything in "Waiting on you".

### 2026-12-18 — Issue #12, "Visual Updates": coded and drawn on the PC; headset check waits on you
Branch `issue-12-visual`, from `main` after pull request #11. Not committed. The nine items, in the issue's order:
- **Side cards 25% wider:** `ScreenLayout.SIDE` 0.9 m to 1.125 m. Up next's thumbnails grew with it (150 to 200 dp).
- **Icons where missing:** a set of our own in `ui/Icons.kt`, drawn as path data on one grid with one stroke, so no icon library is added. Like and Dislike (solid when on), Watch later (a clock, a tick once saved), Subscribe (a bell, solid when subscribed), every left-menu page, Back, Search, Home, Account, Refresh, Settings, Close, Try again, Play next. The thumbnail buttons use the same set. The Like button's label is now the like count, as on YouTube.
- **Battery icon:** a battery outline filled to the level, beside the percentage, and a bolt while on the charger; "charging" as a word is gone. The bar now listens to the system's battery broadcast, so the bolt shows when the cable goes in, not up to a minute later. "On the charger" means plugged in, so a full or charge-limited battery still shows the bolt.
- **Rounded card edges:** the left and right panels use the SDK's transparent theme and draw a card with 32 dp corners and a hairline edge (`QtCard`). The player's settings menu and the "Save to…" dialog take the same corners. The screen itself stays square: the video surface cannot be rounded, and the page and the picture share that place.
- **Loading spinner:** `QtSpinner` replaces "Loading…" on the grids, the starting video, video details, comments, Up next, the playlist dialog, sign-in and diagnostics. It turns only while its panel is on show: a hidden panel that kept animating would redraw every frame during playback. The page behind the video stops its spinner when the first frame shows.
- **Scroll speed +15%:** `LIST_SPEED_PX` 1760 to 2024.
- **Thumbnail buttons:** they fade and grow in over 140 ms and fade out over 110 ms; the disc is see-through and smaller than its target, and under the pointer it fills in and brightens its edge, eased. They sit side by side along the top now: stacked, the lower one touched the duration.
- **General polish:**
  - Every hover, press and toggle eases over 120 ms. The hover outline stays, thinner (2 dp).
  - Neutral greys in place of the slightly blue ones. The accent red is the only colour.
  - The selected page or choice is marked by a short rounded bar inside the button; the old bar was a square block that stuck out of the rounded corner.
  - The left menu is a quiet list: only the page you are on and the one you point at have a fill.
  - Autoplay and the curved screen are switches. The player menu's Screen setting is two choices, Flat and Curved, like Quality and Speed; before, one button named the current state and toggled it.
  - Buttons in the details and Up next cards take those panels' smaller type, so a button's label is no longer larger than the video's title.
  - The description card is one target for Show more and Show less, and opens with a slide.
  - Times use digits of one width, so a running time does not shift.
  - The seek bar's unplayed part is see-through with a dark rim, so it shows over dark and bright video; the knob has a dark rim too.
  - Settings is two columns and fits without scrolling.
  - "Save to…": a tick box on each row, and a round close button in the header in place of the Close button below the list.
- **Play/pause icon with the progress bar:** a round button left of the time, there whenever the bar is. It shows what a press does and does it, through the same `TogglePause` as A. It follows A within 50 ms.
- **Found while drawing the panels, and fixed:** with four rows of qualities the player menu was taller than the room above the bar, so the bar's times, Settings and Close were squeezed out of the panel while the menu was open (visible in the old `captures/screens/player-menu-floor2.png`). The transport panel is now 1.52 m tall (was 1.24 m), and a video with more than eight qualities lays them out three to a row. `03-architecture.md` 6.3 is updated.
- **Evidence:**
  - `:app` tests: 115 pass, 0 fail. Debug and release builds succeed.
  - Every changed panel was drawn on the PC from the real Compose code (Robolectric with Roborazzi, added to the build only for the run and taken out again; nothing of it is in the diff). The pictures are in `captures/screens/issue-12/` (git-ignored): `topbar`, `battery` (76% on the charger, 100%, 42%, 9% in red), `leftnav`, `details`, `upnext`, `transport-paused`, `transport-menu` (nine qualities, bar and buttons all inside the panel), `grid-hover` (thumbnail buttons shown), `dialog`, `loading`, `settings`. Each was looked at; the faults they showed (the top bar's clock at the wrong size, button labels larger than titles, the menu overflow, thumbnail buttons on the duration) are fixed and drawn again.
  - The debug build is installed on the headset over the old one. The release app stayed in front.
- **Not checked:** anything on the headset. That means the transparent side panels' corners in the scene, the animations in motion, the battery broadcast on the real device, and the spinner stopping when a video starts. The PC pictures have no thumbnails (grey boxes), so the thumbnail buttons were not seen over a real picture.
- **Not done:** no commit, no push, no pull request, no release install. See "Waiting on you".

### 2026-12-18 — Issues #13 and #14: Channels page; tile age in the short form
- **#13:** the TV client's `browse` for `FEchannels` answers with channel tiles (name, handle, subscribers, avatar, channel ID) in one request. `Feed.CHANNELS`, `Page.Channels`, a "Channels" button under Subscriptions, a grid page like Playlists. Selecting a channel opens its page; Back returns. Bench `channels`, a `channels` line in `doctor` (all lines pass, 23 requests, 0 writes), a parser test, debug `goto channels`.
- **Avatar fix:** a channel tile's avatar was sized by `fillMaxSize(0.8f).aspectRatio(1f)`, taller than its box, so it overlapped the name (seen on the headset). Now sized by height, at the left edge over the name. Search results use the same tile.
- **#14:** the age is in the data for Home, Subscriptions, Watch later, Liked and playlists, but the tile showed views and age on one line limited to one line, so a long line lost its end, the age. `ui/TileText.kt` shows the age in the short form and the line ends in an ellipsis. `TileTextTest` (4). Not reproduced on the test account's data; the cause is from reading the code. History carries no age in YouTube's response.
- **Evidence, headset, debug build, test account:** `goto channels` logged "channels page 1 loaded: 6 new of 6"; the screenshot showed six channels with avatar, name and handle, and Channels marked. `open 1` went to that channel (8 videos), `back` returned. Subscriptions tiles read "381 views · 1d", "790 views · 2d". Your word: "that all works".
- **Built on `main` after the checks:** the headset checks ran on a branch that also had issue #12's visual changes (icons, rounded cards). This pull request leaves #12 out, so the Channels button has no icon here. `:youtube` and `:app` tests and the debug build were run again on this branch.

### 2026-12-18 — Issues #6 to #10
- **#8, removing from Watch later failed:** the app found the entry to remove by reading the first page of Watch later, so a video further down could not be removed and the panel showed "Couldn't change Watch later." Removing now goes by video ID in one write (`ACTION_REMOVE_VIDEO_BY_VIDEO_ID`, as TizenTube and the Kodi add-on do on the TV client; `06-research.md`). `WatchLaterParser` is gone.
- **#6, #7, thumbnail buttons:** `YouTubeActions` gains `addToPlaylist`, `removeFromPlaylist` and `playlistOptions` (`playlist/get_add_to_playlist`). Pointing at a video tile shows two buttons top right: Watch later on or off, and "Save to…", a dialog listing your playlists, each a toggle (`ui/PlaylistDialogView.kt`, `browse/PlaylistEdits.kt`). When the app does not know whether a video is saved, the clock reads the playlist list first, so a saved video is never added twice. That list lags a write by some seconds, so what the app wrote this session wins over it. B, Close, a press outside the card, or changing page closes the dialog.
- **#9:** the floor reflects only a playing video; while browsing it shows the light pool alone (`GlowFloor.reflecting`).
- **#10:** the floor hides while the screen's lowest edge is below it, and comes back 5 cm above it (`GlowFloor.screenThrough`).
- **Bench:** `playlist-options VIDEO_ID` (read-only), and `playlist-add PLAYLIST_ID VIDEO_ID` (a round trip on the test account, undone). `doctor` has a "playlist options" line.
- **Evidence, test account only:**
  - `save 9bZkp7q19f0`: before not in, after write in, after undo not in; 2 writes. `playlist-add PLbygaAp1O5sE 9bZkp7q19f0`: the same, OK. The first try read back from the playlist list, which still showed the video a few seconds after the undo; the round trip now reads the playlist itself.
  - `doctor`: all 19 lines pass, 0 writes; "playlist options: 3 playlists, 0 hold the video". Afterwards `playlist-options 9bZkp7q19f0` shows it in none, so the account is as it was.
  - `:youtube` and `:app` tests pass. New tests: remove by video ID in one request, the `VL` prefix dropped, the playlist list parsed.
  - Headset, debug build: `wl 9bZkp7q19f0` twice logged "Watch later on" then "off". `playlists`, then `playlist-toggle PLbygaAp1O5sE` twice: the dialog showed test23 ticked, then not. Before the fix for the lag, the dialog showed Watch later ticked 6 s after the removal. On the video, `save` twice: `Save(on=true) done`, `Save(on=false) done`.
  - Headset: `drag 0 -60` (pitch −30°, screen centre at −0.25 m): "floor hidden, screen through it". `drag 0 60`: "floor shown". Put back to pitch 0. `floor` while browsing: "reflecting false"; playing `9bZkp7q19f0`: "reflecting true".
  - A screenshot of the dialog showed its text far too small: it was drawn outside the app's theme. Fixed; the next screenshot could not be taken because your release app came to the front (see "Waiting on you").
- **Then, your request:** a video removed while you are on Watch later or a playlist leaves the page at once (after YouTube confirms), and the grid keeps its place. `FeedPager.remove` drops it and keeps it counted as seen, so a later page cannot bring it back. This works from the thumbnail clock, the "Save to…" dialog and the left card's Save button, and on Watch later whether it is opened from the left menu or from Playlists. A playlist being played through is left alone, so the queue does not shift. Added videos still show on the next load. Test: `FeedPagerTest.aRemovedItemLeavesAndALaterPageCannotBringItBack`. Release build with this installed at 19:28 at your word, and started: it runs and draws frames, no crash. Two screenshots then came back all black with the headset on your head, so the agent saw nothing on screen. Not run with debug commands: you were using the headset.
- **Not checked by the agent:** how the thumbnail buttons look and feel under the pointer (no debug command hovers a tile), and #8 on a video beyond the first page (the test account's Watch later has 8 videos, one page). Removing by ID does not depend on where the video sits.

### 2026-12-18 — P7-7 done; Phases 7 and 8 closed
- **Your word, 18 Dec 2026:** "I am BEYOND pleased with these results. It even does the transition to and from vr180 seamlessly and better than the old Youtube app did. All items check out, works great carry on." Taken as passing every item then on your list:
  - VR180 in the headset: D5 closed.
  - The release walk-through (P7-5's remaining check).
  - Your own account signed in (P7-7): home, subscriptions, history, Watch Later and playlists are yours. D2 closed.
  - P7-1 smoothness, P7-4 headset off, and the backup of `release.jks` and `signing.properties`.
- **P7-7's code:** the app's write guard (`QuestTubeActivity.writeGuard`) now lets the release build write on any signed-in account. The debug build keeps the test-account-only rule, so commands the agent sends cannot write to your account. The bench's guard is unchanged (`AGENTS.md`).
- Release and debug builds rebuilt and installed over the old ones, with the same key, so sign-ins stayed. The release app started cleanly, signed in. No write was sent to your account to test it; your first like will show it.
- `:youtube` and `:app` tests pass.
- Not run: the diagnostics page on your account (read-only). The release build has no debug command receiver, so it needs a press: Settings → Help → Diagnostics.

### 2026-12-18 — P8-3 done: VR180 on the SDK's 180 shape, menus in front; 360 flat (your choice)
- **Your choice:** flat 360 for the MVP. 360 videos play on the screen as before; P8-4 (cubemaps) is deferred.
- **Found:** the VR180 test video's 16:9 formats draw correctly on `Equirect180ShapeOptions` with left-right stereo: straight lines, no seam. The black seen before was layer order. With the shape's layer at `zIndex` 1 and the UI panels' layers lifted to 2 (`PanelSceneObject.layer.setZIndex`), the picture fills the view and the menus draw in front. Full report: `planning/spikes/P8-vr180.md`.
- **Now the default:** `ImmersiveVideo` builds the 180 shape for every VR180 video. The flat picture, floor and glow hide while it shows; Back removes it and brings them back. 360 uses it only with debug `sphere on`. The UI layers go to 2 at start-up and again after the curved setting rebuilds the screen page.
- **Headset checks, debug build, default settings:**
  - `select 4SuahQ5YRhg` (VR180): shape built, AV1 3840x2160@60 in hardware, 0 dropped; a waterfall fills the view (`captures/screens/p8-3-vr180.jpg`); with B the menus are in front and readable (`p8-3-vr180-menus.jpg`). Both git-ignored.
  - `back`: Home, with the screen, floor and reflection back.
  - `select 9bZkp7q19f0` (flat), B: unchanged, menus in front of the picture, glow on the floor.
  - `select tR8ZtyhSDYw` (360): `sphere false`, plays on the flat screen.
  - `:youtube` and `:app` tests pass.
- **Decisions:** D5 answered (VR180: yes, SDK shape; 360: flat), to close after your headset check. `03-architecture.md` §10 rewritten to match.
- **Not checked:** stereo (Meta Cam shows one eye). It is on your list.

### 2026-12-18 — P8-2 stopped: YouTube's 360 frames are cubemaps, and the equirect layer cannot sit under the menus
- **Built:** `scene/ImmersiveVideo.kt`, a direct-to-surface panel with `Equirect360ShapeOptions` (20 m), its stereo mode from the projection (`UpDown` for top-bottom). It is built when a 360 video starts, at the head and facing the screen's direction; the player's output moves to it, and the flat picture and floor hide (`GlowFloor.visible`). Leaving the video moves the output back.
- **Headset, `select tR8ZtyhSDYw` (360 mono), debug-only `sphere-z` to try layer orders:**
  - Log: projection read, sphere built, surface attached, AV1 3840x2160 in hardware, history reported from the reused TV answer.
  - `zIndex` -2 (an underlay, like the flat video at -1): black. The picture shows only through holes the UI panels punch in the eye buffer. The equirect shape turns off its own hole mesh (`includeGlass = false`, read from the 0.15.0 class).
  - `zIndex` 0: the whole sphere shows with the menus hidden. With the menus up, a large black area covers most of it again.
  - `zIndex` 1: the sphere covers everything, menus included. UI panels in 0.15.0 offer no `zIndex` of their own.
  - In every view, a hard horizontal seam runs across the middle, and the rider's face lies sideways below it.
- **Why:** the formats' sizes (`youtube-cli/captures/tvplayer-*.json`, git-ignored). For the mono 360 video every format below 8K is 16:9 (3840x2160 down to 256x144), and only itag 571, AV1 7680x3840, is 2:1. All are labelled `EQUIRECTANGULAR`. A 16:9 frame with a seam at half height and a rotated bottom row is a 3x2 cubemap layout (the unverified lead in `06-research.md`, "Some 360 videos are served in an equi-angular cubemap layout"). The stereo test video is 16:9 at every size, 8K included.
- **So** the roadmap's P8-2 (the SDK's equirect shape) cannot show YouTube's usual 360 formats, and P8-4 (cubemaps "only if needed") is needed. Stopped here, as `AGENTS.md` asks when a fix means changing the architecture. Options under "Waiting on you".
- **Until then:** `ImmersiveVideo.enabled` is false, so 360 videos play flat on the screen as before. Debug-only `sphere on`, `sphere-z N` and `projection` stay for the next attempt.

### 2026-12-18 — P8-1 done: projection read before playback; immersive videos badged in lists
- **Source:** the signed-in TV `player` response, read with the bench's `tvplayer --capture` on the three immersive test videos (one request each, 2 s apart, test account):
  - 360 mono `tR8ZtyhSDYw`: adaptive video formats say `EQUIRECTANGULAR`.
  - 360 stereo `G6-hgdatqFc`: `EQUIRECTANGULAR_THREED_TOP_BOTTOM`.
  - VR180 `4SuahQ5YRhg`: formats say `RECTANGULAR`; `playerConfig.vrConfig.partialSpherical` is true. Android VR calls the same formats `MESH`.
  - NewPipeExtractor gives no projection (P1-6), so the TV answer is the one source that covers every video.
- **`:youtube`:** `streams/VideoProjection.kt` (shape: flat, 360, VR180; stereo: mono, top-bottom, left-right; YouTube's own name kept). `history/TvPlayer.kt` makes the read-only TV `player` call. `TvHistoryReporter.start(info)` reuses its answer for the tracking URLs, so a played video still costs one `player` call. That call is now made on every account (it is a read); the write guard still refuses the history pings on any account but the test account.
- **Lists:** `VideoItem.immersive`, from the tile's "VR180" or "360°" badge (TV `metadataBadgeRenderer.label`; search `badgeViewModel.badgeText`, seen in a `raw search query=vr180` capture). Grid tiles and Up next show it top left.
- **App:** before each video's first start it fetches the TV answer (5 s timeout; on failure it plays flat and skips history), logs `projection …`, and keeps it for resumes and Try again. Debug `projection` prints it.
- **Bench:** `projection VIDEO_ID...`. `doctor` has a new `projection` line on the 360 test video.
- **Checks:**
  - `projection tR8ZtyhSDYw G6-hgdatqFc 4SuahQ5YRhg 9bZkp7q19f0`: SPHERE_360 MONO, SPHERE_360 TOP_BOTTOM, VR180 LEFT_RIGHT, flat. Tracking URLs present for all four.
  - `doctor`: all 18 lines pass, 21 InnerTube requests, 0 writes.
  - Headset, debug build, `goto search vr180`: every result tile shows a "VR180" badge top left (screenshot looked at, not kept: the results show third-party thumbnails).
  - Headset, `select tR8ZtyhSDYw`: `projection SPHERE_360 MONO (EQUIRECTANGULAR)`, then `History: playback reported at 0 s` with no second `player` call.
  - New tests: `VideoProjectionTest` (7), a tile badge test in `TvFeedParserTest`. `:youtube` and `:app` tests pass.
- **VR180's eye layout** (left-right) is taken from Google's VR180 format and is for P8-3 to check.

### 2026-12-18 — R29: one fallback to a lower quality after the resume is refused too
- When the resumed video (fresh lookup) is refused with 403 again, the app plays the next lower quality, another format, from that same lookup's URLs, from where it stopped. Once per video; only then "Couldn't continue this video." Only when the refused format is the video's (`Recovery.fallbackHeight`; a refused audio format gives up as before). No new lookup is made.
- Why: the refusal seen on 18 Dec stuck to one piece of one format across three lookups and 25 minutes, while the bench fetched it fine.
- Headset check with debug `fake-403` (asks YouTube for nothing), `9bZkp7q19f0`: first `fake-403` → resumed at 10 s from a fresh lookup (1080p); second at 29 s → "403 again on itag ? at 29 s: falling back to 720p"; played on to 36 s, 0 dropped.
- Whether another format escapes a real refusal is not yet seen. 4 new tests in `RecoveryTest`.

### 2026-12-18 — P7-5 agent check: the 30-minute soak passes
- Debug build, test account, `play xeXV1KoX034` (30:18, 2160p60), no seeks, autoplay off for the run and back on after. `pos` every minute.
- Session line: VP9 3840x2160 in hardware, 108,944 frames rendered, 0 dropped, 0 stalls, played to the end (1818 s), 948 stream requests, no refusal.
- The whole log (`captures/p7-5/soak.log`, not committed): no error or warning line from QuestTube or the player. The warnings present are the system's (`RuntimeTelemetryThread`, `HorizonStandalone`, `OVRInput`).
- The `play` command drives the player directly, outside `Watching`, so this run reported no history.
- P7-5's other agent check, the Phase 5 walk-through on the release build, is the one you stopped on R29.

### 2026-12-18 — Polish list cleared: the search bar's frame; History tiles' age
- **Search bar (P4-4 note):** the frame was too short for its text, and the search icon was tiny. The cause: the bar was enlarged by giving it a 3× `LocalDensity`. That scales its text, but the UI Set reads the bar's height (46 dp) and icon size (24 dp) through `dimensionResource`, which divides by the density, so those stayed small. The bar is now laid out at its own size and drawn 3× larger through a graphics layer (`Modifier.scaledUp` in `ui/SearchPage.kt`). Frame, icons and text grow together, and Compose maps pointer input through the layer.
  - Headset, debug build, `goto search`, then `type rick ast`: the text sits inside a full-height rounded frame, with a normal search icon and the microphone at the right, and suggestions below (`captures/screens/p7-polish-search-bar.jpg`).
  - Yours: point at the bar and check the system keyboard still comes up, and the mic still works.
- **History tiles show no age:** nothing to fix. The TV client's History response (`captures/history-FEhistory-p1.json`) carries title, channel, view count and duration for each tile, and no age or watched date anywhere. The other feeds carry "… ago" text, and those tiles show it.
- `:youtube` and `:app` unit tests pass.

### 2026-12-18 — P7-6 done: README, "When YouTube breaks playback"
- `README.md` rewritten: it still described Phase 0. It now covers the modules, both builds (`com.questtube` and `com.questtube.debug`), and the new section **When YouTube breaks playback**:
  1. Find out what is broken: Settings → Help → Diagnostics on the headset, `doctor` and `resolve --resolver …` on the PC, the `QuestTube/Playback` log line.
  2. What each failure message on the screen means, with the exact texts from `playback/Failures.kt` and the R29 countdown.
  3. Fixes, cheapest first, as architecture §4.8: update NewPipeExtractor, refresh `ClientProfiles.kt` from yt-dlp and YouTube.js, fix the named parser against a fresh capture in `captures/`, then read what yt-dlp did.
  4. What not to do: request loops, bursts, retrying a 4xx, writes on the main account, bumping the Spatial SDK alongside.
- Check: the section exists, and every command, menu label and screen text in it was checked against the code (`Main.kt`, `Resolve.kt`, `SettingsScreen.kt`, `Failures.kt`, `QuestTubeActivity.kt`).

### 2026-12-18 — P7-4 done: headset off pauses, headset on resumes
- **How:** `AppSystemActivity` in Spatial SDK 0.15.0 has `onHMDUnmounted()` and `onHMDMounted()` (listed in the 0.15.0 reference without descriptions). The activity overrides them:
  - Off: if a video is playing, it pauses and remembers that the pause was the app's.
  - On: it resumes only a pause the app made, and only if the video is still open. A video you paused yourself stays paused.
  - Lines under `QuestTube/Lifecycle`: headset off and on, activity pause and resume, and OpenXR session state.
- **Checks on the headset, 16:30 to 16:32**, with the proximity sensor switched back to normal to stand in for taking the headset off, then overridden again:
  - Playing `9bZkp7q19f0`: off → "headset off: paused at 16155 ms"; the transport read `playing false` 25 s later. On → "headset on: resumed at 16158 ms", then 0:27 and 0:33 five seconds apart, playing.
  - Paused by command at 0:37: off → "nothing playing"; on → "nothing to resume", and it stayed paused at 0:37.
  - The OpenXR session stayed focused and the activity was not paused during a 30 s removal. Sleep after a longer removal was not tested on the desk; it is on your list.
- The proximity sensor is overridden again, as before the test.

### 2026-12-18 — P7-3 done: performance with menus open and while scrolling
- **Method:** debug commands drove the app on the test account; the compositor's once-a-second VrApi line was kept for 20 s per step. Lists were scrolled through the stick's own path (`hover <list>`, then `depth -1` and `depth +1` for 5 to 6 s each), so the same code as a held stick ran.
- **Power:** the USB cable stayed in and the headset was charging (74%), so these numbers may be a little better than on battery. Clocks stayed low (CPU 1920 MHz, GPU 492 to 599 MHz), well short of their ceiling.
- **Results** (Stale = frames the compositor had to reuse because the app's frame was late):

  | Step | Rate | Stale frames | GPU busy |
  | --- | --- | --- | --- |
  | Home, idle | 90/90 | 0 | 27% |
  | Home, scrolling | 90/90 | 10 in 20 s; again 6 in 38 s | 46 to 51% |
  | 2160p60 video, no menus | 120/120 | 0 | 63% |
  | Video, menus up | 120/120 | 0 | 65% |
  | Video, player menu open | 120/120 | 0 | 72% |
  | Video, scrolling Up next | 120/120 | 0 | 80% |
  | Video, scrolling details | 120/120 | 2 in 20 s | 80% |

  - The video session across all video steps: VP9 3840x2160 in hardware, 7599 frames rendered, 0 dropped, 0 stalls.
  - The app's frame time stayed about 4 ms on Home and 5 ms during video, against 11.1 ms at 90 Hz and 8.3 ms at 120 Hz.
- **What costs:** on Home, scrolling made 91 frames run late (12 to 13.7 ms against 11.1 ms) in 38 s; idle made none. Most were absorbed, and 6 became stale frames, single ones and spread out.
  - Experiment: a build with the page panel's mip chain switched off made 22 late frames and 1 stale frame on the same scroll. So most of the cost is rebuilding the 12-level mip chain each time the page redraws. The floor glow and reflection read that chain (P6-4); the reflection reaches the coarse levels at the floor's grazing angle, so the chain cannot be shortened. The experiment was reverted.
  - The UI thread does not stall rendering, so the panels stay in the app's process, as planned.
- **Decision:** none needed now. About 0.2% of frames are reused while the Home page is scrolling, one at a time, and none while watching. If you ever see a stutter while scrolling Home, the fix is to stop the page glow during a scroll and bring it back when the list stops.
- **Also seen:** with the controllers lying still on the desk, the SDK logs about 175 warnings a second that the controller has no valid pose. This happens only while the controllers aren't tracked, so it is a desk-testing artefact and nothing was changed.
- Logs: `captures/perf-p7-3/` (not committed).

### 2026-12-18 — P7-2 done: resolver chain health and a diagnostics page
- **Resolver chain** (`:youtube`, `streams/ResolverChain.kt`):
  - The order stays NewPipe first, Android VR second (D1).
  - "Remember the last working resolver" was not taken literally. Putting Android VR first after one NewPipe miss would bring back its 403 at about 60 s (Phase 2). Instead, a resolver that fails with an error is moved to the back for 10 minutes, and only when a later resolver plays the same video. A video that no resolver can play moves nobody.
  - The bot-check pause is unchanged.
  - The chain records, per resolver, the last success, the last failure and its reason, and which resolver served the last video. `health()` returns this.
- **Diagnostics page:** Settings → Help → "Diagnostics: is YouTube working?".
  - It shows which resolver served the last video and each resolver's state (working, paused, moved back, not used yet).
  - "Run checks" runs the same read-only checks as `doctor` (`diagnostics/Doctor.kt`), one request at a time, and lists PASS or FAIL per line.
- **Debug:** `goto diagnostics` and `diagnostics-run`.
- **Checks on the headset, 16:05 to 16:07, test account:**
  - After playing `9bZkp7q19f0`, the page showed "Last video's streams came from: newpipe", "newpipe: working, last used just now" and "android_vr: not used yet".
  - "Run checks": all 17 lines PASS, including sign-in (@eriklensherr51), home, subscriptions, history, Watch Later, liked, playlists, watch, comments, channel, search, suggestions, both resolvers (1080p avc1 top format from each) and the TV player script. Screenshot `captures/screens/p7-2-diagnostics.png` (not committed; it shows the account handle).
- **Tests:** `ResolverChainTest` (5): the first resolver wins and is recorded; an error then a success elsewhere moves the broken one back; all failing demotes nobody; an unplayable video demotes nobody; a bot check pauses that resolver. All `:youtube` tests pass.

### 2026-12-18 — P7-1 done: the display matches the video's frame rate
- **What:** `display/DisplayRate.kt` picks the lowest Quest 3 rate that is a whole multiple of the video's frame rate, within 0.2%, so 23.976 counts as 24.
  - Rates: 72, 80, 90 and 120 Hz advertised; 96 and 100 Hz asked for exactly. Source: Meta's "Set Display Refresh Rates", updated 2026-11-08.
  - Examples: 24→72, 25→100, 30→90, 48→96, 50→100, 60→120.
- **How it is applied:** `display/DisplayRateSystem.kt`.
  - It uses `Scene.setPreferredDisplayRate`, or `Scene.requestExactDisplayRate` for 96 and 100 Hz. If an exact rate is refused, it falls back to an advertised multiple, or to the browsing rate.
  - It holds the rate while the next video starts, so it does not bounce through the browsing rate.
  - It goes back to the browsing rate (90 Hz, as the app starts) when no video is on screen.
  - The frame rate comes from ExoPlayer's video format.
- **Checks on the headset, 15:57 to 16:03:**
  - `dQw4w9WgXcQ` (25 fps, AV1 2160p) → **100 Hz**, accepted as an exact rate. 1099 frames, 0 dropped in 43 s.
  - `xeXV1KoX034` (60 fps, VP9 2160p) → **120 Hz**. 2601 frames, 0 dropped in 43 s. The compositor (VrApi) held FPS=120/120 with Stale=0 and GPU about 61%. It reported an occasional single torn frame (Tear=1).
  - `9bZkp7q19f0` (24 fps) → **72 Hz**.
  - Home → back to **90 Hz**.
  - The headset was on AC power.
- **Also fixed:** the session line showed decoder "none" when ExoPlayer reused the last video's decoder for the next one. The name is now kept between sessions.
- **Debug:** `display` reports the current rate, the browsing rate and the wanted rate.
- **Tests:** `DisplayRateTest` (3). All `:app` unit tests pass.

### 2026-12-18 — P7-0 done: account switching (ACC-2)
- Your request of 18 Dec 2026, with the design you approved. New branch `phase-7` from `phase-6`.
- **Requirement:** ACC-2 is new. Roadmap row P7-0 is new. Architecture 4.3 and 11 are updated.
- **How it works:**
  - The account in use stays in `tokens.bin`, the one `YouTubeAuth` reads.
  - The other accounts are shelved, each in an encrypted file under `accounts/` (`auth/AccountShelf.kt`, same Keystore key).
  - Switching swaps files and sends nothing to Google. The app drops its pages and feed cache, and rebuilds the screen.
- **UI:**
  - Settings, Account section: "Switch to @…" for each saved account, "Add another account", and "Sign out…".
  - The sign-in screen offers "Use @… instead" for each saved account.
- **Intents:** `AddAccount` (Browsing to SignedOut, keeping the account) and `AccountSwitched` (any state to Home).
- **Debug commands** (DEBUG builds only):
  - `accounts` lists the account in use and the saved ones;
  - `switch <n>` switches to one of them;
  - `add-account` starts adding one;
  - `feed` now gives a fingerprint of the feed's video ids, to compare feeds without printing them.
- **You confirmed on the headset (18 Dec 2026):** "Works as planned". @eriklensherr51 was added back and is the account in use; @Cinkadeus is saved.
- **Tests:** `AccountShelfTest` (5) and new `ReducerTest` cases. All `:app` unit tests pass.
- **Bug found and fixed on the headset:** switching from Home to Home is no change of state, so the store skipped the transition and Home kept the last account's feed. The switch now drops the pages itself, and the screen's pages are keyed on an account counter.
- **Headset checks, 15:44 to 15:49:**
  - You added @eriklensherr51 beside @Cinkadeus with a code.
  - **Switching:** `switch` both ways changed the account in use and the Home feed:
    - @Cinkadeus: 17 items, fingerprint 74b4a7b8.
    - @eriklensherr51: 46 items, aae1f07b.
    - @Cinkadeus again: 18 items, e17278a7. Its home feed reshuffles on each load.
  - Settings showed "Signed in as @Cinkadeus" with "Switch to @eriklensherr51" (`captures/screens/p7-0-main-settings.png`, not committed).
  - **Writes on @Cinkadeus are still refused before sending:**
    - Like: `Rate(rating=LIKE) failed, rolled back: WriteRefusedException: writes go only to the test account until Phase 7`.
    - History reporting: refused the same way.
  - **Sign-out of the test account:** revoke HTTP 200, then "switched to @Cinkadeus" and its Home feed loaded. The main account was never signed out.

### 2026-12-18 — Phase 6 closed
- Your headset checks, 18 Dec 2026, all yes:
  - It reads as a television in a dark room.
  - It does not flicker on fast cuts or pull your eye off the picture.
  - The default intensity is what the sliders are set to.
  - The page glows while browsing. You may change that later.
- New request: switch quickly between signed-in accounts from Settings. Not in the requirements yet. The design is proposed and waiting on your OK.

### 2026-12-18 — P6-4 done, and the Phase 6 agent checks pass
- **P6-4, glow while browsing:** the page on the screen lights the floor and reflects in it, as the picture does while playing. So the "plain dark floor" fallback in the roadmap is not needed.
  - The Screen UI panel is registered with 12 mips: `UIPanelSettings` is wrapped so its `PanelConfigOptions.mips` can be set.
  - `GlowFloorSystem` switches the floor's picture: the video while it plays, the page otherwise.
  - Screenshot at 15:31: the Home grid lit the floor and showed in it, mirrored (`captures/screens/p6-4-home.png`, not committed: it shows the feed).
- **Check: solid colours tint the floor.** Test video `DVvpPhY-a5Y`, headset screenshots 15:33. Mean RGB of the picture and of the floor in front of it:

  | Picture | Screen | Floor |
  | --- | --- | --- |
  | Red | 255, 0, 0 | 76, 17, 15 |
  | Green | 0, 219, 0 | 24, 56, 9 |
  | Blue | 45, 26, 219 | 29, 22, 54 |
  | Black | 0, 0, 0 | 27, 21, 16 |

  Images (left eye): `planning/spikes/img/P6-check-red.jpg`, `-green.jpg`, `-blue.jpg`.
- **Check: dropped frames no worse than the baseline.** The same videos as P6-2, glow on, counters read at about 46 s (before R29's 60 s):
  - 1080p (`9bZkp7q19f0`): `c2.qti.vp9.decoder` (hardware), 1920×1080, 1102 rendered, 0 dropped, 0 stalls.
  - 2160p60 (`xeXV1KoX034`): `c2.qti.vp9.decoder` (hardware), 3840×2160, 2769 rendered, 0 dropped, 0 stalls.
  - The Phase 2 and P6-2 baselines were 0 dropped too. The headset was on AC power, as in the baseline.

### 2026-12-18 — P6-3 done: the floor shader
- You saw it on the headset (18 Dec 2026): "PERFECT in its position and clarity". You then had the light pool turned down (0.05) and the reflection 15% down (0.85), and asked for sliders in the player menu. Seeing them there: "That is PERFECT."
- **What it is:**
  - The floor is a 60 m quad drawn with `questtube_floor`, built from Meta's hero lighting shader (MIT, notice in `app/src/shaders/heroLighting.glsl`).
  - It is fed by the main picture on the readable path (12 mips) and by `GlowFloorSystem`: the screen's pose and size, the viewer's head, and the picture's texture.
  - The floor fades to black 6 to 16 m from the viewer, so it has no visible edge (you asked, 18 Dec 2026).
- **Placement:** three things were wrong before the glow landed under the screen. `03-architecture.md` section 9 has the details.
  - The curved panel's entity sits at the curve's centre. The rig's pose is the screen's face.
  - The floor mesh's coordinates run opposite to the app's along Z.
  - The screen-relative space is now built in the mesh's own coordinates.
  - The debug view `floor-debug on` was what showed it: it paints the shader's screen foot (red), the viewer (green), metre lines and the front side (blue).
- **Settings:**
  - The player menu has a Floor row with Glow (light pool 0 to 0.2) and Reflection (0 to 1.5). They are saved in `settings` prefs.
  - Defaults: 0.05 and 0.85. 0 on both is the plain dark floor. This replaces the roadmap's off/low/normal.
- **NDK:** 27.0.12077973 installed with your OK (via the `android` CLI, `cmdline-tools/latest/bin/android.exe sdk install ndk/27.0.12077973`).
- **Floor base:** linear grey 0.008. It was grey 0.16 on the old floor, and you asked for it darker.
- **Removed:** the P6-2 spike code (`Glow.kt`, `GlowCopy.kt`, the `glow-mode` command) and the old `DarkRoom.kt` floor and test light.
- **Debug commands** (DEBUG builds only): `floor`, `floor <grey>`, `floor-glow <strength> [gain]`, `floor-light <x>`, `floor-reflect <x>`, `floor-debug on|off`.

### 2026-12-18 — D4 closed: a floor shader, not a point light
- You compared G2 and G1H on the headset: both worked, but the point light puts a single spot on the floor. You want a soft glow, like a television in a dark room.
- Decision: G2 (the main picture on the readable path) feeding a floor shader adapted from Meta's Premium Media sample (MIT). The shader lights the floor from the screen's whole rectangle, coloured by the picture blurred to a few pixels, and adds a faint blurred reflection. `03-architecture.md` section 9, roadmap P6-3 and P6-4, and D4 are updated.
- The sample targets Spatial SDK 0.15.0, our version. Custom shaders need the NDK's `glslc`, which is not installed.
- You asked for a darker floor. Grey 0.06 is set live for you to look at; the default in code is unchanged until you confirm.
- The headset is back on glow mode `off`.

### 2026-12-18 — P6-2 spike run: G1 cannot run as planned; G2 and G1H both clean
- Report: `planning/spikes/P6-glow.md`.
- **G1 as planned is impossible:** Horizon OS has no software AVC, VP9 or AV1 decoder (only VP8 and MPEG-4). This contradicts D4's default, so the choice is yours (see "Waiting on you").
- **G2** (the main picture on the readable path) and **G1H** (the 144p copy on the hardware decoder):
  - both kept 0 dropped frames at 1080p and 2160p60, as the baseline did;
  - both lit the floor in the picture's colour.
  - G1H's copy dropped no frames and stayed 60 to 75 ms behind.
- 4320p was not tested: no resolver gives it (as in P2-3).
- **R29 recovery seen working:** a 403 at 61 s on the 4K60 video was resolved again and resumed at 61 s.
- Spike code (debug only): `glow-mode <off|g1|g1h|g2>` (from the next start), `glow`, `scene/Glow.kt`, `playback/GlowCopy.kt`. The headset is back on `off`.
- The headset was on AC power during the runs.

### 2026-12-18 — P6-1 done: the floor catches light without mirroring
- New branch `phase-6` from `phase-5`.
- **Floor material** (`scene/DarkRoom.kt`, `FloorLook`): metallic 0, roughness 0.7, base grey 0.16 as before. The Phase 0 floor (metallic 0.25, roughness 0.28) showed the light as a sharp streak, a reflection.
- **How it was tuned:** a debug point light where the glow will sit: the screen's lower edge, 0.3 m toward you (`TEST_LIGHT_FORWARD`). Red, intensity 3, range 4. Floor settings compared in headset screenshots:
  - 0.25 / 0.28: sharp streak.
  - 0 / 0.5 and 0.1 / 0.6: still streaky.
  - **0 / 0.7: a soft round pool with a slight sheen. Chosen.**
  - 0 / 0.9: flat and faint.
- With 0 / 0.7, red, green and blue test lights each gave a soft pool of their own colour (13:41). The screenshots are in `captures/screens/p6-1-*.png`, not committed, because the Home feed shows in them.
- The pool is small because the light sat only 0.15 m above the floor: the screen was 4.31 m away and pitched down 6°. Placement, intensity and range are P6-3's job.
- Debug commands (DEBUG builds only), for P6-3 as well:
  - `floor` reports the material; `floor <metallic> <roughness> [grey]` sets it.
  - `test-light <r> <g> <b> [intensity] [range]` (linear RGB) / `test-light off`.
  - `sun <scale>`: 1 is the normal dim sun, 0 leaves only the ambient light.
- `:app` tests pass.

### 2026-12-18 — Search keyboard fixed
- You confirmed on the headset that search works (18 Dec 2026).
- **Cause:** the manifest lacked `<uses-feature android:name="oculus.software.overlay_keyboard" android:required="false" />`, which Meta's Spatial SDK template declares ("Add Spatial SDK to an existing Android app", docs updated 2026-12-18). Without it the Quest keyboard turned the app's request down.
- The forum workaround (`FLAG_ALT_FOCUSABLE_IM`) could not have helped: the SDK's `AppSystemActivity.onCreate` already adds that flag (`0x20000`, seen in the 0.15.0 bytecode).
- **Headset, 13:36:10:** a tap sent to the screen panel's virtual display (`adb shell input -d 518 tap 1440 180`, display id from `dumpsys window displays`, the 2880×1620 one) focused the search bar. `KeyboardInputMethodService` logged `onStartInputView` and `onWindowShown`, and `ImeTracker` logged `onShown`. Before the fix the same request ended in `onFailed at PHASE_IME_ON_SHOW_SOFT_INPUT_TRUE`. The screenshot shows the system keyboard below the search page (`captures/screens/kbd-1.png`, not committed).
- A debug command that focused the bar from code was tried and removed: without a real touch the panel window has no input focus, and the request failed in the app (`PHASE_CLIENT_REQUEST_IME_SHOW`). To drive text fields without controllers, tap the panel's display with `input -d <id> tap`.
- **Proximity sensor:** an app cannot turn its own headset's proximity sensor off. Meta documents only PC-side commands: the Developer Hub toggle, and the broadcasts `adb shell am broadcast -a com.oculus.vrpowermanager.prox_close` / `prox_far` ("Use scriptable testing services", Meta docs).

### 2026-12-17 — Search keyboard bug found
- You found that pointing at the search box and pulling the trigger brought up no keyboard. Fixed 18 Dec 2026 (entry above).

### 2026-12-17 — Your Phase 5 notes: top bar without a card; trigger shows the bar
- You passed the Phase 5 headset checks ("all working as designed"). D7 closes on the default.
- **Top bar:** no card behind it, like the transport bar. The clock and battery have the same soft shadow as the times (`TextShadow` in `ui/Theme.kt`). See `planning/spikes/img/P5-topbar-clear.jpg`.
- **Trigger shows the bar without pausing.** While watching with the menus hidden:
  - A trigger press shows the transport bar alone. It stays up while the video plays, so you can scrub or open Settings without pausing.
  - A trigger press away from the bar hides it again and closes the settings menu.
  - A trigger press on the bar or the open menu is a click there, and the bar stays. The bar reports the pointer only over what it draws, not over the empty part of its panel.
  - B, leaving the video, or another video clears it.
  - Debug command `trigger` (the press, with the pointer off the bar).
- Headset: `trigger` while playing showed the bar at 0:21 with the video still running (`planning/spikes/img/P5-trigger-bar.jpg`). `trigger` again hid it (bar alone false, still playing), and a third press showed it again. A click on the bar itself needs a pointer: you tried it and it works.
- 99 `:app` tests pass.

### 2026-12-17 — Phase 5 agent checks pass
- **Scripted walkthrough** by debug command, a screenshot at each step. Steps 4 to 7 are saved in `captures/screens/P5-walk-*.jpg`, which is git-ignored because the channel and History pages show the test account's feeds. Steps 1 to 3 were looked at but not saved:
  1. `select xeXV1KoX034` from History: the page gives way to a bare dark screen while the video loads.
  2. Play: the picture alone, nothing else on screen.
  3. `b`, menus on: top bar with clock and battery, the seek bar at 0:30 / 30:18, Settings.
  4. `b`, menus off: the picture alone again (`planning/spikes/img/P5-walk-menus-off.jpg`).
  5. `seek 30`: position 2:19. The seek readout had already faded by the time the screenshot was taken; P5-2's image shows it.
  6. `b`, then `channel-row`: the channel page for the video's channel, with playlists and videos.
  7. `back`: History, the page the video was started from (the back stack in `03-architecture.md`).
- **Like read back by the CLI, then removed:** done in P5-6.
- **History:** the video was at the top of History after about 38 s of play (P5-8).
- **Live:** 60 s of play, 1935 frames rendered, 0 dropped (P5-7).
- **Quality switch:** to 1080p, first frame after 449 ms at the same position (P5-5).
- Still unproven on the headset: R29's delayed recovery, because the refusal stopped happening.

### 2026-12-17 — P5-9 done: failures say why and offer a way on
- **A video that cannot play** (private, removed, age-restricted, region-locked, or the bot check): the screen shows YouTube's reason, e.g. "This video is unavailable.", with Try again and Play next. Resolvers wrap that reason in their own text; only the quoted reason is shown (`playback/Failures.kt`).
- **No format the headset decodes:** "This headset can't decode any of this video's formats."
- **Other player errors** (decoder and so on): "This video can't play here." with Play next. An HTTP refusal other than R29's first 403 reads "Couldn't continue this video." with Try again.
- **A dropped connection** (Media3's network errors, after its own load retries):
  - "Connection lost. Trying again…", then the same media is prepared again from where it stopped, after 2, 5 and then 10 s.
  - After the third try fails: "Couldn't continue this video." with Try again.
  - After a minute of playing, the tries start over. A 4xx is never retried; that is R29's path.
- **Play next** follows the playlist, else related videos. When the failed video has no related list of its own, the previous video's is used. The button hides when there is nothing to play.
- The screen UI replaces the video whenever a problem shows, so no frozen frame stays up.
- Debug (DEBUG builds only):
  - `drop-connection <s>`: every new media request fails as a lost connection would, with nothing sent. It is a wrapper on the HTTP source, so the headset's Wi-Fi is never touched.
  - `problem`, `play-next`; `retry` now presses the problem page's Try again.
- Tests: `FailuresTest` (2). 99 `:app` tests pass.
- Headset:
  - `select aaaaaaaaaaa` (no such video): "This video is unavailable." with Try again and Play next (`planning/spikes/img/P5-9-unavailable.jpg`).
    - First, the related list was empty, so Play next did nothing. Fixed with the previous video's list.
    - After the fix, from xeXV1KoX034 then `select aaaaaaaaaaa`, `play-next` → UZ9uyQI3pF0.
  - `drop-connection 15` and a jump to 10:00 (not yet loaded) showed "Connection lost. Trying again…". It recovered by itself after 2 tries and played on past 11:20; the count went back to 0 a minute later.
  - `drop-connection 60` and a jump to 25:00: 3 tries, then "Couldn't continue this video." Once the drop ended, `retry` resumed at 25:00 and played on.

### 2026-12-17 — P5-8 done: playback goes into your History
- Once a video's first frame shows, the app reports the playback through the Phase 1 `TvHistoryReporter`: one TV `player` call for the tracking URLs, then the start ping.
- Then, every 10 s of wall time, it reports the span just watched. Leaving the video reports the last few seconds.
- A span counts only when playing explains it (`playback/WatchSpans.kt`, pure, 2 tests): a jump forward or back is a seek, and a paused span has no progress. Neither is reported as watched. Speed is allowed for.
- It goes through the same write guard as like and save, so it is test-account-only until Phase 7. A failure stops reporting for that video; nothing is retried.
- Debug: `history` shows the reporting state. Logs under `QuestTube/History`. 97 `:app` tests pass.
- **Phase 5 agent check, History top after 30 s:**
  - Before, the top of the test account's History was xeXV1KoX034.
  - Home, `open 3` (IHIu-4lTBfY): "playback reported", then 4 spans to 42 s over 38 s. `back` added the last one: "done, 5 spans".
  - Bench `history`: the top is now IHIu-4lTBfY. This is the one test write that is not undone, as in P1-9.

### 2026-12-17 — P5-7 done: live streams
- Live plays through YouTube's HLS manifest, as since Phase 2. What's new is in the transport bar:
  - At the live edge, the left reads **● LIVE** in red. Within 30 s of the newest point counts as the edge, because the player starts a live stream a few 5 s segments back.
  - Behind the edge, it reads how far behind ("−1:15") and shows a **Go live** button. Live has no total time.
  - The seek bar spans the DVR window. Dragging or hovering reads in time behind live, and the stick seeks inside the window.
- `PlaybackController.isLive`, `behindLiveMs`, `goLive()` (the player's default position). `TransportTime.liveLabel` / `atLiveEdge`, with 1 new test. 95 `:app` tests pass.
- Live tiles in Up next already carry a LIVE badge. The quality menu reads "Set by the stream" for live.
- Debug: `golive`; `transport` reports live, time behind, and the window.
- Headset, rFZHOHl-L8A (the live test stream, still live; bench `live` shows 6 variants up to 1080p):
  - Opened at "LIVE (behind 14 s of a 3600 s window)": hardware H.264, 1920x1080.
  - `seek -60` → "−1:12". `seekto 600` → "−50:01". `golive` → "LIVE (behind 15 s)".
  - **60 s of live play:** 1,935 more frames at 30 fps, 0 dropped, no new stalls. The 3 stalls on the session were the earlier jumps back.
  - Screenshot `planning/spikes/img/P5-7-live.jpg`: "−1:15" with Go live and Settings. The screen was turned 95° to frame it, then put back.

### 2026-12-17 — P5-6 done: like, dislike, subscribe, save, with instant UI and rollback
- `:youtube`:
  - `YouTubeActions.dislike`, at `like/dislike` with the same body as like. The path comes from YouTube.js `LikeEndpoint` (`LIKE_API_PATH`, `DISLIKE_API_PATH`, `REMOVE_LIKE_API_PATH`), read 17 Dec 2026.
  - `VideoDetails.rating`, from the TV `next` response's `transportControls` like button (`likeStatus`).
  - Bench `dislike VIDEO_ID` round trip; `watch` prints the rating. Parser test updated. 63 `:youtube` tests pass.
  - Bench, test account: `dislike xeXV1KoX034` → disliked OK, undo OK (6 requests, 2 writes).
- Left panel:
  - Like and Dislike side by side, then Save to Watch later. Under the channel row, Subscribe / Subscribed.
  - A press shows the new state at once, and the button dims while its write is in flight. A second press meanwhile does nothing, so taps never queue requests.
  - On failure only that field goes back, and the panel reads "Couldn't change … Nothing changed." Nothing retries.
  - Logic in `state/Engagement.kt` (pure, `EngagementTest` 4). 94 `:app` tests pass.
- Saved: no response says whether a video is in Watch later. It shows as saved only when the loaded Watch later page holds it, or after you save it.
- After a write, the library page it affects (Liked, Subscriptions or Watch later) reloads on your next visit. It stays put while a playlist from it is playing.
- Write guard in the app, `QuestTubeActivity.writeGuard`:
  - Until your own account signs in (end of Phase 7), the app writes only on the test account named in `~/.questtube/config.json`.
  - The name reaches `BuildConfig.WRITE_ACCOUNT` at build time. Only the generated build file holds it, so it is not in git.
  - Any other account, or no config, is refused before a request is sent.
- Debug commands: `engagement`, `like`, `dislike`, `save`, `subscribe`, `fail-next-write`.
- Headset, test account, xeXV1KoX034. Every write was undone in the same run:

  | Press | App state | Bench read-back | Undone, bench read-back |
  |---|---|---|---|
  | Like | LIKE | in Liked | not in Liked |
  | Dislike | DISLIKE | `rating: DISLIKE` | `INDIFFERENT` |
  | Save | saved true | in Watch later | not in Watch later |
  | Subscribe | subscribed true | `subscribed=true` | `subscribed=false` |

  `fail-next-write`, then Like: the rating went back to INDIFFERENT, the notice showed, and the log reads "Rate(rating=LIKE) failed, rolled back: WriteRefusedException". Nothing was sent.
- Phase 5 agent check "Like read back by the CLI, then removed": done (first row).

### 2026-12-17 — P5-5 done: player settings inside the transport panel
- A Settings button sits at the right of the transport bar. It opens a menu above the bar, inside the same panel (no `Popup` or `Dialog`). The menu has three columns:
  - Quality: every height the video offers that the decoder plays here, highest first, as "2160p60". The one playing is marked.
  - Speed: 0.5x to 2x, Normal marked.
  - Screen: Curved / Flat, the same setting as in Settings.
- The menu closes with Close, or when the menus hide.
- Quality change: the same lookup's streams are played with the new cap from the current position. No new request to YouTube (`YouTubePlayback.start`).
- `FormatSelector.qualities()` in `:youtube` lists exactly the heights `select()` can pick (1 new test, 63 `:youtube` tests pass).
- The transport panel is now 1.24 m tall and transparent. The bar is its bottom 0.36 m, in the same place as before. `03-architecture.md` 6.3 is updated, and also records that the buttons were removed.
- Debug commands: `menu`, `qualities`, `quality <height>`, `speed <x>`. 90 `:app` tests pass.
- Headset (xeXV1KoX034):
  - `qualities`: 2160p60, 1440p60, 1080p60, 720p60, 480p, 360p, 240p, 144p; playing 2160p60 VP9.
  - `quality 1080` at 30 s → "chose vp9 1920x1080@60", **first frame 449 ms after the switch**, at the same position. The phase check asks for under 1 s.
  - `speed 2`: 18.8 s of video in about 9 s. Back to Normal and 2160p after.
  - Screenshots, kept in `captures/screens/` because they show commenters and the test account's suggestions:
    - `P5-5-menu-upnext.jpg`: the menu open over the video, with Up next on the right.
    - `P5-3-details.jpg`: the left panel with title, counts, channel, description and comments.
  - To frame them, the screen was turned 90° and 115° and then put back (yaw -2.3, pitch 4.4).

### 2026-12-17 — P5-4 done: Up next, autoplay, playlists in order
- `ui/UpNextPanel.kt` replaces the right panel's placeholder while watching:
  - "Up next" and an Autoplay on/off button, the same saved setting as in Settings.
  - When the video came from a playlist: the playlist's name, "n of N", and its videos with the playing one outlined.
  - Then related videos: thumbnail, duration or LIVE, title and channel.
- Related videos: the first page comes with the details request. More load as the list nears its end, one request at a time.
- Playlists: a video opened from a playlist, from Watch later or from Liked plays on through that page's videos in order. YouTube treats the last two as playlists too.
  - The order is read live from the page's pager, and its next page loads when you near the end.
  - Picking a related video leaves the playlist, as on YouTube.
- When a video ends with autoplay on, the next one plays: the playlist's next video, then the first related one.
- `state/UpNext.kt` (pure) decides next, previous, and when the queue needs its next page. `PlaybackController.onEnded` is new.
- Next and previous are on the panel (pick any video) and in the debug commands `next` and `previous`. Previous goes to the playlist's previous video, or restarts the video. The transport buttons for them are gone at your request.
- Debug commands: `upnext`, `next`, `previous`, `more-related`.
- Tests: `UpNextTest` (4). 90 `:app` tests pass.
- Headset:
  - History, `open 1`: 30 related; `more-related` → 59 in 2 pages. `next` played the first related video, which came with its own 30.
  - Watch later, `open 2`: "playlist 2 of 8". `next` → 3 of 8, `previous` → 2, `previous` → 1.
  - Autoplay on: jumping to 5 s before the end of video 1 moved on to 2 of 8 by itself.
  - Autoplay off: video 2 stayed on its last frame at 8:28 / 8:28. Autoplay is on again.
  - No screenshot: the headset faces the floor.

### 2026-12-17 — P5-3 done: the left panel shows the video's details and comments
- `ui/VideoDetailsPanel.kt` replaces the placeholder while watching:
  - Title; views and date; likes.
  - The channel row with avatar and subscribers. Pointing at it and clicking opens the channel page.
  - The description, four lines with Show more / Show less.
  - "Comments · count", then the comments: author, date, text, likes and replies.
  - "Comments are turned off" when they are, and a Try again on errors.
- Requests:
  - One `next` call when a video starts (`TvYouTubeWatch.watch`). Its related list will feed P5-4.
  - Comments are fetched only once the menus open, then a page at a time as the list nears its end (`browse/CommentPager.kt`). One request at a time, never retried unless asked.
- The stick's forward/back scrolls the panel while the pointer is over it (D6). Left/right still seeks.
- The side panel is 0.9 m wide, so its text is a step smaller than the screen's (30/26/24/22 sp). Styling is for the end.
- Debug commands: `details`, `expand`, `more-comments`, `channel-row`.
- Tests: `CommentPagerTest` (2). 86 `:app` tests pass.
- Headset (xeXV1KoX034):
  - Menus hidden: details loaded, comments 0, so no comment request.
  - `b`: 20 comments in 1 page. `expand`: description open. `more-comments`: 40 in 2 pages.
  - Holding the stick over the panel for 14 s scrolled it to item 92 and loaded pages 3–6 by itself, 120 comments in all.
  - `channel-row`: `Browsing(Home > History > Channel(UCRauo6y9tx0FB0OLLtqLA-g))`, playback stopped. `back` → History.
  - No screenshot: the headset faces the floor.

### 2026-12-17 — Transport: buttons removed, bar shows while paused (your requests)
- The buttons under the seek bar are gone; the controller already does all of them. The panel is now the seek bar with elapsed and total time under it. `04-roadmap.md` P5-2 is updated to match. The debug commands `previous`, `seek` and `pause` stay.
- With the menus hidden, the bar shows on its own while the video is paused, and for 1.5 s after a seek. It does not show while the loading or problem page is up. `PlaybackController.paused` mirrors `playWhenReady` for the layout system.
- Headset: playing → `bar alone false`; `pause` → `bar alone true`; `pause` again → false. No screenshot: the headset faces the floor again.

### 2026-12-17 — Transport bar without a container (your request)
- The transport panel now uses the SDK's transparent panel theme (`PanelStyleOptions()` default), and the bar draws no fill. The seek bar and buttons float over the video, and the buttons keep their own backgrounds. The times have a soft shadow and are now white, so they read over bright video.
- Headset screenshot with the menus open: `planning/spikes/img/P5-2-transport.jpg`. It is P5-2's first screenshot; the headset faces forward again.

### 2026-12-17 — R29 recovery built (your choice: resolve once more)
- On an HTTP 403 mid-video, the app stops the player, which puts up the loading page instead of a frozen frame. It looks the video up once more and resumes where it stopped. It does this once per video (`QuestTubeActivity.onPlaybackHttpError`).
- If that fails too, or for any other HTTP error, the screen reads "Couldn't continue this video." with Try again. Try again is your own action and resumes at the same spot. Debug: `retry` presses it; `transport` now also reports `re-resolved` and the problem text.
- First version, resolving at once: triggered on the headset (`seek 30`, `seek 10` at the start). The new lookup was refused at the same range (61.3 s) 4 s later, and the message showed. So YouTube remembers more than the URL. Earlier fresh starts made well past the first minute always played.
- So the one new lookup now waits until 65 s after the video started (`playback/Recovery.kt`, 2 tests). An early refusal shows the loading page for the rest of that time. 84 `:app` tests pass.
- Not shown working: the same trigger then played through without any 403, two runs in a row, before and after this change. In all, that trigger was refused 3 times out of 5. The delayed path is built, but no run has exercised it yet.
- Plays of this video for R29 today: 13 in all, one at a time, about a minute or two each, on the test account.

### 2026-12-17 — R29 investigated (you chose "investigate more first")
- Six more runs on xeXV1KoX034 (4K VP9, NewPipe, url client VISIONOS). Each opened the video fresh, so each had a new resolve and a new URL. One run at a time, no retries:

  | Run | What happened | Result |
  |---|---|---|
  | Untouched, twice | nothing | plays past 1:22 and 1:27 |
  | `seek 30`, `seek 10` just after start, twice (P5-2) | forward seeks in the first seconds | 403 at media 61 s |
  | E1: one `seek 10` at 4 s | one small forward seek | 403 at media 61 s |
  | E2: `seek 30` at 1:14 | a forward seek after the first minute | plays on to 2:20 |
  | E3: `seek 10` at 4 s, then pause 20 s | as E1, but real time catches up | plays on to 1:29 |
  | E4: `seekto 600` at 5 s | a far jump early on | plays on to 11:22 |

- What the traces show:
  - In E1 the seek fell inside data already loading, so the requests matched the clean run's, only sent about 10 s sooner. The 403 is on the first request past the one-minute mark.
  - That request is refused when sent 51 s after the start and served when sent 60.7 s after.
  - Reading: YouTube refuses a URL that reaches past its first minute of video in less than about a minute of real time. Once past that point, seeking is free (E2).
  - E4 does not fit a plain "media ahead of the clock" rule. The exact rule is not pinned down.
- What this means in use: only a forward seek in roughly the first minute of a video can trigger it, and at most once per video. A fresh resolve recovers (bench: HTTP 200 on the same range).

### 2026-12-17 — P5-2 done: transport panel; R29 reproduced; no more 4xx retries
- The transport panel (`ui/TransportBar.kt`) replaces the placeholder:
  - A seek bar you point at and drag. The knob follows while you hold, the time turns red, and the seek happens once on release. Hovering shows the time you would jump to. Loaded-ahead video is shaded.
  - Previous (back to the start until playlists exist in P5-4), −10, Play/Pause, +10, and Next (greyed out until P5-4).
  - Elapsed time on the left and the total on the right, `h:mm:ss` once a video reaches an hour. Read from the player 4 times a second.
- Seek readout: a seek made with the menus hidden (stick or command) shows the transport bar alone for 1.5 s (`PanelVisibility.visible(…, transportPeek)`).
- New `PlayerIntent.SeekTo`, `PlaybackController.seekTo`, `durationMs`, `bufferedMs`. Debug commands: `transport`, `seekto <s>`, `previous`.
- Tests: `TransportTimeTest` (4) and one visibility test. 82 `:app` tests pass.
- Headset (xeXV1KoX034, 4K VP9):
  - `transport` read `0:06 / 30:18`.
  - After `seek 10` with the menus hidden: readout true 0.4 s later, false 2 s later.
  - `seekto 900` → 15:00; `previous` → 0:00; `pause` → playing false, and back.
  - No screenshot: the headset is facing more than 30° down, beyond where the screen can be moved. The panel's look is on your list.
- **R29 reproduced.** Opening xeXV1KoX034, `seek 30`, then `seek 10` gave HTTP 403 on video itag 315 (url client VISIONOS) at media time 61 s, twice in a row. It froze with no message.
  - The same video played untouched went past 1:22.
  - Bench: a fresh NewPipe resolve of the same video served a late range with HTTP 200.
  - So the refusal belongs to the used URL after seeking, not to the video or the account.
- Rule fix: Media3's default policy had asked for that 403 five times, against AGENTS.md. `PlaybackController.NoRetryOn4xx` now fails a 4xx load at once. Headset: the trace shows one request, then the player error.

### 2026-12-17 — P5-1 done: selecting a video enters Watching; Back returns
- No code was needed. Phases 2 to 4 already built this; the check was run on the headset.
- `goto history`, `open 1` → `Watching`. Playback stats: VP9 hardware decoder, 3840x2160 (the video's highest), 726 frames rendered, 0 dropped.
- B showed the menus. The top bar's Back (`back`) → `Browsing(Home > History)` with the grid still at its old item, and playback stopped (no session).

### 2026-12-17 — Phase 4 closed
- Your headset checks:
  1. Home matches the phone: yes.
  2. Sharp thumbnails, readable titles: yes.
  3. Thumbstick scrolling is comfortable, and could be 10% faster. Your list skipped a number, so the agent read "speed it up 10%" as scroll speed. It went from 1600 to 1760 px/s (`ScreenMotionSystem.LIST_SPEED_PX`). Say if you meant the keyboard.
  4. Subscriptions, Watch later and History: yes.
  5. Playlists open: yes.
  - Overall: "Browsing works." Some tweaks and polish come at the end.
- Your bug: opening a video, browsing, and opening another showed the previous video's last frame until the new one loaded. Media3 leaves the last frame on the surface.
  - Fix: `PlaybackController.firstFrameShown` goes false on every start and stop, and true on `onRenderedFirstFrame`.
  - `PanelVisibility.visible(state, videoReady)` swaps the video panel for the screen UI until then. The screen UI reads "Loading video…". 1 new test; 77 `:app` tests pass.
  - Headset: Watch later, `open 2`, hold B, `open 3`. Log: "first frame 453 ms after start" and "first frame 289 ms after start", plus the stream lookup before each start, all now covered by the loading page. A timing screenshot was not possible: the headset's view showed a system scene at that moment, while the app kept playing.

### 2026-12-17 — Phase 4 agent checks pass
- A screenshot of every page with real data, all kept in `captures/screens/` out of git because they show the test account's feeds:
  - Home (`P4-1-home*`), Subscriptions, Watch later, History and a playlist (`P4-check-*`).
  - Liked with the navigation (`P4-2`), Playlists and a channel (`P4-3`).
  - Search suggestions and results (`P4-4`), Settings (`P4-7`).
  - The error state is in git, since it shows no feed: `planning/spikes/img/P4-5-error.jpg`.
- Scrolling Home loads a second page. Log: "home page 2 loaded: 25 new of 25, 39 shown" (P4-1).
- A fixed query returns results: "rick astley" gave 19 (P4-4). "pipe organ bach toccata" gave the same top video in the app and on the bench (P4-5).
- Frame rate while scrolling: 6 s of stick scrolling on Home, from item 0 to item 49, while pages 3 and 4 loaded. The runtime's `VrApi` lines read FPS 90–91/90 with Stale=0 every second, App ≈ 1.0 ms. The USB cable was connected, which raises the clock limits, so this shows the app holds frame rate, not how much headroom it has.
- The test account's History tiles show views but no age. Not yet checked whether the TV history response has one that the parser misses.

### 2026-12-17 — P4-7 done: account menu and Settings
- The top bar's Account button opens Settings. It has three sections:
  - Account: who is signed in, and Sign out…, which asks "Sign out of @… on this headset?" with Sign out and Cancel. Signing out revokes the token, and a stray click is easy at 3 m. Coming back to Settings never finds the question still open.
  - Screen: curved on/off, and put the screen back in front of me.
  - Playback: autoplay next video, on by default as on YouTube. It is saved in the "settings" preferences, and Phase 5's Up next toggle will use the same setting.
- Debug commands: `autoplay on|off`, `settings` (prints all three), `signout-ask` (shows the question without signing out).
- Headset:
  - `autoplay off`, force-stop and relaunch → `settings` read autoplay false.
  - `signout-ask` showed the question (screenshot `captures/screens/P4-7-settings.jpg`, kept out of git because it shows the account handle). Nothing was signed out.
  - Autoplay was put back on, and the screen back to straight ahead.

### 2026-12-17 — P4-6 done: Back returns to where you were
- Each page's grid state lives with its pager, keyed by page, so Back and leaving a video find the page as it was.
- Bug found on the headset and fixed: going back drifted Home from item 13 to item 9, and fetched another page on every return (53 → 72 → 91 items).
  - The extra log line showed Home's grid measured with History's 15 items for one frame. `collectAsState` keeps its previous value for a frame when its flow changes.
  - Fix: each page's collector, start effect and grid are all inside the page's `key`.
- The store's unused `PageEntry.scroll` and `Intent.Scrolled` are removed; positions live only in the grid state. `03-architecture.md` section 8 notes this. 76 `:app` tests pass.
- Headset after the fix:
  - Home scrolled to item 13 with 40 items.
  - Two History round trips, playing a video then holding B, and a channel visit then `back`: Home stayed at item 13 with 40 items every time. No extra request.

### 2026-12-17 — P4-5 done: loading, empty and error states; Refresh
- Every grid page except search results has a Refresh button beside its title. It clears the feed cache (3 min), reloads the first page, and scrolls to the top.
- Error footer:
  - "Couldn't load this page." when nothing loaded, or "Couldn't load more." when a later page failed.
  - A hint to check the connection, and Try again.
  - Nothing retries by itself.
- Each page has its own empty message, for example "Nothing saved to Watch later." or "No results for “…”".
- If YouTube refuses the sign-in token during browsing (`AuthException.tokenRejected`), the app goes back to the sign-in screen. `FeedPager` reports every failure through `onError`.
- Debug commands:
  - `fail-next` makes the next page request fail. It works in debug builds only.
  - `refresh`, `retry`.
- Headset:
  - Home 14 → `fail-next` + `refresh` → "0 items, error". Screenshot `planning/spikes/img/P4-5-error.jpg` shows no feed data.
  - `retry` → 14 again.
- Finding: a gibberish search is filled by YouTube from the account's interests. In the app that meant Rick Astley results after an earlier "rick astley" search; the bench got other filler. I checked the app sends the query: "pipe organ bach toccata" gave the same top video in the app and on the bench. So a truly empty search page is rare, and the empty message was not seen on the headset.

### 2026-12-17 — P4-4 done: search with the UI Set's search bar, suggestions, results
- Added `com.meta.spatial:meta-spatial-sdk-uiset` at the pinned 0.15.0. It pulls Compose runtime 1.7.8, material3 1.3.1 and coroutines 1.10.1, which Gradle resolves to (patch and minor bumps).
- `ui/SearchPage.kt`:
  - `SpatialSearchBar`, in `SpatialTheme(darkSpatialColorScheme())`, with `enableAudio = true` for voice input.
  - The UI Set is sized for small panels, and its text was tiny on the 3 m screen. A 3× local density scales its layout, text and hit area together.
  - Suggestions are fetched 300 ms after typing stops, and a keystroke cancels the wait, so typing never sends a burst. They show as hoverable rows; picking one searches it.
  - Results are a paged grid of videos, channels and playlists, using the shared `FeedGrid`.
- Bug found on the headset and fixed: a new search kept the old suggestions on screen, which hid the results. The suggestion effect now also re-runs when the query changes, and each query has its own page state.
- Debug commands:
  - `type <text>` types into the bar.
  - `enter` submits it.
  - `goto search <query>` already existed.
- Headset:
  - `type rick ast` showed 8 suggestions.
  - `type rick astley` + `enter` gave "search:rick astley page 1 loaded: 19 new of 19". The tiles included a channel.
  - Screenshots `captures/screens/P4-4-*.jpg` (kept out of git).
- Yours, in the Phase 4 checklist: the system keyboard appears when you point at the bar, and voice input works. The bar's tight frame is styling, left for the end.

### 2026-12-17 — P4-3 done: Playlists, a playlist, and the channel page
- `ui/FeedGrid.kt` replaces the video-only grid. It has tiles for videos, playlists (badge with the video count) and channels (round avatar), plus an optional full-width header. Selecting a video plays it, a playlist opens it, a channel opens its page.
- The activity routes every grid page through one `sourceFor(page)`. Each page has its own pager and grid position.
  - Playlists keeps only playlists.
  - A playlist page pages its videos and takes the playlist's own name as its title.
  - The channel page's first request is `channel(id)`. Its header is kept for the page, and its uploads continue through `channelShelf`.
- `ui/ChannelHeader.kt`: avatar, name, handle and subscribers, then the channel's playlists in a sideways row, then "Videos".
- Debug commands:
  - `goto playlist <id>`.
  - `open <n>` selects the nth tile on the showing grid, as a click would.
- Headset:
  - Playlists: 4.
  - `open 1` opened Watch Later: 8 videos, titled from the response.
  - `back` returned to Playlists.
  - The test channel showed its header, a playlists row and 24 uploads. Scrolling with the stick loaded page 2: "24 new of 24, 48 shown".
  - Screenshots `captures/screens/P4-3-*.jpg` (kept out of git).

### 2026-12-17 — P4-2 done: left navigation marks the current page; every library feed on the grid
- `QtButton(selected = true)` marks the current page with an accent bar on the left and a lighter background. Pressing it does nothing. A playlist page counts as Playlists.
- Home, Subscriptions, Watch later, History and Liked videos each have their own pager and grid position, kept while signed in. Both are cleared on sign-out.
- Debug `feed` reports whichever library page is showing.
- Headset, by `goto`, a few seconds apart:
  - Subscriptions: 15 videos, has more.
  - Watch later: 8, end.
  - History: 15, has more.
  - Liked videos: 14, end.
  - These match the bench `doctor` counts.
- Screenshot `captures/screens/P4-2-liked-nav.jpg` (kept out of git) shows Liked marked. The screen was swung with `drag 30 0` to take it, then put back with `drag -30 0`.

### 2026-12-17 — P4-1 done: home grid with real data
- Coil 3.0.4 added for thumbnails. It is the newest Coil that needs no newer Compose (1.7) or Kotlin (2.0) than the build has. Pinned in `libs.versions.toml`.
- `browse/FeedPager.kt` (pure) pages one feed:
  - One request at a time. A video already shown is not shown again, since TV shelves repeat.
  - After an error it stops until `retry()` or `refresh()`. The tests caught `start()` quietly retrying a failed first page; that is fixed.
  - Home keeps videos only. The `:youtube` parser already drops Shorts and ads.
  - 4 tests (`FeedPagerTest`); 77 `:app` tests pass.
- `ui/VideoGrid.kt`:
  - 4 columns. Each tile has a thumbnail with a duration or red LIVE badge, a two-line title, the channel, and views · age.
  - Hovered tiles lighten. Selecting one plays it.
  - The next page is fetched when the last row comes into view. Footer shows loading, error with Try again, or empty.
  - Named "screen" for the stick (D6).
- Pagers are kept per page while signed in, and dropped on sign-out with the feed cache.
- `titleMedium` added to the theme (32 sp): titles had been rendering smaller than the meta lines.
- Debug `feed`: home's count, pages and grid position. Logs go to `QuestTube/Browse`, one line per page.
- Headset:
  - Page 1 alone at start: 14 videos.
  - `hover screen` + 2 s of `depth -1` moved the grid to item 13. Log: "home page 2 loaded: 25 new of 25, 39 shown".
  - Screenshots `captures/screens/P4-1-home*.jpg` are kept out of git, because they show the test account's feed.

### 2026-12-17 — Phase 3 closed
- Your headset checks all passed:
  - Sign-in first time.
  - Side panels, flat and curved.
  - Text readable at 8 m.
  - Distance speed, and the 1.5 m / 8 m limits.
  - Scrolling versus moving the screen (closes D6).
  - Dragging works as you want.
  - Resting on grip doesn't nudge the screen.
  - Curved look and its 3.5 m radius.
  - Left controller not needed.
  - Hover outline and the top bar buttons.
- Your note: styling polish comes last.

### 2026-12-17 — P3-10 done: `doctor` in the app; Phase 3 agent checks complete
- The read-only checks moved from the bench into `:youtube` as `diagnostics/Doctor.kt`. The bench `doctor` and the app's `doctor` debug command both run them; the bench keeps the `--writes` round trips. P7-2's diagnostics page can reuse it.
- The app runs one doctor at a time on IO, one line each under `QuestTube/Doctor`.
- PC bench `doctor`: 17/17 PASS (18 requests, 0 writes), on the test account.
- Headset `doctor`: 17/17 PASS. Sample lines: home 13 items; resolve newpipe top 1080p avc1; live 6 variants; TV player script found. The app is signed in as the test account (checked against the stored-account log line).
- Tests: `:youtube` 62 and `:app` 73, all pass.
- Phase 3 agent checks, where each was shown:
  - Reducer tests: pass.
  - `doctor` on the headset: above.
  - State screenshots: P3-2.
  - Battery and clock: P3-4.
  - Distance, position and curved survive a restart: P3-6, P3-8, P3-9.
  - Drag screenshot: P3-9.
  - Curved on and off, for a page and for a video: P3-8.

### 2026-12-17 — P3-9 done: grab and drag with grip
- `screen/GrabDrag.kt` (pure):
  - A grab starts when grip goes down with the pointer on the screen. The pointer test is a ray from the controller against the screen rectangle plus 0.1 m; a curved screen is treated as flat.
  - Nothing moves until the aim turns past 3°. After that the rig's yaw and pitch follow the aim one for one, from where the dead zone was passed, so there is no jump. Pitch is limited to -30°..60°.
  - Grip pressed while pointing elsewhere is ignored until it is released.
  - 7 tests (`GrabDragTest`); 73 `:app` tests pass.
- `ScreenMotionSystem`:
  - While the screen is held, the stick always moves it closer or farther, even over a list.
  - The pose is saved on release.
- `ControllerInputSystem` passes grip (`ButtonSqueezeR`) and the controller's `Transform` each frame.
- Finding: the controller entity's `Transform` is in world space, and `Pose.forward()` is the pointing direction. Pointing at the screen read: position 0.19, 1.12, 0.56; forward 0.36, -0.20, 0.91.
- Debug commands:
  - `drag <yaw> <pitch>` runs a whole grab through the same logic.
  - `ctrl` prints the controller pose.
  - `screen` now also prints how far the screen's facing is from the viewer.
- Headset, by debug:
  - `drag 30 10`, `drag 0 20` and `drag -60 -50` all left the screen facing you (0.0° off). Pitch was never moved before this task, so its sign is now checked.
  - A drag survived an app restart. `reset-screen` gave 3.50 m, 0, 0.
  - Screenshot: `planning/spikes/img/P3-9-dragged.jpg`.
- Headset, by you (17 Dec 2026): distance on the stick and grip relocation both work as expected. Your last placement: 3.04 m, yaw -0.7°, pitch 3.8°.

### 2026-12-17 — P3-8 done: curved screen setting
- The Settings page toggle (and debug `curved on|off`) rebuilds the screen UI and video panels with `CylinderShapeOptions` (radius 3.5 m, arc = the flat width) or the quad. Saved as `screen_curved`.
- Finding: a cylinder panel's entity is the cylinder's axis; the arc is one radius in front. With the entity at the rig origin the screen vanished; with it 3.5 m toward the viewer the arc lands where the flat screen was. Now fixed as `ScreenLayout.CURVE_ENTITY_Z = -CURVE_RADIUS`.
- Finding: UI layers default to `zIndex` 0, which tied with the video's 0. The curved video sorted over the transport bar. Video `zIndex` is now -1; it still shows, and the UI is in front in both shapes. When curved, the transport bar also comes forward by the curve's depth at its ends (0.29 m).
- Side panels hinge on the curved edges. 2 new layout tests (cylinder placement, transport clears the curve); `:app` tests pass.
- Headset: page curved (`planning/spikes/img/P3-8-curved-page.jpg`), 4K60 video curved with transport and right panel (`P3-8-curved-video.jpg`), flat (`P3-8-flat-video.jpg`). Switching during playback kept the same session and position (48.9 s → 62.3 s → 69.7 s, rendered 4445, dropped 0, stalls 0). The page stayed on Home. After an app restart, `screen_curved` was still true and the screen came back curved.
- Not checked: a curved video that is not 16:9 (the aspect fit scales the cylinder entity).
- Yours: whether the curve looks right and is comfortable, and whether 3.5 m is a good radius.

### 2026-12-17 — P3-7 done: B, and the stick shared between lists and the screen (D6 default)
- Finding: the SDK scrolls a panel under the pointer on its own. `PanelInputListener` and `PanelScrollState` read the thumbstick bits, scaled by `Scene.setPanelControllerScrollFactor` (public in 0.15.0, found in the jar). The app sets it to 0, so the app alone decides. `03-architecture.md` section 7 updated.
- `input/ListFocus.kt`: lists mark themselves with `Modifier.stickScrollable(name, state)`. Pointer enter/exit sets which list is under the pointer. `ScreenMotionSystem` then scrolls that list (1600 px/s, eased; pull back = further down), or moves the screen when there is none. Trigger-drag is Compose's normal touch drag.
- `input/BButton.kt` (pure): a short press acts on release (`PressB`: back while browsing, menus while watching), and a 0.5 s hold fires `HoldB` once with a silent release. 4 tests. 63 `:app` tests pass.
- Browsing pages show an 80-row placeholder list (`ui/PlaceholderList.kt`) until Phase 4, so you can try D6 now.
- Debug commands: `b`, `hover <list>|none` (pretend the pointer rests on a list), `list` (its first visible row).
- Headset: `hover screen` + 1 s of `depth -1` scrolled row 1 → 11 with the screen still at 3.50 m. `hover none` + 1 s of `depth -1` moved the screen 3.50 → 2.17 m with the list still at row 11. `goto history`, `b` → Home; `b` again on Home → no change.
- Yours: whether scrolling and moving the screen stay out of each other's way with the real pointer (closes D6).

### 2026-12-17 — P3-6 done: screen distance on the stick, saved
- `screen/RigPose.kt` (pure): the rig sits on a sphere around you (distance, yaw, pitch; yaw and pitch come with the grab in P3-9) and always faces its centre. `DistanceMotion` (pure): a fixed top speed of 1.6 m/s reached over 0.4 s by smoothstep, never slower than 8% so a tap still nudges. Limits 1.5 m to 8 m. 8 tests (`RigPoseTest`); 59 `:app` tests pass.
- `screen/ScreenMotionSystem.kt` moves the rig each frame while the stick's forward/back axis is held (pull back = closer). The pose goes to shared preferences on release. The stick always moves the screen for now; P3-7 hands the axis to lists under the pointer (D6).
- Settings page (`ui/SettingsScreen.kt`, opened by Account): who is signed in, "Put the screen back in front of me", "Sign out".
- Debug commands: `depth -1|0|+1` (hold the axis, as the stick does), `screen` (the pose), `reset-screen`.
- Headset: 1 s of `depth -1` went 3.50 → 2.17 m (screenshot `spikes/img/P3-6-closer.jpg`: the screen fills more of the view, and the top bar came with it). After an app restart: 2.17 m. Holding `depth +1` stopped at 8.00 m. `reset-screen`: 3.50 m.
- Yours to judge in the headset: the speed, and whether 1.5 m and 8 m suit you as limits.

### 2026-12-17 — P3-5 done: theme
- `ui/Theme.kt`: `QtTheme` (dark scheme, large type: body 34 sp, titles 40-52 sp, the sign-in code 110 sp) and `QtButton`, the one button. Targets are at least 72 x 144 dp. Hover lifts the background and draws a 3 dp white outline, a press darkens further, and a disabled button is faint and ignores the pointer. Hover comes from Compose's own hover tracking: the SDK's `PanelInputListener` turns the ray into Android motion events and counts hovering as input (0.15.0 reference).
- The top bar, sign-in screen and placeholders use it. The left panel while browsing is now real navigation (`ui/LeftNav.kt`), with the current page's button disabled.
- Screenshot `spikes/img/P3-5-theme.jpg`: Subscriptions page, themed top bar, Back enabled with two pages on the stack.
- Not checkable by the agent: whether the hover outline shows under your pointer. On your Phase 3 list.

### 2026-12-17 — P3-4 done: top bar with clock, battery and buttons
- `ui/TopBar.kt`: the clock on the left (follows the device's 12/24 hour setting, updates as the minute turns), battery on the right (the sticky battery broadcast, as `dumpsys battery` reads it; "charging" shown; red at 15% or less), and Back, Search, Home, Account between them. Back is greyed on the first page. Account opens settings, where sign-out will live. No permission needed.
- The top panel is now 2.6 x 0.22 m. The reducer lets Home and Search work while watching (they leave the video): 2 new tests, 51 `:app` tests pass.
- Check: screenshot `spikes/img/P3-4-top-bar.jpg` shows "7:18 PM" and "81% charging". At the same moment the headset's `date` was 19:18:40 and `dumpsys battery` showed level 81, status 2 (charging), AC powered.
- Clicking the buttons with the pointer is on your Phase 3 headset list.

### 2026-12-17 — P3-3 done: sign-in screen, encrypted tokens, sign-out
- `ui/SignInScreen.kt`: the address and the code in large type, "Getting a code…" before one arrives, the reason and "Try again" after a failure, and a button that opens the address in the Quest browser. Screenshot `spikes/img/P3-3-sign-in.jpg` (the code in it is spent).
- `auth/KeystoreTokenStore.kt`: the tokens' JSON sealed with AES-256-GCM under a key held in the Android Keystore. The file is `files/tokens.bin`, mode 600, with no readable token text in it.
- `auth/AccountSession.kt`: at launch a stored account goes straight to Home, then one refresh checks it. A refused refresh (`invalid_grant`) signs out; no network keeps you signed in. An expired code is replaced by a new one; other failures show on screen. Sign-out revokes the grant, then deletes the file. Nothing logs a token or the code.
- `:youtube`: `AuthException.tokenRejected`, `CodeExpiredException`, `OAuthClient.revoke` (POST `/o/oauth2/revoke?token=`, per YouTube.js `revokeCredentials`), `YouTubeAuth.signOut()` revokes, then clears. `StoredTokens.encode/decode`. The bench's `signin --sign-out` now revokes too. 62 `:youtube` tests and 49 `:app` tests pass (2 new reducer tests for sign-in failure).
- Headset: the first approval went to your main account by mistake (`signed in as @Cinkadeus`). `signout` revoked it (HTTP 200) and deleted the file, and a new code came up. The second approval signed in `@eriklensherr51`. After an app restart: `stored account @eriklensherr51`, straight to Home.
- The debug `approve` command is gone; sign-in is real now.

### 2026-12-17 — P3-2 done: screen rig, six panels shown by state
- `screen/ScreenRig.kt`: one parent entity at the screen's centre; the six panels hang from it through `TransformParent`, each starting hidden (`Visible(false)`). `fitVideo` scales the video panel only.
- `screen/ScreenLayout.kt` (pure): local poses. Side panels are 0.9 x 1.8 m, hinged 5 cm off the screen's edges and angled 25° with the outer edge toward you. Top bar 2.4 x 0.2 m above the screen; transport 2.8 x 0.36 m, 4 cm in front of the lower edge. `PanelVisibility` (pure) maps state to panels, as in the table in `03-architecture.md` 6.3.
- `screen/ScreenLayoutSystem.kt` applies the layout and visibility when they change. The store is wired in: entering `Watching` starts playback, leaving it stops playback. Transitions are logged under `QuestTube/State`.
- Debug commands added (all through the store): `state`, `approve` (stands in for an approved code until P3-3), `menus`, `hold-b`, `back`, `home`, `goto <page>`, `select <id>`, `channel <id>`, `signout`. The P2 bench commands `play` and `run-tests` still work while signed out; the debug build shows the picture for them.
- Tests: `ScreenLayoutTest` (8): hinge on the edges, outer edges toward you, mirror, nothing over the picture's sides, top above, transport in front of the lower edge, the visibility table, and screen UI and video never shown together. All 48 `:app` unit tests pass.
- Headset screenshots of each state (`spikes/img/P3-2-*.jpg`): signed out shows the screen UI alone; browsing shows screen UI, left and top; watching shows only the picture; watching with menus shows the picture with left, right, top and transport. The SDK's yaw sign matches the layout's (the outer edges are drawn larger). The transport bar draws in front of the video without a z-order setting, which answers part of R24; the controller in front was confirmed by you in Phase 2.
- `hold-b` from watching went back to `Browsing(Home)` and stopped playback with one session line.

### 2026-12-17 — P3-1 done: app state, intents, reducer, store
- `state/AppState.kt`: `SignedOut(code)`, `Browsing(stack of PageEntry(page, scroll))`, `Watching(videoId, position, menusVisible, immersive, stack)`, the pages and the intents. Buttons are intents by meaning: `PressB` (short press, on release), `HoldB` (D7 default), `Back` (top bar).
- `state/Reducer.kt` is pure. `TokenRejected` signs out from any state, including while watching; the diagram shows it from Browsing only, and ending the video too is the safe reading. `SignOut` is accepted only while browsing (it lives in settings). Back and B do nothing on the first page.
- `state/AppStore.kt`: one `StateFlow`, `dispatch` on the main thread, and `onTransition` for side effects. Only real changes are reported.
- Tests: `ReducerTest` (27) covers every arrow in the diagram plus the rules around them. `AppStoreTest` (1). All 40 `:app` unit tests pass.
- Not wired into the activity yet. P3-2 does that, when the panels render the state.

### 2026-12-17 — Phase 2 closed: you passed the headset checks
- 4K is crisp and clearly sharper than 1080p. Sync is flawless. The stick seeks 10 s each way and A pauses and resumes. The controller (drawn as a hand) is in front of the video. 8K explained. D3 closed.
- Finding, R29: twice the video froze at about a minute in after a run of quick seeks, both times on 2y2Z06hVmWE. Both were `HTTP 403` from YouTube on NewPipe's `VISIONOS`-signed URLs: once on the video track (itag 399, 59 s), once on audio (itag 251, 69 s, after 14 seeks in 20 s). Not reproduced untouched (97 s), with one 60 s jump (to 188 s), or with ten debug seeks in a row on the 3-hour video. The cause is on YouTube's side and not yet pinned down. The URL's client now appears in the chose and error log lines. Investigation, same day: replaying your seek pattern with debug commands did not freeze (to 92 s). The app now keeps a trace of each session's media requests (`files/media-trace.txt` on the headset: time, itag, byte range, media time, result; never the URL) and logs YouTube's refusal body. Your next session, with 20+ seeks, played to 663 s with no refusal. The trace build changes no playback behaviour, so the freeze is intermittent rather than fixed. The trace stays in until it happens again.

### 2026-12-17 — P2-6 done: one session line, spike report
- The session line is now also logged when a video ends or fails, once per session. The counters stay readable afterwards, so the test runner still sees them. Headset: an ended video logged `ended: ended` and the following `stop` added nothing; a stopped one logged `ended: stopped`.
- `spikes/P2-playback.md` has a summary, the results table (P2-3 part two) and sections P2-4 to P2-6. D3 measured: 2160p60 clean in AV1 and VP9, preference AV1 > VP9 > AVC. D3 closes with your checks.
- All agent checks for Phase 2 pass. Your headset checks are under "Waiting on you".

### 2026-12-17 — P2-5 done: the screen takes each video's shape
- `screen/VideoFit.kt` (pure) fits the video inside the 16:9 box: wider keeps the full width, narrower the full height, and within 0.5% counts as 16:9. `ScreenPlacement.setFit` applies it as a non-uniform `Scale` on the video panel entity. `PlaybackController.onVideoSize` triggers it.
- Simpler than the planned rebuild: the compositor layer follows the entity's scale, so the panel and its surface stay put. `03-architecture.md` updated.
- Unit test `VideoFitTest` (4 pass).
- Headset: the not-16:9 video (8jWaqCzucs8, 3552x2160) logged `quad scale 0.925 x 1.000`. In the screenshot (`spikes/img/P2-5-not-16x9.jpg`) the picture is 650 x 397 px, aspect 1.64 against the video's 1.644: no bars, no cropping. A 16:9 video for comparison (`P2-5-16x9.jpg`) is 702 x 397 px, aspect 1.77, at scale 1 x 1.

### 2026-12-17 — P2-4 done: right-controller input, seek, debug `seek`/`pause`/`pos`
- `input/StickInterpreter.kt` (pure) turns the four digital stick bits into a 10 s step per sideways flick (repeat every 250 ms after 500 ms) and a forward/back depth event with no job yet. The first axis owns the stick until it centres; a diagonal arriving in one frame goes to sideways.
- `input/ControllerInputSystem.kt` reads the `right_controller` attachment's `Controller` each frame (the attachment name comes from the SDK's own `InputSystem` in 0.15.0). Stick steps and A (on press) become `PlayerIntent`s on the main thread. The debug commands go through the same `dispatch`.
- ExoPlayer's seek increments are 10 s. `seekForward()` builds on a pending seek's target, so steps add up.
- Unit test `StickInterpreterTest` (4 pass): flick = one step, **diagonal push gets one axis**, first axis owns until centre, hold repeats 4/s after 0.5 s.
- Headset, over-3-hours video, paused: `seek +10` went 14 762 → 24 762 ms (exactly 10 s). Ten `seek +10` in one adb shell call went 24 762 → 124 762 ms (exactly 100 s). While playing, `seek +10` reported its target straight away, and playback went on (VP9 1080p, 0 dropped).
- Not checked by the agent: the real thumbstick and A. The controllers sleep with the headset on the desk, so `right controller active` was never logged. On your list.

### 2026-12-17 — P2-3 done: NewPipe first, run 13/14, then 14/14 after a solo rerun
- You chose NewPipe first and Android VR as the fallback (D1). `QuestTubeActivity` builds the chain in that order.
- `run-tests` on the headset: 13 of 14 PASS, every one through NewPipe with a hardware decoder and 0 dropped frames. This covers 8K video at 1080p, 1440p and 2160p, plus 1080p, 4K60, live (HLS 1080p), not 16:9 (3552x2160), over 3 hours, 360 mono, VR180 and solid colours.
- The one FAIL, 360 stereo (G6-hgdatqFc), had no picture in the run. Played alone straight after, it worked: AV1 3840x2160, 1218 frames in 40 s, 0 dropped, 0 stalls. That looks like a one-off network stall at startup. Watch for it.
- 8K is explained, not played (you confirmed 4K60 is enough, and 360/VR180 stay optional): NewPipe offers no 4320p (top 2160p60 for 2y2Z06hVmWE; Android VR offers 4320p60 AV1, but its URLs stop after a minute). The 4320p run and the auto run both played at 2160p60 and passed.
- The owner's Premium token was deleted after the test below.
- Bench: `resolve ... --late` and `tvplayer ... --solve-newpipe --download` now ask once for a 1 MB range from the middle of the file.

### 2026-12-17 — D1 reopened: the owner's Premium account tested (reads only)
- PC, one 1 MB range from the middle of the 1080p file (`resolve 9bZkp7q19f0 --resolver both --late`): Android VR signed out **HTTP 403**, NewPipe HTTP 200. The cut-off is a rule on the URL, not something that builds up during playback. Ads are unlikely to explain it.
- Owner's Premium account signed in to a separate token folder (`~/.questtube/owner-home`, no test account named, so writes are refused). TV `player` for 9bZkp7q19f0: 20 video and 6 audio formats, but 0 direct URLs and 1 cipher (the low muxed one). Every HD format is SABR-only, just as on the test account (19 video, 4 audio). Premium adds formats but no direct URLs. NewPipe's solver can't parse the TV player script.
- You then chose NewPipe first and asked for the owner token to be deleted. Done (`signin --sign-out` in that folder).

### 2026-12-17 — P2-3 part one (stopped: D1 reopened)

- Built the path from resolver to player: `ResolverChain`, `FormatSelector` and `DashManifest` in `:youtube`, tested in `PlaybackPrepTest` (6). In `:app`: a DASH source from the generated manifest, HLS for live, a stall counter, the visitor ID kept in the app's files, and debug commands `play` and `run-tests`. Media3 DASH and HLS modules added.
- First run: 1080p and 4K60 pass with 0 dropped frames. Every other run loses its picture before 60 s. The cause is `HTTP 403` on Android VR URLs at about 54–57 s of video, whatever the bitrate. NewPipe's URLs for the same video played 90 s at 2160p60 with 0 dropped frames.
- Stopped to ask you about D1, as AGENTS.md requires when a result contradicts a default.

### 2026-12-17 — P2-2 Codec capability probe

- `:app` now uses `:youtube` (Android VR resolver). `playback/CodecProbe` finds the hardware decoders for AV1, VP9 and H.264, logs their limits at startup, and answers `accepts(codec, width, height, fps)`. Debug command `probe [ID…]` resolves the test list (`playback/TestVideos`) and logs a verdict per video format.
- Check:
  - The log lists `c2.qti.av1.decoder`, `c2.qti.vp9.decoder` and `c2.qti.avc.decoder` with their limits.
  - Every test-list format is accepted, up to 8K60 AV1, 360 at 7680×4320 and VR180 at 7680×4096p60.
- Finding: a fresh install's first Android VR request is refused with a bot check. The next one passes, because the refusal hands out a visitor ID. P2-3 keeps the visitor ID across launches, and keeps that first refusal from marking Android VR as blocked. Details in `planning/spikes/P2-playback.md`.

### 2026-12-17 — P2-1 Direct-to-surface video panel

- `:app` plays through `playback/PlaybackController` (Media3 ExoPlayer 1.11.1) onto a `VideoSurfacePanelRegistration` quad at the screen's place, layer `zIndex` 0. UI panels go to 1 from Phase 3. It logs the video decoder when it starts, plus one session line (decoder, size, frames rendered and dropped). The debug command `stats` prints that line mid-session.
- With your approval: Android SDK Platform 36 installed, and `compileSdk` raised to 36 for Media3 1.11. `minSdk` and `targetSdk` stay 34.
- Check, on the headset with the public Media3 frame-counter stream:
  - `c2.qti.avc.decoder (hardware)`.
  - `stats`: 1280×720, 689 frames rendered, 0 dropped.
  - The screenshot shows the playing frame counter, so captures include the video layer.
- Details in `planning/spikes/P2-playback.md`.

### 2026-12-17 — Phase 1 closed

- You accepted the test video list ("fine, continue on"). The P1-3 playlist-order check was left unchecked by you. The bench's order matched the playlist's cover picture.
- Phase 2 starts.

### 2026-12-17 — D2 checked on the test account

- You compared the bench's `home` (17 items) with the test account's home page on your phone: "it mostly matches, or enough to call it a win". D2 holds for Phase 1; Phase 7 checks it again on your own account.

### 2026-12-17 — P1-10 Doctor

- Bench `doctor [--writes]`: sign-in, the five feeds, playlists, one playlist, watch, comments, channel, search, suggestions, both resolvers, live, and the TV player script. One line each, PASS or FAIL with the failing part named. `--writes` adds the like, subscribe and save round trips and a history report, under the test-account guard.
- Check: `gradlew :youtube-cli:run --args="doctor"` gave 17 of 17 PASS, 18 requests, 0 writes. `--args="doctor --writes"` gave 21 of 21 PASS, 51 requests, 10 writes, every round trip back in its starting state.
- The spike report `planning/spikes/P1-youtube-access.md` has a summary at the top.
- Phase 1's agent checks all pass. The owner items are under "Waiting on you".

### 2026-12-17 — P1-9 History reporting

- `:youtube` has `TvPlayerScript` (the TV player's signature timestamp, from `iframe_api` and `tv-player-ias-tcl.js`, cached 6 hours), `HistoryReporter`/`TvHistoryReporter` (the TV `player` call, then the playback-tracking pings) and `InnerTube.ping`, a GET to a URL YouTube handed back, with the token for signed-in profiles. The reporter asks the same `WriteGuard` before each ping. Tests: `HistoryReporterTest` (4). The `tvplayer` spike now uses `TvPlayerScript`.
- Bench: `report-play VIDEO_ID`, a simulated 30-second play: start, then watch time at 10, 20 and 30 s, then a history read. History pings count as writes in the bench's request count.
- Check, `report-play 9bZkp7q19f0` on the test account: not first in history before, first in history after. Signed out, it refused and sent 0 requests.
- `:youtube:test`: 54 tests pass.

### 2026-12-17 — P1-8 Actions on the test account

- `:youtube` has `YouTubeActions` and `TvYouTubeActions` (like, remove like, subscribe, unsubscribe, save to Watch later, remove from it), plus `WriteGuard`. The app will use `WriteGuard.ALLOW_ALL`. The bench uses `TestAccountWriteGuard`, which refuses before sending anything when no test account is named or nothing is signed in. When another account is signed in, it refuses after one read-only `accounts_list`. Tests: `YouTubeActionsTest` (6).
- Bench: `like VIDEO_ID`, `subscribe CHANNEL_ID`, `save VIDEO_ID`. Each runs read → write → read back → undo → read back. The undo runs even if the first read-back fails, and a state that is already set is left alone. Every bench run now prints how many InnerTube requests and writes it sent.
- Check, on the test account: like, subscribe and save each showed the new state on read-back and the old state after the undo. Signed out, all three refused and sent 0 requests. With the config naming another account, all three refused and sent 0 writes. Details in `planning/spikes/P1-youtube-access.md`.
- `:youtube:test` passes.

### 2026-12-17 — P1-7 Live

- `:youtube` has `HlsPlaylistParser` (master variants and media playlists, with relative URIs resolved), tested in `HlsPlaylistParserTest` (3 tests). Bench command `live ID [--resolver android_vr|newpipe|both]`.
- Check, `live rFZHOHl-L8A --resolver both`: Android VR's master playlist downloads and lists 6 variants, 144p to 1080p30 H.264. Its top variant is still live with a 4-hour window, and the newest segment downloads at 20.9 Mbit/s. NewPipe's lists 7 variants with a 1-hour window. Android VR also gives a DASH manifest with 8 representations. Details in `planning/spikes/P1-youtube-access.md`.
- `:youtube:test` passes.

### 2026-12-17 — P1-6 Stream resolvers, part two 

- Bench spike command `tvplayer ID… [--solve-newpipe] [--download] [--capture]`: the signed-in TV `player` call with the signature timestamp read from the TV player script. It lives in `:youtube-cli` only, with NewPipe added there for the solver test. `StreamFormat` keeps a format's `signatureCipher`.
- Signed-in TV opens the age-restricted and made-for-kids videos, but all its adaptive formats are SABR-only. Only itag 18 (360p) has a URL, and NewPipe's solver fails on its `n` parameter. Details in `planning/spikes/P1-youtube-access.md`.
- Test list: 8K is now `2y2Z06hVmWE` (4320p60 SDR), stereo 360 is now `G6-hgdatqFc` (projection `EQUIRECTANGULAR_THREED_TOP_BOTTOM`). Both checked with `resolve`.
- Correction to part one: Android VR does give stereo, in the projection name for stereo 360 and in a `stereoLayout` field for flat 3D. Only the `MESH` videos leave it to the file.
- D1 closed on 17 Dec 2026: no solver in v1; you chose it. Age-restricted and made-for-kids videos show a message.
- Check: the resolvers return playable URLs for every test video except age-restricted and made-for-kids, which no resolver can open above 360p without SABR. `:youtube:test` passes.

### 2026-12-17 — P1-6 Stream resolvers, part one (stopped for D1)

- `:youtube` has `StreamResolver`, `AndroidVrResolver` (one signed-out `player` call, request body per yt-dlp) and `NewPipeResolver` (NewPipeExtractor v0.27.1 from JitPack, its HTTP made serial with no retries). Bench command `resolve ID… [--resolver …] [--download] [--chunk-mb N] [--formats]`. JitPack is limited to the two NewPipe group names.
- The test list was filled by search on 17 Dec 2026, at your word. The results table, download speeds, findings and suggested swaps are in `planning/spikes/P1-youtube-access.md`.
- In short: both resolvers play everything except the age-restricted and made-for-kids videos. Android VR alone reaches 8K, AV1 and projection, with direct URLs and no solving. Its downloads are paced to about playback speed. NewPipe's run at line speed, but it tops out at 2160p.

### 2026-12-17 — P1-5 Channel page and search

- `YouTubeFeeds` gained `channel`, `channelShelf`, `search` and `suggestions`, all on the signed-in TV profile except suggestions.
- Channel: the header (name, handle, subscribers, avatar, banner, subscribe state, description) and titled shelves of tiles. Shorts and posts are dropped. On TV, browsing a shelf's "see all" endpoint (`browseId` with `params`) returns the same channel page again. So each shelf is paged with its own continuation, which answers as `horizontalListContinuation`. The uploads are the shelf that links to the `videos` tab.
- Search: TV search items are `lockupViewModel`, a newer format than the tiles, so `LockupParser` reads them. Only the first shelf, the results, is kept. "Previously watched", "People also search for" and Shorts are left out. Pages through the results shelf's continuation.
- Suggestions: YouTube.js's request to `suggestqueries-clients6.youtube.com/complete/search`, a signed-out GET that answers JSONP. It goes through `InnerTube.getText`, so it follows the same one-at-a-time, no-retry rule.
- Bench: `channel ID [--more]`, `search QUERY [--pages N]`, `suggest QUERY`.
- Evidence:
  - `channel UCuAXFkgsw1L7xaCfnd5JJOw --more` (Rick Astley): header read, uploads shelf 24 videos newest first ("3 weeks ago", "5 months ago", …), the next part 24 more, "repeats 0 of 24".
  - `search rick astley --pages 2`: 20 results (the official video first, then the channel), page 2 17 results, then no further page.
  - `suggest rick ast`: 14 suggestions.
  - `:youtube:test`: 36 tests pass, 5 of them new.
- Note: TV search ended after 37 results for this query. If that proves too few in use, the web profile's search is the fallback the architecture already names (via NewPipeExtractor).

### 2026-12-17 — P1-4 Watch data

- `:youtube` has `YouTubeWatch` and `TvYouTubeWatch`: one TV `next` call gives details, related videos and the comments token. Related videos page by continuation. Comments are a second `next` call, 20 a page. TV returns comments, so the Web and NewPipe comment fallbacks in architecture §4.4 are not needed for now.
- No reference source has the TV `next` shapes any more, so they were read from captured responses: `videoMetadataRenderer` and `videoOwnerRenderer` for details, the description panel for likes and the description, `pivot` shelves of `tileRenderer` for related videos (the existing tile parser reads them), and the `comment-item-section` panel for the comments token.
- Comments off: a comments panel with no token, or no panel at all, reads as off, with YouTube's message when there is one. This is covered by unit tests only. No comments-off video has been seen yet.
- Bench: `watch VIDEO_ID`, `comments VIDEO_ID [--pages N]`, and `raw ENDPOINT key=value… [--profile P]` for capturing shapes. `raw` refuses any endpoint that writes.
- Test video: you said to pick any, so the ordinary row of `test-videos.md` is `dQw4w9WgXcQ`. Its title says "4K Remaster", so P1-6 may move it to the 4K row.
- Evidence, on `dQw4w9WgXcQ`:
  - `watch`: title "Rick Astley - Never Gonna Give You Up (Official Video) (4K Remaster)", channel "Rick Astley" (`UCuAXFkgsw1L7xaCfnd5JJOw`), likes 19M, comments 2.4M and on, a 2376-character description, 33 related items with a next page.
  - `comments`: 20 comments on page 1 with author, age, likes and replies, and a next page.
  - `:youtube:test`: 31 tests pass, 7 of them new.

### 2026-12-17 — P1-3 Feeds and playlists

- `:youtube` has `YouTubeFeeds` (suspend functions, as the architecture says) and `TvYouTubeFeeds` on the signed-in TV profile. Home, subscriptions, history, Watch Later, liked, the playlists list, and any one playlist, with paging by continuation token. First pages are cached in memory for three minutes. Added `kotlinx-coroutines-core` 1.9.0.
- Browse IDs: `FEwhat_to_watch`, `FEsubscriptions`, `FEhistory`, `VLWL`, `VLLL`, `FEplaylist_aggregation`, and `VL` + a playlist ID. The `FE` names follow yt-dlp's `feed/…` mapping. The TV client has no reference source for its playlists page, so the IDs were tried one at a time on the test account and kept when they answered (`06-research.md`).
- Every item on TV is a `tileRenderer`, so one parser covers every feed. It flattens home's shelves, reads only the selected tab of subscriptions, and leaves out ads, Shorts and repeats. A podcast tile is marked as a video but opens a playlist, so it is read as a playlist.
- Bench commands `home`, `subs`, `history`, `watchlater`, `liked`, `playlists`, `playlist ID`, each with `--pages N` (at most 3) and `--capture`. The bench now prints UTF-8.
- Evidence, test account, every item printed with title, channel, duration and thumbnail URL:
  - `home --pages 2`: 14 + 10 = 24 items. "page 2 repeats 0 of its 10 items from page 1: pages differ".
  - `subs --pages 2`: 16 + 15 = 31 items. "page 2 repeats 1 of its 15 items from page 1: pages differ".
  - `history`: 15 items. `watchlater`: 8. `liked`: 14. These match the counts on the playlists page.
  - `playlists`: "test23" (3 videos), "test 1" (2), Watch later (8), Liked videos (14).
  - `playlist PLbygaAp1O5sE`: the 3 videos of "test23", numbered in the response's order.
  - `:youtube:test`: 24 tests pass, 9 of them new. The parser tests use a hand-written fixture with invented IDs.
- Note: home's first page alone has fewer than 20 items (14). The check is met over two pages.

### 2026-12-17 — P1-2 InnerTube transport

- `ClientProfiles.kt` holds three profiles: TV (signed in), Android VR and Web (signed out). Values from yt-dlp `_base.py` (last changed 12 Dec 2026) and YouTube.js `Constants.ts`, read 17 Dec 2026. TV moved to yt-dlp's newer `7.20260707.07.00` and its Cobalt user agent. Sign-in still fetches the TV page with YouTube.js's `Cobalt/Version` agent, kept as its own constant, because the longer agent gets a page without the script that holds the client identity.
- `InnerTube` in `:youtube` is the one transport. One request at a time, no retries (4xx and 5xx are thrown with the status, never the headers), `hl=en`, `gl=US`, UTC on every profile. Signed-out profiles learn a visitor ID on first contact and reuse it, stored in `.questtube/visitor.json`. The account read now goes through it.
- Bench command `browse [--profile tv|android_vr|web|all] [--id ID] [--capture]`. Defaults: home for TV, YouTube's own channel for the signed-out profiles.
- Evidence: `signin --force-refresh` printed "forced refresh succeeded" and "this IS the test account (@eriklensherr51)". `browse --profile all`: TV home HTTP 200, `logged_in=1`; Android VR HTTP 200; Web HTTP 200, `logged_in=0`. English labels in all three ("Home", "Videos", "Subscribe", "views", "ago"). `:youtube:test` 15 tests pass, 7 of them new for the transport: English context, device fields, visitor reuse, token only on TV, one request and no retry on a 403, nothing sent when signed out.
- Found on the way: TV home opens with ad items, for P1-3 to skip. Captures are in `youtube-cli/captures/` (git-ignored).

### 2026-12-17 — P1-1 Device-code sign-in

- `:youtube` has `YouTubeAuth`, `OAuthClient`, `FileTokenStore`, `AccountInfoClient`, and `ClientProfiles.kt` (TV profile only for now). Bench command `signin [--capture] [--force-refresh] [--sign-out]`. Added OkHttp 4.12.0 and kotlinx-serialization-json 1.7.3. Flow, endpoints and TV client values taken from YouTube.js (`OAuth2.ts`, `Constants.ts`, `AccountManager.ts`), read 17 Dec 2026. The client identity is scraped from the TV page's script at run time and is not stored in the repo.
- Tokens are in `.questtube/tokens.json` under the home folder. The bench config `.questtube/config.json` names the test account. The account's own handle is read back with `account/accounts_list` using the TV profile.
- The named account was first `@UncleWalt`. The account that approved the code was `@eriklensherr51`, and the bench said "NOT the test account". On 17 Dec 2026 you chose `@eriklensherr51` as the test account, and the config now names it.
- Evidence: first run, code approved on the phone, stored. Second run printed "already signed in, no code needed". `--force-refresh` printed "forced refresh succeeded". Last line: "this IS the test account (@eriklensherr51)". `:youtube:test` passes, including new tests for the parser and the token store.
- `.gitignore` now ignores `captures/` in any folder, since running through Gradle puts it under `youtube-cli/`. The raw `accounts_list` response is in the root `captures/`.

### 2026-12-17 — Phase 0 headset check

- You confirmed the room: dark space, floor, blank screen at a comfortable height, looking around is smooth.
- `phase-0` merged into local `main` after that. Not pushed. Phase 1 has not started.

### 2026-12-17 — P0-7 README and SETUP

- Rewrote `README.md` and `SETUP.md` for the three-module app. Install, build, launch, screenshot, and `ping` are Meta VR CLI commands, with no step that names a coding tool.
- `gradlew.bat build` after the rewrite: BUILD SUCCESSFUL in 7s. 121 tasks, `:youtube:test` and `:app:test` up to date from the earlier green run.

### 2026-12-17 — P0-6 Ignore rules and fixture guard

- `.gitignore` now ignores `.questtube/`, `.env`, `*credentials.json`, `*token.json`, and `/scratch/`, on top of the existing `/captures/`.
- `:youtube` scans `src/test/resources/fixtures` and fails on an email, a `ya29.` access token, a JWT, a bearer token, or a live `access_token` / `refresh_token` / `id_token` / `client_secret`. A `REDACTED` placeholder passes. Findings name the kind and the line, not the matched text.
- Evidence: `:youtube:test` passed inside `gradlew.bat build` (BUILD SUCCESSFUL, first full run 4m 40s).

### 2026-12-17 — P0-5 Debug ping

- Debug builds register `com.questtube.input.DebugCommandReceiver` for `com.questtube.DEBUG_COMMAND`. Release builds do not. Tags are `QuestTube/` plus the subsystem.
- Evidence, on the final debug build, headset `2G0YC1ZFB403CD`: `metavr adb shell am broadcast -a com.questtube.DEBUG_COMMAND -n com.questtube/.input.DebugCommandReceiver --es command ping` then `metavr log --tag QuestTube/Debug --level I` printed `QuestTube/Debug: ping ok` at 14:53:16.651.

### 2026-12-17 — P0-4 Dark room

- Floor reference space, passthrough off, locomotion unregistered. A 16 m floor and a blank Compose panel, 3.2 m by 1.8 m, centred 1.5 m up and 3.5 m in front. Positive Z, no extra yaw. The old 180 degree yaw was never checked on a headset. This capture shows the panel facing the viewer.
- `QuestTube/Scene: Dark room ready` at 14:51:03.296.
- Screenshot: `planning/evidence/p0-room.jpg`. It shows the blank panel and the floor. The first capture was solid black until the proximity sensor was overridden. Left overridden so later captures work with the headset on the desk.

### 2026-12-17 — P0-3 IFrame path removed

- Deleted `player.html`, `YouTubePlayerBridge`, `YouTubeWebViewSetup`, `youtube_screen.xml`, and `ThumbstickScrubSystem` (it only called the removed bridge). Removed `IsdkGrabbable` and `IsdkPanelResize` from the screen, and the hand-tracking feature and permission from the manifest. The app no longer depends on `meta-spatial-sdk-isdk`. The version stays pinned in `libs.versions.toml`.

### 2026-12-17 — P0-2 Three modules

- `:app`, `:youtube`, and `:youtube-cli`. The last two are Kotlin/JVM. Compose compiler plugin on `:app`. Serialization plugin on `:youtube`.
- Checked `StarterSample/gradle/libs.versions.toml` on 17 Dec 2026. Shared versions match: Spatial SDK 0.15.0, AGP 8.11.1, Kotlin 2.1.0, core-ktx 1.13.1, Compose BOM 2024.09.03, Gradle 9.4.1. The sample still sets `kotlinCompilerExtensionVersion` 1.5.15. This project uses the Kotlin 2.1 compose compiler plugin and does not set that old property.
- Evidence: `gradlew.bat build` BUILD SUCCESSFUL.

### 2026-12-17 — P0-1 Meta VR CLI

- Installed with Meta's Windows installer. `metavr` 1.12.1.48.12 at `%USERPROFILE%\.metavr\bin`. No Meta account sign-in.
- `metavr init -y --no-auth`, then `metavr init -y --no-auth --claude-code --cursor --codex --opencode`. Skills and the MCP server are configured for Claude Code, Cursor, Codex, and OpenCode. This session calls the `metavr` commands directly.
- `metavr doctor` found JDK 17.0.21.1 at the Temurin install and the Android SDK at `%LOCALAPPDATA%\Android\Sdk`. Android Studio is not installed. It was not installed.
- `metavr device list`: `2G0YC1ZFB403CD`, state `device`, Quest 3.

### 2026-12-16 — Plan review, and any coding agent

- Recorded Q16: the project is not tied to one coding agent. Rules moved from `CLAUDE.md` to `AGENTS.md`. `CLAUDE.md` is a one-line import. `.clinerules` is removed, so P0-3 no longer mentions it. P0-1 now installs the Meta VR CLI for whichever agent is in use.
- Checked against live docs: the `Controller` component gives thumbsticks as digital bits only, layers are ordered by `zIndex`, and the Meta VR CLI's MCP server is `metavr mcp server` over stdio. Sources are in `06-research.md`.
- Fixed in the plan:
  - The test account. A new account has empty feeds, so the P1-3 check could not pass. It is now seeded first. The checks that said "your feed" before your account signs in now mean the test account, and D2's final word moved to Phase 7.
  - Write safety. The bench refuses writes on any account but the named test account. `doctor` is read-only, and `doctor --writes` adds the round-trips. Phase 7's agent checks run before your account signs in.
  - Input. One axis per push of the stick, fixed-speed screen movement, B on release.
  - Playback. The codec probe asks about each format's exact size. The video layer gets a `zIndex` behind the UI.
  - Verification. A `doctor` debug command on the headset (P3-10). A fallback if screenshots leave out the video layer.
  - Stale items. The audit still kept the per-panel grab and resize that Q9 and Q15 replaced. R6 still mentioned a default cap that Q13 removed. Phase 4's goal left out BRW-4. Phase 1 is sized L, not M.
- New risks R23 to R28. New unverified leads in `06-research.md`.
- No app code changed. The IFrame skeleton is still in place until P0-3.

### 2026-12-16 — Decisions, round three

- Recorded Q15: the grip trigger grabs the screen and drags it left, right, up and down. Added SCR-3, task P3-9 and risk R22. D6's default now reads grip as a grab.

### 2026-12-16 — Decisions, round two

- Recorded Q9 to Q14: resize on the thumbstick's forward and back axis, right controller only, playlists including your own, English only, highest resolution by default, curved screen as a setting.
- Opened D6 and D7. Requirements, architecture, roadmap and risks updated to match.

### 2026-12-16 — Planning

- Repo audited, requirements captured, decisions recorded, architecture and roadmap written.
- No code changed. The IFrame skeleton is still in place until P0-3.
