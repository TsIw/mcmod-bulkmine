#!/usr/bin/env bash
# Runs a command with the game clients of the given builds muted, then puts
# their settings back. The test clients share versions/<node>/run with
# gradlew runClient, so the volume is turned down in that folder's
# options.txt for the run only, not in the game's code (where a saved
# setting would mute ordinary play too).
#
#   tools/quietclient.sh 26.2-fabric 1.20.1-forge -- ./gradlew ...
set -u
cd "$(dirname "$0")/.."

nodes=()
while [ $# -gt 0 ] && [ "$1" != "--" ]; do
	nodes+=("$1")
	shift
done
[ "${1:-}" = "--" ] && shift

for node in "${nodes[@]}"; do
	dir="versions/$node/run"
	mkdir -p "$dir"
	options="$dir/options.txt"
	if [ -f "$options" ]; then
		cp "$options" "$options.quietclient"
		if grep -q '^soundCategory_master:' "$options"; then
			sed -i 's/^soundCategory_master:.*/soundCategory_master:0.0/' "$options"
		else
			echo 'soundCategory_master:0.0' >> "$options"
		fi
	else
		# None yet: the game fills in the rest, and the file goes again after.
		echo 'soundCategory_master:0.0' > "$options"
		: > "$options.quietclient-new"
	fi
done

restore() {
	for node in "${nodes[@]}"; do
		options="versions/$node/run/options.txt"
		if [ -f "$options.quietclient" ]; then
			mv -f "$options.quietclient" "$options"
		elif [ -f "$options.quietclient-new" ]; then
			rm -f "$options" "$options.quietclient-new"
		fi
	done
}
trap restore EXIT

"$@"
