# Spike P1: YouTube access

The Phase 1 spike report. P1-6 (stream resolvers), P1-7 (live), P1-8 (actions), P1-9 (history) and P1-10 (doctor) are below.

## Summary

Everything the app needs from YouTube works from the PC on the test account, as of 17 Dec 2026:

- **Browsing**: sign-in, home, subscriptions, history, Watch later, liked, playlists, watch pages, comments, channels, search and suggestions all work on the signed-in TV client.
- **Streams**:
  - Android VR resolves every test video except the age-restricted and made-for-kids ones. It reaches 8K, AV1, 360 and VR180, with projection and stereo info.
  - Its downloads are paced to about playback speed at 4K60 and above. Phase 2 measures whether that stalls on the headset.
  - NewPipe is the second resolver: full line speed, but 2160p at most and no projection.
- **No solver and no TV resolver in v1** (D1, closed). The signed-in TV client's HD formats are SABR-only.
- **Live**: HLS master playlists with up to 1080p30 variants, from both resolvers.
- **Writes**: like, subscribe, Watch later and history reporting all work, behind a guard that keeps test writes on the test account.
- **`doctor` and `doctor --writes`** pass every line.

## P1-6 Stream resolvers

Run on 17 Dec 2026 from the owner's PC, with the bench's `resolve` command. All requests were sequential, with a 2 s gap between videos. Android VR: one signed-out `player` call per video. NewPipeExtractor v0.27.1: 45 HTTP requests for 10 videos. Raw outputs are in the git-ignored `captures/p1-6-*.txt`.

The PC's line speed, measured with a plain 25 MB download from Cloudflare's speed-test endpoint: **81 Mbit/s**.

### What each resolver returns

| Video | Kind | Android VR | NewPipe |
| --- | --- | --- | --- |
| `9bZkp7q19f0` | Plain 1080p (new pick) | 1080p24, AV1, VP9, H.264 | 1080p24, VP9, H.264 |
| `dQw4w9WgXcQ` | Was the 1080p row | 2160p25, AV1, VP9, H.264 | not run |
| `xeXV1KoX034` | 4K60 | 2160p60 AV1. 16 HDR formats too | 2160p60 VP9, no AV1, no HDR |
| `EJr3uAQwGek` | 8K | **4320p60 AV1**. 17 HDR formats. Highest SDR is 2160p | **2160p60 only** |
| `rFZHOHl-L8A` | Live | 1080p30 H.264, HLS and DASH manifests | 1080p30, HLS |
| `HtVdAasjOgU` | Age-restricted | LOGIN_REQUIRED "Sign in to confirm your age" | Same refusal |
| `XqZsoesa55w` | Made for kids | UNPLAYABLE "This video is not available" | Same refusal |
| `8jWaqCzucs8` | Not 16:9 | 3552×2160 (1.64:1), 2160p AV1 and VP9 | Same size |
| `L_LUpnjgPso` | Over 3 hours | 1080p25, 36 085 s | 1080p25 |
| `tR8ZtyhSDYw` | 360 | **7680×3840 AV1, projection `MESH`** (`RECTANGULAR` on low rungs) | 2160p, no projection |
| `Q7UwGaom0XA` | "Stereo 360" pick | 2160p25 AV1, projection `EQUIRECTANGULAR`, 16:9 frame, so probably mono | not run |
| `2y2Z06hVmWE` | 8K SDR (replacement) | **4320p60 AV1 in SDR** (itag 571) | not run |
| `G6-hgdatqFc` | Stereo 360 (replacement) | **7680×4320p30 AV1, projection `EQUIRECTANGULAR_THREED_TOP_BOTTOM`** | not run |
| `apiu3pTIwuY` | Flat 3D (seen while searching) | 3840×4320 AV1, projection `RECTANGULAR`, `stereoLayout: STEREO_LAYOUT_TOP_BOTTOM` | not run |
| `4SuahQ5YRhg` | VR180 | **7680×4096p60 AV1, projection `MESH`**, `vrConfig.partialSpherical: true` | 2160p60, no projection |
| `DVvpPhY-a5Y` | Solid colours | 1080p60 | not run |

- **URL solving.** Neither resolver needed any. Android VR gave direct URLs on every format: no `signatureCipher`, no `n` parameter. NewPipe solves internally and hands back finished URLs.
- **Projection.** Android VR names it on every format (`projectionType`), and an `xtags` field says `vproj=mesh`. Stereo comes two ways. A stereo 360 video says so in the projection itself (`EQUIRECTANGULAR_THREED_TOP_BOTTOM`). A flat 3D video carries a `stereoLayout` field (`STEREO_LAYOUT_TOP_BOTTOM`, `STEREO_LAYOUT_LEFT_RIGHT`). The `MESH` videos (the 360 and VR180 picks) say nothing about stereo, so for them it has to come from the file's own `st3d`/`sv3d` boxes in Phase 8. Low rungs of a 360 video are often `RECTANGULAR`, so the projection is read per format, not per video. NewPipe gives no projection at all, as the architecture expected.
- **Bot check (R23).** No request in the run was refused with a bot check.
- **yt-dlp's warning,** that Android VR formats are all 403'd without a proof-of-origin token since Aug 2026, **did not reproduce.** Every Android VR URL downloaded.

### Download speed, 20 MB of the highest SDR video format

"x" is the download rate over the format's `bitrate` field, which is a peak, not an average.

| Video, format | Android VR, one request | Android VR, 2 MB chunks | NewPipe, 2 MB chunks |
| --- | --- | --- | --- |
| 1080p24 H.264, 4.5 Mbit/s | 6.6 Mbit/s, 1.5× | 27.0 Mbit/s, 6.0× | **89.2 Mbit/s, 19.9×** |
| 2160p60 VP9, 41.2 Mbit/s | 40.0 Mbit/s, 1.0× | 27.0 Mbit/s, **0.7×** | **85.3 Mbit/s, 2.1×** |
| VR180 4096p60 AV1, 31.0 Mbit/s | 31.1 Mbit/s, 1.0× | 26.6 Mbit/s, 0.9× | (2160p VP9: 65.2 Mbit/s, 2.5×) |
| 8K flat, highest SDR 2160p VP9, 26.6 Mbit/s | 40.0 Mbit/s, 1.5× | not run | not run |
| 360 3840p AV1, 26.6 Mbit/s | 33.1 Mbit/s, 1.2× | not run | not run |
| Not 16:9, 2160p VP9, 17.7 Mbit/s | 24.3 Mbit/s, 1.4× | not run | not run |
| 3 h+, 1080p H.264, 4.4 Mbit/s | 8.3 Mbit/s, 1.9× | not run | not run |

**Finding.** Android VR URLs are paced. A connection gets roughly 25 to 40 Mbit/s however it is fetched, around playback speed for 4K60 and 8K. NewPipe's URLs for the same format run at the line's full speed. The check asks for "well above playback speed". NewPipe passes it. Android VR does not at 2160p60 and above, which are the resolutions the project exists for.

This was measured on the PC's wired line. The headset on Wi-Fi is Phase 2's question.

### Test list changes this suggests

- The 1080p row becomes `9bZkp7q19f0`. `dQw4w9WgXcQ` is 2160p25.
- The 8K pick is 8K only in HDR, and the first version skips HDR. Replaced by `2y2Z06hVmWE`, 4320p60 in SDR.
- The "stereo top-bottom 360" pick is mono. Replaced by `G6-hgdatqFc`, whose projection names top-bottom stereo.

### The signed-in TV client

Run with the bench's spike command `tvplayer`, one video at a time. It is a spike, not a resolver: nothing in `:youtube` uses it.

- **The TV `player` call needs a signature timestamp.** Without one the answer is "The page needs to be reloaded". The timestamp is the 8-digit `sts` in the TV player script `tv-player-ias-tcl.js` (player `1ba5f3ca` on the day, `sts 20801001`). The player ID comes from `iframe_api`.
- **With it, signed in, TV opens both videos the other resolvers refuse.** The age-restricted `HtVdAasjOgU` and the made-for-kids `XqZsoesa55w` both answer `OK`, top 1080p.
- **But every adaptive format is SABR-only.** `streamingData` holds `serverAbrStreamingUrl`, and no adaptive format has a `url` or a `signatureCipher`. The only format with a URL is itag 18, 360p muxed H.264 and AAC. It carries an `n` parameter that needs solving. The 1080p control video `9bZkp7q19f0` gives the same pattern, so this is the TV client, not the videos.
- **NewPipe's solver cannot solve it.** Asked to deobfuscate the itag 18 URL, NewPipeExtractor fails with "Could not run throttling parameter deobfuscation JavaScript function". Its solver is built for the web player, not the TV player. yt-dlp's solver scripts run in an outside JavaScript engine, which Android does not have.

**Finding.** A solver on the signed-in TV client would unlock 360p only, for the two kinds of video nobody else plays. HD on TV needs a SABR client, which is risk R2's fallback and a large task. Risk R2 ("today only the web client is SABR-only") is now true of the signed-in TV client too, for adaptive formats.

## P1-7 Live

Run on 17 Dec 2026 with the bench's `live rFZHOHl-L8A --resolver both`. Per resolver: the resolve call, then four GETs in order (master playlist, top variant playlist, newest segment, DASH manifest when given). Output in the git-ignored `captures/p1-7-live.txt`.

| | Android VR | NewPipe |
| --- | --- | --- |
| Manifests | HLS and DASH | HLS only |
| HLS variants | 6, 144p15 to 1080p30, H.264 with AAC muxed | 7, the same ladder plus a second 240p |
| Top variant playlist | 2880 segments of 5 s (a 4-hour rewind window), still live | 720 segments (1 hour), still live |
| Newest segment | 2250 KB in 0.88 s, 20.9 Mbit/s | 464 KB in 0.14 s, 26.5 Mbit/s |
| DASH manifest | 8 representations | n/a |

**Finding.** Both resolvers give a live HLS master playlist that downloads and lists its variants. Live segments are not paced the way Android VR's video files are: the 1080p segment arrived at about 4.5 times its bitrate. This stream tops out at 1080p30, so 4K live is untested. The app hands the master playlist to Media3's HLS source.

## P1-8 Actions on the test account

Run on 17 Dec 2026, signed in as the test account. Requests on the signed-in TV profile, with bodies from YouTube.js. They match the endpoints the TV responses carry themselves.

| Action | Write, undo | Read-back | Result |
| --- | --- | --- | --- |
| `like dQw4w9WgXcQ` | `like/like`, `like/removelike` with `target.videoId` | first page of Liked videos | not liked → liked → not liked |
| `subscribe UCuAXFkgsw1L7xaCfnd5JJOw` | `subscription/subscribe`, `subscription/unsubscribe` with `channelIds` and YouTube.js's `params` | the channel header's `subscribed` | not subscribed → subscribed → not subscribed |
| `save dQw4w9WgXcQ` | `browse/edit_playlist` `ACTION_ADD_VIDEO` to `WL`; removal is `ACTION_REMOVE_VIDEO` with the entry's `setVideoId`, read from the tile's "Remove from Watch later" endpoint | first page of Watch later | not saved → saved → not saved |

Each change showed on the first read-back, about 1.5 s after the write. Each command sent 6 to 8 requests, 2 of them writes.

**Guard.** Signed out (an empty home folder with only the config), each of the three commands refused with "not signed in" and sent 0 requests. With the config's test account name changed, each refused after one read-only `accounts_list` call and sent 0 writes. The config was restored straight after.

## P1-9 History reporting

Run on 17 Dec 2026 with the bench's `report-play 9bZkp7q19f0`, signed in as the test account. This is the one test write that is not undone.

1. The signed-in TV `player` call, with the signature timestamp from the TV player script (two GETs, cached for 6 hours in the app). Its `playbackTracking` holds `videostatsPlaybackUrl` and `videostatsWatchtimeUrl`, and asks for flushes at 10, 20 and 30 s of wall time.
2. The playback URL once at start, then the watch-time URL at 10, 20 and 30 s with `st`/`et` set to the span just watched. Parameters per yt-dlp `_mark_watched`: `ver=2`, one random 16-character `cpn` per playback, `cmt` the position. Each GET carries the TV OAuth token. The URLs' own `el=leanback` is kept.
3. History read back: the video was first, on the first read 3 s after the last report.

10 InnerTube requests in all, 4 of them history writes. Signed out, the command refused and sent 0 requests.

## P1-10 Doctor

`doctor` runs every read capability once, one line each. `doctor --writes` adds the three P1-8 round trips and a P1-9 history report. The report goes to whichever of two test videos is not already first in history. Both were run on 17 Dec 2026 through `gradlew :youtube-cli:run`. Output is in the git-ignored `captures/p1-10-*.txt`.

- `doctor`: 17 lines, all PASS. 18 InnerTube requests, 0 writes. NewPipe's own requests come on top, through its serial downloader.
- `doctor --writes`: the 17 read lines plus like, subscribe, save and history report, all PASS. 51 InnerTube requests, 10 of them writes. Every round trip ended back in its starting state. The history entry stays, on the test account.
- The TV player ID changed between the two runs (`1ba5f3ca`, then `32ecd6ef`). The signature timestamp is read fresh each time, with no hard-coded value, and it held.

