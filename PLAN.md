# Tally — plan

Open Barcode Scanner: a scanner for iPhone and Android that explains a code before it acts on it.
Rules and layout: [AGENTS.md](AGENTS.md).

## Goal

- **Scan:** the common 1D and 2D codes, live or from a picture. With several codes in view, the
  user picks one.
- **Explain:** offline, in plain words, before anything opens:
  - link: the real domain, trackers in the address, letters that imitate others;
  - payment (EPC QR, "Girocode"): recipient, IBAN, amount, reference;
  - GS1 (medicine, food): product number, expiry date, batch, serial number;
  - boarding pass: flight, seat, and the personal data it holds;
  - Wi-Fi, contact, event, product number, plain text.
- **Act:** one obvious action per kind, always started by the user.
- **Count:** scan many in a row, repeats add up, export as CSV.
- **History:** on the phone only, can be switched off and cleared.

## Borders

- No price comparison, no shopping, no loyalty card wallet.
- No verdict that a link is "safe": the app shows facts, it can't know intent.
- No server of ours. A product lookup (Open Food Facts) would be opt-in.

## Platforms

- **iOS** (Swift, SwiftUI, iOS 17+): the camera and the code reading of the system (AVFoundation,
  Vision). First, because Android already has good open scanners (Binary Eye).
- **Android** (Kotlin, Compose): CameraX and an openly licensed reader, so that it can be on
  F-Droid.

## Next

1. **Scaffolding** (done): the repository, empty apps that build on both platforms, CI.
2. **Design:** choose a direction (`design/`), then the full design and the logo.
3. **Scan and explain (iOS):** the camera, the kinds above, the history, pictures.
4. **Count (iOS):** the list, the export.
5. **Release (iOS):** store texts, screenshots, website.
6. **Android:** the same behaviour, from `spec/`.

## Open questions

- **Design direction:** see `design/`.
- **Android engine:** leaning to zxing-cpp (Apache 2.0) over ML Kit (proprietary, not for F-Droid).
- **History:** on or off by default, and how long it is kept, given that codes hold payments and
  passwords.
- **Names:** check that "Open Barcode Scanner" is free in both stores, and "Tally" for trademarks,
  before the first upload fixes the app ID.
