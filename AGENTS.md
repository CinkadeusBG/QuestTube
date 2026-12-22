# QuestTube

A native Meta Quest 3 YouTube client for one person's headset. A big screen in a dark room, the signed-in YouTube on it, playback that gets out of the way. It also plays video files from media servers on the home network (DLNA). Kotlin, Meta Spatial SDK, Media3 ExoPlayer, and our own client for YouTube's internal API.

This file holds the rules for any AI coding agent working in this repo, whichever tool runs it. It is the only place they live. `CLAUDE.md` is a one-line import of this file for tools that look for that name. Do not add rules to a tool-specific file.

## Read first

Everything about what to build and in what order is in `planning/`:

1. `planning/STATUS.md` — where the work stands and what is next. **Update it after every task.**
2. `planning/04-roadmap.md` — phases, tasks, and the check for each task.
3. `planning/03-architecture.md` — the design. Follow it. If it is wrong, say so and propose the change before coding around it.
4. `planning/02-open-questions.md` — what was decided, what is still open, and the working assumptions.
5. `planning/06-research.md` — sourced facts, and leads marked unverified.

Work one roadmap task at a time, in order. A task is finished when its check passes and the evidence is in `STATUS.md`.

The work can change hands between sessions and between tools at any task boundary. `STATUS.md` is the handover. Do not leave anything the next session needs in a tool's private memory or in chat history.

## Hard rules

- **Never commit credentials or account data.** Tokens live outside the repo, in `.questtube/` under the user's home folder. Captured API responses hold the owner's feed and history; keep them in the git-ignored `captures/` folder and commit only hand-trimmed, anonymised fixtures. This repo has a GitHub remote.
- **Never print a token**, in logs, test output or `STATUS.md`.
- **Use the secondary Google account** for development and tests. Ask before doing anything that writes to the owner's main account. Every test write (like, subscribe, save) is undone in the same run. The test bench refuses write commands on any account but the named test account. Do not work around that.
- **Be gentle with YouTube.** No request loops, no parallel bursts, no retrying a 4xx. A blocked account cannot be fixed with code.
- **Do not trust memory for APIs.** Spatial SDK, Media3 and YouTube's internal API all change faster than training data. Look up Spatial SDK and Quest details with the Meta VR CLI docs search (`metavr docs search`, or the same search through its MCP server). Take InnerTube client values, endpoints and response shapes from current reference source: yt-dlp, YouTube.js, NewPipeExtractor.
- **Ask before installing anything on the owner's PC or headset** beyond what Gradle downloads for the build.
- **Stop and ask** when a spike's result contradicts a default in `planning/02-open-questions.md`, when a phase's checks cannot be made to pass, or when a fix would mean changing the architecture.

## Module boundaries

- `:youtube` is pure Kotlin/JVM. No Android imports, no Spatial SDK imports.
- `:app` never builds an InnerTube request. It calls `:youtube` interfaces.
- `:youtube-cli` is the test bench. Every `:youtube` capability gets a subcommand. `doctor` runs all the read-only ones, and `doctor --writes` adds the write round-trips on the test account.
- Client names, versions and user agents live only in `ClientProfiles.kt`.
- `:dlna` is pure Kotlin/JVM, like `:youtube`: no Android imports. It finds and browses media servers on the local network (`planning/08-dlna.md`). The bench drives it with the `dlna` commands. It never logs a title; captured listings hold the owner's library and stay in `captures/`.
- `:app` reaches `:dlna` only through `lan/LanLibrary.kt`. A file from a media server is never a YouTube video: it is its own kind in the state (`Watching.lan`), under a made-up `lan:` key, and nothing about it goes to YouTube. `:app` logs a file by that key only, never by title or address, in every build.

## Spatial SDK notes

- Every `com.meta.spatial` artifact and the `com.meta.spatial.plugin` Gradle plugin share one version (`spatialsdk` in `gradle/libs.versions.toml`). Pinned at 0.15.0. Do not upgrade as a side effect of other work.
- Floor reference space. Passthrough off. `LocomotionSystem` stays unregistered so the thumbsticks are free.
- The main picture uses `VideoSurfacePanelRegistration`, direct-to-surface. It gets no Android input events. Do not put UI on it. It is a compositor layer, ordered behind the UI panels with `zIndex`.
- UI is Jetpack Compose in view-based panels. Text entry uses the UI Set's text fields.
- Thumbsticks are digital direction bits in `ButtonBits`. No analog stick value is documented in 0.15.0. Grip is `ButtonSqueezeR`, the index trigger is `ButtonTriggerR`.
- Debug-only features (cast input forwarding, hot reload, data model inspector, the debug command receiver) stay inside `BuildConfig.DEBUG`.
- Do not add a `scenes { exportItems }` block unless a `.metaspatial` scene exists. It shells out to the Spatial Editor CLI and fails the build without it.
- The old skeleton's coordinate notes (+Z in front of the user, panels need a 180° yaw to face them) were never tested on a headset. Verify before relying on them.

## Build, deploy, inspect

- Build: `gradlew :app:assembleDebug`. Test the YouTube layer: `gradlew :youtube:test` and `gradlew :youtube-cli:run --args="doctor"`.
- Deploy, launch, screenshot and read logs through the Meta VR CLI. Use its MCP server (`metavr mcp server`, stdio) if your tool speaks MCP, and the `metavr` command line if it does not. Plain `adb` does the same jobs when neither is set up.
- Drive the app without controllers through the debug command receiver. It feeds the same reducer as real input.
- The headset can sit on a desk for automated checks if its proximity sensor is overridden in Meta Quest Developer Hub. Ask the owner to do that.
- Log under `QuestTube/<Subsystem>`. Playback logs one line per session: decoder, video size, frames rendered and dropped.

## Versioning

- The app's version is one whole number, `appVersion` in `app/build.gradle.kts`; it is both `versionCode` and `versionName`, and Settings' Account card shows it as "v1". Version 1 is the first release candidate (issue #24).
- Raise it by one in every pull request to `main` that changes the app, and say the new number in the pull request and in `STATUS.md`.

## What you cannot check

Sharpness, smoothness, comfort, how the controls feel, how the glow looks. Each phase in the roadmap has a headset checklist for the owner. When the agent checks pass, list those items under "Waiting on you" in `STATUS.md` and stop.
