# Tapeless spec (v1)

Tapeless is a free Android app that measures real objects with the camera through ARCore. It has the same features as Apple's Measure app, with its own name, icon and visual design. It has no ads, no in-app purchases, no tracking and no INTERNET permission.

These decisions were agreed with Abhinav on 2026-12-08.

## Product

- Play title: **Tapeless: AR Ruler & Measure**. Short description: "Free AR tape measure and ruler. No ads, no tracking, works offline."
- Audience is worldwide. English (en-US) is the default. The Play listing and the app UI are translated into the biggest Play languages: Spanish (es-419, es-ES), Portuguese (pt-BR), Hindi, Indonesian, German, French, Japanese, Russian, Arabic, Turkish, Korean and Vietnamese. Each localized listing ranks on its own, so every language is extra search reach.
- License: MIT, public repo `abhibansal60/tapeless`.
- Donations: a Buy Me a Coffee link goes only in the README and on abhibansal.dev. It never goes in the app or the Play listing, because Google has rejected apps with in-app donation links. If tips are wanted later, use a Play Billing tip purchase.
- Crash reports come only from Play Console Android vitals.

## Platform

- minSdk 26, targetSdk 36, Kotlin, Android Views. No Compose and no 3D engine.
- ARCore is **required**: `com.google.ar.core` meta-data `required`, and `android.hardware.camera.ar` is a required feature. Play shows the app only on ARCore devices.
- Permissions: `CAMERA`. `WRITE_EXTERNAL_STORAGE` with `maxSdkVersion=28` is only for saving screenshots on API 26–28, and the app asks for it at the first save.
- Package: `dev.abhibansal.tapeless`.

## Look

- Brand colour is hot magenta `#FF2D87`. Lines and labels use it by default, with a dark outline under each line and white endpoint dots, so they show on wood, walls, floors and plants.
- A swatch button next to the cm/in toggle opens a row of five line colours: pink `#FF2D87` (default), green `#8BFF3C`, blue `#2CD8FF`, orange `#FF8A1F` and white. The choice colours lines, labels, the snapped reticle and saved photos, and is remembered. The dark outline carries every colour on light surfaces; the four extra colours are bright enough to show on dark wood and floors, where the outline disappears. Labels use white text on pink and dark text on the others. There is no free colour picker, and no yellow, which is Apple's look.
- Menus and controls use Material 3 with dynamic colour.
- Icon: a magenta line between two white dots, with a magenta label pill, on `#16181D`.

## Screens

The app has two modes in a bottom bar, **Measure** and **Level**. It has no settings screen. About (version, MIT licence, the ARCore notice that ARCore's terms require, a privacy policy link, and a GitHub link that opens the browser) sits behind an ⓘ button. The privacy policy lives at https://abhibansal.dev/tapeless/privacy.

### Measure

- A fixed reticle sits at the screen centre. The **+** button places a point at the reticle. Tapping near the reticle does the same.
- The reticle aims with a Depth API hit first and a detected plane as fallback. If neither hits, the reticle is grey and **+** is disabled.
- Points form a **chain**. Each segment shows its length at its midpoint. A chain with three or more points also shows its total. **Finish** (✓) ends the chain; the next **+** starts a new one.
- While a chain is active, a live segment runs from its last point to the reticle, with a live length.
- The reticle snaps to any placed point within 40 dp on screen. Placing on a snapped point reuses that point, so chains can close a loop or start from an earlier point. Edge snapping is v1.1.
- **Undo** removes the last point placed. **Clear** removes everything. A long press on a length label copies its value.
- A light haptic tick plays when a point is placed and when the reticle snaps.
- A coaching message shows at start and whenever tracking is lost: "Move your phone slowly to find a surface", or a specific hint for low light, fast motion or a plain surface. While the last placed point has lost tracking, it says "Point back at your last point" and + is disabled.
- A "Low accuracy" chip shows when the reticle's surface point is over 3 m from the phone or the scene is dark.
- **Shutter** captures the camera image with the overlay. It saves to `Pictures/Tapeless` through MediaStore and opens the share sheet.
- If the camera permission is denied, the Measure tab shows "Tapeless needs the camera to measure" with an Open settings button. Level still works. If the user declines the ARCore install or update, the Measure tab says so with a Try again button.

### Units

- Metric or imperial comes from the phone's country (imperial for US, LR and MM). A cm/in toggle on the Measure screen overrides it and is remembered.
- Metric: lengths under 1 m round to 0.5 cm (`42.5 cm`). Longer lengths round to whole centimetres (`1.23 m`). The decimal separator follows the phone's language (`1,23 m` in German); unit symbols stay the same.
- Imperial: lengths under 36 in round to ¼ in (`16¼ in`). Longer lengths round to whole inches (`5 ft 3 in`).

### Level

- It uses the gravity sensor only, never the camera. The AR session pauses while Level is open.
- Phone flat: a bubble with X and Y degrees. Phone on its edge: a horizon line with one angle, measured from the nearest multiple of 90°.
- It turns green within ±0.2°. A tap zeroes it against the current surface, and another tap clears the zero. Switching between flat and edge clears the zero.

## Later (not v1)

Auto-rectangle with area, person height, saved history, edge and corner snapping, dragging points.

## Release gate

Measure three known lengths (30 cm, 1 m, 2.5 m) with a real tape on Abhinav's Pixel. Error must be under 2% at 1 m. Releases go internal testing, then closed testing, then production, under the same Play developer account as Free Island.
