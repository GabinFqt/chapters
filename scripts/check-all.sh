#!/usr/bin/env bash
# Every test run of every Minecraft with the usual versions, on this machine: builds once, then the servers one by one, then the clients four
# at a time, then the benchmarks alone. The clients open windows. It does not replace the Full workflow on GitHub, which
# runs on Linux, without a graphics card, and with the lowest versions too.
#
# ./scripts/check-all.sh                                   leave the machine alone during the benchmarks
# ./scripts/check-all.sh lowest-servers                    also a group with the lowest versions. It builds again for it
# ./scripts/check-all.sh --minecraft 26.1                  one version only. Without it: all of versions/
# CHAPTERS_CLIENTS=3 ./scripts/check-all.sh                three clients at a time: each one takes about 3 GB of memory
set -euo pipefail
cd "$(dirname "$0")/.."
exec python3 scripts/run-tests.py --at-once "${CHAPTERS_CLIENTS:-4}" fast mods client client-viewers perf "$@"
