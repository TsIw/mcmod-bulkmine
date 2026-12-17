#!/usr/bin/env python3
"""Makes the description to paste into CurseForge from curseforge/description.md.

    python tools/curseforge_description.py

curseforge/description.md links its images as screenshots/<file>, so it
previews with the pictures in any Markdown viewer (VS Code, GitHub). For the
project page each image is first uploaded to the CurseForge gallery; its
address there goes in curseforge/image-urls.txt. This swaps the local links
for those addresses and writes build/curseforge/description.md, ready to
paste.

It stops, changing nothing, if an image in the description has no address
yet, does not exist, or is over CurseForge's 2 MB limit. Standard library only.
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "curseforge" / "description.md"
SHOTS = ROOT / "curseforge" / "screenshots"
URLS = ROOT / "curseforge" / "image-urls.txt"
TARGET = ROOT / "build" / "curseforge" / "description.md"
LIMIT = 2 * 1024 * 1024
LINK = re.compile(r"\]\(screenshots/([^)\s]+)\)")


def read_urls():
    urls = {}
    for line in URLS.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        parts = line.split()
        if len(parts) >= 2:
            urls[parts[0]] = parts[1]
    return urls


def main():
    text = SOURCE.read_text(encoding="utf-8")
    urls = read_urls()
    used = sorted(set(LINK.findall(text)))
    problems = []
    for name in used:
        image = SHOTS / name
        if not image.is_file():
            problems.append(f"{name}: not in curseforge/screenshots/")
        elif image.stat().st_size > LIMIT:
            problems.append(f"{name}: {image.stat().st_size // 1024} KB, over the 2 MB limit")
        if name not in urls:
            problems.append(f"{name}: no gallery address in curseforge/image-urls.txt yet")
    for name in used:
        print(f"[image] {name:24} {urls.get(name, '(no address)')}")
    if problems:
        print("\nNot written:")
        for problem in problems:
            print("  - " + problem)
        sys.exit(1)

    post = LINK.sub(lambda m: "](" + urls[m.group(1)] + ")", text)
    TARGET.parent.mkdir(parents=True, exist_ok=True)
    TARGET.write_text(post, encoding="utf-8", newline="\n")
    print(f"\nWrote {TARGET.relative_to(ROOT)}: paste it into the project description (Markdown).")


if __name__ == "__main__":
    main()
