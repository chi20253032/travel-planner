#!/usr/bin/env python3
"""Packs the icon of the app, the same as on the phone, into one Windows .ico file. Standard library only."""
import pathlib
import struct

ROOT = pathlib.Path(__file__).resolve().parents[2]
SIZES = [16, 24, 32, 48, 64, 128, 256]


def main() -> None:
    images = [(ROOT / f"desktopApp/src/main/resources/icon/icon-{size}.png").read_bytes() for size in SIZES]
    header = struct.pack("<HHH", 0, 1, len(SIZES))
    offset = len(header) + 16 * len(SIZES)
    entries = b""
    for size, png in zip(SIZES, images):
        entries += struct.pack("<BBBBHHII", size % 256, size % 256, 0, 0, 1, 32, len(png), offset)
        offset += len(png)
    out = ROOT / "desktop/assets/app.ico"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(header + entries + b"".join(images))
    print(f"Wrote {out} ({out.stat().st_size} bytes)")


if __name__ == "__main__":
    main()
