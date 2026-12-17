# QuestTube

QuestTube is a seated theater for Meta Quest 3. A large virtual screen plays YouTube in a WebView through the [YouTube IFrame Player API](https://developers.google.com/youtube/iframe_api_reference). The person watching can resize that screen and move it closer or farther. Thumbsticks scrub forward and backward.

The account on the headset has YouTube Premium, so a normal embed plus a logged-in WebView session is the playback plan. The screen plays flat video.

This repository is the Spatial SDK skeleton. The headset shows a black theater screen, the WebView loads the IFrame API script, and the seek, play, and pause calls are stubbed. Choosing a video and driving `YT.Player` is the next iteration.

## Prerequisites

| Tool | What to install | Link |
| --- | --- | --- |
| Android Studio Narwhal 2025.1.1 or newer | Required by Android Gradle Plugin 8.11. Panda, Quail, or Rabbit also work with the current Meta VR Plugin. | [developer.android.com/studio](https://developer.android.com/studio) |
| JDK 17 | Bundled with Android Studio. Install a standalone JDK 17 only for command-line builds. Point Gradle at it, not at a Java 8 install. | [Adoptium Temurin 17](https://adoptium.net/temurin/releases/?version=17) |
| Meta VR Plugin for Android Studio | Project templates, device dropdown, Spatial Simulator, and Meta VR CLI. In Android Studio: **Settings → Plugins → Marketplace**, search **Meta VR**. | [Install guide](https://developers.meta.com/vr/documentation/android-apps/meta-vr-android-studio-plugin/) |
| Meta Spatial Editor | Visual scene tool. The download includes the CLI the Gradle plugin uses when a `.metaspatial` scene is exported. This skeleton spawns the screen in code, so the first build does not need the CLI. | [Windows](https://developers.meta.com/vr/downloads/package/meta-spatial-editor-for-windows/) · [Mac](https://developers.meta.com/vr/downloads/package/meta-spatial-editor-for-mac/) |
| Meta Quest Developer Hub | Desktop companion for the headset. Current builds are labeled **Meta VR Developer Hub**. Same app, same Windows package. | [Windows download](https://developers.meta.com/vr/downloads/package/oculus-developer-hub-win/) |
| Meta Spatial SDK 0.15.0 | Pulled from Maven Central by Gradle (`com.meta.spatial:*`). No SDK zip to unpack. | [Release notes](https://developers.meta.com/vr/downloads/package/meta-spatial-sdk/) |

Headset:

1. Create a [Meta developer account](https://developers.meta.com/vr/sign-up/) and a developer organization.
2. Install the Meta Horizon mobile app, pair the Quest 3, and turn on [Developer Mode](https://developers.meta.com/vr/documentation/android-apps/enable-developer-mode/).
3. Use a USB-C cable that carries data. A charge-only cable will not show the headset in Android Studio.

Step-by-step first run, including the headset prompt and Gradle JDK, is in [SETUP.md](SETUP.md).

## Open, sync, and deploy

1. Install the tools in the table above. In Android Studio, set **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK** to the embedded JDK 17.
2. **File → Open** and choose this folder (`QuestTube`), the one that contains `settings.gradle.kts`.
3. Let Gradle sync. The first sync downloads Gradle 9.4.1 and the Spatial SDK artifacts.
4. Plug in the Quest 3. Put the headset on and accept **Allow USB debugging**.
5. In the device dropdown, select the Quest 3 and click **Run**.

Confirm the device from a terminal if the dropdown stays empty:

```bat
adb devices
```

`adb` ships with the Android SDK platform-tools. Meta Quest Developer Hub can install and run the APK as well.

Package name: `com.questtube`. Activity: `com.questtube.QuestTubeActivity`.

## What the skeleton does

- One `AppSystemActivity` (`QuestTubeActivity`) registers `VRFeature` and, in debug builds, cast input forwarding, hot reload, and the Data Model Inspector.
- A layout-XML panel hosts a `WebView`. The page loads `https://www.youtube.com/iframe_api` and leaves `YT.Player` unconstructed.
- `YouTubePlayerBridge` is the JavaScript bridge for `seekTo`, `playVideo`, and `pauseVideo`.
- `ThumbstickScrubSystem` reads digital thumbstick directions from `ButtonBits` and calls a stub. Spatial SDK 0.15 does not expose an analog stick vector on `Controller`.
- `IsdkGrabbable` and `IsdkPanelResize` (relayout, 16:9, about 1.3 m to 6 m wide) let you grab the screen and resize it. `ScreenPlacement` is the programmatic distance and scale API for a later binding.
- Locomotion is unregistered so both thumbsticks stay available for scrubbing.
- The screen is spawned at runtime, 3.5 m in front of the floor origin, 3.2 m × 1.8 m. A Spatial Editor composition can replace that later. See the comment in `app/build.gradle.kts`.

## Layout

```
QuestTube/
├── app/src/main/java/com/questtube/
│   ├── QuestTubeActivity.kt
│   ├── input/ThumbstickScrubSystem.kt
│   ├── screen/ScreenPlacement.kt
│   └── youtube/
│       ├── YouTubePlayerBridge.kt
│       └── YouTubeWebViewSetup.kt
├── app/src/main/assets/youtube/player.html
├── app/src/main/res/layout/youtube_screen.xml
├── gradle/libs.versions.toml
├── SETUP.md
├── AGENTS.md
└── planning/
```

## Build toolchain

Matched to [Meta Spatial SDK Samples](https://github.com/meta-quest/Meta-Spatial-SDK-Samples) at the time this repo was created.

| Tool | Version |
| --- | --- |
| Meta Spatial SDK | 0.15.0 |
| Android Gradle Plugin | 8.11.1 |
| Gradle | 9.4.1 |
| Kotlin | 2.1.0 |
| JDK | 17 |
| compileSdk / minSdk / targetSdk | 34 |
| Horizon OS SDK | 69 |

## References

- [Meta Spatial SDK Samples](https://github.com/meta-quest/Meta-Spatial-SDK-Samples), including [StarterSample](https://github.com/meta-quest/Meta-Spatial-SDK-Samples/tree/main/StarterSample) and [MediaPlayerSample](https://github.com/meta-quest/Meta-Spatial-SDK-Samples/tree/main/MediaPlayerSample)
- [Spatial SDK documentation](https://developers.meta.com/vr/documentation/spatial-sdk/)
- [Register a panel](https://developers.meta.com/vr/documentation/spatial-sdk/spatial-sdk-2dpanel-registration/)
- [Resizable panels](https://developers.meta.com/vr/documentation/spatial-sdk/spatial-sdk-resize-panel/)
- [Play a video in a WebView](https://developers.meta.com/vr/documentation/spatial-sdk/spatial-sdk-firstapp-playavideo/)
- [YouTube IFrame Player API](https://developers.google.com/youtube/iframe_api_reference)
