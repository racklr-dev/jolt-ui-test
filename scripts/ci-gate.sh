#!/usr/bin/env bash
# Full-matrix gate (T7.10): unit suite + fake smoke + live matrix as one
# gate. set -e makes it red on any failure.
set -euo pipefail
cd "$(dirname "$0")/.."
echo "== unit =="
jolt run test/unit/run_all.clj
echo "== libpqq parity (tbd, covered-by-writ) =="
jolt run test/ui_test/parity_run.clj
echo "== event stream (record->replay, reset, strict, modal) =="
jolt run test/ui_test/event_stream_test.clj
echo "== fake smoke =="
jolt -m ui_test.cli run --manifest test/fixtures/smoke.edn
echo "== live matrix =="
./scripts/live-matrix.sh
echo "GATE PASS"
