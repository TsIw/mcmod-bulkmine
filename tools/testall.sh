#!/usr/bin/env bash
# Runs the game tests of every Minecraft version and loader (or of the ones
# given as arguments, e.g. 26.2-fabric 26.2-forge) and prints a line per
# build from its test report.
#
#   tools/testall.sh                 every build in settings.gradle.kts,
#                                    SERVERS of them at once (default 10)
#   tools/testall.sh 26.2-neoforge   just that one
#   tools/testall.sh --client [...]  the client smoke test instead. Opens a
#                                    Minecraft window per build, CLIENTS of
#                                    them at once (default 6)
set -u
cd "$(dirname "$0")/.."

client=false
if [ "${1:-}" = --client ]; then
	client=true
	shift
fi

if [ $# -gt 0 ]; then
	nodes=("$@")
else
	mapfile -t nodes < <(ls -d versions/*/ | xargs -n1 basename | sort -V)
fi

mkdir -p build/testall
summary=()

if $client; then
	# One Gradle call runs every client, CLIENTS at a time. Each writes PASS or
	# FAIL and the reason to its build/bulkmine-client.txt (ClientDriver, or
	# ClientSmokeTest where Fabric's own client test API runs it), since one
	# call has one exit code for all of them. Each client gives up on its own
	# after a few minutes; the whole call is cut off after three hours.
	tasks=()
	for node in "${nodes[@]}"; do
		rm -f "versions/$node/build/bulkmine-client.txt"
		rm -rf "versions/$node/run/screenshots"
		case "$node" in
			*-forge) tasks+=(":$node:runClient") ;;
			*) tasks+=(":$node:runClientGametest") ;;
		esac
	done
	log="build/testall/client.log"
	# Muted for the run: tools/quietclient.sh.
	tools/quietclient.sh "${nodes[@]}" -- timeout 10800 ./gradlew "${tasks[@]}" -PclientTest --parallel --max-workers="${CLIENTS:-6}" --continue \
		--console=plain > "$log" 2>&1
	code=$?
	for node in "${nodes[@]}"; do
		result="versions/$node/build/bulkmine-client.txt"
		if [ -f "$result" ]; then
			line="$node client: $(cat "$result")"
			count=$(ls "versions/$node/run/screenshots" 2>/dev/null | wc -l)
			[ "$count" -gt 0 ] && line="$line, $count screenshots"
		else
			line="$node client: NO RESULT (gradle exit $code) -- see $log"
		fi
		echo "$line"
		summary+=("$line")
	done
	printf '%s\n' "${summary[@]}" > build/testall/client-summary.txt
	exit 0
fi

# One Gradle call runs every build's game test server, SERVERS at a time
# (default 10). A server that hangs (one that never runs its tests) is cut
# off by the twenty-minute limit every run task has (stonecutter.gradle.kts).
tasks=()
for node in "${nodes[@]}"; do
	rm -f "versions/$node/build/bulkmine-tests.xml"
	case "$node" in
		*-forge) tasks+=(":$node:runGameTestServer") ;;
		*) tasks+=(":$node:runGametest") ;;
	esac
done
failed=0
log="build/testall/server.log"
timeout 10800 ./gradlew "${tasks[@]}" --parallel --max-workers="${SERVERS:-10}" --continue --console=plain > "$log" 2>&1
code=$?
for node in "${nodes[@]}"; do
	report="versions/$node/build/bulkmine-tests.xml"
	if [ -f "$report" ]; then
		tests=$(grep -o 'tests="[0-9]*"' "$report" | head -1 | tr -dc 0-9)
		failures=$(grep -o 'failures="[0-9]*"' "$report" | head -1 | tr -dc 0-9)
		line="$node: $((tests - failures))/$tests passed"
		[ "$failures" = 0 ] || failed=1
	else
		line="$node: NO REPORT (gradle exit $code) -- see $log"
		failed=1
	fi
	echo "$line"
	summary+=("$line")
done

printf '%s\n' "${summary[@]}" > build/testall/summary.txt
# Non-zero when any build failed a test or reported nothing, so build.bat
# can refuse to build.
exit $failed
