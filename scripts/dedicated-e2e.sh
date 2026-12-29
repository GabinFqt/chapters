#!/usr/bin/env bash
# A dedicated server and a real client that joins it over the network. See DedicatedScript for what the client checks.
# When the server stops, a second one with the locks of src/e2e/dedicated/second takes the same address.
# In the end the world of the first one starts again with a broken stage file, which must not open its locks.
#
# ./scripts/dedicated-e2e.sh                needs a display: CI runs it under xvfb
# ./scripts/dedicated-e2e.sh --server-only  no client and no window: the servers start, load their datapack and listen
#
# CHAPTERS_E2E_PORT sets the port of the servers. Without it a free one is taken, so that several runs can go on at once.
# CHAPTERS_E2E_PREPARED says that Gradle has written the launch scripts, with that port.
set -euo pipefail

cd "$(dirname "$0")/.."
root=$PWD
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
echo "The servers use port $port."

# scripts/run-tests.py has already done it, with this port.
if [ -z "${CHAPTERS_E2E_PREPARED:-}" ]; then
  ./gradlew createDedicatedE2eServerLaunchScript createClientE2eDedicatedLaunchScript --no-daemon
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

echo '{"items": [' > "$server_dir/world-first/datapacks/first/data/chapters_dedi/chapters/stages/sea.json"
serve broken:first &
serve_pid=$!
wait_for broken 'For help, type "help"'
wait_for broken "sea.json"
echo "chapters problems" >&3
wait_for broken "sea.json (its stage keeps the previous definition)"
echo "stop" >&3
wait_for broken "All dimensions are saved"
wait "$serve_pid"
echo "The first world started with a broken stage file and kept its locks."
