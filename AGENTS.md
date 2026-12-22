# AGENTS.md

Orientation for agents: what this is, the rules, the layout and the conventions. The plan is in
[`PLAN.md`](PLAN.md), the user documentation in [`README.md`](README.md).

## What this is

Tally is an open-source barcode and QR code scanner for phones; the app is called **Open Barcode
Scanner**. It reads a code, says in plain words what it holds, and acts only when the user says so.
It also counts many codes in a row. MIT licence.

## Rules

- **Standalone.** No account, no server of ours, no telemetry, no ads, works offline.
- **Explain first.** Scanning never opens, joins, calls or pays anything by itself.
- **Facts, not verdicts.** Show what the code holds and what is unusual about it. Never call a link
  safe.
- **The network is a choice.** Anything that needs it (a product lookup, following a short link)
  is off until the user asks for it.
- **Codes are private.** They hold payments, passwords and names: they stay out of logs and backups.
- **Native on each platform.** Swift and SwiftUI on iOS, Kotlin and Compose on Android. The apps
  share no code; behaviour both must share is written down in `spec/`, one Markdown file per topic.
  Change the spec and its examples together with the code.
- **Out of scope:** price comparison, a loyalty card wallet, our own sync.

## Layout

| Path | What |
|---|---|
| `ios/` | The iOS app: an XcodeGen project (`project.yml`), the app in `Tally/`, unit tests in `TallyTests/`, and `TallyUITests/`, which drives the app with a photo and leaves screenshots. `xcodegen generate` writes `Tally.xcodeproj` (not committed). |
| `android/` | The Android app: one Gradle project, the module `app/` (package `at.stefl.tally`), with the folders `explain/` (what a code means, no user interface), `scan/`, `label/`, `recent/` and `count/`. Its texts are in `res/values/` and `res/values-de/`. Versions in `gradle/libs.versions.toml`. |
| `spec/` | Behaviour both apps share: how each kind is read, tags, Recent, counting. `examples.json` tests it, `tables.json` and `public-suffixes.txt` (the Public Suffix List, MPL 2.0) ship in the apps. |
| `design/` | The design, as HTML pages: `2026-12-22-full-design.html` has the logo, colours, every screen and the rules for words and motion. Follow it. The directions are how we got there. Keep a page under about 300 KB: shrink the pictures in it. `scenes/` renders the pictures; don't run it, it takes minutes and blocks the computer. |
| `assets/` | The logo as SVG: the app icon (rounded and square) and the glyph (colour and one colour). The icons of both apps come from these. |
| `screenshots/` | The store pictures: the scenes, the headlines and how to make them (`README.md`). |
| `scripts/` | Checks for the store pictures, and the Python packages they need. |
| `website/` | The website, plain HTML and CSS: home and privacy. `website.yml` publishes it to GitHub Pages. |
| `.github/workflows/` | One workflow per platform, with path filters; the release, the store pictures and the website. |

## Development

- **iOS:** Xcode and XcodeGen (`brew install xcodegen`). `cd ios && xcodegen generate`, then
  build and test for a simulator:
  `xcodebuild -project Tally.xcodeproj -scheme Tally -destination 'platform=iOS Simulator,name=iPhone 17' CODE_SIGNING_ALLOWED=NO test`.
- **Android:** the JDK of Android Studio
  (`JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`) and `ANDROID_HOME`.
  `cd android && ./gradlew assembleDebug testDebugUnitTest lintDebug spotlessCheck`;
  `./gradlew spotlessApply` formats (ktfmt, Kotlin style). Install and test on an emulator only
  (`ANDROID_SERIAL`), because a phone can be connected. A debug build shows a photo in place of the
  camera: `adb shell am start -a android.intent.action.VIEW -t image/jpeg -d content://… --ez demo true
  --grant-read-uri-permission -n at.stefl.tally/.MainActivity`. The emulator option
  `-camera-back imagefile:<path>` puts a picture before the live camera.
- The simulator shows shortcuts only from a signed build: replace
  `CODE_SIGNING_ALLOWED=NO` with `CODE_SIGN_IDENTITY=- CODE_SIGN_STYLE=Manual`.
- Tests use made-up codes; never commit real payments, boarding passes, medication plans or passwords.

## Conventions

- Remote: `git@github.com:andiwand/tally.git` (`origin`). Push only when asked.
- Keep PLAN.md current and short: what is done is one bullet, what is open says what is left to do.
- Commit messages follow Conventional Commits with the platform as scope: `feat(ios): …`,
  `fix(android): …`, `docs: …`, `ci: …`.
- A change a user notices gets a line under `## Unreleased` in `CHANGELOG.md`, in the same commit.
- Bundle and application ID: `at.stefl.tally`. The name on the phone: Open Barcode Scanner.

## Releasing

Each platform has its own version and tag: `ios-vX.Y.Z`, `android-vX.Y.Z`. The version comes from the
tag. The build number is the number of the workflow run on iOS, and
`major·10000 + minor·100 + patch` on Android.

1. Move the lines of the platform under `## Unreleased` of `CHANGELOG.md` into a section
   `## <platform> X.Y.Z (date)`. Write `release_notes.txt` in both languages of
   `ios/fastlane/metadata/`, and `changelogs/<version code>.txt` in both of
   `android/fastlane/metadata/android/`.
2. Publish a GitHub release with the tag. `ios-release.yml` uploads the build to TestFlight and fills
   the store listing. `android-release.yml` attaches the APK, and uploads the bundle to the track
   internal of Google Play and the store page of `android/fastlane/metadata/`. Both name their
   secrets at the top.
3. Submit for review in App Store Connect and in the Play Console by hand.

When the app handles data differently, change `website/privacy/` and `PrivacyInfo.xcprivacy` too.