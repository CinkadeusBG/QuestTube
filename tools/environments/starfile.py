"""Writes a star file: the stars the app draws as points of light (StarPoints.kt reads it).

Little-endian: b"QTS1", a count, then for each star seven 32-bit floats: its direction (x right, y up,
z front, length 1), its colour at its brightest (red, green, blue, 0..1, not gamma-coded) and its size
(0 = an ordinary star, 1 = the largest, with a glow round it).
"""
import math
import struct


def direction(lon_degrees, lat_degrees):
    """Longitude 0 is the front, 90 the right; latitude 0 is the horizon, 90 straight up."""
    lon, lat = math.radians(lon_degrees), math.radians(lat_degrees)
    return (math.cos(lat) * math.sin(lon), math.sin(lat), math.cos(lat) * math.cos(lon))


def write(path, stars):
    """stars: (direction, (red, green, blue), size) each."""
    with open(path, "wb") as f:
        f.write(b"QTS1")
        f.write(struct.pack("<i", len(stars)))
        for d, colour, size in stars:
            f.write(struct.pack("<7f", d[0], d[1], d[2], colour[0], colour[1], colour[2], size))
