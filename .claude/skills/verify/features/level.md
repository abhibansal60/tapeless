# Level

A spirit level from the gravity sensor: a bubble when flat, a horizon line when on an edge. Green within ±0.2°.

## Sub-features

- `flat`: bubble with X and Y degrees.
- `edge`: line with one angle.
- `zero`: tap to zero on the surface, tap again to clear.

## How to get to it (user POV)

Level tab in the bottom bar.

## Driving it with agent-device

Preconditions: `$AD press 'id="dev.abhibansal.tapeless:id/nav_level"' --settle`.

- Flat: `$V tilt 0.85:0:9.77`, screenshot: bubble right of centre, about X 5.0° Y 0.0°.
- Zero: `$AD press 'label="Tap to zero on this surface"' --settle`; label becomes "Zeroed. Tap again to clear";
  screenshot: green, X 0.0° Y 0.0°. Press `label="Zeroed. Tap again to clear"` to restore.
- Edge: `$V tilt 1.7:9.66:0`, screenshot: tilted line, about 10°.

## Gotchas

- A screenshot right after a sensor change shows the old angle; use `$V tilt`, which waits.
- The angle is not in the accessibility snapshot, only in the screenshot.
