# Risks

Ordered by how much damage each could do. "Signal" is the first thing you would notice.

## YouTube

| ID | Risk | Likelihood | Impact | Signal | Mitigation | If it happens anyway |
| --- | --- | --- | --- | --- | --- | --- |
| R1 | YouTube changes something and stream URLs stop resolving. | Certain, repeatedly, over the app's life | Playback down until fixed | Videos fail to start. `doctor` fails on `resolve`. | Three independent resolvers behind one interface. Client values in one file. NewPipeExtractor is fixed upstream by others. | Bump NewPipeExtractor, refresh client profiles from yt-dlp, fix the named parser. Usually minutes to an evening for an agent. |
| R2 | YouTube serves only its SABR streaming protocol to every client. | Possible within a year or two. Today only the web client is SABR-only. | All three resolvers fail at once | Formats come back without URLs. | None in advance. It is not worth building until needed. | Build a SABR media source for ExoPlayer. Others have done it and published notes. A large task. Last resort: play in an embedded web player at reduced quality. |
| R3 | The TV device-code sign-in is restricted further. Google narrowed it once already, in 2025. | Possible | No signed-in features | Sign-in or token refresh starts failing. | Keep sign-in behind `YouTubeAuth` so the method can change. | Move feeds and actions to a cookie session copied from a desktop browser, using the web client. Fiddlier to set up. Streams keep coming from the resolver chain, which does not depend on sign-in. |
| R4 | The Google account is flagged or blocked for using an unofficial client. | Low. Large communities use such clients daily. | Severe: it is your Premium account | Sign-in challenges, "confirm you're not a bot" errors, forced sign-outs. | Behave like one person watching: no polling, no bursts, caching, backoff. Develop on a secondary account. Sign the Premium account in only when stable. | Stop using the app with that account. Revoke the grant in the Google Account. No technical fix. |
| R5 | The signed-in TV client's home feed is not what you think of as your home page. YouTube's TV app arranges its home in themed rows, so the data may arrive that way. | Medium | BRW-1 only partly met | Phase 1 comparison with your phone. | Flatten rows into one grid, most personal rows first. Checked early, in Phase 1. | The cookie and web client route of R3, which returns the web home feed. |
| R6 | Downloads are throttled to around playback speed, so high bitrates buffer. | Medium | 4K stutters | Phase 1 download-speed check. | Ranged chunk requests the way NewPipe makes them. | Try the next resolver. Lower the default cap. |
| R7 | The TV client returns no comments. | Medium | PLY-7 partly met | Phase 1, task P1-4. | Web profile, then NewPipeExtractor. | Comments show as unavailable. |
| R8 | History reporting silently stops working. | Medium | Recommendations drift. History page misses videos. | Phase 5 check. `doctor`. | Kept separate from playback so it cannot break it. | Fix against a reference client. |
| R9 | Some videos will not play through the first resolver: made for kids, age-restricted, members-only. | Certain | A few videos | Phase 1 test list. | Later resolvers in the chain. The signed-in TV resolver if D1 calls for it. | Clear message and a skip. |

## Quest and Spatial SDK

| ID | Risk | Likelihood | Impact | Signal | Mitigation | If it happens anyway |
| --- | --- | --- | --- | --- | --- | --- |
| R10 | 4K or 8K does not decode or display cleanly. Meta documents artefacts on large panels, and there are user reports of VP9 trouble above 4K. Every video now starts at its highest resolution, so this shows up at once. | Low to medium | PLY-9 | Phase 2. | Direct-to-surface. Capability probe. AV1 preferred above 2160p. | The default becomes the highest resolution that plays cleanly. |
| R11 | The glow's colour source costs frames or will not stay in step. | Medium | ENV-3 looks worse | Phase 6 spike. | Three options ranked in the architecture. | The storyboard-based slow wash, or a fixed dim glow. |
| R12 | Six Compose panels in the app's own process stall the render thread. | Medium | Judder with menus open | Frame-time logs in Phase 4. | Few panels. Lazy lists. Modest thumbnail sizes. | Move panels to a separate process, as Meta's sample does. |
| R13 | The system keyboard does not appear for search. | Low to medium | Search unusable | Phase 4. | Meta's UI Set text fields. | An on-panel keyboard. |
| R14 | Scrolling and moving the screen fight over the same thumbstick axis. | Medium | The screen moves when you meant to scroll, or a list will not scroll | Phase 3. | Decision D6's rule: a list under the pointer wins, grip forces a move. Trigger-drag also scrolls. | Give the stick to the screen alone and scroll by dragging. |
| R15 | VR180's mesh projection cannot be drawn with what the SDK offers. | High | PLY-10 partly met. Nice-to-have only. | Phase 8 spike. | 360 first. | Ship 360 only, or VR180 with the approximate 180 shape. |
| R16 | Spatial SDK is pre-1.0 and several recent releases carried breaking changes. | Medium | Upgrade work | Release notes. | Pin 0.15.0. Upgrade on purpose, one version at a time. | |
| R20 | The cylinder shape misbehaves on the direct-to-surface video panel: it cannot be applied, text or picture softens toward the edges, or rebuilding the panel mid-video shows a visible gap. | Low to medium | SCR-2 | Phase 3, task P3-8. | Tried early. Shape fixed at panel creation, with position kept across a rebuild. | Curved applies to browsing only, or the setting waits for an SDK release that fixes it. |
| R21 | Highest resolution by default means 8K wherever a video offers it: more bandwidth, heat and battery for little visible gain on a flat screen. | Certain on 8K videos | Shorter sessions, possible buffering on a slow link | Phase 2, then daily use. | The quality picker is one click away. | A ceiling setting for the default, if it gets annoying. |
| R22 | A finger resting on the grip drags the screen by accident. | Medium | The screen drifts during a video | Phase 3, task P3-9. | A grab starts only with the pointer on the screen and after the controller passes a dead zone. | Require a short hold before a grab starts. |

## Process

| ID | Risk | Likelihood | Impact | Signal | Mitigation |
| --- | --- | --- | --- | --- | --- |
| R17 | The agent writes Spatial SDK or InnerTube code from stale training data. | High | Wasted cycles | Build errors. Calls that do nothing. | `CLAUDE.md` requires live doc lookup. Small tasks. Build after every change. |
| R18 | A token or a captured response with account data is committed to a repo with a GitHub remote. | Low | Account exposure | Review before push. | Token outside the repo. Captures git-ignored. Rule in `CLAUDE.md`. If it happens: revoke the grant, rewrite history. |
| R19 | The agent tests write actions on the wrong account. | Low | Stray likes or subscriptions | | Secondary account. Every write undone in the same run. Agent asks before any write on the Premium account. |

## Standing position on the unofficial API

Accepted on 16 Dec 2026 with eyes open: this approach is outside YouTube's Terms of Service, it is for one person's headset, it will not be distributed, and it will break from time to time. If any of those change, Q1 and Q2 in `02-open-questions.md` need revisiting.
