# QuestTube first run

Do these once on the development PC, then connect the headset. After that, build from a terminal and install with the Meta VR CLI. None of these steps depends on a particular coding tool.

## 1. Install the PC tools

1. **JDK 17.** The Gradle wrapper does not run on Java 8. `metavr doctor` prints the JDK it found. Set `JAVA_HOME` to that JDK 17.

2. **Android SDK.** Platform 34, platform-tools, and build-tools. `metavr doctor` prints the SDK path. `local.properties` holds `sdk.dir` and is gitignored.

3. **Meta VR CLI.** In PowerShell:

   ```powershell
   iwr -useb https://developers.meta.com/vr/install-cli/windows/ | iex
   ```

   The binary lands in `%USERPROFILE%\.metavr\bin`. Open a new terminal so `PATH` picks it up, then:

   ```bat
   metavr doctor
   metavr device list
   ```

   `metavr init -y --no-auth` installs the CLI's skills for the coding tools it detects on this PC and does not sign in to a Meta account. Take any later command from `metavr --help`. Meta's web pages and the installed CLI sometimes disagree, and the CLI is the one that runs.

Spatial SDK libraries come from Maven when Gradle runs. There is no SDK zip.

## 2. Prepare the headset

1. Create a developer account and turn on Developer Mode for the headset in the Meta Horizon phone app.
2. Connect a data-capable USB-C cable.
3. Put the headset on and accept **Allow USB debugging**. Check **Always allow from this computer** to skip the prompt next time.

`metavr device list` should show the headset. `unauthorized` means the prompt was not accepted.

## 3. Build

From the repo root, with `JAVA_HOME` on JDK 17:

```bat
gradlew.bat build
```

`gradlew.bat :app:assembleDebug` builds only the app. `gradlew.bat :youtube:test` runs the fixture check.

## 4. Install and launch

```bat
metavr app install app\build\outputs\apk\debug\app-debug.apk
metavr app launch com.questtube.debug --cold-start --verify
```

The release build, for everyday use:

```bat
gradlew.bat :app:assembleRelease
metavr app install app\build\outputs\apk\release\app-release.apk
```

It is signed with the key in `.questtube` under your home folder: `release.jks`, with its passwords in `signing.properties` beside it. Neither is in the repo. Without `signing.properties` the build comes out unsigned (`app-release-unsigned.apk`) and will not install. **Back up both files.** An update signed with any other key will not install over the app; the only way back is to uninstall it, which signs it out.

Put the headset on. You should be standing in a dark space with a floor, and a blank screen should sit in front of you at about eye height. Looking around should be smooth.

A screenshot of that view:

```bat
metavr capture screenshot -o screenshot.jpg
```

`metavr capture screenshot` uses MetaCam, which captures the VR view. Do not use a plain framebuffer dump for this check.

## 5. Ping the debug receiver

Debug builds only. The debug build is its own app, `com.questtube.debug` ("QuestTube debug"), beside the release build `com.questtube`. Each keeps its own sign-in. Its activity is `com.questtube.debug/com.questtube.QuestTubeActivity`. Clear the log, send `ping`, then read it back:

```bat
metavr log --clear --tag QuestTube/Debug
metavr adb shell am broadcast -a com.questtube.DEBUG_COMMAND -n com.questtube.debug/com.questtube.input.DebugCommandReceiver --es command ping
metavr log --tag QuestTube/Debug --level I
```

The same broadcast with `--es command stats` logs the current playback session line under `QuestTube/Debug`. Other commands: `"'play VIDEO_ID [height]'"`, `"'seek +10'"` (any multiple of 10, minus goes back), `pause` (toggles), `pos`, `stop`, `run-tests`. Words after the first need the inner quotes, as shown.

The log line is `ping ok`, under the tag `QuestTube/Debug`. Release builds have no receiver. The receiver never writes the command text, so a bad argument cannot land in the log.

## When you add a Spatial Editor scene

Do not add a `scenes { exportItems }` block until `app/scenes/Main.metaspatial` exists. The export task runs the Spatial Editor CLI and fails the build without that file. Until then the room is spawned from `QuestTubeActivity`.

## Troubleshooting

| What you see | What to do |
| --- | --- |
| Gradle fails on a class file version, or Java 8 is on `PATH` | Set `JAVA_HOME` to the JDK 17 from `metavr doctor`. |
| `SDK location not found` | Write `sdk.dir` in `local.properties`. The file is gitignored. |
| `metavr device list` shows nothing or `unauthorized` | Data cable, Developer Mode, accept the in-headset prompt. |
| App installs and immediately closes | `android:configChanges` must stay on `QuestTubeActivity`. |
| Screenshot is black | The headset may be asleep. Put it on, or override the proximity sensor in Meta Quest Developer Hub, then capture again. |
| `ping` has no log line | Confirm the installed build is debug, and that the broadcast names `com.questtube.debug/com.questtube.input.DebugCommandReceiver`. |
