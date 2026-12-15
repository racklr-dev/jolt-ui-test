#!/usr/bin/env bash
# Live matrix (T7.3): run every test/live suite (or a named subset),
# record pass/fail per backend, print a matrix, exit 1 if any failed.
# Usage: scripts/live-matrix.sh [suite ...]   (suite = basename w/o .clj)
set -u
cd "$(dirname "$0")/.."
mkdir -p target
shopt -s nullglob
suites=("$@")
if [ ${#suites[@]} -eq 0 ]; then
  for f in test/live/*.clj; do suites+=("$(basename "$f" .clj)"); done
fi
pass=0; fail=0; rows=""
for name in "${suites[@]}"; do
  f="test/live/$name.clj"
  [ -f "$f" ] || { rows="$rows\nSKIP $name (missing)"; continue; }
  if timeout 120 jolt "$f" >"target/matrix_$name.log" 2>&1; then
    rows="$rows\nPASS $name"; pass=$((pass+1))
  else
    rows="$rows\nFAIL $name"; fail=$((fail+1))
  fi
done
mkdir -p target
printf "%b\n" "$rows"
echo "matrix: $pass passed, $fail failed"
[ "$fail" -eq 0 ]
