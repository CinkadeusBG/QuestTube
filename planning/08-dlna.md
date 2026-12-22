# Local network media (DLNA): proposal, and what the spike found

**Status:** the owner approved the first step on 21 Dec 2026 ("branch off of main and implement this plan"): this proposal and the spike P10-0. Both are done. The spike's report is `spikes/P10-dlna.md`. **The feature (section 6, step 2) was approved the same day ("Logged in. D14-17 Go with your best decision. No need for DTS/TrueHD at this time nor a JellyfinAPI, just browsing sources and playing files from them.") and is built: roadmap P10-1 to P10-7, version 6, evidence in `STATUS.md`.** Sections 5.2 and 7 below describe it as built.

**The request (20 Dec 2026):** "Explore the possibility of adding DLNA to this app. Is it possible to have it scan for network sources and connect to them, playing media from remote servers on the LAN?" The owner's answers that day: the server is Jellyfin or Emby, video only, and a proposal plus a spike first.

## 1. Summary

**Yes, it is possible, and the spike did it.** On 21 Dec 2026 the headset found two media servers on the home network by itself, listed their folders, and played six files with working seeks, five of them the owner's own, up to 10 GB and up to 8K.

| Piece | What it is | State |
| --- | --- | --- |
| Find servers | SSDP: one UDP message to a multicast address; servers answer with the address of a description | Built and tested (`:dlna`) |
| Browse | UPnP ContentDirectory: an HTTP request that returns folders and files as XML | Built and tested (`:dlna`) |
| Play | An ordinary http address, read by the player the app already has | Works in the debug build, by debug command |
| Pages, state, panels | A "Network" entry, a server list, folder pages, a LAN file as something that can be watched | **Not built.** This is step 2. |

**What needs your attention before step 2:**

1. **Your Jellyfin server has no DLNA plugin loaded**, so there is nothing on it to browse yet (section 4). Installing it is yours.
2. **DTS and TrueHD sound cannot be decoded by the headset.** Films that carry only those play silent unless the server converts them or we bundle a decoder (D15).
3. **Subtitles are not in the first version.** The app draws no captions today.

## 2. What DLNA is, in this app's terms

DLNA is UPnP AV: three small protocols, all plain text over the home network, none with a login.

- **Discovery (SSDP).** The headset sends a short "who is a media server?" message. Each server answers with the address of an XML file describing itself.
- **Browsing (ContentDirectory).** The headset asks a server "what is in folder X, entries 0 to 49?". The answer lists folders and files. Each file comes with one or more plain http addresses, and, if the server bothers, its size, length, resolution and a thumbnail.
- **Playing.** The headset fetches the file from that address like any download, asking for byte ranges to seek.

There is no account, no history, no watched state and no resume position in the protocol. A server may offer a converted (transcoded) copy beside the file itself.

## 3. What already works for a LAN file

Everything that hangs off the player and the screen, unchanged: the flat and curved screen, grab and resize, 10-second seek steps, the seek bar, speed, the sleep timer, floor glow, environments, fitting the picture's shape. Display-rate matching works once a file plays in the app's `Watching` state (the spike plays outside it).

Media3 reads MP4, MKV, WebM, MPEG-TS, MPEG-PS and FLV from a plain address. The headset decodes H.264, HEVC, AV1 and VP9 in hardware up to 8K, and AAC, MP3, Opus, Vorbis, FLAC and Dolby Digital, Digital Plus and Atmos sound.

## 4. What does not work, or costs something

| # | Limit | Detail | What to do |
| --- | --- | --- | --- |
| 1 | **Jellyfin's DLNA is a plugin since 10.9, and yours is not loaded** | 192.168.1.10 is Jellyfin 10.11.11 in a container. It does not answer the search, and every `/Dlna/…` address returns 404. | Yours: dashboard → plugin catalogue → DLNA → install → restart the server. For other devices to find it, Jellyfin's docs ask for host networking on the container and UDP 1900 open. On bridge networking, "add by address" should still reach it (built, not yet seen working). |
| 2 | **No decoder for DTS, DTS-HD, TrueHD, AC-4** | From the headset's own decoder list. | Let Jellyfin convert the sound, or bundle an FFmpeg audio decoder (D15). |
| 3 | **No decoder for MPEG-2 or VC-1 video; Xvid and DivX in software only** | DVD rips and some old Blu-ray rips. | "This file can't play here", or the server's converted copy. |
| 4 | **Plain http** | DLNA has no https. Android refuses plain http unless the app allows it. | A network rule: plain http allowed, YouTube's and Google's hosts kept https-only. Checked in the debug build. It cannot be limited to local addresses; Android's rule file has no such choice. |
| 5 | **Servers that say little** | Skybox AirScreen gives no thumbnail, length or resolution. | Tiles that look right without a picture. The length comes from the player. The shape is read before the picture starts (R42). |
| 6 | **The app's state is YouTube-shaped** | `Watching(videoId)` starts the stream lookup, details, comments, history reporting and the 403 recovery. | A LAN file is its own kind of thing to watch, and skips all of that. Nothing about it goes to YouTube. |
| 7 | **No subtitles** | The picture goes straight to the compositor; nothing draws text over it today. | Later step. Captions are already in the backlog. |
| 8 | **HDR** | The architecture skips HDR. A 4K HDR10 film may look washed out. Not tested: none of the files tried is HDR. | Your eyes, on a file of yours. |
| 9 | **No resume, no watched marks** | The protocol has none. | A later step could remember positions on the headset. |
| 10 | **8K** | The one 8K AV1 file dropped 3.75% of its frames. | Not pursued; 8K is not required (D3). |

## 5. Design

### 5.1 The module (built)

`:dlna`, pure Kotlin/JVM like `:youtube`: no Android, tested on the PC, driven from the bench. Its only dependency is OkHttp. XML is read with the JDK's own parser, which Android has too, with DTDs and outside entities refused.

- `DlnaClient.discover()`: the search. Three sends, 3 s, then silence. No polling, no listening in the background.
- `DlnaClient.findAt(host)`: one machine by its address, for networks where the search finds nothing.
- `DlnaClient.browse(server, folderId, start, count)`: one page of a folder: folders and videos. Music and photos are left out and counted.
- `DlnaClient.item(server, id)` and `probe(url)`.
- A video's `primary` resource is the file as it is when the server offers that, before any converted copy.

Rejected: **jUPnP** (the maintained fork of Cling), a whole UPnP stack with its own HTTP server, for one UDP message and one request. Rejected for now: **Jellyfin's own API**, which is richer (posters, resume, watched state, per-request conversion, subtitles) but Jellyfin-only and needs a login kept on the headset. The app-side interface in step 2 is to be generic enough that a Jellyfin source could sit behind it later (D16).

### 5.2 The app (step 2, built 21 Dec 2026)

- **State.** `Page.Network` (the servers) and `Page.NetworkFolder(server, folderId, title)`. `Watching` carries what is playing as one of two kinds: a YouTube video id, or a LAN file (`lan: LanVideo`: server, id, title, address, and size, length and shape where known). The reducer stays pure and tested on the PC.
- **Keys.** Every folder and file gets a made-up key: `lan:` and 16 hex digits of a hash of the server's id and the entry's id. A folder's entries are mapped onto the feed's own tile types under those keys, so the grid, pager, queue, Up next, autoplay, skip trail and watched marks are the existing code. The key is what the state prints and the log carries: no title, path or address. `lan/LanLibrary.kt` knows what each key is.
- **Left menu.** A "Network" row, with a new icon.
- **Server list.** Servers found, each with its name; "Scan again"; "Add by address". Servers seen before are remembered and shown at once, greyed until they answer. A scan runs when the page opens and when asked, never by itself.
- **Folder pages.** The existing grid, pager (the continuation is the start index) and per-page scroll memory. Folder tiles and video tiles. The thumbnail buttons (Watch later, Save, Hide) are off on these pages. A tile without a thumbnail shows an icon and the name. A folder tile's corner says how many entries it holds: the server's stated count, except that a stated 0 or none is checked by asking for one entry (Jellyfin states 0 for its Genres folders, which are not empty). At most 8 such checks a page.
- **Playing.** The file's address goes to the player over plain http, with no YouTube user agent and none of the YouTube request rewriting. No details request, no comments, no history report, no projection lookup, no 403 recovery.
- **Shape before picture.** When the server gives no resolution, the player is prepared with no surface, the size is read from the file, the screen takes the shape, and only then is the surface attached.
- **Frame rate.** Matroska states none, and the display rate is chosen from it. `playback/FrameRateMeter.kt` measures it from the times of the first 30 frames when the container gives none.
- **A server that is off.** A file's server gets 4 s to accept a connection and one more try inside the player; then the app's own three tries (2, 5 and 10 s apart) and "The media server isn't answering." Data already loaded keeps playing meanwhile.
- **Side panels while watching.** Left: the file's name, folder, size, resolution, codecs. Right: the folder's other videos as the queue, so Next, Previous and Autoplay work through the existing `PlayQueue` and `UpNext`. Its "3 of 547" counts the whole folder from the server's total, not only the pages loaded.
- **Failures.** "This file can't play here" with the reason when the picture has no decoder. When only the sound has none, the file stops once and offers "Play without sound" (D15: no decoder is bundled). `playback/FileTracks.kt` reads what the file holds before anything is decoded.
- **Manifest.** `CHANGE_WIFI_MULTICAST_STATE` and the network rule move from the debug manifest to the main one.
- **Signed out.** In the first version the Network page is reached from the left menu, which exists only when signed in to YouTube. Reaching it from the sign-in page is a later step.

### 5.3 Being a good guest on the network

One request at a time per server. A scan is three small messages. Nothing repeats by itself and a refused request is not retried. Nothing a server says is sent anywhere else. No title, path or address from a server appears in the log, in any build: a folder or file is logged by its made-up key.

## 6. Steps

| Step | What the owner gets | Size | State |
| --- | --- | --- | --- |
| 1. Proposal and spike (P10-0) | This file, `:dlna`, the bench commands, debug commands on the headset, the report | S | **Done 21 Dec 2026** |
| 2. The feature | Network in the left menu, server list, folder pages, playing, the file's details and the folder as Up next, failure messages | M | **Done 21 Dec 2026, version 6** |
| 3. Sound the headset cannot decode | A bundled FFmpeg audio decoder for DTS and TrueHD | S, plus a native library in the APK | Not wanted (D15, 21 Dec 2026) |
| 4. Later, each its own decision | Resume positions; subtitles; 3D side-by-side and VR180 files with a manual picker; Network without a YouTube sign-in; a Jellyfin-API source | S to L each | Not planned |

Step 2's tasks are in `04-roadmap.md`, Phase 10.

## 7. What changed elsewhere with step 2

All done on 21 Dec 2026.

- `00-requirements.md`: a new group, "Local network media": find servers, browse folders, play video files, video only.
- `03-architecture.md`: the module list and its rules; a section for `:dlna`; the two kinds of thing `Watching` can hold; the network rule in section 11.
- `AGENTS.md`: the opening line now names media servers; the module boundaries say how `:app` reaches `:dlna` and that a file is never a YouTube video.
- `app/build.gradle.kts`: `:dlna` in all builds; `appVersion` 6.

## 8. Decisions needed from you

All four were closed on 21 Dec 2026: D14 yes, D15 no, D16 no, D17 yes (`02-open-questions.md`). The table is kept as it was asked.

| # | Question | Recommendation |
| --- | --- | --- |
| D14 | Build step 2? | Yes. The risky parts are done and measured. |
| D15 | Bundle an FFmpeg audio decoder for DTS and TrueHD? | Not yet. First see whether your films carry them, and whether Jellyfin converting the sound is good enough. It adds a GPL-3.0 native library (the same licence NewPipeExtractor already brings). |
| D16 | A Jellyfin-API source later, beside DLNA? | Decide after living with step 2. It is the answer if you miss posters, resume or subtitles. |
| D17 | Should the release build allow plain http? | Yes, with the rule as tested: it is the only way a LAN server can be reached. Say no and the feature stays in the debug build. |

## 9. Sources

- Meta, "AOSP features on Horizon OS" (updated 2026-12-07): Dolby Digital, Digital Plus and Atmos supported, AC-4 not; `CHANGE_WIFI_MULTICAST_STATE` for discovery. <https://developers.meta.com/vr/documentation/android-apps/features-overview/>
- Meta, "Media requirements and guidelines for streaming apps" (updated 2026-12-07): AV1, HEVC, VP9, AVC. <https://developers.meta.com/vr/documentation/android-apps/media-requirements/>
- Android, Media3 supported formats: the containers read from a plain address; decoders come from the platform; the FFmpeg decoder must be built by hand. <https://developer.android.com/media/media3/exoplayer/supported-formats>
- Jellyfin, DLNA: a plugin since 10.9; host networking in Docker; UDP 1900. <https://jellyfin.org/docs/general/post-install/networking/dlna>
- Jellyfin's DLNA plugin, `DlnaServerController.cs`: the routes under `/Dlna/{serverId}/`. <https://github.com/jellyfin/jellyfin-plugin-dlna>
- Jellyfin's prebuilt Media3 FFmpeg decoder (GPL-3.0). Its published coordinates and codec list are not confirmed. <https://github.com/jellyfin/jellyfin-androidx-media>
- jUPnP. <https://github.com/jupnp/jupnp>
- The headset's decoders, discovery with and without the lock, AirScreen's listings and every playback figure: measured, `spikes/P10-dlna.md`.
