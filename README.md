# Tapeless

A free AR tape measure and ruler for Android. Point the camera, tap to place points, and read the length. No ads, no tracking, and no internet permission of its own.

## Start here: paste this to your agent

```text
Set up Tapeless (https://github.com/abhibansal60/tapeless), a free Android AR measuring app, end to end.
1. Clone it and read AGENTS.md and docs/spec.md.
2. Check my machine with read-only commands: java -version (needs 17), echo $ANDROID_HOME, and adb devices.
   Tell me what is missing before you install anything, and ask before changing any config.
3. Build and test: gradle --console=plain testDebugUnitTest lintDebug assembleDebug
4. If a phone that supports ARCore is connected, ask me, then install app/build/outputs/apk/debug/app-debug.apk
   and have me measure something I know the size of, such as an A4 sheet (29.7 cm).
```

## What it does

- **Measure**: place points with the centre reticle and the + button. Points chain into lines, each with its length, plus a total. Undo, clear, and snapping to earlier points are included.
- **Level**: a bubble level when the phone lies flat, and a horizon line when it stands on its edge.
- **Units**: cm or inches, picked from your country, with a toggle.
- **Share**: one tap saves a screenshot with the measurements and opens the share sheet.

AR measurements are estimates. Expect about 1–2 cm of error at 1 m, and more at longer distances or in poor light.

## Requirements

An Android 8.0+ phone that [supports ARCore](https://developers.google.com/ar/devices).

## Build

JDK 17 and the Android SDK (platform 36):

```sh
gradle --console=plain testDebugUnitTest lintDebug assembleDebug
```

## License

MIT
