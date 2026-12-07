# Demo

NFC Kit is easiest to understand in one 20–30 second clip: open the sample,
send a tag from the terminal, show the tag modal, then repeat with a cold start.

![Demo poster](assets/demo-poster.png)

## Status

- Poster, storyboard and screenshots: ready.
- MP4: **pending human recording**. This repository does not fake a video.
- The Release workflow attaches `sample-debug.apk`; see [Demo APK](#demo-apk).

## Storyboard (24 seconds)

| Time | Shot | Caption |
| --- | --- | --- |
| 0–3 s | Sample `ReaderActivity`, status "Waiting for a tag" | "NFC Kit — fake tags for Android emulators" |
| 3–7 s | Terminal: `scripts/nfc-tap.sh ...` prints `result=1` | "Send a tag from adb" |
| 7–14 s | Tag modal: UID `01 02 03 04`, URI and text records | "Reader mode delivers a real Tag" |
| 14–20 s | Terminal: `scripts/nfc-tap.sh --cold ...`; destination opens | "Cold start, same intent path" |
| 20–24 s | End card: name, repo URL, limitations line | "No root · no test branches · debug only" |

No audio is required. Burn captions into the video or add them in the editor.

## Recording recipe

Use an API 35 AOSP emulator with the sample debug build:

```bash
./gradlew :sample:installDebug
adb shell am start -n es.igarciadelamo.nfctest.sample/.ReaderActivity
adb shell screenrecord --size 1080x2400 --bit-rate 6M /sdcard/nfc-kit-demo.mp4 &
```

Drive the four storyboard beats, then stop the recording and pull it:

```bash
adb shell pkill -INT screenrecord || true
adb pull /sdcard/nfc-kit-demo.mp4 .
```

Add captions, trim to 20–30 seconds, and keep the MP4 under ~20 MB. Do not
commit the MP4; publish it as a release asset or a LinkedIn/GitHub video.

## Demo APK

The **Release** workflow uploads `sample-debug.apk` with every release. It is a
**debug build**:

- it installs alongside the release sample only if the application ID differs;
- it does not contain `:nfc-test` in release builds;
- it requires `adb` and a debug install of the sample to send tags;
- it is not a Play Store build and has no production signing.

To produce it locally:

```bash
./gradlew :sample:assembleDebug
# sample/build/outputs/apk/debug/sample-debug.apk
```

Then follow the [2-minute quickstart](../README.md#try-it-in-2-minutes).

## Assets

| File | Use |
| --- | --- |
| `assets/demo-poster.png` | Video poster / LinkedIn fallback |
| `assets/screenshot-reader.png` | README screenshot, waiting state |
| `assets/screenshot-modal.png` | README screenshot, delivered tag |
| `docs/demo.gif` | GitHub README animation |
