# Testing AR on the emulator

ARCore tracks on the Android emulator only under narrow conditions. Each one below cost time on 2026-12-08.

- **Emulator 36.4.10, not newer.** Later emulators open the camera but never deliver usable frames to ARCore (google-ar/arcore-android-sdk#1788).
- **API 33 image.** On the API 34 image, ARCore fails with `Unable to retrieve camera characteristics for unknown device 0`: that image names its cameras 10 and 11.
- **Host GPU.** With `-gpu swiftshader_indirect`, frames arrive about a second apart (`Gap between data timestamps is larger than expected`), and tracking never starts.
- **Virtual-scene camera,** launched by hand. T3's Device panel boots emulators with an image-file camera, which ARCore can't use.
- **ARCore APK version ≥ the SDK version.** The app pins `com.google.ar:core` to the newest emulator APK on the arcore-android-sdk releases page.

## Run

```sh
tools/ar-emulator/start.sh                       # boots emulator-5558
adb -s emulator-5558 install -r Google_Play_Services_for_AR_*_x86_for_emulator.apk
adb -s emulator-5558 install -r app/build/outputs/apk/debug/app-debug.apk
python tools/ar-emulator/move.py ROTATION -40 0 0  # tilt the camera at the floor
python tools/ar-emulator/orbit.py 40              # slow figure-eight for parallax
adb -s emulator-5558 emu kill                     # its gRPC port has no auth
```

`move.py` and `orbit.py` need `pip install grpcio grpcio-tools` and the Python stubs generated from the emulator's `lib/emulator_controller.proto`:

```sh
python -m grpc_tools.protoc -I ~/.cache/tapeless-emu/emulator/lib --python_out=tools/ar-emulator --grpc_python_out=tools/ar-emulator emulator_controller.proto
```

## Limits

Moving the virtual camera with `move.py` makes it jump, so tracking is lost and the reticle goes grey again. Seen 2026-12-08 on the release build: the reticle found a surface while the camera was still, and lost it after each move.


On maxi (Intel UHD 620), the camera feed and the overlay work. With the host GPU the coaching text moved past "surface too plain", but no plane was found within 40 s of motion, and it is not confirmed that tracking reached TRACKING. Placing points still needs a real phone.
