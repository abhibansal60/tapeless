# Measure screen

The camera with a centre reticle, a coaching message until a surface is found, a cm/in toggle and a line colour button.

## Sub-features

- `aim`: grey reticle, "Move your phone slowly to find a surface", + disabled.
- `units`: cm/in, from the phone's country (en-US emulator: in), remembered.
- `color`: five line colours, white on a new install, remembered.
- `overlay`: lines, length labels, total, snapped reticle.
- `denied`: panel when the camera permission is refused.

## How to get to it (user POV)

Open the app (Measure is the first tab), or tap Measure from Level.

## Driving it with agent-device

Preconditions: `$V doctor` passes, `$V reset` done.

- Aim: `$AD snapshot -i` shows `"Place point" [disabled]`; screenshot shows the coaching text and grey reticle.
- Units: `$AD press 'label="cm"' --settle` checks `cm`; prefs gain `units=METRIC`. It survives `open --relaunch`.
- Colour: `$AD press 'label="Line color"'`, then `$AD press 'label="Green"'`; the swatch turns green, prefs gain `line_color=GREEN`.
- Overlay (debug stub): `$AD open $P --relaunch --launch-args --ez --launch-args demo --launch-args true`. Screenshot shows
  two segments and a total in the chosen colour and units. This proves drawing only: the data is fixed in `DemoFrame.kt`.
- Denied: `$A shell pm revoke $P android.permission.CAMERA`, `$AD open $P --relaunch`, `$AD press 'label="Don’t allow"'`
  (typographic apostrophe). Shows "Tapeless needs the camera to measure" and "Open settings"; Level still opens.

## Gotchas

- The emulator keeps app data between boots (quickboot snapshot), hence `reset`.
- Behind the denied panel, the snapshot still lists the covered controls. Judge the panel by screenshot.
- The coloured square on the virtual TV moves; it is part of the camera scene.
