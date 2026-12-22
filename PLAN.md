# Tally — plan

Open Barcode Scanner says what a code means before anything opens. Free, no ads, no account,
offline. Rules and layout: [AGENTS.md](AGENTS.md). Design: `design/2026-12-22-full-design.html`.

## Done

- The iPhone app: scan, explain, act, Recent, in English and German
- What was planned as 0.2, now part of the first release: counting with names and CSV, medicine and food
  with a reminder, many more kinds, Control Center, Lock Screen, Shortcuts, share sheet, search
- The rules both apps share, in `spec/`
- Store texts and pictures, the release workflow
- The website: https://andiwand.github.io/tally/

## Open for the first release

1. **Try it on a real iPhone.** The simulator has no camera. Do the tags hold still? If not, show them
   only on the frozen picture. Also the light, joining a Wi-Fi network, adding a contact, VoiceOver, and:
   - counting a real shelf: is anything counted twice or missed? The rule is in `spec/count.md`
   - a real medicine box, medication plan and boarding pass
   - the buttons in Control Center and on the Lock Screen
2. **Check the name** "Open Barcode Scanner" in a trademark register before the first upload, which
   fixes the app ID. Both stores have no other app of that name. "Tally" is taken by an inventory
   scanner, so it stays the name of the project.
3. **Set up the App Store:** the app record, and an App ID and a profile for the widgets
   (`at.stefl.tally.widgets`). Those of the app and the secrets are there; the certificate and the
   profile end on 22 December 2027.
4. **Release** as in AGENTS.md.

## Then

- **Store pictures** of counting and of a medicine box.
- **Android,** with the same behaviour from `spec/`. Open: the engine. Leaning to zxing-cpp
  (Apache 2.0), because ML Kit can't be on F-Droid. The release workflow and its secrets are there.
  Left with the app: the entry in the Play Console with access for the service account, the store
  texts and pictures.

## Ideas, not planned

- **Find:** only the code you look for lights up on a full shelf.
- **Compare:** are two codes the same?
- **Read aloud:** guide the camera by sound and speak the meaning, for blind people.
- **Use by:** the expiry dates of the pantry, soonest first.
- **Save lists** to a WebDAV folder, as Quire does.
- **Look up,** only when asked: product names (Open Food Facts), where a short link leads.

Not ours: prices and shopping, loyalty cards, making codes, sync, calling a link "safe".
