# Tapeless

Free Android AR measuring app (ARCore). Spec and agreed decisions: `docs/spec.md`.

- Build and test: `export JAVA_HOME=~/.local/android/jdk-17.0.20.1+1 ANDROID_HOME=~/.local/android/sdk; ~/.local/android/gradle-8.13/bin/gradle --console=plain testDebugUnitTest lintDebug assembleDebug`. CI (`.github/workflows/check.yml`) runs the same with `assembleRelease`.
- Release bundle: `gradle --console=plain testDebugUnitTest lintRelease bundleRelease` with the upload key in `~/.config/tapeless/` (backed up in the password manager). Play Console steps: `docs/play/console.md`.
- Before touching a phone, the emulator, `adb`, signing or resources: read `~/code/free-island/docs/android-gotchas.md`.
- Testing on Abhinav's Pixel: it is his daily phone. Restore every setting you change and stop driving the UI if he is using it.
- Never add the INTERNET permission or a library that brings it. Check the merged manifest after adding a dependency.
- Never copy Apple's Measure name, icon or yellow look. Same features, original design.
- No donation link inside the app or on the Play listing (Play policy risk).
- AR on the emulator needs a specific setup: `docs/ar-emulator.md`. Point placement still needs a real phone.
- Amp orbs: `.agents/setup` installs the same JDK, SDK and Gradle at the same paths, so the build command above works there unchanged. An orb has no phone and no `~/code/free-island`: prove changes with unit tests, lint and a build, and list anything that needs an on-device check in the PR.
