# Environment pictures

The backdrops in `app/src/main/assets/environments/` and how each was made. Every picture is 4096x2048,
equirectangular (2:1, the horizon along the middle, the front in the centre column), JPEG. The app shows only
the part above the horizon; the rest is faded to black and covered by the floor.

Only pictures we made ourselves, or that are CC0 or public domain, go in the app (decision D12 in
`planning/07-environments.md`).

| File | Name in the app | Source | Licence | How it was made |
| --- | --- | --- | --- | --- |
| `stars.jpg` and `stars.bin` | Stars | Ours. Made by `make_stars.py` from a fixed seed: no catalogue, no photograph. | Ours | `python tools/environments/make_stars.py` |
| `desert_night.jpg` | Desert night | Poly Haven, "Rogland Clear Night" by Greg Zaal, https://polyhaven.com/a/rogland_clear_night (Tonemapped JPG, 8192x4096) | CC0 | `make_backdrop.py <source> desert_night.jpg 1.7 0.9` |
| `moonrise.jpg` | Moonrise | Poly Haven, "Qwantani Moonrise (Pure Sky)" by Greg Zaal and Jarod Guest, https://polyhaven.com/a/qwantani_moonrise_puresky (Tonemapped JPG, 8192x4096) | CC0 | `make_backdrop.py <source> moonrise.jpg 1.6 0.8` |
| `night_clouds.jpg` | Night clouds | Poly Haven, "Kloppenheim 07 (Pure Sky)" by Greg Zaal and Jarod Guest, https://polyhaven.com/a/kloppenheim_07_puresky (Tonemapped JPG, 8192x4096) | CC0 | `make_backdrop.py <source> night_clouds.jpg 2.0 0.75` |

Poly Haven's licence page (https://polyhaven.com/license) says all its assets are CC0. CC0 asks for no
credit; the authors are named here so the pictures can be traced. The downloads were made on 19 Dec 2026 from
`https://dl.polyhaven.org/file/ph-assets/HDRIs/extra/Tonemapped%20JPG/<id>.jpg`; the sources are not kept in
the repository (8 to 54 MB each).

`app/src/debug/assets/environments/test.png` and `test8k.jpg` are the test grid from `make_test.py`, and
`test_stars.bin` is its handful of test stars from `make_test_stars.py`. Only debug builds carry them.

## Stars as points of light

A star in a 4096-wide picture is a blur: the picture has about 11 pixels to a degree and the headset shows
about twice that. So Stars comes in two files. `stars.jpg` holds what is soft (the band of faint light and
a dust of very faint stars). `stars.bin` lists the stars you can pick out, and the app draws each as a
sharp point (`StarPoints.kt`, shader `questtube_stars`). `starfile.py` writes the format and says what is
in it. An environment gets stars by naming a star file in its `EnvironmentCatalog` line.

`preview_stars.py <picture> <star file> <out.png>` draws a view of the two together on the PC at the
headset's sharpness, with the shader's arithmetic. Use it to judge a change before a headset check; it does
not replace one.

## Adding one

1. Find a 2:1 picture we may ship. Record its source and licence in the table above.
2. Run `make_backdrop.py`. Start with gamma 1.6 and gain 0.8 and look at the top half: it should be a dark
   sky, not a lit one.
3. Add a line to `EnvironmentCatalog.all` (`app/src/main/java/com/questtube/scene/EnvironmentCatalog.kt`).
   `frontYawDegrees` turns the picture; find the angle on the headset with the debug command `env-yaw`.
4. `gradlew :app:test` checks the picture is in the app.

All three scripts need Python 3 with Pillow and nothing else.
