# Play Console runbook

Everything needed to create Tapeless in Play Console and send the first build to internal testing. The listing text is in [listing/](listing/), one file per language.

## Before the first upload

0. **Privacy policy live**: `curl -sI https://abhibansal.dev/tapeless/privacy` must return 200 (portfolio PR #62).
1. **Pixel release gate** (docs/spec.md): measure 30 cm, 1 m and 2.5 m against a real tape with the release build. The error at 1 m must be under 2%. Also take a photo with the shutter, check it in `Pictures/Tapeless`, and share it once.
2. **Phone screenshots**: take 4 to 8 portrait shots on the Pixel during that test (Android's power + volume-down). Show a chain with lengths and a total, a single line, and the level flat and on its edge. Play takes PNG or JPEG, 320 to 3840 px per side.
3. **Upload key backup**: copy `~/.config/tapeless/upload.jks` and `keystore.properties` into the password manager. If the key is lost, updates stop until Play support resets the upload key, which takes days.

## Build the bundle

```sh
export JAVA_HOME=~/.local/android/jdk-17.0.20.1+1 ANDROID_HOME=~/.local/android/sdk
~/.local/android/gradle-8.13/bin/gradle --console=plain testDebugUnitTest lintRelease bundleRelease
```

The bundle is `app/build/outputs/bundle/release/app-release.aab`, signed with the upload key. The build stops if the key is missing. Raise `versionCode` and `versionName` in `app/build.gradle.kts` before each later upload.

## Create the app

- App name: Tapeless: AR Ruler & Measure. Default language: English (United States). App, Free.
- Developer account: the same one as Free Island. The developer name should read "The Town Labs HQ" (Settings, Developer account).

## App content

| Section | Answer |
|---|---|
| Privacy policy | https://abhibansal.dev/tapeless/privacy |
| App access | All functionality is available without special access |
| Ads | No, the app has no ads |
| Content rating | Category: Utility, productivity, communication or other. Answer No to every question (no violence, sex, language, drugs, gambling, user interaction, sharing of location, or purchases). Expected: Everyone / PEGI 3 |
| Target audience | 18 and over only, like Free Island and Tideline. This declares who the listing is for; it does not stop anyone installing. Appeals to children: No |
| Data safety | Tapeless's own code collects nothing, but ARCore (Google Play Services for AR) always collects data the app must declare ([Google's guidance](https://developers.google.com/ar/develop/play-safety-label)). Declare as **collected, not shared, required, purpose Analytics**: Personal info › User IDs; Device or other IDs; App activity › App interactions; App info and performance › Diagnostics. Encrypted in transit: Yes (ARCore uses HTTPS). Users can request deletion: No (no account; ARCore's data is held by Google). Photos stay on the phone and leave it only when the user shares them, which is not collection |
| Advertising ID | No. The bundle has no AD_ID or INTERNET permission |
| Government, financial, health, news apps | No to each |

## Store listing

| Field | Source |
|---|---|
| Short and full description | [listing/en-US.md](listing/en-US.md), then add each translation from `listing/` |
| App icon 512 × 512 | [art/icon-512.png](art/icon-512.png) |
| Feature graphic 1024 × 500 | [art/feature-1024x500.png](art/feature-1024x500.png) |
| Phone screenshots | From the Pixel test above |
| Category | Tools |
| Contact email | The developer account email |
| Website | https://github.com/abhibansal60/tapeless |

Rebuild the art after editing its SVGs with `docs/play/art/render.sh`.

## Release

1. Testing, Internal testing: create a release, keep Play App Signing on, upload the bundle, release name `1.0.0`, notes "First release."
2. Install from the internal-testing link on the Pixel and repeat a 1 m measurement.
3. Closed testing, then production, as the spec says.
