# About

A dialog with the version, MIT licence, the ARCore notice its terms require, a privacy policy link and a GitHub button.

## Sub-features

- `text`: version equals `versionName` in `app/build.gradle.kts`.
- `close`: back to Measure.

## How to get to it (user POV)

Measure tab, ⓘ button, top right.

## Driving it with agent-device

Preconditions: Measure tab.

- Open: `$AD press 'label="About"' --settle`; `$AD snapshot` shows the version, "MIT licence" and the ARCore notice.
- Close: `$AD press 'label="Close"' --settle`.

## Gotchas

- "Source on GitHub" and "Privacy policy" leave the app for the browser; check them only if the change touches them.
