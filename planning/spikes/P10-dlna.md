# P10-0: DLNA spike

The Phase 10 spike: can QuestTube find media servers on the home network, browse them, and play their files? The proposal is `planning/08-dlna.md`. Run on 21 Dec 2026, on the branch `dlna`, debug build only.

## Verdict

**Yes.** The headset found two media servers by itself, listed their folders, and played six files from them with working seeks, five of them the owner's own. The cost of the remaining work is the app's pages and state, not the protocol.

**One thing did not work, and it is not ours to fix:** the owner's Jellyfin server at 192.168.1.10 has no DLNA plugin loaded, so there is nothing on it to browse. See "The Jellyfin server" below.

## What was built

- **`:dlna`**, a new pure Kotlin/JVM module, 6 files, no new dependency (OkHttp, and the JDK's own XML parser, which Android has too):
  - `Ssdp.kt`: the network search. One UDP message to 239.255.255.250:1900 from every local IPv4 interface, three sends 400 ms apart, answers collected for 3 s. Or the same message to one machine's address.
  - `DeviceDescription.kt`: reads a server's description: its name, its unique id, and where `Browse` requests go.
  - `ContentDirectory.kt`: the `Browse` request and its answer, as plain text in and out.
  - `Didl.kt`: the entries in an answer: folders and videos. Music, photos and anything unreadable are counted and left out.
  - `DlnaClient.kt`: sends the above with OkHttp. `discover`, `findAt` (one machine by address), `browse`, `item`, `probe` (one byte of a file: is it there, can it seek).
  - `Xml.kt`: the XML reading, with DTDs and outside entities refused.
- **Tests:** 28 in `:dlna`. 21 on hand-written text (made-up names, addresses from the documentation range 192.0.2.0/24). 7 run the client against a small media server the test starts on loopback, with real UDP and real HTTP.
- **Bench** (`youtube-cli`): `dlna scan [--host ADDRESS]`, `dlna browse SERVER [OBJECT_ID] [--start N] [--count N] [--capture]`, `dlna probe SERVER OBJECT_ID`. Read-only. `--capture` writes the raw answer, which holds the library's titles, to the git-ignored `captures/`.
- **`tools/dlna/fake_server.py`:** a stand-in media server in Python's standard library. It serves the video files in one folder: answers the search, serves a description, answers `Browse`, serves files with byte ranges. For testing without a real server.
- **App, debug build only:**
  - `app/src/debug/AndroidManifest.xml`: `CHANGE_WIFI_MULTICAST_STATE`, and the network rule below.
  - `app/src/debug/res/xml/network_security_config.xml`: plain http allowed in general; YouTube's and Google's hosts kept https-only.
  - `app/src/debug/.../lan/LanSpike.kt`: debug commands `lan scan`, `lan scan nolock`, `lan find ADDRESS`, `lan browse N [ID]`, `lan open K [START]`, `lan play N ID`, `lan url ADDRESS`. The release build has an empty twin and no `:dlna` code.
  - `PlaybackController`: `play(uri, label, width, height)`; one log line per track of the file (what it is, playable or not) and the audio decoder's name.
  - `CodecProbe.logLocalMediaDecoders()`: at start, in the debug build, the decoders a film file may need.
- **Not built:** any page, any state, any left-menu entry. The release build is unchanged: same manifest, same code paths.

## Results

### Discovery

| Where | Result |
| --- | --- |
| PC bench, `dlna scan` | Found the stand-in server over multicast, sent from both of the PC's interfaces (Ethernet and a VPN adapter). A general search from the PC also heard the router, two TVs and a Roku, so multicast passes on this network. |
| Headset, `lan scan` | Found **two** media servers in 3 s: the stand-in server, and **Skybox AirScreen** running on the owner's PC, which nobody had set up for this. A third device answered and was correctly left out (not a media server). |
| Headset, `lan scan nolock` | The same two servers. **The answers arrive without the multicast lock** (they are sent straight to the headset, not to the group). The lock is cheap and is still taken by default. |
| PC bench against AirScreen | The PC's own search did not find AirScreen, which runs on the same PC; the headset did. Browsing it from the bench by its description's address works. An artefact of asking from the same machine. |

### Browsing

- Stand-in server: root, its one folder, its one video, a refused request ("the server refused: 701 No such object").
- AirScreen: the root lists 11 entries (10 folders and a video). Its "all videos" folder holds **3,240 videos**; 500 were read in one request.
- What AirScreen gives for each video: a title, a date, a MIME type, a size, and a plain http address on another port (8018) of the same machine. **No duration, no resolution, no thumbnail.** Of the first 500: 242 MP4, 178 MKV, 80 WebM; 4 over 4 GB; the largest 10.37 GB.
- AirScreen's ids are whole Windows file paths, with spaces and backslashes. An id is opaque text; nothing may assume it is short or tidy.

### Playback on the headset

Each file played for about 9 s, was seeked to 5:00, and played 9 s more. "Seek" is the position 4.8 s and 8.9 s after the jump.

| File (kind only) | Video | Audio | First frame | Frames | Seek |
| --- | --- | --- | --- | --- | --- |
| Public test file, MP4, 53 MB (stand-in server) | H.264 1280×720 at 25, hardware | none | 633 ms | 3,078 rendered, 0 dropped (10 min) | To 50:00 and 10:00: plays on. The picture read 00:10:25.840 in a screenshot at position 625 s. |
| Owner's MKV, 1.64 GB | H.264 1920×1080, hardware | Opus, 2 ch | 419 ms | 428, 0 dropped | 5:04.8, 5:08.9 |
| Owner's WebM, 1.36 GB | **AV1 7680×4320**, hardware | Opus, 2 ch | 436 ms | 1,028, **40 dropped (3.75%)** | 5:04.9, 5:09.0 |
| Owner's MP4, 5.13 GB | H.264 1920×728 at 24, hardware | AAC, 2 ch | 798 ms | 418, 0 dropped | 5:04.9, 5:09.0 |
| Owner's MKV, 4.52 GB | H.264 1920×1080, hardware | Opus, 2 ch | 375 ms | 534, 0 dropped | 5:04.8, 5:08.9 |
| Owner's WebM, 10.37 GB | VP9 3840×2160, hardware | Opus, 2 ch | 328 ms | 536, 0 dropped | 5:04.8, 5:08.9 |

- Files over 4 GB seek like any other.
- **The 8K AV1 file dropped frames.** The decoder's own limit for 8K is 60 a second, and the display stayed at 90 Hz (below). Not looked into further; YouTube's 8K was already ruled not required (D3).
- **The display rate did not follow the video.** `DisplayRateSystem` matches the rate only in the app's `Watching` state, and the spike plays outside it. In the feature a file would play in `Watching` and get the match. Not a fault of the files.
- **The 1920×728 file on the curved screen:** AirScreen gives no size, so the screen learned the shape only when the decoder reported it, and rebuilt the curved video panel under the running decoder ("video surface detached", "video surface attached"). Playback carried on this time. `03-architecture.md` 6.5 records that this once failed a playback. It is a risk (R42), not a pass.
- No screenshot was taken of the owner's files, and no title of theirs is in this report or in `STATUS.md`.

### Decoders on the headset (from `MediaCodecList`, Quest 3)

| Kind | Decoder | Note |
| --- | --- | --- |
| H.264, HEVC, AV1 | hardware | 3840×2160 at up to 240 a second; 7680×4320 at up to 60 |
| VP9 | hardware | 3840×2160 at up to 120; 7680×4320 at up to 35 |
| MPEG-4 part 2 (Xvid, DivX), VP8 | software only | Not tried. Expect standard-definition files only. |
| MPEG-2, VC-1 | **none** | A DVD rip or an old Blu-ray rip in these cannot play unless the server converts it. |
| AAC, MP3, Opus, Vorbis, FLAC | yes | |
| Dolby Digital (AC-3), Dolby Digital Plus (E-AC-3), Atmos (E-AC-3 JOC) | yes, `c2.dolby.eac3.decoder` | As Meta's docs say. Not played: none of the tested files carry it. |
| **DTS, DTS-HD, TrueHD**, AC-4 | **none** | A file with only such a sound track plays silent, or not at all, unless the server converts it or we bundle a decoder (D15). |

### The network rule

- `lan url` with an `http://` address on `storage.googleapis.com`: refused, `ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED`. Plain http to the PC and to AirScreen: plays. So the rule does what it says.
- YouTube after the change: `play 9bZkp7q19f0` on the headset, VP9 1920×1080 in hardware, first frame in 392 ms, 276 frames, 0 dropped. `:youtube` 106 tests and `:app` 274 tests pass.
- A network security rule can name hosts, not address ranges. "Plain http to local addresses only" cannot be written; "everything but these hosts" is what there is.

## The Jellyfin server

`192.168.1.10:8096` is Jellyfin 10.11.11. It answers its unauthenticated info address, and it is in a container (Portainer answers on port 9000).

- It did not answer the search, by multicast or asked directly.
- Every DLNA address on it returns **404**: `/Dlna/<id>/description.xml` in three spellings of the id, `/Dlna/x/ContentDirectory`, `/Dlna/icons/logo120.png`. On the same server an address that exists without a login returns 200 and one that needs a login returns 401. The plugin's source (`DlnaServerController.cs`, read 21 Dec 2026) declares exactly these routes. So the routes are not there: **the DLNA plugin is not installed, or was installed and the server not restarted.**
- Since Jellyfin 10.9 DLNA is a plugin, not part of the server. Jellyfin's docs: install "DLNA" from the dashboard's plugin catalogue, restart the server, and, in Docker, run the container with **host networking** and UDP 1900 open, or other devices will not find it.
- **If the container stays on bridge networking**, the search will still find nothing, but the DLNA addresses should answer over HTTP. `DlnaClient.findAt` already tries this: it asks Jellyfin for its id and then for `/Dlna/<id>/description.xml`. This path is tested only against the test's own server. **It has not been seen working against a real Jellyfin**, and whether the id in that address is the one Jellyfin reports is an assumption.
- Unverified until the plugin is on: what Jellyfin's listings look like (it should give durations, resolutions and thumbnails, which AirScreen does not), whether it offers converted copies beside the file itself, and whether those seek.

## Found on the way

- **The debug app is signed out again.** At 14:58 it started signed in. At 15:00:20, after a second install over the top, its token file was gone and it showed a sign-in code. The app deletes that file only when Google answers `invalid_grant` to a refresh, or on sign-out. The log lines from before 15:00:19 had already rolled out (36,000 lines in about a minute), so the refusal itself was not seen. One reading that fits: the token had been revoked at Google earlier, the first start still held an access token good for a few more minutes, and the second start had to refresh. Not proven. The spike needs no sign-in, so the work went on.
- Windows delivers a message sent to one machine's port 1900 to only one of the programs listening there, so `dlna scan --host` aimed at this PC does not reach the stand-in server while Windows' own discovery service runs. Use the description's address instead.

## What this means for the build

1. The protocol half is done and tested. What is left is in the app: pages, state, the side panels, the failure messages.
2. **Design for servers that say little.** AirScreen gives no thumbnail, duration or resolution. Tiles need a look that works without a picture; the seek bar already takes its length from the player.
3. **A video's shape may be unknown before it plays.** On the curved screen that means either a rebuild under the decoder (worked once here, failed once before) or reading the shape first. The safe design reads it first: prepare the player without a surface, take the size, build the panel, then attach.
4. Take the multicast lock anyway, and offer "add by address" for networks where the search finds nothing.
5. The cleartext rule has to ship in the release build for the feature to work there. It is the one change in this work that touches YouTube's side of the app, and it was checked.
6. DTS and TrueHD need a decision (D15) only if the owner's films carry them. None of the 500 AirScreen entries looked at is that kind of file; the Jellyfin library is unknown.

## Sent where

- YouTube: one signed-out lookup of `9bZkp7q19f0` and about 11 s of its stream. Google: one device-code request at the signed-out start. Nothing written to any account.
- The owner's network: SSDP searches (about ten, three sends each), `Browse` requests to AirScreen (about fifteen), and parts of five of its files. On the Jellyfin machine, all read-only GETs: its info address three times, its web page and its login-only plugin list once each (200 and 401), seven DLNA addresses that turned out not to exist, six other ports where a media server commonly listens (none answered but 9000), and Portainer's front page on 9000 twice. Nothing was changed on any server.
- Downloaded to the scratch folder, outside the repo: the public 53 MB test file from Google's ExoPlayer test media.
