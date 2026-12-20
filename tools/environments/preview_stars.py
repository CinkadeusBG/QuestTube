"""Draws on the PC what the headset would show of a sky and its star file: a look before a headset check.

    python tools/environments/preview_stars.py <picture> <star file> <out.png> [up degrees] [across degrees] [pixels] [turn degrees] [old picture]

A view [across] degrees wide (default 60), looking [up] degrees above the horizon at the front (default 40),
[pixels] square (default 1200: 20 pixels to a degree, about the headset's). The picture is read as the sky
shader reads it and each star is drawn with the arithmetic of questtube_stars.frag, by hand, so this is a
second opinion on the shader's numbers and not a copy of its code path. Give an [old picture] to draw that
alone on the right half, for comparing. Needs Pillow.
"""
import math
import struct
import sys

from PIL import Image

picture, star_file, out = sys.argv[1], sys.argv[2], sys.argv[3]
up = math.radians(float(sys.argv[4]) if len(sys.argv) > 4 else 40)
across = math.radians(float(sys.argv[5]) if len(sys.argv) > 5 else 60)
N = int(sys.argv[6]) if len(sys.argv) > 6 else 1200
turn = math.radians(float(sys.argv[7]) if len(sys.argv) > 7 else 0)
old = sys.argv[8] if len(sys.argv) > 8 else None
HORIZON = (0.0, 0.22)  # the Stars environment's fade
BASE, GROWTH = 0.126, 5.0  # StarPoints.kt

# The view: forward, right and up, looking `up` above the horizon and `turn` to the right of the front.
f = (math.cos(up) * math.sin(turn), math.sin(up), math.cos(up) * math.cos(turn))
r = (math.cos(turn), 0.0, -math.sin(turn))
u = (f[1] * r[2] - f[2] * r[1], f[2] * r[0] - f[0] * r[2], f[0] * r[1] - f[1] * r[0])
u = (-u[0], -u[1], -u[2]) if u[1] < 0 else u
half = math.tan(across / 2)


def smooth(a, b, x):
    t = max(0.0, min(1.0, (x - a) / (b - a)))
    return t * t * (3 - 2 * t)


def sky(img, name):
    src = Image.open(name).convert("RGB")
    W, H = src.size
    sp = src.load()
    px = img.load()
    for y in range(N):
        sy = (1 - 2 * (y + 0.5) / N) * half
        for x in range(N):
            sx = (2 * (x + 0.5) / N - 1) * half
            d = (f[0] + sx * r[0] + sy * u[0], f[1] + sx * r[1] + sy * u[1], f[2] + sx * r[2] + sy * u[2])
            n = math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2])
            d = (d[0] / n, d[1] / n, d[2] / n)
            fx = (math.atan2(d[0], d[2]) / (2 * math.pi) + 0.5) * W - 0.5
            fy = (0.5 - math.asin(d[1]) / math.pi) * H - 0.5
            x0, y0 = math.floor(fx), max(0, min(H - 2, math.floor(fy)))
            ax, ay = fx - x0, max(0.0, min(1.0, fy - y0))
            a, b, c, e = sp[x0 % W, y0], sp[(x0 + 1) % W, y0], sp[x0 % W, y0 + 1], sp[(x0 + 1) % W, y0 + 1]
            k = smooth(HORIZON[0], HORIZON[1], d[1])
            px[x, y] = tuple(int(k * ((a[i] * (1 - ax) + b[i] * ax) * (1 - ay) + (c[i] * (1 - ax) + e[i] * ax) * ay)) for i in range(3))


def stars(img, name):
    data = open(name, "rb").read()
    assert data[:4] == b"QTS1"
    count = struct.unpack_from("<i", data, 4)[0]
    px = img.load()
    acc = {}
    scale = N / (2 * half)
    for s in range(count):
        dx, dy, dz, cr, cg, cb, size = struct.unpack_from("<7f", data, 8 + 28 * s)
        z = dx * f[0] + dy * f[1] + dz * f[2]
        if z < 0.2:
            continue
        cx = (dx * r[0] + dy * r[1] + dz * r[2]) / z * scale + N / 2
        cy = N / 2 - (dx * u[0] + dy * u[1] + dz * u[2]) / z * scale
        h = math.tan(math.radians(BASE * (1 + GROWTH * size))) / z * scale  # the square's half width, pixels
        if cx < -h or cy < -h or cx > N + h or cy > N + h:
            continue
        # 8-bit, square-root coded, as the corners carry it.
        code = [round(math.sqrt(max(0.0, min(1.0, c))) * 255) / 255 for c in (cr, cg, cb)]
        size = round(size * 255) / 255
        width = (1 + 1.5 * size) / (3 * (1 + 5 * size))
        k = smooth(HORIZON[0], HORIZON[1], dy)
        for yy in range(max(0, int(cy - h)), min(N, int(cy + h) + 1)):
            for xx in range(max(0, int(cx - h)), min(N, int(cx + h) + 1)):
                r2 = ((xx + 0.5 - cx) ** 2 + (yy + 0.5 - cy) ** 2) / (h * h)
                edge = max(0.0, 1 - r2)
                light = math.exp(-r2 / (2 * width * width)) * edge + size * 0.35 * edge * edge / (1 + 60 * r2)
                if light * k < 0.002:
                    continue
                t = acc.setdefault((xx, yy), [0.0, 0.0, 0.0])
                for i in range(3):
                    t[i] += code[i] * code[i] * light * k
    for (xx, yy), t in acc.items():
        p = px[xx, yy]
        px[xx, yy] = tuple(min(255, p[i] + int(t[i] * 255)) for i in range(3))
    return count


img = Image.new("RGB", (N, N))
sky(img, picture)
shown = stars(img, star_file)
if old:
    before = Image.new("RGB", (N, N))
    sky(before, old)
    both = Image.new("RGB", (2 * N + 8, N), (60, 60, 60))
    both.paste(img, (0, 0))
    both.paste(before, (N + 8, 0))
    img = both
img.save(out)
print(out, img.size, shown, "stars in the file")
