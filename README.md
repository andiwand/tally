<h1 align="center">Tally</h1>

<p align="center"><b>Open Barcode Scanner: see what a code says before it does anything.</b></p>

---

Tally is going to be an open-source barcode and QR code scanner for iPhone and Android. Point the
camera at a code and read what it means in plain words: where a link really goes, whom a payment
is for, when a medicine expires. Nothing opens until you say so.

- **No account, no ads, no tracking, no subscription.** Codes are read on the phone.
- **Works offline.** Looking something up on the internet is a choice, never a step.
- **Counts too.** Scan a shelf in one go and export the list.

Tally is at its very start: the apps are empty and nothing is released. What comes next:
[PLAN.md](PLAN.md). What changed: [CHANGELOG.md](CHANGELOG.md).

## Build

- **iOS:** Xcode and XcodeGen (`brew install xcodegen`), then `cd ios && xcodegen generate` and
  open `Tally.xcodeproj`.
- **Android:** a JDK 17 or later (Android Studio's) and the Android SDK, then
  `cd android && ./gradlew assembleDebug`.

MIT licence.
