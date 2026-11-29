#!/usr/bin/env python3
"""Which builds share a jar, and collecting the jars into dist/.

Builds of one loader whose mod.mc_compat in stonecutter.properties.toml is
the same form a group: they compile to the same classes, so one jar serves
them all. Every build is still made and tested on its own; this only decides
what gets shipped.

    python tools/jargroups.py collect <out-dir> [node...]
        copies one jar per group from versions/<node>/build/libs/ into
        <out-dir>, after checking that the jars of a group are identical.
        A group of one is named bulkmine-<v>+<loader>-<mc>.jar, a larger one
        bulkmine-<v>+<loader>-<first>-<last>.jar.

    python tools/jargroups.py list
        prints the groups.

Standard library only; tools/curseforge_upload.py imports it too.
"""

import shutil
import sys
import tomllib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOADERS = ("fabric", "neoforge", "forge")


def log(message: str) -> None:
	print(message, flush=True)


def vkey(mc: str) -> tuple[int, ...]:
	return tuple(int(p) for p in mc.split("."))


def properties() -> dict:
	with open(ROOT / "stonecutter.properties.toml", "rb") as f:
		return tomllib.load(f)


def mod_version() -> str:
	return properties()["mod"]["version"]


def all_nodes() -> list[str]:
	return [d.name for d in (ROOT / "versions").iterdir() if d.is_dir() and "-" in d.name]


def groups(nodes: list[str] | None = None) -> list[tuple[str, list[str]]]:
	"""(loader, [minecraft...]) per jar, oldest first within each loader."""
	props = properties()
	by_loader: dict[str, list[str]] = {}
	for node in nodes or all_nodes():
		mc, loader = node.rsplit("-", 1)
		by_loader.setdefault(loader, []).append(mc)

	result = []
	for loader in LOADERS:
		mcs = sorted(by_loader.get(loader, []), key=vkey)
		current: list[str] = []
		current_range = None
		for mc in mcs:
			compat = props[loader][mc]["mod"]["mc_compat"]
			if compat == current_range:
				current.append(mc)
			else:
				if current:
					result.append((loader, current))
				current, current_range = [mc], compat
		if current:
			result.append((loader, current))

	# A range shared by builds that are not next to each other would ship one
	# jar for versions it skips over.
	seen: dict[tuple[str, str], int] = {}
	for loader, mcs in result:
		key = (loader, props[loader][mcs[0]]["mod"]["mc_compat"])
		seen[key] = seen.get(key, 0) + 1
	split = [k for k, n in seen.items() if n > 1]
	if split:
		sys.exit(f"these ranges are shared by builds that are not neighbours: {split}")
	return result


def jar_name(version: str, loader: str, mcs: list[str]) -> str:
	label = mcs[0] if len(mcs) == 1 else f"{mcs[0]}-{mcs[-1]}"
	return f"bulkmine-{version}+{loader}-{label}.jar"


def built_jar(version: str, loader: str, mcs: list[str], mc: str) -> Path:
	"""Every build of a group names its jar after the group (stonecutter.gradle.kts)."""
	return ROOT / "versions" / f"{mc}-{loader}" / "build" / "libs" / jar_name(version, loader, mcs)


def contents(jar: Path) -> dict[str, bytes]:
	"""The jar's files, minus the manifest. Text line endings are evened out:
	the build Stonecutter treats as active reads src/ (LF), the others read
	their generated copy (CRLF)."""
	out = {}
	with zipfile.ZipFile(jar) as z:
		for name in z.namelist():
			if name.endswith("/") or name == "META-INF/MANIFEST.MF":
				continue
			data = z.read(name)
			if not name.endswith(".class") and not name.endswith(".png"):
				data = data.replace(b"\r\n", b"\n")
			out[name] = data
	return out


def differences(a: dict[str, bytes], b: dict[str, bytes]) -> list[str]:
	return sorted(n for n in set(a) | set(b) if a.get(n) != b.get(n))


def collect(out: Path, nodes: list[str] | None) -> int:
	version = mod_version()
	out.mkdir(parents=True, exist_ok=True)
	for old in out.glob(f"bulkmine-{version}+*.jar"):
		old.unlink()

	failures = 0
	shipped = 0
	for loader, mcs in groups(nodes):
		jars = [built_jar(version, loader, mcs, mc) for mc in mcs]
		missing = [j for j in jars if not j.is_file()]
		if missing:
			for j in missing:
				log(f"[collect] missing {j.relative_to(ROOT)}")
			failures += len(missing)
			continue
		first = contents(jars[0])
		for mc, jar in zip(mcs[1:], jars[1:]):
			diff = differences(first, contents(jar))
			if diff:
				log(f"[collect] {loader} {mcs[0]} and {mc} share a range but their jars differ: "
						f"{', '.join(diff[:5])}{' ...' if len(diff) > 5 else ''}")
				log(f"[collect]   split the group in stonecutter.properties.toml")
				failures += 1
		name = jar_name(version, loader, mcs)
		shutil.copyfile(jars[0], out / name)
		shipped += 1
		if len(mcs) > 1:
			log(f"[collect] {name}  ({', '.join(mcs)})")
	log(f"[collect] {shipped} jars in {out}")
	return 1 if failures else 0


def main() -> None:
	if len(sys.argv) >= 2 and sys.argv[1] == "list":
		version = mod_version()
		for loader, mcs in groups():
			log(f"{jar_name(version, loader, mcs):48} {', '.join(mcs)}")
		return
	if len(sys.argv) >= 3 and sys.argv[1] == "collect":
		sys.exit(collect(Path(sys.argv[2]), sys.argv[3:] or None))
	sys.exit(__doc__)


if __name__ == "__main__":
	main()
