# Store pictures

1. `StoreScreenshots.swift` starts the app with a scene of `scenes/` in place of the camera (only a
   debug build can do that) and saves a picture for each language and device.
2. [storeframe](https://github.com/andiwand/storeframe) draws the device, the background and the
   headline (`frames/tally.json`).
3. `scripts/screenshots/store.py` checks that the set is complete.

```sh
bundle install
python3 -m venv .venv && .venv/bin/pip install -r scripts/requirements-dev.txt
cd ios && bundle exec fastlane screenshots                                  # iPhone and iPad
cd ios && TALLY_SCREENSHOT_DEVICE=iphone bundle exec fastlane screenshots   # one of them
```

The captures go to `ios/fastlane/screenshots/`, the finished pictures to `ios/fastlane/framed/`. Git
ignores both. The scenes are 3D renders, made once; new ones should be photos or drawings. Names,
amounts and brands in them are made up. `pack` and `shelf` are only for the tests so far. The font Nunito is under the SIL Open Font License
(`frames/OFL.txt`).

## Android

The finished pictures are in Git, in `android/fastlane/metadata/android/<language>/images/`, because
nothing takes them automatically yet. To take them again: start a debug build on an emulator with each
scene as a demo ("Development" in AGENTS.md), save the screens as `<language>/phone-<screen>.png`, then
`storeframe frame screenshots/frames/tally.json --platform android --feature-graphic --captured … --out …`
and save the results as JPEG.
