"""Turns a downloaded equirectangular sky into a QuestTube backdrop.

    python tools/environments/make_backdrop.py <source.jpg> <out.jpg> [gamma] [gain]

The source is a 2:1 picture (Poly Haven's "Tonemapped JPG", 8192x4096). The backdrop is 4096x2048, darkened:
each channel is raised to `gamma` and multiplied by `gain`, so mid-greys fall away and only the brightest
parts keep their strength. A cinema room wants a sky that is there without lighting the room.
Needs only Pillow. The sources and what was done to each are listed in tools/environments/README.md.
"""
import sys

from PIL import Image

Image.MAX_IMAGE_PIXELS = None
src, out = sys.argv[1], sys.argv[2]
gamma = float(sys.argv[3]) if len(sys.argv) > 3 else 1.0
gain = float(sys.argv[4]) if len(sys.argv) > 4 else 1.0

im = Image.open(src).convert("RGB")
if im.width != im.height * 2:
    sys.exit(f"{src}: {im.size} is not 2:1")
im = im.resize((4096, 2048), Image.LANCZOS)
curve = [min(255, round(255 * ((v / 255) ** gamma) * gain)) for v in range(256)]
im = im.point(curve * 3)
im.save(out, quality=90, subsampling=0, optimize=True)
print(out, im.size, f"gamma {gamma}, gain {gain}")
