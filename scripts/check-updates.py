#!/usr/bin/env python3
"""Lists every library, plugin and the Gradle version that has a newer stable release.

Usage: python3 scripts/check-updates.py    (exit code 1 when something is out of date)
"""
import concurrent.futures
import json
import re
import sys
import tomllib
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
REPOSITORIES = (
    "https://dl.google.com/dl/android/maven2/",
    "https://repo1.maven.org/maven2/",
    "https://plugins.gradle.org/m2/",
)
STABLE = re.compile(r"\d+(\.\d+)*(-jre)?")


def fetch(url):
    with urllib.request.urlopen(url, timeout=20) as answer:
        return answer.read()


def number(version):
    return [int(part) for part in re.findall(r"\d+", version)]


def catalog():
    data = tomllib.loads((ROOT / "gradle/libs.versions.toml").read_text(encoding="utf-8"))

    def version(entry):
        value = entry.get("version")
        return data["versions"][value["ref"]] if isinstance(value, dict) else value

    used = {(it["group"], it["name"]): version(it) for it in data["libraries"].values()}
    used |= {(it["id"], it["id"] + ".gradle.plugin"): version(it) for it in data["plugins"].values()}
    return {key: value for key, value in used.items() if value}


def newest(key):
    group, name = key
    found = []
    for repository in REPOSITORIES:
        try:
            tree = ET.fromstring(fetch(f"{repository}{group.replace('.', '/')}/{name}/maven-metadata.xml"))
        except (OSError, ET.ParseError):
            continue
        found += [it.text for it in tree.iter("version") if STABLE.fullmatch(it.text or "")]
    return max(found, key=number, default=None)


def main():
    used = catalog()
    old = unknown = 0
    with concurrent.futures.ThreadPoolExecutor(6) as pool:
        for (group, name), latest in zip(used, pool.map(newest, used)):
            now = used[(group, name)]
            if latest is None:
                unknown += 1
                print(f"?  {group}:{name} {now} (no list of versions found)")
            elif number(latest) > number(now):
                old += 1
                print(f"!  {group}:{name} {now} -> {latest}")
    wrapper = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text(encoding="utf-8")
    gradle = re.search(r"gradle-([\d.]+)-", wrapper).group(1)
    latest = json.loads(fetch("https://services.gradle.org/versions/current"))["version"]
    if number(latest) > number(gradle):
        old += 1
        print(f"!  Gradle {gradle} -> {latest}")
    print(f"{len(used) + 1} checked, {old} out of date, {unknown} unknown")
    return 1 if old else 0


if __name__ == "__main__":
    sys.exit(main())
