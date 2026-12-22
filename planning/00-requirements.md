# Requirements

Source: the project brief (16 Dec 2026), the two reference images in `SAMPLES/`, and the answers recorded in `02-open-questions.md`.

The one-line version: a native Quest 3 app that behaves the way the original YouTube VR app did before its UX revision. A big screen in a dark room, the normal signed-in YouTube on it, and playback that gets out of the way.

## Must have

| ID | Requirement |
| --- | --- |
| ENV-1 | Native Quest 3 app. |
| ENV-2 | The default environment is a dark void. *Reworded 19 Dec 2026 with ENV-4; it read "The environment is a dark void."* |
| ENV-3 | A floor that picks up a soft glow from the screen: a pool of coloured light that follows the picture. |
| ENV-4 | The user can choose the surroundings the screen sits in, and switch between them inside the app. *Added 19 Dec 2026 (`07-environments.md`).* |
| SCR-1 | A screen in front of the user that can be resized with the thumbstick: pull back to bring it closer and larger, push forward to send it away and smaller. |
| SCR-2 | A curved screen, as an option in settings. |
| SCR-3 | Holding the grip trigger grabs the screen so it can be dragged left, right, up and down within view. Grip, not the index trigger. |
| BRW-1 | The screen shows the signed-in user's normal YouTube home page with its suggestions. |
| BRW-2 | A side navigation to the left of the screen with the normal YouTube shortcuts: Subscriptions, Watch Later, History and the rest. |
| BRW-3 | A channel's page can be shown on the main screen. |
| BRW-4 | Playlists are available, including the user's own. |
| BRW-5 | A video's tile shows how much of it has been watched: a red bar along the thumbnail, and "Watched" once it is nearly all seen (issue #37). |
| BRW-6 | Nothing that has to be paid for is ever listed: films and shows to buy or rent, and paid channels' trials, are left out of every list (owner, 21 Dec 2026). Films that are free with ads stay. |
| PLY-1 | Selecting a video plays it full screen. |
| PLY-2 | The thumbsticks seek backward and forward 10 seconds. |
| PLY-3 | While a video plays, no left or right cards are shown. |
| PLY-4 | Pressing B shows the video controls and the left and right panels. Pressing it again hides them. |
| PLY-5 | The left and right panels sit beside the screen, not inside it. |
| PLY-6 | Right panel: suggested or similar videos. |
| PLY-7 | Left panel: the video's details, comments and channel name. |
| PLY-8 | Selecting the channel name takes the main screen to that channel. |
| PLY-9 | 4K and higher playback. Every video plays at the highest resolution available unless a lower one is picked. |
| ACC-1 | A way to sign in to YouTube. The account has Premium. A smart-TV style code is acceptable. |
| ACC-2 | More than one account can be signed in at once. Settings has a button for each, and switching takes one click and no new sign-in. *Added 18 Dec 2026 at your request.* |
| STA-1 | Battery level and time are shown whenever the menus are visible. |
| INP-1 | Everything can be done with the right controller alone. |
| LNG-1 | English only. |

## Added for the first version

Each appears in the reference images and was chosen on 16 Dec 2026.

| ID | Requirement |
| --- | --- |
| EXT-1 | Search. Results can be ordered (relevance, popularity) and narrowed by upload date and by one format: 2D, VR180, 360°, 3D, live, 4K, HDR (issue #36). |
| EXT-2 | Like, subscribe, and save to Watch Later. |
| EXT-3 | Live streams. |

## Local network media

Added 21 Dec 2026 at the owner's request (`08-dlna.md`, Phase 10). Video only.

| ID | Requirement |
| --- | --- |
| LAN-1 | Find the media servers (DLNA) on the home network: a scan when the Network page opens and when asked. A server can also be added by its address. Servers are remembered. |
| LAN-2 | Browse a server's folders and video files, with Back through the folders. |
| LAN-3 | Play a video file on the same screen, with the same controls as a YouTube video. The folder's other videos are Up next. |
| LAN-4 | Nothing about a file is sent to YouTube. |
| LAN-5 | A file that cannot play says why: no decoder for its picture, no decoder for its sound (it can play silent), or the server not answering. |

Not in it: subtitles, resume positions, music, photos, DTS and TrueHD sound (D15), a Jellyfin login (D16).

## Nice to have

| ID | Requirement |
| --- | --- |
| PLY-10 | Native VR180 and 360 playback. |

## Not needed

- Ad blocking. The account has Premium.
- Hand tracking. Controllers only.
- Distribution. One headset, sideloaded.

## What the reference images show

**`38982445_…webp`** is the older YouTube VR player, shown over a 360 video.

- Left panel: title, view count, like and dislike counts, channel with a Subscribed button, publish date, description.
- Right panel: "Up Next" list with an Autoplay checkbox.
- Top centre: app grid, YouTube logo, search.
- Bottom centre: title, volume, previous, play/pause, next, settings, and a seek bar with elapsed and total time.

**`39031560_…webp`** is the later YouTube VR player on a flat screen in a dark space.

- Status row above everything: clock, a collapse control, an environment control, battery percentage. This is the reference for STA-1.
- Below it: search, YouTube logo, account avatar, and a "Videos" button.
- Left panel angled toward the viewer: title, likes, save-to-playlist, channel with Subscribe, details, and a collapsed "Comments 6" section.
- Right panel angled toward the viewer (empty in the screenshot).
- Transport: volume, previous, back 10, play/pause, forward 10, next, settings.
- Settings menu: Quality, Speed, Report, Curved screen, Screen size.
- A faint glow from the screen on the floor below it. This is the closest reference for ENV-3.

## Seen in the images, not in the first version

Captions and reporting a video. These are in the roadmap's backlog. Quality, speed, autoplay and previous/next are included because the Must requirements lean on them.
