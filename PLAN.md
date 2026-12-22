# Tally — plan

Open Barcode Scanner says what a code means before anything opens. Free, no ads, no account,
offline. Rules and layout: [AGENTS.md](AGENTS.md). Design: `design/2026-12-22-full-design.html`.

## Done

- The iPhone app for release 0.1: scan, explain, act, Recent, in English and German
- The rules both apps share, in `spec/`
- Store texts and pictures, the release workflow
- The website: https://andiwand.github.io/tally/

## Open for 0.1

1. **Try it on a real iPhone.** The simulator has no camera. Do the tags hold still? If not, show them
   only on the frozen picture. Also the light, joining a Wi-Fi network, adding a contact, VoiceOver.
2. **Check the name** "Open Barcode Scanner" in a trademark register before the first upload, which
   fixes the app ID. Both stores have no other app of that name. "Tally" is taken by an inventory
   scanner, so it stays the name of the project.
3. **Set up the App Store:** the app record, a provisioning profile with the Hotspot capability, and
   the secrets named in `ios-release.yml`.
4. **Release** as in AGENTS.md.

## Then

- **0.2, count:** scan many in a row, tally strokes, own names for products, share as CSV.
- **0.2, more kinds:** medicine and food (GS1: expiry, batch) with a reminder before the expiry date,
  boarding pass, event.
- **0.2, quick ways in:** Control Center, Lock Screen, the share sheet, Shortcuts. Search in Recent.
- **Android,** with the same behaviour from `spec/`. Open: the engine. Leaning to zxing-cpp
  (Apache 2.0), because ML Kit can't be on F-Droid.

## Ideas, not planned

- **Find:** only the code you look for lights up on a full shelf.
- **Compare:** are two codes the same?
- **Read aloud:** guide the camera by sound and speak the meaning, for blind people.
- **Use by:** the expiry dates of the pantry, soonest first.
- **Save lists** to a WebDAV folder, as Quire does.
- **Look up,** only when asked: product names (Open Food Facts), where a short link leads.

Not ours: prices and shopping, loyalty cards, making codes, sync, calling a link "safe".
