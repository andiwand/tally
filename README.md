<p align="center"><img src="assets/icon.svg" width="112" height="112" alt="The logo: a label with a barcode on top and lines of text below"></p>

<h1 align="center">Tally</h1>

<p align="center"><b>Open Barcode Scanner: see what a code says before it does anything.</b></p>

<p align="center"><a href="https://andiwand.github.io/tally/">Website</a> · <a href="https://andiwand.github.io/tally/privacy/">Privacy</a> · <a href="PLAN.md">Plan</a> · <a href="CHANGELOG.md">Changes</a></p>

---

Tally is an open-source barcode and QR code scanner for iPhone, iPad and Android.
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
| **Payment** (Girocode, Swiss QR-bill, SPD) | Recipient, IBAN, amount, reference | Copy it for your bank app |
| **Wi-Fi** | The network, its security, the password when you ask | Join without typing |
| **Contact** | Name, phone, mail | Add it to your contacts |
| **Medicine and food packs** (GS1, PPN, PZN) | Expiry date, batch, serial number | Put a reminder in your calendar |
| **Medication plan** (German BMP) | Each medicine, its doses and times | Put the times in your calendar |
| **Event, boarding pass** | When, where, which seat | Add it to your calendar |
| **Phone, message, mail, place** | Whom or where, and the text | Call, write, open the map |
| **Receipt, prescription, one-time password, eSIM, smart home device** (Matter, HomeKit) | What it is for, with secrets hidden | Copy it, show it, add it |
| **Product number** (EAN, UPC, ISBN) | Whether the check digit is right, where it was issued | Search the web |
| **Anything else** | The text as it is | Copy or share it |

It reads several codes at once, and codes in photos, pictures and PDFs, from the gallery, from files or
through the share sheet. The common kinds all work, among them QR,
Data Matrix, Aztec, PDF417, EAN, UPC and Code 128. The app speaks English and German.

## Counting

Switch from Scan to Count and every code that comes into view adds one: jars in the pantry, boxes in
storage. Give products your own names, correct a number by hand, and share the list as a CSV file.

## What it stands for

- **Facts, not verdicts.** It shows what is in a code and what is unusual about it. It never calls a
  link safe.
- **No account, no ads, no tracking, no subscription.** Codes are read on the phone.
- **Works offline.** Looking something up on the internet is a choice, never a step.
- **Forgets.** What you scan stays on the phone and is deleted after 30 days, unless you pin it.
  Payments, Wi-Fi, medication plans and other private codes are kept only when you pin them.

## Where it is

Version 0.1.0 of both apps is with testers, on TestFlight and in the internal test of Google Play. The
stores do not list it yet.

## Build

- **iOS:** Xcode and XcodeGen (`brew install xcodegen`), then `cd ios && xcodegen generate` and
  open `Tally.xcodeproj`.
- **Android:** a JDK 17 or later (Android Studio's) and the Android SDK, then
  `cd android && ./gradlew assembleDebug`.

MIT licence. The Public Suffix List in `spec/public-suffixes.txt` is under the Mozilla Public
License 2.0. The Android app reads codes with [zxing-cpp](https://github.com/zxing-cpp/zxing-cpp) and
draws them with [ZXing](https://github.com/zxing/zxing), both under the Apache License 2.0.
