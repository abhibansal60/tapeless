# Photo

The shutter saves the camera image with the overlay to `Pictures/Tapeless` and opens the share sheet.

## Sub-features

- `save`: one JPEG per press.
- `share`: system share sheet opens.

## How to get to it (user POV)

Measure tab, camera button, bottom right.

## Driving it with agent-device

Preconditions: camera granted.

- Clear old files: `$A shell rm -rf /sdcard/Pictures/Tapeless`.
- Press: `$AD press 'label="Take photo"'`, then `$AD wait text "Share" 20000`. Screenshot shows the share sheet.
- Prove the file: `$A pull /sdcard/Pictures/Tapeless $RUN/saved-photos`, then read the JPEG.
- Leave the sheet: `$AD back`.

## Gotchas

- Saving takes a few seconds; `--settle` returns before the file exists.
- The demo overlay is never in the saved photo: the shutter uses the renderer's real frame.
