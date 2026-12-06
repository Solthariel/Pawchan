#!/bin/sh
# Full pre-ship check, same order as docs/DEVELOPMENT.md. Stops at the first failure.
# The privacy check goes first: it is fast and a leak is the one thing a later step cannot fix.
# Whatever the result, all reports of the run are packed into check-reports/Full-Check_<time>_<PASS|FAIL>.zip.
set -e
cd "$(dirname "$0")/.."
status=FAIL
step=""
pack_reports() {
    echo
    python3 -B scripts/pack_check_reports.py --root . --status "$status" --step "$step" || true
}
trap pack_reports EXIT
step="privacy check"
python3 -B scripts/check_personal_traces.py --history
step="test freshness"
python3 -B scripts/check_test_freshness.py
step="local check"
./scripts/local-check.sh --all-abis
step="python suites"
python3 -B -m unittest discover -s scripts/tests -v
python3 -B -m unittest discover -s update/publishing/tests -v
python3 -B -m unittest discover -s update/publishing/tools/tests -v
step="device smoke"
./scripts/device-smoke.sh
status=PASS
step=""
echo
echo "FULL CHECK: PASS. Read the reports before shipping."
