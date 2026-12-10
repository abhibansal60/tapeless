---
name: verify
description: Drive the Tapeless Android app (AR tape measure and level) on its own ARCore emulator and capture proof. Use to verify a UI, units, colour, Level, photo, About or permission change in the real app, or to reproduce a bug there.
---

# Verify Tapeless

Surface: one portrait Android activity, `dev.abhibansal.tapeless`, with Measure and Level tabs.
Runs on maxi (KVM and a display at `:0`). Never use this on a physical phone: the Pixel is Abhinav's daily phone.

**What the emulator cannot prove:** placing points and real lengths. ARCore finds no surface there, so + stays disabled
(`docs/ar-emulator.md`). For that logic run the unit tests (`MeasureRendererTest`, `ChainsTest`; command in `AGENTS.md`)
and say that on-device measuring is unverified.

## Launch

```sh
V=.claude/skills/verify/verify.sh
$V launch    # builds debug, boots emulator-5558, installs ARCore and the app, clears data, grants camera
$V doctor
```

Ready: `ready. evidence: <dir>`. That directory (`~/.cache/tapeless-verify/<time>/`) is `$RUN` below.
Then call `device_list`, and `device_open` on `emulator-5558` (hostId `local`). It returns the `agent-device` path, `$AD` below.

```sh
RUN=$(sed -n 2p ~/.cache/tapeless-verify/owner)
P=dev.abhibansal.tapeless
A="$HOME/.local/android/sdk/platform-tools/adb -s emulator-5558"
$AD open $P --relaunch
```

One instance only: the port is fixed. `launch` refuses if `emulator-5558` is already up. Do not take it over.
Do not boot `tapeless33` from `device_open` or the Device panel: that camera is a still image and ARCore cannot use it.

## Doctor

`$V doctor` checks owner, AVD, virtual-scene camera, ARCore, and that the installed APK equals the built one.
After a code change: `cleanup`, then `launch`.

## Drive

- `$AD snapshot -i` for refs; prefer `label="..."` selectors from the feature files.
- Tabs: `$AD press 'id="dev.abhibansal.tapeless:id/nav_level"'` (or `nav_measure`). `label="Level"` matches two nodes and fails.
- `$V reset` returns to first-run state (country units, white lines, camera granted).
- `$V tilt X:Y:Z` sets the accelerometer in m/s² and waits for the reading to settle.
- Pick the feature file in `features/` and drive every sub-feature your change touches.

## Evidence

Save to `$RUN`: one `$AD screenshot $RUN/<feature>-<step>.png` before the action and one after, plus the side effect
(prefs, saved file) named in the feature file. Read each screenshot; a command that succeeded is not proof.
Level readings and measurement labels are canvas pixels, absent from snapshots, so only a screenshot proves them.
Prefs: `$A shell run-as $P cat shared_prefs/tapeless.xml`.

## Cleanup

```sh
$V cleanup
```

Then `device_close`. Run it after failed attempts too: the emulator's gRPC port 8558 listens on all interfaces with no auth.
Evidence in `$RUN` stays.
