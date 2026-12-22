# Tally — plan

Open Barcode Scanner says what a code means before anything opens. Free, no ads, no account,
offline. iPhone first, then Android. Rules and layout: [AGENTS.md](AGENTS.md).

The design is in `design/2026-12-22-full-design.html`: tags on the codes in the live picture, then a
label with the meaning.

## First release (iPhone, 0.1)

- **Scan:** all common codes, a tag on each. Tap one to freeze the picture and open its label.
  Light. Codes in a photo from the library.
- **Explain:** link (the site, trackers, imitated letters), payment (EPC QR), Wi-Fi, contact,
  product number, anything else as text.
- **Act:** one button per kind, plus copy and share. Links open without their trackers.
- **Recent:** by day, on the phone only, deleted after 30 days. Pin to keep. Payments and Wi-Fi are
  kept only when pinned. Delete one, clear all, switch it off.
- **For everyone:** English and German, light and dark, VoiceOver, large type.

## Second release (0.2)

- **Count:** scan many in a row, tally strokes, own names for products, share as CSV.
- **More kinds:** medicine and food (GS1: expiry, batch), boarding pass, event; a reminder before an
  expiry date.
- **Quick ways in:** Control Center, Lock Screen, the share sheet, a Shortcuts action.
- **Recent:** search and filter.

Then Android, with the same behaviour from `spec/`.

## Ideas, not planned

- **Find:** type or scan what you look for, and only the matching code lights up on a full shelf.
- **Compare:** scan two codes, see whether they are the same.
- **Read aloud:** guide the camera to a code by sound and speak its meaning, for blind people.
- **Use by:** the expiry dates of the pantry or the medicine cabinet, soonest first.
- **Save lists** to a WebDAV folder, as Quire does.
- **Look up,** only when asked: product names (Open Food Facts), where a short link leads.

## Not ours

Prices and shopping, loyalty cards, making new codes, sync, calling a link "safe".

## Next

The first release is built, and its rules are in `spec/`.

1. **Try it on a real iPhone:** the simulator has no camera. If the tags tremble, they appear only
   when frozen. Also the light, joining a Wi-Fi network and adding a contact.
2. **Release 0.1:** the workflows, store texts, screenshots and website are ready. Still by hand: the
   app record and a provisioning profile with the Hotspot capability, the secrets of
   `ios-release.yml`, and switching on GitHub Pages.

## Open questions

- **Names:** a search in both stores found no other "Open Barcode Scanner" (December 2026). "Tally"
  is taken by an inventory scanner, so it stays the name of the project only. A trademark register
  was not checked; do that before the first upload, which fixes the app ID.
- **Android engine:** leaning to zxing-cpp (Apache 2.0) over ML Kit, which can't be on F-Droid.
