# Test videos

One video of each kind, used by Phases 1, 2, 5 and 8. The agent proposes candidates by search at the start of Phase 1 and you confirm them. Prefer videos from large, stable channels so the list does not rot.

| Kind | Video ID | Title | Why it is here |
| --- | --- | --- | --- |
| Ordinary 1080p | `9bZkp7q19f0` | PSY - GANGNAM STYLE | Baseline for every check. P1-6 found the first pick, `dQw4w9WgXcQ` (Rick Astley), is 2160p25. It stays the watch-data video for P1-4 and the like target for P1-8. |
| 4K at 60 fps | `xeXV1KoX034` | World's Most Beautiful 4K Video - Dolby Vision 4K 60 FPS HDR (4K Video ULTRA HD) | PLY-9 |
| 8K | `2y2Z06hVmWE` | 2-hour rainy night walk in Shibuya, Tokyo, 8K 60fps (Abao Vision) | Upper limit of PLY-9. P1-6: 7680×4320p60 AV1 in SDR (itag 571), on Android VR only. Replaces `EJr3uAQwGek`, which is 8K only in HDR. |
| Live stream, running 24/7 | `rFZHOHl-L8A` | lofi hip hop radio 📚 beats to relax/study to (Lofi Girl) | Live extra |
| Age-restricted | `HtVdAasjOgU` | The Witcher 3: Wild Hunt - The Sword Of Destiny Trailer | Needs the account. Listed as age-gated in yt-dlp's own tests. |
| Made for kids | `XqZsoesa55w` | Baby Shark Dance (Pinkfong) | The Android VR client cannot play these |
| Not 16:9 (for example 21:9) | `8jWaqCzucs8` | ONE SHOT, an anamorphic Super 8 short film (Rebel Pictures) | Aspect-fit screen. Aspect to be read from the formats in P1-6. |
| Longer than three hours | `L_LUpnjgPso` | Fireplace Ambience, 10:01:26 (Fireplace Atmosphere) | Seek accuracy far into a file |
| 360, mono | `tR8ZtyhSDYw` | SheiKra 8K 360° POV (Theme Park 360°) | PLY-10. P1-6: 7680×3840 AV1, projection `MESH`. |
| 360, stereo top-bottom | `G6-hgdatqFc` | Grand Canyon Experience Remastered in 8K 3D 360 (360 Labs) | PLY-10. P1-6: 7680×4320p30 AV1, projection `EQUIRECTANGULAR_THREED_TOP_BOTTOM`. Replaces `Q7UwGaom0XA`, which is mono. |
| VR180 | `4SuahQ5YRhg` | Immersive Iceland & Beyond, 3D VR180 Showreel (Arni Hrolfsson) | PLY-10, mesh projection |
| Solid red, green and blue frames (any test-pattern video) | `DVvpPhY-a5Y` | Solid Color Screen Test Video (Test Images) | Glow colour check in Phase 6 |

Also needed on the test account for task P1-8: one video to like and one channel to subscribe to. Both are undone in the same run.

- Like and save: `dQw4w9WgXcQ`. Subscribe: Rick Astley, `UCuAXFkgsw1L7xaCfnd5JJOw`. The test account does not already like or follow either (read back in P1-4 and P1-5: `subscribed=false`).

All rows were picked by the agent on 17 Dec 2026 by search, at your word. P1-6 checks each one against what the resolvers report and swaps any that turn out to be the wrong kind.

The test account itself has to be seeded before Phase 1, so its feeds are not empty. The list is at the top of Phase 1 in `04-roadmap.md`.
