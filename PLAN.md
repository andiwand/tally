# Tally — plan

Open Barcode Scanner: a scanner for iPhone and Android that explains a code before it acts on it.
Rules and layout: [AGENTS.md](AGENTS.md).

## Features

The number is the version it is planned for (see "Next"): 1 is the first release, 2 the second,
L is later.

### Scan

- (1) The common codes: QR, Data Matrix, Aztec, PDF417, EAN, UPC, Code 128, Code 39, ITF.
- (1) One code in view is read by itself. With several, the picture freezes and the user picks one.
- (1) Light, zoom, a short vibration when a code is read.
- (1) From a picture or a PDF: chosen in the app, or sent to it from the share sheet.
- (2) Quick ways in: the quick actions of the icon, Control Center and the Lock Screen (iOS), a
  quick settings tile (Android).

### Explain

Offline, in plain words, before anything opens. One sentence first, then the details, then the raw
content.

- (1) **Link:** the real domain, trackers in the address, letters that imitate others, no
  encryption.
- (1) **Payment** (EPC QR, "Girocode"): recipient, IBAN and its check digits, amount, reference.
- (1) **Wi-Fi, contact, event, phone, mail, place, plain text.**
- (1) **Product number:** the check digit, the kind (book, product, a shop's own number).
- (2) **GS1** (medicine, food): product number, expiry date, batch, serial number.
- (2) **Boarding pass:** flight, seat, and the personal data it holds.

### Act

- (1) One obvious action per kind, always started by the user: open, copy for the bank, join, add
  the contact or event. Copy and share for every kind.
- (1) Links open and are copied without the trackers; the original address stays one tap away.
- (2) A reminder before an expiry date.
- (L) Following a short link, and looking a product up (Open Food Facts): off until asked for.

### Recent

The last scans, to come back to a code that is no longer in front of you.

- (1) Newest first, by day. Each entry shows its kind, its one line of meaning and the time.
- (1) The same code scanned again moves to the top instead of filling the list.
- (1) Tapping an entry opens the same result as the scan did, offline, with the code drawn again so
  that another phone can scan it.
- (1) On by default. Entries older than 30 days are deleted by themselves; pinned ones stay.
- (1) Payments, boarding passes and Wi-Fi are private: they are kept only when the user pins them,
  from the result.
- (1) Delete one, clear all, or switch Recent off.
- (1) Secrets stay covered in the list: a Wi-Fi password or an IBAN shows only in the opened entry.
- (2) Search, filter by kind.
- On the phone only: not in backups, no sync.

### Count

- (2) Scan many in a row. A repeat adds a tally stroke; a number can be corrected by hand.
- (2) A name typed once for a product number comes back with the next scan.
- (2) Several lists, separate from Recent, kept until deleted.
- (2) Export and share as CSV.

### For everyone

- (1) English and German. Large type, VoiceOver and TalkBack read the one sentence first.
- (1) Light and dark mode; reduced motion replaces the animation of the code.

## Borders

- No price comparison, no shopping, no loyalty card wallet.
- No verdict that a link is "safe": the app shows facts, it can't know intent.
- No server of ours, no sync.
- Making codes from scratch is not planned; drawing a scanned one again is.

## Platforms

- **iOS** (Swift, SwiftUI, iOS 17+): the camera and the code reading of the system (AVFoundation,
  Vision). First, because Android already has good open scanners (Binary Eye).
- **Android** (Kotlin, Compose): CameraX and an openly licensed reader, so that it can be on
  F-Droid.

## Next

1. **Scaffolding** (done): the repository, empty apps that build on both platforms, CI.
2. **Design:** the direction is chosen, Label and Lens together
   (`design/2026-12-22-directions-2.html`): live tags on the codes, then a label with the meaning,
   and a counting mode with tally strokes. Next the full design: the logo, light and dark, every
   screen including Recent.
3. **Spec:** how each kind is read, and the rules of Recent, in `spec/`, with example codes both
   apps are tested against.
4. **Scan and explain (iOS):** the camera, the picker, pictures, the kinds of version 1.
5. **Recent (iOS).**
6. **First release (iOS, 0.1.0):** store texts, screenshots, website with the privacy policy.
7. **Version 2 (iOS, 0.2.0):** Count, GS1, boarding passes, reminders, search in Recent, the
   quick ways in.
8. **Android:** the same behaviour, from `spec/`.

## Open questions

- **Tags:** whether they hold still enough in the live picture, to be tried on a phone first. If
  not, they appear only once the picture is frozen.
- **Android engine:** leaning to zxing-cpp (Apache 2.0) over ML Kit (proprietary, not for F-Droid).
- **Names:** check that "Open Barcode Scanner" is free in both stores, and "Tally" for trademarks,
  before the first upload fixes the app ID.
