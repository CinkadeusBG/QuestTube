# Status

Kept up to date by the coding agent. Newest entry first. One entry per finished task: what was done, and the evidence for its check.

## Now

- **Phase:** 0, not started.
- **Next task:** P0-1.
- **Blocked on:** nothing. P0-1 installs the Meta VR CLI on the PC, so it starts by asking you.

## Waiting on you

- D6: confirm how scrolling and moving the screen share the thumbstick's forward and back axis (`02-open-questions.md`).
- D7: confirm how you leave a playing video with the right controller only (`02-open-questions.md`).
- Choose the secondary Google account for Phases 1 to 7, the test account. Before Phase 1, seed it and give its channel handle (list at the top of Phase 1 in `04-roadmap.md`).
- Confirm the test video list once the agent proposes it (`test-videos.md`).
- Glance at the working assumptions added in the plan review (`02-open-questions.md`): the stick is digital so the screen moves at one speed, Shorts shelves are left out of home, B acts on release, and your own account signs in at the end of Phase 7.
- `CLAUDE.md` is now one line that imports `AGENTS.md`. Delete it if you no longer use Claude Code, or if your version is 2.1.277 or later, which reads `AGENTS.md` by itself.

## Log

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
