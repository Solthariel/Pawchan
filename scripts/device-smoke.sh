#!/usr/bin/env sh
set -eu

project_root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$project_root"
marker=$(mktemp)
trap 'rm -f "$marker"' EXIT
gradle_exit=0
./gradlew :app:connectedDebugAndroidTest :data:database:connectedDebugAndroidTest :update:connectedDebugAndroidTest :core:ui:connectedDebugAndroidTest :core:media:connectedDebugAndroidTest :feature:composer:connectedDebugAndroidTest :feature:thread:connectedDebugAndroidTest :feature:applock:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.timeout_msec=180000 --stacktrace --warning-mode=fail --continue || gradle_exit=$?
report_exit=0
python3 -B ./scripts/verify_smoke_reports.py --root "$project_root" --marker "$marker" || report_exit=$?
if [ "$gradle_exit" -ne 0 ]; then
    exit "$gradle_exit"
fi
if [ "$report_exit" -ne 0 ]; then
    exit "$report_exit"
fi
printf '\nDEVICE SMOKE: PASS\n'