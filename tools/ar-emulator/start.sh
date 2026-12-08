#!/usr/bin/env bash
# Boot an emulator where ARCore really tracks: API 33 image, emulator 36.4.10, virtual-scene camera, host GPU.
# Newer emulators deliver no usable camera frames to ARCore (google-ar/arcore-android-sdk#1788), API 34+ images
# expose camera ids ARCore can't open, and swiftshader is too slow for tracking. See docs/ar-emulator.md.
set -euo pipefail
SDK=${ANDROID_HOME:-$HOME/.local/android/sdk}
CACHE=${TAPELESS_EMU_CACHE:-$HOME/.cache/tapeless-emu}
AVD=tapeless33
PORT=5558
mkdir -p "$CACHE"
if [ ! -x "$CACHE/emulator/emulator" ]; then
  curl -sLo "$CACHE/emu.zip" https://dl.google.com/android/repository/emulator-linux_x64-15004761.zip
  unzip -q -o "$CACHE/emu.zip" -d "$CACHE" && rm "$CACHE/emu.zip"
fi
(yes || true) | "$(ls "$SDK"/cmdline-tools/*/bin/sdkmanager | head -1)" "system-images;android-33;google_apis;x86_64" >/dev/null
if [ ! -d "$HOME/.android/avd/$AVD.avd" ]; then
  echo no | "$(ls "$SDK"/cmdline-tools/*/bin/avdmanager | head -1)" create avd -n $AVD -k "system-images;android-33;google_apis;x86_64" -d pixel_6 >/dev/null
  sed -i '/hw.camera.back/d; /hw.ramSize/d' "$HOME/.android/avd/$AVD.avd/config.ini"
  printf 'hw.camera.back = virtualscene\nhw.ramSize = 3072M\n' >> "$HOME/.android/avd/$AVD.avd/config.ini"
fi
# gRPC with no token so move.py/orbit.py can steer the virtual camera. It listens on all interfaces
# (seen 2026-12-08: "[::]:8558, security: Insecure"), so stop the emulator as soon as the check is done.
ANDROID_SDK_ROOT=$SDK DISPLAY=${DISPLAY:-:0} nohup "$CACHE/emulator/emulator" -avd $AVD -no-window -no-audio -no-boot-anim \
  -no-metrics -gpu host -feature -Vulkan -camera-back virtualscene -port $PORT -grpc 8558 > "$CACHE/emulator.log" 2>&1 &
"$SDK/platform-tools/adb" -s emulator-$PORT wait-for-device
until [ "$("$SDK/platform-tools/adb" -s emulator-$PORT shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 5; done
echo "emulator-$PORT booted. Install the ARCore x86 APK: gh release download -R google-ar/arcore-android-sdk -p '*x86_for_emulator.apk'"
