#!/usr/bin/env bash
# usage: verify.sh launch | doctor | reset | tilt X:Y:Z | cleanup
set -euo pipefail
ROOT=$(cd "$(dirname "$0")/../../.." && pwd)
export ANDROID_HOME=${ANDROID_HOME:-$HOME/.local/android/sdk}
export JAVA_HOME=${JAVA_HOME:-$HOME/.local/android/jdk-17.0.20.1+1}
SERIAL=emulator-5558
ADB=("$ANDROID_HOME/platform-tools/adb" -s "$SERIAL")
PKG=dev.abhibansal.tapeless
APK=$ROOT/app/build/outputs/apk/debug/app-debug.apk
STATE=$HOME/.cache/tapeless-verify # evidence lives here and outlives cleanup
OWNER=$STATE/owner                 # present only while this checkout owns the emulator
AR=$HOME/.cache/tapeless-emu/arcore

die() { echo "FAIL: $*" >&2; exit 1; }
running() { "${ADB[0]}" devices | grep -q "^$SERIAL[[:space:]]"; }
mine() { [ -f "$OWNER" ] && [ "$(sed -n 1p "$OWNER")" = "$ROOT" ]; }

reset() { # fresh install state: country units, pink lines, camera granted
  mine || die "this checkout does not own $SERIAL"
  "${ADB[@]}" shell pm clear $PKG >/dev/null
  "${ADB[@]}" shell pm grant $PKG android.permission.CAMERA
}

case ${1:-} in
launch)
  running && die "$SERIAL is already running; another run may be driving it"
  mkdir -p "$STATE" "$AR"
  (cd "$ROOT" && "${GRADLE:-$HOME/.local/android/gradle-8.13/bin/gradle}" --console=plain -q assembleDebug)
  ls "$AR"/*.apk >/dev/null 2>&1 ||
    gh release download -R google-ar/arcore-android-sdk -p '*x86_for_emulator.apk' -D "$AR"
  run=$STATE/$(date +%Y%m%d-%H%M%S)
  mkdir -p "$run"
  printf '%s\n%s\n' "$ROOT" "$run" > "$OWNER"
  "$ROOT/tools/ar-emulator/start.sh"
  "${ADB[@]}" install -r "$(ls -v "$AR"/*.apk | tail -1)"
  "${ADB[@]}" install -r "$APK" || { "${ADB[@]}" uninstall $PKG && "${ADB[@]}" install "$APK"; }
  reset
  echo "ready. evidence: $run"
  ;;
doctor)
  running || die "$SERIAL is not running"
  mine || die "$SERIAL was not launched by this checkout"
  [ "$("${ADB[@]}" emu avd name | head -1 | tr -d '\r')" = tapeless33 ] || die "wrong AVD on $SERIAL"
  pgrep -af 'tapeless33' | grep -q virtualscene || die "camera is not virtualscene, so ARCore cannot run"
  "${ADB[@]}" shell dumpsys package com.google.ar.core | grep -m1 versionName || die "ARCore missing"
  path=$("${ADB[@]}" shell pm path $PKG | tr -d '\r' | sed -n 's/^package://p')
  [ -n "$path" ] || die "app not installed"
  [ "$("${ADB[@]}" shell sha256sum "$path" | cut -d' ' -f1)" = "$(sha256sum "$APK" | cut -d' ' -f1)" ] ||
    die "installed APK differs from the built one"
  echo "ok: $(git -C "$ROOT" rev-parse --short HEAD), evidence: $(sed -n 2p "$OWNER")"
  ;;
reset) reset ;;
tilt)
  mine || die "this checkout does not own $SERIAL"
  "${ADB[@]}" emu sensor set acceleration "${2:?X:Y:Z in m/s2}"
  sleep 4 # the reading trails the sensor by a few seconds on the emulator
  ;;
cleanup)
  mine || die "this checkout does not own $SERIAL; leaving it alone"
  if running; then "${ADB[@]}" emu kill; fi
  echo "stopped. evidence kept: $(sed -n 2p "$OWNER")"
  rm "$OWNER"
  ;;
*) die "usage: verify.sh launch | doctor | reset | tilt X:Y:Z | cleanup" ;;
esac
