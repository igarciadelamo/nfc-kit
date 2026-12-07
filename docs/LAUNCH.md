# Launch checklist

This file prepares the public presentation. Nothing here is published
automatically; the repository settings and the LinkedIn post are human steps.

## GitHub presentation

- [ ] Upload `docs/assets/social-preview.png` in **Settings → General → Social
      preview**. It is 1200×630; GitHub may crop it to its own card.
- [ ] Keep the repository description:
      “Fake NFC tags for Android emulators. Inject tags from adb into debug
      builds and exercise reader mode, foreground dispatch and cold start.”
- [ ] Add topics: `nfc`, `android`, `adb`, `emulator`, `testing`, `kotlin`,
      `android-library`, `instrumentation-tests`, `debug-tools`.
- [ ] Enable **Discussions** and create at least `Q&A`, `Show and tell` and
      `Ideas`.
- [ ] Pin a **Start here** issue that links the quickstart, FAQ, troubleshooting
      and scope/roadmap.
- [ ] Confirm the README shows the logo, screenshots, demo poster, status and
      license/trademark summary.

Commands that work for the description and topics:

```bash
gh repo edit igarciadelamo/nfc-kit \
  --description "Fake NFC tags for Android emulators. Inject tags from adb into debug builds and exercise reader mode, foreground dispatch and cold start." \
  --add-topic nfc --add-topic android --add-topic adb --add-topic emulator \
  --add-topic testing --add-topic kotlin --add-topic android-library \
  --add-topic instrumentation-tests --add-topic debug-tools
```

Discussions and the pinned issue are easiest in the repository UI. Do not
change settings until the human confirms.

Suggested pinned issue:

```text
Title: Start here: NFC Kit quickstart and scope

Body:
- 2-minute quickstart: https://github.com/igarciadelamo/nfc-kit#try-it-in-2-minutes
- FAQ: https://github.com/igarciadelamo/nfc-kit/blob/main/docs/FAQ.md
- Troubleshooting: https://github.com/igarciadelamo/nfc-kit/blob/main/docs/TROUBLESHOOTING.md
- Scope/roadmap: https://github.com/igarciadelamo/nfc-kit/blob/main/docs/ROADMAP.md
- Current release: https://github.com/igarciadelamo/nfc-kit/releases
```

## LinkedIn outline

1. **Hook:** “Android emulators have no NFC radio — so NFC flows are usually
   tested by hand, or not at all.”
2. **What it is:** a debug-only Android library that fabricates a real
   `android.nfc.Tag` inside the app and injects it from adb.
3. **Three paths:** reader mode, foreground dispatch and cold start. Programmatic
   `NfcKit.tap()` for `androidTest`.
4. **Why it is different:** no root, no HCE, no test-only branches in the app.
   The same NFC handling runs in debug and release.
5. **Proof:** GIF/poster and screenshots; repo link, quickstart and changelog.
6. **Honest limits:** no HCE/phone-to-phone, no NDEF I/O, NFC-A / Type 2 only,
   default process only, debug builds only.
7. **CTA:** try the 2-minute quickstart and open an issue with the app shape you
   need.

Keep the post short. LinkedIn truncates after roughly the first two lines.

## English post draft

> Android emulators have no NFC radio. That usually means NFC discovery is
> tested with a physical tag — or not tested at all.
>
> I built **NFC Kit**: a debug-only library that fabricates a real
> `android.nfc.Tag` inside your app and injects it from `adb`. Your reader-mode
> callback, foreground dispatch and cold-start path run exactly as they do in
> production.
>
> Three ways to use it:
> - `mode=reader`: the app’s reader-mode callback receives the tag.
> - `mode=foreground`: the resumed Activity receives the NFC intent.
> - `mode=implicit` / `--cold`: the normal NDEF → TECH → TAG intent filters.
>
> No root. No HCE. No test-only branches in the app. The `:nfc-test` module is
> `debugImplementation` only, and a release guard fails if it leaks.
>
> Quickstart:
> https://github.com/igarciadelamo/nfc-kit#try-it-in-2-minutes
>
> Demo GIF:
> https://github.com/igarciadelamo/nfc-kit/blob/main/docs/demo.gif
>
> Changelog and current release (0.3.0):
> https://github.com/igarciadelamo/nfc-kit/blob/main/CHANGELOG.md
> https://github.com/igarciadelamo/nfc-kit/releases/tag/v0.3.0
>
> Honest limits: no phone-to-phone NFC, no NDEF read/write, only NFC-A / Type 2
> tags, and injection is limited to the app’s default process.
>
> If you test NFC on Android, I’d like to know which delivery path your app uses
> and what is missing. Issues and discussions are open.
>
> #Android #NFC #MobileTesting #Kotlin #OpenSource

Update the version/link to `0.4.0` after that release is published; the current
working release is `0.3.0`.

## Spanish comment/summary

> Para quien pruebe NFC en Android: he publicado NFC Kit, una librería
> debug-only que inyecta un `android.nfc.Tag` real desde `adb`. Cubre reader
> mode, foreground dispatch y cold start, sin root y sin ramas de test en la app.
>
> Limitaciones claras: nada de HCE ni phone-to-phone, sin lectura/escritura NDEF,
> solo NFC-A / Type 2 y solo el proceso por defecto.
>
> Quickstart y limitaciones: https://github.com/igarciadelamo/nfc-kit

## Assets

| Asset | Use |
| --- | --- |
| `assets/logo.svg`, `logo-512.png`, `logo-128.png` | GitHub avatar / README mark |
| `assets/logo-small.svg`, `logo-48.png` | Small sizes and favicons |
| `assets/logo-wordmark.png` | Horizontal lockup |
| `assets/social-preview.png` | GitHub social preview |
| `assets/screenshots.png` | README screenshot panel |
| `assets/demo-poster.png` | Video poster / LinkedIn fallback |
| `demo.gif` | README animation |

Do not publish the post or change repository settings without human approval.
