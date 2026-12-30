<p align="center">
  <img src="docs/icon.jpg" width="140" alt="QuestTube icon: a red play button on a dark rounded square">
</p>

<h1 align="center">QuestTube</h1>

<p align="center">
  <strong>A big screen in a dark room. Your YouTube, on a Quest 3.</strong><br>
  Native playback. Your signed-in account. The controls get out of the way.
</p>

<p align="center">
  Meta Quest 3 &nbsp;·&nbsp; version 11 &nbsp;·&nbsp; sideloaded
</p>

In December 2026, YouTube updated their app to vibecoded slop garbage that no longer even has thumbstick scrubbing and an awful UX. They set it back years in ease of use and quality. So I decided to remake the old one, but better, adding features and options I wanted and YouTube never would deliver. Enjoy.

QuestTube is a native headset app: Kotlin, the Meta Spatial SDK, and Media3. The picture goes straight to a compositor surface. You sign in with a TV-style code, then watch on a screen you can resize, curve, and drag. Home, subscriptions, search, Shorts, and the rest of your YouTube sit on that screen. Video files from a media server on your home network play there too.

## Features

### The room

- **Dark room** by default, with a soft pool of light on the floor that follows the picture.
- **Five surroundings:** Dark room, Stars, Desert night, Moonrise, Night clouds. Switch from the top bar or from Settings.
- **A screen you place yourself.** Push the stick to send it farther and smaller, pull to bring it closer. Hold the grip to drag it. Tilt it for lying down.
- **Flat or curved.** Curved is a setting.
- **VR180** fills the view.

### YouTube

- **The left menu:** Home, Shorts, Subscriptions, Channels, Watch later, History, Liked, Playlists.
- **Search**, with sort (Relevance, Popularity), an upload window, and one format at a time: 2D, VR180, 360°, 3D, Live, 4K, HDR.
- **A red bar** on each tile for how far you got, and **Watched** from about 90%. A video starts again where that bar ends.
- **Buy and rent titles stay off every list.** Films that are free with ads stay.
- **Like, dislike, subscribe, save** to Watch later or any playlist. Comments and the channel sit on the left. Up next sits on the right.
- **Highest quality the video offers**, including 4K. Live streams play.
- **Browse while it plays.** Search, History, a channel, and the rest open over the picture. The video keeps going. Home on the top bar is what stops it.
- **More than one account.** Switch with one press. No second sign-in.

### Your own library

- **Network**, at the foot of the left menu, finds DLNA media servers on the LAN (Jellyfin with DLNA on, and others that answer).
- Open a server, walk the folders, and play a video file on the same screen, with the same curve, seek, speed, and sleep timer.
- The folder is Up next, so Next and Previous walk it.
- A file stays on your network. Nothing about it is sent to YouTube.
- If a file cannot play, the screen says why: no picture decoder, no sound decoder (you can play it silent), or the server stopped answering.

Video files only. Subtitles, resume positions for files, music, photos, and DTS or TrueHD are not in this version.

### While you watch

- Menus hide. **B** brings the transport bar and the side panels back. **B** again puts them away. Hold **B** to leave the video.
- Thumbstick left and right seeks 10 seconds. On a Short, left and right are Previous and Next.
- **A** plays and pauses.
- The title sits above the progress bar whenever the bar is up.
- **Mono** on the progress bar mixes a one-sided soundtrack into both ears. That video stays mono the next time you play it.
- A **sleep timer** pauses the video, flashes the sky red, and sounds an alarm.
- Controllers and hands hide after a few seconds at rest, and come back when you move.
- The headset's display rate follows the video.
- Clock and battery show whenever the menus are up.
- The right controller is enough for everything.

## Put it on your Quest

QuestTube is sideloaded. It is built for one Quest 3. The first-run detail for the PC (JDK, Android SDK, the Meta VR CLI) is in [SETUP.md](SETUP.md).

### 1. Turn on developer mode

In the Meta Horizon app on your phone, open the headset and turn on **Developer Mode**.

### 2. Allow the cable

Plug in a data-capable USB-C cable. Put the headset on and accept **Allow USB debugging**. Check **Always allow from this computer**.

`metavr device list` should show the headset. `unauthorized` means the prompt was not accepted. Plain `adb devices` shows the same thing.

### 3. Build

From the repo root, with `JAVA_HOME` on JDK 17:

```bat
gradlew.bat :app:assembleDebug
```

That produces **QuestTube debug** (`com.questtube.debug`), which is the build to try first. It installs with no release key.

For everyday use, build the release app:

```bat
gradlew.bat :app:assembleRelease
```

The release APK is signed with the key in `.questtube` under your home folder: `release.jks`, and `signing.properties` beside it. Neither file is in the repo. Without `signing.properties` the build is `app-release-unsigned.apk` and will not install. **Back both files up.** An update signed with any other key will not install over the app. The only way back is to uninstall, which signs you out.

| Build | Name on the headset | Package | APK |
| --- | --- | --- | --- |
| Everyday | QuestTube | `com.questtube` | `app\build\outputs\apk\release\app-release.apk` |
| Try it, and drive it from the PC | QuestTube debug | `com.questtube.debug` | `app\build\outputs\apk\debug\app-debug.apk` |

The two install side by side and keep separate sign-ins.

### 4. Install and open it

```bat
metavr app install app\build\outputs\apk\debug\app-debug.apk
metavr app launch com.questtube.debug --cold-start
```

Release, once it is signed:

```bat
metavr app install app\build\outputs\apk\release\app-release.apk
```

`adb install -r` on the same APK path does the same job.

Put the headset on. You should be in a dark room with a floor, and a blank screen at about eye height.

### 5. Sign in

The headset shows an address and a code. On your phone or computer, open that address and enter the code. You can also press **Open in the Quest browser instead**.

Saved accounts appear as buttons, so a later launch can skip the code. Account, in the top bar, is where you add another account, switch, or sign out. The same card shows the version, as in **v11**.

### 6. Play something

Open the left menu. Home is your YouTube. Network is the media servers on your LAN: it scans when you open it, and you can add a server by its address. Servers you have used are remembered.

Point, click, and use the stick. Looking around should feel smooth. Sharpness, comfort, and how the glow looks are things only you can judge from the seat.

## Known issues

- **Playback may stop 59 seconds into a video, then pick back up.** This is a known 403 from YouTube's API. It is being worked out.
- **360 video is not supported yet.** It is coming soon.

## For developers

Rules for changing the code are in [AGENTS.md](AGENTS.md). Where the work stands is in [planning/STATUS.md](planning/STATUS.md). What the app was built to do is in [planning/00-requirements.md](planning/00-requirements.md).

| Module | What it is |
| --- | --- |
| `:app` | The Quest app: scene, panels, input, playback. It never builds an InnerTube request. |
| `:youtube` | Pure Kotlin: sign-in, feeds, actions, stream lookup. No Android. |
| `:youtube-cli` | The PC test bench. Each `:youtube` capability has a command. `doctor` runs the read-only ones. Its `dlna` commands drive `:dlna`. |
| `:dlna` | Pure Kotlin: find media servers on the LAN and browse them. No Android. |

```bat
gradlew.bat :youtube:test
gradlew.bat :youtube-cli:run --args="doctor"
```

The debug build has a command receiver so the app can be driven from the PC. Release builds have none. The commands and the log tags are in [SETUP.md](SETUP.md).

Checked against the [Meta Spatial SDK Samples](https://github.com/meta-quest/Meta-Spatial-SDK-Samples) StarterSample on 17 Dec 2026. Spatial SDK stays on 0.15.0.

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
| minSdk / targetSdk | 34 |
| compileSdk | 36 |
