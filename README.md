<h1 align="center">Tally</h1>

<p align="center"><b>Open Barcode Scanner: see what a code says before it does anything.</b></p>

---

Tally is an open-source barcode and QR code scanner for iPhone, and later for Android. Point the
camera at a code and read what it means in plain words: whose site a link leads to, whom a payment
is for, what a Wi-Fi code contains. Nothing opens until you say so.

- **No account, no ads, no tracking, no subscription.** Codes are read on the phone.
- **Works offline.** Looking something up on the internet is a choice, never a step.
- **Forgets.** What you scan stays on the phone and is deleted after 30 days, unless you pin it.

Website: https://andiwand.github.io/tally/

Nothing is released yet. The iPhone app is built and being tried; the Android app is still empty.
Counting a whole shelf comes next: [PLAN.md](PLAN.md). What changed: [CHANGELOG.md](CHANGELOG.md).

## Build

- **iOS:** Xcode and XcodeGen (`brew install xcodegen`), then `cd ios && xcodegen generate` and
  open `Tally.xcodeproj`.
- **Android:** a JDK 17 or later (Android Studio's) and the Android SDK, then
  `cd android && ./gradlew assembleDebug`.

MIT licence. The Public Suffix List in `spec/public-suffixes.txt` is under the Mozilla Public
License 2.0.
