#!/usr/bin/env bash
# Runs the game tests of every Minecraft version and loader (or of the ones
# given as arguments, e.g. 26.2-fabric 26.2-forge), one after another, and
# prints a line per build from its test report.
#
#   tools/testall.sh                 every build in settings.gradle.kts
#   tools/testall.sh 26.2-neoforge   just that one
#   tools/testall.sh --client [...]  the client smoke test instead, which
#                                    opens a Minecraft window per build
set -u
# A build that hangs (a server that never runs its tests, a client stuck on a
# screen) is cut off after half an hour so the rest still run.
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

task_for() {
	if $client; then
		echo runClientGametest
		return
	fi
	case "$1" in
		*-forge) echo runGameTestServer ;;
		*) echo runGametest ;;
	esac
}

mkdir -p build/testall
summary=()
for node in "${nodes[@]}"; do
	if $client; then
		log="build/testall/$node-client.log"
		case "$node" in
			*-fabric)
				# Fabric's client test API fails the run itself; before 1.21.4
				# ClientDriver runs it and writes its result file instead.
				shots="versions/$node/run/screenshots"
				result="versions/$node/build/bulkmine-client.txt"
				rm -rf "$shots" "$result"
				timeout 1800 ./gradlew ":$node:runClientGametest" --console=plain > "$log" 2>&1
				code=$?
				count=$(ls "$shots" 2>/dev/null | wc -l)
				if [ -f "$result" ]; then
					line="$node client: $(cat "$result")"
				elif [ $code -eq 0 ]; then
					line="$node client: PASS, $count screenshots"
				else
					line="$node client: FAIL (gradle exit $code) -- see $log"
				fi
				;;
			*)
				# ClientDriver writes PASS or FAIL and the reason here.
				result="versions/$node/build/bulkmine-client.txt"
				rm -f "$result"
				case "$node" in
					*-forge) timeout 1800 ./gradlew ":$node:runClient" -PclientTest --console=plain > "$log" 2>&1 ;;
					*) timeout 1800 ./gradlew ":$node:runClientGametest" --console=plain > "$log" 2>&1 ;;
				esac
				code=$?
				if [ -f "$result" ]; then
					line="$node client: $(cat "$result")"
				else
					line="$node client: NO RESULT (gradle exit $code) -- see $log"
				fi
				;;
		esac
		echo "$line"
		summary+=("$line")
		continue
	fi
	report="versions/$node/build/bulkmine-tests.xml"
	rm -f "$report"
	log="build/testall/$node.log"
	timeout 900 ./gradlew ":$node:$(task_for "$node")" --console=plain > "$log" 2>&1
	code=$?
	if [ -f "$report" ]; then
		tests=$(grep -o 'tests="[0-9]*"' "$report" | head -1 | tr -dc 0-9)
		failures=$(grep -o 'failures="[0-9]*"' "$report" | head -1 | tr -dc 0-9)
		line="$node: $((tests - failures))/$tests passed (gradle exit $code)"
	else
		line="$node: NO REPORT (gradle exit $code) -- see $log"
	fi
	echo "$line"
	summary+=("$line")
done

if $client; then
	printf '%s\n' "${summary[@]}" > build/testall/client-summary.txt
else
	printf '%s\n' "${summary[@]}" > build/testall/summary.txt
fi
