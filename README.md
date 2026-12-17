# QuestTube

A native Meta Quest 3 YouTube client for one headset. A large screen in a dark room, the signed-in YouTube on it, playback that stays out of the way.

The YouTube client is not built yet. Phase 0 is the room: a void, a floor, and a blank screen. Later phases add sign-in, feeds, and video decoded on the headset.

## Modules

| Module | What it is |
| --- | --- |
| `:app` | The Quest app. Scene, panels, input. It never builds an InnerTube request. |
| `:youtube` | Pure Kotlin. Sign-in, feeds, and stream URLs will live here. No Android. |
| `:youtube-cli` | The PC test bench for `:youtube`. Commands arrive in Phase 1. |

Rules for anyone changing the code are in `AGENTS.md`. Where the work stands is in `planning/STATUS.md`.

## Build

JDK 17 and an Android SDK are required. `metavr doctor` prints the JDK and SDK it found. Point `JAVA_HOME` at JDK 17. A Java 8 `java` on `PATH` will not run this Gradle wrapper.

```bat
gradlew.bat build
```

The debug APK is `app\build\outputs\apk\debug\app-debug.apk`.

Install, launch, and inspect with the Meta VR CLI, or with the same jobs through its `adb` commands. The first-run steps are in [SETUP.md](SETUP.md).

Package name: `com.questtube`. Activity: `com.questtube.QuestTubeActivity`.

## What Phase 0 shows

- Floor reference space, passthrough off, locomotion unregistered so the thumbsticks stay free.
- A dark floor, 16 m by 16 m, under a dim sun.
- A blank Compose panel, 3.2 m by 1.8 m, centred 1.5 m up and 3.5 m in front.
- A debug-only `ping` broadcast. Release builds do not register it.

## Layout

```
QuestTube/
├── app/                 Quest app
├── youtube/             Kotlin/JVM YouTube client
├── youtube-cli/         PC test bench
├── gradle/libs.versions.toml
├── SETUP.md
├── AGENTS.md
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
| JDK | 17 |
| compileSdk / minSdk / targetSdk | 34 |
| Horizon OS SDK | 69 |
