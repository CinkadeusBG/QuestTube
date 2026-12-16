# QuestTube first run

Do these once on the development PC, then once on the Quest 3. After that, open the project and click **Run**.

## 1. Install the PC tools

Install them in this order. Each link is the official download or install page.

1. **Android Studio Narwhal 2025.1.1 or newer**
   [https://developer.android.com/studio](https://developer.android.com/studio)

   During setup, install the Android SDK. Quest 3 uses Android 14 (API 34). In **SDK Manager → SDK Platforms**, install **Android 14.0 (API 34)**. In **SDK Tools**, install **Android SDK Platform-Tools** and **Android SDK Build-Tools**.

2. **JDK 17**
   Android Studio already includes it. For a terminal build, install [Temurin 17](https://adoptium.net/temurin/releases/?version=17) and set `JAVA_HOME` to that JDK. A Java 8 `java` on `PATH` will not run this Gradle wrapper.

3. **Meta VR Plugin for Android Studio**
   [https://developers.meta.com/vr/documentation/android-apps/meta-vr-android-studio-plugin/](https://developers.meta.com/vr/documentation/android-apps/meta-vr-android-studio-plugin/)

   Or, inside Android Studio: **File → Settings → Plugins → Marketplace**, search **Meta VR**, install, and restart.

4. **Meta Spatial Editor** (includes the CLI)
   - Windows: [https://developers.meta.com/vr/downloads/package/meta-spatial-editor-for-windows/](https://developers.meta.com/vr/downloads/package/meta-spatial-editor-for-windows/)
   - Mac: [https://developers.meta.com/vr/downloads/package/meta-spatial-editor-for-mac/](https://developers.meta.com/vr/downloads/package/meta-spatial-editor-for-mac/)

   Install it before you add a `.metaspatial` scene. The current project spawns the theater screen in `QuestTubeActivity`, so Gradle does not call the CLI on a normal build.

5. **Meta Quest Developer Hub** (the Windows app is now titled Meta VR Developer Hub)
   [https://developers.meta.com/vr/downloads/package/oculus-developer-hub-win/](https://developers.meta.com/vr/downloads/package/oculus-developer-hub-win/)

   Log in with the same Meta account you use on the headset. Use it for logcat, screenshots, and casting while you iterate.

Spatial SDK libraries themselves come from Maven when Gradle syncs. The release notes are here: [https://developers.meta.com/vr/downloads/package/meta-spatial-sdk/](https://developers.meta.com/vr/downloads/package/meta-spatial-sdk/).

## 2. Prepare the Quest 3

Official walkthrough: [Enable Developer Mode](https://developers.meta.com/vr/documentation/android-apps/enable-developer-mode/).

1. Create a developer account: [https://developers.meta.com/vr/sign-up/](https://developers.meta.com/vr/sign-up/).
2. On your phone, install the **Meta Horizon** app and pair the Quest 3.
3. In the phone app, open the headset settings and turn on **Developer Mode**. The headset restarts.
4. Connect a data-capable USB-C cable to the PC.
5. Put on the headset and accept **Allow USB debugging**. Check **Always allow from this computer** if you want to skip the prompt next time.

## 3. Open the project

1. Start Android Studio.
2. **File → Open** and select the `QuestTube` folder (the directory that contains `settings.gradle.kts`).
3. When prompted for the Gradle JDK, choose **Embedded JDK** (17). If a sync error mentions Java 8 or an unsupported class file version, the Gradle JDK is wrong. Set it under **Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK**.
4. Wait for **Gradle sync** to finish. The first sync downloads Gradle 9.4.1 and `com.meta.spatial` 0.15.0 from Maven Central.

If Android Studio asks to upgrade the Android Gradle Plugin, stay on **8.11.1** until you intentionally bump `gradle/libs.versions.toml` together with the Spatial SDK version. The plugin and every `com.meta.spatial` artifact must stay on the same version.

## 4. Deploy over USB

1. Confirm the headset is visible:

   ```bat
   adb devices
   ```

   You want a line that ends in `device`. `unauthorized` means the headset prompt was not accepted. `no devices` means the cable, driver, or Developer Mode.

2. In Android Studio’s device dropdown, select the Quest 3.
3. Click **Run** (the green triangle) with the `app` configuration.
4. Put the headset on. QuestTube should open as a VR app with a large black screen about 3.5 m in front of you. The page text changes to **YouTube IFrame API ready. No video loaded.** when `youtube.com` is reachable.

Grab the screen with the grip or ray and pull it closer or farther. Drag a corner handle to resize it. Thumbsticks do not seek yet. That callback is a stub in `QuestTubeActivity.registerScrubSystem`.

## 5. Optional checks

- **Meta Spatial Simulator** is in the Meta VR Plugin device dropdown. It is useful for a quick look at the panel. Controller thumbsticks and the Quest WebView still need the headset.
- **Data Model Inspector** is registered in debug builds. The Meta VR Plugin shows it while the app is running.
- **Cast input forwarding** is registered in debug builds so MQDH cast can forward mouse input. Leave it out of release.

## When you add a Spatial Editor scene

Create `app/scenes/Main.metaspatial` in Meta Spatial Editor, then add an export item inside the `spatial { }` block in `app/build.gradle.kts`:

```kotlin
scenes {
    exportItems {
        item {
            projectPath.set(layout.projectDirectory.dir("scenes").file("Main.metaspatial"))
            outputPath.set(layout.projectDirectory.dir("src/main/assets/scenes"))
        }
    }
}
```

That export task runs the Spatial Editor CLI. If Gradle reports **Meta Spatial Editor CLI not found**, install Editor from the links above. If it is installed in a custom folder, set `cliPath` inside `scenes { }` to the `CLI.exe` next to the editor.

Until that export exists, keep spawning the screen from `onSceneReady`. A scene and a code-spawned panel with the same registration id would create two screens.

## Troubleshooting

| What you see | What to do |
| --- | --- |
| Gradle wants Java 11 or older, or fails on a class file version | Set Gradle JDK to 17. |
| `SDK location not found` | Create `local.properties` with `sdk.dir=C:\\Users\\you\\AppData\\Local\\Android\\Sdk` (Android Studio writes this when the SDK is installed). The file is gitignored. |
| Headset missing from the device list | Data USB cable, Developer Mode on, `adb devices`, accept the in-headset prompt. |
| App installs and immediately closes | Confirm `android:configChanges` is still on `QuestTubeActivity`. Horizon OS v85 and later expect that mask. |
| Black screen and the status line never updates | The headset needs a network path to `https://www.youtube.com/iframe_api`. |
| `Meta Spatial Editor CLI not found` | You turned on scene export. Install Spatial Editor, or remove the `exportItems` block to return to the code-spawned screen. |
