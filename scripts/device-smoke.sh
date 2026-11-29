#!/usr/bin/env sh
set -eu

project_root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$project_root"
marker=$(mktemp)
trap 'rm -f "$marker"' EXIT
./gradlew :app:connectedDebugAndroidTest :data:database:connectedDebugAndroidTest :update:connectedDebugAndroidTest :core:ui:connectedDebugAndroidTest :core:media:connectedDebugAndroidTest :feature:composer:connectedDebugAndroidTest :feature:thread:connectedDebugAndroidTest :feature:applock:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.timeout_msec=180000 --stacktrace --warning-mode=fail --continue
python3 -B ./scripts/verify_smoke_reports.py --root "$project_root" --marker "$marker"
printf '\nDEVICE SMOKE: PASS\n'