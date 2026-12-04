#!/usr/bin/env python3
"""Generate multi-size PNG-compressed Windows .ico icon using only Python stdlib."""
import math
import os
import struct
import zlib


def make_png(size: int) -> bytes:
    rows = bytearray()
    cx = (size - 1) / 2.0
    cy = (size - 1) / 2.0
    radius = size * 0.44
    corner = size * 0.24

    for y in range(size):
        rows.append(0)  # PNG filter type 0
        for x in range(size):
            # Rounded-rect signed distance for smooth anti-aliased icon card
            dx = max(abs(x - cx) - (radius - corner), 0.0)
            dy = max(abs(y - cy) - (radius - corner), 0.0)
            dist = math.hypot(dx, dy) - corner
            alpha = max(0.0, min(1.0, 0.8 - dist))

            if alpha <= 0.01:
                rows.extend((0, 0, 0, 0))
                continue

            u = x / max(1, size - 1)
            v = y / max(1, size - 1)
            # Liquid Glass indigo -> cyan gradient
            r = 79 * (1.0 - u) + 6 * u
            g = 70 * (1.0 - u) + 182 * u
            b = 229 * (1.0 - v) + 212 * v

            # Specular top-edge highlight
            if v < 0.22 and dist < -1.0:
                shine = (0.22 - v) * 1.4
                r = min(255.0, r + 90 * shine)
                g = min(255.0, g + 90 * shine)
                b = min(255.0, b + 90 * shine)

            # White compass diamond emblem inside center
            nx = (x - cx) / radius
            ny = (y - cy) / radius
            d_ring = abs(math.hypot(nx, ny) - 0.56)
            in_needle = (abs(nx) * 1.8 + abs(ny) < 0.52) or (abs(ny) * 1.8 + abs(nx) < 0.52)
            if d_ring < 0.075 or in_needle:
                r, g, b = 255.0, 255.0, 255.0

            rows.extend((
                int(max(0, min(255, round(r)))),
                int(max(0, min(255, round(g)))),
                int(max(0, min(255, round(b)))),
                int(max(0, min(255, round(alpha * 255)))),
            ))

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    idat = zlib.compress(bytes(rows), level=9)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")


def write_ico(out_path: str) -> None:
    sizes = [16, 32, 48, 256]
    images = [make_png(s) for s in sizes]
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    header = struct.pack("<HHH", 0, 1, len(sizes))
    offset = 6 + 16 * len(sizes)
    entries = bytearray()
    for s, png in zip(sizes, images):
        dim = 0 if s == 256 else s
        entries.extend(struct.pack("<BBBBHHII", dim, dim, 0, 0, 1, 32, len(png), offset))
        offset += len(png)
    with open(out_path, "wb") as f:
        f.write(header)
        f.write(entries)
        for png in images:
            f.write(png)


if __name__ == "__main__":
    script_dir = os.path.dirname(os.path.abspath(__file__))
    target = os.path.normpath(os.path.join(script_dir, "..", "assets", "app.ico"))
    write_ico(target)
    print(f"Generated {target} ({os.path.getsize(target)} bytes)")
