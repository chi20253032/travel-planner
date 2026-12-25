#!/usr/bin/env python3
"""Brings data-patch/manifest.json in line with the packs: sizes, SHA-256 and, for changed packs, the revision.

Usage: python3 scripts/update-data-patch.py 2026.12.25.1
"""
import hashlib
import json
import pathlib
import re
import sys

root = pathlib.Path(__file__).resolve().parent.parent / "data-patch"
if len(sys.argv) != 2 or not re.fullmatch(r"\d{4}\.\d{2}\.\d{2}\.\d+", sys.argv[1]):
    sys.exit(__doc__)
revision = sys.argv[1]
manifest_file = root / "manifest.json"
manifest = json.loads(manifest_file.read_text("utf-8"))
for pack in manifest["packs"]:
    file = root / pack["path"]
    if hashlib.sha256(file.read_bytes()).hexdigest() == pack["sha256"]:
        continue
    content = json.loads(file.read_text("utf-8"))
    content["revision"] = revision
    data = (json.dumps(content, ensure_ascii=False, indent=2) + "\n").encode("utf-8")
    file.write_bytes(data)
    pack.update(revision=revision, sizeBytes=len(data), sha256=hashlib.sha256(data).hexdigest())
    print("changed:", pack["id"], len(data), "bytes")
manifest["dataRevision"] = revision
manifest["updatedAtIso"] = "-".join(revision.split(".")[:3]) + "T00:00:00Z"
manifest_file.write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", "utf-8")
