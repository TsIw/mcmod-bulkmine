#!/usr/bin/env bash
# Builds the mod jar of every Minecraft version and loader (or of the ones
# given as arguments) and collects them in dist/<version>/, named
# bulkmine-<version>+<loader>-<minecraft>.jar.
#
#   tools/buildall.sh                every build in settings.gradle.kts
#   tools/buildall.sh 1.20.1-forge   just that one
#
# Runs no tests: build.bat runs them first. The version comes from [mod]
# version in stonecutter.properties.toml.
set -u
cd "$(dirname "$0")/.."

version=$(sed -n '/^\[mod\]/,/^\[/{s/^version = "\(.*\)"/\1/p}' stonecutter.properties.toml)
if [ -z "$version" ]; then
	echo "[buildall] no [mod] version in stonecutter.properties.toml" >&2
	exit 1
fi

if [ $# -gt 0 ]; then
	nodes=("$@")
else
	mapfile -t nodes < <(ls -d versions/*/ | xargs -n1 basename | sort -V)
fi

tasks=()
for node in "${nodes[@]}"; do
	rm -rf "versions/$node/build/libs"
	tasks+=(":$node:assemble")
done

mkdir -p build/testall
log="build/testall/buildall.log"
echo "[buildall] BulkMine $version: building ${#nodes[@]} jars..."
if ! ./gradlew "${tasks[@]}" --parallel --console=plain > "$log" 2>&1; then
	echo "[buildall] gradle FAILED -- see $log" >&2
	exit 1
fi

out="dist/$version"
mkdir -p "$out"
missing=0
for node in "${nodes[@]}"; do
	loader=${node##*-}
	minecraft=${node%-*}
	jar="versions/$node/build/libs/bulkmine-$version+$loader-$minecraft.jar"
	if [ -f "$jar" ]; then
		cp "$jar" "$out/"
	else
		echo "[buildall] $node: no $jar" >&2
		missing=$((missing + 1))
	fi
done

if [ $missing -gt 0 ]; then
	echo "[buildall] $missing jars missing" >&2
	exit 1
fi
echo "[buildall] done -- ${#nodes[@]} jars in $out"
