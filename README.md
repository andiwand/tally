<p align="center"><img src="assets/icon.svg" width="112" height="112" alt="The logo: a label with a barcode on top and lines of text below"></p>

<h1 align="center">Tally</h1>

<p align="center"><b>Open Barcode Scanner: see what a code says before it does anything.</b></p>

<p align="center"><a href="https://andiwand.github.io/tally/">Website</a> · <a href="https://andiwand.github.io/tally/privacy/">Privacy</a> · <a href="PLAN.md">Plan</a> · <a href="CHANGELOG.md">Changes</a></p>

---

Tally is an open-source barcode and QR code scanner for iPhone and iPad, and later for Android.
Point the camera at a code and a tag on it says what it holds. Tap the tag to read the details in
plain words. Nothing opens, joins, calls or pays until you say so.

<p align="center">
<img src="website/img/codes.jpg" width="240" alt="Tags on the three codes of a parcel label">
<img src="website/img/link.jpg" width="240" alt="The label of a link names its site, pay-ticket.example">
<img src="website/img/payment.jpg" width="240" alt="The label of a payment shows the amount, the recipient and the IBAN">
</p>

## What it reads

| Code | What you see | What you can do |
|---|---|---|
| **Link** | Whose site it is, its trackers, letters that imitate others | Open it without the trackers |
| **Payment** (EPC QR, Girocode) | Recipient, IBAN, amount, reference | Copy it for your bank app |
| **Wi-Fi** | The network, its security, the password when you ask | Join without typing |
| **Contact** | Name, phone, mail | Add it to your contacts |
| **Product number** (EAN, UPC, ISBN) | Whether the check digit is right, where it was issued | Search the web |
| **Anything else** | The text as it is | Copy or share it |

It reads several codes at once, and codes in your photos. The common kinds all work, among them QR,
Data Matrix, Aztec, PDF417, EAN, UPC and Code 128. The app speaks English and German.

## What it stands for

- **Facts, not verdicts.** It shows what is in a code and what is unusual about it. It never calls a
  link safe.
- **No account, no ads, no tracking, no subscription.** Codes are read on the phone.
- **Works offline.** Looking something up on the internet is a choice, never a step.
- **Forgets.** What you scan stays on the phone and is deleted after 30 days, unless you pin it.
  Payments and Wi-Fi are kept only when you pin them.

## Where it is

Nothing is released yet. The iPhone app is built and being tried; the Android app is still empty.
Counting a whole shelf comes next.

## Build

- **iOS:** Xcode and XcodeGen (`brew install xcodegen`), then `cd ios && xcodegen generate` and
  open `Tally.xcodeproj`.
- **Android:** a JDK 17 or later (Android Studio's) and the Android SDK, then
  `cd android && ./gradlew assembleDebug`.

MIT licence. The Public Suffix List in `spec/public-suffixes.txt` is under the Mozilla Public
License 2.0.
