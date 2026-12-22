# QuestTube

A native Meta Quest 3 YouTube client for one headset. A large screen in a dark room, the signed-in YouTube on it, playback that stays out of the way.

Phases 0 to 6 are closed, and Phase 7 (hardening) is nearly done. What the app does, and what is still open, is in [REPORT.md](REPORT.md). Where the work stands is in [planning/STATUS.md](planning/STATUS.md).

## Modules

| Module | What it is |
| --- | --- |
| `:app` | The Quest app: scene, panels, input, playback. It never builds an InnerTube request. |
| `:youtube` | Pure Kotlin: sign-in, feeds, actions, stream lookup. No Android. |
| `:youtube-cli` | The PC test bench for `:youtube`. Each capability has a command; `doctor` runs all the read-only ones. Its `dlna` commands drive `:dlna`. |
| `:dlna` | Pure Kotlin: find media servers on the local network and browse them (DLNA). No Android. The app's Network page plays their video files. See `planning/08-dlna.md`. |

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
