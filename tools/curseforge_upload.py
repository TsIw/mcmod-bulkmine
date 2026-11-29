#!/usr/bin/env python3
"""Uploads every jar in dist/<version>/ to the BulkMine CurseForge project.

    python tools/curseforge_upload.py            list what would be uploaded (offline)
    python tools/curseforge_upload.py --check    also resolve every tag against CurseForge
    python tools/curseforge_upload.py --upload   upload for real

    --only <text>   only jars whose name contains <text> (e.g. --only fabric-1.21)

Needs two environment variables for --check and --upload:

    CURSEFORGE_TOKEN       an API token from https://legacy.curseforge.com/account/api-tokens
    CURSEFORGE_PROJECT_ID  the number under "Project ID" on the project page

The version comes from [mod] version in stonecutter.properties.toml and the
changelog from curseforge/changelog.md, so nothing here changes per release.
Each jar is tagged with its loader, every Minecraft version it serves (see
tools/jargroups.py), its Java version and both sides; Fabric jars also
declare Fabric API as required. The Forge jar for 1.20.1 is tagged NeoForge
too, since it runs there as is.

Uploads are recorded in build/curseforge/uploaded-<version>.txt, so running
--upload again after a failure only sends what is still missing.

Standard library only. Progress goes to stdout as it happens.
"""

import argparse
import json
import os
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

import jargroups

API = "https://minecraft.curseforge.com/api"
ROOT = Path(__file__).resolve().parent.parent
LOADER_NAMES = {"fabric": "Fabric", "neoforge": "NeoForge", "forge": "Forge"}


def log(message: str) -> None:
	print(message, flush=True)


def mod_version() -> str:
	return jargroups.mod_version()


def java_for(mc: str) -> int:
	parts = tuple(int(p) for p in mc.split("."))
	if parts[0] >= 26:
		return 25
	if parts >= (1, 20, 5):
		return 21
	return 17


def plan(version: str, only: str | None, folder: Path) -> list[dict]:
	if not folder.is_dir():
		sys.exit(f"{folder} does not exist -- run build.bat (or tools/buildall.sh) first")

	entries = []
	for loader, mcs in jargroups.groups():
		jar = folder / jargroups.jar_name(version, loader, mcs)
		if only and only not in jar.name:
			continue
		if not jar.is_file():
			sys.exit(f"{jar} is missing -- run build.bat (or tools/buildall.sh) first")
		loaders = [LOADER_NAMES[loader]]
		if loader == "forge" and "1.20.1" in mcs:
			loaders.append("NeoForge")
		label = mcs[0] if len(mcs) == 1 else f"{mcs[0]}–{mcs[-1]}"
		entries.append({
			"path": jar,
			"display": f"BulkMine {version} ({LOADER_NAMES[loader]} {label})",
			"mcs": mcs,
			"loaders": loaders,
			"java": f"Java {java_for(mcs[0])}",
			"fabric": loader == "fabric",
		})
	if not entries:
		sys.exit("no jars matched")
	# Oldest Minecraft first, so the newest version ends up as the project's
	# latest file.
	entries.sort(key=lambda e: (jargroups.vkey(e["mcs"][-1]), e["loaders"][0]))
	return entries


def request(method: str, url: str, token: str, body: bytes | None = None, headers: dict | None = None):
	req = urllib.request.Request(url, data=body, method=method)
	req.add_header("X-Api-Token", token)
	req.add_header("User-Agent", "bulkmine-release-script")
	for key, value in (headers or {}).items():
		req.add_header(key, value)
	try:
		with urllib.request.urlopen(req, timeout=120) as resp:
			text = resp.read().decode("utf-8", "replace")
			try:
				return json.loads(text)
			except json.JSONDecodeError:
				raise SystemExit(
					f"{method} {url}: HTTP {resp.status} but not JSON "
					f"(final URL {resp.url}): {text[:300]!r}") from None
	except urllib.error.HTTPError as e:
		detail = e.read().decode("utf-8", "replace")
		raise SystemExit(f"{method} {url} failed: HTTP {e.code} {detail}") from None


class Tags:
	"""CurseForge's game-version ids, looked up by kind and name."""

	def __init__(self, token: str):
		types = request("GET", f"{API}/game/version-types", token)
		versions = request("GET", f"{API}/game/versions", token)
		slug_of = {t["id"]: t["slug"] for t in types}
		self.by_kind: dict[str, dict[str, int]] = {}
		for v in versions:
			slug = slug_of.get(v["gameVersionTypeID"], "")
			kind = "minecraft" if slug.startswith("minecraft-") else slug
			self.by_kind.setdefault(kind, {})[v["name"]] = v["id"]

	def find(self, kind: str, name: str) -> int | None:
		return self.by_kind.get(kind, {}).get(name)

	def resolve(self, entry: dict) -> tuple[list[int], list[str]]:
		wanted = [("minecraft", mc) for mc in entry["mcs"]]
		wanted += [("modloader", name) for name in entry["loaders"]]
		wanted += [("java", entry["java"]), ("environment", "Client"), ("environment", "Server")]
		ids, missing = [], []
		for kind, name in wanted:
			found = self.find(kind, name)
			if found is None:
				missing.append(f"{kind}:{name}")
			else:
				ids.append(found)
		return ids, missing


def multipart(fields: dict[str, str], file_field: str, path: Path) -> tuple[bytes, str]:
	boundary = uuid.uuid4().hex
	parts = []
	for name, value in fields.items():
		parts.append(
			f"--{boundary}\r\nContent-Disposition: form-data; name=\"{name}\"\r\n\r\n{value}\r\n".encode("utf-8"))
	parts.append(
		f"--{boundary}\r\nContent-Disposition: form-data; name=\"{file_field}\"; filename=\"{path.name}\"\r\n"
		f"Content-Type: application/java-archive\r\n\r\n".encode("utf-8"))
	parts.append(path.read_bytes())
	parts.append(f"\r\n--{boundary}--\r\n".encode("utf-8"))
	return b"".join(parts), f"multipart/form-data; boundary={boundary}"


def main() -> None:
	parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
	mode = parser.add_mutually_exclusive_group()
	mode.add_argument("--check", action="store_true", help="resolve tags against CurseForge, upload nothing")
	mode.add_argument("--upload", action="store_true", help="upload for real")
	parser.add_argument("--only", help="only jars whose file name contains this")
	parser.add_argument("--dist", type=Path, help="folder of the jars (default dist/<version>)")
	args = parser.parse_args()
	# The changelog is bilingual; a Windows console defaults to cp932.
	sys.stdout.reconfigure(encoding="utf-8")

	version = mod_version()
	entries = plan(version, args.only, args.dist or ROOT / "dist" / version)
	changelog_file = ROOT / "curseforge" / "changelog.md"
	changelog = changelog_file.read_text(encoding="utf-8").strip()

	log(f"BulkMine {version}: {len(entries)} jar(s)")
	for e in entries:
		extra = " + requires Fabric API" if e["fabric"] else ""
		log(f"  {e['path'].name:46} {', '.join(e['mcs']):30} {'/'.join(e['loaders']):16} {e['java']}{extra}")
	log(f"changelog ({changelog_file.relative_to(ROOT)}):\n{changelog}")

	if not (args.check or args.upload):
		log("\n(dry run -- add --check to resolve tags, --upload to send)")
		return

	token = os.environ.get("CURSEFORGE_TOKEN")
	project = os.environ.get("CURSEFORGE_PROJECT_ID")
	if not token or not project:
		sys.exit("set CURSEFORGE_TOKEN and CURSEFORGE_PROJECT_ID first")
	if not project.isdigit():
		sys.exit("CURSEFORGE_PROJECT_ID must be the project's number (\"Project ID\" on the project page), "
				f"not its name -- got \"{project}\"")

	log("\nfetching CurseForge's version tags...")
	tags = Tags(token)
	resolved = []
	problems = False
	for e in entries:
		ids, missing = tags.resolve(e)
		if missing:
			problems = True
			log(f"  {e['path'].name}: no CurseForge tag for {', '.join(missing)}")
		resolved.append((e, ids))
	if problems:
		sys.exit("some tags could not be found -- nothing was uploaded")
	log("  every tag found")
	if args.check:
		return

	record = ROOT / "build" / "curseforge" / f"uploaded-{version}.txt"
	record.parent.mkdir(parents=True, exist_ok=True)
	done = set(record.read_text(encoding="utf-8").split()) if record.exists() else set()

	for i, (e, ids) in enumerate(resolved, 1):
		name = e["path"].name
		if name in done:
			log(f"[{i}/{len(resolved)}] {name}: already uploaded, skipping")
			continue
		metadata = {
			"changelog": changelog,
			"changelogType": "markdown",
			"displayName": e["display"],
			"gameVersions": ids,
			"releaseType": "release",
		}
		if e["fabric"]:
			metadata["relations"] = {"projects": [{"slug": "fabric-api", "type": "requiredDependency"}]}
		body, content_type = multipart({"metadata": json.dumps(metadata)}, "file", e["path"])
		log(f"[{i}/{len(resolved)}] uploading {name}...")
		result = request("POST", f"{API}/projects/{project}/upload-file", token, body, {"Content-Type": content_type})
		log(f"[{i}/{len(resolved)}] {name}: file id {result.get('id')}")
		with open(record, "a", encoding="utf-8") as f:
			f.write(name + "\n")

	log(f"\ndone -- {len(resolved)} jar(s) on CurseForge")


if __name__ == "__main__":
	main()
