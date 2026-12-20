"""Writes the test grid's stars: a few, at places and in colours the grid makes easy to check.

    python tools/environments/make_test_stars.py [out file]

Debug builds carry it beside the test grid. On the headset every star should sit on a crossing of the
grid's lines (they are every 15 degrees), and:
- 30 up: red, green, blue, from 15 left of the front to 15 right. Colours arrive in the right order.
- 45 up, 60 left to 60 right: white, from an ordinary star to the largest. Size arrives, and the glow.
- 15 up, 60 left to 60 right: white, from the faintest worth drawing to full.
- 60 up at the front: two ordinary stars a fifth of a degree apart. Both show, neither cut by the other.
- 30 up at the right, the left and the back: one each, so a turned or mirrored sky shows.
"""
import sys

from starfile import direction, write

out = sys.argv[1] if len(sys.argv) > 1 else "app/src/debug/assets/environments/test_stars.bin"
WHITE = (1.0, 1.0, 1.0)
stars = [
    (direction(-15, 30), (1.0, 0.0, 0.0), 0.5),
    (direction(0, 30), (0.0, 1.0, 0.0), 0.5),
    (direction(15, 30), (0.0, 0.0, 1.0), 0.5),
    (direction(0, 60), WHITE, 0.0),
    (direction(0.2, 60), WHITE, 0.0),
    (direction(90, 30), WHITE, 1.0),
    (direction(-90, 30), WHITE, 0.0),
    (direction(180, 30), (1.0, 0.6, 0.2), 0.5),
]
lights = (0.06, 0.09, 0.12, 0.18, 0.25, 0.35, 0.5, 0.7, 1.0)
for i, lon in enumerate(range(-60, 61, 15)):
    stars.append((direction(lon, 45), WHITE, i / 8))
    stars.append((direction(lon, 15), (lights[i],) * 3, 0.0))
write(out, stars)
print(out, len(stars), "stars")
