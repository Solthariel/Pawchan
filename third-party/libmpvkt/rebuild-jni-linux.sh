#!/usr/bin/env bash
# Rebuild the Pawchan-adapted libmpvkt JNI binding of every bundled ABI. NDK r29.
# The build itself is scripts/rebuild_mpv_jni.py, which also runs on Windows and macOS.
set -eu
root=$(CDPATH='' cd -- "$(dirname -- "$0")/../.." && pwd)
: "${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to Android NDK 29.0.14206865}"
exec python3 "$root/scripts/rebuild_mpv_jni.py" "$@"
