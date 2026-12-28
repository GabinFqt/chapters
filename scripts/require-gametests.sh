#!/usr/bin/env bash
# Fails unless a GameTest server log reports exactly the expected number of passing tests.
# The dedicated server returns 0 when mod loading crashes, so a green Gradle run is not enough.
# Usage: ./scripts/require-gametests.sh <log> <expected>
set -euo pipefail

log=$1
expected=$2

if [ ! -f "$log" ]; then
  echo "No game test log. The server did not start."
  exit 1
fi
if grep -q "required tests failed" "$log"; then
  echo "GameTests reported failures"
  exit 1
fi
line=$(grep -E "All [0-9]+ required tests passed" "$log" | tail -n 1 || true)
if [ -z "$line" ]; then
  echo "Game test server did not report a passing run"
  exit 1
fi
count=$(echo "$line" | sed -n 's/.*All \([0-9][0-9]*\) required tests passed.*/\1/p')
if [ "$count" != "$expected" ]; then
  echo "Expected $expected required tests, got $count"
  exit 1
fi
