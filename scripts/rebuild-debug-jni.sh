#!/usr/bin/env bash
# Any host with Python 3 and the pinned NDK. The bundle is verified before the JNI bridge of every
# bundled ABI is replaced, and the rebuilt bridges are recorded in the checksum manifest.
set -euo pipefail
cd "$(dirname "$0")/.."
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_HOME:?Android SDK required}/ndk/29.0.14206865}"
python3 scripts/rebuild_mpv_jni.py --update-manifest
