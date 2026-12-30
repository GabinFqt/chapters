#!/usr/bin/env bash
# A dedicated server and a real client that joins it over the network. See DedicatedScript for what the client checks.
# When the server stops, a second one with the locks of src/e2e/dedicated/second takes the same address.
# In the end the world of the first one starts again with a broken stage file and then with a broken KubeJS script, which
# must not open their locks, and with strictLoading must stop the server.
#
# ./scripts/dedicated-e2e.sh                needs a display: CI runs it under xvfb
# ./scripts/dedicated-e2e.sh --server-only  no client and no window: the servers start, load their datapack and listen
#
# CHAPTERS_MINECRAFT is the folder of versions/ to run. Without it, the version that src/ is written for.
# CHAPTERS_E2E_PORT sets the port of the servers. Without it a free one is taken, so that several runs can go on at once.
# CHAPTERS_E2E_PREPARED says that Gradle has written the launch scripts, with that port.
set -euo pipefail

cd "$(dirname "$0")/.."
minecraft=${CHAPTERS_MINECRAFT:-$(sed -n 's/^stonecutter active "\(.*\)"/\1/p' stonecutter.gradle.kts)}
root=$PWD/versions/$minecraft
server_dir=$root/run-e2e-dedicated-server
mode=${1:-}

listens() {
  (exec 4<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null
}

# Below the range from which the system gives ports to connections.
free_port() {
  local candidate
  while true; do
    candidate=$((20000 + RANDOM % 10000))
    if ! listens "$candidate"; then
      echo "$candidate"
      return
    fi
  done
}

port=${CHAPTERS_E2E_PORT:-$(free_port)}
# Read by build.gradle.kts, for the server and for the client.
export CHAPTERS_E2E_PORT=$port
echo "Minecraft $minecraft. The servers use port $port."

# scripts/run-tests.py has already done it, with this port.
if [ -z "${CHAPTERS_E2E_PREPARED:-}" ]; then
  ./gradlew ":$minecraft:createDedicatedE2eServerLaunchScript" ":$minecraft:createClientE2eDedicatedLaunchScript" --no-daemon
fi
launch=$root/build/moddev/runDedicatedE2eServer.sh

rm -rf "$server_dir" "$root/run-e2e-dedicated"
mkdir -p "$server_dir"
echo "eula=true" > "$server_dir/eula.txt"
for pack in first second; do
  mkdir -p "$server_dir/world-$pack/datapacks"
  cp -R "src/e2e/dedicated/$pack" "$server_dir/world-$pack/datapacks/"
done

# The console of the server. Open for reading and writing here, so that it never ends between two commands.
mkfifo "$server_dir/console"
exec 3<>"$server_dir/console"

# serve <name of the log>:<world>...  one server after the other
serve() {
  local run
  for run in "$@"; do
    { cat src/e2e/dedicated/server.properties; echo "level-name=world-${run#*:}"; } > "$server_dir/server.properties"
    bash "$launch" <&3 > "$server_dir/${run%:*}.log" 2>&1 &
    echo $! > "$server_dir/server.pid"
    wait $! || true
  done
}

serve first:first second:second &
serve_pid=$!

stop_servers() {
  local pid tries
  # The loop first, or it would start the second server.
  kill "$serve_pid" 2>/dev/null || return 0
  pid=$(cat "$server_dir/server.pid")
  echo "stop" >&3
  for tries in $(seq 1 30); do
    kill -0 "$pid" 2>/dev/null || return 0
    sleep 1
  done
  # The launch script runs Java as its child.
  pkill -P "$pid" || true
}
trap stop_servers EXIT

# wait_for <server> <text in its log>
wait_for() {
  local tries
  for tries in $(seq 1 300); do
    if grep -qF "$2" "$server_dir/$1.log" 2>/dev/null; then
      return 0
    fi
    if ! kill -0 "$serve_pid" 2>/dev/null; then
      break
    fi
    sleep 1
  done
  echo "The $1 server never logged: $2" >&2
  tail -n 60 "$server_dir/$1.log" >&2 || true
  return 1
}

wait_for first 'For help, type "help"'

if [ "$mode" = "--server-only" ]; then
  for pack in first second; do
    wait_for "$pack" 'For help, type "help"'
    listens "$port"
    echo "datapack list enabled" >&3
    wait_for "$pack" "[file/$pack (world)]"
    echo "stop" >&3
    wait_for "$pack" "All dimensions are saved"
    echo "The $pack server started, loaded its datapack and listened on port $port."
  done
  wait "$serve_pid"
else
  mkdir -p "$root/run-e2e-dedicated"
  bash "$root/build/moddev/runClientE2eDedicated.sh"
  stop_servers
fi

sea=$server_dir/world-first/datapacks/first/data/chapters_dedi/chapters/stages/sea.json
script=$server_dir/kubejs/server_scripts/chapters_dedi.js
mkdir -p "$(dirname "$script")"

echo '{"items": [' > "$sea"
echo "ChaptersEvents.defineStage('chapters_dedi:scripted', ['minecraft:emerald'])" > "$script"
serve broken:first script:first &
serve_pid=$!
wait_for broken 'For help, type "help"'
wait_for broken "sea.json"
echo "chapters problems" >&3
wait_for broken "sea.json (its stage keeps the previous definition)"
# The next start of this world, whose script stops before it defines its stage.
cp src/e2e/dedicated/first/data/chapters_dedi/chapters/stages/sea.json "$sea"
{ echo "nothingHasThisName.oops()"; cat "$script"; } > "$script.new"
mv "$script.new" "$script"
echo "stop" >&3
wait_for broken "All dimensions are saved"
echo "The first world started with a broken stage file and kept its locks."

wait_for script 'For help, type "help"'
echo "chapters info chapters_dedi:scripted" >&3
wait_for script "Defined by a KubeJS script"
echo "chapters problems" >&3
wait_for script "chapters_dedi:scripted is not defined now"
wait_for script "chapters_dedi.js#1"
echo "stop" >&3
wait_for script "All dimensions are saved"
wait "$serve_pid"
echo "It started with a broken script and kept its locks."

config=$server_dir/config/chapters-common.toml
sed 's/strictLoading = false/strictLoading = true/' "$config" > "$config.new"
mv "$config.new" "$config"
serve strict:first &
serve_pid=$!
wait_for strict "Chapters: strictLoading is on and some locks are off"
wait "$serve_pid"
echo "It refused to start with a broken script and strictLoading."
