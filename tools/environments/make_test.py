"""Draws the environment test grid: an equirectangular picture that says where everything is.

    python tools/environments/make_test.py <width> <out file>

Debug builds carry it (app/src/debug/assets/environments/) for checking the sky shader: which way the
picture faces, whether it is mirrored, whether its greys come out as drawn. Needs Pillow.
"""
import sys
from PIL import Image, ImageDraw, ImageFont

W = int(sys.argv[1])
H = W // 2
out = sys.argv[2]
k = W / 4096

img = Image.new("RGB", (W, H), (20, 24, 34))
d = ImageDraw.Draw(img)
big = ImageFont.truetype("arial.ttf", int(110 * k))
small = ImageFont.truetype("arial.ttf", int(40 * k))

# Lines every 15 degrees, heavier every 45.
for deg in range(0, 360, 15):
    x = deg / 360 * W
    d.line([(x, 0), (x, H)], fill=(70, 80, 100) if deg % 45 else (140, 150, 170), width=max(1, int((2 if deg % 45 else 4) * k)))
for deg in range(-75, 90, 15):
    y = (90 - deg) / 180 * H
    d.line([(0, y), (W, y)], fill=(70, 80, 100), width=max(1, int(2 * k)))
    for lon in range(0, 360, 45):
        d.text((lon / 360 * W + 8 * k, y + 4 * k), f"{deg:+d}", font=small, fill=(150, 160, 180))
# The horizon.
d.line([(0, H / 2), (W, H / 2)], fill=(255, 80, 60), width=max(2, int(6 * k)))

# Where each quarter of the picture is. The picture's centre column is its front.
for u, name, colour in ((0.5, "FRONT", (255, 255, 255)), (0.75, "RIGHT", (120, 255, 120)), (0.25, "LEFT", (120, 180, 255)), (0.0, "BACK", (255, 200, 80)), (1.0, "BACK", (255, 200, 80))):
    box = d.textbbox((0, 0), name, font=big)
    w = box[2] - box[0]
    for v in (0.36, 0.14):
        d.text((u * W - w / 2, v * H), name, font=big, fill=colour)
d.text((0.5 * W - 60 * k, 0.02 * H), "UP", font=big, fill=(255, 255, 255))

# Greys of known sRGB values, above the horizon in front: for checking how the shader treats colour.
greys = (0, 16, 32, 64, 128, 192, 255)
sw = int(90 * k)
x0 = int(0.5 * W - len(greys) * sw / 2)
y0 = int(0.26 * H)
for i, g in enumerate(greys):
    d.rectangle([x0 + i * sw, y0, x0 + (i + 1) * sw - 1, y0 + sw], fill=(g, g, g))
    d.text((x0 + i * sw + 6 * k, y0 + sw + 4 * k), str(g), font=small, fill=(200, 200, 200))
# Red, green, blue.
for i, c in enumerate(((255, 0, 0), (0, 255, 0), (0, 0, 255))):
    d.rectangle([x0 + i * sw, y0 - sw - int(10 * k), x0 + (i + 1) * sw - 1, y0 - int(10 * k)], fill=c)

d.text((0.5 * W + 4 * sw, y0 - sw), f"{W}x{H}", font=small, fill=(255, 255, 255))
# A fine checker patch, one pixel squares, to judge sharpness.
cx, cy, n = int(0.56 * W), int(0.30 * H), int(64 * k)
px = img.load()
for y in range(cy, cy + n):
    for x in range(cx, cx + n):
        v = 255 if (x + y) % 2 else 0
        px[x, y] = (v, v, v)

if out.lower().endswith(".png"):
    img.save(out, optimize=True)
else:
    img.save(out, quality=90)
print(out, img.size)
