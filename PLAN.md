# Tally — plan

Open Barcode Scanner says what a code means before anything opens. Free, no ads, no account,
offline. Rules and layout: [AGENTS.md](AGENTS.md). Design: `design/2026-12-22-full-design.html`.

## Done

- The iPhone app: scan, explain, act, Recent, in English and German
- The Android app, with the same behaviour: zxing-cpp reads the codes, because ML Kit can't be on F-Droid
- What was planned as 0.2, now part of the first release: counting with names and CSV, medicine and food
  with a reminder, many more kinds, Shortcuts, share sheet, search
- The rules both apps share, in `spec/`
- Store texts and pictures, the release workflow
- The website: https://andiwand.github.io/tally/
- The entries in both stores with their questions, and 0.1.0 for testers: TestFlight and Google Play internal

## Open for the public release

1. **Try it on a real iPhone.** The simulator has no camera. Do the tags hold still? If not, show them
   only on the frozen picture. Also the light, joining a Wi-Fi network, adding a contact, VoiceOver, and:
   - counting a real shelf: is anything counted twice or missed? The rule is in `spec/count.md`
   - a real medicine box, medication plan and boarding pass
2. **Check the name** "Open Barcode Scanner" in a trademark register before the public release. The app
   ID is fixed since the first upload. Both stores have no other app of that name. "Tally" is taken by an inventory
   scanner, so it stays the name of the project.
3. **App Store:** publish the privacy answers, answer the content rights, and write the review notes with
   a screen recording from a real iPhone (Apple asked for one for Quire). The certificate and the
   profile end on 22 December 2027.
4. **Google Play:** the store page (the upload was refused once), then the review.

## Then

- **Store pictures** of counting and of a medicine box, for both stores.
- **Android:**
  - try it on a real phone: do the tags hold still, are small bars read, and the points of the iPhone list
  - F-Droid, which builds from source: check that zxing-cpp can come from Maven Central

## Ideas, not planned

- **One core for both apps:** what a code means, counting and where tags go, once instead of in Swift and
  in Kotlin. One library with a binding for each platform, as in almucantar and OpenDocument.core. The
  examples in `spec/` would test it, and the rule "the apps share no code" would go. Open: the language.
  - C++: known from almucantar, and zxing-cpp is C++ too, so it could be part of the core
  - Rust: safer for text from strangers, and UniFFI writes the bindings; zxing-cpp stays beside it
- **Our own detection** in that core. First measure where Apple's reader and zxing-cpp miss codes: small,
  blurred, curved, many at once. Improving zxing-cpp and using it on both may be enough. The GPU is the
  hard part: Metal on one side, Vulkan on the other.
- **Buttons** in Control Center and on the Lock Screen. They were built and taken out again (`324bf93`);
  they need an App ID and a profile of their own.
- **Find:** only the code you look for lights up on a full shelf.
- **Compare:** are two codes the same?
- **Read aloud:** guide the camera by sound and speak the meaning, for blind people.
- **Use by:** the expiry dates of the pantry, soonest first.
- **Save lists** to a WebDAV folder, as Quire does.
- **Look up,** only when asked: product names (Open Food Facts), where a short link leads.

Not ours: prices and shopping, loyalty cards, making codes, sync, calling a link "safe".
