# Architecture

How QuestTube is built. The decisions it rests on are in `02-open-questions.md`, the evidence is in `06-research.md`, and the build order is in `04-roadmap.md`.

## 1. The app in one paragraph

QuestTube is one immersive Android activity on Meta Spatial SDK. Every piece of UI is a Jetpack Compose panel placed around a screen in a dark scene. Video is decoded by Media3 ExoPlayer straight onto a compositor layer, which is what makes 4K and higher worth having. YouTube is reached through QuestTube's own client for YouTube's internal API. That client is a pure Kotlin module with no Android in it, so the agent can run and test it on the PC without the headset.

```mermaid
flowchart LR
  subgraph APP[":app — runs on the Quest"]
    STORE["AppStore<br/>state + navigation"]
    PANELS["Compose panels<br/>screen, left, right, top, transport"]
    SCENE["Scene<br/>void, floor, screen rig, glow"]
    PLAYER["PlaybackController<br/>Media3 ExoPlayer"]
    INPUT["Controller input"]
  end
  subgraph YT[":youtube — pure Kotlin, runs anywhere"]
    AUTH["Sign-in<br/>device code, tokens"]
    DATA["Feeds, search, channel,<br/>details, related, comments"]
    ACT["Like, subscribe, save,<br/>history reporting"]
    STREAMS["Stream resolver chain"]
  end
  CLI[":youtube-cli — PC test bench"]
  INPUT --> STORE
  STORE --> PANELS
  STORE --> SCENE
  STORE --> PLAYER
  STORE --> DATA
  STORE --> ACT
  PLAYER --> STREAMS
  DATA --> AUTH
  ACT --> AUTH
  CLI --> YT
  YT --> NET(("YouTube"))
  PLAYER --> NET
```

## 2. Technology choices

| Area | Choice | Why | Rejected |
| --- | --- | --- | --- |
| Framework | Meta Spatial SDK 0.15.0, Kotlin | The app is mostly 2D UI plus one video surface. Spatial SDK panels are ordinary Android UI, its media panels render video straight to the compositor, and ExoPlayer, Compose and OkHttp all work unmodified. The repo already builds on it. | Unity or Godot: video needs a plugin, UI is rebuilt in engine widgets, and the YouTube client would have to be ported or bridged. Raw OpenXR: all of the panel and input plumbing by hand. |
| UI | Jetpack Compose, view-based panels (`ComposeViewPanelRegistration`), Meta's UI Set for text fields | Lightest panel type. Panels share one state store with the activity. UI Set text fields are built to bring up the system keyboard. | Activity-based panels in separate processes. Kept as the escape hatch if UI work starves the render thread; Meta's Premium Media sample does it that way. |
| Video | Media3 ExoPlayer into `VideoSurfacePanelRegistration` | Direct-to-surface is Meta's recommended path for high-resolution and 360 video. | WebView playback (quality capped by the panel). Readable video panel as the main path (lower performance, and Meta warns of artefacts on 4K panels). |
| YouTube data | Own InnerTube client in `:youtube`, built on OkHttp and kotlinx.serialization | No packaged JVM library for signed-in feeds turned up in research. SmartTube contains the logic and is worth reading. A focused client for about fifteen calls is small. | Embedding YouTube.js in a JavaScript engine: the most complete client, but a second runtime to host. Kept as a reference to read. |
| Second source | NewPipeExtractor as a library | Independently maintained, fixed upstream when YouTube changes, covers streams, comments, related videos, channels and search without an account. Gives a fallback for everything public. | Relying on it alone: it has no sign-in, so no home feed, subscriptions, Watch Later or History. |
| Images | Coil | Standard for Compose. | |
| Settings | Jetpack DataStore | Small key-value needs only. | |
| Secrets | A file encrypted with an Android Keystore key | The refresh token is a credential for the YouTube account. | Plain preferences. |

NewPipeExtractor is GPL-3.0. That is fine for a personal build. It would matter if the app were ever distributed.

## 3. Modules

```
QuestTube/
├── app/            Quest app: activity, scene, panels, input, playback
├── youtube/        Pure Kotlin/JVM: sign-in, InnerTube client, parsers, stream resolvers
├── youtube-cli/    JVM console app that exercises :youtube against the real service, and :dlna
├── dlna/           Pure Kotlin/JVM: find media servers on the local network, browse them (Phase 10)
├── planning/       These files
├── SAMPLES/        Reference images
└── AGENTS.md       Rules for the coding agent, whichever tool runs it
```

Rules that keep this honest:

- `:youtube` imports nothing from Android or Spatial SDK. It exposes suspend functions and plain data classes.
- `:app` never builds an InnerTube request itself. It calls `:youtube` interfaces.
- `:dlna` imports nothing from Android either. `:app` reaches it only through `lan/LanLibrary.kt`, and never builds a DLNA request itself. Section 13.
- `:youtube-cli` has one subcommand per capability (`signin`, `browse`, `home`, `subs`, `history`, `watchlater`, `liked`, `playlists`, `playlist`, `channel`, `search`, `shorts`, `watch`, `comments`, `resolve`, `live`, `like`, `subscribe`, `save`, `report-play`, `doctor`). Each prints a short human-readable result and exits non-zero on failure. This is how the agent proves a capability works before any UI exists, and how a break is diagnosed later.
- The bench knows which account it is signed in to. You name the test account once, in the bench's local config. The write subcommands (`like`, `subscribe`, `save`, and the history test) compare the signed-in account with that name and refuse on a mismatch. `doctor` is read-only. `doctor --writes` adds the write round-trips, under the same guard.

Inside `:app`:

```
com.questtube
├── QuestTubeActivity        features, panel registration, system registration
├── state/                   AppState, intents, reducer, AppStore
├── scene/                   ScreenRig, ScreenLayoutSystem, floor, GlowController
├── input/                   ControllerInputSystem, debug command receiver
├── playback/                PlaybackController, format selection, media source building, mono mix and the list of mono videos
├── lan/                     LanLibrary (media servers and their folders), LanTiles
├── ui/                      one package per panel, shared components and theme
└── data/                    token store, settings store, wiring to :youtube
```

## 4. YouTube access layer

### 4.1 Interfaces

`:app` sees five small interfaces. Everything behind them can change without touching the app.

| Interface | Covers | Requirements |
| --- | --- | --- |
| `YouTubeAuth` | Start device-code sign-in, poll for approval, hand out a fresh access token, sign out | ACC-1 |
| `YouTubeFeeds` | Home, subscriptions, history, Watch Later, liked videos, the playlists you created and saved, a playlist's videos, a channel, search (ordered and filtered by `SearchFilters`, issue #36), search suggestions. All paged. | BRW-1 to BRW-4, EXT-1 |
| `YouTubeWatch` | Video details, related videos, comments. Paged. | PLY-6, PLY-7 |
| `YouTubeActions` | Like, dislike, remove rating, subscribe, unsubscribe, add a video to or remove it from Watch Later or any playlist (by video ID), the playlists that hold a video (`playlist/get_add_to_playlist`), report playback to history | EXT-2 |
| `StreamResolver` | Turn a video ID into something playable: video and audio formats with URLs, or a live manifest, plus duration, projection, stereo layout and storyboards | PLY-1, PLY-9, PLY-10, EXT-3 |

### 4.2 Client profiles

YouTube's internal API answers differently depending on which of its own apps the caller says it is. QuestTube uses three profiles, each defined once in `ClientProfiles.kt` with its name, version, user agent and request context.

| Profile | Signed in | Used for |
| --- | --- | --- |
| TV | Yes, with the device-code token | Everything personal: feeds, search, related videos, actions, history reporting. Also streams for videos that need the account. |
| Android VR | No | Stream URLs. It needs no proof-of-origin token. VR-capable clients are also the ones YouTube gives its VR formats to, which Phase 1 confirms for this one. |
| Web | No | Public data the TV profile returns poorly, if any. Comments are the likely case. |

The values in `ClientProfiles.kt` are copied from current reference source when the file is written and whenever something breaks. They are never written from memory.

Every profile asks YouTube for English (LNG-1). There is no language setting.

### 4.3 Sign-in

1. The app asks Google's device endpoint for a code, using the YouTube TV app's client credentials as YouTube.js and SmartTube do.
2. The screen shows the address and the code in large type. No QR code, since a phone cannot scan the inside of a headset. A second button opens the same address in the Quest browser for anyone without a phone to hand.
3. The app polls until the code is approved, then stores the refresh token encrypted.
4. Access tokens are refreshed on demand. A failed refresh returns the app to the sign-in screen, or to another saved account if there is one.
5. Sign-out revokes the token and deletes the file. Another saved account then takes over; with none, the sign-in screen asks for a code.

**Several accounts (ACC-2, P7-0, added 18 Dec 2026).**
- The account in use stays in the one encrypted token file that `YouTubeAuth` reads, so sign-in and refresh are unchanged.
- Every other signed-in account is shelved in its own encrypted file under `accounts/` (`AccountShelf`), under the same Keystore key.
- **Switching** swaps the files and sends nothing to Google. The app drops the last account's pages and feed cache, then starts again from Home.
- **Settings:** "Add another account" shelves the account in use and asks for a code. The sign-in screen also lists the saved accounts, to go back to one instead.
- **Writes:** the write guard checks the account in use, so switching changes nothing about which account writes may go to.

### 4.4 Where each feature gets its data

| Feature | Primary | Fallback |
| --- | --- | --- |
| Home feed | TV profile, signed in. Shelves are flattened into one grid. | None. If the TV feed proves too different from the normal home page, see risk R5. |
| Subscriptions, History, Watch Later, Liked, Playlists | TV profile, signed in | None |
| Channel page | TV profile, signed in | NewPipeExtractor |
| Search and suggestions | TV profile, signed in | NewPipeExtractor |
| Video details | TV profile `next` response | NewPipeExtractor |
| Related videos | TV profile, signed in, so they are personalised | NewPipeExtractor |
| Comments | TV profile if it returns them | Web profile, then NewPipeExtractor |
| Like, subscribe, save | TV profile, signed in | None |
| History reporting | Tracking URLs from a signed-in TV `player` response | None |
| Streams | Resolver chain below | |

Parsers walk the response as a JSON tree with small helper functions and tolerate missing fields. InnerTube responses are deeply nested and change shape often, so rigid data classes would break on the first surprise. An item that fails to parse is skipped and logged, never fatal.

The home feed keeps videos, playlists and channels. Shorts shelves are left out, and so is anything else: posts, promotions, games. Both are working assumptions in `02-open-questions.md`.

Shorts (issue #25) are their own feed, `YouTubeFeeds.shorts`: a seedless `reel/reel_item_watch` gives the first Short and a sequence token, then `reel/reel_watch_sequence` gives batches of about a dozen with the next token (`ShortsParser`). The entries carry only an ID and a tall thumbnail; a Short's title and channel come with its details when it plays. In the app the Shorts page is a play queue like a playlist: arriving from the left menu starts a fresh run and plays its first Short, the stick skips through the run, and Back shows the run as a grid.

### 4.5 Stream resolver chain

Stream URLs are the part YouTube works hardest to protect and the part most likely to break. Three independent resolvers sit behind `StreamResolver`. The chain tries them in order and remembers which one last worked.

| Order | Resolver | Strength | Weakness |
| --- | --- | --- | --- |
| 1 | **Android VR**, signed out. One request. | No token and, as far as is known, no JavaScript solving. Returns projection and stereo metadata, which Phase 8 needs. | Cannot play made-for-kids videos, or anything that needs the account: age-restricted, members-only, private. |
| 2 | **NewPipeExtractor** | Maintained by others. A version bump is often the whole fix. Believed to include DASH manifest builders for YouTube, to confirm. | Signed out. Not known to expose projection metadata. |
| 3 | **TV, signed in**, plus a JavaScript challenge solver | Covers what the first two cannot. | Needs YouTube's player script solved. Two candidate solvers: NewPipeExtractor's built-in one, or yt-dlp's solver scripts run in an embedded JavaScript engine. |

The order is a default. Phase 1 measures all three against real videos and decision D1 fixes the order. Resolver 3 is built only if D1 says the first version needs it. **D1, 17 Dec 2026:** it is not built. P1-6 found the signed-in TV client's HD formats are SABR-only and only 360p has a URL. The first version chains resolvers 1 and 2, and age-restricted and made-for-kids videos show "Can't play this video here". The history request (4.6) still uses the TV `player` call, which needs the signature timestamp from the TV player script. **D1 order, 17 Dec 2026:** NewPipe runs first and Android VR second. P2-3 found Android VR URLs refused (HTTP 403) past about a minute of media, and signing in with Premium does not help. 4K60 is the target, and you confirmed 8K is not required. Projection metadata comes only from Android VR, which matters only to the optional Phase 8. Settle it there if Phase 8 is ever started.

A signed-out request can also be refused outright with a "sign in to confirm you're not a bot" answer. That is about the network address, not the video, so it takes out resolvers 1 and 2 together. The chain treats it as that resolver being unavailable, moves on, and leaves it alone for a while. It never retries in a loop. One exception, found in P2-2: a fresh install's first request, sent without a visitor ID, is refused, and the refusal hands one out. A refusal of a request sent without a visitor ID does not mark the resolver as blocked, and the visitor ID is kept across launches. That is risk R23, and it is one more thing D1 weighs when deciding whether resolver 3 is built.

If YouTube one day serves only its SABR protocol to every client, none of these works and a SABR client is required. That is risk R2.

### 4.6 History reporting

Videos played in QuestTube should land in the account's watch history and feed its recommendations, as they would from the official app. On play, the app makes a signed-in TV `player` request for the same video, takes the tracking URLs from it, and calls them at start and at intervals. This runs alongside whichever resolver supplied the streams. It is fire-and-forget: a failure is logged and never interrupts playback. P1-9 confirmed it: the playback URL at start and the watch-time URL every 10 s, sent with the TV token, put the video first in history (`TvHistoryReporter`).

### 4.7 Being a well-behaved client

The account is the thing at risk, so the client behaves like one person watching videos.

- One request in flight per feed. No polling. No prefetching of pages the user has not scrolled to.
- Feeds are cached in memory for a few minutes.
- Errors back off. A 4xx is never retried in a loop.
- Development and automated tests run against a secondary Google account, the test account, until the client is stable. The Premium account signs in at the end of Phase 7.
- After that, the agent sends the app no command that writes to the account without asking first.

### 4.8 When YouTube breaks it

It will. `youtube-cli doctor` runs every capability once and prints a pass or fail per line, with the failing resolver or parser named. The first responses, in order of cost:

1. Bump NewPipeExtractor.
2. Refresh `ClientProfiles.kt` from yt-dlp's current client table.
3. Fix the named parser against a freshly captured response.

## 5. Playback pipeline

| Step | Design |
| --- | --- |
| Capability probe | At startup, find the hardware decoders for AV1, VP9 and H.264 in `MediaCodecList` and log their limits. Format selection then asks the decoder about each candidate's exact width, height and frame rate (`areSizeAndRateSupported`). It does not compare against one "largest size". Meta states the limit as 8192×4096, and YouTube's 8K frame is 7680×4320: fewer pixels, but taller. Only the decoder's answer for the exact size is reliable. |
| Format selection | The highest resolution the probe says is decodable, on every video, unless a lower one was picked in the quality menu. At equal resolution prefer AV1, then VP9, then H.264. Above 2160p prefer AV1, and use VP9 there only if Phase 2 shows it plays cleanly. Skip HDR variants in the first version. Best Opus or AAC stereo audio, in English where a video has several audio tracks, otherwise the original. |
| Default quality | The highest resolution available, flat or immersive. There is no cap. The only limit is what the headset decodes cleanly, which decision D3 establishes in Phase 2. The quality picker lowers it for the current video. 8K costs more bandwidth, heat and battery than 4K for little visible gain on a flat screen, so the picker stays one click away. |
| Media source | Separate video and audio streams joined through a generated DASH manifest. Requests are made in ranged chunks the way NewPipe does it, because YouTube has a history of throttling plain downloads. Phase 1 measures this. |
| Live | The HLS or DASH manifest from the player response, through Media3's own HLS and DASH support. Seek works inside the DVR window. |
| Output | The picture is on the readable path (`ReadableVideoSurfacePanelRegistration` since D4), with a quad shape for the flat screen and a cylinder shape when the curved setting is on. It is a compositor layer, and layers are ordered by `zIndex`, not by distance. The video layer is given a `zIndex` behind the UI panels so the transport bar draws in front of it. Whether the controller and its pointer also draw in front is not documented, so Phase 2 checks it (risk R24). **Blend Mode (issue #56):** Settings has a switch and, when it is on, a slider. A compositor layer cannot run a pixel shader, so Blend Mode draws the video as a mesh with the panel shader `questtube_blend`, which fades only the picture's rim. The fade width is written onto the panel material as `emissiveFactor`; the scene-global `userParam0` never reached that material. The video's own alpha is ignored. Spatial SDK 0.15.0 still creates a layer for `PanelRenderMode.Mesh()`, so the app clears `layerConfig` after the settings convert. Off, the sharp layer stays, and the app does not set that layer's material to translucent: the video's own alpha is often empty, and a translucent layer then vanishes. The SDK's readable-video registration never runs `config { }`, so the app builds that panel itself (`scene/ReadableVideoPanel.kt`). Turning the switch rebuilds the video panel and seeks to the current position so the new surface draws; the slider only changes the fade width. Off is the default, and the picture is then as before. |
| Aspect ratio | The video panel takes the video's aspect inside the screen's bounds. A 21:9 film gets a wide panel. There are no black bars, because bars would glow in a void. |
| Seek | `seekBack()` and `seekForward()` with both increments set to 10 000 ms. Steps accumulate while a seek is pending, so three quick flicks move 30 seconds. |
| Frame pacing | Ask for a display rate that matches the video's frame rate with `Scene.requestExactDisplayRate()`. Polish, Phase 7. |
| Speed | ExoPlayer playback parameters. 0.25× to 2×. |
| Sound | Decoded PCM passes through one processor of ours in the player's audio sink (`playback/ChannelMix.kt`). A Mono icon button on the progress bar mixes stereo 16-bit so each ear gets `(L + R) / 2`. The videos that play in mono are a list of keys in `mono-videos.txt` in the app's private files; any other video plays as it is. Anything that is not stereo 16-bit PCM is left untouched. |

## 6. Scene and layout

### 6.1 The scene

- Reference space on the floor. Passthrough off. Near-black ambient light.
- **Environments (Phase 9, 19 Dec 2026).** The default is the dark void: nothing drawn but the floor. A chosen environment adds a sky: a dome 500 m out, from 12° under the horizon to the zenith, drawn with our own shader (`questtube_sky`) from one 4096×2048 picture. It draws behind the video layer, the UI panels and the floor.
  - `scene/EnvironmentCatalog.kt` (pure Kotlin, tested on the PC) lists the environments: id, name, picture, brightness, which way its front faces, where it fades to black above the horizon. It also holds the fade logic (`EnvironmentFader`).
  - `scene/Environment.kt`: `SkyDome` (the mesh, material and the one texture), `EnvironmentController` (the choice, loading a picture off the main thread, the dimming) and `EnvironmentSystem` (once a frame).
  - Switching fades the sky to black (200 ms), swaps the picture, and fades up (240 ms). The screen, panels and video are untouched and playback does not pause. A picture that will not load gives the void.
  - While a video's picture is on the screen the sky eases down to a set level (40% by default, the "Sky while a video plays" setting) and back afterwards.
  - The sky is hidden during VR180. It tilts with the floor (issue #19). It does not turn when the screen is dragged. Its front is straight ahead, which is where Recenter puts the screen.
  - The choice (`environment`) and the dim level (`environment_dim`) are saved in the `settings` preferences. An unknown id is the void.
  - The control is an icon in the top bar, just before the cog (each press moves to the next environment), and an Environment card in Settings.
  - **Stars as points of light.** An environment may also name a star file (`EnvironmentSpec.stars`; only Stars does). Its stars are not in the picture: `StarPoints.kt` (pure Kotlin) turns each into a small square facing the viewer, and the shader `questtube_stars` draws a round point in it, as sharp as the display, where a star in a 4096-wide picture is a blur. `StarField` holds them: meshes of at most 16,000 stars, 480 m out, light added to the sky behind (`BlendMode.ADDITIVE`, drawn after the solid things, no depth written), with the sky's dimming, fade, tilt and turn. The picture keeps what is soft: the band and the faintest dust. *19 Dec 2026: built and tested on the PC, not yet seen on the headset.*
  - **The sleep timer's flash (issue #29).** It is there to wake someone, and is harsh by the owner's word. While the alarm goes off the whole dome is full red or as it was, with nothing in between: lit from the first frame and for the first half of every 500 ms (`AlarmFlash`; `skyParams.z` is 1 or 0, and the shader puts red in the sky's place, so it is the same red in every environment). Two flashes a second, and no faster: more than three a second of a full field, saturated red above all, is the range that can set off a seizure in a photosensitive person, and a unit test holds the period above that. In the dark room, where the dome is otherwise not drawn, the dome shows for as long: red, then black.
  - Pictures live in `app/src/main/assets/environments/`. `tools/environments/` holds the scripts that made them and the list of sources and licences. Test pictures are in the debug build only.
  - What the SDK does that the docs do not say (found in `spikes/P9-environments.md`): no `setStereoMode` on a custom material; mesh vertices are in the app's axes; one texture is kept and refilled, because a destroyed texture's memory is not returned promptly; the shader's values are re-sent every frame.
- A large floor plane, dark and slightly glossy, so it catches light without mirroring.
- A **screen rig**: one parent entity that everything else hangs from. Its state is distance, direction (how far it has been dragged left or right and up or down), and whether the screen is curved. The screen is 3.2 m wide and starts straight ahead, with its centre 1.5 m up and 3.5 m away, as in the existing skeleton.
- A `ScreenLayoutSystem` that positions the surrounding panels from the rig's state whenever it changes. Side panels keep their own physical size and stay glued to the screen's edges, angled about 25° inward like the reference image.

### 6.2 Three looks

Browsing. The screen shows YouTube. The left panel is navigation.

```
                    [ 10:00 am            42% ]
              [ back   search   YouTube   account ]
 ┌───────────┐ ┌────────────────────────────────────┐
 │ Home      │ │ ▢▢▢▢  ▢▢▢▢  ▢▢▢▢  ▢▢▢▢             │
 │ Subscript.│ │ title  title  title  title          │
 │ Watch     │ │                                     │
 │  later    │ │ ▢▢▢▢  ▢▢▢▢  ▢▢▢▢  ▢▢▢▢             │
 │ History   │ │ title  title  title  title          │
 │ Liked     │ │                                     │
 │ Playlists │ │              (scrolls)              │
 └───────────┘ └────────────────────────────────────┘
   left panel                 screen
 ░░░░░░░░░░░░░░░░ floor, soft glow ░░░░░░░░░░░░░░░░░░░
```

Watching. Nothing but the picture and its glow.

```
               ┌────────────────────────────────────┐
               │                                    │
               │               video                │
               │                                    │
               └────────────────────────────────────┘
 ░░░░░░░░░░░░░░░░ floor, glow follows picture ░░░░░░░░
```

Watching, after B. Panels appear beside the screen, never over the picture's sides.

```
                    [ 10:00 am            42% ]
              [ back   search   YouTube   account ]
 ┌───────────┐ ┌────────────────────────────────────┐ ┌───────────┐
 │ Title     │ │                                    │ │ Up next   │
 │ like save │ │               video                │ │ ▢ title   │
 │ Channel > │ │                                    │ │ ▢ title   │
 │ Subscribe │ │                                    │ │ ▢ title   │
 │ details   │ │  prev  -10  play/pause  +10  next  │ │ ▢ title   │
 │ Comments  │ │  12:34 ━━━━━━━●──────────── 45:00  │ │ (scrolls) │
 └───────────┘ └────────────────────────────────────┘ └───────────┘
   left panel       screen, transport in front          right panel
```

The transport bar floats just in front of the screen's lower edge, as in both reference images. If you would rather it sat fully below the screen, that is a one-line layout change.

### 6.3 Panels

Six panel entities, plus one small hidden one if the glow takes option G1 (section 9). Fewer panels means less work per frame.

| Entity | Type | Visible | Shows |
| --- | --- | --- | --- |
| Screen UI | Compose | Browsing; watching, over the picture, while a page (issue #47) or the sleep timer's dialog is open | Feed grids, channel pages, playlists, search results, sign-in, settings, the sleep timer's dialog |
| Screen video | Video surface | Watching | The picture |
| Left | Compose | Browsing; watching with menus; watching with a page over the video | Navigation when browsing and with a page over the video. Video details, actions and comments when watching. |
| Right | Compose | Watching with menus and no page over the video | Suggested videos, autoplay toggle |
| Top | Compose | Browsing; watching with menus; watching while a page or the sleep timer's dialog is open, and while the alarm goes off | Clock and battery (STA-1), and under the clock the time left on a running sleep timer. Back, "Back to video" (only while a page is over a video, issue #47), search, home, sleep timer, environment, settings, account. |
| Transport | Compose | Watching with menus; alone while paused and for 1.5 s after a seek | The video's title on one line (the owner, 21 Dec 2026: the bar alone should say what is playing), under it the seek bar, a play/pause button (issue #12, 18 Dec 2026), elapsed and total time, and a Settings button. The other transport buttons stay gone: the owner dropped them on 17 Dec 2026 as redundant with the controller. The panel is transparent and 1.64 m tall (1.24 m until issue #12, which was too short for a four-row quality menu; 1.52 m until the title's line was added). The bar is its bottom 0.464 m, and the settings menu (quality, speed, screen, floor) opens in the space above, inside the same panel. |

Screen UI and Screen video occupy the same place. They show together only when something is drawn over the playing video: any page (Settings and Account since issues #30 and #43, every other page since issue #47) or the sleep timer's dialog (issue #29). Settings and Account are then see-through round their cards, with a black scrim; any other page paints no background of its own (`LocalPageBackground`) and lies on a darker scrim (`Qt.BROWSE_OVER_VIDEO_DIM`, 80% to the eye, since a grid's titles sit straight on it). The video plays on behind. With a page over the video the panels are those of browsing: the left menu and the top bar, no Up next. The transport panel is hidden meanwhile: it floats in front of the screen and is far taller than its bar, so it would take the pointer from the page. What was drawn stays drawn for the 200 ms the page takes to fade out.

**The pointer where two panels share a place.** The layers' order decides which panel is drawn in front, not which one the pointer hits. At the same depth the pointer had no reason to take the page and not the video behind it, which takes no input: with Settings over a video the owner found the stick moving the screen (no list under the pointer) and the Screen tilt buttons taking two presses (20 Dec 2026). So the video sits one centimetre behind the page (`ScreenLayout.VIDEO_BEHIND`), flat and curved alike: too little to see, and the pointer takes the nearer panel, as it always has with the transport bar 4 cm in front. **Do not use `IsdkSystem.setPanelCollisionPriority` for this.** The 0.15.0 reference offers it for exactly this case ("Higher priority values will win collision resolution when panels overlap at the same depth"), but called for the rig's panels it aborted the app inside `libMetaSpatialSDKIsdk.so` (SIGABRT, no message) on its second call, a second after launch (20 Dec 2026).

A scrim over the video needs a stronger alpha than one over a page. The headset blends a panel's layer over the video's in linear light: black at 60% left 65% of the picture's level, not 40% (measured 20 Dec 2026). `Qt.overVideoAlpha(dim)` gives the alpha that looks like `dim`; with it the same frame measured 40%.

The side panels are 1.125 m wide and 1.8 m tall (0.9 m wide until issue #12). They use the SDK's transparent panel theme and draw their own card with rounded corners, as the top and transport panels draw their own buttons.

Menus such as quality and speed are drawn inside the panel that opens them, as ordinary Compose content. They do not use Compose's `Popup` or `Dialog`. Those open a window of their own, and whether a window opened from a panel shows up in the scene is unverified.

Clock comes from the system time. Battery comes from Android's `BatteryManager`. Neither needs a permission.

### 6.4 Resizing and moving the screen

**Resizing** works the way you would move a television: nearer is bigger.

- Pull the thumbstick back and the screen comes toward you, so it looks larger.
- Push it forward and the screen moves away, so it looks smaller.
- It moves smoothly for as long as the stick is held, between a nearest and a farthest limit tuned in the headset.
- The speed is fixed and eases in over the first moments of a hold. The SDK documents the thumbstick only as digital directions, so the speed cannot follow how far the stick is pushed.

**Moving** is a grab with the grip trigger.

- Point at the screen, hold grip, and move the controller. The screen follows left, right, up and down.
- It keeps its distance and turns to keep facing you, so it travels over a sphere centred on your head. The centre is where your head is as the drag starts (`scene.getViewerPose()`, issue #32): the screen stays where it is, turns to face that point, and the drag goes on round it. Until issue #32 the centre was a fixed point 1.5 m up at the room's origin, above the head of anyone lying down, so the screen faced over them. The screen can go up to 80° overhead and 30° below.
- Release grip and it stays where it is.
- While the screen is grabbed, the thumbstick's forward and back axis always moves it closer or farther.
- A grab starts only once the controller has moved past a small dead zone, so a finger resting on the grip does not nudge the screen.
- The index trigger is never part of a grab. It stays free for selecting.

The side panels, top bar and transport controls travel with the screen in both cases. Where the screen was left is saved between sessions (with the centre it faces), and settings has a reset that puts it back at its first place in the room, facing your head where it is then.

**Screen tilt** (issue #32) is a setting on the Screen card: the screen's face turned up or down from facing you, 2° a press, up to 30° either way. It turns the rig about its own level axis and moves nothing. The grab's hit test uses the tilted plane.

**The pointer reaches 12 m** (issue #31). The app's input is the SDK's Interaction SDK system (`VRFeature`'s default), whose scene pointer distance is 5 m unless set (`IsdkSystem.setScenePointerDistance`; the simple `InputSystem` has the same default as `maxPointerDistance`). The screen goes out to 8 m, and past about 5 m nothing on any panel could be pointed at. `ScreenLayoutTest` holds the reach a metre past the farthest corner of any panel at the farthest distance.

Internally both are changes to the rig's transform: distance from the stick, direction from the grab. The grab is handled by QuestTube's own input system on the rig as a whole, not by a grab component on each panel, so everything hanging from the rig comes along. No panel is rebuilt, so the video keeps playing and Compose state survives. There is no corner handle and there are no size presets.

Lists want the same thumbstick axis for scrolling. How the two share it is decision D6, and the controls table below shows the default.

### 6.5 Curved screen

A setting, off by default. When it is on, the Screen UI panel and the Screen video panel use the SDK's cylinder shape in place of a quad. `CylinderShapeOptions` takes a radius, an arc width and a height, and is declared as a shape for both UI panels and media panels.

- The radius starts near the default viewing distance and is tuned in the headset.
- The docs do not say whether a panel's shape can change after it is created. Assume it cannot. Toggling the setting rebuilds the two screen panels. On the flat screen the video panel is not rebuilt per video: P2-5 found that a non-uniform `Scale` on the video panel entity reshapes the compositor layer, so the quad takes each video's aspect when its size is known (`VideoFit`), and the surface is kept. Page state and playback position are kept across a rebuild.
- **The curved video panel is built for each video's shape** (found 18 Dec 2026: a Short or a 4:3 video on the curved screen showed as a wide, squashed picture with a black sliver beside it). A cylinder layer ignores the entity's `Scale`, and `PanelDimensions` set after creation did nothing to it either. The surface is always 16:9, so a narrower video is stretched across it; the quad's scale squashes it back, and so must the cylinder's own width and height. `ScreenRig.fitVideo` therefore builds the curved video panel with `CylinderShapeOptions(width = 3.2 m x fit.x, height = 1.8 m x fit.y)` and builds it again only when a video's shape differs from the last. Two rules keep that safe: the player takes the shape from the chosen stream *before* its decoder starts (`PlaybackController.onChosenSize`), and it lets go of the surface before any video panel is destroyed (`detachSurface`, called by `ScreenRig.beforeVideoRebuild`). Destroying the panel under a running decoder abandons its buffers and fails the playback ("This video can't play here"). The floor's system asks for the panels' textures each frame and forgets one when its panel is replaced; held across a rebuild, the dead texture crashed the shader's `setTexture`.
- Moving the screen closer or farther leaves the shape alone, so the curve is exact at one distance and close enough at the others.
- Side panels stay flat. When curved, they hinge on the curved screen's edges, which have come toward the viewer, and turn by the arc's angle as well as their own 25°.
- P3-8 found that the cylinder works on the video panel. A cylinder panel's entity is the cylinder's axis, and the arc is one radius in front of it. So when curved, the two screen panels' entities sit one radius toward the viewer (`ScreenLayout.CURVE_ENTITY_Z`), and the arc's centre lands where the flat screen was.
- P3-8 also found that UI layers default to `zIndex` 0, the same as the video's old value. With the tie, the flat video happened to sort behind the transport bar, but the cylinder sorted in front of it. The video layer now uses `zIndex` -1. It still shows (no hole punch needed), and every UI panel draws in front of it. When curved, the transport bar also comes forward by the curve's depth at its ends, so its pointer hits are not behind the screen.

## 7. Controls

Everything works from the right controller alone. On Quest controllers A and B are on the right. X and Y are on the left and are not used.

| Right controller | Browsing | Watching, menus hidden | Watching, menus visible |
| --- | --- | --- | --- |
| Point + trigger | Select. Drag to scroll a list. | Show the progress bar, and the top nav if that setting is on. Pressed again away from the bars, hide them. | Select. Drag to scroll a list. |
| Thumbstick left / right | Nothing | Back / forward 10 s. On a Short: Previous / Next | Back / forward 10 s. On a Short: Previous / Next |
| Thumbstick forward / back | On a list: scroll it. Elsewhere: screen farther / closer. | Screen farther / closer. With Settings over the video: scroll Settings. | On a list: scroll it. Elsewhere: screen farther / closer. |
| Hold grip on the screen, move the controller | Drag the screen left, right, up, down | Drag the screen left, right, up, down | Drag the screen left, right, up, down |
| Thumbstick forward / back while grabbing | Screen farther / closer | Screen farther / closer | Screen farther / closer |
| A | Select | Play / pause | Play / pause |
| B | Back | Show menus | Hide menus |
| B, with pages over the video (issue #47) | — | Back one page; from the first, the video again | Back one page; from the first, the video again |
| Hold B | Nothing | Stop, return to browsing | Stop, return to browsing (to the page on show, if one was over the video) |

**Issue #60:** the progress bar and top nav opened with the trigger, while the menus are hidden, hide again after 8 seconds with no click and no hover on those bars. A hover or a click restarts the wait. Pause still shows the bar on its own. B-opened menus stay until B hides them.

A Short is any video taller than wide. On one, a push of the stick left or right skips instead of scrubbing, because Shorts are watched by skipping. One skip per push: holding the stick does not repeat it. Next goes to the playlist's next video, else the first related one, as the end of a video does. Previous goes back to the Short just before (the app keeps the trail of what was watched in one stay), else the playlist's previous, else restarts the video. After a Previous, Next comes forward along the trail before asking for anything new. The decision lives in `onSkip` in `QuestTubeActivity`; the trail is `WatchTrail`; the debug command `skip 1` or `skip -1` takes the same decision without a controller.

Two rows are defaults for open decisions. How scrolling and moving the screen share the forward and back axis is D6. Leaving a video is D7: since issue #47 (owner, 23 Dec 2026) only holding B and the top bar's Home stop it. The top bar's Back, Search, the left menu and a channel link open their page over the video, which plays on (section 8).

**With a page over the video** (issue #47) the controller acts as in browsing: the trigger clicks, the stick scrolls the list under the pointer or else moves the screen, and the stick's sideways push neither seeks nor skips. A still plays and pauses the video behind the page.

A sideways flick is one 10-second step. Held, it repeats four times a second after half a second. The left controller's thumbstick does the same things as the right, but nothing ever needs it.

The stick arrives as four digital direction bits (`ButtonThumbRU`, `RD`, `RL`, `RR`), and a diagonal push can set two at once. A push therefore belongs to one axis: the first direction to register owns the stick until it returns to centre. A seek flick cannot move the screen, and a pull toward you cannot seek.

Grip is `ButtonSqueezeR` and the index trigger is `ButtonTriggerR`. B acts on release, so holding it to leave a video does not flash the menus first. On the first page of the back stack B does nothing. With pages open over a video, B and Back step back one page, and from the first return to the video (issue #47); with the sleep timer's dialog, or a tile's "Save to…" or "Hide" dialog, open, Back closes the dialog first.

**P3-7 found** that the SDK does scroll a panel under the pointer by itself: in 0.15.0 `PanelInputListener` feeds the thumbstick bits through `PanelScrollState` and injects scroll events, scaled by `Scene.setPanelControllerScrollFactor`. The app sets that factor to 0 and routes the stick itself: lists mark themselves (`Modifier.stickScrollable`), and while the pointer is on one the forward/back axis scrolls it; anywhere else it moves the screen. One exception: with Settings open over a video the axis scrolls Settings wherever the pointer is, and never moves the screen, which would resize the picture behind the page (`ListFocus.always`; the owner's word, 20 Dec 2026). A grab still moves the screen. Trigger-drag scrolling is Compose's own touch drag and is unaffected.

Locomotion stays unregistered so the sticks are never claimed by the SDK.

A debug-only command receiver accepts the same intents over `adb` (`play <id>`, `seek +10`, `menus`, `goto subscriptions`, `back`, `drag`, and `doctor` for the YouTube layer's read-only checks). It lets the agent drive the app for screenshots with the headset on a desk, and it goes through the same reducer as real input.

## 8. App state

One store holds the whole app state. Panels render it. Input and the network send intents to it. A pure reducer turns state plus intent into new state, which makes the logic testable on the PC with no headset.

```mermaid
stateDiagram-v2
  [*] --> SignedOut
  SignedOut --> Browsing: code approved
  Browsing --> Browsing: navigate / back
  Browsing --> Watching: select video
  Watching --> Watching: select suggested video
  Watching --> Browsing: hold B, or the top bar's Home
  Browsing --> SignedOut: sign out / token rejected
  state Watching {
    [*] --> MenusHidden
    MenusHidden --> MenusVisible: B
    MenusVisible --> MenusHidden: B
    MenusHidden --> PagesOver: Back, a page, a channel
    MenusVisible --> PagesOver: Back, a page, a channel
    PagesOver --> PagesOver: a page, or B
    PagesOver --> MenusHidden: B from the first page, or Back to video
  }
```

- `Browsing` holds a back stack of pages: Home, Subscriptions, Watch Later, History, Liked, Playlists, a playlist, a channel, search results, settings.
- `Watching` holds one of two kinds of thing: a YouTube video (its id), or a file from a media server (`lan: LanVideo`, under a made-up `lan:` key in the id's place; section 13). It cannot hold a file key without its file, nor a file under a YouTube id. It also holds playback position, menu visibility, whether the picture is flat or immersive, and the pages open over the video (`over`, a back stack of its own; `overlay` is the one on show). **Issue #47 (owner, 23 Dec 2026): every page opens over the video, which plays on; only the top bar's Home and holding B stop it.** The top bar's Back opens the stack the video was started from over it; Search, the left menu and a channel link push their page. B and Back step back through the pages, and from the first one return to the video; the top bar's "Back to video" (`Intent.ReturnToVideo`) closes them all at once. The cog and the account button keep their rules (issues #30, #43): the same button closes its page again, and either swaps one for the other. A tile picked on a page (`SelectVideo` or `SelectLan` with `fromPage = true`) plays and makes that page the way back (`Reducer.wayBack`); Up next, autoplay and skips keep the pages, and the next video plays behind them. The activity reads the page on show through one helper, `pageOnShow`, in both states.
- **The sleep timer** (issue #29) is not in the store: it belongs to no page and outlives them all. `state/SleepTimer.kt` is its rules, pure and tested: off, counting down, or going off. The activity holds it, looks at it four times a second, and at zero pauses the video, starts the sky's flash and the alarm (`playback/SleepAlarm.kt`: a made tone, played as an alarm, rising over 12 s), and brings the top bar up. The alarm stops only at the timer's icon, which starts the same length again and resumes a video the alarm paused. A timer that runs out with the headset off turns itself off without an alarm. The length last used is saved; the timer itself does not outlive the app. Signing out cancels it.
- **A search page holds its words and its filters** (issue #36): `Page.Search(query, filters)`. A new search is a new page on the stack. A filter change is not: `Intent.Refine` replaces the search page on show, so Back leaves the search and does not step through every filter tried. Each combination of words and filters has its own pager, so switching a filter back finds its list as it was and asks YouTube nothing. The filters last chosen start the next search, until the app closes. `:youtube` builds the request (`SearchFilters.params`); the one filter YouTube does not have, 2D, is applied there to each page by the tiles' badges, so `:app` only names the choice.
- **Enter in the search bar** (issue #35) is the app's to catch, in `ui/SearchPage.kt`, because the UI Set's bar asks the keyboard for nothing (`06-research.md`). Three ways in, one way out (`enter()`): the keyboard's action, through `SubmitOnEnter`, which also tells the keyboard the field is a one-line search field; a line break typed into the text; and the Enter key, taken whole at the bar and acted on at its release. Acting on the press let the release land on the next control once the bar gave up the focus.
- **Watched marks** (issue #37, BRW-5). YouTube sends each tile's watch percentage with the tile (`VideoItem.watchedPercent`, `06-research.md`), so the mark costs no request. A list on screen was loaded before the video you just left was played, so the activity also keeps the percent of each video left in this run of the app (`watchedHere`, by video ID, noted from the player as the video is left, dropped with the account's pages). `state/WatchProgress.kt` holds the rules, pure and tested: a tile shows the larger of the two, under five seconds is a glance and leaves no mark, live streams leave none, and from 90% the tile also says "Watched". `WatchedMark` in `ui/FeedGrid.kt` draws it on grid tiles and on Up next's rows.
- Leaving `Watching` keeps the browsing stack, so Back returns to the page and scroll position you left.
- Scroll positions are not in the store. Each page's pager, and its Compose grid state (item and offset), are kept by the activity, keyed by page, while signed in, and dropped on sign-out. The stack names pages; the grid state remembers where each one was (P4-6). Two entries for the same page share one position.

## 9. Floor glow

The decision was a soft glow, like a television in a dark room: the floor in front of the screen catches the picture's light and a faint, blurred reflection of it. **Changed 18 Dec 2026 (D4, your call after P6-2):** the point light is replaced by a floor shader.

**Mechanism.** The floor is drawn with our own shader, adapted from the hero lighting shader in Meta's Premium Media sample (MIT licence, notice kept in the shader files):

- The screen is treated as a rectangle of light. Each point of the floor is lit from the nearest point of that rectangle, falling off with distance, so the glow is broad and shaped like the screen, not a spot.
- The colour comes from the picture blurred down to a few pixels (high mip levels), so the floor's tint varies from left to right with the picture.
- A faint reflection of the picture, blurred and fading with distance from the screen and toward its edges. Only while a video plays: the page scrolling in the reflection made you feel sick (issue #9, 18 Dec 2026), so while browsing the floor shows the light pool alone.
- The floor goes while the screen's lowest edge is below it (issue #10): drawn over the video's layer, it would cut the picture off. It comes back once the edge is 5 cm above it.
- Under it all, the floor's own dark base colour.

A small system (`GlowFloorSystem`) feeds the shader the screen's position, right and up vectors and size every time the screen moves, the viewer's head position every frame, and the picture's texture once it exists. The shader is compiled at build time by the Spatial Gradle plugin, which uses `glslc` from the Android NDK.

Things that were found the hard way (P6-3, 18 Dec 2026):

- The screen's position is the rig's pose. A curved panel's own entity sits at the curve's centre, about 3.5 m nearer the viewer.
- The shader builds its screen-relative space in the floor mesh's own coordinates. Those run opposite to the app's world along Z, so the app flips Z before it sends positions and directions.
- The viewer's position comes from the app (`Scene.getViewerPose`). The renderer adds only each eye's small offset.

**Floor height and tilt (issue #19, for watching lying down).** Settings → Floor moves the floor up or down (0.1 m steps, ±2 m) and tilts it (5° steps, ±60°) about a level line under the screen, square to the line from the viewer to the screen; positive tilt raises the far side. The floor entity is moved and turned (`scene/FloorFrame.kt`, pure and tested), and the screen and viewer are taken into the floor's own axes before the Z flip, so the glow stays put under the screen (seen on the headset with `floor-debug on`, 19 Dec 2026). The issue #10 check measures from the moved floor. Saved as `floor_height` and `floor_tilt`.

The floor is 60 m across and fades to black between 6 and 16 m from the viewer, so its edges never show. The light pool and the reflection have separate levels, set with two sliders in the player settings menu so the change shows as you drag. 0 on both leaves the plain dark floor.

**The picture source is G2:** the main picture on the readable path (`ReadableVideoSurfacePanelRegistration` with mips), so the shader can sample it. P6-2 measured no dropped frames up to 2160p60 and you saw no artefacts. G1 cannot run on Horizon OS, which has no software video decoders for YouTube's codecs (`spikes/P6-glow.md`).

While browsing, the glow reads the Screen UI panel if its texture is readable (P6-4); otherwise the floor shows only its base colour.

The floor and glow are hidden in immersive 360 and VR180 playback.

**With a sky (Phase 9).** The floor and its shader are unchanged. Every sky fades to black toward the horizon, so the floor's own fade to black meets it without a line. The sky takes the floor's tilt, so the horizon stays on the floor's edge.

## 10. VR180 and 360

Nice to have, last phase.

| Kind | Approach | Confidence |
| --- | --- | --- |
| VR180 | **Built (P8-3).** `Equirect180ShapeOptions` with `StereoMode.LeftRight`, its own direct-to-surface panel (`ImmersiveVideo`) built at the head when the video starts. Its layer is at `zIndex` 1 and the UI panels' layers at 2, so it sits above the eye buffer and below the menus. The screen, floor and glow hide. YouTube's 16:9 VR180 formats draw correctly on it; no mesh parsing needed. | Seen on the headset; stereo awaits your check (D5) |
| 360 | **Flat on the screen, your choice for the MVP (18 Dec 2026).** YouTube's 16:9 360 formats are cubemaps labelled `EQUIRECTANGULAR`, which the SDK's 360 shape draws wrongly (`planning/spikes/P8-vr180.md`). A correct 360 needs our own mesh and a cubemap shader in the scene. | Deferred |

The projection comes from the signed-in TV `player` answer, fetched once before playback (P8-1); NewPipe gives none. The SDK's equirect shapes have no hole mesh, so as underlays (negative `zIndex`) the eye buffer hides them.

## 11. Storage, security, privacy

- The refresh tokens (the account in use and any saved ones) are stored encrypted on the headset and never logged.
- The PC test bench keeps its token outside the repo, in `.questtube/` under the user's home folder. The same folder holds the name of the test account.
- Captured API responses contain account data: your feed, your history. They live in `captures/` at the repo root, which is git-ignored. Only hand-trimmed, anonymised fixtures are committed, and a unit test fails if a fixture holds anything shaped like a token or an email address. This matters because the repo has a GitHub remote.
- To cut off the app's access at any time: Google Account, security, third-party connections, remove the YouTube TV entry.
- **Plain http** is allowed, because a media server on the home network has nothing else (D17). `res/xml/network_security_config.xml` keeps YouTube's and Google's hosts https-only; Android's rule cannot name an address range, so the allowance is by default and the refusals by name. A new YouTube or Google host must be added there (R40).
- **A media server's listing is the owner's library.** The app keeps it in memory only, remembers servers by name and address (not what they hold), sends nothing about it anywhere, and logs a folder or file by a made-up key, never by title, path or address.
- The native player requests video and audio streams only. Ads are not part of those streams, which matches what a Premium account sees anyway. Nothing in the app blocks or strips anything.

## 12. How the agent verifies its own work

| Layer | How it is checked without a person |
| --- | --- |
| `:youtube` | Unit tests on parsers against fixtures. The CLI against the live service. |
| State logic | Reducer unit tests on the JVM. |
| App builds | `gradlew :app:assembleDebug`. |
| App on the headset | Deploy and launch with Meta VR CLI, drive it with debug commands, capture screenshots, read logcat. The CLI works through its MCP server or as plain commands, and `adb` covers the same jobs, so no step depends on one coding tool. The headset can sit on a desk with its proximity sensor overridden from Meta Quest Developer Hub. |
| YouTube layer on the headset | A `doctor` debug command runs the bench's read-only checks inside the app. The PC and the headset differ in network stack and runtime, so passing on one does not prove the other (risk R25). |
| Playback | A log line per session: decoder name, video size, frames rendered and dropped. P2-1 (17 Dec 2026) found that a Meta Cam screenshot does include the direct-to-surface video layer, so screenshots can show the picture. The log line is the evidence for decoder and frame counts. |

What only a person can judge goes on the per-phase headset checklist in the roadmap: sharpness, smoothness, comfort, whether the controls feel right, whether the glow looks good.

The agent looks up Spatial SDK, Media3 and InnerTube details from live sources every time. Meta's CLI searches the current developer docs. The reference clients' source shows current InnerTube behaviour. Training data is out of date for all three.

## 13. Local network media (DLNA)

Added in Phase 10 (21 Dec 2026). The proposal, the reasons and what was rejected are in `08-dlna.md`.

- **`:dlna`** is the client: `DlnaClient.discover()` (one search: three small messages, 3 s of listening, then silence), `findAt(host)`, `describe(location)`, `browse(server, folderId, start, count)`. Pure Kotlin, OkHttp and the JDK's XML parser. It logs counts, never titles.
- **`lan/LanLibrary.kt`** is the app's side. It holds the servers found and remembered (`LanServers`, a `StateFlow` the Network page draws), scans once when the page first opens and when asked, holds the multicast lock only for the length of a scan, and remembers up to 20 servers by id, name and address in the app's preferences. It gives each folder and file a key (`LanKeys.of`: `lan:` and 16 hex digits of a SHA-1 of the server's id and the entry's id) and remembers what each key is while the app runs.
- **Folders are feed pages.** `LanLibrary.page(folder, continuation)` returns a `FeedPage`: a folder as a `PlaylistItem`, a file as a `VideoItem`, both under their keys; the continuation is the next start index, pages of 50. So the grid, `FeedPager`, the scroll memory, `PlayQueue`, Up next, autoplay, the skip trail and the watched marks are the same code as for YouTube. The thumbnail buttons are off on these pages, and a tile without a picture shows a folder or a film icon.
- **A file is not a video id.** Selecting a file's tile sends `Intent.SelectLan(video)`, never `SelectVideo`; the reducer ignores `SelectVideo` with a file key. `onTransition` starts a file with `startLan`, which asks YouTube nothing; `startVideo`, the details load, history tracking and the engagement buttons each refuse a file key. The count of requests to YouTube (debug `requests`) shows it on the headset.
- **Playing.** `PlaybackController.playFile`: a progressive source over plain http with Android's own user agent, 4 s to connect and one retry inside the player. When the server gave no picture size, the player starts with its surface held back, `onTracksChanged` reads the size (`FileTracks.shownSize`: pixels squared, turned if the file says so), the screen takes the shape, and then the surface is attached, so the curved screen is not rebuilt under a running decoder (R42). When the container states no frame rate, `FrameRateMeter` measures it from the first frames, for the display rate.
- **What a file holds** is read before anything is decoded (`FileTracks`): the left panel shows it (`ui/LanDetailsPanel.kt`), and a picture or sound with no decoder is known at once. Picture: the file stops with the reason. Sound only: it stops once and offers to play silent. A server that stops answering goes through the same 2, 5 and 10 s tries as a lost connection on YouTube, then "The media server isn't answering."
- **Not built:** subtitles, resume positions, music and photos, a decoder for DTS or TrueHD (D15), a Jellyfin-API source (D16), the Network page without a YouTube sign-in.
