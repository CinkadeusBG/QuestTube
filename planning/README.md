# QuestTube planning

The plan for rebuilding QuestTube as a native Quest 3 YouTube client.

**Status (16 Dec 2026):** plan complete and reviewed once. No app code changed yet. Next step is Phase 0 in the roadmap.

## The plan in five lines

- **Framework:** stay on Meta Spatial SDK. Replace the IFrame/WebView player entirely.
- **YouTube:** our own client for YouTube's internal API, signed in with a smart-TV style code. Unofficial, accepted as such.
- **Video:** Media3 ExoPlayer decoding straight to a compositor layer, which is what makes 4K and higher possible.
- **Layout:** one screen, with panels that appear beside it. Nothing but the picture while a video plays. B brings the panels up.
- **Order:** prove sign-in and stream access on the PC first, then 4K playback on the headset, then build the UI.

## Files

Read in this order.

| File | What it holds |
| --- | --- |
| [00-requirements.md](00-requirements.md) | The brief as numbered requirements, and what the reference images show |
| [01-groundwork-audit.md](01-groundwork-audit.md) | What is in the repo today, what survives, what is replaced and why |
| [02-open-questions.md](02-open-questions.md) | Decisions made, questions still open and which spike settles each, working assumptions |
| [03-architecture.md](03-architecture.md) | The design: modules, YouTube access, playback, scene and panel layout, controls, state, glow |
| [04-roadmap.md](04-roadmap.md) | Ten phases with tasks, agent checks, your headset checks, and requirement coverage |
| [05-risks.md](05-risks.md) | What can go wrong, how you would notice, and the fallback |
| [06-research.md](06-research.md) | Sourced findings behind the design, and unverified leads |
| [07-environments.md](07-environments.md) | Environments: the proposal, approved 19 Dec 2026, and what was built of it (step 1, backdrops) |
| [STATUS.md](STATUS.md) | Live progress log, kept by the coding agent |
| [test-videos.md](test-videos.md) | The test video list, to be filled in at the start of Phase 1 |

Spike reports will appear under `spikes/` as phases run.

`AGENTS.md` at the repo root gives the coding agent its rules and points it here. The plan is not tied to one coding tool (Q16). Any agent that reads `AGENTS.md` can pick the work up from `STATUS.md`.

Requirement IDs (`BRW-1`, `PLY-4`, and so on) are defined in `00-requirements.md`. Answered questions (`Q1` to `Q16`) and open decisions (`D1` to `D13`) are in `02-open-questions.md`. Risk IDs are in `05-risks.md`.
