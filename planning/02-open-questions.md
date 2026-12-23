# Decisions and open questions

The first half records what was decided on 16 Dec 2026, in four rounds. The second half lists what is still open, each with a default and the thing that settles it.

## Decided

### Round one

| # | Question | Decision | What it means for the plan |
| --- | --- | --- | --- |
| Q1 | How does the app get YouTube's content? | **Native client on YouTube's internal API.** | QuestTube draws its own UI and decodes video natively. The approach is unofficial, not permitted by YouTube's Terms of Service, and will need fixes when YouTube changes things. Accepted. |
| Q2 | Who is it for? | **Just your own headset, sideloaded.** | No store rules, no multi-user support, no update channel. One account. |
| Q3 | What does the floor do? | **Soft glow.** A pool of coloured light that follows the picture. | A light driven by the video's average colour, not a mirror image. |
| Q4 | Who writes the code? | **An AI agent builds, you test on the headset.** | Roadmap tasks are small, each with a check the agent can run and a separate list for you to check in the headset. |
| Q5 | Is smart-TV style sign-in acceptable? | **Yes.** | The app shows a code. You approve it on a phone or PC. |
| Q6 | Controllers or hands? | **Controllers only.** | No gesture equivalents needed. |
| Q7 | Extras in the first version? | **Search. Like, subscribe and save. Live streams.** | Captions move to the backlog. |
| Q8 | Which coding agent? | **Any AI coding agent.** First answered as Claude Code, widened in round four (Q16). | Rules live in `AGENTS.md` at the repo root. |

Why the other answers to Q1 lost: official APIs have no home feed, Watch Later, History or related videos. An embedded website runs into Google's block on sign-in from embedded browsers and caps picture quality at the panel's resolution. Details are in `01-groundwork-audit.md`.

### Round two

| # | Question | Decision | What it means for the plan |
| --- | --- | --- | --- |
| Q9 | How is the screen resized? | **Thumbstick, forward and back.** Pull back and the screen comes closer, so it looks larger. Push forward and it goes away, so it looks smaller. | This replaces the corner handle, the size presets and the grip combination. The screen's distance is the one number that changes. It moves smoothly while the stick is held, between limits tuned in the headset, and the position is saved. |
| Q10 | Which controller? | **Everything works from the right controller alone.** | On Quest controllers A and B are on the right, X and Y are on the left. So the controls are the right trigger, grip, thumbstick, A and B. X and Y are not used. The left controller can stay on the table. |
| Q11 | Playlists? | **Available, including your own.** | The Playlists entry in the left panel lists playlists you created and playlists you saved. A playlist opens as a page and its videos play in order. Playlists found on channel pages and in search open the same way. |
| Q12 | Language? | **English only.** | The UI is in English and YouTube is asked for English titles and labels. No language setting. |
| Q13 | Default quality? | **The highest resolution available, on every video.** | The 2160p default cap is gone. The only limit is what the headset decodes cleanly, which Phase 2 measures (D3). The quality picker stays for lowering it on a given video. Where a video offers 8K, that means more bandwidth, heat and battery than 4K. |
| Q14 | Curved screen? | **An option in settings.** | Moves from the backlog into the first version. Off by default. The SDK has a cylinder shape for both UI panels and video panels. |

### Round three

| # | Question | Decision | What it means for the plan |
| --- | --- | --- | --- |
| Q15 | How is the screen moved? | **Grab it with the grip trigger and drag.** Left, right, up and down within your view. Like dragging, but with grip, not the index trigger. | Point at the screen, hold grip, move the controller, and the screen follows. Let go and it stays. The side panels, top bar, transport controls and glow come along. Dragging leaves the distance alone, since that is the thumbstick's job (Q9). The index trigger stays free for selecting. |

### Round four

| # | Question | Decision | What it means for the plan |
| --- | --- | --- | --- |
| Q16 | Is the project tied to one coding agent? | **No. Any AI coding agent can do the work, and it can change hands.** | Q8 is widened. The rules moved from `CLAUDE.md` to `AGENTS.md`, the filename most coding agents read. `CLAUDE.md` stays as a one-line import of it, and `.clinerules` is gone. Tooling setup (P0-1) goes through the Meta VR CLI's own installer, which registers with whichever agent is in use. `planning/STATUS.md` is the handover between sessions and between tools. Nothing in the plan may lean on one tool's plugins, memory or commands. |

## Still open

| # | Question | Default | Settled by |
| --- | --- | --- | --- |
| D1 | Which stream source is primary, and is a JavaScript challenge solver needed in the first version? | Own request as the Quest YouTube client first, NewPipeExtractor second, signed-in TV client with a solver last. **17 Dec 2026, interim:** you kept this order after P1-6 found Android VR URLs paced to about playback speed at 4K60 and 8K (`spikes/P1-youtube-access.md`). Phase 2 measures stalls on the headset. If 4K60 or 8K stalls there, NewPipe takes flat video up to 2160p. **17 Dec 2026, solver closed:** you chose no solver in the first version. Signed-in TV gives only 360p without SABR, so the TV resolver is dropped from v1. Age-restricted and made-for-kids videos show "Can't play this video here". Revisit only if R2 forces a SABR client. **17 Dec 2026, reopened by P2-3:** Android VR's URLs are refused (HTTP 403) after about one minute of video, so Android VR cannot be the primary stream source as it stands. **17 Dec 2026, decided:** your Premium account changes nothing. The PC shows the same 403 on one mid-file range for Android VR, and your account's TV client is SABR-only for HD too. You chose NewPipe first and Android VR as the fallback. | Phase 1, speed in Phase 2 |
| D2 | Is the signed-in TV client's home feed close enough to the normal YouTube home page? | Yes, flattened into a grid. **Closed 18 Dec 2026:** your account's feeds checked out in the headset (P7-7). | Phases 1 and 4 on the test account, compared with the same account on your phone. Then your eyes in Phase 7, on your own account. **17 Dec 2026, Phase 1:** you compared `home` with your phone on the test account: "it mostly matches, or enough to call it a win". Phase 7 still checks it on your own account. |
| D3 | What is the highest resolution the headset plays cleanly, and which codec is preferred at each resolution? | Whatever the decoder reports it can handle. AV1 preferred above 2160p. **17 Dec 2026, measured:** 2160p60 plays with 0 dropped frames in AV1 and VP9. 8K is not offered by NewPipe and is not required (you: 4K60 will do). Preference AV1 > VP9 > AVC at every height. **Closed 17 Dec 2026:** you passed the Phase 2 headset checks (4K crisp, sync flawless). | Phase 2 |
| D4 | Where does the glow get its colour from during playback? | A tiny low-resolution copy of the video feeding a projection light. **Closed 18 Dec 2026:** you compared G2 and G1H on the headset and found a point light looks like a single spot. Decision: G2 (the main picture on the readable path) feeding a floor shader adapted from Meta's Premium Media sample, for a soft, screen-shaped glow and faint reflection. G1 cannot run (no software decoders on Horizon OS). See `03-architecture.md` section 9 and `spikes/P6-glow.md`. | Phase 6 |
| D5 | Can VR180 be rendered correctly with what the SDK offers? | Unknown. 360 first. **18 Dec 2026:** yes, on the SDK's 180 shape (P8-3, `spikes/P8-vr180.md`). 360 plays flat for the MVP, your choice: YouTube's 360 formats are cubemaps. **Closed 18 Dec 2026:** you passed VR180 in the headset. | Phase 8 |
| D6 | The thumbstick's forward and back axis now moves the screen (Q9). Lists need that axis for scrolling too. How do they share it? | The stick scrolls while the pointer rests on a list: the home feed, comments, suggestions. Anywhere else it moves the screen closer or farther. While the screen is grabbed with grip (Q15), the stick always moves it closer or farther, whatever is under the pointer. Lists can also be dragged with the index trigger. While a video plays with menus hidden there is no list, so the stick always moves the screen. **Closed 17 Dec 2026:** you passed the Phase 3 headset check: scrolling a list and moving the screen stay out of each other's way. | Your call, then Phase 3 in the headset |
| D7 | With the right controller only (Q10), how do you leave a playing video? | Press B to bring up the menus, then select Back on the top bar. Shortcut: hold B for half a second. **17 Dec 2026: closed on the default; you passed the Phase 5 headset checks.** Also: with the menus hidden, the trigger shows the transport bar alone without pausing. **Changed 23 Dec 2026 (issue #47, your word): the top bar's Back no longer leaves the video; it opens the page you came from over the video, which plays on. Only holding B (kept, your answer) and the top bar's Home stop a video.** | Your call, then Phase 5 in the headset |
| D8 | Environments: which steps are in scope? (`07-environments.md`) | Step 1 (backdrops) now. **19 Dec 2026: you approved the plan "with recommendations for now". Step 1 is built on the branch `environments`. Steps 2 to 4 are not started.** | Your call |
| D9 | Does the void stay the default environment? | Yes. **19 Dec 2026: taken as approved with the recommendations.** | Your call |
| D10 | Where is the environment control? | Settings card plus a row in the player menu. **19 Dec 2026, your word: "Use an environment icon on the topnav to move between environments. put it before settings cog in the order." Built: a top-bar icon just before the cog, each press moving to the next environment, and an Environment card in Settings. No player-menu row: the top bar already reaches it mid-video.** | Your call |
| D11 | Which backdrops first? | Void, Stars, and two dark skies you choose from a shortlist. **Closed 19 Dec 2026: Stars and all three candidates stay ("all can stay"). You also asked for a higher quality starfield; its stars are now drawn as points of light.** | Your eyes on the headset |
| D12 | Environment asset policy? | CC0, public domain or our own only, committed at final size with a recorded source. **19 Dec 2026: taken as approved. Sources and licences are in `tools/environments/README.md`.** | Your call |
| D13 | Is passthrough ("Your room") now wanted? | Not decided. The working assumption below stands until you say. | Your call |
| D14 | Local network media (DLNA): build the feature (`08-dlna.md`, step 2; roadmap P10-1 to P10-7)? | Yes. **21 Dec 2026:** you approved the proposal and the spike ("branch off of main and implement this plan"). The spike passed: the headset found two servers and played six files (`spikes/P10-dlna.md`). **Closed 21 Dec 2026, your word: "Logged in. D14-17 Go with your best decision. No need for DTS/TrueHD at this time nor a JellyfinAPI, just browsing sources and playing files from them." Step 2 is built (roadmap P10-1 to P10-7, version 6).** | Your call |
| D15 | Bundle an FFmpeg audio decoder so DTS and TrueHD sound plays? | Not yet. The headset has no decoder for either (measured). First see whether your films carry them and whether Jellyfin converting the sound is enough. It would add a GPL-3.0 native library to the APK. **Closed 21 Dec 2026: no ("No need for DTS/TrueHD at this time"). A file whose only sound is DTS or TrueHD stops once and offers "Play without sound".** | Your call, after trying your own films |
| D16 | A Jellyfin-API source later, beside DLNA (posters, resume, watched state, subtitles; needs a login kept on the headset)? | Decide after living with step 2. **Closed 21 Dec 2026: no ("nor a JellyfinAPI, just browsing sources and playing files from them").** | Your call |
| D17 | Does the release build allow plain http? DLNA has no https. | Yes, with the rule tested in the debug build: plain http allowed, YouTube's and Google's hosts kept https-only. Android's rule file cannot limit it to local addresses. Without it the feature stays in the debug build. **Closed 21 Dec 2026: yes ("D14-17 Go with your best decision"). The rule is in every build; checked on the headset: plain http to youtube.com and google.com is refused before any request.** | Your call |

The alternative for D6 is to give the stick to the screen entirely and scroll only by dragging. That is simpler to explain and slower to browse with.

## Working assumptions

Used unless you say otherwise. Any of these is cheap to change before its phase starts.

- Targets are Quest 3 and Quest 3S.
- VR only. No passthrough mode (D13 would change this). The dark void is the default surroundings; since 19 Dec 2026 a sky can be chosen in its place (ENV-4, D8).
- Bringing the screen closer is a real move toward you, not a scale in place. In a void the two look nearly identical. Phase 3 compares them for comfort.
- The side panels, top bar and transport controls travel with the screen.
- A grab starts only with the pointer on the screen, and only once the controller has moved past a small dead zone, so a finger resting on the grip does not nudge it.
- The screen turns to keep facing you as it is dragged, including when it is raised overhead.
- Where the screen was left is saved between sessions. The reset in settings puts it back straight ahead.
- One sideways flick of the thumbstick is one 10-second step. Holding it repeats.
- The thumbstick is read as four digital directions, which is all the SDK documents. So the screen moves closer or farther at one fixed speed that eases in, however far the stick is pushed.
- A push of the stick counts for one axis only. The first direction to register owns the stick until it returns to centre, so a seek flick never moves the screen and a pull never seeks.
- The left thumbstick does what the right one does, but nothing ever needs it.
- Trigger selects. A is play/pause while watching. B toggles the menus while watching and goes back a page while browsing.
- B acts when it is released, so holding it to leave a video (D7) does not flash the menus first. On the first page B does nothing. Leaving the app is the Meta button's job.
- Shorts shelves are left out of the home grid. A Short reached any other way plays as an ordinary vertical video. Since issue #25 (19 Dec 2026) Shorts have their own page in the left menu, fed by YouTube's Shorts sequence (`reel/reel_watch_sequence`, TV client, signed in); the home grid still leaves them out.
- Feed items that are not videos, playlists or channels (posts, promotions, games) are skipped.
- The test account is a secondary Google account that has been used enough to have feeds: a few subscriptions, some watch history, a playlist. Everything is built and checked on it. Your own account signs in at the end of Phase 7.
- Selecting a channel name during playback stops the video and shows the channel on the screen.
- Comments are read-only.
- Where a video has more than one audio track, the English one plays if there is one. Otherwise the original plays.
- A speed picker is included alongside the quality picker.
- Videos watched in QuestTube are reported to your YouTube watch history, as the official app would.
- HDR video plays in its SDR version, at the highest resolution that version offers.
