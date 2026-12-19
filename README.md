# QuestTube

A native Meta Quest 3 YouTube client for one headset. A large screen in a dark room, the signed-in YouTube on it, playback that stays out of the way.

Phases 0 to 6 are closed, and Phase 7 (hardening) is nearly done. What the app does, and what is still open, is in [REPORT.md](REPORT.md). Where the work stands is in [planning/STATUS.md](planning/STATUS.md).

## Modules

| Module | What it is |
| --- | --- |
| `:app` | The Quest app: scene, panels, input, playback. It never builds an InnerTube request. |
| `:youtube` | Pure Kotlin: sign-in, feeds, actions, stream lookup. No Android. |
| `:youtube-cli` | The PC test bench for `:youtube`. Each capability has a command; `doctor` runs all the read-only ones. |

Rules for anyone changing the code are in `AGENTS.md`.

## Build and install

JDK 17 and an Android SDK are required. The first-run steps are in [SETUP.md](SETUP.md).

```bat
gradlew.bat :app:assembleDebug
gradlew.bat :app:assembleRelease
gradlew.bat :youtube:test
gradlew.bat :youtube-cli:run --args="doctor"
```

| Build | Package | APK |
| --- | --- | --- |
| Release, for everyday use | `com.questtube` ("QuestTube") | `app\build\outputs\apk\release\app-release.apk` |
| Debug, with the debug command receiver | `com.questtube.debug` ("QuestTube debug") | `app\build\outputs\apk\debug\app-debug.apk` |

The two install side by side and keep separate sign-ins. The release build is signed with the key in `.questtube` under your home folder (`release.jks` and `signing.properties`). Back them up: an update signed with another key will not install over the app.

## When YouTube breaks playback

YouTube changes its private API without notice, and every third-party client breaks from time to time. QuestTube has two stream sources, NewPipeExtractor first and YouTube's Android VR client second, so one breaking does not stop playback. When both break, or something else stops working, go through these steps in order. Stop at the first one that fixes it.

### 1. Find out what is broken

On the headset: **Settings → Help → Diagnostics: is YouTube working?** It shows which stream source supplied the last video, whether a source is paused, and runs every read-only check once, one line each.

On the PC, the same checks:

```bat
gradlew.bat :youtube-cli:run --args="doctor"
```

Each failing line names the feed, parser or stream source. To try one video against each source:

```bat
gradlew.bat :youtube-cli:run --args="resolve VIDEO_ID --resolver newpipe"
gradlew.bat :youtube-cli:run --args="resolve VIDEO_ID --resolver android_vr"
```

On the headset, the app logs under `QuestTube/…`. Playback writes one line per video: decoder, size, frames rendered and dropped, and the number of stream requests.

```bat
metavr log --tag QuestTube/Playback
```

### 2. Read what the screen says

| The screen says | What it means | What to do |
| --- | --- | --- |
| "YouTube wants to check this isn't a bot. Try again later." | YouTube is asking this network address for a bot check. It is about the address, not the video. That source is paused for 30 minutes. | Wait. Do not retry in a loop: a flagged address or account cannot be fixed with code. If it lasts for days, go to step 3. |
| "YouTube needs a moment. Resuming at 1:12 in 23 s." | YouTube refused the stream partway through (R29, usually after quick forward seeks in the first minute). The app waits, then fetches fresh addresses. | Nothing. Seeks and the bar still move where it resumes. |
| "Couldn't continue this video." | The refusal outlasted the wait. YouTube sometimes keeps refusing one video on the headset for a few minutes. | Try again in a few minutes, or play something else. If every video does this, go to step 3. |
| "Couldn't load this video." | Neither source could read the video's page. | If Diagnostics fails too, go to step 3. |
| YouTube's own reason, such as "Video unavailable." | The video itself is private, removed or blocked. | Nothing to fix. |
| "Connection lost. Trying again…" | The network dropped. The app tries three times (after 2, 5 and 10 s), then offers Try again. | Check the headset's Wi-Fi. |

### 3. Fix it, cheapest first

1. **Update NewPipeExtractor.** Check its [releases](https://github.com/TeamNewPipe/NewPipeExtractor/releases). NewPipe's team usually fixes a break within days. Set `newpipeExtractor` in `gradle/libs.versions.toml` to the new tag, then run `gradlew.bat :youtube:test` and the `doctor` and `resolve` commands above. If the extractor's visionOS user agent changed, the app follows it, since it reads it from the extractor (`ClientProfiles.streamUserAgent`).
2. **Refresh the client values.** Client names, versions and user agents live only in `youtube/src/main/kotlin/com/questtube/youtube/ClientProfiles.kt`. Take the current ones from yt-dlp's `INNERTUBE_CLIENTS` (`yt_dlp/extractor/youtube/_base.py`) and YouTube.js (`src/utils/Constants.ts`). Do not guess them. Then run `doctor` again.
3. **Fix the named parser.** If a feed or page line fails while playback works, YouTube changed a response's shape. Capture a fresh response with the bench (`raw`, `browse` or `watch`) into the git-ignored `captures/` folder, fix the parser it names, and add a hand-trimmed, anonymised fixture to the tests. Never commit a raw capture: it holds the account's feed and history.
4. **Look at what other clients did.** yt-dlp's issue tracker and changelog are usually the first to describe a new break, often within hours. NewPipe's and YouTube.js's follow.

After any fix, build both apps, install the release build, and play a few videos, including a quick forward seek in the first minute.

### Things not to do

- Do not loop requests, send them in parallel bursts, or retry a 4xx. Be gentle: a blocked account cannot be unblocked with code.
- Do not test writes (like, subscribe, save) on your main account. The bench refuses writes on any account but the named test account.
- Do not upgrade the Spatial SDK at the same time. It is pinned at 0.15.0 and has nothing to do with YouTube breaking.

## Layout

```
QuestTube/
├── app/                 Quest app
├── youtube/             Kotlin/JVM YouTube client
├── youtube-cli/         PC test bench
├── gradle/libs.versions.toml
├── README.md, REPORT.md, SETUP.md, AGENTS.md
└── planning/
```

Captured API responses belong in `captures/` and are gitignored. Tokens belong in `.questtube` under the home folder, never in this repo.

## Build toolchain

Checked against [Meta Spatial SDK Samples](https://github.com/meta-quest/Meta-Spatial-SDK-Samples) StarterSample on 17 Dec 2026. Spatial SDK stays on 0.15.0. Do not bump it on its own.

| Tool | Version |
| --- | --- |
| Meta Spatial SDK | 0.15.0 |
| Android Gradle Plugin | 8.11.1 |
| Gradle | 9.4.1 |
| Kotlin | 2.1.0 |
| Compose BOM | 2024.09.03 |
| Media3 | 1.11.1 |
| NewPipeExtractor | v0.27.1 |
| JDK | 17 |
| compileSdk / minSdk / targetSdk | 34 |
| Horizon OS SDK | 69 |
