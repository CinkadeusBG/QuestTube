"""Makes the Stars backdrop: a night sky of our own, in two parts.

    python tools/environments/make_stars.py [width] [picture file] [star file]

- The picture (stars.jpg, equirectangular): what is soft. The band of faint light and a dust of stars too
  faint to pick out. Its centre column is the front (behind the screen); the band arcs over it.
- The star file (stars.bin, see starfile.py): every star you could pick out, above the horizon. The app
  draws each as a point of light at the display's own sharpness (StarPoints.kt). A 4096-wide picture has
  about 11 pixels to a degree, half what the headset shows, so stars in the picture came out soft.

Everything comes from this script and a fixed seed: no catalogue, no photograph, nothing to credit.
Needs only Pillow. Takes a minute or two.
"""
import math
import random
import sys
from array import array

from PIL import Image

from starfile import write as write_stars

W = int(sys.argv[1]) if len(sys.argv) > 1 else 4096
H = W // 2
OUT = sys.argv[2] if len(sys.argv) > 2 else "app/src/main/assets/environments/stars.jpg"
STARS_OUT = sys.argv[3] if len(sys.argv) > 3 else "app/src/main/assets/environments/stars.bin"
SEED = 20261219
rng = random.Random(SEED)
K = W / 4096

# The band's pole: the band is the great circle of directions at right angles to it. With this pole it
# crosses the front about 54 degrees up, leaning to one side.
POLE = (0.33, 0.55, -0.77)
_n = math.sqrt(sum(c * c for c in POLE))
POLE = tuple(c / _n for c in POLE)


def direction(u, v):
    """Picture coordinates (0..1) to a direction: x right, y up, z front."""
    lon = (u - 0.5) * 2 * math.pi
    lat = (0.5 - v) * math.pi
    return (math.cos(lat) * math.sin(lon), math.sin(lat), math.cos(lat) * math.cos(lon))


def place(d):
    """A direction to pixel coordinates."""
    lon = math.atan2(d[0], d[2])
    lat = math.asin(max(-1.0, min(1.0, d[1])))
    return ((lon / (2 * math.pi) + 0.5) * W, (0.5 - lat / math.pi) * H)


# ---- Smooth noise on the sphere, so the band has no seam ----
def _hash(ix, iy, iz):
    h = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + SEED) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def noise(x, y, z):
    ix, iy, iz = math.floor(x), math.floor(y), math.floor(z)
    fx, fy, fz = x - ix, y - iy, z - iz
    fx, fy, fz = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy), fz * fz * (3 - 2 * fz)

    def lerp(a, b, t):
        return a + (b - a) * t

    return lerp(
        lerp(lerp(_hash(ix, iy, iz), _hash(ix + 1, iy, iz), fx), lerp(_hash(ix, iy + 1, iz), _hash(ix + 1, iy + 1, iz), fx), fy),
        lerp(lerp(_hash(ix, iy, iz + 1), _hash(ix + 1, iy, iz + 1), fx), lerp(_hash(ix, iy + 1, iz + 1), _hash(ix + 1, iy + 1, iz + 1), fx), fy),
        fz,
    )


def fbm(d, scale, octaves=5):
    total, amp, norm = 0.0, 1.0, 0.0
    for _ in range(octaves):
        total += amp * noise(d[0] * scale + 11.3, d[1] * scale + 5.7, d[2] * scale + 2.9)
        norm += amp
        amp *= 0.5
        scale *= 2.03
    return total / norm


def band(d):
    """How much of the band's light this direction has, 0..1."""
    off = d[0] * POLE[0] + d[1] * POLE[1] + d[2] * POLE[2]  # sine of the angle from the band's middle
    core = math.exp(-(off / 0.16) ** 2)
    wide = math.exp(-(off / 0.42) ** 2)
    cloud = fbm(d, 3.0)
    lanes = fbm(d, 7.0, 4)
    dust = max(0.0, min(1.0, (lanes - 0.42) * 4.0))  # dark lanes through the middle
    return max(0.0, core * (0.35 + 0.9 * cloud) * (1.0 - 0.75 * dust * core) + 0.18 * wide * cloud)


# ---- The band, drawn small and enlarged: it is soft, so nothing is lost ----
LW, LH = 768, 384
low = Image.new("RGB", (LW, LH))
lp = low.load()
for y in range(LH):
    for x in range(LW):
        d = direction((x + 0.5) / LW, (y + 0.5) / LH)
        b = band(d)
        warm = fbm(d, 2.0, 3)
        # Faint: at its brightest the band is a dim grey with a little warmth in the middle.
        lp[x, y] = (int(min(255, b * (30 + 10 * warm))), int(min(255, b * 30)), int(min(255, b * (34 - 6 * warm))))
big = low.resize((W, H), Image.BICUBIC)

# ---- Stars, added in light: 16 bits a channel while they pile up ----
R = array("H", bytes(2 * W * H))
G = array("H", bytes(2 * W * H))
B = array("H", bytes(2 * W * H))
TINTS = (
    ((0.75, 0.85, 1.00), 0.18),  # blue-white
    ((1.00, 1.00, 1.00), 0.42),  # white
    ((1.00, 0.95, 0.82), 0.25),  # yellow-white
    ((1.00, 0.82, 0.62), 0.12),  # orange
    ((1.00, 0.68, 0.50), 0.03),  # red
)


def tint():
    r = rng.random()
    for colour, share in TINTS:
        if r < share:
            return colour
        r -= share
    return TINTS[1][0]


def splat(px, py, lat, flux, sigma, colour):
    """Adds a soft round star. Near the poles it is drawn wider, so it is round in the sky."""
    stretch = min(1.0 / max(math.cos(lat), 0.02), 40.0)
    ry = max(1, int(math.ceil(sigma * 3)))
    rx = max(1, int(math.ceil(sigma * 3 * stretch)))
    x0, y0 = int(px), int(py)
    for yy in range(y0 - ry, y0 + ry + 1):
        if yy < 0 or yy >= H:
            continue
        dy = (yy + 0.5 - py) / sigma
        for xx in range(x0 - rx, x0 + rx + 1):
            dx = (xx + 0.5 - px) / (sigma * stretch)
            a = flux * math.exp(-0.5 * (dx * dx + dy * dy))
            if a < 0.002:
                continue
            i = yy * W + (xx % W)
            R[i] = min(65535, R[i] + int(a * colour[0] * 65535))
            G[i] = min(65535, G[i] + int(a * colour[1] * 65535))
            B[i] = min(65535, B[i] + int(a * colour[2] * 65535))


def random_direction():
    y = rng.uniform(-1, 1)
    lon = rng.uniform(-math.pi, math.pi)
    r = math.sqrt(1 - y * y)
    return (r * math.sin(lon), y, r * math.cos(lon))


# ---- Dust: stars too faint and too many to pick out. In the picture, where being soft suits them. ----
dust = 0
target = int(90000 * K * K)
while dust < target:
    d = random_direction()
    if rng.random() > 0.10 + 0.90 * min(1.0, band(d) * 1.3):
        continue
    px, py = place(d)
    splat(px, py, math.asin(d[1]), rng.uniform(0.02, 0.07), 0.5 * K, tint())
    dust += 1

# ---- Stars you can pick out: points of light, written to the star file ----
points = []


def point(d, light, size, colour):
    """Kept if it is above the horizon: the app shows nothing lower."""
    if d[1] > 0.0:
        points.append((d, (colour[0] * light, colour[1] * light, colour[2] * light), size))


# Faint ones: many, thicker along the band, most of them near the dim end.
made = 0
while made < 56000:
    d = random_direction()
    if rng.random() > 0.22 + 0.78 * min(1.0, band(d) * 1.3):
        continue
    point(d, 0.10 + 0.30 * rng.random() ** 1.8, 0.0, tint())
    made += 1
# Brighter ones, anywhere: fewer as they get brighter, and larger as they do. A point can only be so
# bright, so past that a brighter star has to be a wider one.
for _ in range(5200):
    m = rng.random() ** 2.6
    point(random_direction(), 0.45 + 0.55 * m, 0.06 + 0.5 * m ** 0.8, tint())
# The brightest few dozen, with a soft glow round each.
for _ in range(60):
    point(random_direction(), 1.0, rng.uniform(0.6, 1.0), tint())
write_stars(STARS_OUT, points)

img = Image.new("RGB", (W, H))
out = img.load()
bp = big.load()
for y in range(H):
    row = y * W
    for x in range(W):
        i = row + x
        b = bp[x, y]
        # The sky's own colour: almost black, a breath of blue.
        out[x, y] = (
            min(255, 1 + b[0] + (R[i] >> 8)),
            min(255, 2 + b[1] + (G[i] >> 8)),
            min(255, 4 + b[2] + (B[i] >> 8)),
        )
img.save(OUT, quality=93, subsampling=0)
print(OUT, img.size, "dust", dust)
print(STARS_OUT, len(points), "stars above the horizon")
